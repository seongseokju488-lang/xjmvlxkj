package com.example.anno3d

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class ArrowWorkerUnitMesh(
    val bodyVerts: FloatArray,
    val coatVerts: FloatArray,
    val propVerts: FloatArray
)

enum class ArrowWorkerRole {
    FLETCHER,
    BOWYER,
    ARROW_PORTER
}

data class ArrowWorkerActor(
    val role: ArrowWorkerRole,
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
 * Ultra-Precision Anno 1800 Royal Arrow & Bowyer Workshop ("아노 화살 제작소")
 * — "Sunlit Tudor L-Wing Bowyer Lodge, Tall Octagonal Yew-Drying Wind-Tower & Arched Archery Range" —
 *
 * Completely distinct woodland timber-and-terracotta guild silhouette:
 *  - Rustic open oak post-and-rail garden fence with warm Tuscan stone flower planters (no dark fortress walls!)
 *  - NW Hero Landmark: Tall 3-story Octagonal Louvered Yew-Stave Drying Wind-Tower with winding timber
 *    gallery balcony, pointed terracotta spire & spinning golden 3D arrow weathervane, joined to an
 *    L-shaped cross-gabled cream half-timbered Fletcher Lodge with olive shutters & geranium flower boxes
 *  - NE Craft Chalet: Steep A-Frame Timber Bowstave Seasoning Chalet (sweeping low terracotta eaves)
 *    sheltering stacked golden Yew logs & a radiating fan rack of 6 Strung English Longbows
 *  - SE Proving Range: Curved Emerald-and-Ivory Striped Tournament Archer's Canopy facing 4 Straw
 *    Bullseye Targets backed by a sloped timber-and-earth safety berm
 *  - SW Courtyard: Open-air Vine-Draped Fletching Pergola with feather baskets, bodkin mini-forge,
 *    bristling quiver barrels + 5 living conical English Yew trees!
 */
object WorldArrowWorkshopBuilder {

    fun buildArrowWorkshop(): WorldArsenalMeshData {
        val m = ArsenalMeshBuilder(WorldGeography.ARROW_WORKSHOP_X, WorldGeography.ARROW_WORKSHOP_Z)
        buildWoodlandYardAndGates(m)
        buildOctagonalDryingTowerAndLodge(m)
        buildFletchingPergolaAndBodkinForge(m)
        buildAFrameYewChaletAndArcheryRange(m)
        buildArrowWagonAndYewGrove(m)
        return m.build()
    }

    private fun buildWoodlandYardAndGates(m: ArsenalMeshBuilder) {
        // Warm sun-baked Tuscan flagstone artisan pathways framing natural lawn & gravel archery turf
        m.addTerrainPavingQuad(MatId.STONE_LIGHT, -19.8f, -15.8f, 19.8f, 15.8f, 0.052f, 0.24f, 0.94f, 0.90f, 0.82f, CustomWorldMat.VINEYARD_TUSCAN_STONE, subX = 8, subZ = 7)
        m.addTerrainPavingQuad(MatId.STONE_LIGHT, -2.6f, -12.0f, 2.6f, 16.4f, 0.082f, 0.26f, 0.98f, 0.94f, 0.86f, CustomWorldMat.VINEYARD_TUSCAN_STONE, subX = 2, subZ = 6)
        m.addTerrainPavingQuad(MatId.STONE_LIGHT, 2.2f, -2.6f, 20.4f, 2.6f, 0.082f, 0.26f, 0.98f, 0.94f, 0.86f, CustomWorldMat.VINEYARD_TUSCAN_STONE, subX = 5, subZ = 2)

        // Open Woodland Oak Split-Rail Fence with low rustic drystone curb & terracotta cap (zero iron spikes!)
        fun addTimberFenceZ(x0: Float, x1: Float, lz: Float) {
            val len = x1 - x0
            if (len < 0.8f) return
            val cx = (x0 + x1) * 0.5f
            val y = m.gy(cx, lz)
            m.addBox(MatId.STONE_LIGHT, cx, y - 0.10f, lz, len, 0.42f, 0.44f, 0.94f, 0.89f, 0.80f, 0.5f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
            m.addBox(MatId.TIMBER_BARN, cx, y + 0.86f, lz, len, 0.11f, 0.09f, 0.62f, 0.44f, 0.25f, 0.7f)
            m.addBox(MatId.TIMBER_BARN, cx, y + 1.32f, lz, len, 0.11f, 0.09f, 0.62f, 0.44f, 0.25f, 0.7f)
            val posts = (len / 2.4f).toInt().coerceAtLeast(2)
            for (i in 0..posts) {
                val px = x0 + len * (i.toFloat() / posts)
                val py = m.gy(px, lz)
                m.addBox(MatId.TIMBER_DARK, px, py + 0.30f, lz, 0.18f, 1.24f, 0.18f, 0.44f, 0.30f, 0.18f, 0.7f)
            }
        }

        fun addTimberFenceX(lx: Float, z0: Float, z1: Float) {
            val len = z1 - z0
            if (len < 0.8f) return
            val cz = (z0 + z1) * 0.5f
            val y = m.gy(lx, cz)
            m.addBox(MatId.STONE_LIGHT, lx, y - 0.10f, cz, 0.44f, 0.42f, len, 0.94f, 0.89f, 0.80f, 0.5f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
            m.addBox(MatId.TIMBER_BARN, lx, y + 0.86f, cz, 0.09f, 0.11f, len, 0.62f, 0.44f, 0.25f, 0.7f)
            m.addBox(MatId.TIMBER_BARN, lx, y + 1.32f, cz, 0.09f, 0.11f, len, 0.62f, 0.44f, 0.25f, 0.7f)
            val posts = (len / 2.4f).toInt().coerceAtLeast(2)
            for (i in 0..posts) {
                val pz = z0 + len * (i.toFloat() / posts)
                val py = m.gy(lx, pz)
                m.addBox(MatId.TIMBER_DARK, lx, py + 0.30f, pz, 0.18f, 1.24f, 0.18f, 0.44f, 0.30f, 0.18f, 0.7f)
            }
        }

        addTimberFenceZ(-20.2f, 20.2f, -16.2f)
        addTimberFenceX(-20.2f, -16.2f, 16.2f)
        addTimberFenceZ(-20.2f, -3.0f, 16.2f); addTimberFenceZ(3.0f, 20.2f, 16.2f)
        addTimberFenceX(20.2f, -16.2f, -3.0f); addTimberFenceX(20.2f, 3.0f, 16.2f)

        // Timber-Gabled Covered Woodland Gate Arches (South & East) with Terracotta Pitched Lychgate Roofs!
        val gyS = m.gy(0f, 16.2f)
        for (side in floatArrayOf(-2.95f, 2.95f)) {
            val py = m.gy(side, 16.2f)
            m.addBox(MatId.STONE_LIGHT, side, py - 0.12f, 16.2f, 0.88f, 1.35f, 0.88f, 0.95f, 0.91f, 0.83f, 0.5f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
            m.addBox(MatId.TIMBER_DARK, side, py + 1.22f, 16.2f, 0.34f, 2.25f, 0.34f, 0.44f, 0.30f, 0.18f, 0.7f)
            m.addWroughtIronLantern(side, py + 2.85f, 16.72f, scale = 0.84f, warmTint = true)
        }
        m.addBox(MatId.TIMBER_DARK, 0f, gyS + 3.40f, 16.2f, 6.8f, 0.28f, 0.42f, 0.44f, 0.30f, 0.18f, 0.65f)
        m.addTaperedBox(MatId.ROOF_TERRACOTTA, 0f, gyS + 3.68f, 16.2f, 7.2f, 1.65f, 5.6f, 0.22f, 1.05f, 0.94f, 0.52f, 0.28f, 0.55f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE)
        m.addBeam(MatId.CANVAS_COLOR, -1.25f, gyS + 3.05f, 16.52f, 1.25f, gyS + 3.85f, 16.52f, 0.044f, 0.044f, 5, 0.96f, 0.80f, 0.28f, CustomWorldMat.PALACE_GOLD, capEnds = true)
        m.addBeam(MatId.CANVAS_COLOR, -1.25f, gyS + 3.85f, 16.52f, 1.25f, gyS + 3.05f, 16.52f, 0.044f, 0.044f, 5, 0.96f, 0.80f, 0.28f, CustomWorldMat.PALACE_GOLD, capEnds = true)

        val gyE = m.gy(20.2f, 0f)
        for (side in floatArrayOf(-2.95f, 2.95f)) {
            val py = m.gy(20.2f, side)
            m.addBox(MatId.STONE_LIGHT, 20.2f, py - 0.12f, side, 0.88f, 1.35f, 0.88f, 0.95f, 0.91f, 0.83f, 0.5f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
            m.addBox(MatId.TIMBER_DARK, 20.2f, py + 1.22f, side, 0.34f, 2.25f, 0.34f, 0.44f, 0.30f, 0.18f, 0.7f)
            m.addWroughtIronLantern(20.72f, py + 2.85f, side, scale = 0.84f, warmTint = true)
        }
        m.addBox(MatId.TIMBER_DARK, 20.2f, gyE + 3.40f, 0f, 0.42f, 0.28f, 6.8f, 0.44f, 0.30f, 0.18f, 0.65f)
        m.addTaperedBox(MatId.ROOF_TERRACOTTA, 20.2f, gyE + 3.68f, 0f, 1.65f, 7.2f, 0.22f, 5.6f, 1.05f, 0.94f, 0.52f, 0.28f, 0.55f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE)
        m.addStrungLongbow(20.68f, gyE + 3.72f, 0f, halfLen = 0.88f, curveDirX = 1f)
    }

    /** NW Hero Landmark: Tall 3-Story Octagonal Yew-Drying Wind-Tower + L-Shaped Cross-Gabled Half-Timbered Bowyer Lodge! */
    private fun buildOctagonalDryingTowerAndLodge(m: ArsenalMeshBuilder) {
        // 1. Tall Octagonal Louvered Timber Bowstave Drying Wind-Tower at (-14.4, -9.8)!
        val tx = -14.4f; val tz = -9.8f
        val ty = m.gy(tx, tz)
        val tR = 2.85f
        m.addCylinder(MatId.STONE_LIGHT, tx, ty - 0.25f, tz, tR + 0.32f, tR + 0.06f, 3.15f, 8, 0.95f, 0.91f, 0.84f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
        m.addCylinder(MatId.WALL_CREAM, tx, ty + 2.90f, tz, tR + 0.14f, tR + 0.14f, 3.40f, 8, 0.96f, 0.92f, 0.84f)
        // Upper Louvered Open-Air Yew-Seasoning Drum + Exterior Wooden Gallery Walkway!
        m.addCylinder(MatId.TIMBER_BARN, tx, ty + 6.28f, tz, tR + 0.72f, tR + 0.72f, 0.22f, 8, 0.62f, 0.44f, 0.25f)
        m.addCylinder(MatId.TIMBER_DARK, tx, ty + 6.50f, tz, tR - 0.12f, tR - 0.12f, 2.55f, 8, 0.46f, 0.31f, 0.18f)
        for (i in 0 until 8) {
            val a = i * (PI / 4.0).toFloat()
            val cs = cos(a); val sn = sin(a)
            // Gallery rail posts + corner timber studs
            m.addBox(MatId.TIMBER_DARK, tx + cs * (tR + 0.60f), ty + 6.48f, tz + sn * (tR + 0.60f), 0.14f, 1.05f, 0.14f, 0.42f, 0.28f, 0.17f, 0.7f)
            m.addBox(MatId.TIMBER_DARK, tx + cs * (tR + 0.14f), ty + 2.90f, tz + sn * (tR + 0.14f), 0.20f, 3.40f, 0.20f, 0.40f, 0.27f, 0.16f, 0.7f)
            val aNext = (i + 1) * (PI / 4.0).toFloat()
            m.addBeam(MatId.TIMBER_BARN, tx + cs * (tR + 0.60f), ty + 7.42f, tz + sn * (tR + 0.60f), tx + cos(aNext) * (tR + 0.60f), ty + 7.42f, tz + sin(aNext) * (tR + 0.60f), 0.06f, 0.06f, 5, 0.60f, 0.42f, 0.24f)
            // Horizontal ventilation louver slats on upper drying chamber
            for (lv in 0..3) {
                val ly = ty + 6.82f + lv * 0.48f
                m.addBeam(MatId.TIMBER_BARN, tx + cs * (tR - 0.04f), ly, tz + sn * (tR - 0.04f), tx + cos(aNext) * (tR - 0.04f), ly, tz + sin(aNext) * (tR - 0.04f), 0.045f, 0.045f, 4, 0.74f, 0.56f, 0.32f)
            }
        }
        // Steep Pointed Terracotta Witch-Hat Spire + Giant Gilded Arrow Weathervane!
        val spireY = ty + 9.02f
        m.addCone(MatId.ROOF_TERRACOTTA, tx, spireY, tz, tR + 0.78f, 4.45f, 8, 0.94f, 0.50f, 0.27f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE)
        m.addBeam(MatId.CANVAS_COLOR, tx, spireY + 4.35f, tz, tx, spireY + 5.75f, tz, 0.042f, 0.025f, 6, 0.96f, 0.80f, 0.28f, CustomWorldMat.PALACE_GOLD)
        // Giant 3D Golden Arrow pointing East at the summit of the Drying Tower!
        m.addBeam(MatId.CANVAS_COLOR, tx - 1.35f, spireY + 5.35f, tz, tx + 1.35f, spireY + 5.35f, tz, 0.055f, 0.042f, 6, 0.98f, 0.82f, 0.30f, CustomWorldMat.PALACE_GOLD, capEnds = true)
        m.addCone(MatId.CANVAS_COLOR, tx + 1.48f, spireY + 5.20f, tz, 0.18f, 0.44f, 5, 0.98f, 0.84f, 0.34f, CustomWorldMat.PALACE_GOLD)

        // 2. East Wing of L-Shaped Half-Timbered Bowyer Lodge (-8.2, -9.8)
        val ex = -8.2f; val ez = -9.8f
        val ey = m.gy(ex, ez)
        val eHW = 4.6f; val eHD = 3.1f
        val gH = 3.25f; val uH = 2.65f
        val rY = ey + gH + uH
        m.addBox(MatId.STONE_LIGHT, ex, ey - 0.22f, ez, eHW * 2f, gH + 0.22f, eHD * 2f, 0.96f, 0.92f, 0.85f, 0.45f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
        m.addBox(MatId.TIMBER_DARK, ex, ey + gH - 0.12f, ez, eHW * 2f + 0.44f, 0.22f, eHD * 2f + 0.44f, 0.42f, 0.28f, 0.17f, 0.65f)
        m.addBox(MatId.WALL_CREAM, ex, ey + gH + 0.10f, ez, eHW * 2f + 0.32f, uH - 0.10f, eHD * 2f + 0.32f, 0.97f, 0.93f, 0.85f, 0.45f)
        for (ix in -2..2) {
            val px = ex + ix * (eHW * 0.92f)
            m.addBox(MatId.TIMBER_DARK, px, ey + gH + 0.10f, ez + eHD + 0.18f, 0.18f, uH - 0.10f, 0.08f, 0.40f, 0.27f, 0.17f, 0.7f)
            m.addBox(MatId.TIMBER_DARK, px, ey + gH + 0.10f, ez - eHD - 0.18f, 0.18f, uH - 0.10f, 0.08f, 0.40f, 0.27f, 0.17f, 0.7f)
        }
        // Steep Warm Terracotta Barrel-Tile Gable Roof + Forest-Green Velvet Banners & Flower-Box Casement Windows!
        val eTopY = rY + 2.95f
        m.addQuad(MatId.ROOF_TERRACOTTA, ex - eHW - 0.55f, rY, ez + eHD + 0.65f, ex + eHW + 0.65f, rY, ez + eHD + 0.65f, ex + eHW + 0.65f, eTopY, ez, ex - eHW - 0.55f, eTopY, ez, 0f, 0f, 4.8f, 2.4f, 0.98f, 0.94f, 0.88f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE)
        m.addQuad(MatId.ROOF_TERRACOTTA, ex + eHW + 0.65f, rY, ez - eHD - 0.65f, ex - eHW - 0.55f, rY, ez - eHD - 0.65f, ex - eHW - 0.55f, eTopY, ez, ex + eHW + 0.65f, eTopY, ez, 0f, 0f, 4.8f, 2.4f, 0.90f, 0.86f, 0.80f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE)
        m.addQuad(MatId.WALL_CREAM, ex + eHW + 0.16f, rY, ez - eHD - 0.16f, ex + eHW + 0.16f, rY, ez + eHD + 0.16f, ex + eHW + 0.16f, eTopY, ez, ex + eHW + 0.16f, eTopY, ez, 0f, 0f, 2f, 2f, 0.95f, 0.91f, 0.83f)
        // Guild Door + Hanging Longbow Sign + 6-Pane Casement Windows with Olive Shutters & Blooming Flower Boxes
        m.addBox(MatId.TIMBER_DARK, ex + 0.4f, ey + 0.08f, ez + eHD + 0.06f, 2.05f, 2.45f, 0.22f, 0.46f, 0.31f, 0.19f, 0.65f)
        m.addWroughtIronLantern(ex - 1.1f, ey + 2.35f, ez + eHD + 0.34f, scale = 0.72f, warmTint = true)
        m.addWroughtIronLantern(ex + 1.9f, ey + 2.35f, ez + eHD + 0.34f, scale = 0.72f, warmTint = true)
        m.addCasementWindowZ(ex - 2.6f, ey + 1.92f, ez + eHD, 1.18f, 1.32f, facingSouth = true, ironGrille = false, withShutters = true, withFlowerBox = true)
        m.addCasementWindowZ(ex - 2.2f, ey + gH + 1.45f, ez + eHD + 0.16f, 1.18f, 1.30f, facingSouth = true, ironGrille = false, withShutters = true, withFlowerBox = true)
        m.addCasementWindowZ(ex + 2.2f, ey + gH + 1.45f, ez + eHD + 0.16f, 1.18f, 1.30f, facingSouth = true, ironGrille = false, withShutters = true, withFlowerBox = true)
        m.addCasementWindowX(ex + eHW, ey + 1.92f, ez, 1.18f, 1.30f, facingEast = true, ironGrille = false)
        m.addCasementWindowX(ex + eHW + 0.16f, ey + gH + 1.45f, ez, 1.18f, 1.30f, facingEast = true, ironGrille = false)

        // 3. Cross-Gabled South Wing of the L-Shaped Lodge (-14.4, -3.6) forming a sheltered inner artisan court!
        val sx = -14.4f; val sz = -3.6f
        val sy = m.gy(sx, sz)
        val sHW = 2.9f; val sHD = 3.8f
        val srY = sy + gH + uH
        m.addBox(MatId.STONE_LIGHT, sx, sy - 0.22f, sz, sHW * 2f, gH + 0.22f, sHD * 2f, 0.96f, 0.92f, 0.85f, 0.45f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
        m.addBox(MatId.WALL_CREAM, sx, sy + gH + 0.08f, sz, sHW * 2f + 0.28f, uH - 0.08f, sHD * 2f + 0.28f, 0.97f, 0.93f, 0.85f, 0.45f)
        val sTopY = srY + 2.75f
        m.addQuad(MatId.ROOF_TERRACOTTA, sx + sHW + 0.62f, srY, sz - sHD - 0.4f, sx + sHW + 0.62f, srY, sz + sHD + 0.62f, sx, sTopY, sz + sHD + 0.62f, sx, sTopY, sz - sHD - 0.4f, 0f, 0f, 3.6f, 2.2f, 0.98f, 0.94f, 0.88f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE)
        m.addQuad(MatId.ROOF_TERRACOTTA, sx - sHW - 0.62f, srY, sz + sHD + 0.62f, sx - sHW - 0.62f, srY, sz - sHD - 0.4f, sx, sTopY, sz - sHD - 0.4f, sx, sTopY, sz + sHD + 0.62f, 0f, 0f, 3.6f, 2.2f, 0.90f, 0.86f, 0.80f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE)
        m.addQuad(MatId.WALL_CREAM, sx - sHW - 0.14f, srY, sz + sHD + 0.14f, sx + sHW + 0.14f, srY, sz + sHD + 0.14f, sx, sTopY, sz + sHD + 0.14f, sx, sTopY, sz + sHD + 0.14f, 0f, 0f, 2f, 2f, 0.95f, 0.91f, 0.83f)
        // Emerald Fletcher Banners + Casement Windows facing the inner yard
        m.addCasementWindowX(sx + sHW, sy + 1.92f, sz + 0.6f, 1.16f, 1.30f, facingEast = true, ironGrille = false)
        m.addCasementWindowX(sx + sHW + 0.14f, sy + gH + 1.45f, sz + 0.6f, 1.16f, 1.28f, facingEast = true, ironGrille = false)
        m.addCasementWindowZ(sx, sy + gH + 1.45f, sz + sHD + 0.14f, 1.22f, 1.30f, facingSouth = true, ironGrille = false, withShutters = true, withFlowerBox = true)
        m.addBox(MatId.CANVAS_COLOR, sx + sHW + 0.22f, sy + gH + 0.25f, sz - 1.35f, 0.06f, 2.05f, 0.66f, 0.16f, 0.50f, 0.26f, 0.6f, CustomWorldMat.RALLY_VELVET_DAMASK)
        m.addShadowQuad(-11.4f, -7.2f, 8.2f, 7.6f, 0.52f)
    }

    /** SW Sector: Open Sunlit Timber Fletching Pergola, Goose-Feather Baskets, Bodkin Mini-Forge & 6 Bristling Quiver Barrels! */
    private fun buildFletchingPergolaAndBodkinForge(m: ArsenalMeshBuilder) {
        val px = -11.2f; val pz = 8.4f
        val hw = 6.0f; val hd = 4.2f
        val py = m.gy(px, pz)
        val dy = py + 0.14f

        // Raised Tuscan stone garden veranda + airy open timber pergola rafters with vine leaf sprays!
        m.addBox(MatId.STONE_LIGHT, px, py - 0.10f, pz, hw * 2f + 0.3f, 0.24f, hd * 2f + 0.3f, 0.94f, 0.90f, 0.82f, 0.45f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
        val pH = 3.20f
        for (cx in floatArrayOf(px - hw + 0.35f, px, px + hw - 0.35f)) {
            for (cz in floatArrayOf(pz - hd + 0.35f, pz + hd - 0.35f)) {
                m.addBox(MatId.TIMBER_DARK, cx, dy, cz, 0.24f, pH, 0.24f, 0.46f, 0.32f, 0.19f, 0.65f)
            }
        }
        // Open pergola rafters + warm emerald-and-cream sunshade cloth draped across the center bays + living ivy boughs!
        for (k in 0..8) {
            val rx = px - hw + 0.4f + k * ((hw * 2f - 0.8f) / 8f)
            m.addBox(MatId.TIMBER_BARN, rx, dy + pH, pz, 0.14f, 0.18f, hd * 2f + 0.6f, 0.58f, 0.40f, 0.23f, 0.7f)
        }
        m.addQuad(MatId.CANVAS_COLOR, px - 4.4f, dy + pH + 0.20f, pz + hd - 0.2f, px + 4.4f, dy + pH + 0.20f, pz + hd - 0.2f, px + 4.4f, dy + pH + 0.38f, pz - hd + 0.2f, px - 4.4f, dy + pH + 0.38f, pz - hd + 0.2f, 0f, 0f, 4.4f, 2.2f, 0.22f, 0.58f, 0.32f, CustomWorldMat.MARKET_AWNING)
        for (i in 0..5) {
            val vx = px - hw + 0.8f + i * 2.1f
            m.addLeafBoughCard(vx, dy + pH + 0.12f, pz + hd + 0.10f, 1.35f, 0.95f, 0.15f + i * 0.4f, 0.25f, 0.26f, 0.56f, 0.22f, row = 0, col = i % 3)
        }

        // 3 Oak Fletching Workbenches with parallel arrow shafts, feather baskets & bodkin trays
        for (bi in 0..2) {
            val bx = px - 2.4f + bi * 3.45f
            val bz = pz + (if (bi == 1) -1.25f else 1.25f)
            m.addBox(MatId.TIMBER_BARN, bx, dy + 0.82f, bz, 2.65f, 0.12f, 1.02f, 0.72f, 0.54f, 0.32f, 0.65f)
            for (lx in floatArrayOf(-1.12f, 1.12f)) {
                for (lz in floatArrayOf(-0.38f, 0.38f)) {
                    m.addBox(MatId.TIMBER_DARK, bx + lx, dy, bz + lz, 0.13f, 0.82f, 0.13f, 0.44f, 0.30f, 0.19f, 0.7f)
                }
            }
            for (s in -4..4) {
                m.addBeam(MatId.TIMBER_BARN, bx - 1.0f, dy + 0.96f, bz + s * 0.065f, bx + 0.15f, dy + 0.96f, bz + s * 0.065f, 0.015f, 0.014f, 4, 0.82f, 0.66f, 0.40f)
                m.addCone(MatId.CANVAS_COLOR, bx + 0.18f, dy + 0.94f, bz + s * 0.065f, 0.022f, 0.07f, 4, 0.78f, 0.82f, 0.88f, CustomWorldMat.SMELTER_IRON)
            }
            m.addCylinder(MatId.WHEAT_GOLD, bx + 0.78f, dy + 0.94f, bz - 0.14f, 0.22f, 0.28f, 0.26f, 8, 0.82f, 0.66f, 0.36f)
            m.addSphere(MatId.CANVAS_COLOR, bx + 0.78f, dy + 1.24f, bz - 0.14f, 0.24f, 0.15f, 0.24f, 3, 6, 0.98f, 0.97f, 0.94f)
            m.addSphere(MatId.CANVAS_COLOR, bx + 0.86f, dy + 1.26f, bz - 0.06f, 0.11f, 0.10f, 0.11f, 3, 5, 0.90f, 0.22f, 0.22f)
        }

        // Compact Bodkin Arrowhead Mini-Forge & Live Stone Quenching Basin at West edge
        val hfX = px - 4.75f; val hfZ = pz - 1.95f
        m.addBox(MatId.CHIMNEY_BRICK, hfX, dy, hfZ, 1.48f, 0.95f, 1.32f, 0.90f, 0.82f, 0.76f, 0.55f, CustomWorldMat.SMELTER_BRICK)
        m.addBox(MatId.CANVAS_COLOR, hfX, dy + 0.90f, hfZ, 0.88f, 0.12f, 0.74f, 1.0f, 0.70f, 0.22f, 0.8f, CustomWorldMat.SMELTER_MOLTEN)
        m.addCylinder(MatId.CANVAS_COLOR, hfX, dy + 1.60f, hfZ, 0.30f, 0.24f, 3.45f, 8, 0.24f, 0.26f, 0.30f, CustomWorldMat.SMELTER_IRON)
        m.addHornedAnvilOnStump(hfX + 0.25f, dy, hfZ + 1.75f, glowingWorkpiece = false)
        val qbX = hfX + 0.15f; val qbZ = hfZ + 3.40f
        m.addBox(MatId.STONE_LIGHT, qbX, dy, qbZ, 1.42f, 0.70f, 1.02f, 0.92f, 0.89f, 0.84f, 0.5f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
        m.addWaterQuad(qbX, dy + 0.60f, qbZ, 0.54f, 0.34f)

        for ((idx, qc) in arrayOf(
            floatArrayOf(px - 3.6f, pz + 3.1f), floatArrayOf(px - 2.4f, pz + 3.1f),
            floatArrayOf(px + 1.8f, pz + 3.1f), floatArrayOf(px + 3.0f, pz + 3.1f),
            floatArrayOf(px + 4.7f, pz - 2.4f), floatArrayOf(px + 5.4f, pz - 1.4f)
        ).withIndex()) {
            m.addQuiverBarrelWithArrows(qc[0], dy, qc[1], scale = 1.04f, seed = idx + 3)
        }
        m.addShadowQuad(px, pz, hw + 1.2f, hd + 1.2f, 0.44f)
    }

    /** NE Steep A-Frame Chalet Yew-Seasoning Rack + SE Arched-Canopy Royal Archery Proving Range (4 Bullseye Targets)! */
    private fun buildAFrameYewChaletAndArcheryRange(m: ArsenalMeshBuilder) {
        // 1. NE Steep Sweeping A-Frame Chalet Bowstave Seasoning Pavilion (distinct triangular chalet silhouette!)
        val sx = 10.6f; val sz = -8.4f
        val hw = 6.0f; val hd = 4.2f
        val sy = m.gy(sx, sz)
        val dy = sy + 0.14f
        m.addBox(MatId.STONE_LIGHT, sx, sy - 0.10f, sz, hw * 2f + 0.4f, 0.24f, hd * 2f + 0.4f, 0.94f, 0.90f, 0.82f, 0.45f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
        val eaveY = dy + 1.25f
        val peakY = dy + 5.95f
        // Giant sweeping A-frame terracotta roof descending nearly to the ground on North & South slopes!
        m.addQuad(MatId.ROOF_TERRACOTTA, sx - hw - 0.55f, eaveY, sz + hd + 0.55f, sx + hw + 0.55f, eaveY, sz + hd + 0.55f, sx + hw + 0.55f, peakY, sz, sx - hw - 0.55f, peakY, sz, 0f, 0f, 5.2f, 3.6f, 0.98f, 0.94f, 0.88f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE)
        m.addQuad(MatId.ROOF_TERRACOTTA, sx + hw + 0.55f, eaveY, sz - hd - 0.55f, sx - hw - 0.55f, eaveY, sz - hd - 0.55f, sx - hw - 0.55f, peakY, sz, sx + hw + 0.55f, peakY, sz, 0f, 0f, 5.2f, 3.6f, 0.90f, 0.86f, 0.80f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE)
        for (fx in floatArrayOf(sx - hw + 0.2f, sx, sx + hw - 0.2f)) {
            m.addBeam(MatId.TIMBER_DARK, fx, dy, sz + hd + 0.2f, fx, peakY + 0.06f, sz, 0.16f, 0.14f, 6, 0.42f, 0.28f, 0.17f)
            m.addBeam(MatId.TIMBER_DARK, fx, dy, sz - hd - 0.2f, fx, peakY + 0.06f, sz, 0.16f, 0.14f, 6, 0.42f, 0.28f, 0.17f)
        }
        // Stacked golden English Yew bowstaves & 6 Strung Longbows fanned on the Bowyer's Tillering Rack
        for (stackIdx in 0..1) {
            val lx = sx - 3.6f + stackIdx * 3.2f
            for (layer in 0..4) {
                val ly = dy + 0.12f + layer * 0.24f
                for (k in 0..4) {
                    val lz = sz - 1.6f + k * 0.34f
                    m.addBeam(MatId.TIMBER_BARN, lx - 1.25f, ly, lz, lx + 1.25f, ly, lz, 0.095f, 0.092f, 6, 0.78f - stackIdx * 0.09f, 0.56f - stackIdx * 0.08f, 0.28f, capEnds = true)
                }
            }
        }
        val brX = sx + 3.4f; val brZ = sz
        m.addBox(MatId.TIMBER_DARK, brX, dy, brZ, 3.6f, 0.18f, 0.82f, 0.44f, 0.30f, 0.19f, 0.6f)
        for (k in 0..4) {
            m.addStrungLongbow(brX - 1.4f + k * 0.70f, dy + 1.15f, brZ + 0.18f, halfLen = 0.88f, curveDirX = 1f)
        }
        m.addShadowQuad(sx, sz, hw + 1.4f, hd + 1.4f, 0.48f)

        // 2. SE Covered Arched-Canopy Royal Archery Proving Range + 4 Straw Bullseye Targets!
        val slX = 7.4f; val slY = m.gy(slX, 8.2f)
        // Curved emerald-and-ivory striped tournament canopy over the archer's shooting box!
        for (pz in floatArrayOf(4.2f, 8.2f, 12.2f)) {
            val py = m.gy(slX, pz)
            m.addBox(MatId.TIMBER_DARK, slX - 1.4f, py, pz, 0.22f, 3.05f, 0.22f, 0.44f, 0.30f, 0.18f, 0.7f)
            m.addBox(MatId.TIMBER_DARK, slX + 1.0f, py, pz, 0.22f, 3.35f, 0.22f, 0.44f, 0.30f, 0.18f, 0.7f)
        }
        m.addQuad(MatId.CANVAS_COLOR, slX - 1.65f, slY + 3.05f, 3.8f, slX + 1.25f, slY + 3.45f, 3.8f, slX + 1.25f, slY + 3.45f, 12.6f, slX - 1.65f, slY + 3.05f, 12.6f, 0f, 0f, 2.4f, 4.6f, 0.20f, 0.56f, 0.30f, CustomWorldMat.MARKET_AWNING)
        m.addBox(MatId.TIMBER_BARN, slX + 0.95f, slY + 0.86f, 8.2f, 0.16f, 0.14f, 8.2f, 0.62f, 0.44f, 0.26f, 0.7f)
        m.addQuiverBarrelWithArrows(slX + 0.25f, slY, 5.8f, scale = 1.04f, seed = 19)
        m.addQuiverBarrelWithArrows(slX + 0.25f, slY, 10.6f, scale = 1.04f, seed = 27)

        // 4 Woven Straw Bullseye Targets backed by sloped timber-and-earth arrow-catch backstop berm!
        val rngX = 15.6f; val rngY = m.gy(rngX, 8.2f)
        m.addTaperedBox(MatId.TIMBER_DARK, rngX + 1.65f, rngY - 0.12f, 8.2f, 1.45f, 10.6f, 0.48f, 10.2f, 3.05f, 0.46f, 0.32f, 0.20f, 0.55f)
        for (tz in floatArrayOf(4.6f, 7.0f, 9.4f, 11.8f)) {
            m.addStrawArcheryTarget(rngX, m.gy(rngX, tz), tz, facingWest = true)
        }
    }

    private fun buildArrowWagonAndYewGrove(m: ArsenalMeshBuilder) {
        // Authentic 4-Wheeled Arrow Munitions Delivery Wagon (Center-South Yard)
        val wx = 1.6f; val wz = 9.8f
        val deckY = m.addEuropeanCargoWagonChassis(wx, wz, blanketR = 0.18f, blanketG = 0.48f, blanketB = 0.24f)
        m.addBox(MatId.TIMBER_BARN, wx - 0.82f, deckY, wz - 0.34f, 1.56f, 0.52f, 0.64f, 0.78f, 0.60f, 0.36f, 0.7f)
        m.addBox(MatId.TIMBER_BARN, wx - 0.82f, deckY + 0.52f, wz - 0.34f, 1.56f, 0.44f, 0.60f, 0.74f, 0.56f, 0.33f, 0.7f)
        m.addQuiverBarrelWithArrows(wx - 1.15f, deckY, wz + 0.36f, scale = 0.92f, seed = 21)
        m.addQuiverBarrelWithArrows(wx - 0.42f, deckY, wz + 0.36f, scale = 0.92f, seed = 32)
        m.addQuiverBarrelWithArrows(wx + 0.38f, deckY, wz + 0.34f, scale = 0.92f, seed = 43)
        m.addStrungLongbow(wx + 0.44f, deckY + 0.78f, wz - 0.34f, halfLen = 0.72f, curveDirX = 1f)

        // Lush Conical Living English Yew Grove (5 Living Alpha-Cutout Yew Trees + 1 Oak — ZERO clay spheres!)
        m.addLivingYewTree(-18.2f, -13.8f, height = 6.8f, seed = 7)
        m.addLivingYewTree(18.0f, -13.6f, height = 7.2f, seed = 17)
        m.addLivingYewTree(18.2f, -3.6f, height = 6.1f, seed = 23)
        m.addLivingYewTree(18.0f, 14.2f, height = 6.5f, seed = 29)
        m.addLivingYewTree(-18.2f, 2.2f, height = 5.8f, seed = 35)
        m.addLivingOakTree(-17.8f, 13.8f, scale = 0.86f, seed = 41)
    }

    /** 60fps Animated Master Fletcher & Bowyer (bone-encoded WorkerVertBuf — ZERO walking stretching!). */
    fun buildArrowWorkerUnitMesh(): ArrowWorkerUnitMesh {
        val body = WorldTextileCommon.WorkerVertBuf()
        val coat = WorldTextileCommon.WorkerVertBuf()
        val prop = WorldTextileCommon.WorkerVertBuf(defaultBone = 4)

        // Bone 0: Leather woodland boots & fitted trousers
        body.addBox(-0.10f, 0.00f, 0.02f, 0.13f, 0.24f, 0.22f, 0.34f, 0.22f, 0.13f, bone = 0)
        body.addBox(0.10f, 0.00f, 0.02f, 0.13f, 0.24f, 0.22f, 0.34f, 0.22f, 0.13f, bone = 0)
        body.addBox(-0.10f, 0.24f, 0.0f, 0.14f, 0.54f, 0.16f, 0.36f, 0.32f, 0.24f, bone = 0)
        body.addBox(0.10f, 0.24f, 0.0f, 0.14f, 0.54f, 0.16f, 0.36f, 0.32f, 0.24f, bone = 0)
        // Bone 1: Belt, waist quiver pouch, neck, head & forest-green feathered fletcher beret!
        body.addBox(0.0f, 0.74f, 0.0f, 0.42f, 0.08f, 0.28f, 0.38f, 0.24f, 0.14f, bone = 1)
        body.addBox(0.22f, 0.54f, -0.04f, 0.12f, 0.32f, 0.12f, 0.48f, 0.30f, 0.17f, bone = 1)
        body.addBox(0.0f, 1.38f, 0.0f, 0.12f, 0.09f, 0.12f, 0.93f, 0.75f, 0.61f, bone = 1)
        body.addBox(0.0f, 1.46f, 0.0f, 0.21f, 0.22f, 0.21f, 0.94f, 0.76f, 0.62f, bone = 1)
        body.addBox(0.0f, 1.66f, 0.0f, 0.28f, 0.10f, 0.28f, 0.16f, 0.44f, 0.22f, bone = 1)
        body.addBox(0.14f, 1.74f, -0.06f, 0.05f, 0.18f, 0.06f, 0.98f, 0.97f, 0.94f, bone = 1)
        // Bones 2 & 3: Forearms
        body.addBox(0.22f, 0.90f, 0.15f, 0.095f, 0.095f, 0.26f, 0.93f, 0.75f, 0.61f, bone = 2)
        body.addBox(-0.22f, 0.90f, 0.15f, 0.095f, 0.095f, 0.26f, 0.93f, 0.75f, 0.61f, bone = 3)

        // Dynamically tinted fletcher guild tunic & sleeves
        coat.addBox(0.0f, 0.80f, 0.0f, 0.40f, 0.56f, 0.26f, 1.0f, 1.0f, 1.0f, bone = 1)
        coat.addBox(0.24f, 0.96f, 0.02f, 0.12f, 0.36f, 0.14f, 0.94f, 0.94f, 0.94f, bone = 2)
        coat.addBox(-0.24f, 0.96f, 0.02f, 0.12f, 0.36f, 0.14f, 0.94f, 0.94f, 0.94f, bone = 3)

        // Bone 4: Rigid carried feathered arrow bundle & curved golden yew bow stave!
        prop.addBox(-0.18f, 0.76f, 0.30f, 0.14f, 0.58f, 0.14f, 0.76f, 0.58f, 0.34f)
        prop.addBox(-0.18f, 1.32f, 0.30f, 0.20f, 0.16f, 0.20f, 0.98f, 0.97f, 0.94f)
        prop.addBox(-0.14f, 1.36f, 0.33f, 0.09f, 0.12f, 0.09f, 0.90f, 0.22f, 0.20f)
        prop.addBox(0.24f, 0.58f, 0.30f, 0.05f, 0.96f, 0.06f, 0.72f, 0.46f, 0.20f)

        return ArrowWorkerUnitMesh(body.toArray(), coat.toArray(), prop.toArray())
    }

    fun buildArrowWorkerActors(): List<ArrowWorkerActor> = listOf(
        // 3 Master Fletchers gluing feathers & fitting steel bodkins under the SW Pergola
        ArrowWorkerActor(ArrowWorkerRole.FLETCHER, -13.6f, 10.6f, 3.14f, 0.22f, 0.56f, 0.28f, 0.3f, 0),
        ArrowWorkerActor(ArrowWorkerRole.FLETCHER, -10.1f, 8.1f, 3.14f, 0.78f, 0.54f, 0.26f, 1.6f, 0),
        ArrowWorkerActor(ArrowWorkerRole.FLETCHER, -6.7f, 10.6f, 3.14f, 0.34f, 0.52f, 0.36f, 2.9f, 0),
        // 3 Bowyers shaping yew staves at the NE A-Frame Chalet & testing arrows under the SE Shooting Canopy
        ArrowWorkerActor(ArrowWorkerRole.BOWYER, 8.4f, -3.6f, 3.14f, 0.64f, 0.44f, 0.24f, 0.8f, 0),
        ArrowWorkerActor(ArrowWorkerRole.BOWYER, 13.6f, -3.6f, 3.14f, 0.20f, 0.48f, 0.34f, 2.2f, 0),
        ArrowWorkerActor(ArrowWorkerRole.BOWYER, 7.2f, 8.2f, (PI * 0.5).toFloat(), 0.26f, 0.60f, 0.30f, 3.5f, 0),
        // 2 Arrow Porters hauling quiver bundles across the sunlit central courtyard
        ArrowWorkerActor(ArrowWorkerRole.ARROW_PORTER, 0f, 0f, 0f, 0.56f, 0.42f, 0.24f, 0.0f, 0),
        ArrowWorkerActor(ArrowWorkerRole.ARROW_PORTER, 0f, 0f, 0f, 0.28f, 0.52f, 0.46f, 2.5f, 1)
    )
}
