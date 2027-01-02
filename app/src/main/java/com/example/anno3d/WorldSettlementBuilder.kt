package com.example.anno3d

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Indexed 11-float vertex chunk (px, py, pz, nx, ny, nz, u, v, lr, lg, lb) matching
 * AnnoVillageBuilder's exact vertex format so every world settlement renders with the
 * locked central village's 512x512 architectural PBR textures (MatId) and MAIN_FS shader.
 */
enum class CustomWorldMat {
    NONE,
    PLOWED_SOIL,
    DIRT_ROAD,
    PALACE_LIMESTONE,
    PALACE_FACADE,
    PALACE_GOLD,
    PALACE_MANSARD,
    PIG_MUD_GROUND,
    PIG_SKIN,
    COW_HIDE,
    STABLE_SAND,
    MARKET_COBBLESTONE,
    MARKET_BRICK,
    MARKET_AWNING,
    SMELTER_BRICK,
    SMELTER_IRON,
    SMELTER_MOLTEN,
    FORTRESS_ASHLAR,
    FORTRESS_PLINTH,
    RALLY_PARADE_MOSAIC,
    RALLY_VELVET_DAMASK,
    RALLY_BRONZE_RELIEF,
    VINEYARD_TUSCAN_STONE,
    VINEYARD_TERRACOTTA_TILE,
    VINEYARD_GRAPE_FOLIAGE,
    WINERY_OAK_STAVE,
    WINERY_COPPER_STILL,
    WINERY_CHATEAU_STONE,
    AMAZON_CANOPY,
    AMAZON_MOSSY_BARK,
    SHIPYARD_OAK_HULL,
    SHIPYARD_GRANITE_QUAY,
    SHIPYARD_SAILCLOTH,
    HARBOR_VERDIGRIS_COPPER,
    HARBOR_LIGHTHOUSE_STONE,
    KONTOR_GUILD_STONE,
    KONTOR_MOSAIC_PLAZA,
    NATURAL_ROCK
}

class WorldMatChunk(
    val mat: MatId,
    val verts: FloatArray,
    val indices: ShortArray,
    val cx: Float,
    val cy: Float,
    val cz: Float,
    val radius: Float,
    val customMat: CustomWorldMat = CustomWorldMat.NONE
)

data class WorldSettlementData(
    val matChunks: List<WorldMatChunk>,
    val shadowVerts: FloatArray
)

/**
 * Populates the entire 10,000x expanded multi-continent world with authentic Anno 1800
 * locked-village architectural elements using the EXACT MatId PBR materials from
 * AnnoVillageTextures (half-timbered plaster/brick walls with windows, terracotta/brown/
 * slate/thatch/verdigris-copper roofs, dark oak beams, brick chimneys, ashlar stone plazas,
 * colorful canvas market stalls, barns, pasture fences, stone wells, spoked carts, and
 * golden swaying wheat fields) — without modifying the locked 144x124 central village at (0,0).
 */
object WorldSettlementBuilder {

    const val VERTEX_FLOATS = 11
    private const val TWO_PI = (PI * 2.0).toFloat()

    private enum class RegionStyle { EUROPEAN, NORDIC, CANYON, OASIS, TROPICAL, COASTAL, VOLCANIC }

    private val SRGB_TO_LIN_LUT = FloatArray(257) { i -> (i / 256f).pow(2.2f) }

    private fun lin(c: Float): Float {
        if (c <= 0f) return 0f
        if (c >= 1f) return 1f
        val f = c * 256f
        val i = f.toInt()
        val v0 = SRGB_TO_LIN_LUT[i]
        return v0 + (SRGB_TO_LIN_LUT[i + 1] - v0) * (f - i)
    }

    // Precomputed low-poly smooth sphere for grazing sheep & courtyard foliage domes
    private const val LOBE_RINGS = 3
    private const val LOBE_SEGS = 6
    private val LOBE_UNIT: FloatArray = FloatArray((LOBE_RINGS + 1) * (LOBE_SEGS + 1) * 5).also { arr ->
        var i = 0
        for (r in 0..LOBE_RINGS) {
            val phi = (r.toFloat() / LOBE_RINGS) * PI.toFloat()
            val sinP = sin(phi)
            val cosP = cos(phi)
            val v = r.toFloat() / LOBE_RINGS
            for (s in 0..LOBE_SEGS) {
                val th = (s.toFloat() / LOBE_SEGS) * TWO_PI
                arr[i++] = sinP * cos(th)
                arr[i++] = cosP
                arr[i++] = sinP * sin(th)
                arr[i++] = s.toFloat() / LOBE_SEGS
                arr[i++] = v
            }
        }
    }

    /**
     * Per-region indexed bucketed mesh builder (flushed per settlement cluster so every town
     * has its own tight bounding sphere for fast Gribb-Hartmann frustum culling).
     */
    private class RegionMeshBuilder {
        private class MatBucket {
            var verts = FloatArray(1024 * VERTEX_FLOATS)
            var vertCount = 0
            var indices = ShortArray(2048)
            var idxCount = 0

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
                return id
            }

            fun pushTri(a: Int, b: Int, c: Int) {
                indices[idxCount++] = a.toShort()
                indices[idxCount++] = b.toShort()
                indices[idxCount++] = c.toShort()
            }
        }

        private val completedChunks = ArrayList<WorldMatChunk>()
        private val buckets = LinkedHashMap<MatId, MatBucket>()
        private var plowedSoilBucket = MatBucket()
        private var dirtRoadBucket = MatBucket()
        private var amazonCanopyBucket = MatBucket()
        private var shadowData = FloatArray(8192)
        private var shadowSize = 0

        // Current local transform (origin + Y rotation + uniform scale)
        private var gx = 0f
        private var gy = 0f
        private var gz = 0f
        private var gCos = 1f
        private var gSin = 0f
        private var gScale = 1f

        fun setTransform(x: Float, y: Float, z: Float, rotY: Float = 0f, scale: Float = 1f) {
            gx = x; gy = y; gz = z
            gCos = cos(rotY); gSin = sin(rotY)
            gScale = scale
        }

        private fun wx(lx: Float, lz: Float) = gx + (lx * gCos + lz * gSin) * gScale
        private fun wy(ly: Float) = gy + ly * gScale
        private fun wz(lx: Float, lz: Float) = gz + (-lx * gSin + lz * gCos) * gScale
        private fun wnx(nx: Float, nz: Float) = nx * gCos + nz * gSin
        private fun wnz(nx: Float, nz: Float) = -nx * gSin + nz * gCos

        private fun bucket(mat: MatId): MatBucket {
            val b = buckets.getOrPut(mat) { MatBucket() }
            if (b.vertCount > 26000) {
                flushBucket(mat, b, CustomWorldMat.NONE)
            }
            return b
        }

        private fun plowedBucket(): MatBucket {
            if (plowedSoilBucket.vertCount > 26000) {
                flushBucket(MatId.GROUND, plowedSoilBucket, CustomWorldMat.PLOWED_SOIL)
            }
            return plowedSoilBucket
        }

        private fun dirtRoadBucket(): MatBucket {
            if (dirtRoadBucket.vertCount > 26000) {
                flushBucket(MatId.GROUND, dirtRoadBucket, CustomWorldMat.DIRT_ROAD)
            }
            return dirtRoadBucket
        }

        private fun amazonCanopyBucket(): MatBucket {
            if (amazonCanopyBucket.vertCount > 26000) {
                flushBucket(MatId.FOLIAGE, amazonCanopyBucket, CustomWorldMat.AMAZON_CANOPY)
            }
            return amazonCanopyBucket
        }

        private fun flushBucket(mat: MatId, b: MatBucket, customMat: CustomWorldMat) {
            if (b.idxCount <= 0) return
            val vArr = b.verts.copyOf(b.vertCount * VERTEX_FLOATS)
            val iArr = b.indices.copyOf(b.idxCount)
            var minX = Float.POSITIVE_INFINITY; var minY = Float.POSITIVE_INFINITY; var minZ = Float.POSITIVE_INFINITY
            var maxX = Float.NEGATIVE_INFINITY; var maxY = Float.NEGATIVE_INFINITY; var maxZ = Float.NEGATIVE_INFINITY
            var i = 0
            while (i + 2 < vArr.size) {
                val x = vArr[i]; val y = vArr[i + 1]; val z = vArr[i + 2]
                if (x < minX) minX = x; if (x > maxX) maxX = x
                if (y < minY) minY = y; if (y > maxY) maxY = y
                if (z < minZ) minZ = z; if (z > maxZ) maxZ = z
                i += VERTEX_FLOATS
            }
            val cx = (minX + maxX) * 0.5f
            val cy = (minY + maxY) * 0.5f
            val cz = (minZ + maxZ) * 0.5f
            val dx = (maxX - minX) * 0.5f
            val dy = (maxY - minY) * 0.5f
            val dz = (maxZ - minZ) * 0.5f
            val radius = sqrt(dx * dx + dy * dy + dz * dz) + 24f
            completedChunks.add(WorldMatChunk(mat, vArr, iArr, cx, cy, cz, radius, customMat))
            b.vertCount = 0
            b.idxCount = 0
        }

        fun flushDirtRoadChunk() {
            flushBucket(MatId.GROUND, dirtRoadBucket, CustomWorldMat.DIRT_ROAD)
        }

        /** Flushes all active material buckets so each region gets tight frustum-culling spheres. */
        fun flushRegion() {
            for ((mat, b) in buckets) {
                flushBucket(mat, b, CustomWorldMat.NONE)
            }
            buckets.clear()
            flushBucket(MatId.GROUND, plowedSoilBucket, CustomWorldMat.PLOWED_SOIL)
            flushBucket(MatId.GROUND, dirtRoadBucket, CustomWorldMat.DIRT_ROAD)
            flushBucket(MatId.FOLIAGE, amazonCanopyBucket, CustomWorldMat.AMAZON_CANOPY)
        }

        private fun ensureShadow(add: Int) {
            if (shadowSize + add > shadowData.size) {
                var next = shadowData.size * 2
                while (next < shadowSize + add) next *= 2
                shadowData = shadowData.copyOf(next)
            }
        }

        fun addShadow(x: Float, z: Float, rad: Float, stretch: Float = 1.38f) {
            if (abs(x) < 74f && abs(z) < 64f) return
            val sx = 0.763f; val sz = 0.646f
            val px = -sz; val pz = sx
            val cx = x + sx * rad * 0.52f
            val cz = z + sz * rad * 0.52f
            val halfL = rad * stretch
            val halfW = rad * 1.04f
            val x0 = cx - sx * halfL - px * halfW; val z0 = cz - sz * halfL - pz * halfW
            val x1 = cx + sx * halfL - px * halfW; val z1 = cz + sz * halfL - pz * halfW
            val x2 = cx + sx * halfL + px * halfW; val z2 = cz + sz * halfL + pz * halfW
            val x3 = cx - sx * halfL + px * halfW; val z3 = cz - sz * halfL + pz * halfW
            if ((abs(x0) < 72.5f && abs(z0) < 62.5f) || (abs(x1) < 72.5f && abs(z1) < 62.5f) ||
                (abs(x2) < 72.5f && abs(z2) < 62.5f) || (abs(x3) < 72.5f && abs(z3) < 62.5f)
            ) return
            val y0 = WorldGeography.renderedTerrainY(x0, z0) + 0.12f
            val y1 = WorldGeography.renderedTerrainY(x1, z1) + 0.12f
            val y2 = WorldGeography.renderedTerrainY(x2, z2) + 0.12f
            val y3 = WorldGeography.renderedTerrainY(x3, z3) + 0.12f
            ensureShadow(30)
            fun emit(vx: Float, vy: Float, vz: Float, u: Float, v: Float) {
                shadowData[shadowSize++] = vx; shadowData[shadowSize++] = vy; shadowData[shadowSize++] = vz
                shadowData[shadowSize++] = u; shadowData[shadowSize++] = v
            }
            emit(x0, y0, z0, -1f, -1f); emit(x1, y1, z1, 1f, -1f); emit(x2, y2, z2, 1f, 1f)
            emit(x0, y0, z0, -1f, -1f); emit(x2, y2, z2, 1f, 1f); emit(x3, y3, z3, -1f, 1f)
        }

        fun addQuadLocal(
            mat: MatId,
            ax: Float, ay: Float, az: Float, au: Float, av: Float,
            bx: Float, by: Float, bz: Float, bu: Float, bv: Float,
            cx: Float, cy: Float, cz: Float, cu: Float, cv: Float,
            dx: Float, dy: Float, dz: Float, du: Float, dv: Float,
            lr: Float = 1f, lg: Float = 1f, lb: Float = 1f,
            sa: Float = 0.82f, sb: Float = 0.82f, sc: Float = 1.02f, sd: Float = 1.02f
        ) {
            val b = bucket(mat)
            b.ensure(4, 6)
            val wax = wx(ax, az); val way = wy(ay); val waz = wz(ax, az)
            val wbx = wx(bx, bz); val wby = wy(by); val wbz = wz(bx, bz)
            val wcx = wx(cx, cz); val wcy = wy(cy); val wcz = wz(cx, cz)
            val wdx = wx(dx, dz); val wdy = wy(dy); val wdz = wz(dx, dz)
            val ux = wbx - wax; val uy = wby - way; val uz = wbz - waz
            val vx = wcx - wax; val vy = wcy - way; val vz = wcz - waz
            var nx = uy * vz - uz * vy
            var ny = uz * vx - ux * vz
            var nz = ux * vy - uy * vx
            val len = max(1e-5f, sqrt(nx * nx + ny * ny + nz * nz))
            nx /= len; ny /= len; nz /= len
            val i0 = b.pushVert(wax, way, waz, nx, ny, nz, au, av, lr * sa, lg * sa, lb * sa)
            val i1 = b.pushVert(wbx, wby, wbz, nx, ny, nz, bu, bv, lr * sb, lg * sb, lb * sb)
            val i2 = b.pushVert(wcx, wcy, wcz, nx, ny, nz, cu, cv, lr * sc, lg * sc, lb * sc)
            val i3 = b.pushVert(wdx, wdy, wdz, nx, ny, nz, du, dv, lr * sd, lg * sd, lb * sd)
            b.pushTri(i0, i1, i2)
            b.pushTri(i0, i2, i3)
        }

        fun addTriLocal(
            mat: MatId,
            ax: Float, ay: Float, az: Float, au: Float, av: Float,
            bx: Float, by: Float, bz: Float, bu: Float, bv: Float,
            cx: Float, cy: Float, cz: Float, cu: Float, cv: Float,
            lr: Float = 1f, lg: Float = 1f, lb: Float = 1f,
            sa: Float = 0.88f, sb: Float = 0.88f, sc: Float = 1.02f
        ) {
            val b = bucket(mat)
            b.ensure(3, 3)
            val wax = wx(ax, az); val way = wy(ay); val waz = wz(ax, az)
            val wbx = wx(bx, bz); val wby = wy(by); val wbz = wz(bx, bz)
            val wcx = wx(cx, cz); val wcy = wy(cy); val wcz = wz(cx, cz)
            val ux = wbx - wax; val uy = wby - way; val uz = wbz - waz
            val vx = wcx - wax; val vy = wcy - way; val vz = wcz - waz
            var nx = uy * vz - uz * vy
            var ny = uz * vx - ux * vz
            var nz = ux * vy - uy * vx
            val len = max(1e-5f, sqrt(nx * nx + ny * ny + nz * nz))
            nx /= len; ny /= len; nz /= len
            val i0 = b.pushVert(wax, way, waz, nx, ny, nz, au, av, lr * sa, lg * sa, lb * sa)
            val i1 = b.pushVert(wbx, wby, wbz, nx, ny, nz, bu, bv, lr * sb, lg * sb, lb * sb)
            val i2 = b.pushVert(wcx, wcy, wcz, nx, ny, nz, cu, cv, lr * sc, lg * sc, lb * sc)
            b.pushTri(i0, i1, i2)
        }

        // Exact architectural box matching AnnoVillageBuilder.addBox (per-face UVs & vertical AO)
        fun addBoxLocal(
            mat: MatId,
            cx: Float, cy: Float, cz: Float,
            w: Float, h: Float, d: Float,
            uScale: Float = 1f, vScale: Float = 1f,
            lr: Float = 1f, lg: Float = 1f, lb: Float = 1f,
            botAO: Float = 0.80f, topAO: Float = 1.00f,
            includeTop: Boolean = true
        ) {
            val x0 = cx - w * 0.5f; val x1 = cx + w * 0.5f
            val y0 = cy - h * 0.5f; val y1 = cy + h * 0.5f
            val z0 = cz - d * 0.5f; val z1 = cz + d * 0.5f
            // +Z front
            addQuadLocal(mat, x0, y0, z1, 0f, vScale, x1, y0, z1, uScale, vScale, x1, y1, z1, uScale, 0f, x0, y1, z1, 0f, 0f, lr, lg, lb, botAO, botAO, topAO, topAO)
            // -Z back
            addQuadLocal(mat, x1, y0, z0, 0f, vScale, x0, y0, z0, uScale, vScale, x0, y1, z0, uScale, 0f, x1, y1, z0, 0f, 0f, lr, lg, lb, botAO, botAO, topAO, topAO)
            // +X right
            addQuadLocal(mat, x1, y0, z1, 0f, vScale, x1, y0, z0, uScale, vScale, x1, y1, z0, uScale, 0f, x1, y1, z1, 0f, 0f, lr, lg, lb, botAO, botAO, topAO, topAO)
            // -X left
            addQuadLocal(mat, x0, y0, z0, 0f, vScale, x0, y0, z1, uScale, vScale, x0, y1, z1, uScale, 0f, x0, y1, z0, 0f, 0f, lr, lg, lb, botAO, botAO, topAO, topAO)
            if (includeTop) {
                addQuadLocal(mat, x0, y1, z1, 0f, vScale, x1, y1, z1, uScale, vScale, x1, y1, z0, uScale, 0f, x0, y1, z0, 0f, 0f, lr, lg, lb, topAO, topAO, topAO, topAO)
            }
        }

        // Architectural Anno 1800 pitched gable roof (shingled UVs + optional pale-stone gable coping parapet + ridge beam)
        fun addGableRoofLocal(
            wallMat: MatId, roofMat: MatId,
            cx: Float, yBase: Float, cz: Float,
            w: Float, d: Float, roofH: Float,
            overhang: Float = 0.28f,
            alongZ: Boolean = true,
            stoneParapet: Boolean = false
        ) {
            val trimMat = if (stoneParapet) MatId.STONE_LIGHT else MatId.TIMBER_DARK
            val bargeThick = if (stoneParapet) 0.16f else 0.10f
            val parapetLift = if (stoneParapet) 0.08f else 0f

            if (alongZ) {
                val hw = w * 0.5f; val hd = d * 0.5f
                val xL = cx - hw - overhang; val xR = cx + hw + overhang
                val z0 = cz - hd - overhang; val z1 = cz + hd + overhang
                val yEave = yBase - overhang * (roofH / max(0.2f, hw)) * 0.48f
                val yTop = yBase + roofH
                val uTiles = max(1f, (d + overhang * 2f) * 0.52f)
                val vTiles = max(1f, hypot(hw + overhang, roofH) * 0.64f)

                // Left & right pitched shingled slopes
                addQuadLocal(roofMat, xL, yEave, z0, 0f, vTiles, xL, yEave, z1, uTiles, vTiles, cx, yTop, z1, uTiles, 0f, cx, yTop, z0, 0f, 0f, sa = 0.84f, sb = 0.84f, sc = 1.05f, sd = 1.05f)
                addQuadLocal(roofMat, xR, yEave, z1, 0f, vTiles, xR, yEave, z0, uTiles, vTiles, cx, yTop, z0, uTiles, 0f, cx, yTop, z1, 0f, 0f, sa = 0.84f, sb = 0.84f, sc = 1.05f, sd = 1.05f)

                // Front (+Z) & back (-Z) gable end wall triangles
                addTriLocal(wallMat, cx - hw, yBase, cz + hd, 0f, 0.44f, cx + hw, yBase, cz + hd, 1f, 0.44f, cx, yTop - 0.04f, cz + hd, 0.5f, 0f, sa = 0.94f, sb = 0.94f, sc = 0.82f)
                addTriLocal(wallMat, cx + hw, yBase, cz - hd, 0f, 0.44f, cx - hw, yBase, cz - hd, 1f, 0.44f, cx, yTop - 0.04f, cz - hd, 0.5f, 0f, sa = 0.94f, sb = 0.94f, sc = 0.82f)

                // Pale-stone parapet coping / timber bargeboards along front & back gable edges
                val yEaveTop = yEave + parapetLift
                val yPeakTop = yTop + parapetLift
                addQuadLocal(trimMat, xL, yEave - bargeThick, z1, 0f, 1f, cx, yTop - bargeThick, z1, 1f, 1f, cx, yPeakTop, z1, 1f, 0f, xL, yEaveTop, z1, 0f, 0f, sa = 0.82f, sb = 0.90f, sc = 1.00f, sd = 0.94f)
                addQuadLocal(trimMat, cx, yTop - bargeThick, z1, 0f, 1f, xR, yEave - bargeThick, z1, 1f, 1f, xR, yEaveTop, z1, 1f, 0f, cx, yPeakTop, z1, 0f, 0f, sa = 0.90f, sb = 0.82f, sc = 0.94f, sd = 1.00f)
                addQuadLocal(trimMat, xR, yEave - bargeThick, z0, 0f, 1f, cx, yTop - bargeThick, z0, 1f, 1f, cx, yPeakTop, z0, 1f, 0f, xR, yEaveTop, z0, 0f, 0f, sa = 0.82f, sb = 0.90f, sc = 1.00f, sd = 0.94f)
                addQuadLocal(trimMat, cx, yTop - bargeThick, z0, 0f, 1f, xL, yEave - bargeThick, z0, 1f, 1f, xL, yEaveTop, z0, 1f, 0f, cx, yPeakTop, z0, 0f, 0f, sa = 0.90f, sb = 0.82f, sc = 0.94f, sd = 1.00f)

                if (stoneParapet) {
                    val capD = 0.14f
                    for (zCap in floatArrayOf(z1, z0)) {
                        val zIn = if (zCap > cz) zCap - capD else zCap + capD
                        val zA = kotlin.math.min(zCap, zIn); val zB = max(zCap, zIn)
                        addQuadLocal(MatId.STONE_LIGHT, xL, yEaveTop, zB, 0f, 1f, cx, yPeakTop, zB, 1f, 1f, cx, yPeakTop, zA, 1f, 0f, xL, yEaveTop, zA, 0f, 0f, sa = 0.96f, sb = 1.04f, sc = 1.04f, sd = 0.96f)
                        addQuadLocal(MatId.STONE_LIGHT, cx, yPeakTop, zB, 0f, 1f, xR, yEaveTop, zB, 1f, 1f, xR, yEaveTop, zA, 1f, 0f, cx, yPeakTop, zA, 0f, 0f, sa = 1.04f, sb = 0.96f, sc = 0.96f, sd = 1.04f)
                    }
                }

                // Ridge cap beam along roof apex
                addBoxLocal(trimMat, cx, yTop + 0.03f, cz, 0.16f, 0.14f, d + overhang * 2.08f, botAO = 0.84f, topAO = 1.02f)
            } else {
                val hw = w * 0.5f; val hd = d * 0.5f
                val x0 = cx - hw - overhang; val x1 = cx + hw + overhang
                val zF = cz + hd + overhang; val zB = cz - hd - overhang
                val yEave = yBase - overhang * (roofH / max(0.2f, hd)) * 0.48f
                val yTop = yBase + roofH
                val uTiles = max(1f, (w + overhang * 2f) * 0.52f)
                val vTiles = max(1f, hypot(hd + overhang, roofH) * 0.64f)

                // Front (+Z) & back (-Z) pitched shingled slopes
                addQuadLocal(roofMat, x0, yEave, zF, 0f, vTiles, x1, yEave, zF, uTiles, vTiles, x1, yTop, cz, uTiles, 0f, x0, yTop, cz, 0f, 0f, sa = 0.84f, sb = 0.84f, sc = 1.05f, sd = 1.05f)
                addQuadLocal(roofMat, x1, yEave, zB, 0f, vTiles, x0, yEave, zB, uTiles, vTiles, x0, yTop, cz, uTiles, 0f, x1, yTop, cz, 0f, 0f, sa = 0.84f, sb = 0.84f, sc = 1.05f, sd = 1.05f)

                // Left (-X) & right (+X) gable end wall triangles
                addTriLocal(wallMat, cx - hw, yBase, cz - hd, 0f, 0.44f, cx - hw, yBase, cz + hd, 1f, 0.44f, cx - hw, yTop - 0.04f, cz, 0.5f, 0f, sa = 0.94f, sb = 0.94f, sc = 0.82f)
                addTriLocal(wallMat, cx + hw, yBase, cz + hd, 0f, 0.44f, cx + hw, yBase, cz - hd, 1f, 0.44f, cx + hw, yTop - 0.04f, cz, 0.5f, 0f, sa = 0.94f, sb = 0.94f, sc = 0.82f)

                // Pale-stone parapet coping / timber bargeboards along left & right gable edges
                val yEaveTop = yEave + parapetLift
                val yPeakTop = yTop + parapetLift
                addQuadLocal(trimMat, x0, yEave - bargeThick, zB, 0f, 1f, x0, yTop - bargeThick, cz, 1f, 1f, x0, yPeakTop, cz, 1f, 0f, x0, yEaveTop, zB, 0f, 0f, sa = 0.82f, sb = 0.90f, sc = 1.00f, sd = 0.94f)
                addQuadLocal(trimMat, x0, yTop - bargeThick, cz, 0f, 1f, x0, yEave - bargeThick, zF, 1f, 1f, x0, yEaveTop, zF, 1f, 0f, x0, yPeakTop, cz, 0f, 0f, sa = 0.90f, sb = 0.82f, sc = 0.94f, sd = 1.00f)
                addQuadLocal(trimMat, x1, yEave - bargeThick, zF, 0f, 1f, x1, yTop - bargeThick, cz, 1f, 1f, x1, yPeakTop, cz, 1f, 0f, x1, yEaveTop, zF, 0f, 0f, sa = 0.82f, sb = 0.90f, sc = 1.00f, sd = 0.94f)
                addQuadLocal(trimMat, x1, yTop - bargeThick, cz, 0f, 1f, x1, yEave - bargeThick, zB, 1f, 1f, x1, yEaveTop, zB, 1f, 0f, x1, yPeakTop, cz, 0f, 0f, sa = 0.90f, sb = 0.82f, sc = 0.94f, sd = 1.00f)

                if (stoneParapet) {
                    val capW = 0.14f
                    for (xCap in floatArrayOf(x0, x1)) {
                        val xIn = if (xCap > cx) xCap - capW else xCap + capW
                        val xA = kotlin.math.min(xCap, xIn); val xB = max(xCap, xIn)
                        addQuadLocal(MatId.STONE_LIGHT, xA, yEaveTop, zF, 0f, 1f, xB, yEaveTop, zF, 1f, 1f, xB, yPeakTop, cz, 1f, 0f, xA, yPeakTop, cz, 0f, 0f, sa = 0.96f, sb = 0.96f, sc = 1.04f, sd = 1.04f)
                        addQuadLocal(MatId.STONE_LIGHT, xB, yEaveTop, zB, 0f, 1f, xA, yEaveTop, zB, 1f, 1f, xA, yPeakTop, cz, 1f, 0f, xB, yPeakTop, cz, 0f, 0f, sa = 0.96f, sb = 0.96f, sc = 1.04f, sd = 1.04f)
                    }
                }

                // Ridge cap beam along roof apex
                addBoxLocal(trimMat, cx, yTop + 0.03f, cz, w + overhang * 2.08f, 0.14f, 0.16f, botAO = 0.84f, topAO = 1.02f)
            }
        }

        fun addCylinderLocal(
            mat: MatId,
            cx: Float, y0: Float, cz: Float,
            rBot: Float, rTop: Float, h: Float,
            segs: Int = 8,
            uScale: Float = 2f, vScale: Float = 1.5f,
            lr: Float = 1f, lg: Float = 1f, lb: Float = 1f,
            capTop: Boolean = true,
            botAO: Float = 0.78f, topAO: Float = 1.02f
        ) {
            val b = bucket(mat)
            val y1 = y0 + h
            b.ensure((segs + 1) * 2 + if (capTop) segs + 2 else 0, segs * 6 + if (capTop) segs * 3 else 0)
            val base = b.vertCount
            for (i in 0..segs) {
                val t = i.toFloat() / segs
                val a = t * TWO_PI
                val c = cos(a); val s = sin(a)
                val nx = wnx(c, s); val nz = wnz(c, s)
                b.pushVert(wx(cx + c * rBot, cz + s * rBot), wy(y0), wz(cx + c * rBot, cz + s * rBot), nx, 0.06f, nz, t * uScale, vScale, lr * botAO, lg * botAO, lb * botAO)
                b.pushVert(wx(cx + c * rTop, cz + s * rTop), wy(y1), wz(cx + c * rTop, cz + s * rTop), nx, 0.06f, nz, t * uScale, 0f, lr * topAO, lg * topAO, lb * topAO)
            }
            for (i in 0 until segs) {
                val b0 = base + i * 2
                val t0 = b0 + 1
                val b1 = b0 + 2
                val t1 = b0 + 3
                b.pushTri(b0, t1, b1)
                b.pushTri(b0, t0, t1)
            }
            if (capTop && rTop > 0.01f) {
                val center = b.pushVert(wx(cx, cz), wy(y1), wz(cx, cz), 0f, 1f, 0f, 0.5f, 0.5f, lr * topAO, lg * topAO, lb * topAO)
                val ringStart = b.vertCount
                for (i in 0..segs) {
                    val a = (i.toFloat() / segs) * TWO_PI
                    val c = cos(a); val s = sin(a)
                    b.pushVert(wx(cx + c * rTop, cz + s * rTop), wy(y1), wz(cx + c * rTop, cz + s * rTop), 0f, 1f, 0f, 0.5f + c * 0.5f, 0.5f + s * 0.5f, lr * topAO, lg * topAO, lb * topAO)
                }
                for (i in 0 until segs) {
                    b.pushTri(center, ringStart + i + 1, ringStart + i)
                }
            }
        }

        fun addConeLocal(
            mat: MatId,
            cx: Float, y0: Float, cz: Float,
            radius: Float, h: Float,
            segs: Int = 8,
            lr: Float = 1f, lg: Float = 1f, lb: Float = 1f,
            botAO: Float = 0.82f, topAO: Float = 1.06f
        ) {
            val yTop = y0 + h
            for (i in 0 until segs) {
                val a0 = (i.toFloat() / segs) * TWO_PI
                val a1 = ((i + 1).toFloat() / segs) * TWO_PI
                addTriLocal(
                    mat,
                    cx + cos(a0) * radius, y0, cz + sin(a0) * radius, 0f, 1.5f,
                    cx, yTop, cz, 0.5f, 0f,
                    cx + cos(a1) * radius, y0, cz + sin(a1) * radius, 1f, 1.5f,
                    lr, lg, lb,
                    sa = botAO, sb = topAO, sc = botAO
                )
            }
        }

        fun addSmoothLobeLocal(
            mat: MatId,
            cx: Float, cy: Float, cz: Float,
            rx: Float, ry: Float, rz: Float,
            cr: Float = 1f, cg: Float = 1f, cb: Float = 1f,
            aoStrength: Float = 0.34f
        ) {
            val b = bucket(mat)
            val stride = LOBE_SEGS + 1
            val vCount = (LOBE_RINGS + 1) * stride
            b.ensure(vCount, LOBE_RINGS * LOBE_SEGS * 6)
            val base = b.vertCount
            val lr = lin(cr); val lg = lin(cg); val lb = lin(cb)
            val invRx = 1f / max(0.01f, rx)
            val invRy = 1f / max(0.01f, ry)
            val invRz = 1f / max(0.01f, rz)
            val minShade = 1f - aoStrength
            var idx = 0
            for (k in 0 until vCount) {
                val ux = LOBE_UNIT[idx++]; val uy = LOBE_UNIT[idx++]; val uz = LOBE_UNIT[idx++]
                val u = LOBE_UNIT[idx++]; val v = LOBE_UNIT[idx++]
                var nx = ux * invRx; var ny = uy * invRy; var nz = uz * invRz
                val invLen = 1f / max(1e-5f, sqrt(nx * nx + ny * ny + nz * nz))
                nx *= invLen; ny *= invLen; nz *= invLen
                val shade = (minShade + aoStrength * (ny * 0.5f + 0.5f)).coerceIn(0.54f, 1.10f)
                b.pushVert(
                    wx(cx + ux * rx, cz + uz * rz), wy(cy + uy * ry), wz(cx + ux * rx, cz + uz * rz),
                    wnx(nx, nz), ny, wnz(nx, nz),
                    u, v,
                    lr * shade, lg * shade, lb * shade
                )
            }
            for (r in 0 until LOBE_RINGS) {
                val rowA = base + r * stride
                val rowB = base + (r + 1) * stride
                for (s in 0 until LOBE_SEGS) {
                    val ia = rowA + s; val ib = rowB + s; val ic = rowB + s + 1; val id = rowA + s + 1
                    if (r < LOBE_RINGS - 1) b.pushTri(ia, ic, ib)
                    if (r > 0) b.pushTri(ia, id, ic)
                }
            }
        }

        /** Smooth organic rainforest foliage / moss-vine mound rendered with the photorealistic AMAZON_CANOPY PBR texture. */
        fun addAmazonCanopyLobeLocal(
            cx: Float, cy: Float, cz: Float,
            rx: Float, ry: Float, rz: Float,
            cr: Float = 0.72f, cg: Float = 1.00f, cb: Float = 0.62f,
            aoStrength: Float = 0.36f
        ) {
            val b = amazonCanopyBucket()
            val stride = LOBE_SEGS + 1
            val vCount = (LOBE_RINGS + 1) * stride
            b.ensure(vCount, LOBE_RINGS * LOBE_SEGS * 6)
            val base = b.vertCount
            val lr = lin(cr); val lg = lin(cg); val lb = lin(cb)
            val invRx = 1f / max(0.01f, rx)
            val invRy = 1f / max(0.01f, ry)
            val invRz = 1f / max(0.01f, rz)
            val minShade = 1f - aoStrength
            var idx = 0
            for (k in 0 until vCount) {
                val ux = LOBE_UNIT[idx++]; val uy = LOBE_UNIT[idx++]; val uz = LOBE_UNIT[idx++]
                val u = LOBE_UNIT[idx++]; val v = LOBE_UNIT[idx++]
                var nx = ux * invRx; var ny = uy * invRy; var nz = uz * invRz
                val invLen = 1f / max(1e-5f, sqrt(nx * nx + ny * ny + nz * nz))
                nx *= invLen; ny *= invLen; nz *= invLen
                val shade = (minShade + aoStrength * (ny * 0.5f + 0.5f)).coerceIn(0.50f, 1.12f)
                b.pushVert(
                    wx(cx + ux * rx, cz + uz * rz), wy(cy + uy * ry), wz(cx + ux * rx, cz + uz * rz),
                    wnx(nx, nz), ny, wnz(nx, nz),
                    u * 2.0f, v * 2.0f,
                    lr * shade, lg * shade, lb * shade
                )
            }
            for (r in 0 until LOBE_RINGS) {
                val rowA = base + r * stride
                val rowB = rowA + stride
                for (s in 0 until LOBE_SEGS) {
                    val a0 = rowA + s; val a1 = a0 + 1
                    val b0 = rowB + s; val b1 = b0 + 1
                    b.pushTri(a0, b0, a1)
                    b.pushTri(a1, b0, b1)
                }
            }
        }

        private val surfScratch = FloatArray(4)

        /**
         * Evaluates the EXACT rendered terrain triangle height & surface normal from
         * WorldGeography's cached 4-tier height grids with zero per-vertex allocation.
         */
        private fun sampleRenderedTerrainSurface(px: Float, pz: Float): FloatArray {
            WorldGeography.renderedTerrainSurface(px, pz, surfScratch)
            return surfScratch
        }

        /**
         * Ground-conforming textured strip (stone plazas, plowed fields, golden wheat!)
         */
        fun addGroundPatch(
            mat: MatId,
            cx: Float, cz: Float,
            w: Float, d: Float,
            rot: Float,
            r: Float, g: Float, bCol: Float,
            uRepeat: Float, vRepeat: Float,
            yLift: Float = 0.18f,
            subDivX: Int = 4, subDivZ: Int = 4,
            usePlowedSoil: Boolean = false
        ) {
            val cs = cos(rot); val sn = sin(rot)
            fun pWx(lx: Float, lz: Float) = cx + lx * cs - lz * sn
            fun pWz(lx: Float, lz: Float) = cz + lx * sn + lz * cs
            val vx = subDivX + 1; val vz = subDivZ + 1
            val b = if (usePlowedSoil) plowedBucket() else bucket(mat)
            b.ensure(vx * vz, subDivX * subDivZ * 6)
            val base = b.vertCount
            val lr = lin(r); val lg = lin(g); val lb = lin(bCol)
            for (iz in 0 until vz) {
                val tz = iz.toFloat() / subDivZ
                val lz = (tz - 0.5f) * d
                for (ix in 0 until vx) {
                    val tx = ix.toFloat() / subDivX
                    val lx = (tx - 0.5f) * w
                    val px = pWx(lx, lz); val pz = pWz(lx, lz)
                    val s = WorldGeography.sampleTerrain(px, pz)
                    val effY = if (mat == MatId.STONE_LIGHT) {
                        val surf = sampleRenderedTerrainSurface(px, pz)
                        val roadTierLift = when {
                            abs(px) < 600f && abs(pz) < 600f -> 0.20f
                            abs(px) < 2400f && abs(pz) < 2400f -> 0.48f
                            else -> 0.92f
                        }
                        max(surf[0], s.height) + max(yLift, roadTierLift + 0.04f)
                    } else {
                        s.height + yLift
                    }
                    val shade = if (usePlowedSoil || mat == MatId.WHEAT_GOLD || mat == MatId.WHEAT_BED || mat == MatId.CROP_SOIL) 1.0f else (0.94f + 0.10f * (((ix + iz) % 2).toFloat()))
                    b.pushVert(
                        px, effY, pz,
                        0f, 1f, 0f,
                        tx * uRepeat, tz * vRepeat,
                        lr * shade, lg * shade, lb * shade
                    )
                }
            }
            for (iz in 0 until subDivZ) {
                for (ix in 0 until subDivX) {
                    val i00 = base + iz * vx + ix
                    val i10 = i00 + 1
                    val i01 = i00 + vx
                    val i11 = i01 + 1
                    b.pushTri(i00, i01, i11)
                    b.pushTri(i00, i11, i10)
                }
            }
        }

        /**
         * Precision terrain-hugging realistic dirt road strip with exact rendered-mesh height & normal
         * sampling, fine lateral/longitudinal subdivision, water avoidance, and smooth feathered ends.
         */
        fun addDirtRoadStrip(
            x1: Float, z1: Float,
            x2: Float, z2: Float,
            width: Float,
            fadeStart: Boolean = true,
            fadeEnd: Boolean = true
        ) {
            val dx = x2 - x1; val dz = z2 - z1
            val len = hypot(dx, dz)
            if (len < 1f) return
            val dirX = dx / len; val dirZ = dz / len
            val perpX = -dirZ; val perpZ = dirX

            val totalW = width * 1.24f
            val stepLen = max(2.5f, width * 0.65f)
            val subDivX = (len / stepLen).toInt().coerceIn(14, 56)
            val subDivZ = 4
            val vx = subDivX + 1; val vz = subDivZ + 1
            val uRepeat = max(1.0f, len / (totalW * 1.25f))
            val fadeLen = minOf(len * 0.34f, totalW * 1.35f)

            val b = dirtRoadBucket()
            b.ensure(vx * vz, subDivX * subDivZ * 6)
            val base = b.vertCount
            val validVert = BooleanArray(vx * vz)

            for (iz in 0 until vz) {
                val tz = iz.toFloat() / subDivZ // 0..1 across road width
                val lat = (tz - 0.5f) * totalW
                for (ix in 0 until vx) {
                    val tx = ix.toFloat() / subDivX // 0..1 along road length
                    val distAlong = tx * len
                    val px = x1 + dirX * distAlong + perpX * lat
                    val pz = z1 + dirZ * distAlong + perpZ * lat

                    val geo = WorldGeography.sampleTerrain(px, pz)
                    val surf = sampleRenderedTerrainSurface(px, pz)
                    val inLockedCore = abs(px) < 72.0f && abs(pz) < 62.0f
                    val dry = geo.waterDepth <= 0f && !inLockedCore

                    var endFade = 1f
                    if (fadeStart) endFade = minOf(endFade, (distAlong / max(0.5f, fadeLen)).coerceIn(0f, 1f))
                    if (fadeEnd) endFade = minOf(endFade, ((len - distAlong) / max(0.5f, fadeLen)).coerceIn(0f, 1f))
                    if (!dry) endFade = 0f

                    validVert[iz * vx + ix] = dry
                    val yLift = when {
                        abs(px) < 600f && abs(pz) < 600f -> 0.20f
                        abs(px) < 2400f && abs(pz) < 2400f -> 0.48f
                        else -> 0.92f
                    }
                    val groundY = max(surf[0], geo.height)
                    b.pushVert(
                        px, groundY + yLift, pz,
                        surf[1], surf[2], surf[3],
                        tx * uRepeat, tz,
                        endFade, 1f, 1f
                    )
                }
            }
            for (iz in 0 until subDivZ) {
                for (ix in 0 until subDivX) {
                    val i00 = iz * vx + ix
                    val i10 = i00 + 1
                    val i01 = i00 + vx
                    val i11 = i01 + 1
                    if (validVert[i00] || validVert[i10] || validVert[i01] || validVert[i11]) {
                        b.pushTri(base + i00, base + i01, base + i11)
                        b.pushTri(base + i00, base + i11, base + i10)
                    }
                }
            }
        }

        /**
         * Continuous smooth cubic-Bezier terrain-hugging dirt highway strip.
         * Supports seamless zero-gap bridging directly out of the central village exits
         * (smoothly ramping yLift from 0.036f inside the flat village basin to tier-scaled terrain lift)
         * and automatically splits long regional highways into tightly bounded chunks for crisp frustum culling.
         */
        fun addCurvedDirtRoad(
            x0: Float, z0: Float,
            cx1: Float, cz1: Float,
            cx2: Float, cz2: Float,
            x3: Float, z3: Float,
            widthStart: Float,
            widthEnd: Float = widthStart,
            fadeStart: Boolean = false,
            fadeEnd: Boolean = false,
            allowLockedCoreBridge: Boolean = false,
            maxStepLen: Float = 16.0f
        ) {
            // Estimate curve arc length with 24 samples
            fun evalX(t: Float): Float {
                val u = 1f - t
                return u * u * u * x0 + 3f * u * u * t * cx1 + 3f * u * t * t * cx2 + t * t * t * x3
            }
            fun evalZ(t: Float): Float {
                val u = 1f - t
                return u * u * u * z0 + 3f * u * u * t * cz1 + 3f * u * t * t * cz2 + t * t * t * z3
            }
            fun evalTanX(t: Float): Float {
                val u = 1f - t
                return 3f * u * u * (cx1 - x0) + 6f * u * t * (cx2 - cx1) + 3f * t * t * (x3 - cx2)
            }
            fun evalTanZ(t: Float): Float {
                val u = 1f - t
                return 3f * u * u * (cz1 - z0) + 6f * u * t * (cz2 - cz1) + 3f * t * t * (z3 - cz2)
            }

            var approxLen = 0f
            var prevX = x0; var prevZ = z0
            for (k in 1..24) {
                val t = k / 24f
                val nx = evalX(t); val nz = evalZ(t)
                approxLen += hypot(nx - prevX, nz - prevZ)
                prevX = nx; prevZ = nz
            }
            if (approxLen < 1f) return

            val avgW = (widthStart + widthEnd) * 0.5f
            val stepLen = if (!WorldGeography.hasLockedCentralVillage) {
                maxStepLen
            } else {
                minOf(maxStepLen, max(2.2f, avgW * 0.65f))
            }
            val maxStepsCap = if (!WorldGeography.hasLockedCentralVillage) 480 else 220
            val totalSteps = (approxLen / stepLen).toInt().coerceIn(16, maxStepsCap)
            val subDivZ = 4
            val vz = subDivZ + 1

            // Precompute center polyline points, cumulative arc distance & smooth U coordinates
            val ptsX = FloatArray(totalSteps + 1)
            val ptsZ = FloatArray(totalSteps + 1)
            val tanX = FloatArray(totalSteps + 1)
            val tanZ = FloatArray(totalSteps + 1)
            val cumDist = FloatArray(totalSteps + 1)
            val cumU = FloatArray(totalSteps + 1)
            val widthAt = FloatArray(totalSteps + 1)

            for (i in 0..totalSteps) {
                val t = i.toFloat() / totalSteps
                val px = evalX(t); val pz = evalZ(t)
                var tx = evalTanX(t); var tz = evalTanZ(t)
                val tLen = max(1e-4f, hypot(tx, tz))
                tx /= tLen; tz /= tLen
                ptsX[i] = px; ptsZ[i] = pz
                tanX[i] = tx; tanZ[i] = tz
                val wMul = if (allowLockedCoreBridge) {
                    val bBlend = (t * 4f).coerceIn(0f, 1f)
                    1.18f + (1.24f - 1.18f) * bBlend
                } else {
                    1.24f
                }
                val w = (widthStart + (widthEnd - widthStart) * t) * wMul
                widthAt[i] = w
                if (i > 0) {
                    val seg = hypot(px - ptsX[i - 1], pz - ptsZ[i - 1])
                    cumDist[i] = cumDist[i - 1] + seg
                    cumU[i] = cumU[i - 1] + seg / max(0.5f, w * 1.18f)
                }
            }
            val fullLen = max(1f, cumDist[totalSteps])
            val fadeLenStart = minOf(fullLen * 0.30f, widthAt[0] * 1.35f)
            val fadeLenEnd = minOf(fullLen * 0.30f, widthAt[totalSteps] * 1.35f)

            // Emit in sequential chunks of <= 36 steps with exact shared end vertices for tight frustum culling
            val chunkStepMax = 36
            var stepStart = 0
            while (stepStart < totalSteps) {
                val stepEnd = minOf(totalSteps, stepStart + chunkStepMax)
                val subSteps = stepEnd - stepStart
                val vx = subSteps + 1
                val b = dirtRoadBucket()
                b.ensure(vx * vz, subSteps * subDivZ * 6)
                val base = b.vertCount
                val validVert = BooleanArray(vx * vz)

                for (iz in 0 until vz) {
                    val tzLat = iz.toFloat() / subDivZ // 0..1 across road width
                    for (ix in 0 until vx) {
                        val si = stepStart + ix
                        val perpX = -tanZ[si]
                        val perpZ = tanX[si]
                        val lat = (tzLat - 0.5f) * widthAt[si]
                        val px = ptsX[si] + perpX * lat
                        val pz = ptsZ[si] + perpZ * lat

                        val geo = WorldGeography.sampleTerrain(px, pz)
                        val surf = sampleRenderedTerrainSurface(px, pz)
                        val inLockedCore = abs(px) < 72.0f && abs(pz) < 62.0f
                        val blockedByCore = !allowLockedCoreBridge && inLockedCore
                        val dry = geo.waterDepth <= 0f && !blockedByCore

                        val dAlong = cumDist[si]
                        var endFade = 1f
                        if (fadeStart) endFade = minOf(endFade, (dAlong / max(0.5f, fadeLenStart)).coerceIn(0f, 1f))
                        if (fadeEnd) endFade = minOf(endFade, ((fullLen - dAlong) / max(0.5f, fadeLenEnd)).coerceIn(0f, 1f))
                        if (!dry) endFade = 0f

                        validVert[iz * vx + ix] = dry

                        val tierLift = when {
                            abs(px) < 600f && abs(pz) < 600f -> 0.20f
                            abs(px) < 2400f && abs(pz) < 2400f -> 0.48f
                            else -> 0.92f
                        }
                        val terrainY = max(surf[0], geo.height)
                        val finalY: Float
                        if (allowLockedCoreBridge) {
                            // Smoothly ramp from exact village road plane (y = 0.036) to outer terrain height + lift
                            val overX = max(0f, abs(px) - 72.0f)
                            val overZ = max(0f, abs(pz) - 62.0f)
                            val overDist = hypot(overX, overZ)
                            val tOut = (overDist / 14.0f).coerceIn(0f, 1f)
                            val sOut = tOut * tOut * (3f - 2f * tOut)
                            val yFlat = 0.036f
                            val yOuter = terrainY + tierLift
                            finalY = yFlat + (yOuter - yFlat) * sOut
                        } else {
                            finalY = terrainY + tierLift
                        }

                        val ny = if (allowLockedCoreBridge && inLockedCore) 1f else surf[2]
                        val nx = if (allowLockedCoreBridge && inLockedCore) 0f else surf[1]
                        val nz = if (allowLockedCoreBridge && inLockedCore) 0f else surf[3]

                        b.pushVert(
                            px, finalY, pz,
                            nx, ny, nz,
                            cumU[si], tzLat,
                            endFade, 1f, 1f
                        )
                    }
                }
                for (iz in 0 until subDivZ) {
                    for (ix in 0 until subSteps) {
                        val i00 = iz * vx + ix
                        val i10 = i00 + 1
                        val i01 = i00 + vx
                        val i11 = i01 + 1
                        if (validVert[i00] || validVert[i10] || validVert[i01] || validVert[i11]) {
                            b.pushTri(base + i00, base + i01, base + i11)
                            b.pushTri(base + i00, base + i11, base + i10)
                        }
                    }
                }
                if (totalSteps > chunkStepMax) {
                    flushDirtRoadChunk()
                }
                stepStart = stepEnd
            }
        }

        /**
         * Fast indexed world-space 5-sided cone for dense 3D wheat sheaves & leafy potato plants
         * matching AnnoVillageBuilder.buildWheatField() & buildPotatoField() silhouette and shading.
         */
        fun addIndexedPlantConeWorld(
            mat: MatId,
            px: Float, py: Float, pz: Float,
            radius: Float, h: Float,
            angleOffset: Float,
            lr: Float, lg: Float, lb: Float,
            botAO: Float, topAO: Float,
            leanX: Float = 0f, leanZ: Float = 0f
        ) {
            val segs = if (mat == MatId.WHEAT_GOLD) 4 else 5
            val b = bucket(mat)
            b.ensure(segs + 1, segs * 3)
            val tip = b.pushVert(px + leanX, py + h, pz + leanZ, 0f, 1f, 0f, 0.5f, 0f, lr * topAO, lg * topAO, lb * topAO)
            val ringBase = b.vertCount
            val slopeY = radius / max(0.05f, hypot(radius, h))
            val slopeR = h / max(0.05f, hypot(radius, h))
            for (i in 0 until segs) {
                val a = angleOffset + (i.toFloat() / segs) * TWO_PI
                val c = cos(a); val s = sin(a)
                val u = if (i % 2 == 0) 0f else 1f
                b.pushVert(
                    px + c * radius, py, pz + s * radius,
                    c * slopeR, slopeY, s * slopeR,
                    u, 1f,
                    lr * botAO, lg * botAO, lb * botAO
                )
            }
            for (i in 0 until segs) {
                val v0 = ringBase + i
                val v1 = ringBase + ((i + 1) % segs)
                b.pushTri(v0, tip, v1)
            }
        }

        // =========================================================================
        // AUTHENTIC LOCKED-VILLAGE ANNO 1800 ELEMENTS (REPLICATED ACROSS THE WORLD)
        // =========================================================================

        /** Photorealistic Anno 1800 European Worker Residence / Farmer Cottage matching the reference screenshot. */
        fun addAnnoTownhouse(
            x: Float, z: Float, rotY: Float, scale: Float,
            w: Float, d: Float, stories: Int,
            wallMat: MatId, roofMat: MatId,
            flatOasis: Boolean = false
        ) {
            if (abs(x) < 76f && abs(z) < 66f) return
            val s = WorldGeography.sampleTerrain(x, z)
            if (s.waterDepth > 0f || s.height < 0.2f) return
            setTransform(x, s.height, z, rotY, scale)

            val wallH = if (stories >= 3) 2.90f else 2.08f
            val roofH = if (stories >= 3) 1.56f else 1.24f
            val sink = 0.55f // Sink stone plinth cleanly into hillsides
            val isWorkerMasonry = (wallMat == MatId.WALL_BRICK || wallMat == MatId.WALL_CREAM || wallMat == MatId.STONE_LIGHT)

            // 1. Cut-stone ashlar foundation plinth (MatId.STONE_LIGHT)
            addBoxLocal(MatId.STONE_LIGHT, 0f, (0.34f - sink) * 0.5f, 0f, w + 0.18f, 0.34f + sink, d + 0.18f, uScale = 1.6f, vScale = 0.5f, botAO = 0.72f, topAO = 0.96f)

            // 2. Main house facade (weathered red-brown brick, stone-plaster, or half-timber with 6-pane sash windows)
            addBoxLocal(wallMat, 0f, 0.34f + wallH * 0.5f, 0f, w, wallH, d, uScale = 1.0f, vScale = if (stories >= 3) 1.32f else 1.0f, botAO = 0.78f, topAO = 0.98f, includeTop = false)

            // 3. Stone string-course / timber cornice trim
            val trimMat = if (isWorkerMasonry) MatId.STONE_LIGHT else MatId.TIMBER_DARK
            addBoxLocal(trimMat, 0f, 0.34f + wallH * 0.52f, 0f, w + 0.08f, 0.09f, d + 0.08f)

            // 4. Dark timber entrance door + stone lintel & threshold step
            addBoxLocal(MatId.STONE_LIGHT, 0f, 0.22f, d * 0.5f + 0.12f, 0.86f, 0.20f, 0.30f)
            addBoxLocal(MatId.TIMBER_DARK, 0f, 0.84f, d * 0.5f + 0.02f, 0.48f, 1.00f, 0.08f, botAO = 0.78f, topAO = 0.96f)
            addBoxLocal(MatId.STONE_LIGHT, 0f, 1.38f, d * 0.5f + 0.04f, 0.74f, 0.14f, 0.14f)

            val yRoof = 0.34f + wallH
            if (flatOasis) {
                // Warm Mediterranean/oasis plaster roof terrace + verdigris copper dome cupola
                addBoxLocal(MatId.STONE_LIGHT, 0f, yRoof + 0.10f, 0f, w + 0.16f, 0.20f, d + 0.16f)
                addBoxLocal(roofMat, 0f, yRoof + 0.20f, 0f, w - 0.14f, 0.08f, d - 0.14f)
                addSmoothLobeLocal(MatId.ROOF_COPPER, 0f, yRoof + 0.22f, 0f, w * 0.32f, 0.68f, d * 0.32f, 0.96f, 0.98f, 0.96f)
            } else {
                // 5. Steep pitched Anno 1800 gable roof with pale-stone coping parapets on worker houses
                val eaveFront = (stories >= 3 && ((x.toInt() + z.toInt()) and 1) == 0)
                addGableRoofLocal(
                    wallMat, roofMat, 0f, yRoof, 0f, w, d, roofH,
                    overhang = if (isWorkerMasonry) 0.20f else 0.28f,
                    alongZ = !eaveFront,
                    stoneParapet = isWorkerMasonry
                )

                // 6. Signature multi-volume Anno 1800 rear/side annex wing or attic roof dormer
                if (stories >= 3) {
                    val dormMat = if (wallMat == MatId.WALL_BRICK) MatId.WALL_CREAM else wallMat
                    if (eaveFront) {
                        // Projecting front cross-gable attic wing
                        addBoxLocal(dormMat, 0f, yRoof + 0.28f, d * 0.34f, w * 0.44f, 0.62f, d * 0.40f)
                        addGableRoofLocal(dormMat, roofMat, 0f, yRoof + 0.58f, d * 0.34f, w * 0.44f, d * 0.40f, 0.68f, overhang = 0.14f, alongZ = true, stoneParapet = isWorkerMasonry)
                    } else {
                        // Small side/rear lower kitchen extension wing
                        val extW = w * 0.56f; val extD = d * 0.44f; val extH = wallH * 0.58f
                        val extX = w * 0.5f + extW * 0.42f
                        addBoxLocal(MatId.STONE_LIGHT, extX, (0.28f - sink) * 0.5f, -d * 0.12f, extW + 0.12f, 0.28f + sink, extD + 0.12f)
                        addBoxLocal(dormMat, extX, 0.28f + extH * 0.5f, -d * 0.12f, extW, extH, extD, uScale = 0.8f, vScale = 0.8f, includeTop = false)
                        addGableRoofLocal(dormMat, roofMat, extX, 0.28f + extH, -d * 0.12f, extW, extD, 0.72f, overhang = 0.16f, alongZ = false, stoneParapet = false)
                    }
                } else if (!isWorkerMasonry) {
                    // Cozy farmer cottage wooden side shed lean-to
                    val shedX = w * 0.5f + 0.48f
                    addBoxLocal(MatId.TIMBER_BARN, shedX, 0.62f, -0.10f, 0.96f, 1.24f, d * 0.58f, uScale = 0.8f, vScale = 0.8f)
                    addGableRoofLocal(MatId.TIMBER_BARN, MatId.ROOF_BROWN, shedX, 1.24f, -0.10f, 0.96f, d * 0.58f, 0.42f, overhang = 0.12f, alongZ = true, stoneParapet = false)
                }

                // 7. Tall stepped European brick chimney with pale-stone crown & clay pot
                val chX = -w * 0.24f; val chZ = -d * 0.18f
                val chH = roofH + 0.88f
                addBoxLocal(MatId.CHIMNEY_BRICK, chX, yRoof + chH * 0.5f, chZ, 0.34f, chH, 0.34f, uScale = 0.5f, vScale = 1.4f, botAO = 0.76f, topAO = 0.98f)
                addBoxLocal(MatId.STONE_LIGHT, chX, yRoof + chH + 0.06f, chZ, 0.44f, 0.12f, 0.44f)
                addCylinderLocal(MatId.ROOF_TERRACOTTA, chX, yRoof + chH + 0.12f, chZ, 0.08f, 0.06f, 0.22f, segs = 6)
            }

            addShadow(x, z, max(w, d) * scale * 0.74f, 1.38f)
        }

        /**
         * Authentic Anno 1800 Cruciform T-Roof Slate Market Hall & Bustling Village Plaza
         * (matching the screenshot's dark charcoal-slate cruciform roof, arched timber entrance & colorful market stalls!)
         */
        fun addMarketHallAndPlaza(x: Float, z: Float, scale: Float, style: RegionStyle) {
            if (abs(x) < 82f && abs(z) < 72f) return
            val s = WorldGeography.sampleTerrain(x, z)
            if (s.waterDepth > 0f || s.height < 0.2f) return

            // Weathered limestone cobblestone market square plaza
            addGroundPatch(
                MatId.STONE_LIGHT, x, z, 13.5f * scale, 12.0f * scale, 0f,
                0.80f, 0.78f, 0.74f, 4.5f, 4.0f, yLift = 0.18f, subDivX = 3, subDivZ = 3
            )

            setTransform(x, s.height, z, 0f, scale)
            val hallWall = when (style) {
                RegionStyle.VOLCANIC -> MatId.WALL_BRICK
                RegionStyle.CANYON -> MatId.WALL_WARM
                else -> MatId.WALL_CREAM
            }
            val hallRoof = if (style == RegionStyle.OASIS) MatId.ROOF_COPPER else MatId.ROOF_SLATE
            val sink = 0.65f

            // Dressed ashlar stone foundation podium
            addBoxLocal(MatId.STONE_LIGHT, 0f, (0.46f - sink) * 0.5f, -1.75f, 7.2f, 0.46f + sink, 4.4f, uScale = 2.6f, vScale = 0.5f)
            val baseY = 0.46f

            // Main elongated Market Hall nave + steep dark-slate roof with pale-stone coping
            addBoxLocal(hallWall, 0f, baseY + 1.28f, -1.85f, 6.7f, 2.56f, 3.1f, uScale = 2.4f, vScale = 1.0f, includeTop = false)
            addBoxLocal(MatId.TIMBER_DARK, 0f, baseY + 2.52f, -1.85f, 6.82f, 0.14f, 3.22f)
            addGableRoofLocal(hallWall, hallRoof, 0f, baseY + 2.56f, -1.85f, 6.7f, 3.1f, 1.75f, overhang = 0.26f, alongZ = false, stoneParapet = true)

            // Iconic projecting front cross-gable portico with arched dark-timber Market Hall entrance
            addBoxLocal(MatId.WALL_BRICK, 0f, baseY + 1.38f, -0.55f, 2.75f, 2.76f, 2.25f, uScale = 1.2f, vScale = 1.0f, includeTop = false)
            addBoxLocal(MatId.TIMBER_DARK, 0f, baseY + 1.06f, 0.59f, 1.48f, 2.12f, 0.14f)
            addBoxLocal(MatId.STONE_LIGHT, 0f, baseY + 2.18f, 0.61f, 1.82f, 0.18f, 0.18f)
            addGableRoofLocal(MatId.WALL_BRICK, hallRoof, 0f, baseY + 2.76f, -0.55f, 2.75f, 2.25f, 1.68f, overhang = 0.24f, alongZ = true, stoneParapet = true)

            // Side arcade timber eaves awnings along the front of the market hall
            for (sx in floatArrayOf(-2.45f, 2.45f)) {
                addBoxLocal(MatId.CANVAS_COLOR, sx, baseY + 1.64f, -0.05f, 1.85f, 0.14f, 0.82f, lr = lin(0.76f), lg = lin(0.28f), lb = lin(0.22f))
                addBoxLocal(MatId.TIMBER_DARK, sx - 0.80f, baseY + 0.82f, 0.28f, 0.10f, 1.64f, 0.10f)
                addBoxLocal(MatId.TIMBER_DARK, sx + 0.80f, baseY + 0.82f, 0.28f, 0.10f, 1.64f, 0.10f)
            }

            // Central octagonal verdigris green-copper lantern belltower cupola & spire
            val cupY = baseY + 4.25f
            addCylinderLocal(MatId.STONE_LIGHT, 0f, cupY - 0.15f, -1.65f, 0.56f, 0.50f, 0.96f, segs = 8)
            addConeLocal(MatId.ROOF_COPPER, 0f, cupY + 0.78f, -1.65f, 0.62f, 1.38f, segs = 8)

            // 6 vibrant Anno 1800 open-air market stalls (crimson, teal, ochre-gold, slate-blue, forest-green, linen)
            val stallColors = arrayOf(
                floatArrayOf(0.76f, 0.24f, 0.20f),
                floatArrayOf(0.22f, 0.56f, 0.58f),
                floatArrayOf(0.88f, 0.68f, 0.24f),
                floatArrayOf(0.26f, 0.42f, 0.62f),
                floatArrayOf(0.32f, 0.52f, 0.30f),
                floatArrayOf(0.90f, 0.86f, 0.76f)
            )
            for (i in 0 until 6) {
                val col = i % 3
                val row = i / 3
                val sx = (col - 1) * 2.55f
                val sz = 1.85f + row * 2.25f
                val c = stallColors[i]
                addBoxLocal(MatId.TIMBER_BARN, sx, 0.42f, sz, 1.55f, 0.84f, 1.05f, uScale = 1f, vScale = 0.6f)
                // Colorful merchandise crates on counter
                addBoxLocal(MatId.CANVAS_COLOR, sx - 0.36f, 0.94f, sz + 0.05f, 0.56f, 0.22f, 0.58f, lr = lin(c[0] * 0.95f), lg = lin(c[1] * 0.95f), lb = lin(c[2] * 0.95f))
                addBoxLocal(MatId.CANVAS_COLOR, sx + 0.36f, 0.94f, sz + 0.05f, 0.56f, 0.22f, 0.58f, lr = lin(0.95f), lg = lin(0.76f), lb = lin(0.24f))
                addBoxLocal(MatId.TIMBER_DARK, sx - 0.70f, 0.85f, sz - 0.42f, 0.11f, 1.70f, 0.11f)
                addBoxLocal(MatId.TIMBER_DARK, sx + 0.70f, 0.85f, sz - 0.42f, 0.11f, 1.70f, 0.11f)
                addBoxLocal(MatId.TIMBER_DARK, sx - 0.70f, 0.85f, sz + 0.42f, 0.11f, 1.70f, 0.11f)
                addBoxLocal(MatId.TIMBER_DARK, sx + 0.70f, 0.85f, sz + 0.42f, 0.11f, 1.70f, 0.11f)
                // 5-stripe crisp alternating colored & cream awning roof
                for (st in 0 until 5) {
                    val alt = (st % 2 == 1)
                    val sr = if (alt) 0.98f else c[0]
                    val sg = if (alt) 0.95f else c[1]
                    val sb = if (alt) 0.88f else c[2]
                    val stX = sx - 0.74f + st * 0.37f
                    addBoxLocal(MatId.CANVAS_COLOR, stX, 1.72f, sz, 0.37f, 0.22f, 1.42f, lr = lin(sr), lg = lin(sg), lb = lin(sb), botAO = 0.88f, topAO = 1.06f)
                }
            }
            addShadow(x, z - 1.6f * scale, 4.4f * scale, 1.48f)
        }

        /**
         * Authentic Anno 1800 Grand Verdigris Green-Copper Warehouse & Tall Pale-Stone Cylindrical Grain Silo
         */
        fun addWarehouseAndSilo(x: Float, z: Float, rotY: Float, scale: Float) {
            if (abs(x) < 78f && abs(z) < 68f) return
            val s = WorldGeography.sampleTerrain(x, z)
            if (s.waterDepth > 0f || s.height < 0.2f) return
            setTransform(x, s.height, z, rotY, scale)

            val sink = 0.55f
            // Dressed stone plinth + brick/stone-plaster warehouse body + verdigris copper pitched roof
            addBoxLocal(MatId.STONE_LIGHT, 0f, (0.44f - sink) * 0.5f, 0f, 5.4f, 0.44f + sink, 3.6f, uScale = 2f, vScale = 0.5f)
            addBoxLocal(MatId.WALL_BRICK, 0f, 0.44f + 1.32f, 0f, 5.0f, 2.64f, 3.2f, uScale = 2f, vScale = 1.1f, includeTop = false)
            addBoxLocal(MatId.TIMBER_DARK, 0f, 1.16f, 1.62f, 1.48f, 1.44f, 0.10f) // Double warehouse cargo doors
            addGableRoofLocal(MatId.WALL_BRICK, MatId.ROOF_COPPER, 0f, 3.08f, 0f, 5.0f, 3.2f, 1.68f, overhang = 0.26f, alongZ = false, stoneParapet = true)
            // Twin copper roof dormers
            for (dx in floatArrayOf(-1.35f, 1.35f)) {
                addBoxLocal(MatId.WALL_CREAM, dx, 3.62f, 0.92f, 0.82f, 0.68f, 0.72f)
                addGableRoofLocal(MatId.WALL_CREAM, MatId.ROOF_COPPER, dx, 3.96f, 0.92f, 0.82f, 0.72f, 0.44f, overhang = 0.10f, alongZ = true)
            }

            // Iconic tall pale-stone cylindrical grain silo with dark charcoal-slate conical cap (exact screenshot bottom-left!)
            addCylinderLocal(MatId.STONE_LIGHT, 3.55f, -sink, -0.35f, 1.18f, 1.12f, 4.10f + sink, segs = 12, uScale = 2.4f, vScale = 1.6f)
            addCylinderLocal(MatId.TIMBER_DARK, 3.55f, 2.25f, -0.35f, 1.19f, 1.19f, 0.10f, segs = 12, capTop = false)
            addCylinderLocal(MatId.STONE_LIGHT, 3.55f, 3.98f, -0.35f, 1.24f, 1.24f, 0.16f, segs = 12)
            addConeLocal(MatId.ROOF_SLATE, 3.55f, 4.12f, -0.35f, 1.34f, 1.48f, segs = 12)
            addShadow(x, z, 4.2f * scale, 1.44f)
        }

        /**
         * Ultra-Precision Enclosed Sheep Pasture with 1024px Turf Bed, 3D Swaying Meadow Grass Tufts,
         * Weathered Split-Oak Barn & Fences, Stone Village Well, and Curly-Wool Grazing Sheep!
         */
        fun addSheepPastureAndBarn(x: Float, z: Float, rotY: Float, scale: Float) {
            if (abs(x) < 78f && abs(z) < 68f) return
            val s = WorldGeography.sampleTerrain(x, z)
            if (s.waterDepth > 0f || s.height < 0.2f) return
            val fw = 9.2f; val fd = 7.4f
            val darkOakR = lin(0.60f); val darkOakG = lin(0.56f); val darkOakB = lin(0.52f)

            // 1. Ground-conforming 1024px pasture meadow turf & clover bed inside the exact fence footprint
            addGroundPatch(
                MatId.PASTURE_GROUND, x, z, fw * scale, fd * scale, rotY,
                0.95f, 0.97f, 0.86f, 2.8f, 2.4f,
                yLift = 0.14f, subDivX = 4, subDivZ = 4
            )

            // 2. Terrain-conforming organic randomly-rotated 3D pasture grass & wildflower X-tufts (zero straight lines!)
            val cs = cos(rotY); val sn = sin(rotY)
            fun pWx(lx: Float, lz: Float) = x + (lx * cs + lz * sn) * scale
            fun pWz(lx: Float, lz: Float) = z + (-lx * sn + lz * cs) * scale
            val grassB = bucket(MatId.PASTURE_GRASS)
            val grng = FastRng(((x * 13f + z * 7f).toInt()) xor 0x3A5F)
            val hw = fw * 0.46f; val hd = fd * 0.46f
            val gCols = 7; val gRows = 6
            for (r in 0 until gRows) {
                for (c in 0 until gCols) {
                    val lx = -hw + ((c + 0.14f + grng.nextFloat() * 0.72f) / gCols) * (hw * 2f)
                    val lz = -hd + ((r + 0.14f + grng.nextFloat() * 0.72f) / gRows) * (hd * 2f)
                    // Exclude barn & stone well footprints
                    if (abs(lx + 2.8f) < 1.95f && abs(lz + 2.2f) < 1.55f) continue
                    if (hypot(lx - 0.45f, lz + 2.2f) < 1.05f) continue
                    val wpx = pWx(lx, lz); val wpz = pWz(lx, lz)
                    if (abs(wpx) < 74f && abs(wpz) < 64f) continue
                    val gs = WorldGeography.sampleTerrain(wpx, wpz)
                    if (gs.waterDepth > 0f) continue
                    val y0 = gs.height + 0.13f
                    val halfW = (0.36f + grng.nextFloat() * 0.16f) * scale
                    val hW = (0.18f + grng.nextFloat() * 0.11f) * scale
                    val yaw = grng.nextFloat() * PI.toFloat()
                    val gr = lin(0.92f); val gg = lin(0.96f); val gb = lin(0.84f)
                    val qBase = grng.nextInt(4)
                    for (card in 0 until 2) {
                        val ang = yaw + card * (PI.toFloat() * 0.5f)
                        val tx = cos(ang); val tz = sin(ang)
                        val nx = -tz; val nz = tx
                        val q = (qBase + card) and 3
                        val u0 = q * 0.25f; val u1 = (q + 1) * 0.25f
                        val ax = wpx - tx * halfW; val az = wpz - tz * halfW
                        val bx = wpx + tx * halfW; val bz = wpz + tz * halfW
                        val base = grassB.vertCount
                        grassB.ensure(4, 6)
                        grassB.pushVert(ax, y0, az, nx * 0.45f, 0.89f, nz * 0.45f, u0, 1f, gr, gg, gb)
                        grassB.pushVert(bx, y0, bz, nx * 0.45f, 0.89f, nz * 0.45f, u1, 1f, gr, gg, gb)
                        grassB.pushVert(bx + nx * 0.05f * scale, y0 + hW, bz + nz * 0.05f * scale, nx * 0.45f, 0.89f, nz * 0.45f, u1, 0f, gr, gg, gb)
                        grassB.pushVert(ax + nx * 0.05f * scale, y0 + hW, az + nz * 0.05f * scale, nx * 0.45f, 0.89f, nz * 0.45f, u0, 0f, gr, gg, gb)
                        grassB.pushTri(base, base + 1, base + 2)
                        grassB.pushTri(base, base + 2, base + 3)
                    }
                }
            }

            setTransform(x, s.height, z, rotY, scale)

            val sink = 0.45f
            // Anno 1800 weathered split-oak sheep barn with stone plinth & brown gable roof (exact shape!)
            addBoxLocal(MatId.STONE_LIGHT, -2.8f, (0.32f - sink) * 0.5f, -2.2f, 3.45f, 0.32f + sink, 2.45f)
            addBoxLocal(MatId.PASTURE_TIMBER, -2.8f, 0.32f + 0.96f, -2.2f, 3.2f, 1.92f, 2.2f, uScale = 2.0f, vScale = 1.2f, includeTop = false)
            addBoxLocal(MatId.PASTURE_TIMBER, -2.8f, 0.94f, -1.08f, 0.96f, 1.24f, 0.08f, darkOakR, darkOakG, darkOakB)
            addGableRoofLocal(MatId.PASTURE_TIMBER, MatId.ROOF_BROWN, -2.8f, 2.24f, -2.2f, 3.2f, 2.2f, 1.22f, overhang = 0.26f, alongZ = false)

            // Classic Anno 1800 circular stone village well with weathered timber canopy & terracotta roof
            addCylinderLocal(MatId.STONE_LIGHT, 0.45f, -0.20f, -2.2f, 0.64f, 0.60f, 0.85f, segs = 14)
            addBoxLocal(MatId.PASTURE_TIMBER, 0.45f - 0.48f, 1.12f, -2.2f, 0.11f, 0.98f, 0.11f, darkOakR, darkOakG, darkOakB)
            addBoxLocal(MatId.PASTURE_TIMBER, 0.45f + 0.48f, 1.12f, -2.2f, 0.11f, 0.98f, 0.11f, darkOakR, darkOakG, darkOakB)
            addGableRoofLocal(MatId.PASTURE_TIMBER, MatId.ROOF_TERRACOTTA, 0.45f, 1.56f, -2.2f, 1.28f, 0.96f, 0.52f, overhang = 0.14f, alongZ = false)

            // Weathered split-oak fence rails & posts enclosing the pasture (exact shape!)
            addBoxLocal(MatId.PASTURE_TIMBER, 0f, 0.42f, fd * 0.5f, fw, 0.10f, 0.10f, uScale = 4.2f, vScale = 0.25f)
            addBoxLocal(MatId.PASTURE_TIMBER, 0f, 0.42f, -fd * 0.5f, fw, 0.10f, 0.10f, uScale = 4.2f, vScale = 0.25f)
            addBoxLocal(MatId.PASTURE_TIMBER, fw * 0.5f, 0.42f, 0f, 0.10f, 0.10f, fd, uScale = 3.4f, vScale = 0.25f)
            addBoxLocal(MatId.PASTURE_TIMBER, -fw * 0.5f, 0.42f, 0f, 0.10f, 0.10f, fd, uScale = 3.4f, vScale = 0.25f)
            for (sx in floatArrayOf(-fw * 0.5f, 0f, fw * 0.5f)) {
                addBoxLocal(MatId.PASTURE_TIMBER, sx, 0.38f, fd * 0.5f, 0.16f, 0.78f, 0.16f, darkOakR, darkOakG, darkOakB)
                addBoxLocal(MatId.PASTURE_TIMBER, sx, 0.38f, -fd * 0.5f, 0.16f, 0.78f, 0.16f, darkOakR, darkOakG, darkOakB)
            }

            // Flock of curly-wool grazing sheep inside the pasture mapped to MatId.SHEEP_WOOL!
            val sheepB = bucket(MatId.SHEEP_WOOL)
            fun addWorldSheepLobe(lcx: Float, lcy: Float, lcz: Float, rx: Float, ry: Float, rz: Float, isFace: Boolean) {
                val segs = 10; val rings = 6
                val vMin = if (isFace) 0.64f else 0.04f
                val vMax = if (isFace) 0.96f else 0.56f
                val uMin = if (isFace) 0.04f else 0.0f
                val uMax = if (isFace) 0.52f else 1.8f
                val aoStr = if (isFace) 0.20f else 0.28f
                for (r in 0 until rings) {
                    val t0 = (r.toFloat() / rings) * PI.toFloat()
                    val t1 = ((r + 1).toFloat() / rings) * PI.toFloat()
                    for (sg in 0 until segs) {
                        val p0 = (sg.toFloat() / segs) * TWO_PI
                        val p1 = ((sg + 1).toFloat() / segs) * TWO_PI
                        fun pushSheepVert(phi: Float, th: Float): Int {
                            val sinT = sin(th); val cosT = cos(th)
                            val dx = sinT * cos(phi); val dy = cosT; val dz = sinT * sin(phi)
                            val lx = lcx + rx * dx; val ly = lcy + ry * dy; val lz = lcz + rz * dz
                            val shade = (1f - aoStr) + aoStr * (0.5f + 0.5f * dy)
                            val u = uMin + (phi / TWO_PI) * (uMax - uMin)
                            val v = vMin + (th / PI.toFloat()) * (vMax - vMin)
                            val idx = sheepB.vertCount
                            sheepB.pushVert(wx(lx, lz), wy(ly), wz(lx, lz), wnx(dx, dz), dy, wnz(dx, dz), u, v, shade, shade, shade)
                            return idx
                        }
                        sheepB.ensure(4, 6)
                        val i00 = pushSheepVert(p0, t0)
                        val i10 = pushSheepVert(p1, t0)
                        val i01 = pushSheepVert(p0, t1)
                        val i11 = pushSheepVert(p1, t1)
                        if (r > 0) sheepB.pushTri(i00, i11, i10)
                        if (r < rings - 1) sheepB.pushTri(i00, i01, i11)
                    }
                }
            }
            val sheepPos = arrayOf(
                floatArrayOf(-1.6f, 1.2f), floatArrayOf(0.8f, 1.8f),
                floatArrayOf(2.4f, 0.5f), floatArrayOf(1.9f, -1.2f), floatArrayOf(-0.4f, 0.1f)
            )
            for (sp in sheepPos) {
                addWorldSheepLobe(sp[0], 0.46f, sp[1], 0.42f, 0.30f, 0.28f, isFace = false)
                addWorldSheepLobe(sp[0] + 0.34f, 0.48f, sp[1], 0.14f, 0.13f, 0.12f, isFace = true)
            }
            addShadow(x - 2.8f * scale, z - 2.2f * scale, 2.4f * scale, 1.38f)
        }

        /**
         * Terrain-conforming segmented alpha-cutout golden rice/wheat stalk curtain (MatId.WHEAT_BLADES).
         * Every root vertex samples exact terrain elevation so curtains hug rolling hills cleanly.
         */
        private fun addWheatBladeCurtainWorld(
            x1: Float, z1: Float, x2: Float, z2: Float,
            segs: Int, baseHeight: Float, tileWidth: Float,
            uOffset: Float, flipU: Boolean, leanTilt: Float,
            scale: Float, rng: FastRng
        ) {
            val dx = x2 - x1; val dz = z2 - z1
            val totalLen = hypot(dx, dz)
            if (totalLen < 0.6f) return
            val nxBase = -dz / totalLen
            val nzBase = dx / totalLen
            val uSpan = totalLen / tileWidth
            val b = bucket(MatId.WHEAT_BLADES)

            for (i in 0 until segs) {
                val t0 = i.toFloat() / segs
                val t1 = (i + 1).toFloat() / segs
                val ax = x1 + dx * t0; val az = z1 + dz * t0
                val bx = x1 + dx * t1; val bz = z1 + dz * t1
                val mx = (ax + bx) * 0.5f; val mz = (az + bz) * 0.5f
                if (abs(mx) < 74f && abs(mz) < 64f) continue

                val sa = WorldGeography.sampleTerrain(ax, az)
                val sb = WorldGeography.sampleTerrain(bx, bz)
                if (sa.waterDepth > 0f || sb.waterDepth > 0f) continue

                val wave0 = sin(ax * 0.16f + az * 0.12f) * 0.5f + 0.5f
                val wave1 = sin(bx * 0.16f + bz * 0.12f) * 0.5f + 0.5f
                val h0 = (baseHeight + wave0 * 0.16f) * scale
                val h1 = (baseHeight + wave1 * 0.16f) * scale
                val lean0X = (nxBase * leanTilt + 0.14f + wave0 * 0.08f) * scale
                val lean0Z = (nzBase * leanTilt + 0.08f + wave0 * 0.05f) * scale
                val lean1X = (nxBase * leanTilt + 0.14f + wave1 * 0.08f) * scale
                val lean1Z = (nzBase * leanTilt + 0.08f + wave1 * 0.05f) * scale

                val u0 = if (flipU) uOffset + (1f - t0) * uSpan else uOffset + t0 * uSpan
                val u1 = if (flipU) uOffset + (1f - t1) * uSpan else uOffset + t1 * uSpan
                val micro = (rng.nextFloat() - 0.5f) * 0.06f
                val r0 = lin((0.91f + wave0 * 0.09f + micro).coerceIn(0.80f, 1.0f))
                val g0 = lin((0.86f + wave0 * 0.10f + micro).coerceIn(0.75f, 0.98f))
                val b0 = lin((0.76f + wave0 * 0.12f + micro * 0.7f).coerceIn(0.64f, 0.92f))
                val r1 = lin((0.91f + wave1 * 0.09f + micro).coerceIn(0.80f, 1.0f))
                val g1 = lin((0.86f + wave1 * 0.10f + micro).coerceIn(0.75f, 0.98f))
                val b1 = lin((0.76f + wave1 * 0.12f + micro * 0.7f).coerceIn(0.64f, 0.92f))

                val yA = sa.height + 0.14f
                val yB = sb.height + 0.14f
                val base = b.vertCount
                b.ensure(4, 6)
                b.pushVert(ax, yA, az, nxBase * 0.65f, 0.76f, nzBase * 0.65f, u0, 1f, r0, g0, b0)
                b.pushVert(bx, yB, bz, nxBase * 0.65f, 0.76f, nzBase * 0.65f, u1, 1f, r1, g1, b1)
                b.pushVert(bx + lean1X, yB + h1, bz + lean1Z, nxBase * 0.65f, 0.76f, nzBase * 0.65f, u1, 0f, r1, g1, b1)
                b.pushVert(ax + lean0X, yA + h0, az + lean0Z, nxBase * 0.65f, 0.76f, nzBase * 0.65f, u0, 0f, r0, g0, b0)
                b.pushTri(base, base + 1, base + 2)
                b.pushTri(base, base + 2, base + 3)
            }
        }

        /**
         * Ultra-Precision Golden Rice/Wheat Paddy (초정밀 황금 논) matching AnnoVillageBuilder.buildWheatField():
         * Ground-conforming 1024px furrow & stubble paddy bed (MatId.WHEAT_BED) + interlocking terrain-hugging
         * alpha-cutout 3D swaying stalk & drooping grain-ear curtains (MatId.WHEAT_BLADES)
         * + smooth bell-profile waist-cinched haystacks (볏가리) + parked farm wagon!
         */
        fun addGoldenWheatField(x: Float, z: Float, w: Float, d: Float, rot: Float, scale: Float, rng: FastRng) {
            if (abs(x) < 82f && abs(z) < 72f) return
            val s = WorldGeography.sampleTerrain(x, z)
            if (s.waterDepth > 0f || s.height < 0.2f) return

            // 1. Ground-conforming 1024px furrow soil & golden stubble paddy bed
            addGroundPatch(
                MatId.WHEAT_BED, x, z, w, d, rot,
                0.96f, 0.92f, 0.84f, max(2.5f, w / (5.2f * scale)), max(2.5f, d / (5.2f * scale)),
                yLift = 0.16f, subDivX = 5, subDivZ = 5
            )

            // 2. Organic jittered randomly-rotated 3D golden grain X-tuft clusters (ZERO straight grid or diagonal lines!)
            val cs = cos(rot); val sn = sin(rot)
            fun pWx(lx: Float, lz: Float) = x + lx * cs - lz * sn
            fun pWz(lx: Float, lz: Float) = z + lx * sn + lz * cs
            val hw = w * 0.46f; val hd = d * 0.46f
            val wb = bucket(MatId.WHEAT_BLADES)
            val cols = if (scale <= 1.5f) 16 else 11
            val rows = if (scale <= 1.5f) 14 else 10
            for (r in 0 until rows) {
                for (c in 0 until cols) {
                    val lx = -hw + ((c + 0.10f + rng.nextFloat() * 0.80f) / cols) * (hw * 2f)
                    val lz = -hd + ((r + 0.10f + rng.nextFloat() * 0.80f) / rows) * (hd * 2f)
                    val wpx = pWx(lx, lz); val wpz = pWz(lx, lz)
                    if (abs(wpx) < 74f && abs(wpz) < 64f) continue
                    val ws = WorldGeography.sampleTerrain(wpx, wpz)
                    if (ws.waterDepth > 0f) continue
                    val y0 = ws.height + 0.14f
                    val wave = sin(wpx * 0.16f + wpz * 0.12f) * 0.5f + 0.5f
                    val hW = (0.76f + wave * 0.16f + (rng.nextFloat() - 0.5f) * 0.12f) * scale
                    val halfW = (0.78f + rng.nextFloat() * 0.30f) * scale
                    val yaw = rng.nextFloat() * PI.toFloat()
                    val micro = (rng.nextFloat() - 0.5f) * 0.06f
                    val cr = lin((0.91f + wave * 0.09f + micro).coerceIn(0.80f, 1.0f))
                    val cg = lin((0.86f + wave * 0.10f + micro).coerceIn(0.75f, 0.98f))
                    val cb = lin((0.76f + wave * 0.12f + micro * 0.7f).coerceIn(0.64f, 0.92f))
                    val windX = (0.14f + wave * 0.08f) * scale
                    val windZ = (0.08f + wave * 0.05f) * scale

                    for (card in 0 until 2) {
                        val ang = yaw + card * (PI.toFloat() * 0.5f) + (rng.nextFloat() - 0.5f) * 0.28f
                        val tx = cos(ang); val tz = sin(ang)
                        val nx = -tz; val nz = tx
                        val uStart = rng.nextFloat() * 4.0f
                        val uLen = 0.58f + rng.nextFloat() * 0.24f
                        val tilt = (if (card == 0) 0.16f else -0.14f) * scale
                        val leanX = windX + nx * tilt
                        val leanZ = windZ + nz * tilt
                        val ax = wpx - tx * halfW; val az = wpz - tz * halfW
                        val bx = wpx + tx * halfW; val bz = wpz + tz * halfW
                        val base = wb.vertCount
                        wb.ensure(4, 6)
                        wb.pushVert(ax, y0, az, nx * 0.55f, 0.83f, nz * 0.55f, uStart, 1f, cr, cg, cb)
                        wb.pushVert(bx, y0, bz, nx * 0.55f, 0.83f, nz * 0.55f, uStart + uLen, 1f, cr, cg, cb)
                        wb.pushVert(bx + leanX, y0 + hW, bz + leanZ, nx * 0.55f, 0.83f, nz * 0.55f, uStart + uLen, 0f, cr, cg, cb)
                        wb.pushVert(ax + leanX, y0 + hW, az + leanZ, nx * 0.55f, 0.83f, nz * 0.55f, uStart, 0f, cr, cg, cb)
                        wb.pushTri(base, base + 1, base + 2)
                        wb.pushTri(base, base + 2, base + 3)
                    }
                }
            }

            // 3. Smooth multi-ring bell-profile waist-cinched grain stacks (볏가리) matching central village
            val hsOffsets = if (scale <= 1.5f) {
                arrayOf(
                    floatArrayOf(-0.34f, -0.30f), floatArrayOf(0.06f, -0.32f), floatArrayOf(0.32f, -0.22f),
                    floatArrayOf(-0.30f, 0.04f), floatArrayOf(0.14f, 0.02f),
                    floatArrayOf(-0.22f, 0.30f), floatArrayOf(0.24f, 0.28f), floatArrayOf(-0.04f, -0.06f)
                )
            } else {
                arrayOf(
                    floatArrayOf(-0.32f, -0.28f), floatArrayOf(0.22f, -0.26f),
                    floatArrayOf(-0.18f, 0.04f), floatArrayOf(0.28f, 0.08f),
                    floatArrayOf(-0.26f, 0.28f), floatArrayOf(0.12f, 0.30f)
                )
            }
            for (hp in hsOffsets) {
                val lx = hp[0] * w; val lz = hp[1] * d
                val hx = pWx(lx, lz); val hz = pWz(lx, lz)
                if (abs(hx) < 75f && abs(hz) < 65f) continue
                val hs = WorldGeography.sampleTerrain(hx, hz)
                if (hs.waterDepth > 0f) continue
                val sc = (0.86f + rng.nextFloat() * 0.34f) * scale
                setTransform(hx, hs.height + 0.08f, hz, rng.nextFloat() * TWO_PI, sc)
                addCylinderLocal(MatId.WHEAT_GOLD, 0f, -0.18f, 0f, 0.88f, 0.78f, 0.42f, segs = 12, capTop = false, botAO = 0.56f, topAO = 0.82f)
                addCylinderLocal(MatId.WHEAT_GOLD, 0f, 0.24f, 0f, 0.78f, 0.64f, 0.25f, segs = 12, capTop = false, botAO = 0.80f, topAO = 0.74f)
                addCylinderLocal(MatId.TIMBER_BARN, 0f, 0.45f, 0f, 0.67f, 0.67f, 0.095f, segs = 12, capTop = false, botAO = 0.72f, topAO = 0.88f)
                addCylinderLocal(MatId.WHEAT_GOLD, 0f, 0.53f, 0f, 0.68f, 0.83f, 0.16f, segs = 12, capTop = false, botAO = 0.78f, topAO = 0.96f)
                addCylinderLocal(MatId.WHEAT_GOLD, 0f, 0.68f, 0f, 0.83f, 0.68f, 0.32f, segs = 12, capTop = false, botAO = 0.92f, topAO = 1.04f)
                addCylinderLocal(MatId.WHEAT_GOLD, 0f, 0.98f, 0f, 0.68f, 0.38f, 0.34f, segs = 12, capTop = false, botAO = 1.00f, topAO = 1.08f)
                addConeLocal(MatId.WHEAT_GOLD, 0f, 1.30f, 0f, 0.39f, 0.38f, segs = 12, botAO = 1.04f, topAO = 1.14f)
                addConeLocal(MatId.TIMBER_BARN, 0f, 1.56f, 0f, 0.13f, 0.16f, segs = 8, botAO = 0.82f, topAO = 1.02f)
                addShadow(hx, hz, 1.18f * sc, 1.32f)
            }

            // 4. Parked wooden farm wagon loaded with golden hay mound
            val cx = x + cs * (w * 0.56f)
            val cz = z + sn * (w * 0.56f)
            val cartS = WorldGeography.sampleTerrain(cx, cz)
            if (cartS.waterDepth <= 0f && !(abs(cx) < 75f && abs(cz) < 65f)) {
                setTransform(cx, cartS.height + 0.05f, cz, rot + 0.35f, scale)
                addBoxLocal(MatId.TIMBER_BARN, 0f, 0.54f, 0f, 1.15f, 0.26f, 1.98f)
                addBoxLocal(MatId.TIMBER_BARN, -0.54f, 0.78f, 0f, 0.07f, 0.28f, 1.92f)
                addBoxLocal(MatId.TIMBER_BARN, 0.54f, 0.78f, 0f, 0.07f, 0.28f, 1.92f)
                addSmoothLobeLocal(MatId.WHEAT_GOLD, 0f, 0.96f, 0f, 0.62f, 0.44f, 0.90f, 0.98f, 0.95f, 0.88f)
                for (wx in floatArrayOf(-0.66f, 0.66f)) {
                    for (wz in floatArrayOf(-0.58f, 0.58f)) {
                        addBoxLocal(MatId.TIMBER_DARK, wx, 0.36f, wz, 0.14f, 0.56f, 0.56f)
                    }
                }
            }
        }

        /**
         * Terrain-conforming segmented alpha-cutout leafy potato/vegetable row curtain (MatId.CROP_PLANTS).
         */
        private fun addCropPlantCurtainWorld(
            x1: Float, z1: Float, x2: Float, z2: Float,
            segs: Int, baseHeight: Float, tileWidth: Float,
            uOffset: Float, flipU: Boolean, leanTilt: Float,
            scale: Float, rng: FastRng
        ) {
            val dx = x2 - x1; val dz = z2 - z1
            val totalLen = hypot(dx, dz)
            if (totalLen < 0.3f) return
            val nxBase = -dz / totalLen
            val nzBase = dx / totalLen
            val uSpan = totalLen / tileWidth
            val b = bucket(MatId.CROP_PLANTS)

            for (i in 0 until segs) {
                val t0 = i.toFloat() / segs
                val t1 = (i + 1).toFloat() / segs
                val ax = x1 + dx * t0; val az = z1 + dz * t0
                val bx = x1 + dx * t1; val bz = z1 + dz * t1
                val mx = (ax + bx) * 0.5f; val mz = (az + bz) * 0.5f
                if (abs(mx) < 74f && abs(mz) < 64f) continue

                val sa = WorldGeography.sampleTerrain(ax, az)
                val sb = WorldGeography.sampleTerrain(bx, bz)
                if (sa.waterDepth > 0f || sb.waterDepth > 0f) continue

                val wave0 = sin(ax * 0.34f + az * 0.28f) * 0.5f + 0.5f
                val wave1 = sin(bx * 0.34f + bz * 0.28f) * 0.5f + 0.5f
                val h0 = (baseHeight + wave0 * 0.11f) * scale
                val h1 = (baseHeight + wave1 * 0.11f) * scale
                val leanX = nxBase * leanTilt * scale
                val leanZ = nzBase * leanTilt * scale

                val u0 = if (flipU) uOffset + (1f - t0) * uSpan else uOffset + t0 * uSpan
                val u1 = if (flipU) uOffset + (1f - t1) * uSpan else uOffset + t1 * uSpan
                val micro = (rng.nextFloat() - 0.5f) * 0.10f
                val r0 = lin((0.86f + wave0 * 0.12f + micro).coerceIn(0.72f, 1.0f))
                val g0 = lin((0.91f + wave0 * 0.09f + micro * 0.9f).coerceIn(0.78f, 1.0f))
                val b0 = lin((0.80f + wave0 * 0.10f + micro * 0.7f).coerceIn(0.68f, 0.96f))
                val r1 = lin((0.86f + wave1 * 0.12f + micro).coerceIn(0.72f, 1.0f))
                val g1 = lin((0.91f + wave1 * 0.09f + micro * 0.9f).coerceIn(0.78f, 1.0f))
                val b1 = lin((0.80f + wave1 * 0.10f + micro * 0.7f).coerceIn(0.68f, 0.96f))

                val yA = sa.height + 0.15f
                val yB = sb.height + 0.15f
                val base = b.vertCount
                b.ensure(4, 6)
                b.pushVert(ax, yA, az, nxBase * 0.65f, 0.76f, nzBase * 0.65f, u0, 1f, r0, g0, b0)
                b.pushVert(bx, yB, bz, nxBase * 0.65f, 0.76f, nzBase * 0.65f, u1, 1f, r1, g1, b1)
                b.pushVert(bx + leanX, yB + h1, bz + leanZ, nxBase * 0.65f, 0.76f, nzBase * 0.65f, u1, 0f, r1, g1, b1)
                b.pushVert(ax + leanX, yA + h0, az + leanZ, nxBase * 0.65f, 0.76f, nzBase * 0.65f, u0, 0f, r0, g0, b0)
                b.pushTri(base, base + 1, base + 2)
                b.pushTri(base, base + 2, base + 3)
            }
        }

        /**
         * Ultra-Precision Plowed Potato / Crop Field (초정밀 감자 밭) matching AnnoVillageBuilder.buildPotatoField():
         * Ground-conforming 1024px raised furrow loam soil (MatId.CROP_SOIL) aligned 1:1 with every planted row
         * + terrain-hugging outward-fanning alpha-cutout leafy potato bushes & blossoms (MatId.CROP_PLANTS)
         * + sculpted slatted timber harvest crates overflowing with golden-tan potatoes & burlap sacks!
         */
        fun addPlowedCropField(x: Float, z: Float, w: Float, d: Float, rot: Float, scale: Float, rng: FastRng) {
            if (abs(x) < 82f && abs(z) < 72f) return
            val s = WorldGeography.sampleTerrain(x, z)
            if (s.waterDepth > 0f || s.height < 0.2f) return

            val numRows = if (scale <= 1.5f) 16 else 12
            val segs = if (scale <= 1.5f) 5 else 4

            // 1. Ground-conforming 1024px plowed furrow loam bed (8 ridges per UV repeat -> exact 1:1 ridge alignment!)
            addGroundPatch(
                MatId.CROP_SOIL, x, z, w, d, rot,
                0.96f, 0.94f, 0.92f,
                uRepeat = numRows / 8.0f,
                vRepeat = max(1.5f, d / (6.4f * scale)),
                yLift = 0.16f, subDivX = 5, subDivZ = 5
            )

            // 2. Interlocking paired outward-fanning leafy potato curtains + angled cross-baffle bush tufts per plowed row!
            val cs = cos(rot); val sn = sin(rot)
            fun pWx(lx: Float, lz: Float) = x + lx * cs - lz * sn
            fun pWz(lx: Float, lz: Float) = z + lx * sn + lz * cs
            val stepX = w / numRows
            val hd = d * 0.475f
            val tileW = 2.65f * scale
            val crossCount = if (scale <= 1.5f) 7 else 5
            val crossHalf = 0.28f * scale

            for (r in 0 until numRows) {
                val ridgeLx = -w * 0.5f + (r + 0.50f) * stepX
                val baseH = 0.52f + (rng.nextFloat() - 0.5f) * 0.08f
                val off = 0.07f * scale

                // Paired V-shaped longitudinal curtains fanning outward from each plowed soil ridge
                addCropPlantCurtainWorld(
                    pWx(ridgeLx - off, -hd), pWz(ridgeLx - off, -hd),
                    pWx(ridgeLx - off, hd), pWz(ridgeLx - off, hd),
                    segs = segs, baseHeight = baseH, tileWidth = tileW,
                    uOffset = rng.nextFloat() * 6.5f, flipU = (r % 2 == 0),
                    leanTilt = -0.17f, scale = scale, rng = rng
                )
                addCropPlantCurtainWorld(
                    pWx(ridgeLx + off, -hd), pWz(ridgeLx + off, -hd),
                    pWx(ridgeLx + off, hd), pWz(ridgeLx + off, hd),
                    segs = segs, baseHeight = baseH + 0.02f, tileWidth = tileW,
                    uOffset = rng.nextFloat() * 6.5f, flipU = (r % 2 == 1),
                    leanTilt = 0.17f, scale = scale, rng = rng
                )

                // Angled cross-baffle leafy tufts along the ridge crest for full 360-deg bush volume
                for (k in 0 until crossCount) {
                    val lz = ((k + 0.5f) / crossCount - 0.5f) * (hd * 1.92f)
                    val ang = if ((r + k) % 2 == 0) 0.55f else -0.55f
                    val dlx = cos(ang) * crossHalf
                    val dlz = sin(ang) * crossHalf
                    addCropPlantCurtainWorld(
                        pWx(ridgeLx - dlx, lz - dlz), pWz(ridgeLx - dlx, lz - dlz),
                        pWx(ridgeLx + dlx, lz + dlz), pWz(ridgeLx + dlx, lz + dlz),
                        segs = 1, baseHeight = baseH * 0.98f, tileWidth = 2.0f * scale,
                        uOffset = rng.nextFloat() * 7.0f, flipU = ((r + k) % 2 == 0),
                        leanTilt = if (k % 2 == 0) 0.10f else -0.10f, scale = scale, rng = rng
                    )
                }
            }

            // 3. Sculpted slatted wooden harvest crates overflowing with golden-tan potatoes & burlap sacks
            for (i in 0 until 6) {
                val lx = (rng.nextFloat() - 0.5f) * w * 0.78f
                val lz = (rng.nextFloat() - 0.5f) * d * 0.78f
                val px = pWx(lx, lz)
                val pz = pWz(lx, lz)
                if (abs(px) < 75f && abs(pz) < 65f) continue
                val ps = WorldGeography.sampleTerrain(px, pz)
                if (ps.waterDepth > 0f) continue
                setTransform(px, ps.height + 0.12f, pz, rng.nextFloat() * PI.toFloat(), scale)
                for (cpx in floatArrayOf(-0.27f, 0.27f)) {
                    for (cpz in floatArrayOf(-0.24f, 0.24f)) {
                        addBoxLocal(MatId.TIMBER_DARK, cpx, 0.23f, cpz, 0.065f, 0.46f, 0.065f)
                    }
                }
                for (tierY in floatArrayOf(0.14f, 0.34f)) {
                    addBoxLocal(MatId.TIMBER_BARN, 0f, tierY, -0.25f, 0.58f, 0.14f, 0.045f)
                    addBoxLocal(MatId.TIMBER_BARN, 0f, tierY, 0.25f, 0.58f, 0.14f, 0.045f)
                    addBoxLocal(MatId.TIMBER_BARN, -0.28f, tierY, 0f, 0.045f, 0.14f, 0.52f)
                    addBoxLocal(MatId.TIMBER_BARN, 0.28f, tierY, 0f, 0.045f, 0.14f, 0.52f)
                }
                addSmoothLobeLocal(MatId.WHEAT_GOLD, 0f, 0.37f, 0f, 0.24f, 0.15f, 0.21f, 0.78f, 0.62f, 0.36f)
                if (i % 2 == 0) {
                    addSmoothLobeLocal(MatId.CANVAS_COLOR, 0.52f, 0.24f, 0.08f, 0.22f, 0.26f, 0.20f, 0.68f, 0.59f, 0.42f)
                    addCylinderLocal(MatId.TIMBER_DARK, 0.52f, 0.44f, 0.08f, 0.10f, 0.10f, 0.045f, segs = 8, capTop = false)
                }
            }
        }

        /**
         * Classic Anno 1800 Coastal Stone Lighthouse & Harbor Belltower Spire
         */
        fun addLandmarkTower(x: Float, z: Float, scale: Float, style: RegionStyle) {
            if (abs(x) < 80f && abs(z) < 70f) return
            val s = WorldGeography.sampleTerrain(x, z)
            if (s.waterDepth > 0f || s.height < 0.2f) return
            setTransform(x, s.height, z, 0f, scale)

            val shaftMat = when (style) {
                RegionStyle.VOLCANIC -> MatId.WALL_BRICK
                RegionStyle.CANYON -> MatId.WALL_WARM
                else -> MatId.STONE_LIGHT
            }
            val roofMat = if (style == RegionStyle.OASIS || style == RegionStyle.COASTAL) MatId.ROOF_COPPER else MatId.ROOF_SLATE
            val sink = 0.75f
            // Dressed limestone octagonal plinth + tapering cylindrical watchtower shaft
            addBoxLocal(MatId.STONE_LIGHT, 0f, (1.15f - sink) * 0.5f, 0f, 3.85f, 1.15f + sink, 3.85f, uScale = 2.0f, vScale = 0.7f)
            addCylinderLocal(shaftMat, 0f, 1.15f, 0f, 1.56f, 1.14f, 6.80f, segs = 12, uScale = 3.0f, vScale = 3.2f)
            // Dark oak observation gallery & lantern collar
            addCylinderLocal(MatId.TIMBER_DARK, 0f, 7.80f, 0f, 1.48f, 1.52f, 0.36f, segs = 12)
            addCylinderLocal(MatId.WALL_CREAM, 0f, 8.16f, 0f, 0.96f, 0.92f, 1.18f, segs = 10)
            // Steep copper / charcoal-slate conical tower spire
            addConeLocal(roofMat, 0f, 9.32f, 0f, 1.44f, 3.15f, segs = 12)
            addShadow(x, z, 3.2f * scale, 1.72f)
        }

        /** Photorealistic Anno 1800 courtyard oak (MatId.TREE_BARK + MatId.FOLIAGE core + 3D MatId.TREE_LEAVES boughs) */
        fun addCourtyardOak(x: Float, z: Float, scale: Float) {
            if (abs(x) < 76f && abs(z) < 66f) return
            val s = WorldGeography.sampleTerrain(x, z)
            if (s.waterDepth > 0f || s.height < 0.2f) return
            val seed = ((x * 13.7f + z * 7.3f).toInt() and 0x7FFF)
            val rotY = (seed % 360) * (TWO_PI / 360f)
            setTransform(x, s.height, z, rotY, scale)

            // Root-flared fissured oak bark trunk
            addCylinderLocal(MatId.TREE_BARK, 0f, -0.30f, 0f, 0.32f, 0.22f, 0.65f, segs = 7, uScale = 2.0f, vScale = 1.0f, botAO = 0.58f, topAO = 0.78f)
            addCylinderLocal(MatId.TREE_BARK, 0f, 0.32f, 0f, 0.22f, 0.13f, 1.32f, segs = 7, uScale = 1.8f, vScale = 1.4f, botAO = 0.76f, topAO = 0.94f)

            // Compact shaded inner foliage core (real photographic oak canopy texture)
            addSmoothLobeLocal(MatId.FOLIAGE, 0f, 2.15f, 0f, 0.96f, 0.76f, 0.94f, 0.78f, 0.84f, 0.74f)
            addSmoothLobeLocal(MatId.FOLIAGE, -0.54f, 1.85f, 0.34f, 0.68f, 0.56f, 0.66f, 0.72f, 0.78f, 0.68f)
            addSmoothLobeLocal(MatId.FOLIAGE, 0.52f, 1.90f, -0.32f, 0.70f, 0.58f, 0.68f, 0.80f, 0.86f, 0.74f)

            // 12 cupped 3D alpha-cutout European Oak leaf boughs radiating from the crown with transferred spherical normals!
            val b = bucket(MatId.TREE_LEAVES)
            val crownCy = 2.08f
            val lr = lin(0.98f); val lg = lin(1.00f); val lb = lin(0.88f)
            fun emitSettlementBough(
                bx: Float, by: Float, bz: Float,
                dx: Float, dy: Float, dz: Float,
                bLen: Float, bWid: Float, roll: Float, tileIdx: Int, inAo: Float, tipAo: Float
            ) {
                val dl = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(1e-5f)
                val fx = dx / dl; val fy = dy / dl; val fz = dz / dl
                var rx = -fz; var rz = fx
                val rl = sqrt(rx * rx + rz * rz)
                if (rl < 1e-4f) { rx = 1f; rz = 0f } else { rx /= rl; rz /= rl }
                val ux0 = fy * rz; val uy0 = fz * rx - fx * rz; val uz0 = -fy * rx
                val cr = cos(roll); val sr = sin(roll)
                val sx = rx * cr + ux0 * sr; val sy = uy0 * sr; val sz = rz * cr + uz0 * sr
                val ux = -rx * sr + ux0 * cr; val uy = uy0 * cr; val uz = -rz * sr + uz0 * cr
                val hw = bWid * 0.5f
                val cup = bWid * 0.18f
                val p1x = bx + fx * bLen; val p1y = by + fy * bLen - bLen * 0.05f; val p1z = bz + fz * bLen
                val col = ((tileIdx % 3) + 3) % 3
                val u0 = col / 3f + 0.008f; val u1 = (col + 1) / 3f - 0.008f; val um = (u0 + u1) * 0.5f
                val vTip = 0.008f; val vBase = 0.492f
                b.ensure(6, 12)
                fun pv(lx: Float, ly: Float, lz: Float, u: Float, v: Float, ao: Float): Int {
                    var nx = lx; var ny = (ly - crownCy) * 1.15f + 0.34f; var nz = lz
                    val nl = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)
                    nx /= nl; ny /= nl; nz /= nl
                    return b.pushVert(wx(lx, lz), wy(ly), wz(lx, lz), wnx(nx, nz), ny, wnz(nx, nz), u, v, lr * ao, lg * ao, lb * ao)
                }
                val vL0 = pv(bx - sx * hw - ux * cup * 0.4f, by - sy * hw - uy * cup * 0.4f, bz - sz * hw - uz * cup * 0.4f, u0, vBase, inAo * 0.94f)
                val vC0 = pv(bx, by, bz, um, vBase, inAo)
                val vR0 = pv(bx + sx * hw - ux * cup * 0.4f, by + sy * hw - uy * cup * 0.4f, bz + sz * hw - uz * cup * 0.4f, u1, vBase, inAo * 0.94f)
                val vL1 = pv(p1x - sx * hw - ux * cup, p1y - sy * hw - uy * cup, p1z - sz * hw - uz * cup, u0, vTip, tipAo * 0.96f)
                val vC1 = pv(p1x, p1y, p1z, um, vTip, tipAo)
                val vR1 = pv(p1x + sx * hw - ux * cup, p1y + sy * hw - uy * cup, p1z + sz * hw - uz * cup, u1, vTip, tipAo * 0.96f)
                b.pushTri(vL0, vC0, vC1); b.pushTri(vL0, vC1, vL1)
                b.pushTri(vC0, vR0, vR1); b.pushTri(vC0, vR1, vC1)
            }

            for (i in 0 until 6) {
                val ang = (i.toFloat() / 6f) * TWO_PI + (seed % 7) * 0.14f
                emitSettlementBough(cos(ang) * 0.32f, 1.70f, sin(ang) * 0.32f, cos(ang), 0.18f, sin(ang), 1.18f, 1.04f, sin(seed + i * 2.1f) * 0.48f, seed + i, 0.58f, 0.98f)
            }
            for (i in 0 until 4) {
                val ang = ((i + 0.5f) / 4f) * TWO_PI + (seed % 5) * 0.18f
                emitSettlementBough(cos(ang) * 0.28f, 2.18f, sin(ang) * 0.28f, cos(ang), 0.45f, sin(ang), 1.12f, 0.98f, cos(seed + i * 1.7f) * 0.52f, seed + i + 1, 0.68f, 1.08f)
            }
            for (i in 0 until 2) {
                val ang = i * PI.toFloat() + 0.6f
                emitSettlementBough(cos(ang) * 0.12f, 2.52f, sin(ang) * 0.12f, cos(ang) * 0.55f, 0.85f, sin(ang) * 0.55f, 0.96f, 0.90f, 0.4f * i, seed + i + 2, 0.78f, 1.14f)
            }
            addShadow(x, z, 1.8f * scale, 1.35f)
        }

        fun build(): WorldSettlementData {
            flushRegion()
            return WorldSettlementData(completedChunks, shadowData.copyOf(shadowSize))
        }
    }

    fun buildSettlements(pool: java.util.concurrent.ExecutorService? = null): WorldSettlementData {
        val b = RegionMeshBuilder()
        val settlementFutures = ArrayList<java.util.concurrent.Future<WorldSettlementData>>(64)
        var settlementSeedCounter = 0

        fun finishBuild(): WorldSettlementData {
            val base = b.build()
            if (settlementFutures.isEmpty()) return base
            val extras = settlementFutures.map { it.get() }
            val allChunks = ArrayList<WorldMatChunk>(base.matChunks.size + extras.sumOf { it.matChunks.size })
            allChunks.addAll(base.matChunks)
            var totalShad = base.shadowVerts.size
            for (ex in extras) {
                allChunks.addAll(ex.matChunks)
                totalShad += ex.shadowVerts.size
            }
            val mergedShad = FloatArray(totalShad)
            var off = 0
            if (base.shadowVerts.isNotEmpty()) {
                System.arraycopy(base.shadowVerts, 0, mergedShad, 0, base.shadowVerts.size)
                off += base.shadowVerts.size
            }
            for (ex in extras) {
                if (ex.shadowVerts.isNotEmpty()) {
                    System.arraycopy(ex.shadowVerts, 0, mergedShad, off, ex.shadowVerts.size)
                    off += ex.shadowVerts.size
                }
            }
            return WorldSettlementData(allChunks, mergedShad)
        }

        fun pickWallFor(rng: FastRng, style: RegionStyle): MatId = when (style) {
            RegionStyle.EUROPEAN -> when (rng.nextInt(5)) { 0, 1 -> MatId.WALL_BRICK; 2, 3 -> MatId.WALL_CREAM; else -> MatId.WALL_WARM }
            RegionStyle.NORDIC -> when (rng.nextInt(3)) { 0 -> MatId.WALL_CREAM; 1 -> MatId.STONE_LIGHT; else -> MatId.WALL_BRICK }
            RegionStyle.CANYON -> if (rng.nextFloat() < 0.55f) MatId.WALL_WARM else MatId.WALL_BRICK
            RegionStyle.OASIS -> if (rng.nextFloat() < 0.60f) MatId.WALL_CREAM else MatId.WALL_WARM
            RegionStyle.TROPICAL -> if (rng.nextFloat() < 0.55f) MatId.WALL_WARM else MatId.TIMBER_BARN
            RegionStyle.COASTAL -> when (rng.nextInt(3)) { 0 -> MatId.WALL_CREAM; 1 -> MatId.WALL_BRICK; else -> MatId.STONE_LIGHT }
            RegionStyle.VOLCANIC -> if (rng.nextFloat() < 0.62f) MatId.WALL_BRICK else MatId.STONE_LIGHT
        }

        fun pickRoofFor(rng: FastRng, style: RegionStyle): MatId = when (style) {
            RegionStyle.EUROPEAN -> when (rng.nextInt(5)) { 0, 1 -> MatId.ROOF_SLATE; 2, 3 -> MatId.ROOF_BROWN; else -> MatId.ROOF_TERRACOTTA }
            RegionStyle.NORDIC -> if (rng.nextFloat() < 0.70f) MatId.ROOF_SLATE else MatId.ROOF_BROWN
            RegionStyle.CANYON -> if (rng.nextFloat() < 0.62f) MatId.ROOF_TERRACOTTA else MatId.ROOF_BROWN
            RegionStyle.OASIS -> if (rng.nextFloat() < 0.52f) MatId.ROOF_TERRACOTTA else MatId.ROOF_COPPER
            RegionStyle.TROPICAL -> if (rng.nextFloat() < 0.55f) MatId.ROOF_BROWN else MatId.ROOF_THATCH
            RegionStyle.COASTAL -> when (rng.nextInt(3)) { 0 -> MatId.ROOF_SLATE; 1 -> MatId.ROOF_BROWN; else -> MatId.ROOF_COPPER }
            RegionStyle.VOLCANIC -> if (rng.nextFloat() < 0.65f) MatId.ROOF_SLATE else MatId.ROOF_BROWN
        }

        fun addDirtRoad(
            x1: Float, z1: Float,
            x2: Float, z2: Float,
            width: Float,
            fadeStart: Boolean = true,
            fadeEnd: Boolean = true
        ) {
            b.addDirtRoadStrip(x1, z1, x2, z2, width, fadeStart, fadeEnd)
        }

        fun emitSettlementInto(
            target: RegionMeshBuilder,
            localRng: FastRng,
            cx: Float, cz: Float,
            scale: Float,
            houseCount: Int,
            style: RegionStyle,
            hasMarketHall: Boolean,
            hasWarehouse: Boolean,
            hasPasture: Boolean,
            hasWheat: Boolean,
            hasTower: Boolean,
            skipWestSpoke: Boolean,
            skipEastSpoke: Boolean,
            skipNorthSpoke: Boolean,
            skipSouthSpoke: Boolean
        ) {
            val centerSample = WorldGeography.sampleTerrain(cx, cz)
            if (centerSample.waterDepth > 0f || centerSample.height < 0.25f) return

            val effScale = scale * WorldGeography.OUTER_LANDMARK_SCALE
            // Four non-overlapping dirt avenues radiating cleanly from under the cobblestone town plaza
            val plazaHalfW = (if (hasMarketHall) 13.5f else 10.5f) * effScale * 0.5f
            val plazaHalfD = (if (hasMarketHall) 12.0f else 10.5f) * effScale * 0.5f
            val roadW = 2.7f * effScale
            if (!skipWestSpoke) target.addDirtRoadStrip(cx - 28f * effScale, cz, cx - plazaHalfW + 0.8f * effScale, cz, roadW, fadeStart = true, fadeEnd = false)
            if (!skipEastSpoke) target.addDirtRoadStrip(cx + plazaHalfW - 0.8f * effScale, cz, cx + 28f * effScale, cz, roadW, fadeStart = false, fadeEnd = true)
            if (!skipNorthSpoke) target.addDirtRoadStrip(cx, cz - 26f * effScale, cx, cz - plazaHalfD + 0.8f * effScale, roadW, fadeStart = true, fadeEnd = false)
            if (!skipSouthSpoke) target.addDirtRoadStrip(cx, cz + plazaHalfD - 0.8f * effScale, cx, cz + 26f * effScale, roadW, fadeStart = false, fadeEnd = true)

            if (hasMarketHall) {
                target.addMarketHallAndPlaza(cx, cz, effScale, style)
            } else {
                target.addGroundPatch(MatId.STONE_LIGHT, cx, cz, 10.5f * effScale, 10.5f * effScale, 0f, 0.84f, 0.79f, 0.70f, 3.5f, 3.5f, yLift = 0.18f, subDivX = 3, subDivZ = 3)
            }

            if (hasTower) {
                target.addLandmarkTower(cx + 8.5f * effScale, cz - 9.5f * effScale, effScale * 0.95f, style)
            }

            if (hasWarehouse) {
                target.addWarehouseAndSilo(cx - 17.5f * effScale, cz - 14.5f * effScale, 0.15f, effScale)
            }

            if (hasPasture) {
                target.addSheepPastureAndBarn(cx + 18.5f * effScale, cz + 14.5f * effScale, -0.10f, effScale)
            }

            if (hasWheat) {
                target.addGoldenWheatField(cx - 21.5f * effScale, cz + 13.5f * effScale, 16.5f * effScale, 13.0f * effScale, 0.08f, effScale, localRng)
                target.addPlowedCropField(cx + 21.0f * effScale, cz - 12.5f * effScale, 15.5f * effScale, 12.0f * effScale, -0.06f, effScale, localRng)
            }

            val isOasis = style == RegionStyle.OASIS
            for (i in 0 until houseCount) {
                val ring = if (i < 8) 1 else 2
                val idxInRing = if (ring == 1) i else i - 8
                val ringTotal = if (ring == 1) minOf(8, houseCount) else max(1, houseCount - 8)
                val ang = (idxInRing.toFloat() / ringTotal) * TWO_PI + (ring * 0.38f) + (localRng.nextFloat() - 0.5f) * 0.22f
                val rad = (if (ring == 1) 11.2f else 19.2f) * effScale + localRng.nextFloat() * 3.0f * effScale
                val hx = cx + cos(ang) * rad
                val hz = cz + sin(ang) * rad
                val hw = 2.45f + localRng.nextFloat() * 0.55f
                val hd = 1.98f + localRng.nextFloat() * 0.42f
                val stories = if (localRng.nextFloat() > 0.48f) 3 else 2
                val rot = (localRng.nextInt(4) * (PI * 0.5)).toFloat()
                target.addAnnoTownhouse(
                    hx, hz, rot, effScale,
                    hw, hd, stories,
                    pickWallFor(localRng, style), pickRoofFor(localRng, style),
                    flatOasis = isOasis && localRng.nextFloat() < 0.65f
                )
            }

            // Courtyard oak trees framing the town square & cottages
            for (t in 0 until 4) {
                val a = t * (PI.toFloat() * 0.5f) + 0.62f
                target.addCourtyardOak(cx + cos(a) * 14.5f * effScale, cz + sin(a) * 14.5f * effScale, effScale * 1.15f)
            }

            // Flush this town into tight bounding-sphere GPU chunks for ultra-fast frustum culling!
            target.flushRegion()
        }

        val sequentialRng = FastRng(18009)

        /**
         * Complete Anno 1800 settlement with locked-village craft:
         * Market Hall & colorful canvas stalls, radiating dirt roads, half-timbered townhouses,
         * warehouse & grain silo, enclosed sheep pasture with barn & well, golden swaying wheat fields,
         * plowed crop plots, courtyard oaks & landmark spire!
         */
        fun addAnnoSettlement(
            cx: Float, cz: Float,
            scale: Float,
            houseCount: Int,
            style: RegionStyle,
            hasMarketHall: Boolean = true,
            hasWarehouse: Boolean = true,
            hasPasture: Boolean = true,
            hasWheat: Boolean = true,
            hasTower: Boolean = false,
            skipWestSpoke: Boolean = false,
            skipEastSpoke: Boolean = false,
            skipNorthSpoke: Boolean = false,
            skipSouthSpoke: Boolean = false
        ) {
            val seed = 18009 + (++settlementSeedCounter) * 977
            if (pool != null) {
                settlementFutures.add(pool.submit(java.util.concurrent.Callable {
                    val localBuilder = RegionMeshBuilder()
                    emitSettlementInto(
                        localBuilder, FastRng(seed),
                        cx, cz, scale, houseCount, style,
                        hasMarketHall, hasWarehouse, hasPasture, hasWheat, hasTower,
                        skipWestSpoke, skipEastSpoke, skipNorthSpoke, skipSouthSpoke
                    )
                    localBuilder.build()
                }))
            } else {
                emitSettlementInto(
                    b, sequentialRng,
                    cx, cz, scale, houseCount, style,
                    hasMarketHall, hasWarehouse, hasPasture, hasWheat, hasTower,
                    skipWestSpoke, skipEastSpoke, skipNorthSpoke, skipSouthSpoke
                )
            }
        }

        // Helper for connecting two towns with a continuous smooth curved dirt highway
        fun addHighway(
            x0: Float, z0: Float,
            dx0: Float, dz0: Float,
            x3: Float, z3: Float,
            dx3: Float, dz3: Float,
            w0: Float, w3: Float = w0,
            maxStep: Float = 18f
        ) {
            val dist = hypot(x3 - x0, z3 - z0)
            val handle = dist * 0.34f
            b.addCurvedDirtRoad(
                x0, z0,
                x0 + dx0 * handle, z0 + dz0 * handle,
                x3 + dx3 * handle, z3 + dz3 * handle,
                x3, z3,
                widthStart = w0, widthEnd = w3,
                fadeStart = false, fadeEnd = false,
                allowLockedCoreBridge = false,
                maxStepLen = maxStep
            )
            b.flushDirtRoadChunk()
        }

        // Routes an external highway strictly dead-center & perpendicular through a Citadel Gatehouse opening!
        fun addHighwayThroughGate(
            gateNameKo: String,
            x0: Float, z0: Float,
            dx0: Float, dz0: Float,
            x3: Float, z3: Float,
            dx3: Float, dz3: Float,
            w0: Float, wGate: Float, w3: Float,
            maxStep: Float = 14f,
            fadeEnd: Boolean = false,
            midInX: Float? = null,
            midInZ: Float? = null
        ) {
            val gate = WorldGeography.citadelWallPlan.gateByName(gateNameKo)
            if (gate == null) {
                addHighway(x0, z0, dx0, dz0, x3, z3, dx3, dz3, w0, w3, maxStep)
                return
            }
            val ox = gate.outX
            val oz = gate.outZ
            val gateHalfClear = 12.5f
            val inX = gate.x - ox * gateHalfClear
            val inZ = gate.z - oz * gateHalfClear
            val outX = gate.x + ox * gateHalfClear
            val outZ = gate.z + oz * gateHalfClear

            // 1. Inside suburb plaza -> Inner gate threshold (arrives aligned straight into archway)
            if (midInX != null && midInZ != null) {
                val txM = inX - x0
                val tzM = inZ - z0
                val tLenM = max(1e-4f, hypot(txM, tzM))
                val mxDir = txM / tLenM
                val mzDir = tzM / tLenM
                val dA = hypot(midInX - x0, midInZ - z0)
                val hA = minOf(dA * 0.36f, 44f)
                b.addCurvedDirtRoad(
                    x0, z0,
                    x0 + dx0 * hA, z0 + dz0 * hA,
                    midInX - mxDir * hA, midInZ - mzDir * hA,
                    midInX, midInZ,
                    widthStart = w0, widthEnd = (w0 + wGate) * 0.5f,
                    fadeStart = false, fadeEnd = false,
                    allowLockedCoreBridge = false,
                    maxStepLen = 5.0f
                )
                val dB = hypot(inX - midInX, inZ - midInZ)
                val hB = minOf(dB * 0.36f, 48f)
                b.addCurvedDirtRoad(
                    midInX, midInZ,
                    midInX + mxDir * hB, midInZ + mzDir * hB,
                    inX - ox * hB, inZ - oz * hB,
                    inX, inZ,
                    widthStart = (w0 + wGate) * 0.5f, widthEnd = wGate,
                    fadeStart = false, fadeEnd = false,
                    allowLockedCoreBridge = false,
                    maxStepLen = 5.0f
                )
            } else {
                val dIn = hypot(inX - x0, inZ - z0)
                val hIn = minOf(dIn * 0.36f, 64f)
                b.addCurvedDirtRoad(
                    x0, z0,
                    x0 + dx0 * hIn, z0 + dz0 * hIn,
                    inX - ox * hIn, inZ - oz * hIn,
                    inX, inZ,
                    widthStart = w0, widthEnd = wGate,
                    fadeStart = false, fadeEnd = false,
                    allowLockedCoreBridge = false,
                    maxStepLen = minOf(maxStep, 5.0f)
                )
            }

            // 2. Straight centered passage right through the gatehouse archway & open double doors!
            b.addCurvedDirtRoad(
                inX, inZ,
                gate.x - ox * (gateHalfClear * 0.33f), gate.z - oz * (gateHalfClear * 0.33f),
                gate.x + ox * (gateHalfClear * 0.33f), gate.z + oz * (gateHalfClear * 0.33f),
                outX, outZ,
                widthStart = wGate, widthEnd = wGate,
                fadeStart = false, fadeEnd = false,
                allowLockedCoreBridge = false,
                maxStepLen = 3.2f
            )

            // 3. Outer gate threshold -> External regional highway destination
            val dOut = hypot(x3 - outX, z3 - outZ)
            val hOut = dOut * 0.34f
            b.addCurvedDirtRoad(
                outX, outZ,
                outX + ox * hOut, outZ + oz * hOut,
                x3 + dx3 * hOut, z3 + dz3 * hOut,
                x3, z3,
                widthStart = wGate, widthEnd = w3,
                fadeStart = false, fadeEnd = fadeEnd,
                allowLockedCoreBridge = false,
                maxStepLen = maxStep
            )
            b.flushDirtRoadChunk()
        }

        // Exact cubic-Bezier helper so every T-junction snaps to 0.00m on its parent road curve
        data class RoadCurve(
            val x0: Float, val z0: Float,
            val cx1: Float, val cz1: Float,
            val cx2: Float, val cz2: Float,
            val x3: Float, val z3: Float
        ) {
            fun evalX(t: Float): Float {
                val u = 1f - t
                return u * u * u * x0 + 3f * u * u * t * cx1 + 3f * u * t * t * cx2 + t * t * t * x3
            }
            fun evalZ(t: Float): Float {
                val u = 1f - t
                return u * u * u * z0 + 3f * u * u * t * cz1 + 3f * u * t * t * cz2 + t * t * t * z3
            }
            fun pointAtX(targetX: Float): FloatArray {
                var bestT = 0f
                var bestErr = Float.POSITIVE_INFINITY
                for (i in 0..96) {
                    val t = i / 96f
                    val err = abs(evalX(t) - targetX)
                    if (err < bestErr) {
                        bestErr = err
                        bestT = t
                    }
                }
                var lo = max(0f, bestT - 1f / 96f)
                var hi = minOf(1f, bestT + 1f / 96f)
                repeat(12) {
                    val m1 = lo + (hi - lo) * 0.333f
                    val m2 = lo + (hi - lo) * 0.667f
                    if (abs(evalX(m1) - targetX) < abs(evalX(m2) - targetX)) hi = m2 else lo = m1
                }
                val tm = (lo + hi) * 0.5f
                return floatArrayOf(evalX(tm), evalZ(tm))
            }
            fun pointAtZ(targetZ: Float): FloatArray {
                var bestT = 0f
                var bestErr = Float.POSITIVE_INFINITY
                for (i in 0..96) {
                    val t = i / 96f
                    val err = abs(evalZ(t) - targetZ)
                    if (err < bestErr) {
                        bestErr = err
                        bestT = t
                    }
                }
                var lo = max(0f, bestT - 1f / 96f)
                var hi = minOf(1f, bestT + 1f / 96f)
                repeat(12) {
                    val m1 = lo + (hi - lo) * 0.333f
                    val m2 = lo + (hi - lo) * 0.667f
                    if (abs(evalZ(m1) - targetZ) < abs(evalZ(m2) - targetZ)) hi = m2 else lo = m1
                }
                val tm = (lo + hi) * 0.5f
                return floatArrayOf(evalX(tm), evalZ(tm))
            }
        }

        fun emitCurve(
            c: RoadCurve,
            widthStart: Float,
            widthEnd: Float = widthStart,
            fadeStart: Boolean = false,
            fadeEnd: Boolean = false,
            allowLockedCoreBridge: Boolean = false,
            maxStepLen: Float = 4.0f
        ) {
            b.addCurvedDirtRoad(
                c.x0, c.z0, c.cx1, c.cz1, c.cx2, c.cz2, c.x3, c.z3,
                widthStart = widthStart, widthEnd = widthEnd,
                fadeStart = fadeStart, fadeEnd = fadeEnd,
                allowLockedCoreBridge = allowLockedCoreBridge,
                maxStepLen = maxStepLen
            )
        }

        // Precompute exact inner/outer Citadel Gateway Bezier curves so buildings can branch off with 0.00m precision
        fun computeGateInnerCurveA(
            gateNameKo: String,
            x0: Float, z0: Float, dx0: Float, dz0: Float,
            midInX: Float? = null, midInZ: Float? = null
        ): RoadCurve? {
            val gate = WorldGeography.citadelWallPlan.gateByName(gateNameKo) ?: return null
            val ox = gate.outX; val oz = gate.outZ
            val inX = gate.x - ox * 12.5f
            val inZ = gate.z - oz * 12.5f
            return if (midInX != null && midInZ != null) {
                val txM = inX - x0; val tzM = inZ - z0
                val tLenM = max(1e-4f, hypot(txM, tzM))
                val mxDir = txM / tLenM; val mzDir = tzM / tLenM
                val dA = hypot(midInX - x0, midInZ - z0)
                val hA = minOf(dA * 0.36f, 44f)
                RoadCurve(x0, z0, x0 + dx0 * hA, z0 + dz0 * hA, midInX - mxDir * hA, midInZ - mzDir * hA, midInX, midInZ)
            } else {
                val dIn = hypot(inX - x0, inZ - z0)
                val hIn = minOf(dIn * 0.36f, 64f)
                RoadCurve(x0, z0, x0 + dx0 * hIn, z0 + dz0 * hIn, inX - ox * hIn, inZ - oz * hIn, inX, inZ)
            }
        }

        fun computeGateOuterCurve(
            gateNameKo: String,
            x3: Float, z3: Float, dx3: Float, dz3: Float
        ): RoadCurve? {
            val gate = WorldGeography.citadelWallPlan.gateByName(gateNameKo) ?: return null
            val ox = gate.outX; val oz = gate.outZ
            val outX = gate.x + ox * 12.5f
            val outZ = gate.z + oz * 12.5f
            val dOut = hypot(x3 - outX, z3 - outZ)
            val hOut = dOut * 0.34f
            return RoadCurve(outX, outZ, outX + ox * hOut, outZ + oz * hOut, x3 + dx3 * hOut, z3 + dz3 * hOut, x3, z3)
        }

        // =========================================================================
        // 1. IMMEDIATE 1:1 SCALE ANNO 1800 SUBURBS & CONTINUOUS AURELIA ROAD NETWORK
        // Every building gate, village exit, and suburb plaza connects at exact
        // mathematically shared curve junctions (ZERO dead-ends, ZERO wall collisions!).
        // =========================================================================
        val ls = WorldGeography.OUTER_LANDMARK_SCALE
        if (WorldGeography.hasLockedCentralVillage) {

        // --- A. WEST GATEWAY & WEST MILITARY / INDUSTRIAL SPINE (x = -124.5) ---
        val westHwy = RoadCurve(-57.94f, 11.0f, -84.0f, 11.0f, -118.0f, 16.0f, -148.5f, 16.0f)
        emitCurve(westHwy, widthStart = 2.7f, widthEnd = 2.7f * 1.05f * ls, allowLockedCoreBridge = true, maxStepLen = 4.0f)

        val wJuncSpear = westHwy.pointAtX(WorldGeography.SPEAR_BARRACKS_X)
        val wJuncArchery = westHwy.pointAtX(WorldGeography.ARCHERY_BARRACKS_X)
        val wJuncSpine = westHwy.pointAtX(-124.5f)

        // Spearman Barracks Approach Lane: South Gate -> exact point on West Highway
        b.addCurvedDirtRoad(
            WorldGeography.SPEAR_BARRACKS_X, WorldGeography.SPEAR_BARRACKS_Z + 16.4f * ls,
            WorldGeography.SPEAR_BARRACKS_X, -7.0f,
            WorldGeography.SPEAR_BARRACKS_X, 3.0f,
            wJuncSpear[0], wJuncSpear[1],
            widthStart = 2.4f, widthEnd = 2.4f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = false, maxStepLen = 3.5f
        )
        // Archery Training Barracks Approach Lane: North Gate -> exact point on West Highway
        b.addCurvedDirtRoad(
            WorldGeography.ARCHERY_BARRACKS_X, WorldGeography.ARCHERY_BARRACKS_Z - 16.4f * ls,
            WorldGeography.ARCHERY_BARRACKS_X, 24.0f,
            WorldGeography.ARCHERY_BARRACKS_X, 18.0f,
            wJuncArchery[0], wJuncArchery[1],
            widthStart = 2.4f, widthEnd = 2.4f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = false, maxStepLen = 3.5f
        )
        // Continuous West Military & Industrial North Spine Avenue (x = -124.5 from West Highway to Mushroom/NW Flower)
        val wSpineX = -124.5f
        b.addCurvedDirtRoad(
            wJuncSpine[0], wJuncSpine[1],
            wSpineX, -36.0f,
            wSpineX, -88.0f,
            wSpineX, -138.0f,
            widthStart = 2.6f, widthEnd = 2.5f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = false, maxStepLen = 4.0f
        )
        // Siege Workshop Heavy-Wagon Boulevard: Siege South Gate -> exact West Spine junction (jSiegeWest)
        b.addCurvedDirtRoad(
            WorldGeography.SIEGE_WORKSHOP_X, WorldGeography.SIEGE_WORKSHOP_Z + 17.6f * ls,
            WorldGeography.SIEGE_WORKSHOP_X - 8.0f, -64.0f,
            -115.0f, -64.0f,
            wSpineX, -64.0f,
            widthStart = 2.6f, widthEnd = 2.5f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = false, maxStepLen = 3.5f
        )
        // Smelter Ingot Supply Lane: Smelter ACTUAL East Gate (lz = +1.0*ls) -> exact West Spine junction
        val smelterEastZ = WorldGeography.SMELTER_Z + 1.0f * ls
        b.addCurvedDirtRoad(
            WorldGeography.SMELTER_X + 20.4f * ls, smelterEastZ,
            -132.0f, smelterEastZ,
            -128.0f, smelterEastZ,
            wSpineX, smelterEastZ,
            widthStart = 2.4f, widthEnd = 2.4f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = false, maxStepLen = 3.0f
        )
        // Industrial Smelter South Ore Haulage Road: Smelter South Gate -> West Suburb North Plaza Edge (seamless!)
        b.addCurvedDirtRoad(
            WorldGeography.SMELTER_X, WorldGeography.SMELTER_Z + 16.8f * ls,
            -152.0f, -20.0f,
            -152.0f, -4.0f,
            -152.0f, 12.6f,
            widthStart = 2.6f, widthEnd = 2.5f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = false, maxStepLen = 3.5f
        )
        // Sawmill Lumber Supply Road: Sawmill East Gate -> exact West Spine junction
        b.addCurvedDirtRoad(
            WorldGeography.SAWMILL_X + 20.4f * ls, WorldGeography.SAWMILL_Z,
            -132.0f, WorldGeography.SAWMILL_Z,
            -128.0f, WorldGeography.SAWMILL_Z,
            wSpineX, WorldGeography.SAWMILL_Z,
            widthStart = 2.5f, widthEnd = 2.4f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = false, maxStepLen = 3.0f
        )
        // Sawmill South Haulage Link: Sawmill South Gate -> exact West Spine junction (clear of Smelter North wall)
        b.addCurvedDirtRoad(
            WorldGeography.SAWMILL_X, WorldGeography.SAWMILL_Z + 16.5f * ls,
            -152.0f, -77.0f,
            -138.0f, -75.0f,
            wSpineX, -75.0f,
            widthStart = 2.4f, widthEnd = 2.4f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = false, maxStepLen = 3.5f
        )
        // Mushroom Farm West Oak-Log Supply Lane: Mushroom Farm West Gate -> exact North end of West Spine
        b.addCurvedDirtRoad(
            WorldGeography.MUSHROOM_FARM_X - 20.0f * ls, WorldGeography.MUSHROOM_FARM_Z,
            -117.0f, WorldGeography.MUSHROOM_FARM_Z,
            -121.0f, WorldGeography.MUSHROOM_FARM_Z,
            wSpineX, WorldGeography.MUSHROOM_FARM_Z,
            widthStart = 2.4f, widthEnd = 2.4f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = false, maxStepLen = 3.0f
        )
        // Mushroom Farm South Harvest Lane: Mushroom Farm South Gate -> exact West Spine junction
        b.addCurvedDirtRoad(
            WorldGeography.MUSHROOM_FARM_X, WorldGeography.MUSHROOM_FARM_Z + 16.0f * ls,
            -102.0f, -116.0f,
            -114.0f, -116.0f,
            wSpineX, -116.0f,
            widthStart = 2.4f, widthEnd = 2.4f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = false, maxStepLen = 3.5f
        )
        // NW Flower Meadow Garden Lane: West Spine North End -> NW Flower Meadow SE Entry
        b.addCurvedDirtRoad(
            wSpineX, -138.0f,
            -132.0f, -141.0f,
            -136.0f, -144.0f,
            WorldGeography.NW_FLOWER_X + 12.0f, WorldGeography.NW_FLOWER_Z + 6.0f,
            widthStart = 2.3f, widthEnd = 2.2f,
            fadeStart = false, fadeEnd = true, allowLockedCoreBridge = false, maxStepLen = 3.5f
        )
        // Grand Troop Rally Point Military Assembly Boulevard: North Triumphal Gate -> exact West Spine junction on West Highway
        b.addCurvedDirtRoad(
            WorldGeography.RALLY_POINT_X, WorldGeography.RALLY_POINT_Z - 19.2f * ls,
            WorldGeography.RALLY_POINT_X - 18.0f, 68.0f,
            wSpineX, 44.0f,
            wJuncSpine[0], wJuncSpine[1],
            widthStart = 2.9f, widthEnd = 2.6f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = false, maxStepLen = 4.0f
        )
        addAnnoSettlement(
            -152f, 16f, scale = 1.05f, houseCount = 8, style = RegionStyle.EUROPEAN,
            hasMarketHall = false, hasWarehouse = true, hasPasture = true, hasWheat = true,
            skipEastSpoke = true, skipWestSpoke = true, skipNorthSpoke = true, skipSouthSpoke = true
        )

        // --- B. EAST GATEWAY & EAST MILITARY / ARTISAN SPINE (x = 124.5) ---
        val eastHwy = RoadCurve(52.94f, 11.0f, 82.0f, 11.0f, 120.0f, 8.0f, 153.5f, 8.0f)
        emitCurve(eastHwy, widthStart = 2.7f, widthEnd = 2.7f * 1.08f * ls, allowLockedCoreBridge = true, maxStepLen = 4.0f)

        val eJuncBarracks = eastHwy.pointAtX(WorldGeography.BARRACKS_X)
        val eSpineX = 124.5f
        val eJuncSpine = eastHwy.pointAtX(eSpineX)

        // Garrison Approach Lane: Sword Barracks South Gate -> exact point on East Highway
        b.addCurvedDirtRoad(
            WorldGeography.BARRACKS_X, WorldGeography.BARRACKS_Z + 16.4f * ls,
            WorldGeography.BARRACKS_X, -8.0f,
            WorldGeography.BARRACKS_X, 1.0f,
            eJuncBarracks[0], eJuncBarracks[1],
            widthStart = 2.4f, widthEnd = 2.4f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = false, maxStepLen = 3.5f
        )
        // Continuous East Military & Artisan Spine Avenue (x = 124.5 from East Highway north to Textile Hub)
        val textileHubZ = -135.7f
        b.addCurvedDirtRoad(
            eJuncSpine[0], eJuncSpine[1],
            eSpineX, -42.0f,
            eSpineX, -90.0f,
            eSpineX, textileHubZ,
            widthStart = 2.6f, widthEnd = 2.5f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = false, maxStepLen = 4.0f
        )
        // Cavalry Training Grounds Avenue: Cavalry South Gate -> exact East Spine junction
        b.addCurvedDirtRoad(
            WorldGeography.CAVALRY_BARRACKS_X, WorldGeography.CAVALRY_BARRACKS_Z + 17.6f * ls,
            WorldGeography.CAVALRY_BARRACKS_X + 8.0f, -64.0f,
            115.0f, -64.0f,
            eSpineX, -64.0f,
            widthStart = 2.5f, widthEnd = 2.4f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = false, maxStepLen = 3.5f
        )
        // Medical Clinic South Promenade: Clinic South Gate -> East Suburb North Plaza Edge (seamless!)
        b.addCurvedDirtRoad(
            WorldGeography.CLINIC_X, WorldGeography.CLINIC_Z + 16.6f * ls,
            154.0f, -22.0f,
            158.0f, -10.0f,
            158.0f, 3.8f,
            widthStart = 2.6f, widthEnd = 2.5f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = false, maxStepLen = 3.5f
        )
        // Medical Clinic West Emergency Lane: Clinic ACTUAL West Gate (lx = -18.8*ls, lz = +4.1*ls) -> exact East Spine junction
        val clinicWestZ = WorldGeography.CLINIC_Z + 4.1f * ls
        b.addCurvedDirtRoad(
            WorldGeography.CLINIC_X - 18.8f * ls, clinicWestZ,
            133.0f, clinicWestZ,
            128.5f, clinicWestZ,
            eSpineX, clinicWestZ,
            widthStart = 2.3f, widthEnd = 2.3f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = false, maxStepLen = 3.0f
        )
        // Pottery Workshop South Trade Lane: Pottery South Gate -> exact East Spine junction (clear of Clinic North fence)
        b.addCurvedDirtRoad(
            WorldGeography.POTTERY_X, WorldGeography.POTTERY_Z + 16.0f * ls,
            150.0f, -76.0f,
            137.0f, -74.0f,
            eSpineX, -74.0f,
            widthStart = 2.5f, widthEnd = 2.4f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = false, maxStepLen = 3.5f
        )
        // Pottery Workshop West Craft Lane: Pottery West Gate -> exact East Spine junction
        b.addCurvedDirtRoad(
            WorldGeography.POTTERY_X - 20.0f * ls, WorldGeography.POTTERY_Z,
            132.5f, WorldGeography.POTTERY_Z,
            128.5f, WorldGeography.POTTERY_Z,
            eSpineX, WorldGeography.POTTERY_Z,
            widthStart = 2.4f, widthEnd = 2.4f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = false, maxStepLen = 3.0f
        )
        // Grand Glassworks Artisan Boulevard Connections:
        // 1. Glassworks West Gate -> Pottery Workshop East Gate (newly opened East Artisan Gate!)
        b.addCurvedDirtRoad(
            WorldGeography.GLASSWORKS_X - 20.6f * ls, WorldGeography.GLASSWORKS_Z,
            186.0f, -97.0f,
            176.0f, -99.0f,
            WorldGeography.POTTERY_X + 20.0f * ls, WorldGeography.POTTERY_Z,
            widthStart = 2.6f, widthEnd = 2.5f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = false, maxStepLen = 3.5f
        )
        // 2. Glassworks North Gate -> Silkworm Farm South Gate (NE Artisan Quarter Link)
        b.addCurvedDirtRoad(
            WorldGeography.GLASSWORKS_X, WorldGeography.GLASSWORKS_Z - 16.6f * ls,
            208.0f, -118.0f,
            208.0f, -126.0f,
            WorldGeography.SILKWORM_FARM_X, WorldGeography.SILKWORM_FARM_Z + 16.6f * ls,
            widthStart = 2.4f, widthEnd = 2.4f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = false, maxStepLen = 3.5f
        )
        // NE Silk & Textile Production Chain Boulevard:
        // 1. Silkworm Farm West Gate -> Weaving Mill East Gate (Raw Silk Supply Road)
        b.addCurvedDirtRoad(
            WorldGeography.SILKWORM_FARM_X - 20.6f * ls, WorldGeography.SILKWORM_FARM_Z,
            184.0f, -149.0f,
            176.0f, -151.0f,
            WorldGeography.WEAVING_MILL_X + 20.6f * ls, WorldGeography.WEAVING_MILL_Z,
            widthStart = 2.5f, widthEnd = 2.5f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = false, maxStepLen = 3.5f
        )
        // 2. Weaving Mill West Gate -> Garment Workshop East Gate (Dyed Silk & Cloth Delivery Road)
        b.addCurvedDirtRoad(
            WorldGeography.WEAVING_MILL_X - 20.6f * ls, WorldGeography.WEAVING_MILL_Z,
            130.0f, -151.0f,
            122.0f, -149.0f,
            WorldGeography.GARMENT_WORKSHOP_X + 20.2f * ls, WorldGeography.GARMENT_WORKSHOP_Z,
            widthStart = 2.5f, widthEnd = 2.5f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = false, maxStepLen = 3.5f
        )
        // 3. Garment Workshop West Boutique Avenue -> North Suburb East Plaza Edge (tucked cleanly into plaza!)
        val garmentWestCurve = RoadCurve(
            WorldGeography.GARMENT_WORKSHOP_X - 20.2f * ls, WorldGeography.GARMENT_WORKSHOP_Z,
            64.0f, -147.0f,
            42.0f, -143.0f,
            19.6f, -142.0f
        )
        emitCurve(
            garmentWestCurve,
            widthStart = 2.6f, widthEnd = 2.5f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = false, maxStepLen = 3.5f
        )
        // 3b. Anno Tavern ("아노 주점") North Coaching Gate -> Cannon Foundry West Highway (exact junction on z = CANNON_WORKSHOP_Z)
        b.addCurvedDirtRoad(
            WorldGeography.TAVERN_X, WorldGeography.TAVERN_Z - 14.4f * ls,
            WorldGeography.TAVERN_X, WorldGeography.TAVERN_Z - 18.5f * ls,
            WorldGeography.TAVERN_X, WorldGeography.CANNON_WORKSHOP_Z + 4.5f,
            WorldGeography.TAVERN_X, WorldGeography.CANNON_WORKSHOP_Z,
            widthStart = 2.6f, widthEnd = 2.6f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = false, maxStepLen = 3.5f
        )
        // 3c. Anno Tavern ("아노 주점") South Beer-Garden Gate -> Garment Workshop West Boutique Avenue (0.00m curve junction!)
        val jTavernSouth = garmentWestCurve.pointAtX(WorldGeography.TAVERN_X)
        b.addCurvedDirtRoad(
            WorldGeography.TAVERN_X, WorldGeography.TAVERN_Z + 14.4f * ls,
            WorldGeography.TAVERN_X, WorldGeography.TAVERN_Z + 18.5f * ls,
            jTavernSouth[0], jTavernSouth[1] - 4.5f,
            jTavernSouth[0], jTavernSouth[1],
            widthStart = 2.6f, widthEnd = 2.5f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = false, maxStepLen = 3.5f
        )
        // 4. Garment Workshop South Gate -> exact North end of East Spine (Textile Hub)
        b.addCurvedDirtRoad(
            WorldGeography.GARMENT_WORKSHOP_X, WorldGeography.GARMENT_WORKSHOP_Z + 16.0f * ls,
            106.0f, textileHubZ,
            116.0f, textileHubZ,
            eSpineX, textileHubZ,
            widthStart = 2.4f, widthEnd = 2.4f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = false, maxStepLen = 3.5f
        )
        // 5. Weaving Mill South Trade Lane -> exact North end of East Spine (Textile Hub)
        b.addCurvedDirtRoad(
            WorldGeography.WEAVING_MILL_X, WorldGeography.WEAVING_MILL_Z + 16.8f * ls,
            148.0f, -135.5f,
            136.0f, textileHubZ,
            eSpineX, textileHubZ,
            widthStart = 2.4f, widthEnd = 2.4f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = false, maxStepLen = 3.5f
        )
        // 6. East Citadel Gateway Precomputation for Glassworks, Large Warehouse & Carriage Workshop exact junctions
        val eastCitadelInnerA = computeGateInnerCurveA("왕관 동부 성문", 162.8f, 8.0f, 1f, 0f, midInX = 274f, midInZ = 66f)
        val jGlassEastHwy = eastCitadelInnerA?.pointAtX(202.0f) ?: floatArrayOf(202.0f, 18.0f)
        val jLargeWhEastHwy = eastCitadelInnerA?.pointAtX(218.0f) ?: floatArrayOf(218.0f, 27.0f)
        val jCoachEastHwy = eastCitadelInnerA?.pointAtX(230.0f) ?: floatArrayOf(230.0f, 34.0f)
        val jBrickEastHwy = eastCitadelInnerA?.pointAtX(WorldGeography.BRICK_FACTORY_X) ?: floatArrayOf(WorldGeography.BRICK_FACTORY_X, 65.0f)
        val seCitadelInnerA = computeGateInnerCurveA("왕관 남동 성문", 35.4f, 138.0f, 1f, 0f)
        val jBrickSeHwy = seCitadelInnerA?.pointAtX(216.0f) ?: floatArrayOf(216.0f, 184.0f)
        val jEngSeHwy = seCitadelInnerA?.pointAtX(WorldGeography.ENGINEER_CAMP_X) ?: floatArrayOf(WorldGeography.ENGINEER_CAMP_X, 174.0f)

        // 7a. Glassworks South Gate -> Archaeologist Academy North Gate (0.00m flush academic promenade!)
        b.addCurvedDirtRoad(
            WorldGeography.GLASSWORKS_X, WorldGeography.GLASSWORKS_Z + 16.6f * ls,
            208.5f, -72.0f,
            209.5f, -64.0f,
            WorldGeography.ARCHAEOLOGY_ACADEMY_X, WorldGeography.ARCHAEOLOGY_ACADEMY_Z - 16.5f * ls,
            widthStart = 2.5f, widthEnd = 2.6f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = false, maxStepLen = 3.5f
        )
        // 7b. Archaeologist Academy South Gate -> exact junction on East Citadel Highway (closes NE Academic Loop!)
        b.addCurvedDirtRoad(
            WorldGeography.ARCHAEOLOGY_ACADEMY_X, WorldGeography.ARCHAEOLOGY_ACADEMY_Z + 16.5f * ls,
            208.5f, -22.0f,
            205.5f, -8.0f,
            jGlassEastHwy[0], jGlassEastHwy[1],
            widthStart = 2.6f, widthEnd = 2.6f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = false, maxStepLen = 3.5f
        )
        addAnnoSettlement(
            158f, 8f, scale = 1.08f, houseCount = 9, style = RegionStyle.EUROPEAN,
            hasMarketHall = true, hasWarehouse = false, hasPasture = true, hasWheat = true,
            skipWestSpoke = true, skipEastSpoke = true, skipNorthSpoke = true
        )

        // --- C. NORTH GATEWAY, TOWN HALL & POULTRY FARM ---
        val northHwy = RoadCurve(6.0f, -43.94f, 6.0f, -72.0f, 16.0f, -106.0f, 16.0f, -138.3f)
        emitCurve(northHwy, widthStart = 2.5f, widthEnd = 2.7f * 1.08f * ls, allowLockedCoreBridge = true, maxStepLen = 4.0f)

        // Grand Imperial Town Hall West Ceremonial Boulevard: exact North Avenue junction -> Town Hall West Plaza Rim
        val nJuncTownHall = northHwy.pointAtZ(-85.0f)
        b.addCurvedDirtRoad(
            nJuncTownHall[0], nJuncTownHall[1],
            13.0f, -85.0f,
            16.0f, -85.0f,
            19.0f, -85.0f,
            widthStart = 2.6f, widthEnd = 2.8f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = false, maxStepLen = 3.0f
        )
        // Grand Imperial Town Hall South Grand Entry: Village V4 (37, -44) -> Town Hall South Bollard Opening (46, -69.2)
        b.addCurvedDirtRoad(
            37.0f, -43.94f,
            37.0f, -54.0f,
            46.0f, -60.0f,
            WorldGeography.TOWN_HALL_X, -69.2f,
            widthStart = 2.5f, widthEnd = 2.8f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = true, maxStepLen = 3.5f
        )
        // Poultry Farm Harvest Lane: Village V0 (-24, -44) -> Poultry Farm South Gate (-38 - 4.8*ls, -84 + 12.6*ls)
        b.addCurvedDirtRoad(
            -24.0f, -43.94f,
            -24.0f, -56.0f,
            -38.0f, -64.0f,
            WorldGeography.POULTRY_FARM_X - 4.8f * ls, WorldGeography.POULTRY_FARM_Z + 12.6f * ls,
            widthStart = 2.5f, widthEnd = 2.4f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = true, maxStepLen = 3.5f
        )
        // Royal Armor Workshop & Arrow Workshop — North Arsenal Loop Road Network (zero dead-ends!)
        // 1. Armor Workshop East Royal Delivery Gate -> North Suburb West Plaza Edge (seamless!)
        b.addCurvedDirtRoad(
            WorldGeography.ARMOR_WORKSHOP_X + 20.4f * ls, WorldGeography.ARMOR_WORKSHOP_Z,
            -14.0f, -142.0f,
            2.0f, -142.0f,
            12.4f, -142.0f,
            widthStart = 2.6f, widthEnd = 2.6f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = false, maxStepLen = 3.5f
        )
        // 2. Armor Workshop North Arsenal Link -> Arrow Workshop South Gate (direct Arsenal Avenue!)
        b.addCurvedDirtRoad(
            WorldGeography.ARMOR_WORKSHOP_X, WorldGeography.ARMOR_WORKSHOP_Z - 16.4f * ls,
            WorldGeography.ARMOR_WORKSHOP_X, -164.0f,
            WorldGeography.ARROW_WORKSHOP_X, -174.0f,
            WorldGeography.ARROW_WORKSHOP_X, WorldGeography.ARROW_WORKSHOP_Z + 16.4f * ls,
            widthStart = 2.6f, widthEnd = 2.6f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = false, maxStepLen = 3.5f
        )
        // 3. Armor Workshop South Supply Gate -> North Highway (curves cleanly north of Poultry Farm!)
        val nJuncArmorSouth = northHwy.pointAtZ(-116.0f)
        b.addCurvedDirtRoad(
            WorldGeography.ARMOR_WORKSHOP_X, WorldGeography.ARMOR_WORKSHOP_Z + 16.4f * ls,
            -42.0f, -118.0f,
            -14.0f, -116.0f,
            nJuncArmorSouth[0], nJuncArmorSouth[1],
            widthStart = 2.5f, widthEnd = 2.5f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = false, maxStepLen = 3.5f
        )
        // 4. Arrow Workshop East Royal Highway Gate -> North Royal Gatehouse Highway (x = 16, z = -196)
        b.addCurvedDirtRoad(
            WorldGeography.ARROW_WORKSHOP_X + 20.4f * ls, WorldGeography.ARROW_WORKSHOP_Z,
            -14.0f, WorldGeography.ARROW_WORKSHOP_Z,
            4.0f, WorldGeography.ARROW_WORKSHOP_Z,
            16.0f, WorldGeography.ARROW_WORKSHOP_Z,
            widthStart = 2.6f, widthEnd = 2.7f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = false, maxStepLen = 3.5f
        )
        // 5. Royal Pike & Halberd Workshop East Gate -> North Arsenal Link (curves cleanly around SW corner of Arrow Workshop!)
        b.addCurvedDirtRoad(
            WorldGeography.PIKE_WORKSHOP_X + 20.4f * ls, WorldGeography.PIKE_WORKSHOP_Z,
            -70.0f, WorldGeography.PIKE_WORKSHOP_Z,
            -66.0f, -171.0f,
            WorldGeography.ARMOR_WORKSHOP_X, -171.0f,
            widthStart = 2.6f, widthEnd = 2.5f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = false, maxStepLen = 3.5f
        )
        // 6. Royal Pike & Halberd Workshop South Gate -> West Spine North End (-124.5, -138) (closes NW Military-Arsenal Loop!)
        b.addCurvedDirtRoad(
            WorldGeography.PIKE_WORKSHOP_X, WorldGeography.PIKE_WORKSHOP_Z + 16.4f * ls,
            -98.0f, -168.0f,
            wSpineX, -162.0f,
            wSpineX, -138.0f,
            widthStart = 2.5f, widthEnd = 2.5f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = false, maxStepLen = 3.5f
        )
        // 7. Royal Bronze Cannon Foundry West Grand Gate -> North Royal Gatehouse Highway (meets Arrow Workshop at North Arsenal Crossroads!)
        b.addCurvedDirtRoad(
            WorldGeography.CANNON_WORKSHOP_X - 20.4f * ls, WorldGeography.CANNON_WORKSHOP_Z,
            60.0f, WorldGeography.CANNON_WORKSHOP_Z,
            34.0f, WorldGeography.CANNON_WORKSHOP_Z,
            16.0f, WorldGeography.CANNON_WORKSHOP_Z,
            widthStart = 2.8f, widthEnd = 2.8f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = false, maxStepLen = 3.5f
        )
        // 8. Royal Bronze Cannon Foundry South Supply Gate -> NE Textile Boulevard junction (124.5, -150) (closes NE Arsenal-Artisan Loop!)
        b.addCurvedDirtRoad(
            WorldGeography.CANNON_WORKSHOP_X, WorldGeography.CANNON_WORKSHOP_Z + 16.4f * ls,
            106.0f, -172.0f,
            eSpineX, -168.0f,
            eSpineX, -150.0f,
            widthStart = 2.6f, widthEnd = 2.5f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = false, maxStepLen = 3.5f
        )
        // 9. Cannon Foundry East -> Royal Grand University West Cloister Gate (NE Royal Academic Promenade West)
        b.addCurvedDirtRoad(
            WorldGeography.CANNON_WORKSHOP_X + 20.4f * ls, WorldGeography.CANNON_WORKSHOP_Z,
            122.0f, -198.0f,
            130.0f, WorldGeography.UNIVERSITY_Z + 9.3f * ls,
            WorldGeography.UNIVERSITY_X - 22.0f * ls, WorldGeography.UNIVERSITY_Z + 9.3f * ls,
            widthStart = 2.6f, widthEnd = 2.8f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = false, maxStepLen = 3.5f
        )
        // 10. Royal Grand University East Cloister Gate -> Imperial Research Institute West Gate (Academic Promenade Bridge)
        b.addCurvedDirtRoad(
            WorldGeography.UNIVERSITY_X + 22.0f * ls, WorldGeography.UNIVERSITY_Z + 9.3f * ls,
            179.0f, WorldGeography.UNIVERSITY_Z + 9.3f * ls,
            188.0f, WorldGeography.RESEARCH_INSTITUTE_Z + 9.0f * ls,
            WorldGeography.RESEARCH_INSTITUTE_X - 21.0f * ls, WorldGeography.RESEARCH_INSTITUTE_Z + 9.0f * ls,
            widthStart = 2.8f, widthEnd = 2.8f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = false, maxStepLen = 3.5f
        )
        // 11. Royal Grand University South Ceremonial Portal -> Weaving Mill North Gate
        b.addCurvedDirtRoad(
            WorldGeography.UNIVERSITY_X, WorldGeography.UNIVERSITY_Z + 17.5f * ls,
            154.0f, -181.0f,
            152.5f, -173.0f,
            WorldGeography.WEAVING_MILL_X, WorldGeography.WEAVING_MILL_Z - 16.5f * ls,
            widthStart = 2.8f, widthEnd = 2.6f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = false, maxStepLen = 3.5f
        )
        // 12. Imperial Research Institute South Gate -> Silkworm Farm North Gate
        b.addCurvedDirtRoad(
            WorldGeography.RESEARCH_INSTITUTE_X, WorldGeography.RESEARCH_INSTITUTE_Z + 17.0f * ls,
            211.0f, -180.0f,
            209.5f, -170.0f,
            WorldGeography.SILKWORM_FARM_X, WorldGeography.SILKWORM_FARM_Z - 16.5f * ls,
            widthStart = 2.6f, widthEnd = 2.5f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = false, maxStepLen = 3.5f
        )
        // 13. Silkworm Farm East Gate -> Grand Imperial Sanctuary West Pilgrim Gate (Sacred Pilgrimage Avenue)
        b.addCurvedDirtRoad(
            WorldGeography.SILKWORM_FARM_X + 20.5f * ls, WorldGeography.SILKWORM_FARM_Z,
            234.0f, -145.0f,
            243.0f, WorldGeography.SANCTUARY_Z + 7.9f * ls,
            WorldGeography.SANCTUARY_X - 22.5f * ls, WorldGeography.SANCTUARY_Z + 7.9f * ls,
            widthStart = 2.6f, widthEnd = 2.8f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = false, maxStepLen = 3.5f
        )
        // 14. Imperial Research Institute East Gate -> Grand Imperial Sanctuary West Pilgrim Approach (Academic-Sacred Promenade)
        b.addCurvedDirtRoad(
            WorldGeography.RESEARCH_INSTITUTE_X + 21.0f * ls, WorldGeography.RESEARCH_INSTITUTE_Z + 9.0f * ls,
            238.0f, -184.0f,
            241.0f, -162.0f,
            WorldGeography.SANCTUARY_X - 22.5f * ls, WorldGeography.SANCTUARY_Z + 7.9f * ls,
            widthStart = 2.6f, widthEnd = 2.8f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = false, maxStepLen = 3.5f
        )
        // 15. Grand Imperial Sanctuary South Triumphal Portal -> Glassworks East-South Pilgrim Way
        val sanctuarySouthCurve = RoadCurve(
            WorldGeography.SANCTUARY_X, WorldGeography.SANCTUARY_Z + 18.0f * ls,
            266.0f, -116.0f,
            248.0f, -100.0f,
            WorldGeography.GLASSWORKS_X + 20.5f * ls, WorldGeography.GLASSWORKS_Z
        )
        emitCurve(sanctuarySouthCurve, widthStart = 2.8f, widthEnd = 2.5f, allowLockedCoreBridge = false, maxStepLen = 3.5f)
        // 16. Woodland Scout Training Camp ("아노 척후병 훈련소") West Ranger Gate -> Sanctuary South Triumphal Portal
        b.addCurvedDirtRoad(
            WorldGeography.SCOUT_CAMP_X - 20.2f * ls, WorldGeography.SCOUT_CAMP_Z,
            304.0f, -134.0f,
            288.0f, -126.0f,
            WorldGeography.SANCTUARY_X, WorldGeography.SANCTUARY_Z + 18.0f * ls,
            widthStart = 2.5f, widthEnd = 2.7f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = false, maxStepLen = 3.5f
        )
        // 17. Woodland Scout Training Camp South Patrol Gate -> exact junction on Sanctuary-Glassworks Pilgrim Way (closes NE Frontier Loop!)
        val jScoutPilgrim = sanctuarySouthCurve.pointAtZ(-116.5f)
        b.addCurvedDirtRoad(
            WorldGeography.SCOUT_CAMP_X, WorldGeography.SCOUT_CAMP_Z + 16.2f * ls,
            322.0f, -118.0f,
            296.0f, -116.5f,
            jScoutPilgrim[0], jScoutPilgrim[1],
            widthStart = 2.5f, widthEnd = 2.6f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = false, maxStepLen = 3.5f
        )
        addAnnoSettlement(
            16f, -142f, scale = 1.08f, houseCount = 8, style = RegionStyle.EUROPEAN,
            hasMarketHall = false, hasWarehouse = true, hasPasture = false, hasWheat = true, hasTower = true,
            skipSouthSpoke = true, skipNorthSpoke = true, skipEastSpoke = true, skipWestSpoke = true
        )

        // --- D. SOUTH GATEWAY, PIG FARM, CATTLE RANCH, HORSE STABLES, MARKETPLACE & WAREHOUSE HUB ---
        val southHwy = RoadCurve(21.0f, 54.94f, 21.0f, 78.0f, 32.0f, 106.0f, 32.0f, 134.5f)
        emitCurve(southHwy, widthStart = 2.6f, widthEnd = 2.7f * 1.05f * ls, allowLockedCoreBridge = true, maxStepLen = 4.0f)

        // Pig Farm Country Lane: Village V0 South (-24, 49) -> Pig Farm North Gate (-32, 82 - 13.5*ls)
        b.addCurvedDirtRoad(
            -24.0f, 48.94f,
            -24.0f, 58.0f,
            -32.0f, 62.0f,
            WorldGeography.PIG_FARM_X, WorldGeography.PIG_FARM_Z - 13.5f * ls,
            widthStart = 2.5f, widthEnd = 2.4f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = true, maxStepLen = 3.5f
        )
        // Cattle Ranch Pasture Lane: Village H6 East (53, 41) -> Cattle Ranch West Archway Gate (98 - 18*ls, 44 - 1.6*ls)
        b.addCurvedDirtRoad(
            52.94f, 41.0f,
            63.0f, 41.0f,
            74.0f, WorldGeography.CATTLE_RANCH_Z - 1.6f * ls,
            WorldGeography.CATTLE_RANCH_X - 18.0f * ls, WorldGeography.CATTLE_RANCH_Z - 1.6f * ls,
            widthStart = 2.4f, widthEnd = 2.5f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = true, maxStepLen = 3.5f
        )
        // Horse Stables Ranch Lane: exact point on South Avenue -> Horse Stables West Entrance Arch
        val horseStableGateZ = WorldGeography.HORSE_STABLE_Z + 0.7f * ls
        val sJuncStable = southHwy.pointAtZ(horseStableGateZ)
        b.addCurvedDirtRoad(
            sJuncStable[0], sJuncStable[1],
            35.0f, horseStableGateZ,
            43.0f, horseStableGateZ,
            WorldGeography.HORSE_STABLE_X - 18.0f * ls, horseStableGateZ,
            widthStart = 2.4f, widthEnd = 2.4f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = false, maxStepLen = 3.5f
        )
        // Grand Marketplace North Trade Boulevard: Marketplace North Gate -> exact East Spine junction on East Highway
        val mktNorthCurve = RoadCurve(
            WorldGeography.MARKETPLACE_X, WorldGeography.MARKETPLACE_Z - 17.0f * ls,
            124.5f, 56.0f,
            124.5f, 30.0f,
            eJuncSpine[0], eJuncSpine[1]
        )
        emitCurve(mktNorthCurve, widthStart = 2.6f, widthEnd = 2.5f, maxStepLen = 4.0f)

        // Grand Marketplace West Promenade: Marketplace West Gate -> exact point on South Avenue
        val sJuncMarketWest = southHwy.pointAtZ(114.0f)
        b.addCurvedDirtRoad(
            WorldGeography.MARKETPLACE_X - 20.6f * ls, WorldGeography.MARKETPLACE_Z,
            92.5f, 107.0f,
            62.0f, 112.0f,
            sJuncMarketWest[0], sJuncMarketWest[1],
            widthStart = 2.5f, widthEnd = 2.4f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = false, maxStepLen = 4.0f
        )
        // Grand Marketplace South Promenade Entry -> exact point on Southeast Citadel Highway
        val seCitadelInner = computeGateInnerCurveA("왕관 남동 성문", 35.4f, 138.0f, 1f, 0f)
        val jMarketSouthSeHwy = seCitadelInner?.pointAtX(126.0f) ?: floatArrayOf(126.0f, 148.0f)
        b.addCurvedDirtRoad(
            WorldGeography.MARKETPLACE_X, WorldGeography.MARKETPLACE_Z + 16.4f * ls,
            121.0f, 118.0f,
            124.0f, 132.0f,
            jMarketSouthSeHwy[0], jMarketSouthSeHwy[1],
            widthStart = 2.6f, widthEnd = 2.6f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = false, maxStepLen = 3.5f
        )
        // SE Logistics Hub Trade Corridor: Marketplace East Gate (newly opened!) -> Medium Warehouse ACTUAL West Gate (lz = +4.5*ls)
        val medWhWestZ = WorldGeography.MEDIUM_WAREHOUSE_Z + 4.5f * ls
        b.addCurvedDirtRoad(
            WorldGeography.MARKETPLACE_X + 20.6f * ls, WorldGeography.MARKETPLACE_Z,
            145.5f, 92.5f,
            153.5f, medWhWestZ,
            WorldGeography.MEDIUM_WAREHOUSE_X - 16.4f * ls, medWhWestZ,
            widthStart = 2.6f, widthEnd = 2.6f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = false, maxStepLen = 3.5f
        )
        // Small Warehouse North-South Freight Link: Small Warehouse South Gate -> Medium Warehouse North Gate
        val whLinkCurve = RoadCurve(
            WorldGeography.SMALL_WAREHOUSE_X, WorldGeography.SMALL_WAREHOUSE_Z + 11.4f * ls,
            170.0f, 72.0f,
            172.0f, 78.0f,
            WorldGeography.MEDIUM_WAREHOUSE_X, WorldGeography.MEDIUM_WAREHOUSE_Z - 14.8f * ls
        )
        emitCurve(whLinkCurve, widthStart = 2.3f, widthEnd = 2.4f, maxStepLen = 3.5f)

        // Small Warehouse West Supply Lane: Small Warehouse West Gate -> exact point on Marketplace North Boulevard
        val jSmallWhMkt = mktNorthCurve.pointAtZ(WorldGeography.SMALL_WAREHOUSE_Z)
        b.addCurvedDirtRoad(
            WorldGeography.SMALL_WAREHOUSE_X - 13.4f * ls, WorldGeography.SMALL_WAREHOUSE_Z,
            146.0f, 58.0f,
            135.0f, 58.0f,
            jSmallWhMkt[0], jSmallWhMkt[1],
            widthStart = 2.3f, widthEnd = 2.4f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = false, maxStepLen = 3.5f
        )
        // Large Imperial Warehouse Main Freight Avenue: Large Warehouse West Gate -> exact point on Small-to-Medium Freight Link
        val jLargeWhMed = whLinkCurve.pointAtZ(76.0f)
        b.addCurvedDirtRoad(
            WorldGeography.LARGE_WAREHOUSE_X - 23.6f * ls, WorldGeography.LARGE_WAREHOUSE_Z,
            196.0f, 81.0f,
            184.0f, 77.0f,
            jLargeWhMed[0], jLargeWhMed[1],
            widthStart = 3.0f, widthEnd = 2.6f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = false, maxStepLen = 3.5f
        )
        // Large Warehouse North Highway Spur: Large Warehouse North Gate -> exact junction on East Citadel Highway
        val lwNorthCurve = RoadCurve(
            WorldGeography.LARGE_WAREHOUSE_X, WorldGeography.LARGE_WAREHOUSE_Z - 19.6f * ls,
            223.0f, 52.0f,
            220.0f, 40.0f,
            jLargeWhEastHwy[0], jLargeWhEastHwy[1]
        )
        emitCurve(lwNorthCurve, widthStart = 2.9f, widthEnd = 2.8f, maxStepLen = 4.0f)

        // Royal Coachworks West Delivery Avenue: Carriage Workshop West Gate -> exact junction on East Citadel Highway
        b.addCurvedDirtRoad(
            WorldGeography.CARRIAGE_WORKSHOP_X - 20.6f * ls, WorldGeography.CARRIAGE_WORKSHOP_Z,
            240.0f, 28.0f,
            235.0f, jCoachEastHwy[1],
            jCoachEastHwy[0], jCoachEastHwy[1],
            widthStart = 2.8f, widthEnd = 2.7f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = false, maxStepLen = 3.5f
        )
        // Royal Coachworks South Logistics Link: Carriage Workshop South Gate -> exact point on Large Warehouse North Spur
        val jCoachSouthLw = lwNorthCurve.pointAtZ(49.0f)
        b.addCurvedDirtRoad(
            WorldGeography.CARRIAGE_WORKSHOP_X, WorldGeography.CARRIAGE_WORKSHOP_Z + 16.6f * ls,
            258.0f, 49.0f,
            240.0f, 49.0f,
            jCoachSouthLw[0], jCoachSouthLw[1],
            widthStart = 2.5f, widthEnd = 2.6f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = false, maxStepLen = 3.5f
        )
        // Victorian Brick Factory ("아노 벽돌 공장") North Freight Avenue -> exact junction on East Citadel Highway
        b.addCurvedDirtRoad(
            WorldGeography.BRICK_FACTORY_X, WorldGeography.BRICK_FACTORY_Z - 16.4f * ls,
            WorldGeography.BRICK_FACTORY_X, 86.0f,
            WorldGeography.BRICK_FACTORY_X, 75.0f,
            jBrickEastHwy[0], jBrickEastHwy[1],
            widthStart = 2.7f, widthEnd = 2.8f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = false, maxStepLen = 3.5f
        )
        // Victorian Brick Factory West Dispatch Road -> exact junction on Southeast Citadel Highway (closes SE Industrial Loop!)
        val brickWestCurve = RoadCurve(
            WorldGeography.BRICK_FACTORY_X - 20.4f * ls, WorldGeography.BRICK_FACTORY_Z,
            244.0f, 122.0f,
            230.0f, 154.0f,
            jBrickSeHwy[0], jBrickSeHwy[1]
        )
        emitCurve(brickWestCurve, widthStart = 2.7f, widthEnd = 2.8f, allowLockedCoreBridge = false, maxStepLen = 3.5f)
        // Combat Engineer Training Camp ("아노 공병 훈련소") South Triumphal Gate -> exact junction on Southeast Citadel Highway
        b.addCurvedDirtRoad(
            WorldGeography.ENGINEER_CAMP_X, WorldGeography.ENGINEER_CAMP_Z + 16.4f * ls,
            WorldGeography.ENGINEER_CAMP_X, 158.0f,
            WorldGeography.ENGINEER_CAMP_X, 166.0f,
            jEngSeHwy[0], jEngSeHwy[1],
            widthStart = 2.7f, widthEnd = 2.8f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = false, maxStepLen = 3.5f
        )
        // Combat Engineer Training Camp East Supply Gate -> exact junction on Brick Factory West Dispatch Road (closes SE Military-Industrial Loop!)
        val jEngBrickWest = brickWestCurve.pointAtZ(WorldGeography.ENGINEER_CAMP_Z)
        b.addCurvedDirtRoad(
            WorldGeography.ENGINEER_CAMP_X + 20.4f * ls, WorldGeography.ENGINEER_CAMP_Z,
            216.0f, WorldGeography.ENGINEER_CAMP_Z,
            228.0f, WorldGeography.ENGINEER_CAMP_Z,
            jEngBrickWest[0], jEngBrickWest[1],
            widthStart = 2.6f, widthEnd = 2.7f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = false, maxStepLen = 3.5f
        )

        // --- E. SW AGRICULTURAL TERRACE (ORCHARD, HERO FLOWER MEADOW, VINEYARD, WINERY) ---
        // Fruit Orchard Harvest Lane: Orchard East Gate -> exact point on South Avenue
        val sJuncOrchard = southHwy.pointAtZ(WorldGeography.ORCHARD_Z)
        b.addCurvedDirtRoad(
            WorldGeography.ORCHARD_X + 21.5f * ls, WorldGeography.ORCHARD_Z,
            2.0f, WorldGeography.ORCHARD_Z,
            16.0f, WorldGeography.ORCHARD_Z,
            sJuncOrchard[0], sJuncOrchard[1],
            widthStart = 2.5f, widthEnd = 2.4f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = false, maxStepLen = 3.5f
        )
        // Hero Flower Meadow Garden Path: Flower Meadow East Entry -> Fruit Orchard West Gate
        b.addCurvedDirtRoad(
            WorldGeography.HERO_FLOWER_X + 19.5f, WorldGeography.HERO_FLOWER_Z,
            -68.0f, 142.0f,
            -58.0f, 136.0f,
            WorldGeography.ORCHARD_X - 21.0f * ls, WorldGeography.ORCHARD_Z,
            widthStart = 2.2f, widthEnd = 2.3f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = false, maxStepLen = 3.5f
        )
        // 1. Vineyard North Gate -> West Suburb South Plaza Edge (seamless directly into plaza!)
        b.addCurvedDirtRoad(
            WorldGeography.VINEYARD_X, WorldGeography.VINEYARD_Z - 16.8f * ls,
            -157.0f, 60.0f,
            -152.0f, 40.0f,
            -152.0f, 19.5f,
            widthStart = 2.5f, widthEnd = 2.5f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = false, maxStepLen = 3.5f
        )
        // 2. Vineyard South Gate -> Winery North Gate (Direct Grape Harvest Cart Lane!)
        b.addCurvedDirtRoad(
            WorldGeography.VINEYARD_X, WorldGeography.VINEYARD_Z + 16.8f * ls,
            -158.0f, 114.0f,
            -158.0f, 122.0f,
            WorldGeography.WINERY_X, WorldGeography.WINERY_Z - 16.8f * ls,
            widthStart = 2.6f, widthEnd = 2.6f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = false, maxStepLen = 3.5f
        )
        // 3. Winery East Wine-Dispatch Gate -> Hero Flower Meadow West Entry
        b.addCurvedDirtRoad(
            WorldGeography.WINERY_X + 20.5f * ls, WorldGeography.WINERY_Z,
            -132.0f, 145.0f,
            -126.0f, 146.0f,
            WorldGeography.HERO_FLOWER_X - 19.5f, WorldGeography.HERO_FLOWER_Z,
            widthStart = 2.5f, widthEnd = 2.3f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = false, maxStepLen = 3.5f
        )
        addAnnoSettlement(
            32f, 138f, scale = 1.05f, houseCount = 8, style = RegionStyle.EUROPEAN,
            hasMarketHall = false, hasWarehouse = false, hasPasture = true, hasWheat = true,
            skipNorthSpoke = true, skipSouthSpoke = true, skipEastSpoke = true
        )

        // =========================================================================
        // 2. AURELIA CROWN CONTINENT (5 Fortress Gate Highways, Regional Towns, Waterfront & Coastal Estates)
        // Central alpine mountain (z = -375..-1560, x = -1350..1550) is kept 100% pure terrain
        // with zero towns or roads crossing its slopes.
        // =========================================================================
        // Every road leaving the Citadel Fortress passes strictly dead-center & perpendicular through its Gatehouse
        // and tucks cleanly under both origin suburb & destination regional town stone plazas!
        addHighwayThroughGate(
            "왕관 서부 성문",
            -155.2f, 16f, -1f, 0f,
            -1103.5f, -280f, 1f, 0f,
            w0 = 2.8f, wGate = 3.3f, w3 = 9.4f, maxStep = 14f
        )
        addHighwayThroughGate(
            "왕관 동부 성문",
            162.8f, 8f, 1f, 0f,
            762.5f, 340f, -1f, 0f,
            w0 = 2.9f, wGate = 3.4f, w3 = 9.8f, maxStep = 14f,
            midInX = 274f, midInZ = 66f
        )
        addHighwayThroughGate(
            "왕관 남부 성문",
            32f, 141.4f, 0f, 1f,
            -624.0f, 560f, 1f, 0f,
            w0 = 2.8f, wGate = 3.3f, w3 = 9.2f, maxStep = 14f
        )
        // Grand Flower Meadow Botanical Spur: exact point on South Citadel Highway (outside wall!) -> Grand Flower NE Entry
        val southCitadelOuter = computeGateOuterCurve("왕관 남부 성문", -624.0f, 560f, 1f, 0f)
        if (southCitadelOuter != null) {
            val jGrandFlower = southCitadelOuter.pointAtX(-74.0f)
            b.addCurvedDirtRoad(
                jGrandFlower[0], jGrandFlower[1],
                -75.0f, (jGrandFlower[1] + WorldGeography.GRAND_FLOWER_Z - 18f) * 0.5f,
                -76.0f, WorldGeography.GRAND_FLOWER_Z - 26f,
                WorldGeography.GRAND_FLOWER_X + 16.0f, WorldGeography.GRAND_FLOWER_Z - 18.0f,
                widthStart = 3.0f, widthEnd = 2.6f,
                fadeStart = false, fadeEnd = true, allowLockedCoreBridge = false, maxStepLen = 4.5f
            )
            b.flushDirtRoadChunk()
        }
        addHighwayThroughGate(
            "왕관 남동 성문",
            35.4f, 138f, 1f, 0f,
            780f, 355.5f, 0f, 1f,
            w0 = 2.8f, wGate = 3.3f, w3 = 9.8f, maxStep = 14f
        )
        // North Royal Gatehouse Road: North Suburb -> dead-center through North Gate -> northern meadow (clear of alpine mountain z=-375)
        addHighwayThroughGate(
            "왕관 북부 성문",
            16f, -145.4f, 0f, -1f,
            16f, -314f, 0f, 1f,
            w0 = 2.7f, wGate = 3.2f, w3 = 3.4f, maxStep = 6.0f, fadeEnd = true
        )
        addHighway(-1120f, -265.5f, 0f, 1f, -656.0f, 560f, -1f, 0f, 9.4f, 9.2f, maxStep = 18f)

        addAnnoSettlement(
            780f, 340f, scale = 3.8f, houseCount = 12, style = RegionStyle.EUROPEAN,
            hasMarketHall = true, hasWarehouse = true, hasPasture = true, hasWheat = true,
            skipWestSpoke = true, skipEastSpoke = true, skipNorthSpoke = true, skipSouthSpoke = true
        )
        // Grand Riverfront Trading Post, Harbor & Shipyard Trade Highways (East Regional Town Plaza -> 3 Waterfront Gates + Continuous Waterfront Promenade!)
        val tradingPostPose = WorldGeography.tradingPostSite
        val harborPose = WorldGeography.harborSite
        val shipyardPose = WorldGeography.shipyardSite
        addHighway(
            797.5f, 340f, 1f, -0.35f,
            tradingPostPose.landGateX, tradingPostPose.landGateZ, -tradingPostPose.toWaterX, -tradingPostPose.toWaterZ,
            6.8f, 4.4f, maxStep = 12f
        )
        addHighway(
            797.5f, 340f, 1f, -0.10f,
            harborPose.landGateX, harborPose.landGateZ, -harborPose.toWaterX, -harborPose.toWaterZ,
            7.0f, 4.4f, maxStep = 12f
        )
        addHighway(
            797.5f, 340f, 1f, 0.20f,
            shipyardPose.landGateX, shipyardPose.landGateZ, -shipyardPose.toWaterX, -shipyardPose.toWaterZ,
            7.0f, 4.4f, maxStep = 12f
        )
        b.addCurvedDirtRoad(
            tradingPostPose.landGateX, tradingPostPose.landGateZ,
            tradingPostPose.landGateX + tradingPostPose.alongX * 26f - tradingPostPose.toWaterX * 6f,
            tradingPostPose.landGateZ + tradingPostPose.alongZ * 26f - tradingPostPose.toWaterZ * 6f,
            harborPose.landGateX - harborPose.alongX * 26f - harborPose.toWaterX * 6f,
            harborPose.landGateZ - harborPose.alongZ * 26f - harborPose.toWaterZ * 6f,
            harborPose.landGateX, harborPose.landGateZ,
            widthStart = 4.2f, widthEnd = 4.2f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = false, maxStepLen = 5.5f
        )
        b.addCurvedDirtRoad(
            harborPose.landGateX, harborPose.landGateZ,
            harborPose.landGateX + harborPose.alongX * 28f - harborPose.toWaterX * 6f,
            harborPose.landGateZ + harborPose.alongZ * 28f - harborPose.toWaterZ * 6f,
            shipyardPose.landGateX - shipyardPose.alongX * 28f - shipyardPose.toWaterX * 6f,
            shipyardPose.landGateZ - shipyardPose.alongZ * 28f - shipyardPose.toWaterZ * 6f,
            shipyardPose.landGateX, shipyardPose.landGateZ,
            widthStart = 4.2f, widthEnd = 4.2f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = false, maxStepLen = 5.5f
        )
        // Coastal Estates Highway Network: East Regional Town -> Sugarcane Plantation <-> Salt Pan <-> Sand Quarry
        val spSite = WorldGeography.saltPanSite
        val scSite = WorldGeography.sugarcaneSite
        val sqSite = WorldGeography.sandQuarrySite
        val scGateX = scSite.centerX - scSite.toSeaX * 22f
        val scGateZ = scSite.centerZ - scSite.toSeaZ * 22f
        val spGateX = spSite.centerX - spSite.toSeaX * 22f
        val spGateZ = spSite.centerZ - spSite.toSeaZ * 22f
        val sqGateX = sqSite.centerX - sqSite.toSeaX * 22f
        val sqGateZ = sqSite.centerZ - sqSite.toSeaZ * 22f
        addHighway(
            792.0f, 354.0f, 0.55f, 0.84f,
            scGateX, scGateZ, -scSite.toSeaX, -scSite.toSeaZ,
            6.2f, 3.6f, maxStep = 14f
        )
        val midCoastX = (spGateX + scGateX) * 0.5f - (spSite.toSeaX + scSite.toSeaX) * 14f
        val midCoastZ = (spGateZ + scGateZ) * 0.5f - (spSite.toSeaZ + scSite.toSeaZ) * 14f
        b.addCurvedDirtRoad(
            spGateX, spGateZ,
            midCoastX, midCoastZ,
            midCoastX, midCoastZ,
            scGateX, scGateZ,
            widthStart = 3.4f, widthEnd = 3.4f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = false, maxStepLen = 8.0f
        )
        val midQuarryX = (spGateX + sqGateX) * 0.5f - (spSite.toSeaX + sqSite.toSeaX) * 32f
        val midQuarryZ = (spGateZ + sqGateZ) * 0.5f - (spSite.toSeaZ + sqSite.toSeaZ) * 32f
        b.addCurvedDirtRoad(
            spGateX, spGateZ,
            midQuarryX, midQuarryZ,
            midQuarryX, midQuarryZ,
            sqGateX, sqGateZ,
            widthStart = 3.4f, widthEnd = 3.6f,
            fadeStart = false, fadeEnd = false, allowLockedCoreBridge = false, maxStepLen = 12.0f
        )
        b.flushDirtRoadChunk()
        addAnnoSettlement(-1120f, -280f, scale = 3.6f, houseCount = 12, style = RegionStyle.COASTAL, hasMarketHall = true, hasWarehouse = true, hasPasture = false, hasWheat = true, hasTower = true, skipEastSpoke = true, skipNorthSpoke = true, skipSouthSpoke = true)
        addAnnoSettlement(-640f, 560f, scale = 3.5f, houseCount = 10, style = RegionStyle.EUROPEAN, hasMarketHall = true, hasWarehouse = false, hasPasture = true, hasWheat = true, skipEastSpoke = true, skipWestSpoke = true)
        }

        // Helper guaranteeing every outer-continent settlement sits strictly on dry flat-to-rolling land,
        // completely clear of every river, lake, ocean shoreline, and specialized mine/quarry/forest zone.
        fun findSafeDrySpot(prefX: Float, prefZ: Float): FloatArray? {
            fun isSpotSafe(x: Float, z: Float): Boolean {
                if (WorldGeography.continentMask(x, z) < 0.24f) return false
                val s = WorldGeography.sampleTerrain(x, z)
                if (s.waterDepth > 0f || s.height < 8f || s.height > 170f) return false
                if (WorldGeography.isNearAnyExpandedRiver(x, z, extraMargin = 220f)) return false
                if (WorldGeography.isInsideSpecializedTerrainZone(x, z)) return false
                for (lake in WorldGeography.expandedLakes) {
                    if (lake.normDist(x, z) < 1.38f) return false
                }
                return true
            }
            if (isSpotSafe(prefX, prefZ)) return floatArrayOf(prefX, prefZ)
            var rad = 120f
            while (rad <= 860f) {
                for (k in 0 until 12) {
                    val ang = (k.toFloat() / 12f) * TWO_PI
                    val tx = prefX + cos(ang) * rad
                    val tz = prefZ + sin(ang) * rad
                    if (isSpotSafe(tx, tz)) return floatArrayOf(tx, tz)
                }
                rad += 120f
            }
            return null
        }

        fun connectResolvedTowns(
            a: FloatArray?,
            bPt: FloatArray?,
            w0: Float,
            w1: Float,
            tuckA: Float = 19.5f,
            tuckB: Float = 19.5f,
            maxStep: Float = 28f
        ) {
            if (a == null || bPt == null) return
            val dx = bPt[0] - a[0]
            val dz = bPt[1] - a[1]
            val dist = hypot(dx, dz)
            if (dist < 220f) return
            val nx = dx / dist
            val nz = dz / dist
            addHighway(
                a[0] + nx * tuckA, a[1] + nz * tuckA, nx, nz,
                bPt[0] - nx * tuckB, bPt[1] - nz * tuckB, -nx, -nz,
                w0, w1, maxStep = maxStep
            )
        }

        if (WorldGeography.isDonutContinentMode) {
            // =========================================================================
            // ULTRA-LARGE DONUT CONTINENT: 24 PORTS & PROVINCIAL CITIES + 3 CONCENTRIC RING & RADIAL HIGHWAYS
            // (100% Locked-Zone Anno 1800 Temperate Architecture — ZERO underwater (0,0) suburbs!)
            // =========================================================================
            val resolvedById = HashMap<String, FloatArray>(DonutContinentSpec.donutCities.size)
            for ((idx, city) in DonutContinentSpec.donutCities.withIndex()) {
                val spot = findSafeDrySpot(city.x, city.z) ?: continue
                resolvedById[city.id] = spot
                addAnnoSettlement(
                    spot[0], spot[1],
                    scale = city.scale,
                    houseCount = city.houses,
                    style = if (city.isCoastalPort) RegionStyle.COASTAL else RegionStyle.EUROPEAN,
                    hasMarketHall = true,
                    hasWarehouse = true,
                    hasPasture = !city.isCoastalPort || idx % 2 == 0,
                    hasWheat = true,
                    hasTower = city.isCoastalPort || idx % 2 == 0
                )
            }
            // 8 Radial Imperial Highways spanning inner-sea port -> mid-ring capital -> outer-ocean harbor
            val sectors = arrayOf("s", "se", "e", "ne", "n", "nw", "w", "sw")
            for (sec in sectors) {
                connectResolvedTowns(resolvedById["city_dn_in_$sec"], resolvedById["city_dn_mid_$sec"], 13.5f, 13.0f, maxStep = 120f)
                connectResolvedTowns(resolvedById["city_dn_mid_$sec"], resolvedById["city_dn_out_$sec"], 13.5f, 13.0f, maxStep = 120f)
            }
            // Helper to trace gentle circular arc highways along a concentric ring of 8 cities
            fun connectCircularLoop(ids: Array<String>, width: Float, maxStep: Float) {
                for (i in ids.indices) {
                    val a = resolvedById[ids[i]] ?: continue
                    val bPt = resolvedById[ids[(i + 1) % ids.size]] ?: continue
                    val rA = max(1f, hypot(a[0], a[1]))
                    val rB = max(1f, hypot(bPt[0], bPt[1]))
                    val cross = a[0] * bPt[1] - a[1] * bPt[0]
                    val sgn = if (cross >= 0f) 1f else -1f
                    val tAx = -a[1] / rA * sgn
                    val tAz = a[0] / rA * sgn
                    val tBx = bPt[1] / rB * sgn
                    val tBz = -bPt[0] / rB * sgn
                    addHighway(
                        a[0] + tAx * 24f, a[1] + tAz * 24f, tAx, tAz,
                        bPt[0] + tBx * 24f, bPt[1] + tBz * 24f, tBx, tBz,
                        width, width, maxStep = maxStep
                    )
                }
            }
            // Inner-Sea Promenade Ring, Mid-Ring Imperial Highway, and Outer-Ocean Coastal Loop
            connectCircularLoop(Array(sectors.size) { "city_dn_in_${sectors[it]}" }, 12.5f, maxStep = 115f)
            connectCircularLoop(Array(sectors.size) { "city_dn_mid_${sectors[it]}" }, 13.5f, maxStep = 135f)
            connectCircularLoop(Array(sectors.size) { "city_dn_out_${sectors[it]}" }, 12.5f, maxStep = 145f)
            return finishBuild()
        }

        if (WorldGeography.isFourContinentsMode) {
            // =========================================================================
            // FOUR CONTINENTS PORTS, INLAND MARKET TOWNS & INTRA-CONTINENTAL HIGHWAYS
            // (100% Locked-Zone Anno 1800 Temperate Architecture — 4 cities per continent!)
            // =========================================================================
            val resolvedById = HashMap<String, FloatArray>(FourContinentsSpec.continentCities.size)
            for ((idx, city) in FourContinentsSpec.continentCities.withIndex()) {
                val spot = findSafeDrySpot(city.x, city.z) ?: continue
                resolvedById[city.id] = spot
                addAnnoSettlement(
                    spot[0], spot[1],
                    scale = city.scale,
                    houseCount = city.houses,
                    style = if (city.isCoastalPort) RegionStyle.COASTAL else RegionStyle.EUROPEAN,
                    hasMarketHall = true,
                    hasWarehouse = true,
                    hasPasture = !city.isCoastalPort || idx % 2 == 0,
                    hasWheat = true,
                    hasTower = city.isCoastalPort || idx % 2 == 0
                )
            }
            // Strictly intra-continental dry-land highways linking all 4 cities inside each continent
            val continentalHighways = arrayOf(
                // NW Continent
                "city_fc_nw_capital" to "city_fc_nw_inland_e",
                "city_fc_nw_inland_e" to "city_fc_nw_inland_w",
                "city_fc_nw_inland_w" to "city_fc_nw_west_port",
                "city_fc_nw_capital" to "city_fc_nw_inland_w",
                // NE Continent
                "city_fc_ne_capital" to "city_fc_ne_inland_w",
                "city_fc_ne_inland_w" to "city_fc_ne_inland_e",
                "city_fc_ne_inland_e" to "city_fc_ne_east_port",
                "city_fc_ne_capital" to "city_fc_ne_inland_e",
                // SW Continent
                "city_fc_sw_capital" to "city_fc_sw_inland_e",
                "city_fc_sw_inland_e" to "city_fc_sw_inland_w",
                "city_fc_sw_inland_w" to "city_fc_sw_west_port",
                "city_fc_sw_capital" to "city_fc_sw_inland_w",
                // SE Continent
                "city_fc_se_capital" to "city_fc_se_inland_w",
                "city_fc_se_inland_w" to "city_fc_se_inland_e",
                "city_fc_se_inland_e" to "city_fc_se_east_port",
                "city_fc_se_capital" to "city_fc_se_inland_e"
            )
            for ((aId, bId) in continentalHighways) {
                connectResolvedTowns(resolvedById[aId], resolvedById[bId], 13.0f, 13.0f, maxStep = 100f)
            }
            return finishBuild()
        }

        if (WorldGeography.isCentralSeaMode) {
            // =========================================================================
            // CENTRAL SEA RING PORTS, PROVINCIAL MARKET TOWNS & CIRCULAR COASTAL ROADS
            // (100% Locked-Zone Anno 1800 Temperate Architecture — ZERO underwater (0,0) suburbs!)
            // =========================================================================
            val resolvedById = HashMap<String, FloatArray>(CentralSeaSpec.ringCities.size)
            for ((idx, city) in CentralSeaSpec.ringCities.withIndex()) {
                val spot = findSafeDrySpot(city.x, city.z) ?: continue
                resolvedById[city.id] = spot
                addAnnoSettlement(
                    spot[0], spot[1],
                    scale = city.scale,
                    houseCount = city.houses,
                    style = if (city.isCoastalPort) RegionStyle.COASTAL else RegionStyle.EUROPEAN,
                    hasMarketHall = true,
                    hasWarehouse = true,
                    hasPasture = !city.isCoastalPort || idx % 2 == 0,
                    hasWheat = true,
                    hasTower = city.isCoastalPort || idx % 2 == 0
                )
            }
            // Radial provincial highways connecting each inner-sea coastal port to its outer market town
            val radialPairs = arrayOf(
                "city_cs_south_port" to "city_cs_south_rim",
                "city_cs_se_port" to "city_cs_se_town",
                "city_cs_east_port" to "city_cs_east_plain",
                "city_cs_ne_port" to "city_cs_ne_town",
                "city_cs_north_port" to "city_cs_north_rim",
                "city_cs_nw_port" to "city_cs_nw_town",
                "city_cs_west_port" to "city_cs_west_plain",
                "city_cs_sw_port" to "city_cs_sw_town"
            )
            for ((aId, bId) in radialPairs) {
                connectResolvedTowns(resolvedById[aId], resolvedById[bId], 13.5f, 13.0f, maxStep = 95f)
            }
            // Outer continental ring highway linking all 8 provincial market towns (100% dry land!)
            val outerRingPairs = arrayOf(
                "city_cs_south_rim" to "city_cs_se_town",
                "city_cs_se_town" to "city_cs_east_plain",
                "city_cs_east_plain" to "city_cs_ne_town",
                "city_cs_ne_town" to "city_cs_north_rim",
                "city_cs_north_rim" to "city_cs_nw_town",
                "city_cs_nw_town" to "city_cs_west_plain",
                "city_cs_west_plain" to "city_cs_sw_town",
                "city_cs_sw_town" to "city_cs_south_rim"
            )
            for ((aId, bId) in outerRingPairs) {
                connectResolvedTowns(resolvedById[aId], resolvedById[bId], 13.0f, 13.0f, maxStep = 110f)
            }
            // Scenic circular inner-sea promenade highway curving gently along the dry circular shoreline!
            val coastalLoop = arrayOf(
                "city_cs_south_port", "city_cs_se_port", "city_cs_east_port", "city_cs_ne_port",
                "city_cs_north_port", "city_cs_nw_port", "city_cs_west_port", "city_cs_sw_port"
            )
            for (i in coastalLoop.indices) {
                val a = resolvedById[coastalLoop[i]] ?: continue
                val bPt = resolvedById[coastalLoop[(i + 1) % coastalLoop.size]] ?: continue
                // Outward-bowed tangent vectors perpendicular to each port's radial vector trace the circle arc cleanly
                val rA = max(1f, hypot(a[0], a[1]))
                val rB = max(1f, hypot(bPt[0], bPt[1]))
                // Cross product determines CCW/CW orientation along the ring
                val cross = a[0] * bPt[1] - a[1] * bPt[0]
                val sgn = if (cross >= 0f) 1f else -1f
                val tAx = -a[1] / rA * sgn
                val tAz = a[0] / rA * sgn
                val tBx = bPt[1] / rB * sgn
                val tBz = -bPt[0] / rB * sgn
                addHighway(
                    a[0] + tAx * 22f, a[1] + tAz * 22f, tAx, tAz,
                    bPt[0] + tBx * 22f, bPt[1] + tBz * 22f, tBx, tBz,
                    12.5f, 12.5f, maxStep = 95f
                )
            }
            return finishBuild()
        }

        if (WorldGeography.isRealEarthMode) {
            // =========================================================================
            // REAL EARTH GLOBAL CITIES & CONTINENTAL HIGHWAYS (Locked-Zone Anno Style)
            // =========================================================================
            val resolvedById = HashMap<String, FloatArray>(RealEarthSpec.globalCities.size)
            for ((idx, city) in RealEarthSpec.globalCities.withIndex()) {
                val cx = RealEarthSpec.lonToX(city.lon)
                val cz = RealEarthSpec.latToZ(city.lat)
                val spot = findSafeDrySpot(cx, cz) ?: continue
                resolvedById[city.id] = spot
                val isCoastalPort = city.id in setOf(
                    "city_london", "city_stockholm", "city_tokyo", "city_shanghai",
                    "city_istanbul", "city_capetown", "city_newyork", "city_sanfran",
                    "city_rio", "city_buenos", "city_sydney"
                )
                addAnnoSettlement(
                    spot[0], spot[1],
                    scale = city.scale,
                    houseCount = city.houses,
                    style = if (isCoastalPort) RegionStyle.COASTAL else RegionStyle.EUROPEAN,
                    hasMarketHall = true,
                    hasWarehouse = true,
                    hasPasture = idx % 2 == 0,
                    hasWheat = true,
                    hasTower = isCoastalPort || idx % 3 == 0
                )
            }
            val highwayPairs = arrayOf(
                "city_paris" to "city_berlin",
                "city_beijing" to "city_shanghai",
                "city_newyork" to "city_chicago"
            )
            for ((aId, bId) in highwayPairs) {
                connectResolvedTowns(resolvedById[aId], resolvedById[bId], 15.0f, 15.0f, maxStep = 560f)
            }
            return finishBuild()
        }

        if (WorldGeography.isSupercontinentMode) {
            // =========================================================================
            // SUPERCONTINENT PROVINCIAL TOWNS & GRAND IMPERIAL HIGHWAYS (Unified Anno Style)
            // Distributed seamlessly across the 10x expanded supercontinent
            // =========================================================================
            val sc = SupercontinentSpec.FEATURE_SCALE
            val n1 = findSafeDrySpot(-900f * sc, -6600f * sc)
            val n2 = findSafeDrySpot(1400f * sc, -9400f * sc)
            val n3 = findSafeDrySpot(-2200f * sc, -11800f * sc)
            val s1 = findSafeDrySpot(-1100f * sc, 6600f * sc)
            val s2 = findSafeDrySpot(1600f * sc, 9500f * sc)
            val s3 = findSafeDrySpot(-1800f * sc, 11800f * sc)
            val w1 = findSafeDrySpot(-7600f * sc, -1200f * sc)
            val w2 = findSafeDrySpot(-11800f * sc, 1400f * sc)
            val w3 = findSafeDrySpot(-16000f * sc, -600f * sc)
            val e1 = findSafeDrySpot(7600f * sc, 1100f * sc)
            val e2 = findSafeDrySpot(11900f * sc, -1300f * sc)
            val e3 = findSafeDrySpot(16000f * sc, 700f * sc)
            val nw1 = findSafeDrySpot(-8200f * sc, -6800f * sc)
            val nw2 = findSafeDrySpot(-13000f * sc, -9200f * sc)
            val ne1 = findSafeDrySpot(8400f * sc, -6800f * sc)
            val ne2 = findSafeDrySpot(13000f * sc, -9100f * sc)
            val sw1 = findSafeDrySpot(-8400f * sc, 6900f * sc)
            val sw2 = findSafeDrySpot(-13000f * sc, 9200f * sc)
            val se1 = findSafeDrySpot(8400f * sc, 6900f * sc)
            val se2 = findSafeDrySpot(13000f * sc, 9200f * sc)

            // Bridge Aurelia's regional towns seamlessly into the unified Supercontinent provincial highway ring
            connectResolvedTowns(floatArrayOf(-1120f, -280f), w1, 10.2f, 14.0f, tuckA = 15.0f)
            connectResolvedTowns(floatArrayOf(780f, 340f), e1, 10.2f, 14.0f, tuckA = 16.0f)
            connectResolvedTowns(floatArrayOf(-640f, 560f), s1, 10.0f, 14.0f, tuckA = 15.0f)
            connectResolvedTowns(n1, n2, 14.0f, 13.5f)
            connectResolvedTowns(n2, n3, 13.5f, 12.8f)
            connectResolvedTowns(s1, s2, 14.0f, 13.5f)
            connectResolvedTowns(s2, s3, 13.5f, 12.8f)
            connectResolvedTowns(w1, w2, 14.2f, 13.6f)
            connectResolvedTowns(w2, w3, 13.6f, 12.8f)
            connectResolvedTowns(e1, e2, 14.2f, 13.6f)
            connectResolvedTowns(e2, e3, 13.6f, 12.8f)
            connectResolvedTowns(nw1, nw2, 13.4f, 12.6f)
            connectResolvedTowns(ne1, ne2, 13.4f, 12.6f)
            connectResolvedTowns(sw1, sw2, 13.4f, 12.6f)
            connectResolvedTowns(se1, se2, 13.4f, 12.6f)
            connectResolvedTowns(nw1, n1, 13.0f, 13.0f)
            connectResolvedTowns(ne1, n1, 13.0f, 13.0f)
            connectResolvedTowns(sw1, s1, 13.0f, 13.0f)
            connectResolvedTowns(se1, s1, 13.0f, 13.0f)
            connectResolvedTowns(nw1, w1, 13.0f, 13.2f)
            connectResolvedTowns(sw1, w1, 13.0f, 13.2f)
            connectResolvedTowns(ne1, e1, 13.0f, 13.2f)
            connectResolvedTowns(se1, e1, 13.0f, 13.2f)

            val inlandTowns = listOf(n1, n2, s1, s2, w1, w2, e1, e2, nw1, ne1, sw1, se1)
            val coastalTowns = listOf(n3, s3, w3, e3, nw2, ne2, sw2, se2)
            for ((idx, pt) in inlandTowns.withIndex()) {
                pt?.let {
                    addAnnoSettlement(
                        it[0], it[1],
                        scale = if (idx % 2 == 0) 5.2f else 4.7f,
                        houseCount = if (idx % 2 == 0) 13 else 10,
                        style = RegionStyle.EUROPEAN,
                        hasMarketHall = true,
                        hasWarehouse = true,
                        hasPasture = idx % 2 == 0,
                        hasWheat = true,
                        hasTower = idx % 3 == 0
                    )
                }
            }
            for ((idx, pt) in coastalTowns.withIndex()) {
                pt?.let {
                    addAnnoSettlement(
                        it[0], it[1],
                        scale = 4.8f,
                        houseCount = 11,
                        style = RegionStyle.COASTAL,
                        hasMarketHall = true,
                        hasWarehouse = true,
                        hasPasture = idx % 2 == 1,
                        hasWheat = idx % 2 == 0,
                        hasTower = true
                    )
                }
            }
            return finishBuild()
        }

        // =========================================================================
        // 3. NORDHEIM (WNW Diagonal Fjord Spine + 2 Detached Arctic Islands — 6 Nordic Towns)
        // =========================================================================
        val nhDx = WorldGeography.NORDHEIM_DX; val nhDz = WorldGeography.NORDHEIM_DZ
        val nh0 = findSafeDrySpot(-19000f + nhDx, -7900f + nhDz)
        val nh1 = findSafeDrySpot(-16600f + nhDx, -9700f + nhDz)
        val nh2 = findSafeDrySpot(-13950f + nhDx, -11850f + nhDz)
        val nh3 = findSafeDrySpot(-11250f + nhDx, -13950f + nhDz)
        val nh4 = findSafeDrySpot(-19000f + nhDx, -14650f + nhDz) // Detached NW Arctic Island
        val nh5 = findSafeDrySpot(-11200f + nhDx, -7900f + nhDz)  // Detached SE Arctic Island
        connectResolvedTowns(nh0, nh1, 13.0f, 14.0f)
        connectResolvedTowns(nh1, nh2, 14.0f, 13.4f)
        connectResolvedTowns(nh2, nh3, 13.4f, 12.8f)
        nh0?.let { addAnnoSettlement(it[0], it[1], scale = 4.8f, houseCount = 10, style = RegionStyle.NORDIC, hasMarketHall = false, hasWarehouse = true, hasPasture = true, hasWheat = false, hasTower = true) }
        nh1?.let { addAnnoSettlement(it[0], it[1], scale = 5.4f, houseCount = 14, style = RegionStyle.NORDIC, hasMarketHall = true, hasWarehouse = true, hasPasture = true, hasWheat = false, hasTower = true) }
        nh2?.let { addAnnoSettlement(it[0], it[1], scale = 4.9f, houseCount = 11, style = RegionStyle.NORDIC, hasMarketHall = true, hasWarehouse = true, hasPasture = true, hasWheat = false, hasTower = false) }
        nh3?.let { addAnnoSettlement(it[0], it[1], scale = 4.6f, houseCount = 10, style = RegionStyle.COASTAL, hasMarketHall = true, hasWarehouse = true, hasPasture = false, hasWheat = false, hasTower = true) }
        nh4?.let { addAnnoSettlement(it[0], it[1], scale = 5.0f, houseCount = 12, style = RegionStyle.COASTAL, hasMarketHall = true, hasWarehouse = true, hasPasture = true, hasWheat = false, hasTower = true) }
        nh5?.let { addAnnoSettlement(it[0], it[1], scale = 4.6f, houseCount = 10, style = RegionStyle.COASTAL, hasMarketHall = true, hasWarehouse = true, hasPasture = false, hasWheat = false, hasTower = true) }

        // =========================================================================
        // 4. SOLARIS (NNE Twin-Block Angular Tectonic Rift — 6 Terracotta Sun Citadels)
        // =========================================================================
        val slDx = WorldGeography.SOLARIS_DX; val slDz = WorldGeography.SOLARIS_DZ
        val sl0 = findSafeDrySpot(9800f + slDx, -11500f + slDz)
        val sl1 = findSafeDrySpot(11200f + slDx, -14000f + slDz)
        val sl2 = findSafeDrySpot(13500f + slDx, -14600f + slDz)
        val sl3 = findSafeDrySpot(14800f + slDx, -11400f + slDz) // Central Canyon Isthmus
        val sl4 = findSafeDrySpot(18200f + slDx, -9000f + slDz)  // SE Red-Anvil Slab
        val sl5 = findSafeDrySpot(19400f + slDx, -11400f + slDz)
        connectResolvedTowns(sl0, sl1, 13.0f, 14.2f)
        connectResolvedTowns(sl1, sl2, 14.2f, 12.8f)
        connectResolvedTowns(sl1, sl3, 14.2f, 13.2f)
        connectResolvedTowns(sl3, sl4, 13.2f, 13.8f)
        connectResolvedTowns(sl4, sl5, 13.8f, 12.6f)
        sl0?.let { addAnnoSettlement(it[0], it[1], scale = 4.8f, houseCount = 10, style = RegionStyle.CANYON, hasMarketHall = true, hasWarehouse = true, hasPasture = false, hasWheat = true, hasTower = true) }
        sl1?.let { addAnnoSettlement(it[0], it[1], scale = 5.5f, houseCount = 14, style = RegionStyle.CANYON, hasMarketHall = true, hasWarehouse = true, hasPasture = true, hasWheat = true, hasTower = true) }
        sl2?.let { addAnnoSettlement(it[0], it[1], scale = 4.8f, houseCount = 10, style = RegionStyle.CANYON, hasMarketHall = false, hasWarehouse = true, hasPasture = false, hasWheat = true, hasTower = true) }
        sl3?.let { addAnnoSettlement(it[0], it[1], scale = 4.7f, houseCount = 10, style = RegionStyle.CANYON, hasMarketHall = true, hasWarehouse = false, hasPasture = true, hasWheat = true, hasTower = false) }
        sl4?.let { addAnnoSettlement(it[0], it[1], scale = 5.2f, houseCount = 12, style = RegionStyle.CANYON, hasMarketHall = true, hasWarehouse = true, hasPasture = true, hasWheat = true, hasTower = true) }
        sl5?.let { addAnnoSettlement(it[0], it[1], scale = 4.6f, houseCount = 10, style = RegionStyle.COASTAL, hasMarketHall = true, hasWarehouse = true, hasPasture = false, hasWheat = true, hasTower = true) }

        // =========================================================================
        // 5. SAHARANIA (SSW Tapered Desert Wedge + Detached SE Madagascar Island — 6 Oasis Cities)
        // =========================================================================
        val shDx = WorldGeography.SAHARANIA_DX; val shDz = WorldGeography.SAHARANIA_DZ
        val sh0 = findSafeDrySpot(-18600f + shDx, 8300f + shDz)
        val sh1 = findSafeDrySpot(-15000f + shDx, 8000f + shDz)
        val sh2 = findSafeDrySpot(-11200f + shDx, 8300f + shDz)
        val sh3 = findSafeDrySpot(-17250f + shDx, 11150f + shDz)
        val sh4 = findSafeDrySpot(-17650f + shDx, 13700f + shDz)
        val sh5 = findSafeDrySpot(-10200f + shDx, 13350f + shDz) // Detached Madagascar SE Island
        connectResolvedTowns(sh0, sh1, 13.0f, 14.0f)
        connectResolvedTowns(sh1, sh2, 14.0f, 12.8f)
        connectResolvedTowns(sh0, sh3, 13.0f, 13.2f)
        connectResolvedTowns(sh3, sh4, 13.2f, 12.8f)
        sh0?.let { addAnnoSettlement(it[0], it[1], scale = 5.0f, houseCount = 12, style = RegionStyle.OASIS, hasMarketHall = true, hasWarehouse = true, hasPasture = false, hasWheat = true, hasTower = true) }
        sh1?.let { addAnnoSettlement(it[0], it[1], scale = 5.4f, houseCount = 14, style = RegionStyle.OASIS, hasMarketHall = true, hasWarehouse = true, hasPasture = true, hasWheat = true, hasTower = true) }
        sh2?.let { addAnnoSettlement(it[0], it[1], scale = 4.8f, houseCount = 10, style = RegionStyle.COASTAL, hasMarketHall = true, hasWarehouse = true, hasPasture = false, hasWheat = true, hasTower = true) }
        sh3?.let { addAnnoSettlement(it[0], it[1], scale = 4.8f, houseCount = 10, style = RegionStyle.OASIS, hasMarketHall = true, hasWarehouse = false, hasPasture = true, hasWheat = true, hasTower = false) }
        sh4?.let { addAnnoSettlement(it[0], it[1], scale = 4.6f, houseCount = 10, style = RegionStyle.OASIS, hasMarketHall = false, hasWarehouse = true, hasPasture = true, hasWheat = true, hasTower = true) }
        sh5?.let { addAnnoSettlement(it[0], it[1], scale = 4.9f, houseCount = 12, style = RegionStyle.TROPICAL, hasMarketHall = true, hasWarehouse = true, hasPasture = true, hasWheat = true, hasTower = true) }

        // =========================================================================
        // 6. AMAZON RAINFOREST (TIER7 — Authentic Amazonian Palafita Stilted Villages
        //    with Dugout Canoes & Monumental Overgrown Ancient Jungle Stone Pyramids!)
        // =========================================================================
        fun addAmazonPalafitaVillage(
            cx: Float, cz: Float, scale: Float, hutCount: Int, seed: Int
        ) {
            val baseGy = WorldGeography.renderedTerrainY(cx, cz)
            if (WorldGeography.sampleTerrain(cx, cz).waterDepth > 0.25f) return

            // Central Grand Communal Maloca Longhouse on Hardwood Stilts
            val mainRot = ((seed * 37) % 360) * (PI.toFloat() / 180f)
            b.setTransform(cx, baseGy, cz, mainRot, scale)
            b.addShadow(cx, cz, scale * 11.5f, stretch = 1.24f)

            // Raised circular hardwood deck supported by 8 stout dark-timber stilts
            val deckY = 1.35f
            for (p in 0 until 8) {
                val a = (p.toFloat() / 8f) * TWO_PI
                b.addCylinderLocal(
                    MatId.TIMBER_DARK, cos(a) * 4.2f, -2.6f, sin(a) * 4.2f,
                    0.28f, 0.22f, deckY + 2.7f, segs = 6,
                    lr = 0.68f, lg = 0.56f, lb = 0.44f
                )
            }
            b.addCylinderLocal(
                MatId.TIMBER_BARN, 0f, deckY - 0.24f, 0f,
                4.85f, 4.85f, 0.32f, segs = 10,
                lr = 0.84f, lg = 0.68f, lb = 0.50f
            )
            // Open timber veranda ring & woven wall panels
            for (p in 0 until 10) {
                val a = (p.toFloat() / 10f) * TWO_PI
                b.addCylinderLocal(
                    MatId.TIMBER_DARK, cos(a) * 4.05f, deckY, sin(a) * 4.05f,
                    0.20f, 0.17f, 2.55f, segs = 6,
                    lr = 0.72f, lg = 0.58f, lb = 0.44f
                )
            }
            b.addCylinderLocal(
                MatId.TIMBER_BARN, 0f, deckY + 0.05f, 0f,
                3.35f, 3.20f, 2.15f, segs = 10,
                lr = 0.90f, lg = 0.74f, lb = 0.52f
            )
            // Iconic sweeping steep Amazon Maloca palm-thatch roof (two-tiered conical palm crown + ventilation cap)
            b.addConeLocal(
                MatId.ROOF_THATCH, 0f, deckY + 1.95f, 0f,
                5.85f, 4.85f, segs = 12,
                lr = 0.96f, lg = 0.84f, lb = 0.56f, botAO = 0.72f, topAO = 1.08f
            )
            b.addConeLocal(
                MatId.ROOF_THATCH, 0f, deckY + 5.75f, 0f,
                2.05f, 1.85f, segs = 10,
                lr = 1.00f, lg = 0.88f, lb = 0.60f, botAO = 0.84f, topAO = 1.10f
            )
            // Ceremonial central hearth ring & warm glowing campfire outside front steps
            b.addCylinderLocal(MatId.STONE_LIGHT, 0f, 0.02f, 7.6f, 1.05f, 0.95f, 0.42f, segs = 8, lr = 0.56f, lg = 0.58f, lb = 0.48f)
            b.addSmoothLobeLocal(MatId.CANVAS_COLOR, 0f, 0.58f, 7.6f, 0.58f, 0.78f, 0.58f, cr = 1.00f, cg = 0.48f, cb = 0.12f, aoStrength = 0.14f)
            // Carved wooden Amazon dugout canoes (Pirogues) moored near the central clearing
            for (ci in 0 until 2) {
                val cSign = if (ci == 0) 1f else -1f
                val cxL = cSign * 6.4f
                val czL = 5.4f + ci * 1.4f
                b.addBoxLocal(MatId.TIMBER_DARK, cxL, 0.42f, czL, 4.2f, 0.52f, 0.95f, lr = 0.62f, lg = 0.46f, lb = 0.30f)
                b.addConeLocal(MatId.TIMBER_DARK, cxL + 2.0f, 0.35f, czL, 0.55f, 0.48f, segs = 6, lr = 0.68f, lg = 0.50f, lb = 0.32f)
                b.addBoxLocal(MatId.TIMBER_BARN, cxL, 0.72f, czL, 0.30f, 0.14f, 0.88f, lr = 0.92f, lg = 0.78f, lb = 0.56f)
            }

            // Surrounding Ring of Stilted Amazon Palafita Huts linked by Raised Plank Walkways
            for (hi in 0 until hutCount) {
                val frac = hi.toFloat() / max(1, hutCount)
                val ringAng = mainRot + frac * TWO_PI + ((seed + hi * 17) % 9 - 4) * 0.055f
                val distR = scale * (10.5f + (hi % 3) * 3.8f + ((seed + hi * 13) % 5) * 0.75f)
                val hx = cx + cos(ringAng) * distR
                val hz = cz + sin(ringAng) * distR
                val hs = WorldGeography.sampleTerrain(hx, hz)
                if (hs.waterDepth > 0.35f || hs.height < 1.8f) continue
                val hgy = WorldGeography.renderedTerrainY(hx, hz)
                val hutRot = ringAng + PI.toFloat() * 0.5f + ((hi % 3) - 1) * 0.24f
                val hutSc = scale * (0.76f + (hi % 4) * 0.09f)

                b.setTransform(hx, hgy, hz, hutRot, hutSc)
                b.addShadow(hx, hz, hutSc * 5.2f, stretch = 1.28f)

                val stiltH = 1.30f + (hi % 2) * 0.35f
                val hw = 3.2f + (hi % 2) * 0.7f
                val hd = 4.2f + ((hi + 1) % 2) * 0.8f
                // 6 hardwood stilts driven deep into muddy rainforest ground
                for (sx in floatArrayOf(-hw * 0.44f, hw * 0.44f)) {
                    for (sz in floatArrayOf(-hd * 0.42f, 0f, hd * 0.42f)) {
                        b.addCylinderLocal(
                            MatId.TIMBER_DARK, sx, -2.5f, sz,
                            0.20f, 0.16f, stiltH + 2.65f, segs = 5,
                            lr = 0.64f, lg = 0.50f, lb = 0.38f
                        )
                    }
                }
                // Elevated wooden veranda deck + side rail posts
                b.addBoxLocal(MatId.TIMBER_BARN, 0f, stiltH, 0f, hw + 1.15f, 0.24f, hd + 1.25f, lr = 0.82f, lg = 0.66f, lb = 0.48f)
                // Bamboo / weathered timber cabin body (open front veranda)
                b.addBoxLocal(MatId.TIMBER_BARN, 0f, stiltH + 1.15f, -0.35f, hw, 2.05f, hd * 0.78f, lr = 0.88f, lg = 0.72f, lb = 0.50f)
                // Steep overhanging tropical palm-thatch gable roof
                b.addGableRoofLocal(
                    wallMat = MatId.TIMBER_BARN,
                    roofMat = MatId.ROOF_THATCH,
                    cx = 0f, yBase = stiltH + 2.12f, cz = 0f,
                    w = hw + 0.55f, d = hd + 0.95f, roofH = 2.35f,
                    overhang = 0.68f, alongZ = true, stoneParapet = false
                )
                // Vibrant Amazonian woven textile awning / hammock accent (crimson, ochre, turquoise)
                val (ar, ag, ab) = when (hi % 3) {
                    0 -> Triple(0.88f, 0.22f, 0.16f)
                    1 -> Triple(0.92f, 0.66f, 0.16f)
                    else -> Triple(0.14f, 0.62f, 0.58f)
                }
                b.addBoxLocal(MatId.CANVAS_COLOR, 0f, stiltH + 1.55f, hd * 0.44f, hw * 0.72f, 0.36f, 0.85f, lr = ar, lg = ag, lb = ab)

                // Lush overhanging rainforest bush cluster hugging each Palafita hut
                val bushSide = if (hi % 2 == 0) 1f else -1f
                b.addAmazonCanopyLobeLocal(
                    bushSide * (hw * 0.78f + 1.1f), 1.35f, -hd * 0.25f,
                    1.95f, 1.65f, 1.95f,
                    cr = 0.58f, cg = 0.96f, cb = 0.50f
                )

                // Raised wooden plank walkway connecting inner huts toward central Maloca
                if (hi % 2 == 0) {
                    val mx = (cx + hx) * 0.5f
                    val mz = (cz + hz) * 0.5f
                    val mgy = WorldGeography.renderedTerrainY(mx, mz)
                    val span = hypot(hx - cx, hz - cz)
                    val walkRot = atan2(hx - cx, hz - cz)
                    b.setTransform(mx, mgy, mz, walkRot, 1f)
                    b.addBoxLocal(
                        MatId.TIMBER_BARN, 0f, scale * 0.82f, 0f,
                        scale * 1.15f, scale * 0.22f, max(scale * 2f, span - scale * 8.5f),
                        lr = 0.78f, lg = 0.62f, lb = 0.44f
                    )
                }
            }
            b.flushRegion()
        }

        fun addAmazonJunglePyramid(
            cx: Float, cz: Float, scale: Float, seed: Int
        ) {
            val baseGy = WorldGeography.renderedTerrainY(cx, cz)
            if (WorldGeography.sampleTerrain(cx, cz).waterDepth > 0.25f) return
            val pyrRot = ((seed * 53) % 360) * (PI.toFloat() / 180f)
            b.setTransform(cx, baseGy, cz, pyrRot, scale)
            b.addShadow(cx, cz, scale * 17.5f, stretch = 1.18f)

            // Broad mossy ceremonial courtyard terrace apron (deep foundation skirt prevents floating on hillsides)
            b.addBoxLocal(
                MatId.STONE_LIGHT, 0f, -1.6f, 0f,
                22.0f, 4.4f, 22.0f, uScale = 6f, vScale = 2f,
                lr = 0.54f, lg = 0.60f, lb = 0.44f, botAO = 0.68f, topAO = 0.94f
            )

            // 5 Monumental Stepped Pre-Columbian / Ancient Amazonian Limestone Tiers
            val tierWidths = floatArrayOf(17.8f, 14.2f, 10.8f, 7.6f, 4.8f)
            val tierH = 2.25f
            var curY = 0.60f
            for (t in tierWidths.indices) {
                val w = tierWidths[t]
                val tintShift = t * 0.03f
                b.addBoxLocal(
                    MatId.STONE_LIGHT, 0f, curY + tierH * 0.5f, 0f,
                    w, tierH, w, uScale = w * 0.45f, vScale = 1.2f,
                    lr = 0.56f + tintShift, lg = 0.62f + tintShift, lb = 0.45f + tintShift * 0.6f,
                    botAO = 0.72f, topAO = 0.98f
                )
                // Recessed carved frieze cornice molding along each stepped ledge
                b.addBoxLocal(
                    MatId.STONE_LIGHT, 0f, curY + tierH - 0.16f, 0f,
                    w + 0.36f, 0.34f, w + 0.36f, uScale = w * 0.5f, vScale = 0.4f,
                    lr = 0.48f + tintShift, lg = 0.55f + tintShift, lb = 0.40f,
                    botAO = 0.76f, topAO = 1.02f
                )
                // Cascading emerald Amazon jungle vines & mossy shrubs erupting from stepped ledges!
                for (side in 0 until 4) {
                    if ((t + side + seed) % 2 == 0) {
                        val sideAng = side * (PI.toFloat() * 0.5f)
                        val offsetAlong = (((t * 3 + side * 7 + seed) % 7) - 3) * (w * 0.11f)
                        val lx = cos(sideAng) * (w * 0.50f) - sin(sideAng) * offsetAlong
                        val lz = sin(sideAng) * (w * 0.50f) + cos(sideAng) * offsetAlong
                        // Keep front grand stairway (+Z face, side == 1) clear
                        if (side != 1 || abs(offsetAlong) > 2.4f) {
                            b.addAmazonCanopyLobeLocal(
                                lx, curY + tierH * 0.88f, lz,
                                1.65f + (t % 2) * 0.45f, 1.35f, 1.65f + ((t + 1) % 2) * 0.45f,
                                cr = 0.54f + (t % 2) * 0.08f, cg = 0.94f, cb = 0.46f
                            )
                        }
                    }
                }
                curY += tierH
            }

            // Grand Central Monumental Stone Stairway (+Z face) ascending all 5 pyramid tiers
            val stairSteps = 18
            val totalStairH = curY - 0.60f
            for (st in 0 until stairSteps) {
                val frac = st.toFloat() / stairSteps
                val sy = 0.60f + frac * totalStairH
                val sz = 9.45f - frac * 6.95f
                b.addBoxLocal(
                    MatId.STONE_LIGHT, 0f, sy + 0.34f, sz,
                    3.20f, 0.72f, 0.92f, uScale = 2f, vScale = 0.5f,
                    lr = 0.68f, lg = 0.69f, lb = 0.54f
                )
            }
            // Flanking stepped stone balustrades + sculpted stone serpent-head plinths at stair foot
            for (sx in floatArrayOf(-1.82f, 1.82f)) {
                b.addQuadLocal(
                    MatId.STONE_LIGHT,
                    sx - 0.25f, 0.60f, 9.8f, 0f, 1f,
                    sx + 0.25f, 0.60f, 9.8f, 1f, 1f,
                    sx + 0.25f, curY + 0.25f, 2.3f, 1f, 0f,
                    sx - 0.25f, curY + 0.25f, 2.3f, 0f, 0f,
                    lr = 0.64f, lg = 0.67f, lb = 0.50f
                )
                b.addBoxLocal(
                    MatId.STONE_LIGHT, sx, 1.45f, 10.15f,
                    1.05f, 1.75f, 1.25f, lr = 0.66f, lg = 0.68f, lb = 0.50f
                )
            }

            // Summit Ancient Amazon Sun Sanctuary & Gilded Ceremonial Altar
            b.addBoxLocal(
                MatId.STONE_LIGHT, 0f, curY + 1.45f, -0.35f,
                3.65f, 2.90f, 3.25f, uScale = 2.5f, vScale = 1.6f,
                lr = 0.64f, lg = 0.67f, lb = 0.50f
            )
            // Stepped corbel temple roof crest with moss drapery
            b.addBoxLocal(MatId.STONE_LIGHT, 0f, curY + 3.15f, -0.35f, 4.10f, 0.58f, 3.70f, lr = 0.56f, lg = 0.62f, lb = 0.44f)
            b.addBoxLocal(MatId.STONE_LIGHT, 0f, curY + 3.75f, -0.35f, 3.10f, 0.68f, 2.75f, lr = 0.62f, lg = 0.66f, lb = 0.48f)
            b.addAmazonCanopyLobeLocal(-1.55f, curY + 3.45f, -1.35f, 1.45f, 1.15f, 1.45f, cr = 0.52f, cg = 0.96f, cb = 0.46f)
            // Golden Amazon Sun-Disc Altar at temple doorway + 4 glowing ceremonial corner braziers
            b.addCylinderLocal(MatId.WHEAT_GOLD, 0f, curY + 0.10f, 1.65f, 0.68f, 0.82f, 1.05f, segs = 8, lr = 1.00f, lg = 0.82f, lb = 0.28f)
            for (bx in floatArrayOf(-2.05f, 2.05f)) {
                for (bz in floatArrayOf(-2.05f, 2.05f)) {
                    b.addCylinderLocal(MatId.STONE_LIGHT, bx, curY, bz, 0.34f, 0.44f, 0.95f, segs = 6, lr = 0.55f, lg = 0.58f, lb = 0.44f)
                    b.addSmoothLobeLocal(MatId.CANVAS_COLOR, bx, curY + 1.12f, bz, 0.34f, 0.48f, 0.34f, cr = 1.00f, cg = 0.52f, cb = 0.12f, aoStrength = 0.12f)
                }
            }

            // 4 Perimeter Carved Mossy Stone Monolith Stelae & Overgrown Courtyard Corners
            for (mx in floatArrayOf(-9.8f, 9.8f)) {
                for (mz in floatArrayOf(-9.8f, 9.8f)) {
                    b.addBoxLocal(MatId.STONE_LIGHT, mx, 2.5f, mz, 1.35f, 4.6f, 1.35f, lr = 0.56f, lg = 0.62f, lb = 0.46f)
                    b.addAmazonCanopyLobeLocal(mx * 0.94f, 1.6f, mz * 0.94f, 2.4f, 1.9f, 2.4f, cr = 0.56f, cg = 0.94f, cb = 0.48f)
                }
            }
            b.flushRegion()
        }

        val vdDx = WorldGeography.VERDANTIA_DX; val vdDz = WorldGeography.VERDANTIA_DZ
        val vd0 = findSafeDrySpot(10200f + vdDx, 7800f + vdDz)  // Island A (NW) — Tapajós Palafita River Village
        val vd1 = findSafeDrySpot(12300f + vdDx, 9400f + vdDz)  // Island A (NW) — Ancient Amazon Stepped Stone Pyramid
        val vd2 = findSafeDrySpot(12000f + vdDx, 14500f + vdDz) // Island B (SW) — Grand Amazon Maloca & Palafita Village
        val vd3 = findSafeDrySpot(14700f + vdDx, 15350f + vdDz) // Island B (SW) — Amazon Upper-River Palafita Outpost
        val vd4 = findSafeDrySpot(18800f + vdDx, 8200f + vdDz)  // Island C (NE) — Grand Rio Negro Ancient Sun Pyramid
        val vd5 = findSafeDrySpot(19300f + vdDx, 14200f + vdDz) // Island D (SE) — Xingu Rainforest Palafita Village
        vd0?.let { addAmazonPalafitaVillage(it[0], it[1], scale = 4.9f, hutCount = 9, seed = 701) }
        vd1?.let { addAmazonJunglePyramid(it[0], it[1], scale = 5.4f, seed = 702) }
        vd2?.let { addAmazonPalafitaVillage(it[0], it[1], scale = 5.6f, hutCount = 12, seed = 703) }
        vd3?.let { addAmazonPalafitaVillage(it[0], it[1], scale = 4.7f, hutCount = 8, seed = 704) }
        vd4?.let { addAmazonJunglePyramid(it[0], it[1], scale = 6.0f, seed = 705) }
        vd5?.let { addAmazonPalafitaVillage(it[0], it[1], scale = 5.0f, hutCount = 10, seed = 706) }

        // =========================================================================
        // 7. VALERIA (NNW Horizontal Butterfly Twin-Wing — 5 European Anno Towns)
        // =========================================================================
        val vaDx = WorldGeography.VALERIA_DX; val vaDz = WorldGeography.VALERIA_DZ
        val va0 = findSafeDrySpot(-100f + vaDx, -12850f + vaDz)  // Central Isthmus Bridge Capital
        val va1 = findSafeDrySpot(-4350f + vaDx, -12900f + vaDz) // West Wing Heartland
        val va2 = findSafeDrySpot(-4550f + vaDx, -10100f + vaDz) // West Wing South Port
        val va3 = findSafeDrySpot(4100f + vaDx, -12650f + vaDz)  // East Wing Heartland
        val va4 = findSafeDrySpot(4350f + vaDx, -10000f + vaDz)  // East Wing South Port
        connectResolvedTowns(va0, va1, 14.0f, 13.0f)
        connectResolvedTowns(va1, va2, 13.0f, 12.6f)
        connectResolvedTowns(va0, va3, 14.0f, 13.0f)
        connectResolvedTowns(va3, va4, 13.0f, 12.6f)
        va0?.let { addAnnoSettlement(it[0], it[1], scale = 5.4f, houseCount = 14, style = RegionStyle.EUROPEAN, hasMarketHall = true, hasWarehouse = true, hasPasture = true, hasWheat = true, hasTower = true) }
        va1?.let { addAnnoSettlement(it[0], it[1], scale = 5.0f, houseCount = 12, style = RegionStyle.EUROPEAN, hasMarketHall = true, hasWarehouse = true, hasPasture = true, hasWheat = true, hasTower = false) }
        va2?.let { addAnnoSettlement(it[0], it[1], scale = 4.7f, houseCount = 10, style = RegionStyle.COASTAL, hasMarketHall = true, hasWarehouse = true, hasPasture = false, hasWheat = true, hasTower = true) }
        va3?.let { addAnnoSettlement(it[0], it[1], scale = 5.0f, houseCount = 12, style = RegionStyle.EUROPEAN, hasMarketHall = true, hasWarehouse = true, hasPasture = true, hasWheat = true, hasTower = true) }
        va4?.let { addAnnoSettlement(it[0], it[1], scale = 4.7f, houseCount = 10, style = RegionStyle.COASTAL, hasMarketHall = true, hasWarehouse = true, hasPasture = false, hasWheat = true, hasTower = true) }

        // =========================================================================
        // 8. SYLVANIA (SSE Sweeping 3-Armed Sea-Star — 5 European Anno Towns)
        // =========================================================================
        val syDx = WorldGeography.SYLVANIA_DX; val syDz = WorldGeography.SYLVANIA_DZ
        val sy0 = findSafeDrySpot(-100f + syDx, 12650f + syDz)
        val sy1 = findSafeDrySpot(-3250f + syDx, 10750f + syDz)
        val sy2 = findSafeDrySpot(3250f + syDx, 11750f + syDz)
        val sy3 = findSafeDrySpot(750f + syDx, 15500f + syDz)
        val sy4 = findSafeDrySpot(-5200f + syDx, 9200f + syDz)
        connectResolvedTowns(sy0, sy1, 14.2f, 13.0f)
        connectResolvedTowns(sy0, sy2, 14.2f, 13.0f)
        connectResolvedTowns(sy0, sy3, 14.2f, 13.2f)
        connectResolvedTowns(sy1, sy4, 13.0f, 12.6f)
        sy0?.let { addAnnoSettlement(it[0], it[1], scale = 5.4f, houseCount = 14, style = RegionStyle.EUROPEAN, hasMarketHall = true, hasWarehouse = true, hasPasture = true, hasWheat = true, hasTower = true) }
        sy1?.let { addAnnoSettlement(it[0], it[1], scale = 4.9f, houseCount = 11, style = RegionStyle.EUROPEAN, hasMarketHall = true, hasWarehouse = true, hasPasture = true, hasWheat = true, hasTower = true) }
        sy2?.let { addAnnoSettlement(it[0], it[1], scale = 4.9f, houseCount = 11, style = RegionStyle.EUROPEAN, hasMarketHall = true, hasWarehouse = true, hasPasture = true, hasWheat = true, hasTower = false) }
        sy3?.let { addAnnoSettlement(it[0], it[1], scale = 5.0f, houseCount = 12, style = RegionStyle.COASTAL, hasMarketHall = true, hasWarehouse = true, hasPasture = true, hasWheat = true, hasTower = true) }
        sy4?.let { addAnnoSettlement(it[0], it[1], scale = 4.6f, houseCount = 10, style = RegionStyle.COASTAL, hasMarketHall = true, hasWarehouse = true, hasPasture = false, hasWheat = true, hasTower = true) }

        // =========================================================================
        // 9. AVALON (WSW Vertical Boot-Spine + Detached Western Emerald Isle — 5 Towns)
        // =========================================================================
        val avDx = WorldGeography.AVALON_DX; val avDz = WorldGeography.AVALON_DZ
        val av0 = findSafeDrySpot(-19200f + avDx, -1200f + avDz) // Boot-Spine Center
        val av1 = findSafeDrySpot(-19300f + avDx, 1300f + avDz)  // Boot-Spine South
        val av2 = findSafeDrySpot(-16800f + avDx, 3200f + avDz)  // SE Boot Heel
        val av3 = findSafeDrySpot(-25450f + avDx, -800f + avDz)  // Detached Western Emerald Isle North
        val av4 = findSafeDrySpot(-25050f + avDx, 2450f + avDz)  // Detached Western Emerald Isle South
        connectResolvedTowns(av0, av1, 14.0f, 13.0f)
        connectResolvedTowns(av1, av2, 13.0f, 12.6f)
        connectResolvedTowns(av3, av4, 13.4f, 12.8f)
        av0?.let { addAnnoSettlement(it[0], it[1], scale = 5.4f, houseCount = 14, style = RegionStyle.EUROPEAN, hasMarketHall = true, hasWarehouse = true, hasPasture = true, hasWheat = true, hasTower = true) }
        av1?.let { addAnnoSettlement(it[0], it[1], scale = 5.0f, houseCount = 12, style = RegionStyle.EUROPEAN, hasMarketHall = true, hasWarehouse = true, hasPasture = true, hasWheat = true, hasTower = true) }
        av2?.let { addAnnoSettlement(it[0], it[1], scale = 4.7f, houseCount = 10, style = RegionStyle.COASTAL, hasMarketHall = true, hasWarehouse = true, hasPasture = false, hasWheat = true, hasTower = true) }
        av3?.let { addAnnoSettlement(it[0], it[1], scale = 5.0f, houseCount = 12, style = RegionStyle.EUROPEAN, hasMarketHall = true, hasWarehouse = true, hasPasture = true, hasWheat = true, hasTower = false) }
        av4?.let { addAnnoSettlement(it[0], it[1], scale = 4.7f, houseCount = 10, style = RegionStyle.COASTAL, hasMarketHall = true, hasWarehouse = true, hasPasture = false, hasWheat = true, hasTower = true) }

        // =========================================================================
        // 10. ELDORIA (ENE 360° Ring-Atoll + Royal Central Citadel Island — 5 Towns)
        // =========================================================================
        val elDx = WorldGeography.ELDORIA_DX; val elDz = WorldGeography.ELDORIA_DZ
        val el0 = findSafeDrySpot(16000f + elDx, 0f + elDz)      // West Ring Arc
        val el1 = findSafeDrySpot(18200f + elDx, -3500f + elDz)  // NW Ring Arc
        val el2 = findSafeDrySpot(21500f + elDx, -4300f + elDz)  // North Ring Crown
        val el3 = findSafeDrySpot(18200f + elDx, 3500f + elDz)   // SW Ring Arc
        val el4 = findSafeDrySpot(21000f + elDx, 0f + elDz)      // Royal Central Citadel Island inside Inland Sea!
        connectResolvedTowns(el0, el1, 14.0f, 13.0f)
        connectResolvedTowns(el1, el2, 13.0f, 12.6f)
        connectResolvedTowns(el0, el3, 14.0f, 13.0f)
        el0?.let { addAnnoSettlement(it[0], it[1], scale = 5.2f, houseCount = 12, style = RegionStyle.EUROPEAN, hasMarketHall = true, hasWarehouse = true, hasPasture = true, hasWheat = true, hasTower = true) }
        el1?.let { addAnnoSettlement(it[0], it[1], scale = 4.9f, houseCount = 11, style = RegionStyle.EUROPEAN, hasMarketHall = true, hasWarehouse = true, hasPasture = true, hasWheat = true, hasTower = true) }
        el2?.let { addAnnoSettlement(it[0], it[1], scale = 4.7f, houseCount = 10, style = RegionStyle.COASTAL, hasMarketHall = true, hasWarehouse = true, hasPasture = false, hasWheat = true, hasTower = true) }
        el3?.let { addAnnoSettlement(it[0], it[1], scale = 4.9f, houseCount = 11, style = RegionStyle.EUROPEAN, hasMarketHall = true, hasWarehouse = true, hasPasture = true, hasWheat = true, hasTower = false) }
        el4?.let { addAnnoSettlement(it[0], it[1], scale = 5.4f, houseCount = 14, style = RegionStyle.EUROPEAN, hasMarketHall = true, hasWarehouse = true, hasPasture = true, hasWheat = true, hasTower = true) }

        // =========================================================================
        // 11. ISLANDS: PELAGIA CORAL HARBOR
        // (Ignis Volcano Island & all 20 WorldGeography.uninhabitedIslands remain 100% wild & uninhabited!)
        // =========================================================================
        findSafeDrySpot(WorldGeography.PELAGIA_X + 200f, WorldGeography.PELAGIA_Z + 450f)?.let {
            addAnnoSettlement(it[0], it[1], scale = 4.4f, houseCount = 10, style = RegionStyle.COASTAL, hasMarketHall = true, hasWarehouse = true, hasPasture = false, hasWheat = false, hasTower = true)
        }

        return finishBuild()
    }
}
