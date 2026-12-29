package com.example.anno3d

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class WorldMarketplaceData(
    val matChunks: List<WorldMatChunk>,
    val shadowVerts: FloatArray,
    val waterVerts: FloatArray
)

data class MarketCitizenUnitMesh(
    val bodyVerts: FloatArray,
    val coatVerts: FloatArray,
    val metalVerts: FloatArray
)

enum class MarketCitizenRole {
    MERCHANT,
    SHOPPER
}

data class MarketCitizenActor(
    val role: MarketCitizenRole,
    val homeLx: Float,
    val homeLz: Float,
    val faceYaw: Float,
    val coatR: Float,
    val coatG: Float,
    val coatB: Float,
    val phaseOffset: Float,
    val loopIndex: Int,
    val walkSpeed: Float
)

/**
 * Ultra-Precision Anno 1800 Old World Grand Marketplace ("아노 대시장")
 * Located at (MARKETPLACE_X = 120, MARKETPLACE_Z = 90) in the SE Commercial Quarter,
 * strictly outside the locked ±72 x ±62 village, scaled by OUTER_LANDMARK_SCALE
 * so 아노 시청 (Town Hall) remains the largest and tallest landmark in the world.
 */
object WorldMarketplaceBuilder {

    internal const val VERTEX_FLOATS = 11
    internal const val TWO_PI = (PI * 2.0).toFloat()
    private const val MAX_VERTS_PER_CHUNK = 24000

    internal fun lin(c: Float): Float = c.coerceIn(0f, 1f).pow(2.2f)

    internal fun renderedTerrainY(px: Float, pz: Float): Float =
        WorldMilitaryBarracksBuilder.renderedTerrainY(px, pz)

    internal class MarketMeshBuilder(
        private val ox: Float,
        private val oz: Float
    ) {
        internal class Bucket(val mat: MatId, val custom: CustomWorldMat) {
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

        private val buckets = ArrayList<Bucket>(24)
        private val finishedChunks = ArrayList<WorldMatChunk>(32)
        private var shadowArr = FloatArray(1024 * 3)
        private var shadowSize = 0
        private var waterArr = FloatArray(512 * 5)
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
            custom: CustomWorldMat = CustomWorldMat.NONE,
            doubleSided: Boolean = false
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
            val bk = bucket(mat, custom, if (doubleSided) 8 else 4)
            val i0 = bk.pushVert(ox + x0, y0, oz + z0, nx, ny, nz, u0, v0, lr, lg, lb)
            val i1 = bk.pushVert(ox + x1, y1, oz + z1, nx, ny, nz, u1, v0, lr, lg, lb)
            val i2 = bk.pushVert(ox + x2, y2, oz + z2, nx, ny, nz, u1, v1, lr, lg, lb)
            val i3 = bk.pushVert(ox + x3, y3, oz + z3, nx, ny, nz, u0, v1, lr, lg, lb)
            bk.pushTri(i0, i1, i2); bk.pushTri(i0, i2, i3)
            if (doubleSided) {
                val j0 = bk.pushVert(ox + x0, y0, oz + z0, -nx, -ny, -nz, u0, v0, lr * 0.88f, lg * 0.88f, lb * 0.88f)
                val j1 = bk.pushVert(ox + x1, y1, oz + z1, -nx, -ny, -nz, u1, v0, lr * 0.88f, lg * 0.88f, lb * 0.88f)
                val j2 = bk.pushVert(ox + x2, y2, oz + z2, -nx, -ny, -nz, u1, v1, lr * 0.88f, lg * 0.88f, lb * 0.88f)
                val j3 = bk.pushVert(ox + x3, y3, oz + z3, -nx, -ny, -nz, u0, v1, lr * 0.88f, lg * 0.88f, lb * 0.88f)
                bk.pushTri(j0, j2, j1); bk.pushTri(j0, j3, j2)
            }
        }

        fun addBox(
            mat: MatId,
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            r: Float = 1f, g: Float = 1f, b: Float = 1f,
            uvScale: Float = 0.5f,
            custom: CustomWorldMat = CustomWorldMat.NONE,
            skipBottom: Boolean = true
        ) {
            val w = abs(x1 - x0); val h = abs(y1 - y0); val d = abs(z1 - z0)
            addQuad(mat, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 0f, 0f, w * uvScale, h * uvScale, r, g, b, custom)
            addQuad(mat, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 0f, 0f, w * uvScale, h * uvScale, r * 0.92f, g * 0.92f, b * 0.92f, custom)
            addQuad(mat, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, 0f, 0f, d * uvScale, h * uvScale, r * 0.95f, g * 0.95f, b * 0.95f, custom)
            addQuad(mat, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, 0f, 0f, d * uvScale, h * uvScale, r * 0.90f, g * 0.90f, b * 0.90f, custom)
            addQuad(mat, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, 0f, 0f, w * uvScale, d * uvScale, r * 1.04f, g * 1.04f, b * 1.04f, custom)
            if (!skipBottom) {
                addQuad(mat, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, 0f, 0f, w * uvScale, d * uvScale, r * 0.72f, g * 0.72f, b * 0.72f, custom)
            }
        }

        /** True radially-aligned beveled stone arch voussoir ring facing +/-Z! */
        fun addVoussoirArchZ(
            mat: MatId,
            cx: Float, springY: Float, cz: Float,
            rIn: Float, rOut: Float, halfDepth: Float,
            segs: Int = 13,
            r: Float = 0.96f, g: Float = 0.93f, b: Float = 0.87f,
            custom: CustomWorldMat = CustomWorldMat.PALACE_LIMESTONE
        ) {
            for (s in 0 until segs) {
                val isKey = (s == segs / 2)
                val a0 = PI.toFloat() * s / segs
                val a1 = PI.toFloat() * (s + 1) / segs
                val ro = if (isKey) rOut + 0.14f else rOut
                val hd = if (isKey) halfDepth + 0.08f else halfDepth
                val ri = if (isKey) rIn - 0.04f else rIn
                val x0i = cx + cos(a0) * ri; val y0i = springY + sin(a0) * ri
                val x1i = cx + cos(a1) * ri; val y1i = springY + sin(a1) * ri
                val x0o = cx + cos(a0) * ro; val y0o = springY + sin(a0) * ro
                val x1o = cx + cos(a1) * ro; val y1o = springY + sin(a1) * ro
                val shade = if (isKey) 1.04f else (if (s % 2 == 0) 0.99f else 0.93f)
                val cr = r * shade; val cg = g * shade; val cb = b * shade
                // Front face (+hd)
                addQuad(mat, x0i, y0i, cz + hd, x0o, y0o, cz + hd, x1o, y1o, cz + hd, x1i, y1i, cz + hd, 0f, 0f, 0.5f, 0.5f, cr, cg, cb, custom)
                // Back face (-hd)
                addQuad(mat, x1i, y1i, cz - hd, x1o, y1o, cz - hd, x0o, y0o, cz - hd, x0i, y0i, cz - hd, 0f, 0f, 0.5f, 0.5f, cr * 0.90f, cg * 0.90f, cb * 0.90f, custom)
                // Intrados (inner underside curve)
                addQuad(mat, x0i, y0i, cz - hd, x0i, y0i, cz + hd, x1i, y1i, cz + hd, x1i, y1i, cz - hd, 0f, 0f, 0.6f, 0.4f, cr * 0.80f, cg * 0.80f, cb * 0.80f, custom)
                // Extrados (outer rim)
                addQuad(mat, x1o, y1o, cz - hd, x1o, y1o, cz + hd, x0o, y0o, cz + hd, x0o, y0o, cz - hd, 0f, 0f, 0.6f, 0.4f, cr * 1.03f, cg * 1.03f, cb * 1.03f, custom)
                if (isKey) {
                    // Keystone side bevels
                    addQuad(mat, x0i, y0i, cz - hd, x0o, y0o, cz - hd, x0o, y0o, cz + hd, x0i, y0i, cz + hd, 0f, 0f, 0.4f, 0.4f, cr * 0.92f, cg * 0.92f, cb * 0.92f, custom)
                    addQuad(mat, x1i, y1i, cz + hd, x1o, y1o, cz + hd, x1o, y1o, cz - hd, x1i, y1i, cz - hd, 0f, 0f, 0.4f, 0.4f, cr * 0.92f, cg * 0.92f, cb * 0.92f, custom)
                }
            }
        }

        fun addCylinder(
            mat: MatId,
            cx: Float, y0: Float, cz: Float,
            rBot: Float, rTop: Float, h: Float,
            segs: Int = 10,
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

        fun addHollowOctagonWall(
            mat: MatId,
            cx: Float, y0: Float, cz: Float,
            rOut: Float, rIn: Float, h: Float,
            segs: Int = 8,
            r: Float = 1f, g: Float = 1f, b: Float = 1f,
            custom: CustomWorldMat = CustomWorldMat.NONE
        ) {
            val y1 = y0 + h
            for (i in 0 until segs) {
                val a0 = (i + 0.5f) / segs * TWO_PI
                val a1 = (i + 1.5f) / segs * TWO_PI
                val c0 = cos(a0); val s0 = sin(a0)
                val c1 = cos(a1); val s1 = sin(a1)
                addQuad(mat, cx + c0 * rOut, y0, cz + s0 * rOut, cx + c1 * rOut, y0, cz + s1 * rOut, cx + c1 * rOut, y1, cz + s1 * rOut, cx + c0 * rOut, y1, cz + s0 * rOut, 0f, 0f, 1.2f, h * 0.7f, r, g, b, custom)
                addQuad(mat, cx + c1 * rIn, y0, cz + s1 * rIn, cx + c0 * rIn, y0, cz + s0 * rIn, cx + c0 * rIn, y1, cz + s0 * rIn, cx + c1 * rIn, y1, cz + s1 * rIn, 0f, 0f, 1.2f, h * 0.7f, r * 0.80f, g * 0.84f, b * 0.88f, custom)
                addQuad(mat, cx + c0 * rOut, y1, cz + s0 * rOut, cx + c1 * rOut, y1, cz + s1 * rOut, cx + c1 * rIn, y1, cz + s1 * rIn, cx + c0 * rIn, y1, cz + s0 * rIn, 0f, 0f, 1.2f, 0.4f, r * 1.05f, g * 1.05f, b * 1.05f, custom)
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

        fun addCatenaryChain(
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            sag: Float = 0.24f, segs: Int = 6, rad: Float = 0.022f,
            r: Float = 0.20f, g: Float = 0.22f, b: Float = 0.26f
        ) {
            var px = x0; var py = y0; var pz = z0
            for (i in 1..segs) {
                val t = i.toFloat() / segs
                val nx = x0 + (x1 - x0) * t
                val nz = z0 + (z1 - z0) * t
                val ny = y0 + (y1 - y0) * t - sin(t * PI.toFloat()) * sag
                addBeam(MatId.CANVAS_COLOR, px, py, pz, nx, ny, nz, rad, rad, 4, r, g, b)
                px = nx; py = ny; pz = nz
            }
        }

        fun addPendantLantern(lx: Float, topY: Float, lz: Float, drop: Float = 0.42f, scale: Float = 1.0f) {
            val bodyTop = topY - drop
            addBeam(MatId.CANVAS_COLOR, lx, topY, lz, lx, bodyTop, lz, 0.018f * scale, 0.018f * scale, 4, 0.18f, 0.20f, 0.24f)
            // Iron cap
            addCylinder(MatId.CANVAS_COLOR, lx, bodyTop - 0.10f * scale, lz, 0.16f * scale, 0.03f * scale, 0.12f * scale, 6, 0.18f, 0.20f, 0.24f)
            // Glowing amber lantern glass
            addCylinder(MatId.CANVAS_COLOR, lx, bodyTop - 0.34f * scale, lz, 0.10f * scale, 0.14f * scale, 0.24f * scale, 6, 1.00f, 0.86f, 0.42f)
            // Bottom finial
            addCylinder(MatId.CANVAS_COLOR, lx, bodyTop - 0.42f * scale, lz, 0.02f * scale, 0.11f * scale, 0.08f * scale, 6, 0.18f, 0.20f, 0.24f)
        }

        fun addWaterDisc(cx: Float, cz: Float, radius: Float, wy: Float, segs: Int = 12) {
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
                val a0 = (i + 0.5f) / segs * TWO_PI
                val a1 = (i + 1.5f) / segs * TWO_PI
                val c0 = cos(a0); val s0 = sin(a0)
                val c1 = cos(a1); val s1 = sin(a1)
                push(cx, cz, 0.5f, 0.5f)
                push(cx + c1 * radius, cz + s1 * radius, 0.5f + c1 * 0.5f, 0.5f + s1 * 0.5f)
                push(cx + c0 * radius, cz + s0 * radius, 0.5f + c0 * 0.5f, 0.5f + s0 * 0.5f)
            }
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

        fun addSpokedWheel(cx: Float, cy: Float, cz: Float, radius: Float, thickness: Float, spokes: Int = 12) {
            val innerR = radius * 0.84f
            val halfT = thickness * 0.5f
            addBeam(MatId.TIMBER_DARK, cx - halfT * 1.55f, cy, cz, cx + halfT * 1.55f, cy, cz, radius * 0.21f, radius * 0.21f, 8, 0.86f, 0.78f, 0.68f, capEnds = true)
            addBeam(MatId.CANVAS_COLOR, cx - halfT * 1.75f, cy, cz, cx + halfT * 1.75f, cy, cz, radius * 0.11f, radius * 0.11f, 6, 0.24f, 0.26f, 0.30f, capEnds = true)
            val rimSegs = 16
            for (i in 0 until rimSegs) {
                val a0 = i.toFloat() / rimSegs * TWO_PI
                val a1 = (i + 1).toFloat() / rimSegs * TWO_PI
                val y0 = cy + sin(a0) * radius; val z0 = cz + cos(a0) * radius
                val y1 = cy + sin(a1) * radius; val z1 = cz + cos(a1) * radius
                val iy0 = cy + sin(a0) * innerR; val iz0 = cz + cos(a0) * innerR
                val iy1 = cy + sin(a1) * innerR; val iz1 = cz + cos(a1) * innerR
                addQuad(MatId.CANVAS_COLOR, cx - halfT, y0, z0, cx + halfT, y0, z0, cx + halfT, y1, z1, cx - halfT, y1, z1, 0f, 0f, 1f, 1f, 0.22f, 0.24f, 0.28f)
                addQuad(MatId.TIMBER_BARN, cx + halfT, iy0, iz0, cx + halfT, y0, z0, cx + halfT, y1, z1, cx + halfT, iy1, iz1, 0f, 0f, 1f, 1f, 0.94f, 0.88f, 0.80f)
                addQuad(MatId.TIMBER_BARN, cx - halfT, y0, z0, cx - halfT, iy0, iz0, cx - halfT, iy1, iz1, cx - halfT, y1, z1, 0f, 0f, 1f, 1f, 0.86f, 0.80f, 0.72f)
            }
            for (s in 0 until spokes) {
                val ang = s.toFloat() / spokes * TWO_PI
                addBeam(MatId.TIMBER_BARN, cx, cy, cz, cx, cy + sin(ang) * innerR, cz + cos(ang) * innerR, radius * 0.052f, radius * 0.042f, 5, 0.95f, 0.88f, 0.80f)
            }
        }

        fun addBarrel(cx: Float, yBase: Float, cz: Float, rMid: Float = 0.34f, h: Float = 0.82f) {
            val rEnd = rMid * 0.82f
            addCylinder(MatId.TIMBER_BARN, cx, yBase, cz, rEnd, rMid, h * 0.5f, 12, 0.92f, 0.80f, 0.64f, capTop = false)
            addCylinder(MatId.TIMBER_BARN, cx, yBase + h * 0.5f, cz, rMid, rEnd, h * 0.5f, 12, 0.94f, 0.82f, 0.66f, capTop = true)
            // Recessed top lid rim
            addHollowOctagonWall(MatId.TIMBER_DARK, cx, yBase + h - 0.02f, cz, rEnd, rEnd * 0.86f, 0.045f, 12, 0.84f, 0.72f, 0.56f)
            // 3 Forged iron hoops
            addCylinder(MatId.CANVAS_COLOR, cx, yBase + h * 0.14f, cz, rMid * 0.91f, rMid * 0.96f, 0.042f, 12, 0.22f, 0.23f, 0.27f, capTop = false)
            addCylinder(MatId.CANVAS_COLOR, cx, yBase + h * 0.48f, cz, rMid * 1.01f, rMid * 1.01f, 0.038f, 12, 0.22f, 0.23f, 0.27f, capTop = false)
            addCylinder(MatId.CANVAS_COLOR, cx, yBase + h * 0.80f, cz, rMid * 0.96f, rMid * 0.91f, 0.042f, 12, 0.22f, 0.23f, 0.27f, capTop = false)
        }

        /** Smooth vertical sRGB-to-linear gradient quad for sky-reflective European architectural glass. */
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

        /**
         * Exact Locked-Village Living Alpha-Cutout 3D V-Cupped Broadleaf Bough Card
         * (MatId.TREE_LEAVES + CustomWorldMat.NONE, sampling the 3x2 foliage atlas with wind-sway shader!).
         */
        fun addLeafBoughCard(
            lcx: Float, cy: Float, lcz: Float,
            cardW: Float, cardH: Float,
            yaw: Float, tilt: Float,
            cr: Float, cg: Float, cb: Float,
            row: Int = 0, col: Int = 0,
            crownCx: Float = lcx, crownCy: Float = cy - 0.5f, crownCz: Float = lcz
        ) {
            val bk = bucket(MatId.TREE_LEAVES, CustomWorldMat.NONE, 6)
            val u0 = col / 3f + 0.012f; val u1 = (col + 1) / 3f - 0.012f; val uMid = (u0 + u1) * 0.5f
            val v0 = row / 2f + 0.014f; val v1 = (row + 1) / 2f - 0.014f
            val cs = cos(yaw); val sn = sin(yaw)
            val ct = cos(tilt); val st = sin(tilt)
            val hw = cardW * 0.5f; val hh = cardH * 0.5f; val cupDepth = cardW * 0.16f
            fun pushPt(lx: Float, ly: Float, lz: Float, u: Float, v: Float, bright: Float): Int {
                val ty = ly * ct - lz * st; val tz = ly * st + lz * ct
                val plx = lcx + lx * cs + tz * sn
                val ply = cy + ty
                val plz = lcz - lx * sn + tz * cs
                var nx = (plx - crownCx) * 0.72f
                var ny = (ply - crownCy) * 0.85f + 0.42f
                var nz = (plz - crownCz) * 0.72f
                val inv = 1f / max(1e-4f, sqrt(nx * nx + ny * ny + nz * nz))
                nx *= inv; ny *= inv; nz *= inv
                return bk.pushVert(
                    ox + plx, ply, oz + plz, nx, ny, nz, u, v,
                    lin((cr * bright).coerceAtMost(1.0f)),
                    lin((cg * bright).coerceAtMost(1.0f)),
                    lin((cb * bright).coerceAtMost(1.0f))
                )
            }
            val bL = pushPt(-hw, -hh, cupDepth, u0, v1, 0.82f)
            val bM = pushPt(0f, -hh, -cupDepth * 0.35f, uMid, v1, 0.86f)
            val bR = pushPt(hw, -hh, cupDepth, u1, v1, 0.82f)
            val tL = pushPt(-hw, hh, cupDepth, u0, v0, 1.08f)
            val tM = pushPt(0f, hh, -cupDepth * 0.35f, uMid, v0, 1.12f)
            val tR = pushPt(hw, hh, cupDepth, u1, v0, 1.08f)
            bk.pushTri(bL, bM, tM); bk.pushTri(bL, tM, tL)
            bk.pushTri(bM, bR, tR); bk.pushTri(bM, tR, tM)
        }

        /**
         * Photorealistic Recessed 6-Pane European Baroque Casement Window facing +Z or -Z:
         * Carved limestone sill + corbel brackets + surround + cornice lintel + keystone,
         * deep dark-oak outer frame, sky-reflective gradient glass + diagonal sunlit reflection glint +
         * parted cream interior curtains, crisp cream-white 6-pane wooden sash muntins,
         * optional louvered heritage-teal shutters with wrought-iron strap hinges, and
         * optional terracotta geranium flower box with living alpha-cutout leaves!
         */
        fun addCasementWindowZ(
            wx: Float, wy: Float, wz: Float,
            w: Float, h: Float,
            facingSouth: Boolean,
            withShutters: Boolean = true,
            withFlowerBox: Boolean = false
        ) {
            val s = if (facingSouth) 1f else -1f
            val hw = w * 0.5f; val hh = h * 0.5f
            val zWall = wz
            val zFrame0 = zWall + min(0f, s * 0.11f); val zFrame1 = zWall + max(0f, s * 0.11f)
            val glassZ = zWall + s * 0.125f
            val sashZ0 = zWall + min(s * 0.12f, s * 0.165f); val sashZ1 = zWall + max(s * 0.12f, s * 0.165f)
            val sillZ0 = zWall + min(0f, s * 0.30f); val sillZ1 = zWall + max(0f, s * 0.30f)

            // Carved limestone window surround, protruding sill + twin corbel brackets + crowned cornice lintel + keystone
            addBox(MatId.STONE_LIGHT, wx - hw - 0.16f, wy - hh - 0.14f, zWall - 0.04f, wx + hw + 0.16f, wy + hh + 0.12f, zWall + s * 0.10f, 0.96f, 0.93f, 0.87f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            addBox(MatId.STONE_LIGHT, wx - hw - 0.22f, wy - hh - 0.18f, sillZ0, wx + hw + 0.22f, wy - hh - 0.02f, sillZ1, 0.99f, 0.96f, 0.90f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            for (side in floatArrayOf(-1f, 1f)) {
                val cx = wx + side * (hw - 0.06f)
                addBox(MatId.STONE_LIGHT, cx - 0.09f, wy - hh - 0.34f, zWall + min(0f, s * 0.24f), cx + 0.09f, wy - hh - 0.16f, zWall + max(0f, s * 0.24f), 0.93f, 0.90f, 0.84f, 0.6f, CustomWorldMat.PALACE_LIMESTONE)
            }
            addBox(MatId.STONE_LIGHT, wx - hw - 0.26f, wy + hh + 0.08f, zWall + min(0f, s * 0.26f), wx + hw + 0.26f, wy + hh + 0.26f, zWall + max(0f, s * 0.26f), 1.00f, 0.97f, 0.91f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            addBox(MatId.STONE_LIGHT, wx - 0.13f, wy + hh + 0.02f, zWall + min(0f, s * 0.29f), wx + 0.13f, wy + hh + 0.30f, zWall + max(0f, s * 0.29f), 1.00f, 0.98f, 0.92f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)

            // Deep recessed dark oak outer frame
            addBox(MatId.TIMBER_DARK, wx - hw - 0.05f, wy - hh - 0.04f, zFrame0, wx + hw + 0.05f, wy + hh + 0.04f, zFrame1, 0.44f, 0.32f, 0.22f, 0.7f)

            // Smooth sky-reflective European window glass gradient + parted cream curtains + sunlit diagonal glint!
            val gHW = hw - 0.06f; val gHH = hh - 0.06f
            if (facingSouth) {
                addGradientQuad(MatId.CANVAS_COLOR, wx - gHW, wy - gHH, glassZ, wx + gHW, wy - gHH, glassZ, wx + gHW, wy + gHH, glassZ, wx - gHW, wy + gHH, glassZ, 0.18f, 0.26f, 0.36f, 0.48f, 0.66f, 0.82f, CustomWorldMat.NONE)
                addQuad(MatId.CANVAS_COLOR, wx - gHW, wy - gHH, glassZ + 0.008f, wx - gHW + w * 0.21f, wy - gHH, glassZ + 0.008f, wx - gHW + w * 0.14f, wy + gHH, glassZ + 0.008f, wx - gHW, wy + gHH, glassZ + 0.008f, 0f, 0f, 1f, 1f, 0.85f, 0.80f, 0.70f, CustomWorldMat.NONE)
                addQuad(MatId.CANVAS_COLOR, wx + gHW - w * 0.21f, wy - gHH, glassZ + 0.008f, wx + gHW, wy - gHH, glassZ + 0.008f, wx + gHW, wy + gHH, glassZ + 0.008f, wx + gHW - w * 0.14f, wy + gHH, glassZ + 0.008f, 0f, 0f, 1f, 1f, 0.85f, 0.80f, 0.70f, CustomWorldMat.NONE)
                addQuad(MatId.CANVAS_COLOR, wx - gHW * 0.50f, wy - gHH * 0.18f, glassZ + 0.015f, wx - gHW * 0.14f, wy - gHH * 0.18f, glassZ + 0.015f, wx + gHW * 0.56f, wy + gHH * 0.84f, glassZ + 0.015f, wx + gHW * 0.20f, wy + gHH * 0.84f, glassZ + 0.015f, 0f, 0f, 1f, 1f, 0.88f, 0.94f, 0.98f, CustomWorldMat.NONE)
            } else {
                addGradientQuad(MatId.CANVAS_COLOR, wx + gHW, wy - gHH, glassZ, wx - gHW, wy - gHH, glassZ, wx - gHW, wy + gHH, glassZ, wx + gHW, wy + gHH, glassZ, 0.16f, 0.23f, 0.32f, 0.44f, 0.60f, 0.76f, CustomWorldMat.NONE)
                addQuad(MatId.CANVAS_COLOR, wx + gHW, wy - gHH, glassZ - 0.008f, wx + gHW - w * 0.19f, wy - gHH, glassZ - 0.008f, wx + gHW - w * 0.13f, wy + gHH, glassZ - 0.008f, wx + gHW, wy + gHH, glassZ - 0.008f, 0f, 0f, 1f, 1f, 0.80f, 0.76f, 0.67f, CustomWorldMat.NONE)
                addQuad(MatId.CANVAS_COLOR, wx - gHW + w * 0.19f, wy - gHH, glassZ - 0.008f, wx - gHW, wy - gHH, glassZ - 0.008f, wx - gHW, wy + gHH, glassZ - 0.008f, wx - gHW + w * 0.13f, wy + gHH, glassZ - 0.008f, 0f, 0f, 1f, 1f, 0.80f, 0.76f, 0.67f, CustomWorldMat.NONE)
            }

            // Crisp cream-white 6-pane wooden casement sash muntins
            addBox(MatId.WALL_CREAM, wx - 0.032f, wy - gHH, sashZ0, wx + 0.032f, wy + gHH, sashZ1, 0.96f, 0.94f, 0.89f, 0.8f)
            for (ry in floatArrayOf(-0.20f, 0.24f)) {
                addBox(MatId.WALL_CREAM, wx - gHW, wy + h * ry - 0.024f, sashZ0, wx + gHW, wy + h * ry + 0.024f, sashZ1, 0.96f, 0.94f, 0.89f, 0.8f)
            }
            addBox(MatId.WALL_CREAM, wx - gHW - 0.025f, wy - gHH, sashZ0, wx - gHW + 0.025f, wy + gHH, sashZ1, 0.94f, 0.92f, 0.87f, 0.8f)
            addBox(MatId.WALL_CREAM, wx + gHW - 0.025f, wy - gHH, sashZ0, wx + gHW + 0.025f, wy + gHH, sashZ1, 0.94f, 0.92f, 0.87f, 0.8f)

            // Heritage-teal louvered timber shutters + horizontal louver slats + forged iron strap hinges
            if (withShutters) {
                val shW = w * 0.42f
                val shZ0 = zWall + min(s * 0.11f, s * 0.17f); val shZ1 = zWall + max(s * 0.11f, s * 0.17f)
                for (side in floatArrayOf(-1f, 1f)) {
                    val sx0 = if (side < 0f) wx - hw - 0.16f - shW else wx + hw + 0.16f
                    val sx1 = if (side < 0f) wx - hw - 0.16f else wx + hw + 0.16f + shW
                    addBox(MatId.TIMBER_BARN, sx0, wy - hh, shZ0, sx1, wy + hh, shZ1, 0.22f, 0.44f, 0.36f, 0.75f)
                    for (sl in 0..4) {
                        val sy = wy - hh + 0.16f + sl * ((h - 0.32f) / 4f)
                        addBox(MatId.TIMBER_BARN, sx0 + 0.05f, sy - 0.026f, shZ0 + s * 0.02f, sx1 - 0.05f, sy + 0.026f, shZ1 + s * 0.025f, 0.17f, 0.36f, 0.29f, 0.8f)
                    }
                    for (hy in floatArrayOf(-hh * 0.62f, hh * 0.62f)) {
                        val hx0 = if (side < 0f) sx1 - 0.16f else sx0
                        val hx1 = if (side < 0f) sx1 else sx0 + 0.16f
                        addBox(MatId.CANVAS_COLOR, hx0, wy + hy - 0.025f, shZ0 + s * 0.03f, hx1, wy + hy + 0.025f, shZ1 + s * 0.035f, 0.22f, 0.24f, 0.28f, 0.8f)
                    }
                }
            }

            // Lush terracotta/oak window flower box with living alpha-cutout leaf cards & vivid geranium blooms!
            if (withFlowerBox) {
                val fbZ0 = zWall + min(s * 0.14f, s * 0.44f); val fbZ1 = zWall + max(s * 0.14f, s * 0.44f)
                val fbMidZ = (fbZ0 + fbZ1) * 0.5f
                addBox(MatId.TIMBER_BARN, wx - hw - 0.06f, wy - hh - 0.28f, fbZ0, wx + hw + 0.06f, wy - hh - 0.02f, fbZ1, 0.84f, 0.68f, 0.50f)
                addBox(MatId.ROOF_TERRACOTTA, wx - hw, wy - hh - 0.24f, fbZ0 + s * 0.03f, wx + hw, wy - hh - 0.01f, fbZ1 - s * 0.03f, 0.88f, 0.50f, 0.32f)
                for (fi in -2..2) {
                    val fx = wx + fi * (w * 0.19f)
                    addLeafBoughCard(fx, wy - hh + 0.08f, fbMidZ, 0.34f, 0.28f, 0.35f + fi * 0.55f, 0.22f, 0.28f, 0.58f, 0.22f, row = 0, col = (fi + 4) % 3, crownCx = wx, crownCy = wy - hh, crownCz = fbMidZ)
                    val br = if (fi % 3 == 0) 0.96f else if (fi % 3 == 1) 0.98f else 0.95f
                    val bg = if (fi % 3 == 0) 0.20f else if (fi % 3 == 1) 0.72f else 0.38f
                    val bb = if (fi % 3 == 0) 0.24f else if (fi % 3 == 1) 0.16f else 0.48f
                    addSphere(MatId.CANVAS_COLOR, fx, wy - hh + 0.18f, fbMidZ + s * 0.04f, 0.085f, 0.08f, 0.085f, 3, 5, br, bg, bb)
                }
            }
        }

        fun addLanternPost(lx: Float, lz: Float, height: Float = 3.60f) {
            val y0 = gy(lx, lz) + 0.04f
            // Fluted octagonal limestone plinth + cast-iron base collar & tapered column
            addCylinder(MatId.STONE_LIGHT, lx, y0 - 0.08f, lz, 0.34f, 0.28f, 0.24f, 8, 0.90f, 0.88f, 0.83f, CustomWorldMat.PALACE_LIMESTONE)
            addCylinder(MatId.STONE_LIGHT, lx, y0 + 0.16f, lz, 0.26f, 0.22f, 0.18f, 8, 0.95f, 0.92f, 0.86f, CustomWorldMat.PALACE_LIMESTONE)
            addCylinder(MatId.CANVAS_COLOR, lx, y0 + 0.34f, lz, 0.15f, 0.082f, 0.76f, 8, 0.18f, 0.20f, 0.24f)
            addCylinder(MatId.CANVAS_COLOR, lx, y0 + 1.10f, lz, 0.072f, 0.050f, height - 1.10f, 8, 0.20f, 0.22f, 0.26f)
            // Ornamental ladder crossbar + twin curved scroll brackets + hanging floral basket!
            addBox(MatId.CANVAS_COLOR, lx - 0.38f, y0 + height - 0.56f, lz - 0.03f, lx + 0.38f, y0 + height - 0.49f, lz + 0.03f, 0.22f, 0.24f, 0.28f)
            for (s in floatArrayOf(-1f, 1f)) {
                addSphere(MatId.CANVAS_COLOR, lx + s * 0.38f, y0 + height - 0.525f, lz, 0.048f, 0.048f, 0.048f, 3, 5, 0.96f, 0.80f, 0.28f, CustomWorldMat.PALACE_GOLD)
                addBeam(MatId.CANVAS_COLOR, lx, y0 + height - 0.24f, lz, lx + s * 0.24f, y0 + height + 0.04f, lz, 0.020f, 0.020f, 4, 0.20f, 0.22f, 0.26f)
                // Hanging wrought-iron flower basket with living alpha-cutout leaves & blossoms!
                val bx = lx + s * 0.28f; val by = y0 + height - 0.86f
                addBeam(MatId.CANVAS_COLOR, bx, y0 + height - 0.54f, lz, bx, by + 0.14f, lz, 0.010f, 0.010f, 4, 0.22f, 0.24f, 0.28f)
                addCylinder(MatId.ROOF_TERRACOTTA, bx, by, lz, 0.09f, 0.14f, 0.14f, 7, 0.86f, 0.52f, 0.34f)
                addLeafBoughCard(bx, by + 0.18f, lz, 0.28f, 0.22f, s * 0.8f, 0.20f, 0.28f, 0.58f, 0.22f, row = 0, col = if (s > 0f) 1 else 2, crownCx = bx, crownCy = by + 0.10f, crownCz = lz)
                addSphere(MatId.CANVAS_COLOR, bx, by + 0.22f, lz, 0.075f, 0.065f, 0.075f, 3, 5, if (s > 0f) 0.96f else 0.98f, if (s > 0f) 0.22f else 0.72f, if (s > 0f) 0.28f else 0.18f)
            }
            // Hexagonal brass-trimmed glass lantern cage with warm frosted glass & beveled wrought-iron spire cap
            val lTop = y0 + height
            addCylinder(MatId.CANVAS_COLOR, lx, lTop - 0.05f, lz, 0.17f, 0.14f, 0.07f, 6, 0.20f, 0.22f, 0.26f)
            addCylinder(MatId.CANVAS_COLOR, lx, lTop + 0.01f, lz, 0.145f, 0.145f, 0.025f, 6, 0.92f, 0.76f, 0.28f, CustomWorldMat.PALACE_GOLD)
            addCylinder(MatId.CANVAS_COLOR, lx, lTop + 0.03f, lz, 0.13f, 0.19f, 0.36f, 6, 0.98f, 0.92f, 0.72f)
            addCylinder(MatId.CANVAS_COLOR, lx, lTop + 0.37f, lz, 0.205f, 0.205f, 0.025f, 6, 0.92f, 0.76f, 0.28f, CustomWorldMat.PALACE_GOLD)
            for (ri in 0 until 6) {
                val a = ri.toFloat() / 6f * TWO_PI
                addBeam(MatId.CANVAS_COLOR, lx + cos(a) * 0.135f, lTop, lz + sin(a) * 0.135f, lx + cos(a) * 0.198f, lTop + 0.39f, lz + sin(a) * 0.198f, 0.014f, 0.014f, 4, 0.18f, 0.20f, 0.24f)
            }
            addCylinder(MatId.CANVAS_COLOR, lx, lTop + 0.39f, lz, 0.24f, 0.03f, 0.24f, 6, 0.18f, 0.20f, 0.24f)
            addSphere(MatId.CANVAS_COLOR, lx, lTop + 0.65f, lz, 0.052f, 0.065f, 0.052f, 3, 6, 0.98f, 0.82f, 0.28f, CustomWorldMat.PALACE_GOLD)
            addShadowBlob(lx, lz, 0.56f, 0.56f)
        }

        fun addPennantGarland(
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            sag: Float = 0.68f, count: Int = 11,
            withFairyLanterns: Boolean = true
        ) {
            val palette = arrayOf(
                floatArrayOf(0.86f, 0.18f, 0.20f),
                floatArrayOf(0.96f, 0.76f, 0.18f),
                floatArrayOf(0.18f, 0.44f, 0.80f),
                floatArrayOf(0.18f, 0.62f, 0.34f),
                floatArrayOf(0.98f, 0.94f, 0.84f),
                floatArrayOf(0.68f, 0.20f, 0.46f)
            )
            var px = x0; var py = y0; var pz = z0
            for (i in 1..count) {
                val t = i.toFloat() / count
                val nx = x0 + (x1 - x0) * t
                val nz = z0 + (z1 - z0) * t
                val ny = y0 + (y1 - y0) * t - sin(t * PI.toFloat()) * sag
                addBeam(MatId.CANVAS_COLOR, px, py, pz, nx, ny, nz, 0.018f, 0.018f, 4, 0.34f, 0.30f, 0.24f)
                if (i < count) {
                    val mx = (px + nx) * 0.5f
                    val my = (py + ny) * 0.5f
                    val mz = (pz + nz) * 0.5f
                    val c = palette[i % palette.size]
                    val dx = (nx - px) * 0.40f
                    val dz = (nz - pz) * 0.40f
                    addTri(
                        MatId.CANVAS_COLOR,
                        mx - dx, my, mz - dz,
                        mx + dx, my, mz + dz,
                        mx, my - 0.40f, mz,
                        0f, 0f, 1f, 0f, 0.5f, 1f,
                        c[0], c[1], c[2], CustomWorldMat.MARKET_AWNING
                    )
                    addTri(
                        MatId.CANVAS_COLOR,
                        mx + dx, my, mz + dz,
                        mx - dx, my, mz - dz,
                        mx, my - 0.40f, mz,
                        0f, 0f, 1f, 0f, 0.5f, 1f,
                        c[0] * 0.90f, c[1] * 0.90f, c[2] * 0.90f, CustomWorldMat.MARKET_AWNING
                    )
                    // Hanging warm glowing paper/glass market globe every 3rd segment!
                    if (withFairyLanterns && i % 3 == 0) {
                        addSphere(MatId.CANVAS_COLOR, nx, ny - 0.14f, nz, 0.085f, 0.10f, 0.085f, 3, 6, 1.00f, 0.92f, 0.64f)
                    }
                }
                px = nx; py = ny; pz = nz
            }
        }

        /**
         * Living Multi-Tiered European Shade Oak Tree matching the locked village & vineyard standard:
         * Root-flared gnarled bark trunk, 4 spreading boughs, compact dark interior core,
         * 30 alpha-cutout V-cupped living leaf-bough cards (swaying gently in the wind shader — ZERO clay spheres!),
         * seated inside a carved octagonal limestone plaza tree-well planter with soil bed & rim greenery.
         */
        fun addShadeOak(lx: Float, lz: Float, scale: Float = 1.0f, seed: Int = 1) {
            val y0 = gy(lx, lz) - 0.06f
            val trH = 2.65f * scale
            // Flared gnarled bark trunk + 4 buttress roots + 4 forking primary limbs
            addCylinder(MatId.TREE_BARK, lx, y0 - 0.10f, lz, 0.50f * scale, 0.35f * scale, trH * 0.26f + 0.10f, 8, 0.50f, 0.40f, 0.30f, capTop = false)
            addCylinder(MatId.TREE_BARK, lx, y0 + trH * 0.24f, lz, 0.35f * scale, 0.22f * scale, trH * 0.78f, 8, 0.54f, 0.43f, 0.32f, capTop = true)
            for (k in 0 until 4) {
                val ra = k * 1.57f + 0.40f + seed * 0.33f
                addBeam(MatId.TREE_BARK, lx + cos(ra) * 0.52f * scale, y0 + 0.18f, lz + sin(ra) * 0.52f * scale, lx + cos(ra) * 0.22f * scale, y0 + trH * 0.32f, lz + sin(ra) * 0.22f * scale, 0.13f * scale, 0.08f * scale, 5, 0.46f, 0.36f, 0.26f)
            }
            for (i in 0 until 4) {
                val a = i * 1.57f + seed * 0.55f
                addBeam(MatId.TREE_BARK, lx, y0 + trH * 0.80f, lz, lx + cos(a) * 1.42f * scale, y0 + trH + 1.15f * scale, lz + sin(a) * 1.42f * scale, 0.15f * scale, 0.065f * scale, 6, 0.52f, 0.41f, 0.30f)
            }
            // Compact shaded interior foliage heart so canopy feels full from underneath without any clay-blob silhouette
            val crownCy = y0 + trH + 1.58f * scale
            addSphere(MatId.FOLIAGE, lx, crownCy, lz, 1.32f * scale, 1.02f * scale, 1.32f * scale, 4, 7, 0.22f, 0.44f, 0.16f)

            // 3 lush tiers of 30 alpha-cutout living broadleaf bough cards (exact locked-village wind-sway foliage!)
            for (tier in 0..2) {
                val count = when (tier) { 0 -> 11; 1 -> 11; else -> 8 }
                val rRing = when (tier) { 0 -> 1.88f; 1 -> 1.50f; else -> 0.74f } * scale
                val ty = crownCy + when (tier) { 0 -> -0.58f; 1 -> 0.28f; else -> 1.08f } * scale
                val cardW = when (tier) { 0 -> 2.22f; 1 -> 2.00f; else -> 1.66f } * scale
                val cardH = cardW * 0.88f
                val tilt = when (tier) { 0 -> 0.42f; 1 -> 0.22f; else -> -0.24f }
                val sun = 0.88f + tier * 0.10f
                for (k in 0 until count) {
                    val ang = k * (TWO_PI / count) + tier * 0.52f + seed * 0.31f
                    val bx = lx + cos(ang) * rRing
                    val bz = lz + sin(ang) * rRing
                    val by = ty + sin(ang * 2f + seed) * 0.18f * scale
                    val col = (k + tier + seed) % 3
                    val shade = sun * (0.94f + ((k * 7 + seed) % 4) * 0.035f)
                    addLeafBoughCard(
                        bx, by, bz, cardW, cardH, ang + 1.57f, tilt,
                        0.32f * shade, 0.62f * shade, 0.22f * shade,
                        row = 0, col = col, crownCx = lx, crownCy = crownCy, crownCz = lz
                    )
                }
            }

            // Sculpted octagonal limestone tree-well planter with soil bed & small living ground-cover sprays
            addHollowOctagonWall(MatId.STONE_LIGHT, lx, y0 + 0.04f, lz, 1.16f * scale, 0.88f * scale, 0.44f, 8, 0.92f, 0.90f, 0.84f, CustomWorldMat.PALACE_LIMESTONE)
            addHollowOctagonWall(MatId.STONE_LIGHT, lx, y0 + 0.46f, lz, 1.24f * scale, 0.84f * scale, 0.09f, 8, 0.99f, 0.96f, 0.90f, CustomWorldMat.PALACE_LIMESTONE)
            addCylinder(MatId.DIRT_ROAD, lx, y0 + 0.28f, lz, 0.89f * scale, 0.89f * scale, 0.08f, 8, 0.52f, 0.42f, 0.32f)
            for (gi in 0 until 4) {
                val ga = gi * 1.57f + 0.65f
                val gx = lx + cos(ga) * 0.66f * scale; val gz = lz + sin(ga) * 0.66f * scale
                addLeafBoughCard(gx, y0 + 0.52f, gz, 0.38f, 0.28f, ga, 0.30f, 0.28f, 0.56f, 0.22f, row = 0, col = gi % 3, crownCx = lx, crownCy = y0 + 0.35f, crownCz = lz)
            }
            addShadowBlob(lx, lz, 2.85f * scale, 2.75f * scale)
        }

        fun build(): WorldMarketplaceData {
            for (b in buckets) {
                if (b.idxCount > 0) finishedChunks.add(toChunk(b))
            }
            return WorldMarketplaceData(
                matChunks = finishedChunks,
                shadowVerts = shadowArr.copyOf(shadowSize),
                waterVerts = waterArr.copyOf(waterSize)
            )
        }
    }

    fun buildMarketplace(): WorldMarketplaceData {
        val m = MarketMeshBuilder(WorldGeography.MARKETPLACE_X, WorldGeography.MARKETPLACE_Z)

        // 1. Photorealistic Fan-Laid Cobblestone Plaza, 16-Ray Compass Rose Mosaic & Turned Stone Balustrades
        buildCobblestoneSquare(m)

        // 2. Ultra-Precision 2-Story Old World Grand Market Hall with Radial Voussoir Arches,
        //    Flemish Brick & Limestone Quoins, Baroque Frontispiece, Fish-Scale Slate Roof & 4-Face Clock Cupola
        buildGrandMarketHall(m)

        // 3. Sculpted 16-Facet Tiered Limestone Market Fountain (8 water arcs, lion spouts, benches & classical urns)
        buildCentralFountainPlaza(m)

        // 4. 10 Ultra-Detailed Themed Market Stalls with Woven Striped Awnings, Guild Signs & Sculpted 3D Wares
        WorldMarketplaceDetails.buildTenThemedMarketStalls(m)

        // 5. Ornate West Market Gate, Covered Merchant Wagon, Weighing Pavilion, Lanterns, Pennants & Oaks
        WorldMarketplaceDetails.buildMarketPropsAndAtmosphere(m)

        return m.build()
    }

    private fun buildCobblestoneSquare(m: MarketMeshBuilder) {
        // Outer warm compacted stone apron blending cleanly into surrounding terrain
        m.addTerrainPatch(MatId.DIRT_ROAD, CustomWorldMat.NONE, -21.8f, -17.8f, 21.8f, 17.8f, 10, 8, 0.030f, 0.24f, 0.90f, 0.86f, 0.78f)

        // Main sunlit fan-laid European cobblestone market square (41m x 33m) with dedicated photorealistic PBR!
        m.addTerrainPatch(
            MatId.STONE_LIGHT, CustomWorldMat.MARKET_COBBLESTONE,
            -20.4f, -16.4f, 20.4f, 16.4f, 18, 14, 0.056f, 0.24f,
            0.98f, 0.96f, 0.92f
        )

        // Bright warm travertine cross-promenades (N-S through Grand Hall arch, E-W from West Gate)
        m.addTerrainPatch(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, -2.45f, -16.8f, 2.45f, 16.4f, 4, 14, 0.072f, 0.30f, 0.98f, 0.95f, 0.89f)
        m.addTerrainPatch(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, -20.8f, -2.15f, 20.4f, 2.35f, 14, 3, 0.072f, 0.30f, 0.98f, 0.95f, 0.89f)

        // Dark basalt contrasting inlaid avenue border runner strips along both promenades!
        for (s in floatArrayOf(-1f, 1f)) {
            m.addTerrainPatch(MatId.STONE_LIGHT, CustomWorldMat.MARKET_COBBLESTONE, s * 2.45f - 0.18f, -16.6f, s * 2.45f + 0.18f, 16.2f, 1, 12, 0.076f, 0.35f, 0.56f, 0.57f, 0.60f)
            m.addTerrainPatch(MatId.STONE_LIGHT, CustomWorldMat.MARKET_COBBLESTONE, -20.4f, 0.10f + s * 2.25f - 0.18f, 20.2f, 0.10f + s * 2.25f + 0.18f, 12, 1, 0.076f, 0.35f, 0.56f, 0.57f, 0.60f)
        }

        // Inlaid 16-Ray Octagonal Compass-Rose Starburst Mosaic around Central Fountain (0, 1.2)
        val fx = 0f; val fz = 1.2f
        val fy = m.gy(fx, fz) + 0.080f
        val segs = 16
        val rInner = 3.50f
        val rMid = 5.45f
        val rOuter = 6.15f
        for (i in 0 until segs) {
            val a0 = i.toFloat() / segs * TWO_PI
            val a1 = (i + 1).toFloat() / segs * TWO_PI
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            val isLight = (i % 2 == 0)
            val rr = if (isLight) 0.99f else 0.72f
            val rg = if (isLight) 0.95f else 0.70f
            val rb = if (isLight) 0.86f else 0.66f
            // Starburst wedge
            m.addQuad(
                MatId.STONE_LIGHT,
                fx + c0 * rInner, fy, fz + s0 * rInner,
                fx + c1 * rInner, fy, fz + s1 * rInner,
                fx + c1 * rMid, fy, fz + s1 * rMid,
                fx + c0 * rMid, fy, fz + s0 * rMid,
                0f, 0f, 1f, 1f, rr, rg, rb, CustomWorldMat.PALACE_LIMESTONE
            )
            // Dark basalt outer mosaic frame ring
            m.addQuad(
                MatId.STONE_LIGHT,
                fx + c0 * rMid, fy + 0.004f, fz + s0 * rMid,
                fx + c1 * rMid, fy + 0.004f, fz + s1 * rMid,
                fx + c1 * rOuter, fy + 0.004f, fz + s1 * rOuter,
                fx + c0 * rOuter, fy + 0.004f, fz + s0 * rOuter,
                0f, 0f, 1f, 0.4f, 0.56f, 0.58f, 0.62f, CustomWorldMat.MARKET_COBBLESTONE
            )
        }

        // Ornate Turned-Stone Perimeter Balustrades with Plinth, Balusters, Coping & Finial Piers
        fun balustradeSegment(x0: Float, z0: Float, x1: Float, z1: Float, alongX: Boolean) {
            val len = if (alongX) abs(x1 - x0) else abs(z1 - z0)
            val midY = m.gy((x0 + x1) * 0.5f, (z0 + z1) * 0.5f)
            // Lower stone plinth & top rail coping
            m.addBox(MatId.STONE_LIGHT, x0, midY - 0.14f, z0, x1, midY + 0.22f, z1, 0.90f, 0.88f, 0.82f, 0.45f, CustomWorldMat.PALACE_LIMESTONE)
            m.addBox(MatId.STONE_LIGHT, x0 - 0.04f, midY + 0.60f, z0 - 0.04f, x1 + 0.04f, midY + 0.72f, z1 + 0.04f, 0.99f, 0.96f, 0.90f, 0.45f, CustomWorldMat.PALACE_LIMESTONE)
            // Turned balusters spaced every ~0.85m
            val count = max(2, (len / 0.85f).toInt())
            for (bi in 1 until count) {
                val t = bi.toFloat() / count
                val bx = if (alongX) x0 + (x1 - x0) * t else (x0 + x1) * 0.5f
                val bz = if (alongX) (z0 + z1) * 0.5f else z0 + (z1 - z0) * t
                val by = m.gy(bx, bz)
                m.addCylinder(MatId.STONE_LIGHT, bx, by + 0.20f, bz, 0.085f, 0.115f, 0.20f, 6, 0.95f, 0.92f, 0.86f, CustomWorldMat.PALACE_LIMESTONE, capTop = false)
                m.addCylinder(MatId.STONE_LIGHT, bx, by + 0.40f, bz, 0.115f, 0.080f, 0.22f, 6, 0.97f, 0.94f, 0.88f, CustomWorldMat.PALACE_LIMESTONE, capTop = false)
            }
            // End stone piers with sculpted ball finials
            fun addPier(px: Float, pz: Float) {
                val py = m.gy(px, pz)
                m.addBox(MatId.STONE_LIGHT, px - 0.28f, py - 0.12f, pz - 0.28f, px + 0.28f, py + 0.82f, pz + 0.28f, 0.94f, 0.91f, 0.85f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
                m.addBox(MatId.STONE_LIGHT, px - 0.34f, py + 0.82f, pz - 0.34f, px + 0.34f, py + 0.94f, pz + 0.34f, 0.99f, 0.97f, 0.91f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
                m.addSphere(MatId.STONE_LIGHT, px, py + 1.10f, pz, 0.17f, 0.19f, 0.17f, 4, 7, 0.99f, 0.96f, 0.90f, CustomWorldMat.PALACE_LIMESTONE)
            }
            if (alongX) {
                addPier(x0, (z0 + z1) * 0.5f)
                addPier(x1, (z0 + z1) * 0.5f)
            } else {
                addPier((x0 + x1) * 0.5f, z0)
                addPier((x0 + x1) * 0.5f, z1)
            }
        }

        // North balustrades flanking Grand Market Hall
        balustradeSegment(-20.4f, -16.58f, -10.2f, -16.18f, true)
        balustradeSegment(10.2f, -16.58f, 20.4f, -16.18f, true)
        // South balustrades with wide central promenade entry
        balustradeSegment(-20.4f, 16.18f, -2.8f, 16.58f, true)
        balustradeSegment(2.8f, 16.18f, 20.4f, 16.58f, true)
        // East balustrade (cleanly open for East Market Gate at z: -2.85..+2.85)
        balustradeSegment(20.18f, -16.0f, 20.58f, -3.2f, false)
        balustradeSegment(20.18f, 3.2f, 20.58f, 16.0f, false)
        // West balustrade (cleanly open for West Market Gate at z: -2.85..+2.85)
        balustradeSegment(-20.58f, -16.0f, -20.18f, -3.2f, false)
        balustradeSegment(-20.58f, 3.2f, -20.18f, 16.0f, false)

        // Corner Stone Bollards linked by draped Wrought-Iron Chains framing the South Entry!
        val bollardPts = arrayOf(
            floatArrayOf(-5.6f, 15.8f), floatArrayOf(-3.2f, 15.8f),
            floatArrayOf(3.2f, 15.8f), floatArrayOf(5.6f, 15.8f)
        )
        for (bp in bollardPts) {
            val by = m.gy(bp[0], bp[1]) + 0.04f
            m.addCylinder(MatId.STONE_LIGHT, bp[0], by, bp[1], 0.20f, 0.15f, 0.74f, 8, 0.92f, 0.90f, 0.84f, CustomWorldMat.PALACE_LIMESTONE)
            m.addSphere(MatId.CANVAS_COLOR, bp[0], by + 0.80f, bp[1], 0.11f, 0.11f, 0.11f, 3, 6, 0.96f, 0.80f, 0.28f, CustomWorldMat.PALACE_GOLD)
        }
        m.addCatenaryChain(-5.6f, m.gy(-5.6f, 15.8f) + 0.64f, 15.8f, -3.2f, m.gy(-3.2f, 15.8f) + 0.64f, 15.8f, 0.22f, 6)
        m.addCatenaryChain(3.2f, m.gy(3.2f, 15.8f) + 0.64f, 15.8f, 5.6f, m.gy(5.6f, 15.8f) + 0.64f, 15.8f, 0.22f, 6)
    }

    private fun buildGrandMarketHall(m: MarketMeshBuilder) {
        val cz = -11.5f
        val zFront = -7.8f
        val zBack = -15.2f
        val xHalf = 9.4f
        val y0 = m.gy(0f, cz)
        val yArcadeTop = y0 + 3.65f
        val yEave = y0 + 6.95f
        val yRidge = y0 + 10.15f

        m.addShadowBlob(0f, cz + 0.8f, 10.8f, 5.4f)

        // 1. Ground Floor: 5-Bay Dressed Stone Arcade (open central carriage arch x: -2.0..+2.0)
        val pierXs = floatArrayOf(-9.2f, -5.52f, -1.95f, 1.95f, 5.52f, 9.2f)
        for (px in pierXs) {
            for (pz in floatArrayOf(zFront + 0.25f, zBack - 0.25f)) {
                // Stepped Attic stone base plinth
                m.addBox(MatId.STONE_LIGHT, px - 0.48f, y0 - 0.25f, pz - 0.48f, px + 0.48f, y0 + 0.34f, pz + 0.48f, 0.88f, 0.86f, 0.80f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
                m.addBox(MatId.STONE_LIGHT, px - 0.41f, y0 + 0.34f, pz - 0.41f, px + 0.41f, y0 + 0.62f, pz + 0.41f, 0.93f, 0.91f, 0.85f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
                // Main rusticated stone pier shaft with vertical fluted ribs
                m.addBox(MatId.STONE_LIGHT, px - 0.34f, y0 + 0.62f, pz - 0.34f, px + 0.34f, yArcadeTop - 0.52f, pz + 0.34f, 0.95f, 0.92f, 0.86f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
                for (rib in floatArrayOf(-0.18f, 0.18f)) {
                    m.addBox(MatId.STONE_LIGHT, px + rib - 0.05f, y0 + 0.70f, pz - 0.38f, px + rib + 0.05f, yArcadeTop - 0.56f, pz + 0.38f, 0.99f, 0.96f, 0.90f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
                }
                // Stepped moulded Corinthian-style pier capital
                m.addBox(MatId.STONE_LIGHT, px - 0.40f, yArcadeTop - 0.52f, pz - 0.40f, px + 0.40f, yArcadeTop - 0.34f, pz + 0.40f, 0.96f, 0.94f, 0.88f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
                m.addBox(MatId.STONE_LIGHT, px - 0.48f, yArcadeTop - 0.34f, pz - 0.48f, px + 0.48f, yArcadeTop - 0.14f, pz + 0.48f, 1.00f, 0.97f, 0.91f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            }
        }

        // Solid ground-floor exchange wings recessed behind arcade loggia with photorealistic Flemish brick + shopfronts!
        for (sign in floatArrayOf(-1f, 1f)) {
            val wx0 = if (sign < 0f) -9.15f else 2.05f
            val wx1 = if (sign < 0f) -2.05f else 9.15f
            // Dressed limestone lower dado base
            m.addBox(MatId.STONE_LIGHT, wx0 - 0.04f, y0 - 0.20f, zBack + 0.05f, wx1 + 0.04f, y0 + 0.78f, zFront - 1.10f, 0.92f, 0.90f, 0.84f, 0.45f, CustomWorldMat.PALACE_LIMESTONE)
            // Photorealistic Flemish brick wing wall
            m.addBox(MatId.WALL_BRICK, wx0, y0 + 0.78f, zBack + 0.10f, wx1, yArcadeTop, zFront - 1.15f, 0.98f, 0.95f, 0.92f, 0.34f, CustomWorldMat.MARKET_BRICK)
            // Photorealistic recessed 6-pane merchant shopfront display windows with sky-reflective glass & wares!
            val winXs = if (sign < 0f) floatArrayOf(-7.35f, -3.75f) else floatArrayOf(3.75f, 7.35f)
            for (wx in winXs) {
                val wzShop = zFront - 1.14f
                // Projecting carved stone shopfront display sill + corbels + oak casing
                m.addBox(MatId.STONE_LIGHT, wx - 1.06f, y0 + 0.74f, wzShop - 0.06f, wx + 1.06f, y0 + 0.92f, wzShop + 0.30f, 0.98f, 0.95f, 0.89f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
                m.addBox(MatId.TIMBER_DARK, wx - 0.96f, y0 + 0.92f, wzShop - 0.04f, wx + 0.96f, y0 + 2.74f, wzShop + 0.12f, 0.52f, 0.38f, 0.26f)
                // Sky-reflective gradient European shopfront glass + sunlit diagonal glare + warm cream valance curtain
                val gZ = wzShop + 0.135f
                m.addGradientQuad(MatId.CANVAS_COLOR, wx - 0.82f, y0 + 1.02f, gZ, wx + 0.82f, y0 + 1.02f, gZ, wx + 0.82f, y0 + 2.62f, gZ, wx - 0.82f, y0 + 2.62f, gZ, 0.22f, 0.26f, 0.34f, 0.46f, 0.62f, 0.76f, CustomWorldMat.NONE)
                m.addQuad(MatId.CANVAS_COLOR, wx - 0.82f, y0 + 2.28f, gZ + 0.008f, wx + 0.82f, y0 + 2.28f, gZ + 0.008f, wx + 0.82f, y0 + 2.62f, gZ + 0.008f, wx - 0.82f, y0 + 2.62f, gZ + 0.008f, 0f, 0f, 1f, 1f, 0.86f, 0.78f, 0.64f, CustomWorldMat.NONE)
                m.addQuad(MatId.CANVAS_COLOR, wx - 0.50f, y0 + 1.30f, gZ + 0.014f, wx - 0.14f, y0 + 1.30f, gZ + 0.014f, wx + 0.52f, y0 + 2.48f, gZ + 0.014f, wx + 0.16f, y0 + 2.48f, gZ + 0.014f, 0f, 0f, 1f, 1f, 0.86f, 0.92f, 0.97f, CustomWorldMat.NONE)
                // Crisp 6-pane cream-painted shopfront sash mullions
                m.addBox(MatId.WALL_CREAM, wx - 0.30f, y0 + 1.02f, wzShop + 0.13f, wx - 0.24f, y0 + 2.62f, wzShop + 0.18f, 0.95f, 0.92f, 0.86f)
                m.addBox(MatId.WALL_CREAM, wx + 0.24f, y0 + 1.02f, wzShop + 0.13f, wx + 0.30f, y0 + 2.62f, wzShop + 0.18f, 0.95f, 0.92f, 0.86f)
                m.addBox(MatId.WALL_CREAM, wx - 0.82f, y0 + 1.78f, wzShop + 0.13f, wx + 0.82f, y0 + 1.85f, wzShop + 0.18f, 0.95f, 0.92f, 0.86f)
                // Miniature merchant shop shelf with terracotta amphora & gleaming brass ewer outside sill
                m.addCylinder(MatId.ROOF_TERRACOTTA, wx - 0.45f, y0 + 0.92f, wzShop + 0.20f, 0.10f, 0.13f, 0.22f, 7, 0.90f, 0.52f, 0.34f)
                m.addCylinder(MatId.CANVAS_COLOR, wx + 0.45f, y0 + 0.92f, wzShop + 0.20f, 0.11f, 0.08f, 0.24f, 7, 0.96f, 0.80f, 0.28f, CustomWorldMat.PALACE_GOLD)
            }
            // Paneled dark-oak guild side doors opening into the central carriage passage!
            val doorX = if (sign < 0f) -2.04f else 2.04f
            m.addBox(MatId.TIMBER_DARK, doorX - 0.06f, y0, cz - 1.05f, doorX + 0.06f, y0 + 2.45f, cz + 1.05f, 0.78f, 0.66f, 0.54f)
            m.addBox(MatId.STONE_LIGHT, doorX - 0.09f, y0 + 2.45f, cz - 1.18f, doorX + 0.09f, y0 + 2.65f, cz + 1.18f, 0.96f, 0.94f, 0.88f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        }

        // True 13-Segment Radial Curved Voussoir Arches + Spandrel Relief Medallions + Arcade Pendant Lanterns!
        for (bay in 0 until 5) {
            val bx0 = pierXs[bay]
            val bx1 = pierXs[bay + 1]
            val bcx = (bx0 + bx1) * 0.5f
            val rIn = (bx1 - bx0) * 0.5f - 0.42f
            val rOut = rIn + 0.34f
            val springY = yArcadeTop - 1.38f
            for (pz in floatArrayOf(zFront + 0.25f, zBack - 0.25f)) {
                // Upper spandrel wall masonry backing
                m.addBox(MatId.STONE_LIGHT, bx0, yArcadeTop - 0.34f, pz - 0.34f, bx1, yArcadeTop + 0.24f, pz + 0.34f, 0.95f, 0.92f, 0.86f, 0.45f, CustomWorldMat.PALACE_LIMESTONE)
                // True radially aligned 13-voussoir arch ring with protruding keystone!
                m.addVoussoirArchZ(MatId.STONE_LIGHT, bcx, springY, pz, rIn, rOut, 0.38f, segs = 13, custom = CustomWorldMat.PALACE_LIMESTONE)
                // Gilded boss accent on central arch keystone
                if (bay == 2) {
                    val fz = if (pz > cz) pz + 0.46f else pz - 0.46f
                    m.addSphere(MatId.CANVAS_COLOR, bcx, springY + rOut + 0.04f, fz, 0.14f, 0.16f, 0.08f, 3, 6, 0.98f, 0.82f, 0.28f, CustomWorldMat.PALACE_GOLD)
                }
            }
            // Coffered timber ceiling beams inside front arcade gallery + warm hanging wrought-iron pendant lantern!
            m.addBox(MatId.TIMBER_DARK, bx0 + 0.20f, yArcadeTop - 0.18f, zFront - 1.15f, bx1 - 0.20f, yArcadeTop - 0.04f, zFront + 0.10f, 0.78f, 0.68f, 0.56f)
            m.addPendantLantern(bcx, yArcadeTop - 0.16f, zFront - 0.35f, drop = if (bay == 2) 0.46f else 0.36f, scale = if (bay == 2) 1.15f else 0.95f)
        }
        // Central pass-through vaulted stone ceiling + transverse stone ribs
        m.addBox(MatId.STONE_LIGHT, -2.05f, yArcadeTop - 0.22f, zBack - 0.15f, 2.05f, yArcadeTop + 0.16f, zFront + 0.15f, 0.86f, 0.84f, 0.80f, 0.4f, CustomWorldMat.PALACE_LIMESTONE)
        for (rz in floatArrayOf(-13.4f, -11.5f, -9.6f)) {
            m.addBox(MatId.STONE_LIGHT, -2.00f, yArcadeTop - 0.36f, rz - 0.16f, 2.00f, yArcadeTop - 0.18f, rz + 0.16f, 0.94f, 0.91f, 0.85f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        }

        // Continuous Projecting Limestone Belt-Course Cornice + Carved Dentil Teeth!
        m.addBox(MatId.STONE_LIGHT, -xHalf - 0.38f, yArcadeTop + 0.16f, zBack - 0.78f, xHalf + 0.38f, yArcadeTop + 0.48f, zFront + 0.78f, 0.99f, 0.96f, 0.90f, 0.4f, CustomWorldMat.PALACE_LIMESTONE)
        var dxDent = -xHalf
        while (dxDent <= xHalf) {
            m.addBox(MatId.STONE_LIGHT, dxDent - 0.12f, yArcadeTop + 0.04f, zFront + 0.56f, dxDent + 0.12f, yArcadeTop + 0.18f, zFront + 0.74f, 0.94f, 0.91f, 0.85f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            dxDent += 0.62f
        }

        // 2. Second Floor: Photorealistic Flemish Brick & Limestone Exchange Hall
        m.addBox(MatId.WALL_BRICK, -xHalf, yArcadeTop + 0.46f, zBack - 0.45f, xHalf, yEave, zFront + 0.45f, 1.00f, 0.97f, 0.94f, 0.32f, CustomWorldMat.MARKET_BRICK)

        // Rusticated Alternating Limestone Corner Quoins on all 4 corners!
        for (sx in floatArrayOf(-1f, 1f)) {
            for (sz in floatArrayOf(zFront + 0.42f, zBack - 0.42f)) {
                val qx = sx * xHalf
                for (qi in 0 until 6) {
                    val qy0 = yArcadeTop + 0.54f + qi * 0.44f
                    val qw = if (qi % 2 == 0) 0.46f else 0.30f
                    m.addBox(MatId.STONE_LIGHT, qx - qw, qy0, sz - 0.16f, qx + qw, qy0 + 0.36f, sz + 0.16f, 0.98f, 0.95f, 0.89f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
                }
            }
        }

        // Central Cream-Limestone Guild Frontispiece Bay (rich classical relief!)
        m.addBox(MatId.WALL_CREAM, -2.70f, yArcadeTop + 0.48f, zFront + 0.35f, 2.70f, yEave + 0.35f, zFront + 0.66f, 0.99f, 0.96f, 0.90f, 0.36f, CustomWorldMat.PALACE_FACADE)
        // Fluted upper pilasters with capitals along both front & back
        for (px in pierXs) {
            m.addBox(MatId.STONE_LIGHT, px - 0.24f, yArcadeTop + 0.46f, zFront + 0.36f, px + 0.24f, yEave - 0.16f, zFront + 0.68f, 0.96f, 0.94f, 0.88f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            m.addBox(MatId.STONE_LIGHT, px - 0.32f, yEave - 0.22f, zFront + 0.34f, px + 0.32f, yEave - 0.04f, zFront + 0.74f, 1.00f, 0.97f, 0.91f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            m.addBox(MatId.STONE_LIGHT, px - 0.22f, yArcadeTop + 0.46f, zBack - 0.66f, px + 0.22f, yEave, zBack - 0.36f, 0.94f, 0.92f, 0.86f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        }

        // Projecting Upper Eave Cornice + Dentil Course
        m.addBox(MatId.STONE_LIGHT, -xHalf - 0.48f, yEave - 0.12f, zBack - 0.84f, xHalf + 0.48f, yEave + 0.24f, zFront + 0.84f, 0.99f, 0.96f, 0.90f, 0.4f, CustomWorldMat.PALACE_LIMESTONE)
        dxDent = -xHalf
        while (dxDent <= xHalf) {
            m.addBox(MatId.STONE_LIGHT, dxDent - 0.12f, yEave - 0.24f, zFront + 0.60f, dxDent + 0.12f, yEave - 0.10f, zFront + 0.78f, 0.94f, 0.91f, 0.85f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            dxDent += 0.62f
        }

        // Ornate Central Baroque Frontispiece Triangular/Scrolled Pediment + Rose Oculus + Gilded Wreath!
        val pedY0 = yEave + 0.22f
        val pedY1 = yEave + 2.38f
        val pedZ = zFront + 0.72f
        // Pediment tympanum + side cornice raking moldings
        m.addTri(MatId.WALL_CREAM, -2.95f, pedY0, pedZ, 2.95f, pedY0, pedZ, 0f, pedY1, pedZ, 0f, 0f, 2f, 0f, 1f, 1f, 0.99f, 0.96f, 0.90f, CustomWorldMat.PALACE_LIMESTONE)
        m.addTri(MatId.WALL_CREAM, 2.95f, pedY0, pedZ - 0.30f, -2.95f, pedY0, pedZ - 0.30f, 0f, pedY1, pedZ - 0.30f, 0f, 0f, 2f, 0f, 1f, 1f, 0.92f, 0.89f, 0.83f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBeam(MatId.STONE_LIGHT, -3.12f, pedY0 - 0.04f, pedZ + 0.02f, 0f, pedY1 + 0.08f, pedZ + 0.02f, 0.18f, 0.18f, 6, 1.00f, 0.97f, 0.91f, CustomWorldMat.PALACE_LIMESTONE, capEnds = true)
        m.addBeam(MatId.STONE_LIGHT, 3.12f, pedY0 - 0.04f, pedZ + 0.02f, 0f, pedY1 + 0.08f, pedZ + 0.02f, 0.18f, 0.18f, 6, 1.00f, 0.97f, 0.91f, CustomWorldMat.PALACE_LIMESTONE, capEnds = true)
        // Pediment crown finial urn + side pedestal acroteria orbs
        m.addCylinder(MatId.STONE_LIGHT, 0f, pedY1 + 0.10f, pedZ - 0.04f, 0.16f, 0.24f, 0.36f, 8, 0.98f, 0.95f, 0.89f, CustomWorldMat.PALACE_LIMESTONE)
        m.addSphere(MatId.CANVAS_COLOR, 0f, pedY1 + 0.56f, pedZ - 0.04f, 0.16f, 0.18f, 0.16f, 4, 7, 0.98f, 0.82f, 0.28f, CustomWorldMat.PALACE_GOLD)
        for (sx in floatArrayOf(-2.92f, 2.92f)) {
            m.addSphere(MatId.STONE_LIGHT, sx, pedY0 + 0.26f, pedZ - 0.04f, 0.16f, 0.18f, 0.16f, 4, 6, 0.99f, 0.96f, 0.90f, CustomWorldMat.PALACE_LIMESTONE)
        }
        // Gilded guild wreath medallion inside pediment tympanum
        m.addSphere(MatId.CANVAS_COLOR, 0f, pedY0 + 0.88f, pedZ + 0.04f, 0.52f, 0.52f, 0.10f, 4, 10, 0.98f, 0.82f, 0.28f, CustomWorldMat.PALACE_GOLD)
        m.addSphere(MatId.CANVAS_COLOR, 0f, pedY0 + 0.88f, pedZ + 0.10f, 0.34f, 0.34f, 0.08f, 4, 8, 0.16f, 0.28f, 0.48f)

        // 5 Photorealistic Second-Story Recessed 6-Pane European Casement Windows + Louvered Shutters + Living Flower Boxes!
        val winCenterXs = floatArrayOf(-7.35f, -3.72f, 0f, 3.72f, 7.35f)
        val winCenterY = (yArcadeTop + 1.06f + yEave - 0.52f) * 0.5f
        val winH = (yEave - 0.52f) - (yArcadeTop + 1.06f)
        for (wx in winCenterXs) {
            val isCenter = abs(wx) < 0.1f
            val winW = if (isCenter) 1.82f else 1.38f
            val zOut = if (isCenter) zFront + 0.64f else zFront + 0.44f
            m.addCasementWindowZ(
                wx = wx, wy = winCenterY, wz = zOut,
                w = winW, h = winH,
                facingSouth = true,
                withShutters = !isCenter,
                withFlowerBox = !isCenter
            )
            // Back elevation photorealistic 6-pane casement window
            m.addCasementWindowZ(
                wx = wx, wy = winCenterY, wz = zBack - 0.44f,
                w = winW * 0.90f, h = winH * 0.94f,
                facingSouth = false,
                withShutters = false,
                withFlowerBox = false
            )
        }

        // Baroque Carved Stone Parapet Balustrade Accents crowning front eave wings flanking the pediment!
        for (side in floatArrayOf(-1f, 1f)) {
            val bx0 = if (side < 0f) -xHalf + 0.25f else 3.35f
            val bx1 = if (side < 0f) -3.35f else xHalf - 0.25f
            val bz = zFront + 0.62f
            m.addBox(MatId.STONE_LIGHT, bx0, yEave + 0.22f, bz - 0.10f, bx1, yEave + 0.34f, bz + 0.10f, 0.96f, 0.93f, 0.87f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            m.addBox(MatId.STONE_LIGHT, bx0, yEave + 0.72f, bz - 0.12f, bx1, yEave + 0.84f, bz + 0.12f, 1.00f, 0.97f, 0.91f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            val bCount = 8
            for (bi in 0..bCount) {
                val px = bx0 + (bx1 - bx0) * (bi.toFloat() / bCount)
                if (bi == 0 || bi == bCount) {
                    m.addBox(MatId.STONE_LIGHT, px - 0.16f, yEave + 0.24f, bz - 0.16f, px + 0.16f, yEave + 0.90f, bz + 0.16f, 0.98f, 0.95f, 0.89f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
                    m.addSphere(MatId.STONE_LIGHT, px, yEave + 1.04f, bz, 0.12f, 0.13f, 0.12f, 3, 6, 1.00f, 0.97f, 0.91f, CustomWorldMat.PALACE_LIMESTONE)
                } else {
                    m.addCylinder(MatId.STONE_LIGHT, px, yEave + 0.34f, bz, 0.055f, 0.075f, 0.20f, 6, 0.95f, 0.92f, 0.86f, CustomWorldMat.PALACE_LIMESTONE, capTop = false)
                    m.addCylinder(MatId.STONE_LIGHT, px, yEave + 0.54f, bz, 0.075f, 0.050f, 0.18f, 6, 0.97f, 0.94f, 0.88f, CustomWorldMat.PALACE_LIMESTONE, capTop = false)
                }
            }
        }

        // Ornate Wrought-Iron Juliet Balcony & Gilded Market Guild Plaque on Central Frontispiece!
        val balZ = zFront + 1.06f
        m.addBox(MatId.STONE_LIGHT, -1.65f, yArcadeTop + 0.48f, zFront + 0.64f, 1.65f, yArcadeTop + 0.66f, balZ + 0.06f, 0.99f, 0.96f, 0.90f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        // Wrought-iron top rail + side rails + balusters + gilded finials
        m.addBeam(MatId.CANVAS_COLOR, -1.58f, yArcadeTop + 1.38f, balZ, 1.58f, yArcadeTop + 1.38f, balZ, 0.036f, 0.036f, 5, 0.18f, 0.20f, 0.24f)
        m.addBeam(MatId.CANVAS_COLOR, -1.58f, yArcadeTop + 1.38f, zFront + 0.66f, -1.58f, yArcadeTop + 1.38f, balZ, 0.032f, 0.032f, 4, 0.18f, 0.20f, 0.24f)
        m.addBeam(MatId.CANVAS_COLOR, 1.58f, yArcadeTop + 1.38f, zFront + 0.66f, 1.58f, yArcadeTop + 1.38f, balZ, 0.032f, 0.032f, 4, 0.18f, 0.20f, 0.24f)
        for (bi in -5..5) {
            val bx = bi * 0.30f
            m.addBeam(MatId.CANVAS_COLOR, bx, yArcadeTop + 0.66f, balZ, bx, yArcadeTop + 1.38f, balZ, 0.020f, 0.020f, 4, 0.20f, 0.22f, 0.26f)
        }
        // Royal navy & gilded merchant guild emblem banner mounted on balcony front
        m.addBox(MatId.CANVAS_COLOR, -1.25f, yArcadeTop + 0.74f, balZ + 0.02f, 1.25f, yArcadeTop + 1.24f, balZ + 0.08f, 0.14f, 0.24f, 0.44f)
        m.addBox(MatId.CANVAS_COLOR, -1.16f, yArcadeTop + 0.82f, balZ + 0.07f, 1.16f, yArcadeTop + 1.16f, balZ + 0.11f, 0.98f, 0.82f, 0.28f, 0.5f, CustomWorldMat.PALACE_GOLD)

        // 3. Steep Fish-Scale Slate Mansard Gable Roof (CustomWorldMat.PALACE_MANSARD!) + Copper Ridge Cresting
        val rx0 = -xHalf - 0.58f; val rx1 = xHalf + 0.58f
        val rzF = zFront + 0.96f; val rzB = zBack - 0.96f
        val rzMid = (rzF + rzB) * 0.5f
        m.addQuad(MatId.ROOF_SLATE, rx0, yEave + 0.12f, rzF, rx1, yEave + 0.12f, rzF, rx1, yRidge, rzMid, rx0, yRidge, rzMid, 0f, 0f, 7.5f, 3.0f, 0.92f, 0.95f, 1.00f, CustomWorldMat.PALACE_MANSARD)
        m.addQuad(MatId.ROOF_SLATE, rx1, yEave + 0.12f, rzB, rx0, yEave + 0.12f, rzB, rx0, yRidge, rzMid, rx1, yRidge, rzMid, 0f, 0f, 7.5f, 3.0f, 0.86f, 0.90f, 0.95f, CustomWorldMat.PALACE_MANSARD)
        // Verdigris-copper ridge beam & ornate spiked iron/gold ridge cresting!
        m.addBox(MatId.CANVAS_COLOR, rx0 - 0.06f, yRidge - 0.06f, rzMid - 0.16f, rx1 + 0.06f, yRidge + 0.20f, rzMid + 0.16f, 0.30f, 0.66f, 0.56f)
        var crX = -xHalf + 0.8f
        while (crX <= xHalf - 0.8f) {
            if (abs(crX) > 2.2f) {
                m.addCylinder(MatId.CANVAS_COLOR, crX, yRidge + 0.18f, rzMid, 0.045f, 0.015f, 0.42f, 5, 0.98f, 0.82f, 0.28f, CustomWorldMat.PALACE_GOLD)
            }
            crX += 1.4f
        }

        // East & West 5-Step Flemish Brick Gables (MARKET_BRICK) with Limestone Coping, Obelisk Finials & Twin Chimney Pots
        for (sign in floatArrayOf(-1f, 1f)) {
            val gx = sign * xHalf
            val xA = if (sign > 0f) gx - 0.28f else gx - 0.06f
            val xB = if (sign > 0f) gx + 0.06f else gx + 0.28f
            val gSteps = 5
            for (st in 0 until gSteps) {
                val frac = st.toFloat() / gSteps
                val nextFrac = (st + 1).toFloat() / gSteps
                val sy0 = yEave + frac * (yRidge - yEave)
                val sy1 = yEave + nextFrac * (yRidge - yEave) + 0.26f
                val halfSpan = (zFront - zBack) * 0.5f * (1f - frac * 0.84f) + 0.48f
                m.addBox(MatId.WALL_BRICK, xA, sy0, rzMid - halfSpan, xB, sy1, rzMid + halfSpan, 0.98f, 0.95f, 0.92f, 0.36f, CustomWorldMat.MARKET_BRICK)
                m.addBox(MatId.STONE_LIGHT, xA - 0.08f, sy1, rzMid - halfSpan - 0.08f, xB + 0.08f, sy1 + 0.14f, rzMid + halfSpan + 0.08f, 0.99f, 0.96f, 0.90f, 0.45f, CustomWorldMat.PALACE_LIMESTONE)
            }
            // Gable crown stone obelisk finial
            m.addCylinder(MatId.STONE_LIGHT, gx, yRidge + 0.38f, rzMid, 0.18f, 0.04f, 0.65f, 6, 0.99f, 0.96f, 0.90f, CustomWorldMat.PALACE_LIMESTONE)
            m.addSphere(MatId.CANVAS_COLOR, gx, yRidge + 1.08f, rzMid, 0.11f, 0.11f, 0.11f, 3, 6, 0.98f, 0.82f, 0.28f, CustomWorldMat.PALACE_GOLD)
            // Brick chimney stacks with moulded limestone crown & twin terracotta flue pots!
            val chX = sign * 6.85f
            m.addBox(MatId.WALL_BRICK, chX - 0.50f, yEave + 1.4f, rzMid - 1.55f, chX + 0.50f, yRidge + 1.15f, rzMid - 0.62f, 0.96f, 0.92f, 0.88f, 0.38f, CustomWorldMat.MARKET_BRICK)
            m.addBox(MatId.STONE_LIGHT, chX - 0.60f, yRidge + 1.15f, rzMid - 1.65f, chX + 0.60f, yRidge + 1.36f, rzMid - 0.52f, 0.98f, 0.95f, 0.89f, 0.45f, CustomWorldMat.PALACE_LIMESTONE)
            for (po in floatArrayOf(-0.22f, 0.22f)) {
                m.addCylinder(MatId.ROOF_TERRACOTTA, chX + po, yRidge + 1.36f, rzMid - 1.08f, 0.13f, 0.11f, 0.42f, 7, 0.90f, 0.54f, 0.36f)
            }
        }

        // 2 Ornate Baroque Dormer Windows with Stone Cheeks, Sky-Reflective 4-Pane Casements & Gilded Finials
        for (dx in floatArrayOf(-5.6f, 5.6f)) {
            val dz = zFront - 1.12f
            val dy = yEave + 0.85f
            m.addBox(MatId.WALL_CREAM, dx - 0.78f, dy, dz - 0.68f, dx + 0.78f, dy + 1.32f, dz + 0.68f, 0.98f, 0.95f, 0.88f, 0.4f, CustomWorldMat.PALACE_LIMESTONE)
            m.addBox(MatId.TIMBER_DARK, dx - 0.54f, dy + 0.12f, dz + 0.64f, dx + 0.54f, dy + 1.16f, dz + 0.73f, 0.44f, 0.32f, 0.22f)
            val dgZ = dz + 0.742f
            m.addGradientQuad(MatId.CANVAS_COLOR, dx - 0.48f, dy + 0.18f, dgZ, dx + 0.48f, dy + 0.18f, dgZ, dx + 0.48f, dy + 1.10f, dgZ, dx - 0.48f, dy + 1.10f, dgZ, 0.18f, 0.26f, 0.36f, 0.48f, 0.66f, 0.82f, CustomWorldMat.NONE)
            m.addQuad(MatId.CANVAS_COLOR, dx - 0.26f, dy + 0.32f, dgZ + 0.008f, dx - 0.04f, dy + 0.32f, dgZ + 0.008f, dx + 0.32f, dy + 1.02f, dgZ + 0.008f, dx + 0.10f, dy + 1.02f, dgZ + 0.008f, 0f, 0f, 1f, 1f, 0.88f, 0.94f, 0.98f, CustomWorldMat.NONE)
            // Crisp cream-white 4-pane dormer mullions
            m.addBox(MatId.WALL_CREAM, dx - 0.028f, dy + 0.18f, dz + 0.73f, dx + 0.028f, dy + 1.10f, dz + 0.78f, 0.96f, 0.94f, 0.88f)
            m.addBox(MatId.WALL_CREAM, dx - 0.48f, dy + 0.61f, dz + 0.73f, dx + 0.48f, dy + 0.67f, dz + 0.78f, 0.96f, 0.94f, 0.88f)
            // Pointed slate dormer roof + gilded finial spike
            m.addTri(MatId.ROOF_SLATE, dx - 0.94f, dy + 1.28f, dz + 0.84f, dx + 0.94f, dy + 1.28f, dz + 0.84f, dx, dy + 2.12f, dz + 0.84f, 0f, 0f, 1f, 0f, 0.5f, 1f, 0.90f, 0.94f, 0.98f, CustomWorldMat.PALACE_MANSARD)
            m.addQuad(MatId.ROOF_SLATE, dx - 0.94f, dy + 1.28f, dz - 0.88f, dx - 0.94f, dy + 1.28f, dz + 0.84f, dx, dy + 2.12f, dz + 0.84f, dx, dy + 2.12f, dz - 0.88f, 0f, 0f, 1.5f, 1f, 0.86f, 0.90f, 0.96f, CustomWorldMat.PALACE_MANSARD)
            m.addQuad(MatId.ROOF_SLATE, dx + 0.94f, dy + 1.28f, dz + 0.84f, dx + 0.94f, dy + 1.28f, dz - 0.88f, dx, dy + 2.12f, dz - 0.88f, dx, dy + 2.12f, dz + 0.84f, 0f, 0f, 1.5f, 1f, 0.90f, 0.94f, 0.99f, CustomWorldMat.PALACE_MANSARD)
            m.addCylinder(MatId.CANVAS_COLOR, dx, dy + 2.08f, dz + 0.78f, 0.045f, 0.015f, 0.45f, 5, 0.98f, 0.82f, 0.28f, CustomWorldMat.PALACE_GOLD)
        }

        // 4. Signature Central Octagonal Clock & Bell Cupola with 4-Face Roman Clock, Ribbed Copper Dome & Compass Weathervane!
        //    (Total spire height ~17.3m — strictly below 아노 시청's 29.1m grand spire!)
        val cBase = yRidge - 0.45f
        // Rusticated stone clock drum with corner pilasters + moulded cornice
        m.addBox(MatId.STONE_LIGHT, -1.68f, cBase, rzMid - 1.68f, 1.68f, cBase + 2.38f, rzMid + 1.68f, 0.98f, 0.95f, 0.89f, 0.4f, CustomWorldMat.PALACE_LIMESTONE)
        for (sx in floatArrayOf(-1.66f, 1.66f)) {
            for (sz in floatArrayOf(rzMid - 1.66f, rzMid + 1.66f)) {
                m.addBox(MatId.STONE_LIGHT, sx - 0.20f, cBase, sz - 0.20f, sx + 0.20f, cBase + 2.38f, sz + 0.20f, 1.00f, 0.97f, 0.91f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            }
        }
        m.addBox(MatId.STONE_LIGHT, -1.90f, cBase + 2.32f, rzMid - 1.90f, 1.90f, cBase + 2.58f, rzMid + 1.90f, 1.00f, 0.97f, 0.91f, 0.4f, CustomWorldMat.PALACE_LIMESTONE)

        // 4 Circular Gilded Town Clock Faces with 12 Roman Hour Ticks & Spade Hands on ALL 4 SIDES!
        val clockY = cBase + 1.38f
        for (dir in 0 until 4) {
            val isZ = (dir == 0 || dir == 1)
            val sign = if (dir == 0 || dir == 2) 1f else -1f
            val rBezel = 0.84f
            val rDial = 0.72f
            if (isZ) {
                val fz = rzMid + sign * 1.71f
                // Circular gilded bezel & ivory enamel dial
                m.addSphere(MatId.CANVAS_COLOR, 0f, clockY, fz, rBezel, rBezel, 0.06f, 4, 14, 0.98f, 0.82f, 0.28f, CustomWorldMat.PALACE_GOLD)
                m.addSphere(MatId.CANVAS_COLOR, 0f, clockY, fz + sign * 0.045f, rDial, rDial, 0.03f, 4, 14, 0.99f, 0.97f, 0.92f)
                // 12 radial gilded Roman hour markers
                for (h in 0 until 12) {
                    val ha = h.toFloat() / 12f * TWO_PI
                    val hx = cos(ha) * 0.56f; val hy = clockY + sin(ha) * 0.56f
                    val tickR = if (h % 3 == 0) 0.048f else 0.030f
                    m.addSphere(MatId.CANVAS_COLOR, hx, hy, fz + sign * 0.08f, tickR, tickR, 0.02f, 2, 5, 0.16f, 0.17f, 0.22f)
                }
                // Center gilded boss + iconic 10:10 clock hands
                m.addSphere(MatId.CANVAS_COLOR, 0f, clockY, fz + sign * 0.095f, 0.07f, 0.07f, 0.03f, 3, 6, 0.98f, 0.82f, 0.28f, CustomWorldMat.PALACE_GOLD)
                m.addBeam(MatId.CANVAS_COLOR, 0f, clockY, fz + sign * 0.09f, -0.34f * sign, clockY + 0.34f, fz + sign * 0.09f, 0.044f, 0.024f, 4, 0.12f, 0.13f, 0.16f)
                m.addBeam(MatId.CANVAS_COLOR, 0f, clockY, fz + sign * 0.09f, 0.46f * sign, clockY + 0.28f, fz + sign * 0.09f, 0.036f, 0.018f, 4, 0.12f, 0.13f, 0.16f)
            } else {
                val fx = sign * 1.71f
                m.addSphere(MatId.CANVAS_COLOR, fx, clockY, rzMid, 0.06f, rBezel, rBezel, 4, 14, 0.98f, 0.82f, 0.28f, CustomWorldMat.PALACE_GOLD)
                m.addSphere(MatId.CANVAS_COLOR, fx + sign * 0.045f, clockY, rzMid, 0.03f, rDial, rDial, 4, 14, 0.99f, 0.97f, 0.92f)
                for (h in 0 until 12) {
                    val ha = h.toFloat() / 12f * TWO_PI
                    val hz = rzMid + cos(ha) * 0.56f; val hy = clockY + sin(ha) * 0.56f
                    val tickR = if (h % 3 == 0) 0.048f else 0.030f
                    m.addSphere(MatId.CANVAS_COLOR, fx + sign * 0.08f, hy, hz, 0.02f, tickR, tickR, 2, 5, 0.16f, 0.17f, 0.22f)
                }
                m.addSphere(MatId.CANVAS_COLOR, fx + sign * 0.095f, clockY, rzMid, 0.03f, 0.07f, 0.07f, 3, 6, 0.98f, 0.82f, 0.28f, CustomWorldMat.PALACE_GOLD)
                m.addBeam(MatId.CANVAS_COLOR, fx + sign * 0.09f, clockY, rzMid, fx + sign * 0.09f, clockY + 0.34f, rzMid - 0.34f * sign, 0.044f, 0.024f, 4, 0.12f, 0.13f, 0.16f)
                m.addBeam(MatId.CANVAS_COLOR, fx + sign * 0.09f, clockY, rzMid, fx + sign * 0.09f, clockY + 0.28f, rzMid + 0.46f * sign, 0.036f, 0.018f, 4, 0.12f, 0.13f, 0.16f)
            }
        }

        // Open Octagonal Lantern Belfry (8 slender colonnettes + low balustrade + oak yoke + flared bronze bell!)
        val belfryY = cBase + 2.58f
        m.addHollowOctagonWall(MatId.STONE_LIGHT, 0f, belfryY, rzMid, 1.32f, 1.12f, 0.34f, 8, 0.96f, 0.94f, 0.88f, CustomWorldMat.PALACE_LIMESTONE)
        for (i in 0 until 8) {
            val a = i.toFloat() / 8f * TWO_PI
            val cx = cos(a) * 1.20f; val czP = rzMid + sin(a) * 1.20f
            m.addCylinder(MatId.STONE_LIGHT, cx, belfryY, czP, 0.12f, 0.10f, 1.44f, 7, 0.97f, 0.94f, 0.88f, CustomWorldMat.PALACE_LIMESTONE)
        }
        // Timber bell yoke + flared gleaming bronze market bell + clapper
        m.addBeam(MatId.TIMBER_DARK, -1.15f, belfryY + 1.14f, rzMid, 1.15f, belfryY + 1.14f, rzMid, 0.09f, 0.09f, 6, 0.78f, 0.66f, 0.54f)
        m.addCylinder(MatId.CANVAS_COLOR, 0f, belfryY + 0.36f, rzMid, 0.50f, 0.34f, 0.22f, 12, 0.88f, 0.68f, 0.26f, CustomWorldMat.PALACE_GOLD, capTop = false)
        m.addCylinder(MatId.CANVAS_COLOR, 0f, belfryY + 0.58f, rzMid, 0.34f, 0.22f, 0.48f, 12, 0.92f, 0.74f, 0.28f, CustomWorldMat.PALACE_GOLD, capTop = true)
        m.addSphere(MatId.CANVAS_COLOR, 0f, belfryY + 0.32f, rzMid, 0.11f, 0.12f, 0.11f, 3, 6, 0.98f, 0.82f, 0.28f, CustomWorldMat.PALACE_GOLD)

        // Smooth 5-Tier Verdigris-Copper Ogee Dome with 8 Raised Meridional Ribs + Cardinal Compass Weathervane!
        val domeY = belfryY + 1.42f
        m.addCylinder(MatId.STONE_LIGHT, 0f, domeY - 0.08f, rzMid, 1.54f, 1.46f, 0.24f, 8, 0.99f, 0.96f, 0.90f, CustomWorldMat.PALACE_LIMESTONE)
        val domeR = floatArrayOf(1.42f, 1.24f, 0.90f, 0.48f, 0.14f)
        val domeH = floatArrayOf(0.12f, 0.66f, 1.24f, 1.78f, 2.22f)
        for (ti in 0 until 4) {
            val shade = 0.92f + ti * 0.06f
            m.addCylinder(MatId.CANVAS_COLOR, 0f, domeY + domeH[ti], rzMid, domeR[ti], domeR[ti + 1], domeH[ti + 1] - domeH[ti], 16, 0.28f * shade, 0.66f * shade, 0.56f * shade)
            // 8 raised gilded-copper ribs curving along the ogee profile!
            for (ri in 0 until 8) {
                val a = ri.toFloat() / 8f * TWO_PI
                val ca = cos(a); val sa = sin(a)
                m.addBeam(
                    MatId.CANVAS_COLOR,
                    ca * (domeR[ti] + 0.03f), domeY + domeH[ti], rzMid + sa * (domeR[ti] + 0.03f),
                    ca * (domeR[ti + 1] + 0.03f), domeY + domeH[ti + 1], rzMid + sa * (domeR[ti + 1] + 0.03f),
                    0.036f, 0.028f, 4, 0.86f, 0.72f, 0.34f, CustomWorldMat.PALACE_GOLD
                )
            }
        }
        // Gilded finial orb, spire, N-S-E-W cardinal pointers & guild pennant weathervane
        m.addSphere(MatId.CANVAS_COLOR, 0f, domeY + 2.34f, rzMid, 0.24f, 0.24f, 0.24f, 4, 10, 0.99f, 0.84f, 0.28f, CustomWorldMat.PALACE_GOLD)
        m.addCylinder(MatId.CANVAS_COLOR, 0f, domeY + 2.50f, rzMid, 0.055f, 0.018f, 1.25f, 6, 0.98f, 0.82f, 0.26f, CustomWorldMat.PALACE_GOLD)
        m.addBeam(MatId.CANVAS_COLOR, -0.44f, domeY + 2.86f, rzMid, 0.44f, domeY + 2.86f, rzMid, 0.022f, 0.022f, 4, 0.96f, 0.80f, 0.28f, CustomWorldMat.PALACE_GOLD)
        m.addBeam(MatId.CANVAS_COLOR, 0f, domeY + 2.86f, rzMid - 0.44f, 0f, domeY + 2.86f, rzMid + 0.44f, 0.022f, 0.022f, 4, 0.96f, 0.80f, 0.28f, CustomWorldMat.PALACE_GOLD)
        m.addBox(MatId.CANVAS_COLOR, -0.64f, domeY + 3.16f, rzMid - 0.03f, 0.68f, domeY + 3.30f, rzMid + 0.03f, 0.99f, 0.84f, 0.28f, 0.5f, CustomWorldMat.PALACE_GOLD)
    }

    private fun buildCentralFountainPlaza(m: MarketMeshBuilder) {
        val fx = 0f; val fz = 1.2f
        val y0 = m.gy(fx, fz) + 0.06f

        m.addShadowBlob(fx, fz, 3.80f, 3.80f)

        // 2-Step 16-Facet Carved Limestone Foundation Plinth
        m.addCylinder(MatId.STONE_LIGHT, fx, y0 - 0.10f, fz, 3.60f, 3.50f, 0.24f, 16, 0.92f, 0.90f, 0.85f, CustomWorldMat.PALACE_LIMESTONE)
        m.addCylinder(MatId.STONE_LIGHT, fx, y0 + 0.14f, fz, 3.10f, 3.02f, 0.22f, 16, 0.96f, 0.93f, 0.88f, CustomWorldMat.PALACE_LIMESTONE)

        // 16-Facet Sculpted Limestone Basin + Recessed Facet Relief Panels + Overhanging Bullnose Marble Coping
        m.addCylinder(MatId.STONE_LIGHT, fx, y0 + 0.34f, fz, 2.48f, 2.48f, 0.12f, 16, 0.36f, 0.64f, 0.72f)
        m.addHollowOctagonWall(MatId.STONE_LIGHT, fx, y0 + 0.34f, fz, 2.74f, 2.36f, 0.66f, 16, 0.96f, 0.93f, 0.87f, CustomWorldMat.PALACE_LIMESTONE)
        m.addHollowOctagonWall(MatId.STONE_LIGHT, fx, y0 + 0.96f, fz, 2.86f, 2.30f, 0.10f, 16, 1.00f, 0.97f, 0.91f, CustomWorldMat.PALACE_LIMESTONE)
        // Carved bronze rosette medallions mounted around the 8 cardinal/diagonal outer facets
        for (mi in 0 until 8) {
            val a = mi.toFloat() / 8f * TWO_PI
            m.addSphere(MatId.CANVAS_COLOR, fx + cos(a) * 2.75f, y0 + 0.68f, fz + sin(a) * 2.75f, 0.14f, 0.14f, 0.14f, 3, 6, 0.92f, 0.76f, 0.30f, CustomWorldMat.PALACE_GOLD)
        }

        // Animated Shimmering Turquoise Main Pool Water!
        m.addWaterDisc(fx, fz, 2.42f, y0 + 0.88f, 16)

        // Sculpted Central Pedestal + 4 Bronze Lion-Head Water Spouts + 2 Fluted Scalloped Bowls + Gilded Urn Finial!
        m.addCylinder(MatId.STONE_LIGHT, fx, y0 + 0.42f, fz, 0.82f, 0.50f, 1.16f, 12, 0.96f, 0.93f, 0.87f, CustomWorldMat.PALACE_LIMESTONE)
        // 4 Bronze lion-head spouts & lower water-jet arcs at cardinal points!
        for (li in 0 until 4) {
            val ang = li * PI.toFloat() * 0.5f
            val ca = cos(ang); val sa = sin(ang)
            m.addSphere(MatId.CANVAS_COLOR, fx + ca * 0.66f, y0 + 1.32f, fz + sa * 0.66f, 0.16f, 0.15f, 0.16f, 3, 6, 0.94f, 0.78f, 0.28f, CustomWorldMat.PALACE_GOLD)
            m.addBeam(MatId.CANVAS_COLOR, fx + ca * 0.72f, y0 + 1.30f, fz + sa * 0.72f, fx + ca * 1.32f, y0 + 1.18f, fz + sa * 1.32f, 0.032f, 0.040f, 5, 0.82f, 0.96f, 1.00f)
            m.addBeam(MatId.CANVAS_COLOR, fx + ca * 1.32f, y0 + 1.18f, fz + sa * 1.32f, fx + ca * 1.66f, y0 + 0.86f, fz + sa * 1.66f, 0.040f, 0.056f, 5, 0.90f, 0.98f, 1.00f)
            m.addSphere(MatId.CANVAS_COLOR, fx + ca * 1.66f, y0 + 0.89f, fz + sa * 1.66f, 0.15f, 0.04f, 0.15f, 3, 6, 0.95f, 0.99f, 1.00f)
        }

        // Lower 16-Facet Fluted Scalloped Bowl + Animated Water Disc
        m.addCylinder(MatId.STONE_LIGHT, fx, y0 + 1.54f, fz, 0.48f, 1.36f, 0.36f, 16, 0.98f, 0.95f, 0.89f, CustomWorldMat.PALACE_LIMESTONE, capTop = false)
        m.addHollowOctagonWall(MatId.STONE_LIGHT, fx, y0 + 1.86f, fz, 1.40f, 1.16f, 0.15f, 16, 1.00f, 0.97f, 0.91f, CustomWorldMat.PALACE_LIMESTONE)
        m.addWaterDisc(fx, fz, 1.20f, y0 + 1.95f, 12)

        // Upper Fluted Column & Scalloped Chalice Bowl
        m.addCylinder(MatId.STONE_LIGHT, fx, y0 + 1.86f, fz, 0.36f, 0.24f, 0.86f, 12, 0.97f, 0.94f, 0.88f, CustomWorldMat.PALACE_LIMESTONE)
        m.addCylinder(MatId.STONE_LIGHT, fx, y0 + 2.66f, fz, 0.26f, 0.72f, 0.26f, 16, 0.99f, 0.96f, 0.90f, CustomWorldMat.PALACE_LIMESTONE)
        m.addWaterDisc(fx, fz, 0.62f, y0 + 2.93f, 10)

        // Gilded Bronze Classical Urn Finial + Central Rising Plume + 4 Graceful Upper Water-Jet Arcs!
        m.addCylinder(MatId.CANVAS_COLOR, fx, y0 + 2.90f, fz, 0.18f, 0.09f, 0.48f, 10, 0.96f, 0.80f, 0.28f, CustomWorldMat.PALACE_GOLD)
        m.addSphere(MatId.CANVAS_COLOR, fx, y0 + 3.44f, fz, 0.18f, 0.22f, 0.18f, 4, 8, 0.99f, 0.84f, 0.30f, CustomWorldMat.PALACE_GOLD)
        // Sparkling vertical center water plume
        m.addCylinder(MatId.CANVAS_COLOR, fx, y0 + 3.58f, fz, 0.045f, 0.14f, 0.64f, 8, 0.86f, 0.97f, 1.00f)
        m.addSphere(MatId.CANVAS_COLOR, fx, y0 + 4.22f, fz, 0.18f, 0.12f, 0.18f, 3, 6, 0.94f, 0.99f, 1.00f)

        for (j in 0 until 4) {
            val ang = (j + 0.5f) * PI.toFloat() * 0.5f
            val ca = cos(ang); val sa = sin(ang)
            val r0 = 0.62f; val yA0 = y0 + 2.90f
            val r1 = 1.28f; val yA1 = y0 + 2.40f
            val r2 = 1.76f; val yA2 = y0 + 1.62f
            val r3 = 1.98f; val yA3 = y0 + 0.86f
            m.addBeam(MatId.CANVAS_COLOR, fx + ca * r0, yA0, fz + sa * r0, fx + ca * r1, yA1, fz + sa * r1, 0.040f, 0.048f, 5, 0.78f, 0.94f, 1.00f)
            m.addBeam(MatId.CANVAS_COLOR, fx + ca * r1, yA1, fz + sa * r1, fx + ca * r2, yA2, fz + sa * r2, 0.048f, 0.056f, 5, 0.84f, 0.96f, 1.00f)
            m.addBeam(MatId.CANVAS_COLOR, fx + ca * r2, yA2, fz + sa * r2, fx + ca * r3, yA3, fz + sa * r3, 0.056f, 0.072f, 5, 0.90f, 0.99f, 1.00f)
            m.addSphere(MatId.CANVAS_COLOR, fx + ca * r3, y0 + 0.90f, fz + sa * r3, 0.20f, 0.05f, 0.20f, 3, 6, 0.95f, 0.99f, 1.00f)
        }

        // 4 Ornate Slatted Oak & Wrought-Iron Scroll-Arm Benches + 4 Classical Pedestal Floral Urns!
        val benchAngles = floatArrayOf(0.785f, 2.356f, 3.927f, 5.498f)
        val planterColors = arrayOf(
            floatArrayOf(0.96f, 0.20f, 0.28f),
            floatArrayOf(0.99f, 0.78f, 0.14f),
            floatArrayOf(0.68f, 0.34f, 0.90f),
            floatArrayOf(0.98f, 0.46f, 0.22f)
        )
        for (i in 0 until 4) {
            val a = benchAngles[i]
            val ca = cos(a); val sa = sin(a)
            val bx = fx + ca * 4.82f
            val bz = fz + sa * 4.82f
            val by = m.gy(bx, bz) + 0.07f
            val tx = -sa; val tz = ca
            fun benchPt(along: Float, depth: Float, yOff: Float): FloatArray =
                floatArrayOf(bx + tx * along + ca * depth, by + yOff, bz + tz * along + sa * depth)

            // Twin contoured oak seat planks
            for (dOff in floatArrayOf(-0.14f, 0.10f)) {
                val s0 = benchPt(-0.92f, dOff - 0.10f, 0.46f); val s1 = benchPt(0.92f, dOff - 0.10f, 0.46f)
                val s2 = benchPt(0.92f, dOff + 0.10f, 0.46f); val s3 = benchPt(-0.92f, dOff + 0.10f, 0.46f)
                m.addQuad(MatId.TIMBER_BARN, s0[0], s0[1], s0[2], s1[0], s1[1], s1[2], s2[0], s2[1], s2[2], s3[0], s3[1], s3[2], 0f, 0f, 2f, 0.4f, 0.92f, 0.80f, 0.64f, doubleSided = true)
            }
            // Twin slatted backrest planks
            for (hOff in floatArrayOf(0.60f, 0.80f)) {
                val b0 = benchPt(-0.92f, 0.24f, hOff); val b1 = benchPt(0.92f, 0.24f, hOff)
                val b2 = benchPt(0.92f, 0.29f, hOff + 0.15f); val b3 = benchPt(-0.92f, 0.29f, hOff + 0.15f)
                m.addQuad(MatId.TIMBER_BARN, b0[0], b0[1], b0[2], b1[0], b1[1], b1[2], b2[0], b2[1], b2[2], b3[0], b3[1], b3[2], 0f, 0f, 2f, 0.4f, 0.88f, 0.76f, 0.60f, doubleSided = true)
            }
            // Wrought-iron legs + curved armrests + decorative center brace
            for (end in floatArrayOf(-0.80f, 0.80f)) {
                val lp0 = benchPt(end, -0.20f, 0f); val lp1 = benchPt(end, -0.20f, 0.66f)
                val lp2 = benchPt(end, 0.24f, 0f); val lp3 = benchPt(end, 0.30f, 0.96f)
                val armBack = benchPt(end, 0.26f, 0.66f)
                m.addBeam(MatId.CANVAS_COLOR, lp0[0], lp0[1], lp0[2], lp1[0], lp1[1], lp1[2], 0.042f, 0.042f, 4, 0.18f, 0.20f, 0.24f)
                m.addBeam(MatId.CANVAS_COLOR, lp2[0], lp2[1], lp2[2], lp3[0], lp3[1], lp3[2], 0.042f, 0.042f, 4, 0.18f, 0.20f, 0.24f)
                m.addBeam(MatId.CANVAS_COLOR, lp1[0], lp1[1], lp1[2], armBack[0], armBack[1], armBack[2], 0.036f, 0.036f, 4, 0.18f, 0.20f, 0.24f)
            }

            // Sculpted Classical Pedestal Floral Urn overflowing with layered blooms!
            val px = bx + tx * 1.48f; val pz = bz + tz * 1.48f
            val py = m.gy(px, pz) + 0.07f
            val fc = planterColors[i]
            m.addBox(MatId.STONE_LIGHT, px - 0.32f, py, pz - 0.32f, px + 0.32f, py + 0.22f, pz + 0.32f, 0.94f, 0.91f, 0.85f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            m.addCylinder(MatId.STONE_LIGHT, px, py + 0.22f, pz, 0.20f, 0.14f, 0.18f, 10, 0.96f, 0.93f, 0.87f, CustomWorldMat.PALACE_LIMESTONE)
            m.addCylinder(MatId.ROOF_TERRACOTTA, px, py + 0.40f, pz, 0.24f, 0.46f, 0.44f, 10, 0.92f, 0.58f, 0.38f)
            m.addHollowOctagonWall(MatId.ROOF_TERRACOTTA, px, py + 0.80f, pz, 0.50f, 0.40f, 0.08f, 10, 0.96f, 0.64f, 0.44f)
            // Living alpha-cutout leaf sprays overflowing the terracotta urn + sculpted floral blooms!
            for (li in 0 until 5) {
                val la = li * TWO_PI / 5f + i * 0.4f
                m.addLeafBoughCard(
                    px + cos(la) * 0.22f, py + 0.98f, pz + sin(la) * 0.22f,
                    0.56f, 0.42f, la + 1.57f, 0.34f,
                    0.28f, 0.60f, 0.22f, row = 0, col = (li + i) % 3,
                    crownCx = px, crownCy = py + 0.82f, crownCz = pz
                )
            }
            for (bi in 0 until 7) {
                val ba = bi * TWO_PI / 7f
                val rad = if (bi == 0) 0f else 0.25f
                val bh = if (bi == 0) 1.22f else 1.10f
                m.addSphere(MatId.CANVAS_COLOR, px + cos(ba) * rad, py + bh, pz + sin(ba) * rad, 0.12f, 0.10f, 0.12f, 3, 6, fc[0], fc[1], fc[2])
            }
        }
    }

    // =========================================================================
    // LIVING BUSTLING MARKET CROWD: Photorealistic 1.72m Human Citizens & Merchants
    // Bones encoded via UV.y = v + bone * 10f
    // =========================================================================

    private class ActorPartBuf {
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

        fun loft(rings: Array<FloatArray>, segs: Int, bone: Int, r: Float, g: Float, b: Float, capBottom: Boolean = true, capTop: Boolean = true) {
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
            if (capBottom && rings.isNotEmpty()) {
                val a = rings.first()
                for (s in 0 until segs) {
                    val t0 = s.toFloat() / segs * TWO_PI
                    val t1 = (s + 1).toFloat() / segs * TWO_PI
                    tri(a[0], a[1], a[2], a[0] + cos(t0) * a[3], a[1], a[2] + sin(t0) * a[4], a[0] + cos(t1) * a[3], a[1], a[2] + sin(t1) * a[4], bone, r * 0.78f, g * 0.78f, b * 0.78f)
                }
            }
            if (capTop && rings.isNotEmpty()) {
                val c = rings.last()
                for (s in 0 until segs) {
                    val t0 = s.toFloat() / segs * TWO_PI
                    val t1 = (s + 1).toFloat() / segs * TWO_PI
                    tri(c[0], c[1], c[2], c[0] + cos(t1) * c[3], c[1], c[2] + sin(t1) * c[4], c[0] + cos(t0) * c[3], c[1], c[2] + sin(t0) * c[4], bone, r * 1.04f, g * 1.04f, b * 1.04f)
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

    fun buildMarketCitizenUnitMesh(): MarketCitizenUnitMesh {
        val body = ActorPartBuf()
        val coat = ActorPartBuf()
        val metal = ActorPartBuf()

        val skinR = 0.90f; val skinG = 0.72f; val skinB = 0.59f
        val bootR = 0.25f; val bootG = 0.17f; val bootB = 0.12f
        val trouserR = 0.34f; val trouserG = 0.30f; val trouserB = 0.26f
        val linenR = 0.96f; val linenG = 0.93f; val linenB = 0.86f
        val hairR = 0.26f; val hairG = 0.17f; val hairB = 0.11f

        // --- BONE 0: Anatomical Left/Right Legs, Knees, Ankles & Leather Boots ---
        for (side in floatArrayOf(1f, -1f)) {
            val lx = side * 0.102f
            // Sculpted leather shoe: distinct heel & rounded toe-box for realistic heel-strike / toe-off!
            body.sphere(lx, 0.042f, -0.020f, 0.048f, 0.042f, 0.056f, 4, 7, 0, bootR * 0.92f, bootG * 0.92f, bootB * 0.92f)
            body.sphere(lx, 0.044f, 0.058f, 0.054f, 0.044f, 0.095f, 4, 8, 0, bootR, bootG, bootB)
            // Tapered ankle & leather boot calf (cleanly articulated around ankle y=0.12 & knee y=0.48)
            body.loft(
                arrayOf(
                    floatArrayOf(lx, 0.055f, 0.002f, 0.048f, 0.054f),
                    floatArrayOf(lx, 0.13f, 0.000f, 0.050f, 0.055f),
                    floatArrayOf(lx, 0.27f, -0.006f, 0.062f, 0.068f),
                    floatArrayOf(lx, 0.38f, -0.004f, 0.065f, 0.069f)
                ),
                9, 0, bootR * 1.08f, bootG * 1.08f, bootB * 1.08f
            )
            // Tailored wool trousers from upper calf through knee (0.48) to hip socket (0.88)
            body.loft(
                arrayOf(
                    floatArrayOf(lx, 0.36f, -0.004f, 0.069f, 0.072f),
                    floatArrayOf(lx, 0.48f, 0.008f, 0.074f, 0.078f),
                    floatArrayOf(lx, 0.68f, 0.004f, 0.090f, 0.094f),
                    floatArrayOf(lx * 0.84f, 0.89f, 0.000f, 0.094f, 0.096f)
                ),
                10, 0, trouserR, trouserG, trouserB
            )
        }

        // --- BONE 1: Tailored Old World Doublet/Coat, Apron, Brass Buttons & Sculpted Head ---
        coat.loft(
            arrayOf(
                floatArrayOf(0f, 0.66f, 0f, 0.218f, 0.158f),
                floatArrayOf(0f, 0.84f, 0f, 0.178f, 0.132f),
                floatArrayOf(0f, 0.98f, 0.004f, 0.165f, 0.125f),
                floatArrayOf(0f, 1.18f, 0.012f, 0.205f, 0.145f),
                floatArrayOf(0f, 1.36f, 0.008f, 0.228f, 0.138f),
                floatArrayOf(0f, 1.43f, 0.002f, 0.150f, 0.110f)
            ),
            12, 1, 0.94f, 0.94f, 0.94f
        )
        // Brass doublet buttons down front placket
        for (bi in 0 until 3) {
            metal.sphere(0f, 1.10f + bi * 0.10f, 0.148f, 0.014f, 0.014f, 0.010f, 2, 5, 1, 0.98f, 0.82f, 0.28f)
        }
        // Crisp cream-linen merchant apron & collar
        body.loft(
            arrayOf(
                floatArrayOf(0f, 0.64f, 0.098f, 0.125f, 0.048f),
                floatArrayOf(0f, 0.86f, 0.105f, 0.118f, 0.042f),
                floatArrayOf(0f, 0.96f, 0.102f, 0.110f, 0.038f)
            ),
            8, 1, linenR, linenG, linenB
        )
        body.loft(
            arrayOf(
                floatArrayOf(0f, 0.93f, 0f, 0.176f, 0.136f),
                floatArrayOf(0f, 0.99f, 0f, 0.176f, 0.136f)
            ),
            12, 1, 0.24f, 0.16f, 0.11f
        )
        metal.sphere(0f, 0.96f, 0.138f, 0.042f, 0.036f, 0.018f, 3, 6, 1, 0.96f, 0.80f, 0.28f)
        body.loft(
            arrayOf(
                floatArrayOf(0f, 1.40f, 0.006f, 0.098f, 0.092f),
                floatArrayOf(0f, 1.45f, 0.006f, 0.088f, 0.084f)
            ),
            10, 1, linenR, linenG, linenB
        )
        body.loft(
            arrayOf(
                floatArrayOf(0f, 1.43f, 0.006f, 0.056f, 0.058f),
                floatArrayOf(0f, 1.51f, 0.008f, 0.052f, 0.054f)
            ),
            9, 1, skinR * 0.95f, skinG * 0.94f, skinB * 0.93f
        )
        body.sphere(0f, 1.605f, 0.010f, 0.094f, 0.114f, 0.104f, 7, 11, 1, skinR, skinG, skinB)
        body.sphere(0f, 1.522f, 0.072f, 0.036f, 0.030f, 0.034f, 3, 6, 1, skinR * 0.98f, skinG * 0.96f, skinB * 0.95f)
        body.sphere(0f, 1.592f, 0.114f, 0.018f, 0.028f, 0.022f, 3, 6, 1, skinR * 1.02f, skinG * 0.97f, skinB * 0.95f)
        body.sphere(0.095f, 1.595f, 0.002f, 0.016f, 0.028f, 0.020f, 3, 5, 1, skinR * 0.94f, skinG * 0.90f, skinB * 0.88f)
        body.sphere(-0.095f, 1.595f, 0.002f, 0.016f, 0.028f, 0.020f, 3, 5, 1, skinR * 0.94f, skinG * 0.90f, skinB * 0.88f)
        for (es in floatArrayOf(1f, -1f)) {
            body.sphere(es * 0.036f, 1.615f, 0.094f, 0.016f, 0.012f, 0.010f, 3, 6, 1, 0.96f, 0.96f, 0.95f)
            metal.sphere(es * 0.036f, 1.615f, 0.101f, 0.009f, 0.009f, 0.007f, 3, 5, 1, 0.12f, 0.10f, 0.10f)
            body.sphere(es * 0.037f, 1.636f, 0.096f, 0.024f, 0.007f, 0.009f, 2, 5, 1, hairR, hairG, hairB)
        }
        body.sphere(0f, 1.552f, 0.098f, 0.024f, 0.009f, 0.010f, 2, 5, 1, 0.78f, 0.44f, 0.40f)
        body.sphere(0f, 1.635f, -0.012f, 0.102f, 0.096f, 0.108f, 5, 9, 1, hairR, hairG, hairB)
        coat.loft(
            arrayOf(
                floatArrayOf(0f, 1.665f, 0.002f, 0.104f, 0.108f),
                floatArrayOf(0f, 1.712f, 0.000f, 0.134f, 0.136f),
                floatArrayOf(0f, 1.752f, -0.004f, 0.092f, 0.096f)
            ),
            10, 1, 0.86f, 0.86f, 0.86f
        )

        // --- BONE 2 (Left Arm) & BONE 3 (Right Arm) with articulated shoulder, elbow (y=1.11) & wrist ---
        for (idx in 0 until 2) {
            val isLeft = (idx == 0)
            val bone = if (isLeft) 2 else 3
            val ax = if (isLeft) 0.220f else -0.220f
            coat.sphere(ax, 1.355f, 0.004f, 0.068f, 0.068f, 0.068f, 4, 7, bone, 0.94f, 0.94f, 0.94f)
            coat.loft(
                arrayOf(
                    floatArrayOf(ax, 1.35f, 0.004f, 0.062f, 0.064f),
                    floatArrayOf(ax * 1.04f, 1.23f, 0.008f, 0.058f, 0.060f),
                    floatArrayOf(ax * 1.06f, 1.11f, 0.014f, 0.054f, 0.055f),
                    floatArrayOf(ax * 1.08f, 1.02f, 0.024f, 0.050f, 0.051f),
                    floatArrayOf(ax * 1.09f, 0.94f, 0.034f, 0.047f, 0.049f)
                ),
                9, bone, 0.92f, 0.92f, 0.92f
            )
            body.loft(
                arrayOf(
                    floatArrayOf(ax * 1.09f, 0.945f, 0.034f, 0.051f, 0.053f),
                    floatArrayOf(ax * 1.10f, 0.895f, 0.040f, 0.046f, 0.048f)
                ),
                8, bone, linenR, linenG, linenB
            )
            body.sphere(ax * 1.10f, 0.842f, 0.048f, 0.035f, 0.054f, 0.042f, 4, 6, bone, skinR, skinG, skinB)
        }

        return MarketCitizenUnitMesh(
            bodyVerts = body.toArray(),
            coatVerts = coat.toArray(),
            metalVerts = metal.toArray()
        )
    }

    /**
     * 24 Lively Market Citizens driven by `MarketplaceCitizenSim` (exact locked-village AI):
     * - 10 Merchants staffing all 10 themed stalls (stepping along counters, glancing & greeting passersby)
     * - 14 Strolling Shoppers walking organically across Outer Stall Avenue (0), Fountain Promenade (1) & Arcade Cross-Loop (2)
     */
    fun buildMarketCitizenActors(): List<MarketCitizenActor> = listOf(
        // 10 Stall Merchants (every themed stall actively staffed!)
        MarketCitizenActor(MarketCitizenRole.MERCHANT, -14.1f, -6.8f, (PI * 0.5).toFloat(), 0.78f, 0.22f, 0.22f, 0.4f, 0, 0f),
        MarketCitizenActor(MarketCitizenRole.MERCHANT, -14.1f, -2.0f, (PI * 0.5).toFloat(), 0.88f, 0.70f, 0.30f, 1.5f, 0, 0f),
        MarketCitizenActor(MarketCitizenRole.MERCHANT, -14.1f, 5.2f, (PI * 0.5).toFloat(), 0.22f, 0.54f, 0.34f, 2.7f, 0, 0f),
        MarketCitizenActor(MarketCitizenRole.MERCHANT, -14.1f, 10.0f, (PI * 0.5).toFloat(), 0.22f, 0.42f, 0.72f, 3.8f, 0, 0f),
        MarketCitizenActor(MarketCitizenRole.MERCHANT, 14.1f, -6.8f, (-PI * 0.5).toFloat(), 0.58f, 0.18f, 0.38f, 0.9f, 0, 0f),
        MarketCitizenActor(MarketCitizenRole.MERCHANT, 14.1f, -2.0f, (-PI * 0.5).toFloat(), 0.84f, 0.38f, 0.52f, 2.1f, 0, 0f),
        MarketCitizenActor(MarketCitizenRole.MERCHANT, 14.1f, 5.2f, (-PI * 0.5).toFloat(), 0.84f, 0.44f, 0.18f, 3.3f, 0, 0f),
        MarketCitizenActor(MarketCitizenRole.MERCHANT, 14.1f, 10.0f, (-PI * 0.5).toFloat(), 0.20f, 0.56f, 0.56f, 4.7f, 0, 0f),
        MarketCitizenActor(MarketCitizenRole.MERCHANT, -5.8f, 13.7f, PI.toFloat(), 0.76f, 0.20f, 0.20f, 1.2f, 0, 0f),
        MarketCitizenActor(MarketCitizenRole.MERCHANT, 5.8f, 13.7f, PI.toFloat(), 0.24f, 0.34f, 0.54f, 2.9f, 0, 0f),

        // 14 Strolling Shoppers distributed across all 3 curated marketplace promenade loops!
        MarketCitizenActor(MarketCitizenRole.SHOPPER, -10.4f, -4.2f, 0f, 0.22f, 0.36f, 0.68f, 0.0f, 0, 1.24f),
        MarketCitizenActor(MarketCitizenRole.SHOPPER, 10.4f, 4.0f, 0f, 0.76f, 0.24f, 0.26f, 1.4f, 0, 1.16f),
        MarketCitizenActor(MarketCitizenRole.SHOPPER, -4.4f, 10.8f, 0f, 0.24f, 0.52f, 0.32f, 2.8f, 0, 1.22f),
        MarketCitizenActor(MarketCitizenRole.SHOPPER, 4.4f, 10.8f, 0f, 0.64f, 0.32f, 0.18f, 4.2f, 0, 1.14f),
        MarketCitizenActor(MarketCitizenRole.SHOPPER, -10.2f, 6.4f, 0f, 0.18f, 0.48f, 0.54f, 5.6f, 0, 1.20f),
        MarketCitizenActor(MarketCitizenRole.SHOPPER, 10.2f, -3.5f, 0f, 0.72f, 0.52f, 0.22f, 7.1f, 0, 1.18f),
        MarketCitizenActor(MarketCitizenRole.SHOPPER, 4.2f, -3.2f, 0f, 0.78f, 0.58f, 0.20f, 0.7f, 1, 1.15f),
        MarketCitizenActor(MarketCitizenRole.SHOPPER, -4.2f, 5.6f, 0f, 0.48f, 0.26f, 0.56f, 2.2f, 1, 1.22f),
        MarketCitizenActor(MarketCitizenRole.SHOPPER, 0.0f, -4.4f, 0f, 0.28f, 0.48f, 0.54f, 3.6f, 1, 1.12f),
        MarketCitizenActor(MarketCitizenRole.SHOPPER, 5.6f, 1.2f, 0f, 0.56f, 0.20f, 0.34f, 5.1f, 1, 1.25f),
        MarketCitizenActor(MarketCitizenRole.SHOPPER, -5.2f, -6.4f, 0f, 0.34f, 0.44f, 0.66f, 1.1f, 2, 1.18f),
        MarketCitizenActor(MarketCitizenRole.SHOPPER, 5.2f, -6.4f, 0f, 0.68f, 0.30f, 0.24f, 2.6f, 2, 1.24f),
        MarketCitizenActor(MarketCitizenRole.SHOPPER, 0.0f, 7.4f, 0f, 0.26f, 0.56f, 0.36f, 4.0f, 2, 1.16f),
        MarketCitizenActor(MarketCitizenRole.SHOPPER, -9.8f, 1.5f, 0f, 0.62f, 0.44f, 0.20f, 5.4f, 2, 1.20f)
    )
}
