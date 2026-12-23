package com.example.anno3d

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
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
 * Ultra-Detailed Anno 1800 Old World Grand Marketplace ("아노 대시장")
 * Located at (MARKETPLACE_X = 120, MARKETPLACE_Z = 90) in the SE Commercial Quarter,
 * strictly outside the locked ±72 x ±62 village, connected to the East Highway & South Avenue.
 *
 * Features:
 * - 41m x 33m beveled cobblestone plaza with travertine cross-promenades & raised limestone curb
 * - Monumental 2-story red-brick & cream-plaster Grand Market Hall with 5 ground-floor stone arcade arches,
 *   an open central carriage pass-through tunnel for the North Trade Boulevard, stepped Flemish gables,
 *   dormer windows, flower boxes, and an octagonal verdigris-copper domed clock & bell cupola
 * - Central Ornate Tiered Limestone Market Fountain with real animated shimmering water (waterVerts),
 *   2 scalloped water tiers, gilded bronze finial, curving water-jet arcs, 4 oak benches & floral planters
 * - 10 Vibrant Themed Market Stalls with striped awnings & sculpted 3D goods (Fruit, Bakery, Cheese,
 *   Fishmonger, Silk Textiles, Florist, Spices & Coffee, Pottery, Butcher, Copperware)
 * - Festive overhead pennant bunting garlands, 8 glowing wrought-iron street lanterns, 4-wheeled Merchant
 *   Trade Wagon piled with wine casks & sacks, Guild Weighing Scale Post, West Market Gate Arch, and shade oaks
 * - Photorealistic 1.72m articulated Market Citizens (8 welcoming merchants + 6 strolling/browsing shoppers)
 */
object WorldMarketplaceBuilder {

    private const val VERTEX_FLOATS = 11
    private const val TWO_PI = (PI * 2.0).toFloat()
    private const val MAX_VERTS_PER_CHUNK = 24000

    private fun lin(c: Float): Float = c.coerceIn(0f, 1f).pow(2.2f)

    internal fun renderedTerrainY(px: Float, pz: Float): Float =
        WorldMilitaryBarracksBuilder.renderedTerrainY(px, pz)

    private class MarketMeshBuilder(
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
        private val finishedChunks = ArrayList<WorldMatChunk>(24)
        private var shadowArr = FloatArray(1024 * 3)
        private var shadowSize = 0
        private var waterArr = FloatArray(256 * 5)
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
                // Outer wall
                addQuad(mat, cx + c0 * rOut, y0, cz + s0 * rOut, cx + c1 * rOut, y0, cz + s1 * rOut, cx + c1 * rOut, y1, cz + s1 * rOut, cx + c0 * rOut, y1, cz + s0 * rOut, 0f, 0f, 1.5f, h * 0.7f, r, g, b, custom)
                // Inner wall
                addQuad(mat, cx + c1 * rIn, y0, cz + s1 * rIn, cx + c0 * rIn, y0, cz + s0 * rIn, cx + c0 * rIn, y1, cz + s0 * rIn, cx + c1 * rIn, y1, cz + s1 * rIn, 0f, 0f, 1.5f, h * 0.7f, r * 0.82f, g * 0.84f, b * 0.88f, custom)
                // Top coping ledge
                addQuad(mat, cx + c0 * rOut, y1, cz + s0 * rOut, cx + c1 * rOut, y1, cz + s1 * rOut, cx + c1 * rIn, y1, cz + s1 * rIn, cx + c0 * rIn, y1, cz + s0 * rIn, 0f, 0f, 1.5f, 0.4f, r * 1.05f, g * 1.05f, b * 1.05f, custom)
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

        fun addSpokedWheel(cx: Float, cy: Float, cz: Float, radius: Float, thickness: Float, spokes: Int = 8) {
            val innerR = radius * 0.84f
            val halfT = thickness * 0.5f
            addBeam(MatId.TIMBER_DARK, cx - halfT * 1.45f, cy, cz, cx + halfT * 1.45f, cy, cz, radius * 0.21f, radius * 0.21f, 8, 0.86f, 0.78f, 0.68f, capEnds = true)
            addBeam(MatId.CANVAS_COLOR, cx - halfT * 1.65f, cy, cz, cx + halfT * 1.65f, cy, cz, radius * 0.11f, radius * 0.11f, 6, 0.26f, 0.28f, 0.32f, capEnds = true)
            val rimSegs = 12
            for (i in 0 until rimSegs) {
                val a0 = i.toFloat() / rimSegs * TWO_PI
                val a1 = (i + 1).toFloat() / rimSegs * TWO_PI
                val y0 = cy + sin(a0) * radius; val z0 = cz + cos(a0) * radius
                val y1 = cy + sin(a1) * radius; val z1 = cz + cos(a1) * radius
                val iy0 = cy + sin(a0) * innerR; val iz0 = cz + cos(a0) * innerR
                val iy1 = cy + sin(a1) * innerR; val iz1 = cz + cos(a1) * innerR
                addQuad(MatId.CANVAS_COLOR, cx - halfT, y0, z0, cx + halfT, y0, z0, cx + halfT, y1, z1, cx - halfT, y1, z1, 0f, 0f, 1f, 1f, 0.24f, 0.26f, 0.30f)
                addQuad(MatId.TIMBER_BARN, cx + halfT, iy0, iz0, cx + halfT, y0, z0, cx + halfT, y1, z1, cx + halfT, iy1, iz1, 0f, 0f, 1f, 1f, 0.94f, 0.88f, 0.80f)
                addQuad(MatId.TIMBER_BARN, cx - halfT, y0, z0, cx - halfT, iy0, iz0, cx - halfT, iy1, iz1, cx - halfT, y1, z1, 0f, 0f, 1f, 1f, 0.86f, 0.80f, 0.72f)
            }
            for (s in 0 until spokes) {
                val ang = s.toFloat() / spokes * TWO_PI
                addBeam(MatId.TIMBER_BARN, cx, cy, cz, cx, cy + sin(ang) * innerR, cz + cos(ang) * innerR, radius * 0.062f, radius * 0.050f, 5, 0.95f, 0.88f, 0.80f)
            }
        }

        fun addBarrel(cx: Float, yBase: Float, cz: Float, rMid: Float = 0.34f, h: Float = 0.82f) {
            val rEnd = rMid * 0.82f
            addCylinder(MatId.TIMBER_BARN, cx, yBase, cz, rEnd, rMid, h * 0.5f, 10, 0.92f, 0.80f, 0.64f, capTop = false)
            addCylinder(MatId.TIMBER_BARN, cx, yBase + h * 0.5f, cz, rMid, rEnd, h * 0.5f, 10, 0.94f, 0.82f, 0.66f, capTop = true)
            // Iron hoops
            addCylinder(MatId.CANVAS_COLOR, cx, yBase + h * 0.16f, cz, rMid * 0.92f, rMid * 0.96f, 0.045f, 10, 0.24f, 0.25f, 0.28f, capTop = false)
            addCylinder(MatId.CANVAS_COLOR, cx, yBase + h * 0.78f, cz, rMid * 0.96f, rMid * 0.92f, 0.045f, 10, 0.24f, 0.25f, 0.28f, capTop = false)
        }

        fun addLanternPost(lx: Float, lz: Float, height: Float = 3.55f) {
            val y0 = gy(lx, lz) + 0.04f
            // Octagonal stone & iron plinth
            addCylinder(MatId.STONE_LIGHT, lx, y0 - 0.08f, lz, 0.30f, 0.24f, 0.34f, 8, 0.88f, 0.86f, 0.82f, CustomWorldMat.PALACE_LIMESTONE)
            addCylinder(MatId.CANVAS_COLOR, lx, y0 + 0.26f, lz, 0.14f, 0.075f, 0.75f, 8, 0.18f, 0.20f, 0.24f)
            addCylinder(MatId.CANVAS_COLOR, lx, y0 + 1.00f, lz, 0.068f, 0.048f, height - 1.0f, 8, 0.20f, 0.22f, 0.26f)
            // Ornamental crossbar + scroll
            addBox(MatId.CANVAS_COLOR, lx - 0.32f, y0 + height - 0.52f, lz - 0.03f, lx + 0.32f, y0 + height - 0.46f, lz + 0.03f, 0.22f, 0.24f, 0.28f)
            // Glowing warm amber lantern glass cage + pointed iron cap
            val lTop = y0 + height
            addCylinder(MatId.CANVAS_COLOR, lx, lTop, lz, 0.13f, 0.18f, 0.34f, 6, 1.00f, 0.86f, 0.44f)
            addCylinder(MatId.CANVAS_COLOR, lx, lTop + 0.34f, lz, 0.22f, 0.03f, 0.20f, 6, 0.18f, 0.20f, 0.24f)
            addSphere(MatId.CANVAS_COLOR, lx, lTop + 0.56f, lz, 0.045f, 0.055f, 0.045f, 3, 6, 0.96f, 0.80f, 0.28f, CustomWorldMat.PALACE_GOLD)
            addShadowBlob(lx, lz, 0.52f, 0.52f)
        }

        fun addPennantGarland(x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float, sag: Float = 0.65f, count: Int = 9) {
            val palette = arrayOf(
                floatArrayOf(0.84f, 0.18f, 0.18f),
                floatArrayOf(0.95f, 0.76f, 0.20f),
                floatArrayOf(0.18f, 0.44f, 0.78f),
                floatArrayOf(0.18f, 0.62f, 0.34f),
                floatArrayOf(0.96f, 0.92f, 0.84f)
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
                    val dx = (nx - px) * 0.38f
                    val dz = (nz - pz) * 0.38f
                    addTri(
                        MatId.CANVAS_COLOR,
                        mx - dx, my, mz - dz,
                        mx + dx, my, mz + dz,
                        mx, my - 0.36f, mz,
                        0f, 0f, 1f, 0f, 0.5f, 1f,
                        c[0], c[1], c[2]
                    )
                    addTri(
                        MatId.CANVAS_COLOR,
                        mx + dx, my, mz + dz,
                        mx - dx, my, mz - dz,
                        mx, my - 0.36f, mz,
                        0f, 0f, 1f, 0f, 0.5f, 1f,
                        c[0] * 0.90f, c[1] * 0.90f, c[2] * 0.90f
                    )
                }
                px = nx; py = ny; pz = nz
            }
        }

        fun addShadeOak(lx: Float, lz: Float, scale: Float = 1.0f) {
            val y0 = gy(lx, lz) - 0.10f
            addCylinder(MatId.TREE_BARK, lx, y0, lz, 0.42f * scale, 0.28f * scale, 2.5f * scale, 7, 0.86f, 0.78f, 0.70f, capTop = false)
            // Spreading oak canopy clusters
            addSphere(MatId.TREE_LEAVES, lx, y0 + 3.85f * scale, lz, 2.35f * scale, 1.75f * scale, 2.25f * scale, 5, 8, 0.74f, 0.92f, 0.58f)
            addSphere(MatId.TREE_LEAVES, lx + 1.15f * scale, y0 + 3.25f * scale, lz + 0.65f * scale, 1.55f * scale, 1.25f * scale, 1.50f * scale, 4, 7, 0.82f, 0.96f, 0.62f)
            addSphere(MatId.TREE_LEAVES, lx - 1.10f * scale, y0 + 3.35f * scale, lz - 0.55f * scale, 1.50f * scale, 1.20f * scale, 1.45f * scale, 4, 7, 0.68f, 0.88f, 0.54f)
            addSphere(MatId.TREE_LEAVES, lx + 0.25f * scale, y0 + 4.75f * scale, lz - 0.20f * scale, 1.40f * scale, 1.15f * scale, 1.35f * scale, 4, 7, 0.86f, 0.98f, 0.64f)
            // Stone tree-well planter ring
            addHollowOctagonWall(MatId.STONE_LIGHT, lx, y0 + 0.05f, lz, 1.05f * scale, 0.82f * scale, 0.36f, 8, 0.90f, 0.88f, 0.84f, CustomWorldMat.PALACE_LIMESTONE)
            addShadowBlob(lx, lz, 2.6f * scale, 2.5f * scale)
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

        // 1. Cobblestone Market Square, Travertine Cross-Promenades & Perimeter Stone Curbs
        buildCobblestoneSquare(m)

        // 2. Monumental 2-Story Old World Grand Market Hall with Open Central Pass-Through Arch & Copper Clock Cupola
        buildGrandMarketHall(m)

        // 3. Central Ornate Tiered Limestone Market Fountain (with animated waterVerts) + Benches & Floral Planters
        buildCentralFountainPlaza(m)

        // 4. 10 Vibrant Themed Market Stalls with Striped Awnings & Sculpted 3D Wares
        buildTenThemedMarketStalls(m)

        // 5. West Market Entrance Gate Archway, 4-Wheeled Merchant Trade Wagon, Guild Weighing Scale, Lanterns, Pennants & Oaks
        buildMarketPropsAndAtmosphere(m)

        return m.build()
    }

    private fun buildCobblestoneSquare(m: MarketMeshBuilder) {
        // Warm compacted stone apron under outer perimeter
        m.addTerrainPatch(MatId.DIRT_ROAD, CustomWorldMat.NONE, -21.6f, -17.6f, 21.6f, 17.6f, 10, 8, 0.032f, 0.24f, 0.90f, 0.86f, 0.78f)
        // Main sunlit cobblestone market square (41m x 33m)
        m.addTerrainPatch(MatId.STONE_LIGHT, CustomWorldMat.NONE, -20.4f, -16.4f, 20.4f, 16.4f, 16, 12, 0.056f, 0.34f, 0.90f, 0.87f, 0.82f)
        // Bright warm travertine cross-promenades (North-South through the Grand Hall arch, and East-West from West Gate)
        m.addTerrainPatch(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, -2.5f, -16.8f, 2.5f, 16.4f, 4, 14, 0.072f, 0.30f, 0.98f, 0.95f, 0.88f)
        m.addTerrainPatch(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, -20.8f, -2.2f, 20.4f, 2.4f, 14, 3, 0.072f, 0.30f, 0.98f, 0.95f, 0.88f)
        // Central fountain octagonal sunburst limestone apron around (0, 1.2)
        m.addTerrainPatch(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, -5.8f, -4.4f, 5.8f, 6.8f, 6, 6, 0.078f, 0.26f, 0.99f, 0.96f, 0.90f)

        // Low dressed-limestone perimeter balustrades/curbs with clean breaks at North Gate (x: -2.8..2.8, z=-16.4) & West Gate (x=-20.4, z: -2.6..2.6)
        fun curbSegment(x0: Float, z0: Float, x1: Float, z1: Float) {
            val midY = m.gy((x0 + x1) * 0.5f, (z0 + z1) * 0.5f)
            m.addBox(MatId.STONE_LIGHT, x0, midY - 0.12f, z0, x1, midY + 0.36f, z1, 0.92f, 0.90f, 0.84f, 0.4f, CustomWorldMat.PALACE_LIMESTONE)
            m.addBox(MatId.STONE_LIGHT, x0 - 0.05f, midY + 0.36f, z0 - 0.05f, x1 + 0.05f, midY + 0.45f, z1 + 0.05f, 0.98f, 0.96f, 0.90f, 0.4f, CustomWorldMat.PALACE_LIMESTONE)
        }
        // North curb flanking Market Hall
        curbSegment(-20.6f, -16.65f, -9.8f, -16.15f)
        curbSegment(9.8f, -16.65f, 20.6f, -16.15f)
        // South curb
        curbSegment(-20.6f, 16.15f, -1.8f, 16.65f)
        curbSegment(1.8f, 16.15f, 20.6f, 16.65f)
        // East curb
        curbSegment(20.15f, -16.2f, 20.65f, 16.2f)
        // West curb (broken cleanly for West Market Gate at z: -2.8..+2.8)
        curbSegment(-20.65f, -16.2f, -20.15f, -2.9f)
        curbSegment(-20.65f, 2.9f, -20.15f, 16.2f)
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

        m.addShadowBlob(0f, cz + 0.8f, 10.6f, 5.2f)

        // Ground Floor: 5-Bay Dressed Stone Arcade (open central carriage arch x: -2.0..+2.0 from front to back!)
        val pierXs = floatArrayOf(-9.2f, -5.52f, -1.95f, 1.95f, 5.52f, 9.2f)
        for (px in pierXs) {
            // Front & back stone piers with base plinths & carved capitals
            for (pz in floatArrayOf(zFront + 0.25f, zBack - 0.25f)) {
                m.addBox(MatId.STONE_LIGHT, px - 0.42f, y0 - 0.25f, pz - 0.42f, px + 0.42f, y0 + 0.55f, pz + 0.42f, 0.90f, 0.88f, 0.82f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
                m.addBox(MatId.STONE_LIGHT, px - 0.34f, y0 + 0.55f, pz - 0.34f, px + 0.34f, yArcadeTop - 0.38f, pz + 0.34f, 0.95f, 0.92f, 0.86f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
                m.addBox(MatId.STONE_LIGHT, px - 0.44f, yArcadeTop - 0.38f, pz - 0.44f, px + 0.44f, yArcadeTop - 0.14f, pz + 0.44f, 0.98f, 0.95f, 0.89f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            }
        }

        // Solid ground-floor exchange wings on Left (-9.1..-2.05) & Right (+2.05..+9.1) recessed behind the front arcade gallery
        for (sign in floatArrayOf(-1f, 1f)) {
            val wx0 = if (sign < 0f) -9.15f else 2.05f
            val wx1 = if (sign < 0f) -2.05f else 9.15f
            m.addBox(MatId.WALL_BRICK, wx0, y0 - 0.2f, zBack + 0.1f, wx1, yArcadeTop, zFront - 1.15f, 0.92f, 0.84f, 0.78f, 0.38f)
            // Warm glowing recessed ground-floor merchant display windows along the arcade
            val winXs = if (sign < 0f) floatArrayOf(-7.35f, -3.75f) else floatArrayOf(3.75f, 7.35f)
            for (wx in winXs) {
                m.addBox(MatId.TIMBER_DARK, wx - 0.88f, y0 + 0.85f, zFront - 1.18f, wx + 0.88f, y0 + 2.65f, zFront - 1.05f, 0.86f, 0.78f, 0.68f)
                m.addBox(MatId.CANVAS_COLOR, wx - 0.74f, y0 + 0.98f, zFront - 1.12f, wx + 0.74f, y0 + 2.52f, zFront - 1.02f, 0.98f, 0.84f, 0.52f)
                m.addBox(MatId.TIMBER_DARK, wx - 0.04f, y0 + 0.98f, zFront - 1.04f, wx + 0.04f, y0 + 2.52f, zFront - 0.99f, 0.80f, 0.72f, 0.62f)
                m.addBox(MatId.TIMBER_DARK, wx - 0.74f, y0 + 1.72f, zFront - 1.04f, wx + 0.74f, y0 + 1.80f, zFront - 0.99f, 0.80f, 0.72f, 0.62f)
            }
        }

        // Open central carriage tunnel ceiling & spandrel arches across all 5 front & back bays
        for (bay in 0 until 5) {
            val bx0 = pierXs[bay]
            val bx1 = pierXs[bay + 1]
            val bcx = (bx0 + bx1) * 0.5f
            val span = (bx1 - bx0) * 0.5f - 0.30f
            for (pz in floatArrayOf(zFront + 0.25f, zBack - 0.25f)) {
                // Spandrel frieze above arch
                m.addBox(MatId.STONE_LIGHT, bx0, yArcadeTop - 0.16f, pz - 0.36f, bx1, yArcadeTop + 0.28f, pz + 0.36f, 0.96f, 0.93f, 0.87f, 0.45f, CustomWorldMat.PALACE_LIMESTONE)
                // Sculpted semicircular voussoir arch blocks
                val segs = 7
                for (s in 0 until segs) {
                    val a0 = PI.toFloat() * s / segs
                    val a1 = PI.toFloat() * (s + 1) / segs
                    val am = (a0 + a1) * 0.5f
                    val ax = bcx + cos(am) * span
                    val ay = (yArcadeTop - 1.25f) + sin(am) * 1.12f
                    val isKey = (s == segs / 2)
                    val sz = if (isKey) 0.26f else 0.21f
                    m.addBox(
                        MatId.STONE_LIGHT,
                        ax - sz, ay - 0.18f, pz - 0.40f,
                        ax + sz, ay + 0.22f, pz + 0.40f,
                        if (isKey) 1.00f else 0.94f, if (isKey) 0.97f else 0.91f, if (isKey) 0.90f else 0.84f,
                        0.5f, CustomWorldMat.PALACE_LIMESTONE
                    )
                }
            }
        }
        // Central pass-through vaulted stone ceiling
        m.addBox(MatId.STONE_LIGHT, -2.05f, yArcadeTop - 0.22f, zBack - 0.15f, 2.05f, yArcadeTop + 0.15f, zFront + 0.15f, 0.84f, 0.82f, 0.78f, 0.4f)

        // Continuous projecting limestone belt-course cornice between floor 1 & floor 2
        m.addBox(MatId.STONE_LIGHT, -xHalf - 0.35f, yArcadeTop + 0.16f, zBack - 0.75f, xHalf + 0.35f, yArcadeTop + 0.48f, zFront + 0.75f, 0.99f, 0.96f, 0.90f, 0.4f, CustomWorldMat.PALACE_LIMESTONE)

        // Second Floor: Warm Red-Brick & Cream-Plaster Guild Exchange Hall
        m.addBox(MatId.WALL_BRICK, -xHalf, yArcadeTop + 0.46f, zBack - 0.45f, xHalf, yEave, zFront + 0.45f, 0.96f, 0.84f, 0.76f, 0.36f)
        // Central cream-plaster guild frontispiece bay
        m.addBox(MatId.WALL_CREAM, -2.65f, yArcadeTop + 0.48f, zFront + 0.35f, 2.65f, yEave + 0.65f, zFront + 0.62f, 0.99f, 0.96f, 0.90f, 0.36f)
        // Decorative stone corner quoins & vertical limestone pilasters
        for (px in pierXs) {
            m.addBox(MatId.STONE_LIGHT, px - 0.22f, yArcadeTop + 0.46f, zFront + 0.36f, px + 0.22f, yEave, zFront + 0.64f, 0.96f, 0.94f, 0.88f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            m.addBox(MatId.STONE_LIGHT, px - 0.22f, yArcadeTop + 0.46f, zBack - 0.64f, px + 0.22f, yEave, zBack - 0.36f, 0.94f, 0.92f, 0.86f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        }
        // Upper eave cornice
        m.addBox(MatId.STONE_LIGHT, -xHalf - 0.45f, yEave - 0.12f, zBack - 0.82f, xHalf + 0.45f, yEave + 0.22f, zFront + 0.82f, 0.99f, 0.96f, 0.90f, 0.4f, CustomWorldMat.PALACE_LIMESTONE)

        // 5 Tall Arched Second-Story Windows + Geranium Flower Boxes (Front & Back!)
        val winCenterXs = floatArrayOf(-7.35f, -3.72f, 0f, 3.72f, 7.35f)
        for (wx in winCenterXs) {
            val isCenter = abs(wx) < 0.1f
            val hw = if (isCenter) 0.92f else 0.72f
            val zOut = if (isCenter) zFront + 0.64f else zFront + 0.48f
            // Cream stone window surround
            m.addBox(MatId.STONE_LIGHT, wx - hw - 0.15f, yArcadeTop + 0.95f, zOut - 0.10f, wx + hw + 0.15f, yEave - 0.42f, zOut + 0.10f, 0.98f, 0.95f, 0.89f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            // Warm glowing mullioned window glass
            m.addBox(MatId.CANVAS_COLOR, wx - hw, yArcadeTop + 1.12f, zOut - 0.04f, wx + hw, yEave - 0.58f, zOut + 0.13f, 0.99f, 0.88f, 0.56f)
            // Dark timber mullions
            m.addBox(MatId.TIMBER_DARK, wx - 0.04f, yArcadeTop + 1.12f, zOut + 0.08f, wx + 0.04f, yEave - 0.58f, zOut + 0.16f, 0.75f, 0.66f, 0.56f)
            m.addBox(MatId.TIMBER_DARK, wx - hw, yArcadeTop + 1.90f, zOut + 0.08f, wx + hw, yArcadeTop + 1.98f, zOut + 0.16f, 0.75f, 0.66f, 0.56f)
            // Flower box & red/gold geranium blooms under each front window!
            m.addBox(MatId.TIMBER_BARN, wx - hw - 0.05f, yArcadeTop + 0.78f, zOut + 0.05f, wx + hw + 0.05f, yArcadeTop + 1.02f, zOut + 0.34f, 0.86f, 0.74f, 0.60f)
            for (fi in -2..2) {
                val fx = wx + fi * (hw * 0.36f)
                m.addSphere(MatId.TREE_LEAVES, fx, yArcadeTop + 1.10f, zOut + 0.22f, 0.18f, 0.13f, 0.16f, 3, 5, 0.34f, 0.74f, 0.32f)
                m.addSphere(MatId.CANVAS_COLOR, fx, yArcadeTop + 1.18f, zOut + 0.24f, 0.10f, 0.09f, 0.10f, 3, 5, if (fi % 2 == 0) 0.94f else 0.98f, if (fi % 2 == 0) 0.22f else 0.76f, 0.22f)
            }
            // Back window
            m.addBox(MatId.CANVAS_COLOR, wx - hw * 0.85f, yArcadeTop + 1.18f, zBack - 0.54f, wx + hw * 0.85f, yEave - 0.65f, zBack - 0.42f, 0.94f, 0.82f, 0.54f)
        }
        // Gilded Market Guild Emblem Sign above Central Archway!
        m.addBox(MatId.CANVAS_COLOR, -1.95f, yArcadeTop + 0.50f, zFront + 0.58f, 1.95f, yArcadeTop + 0.98f, zFront + 0.74f, 0.16f, 0.26f, 0.44f)
        m.addBox(MatId.CANVAS_COLOR, -1.85f, yArcadeTop + 0.56f, zFront + 0.72f, 1.85f, yArcadeTop + 0.92f, zFront + 0.78f, 0.98f, 0.82f, 0.28f, 0.5f, CustomWorldMat.PALACE_GOLD)

        // Steep Charcoal-Slate Gable Roof
        val rx0 = -xHalf - 0.55f; val rx1 = xHalf + 0.55f
        val rzF = zFront + 0.92f; val rzB = zBack - 0.92f
        val rzMid = (rzF + rzB) * 0.5f
        // Front slope
        m.addQuad(MatId.ROOF_SLATE, rx0, yEave + 0.12f, rzF, rx1, yEave + 0.12f, rzF, rx1, yRidge, rzMid, rx0, yRidge, rzMid, 0f, 0f, 8f, 3.2f, 0.86f, 0.90f, 0.96f)
        // Back slope
        m.addQuad(MatId.ROOF_SLATE, rx1, yEave + 0.12f, rzB, rx0, yEave + 0.12f, rzB, rx0, yRidge, rzMid, rx1, yRidge, rzMid, 0f, 0f, 8f, 3.2f, 0.80f, 0.84f, 0.90f)
        // Ridge beam cresting
        m.addBox(MatId.STONE_LIGHT, rx0 - 0.06f, yRidge - 0.08f, rzMid - 0.18f, rx1 + 0.06f, yRidge + 0.22f, rzMid + 0.18f, 0.96f, 0.94f, 0.88f, 0.4f, CustomWorldMat.PALACE_LIMESTONE)

        // East & West Stepped Flemish Brick Gables
        for (sign in floatArrayOf(-1f, 1f)) {
            val gx = sign * xHalf
            val xA = if (sign > 0f) gx - 0.25f else gx - 0.05f
            val xB = if (sign > 0f) gx + 0.05f else gx + 0.25f
            val gSteps = 4
            for (st in 0 until gSteps) {
                val frac = st.toFloat() / gSteps
                val nextFrac = (st + 1).toFloat() / gSteps
                val sy0 = yEave + frac * (yRidge - yEave)
                val sy1 = yEave + nextFrac * (yRidge - yEave) + 0.28f
                val halfSpan = (zFront - zBack) * 0.5f * (1f - frac * 0.82f) + 0.45f
                m.addBox(MatId.WALL_BRICK, xA, sy0, rzMid - halfSpan, xB, sy1, rzMid + halfSpan, 0.94f, 0.82f, 0.74f, 0.4f)
                m.addBox(MatId.STONE_LIGHT, xA - 0.08f, sy1, rzMid - halfSpan - 0.08f, xB + 0.08f, sy1 + 0.14f, rzMid + halfSpan + 0.08f, 0.98f, 0.96f, 0.90f, 0.4f, CustomWorldMat.PALACE_LIMESTONE)
            }
            // Brick chimney stacks near east & west gables
            val chX = sign * 6.8f
            m.addBox(MatId.WALL_BRICK, chX - 0.48f, yEave + 1.4f, rzMid - 1.55f, chX + 0.48f, yRidge + 1.15f, rzMid - 0.65f, 0.88f, 0.76f, 0.68f, 0.4f)
            m.addBox(MatId.STONE_LIGHT, chX - 0.58f, yRidge + 1.15f, rzMid - 1.65f, chX + 0.58f, yRidge + 1.35f, rzMid - 0.55f, 0.96f, 0.94f, 0.88f, 0.4f, CustomWorldMat.PALACE_LIMESTONE)
        }

        // 2 Front Slate Dormer Windows flanking the central clock cupola
        for (dx in floatArrayOf(-5.6f, 5.6f)) {
            val dz = zFront - 1.15f
            val dy = yEave + 0.85f
            m.addBox(MatId.WALL_CREAM, dx - 0.72f, dy, dz - 0.65f, dx + 0.72f, dy + 1.25f, dz + 0.65f, 0.98f, 0.95f, 0.88f)
            m.addBox(MatId.CANVAS_COLOR, dx - 0.46f, dy + 0.18f, dz + 0.60f, dx + 0.46f, dy + 1.05f, dz + 0.72f, 0.98f, 0.86f, 0.52f)
            // Pointed dormer slate roof
            m.addTri(MatId.ROOF_SLATE, dx - 0.88f, dy + 1.22f, dz + 0.80f, dx + 0.88f, dy + 1.22f, dz + 0.80f, dx, dy + 1.98f, dz + 0.80f, 0f, 0f, 1f, 0f, 0.5f, 1f, 0.86f, 0.90f, 0.96f)
            m.addQuad(MatId.ROOF_SLATE, dx - 0.88f, dy + 1.22f, dz - 0.85f, dx - 0.88f, dy + 1.22f, dz + 0.80f, dx, dy + 1.98f, dz + 0.80f, dx, dy + 1.98f, dz - 0.85f, 0f, 0f, 1.5f, 1f, 0.84f, 0.88f, 0.94f)
            m.addQuad(MatId.ROOF_SLATE, dx + 0.88f, dy + 1.22f, dz + 0.80f, dx + 0.88f, dy + 1.22f, dz - 0.85f, dx, dy + 1.98f, dz - 0.85f, dx, dy + 1.98f, dz + 0.80f, 0f, 0f, 1.5f, 1f, 0.88f, 0.92f, 0.98f)
        }

        // Signature Central Octagonal Clock & Bell Cupola with Verdigris-Copper Dome & Gilded Weathervane!
        val cBase = yRidge - 0.45f
        // Square dressed-stone clock drum
        m.addBox(MatId.STONE_LIGHT, -1.65f, cBase, rzMid - 1.65f, 1.65f, cBase + 2.35f, rzMid + 1.65f, 0.98f, 0.95f, 0.89f, 0.4f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.STONE_LIGHT, -1.82f, cBase + 2.30f, rzMid - 1.82f, 1.82f, cBase + 2.55f, rzMid + 1.82f, 1.00f, 0.97f, 0.91f, 0.4f, CustomWorldMat.PALACE_LIMESTONE)
        // 4 White-and-Gold Town Clock Faces with hands!
        val clockY = cBase + 1.38f
        for (dir in 0 until 4) {
            val isZ = (dir == 0 || dir == 1)
            val sign = if (dir == 0 || dir == 2) 1f else -1f
            if (isZ) {
                val fz = rzMid + sign * 1.68f
                m.addBox(MatId.CANVAS_COLOR, -0.78f, clockY - 0.78f, fz - 0.04f, 0.78f, clockY + 0.78f, fz + 0.04f, 0.96f, 0.80f, 0.28f, 0.5f, CustomWorldMat.PALACE_GOLD)
                m.addBox(MatId.CANVAS_COLOR, -0.66f, clockY - 0.66f, fz + sign * 0.03f, 0.66f, clockY + 0.66f, fz + sign * 0.07f, 0.98f, 0.97f, 0.92f)
                // Clock hands (10:10 iconic pose!)
                m.addBeam(MatId.CANVAS_COLOR, 0f, clockY, fz + sign * 0.09f, -0.34f * sign, clockY + 0.34f, fz + sign * 0.09f, 0.042f, 0.025f, 4, 0.14f, 0.15f, 0.18f)
                m.addBeam(MatId.CANVAS_COLOR, 0f, clockY, fz + sign * 0.09f, 0.44f * sign, clockY + 0.28f, fz + sign * 0.09f, 0.036f, 0.020f, 4, 0.14f, 0.15f, 0.18f)
            } else {
                val fx = sign * 1.68f
                m.addBox(MatId.CANVAS_COLOR, fx - 0.04f, clockY - 0.78f, rzMid - 0.78f, fx + 0.04f, clockY + 0.78f, rzMid + 0.78f, 0.96f, 0.80f, 0.28f, 0.5f, CustomWorldMat.PALACE_GOLD)
                m.addBox(MatId.CANVAS_COLOR, fx + sign * 0.03f, clockY - 0.66f, rzMid - 0.66f, fx + sign * 0.07f, clockY + 0.66f, rzMid + 0.66f, 0.98f, 0.97f, 0.92f)
            }
        }
        // Open Octagonal Lantern Belfry (8 slender stone colonnettes + hanging bronze market bell!)
        val belfryY = cBase + 2.55f
        for (i in 0 until 8) {
            val a = i.toFloat() / 8f * TWO_PI
            val cx = cos(a) * 1.18f; val czP = rzMid + sin(a) * 1.18f
            m.addCylinder(MatId.STONE_LIGHT, cx, belfryY, czP, 0.11f, 0.10f, 1.38f, 6, 0.96f, 0.94f, 0.88f, CustomWorldMat.PALACE_LIMESTONE)
        }
        // Hanging gleaming bronze market bell inside the belfry
        m.addCylinder(MatId.CANVAS_COLOR, 0f, belfryY + 0.38f, rzMid, 0.46f, 0.24f, 0.62f, 10, 0.86f, 0.66f, 0.26f, CustomWorldMat.PALACE_GOLD)
        m.addSphere(MatId.CANVAS_COLOR, 0f, belfryY + 0.34f, rzMid, 0.11f, 0.11f, 0.11f, 3, 6, 0.94f, 0.76f, 0.28f, CustomWorldMat.PALACE_GOLD)
        // Verdigris-Copper Octagonal Ribbed Dome + Gilded Finial Spire
        val domeY = belfryY + 1.38f
        m.addCylinder(MatId.STONE_LIGHT, 0f, domeY - 0.08f, rzMid, 1.48f, 1.42f, 0.22f, 8, 0.98f, 0.96f, 0.90f, CustomWorldMat.PALACE_LIMESTONE)
        m.addCylinder(MatId.CANVAS_COLOR, 0f, domeY + 0.12f, rzMid, 1.38f, 1.08f, 0.78f, 8, 0.30f, 0.66f, 0.56f)
        m.addCylinder(MatId.CANVAS_COLOR, 0f, domeY + 0.90f, rzMid, 1.08f, 0.52f, 0.72f, 8, 0.34f, 0.72f, 0.60f)
        m.addCylinder(MatId.CANVAS_COLOR, 0f, domeY + 1.62f, rzMid, 0.52f, 0.12f, 0.58f, 8, 0.38f, 0.76f, 0.64f)
        // Gilded finial orb & weathervane spire
        m.addSphere(MatId.CANVAS_COLOR, 0f, domeY + 2.32f, rzMid, 0.22f, 0.22f, 0.22f, 4, 8, 0.99f, 0.84f, 0.28f, CustomWorldMat.PALACE_GOLD)
        m.addCylinder(MatId.CANVAS_COLOR, 0f, domeY + 2.48f, rzMid, 0.055f, 0.018f, 1.15f, 6, 0.98f, 0.82f, 0.26f, CustomWorldMat.PALACE_GOLD)
        m.addBox(MatId.CANVAS_COLOR, -0.58f, domeY + 3.05f, rzMid - 0.03f, 0.62f, domeY + 3.16f, rzMid + 0.03f, 0.99f, 0.84f, 0.28f, 0.5f, CustomWorldMat.PALACE_GOLD)
    }

    private fun buildCentralFountainPlaza(m: MarketMeshBuilder) {
        val fx = 0f; val fz = 1.2f
        val y0 = m.gy(fx, fz) + 0.06f

        m.addShadowBlob(fx, fz, 3.65f, 3.65f)

        // 2-step octagonal carved limestone foundation plinth
        m.addCylinder(MatId.STONE_LIGHT, fx, y0 - 0.10f, fz, 3.55f, 3.45f, 0.24f, 8, 0.92f, 0.90f, 0.85f, CustomWorldMat.PALACE_LIMESTONE)
        m.addCylinder(MatId.STONE_LIGHT, fx, y0 + 0.14f, fz, 3.05f, 2.98f, 0.22f, 8, 0.95f, 0.93f, 0.88f, CustomWorldMat.PALACE_LIMESTONE)

        // Octagonal fountain basin rim + teal stone basin floor
        m.addCylinder(MatId.STONE_LIGHT, fx, y0 + 0.34f, fz, 2.42f, 2.42f, 0.12f, 8, 0.42f, 0.66f, 0.72f)
        m.addHollowOctagonWall(MatId.STONE_LIGHT, fx, y0 + 0.34f, fz, 2.72f, 2.34f, 0.64f, 8, 0.97f, 0.94f, 0.88f, CustomWorldMat.PALACE_LIMESTONE)

        // Real animated shimmering turquoise fountain water!
        m.addWaterDisc(fx, fz, 2.38f, y0 + 0.84f, 8)

        // Ornate Central Pedestal + 2 Scalloped Water Bowls + Gilded Bronze Finial
        m.addCylinder(MatId.STONE_LIGHT, fx, y0 + 0.42f, fz, 0.74f, 0.46f, 1.15f, 8, 0.96f, 0.93f, 0.87f, CustomWorldMat.PALACE_LIMESTONE)
        // Lower scalloped bowl
        m.addCylinder(MatId.STONE_LIGHT, fx, y0 + 1.52f, fz, 0.48f, 1.32f, 0.34f, 10, 0.98f, 0.95f, 0.89f, CustomWorldMat.PALACE_LIMESTONE, capTop = false)
        m.addHollowOctagonWall(MatId.STONE_LIGHT, fx, y0 + 1.82f, fz, 1.32f, 1.14f, 0.14f, 10, 0.99f, 0.96f, 0.90f, CustomWorldMat.PALACE_LIMESTONE)
        m.addWaterDisc(fx, fz, 1.16f, y0 + 1.91f, 8)
        // Upper column & chalice bowl
        m.addCylinder(MatId.STONE_LIGHT, fx, y0 + 1.82f, fz, 0.36f, 0.24f, 0.82f, 8, 0.97f, 0.94f, 0.88f, CustomWorldMat.PALACE_LIMESTONE)
        m.addCylinder(MatId.STONE_LIGHT, fx, y0 + 2.60f, fz, 0.26f, 0.68f, 0.24f, 10, 0.99f, 0.96f, 0.90f, CustomWorldMat.PALACE_LIMESTONE)
        // Gilded bronze finial urn & sparkling water-jet arcs curving down into the basin!
        m.addCylinder(MatId.CANVAS_COLOR, fx, y0 + 2.82f, fz, 0.16f, 0.08f, 0.44f, 8, 0.96f, 0.80f, 0.28f, CustomWorldMat.PALACE_GOLD)
        m.addSphere(MatId.CANVAS_COLOR, fx, y0 + 3.32f, fz, 0.16f, 0.20f, 0.16f, 4, 8, 0.99f, 0.84f, 0.30f, CustomWorldMat.PALACE_GOLD)
        for (j in 0 until 4) {
            val ang = (j + 0.5f) * PI.toFloat() * 0.5f
            val ca = cos(ang); val sa = sin(ang)
            // Graceful 3-segment sparkling water arc from upper bowl to main basin
            val r0 = 0.60f; val yA0 = y0 + 2.80f
            val r1 = 1.25f; val yA1 = y0 + 2.32f
            val r2 = 1.72f; val yA2 = y0 + 1.58f
            val r3 = 1.92f; val yA3 = y0 + 0.82f
            m.addBeam(MatId.CANVAS_COLOR, fx + ca * r0, yA0, fz + sa * r0, fx + ca * r1, yA1, fz + sa * r1, 0.040f, 0.048f, 5, 0.78f, 0.94f, 1.00f)
            m.addBeam(MatId.CANVAS_COLOR, fx + ca * r1, yA1, fz + sa * r1, fx + ca * r2, yA2, fz + sa * r2, 0.048f, 0.056f, 5, 0.82f, 0.96f, 1.00f)
            m.addBeam(MatId.CANVAS_COLOR, fx + ca * r2, yA2, fz + sa * r2, fx + ca * r3, yA3, fz + sa * r3, 0.056f, 0.072f, 5, 0.88f, 0.98f, 1.00f)
            // White splash foam ring where each jet hits the water
            m.addSphere(MatId.CANVAS_COLOR, fx + ca * r3, y0 + 0.86f, fz + sa * r3, 0.18f, 0.05f, 0.18f, 3, 6, 0.94f, 0.98f, 1.00f)
        }

        // 4 Oak & Wrought-Iron Market Benches + 4 Blooming Terracotta Planters framing the fountain diagonals
        val benchAngles = floatArrayOf(0.785f, 2.356f, 3.927f, 5.498f)
        val planterColors = arrayOf(
            floatArrayOf(0.94f, 0.22f, 0.28f),
            floatArrayOf(0.98f, 0.76f, 0.16f),
            floatArrayOf(0.68f, 0.34f, 0.88f),
            floatArrayOf(0.98f, 0.48f, 0.22f)
        )
        for (i in 0 until 4) {
            val a = benchAngles[i]
            val ca = cos(a); val sa = sin(a)
            val bx = fx + ca * 4.75f
            val bz = fz + sa * 4.75f
            val by = m.gy(bx, bz) + 0.06f
            // Oriented oak bench facing the fountain
            val tx = -sa; val tz = ca // tangent along bench length
            fun benchPt(along: Float, depth: Float, yOff: Float): FloatArray =
                floatArrayOf(bx + tx * along + ca * depth, by + yOff, bz + tz * along + sa * depth)
            // Seat plank
            val s0 = benchPt(-0.88f, -0.22f, 0.46f); val s1 = benchPt(0.88f, -0.22f, 0.46f)
            val s2 = benchPt(0.88f, 0.22f, 0.46f); val s3 = benchPt(-0.88f, 0.22f, 0.46f)
            m.addQuad(MatId.TIMBER_BARN, s0[0], s0[1], s0[2], s1[0], s1[1], s1[2], s2[0], s2[1], s2[2], s3[0], s3[1], s3[2], 0f, 0f, 2f, 0.6f, 0.92f, 0.80f, 0.64f, doubleSided = true)
            // Backrest plank
            val b0 = benchPt(-0.88f, 0.24f, 0.56f); val b1 = benchPt(0.88f, 0.24f, 0.56f)
            val b2 = benchPt(0.88f, 0.32f, 0.92f); val b3 = benchPt(-0.88f, 0.32f, 0.92f)
            m.addQuad(MatId.TIMBER_BARN, b0[0], b0[1], b0[2], b1[0], b1[1], b1[2], b2[0], b2[1], b2[2], b3[0], b3[1], b3[2], 0f, 0f, 2f, 0.6f, 0.88f, 0.76f, 0.60f, doubleSided = true)
            // Wrought-iron bench legs
            for (end in floatArrayOf(-0.72f, 0.72f)) {
                val lp0 = benchPt(end, -0.18f, 0f); val lp1 = benchPt(end, -0.18f, 0.46f)
                val lp2 = benchPt(end, 0.22f, 0f); val lp3 = benchPt(end, 0.28f, 0.92f)
                m.addBeam(MatId.CANVAS_COLOR, lp0[0], lp0[1], lp0[2], lp1[0], lp1[1], lp1[2], 0.045f, 0.045f, 4, 0.20f, 0.22f, 0.25f)
                m.addBeam(MatId.CANVAS_COLOR, lp2[0], lp2[1], lp2[2], lp3[0], lp3[1], lp3[2], 0.045f, 0.045f, 4, 0.20f, 0.22f, 0.25f)
            }

            // Terracotta flower urn right beside the bench
            val px = bx + tx * 1.38f; val pz = bz + tz * 1.38f
            val py = m.gy(px, pz) + 0.06f
            val fc = planterColors[i]
            m.addCylinder(MatId.ROOF_TERRACOTTA, px, py, pz, 0.34f, 0.48f, 0.58f, 8, 0.92f, 0.62f, 0.42f)
            m.addSphere(MatId.TREE_LEAVES, px, py + 0.72f, pz, 0.46f, 0.30f, 0.46f, 4, 6, 0.36f, 0.76f, 0.34f)
            for (bi in 0 until 5) {
                val ba = bi * TWO_PI / 5f
                m.addSphere(MatId.CANVAS_COLOR, px + cos(ba) * 0.24f, py + 0.90f, pz + sin(ba) * 0.24f, 0.14f, 0.12f, 0.14f, 3, 5, fc[0], fc[1], fc[2])
            }
        }
    }

    private enum class StallTheme {
        FRUIT, BAKERY, CHEESE, FISH,
        TEXTILES, FLORIST, SPICES, POTTERY,
        BUTCHER, COPPERWARE
    }

    private fun buildTenThemedMarketStalls(m: MarketMeshBuilder) {
        // West Row (4 stalls at lx = -13.6, facing +X into the square, yaw = +PI/2)
        buildMarketStall(m, -13.6f, -6.8f, (PI * 0.5).toFloat(), StallTheme.FRUIT, 0.84f, 0.18f, 0.20f, 0.98f, 0.94f, 0.86f)
        buildMarketStall(m, -13.6f, -2.0f, (PI * 0.5).toFloat(), StallTheme.BAKERY, 0.92f, 0.68f, 0.18f, 0.98f, 0.95f, 0.86f)
        buildMarketStall(m, -13.6f, 5.2f, (PI * 0.5).toFloat(), StallTheme.CHEESE, 0.18f, 0.58f, 0.34f, 0.98f, 0.95f, 0.86f)
        buildMarketStall(m, -13.6f, 10.0f, (PI * 0.5).toFloat(), StallTheme.FISH, 0.18f, 0.42f, 0.76f, 0.96f, 0.96f, 0.98f)

        // East Row (4 stalls at lx = +13.6, facing -X into the square, yaw = -PI/2)
        buildMarketStall(m, 13.6f, -6.8f, (-PI * 0.5).toFloat(), StallTheme.TEXTILES, 0.58f, 0.14f, 0.32f, 0.96f, 0.80f, 0.28f)
        buildMarketStall(m, 13.6f, -2.0f, (-PI * 0.5).toFloat(), StallTheme.FLORIST, 0.86f, 0.36f, 0.52f, 0.98f, 0.95f, 0.90f)
        buildMarketStall(m, 13.6f, 5.2f, (-PI * 0.5).toFloat(), StallTheme.SPICES, 0.86f, 0.40f, 0.16f, 0.98f, 0.92f, 0.80f)
        buildMarketStall(m, 13.6f, 10.0f, (-PI * 0.5).toFloat(), StallTheme.POTTERY, 0.16f, 0.56f, 0.58f, 0.98f, 0.94f, 0.86f)

        // South Promenade Pair (2 stalls at lz = +13.2, facing -Z toward the fountain, yaw = PI)
        buildMarketStall(m, -5.8f, 13.2f, PI.toFloat(), StallTheme.BUTCHER, 0.78f, 0.16f, 0.18f, 0.98f, 0.96f, 0.92f)
        buildMarketStall(m, 5.8f, 13.2f, PI.toFloat(), StallTheme.COPPERWARE, 0.22f, 0.30f, 0.48f, 0.96f, 0.80f, 0.28f)
    }

    private fun buildMarketStall(
        m: MarketMeshBuilder,
        cx: Float, cz: Float,
        yaw: Float,
        theme: StallTheme,
        c1r: Float, c1g: Float, c1b: Float,
        c2r: Float, c2g: Float, c2b: Float
    ) {
        val y0 = m.gy(cx, cz) + 0.05f
        val cs = cos(yaw); val sn = sin(yaw)
        // Local frame: +u = right along stall frontage (-1.85..+1.85), +w = forward toward customer (-1.15..+1.15)
        fun wx(lu: Float, lw: Float): Float = cx + lu * cs + lw * sn
        fun wz(lu: Float, lw: Float): Float = cz - lu * sn + lw * cs

        fun localBox(mat: MatId, u0: Float, yA: Float, w0: Float, u1: Float, yB: Float, w1: Float, r: Float, g: Float, b: Float, custom: CustomWorldMat = CustomWorldMat.NONE) {
            val x00 = wx(u0, w0); val z00 = wz(u0, w0)
            val x10 = wx(u1, w0); val z10 = wz(u1, w0)
            val x11 = wx(u1, w1); val z11 = wz(u1, w1)
            val x01 = wx(u0, w1); val z01 = wz(u0, w1)
            // Front (+w1), Back (w0), Right (u1), Left (u0), Top (yB)
            m.addQuad(mat, x01, yA, z01, x11, yA, z11, x11, yB, z11, x01, yB, z01, 0f, 0f, 1.5f, 1f, r, g, b, custom)
            m.addQuad(mat, x10, yA, z10, x00, yA, z00, x00, yB, z00, x10, yB, z10, 0f, 0f, 1.5f, 1f, r * 0.90f, g * 0.90f, b * 0.90f, custom)
            m.addQuad(mat, x11, yA, z11, x10, yA, z10, x10, yB, z10, x11, yB, z11, 0f, 0f, 1f, 1f, r * 0.94f, g * 0.94f, b * 0.94f, custom)
            m.addQuad(mat, x00, yA, z00, x01, yA, z01, x01, yB, z01, x00, yB, z00, 0f, 0f, 1f, 1f, r * 0.88f, g * 0.88f, b * 0.88f, custom)
            m.addQuad(mat, x01, yB, z01, x11, yB, z11, x10, yB, z10, x00, yB, z00, 0f, 0f, 1.5f, 1f, r * 1.04f, g * 1.04f, b * 1.04f, custom)
        }

        m.addShadowBlob(cx, cz, 2.35f, 1.65f)

        // 4 sturdy oak timber corner posts (taller in back 2.85m, sloping gently down to front 2.38m)
        val postUs = floatArrayOf(-1.78f, 1.78f)
        for (pu in postUs) {
            m.addCylinder(MatId.TIMBER_DARK, wx(pu, -1.05f), y0 - 0.08f, wz(pu, -1.05f), 0.085f, 0.075f, 2.95f, 6, 0.88f, 0.78f, 0.66f)
            m.addCylinder(MatId.TIMBER_DARK, wx(pu, 0.92f), y0 - 0.08f, wz(pu, 0.92f), 0.082f, 0.072f, 2.48f, 6, 0.88f, 0.78f, 0.66f)
            // Angled roof rafters
            m.addBeam(MatId.TIMBER_DARK, wx(pu, -1.25f), y0 + 2.86f, wz(pu, -1.25f), wx(pu, 1.38f), y0 + 2.26f, wz(pu, 1.38f), 0.055f, 0.050f, 5, 0.84f, 0.74f, 0.62f)
        }
        // Horizontal wooden lintels & rear backdrop shelving board
        m.addBeam(MatId.TIMBER_DARK, wx(-1.90f, -1.05f), y0 + 2.82f, wz(-1.90f, -1.05f), wx(1.90f, -1.05f), y0 + 2.82f, wz(1.90f, -1.05f), 0.06f, 0.06f, 5, 0.84f, 0.74f, 0.62f)
        m.addBeam(MatId.TIMBER_DARK, wx(-1.90f, 0.92f), y0 + 2.38f, wz(-1.90f, 0.92f), wx(1.90f, 0.92f), y0 + 2.38f, wz(1.90f, 0.92f), 0.055f, 0.055f, 5, 0.84f, 0.74f, 0.62f)

        // Crafted Wooden Merchant Counter (front + draped cloth apron skirt + display shelf)
        localBox(MatId.TIMBER_BARN, -1.74f, y0, 0.14f, 1.74f, y0 + 0.92f, 0.94f, 0.92f, 0.82f, 0.68f)
        // Overhanging beveled counter tabletop
        localBox(MatId.TIMBER_BARN, -1.84f, y0 + 0.92f, 0.06f, 1.84f, y0 + 1.00f, 1.04f, 0.98f, 0.88f, 0.74f)
        // Decorative front painted fascia apron matching awning color
        localBox(MatId.CANVAS_COLOR, -1.62f, y0 + 0.14f, 0.92f, 1.62f, y0 + 0.86f, 0.98f, c1r * 0.92f, c1g * 0.92f, c1b * 0.92f)
        // Rear low storage shelf behind merchant
        localBox(MatId.TIMBER_BARN, -1.68f, y0, -1.04f, 1.68f, y0 + 0.82f, -0.62f, 0.86f, 0.76f, 0.62f)

        // Vibrant 8-Stripe Sloping Canvas Awning with Scalloped Valance Fringe!
        val stripes = 8
        val uSpan = 3.92f
        val uStart = -uSpan * 0.5f
        val du = uSpan / stripes
        for (s in 0 until stripes) {
            val ua = uStart + s * du
            val ub = ua + du
            val isAlt = (s % 2 == 1)
            val sr = if (isAlt) c2r else c1r
            val sg = if (isAlt) c2g else c1g
            val sb = if (isAlt) c2b else c1b
            val wBack = -1.28f; val yBack = y0 + 2.94f
            val wFront = 1.44f; val yFront = y0 + 2.28f
            // Main sloping awning stripe
            m.addQuad(
                MatId.CANVAS_COLOR,
                wx(ua, wFront), yFront, wz(ua, wFront),
                wx(ub, wFront), yFront, wz(ub, wFront),
                wx(ub, wBack), yBack, wz(ub, wBack),
                wx(ua, wBack), yBack, wz(ua, wBack),
                0f, 0f, 1f, 2f, sr, sg, sb, doubleSided = true
            )
            // Hanging front scalloped valance flap
            m.addQuad(
                MatId.CANVAS_COLOR,
                wx(ua, wFront), yFront - 0.30f, wz(ua, wFront),
                wx(ub, wFront), yFront - 0.30f, wz(ub, wFront),
                wx(ub, wFront), yFront, wz(ub, wFront),
                wx(ua, wFront), yFront, wz(ua, wFront),
                0f, 0f, 1f, 0.5f, sr * 0.95f, sg * 0.95f, sb * 0.95f, doubleSided = true
            )
            // Pointed scallop tab at bottom of valance
            val um = (ua + ub) * 0.5f
            m.addTri(MatId.CANVAS_COLOR, wx(ua, wFront), yFront - 0.30f, wz(ua, wFront), wx(ub, wFront), yFront - 0.30f, wz(ub, wFront), wx(um, wFront), yFront - 0.44f, wz(um, wFront), 0f, 0f, 1f, 0f, 0.5f, 1f, sr * 0.92f, sg * 0.92f, sb * 0.92f)
        }

        // Theme-Specific Sculpted 3D Market Wares displayed generously across the counter & front crates!
        val yTop = y0 + 1.00f
        when (theme) {
            StallTheme.FRUIT -> {
                // 4 wooden orchard bins overflowing with ruby apples, golden oranges, sunny lemons & green melons
                val fruitCols = arrayOf(
                    floatArrayOf(0.86f, 0.16f, 0.16f), // apples
                    floatArrayOf(0.98f, 0.54f, 0.12f), // oranges
                    floatArrayOf(0.98f, 0.86f, 0.18f), // lemons
                    floatArrayOf(0.32f, 0.72f, 0.26f)  // melons & pears
                )
                for (i in 0 until 4) {
                    val bu = -1.26f + i * 0.84f
                    localBox(MatId.TIMBER_BARN, bu - 0.34f, yTop, 0.22f, bu + 0.34f, yTop + 0.18f, 0.94f, 0.92f, 0.82f, 0.66f)
                    val fc = fruitCols[i]
                    for (fi in 0 until 6) {
                        val fu = bu + (fi % 3 - 1) * 0.19f
                        val fw = 0.42f + (fi / 3) * 0.28f
                        val rad = if (i == 3) 0.14f else 0.11f
                        m.addSphere(MatId.CANVAS_COLOR, wx(fu, fw), yTop + 0.22f + (fi % 2) * 0.05f, wz(fu, fw), rad, rad * 0.92f, rad, 3, 6, fc[0], fc[1], fc[2])
                    }
                    m.addSphere(MatId.CANVAS_COLOR, wx(bu, 0.56f), yTop + 0.33f, wz(bu, 0.56f), 0.12f, 0.11f, 0.12f, 3, 6, fc[0], fc[1], fc[2])
                }
                // Front orchard apple basket on the cobblestones
                m.addCylinder(MatId.TIMBER_BARN, wx(-1.25f, 1.32f), y0, wz(-1.25f, 1.32f), 0.28f, 0.34f, 0.44f, 8, 0.88f, 0.74f, 0.54f)
                m.addSphere(MatId.CANVAS_COLOR, wx(-1.25f, 1.32f), y0 + 0.48f, wz(-1.25f, 1.32f), 0.28f, 0.16f, 0.28f, 3, 6, 0.86f, 0.18f, 0.18f)
            }
            StallTheme.BAKERY -> {
                // Golden crusty boules, braided brioche, long baguettes & crimson berry pies!
                for (i in 0 until 4) {
                    val bu = -1.22f + i * 0.52f
                    m.addSphere(MatId.CANVAS_COLOR, wx(bu, 0.58f), yTop + 0.11f, wz(bu, 0.58f), 0.21f, 0.13f, 0.19f, 4, 7, 0.86f, 0.62f, 0.30f)
                }
                // Baguette rack on the right side
                for (b in 0 until 4) {
                    val bu = 0.72f + b * 0.22f
                    m.addBeam(MatId.CANVAS_COLOR, wx(bu, 0.26f), yTop + 0.08f, wz(bu, 0.26f), wx(bu, 0.92f), yTop + 0.24f, wz(bu, 0.92f), 0.068f, 0.062f, 6, 0.90f, 0.68f, 0.34f, capEnds = true)
                }
                // Sweet berry tart & flour sack
                m.addCylinder(MatId.CANVAS_COLOR, wx(-0.10f, 0.82f), yTop, wz(-0.10f, 0.82f), 0.22f, 0.23f, 0.08f, 8, 0.88f, 0.66f, 0.36f)
                m.addCylinder(MatId.CANVAS_COLOR, wx(-0.10f, 0.82f), yTop + 0.07f, wz(-0.10f, 0.82f), 0.18f, 0.18f, 0.03f, 8, 0.78f, 0.18f, 0.24f)
                m.addSphere(MatId.CANVAS_COLOR, wx(1.32f, 1.32f), y0 + 0.34f, wz(1.32f, 1.32f), 0.32f, 0.42f, 0.28f, 4, 7, 0.94f, 0.90f, 0.80f)
            }
            StallTheme.CHEESE -> {
                // Stacked wax-coated golden Gouda & crimson-rind Edam cheese wheels + ceramic milk churns!
                val wheels = arrayOf(
                    floatArrayOf(-1.15f, 0.56f, 0.30f, 0.18f, 0.96f, 0.78f, 0.22f),
                    floatArrayOf(-1.15f, 0.56f, 0.26f, 0.16f, 0.98f, 0.84f, 0.28f),
                    floatArrayOf(-0.42f, 0.62f, 0.28f, 0.17f, 0.88f, 0.26f, 0.18f), // red-wax Edam
                    floatArrayOf(0.32f, 0.56f, 0.32f, 0.19f, 0.95f, 0.76f, 0.20f)
                )
                m.addCylinder(MatId.CANVAS_COLOR, wx(wheels[0][0], wheels[0][1]), yTop, wz(wheels[0][0], wheels[0][1]), wheels[0][2], wheels[0][2], wheels[0][3], 10, wheels[0][4], wheels[0][5], wheels[0][6])
                m.addCylinder(MatId.CANVAS_COLOR, wx(wheels[1][0], wheels[1][1]), yTop + 0.18f, wz(wheels[1][0], wheels[1][1]), wheels[1][2], wheels[1][2], wheels[1][3], 10, wheels[1][4], wheels[1][5], wheels[1][6])
                m.addCylinder(MatId.CANVAS_COLOR, wx(wheels[2][0], wheels[2][1]), yTop, wz(wheels[2][0], wheels[2][1]), wheels[2][2], wheels[2][2], wheels[2][3], 10, wheels[2][4], wheels[2][5], wheels[2][6])
                m.addCylinder(MatId.CANVAS_COLOR, wx(wheels[3][0], wheels[3][1]), yTop, wz(wheels[3][0], wheels[3][1]), wheels[3][2], wheels[3][2], wheels[3][3], 10, wheels[3][4], wheels[3][5], wheels[3][6])
                // Gleaming metal milk churns on right end
                for (mi in 0 until 2) {
                    val mu = 1.05f + mi * 0.42f
                    m.addCylinder(MatId.CANVAS_COLOR, wx(mu, 0.52f), yTop, wz(mu, 0.52f), 0.16f, 0.14f, 0.42f, 8, 0.78f, 0.82f, 0.86f)
                    m.addCylinder(MatId.CANVAS_COLOR, wx(mu, 0.52f), yTop + 0.42f, wz(mu, 0.52f), 0.14f, 0.09f, 0.12f, 8, 0.82f, 0.86f, 0.90f)
                }
            }
            StallTheme.FISH -> {
                // Crushed-ice wooden trough packed with gleaming silver-blue mackerel & coral salmon + oak fish barrel!
                localBox(MatId.TIMBER_BARN, -1.50f, yTop, 0.22f, 1.50f, yTop + 0.16f, 0.94f, 0.86f, 0.78f, 0.68f)
                localBox(MatId.CANVAS_COLOR, -1.42f, yTop + 0.14f, 0.28f, 1.42f, yTop + 0.20f, 0.88f, 0.86f, 0.94f, 0.98f)
                for (fi in 0 until 7) {
                    val fu = -1.18f + fi * 0.39f
                    val isSalmon = (fi % 3 == 1)
                    m.addBeam(
                        MatId.CANVAS_COLOR,
                        wx(fu, 0.34f), yTop + 0.25f, wz(fu, 0.34f),
                        wx(fu + 0.06f, 0.82f), yTop + 0.24f, wz(fu + 0.06f, 0.82f),
                        0.065f, 0.032f, 6,
                        if (isSalmon) 0.88f else 0.58f, if (isSalmon) 0.52f else 0.70f, if (isSalmon) 0.46f else 0.84f,
                        capEnds = true
                    )
                }
                m.addBarrel(wx(-1.35f, 1.38f), y0, wz(-1.35f, 1.38f), 0.30f, 0.76f)
            }
            StallTheme.TEXTILES -> {
                // Stacked rolled bolts of vibrant crimson, sapphire, emerald, saffron & ivory silk!
                val boltCols = arrayOf(
                    floatArrayOf(0.84f, 0.16f, 0.24f),
                    floatArrayOf(0.16f, 0.38f, 0.78f),
                    floatArrayOf(0.16f, 0.62f, 0.36f),
                    floatArrayOf(0.95f, 0.74f, 0.18f),
                    floatArrayOf(0.62f, 0.24f, 0.68f)
                )
                for (bi in boltCols.indices) {
                    val bu = -1.24f + bi * 0.62f
                    val bc = boltCols[bi]
                    // Upright tall silk bolt
                    m.addCylinder(MatId.CANVAS_COLOR, wx(bu, 0.52f), yTop, wz(bu, 0.52f), 0.14f, 0.14f, 0.74f, 8, bc[0], bc[1], bc[2])
                    // Horizontal folded fabric bolt in front
                    m.addBeam(MatId.CANVAS_COLOR, wx(bu - 0.22f, 0.84f), yTop + 0.11f, wz(bu - 0.22f, 0.84f), wx(bu + 0.22f, 0.84f), yTop + 0.11f, wz(bu + 0.22f, 0.84f), 0.10f, 0.10f, 7, bc[0] * 0.94f, bc[1] * 0.94f, bc[2] * 0.94f, capEnds = true)
                }
            }
            StallTheme.FLORIST -> {
                // Overflowing terracotta flower pots & buckets of roses, sunflowers, lavender & white lilies!
                val flCols = arrayOf(
                    floatArrayOf(0.92f, 0.16f, 0.24f), // crimson roses
                    floatArrayOf(0.98f, 0.80f, 0.14f), // golden sunflowers
                    floatArrayOf(0.62f, 0.36f, 0.86f), // lavender
                    floatArrayOf(0.98f, 0.96f, 0.92f), // white lilies
                    floatArrayOf(0.96f, 0.48f, 0.64f)  // pink peonies
                )
                for (i in flCols.indices) {
                    val fu = -1.28f + i * 0.64f
                    val fc = flCols[i]
                    m.addCylinder(MatId.ROOF_TERRACOTTA, wx(fu, 0.56f), yTop, wz(fu, 0.56f), 0.16f, 0.22f, 0.30f, 7, 0.90f, 0.58f, 0.38f)
                    m.addSphere(MatId.TREE_LEAVES, wx(fu, 0.56f), yTop + 0.38f, wz(fu, 0.56f), 0.26f, 0.20f, 0.26f, 3, 6, 0.32f, 0.72f, 0.30f)
                    m.addSphere(MatId.CANVAS_COLOR, wx(fu, 0.56f), yTop + 0.52f, wz(fu, 0.56f), 0.22f, 0.18f, 0.22f, 3, 6, fc[0], fc[1], fc[2])
                }
                // Extra flower buckets standing on the cobblestone front edge!
                for (bi in floatArrayOf(-1.18f, 1.18f)) {
                    m.addCylinder(MatId.TIMBER_BARN, wx(bi, 1.32f), y0, wz(bi, 1.32f), 0.22f, 0.28f, 0.44f, 7, 0.84f, 0.72f, 0.56f)
                    m.addSphere(MatId.CANVAS_COLOR, wx(bi, 1.32f), y0 + 0.58f, wz(bi, 1.32f), 0.30f, 0.26f, 0.30f, 4, 6, if (bi < 0f) 0.98f else 0.94f, if (bi < 0f) 0.78f else 0.20f, if (bi < 0f) 0.16f else 0.28f)
                }
            }
            StallTheme.SPICES -> {
                // Open burlap sacks mounded with vivid saffron, crimson paprika, turmeric gold, cinnamon & coffee beans!
                val spiceCols = arrayOf(
                    floatArrayOf(0.98f, 0.76f, 0.12f), // saffron
                    floatArrayOf(0.86f, 0.22f, 0.14f), // paprika
                    floatArrayOf(0.92f, 0.52f, 0.14f), // turmeric
                    floatArrayOf(0.42f, 0.26f, 0.16f), // roasted coffee
                    floatArrayOf(0.32f, 0.58f, 0.24f)  // green cardamom
                )
                for (i in spiceCols.indices) {
                    val su = -1.26f + i * 0.63f
                    val sc = spiceCols[i]
                    m.addCylinder(MatId.CANVAS_COLOR, wx(su, 0.58f), yTop, wz(su, 0.58f), 0.24f, 0.26f, 0.28f, 8, 0.82f, 0.72f, 0.54f)
                    m.addCylinder(MatId.CANVAS_COLOR, wx(su, 0.58f), yTop + 0.26f, wz(su, 0.58f), 0.23f, 0.04f, 0.24f, 8, sc[0], sc[1], sc[2])
                }
                // Hanging gilded brass balance scale from front awning lintel!
                m.addBeam(MatId.CANVAS_COLOR, wx(0f, 0.92f), y0 + 2.38f, wz(0f, 0.92f), wx(0f, 0.92f), y0 + 1.88f, wz(0f, 0.92f), 0.02f, 0.02f, 4, 0.96f, 0.80f, 0.28f, CustomWorldMat.PALACE_GOLD)
                m.addBeam(MatId.CANVAS_COLOR, wx(-0.34f, 0.92f), y0 + 1.88f, wz(-0.34f, 0.92f), wx(0.34f, 0.92f), y0 + 1.88f, wz(0.34f, 0.92f), 0.022f, 0.022f, 4, 0.96f, 0.80f, 0.28f, CustomWorldMat.PALACE_GOLD)
                m.addCylinder(MatId.CANVAS_COLOR, wx(-0.32f, 0.92f), y0 + 1.56f, wz(-0.32f, 0.92f), 0.14f, 0.16f, 0.05f, 7, 0.96f, 0.80f, 0.28f, CustomWorldMat.PALACE_GOLD)
                m.addCylinder(MatId.CANVAS_COLOR, wx(0.32f, 0.92f), y0 + 1.56f, wz(0.32f, 0.92f), 0.14f, 0.16f, 0.05f, 7, 0.96f, 0.80f, 0.28f, CustomWorldMat.PALACE_GOLD)
            }
            StallTheme.POTTERY -> {
                // Glazed cobalt amphorae, warm terracotta pitchers & ceramic bowls!
                val potCols = arrayOf(
                    floatArrayOf(0.86f, 0.46f, 0.28f),
                    floatArrayOf(0.22f, 0.46f, 0.80f),
                    floatArrayOf(0.92f, 0.86f, 0.72f),
                    floatArrayOf(0.24f, 0.62f, 0.56f),
                    floatArrayOf(0.84f, 0.42f, 0.26f)
                )
                for (i in potCols.indices) {
                    val pu = -1.26f + i * 0.63f
                    val pc = potCols[i]
                    m.addCylinder(MatId.CANVAS_COLOR, wx(pu, 0.56f), yTop, wz(pu, 0.56f), 0.14f, 0.22f, 0.26f, 8, pc[0], pc[1], pc[2], capTop = false)
                    m.addCylinder(MatId.CANVAS_COLOR, wx(pu, 0.56f), yTop + 0.26f, wz(pu, 0.56f), 0.22f, 0.10f, 0.22f, 8, pc[0] * 1.04f, pc[1] * 1.04f, pc[2] * 1.04f, capTop = false)
                    m.addCylinder(MatId.CANVAS_COLOR, wx(pu, 0.56f), yTop + 0.48f, wz(pu, 0.56f), 0.10f, 0.14f, 0.12f, 8, pc[0], pc[1], pc[2], capTop = true)
                }
                // Tall terracotta amphora on cobblestones
                m.addCylinder(MatId.ROOF_TERRACOTTA, wx(1.26f, 1.32f), y0, wz(1.26f, 1.32f), 0.20f, 0.30f, 0.48f, 8, 0.88f, 0.50f, 0.32f, capTop = false)
                m.addCylinder(MatId.ROOF_TERRACOTTA, wx(1.26f, 1.32f), y0 + 0.48f, wz(1.26f, 1.32f), 0.30f, 0.13f, 0.32f, 8, 0.90f, 0.52f, 0.34f, capTop = true)
            }
            StallTheme.BUTCHER -> {
                // Heavy oak butcher block, hanging smoked hams & sausages on iron crossbar!
                localBox(MatId.TIMBER_BARN, -1.35f, yTop, 0.30f, -0.45f, yTop + 0.22f, 0.88f, 0.96f, 0.88f, 0.76f)
                // Hanging smoked hams & sausages from top front rail
                for (hi in 0 until 5) {
                    val hu = -1.16f + hi * 0.58f
                    m.addBeam(MatId.CANVAS_COLOR, wx(hu, 0.92f), y0 + 2.38f, wz(hu, 0.92f), wx(hu, 0.92f), y0 + 2.02f, wz(hu, 0.92f), 0.018f, 0.018f, 4, 0.26f, 0.26f, 0.28f)
                    m.addSphere(MatId.CANVAS_COLOR, wx(hu, 0.92f), y0 + 1.88f, wz(hu, 0.92f), 0.14f, 0.24f, 0.12f, 4, 6, 0.68f, 0.26f, 0.20f)
                }
                // Salt-cured wooden barrel beside counter
                m.addBarrel(wx(1.36f, 1.36f), y0, wz(1.36f, 1.36f), 0.30f, 0.78f)
            }
            StallTheme.COPPERWARE -> {
                // Gleaming polished copper kettles, brass urns & glowing wrought-iron lanterns!
                for (i in 0 until 4) {
                    val cu = -1.24f + i * 0.82f
                    val isBrass = (i % 2 == 1)
                    val cr = if (isBrass) 0.96f else 0.88f
                    val cg = if (isBrass) 0.80f else 0.48f
                    val cb = if (isBrass) 0.28f else 0.26f
                    val cust = if (isBrass) CustomWorldMat.PALACE_GOLD else CustomWorldMat.NONE
                    m.addSphere(MatId.CANVAS_COLOR, wx(cu, 0.56f), yTop + 0.22f, wz(cu, 0.56f), 0.24f, 0.21f, 0.24f, 4, 7, cr, cg, cb, cust)
                    m.addCylinder(MatId.CANVAS_COLOR, wx(cu, 0.56f), yTop + 0.38f, wz(cu, 0.56f), 0.14f, 0.16f, 0.12f, 7, cr, cg, cb, cust)
                }
                // Hanging glowing brass lantern under stall awning
                m.addCylinder(MatId.CANVAS_COLOR, wx(0f, 0.92f), y0 + 1.82f, wz(0f, 0.92f), 0.12f, 0.16f, 0.30f, 6, 1.00f, 0.88f, 0.46f)
                m.addCylinder(MatId.CANVAS_COLOR, wx(0f, 0.92f), y0 + 2.12f, wz(0f, 0.92f), 0.18f, 0.04f, 0.14f, 6, 0.24f, 0.24f, 0.28f)
            }
        }
    }

    private fun buildMarketPropsAndAtmosphere(m: MarketMeshBuilder) {
        // 1. West Market Entrance Gate Archway at lx = -20.3, lz = 0.0 welcoming travelers from West Promenade!
        val gx = -20.3f
        val gy0 = m.gy(gx, 0f)
        for (sign in floatArrayOf(-1f, 1f)) {
            val pz = sign * 2.85f
            m.addBox(MatId.STONE_LIGHT, gx - 0.52f, gy0 - 0.15f, pz - 0.52f, gx + 0.52f, gy0 + 0.52f, pz + 0.52f, 0.92f, 0.90f, 0.84f, 0.4f, CustomWorldMat.PALACE_LIMESTONE)
            m.addBox(MatId.STONE_LIGHT, gx - 0.42f, gy0 + 0.52f, pz - 0.42f, gx + 0.42f, gy0 + 3.65f, pz + 0.42f, 0.96f, 0.94f, 0.88f, 0.4f, CustomWorldMat.PALACE_LIMESTONE)
            m.addBox(MatId.STONE_LIGHT, gx - 0.55f, gy0 + 3.65f, pz - 0.55f, gx + 0.55f, gy0 + 3.92f, pz + 0.55f, 0.99f, 0.96f, 0.90f, 0.4f, CustomWorldMat.PALACE_LIMESTONE)
            // Pier top glowing lantern
            m.addCylinder(MatId.CANVAS_COLOR, gx, gy0 + 3.92f, pz, 0.16f, 0.20f, 0.38f, 6, 1.00f, 0.88f, 0.46f)
            m.addCylinder(MatId.CANVAS_COLOR, gx, gy0 + 4.30f, pz, 0.24f, 0.04f, 0.22f, 6, 0.18f, 0.20f, 0.24f)
        }
        // Wrought-iron ornate arched market sign spanning between West Gate piers
        val archSegs = 10
        for (i in 0 until archSegs) {
            val a0 = PI.toFloat() * i / archSegs
            val a1 = PI.toFloat() * (i + 1) / archSegs
            val z0 = -cos(a0) * 2.85f; val yA0 = gy0 + 3.80f + sin(a0) * 1.45f
            val z1 = -cos(a1) * 2.85f; val yA1 = gy0 + 3.80f + sin(a1) * 1.45f
            m.addBeam(MatId.CANVAS_COLOR, gx, yA0, z0, gx, yA1, z1, 0.085f, 0.085f, 6, 0.18f, 0.20f, 0.24f)
            m.addBeam(MatId.CANVAS_COLOR, gx, yA0 + 0.34f, z0, gx, yA1 + 0.34f, z1, 0.055f, 0.055f, 5, 0.18f, 0.20f, 0.24f)
        }
        // Gilded Market Crest Medallion at crown of West Gate Arch!
        m.addSphere(MatId.CANVAS_COLOR, gx, gy0 + 5.42f, 0f, 0.14f, 0.48f, 0.68f, 4, 8, 0.98f, 0.82f, 0.28f, CustomWorldMat.PALACE_GOLD)

        // 2. 4-Wheeled Wooden Merchant Trade Wagon parked in the East Unloading Bay (lx = +14.8, lz = +1.7)
        val wx = 14.8f; val wz = 1.7f
        val wy0 = m.gy(wx, wz) + 0.05f
        m.addShadowBlob(wx, wz, 2.25f, 1.35f)
        // 4 spoked wheels (wagon oriented along Z-axis facing north/south, wheels on left/right X)
        m.addSpokedWheel(wx - 0.96f, wy0 + 0.62f, wz - 1.15f, 0.62f, 0.11f, 8)
        m.addSpokedWheel(wx + 0.96f, wy0 + 0.62f, wz - 1.15f, 0.62f, 0.11f, 8)
        m.addSpokedWheel(wx - 0.96f, wy0 + 0.54f, wz + 1.15f, 0.54f, 0.10f, 8)
        m.addSpokedWheel(wx + 0.96f, wy0 + 0.54f, wz + 1.15f, 0.54f, 0.10f, 8)
        // Axles & oak flatbed chassis
        m.addBeam(MatId.TIMBER_DARK, wx - 1.05f, wy0 + 0.62f, wz - 1.15f, wx + 1.05f, wy0 + 0.62f, wz - 1.15f, 0.075f, 0.075f, 6, 0.84f, 0.74f, 0.62f)
        m.addBeam(MatId.TIMBER_DARK, wx - 1.05f, wy0 + 0.54f, wz + 1.15f, wx + 1.05f, wy0 + 0.54f, wz + 1.15f, 0.070f, 0.070f, 6, 0.84f, 0.74f, 0.62f)
        m.addBox(MatId.TIMBER_BARN, wx - 0.86f, wy0 + 0.72f, wz - 1.65f, wx + 0.86f, wy0 + 0.86f, wz + 1.65f, 0.92f, 0.80f, 0.64f)
        // Slatted wooden side rails
        m.addBox(MatId.TIMBER_BARN, wx - 0.88f, wy0 + 0.86f, wz - 1.65f, wx - 0.80f, wy0 + 1.52f, wz + 1.65f, 0.88f, 0.76f, 0.60f)
        m.addBox(MatId.TIMBER_BARN, wx + 0.80f, wy0 + 0.86f, wz - 1.65f, wx + 0.88f, wy0 + 1.52f, wz + 1.65f, 0.88f, 0.76f, 0.60f)
        m.addBox(MatId.TIMBER_BARN, wx - 0.86f, wy0 + 0.86f, wz - 1.65f, wx + 0.86f, wy0 + 1.52f, wz - 1.57f, 0.86f, 0.74f, 0.58f)
        // Cargo piled in the wagon: wine barrels, grain sacks & wooden crates!
        m.addBarrel(wx - 0.36f, wy0 + 0.86f, wz - 0.92f, 0.32f, 0.82f)
        m.addBarrel(wx + 0.36f, wy0 + 0.86f, wz - 0.92f, 0.32f, 0.82f)
        m.addBox(MatId.TIMBER_BARN, wx - 0.62f, wy0 + 0.86f, wz - 0.25f, wx + 0.14f, wy0 + 1.62f, wz + 0.55f, 0.96f, 0.86f, 0.70f)
        m.addSphere(MatId.CANVAS_COLOR, wx + 0.38f, wy0 + 1.18f, wz + 0.42f, 0.34f, 0.38f, 0.42f, 4, 7, 0.86f, 0.78f, 0.60f)
        m.addSphere(MatId.CANVAS_COLOR, wx - 0.25f, wy0 + 1.18f, wz + 1.05f, 0.38f, 0.32f, 0.36f, 4, 7, 0.84f, 0.76f, 0.58f)
        // Resting front wagon shafts
        m.addBeam(MatId.TIMBER_DARK, wx - 0.52f, wy0 + 0.76f, wz + 1.65f, wx - 0.46f, wy0 + 0.14f, wz + 3.05f, 0.055f, 0.045f, 5, 0.86f, 0.76f, 0.64f)
        m.addBeam(MatId.TIMBER_DARK, wx + 0.52f, wy0 + 0.76f, wz + 1.65f, wx + 0.46f, wy0 + 0.14f, wz + 3.05f, 0.055f, 0.045f, 5, 0.86f, 0.76f, 0.64f)

        // 3. Guild Master Weighing Scale Post & Notice Board at (lx = -8.2, lz = +1.7)
        val sx = -8.2f; val sz = 1.7f
        val sy0 = m.gy(sx, sz) + 0.05f
        m.addCylinder(MatId.STONE_LIGHT, sx, sy0 - 0.06f, sz, 0.42f, 0.34f, 0.36f, 8, 0.92f, 0.90f, 0.84f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.TIMBER_DARK, sx - 0.12f, sy0 + 0.30f, sz - 0.12f, sx + 0.12f, sy0 + 3.05f, sz + 0.12f, 0.86f, 0.76f, 0.64f)
        // Notice board with parchment flyers
        m.addBox(MatId.TIMBER_BARN, sx - 0.06f, sy0 + 1.20f, sz - 0.62f, sx + 0.08f, sy0 + 2.15f, sz + 0.62f, 0.88f, 0.76f, 0.60f)
        m.addBox(MatId.CANVAS_COLOR, sx + 0.08f, sy0 + 1.38f, sz - 0.48f, sx + 0.11f, sy0 + 1.98f, sz - 0.06f, 0.97f, 0.93f, 0.82f)
        m.addBox(MatId.CANVAS_COLOR, sx + 0.08f, sy0 + 1.46f, sz + 0.06f, sx + 0.11f, sy0 + 2.02f, sz + 0.46f, 0.96f, 0.90f, 0.78f)
        // Overhead projecting guild brass weighing arm & double pans
        m.addBeam(MatId.CANVAS_COLOR, sx, sy0 + 2.95f, sz, sx + 0.85f, sy0 + 2.95f, sz, 0.045f, 0.035f, 5, 0.22f, 0.24f, 0.28f)
        m.addBeam(MatId.CANVAS_COLOR, sx + 0.78f, sy0 + 2.95f, sz - 0.42f, sx + 0.78f, sy0 + 2.95f, sz + 0.42f, 0.025f, 0.025f, 4, 0.96f, 0.80f, 0.28f, CustomWorldMat.PALACE_GOLD)
        m.addCylinder(MatId.CANVAS_COLOR, sx + 0.78f, sy0 + 2.48f, sz - 0.42f, 0.18f, 0.20f, 0.06f, 8, 0.96f, 0.80f, 0.28f, CustomWorldMat.PALACE_GOLD)
        m.addCylinder(MatId.CANVAS_COLOR, sx + 0.78f, sy0 + 2.48f, sz + 0.42f, 0.18f, 0.20f, 0.06f, 8, 0.96f, 0.80f, 0.28f, CustomWorldMat.PALACE_GOLD)

        // 4. 8 Wrought-Iron Old World Street Lanterns illuminating the plaza & avenues
        val lanterns = arrayOf(
            floatArrayOf(-7.6f, -5.8f), floatArrayOf(7.6f, -5.8f),
            floatArrayOf(-7.6f, 8.2f), floatArrayOf(7.6f, 8.2f),
            floatArrayOf(-2.8f, 15.6f), floatArrayOf(2.8f, 15.6f),
            floatArrayOf(-16.8f, -3.4f), floatArrayOf(-16.8f, 3.4f)
        )
        for (lp in lanterns) {
            m.addLanternPost(lp[0], lp[1], 3.55f)
        }

        // 5. Festive Overhead Pennant Bunting Garlands crisscrossing the sunny market plaza!
        fun lampTopY(lx: Float, lz: Float): Float = m.gy(lx, lz) + 3.45f
        m.addPennantGarland(-7.6f, lampTopY(-7.6f, -5.8f), -5.8f, 7.6f, lampTopY(7.6f, -5.8f), -5.8f, 0.82f, 13)
        m.addPennantGarland(-7.6f, lampTopY(-7.6f, 8.2f), 8.2f, 7.6f, lampTopY(7.6f, 8.2f), 8.2f, 0.82f, 13)
        m.addPennantGarland(-7.6f, lampTopY(-7.6f, -5.8f), -5.8f, -7.6f, lampTopY(-7.6f, 8.2f), 8.2f, 0.78f, 12)
        m.addPennantGarland(7.6f, lampTopY(7.6f, -5.8f), -5.8f, 7.6f, lampTopY(7.6f, 8.2f), 8.2f, 0.78f, 12)
        // Cross-diagonals connecting West & East stall rows to the lantern posts
        m.addPennantGarland(-12.2f, m.gy(-12.2f, -6.8f) + 2.55f, -6.8f, -7.6f, lampTopY(-7.6f, -5.8f), -5.8f, 0.42f, 6)
        m.addPennantGarland(12.2f, m.gy(12.2f, -6.8f) + 2.55f, -6.8f, 7.6f, lampTopY(7.6f, -5.8f), -5.8f, 0.42f, 6)
        m.addPennantGarland(-12.2f, m.gy(-12.2f, 10.0f) + 2.55f, 10.0f, -7.6f, lampTopY(-7.6f, 8.2f), 8.2f, 0.42f, 6)
        m.addPennantGarland(12.2f, m.gy(12.2f, 10.0f) + 2.55f, 10.0f, 7.6f, lampTopY(7.6f, 8.2f), 8.2f, 0.42f, 6)

        // 6. 6 Lush Perimeter Shade Oaks in stone tree-wells framing the corners of the Grand Marketplace!
        m.addShadeOak(-18.2f, -13.6f, 1.05f)
        m.addShadeOak(18.2f, -13.6f, 1.08f)
        m.addShadeOak(-18.2f, 14.0f, 1.02f)
        m.addShadeOak(18.2f, 14.0f, 1.05f)
        m.addShadeOak(-12.4f, -14.2f, 0.86f)
        m.addShadeOak(12.4f, -14.2f, 0.88f)
    }

    // =========================================================================
    // LIVING BUSTLING MARKET CROWD: Photorealistic 1.72m Human Citizens & Merchants
    // Bones encoded via UV.y = v + bone * 10f:
    //   Bone 0 = Left (x>0) & Right (x<0) articulated legs & leather boots
    //   Bone 1 = Tailored Old World torso, sash/apron, neck, sculpted head, face, eyes & beret/hair
    //   Bone 2 = Left shoulder-anchored arm & sculpted hand
    //   Bone 3 = Right shoulder-anchored arm & sculpted hand (welcoming gesture / walking swing)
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
            // Each ring: [cx, cy, cz, rx, rz]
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
        val linenR = 0.95f; val linenG = 0.92f; val linenB = 0.85f
        val hairR = 0.26f; val hairG = 0.17f; val hairB = 0.11f

        // --- BONE 0: Left (x = +0.105) & Right (x = -0.105) Articulated Legs & Leather Boots ---
        for (side in floatArrayOf(1f, -1f)) {
            val lx = side * 0.105f
            // Sculpted leather shoe/boot foot extending forward along +Z
            body.sphere(lx, 0.045f, 0.045f, 0.058f, 0.046f, 0.115f, 4, 7, 0, bootR, bootG, bootB)
            // Boot ankle & lower shin
            body.loft(
                arrayOf(
                    floatArrayOf(lx, 0.05f, 0.00f, 0.056f, 0.062f),
                    floatArrayOf(lx, 0.24f, -0.005f, 0.062f, 0.068f),
                    floatArrayOf(lx, 0.36f, -0.008f, 0.068f, 0.072f)
                ),
                8, 0, bootR * 1.08f, bootG * 1.08f, bootB * 1.08f
            )
            // Tailored wool breeches/trousers from knee to hip (y = 0.34..0.88)
            body.loft(
                arrayOf(
                    floatArrayOf(lx, 0.34f, -0.005f, 0.072f, 0.076f),
                    floatArrayOf(lx, 0.50f, 0.006f, 0.076f, 0.080f),
                    floatArrayOf(lx, 0.72f, 0.002f, 0.092f, 0.095f),
                    floatArrayOf(lx * 0.82f, 0.89f, 0.00f, 0.095f, 0.096f)
                ),
                9, 0, trouserR, trouserG, trouserB
            )
        }

        // --- BONE 1: Tailored Old World Doublet/Coat (coatVerts tinted per citizen!), Apron/Linen Collar & Photorealistic Head ---
        // Coat skirt flaring gently over upper thighs + fitted waist + broad sculpted chest & shoulders
        coat.loft(
            arrayOf(
                floatArrayOf(0f, 0.68f, 0f, 0.215f, 0.155f),
                floatArrayOf(0f, 0.86f, 0f, 0.175f, 0.130f),
                floatArrayOf(0f, 0.98f, 0.004f, 0.165f, 0.125f),
                floatArrayOf(0f, 1.18f, 0.012f, 0.205f, 0.145f),
                floatArrayOf(0f, 1.36f, 0.008f, 0.228f, 0.138f),
                floatArrayOf(0f, 1.43f, 0.002f, 0.150f, 0.110f)
            ),
            12, 1, 0.94f, 0.94f, 0.94f
        )
        // Crisp cream-linen merchant apron / shirtfront & ruffled collar
        body.loft(
            arrayOf(
                floatArrayOf(0f, 0.64f, 0.098f, 0.125f, 0.048f),
                floatArrayOf(0f, 0.86f, 0.105f, 0.118f, 0.042f),
                floatArrayOf(0f, 0.96f, 0.102f, 0.110f, 0.038f)
            ),
            8, 1, linenR, linenG, linenB
        )
        // Leather waist belt + gleaming brass buckle
        body.loft(
            arrayOf(
                floatArrayOf(0f, 0.93f, 0f, 0.176f, 0.136f),
                floatArrayOf(0f, 0.99f, 0f, 0.176f, 0.136f)
            ),
            12, 1, 0.24f, 0.16f, 0.11f
        )
        metal.sphere(0f, 0.96f, 0.138f, 0.042f, 0.036f, 0.018f, 3, 6, 1, 0.96f, 0.80f, 0.28f)
        // Cream linen neck collar
        body.loft(
            arrayOf(
                floatArrayOf(0f, 1.40f, 0.006f, 0.098f, 0.092f),
                floatArrayOf(0f, 1.45f, 0.006f, 0.088f, 0.084f)
            ),
            10, 1, linenR, linenG, linenB
        )
        // Anatomical neck
        body.loft(
            arrayOf(
                floatArrayOf(0f, 1.43f, 0.006f, 0.056f, 0.058f),
                floatArrayOf(0f, 1.51f, 0.008f, 0.052f, 0.054f)
            ),
            9, 1, skinR * 0.95f, skinG * 0.94f, skinB * 0.93f
        )
        // Sculpted human head (cranium, cheeks, jawline, chin, nose, ears, glossy eyes, eyebrows & hair)
        body.sphere(0f, 1.605f, 0.010f, 0.094f, 0.114f, 0.104f, 7, 11, 1, skinR, skinG, skinB)
        // Sculpted chin & nose bridge
        body.sphere(0f, 1.522f, 0.072f, 0.036f, 0.030f, 0.034f, 3, 6, 1, skinR * 0.98f, skinG * 0.96f, skinB * 0.95f)
        body.sphere(0f, 1.592f, 0.114f, 0.018f, 0.028f, 0.022f, 3, 6, 1, skinR * 1.02f, skinG * 0.97f, skinB * 0.95f)
        // Ears
        body.sphere(0.095f, 1.595f, 0.002f, 0.016f, 0.028f, 0.020f, 3, 5, 1, skinR * 0.94f, skinG * 0.90f, skinB * 0.88f)
        body.sphere(-0.095f, 1.595f, 0.002f, 0.016f, 0.028f, 0.020f, 3, 5, 1, skinR * 0.94f, skinG * 0.90f, skinB * 0.88f)
        // Glossy eyes & eyebrows
        for (es in floatArrayOf(1f, -1f)) {
            body.sphere(es * 0.036f, 1.615f, 0.094f, 0.016f, 0.012f, 0.010f, 3, 6, 1, 0.96f, 0.96f, 0.95f)
            metal.sphere(es * 0.036f, 1.615f, 0.101f, 0.009f, 0.009f, 0.007f, 3, 5, 1, 0.12f, 0.10f, 0.10f)
            body.sphere(es * 0.037f, 1.636f, 0.096f, 0.024f, 0.007f, 0.009f, 2, 5, 1, hairR, hairG, hairB)
        }
        // Subtle warm lips
        body.sphere(0f, 1.552f, 0.098f, 0.024f, 0.009f, 0.010f, 2, 5, 1, 0.78f, 0.44f, 0.40f)
        // Sculpted European hair cap + Old World flat wool merchant beret (tinted in coatVerts!)
        body.sphere(0f, 1.635f, -0.012f, 0.102f, 0.096f, 0.108f, 5, 9, 1, hairR, hairG, hairB)
        coat.loft(
            arrayOf(
                floatArrayOf(0f, 1.665f, 0.002f, 0.104f, 0.108f),
                floatArrayOf(0f, 1.712f, 0.000f, 0.132f, 0.134f),
                floatArrayOf(0f, 1.752f, -0.004f, 0.092f, 0.096f)
            ),
            10, 1, 0.86f, 0.86f, 0.86f
        )

        // --- BONE 2 (Left Arm, x = +0.225) & BONE 3 (Right Arm, x = -0.225) ---
        for (idx in 0 until 2) {
            val isLeft = (idx == 0)
            val bone = if (isLeft) 2 else 3
            val ax = if (isLeft) 0.222f else -0.222f
            // Shoulder deltoid & tailored coat sleeve down to wrist
            coat.sphere(ax, 1.355f, 0.004f, 0.068f, 0.068f, 0.068f, 4, 7, bone, 0.94f, 0.94f, 0.94f)
            coat.loft(
                arrayOf(
                    floatArrayOf(ax, 1.35f, 0.004f, 0.062f, 0.064f),
                    floatArrayOf(ax * 1.06f, 1.14f, 0.012f, 0.055f, 0.056f),
                    floatArrayOf(ax * 1.09f, 0.96f, 0.032f, 0.048f, 0.050f)
                ),
                8, bone, 0.92f, 0.92f, 0.92f
            )
            // Linen cuff & sculpted human hand
            body.loft(
                arrayOf(
                    floatArrayOf(ax * 1.09f, 0.96f, 0.032f, 0.052f, 0.054f),
                    floatArrayOf(ax * 1.10f, 0.91f, 0.038f, 0.048f, 0.050f)
                ),
                7, bone, linenR, linenG, linenB
            )
            body.sphere(ax * 1.10f, 0.855f, 0.048f, 0.036f, 0.056f, 0.044f, 4, 6, bone, skinR, skinG, skinB)
        }

        return MarketCitizenUnitMesh(
            bodyVerts = body.toArray(),
            coatVerts = coat.toArray(),
            metalVerts = metal.toArray()
        )
    }

    /**
     * 14 Lively Market Citizens:
     * - 8 Merchants standing cleanly behind/beside stalls 1–8 welcoming shoppers
     * - 6 Strolling Shoppers walking continuous cobblestone loops around the fountain & pausing at stalls
     */
    fun buildMarketCitizenActors(): List<MarketCitizenActor> = listOf(
        // 8 Stall Merchants (facing out toward customers!)
        MarketCitizenActor(MarketCitizenRole.MERCHANT, -14.1f, -6.8f, (PI * 0.5).toFloat(), 0.78f, 0.22f, 0.22f, 0.4f, 0, 0f),
        MarketCitizenActor(MarketCitizenRole.MERCHANT, -14.1f, -2.0f, (PI * 0.5).toFloat(), 0.88f, 0.70f, 0.30f, 1.5f, 0, 0f),
        MarketCitizenActor(MarketCitizenRole.MERCHANT, -14.1f, 5.2f, (PI * 0.5).toFloat(), 0.22f, 0.54f, 0.34f, 2.7f, 0, 0f),
        MarketCitizenActor(MarketCitizenRole.MERCHANT, -14.1f, 10.0f, (PI * 0.5).toFloat(), 0.22f, 0.42f, 0.72f, 3.8f, 0, 0f),
        MarketCitizenActor(MarketCitizenRole.MERCHANT, 14.1f, -6.8f, (-PI * 0.5).toFloat(), 0.58f, 0.18f, 0.38f, 0.9f, 0, 0f),
        MarketCitizenActor(MarketCitizenRole.MERCHANT, 14.1f, -2.0f, (-PI * 0.5).toFloat(), 0.84f, 0.38f, 0.52f, 2.1f, 0, 0f),
        MarketCitizenActor(MarketCitizenRole.MERCHANT, 14.1f, 5.2f, (-PI * 0.5).toFloat(), 0.84f, 0.44f, 0.18f, 3.3f, 0, 0f),
        MarketCitizenActor(MarketCitizenRole.MERCHANT, 14.1f, 10.0f, (-PI * 0.5).toFloat(), 0.20f, 0.56f, 0.56f, 4.7f, 0, 0f),

        // 6 Strolling Shoppers walking smooth loops around the fountain and browsing the market stalls!
        MarketCitizenActor(MarketCitizenRole.SHOPPER, -9.8f, -4.0f, 0f, 0.22f, 0.36f, 0.68f, 0.0f, 0, 1.48f),
        MarketCitizenActor(MarketCitizenRole.SHOPPER, 9.8f, 4.0f, 0f, 0.76f, 0.24f, 0.26f, 1.8f, 0, 1.38f),
        MarketCitizenActor(MarketCitizenRole.SHOPPER, -4.0f, 9.5f, 0f, 0.24f, 0.52f, 0.32f, 3.5f, 0, 1.44f),
        MarketCitizenActor(MarketCitizenRole.SHOPPER, 5.0f, -6.0f, 0f, 0.78f, 0.58f, 0.20f, 0.7f, 1, 1.36f),
        MarketCitizenActor(MarketCitizenRole.SHOPPER, -6.0f, 7.0f, 0f, 0.48f, 0.26f, 0.56f, 2.6f, 1, 1.42f),
        MarketCitizenActor(MarketCitizenRole.SHOPPER, 0.0f, -5.0f, 0f, 0.28f, 0.48f, 0.54f, 4.2f, 1, 1.32f)
    )
}
