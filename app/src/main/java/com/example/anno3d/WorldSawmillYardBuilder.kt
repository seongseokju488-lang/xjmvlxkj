package com.example.anno3d

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Shared procedural mesh builder and ultra-detailed yard machinery, 20-paddle spinning oak waterwheel,
 * and photorealistic sawyer/lumberjack unit meshes for the Anno 1800 Water-Powered Sawmill ("아노 제재소").
 */
internal object WorldSawmillYardBuilder {

    const val VERTEX_FLOATS = 11
    const val TWO_PI = (PI * 2.0).toFloat()
    private const val MAX_VERTS_PER_CHUNK = 24000

    fun lin(c: Float): Float = c.coerceIn(0f, 1f).pow(2.2f)

    class SawmillMeshBuilder(
        private val ox: Float,
        private val oz: Float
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
                cr: Float, cg: Float, cb: Float
            ): Int {
                ensure(1, 0)
                val idx = vertCount++
                val o = idx * VERTEX_FLOATS
                verts[o] = px; verts[o + 1] = py; verts[o + 2] = pz
                verts[o + 3] = nx; verts[o + 4] = ny; verts[o + 5] = nz
                verts[o + 6] = u; verts[o + 7] = v
                verts[o + 8] = cr; verts[o + 9] = cg; verts[o + 10] = cb
                if (px < minX) minX = px; if (px > maxX) maxX = px
                if (py < minY) minY = py; if (py > maxY) maxY = py
                if (pz < minZ) minZ = pz; if (pz > maxZ) maxZ = pz
                return idx
            }

            fun pushTri(a: Int, b: Int, c: Int) {
                ensure(0, 3)
                indices[idxCount++] = a.toShort()
                indices[idxCount++] = b.toShort()
                indices[idxCount++] = c.toShort()
            }
        }

        private val buckets = ArrayList<Bucket>(20)
        private val finishedChunks = ArrayList<WorldMatChunk>(28)
        private var shadowArr = FloatArray(1024 * 3)
        private var shadowSize = 0
        private var waterArr = FloatArray(128 * 5)
        private var waterSize = 0

        fun gy(lx: Float, lz: Float): Float = WorldSawmillBuilder.renderedTerrainY(ox + lx, oz + lz)

        private fun bucket(mat: MatId, custom: CustomWorldMat = CustomWorldMat.NONE, addV: Int = 64): Bucket {
            var b = buckets.firstOrNull { it.mat == mat && it.custom == custom }
            if (b == null) {
                b = Bucket(mat, custom)
                buckets.add(b)
            }
            if (b.vertCount + addV >= MAX_VERTS_PER_CHUNK && b.idxCount > 0) {
                finishedChunks.add(toChunk(b))
                b.vertCount = 0; b.idxCount = 0
                b.minX = Float.POSITIVE_INFINITY; b.maxX = Float.NEGATIVE_INFINITY
                b.minY = Float.POSITIVE_INFINITY; b.maxY = Float.NEGATIVE_INFINITY
                b.minZ = Float.POSITIVE_INFINITY; b.maxZ = Float.NEGATIVE_INFINITY
            }
            return b
        }

        private fun toChunk(b: Bucket): WorldMatChunk {
            val cx = (b.minX + b.maxX) * 0.5f
            val cy = (b.minY + b.maxY) * 0.5f
            val cz = (b.minZ + b.maxZ) * 0.5f
            val dx = (b.maxX - b.minX) * 0.5f
            val dy = (b.maxY - b.minY) * 0.5f
            val dz = (b.maxZ - b.minZ) * 0.5f
            return WorldMatChunk(
                mat = b.mat,
                verts = b.verts.copyOf(b.vertCount * VERTEX_FLOATS),
                indices = b.indices.copyOf(b.idxCount),
                cx = cx, cy = cy, cz = cz,
                radius = sqrt(dx * dx + dy * dy + dz * dz) + 2f,
                customMat = b.custom
            )
        }

        fun addTri(
            mat: MatId,
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            x2: Float, y2: Float, z2: Float,
            u0: Float, v0: Float, u1: Float, v1: Float, u2: Float, v2: Float,
            r: Float = 1f, g: Float = 1f, b: Float = 1f,
            custom: CustomWorldMat = CustomWorldMat.NONE
        ) {
            val ux = x1 - x0; val uy = y1 - y0; val uz = z1 - z0
            val vx = x2 - x0; val vy = y2 - y0; val vz = z2 - z0
            var nx = uy * vz - uz * vy
            var ny = uz * vx - ux * vz
            var nz = ux * vy - uy * vx
            val len = sqrt(nx * nx + ny * ny + nz * nz)
            if (len < 1e-6f) return
            nx /= len; ny /= len; nz /= len
            val lr = lin(r); val lg = lin(g); val lb = lin(b)
            val bk = bucket(mat, custom, 3)
            val i0 = bk.pushVert(ox + x0, y0, oz + z0, nx, ny, nz, u0, v0, lr, lg, lb)
            val i1 = bk.pushVert(ox + x1, y1, oz + z1, nx, ny, nz, u1, v1, lr, lg, lb)
            val i2 = bk.pushVert(ox + x2, y2, oz + z2, nx, ny, nz, u2, v2, lr, lg, lb)
            bk.pushTri(i0, i1, i2)
        }

        fun addQuad(
            mat: MatId,
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            x2: Float, y2: Float, z2: Float,
            x3: Float, y3: Float, z3: Float,
            u0: Float = 0f, v0: Float = 0f, u1: Float = 1f, v1: Float = 1f,
            r: Float = 1f, g: Float = 1f, b: Float = 1f,
            custom: CustomWorldMat = CustomWorldMat.NONE
        ) {
            val ux = x1 - x0; val uy = y1 - y0; val uz = z1 - z0
            val vx = x2 - x0; val vy = y2 - y0; val vz = z2 - z0
            var nx = uy * vz - uz * vy
            var ny = uz * vx - ux * vz
            var nz = ux * vy - uy * vx
            val len = sqrt(nx * nx + ny * ny + nz * nz)
            if (len < 1e-6f) return
            nx /= len; ny /= len; nz /= len
            val lr = lin(r); val lg = lin(g); val lb = lin(b)
            val bk = bucket(mat, custom, 4)
            val i0 = bk.pushVert(ox + x0, y0, oz + z0, nx, ny, nz, u0, v0, lr, lg, lb)
            val i1 = bk.pushVert(ox + x1, y1, oz + z1, nx, ny, nz, u1, v0, lr, lg, lb)
            val i2 = bk.pushVert(ox + x2, y2, oz + z2, nx, ny, nz, u1, v1, lr, lg, lb)
            val i3 = bk.pushVert(ox + x3, y3, oz + z3, nx, ny, nz, u0, v1, lr, lg, lb)
            bk.pushTri(i0, i1, i2); bk.pushTri(i0, i2, i3)
        }

        fun addGradientQuad(
            mat: MatId,
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            x2: Float, y2: Float, z2: Float,
            x3: Float, y3: Float, z3: Float,
            rBot: Float, gBot: Float, bBot: Float,
            rTop: Float, gTop: Float, bTop: Float,
            custom: CustomWorldMat = CustomWorldMat.NONE
        ) {
            val ux = x1 - x0; val uy = y1 - y0; val uz = z1 - z0
            val vx = x2 - x0; val vy = y2 - y0; val vz = z2 - z0
            var nx = uy * vz - uz * vy
            var ny = uz * vx - ux * vz
            var nz = ux * vy - uy * vx
            val len = sqrt(nx * nx + ny * ny + nz * nz)
            if (len < 1e-6f) return
            nx /= len; ny /= len; nz /= len
            val rb = lin(rBot); val gb = lin(gBot); val bb = lin(bBot)
            val rt = lin(rTop); val gt = lin(gTop); val bt = lin(bTop)
            val bk = bucket(mat, custom, 4)
            val i0 = bk.pushVert(ox + x0, y0, oz + z0, nx, ny, nz, 0f, 0f, rb, gb, bb)
            val i1 = bk.pushVert(ox + x1, y1, oz + z1, nx, ny, nz, 1f, 0f, rb, gb, bb)
            val i2 = bk.pushVert(ox + x2, y2, oz + z2, nx, ny, nz, 1f, 1f, rt, gt, bt)
            val i3 = bk.pushVert(ox + x3, y3, oz + z3, nx, ny, nz, 0f, 1f, rt, gt, bt)
            bk.pushTri(i0, i1, i2); bk.pushTri(i0, i2, i3)
        }

        fun addBox(
            mat: MatId,
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            r: Float = 1f, g: Float = 1f, b: Float = 1f,
            uvScale: Float = 0.5f,
            custom: CustomWorldMat = CustomWorldMat.NONE,
            includeBottom: Boolean = false
        ) {
            val w = abs(x1 - x0); val h = abs(y1 - y0); val d = abs(z1 - z0)
            addQuad(mat, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 0f, 0f, w * uvScale, h * uvScale, r, g, b, custom)
            addQuad(mat, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 0f, 0f, w * uvScale, h * uvScale, r * 0.92f, g * 0.92f, b * 0.92f, custom)
            addQuad(mat, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, 0f, 0f, d * uvScale, h * uvScale, r * 0.95f, g * 0.95f, b * 0.95f, custom)
            addQuad(mat, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, 0f, 0f, d * uvScale, h * uvScale, r * 0.90f, g * 0.90f, b * 0.90f, custom)
            addQuad(mat, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, 0f, 0f, w * uvScale, d * uvScale, r * 1.04f, g * 1.04f, b * 1.04f, custom)
            if (includeBottom) {
                addQuad(mat, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, 0f, 0f, w * uvScale, d * uvScale, r * 0.78f, g * 0.78f, b * 0.78f, custom)
            }
        }

        fun addCylinder(
            mat: MatId,
            cx: Float, y0: Float, cz: Float,
            rBot: Float, rTop: Float, h: Float,
            segs: Int = 8,
            r: Float = 1f, g: Float = 1f, b: Float = 1f,
            custom: CustomWorldMat = CustomWorldMat.NONE,
            capTop: Boolean = true,
            capR: Float = r * 1.03f, capG: Float = g * 1.03f, capB: Float = b * 1.03f
        ) {
            val y1 = y0 + h
            for (i in 0 until segs) {
                val a0 = i.toFloat() / segs * TWO_PI
                val a1 = (i + 1).toFloat() / segs * TWO_PI
                val c0 = cos(a0); val s0 = sin(a0)
                val c1 = cos(a1); val s1 = sin(a1)
                addQuad(
                    mat,
                    cx + c0 * rBot, y0, cz + s0 * rBot,
                    cx + c1 * rBot, y0, cz + s1 * rBot,
                    cx + c1 * rTop, y1, cz + s1 * rTop,
                    cx + c0 * rTop, y1, cz + s0 * rTop,
                    i.toFloat() / segs * 2f, 0f, (i + 1).toFloat() / segs * 2f, h * 0.5f,
                    r, g, b, custom
                )
                if (capTop && rTop > 0.005f) {
                    addTri(
                        mat,
                        cx, y1, cz,
                        cx + c1 * rTop, y1, cz + s1 * rTop,
                        cx + c0 * rTop, y1, cz + s0 * rTop,
                        0.5f, 0.5f, 0.5f + c1 * 0.5f, 0.5f + s1 * 0.5f, 0.5f + c0 * 0.5f, 0.5f + s0 * 0.5f,
                        capR, capG, capB, custom
                    )
                }
            }
        }

        fun addBeam(
            mat: MatId,
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            rad0: Float, rad1: Float = rad0,
            segs: Int = 6,
            r: Float = 1f, g: Float = 1f, b: Float = 1f,
            custom: CustomWorldMat = CustomWorldMat.NONE,
            capEnds: Boolean = false
        ) {
            val dx = x1 - x0; val dy = y1 - y0; val dz = z1 - z0
            val len = sqrt(dx * dx + dy * dy + dz * dz)
            if (len < 1e-4f) return
            val fx = dx / len; val fy = dy / len; val fz = dz / len
            var ux = 0f; var uy = 1f; var uz = 0f
            if (abs(fy) > 0.92f) { ux = 1f; uy = 0f; uz = 0f }
            var rx = fy * uz - fz * uy; var ry = fz * ux - fx * uz; var rz = fx * uy - fy * ux
            val rl = sqrt(rx * rx + ry * ry + rz * rz)
            if (rl < 1e-5f) return
            rx /= rl; ry /= rl; rz /= rl
            val bx = ry * fz - rz * fy; val by = rz * fx - rx * fz; val bz = rx * fy - ry * fx

            for (i in 0 until segs) {
                val a0 = i.toFloat() / segs * TWO_PI
                val a1 = (i + 1).toFloat() / segs * TWO_PI
                val c0 = cos(a0); val s0 = sin(a0)
                val c1 = cos(a1); val s1 = sin(a1)
                val nx0 = rx * c0 + bx * s0; val ny0 = ry * c0 + by * s0; val nz0 = rz * c0 + bz * s0
                val nx1 = rx * c1 + bx * s1; val ny1 = ry * c1 + by * s1; val nz1 = rz * c1 + bz * s1
                addQuad(
                    mat,
                    x0 + nx0 * rad0, y0 + ny0 * rad0, z0 + nz0 * rad0,
                    x0 + nx1 * rad0, y0 + ny1 * rad0, z0 + nz1 * rad0,
                    x1 + nx1 * rad1, y1 + ny1 * rad1, z1 + nz1 * rad1,
                    x1 + nx0 * rad1, y1 + ny0 * rad1, z1 + nz0 * rad1,
                    0f, 0f, 1f, len * 0.5f,
                    r, g, b, custom
                )
                if (capEnds) {
                    // Fresh pale-golden heartwood cut end-grain with darker inner ring
                    addTri(mat, x1, y1, z1, x1 + nx0 * rad1, y1 + ny0 * rad1, z1 + nz0 * rad1, x1 + nx1 * rad1, y1 + ny1 * rad1, z1 + nz1 * rad1, 0.5f, 0.5f, 1f, 0.5f, 0.5f, 1f, 0.96f, 0.85f, 0.62f, custom)
                    addTri(mat, x0, y0, z0, x0 + nx1 * rad0, y0 + ny1 * rad0, z0 + nz1 * rad0, x0 + nx0 * rad0, y0 + ny0 * rad0, z0 + nz0 * rad0, 0.5f, 0.5f, 1f, 0.5f, 0.5f, 1f, 0.94f, 0.82f, 0.59f, custom)
                }
            }
        }

        fun addSphere(
            mat: MatId,
            cx: Float, cy: Float, cz: Float,
            rx: Float, ry: Float, rz: Float,
            stacks: Int = 5, slices: Int = 8,
            r: Float = 1f, g: Float = 1f, b: Float = 1f,
            custom: CustomWorldMat = CustomWorldMat.NONE
        ) {
            for (st in 0 until stacks) {
                val p0 = -PI.toFloat() * 0.5f + PI.toFloat() * st / stacks
                val p1 = -PI.toFloat() * 0.5f + PI.toFloat() * (st + 1) / stacks
                val cp0 = cos(p0); val sp0 = sin(p0)
                val cp1 = cos(p1); val sp1 = sin(p1)
                for (sl in 0 until slices) {
                    val t0 = TWO_PI * sl / slices
                    val t1 = TWO_PI * (sl + 1) / slices
                    val ct0 = cos(t0); val st0 = sin(t0)
                    val ct1 = cos(t1); val st1 = sin(t1)
                    val sh = 0.84f + 0.16f * (sp0 * 0.5f + 0.5f)
                    addQuad(
                        mat,
                        cx + rx * cp0 * ct0, cy + ry * sp0, cz + rz * cp0 * st0,
                        cx + rx * cp0 * ct1, cy + ry * sp0, cz + rz * cp0 * st1,
                        cx + rx * cp1 * ct1, cy + ry * sp1, cz + rz * cp1 * st1,
                        cx + rx * cp1 * ct0, cy + ry * sp1, cz + rz * cp1 * st0,
                        sl.toFloat() / slices, st.toFloat() / stacks,
                        (sl + 1).toFloat() / slices, (st + 1).toFloat() / stacks,
                        r * sh, g * sh, b * sh, custom
                    )
                }
            }
        }

        fun addTerrainPatch(
            mat: MatId, custom: CustomWorldMat,
            x0: Float, z0: Float, x1: Float, z1: Float,
            nx: Int, nz: Int, yLift: Float,
            uvScale: Float = 0.25f,
            r: Float = 1f, g: Float = 1f, b: Float = 1f
        ) {
            val dx = (x1 - x0) / nx
            val dz = (z1 - z0) / nz
            for (iz in 0 until nz) {
                val za = z0 + iz * dz; val zb = za + dz
                for (ix in 0 until nx) {
                    val xa = x0 + ix * dx; val xb = xa + dx
                    val y00 = gy(xa, za) + yLift
                    val y10 = gy(xb, za) + yLift
                    val y11 = gy(xb, zb) + yLift
                    val y01 = gy(xa, zb) + yLift
                    addQuad(
                        mat,
                        xa, y01, zb,
                        xb, y11, zb,
                        xb, y10, za,
                        xa, y00, za,
                        xa * uvScale, zb * uvScale, xb * uvScale, za * uvScale,
                        r, g, b, custom
                    )
                }
            }
        }

        fun addWaterRect(
            x0: Float, z0: Float, x1: Float, z1: Float, wy: Float,
            depth: Float = 0.88f, flow: Float = 0.45f,
            subX: Int = 4, subZ: Int = 6
        ) {
            val sx = max(1, subX)
            val sz = max(1, subZ)
            val need = waterSize + sx * sz * 30
            if (need > waterArr.size) waterArr = waterArr.copyOf(max(waterArr.size * 2, need))
            val dUv = -depth.coerceIn(0.18f, 0.96f)
            val fUv = flow.coerceIn(0.05f, 0.95f)
            fun push(px: Float, pz: Float) {
                waterArr[waterSize++] = ox + px
                waterArr[waterSize++] = wy
                waterArr[waterSize++] = oz + pz
                waterArr[waterSize++] = dUv
                waterArr[waterSize++] = fUv
            }
            val dx = (x1 - x0) / sx
            val dz = (z1 - z0) / sz
            for (iz in 0 until sz) {
                val za = z0 + iz * dz; val zb = za + dz
                for (ix in 0 until sx) {
                    val xa = x0 + ix * dx; val xb = xa + dx
                    push(xa, zb); push(xb, zb); push(xb, za)
                    push(xa, zb); push(xb, za); push(xa, za)
                }
            }
        }

        /** Photorealistic 6-pane European casement window on a North/South facade (Z-normal). */
        fun addCasementWindowZ(
            wx: Float, wyBot: Float, wzWall: Float,
            w: Float, h: Float,
            facingSouth: Boolean,
            withShutters: Boolean = true,
            withFlowerBox: Boolean = false
        ) {
            val dir = if (facingSouth) 1f else -1f
            val hw = w * 0.5f
            val wyTop = wyBot + h
            // Molded limestone sill + twin stone corbels + stone lintel & keystone
            addBox(MatId.STONE_LIGHT, wx - hw - 0.14f, wyBot - 0.13f, wzWall - 0.04f, wx + hw + 0.14f, wyBot + 0.03f, wzWall + dir * 0.22f, 0.88f, 0.86f, 0.80f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
            for (sx in floatArrayOf(-hw + 0.12f, hw - 0.12f)) {
                addBox(MatId.STONE_LIGHT, wx + sx - 0.08f, wyBot - 0.28f, wzWall, wx + sx + 0.08f, wyBot - 0.12f, wzWall + dir * 0.16f, 0.84f, 0.82f, 0.76f, 0.6f, CustomWorldMat.PALACE_LIMESTONE)
            }
            addBox(MatId.STONE_LIGHT, wx - hw - 0.14f, wyTop + 0.02f, wzWall - 0.04f, wx + hw + 0.14f, wyTop + 0.19f, wzWall + dir * 0.18f, 0.88f, 0.86f, 0.80f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
            addBox(MatId.STONE_LIGHT, wx - 0.13f, wyTop - 0.02f, wzWall - 0.04f, wx + 0.13f, wyTop + 0.24f, wzWall + dir * 0.22f, 0.93f, 0.91f, 0.85f, 0.6f, CustomWorldMat.PALACE_LIMESTONE)
            // Dark oak outer surround frame
            addBox(MatId.TIMBER_DARK, wx - hw - 0.07f, wyBot, wzWall - 0.02f, wx + hw + 0.07f, wyTop + 0.05f, wzWall + dir * 0.12f, 0.64f, 0.50f, 0.36f)
            // Sky-reflective gradient glass pane (deep slate-navy base -> sky-blue upper reflection)
            val gz = wzWall + dir * 0.13f
            if (facingSouth) {
                addGradientQuad(MatId.CANVAS_COLOR, wx - hw + 0.05f, wyBot + 0.05f, gz, wx + hw - 0.05f, wyBot + 0.05f, gz, wx + hw - 0.05f, wyTop - 0.04f, gz, wx - hw + 0.05f, wyTop - 0.04f, gz, 0.22f, 0.32f, 0.44f, 0.62f, 0.78f, 0.92f)
                // Sunlit diagonal glass reflection & parted warm cream interior curtains
                addQuad(MatId.CANVAS_COLOR, wx - hw + 0.10f, wyBot + h * 0.42f, gz + 0.006f, wx - hw + 0.36f, wyBot + h * 0.42f, gz + 0.006f, wx + hw - 0.18f, wyTop - 0.08f, gz + 0.006f, wx + hw - 0.44f, wyTop - 0.08f, gz + 0.006f, 0f, 0f, 1f, 1f, 0.88f, 0.94f, 1.00f)
                addQuad(MatId.CANVAS_COLOR, wx - hw + 0.05f, wyBot + 0.06f, gz + 0.004f, wx - hw + 0.20f, wyBot + 0.06f, gz + 0.004f, wx - hw + 0.26f, wyTop - 0.05f, gz + 0.004f, wx - hw + 0.05f, wyTop - 0.05f, gz + 0.004f, 0f, 0f, 1f, 1f, 0.94f, 0.88f, 0.74f)
                addQuad(MatId.CANVAS_COLOR, wx + hw - 0.20f, wyBot + 0.06f, gz + 0.004f, wx + hw - 0.05f, wyBot + 0.06f, gz + 0.004f, wx + hw - 0.05f, wyTop - 0.05f, gz + 0.004f, wx + hw - 0.26f, wyTop - 0.05f, gz + 0.004f, 0f, 0f, 1f, 1f, 0.94f, 0.88f, 0.74f)
            } else {
                addGradientQuad(MatId.CANVAS_COLOR, wx + hw - 0.05f, wyBot + 0.05f, gz, wx - hw + 0.05f, wyBot + 0.05f, gz, wx - hw + 0.05f, wyTop - 0.04f, gz, wx + hw - 0.05f, wyTop - 0.04f, gz, 0.20f, 0.30f, 0.42f, 0.56f, 0.72f, 0.86f)
            }
            // Crisp white-painted 6-pane wooden sash muntins (center vertical + 2 horizontal bars)
            val mz0 = if (facingSouth) gz else gz - 0.04f
            val mz1 = if (facingSouth) gz + 0.04f else gz
            addBox(MatId.WALL_CREAM, wx - 0.032f, wyBot + 0.04f, mz0, wx + 0.032f, wyTop - 0.02f, mz1, 0.96f, 0.94f, 0.88f)
            for (f in floatArrayOf(0.36f, 0.68f)) {
                addBox(MatId.WALL_CREAM, wx - hw + 0.03f, wyBot + h * f - 0.026f, mz0, wx + hw - 0.03f, wyBot + h * f + 0.026f, mz1, 0.96f, 0.94f, 0.88f)
            }
            // Slatted alpine pine-green louvered shutters with forged-iron strap hinges
            if (withShutters) {
                for (s in floatArrayOf(-1f, 1f)) {
                    val sx0 = if (s < 0f) wx - hw - 0.44f else wx + hw + 0.04f
                    val sx1 = sx0 + 0.40f
                    val szA = if (facingSouth) wzWall + 0.04f else wzWall - 0.14f
                    val szB = if (facingSouth) wzWall + 0.14f else wzWall - 0.04f
                    addBox(MatId.FOLIAGE, sx0, wyBot + 0.03f, szA, sx1, wyTop - 0.01f, szB, 0.32f, 0.52f, 0.36f)
                    for (hy in floatArrayOf(wyBot + 0.22f, wyTop - 0.26f)) {
                        addBox(MatId.CANVAS_COLOR, sx0 + 0.03f, hy, szA - 0.01f, sx1 - 0.03f, hy + 0.055f, szB + 0.01f, 0.22f, 0.24f, 0.28f, 1f, CustomWorldMat.SMELTER_IRON)
                    }
                }
            }
            // Terracotta sill planter box with lush foliage & scarlet-gold geranium blossoms
            if (withFlowerBox && facingSouth) {
                addBox(MatId.ROOF_TERRACOTTA, wx - hw + 0.06f, wyBot - 0.12f, wzWall + 0.10f, wx + hw - 0.06f, wyBot + 0.10f, wzWall + 0.34f, 0.84f, 0.48f, 0.34f)
                for (fi in 0..4) {
                    val fx = wx - hw + 0.20f + fi * ((w - 0.40f) / 4f)
                    addSphere(MatId.FOLIAGE, fx, wyBot + 0.16f, wzWall + 0.23f, 0.15f, 0.12f, 0.14f, 3, 5, 0.36f, 0.62f, 0.32f)
                    val isRed = fi % 2 == 0
                    addSphere(MatId.CANVAS_COLOR, fx + 0.02f, wyBot + 0.24f, wzWall + 0.25f, 0.075f, 0.065f, 0.075f, 3, 5, if (isRed) 0.94f else 0.98f, if (isRed) 0.28f else 0.78f, if (isRed) 0.26f else 0.24f)
                }
            }
        }

        /** Photorealistic 6-pane European casement window on an East/West facade (X-normal). */
        fun addCasementWindowX(
            wxWall: Float, wyBot: Float, wz: Float,
            w: Float, h: Float,
            facingEast: Boolean,
            withShutters: Boolean = true
        ) {
            val dir = if (facingEast) 1f else -1f
            val hw = w * 0.5f
            val wyTop = wyBot + h
            addBox(MatId.STONE_LIGHT, wxWall - 0.04f, wyBot - 0.13f, wz - hw - 0.14f, wxWall + dir * 0.22f, wyBot + 0.03f, wz + hw + 0.14f, 0.88f, 0.86f, 0.80f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
            addBox(MatId.STONE_LIGHT, wxWall - 0.04f, wyTop + 0.02f, wz - hw - 0.14f, wxWall + dir * 0.18f, wyTop + 0.19f, wz + hw + 0.14f, 0.88f, 0.86f, 0.80f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
            addBox(MatId.TIMBER_DARK, wxWall - 0.02f, wyBot, wz - hw - 0.07f, wxWall + dir * 0.12f, wyTop + 0.05f, wz + hw + 0.07f, 0.64f, 0.50f, 0.36f)
            val gx = wxWall + dir * 0.13f
            if (facingEast) {
                addGradientQuad(MatId.CANVAS_COLOR, gx, wyBot + 0.05f, wz + hw - 0.05f, gx, wyBot + 0.05f, wz - hw + 0.05f, gx, wyTop - 0.04f, wz - hw + 0.05f, gx, wyTop - 0.04f, wz + hw - 0.05f, 0.22f, 0.32f, 0.44f, 0.62f, 0.78f, 0.92f)
            } else {
                addGradientQuad(MatId.CANVAS_COLOR, gx, wyBot + 0.05f, wz - hw + 0.05f, gx, wyBot + 0.05f, wz + hw - 0.05f, gx, wyTop - 0.04f, wz + hw - 0.05f, gx, wyTop - 0.04f, wz - hw + 0.05f, 0.22f, 0.32f, 0.44f, 0.60f, 0.76f, 0.90f)
            }
            val mx0 = if (facingEast) gx else gx - 0.04f
            val mx1 = if (facingEast) gx + 0.04f else gx
            addBox(MatId.WALL_CREAM, mx0, wyBot + 0.04f, wz - 0.032f, mx1, wyTop - 0.02f, wz + 0.032f, 0.96f, 0.94f, 0.88f)
            for (f in floatArrayOf(0.36f, 0.68f)) {
                addBox(MatId.WALL_CREAM, mx0, wyBot + h * f - 0.026f, wz - hw + 0.03f, mx1, wyBot + h * f + 0.026f, wz + hw - 0.03f, 0.96f, 0.94f, 0.88f)
            }
            if (withShutters) {
                for (s in floatArrayOf(-1f, 1f)) {
                    val sz0 = if (s < 0f) wz - hw - 0.44f else wz + hw + 0.04f
                    val sz1 = sz0 + 0.40f
                    val sxA = if (facingEast) wxWall + 0.04f else wxWall - 0.14f
                    val sxB = if (facingEast) wxWall + 0.14f else wxWall - 0.04f
                    addBox(MatId.FOLIAGE, sxA, wyBot + 0.03f, sz0, sxB, wyTop - 0.01f, sz1, 0.32f, 0.52f, 0.36f)
                }
            }
        }

        /** Double-sided alpha-cutout botanical leaf bough card (uses MatId.TREE_LEAVES atlas!). */
        fun addLeafBoughCard(
            cx: Float, cy: Float, cz: Float,
            w: Float, h: Float,
            yaw: Float, tilt: Float,
            r: Float, g: Float, b: Float,
            row: Int = 0, col: Int = 0
        ) {
            val cY = cos(yaw); val sY = sin(yaw)
            val cT = cos(tilt); val sT = sin(tilt)
            val hw = w * 0.5f; val hh = h * 0.5f
            val rx = cY * hw; val rz = -sY * hw
            val ux = sY * sT * hh; val uy = cT * hh; val uz = cY * sT * hh
            val u0 = (col % 3) / 3f + 0.01f; val u1 = u0 + 1f / 3f - 0.02f
            val v0 = (row % 2) * 0.5f + 0.01f; val v1 = v0 + 0.48f
            val x0 = cx - rx - ux; val y0 = cy - uy; val z0 = cz - rz - uz
            val x1 = cx + rx - ux; val y1 = cy - uy; val z1 = cz + rz - uz
            val x2 = cx + rx + ux; val y2 = cy + uy; val z2 = cz + rz + uz
            val x3 = cx - rx + ux; val y3 = cy + uy; val z3 = cz - rz + uz
            addQuad(MatId.TREE_LEAVES, x0, y0, z0, x1, y1, z1, x2, y2, z2, x3, y3, z3, u0, v1, u1, v0, r, g, b)
            addQuad(MatId.TREE_LEAVES, x1, y1, z1, x0, y0, z0, x3, y3, z3, x2, y2, z2, u1, v1, u0, v0, r * 0.90f, g * 0.90f, b * 0.90f)
        }

        /** Living multi-branch Broadleaf Oak Tree with furrowed trunk, root buttresses & sunlit bough canopy. */
        fun addLivingOakTree(cx: Float, cz: Float, scale: Float = 1.0f, seed: Int = 1) {
            val y0 = gy(cx, cz)
            addShadowBlob(cx, cz, 2.75f * scale, 2.75f * scale)
            // Root flares + tapered bark trunk
            for (k in 0..3) {
                val a = k * 1.57f + seed * 0.4f
                addBeam(MatId.TREE_BARK, cx + cos(a) * 0.48f * scale, y0 - 0.08f, cz + sin(a) * 0.48f * scale, cx, y0 + 0.72f * scale, cz, 0.14f * scale, 0.11f * scale, 5, 0.68f, 0.54f, 0.40f)
            }
            addCylinder(MatId.TREE_BARK, cx, y0 - 0.10f, cz, 0.30f * scale, 0.20f * scale, 2.95f * scale, 8, 0.70f, 0.56f, 0.42f)
            val limbs = 5
            for (i in 0 until limbs) {
                val a = i * (TWO_PI / limbs) + seed * 0.55f
                val reach = (1.55f + (i % 2) * 0.42f) * scale
                val tipX = cx + cos(a) * reach
                val tipY = y0 + (4.25f + (i % 3) * 0.45f) * scale
                val tipZ = cz + sin(a) * reach
                addBeam(MatId.TREE_BARK, cx, y0 + 2.55f * scale, cz, tipX, tipY, tipZ, 0.13f * scale, 0.065f * scale, 6, 0.68f, 0.54f, 0.40f)
                // Sunlit layered alpha-cutout leaf boughs around each limb tip
                for (c in 0..2) {
                    val ca = a + (c - 1) * 0.85f
                    val br = 0.52f * scale
                    val bx = tipX + cos(ca) * br
                    val by = tipY + (0.28f + c * 0.22f) * scale
                    val bz = tipZ + sin(ca) * br
                    val shade = 0.78f + ((i + c) % 3) * 0.08f
                    addLeafBoughCard(bx, by, bz, 2.15f * scale, 1.75f * scale, ca + 0.5f, 0.36f, 0.44f * shade, 0.74f * shade, 0.32f * shade, row = 0, col = (i + c + seed) % 3)
                }
            }
            // Sunlit upper crown dome boughs
            for (k in 0..3) {
                val a = k * 1.57f + seed * 0.3f
                addLeafBoughCard(cx + cos(a) * 0.45f * scale, y0 + 5.15f * scale, cz + sin(a) * 0.45f * scale, 2.35f * scale, 1.85f * scale, a, 0.44f, 0.46f, 0.78f, 0.34f, row = 0, col = (k + seed) % 3)
            }
        }

        /** Tall Alpine Woodland Conifer / English Yew with whorled layered evergreen boughs. */
        fun addLivingYewTree(cx: Float, cz: Float, height: Float = 6.4f, seed: Int = 1) {
            val y0 = gy(cx, cz)
            val s = height / 6.4f
            addShadowBlob(cx, cz, 1.85f * s, 1.85f * s)
            addCylinder(MatId.TREE_BARK, cx, y0 - 0.10f, cz, 0.22f * s, 0.08f * s, height * 0.84f, 7, 0.66f, 0.52f, 0.38f)
            val tiers = 5
            for (t in 0 until tiers) {
                val frac = t.toFloat() / (tiers - 1)
                val ty = y0 + (1.45f + frac * (height - 2.15f))
                val rad = (1.38f - frac * 0.82f) * s
                val cards = if (t < 3) 4 else 3
                for (c in 0 until cards) {
                    val a = c * (TWO_PI / cards) + t * 0.65f + seed * 0.4f
                    val shade = 0.74f + frac * 0.24f
                    addLeafBoughCard(
                        cx + cos(a) * rad * 0.52f, ty, cz + sin(a) * rad * 0.52f,
                        rad * 1.85f, rad * 1.35f, a + 1.57f, 0.48f,
                        0.28f * shade, 0.62f * shade, 0.34f * shade, row = 1, col = (t + c + seed) % 3
                    )
                }
            }
            addLeafBoughCard(cx, y0 + height - 0.32f, cz, 1.15f * s, 1.35f * s, seed * 0.7f, 0.12f, 0.32f, 0.68f, 0.36f, row = 1, col = seed % 3)
        }

        fun addShadowBlob(lx: Float, lz: Float, rx: Float, rz: Float) {
            val need = shadowSize + 30
            if (need > shadowArr.size) shadowArr = shadowArr.copyOf(max(shadowArr.size * 2, need))
            val lx0 = lx - rx; val lx1 = lx + rx
            val lz0 = lz - rz; val lz1 = lz + rz
            val y00 = gy(lx0, lz0) + 0.065f
            val y10 = gy(lx1, lz0) + 0.065f
            val y11 = gy(lx1, lz1) + 0.065f
            val y01 = gy(lx0, lz1) + 0.065f
            val wx0 = ox + lx0; val wx1 = ox + lx1
            val wz0 = oz + lz0; val wz1 = oz + lz1
            fun emit(px: Float, py: Float, pz: Float, u: Float, v: Float) {
                shadowArr[shadowSize++] = px; shadowArr[shadowSize++] = py; shadowArr[shadowSize++] = pz
                shadowArr[shadowSize++] = u; shadowArr[shadowSize++] = v
            }
            emit(wx0, y00, wz0, -1f, -1f); emit(wx1, y10, wz0, 1f, -1f); emit(wx1, y11, wz1, 1f, 1f)
            emit(wx0, y00, wz0, -1f, -1f); emit(wx1, y11, wz1, 1f, 1f); emit(wx0, y01, wz1, -1f, 1f)
        }

        /** Iron-rimmed heavy wooden spoked wheel or gearwheel (axis along X). */
        fun addSpokedWheel(
            cx: Float, cy: Float, cz: Float,
            radius: Float, thickness: Float,
            spokes: Int = 10,
            withCogTeeth: Boolean = false
        ) {
            val innerR = radius * 0.82f
            val halfT = thickness * 0.5f
            // Heavy chamfered oak hub + iron axle band + projecting linchpin
            addBeam(MatId.TIMBER_DARK, cx - halfT * 1.55f, cy, cz, cx + halfT * 1.55f, cy, cz, radius * 0.22f, radius * 0.22f, 10, 0.78f, 0.66f, 0.52f, capEnds = true)
            addBeam(MatId.CANVAS_COLOR, cx - halfT * 1.72f, cy, cz, cx + halfT * 1.72f, cy, cz, radius * 0.12f, radius * 0.12f, 8, 0.30f, 0.33f, 0.38f, CustomWorldMat.SMELTER_IRON, capEnds = true)
            val rimSegs = 14
            for (i in 0 until rimSegs) {
                val a0 = i.toFloat() / rimSegs * TWO_PI
                val a1 = (i + 1).toFloat() / rimSegs * TWO_PI
                val y0 = cy + sin(a0) * radius; val z0 = cz + cos(a0) * radius
                val y1 = cy + sin(a1) * radius; val z1 = cz + cos(a1) * radius
                val iy0 = cy + sin(a0) * innerR; val iz0 = cz + cos(a0) * innerR
                val iy1 = cy + sin(a1) * innerR; val iz1 = cz + cos(a1) * innerR
                // Forged iron outer tire & inner felloe faces
                addQuad(MatId.CANVAS_COLOR, cx - halfT, y0, z0, cx + halfT, y0, z0, cx + halfT, y1, z1, cx - halfT, y1, z1, 0f, 0f, 1f, 1f, 0.28f, 0.30f, 0.34f, CustomWorldMat.SMELTER_IRON)
                addQuad(MatId.TIMBER_BARN, cx + halfT, iy0, iz0, cx + halfT, y0, z0, cx + halfT, y1, z1, cx + halfT, iy1, iz1, 0f, 0f, 1f, 1f, 0.90f, 0.78f, 0.62f)
                addQuad(MatId.TIMBER_BARN, cx - halfT, y0, z0, cx - halfT, iy0, iz0, cx - halfT, iy1, iz1, cx - halfT, y1, z1, 0f, 0f, 1f, 1f, 0.82f, 0.70f, 0.56f)
                addQuad(MatId.TIMBER_DARK, cx + halfT, iy0, iz0, cx - halfT, iy0, iz0, cx - halfT, iy1, iz1, cx + halfT, iy1, iz1, 0f, 0f, 1f, 1f, 0.70f, 0.58f, 0.44f)
                if (withCogTeeth) {
                    val am = (a0 + a1) * 0.5f
                    val tx = cx
                    val ty0 = cy + sin(am) * (radius - 0.01f); val tz0 = cz + cos(am) * (radius - 0.01f)
                    val ty1 = cy + sin(am) * (radius + 0.13f); val tz1 = cz + cos(am) * (radius + 0.13f)
                    addBeam(MatId.TIMBER_DARK, tx, ty0, tz0, tx, ty1, tz1, thickness * 0.42f, thickness * 0.32f, 4, 0.86f, 0.74f, 0.56f, capEnds = true)
                }
            }
            for (s in 0 until spokes) {
                val ang = s.toFloat() / spokes * TWO_PI
                addBeam(MatId.TIMBER_BARN, cx, cy, cz, cx, cy + sin(ang) * innerR, cz + cos(ang) * innerR, radius * 0.056f, radius * 0.044f, 6, 0.90f, 0.78f, 0.62f)
            }
        }

        /** Warm iron post/wall lantern with glowing amber glass core and conical copper cap. */
        fun addLantern(lx: Float, ly: Float, lz: Float, scale: Float = 1f) {
            val s = scale
            addBox(MatId.CANVAS_COLOR, lx - 0.11f * s, ly, lz - 0.11f * s, lx + 0.11f * s, ly + 0.05f * s, lz + 0.11f * s, 0.24f, 0.26f, 0.30f, 1f, CustomWorldMat.SMELTER_IRON)
            // Warm candle-lit glass panes
            addBox(MatId.CANVAS_COLOR, lx - 0.085f * s, ly + 0.05f * s, lz - 0.085f * s, lx + 0.085f * s, ly + 0.27f * s, lz + 0.085f * s, 1.00f, 0.88f, 0.52f)
            // Four slim iron corner mullions
            for (sx in floatArrayOf(-0.095f * s, 0.095f * s)) {
                for (sz in floatArrayOf(-0.095f * s, 0.095f * s)) {
                    addBox(MatId.CANVAS_COLOR, lx + sx - 0.012f * s, ly + 0.04f * s, lz + sz - 0.012f * s, lx + sx + 0.012f * s, ly + 0.29f * s, lz + sz + 0.012f * s, 0.22f, 0.24f, 0.28f, 1f, CustomWorldMat.SMELTER_IRON)
                }
            }
            addCylinder(MatId.ROOF_COPPER, lx, ly + 0.27f * s, lz, 0.16f * s, 0.02f * s, 0.14f * s, 6, 0.62f, 0.78f, 0.72f)
        }

        /** Raw log deck pyramid with stone sleeper skids, vertical retaining stakes & growth-ring ends. */
        fun addRawLogPyramid(cx: Float, cz: Float, logLen: Float = 4.6f, baseCount: Int = 5) {
            val y0 = gy(cx, cz) + 0.05f
            val rLog = 0.27f
            // Dressed stone sleeper skids keeping raw logs off the damp ground
            for (sx in floatArrayOf(-logLen * 0.34f, logLen * 0.34f)) {
                addBox(MatId.STONE_LIGHT, cx + sx - 0.16f, y0 - 0.04f, cz - baseCount * rLog - 0.12f, cx + sx + 0.16f, y0 + 0.16f, cz + baseCount * rLog + 0.12f, 0.76f, 0.74f, 0.68f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
            }
            // Heavy oak retaining chocks + vertical side-stakes with iron bands
            for (side in floatArrayOf(-1f, 1f)) {
                val sz = cz + side * (baseCount * rLog + 0.08f)
                addBox(MatId.TIMBER_DARK, cx - logLen * 0.44f, y0, sz - 0.10f, cx + logLen * 0.44f, y0 + 0.26f, sz + 0.10f, 0.72f, 0.60f, 0.48f)
                for (px in floatArrayOf(-logLen * 0.34f, logLen * 0.34f)) {
                    addCylinder(MatId.TIMBER_DARK, cx + px, y0 - 0.04f, sz + side * 0.12f, 0.075f, 0.068f, 1.38f, 6, 0.72f, 0.60f, 0.46f)
                }
            }
            val barkTones = floatArrayOf(0.82f, 0.74f, 0.86f, 0.70f, 0.78f)
            for (layer in 0 until 3) {
                val count = max(1, baseCount - layer)
                val ly = y0 + 0.14f + rLog + layer * (rLog * 1.72f)
                val startZ = cz - (count - 1) * rLog
                for (i in 0 until count) {
                    val lz = startZ + i * (rLog * 2.02f)
                    val tone = barkTones[(layer * 3 + i) % barkTones.size]
                    val lenJit = ((i * 7 + layer * 11) % 5 - 2) * 0.10f
                    val r0 = rLog * (0.95f + ((i + layer) % 3) * 0.03f)
                    addBeam(MatId.TREE_BARK, cx - logLen * 0.5f - lenJit, ly, lz, cx + logLen * 0.5f + lenJit * 0.6f, ly, lz, r0, r0 * 0.93f, 8, tone, tone * 0.84f, tone * 0.68f, capEnds = true)
                }
            }
            addShadowBlob(cx, cz, logLen * 0.58f, baseCount * rLog + 0.55f)
        }

        /** Air-dried stickered timber stack rendered as individual golden planks + slanted shingle rain-cap! */
        fun addSawnPlankStack(cx: Float, cz: Float, len: Float = 4.2f, layers: Int = 6, withRainCap: Boolean = true) {
            val y0 = gy(cx, cz) + 0.05f
            // Stone block footings + oak ground skids
            for (sx in floatArrayOf(-len * 0.36f, 0f, len * 0.36f)) {
                addBox(MatId.STONE_LIGHT, cx + sx - 0.14f, y0 - 0.04f, cz - 0.92f, cx + sx + 0.14f, y0 + 0.14f, cz - 0.58f, 0.78f, 0.76f, 0.70f, 0.6f, CustomWorldMat.FORTRESS_ASHLAR)
                addBox(MatId.STONE_LIGHT, cx + sx - 0.14f, y0 - 0.04f, cz + 0.58f, cx + sx + 0.14f, y0 + 0.14f, cz + 0.92f, 0.78f, 0.76f, 0.70f, 0.6f, CustomWorldMat.FORTRESS_ASHLAR)
                addBox(MatId.TIMBER_DARK, cx + sx - 0.07f, y0 + 0.14f, cz - 0.94f, cx + sx + 0.07f, y0 + 0.24f, cz + 0.94f, 0.74f, 0.62f, 0.48f)
            }
            // Individual freshly-sawn golden boards per course with real air gaps & cross-stickers!
            val planksAcross = 4
            val plankW = 0.36f
            val pitchZ = 0.42f
            for (l in 0 until layers) {
                val ly = y0 + 0.24f + l * 0.20f
                for (p in 0 until planksAcross) {
                    val pz = cz + (p - (planksAcross - 1) * 0.5f) * pitchZ
                    val shade = 0.94f + ((l + p) % 3) * 0.03f
                    val overhang = ((l * 5 + p * 3) % 3 - 1) * 0.06f
                    addBox(
                        MatId.TIMBER_BARN,
                        cx - len * 0.5f + overhang, ly, pz - plankW * 0.5f,
                        cx + len * 0.5f + overhang * 0.5f, ly + 0.115f, pz + plankW * 0.5f,
                        shade, shade * 0.87f, shade * 0.62f, 0.55f
                    )
                }
                if (l < layers - 1) {
                    for (sx in floatArrayOf(-len * 0.36f, 0f, len * 0.36f)) {
                        addBox(MatId.TIMBER_DARK, cx + sx - 0.035f, ly + 0.115f, cz - 0.84f, cx + sx + 0.035f, ly + 0.20f, cz + 0.84f, 0.78f, 0.66f, 0.50f)
                    }
                }
            }
            if (withRainCap) {
                val topY = y0 + 0.24f + layers * 0.20f
                // Slanted protective weathered-board rain cover weighted down by 3 river stones!
                addQuad(
                    MatId.TIMBER_DARK,
                    cx - len * 0.54f, topY + 0.06f, cz + 1.02f,
                    cx + len * 0.54f, topY + 0.06f, cz + 1.02f,
                    cx + len * 0.54f, topY + 0.24f, cz - 1.02f,
                    cx - len * 0.54f, topY + 0.24f, cz - 1.02f,
                    0f, 0f, 3f, 2f, 0.76f, 0.64f, 0.50f
                )
                for (rx in floatArrayOf(-len * 0.32f, 0f, len * 0.32f)) {
                    addSphere(MatId.STONE_LIGHT, cx + rx, topY + 0.22f, cz, 0.18f, 0.11f, 0.15f, 3, 6, 0.68f, 0.66f, 0.62f)
                }
            }
            addShadowBlob(cx, cz, len * 0.56f, 1.38f)
        }

        /** Chopping block oak stump with an embedded steel felling axe & split firewood billets! */
        fun addChoppingBlock(cx: Float, cz: Float) {
            val y0 = gy(cx, cz) + 0.04f
            addCylinder(
                MatId.TREE_BARK, cx, y0 - 0.04f, cz, 0.44f, 0.38f, 0.72f, 10,
                0.74f, 0.62f, 0.48f, capR = 0.96f, capG = 0.86f, capB = 0.62f
            )
            // Freshly split billets scattered around the base
            addBeam(MatId.TIMBER_BARN, cx + 0.52f, y0 + 0.08f, cz - 0.28f, cx + 0.92f, y0 + 0.08f, cz + 0.16f, 0.085f, 0.08f, 5, 0.96f, 0.84f, 0.60f, capEnds = true)
            addBeam(MatId.TIMBER_BARN, cx + 0.45f, y0 + 0.08f, cz + 0.32f, cx + 0.88f, y0 + 0.10f, cz + 0.52f, 0.08f, 0.075f, 5, 0.92f, 0.80f, 0.56f, capEnds = true)
            // Embedded steel felling axe biting into the top of the stump!
            addBox(MatId.CANVAS_COLOR, cx - 0.02f, y0 + 0.64f, cz - 0.12f, cx + 0.02f, y0 + 0.86f, cz + 0.14f, 0.72f, 0.76f, 0.82f, 1f, CustomWorldMat.SMELTER_IRON)
            addBeam(MatId.TIMBER_BARN, cx, y0 + 0.78f, cz + 0.02f, cx + 0.44f, y0 + 1.18f, cz + 0.26f, 0.028f, 0.032f, 5, 0.86f, 0.72f, 0.52f, capEnds = true)
        }

        /** Detailed X-braced timber sawhorse with notched log, kerf cut & freshly sawn board offcuts. */
        fun addSawhorse(cx: Float, cz: Float) {
            val y0 = gy(cx, cz) + 0.05f
            for (endX in floatArrayOf(-0.96f, 0.96f)) {
                addBeam(MatId.TIMBER_DARK, cx + endX, y0, cz - 0.44f, cx + endX, y0 + 0.88f, cz, 0.058f, 0.052f, 6, 0.78f, 0.66f, 0.52f)
                addBeam(MatId.TIMBER_DARK, cx + endX, y0, cz + 0.44f, cx + endX, y0 + 0.88f, cz, 0.058f, 0.052f, 6, 0.78f, 0.66f, 0.52f)
                // Cross-stretcher tie bar
                addBeam(MatId.TIMBER_BARN, cx + endX, y0 + 0.34f, cz - 0.28f, cx + endX, y0 + 0.34f, cz + 0.28f, 0.036f, 0.036f, 5, 0.86f, 0.74f, 0.58f)
            }
            addBeam(MatId.TIMBER_BARN, cx - 1.20f, y0 + 0.86f, cz, cx + 1.20f, y0 + 0.86f, cz, 0.072f, 0.072f, 6, 0.90f, 0.78f, 0.60f, capEnds = true)
            // Lower longitudinal bracing rail
            addBeam(MatId.TIMBER_DARK, cx - 0.96f, y0 + 0.34f, cz, cx + 0.96f, y0 + 0.34f, cz, 0.038f, 0.038f, 5, 0.80f, 0.68f, 0.54f)
            // Freshly debarked pine trunk resting across the sawhorse, visibly half-sawn with bright golden kerf!
            addBeam(MatId.TREE_BARK, cx - 1.62f, y0 + 1.06f, cz, cx - 0.04f, y0 + 1.06f, cz, 0.20f, 0.195f, 8, 0.84f, 0.72f, 0.54f, capEnds = true)
            addBeam(MatId.TIMBER_BARN, cx + 0.04f, y0 + 1.06f, cz, cx + 1.56f, y0 + 1.06f, cz, 0.19f, 0.18f, 8, 0.96f, 0.84f, 0.58f, capEnds = true)
            // Small golden sawdust drift right under the saw cut
            addSphere(MatId.DIRT_ROAD, cx, y0 + 0.04f, cz, 0.52f, 0.18f, 0.44f, 3, 7, 0.98f, 0.86f, 0.52f, CustomWorldMat.STABLE_SAND)
            // Freshly cut golden planks resting stacked beside the sawhorse
            addBox(MatId.TIMBER_BARN, cx - 1.25f, y0, cz - 0.96f, cx + 1.05f, y0 + 0.09f, cz - 0.66f, 0.98f, 0.88f, 0.62f)
            addBox(MatId.TIMBER_BARN, cx - 1.15f, y0 + 0.09f, cz - 0.94f, cx + 0.95f, y0 + 0.18f, cz - 0.68f, 0.96f, 0.85f, 0.59f)
        }

        fun build(): WorldSawmillData {
            for (b in buckets) {
                if (b.idxCount > 0) finishedChunks.add(toChunk(b))
            }
            return WorldSawmillData(
                matChunks = finishedChunks,
                shadowVerts = shadowArr.copyOf(shadowSize),
                waterVerts = waterArr.copyOf(waterSize)
            )
        }
    }

    /**
     * Builds the Articulated Timber Derrick Log-Crane, Covered Plank Drying Shed, Raw Log Pyramids,
     * Chopping Blocks, Hand-Sawing Stations, Tool Chest, Sawdust Mounds & 12-Spoke Lumber Dray Wagon.
     */
    fun buildCraneLogStacksAndWagon(m: SawmillMeshBuilder) {
        // 1. Articulated A-Frame Timber Log-Hoist Derrick Crane at (lx = -12.6, lz = +1.8)
        val cx = -12.6f; val cz = 1.8f
        val cy = m.gy(cx, cz) + 0.05f
        m.addShadowBlob(cx, cz, 3.2f, 2.6f)
        // Stepped octagonal ashlar stone turntable plinth + wrought-iron collar ring
        m.addCylinder(MatId.STONE_LIGHT, cx, cy - 0.10f, cz, 1.08f, 0.98f, 0.42f, 8, 0.80f, 0.78f, 0.72f, CustomWorldMat.FORTRESS_ASHLAR)
        m.addCylinder(MatId.STONE_LIGHT, cx, cy + 0.32f, cz, 0.82f, 0.76f, 0.24f, 8, 0.84f, 0.82f, 0.76f, CustomWorldMat.FORTRESS_PLINTH)
        m.addCylinder(MatId.CANVAS_COLOR, cx, cy + 0.54f, cz, 0.38f, 0.36f, 0.26f, 8, 0.26f, 0.28f, 0.32f, CustomWorldMat.SMELTER_IRON)
        // Heavy upright king-post mast + iron masthead cap + twin back-stay guy timbers anchored to stone counterweights
        m.addCylinder(MatId.TIMBER_DARK, cx, cy + 0.56f, cz, 0.24f, 0.20f, 6.45f, 8, 0.78f, 0.66f, 0.52f)
        m.addCylinder(MatId.CANVAS_COLOR, cx, cy + 6.72f, cz, 0.24f, 0.24f, 0.32f, 8, 0.28f, 0.30f, 0.34f, CustomWorldMat.SMELTER_IRON)
        for (gz in floatArrayOf(-2.55f, 2.45f)) {
            val anchorX = cx - 3.35f; val anchorZ = cz + gz
            val ay = m.gy(anchorX, anchorZ)
            m.addBox(MatId.STONE_LIGHT, anchorX - 0.55f, ay - 0.08f, anchorZ - 0.55f, anchorX + 0.55f, ay + 0.72f, anchorZ + 0.55f, 0.78f, 0.76f, 0.70f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
            m.addBeam(MatId.TIMBER_DARK, cx, cy + 6.55f, cz, anchorX, ay + 0.64f, anchorZ, 0.13f, 0.14f, 6, 0.76f, 0.64f, 0.50f)
        }
        // Angled jib boom + twin compression struts + hand-cranked iron gear winch drum
        val tipX = cx + 3.65f; val tipZ = cz + 1.25f; val boomY = cy + 6.20f
        m.addBeam(MatId.TIMBER_DARK, cx, boomY, cz, tipX, boomY + 0.32f, tipZ, 0.145f, 0.12f, 6, 0.80f, 0.68f, 0.54f)
        m.addBeam(MatId.TIMBER_DARK, cx, cy + 3.05f, cz, cx + 2.55f, boomY + 0.15f, cz + 0.88f, 0.13f, 0.115f, 6, 0.76f, 0.64f, 0.50f)
        m.addBeam(MatId.TIMBER_BARN, cx, cy + 4.95f, cz, cx + 1.45f, cy + 4.85f, cz + 0.50f, 0.09f, 0.09f, 5, 0.84f, 0.72f, 0.56f)
        // Iron double-drum winch, crank handle & ratchet gear bolted to the mast base
        m.addBeam(MatId.TIMBER_BARN, cx + 0.34f, cy + 1.55f, cz - 0.40f, cx + 0.34f, cy + 1.55f, cz + 0.40f, 0.17f, 0.17f, 8, 0.82f, 0.72f, 0.52f, capEnds = true)
        m.addSpokedWheel(cx + 0.38f, cy + 1.55f, cz + 0.48f, 0.36f, 0.06f, 6, withCogTeeth = true)
        m.addSpokedWheel(cx + 0.38f, cy + 1.55f, cz - 0.48f, 0.24f, 0.05f, 6, withCogTeeth = true)
        m.addBeam(MatId.CANVAS_COLOR, cx + 0.38f, cy + 1.55f, cz + 0.52f, cx + 0.38f, cy + 1.55f, cz + 0.84f, 0.032f, 0.032f, 5, 0.26f, 0.29f, 0.34f, CustomWorldMat.SMELTER_IRON)
        // Twin iron pulley sheaves + taut braided hemp hoist rope running from winch -> masthead -> boom tip -> tongs!
        m.addBeam(MatId.CANVAS_COLOR, cx + 0.32f, cy + 1.68f, cz, cx + 0.18f, cy + 6.72f, cz + 0.06f, 0.028f, 0.028f, 4, 0.76f, 0.68f, 0.48f)
        m.addBeam(MatId.CANVAS_COLOR, cx + 0.18f, cy + 6.72f, cz + 0.06f, tipX, boomY + 0.34f, tipZ, 0.028f, 0.028f, 4, 0.76f, 0.68f, 0.48f)
        m.addCylinder(MatId.CANVAS_COLOR, tipX, boomY + 0.08f, tipZ, 0.21f, 0.21f, 0.13f, 8, 0.28f, 0.30f, 0.34f, CustomWorldMat.SMELTER_IRON)
        m.addBeam(MatId.CANVAS_COLOR, tipX, boomY + 0.10f, tipZ, tipX, cy + 2.75f, tipZ, 0.034f, 0.034f, 5, 0.76f, 0.68f, 0.48f)
        // Iron spreader bar & twin forged-iron scissor log-tongs clamping a massive suspended pine trunk!
        m.addBox(MatId.CANVAS_COLOR, tipX - 0.92f, cy + 2.68f, tipZ - 0.055f, tipX + 0.92f, cy + 2.79f, tipZ + 0.055f, 0.28f, 0.30f, 0.35f, 1f, CustomWorldMat.SMELTER_IRON)
        for (sx in floatArrayOf(-0.84f, 0.84f)) {
            m.addBeam(MatId.CANVAS_COLOR, tipX + sx, cy + 2.70f, tipZ, tipX + sx, cy + 2.38f, tipZ, 0.026f, 0.026f, 4, 0.74f, 0.66f, 0.46f)
            // Twin curved forged-iron log-gripping scissor jaws
            m.addBeam(MatId.CANVAS_COLOR, tipX + sx, cy + 2.42f, tipZ, tipX + sx, cy + 2.15f, tipZ + 0.30f, 0.030f, 0.024f, 5, 0.24f, 0.27f, 0.32f, CustomWorldMat.SMELTER_IRON)
            m.addBeam(MatId.CANVAS_COLOR, tipX + sx, cy + 2.42f, tipZ, tipX + sx, cy + 2.15f, tipZ - 0.30f, 0.030f, 0.024f, 5, 0.24f, 0.27f, 0.32f, CustomWorldMat.SMELTER_IRON)
            m.addCylinder(MatId.CANVAS_COLOR, tipX + sx, cy + 1.88f, tipZ, 0.31f, 0.31f, 0.08f, 8, 0.28f, 0.30f, 0.35f, CustomWorldMat.SMELTER_IRON, capTop = false)
        }
        m.addBeam(MatId.TREE_BARK, tipX - 2.30f, cy + 2.15f, tipZ, tipX + 2.30f, cy + 2.15f, tipZ, 0.29f, 0.27f, 10, 0.80f, 0.68f, 0.54f, capEnds = true)

        // 2. 3 Massive Raw Bark-Clad Pine Log Pyramids + 2 Active Oak Chopping Blocks right in front of Choppers!
        m.addRawLogPyramid(-14.8f, -5.2f, 4.9f, 5)
        m.addRawLogPyramid(-14.8f, 10.6f, 4.9f, 5)
        m.addRawLogPyramid(-7.6f, 13.5f, 4.4f, 4)
        m.addChoppingBlock(-12.25f, 10.6f)
        m.addChoppingBlock(-12.25f, -5.2f)

        // 3. Covered Open-Sided Timber Seasoning Drying Shed (x: 4.8..10.2, z: 9.8..15.2) with King-Post Trusses & Lantern!
        val sx0 = 4.9f; val sx1 = 10.1f; val sz0 = 9.9f; val sz1 = 15.1f
        val sy0 = m.gy(7.5f, 12.5f) + 0.04f
        val sEave = sy0 + 3.08f; val sRidge = sy0 + 4.35f
        val sMidZ = (sz0 + sz1) * 0.5f
        for (px in floatArrayOf(sx0 + 0.18f, sx1 - 0.18f)) {
            for (pz in floatArrayOf(sz0 + 0.18f, sz1 - 0.18f)) {
                val py = m.gy(px, pz)
                m.addBox(MatId.STONE_LIGHT, px - 0.24f, py - 0.06f, pz - 0.24f, px + 0.24f, py + 0.26f, pz + 0.24f, 0.80f, 0.78f, 0.72f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
                m.addCylinder(MatId.TIMBER_DARK, px, py + 0.24f, pz, 0.135f, 0.125f, sEave - py - 0.24f, 7, 0.76f, 0.64f, 0.50f)
            }
            // Exposed king-post roof truss at both gable ends of the drying shed!
            m.addBeam(MatId.TIMBER_DARK, px, sEave - 0.10f, sz0, px, sEave - 0.10f, sz1, 0.115f, 0.115f, 5, 0.76f, 0.64f, 0.50f)
            m.addCylinder(MatId.TIMBER_DARK, px, sEave - 0.10f, sMidZ, 0.09f, 0.085f, sRidge - sEave + 0.08f, 6, 0.76f, 0.64f, 0.50f)
            m.addBeam(MatId.TIMBER_BARN, px, sEave + 0.08f, sMidZ, px, sEave + 0.82f, sMidZ + 1.28f, 0.065f, 0.065f, 4, 0.84f, 0.72f, 0.56f)
            m.addBeam(MatId.TIMBER_BARN, px, sEave + 0.08f, sMidZ, px, sEave + 0.82f, sMidZ - 1.28f, 0.065f, 0.065f, 4, 0.84f, 0.72f, 0.56f)
            m.addBeam(MatId.TIMBER_DARK, px, sEave - 0.88f, sz0 + 0.18f, px, sEave - 0.10f, sz0 + 0.98f, 0.075f, 0.075f, 4, 0.78f, 0.66f, 0.52f)
            m.addBeam(MatId.TIMBER_DARK, px, sEave - 0.88f, sz1 - 0.18f, px, sEave - 0.10f, sz1 - 0.98f, 0.075f, 0.075f, 4, 0.78f, 0.66f, 0.52f)
        }
        m.addBeam(MatId.TIMBER_DARK, sx0, sEave - 0.10f, sz0 + 0.18f, sx1, sEave - 0.10f, sz0 + 0.18f, 0.115f, 0.115f, 5, 0.76f, 0.64f, 0.50f)
        m.addBeam(MatId.TIMBER_DARK, sx0, sEave - 0.10f, sz1 - 0.18f, sx1, sEave - 0.10f, sz1 - 0.18f, 0.115f, 0.115f, 5, 0.76f, 0.64f, 0.50f)
        // Projecting rafter tails + warm hanging drying-shed inspection lantern + timber tally plaque
        for (ri in 0..4) {
            val rxT = sx0 + 0.10f + ri * ((sx1 - sx0 - 0.20f) / 4f)
            m.addBeam(MatId.TIMBER_DARK, rxT, sEave + 0.04f, sz1 - 0.10f, rxT, sEave - 0.16f, sz1 + 0.44f, 0.050f, 0.046f, 4, 0.72f, 0.60f, 0.46f)
            m.addBeam(MatId.TIMBER_DARK, rxT, sEave + 0.04f, sz0 + 0.10f, rxT, sEave - 0.16f, sz0 - 0.44f, 0.050f, 0.046f, 4, 0.70f, 0.58f, 0.44f)
        }
        m.addLantern(sx0 + 0.18f, sEave - 0.62f, sz0 - 0.12f, 0.80f)
        // Pitched terracotta drying shed canopy roof with carved bargeboards & copper ridge cap
        m.addQuad(MatId.ROOF_TERRACOTTA, sx0 - 0.48f, sEave - 0.06f, sz1 + 0.48f, sx1 + 0.48f, sEave - 0.06f, sz1 + 0.48f, sx1 + 0.48f, sRidge, sMidZ, sx0 - 0.48f, sRidge, sMidZ, 0f, 0f, 4f, 2f, 0.84f, 0.56f, 0.36f)
        m.addQuad(MatId.ROOF_TERRACOTTA, sx1 + 0.48f, sEave - 0.06f, sz0 - 0.48f, sx0 - 0.48f, sEave - 0.06f, sz0 - 0.48f, sx0 - 0.48f, sRidge, sMidZ, sx1 + 0.48f, sRidge, sMidZ, 0f, 0f, 4f, 2f, 0.78f, 0.52f, 0.32f)
        for (gxS in floatArrayOf(sx0 - 0.45f, sx1 + 0.45f)) {
            m.addBeam(MatId.TIMBER_DARK, gxS, sEave - 0.08f, sz1 + 0.48f, gxS, sRidge + 0.04f, sMidZ, 0.075f, 0.075f, 4, 0.70f, 0.56f, 0.42f)
            m.addBeam(MatId.TIMBER_DARK, gxS, sEave - 0.08f, sz0 - 0.48f, gxS, sRidge + 0.04f, sMidZ, 0.075f, 0.075f, 4, 0.70f, 0.56f, 0.42f)
        }
        m.addBox(MatId.ROOF_COPPER, sx0 - 0.50f, sRidge - 0.02f, sMidZ - 0.10f, sx1 + 0.50f, sRidge + 0.13f, sMidZ + 0.10f, 0.54f, 0.74f, 0.68f)
        m.addSawnPlankStack(7.5f, 11.2f, 4.2f, 6, withRainCap = false)
        m.addSawnPlankStack(7.5f, 13.8f, 4.2f, 5, withRainCap = false)
        // Additional open-air rain-capped plank stacks cleanly clear of Hauler B's (15.5, 1.8..11.8) lane!
        m.addSawnPlankStack(12.2f, 13.6f, 4.0f, 6, withRainCap = true)
        m.addSawnPlankStack(12.0f, 4.8f, 3.8f, 5, withRainCap = true)

        // 4. Sculpted Multi-Lobed Golden Sawdust Mounds, 2 Detailed Hand-Sawing Stations & Carpenter Tool Chest!
        val sd1Y = m.gy(-0.8f, 0.2f)
        m.addSphere(MatId.DIRT_ROAD, -0.8f, sd1Y + 0.12f, 0.2f, 1.65f, 0.84f, 1.42f, 5, 9, 0.98f, 0.86f, 0.50f, CustomWorldMat.STABLE_SAND)
        m.addSphere(MatId.DIRT_ROAD, -1.9f, sd1Y + 0.06f, 0.55f, 0.95f, 0.46f, 0.88f, 4, 7, 0.95f, 0.82f, 0.48f, CustomWorldMat.STABLE_SAND)
        val sd2Y = m.gy(5.4f, 0.0f)
        m.addSphere(MatId.DIRT_ROAD, 5.4f, sd2Y + 0.10f, 0.0f, 1.45f, 0.72f, 1.32f, 5, 9, 0.96f, 0.84f, 0.48f, CustomWorldMat.STABLE_SAND)
        m.addSphere(MatId.DIRT_ROAD, 6.4f, sd2Y + 0.05f, 0.45f, 0.82f, 0.38f, 0.78f, 4, 7, 0.93f, 0.80f, 0.46f, CustomWorldMat.STABLE_SAND)
        m.addSawhorse(-1.8f, 5.8f)
        m.addSawhorse(3.8f, 5.8f)
        // Carpenter's iron-banded oak tool chest & oil-can bench between the two sawhorses (lx = +1.0, lz = 5.2)
        val tbx = 1.0f; val tbz = 5.2f; val tby = m.gy(tbx, tbz) + 0.05f
        m.addBox(MatId.TIMBER_DARK, tbx - 0.62f, tby, tbz - 0.34f, tbx + 0.62f, tby + 0.52f, tbz + 0.34f, 0.74f, 0.58f, 0.42f)
        m.addBox(MatId.TIMBER_BARN, tbx - 0.65f, tby + 0.52f, tbz - 0.36f, tbx + 0.65f, tby + 0.60f, tbz + 0.36f, 0.84f, 0.70f, 0.52f)
        for (ix in floatArrayOf(-0.46f, 0.46f)) {
            m.addBox(MatId.CANVAS_COLOR, tbx + ix - 0.03f, tby, tbz - 0.36f, tbx + ix + 0.03f, tby + 0.61f, tbz + 0.36f, 0.24f, 0.26f, 0.30f, 1f, CustomWorldMat.SMELTER_IRON)
        }
        // Brass oil can & wood mallet resting on the tool chest lid
        m.addCylinder(MatId.CANVAS_COLOR, tbx - 0.24f, tby + 0.60f, tbz, 0.07f, 0.04f, 0.16f, 7, 0.92f, 0.76f, 0.30f, CustomWorldMat.PALACE_GOLD)
        m.addBox(MatId.TIMBER_BARN, tbx + 0.18f, tby + 0.60f, tbz - 0.08f, tbx + 0.38f, tby + 0.70f, tbz + 0.08f, 0.86f, 0.72f, 0.50f)
        // Lean-to Two-Man Pit-Saw resting against the tool chest
        m.addBox(MatId.CANVAS_COLOR, tbx - 0.82f, tby + 0.14f, tbz + 0.36f, tbx + 0.82f, tby + 0.30f, tbz + 0.39f, 0.78f, 0.82f, 0.88f, 1f, CustomWorldMat.SMELTER_IRON)
        m.addCylinder(MatId.TIMBER_BARN, tbx - 0.82f, tby + 0.10f, tbz + 0.375f, 0.032f, 0.032f, 0.36f, 6, 0.88f, 0.74f, 0.54f)
        m.addCylinder(MatId.TIMBER_BARN, tbx + 0.82f, tby + 0.10f, tbz + 0.375f, 0.032f, 0.032f, 0.36f, 6, 0.88f, 0.74f, 0.54f)

        // 5. Master-Crafted 4-Wheeled Heavy Lumber Dray Wagon parked cleanly beside East Lumber Lane (lx = +17.8, lz = +8.4)
        val wx = 17.8f; val wz = 8.4f
        val wy = m.gy(wx, wz) + 0.05f
        m.addShadowBlob(wx, wz, 2.2f, 2.6f)
        // Heavy 12-spoke iron-rimmed wagon wheels + oak axles + forged-iron elliptical leaf springs
        m.addSpokedWheel(wx - 1.02f, wy + 0.66f, wz - 1.42f, 0.66f, 0.12f, 12)
        m.addSpokedWheel(wx + 1.02f, wy + 0.66f, wz - 1.42f, 0.66f, 0.12f, 12)
        m.addSpokedWheel(wx - 1.02f, wy + 0.56f, wz + 1.42f, 0.56f, 0.11f, 10)
        m.addSpokedWheel(wx + 1.02f, wy + 0.56f, wz + 1.42f, 0.56f, 0.11f, 10)
        m.addBeam(MatId.TIMBER_DARK, wx - 1.08f, wy + 0.66f, wz - 1.42f, wx + 1.08f, wy + 0.66f, wz - 1.42f, 0.085f, 0.085f, 6, 0.70f, 0.58f, 0.44f)
        m.addBeam(MatId.TIMBER_DARK, wx - 1.08f, wy + 0.56f, wz + 1.42f, wx + 1.08f, wy + 0.56f, wz + 1.42f, 0.080f, 0.080f, 6, 0.70f, 0.58f, 0.44f)
        for (sx in floatArrayOf(-0.78f, 0.78f)) {
            m.addBox(MatId.CANVAS_COLOR, wx + sx - 0.04f, wy + 0.56f, wz - 1.85f, wx + sx + 0.04f, wy + 0.70f, wz - 1.00f, 0.24f, 0.27f, 0.32f, 1f, CustomWorldMat.SMELTER_IRON)
            m.addBox(MatId.CANVAS_COLOR, wx + sx - 0.04f, wy + 0.50f, wz + 1.02f, wx + sx + 0.04f, wy + 0.66f, wz + 1.82f, 0.24f, 0.27f, 0.32f, 1f, CustomWorldMat.SMELTER_IRON)
        }
        // Twin oak chassis stringers, under-deck iron-strapped tool box, plank deck bed & front horse draft shafts!
        m.addBox(MatId.TIMBER_DARK, wx - 0.86f, wy + 0.68f, wz - 2.02f, wx - 0.68f, wy + 0.84f, wz + 1.98f, 0.72f, 0.60f, 0.46f)
        m.addBox(MatId.TIMBER_DARK, wx + 0.68f, wy + 0.68f, wz - 2.02f, wx + 0.86f, wy + 0.84f, wz + 1.98f, 0.72f, 0.60f, 0.46f)
        m.addBox(MatId.TIMBER_DARK, wx - 0.60f, wy + 0.38f, wz - 0.42f, wx + 0.60f, wy + 0.78f, wz + 0.38f, 0.66f, 0.52f, 0.38f)
        m.addBox(MatId.TIMBER_BARN, wx - 0.92f, wy + 0.84f, wz - 2.08f, wx + 0.92f, wy + 0.96f, wz + 2.02f, 0.86f, 0.74f, 0.58f)
        // Driver's elevated front buckboard bench with leather seat cushion, iron grab-rails & twin draft poles
        m.addBox(MatId.TIMBER_DARK, wx - 0.84f, wy + 0.96f, wz - 2.04f, wx + 0.84f, wy + 1.44f, wz - 1.66f, 0.76f, 0.64f, 0.48f)
        m.addBox(MatId.CANVAS_COLOR, wx - 0.76f, wy + 1.44f, wz - 2.00f, wx + 0.76f, wy + 1.56f, wz - 1.70f, 0.54f, 0.30f, 0.22f)
        m.addBox(MatId.TIMBER_DARK, wx - 0.82f, wy + 1.44f, wz - 1.70f, wx + 0.82f, wy + 1.82f, wz - 1.62f, 0.72f, 0.58f, 0.44f)
        m.addBeam(MatId.TIMBER_BARN, wx - 0.52f, wy + 0.72f, wz - 2.05f, wx - 0.46f, wy + 0.66f, wz - 4.15f, 0.052f, 0.044f, 6, 0.84f, 0.72f, 0.56f, capEnds = true)
        m.addBeam(MatId.TIMBER_BARN, wx + 0.52f, wy + 0.72f, wz - 2.05f, wx + 0.46f, wy + 0.66f, wz - 4.15f, 0.052f, 0.044f, 6, 0.84f, 0.72f, 0.56f, capEnds = true)
        m.addBeam(MatId.TIMBER_DARK, wx - 0.68f, wy + 0.74f, wz - 2.38f, wx + 0.68f, wy + 0.74f, wz - 2.38f, 0.048f, 0.048f, 5, 0.76f, 0.64f, 0.48f)
        // 6 Vertical iron-tipped oak retaining side-stakes
        for (sx in floatArrayOf(-0.88f, 0.88f)) {
            for (sz in floatArrayOf(-1.15f, 0.25f, 1.55f)) {
                m.addCylinder(MatId.TIMBER_DARK, wx + sx, wy + 0.84f, wz + sz, 0.052f, 0.046f, 1.22f, 6, 0.74f, 0.62f, 0.48f)
                m.addCylinder(MatId.CANVAS_COLOR, wx + sx, wy + 1.96f, wz + sz, 0.050f, 0.050f, 0.12f, 6, 0.28f, 0.30f, 0.35f, CustomWorldMat.SMELTER_IRON)
            }
        }
        // Individual golden sawn planks & squared beams lashed tight with twin hemp tie-down ropes + scarlet rear warning flag!
        for (l in 0 until 4) {
            val ly = wy + 0.96f + l * 0.18f
            for (p in -1..1) {
                val px = wx + p * 0.46f
                m.addBox(MatId.TIMBER_BARN, px - 0.20f, ly, wz - 1.58f, px + 0.20f, ly + 0.135f, wz + 2.42f, 0.98f - (l % 2) * 0.03f, 0.86f, 0.60f)
            }
        }
        // Scarlet haulage overhang pennant tied to the rear plank tip
        m.addQuad(MatId.CANVAS_COLOR, wx, wy + 1.48f, wz + 2.44f, wx, wy + 1.12f, wz + 2.48f, wx, wy + 1.28f, wz + 2.86f, wx, wy + 1.52f, wz + 2.74f, 0f, 0f, 1f, 1f, 0.88f, 0.22f, 0.20f)
        m.addQuad(MatId.CANVAS_COLOR, wx, wy + 1.12f, wz + 2.48f, wx, wy + 1.48f, wz + 2.44f, wx, wy + 1.52f, wz + 2.74f, wx, wy + 1.28f, wz + 2.86f, 0f, 0f, 1f, 1f, 0.82f, 0.18f, 0.16f)
        // Hemp lashing ropes & hanging brass wagon lantern
        for (rz in floatArrayOf(-0.65f, 1.05f)) {
            m.addBox(MatId.CANVAS_COLOR, wx - 0.78f, wy + 1.68f, wz + rz - 0.03f, wx + 0.78f, wy + 1.74f, wz + rz + 0.03f, 0.78f, 0.68f, 0.46f)
        }
        m.addLantern(wx - 0.94f, wy + 1.32f, wz - 1.88f, 0.85f)
    }

    // =========================================================================
    // GIANT 20-PADDLE REAL-TIME SPINNING OAK WATERWHEEL (Bone 1 around pivot (0, 3.25, 0))
    // Rotates smoothly 360 degrees around the X-axis via MAIN_VS mode 24.0!
    // =========================================================================

    private class DynPartBuf {
        var verts = FloatArray(1024 * VERTEX_FLOATS)
        var size = 0

        fun ensure(addFloats: Int) {
            if (size + addFloats > verts.size) {
                var next = verts.size * 2
                while (next < size + addFloats) next *= 2
                verts = verts.copyOf(next)
            }
        }

        fun tri(
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            x2: Float, y2: Float, z2: Float,
            bone: Int,
            r: Float, g: Float, b: Float
        ) {
            val ux = x1 - x0; val uy = y1 - y0; val uz = z1 - z0
            val vx = x2 - x0; val vy = y2 - y0; val vz = z2 - z0
            var nx = uy * vz - uz * vy
            var ny = uz * vx - ux * vz
            var nz = ux * vy - uy * vx
            val len = sqrt(nx * nx + ny * ny + nz * nz)
            if (len < 1e-6f) return
            nx /= len; ny /= len; nz /= len
            val lr = lin(r); val lg = lin(g); val lb = lin(b)
            val bv = 0.5f + bone * 10f
            ensure(33)
            fun push(px: Float, py: Float, pz: Float) {
                verts[size++] = px; verts[size++] = py; verts[size++] = pz
                verts[size++] = nx; verts[size++] = ny; verts[size++] = nz
                verts[size++] = 0.5f; verts[size++] = bv
                verts[size++] = lr; verts[size++] = lg; verts[size++] = lb
            }
            push(x0, y0, z0); push(x1, y1, z1); push(x2, y2, z2)
        }

        fun quad(
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            x2: Float, y2: Float, z2: Float,
            x3: Float, y3: Float, z3: Float,
            bone: Int, r: Float, g: Float, b: Float
        ) {
            tri(x0, y0, z0, x1, y1, z1, x2, y2, z2, bone, r, g, b)
            tri(x0, y0, z0, x2, y2, z2, x3, y3, z3, bone, r, g, b)
        }

        fun box(x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float, bone: Int, r: Float, g: Float, b: Float) {
            quad(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, bone, r, g, b)
            quad(x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, bone, r * 0.90f, g * 0.90f, b * 0.90f)
            quad(x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, bone, r * 0.95f, g * 0.95f, b * 0.95f)
            quad(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, bone, r * 0.88f, g * 0.88f, b * 0.88f)
            quad(x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, bone, r * 1.04f, g * 1.04f, b * 1.04f)
            quad(x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, bone, r * 0.76f, g * 0.76f, b * 0.76f)
        }

        /** Oriented 3D rectangular prism between (x0,y0,z0) and (x1,y1,z1) with half-width hw and half-depth hd. */
        fun strut(
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            halfX: Float, halfPerp: Float,
            bone: Int, r: Float, g: Float, b: Float
        ) {
            val dy = y1 - y0; val dz = z1 - z0
            val len = max(1e-4f, sqrt(dy * dy + dz * dz))
            val py = -dz / len * halfPerp; val pz = dy / len * halfPerp
            val xa = x0 - halfX; val xb = x0 + halfX
            quad(xa, y0 + py, z0 + pz, xb, y0 + py, z0 + pz, xb, y1 + py, z1 + pz, xa, y1 + py, z1 + pz, bone, r * 1.02f, g * 1.02f, b * 1.02f)
            quad(xb, y0 - py, z0 - pz, xa, y0 - py, z0 - pz, xa, y1 - py, z1 - pz, xb, y1 - py, z1 - pz, bone, r * 0.86f, g * 0.86f, b * 0.86f)
            quad(xb, y0 + py, z0 + pz, xb, y0 - py, z0 - pz, xb, y1 - py, z1 - pz, xb, y1 + py, z1 + pz, bone, r * 0.96f, g * 0.96f, b * 0.96f)
            quad(xa, y0 - py, z0 - pz, xa, y0 + py, z0 + pz, xa, y1 + py, z1 + pz, xa, y1 - py, z1 - pz, bone, r * 0.90f, g * 0.90f, b * 0.90f)
        }

        fun loft(rings: Array<FloatArray>, segs: Int, bone: Int, r: Float, g: Float, b: Float) {
            for (ri in 0 until rings.size - 1) {
                val a = rings[ri]; val c = rings[ri + 1]
                val sh = 0.90f + 0.10f * (ri.toFloat() / max(1, rings.size - 1))
                for (s in 0 until segs) {
                    val t0 = s.toFloat() / segs * TWO_PI
                    val t1 = (s + 1).toFloat() / segs * TWO_PI
                    val c0 = cos(t0); val s0 = sin(t0)
                    val c1 = cos(t1); val s1 = sin(t1)
                    quad(
                        a[0] + c0 * a[3], a[1], a[2] + s0 * a[4],
                        a[0] + c1 * a[3], a[1], a[2] + s1 * a[4],
                        c[0] + c1 * c[3], c[1], c[2] + s1 * c[4],
                        c[0] + c0 * c[3], c[1], c[2] + s0 * c[4],
                        bone, r * sh, g * sh, b * sh
                    )
                }
            }
        }

        fun sphere(cx: Float, cy: Float, cz: Float, rx: Float, ry: Float, rz: Float, stacks: Int, slices: Int, bone: Int, r: Float, g: Float, b: Float) {
            for (st in 0 until stacks) {
                val p0 = -PI.toFloat() * 0.5f + PI.toFloat() * st / stacks
                val p1 = -PI.toFloat() * 0.5f + PI.toFloat() * (st + 1) / stacks
                val cp0 = cos(p0); val sp0 = sin(p0)
                val cp1 = cos(p1); val sp1 = sin(p1)
                val sh = 0.86f + 0.14f * (sp0 * 0.5f + 0.5f)
                for (sl in 0 until slices) {
                    val t0 = TWO_PI * sl / slices
                    val t1 = TWO_PI * (sl + 1) / slices
                    val ct0 = cos(t0); val st0 = sin(t0)
                    val ct1 = cos(t1); val st1 = sin(t1)
                    quad(
                        cx + rx * cp0 * ct0, cy + ry * sp0, cz + rz * cp0 * st0,
                        cx + rx * cp0 * ct1, cy + ry * sp0, cz + rz * cp0 * st1,
                        cx + rx * cp1 * ct1, cy + ry * sp1, cz + rz * cp1 * st1,
                        cx + rx * cp1 * ct0, cy + ry * sp1, cz + rz * cp1 * st0,
                        bone, r * sh, g * sh, b * sh
                    )
                }
            }
        }

        fun toArray(): FloatArray = verts.copyOf(size)
    }

    /** Ultra-Detailed Giant 20-Bucket 3D Overshot Oak Waterwheel with Forged Iron Rim-Straps, Bolts & Rosette Hub! */
    fun buildSawmillWheelMesh(): SawmillWheelMesh {
        val wood = DynPartBuf()
        val metal = DynPartBuf()
        val cy = 3.25f // exact pivot height of MAIN_VS mode 24.0 bone 1!
        val rOut = 2.82f
        val rMid = 2.48f
        val rIn = 2.14f
        val halfW = 0.52f
        val rimThick = 0.085f
        val segs = 20

        // Heavy octagonal iron-banded oak hub & cast-iron rosette flange plates!
        val hubSegs = 12
        for (i in 0 until hubSegs) {
            val a0 = i.toFloat() / hubSegs * TWO_PI
            val a1 = (i + 1).toFloat() / hubSegs * TWO_PI
            val c0 = cos(a0); val s0 = sin(a0); val c1 = cos(a1); val s1 = sin(a1)
            val hr = 0.48f; val fr = 0.68f
            wood.quad(-halfW - 0.16f, cy + s0 * hr, c0 * hr, halfW + 0.16f, cy + s0 * hr, c0 * hr, halfW + 0.16f, cy + s1 * hr, c1 * hr, -halfW - 0.16f, cy + s1 * hr, c1 * hr, 1, 0.50f, 0.34f, 0.20f)
            // Cast-iron hub rosette flanges on both faces
            for (sx in floatArrayOf(-halfW - 0.12f, halfW + 0.12f)) {
                metal.tri(sx, cy, 0f, sx, cy + s0 * fr, c0 * fr, sx, cy + s1 * fr, c1 * fr, 1, 0.24f, 0.27f, 0.31f)
                metal.tri(sx, cy, 0f, sx, cy + s1 * fr, c1 * fr, sx, cy + s0 * fr, c0 * fr, 1, 0.22f, 0.25f, 0.29f)
            }
            // Central iron drive axle stub
            val ar = 0.22f
            metal.quad(-halfW - 0.34f, cy + s0 * ar, c0 * ar, halfW + 0.34f, cy + s0 * ar, c0 * ar, halfW + 0.34f, cy + s1 * ar, c1 * ar, -halfW - 0.34f, cy + s1 * ar, c1 * ar, 1, 0.28f, 0.31f, 0.36f)
        }

        // Twin thick 3D oak shroud rims + 20 curved overshot water-catching buckets + forged iron straps & bolts!
        for (i in 0 until segs) {
            val a0 = i.toFloat() / segs * TWO_PI
            val a1 = (i + 1).toFloat() / segs * TWO_PI
            val aMid = a0 + (a1 - a0) * 0.55f
            val y0o = cy + sin(a0) * rOut; val z0o = cos(a0) * rOut
            val y1o = cy + sin(a1) * rOut; val z1o = cos(a1) * rOut
            val y0i = cy + sin(a0) * rIn; val z0i = cos(a0) * rIn
            val y1i = cy + sin(a1) * rIn; val z1i = cos(a1) * rIn
            val ym = cy + sin(aMid) * rMid; val zm = cos(aMid) * rMid

            // Thick 3D oak side shroud walls (outer & inner faces + radial rim edge)
            for (side in floatArrayOf(-1f, 1f)) {
                val xOut = side * halfW
                val xIn = side * (halfW - rimThick)
                wood.quad(xOut, y0i, z0i, xOut, y0o, z0o, xOut, y1o, z1o, xOut, y1i, z1i, 1, 0.62f, 0.44f, 0.26f)
                wood.quad(xIn, y0o, z0o, xIn, y0i, z0i, xIn, y1i, z1i, xIn, y1o, z1o, 1, 0.54f, 0.38f, 0.22f)
                // Forged iron outer shroud tire band
                metal.quad(xIn, y0o, z0o, xOut, y0o, z0o, xOut, y1o, z1o, xIn, y1o, z1o, 1, 0.24f, 0.27f, 0.31f)
                wood.quad(xOut, y0i, z0i, xIn, y0i, z0i, xIn, y1i, z1i, xOut, y1i, z1i, 1, 0.48f, 0.34f, 0.20f)
                // Riveted iron splice strap plate & bolt head on outer shroud
                val xStrap = side * (halfW + 0.015f)
                metal.box(xStrap - 0.012f, ym - 0.055f, zm - 0.055f, xStrap + 0.012f, ym + 0.055f, zm + 0.055f, 1, 0.28f, 0.31f, 0.36f)
            }

            // Solid oak inner sole drum backing the 20 buckets
            val xSpan = halfW - rimThick
            wood.quad(-xSpan, y0i, z0i, xSpan, y0i, z0i, xSpan, y1i, z1i, -xSpan, y1i, z1i, 1, 0.52f, 0.36f, 0.22f)
            wood.quad(xSpan, y0i, z0i, -xSpan, y0i, z0i, -xSpan, y1i, z1i, xSpan, y1i, z1i, 1, 0.44f, 0.30f, 0.18f)

            // Angled two-plane overshot oak bucket paddle (elbow board + scooping front lip!)
            val yLip = cy + sin(a0 + 0.20f) * rOut; val zLip = cos(a0 + 0.20f) * rOut
            val yElb = cy + sin(a0 + 0.05f) * rMid; val zElb = cos(a0 + 0.05f) * rMid
            wood.quad(-xSpan, y0i, z0i, xSpan, y0i, z0i, xSpan, yElb, zElb, -xSpan, yElb, zElb, 1, 0.66f, 0.46f, 0.28f)
            wood.quad(xSpan, y0i, z0i, -xSpan, y0i, z0i, -xSpan, yElb, zElb, xSpan, yElb, zElb, 1, 0.56f, 0.38f, 0.22f)
            wood.quad(-xSpan, yElb, zElb, xSpan, yElb, zElb, xSpan, yLip, zLip, -xSpan, yLip, zLip, 1, 0.70f, 0.50f, 0.30f)
            wood.quad(xSpan, yElb, zElb, -xSpan, yElb, zElb, -xSpan, yLip, zLip, xSpan, yLip, zLip, 1, 0.58f, 0.40f, 0.24f)
            // Forged iron edge reinforcement strip along each bucket lip
            metal.quad(-xSpan, yLip - 0.02f, zLip - 0.02f, xSpan, yLip - 0.02f, zLip - 0.02f, xSpan, yLip + 0.02f, zLip + 0.02f, -xSpan, yLip + 0.02f, zLip + 0.02f, 1, 0.26f, 0.29f, 0.34f)
        }

        // 8 Heavy 3D Boxed Radial Oak Spokes on BOTH faces + diagonal bracing struts!
        for (s in 0 until 8) {
            val a = s.toFloat() / 8f * TWO_PI
            val aNext = (s + 1).toFloat() / 8f * TWO_PI
            val dy = sin(a); val dz = cos(a)
            val dyN = sin(aNext); val dzN = cos(aNext)
            for (sx in floatArrayOf(-halfW + 0.11f, halfW - 0.11f)) {
                wood.strut(sx, cy, 0f, sx, cy + dy * (rIn + 0.06f), dz * (rIn + 0.06f), 0.055f, 0.095f, 1, 0.58f, 0.40f, 0.24f)
                // Inner octagonal bracing chord linking adjacent spokes
                wood.strut(
                    sx, cy + dy * 1.18f, dz * 1.18f,
                    sx, cy + dyN * 1.18f, dzN * 1.18f,
                    0.042f, 0.060f, 1, 0.54f, 0.37f, 0.22f
                )
            }
            // Transverse oak tie-bar bracing front & rear spokes together
            wood.box(-halfW + 0.12f, cy + dy * 1.45f - 0.04f, dz * 1.45f - 0.04f, halfW - 0.12f, cy + dy * 1.45f + 0.04f, dz * 1.45f + 0.04f, 1, 0.52f, 0.36f, 0.22f)
        }

        return SawmillWheelMesh(wood.toArray(), metal.toArray())
    }

    // =========================================================================
    // LIVING ANIMATED SAWMILL SAWYERS & LUMBERJACKS (1.76m Photorealistic Humans)
    // =========================================================================

    fun buildSawmillWorkerUnitMesh(): SawmillWorkerUnitMesh {
        val body = DynPartBuf()
        val coat = DynPartBuf()
        val metal = DynPartBuf()

        val skinR = 0.88f; val skinG = 0.70f; val skinB = 0.56f
        val bootR = 0.24f; val bootG = 0.16f; val bootB = 0.11f
        val trouserR = 0.30f; val trouserG = 0.27f; val trouserB = 0.24f
        val apronR = 0.40f; val apronG = 0.26f; val apronB = 0.16f
        val hairR = 0.24f; val hairG = 0.16f; val hairB = 0.10f

        // Bone 0: Laced Logging Boots with Treads & Rolled-Cuff Work Trousers (clean L/R split for 3-joint gait!)
        for (side in floatArrayOf(1f, -1f)) {
            val lx = side * 0.108f
            // Heavy boot sole & rounded leather toe cap
            body.box(lx - 0.058f, 0.0f, -0.055f, lx + 0.058f, 0.028f, 0.155f, 0, bootR * 0.72f, bootG * 0.72f, bootB * 0.72f)
            body.sphere(lx, 0.052f, 0.046f, 0.058f, 0.044f, 0.114f, 4, 8, 0, bootR, bootG, bootB)
            body.loft(
                arrayOf(
                    floatArrayOf(lx, 0.05f, 0f, 0.058f, 0.064f),
                    floatArrayOf(lx, 0.34f, -0.006f, 0.072f, 0.075f)
                ),
                9, 0, bootR * 1.08f, bootG * 1.08f, bootB * 1.08f
            )
            // Rolled trouser cuff lip above boot shaft
            body.loft(
                arrayOf(
                    floatArrayOf(lx, 0.32f, -0.005f, 0.080f, 0.084f),
                    floatArrayOf(lx, 0.38f, -0.004f, 0.078f, 0.082f)
                ),
                9, 0, trouserR * 0.86f, trouserG * 0.86f, trouserB * 0.86f
            )
            body.loft(
                arrayOf(
                    floatArrayOf(lx, 0.37f, -0.004f, 0.074f, 0.078f),
                    floatArrayOf(lx, 0.54f, 0.006f, 0.081f, 0.085f),
                    floatArrayOf(lx * 0.85f, 0.89f, 0f, 0.096f, 0.098f)
                ),
                10, 0, trouserR, trouserG, trouserB
            )
        }

        // Bone 1: Flannel Lumberjack Shirt (coatVerts), Thick Leather Carpenter's Apron, Brass Belt Buckle, Sculpted Head & Ribbed Knit Cap
        coat.loft(
            arrayOf(
                floatArrayOf(0f, 0.82f, 0f, 0.184f, 0.134f),
                floatArrayOf(0f, 1.04f, 0.006f, 0.194f, 0.142f),
                floatArrayOf(0f, 1.24f, 0.014f, 0.226f, 0.154f),
                floatArrayOf(0f, 1.40f, 0.008f, 0.240f, 0.144f),
                floatArrayOf(0f, 1.45f, 0.002f, 0.148f, 0.112f)
            ),
            12, 1, 0.94f, 0.94f, 0.94f
        )
        // Front leather sawyer's work apron + waist belt + gleaming brass buckle + shoulder suspenders
        body.box(-0.155f, 0.72f, 0.120f, 0.155f, 1.28f, 0.162f, 1, apronR, apronG, apronB)
        body.box(-0.196f, 0.85f, -0.142f, 0.196f, 0.93f, 0.168f, 1, 0.26f, 0.18f, 0.12f)
        metal.box(-0.042f, 0.855f, 0.160f, 0.042f, 0.925f, 0.182f, 1, 0.88f, 0.72f, 0.30f)
        body.box(-0.122f, 0.92f, -0.148f, -0.076f, 1.42f, 0.154f, 1, 0.28f, 0.19f, 0.12f)
        body.box(0.076f, 0.92f, -0.148f, 0.122f, 1.42f, 0.154f, 1, 0.28f, 0.19f, 0.12f)
        // Sculpted neck, head, ears, nose, brows, beard & eyes
        body.loft(
            arrayOf(
                floatArrayOf(0f, 1.43f, 0.006f, 0.060f, 0.062f),
                floatArrayOf(0f, 1.52f, 0.008f, 0.055f, 0.057f)
            ),
            8, 1, skinR * 0.95f, skinG * 0.94f, skinB * 0.92f
        )
        body.sphere(0f, 1.615f, 0.010f, 0.096f, 0.114f, 0.106f, 6, 12, 1, skinR, skinG, skinB)
        body.sphere(0f, 1.602f, 0.115f, 0.018f, 0.026f, 0.022f, 3, 6, 1, skinR, skinG * 0.96f, skinB * 0.94f)
        body.sphere(0f, 1.535f, 0.072f, 0.062f, 0.048f, 0.052f, 4, 7, 1, hairR, hairG, hairB)
        for (es in floatArrayOf(1f, -1f)) {
            body.sphere(es * 0.098f, 1.612f, 0.006f, 0.016f, 0.028f, 0.018f, 3, 5, 1, skinR * 0.94f, skinG * 0.92f, skinB * 0.90f)
            body.sphere(es * 0.036f, 1.625f, 0.096f, 0.016f, 0.012f, 0.010f, 3, 5, 1, 0.96f, 0.96f, 0.95f)
            metal.sphere(es * 0.036f, 1.625f, 0.103f, 0.009f, 0.009f, 0.007f, 3, 5, 1, 0.12f, 0.10f, 0.10f)
            body.box(es * 0.018f, 1.642f, 0.092f, es * 0.056f, 1.654f, 0.108f, 1, hairR, hairG, hairB)
        }
        // Ribbed wool logger beanie with thick folded brim cuff
        body.loft(
            arrayOf(
                floatArrayOf(0f, 1.664f, 0.004f, 0.114f, 0.120f),
                floatArrayOf(0f, 1.702f, 0.000f, 0.112f, 0.118f)
            ),
            12, 1, 0.68f, 0.18f, 0.16f
        )
        body.loft(
            arrayOf(
                floatArrayOf(0f, 1.696f, 0.000f, 0.104f, 0.110f),
                floatArrayOf(0f, 1.755f, -0.008f, 0.092f, 0.098f),
                floatArrayOf(0f, 1.805f, -0.018f, 0.042f, 0.045f)
            ),
            12, 1, 0.78f, 0.22f, 0.20f
        )

        // Bone 2 (Left Arm) & Bone 3 (Right Arm + Master Carpenter's Steel Crosscut Handsaw!)
        for (idx in 0 until 2) {
            val isLeft = (idx == 0)
            val bone = if (isLeft) 2 else 3
            val ax = if (isLeft) 0.228f else -0.228f
            coat.sphere(ax, 1.370f, 0.005f, 0.072f, 0.072f, 0.072f, 4, 8, bone, 0.94f, 0.94f, 0.94f)
            coat.loft(
                arrayOf(
                    floatArrayOf(ax, 1.36f, 0.005f, 0.068f, 0.070f),
                    floatArrayOf(ax * 1.05f, 1.18f, 0.014f, 0.062f, 0.064f)
                ),
                8, bone, 0.92f, 0.92f, 0.92f
            )
            body.loft(
                arrayOf(
                    floatArrayOf(ax * 1.05f, 1.18f, 0.014f, 0.052f, 0.054f),
                    floatArrayOf(ax * 1.09f, 0.92f, 0.042f, 0.045f, 0.048f)
                ),
                8, bone, skinR, skinG, skinB
            )
            body.sphere(ax * 1.10f, 0.865f, 0.052f, 0.038f, 0.056f, 0.044f, 4, 6, bone, skinR, skinG, skinB)
        }
        // Detailed Carpenter's Crosscut Hand Saw with oak grip, brass rivets & tapered gleaming steel blade!
        val sx = -0.250f; val sy = 0.88f; val sz = 0.07f
        body.box(sx - 0.024f, sy - 0.048f, sz - 0.045f, sx + 0.024f, sy + 0.052f, sz + 0.145f, 3, 0.56f, 0.36f, 0.20f)
        metal.box(sx - 0.028f, sy - 0.012f, sz + 0.06f, sx + 0.028f, sy + 0.016f, sz + 0.11f, 3, 0.88f, 0.72f, 0.30f)
        // Tapered steel saw blade + brass spine rib
        metal.quad(sx + 0.008f, sy - 0.062f, sz + 0.13f, sx + 0.008f, sy + 0.048f, sz + 0.13f, sx + 0.008f, sy + 0.034f, sz + 0.68f, sx + 0.008f, sy - 0.028f, sz + 0.68f, 3, 0.80f, 0.84f, 0.90f)
        metal.quad(sx - 0.008f, sy + 0.048f, sz + 0.13f, sx - 0.008f, sy - 0.062f, sz + 0.13f, sx - 0.008f, sy - 0.028f, sz + 0.68f, sx - 0.008f, sy + 0.034f, sz + 0.68f, 3, 0.74f, 0.78f, 0.84f)
        metal.box(sx - 0.014f, sy + 0.032f, sz + 0.13f, sx + 0.014f, sy + 0.054f, sz + 0.68f, 3, 0.82f, 0.66f, 0.28f)

        return SawmillWorkerUnitMesh(body.toArray(), coat.toArray(), metal.toArray())
    }
}
