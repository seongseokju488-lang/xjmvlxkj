package com.example.anno3d

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class WorldVineyardData(
    val matChunks: List<WorldMatChunk>,
    val shadowVerts: FloatArray,
    val waterVerts: FloatArray
)

data class VineyardWorkerUnitMesh(
    val bodyVerts: FloatArray,
    val coatVerts: FloatArray,
    val propVerts: FloatArray
)

enum class VineyardWorkerRole {
    VINE_TENDER,
    GRAPE_HARVESTER,
    GRAPE_PORTER
}

data class VineyardWorkerActor(
    val role: VineyardWorkerRole,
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
 * Ultra-Detailed Anno 1800 Sunlit Vineyard Estate ("아노 포도 재배지")
 * Sited on the sunlit SW Agricultural Terrace at (VINEYARD_X = -158, VINEYARD_Z = 92),
 * strictly outside the locked ±72 x ±62 village, directly north of the Grand Estate Winery.
 *
 * Features:
 * - 43m x 34m Tuscan-European limestone courtyard & low vineyard stone wall with terracotta-capped
 *   North Gate (linking West Suburb) & South Grape-Cart Gate (linking straight to the Winery!)
 * - 8 Lush Sunlit Trellised Grapevine Rows across rich tilled loam beds with dark-oak posts,
 *   horizontal wire-and-timber crossbars, verdant trailing foliage canopies, and dozens of gleaming
 *   deep-purple & ruby hanging grape clusters
 * - 2-Story Half-Timbered Vintner's Cottage & Harvest Sorting Barn (NW) with rusticated stone
 *   cellar plinth, arched cellar doors, terracotta gable roof, stone chimney, and vine-draped
 *   timber pergola veranda stocked with sorting tables & overflowing grape baskets
 * - SW Open-Air Grape Rinse Stone Trough (live animated water), wicker picking basket stacks,
 *   and a 2-Wheeled Wooden Grape Harvest Cart brimming with freshly picked purple grapes
 * - 8 Articulated 60fps Vineyard Workers (Vine Tenders, Grape Harvesters & Grape Porters)
 */
object WorldVineyardBuilder {

    internal fun renderedTerrainY(px: Float, pz: Float): Float = WorldTextileCommon.terrainY(px, pz)

    /** Builds one lush trellised grapevine row along Z with oak posts, vine canopies, and hanging purple grape clusters. */
    private fun WorldTextileCommon.TextileMeshBuilder.addGrapeTrellisRow(
        lcx: Float, lzStart: Float, lzEnd: Float, rowIndex: Int
    ) {
        val lenZ = lzEnd - lzStart
        val midZ = (lzStart + lzEnd) * 0.5f
        val wx = ox + lcx
        // Rich tilled dark vineyard earth mound running under the trellis
        val bedSegs = 5
        val dz = lenZ / bedSegs
        for (i in 0 until bedSegs) {
            val z0 = lzStart + i * dz
            val z1 = z0 + dz
            val zm = (z0 + z1) * 0.5f
            val y = groundY(lcx, zm)
            addBoxW(MatId.CROP_SOIL, wx, y - 0.04f, oz + zm, 1.12f, 0.24f, dz + 0.06f, 0.44f, 0.34f, 0.23f)
        }
        addShadowQuad(lcx, midZ, 0.92f, lenZ * 0.52f)

        // Sturdy dark-oak trellis posts spaced along the row
        val postCount = 6
        for (p in 0 until postCount) {
            val t = p.toFloat() / (postCount - 1)
            val lz = lzStart + t * lenZ
            val y = groundY(lcx, lz)
            addBoxW(MatId.TIMBER_DARK, wx, y - 0.08f, oz + lz, 0.16f, 2.08f, 0.16f, 0.44f, 0.30f, 0.18f)
            // Short horizontal T-bar cross-arm at top to spread sunlit vine foliage
            addBoxW(MatId.TIMBER_BARN, wx, y + 1.82f, oz + lz, 0.78f, 0.10f, 0.12f, 0.54f, 0.38f, 0.24f)
        }

        // Two horizontal wooden/wire trellis rails connecting the posts
        val midY = groundY(lcx, midZ)
        for (railH in floatArrayOf(1.12f, 1.84f)) {
            addBoxW(MatId.TIMBER_BARN, wx, midY + railH, oz + midZ, 0.09f, 0.08f, lenZ, 0.58f, 0.44f, 0.28f)
        }

        // Lush gnarled woody grapevines, emerald sunlit leaf clusters, and hanging deep-purple grape bunches!
        val vineCount = 9
        for (v in 0 until vineCount) {
            val t = (v + 0.5f) / vineCount
            val lz = lzStart + t * lenZ
            val vz = oz + lz
            val y = groundY(lcx, lz)
            val gTone = 0.64f + ((rowIndex + v) % 3) * 0.07f
            // Woody twisted vine stem climbing from loam bed to crossbar
            addCylinderW(MatId.TREE_BARK, wx, y + 0.12f, vz, 0.09f, 0.06f, 1.32f, 6, 0.48f, 0.34f, 0.22f)
            // Dense emerald grapevine canopy billowing along top & sides of trellis
            addEllipsoidW(MatId.TREE_LEAVES, wx, y + 1.72f, vz, 0.58f, 0.46f, 0.76f, 4, 7, 0.30f, gTone, 0.22f)
            addEllipsoidW(MatId.TREE_LEAVES, wx - 0.32f, y + 1.46f, vz + 0.18f, 0.36f, 0.34f, 0.48f, 3, 6, 0.34f, gTone * 0.94f, 0.24f)
            addEllipsoidW(MatId.TREE_LEAVES, wx + 0.32f, y + 1.48f, vz - 0.18f, 0.36f, 0.34f, 0.48f, 3, 6, 0.28f, minOf(1f, gTone * 1.06f), 0.21f)

            // Plump hanging grape clusters (rich royal purple & deep burgundy wine grapes!) on BOTH sides of the row
            for (side in floatArrayOf(-1f, 1f)) {
                val isRuby = ((rowIndex + v + (if (side > 0f) 1 else 0)) % 3 == 0)
                val gr = if (isRuby) 0.56f else 0.42f
                val gg = if (isRuby) 0.12f else 0.14f
                val gb = if (isRuby) 0.34f else 0.54f
                val gx = wx + side * 0.46f
                val gz = vz + side * 0.14f
                // Upper cluster lobe + tapered lower grape bunch tip
                addEllipsoidW(MatId.CANVAS_COLOR, gx, y + 1.18f, gz, 0.16f, 0.22f, 0.15f, 3, 6, gr, gg, gb)
                addEllipsoidW(MatId.CANVAS_COLOR, gx, y + 0.96f, gz, 0.11f, 0.15f, 0.11f, 3, 5, gr * 0.92f, gg, gb * 1.06f)
            }
        }
    }

    /** Wicker harvest basket overflowing with freshly picked purple grapes. */
    private fun WorldTextileCommon.TextileMeshBuilder.addGrapeBasketW(
        wx: Float, wy: Float, wz: Float, scale: Float = 1.0f
    ) {
        addCylinderW(MatId.ROOF_THATCH, wx, wy, wz, 0.34f * scale, 0.44f * scale, 0.48f * scale, 8, 0.80f, 0.64f, 0.38f)
        // Heaped purple wine grapes mounded over the basket rim
        addEllipsoidW(MatId.CANVAS_COLOR, wx, wy + 0.50f * scale, wz, 0.38f * scale, 0.22f * scale, 0.38f * scale, 4, 7, 0.46f, 0.14f, 0.52f)
        addEllipsoidW(MatId.CANVAS_COLOR, wx + 0.14f * scale, wy + 0.56f * scale, wz - 0.10f * scale, 0.18f * scale, 0.15f * scale, 0.18f * scale, 3, 5, 0.56f, 0.14f, 0.38f)
    }

    fun buildVineyard(): WorldVineyardData {
        val ox = WorldGeography.VINEYARD_X
        val oz = WorldGeography.VINEYARD_Z
        val mb = WorldTextileCommon.TextileMeshBuilder(ox, oz)

        // 1. WARM LIMESTONE & TUSCAN EARTH COURTYARD + LOW STONE VINEYARD WALL (42m x 34m)
        mb.addTerrainCourtyard(MatId.STONE_LIGHT, 21.0f, 17.0f, cols = 8, rows = 6, sr = 0.88f, sg = 0.84f, sb = 0.74f)
        // Sunlit warm vineyard soil apron under the eastern & central trellis field
        mb.addTerrainCourtyard(MatId.CROP_SOIL, 11.4f, 14.8f, cols = 5, rows = 5, sr = 0.52f, sg = 0.56f, sb = 0.36f, yBias = 0.042f)
        mb.addCompoundPerimeter(
            wallMat = MatId.STONE_LIGHT,
            postMat = MatId.STONE_LIGHT,
            halfW = 21.0f, halfD = 17.0f,
            wallH = 1.15f,
            gateNorth = true, gateSouth = true, gateEast = false, gateWest = false,
            wr = 0.84f, wg = 0.80f, wb = 0.70f,
            pr = 0.68f, pg = 0.64f, pb = 0.56f
        )
        // North Suburb Entrance Arch & South Winery Harvest Gate Arch crowned with purple grape emblem finials!
        mb.addGateArch(0f, -17.0f, alongX = true, pillarMat = MatId.STONE_LIGHT, beamMat = MatId.TIMBER_DARK, accentR = 0.52f, accentG = 0.16f, accentB = 0.54f)
        mb.addGateArch(0f, 17.0f, alongX = true, pillarMat = MatId.STONE_LIGHT, beamMat = MatId.TIMBER_DARK, accentR = 0.52f, accentG = 0.16f, accentB = 0.54f)

        // 2. NW 2-STORY HALF-TIMBERED VINTNER'S COTTAGE & HARVEST SORTING BARN (lx: -19..-6, lz: -14..-3)
        val bx = -12.6f; val bz = -8.6f
        val bWx = ox + bx; val bWz = oz + bz
        val by = renderedTerrainY(bWx, bWz)
        mb.addShadowQuad(bx, bz, 7.2f, 5.8f)
        // Rusticated stone plinth & 1st floor wine-sorting hall
        mb.addBoxW(MatId.STONE_LIGHT, bWx, by - 0.16f, bWz, 12.6f, 0.85f, 9.6f, 0.68f, 0.65f, 0.58f)
        mb.addBoxW(MatId.STONE_LIGHT, bWx, by + 0.68f, bWz, 12.2f, 3.05f, 9.2f, 0.88f, 0.84f, 0.74f)
        // Arched dark-oak cellar door facing South courtyard + recessed stone lintel
        mb.addBoxW(MatId.TIMBER_DARK, bWx - 1.6f, by + 0.68f, bWz + 4.62f, 2.25f, 2.45f, 0.24f, 0.36f, 0.24f, 0.14f)
        mb.addBoxW(MatId.STONE_LIGHT, bWx - 1.6f, by + 3.08f, bWz + 4.66f, 2.65f, 0.34f, 0.32f, 0.72f, 0.68f, 0.60f)
        // 2nd Floor warm cream stucco & classic Anno dark-oak timber framing
        mb.addBoxW(MatId.WALL_CREAM, bWx, by + 3.72f, bWz, 12.6f, 2.95f, 9.6f, 0.96f, 0.92f, 0.82f)
        for (tx in floatArrayOf(-6.22f, -3.1f, 0f, 3.1f, 6.22f)) {
            mb.addBoxW(MatId.TIMBER_DARK, bWx + tx, by + 3.72f, bWz + 4.82f, 0.22f, 2.95f, 0.16f, 0.38f, 0.26f, 0.16f)
            mb.addBoxW(MatId.TIMBER_DARK, bWx + tx, by + 3.72f, bWz - 4.82f, 0.22f, 2.95f, 0.16f, 0.38f, 0.26f, 0.16f)
        }
        mb.addBoxW(MatId.TIMBER_DARK, bWx, by + 3.68f, bWz + 4.82f, 12.7f, 0.24f, 0.18f, 0.38f, 0.26f, 0.16f)
        mb.addBoxW(MatId.TIMBER_DARK, bWx, by + 6.52f, bWz + 4.82f, 12.7f, 0.24f, 0.18f, 0.38f, 0.26f, 0.16f)
        // Warm glowing amber-paned upper cottage windows
        for (wxOff in floatArrayOf(-4.4f, -1.4f, 1.8f, 4.5f)) {
            mb.addBoxW(MatId.CANVAS_COLOR, bWx + wxOff, by + 4.55f, bWz + 4.84f, 1.15f, 1.35f, 0.12f, 0.98f, 0.86f, 0.56f)
            mb.addBoxW(MatId.TIMBER_DARK, bWx + wxOff, by + 4.46f, bWz + 4.88f, 1.32f, 0.14f, 0.18f, 0.42f, 0.28f, 0.18f)
        }
        // Sunlit Mediterranean-European Terracotta Gable Roof + Chimney
        mb.addGableRoofW(
            roofMat = MatId.ROOF_TERRACOTTA,
            gableMat = MatId.WALL_CREAM,
            cx = bWx, y0 = by + 6.64f, cz = bWz,
            w = 13.4f, d = 10.6f, ridgeH = 3.65f,
            ridgeAlongX = true,
            sr = 0.88f, sg = 0.44f, sb = 0.28f,
            gr = 0.96f, gg = 0.92f, gb = 0.82f
        )
        // Tall cut-stone cottage chimney
        mb.addBoxW(MatId.STONE_LIGHT, bWx + 3.8f, by + 7.2f, bWz - 2.2f, 1.25f, 4.15f, 1.25f, 0.72f, 0.68f, 0.62f)
        mb.addBoxW(MatId.STONE_LIGHT, bWx + 3.8f, by + 11.30f, bWz - 2.2f, 1.48f, 0.28f, 1.48f, 0.84f, 0.80f, 0.74f)

        // 3. SHADED GRAPEVINE PERGOLA & SORTING VERANDA (South front of cottage, lz: -3..+2.2)
        val pCx = -12.6f; val pCz = -0.8f
        val pWx = ox + pCx; val pWz = oz + pCz
        val py = renderedTerrainY(pWx, pWz)
        mb.addShadowQuad(pCx, pCz, 6.2f, 2.8f)
        for (pxOff in floatArrayOf(-5.6f, -1.8f, 2.0f, 5.6f)) {
            mb.addBoxW(MatId.TIMBER_DARK, pWx + pxOff, py - 0.08f, pWz + 2.4f, 0.24f, 3.10f, 0.24f, 0.44f, 0.30f, 0.18f)
        }
        mb.addBoxW(MatId.TIMBER_DARK, pWx, py + 2.95f, pWz + 2.4f, 11.8f, 0.24f, 0.26f, 0.44f, 0.30f, 0.18f)
        // Timber pergola rafters draped in verdant climbing grapevines & hanging grapes
        for (ri in -5..5) {
            val rx = pWx + ri * 1.08f
            mb.addBoxW(MatId.TIMBER_BARN, rx, py + 3.14f, pWz, 0.14f, 0.14f, 5.2f, 0.56f, 0.40f, 0.24f)
            if (ri % 2 == 0) {
                mb.addEllipsoidW(MatId.TREE_LEAVES, rx, py + 3.42f, pWz + 0.8f, 0.78f, 0.32f, 1.35f, 3, 6, 0.32f, 0.68f, 0.22f)
                mb.addEllipsoidW(MatId.CANVAS_COLOR, rx + 0.15f, py + 2.92f, pWz + 1.5f, 0.14f, 0.20f, 0.14f, 3, 5, 0.46f, 0.14f, 0.52f)
            }
        }
        // Two wooden grape-sorting tables under the shaded pergola heaped with ripe clusters & baskets
        for (txOff in floatArrayOf(-3.4f, 2.6f)) {
            val twx = pWx + txOff; val twz = pWz + 0.3f
            val ty = renderedTerrainY(twx, twz)
            mb.addBoxW(MatId.TIMBER_BARN, twx, ty + 0.82f, twz, 3.2f, 0.16f, 1.35f, 0.68f, 0.52f, 0.32f)
            for (lxOff in floatArrayOf(-1.35f, 1.35f)) {
                for (lzOff in floatArrayOf(-0.48f, 0.48f)) {
                    mb.addBoxW(MatId.TIMBER_DARK, twx + lxOff, ty, twz + lzOff, 0.14f, 0.84f, 0.14f, 0.46f, 0.32f, 0.18f)
                }
            }
            mb.addGrapeBasketW(twx - 0.85f, ty + 0.98f, twz, scale = 0.85f)
            mb.addGrapeBasketW(twx + 0.10f, ty + 0.98f, twz + 0.10f, scale = 0.92f)
            mb.addGrapeBasketW(twx + 0.95f, ty + 0.98f, twz - 0.08f, scale = 0.82f)
        }

        // 4. EIGHT LUSH SUNLIT TRELLISED GRAPEVINE ROWS (East & Central-East Vineyard Field!)
        // 6 full-length rows on the wide eastern terrace + 2 sunlit south-central rows
        val eastRowXs = floatArrayOf(3.8f, 6.7f, 9.6f, 12.5f, 15.4f, 18.3f)
        for (i in eastRowXs.indices) {
            mb.addGrapeTrellisRow(lcx = eastRowXs[i], lzStart = -13.6f, lzEnd = 13.4f, rowIndex = i)
        }
        // 2 shorter rows on the north-central strip flanking the north gate avenue
        mb.addGrapeTrellisRow(lcx = -2.4f, lzStart = -13.4f, lzEnd = -3.8f, rowIndex = 6)
        mb.addGrapeTrellisRow(lcx = 0.6f, lzStart = -13.4f, lzEnd = -3.8f, rowIndex = 7)

        // 5. SW HARVEST RINSE TROUGH (LIVE ANIMATED WATER), BASKET STACKS & GRAPE HARVEST CART!
        val trCx = -15.2f; val trCz = 7.4f
        val trY = renderedTerrainY(ox + trCx, oz + trCz)
        mb.addBoxW(MatId.STONE_LIGHT, ox + trCx, trY - 0.06f, oz + trCz, 5.2f, 0.74f, 2.2f, 0.78f, 0.75f, 0.68f)
        mb.addWaterQuad(trCx - 2.25f, trCz - 0.78f, trCx + 2.25f, trCz + 0.78f, yOff = 0.58f, depth = 0.42f)

        // Overflowing grape harvest baskets lined up by the South Winery Gate & harvest lane
        val basketSpots = arrayOf(
            floatArrayOf(-8.6f, 6.2f), floatArrayOf(-7.4f, 6.8f), floatArrayOf(-8.2f, 8.0f),
            floatArrayOf(-4.8f, 12.6f), floatArrayOf(-3.6f, 13.2f), floatArrayOf(4.2f, 13.6f),
            floatArrayOf(9.8f, 14.4f), floatArrayOf(15.2f, 14.4f)
        )
        for (bs in basketSpots) {
            val wx = ox + bs[0]; val wz = oz + bs[1]
            mb.addGrapeBasketW(wx, renderedTerrainY(wx, wz), wz, scale = 1.02f)
        }

        // 2-Wheeled Wooden Grape Harvest Cart brimming with freshly picked deep-purple grapes!
        val cartLx = -6.4f; val cartLz = 10.6f
        val cWx = ox + cartLx; val cWz = oz + cartLz
        val cartY = renderedTerrainY(cWx, cWz)
        mb.addShadowQuad(cartLx, cartLz, 1.95f, 1.45f)
        mb.addBoxW(MatId.TIMBER_DARK, cWx, cartY + 0.62f, cWz, 2.65f, 0.72f, 1.48f, 0.52f, 0.36f, 0.22f)
        mb.addBoxW(MatId.TIMBER_BARN, cWx + 1.85f, cartY + 0.72f, cWz - 0.48f, 1.35f, 0.12f, 0.12f, 0.58f, 0.42f, 0.26f)
        mb.addBoxW(MatId.TIMBER_BARN, cWx + 1.85f, cartY + 0.72f, cWz + 0.48f, 1.35f, 0.12f, 0.12f, 0.58f, 0.42f, 0.26f)
        for (sz in floatArrayOf(-0.84f, 0.84f)) {
            mb.addCylinderW(MatId.TIMBER_DARK, cWx, cartY + 0.58f, cWz + sz, 0.58f, 0.58f, 0.14f, 10, 0.38f, 0.26f, 0.16f)
        }
        // Mound of deep purple & burgundy grapes heaped high inside the harvest cart!
        for (gi in -1..1) {
            mb.addEllipsoidW(MatId.CANVAS_COLOR, cWx + gi * 0.68f, cartY + 1.44f, cWz, 0.52f, 0.36f, 0.56f, 4, 7, 0.46f + (gi + 1) * 0.04f, 0.13f, 0.50f)
        }
        // Decorative sunlit cypress & olive accent trees framing the SW courtyard corner
        for (tPos in arrayOf(floatArrayOf(-18.2f, 13.8f, 1.0f), floatArrayOf(-18.6f, 2.8f, 0.88f))) {
            val tx = ox + tPos[0]; val tz = oz + tPos[1]; val ts = tPos[2]
            val ty = renderedTerrainY(tx, tz)
            mb.addShadowQuad(tPos[0], tPos[1], 1.3f * ts, 1.3f * ts)
            mb.addCylinderW(MatId.TREE_BARK, tx, ty - 0.1f, tz, 0.22f * ts, 0.14f * ts, 1.5f * ts, 6, 0.48f, 0.34f, 0.22f)
            mb.addCylinderW(MatId.TREE_LEAVES, tx, ty + 1.25f * ts, tz, 0.92f * ts, 0.12f * ts, 4.4f * ts, 7, 0.24f, 0.52f, 0.24f, capTop = false)
        }

        val (chunks, shadows, water) = mb.build()
        return WorldVineyardData(chunks, shadows, water)
    }

    fun buildVineyardWorkerUnitMesh(): VineyardWorkerUnitMesh {
        val body = WorldTextileCommon.WorkerVertBuf()
        val coat = WorldTextileCommon.WorkerVertBuf()
        val prop = WorldTextileCommon.WorkerVertBuf()

        // Boots & work trousers
        body.addBox(-0.11f, 0.00f, 0.0f, 0.13f, 0.22f, 0.20f, 0.34f, 0.24f, 0.16f)
        body.addBox(0.11f, 0.00f, 0.0f, 0.13f, 0.22f, 0.20f, 0.34f, 0.24f, 0.16f)
        body.addBox(-0.11f, 0.22f, 0.0f, 0.14f, 0.56f, 0.16f, 0.40f, 0.36f, 0.30f)
        body.addBox(0.11f, 0.22f, 0.0f, 0.14f, 0.56f, 0.16f, 0.40f, 0.36f, 0.30f)
        // Head & wide-brimmed sunlit straw vineyard hat
        body.addBox(0.0f, 1.36f, 0.0f, 0.11f, 0.09f, 0.11f, 0.93f, 0.75f, 0.61f)
        body.addBox(0.0f, 1.44f, 0.0f, 0.23f, 0.25f, 0.23f, 0.95f, 0.77f, 0.63f)
        body.addBox(0.0f, 1.65f, 0.0f, 0.52f, 0.05f, 0.52f, 0.90f, 0.78f, 0.46f)
        body.addBox(0.0f, 1.70f, 0.0f, 0.26f, 0.12f, 0.26f, 0.84f, 0.70f, 0.38f)
        body.addBox(-0.22f, 0.88f, 0.14f, 0.10f, 0.10f, 0.26f, 0.93f, 0.75f, 0.61f)
        body.addBox(0.22f, 0.88f, 0.14f, 0.10f, 0.10f, 0.26f, 0.93f, 0.75f, 0.61f)

        // Dynamically tinted tunic
        coat.addBox(0.0f, 0.76f, 0.0f, 0.40f, 0.60f, 0.26f, 1.0f, 1.0f, 1.0f)
        coat.addBox(-0.25f, 0.94f, 0.02f, 0.12f, 0.38f, 0.14f, 0.94f, 0.94f, 0.94f)
        coat.addBox(0.25f, 0.94f, 0.02f, 0.12f, 0.38f, 0.14f, 0.94f, 0.94f, 0.94f)

        // Wicker harvest basket brimming with purple wine grapes!
        prop.addBox(0.0f, 0.82f, 0.34f, 0.38f, 0.24f, 0.34f, 0.80f, 0.64f, 0.36f)
        prop.addBox(0.0f, 1.06f, 0.34f, 0.34f, 0.14f, 0.30f, 0.48f, 0.14f, 0.52f)

        return VineyardWorkerUnitMesh(body.toArray(), coat.toArray(), prop.toArray())
    }

    fun buildVineyardWorkerActors(): List<VineyardWorkerActor> = listOf(
        // 3 Vine Tenders pruning & inspecting the sunlit grape trellis aisles
        VineyardWorkerActor(VineyardWorkerRole.VINE_TENDER, 5.2f, -6.5f, 1.4f, 0.38f, 0.58f, 0.34f, 0.3f, 0),
        VineyardWorkerActor(VineyardWorkerRole.VINE_TENDER, 11.0f, 2.2f, -1.5f, 0.78f, 0.66f, 0.38f, 1.7f, 0),
        VineyardWorkerActor(VineyardWorkerRole.VINE_TENDER, 16.8f, -3.4f, -1.3f, 0.48f, 0.64f, 0.40f, 3.1f, 0),
        // 3 Grape Harvesters picking & sorting ripe purple clusters at the pergola & rows
        VineyardWorkerActor(VineyardWorkerRole.GRAPE_HARVESTER, 8.2f, 7.6f, 1.6f, 0.62f, 0.26f, 0.48f, 0.8f, 0),
        VineyardWorkerActor(VineyardWorkerRole.GRAPE_HARVESTER, -15.4f, 1.6f, 0.0f, 0.86f, 0.78f, 0.66f, 2.2f, 0),
        VineyardWorkerActor(VineyardWorkerRole.GRAPE_HARVESTER, -10.2f, 1.6f, 0.0f, 0.54f, 0.34f, 0.58f, 3.8f, 0),
        // 2 Grape Porters hauling overflowing baskets from trellis rows to sorting barn & harvest cart
        VineyardWorkerActor(VineyardWorkerRole.GRAPE_PORTER, 0f, 0f, 0f, 0.76f, 0.44f, 0.28f, 0.0f, 0),
        VineyardWorkerActor(VineyardWorkerRole.GRAPE_PORTER, 0f, 0f, 0f, 0.44f, 0.52f, 0.66f, 2.5f, 1)
    )
}
