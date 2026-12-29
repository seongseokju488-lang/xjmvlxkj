package com.example.anno3d

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class WorldSilkwormFarmData(
    val matChunks: List<WorldMatChunk>,
    val shadowVerts: FloatArray,
    val waterVerts: FloatArray
)

data class SilkwormWorkerUnitMesh(
    val bodyVerts: FloatArray,
    val coatVerts: FloatArray,
    val propVerts: FloatArray
)

enum class SilkwormWorkerRole {
    MULBERRY_PICKER,
    COCOON_REELER,
    SILK_PORTER
}

data class SilkwormWorkerActor(
    val role: SilkwormWorkerRole,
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
 * Ultra-Detailed Anno 1800 Sericulture & Silkworm Farm ("아노 누에 농가")
 * Sited on the sunlit NE Terrace at (SILKWORM_FARM_X = 208, SILKWORM_FARM_Z = -148),
 * strictly outside the locked ±72 x ±62 village, feeding raw silk west to the Weaving Mill.
 *
 * Features:
 * - 41m x 33m warm sandstone courtyard & perimeter wall with West Silk-Cart Gate and South Harvest
 *   Gate crowned with ivory carved silk-cocoon finials
 * - North-West Main Building: 2-Story Airy Sericulture Rearing Barn ("잠실 본관") with terracotta
 *   gable roof, continuous ridge ventilation cupola, 2nd-story cantilevered timber balcony stacked
 *   with round woven bamboo silkworm trays filled with mulberry leaves & snow-white cocoons, and
 *   a shaded ground-floor leaf-chopping veranda
 * - East & South-East Mulberry Orchard: 14 lush bright-green Mulberry Trees (뽕나무) dotted with
 *   dark-purple mulberry berries, leaning wooden leaf-picking ladders & wicker leaf baskets
 * - West Pavilion ("고치 삶기·제사장"): Open timber boiling & reeling shed with stone hearth,
 *   3 steaming copper boiling cauldrons (live animated 5-float water + floating cocoons), 3 wooden
 *   hand-crank silk reeling frames winding glossy cream raw silk, and a stone freshwater rinse trough
 * - South-West Cocoon Drying & Dispatch Yard: Multi-tier bamboo cocoon sun-drying racks heaped with
 *   pearly ivory silk cocoons, raw-silk skein crates & 2-wheeled Silk Dispatch Cart
 * - 8 Articulated 60fps Silkworm Farmers (Mulberry Pickers, Cocoon Reelers & Silk Porters)
 */
object WorldSilkwormFarmBuilder {

    internal fun renderedTerrainY(px: Float, pz: Float): Float = WorldTextileCommon.terrainY(px, pz)

    private fun WorldTextileCommon.TextileMeshBuilder.addMulberryTree(
        lcx: Float, lcz: Float, scale: Float, seed: Int
    ) {
        val y = groundY(lcx, lcz)
        val wx = ox + lcx; val wz = oz + lcz
        addShadowQuad(lcx, lcz, 2.25f * scale, 2.05f * scale)
        // Gnarled warm brown mulberry trunk + forked lower boughs
        addCylinderW(MatId.TREE_BARK, wx, y - 0.14f, wz, 0.24f * scale, 0.16f * scale, 1.85f * scale, 7, 0.56f, 0.42f, 0.28f)
        // Rich multi-lobe bright emerald mulberry canopy (classic wide heart-leaf sericulture tree!)
        val gTint = 0.78f + (seed % 3) * 0.06f
        addEllipsoidW(MatId.TREE_LEAVES, wx, y + 2.55f * scale, wz, 1.65f * scale, 1.15f * scale, 1.55f * scale, 5, 8, 0.36f, gTint, 0.26f)
        addEllipsoidW(MatId.TREE_LEAVES, wx - 0.85f * scale, y + 2.25f * scale, wz + 0.52f * scale, 1.15f * scale, 0.90f * scale, 1.08f * scale, 4, 7, 0.32f, gTint * 0.94f, 0.24f)
        addEllipsoidW(MatId.TREE_LEAVES, wx + 0.82f * scale, y + 2.30f * scale, wz - 0.45f * scale, 1.12f * scale, 0.88f * scale, 1.05f * scale, 4, 7, 0.40f, gTint * 1.04f, 0.28f)
        addEllipsoidW(MatId.TREE_LEAVES, wx + 0.15f * scale, y + 3.25f * scale, wz + 0.10f * scale, 1.08f * scale, 0.82f * scale, 1.02f * scale, 4, 7, 0.42f, minOf(1f, gTint * 1.08f), 0.30f)
        // 5 deep-purple ripe mulberry berry clusters peeking around the sunlit crown
        for (b in 0 until 5) {
            val a = seed * 1.3f + b * (WorldTextileCommon.TWO_PI / 5f)
            val bx = wx + cos(a) * 1.25f * scale
            val bz = wz + sin(a) * 1.18f * scale
            val by = y + (2.15f + (b % 2) * 0.55f) * scale
            addEllipsoidW(MatId.CANVAS_COLOR, bx, by, bz, 0.13f * scale, 0.16f * scale, 0.13f * scale, 3, 5, 0.42f, 0.14f, 0.36f)
        }
    }

    /** Round woven bamboo tray ("누에 채반") filled either with fresh green mulberry leaves or white cocoons. */
    private fun WorldTextileCommon.TextileMeshBuilder.addBambooTrayW(
        wx: Float, wy: Float, wz: Float, radius: Float, withCocoons: Boolean
    ) {
        addCylinderW(MatId.ROOF_THATCH, wx, wy, wz, radius, radius * 1.04f, 0.11f, 10, 0.84f, 0.72f, 0.44f)
        if (withCocoons) {
            // Plump glossy ivory-white silk cocoons heaped inside the tray!
            for (k in 0 until 6) {
                val a = k * (WorldTextileCommon.TWO_PI / 6f)
                val dist = radius * 0.44f
                addEllipsoidW(MatId.CANVAS_COLOR, wx + cos(a) * dist, wy + 0.14f, wz + sin(a) * dist, 0.15f, 0.09f, 0.11f, 3, 6, 0.98f, 0.96f, 0.88f)
            }
            addEllipsoidW(MatId.CANVAS_COLOR, wx, wy + 0.17f, wz, 0.18f, 0.11f, 0.14f, 3, 6, 0.99f, 0.97f, 0.90f)
        } else {
            // Chopped emerald mulberry leaves + tiny white silkworms feeding!
            addCylinderW(MatId.TREE_LEAVES, wx, wy + 0.09f, wz, radius * 0.86f, radius * 0.82f, 0.05f, 9, 0.36f, 0.76f, 0.28f)
            for (k in 0 until 4) {
                val a = k * 1.57f + 0.4f
                addEllipsoidW(MatId.CANVAS_COLOR, wx + cos(a) * radius * 0.38f, wy + 0.15f, wz + sin(a) * radius * 0.38f, 0.12f, 0.05f, 0.05f, 3, 5, 0.95f, 0.94f, 0.86f)
            }
        }
    }

    /** Multi-tier angled wooden sun-drying rack loaded with bamboo cocoon trays. */
    private fun WorldTextileCommon.TextileMeshBuilder.addCocoonDryingRack(
        lcx: Float, lcz: Float, lenX: Float
    ) {
        val y = groundY(lcx, lcz)
        val wx = ox + lcx; val wz = oz + lcz
        addShadowQuad(lcx, lcz, lenX * 0.56f, 1.35f)
        val hSpan = lenX * 0.46f
        for (sx in floatArrayOf(-hSpan, 0f, hSpan)) {
            addBoxW(MatId.TIMBER_DARK, wx + sx, y - 0.08f, wz - 0.62f, 0.16f, 1.65f, 0.16f, 0.50f, 0.36f, 0.22f)
            addBoxW(MatId.TIMBER_DARK, wx + sx, y - 0.08f, wz + 0.62f, 0.16f, 1.15f, 0.16f, 0.50f, 0.36f, 0.22f)
        }
        // Two tilted wooden tray rails
        addBoxW(MatId.TIMBER_BARN, wx, y + 0.92f, wz + 0.35f, lenX, 0.10f, 0.65f, 0.68f, 0.52f, 0.32f)
        addBoxW(MatId.TIMBER_BARN, wx, y + 1.38f, wz - 0.35f, lenX, 0.10f, 0.65f, 0.68f, 0.52f, 0.32f)
        val trayCount = (lenX / 1.25f).toInt().coerceAtLeast(3)
        for (i in 0 until trayCount) {
            val tx = wx - (lenX * 0.42f) + (i.toFloat() / (trayCount - 1).coerceAtLeast(1)) * (lenX * 0.84f)
            addBambooTrayW(tx, y + 1.02f, wz + 0.35f, 0.44f, withCocoons = true)
            addBambooTrayW(tx, y + 1.48f, wz - 0.35f, 0.44f, withCocoons = (i % 2 == 0))
        }
    }

    fun buildSilkwormFarm(): WorldSilkwormFarmData {
        val ox = WorldGeography.SILKWORM_FARM_X
        val oz = WorldGeography.SILKWORM_FARM_Z
        val mb = WorldTextileCommon.TextileMeshBuilder(ox, oz)

        // 1. WARM SANDSTONE COURTYARD & WHITEWASHED PERIMETER WALL WITH WEST & SOUTH GATES
        mb.addTerrainCourtyard(MatId.STONE_LIGHT, 20.5f, 16.5f, cols = 8, rows = 6, sr = 0.88f, sg = 0.84f, sb = 0.74f)
        // Rich dark loam orchard soil strip on the East side for the Mulberry Grove
        mb.addTerrainCourtyard(MatId.CROP_SOIL, 8.2f, 14.2f, cols = 4, rows = 5, sr = 0.56f, sg = 0.62f, sb = 0.42f, yBias = 0.04f)
        mb.addCompoundPerimeter(
            wallMat = MatId.WALL_CREAM, postMat = MatId.STONE_LIGHT,
            halfW = 20.5f, halfD = 16.5f, wallH = 1.10f,
            gateNorth = false, gateSouth = true, gateEast = false, gateWest = true,
            wr = 0.90f, wg = 0.87f, wb = 0.79f, pr = 0.74f, pg = 0.72f, pb = 0.66f
        )
        mb.addGateArch(0f, 16.5f, alongX = true, MatId.STONE_LIGHT, MatId.TIMBER_DARK, 0.96f, 0.93f, 0.82f)
        mb.addGateArch(-20.5f, 0f, alongX = false, MatId.STONE_LIGHT, MatId.TIMBER_DARK, 0.96f, 0.93f, 0.82f)

        // 2. NORTH-WEST MAIN BUILDING: 2-STORY AIRY SERICULTURE REARING BARN ("잠실 본관")
        val barnCx = -4.2f; val barnCz = -10.2f
        val barnW = 15.2f; val barnD = 7.4f
        val bWx = ox + barnCx; val bWz = oz + barnCz
        val barnY = renderedTerrainY(bWx, bWz)
        mb.addShadowQuad(barnCx, barnCz, barnW * 0.58f, barnD * 0.65f)
        // Cut-stone plinth + Ground floor half-timbered cream plaster walls
        mb.addBoxW(MatId.STONE_LIGHT, bWx, barnY - 0.16f, bWz, barnW + 0.45f, 0.78f, barnD + 0.45f, 0.76f, 0.74f, 0.68f)
        mb.addBoxW(MatId.WALL_CREAM, bWx, barnY + 0.60f, bWz, barnW, 3.05f, barnD, 0.96f, 0.93f, 0.85f)
        // 2nd Story cantilevered timber-louvered airy rearing hall (vital for fresh air circulation!)
        mb.addBoxW(MatId.WALL_WARM, bWx, barnY + 3.62f, bWz, barnW + 0.55f, 2.95f, barnD + 0.55f, 0.92f, 0.85f, 0.72f)
        // Timber framing posts & horizontal belt beams
        for (px in floatArrayOf(-7.5f, -3.75f, 0f, 3.75f, 7.5f)) {
            mb.addBoxW(MatId.TIMBER_DARK, bWx + px, barnY + 0.58f, bWz + barnD * 0.5f + 0.08f, 0.24f, 6.0f, 0.20f, 0.46f, 0.32f, 0.20f)
            mb.addBoxW(MatId.TIMBER_DARK, bWx + px, barnY + 0.58f, bWz - barnD * 0.5f - 0.08f, 0.24f, 6.0f, 0.20f, 0.46f, 0.32f, 0.20f)
        }
        mb.addBoxW(MatId.TIMBER_DARK, bWx, barnY + 3.55f, bWz, barnW + 0.72f, 0.24f, barnD + 0.72f, 0.44f, 0.30f, 0.18f)
        // Warm glowing louvered upper windows + grand double barn doors
        for (wxOff in floatArrayOf(-5.6f, -1.9f, 1.9f, 5.6f)) {
            mb.addBoxW(MatId.CANVAS_COLOR, bWx + wxOff, barnY + 4.35f, bWz + barnD * 0.5f + 0.32f, 1.65f, 1.25f, 0.12f, 0.95f, 0.86f, 0.62f)
            mb.addBoxW(MatId.TIMBER_DARK, bWx + wxOff, barnY + 4.92f, bWz + barnD * 0.5f + 0.35f, 1.75f, 0.12f, 0.14f, 0.42f, 0.29f, 0.18f)
        }
        mb.addBoxW(MatId.TIMBER_BARN, bWx, barnY + 0.62f, bWz + barnD * 0.5f + 0.06f, 2.55f, 2.65f, 0.18f, 0.52f, 0.36f, 0.22f)
        // Carved Ivory Silk-Cocoon Guild Sign above entrance
        mb.addBoxW(MatId.TIMBER_DARK, bWx, barnY + 3.85f, bWz + barnD * 0.5f + 0.42f, 2.35f, 0.85f, 0.16f, 0.44f, 0.30f, 0.18f)
        mb.addEllipsoidW(MatId.CANVAS_COLOR, bWx, barnY + 4.28f, bWz + barnD * 0.5f + 0.54f, 0.46f, 0.24f, 0.18f, 4, 7, 0.99f, 0.96f, 0.86f)

        // Warm Terracotta Gable Roof + Long Louvered Ventilation Ridge Cupola
        mb.addGableRoofW(
            MatId.ROOF_TERRACOTTA, MatId.WALL_CREAM,
            bWx, barnY + 6.55f, bWz,
            barnW + 1.85f, barnD + 1.85f, 3.25f, ridgeAlongX = true,
            sr = 0.84f, sg = 0.44f, sb = 0.30f
        )
        // Continuous ridge airflow monitor cupola with verdigris copper cap
        mb.addBoxW(MatId.TIMBER_DARK, bWx, barnY + 9.48f, bWz, 5.8f, 1.12f, 1.65f, 0.46f, 0.33f, 0.21f)
        mb.addBoxW(MatId.CANVAS_COLOR, bWx, barnY + 9.72f, bWz, 5.2f, 0.58f, 1.72f, 0.96f, 0.90f, 0.70f)
        mb.addGableRoofW(MatId.ROOF_COPPER, MatId.TIMBER_DARK, bWx, barnY + 10.55f, bWz, 6.4f, 2.25f, 0.88f, ridgeAlongX = true, sr = 0.28f, sg = 0.58f, sb = 0.50f)

        // Full-Length South Veranda & 2nd-Story Bamboo Tray Balcony stacked with white cocoons!
        val verZ0 = barnCz + barnD * 0.5f
        val verZ1 = verZ0 + 3.0f
        for (px in floatArrayOf(-6.8f, -3.4f, 0f, 3.4f, 6.8f)) {
            mb.addBoxW(MatId.TIMBER_DARK, bWx + px, barnY + 0.08f, oz + verZ1, 0.22f, 3.55f, 0.22f, 0.44f, 0.31f, 0.19f)
        }
        // 2nd-story sunlit drying balcony floor + timber railing + 8 bamboo trays!
        mb.addBoxW(MatId.TIMBER_BARN, bWx, barnY + 3.52f, oz + verZ0 + 1.55f, 14.2f, 0.18f, 3.1f, 0.62f, 0.46f, 0.28f)
        mb.addBoxW(MatId.TIMBER_DARK, bWx, barnY + 4.32f, oz + verZ1, 14.2f, 0.14f, 0.14f, 0.46f, 0.33f, 0.20f)
        for (k in 0 until 8) {
            val tx = bWx - 5.95f + k * 1.70f
            mb.addBambooTrayW(tx, barnY + 3.72f, oz + verZ0 + 1.55f, 0.52f, withCocoons = (k % 2 == 0))
        }
        // Ground-floor mulberry-leaf chopping tables & green leaf piles under veranda
        mb.addBoxW(MatId.TIMBER_BARN, bWx - 4.2f, barnY + 0.74f, oz + verZ0 + 1.45f, 4.2f, 0.14f, 1.15f, 0.62f, 0.46f, 0.28f)
        mb.addBoxW(MatId.TIMBER_BARN, bWx + 4.2f, barnY + 0.74f, oz + verZ0 + 1.45f, 4.2f, 0.14f, 1.15f, 0.62f, 0.46f, 0.28f)
        for (k in 0 until 3) {
            mb.addBambooTrayW(bWx - 5.4f + k * 1.2f, barnY + 0.88f, oz + verZ0 + 1.45f, 0.46f, withCocoons = false)
            mb.addBambooTrayW(bWx + 3.0f + k * 1.2f, barnY + 0.88f, oz + verZ0 + 1.45f, 0.46f, withCocoons = true)
        }

        // 3. WEST WING: OPEN COCOON BOILING & SILK REELING PAVILION ("고치 삶기·제사장")
        val pavCx = -13.8f; val pavCz = -0.2f
        val pavW = 7.6f; val pavD = 10.6f
        val pWx = ox + pavCx; val pWz = oz + pavCz
        val pavY = renderedTerrainY(pWx, pWz)
        mb.addShadowQuad(pavCx, pavCz, pavW * 0.56f, pavD * 0.56f)
        mb.addBoxW(MatId.STONE_LIGHT, pWx, pavY - 0.12f, pWz, pavW + 0.3f, 0.24f, pavD + 0.3f, 0.72f, 0.70f, 0.65f)
        for (px in floatArrayOf(-3.4f, 3.4f)) {
            for (pz in floatArrayOf(-4.8f, 0f, 4.8f)) {
                mb.addBoxW(MatId.TIMBER_DARK, pWx + px, pavY + 0.10f, pWz + pz, 0.26f, 3.35f, 0.26f, 0.44f, 0.30f, 0.18f)
            }
        }
        mb.addGableRoofW(
            MatId.ROOF_THATCH, MatId.TIMBER_BARN,
            pWx, pavY + 3.42f, pWz,
            pavW + 1.2f, pavD + 1.1f, 1.95f, ridgeAlongX = false,
            sr = 0.74f, sg = 0.64f, sb = 0.42f
        )
        // Brick Boiling Hearth + 3 Steaming Copper Cauldrons with Live Animated Water & Floating Cocoons!
        mb.addBoxW(MatId.CHIMNEY_BRICK, pWx - 1.4f, pavY + 0.10f, pWz, 2.35f, 0.92f, 7.6f, 0.76f, 0.42f, 0.32f)
        mb.addBoxW(MatId.CHIMNEY_BRICK, pWx - 2.3f, pavY + 0.10f, pWz - 3.6f, 1.15f, 6.2f, 1.15f, 0.74f, 0.40f, 0.30f)
        for (ci in -1..1) {
            val czOff = ci * 2.35f
            mb.addCylinderW(MatId.ROOF_COPPER, pWx - 1.35f, pavY + 0.88f, pWz + czOff, 0.78f, 0.86f, 0.36f, 10, 0.56f, 0.34f, 0.20f, capTop = false)
            mb.addWaterDisk(pavCx - 1.35f, pavCz + czOff, 0.72f, yOff = 1.16f, depth = 0.35f, segs = 10)
            // Floating white silk cocoons simmering in the cauldron
            for (fc in 0 until 4) {
                val a = fc * 1.57f + ci * 0.6f
                mb.addEllipsoidW(MatId.CANVAS_COLOR, pWx - 1.35f + cos(a) * 0.34f, pavY + 1.18f, pWz + czOff + sin(a) * 0.34f, 0.11f, 0.06f, 0.08f, 3, 5, 0.99f, 0.97f, 0.90f)
            }
            // Paired Wooden Silk Reeling Frame ("제사기") right beside each cauldron winding glossy white silk!
            val rx = pWx + 1.35f
            mb.addBoxW(MatId.TIMBER_DARK, rx, pavY + 0.12f, pWz + czOff - 0.65f, 1.45f, 1.45f, 0.16f, 0.48f, 0.34f, 0.21f)
            mb.addBoxW(MatId.TIMBER_DARK, rx, pavY + 0.12f, pWz + czOff + 0.65f, 1.45f, 1.45f, 0.16f, 0.48f, 0.34f, 0.21f)
            // Glossy cream-white silk spool wound onto the reel drum
            mb.addHorizontalCylinderW(MatId.CANVAS_COLOR, rx, pavY + 1.28f, pWz + czOff, 0.36f, 1.18f, alongX = false, segs = 10, sr = 0.98f, sg = 0.96f, sb = 0.88f)
        }

        // Stone Freshwater Rinse Trough right south of the Reeling Pavilion (Live Animated Water!)
        val trCx = -13.8f; val trCz = 8.4f
        val trY = renderedTerrainY(ox + trCx, oz + trCz)
        mb.addBoxW(MatId.STONE_LIGHT, ox + trCx, trY - 0.06f, oz + trCz, 5.2f, 0.72f, 2.2f, 0.72f, 0.70f, 0.66f)
        mb.addWaterQuad(trCx - 2.25f, trCz - 0.75f, trCx + 2.25f, trCz + 0.75f, yOff = 0.56f, depth = 0.42f)

        // 4. EAST & SOUTH-EAST LUSH MULBERRY ORCHARD ("뽕나무 밭", 14 Mulberry Trees + Ladders + Baskets!)
        val mulberrySpots = arrayOf(
            floatArrayOf(6.8f, -12.6f, 1.10f), floatArrayOf(12.0f, -12.6f, 1.05f), floatArrayOf(17.2f, -12.4f, 1.12f),
            floatArrayOf(6.8f, -7.2f, 1.04f),  floatArrayOf(12.0f, -7.2f, 1.14f),  floatArrayOf(17.2f, -7.0f, 1.06f),
            floatArrayOf(6.8f, -1.6f, 1.08f),  floatArrayOf(12.0f, -1.6f, 1.02f),  floatArrayOf(17.2f, -1.4f, 1.10f),
            floatArrayOf(6.8f, 4.0f, 1.05f),   floatArrayOf(12.0f, 4.0f, 1.12f),   floatArrayOf(17.2f, 4.2f, 1.04f),
            floatArrayOf(11.4f, 10.6f, 1.08f), floatArrayOf(16.8f, 10.8f, 1.14f)
        )
        for (i in mulberrySpots.indices) {
            val s = mulberrySpots[i]
            mb.addMulberryTree(s[0], s[1], s[2], seed = i + 3)
            // Add wicker leaf-harvest baskets under select mulberry trees
            if (i % 3 == 0) {
                val bx = ox + s[0] - 1.1f; val bz = oz + s[1] + 0.8f
                val by = renderedTerrainY(bx, bz)
                mb.addCylinderW(MatId.ROOF_THATCH, bx, by, bz, 0.34f, 0.42f, 0.44f, 8, 0.78f, 0.62f, 0.36f)
                mb.addEllipsoidW(MatId.TREE_LEAVES, bx, by + 0.46f, bz, 0.40f, 0.22f, 0.40f, 3, 6, 0.38f, 0.78f, 0.28f)
            }
        }
        // 2 Wooden Orchard Leaf-Picking Ladders leaning against mulberry canopies
        for (lad in arrayOf(floatArrayOf(6.8f, -5.8f), floatArrayOf(12.0f, 5.4f))) {
            val lx = ox + lad[0]; val lz = oz + lad[1]
            val ly = renderedTerrainY(lx, lz)
            mb.addBoxW(MatId.TIMBER_BARN, lx - 0.26f, ly, lz, 0.08f, 2.35f, 0.08f, 0.68f, 0.50f, 0.30f)
            mb.addBoxW(MatId.TIMBER_BARN, lx + 0.26f, ly, lz, 0.08f, 2.35f, 0.08f, 0.68f, 0.50f, 0.30f)
            for (r in 1..5) {
                mb.addBoxW(MatId.TIMBER_BARN, lx, ly + r * 0.38f, lz, 0.56f, 0.06f, 0.06f, 0.72f, 0.56f, 0.34f)
            }
        }

        // 5. SOUTH-WEST COCOON SUN-DRYING RACKS & RAW-SILK DISPATCH HANDCART
        mb.addCocoonDryingRack(lcx = -4.2f, lcz = 3.2f, lenX = 6.8f)
        mb.addCocoonDryingRack(lcx = -4.2f, lcz = 8.4f, lenX = 6.8f)
        // Stacked Raw-Silk Skein Crates near West Gate
        for (ci in 0 until 3) {
            val cx = ox - 15.6f + ci * 1.45f; val cz = oz + 12.6f
            val cy = renderedTerrainY(cx, cz)
            mb.addBoxW(MatId.TIMBER_BARN, cx, cy, cz, 1.15f, 0.82f, 1.05f, 0.68f, 0.52f, 0.32f)
            mb.addEllipsoidW(MatId.CANVAS_COLOR, cx, cy + 0.86f, cz, 0.48f, 0.26f, 0.42f, 3, 6, 0.98f, 0.96f, 0.88f)
        }
        // 2-Wheeled Silk Dispatch Handcart loaded with glistening ivory silk bundles near South/West lane!
        val cartX = 3.8f; val cartZ = 11.4f
        val cWx = ox + cartX; val cWz = oz + cartZ
        val cartY = renderedTerrainY(cWx, cWz)
        mb.addShadowQuad(cartX, cartZ, 1.75f, 1.35f)
        mb.addBoxW(MatId.TIMBER_DARK, cWx, cartY + 0.62f, cWz, 2.25f, 0.64f, 1.32f, 0.54f, 0.38f, 0.24f)
        for (sz in floatArrayOf(-0.76f, 0.76f)) {
            mb.addCylinderW(MatId.TIMBER_DARK, cWx, cartY + 0.56f, cWz + sz, 0.56f, 0.56f, 0.14f, 10, 0.38f, 0.27f, 0.17f)
        }
        // 3 Gleaming Rolled Raw-Silk Bales on the cart
        for (bi in -1..1) {
            mb.addHorizontalCylinderW(MatId.CANVAS_COLOR, cWx + bi * 0.64f, cartY + 1.38f, cWz, 0.28f, 1.12f, alongX = false, segs = 8, sr = 0.99f, sg = 0.96f, sb = 0.88f)
        }

        val (chunks, shadows, water) = mb.build()
        return WorldSilkwormFarmData(chunks, shadows, water)
    }

    fun buildSilkwormWorkerUnitMesh(): SilkwormWorkerUnitMesh {
        val body = WorldTextileCommon.WorkerVertBuf()
        val coat = WorldTextileCommon.WorkerVertBuf()
        val prop = WorldTextileCommon.WorkerVertBuf(defaultBone = 4)

        // Boots & linen trousers
        body.addBox(-0.11f, 0.00f, 0.0f, 0.13f, 0.22f, 0.20f, 0.32f, 0.24f, 0.16f)
        body.addBox(0.11f, 0.00f, 0.0f, 0.13f, 0.22f, 0.20f, 0.32f, 0.24f, 0.16f)
        body.addBox(-0.11f, 0.22f, 0.0f, 0.14f, 0.56f, 0.16f, 0.44f, 0.40f, 0.32f)
        body.addBox(0.11f, 0.22f, 0.0f, 0.14f, 0.56f, 0.16f, 0.44f, 0.40f, 0.32f)
        // Neck, head & sunlit straw sericulture hat
        body.addBox(0.0f, 1.36f, 0.0f, 0.11f, 0.09f, 0.11f, 0.93f, 0.75f, 0.61f)
        body.addBox(0.0f, 1.44f, 0.0f, 0.23f, 0.25f, 0.23f, 0.95f, 0.77f, 0.63f)
        body.addBox(0.0f, 1.65f, 0.0f, 0.48f, 0.05f, 0.48f, 0.88f, 0.76f, 0.46f)
        body.addBox(0.0f, 1.70f, 0.0f, 0.26f, 0.11f, 0.26f, 0.82f, 0.68f, 0.38f)
        body.addBox(-0.22f, 0.88f, 0.14f, 0.10f, 0.10f, 0.26f, 0.93f, 0.75f, 0.61f)
        body.addBox(0.22f, 0.88f, 0.14f, 0.10f, 0.10f, 0.26f, 0.93f, 0.75f, 0.61f)

        // Dynamically tinted tunic
        coat.addBox(0.0f, 0.76f, 0.0f, 0.40f, 0.60f, 0.26f, 1.0f, 1.0f, 1.0f)
        coat.addBox(-0.25f, 0.94f, 0.02f, 0.12f, 0.38f, 0.14f, 0.94f, 0.94f, 0.94f)
        coat.addBox(0.25f, 0.94f, 0.02f, 0.12f, 0.38f, 0.14f, 0.94f, 0.94f, 0.94f)

        // Flat woven bamboo tray carrying snow-white silk cocoons & mulberry leaves!
        prop.addBox(0.0f, 0.86f, 0.35f, 0.46f, 0.09f, 0.36f, 0.82f, 0.68f, 0.38f)
        prop.addBox(-0.09f, 0.95f, 0.35f, 0.16f, 0.09f, 0.14f, 0.99f, 0.97f, 0.88f)
        prop.addBox(0.09f, 0.95f, 0.35f, 0.16f, 0.09f, 0.14f, 0.38f, 0.76f, 0.28f)

        return SilkwormWorkerUnitMesh(body.toArray(), coat.toArray(), prop.toArray())
    }

    fun buildSilkwormWorkerActors(): List<SilkwormWorkerActor> = listOf(
        // 3 Mulberry Leaf Pickers tending the eastern Mulberry Grove
        SilkwormWorkerActor(SilkwormWorkerRole.MULBERRY_PICKER, 9.4f, -9.8f, 0.5f, 0.34f, 0.62f, 0.38f, 0.2f, 0),
        SilkwormWorkerActor(SilkwormWorkerRole.MULBERRY_PICKER, 14.4f, -4.2f, -0.8f, 0.86f, 0.74f, 0.44f, 1.6f, 0),
        SilkwormWorkerActor(SilkwormWorkerRole.MULBERRY_PICKER, 9.2f, 6.2f, 1.2f, 0.46f, 0.66f, 0.44f, 2.9f, 0),
        // 3 Cocoon Boiling & Silk Reeling Artisans inside the West Pavilion & Barn Veranda
        SilkwormWorkerActor(SilkwormWorkerRole.COCOON_REELER, -11.4f, -2.4f, (-PI * 0.5).toFloat(), 0.92f, 0.88f, 0.76f, 0.7f, 0),
        SilkwormWorkerActor(SilkwormWorkerRole.COCOON_REELER, -11.4f, 2.2f, (-PI * 0.5).toFloat(), 0.78f, 0.56f, 0.42f, 2.1f, 0),
        SilkwormWorkerActor(SilkwormWorkerRole.COCOON_REELER, -4.2f, -4.6f, PI.toFloat(), 0.52f, 0.64f, 0.76f, 3.5f, 0),
        // 2 Silk Basket Porters carrying mulberry leaves & raw silk skeins across the courtyard
        SilkwormWorkerActor(SilkwormWorkerRole.SILK_PORTER, 0f, 0f, 0f, 0.80f, 0.62f, 0.34f, 0.0f, 0),
        SilkwormWorkerActor(SilkwormWorkerRole.SILK_PORTER, 0f, 0f, 0f, 0.42f, 0.58f, 0.46f, 2.4f, 1)
    )
}
