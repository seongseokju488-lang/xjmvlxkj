package com.example.anno3d

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class WorldTradingPostData(
    val matChunks: List<WorldMatChunk>,
    val shadowVerts: FloatArray
)

data class TradingPostWorkerUnitMesh(
    val bodyVerts: FloatArray,
    val coatVerts: FloatArray,
    val metalVerts: FloatArray
)

enum class TradingPostWorkerRole {
    CHIEF_FACTOR,
    CUSTOMS_CLERK,
    TRADE_PORTER
}

data class TradingPostWorkerActor(
    val role: TradingPostWorkerRole,
    val localX: Float,
    val localZ: Float,
    val faceLocalYaw: Float,
    val onPier: Boolean,
    val shirtR: Float,
    val shirtG: Float,
    val shirtB: Float,
    val phaseOffset: Float,
    val loopIndex: Int
)

/**
 * Ultra-Detailed Anno 1800 Grand Maritime Trading Post / Kontor ("아노 무역소")
 * Anchored seamlessly along the western riverbank of the southbound eastern river (river_south_sea),
 * directly alongside the Grand Riverfront Harbor ("아노 항구") and Imperial Shipyard ("아노 조선소"),
 * forming a unified 3-estate Imperial Maritime Trade Waterfront.
 *
 * Features:
 * - Cut-granite waterfront seawall, pale sandstone coping & cobblestone merchant square with iron
 *   mooring bollards, brass harbor lanterns, smooth landward approach ramp & gilded entrance piers
 * - Iconic 3-Story Anno 1800 Grand Kontor / Trading Hall ("대무역회관 본관") with rusticated stone
 *   arcade, cream & warm ochre upper stories, glowing arched windows, verdigris copper mansard roof,
 *   soaring octagonal Gilded Trade-Clock & Bell Tower, and crimson-and-gold trade guild banners
 * - North Quay Open-Air Commodity Exchange & Auction Pavilion with striped crimson-and-cream canvas
 *   canopies, brass weighing scale stand, spice sacks, silk bolts, wine barrels & timber crates
 * - South Quay Red-Brick Bonded Export Tally House with cantilevered roof hoist & stacked trade cargo
 * - 2 Heavy Timber Merchant Trading Piers on cross-braced oak pilings extending into the river,
 *   a Swiveling Timber Trade Crane hoisting a cargo sling, and a Docked Ornate Merchant Trading
 *   Schooner floating at exact waterY with gilded trim & billowing cream-and-gold striped sails
 * - 8 Animated 60fps Trading Post Crew (Chief Factor, Customs Clerks & Trade Porters)
 */
object WorldTradingPostBuilder {

    private const val VERTEX_FLOATS = 11
    private const val TWO_PI = (PI * 2.0).toFloat()
    private const val MAX_VERTS_PER_CHUNK = 24000

    private fun lin(c: Float): Float = c.coerceIn(0f, 1f).pow(2.2f)

    internal fun localToWorldX(pose: WorldGeography.RiverfrontSitePose, lx: Float, lz: Float): Float {
        val ls = WorldGeography.OUTER_LANDMARK_SCALE
        return pose.centerX + (lx * pose.toWaterX + lz * pose.alongX) * ls
    }

    internal fun localToWorldZ(pose: WorldGeography.RiverfrontSitePose, lx: Float, lz: Float): Float {
        val ls = WorldGeography.OUTER_LANDMARK_SCALE
        return pose.centerZ + (lx * pose.toWaterZ + lz * pose.alongZ) * ls
    }

    internal fun localYawToWorldYaw(pose: WorldGeography.RiverfrontSitePose, localYaw: Float): Float {
        val dirX = sin(localYaw) * pose.toWaterX + cos(localYaw) * pose.alongX
        val dirZ = sin(localYaw) * pose.toWaterZ + cos(localYaw) * pose.alongZ
        return atan2(dirX.toDouble(), dirZ.toDouble()).toFloat()
    }

    private class KontorMeshBuilder(
        private val pose: WorldGeography.RiverfrontSitePose
    ) {
        private val ls = WorldGeography.OUTER_LANDMARK_SCALE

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
                    var n = verts.size * 2
                    while (n < needV) n *= 2
                    verts = verts.copyOf(n)
                }
                val needI = idxCount + addI
                if (needI > indices.size) {
                    var n = indices.size * 2
                    while (n < needI) n *= 2
                    indices = indices.copyOf(n)
                }
            }

            fun pushV(px: Float, py: Float, pz: Float, nx: Float, ny: Float, nz: Float, u: Float, v: Float, lr: Float, lg: Float, lb: Float): Int {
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
        }

        private val buckets = LinkedHashMap<Long, Bucket>()
        private val completed = ArrayList<WorldMatChunk>()
        private var shadowVerts = FloatArray(2048)
        private var shadowSize = 0

        private fun wx(lx: Float, lz: Float): Float = pose.centerX + (lx * pose.toWaterX + lz * pose.alongX) * ls
        private fun wz(lx: Float, lz: Float): Float = pose.centerZ + (lx * pose.toWaterZ + lz * pose.alongZ) * ls

        private fun bucket(mat: MatId, custom: CustomWorldMat = CustomWorldMat.NONE): Bucket {
            val key = (mat.ordinal.toLong() shl 8) or custom.ordinal.toLong()
            val b = buckets.getOrPut(key) { Bucket(mat, custom) }
            if (b.vertCount > MAX_VERTS_PER_CHUNK) flush(b)
            return b
        }

        private fun flush(b: Bucket) {
            if (b.idxCount <= 0) return
            val cx = (b.minX + b.maxX) * 0.5f
            val cy = (b.minY + b.maxY) * 0.5f
            val cz = (b.minZ + b.maxZ) * 0.5f
            val hx = (b.maxX - b.minX) * 0.5f
            val hy = (b.maxY - b.minY) * 0.5f
            val hz = (b.maxZ - b.minZ) * 0.5f
            val rad = sqrt(hx * hx + hy * hy + hz * hz) + 1.5f
            completed.add(WorldMatChunk(b.mat, b.verts.copyOf(b.vertCount * VERTEX_FLOATS), b.indices.copyOf(b.idxCount), cx, cy, cz, rad, b.custom))
            b.vertCount = 0; b.idxCount = 0
            b.minX = Float.POSITIVE_INFINITY; b.maxX = Float.NEGATIVE_INFINITY
            b.minY = Float.POSITIVE_INFINITY; b.maxY = Float.NEGATIVE_INFINITY
            b.minZ = Float.POSITIVE_INFINITY; b.maxZ = Float.NEGATIVE_INFINITY
        }

        fun addQuad(
            mat: MatId,
            lx0: Float, y0: Float, lz0: Float,
            lx1: Float, y1: Float, lz1: Float,
            lx2: Float, y2: Float, lz2: Float,
            lx3: Float, y3: Float, lz3: Float,
            u0: Float = 0f, v0: Float = 0f, u1: Float = 1f, v1: Float = 1f,
            sr: Float = 1f, sg: Float = 1f, sb: Float = 1f,
            doubleSided: Boolean = false
        ) {
            val x0 = wx(lx0, lz0); val z0 = wz(lx0, lz0)
            val x1 = wx(lx1, lz1); val z1 = wz(lx1, lz1)
            val x2 = wx(lx2, lz2); val z2 = wz(lx2, lz2)
            val x3 = wx(lx3, lz3); val z3 = wz(lx3, lz3)
            val ux = x1 - x0; val uy = y1 - y0; val uz = z1 - z0
            val vx = x2 - x0; val vy = y2 - y0; val vz = z2 - z0
            var nx = uy * vz - uz * vy
            var ny = uz * vx - ux * vz
            var nz = ux * vy - uy * vx
            val len = max(1e-5f, sqrt(nx * nx + ny * ny + nz * nz))
            nx /= len; ny /= len; nz /= len
            val bk = bucket(mat)
            bk.ensure(if (doubleSided) 8 else 4, if (doubleSided) 12 else 6)
            val lr = lin(sr); val lg = lin(sg); val lb = lin(sb)
            val i0 = bk.pushV(x0, y0, z0, nx, ny, nz, u0, v0, lr, lg, lb)
            val i1 = bk.pushV(x1, y1, z1, nx, ny, nz, u0, v1, lr, lg, lb)
            val i2 = bk.pushV(x2, y2, z2, nx, ny, nz, u1, v1, lr, lg, lb)
            val i3 = bk.pushV(x3, y3, z3, nx, ny, nz, u1, v0, lr, lg, lb)
            bk.pushTri(i0, i1, i2); bk.pushTri(i0, i2, i3)
            if (doubleSided) {
                val j0 = bk.pushV(x0, y0, z0, -nx, -ny, -nz, u0, v0, lr * 0.92f, lg * 0.92f, lb * 0.92f)
                val j1 = bk.pushV(x1, y1, z1, -nx, -ny, -nz, u0, v1, lr * 0.92f, lg * 0.92f, lb * 0.92f)
                val j2 = bk.pushV(x2, y2, z2, -nx, -ny, -nz, u1, v1, lr * 0.92f, lg * 0.92f, lb * 0.92f)
                val j3 = bk.pushV(x3, y3, z3, -nx, -ny, -nz, u1, v0, lr * 0.92f, lg * 0.92f, lb * 0.92f)
                bk.pushTri(j0, j2, j1); bk.pushTri(j0, j3, j2)
            }
        }

        fun addTri(
            mat: MatId,
            lx0: Float, y0: Float, lz0: Float,
            lx1: Float, y1: Float, lz1: Float,
            lx2: Float, y2: Float, lz2: Float,
            sr: Float = 1f, sg: Float = 1f, sb: Float = 1f,
            doubleSided: Boolean = false
        ) {
            val x0 = wx(lx0, lz0); val z0 = wz(lx0, lz0)
            val x1 = wx(lx1, lz1); val z1 = wz(lx1, lz1)
            val x2 = wx(lx2, lz2); val z2 = wz(lx2, lz2)
            val ux = x1 - x0; val uy = y1 - y0; val uz = z1 - z0
            val vx = x2 - x0; val vy = y2 - y0; val vz = z2 - z0
            var nx = uy * vz - uz * vy
            var ny = uz * vx - ux * vz
            var nz = ux * vy - uy * vx
            val len = max(1e-5f, sqrt(nx * nx + ny * ny + nz * nz))
            nx /= len; ny /= len; nz /= len
            val bk = bucket(mat)
            bk.ensure(if (doubleSided) 6 else 3, if (doubleSided) 6 else 3)
            val lr = lin(sr); val lg = lin(sg); val lb = lin(sb)
            val i0 = bk.pushV(x0, y0, z0, nx, ny, nz, 0f, 1f, lr, lg, lb)
            val i1 = bk.pushV(x1, y1, z1, nx, ny, nz, 1f, 1f, lr, lg, lb)
            val i2 = bk.pushV(x2, y2, z2, nx, ny, nz, 0.5f, 0f, lr, lg, lb)
            bk.pushTri(i0, i1, i2)
            if (doubleSided) {
                val j0 = bk.pushV(x0, y0, z0, -nx, -ny, -nz, 0f, 1f, lr * 0.92f, lg * 0.92f, lb * 0.92f)
                val j1 = bk.pushV(x1, y1, z1, -nx, -ny, -nz, 1f, 1f, lr * 0.92f, lg * 0.92f, lb * 0.92f)
                val j2 = bk.pushV(x2, y2, z2, -nx, -ny, -nz, 0.5f, 0f, lr * 0.92f, lg * 0.92f, lb * 0.92f)
                bk.pushTri(j0, j2, j1)
            }
        }

        fun addBox(
            mat: MatId,
            lx0: Float, y0: Float, lz0: Float,
            lx1: Float, y1: Float, lz1: Float,
            sr: Float = 1f, sg: Float = 1f, sb: Float = 1f,
            uTile: Float = 0.25f
        ) {
            val dx = abs(lx1 - lx0) * uTile
            val dy = abs(y1 - y0) * uTile
            val dz = abs(lz1 - lz0) * uTile
            // +X (toward river)
            addQuad(mat, lx1, y1, lz1, lx1, y0, lz1, lx1, y0, lz0, lx1, y1, lz0, 0f, 0f, dz, dy, sr, sg, sb)
            // -X (toward land)
            addQuad(mat, lx0, y1, lz0, lx0, y0, lz0, lx0, y0, lz1, lx0, y1, lz1, 0f, 0f, dz, dy, sr * 0.91f, sg * 0.91f, sb * 0.91f)
            // +Z (downstream)
            addQuad(mat, lx0, y1, lz1, lx0, y0, lz1, lx1, y0, lz1, lx1, y1, lz1, 0f, 0f, dx, dy, sr * 0.96f, sg * 0.96f, sb * 0.96f)
            // -Z (upstream)
            addQuad(mat, lx1, y1, lz0, lx1, y0, lz0, lx0, y0, lz0, lx0, y1, lz0, 0f, 0f, dx, dy, sr * 0.89f, sg * 0.89f, sb * 0.89f)
            // +Y top
            addQuad(mat, lx0, y1, lz0, lx0, y1, lz1, lx1, y1, lz1, lx1, y1, lz0, 0f, 0f, dx, dz, minOf(1f, sr * 1.04f), minOf(1f, sg * 1.04f), minOf(1f, sb * 1.04f))
        }

        fun addCylinder(
            mat: MatId,
            lcx: Float, y0: Float, lcz: Float,
            rBot: Float, rTop: Float, h: Float,
            segs: Int = 10,
            sr: Float = 1f, sg: Float = 1f, sb: Float = 1f,
            capTop: Boolean = true
        ) {
            val y1 = y0 + h
            for (i in 0 until segs) {
                val a0 = (i.toFloat() / segs) * TWO_PI
                val a1 = ((i + 1).toFloat() / segs) * TWO_PI
                val c0 = cos(a0); val s0 = sin(a0)
                val c1 = cos(a1); val s1 = sin(a1)
                addQuad(
                    mat,
                    lcx + c0 * rTop, y1, lcz + s0 * rTop,
                    lcx + c0 * rBot, y0, lcz + s0 * rBot,
                    lcx + c1 * rBot, y0, lcz + s1 * rBot,
                    lcx + c1 * rTop, y1, lcz + s1 * rTop,
                    0f, 0f, 1f, 1f, sr, sg, sb
                )
                if (capTop && rTop > 0.01f) {
                    addTri(
                        mat,
                        lcx, y1, lcz,
                        lcx + c1 * rTop, y1, lcz + s1 * rTop,
                        lcx + c0 * rTop, y1, lcz + s0 * rTop,
                        minOf(1f, sr * 1.04f), minOf(1f, sg * 1.04f), minOf(1f, sb * 1.04f)
                    )
                }
            }
        }

        fun addHippedRoof(
            mat: MatId,
            lx0: Float, lz0: Float, lx1: Float, lz1: Float,
            yBase: Float, yTop: Float, insetX: Float, insetZ: Float,
            sr: Float, sg: Float, sb: Float
        ) {
            val ix0 = lx0 + insetX; val ix1 = lx1 - insetX
            val iz0 = lz0 + insetZ; val iz1 = lz1 - insetZ
            addQuad(mat, ix1, yTop, iz1, lx1, yBase, lz1, lx1, yBase, lz0, ix1, yTop, iz0, 0f, 0f, 3f, 2f, sr, sg, sb)
            addQuad(mat, ix0, yTop, iz0, lx0, yBase, lz0, lx0, yBase, lz1, ix0, yTop, iz1, 0f, 0f, 3f, 2f, sr * 0.90f, sg * 0.90f, sb * 0.90f)
            addQuad(mat, ix0, yTop, iz1, lx0, yBase, lz1, lx1, yBase, lz1, ix1, yTop, iz1, 0f, 0f, 2.5f, 2f, sr * 0.95f, sg * 0.95f, sb * 0.95f)
            addQuad(mat, ix1, yTop, iz0, lx1, yBase, lz0, lx0, yBase, lz0, ix0, yTop, iz0, 0f, 0f, 2.5f, 2f, sr * 0.88f, sg * 0.88f, sb * 0.88f)
            addQuad(mat, ix0, yTop, iz0, ix0, yTop, iz1, ix1, yTop, iz1, ix1, yTop, iz0, 0f, 0f, 2f, 2f, minOf(1f, sr * 1.05f), minOf(1f, sg * 1.05f), minOf(1f, sb * 1.05f))
        }

        fun addShadow(lcx: Float, y: Float, lcz: Float, hw: Float, hd: Float) {
            val x0 = wx(lcx - hw, lcz - hd); val z0 = wz(lcx - hw, lcz - hd)
            val x1 = wx(lcx + hw, lcz - hd); val z1 = wz(lcx + hw, lcz - hd)
            val x2 = wx(lcx + hw, lcz + hd); val z2 = wz(lcx + hw, lcz + hd)
            val x3 = wx(lcx - hw, lcz + hd); val z3 = wz(lcx - hw, lcz + hd)
            if (shadowSize + 30 > shadowVerts.size) shadowVerts = shadowVerts.copyOf(shadowVerts.size * 2)
            fun emit(px: Float, py: Float, pz: Float, u: Float, v: Float) {
                shadowVerts[shadowSize++] = px; shadowVerts[shadowSize++] = py; shadowVerts[shadowSize++] = pz
                shadowVerts[shadowSize++] = u; shadowVerts[shadowSize++] = v
            }
            emit(x0, y, z0, -1f, -1f); emit(x1, y, z1, 1f, -1f); emit(x2, y, z2, 1f, 1f)
            emit(x0, y, z0, -1f, -1f); emit(x2, y, z2, 1f, 1f); emit(x3, y, z3, -1f, 1f)
        }

        fun addMooringBollard(lx: Float, y: Float, lz: Float) {
            addCylinder(MatId.TIMBER_DARK, lx, y, lz, 0.36f, 0.30f, 0.92f * ls, 8, 0.22f, 0.23f, 0.26f)
            addCylinder(MatId.TIMBER_DARK, lx, y + 0.88f * ls, lz, 0.42f, 0.40f, 0.22f * ls, 8, 0.26f, 0.27f, 0.30f)
        }

        fun addLanternPost(lx: Float, y: Float, lz: Float) {
            addCylinder(MatId.TIMBER_DARK, lx, y, lz, 0.14f, 0.10f, 3.25f * ls, 6, 0.22f, 0.24f, 0.26f)
            addBox(MatId.CANVAS_COLOR, lx - 0.30f, y + 3.20f * ls, lz - 0.30f, lx + 0.30f, y + 3.88f * ls, lz + 0.30f, 0.99f, 0.88f, 0.54f)
            addCylinder(MatId.ROOF_COPPER, lx, y + 3.88f * ls, lz, 0.44f, 0.05f, 0.44f * ls, 6, 0.28f, 0.60f, 0.50f, capTop = false)
        }

        /** Heavy timber merchant trading pier extending into the river on cross-braced oak pilings. */
        fun addTimberPier(xStart: Float, xEnd: Float, zCenter: Float, halfW: Float, pierY: Float, bedY: Float) {
            val deckH = 0.48f * ls
            addBox(MatId.TIMBER_BARN, xStart, pierY - deckH, zCenter - halfW, xEnd, pierY, zCenter + halfW, 0.68f, 0.52f, 0.34f, uTile = 0.22f)
            // Side oak fender curbs
            addBox(MatId.TIMBER_DARK, xStart, pierY, zCenter - halfW, xEnd, pierY + 0.26f * ls, zCenter - halfW + 0.35f, 0.44f, 0.30f, 0.18f)
            addBox(MatId.TIMBER_DARK, xStart, pierY, zCenter + halfW - 0.35f, xEnd, pierY + 0.26f * ls, zCenter + halfW, 0.44f, 0.30f, 0.18f)
            val cols = 5
            for (i in 0 until cols) {
                val px = xStart + 1.8f + (i.toFloat() / (cols - 1)) * (xEnd - xStart - 3.6f)
                for (sz in floatArrayOf(-halfW + 0.45f, halfW - 0.45f)) {
                    addCylinder(MatId.TIMBER_DARK, px, bedY, zCenter + sz, 0.34f, 0.30f, (pierY - bedY) + 0.95f * ls, 7, 0.38f, 0.27f, 0.18f)
                }
            }
            addLanternPost(xEnd - 1.2f, pierY, zCenter - halfW + 0.65f)
            addMooringBollard(xEnd - 1.2f, pierY, zCenter + halfW - 0.65f)
        }

        /** Docked Ornate Golden-Trimmed Merchant Trading Schooner floating at exact waterY! */
        fun addMerchantTradingShip(cx: Float, cz: Float, waterY: Float) {
            val halfLen = 11.2f
            val halfBeam = 3.1f
            val deckY = waterY + 2.15f * ls
            val hullBot = waterY - 1.55f * ls
            // Curved multi-section oak hull + gilded merchant trim stripe
            val zPts = floatArrayOf(-halfLen, -halfLen * 0.68f, 0f, halfLen * 0.66f, halfLen)
            val bPts = floatArrayOf(0.28f, halfBeam * 0.90f, halfBeam, halfBeam * 0.86f, 0.24f)
            for (s in 0 until zPts.size - 1) {
                val z0 = cz + zPts[s]; val z1 = cz + zPts[s + 1]
                val w0 = bPts[s]; val w1 = bPts[s + 1]
                val wb0 = w0 * 0.62f; val wb1 = w1 * 0.62f
                // Starboard & Port hull planking
                addQuad(MatId.TIMBER_DARK, cx + w0, deckY, z0, cx + wb0, hullBot, z0, cx + wb1, hullBot, z1, cx + w1, deckY, z1, 0f, 0f, 2f, 1f, 0.46f, 0.30f, 0.18f)
                addQuad(MatId.TIMBER_DARK, cx - w1, deckY, z1, cx - wb1, hullBot, z1, cx - wb0, hullBot, z0, cx - w0, deckY, z0, 0f, 0f, 2f, 1f, 0.42f, 0.27f, 0.16f)
                // Gold merchant trim sheer band
                addQuad(MatId.CANVAS_COLOR, cx + w0 + 0.04f, deckY + 0.15f * ls, z0, cx + w0 + 0.04f, deckY - 0.28f * ls, z0, cx + w1 + 0.04f, deckY - 0.28f * ls, z1, cx + w1 + 0.04f, deckY + 0.15f * ls, z1, 0f, 0f, 1f, 1f, 0.90f, 0.72f, 0.26f)
                addQuad(MatId.CANVAS_COLOR, cx - w1 - 0.04f, deckY + 0.15f * ls, z1, cx - w1 - 0.04f, deckY - 0.28f * ls, z1, cx - w0 - 0.04f, deckY - 0.28f * ls, z0, cx - w0 - 0.04f, deckY + 0.15f * ls, z0, 0f, 0f, 1f, 1f, 0.86f, 0.68f, 0.24f)
                // Warm timber planked deck
                addQuad(MatId.TIMBER_BARN, cx - w0, deckY, z0, cx - w1, deckY, z1, cx + w1, deckY, z1, cx + w0, deckY, z0, 0f, 0f, 2f, 2f, 0.72f, 0.56f, 0.36f)
            }
            // Ornate Stern Captain's Cabin with glowing golden stern windows & gilded railing
            addBox(MatId.TIMBER_DARK, cx - 2.35f, deckY, cz - halfLen * 0.78f, cx + 2.35f, deckY + 2.25f * ls, cz - halfLen * 0.30f, 0.48f, 0.31f, 0.18f)
            addBox(MatId.CANVAS_COLOR, cx - 1.65f, deckY + 0.85f * ls, cz - halfLen * 0.80f, cx + 1.65f, deckY + 1.75f * ls, cz - halfLen * 0.76f, 0.98f, 0.86f, 0.50f)
            // Deck cargo crates & barrels ready for unloading at the Trading Post
            addBox(MatId.TIMBER_BARN, cx - 0.95f, deckY, cz + 0.8f, cx + 0.95f, deckY + 1.15f * ls, cz + 2.8f, 0.74f, 0.58f, 0.36f)
            // Twin Tall Pine Masts, Yardarms, Billowing Cream-and-Gold Striped Trade Sails & Crimson Pennants!
            for ((mzOff, mastH, sailW) in arrayOf(
                Triple(-1.2f, 14.8f * ls, 4.4f),
                Triple(4.8f, 12.2f * ls, 3.6f)
            )) {
                val mz = cz + mzOff
                addCylinder(MatId.TIMBER_BARN, cx, deckY, mz, 0.28f, 0.14f, mastH, 8, 0.66f, 0.50f, 0.32f)
                // Horizontal yardarms
                addBox(MatId.TIMBER_DARK, cx - sailW, deckY + mastH * 0.46f, mz - 0.14f, cx + sailW, deckY + mastH * 0.46f + 0.24f * ls, mz + 0.14f, 0.46f, 0.32f, 0.18f)
                addBox(MatId.TIMBER_DARK, cx - sailW * 0.78f, deckY + mastH * 0.76f, mz - 0.12f, cx + sailW * 0.78f, deckY + mastH * 0.76f + 0.22f * ls, mz + 0.12f, 0.46f, 0.32f, 0.18f)
                // Billowing cream main sail + royal gold horizontal guild band!
                val sY0 = deckY + mastH * 0.22f
                val sY1 = deckY + mastH * 0.46f
                val sYMid = (sY0 + sY1) * 0.5f
                addQuad(MatId.CANVAS_COLOR, cx - sailW * 0.92f, sY1, mz + 0.18f, cx - sailW * 0.86f, sYMid, mz + 0.95f, cx + sailW * 0.86f, sYMid, mz + 0.95f, cx + sailW * 0.92f, sY1, mz + 0.18f, 0f, 0f, 1f, 1f, 0.98f, 0.95f, 0.86f, doubleSided = true)
                addQuad(MatId.CANVAS_COLOR, cx - sailW * 0.86f, sYMid, mz + 0.95f, cx - sailW * 0.82f, sY0, mz + 0.35f, cx + sailW * 0.82f, sY0, mz + 0.35f, cx + sailW * 0.86f, sYMid, mz + 0.95f, 0f, 0f, 1f, 1f, 0.92f, 0.74f, 0.28f, doubleSided = true)
                // Upper topsail
                val tY0 = deckY + mastH * 0.52f
                val tY1 = deckY + mastH * 0.76f
                addQuad(MatId.CANVAS_COLOR, cx - sailW * 0.72f, tY1, mz + 0.16f, cx - sailW * 0.68f, tY0, mz + 0.68f, cx + sailW * 0.68f, tY0, mz + 0.68f, cx + sailW * 0.72f, tY1, mz + 0.16f, 0f, 0f, 1f, 1f, 0.98f, 0.94f, 0.85f, doubleSided = true)
                // Fluttering Crimson Merchant Guild Pennant at masthead
                addTri(MatId.CANVAS_COLOR, cx, deckY + mastH, mz, cx, deckY + mastH - 0.85f * ls, mz, cx + 2.4f, deckY + mastH - 0.35f * ls, mz + 0.6f, 0.78f, 0.16f, 0.20f, doubleSided = true)
            }
        }

        fun build(): WorldTradingPostData {
            for (b in buckets.values) flush(b)
            return WorldTradingPostData(completed, shadowVerts.copyOf(shadowSize))
        }
    }

    fun buildTradingPost(): WorldTradingPostData {
        val pose = WorldGeography.tradingPostSite
        val ls = WorldGeography.OUTER_LANDMARK_SCALE
        val mb = KontorMeshBuilder(pose)

        val wy = pose.waterY
        val qy = pose.quayY
        val pierY = wy + 1.38f
        val bedFloorY = wy - 12.5f

        // =========================================================================
        // 1. CUT-GRANITE WATERFRONT QUAY & COBBLESTONE MERCHANT PLAZA (x: -36.5..0.5, z: -29..29)
        // =========================================================================
        mb.addBox(MatId.STONE_LIGHT, -36.5f, bedFloorY, -29.5f, 0.4f, qy, 29.5f, 0.79f, 0.76f, 0.70f, uTile = 0.14f)
        mb.addBox(MatId.STONE_LIGHT, -1.6f, qy - 0.08f, -29.8f, 0.85f, qy + 0.24f * ls, 29.8f, 0.93f, 0.89f, 0.82f, uTile = 0.22f)
        // Warm golden-sandstone merchant trade square inlay
        mb.addBox(MatId.STONE_LIGHT, -34.0f, qy - 0.04f, -27.0f, -2.0f, qy + 0.06f, 27.0f, 0.88f, 0.84f, 0.75f, uTile = 0.18f)

        // Smooth sloped landward cobblestone approach ramp blending quayY into dry terrain trade road!
        val rEdgeX = -36.5f
        val rOuterX = -45.5f
        val rampSegs = 4
        for (k in 0 until rampSegs) {
            val zA = -9.5f + k * (19.0f / rampSegs)
            val zB = zA + (19.0f / rampSegs)
            val outYA = WorldGeography.renderedTerrainY(localToWorldX(pose, rOuterX, zA), localToWorldZ(pose, rOuterX, zA)) + 0.12f
            val outYB = WorldGeography.renderedTerrainY(localToWorldX(pose, rOuterX, zB), localToWorldZ(pose, rOuterX, zB)) + 0.12f
            mb.addQuad(MatId.STONE_LIGHT, rOuterX, outYA, zA, rOuterX, outYB, zB, rEdgeX, qy, zB, rEdgeX, qy, zA, 0f, 0f, 1.8f, 1.0f, 0.84f, 0.80f, 0.72f)
            if (k == 0) mb.addQuad(MatId.STONE_LIGHT, rOuterX, outYA - 3.0f, zA, rEdgeX, qy - 3.0f, zA, rEdgeX, qy, zA, rOuterX, outYA, zA, 0f, 0f, 1.2f, 1f, 0.72f, 0.68f, 0.62f)
            if (k == rampSegs - 1) mb.addQuad(MatId.STONE_LIGHT, rEdgeX, qy - 3.0f, zB, rOuterX, outYB - 3.0f, zB, rOuterX, outYB, zB, rEdgeX, qy, zB, 0f, 0f, 1.2f, 1f, 0.72f, 0.68f, 0.62f)
        }
        // Grand Gilded Merchant Guild Gate Piers framing the landward entrance
        for (sz in floatArrayOf(-9.8f, 9.8f)) {
            mb.addBox(MatId.STONE_LIGHT, -38.0f, qy - 2.0f, sz - 1.25f, -35.0f, qy + 4.8f * ls, sz + 1.25f, 0.92f, 0.88f, 0.80f)
            mb.addBox(MatId.CANVAS_COLOR, -38.2f, qy + 4.8f * ls, sz - 1.40f, -34.8f, qy + 5.35f * ls, sz + 1.40f, 0.90f, 0.72f, 0.28f)
            mb.addLanternPost(-36.5f, qy + 5.35f * ls, sz)
        }
        // Ornate gilded overhead merchant crossbar spanning the Trading Post Gate!
        mb.addBox(MatId.TIMBER_DARK, -37.0f, qy + 4.4f * ls, -9.8f, -36.0f, qy + 5.05f * ls, 9.8f, 0.42f, 0.28f, 0.16f)
        mb.addBox(MatId.CANVAS_COLOR, -37.2f, qy + 5.05f * ls, -3.6f, -35.8f, qy + 6.35f * ls, 3.6f, 0.78f, 0.16f, 0.20f)
        mb.addBox(MatId.CANVAS_COLOR, -37.3f, qy + 5.32f * ls, -2.6f, -35.7f, qy + 6.08f * ls, 2.6f, 0.94f, 0.78f, 0.30f)

        // Quay balustrades, mooring bollards & harbor lanterns
        mb.addBox(MatId.STONE_LIGHT, -36.5f, qy, -29.6f, -35.2f, qy + 1.15f * ls, -11.0f, 0.84f, 0.81f, 0.74f)
        mb.addBox(MatId.STONE_LIGHT, -36.5f, qy, 11.0f, -35.2f, qy + 1.15f * ls, 29.6f, 0.84f, 0.81f, 0.74f)
        for (bz in floatArrayOf(-24f, -12f, -4f, 4f, 12f, 24f)) mb.addMooringBollard(-1.2f, qy + 0.16f * ls, bz)
        for (lz in floatArrayOf(-22f, -7f, 7f, 22f)) mb.addLanternPost(-3.2f, qy + 0.05f, lz)

        // =========================================================================
        // 2. ICONIC 3-STORY GRAND KONTOR / TRADING HOUSE & GILDED CLOCK TOWER (x: -30..-13, z: -10.5..10.5)
        // =========================================================================
        val kx0 = -30.0f; val kx1 = -13.5f
        val kz0 = -10.5f; val kz1 = 10.5f
        val kH1 = 4.6f * ls; val kH2 = 8.8f * ls; val kH3 = 12.6f * ls
        mb.addShadow(-21.5f, qy + 0.09f, 0f, 9.8f, 12.2f)
        // Rusticated stone plinth + 1st floor vaulted merchant arcade
        mb.addBox(MatId.STONE_LIGHT, kx0 - 0.55f, qy, kz0 - 0.55f, kx1 + 0.55f, qy + 1.15f * ls, kz1 + 0.55f, 0.76f, 0.73f, 0.67f)
        mb.addBox(MatId.STONE_LIGHT, kx0, qy + 1.15f * ls, kz0, kx1, qy + kH1, kz1, 0.92f, 0.89f, 0.82f)
        // 3 Grand Arched Waterfront Trading Portals facing the river (+X)
        for (pz in floatArrayOf(-5.8f, 0f, 5.8f)) {
            mb.addBox(MatId.TIMBER_DARK, kx1 - 0.15f, qy + 1.15f * ls, pz - 1.65f, kx1 + 0.35f, qy + 3.95f * ls, pz + 1.65f, 0.32f, 0.22f, 0.14f)
            mb.addBox(MatId.STONE_LIGHT, kx1 - 0.05f, qy + 3.90f * ls, pz - 1.85f, kx1 + 0.45f, qy + 4.45f * ls, pz + 1.85f, 0.96f, 0.93f, 0.85f)
        }
        // 2nd Floor warm golden-cream exchange hall + classical pilasters + glowing windows
        mb.addBox(MatId.WALL_CREAM, kx0 + 0.15f, qy + kH1, kz0 + 0.15f, kx1 - 0.15f, qy + kH2, kz1 - 0.15f, 0.98f, 0.93f, 0.82f)
        // 3rd Floor Guild Chamber with warm terracotta-ochre brick accent band
        mb.addBox(MatId.WALL_BRICK, kx0 + 0.45f, qy + kH2, kz0 + 0.45f, kx1 - 0.45f, qy + kH3, kz1 - 0.45f, 0.82f, 0.42f, 0.28f)
        mb.addBox(MatId.STONE_LIGHT, kx0 - 0.30f, qy + kH2 - 0.32f * ls, kz0 - 0.30f, kx1 + 0.30f, qy + kH2 + 0.32f * ls, kz1 + 0.30f, 0.94f, 0.91f, 0.84f)
        mb.addBox(MatId.STONE_LIGHT, kx0 - 0.35f, qy + kH3 - 0.35f * ls, kz0 - 0.35f, kx1 + 0.35f, qy + kH3 + 0.35f * ls, kz1 + 0.35f, 0.94f, 0.91f, 0.84f)
        // Glowing golden merchant windows on 2nd & 3rd floors (river & land sides)
        for (wz in floatArrayOf(-7.2f, -2.5f, 2.5f, 7.2f)) {
            mb.addBox(MatId.CANVAS_COLOR, kx1 - 0.20f, qy + kH1 + 1.1f * ls, wz - 0.85f, kx1 + 0.14f, qy + kH1 + 2.95f * ls, wz + 0.85f, 0.99f, 0.88f, 0.56f)
            mb.addBox(MatId.CANVAS_COLOR, kx0 - 0.14f, qy + kH1 + 1.1f * ls, wz - 0.85f, kx0 + 0.20f, qy + kH1 + 2.95f * ls, wz + 0.85f, 0.99f, 0.88f, 0.56f)
            mb.addBox(MatId.CANVAS_COLOR, kx1 - 0.48f, qy + kH2 + 0.95f * ls, wz - 0.72f, kx1 - 0.16f, qy + kH2 + 2.55f * ls, wz + 0.72f, 0.99f, 0.88f, 0.56f)
        }
        // Royal Crimson & Gold Maritime Trade Guild Banners hanging down the riverfront facade!
        for (bz in floatArrayOf(-4.8f, 4.8f)) {
            mb.addBox(MatId.CANVAS_COLOR, kx1 + 0.18f, qy + kH1 + 0.4f * ls, bz - 0.85f, kx1 + 0.36f, qy + kH3 - 0.4f * ls, bz + 0.85f, 0.78f, 0.14f, 0.20f)
            mb.addBox(MatId.CANVAS_COLOR, kx1 + 0.24f, qy + kH1 + 1.2f * ls, bz - 0.38f, kx1 + 0.40f, qy + kH3 - 1.2f * ls, bz + 0.38f, 0.94f, 0.78f, 0.28f)
        }
        // Verdigris Copper Hipped Mansard Roof
        val kRoofTop = kH3 + 4.4f * ls
        mb.addHippedRoof(MatId.ROOF_COPPER, kx0 - 0.8f, kz0 - 0.8f, kx1 + 0.8f, kz1 + 0.8f, qy + kH3 + 0.2f * ls, qy + kRoofTop, 3.8f, 4.2f, 0.24f, 0.58f, 0.48f)
        // Soaring Central Octagonal Gilded Trade-Clock & Compass Bell Tower crowning the Kontor!
        val tcX = (kx0 + kx1) * 0.5f
        mb.addCylinder(MatId.WALL_CREAM, tcX, qy + kRoofTop - 0.4f * ls, 0f, 3.1f, 2.95f, 4.2f * ls, 8, 0.96f, 0.92f, 0.84f)
        // 4-sided golden illuminated Trade Clock Faces
        mb.addBox(MatId.CANVAS_COLOR, tcX + 2.75f, qy + kRoofTop + 0.9f * ls, -1.25f, tcX + 3.15f, qy + kRoofTop + 3.1f * ls, 1.25f, 0.98f, 0.90f, 0.58f)
        mb.addBox(MatId.CANVAS_COLOR, tcX - 3.15f, qy + kRoofTop + 0.9f * ls, -1.25f, tcX - 2.75f, qy + kRoofTop + 3.1f * ls, 1.25f, 0.98f, 0.90f, 0.58f)
        // Verdigris Copper Spire + Gleaming Golden Merchant Compass Finial!
        mb.addCylinder(MatId.ROOF_COPPER, tcX, qy + kRoofTop + 3.8f * ls, 0f, 3.4f, 0.16f, 5.2f * ls, 8, 0.26f, 0.60f, 0.50f, capTop = false)
        mb.addCylinder(MatId.CANVAS_COLOR, tcX, qy + kRoofTop + 8.9f * ls, 0f, 0.22f, 0.12f, 2.1f * ls, 6, 0.96f, 0.82f, 0.28f)
        mb.addBox(MatId.CANVAS_COLOR, tcX - 0.1f, qy + kRoofTop + 10.2f * ls, -1.4f, tcX + 0.1f, qy + kRoofTop + 10.7f * ls, 1.4f, 0.98f, 0.84f, 0.30f)

        // =========================================================================
        // 3. NORTH QUAY OPEN-AIR COMMODITY EXCHANGE & AUCTION PAVILION (x: -26..-8, z: -26..-13)
        // =========================================================================
        mb.addShadow(-17.0f, qy + 0.09f, -19.5f, 9.6f, 6.4f)
        // Two vibrant crimson-and-cream striped Merchant Auction Canopies
        for (czOff in floatArrayOf(-23.2f, -16.4f)) {
            for (px in floatArrayOf(-24.8f, -17.0f, -9.2f)) {
                for (pz in floatArrayOf(-2.2f, 2.2f)) {
                    mb.addBox(MatId.TIMBER_DARK, px - 0.18f, qy, czOff + pz - 0.18f, px + 0.18f, qy + 3.4f * ls, czOff + pz + 0.18f, 0.42f, 0.28f, 0.16f)
                }
            }
            // Alternating crimson & warm cream striped awning segments
            for (si in 0 until 6) {
                val sx0 = -25.4f + si * 2.8f
                val sx1 = sx0 + 2.8f
                val isRed = (si % 2 == 0)
                val cr = if (isRed) 0.78f else 0.97f
                val cg = if (isRed) 0.18f else 0.93f
                val cb = if (isRed) 0.20f else 0.82f
                mb.addQuad(MatId.CANVAS_COLOR, sx0, qy + 4.35f * ls, czOff, sx0, qy + 3.25f * ls, czOff + 2.7f, sx1, qy + 3.25f * ls, czOff + 2.7f, sx1, qy + 4.35f * ls, czOff, 0f, 0f, 1f, 1f, cr, cg, cb, doubleSided = true)
                mb.addQuad(MatId.CANVAS_COLOR, sx1, qy + 4.35f * ls, czOff, sx1, qy + 3.25f * ls, czOff - 2.7f, sx0, qy + 3.25f * ls, czOff - 2.7f, sx0, qy + 4.35f * ls, czOff, 0f, 0f, 1f, 1f, cr * 0.92f, cg * 0.92f, cb * 0.92f, doubleSided = true)
            }
            // Merchant display tables piled with spice sacks, rolled silk bolts, wine barrels & tea crates!
            mb.addBox(MatId.TIMBER_BARN, -23.6f, qy, czOff - 1.1f, -10.4f, qy + 0.95f * ls, czOff + 1.1f, 0.68f, 0.50f, 0.30f)
            // Colorful spice sacks (saffron gold, crimson paprika, indigo dye, cream cotton)
            mb.addBox(MatId.CANVAS_COLOR, -22.6f, qy + 0.95f * ls, czOff - 0.65f, -20.8f, qy + 1.75f * ls, czOff + 0.65f, 0.94f, 0.72f, 0.22f)
            mb.addBox(MatId.CANVAS_COLOR, -19.8f, qy + 0.95f * ls, czOff - 0.65f, -18.0f, qy + 1.72f * ls, czOff + 0.65f, 0.78f, 0.22f, 0.20f)
            mb.addBox(MatId.CANVAS_COLOR, -16.8f, qy + 0.95f * ls, czOff - 0.65f, -15.0f, qy + 1.68f * ls, czOff + 0.65f, 0.24f, 0.44f, 0.78f)
            mb.addCylinder(MatId.TIMBER_BARN, -12.6f, qy + 0.95f * ls, czOff, 0.52f, 0.48f, 1.05f * ls, 8, 0.64f, 0.44f, 0.24f)
        }
        // Brass Public Weighing Scale Stand right beside the Commodity Exchange!
        mb.addBox(MatId.STONE_LIGHT, -7.2f, qy, -20.6f, -5.0f, qy + 0.65f * ls, -18.4f, 0.66f, 0.64f, 0.58f)
        mb.addCylinder(MatId.CANVAS_COLOR, -6.1f, qy + 0.65f * ls, -19.5f, 0.16f, 0.12f, 2.85f * ls, 6, 0.90f, 0.72f, 0.26f)
        mb.addBox(MatId.CANVAS_COLOR, -6.25f, qy + 3.25f * ls, -21.2f, -5.95f, qy + 3.45f * ls, -17.8f, 0.92f, 0.74f, 0.28f)

        // =========================================================================
        // 4. SOUTH QUAY RED-BRICK BONDED EXPORT VAULT & TALLY HOUSE (x: -27..-12, z: 14..26)
        // =========================================================================
        mb.addShadow(-19.5f, qy + 0.09f, 20.0f, 8.4f, 6.8f)
        mb.addBox(MatId.WALL_BRICK, -26.5f, qy, 14.5f, -12.5f, qy + 6.4f * ls, 25.5f, 0.80f, 0.40f, 0.28f)
        mb.addHippedRoof(MatId.ROOF_TERRACOTTA, -27.2f, 13.8f, -11.8f, 26.2f, qy + 6.4f * ls, qy + 10.2f * ls, 3.2f, 3.4f, 0.86f, 0.40f, 0.26f)
        // Upper loading hoist beam & suspended cargo crate on the river-facing wall
        mb.addBox(MatId.TIMBER_DARK, -12.8f, qy + 5.6f * ls, 19.6f, -9.2f, qy + 6.0f * ls, 20.4f, 0.42f, 0.28f, 0.16f)
        mb.addBox(MatId.TIMBER_BARN, -10.6f, qy + 2.4f * ls, 19.0f, -8.8f, qy + 4.1f * ls, 21.0f, 0.74f, 0.56f, 0.34f)
        // Stacked export crates & wine barrels along the waterfront apron
        for (i in 0 until 4) {
            val cz = 14.8f + i * 2.8f
            mb.addBox(MatId.TIMBER_BARN, -9.2f, qy, cz - 0.95f, -7.2f, qy + 1.55f * ls, cz + 0.95f, 0.72f, 0.54f, 0.32f)
            mb.addCylinder(MatId.TIMBER_BARN, -6.2f, qy, cz, 0.55f, 0.52f, 1.35f * ls, 8, 0.62f, 0.42f, 0.22f)
        }

        // =========================================================================
        // 5. TWO HEAVY TIMBER TRADING PIERS, SWIVEL CRANE & DOCKED MERCHANT TRADING SCHOONER!
        // =========================================================================
        mb.addTimberPier(xStart = 0.0f, xEnd = 28.5f, zCenter = -12.0f, halfW = 3.2f, pierY = pierY, bedY = bedFloorY)
        mb.addTimberPier(xStart = 0.0f, xEnd = 28.5f, zCenter = 12.0f, halfW = 3.2f, pierY = pierY, bedY = bedFloorY)
        // Stone quay steps descending cleanly from quayY to pierY at both pier approaches
        for (pz in floatArrayOf(-12.0f, 12.0f)) {
            mb.addQuad(MatId.STONE_LIGHT, -1.6f, qy, pz - 2.6f, 1.6f, pierY, pz - 2.6f, 1.6f, pierY, pz + 2.6f, -1.6f, qy, pz + 2.6f, 0f, 0f, 1.5f, 1.5f, 0.84f, 0.81f, 0.74f)
        }
        // Swiveling Timber Merchant Cargo Crane on the North Trading Pier!
        val crX = 11.5f; val crZ = -12.0f
        mb.addBox(MatId.STONE_LIGHT, crX - 1.6f, pierY, crZ - 1.6f, crX + 1.6f, pierY + 1.4f * ls, crZ + 1.6f, 0.66f, 0.64f, 0.58f)
        mb.addCylinder(MatId.TIMBER_DARK, crX, pierY + 1.4f * ls, crZ, 0.45f, 0.36f, 5.4f * ls, 8, 0.42f, 0.29f, 0.18f)
        // Angled timber jib boom reaching out over the docked merchant ship
        mb.addQuad(MatId.TIMBER_DARK, crX - 0.3f, pierY + 5.8f * ls, crZ - 0.2f, crX + 0.3f, pierY + 5.8f * ls, crZ - 0.2f, crX + 4.8f, pierY + 9.2f * ls, crZ + 5.2f, crX + 4.2f, pierY + 9.2f * ls, crZ + 5.2f, 0f, 0f, 1f, 2f, 0.44f, 0.30f, 0.18f, doubleSided = true)
        // Suspended cargo crate dangling from the jib boom
        mb.addBox(MatId.TIMBER_BARN, crX + 3.5f, pierY + 3.4f * ls, crZ + 4.2f, crX + 5.5f, pierY + 5.2f * ls, crZ + 6.2f, 0.78f, 0.60f, 0.36f)

        // Docked Ornate Golden-Trimmed Merchant Trading Schooner berthed cleanly between the two piers!
        mb.addMerchantTradingShip(cx = 17.5f, cz = 0.0f, waterY = wy)

        return mb.build()
    }

    fun buildTradingPostWorkerUnitMesh(): TradingPostWorkerUnitMesh {
        val body = WorldTextileCommon.WorkerVertBuf()
        val coat = WorldTextileCommon.WorkerVertBuf()
        val metal = WorldTextileCommon.WorkerVertBuf(defaultBone = 4)

        // Leather merchant boots & tailored trousers
        body.addBox(-0.11f, 0.00f, 0.0f, 0.13f, 0.24f, 0.20f, 0.24f, 0.18f, 0.14f)
        body.addBox(0.11f, 0.00f, 0.0f, 0.13f, 0.24f, 0.20f, 0.24f, 0.18f, 0.14f)
        body.addBox(-0.11f, 0.24f, 0.0f, 0.14f, 0.54f, 0.16f, 0.28f, 0.30f, 0.36f)
        body.addBox(0.11f, 0.24f, 0.0f, 0.14f, 0.54f, 0.16f, 0.28f, 0.30f, 0.36f)
        // Head & dignified Anno merchant tricorne / guild cap
        body.addBox(0.0f, 1.36f, 0.0f, 0.11f, 0.09f, 0.11f, 0.93f, 0.75f, 0.61f)
        body.addBox(0.0f, 1.44f, 0.0f, 0.23f, 0.25f, 0.23f, 0.95f, 0.77f, 0.63f)
        body.addBox(0.0f, 1.66f, 0.0f, 0.38f, 0.06f, 0.38f, 0.22f, 0.22f, 0.26f)
        body.addBox(0.0f, 1.72f, 0.0f, 0.24f, 0.14f, 0.24f, 0.26f, 0.24f, 0.28f)
        body.addBox(-0.22f, 0.88f, 0.14f, 0.10f, 0.10f, 0.26f, 0.93f, 0.75f, 0.61f)
        body.addBox(0.22f, 0.88f, 0.14f, 0.10f, 0.10f, 0.26f, 0.93f, 0.75f, 0.61f)

        // Dynamically tinted merchant guild coat
        coat.addBox(0.0f, 0.74f, 0.0f, 0.42f, 0.62f, 0.28f, 1.0f, 1.0f, 1.0f)
        coat.addBox(-0.26f, 0.94f, 0.02f, 0.12f, 0.38f, 0.14f, 0.94f, 0.94f, 0.94f)
        coat.addBox(0.26f, 0.94f, 0.02f, 0.12f, 0.38f, 0.14f, 0.94f, 0.94f, 0.94f)

        // Brass-bound merchant ledger & trade goods box
        metal.addBox(0.0f, 0.88f, 0.34f, 0.34f, 0.22f, 0.28f, 0.82f, 0.64f, 0.28f)
        metal.addBox(0.0f, 1.02f, 0.34f, 0.28f, 0.06f, 0.24f, 0.96f, 0.92f, 0.80f)

        return TradingPostWorkerUnitMesh(body.toArray(), coat.toArray(), metal.toArray())
    }

    fun buildTradingPostWorkerActors(): List<TradingPostWorkerActor> = listOf(
        // Chief Factor & Customs Clerks welcoming merchant ships & tallying trade auctions
        TradingPostWorkerActor(TradingPostWorkerRole.CHIEF_FACTOR, -9.2f, 0.0f, (PI * 0.5).toFloat(), false, 0.74f, 0.18f, 0.22f, 0.2f, 0),
        TradingPostWorkerActor(TradingPostWorkerRole.CUSTOMS_CLERK, -6.2f, -16.8f, 0.0f, false, 0.24f, 0.42f, 0.66f, 1.4f, 0),
        TradingPostWorkerActor(TradingPostWorkerRole.CUSTOMS_CLERK, -9.5f, 17.5f, (PI * 0.5).toFloat(), false, 0.78f, 0.60f, 0.24f, 2.7f, 0),
        TradingPostWorkerActor(TradingPostWorkerRole.CUSTOMS_CLERK, 15.5f, -12.0f, PI.toFloat(), true, 0.32f, 0.52f, 0.42f, 3.6f, 0),
        // 4 Trade Porters actively walking the merchant square & both trading piers!
        TradingPostWorkerActor(TradingPostWorkerRole.TRADE_PORTER, 0f, 0f, 0f, false, 0.76f, 0.48f, 0.26f, 0.0f, 0),
        TradingPostWorkerActor(TradingPostWorkerRole.TRADE_PORTER, 0f, 0f, 0f, false, 0.36f, 0.56f, 0.72f, 1.8f, 1),
        TradingPostWorkerActor(TradingPostWorkerRole.TRADE_PORTER, 0f, 0f, 0f, true, 0.68f, 0.34f, 0.28f, 0.9f, 2),
        TradingPostWorkerActor(TradingPostWorkerRole.TRADE_PORTER, 0f, 0f, 0f, true, 0.44f, 0.62f, 0.36f, 2.9f, 3)
    )
}
