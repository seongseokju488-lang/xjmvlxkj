package com.example.anno3d

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Shared 11-float indexed PBR mesh builder + 5-float shadow/water builder + articulated worker
 * mesh buffer used by the 3-stage Anno 1800 Silk & Textile Production Chain:
 * Silkworm Farm -> Weaving Mill -> Garment Workshop.
 *
 * Guarantees exact vertex formats:
 * - WorldMatChunk: 11 floats/vert (px, py, pz, nx, ny, nz, u, v, linR, linG, linB)
 * - shadowVerts:   5 floats/vert (x, y, z, u, v) with u,v in {-1, +1} (30 floats/quad)
 * - waterVerts:    5 floats/vert (x, y, z, -depthNorm, flow) (30 floats/quad for OCEAN_FS)
 */
internal object WorldTextileCommon {
    const val VERTEX_FLOATS = 11
    const val TWO_PI = (PI * 2.0).toFloat()
    private const val MAX_VERTS_PER_CHUNK = 24000

    fun lin(c: Float): Float = c.coerceIn(0f, 1f).pow(2.2f)

    fun terrainY(px: Float, pz: Float): Float =
        WorldGeography.renderedTerrainY(px, pz)

    class TextileMeshBuilder(
        val ox: Float,
        val oz: Float
    ) {
        private class Bucket(val mat: MatId, val custom: CustomWorldMat) {
            var verts = FloatArray(1024 * VERTEX_FLOATS)
            var vertCount = 0
            var indices = ShortArray(2048)
            var idxCount = 0
            var minX = Float.POSITIVE_INFINITY; var maxX = Float.NEGATIVE_INFINITY
            var minY = Float.POSITIVE_INFINITY; var maxY = Float.NEGATIVE_INFINITY
            var minZ = Float.POSITIVE_INFINITY; var maxZ = Float.NEGATIVE_INFINITY

            fun ensure(addV: Int, addI: Int) {
                val needV = (vertCount + addV) * VERTEX_FLOATS
                if (needV > verts.size) {
                    var next = verts.size * 2
                    while (next < needV) next *= 2
                    verts = verts.copyOf(next)
                }
                val needI = idxCount + addI
                if (needI > indices.size) {
                    var next = indices.size * 2
                    while (next < needI) next *= 2
                    indices = indices.copyOf(next)
                }
            }

            fun pushVert(
                px: Float, py: Float, pz: Float,
                nx: Float, ny: Float, nz: Float,
                u: Float, v: Float,
                lr: Float, lg: Float, lb: Float
            ): Int {
                ensure(1, 0)
                val id = vertCount++
                val o = id * VERTEX_FLOATS
                verts[o] = px; verts[o + 1] = py; verts[o + 2] = pz
                verts[o + 3] = nx; verts[o + 4] = ny; verts[o + 5] = nz
                verts[o + 6] = u; verts[o + 7] = v
                verts[o + 8] = lr; verts[o + 9] = lg; verts[o + 10] = lb
                if (px < minX) minX = px; if (px > maxX) maxX = px
                if (py < minY) minY = py; if (py > maxY) maxY = py
                if (pz < minZ) minZ = pz; if (pz > maxZ) maxZ = pz
                return id
            }

            fun pushTri(a: Int, b: Int, c: Int) {
                ensure(0, 3)
                indices[idxCount++] = a.toShort()
                indices[idxCount++] = b.toShort()
                indices[idxCount++] = c.toShort()
            }
        }

        private val completed = ArrayList<WorldMatChunk>()
        private val buckets = LinkedHashMap<Pair<MatId, CustomWorldMat>, Bucket>()
        private var shadowBuf = FloatArray(4096)
        private var shadowSize = 0
        private var waterBuf = FloatArray(1024)
        private var waterSize = 0

        fun groundY(lx: Float, lz: Float): Float = terrainY(ox + lx, oz + lz)

        private fun bucketFor(mat: MatId, custom: CustomWorldMat = CustomWorldMat.NONE, needV: Int = 64): Bucket {
            val key = mat to custom
            var b = buckets[key]
            if (b != null && b.vertCount + needV > MAX_VERTS_PER_CHUNK) {
                flushBucket(b)
                b = null
            }
            if (b == null) {
                b = Bucket(mat, custom)
                buckets[key] = b
            }
            return b
        }

        private fun flushBucket(b: Bucket) {
            if (b.idxCount <= 0) return
            val cx = (b.minX + b.maxX) * 0.5f
            val cy = (b.minY + b.maxY) * 0.5f
            val cz = (b.minZ + b.maxZ) * 0.5f
            val dx = b.maxX - cx; val dy = b.maxY - cy; val dz = b.maxZ - cz
            val radius = sqrt(dx * dx + dy * dy + dz * dz) + 1.5f
            completed.add(
                WorldMatChunk(
                    b.mat,
                    b.verts.copyOf(b.vertCount * VERTEX_FLOATS),
                    b.indices.copyOf(b.idxCount),
                    cx, cy, cz, radius, b.custom
                )
            )
            b.vertCount = 0; b.idxCount = 0
            b.minX = Float.POSITIVE_INFINITY; b.maxX = Float.NEGATIVE_INFINITY
            b.minY = Float.POSITIVE_INFINITY; b.maxY = Float.NEGATIVE_INFINITY
            b.minZ = Float.POSITIVE_INFINITY; b.maxZ = Float.NEGATIVE_INFINITY
        }

        fun build(): Triple<List<WorldMatChunk>, FloatArray, FloatArray> {
            for (b in buckets.values) flushBucket(b)
            buckets.clear()
            return Triple(completed, shadowBuf.copyOf(shadowSize), waterBuf.copyOf(waterSize))
        }

        fun addShadowQuad(lcx: Float, lcz: Float, halfW: Float, halfD: Float) {
            val sx = 0.763f; val sz = 0.646f
            val wx = ox + lcx + sx * halfW * 0.32f
            val wz = oz + lcz + sz * halfD * 0.32f
            val x0 = wx - halfW; val z0 = wz - halfD
            val x1 = wx + halfW; val z1 = wz - halfD
            val x2 = wx + halfW; val z2 = wz + halfD
            val x3 = wx - halfW; val z3 = wz + halfD
            val y0 = terrainY(x0, z0) + 0.08f
            val y1 = terrainY(x1, z1) + 0.08f
            val y2 = terrainY(x2, z2) + 0.08f
            val y3 = terrainY(x3, z3) + 0.08f
            if (shadowSize + 30 > shadowBuf.size) shadowBuf = shadowBuf.copyOf(shadowBuf.size * 2)
            fun emit(px: Float, py: Float, pz: Float, u: Float, v: Float) {
                shadowBuf[shadowSize++] = px; shadowBuf[shadowSize++] = py; shadowBuf[shadowSize++] = pz
                shadowBuf[shadowSize++] = u; shadowBuf[shadowSize++] = v
            }
            emit(x0, y0, z0, -1f, -1f); emit(x1, y1, z1, 1f, -1f); emit(x2, y2, z2, 1f, 1f)
            emit(x0, y0, z0, -1f, -1f); emit(x2, y2, z2, 1f, 1f); emit(x3, y3, z3, -1f, 1f)
        }

        /** Live animated water quad (exact 5-float OCEAN_FS format: x, y, z, -depthNorm, flow). */
        fun addWaterQuad(
            lx0: Float, lz0: Float, lx1: Float, lz1: Float,
            yOff: Float = 0.48f, depth: Float = 0.45f, flow: Float = 0f
        ) {
            val x0 = ox + lx0; val z0 = oz + lz0
            val x1 = ox + lx1; val z1 = oz + lz1
            val wy = groundY((lx0 + lx1) * 0.5f, (lz0 + lz1) * 0.5f) + yOff
            val uVal = -depth.coerceIn(0.08f, 1.0f)
            if (waterSize + 30 > waterBuf.size) waterBuf = waterBuf.copyOf(waterBuf.size * 2)
            fun emit(px: Float, py: Float, pz: Float) {
                waterBuf[waterSize++] = px; waterBuf[waterSize++] = py; waterBuf[waterSize++] = pz
                waterBuf[waterSize++] = uVal; waterBuf[waterSize++] = flow
            }
            emit(x0, wy, z0); emit(x0, wy, z1); emit(x1, wy, z1)
            emit(x0, wy, z0); emit(x1, wy, z1); emit(x1, wy, z0)
        }

        /** Live animated circular water disk for round vats, fountains, and boiling cauldrons. */
        fun addWaterDisk(
            lcx: Float, lcz: Float, radius: Float,
            yOff: Float = 0.56f, depth: Float = 0.48f, segs: Int = 10
        ) {
            val cx = ox + lcx; val cz = oz + lcz
            val wy = groundY(lcx, lcz) + yOff
            val uVal = -depth.coerceIn(0.08f, 1.0f)
            val need = segs * 15
            if (waterSize + need > waterBuf.size) waterBuf = waterBuf.copyOf(max(waterBuf.size * 2, waterSize + need))
            fun emit(px: Float, py: Float, pz: Float) {
                waterBuf[waterSize++] = px; waterBuf[waterSize++] = py; waterBuf[waterSize++] = pz
                waterBuf[waterSize++] = uVal; waterBuf[waterSize++] = 0f
            }
            for (i in 0 until segs) {
                val a0 = (i.toFloat() / segs) * TWO_PI
                val a1 = ((i + 1).toFloat() / segs) * TWO_PI
                emit(cx, wy, cz)
                emit(cx + cos(a1) * radius, wy, cz + sin(a1) * radius)
                emit(cx + cos(a0) * radius, wy, cz + sin(a0) * radius)
            }
        }

        fun addQuadW(
            mat: MatId,
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            x2: Float, y2: Float, z2: Float,
            x3: Float, y3: Float, z3: Float,
            u0: Float = 0f, v0: Float = 0f, u1: Float = 1f, v1: Float = 1f,
            sr: Float = 1f, sg: Float = 1f, sb: Float = 1f,
            custom: CustomWorldMat = CustomWorldMat.NONE,
            doubleSided: Boolean = false
        ) {
            val ux = x1 - x0; val uy = y1 - y0; val uz = z1 - z0
            val vx = x2 - x0; val vy = y2 - y0; val vz = z2 - z0
            var nx = uy * vz - uz * vy
            var ny = uz * vx - ux * vz
            var nz = ux * vy - uy * vx
            val len = max(1e-5f, sqrt(nx * nx + ny * ny + nz * nz))
            nx /= len; ny /= len; nz /= len
            val bk = bucketFor(mat, custom, if (doubleSided) 8 else 4)
            val lr = lin(sr); val lg = lin(sg); val lb = lin(sb)
            val i0 = bk.pushVert(x0, y0, z0, nx, ny, nz, u0, v0, lr, lg, lb)
            val i1 = bk.pushVert(x1, y1, z1, nx, ny, nz, u0, v1, lr, lg, lb)
            val i2 = bk.pushVert(x2, y2, z2, nx, ny, nz, u1, v1, lr, lg, lb)
            val i3 = bk.pushVert(x3, y3, z3, nx, ny, nz, u1, v0, lr, lg, lb)
            bk.pushTri(i0, i1, i2); bk.pushTri(i0, i2, i3)
            if (doubleSided) {
                val j0 = bk.pushVert(x0, y0, z0, -nx, -ny, -nz, u0, v0, lr * 0.92f, lg * 0.92f, lb * 0.92f)
                val j1 = bk.pushVert(x1, y1, z1, -nx, -ny, -nz, u0, v1, lr * 0.92f, lg * 0.92f, lb * 0.92f)
                val j2 = bk.pushVert(x2, y2, z2, -nx, -ny, -nz, u1, v1, lr * 0.92f, lg * 0.92f, lb * 0.92f)
                val j3 = bk.pushVert(x3, y3, z3, -nx, -ny, -nz, u1, v0, lr * 0.92f, lg * 0.92f, lb * 0.92f)
                bk.pushTri(j0, j2, j1); bk.pushTri(j0, j3, j2)
            }
        }

        fun addTriW(
            mat: MatId,
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            x2: Float, y2: Float, z2: Float,
            sr: Float = 1f, sg: Float = 1f, sb: Float = 1f,
            custom: CustomWorldMat = CustomWorldMat.NONE
        ) {
            val ux = x1 - x0; val uy = y1 - y0; val uz = z1 - z0
            val vx = x2 - x0; val vy = y2 - y0; val vz = z2 - z0
            var nx = uy * vz - uz * vy
            var ny = uz * vx - ux * vz
            var nz = ux * vy - uy * vx
            val len = max(1e-5f, sqrt(nx * nx + ny * ny + nz * nz))
            nx /= len; ny /= len; nz /= len
            val bk = bucketFor(mat, custom, 3)
            val lr = lin(sr); val lg = lin(sg); val lb = lin(sb)
            val i0 = bk.pushVert(x0, y0, z0, nx, ny, nz, 0f, 1f, lr, lg, lb)
            val i1 = bk.pushVert(x1, y1, z1, nx, ny, nz, 1f, 1f, lr, lg, lb)
            val i2 = bk.pushVert(x2, y2, z2, nx, ny, nz, 0.5f, 0f, lr, lg, lb)
            bk.pushTri(i0, i1, i2)
        }

        fun addBoxW(
            mat: MatId,
            cx: Float, y0: Float, cz: Float,
            w: Float, h: Float, d: Float,
            sr: Float = 1f, sg: Float = 1f, sb: Float = 1f,
            uvScale: Float = 0.36f,
            custom: CustomWorldMat = CustomWorldMat.NONE
        ) {
            val x0 = cx - w * 0.5f; val x1 = cx + w * 0.5f
            val y1 = y0 + h
            val z0 = cz - d * 0.5f; val z1 = cz + d * 0.5f
            val uw = max(0.25f, w * uvScale)
            val ud = max(0.25f, d * uvScale)
            val vh = max(0.25f, h * uvScale)
            // +Z front
            addQuadW(mat, x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1, 0f, 0f, uw, vh, sr, sg, sb, custom)
            // -Z back
            addQuadW(mat, x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0, 0f, 0f, uw, vh, sr * 0.90f, sg * 0.90f, sb * 0.90f, custom)
            // +X right
            addQuadW(mat, x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0, 0f, 0f, ud, vh, sr * 0.95f, sg * 0.95f, sb * 0.95f, custom)
            // -X left
            addQuadW(mat, x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1, 0f, 0f, ud, vh, sr * 0.91f, sg * 0.91f, sb * 0.91f, custom)
            // +Y top
            addQuadW(mat, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, 0f, 0f, uw, ud, min(1f, sr * 1.04f), min(1f, sg * 1.04f), min(1f, sb * 1.04f), custom)
        }

        fun addRotBoxW(
            mat: MatId,
            cx: Float, y0: Float, cz: Float,
            w: Float, h: Float, d: Float,
            rotY: Float,
            sr: Float = 1f, sg: Float = 1f, sb: Float = 1f,
            uvScale: Float = 0.36f,
            custom: CustomWorldMat = CustomWorldMat.NONE
        ) {
            val c = cos(rotY); val s = sin(rotY)
            val hw = w * 0.5f; val hd = d * 0.5f
            val y1 = y0 + h
            fun wx(lx: Float, lz: Float) = cx + lx * c - lz * s
            fun wz(lx: Float, lz: Float) = cz + lx * s + lz * c
            val x00 = wx(-hw, -hd); val z00 = wz(-hw, -hd)
            val x10 = wx(hw, -hd);  val z10 = wz(hw, -hd)
            val x11 = wx(hw, hd);   val z11 = wz(hw, hd)
            val x01 = wx(-hw, hd);  val z01 = wz(-hw, hd)
            val uw = max(0.25f, w * uvScale); val ud = max(0.25f, d * uvScale); val vh = max(0.25f, h * uvScale)
            addQuadW(mat, x01, y1, z01, x01, y0, z01, x11, y0, z11, x11, y1, z11, 0f, 0f, uw, vh, sr, sg, sb, custom)
            addQuadW(mat, x10, y1, z10, x10, y0, z10, x00, y0, z00, x00, y1, z00, 0f, 0f, uw, vh, sr * 0.90f, sg * 0.90f, sb * 0.90f, custom)
            addQuadW(mat, x11, y1, z11, x11, y0, z11, x10, y0, z10, x10, y1, z10, 0f, 0f, ud, vh, sr * 0.95f, sg * 0.95f, sb * 0.95f, custom)
            addQuadW(mat, x00, y1, z00, x00, y0, z00, x01, y0, z01, x01, y1, z01, 0f, 0f, ud, vh, sr * 0.91f, sg * 0.91f, sb * 0.91f, custom)
            addQuadW(mat, x00, y1, z00, x01, y1, z01, x11, y1, z11, x10, y1, z10, 0f, 0f, uw, ud, min(1f, sr * 1.04f), min(1f, sg * 1.04f), min(1f, sb * 1.04f), custom)
        }

        fun addCylinderW(
            mat: MatId,
            cx: Float, y0: Float, cz: Float,
            radBot: Float, radTop: Float, h: Float,
            segs: Int = 8,
            sr: Float = 1f, sg: Float = 1f, sb: Float = 1f,
            capTop: Boolean = true,
            custom: CustomWorldMat = CustomWorldMat.NONE
        ) {
            val bk = bucketFor(mat, custom, (segs + 1) * 3 + 4)
            val lr = lin(sr); val lg = lin(sg); val lb = lin(sb)
            val y1 = y0 + h
            val rBot = IntArray(segs + 1)
            val rTop = IntArray(segs + 1)
            for (i in 0..segs) {
                val a = (i.toFloat() / segs) * TWO_PI
                val ca = cos(a); val sa = sin(a)
                val u = i.toFloat() / segs * 2f
                rBot[i] = bk.pushVert(cx + ca * radBot, y0, cz + sa * radBot, ca, 0.08f, sa, u, h * 0.45f, lr * 0.88f, lg * 0.88f, lb * 0.88f)
                rTop[i] = bk.pushVert(cx + ca * radTop, y1, cz + sa * radTop, ca, 0.14f, sa, u, 0f, lr, lg, lb)
            }
            for (i in 0 until segs) {
                bk.pushTri(rBot[i], rBot[i + 1], rTop[i + 1])
                bk.pushTri(rBot[i], rTop[i + 1], rTop[i])
            }
            if (capTop && radTop > 0.01f) {
                val cId = bk.pushVert(cx, y1, cz, 0f, 1f, 0f, 0.5f, 0.5f, min(1f, lr * 1.04f), min(1f, lg * 1.04f), min(1f, lb * 1.04f))
                val cap = IntArray(segs + 1)
                for (i in 0..segs) {
                    val a = (i.toFloat() / segs) * TWO_PI
                    val ca = cos(a); val sa = sin(a)
                    cap[i] = bk.pushVert(cx + ca * radTop, y1, cz + sa * radTop, 0f, 1f, 0f, 0.5f + ca * 0.4f, 0.5f + sa * 0.4f, lr, lg, lb)
                }
                for (i in 0 until segs) bk.pushTri(cId, cap[i + 1], cap[i])
            }
        }

        fun addHorizontalCylinderW(
            mat: MatId,
            cx: Float, cy: Float, cz: Float,
            rad: Float, length: Float, alongX: Boolean,
            segs: Int = 8,
            sr: Float = 1f, sg: Float = 1f, sb: Float = 1f
        ) {
            val bk = bucketFor(mat, CustomWorldMat.NONE, (segs + 1) * 2 + 4)
            val lr = lin(sr); val lg = lin(sg); val lb = lin(sb)
            val hl = length * 0.5f
            val r0 = IntArray(segs + 1)
            val r1 = IntArray(segs + 1)
            for (i in 0..segs) {
                val a = (i.toFloat() / segs) * TWO_PI
                val ca = cos(a); val sa = sin(a)
                val u = i.toFloat() / segs * 2f
                if (alongX) {
                    r0[i] = bk.pushVert(cx - hl, cy + sa * rad, cz + ca * rad, 0f, sa, ca, u, 0f, lr, lg, lb)
                    r1[i] = bk.pushVert(cx + hl, cy + sa * rad, cz + ca * rad, 0f, sa, ca, u, length * 0.5f, lr, lg, lb)
                } else {
                    r0[i] = bk.pushVert(cx + ca * rad, cy + sa * rad, cz - hl, ca, sa, 0f, u, 0f, lr, lg, lb)
                    r1[i] = bk.pushVert(cx + ca * rad, cy + sa * rad, cz + hl, ca, sa, 0f, u, length * 0.5f, lr, lg, lb)
                }
            }
            for (i in 0 until segs) {
                bk.pushTri(r0[i], r1[i + 1], r0[i + 1])
                bk.pushTri(r0[i], r1[i], r1[i + 1])
            }
            val c0 = if (alongX) bk.pushVert(cx - hl, cy, cz, -1f, 0f, 0f, 0.5f, 0.5f, lr * 0.86f, lg * 0.86f, lb * 0.86f)
            else bk.pushVert(cx, cy, cz - hl, 0f, 0f, -1f, 0.5f, 0.5f, lr * 0.86f, lg * 0.86f, lb * 0.86f)
            val c1 = if (alongX) bk.pushVert(cx + hl, cy, cz, 1f, 0f, 0f, 0.5f, 0.5f, lr * 0.94f, lg * 0.94f, lb * 0.94f)
            else bk.pushVert(cx, cy, cz + hl, 0f, 0f, 1f, 0.5f, 0.5f, lr * 0.94f, lg * 0.94f, lb * 0.94f)
            for (i in 0 until segs) {
                bk.pushTri(c0, r0[i], r0[i + 1])
                bk.pushTri(c1, r1[i + 1], r1[i])
            }
        }

        fun addEllipsoidW(
            mat: MatId,
            cx: Float, cy: Float, cz: Float,
            rx: Float, ry: Float, rz: Float,
            rings: Int = 5, segs: Int = 8,
            sr: Float = 1f, sg: Float = 1f, sb: Float = 1f
        ) {
            val bk = bucketFor(mat, CustomWorldMat.NONE, (rings + 1) * (segs + 1))
            val lr = lin(sr); val lg = lin(sg); val lb = lin(sb)
            val grid = IntArray((rings + 1) * (segs + 1))
            var ptr = 0
            for (r in 0..rings) {
                val phi = (r.toFloat() / rings) * PI.toFloat()
                val sp = sin(phi); val cp = cos(phi)
                val shade = 0.78f + 0.22f * (0.5f + 0.5f * cp)
                for (s in 0..segs) {
                    val th = (s.toFloat() / segs) * TWO_PI
                    val nx = sp * cos(th); val ny = cp; val nz = sp * sin(th)
                    grid[ptr++] = bk.pushVert(
                        cx + nx * rx, cy + ny * ry, cz + nz * rz,
                        nx, ny, nz,
                        s.toFloat() / segs, r.toFloat() / rings,
                        lr * shade, lg * shade, lb * shade
                    )
                }
            }
            val stride = segs + 1
            for (r in 0 until rings) {
                for (s in 0 until segs) {
                    val a = r * stride + s
                    val b = a + 1
                    val c = a + stride
                    val d = c + 1
                    bk.pushTri(grid[a], grid[c], grid[b])
                    bk.pushTri(grid[b], grid[c], grid[d])
                }
            }
        }

        fun addGableRoofW(
            roofMat: MatId,
            gableMat: MatId,
            cx: Float, y0: Float, cz: Float,
            w: Float, d: Float, ridgeH: Float,
            ridgeAlongX: Boolean = true,
            sr: Float = 1f, sg: Float = 1f, sb: Float = 1f,
            gr: Float = 0.94f, gg: Float = 0.90f, gb: Float = 0.82f
        ) {
            val hw = w * 0.5f; val hd = d * 0.5f
            val yTop = y0 + ridgeH
            if (ridgeAlongX) {
                // +Z slope
                addQuadW(roofMat, cx - hw, yTop, cz, cx - hw, y0, cz + hd, cx + hw, y0, cz + hd, cx + hw, yTop, cz, 0f, 0f, w * 0.35f, d * 0.35f, sr, sg, sb)
                // -Z slope
                addQuadW(roofMat, cx + hw, yTop, cz, cx + hw, y0, cz - hd, cx - hw, y0, cz - hd, cx - hw, yTop, cz, 0f, 0f, w * 0.35f, d * 0.35f, sr * 0.90f, sg * 0.90f, sb * 0.90f)
                // Gable ends
                addTriW(gableMat, cx + hw - 0.15f, y0, cz + hd - 0.15f, cx + hw - 0.15f, y0, cz - hd + 0.15f, cx + hw - 0.15f, yTop, cz, gr, gg, gb)
                addTriW(gableMat, cx - hw + 0.15f, y0, cz - hd + 0.15f, cx - hw + 0.15f, y0, cz + hd - 0.15f, cx - hw + 0.15f, yTop, cz, gr * 0.92f, gg * 0.92f, gb * 0.92f)
                addBoxW(MatId.TIMBER_DARK, cx, yTop - 0.10f, cz, w + 0.18f, 0.22f, 0.24f, 0.44f, 0.32f, 0.20f)
            } else {
                // +X slope
                addQuadW(roofMat, cx, yTop, cz + hd, cx + hw, y0, cz + hd, cx + hw, y0, cz - hd, cx, yTop, cz - hd, 0f, 0f, d * 0.35f, w * 0.35f, sr, sg, sb)
                // -X slope
                addQuadW(roofMat, cx, yTop, cz - hd, cx - hw, y0, cz - hd, cx - hw, y0, cz + hd, cx, yTop, cz + hd, 0f, 0f, d * 0.35f, w * 0.35f, sr * 0.90f, sg * 0.90f, sb * 0.90f)
                addTriW(gableMat, cx - hw + 0.15f, y0, cz + hd - 0.15f, cx + hw - 0.15f, y0, cz + hd - 0.15f, cx, yTop, cz + hd - 0.15f, gr, gg, gb)
                addTriW(gableMat, cx + hw - 0.15f, y0, cz - hd + 0.15f, cx - hw + 0.15f, y0, cz - hd + 0.15f, cx, yTop, cz - hd + 0.15f, gr * 0.92f, gg * 0.92f, gb * 0.92f)
                addBoxW(MatId.TIMBER_DARK, cx, yTop - 0.10f, cz, 0.24f, 0.22f, d + 0.18f, 0.44f, 0.32f, 0.20f)
            }
        }

        /** Terrain-conforming stone/cobble courtyard slab partitioned into smooth grid tiles. */
        fun addTerrainCourtyard(
            mat: MatId,
            halfW: Float, halfD: Float,
            cols: Int = 8, rows: Int = 6,
            sr: Float = 0.86f, sg: Float = 0.84f, sb: Float = 0.78f,
            yBias: Float = 0.055f,
            custom: CustomWorldMat = CustomWorldMat.NONE
        ) {
            val dx = (halfW * 2f) / cols
            val dz = (halfD * 2f) / rows
            for (iz in 0 until rows) {
                val lz0 = -halfD + iz * dz
                val lz1 = lz0 + dz
                for (ix in 0 until cols) {
                    val lx0 = -halfW + ix * dx
                    val lx1 = lx0 + dx
                    val y00 = groundY(lx0, lz0) + yBias
                    val y01 = groundY(lx0, lz1) + yBias
                    val y11 = groundY(lx1, lz1) + yBias
                    val y10 = groundY(lx1, lz0) + yBias
                    addQuadW(
                        mat,
                        ox + lx0, y00, oz + lz0,
                        ox + lx0, y01, oz + lz1,
                        ox + lx1, y11, oz + lz1,
                        ox + lx1, y10, oz + lz0,
                        0f, 0f, dx * 0.35f, dz * 0.35f,
                        sr, sg, sb,
                        custom = custom
                    )
                }
            }
        }

        /** Perimeter low stone/brick compound wall with gate openings on requested sides. */
        fun addCompoundPerimeter(
            wallMat: MatId,
            postMat: MatId,
            halfW: Float, halfD: Float,
            wallH: Float = 1.15f,
            gateNorth: Boolean = false,
            gateSouth: Boolean = true,
            gateEast: Boolean = false,
            gateWest: Boolean = true,
            wr: Float = 0.78f, wg: Float = 0.75f, wb: Float = 0.68f,
            pr: Float = 0.64f, pg: Float = 0.62f, pb: Float = 0.58f
        ) {
            fun wallSpanX(xA: Float, xB: Float, lz: Float) {
                val segs = max(1, ((xB - xA) / 5.5f).toInt())
                val step = (xB - xA) / segs
                for (i in 0 until segs) {
                    val cx = xA + (i + 0.5f) * step
                    val y = groundY(cx, lz)
                    addBoxW(wallMat, ox + cx, y - 0.12f, oz + lz, step + 0.08f, wallH, 0.42f, wr, wg, wb)
                    addBoxW(postMat, ox + cx, y + wallH - 0.14f, oz + lz, step + 0.14f, 0.14f, 0.52f, pr, pg, pb)
                }
            }
            fun wallSpanZ(zA: Float, zB: Float, lx: Float) {
                val segs = max(1, ((zB - zA) / 5.5f).toInt())
                val step = (zB - zA) / segs
                for (i in 0 until segs) {
                    val cz = zA + (i + 0.5f) * step
                    val y = groundY(lx, cz)
                    addBoxW(wallMat, ox + lx, y - 0.12f, oz + cz, 0.42f, wallH, step + 0.08f, wr, wg, wb)
                    addBoxW(postMat, ox + lx, y + wallH - 0.14f, oz + cz, 0.52f, 0.14f, step + 0.14f, pr, pg, pb)
                }
            }
            val gateHalf = 2.6f
            if (gateNorth) { wallSpanX(-halfW, -gateHalf, -halfD); wallSpanX(gateHalf, halfW, -halfD) }
            else wallSpanX(-halfW, halfW, -halfD)
            if (gateSouth) { wallSpanX(-halfW, -gateHalf, halfD); wallSpanX(gateHalf, halfW, halfD) }
            else wallSpanX(-halfW, halfW, halfD)
            if (gateEast) { wallSpanZ(-halfD, -gateHalf, halfW); wallSpanZ(gateHalf, halfD, halfW) }
            else wallSpanZ(-halfD, halfD, halfW)
            if (gateWest) { wallSpanZ(-halfD, -gateHalf, -halfW); wallSpanZ(gateHalf, halfD, -halfW) }
            else wallSpanZ(-halfD, halfD, -halfW)

            // 4 Corner pillars with warm glowing copper lanterns
            for (cx in floatArrayOf(-halfW, halfW)) {
                for (cz in floatArrayOf(-halfD, halfD)) {
                    val y = groundY(cx, cz)
                    addBoxW(postMat, ox + cx, y - 0.15f, oz + cz, 0.88f, wallH + 0.72f, 0.88f, pr, pg, pb)
                    addBoxW(MatId.CANVAS_COLOR, ox + cx, y + wallH + 0.56f, oz + cz, 0.42f, 0.42f, 0.42f, 0.98f, 0.86f, 0.54f)
                    addCylinderW(MatId.ROOF_COPPER, ox + cx, y + wallH + 0.98f, oz + cz, 0.36f, 0.04f, 0.32f, 4, 0.28f, 0.58f, 0.48f, capTop = false)
                }
            }
        }

        /** Ornamental timber-and-stone entrance archway along X (gate on N/S) or Z (gate on E/W). */
        fun addGateArch(
            lx: Float, lz: Float,
            alongX: Boolean,
            pillarMat: MatId,
            beamMat: MatId,
            accentR: Float, accentG: Float, accentB: Float
        ) {
            val y = groundY(lx, lz)
            val span = 2.65f
            if (alongX) {
                for (sx in floatArrayOf(-span, span)) {
                    addBoxW(pillarMat, ox + lx + sx, y - 0.12f, oz + lz, 0.92f, 3.35f, 0.92f, 0.78f, 0.76f, 0.70f)
                    addBoxW(MatId.STONE_LIGHT, ox + lx + sx, y + 3.22f, oz + lz, 1.12f, 0.22f, 1.12f, 0.84f, 0.82f, 0.76f)
                    addEllipsoidW(MatId.CANVAS_COLOR, ox + lx + sx, y + 3.68f, oz + lz, 0.34f, 0.38f, 0.34f, 4, 7, accentR, accentG, accentB)
                }
                addBoxW(beamMat, ox + lx, y + 3.12f, oz + lz, span * 2f + 1.2f, 0.36f, 0.46f, 0.44f, 0.31f, 0.19f)
                addBoxW(MatId.CANVAS_COLOR, ox + lx, y + 3.48f, oz + lz, 2.2f, 0.62f, 0.22f, accentR, accentG, accentB)
            } else {
                for (sz in floatArrayOf(-span, span)) {
                    addBoxW(pillarMat, ox + lx, y - 0.12f, oz + lz + sz, 0.92f, 3.35f, 0.92f, 0.78f, 0.76f, 0.70f)
                    addBoxW(MatId.STONE_LIGHT, ox + lx, y + 3.22f, oz + lz + sz, 1.12f, 0.22f, 1.12f, 0.84f, 0.82f, 0.76f)
                    addEllipsoidW(MatId.CANVAS_COLOR, ox + lx, y + 3.68f, oz + lz + sz, 0.34f, 0.38f, 0.34f, 4, 7, accentR, accentG, accentB)
                }
                addBoxW(beamMat, ox + lx, y + 3.12f, oz + lz, 0.46f, 0.36f, span * 2f + 1.2f, 0.44f, 0.31f, 0.19f)
                addBoxW(MatId.CANVAS_COLOR, ox + lx, y + 3.48f, oz + lz, 0.22f, 0.62f, 2.2f, accentR, accentG, accentB)
            }
        }
    }

    /**
     * Lightweight 11-float vertex buffer for articulated 1.74m worker meshes.
     * Encodes vertex-shader bone IDs into `aUv.y = 0.5f + bone * 10f` (matching MAIN_VS modes 25.0/25.6/26.0):
     *   - Bone 0: Left/Right legs & boots strictly on one side of x=0 (never aprons/belts/props!)
     *   - Bone 1: Torso, coat, belt, apron, neck, head, hat & rigid held props
     *   - Bone 2: Left arm (+X shoulder/sleeve/forearm)
     *   - Bone 3: Right arm (-X shoulder/sleeve/forearm)
     */
    class WorkerVertBuf(private val defaultBone: Int = -1) {
        var data = FloatArray(1536 * VERTEX_FLOATS)
        var size = 0

        private fun ensure(addFloats: Int) {
            val need = size + addFloats
            if (need > data.size) data = data.copyOf(max(data.size * 2, need))
        }

        fun pushTri(
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            x2: Float, y2: Float, z2: Float,
            sr: Float, sg: Float, sb: Float,
            bone: Int = -1
        ) {
            val ux = x1 - x0; val uy = y1 - y0; val uz = z1 - z0
            val vx = x2 - x0; val vy = y2 - y0; val vz = z2 - z0
            var nx = uy * vz - uz * vy
            var ny = uz * vx - ux * vz
            var nz = ux * vy - uy * vx
            val len = sqrt(nx * nx + ny * ny + nz * nz)
            if (len > 1e-6f) { nx /= len; ny /= len; nz /= len } else { nx = 0f; ny = 1f; nz = 0f }
            val lr = lin(sr); val lg = lin(sg); val lb = lin(sb)
            val resolvedBone = when {
                bone >= 0 -> bone
                defaultBone >= 0 -> defaultBone
                else -> 1
            }
            val bv = 0.5f + resolvedBone * 10f
            ensure(3 * VERTEX_FLOATS)
            fun v(px: Float, py: Float, pz: Float, u: Float) {
                data[size++] = px; data[size++] = py; data[size++] = pz
                data[size++] = nx; data[size++] = ny; data[size++] = nz
                data[size++] = u; data[size++] = bv
                data[size++] = lr; data[size++] = lg; data[size++] = lb
            }
            v(x0, y0, z0, 0f); v(x1, y1, z1, 1f); v(x2, y2, z2, 0.5f)
        }

        fun addBox(
            cx: Float, y0: Float, cz: Float, w: Float, h: Float, d: Float,
            sr: Float, sg: Float, sb: Float,
            bone: Int = -1
        ) {
            val x0 = cx - w * 0.5f; val x1 = cx + w * 0.5f
            val y1 = y0 + h
            val z0 = cz - d * 0.5f; val z1 = cz + d * 0.5f
            val resolvedBone = when {
                bone >= 0 -> bone
                defaultBone >= 0 -> defaultBone
                // Legs & Boots ONLY: strictly on one side of x=0, below hip, near leg column
                y1 <= 0.86f && kotlin.math.abs(cx) in 0.055f..0.16f && (x0 * x1 > 0f) && kotlin.math.abs(cz) <= 0.12f -> 0
                // Left Arm (+X shoulder/sleeve/forearm)
                cx >= 0.17f && y0 >= 0.80f && y1 <= 1.46f && kotlin.math.abs(cz) <= 0.22f -> 2
                // Right Arm (-X shoulder/sleeve/forearm)
                cx <= -0.17f && y0 >= 0.80f && y1 <= 1.46f && kotlin.math.abs(cz) <= 0.22f -> 3
                // Torso, Apron, Belt, Waist Quiver, Neck, Head, Hat & Rigid Props -> Bone 1
                else -> 1
            }
            fun q(ax: Float, ay: Float, az: Float, bx: Float, by: Float, bz: Float, dx: Float, dy: Float, dz: Float, ex: Float, ey: Float, ez: Float, m: Float) {
                pushTri(ax, ay, az, bx, by, bz, dx, dy, dz, sr * m, sg * m, sb * m, resolvedBone)
                pushTri(ax, ay, az, dx, dy, dz, ex, ey, ez, sr * m, sg * m, sb * m, resolvedBone)
            }
            q(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 1.00f)
            q(x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 0.90f)
            q(x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, 0.95f)
            q(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, 0.88f)
            q(x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, 1.05f)
        }

        fun toArray(): FloatArray = data.copyOf(size)
    }
}
