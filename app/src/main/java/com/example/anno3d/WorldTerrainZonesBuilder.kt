package com.example.anno3d

import java.util.concurrent.Callable
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.Future
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class WorldTerrainZonesData(
    val matChunks: List<WorldMatChunk>,
    val shadowVerts: FloatArray,
    val inlandWaterVerts: FloatArray
)

/**
 * Builds 6 ultra-precision Anno 1800 terrain zones encircling the Aurelia Valley:
 * 1. 깊은 숲 (Ancient Oak & Conifer Forest + Woodcutter's Cabin, Log Piles & Fallen Mossy Timber)
 * 2. 철광산 (Iron Mine + Timber Tunnel Portal, Narrow-Gauge Rails, Ore Minecarts, Hoist Headframe & Smelter)
 * 3. 야생화 초원 (Wildflower Meadow + Swaying 3D Grass Tufts, Multi-Color Wildflowers, Split-Oak Fences & Hay Bales)
 * 4. 에메랄드 호수 (Emerald Lake + High-Res Animated Water, Wooden Fishing Pier, Rowboats, Boathouse & Reeds)
 * 5. 아우렐리아 강 (Winding Valley River + Flowing Water, 3-Arch European Stone Bridge & Turning River Watermill)
 * 6. 화강암 석산 (Granite Stone Quarry + Layered Granite Crags, Ashlar Block Stacks, Derrick Crane & Mountain Pines)
 *
 * Uses the EXACT locked central village PBR materials (MatId) & WorldForestBuilder flora so close-up
 * graphical fidelity matches the locked Anno 1800 village 1:1 without modifying the central village.
 */
object WorldTerrainZonesBuilder {

    private const val VERTEX_FLOATS = 11
    private const val TWO_PI = (PI * 2.0).toFloat()
    private const val MAX_VERTS_PER_CHUNK = 24000

    private val OAK_PAL = arrayOf(
        floatArrayOf(0.96f, 1.00f, 0.88f),
        floatArrayOf(0.86f, 0.94f, 0.82f),
        floatArrayOf(1.04f, 1.00f, 0.82f),
        floatArrayOf(0.82f, 0.92f, 0.84f),
        floatArrayOf(1.00f, 1.02f, 0.86f)
    )
    private val CONIFER_PAL = arrayOf(
        floatArrayOf(0.82f, 0.94f, 0.84f),
        floatArrayOf(0.74f, 0.88f, 0.80f),
        floatArrayOf(0.90f, 0.98f, 0.86f)
    )

    private val SRGB_TO_LIN_LUT = FloatArray(257) { i -> (i / 256f).pow(2.2f) }

    private fun lin(c: Float): Float {
        if (c <= 0f) return 0f
        if (c >= 1f) return 1f
        val f = c * 256f
        val i = f.toInt()
        val v0 = SRGB_TO_LIN_LUT[i]
        return v0 + (SRGB_TO_LIN_LUT[i + 1] - v0) * (f - i)
    }

    private fun terrainY(x: Float, z: Float): Float = WorldGeography.renderedTerrainY(x, z)

    // =========================================================================
    // LIGHTWEIGHT INDEXED MESH & SHADOW BUILDERS (SHORT-INDEX SAFE)
    // =========================================================================
    private class ZoneMeshBuilder {
        private class Bucket(val mat: MatId, val custom: CustomWorldMat) {
            var verts = FloatArray(256 * VERTEX_FLOATS)
            var vertCount = 0
            var indices = ShortArray(512)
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
                indices[idxCount++] = a.toShort()
                indices[idxCount++] = b.toShort()
                indices[idxCount++] = c.toShort()
            }

            fun flushTo(out: MutableList<WorldMatChunk>) {
                if (idxCount <= 0) return
                val cx = (minX + maxX) * 0.5f
                val cy = (minY + maxY) * 0.5f
                val cz = (minZ + maxZ) * 0.5f
                val dx = (maxX - minX) * 0.5f
                val dy = (maxY - minY) * 0.5f
                val dz = (maxZ - minZ) * 0.5f
                val rad = sqrt(dx * dx + dy * dy + dz * dz) + 2f
                out.add(
                    WorldMatChunk(
                        mat = mat,
                        verts = verts.copyOf(vertCount * VERTEX_FLOATS),
                        indices = indices.copyOf(idxCount),
                        cx = cx, cy = cy, cz = cz, radius = rad,
                        customMat = custom
                    )
                )
                vertCount = 0; idxCount = 0
                minX = Float.POSITIVE_INFINITY; maxX = Float.NEGATIVE_INFINITY
                minY = Float.POSITIVE_INFINITY; maxY = Float.NEGATIVE_INFINITY
                minZ = Float.POSITIVE_INFINITY; maxZ = Float.NEGATIVE_INFINITY
            }
        }

        private val buckets = HashMap<Long, Bucket>(24)
        private val finished = ArrayList<WorldMatChunk>(48)

        private fun bucket(mat: MatId, custom: CustomWorldMat = CustomWorldMat.NONE, addV: Int = 32): Bucket {
            val key = (mat.ordinal.toLong() shl 4) or custom.ordinal.toLong()
            val b = buckets.getOrPut(key) { Bucket(mat, custom) }
            if (b.vertCount + addV > MAX_VERTS_PER_CHUNK) {
                b.flushTo(finished)
            }
            return b
        }

        fun flushZone() {
            for (b in buckets.values) b.flushTo(finished)
        }

        fun build(): List<WorldMatChunk> {
            flushZone()
            return finished
        }

        fun addQuad(
            mat: MatId,
            x0: Float, y0: Float, z0: Float, u0: Float, v0: Float,
            x1: Float, y1: Float, z1: Float, u1: Float, v1: Float,
            x2: Float, y2: Float, z2: Float, u2: Float, v2: Float,
            x3: Float, y3: Float, z3: Float, u3: Float, v3: Float,
            nx: Float, ny: Float, nz: Float,
            r: Float = 1f, g: Float = 1f, b: Float = 1f,
            custom: CustomWorldMat = CustomWorldMat.NONE,
            doubleSided: Boolean = false
        ) {
            val bk = bucket(mat, custom, if (doubleSided) 8 else 4)
            bk.ensure(if (doubleSided) 8 else 4, if (doubleSided) 12 else 6)
            val lr = lin(r); val lg = lin(g); val lb = lin(b)
            val i0 = bk.pushVert(x0, y0, z0, nx, ny, nz, u0, v0, lr, lg, lb)
            val i1 = bk.pushVert(x1, y1, z1, nx, ny, nz, u1, v1, lr, lg, lb)
            val i2 = bk.pushVert(x2, y2, z2, nx, ny, nz, u2, v2, lr, lg, lb)
            val i3 = bk.pushVert(x3, y3, z3, nx, ny, nz, u3, v3, lr, lg, lb)
            bk.pushTri(i0, i1, i2); bk.pushTri(i0, i2, i3)
            if (doubleSided) {
                val j0 = bk.pushVert(x0, y0, z0, -nx, -ny, -nz, u0, v0, lr, lg, lb)
                val j1 = bk.pushVert(x1, y1, z1, -nx, -ny, -nz, u1, v1, lr, lg, lb)
                val j2 = bk.pushVert(x2, y2, z2, -nx, -ny, -nz, u2, v2, lr, lg, lb)
                val j3 = bk.pushVert(x3, y3, z3, -nx, -ny, -nz, u3, v3, lr, lg, lb)
                bk.pushTri(j0, j2, j1); bk.pushTri(j0, j3, j2)
            }
        }

        fun addTri(
            mat: MatId,
            x0: Float, y0: Float, z0: Float, u0: Float, v0: Float,
            x1: Float, y1: Float, z1: Float, u1: Float, v1: Float,
            x2: Float, y2: Float, z2: Float, u2: Float, v2: Float,
            r: Float = 1f, g: Float = 1f, b: Float = 1f,
            custom: CustomWorldMat = CustomWorldMat.NONE
        ) {
            val ux = x1 - x0; val uy = y1 - y0; val uz = z1 - z0
            val vx = x2 - x0; val vy = y2 - y0; val vz = z2 - z0
            var nx = uy * vz - uz * vy
            var ny = uz * vx - ux * vz
            var nz = ux * vy - uy * vx
            val len = max(1e-5f, sqrt(nx * nx + ny * ny + nz * nz))
            nx /= len; ny /= len; nz /= len
            val bk = bucket(mat, custom, 3)
            bk.ensure(3, 3)
            val lr = lin(r); val lg = lin(g); val lb = lin(b)
            val i0 = bk.pushVert(x0, y0, z0, nx, ny, nz, u0, v0, lr, lg, lb)
            val i1 = bk.pushVert(x1, y1, z1, nx, ny, nz, u1, v1, lr, lg, lb)
            val i2 = bk.pushVert(x2, y2, z2, nx, ny, nz, u2, v2, lr, lg, lb)
            bk.pushTri(i0, i1, i2)
        }

        /** Rotated 3D box centered horizontally at (cx, cz), base at y0, height h. */
        fun addRotBox(
            mat: MatId,
            cx: Float, y0: Float, cz: Float,
            w: Float, h: Float, d: Float,
            rotY: Float = 0f,
            r: Float = 1f, g: Float = 1f, b: Float = 1f,
            uvScale: Float = 0.35f,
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
            val uw = w * uvScale; val ud = d * uvScale; val vh = h * uvScale

            // Front (+Z local)
            addQuad(mat, x01, y0, z01, 0f, vh, x11, y0, z11, uw, vh, x11, y1, z11, uw, 0f, x01, y1, z01, 0f, 0f, -s, 0f, c, r, g, b, custom)
            // Back (-Z local)
            addQuad(mat, x10, y0, z10, 0f, vh, x00, y0, z00, uw, vh, x00, y1, z00, uw, 0f, x10, y1, z10, 0f, 0f, s, 0f, -c, r * 0.90f, g * 0.90f, b * 0.90f, custom)
            // Right (+X local)
            addQuad(mat, x11, y0, z11, 0f, vh, x10, y0, z10, ud, vh, x10, y1, z10, ud, 0f, x11, y1, z11, 0f, 0f, c, 0f, s, r * 0.95f, g * 0.95f, b * 0.95f, custom)
            // Left (-X local)
            addQuad(mat, x00, y0, z00, 0f, vh, x01, y0, z01, ud, vh, x01, y1, z01, ud, 0f, x00, y1, z00, 0f, 0f, -c, 0f, -s, r * 0.92f, g * 0.92f, b * 0.92f, custom)
            // Top (+Y)
            addQuad(mat, x00, y1, z00, 0f, 0f, x01, y1, z01, 0f, ud, x11, y1, z11, uw, ud, x10, y1, z10, uw, 0f, 0f, 1f, 0f, min(1f, r * 1.04f), min(1f, g * 1.04f), min(1f, b * 1.04f), custom)
        }

        /** Arbitrarily oriented 3D beam from P0 to P1 with square cross-section thickness. */
        fun addBeam(
            mat: MatId,
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            thick: Float,
            r: Float = 1f, g: Float = 1f, b: Float = 1f
        ) {
            val dx = x1 - x0; val dy = y1 - y0; val dz = z1 - z0
            val len = max(1e-4f, sqrt(dx * dx + dy * dy + dz * dz))
            val fx = dx / len; val fy = dy / len; val fz = dz / len
            // Side vector perpendicular to beam
            var ux = 0f; var uy = 1f; var uz = 0f
            if (abs(fy) > 0.92f) { ux = 1f; uy = 0f; uz = 0f }
            var rx = fy * uz - fz * uy
            var ry = fz * ux - fx * uz
            var rz = fx * uy - fy * ux
            val rLen = max(1e-5f, sqrt(rx * rx + ry * ry + rz * rz))
            rx /= rLen; ry /= rLen; rz /= rLen
            val vx = ry * fz - rz * fy
            val vy = rz * fx - rx * fz
            val vz = rx * fy - ry * fx
            val ht = thick * 0.5f

            val px0 = FloatArray(4); val py0 = FloatArray(4); val pz0 = FloatArray(4)
            val px1 = FloatArray(4); val py1 = FloatArray(4); val pz1 = FloatArray(4)
            val sx = floatArrayOf(-1f, 1f, 1f, -1f)
            val sy = floatArrayOf(-1f, -1f, 1f, 1f)
            for (k in 0..3) {
                val ox = rx * sx[k] * ht + vx * sy[k] * ht
                val oy = ry * sx[k] * ht + vy * sy[k] * ht
                val oz = rz * sx[k] * ht + vz * sy[k] * ht
                px0[k] = x0 + ox; py0[k] = y0 + oy; pz0[k] = z0 + oz
                px1[k] = x1 + ox; py1[k] = y1 + oy; pz1[k] = z1 + oz
            }
            val ul = len * 0.45f
            for (k in 0..3) {
                val n = (k + 1) and 3
                val ex = px0[n] - px0[k]; val ey = py0[n] - py0[k]; val ez = pz0[n] - pz0[k]
                var nmx = ey * fz - ez * fy
                var nmy = ez * fx - ex * fz
                var nmz = ex * fy - ey * fx
                val nl = max(1e-5f, sqrt(nmx * nmx + nmy * nmy + nmz * nmz))
                nmx /= nl; nmy /= nl; nmz /= nl
                addQuad(
                    mat,
                    px0[k], py0[k], pz0[k], 0f, 0f,
                    px0[n], py0[n], pz0[n], 0.35f, 0f,
                    px1[n], py1[n], pz1[n], 0.35f, ul,
                    px1[k], py1[k], pz1[k], 0f, ul,
                    nmx, nmy, nmz, r, g, b
                )
            }
        }

        /** Vertical tapered or straight cylinder (posts, pilings, logs, stacks, hay bales). */
        fun addCylinder(
            mat: MatId,
            cx: Float, y0: Float, cz: Float,
            radBot: Float, radTop: Float, h: Float,
            segs: Int = 8,
            r: Float = 1f, g: Float = 1f, b: Float = 1f,
            capTop: Boolean = true
        ) {
            val bk = bucket(mat, CustomWorldMat.NONE, (segs + 1) * 3)
            val lr = lin(r); val lg = lin(g); val lb = lin(b)
            val y1 = y0 + h
            val ringBot = IntArray(segs + 1)
            val ringTop = IntArray(segs + 1)
            bk.ensure((segs + 1) * 2 + (if (capTop) segs + 2 else 0), segs * 6 + (if (capTop) segs * 3 else 0))
            for (i in 0..segs) {
                val a = (i.toFloat() / segs) * TWO_PI
                val ca = cos(a); val sa = sin(a)
                val u = i.toFloat() / segs * 2f
                ringBot[i] = bk.pushVert(cx + ca * radBot, y0, cz + sa * radBot, ca, 0.08f, sa, u, h * 0.45f, lr * 0.88f, lg * 0.88f, lb * 0.88f)
                ringTop[i] = bk.pushVert(cx + ca * radTop, y1, cz + sa * radTop, ca, 0.14f, sa, u, 0f, lr, lg, lb)
            }
            for (i in 0 until segs) {
                bk.pushTri(ringBot[i], ringBot[i + 1], ringTop[i + 1])
                bk.pushTri(ringBot[i], ringTop[i + 1], ringTop[i])
            }
            if (capTop && radTop > 0.01f) {
                val center = bk.pushVert(cx, y1, cz, 0f, 1f, 0f, 0.5f, 0.5f, lr * 1.05f, lg * 1.05f, lb * 1.05f)
                val capIds = IntArray(segs + 1)
                for (i in 0..segs) {
                    val a = (i.toFloat() / segs) * TWO_PI
                    val ca = cos(a); val sa = sin(a)
                    capIds[i] = bk.pushVert(cx + ca * radTop, y1, cz + sa * radTop, 0f, 1f, 0f, 0.5f + ca * 0.4f, 0.5f + sa * 0.4f, lr, lg, lb)
                }
                for (i in 0 until segs) {
                    bk.pushTri(center, capIds[i + 1], capIds[i])
                }
            }
        }

        /** Horizontal timber log / hay bale lying along angle rotY. */
        fun addHorizontalCylinder(
            mat: MatId,
            cx: Float, cy: Float, cz: Float,
            rad: Float, length: Float, rotY: Float,
            segs: Int = 7,
            r: Float = 1f, g: Float = 1f, b: Float = 1f
        ) {
            val bk = bucket(mat, CustomWorldMat.NONE, (segs + 1) * 4 + 4)
            val lr = lin(r); val lg = lin(g); val lb = lin(b)
            val fx = cos(rotY); val fz = sin(rotY)
            val sx = -fz; val sz = fx
            val hl = length * 0.5f
            val r0 = IntArray(segs + 1)
            val r1 = IntArray(segs + 1)
            bk.ensure((segs + 1) * 4 + 2, segs * 12)
            for (i in 0..segs) {
                val a = (i.toFloat() / segs) * TWO_PI
                val ca = cos(a); val sa = sin(a)
                val nx = sx * ca; val ny = sa; val nz = sz * ca
                val ox = nx * rad; val oy = ny * rad; val oz = nz * rad
                val u = i.toFloat() / segs * 2f
                r0[i] = bk.pushVert(cx - fx * hl + ox, cy + oy, cz - fz * hl + oz, nx, ny, nz, u, 0f, lr, lg, lb)
                r1[i] = bk.pushVert(cx + fx * hl + ox, cy + oy, cz + fz * hl + oz, nx, ny, nz, u, length * 0.45f, lr, lg, lb)
            }
            for (i in 0 until segs) {
                bk.pushTri(r0[i], r1[i + 1], r0[i + 1])
                bk.pushTri(r0[i], r1[i], r1[i + 1])
            }
            // End caps
            val c0 = bk.pushVert(cx - fx * hl, cy, cz - fz * hl, -fx, 0f, -fz, 0.5f, 0.5f, lr * 0.86f, lg * 0.86f, lb * 0.86f)
            val c1 = bk.pushVert(cx + fx * hl, cy, cz + fz * hl, fx, 0f, fz, 0.5f, 0.5f, lr * 0.94f, lg * 0.94f, lb * 0.94f)
            for (i in 0 until segs) {
                bk.pushTri(c0, r0[i], r0[i + 1])
                bk.pushTri(c1, r1[i + 1], r1[i])
            }
        }

        /** Authentic gabled European pitched roof with eaves overhang & gable end fills. */
        fun addPitchedRoof(
            roofMat: MatId,
            gableMat: MatId,
            cx: Float, yBase: Float, cz: Float,
            w: Float, d: Float, ridgeH: Float,
            rotY: Float,
            rRoof: Float = 1f, gRoof: Float = 1f, bRoof: Float = 1f,
            rGable: Float = 0.95f, gGable: Float = 0.93f, bGable: Float = 0.88f
        ) {
            val c = cos(rotY); val s = sin(rotY)
            fun wx(lx: Float, lz: Float) = cx + lx * c - lz * s
            fun wz(lx: Float, lz: Float) = cz + lx * s + lz * c
            val hw = w * 0.5f; val hd = d * 0.5f
            val oh = 0.55f
            val yTop = yBase + ridgeH
            val slopeLen = sqrt((hd + oh) * (hd + oh) + ridgeH * ridgeH)
            val ny = (hd + oh) / slopeLen
            val nzLocal = ridgeH / slopeLen

            // Front roof slope (+Z)
            addQuad(
                roofMat,
                wx(-hw - oh, hd + oh), yBase - 0.16f, wz(-hw - oh, hd + oh), 0f, slopeLen * 0.42f,
                wx(hw + oh, hd + oh), yBase - 0.16f, wz(hw + oh, hd + oh), (w + oh * 2f) * 0.42f, slopeLen * 0.42f,
                wx(hw + oh, 0f), yTop, wz(hw + oh, 0f), (w + oh * 2f) * 0.42f, 0f,
                wx(-hw - oh, 0f), yTop, wz(-hw - oh, 0f), 0f, 0f,
                -s * nzLocal, ny, c * nzLocal, rRoof, gRoof, bRoof
            )
            // Back roof slope (-Z)
            addQuad(
                roofMat,
                wx(hw + oh, -hd - oh), yBase - 0.16f, wz(hw + oh, -hd - oh), 0f, slopeLen * 0.42f,
                wx(-hw - oh, -hd - oh), yBase - 0.16f, wz(-hw - oh, -hd - oh), (w + oh * 2f) * 0.42f, slopeLen * 0.42f,
                wx(-hw - oh, 0f), yTop, wz(-hw - oh, 0f), (w + oh * 2f) * 0.42f, 0f,
                wx(hw + oh, 0f), yTop, wz(hw + oh, 0f), 0f, 0f,
                s * nzLocal, ny, -c * nzLocal, rRoof * 0.92f, gRoof * 0.92f, bRoof * 0.92f
            )
            // Gable end triangles
            addTri(
                gableMat,
                wx(hw, hd), yBase, wz(hw, hd), 0f, 1f,
                wx(hw, -hd), yBase, wz(hw, -hd), 1f, 1f,
                wx(hw, 0f), yTop, wz(hw, 0f), 0.5f, 0f,
                rGable, gGable, bGable
            )
            addTri(
                gableMat,
                wx(-hw, -hd), yBase, wz(-hw, -hd), 0f, 1f,
                wx(-hw, hd), yBase, wz(-hw, hd), 1f, 1f,
                wx(-hw, 0f), yTop, wz(-hw, 0f), 0.5f, 0f,
                rGable * 0.92f, gGable * 0.92f, bGable * 0.92f
            )
            // Ridge cap timber
            addRotBox(MatId.TIMBER_DARK, cx, yTop - 0.10f, cz, w + oh * 2.05f, 0.24f, 0.26f, rotY, 0.85f, 0.82f, 0.78f)
        }

        /** Emits a crisp flat-shaded quad with exact geometric normal computed from its 3D corners. */
        fun addQuadAutoNormal(
            mat: MatId,
            x0: Float, y0: Float, z0: Float, u0: Float, v0: Float,
            x1: Float, y1: Float, z1: Float, u1: Float, v1: Float,
            x2: Float, y2: Float, z2: Float, u2: Float, v2: Float,
            x3: Float, y3: Float, z3: Float, u3: Float, v3: Float,
            r: Float = 1f, g: Float = 1f, b: Float = 1f,
            custom: CustomWorldMat = CustomWorldMat.NONE
        ) {
            val ux = x1 - x0; val uy = y1 - y0; val uz = z1 - z0
            val vx = x2 - x0; val vy = y2 - y0; val vz = z2 - z0
            var nx = uy * vz - uz * vy
            var ny = uz * vx - ux * vz
            var nz = ux * vy - uy * vx
            val len = max(1e-5f, sqrt(nx * nx + ny * ny + nz * nz))
            nx /= len; ny /= len; nz /= len
            addQuad(mat, x0, y0, z0, u0, v0, x1, y1, z1, u1, v1, x2, y2, z2, u2, v2, x3, y3, z3, u3, v3, nx, ny, nz, r, g, b, custom)
        }

        /**
         * Emits a weathered-stone quad whose vertex normals blend the crisp geometric face normal
         * with per-corner smooth reference normals (`flatBlend` ~0.55..0.60 avoids both smooth clay
         * shading AND harsh low-poly origami edges!).
         */
        fun addQuadBlendedNormal(
            mat: MatId,
            x0: Float, y0: Float, z0: Float, u0: Float, v0: Float, snx0: Float, sny0: Float, snz0: Float,
            x1: Float, y1: Float, z1: Float, u1: Float, v1: Float, snx1: Float, sny1: Float, snz1: Float,
            x2: Float, y2: Float, z2: Float, u2: Float, v2: Float, snx2: Float, sny2: Float, snz2: Float,
            x3: Float, y3: Float, z3: Float, u3: Float, v3: Float, snx3: Float, sny3: Float, snz3: Float,
            flatBlend: Float,
            r: Float, g: Float, b: Float
        ) {
            val ux = x1 - x0; val uy = y1 - y0; val uz = z1 - z0
            val vx = x2 - x0; val vy = y2 - y0; val vz = z2 - z0
            var fnx = uy * vz - uz * vy
            var fny = uz * vx - ux * vz
            var fnz = ux * vy - uy * vx
            val flen = max(1e-5f, sqrt(fnx * fnx + fny * fny + fnz * fnz))
            fnx /= flen; fny /= flen; fnz /= flen

            val sb = 1f - flatBlend
            fun pushBlended(bk: Bucket, px: Float, py: Float, pz: Float, u: Float, v: Float, sx: Float, sy: Float, sz: Float, lr: Float, lg: Float, lb: Float): Int {
                var nx = fnx * flatBlend + sx * sb
                var ny = fny * flatBlend + sy * sb
                var nz = fnz * flatBlend + sz * sb
                val l = max(1e-5f, sqrt(nx * nx + ny * ny + nz * nz))
                return bk.pushVert(px, py, pz, nx / l, ny / l, nz / l, u, v, lr, lg, lb)
            }
            val bk = bucket(mat, CustomWorldMat.NONE, 4)
            bk.ensure(4, 6)
            val lr = lin(r); val lg = lin(g); val lb = lin(b)
            val i0 = pushBlended(bk, x0, y0, z0, u0, v0, snx0, sny0, snz0, lr, lg, lb)
            val i1 = pushBlended(bk, x1, y1, z1, u1, v1, snx1, sny1, snz1, lr, lg, lb)
            val i2 = pushBlended(bk, x2, y2, z2, u2, v2, snx2, sny2, snz2, lr, lg, lb)
            val i3 = pushBlended(bk, x3, y3, z3, u3, v3, snx3, sny3, snz3, lr, lg, lb)
            bk.pushTri(i0, i1, i2); bk.pushTri(i0, i2, i3)
        }

        /**
         * Natural semi-weathered granite rock outcrop / boulder (balanced between smooth clay and sharp low-poly!).
         * Uses 9 irregular geological sides, 4 sculpted vertical contours (flared skirt -> sheer face ->
         * weathered bevel shoulder -> chiseled uneven crest), and 55/45 blended stone normals.
         */
        fun addSculptedCrag(
            cx: Float, y0: Float, cz: Float,
            rx: Float, h: Float, rz: Float,
            rotY: Float,
            seed: Int,
            r: Float, g: Float, b: Float,
            mat: MatId = MatId.STONE_LIGHT,
            sides: Int = 9
        ) {
            val rRng = FastRng(seed * 9187 + 13)
            val c = cos(rotY); val s = sin(rotY)

            val bx = FloatArray(sides); val by = FloatArray(sides); val bz = FloatArray(sides)
            val lxA = FloatArray(sides); val lyA = FloatArray(sides); val lzA = FloatArray(sides)
            val uxA = FloatArray(sides); val uyA = FloatArray(sides); val uzA = FloatArray(sides)
            val tx = FloatArray(sides); val ty = FloatArray(sides); val tz = FloatArray(sides)
            val rnx = FloatArray(sides); val rnz = FloatArray(sides)

            val tiltX = (rRng.nextFloat() - 0.5f) * 0.22f
            val tiltZ = (rRng.nextFloat() - 0.5f) * 0.22f
            val shearX = (rRng.nextFloat() - 0.5f) * rx * 0.18f
            val shearZ = (rRng.nextFloat() - 0.5f) * rz * 0.18f

            for (i in 0 until sides) {
                val ang = (i.toFloat() / sides) * TWO_PI + (rRng.nextFloat() - 0.5f) * 0.20f
                // Softly correlated natural geological outline (avoids jagged star spikes!)
                val jitter = 0.80f + 0.14f * sin(ang * 2f + seed * 0.7f) + 0.08f * cos(ang * 3f - seed * 1.1f) + (rRng.nextFloat() - 0.5f) * 0.16f
                val lx = cos(ang) * rx * jitter
                val lz = sin(ang) * rz * jitter
                bx[i] = cx + lx * c - lz * s
                bz[i] = cz + lx * s + lz * c
                by[i] = y0 - 0.9f

                val dx = (bx[i] - cx) / max(0.2f, rx)
                val dz = (bz[i] - cz) / max(0.2f, rz)
                val rl = max(1e-4f, sqrt(dx * dx + dz * dz))
                rnx[i] = dx / rl; rnz[i] = dz / rl

                val s1 = 0.86f + (rRng.nextFloat() - 0.5f) * 0.12f
                lxA[i] = cx + (bx[i] - cx) * s1 + shearX * 0.30f
                lzA[i] = cz + (bz[i] - cz) * s1 + shearZ * 0.30f
                lyA[i] = y0 + h * (0.38f + (rRng.nextFloat() - 0.5f) * 0.10f)

                val s2 = 0.66f + (rRng.nextFloat() - 0.5f) * 0.12f
                uxA[i] = cx + (bx[i] - cx) * s2 + shearX * 0.68f
                uzA[i] = cz + (bz[i] - cz) * s2 + shearZ * 0.68f
                uyA[i] = y0 + h * (0.72f + (rRng.nextFloat() - 0.5f) * 0.10f)

                val s3 = 0.44f + (rRng.nextFloat() - 0.5f) * 0.10f
                tx[i] = cx + (bx[i] - cx) * s3 + shearX
                tz[i] = cz + (bz[i] - cz) * s3 + shearZ
                val relX = (tx[i] - cx) / max(0.2f, rx)
                val relZ = (tz[i] - cz) / max(0.2f, rz)
                ty[i] = y0 + h * (0.94f + relX * tiltX + relZ * tiltZ + (rRng.nextFloat() - 0.5f) * 0.04f)
            }

            val uvS = 0.24f
            for (i in 0 until sides) {
                val n = (i + 1) % sides
                val fVar1 = 0.88f + rRng.nextFloat() * 0.10f
                val fVar2 = 0.93f + rRng.nextFloat() * 0.10f
                val fVar3 = 0.98f + rRng.nextFloat() * 0.08f
                val edgeLen = hypot(bx[n] - bx[i], bz[n] - bz[i]) * uvS
                val h1 = h * 0.38f * uvS
                val h2 = h * 0.34f * uvS
                val h3 = h * 0.26f * uvS

                // Contour 1: Lower rock skirt (54% flat / 46% smooth)
                addQuadBlendedNormal(
                    mat,
                    bx[n], by[n], bz[n], 0f, h1, rnx[n] * 0.95f, 0.22f, rnz[n] * 0.95f,
                    bx[i], by[i], bz[i], edgeLen, h1, rnx[i] * 0.95f, 0.22f, rnz[i] * 0.95f,
                    lxA[i], lyA[i], lzA[i], edgeLen, 0f, rnx[i] * 0.90f, 0.38f, rnz[i] * 0.90f,
                    lxA[n], lyA[n], lzA[n], 0f, 0f, rnx[n] * 0.90f, 0.38f, rnz[n] * 0.90f,
                    0.54f, r * fVar1 * 0.90f, g * fVar1 * 0.90f, b * fVar1 * 0.90f
                )
                // Contour 2: Main weathered granite cliff mid-face
                addQuadBlendedNormal(
                    mat,
                    lxA[n], lyA[n], lzA[n], 0f, h2, rnx[n] * 0.88f, 0.40f, rnz[n] * 0.88f,
                    lxA[i], lyA[i], lzA[i], edgeLen, h2, rnx[i] * 0.88f, 0.40f, rnz[i] * 0.88f,
                    uxA[i], uyA[i], uzA[i], edgeLen * 0.85f, 0f, rnx[i] * 0.72f, 0.65f, rnz[i] * 0.72f,
                    uxA[n], uyA[n], uzA[n], 0f, 0f, rnx[n] * 0.72f, 0.65f, rnz[n] * 0.72f,
                    0.56f, min(1f, r * fVar2), min(1f, g * fVar2), min(1f, b * fVar2)
                )
                // Contour 3: Weathered beveled upper shoulder rolling softly into crown
                addQuadBlendedNormal(
                    mat,
                    uxA[n], uyA[n], uzA[n], 0f, h3, rnx[n] * 0.70f, 0.68f, rnz[n] * 0.70f,
                    uxA[i], uyA[i], uzA[i], edgeLen * 0.82f, h3, rnx[i] * 0.70f, 0.68f, rnz[i] * 0.70f,
                    tx[i], ty[i], tz[i], edgeLen * 0.48f, 0f, rnx[i] * 0.42f, 0.90f, rnz[i] * 0.42f,
                    tx[n], ty[n], tz[n], 0f, 0f, rnx[n] * 0.42f, 0.90f, rnz[n] * 0.42f,
                    0.50f, min(1f, r * fVar3), min(1f, g * fVar3), min(1f, b * fVar3)
                )
            }
            // Gently domed-chiseled weathered crown cap (CCW +Y upward normal!)
            var capCx = 0f; var capCy = 0f; var capCz = 0f
            for (i in 0 until sides) { capCx += tx[i]; capCy += ty[i]; capCz += tz[i] }
            capCx /= sides; capCy = capCy / sides + h * 0.045f; capCz /= sides
            for (i in 0 until sides) {
                val n = (i + 1) % sides
                val topVar = 1.01f + rRng.nextFloat() * 0.06f
                addTri(
                    mat,
                    tx[n], ty[n], tz[n], 0f, 0f,
                    tx[i], ty[i], tz[i], 0.8f, 0f,
                    capCx, capCy, capCz, 0.4f, 0.8f,
                    min(1f, r * topVar), min(1f, g * topVar), min(1f, b * topVar)
                )
            }
        }

        /**
         * Natural weathered stepped granite quarry face with 5-column gently undulating cleaved slabs,
         * sloped natural rock batter (~24°), chamfered weathered top lip bevel (NO razor-90° concrete box corners!),
         * tapered rocky side shoulders, and blended stone normals.
         */
        fun addQuarryBenchBlock(
            cx: Float, yBase: Float, cz: Float,
            faceW: Float, height: Float, depth: Float,
            fx: Float, fz: Float, rx: Float, rz: Float,
            seed: Int,
            baseShade: Float,
            addDrillGrooves: Boolean = true,
            tintR: Float = 1f,
            tintG: Float = 1f,
            tintB: Float = 1f,
            rustVeins: Float = 0f,
            cols: Int = 5
        ) {
            val rRng = FastRng(seed * 7919 + 31)
            fun wx(u: Float, v: Float) = cx + u * fx + v * rx
            fun wz(u: Float, v: Float) = cz + u * fz + v * rz

            val tiers = 2
            val halfW = faceW * 0.5f
            val uBack = depth

            // Smooth organic rock undulation along the bench face (avoids rigid flat brick wall!)
            val colU = FloatArray(cols + 1) { i ->
                val t = i.toFloat() / cols
                val arch = sin(t * PI.toFloat()) * -0.95f
                val jitter = if (i == 0 || i == cols) 0.55f else (rRng.nextFloat() - 0.5f) * 1.15f
                arch + jitter
            }

            var curY = yBase
            var curUOffset = 0f
            var curHalfW = halfW
            for (t in 0 until tiers) {
                val isTopTier = (t == tiers - 1)
                val tierH = if (isTopTier) height * 0.44f else height * 0.56f
                val bevelH = min(0.85f, tierH * 0.16f)
                val faceTopY = curY + tierH - bevelH
                val nextY = curY + tierH
                // Natural weathered rock batter leaning softly back into the mountain
                val batter = tierH * (0.24f + rRng.nextFloat() * 0.08f)
                val nextUOffset = curUOffset + batter
                val bevelUOffset = nextUOffset + 0.72f
                val nextHalfW = curHalfW * 0.90f // gently taper sides so corners never look boxy!
                val tierShade = baseShade * (0.88f + t * 0.07f)

                for (ci in 0 until cols) {
                    val f0 = (ci.toFloat() / cols) * 2f - 1f
                    val f1 = ((ci + 1).toFloat() / cols) * 2f - 1f
                    val vBot0 = f0 * curHalfW; val vBot1 = f1 * curHalfW
                    val vTop0 = f0 * nextHalfW; val vTop1 = f1 * nextHalfW
                    val uBot0 = curUOffset + colU[ci]
                    val uBot1 = curUOffset + colU[ci + 1]
                    val uTop0 = nextUOffset + colU[ci] * 0.88f
                    val uTop1 = nextUOffset + colU[ci + 1] * 0.88f
                    val uBev0 = bevelUOffset + colU[ci] * 0.80f
                    val uBev1 = bevelUOffset + colU[ci + 1] * 0.80f

                    val mTone = rRng.nextFloat()
                    var mr = tierShade * (0.95f + mTone * 0.09f) * tintR
                    var mg = tierShade * (0.94f + mTone * 0.09f) * tintG
                    var mb = tierShade * (0.88f + (1f - mTone) * 0.09f) * tintB
                    if (rustVeins > 0.01f) {
                        // Stratified oxidized hematite rust & dark magnetite ore veins along iron-mine benches
                        val veinWave = sin((ci * 1.45f + t * 2.1f + seed * 0.7f)) * 0.5f + 0.5f
                        val rustMix = (veinWave * rustVeins).coerceIn(0f, 0.85f)
                        mr = mr * (1f - rustMix) + (tierShade * 1.18f) * rustMix
                        mg = mg * (1f - rustMix) + (tierShade * 0.66f) * rustMix
                        mb = mb * (1f - rustMix) + (tierShade * 0.44f) * rustMix
                    }
                    val uvW = (vBot1 - vBot0) * 0.22f
                    val uvH = (faceTopY - curY) * 0.22f

                    // Main weathered sloped quarry face (blended normals: 58% faceted / 42% smooth!)
                    addQuadBlendedNormal(
                        MatId.STONE_LIGHT,
                        wx(uBot0, vBot0), curY, wz(uBot0, vBot0), 0f, uvH, -fx * 0.94f, 0.26f, -fz * 0.94f,
                        wx(uBot1, vBot1), curY, wz(uBot1, vBot1), uvW, uvH, -fx * 0.94f, 0.26f, -fz * 0.94f,
                        wx(uTop1, vTop1), faceTopY, wz(uTop1, vTop1), uvW, 0f, -fx * 0.86f, 0.48f, -fz * 0.86f,
                        wx(uTop0, vTop0), faceTopY, wz(uTop0, vTop0), 0f, 0f, -fx * 0.86f, 0.48f, -fz * 0.86f,
                        0.58f, mr, mg, mb
                    )

                    // Chamfered weathered rock lip bevel rolling softly into the top bench shelf!
                    addQuadBlendedNormal(
                        MatId.STONE_LIGHT,
                        wx(uTop0, vTop0), faceTopY, wz(uTop0, vTop0), 0f, 0.35f, -fx * 0.72f, 0.68f, -fz * 0.72f,
                        wx(uTop1, vTop1), faceTopY, wz(uTop1, vTop1), uvW, 0.35f, -fx * 0.72f, 0.68f, -fz * 0.72f,
                        wx(uBev1, vTop1), nextY, wz(uBev1, vTop1), uvW, 0f, -fx * 0.30f, 0.95f, -fz * 0.30f,
                        wx(uBev0, vTop0), nextY, wz(uBev0, vTop0), 0f, 0f, -fx * 0.30f, 0.95f, -fz * 0.30f,
                        0.50f, min(1f, mr * 1.07f), min(1f, mg * 1.06f), min(1f, mb * 1.02f)
                    )

                    if (!isTopTier) {
                        // Mid-strata narrow weathered rock shelf
                        val shelfU0 = uBev0 + 0.55f
                        val shelfU1 = uBev1 + 0.55f
                        addQuadBlendedNormal(
                            MatId.STONE_LIGHT,
                            wx(uBev0, vTop0), nextY, wz(uBev0, vTop0), 0f, 0f, -fx * 0.22f, 0.97f, -fz * 0.22f,
                            wx(uBev1, vTop1), nextY, wz(uBev1, vTop1), uvW, 0f, -fx * 0.22f, 0.97f, -fz * 0.22f,
                            wx(shelfU1, vTop1), nextY + 0.08f, wz(shelfU1, vTop1), uvW, 0.35f, 0f, 1f, 0f,
                            wx(shelfU0, vTop0), nextY + 0.08f, wz(shelfU0, vTop0), 0f, 0.35f, 0f, 1f, 0f,
                            0.50f, min(1f, mr * 1.09f), min(1f, mg * 1.08f), min(1f, mb * 1.03f)
                        )
                    } else {
                        // Walkable horizontal quarry bench terrace extending smoothly back into the mountain
                        val uvD = max(1f, (uBack - uBev0) * 0.20f)
                        addQuadBlendedNormal(
                            MatId.STONE_LIGHT,
                            wx(uBev0, vTop0), nextY, wz(uBev0, vTop0), 0f, 0f, -fx * 0.18f, 0.98f, -fz * 0.18f,
                            wx(uBev1, vTop1), nextY, wz(uBev1, vTop1), uvW, 0f, -fx * 0.18f, 0.98f, -fz * 0.18f,
                            wx(uBack, vTop1), nextY + 0.25f, wz(uBack, vTop1), uvW, uvD, 0f, 1f, 0f,
                            wx(uBack, vTop0), nextY + 0.25f, wz(uBack, vTop0), 0f, uvD, 0f, 1f, 0f,
                            0.48f, min(1f, mr * 1.08f), min(1f, mg * 1.07f), min(1f, mb * 1.01f)
                        )
                    }

                    // Delicate subtle cleavage joint lines on select central working slabs only
                    if (addDrillGrooves && (ci == 1 || ci == 3)) {
                        addBeam(
                            MatId.STONE_LIGHT,
                            wx(uBot1 - 0.05f, vBot1), curY + 0.5f, wz(uBot1 - 0.05f, vBot1),
                            wx(uTop1 - 0.05f, vTop1), faceTopY - 0.3f, wz(uTop1 - 0.05f, vTop1),
                            0.14f, 0.44f * tintR, 0.44f * tintG, 0.43f * tintB
                        )
                    }
                }

                // Softly tapered left (-R) & right (+R) side rock shoulders
                val sideShade = tierShade * 0.85f
                addQuadBlendedNormal(
                    MatId.STONE_LIGHT,
                    wx(uBack, -curHalfW), curY, wz(uBack, -curHalfW), depth * 0.20f, tierH * 0.22f, -rx, 0.28f, -rz,
                    wx(curUOffset + colU[0], -curHalfW), curY, wz(curUOffset + colU[0], -curHalfW), 0f, tierH * 0.22f, -rx, 0.28f, -rz,
                    wx(bevelUOffset + colU[0] * 0.80f, -nextHalfW), nextY, wz(bevelUOffset + colU[0] * 0.80f, -nextHalfW), 0f, 0f, -rx * 0.7f, 0.7f, -rz * 0.7f,
                    wx(uBack, -nextHalfW), nextY, wz(uBack, -nextHalfW), depth * 0.20f, 0f, -rx * 0.7f, 0.7f, -rz * 0.7f,
                    0.52f, sideShade * tintR, sideShade * tintG, sideShade * 0.94f * tintB
                )
                addQuadBlendedNormal(
                    MatId.STONE_LIGHT,
                    wx(curUOffset + colU[cols], curHalfW), curY, wz(curUOffset + colU[cols], curHalfW), 0f, tierH * 0.22f, rx, 0.28f, rz,
                    wx(uBack, curHalfW), curY, wz(uBack, curHalfW), depth * 0.20f, tierH * 0.22f, rx, 0.28f, rz,
                    wx(uBack, nextHalfW), nextY, wz(uBack, nextHalfW), depth * 0.20f, 0f, rx * 0.7f, 0.7f, rz * 0.7f,
                    wx(bevelUOffset + colU[cols] * 0.80f, nextHalfW), nextY, wz(bevelUOffset + colU[cols] * 0.80f, nextHalfW), 0f, 0f, rx * 0.7f, 0.7f, rz * 0.7f,
                    0.52f, sideShade * 1.04f * tintR, sideShade * 1.03f * tintG, sideShade * 0.97f * tintB
                )

                curY = nextY
                curUOffset = bevelUOffset + 0.55f
                curHalfW = nextHalfW
            }
        }

        /**
         * Monumental multi-column fractured granite peak massif (replaces clay cones with jagged
         * interlocking columnar granite buttresses, dark vertical jointing crevices & chiseled ridge crests).
         */
        fun addFracturedGranitePeak(
            cx: Float, yBase: Float, cz: Float,
            radius: Float, height: Float,
            rotY: Float, seed: Int,
            baseShade: Float,
            tintR: Float = 1f,
            tintG: Float = 1f,
            tintB: Float = 1f,
            rustAccent: Float = 0f,
            ribs: Int = 4,
            cragSides: Int = 9
        ) {
            val rRng = FastRng(seed * 6133 + 17)
            // 1. Broad, grounded central mountain massif core (natural wide-shouldered geological aspect!)
            addSculptedCrag(
                cx, yBase - 4.4f, cz,
                radius * 0.86f, height * 0.95f, radius * 0.78f,
                rotY, seed + 1,
                baseShade * 1.02f * tintR, baseShade * 1.01f * tintG, baseShade * 0.94f * tintB,
                sides = cragSides
            )
            // 2. Interlocking broad buttress ridges fanning solidly around the mountain core
            for (k in 0 until ribs) {
                val a = rotY + (k.toFloat() / ribs) * TWO_PI + (rRng.nextFloat() - 0.5f) * 0.42f
                val off = radius * (0.42f + rRng.nextFloat() * 0.24f)
                val rx = cx + cos(a) * off
                val rz = cz + sin(a) * off
                val ribH = height * (0.50f + rRng.nextFloat() * 0.28f)
                val ribW = radius * (0.54f + rRng.nextFloat() * 0.22f)
                val ribD = radius * (0.46f + rRng.nextFloat() * 0.20f)
                val shadeVar = baseShade * (0.86f + rRng.nextFloat() * 0.20f)
                val isRustRib = rustAccent > 0.01f && (k % 2 == 0)
                val rr = if (isRustRib) shadeVar * (tintR * (1f - rustAccent) + 1.24f * rustAccent) else shadeVar * 1.01f * tintR
                val rg = if (isRustRib) shadeVar * (tintG * (1f - rustAccent) + 0.68f * rustAccent) else shadeVar * 1.00f * tintG
                val rb = if (isRustRib) shadeVar * (tintB * (1f - rustAccent) + 0.44f * rustAccent) else shadeVar * 0.93f * tintB
                addSculptedCrag(
                    rx, yBase - 3.6f, rz,
                    ribW, ribH, ribD,
                    a + (rRng.nextFloat() - 0.5f) * 0.5f, seed + 29 + k * 13,
                    rr, rg, rb,
                    sides = cragSides
                )
            }
            // 3. Broad spreading lower talus shoulder buttresses anchoring the cliff gently into the slope
            for (k in 0 until 3) {
                val a = rotY + 0.55f + (k.toFloat() / 3f) * TWO_PI + (rRng.nextFloat() - 0.5f) * 0.45f
                val off = radius * (0.72f + rRng.nextFloat() * 0.22f)
                val sx = cx + cos(a) * off
                val sz = cz + sin(a) * off
                val sh = height * (0.28f + rRng.nextFloat() * 0.16f)
                val shadeVar = baseShade * (0.78f + rRng.nextFloat() * 0.14f)
                val isDarkOre = rustAccent > 0.01f && (k == 1)
                val sr = if (isDarkOre) shadeVar * 0.64f else shadeVar * tintR
                val sg = if (isDarkOre) shadeVar * 0.56f else shadeVar * 0.99f * tintG
                val sb = if (isDarkOre) shadeVar * 0.58f else shadeVar * 0.91f * tintB
                addSculptedCrag(
                    sx, yBase - 2.6f, sz,
                    radius * 0.52f, sh, radius * 0.44f,
                    a, seed + 97 + k * 19,
                    sr, sg, sb
                )
            }
        }

        /** 3-plane crossed swaying 3D alpha-cutout meadow grass / waterside reed tuft (uses MatId.PASTURE_GRASS). */
        fun addGrassOrReedTuft(
            x: Float, y0: Float, z: Float,
            width: Float, height: Float, rotY: Float,
            r: Float = 1f, g: Float = 1f, b: Float = 1f
        ) {
            val hw = width * 0.5f
            for (p in 0..2) {
                val a = rotY + p * (PI.toFloat() / 3f)
                val ca = cos(a); val sa = sin(a)
                val x0 = x - ca * hw; val z0 = z - sa * hw
                val x1 = x + ca * hw; val z1 = z + sa * hw
                // Upward-biased normal for sunlit velvety translucency
                addQuad(
                    MatId.PASTURE_GRASS,
                    x0, y0 - 0.06f, z0, 0f, 1f,
                    x1, y0 - 0.06f, z1, 1f, 1f,
                    x1, y0 + height, z1, 1f, 0f,
                    x0, y0 + height, z0, 0f, 0f,
                    -sa * 0.30f, 0.95f, ca * 0.30f,
                    r, g, b,
                    doubleSided = true
                )
            }
        }

        /** Multi-petal 3D meadow wildflower cluster (slender stem + luminous petal cup). */
        fun addWildflowerCluster(
            x: Float, y0: Float, z: Float,
            scale: Float, rotY: Float,
            petalR: Float, petalG: Float, petalB: Float
        ) {
            val h = 0.58f * scale
            val stemW = 0.07f * scale
            addRotBox(MatId.FOLIAGE, x, y0 - 0.03f, z, stemW, h, stemW, rotY, 0.65f, 0.85f, 0.45f)
            // 3 tiny crossed blossom petals on top
            val pr = 0.24f * scale
            val py = y0 + h
            for (k in 0..2) {
                val a = rotY + k * (TWO_PI / 3f)
                val cx = x + cos(a) * pr * 0.48f
                val cz = z + sin(a) * pr * 0.48f
                addRotBox(MatId.CANVAS_COLOR, cx, py - 0.04f, cz, pr * 0.85f, 0.14f * scale, pr * 0.62f, a, petalR, petalG, petalB)
            }
        }
    }

    private class ZoneShadowBuilder {
        private var data = FloatArray(4096)
        private var size = 0

        private fun ensure(add: Int) {
            if (size + add > data.size) {
                var next = data.size * 2
                while (next < size + add) next *= 2
                data = data.copyOf(next)
            }
        }

        fun addShadow(x: Float, z: Float, radius: Float, stretch: Float = 1.38f) {
            if (abs(x) < 72.5f && abs(z) < 62.5f) return
            val sx = 0.763f; val sz = 0.646f
            val px = -sz; val pz = sx
            val cx = x + sx * radius * 0.62f
            val cz = z + sz * radius * 0.62f
            val halfL = radius * stretch
            val halfW = radius * 0.94f
            val x0 = cx - sx * halfL - px * halfW; val z0 = cz - sz * halfL - pz * halfW
            val x1 = cx + sx * halfL - px * halfW; val z1 = cz + sz * halfL - pz * halfW
            val x2 = cx + sx * halfL + px * halfW; val z2 = cz + sz * halfL + pz * halfW
            val x3 = cx - sx * halfL + px * halfW; val z3 = cz - sz * halfL + pz * halfW
            val y0 = terrainY(x0, z0) + 0.08f
            val y1 = terrainY(x1, z1) + 0.08f
            val y2 = terrainY(x2, z2) + 0.08f
            val y3 = terrainY(x3, z3) + 0.08f
            // Avoid casting dark ground shadow underwater in Emerald Lake or Expanded Lakes/Rivers
            val nearWater = WorldGeography.emeraldLakeNormDist(x, z) < 1.15f
            if (nearWater && min(min(y0, y1), min(y2, y3)) < WorldGeography.lakeWaterY + 0.15f) return
            val expWy = WorldGeography.expandedWaterSurfaceYOrNull(x, z)
            if (expWy != null && min(min(y0, y1), min(y2, y3)) < expWy + 0.25f) return
            ensure(30)
            fun emit(vx: Float, vy: Float, vz: Float, u: Float, v: Float) {
                data[size++] = vx; data[size++] = vy; data[size++] = vz
                data[size++] = u; data[size++] = v
            }
            emit(x0, y0, z0, -1f, -1f); emit(x1, y1, z1, 1f, -1f); emit(x2, y2, z2, 1f, 1f)
            emit(x0, y0, z0, -1f, -1f); emit(x2, y2, z2, 1f, 1f); emit(x3, y3, z3, -1f, 1f)
        }

        fun toArray(): FloatArray = data.copyOf(size)
    }

    private class ZonePartResult(
        val meshChunks: List<WorldMatChunk>,
        val forestChunks: List<WorldMatChunk>,
        val shadowVerts: FloatArray
    )

    // =========================================================================
    // MAIN ENTRYPOINT (STREAMABLE BY PHASE: AURELIA MAINLAND vs OUTER CONTINENTS)
    // =========================================================================
    private fun isAureliaCoord(x: Float, z: Float): Boolean = abs(x) < 6600f && abs(z) < 5400f

    fun submitAllZones(pool: ExecutorService): () -> WorldTerrainZonesData =
        submitZonePhase(pool, includeAurelia = true, includeOuter = true)

    fun submitZonePhase(
        pool: ExecutorService,
        includeAurelia: Boolean,
        includeOuter: Boolean
    ): () -> WorldTerrainZonesData {
        val partFutures = ArrayList<Future<ZonePartResult>>(32)
        val buildAureliaCore = includeAurelia && WorldGeography.hasLockedCentralVillage

        // 1. Locked 6 inner Aurelia zones
        if (buildAureliaCore) {
            partFutures.add(pool.submit(Callable {
                val mesh = ZoneMeshBuilder()
                val forest = WorldForestBuilder()
                val shadows = ZoneShadowBuilder()

                buildForestZone(mesh, forest, shadows)
                mesh.flushZone()
                buildIronMineZone(mesh, forest, shadows)
                mesh.flushZone()
                buildWildflowerMeadowZone(mesh, forest, shadows)
                mesh.flushZone()
                buildEmeraldLakeZone(mesh, forest, shadows)
                mesh.flushZone()
                buildGraniteQuarryZone(mesh, forest, shadows)
                mesh.flushZone()

                ZonePartResult(mesh.build(), forest.build(), shadows.toArray())
            }))
        }

        // 2. 115 Strategically Balanced Zones across Aurelia & All 4 Outer Continents (spatially grouped into sectors)
        val sectorGroups = LinkedHashMap<Long, MutableList<ExpandedZoneSpec>>(24)
        for (ez in WorldGeography.allExpandedZones) {
            val inAurelia = isAureliaCoord(ez.x, ez.z)
            if (inAurelia && !includeAurelia) continue
            if (!inAurelia && !includeOuter) continue
            val sx = floor(ez.x / 4600f).toInt()
            val sz = floor(ez.z / 3800f).toInt()
            val sKey = (sx.toLong() shl 32) xor (sz.toLong() and 0xFFFFFFFFL)
            sectorGroups.getOrPut(sKey) { ArrayList(8) }.add(ez)
        }
        for (group in sectorGroups.values) {
            partFutures.add(pool.submit(Callable {
                val mesh = ZoneMeshBuilder()
                val forest = WorldForestBuilder()
                val shadows = ZoneShadowBuilder()
                for (ez in group) {
                    if (WorldGeography.isNearAnyExpandedRiver(ez.x, ez.z, extraMargin = ez.radius + 35f)) continue
                    when (ez.kind) {
                        ExpandedZoneKind.FOREST -> {
                            buildForestZone(
                                mesh = mesh,
                                forest = forest,
                                shadows = shadows,
                                cx = ez.x,
                                cz = ez.z,
                                zoneR = ez.radius,
                                rngSeed = ez.rngSeed,
                                seedStart = ez.baseSeed,
                                coreTreeTarget = 16,
                                totalTreeTarget = 22,
                                undergrowthCount = 4,
                                treeScaleMul = 2.25f,
                                biomeStyle = forestBiomeStyleFor(ez.x, ez.z)
                            )
                        }
                        ExpandedZoneKind.IRON_MINE -> {
                            buildIronMineZone(
                                mesh = mesh,
                                forest = forest,
                                shadows = shadows,
                                cx = ez.x,
                                cz = ez.z,
                                mRotOverride = ez.rot,
                                rngSeed = ez.rngSeed,
                                seedStart = ez.baseSeed
                            )
                        }
                        ExpandedZoneKind.GRANITE_QUARRY -> {
                            buildGraniteQuarryZone(
                                mesh = mesh,
                                forest = forest,
                                shadows = shadows,
                                cx = ez.x,
                                cz = ez.z,
                                qRotOverride = ez.rot,
                                rngSeed = ez.rngSeed,
                                seedStart = ez.baseSeed
                            )
                        }
                    }
                }
                mesh.flushZone()
                ZonePartResult(mesh.build(), forest.build(), shadows.toArray())
            }))
        }

        // 3. Winding Rivers (4 on Aurelia + 8 across Nordheim/Solaris/Saharania/Verdantia)
        for (river in WorldGeography.expandedRivers) {
            val inAurelia = isAureliaCoord(river.pointXAt(0.5f), river.pointZAt(0.5f))
            if (inAurelia && !includeAurelia) continue
            if (!inAurelia && !includeOuter) continue
            partFutures.add(pool.submit(Callable {
                val mesh = ZoneMeshBuilder()
                val forest = WorldForestBuilder()
                val shadows = ZoneShadowBuilder()
                buildExpandedRiverZone(mesh, forest, shadows, river)
                mesh.flushZone()
                ZonePartResult(mesh.build(), forest.build(), shadows.toArray())
            }))
        }

        // 4. Scenic Lakes (6 on Aurelia + 8 across outer continents)
        for (lake in WorldGeography.expandedLakes) {
            val inAurelia = isAureliaCoord(lake.x, lake.z)
            if (inAurelia && !includeAurelia) continue
            if (!inAurelia && !includeOuter) continue
            partFutures.add(pool.submit(Callable {
                val mesh = ZoneMeshBuilder()
                val forest = WorldForestBuilder()
                val shadows = ZoneShadowBuilder()
                buildExpandedLakeZone(mesh, forest, shadows, lake)
                mesh.flushZone()
                ZonePartResult(mesh.build(), forest.build(), shadows.toArray())
            }))
        }

        // Terrain-hugging uniform scale helper for all 15 outer landmarks outside the locked ±72 x ±62 village
        val ls = WorldGeography.OUTER_LANDMARK_SCALE
        fun scaleLandmarkChunks(chunks: List<WorldMatChunk>, cx: Float, cz: Float, scale: Float = ls): List<WorldMatChunk> {
            if (scale == 1f) return chunks
            return chunks.map { ch ->
                val v = ch.verts.copyOf()
                var minX = Float.POSITIVE_INFINITY; var maxX = Float.NEGATIVE_INFINITY
                var minY = Float.POSITIVE_INFINITY; var maxY = Float.NEGATIVE_INFINITY
                var minZ = Float.POSITIVE_INFINITY; var maxZ = Float.NEGATIVE_INFINITY
                var o = 0
                while (o < v.size) {
                    val ox = v[o]; val oy = v[o + 1]; val oz = v[o + 2]
                    val nx = cx + (ox - cx) * scale
                    val nz = cz + (oz - cz) * scale
                    val hAbove = oy - WorldGeography.renderedTerrainY(ox, oz)
                    val scaledH = if (hAbove in 0.015f..0.10f) max(hAbove * scale, min(hAbove, 0.032f)) else hAbove * scale
                    val ny = WorldGeography.renderedTerrainY(nx, nz) + scaledH
                    v[o] = nx; v[o + 1] = ny; v[o + 2] = nz
                    if (nx < minX) minX = nx; if (nx > maxX) maxX = nx
                    if (ny < minY) minY = ny; if (ny > maxY) maxY = ny
                    if (nz < minZ) minZ = nz; if (nz > maxZ) maxZ = nz
                    o += VERTEX_FLOATS
                }
                val bx = (minX + maxX) * 0.5f
                val by = (minY + maxY) * 0.5f
                val bz = (minZ + maxZ) * 0.5f
                val hx = (maxX - minX) * 0.5f
                val hy = (maxY - minY) * 0.5f
                val hz = (maxZ - minZ) * 0.5f
                val rad = sqrt(hx * hx + hy * hy + hz * hz) + 0.5f
                WorldMatChunk(ch.mat, v, ch.indices, bx, by, bz, rad, ch.customMat)
            }
        }
        fun scaleLandmarkShadows(verts: FloatArray, cx: Float, cz: Float, scale: Float = ls): FloatArray {
            if (verts.isEmpty()) return verts
            // Detect 5-float (x, y, z, u, v) shadow quads vs legacy 3-float (x, y, z) shadow fans
            val isFiveFloat = verts.size >= 30 && verts.size % 30 == 0 &&
                abs(verts[3]) <= 1.05f && abs(verts[4]) <= 1.05f &&
                abs(verts[8]) <= 1.05f && abs(verts[9]) <= 1.05f
            if (isFiveFloat) {
                if (scale == 1f) return verts
                val out = verts.copyOf()
                var o = 0
                while (o + 4 < out.size) {
                    val ox = out[o]; val oy = out[o + 1]; val oz = out[o + 2]
                    val nx = cx + (ox - cx) * scale
                    val nz = cz + (oz - cz) * scale
                    val hAbove = oy - WorldGeography.renderedTerrainY(ox, oz)
                    val ny = WorldGeography.renderedTerrainY(nx, nz) + max(0.032f, hAbove * scale)
                    out[o] = nx; out[o + 1] = ny; out[o + 2] = nz
                    o += 5
                }
                return out
            }
            // Upgrade legacy 3-float radial triangle-fan shadows into valid 5-float (x, y, z, u, v) shadows aligned to primFloats=30
            val triCount = (verts.size / 9) and 1.inv() // even number of triangles so floats = triCount * 15 is a multiple of 30
            if (triCount <= 0) return FloatArray(0)
            val out = FloatArray(triCount * 15)
            var dst = 0
            for (t in 0 until triCount) {
                val base = t * 9
                for (k in 0 until 3) {
                    val ox = verts[base + k * 3]
                    val oy = verts[base + k * 3 + 1]
                    val oz = verts[base + k * 3 + 2]
                    val nx = cx + (ox - cx) * ls
                    val nz = cz + (oz - cz) * ls
                    val hAbove = oy - WorldGeography.renderedTerrainY(ox, oz)
                    val ny = WorldGeography.renderedTerrainY(nx, nz) + max(0.032f, hAbove * ls)
                    out[dst++] = nx; out[dst++] = ny; out[dst++] = nz
                    when (k) {
                        0 -> { out[dst++] = 0f; out[dst++] = 0f }
                        1 -> { out[dst++] = 1.0f; out[dst++] = 0f }
                        else -> { out[dst++] = 0.809f; out[dst++] = 0.588f }
                    }
                }
            }
            return out
        }
        fun scaleLandmarkWater(verts: FloatArray, cx: Float, cz: Float): FloatArray {
            if (verts.isEmpty()) return verts
            val out = verts.copyOf()
            var o = 0
            while (o + 4 < out.size) {
                val ox = out[o]; val oy = out[o + 1]; val oz = out[o + 2]
                val nx = if (ls == 1f) ox else cx + (ox - cx) * ls
                val nz = if (ls == 1f) oz else cz + (oz - cz) * ls
                val ny = if (ls == 1f) {
                    max(oy, WorldGeography.renderedTerrainY(ox, oz) + 0.08f)
                } else {
                    val hAbove = oy - WorldGeography.renderedTerrainY(ox, oz)
                    WorldGeography.renderedTerrainY(nx, nz) + max(0.08f, hAbove * ls)
                }
                out[o] = nx; out[o + 1] = ny; out[o + 2] = nz
                // Encode building-basin water into vUv.x <= -2.0 so OCEAN_FS renders opaque pure
                // animated water with zero map/terrain bleed-through while keeping rivers/lakes intact.
                val rawU = out[o + 3]
                val d = when {
                    rawU < -1.5f -> (-rawU - 2.0f).coerceIn(0.25f, 1.0f)
                    rawU < 0f -> (-rawU).coerceIn(0.25f, 1.0f)
                    else -> 0.60f
                }
                out[o + 3] = -2.0f - d
                o += 5
            }
            return out
        }

        // 5. Landmark buildings (Aurelia core only; coastal estates also build on Central Sea inner shore!)
        val cattleRanchF = if (buildAureliaCore) pool.submit(Callable {
            val d = WorldCattleRanchBuilder.buildCattleRanch()
            val cx = WorldGeography.CATTLE_RANCH_X; val cz = WorldGeography.CATTLE_RANCH_Z
            WorldCattleRanchData(scaleLandmarkChunks(d.matChunks, cx, cz), scaleLandmarkShadows(d.shadowVerts, cx, cz), scaleLandmarkWater(d.waterVerts, cx, cz))
        }) else null
        // Supreme Main Landmark: Grand Town Hall scaled cleanly by TOWN_HALL_SCALE (0.60f) so it stays
        // well-proportioned beside the village while remaining the #1 largest and tallest building in the world!
        val townHallF = if (buildAureliaCore) pool.submit(Callable {
            val d = WorldTownHallBuilder.buildTownHall()
            val cx = WorldGeography.TOWN_HALL_X; val cz = WorldGeography.TOWN_HALL_Z
            val thScale = WorldGeography.TOWN_HALL_SCALE
            WorldTownHallData(
                scaleLandmarkChunks(d.matChunks, cx, cz, thScale),
                scaleLandmarkShadows(d.shadowVerts, cx, cz, thScale)
            )
        }) else null
        val pigFarmF = if (buildAureliaCore) pool.submit(Callable {
            val d = WorldPigFarmBuilder.buildPigFarm()
            val cx = WorldGeography.PIG_FARM_X; val cz = WorldGeography.PIG_FARM_Z
            WorldPigFarmData(scaleLandmarkChunks(d.matChunks, cx, cz), scaleLandmarkShadows(d.shadowVerts, cx, cz), scaleLandmarkWater(d.waterVerts, cx, cz))
        }) else null
        val poultryFarmF = if (buildAureliaCore) pool.submit(Callable {
            val d = WorldPoultryFarmBuilder.buildPoultryFarm()
            val cx = WorldGeography.POULTRY_FARM_X; val cz = WorldGeography.POULTRY_FARM_Z
            WorldPoultryFarmData(scaleLandmarkChunks(d.matChunks, cx, cz), scaleLandmarkShadows(d.shadowVerts, cx, cz), scaleLandmarkWater(d.waterVerts, cx, cz))
        }) else null
        val barracksF = if (buildAureliaCore) pool.submit(Callable {
            val d = WorldBarracksBuilder.buildBarracks()
            val cx = WorldGeography.BARRACKS_X; val cz = WorldGeography.BARRACKS_Z
            WorldBarracksData(scaleLandmarkChunks(d.matChunks, cx, cz), scaleLandmarkShadows(d.shadowVerts, cx, cz))
        }) else null
        val archeryBarracksF = if (buildAureliaCore) pool.submit(Callable {
            val d = WorldMilitaryBarracksBuilder.buildArcheryBarracks()
            val cx = WorldGeography.ARCHERY_BARRACKS_X; val cz = WorldGeography.ARCHERY_BARRACKS_Z
            WorldBarracksData(scaleLandmarkChunks(d.matChunks, cx, cz), scaleLandmarkShadows(d.shadowVerts, cx, cz))
        }) else null
        val spearBarracksF = if (buildAureliaCore) pool.submit(Callable {
            val d = WorldMilitaryBarracksBuilder.buildSpearmanBarracks()
            val cx = WorldGeography.SPEAR_BARRACKS_X; val cz = WorldGeography.SPEAR_BARRACKS_Z
            WorldBarracksData(scaleLandmarkChunks(d.matChunks, cx, cz), scaleLandmarkShadows(d.shadowVerts, cx, cz))
        }) else null
        val cavalryBarracksF = if (buildAureliaCore) pool.submit(Callable {
            val d = WorldMilitaryBarracksBuilder.buildCavalryBarracks()
            val cx = WorldGeography.CAVALRY_BARRACKS_X; val cz = WorldGeography.CAVALRY_BARRACKS_Z
            WorldBarracksData(scaleLandmarkChunks(d.matChunks, cx, cz), scaleLandmarkShadows(d.shadowVerts, cx, cz))
        }) else null
        val horseStableF = if (buildAureliaCore) pool.submit(Callable {
            val d = WorldHorseStableBuilder.buildHorseStable()
            val cx = WorldGeography.HORSE_STABLE_X; val cz = WorldGeography.HORSE_STABLE_Z
            WorldHorseStableData(scaleLandmarkChunks(d.matChunks, cx, cz), scaleLandmarkShadows(d.shadowVerts, cx, cz), scaleLandmarkWater(d.waterVerts, cx, cz))
        }) else null
        val siegeWorkshopF = if (buildAureliaCore) pool.submit(Callable {
            val d = WorldSiegeWorkshopBuilder.buildSiegeWorkshop()
            val cx = WorldGeography.SIEGE_WORKSHOP_X; val cz = WorldGeography.SIEGE_WORKSHOP_Z
            WorldSiegeWorkshopData(scaleLandmarkChunks(d.matChunks, cx, cz), scaleLandmarkShadows(d.shadowVerts, cx, cz), scaleLandmarkWater(d.waterVerts, cx, cz))
        }) else null
        val rallyPointF = if (buildAureliaCore) pool.submit(Callable {
            val d = WorldRallyPointBuilder.buildRallyPoint()
            val cx = WorldGeography.RALLY_POINT_X; val cz = WorldGeography.RALLY_POINT_Z
            WorldRallyPointData(scaleLandmarkChunks(d.matChunks, cx, cz), scaleLandmarkShadows(d.shadowVerts, cx, cz), scaleLandmarkWater(d.waterVerts, cx, cz))
        }) else null
        val marketplaceF = if (buildAureliaCore) pool.submit(Callable {
            val d = WorldMarketplaceBuilder.buildMarketplace()
            val cx = WorldGeography.MARKETPLACE_X; val cz = WorldGeography.MARKETPLACE_Z
            WorldMarketplaceData(scaleLandmarkChunks(d.matChunks, cx, cz), scaleLandmarkShadows(d.shadowVerts, cx, cz), scaleLandmarkWater(d.waterVerts, cx, cz))
        }) else null
        val smelterF = if (buildAureliaCore) pool.submit(Callable {
            val d = WorldSmelterBuilder.buildSmelter()
            val cx = WorldGeography.SMELTER_X; val cz = WorldGeography.SMELTER_Z
            WorldSmelterData(scaleLandmarkChunks(d.matChunks, cx, cz), scaleLandmarkShadows(d.shadowVerts, cx, cz), scaleLandmarkWater(d.waterVerts, cx, cz))
        }) else null
        val orchardF = if (buildAureliaCore) pool.submit(Callable {
            val d = WorldOrchardBuilder.buildOrchard()
            val cx = WorldGeography.ORCHARD_X; val cz = WorldGeography.ORCHARD_Z
            WorldOrchardData(scaleLandmarkChunks(d.matChunks, cx, cz), scaleLandmarkShadows(d.shadowVerts, cx, cz), scaleLandmarkWater(d.waterVerts, cx, cz))
        }) else null
        val sawmillF = if (buildAureliaCore) pool.submit(Callable {
            val d = WorldSawmillBuilder.buildSawmill()
            val cx = WorldGeography.SAWMILL_X; val cz = WorldGeography.SAWMILL_Z
            WorldSawmillData(scaleLandmarkChunks(d.matChunks, cx, cz), scaleLandmarkShadows(d.shadowVerts, cx, cz), scaleLandmarkWater(d.waterVerts, cx, cz))
        }) else null
        val clinicF = if (buildAureliaCore) pool.submit(Callable {
            val d = WorldClinicBuilder.buildClinic()
            val cx = WorldGeography.CLINIC_X; val cz = WorldGeography.CLINIC_Z
            WorldClinicData(scaleLandmarkChunks(d.matChunks, cx, cz), scaleLandmarkShadows(d.shadowVerts, cx, cz), scaleLandmarkWater(d.waterVerts, cx, cz))
        }) else null
        val smallWarehouseF = if (buildAureliaCore) pool.submit(Callable {
            val d = WorldWarehouseBuilder.buildSmallWarehouse()
            val cx = WorldGeography.SMALL_WAREHOUSE_X; val cz = WorldGeography.SMALL_WAREHOUSE_Z
            WorldWarehouseData(scaleLandmarkChunks(d.matChunks, cx, cz), scaleLandmarkShadows(d.shadowVerts, cx, cz), scaleLandmarkWater(d.waterVerts, cx, cz))
        }) else null
        val mediumWarehouseF = if (buildAureliaCore) pool.submit(Callable {
            val d = WorldWarehouseBuilder.buildMediumWarehouse()
            val cx = WorldGeography.MEDIUM_WAREHOUSE_X; val cz = WorldGeography.MEDIUM_WAREHOUSE_Z
            WorldWarehouseData(scaleLandmarkChunks(d.matChunks, cx, cz), scaleLandmarkShadows(d.shadowVerts, cx, cz), scaleLandmarkWater(d.waterVerts, cx, cz))
        }) else null
        val largeWarehouseF = if (buildAureliaCore) pool.submit(Callable {
            val d = WorldWarehouseBuilder.buildLargeWarehouse()
            val cx = WorldGeography.LARGE_WAREHOUSE_X; val cz = WorldGeography.LARGE_WAREHOUSE_Z
            WorldWarehouseData(scaleLandmarkChunks(d.matChunks, cx, cz), scaleLandmarkShadows(d.shadowVerts, cx, cz), scaleLandmarkWater(d.waterVerts, cx, cz))
        }) else null
        // Trading Post, Harbor & Shipyard apply OUTER_LANDMARK_SCALE internally around exact flat waterY/quayY planes (no riverbed terrain re-projection)
        val tradingPostF = if (buildAureliaCore) pool.submit(Callable { WorldTradingPostBuilder.buildTradingPost() }) else null
        val harborF = if (buildAureliaCore) pool.submit(Callable { WorldHarborBuilder.buildHarbor() }) else null
        val shipyardF = if (buildAureliaCore) pool.submit(Callable { WorldShipyardBuilder.buildShipyard() }) else null
        val potteryF = if (buildAureliaCore) pool.submit(Callable {
            val d = WorldPotteryWorkshopBuilder.buildPotteryWorkshop()
            val cx = WorldGeography.POTTERY_X; val cz = WorldGeography.POTTERY_Z
            WorldPotteryData(scaleLandmarkChunks(d.matChunks, cx, cz), scaleLandmarkShadows(d.shadowVerts, cx, cz), scaleLandmarkWater(d.waterVerts, cx, cz))
        }) else null
        val mushroomFarmF = if (buildAureliaCore) pool.submit(Callable {
            val d = WorldMushroomFarmBuilder.buildMushroomFarm()
            val cx = WorldGeography.MUSHROOM_FARM_X; val cz = WorldGeography.MUSHROOM_FARM_Z
            WorldMushroomFarmData(scaleLandmarkChunks(d.matChunks, cx, cz), scaleLandmarkShadows(d.shadowVerts, cx, cz), scaleLandmarkWater(d.waterVerts, cx, cz))
        }) else null
        val silkwormFarmF = if (buildAureliaCore) pool.submit(Callable {
            val d = WorldSilkwormFarmBuilder.buildSilkwormFarm()
            val cx = WorldGeography.SILKWORM_FARM_X; val cz = WorldGeography.SILKWORM_FARM_Z
            WorldSilkwormFarmData(scaleLandmarkChunks(d.matChunks, cx, cz), scaleLandmarkShadows(d.shadowVerts, cx, cz), scaleLandmarkWater(d.waterVerts, cx, cz))
        }) else null
        val weavingMillF = if (buildAureliaCore) pool.submit(Callable {
            val d = WorldWeavingMillBuilder.buildWeavingMill()
            val cx = WorldGeography.WEAVING_MILL_X; val cz = WorldGeography.WEAVING_MILL_Z
            WorldWeavingMillData(scaleLandmarkChunks(d.matChunks, cx, cz), scaleLandmarkShadows(d.shadowVerts, cx, cz), scaleLandmarkWater(d.waterVerts, cx, cz))
        }) else null
        val garmentWorkshopF = if (buildAureliaCore) pool.submit(Callable {
            val d = WorldGarmentWorkshopBuilder.buildGarmentWorkshop()
            val cx = WorldGeography.GARMENT_WORKSHOP_X; val cz = WorldGeography.GARMENT_WORKSHOP_Z
            WorldGarmentWorkshopData(scaleLandmarkChunks(d.matChunks, cx, cz), scaleLandmarkShadows(d.shadowVerts, cx, cz), scaleLandmarkWater(d.waterVerts, cx, cz))
        }) else null
        val vineyardF = if (buildAureliaCore) pool.submit(Callable {
            val d = WorldVineyardBuilder.buildVineyard()
            val cx = WorldGeography.VINEYARD_X; val cz = WorldGeography.VINEYARD_Z
            WorldVineyardData(scaleLandmarkChunks(d.matChunks, cx, cz), scaleLandmarkShadows(d.shadowVerts, cx, cz), scaleLandmarkWater(d.waterVerts, cx, cz))
        }) else null
        val wineryF = if (buildAureliaCore) pool.submit(Callable {
            val d = WorldWineryBuilder.buildWinery()
            val cx = WorldGeography.WINERY_X; val cz = WorldGeography.WINERY_Z
            WorldWineryData(scaleLandmarkChunks(d.matChunks, cx, cz), scaleLandmarkShadows(d.shadowVerts, cx, cz), scaleLandmarkWater(d.waterVerts, cx, cz))
        }) else null
        val saltPanF = if (includeAurelia) pool.submit(Callable {
            val d = WorldCoastalEstatesBuilder.buildSaltPan()
            val s = WorldGeography.saltPanSite
            WorldSaltPanData(scaleLandmarkChunks(d.matChunks, s.centerX, s.centerZ), scaleLandmarkShadows(d.shadowVerts, s.centerX, s.centerZ), scaleLandmarkWater(d.waterVerts, s.centerX, s.centerZ))
        }) else null
        val sugarcaneF = if (includeAurelia) pool.submit(Callable {
            val d = WorldCoastalEstatesBuilder.buildSugarcaneFarm()
            val s = WorldGeography.sugarcaneSite
            WorldSugarcaneFarmData(scaleLandmarkChunks(d.matChunks, s.centerX, s.centerZ), scaleLandmarkShadows(d.shadowVerts, s.centerX, s.centerZ), scaleLandmarkWater(d.waterVerts, s.centerX, s.centerZ))
        }) else null
        val sandQuarryF = if (includeAurelia) pool.submit(Callable {
            val d = WorldSandQuarryBuilder.buildSandQuarry()
            val s = WorldGeography.sandQuarrySite
            WorldSandQuarryData(scaleLandmarkChunks(d.matChunks, s.centerX, s.centerZ), scaleLandmarkShadows(d.shadowVerts, s.centerX, s.centerZ), scaleLandmarkWater(d.waterVerts, s.centerX, s.centerZ))
        }) else null
        val glassworksF = if (buildAureliaCore) pool.submit(Callable {
            val d = WorldGlassworksBuilder.buildGlassworks()
            val cx = WorldGeography.GLASSWORKS_X; val cz = WorldGeography.GLASSWORKS_Z
            WorldGlassworksData(scaleLandmarkChunks(d.matChunks, cx, cz), scaleLandmarkShadows(d.shadowVerts, cx, cz), scaleLandmarkWater(d.waterVerts, cx, cz))
        }) else null
        val carriageWorkshopF = if (buildAureliaCore) pool.submit(Callable {
            val d = WorldCarriageWorkshopBuilder.buildCarriageWorkshop()
            val cx = WorldGeography.CARRIAGE_WORKSHOP_X; val cz = WorldGeography.CARRIAGE_WORKSHOP_Z
            WorldCarriageWorkshopData(scaleLandmarkChunks(d.matChunks, cx, cz), scaleLandmarkShadows(d.shadowVerts, cx, cz), scaleLandmarkWater(d.waterVerts, cx, cz))
        }) else null
        val armorWorkshopF = if (buildAureliaCore) pool.submit(Callable {
            val d = WorldArmorWorkshopBuilder.buildArmorWorkshop()
            val cx = WorldGeography.ARMOR_WORKSHOP_X; val cz = WorldGeography.ARMOR_WORKSHOP_Z
            WorldArsenalMeshData(scaleLandmarkChunks(d.matChunks, cx, cz), scaleLandmarkShadows(d.shadowVerts, cx, cz), scaleLandmarkWater(d.waterVerts, cx, cz))
        }) else null
        val arrowWorkshopF = if (buildAureliaCore) pool.submit(Callable {
            val d = WorldArrowWorkshopBuilder.buildArrowWorkshop()
            val cx = WorldGeography.ARROW_WORKSHOP_X; val cz = WorldGeography.ARROW_WORKSHOP_Z
            WorldArsenalMeshData(scaleLandmarkChunks(d.matChunks, cx, cz), scaleLandmarkShadows(d.shadowVerts, cx, cz), scaleLandmarkWater(d.waterVerts, cx, cz))
        }) else null
        val pikeWorkshopF = if (buildAureliaCore) pool.submit(Callable {
            val d = WorldPikeWorkshopBuilder.buildPikeWorkshop()
            val cx = WorldGeography.PIKE_WORKSHOP_X; val cz = WorldGeography.PIKE_WORKSHOP_Z
            WorldArsenalMeshData(scaleLandmarkChunks(d.matChunks, cx, cz), scaleLandmarkShadows(d.shadowVerts, cx, cz), scaleLandmarkWater(d.waterVerts, cx, cz))
        }) else null
        val cannonWorkshopF = if (buildAureliaCore) pool.submit(Callable {
            val d = WorldCannonWorkshopBuilder.buildCannonWorkshop()
            val cx = WorldGeography.CANNON_WORKSHOP_X; val cz = WorldGeography.CANNON_WORKSHOP_Z
            WorldArsenalMeshData(scaleLandmarkChunks(d.matChunks, cx, cz), scaleLandmarkShadows(d.shadowVerts, cx, cz), scaleLandmarkWater(d.waterVerts, cx, cz))
        }) else null
        val universityF = if (buildAureliaCore) pool.submit(Callable {
            val d = WorldUniversityBuilder.buildUniversity()
            val cx = WorldGeography.UNIVERSITY_X; val cz = WorldGeography.UNIVERSITY_Z
            WorldArsenalMeshData(scaleLandmarkChunks(d.matChunks, cx, cz), scaleLandmarkShadows(d.shadowVerts, cx, cz), scaleLandmarkWater(d.waterVerts, cx, cz))
        }) else null
        val researchInstituteF = if (buildAureliaCore) pool.submit(Callable {
            val d = WorldResearchInstituteBuilder.buildResearchInstitute()
            val cx = WorldGeography.RESEARCH_INSTITUTE_X; val cz = WorldGeography.RESEARCH_INSTITUTE_Z
            WorldArsenalMeshData(scaleLandmarkChunks(d.matChunks, cx, cz), scaleLandmarkShadows(d.shadowVerts, cx, cz), scaleLandmarkWater(d.waterVerts, cx, cz))
        }) else null
        val sanctuaryF = if (buildAureliaCore) pool.submit(Callable {
            val d = WorldSanctuaryBuilder.buildSanctuary()
            val cx = WorldGeography.SANCTUARY_X; val cz = WorldGeography.SANCTUARY_Z
            WorldArsenalMeshData(scaleLandmarkChunks(d.matChunks, cx, cz), scaleLandmarkShadows(d.shadowVerts, cx, cz), scaleLandmarkWater(d.waterVerts, cx, cz))
        }) else null
        val brickFactoryF = if (buildAureliaCore) pool.submit(Callable {
            val d = WorldBrickFactoryBuilder.buildBrickFactory()
            val cx = WorldGeography.BRICK_FACTORY_X; val cz = WorldGeography.BRICK_FACTORY_Z
            WorldArsenalMeshData(scaleLandmarkChunks(d.matChunks, cx, cz), scaleLandmarkShadows(d.shadowVerts, cx, cz), scaleLandmarkWater(d.waterVerts, cx, cz))
        }) else null
        val engineerCampF = if (buildAureliaCore) pool.submit(Callable {
            val d = WorldEngineerCampBuilder.buildEngineerCamp()
            val cx = WorldGeography.ENGINEER_CAMP_X; val cz = WorldGeography.ENGINEER_CAMP_Z
            WorldArsenalMeshData(scaleLandmarkChunks(d.matChunks, cx, cz), scaleLandmarkShadows(d.shadowVerts, cx, cz), scaleLandmarkWater(d.waterVerts, cx, cz))
        }) else null
        val scoutCampF = if (buildAureliaCore) pool.submit(Callable {
            val d = WorldScoutCampBuilder.buildScoutCamp()
            val cx = WorldGeography.SCOUT_CAMP_X; val cz = WorldGeography.SCOUT_CAMP_Z
            WorldArsenalMeshData(scaleLandmarkChunks(d.matChunks, cx, cz), scaleLandmarkShadows(d.shadowVerts, cx, cz), scaleLandmarkWater(d.waterVerts, cx, cz))
        }) else null
        val tavernF = if (buildAureliaCore) pool.submit(Callable {
            val d = WorldTavernBuilder.buildTavern()
            val cx = WorldGeography.TAVERN_X; val cz = WorldGeography.TAVERN_Z
            WorldArsenalMeshData(scaleLandmarkChunks(d.matChunks, cx, cz), scaleLandmarkShadows(d.shadowVerts, cx, cz), scaleLandmarkWater(d.waterVerts, cx, cz))
        }) else null
        val archaeologyAcademyF = if (buildAureliaCore) pool.submit(Callable {
            val d = WorldArchaeologyAcademyBuilder.buildArchaeologyAcademy()
            val cx = WorldGeography.ARCHAEOLOGY_ACADEMY_X; val cz = WorldGeography.ARCHAEOLOGY_ACADEMY_Z
            WorldArsenalMeshData(scaleLandmarkChunks(d.matChunks, cx, cz), scaleLandmarkShadows(d.shadowVerts, cx, cz), scaleLandmarkWater(d.waterVerts, cx, cz))
        }) else null
        val flowerMeadowsF = pool.submit(Callable {
            WorldFlowerMeadowsBuilder.buildFlowerMeadows(includeAurelia, includeOuter)
        })
        val coralReefsF = pool.submit(Callable {
            WorldCoralReefsBuilder.buildCoralReefs(includeAurelia, includeOuter)
        })
        val mudflatsF = pool.submit(Callable {
            WorldMudflatsBuilder.buildMudflats(includeAurelia, includeOuter)
        })
        val fossilRuinsF = pool.submit(Callable {
            WorldFossilRuinsBuilder.buildFossilAndRuins(includeAurelia, includeOuter)
        })
        val rabbitRegionsF = pool.submit(Callable {
            WorldRabbitRegionBuilder.buildRabbitRegions(includeAurelia, includeOuter)
        })
        val volcanoesF = if (includeOuter) pool.submit(Callable {
            WorldVolcanoBuilder.buildActiveVolcanoes()
        }) else null
        val citadelWallF = if (buildAureliaCore) pool.submit(Callable {
            WorldFortressWallBuilder.buildCitadelWall()
        }) else null
        val centralMountainF = if (buildAureliaCore) pool.submit(Callable {
            WorldCentralMountainBuilder.buildCentralMountainDetails()
        }) else null
        val baseWaterF = pool.submit(Callable { buildInlandFreshwaterMesh(includeAurelia, includeOuter) })

        return {
            val parts = ArrayList<ZonePartResult>(partFutures.size)
            var totalShadowFloats = 0
            for (f in partFutures) {
                val p = f.get()
                parts.add(p)
                totalShadowFloats += p.shadowVerts.size
            }
            val cattleRanch = cattleRanchF?.get()
            val townHall = townHallF?.get()
            val pigFarm = pigFarmF?.get()
            val poultryFarm = poultryFarmF?.get()
            val barracks = barracksF?.get()
            val archeryBarracks = archeryBarracksF?.get()
            val spearBarracks = spearBarracksF?.get()
            val cavalryBarracks = cavalryBarracksF?.get()
            val horseStable = horseStableF?.get()
            val siegeWorkshop = siegeWorkshopF?.get()
            val rallyPoint = rallyPointF?.get()
            val marketplace = marketplaceF?.get()
            val smelter = smelterF?.get()
            val orchard = orchardF?.get()
            val sawmill = sawmillF?.get()
            val clinic = clinicF?.get()
            val smallWarehouse = smallWarehouseF?.get()
            val mediumWarehouse = mediumWarehouseF?.get()
            val largeWarehouse = largeWarehouseF?.get()
            val tradingPost = tradingPostF?.get()
            val harbor = harborF?.get()
            val shipyard = shipyardF?.get()
            val pottery = potteryF?.get()
            val mushroomFarm = mushroomFarmF?.get()
            val silkwormFarm = silkwormFarmF?.get()
            val weavingMill = weavingMillF?.get()
            val garmentWorkshop = garmentWorkshopF?.get()
            val vineyard = vineyardF?.get()
            val winery = wineryF?.get()
            val saltPan = saltPanF?.get()
            val sugarcane = sugarcaneF?.get()
            val sandQuarry = sandQuarryF?.get()
            val glassworks = glassworksF?.get()
            val carriageWorkshop = carriageWorkshopF?.get()
            val armorWorkshop = armorWorkshopF?.get()
            val arrowWorkshop = arrowWorkshopF?.get()
            val pikeWorkshop = pikeWorkshopF?.get()
            val cannonWorkshop = cannonWorkshopF?.get()
            val university = universityF?.get()
            val researchInstitute = researchInstituteF?.get()
            val sanctuary = sanctuaryF?.get()
            val brickFactory = brickFactoryF?.get()
            val engineerCamp = engineerCampF?.get()
            val scoutCamp = scoutCampF?.get()
            val tavern = tavernF?.get()
            val archaeologyAcademy = archaeologyAcademyF?.get()
            val flowerMeadows = flowerMeadowsF.get()
            val coralReefs = coralReefsF.get()
            val mudflats = mudflatsF.get()
            val fossilRuins = fossilRuinsF.get()
            val rabbitRegions = rabbitRegionsF.get()
            val volcanoes = volcanoesF?.get()
            val citadelWall = citadelWallF?.get()
            val centralMountain = centralMountainF?.get()
            val baseWater = baseWaterF.get()

            val allChunks = ArrayList<WorldMatChunk>(parts.size * 12 + 240)
            for (p in parts) allChunks.addAll(p.meshChunks)
            for (p in parts) allChunks.addAll(p.forestChunks)
            cattleRanch?.let { allChunks.addAll(it.matChunks) }
            townHall?.let { allChunks.addAll(it.matChunks) }
            pigFarm?.let { allChunks.addAll(it.matChunks) }
            poultryFarm?.let { allChunks.addAll(it.matChunks) }
            barracks?.let { allChunks.addAll(it.matChunks) }
            archeryBarracks?.let { allChunks.addAll(it.matChunks) }
            spearBarracks?.let { allChunks.addAll(it.matChunks) }
            cavalryBarracks?.let { allChunks.addAll(it.matChunks) }
            horseStable?.let { allChunks.addAll(it.matChunks) }
            siegeWorkshop?.let { allChunks.addAll(it.matChunks) }
            rallyPoint?.let { allChunks.addAll(it.matChunks) }
            marketplace?.let { allChunks.addAll(it.matChunks) }
            smelter?.let { allChunks.addAll(it.matChunks) }
            orchard?.let { allChunks.addAll(it.matChunks) }
            sawmill?.let { allChunks.addAll(it.matChunks) }
            clinic?.let { allChunks.addAll(it.matChunks) }
            smallWarehouse?.let { allChunks.addAll(it.matChunks) }
            mediumWarehouse?.let { allChunks.addAll(it.matChunks) }
            largeWarehouse?.let { allChunks.addAll(it.matChunks) }
            tradingPost?.let { allChunks.addAll(it.matChunks) }
            harbor?.let { allChunks.addAll(it.matChunks) }
            shipyard?.let { allChunks.addAll(it.matChunks) }
            pottery?.let { allChunks.addAll(it.matChunks) }
            mushroomFarm?.let { allChunks.addAll(it.matChunks) }
            silkwormFarm?.let { allChunks.addAll(it.matChunks) }
            weavingMill?.let { allChunks.addAll(it.matChunks) }
            garmentWorkshop?.let { allChunks.addAll(it.matChunks) }
            vineyard?.let { allChunks.addAll(it.matChunks) }
            winery?.let { allChunks.addAll(it.matChunks) }
            saltPan?.let { allChunks.addAll(it.matChunks) }
            sugarcane?.let { allChunks.addAll(it.matChunks) }
            sandQuarry?.let { allChunks.addAll(it.matChunks) }
            glassworks?.let { allChunks.addAll(it.matChunks) }
            carriageWorkshop?.let { allChunks.addAll(it.matChunks) }
            armorWorkshop?.let { allChunks.addAll(it.matChunks) }
            arrowWorkshop?.let { allChunks.addAll(it.matChunks) }
            pikeWorkshop?.let { allChunks.addAll(it.matChunks) }
            cannonWorkshop?.let { allChunks.addAll(it.matChunks) }
            university?.let { allChunks.addAll(it.matChunks) }
            researchInstitute?.let { allChunks.addAll(it.matChunks) }
            sanctuary?.let { allChunks.addAll(it.matChunks) }
            brickFactory?.let { allChunks.addAll(it.matChunks) }
            engineerCamp?.let { allChunks.addAll(it.matChunks) }
            scoutCamp?.let { allChunks.addAll(it.matChunks) }
            tavern?.let { allChunks.addAll(it.matChunks) }
            archaeologyAcademy?.let { allChunks.addAll(it.matChunks) }
            allChunks.addAll(flowerMeadows.matChunks)
            allChunks.addAll(coralReefs.matChunks)
            allChunks.addAll(mudflats.matChunks)
            allChunks.addAll(fossilRuins.matChunks)
            allChunks.addAll(rabbitRegions.matChunks)
            volcanoes?.let { allChunks.addAll(it.matChunks) }
            citadelWall?.let { allChunks.addAll(it.matChunks) }
            centralMountain?.let { allChunks.addAll(it.matChunks) }

            val combinedShadows = FloatArray(
                totalShadowFloats +
                    (cattleRanch?.shadowVerts?.size ?: 0) +
                    (townHall?.shadowVerts?.size ?: 0) +
                    (pigFarm?.shadowVerts?.size ?: 0) +
                    (poultryFarm?.shadowVerts?.size ?: 0) +
                    (barracks?.shadowVerts?.size ?: 0) +
                    (archeryBarracks?.shadowVerts?.size ?: 0) +
                    (spearBarracks?.shadowVerts?.size ?: 0) +
                    (cavalryBarracks?.shadowVerts?.size ?: 0) +
                    (horseStable?.shadowVerts?.size ?: 0) +
                    (siegeWorkshop?.shadowVerts?.size ?: 0) +
                    (rallyPoint?.shadowVerts?.size ?: 0) +
                    (marketplace?.shadowVerts?.size ?: 0) +
                    (smelter?.shadowVerts?.size ?: 0) +
                    (orchard?.shadowVerts?.size ?: 0) +
                    (sawmill?.shadowVerts?.size ?: 0) +
                    (clinic?.shadowVerts?.size ?: 0) +
                    (smallWarehouse?.shadowVerts?.size ?: 0) +
                    (mediumWarehouse?.shadowVerts?.size ?: 0) +
                    (largeWarehouse?.shadowVerts?.size ?: 0) +
                    (tradingPost?.shadowVerts?.size ?: 0) +
                    (harbor?.shadowVerts?.size ?: 0) +
                    (shipyard?.shadowVerts?.size ?: 0) +
                    (pottery?.shadowVerts?.size ?: 0) +
                    (mushroomFarm?.shadowVerts?.size ?: 0) +
                    (silkwormFarm?.shadowVerts?.size ?: 0) +
                    (weavingMill?.shadowVerts?.size ?: 0) +
                    (garmentWorkshop?.shadowVerts?.size ?: 0) +
                    (vineyard?.shadowVerts?.size ?: 0) +
                    (winery?.shadowVerts?.size ?: 0) +
                    (saltPan?.shadowVerts?.size ?: 0) +
                    (sugarcane?.shadowVerts?.size ?: 0) +
                    (sandQuarry?.shadowVerts?.size ?: 0) +
                    (glassworks?.shadowVerts?.size ?: 0) +
                    (carriageWorkshop?.shadowVerts?.size ?: 0) +
                    (armorWorkshop?.shadowVerts?.size ?: 0) +
                    (arrowWorkshop?.shadowVerts?.size ?: 0) +
                    (pikeWorkshop?.shadowVerts?.size ?: 0) +
                    (cannonWorkshop?.shadowVerts?.size ?: 0) +
                    (university?.shadowVerts?.size ?: 0) +
                    (researchInstitute?.shadowVerts?.size ?: 0) +
                    (sanctuary?.shadowVerts?.size ?: 0) +
                    (brickFactory?.shadowVerts?.size ?: 0) +
                    (engineerCamp?.shadowVerts?.size ?: 0) +
                    (scoutCamp?.shadowVerts?.size ?: 0) +
                    (tavern?.shadowVerts?.size ?: 0) +
                    (archaeologyAcademy?.shadowVerts?.size ?: 0) +
                    flowerMeadows.shadowVerts.size +
                    mudflats.shadowVerts.size +
                    fossilRuins.shadowVerts.size +
                    rabbitRegions.shadowVerts.size +
                    (volcanoes?.shadowVerts?.size ?: 0) +
                    (citadelWall?.shadowVerts?.size ?: 0) +
                    (centralMountain?.shadowVerts?.size ?: 0)
            )
            var sOff = 0
            for (p in parts) {
                val sv = p.shadowVerts
                if (sv.isNotEmpty()) {
                    System.arraycopy(sv, 0, combinedShadows, sOff, sv.size)
                    sOff += sv.size
                }
            }
            cattleRanch?.shadowVerts?.let { System.arraycopy(it, 0, combinedShadows, sOff, it.size); sOff += it.size }
            townHall?.shadowVerts?.let { System.arraycopy(it, 0, combinedShadows, sOff, it.size); sOff += it.size }
            pigFarm?.shadowVerts?.let { System.arraycopy(it, 0, combinedShadows, sOff, it.size); sOff += it.size }
            poultryFarm?.shadowVerts?.let { System.arraycopy(it, 0, combinedShadows, sOff, it.size); sOff += it.size }
            barracks?.shadowVerts?.let { System.arraycopy(it, 0, combinedShadows, sOff, it.size); sOff += it.size }
            archeryBarracks?.shadowVerts?.let { System.arraycopy(it, 0, combinedShadows, sOff, it.size); sOff += it.size }
            spearBarracks?.shadowVerts?.let { System.arraycopy(it, 0, combinedShadows, sOff, it.size); sOff += it.size }
            cavalryBarracks?.shadowVerts?.let { System.arraycopy(it, 0, combinedShadows, sOff, it.size); sOff += it.size }
            horseStable?.shadowVerts?.let { System.arraycopy(it, 0, combinedShadows, sOff, it.size); sOff += it.size }
            siegeWorkshop?.shadowVerts?.let { System.arraycopy(it, 0, combinedShadows, sOff, it.size); sOff += it.size }
            rallyPoint?.shadowVerts?.let { System.arraycopy(it, 0, combinedShadows, sOff, it.size); sOff += it.size }
            marketplace?.shadowVerts?.let { System.arraycopy(it, 0, combinedShadows, sOff, it.size); sOff += it.size }
            smelter?.shadowVerts?.let { System.arraycopy(it, 0, combinedShadows, sOff, it.size); sOff += it.size }
            orchard?.shadowVerts?.let { System.arraycopy(it, 0, combinedShadows, sOff, it.size); sOff += it.size }
            sawmill?.shadowVerts?.let { System.arraycopy(it, 0, combinedShadows, sOff, it.size); sOff += it.size }
            clinic?.shadowVerts?.let { System.arraycopy(it, 0, combinedShadows, sOff, it.size); sOff += it.size }
            smallWarehouse?.shadowVerts?.let { System.arraycopy(it, 0, combinedShadows, sOff, it.size); sOff += it.size }
            mediumWarehouse?.shadowVerts?.let { System.arraycopy(it, 0, combinedShadows, sOff, it.size); sOff += it.size }
            largeWarehouse?.shadowVerts?.let { System.arraycopy(it, 0, combinedShadows, sOff, it.size); sOff += it.size }
            tradingPost?.shadowVerts?.let { System.arraycopy(it, 0, combinedShadows, sOff, it.size); sOff += it.size }
            harbor?.shadowVerts?.let { System.arraycopy(it, 0, combinedShadows, sOff, it.size); sOff += it.size }
            shipyard?.shadowVerts?.let { System.arraycopy(it, 0, combinedShadows, sOff, it.size); sOff += it.size }
            pottery?.shadowVerts?.let { System.arraycopy(it, 0, combinedShadows, sOff, it.size); sOff += it.size }
            mushroomFarm?.shadowVerts?.let { System.arraycopy(it, 0, combinedShadows, sOff, it.size); sOff += it.size }
            silkwormFarm?.shadowVerts?.let { System.arraycopy(it, 0, combinedShadows, sOff, it.size); sOff += it.size }
            weavingMill?.shadowVerts?.let { System.arraycopy(it, 0, combinedShadows, sOff, it.size); sOff += it.size }
            garmentWorkshop?.shadowVerts?.let { System.arraycopy(it, 0, combinedShadows, sOff, it.size); sOff += it.size }
            vineyard?.shadowVerts?.let { System.arraycopy(it, 0, combinedShadows, sOff, it.size); sOff += it.size }
            winery?.shadowVerts?.let { System.arraycopy(it, 0, combinedShadows, sOff, it.size); sOff += it.size }
            saltPan?.shadowVerts?.let { System.arraycopy(it, 0, combinedShadows, sOff, it.size); sOff += it.size }
            sugarcane?.shadowVerts?.let { System.arraycopy(it, 0, combinedShadows, sOff, it.size); sOff += it.size }
            sandQuarry?.shadowVerts?.let { System.arraycopy(it, 0, combinedShadows, sOff, it.size); sOff += it.size }
            glassworks?.shadowVerts?.let { System.arraycopy(it, 0, combinedShadows, sOff, it.size); sOff += it.size }
            carriageWorkshop?.shadowVerts?.let { System.arraycopy(it, 0, combinedShadows, sOff, it.size); sOff += it.size }
            armorWorkshop?.shadowVerts?.let { System.arraycopy(it, 0, combinedShadows, sOff, it.size); sOff += it.size }
            arrowWorkshop?.shadowVerts?.let { System.arraycopy(it, 0, combinedShadows, sOff, it.size); sOff += it.size }
            pikeWorkshop?.shadowVerts?.let { System.arraycopy(it, 0, combinedShadows, sOff, it.size); sOff += it.size }
            cannonWorkshop?.shadowVerts?.let { System.arraycopy(it, 0, combinedShadows, sOff, it.size); sOff += it.size }
            university?.shadowVerts?.let { System.arraycopy(it, 0, combinedShadows, sOff, it.size); sOff += it.size }
            researchInstitute?.shadowVerts?.let { System.arraycopy(it, 0, combinedShadows, sOff, it.size); sOff += it.size }
            sanctuary?.shadowVerts?.let { System.arraycopy(it, 0, combinedShadows, sOff, it.size); sOff += it.size }
            brickFactory?.shadowVerts?.let { System.arraycopy(it, 0, combinedShadows, sOff, it.size); sOff += it.size }
            engineerCamp?.shadowVerts?.let { System.arraycopy(it, 0, combinedShadows, sOff, it.size); sOff += it.size }
            scoutCamp?.shadowVerts?.let { System.arraycopy(it, 0, combinedShadows, sOff, it.size); sOff += it.size }
            tavern?.shadowVerts?.let { System.arraycopy(it, 0, combinedShadows, sOff, it.size); sOff += it.size }
            archaeologyAcademy?.shadowVerts?.let { System.arraycopy(it, 0, combinedShadows, sOff, it.size); sOff += it.size }
            if (flowerMeadows.shadowVerts.isNotEmpty()) {
                System.arraycopy(flowerMeadows.shadowVerts, 0, combinedShadows, sOff, flowerMeadows.shadowVerts.size)
                sOff += flowerMeadows.shadowVerts.size
            }
            if (mudflats.shadowVerts.isNotEmpty()) {
                System.arraycopy(mudflats.shadowVerts, 0, combinedShadows, sOff, mudflats.shadowVerts.size)
                sOff += mudflats.shadowVerts.size
            }
            if (fossilRuins.shadowVerts.isNotEmpty()) {
                System.arraycopy(fossilRuins.shadowVerts, 0, combinedShadows, sOff, fossilRuins.shadowVerts.size)
                sOff += fossilRuins.shadowVerts.size
            }
            if (rabbitRegions.shadowVerts.isNotEmpty()) {
                System.arraycopy(rabbitRegions.shadowVerts, 0, combinedShadows, sOff, rabbitRegions.shadowVerts.size)
                sOff += rabbitRegions.shadowVerts.size
            }
            volcanoes?.shadowVerts?.let {
                if (it.isNotEmpty()) {
                    System.arraycopy(it, 0, combinedShadows, sOff, it.size)
                    sOff += it.size
                }
            }
            citadelWall?.shadowVerts?.let {
                if (it.isNotEmpty()) {
                    System.arraycopy(it, 0, combinedShadows, sOff, it.size)
                    sOff += it.size
                }
            }
            centralMountain?.shadowVerts?.let {
                if (it.isNotEmpty()) {
                    System.arraycopy(it, 0, combinedShadows, sOff, it.size)
                    sOff += it.size
                }
            }

            val combinedWater = FloatArray(
                baseWater.size +
                    (cattleRanch?.waterVerts?.size ?: 0) +
                    (pigFarm?.waterVerts?.size ?: 0) +
                    (poultryFarm?.waterVerts?.size ?: 0) +
                    (horseStable?.waterVerts?.size ?: 0) +
                    (siegeWorkshop?.waterVerts?.size ?: 0) +
                    (rallyPoint?.waterVerts?.size ?: 0) +
                    (marketplace?.waterVerts?.size ?: 0) +
                    (smelter?.waterVerts?.size ?: 0) +
                    (orchard?.waterVerts?.size ?: 0) +
                    (sawmill?.waterVerts?.size ?: 0) +
                    (clinic?.waterVerts?.size ?: 0) +
                    (smallWarehouse?.waterVerts?.size ?: 0) +
                    (mediumWarehouse?.waterVerts?.size ?: 0) +
                    (largeWarehouse?.waterVerts?.size ?: 0) +
                    (pottery?.waterVerts?.size ?: 0) +
                    (mushroomFarm?.waterVerts?.size ?: 0) +
                    (silkwormFarm?.waterVerts?.size ?: 0) +
                    (weavingMill?.waterVerts?.size ?: 0) +
                    (garmentWorkshop?.waterVerts?.size ?: 0) +
                    (vineyard?.waterVerts?.size ?: 0) +
                    (winery?.waterVerts?.size ?: 0) +
                    (saltPan?.waterVerts?.size ?: 0) +
                    (sugarcane?.waterVerts?.size ?: 0) +
                    (sandQuarry?.waterVerts?.size ?: 0) +
                    (glassworks?.waterVerts?.size ?: 0) +
                    (carriageWorkshop?.waterVerts?.size ?: 0) +
                    (armorWorkshop?.waterVerts?.size ?: 0) +
                    (arrowWorkshop?.waterVerts?.size ?: 0) +
                    (pikeWorkshop?.waterVerts?.size ?: 0) +
                    (cannonWorkshop?.waterVerts?.size ?: 0) +
                    (university?.waterVerts?.size ?: 0) +
                    (researchInstitute?.waterVerts?.size ?: 0) +
                    (sanctuary?.waterVerts?.size ?: 0) +
                    (brickFactory?.waterVerts?.size ?: 0) +
                    (engineerCamp?.waterVerts?.size ?: 0) +
                    (scoutCamp?.waterVerts?.size ?: 0) +
                    (tavern?.waterVerts?.size ?: 0) +
                    (archaeologyAcademy?.waterVerts?.size ?: 0) +
                    mudflats.waterVerts.size +
                    fossilRuins.waterVerts.size +
                    rabbitRegions.waterVerts.size
            )
            var wOff = 0
            System.arraycopy(baseWater, 0, combinedWater, wOff, baseWater.size); wOff += baseWater.size
            cattleRanch?.waterVerts?.let { System.arraycopy(it, 0, combinedWater, wOff, it.size); wOff += it.size }
            pigFarm?.waterVerts?.let { System.arraycopy(it, 0, combinedWater, wOff, it.size); wOff += it.size }
            poultryFarm?.waterVerts?.let { System.arraycopy(it, 0, combinedWater, wOff, it.size); wOff += it.size }
            horseStable?.waterVerts?.let { System.arraycopy(it, 0, combinedWater, wOff, it.size); wOff += it.size }
            siegeWorkshop?.waterVerts?.let { System.arraycopy(it, 0, combinedWater, wOff, it.size); wOff += it.size }
            rallyPoint?.waterVerts?.let { System.arraycopy(it, 0, combinedWater, wOff, it.size); wOff += it.size }
            marketplace?.waterVerts?.let { System.arraycopy(it, 0, combinedWater, wOff, it.size); wOff += it.size }
            smelter?.waterVerts?.let { System.arraycopy(it, 0, combinedWater, wOff, it.size); wOff += it.size }
            orchard?.waterVerts?.let { System.arraycopy(it, 0, combinedWater, wOff, it.size); wOff += it.size }
            sawmill?.waterVerts?.let { System.arraycopy(it, 0, combinedWater, wOff, it.size); wOff += it.size }
            clinic?.waterVerts?.let { System.arraycopy(it, 0, combinedWater, wOff, it.size); wOff += it.size }
            smallWarehouse?.waterVerts?.let { System.arraycopy(it, 0, combinedWater, wOff, it.size); wOff += it.size }
            mediumWarehouse?.waterVerts?.let { System.arraycopy(it, 0, combinedWater, wOff, it.size); wOff += it.size }
            largeWarehouse?.waterVerts?.let { System.arraycopy(it, 0, combinedWater, wOff, it.size); wOff += it.size }
            pottery?.waterVerts?.let { System.arraycopy(it, 0, combinedWater, wOff, it.size); wOff += it.size }
            mushroomFarm?.waterVerts?.let { System.arraycopy(it, 0, combinedWater, wOff, it.size); wOff += it.size }
            silkwormFarm?.waterVerts?.let { System.arraycopy(it, 0, combinedWater, wOff, it.size); wOff += it.size }
            weavingMill?.waterVerts?.let { System.arraycopy(it, 0, combinedWater, wOff, it.size); wOff += it.size }
            garmentWorkshop?.waterVerts?.let { System.arraycopy(it, 0, combinedWater, wOff, it.size); wOff += it.size }
            vineyard?.waterVerts?.let { System.arraycopy(it, 0, combinedWater, wOff, it.size); wOff += it.size }
            winery?.waterVerts?.let { System.arraycopy(it, 0, combinedWater, wOff, it.size); wOff += it.size }
            saltPan?.waterVerts?.let { System.arraycopy(it, 0, combinedWater, wOff, it.size); wOff += it.size }
            sugarcane?.waterVerts?.let { System.arraycopy(it, 0, combinedWater, wOff, it.size); wOff += it.size }
            sandQuarry?.waterVerts?.let { System.arraycopy(it, 0, combinedWater, wOff, it.size); wOff += it.size }
            glassworks?.waterVerts?.let { System.arraycopy(it, 0, combinedWater, wOff, it.size); wOff += it.size }
            carriageWorkshop?.waterVerts?.let { System.arraycopy(it, 0, combinedWater, wOff, it.size); wOff += it.size }
            armorWorkshop?.waterVerts?.let { System.arraycopy(it, 0, combinedWater, wOff, it.size); wOff += it.size }
            arrowWorkshop?.waterVerts?.let { System.arraycopy(it, 0, combinedWater, wOff, it.size); wOff += it.size }
            pikeWorkshop?.waterVerts?.let { System.arraycopy(it, 0, combinedWater, wOff, it.size); wOff += it.size }
            cannonWorkshop?.waterVerts?.let { System.arraycopy(it, 0, combinedWater, wOff, it.size); wOff += it.size }
            university?.waterVerts?.let { System.arraycopy(it, 0, combinedWater, wOff, it.size); wOff += it.size }
            researchInstitute?.waterVerts?.let { System.arraycopy(it, 0, combinedWater, wOff, it.size); wOff += it.size }
            sanctuary?.waterVerts?.let { System.arraycopy(it, 0, combinedWater, wOff, it.size); wOff += it.size }
            brickFactory?.waterVerts?.let { System.arraycopy(it, 0, combinedWater, wOff, it.size); wOff += it.size }
            engineerCamp?.waterVerts?.let { System.arraycopy(it, 0, combinedWater, wOff, it.size); wOff += it.size }
            scoutCamp?.waterVerts?.let { System.arraycopy(it, 0, combinedWater, wOff, it.size); wOff += it.size }
            tavern?.waterVerts?.let { System.arraycopy(it, 0, combinedWater, wOff, it.size); wOff += it.size }
            archaeologyAcademy?.waterVerts?.let { System.arraycopy(it, 0, combinedWater, wOff, it.size); wOff += it.size }
            if (mudflats.waterVerts.isNotEmpty()) {
                System.arraycopy(mudflats.waterVerts, 0, combinedWater, wOff, mudflats.waterVerts.size)
                wOff += mudflats.waterVerts.size
            }
            if (fossilRuins.waterVerts.isNotEmpty()) {
                System.arraycopy(fossilRuins.waterVerts, 0, combinedWater, wOff, fossilRuins.waterVerts.size)
                wOff += fossilRuins.waterVerts.size
            }
            if (rabbitRegions.waterVerts.isNotEmpty()) {
                System.arraycopy(rabbitRegions.waterVerts, 0, combinedWater, wOff, rabbitRegions.waterVerts.size)
                wOff += rabbitRegions.waterVerts.size
            }

            WorldTerrainZonesData(allChunks, combinedShadows, combinedWater)
        }
    }

    fun buildZonePhase(includeAurelia: Boolean, includeOuter: Boolean): WorldTerrainZonesData {
        val workers = Runtime.getRuntime().availableProcessors().coerceIn(2, 8)
        val pool = Executors.newFixedThreadPool(workers) { r ->
            Thread(r, "TerrainZoneWorker").apply {
                isDaemon = true
                priority = Thread.NORM_PRIORITY
            }
        }
        return try {
            submitZonePhase(pool, includeAurelia, includeOuter).invoke()
        } finally {
            pool.shutdownNow()
        }
    }

    fun buildAllZones(): WorldTerrainZonesData =
        buildZonePhase(includeAurelia = true, includeOuter = true)

    private enum class ForestBiomeStyle {
        TEMPERATE, NORDIC, CANYON, OASIS, TROPICAL
    }

    private fun forestBiomeStyleFor(x: Float, z: Float): ForestBiomeStyle {
        if (WorldGeography.isTemperateUnifiedStyle) return ForestBiomeStyle.TEMPERATE
        return when {
            x in WorldGeography.TIER4_MIN_X..WorldGeography.TIER4_MAX_X &&
                z in WorldGeography.TIER4_MIN_Z..WorldGeography.TIER4_MAX_Z -> ForestBiomeStyle.NORDIC
            x in WorldGeography.TIER5_MIN_X..WorldGeography.TIER5_MAX_X &&
                z in WorldGeography.TIER5_MIN_Z..WorldGeography.TIER5_MAX_Z -> ForestBiomeStyle.CANYON
            x in WorldGeography.TIER6_MIN_X..WorldGeography.TIER6_MAX_X &&
                z in WorldGeography.TIER6_MIN_Z..WorldGeography.TIER6_MAX_Z -> ForestBiomeStyle.OASIS
            x in WorldGeography.TIER7_MIN_X..WorldGeography.TIER7_MAX_X &&
                z in WorldGeography.TIER7_MIN_Z..WorldGeography.TIER7_MAX_Z -> ForestBiomeStyle.TROPICAL
            else -> ForestBiomeStyle.TEMPERATE
        }
    }

    // =========================================================================
    // ZONE 1: 깊은 숲 (ANCIENT OAK & CONIFER WOODLAND + BIOME FOREST ZONES)
    // =========================================================================
    private fun buildForestZone(
        mesh: ZoneMeshBuilder,
        forest: WorldForestBuilder,
        shadows: ZoneShadowBuilder,
        cx: Float = WorldGeography.FOREST_X,
        cz: Float = WorldGeography.FOREST_Z,
        zoneR: Float = WorldGeography.FOREST_R,
        rngSeed: Int = 11047,
        seedStart: Int = 5001,
        coreTreeTarget: Int = 165,
        totalTreeTarget: Int = 215,
        undergrowthCount: Int = 105,
        treeScaleMul: Float = 1.0f,
        biomeStyle: ForestBiomeStyle = ForestBiomeStyle.TEMPERATE
    ) {
        val rng = FastRng(rngSeed)
        var seed = seedStart
        val radiusRatio = zoneR / WorldGeography.FOREST_R
        val gapMul = if (radiusRatio > 1.25f) 1.55f else 1.0f

        // 1A. Woodcutter's rustic timber cabin nestled snugly inside a small sunlit woodland glade
        val cabX = cx + 8f
        val cabZ = cz + 7f
        val cabY = terrainY(cabX, cabZ)
        val cabRot = -0.34f
        mesh.addRotBox(MatId.STONE_LIGHT, cabX, cabY - 4.8f, cabZ, 10.6f, 5.6f, 7.8f, cabRot, 0.86f, 0.84f, 0.80f)
        mesh.addRotBox(MatId.TIMBER_BARN, cabX, cabY + 0.8f, cabZ, 9.8f, 3.8f, 7.0f, cabRot, 0.92f, 0.84f, 0.72f)
        mesh.addPitchedRoof(MatId.ROOF_THATCH, MatId.TIMBER_BARN, cabX, cabY + 4.55f, cabZ, 10.2f, 7.2f, 3.2f, cabRot, 0.96f, 0.92f, 0.82f)
        val pCos = cos(cabRot); val pSin = sin(cabRot)
        for (lx in floatArrayOf(-3.8f, 3.8f)) {
            val px = cabX + lx * pCos - 4.7f * pSin
            val pz = cabZ + lx * pSin + 4.7f * pCos
            val pGround = min(cabY - 0.5f, terrainY(px, pz) - 0.8f)
            mesh.addRotBox(MatId.TIMBER_DARK, px, pGround, pz, 0.34f, (cabY + 4.45f) - pGround, 0.34f, cabRot)
        }
        val chX = cabX - 3.6f * pCos - (-2.2f) * pSin
        val chZ = cabZ - 3.6f * pSin + (-2.2f) * pCos
        mesh.addRotBox(MatId.STONE_LIGHT, chX, cabY - 2.5f, chZ, 1.35f, 10.8f, 1.35f, cabRot, 0.80f, 0.78f, 0.75f)
        shadows.addShadow(cabX, cabZ, 7.5f, 1.32f)

        // 1B. Stacked cut timber log piles, chopping tree stumps & fallen mossy ancient logs
        val isRegionalForest = (abs(cx) >= 600f || abs(cz) >= 600f)
        val logPiles = if (isRegionalForest) {
            arrayOf(floatArrayOf(cabX - 11f, cabZ + 6f, 0.25f))
        } else {
            arrayOf(
                floatArrayOf(cabX - 11f, cabZ + 6f, 0.25f),
                floatArrayOf(cabX - 13f, cabZ - 1f, 0.42f),
                floatArrayOf(cabX + 11f, cabZ + 6f, -0.50f),
                floatArrayOf(cabX + 10f, cabZ - 7f, 0.85f),
                floatArrayOf(cabX - 2f, cabZ + 11f, -0.15f)
            )
        }
        for (lp in logPiles) {
            val lx = lp[0]; val lz = lp[1]; val lRot = lp[2]
            val ly = terrainY(lx, lz)
            val nx = -sin(lRot); val nz = cos(lRot)
            val maxRow = if (isRegionalForest) 1 else 2
            for (row in 0..maxRow) {
                val count = (if (isRegionalForest) 3 else 4) - row
                val yLog = ly + 0.34f + row * 0.54f
                for (k in 0 until count) {
                    val off = (k - (count - 1) * 0.5f) * 0.68f
                    mesh.addHorizontalCylinder(
                        MatId.TREE_BARK, lx + nx * off, yLog, lz + nz * off,
                        0.34f, 4.4f, lRot, if (isRegionalForest) 5 else 7, 0.90f, 0.82f, 0.72f
                    )
                }
            }
            shadows.addShadow(lx, lz, 3.0f, 1.25f)
        }
        // Chopping stumps & fallen ancient mossy timber scattered beneath the deep forest canopy
        if (!isRegionalForest) {
            for (i in 0 until 20) {
                val a = rng.nextFloat() * TWO_PI
                val rad = if (i < 6) 11f + rng.nextFloat() * 14f else 18f + rng.nextFloat() * (68f * radiusRatio)
                val sx = cx + cos(a) * rad
                val sz = cz + sin(a) * rad
                if (hypot(sx - cabX, sz - cabZ) < 10.5f) continue
                if (WorldGeography.isNearCitadelWall(sx, sz, 11.5f)) continue
                val sy = terrainY(sx, sz)
                if (i < 8) {
                    mesh.addCylinder(MatId.TREE_BARK, sx, sy - 0.15f, sz, 0.62f, 0.50f, 0.90f, 8, 0.88f, 0.80f, 0.70f)
                } else {
                    mesh.addHorizontalCylinder(MatId.TREE_BARK, sx, sy + 0.36f, sz, 0.48f, 5.6f + rng.nextFloat() * 3.4f, rng.nextFloat() * TWO_PI, 7, 0.72f, 0.80f, 0.62f)
                }
            }
        }

        // Rich deep-woodland botanical palettes (harmonious with Aurelia, deeper & lusher inside the primeval forest)
        val deepOakPal = arrayOf(
            floatArrayOf(0.84f, 0.96f, 0.78f),
            floatArrayOf(0.76f, 0.90f, 0.74f),
            floatArrayOf(0.92f, 0.98f, 0.80f),
            floatArrayOf(0.72f, 0.88f, 0.76f),
            floatArrayOf(1.00f, 0.96f, 0.78f) // warm sunlit canopy crown accent
        )
        val deepConiferPal = arrayOf(
            floatArrayOf(0.66f, 0.86f, 0.74f),
            floatArrayOf(0.60f, 0.82f, 0.72f),
            floatArrayOf(0.74f, 0.92f, 0.78f),
            floatArrayOf(0.68f, 0.88f, 0.76f)
        )

        fun addBiomeForestTree(tx: Float, ty: Float, tz: Float, sc: Float, rot: Float, isHero: Boolean, isCore: Boolean) {
            val yOff = if (isCore) 0.28f else 0.22f
            when (biomeStyle) {
                ForestBiomeStyle.TEMPERATE -> {
                    val conChance = if (isCore) 0.52f else 0.44f
                    if (rng.nextFloat() < conChance) {
                        val pal = if (isCore) deepConiferPal[rng.nextInt(deepConiferPal.size)] else CONIFER_PAL[rng.nextInt(CONIFER_PAL.size)]
                        forest.addConiferTree(tx, ty - yOff, tz, sc * if (isCore) 1.12f else 1.06f, rot, seed++, pal[0], pal[1], pal[2], detailed = isHero)
                        shadows.addShadow(tx, tz, (if (isCore) 2.05f else 1.85f) * sc, if (isCore) 1.50f else 1.48f)
                    } else {
                        val pal = if (isCore) deepOakPal[rng.nextInt(deepOakPal.size)] else OAK_PAL[rng.nextInt(OAK_PAL.size)]
                        forest.addOakTree(tx, ty - yOff, tz, sc * if (isCore) 1.04f else 1.0f, rot, seed++, pal[0], pal[1], pal[2], detailed = isHero)
                        shadows.addShadow(tx, tz, (if (isCore) 2.45f else 2.25f) * sc, if (isCore) 1.40f else 1.38f)
                    }
                }
                ForestBiomeStyle.NORDIC -> {
                    if (rng.nextFloat() < 0.85f) {
                        val pal = deepConiferPal[rng.nextInt(deepConiferPal.size)]
                        forest.addConiferTree(tx, ty - yOff, tz, sc * 1.15f, rot, seed++, pal[0] * 0.94f, pal[1] * 0.98f, pal[2] * 1.06f, detailed = isHero)
                        shadows.addShadow(tx, tz, 2.00f * sc, 1.52f)
                    } else {
                        val pal = OAK_PAL[rng.nextInt(OAK_PAL.size)]
                        forest.addOakTree(tx, ty - yOff, tz, sc * 0.96f, rot, seed++, pal[0] * 0.90f, pal[1] * 0.96f, pal[2] * 1.02f, detailed = isHero)
                        shadows.addShadow(tx, tz, 2.25f * sc, 1.38f)
                    }
                }
                ForestBiomeStyle.CANYON -> {
                    if (rng.nextFloat() < 0.45f) {
                        val pal = CONIFER_PAL[rng.nextInt(CONIFER_PAL.size)]
                        forest.addConiferTree(tx, ty - yOff, tz, sc * 1.02f, rot, seed++, pal[0] * 1.12f, pal[1] * 0.96f, pal[2] * 0.78f, detailed = isHero)
                        shadows.addShadow(tx, tz, 1.85f * sc, 1.46f)
                    } else {
                        val pal = OAK_PAL[rng.nextInt(OAK_PAL.size)]
                        forest.addOakTree(tx, ty - yOff, tz, sc * 0.98f, rot, seed++, pal[0] * 1.14f, pal[1] * 0.94f, pal[2] * 0.72f, detailed = isHero)
                        shadows.addShadow(tx, tz, 2.20f * sc, 1.38f)
                    }
                }
                ForestBiomeStyle.OASIS -> {
                    if (rng.nextFloat() < 0.55f) {
                        forest.addOasisPalm(tx, ty - yOff, tz, sc * 1.08f, rot, seed++)
                        shadows.addShadow(tx, tz, 1.75f * sc, 1.46f)
                    } else {
                        forest.addSavannaAcacia(tx, ty - yOff, tz, sc * 1.05f, rot, seed++)
                        shadows.addShadow(tx, tz, 2.40f * sc, 1.32f)
                    }
                }
                ForestBiomeStyle.TROPICAL -> {
                    val roll = rng.nextFloat()
                    when {
                        roll < 0.24f -> {
                            forest.addAmazonKapokGiant(tx, ty - yOff, tz, sc * 1.18f, rot, seed++)
                            shadows.addShadow(tx, tz, 3.05f * sc, 1.30f)
                        }
                        roll < 0.68f -> {
                            forest.addAmazonCanopyTree(
                                tx, ty - yOff, tz, sc * 1.12f, rot, seed++,
                                0.68f + rng.nextFloat() * 0.16f,
                                1.00f + rng.nextFloat() * 0.14f,
                                0.62f + rng.nextFloat() * 0.12f
                            )
                            shadows.addShadow(tx, tz, 2.55f * sc, 1.36f)
                        }
                        roll < 0.86f -> {
                            forest.addAmazonAcaiPalm(tx, ty - yOff, tz, sc * 1.10f, rot, seed++)
                            shadows.addShadow(tx, tz, 1.75f * sc, 1.44f)
                        }
                        else -> {
                            forest.addAmazonGiantFern(tx, ty - yOff, tz, sc * 0.96f, rot, seed++)
                            shadows.addShadow(tx, tz, 1.38f * sc, 1.30f)
                        }
                    }
                }
            }
        }

        // 1C. Unmistakable Dense Multi-Tier Primeval Forest Core + Organically Feathered Outer Woodland
        // Dense interlocking canopy of towering ancient trees in the core smoothly thinning outward
        val placed = ArrayList<FloatArray>(totalTreeTarget + 16)
        // First pass: dense primeval woodland interior (interlocking canopy right up to the cozy woodcutter's clearing!)
        for (attempt in 0 until 1500) {
            if (placed.size >= coreTreeTarget) break
            val ang = rng.nextFloat() * TWO_PI
            val edgeJitter = 1f + 0.22f * sin(ang * 3f + 0.5f) + 0.14f * cos(ang * 5f - 1.2f) + 0.08f * sin(ang * 7f + 2.1f)
            val rad = sqrt(rng.nextFloat()) * (zoneR * 0.86f) * edgeJitter
            val tx = cx + cos(ang) * rad
            val tz = cz + sin(ang) * rad
            // Keep ONLY a snug rustic clearing around the cabin & immediately adjacent log stacks
            if (hypot(tx - cabX, tz - cabZ) < 13.5f) continue
            // Condition 2: Clear forest trees along the Aurelia fortress wall path so the wall stands cleanly in its place
            if (!isRegionalForest && WorldGeography.isNearCitadelWall(tx, tz, 12.0f)) continue
            // Keep a narrow winding mossy forest entrance path on the SE side of the cabin
            if (tx > cabX - 4f && tx < cabX + 36f && abs((tz - cabZ) - (tx - cabX) * 0.55f) < 4.2f) continue
            val coreT = (rad / (zoneR * 0.86f)).coerceIn(0f, 1f)
            val minGap = (5.4f + coreT * 2.4f) * gapMul
            var tooClose = false
            for (p in placed) {
                val dx = p[0] - tx; val dz = p[1] - tz
                if (dx * dx + dz * dz < minGap * minGap) { tooClose = true; break }
            }
            if (tooClose) continue
            placed.add(floatArrayOf(tx, tz))
            val ty = terrainY(tx, tz)
            // Towering ancient woodland canopy (1.75 .. 2.85x scale!) so the forest immediately towers above open plains
            val sc = (1.75f + rng.nextFloat() * 1.12f) * (1.06f - coreT * 0.16f) * treeScaleMul
            val rot = rng.nextFloat() * TWO_PI
            val isHero = if (radiusRatio > 1.25f) false else ((placed.size % 3 == 0) || rad < 38f)
            addBiomeForestTree(tx, ty, tz, sc, rot, isHero = isHero, isCore = true)
        }

        // Second pass: organically feathered outer woodland groves dissolving smoothly into surrounding terrain
        for (attempt in 0 until 520) {
            if (placed.size >= totalTreeTarget) break
            val ang = rng.nextFloat() * TWO_PI
            val edgeJitter = 1f + 0.24f * sin(ang * 3f + 0.5f) + 0.15f * cos(ang * 5f - 1.2f)
            val fringeT = rng.nextFloat()
            val rad = (zoneR * 0.72f + fringeT * (52f * radiusRatio)) * edgeJitter
            val tx = cx + cos(ang) * rad
            val tz = cz + sin(ang) * rad
            if (!isRegionalForest && WorldGeography.isNearCitadelWall(tx, tz, 12.0f)) continue
            val minGap = (7.8f + fringeT * 10.5f) * gapMul
            var tooClose = false
            for (p in placed) {
                val dx = p[0] - tx; val dz = p[1] - tz
                if (dx * dx + dz * dz < minGap * minGap) { tooClose = true; break }
            }
            if (tooClose) continue
            placed.add(floatArrayOf(tx, tz))
            val ty = terrainY(tx, tz)
            // Transition scale smoothly down toward normal countryside tree scale at the outer fringe
            val sc = (1.25f + rng.nextFloat() * 0.95f) * (1.12f - fringeT * 0.24f) * treeScaleMul
            val rot = rng.nextFloat() * TWO_PI
            addBiomeForestTree(tx, ty, tz, sc, rot, isHero = false, isCore = false)
        }

        // 1D. Thick Multi-Tier Woodland Undergrowth (dense shrubs, forest ferns & mossy forest boulders)
        val shrubCutoff = (undergrowthCount * 58) / 105
        val fernCutoff = (undergrowthCount * 88) / 105
        for (i in 0 until undergrowthCount) {
            val ang = rng.nextFloat() * TWO_PI
            val edgeJitter = 1f + 0.20f * sin(ang * 3f + 0.5f) + 0.12f * cos(ang * 5f - 1.2f)
            val rad = sqrt(rng.nextFloat()) * (zoneR * 0.95f) * edgeJitter
            val ux = cx + cos(ang) * rad
            val uz = cz + sin(ang) * rad
            if (hypot(ux - cabX, uz - cabZ) < 11.5f) continue
            if (!isRegionalForest && WorldGeography.isNearCitadelWall(ux, uz, 10.5f)) continue
            val uy = terrainY(ux, uz)
            when {
                i < shrubCutoff -> {
                    val pal = deepOakPal[rng.nextInt(deepOakPal.size)]
                    val sc = (0.85f + rng.nextFloat() * 0.95f) * treeScaleMul.coerceAtMost(1.25f)
                    forest.addShrub(ux, uy - 0.06f, uz, sc, seed++, pal[0] * 0.88f, pal[1] * 0.94f, pal[2] * 0.82f)
                    shadows.addShadow(ux, uz, 1.25f * sc, 1.28f)
                }
                i < fernCutoff -> {
                    // Lush forest floor fern tufts under the canopy
                    val w = 1.25f + rng.nextFloat() * 0.95f
                    val h = 0.85f + rng.nextFloat() * 0.72f
                    mesh.addGrassOrReedTuft(ux, uy, uz, w, h, rng.nextFloat() * TWO_PI, 0.62f, 0.84f, 0.56f)
                }
                else -> {
                    val s = 1.2f + rng.nextFloat() * 1.8f
                    val (cr, cg, cb) = when (biomeStyle) {
                        ForestBiomeStyle.CANYON -> Triple(0.66f, 0.36f, 0.24f)
                        ForestBiomeStyle.OASIS -> Triple(0.68f, 0.56f, 0.38f)
                        ForestBiomeStyle.NORDIC -> Triple(0.50f, 0.54f, 0.58f)
                        else -> Triple(0.44f, 0.50f, 0.38f)
                    }
                    mesh.addSculptedCrag(ux, uy - 0.25f, uz, s * 1.25f, s * 0.85f, s * 1.05f, rng.nextFloat() * TWO_PI, seed++, cr, cg, cb, sides = if (isRegionalForest) 4 else 9)
                }
            }
        }
    }

    // =========================================================================
    // ZONE 2: 철광산 (ULTRA-PRECISION IRON MINE & STEPPED HEMATITE MASSIF)
    // 2-tier curved stepped iron-slate & rust-hematite amphitheater benches,
    // monumental fractured iron-mountain massif peaks, dual timber-shored mine
    // adit portals with inclined wooden ore chute, cliffside timber scaffolding,
    // branching narrow-gauge railway + loaded minecarts + elevated ore tipple,
    // spoked-wheel shaft headframe & steam winding house, blast furnace smelter
    // foundry with glowing molten hearth, cast-iron pig-iron ingot stacks & pines!
    // =========================================================================
    private fun buildIronMineZone(
        mesh: ZoneMeshBuilder,
        forest: WorldForestBuilder,
        shadows: ZoneShadowBuilder,
        cx: Float = WorldGeography.IRON_MINE_X,
        cz: Float = WorldGeography.IRON_MINE_Z,
        mRotOverride: Float? = null,
        rngSeed: Int = 22913,
        seedStart: Int = 6001
    ) {
        val rng = FastRng(rngSeed)
        var seed = seedStart
        val isRegional = (abs(cx) >= 600f || abs(cz) >= 600f)
        val cragSides = if (isRegional) 4 else 9
        val benchCols = if (isRegional) 2 else 5

        // Mine local coordinate frame: +U climbs into the iron-ore massif; +V runs along the curved cliff face
        // (rx = -fz, rz = fx guarantees exact outward CCW winding on every stepped bench!)
        val fx = if (mRotOverride != null) cos(mRotOverride) else -0.70710677f
        val fz = if (mRotOverride != null) sin(mRotOverride) else 0.70710677f
        val rx = -fz; val rz = fx
        val mRot = mRotOverride ?: atan2(fz, fx) // +3*PI/4 for default locked inner zone
        fun mwx(u: Float, v: Float) = cx + u * fx + v * rx
        fun mwz(u: Float, v: Float) = cz + u * fz + v * rz

        val yardRefY = terrainY(mwx(0f, 0f), mwz(0f, 0f))

        // -------------------------------------------------------------------------
        // 2A. 2-TIER CURVED STEPPED IRON-SLATE & RUST-HEMATITE AMPHITHEATER BENCHES
        // -------------------------------------------------------------------------
        val tier1H = 7.2f
        val tier2H = 13.8f
        val tier1Segs = if (isRegional) 3 else 5
        for (i in 0 until tier1Segs) {
            val t = (i.toFloat() / (tier1Segs - 1)) * 2f - 1f // -1 .. +1
            val vCenter = t * 26f
            val curveU = 11.8f + t * t * 6.5f + (if (i == 2) 1.6f else 0f)
            val segAng = mRot + t * 0.38f
            val sfx = cos(segAng); val sfz = sin(segAng)
            val srx = -sfz; val srz = sfx
            val bx = mwx(curveU, vCenter); val bz = mwz(curveU, vCenter)
            val localGround = min(yardRefY - 1.5f, terrainY(bx, bz) - 3.0f)
            val topTarget = yardRefY + tier1H + (if (i == 1 || i == 3) 0.65f else 0f) + (rng.nextFloat() - 0.5f) * 0.55f
            val h = max(6.2f, topTarget - localGround)
            val isRustSeg = (i == 1 || i == 3)
            mesh.addQuarryBenchBlock(
                bx, localGround, bz,
                faceW = 14.8f, height = h, depth = 15.2f,
                fx = sfx, fz = sfz, rx = srx, rz = srz,
                seed = seed++,
                baseShade = 0.62f + (i % 2) * 0.05f,
                addDrillGrooves = !isRegional && (i != 2),
                tintR = if (isRustSeg) 1.06f else 0.84f,
                tintG = if (isRustSeg) 0.78f else 0.80f,
                tintB = if (isRustSeg) 0.62f else 0.78f,
                rustVeins = if (isRustSeg) 0.65f else 0.34f,
                cols = benchCols
            )
        }

        // Tier 2: Upper Stepped Hematite Bench rising cleanly into the broad iron-mountain massif behind
        val tier2Segs = if (isRegional) 4 else 6
        for (i in 0 until tier2Segs) {
            val t = (i.toFloat() / (tier2Segs - 1)) * 2f - 1f
            val vCenter = t * 33f
            val curveU = 24.8f + t * t * 7.4f
            val segAng = mRot + t * 0.32f
            val sfx = cos(segAng); val sfz = sin(segAng)
            val srx = -sfz; val srz = sfx
            val bx = mwx(curveU, vCenter); val bz = mwz(curveU, vCenter)
            val localBase = yardRefY + 4.2f
            val topTarget = yardRefY + tier2H + (1f - t * t) * 1.8f + (rng.nextFloat() - 0.5f) * 0.8f
            val isRustSeg = (i % 2 == 0)
            mesh.addQuarryBenchBlock(
                bx, localBase, bz,
                faceW = if (isRegional) 22.0f else 15.4f, height = topTarget - localBase, depth = 17.2f,
                fx = sfx, fz = sfz, rx = srx, rz = srz,
                seed = seed++,
                baseShade = 0.58f + (i % 3) * 0.04f,
                addDrillGrooves = !isRegional && (i == 1 || i == 4),
                tintR = if (isRustSeg) 1.04f else 0.82f,
                tintG = if (isRustSeg) 0.76f else 0.79f,
                tintB = if (isRustSeg) 0.60f else 0.77f,
                rustVeins = if (isRustSeg) 0.70f else 0.38f,
                cols = benchCols
            )
        }

        // Protruding glistening dark magnetite & oxidized hematite ore veins embedded in the cliff faces
        val oreVeinCoords = arrayOf(
            floatArrayOf(12.2f, -13.5f, yardRefY + 1.2f, 3.4f, 3.2f, 3.0f, 1f),
            floatArrayOf(12.4f, 13.0f, yardRefY + 1.4f, 3.6f, 3.5f, 3.2f, 0f),
            floatArrayOf(24.5f, 15.5f, yardRefY + 8.0f, 4.0f, 3.8f, 3.4f, 1f),
            floatArrayOf(25.2f, -19.0f, yardRefY + 7.8f, 3.8f, 3.6f, 3.2f, 0f),
            floatArrayOf(24.2f, 2.5f, yardRefY + 8.4f, 3.8f, 3.6f, 3.2f, 1f)
        )
        val oreVeinLimit = if (isRegional) 2 else oreVeinCoords.size
        for (oi in 0 until oreVeinLimit) {
            val ov = oreVeinCoords[oi]
            val isRust = ov[6] > 0.5f
            mesh.addSculptedCrag(
                mwx(ov[0], ov[1]), ov[2], mwz(ov[0], ov[1]),
                ov[3], ov[4], ov[5],
                mRot + rng.nextFloat() * 1.4f, seed++,
                if (isRust) 0.58f else 0.30f,
                if (isRust) 0.30f else 0.30f,
                if (isRust) 0.21f else 0.33f,
                sides = cragSides
            )
        }

        // -------------------------------------------------------------------------
        // 2B. BROAD, GROUNDED FRACTURED IRON-MOUNTAIN MASSIF & FLANKING SHOULDERS
        // -------------------------------------------------------------------------
        val ironSummits = arrayOf(
            floatArrayOf(40f, -5f, 25f, 16.5f, 0.58f, 0.58f),
            floatArrayOf(44f, 17f, 24f, 15.0f, 0.55f, 0.42f),
            floatArrayOf(38f, -25f, 23f, 14.5f, 0.59f, 0.65f),
            floatArrayOf(54f, -14f, 25f, 15.5f, 0.54f, 0.50f),
            floatArrayOf(56f, 11f, 24f, 14.8f, 0.53f, 0.45f),
            floatArrayOf(50f, 34f, 21f, 12.8f, 0.56f, 0.52f),
            floatArrayOf(46f, -42f, 20f, 12.2f, 0.58f, 0.60f),
            floatArrayOf(66f, 2f, 22f, 12.0f, 0.52f, 0.42f),
            floatArrayOf(24f, -38f, 17f, 10.5f, 0.57f, 0.56f),
            floatArrayOf(24f, 38f, 17f, 10.2f, 0.56f, 0.44f),
            floatArrayOf(14f, -34f, 15f, 8.2f, 0.60f, 0.62f),
            floatArrayOf(14f, 34f, 15f, 8.0f, 0.59f, 0.48f),
            floatArrayOf(26f, -51f, 16f, 8.2f, 0.55f, 0.46f),
            floatArrayOf(26f, 51f, 16f, 7.8f, 0.54f, 0.40f)
        )
        val peakLimit = if (isRegional) 4 else ironSummits.size
        val peakRibs = if (isRegional) 1 else 4
        for (idx in 0 until peakLimit) {
            val pk = ironSummits[idx]
            val px = mwx(pk[0], pk[1]); val pz = mwz(pk[0], pk[1])
            val py = terrainY(px, pz)
            val warmRust = (idx % 2 == 0)
            mesh.addFracturedGranitePeak(
                px, py, pz, pk[2] * if (isRegional) 1.22f else 1.0f, pk[3],
                mRot + rng.nextFloat() * 0.8f, seed++,
                baseShade = pk[4],
                tintR = if (warmRust) 1.04f else 0.86f,
                tintG = if (warmRust) 0.82f else 0.84f,
                tintB = if (warmRust) 0.70f else 0.82f,
                rustAccent = pk[5],
                ribs = peakRibs,
                cragSides = cragSides
            )
        }

        // -------------------------------------------------------------------------
        // 2C. DENSE ANGULAR IRONSTONE TALUS, HEMATITE SCREE & BENCH ORE ROCKFALLS
        // -------------------------------------------------------------------------
        val talusCount = if (isRegional) 6 else 48
        for (i in 0 until talusCount) {
            val t = (rng.nextFloat() * 2f - 1f)
            val vPos = t * 44f
            val uPos = (6.8f + t * t * 7.5f) + (rng.nextFloat() - 0.35f) * 7.2f
            if (abs(vPos) < 6.8f && uPos < 14.5f) continue
            if (abs(vPos + 8.5f) < 4.5f && uPos < 12.0f) continue
            if (hypot(uPos - 1.5f, vPos - 16.5f) < 7.5f) continue
            val rxP = mwx(uPos, vPos); val rzP = mwz(uPos, vPos)
            val ryP = terrainY(rxP, rzP)
            val s = 0.85f + rng.nextFloat() * 2.05f
            val isHematite = (i % 3 == 0)
            val isMagnetite = (i % 3 == 1)
            val rr = when { isHematite -> 0.56f; isMagnetite -> 0.34f; else -> 0.46f }
            val rg = when { isHematite -> 0.32f; isMagnetite -> 0.34f; else -> 0.42f }
            val rb = when { isHematite -> 0.23f; isMagnetite -> 0.36f; else -> 0.37f }
            mesh.addSculptedCrag(rxP, ryP - 0.35f, rzP, s * 1.32f, s * 0.66f, s * 1.00f, rng.nextFloat() * TWO_PI, seed++, rr, rg, rb, sides = cragSides)
        }
        val shelfCount = if (isRegional) 2 else 24
        for (i in 0 until shelfCount) {
            val isUpper = (i >= shelfCount / 2)
            val t = (rng.nextFloat() * 2f - 1f) * 0.82f
            val vPos = t * 30f
            if (!isUpper && abs(vPos + 8.5f) < 4.5f) continue
            val uPos = (if (isUpper) 27.5f else 16.0f) + t * t * 7.5f + (rng.nextFloat() - 0.5f) * 2.8f
            val bx = mwx(uPos, vPos); val bz = mwz(uPos, vPos)
            val by = yardRefY + (if (isUpper) tier2H else tier1H)
            val s = 0.72f + rng.nextFloat() * 1.32f
            val isHematite = (i % 2 == 0)
            mesh.addSculptedCrag(
                bx, by - 0.15f, bz,
                s * 1.20f, s * 0.62f, s * 0.96f,
                rng.nextFloat() * TWO_PI, seed++,
                if (isHematite) 0.56f else 0.36f,
                if (isHematite) 0.33f else 0.35f,
                if (isHematite) 0.24f else 0.36f,
                sides = cragSides
            )
        }

        // -------------------------------------------------------------------------
        // 2D. DUAL 19TH-CENTURY TIMBER-SHORED ADIT PORTALS + INCLINED ORE CHUTE
        // -------------------------------------------------------------------------
        // 1) Main Lower Deep-Adit Tunnel Portal boring squarely into Tier 1 center (u = 10.6..3.8, v = 0)
        val mainPortY = terrainY(mwx(6.5f, 0f), mwz(6.5f, 0f))
        // Dressed heavy stone retaining wing-walls & corbeled stone lintel tucked cleanly inside Tier 1 cliff
        mesh.addRotBox(MatId.STONE_LIGHT, mwx(11.4f, -5.0f), mainPortY - 4.2f, mwz(11.4f, -5.0f), 4.6f, 9.6f, 4.2f, mRot, 0.52f, 0.46f, 0.43f)
        mesh.addRotBox(MatId.STONE_LIGHT, mwx(11.4f, 5.0f), mainPortY - 4.2f, mwz(11.4f, 5.0f), 4.6f, 9.6f, 4.2f, mRot, 0.52f, 0.46f, 0.43f)
        mesh.addRotBox(MatId.STONE_LIGHT, mwx(12.0f, 0f), mainPortY + 4.8f, mwz(12.0f, 0f), 5.6f, 2.4f, 14.8f, mRot, 0.48f, 0.43f, 0.40f)
        // Keystone lintel cornice trim over portal arch
        mesh.addRotBox(MatId.STONE_LIGHT, mwx(9.4f, 0f), mainPortY + 5.45f, mwz(9.4f, 0f), 1.4f, 0.72f, 8.8f, mRot, 0.62f, 0.56f, 0.50f)
        // Pitch-black recessed tunnel mouth interior
        mesh.addRotBox(MatId.TIMBER_DARK, mwx(11.8f, 0f), mainPortY - 1.8f, mwz(11.8f, 0f), 4.6f, 6.8f, 5.8f, mRot, 0.07f, 0.06f, 0.06f)
        // 4 sequential heavy oak pit-prop arch sets jutting outward from the mountain face (2 on regional mines)
        val propFrames = if (isRegional) 2 else 4
        for (k in 0 until propFrames) {
            val uOff = 10.2f - k * (if (isRegional) 4.2f else 2.15f)
            mesh.addRotBox(MatId.TIMBER_DARK, mwx(uOff, -3.05f), mainPortY - 3.0f, mwz(uOff, -3.05f), 0.68f, 7.9f, 0.68f, mRot, 0.80f, 0.72f, 0.62f)
            mesh.addRotBox(MatId.TIMBER_DARK, mwx(uOff, 3.05f), mainPortY - 3.0f, mwz(uOff, 3.05f), 0.68f, 7.9f, 0.68f, mRot, 0.80f, 0.72f, 0.62f)
            mesh.addRotBox(MatId.TIMBER_DARK, mwx(uOff, 0f), mainPortY + 4.75f, mwz(uOff, 0f), 0.74f, 0.72f, 7.4f, mRot, 0.84f, 0.76f, 0.66f)
            if (!isRegional) {
                mesh.addBeam(MatId.TIMBER_DARK, mwx(uOff, -2.8f), mainPortY + 3.25f, mwz(uOff, -2.8f), mwx(uOff, -1.35f), mainPortY + 4.70f, mwz(uOff, -1.35f), 0.34f, 0.76f, 0.68f, 0.58f)
                mesh.addBeam(MatId.TIMBER_DARK, mwx(uOff, 2.8f), mainPortY + 3.25f, mwz(uOff, 2.8f), mwx(uOff, 1.35f), mainPortY + 4.70f, mwz(uOff, 1.35f), 0.34f, 0.76f, 0.68f, 0.58f)
            }
        }
        // Longitudinal timber roof eaves planking, side lagging boards & riveted iron ventilation pipe
        mesh.addRotBox(MatId.TIMBER_BARN, mwx(7.0f, 0f), mainPortY + 5.42f, mwz(7.0f, 0f), 7.6f, 0.34f, 8.0f, mRot, 0.76f, 0.68f, 0.56f)
        if (!isRegional) {
            for (side in floatArrayOf(-3.35f, 3.35f)) {
                mesh.addRotBox(MatId.TIMBER_BARN, mwx(7.2f, side), mainPortY + 2.8f, mwz(7.2f, side), 7.0f, 2.3f, 0.24f, mRot, 0.74f, 0.66f, 0.56f)
            }
            mesh.addHorizontalCylinder(MatId.STONE_LIGHT, mwx(7.2f, 2.25f), mainPortY + 4.25f, mwz(7.2f, 2.25f), 0.30f, 7.6f, mRot, 8, 0.34f, 0.35f, 0.38f)
            for (lSide in floatArrayOf(-2.45f, 2.45f)) {
                mesh.addBeam(MatId.TIMBER_DARK, mwx(3.75f, lSide), mainPortY + 4.75f, mwz(3.75f, lSide), mwx(3.75f, lSide), mainPortY + 4.20f, mwz(3.75f, lSide), 0.09f, 0.32f, 0.30f, 0.28f)
                mesh.addRotBox(MatId.CANVAS_COLOR, mwx(3.75f, lSide), mainPortY + 3.70f, mwz(3.75f, lSide), 0.38f, 0.54f, 0.38f, mRot, 1.0f, 0.78f, 0.28f)
            }

            // 2) Secondary Upper-Bench Adit Portal perched on Tier 1 terrace (v = -8.5f) + Inclined Timber Ore Chute!
            val upPortY = yardRefY + tier1H
            val upV = -8.5f
            mesh.addRotBox(MatId.STONE_LIGHT, mwx(24.0f, upV - 2.9f), upPortY - 1.2f, mwz(24.0f, upV - 2.9f), 3.4f, 5.2f, 2.2f, mRot, 0.50f, 0.44f, 0.40f)
            mesh.addRotBox(MatId.STONE_LIGHT, mwx(24.0f, upV + 2.9f), upPortY - 1.2f, mwz(24.0f, upV + 2.9f), 3.4f, 5.2f, 2.2f, mRot, 0.50f, 0.44f, 0.40f)
            mesh.addRotBox(MatId.TIMBER_DARK, mwx(24.2f, upV), upPortY - 0.4f, mwz(24.2f, upV), 3.2f, 4.3f, 4.0f, mRot, 0.08f, 0.07f, 0.07f)
            for (uOff in floatArrayOf(23.0f, 21.0f)) {
                mesh.addRotBox(MatId.TIMBER_DARK, mwx(uOff, upV - 2.0f), upPortY - 0.6f, mwz(uOff, upV - 2.0f), 0.48f, 4.5f, 0.48f, mRot, 0.80f, 0.72f, 0.62f)
                mesh.addRotBox(MatId.TIMBER_DARK, mwx(uOff, upV + 2.0f), upPortY - 0.6f, mwz(uOff, upV + 2.0f), 0.48f, 4.5f, 0.48f, mRot, 0.80f, 0.72f, 0.62f)
                mesh.addRotBox(MatId.TIMBER_DARK, mwx(uOff, upV), upPortY + 3.75f, mwz(uOff, upV), 0.54f, 0.54f, 4.8f, mRot, 0.82f, 0.74f, 0.64f)
            }
            mesh.addRotBox(MatId.TIMBER_BARN, mwx(22.0f, upV), upPortY + 4.25f, mwz(22.0f, upV), 3.4f, 0.26f, 5.2f, mRot, 0.76f, 0.68f, 0.58f)
            mesh.addRotBox(MatId.CANVAS_COLOR, mwx(20.9f, upV), upPortY + 3.15f, mwz(20.9f, upV), 0.34f, 0.48f, 0.34f, mRot, 1.0f, 0.76f, 0.28f)
            val binX = mwx(6.2f, upV); val binZ = mwz(6.2f, upV)
            val binY = terrainY(binX, binZ)
            val chuteTopY = upPortY + 0.5f
            val chuteBotY = binY + 2.4f
            for (cSide in floatArrayOf(-0.85f, 0f, 0.85f)) {
                mesh.addBeam(
                    MatId.TIMBER_BARN,
                    mwx(19.6f, upV + cSide), chuteTopY, mwz(19.6f, upV + cSide),
                    mwx(6.8f, upV + cSide), chuteBotY, mwz(6.8f, upV + cSide),
                    if (cSide == 0f) 0.42f else 0.26f, 0.78f, 0.68f, 0.56f
                )
                if (cSide != 0f) {
                    mesh.addBeam(
                        MatId.TIMBER_DARK,
                        mwx(19.6f, upV + cSide), chuteTopY + 0.52f, mwz(19.6f, upV + cSide),
                        mwx(6.8f, upV + cSide), chuteBotY + 0.52f, mwz(6.8f, upV + cSide),
                        0.22f, 0.72f, 0.62f, 0.50f
                    )
                }
            }
            for (su in floatArrayOf(10.5f, 14.5f)) {
                val frac = (su - 6.8f) / (19.6f - 6.8f)
                val cy = chuteBotY + (chuteTopY - chuteBotY) * frac
                for (cSide in floatArrayOf(-0.95f, 0.95f)) {
                    val px = mwx(su, upV + cSide); val pz = mwz(su, upV + cSide)
                    val py = terrainY(px, pz) - 0.6f
                    mesh.addRotBox(MatId.TIMBER_DARK, px, py, pz, 0.34f, max(1.0f, cy - py), 0.34f, mRot, 0.76f, 0.68f, 0.58f)
                }
            }
            mesh.addRotBox(MatId.TIMBER_DARK, binX, binY - 2.6f, binZ, 5.2f, 4.6f, 5.4f, mRot, 0.74f, 0.64f, 0.52f)
            mesh.addSculptedCrag(binX, binY + 1.8f, binZ, 2.4f, 1.9f, 2.3f, mRot + 0.4f, seed++, 0.54f, 0.27f, 0.19f)
            mesh.addSculptedCrag(mwx(4.0f, upV + 1.2f), binY - 0.3f, mwz(4.0f, upV + 1.2f), 2.1f, 1.35f, 2.0f, mRot - 0.5f, seed++, 0.34f, 0.31f, 0.33f)
            shadows.addShadow(binX, binZ, 4.2f, 1.28f)

            // -------------------------------------------------------------------------
            // 2E. CLIFFSIDE TIMBER MINE SCAFFOLDING, CATWALKS & LADDERS
            // -------------------------------------------------------------------------
            val scaffConfigs = arrayOf(
                floatArrayOf(13.8f, 17.5f, yardRefY, tier1H - 0.3f),
                floatArrayOf(14.0f, -18.5f, yardRefY, tier1H - 0.3f),
                floatArrayOf(24.2f, 9.5f, yardRefY + tier1H, tier2H - tier1H - 0.2f)
            )
            for (sc in scaffConfigs) {
                val su = sc[0]; val sv = sc[1]; val sy0 = sc[2]; val sh = sc[3]
                val scaffW = 7.4f
                for (dv in floatArrayOf(-scaffW * 0.5f, 0f, scaffW * 0.5f)) {
                    val p1x = mwx(su - 1.7f, sv + dv); val p1z = mwz(su - 1.7f, sv + dv)
                    val p2x = mwx(su + 0.3f, sv + dv); val p2z = mwz(su + 0.3f, sv + dv)
                    val g1 = min(sy0 - 0.6f, terrainY(p1x, p1z) - 0.8f)
                    mesh.addRotBox(MatId.TIMBER_DARK, p1x, g1, p1z, 0.30f, (sy0 + sh + 0.9f) - g1, 0.30f, mRot, 0.76f, 0.68f, 0.58f)
                    mesh.addRotBox(MatId.TIMBER_DARK, p2x, sy0 - 0.5f, p2z, 0.28f, sh + 1.2f, 0.28f, mRot, 0.74f, 0.66f, 0.56f)
                }
                for (deckFrac in floatArrayOf(0.50f, 0.96f)) {
                    val dy = sy0 + sh * deckFrac
                    mesh.addRotBox(MatId.TIMBER_BARN, mwx(su - 0.7f, sv), dy, mwz(su - 0.7f, sv), 2.3f, 0.20f, scaffW + 0.8f, mRot, 0.84f, 0.74f, 0.62f)
                    mesh.addBeam(
                        MatId.TIMBER_DARK,
                        mwx(su - 1.7f, sv - scaffW * 0.5f), dy + 1.0f, mwz(su - 1.7f, sv - scaffW * 0.5f),
                        mwx(su - 1.7f, sv + scaffW * 0.5f), dy + 1.0f, mwz(su - 1.7f, sv + scaffW * 0.5f),
                        0.14f, 0.78f, 0.70f, 0.58f
                    )
                }
                mesh.addBeam(
                    MatId.TIMBER_DARK,
                    mwx(su - 1.7f, sv - scaffW * 0.5f), sy0 + 0.5f, mwz(su - 1.7f, sv - scaffW * 0.5f),
                    mwx(su - 1.7f, sv + scaffW * 0.5f), sy0 + sh * 0.95f, mwz(su - 1.7f, sv + scaffW * 0.5f),
                    0.16f, 0.72f, 0.64f, 0.54f
                )
                for (side in floatArrayOf(-0.36f, 0.36f)) {
                    mesh.addBeam(
                        MatId.TIMBER_BARN,
                        mwx(su - 3.1f, sv + 1.4f + side), sy0 - 0.2f, mwz(su - 3.1f, sv + 1.4f + side),
                        mwx(su - 1.6f, sv + 1.4f + side), sy0 + sh + 0.6f, mwz(su - 1.6f, sv + 1.4f + side),
                        0.12f, 0.88f, 0.78f, 0.66f
                    )
                }
                mesh.addRotBox(MatId.CANVAS_COLOR, mwx(su - 1.85f, sv - scaffW * 0.45f), sy0 + sh * 0.96f + 0.85f, mwz(su - 1.85f, sv - scaffW * 0.45f), 0.34f, 0.48f, 0.34f, mRot, 1.0f, 0.78f, 0.28f)
            }
        }

        // -------------------------------------------------------------------------
        // 2F. BRANCHING NARROW-GAUGE IRON RAILWAY, ORE MINECARTS & ELEVATED TIPPLE
        // -------------------------------------------------------------------------
        // Main track emerging from Main Adit Portal (u = 10.2 -> -32.0 along v = 0)
        val mainStartU = 10.2f; val mainEndU = -32.0f
        val mainSleepers = if (isRegional) 8 else 32
        for (s in 0..mainSleepers) {
            val uPos = mainStartU + (mainEndU - mainStartU) * (s.toFloat() / mainSleepers)
            val tx = mwx(uPos, 0f); val tz = mwz(uPos, 0f)
            val ty = terrainY(tx, tz)
            mesh.addRotBox(MatId.TIMBER_DARK, tx, ty - 0.04f, tz, 0.34f, 0.16f, 2.65f, mRot, 0.66f, 0.58f, 0.50f)
        }
        val railSegs = if (isRegional) 2 else 9
        for (railV in floatArrayOf(-0.90f, 0.90f)) {
            for (seg in 0 until railSegs) {
                val uA = mainStartU + (mainEndU - mainStartU) * (seg.toFloat() / railSegs)
                val uB = mainStartU + (mainEndU - mainStartU) * ((seg + 1).toFloat() / railSegs)
                val xA = mwx(uA, railV); val zA = mwz(uA, railV); val yA = terrainY(xA, zA) + 0.17f
                val xB = mwx(uB, railV); val zB = mwz(uB, railV); val yB = terrainY(xB, zB) + 0.17f
                mesh.addBeam(MatId.STONE_LIGHT, xA, yA, zA, xB, yB, zB, 0.14f, 0.44f, 0.46f, 0.50f)
            }
        }
        val endStopX = mwx(mainEndU, 0f); val endStopZ = mwz(mainEndU, 0f); val endStopY = terrainY(endStopX, endStopZ)
        mesh.addRotBox(MatId.TIMBER_DARK, endStopX, endStopY + 0.1f, endStopZ, 0.55f, 1.35f, 2.8f, mRot, 0.72f, 0.62f, 0.50f)

        val mainCartRot = mRot + (PI * 0.5).toFloat()
        if (!isRegional) {
            val spX0 = mwx(-2.0f, 0f); val spZ0 = mwz(-2.0f, 0f)
            val spX1 = mwx(-20.5f, -13.0f); val spZ1 = mwz(-20.5f, -13.0f)
            val spDx = spX1 - spX0; val spDz = spZ1 - spZ0
            val spLen = hypot(spDx, spDz)
            val spFx = spDx / spLen; val spFz = spDz / spLen
            val spRx = -spFz; val spRz = spFx
            val spAng = atan2(spFz, spFx)
            for (s in 1..16) {
                val frac = s / 16f
                val tx = spX0 + spDx * frac; val tz = spZ0 + spDz * frac
                val ty = terrainY(tx, tz)
                mesh.addRotBox(MatId.TIMBER_DARK, tx, ty - 0.04f, tz, 0.34f, 0.16f, 2.55f, spAng, 0.66f, 0.58f, 0.50f)
            }
            for (side in floatArrayOf(-0.90f, 0.90f)) {
                for (seg in 0 until 5) {
                    val f0 = seg / 5f; val f1 = (seg + 1) / 5f
                    val xA = spX0 + spDx * f0 + spRx * side; val zA = spZ0 + spDz * f0 + spRz * side; val yA = terrainY(xA, zA) + 0.17f
                    val xB = spX0 + spDx * f1 + spRx * side; val zB = spZ0 + spDz * f1 + spRz * side; val yB = terrainY(xB, zB) + 0.17f
                    mesh.addBeam(MatId.STONE_LIGHT, xA, yA, zA, xB, yB, zB, 0.14f, 0.44f, 0.46f, 0.50f)
                }
            }

            val tipU = -13.5f
            val tipX = mwx(tipU, 0f); val tipZ = mwz(tipU, 0f)
            val tipY = terrainY(tipX, tipZ)
            for (du in floatArrayOf(-2.8f, 2.8f)) {
                for (dv in floatArrayOf(-2.4f, 2.4f)) {
                    val px = mwx(tipU + du, dv); val pz = mwz(tipU + du, dv)
                    val py = min(tipY - 0.8f, terrainY(px, pz) - 1.0f)
                    mesh.addRotBox(MatId.STONE_LIGHT, px, py - 1.2f, pz, 1.05f, 1.9f, 1.05f, mRot, 0.58f, 0.54f, 0.50f)
                    mesh.addRotBox(MatId.TIMBER_DARK, px, py + 0.5f, pz, 0.44f, (tipY + 4.8f) - (py + 0.5f), 0.44f, mRot, 0.78f, 0.70f, 0.58f)
                }
            }
            for (dv in floatArrayOf(-2.4f, 2.4f)) {
                mesh.addBeam(MatId.TIMBER_DARK, mwx(tipU - 2.8f, dv), tipY + 0.6f, mwz(tipU - 2.8f, dv), mwx(tipU + 2.8f, dv), tipY + 4.4f, mwz(tipU + 2.8f, dv), 0.22f, 0.74f, 0.66f, 0.54f)
                mesh.addBeam(MatId.TIMBER_DARK, mwx(tipU + 2.8f, dv), tipY + 0.6f, mwz(tipU + 2.8f, dv), mwx(tipU - 2.8f, dv), tipY + 4.4f, mwz(tipU - 2.8f, dv), 0.22f, 0.74f, 0.66f, 0.54f)
            }
            mesh.addRotBox(MatId.TIMBER_DARK, tipX, tipY + 4.6f, tipZ, 6.4f, 0.42f, 5.8f, mRot, 0.74f, 0.64f, 0.54f)
            mesh.addRotBox(MatId.TIMBER_BARN, tipX, tipY + 5.0f, tipZ, 5.8f, 3.0f, 5.2f, mRot, 0.84f, 0.74f, 0.62f)
            mesh.addPitchedRoof(MatId.ROOF_SLATE, MatId.TIMBER_BARN, tipX, tipY + 7.95f, tipZ, 6.2f, 5.5f, 2.4f, mRot, 0.68f, 0.70f, 0.74f)
            mesh.addRotBox(MatId.TIMBER_DARK, tipX, tipY + 3.45f, tipZ, 2.6f, 1.25f, 2.4f, mRot, 0.66f, 0.58f, 0.48f)
            mesh.addRotBox(MatId.STONE_LIGHT, tipX, tipY + 3.15f, tipZ, 1.6f, 0.45f, 1.6f, mRot, 0.36f, 0.36f, 0.38f)
            for (sOff in floatArrayOf(-0.45f, 0.45f)) {
                mesh.addBeam(MatId.TIMBER_DARK, mwx(tipU + sOff, 7.2f), terrainY(mwx(tipU, 7.2f), mwz(tipU, 7.2f)) - 0.1f, mwz(tipU + sOff, 7.2f), mwx(tipU + sOff, 2.5f), tipY + 4.9f, mwz(tipU + sOff, 2.5f), 0.18f, 0.80f, 0.72f, 0.60f)
            }
            shadows.addShadow(tipX, tipZ, 5.6f, 1.35f)

            for (cartU in floatArrayOf(1.5f, -13.5f, -25.5f)) {
                val mx = mwx(cartU, 0f); val mz = mwz(cartU, 0f)
                val my = terrainY(mx, mz) + 0.24f
                addMinecart(mesh, mx, my, mz, mainCartRot, seed++)
                shadows.addShadow(mx, mz, 2.4f, 1.25f)
            }
            val spCartX = spX0 + spDx * 0.64f; val spCartZ = spZ0 + spDz * 0.64f
            val spCartY = terrainY(spCartX, spCartZ) + 0.24f
            addMinecart(mesh, spCartX, spCartY, spCartZ, spAng - (PI * 0.5).toFloat(), seed++)
            shadows.addShadow(spCartX, spCartZ, 2.4f, 1.25f)
        } else {
            val mx = mwx(-10.5f, 0f); val mz = mwz(-10.5f, 0f)
            val my = terrainY(mx, mz) + 0.24f
            mesh.addRotBox(MatId.TIMBER_BARN, mx, my + 0.52f, mz, 2.0f, 1.2f, 2.9f, mainCartRot, 0.84f, 0.72f, 0.58f)
            mesh.addSculptedCrag(mx, my + 1.55f, mz, 0.95f, 0.85f, 1.10f, mainCartRot + 0.4f, seed++, 0.52f, 0.25f, 0.18f, sides = cragSides)
            shadows.addShadow(mx, mz, 2.4f, 1.25f)
        }

        // -------------------------------------------------------------------------
        // 2G. MONUMENTAL TIMBER SHAFT HEADFRAME, SPOKED SHEAVE WHEELS & WINDING HOUSE
        // -------------------------------------------------------------------------
        val hfU = 1.5f; val hfV = 16.5f
        val hfX = mwx(hfU, hfV); val hfZ = mwz(hfU, hfV)
        val hfY = terrainY(hfX, hfZ)
        val hfH = 12.6f
        val legOff = 3.55f
        val topOff = 1.25f
        mesh.addRotBox(MatId.STONE_LIGHT, hfX, hfY - 4.8f, hfZ, 8.2f, 5.5f, 8.2f, mRot, 0.58f, 0.54f, 0.50f)
        mesh.addRotBox(MatId.TIMBER_DARK, hfX, hfY + 0.68f, hfZ, 5.0f, 0.18f, 5.0f, mRot, 0.06f, 0.06f, 0.06f)
        val cSigns = arrayOf(-1f to -1f, 1f to -1f, 1f to 1f, -1f to 1f)
        for ((su, sv) in cSigns) {
            val bx = mwx(hfU + su * legOff, hfV + sv * legOff)
            val bz = mwz(hfU + su * legOff, hfV + sv * legOff)
            val tx = mwx(hfU + su * topOff, hfV + sv * topOff)
            val tz = mwz(hfU + su * topOff, hfV + sv * topOff)
            mesh.addBeam(MatId.TIMBER_DARK, bx, hfY + 0.4f, bz, tx, hfY + hfH, tz, 0.50f, 0.82f, 0.74f, 0.62f)
        }
        mesh.addRotBox(MatId.TIMBER_BARN, hfX, hfY + hfH - 0.15f, hfZ, 4.4f, 0.45f, 4.4f, mRot, 0.84f, 0.74f, 0.62f)
        if (!isRegional) {
            for (s in floatArrayOf(-2.9f, 2.9f)) {
                mesh.addRotBox(MatId.TIMBER_BARN, mwx(hfU + s, hfV), hfY + 1.35f, mwz(hfU + s, hfV), 0.18f, 0.20f, 5.9f, mRot, 0.84f, 0.74f, 0.62f)
                mesh.addRotBox(MatId.TIMBER_BARN, mwx(hfU, hfV + s), hfY + 1.35f, mwz(hfU, hfV + s), 5.9f, 0.20f, 0.18f, mRot, 0.84f, 0.74f, 0.62f)
            }
            for (frac in floatArrayOf(0.36f, 0.68f)) {
                val fy = hfY + hfH * frac
                val span = (legOff + (topOff - legOff) * frac) * 2.04f
                mesh.addRotBox(MatId.TIMBER_DARK, hfX, fy, hfZ, span, 0.40f, span, mRot, 0.76f, 0.68f, 0.58f)
            }
            val midOff = (legOff + topOff) * 0.5f
            for (side in floatArrayOf(-1f, 1f)) {
                mesh.addBeam(MatId.TIMBER_DARK, mwx(hfU - legOff, hfV + side * legOff), hfY + 0.8f, mwz(hfU - legOff, hfV + side * legOff), mwx(hfU + midOff, hfV + side * midOff), hfY + hfH * 0.52f, mwz(hfU + midOff, hfV + side * midOff), 0.22f, 0.74f, 0.66f, 0.56f)
                mesh.addBeam(MatId.TIMBER_DARK, mwx(hfU + legOff, hfV + side * legOff), hfY + 0.8f, mwz(hfU + legOff, hfV + side * legOff), mwx(hfU - midOff, hfV + side * midOff), hfY + hfH * 0.52f, mwz(hfU - midOff, hfV + side * midOff), 0.22f, 0.74f, 0.66f, 0.56f)
                mesh.addBeam(MatId.TIMBER_DARK, mwx(hfU + side * legOff, hfV - legOff), hfY + 0.8f, mwz(hfU + side * legOff, hfV - legOff), mwx(hfU + side * midOff, hfV + midOff), hfY + hfH * 0.52f, mwz(hfU + side * midOff, hfV + midOff), 0.22f, 0.74f, 0.66f, 0.56f)
                mesh.addBeam(MatId.TIMBER_DARK, mwx(hfU + side * legOff, hfV + legOff), hfY + 0.8f, mwz(hfU + side * legOff, hfV + legOff), mwx(hfU + side * midOff, hfV - midOff), hfY + hfH * 0.52f, mwz(hfU + side * midOff, hfV - midOff), 0.22f, 0.74f, 0.66f, 0.56f)
            }
            val engU = -9.5f; val engV = 19.8f
            val engX = mwx(engU, engV); val engZ = mwz(engU, engV)
            val engY = terrainY(engX, engZ)
            for (rSide in floatArrayOf(-1.35f, 1.35f)) {
                val footX = mwx(hfU - 6.8f, hfV + 2.1f + rSide); val footZ = mwz(hfU - 6.8f, hfV + 2.1f + rSide)
                val footY = terrainY(footX, footZ) - 0.6f
                mesh.addBeam(MatId.TIMBER_DARK, mwx(hfU - 1.1f, hfV + rSide * 0.8f), hfY + hfH - 0.4f, mwz(hfU - 1.1f, hfV + rSide * 0.8f), footX, footY, footZ, 0.42f, 0.78f, 0.70f, 0.60f)
            }
            val wheelY = hfY + hfH + 1.65f
            val wheelRad = 1.65f
            val wheelSpokes = 10
            for (wOff in floatArrayOf(-0.68f, 0.68f)) {
                val wCx = mwx(hfU, hfV + wOff); val wCz = mwz(hfU, hfV + wOff)
                mesh.addHorizontalCylinder(MatId.STONE_LIGHT, wCx, wheelY, wCz, 0.34f, 0.55f, mRot + 1.57f, 8, 0.34f, 0.34f, 0.36f)
                for (k in 0 until wheelSpokes) {
                    val a0 = (k.toFloat() / wheelSpokes) * TWO_PI
                    val a1 = ((k + 1).toFloat() / wheelSpokes) * TWO_PI
                    val r0x = wCx + fx * (cos(a0) * wheelRad); val r0y = wheelY + sin(a0) * wheelRad; val r0z = wCz + fz * (cos(a0) * wheelRad)
                    val r1x = wCx + fx * (cos(a1) * wheelRad); val r1y = wheelY + sin(a1) * wheelRad; val r1z = wCz + fz * (cos(a1) * wheelRad)
                    mesh.addBeam(MatId.STONE_LIGHT, r0x, r0y, r0z, r1x, r1y, r1z, 0.22f, 0.34f, 0.35f, 0.38f)
                    mesh.addBeam(MatId.STONE_LIGHT, wCx, wheelY, wCz, r0x, r0y, r0z, 0.11f, 0.40f, 0.40f, 0.42f)
                }
                mesh.addBeam(MatId.TIMBER_DARK, wCx, wheelY + 0.4f, wCz, mwx(engU + 2.8f, engV + wOff * 0.9f), engY + 3.8f, mwz(engU + 2.8f, engV + wOff * 0.9f), 0.10f, 0.26f, 0.26f, 0.28f)
            }
            mesh.addBeam(MatId.TIMBER_DARK, hfX, wheelY, hfZ, hfX, hfY + 4.4f, hfZ, 0.12f, 0.28f, 0.26f, 0.26f)
            mesh.addCylinder(MatId.TIMBER_BARN, hfX, hfY + 2.5f, hfZ, 0.92f, 1.12f, 1.85f, 8, 0.56f, 0.42f, 0.32f)
            mesh.addSculptedCrag(hfX, hfY + 4.05f, hfZ, 0.88f, 0.68f, 0.85f, mRot, seed++, 0.50f, 0.24f, 0.18f)

            val engRot = mRot - 0.28f
            mesh.addRotBox(MatId.STONE_LIGHT, engX, engY - 4.4f, engZ, 8.6f, 5.2f, 6.8f, engRot, 0.62f, 0.56f, 0.52f)
            mesh.addRotBox(MatId.WALL_WARM, engX, engY + 0.8f, engZ, 8.0f, 3.8f, 6.2f, engRot, 0.74f, 0.56f, 0.46f)
            mesh.addPitchedRoof(MatId.ROOF_SLATE, MatId.WALL_WARM, engX, engY + 4.55f, engZ, 8.4f, 6.5f, 2.8f, engRot, 0.66f, 0.68f, 0.74f)
            mesh.addHorizontalCylinder(MatId.STONE_LIGHT, mwx(engU - 1.2f, engV + 4.4f), engY + 1.55f, mwz(engU - 1.2f, engV + 4.4f), 1.15f, 4.8f, engRot, 10, 0.32f, 0.33f, 0.36f)
            mesh.addCylinder(MatId.STONE_LIGHT, mwx(engU - 3.6f, engV + 3.2f), engY - 2.0f, mwz(engU - 3.6f, engV + 3.2f), 1.05f, 0.70f, 10.6f, 8, 0.52f, 0.42f, 0.38f)
            shadows.addShadow(engX, engZ, 6.4f, 1.36f)
        } else {
            mesh.addRotBox(MatId.TIMBER_DARK, hfX, hfY + hfH * 0.52f, hfZ, 4.8f, 0.40f, 4.8f, mRot, 0.76f, 0.68f, 0.58f)
            mesh.addHorizontalCylinder(MatId.STONE_LIGHT, hfX, hfY + hfH + 1.55f, hfZ, 1.55f, 0.75f, mRot + 1.57f, 6, 0.34f, 0.34f, 0.38f)
        }
        shadows.addShadow(hfX, hfZ, 6.8f, 1.48f)

        // -------------------------------------------------------------------------
        // 2H. GRAND ANNO 1800 BLAST FURNACE, CASTING FOUNDRY & PIG-IRON INGOT YARD
        // -------------------------------------------------------------------------
        val smU = -14.5f; val smV = -18.5f
        val smX = mwx(smU, smV); val smZ = mwz(smU, smV)
        val smY = terrainY(smX, smZ)
        val smRot = mRot + 0.18f
        val sCos = cos(smRot); val sSin = sin(smRot)
        fun swx(lx: Float, lz: Float) = smX + lx * sCos - lz * sSin
        fun swz(lx: Float, lz: Float) = smZ + lx * sSin + lz * sCos

        mesh.addRotBox(MatId.STONE_LIGHT, smX, smY - 5.2f, smZ, 13.4f, 6.4f, 9.4f, smRot, 0.62f, 0.56f, 0.52f)
        mesh.addRotBox(MatId.STONE_LIGHT, smX, smY + 1.2f, smZ, 12.6f, 4.0f, 8.6f, smRot, 0.68f, 0.60f, 0.54f)
        mesh.addPitchedRoof(MatId.ROOF_SLATE, MatId.STONE_LIGHT, smX, smY + 5.15f, smZ, 13.0f, 9.0f, 3.6f, smRot, 0.66f, 0.68f, 0.74f)
        if (!isRegional) {
            mesh.addRotBox(MatId.TIMBER_DARK, smX, smY + 7.9f, smZ, 7.6f, 1.25f, 2.3f, smRot, 0.56f, 0.50f, 0.46f)
            mesh.addPitchedRoof(MatId.ROOF_SLATE, MatId.TIMBER_DARK, smX, smY + 9.1f, smZ, 8.0f, 2.6f, 1.05f, smRot, 0.60f, 0.62f, 0.68f)
        }
        mesh.addRotBox(MatId.CANVAS_COLOR, swx(0f, 4.35f), smY + 1.1f, swz(0f, 4.35f), 2.8f, 2.6f, 0.34f, smRot, 1.0f, 0.46f, 0.14f)
        shadows.addShadow(smX, smZ, 10.5f, 1.42f)

        val bfX = swx(8.2f, -0.8f); val bfZ = swz(8.2f, -0.8f)
        val bfY = min(smY, terrainY(bfX, bfZ))
        mesh.addRotBox(MatId.STONE_LIGHT, bfX, bfY - 4.8f, bfZ, 6.4f, 8.2f, 6.4f, smRot, 0.54f, 0.48f, 0.44f)
        mesh.addCylinder(MatId.STONE_LIGHT, bfX, bfY + 3.2f, bfZ, 2.65f, 1.85f, 6.2f, if (isRegional) 6 else 8, 0.50f, 0.42f, 0.38f)
        mesh.addCylinder(MatId.STONE_LIGHT, swx(-5.4f, -3.2f), smY - 3.0f, swz(-5.4f, -3.2f), 2.05f, 1.24f, 16.0f, if (isRegional) 6 else 8, 0.52f, 0.41f, 0.37f)
        mesh.addRotBox(MatId.CANVAS_COLOR, swx(8.2f, 2.45f), bfY + 0.65f, swz(8.2f, 2.45f), 2.3f, 2.3f, 0.45f, smRot, 1.0f, 0.52f, 0.14f)
        if (!isRegional) {
            for (bandY in floatArrayOf(4.6f, 6.6f, 8.4f)) {
                val rad = 2.65f - ((bandY - 3.2f) / 6.2f) * 0.80f + 0.08f
                mesh.addCylinder(MatId.STONE_LIGHT, bfX, bfY + bandY, bfZ, rad, rad, 0.32f, 8, 0.26f, 0.27f, 0.30f, capTop = false)
            }
            mesh.addRotBox(MatId.TIMBER_DARK, bfX, bfY + 9.3f, bfZ, 4.2f, 0.40f, 4.2f, smRot, 0.44f, 0.40f, 0.38f)
            mesh.addCylinder(MatId.CANVAS_COLOR, bfX, bfY + 9.4f, bfZ, 1.15f, 1.05f, 0.42f, 8, 1.0f, 0.44f, 0.12f)
            mesh.addCylinder(MatId.STONE_LIGHT, swx(-5.4f, -3.2f), smY + 12.8f, swz(-5.4f, -3.2f), 1.36f, 1.36f, 0.52f, 8, 0.28f, 0.28f, 0.30f)
            mesh.addRotBox(MatId.CANVAS_COLOR, swx(8.2f, 4.6f), bfY + 0.42f, swz(8.2f, 4.6f), 0.72f, 0.16f, 4.4f, smRot, 1.0f, 0.42f, 0.10f)
            for (rOff in floatArrayOf(-0.85f, 0.85f)) {
                mesh.addBeam(MatId.TIMBER_DARK, swx(8.2f + rOff, -12.0f), terrainY(swx(8.2f, -12.0f), swz(8.2f, -12.0f)), swz(8.2f + rOff, -12.0f), swx(8.2f + rOff, -1.6f), bfY + 9.3f, swz(8.2f + rOff, -1.6f), 0.28f, 0.76f, 0.68f, 0.56f)
            }
            for (st in floatArrayOf(-8.5f, -5.0f)) {
                val frac = (st - (-12.0f)) / (-1.6f - (-12.0f))
                val cy = smY + (bfY + 9.3f - smY) * frac
                for (rOff in floatArrayOf(-0.85f, 0.85f)) {
                    val px = swx(8.2f + rOff, st); val pz = swz(8.2f + rOff, st)
                    val py = terrainY(px, pz) - 0.6f
                    mesh.addRotBox(MatId.TIMBER_DARK, px, py, pz, 0.30f, max(1.0f, cy - py), 0.30f, smRot, 0.74f, 0.66f, 0.56f)
                }
            }

            val ingotStacks = arrayOf(
                floatArrayOf(-24.5f, -10.0f, mRot + 0.15f),
                floatArrayOf(-27.0f, -16.5f, mRot - 0.22f),
                floatArrayOf(-19.5f, 8.5f, mRot + 0.32f)
            )
            for (st in ingotStacks) {
                val sx = mwx(st[0], st[1]); val sz = mwz(st[0], st[1]); val sRot = st[2]
                val sy = terrainY(sx, sz)
                val cs = cos(sRot); val sn = sin(sRot)
                mesh.addRotBox(MatId.TIMBER_DARK, sx, sy - 2.0f, sz, 4.8f, 2.22f, 3.4f, sRot, 0.70f, 0.62f, 0.52f)
                for (tier in 0..2) {
                    val ty = sy + 0.22f + tier * 0.42f
                    for (bar in -2..2) {
                        val off = bar * 0.62f
                        val bx = if (tier % 2 == 0) sx - off * sn else sx + off * cs
                        val bz = if (tier % 2 == 0) sz + off * cs else sz + off * sn
                        val bw = if (tier % 2 == 0) 3.8f else 0.44f
                        val bd = if (tier % 2 == 0) 0.44f else 2.8f
                        mesh.addRotBox(MatId.STONE_LIGHT, bx, ty, bz, bw, 0.38f, bd, sRot, 0.30f + tier * 0.03f, 0.31f + tier * 0.03f, 0.35f + tier * 0.03f)
                    }
                }
                shadows.addShadow(sx, sz, 3.2f, 1.25f)
            }
        } else {
            val sx = mwx(-24.5f, -10.0f); val sz = mwz(-24.5f, -10.0f)
            val sy = terrainY(sx, sz)
            mesh.addRotBox(MatId.TIMBER_DARK, sx, sy - 1.8f, sz, 4.8f, 2.0f, 3.4f, mRot + 0.15f, 0.70f, 0.62f, 0.52f)
            mesh.addRotBox(MatId.STONE_LIGHT, sx, sy + 0.20f, sz, 3.8f, 1.25f, 2.8f, mRot + 0.15f, 0.33f, 0.34f, 0.38f)
        }

        val oreMounds = arrayOf(
            floatArrayOf(-4.5f, -11.5f, 4.2f, 3.2f),
            floatArrayOf(-6.0f, 8.8f, 3.8f, 2.9f),
            floatArrayOf(-24.0f, 13.0f, 4.0f, 3.0f),
            floatArrayOf(-3.5f, -24.5f, 4.4f, 3.4f)
        )
        val moundLimit = if (isRegional) 2 else oreMounds.size
        for (mi in 0 until moundLimit) {
            val om = oreMounds[mi]
            val ox = mwx(om[0], om[1]); val oz = mwz(om[0], om[1])
            val oy = terrainY(ox, oz)
            mesh.addSculptedCrag(ox, oy - 0.7f, oz, om[2], om[3], om[2] * 0.88f, rng.nextFloat() * TWO_PI, seed++, 0.54f, 0.26f, 0.19f, sides = cragSides)
            if (!isRegional) {
                mesh.addSculptedCrag(ox + 1.9f, oy - 0.5f, oz - 1.3f, om[2] * 0.62f, om[3] * 0.70f, om[2] * 0.56f, rng.nextFloat() * TWO_PI, seed++, 0.30f, 0.30f, 0.33f, sides = cragSides)
            }
            shadows.addShadow(ox, oz, om[2] * 0.95f, 1.25f)
        }

        // -------------------------------------------------------------------------
        // 2I. HARDY ALPINE PINES CLINGING TO UPPER IRON-RIDGE LEDGES & FLANKS
        // -------------------------------------------------------------------------
        val minePineCount = if (isRegional) 5 else 24
        for (i in 0 until minePineCount) {
            val side = if (i % 2 == 0) 1f else -1f
            val isCrest = i < (minePineCount * 5) / 12
            val uTree = if (isCrest) 42f + rng.nextFloat() * 28f else 8f + rng.nextFloat() * 48f
            val vTree = if (isCrest) (rng.nextFloat() * 2f - 1f) * 48f else side * (40f + rng.nextFloat() * 24f)
            val px = mwx(uTree, vTree); val pz = mwz(uTree, vTree)
            val py = terrainY(px, pz)
            val sc = (0.92f + rng.nextFloat() * 0.82f) * if (isRegional) 1.35f else 1.0f
            val pal = CONIFER_PAL[rng.nextInt(CONIFER_PAL.size)]
            forest.addConiferTree(px, py - 0.3f, pz, sc, rng.nextFloat() * TWO_PI, seed++, pal[0], pal[1], pal[2], detailed = !isRegional)
            shadows.addShadow(px, pz, 1.65f * sc, 1.48f)
        }
    }

    private fun addMinecart(mesh: ZoneMeshBuilder, cx: Float, y0: Float, cz: Float, rotY: Float, seed: Int) {
        val c = cos(rotY); val s = sin(rotY)
        fun wx(lx: Float, lz: Float) = cx + lx * c - lz * s
        fun wz(lx: Float, lz: Float) = cz + lx * s + lz * c
        // 4 flanged cast-iron wheels + twin steel axles
        for (lz in floatArrayOf(-0.92f, 0.92f)) {
            mesh.addHorizontalCylinder(MatId.STONE_LIGHT, wx(0f, lz), y0 + 0.34f, wz(0f, lz), 0.08f, 1.86f, rotY, 6, 0.28f, 0.28f, 0.30f)
            for (lx in floatArrayOf(-0.88f, 0.88f)) {
                mesh.addHorizontalCylinder(MatId.STONE_LIGHT, wx(lx, lz), y0 + 0.34f, wz(lx, lz), 0.34f, 0.16f, rotY, 8, 0.28f, 0.28f, 0.32f)
            }
        }
        // Timber chassis frame + front/rear iron coupler bumpers
        mesh.addRotBox(MatId.TIMBER_DARK, cx, y0 + 0.44f, cz, 1.85f, 0.24f, 2.95f, rotY, 0.72f, 0.64f, 0.54f)
        // Slatted wooden hopper body + iron corner reinforcement straps & top iron rim
        mesh.addRotBox(MatId.TIMBER_BARN, cx, y0 + 0.66f, cz, 1.98f, 1.15f, 2.85f, rotY, 0.84f, 0.72f, 0.58f)
        mesh.addRotBox(MatId.STONE_LIGHT, cx, y0 + 1.68f, cz, 2.06f, 0.16f, 2.94f, rotY, 0.34f, 0.34f, 0.38f)
        for (lx in floatArrayOf(-0.98f, 0.98f)) {
            for (lz in floatArrayOf(-1.38f, 0f, 1.38f)) {
                mesh.addRotBox(MatId.STONE_LIGHT, wx(lx, lz), y0 + 0.66f, wz(lx, lz), 0.12f, 1.12f, 0.14f, rotY, 0.32f, 0.32f, 0.36f)
            }
        }
        // Overflowing heap of glistening rust-red hematite & dark magnetite iron ore chunks
        mesh.addSculptedCrag(wx(-0.08f, -0.35f), y0 + 1.62f, wz(-0.08f, -0.35f), 0.88f, 0.82f, 0.96f, rotY + 0.4f, seed, 0.52f, 0.25f, 0.18f)
        mesh.addSculptedCrag(wx(0.16f, 0.55f), y0 + 1.58f, wz(0.16f, 0.55f), 0.76f, 0.68f, 0.84f, rotY - 0.6f, seed + 17, 0.30f, 0.29f, 0.33f)
    }

    // =========================================================================
    // ZONE 3: 야생화 초원 (WILDFLOWER MEADOW — SWAYING GRASS, FLOWERS, FENCES & HAY)
    // =========================================================================
    private fun buildWildflowerMeadowZone(mesh: ZoneMeshBuilder, forest: WorldForestBuilder, shadows: ZoneShadowBuilder) {
        val cx = WorldGeography.MEADOW_X
        val cz = WorldGeography.MEADOW_Z
        val rng = FastRng(33781)
        var seed = 7001

        // 3A. Feathered 3D lush meadow grass tufts matched directly to Aurelia's warm olive-emerald grass
        for (i in 0 until 260) {
            val ang = rng.nextFloat() * TWO_PI
            val edgeJitter = 1f + 0.18f * sin(ang * 3f - 0.5f) + 0.12f * cos(ang * 4f + 1.1f)
            val rad = rng.nextFloat().pow(0.75f) * (WorldGeography.MEADOW_R + 18f) * edgeJitter
            val gx = cx + cos(ang) * rad
            val gz = cz + sin(ang) * rad
            val gy = terrainY(gx, gz)
            val w = 1.02f + rng.nextFloat() * 0.90f
            val h = 0.68f + rng.nextFloat() * 0.64f
            val tint = 0.84f + rng.nextFloat() * 0.16f
            mesh.addGrassOrReedTuft(gx, gy, gz, w, h, rng.nextFloat() * TWO_PI, tint * 0.92f, tint * 0.97f, tint * 0.78f)
        }

        // 3B. Feathered multi-species 3D wildflower clusters dissolving naturally into surrounding plains
        val flowerPalettes = arrayOf(
            floatArrayOf(0.95f, 0.82f, 0.22f), // sunlit buttercup gold
            floatArrayOf(0.96f, 0.95f, 0.88f), // crisp meadow daisy white
            floatArrayOf(0.60f, 0.56f, 0.88f), // wild lavender bluebell
            floatArrayOf(0.88f, 0.34f, 0.25f), // scarlet meadow poppy
            floatArrayOf(0.92f, 0.68f, 0.78f)  // soft wild clover pink
        )
        for (patch in 0 until 34) {
            val pAng = rng.nextFloat() * TWO_PI
            val edgeJitter = 1f + 0.16f * sin(pAng * 3f - 0.5f) + 0.10f * cos(pAng * 4f + 1.1f)
            val pRad = 5f + rng.nextFloat().pow(0.76f) * (WorldGeography.MEADOW_R + 12f) * edgeJitter
            val px = cx + cos(pAng) * pRad
            val pz = cz + sin(pAng) * pRad
            val pal = flowerPalettes[patch % flowerPalettes.size]
            val count = 6 + rng.nextInt(5)
            for (k in 0 until count) {
                val fx = px + (rng.nextFloat() - 0.5f) * 9.5f
                val fz = pz + (rng.nextFloat() - 0.5f) * 9.5f
                val fy = terrainY(fx, fz)
                val sc = 0.82f + rng.nextFloat() * 0.52f
                mesh.addWildflowerCluster(fx, fy, fz, sc, rng.nextFloat() * TWO_PI, pal[0], pal[1], pal[2])
            }
        }

        // 3C. Meandering weathered split-oak pastoral fence curving gently through the meadow
        val fencePts = ArrayList<Pair<Float, Float>>(26)
        for (i in 0..24) {
            val t = i.toFloat() / 24f
            val ang = -0.85f + t * 2.15f
            val rad = 36f + sin(t * PI.toFloat() * 2f) * 9f
            fencePts.add((cx + cos(ang) * rad) to (cz + sin(ang) * rad))
        }
        for (i in 0 until fencePts.size) {
            val (px, pz) = fencePts[i]
            val py = terrainY(px, pz)
            mesh.addRotBox(MatId.PASTURE_TIMBER, px, py - 0.2f, pz, 0.26f, 1.65f, 0.26f, i * 0.1f, 0.88f, 0.82f, 0.72f)
            if (i < fencePts.size - 1 && i != 12) { // leave charming pastoral gateway gap at midpoint
                val (nx, nz) = fencePts[i + 1]
                val ny = terrainY(nx, nz)
                mesh.addBeam(MatId.PASTURE_TIMBER, px, py + 0.62f, pz, nx, ny + 0.62f, nz, 0.16f, 0.88f, 0.82f, 0.72f)
                mesh.addBeam(MatId.PASTURE_TIMBER, px, py + 1.24f, pz, nx, ny + 1.24f, nz, 0.16f, 0.88f, 0.82f, 0.72f)
            }
        }

        // 3D. Golden rolled hay bales + charming shepherd's thatch cottage on the meadow rim
        val hayCoords = arrayOf(
            floatArrayOf(cx - 12f, cz + 8f, 0.4f),
            floatArrayOf(cx - 15.5f, cz + 11f, 1.1f),
            floatArrayOf(cx - 9f, cz + 12.5f, -0.3f),
            floatArrayOf(cx + 18f, cz - 14f, 0.8f),
            floatArrayOf(cx + 22f, cz - 11f, -0.5f),
            floatArrayOf(cx + 15f, cz - 18f, 0.2f)
        )
        for (hc in hayCoords) {
            val hy = terrainY(hc[0], hc[1])
            mesh.addHorizontalCylinder(MatId.WHEAT_GOLD, hc[0], hy + 0.92f, hc[1], 0.96f, 2.35f, hc[2], 9, 0.98f, 0.90f, 0.62f)
            shadows.addShadow(hc[0], hc[1], 1.85f, 1.25f)
        }
        // Scenic shepherd's cottage with deep hillside stone plinth
        val shX = cx - 42f; val shZ = cz - 28f
        val shY = terrainY(shX, shZ)
        val shRot = 0.55f
        mesh.addRotBox(MatId.STONE_LIGHT, shX, shY - 4.8f, shZ, 8.8f, 5.4f, 6.6f, shRot, 0.88f, 0.86f, 0.82f)
        mesh.addRotBox(MatId.WALL_WARM, shX, shY + 0.6f, shZ, 8.2f, 3.4f, 6.0f, shRot, 0.96f, 0.93f, 0.86f)
        mesh.addPitchedRoof(MatId.ROOF_THATCH, MatId.WALL_WARM, shX, shY + 3.95f, shZ, 8.5f, 6.2f, 2.8f, shRot, 0.98f, 0.92f, 0.78f)
        shadows.addShadow(shX, shZ, 6.5f, 1.32f)

        // 3E. 4 Grand Landmark Solitary European Oak Trees & mossy meadow boulders
        val grandOaks = arrayOf(
            floatArrayOf(cx + 4f, cz - 6f, 2.15f),
            floatArrayOf(cx - 28f, cz + 26f, 1.85f),
            floatArrayOf(cx + 44f, cz + 24f, 1.75f),
            floatArrayOf(cx - 46f, cz - 14f, 1.65f)
        )
        for (go in grandOaks) {
            val oy = terrainY(go[0], go[1])
            val pal = OAK_PAL[rng.nextInt(OAK_PAL.size)]
            forest.addOakTree(go[0], oy - 0.2f, go[1], go[2], rng.nextFloat() * TWO_PI, seed++, pal[0], pal[1], pal[2], detailed = true)
            shadows.addShadow(go[0], go[1], 2.5f * go[2], 1.40f)
        }
        for (i in 0 until 8) {
            val ang = rng.nextFloat() * TWO_PI
            val rad = 18f + rng.nextFloat() * 56f
            val bx = cx + cos(ang) * rad; val bz = cz + sin(ang) * rad
            val by = terrainY(bx, bz)
            val s = 1.0f + rng.nextFloat() * 1.1f
            mesh.addSculptedCrag(bx, by - 0.2f, bz, s * 1.25f, s * 0.72f, s * 1.0f, rng.nextFloat() * TWO_PI, seed++, 0.56f, 0.57f, 0.50f)
        }
    }

    // =========================================================================
    // ZONE 4: 에메랄드 호수 (EMERALD LAKE — FISHING PIER, ROWBOATS, BOATHOUSE & REEDS)
    // =========================================================================
    private fun buildEmeraldLakeZone(mesh: ZoneMeshBuilder, forest: WorldForestBuilder, shadows: ZoneShadowBuilder) {
        val lx = WorldGeography.LAKE_X
        val lz = WorldGeography.LAKE_Z
        val wy = WorldGeography.lakeWaterY
        val rng = FastRng(44927)
        var seed = 8001

        // 4A. 19th-Century Wooden Fishing Pier / Jetty projecting from the SW shore into Emerald Lake
        val pierRot = -0.62f // points NE out into Emerald Lake
        val pCos = cos(pierRot); val pSin = sin(pierRot)
        val pierStartX = lx - 60f
        val pierStartZ = lz + 40f
        val deckY = wy + 0.95f
        val pierLen = 25f
        val pierW = 4.6f
        fun jwx(u: Float, v: Float) = pierStartX + u * pCos - v * pSin
        fun jwz(u: Float, v: Float) = pierStartZ + u * pSin + v * pCos

        // Vertical weathered oak pilings rooted deep into the sandy lakebed
        for (i in 0..6) {
            val along = i * (pierLen / 6f)
            for (side in floatArrayOf(-pierW * 0.44f, pierW * 0.44f)) {
                val px = jwx(along, side); val pz = jwz(along, side)
                val bedY = min(terrainY(px, pz) - 0.8f, wy - 3.2f)
                mesh.addCylinder(MatId.TIMBER_DARK, px, bedY, pz, 0.28f, 0.24f, (deckY + 0.95f) - bedY, 7, 0.74f, 0.66f, 0.56f)
            }
        }
        // Heavy stringer beams + cross-planked boardwalk
        for (side in floatArrayOf(-pierW * 0.36f, 0f, pierW * 0.36f)) {
            mesh.addBeam(MatId.TIMBER_DARK, jwx(0f, side), deckY - 0.18f, jwz(0f, side), jwx(pierLen, side), deckY - 0.18f, jwz(pierLen, side), 0.28f, 0.76f, 0.68f, 0.58f)
        }
        val numPlanks = 32
        for (p in 0 until numPlanks) {
            val along = (p + 0.5f) * (pierLen / numPlanks)
            val tint = 0.86f + (p % 3) * 0.05f
            mesh.addRotBox(MatId.TIMBER_BARN, jwx(along, 0f), deckY, jwz(along, 0f), (pierLen / numPlanks) * 0.86f, 0.16f, pierW, pierRot, tint, tint * 0.94f, tint * 0.84f)
        }
        // T-head platform at the end of the fishing pier + lantern post + fish crates
        mesh.addRotBox(MatId.TIMBER_BARN, jwx(pierLen + 1.6f, 0f), deckY, jwz(pierLen + 1.6f, 0f), 3.6f, 0.18f, 9.2f, pierRot, 0.90f, 0.84f, 0.74f)
        for (side in floatArrayOf(-4.1f, 4.1f)) {
            val px = jwx(pierLen + 2.8f, side); val pz = jwz(pierLen + 2.8f, side)
            mesh.addCylinder(MatId.TIMBER_DARK, px, wy - 3.6f, pz, 0.30f, 0.26f, deckY + 1.1f - (wy - 3.6f), 7, 0.72f, 0.64f, 0.54f)
        }
        val lpX = jwx(pierLen + 2.6f, -3.6f); val lpZ = jwz(pierLen + 2.6f, -3.6f)
        mesh.addCylinder(MatId.TIMBER_DARK, lpX, deckY, lpZ, 0.14f, 0.12f, 3.6f, 6, 0.72f, 0.66f, 0.58f)
        mesh.addRotBox(MatId.CANVAS_COLOR, lpX, deckY + 3.4f, lpZ, 0.42f, 0.56f, 0.42f, pierRot, 1.0f, 0.82f, 0.34f)
        mesh.addRotBox(MatId.TIMBER_BARN, jwx(pierLen + 1.2f, 2.4f), deckY + 0.18f, jwz(pierLen + 1.2f, 2.4f), 1.3f, 1.0f, 1.3f, pierRot + 0.2f, 0.88f, 0.78f, 0.64f)
        mesh.addCylinder(MatId.TIMBER_DARK, jwx(pierLen - 2.2f, -1.4f), deckY + 0.18f, jwz(pierLen - 2.2f, -1.4f), 0.46f, 0.44f, 1.15f, 8, 0.80f, 0.68f, 0.54f)

        // 4B. Lakeside Timber Boathouse seated firmly on deep stone shoreline plinth
        val bhX = jwx(-6.5f, -5.2f); val bhZ = jwz(-6.5f, -5.2f)
        val bhY = max(terrainY(bhX, bhZ), wy + 0.65f)
        mesh.addRotBox(MatId.STONE_LIGHT, bhX, bhY - 5.2f, bhZ, 9.4f, 5.8f, 7.2f, pierRot, 0.82f, 0.82f, 0.78f)
        mesh.addRotBox(MatId.TIMBER_BARN, bhX, bhY + 0.6f, bhZ, 8.8f, 3.6f, 6.6f, pierRot, 0.86f, 0.78f, 0.68f)
        mesh.addPitchedRoof(MatId.ROOF_SLATE, MatId.TIMBER_BARN, bhX, bhY + 4.15f, bhZ, 9.2f, 6.8f, 3.0f, pierRot, 0.76f, 0.80f, 0.86f)
        shadows.addShadow(bhX, bhZ, 7.2f, 1.34f)

        // 4C. 2 Sculpted Wooden Rowboats floating gracefully at the exact natural lakeWaterY!
        addWoodenRowboat(mesh, jwx(pierLen + 2.0f, 7.8f), wy, jwz(pierLen + 2.0f, 7.8f), pierRot + 0.45f)
        addWoodenRowboat(mesh, lx + 16f, wy, lz - 10f, -1.15f)

        // 4D. Lush Lakeside Reed & Cattail Clusters, Shoreline Boulders & Framing Trees
        for (i in 0 until 85) {
            val ang = (i.toFloat() / 85f) * TWO_PI + (rng.nextFloat() - 0.5f) * 0.08f
            val wobble = 1f + 0.10f * sin(ang * 3f + 0.7f) + 0.05f * cos(ang * 5f - 1.1f)
            val rimScale = 0.94f + rng.nextFloat() * 0.16f
            val rx = lx + cos(ang) * WorldGeography.LAKE_RX * wobble * rimScale
            val rz = lz + sin(ang) * WorldGeography.LAKE_RZ * wobble * rimScale
            if (hypot(rx - pierStartX, rz - pierStartZ) < 16f) continue
            val ry = terrainY(rx, rz)
            if (ry in (wy - 0.65f)..(wy + 1.4f)) {
                val h = 1.45f + rng.nextFloat() * 1.15f
                mesh.addGrassOrReedTuft(rx, ry, rz, 1.35f + rng.nextFloat() * 0.75f, h, rng.nextFloat() * TWO_PI, 0.78f, 0.92f, 0.64f)
                if (i % 3 == 0) {
                    mesh.addCylinder(MatId.TIMBER_DARK, rx, ry + h * 0.72f, rz, 0.09f, 0.09f, 0.45f, 6, 0.44f, 0.28f, 0.18f)
                }
            }
        }
        for (i in 0 until 24) {
            val ang = (i.toFloat() / 24f) * TWO_PI + rng.nextFloat() * 0.18f
            val wobble = 1f + 0.10f * sin(ang * 3f + 0.7f) + 0.05f * cos(ang * 5f - 1.1f)
            val rx = lx + cos(ang) * WorldGeography.LAKE_RX * wobble * (1.03f + rng.nextFloat() * 0.08f)
            val rz = lz + sin(ang) * WorldGeography.LAKE_RZ * wobble * (1.03f + rng.nextFloat() * 0.08f)
            if (hypot(rx - pierStartX, rz - pierStartZ) < 18f) continue
            if (WorldGeography.isNearCitadelWall(rx, rz, 10.5f)) continue
            val ry = terrainY(rx, rz)
            val s = 1.1f + rng.nextFloat() * 1.5f
            mesh.addSculptedCrag(rx, ry - 0.45f, rz, s * 1.35f, s * 0.68f, s * 1.1f, rng.nextFloat() * TWO_PI, seed++, 0.56f, 0.58f, 0.54f)
        }
        for (i in 0 until 22) {
            val ang = (i.toFloat() / 22f) * TWO_PI + rng.nextFloat() * 0.16f
            val wobble = 1f + 0.10f * sin(ang * 3f + 0.7f) + 0.05f * cos(ang * 5f - 1.1f)
            val tx = lx + cos(ang) * WorldGeography.LAKE_RX * wobble * (1.16f + rng.nextFloat() * 0.18f)
            val tz = lz + sin(ang) * WorldGeography.LAKE_RZ * wobble * (1.16f + rng.nextFloat() * 0.18f)
            if (hypot(tx - pierStartX, tz - pierStartZ) < 22f) continue
            if (WorldGeography.isNearCitadelWall(tx, tz, 11.5f)) continue
            val ty = terrainY(tx, tz)
            if (ty < wy + 0.5f) continue
            val sc = 1.05f + rng.nextFloat() * 0.85f
            if (i % 3 == 0) {
                val pal = CONIFER_PAL[rng.nextInt(CONIFER_PAL.size)]
                forest.addConiferTree(tx, ty - 0.18f, tz, sc, rng.nextFloat() * TWO_PI, seed++, pal[0], pal[1], pal[2], detailed = true)
                shadows.addShadow(tx, tz, 1.7f * sc, 1.45f)
            } else {
                val pal = OAK_PAL[rng.nextInt(OAK_PAL.size)]
                forest.addOakTree(tx, ty - 0.18f, tz, sc, rng.nextFloat() * TWO_PI, seed++, pal[0], pal[1], pal[2], detailed = true)
                shadows.addShadow(tx, tz, 2.1f * sc, 1.38f)
            }
        }
    }

    private fun addWoodenRowboat(mesh: ZoneMeshBuilder, cx: Float, waterY: Float, cz: Float, rotY: Float) {
        val c = cos(rotY); val s = sin(rotY)
        fun wx(lx: Float, lz: Float) = cx + lx * c - lz * s
        fun wz(lx: Float, lz: Float) = cz + lx * s + lz * c
        val yB = waterY - 0.12f
        mesh.addRotBox(MatId.TIMBER_DARK, cx, yB, cz, 1.75f, 0.22f, 3.6f, rotY, 0.76f, 0.62f, 0.48f)
        mesh.addRotBox(MatId.TIMBER_BARN, wx(-0.92f, 0f), yB + 0.16f, wz(-0.92f, 0f), 0.18f, 0.72f, 3.7f, rotY, 0.88f, 0.76f, 0.60f)
        mesh.addRotBox(MatId.TIMBER_BARN, wx(0.92f, 0f), yB + 0.16f, wz(0.92f, 0f), 0.18f, 0.72f, 3.7f, rotY, 0.88f, 0.76f, 0.60f)
        for (endSign in floatArrayOf(-1f, 1f)) {
            val zBase = endSign * 1.80f
            val zTip = endSign * 2.85f
            mesh.addBeam(MatId.TIMBER_BARN, wx(-0.92f, zBase), yB + 0.54f, wz(-0.92f, zBase), wx(0f, zTip), yB + 0.68f, wz(0f, zTip), 0.24f, 0.86f, 0.74f, 0.58f)
            mesh.addBeam(MatId.TIMBER_BARN, wx(0.92f, zBase), yB + 0.54f, wz(0.92f, zBase), wx(0f, zTip), yB + 0.68f, wz(0f, zTip), 0.24f, 0.86f, 0.74f, 0.58f)
            mesh.addTri(
                MatId.TIMBER_DARK,
                wx(-0.88f, zBase), yB + 0.18f, wz(-0.88f, zBase), 0f, 0f,
                wx(0.88f, zBase), yB + 0.18f, wz(0.88f, zBase), 1f, 0f,
                wx(0f, zTip), yB + 0.32f, wz(0f, zTip), 0.5f, 1f,
                0.76f, 0.64f, 0.50f
            )
        }
        for (bz in floatArrayOf(-1.05f, 0f, 1.05f)) {
            mesh.addRotBox(MatId.TIMBER_BARN, wx(0f, bz), yB + 0.52f, wz(0f, bz), 1.82f, 0.12f, 0.42f, rotY, 0.94f, 0.84f, 0.68f)
        }
        mesh.addBeam(MatId.TIMBER_BARN, wx(-0.48f, -1.6f), yB + 0.68f, wz(-0.48f, -1.6f), wx(-0.32f, 1.5f), yB + 0.68f, wz(-0.32f, 1.5f), 0.10f, 0.96f, 0.88f, 0.72f)
        mesh.addBeam(MatId.TIMBER_BARN, wx(0.48f, -1.5f), yB + 0.68f, wz(0.48f, -1.5f), wx(0.32f, 1.6f), yB + 0.68f, wz(0.32f, 1.6f), 0.10f, 0.96f, 0.88f, 0.72f)
    }

    // =========================================================================
    // ZONE 6: 화강암 석산 (ULTRA-PRECISION REAL GRANITE QUARRY & STEPPED MASSIF)
    // Sheer 3-tier stepped cleaved granite amphitheater benches, jagged columnar
    // granite mountain massif peaks, wooden cliff scaffolding, dual derrick cranes,
    // stone-hauling rail & trolley, angular talus scree aprons & ashlar block yard!
    // =========================================================================
    private fun buildGraniteQuarryZone(
        mesh: ZoneMeshBuilder,
        forest: WorldForestBuilder,
        shadows: ZoneShadowBuilder,
        cx: Float = WorldGeography.QUARRY_X,
        cz: Float = WorldGeography.QUARRY_Z,
        qRotOverride: Float? = null,
        rngSeed: Int = 66239,
        seedStart: Int = 10001
    ) {
        val rng = FastRng(rngSeed)
        var seed = seedStart
        val isRegional = (abs(cx) >= 600f || abs(cz) >= 600f)
        val cragSides = if (isRegional) 4 else 9
        val benchCols = if (isRegional) 2 else 5

        // Quarry local coordinate frame: +U climbs into the granite massif; +V runs along the curved quarry face
        val fx = if (qRotOverride != null) cos(qRotOverride) else 0.82f
        val fz = if (qRotOverride != null) sin(qRotOverride) else -0.57f
        val rx = if (qRotOverride != null) -fz else 0.57f
        val rz = if (qRotOverride != null) fx else 0.82f
        val qRot = qRotOverride ?: atan2(fz, fx)
        fun qwx(u: Float, v: Float) = cx + u * fx + v * rx
        fun qwz(u: Float, v: Float) = cz + u * fz + v * rz

        val yardRefY = terrainY(qwx(0f, 0f), qwz(0f, 0f))

        // -------------------------------------------------------------------------
        // 6A. 2 ORGANIC WEATHERED STEPPED QUARRY CUTS CARVED INTO THE GRANITE MOUNTAIN
        // -------------------------------------------------------------------------
        val qTier1H = 6.8f
        val qTier2H = 13.4f
        val tier1Segs = if (isRegional) 3 else 5
        for (i in 0 until tier1Segs) {
            val t = (i.toFloat() / (tier1Segs - 1)) * 2f - 1f
            val vCenter = t * 26f
            val curveU = 11.5f + t * t * 6.5f - (if (i == 2) 1.6f else 0f)
            val segAng = qRot + t * 0.38f
            val sfx = cos(segAng); val sfz = sin(segAng)
            val srx = -sfz; val srz = sfx
            val bx = qwx(curveU, vCenter); val bz = qwz(curveU, vCenter)
            val localGround = min(yardRefY - 1.5f, terrainY(bx, bz) - 3.0f)
            val topTarget = yardRefY + qTier1H + (if (i == 1 || i == 3) 0.70f else 0f) + (rng.nextFloat() - 0.5f) * 0.6f
            val h = max(6.0f, topTarget - localGround)
            mesh.addQuarryBenchBlock(
                bx, localGround, bz,
                faceW = if (isRegional) 22.0f else 14.8f, height = h, depth = 15.0f,
                fx = sfx, fz = sfz, rx = srx, rz = srz,
                seed = seed++,
                baseShade = 0.83f + (i % 2) * 0.04f,
                addDrillGrooves = !isRegional && (i in 1..3),
                cols = benchCols
            )
        }

        val tier2Segs = if (isRegional) 4 else 6
        for (i in 0 until tier2Segs) {
            val t = (i.toFloat() / (tier2Segs - 1)) * 2f - 1f
            val vCenter = t * 33f
            val curveU = 24.5f + t * t * 7.5f
            val segAng = qRot + t * 0.32f
            val sfx = cos(segAng); val sfz = sin(segAng)
            val srx = -sfz; val srz = sfx
            val bx = qwx(curveU, vCenter); val bz = qwz(curveU, vCenter)
            val localBase = yardRefY + 4.0f
            val topTarget = yardRefY + qTier2H + (1f - t * t) * 1.8f + (rng.nextFloat() - 0.5f) * 0.85f
            mesh.addQuarryBenchBlock(
                bx, localBase, bz,
                faceW = if (isRegional) 22.0f else 15.4f, height = topTarget - localBase, depth = 17.0f,
                fx = sfx, fz = sfz, rx = srx, rz = srz,
                seed = seed++,
                baseShade = 0.77f + (i % 3) * 0.03f,
                addDrillGrooves = !isRegional && (i in 2..3),
                cols = benchCols
            )
        }

        // -------------------------------------------------------------------------
        // 6B. BROAD, GROUNDED WEATHERED GRANITE MOUNTAIN MASSIF & FLANKING SHOULDERS
        // -------------------------------------------------------------------------
        val summitPeaks = arrayOf(
            floatArrayOf(40f, -6f, 25f, 16.0f, 0.76f),
            floatArrayOf(44f, 16f, 24f, 14.8f, 0.74f),
            floatArrayOf(38f, -26f, 23f, 14.2f, 0.77f),
            floatArrayOf(54f, -14f, 25f, 15.2f, 0.73f),
            floatArrayOf(56f, 10f, 24f, 14.5f, 0.72f),
            floatArrayOf(50f, 34f, 21f, 12.5f, 0.75f),
            floatArrayOf(46f, -42f, 20f, 11.8f, 0.76f),
            floatArrayOf(66f, 2f, 22f, 11.5f, 0.71f),
            floatArrayOf(24f, -38f, 17f, 10.2f, 0.76f),
            floatArrayOf(24f, 38f, 17f, 9.8f, 0.75f),
            floatArrayOf(14f, -34f, 15f, 8.0f, 0.78f),
            floatArrayOf(14f, 34f, 15f, 7.8f, 0.77f),
            floatArrayOf(26f, -52f, 16f, 8.0f, 0.74f),
            floatArrayOf(26f, 52f, 16f, 7.6f, 0.73f)
        )
        val qPeakLimit = if (isRegional) 4 else summitPeaks.size
        val qPeakRibs = if (isRegional) 1 else 4
        for (idx in 0 until qPeakLimit) {
            val pk = summitPeaks[idx]
            val px = qwx(pk[0], pk[1]); val pz = qwz(pk[0], pk[1])
            val py = terrainY(px, pz)
            mesh.addFracturedGranitePeak(px, py, pz, pk[2] * if (isRegional) 1.22f else 1.0f, pk[3], qRot + rng.nextFloat() * 0.8f, seed++, pk[4], ribs = qPeakRibs, cragSides = cragSides)
        }

        // -------------------------------------------------------------------------
        // 6C. DENSE ANGULAR TALUS, SCREE & SPLIT GRANITE ROCKFALL APRONS
        // -------------------------------------------------------------------------
        val qTalusCount = if (isRegional) 6 else 48
        for (i in 0 until qTalusCount) {
            val t = (rng.nextFloat() * 2f - 1f)
            val vPos = t * 44f
            val uPos = (6.5f + t * t * 7.5f) + (rng.nextFloat() - 0.35f) * 7.5f
            val rxP = qwx(uPos, vPos); val rzP = qwz(uPos, vPos)
            if (hypot(rxP - qwx(-2f, -2f), rzP - qwz(-2f, -2f)) < 5.5f) continue
            val ryP = terrainY(rxP, rzP)
            val s = 0.85f + rng.nextFloat() * 2.15f
            val sh = 0.74f + rng.nextFloat() * 0.16f
            mesh.addSculptedCrag(rxP, ryP - 0.35f, rzP, s * 1.34f, s * 0.66f, s * 1.00f, rng.nextFloat() * TWO_PI, seed++, sh, sh * 0.99f, sh * 0.92f, sides = cragSides)
        }
        val qShelfCount = if (isRegional) 2 else 24
        for (i in 0 until qShelfCount) {
            val isUpper = (i >= qShelfCount / 2)
            val t = (rng.nextFloat() * 2f - 1f) * 0.82f
            val vPos = t * 30f
            val uPos = (if (isUpper) 27f else 15.5f) + t * t * 7.5f + (rng.nextFloat() - 0.5f) * 3.0f
            val bx = qwx(uPos, vPos); val bz = qwz(uPos, vPos)
            val by = yardRefY + (if (isUpper) qTier2H else qTier1H)
            val s = 0.75f + rng.nextFloat() * 1.35f
            val sh = 0.80f + rng.nextFloat() * 0.14f
            mesh.addSculptedCrag(bx, by - 0.15f, bz, s * 1.20f, s * 0.62f, s * 0.95f, rng.nextFloat() * TWO_PI, seed++, sh, sh * 0.99f, sh * 0.92f, sides = cragSides)
        }

        // -------------------------------------------------------------------------
        // 6D. TIMBER QUARRY SCAFFOLDING & LADDERS CLINGING TO THE GRANITE BENCH WALLS
        // -------------------------------------------------------------------------
        if (!isRegional) {
            val scaffConfigs = arrayOf(
                floatArrayOf(11.0f, -18f, yardRefY, qTier1H - 0.3f),
                floatArrayOf(11.5f, 16f, yardRefY, qTier1H - 0.2f),
                floatArrayOf(22.5f, 6f, yardRefY + qTier1H, qTier2H - qTier1H - 0.2f)
            )
            for (sc in scaffConfigs) {
                val su = sc[0]; val sv = sc[1]; val sy0 = sc[2]; val sh = sc[3]
                val scaffW = 7.2f
                for (dv in floatArrayOf(-scaffW * 0.5f, 0f, scaffW * 0.5f)) {
                    val p1x = qwx(su - 1.6f, sv + dv); val p1z = qwz(su - 1.6f, sv + dv)
                    val p2x = qwx(su + 0.4f, sv + dv); val p2z = qwz(su + 0.4f, sv + dv)
                    val g1 = min(sy0 - 0.6f, terrainY(p1x, p1z) - 0.8f)
                    mesh.addRotBox(MatId.TIMBER_DARK, p1x, g1, p1z, 0.30f, (sy0 + sh + 0.9f) - g1, 0.30f, qRot, 0.78f, 0.70f, 0.60f)
                    mesh.addRotBox(MatId.TIMBER_DARK, p2x, sy0 - 0.5f, p2z, 0.28f, sh + 1.2f, 0.28f, qRot, 0.76f, 0.68f, 0.58f)
                }
                for (deckFrac in floatArrayOf(0.50f, 0.96f)) {
                    val dy = sy0 + sh * deckFrac
                    mesh.addRotBox(MatId.TIMBER_BARN, qwx(su - 0.6f, sv), dy, qwz(su - 0.6f, sv), 2.3f, 0.20f, scaffW + 0.8f, qRot, 0.88f, 0.80f, 0.68f)
                    mesh.addBeam(MatId.TIMBER_DARK, qwx(su - 1.6f, sv - scaffW * 0.5f), dy + 1.0f, qwz(su - 1.6f, sv - scaffW * 0.5f), qwx(su - 1.6f, sv + scaffW * 0.5f), dy + 1.0f, qwz(su - 1.6f, sv + scaffW * 0.5f), 0.14f, 0.80f, 0.72f, 0.60f)
                }
                mesh.addBeam(MatId.TIMBER_DARK, qwx(su - 1.6f, sv - scaffW * 0.5f), sy0 + 0.5f, qwz(su - 1.6f, sv - scaffW * 0.5f), qwx(su - 1.6f, sv + scaffW * 0.5f), sy0 + sh * 0.95f, qwz(su - 1.6f, sv + scaffW * 0.5f), 0.16f, 0.74f, 0.66f, 0.56f)
                for (side in floatArrayOf(-0.36f, 0.36f)) {
                    mesh.addBeam(
                        MatId.TIMBER_BARN,
                        qwx(su - 3.0f, sv + 1.4f + side), sy0 - 0.2f, qwz(su - 3.0f, sv + 1.4f + side),
                        qwx(su - 1.5f, sv + 1.4f + side), sy0 + sh + 0.6f, qwz(su - 1.5f, sv + 1.4f + side),
                        0.12f, 0.90f, 0.82f, 0.70f
                    )
                }
            }
        }

        // -------------------------------------------------------------------------
        // 6E. DUAL TIMBER A-FRAME QUARRY DERRICK CRANES (LOWER YARD + UPPER BENCH)
        // -------------------------------------------------------------------------
        fun addDerrickCrane(ux: Float, vz: Float, yBase: Float, craneRot: Float, mastH: Float, boomLen: Float) {
            val cCos = cos(craneRot); val cSin = sin(craneRot)
            val baseX = qwx(ux, vz); val baseZ = qwz(ux, vz)
            mesh.addRotBox(MatId.STONE_LIGHT, baseX, yBase - 4.2f, baseZ, 5.4f, 4.7f, 5.4f, craneRot, 0.84f, 0.83f, 0.79f)
            mesh.addRotBox(MatId.TIMBER_DARK, baseX, yBase + 0.4f, baseZ, 0.82f, mastH, 0.82f, craneRot, 0.84f, 0.75f, 0.63f)
            if (!isRegional) {
                mesh.addHorizontalCylinder(MatId.TIMBER_BARN, baseX - cCos * 1.4f, yBase + 2.2f, baseZ - cSin * 1.4f, 0.55f, 1.8f, craneRot + 1.57f, 8, 0.78f, 0.68f, 0.54f)
            }
            val stay1X = baseX - 8.2f * cCos - 6.0f * cSin; val stay1Z = baseZ - 8.2f * cSin + 6.0f * cCos
            val stay2X = baseX - 8.2f * cCos + 6.0f * cSin; val stay2Z = baseZ - 8.2f * cSin - 6.0f * cCos
            mesh.addBeam(MatId.TIMBER_DARK, baseX, yBase + mastH - 0.5f, baseZ, stay1X, min(yBase, terrainY(stay1X, stay1Z)) - 0.5f, stay1Z, 0.46f, 0.80f, 0.72f, 0.62f)
            mesh.addBeam(MatId.TIMBER_DARK, baseX, yBase + mastH - 0.5f, baseZ, stay2X, min(yBase, terrainY(stay2X, stay2Z)) - 0.5f, stay2Z, 0.46f, 0.80f, 0.72f, 0.62f)
            val tipX = baseX + boomLen * cCos; val tipZ = baseZ + boomLen * cSin; val tipY = yBase + mastH * 0.90f
            mesh.addBeam(MatId.TIMBER_DARK, baseX, yBase + 2.0f, baseZ, tipX, tipY, tipZ, 0.52f, 0.86f, 0.78f, 0.66f)
            mesh.addBeam(MatId.TIMBER_BARN, baseX, yBase + mastH, baseZ, tipX, tipY, tipZ, 0.16f, 0.62f, 0.54f, 0.42f)
            mesh.addBeam(MatId.TIMBER_BARN, tipX, tipY, tipZ, tipX, yBase + 5.2f, tipZ, 0.14f, 0.58f, 0.50f, 0.40f)
            mesh.addRotBox(MatId.STONE_LIGHT, tipX, yBase + 3.0f, tipZ, 2.55f, 2.15f, 2.25f, craneRot + 0.25f, 0.92f, 0.91f, 0.86f)
            shadows.addShadow(baseX, baseZ, 6.2f, 1.42f)
        }
        val cr1Y = terrainY(qwx(-5f, 7f), qwz(-5f, 7f))
        addDerrickCrane(-5f, 7f, cr1Y, qRot - 0.35f, 12.6f, 11.8f)
        if (!isRegional) {
            addDerrickCrane(15.5f, -12f, yardRefY + qTier1H, qRot + 2.65f, 9.8f, 9.2f)
        }

        // -------------------------------------------------------------------------
        // 6F. QUARRY STONE-HAULING NARROW-GAUGE TRACK & LOADED FLATBED STONE TROLLEY
        // -------------------------------------------------------------------------
        val trackStartU = 8.5f
        val trackEndU = -26.0f
        val trackV = -2.5f
        val sleepers = if (isRegional) 6 else 24
        for (s in 0..sleepers) {
            val uPos = trackStartU + (trackEndU - trackStartU) * (s.toFloat() / sleepers)
            val tx = qwx(uPos, trackV); val tz = qwz(uPos, trackV)
            val ty = terrainY(tx, tz)
            mesh.addRotBox(MatId.TIMBER_DARK, tx, ty - 0.04f, tz, 0.34f, 0.18f, 2.75f, qRot, 0.70f, 0.62f, 0.52f)
        }
        val qRailSegs = if (isRegional) 2 else 7
        for (railV in floatArrayOf(-0.92f, 0.92f)) {
            for (seg in 0 until qRailSegs) {
                val uA = trackStartU + (trackEndU - trackStartU) * (seg.toFloat() / qRailSegs)
                val uB = trackStartU + (trackEndU - trackStartU) * ((seg + 1).toFloat() / qRailSegs)
                val xA = qwx(uA, trackV + railV); val zA = qwz(uA, trackV + railV); val yA = terrainY(xA, zA) + 0.18f
                val xB = qwx(uB, trackV + railV); val zB = qwz(uB, trackV + railV); val yB = terrainY(xB, zB) + 0.18f
                mesh.addBeam(MatId.STONE_LIGHT, xA, yA, zA, xB, yB, zB, 0.14f, 0.46f, 0.47f, 0.50f)
            }
        }
        val trX = qwx(-8.5f, trackV); val trZ = qwz(-8.5f, trackV)
        val trY = terrainY(trX, trZ) + 0.24f
        mesh.addRotBox(MatId.TIMBER_DARK, trX, trY + 0.48f, trZ, 3.8f, 0.34f, 2.35f, qRot, 0.76f, 0.66f, 0.54f)
        if (!isRegional) {
            for (du in floatArrayOf(-1.25f, 1.25f)) {
                for (dv in floatArrayOf(-0.95f, 0.95f)) {
                    mesh.addHorizontalCylinder(MatId.STONE_LIGHT, qwx(-8.5f + du, trackV + dv), trY + 0.36f, qwz(-8.5f + du, trackV + dv), 0.36f, 0.18f, qRot + 1.57f, 8, 0.30f, 0.30f, 0.32f)
                }
            }
        }
        mesh.addRotBox(MatId.STONE_LIGHT, trX, trY + 0.82f, trZ, 3.1f, 2.05f, 1.95f, qRot + 0.03f, 0.90f, 0.89f, 0.84f)
        shadows.addShadow(trX, trZ, 3.2f, 1.25f)

        // -------------------------------------------------------------------------
        // 6G. FRESHLY CUT ASHLAR GRANITE STACKS, HALF-SPLIT MONOLITHS & STONECUTTER'S PAVILION
        // -------------------------------------------------------------------------
        val stacks = arrayOf(
            floatArrayOf(-17f, 12f, qRot + 0.18f),
            floatArrayOf(-10f, 21f, qRot - 0.24f),
            floatArrayOf(-21f, -13f, qRot + 0.42f),
            floatArrayOf(0f, 24f, qRot - 0.12f),
            floatArrayOf(-26f, 4f, qRot + 0.08f)
        )
        val stackLimit = if (isRegional) 2 else stacks.size
        for (si in 0 until stackLimit) {
            val st = stacks[si]
            val sx = qwx(st[0], st[1]); val sz = qwz(st[0], st[1]); val sRot = st[2]
            val sy = terrainY(sx, sz)
            val cs = cos(sRot); val sn = sin(sRot)
            mesh.addRotBox(MatId.TIMBER_DARK, sx, sy - 2.4f, sz, 6.4f, 2.56f, 4.4f, sRot, 0.72f, 0.64f, 0.54f)
            if (!isRegional) {
                for (ix in floatArrayOf(-1.48f, 1.48f)) {
                    for (iz in floatArrayOf(-1.08f, 1.08f)) {
                        val bx = sx + ix * cs - iz * sn
                        val bz = sz + ix * sn + iz * cs
                        mesh.addRotBox(MatId.STONE_LIGHT, bx, sy + 0.16f, bz, 2.65f, 1.78f, 1.88f, sRot, 0.89f, 0.88f, 0.83f)
                    }
                }
                for (ix in floatArrayOf(-1.22f, 1.22f)) {
                    val bx = sx + ix * cs
                    val bz = sz + ix * sn
                    mesh.addRotBox(MatId.STONE_LIGHT, bx, sy + 1.94f, bz, 2.30f, 1.56f, 1.78f, sRot + 0.04f, 0.94f, 0.93f, 0.88f)
                }
            } else {
                mesh.addRotBox(MatId.STONE_LIGHT, sx, sy + 0.16f, sz, 5.6f, 1.78f, 3.8f, sRot, 0.89f, 0.88f, 0.83f)
                mesh.addRotBox(MatId.STONE_LIGHT, sx, sy + 1.94f, sz, 4.2f, 1.56f, 2.2f, sRot + 0.04f, 0.94f, 0.93f, 0.88f)
            }
            shadows.addShadow(sx, sz, 4.2f, 1.28f)
        }

        // Stonecutter's Timber Workshop Shed + open masonry canopy with deep hillside stone plinth
        val wsX = qwx(-32f, 14f); val wsZ = qwz(-32f, 14f)
        val wsY = terrainY(wsX, wsZ)
        val wsRot = qRot + 0.32f
        mesh.addRotBox(MatId.STONE_LIGHT, wsX, wsY - 4.8f, wsZ, 11.2f, 5.4f, 7.8f, wsRot, 0.84f, 0.83f, 0.79f)
        mesh.addRotBox(MatId.TIMBER_BARN, wsX, wsY + 0.6f, wsZ, 10.4f, 3.8f, 7.2f, wsRot, 0.88f, 0.80f, 0.70f)
        mesh.addPitchedRoof(MatId.ROOF_SLATE, MatId.TIMBER_BARN, wsX, wsY + 4.35f, wsZ, 10.8f, 7.4f, 3.3f, wsRot, 0.72f, 0.76f, 0.82f)
        shadows.addShadow(wsX, wsZ, 8.0f, 1.35f)

        // -------------------------------------------------------------------------
        // 6H. HARDY ALPINE PINES & SHRUBS CLINGING TO UPPER GRANITE LEDGES & FLANKS
        // -------------------------------------------------------------------------
        val quarryPineCount = if (isRegional) 5 else 24
        for (i in 0 until quarryPineCount) {
            val side = if (i % 2 == 0) 1f else -1f
            val isCrest = i < (quarryPineCount * 5) / 12
            val uTree = if (isCrest) 42f + rng.nextFloat() * 28f else 8f + rng.nextFloat() * 48f
            val vTree = if (isCrest) (rng.nextFloat() * 2f - 1f) * 48f else side * (40f + rng.nextFloat() * 24f)
            val px = qwx(uTree, vTree); val pz = qwz(uTree, vTree)
            val py = terrainY(px, pz)
            val sc = (0.90f + rng.nextFloat() * 0.85f) * if (isRegional) 1.35f else 1.0f
            val pal = CONIFER_PAL[rng.nextInt(CONIFER_PAL.size)]
            forest.addConiferTree(px, py - 0.3f, pz, sc, rng.nextFloat() * TWO_PI, seed++, pal[0], pal[1], pal[2], detailed = !isRegional)
            shadows.addShadow(px, pz, 1.65f * sc, 1.48f)
        }
    }

    // =========================================================================
    // 4 GRAND WINDING CARDINAL RIVERS (CENTRAL MOUNTAIN -> NORTH/EAST/SOUTH/WEST OCEANS)
    // Pure natural waterways: ZERO buildings, ZERO bridges, ZERO watermills, ZERO boats
    // on or over the water — only natural dry-land reeds, river boulders & framing trees
    // placed strictly outside the widened riverbanks.
    // =========================================================================
    private fun buildExpandedRiverZone(
        mesh: ZoneMeshBuilder,
        forest: WorldForestBuilder,
        shadows: ZoneShadowBuilder,
        river: ExpandedRiverSpec
    ) {
        val rng = FastRng(river.rngSeed)
        var seed = river.baseSeed

        // Natural dry-land riverbank reeds, smooth boulders & framing streamside trees strictly outside the river
        val isOuterRiver = abs(river.pointXAt(0.5f)) > 6600f || abs(river.pointZAt(0.5f)) > 5400f
        val bankSamples = if (isOuterRiver) 24 else 44
        for (i in 3 until bankSamples - 2) {
            val t = i.toFloat() / bankSamples
            val rcx = river.pointXAt(t)
            val rcz = river.pointZAt(t)
            if (WorldGeography.continentMask(rcx, rcz) < 0.08f) continue
            val rAng = river.tangentAngleAt(t)
            val nx = -sin(rAng)
            val nz = cos(rAng)
            val localW = river.effectiveHalfWidthAt(t)
            val localWy = river.waterYAtT(t)

            for (side in floatArrayOf(-1f, 1f)) {
                val reedDist = max(localW * 1.32f, localW + 46f) + rng.nextFloat() * 14f
                val px = rcx + nx * side * reedDist + (rng.nextFloat() - 0.5f) * 14f
                val pz = rcz + nz * side * reedDist + (rng.nextFloat() - 0.5f) * 14f
                if (WorldGeography.continentMask(px, pz) < 0.08f) continue
                if (WorldGeography.isOnCentralAureliaMountain(px, pz, 34f)) continue
                if (WorldGeography.isNearAnyExpandedRiver(px, pz, extraMargin = 16f)) continue
                if (WorldGeography.isNearHarborOrShipyard(px, pz, 14f)) continue

                val py = terrainY(px, pz)
                if (localWy < 95f && py in (localWy + 0.35f)..(localWy + 3.2f)) {
                    mesh.addGrassOrReedTuft(px, py, pz, 1.65f + rng.nextFloat() * 0.80f, 1.60f + rng.nextFloat() * 1.05f, rng.nextFloat() * TWO_PI, 0.76f, 0.92f, 0.62f)
                }
                if (rng.nextFloat() < 0.24f && py > localWy + 0.55f) {
                    val bs = (0.85f + 0.40f * (localW / river.baseHalfWidth).coerceIn(0.2f, 1.1f)) * (1.10f + rng.nextFloat() * 1.45f)
                    mesh.addSculptedCrag(px + nx * side * 3.0f, py - 0.45f, pz + nz * side * 3.0f, bs * 1.32f, bs * 0.68f, bs * 1.04f, rng.nextFloat() * TWO_PI, seed++, 0.54f, 0.56f, 0.52f, sides = 4)
                }
                if (rng.nextFloat() < 0.40f) {
                    val treeDist = max(localW * 1.52f, localW + 68f) + rng.nextFloat() * 32f
                    val tx = rcx + nx * side * treeDist + (rng.nextFloat() - 0.5f) * 18f
                    val tz = rcz + nz * side * treeDist + (rng.nextFloat() - 0.5f) * 18f
                    if (WorldGeography.continentMask(tx, tz) < 0.10f) continue
                    if (WorldGeography.isOnCentralAureliaMountain(tx, tz, 36f)) continue
                    if (WorldGeography.isNearAnyExpandedRiver(tx, tz, extraMargin = 28f)) continue
                    if (WorldGeography.isNearHarborOrShipyard(tx, tz, 18f)) continue
                    if (WorldGeography.isInsideRiverSandbar(tx, tz, marginScale = 0.96f)) continue
                    val ty = terrainY(tx, tz)
                    if (ty > localWy + 1.15f && ty < 140f) {
                        val sc = 1.45f + rng.nextFloat() * 0.98f
                        val isHero = false
                        val rot = rng.nextFloat() * TWO_PI
                        when (forestBiomeStyleFor(tx, tz)) {
                            ForestBiomeStyle.NORDIC -> {
                                val pal = CONIFER_PAL[rng.nextInt(CONIFER_PAL.size)]
                                forest.addConiferTree(tx, ty - 0.22f, tz, sc * 1.08f, rot, seed++, pal[0], pal[1], pal[2], detailed = isHero)
                                shadows.addShadow(tx, tz, 1.85f * sc, 1.45f)
                            }
                            ForestBiomeStyle.OASIS -> {
                                if (rng.nextFloat() < 0.62f) {
                                    forest.addOasisPalm(tx, ty - 0.22f, tz, sc * 1.08f, rot, seed++)
                                    shadows.addShadow(tx, tz, 1.65f * sc, 1.45f)
                                } else {
                                    forest.addSavannaAcacia(tx, ty - 0.22f, tz, sc * 1.05f, rot, seed++)
                                    shadows.addShadow(tx, tz, 2.35f * sc, 1.32f)
                                }
                            }
                            ForestBiomeStyle.TROPICAL -> {
                                val roll = rng.nextFloat()
                                when {
                                    roll < 0.48f -> {
                                        forest.addAmazonStiltMangrove(tx, ty - 0.28f, tz, sc * 1.08f, rot, seed++)
                                        shadows.addShadow(tx, tz, 2.25f * sc, 1.36f)
                                    }
                                    roll < 0.78f -> {
                                        forest.addAmazonCanopyTree(tx, ty - 0.22f, tz, sc * 1.10f, rot, seed++, 0.70f, 1.04f, 0.64f)
                                        shadows.addShadow(tx, tz, 2.50f * sc, 1.36f)
                                    }
                                    else -> {
                                        forest.addAmazonAcaiPalm(tx, ty - 0.22f, tz, sc * 1.10f, rot, seed++)
                                        shadows.addShadow(tx, tz, 1.75f * sc, 1.44f)
                                    }
                                }
                            }
                            ForestBiomeStyle.CANYON -> {
                                if (rng.nextFloat() < 0.38f) {
                                    val pal = CONIFER_PAL[rng.nextInt(CONIFER_PAL.size)]
                                    forest.addConiferTree(tx, ty - 0.22f, tz, sc, rot, seed++, pal[0] * 1.10f, pal[1] * 0.96f, pal[2] * 0.78f, detailed = isHero)
                                    shadows.addShadow(tx, tz, 1.85f * sc, 1.45f)
                                } else {
                                    val pal = OAK_PAL[rng.nextInt(OAK_PAL.size)]
                                    forest.addOakTree(tx, ty - 0.22f, tz, sc, rot, seed++, pal[0] * 1.12f, pal[1] * 0.94f, pal[2] * 0.74f, detailed = isHero)
                                    shadows.addShadow(tx, tz, 2.20f * sc, 1.38f)
                                }
                            }
                            ForestBiomeStyle.TEMPERATE -> {
                                if (rng.nextFloat() < 0.28f) {
                                    val pal = CONIFER_PAL[rng.nextInt(CONIFER_PAL.size)]
                                    forest.addConiferTree(tx, ty - 0.22f, tz, sc, rot, seed++, pal[0], pal[1], pal[2], detailed = isHero)
                                    shadows.addShadow(tx, tz, 1.85f * sc, 1.45f)
                                } else {
                                    val pal = OAK_PAL[rng.nextInt(OAK_PAL.size)]
                                    forest.addOakTree(tx, ty - 0.22f, tz, sc, rot, seed++, pal[0], pal[1], pal[2], detailed = isHero)
                                    shadows.addShadow(tx, tz, 2.25f * sc, 1.38f)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Natural riverside sandbar surface accents (sun-bleached driftwood logs, smooth river pebbles,
        // and sparse inland beach-grass tufts — ultra-lightweight, purely natural, zero buildings!)
        for (sb in WorldGeography.riverSandbarSites) {
            if (sb.riverId != river.id) continue
            val sbRng = FastRng(sb.seed * 7919 + 31)
            val cosR = sb.cosR
            val sinR = sb.sinR
            fun sbWx(lx: Float, lz: Float) = sb.x + lx * cosR - lz * sinR
            fun sbWz(lx: Float, lz: Float) = sb.z + lx * sinR + lz * cosR

            // 1. 2 weathered sun-bleached driftwood logs resting half-buried in the dry sand
            for (dIdx in 0 until 2) {
                val lx = (sbRng.nextFloat() - 0.5f) * sb.rxAlong * 1.10f
                val lz = (sbRng.nextFloat() - 0.5f) * sb.rzAcross * 0.72f
                val dx = sbWx(lx, lz); val dz = sbWz(lx, lz)
                val sSample = WorldGeography.sampleTerrain(dx, dz)
                if (sSample.waterDepth > 0.05f || sSample.biome != WorldBiome.SANDY_BEACH) continue
                val dy = terrainY(dx, dz)
                val logAng = sb.rot + (sbRng.nextFloat() - 0.5f) * 1.15f
                val logLen = 7.5f + sbRng.nextFloat() * 5.5f
                val hx = cos(logAng) * logLen * 0.5f
                val hz = sin(logAng) * logLen * 0.5f
                val y0 = terrainY(dx - hx, dz - hz) + 0.26f
                val y1 = terrainY(dx + hx, dz + hz) + 0.26f
                mesh.addBeam(MatId.TIMBER_DARK, dx - hx, y0, dz - hz, dx + hx, y1, dz + hz, 0.52f + sbRng.nextFloat() * 0.22f, 0.86f, 0.80f, 0.68f)
            }

            // 2. 5 clusters of smooth water-worn river cobbles along the sandbar
            for (pIdx in 0 until 5) {
                val lx = (sbRng.nextFloat() - 0.5f) * sb.rxAlong * 1.35f
                val lz = (sbRng.nextFloat() - 0.5f) * sb.rzAcross * 0.95f
                val px = sbWx(lx, lz); val pz = sbWz(lx, lz)
                val sSample = WorldGeography.sampleTerrain(px, pz)
                if (sSample.waterDepth > 0.05f || sSample.biome != WorldBiome.SANDY_BEACH) continue
                val py = terrainY(px, pz)
                val rad = 1.6f + sbRng.nextFloat() * 2.1f
                mesh.addSculptedCrag(
                    px, py - 0.28f, pz,
                    rad * 1.38f, rad * 0.42f, rad * 1.08f,
                    sbRng.nextFloat() * TWO_PI, seed++,
                    0.66f, 0.63f, 0.57f, sides = 4
                )
            }

            // 3. 6 sparse tufts of golden-green sandbar beach grass along the outer inland edge
            for (gIdx in 0 until 6) {
                val lx = (sbRng.nextFloat() - 0.5f) * sb.rxAlong * 1.45f
                val lz = sb.side * sb.rzAcross * (0.58f + sbRng.nextFloat() * 0.30f)
                val gx = sbWx(lx, lz); val gz = sbWz(lx, lz)
                val sSample = WorldGeography.sampleTerrain(gx, gz)
                if (sSample.waterDepth > 0.05f) continue
                val gy = terrainY(gx, gz)
                if (gy > sb.waterY + 0.55f) {
                    mesh.addGrassOrReedTuft(
                        gx, gy, gz,
                        1.85f + sbRng.nextFloat() * 0.85f,
                        1.65f + sbRng.nextFloat() * 0.95f,
                        sbRng.nextFloat() * TWO_PI,
                        0.82f, 0.90f, 0.58f
                    )
                }
            }
        }
    }

    // =========================================================================
    // 6 SCENIC EXPANDED EMERALD LAKES ACROSS AURELIA
    // Reuses exact locked Emerald Lake craft: weathered oak fishing pier with
    // T-head & lantern post, stone-plinth lakeside boathouse, floating wooden
    // rowboats, shoreline cattail reeds, smooth boulders & framing oaks/pines!
    // =========================================================================
    private fun buildExpandedLakeZone(
        mesh: ZoneMeshBuilder,
        forest: WorldForestBuilder,
        shadows: ZoneShadowBuilder,
        lake: ExpandedLakeSpec
    ) {
        val wy = lake.waterY
        val rng = FastRng(lake.rngSeed)
        var seed = lake.baseSeed

        // 1. Weathered Oak Fishing Pier / Jetty projecting inward from shore at lake.pierAngle
        var shoreScale = 1.04f
        var s = 0.86f
        while (s <= 1.24f) {
            val tx = lake.shorePointX(lake.pierAngle, s)
            val tz = lake.shorePointZ(lake.pierAngle, s)
            if (terrainY(tx, tz) >= wy + 0.35f) {
                shoreScale = s
                break
            }
            s += 0.03f
        }
        val pierStartX = lake.shorePointX(lake.pierAngle, shoreScale)
        val pierStartZ = lake.shorePointZ(lake.pierAngle, shoreScale)
        val pierRot = atan2(lake.z - pierStartZ, lake.x - pierStartX)
        val pCos = cos(pierRot)
        val pSin = sin(pierRot)
        fun jwx(u: Float, v: Float) = pierStartX + u * pCos - v * pSin
        fun jwz(u: Float, v: Float) = pierStartZ + u * pSin + v * pCos

        val isOuterLake = abs(lake.x) > 6600f || abs(lake.z) > 5400f
        val deckY = max(wy + 1.05f, terrainY(pierStartX, pierStartZ) + 0.30f)
        val pierLen = 30f
        val pierW = 5.0f

        val pilingSteps = if (isOuterLake) 4 else 7
        for (i in 0..pilingSteps) {
            val along = i * (pierLen / pilingSteps.toFloat())
            for (side in floatArrayOf(-pierW * 0.44f, pierW * 0.44f)) {
                val px = jwx(along, side); val pz = jwz(along, side)
                val bedY = min(terrainY(px, pz) - 1.0f, wy - 4.5f)
                mesh.addCylinder(MatId.TIMBER_DARK, px, bedY, pz, 0.30f, 0.25f, (deckY + 1.0f) - bedY, if (isOuterLake) 5 else 7, 0.74f, 0.66f, 0.56f)
            }
        }
        if (isOuterLake) {
            mesh.addRotBox(MatId.TIMBER_BARN, jwx(pierLen * 0.5f, 0f), deckY, jwz(pierLen * 0.5f, 0f), pierLen, 0.22f, pierW, pierRot, 0.90f, 0.84f, 0.74f)
        } else {
            for (side in floatArrayOf(-pierW * 0.36f, 0f, pierW * 0.36f)) {
                mesh.addBeam(MatId.TIMBER_DARK, jwx(0f, side), deckY - 0.18f, jwz(0f, side), jwx(pierLen, side), deckY - 0.18f, jwz(pierLen, side), 0.30f, 0.76f, 0.68f, 0.58f)
            }
            val numPlanks = 36
            for (p in 0 until numPlanks) {
                val along = (p + 0.5f) * (pierLen / numPlanks)
                val tint = 0.86f + (p % 3) * 0.05f
                mesh.addRotBox(MatId.TIMBER_BARN, jwx(along, 0f), deckY, jwz(along, 0f), (pierLen / numPlanks) * 0.86f, 0.18f, pierW, pierRot, tint, tint * 0.94f, tint * 0.84f)
            }
        }
        // T-head end platform + lantern post + cargo crates & barrel
        mesh.addRotBox(MatId.TIMBER_BARN, jwx(pierLen + 1.8f, 0f), deckY, jwz(pierLen + 1.8f, 0f), 4.0f, 0.20f, 10.2f, pierRot, 0.90f, 0.84f, 0.74f)
        for (side in floatArrayOf(-4.5f, 4.5f)) {
            val px = jwx(pierLen + 3.0f, side); val pz = jwz(pierLen + 3.0f, side)
            mesh.addCylinder(MatId.TIMBER_DARK, px, wy - 5.2f, pz, 0.32f, 0.28f, (deckY + 1.15f) - (wy - 5.2f), if (isOuterLake) 5 else 7, 0.72f, 0.64f, 0.54f)
        }
        val lpX = jwx(pierLen + 2.8f, -4.0f); val lpZ = jwz(pierLen + 2.8f, -4.0f)
        mesh.addCylinder(MatId.TIMBER_DARK, lpX, deckY, lpZ, 0.15f, 0.13f, 3.8f, 5, 0.72f, 0.66f, 0.58f)
        mesh.addRotBox(MatId.CANVAS_COLOR, lpX, deckY + 3.6f, lpZ, 0.45f, 0.60f, 0.45f, pierRot, 1.0f, 0.82f, 0.34f)
        if (!isOuterLake) {
            mesh.addRotBox(MatId.TIMBER_BARN, jwx(pierLen + 1.4f, 2.6f), deckY + 0.20f, jwz(pierLen + 1.4f, 2.6f), 1.4f, 1.05f, 1.4f, pierRot + 0.2f, 0.88f, 0.78f, 0.64f)
            mesh.addCylinder(MatId.TIMBER_DARK, jwx(pierLen - 2.4f, -1.6f), deckY + 0.20f, jwz(pierLen - 2.4f, -1.6f), 0.48f, 0.46f, 1.2f, 8, 0.80f, 0.68f, 0.54f)
        }

        // 2. Lakeside Timber Boathouse seated firmly on deep stone shoreline plinth
        val bhX = jwx(-7.8f, -6.4f); val bhZ = jwz(-7.8f, -6.4f)
        val bhY = max(terrainY(bhX, bhZ), wy + 0.85f)
        mesh.addRotBox(MatId.STONE_LIGHT, bhX, bhY - 6.5f, bhZ, 10.2f, 7.1f, 7.8f, pierRot, 0.82f, 0.82f, 0.78f)
        mesh.addRotBox(MatId.TIMBER_BARN, bhX, bhY + 0.6f, bhZ, 9.6f, 3.9f, 7.2f, pierRot, 0.86f, 0.78f, 0.68f)
        mesh.addPitchedRoof(MatId.ROOF_SLATE, MatId.TIMBER_BARN, bhX, bhY + 4.45f, bhZ, 10.0f, 7.5f, 3.2f, pierRot, 0.76f, 0.80f, 0.86f)
        shadows.addShadow(bhX, bhZ, 7.8f, 1.34f)

        // 3. Sculpted Wooden Rowboats floating gracefully at lake.waterY
        addWoodenRowboat(mesh, jwx(pierLen + 2.6f, 8.6f), wy, jwz(pierLen + 2.6f, 8.6f), pierRot + 0.45f)
        if (!isOuterLake) {
            addWoodenRowboat(mesh, lake.shorePointX(lake.pierAngle + 1.45f, 0.42f), wy, lake.shorePointZ(lake.pierAngle + 1.45f, 0.42f), pierRot - 1.1f)
            addWoodenRowboat(mesh, lake.shorePointX(lake.pierAngle - 2.15f, 0.52f), wy, lake.shorePointZ(lake.pierAngle - 2.15f, 0.52f), pierRot + 2.0f)
        }

        // 4. Lush Lakeside Cattail Reeds, Smooth Shoreline Boulders & Framing Trees
        val reedCount = if (isOuterLake) 20 else 54
        for (i in 0 until reedCount) {
            val ang = (i.toFloat() / reedCount) * TWO_PI + (rng.nextFloat() - 0.5f) * 0.06f
            val rimScale = 0.96f + rng.nextFloat() * 0.14f
            val rx = lake.shorePointX(ang, rimScale)
            val rz = lake.shorePointZ(ang, rimScale)
            if (hypot(rx - pierStartX, rz - pierStartZ) < 22f || hypot(rx - bhX, rz - bhZ) < 16f) continue
            val ry = terrainY(rx, rz)
            if (ry in (wy - 0.85f)..(wy + 2.2f)) {
                val h = 1.65f + rng.nextFloat() * 1.25f
                mesh.addGrassOrReedTuft(rx, ry, rz, 1.65f + rng.nextFloat() * 0.85f, h, rng.nextFloat() * TWO_PI, 0.76f, 0.92f, 0.62f)
                if (!isOuterLake && i % 3 == 0) {
                    mesh.addCylinder(MatId.TIMBER_DARK, rx, ry + h * 0.72f, rz, 0.10f, 0.10f, 0.48f, 6, 0.44f, 0.28f, 0.18f)
                }
            }
        }
        val boulderCount = if (isOuterLake) 6 else 16
        for (i in 0 until boulderCount) {
            val ang = (i.toFloat() / boulderCount) * TWO_PI + rng.nextFloat() * 0.16f
            val rx = lake.shorePointX(ang, 1.04f + rng.nextFloat() * 0.09f)
            val rz = lake.shorePointZ(ang, 1.04f + rng.nextFloat() * 0.09f)
            if (hypot(rx - pierStartX, rz - pierStartZ) < 24f || hypot(rx - bhX, rz - bhZ) < 18f) continue
            val ry = terrainY(rx, rz)
            if (ry > wy - 0.6f) {
                val bs = 1.45f + rng.nextFloat() * 1.85f
                mesh.addSculptedCrag(rx, ry - 0.5f, rz, bs * 1.36f, bs * 0.70f, bs * 1.08f, rng.nextFloat() * TWO_PI, seed++, 0.56f, 0.58f, 0.54f, sides = 4)
            }
        }
        val treeCount = if (isOuterLake) 12 else 20
        for (i in 0 until treeCount) {
            val ang = (i.toFloat() / treeCount) * TWO_PI + rng.nextFloat() * 0.14f
            val tx = lake.shorePointX(ang, 1.15f + rng.nextFloat() * 0.18f)
            val tz = lake.shorePointZ(ang, 1.15f + rng.nextFloat() * 0.18f)
            if (hypot(tx - pierStartX, tz - pierStartZ) < 28f || hypot(tx - bhX, tz - bhZ) < 22f) continue
            val ty = terrainY(tx, tz)
            if (ty < wy + 0.8f || ty > 145f) continue
            val sc = 1.45f + rng.nextFloat() * 1.00f
            val isHero = false
            val rot = rng.nextFloat() * TWO_PI
            when (forestBiomeStyleFor(tx, tz)) {
                ForestBiomeStyle.NORDIC -> {
                    val pal = CONIFER_PAL[rng.nextInt(CONIFER_PAL.size)]
                    forest.addConiferTree(tx, ty - 0.22f, tz, sc * 1.08f, rot, seed++, pal[0], pal[1], pal[2], detailed = isHero)
                    shadows.addShadow(tx, tz, 1.85f * sc, 1.45f)
                }
                ForestBiomeStyle.OASIS -> {
                    if (i % 3 != 0) {
                        forest.addOasisPalm(tx, ty - 0.22f, tz, sc * 1.12f, rot, seed++)
                        shadows.addShadow(tx, tz, 1.65f * sc, 1.45f)
                    } else {
                        forest.addSavannaAcacia(tx, ty - 0.22f, tz, sc * 1.06f, rot, seed++)
                        shadows.addShadow(tx, tz, 2.35f * sc, 1.32f)
                    }
                }
                ForestBiomeStyle.TROPICAL -> {
                    when (i % 4) {
                        0 -> {
                            forest.addAmazonKapokGiant(tx, ty - 0.28f, tz, sc * 1.16f, rot, seed++)
                            shadows.addShadow(tx, tz, 3.00f * sc, 1.30f)
                        }
                        1 -> {
                            forest.addAmazonStiltMangrove(tx, ty - 0.28f, tz, sc * 1.08f, rot, seed++)
                            shadows.addShadow(tx, tz, 2.25f * sc, 1.36f)
                        }
                        2 -> {
                            forest.addAmazonAcaiPalm(tx, ty - 0.22f, tz, sc * 1.12f, rot, seed++)
                            shadows.addShadow(tx, tz, 1.75f * sc, 1.44f)
                        }
                        else -> {
                            forest.addAmazonCanopyTree(tx, ty - 0.22f, tz, sc * 1.12f, rot, seed++, 0.70f, 1.04f, 0.64f)
                            shadows.addShadow(tx, tz, 2.50f * sc, 1.36f)
                        }
                    }
                }
                ForestBiomeStyle.CANYON -> {
                    if (i % 3 == 0) {
                        val pal = CONIFER_PAL[rng.nextInt(CONIFER_PAL.size)]
                        forest.addConiferTree(tx, ty - 0.22f, tz, sc, rot, seed++, pal[0] * 1.10f, pal[1] * 0.96f, pal[2] * 0.78f, detailed = isHero)
                        shadows.addShadow(tx, tz, 1.85f * sc, 1.45f)
                    } else {
                        val pal = OAK_PAL[rng.nextInt(OAK_PAL.size)]
                        forest.addOakTree(tx, ty - 0.22f, tz, sc, rot, seed++, pal[0] * 1.12f, pal[1] * 0.94f, pal[2] * 0.74f, detailed = isHero)
                        shadows.addShadow(tx, tz, 2.20f * sc, 1.38f)
                    }
                }
                ForestBiomeStyle.TEMPERATE -> {
                    if (i % 3 == 0) {
                        val pal = CONIFER_PAL[rng.nextInt(CONIFER_PAL.size)]
                        forest.addConiferTree(tx, ty - 0.22f, tz, sc, rot, seed++, pal[0], pal[1], pal[2], detailed = isHero)
                        shadows.addShadow(tx, tz, 1.85f * sc, 1.45f)
                    } else {
                        val pal = OAK_PAL[rng.nextInt(OAK_PAL.size)]
                        forest.addOakTree(tx, ty - 0.22f, tz, sc, rot, seed++, pal[0], pal[1], pal[2], detailed = isHero)
                        shadows.addShadow(tx, tz, 2.25f * sc, 1.38f)
                    }
                }
            }
        }
    }

    // =========================================================================
    // HIGH-PRECISION TERRAIN-CONFORMING INLAND FRESHWATER MESH
    // 1. Inner Emerald Lake (standalone peaceful lake; inner valley river filled in)
    // 2. 4 Grand Winding Cardinal Rivers flowing from Central Mountain into the Ocean
    // 3. 6 Scenic Expanded Emerald Lakes across Aurelia!
    // =========================================================================
    private fun buildInlandFreshwaterMesh(
        includeAurelia: Boolean = true,
        includeOuter: Boolean = true
    ): FloatArray {
        val minX = WorldGeography.LAKE_X - WorldGeography.LAKE_RX * 1.32f
        val maxX = WorldGeography.LAKE_X + WorldGeography.LAKE_RX * 1.32f
        val minZ = WorldGeography.LAKE_Z - WorldGeography.LAKE_RZ * 1.32f
        val maxZ = WorldGeography.LAKE_Z + WorldGeography.LAKE_RZ * 1.32f
        val step = 3.2f
        val cols = ((maxX - minX) / step).toInt()
        val rows = ((maxZ - minZ) / step).toInt()

        var out = FloatArray(16384 * 5)
        var pos = 0
        fun ensure(add: Int) {
            if (pos + add > out.size) {
                var next = out.size * 2
                while (next < pos + add) next *= 2
                out = out.copyOf(next)
            }
        }

        fun vertexData(x: Float, z: Float): FloatArray {
            val wy = WorldGeography.lakeWaterY
            val h = terrainY(x, z)
            val depth = max(0f, wy - h)
            val depthNorm = (depth / 3.8f).coerceIn(0.008f, 1.0f)
            return floatArrayOf(wy, h, -depthNorm, 0f)
        }

        fun emitVert(x: Float, wy: Float, z: Float, u: Float, v: Float) {
            out[pos++] = x; out[pos++] = wy; out[pos++] = z
            out[pos++] = u; out[pos++] = v
        }

        // 1. INNER EMERALD LAKE (standalone meadow lake; inner valley river removed)
        if (includeAurelia && WorldGeography.hasLockedCentralVillage) {
            for (iz in 0 until rows) {
                val z0 = minZ + iz * step
                val z1 = z0 + step
                val zMid = (z0 + z1) * 0.5f
                for (ix in 0 until cols) {
                    val x0 = minX + ix * step
                    val x1 = x0 + step
                    val xMid = (x0 + x1) * 0.5f
                    if (WorldGeography.emeraldLakeNormDist(xMid, zMid) >= 1.14f) continue

                    val v00 = vertexData(x0, z0)
                    val v10 = vertexData(x1, z0)
                    val v01 = vertexData(x0, z1)
                    val v11 = vertexData(x1, z1)
                    if (v00[1] > v00[0] + 0.22f && v10[1] > v10[0] + 0.22f &&
                        v01[1] > v01[0] + 0.22f && v11[1] > v11[0] + 0.22f
                    ) continue

                    ensure(30)
                    emitVert(x0, v00[0], z0, v00[2], v00[3])
                    emitVert(x0, v01[0], z1, v01[2], v01[3])
                    emitVert(x1, v11[0], z1, v11[2], v11[3])
                    emitVert(x0, v00[0], z0, v00[2], v00[3])
                    emitVert(x1, v11[0], z1, v11[2], v11[3])
                    emitVert(x1, v10[0], z0, v10[2], v10[3])
                }
            }
        }

        // 2. GRAND WINDING RIVERS (Aurelia 4 + Outer Continents 8)
        fun smooth01(x: Float): Float {
            val t = x.coerceIn(0f, 1f)
            return t * t * (3f - 2f * t)
        }
        for (river in WorldGeography.expandedRivers) {
            val isOuterRiver = !isAureliaCoord(river.pointXAt(0.5f), river.pointZAt(0.5f))
            if (!isOuterRiver && !includeAurelia) continue
            if (isOuterRiver && !includeOuter) continue
            val isHighDetailOuterRiver = WorldGeography.isCentralSeaMode || WorldGeography.isDonutContinentMode
            val alongSteps = when {
                !isOuterRiver -> 240
                isHighDetailOuterRiver -> 240
                else -> 160
            }
            val acrossSteps = if (isOuterRiver) 8 else 12
            val stride = acrossSteps + 1
            val totalPts = (alongSteps + 1) * stride
            val gridX = FloatArray(totalPts)
            val gridZ = FloatArray(totalPts)
            val gridWy = FloatArray(totalPts)
            val gridU = FloatArray(totalPts)
            val gridV = FloatArray(totalPts)
            val gridMask = FloatArray(totalPts)

            val oceanY = -0.85f
            val centerX = FloatArray(alongSteps + 1)
            val centerZ = FloatArray(alongSteps + 1)
            val normX = FloatArray(alongSteps + 1)
            val normZ = FloatArray(alongSteps + 1)
            for (ia in 0..alongSteps) {
                val t = ia.toFloat() / alongSteps
                centerX[ia] = river.pointXAt(t)
                centerZ[ia] = river.pointZAt(t)
            }
            for (ia in 0..alongSteps) {
                val i0 = (ia - 3).coerceAtLeast(0)
                val i1 = (ia + 3).coerceAtMost(alongSteps)
                val tx = centerX[i1] - centerX[i0]
                val tz = centerZ[i1] - centerZ[i0]
                val len = max(1e-3f, hypot(tx, tz))
                normX[ia] = -tz / len
                normZ[ia] = tx / len
            }

            for (ia in 0..alongSteps) {
                val t = ia.toFloat() / alongSteps
                val cx = centerX[ia]
                val cz = centerZ[ia]
                val nx = normX[ia]
                val nz = normZ[ia]
                // Estimate local signed bend curvature so inner-bend vertices can NEVER fold/self-intersect!
                val iPrev = (ia - 2).coerceAtLeast(0)
                val iNext = (ia + 2).coerceAtMost(alongSteps)
                val ds = max(1f, hypot(centerX[iNext] - centerX[iPrev], centerZ[iNext] - centerZ[iPrev]))
                val dnx = normX[iNext] - normX[iPrev]
                val dnz = normZ[iNext] - normZ[iPrev]
                val tDirX = (centerX[iNext] - centerX[iPrev]) / ds
                val tDirZ = (centerZ[iNext] - centerZ[iPrev]) / ds
                // Signed curvature kappa: positive means +normal side is on the inside of the bend
                val kappa = -(dnx * tDirX + dnz * tDirZ) / ds
                val rawWyBase = river.waterYAtT(t)
                val wyBase = if (rawWyBase.isFinite()) rawWyBase else oceanY
                val effW = river.effectiveHalfWidthAt(t)
                val halfSpan = effW * 1.12f
                val maxPosSpan = if (kappa.isFinite() && kappa > 1e-4f) min(halfSpan, 0.78f / kappa) else halfSpan
                val maxNegSpan = if (kappa.isFinite() && kappa < -1e-4f) min(halfSpan, 0.78f / (-kappa)) else halfSpan
                val flowVal = 1.0f - 0.12f * smooth01((t - 0.25f) / 0.55f)
                val rowOff = ia * stride
                for (ib in 0..acrossSteps) {
                    val s = (ib.toFloat() / acrossSteps) * 2f - 1f
                    val absS = abs(s)
                    val s2 = s * s
                    val sideSpan = if (s >= 0f) maxPosSpan else maxNegSpan
                    val px = cx + nx * (s * sideSpan)
                    val pz = cz + nz * (s * sideSpan)
                    // Cached exact GPU terrain triangle height (eliminates ~60k redundant sampleTerrain calls!)
                    val rawH = WorldGeography.renderedTerrainY(px, pz)
                    val h = if (rawH.isFinite()) rawH else oceanY
                    val ptMask = WorldGeography.continentMask(px, pz)
                    // Keep water surface silky-flat at wyBase, with a bounded gentle safety lift so water never
                    // tears on coarse outer terrain while NEVER creating vertical spikes up hillsides!
                    val coreLiftMask = 1f - smooth01((absS - 0.76f) / 0.24f)
                    val maxSafeLift = if (isOuterRiver) 1.35f else 2.20f
                    val safeCoreY = min(wyBase + maxSafeLift, max(wyBase, h + 0.42f))
                    val liftedWy = wyBase + (safeCoreY - wyBase) * coreLiftMask
                    // Smoothly descend to exact ocean surface height (y = -0.85f) BEFORE reaching the coastline!
                    val mouthHeightBlend = smooth01((ptMask - 0.02f) / 0.14f)
                    val blendedWy = oceanY + (liftedWy - oceanY) * mouthHeightBlend
                    val oceanMouthFade = smooth01((ptMask - 0.025f) / 0.135f)
                    val finalWy = max(if (blendedWy.isFinite()) blendedWy else oceanY, oceanY + 0.02f)
                    val realDepth = max(0f, finalWy - h)
                    // Smooth rounded spring cove at t = 0..0.04 + silky Catmull-Rom spline bank feathering + seamless ocean fade!
                    val springCap = smooth01(t / 0.042f + (1f - s2) * 0.32f - 0.16f)
                    val tipFade = smooth01(t / 0.022f) * springCap
                    val edgeFade = 1f - smooth01((absS - 0.74f) / 0.26f)
                    val splineDepth = (1f - smooth01((absS - 0.56f) / 0.44f)) * 4.4f
                    val dryBankFade = smooth01((realDepth + 0.35f) / 0.90f)
                    val visualDepth = max(realDepth * 0.34f + splineDepth * 0.66f, splineDepth * 0.78f * dryBankFade)
                    val depthNorm = ((visualDepth / 4.4f).coerceIn(0f, 1f)) * edgeFade * tipFade * oceanMouthFade
                    val idx = rowOff + ib
                    gridX[idx] = px
                    gridZ[idx] = pz
                    gridWy[idx] = finalWy
                    // Negative vUv.x triggers isInlandFresh in OCEAN_FS; -0.0002f yields alpha = 0.0 seamlessly!
                    gridU[idx] = -max(0.0002f, depthNorm)
                    gridV[idx] = flowVal
                    gridMask[idx] = ptMask
                }
            }

            for (ia in 0 until alongSteps) {
                for (ib in 0 until acrossSteps) {
                    val i00 = ia * stride + ib
                    val i10 = (ia + 1) * stride + ib
                    val i01 = ia * stride + (ib + 1)
                    val i11 = (ia + 1) * stride + (ib + 1)
                    // Never emit inland freshwater quads reaching out over open ocean (prevents protruding shore ribbons!)
                    val minMask = minOf(gridMask[i00], gridMask[i10], gridMask[i01], gridMask[i11])
                    if (minMask < -0.005f) continue
                    // Skip fully invisible outer edge quads
                    if (gridU[i00] > -0.004f && gridU[i10] > -0.004f &&
                        gridU[i01] > -0.004f && gridU[i11] > -0.004f
                    ) continue

                    ensure(30)
                    emitVert(gridX[i00], gridWy[i00], gridZ[i00], gridU[i00], gridV[i00])
                    emitVert(gridX[i01], gridWy[i01], gridZ[i01], gridU[i01], gridV[i01])
                    emitVert(gridX[i11], gridWy[i11], gridZ[i11], gridU[i11], gridV[i11])
                    emitVert(gridX[i00], gridWy[i00], gridZ[i00], gridU[i00], gridV[i00])
                    emitVert(gridX[i11], gridWy[i11], gridZ[i11], gridU[i11], gridV[i11])
                    emitVert(gridX[i10], gridWy[i10], gridZ[i10], gridU[i10], gridV[i10])
                }
            }
        }

        // 3. 6 SCENIC EXPANDED EMERALD LAKES (Calm turquoise-emerald freshwater basins, v = 0.0f)
        for (lake in WorldGeography.expandedLakes) {
            val isOuterLake = !isAureliaCoord(lake.x, lake.z)
            if (!isOuterLake && !includeAurelia) continue
            if (isOuterLake && !includeOuter) continue
            val maxR = max(lake.rx, lake.rz)
            val lakeStep = max(if (isOuterLake) 13f else 9f, maxR / 28f)
            val wy = lake.waterY
            val pad = maxR * 1.32f
            val lMinX = lake.x - pad
            val lMaxX = lake.x + pad
            val lMinZ = lake.z - pad
            val lMaxZ = lake.z + pad
            val lCols = max(1, ((lMaxX - lMinX) / lakeStep).toInt())
            val lRows = max(1, ((lMaxZ - lMinZ) / lakeStep).toInt())
            val stride = lCols + 1
            val hGrid = FloatArray((lRows + 1) * stride)
            val uGrid = FloatArray((lRows + 1) * stride)
            for (iz in 0..lRows) {
                val pz = lMinZ + iz * lakeStep
                val rOff = iz * stride
                for (ix in 0..lCols) {
                    val px = lMinX + ix * lakeStep
                    val h = terrainY(px, pz)
                    val depth = max(0f, wy - h)
                    hGrid[rOff + ix] = h
                    uGrid[rOff + ix] = -((depth / 5.5f).coerceIn(0.008f, 1.0f))
                }
            }
            for (iz in 0 until lRows) {
                val z0 = lMinZ + iz * lakeStep
                val z1 = z0 + lakeStep
                val zMid = (z0 + z1) * 0.5f
                for (ix in 0 until lCols) {
                    val x0 = lMinX + ix * lakeStep
                    val x1 = x0 + lakeStep
                    val xMid = (x0 + x1) * 0.5f
                    if (lake.normDist(xMid, zMid) > 1.15f) continue
                    val i00 = iz * stride + ix
                    val i10 = i00 + 1
                    val i01 = (iz + 1) * stride + ix
                    val i11 = i01 + 1
                    if (hGrid[i00] > wy + 0.45f && hGrid[i10] > wy + 0.45f &&
                        hGrid[i01] > wy + 0.45f && hGrid[i11] > wy + 0.45f
                    ) continue

                    ensure(30)
                    emitVert(x0, wy, z0, uGrid[i00], 0f)
                    emitVert(x0, wy, z1, uGrid[i01], 0f)
                    emitVert(x1, wy, z1, uGrid[i11], 0f)
                    emitVert(x0, wy, z0, uGrid[i00], 0f)
                    emitVert(x1, wy, z1, uGrid[i11], 0f)
                    emitVert(x1, wy, z0, uGrid[i10], 0f)
                }
            }
        }
        return out.copyOf(pos)
    }
}
