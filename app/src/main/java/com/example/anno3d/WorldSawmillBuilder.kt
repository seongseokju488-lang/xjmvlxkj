package com.example.anno3d

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class WorldSawmillData(
    val matChunks: List<WorldMatChunk>,
    val shadowVerts: FloatArray,
    val waterVerts: FloatArray
)

data class SawmillWheelMesh(
    val woodVerts: FloatArray,
    val metalVerts: FloatArray
)

data class SawmillWorkerUnitMesh(
    val bodyVerts: FloatArray,
    val coatVerts: FloatArray,
    val metalVerts: FloatArray
)

enum class SawmillWorkerRole {
    CROSSCUT_SAWYER,
    LOG_CHOPPER,
    LUMBER_HAULER
}

data class SawmillWorkerActor(
    val role: SawmillWorkerRole,
    val homeLx: Float,
    val homeLz: Float,
    val faceYaw: Float,
    val shirtR: Float,
    val shirtG: Float,
    val shirtB: Float,
    val phaseOffset: Float,
    val loopIndex: Int
)

/**
 * Ultra-Detailed Anno 1800 Water-Powered Timber Sawmill & Lumberyard ("아노 제재소")
 * Located at (SAWMILL_X = -152, SAWMILL_Z = -102) in the NW Timber Valley,
 * strictly outside the locked ±72 x ±62 village, connected to the Siege Workshop & Smelter.
 *
 * Features:
 * - 41m x 33m golden sawdust-dusted lumberyard with rustic log fences & monumental timber gate arches
 * - Grand Open-Sided Timber-Framed Water-Powered Sawmill Hall with reciprocating vertical gang-saw frame,
 *   wheeled log carriage slicing a massive stripped pine trunk into fresh golden planks
 * - Stone Millrace Flume Canal & Timber-Soaking Log Pond (animated shimmering waterVerts) with floating logs
 *   and a Giant 16-Paddle Real-Time Spinning Oak Waterwheel (SawmillWheelMesh rotating via MAIN_VS!)
 * - Tall A-Frame Timber Derrick Crane hoisting a pine trunk, 3 huge raw log pyramids, 4 stickered golden
 *   plank drying stacks, sawdust mounds, 2 sawhorses & a 4-wheeled long-bed Lumber Dray Wagon
 * - 6 Animated Photorealistic 1.76m Sawyers & Lumberjacks (sawing logs, chopping timber, hauling planks)
 */
object WorldSawmillBuilder {

    private const val VERTEX_FLOATS = 11
    private const val TWO_PI = (PI * 2.0).toFloat()
    private const val MAX_VERTS_PER_CHUNK = 24000

    // Exact local center of the real-time spinning Giant Oak Waterwheel inside the East Millrace Flume!
    const val WHEEL_LOCAL_X = 9.55f
    const val WHEEL_LOCAL_Z = -7.60f
    const val WHEEL_HUB_Y_OFFSET = 2.05f

    private fun lin(c: Float): Float = c.coerceIn(0f, 1f).pow(2.2f)

    internal fun renderedTerrainY(px: Float, pz: Float): Float =
        WorldMilitaryBarracksBuilder.renderedTerrainY(px, pz)

    private class SawmillMeshBuilder(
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

        private val buckets = ArrayList<Bucket>(18)
        private val finishedChunks = ArrayList<WorldMatChunk>(24)
        private var shadowArr = FloatArray(1024 * 3)
        private var shadowSize = 0
        private var waterArr = FloatArray(128 * 5)
        private var waterSize = 0

        fun gy(lx: Float, lz: Float): Float = renderedTerrainY(ox + lx, oz + lz)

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

        fun addBox(
            mat: MatId,
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            r: Float = 1f, g: Float = 1f, b: Float = 1f,
            uvScale: Float = 0.5f,
            custom: CustomWorldMat = CustomWorldMat.NONE
        ) {
            val w = abs(x1 - x0); val h = abs(y1 - y0); val d = abs(z1 - z0)
            addQuad(mat, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 0f, 0f, w * uvScale, h * uvScale, r, g, b, custom)
            addQuad(mat, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 0f, 0f, w * uvScale, h * uvScale, r * 0.92f, g * 0.92f, b * 0.92f, custom)
            addQuad(mat, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, 0f, 0f, d * uvScale, h * uvScale, r * 0.95f, g * 0.95f, b * 0.95f, custom)
            addQuad(mat, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, 0f, 0f, d * uvScale, h * uvScale, r * 0.90f, g * 0.90f, b * 0.90f, custom)
            addQuad(mat, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, 0f, 0f, w * uvScale, d * uvScale, r * 1.04f, g * 1.04f, b * 1.04f, custom)
        }

        fun addCylinder(
            mat: MatId,
            cx: Float, y0: Float, cz: Float,
            rBot: Float, rTop: Float, h: Float,
            segs: Int = 8,
            r: Float = 1f, g: Float = 1f, b: Float = 1f,
            custom: CustomWorldMat = CustomWorldMat.NONE,
            capTop: Boolean = true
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
                        r * 1.03f, g * 1.03f, b * 1.03f, custom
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
                    addTri(mat, x1, y1, z1, x1 + nx0 * rad1, y1 + ny0 * rad1, z1 + nz0 * rad1, x1 + nx1 * rad1, y1 + ny1 * rad1, z1 + nz1 * rad1, 0.5f, 0.5f, 1f, 0.5f, 0.5f, 1f, 0.96f, 0.86f, 0.66f, custom)
                    addTri(mat, x0, y0, z0, x0 + nx1 * rad0, y0 + ny1 * rad0, z0 + nz1 * rad0, x0 + nx0 * rad0, y0 + ny0 * rad0, z0 + nz0 * rad0, 0.5f, 0.5f, 1f, 0.5f, 0.5f, 1f, 0.94f, 0.84f, 0.64f, custom)
                }
            }
        }

        fun addSphere(
            mat: MatId,
            cx: Float, cy: Float, cz: Float,
            rx: Float, ry: Float, rz: Float,
            stacks: Int = 4, slices: Int = 7,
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

        fun addWaterRect(x0: Float, z0: Float, x1: Float, z1: Float, wy: Float) {
            val need = waterSize + 30
            if (need > waterArr.size) waterArr = waterArr.copyOf(max(waterArr.size * 2, need))
            fun push(px: Float, pz: Float, u: Float, v: Float) {
                waterArr[waterSize++] = ox + px
                waterArr[waterSize++] = wy
                waterArr[waterSize++] = oz + pz
                waterArr[waterSize++] = u
                waterArr[waterSize++] = v
            }
            push(x0, z1, 0f, 1f); push(x1, z1, 1f, 1f); push(x1, z0, 1f, 0f)
            push(x0, z1, 0f, 1f); push(x1, z0, 1f, 0f); push(x0, z0, 0f, 0f)
        }

        fun addShadowBlob(lx: Float, lz: Float, rx: Float, rz: Float) {
            val segs = 10
            val need = shadowSize + segs * 9
            if (need > shadowArr.size) shadowArr = shadowArr.copyOf(max(shadowArr.size * 2, need))
            val cy = gy(lx, lz) + 0.048f
            for (i in 0 until segs) {
                val a0 = i.toFloat() / segs * TWO_PI
                val a1 = (i + 1).toFloat() / segs * TWO_PI
                val x0 = lx + cos(a0) * rx; val z0 = lz + sin(a0) * rz
                val x1 = lx + cos(a1) * rx; val z1 = lz + sin(a1) * rz
                shadowArr[shadowSize++] = ox + lx; shadowArr[shadowSize++] = cy; shadowArr[shadowSize++] = oz + lz
                shadowArr[shadowSize++] = ox + x1; shadowArr[shadowSize++] = gy(x1, z1) + 0.048f; shadowArr[shadowSize++] = oz + z1
                shadowArr[shadowSize++] = ox + x0; shadowArr[shadowSize++] = gy(x0, z0) + 0.048f; shadowArr[shadowSize++] = oz + z0
            }
        }

        fun addSpokedWheel(cx: Float, cy: Float, cz: Float, radius: Float, thickness: Float, spokes: Int = 8) {
            val innerR = radius * 0.84f
            val halfT = thickness * 0.5f
            addBeam(MatId.TIMBER_DARK, cx - halfT * 1.45f, cy, cz, cx + halfT * 1.45f, cy, cz, radius * 0.21f, radius * 0.21f, 8, 0.82f, 0.72f, 0.60f, capEnds = true)
            val rimSegs = 10
            for (i in 0 until rimSegs) {
                val a0 = i.toFloat() / rimSegs * TWO_PI
                val a1 = (i + 1).toFloat() / rimSegs * TWO_PI
                val y0 = cy + sin(a0) * radius; val z0 = cz + cos(a0) * radius
                val y1 = cy + sin(a1) * radius; val z1 = cz + cos(a1) * radius
                val iy0 = cy + sin(a0) * innerR; val iz0 = cz + cos(a0) * innerR
                val iy1 = cy + sin(a1) * innerR; val iz1 = cz + cos(a1) * innerR
                addQuad(MatId.CANVAS_COLOR, cx - halfT, y0, z0, cx + halfT, y0, z0, cx + halfT, y1, z1, cx - halfT, y1, z1, 0f, 0f, 1f, 1f, 0.22f, 0.24f, 0.28f)
                addQuad(MatId.TIMBER_BARN, cx + halfT, iy0, iz0, cx + halfT, y0, z0, cx + halfT, y1, z1, cx + halfT, iy1, iz1, 0f, 0f, 1f, 1f, 0.90f, 0.80f, 0.66f)
                addQuad(MatId.TIMBER_BARN, cx - halfT, y0, z0, cx - halfT, iy0, iz0, cx - halfT, iy1, iz1, cx - halfT, y1, z1, 0f, 0f, 1f, 1f, 0.82f, 0.72f, 0.60f)
            }
            for (s in 0 until spokes) {
                val ang = s.toFloat() / spokes * TWO_PI
                addBeam(MatId.TIMBER_BARN, cx, cy, cz, cx, cy + sin(ang) * innerR, cz + cos(ang) * innerR, radius * 0.06f, radius * 0.05f, 5, 0.90f, 0.80f, 0.66f)
            }
        }

        fun addRawLogPyramid(cx: Float, cz: Float, logLen: Float = 4.6f, baseCount: Int = 5) {
            val y0 = gy(cx, cz) + 0.05f
            val rLog = 0.27f
            // Heavy oak retaining chocks on both ends
            addBox(MatId.TIMBER_DARK, cx - logLen * 0.45f, y0, cz - baseCount * rLog - 0.15f, cx + logLen * 0.45f, y0 + 0.28f, cz - baseCount * rLog + 0.05f, 0.72f, 0.62f, 0.50f)
            addBox(MatId.TIMBER_DARK, cx - logLen * 0.45f, y0, cz + baseCount * rLog - 0.05f, cx + logLen * 0.45f, y0 + 0.28f, cz + baseCount * rLog + 0.15f, 0.72f, 0.62f, 0.50f)
            for (layer in 0 until 3) {
                val count = max(1, baseCount - layer)
                val ly = y0 + rLog + layer * (rLog * 1.72f)
                val startZ = cz - (count - 1) * rLog
                for (i in 0 until count) {
                    val lz = startZ + i * (rLog * 2.02f)
                    addBeam(MatId.TREE_BARK, cx - logLen * 0.5f, ly, lz, cx + logLen * 0.5f, ly, lz, rLog, rLog * 0.94f, 7, 0.80f, 0.68f, 0.56f, capEnds = true)
                }
            }
            addShadowBlob(cx, cz, logLen * 0.58f, baseCount * rLog + 0.5f)
        }

        fun addSawnPlankStack(cx: Float, cz: Float, len: Float = 4.2f, layers: Int = 6) {
            val y0 = gy(cx, cz) + 0.05f
            // Ground timber skids
            addBox(MatId.TIMBER_DARK, cx - len * 0.40f, y0, cz - 0.95f, cx - len * 0.34f, y0 + 0.18f, cz + 0.95f, 0.74f, 0.64f, 0.52f)
            addBox(MatId.TIMBER_DARK, cx + len * 0.34f, y0, cz - 0.95f, cx + len * 0.40f, y0 + 0.18f, cz + 0.95f, 0.74f, 0.64f, 0.52f)
            // Air-dried stickered stacks of fresh golden sawn timber planks!
            for (l in 0 until layers) {
                val ly = y0 + 0.18f + l * 0.21f
                addBox(MatId.TIMBER_BARN, cx - len * 0.5f, ly, cz - 0.86f, cx + len * 0.5f, ly + 0.13f, cz + 0.86f, 0.98f, 0.86f, 0.62f, 0.5f)
                // Cross drying stickers between plank courses
                if (l < layers - 1) {
                    addBox(MatId.TIMBER_DARK, cx - len * 0.36f, ly + 0.13f, cz - 0.84f, cx - len * 0.31f, ly + 0.21f, cz + 0.84f, 0.80f, 0.70f, 0.56f)
                    addBox(MatId.TIMBER_DARK, cx + len * 0.31f, ly + 0.13f, cz - 0.84f, cx + len * 0.36f, ly + 0.21f, cz + 0.84f, 0.80f, 0.70f, 0.56f)
                }
            }
            addShadowBlob(cx, cz, len * 0.56f, 1.35f)
        }

        fun addSawhorse(cx: Float, cz: Float) {
            val y0 = gy(cx, cz) + 0.05f
            for (endX in floatArrayOf(-0.92f, 0.92f)) {
                addBeam(MatId.TIMBER_DARK, cx + endX, y0, cz - 0.42f, cx + endX, y0 + 0.86f, cz, 0.055f, 0.05f, 5, 0.80f, 0.70f, 0.56f)
                addBeam(MatId.TIMBER_DARK, cx + endX, y0, cz + 0.42f, cx + endX, y0 + 0.86f, cz, 0.055f, 0.05f, 5, 0.80f, 0.70f, 0.56f)
            }
            addBeam(MatId.TIMBER_BARN, cx - 1.15f, y0 + 0.86f, cz, cx + 1.15f, y0 + 0.86f, cz, 0.065f, 0.065f, 5, 0.90f, 0.80f, 0.64f)
            // Freshly debarked timber log resting across the sawhorse ready to be sawn!
            addBeam(MatId.TREE_BARK, cx - 1.55f, y0 + 1.04f, cz, cx + 1.55f, y0 + 1.04f, cz, 0.19f, 0.18f, 7, 0.88f, 0.76f, 0.58f, capEnds = true)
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

    fun buildSawmill(): WorldSawmillData {
        val m = SawmillMeshBuilder(WorldGeography.SAWMILL_X, WorldGeography.SAWMILL_Z)

        // 1. Sawdust-Strewn Timber Yard, Log Fences & Monumental Timber Entrance Arches
        buildLumberyardAndGates(m)

        // 2. Grand Open-Sided Water-Powered Sawmill Hall + Reciprocating Gang-Saw Frame & Log Carriage
        buildWaterPoweredSawmillHall(m)

        // 3. Stone Millrace Flume Canal & Timber-Soaking Log Pond (animated waterVerts + floating pine logs!)
        buildMillraceAndLogPond(m)

        // 4. Timber Hoist Derrick Crane, Raw Log Pyramids, Sawn Plank Stacks, Sawhorses & Lumber Wagon
        buildCraneLogStacksAndWagon(m)

        return m.build()
    }

    private fun buildLumberyardAndGates(m: SawmillMeshBuilder) {
        // Packed logging earth yard across 41m x 33m
        m.addTerrainPatch(MatId.DIRT_ROAD, CustomWorldMat.NONE, -21.2f, -17.0f, 21.2f, 17.0f, 12, 10, 0.036f, 0.26f, 0.76f, 0.66f, 0.52f)
        // Fresh golden wood-shaving sawdust pads around the Sawmill Hall & sawhorses!
        m.addTerrainPatch(MatId.DIRT_ROAD, CustomWorldMat.STABLE_SAND, -9.8f, -11.6f, 8.2f, 2.2f, 6, 5, 0.056f, 0.36f, 0.96f, 0.84f, 0.54f)
        m.addTerrainPatch(MatId.DIRT_ROAD, CustomWorldMat.STABLE_SAND, -5.5f, 3.0f, 7.5f, 8.5f, 5, 3, 0.052f, 0.36f, 0.94f, 0.82f, 0.52f)

        // Rustic heavy timber post-and-rail log perimeter fencing
        fun logFence(x0: Float, z0: Float, x1: Float, z1: Float) {
            val isHoriz = abs(x1 - x0) > abs(z1 - z0)
            val yMid = m.gy((x0 + x1) * 0.5f, (z0 + z1) * 0.5f)
            if (isHoriz) {
                val mz = (z0 + z1) * 0.5f
                m.addBeam(MatId.TIMBER_DARK, x0, yMid + 0.55f, mz, x1, yMid + 0.55f, mz, 0.075f, 0.075f, 5, 0.80f, 0.70f, 0.56f)
                m.addBeam(MatId.TIMBER_DARK, x0, yMid + 1.15f, mz, x1, yMid + 1.15f, mz, 0.075f, 0.075f, 5, 0.82f, 0.72f, 0.58f)
                val posts = max(2, (abs(x1 - x0) / 3.6f).toInt())
                for (p in 0..posts) {
                    val px = x0 + (x1 - x0) * (p.toFloat() / posts)
                    m.addCylinder(MatId.TREE_BARK, px, m.gy(px, mz) - 0.08f, mz, 0.12f, 0.11f, 1.48f, 6, 0.78f, 0.68f, 0.54f)
                }
            } else {
                val mx = (x0 + x1) * 0.5f
                m.addBeam(MatId.TIMBER_DARK, mx, yMid + 0.55f, z0, mx, yMid + 0.55f, z1, 0.075f, 0.075f, 5, 0.80f, 0.70f, 0.56f)
                m.addBeam(MatId.TIMBER_DARK, mx, yMid + 1.15f, z0, mx, yMid + 1.15f, z1, 0.075f, 0.075f, 5, 0.82f, 0.72f, 0.58f)
                val posts = max(2, (abs(z1 - z0) / 3.6f).toInt())
                for (p in 0..posts) {
                    val pz = z0 + (z1 - z0) * (p.toFloat() / posts)
                    m.addCylinder(MatId.TREE_BARK, mx, m.gy(mx, pz) - 0.08f, pz, 0.12f, 0.11f, 1.48f, 6, 0.78f, 0.68f, 0.54f)
                }
            }
        }
        logFence(-20.8f, -16.4f, 20.8f, -16.4f) // North
        logFence(-20.8f, -16.4f, -20.8f, 16.4f) // West
        // South fence broken cleanly for South Haulage Gate (x: -3.0..+3.0)
        logFence(-20.8f, 16.4f, -3.1f, 16.4f)
        logFence(3.1f, 16.4f, 20.8f, 16.4f)
        // East fence broken cleanly for East Lumber Gate (z: -3.0..+3.0)
        logFence(20.8f, -16.4f, 20.8f, -3.1f)
        logFence(20.8f, 3.1f, 20.8f, 16.4f)

        // Monumental Heavy Log-Arch East Lumber Entrance Gate at (lx = +20.8, lz = 0.0)!
        val gx = 20.8f; val gy = m.gy(gx, 0f)
        for (sign in floatArrayOf(-1f, 1f)) {
            val pz = sign * 3.05f
            m.addCylinder(MatId.TREE_BARK, gx, gy - 0.12f, pz, 0.28f, 0.24f, 4.35f, 8, 0.78f, 0.66f, 0.52f)
            m.addBeam(MatId.TIMBER_DARK, gx, gy + 2.85f, pz, gx, gy + 4.05f, pz - sign * 1.15f, 0.14f, 0.12f, 5, 0.80f, 0.68f, 0.54f)
        }
        m.addBeam(MatId.TREE_BARK, gx, gy + 4.18f, -3.55f, gx, gy + 4.18f, 3.55f, 0.24f, 0.24f, 8, 0.82f, 0.70f, 0.56f, capEnds = true)
        // Pitched wood-shingle gatehouse roof hood over the East Log Gate!
        m.addQuad(MatId.ROOF_TERRACOTTA, gx + 0.75f, gy + 4.25f, -3.75f, gx + 0.75f, gy + 4.25f, 3.75f, gx, gy + 5.15f, 3.75f, gx, gy + 5.15f, -3.75f, 0f, 0f, 3f, 1f, 0.84f, 0.58f, 0.38f)
        m.addQuad(MatId.ROOF_TERRACOTTA, gx - 0.75f, gy + 4.25f, 3.75f, gx - 0.75f, gy + 4.25f, -3.75f, gx, gy + 5.15f, -3.75f, gx, gy + 5.15f, 3.75f, 0f, 0f, 3f, 1f, 0.78f, 0.54f, 0.34f)
    }

    private fun buildWaterPoweredSawmillHall(m: SawmillMeshBuilder) {
        val x0 = -8.4f; val x1 = 8.4f
        val z0 = -12.0f; val z1 = -3.2f
        val zMid = (z0 + z1) * 0.5f
        val y0 = m.gy(0f, zMid) + 0.05f
        val yDeck = y0 + 0.72f
        val yEave = y0 + 5.15f
        val yRidge = y0 + 8.45f

        m.addShadowBlob(0f, zMid + 0.6f, 9.6f, 5.4f)

        // Heavy dressed-stone foundation & raised timber sawing floor deck
        m.addBox(MatId.STONE_LIGHT, x0 - 0.2f, y0 - 0.18f, z0 - 0.2f, x1 + 0.2f, yDeck - 0.12f, z1 + 0.2f, 0.82f, 0.80f, 0.74f, 0.4f)
        m.addBox(MatId.TIMBER_BARN, x0 - 0.1f, yDeck - 0.12f, z0 - 0.1f, x1 + 0.1f, yDeck, z1 + 0.1f, 0.92f, 0.80f, 0.62f, 0.4f)

        // Enclosed West Workshop Office & Gear-House Bay (x: -8.4..-2.8) + Open-Sided Sawing Shed (x: -2.8..+8.4)!
        m.addBox(MatId.WALL_CREAM, x0, yDeck, z0, -2.8f, yEave, z1, 0.96f, 0.92f, 0.82f, 0.36f)
        m.addBox(MatId.TIMBER_DARK, -6.4f, yDeck + 1.15f, z1 + 0.02f, -4.8f, yDeck + 2.45f, z1 + 0.14f, 0.98f, 0.86f, 0.52f)
        // Open heavy timber shed columns on the East Sawing Floor so the spinning gang-saw & log carriage are clearly visible!
        val colXs = floatArrayOf(-2.8f, 0.9f, 4.6f, 8.2f)
        for (cx in colXs) {
            m.addCylinder(MatId.TIMBER_DARK, cx, yDeck, z0 + 0.25f, 0.18f, 0.16f, yEave - yDeck, 7, 0.78f, 0.66f, 0.52f)
            m.addCylinder(MatId.TIMBER_DARK, cx, yDeck, z1 - 0.25f, 0.18f, 0.16f, yEave - yDeck, 7, 0.78f, 0.66f, 0.52f)
            // Overhead roof tie beam + diagonal knee braces
            m.addBeam(MatId.TIMBER_DARK, cx, yEave - 0.22f, z0, cx, yEave - 0.22f, z1, 0.15f, 0.15f, 5, 0.78f, 0.66f, 0.52f)
            m.addBeam(MatId.TIMBER_DARK, cx, yEave - 1.35f, z1 - 0.25f, cx, yEave - 0.22f, z1 - 1.45f, 0.09f, 0.09f, 4, 0.80f, 0.68f, 0.54f)
        }
        // Horizontal longitudinal top roof beams
        m.addBeam(MatId.TIMBER_DARK, -2.9f, yEave - 0.12f, z1 - 0.25f, 8.3f, yEave - 0.12f, z1 - 0.25f, 0.15f, 0.15f, 5, 0.78f, 0.66f, 0.52f)
        m.addBeam(MatId.TIMBER_DARK, -2.9f, yEave - 0.12f, z0 + 0.25f, 8.3f, yEave - 0.12f, z0 + 0.25f, 0.15f, 0.15f, 5, 0.78f, 0.66f, 0.52f)

        // Steep Weathered Warm Terracotta / Cedar-Shingle Gable Roof + Raised Clerestory Ridge Cap!
        val rx0 = x0 - 0.72f; val rx1 = x1 + 0.95f
        val rzF = z1 + 0.88f; val rzB = z0 - 0.88f
        m.addQuad(MatId.ROOF_TERRACOTTA, rx0, yEave - 0.08f, rzF, rx1, yEave - 0.08f, rzF, rx1, yRidge, zMid, rx0, yRidge, zMid, 0f, 0f, 7f, 3f, 0.86f, 0.58f, 0.38f)
        m.addQuad(MatId.ROOF_TERRACOTTA, rx1, yEave - 0.08f, rzB, rx0, yEave - 0.08f, rzB, rx0, yRidge, zMid, rx1, yRidge, zMid, 0f, 0f, 7f, 3f, 0.80f, 0.54f, 0.34f)
        m.addTri(MatId.TIMBER_BARN, x0, yEave, z0, x0, yEave, z1, x0, yRidge, zMid, 0f, 0f, 3f, 0f, 1.5f, 2f, 0.84f, 0.72f, 0.56f)
        m.addTri(MatId.TIMBER_BARN, x1, yEave, z1, x1, yEave, z0, x1, yRidge, zMid, 0f, 0f, 3f, 0f, 1.5f, 2f, 0.86f, 0.74f, 0.58f)

        // Interior Mechanical Vertical Gang-Saw Frame & Log Carriage Track!
        val sawX = 3.2f
        // Twin steel log-carriage guide rails running from the front apron straight through the gang-saw!
        m.addBeam(MatId.CANVAS_COLOR, -1.8f, yDeck + 0.08f, zMid - 0.55f, 7.8f, yDeck + 0.08f, zMid - 0.55f, 0.045f, 0.045f, 4, 0.42f, 0.46f, 0.52f)
        m.addBeam(MatId.CANVAS_COLOR, -1.8f, yDeck + 0.08f, zMid + 0.55f, 7.8f, yDeck + 0.08f, zMid + 0.55f, 0.045f, 0.045f, 4, 0.42f, 0.46f, 0.52f)
        // Heavy Vertical Reciprocating Gang-Saw Frame with 3 gleaming steel saw blades!
        m.addBox(MatId.TIMBER_DARK, sawX - 0.16f, yDeck, zMid - 1.15f, sawX + 0.16f, yEave - 0.25f, zMid - 0.92f, 0.76f, 0.64f, 0.50f)
        m.addBox(MatId.TIMBER_DARK, sawX - 0.16f, yDeck, zMid + 0.92f, sawX + 0.16f, yEave - 0.25f, zMid + 1.15f, 0.76f, 0.64f, 0.50f)
        m.addBox(MatId.TIMBER_DARK, sawX - 0.20f, yDeck + 2.85f, zMid - 1.15f, sawX + 0.20f, yDeck + 3.12f, zMid + 1.15f, 0.80f, 0.68f, 0.54f)
        for (bi in -1..1) {
            val bz = zMid + bi * 0.24f
            m.addBox(MatId.CANVAS_COLOR, sawX - 0.04f, yDeck + 0.25f, bz - 0.015f, sawX + 0.08f, yDeck + 2.85f, bz + 0.015f, 0.78f, 0.82f, 0.88f)
        }
        // Massive stripped pine trunk clamped on the log carriage being sliced into fresh golden planks!
        m.addBeam(MatId.TREE_BARK, -1.2f, yDeck + 0.62f, zMid, sawX + 0.1f, yDeck + 0.62f, zMid, 0.36f, 0.35f, 9, 0.84f, 0.72f, 0.56f, capEnds = true)
        for (pi in -1..1) {
            val pz = zMid + pi * 0.24f
            m.addBox(MatId.TIMBER_BARN, sawX + 0.05f, yDeck + 0.30f, pz - 0.09f, 7.2f, yDeck + 0.94f, pz + 0.09f, 0.98f, 0.88f, 0.64f)
        }
        // Horizontal Oak Driveshaft connecting the Gang-Saw Crank straight out the East wall to the Giant Waterwheel hub!
        val wheelHubY = m.gy(WHEEL_LOCAL_X, WHEEL_LOCAL_Z) + WHEEL_HUB_Y_OFFSET
        m.addBeam(MatId.TIMBER_DARK, sawX, wheelHubY, WHEEL_LOCAL_Z, WHEEL_LOCAL_X + 0.65f, wheelHubY, WHEEL_LOCAL_Z, 0.22f, 0.22f, 8, 0.76f, 0.64f, 0.50f, capEnds = true)
    }

    private fun buildMillraceAndLogPond(m: SawmillMeshBuilder) {
        // Dressed-stone Millrace Waterwheel Flume Canal running along the East side of the Sawmill Hall (x: 8.6..11.6, z: -15.6..-1.0)
        // widening into a Timber-Soaking Log Pond at (x: 11.4..17.6, z: -14.8..-1.8)!
        val wy = m.gy(11.0f, -7.6f) + 0.38f
        val yBase = wy - 0.65f

        // Stone retaining flume walls framing the spinning Giant Waterwheel
        m.addBox(MatId.STONE_LIGHT, 8.45f, yBase, -15.6f, 8.88f, wy + 0.42f, -1.0f, 0.78f, 0.76f, 0.72f)
        m.addBox(MatId.STONE_LIGHT, 10.65f, yBase, -15.6f, 11.15f, wy + 0.32f, -10.8f, 0.78f, 0.76f, 0.72f)
        m.addBox(MatId.STONE_LIGHT, 10.65f, yBase, -4.4f, 11.15f, wy + 0.32f, -1.0f, 0.78f, 0.76f, 0.72f)
        // Stone rim around the adjacent Timber-Soaking Log Pond
        m.addBox(MatId.STONE_LIGHT, 10.8f, yBase, -15.6f, 17.8f, wy + 0.26f, -15.1f, 0.78f, 0.76f, 0.72f)
        m.addBox(MatId.STONE_LIGHT, 17.4f, yBase, -15.6f, 17.9f, wy + 0.26f, -1.0f, 0.78f, 0.76f, 0.72f)
        m.addBox(MatId.STONE_LIGHT, 8.45f, yBase, -1.45f, 17.9f, wy + 0.26f, -0.95f, 0.78f, 0.76f, 0.72f)
        // Dark riverbed stone floor under canal & log pond
        m.addBox(MatId.STONE_LIGHT, 8.8f, yBase, -15.2f, 17.5f, yBase + 0.24f, -1.4f, 0.38f, 0.48f, 0.52f)

        // Real animated shimmering turquoise/blue water surface flowing through the flume & log pond!
        m.addWaterRect(8.85f, -15.25f, 17.45f, -1.40f, wy)

        // Elevated Timber Millrace Aqueduct Chute pouring rushing water directly onto the Giant Waterwheel!
        val chuteY = wy + 1.85f
        m.addBox(MatId.TIMBER_DARK, 9.05f, chuteY, -15.5f, 10.15f, chuteY + 0.55f, -10.3f, 0.78f, 0.68f, 0.54f)
        m.addWaterRect(9.18f, -15.35f, 10.02f, -10.35f, chuteY + 0.48f)
        // Sparkling cascading water waterfall sheet splashing onto the waterwheel paddles!
        m.addQuad(MatId.CANVAS_COLOR, 9.22f, wy + 0.02f, -10.05f, 9.98f, wy + 0.02f, -10.05f, 9.98f, chuteY + 0.45f, -10.38f, 9.22f, chuteY + 0.45f, -10.38f, 0f, 0f, 1f, 2f, 0.80f, 0.94f, 1.00f)

        // 5 Floating Debarked Pine Logs soaking in the Shimmering Log Pond!
        val floatLogs = arrayOf(
            floatArrayOf(12.6f, -12.4f, 16.4f, -11.6f),
            floatArrayOf(12.2f, -9.8f, 16.6f, -9.2f),
            floatArrayOf(12.8f, -7.2f, 16.2f, -6.5f),
            floatArrayOf(12.4f, -4.6f, 16.5f, -4.0f),
            floatArrayOf(12.0f, -2.8f, 15.8f, -2.5f)
        )
        for (fl in floatLogs) {
            m.addBeam(MatId.TREE_BARK, fl[0], wy + 0.04f, fl[1], fl[2], wy + 0.04f, fl[3], 0.25f, 0.23f, 7, 0.76f, 0.62f, 0.48f, capEnds = true)
        }
    }

    private fun buildCraneLogStacksAndWagon(m: SawmillMeshBuilder) {
        // 1. Tall A-Frame Timber Log-Hoist Derrick Crane at (lx = -12.6, lz = +1.8) suspending a heavy pine trunk!
        val cx = -12.6f; val cz = 1.8f
        val cy = m.gy(cx, cz) + 0.05f
        m.addShadowBlob(cx, cz, 2.8f, 2.4f)
        m.addCylinder(MatId.STONE_LIGHT, cx, cy - 0.08f, cz, 0.85f, 0.76f, 0.48f, 8, 0.82f, 0.80f, 0.74f)
        m.addCylinder(MatId.TIMBER_DARK, cx, cy + 0.40f, cz, 0.24f, 0.20f, 6.25f, 8, 0.80f, 0.68f, 0.54f)
        val tipX = cx + 3.4f; val tipZ = cz + 1.2f; val boomY = cy + 5.95f
        m.addBeam(MatId.TIMBER_DARK, cx, boomY, cz, tipX, boomY, tipZ, 0.14f, 0.12f, 6, 0.82f, 0.70f, 0.56f)
        m.addBeam(MatId.TIMBER_DARK, cx, cy + 3.15f, cz, cx + 2.25f, boomY - 0.1f, cz + 0.80f, 0.12f, 0.11f, 5, 0.78f, 0.66f, 0.52f)
        m.addBeam(MatId.CANVAS_COLOR, tipX, boomY, tipZ, tipX, cy + 2.45f, tipZ, 0.032f, 0.032f, 4, 0.72f, 0.64f, 0.48f)
        // Heavy pine log suspended horizontally in mid-air by twin rope slings!
        m.addBeam(MatId.TREE_BARK, tipX - 2.1f, cy + 2.15f, tipZ, tipX + 2.1f, cy + 2.15f, tipZ, 0.28f, 0.26f, 8, 0.80f, 0.68f, 0.54f, capEnds = true)

        // 2. 3 Massive Raw Bark-Clad Pine Log Pyramids in the West/South Yard
        m.addRawLogPyramid(-14.6f, -5.2f, 4.8f, 5)
        m.addRawLogPyramid(-14.4f, 10.6f, 4.8f, 5)
        m.addRawLogPyramid(-7.2f, 12.2f, 4.4f, 4)

        // 3. 4 Neatly Stickered Stacks of Freshly Sawn Golden Planks in the East/South Drying Yard!
        m.addSawnPlankStack(7.4f, 11.4f, 4.4f, 6)
        m.addSawnPlankStack(7.4f, 14.0f, 4.4f, 5)
        m.addSawnPlankStack(14.2f, 12.6f, 4.2f, 6)
        m.addSawnPlankStack(14.8f, 4.6f, 4.0f, 5)

        // 4. 2 Golden Sawdust Heaps beside the Sawmill Hall & 2 Hand-Sawing Sawhorses!
        m.addSphere(MatId.DIRT_ROAD, -0.8f, m.gy(-0.8f, 0.4f) + 0.15f, 0.4f, 1.55f, 0.78f, 1.35f, 4, 7, 0.98f, 0.86f, 0.52f, CustomWorldMat.STABLE_SAND)
        m.addSphere(MatId.DIRT_ROAD, 5.2f, m.gy(5.2f, 0.2f) + 0.12f, 0.2f, 1.35f, 0.66f, 1.25f, 4, 7, 0.96f, 0.84f, 0.50f, CustomWorldMat.STABLE_SAND)
        m.addSawhorse(-1.8f, 5.8f)
        m.addSawhorse(3.8f, 5.8f)

        // 5. 4-Wheeled Long-Bed Lumber Dray Wagon parked near East Lumber Gate (lx = +14.8, lz = +8.6)
        val wx = 14.8f; val wz = 8.6f
        val wy = m.gy(wx, wz) + 0.05f
        m.addShadowBlob(wx, wz, 2.3f, 1.5f)
        m.addSpokedWheel(wx - 0.98f, wy + 0.62f, wz - 1.35f, 0.62f, 0.11f, 8)
        m.addSpokedWheel(wx + 0.98f, wy + 0.62f, wz - 1.35f, 0.62f, 0.11f, 8)
        m.addSpokedWheel(wx - 0.98f, wy + 0.54f, wz + 1.35f, 0.54f, 0.10f, 8)
        m.addSpokedWheel(wx + 0.98f, wy + 0.54f, wz + 1.35f, 0.54f, 0.10f, 8)
        m.addBox(MatId.TIMBER_BARN, wx - 0.88f, wy + 0.72f, wz - 1.85f, wx + 0.88f, wy + 0.88f, wz + 1.85f, 0.88f, 0.76f, 0.60f)
        // Fresh golden sawn lumber planks stacked high on the timber dray wagon!
        for (l in 0 until 4) {
            m.addBox(MatId.TIMBER_BARN, wx - 0.72f, wy + 0.88f + l * 0.17f, wz - 2.15f, wx + 0.72f, wy + 1.02f + l * 0.17f, wz + 2.05f, 0.98f, 0.86f, 0.62f)
        }
    }

    // =========================================================================
    // GIANT 16-PADDLE REAL-TIME SPINNING OAK WATERWHEEL (Bone 1 around pivot (0, 3.25, 0))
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

    fun buildSawmillWheelMesh(): SawmillWheelMesh {
        val wood = DynPartBuf()
        val metal = DynPartBuf()
        val cy = 3.25f // exact pivot height of MAIN_VS mode 24.0 bone 1!
        val rOut = 2.75f
        val rIn = 2.18f
        val halfW = 0.48f
        val segs = 16

        // Central heavy oak hub & iron axle bands
        wood.box(-halfW - 0.18f, cy - 0.42f, -0.42f, halfW + 0.18f, cy + 0.42f, 0.42f, 1, 0.52f, 0.36f, 0.22f)
        metal.box(-halfW - 0.24f, cy - 0.24f, -0.24f, halfW + 0.24f, cy + 0.24f, 0.24f, 1, 0.24f, 0.26f, 0.30f)

        // Twin wooden outer wheel shroud rims + 16 deep water-catching oak bucket paddles!
        for (i in 0 until segs) {
            val a0 = i.toFloat() / segs * TWO_PI
            val a1 = (i + 1).toFloat() / segs * TWO_PI
            val y0o = cy + sin(a0) * rOut; val z0o = cos(a0) * rOut
            val y1o = cy + sin(a1) * rOut; val z1o = cos(a1) * rOut
            val y0i = cy + sin(a0) * rIn; val z0i = cos(a0) * rIn
            val y1i = cy + sin(a1) * rIn; val z1i = cos(a1) * rIn
            // Twin side oak shroud rims (left -halfW & right +halfW)
            for (sx in floatArrayOf(-halfW, halfW)) {
                wood.quad(sx, y0i, z0i, sx, y0o, z0o, sx, y1o, z1o, sx, y1i, z1i, 1, 0.62f, 0.44f, 0.26f)
                wood.quad(sx, y0o, z0o, sx, y0i, z0i, sx, y1i, z1i, sx, y1o, z1o, 1, 0.56f, 0.38f, 0.22f)
            }
            // Inner wooden backing drum
            wood.quad(-halfW, y0i, z0i, halfW, y0i, z0i, halfW, y1i, z1i, -halfW, y1i, z1i, 1, 0.54f, 0.38f, 0.24f)
            // Radial oak water-catching paddle blade spanning across the wheel width!
            wood.quad(-halfW, y0i, z0i, halfW, y0i, z0i, halfW, y0o, z0o, -halfW, y0o, z0o, 1, 0.68f, 0.48f, 0.30f)
            wood.quad(halfW, y0i, z0i, -halfW, y0i, z0i, -halfW, y0o, z0o, halfW, y0o, z0o, 1, 0.58f, 0.40f, 0.24f)
            // Iron rim-tie strap bracket on outer edge
            metal.quad(-halfW - 0.03f, y0o, z0o, -halfW + 0.08f, y0o, z0o, -halfW + 0.08f, y1o, z1o, -halfW - 0.03f, y1o, z1o, 1, 0.24f, 0.26f, 0.30f)
            metal.quad(halfW - 0.08f, y0o, z0o, halfW + 0.03f, y0o, z0o, halfW + 0.03f, y1o, z1o, halfW - 0.08f, y1o, z1o, 1, 0.24f, 0.26f, 0.30f)
        }
        // 8 Heavy Radial Timber Wheel Spokes connecting hub to rims
        for (s in 0 until 8) {
            val a = s.toFloat() / 8f * TWO_PI
            val dy = sin(a); val dz = cos(a)
            val py = -dz * 0.09f; val pz = dy * 0.09f
            for (sx in floatArrayOf(-halfW + 0.06f, halfW - 0.06f)) {
                wood.quad(sx, cy + py, pz, sx, cy - py, -pz, sx, cy + dy * rIn - py, dz * rIn - pz, sx, cy + dy * rIn + py, dz * rIn + pz, 1, 0.58f, 0.40f, 0.24f)
                wood.quad(sx, cy - py, -pz, sx, cy + py, pz, sx, cy + dy * rIn + py, dz * rIn + pz, sx, cy + dy * rIn - py, dz * rIn - pz, 1, 0.54f, 0.36f, 0.22f)
            }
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
        val trouserR = 0.32f; val trouserG = 0.28f; val trouserB = 0.24f
        val hairR = 0.24f; val hairG = 0.16f; val hairB = 0.10f

        // Bone 0: Sturdy Logging Boots & Trousers
        for (side in floatArrayOf(1f, -1f)) {
            val lx = side * 0.108f
            body.sphere(lx, 0.046f, 0.045f, 0.060f, 0.046f, 0.116f, 4, 7, 0, bootR, bootG, bootB)
            body.loft(
                arrayOf(
                    floatArrayOf(lx, 0.05f, 0f, 0.058f, 0.064f),
                    floatArrayOf(lx, 0.34f, -0.006f, 0.070f, 0.074f)
                ),
                8, 0, bootR * 1.08f, bootG * 1.08f, bootB * 1.08f
            )
            body.loft(
                arrayOf(
                    floatArrayOf(lx, 0.33f, -0.005f, 0.074f, 0.078f),
                    floatArrayOf(lx, 0.54f, 0.006f, 0.080f, 0.084f),
                    floatArrayOf(lx * 0.85f, 0.89f, 0f, 0.096f, 0.098f)
                ),
                9, 0, trouserR, trouserG, trouserB
            )
        }

        // Bone 1: Flannel Lumberjack Shirt (coatVerts), Leather Suspenders, Sculpted Head & Wool Knit Cap
        coat.loft(
            arrayOf(
                floatArrayOf(0f, 0.82f, 0f, 0.184f, 0.134f),
                floatArrayOf(0f, 1.04f, 0.006f, 0.192f, 0.140f),
                floatArrayOf(0f, 1.24f, 0.014f, 0.224f, 0.152f),
                floatArrayOf(0f, 1.40f, 0.008f, 0.238f, 0.142f),
                floatArrayOf(0f, 1.45f, 0.002f, 0.145f, 0.110f)
            ),
            12, 1, 0.94f, 0.94f, 0.94f
        )
        // Leather suspenders & waist belt
        body.box(-0.12f, 0.92f, -0.145f, -0.075f, 1.42f, 0.150f, 1, 0.30f, 0.20f, 0.13f)
        body.box(0.075f, 0.92f, -0.145f, 0.12f, 1.42f, 0.150f, 1, 0.30f, 0.20f, 0.13f)
        body.loft(
            arrayOf(
                floatArrayOf(0f, 1.43f, 0.006f, 0.060f, 0.062f),
                floatArrayOf(0f, 1.52f, 0.008f, 0.055f, 0.057f)
            ),
            8, 1, skinR * 0.95f, skinG * 0.94f, skinB * 0.92f
        )
        body.sphere(0f, 1.615f, 0.010f, 0.096f, 0.114f, 0.106f, 6, 10, 1, skinR, skinG, skinB)
        body.sphere(0f, 1.602f, 0.115f, 0.018f, 0.026f, 0.022f, 3, 5, 1, skinR, skinG * 0.96f, skinB * 0.94f)
        // Beard & eyes
        body.sphere(0f, 1.535f, 0.072f, 0.058f, 0.044f, 0.050f, 3, 6, 1, hairR, hairG, hairB)
        for (es in floatArrayOf(1f, -1f)) {
            body.sphere(es * 0.036f, 1.625f, 0.096f, 0.016f, 0.012f, 0.010f, 3, 5, 1, 0.96f, 0.96f, 0.95f)
            metal.sphere(es * 0.036f, 1.625f, 0.103f, 0.009f, 0.009f, 0.007f, 3, 5, 1, 0.12f, 0.10f, 0.10f)
        }
        // Knit logger beanie cap
        body.loft(
            arrayOf(
                floatArrayOf(0f, 1.675f, 0.002f, 0.106f, 0.112f),
                floatArrayOf(0f, 1.745f, -0.008f, 0.094f, 0.100f),
                floatArrayOf(0f, 1.795f, -0.018f, 0.045f, 0.048f)
            ),
            10, 1, 0.76f, 0.22f, 0.20f
        )

        // Bone 2 (Left Arm) & Bone 3 (Right Arm + Steel Handsaw/Woodsman Hatchet!)
        for (idx in 0 until 2) {
            val isLeft = (idx == 0)
            val bone = if (isLeft) 2 else 3
            val ax = if (isLeft) 0.228f else -0.228f
            coat.sphere(ax, 1.370f, 0.005f, 0.070f, 0.070f, 0.070f, 4, 7, bone, 0.94f, 0.94f, 0.94f)
            coat.loft(
                arrayOf(
                    floatArrayOf(ax, 1.36f, 0.005f, 0.066f, 0.068f),
                    floatArrayOf(ax * 1.05f, 1.18f, 0.014f, 0.058f, 0.060f)
                ),
                8, bone, 0.92f, 0.92f, 0.92f
            )
            body.loft(
                arrayOf(
                    floatArrayOf(ax * 1.05f, 1.18f, 0.014f, 0.052f, 0.054f),
                    floatArrayOf(ax * 1.09f, 0.92f, 0.042f, 0.045f, 0.048f)
                ),
                7, bone, skinR, skinG, skinB
            )
            body.sphere(ax * 1.10f, 0.865f, 0.052f, 0.038f, 0.056f, 0.044f, 4, 6, bone, skinR, skinG, skinB)
        }
        // Gleaming Steel Carpenter's Hand Saw / Hatchet held in Right Hand (Bone 3)
        val sx = -0.250f; val sy = 0.88f; val sz = 0.07f
        body.box(sx - 0.022f, sy - 0.04f, sz - 0.04f, sx + 0.022f, sy + 0.04f, sz + 0.14f, 3, 0.60f, 0.42f, 0.24f)
        metal.box(sx - 0.010f, sy - 0.055f, sz + 0.12f, sx + 0.010f, sy + 0.045f, sz + 0.62f, 3, 0.78f, 0.82f, 0.88f)

        return SawmillWorkerUnitMesh(body.toArray(), coat.toArray(), metal.toArray())
    }

    fun buildSawmillWorkerActors(): List<SawmillWorkerActor> = listOf(
        // 2 Crosscut Sawyers rhythmically sawing fresh pine logs at the two sawhorses!
        SawmillWorkerActor(SawmillWorkerRole.CROSSCUT_SAWYER, -1.8f, 6.75f, PI.toFloat(), 0.76f, 0.22f, 0.22f, 0.2f, 0),
        SawmillWorkerActor(SawmillWorkerRole.CROSSCUT_SAWYER, 3.8f, 6.75f, PI.toFloat(), 0.22f, 0.50f, 0.30f, 1.9f, 0),
        // 2 Log Choppers trimming bark & splitting timber beside the raw log stacks!
        SawmillWorkerActor(SawmillWorkerRole.LOG_CHOPPER, -11.4f, 10.6f, (-PI * 0.5).toFloat(), 0.84f, 0.58f, 0.20f, 0.8f, 0),
        SawmillWorkerActor(SawmillWorkerRole.LOG_CHOPPER, -11.4f, -5.2f, (-PI * 0.5).toFloat(), 0.26f, 0.42f, 0.68f, 2.7f, 0),
        // 2 Lumberyard Haulers walking between the Sawmill shed, plank stacks & Lumber Wagon!
        SawmillWorkerActor(SawmillWorkerRole.LUMBER_HAULER, 1.0f, 1.5f, 0f, 0.68f, 0.32f, 0.24f, 0.0f, 0),
        SawmillWorkerActor(SawmillWorkerRole.LUMBER_HAULER, 11.0f, 8.0f, 0f, 0.34f, 0.52f, 0.38f, 2.8f, 1)
    )
}
