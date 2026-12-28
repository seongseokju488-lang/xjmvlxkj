package com.example.anno3d

import kotlin.math.PI

data class PikeWorkerUnitMesh(
    val bodyVerts: FloatArray,
    val coatVerts: FloatArray,
    val propVerts: FloatArray
)

enum class PikeWorkerRole { POLEARM_SMITH, SHAFT_TURNER, PIKE_PORTER }

data class PikeWorkerActor(
    val role: PikeWorkerRole,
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
 * Ultra-Precision Anno 1800 Royal Pike & Halberd Workshop ("아노 장창 제작소").
 *
 * Sited on the North Arsenal Boulevard at (PIKE_WORKSHOP_X = -98, PIKE_WORKSHOP_Z = -196),
 * directly west of the Arrow Workshop (-42, -196) and north of the Mushroom Farm / Siege Quarter,
 * strictly outside the locked ±72 x ±62 village and well inside the Royal Citadel Wall:
 *  - Terrain-conforming cobblestone guild yard & ashlar stone haulage lanes with dwarf walls,
 *    wrought-iron railings, and East/South arched guild gates crowned by gilded crossed pikes
 *  - NW Sector: 2-story ashlar & half-timbered Royal Polearm Guild Hall with realistic 6-pane
 *    casement windows (ZERO SMELTER_MOLTEN!), navy-gold pikeman banners, brick forge chimney,
 *    and gabled hoist dormer lifting a lashed bundle of seasoned ash pike shafts
 *  - SW Sector: Open-air Ash-Shaft Turning & Spearhead Forge Pavilion with brick spearhead hearth,
 *    twin horned anvils, live water quenching trough, shaft-planing benches, and spearhead bins
 *  - NE Sector: Royal Pike & Halberd Display Arsenal Pavilion with 4 tiered racks bristling with
 *    28 gleaming steel-tipped long pikes, winged boar spears, and golden-tasseled royal halberds
 *  - SE Sector: Heavy 4-wheeled spoked European Pike Supply Wagon loaded with horizontal pike
 *    bundles, spearhead crates & curing ash-wood trestles + 4 living alpha-cutout oak trees
 */
object WorldPikeWorkshopBuilder {

    fun buildPikeWorkshop(): WorldArsenalMeshData {
        val m = ArsenalMeshBuilder(WorldGeography.PIKE_WORKSHOP_X, WorldGeography.PIKE_WORKSHOP_Z)
        buildCourtyardAndPerimeter(m)
        buildPolearmGuildHall(m)
        buildShaftAndSpearheadForge(m)
        buildPikeDisplayPavilion(m)
        buildLoadingYardAndTrees(m)
        return m.build()
    }

    private fun buildCourtyardAndPerimeter(m: ArsenalMeshBuilder) {
        // Terrain-conforming dressed cobblestone yard, parade mosaic gallery apron & flagged haulage lanes
        m.addTerrainPavingQuad(MatId.STONE_LIGHT, -20.4f, -16.4f, 20.4f, 16.4f, 0.055f, 0.25f, 0.89f, 0.87f, 0.84f, CustomWorldMat.MARKET_COBBLESTONE, subX = 8, subZ = 7)
        m.addTerrainPavingQuad(MatId.STONE_LIGHT, 2.2f, -13.6f, 17.6f, -1.6f, 0.095f, 0.20f, 0.96f, 0.94f, 0.90f, CustomWorldMat.RALLY_PARADE_MOSAIC, subX = 4, subZ = 4)
        m.addTerrainPavingQuad(MatId.STONE_LIGHT, -2.6f, -2.5f, 20.5f, 2.5f, 0.085f, 0.28f, 0.92f, 0.90f, 0.86f, CustomWorldMat.FORTRESS_ASHLAR, subX = 5, subZ = 2)
        m.addTerrainPavingQuad(MatId.STONE_LIGHT, -2.6f, -2.5f, 2.6f, 16.4f, 0.085f, 0.28f, 0.92f, 0.90f, 0.86f, CustomWorldMat.FORTRESS_ASHLAR, subX = 2, subZ = 5)

        // Central octagonal guild plaza medallion
        val cy0 = m.gy(0f, 0f)
        m.addCylinder(MatId.STONE_LIGHT, 0f, cy0 + 0.05f, 0f, 2.45f, 2.38f, 0.09f, 8, 0.88f, 0.86f, 0.82f, CustomWorldMat.PALACE_LIMESTONE)
        m.addCylinder(MatId.CANVAS_COLOR, 0f, cy0 + 0.13f, 0f, 0.65f, 0.58f, 0.05f, 8, 0.16f, 0.34f, 0.64f, CustomWorldMat.RALLY_VELVET_DAMASK)

        fun addWallSegZ(x0: Float, x1: Float, lz: Float) {
            val len = x1 - x0
            if (len < 0.8f) return
            val cx = (x0 + x1) * 0.5f
            val y = m.gy(cx, lz)
            m.addBox(MatId.STONE_LIGHT, cx, y - 0.12f, lz, len, 1.02f, 0.52f, 0.88f, 0.86f, 0.83f, 0.45f, CustomWorldMat.FORTRESS_ASHLAR)
            m.addBox(MatId.STONE_LIGHT, cx, y + 0.90f, lz, len + 0.08f, 0.14f, 0.62f, 0.95f, 0.93f, 0.89f, 0.50f, CustomWorldMat.PALACE_LIMESTONE)
            m.addBox(MatId.CANVAS_COLOR, cx, y + 1.58f, lz, len, 0.055f, 0.055f, 0.24f, 0.26f, 0.30f, 0.8f, CustomWorldMat.SMELTER_IRON)
            val pickets = (len / 0.95f).toInt().coerceAtLeast(2)
            for (i in 1 until pickets) {
                val px = x0 + len * (i.toFloat() / pickets)
                val py = m.gy(px, lz)
                m.addCylinder(MatId.CANVAS_COLOR, px, py + 1.02f, lz, 0.020f, 0.016f, 0.70f, 4, 0.24f, 0.26f, 0.30f, CustomWorldMat.SMELTER_IRON)
            }
        }

        fun addWallSegX(lx: Float, z0: Float, z1: Float) {
            val len = z1 - z0
            if (len < 0.8f) return
            val cz = (z0 + z1) * 0.5f
            val y = m.gy(lx, cz)
            m.addBox(MatId.STONE_LIGHT, lx, y - 0.12f, cz, 0.52f, 1.02f, len, 0.88f, 0.86f, 0.83f, 0.45f, CustomWorldMat.FORTRESS_ASHLAR)
            m.addBox(MatId.STONE_LIGHT, lx, y + 0.90f, cz, 0.62f, 0.14f, len + 0.08f, 0.95f, 0.93f, 0.89f, 0.50f, CustomWorldMat.PALACE_LIMESTONE)
            m.addBox(MatId.CANVAS_COLOR, lx, y + 1.58f, cz, 0.055f, 0.055f, len, 0.24f, 0.26f, 0.30f, 0.8f, CustomWorldMat.SMELTER_IRON)
            val pickets = (len / 0.95f).toInt().coerceAtLeast(2)
            for (i in 1 until pickets) {
                val pz = z0 + len * (i.toFloat() / pickets)
                val py = m.gy(lx, pz)
                m.addCylinder(MatId.CANVAS_COLOR, lx, py + 1.02f, pz, 0.020f, 0.016f, 0.70f, 4, 0.24f, 0.26f, 0.30f, CustomWorldMat.SMELTER_IRON)
            }
        }

        // North & West continuous perimeter walls; South & East grand Arsenal Gate openings
        addWallSegZ(-20.4f, 20.4f, -16.4f)
        addWallSegX(-20.4f, -16.4f, 16.4f)
        addWallSegZ(-20.4f, -2.9f, 16.4f); addWallSegZ(2.9f, 20.4f, 16.4f)
        addWallSegX(20.4f, -16.4f, -2.9f); addWallSegX(20.4f, 2.9f, 16.4f)

        // Corner piers with warm wrought-iron frosted-glass lanterns
        for (px in floatArrayOf(-20.4f, 20.4f)) {
            for (pz in floatArrayOf(-16.4f, 16.4f)) {
                val y = m.gy(px, pz)
                m.addBox(MatId.STONE_LIGHT, px, y - 0.12f, pz, 1.04f, 2.12f, 1.04f, 0.90f, 0.88f, 0.85f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
                m.addTaperedBox(MatId.STONE_LIGHT, px, y + 2.00f, pz, 1.16f, 1.16f, 0.86f, 0.86f, 0.24f, 0.96f, 0.94f, 0.90f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
                m.addWroughtIronLantern(px, y + 2.26f, pz, scale = 0.88f, warmTint = true)
            }
        }

        // East Main Royal Pike Guild Gatehouse Arch (faces Arrow Workshop along North Arsenal Blvd)
        val gyE = m.gy(20.4f, 0f)
        for (side in floatArrayOf(-2.90f, 2.90f)) {
            val py = m.gy(20.4f, side)
            m.addBox(MatId.STONE_LIGHT, 20.4f, py - 0.14f, side, 1.16f, 3.60f, 1.16f, 0.90f, 0.88f, 0.84f, 0.45f, CustomWorldMat.FORTRESS_ASHLAR)
            m.addBox(MatId.STONE_LIGHT, 20.4f, py + 3.46f, side, 1.32f, 0.22f, 1.32f, 0.96f, 0.94f, 0.90f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            // Sculpted steel spearhead finial atop each gate pier
            m.addCylinder(MatId.CANVAS_COLOR, 20.4f, py + 3.68f, side, 0.13f, 0.08f, 0.24f, 8, 0.94f, 0.78f, 0.30f, CustomWorldMat.PALACE_GOLD)
            m.addCone(MatId.CANVAS_COLOR, 20.4f, py + 3.92f, side, 0.13f, 0.48f, 6, 0.86f, 0.90f, 0.96f, CustomWorldMat.SMELTER_IRON)
            m.addWroughtIronLantern(20.92f, py + 2.65f, side, scale = 0.84f, warmTint = true)
        }
        m.addBeam(MatId.CANVAS_COLOR, 20.4f, gyE + 3.56f, -2.6f, 20.4f, gyE + 4.52f, 0f, 0.068f, 0.068f, 6, 0.24f, 0.26f, 0.30f, CustomWorldMat.SMELTER_IRON)
        m.addBeam(MatId.CANVAS_COLOR, 20.4f, gyE + 4.52f, 0f, 20.4f, gyE + 3.56f, 2.6f, 0.068f, 0.068f, 6, 0.24f, 0.26f, 0.30f, CustomWorldMat.SMELTER_IRON)
        // Gilded crossed pikes + royal navy guild shield crest!
        m.addBeam(MatId.CANVAS_COLOR, 20.45f, gyE + 3.72f, -1.25f, 20.45f, gyE + 5.10f, 1.25f, 0.040f, 0.034f, 6, 0.94f, 0.78f, 0.30f, CustomWorldMat.PALACE_GOLD)
        m.addBeam(MatId.CANVAS_COLOR, 20.45f, gyE + 3.72f, 1.25f, 20.45f, gyE + 5.10f, -1.25f, 0.040f, 0.034f, 6, 0.94f, 0.78f, 0.30f, CustomWorldMat.PALACE_GOLD)
        m.addHeraldicShield(20.48f, gyE + 3.78f, 0f, yawRad = (PI * 0.5).toFloat(), fr = 0.16f, fg = 0.34f, fb = 0.66f)

        // South Arsenal Gatehouse Arch (connects down to Mushroom Farm & West Spine)
        val gyS = m.gy(0f, 16.4f)
        for (side in floatArrayOf(-2.90f, 2.90f)) {
            val py = m.gy(side, 16.4f)
            m.addBox(MatId.STONE_LIGHT, side, py - 0.14f, 16.4f, 1.12f, 3.35f, 1.12f, 0.90f, 0.88f, 0.84f, 0.45f, CustomWorldMat.FORTRESS_ASHLAR)
            m.addBox(MatId.STONE_LIGHT, side, py + 3.21f, 16.4f, 1.26f, 0.20f, 1.26f, 0.96f, 0.94f, 0.90f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            m.addWroughtIronLantern(side, py + 3.44f, 16.4f, scale = 0.88f, warmTint = true)
        }
        m.addBeam(MatId.CANVAS_COLOR, -2.5f, gyS + 3.30f, 16.4f, 0f, gyS + 4.18f, 16.4f, 0.062f, 0.062f, 5, 0.24f, 0.26f, 0.30f, CustomWorldMat.SMELTER_IRON)
        m.addBeam(MatId.CANVAS_COLOR, 0f, gyS + 4.18f, 16.4f, 2.5f, gyS + 3.30f, 16.4f, 0.062f, 0.062f, 5, 0.24f, 0.26f, 0.30f, CustomWorldMat.SMELTER_IRON)
        m.addBeam(MatId.CANVAS_COLOR, -1.10f, gyS + 3.45f, 16.46f, 1.10f, gyS + 4.78f, 16.46f, 0.036f, 0.032f, 5, 0.94f, 0.78f, 0.30f, CustomWorldMat.PALACE_GOLD)
        m.addBeam(MatId.CANVAS_COLOR, 1.10f, gyS + 3.45f, 16.46f, -1.10f, gyS + 4.78f, 16.46f, 0.036f, 0.032f, 5, 0.94f, 0.78f, 0.30f, CustomWorldMat.PALACE_GOLD)
        m.addHeraldicShield(0f, gyS + 3.42f, 16.48f, yawRad = 0f, fr = 0.16f, fg = 0.34f, fb = 0.66f)
    }

    private fun buildPolearmGuildHall(m: ArsenalMeshBuilder) {
        val bx = -10.8f; val bz = -8.2f
        val hw = 6.8f; val hd = 4.6f
        val by = m.gy(bx, bz)
        val gH = 3.55f; val uH = 3.15f
        val roofY = by + gH + uH

        // Rusticated fortress plinth + dressed ashlar ground story + corner limestone quoins
        m.addTaperedBox(MatId.STONE_LIGHT, bx, by - 0.30f, bz, hw * 2f + 0.62f, hd * 2f + 0.62f, hw * 2f + 0.24f, hd * 2f + 0.24f, 0.70f, 0.84f, 0.82f, 0.79f, 0.45f, CustomWorldMat.FORTRESS_PLINTH)
        m.addBox(MatId.STONE_LIGHT, bx, by + 0.40f, bz, hw * 2f, gH - 0.40f, hd * 2f, 0.88f, 0.86f, 0.83f, 0.38f, CustomWorldMat.FORTRESS_ASHLAR)
        for (sx in floatArrayOf(-1f, 1f)) {
            for (sz in floatArrayOf(-1f, 1f)) {
                m.addBox(MatId.STONE_LIGHT, bx + sx * (hw - 0.15f), by + 0.40f, bz + sz * (hd - 0.15f), 0.56f, gH - 0.40f, 0.56f, 0.96f, 0.94f, 0.90f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            }
        }

        // Jettied half-timbered upper story (WALL_CREAM + dark oak vertical posts & diagonal braces)
        val uHW = hw + 0.24f; val uHD = hd + 0.24f
        m.addBox(MatId.TIMBER_DARK, bx, by + gH - 0.12f, bz, uHW * 2f + 0.14f, 0.24f, uHD * 2f + 0.14f, 0.38f, 0.26f, 0.17f, 0.6f)
        m.addBox(MatId.WALL_CREAM, bx, by + gH + 0.12f, bz, uHW * 2f, uH - 0.12f, uHD * 2f, 0.95f, 0.91f, 0.83f, 0.42f)
        for (ix in -3..3) {
            val px = bx + ix * (uHW * 2f / 6f)
            m.addBox(MatId.TIMBER_DARK, px, by + gH + 0.12f, bz + uHD + 0.03f, 0.22f, uH - 0.12f, 0.10f, 0.38f, 0.26f, 0.17f, 0.7f)
            m.addBox(MatId.TIMBER_DARK, px, by + gH + 0.12f, bz - uHD - 0.03f, 0.22f, uH - 0.12f, 0.10f, 0.38f, 0.26f, 0.17f, 0.7f)
        }
        for (sz in floatArrayOf(-1f, 1f)) {
            val wz = bz + sz * (uHD + 0.05f)
            m.addBeam(MatId.TIMBER_DARK, bx - uHW, by + gH + 0.16f, wz, bx - uHW + 2.2f, roofY - 0.12f, wz, 0.08f, 0.08f, 4, 0.38f, 0.26f, 0.17f)
            m.addBeam(MatId.TIMBER_DARK, bx + uHW, by + gH + 0.16f, wz, bx + uHW - 2.2f, roofY - 0.12f, wz, 0.08f, 0.08f, 4, 0.38f, 0.26f, 0.17f)
        }

        // Oak Double Guild Doors facing South Courtyard + Royal Navy-Gold Pikeman Banners & Shield
        val doorZ = bz + hd + 0.06f
        m.addBox(MatId.STONE_LIGHT, bx, by + 0.40f, doorZ + 0.08f, 3.05f, 2.75f, 0.34f, 0.95f, 0.93f, 0.88f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.TIMBER_DARK, bx, by + 0.40f, doorZ + 0.10f, 2.46f, 2.48f, 0.24f, 0.40f, 0.26f, 0.16f, 0.6f)
        m.addHeraldicShield(bx, by + 3.22f, doorZ + 0.28f, yawRad = 0f, fr = 0.16f, fg = 0.34f, fb = 0.66f)
        for (side in floatArrayOf(-1f, 1f)) {
            val bnrX = bx + side * 2.15f
            m.addBeam(MatId.TIMBER_DARK, bnrX - 0.42f, by + 6.08f, doorZ + 0.34f, bnrX + 0.42f, by + 6.08f, doorZ + 0.34f, 0.036f, 0.036f, 5, 0.44f, 0.29f, 0.18f, capEnds = true)
            m.addBox(MatId.CANVAS_COLOR, bnrX, by + 4.18f, doorZ + 0.34f, 0.76f, 1.88f, 0.06f, 0.16f, 0.32f, 0.64f, 0.8f, CustomWorldMat.RALLY_VELVET_DAMASK)
            m.addBox(MatId.CANVAS_COLOR, bnrX, by + 4.24f, doorZ + 0.38f, 0.14f, 1.72f, 0.04f, 0.94f, 0.78f, 0.30f, 0.85f, CustomWorldMat.PALACE_GOLD)
            m.addWroughtIronLantern(bx + side * 1.92f, by + 2.52f, doorZ + 0.32f, scale = 0.72f, warmTint = true)
        }

        // Photorealistic 6-Pane European Casement Windows (ALL facades — ZERO SMELTER_MOLTEN!)
        for (wx in floatArrayOf(bx - 4.3f, bx + 4.3f)) {
            m.addCasementWindowZ(wx, by + 2.02f, bz + hd, 1.32f, 1.44f, facingSouth = true, ironGrille = true, withShutters = false)
            m.addCasementWindowZ(wx, by + gH + 1.65f, bz + uHD, 1.28f, 1.40f, facingSouth = true, ironGrille = false, withShutters = true)
            m.addCasementWindowZ(wx, by + gH + 1.65f, bz - uHD, 1.28f, 1.40f, facingSouth = false, ironGrille = false, withShutters = true)
        }
        m.addCasementWindowZ(bx, by + gH + 1.65f, bz + uHD, 1.40f, 1.44f, facingSouth = true, ironGrille = false, withShutters = false, withFlowerBox = true)
        for (wz in floatArrayOf(bz - 1.8f, bz + 1.8f)) {
            m.addCasementWindowX(bx + hw, by + 2.02f, wz, 1.24f, 1.38f, facingEast = true, ironGrille = true)
            m.addCasementWindowX(bx + uHW, by + gH + 1.65f, wz, 1.20f, 1.34f, facingEast = true, ironGrille = false)
            m.addCasementWindowX(bx - uHW, by + gH + 1.65f, wz, 1.20f, 1.34f, facingEast = false, ironGrille = false)
        }

        // Steep Navy-Slate Mansard Gable Roof + Gilded Ridge Finials
        val rHW = uHW + 0.65f; val rHD = uHD + 0.62f; val topY = roofY + 3.70f
        m.addQuad(MatId.ROOF_SLATE, bx - rHW, roofY, bz + rHD, bx + rHW, roofY, bz + rHD, bx + rHW, topY, bz, bx - rHW, topY, bz, 0f, 0f, 6.0f, 3.0f, 0.72f, 0.80f, 0.94f, CustomWorldMat.PALACE_MANSARD)
        m.addQuad(MatId.ROOF_SLATE, bx + rHW, roofY, bz - rHD, bx - rHW, roofY, bz - rHD, bx - rHW, topY, bz, bx + rHW, topY, bz, 0f, 0f, 6.0f, 3.0f, 0.64f, 0.72f, 0.86f, CustomWorldMat.PALACE_MANSARD)
        for (side in floatArrayOf(-1f, 1f)) {
            val gx = bx + side * uHW
            m.addQuad(MatId.WALL_CREAM, gx, roofY, bz - uHD, gx, roofY, bz + uHD, gx, topY, bz, gx, topY, bz, 0f, 0f, 2f, 2f, 0.92f, 0.88f, 0.80f)
            m.addBeam(MatId.TIMBER_DARK, gx + side * 0.08f, roofY, bz - rHD, gx + side * 0.08f, topY + 0.08f, bz, 0.14f, 0.14f, 5, 0.36f, 0.24f, 0.16f)
            m.addBeam(MatId.TIMBER_DARK, gx + side * 0.08f, roofY, bz + rHD, gx + side * 0.08f, topY + 0.08f, bz, 0.14f, 0.14f, 5, 0.36f, 0.24f, 0.16f)
            m.addCone(MatId.CANVAS_COLOR, gx, topY + 0.05f, bz, 0.12f, 1.05f, 6, 0.96f, 0.80f, 0.28f, CustomWorldMat.PALACE_GOLD)
        }
        m.addBeam(MatId.CANVAS_COLOR, bx - rHW, topY + 0.06f, bz, bx + rHW, topY + 0.06f, bz, 0.12f, 0.12f, 6, 0.94f, 0.78f, 0.30f, CustomWorldMat.PALACE_GOLD, capEnds = true)

        // Gabled Hoist Dormer with timber crane beam lifting a lashed horizontal bundle of ash pike shafts!
        val dmZ = bz + uHD * 0.55f
        m.addBox(MatId.WALL_CREAM, bx, roofY + 0.28f, dmZ, 2.38f, 1.92f, 2.30f, 0.94f, 0.90f, 0.82f, 0.5f)
        m.addQuad(MatId.ROOF_SLATE, bx - 1.46f, roofY + 2.15f, dmZ - 1.22f, bx - 1.46f, roofY + 2.15f, dmZ + 1.44f, bx, roofY + 3.12f, dmZ + 1.44f, bx, roofY + 3.12f, dmZ - 1.22f, 0f, 0f, 1.6f, 1.2f, 0.70f, 0.78f, 0.92f, CustomWorldMat.PALACE_MANSARD)
        m.addQuad(MatId.ROOF_SLATE, bx + 1.46f, roofY + 2.15f, dmZ + 1.44f, bx + 1.46f, roofY + 2.15f, dmZ - 1.22f, bx, roofY + 3.12f, dmZ - 1.22f, bx, roofY + 3.12f, dmZ + 1.44f, 0f, 0f, 1.6f, 1.2f, 0.76f, 0.84f, 0.96f, CustomWorldMat.PALACE_MANSARD)
        m.addBeam(MatId.TIMBER_DARK, bx, roofY + 2.52f, dmZ + 0.4f, bx, roofY + 2.52f, dmZ + 2.48f, 0.10f, 0.08f, 5, 0.40f, 0.28f, 0.18f, capEnds = true)
        m.addBeam(MatId.CANVAS_COLOR, bx, roofY + 2.45f, dmZ + 2.25f, bx, roofY + 0.42f, dmZ + 2.25f, 0.020f, 0.020f, 4, 0.78f, 0.68f, 0.46f)
        for (k in -2..2) {
            val dy = (k % 2) * 0.06f; val dz = k * 0.05f
            m.addBeam(MatId.TIMBER_BARN, bx - 2.15f, roofY + 0.42f + dy, dmZ + 2.25f + dz, bx + 2.15f, roofY + 0.42f + dy, dmZ + 2.25f + dz, 0.036f, 0.036f, 5, 0.84f, 0.70f, 0.46f, capEnds = true)
        }

        // Tall Iron-Banded Brick Forge Chimney on West Wall
        val cx = bx - hw - 0.52f; val cz = bz - 1.2f
        val cy = m.gy(cx, cz)
        m.addTaperedBox(MatId.CHIMNEY_BRICK, cx, cy - 0.15f, cz, 2.25f, 2.25f, 1.65f, 1.65f, 4.3f, 0.92f, 0.86f, 0.82f, 0.45f, CustomWorldMat.SMELTER_BRICK)
        m.addTaperedBox(MatId.CHIMNEY_BRICK, cx, cy + 4.15f, cz, 1.58f, 1.58f, 1.15f, 1.15f, 7.3f, 0.90f, 0.84f, 0.80f, 0.45f, CustomWorldMat.SMELTER_BRICK)
        for (bandY in floatArrayOf(5.8f, 8.2f, 10.4f)) {
            val bw = 1.56f - (bandY - 4.2f) * 0.055f
            m.addBox(MatId.CANVAS_COLOR, cx, cy + bandY, cz, bw, 0.18f, bw, 0.24f, 0.26f, 0.30f, 0.8f, CustomWorldMat.SMELTER_IRON)
        }
        m.addBox(MatId.STONE_LIGHT, cx, cy + 11.45f, cz, 1.48f, 0.28f, 1.48f, 0.94f, 0.92f, 0.88f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)

        m.addShadowQuad(bx, bz, hw + 1.5f, hd + 1.5f, 0.54f)
    }

    private fun buildShaftAndSpearheadForge(m: ArsenalMeshBuilder) {
        val fx = -10.8f; val fz = 8.6f
        val hw = 6.8f; val hd = 4.6f
        val fy = m.gy(fx, fz)
        val postH = 3.70f

        // Raised cobbled forge pad + 8 oak pavilion posts + warm terracotta gable roof
        m.addBox(MatId.STONE_LIGHT, fx, fy - 0.14f, fz, hw * 2f + 0.4f, 0.36f, hd * 2f + 0.4f, 0.86f, 0.84f, 0.80f, 0.45f, CustomWorldMat.FORTRESS_ASHLAR)
        for (px in floatArrayOf(fx - hw + 0.3f, fx - 2.2f, fx + 2.2f, fx + hw - 0.3f)) {
            for (pz in floatArrayOf(fz - hd + 0.3f, fz + hd - 0.3f)) {
                m.addBox(MatId.STONE_LIGHT, px, fy + 0.22f, pz, 0.52f, 0.42f, 0.52f, 0.92f, 0.90f, 0.86f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
                m.addBox(MatId.TIMBER_DARK, px, fy + 0.64f, pz, 0.32f, postH - 0.42f, 0.32f, 0.38f, 0.25f, 0.15f, 0.65f)
            }
        }
        val rY = fy + postH + 0.22f
        val topY = rY + 2.75f
        m.addQuad(MatId.ROOF_TERRACOTTA, fx - hw - 0.65f, rY, fz + hd + 0.65f, fx + hw + 0.65f, rY, fz + hd + 0.65f, fx + hw + 0.65f, topY, fz, fx - hw - 0.65f, topY, fz, 0f, 0f, 5.5f, 2.5f, 0.94f, 0.54f, 0.34f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE)
        m.addQuad(MatId.ROOF_TERRACOTTA, fx + hw + 0.65f, rY, fz - hd - 0.65f, fx - hw - 0.65f, rY, fz - hd - 0.65f, fx - hw - 0.65f, topY, fz, fx + hw + 0.65f, topY, fz, 0f, 0f, 5.5f, 2.5f, 0.84f, 0.48f, 0.30f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE)
        m.addShadowQuad(fx, fz, hw + 1.2f, hd + 1.2f, 0.48f)

        // Brick Spearhead Forging Hearth (West end — molten coal bed strictly inside recessed hearth!)
        val hrX = fx - 4.7f; val hrZ = fz + 0.4f
        m.addBox(MatId.CHIMNEY_BRICK, hrX, fy + 0.22f, hrZ, 2.65f, 1.12f, 2.45f, 0.92f, 0.85f, 0.80f, 0.55f, CustomWorldMat.SMELTER_BRICK)
        m.addBox(MatId.CANVAS_COLOR, hrX + 0.15f, fy + 1.30f, hrZ, 1.45f, 0.14f, 1.35f, 1.0f, 0.58f, 0.16f, 0.9f, CustomWorldMat.SMELTER_MOLTEN)
        m.addTaperedBox(MatId.CHIMNEY_BRICK, hrX - 0.18f, fy + 2.32f, hrZ, 2.35f, 2.15f, 1.15f, 1.15f, 1.85f, 0.90f, 0.84f, 0.80f, 0.55f, CustomWorldMat.SMELTER_BRICK)
        m.addBox(MatId.CHIMNEY_BRICK, hrX - 0.18f, fy + 4.16f, hrZ, 1.12f, 4.10f, 1.12f, 0.90f, 0.84f, 0.80f, 0.55f, CustomWorldMat.SMELTER_BRICK)
        m.addBox(MatId.STONE_LIGHT, hrX - 0.18f, fy + 8.24f, hrZ, 1.34f, 0.24f, 1.34f, 0.94f, 0.92f, 0.88f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)

        // Twin horned spearhead-forging anvils
        m.addHornedAnvilOnStump(fx - 1.8f, fy + 0.22f, fz - 1.1f, glowingWorkpiece = true)
        m.addHornedAnvilOnStump(fx - 1.8f, fy + 0.22f, fz + 2.0f, glowingWorkpiece = false)

        // Stone Quenching Water Trough (live animated water quad!)
        val qx = fx + 0.5f; val qz = fz + 2.3f
        m.addBox(MatId.STONE_LIGHT, qx, fy + 0.22f, qz, 2.10f, 0.82f, 1.25f, 0.86f, 0.84f, 0.80f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
        m.addWaterQuad(qx, fy + 0.98f, qz, 0.84f, 0.42f)

        // Two Long Ash-Wood Pike Shaft Turning & Shaving Workbenches (East side of pavilion)
        for (rowIdx in 0..1) {
            val bz = fz - 1.9f + rowIdx * 2.5f
            val bx = fx + 3.1f
            m.addBox(MatId.TIMBER_BARN, bx, fy + 1.02f, bz, 4.85f, 0.14f, 1.08f, 0.64f, 0.45f, 0.26f, 0.65f)
            for (lx in floatArrayOf(bx - 2.1f, bx, bx + 2.1f)) {
                for (lz in floatArrayOf(bz - 0.42f, bz + 0.42f)) {
                    m.addBox(MatId.TIMBER_DARK, lx, fy + 0.22f, lz, 0.14f, 0.80f, 0.14f, 0.42f, 0.28f, 0.17f, 0.65f)
                }
            }
            // 5 freshly turned pale ash-wood pike shafts lined neatly along each bench + gleaming steel spearheads!
            for (p in 0 until 5) {
                val pz = bz - 0.34f + p * 0.17f
                m.addBeam(MatId.TIMBER_BARN, bx - 2.35f, fy + 1.22f, pz, bx + 2.35f, fy + 1.22f, pz, 0.032f, 0.028f, 5, 0.85f, 0.72f, 0.48f, capEnds = true)
                if (rowIdx == 0) {
                    m.addBeam(MatId.CANVAS_COLOR, bx + 2.32f, fy + 1.22f, pz, bx + 2.86f, fy + 1.22f, pz, 0.056f, 0.008f, 5, 0.86f, 0.90f, 0.95f, CustomWorldMat.SMELTER_IRON, capEnds = true)
                }
            }
        }
        // Iron-bound oak crate brimming with forged steel spearheads
        m.addBox(MatId.TIMBER_BARN, fx + 4.4f, fy + 0.22f, fz + 2.4f, 1.35f, 0.78f, 1.05f, 0.56f, 0.38f, 0.22f, 0.65f)
        for (i in 0 until 7) {
            val sx = fx + 3.92f + i * 0.16f
            m.addBeam(MatId.CANVAS_COLOR, sx, fy + 0.84f, fz + 2.25f, sx + 0.06f, fy + 1.46f, fz + 2.55f, 0.052f, 0.010f, 5, 0.86f, 0.90f, 0.95f, CustomWorldMat.SMELTER_IRON, capEnds = true)
        }
    }

    /** Ultra-detailed vertical 3D Pike or Royal Halberd with ash shaft, steel spearhead, halberd blade & silk tassel! */
    private fun addVerticalPikeOrHalberd(
        m: ArsenalMeshBuilder,
        x: Float, y0: Float, z: Float,
        height: Float, leanX: Float, leanZ: Float,
        isHalberd: Boolean,
        tasselRed: Boolean
    ) {
        val topX = x + leanX; val topY = y0 + height; val topZ = z + leanZ
        m.addBeam(MatId.CANVAS_COLOR, x, y0, z, x + leanX * 0.08f, y0 + 0.28f, z + leanZ * 0.08f, 0.036f, 0.032f, 5, 0.42f, 0.46f, 0.52f, CustomWorldMat.SMELTER_IRON)
        m.addBeam(MatId.TIMBER_BARN, x + leanX * 0.08f, y0 + 0.26f, z + leanZ * 0.08f, topX, topY, topZ, 0.030f, 0.026f, 5, 0.84f, 0.70f, 0.46f)
        m.addCylinder(MatId.CANVAS_COLOR, topX, topY - 0.08f, topZ, 0.048f, 0.048f, 0.08f, 6, 0.95f, 0.80f, 0.30f, CustomWorldMat.PALACE_GOLD)
        val tr = if (tasselRed) 0.88f else 0.18f
        val tg = if (tasselRed) 0.18f else 0.36f
        val tb = if (tasselRed) 0.18f else 0.72f
        m.addBeam(MatId.CANVAS_COLOR, topX, topY - 0.08f, topZ, topX + 0.08f, topY - 0.40f, topZ + 0.05f, 0.034f, 0.058f, 5, tr, tg, tb, CustomWorldMat.RALLY_VELVET_DAMASK)
        val tipH = if (isHalberd) 0.72f else 0.82f
        m.addBeam(MatId.CANVAS_COLOR, topX, topY, topZ, topX + leanX * 0.14f, topY + tipH, topZ + leanZ * 0.14f, 0.068f, 0.008f, 5, 0.88f, 0.92f, 0.97f, CustomWorldMat.SMELTER_IRON, capEnds = true)
        if (isHalberd) {
            m.addBox(MatId.CANVAS_COLOR, topX + 0.18f, topY - 0.02f, topZ, 0.30f, 0.44f, 0.045f, 0.86f, 0.90f, 0.95f, 0.85f, CustomWorldMat.SMELTER_IRON)
            m.addBeam(MatId.CANVAS_COLOR, topX - 0.02f, topY + 0.16f, topZ, topX - 0.28f, topY + 0.06f, topZ, 0.055f, 0.012f, 4, 0.84f, 0.88f, 0.94f, CustomWorldMat.SMELTER_IRON, capEnds = true)
        } else {
            m.addBeam(MatId.CANVAS_COLOR, topX - 0.16f, topY + 0.04f, topZ, topX + 0.16f, topY + 0.04f, topZ, 0.028f, 0.022f, 4, 0.84f, 0.88f, 0.94f, CustomWorldMat.SMELTER_IRON, capEnds = true)
        }
    }

    private fun buildPikeDisplayPavilion(m: ArsenalMeshBuilder) {
        val px = 10.6f; val pz = -8.2f
        val hw = 6.6f; val hd = 4.6f
        val py = m.gy(px, pz)
        val postH = 4.10f

        // Stepped stone showcase gallery platform + plastered rear wall with royal navy tapestry & shields
        m.addBox(MatId.STONE_LIGHT, px, py - 0.14f, pz, hw * 2f + 0.5f, 0.46f, hd * 2f + 0.5f, 0.90f, 0.88f, 0.84f, 0.45f, CustomWorldMat.FORTRESS_ASHLAR)
        m.addBox(MatId.WALL_CREAM, px, py + 0.32f, pz - hd + 0.25f, hw * 2f, postH, 0.42f, 0.94f, 0.90f, 0.82f, 0.5f)
        m.addBox(MatId.CANVAS_COLOR, px, py + 1.45f, pz - hd + 0.50f, 5.2f, 2.45f, 0.08f, 0.16f, 0.32f, 0.62f, 0.8f, CustomWorldMat.RALLY_VELVET_DAMASK)
        m.addBox(MatId.CANVAS_COLOR, px, py + 1.55f, pz - hd + 0.55f, 4.9f, 0.14f, 0.06f, 0.94f, 0.78f, 0.30f, 0.85f, CustomWorldMat.PALACE_GOLD)
        m.addBox(MatId.CANVAS_COLOR, px, py + 3.65f, pz - hd + 0.55f, 4.9f, 0.14f, 0.06f, 0.94f, 0.78f, 0.30f, 0.85f, CustomWorldMat.PALACE_GOLD)
        for (sx in floatArrayOf(px - 4.4f, px, px + 4.4f)) {
            m.addHeraldicShield(sx, py + 2.25f, pz - hd + 0.56f, 0f, 0.16f, 0.32f, 0.64f)
        }

        // Open colonnade oak posts & royal slate gable roof + navy/ivory scalloped canopy valance
        for (cx in floatArrayOf(px - hw + 0.3f, px - 2.2f, px + 2.2f, px + hw - 0.3f)) {
            m.addBox(MatId.TIMBER_DARK, cx, py + 0.32f, pz + hd - 0.3f, 0.32f, postH, 0.32f, 0.38f, 0.25f, 0.15f, 0.65f)
        }
        val rY = py + postH + 0.32f
        val topY = rY + 2.85f
        m.addQuad(MatId.ROOF_SLATE, px - hw - 0.65f, rY, pz + hd + 0.65f, px + hw + 0.65f, rY, pz + hd + 0.65f, px + hw + 0.65f, topY, pz, px - hw - 0.65f, topY, pz, 0f, 0f, 5.5f, 2.5f, 0.74f, 0.82f, 0.95f, CustomWorldMat.PALACE_MANSARD)
        m.addQuad(MatId.ROOF_SLATE, px + hw + 0.65f, rY, pz - hd - 0.65f, px - hw - 0.65f, rY, pz - hd - 0.65f, px - hw - 0.65f, topY, pz, px + hw + 0.65f, topY, pz, 0f, 0f, 5.5f, 2.5f, 0.66f, 0.74f, 0.88f, CustomWorldMat.PALACE_MANSARD)
        for (s in 0 until 10) {
            val sx = px - hw + 0.66f + s * 1.32f
            val isNavy = s % 2 == 0
            m.addBox(
                MatId.CANVAS_COLOR, sx, py + postH - 0.26f, pz + hd + 0.38f, 1.30f, 0.58f, 0.14f,
                if (isNavy) 0.16f else 0.96f, if (isNavy) 0.32f else 0.93f, if (isNavy) 0.62f else 0.86f, 0.75f
            )
        }
        for (lx in floatArrayOf(px - 3.2f, px + 3.2f)) {
            m.addWroughtIronLantern(lx, rY - 0.62f, pz + hd - 0.42f, scale = 0.74f, warmTint = true)
        }
        m.addShadowQuad(px, pz, hw + 1.2f, hd + 1.2f, 0.48f)

        // 4 Heavy Oak Vertical Polearm Racks bristling with 28 gleaming 3D Pikes & Royal Halberds!
        val rackX = floatArrayOf(px - 4.5f, px - 1.5f, px + 1.5f, px + 4.5f)
        for ((rIdx, rx) in rackX.withIndex()) {
            val rz = pz + 0.55f
            m.addBox(MatId.TIMBER_BARN, rx, py + 0.32f, rz, 2.35f, 0.18f, 0.68f, 0.54f, 0.37f, 0.22f, 0.65f)
            m.addBox(MatId.TIMBER_DARK, rx, py + 1.78f, rz, 2.35f, 0.14f, 0.22f, 0.40f, 0.26f, 0.15f, 0.65f)
            for (lx in floatArrayOf(rx - 1.08f, rx + 1.08f)) {
                m.addBox(MatId.TIMBER_DARK, lx, py + 0.48f, rz, 0.14f, 1.44f, 0.20f, 0.40f, 0.26f, 0.15f, 0.65f)
            }
            val isHalberdRack = rIdx == 1 || rIdx == 2
            for (k in 0 until 7) {
                val wx = rx - 0.90f + k * 0.30f
                val leanZ = if (k % 2 == 0) 0.08f else -0.08f
                val h = if (isHalberdRack) 2.75f else 3.20f
                addVerticalPikeOrHalberd(
                    m, wx, py + 0.48f, rz + leanZ * 0.4f,
                    height = h, leanX = (k - 3) * 0.015f, leanZ = leanZ,
                    isHalberd = isHalberdRack, tasselRed = (rIdx + k) % 2 == 0
                )
            }
        }
        // Two outdoor royal pike standard tripods flanking the gallery front!
        for (side in floatArrayOf(-1f, 1f)) {
            val tx = px + side * 5.6f; val tz = pz + hd + 1.10f
            val ty = m.gy(tx, tz)
            addVerticalPikeOrHalberd(m, tx - 0.38f, ty + 0.04f, tz, 3.65f, 0.35f, 0.04f, isHalberd = true, tasselRed = true)
            addVerticalPikeOrHalberd(m, tx + 0.38f, ty + 0.04f, tz, 3.65f, -0.35f, 0.04f, isHalberd = true, tasselRed = false)
            addVerticalPikeOrHalberd(m, tx, ty + 0.04f, tz - 0.35f, 3.85f, 0f, 0.32f, isHalberd = false, tasselRed = true)
        }
    }

    private fun buildLoadingYardAndTrees(m: ArsenalMeshBuilder) {
        // Heavy 4-Wheeled Spoked European Pike Munitions Wagon loaded with horizontal lashed pike bundles!
        val wx = 9.4f; val wz = 8.4f
        val wy = m.gy(wx, wz)
        val deckY = m.addEuropeanCargoWagonChassis(wx, wz, blanketR = 0.16f, blanketG = 0.32f, blanketB = 0.62f)
        for (row in 0..2) {
            for (col in 0..3) {
                val py = deckY + 0.18f + row * 0.14f
                val pz = wz - 0.42f + col * 0.28f
                m.addBeam(MatId.TIMBER_BARN, wx - 2.65f, py, pz, wx + 1.05f, py + 0.12f, pz, 0.034f, 0.030f, 5, 0.84f, 0.70f, 0.46f, capEnds = true)
                m.addBeam(MatId.CANVAS_COLOR, wx - 2.65f, py, pz, wx - 3.22f, py - 0.02f, pz, 0.056f, 0.008f, 5, 0.88f, 0.92f, 0.96f, CustomWorldMat.SMELTER_IRON, capEnds = true)
            }
        }
        // Iron-bound spearhead crates + linseed oil casks beside wagon
        m.addBox(MatId.TIMBER_BARN, wx - 3.4f, wy + 0.04f, wz + 2.8f, 1.55f, 0.92f, 1.10f, 0.56f, 0.38f, 0.22f, 0.65f)
        m.addBox(MatId.TIMBER_BARN, wx - 1.5f, wy + 0.04f, wz + 2.9f, 1.30f, 0.76f, 1.00f, 0.52f, 0.35f, 0.20f, 0.65f)
        for (bx in floatArrayOf(wx + 0.5f, wx + 1.35f)) {
            m.addCylinder(MatId.TIMBER_BARN, bx, wy + 0.04f, wz + 2.8f, 0.34f, 0.34f, 0.92f, 10, 0.54f, 0.36f, 0.21f)
            m.addCylinder(MatId.CANVAS_COLOR, bx, wy + 0.22f, wz + 2.8f, 0.355f, 0.355f, 0.06f, 10, 0.24f, 0.26f, 0.30f, CustomWorldMat.SMELTER_IRON, capTop = false)
            m.addCylinder(MatId.CANVAS_COLOR, bx, wy + 0.74f, wz + 2.8f, 0.355f, 0.355f, 0.06f, 10, 0.24f, 0.26f, 0.30f, CustomWorldMat.SMELTER_IRON, capTop = false)
        }

        // Seasoned Ash Timber Curing Trestle Rack (South-East yard)
        val rx = 14.8f; val rz = 12.2f
        val ry = m.gy(rx, rz)
        for (tx in floatArrayOf(rx - 1.5f, rx + 1.5f)) {
            m.addBeam(MatId.TIMBER_DARK, tx, ry + 0.04f, rz - 0.85f, tx, ry + 1.45f, rz, 0.07f, 0.06f, 5, 0.42f, 0.28f, 0.17f)
            m.addBeam(MatId.TIMBER_DARK, tx, ry + 0.04f, rz + 0.85f, tx, ry + 1.45f, rz, 0.07f, 0.06f, 5, 0.42f, 0.28f, 0.17f)
        }
        for (k in 0..5) {
            val ly = ry + 0.65f + (k / 3) * 0.22f
            val lz = rz - 0.35f + (k % 3) * 0.35f
            m.addBeam(MatId.TIMBER_BARN, rx - 2.2f, ly, lz, rx + 2.2f, ly, lz, 0.085f, 0.080f, 6, 0.78f, 0.62f, 0.40f, capEnds = true)
        }

        // 4 Living Alpha-Cutout Oak Trees (MatId.TREE_LEAVES + CustomWorldMat.NONE — ZERO clay spheres!)
        m.addLivingOakTree(-17.8f, -13.8f, scale = 0.94f, seed = 6101)
        m.addLivingOakTree(17.8f, -13.6f, scale = 0.92f, seed = 6102)
        m.addLivingOakTree(17.6f, 13.4f, scale = 0.98f, seed = 6103)
        m.addLivingOakTree(-17.8f, 13.8f, scale = 0.88f, seed = 6104)
    }

    /** 60fps Animated Master Polearm Craftsman (11-float WorkerVertBuf carrying a tall gleaming steel pike & mallet!). */
    fun buildPikeWorkerUnitMesh(): PikeWorkerUnitMesh {
        val body = WorldTextileCommon.WorkerVertBuf()
        val coat = WorldTextileCommon.WorkerVertBuf()
        val prop = WorldTextileCommon.WorkerVertBuf()

        // Boots, trousers, leather workshop apron & cap
        body.addBox(-0.11f, 0.00f, 0.02f, 0.14f, 0.24f, 0.23f, 0.24f, 0.18f, 0.14f)
        body.addBox(0.11f, 0.00f, 0.02f, 0.14f, 0.24f, 0.23f, 0.24f, 0.18f, 0.14f)
        body.addBox(-0.11f, 0.24f, 0.0f, 0.15f, 0.54f, 0.17f, 0.28f, 0.30f, 0.34f)
        body.addBox(0.11f, 0.24f, 0.0f, 0.15f, 0.54f, 0.17f, 0.28f, 0.30f, 0.34f)
        body.addBox(0.0f, 0.42f, 0.145f, 0.34f, 0.78f, 0.05f, 0.46f, 0.29f, 0.16f)
        body.addBox(0.0f, 0.74f, 0.0f, 0.44f, 0.09f, 0.30f, 0.28f, 0.18f, 0.12f)
        body.addBox(-0.24f, 0.88f, 0.14f, 0.10f, 0.10f, 0.26f, 0.90f, 0.72f, 0.58f)
        body.addBox(0.24f, 0.92f, 0.16f, 0.10f, 0.10f, 0.28f, 0.90f, 0.72f, 0.58f)
        body.addBox(0.0f, 1.38f, 0.0f, 0.13f, 0.09f, 0.13f, 0.90f, 0.72f, 0.58f)
        body.addBox(0.0f, 1.46f, 0.0f, 0.22f, 0.23f, 0.22f, 0.92f, 0.74f, 0.60f)
        body.addBox(0.0f, 1.66f, -0.01f, 0.26f, 0.10f, 0.26f, 0.16f, 0.30f, 0.54f)

        // Dynamically tinted craftsman guild tunic & rolled sleeves
        coat.addBox(0.0f, 0.80f, 0.0f, 0.42f, 0.58f, 0.28f, 1.0f, 1.0f, 1.0f)
        coat.addBox(-0.26f, 0.96f, 0.02f, 0.13f, 0.36f, 0.15f, 0.94f, 0.94f, 0.94f)
        coat.addBox(0.26f, 0.96f, 0.02f, 0.13f, 0.36f, 0.15f, 0.94f, 0.94f, 0.94f)

        // Right hand tall gleaming steel-headed pike + left hand wooden craftsman mallet!
        prop.addBox(0.28f, 0.08f, 0.20f, 0.055f, 2.38f, 0.055f, 0.84f, 0.70f, 0.46f)
        prop.addBox(0.28f, 2.42f, 0.20f, 0.11f, 0.52f, 0.055f, 0.88f, 0.92f, 0.97f)
        prop.addBox(0.28f, 2.34f, 0.20f, 0.12f, 0.12f, 0.10f, 0.94f, 0.78f, 0.30f)
        prop.addBox(-0.26f, 0.86f, 0.28f, 0.055f, 0.36f, 0.055f, 0.58f, 0.38f, 0.20f)
        prop.addBox(-0.26f, 1.20f, 0.30f, 0.16f, 0.11f, 0.11f, 0.38f, 0.42f, 0.48f)

        return PikeWorkerUnitMesh(body.toArray(), coat.toArray(), prop.toArray())
    }

    fun buildPikeWorkerActors(): List<PikeWorkerActor> = listOf(
        // 2 Polearm Smiths at the SW Spearhead Hearth & Horned Anvils
        PikeWorkerActor(PikeWorkerRole.POLEARM_SMITH, -12.6f, 7.6f, 1.55f, 0.22f, 0.40f, 0.68f, 0.3f, 0),
        PikeWorkerActor(PikeWorkerRole.POLEARM_SMITH, -12.6f, 10.6f, 1.45f, 0.78f, 0.74f, 0.64f, 1.7f, 0),
        // 2 Ash-Shaft Turners at the SW Planing & Fitting Workbenches
        PikeWorkerActor(PikeWorkerRole.SHAFT_TURNER, -7.8f, 5.8f, 3.14f, 0.28f, 0.48f, 0.72f, 1.0f, 0),
        PikeWorkerActor(PikeWorkerRole.SHAFT_TURNER, -7.6f, 10.2f, 0.05f, 0.62f, 0.48f, 0.32f, 2.9f, 0),
        // 2 Pike Inspectors at the NE Display Arsenal Racks & SE Supply Wagon
        PikeWorkerActor(PikeWorkerRole.SHAFT_TURNER, 9.2f, -4.6f, 3.14f, 0.20f, 0.36f, 0.64f, 4.1f, 0),
        PikeWorkerActor(PikeWorkerRole.SHAFT_TURNER, 12.2f, 6.2f, 1.60f, 0.76f, 0.26f, 0.24f, 5.0f, 0),
        // 2 Pike Porters patrolling between Forge, Guild Hall, Display Pavilion & Munitions Wagon
        PikeWorkerActor(PikeWorkerRole.PIKE_PORTER, 0f, 0f, 0f, 0.24f, 0.44f, 0.74f, 0.0f, 0),
        PikeWorkerActor(PikeWorkerRole.PIKE_PORTER, 0f, 0f, 0f, 0.46f, 0.34f, 0.28f, 2.5f, 1)
    )
}
