package com.example.anno3d

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class WorldOrchardData(
    val matChunks: List<WorldMatChunk>,
    val shadowVerts: FloatArray,
    val waterVerts: FloatArray
)

data class OrchardPickerUnitMesh(
    val bodyVerts: FloatArray,
    val coatVerts: FloatArray,
    val metalVerts: FloatArray
)

enum class OrchardPickerRole {
    HARVEST_PICKER,
    GROVE_WALKER
}

data class OrchardPickerActor(
    val role: OrchardPickerRole,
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
 * Ultra-Detailed Anno 1800 Sunlit Fruit Orchard & Cider Press Estate ("아노 과수원")
 * Located at (ORCHARD_X = -32, ORCHARD_Z = 132) in the sunny south meadow,
 * strictly outside the locked ±72 x ±62 village, connected to the South Avenue.
 *
 * Features:
 * - 42m x 34m sunlit orchard grove enclosed by low dry-stone farm walls, split-rail oak fencing
 *   and a vine-draped East Wooden Orchard Entrance Arch
 * - 24 Sculpted Fruit-Laden Orchard Trees (12 Ruby Apple, 6 Golden Pear, 6 Rosy Peach/Orange)
 *   bursting with vibrant 3D hanging fruits, leaning wooden harvest ladders & overflowing wicker baskets
 * - 2-Story Half-Timbered Cider Press & Packing Barn with terracotta gable roof, brick chimney,
 *   giant oak Screw-Type Cider Press, stacked oak cider barrels & fruit-sorting crate tables
 * - Stone Irrigation Well & Rainwater Basin (animated waterVerts), 5 pastel wooden Honeybee Apiary Hives
 *   amid blooming wildflowers, and a 4-wheeled Harvest Fruit Wagon loaded with apple/pear crates & casks
 * - 6 Animated Photorealistic 1.72m Orchard Pickers in straw sun hats tending trees & strolling harvest aisles
 */
object WorldOrchardBuilder {

    private const val VERTEX_FLOATS = 11
    private const val TWO_PI = (PI * 2.0).toFloat()
    private const val MAX_VERTS_PER_CHUNK = 24000

    private fun lin(c: Float): Float = c.coerceIn(0f, 1f).pow(2.2f)

    internal fun renderedTerrainY(px: Float, pz: Float): Float =
        WorldMilitaryBarracksBuilder.renderedTerrainY(px, pz)

    private class OrchardMeshBuilder(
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
                    addTri(mat, x1, y1, z1, x1 + nx0 * rad1, y1 + ny0 * rad1, z1 + nz0 * rad1, x1 + nx1 * rad1, y1 + ny1 * rad1, z1 + nz1 * rad1, 0.5f, 0.5f, 1f, 0.5f, 0.5f, 1f, r * 1.04f, g * 1.04f, b * 1.04f, custom)
                    addTri(mat, x0, y0, z0, x0 + nx1 * rad0, y0 + ny1 * rad0, z0 + nz1 * rad0, x0 + nx0 * rad0, y0 + ny0 * rad0, z0 + nz0 * rad0, 0.5f, 0.5f, 1f, 0.5f, 0.5f, 1f, r * 0.85f, g * 0.85f, b * 0.85f, custom)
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

        fun addWaterDisc(cx: Float, cz: Float, radius: Float, wy: Float, segs: Int = 8) {
            val need = waterSize + segs * 15
            if (need > waterArr.size) waterArr = waterArr.copyOf(max(waterArr.size * 2, need))
            fun push(px: Float, pz: Float, u: Float, v: Float) {
                waterArr[waterSize++] = ox + px
                waterArr[waterSize++] = wy
                waterArr[waterSize++] = oz + pz
                waterArr[waterSize++] = u
                waterArr[waterSize++] = v
            }
            for (i in 0 until segs) {
                val a0 = i.toFloat() / segs * TWO_PI
                val a1 = (i + 1).toFloat() / segs * TWO_PI
                val c0 = cos(a0); val s0 = sin(a0)
                val c1 = cos(a1); val s1 = sin(a1)
                push(cx, cz, -0.42f, 0.0f)
                push(cx + c1 * radius, cz + s1 * radius, -0.28f, 0.0f)
                push(cx + c0 * radius, cz + s0 * radius, -0.28f, 0.0f)
            }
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

        fun addBarrel(cx: Float, yBase: Float, cz: Float, rMid: Float = 0.34f, h: Float = 0.82f) {
            val rEnd = rMid * 0.82f
            addCylinder(MatId.TIMBER_BARN, cx, yBase, cz, rEnd, rMid, h * 0.5f, 8, 0.90f, 0.78f, 0.62f, capTop = false)
            addCylinder(MatId.TIMBER_BARN, cx, yBase + h * 0.5f, cz, rMid, rEnd, h * 0.5f, 8, 0.92f, 0.80f, 0.64f, capTop = true)
            addCylinder(MatId.CANVAS_COLOR, cx, yBase + h * 0.18f, cz, rMid * 0.94f, rMid * 0.96f, 0.045f, 8, 0.24f, 0.26f, 0.30f, capTop = false)
            addCylinder(MatId.CANVAS_COLOR, cx, yBase + h * 0.76f, cz, rMid * 0.96f, rMid * 0.94f, 0.045f, 8, 0.24f, 0.26f, 0.30f, capTop = false)
        }

        fun addSpokedWheel(cx: Float, cy: Float, cz: Float, radius: Float, thickness: Float, spokes: Int = 8) {
            val innerR = radius * 0.84f
            val halfT = thickness * 0.5f
            addBeam(MatId.TIMBER_DARK, cx - halfT * 1.45f, cy, cz, cx + halfT * 1.45f, cy, cz, radius * 0.21f, radius * 0.21f, 8, 0.86f, 0.76f, 0.64f, capEnds = true)
            val rimSegs = 10
            for (i in 0 until rimSegs) {
                val a0 = i.toFloat() / rimSegs * TWO_PI
                val a1 = (i + 1).toFloat() / rimSegs * TWO_PI
                val y0 = cy + sin(a0) * radius; val z0 = cz + cos(a0) * radius
                val y1 = cy + sin(a1) * radius; val z1 = cz + cos(a1) * radius
                val iy0 = cy + sin(a0) * innerR; val iz0 = cz + cos(a0) * innerR
                val iy1 = cy + sin(a1) * innerR; val iz1 = cz + cos(a1) * innerR
                addQuad(MatId.CANVAS_COLOR, cx - halfT, y0, z0, cx + halfT, y0, z0, cx + halfT, y1, z1, cx - halfT, y1, z1, 0f, 0f, 1f, 1f, 0.24f, 0.26f, 0.30f)
                addQuad(MatId.TIMBER_BARN, cx + halfT, iy0, iz0, cx + halfT, y0, z0, cx + halfT, y1, z1, cx + halfT, iy1, iz1, 0f, 0f, 1f, 1f, 0.94f, 0.86f, 0.76f)
                addQuad(MatId.TIMBER_BARN, cx - halfT, y0, z0, cx - halfT, iy0, iz0, cx - halfT, iy1, iz1, cx - halfT, y1, z1, 0f, 0f, 1f, 1f, 0.86f, 0.78f, 0.68f)
            }
            for (s in 0 until spokes) {
                val ang = s.toFloat() / spokes * TWO_PI
                addBeam(MatId.TIMBER_BARN, cx, cy, cz, cx, cy + sin(ang) * innerR, cz + cos(ang) * innerR, radius * 0.06f, radius * 0.05f, 5, 0.94f, 0.86f, 0.76f)
            }
        }

        fun addFruitCrate(cx: Float, yBase: Float, cz: Float, fr: Float, fg: Float, fb: Float) {
            addBox(MatId.TIMBER_BARN, cx - 0.36f, yBase, cz - 0.28f, cx + 0.36f, yBase + 0.30f, cz + 0.28f, 0.92f, 0.82f, 0.66f)
            for (i in 0 until 6) {
                val fx = cx + (i % 3 - 1) * 0.19f
                val fz = cz + (i / 3 - 0.5f) * 0.22f
                addSphere(MatId.CANVAS_COLOR, fx, yBase + 0.33f, fz, 0.105f, 0.095f, 0.105f, 3, 5, fr, fg, fb)
            }
        }

        fun build(): WorldOrchardData {
            for (b in buckets) {
                if (b.idxCount > 0) finishedChunks.add(toChunk(b))
            }
            return WorldOrchardData(
                matChunks = finishedChunks,
                shadowVerts = shadowArr.copyOf(shadowSize),
                waterVerts = waterArr.copyOf(waterSize)
            )
        }
    }

    fun buildOrchard(): WorldOrchardData {
        val m = OrchardMeshBuilder(WorldGeography.ORCHARD_X, WorldGeography.ORCHARD_Z)

        // 1. Sunlit Orchard Lanes, Farmyard Apron, Dry-Stone Perimeter Walls & East Vine Entrance Arch
        buildOrchardGroundsAndFences(m)

        // 2. 2-Story Half-Timbered Cider Press & Fruit-Packing Barn
        buildCiderPressAndPackingBarn(m)

        // 3. 24 Fruit-Laden Orchard Trees (Ruby Apples, Golden Pears, Rosy Peaches), Harvest Ladders & Baskets
        buildFruitOrchardGrove(m)

        // 4. Stone Irrigation Well (waterVerts), 5 Pastel Honeybee Apiary Hives & Loaded Fruit Harvest Wagon
        buildWellApiaryAndHarvestWagon(m)

        return m.build()
    }

    private fun buildOrchardGroundsAndFences(m: OrchardMeshBuilder) {
        // Warm farmyard cobble/loam apron around Cider Barn & central harvest lane to East Gate
        m.addTerrainPatch(MatId.DIRT_ROAD, CustomWorldMat.STABLE_SAND, -20.5f, -15.5f, -3.5f, -1.5f, 6, 5, 0.042f, 0.26f, 0.88f, 0.80f, 0.68f)
        m.addTerrainPatch(MatId.DIRT_ROAD, CustomWorldMat.STABLE_SAND, -5.0f, -2.2f, 21.8f, 2.2f, 10, 3, 0.042f, 0.28f, 0.88f, 0.80f, 0.68f)
        // Cross harvest footpath down the orchard rows
        m.addTerrainPatch(MatId.DIRT_ROAD, CustomWorldMat.STABLE_SAND, -1.8f, -15.5f, 1.8f, 15.8f, 3, 10, 0.038f, 0.28f, 0.84f, 0.78f, 0.66f)

        // Low rustic dry-stone farm wall + wooden split-rail top fence around the 42m x 34m estate
        fun fenceRun(x0: Float, z0: Float, x1: Float, z1: Float) {
            val midY = m.gy((x0 + x1) * 0.5f, (z0 + z1) * 0.5f)
            m.addBox(MatId.STONE_LIGHT, x0, midY - 0.14f, z0, x1, midY + 0.56f, z1, 0.86f, 0.84f, 0.78f, 0.45f)
            val isHoriz = abs(x1 - x0) > abs(z1 - z0)
            if (isHoriz) {
                val mz = (z0 + z1) * 0.5f
                m.addBeam(MatId.TIMBER_BARN, x0, midY + 0.96f, mz, x1, midY + 0.96f, mz, 0.045f, 0.045f, 5, 0.88f, 0.78f, 0.64f)
                val span = abs(x1 - x0)
                val posts = max(2, (span / 3.8f).toInt())
                for (p in 0..posts) {
                    val px = x0 + (x1 - x0) * (p.toFloat() / posts)
                    val py = m.gy(px, mz)
                    m.addCylinder(MatId.TIMBER_DARK, px, py + 0.42f, mz, 0.07f, 0.065f, 0.72f, 6, 0.82f, 0.72f, 0.58f)
                }
            } else {
                val mx = (x0 + x1) * 0.5f
                m.addBeam(MatId.TIMBER_BARN, mx, midY + 0.96f, z0, mx, midY + 0.96f, z1, 0.045f, 0.045f, 5, 0.88f, 0.78f, 0.64f)
                val span = abs(z1 - z0)
                val posts = max(2, (span / 3.8f).toInt())
                for (p in 0..posts) {
                    val pz = z0 + (z1 - z0) * (p.toFloat() / posts)
                    val py = m.gy(mx, pz)
                    m.addCylinder(MatId.TIMBER_DARK, mx, py + 0.42f, pz, 0.07f, 0.065f, 0.72f, 6, 0.82f, 0.72f, 0.58f)
                }
            }
        }
        fenceRun(-21.2f, -16.8f, 21.2f, -16.3f) // North
        fenceRun(-21.2f, 16.3f, 21.2f, 16.8f)   // South
        fenceRun(-21.5f, -16.4f, -21.0f, 16.4f) // West
        // East fence with wide scenic Orchard Entrance Arch at z: -2.8..+2.8
        fenceRun(21.0f, -16.4f, 21.5f, -2.9f)
        fenceRun(21.0f, 2.9f, 21.5f, 16.4f)

        // Vine-Draped Wooden Orchard Entrance Archway at (lx = +21.3, lz = 0.0)!
        val gx = 21.3f; val gy0 = m.gy(gx, 0f)
        for (sign in floatArrayOf(-1f, 1f)) {
            val pz = sign * 2.85f
            m.addBox(MatId.STONE_LIGHT, gx - 0.45f, gy0 - 0.12f, pz - 0.45f, gx + 0.45f, gy0 + 0.85f, pz + 0.45f, 0.88f, 0.86f, 0.80f)
            m.addCylinder(MatId.TIMBER_DARK, gx, gy0 + 0.80f, pz, 0.18f, 0.16f, 3.25f, 8, 0.84f, 0.72f, 0.58f)
        }
        m.addBeam(MatId.TIMBER_DARK, gx, gy0 + 3.95f, -3.25f, gx, gy0 + 3.95f, 3.25f, 0.16f, 0.16f, 6, 0.84f, 0.72f, 0.58f)
        // Small terracotta roof hood & climbing fruit vines over the gate lintel!
        m.addQuad(MatId.ROOF_TERRACOTTA, gx + 0.58f, gy0 + 3.98f, -3.35f, gx + 0.58f, gy0 + 3.98f, 3.35f, gx, gy0 + 4.65f, 3.35f, gx, gy0 + 4.65f, -3.35f, 0f, 0f, 3f, 1f, 0.94f, 0.62f, 0.42f)
        m.addQuad(MatId.ROOF_TERRACOTTA, gx - 0.58f, gy0 + 3.98f, 3.35f, gx - 0.58f, gy0 + 3.98f, -3.35f, gx, gy0 + 4.65f, -3.35f, gx, gy0 + 4.65f, 3.35f, 0f, 0f, 3f, 1f, 0.88f, 0.58f, 0.38f)
        for (vi in -2..2) {
            m.addSphere(MatId.TREE_LEAVES, gx, gy0 + 3.85f, vi * 1.15f, 0.38f, 0.28f, 0.44f, 3, 5, 0.36f, 0.76f, 0.30f)
            m.addSphere(MatId.CANVAS_COLOR, gx + 0.26f, gy0 + 3.74f, vi * 1.15f + 0.12f, 0.11f, 0.11f, 0.11f, 3, 5, 0.92f, 0.18f, 0.18f)
        }
    }

    private fun buildCiderPressAndPackingBarn(m: OrchardMeshBuilder) {
        val x0 = -18.6f; val x1 = -6.8f
        val z0 = -13.6f; val z1 = -6.2f
        val zMid = (z0 + z1) * 0.5f
        val y0 = m.gy(-12.7f, zMid) + 0.04f
        val yEave = y0 + 5.25f
        val yRidge = y0 + 8.15f

        m.addShadowBlob(-12.7f, zMid + 0.6f, 7.2f, 4.8f)

        // Stone base + warm cream half-timbered 2-story cider barn
        m.addBox(MatId.STONE_LIGHT, x0 - 0.15f, y0 - 0.18f, z0 - 0.15f, x1 + 0.15f, y0 + 1.05f, z1 + 0.15f, 0.86f, 0.84f, 0.78f, 0.4f)
        m.addBox(MatId.WALL_CREAM, x0, y0 + 1.05f, z0, x1, yEave, z1, 0.98f, 0.94f, 0.84f, 0.38f)

        // Dark-oak half-timber framing beams along south facade
        val postXs = floatArrayOf(x0, x0 + 3.9f, x0 + 7.8f, x1)
        for (px in postXs) {
            m.addBox(MatId.TIMBER_DARK, px - 0.14f, y0 + 1.00f, z1 - 0.05f, px + 0.14f, yEave, z1 + 0.14f, 0.78f, 0.68f, 0.56f)
        }
        m.addBox(MatId.TIMBER_DARK, x0 - 0.06f, y0 + 3.05f, z1 - 0.04f, x1 + 0.06f, y0 + 3.28f, z1 + 0.15f, 0.78f, 0.68f, 0.56f)
        // Warm glowing shuttered upstairs windows
        for (wx in floatArrayOf(-16.2f, -12.7f, -9.2f)) {
            m.addBox(MatId.CANVAS_COLOR, wx - 0.62f, y0 + 3.55f, z1 + 0.04f, wx + 0.62f, y0 + 4.75f, z1 + 0.14f, 0.98f, 0.86f, 0.52f)
            m.addBox(MatId.TIMBER_BARN, wx - 0.92f, y0 + 3.55f, z1 + 0.06f, wx - 0.64f, y0 + 4.75f, z1 + 0.16f, 0.24f, 0.54f, 0.30f)
            m.addBox(MatId.TIMBER_BARN, wx + 0.64f, y0 + 3.55f, z1 + 0.06f, wx + 0.92f, y0 + 4.75f, z1 + 0.16f, 0.24f, 0.54f, 0.30f)
        }
        // Wide arched timber barn double-doors on south face
        m.addBox(MatId.TIMBER_BARN, -14.2f, y0 + 0.05f, z1 + 0.02f, -11.2f, y0 + 2.85f, z1 + 0.18f, 0.82f, 0.68f, 0.52f)

        // Sunlit Terracotta Tile Gable Roof + Brick Chimney
        m.addQuad(MatId.ROOF_TERRACOTTA, x0 - 0.65f, yEave - 0.05f, z1 + 0.78f, x1 + 0.65f, yEave - 0.05f, z1 + 0.78f, x1 + 0.65f, yRidge, zMid, x0 - 0.65f, yRidge, zMid, 0f, 0f, 6f, 2.8f, 0.96f, 0.64f, 0.42f)
        m.addQuad(MatId.ROOF_TERRACOTTA, x1 + 0.65f, yEave - 0.05f, z0 - 0.78f, x0 - 0.65f, yEave - 0.05f, z0 - 0.78f, x0 - 0.65f, yRidge, zMid, x1 + 0.65f, yRidge, zMid, 0f, 0f, 6f, 2.8f, 0.90f, 0.58f, 0.38f)
        m.addTri(MatId.WALL_CREAM, x1, yEave, z1, x1, yEave, z0, x1, yRidge, zMid, 0f, 0f, 2f, 0f, 1f, 1.5f, 0.96f, 0.92f, 0.82f)
        m.addTri(MatId.WALL_CREAM, x0, yEave, z0, x0, yEave, z1, x0, yRidge, zMid, 0f, 0f, 2f, 0f, 1f, 1.5f, 0.92f, 0.88f, 0.78f)
        // Brick chimney
        m.addBox(MatId.WALL_BRICK, -16.8f, yEave + 0.8f, zMid - 1.2f, -15.8f, yRidge + 1.15f, zMid - 0.2f, 0.88f, 0.72f, 0.62f)

        // Open Covered Front Packing Porch (z: -6.2..-3.0) with Giant Oak Screw Cider Press & Fruit Sorting Tables!
        val zPorch = -3.0f
        for (px in floatArrayOf(-18.2f, -14.5f, -10.8f, -7.2f)) {
            m.addCylinder(MatId.TIMBER_DARK, px, y0, zPorch, 0.11f, 0.10f, 2.65f, 6, 0.82f, 0.72f, 0.58f)
        }
        m.addQuad(MatId.ROOF_TERRACOTTA, -18.6f, y0 + 2.58f, zPorch + 0.35f, -6.8f, y0 + 2.58f, zPorch + 0.35f, -6.8f, y0 + 3.45f, z1, -18.6f, y0 + 3.45f, z1, 0f, 0f, 5f, 1.5f, 0.94f, 0.62f, 0.40f)

        // Giant Oak Screw-Type Cider Press at (-16.2, -4.5)!
        val cpX = -16.2f; val cpZ = -4.5f
        m.addCylinder(MatId.TIMBER_BARN, cpX, y0 + 0.45f, cpZ, 0.72f, 0.72f, 0.92f, 10, 0.88f, 0.76f, 0.60f)
        m.addCylinder(MatId.CANVAS_COLOR, cpX, y0 + 0.65f, cpZ, 0.75f, 0.75f, 0.06f, 10, 0.24f, 0.26f, 0.30f, capTop = false)
        m.addCylinder(MatId.CANVAS_COLOR, cpX, y0 + 1.18f, cpZ, 0.75f, 0.75f, 0.06f, 10, 0.24f, 0.26f, 0.30f, capTop = false)
        // Heavy timber screw-press frame & vertical threaded oak screw + turn bar
        m.addBox(MatId.TIMBER_DARK, cpX - 0.98f, y0, cpZ - 0.14f, cpX - 0.80f, y0 + 2.35f, cpZ + 0.14f, 0.78f, 0.68f, 0.54f)
        m.addBox(MatId.TIMBER_DARK, cpX + 0.80f, y0, cpZ - 0.14f, cpX + 0.98f, y0 + 2.35f, cpZ + 0.14f, 0.78f, 0.68f, 0.54f)
        m.addBox(MatId.TIMBER_DARK, cpX - 1.05f, y0 + 2.15f, cpZ - 0.18f, cpX + 1.05f, y0 + 2.42f, cpZ + 0.18f, 0.80f, 0.70f, 0.56f)
        m.addCylinder(MatId.TIMBER_BARN, cpX, y0 + 1.35f, cpZ, 0.11f, 0.11f, 1.35f, 8, 0.92f, 0.82f, 0.66f)
        m.addBeam(MatId.TIMBER_BARN, cpX - 0.92f, y0 + 1.85f, cpZ, cpX + 0.92f, y0 + 1.85f, cpZ, 0.055f, 0.055f, 5, 0.92f, 0.82f, 0.66f)

        // Stacked Oak Cider Barrels & Fruit-Sorting Tables overflowing with Red Apples, Golden Pears & Rosy Peaches!
        m.addBarrel(-13.8f, y0, -4.6f, 0.34f, 0.82f)
        m.addBarrel(-13.0f, y0, -4.6f, 0.34f, 0.82f)
        m.addBarrel(-13.4f, y0 + 0.82f, -4.6f, 0.32f, 0.78f)

        // Wooden fruit sorting table at (-9.4, -4.4)
        m.addBox(MatId.TIMBER_BARN, -11.4f, y0 + 0.82f, -5.0f, -7.6f, y0 + 0.92f, -3.8f, 0.92f, 0.82f, 0.66f)
        for (tx in floatArrayOf(-11.2f, -7.8f)) {
            for (tz in floatArrayOf(-4.85f, -3.95f)) {
                m.addCylinder(MatId.TIMBER_DARK, tx, y0, tz, 0.06f, 0.06f, 0.82f, 5, 0.80f, 0.70f, 0.56f)
            }
        }
        m.addFruitCrate(-10.7f, y0 + 0.92f, -4.4f, 0.88f, 0.16f, 0.18f) // Ruby Apples
        m.addFruitCrate(-9.5f, y0 + 0.92f, -4.4f, 0.92f, 0.82f, 0.18f)  // Golden Pears
        m.addFruitCrate(-8.3f, y0 + 0.92f, -4.4f, 0.98f, 0.54f, 0.24f)  // Rosy Peaches
    }

    private fun buildFruitOrchardGrove(m: OrchardMeshBuilder) {
        // 24 Sculpted Fruit-Laden Orchard Trees arranged in sunlit horticultural rows!
        // Zone A (North-East Grove, 2 rows x 4 trees = 8 Apple trees): x = 4.2..17.6, z = -12.6 & -6.6
        // Zone B (South-West Grove, 2 rows x 4 trees = 8 Pear & Peach trees): x = -17.4..-4.4, z = 5.4 & 11.6
        // Zone C (South-East Grove, 2 rows x 4 trees = 8 Apple & Peach trees): x = 4.4..17.4, z = 5.4 & 11.6
        data class FruitSpec(val lx: Float, val lz: Float, val kind: Int, val hasLadder: Boolean, val hasBasket: Boolean)
        val trees = ArrayList<FruitSpec>(24)
        val neXs = floatArrayOf(4.2f, 8.6f, 13.0f, 17.4f)
        for (i in neXs.indices) {
            trees.add(FruitSpec(neXs[i], -12.4f, 0, i == 1, i % 2 == 0))
            trees.add(FruitSpec(neXs[i], -6.4f, 0, i == 2, i % 2 == 1))
        }
        val swXs = floatArrayOf(-17.4f, -13.0f, -8.6f, -4.4f)
        for (i in swXs.indices) {
            trees.add(FruitSpec(swXs[i], 5.4f, 1, i == 2, i % 2 == 0))
            trees.add(FruitSpec(swXs[i], 11.6f, 2, i == 1, i % 2 == 1))
        }
        val seXs = floatArrayOf(4.4f, 8.8f, 13.2f, 17.4f)
        for (i in seXs.indices) {
            trees.add(FruitSpec(seXs[i], 5.4f, 0, i == 0, i % 2 == 1))
            trees.add(FruitSpec(seXs[i], 11.6f, if (i < 2) 1 else 2, i == 2, i % 2 == 0))
        }

        val fruitPalette = arrayOf(
            floatArrayOf(0.88f, 0.16f, 0.18f), // 0: Ruby Red Apples
            floatArrayOf(0.86f, 0.80f, 0.22f), // 1: Sunlit Golden Pears
            floatArrayOf(0.98f, 0.50f, 0.22f)  // 2: Rosy Peaches / Oranges
        )
        val leafPalette = arrayOf(
            floatArrayOf(0.68f, 0.90f, 0.48f),
            floatArrayOf(0.74f, 0.94f, 0.46f),
            floatArrayOf(0.64f, 0.88f, 0.52f)
        )

        trees.forEachIndexed { idx, t ->
            val y0 = m.gy(t.lx, t.lz) - 0.08f
            val sc = 0.92f + ((idx * 17) % 5) * 0.045f
            val fc = fruitPalette[t.kind]
            val lc = leafPalette[t.kind]
            m.addShadowBlob(t.lx, t.lz, 2.05f * sc, 2.05f * sc)

            // Mulched soil ring around tree base
            m.addCylinder(MatId.DIRT_ROAD, t.lx, y0 + 0.06f, t.lz, 0.78f * sc, 0.72f * sc, 0.08f, 8, 0.62f, 0.48f, 0.36f, custom = CustomWorldMat.PIG_MUD_GROUND)
            // Organic gnarled orchard trunk + 2 forked limbs
            m.addCylinder(MatId.TREE_BARK, t.lx, y0, t.lz, 0.26f * sc, 0.18f * sc, 1.85f * sc, 7, 0.82f, 0.72f, 0.62f, capTop = false)
            m.addBeam(MatId.TREE_BARK, t.lx, y0 + 1.55f * sc, t.lz, t.lx + 0.65f * sc, y0 + 2.45f * sc, t.lz + 0.35f * sc, 0.10f * sc, 0.06f * sc, 5, 0.80f, 0.70f, 0.60f)
            m.addBeam(MatId.TREE_BARK, t.lx, y0 + 1.55f * sc, t.lz, t.lx - 0.60f * sc, y0 + 2.50f * sc, t.lz - 0.30f * sc, 0.10f * sc, 0.06f * sc, 5, 0.80f, 0.70f, 0.60f)

            // Lush multi-cluster sunlit orchard foliage crown
            val cy = y0 + 2.95f * sc
            m.addSphere(MatId.TREE_LEAVES, t.lx, cy, t.lz, 1.72f * sc, 1.32f * sc, 1.68f * sc, 4, 8, lc[0], lc[1], lc[2])
            m.addSphere(MatId.TREE_LEAVES, t.lx + 0.78f * sc, cy - 0.22f * sc, t.lz + 0.45f * sc, 1.15f * sc, 0.92f * sc, 1.12f * sc, 3, 7, lc[0] * 1.05f, lc[1] * 1.03f, lc[2])
            m.addSphere(MatId.TREE_LEAVES, t.lx - 0.75f * sc, cy - 0.18f * sc, t.lz - 0.42f * sc, 1.10f * sc, 0.90f * sc, 1.08f * sc, 3, 7, lc[0] * 0.94f, lc[1] * 0.96f, lc[2])

            // 10 Vibrant Hanging 3D Fruits gleaming cleanly around the outer canopy!
            for (fi in 0 until 10) {
                val ang = fi * TWO_PI / 10f + idx * 0.45f
                val elev = -0.35f + (fi % 3) * 0.38f
                val rad = (1.58f - abs(elev) * 0.45f) * sc
                val fx = t.lx + cos(ang) * rad
                val fy = cy + elev * 1.15f * sc
                val fz = t.lz + sin(ang) * rad
                m.addSphere(MatId.CANVAS_COLOR, fx, fy, fz, 0.135f, 0.135f, 0.135f, 3, 5, fc[0], fc[1], fc[2])
            }

            // Leaning Wooden Harvest Ladder propped right into the fruitful boughs!
            if (t.hasLadder) {
                val lx0 = t.lx + 1.48f; val lz0 = t.lz + 0.55f
                val lx1 = t.lx + 0.62f; val lz1 = t.lz + 0.25f
                val ly0 = m.gy(lx0, lz0) + 0.04f; val ly1 = cy + 0.25f
                m.addBeam(MatId.TIMBER_BARN, lx0, ly0, lz0 - 0.22f, lx1, ly1, lz1 - 0.22f, 0.032f, 0.032f, 4, 0.92f, 0.82f, 0.66f)
                m.addBeam(MatId.TIMBER_BARN, lx0, ly0, lz0 + 0.22f, lx1, ly1, lz1 + 0.22f, 0.032f, 0.032f, 4, 0.92f, 0.82f, 0.66f)
                for (r in 1..6) {
                    val f = r / 7.0f
                    val rx = lx0 + (lx1 - lx0) * f; val ry = ly0 + (ly1 - ly0) * f; val rz = lz0 + (lz1 - lz0) * f
                    m.addBeam(MatId.TIMBER_BARN, rx, ry, rz - 0.22f, rx, ry, rz + 0.22f, 0.022f, 0.022f, 4, 0.94f, 0.84f, 0.68f)
                }
            }

            // Overflowing Wicker Harvest Basket filled with freshly picked fruit beneath the tree!
            if (t.hasBasket) {
                val bx = t.lx - 0.92f; val bz = t.lz + 0.78f
                val by = m.gy(bx, bz) + 0.04f
                m.addCylinder(MatId.TIMBER_BARN, bx, by, bz, 0.25f, 0.34f, 0.42f, 8, 0.88f, 0.74f, 0.52f)
                m.addSphere(MatId.CANVAS_COLOR, bx, by + 0.45f, bz, 0.28f, 0.16f, 0.28f, 3, 6, fc[0], fc[1], fc[2])
            }
        }
    }

    private fun buildWellApiaryAndHarvestWagon(m: OrchardMeshBuilder) {
        // 1. Stone Irrigation Well & Shimmering Rainwater Basin at (lx = -1.6, lz = -3.8)
        val wx = -1.6f; val wz = -3.8f
        val wy = m.gy(wx, wz) + 0.04f
        m.addCylinder(MatId.STONE_LIGHT, wx, wy - 0.06f, wz, 1.18f, 1.14f, 0.88f, 10, 0.88f, 0.86f, 0.80f, capTop = false)
        m.addWaterDisc(wx, wz, 0.94f, wy + 0.72f, 8)
        // Timber well roof posts & pitched shingle hood
        m.addCylinder(MatId.TIMBER_DARK, wx - 0.96f, wy + 0.75f, wz, 0.08f, 0.07f, 1.55f, 6, 0.82f, 0.72f, 0.58f)
        m.addCylinder(MatId.TIMBER_DARK, wx + 0.96f, wy + 0.75f, wz, 0.08f, 0.07f, 1.55f, 6, 0.82f, 0.72f, 0.58f)
        m.addQuad(MatId.ROOF_TERRACOTTA, wx - 1.25f, wy + 2.22f, wz + 0.88f, wx + 1.25f, wy + 2.22f, wz + 0.88f, wx + 1.25f, wy + 2.88f, wz, wx - 1.25f, wy + 2.88f, wz, 0f, 0f, 2f, 1f, 0.94f, 0.62f, 0.42f)
        m.addQuad(MatId.ROOF_TERRACOTTA, wx + 1.25f, wy + 2.22f, wz - 0.88f, wx - 1.25f, wy + 2.22f, wz - 0.88f, wx - 1.25f, wy + 2.88f, wz, wx + 1.25f, wy + 2.88f, wz, 0f, 0f, 2f, 1f, 0.88f, 0.58f, 0.38f)

        // 2. 5 Pastel-Painted Wooden Honeybee Apiary Hives amid Wildflower Beds (lx = -18.0..-10.5, lz = 0.6)
        val hiveCols = arrayOf(
            floatArrayOf(0.96f, 0.86f, 0.42f),
            floatArrayOf(0.68f, 0.86f, 0.94f),
            floatArrayOf(0.96f, 0.76f, 0.78f),
            floatArrayOf(0.76f, 0.90f, 0.68f),
            floatArrayOf(0.96f, 0.92f, 0.80f)
        )
        for (hi in hiveCols.indices) {
            val hx = -17.8f + hi * 1.65f; val hz = 0.8f
            val hy = m.gy(hx, hz) + 0.04f
            val hc = hiveCols[hi]
            m.addBox(MatId.TIMBER_DARK, hx - 0.34f, hy, hz - 0.34f, hx + 0.34f, hy + 0.24f, hz + 0.34f, 0.78f, 0.68f, 0.54f)
            m.addBox(MatId.CANVAS_COLOR, hx - 0.36f, hy + 0.24f, hz - 0.36f, hx + 0.36f, hy + 0.96f, hz + 0.36f, hc[0], hc[1], hc[2])
            m.addBox(MatId.ROOF_TERRACOTTA, hx - 0.44f, hy + 0.96f, hz - 0.44f, hx + 0.44f, hy + 1.12f, hz + 0.44f, 0.90f, 0.58f, 0.38f)
            // Blooming wildflower tufts right in front of each hive
            m.addSphere(MatId.CANVAS_COLOR, hx + 0.25f, hy + 0.20f, hz + 0.78f, 0.24f, 0.16f, 0.24f, 3, 5, 0.98f, 0.82f, 0.18f)
            m.addSphere(MatId.CANVAS_COLOR, hx - 0.28f, hy + 0.18f, hz + 0.92f, 0.20f, 0.15f, 0.20f, 3, 5, 0.78f, 0.44f, 0.88f)
        }

        // 3. 4-Wheeled Wooden Fruit Harvest Wagon parked near East Orchard Gate (lx = +14.6, lz = -0.2)
        val wgx = 14.6f; val wgz = -0.2f
        val wgy = m.gy(wgx, wgz) + 0.05f
        m.addShadowBlob(wgx, wgz, 2.2f, 1.3f)
        // Oriented along X-axis facing East Gate (so wheels are on north/south Z sides — let's align cleanly along Z for crisp spoked wheels)
        m.addSpokedWheel(wgx - 0.94f, wgy + 0.58f, wgz - 1.12f, 0.58f, 0.10f, 8)
        m.addSpokedWheel(wgx + 0.94f, wgy + 0.58f, wgz - 1.12f, 0.58f, 0.10f, 8)
        m.addSpokedWheel(wgx - 0.94f, wgy + 0.52f, wgz + 1.12f, 0.52f, 0.10f, 8)
        m.addSpokedWheel(wgx + 0.94f, wgy + 0.52f, wgz + 1.12f, 0.52f, 0.10f, 8)
        m.addBox(MatId.TIMBER_BARN, wgx - 0.84f, wgy + 0.68f, wgz - 1.58f, wgx + 0.84f, wgy + 0.82f, wgz + 1.58f, 0.92f, 0.80f, 0.64f)
        m.addBox(MatId.TIMBER_BARN, wgx - 0.86f, wgy + 0.82f, wgz - 1.58f, wgx - 0.78f, wgy + 1.36f, wgz + 1.58f, 0.88f, 0.76f, 0.60f)
        m.addBox(MatId.TIMBER_BARN, wgx + 0.78f, wgy + 0.82f, wgz - 1.58f, wgx + 0.86f, wgy + 1.36f, wgz + 1.58f, 0.88f, 0.76f, 0.60f)
        // Overflowing fruit crates & cider barrel loaded inside the wagon!
        m.addFruitCrate(wgx - 0.36f, wgy + 0.82f, wgz - 0.88f, 0.88f, 0.16f, 0.18f)
        m.addFruitCrate(wgx + 0.36f, wgy + 0.82f, wgz - 0.88f, 0.92f, 0.82f, 0.18f)
        m.addFruitCrate(wgx - 0.36f, wgy + 0.82f, wgz - 0.18f, 0.98f, 0.52f, 0.22f)
        m.addFruitCrate(wgx + 0.36f, wgy + 0.82f, wgz - 0.18f, 0.88f, 0.16f, 0.18f)
        m.addBarrel(wgx, wgy + 0.82f, wgz + 0.78f, 0.34f, 0.78f)
    }

    // =========================================================================
    // LIVING ANIMATED ORCHARD PICKERS & FARMERS (1.72m Photorealistic Humans in Straw Sun Hats)
    // =========================================================================

    private class PickerPartBuf {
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

    fun buildOrchardPickerUnitMesh(): OrchardPickerUnitMesh {
        val body = PickerPartBuf()
        val coat = PickerPartBuf()
        val metal = PickerPartBuf()

        val skinR = 0.90f; val skinG = 0.72f; val skinB = 0.58f
        val bootR = 0.34f; val bootG = 0.22f; val bootB = 0.14f
        val trouserR = 0.38f; val trouserG = 0.34f; val trouserB = 0.28f
        val strawR = 0.94f; val strawG = 0.82f; val strawB = 0.46f
        val apronR = 0.95f; val apronG = 0.92f; val apronB = 0.84f

        // Bone 0: Country Boots & Trousers
        for (side in floatArrayOf(1f, -1f)) {
            val lx = side * 0.105f
            body.sphere(lx, 0.045f, 0.044f, 0.058f, 0.045f, 0.112f, 4, 7, 0, bootR, bootG, bootB)
            body.loft(
                arrayOf(
                    floatArrayOf(lx, 0.05f, 0f, 0.056f, 0.062f),
                    floatArrayOf(lx, 0.34f, -0.006f, 0.068f, 0.072f)
                ),
                8, 0, bootR * 1.08f, bootG * 1.08f, bootB * 1.08f
            )
            body.loft(
                arrayOf(
                    floatArrayOf(lx, 0.33f, -0.005f, 0.072f, 0.076f),
                    floatArrayOf(lx, 0.54f, 0.006f, 0.078f, 0.082f),
                    floatArrayOf(lx * 0.84f, 0.89f, 0f, 0.094f, 0.096f)
                ),
                9, 0, trouserR, trouserG, trouserB
            )
        }

        // Bone 1: Country Linen Shirt (coatVerts), Harvest Apron, Sculpted Face & Wide-Brimmed Straw Sun Hat!
        coat.loft(
            arrayOf(
                floatArrayOf(0f, 0.78f, 0f, 0.185f, 0.132f),
                floatArrayOf(0f, 1.00f, 0.005f, 0.175f, 0.128f),
                floatArrayOf(0f, 1.22f, 0.012f, 0.210f, 0.145f),
                floatArrayOf(0f, 1.38f, 0.008f, 0.222f, 0.136f),
                floatArrayOf(0f, 1.44f, 0.002f, 0.142f, 0.108f)
            ),
            12, 1, 0.94f, 0.94f, 0.94f
        )
        body.loft(
            arrayOf(
                floatArrayOf(0f, 0.62f, 0.102f, 0.145f, 0.044f),
                floatArrayOf(0f, 0.92f, 0.112f, 0.132f, 0.040f),
                floatArrayOf(0f, 1.18f, 0.118f, 0.112f, 0.034f)
            ),
            8, 1, apronR, apronG, apronB
        )
        body.loft(
            arrayOf(
                floatArrayOf(0f, 1.43f, 0.006f, 0.056f, 0.058f),
                floatArrayOf(0f, 1.51f, 0.008f, 0.052f, 0.054f)
            ),
            8, 1, skinR * 0.95f, skinG * 0.94f, skinB * 0.93f
        )
        body.sphere(0f, 1.605f, 0.010f, 0.094f, 0.112f, 0.102f, 6, 10, 1, skinR, skinG, skinB)
        body.sphere(0f, 1.592f, 0.112f, 0.018f, 0.026f, 0.020f, 3, 5, 1, skinR, skinG * 0.96f, skinB * 0.94f)
        for (es in floatArrayOf(1f, -1f)) {
            body.sphere(es * 0.036f, 1.615f, 0.092f, 0.015f, 0.011f, 0.010f, 3, 5, 1, 0.96f, 0.96f, 0.95f)
            metal.sphere(es * 0.036f, 1.615f, 0.099f, 0.008f, 0.008f, 0.006f, 3, 5, 1, 0.12f, 0.10f, 0.10f)
        }
        // Iconic Wide-Brimmed Woven Straw Orchard Sun Hat with crimson ribbon band!
        body.loft(
            arrayOf(
                floatArrayOf(0f, 1.672f, 0.002f, 0.228f, 0.232f),
                floatArrayOf(0f, 1.692f, 0.002f, 0.112f, 0.116f),
                floatArrayOf(0f, 1.768f, 0.000f, 0.098f, 0.102f),
                floatArrayOf(0f, 1.785f, 0.000f, 0.010f, 0.010f)
            ),
            12, 1, strawR, strawG, strawB
        )
        body.loft(
            arrayOf(
                floatArrayOf(0f, 1.690f, 0.002f, 0.116f, 0.120f),
                floatArrayOf(0f, 1.716f, 0.002f, 0.112f, 0.116f)
            ),
            12, 1, 0.82f, 0.20f, 0.22f
        )

        // Bone 2 (Left Arm) & Bone 3 (Right Arm)
        for (idx in 0 until 2) {
            val isLeft = (idx == 0)
            val bone = if (isLeft) 2 else 3
            val ax = if (isLeft) 0.220f else -0.220f
            coat.sphere(ax, 1.355f, 0.004f, 0.066f, 0.066f, 0.066f, 4, 7, bone, 0.94f, 0.94f, 0.94f)
            coat.loft(
                arrayOf(
                    floatArrayOf(ax, 1.35f, 0.004f, 0.060f, 0.062f),
                    floatArrayOf(ax * 1.05f, 1.18f, 0.014f, 0.054f, 0.056f)
                ),
                8, bone, 0.92f, 0.92f, 0.92f
            )
            body.loft(
                arrayOf(
                    floatArrayOf(ax * 1.05f, 1.18f, 0.014f, 0.048f, 0.050f),
                    floatArrayOf(ax * 1.09f, 0.92f, 0.036f, 0.042f, 0.044f)
                ),
                7, bone, skinR, skinG, skinB
            )
            body.sphere(ax * 1.10f, 0.865f, 0.046f, 0.036f, 0.054f, 0.042f, 4, 6, bone, skinR, skinG, skinB)
        }

        return OrchardPickerUnitMesh(body.toArray(), coat.toArray(), metal.toArray())
    }

    fun buildOrchardPickerActors(): List<OrchardPickerActor> = listOf(
        // 3 Pickers sorting fruit at the cider barn table & tending apple/pear trees!
        OrchardPickerActor(OrchardPickerRole.HARVEST_PICKER, -9.5f, -3.35f, PI.toFloat(), 0.34f, 0.62f, 0.34f, 0.4f, 0),
        OrchardPickerActor(OrchardPickerRole.HARVEST_PICKER, 11.4f, -6.4f, (PI * 0.5).toFloat(), 0.86f, 0.34f, 0.28f, 1.8f, 0),
        OrchardPickerActor(OrchardPickerRole.HARVEST_PICKER, -10.2f, 5.4f, (PI * 0.5).toFloat(), 0.28f, 0.48f, 0.76f, 3.2f, 0),
        // 3 Pickers strolling down the sunlit orchard harvest aisles!
        OrchardPickerActor(OrchardPickerRole.GROVE_WALKER, 0.0f, -8.0f, 0f, 0.88f, 0.68f, 0.24f, 0.0f, 0),
        OrchardPickerActor(OrchardPickerRole.GROVE_WALKER, 10.0f, 0.0f, 0f, 0.62f, 0.34f, 0.54f, 2.2f, 0),
        OrchardPickerActor(OrchardPickerRole.GROVE_WALKER, -6.0f, 8.0f, 0f, 0.30f, 0.58f, 0.46f, 4.1f, 1)
    )
}
