package com.example.anno3d

import kotlin.math.PI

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
 * Sited on the North Arsenal Terrace at (ARROW_WORKSHOP_X = -42, ARROW_WORKSHOP_Z = -196),
 * directly north of the Royal Armor Workshop and west of the North Royal Gatehouse Highway.
 */
object WorldArrowWorkshopBuilder {

    fun buildArrowWorkshop(): WorldArsenalMeshData {
        val m = ArsenalMeshBuilder(WorldGeography.ARROW_WORKSHOP_X, WorldGeography.ARROW_WORKSHOP_Z)
        buildCompoundAndGates(m)
        buildFletcherGuildHall(m)
        buildFletchingAndBodkinPavilion(m)
        buildYewSeasoningShedAndProvingRange(m)
        buildArrowMunitionsWagonAndYewGrove(m)
        return m.build()
    }

    private fun buildCompoundAndGates(m: ArsenalMeshBuilder) {
        // Dressed cobblestone central yard + warm Tuscan flagstone artisan pathways
        m.addTerrainPavingQuad(MatId.STONE_LIGHT, -20.4f, -16.4f, 20.4f, 16.4f, 0.055f, 0.25f, 0.90f, 0.88f, 0.84f, CustomWorldMat.MARKET_COBBLESTONE, subX = 8, subZ = 7)
        m.addTerrainPavingQuad(MatId.STONE_LIGHT, -2.5f, -12.0f, 2.5f, 16.4f, 0.085f, 0.28f, 0.96f, 0.93f, 0.86f, CustomWorldMat.VINEYARD_TUSCAN_STONE, subX = 2, subZ = 6)
        m.addTerrainPavingQuad(MatId.STONE_LIGHT, 2.2f, -2.5f, 20.5f, 2.5f, 0.085f, 0.28f, 0.96f, 0.93f, 0.86f, CustomWorldMat.VINEYARD_TUSCAN_STONE, subX = 5, subZ = 2)

        // Rustic Tuscan stone dwarf wall + terracotta coping + oak post-and-rail fencing
        fun addPerimeterZ(x0: Float, x1: Float, lz: Float) {
            val len = x1 - x0
            if (len < 0.8f) return
            val cx = (x0 + x1) * 0.5f
            val y = m.gy(cx, lz)
            m.addBox(MatId.STONE_LIGHT, cx, y - 0.12f, lz, len, 0.86f, 0.48f, 0.96f, 0.92f, 0.85f, 0.45f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
            m.addBox(MatId.ROOF_TERRACOTTA, cx, y + 0.74f, lz, len + 0.08f, 0.14f, 0.58f, 0.92f, 0.50f, 0.28f, 0.55f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE)
            m.addBox(MatId.TIMBER_BARN, cx, y + 1.38f, lz, len, 0.09f, 0.09f, 0.56f, 0.39f, 0.23f, 0.7f)
            val posts = (len / 2.2f).toInt().coerceAtLeast(2)
            for (i in 1 until posts) {
                val px = x0 + len * (i.toFloat() / posts)
                val py = m.gy(px, lz)
                m.addBox(MatId.TIMBER_DARK, px, py + 0.86f, lz, 0.16f, 0.68f, 0.16f, 0.42f, 0.28f, 0.17f, 0.7f)
            }
        }

        fun addPerimeterX(lx: Float, z0: Float, z1: Float) {
            val len = z1 - z0
            if (len < 0.8f) return
            val cz = (z0 + z1) * 0.5f
            val y = m.gy(lx, cz)
            m.addBox(MatId.STONE_LIGHT, lx, y - 0.12f, cz, 0.48f, 0.86f, len, 0.96f, 0.92f, 0.85f, 0.45f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
            m.addBox(MatId.ROOF_TERRACOTTA, lx, y + 0.74f, cz, 0.58f, 0.14f, len + 0.08f, 0.92f, 0.50f, 0.28f, 0.55f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE)
            m.addBox(MatId.TIMBER_BARN, lx, y + 1.38f, cz, 0.09f, 0.09f, len, 0.56f, 0.39f, 0.23f, 0.7f)
            val posts = (len / 2.2f).toInt().coerceAtLeast(2)
            for (i in 1 until posts) {
                val pz = z0 + len * (i.toFloat() / posts)
                val py = m.gy(lx, pz)
                m.addBox(MatId.TIMBER_DARK, lx, py + 0.86f, pz, 0.16f, 0.68f, 0.16f, 0.42f, 0.28f, 0.17f, 0.7f)
            }
        }

        // North & West walls (continuous)
        addPerimeterZ(-20.4f, 20.4f, -16.4f)
        addPerimeterX(-20.4f, -16.4f, 16.4f)
        // South wall with South Arsenal Gate opening (lx ∈ [-2.7, +2.7])
        addPerimeterZ(-20.4f, -2.8f, 16.4f); addPerimeterZ(2.8f, 20.4f, 16.4f)
        // East wall with East Royal Highway Gate opening (lz ∈ [-2.7, +2.7])
        addPerimeterX(20.4f, -16.4f, -2.8f); addPerimeterX(20.4f, 2.8f, 16.4f)

        // Corner stone piers with clean frosted-glass wrought-iron lanterns
        for (px in floatArrayOf(-20.4f, 20.4f)) {
            for (pz in floatArrayOf(-16.4f, 16.4f)) {
                val y = m.gy(px, pz)
                m.addBox(MatId.STONE_LIGHT, px, y - 0.12f, pz, 1.02f, 2.02f, 1.02f, 0.96f, 0.93f, 0.86f, 0.5f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
                m.addTaperedBox(MatId.STONE_LIGHT, px, y + 1.90f, pz, 1.16f, 1.16f, 0.84f, 0.84f, 0.22f, 0.98f, 0.95f, 0.90f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
                m.addWroughtIronLantern(px, y + 2.16f, pz, scale = 0.88f, warmTint = true)
            }
        }

        // South & East Grand Fletcher Gateways with Gilded Crossed Longbow & Arrow Emblems!
        val gyS = m.gy(0f, 16.4f)
        for (side in floatArrayOf(-2.85f, 2.85f)) {
            val py = m.gy(side, 16.4f)
            m.addBox(MatId.STONE_LIGHT, side, py - 0.14f, 16.4f, 1.12f, 3.45f, 1.12f, 0.96f, 0.93f, 0.86f, 0.45f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
            m.addBox(MatId.STONE_LIGHT, side, py + 3.31f, 16.4f, 1.26f, 0.20f, 1.26f, 0.98f, 0.95f, 0.90f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            m.addWroughtIronLantern(side, py + 3.55f, 16.4f, scale = 0.92f, warmTint = true)
        }
        m.addBox(MatId.TIMBER_DARK, 0f, gyS + 3.35f, 16.4f, 6.2f, 0.28f, 0.36f, 0.42f, 0.28f, 0.17f, 0.6f)
        m.addTaperedBox(MatId.ROOF_TERRACOTTA, 0f, gyS + 3.63f, 16.4f, 6.6f, 1.05f, 5.4f, 0.20f, 0.62f, 0.94f, 0.52f, 0.28f, 0.55f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE)
        // Gilded Crossed Arrows guild emblem on South gate beam
        m.addBeam(MatId.CANVAS_COLOR, -1.15f, gyS + 3.05f, 16.65f, 1.15f, gyS + 3.85f, 16.65f, 0.042f, 0.042f, 5, 0.96f, 0.80f, 0.28f, CustomWorldMat.PALACE_GOLD, capEnds = true)
        m.addBeam(MatId.CANVAS_COLOR, -1.15f, gyS + 3.85f, 16.65f, 1.15f, gyS + 3.05f, 16.65f, 0.042f, 0.042f, 5, 0.96f, 0.80f, 0.28f, CustomWorldMat.PALACE_GOLD, capEnds = true)

        val gyE = m.gy(20.4f, 0f)
        for (side in floatArrayOf(-2.85f, 2.85f)) {
            val py = m.gy(20.4f, side)
            m.addBox(MatId.STONE_LIGHT, 20.4f, py - 0.14f, side, 1.12f, 3.45f, 1.12f, 0.96f, 0.93f, 0.86f, 0.45f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
            m.addBox(MatId.STONE_LIGHT, 20.4f, py + 3.31f, side, 1.26f, 0.20f, 1.26f, 0.98f, 0.95f, 0.90f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            m.addWroughtIronLantern(20.4f, py + 3.55f, side, scale = 0.92f, warmTint = true)
        }
        m.addBox(MatId.TIMBER_DARK, 20.4f, gyE + 3.35f, 0f, 0.36f, 0.28f, 6.2f, 0.42f, 0.28f, 0.17f, 0.6f)
        m.addTaperedBox(MatId.ROOF_TERRACOTTA, 20.4f, gyE + 3.63f, 0f, 1.05f, 6.6f, 0.20f, 5.4f, 0.62f, 0.94f, 0.52f, 0.28f, 0.55f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE)
        m.addBeam(MatId.CANVAS_COLOR, 20.65f, gyE + 3.05f, -1.15f, 20.65f, gyE + 3.85f, 1.15f, 0.042f, 0.042f, 5, 0.96f, 0.80f, 0.28f, CustomWorldMat.PALACE_GOLD, capEnds = true)
        m.addBeam(MatId.CANVAS_COLOR, 20.65f, gyE + 3.85f, -1.15f, 20.65f, gyE + 3.05f, 1.15f, 0.042f, 0.042f, 5, 0.96f, 0.80f, 0.28f, CustomWorldMat.PALACE_GOLD, capEnds = true)
    }

    private fun buildFletcherGuildHall(m: ArsenalMeshBuilder) {
        val bx = -10.8f; val bz = -7.6f
        val hw = 6.6f; val hd = 4.4f
        val by = m.gy(bx, bz)
        val gH = 3.45f; val uH = 3.05f
        val roofY = by + gH + uH

        // Tuscan limestone ground floor + jettied cream half-timbered upper story
        m.addTaperedBox(MatId.STONE_LIGHT, bx, by - 0.28f, bz, hw * 2f + 0.55f, hd * 2f + 0.55f, hw * 2f + 0.20f, hd * 2f + 0.20f, 0.65f, 0.94f, 0.90f, 0.84f, 0.45f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
        m.addBox(MatId.STONE_LIGHT, bx, by + 0.37f, bz, hw * 2f, gH - 0.37f, hd * 2f, 0.96f, 0.93f, 0.86f, 0.40f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
        val uHW = hw + 0.22f; val uHD = hd + 0.22f
        m.addBox(MatId.TIMBER_DARK, bx, by + gH - 0.12f, bz, uHW * 2f + 0.12f, 0.22f, uHD * 2f + 0.12f, 0.40f, 0.27f, 0.17f, 0.6f)
        m.addBox(MatId.WALL_CREAM, bx, by + gH + 0.10f, bz, uHW * 2f, uH - 0.10f, uHD * 2f, 0.96f, 0.92f, 0.84f, 0.42f)

        // Half-timbered vertical & diagonal beams
        for (ix in -3..3) {
            val px = bx + ix * (uHW * 2f / 6f)
            m.addBox(MatId.TIMBER_DARK, px, by + gH + 0.10f, bz + uHD + 0.03f, 0.20f, uH - 0.10f, 0.09f, 0.40f, 0.27f, 0.17f, 0.7f)
            m.addBox(MatId.TIMBER_DARK, px, by + gH + 0.10f, bz - uHD - 0.03f, 0.20f, uH - 0.10f, 0.09f, 0.40f, 0.27f, 0.17f, 0.7f)
        }
        for (sz in floatArrayOf(-1f, 1f)) {
            val wz = bz + sz * (uHD + 0.045f)
            m.addBeam(MatId.TIMBER_DARK, bx - uHW, by + gH + 0.14f, wz, bx - uHW + 2.1f, roofY - 0.10f, wz, 0.075f, 0.075f, 4, 0.40f, 0.27f, 0.17f)
            m.addBeam(MatId.TIMBER_DARK, bx + uHW, by + gH + 0.14f, wz, bx + uHW - 2.1f, roofY - 0.10f, wz, 0.075f, 0.075f, 4, 0.40f, 0.27f, 0.17f)
        }

        // Oak Guild Hall Entrance Door + Forest-Green Royal Fletcher Banners!
        val doorZ = bz + hd + 0.06f
        m.addBox(MatId.STONE_LIGHT, bx, by + 0.37f, doorZ + 0.07f, 2.75f, 2.65f, 0.32f, 0.98f, 0.95f, 0.89f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.TIMBER_DARK, bx, by + 0.37f, doorZ + 0.09f, 2.22f, 2.38f, 0.22f, 0.46f, 0.31f, 0.19f, 0.6f)
        for (side in floatArrayOf(-1.82f, 1.82f)) {
            m.addWroughtIronLantern(bx + side, by + 2.45f, doorZ + 0.30f, scale = 0.72f, warmTint = true)
            // Forest-green vertical velvet banners beside entrance!
            m.addBox(MatId.CANVAS_COLOR, bx + side * 1.48f, by + gH + 0.20f, bz + uHD + 0.14f, 0.62f, 2.15f, 0.06f, 0.16f, 0.50f, 0.26f, 0.6f, CustomWorldMat.RALLY_VELVET_DAMASK)
            m.addBox(MatId.CANVAS_COLOR, bx + side * 1.48f, by + gH + 2.35f, bz + uHD + 0.16f, 0.76f, 0.09f, 0.08f, 0.96f, 0.80f, 0.28f, 0.8f, CustomWorldMat.PALACE_GOLD)
        }

        // Photorealistic 6-Pane European Casement Windows with Olive Louvered Shutters & Geranium Flower Boxes!
        for (wx in floatArrayOf(bx - 4.1f, bx + 4.1f)) {
            m.addCasementWindowZ(wx, by + 1.98f, bz + hd, 1.24f, 1.38f, facingSouth = true, ironGrille = false, withShutters = true, withFlowerBox = true)
            m.addCasementWindowZ(wx, by + gH + 1.60f, bz + uHD, 1.22f, 1.34f, facingSouth = true, ironGrille = false, withShutters = true, withFlowerBox = true)
            m.addCasementWindowZ(wx, by + gH + 1.60f, bz - uHD, 1.22f, 1.34f, facingSouth = false, ironGrille = false, withShutters = true, withFlowerBox = false)
        }
        m.addCasementWindowZ(bx, by + gH + 1.60f, bz + uHD, 1.36f, 1.42f, facingSouth = true, ironGrille = false, withShutters = false, withFlowerBox = true)
        for (wz in floatArrayOf(bz - 1.6f, bz + 1.6f)) {
            m.addCasementWindowX(bx + hw, by + 1.98f, wz, 1.18f, 1.32f, facingEast = true, ironGrille = false)
            m.addCasementWindowX(bx + uHW, by + gH + 1.60f, wz, 1.16f, 1.28f, facingEast = true, ironGrille = false)
            m.addCasementWindowX(bx - uHW, by + gH + 1.60f, wz, 1.16f, 1.28f, facingEast = false, ironGrille = false)
        }

        // Steep Warm Mediterranean Terracotta Barrel-Tile Gable Roof + Dormer Hoist + Brick Chimney!
        val rHW = uHW + 0.62f; val rHD = uHD + 0.58f; val topY = roofY + 3.45f
        m.addQuad(MatId.ROOF_TERRACOTTA, bx - rHW, roofY, bz + rHD, bx + rHW, roofY, bz + rHD, bx + rHW, topY, bz, bx - rHW, topY, bz, 0f, 0f, 6.2f, 3.0f, 0.98f, 0.94f, 0.88f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE)
        m.addQuad(MatId.ROOF_TERRACOTTA, bx + rHW, roofY, bz - rHD, bx - rHW, roofY, bz - rHD, bx - rHW, topY, bz, bx + rHW, topY, bz, 0f, 0f, 6.2f, 3.0f, 0.90f, 0.86f, 0.80f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE)
        for (side in floatArrayOf(-1f, 1f)) {
            val gx = bx + side * uHW
            m.addQuad(MatId.WALL_CREAM, gx, roofY, bz - uHD, gx, roofY, bz + uHD, gx, topY, bz, gx, topY, bz, 0f, 0f, 2f, 2f, 0.94f, 0.90f, 0.82f)
            m.addBeam(MatId.TIMBER_DARK, gx + side * 0.08f, roofY, bz - rHD, gx + side * 0.08f, topY + 0.08f, bz, 0.13f, 0.13f, 5, 0.40f, 0.27f, 0.17f)
            m.addBeam(MatId.TIMBER_DARK, gx + side * 0.08f, roofY, bz + rHD, gx + side * 0.08f, topY + 0.08f, bz, 0.13f, 0.13f, 5, 0.40f, 0.27f, 0.17f)
        }
        m.addBeam(MatId.ROOF_TERRACOTTA, bx - rHW, topY + 0.06f, bz, bx + rHW, topY + 0.06f, bz, 0.15f, 0.15f, 6, 0.94f, 0.52f, 0.28f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE, capEnds = true)

        // Dormer timber hoist lowering a quiver bundle + stone/brick guild chimney
        val dmZ = bz + uHD * 0.55f
        m.addBox(MatId.WALL_CREAM, bx, roofY + 0.25f, dmZ, 2.25f, 1.85f, 2.20f, 0.96f, 0.92f, 0.84f, 0.5f)
        m.addQuad(MatId.ROOF_TERRACOTTA, bx - 1.38f, roofY + 2.05f, dmZ - 1.15f, bx - 1.38f, roofY + 2.05f, dmZ + 1.38f, bx, roofY + 2.95f, dmZ + 1.38f, bx, roofY + 2.95f, dmZ - 1.15f, 0f, 0f, 1.6f, 1.2f, 0.96f, 0.92f, 0.86f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE)
        m.addQuad(MatId.ROOF_TERRACOTTA, bx + 1.38f, roofY + 2.05f, dmZ + 1.38f, bx + 1.38f, roofY + 2.05f, dmZ - 1.15f, bx, roofY + 2.95f, dmZ - 1.15f, bx, roofY + 2.95f, dmZ + 1.38f, 0f, 0f, 1.6f, 1.2f, 0.98f, 0.94f, 0.88f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE)
        m.addBeam(MatId.TIMBER_DARK, bx, roofY + 2.38f, dmZ + 0.4f, bx, roofY + 2.38f, dmZ + 2.25f, 0.09f, 0.075f, 5, 0.42f, 0.28f, 0.17f, capEnds = true)
        m.addTaperedBox(MatId.CHIMNEY_BRICK, bx - 4.4f, by + 6.8f, bz - 1.4f, 1.35f, 1.35f, 1.05f, 1.05f, 4.4f, 0.92f, 0.84f, 0.78f, 0.5f, CustomWorldMat.SMELTER_BRICK)
        m.addCylinder(MatId.ROOF_TERRACOTTA, bx - 4.65f, by + 11.2f, bz - 1.4f, 0.17f, 0.14f, 0.52f, 8, 0.90f, 0.48f, 0.28f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE)
        m.addCylinder(MatId.ROOF_TERRACOTTA, bx - 4.15f, by + 11.2f, bz - 1.4f, 0.17f, 0.14f, 0.52f, 8, 0.90f, 0.48f, 0.28f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE)

        // Hanging Guild Signboard on East Facade with Strung Golden Longbow!
        m.addBeam(MatId.CANVAS_COLOR, bx + hw, by + 3.35f, bz + 0.2f, bx + hw + 1.50f, by + 3.35f, bz + 0.2f, 0.030f, 0.025f, 5, 0.26f, 0.28f, 0.32f, CustomWorldMat.SMELTER_IRON)
        m.addStrungLongbow(bx + hw + 0.85f, by + 2.48f, bz + 0.2f, halfLen = 0.74f, curveDirX = 1f)
        m.addShadowQuad(bx, bz, hw + 2.0f, hd + 1.8f, 0.54f)
    }

    private fun buildFletchingAndBodkinPavilion(m: ArsenalMeshBuilder) {
        val px = -11.4f; val pz = 7.4f
        val hw = 6.2f; val hd = 4.4f
        val py = m.gy(px, pz)

        // Raised timber & stone craft veranda deck
        m.addBox(MatId.STONE_LIGHT, px, py - 0.10f, pz, hw * 2f + 0.3f, 0.22f, hd * 2f + 0.3f, 0.92f, 0.88f, 0.82f, 0.45f, CustomWorldMat.VINEYARD_TUSCAN_STONE)

        // Open timber-framed awning pavilion (green & cream striped canopy!)
        val cH = 3.35f
        for (cx in floatArrayOf(px - hw + 0.35f, px, px + hw - 0.35f)) {
            for (cz in floatArrayOf(pz - hd + 0.35f, pz + hd - 0.35f)) {
                m.addBox(MatId.TIMBER_DARK, cx, py + 0.12f, cz, 0.26f, cH, 0.26f, 0.44f, 0.30f, 0.19f, 0.65f)
            }
        }
        val rY = py + cH + 0.12f; val rPeak = rY + 1.65f
        m.addQuad(MatId.CANVAS_COLOR, px - hw - 0.45f, rY, pz + hd + 0.50f, px + hw + 0.45f, rY, pz + hd + 0.50f, px + hw + 0.45f, rPeak, pz, px - hw - 0.45f, rPeak, pz, 0f, 0f, 5.2f, 2.2f, 0.24f, 0.62f, 0.34f, CustomWorldMat.MARKET_AWNING)
        m.addQuad(MatId.CANVAS_COLOR, px + hw + 0.45f, rY, pz - hd - 0.50f, px - hw - 0.45f, rY, pz - hd - 0.50f, px - hw - 0.45f, rPeak, pz, px + hw + 0.45f, rPeak, pz, 0f, 0f, 5.2f, 2.2f, 0.20f, 0.54f, 0.30f, CustomWorldMat.MARKET_AWNING)

        // 3 Long Oak Fletching Workbenches laden with arrow shafts, goose-feather baskets & bodkin trays!
        val dy = py + 0.12f
        for (bi in 0..2) {
            val bx = px - 2.6f + bi * 3.65f
            val bz = pz + (if (bi == 1) -1.25f else 1.25f)
            m.addBox(MatId.TIMBER_BARN, bx, dy + 0.82f, bz, 2.75f, 0.12f, 1.05f, 0.70f, 0.52f, 0.32f, 0.65f)
            for (lx in floatArrayOf(-1.18f, 1.18f)) {
                for (lz in floatArrayOf(-0.40f, 0.40f)) {
                    m.addBox(MatId.TIMBER_DARK, bx + lx, dy, bz + lz, 0.14f, 0.82f, 0.14f, 0.44f, 0.30f, 0.19f, 0.7f)
                }
            }
            // Individual parallel ash arrow shafts laid neatly across the bench!
            for (s in -4..4) {
                m.addBeam(MatId.TIMBER_BARN, bx - 1.05f, dy + 0.96f, bz + s * 0.065f, bx + 0.15f, dy + 0.96f, bz + s * 0.065f, 0.015f, 0.014f, 4, 0.82f, 0.66f, 0.40f)
                // Steel bodkin tips glinting at the right end of each shaft!
                m.addCone(MatId.CANVAS_COLOR, bx + 0.18f, dy + 0.94f, bz + s * 0.065f, 0.022f, 0.07f, 4, 0.78f, 0.82f, 0.88f, CustomWorldMat.SMELTER_IRON)
            }
            // Woven basket heaped with fluffy white & crimson goose feathers for fletching!
            m.addCylinder(MatId.WHEAT_GOLD, bx + 0.82f, dy + 0.94f, bz - 0.14f, 0.22f, 0.28f, 0.26f, 8, 0.82f, 0.66f, 0.36f)
            m.addSphere(MatId.CANVAS_COLOR, bx + 0.82f, dy + 1.24f, bz - 0.14f, 0.25f, 0.16f, 0.25f, 3, 6, 0.98f, 0.97f, 0.94f)
            m.addSphere(MatId.CANVAS_COLOR, bx + 0.90f, dy + 1.26f, bz - 0.06f, 0.12f, 0.11f, 0.12f, 3, 5, 0.90f, 0.22f, 0.22f)
            // Steel bodkin arrowhead tray beside the feather basket
            m.addBox(MatId.CANVAS_COLOR, bx + 0.80f, dy + 0.94f, bz + 0.28f, 0.48f, 0.10f, 0.34f, 0.36f, 0.39f, 0.44f, 0.8f, CustomWorldMat.SMELTER_IRON)
        }

        // West-End Bodkin Arrowhead Mini-Forge Hearth, Mini-Anvil & Stone Quenching Basin!
        val hfX = px - 4.95f; val hfZ = pz - 2.25f
        m.addBox(MatId.CHIMNEY_BRICK, hfX, dy, hfZ, 1.55f, 0.95f, 1.35f, 0.90f, 0.82f, 0.76f, 0.55f, CustomWorldMat.SMELTER_BRICK)
        m.addBox(MatId.CANVAS_COLOR, hfX, dy + 0.90f, hfZ, 0.92f, 0.12f, 0.78f, 1.0f, 0.70f, 0.22f, 0.8f, CustomWorldMat.SMELTER_MOLTEN)
        m.addCylinder(MatId.CANVAS_COLOR, hfX, dy + 1.65f, hfZ, 0.32f, 0.26f, 3.65f, 8, 0.24f, 0.26f, 0.30f, CustomWorldMat.SMELTER_IRON)
        m.addHornedAnvilOnStump(hfX + 0.25f, dy, hfZ + 1.85f, glowingWorkpiece = false)
        // Quenching water basin with live animated water (addWaterQuad)
        val qbX = hfX + 0.15f; val qbZ = hfZ + 3.55f
        m.addBox(MatId.STONE_LIGHT, qbX, dy, qbZ - 0.44f, 1.45f, 0.72f, 0.18f, 0.92f, 0.89f, 0.84f, 0.5f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
        m.addBox(MatId.STONE_LIGHT, qbX, dy, qbZ + 0.44f, 1.45f, 0.72f, 0.18f, 0.92f, 0.89f, 0.84f, 0.5f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
        m.addBox(MatId.STONE_LIGHT, qbX - 0.64f, dy, qbZ, 0.18f, 0.72f, 0.76f, 0.90f, 0.87f, 0.82f, 0.5f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
        m.addBox(MatId.STONE_LIGHT, qbX + 0.64f, dy, qbZ, 0.18f, 0.72f, 0.76f, 0.90f, 0.87f, 0.82f, 0.5f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
        m.addWaterQuad(qbX, dy + 0.58f, qbZ, 0.54f, 0.34f)

        // 6 Tall Leather & Oak Quiver Barrels Bristling with Radiating Feathered Arrows!
        val qCoords = arrayOf(
            floatArrayOf(px - 3.8f, pz + 3.2f), floatArrayOf(px - 2.6f, pz + 3.2f),
            floatArrayOf(px + 1.8f, pz + 3.2f), floatArrayOf(px + 3.1f, pz + 3.2f),
            floatArrayOf(px + 4.8f, pz - 2.6f), floatArrayOf(px + 5.6f, pz - 1.6f)
        )
        for ((idx, qc) in qCoords.withIndex()) {
            m.addQuiverBarrelWithArrows(qc[0], dy, qc[1], scale = 1.04f, seed = idx + 3)
        }
        m.addShadowQuad(px, pz, hw + 1.2f, hd + 1.2f, 0.48f)
    }

    private fun buildYewSeasoningShedAndProvingRange(m: ArsenalMeshBuilder) {
        // 1. North-East English Yew & Ash Bowstave Seasoning Shed + Strung Longbow Display Racks!
        val sx = 9.8f; val sz = -8.2f
        val hw = 5.8f; val hd = 3.8f
        val sy = m.gy(sx, sz)

        m.addBox(MatId.STONE_LIGHT, sx, sy - 0.10f, sz, hw * 2f + 0.3f, 0.22f, hd * 2f + 0.3f, 0.92f, 0.88f, 0.82f, 0.45f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
        for (cx in floatArrayOf(sx - hw + 0.35f, sx, sx + hw - 0.35f)) {
            for (cz in floatArrayOf(sz - hd + 0.35f, sz + hd - 0.35f)) {
                m.addBox(MatId.TIMBER_DARK, cx, sy + 0.12f, cz, 0.26f, 3.25f, 0.26f, 0.42f, 0.28f, 0.17f, 0.65f)
            }
        }
        val rY = sy + 3.37f; val rTop = rY + 1.65f
        m.addQuad(MatId.ROOF_TERRACOTTA, sx - hw - 0.45f, rY, sz + hd + 0.45f, sx + hw + 0.45f, rY, sz + hd + 0.45f, sx + hw + 0.45f, rTop, sz - hd - 0.35f, sx - hw - 0.45f, rTop, sz - hd - 0.35f, 0f, 0f, 5.0f, 2.8f, 0.96f, 0.92f, 0.86f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE)

        // Cross-cribbed stacks of split golden English Yew & pale Ash bowstave logs!
        val dy = sy + 0.12f
        for (stackIdx in 0..1) {
            val lx = sx - 3.6f + stackIdx * 3.4f
            for (layer in 0..4) {
                val ly = dy + 0.12f + layer * 0.24f
                for (k in 0..4) {
                    val lz = sz - 2.4f + k * 0.32f
                    m.addBeam(MatId.TIMBER_BARN, lx - 1.25f, ly, lz, lx + 1.25f, ly, lz, 0.095f, 0.092f, 6, 0.78f - stackIdx * 0.10f, 0.56f - stackIdx * 0.08f, 0.28f, capEnds = true)
                }
            }
        }
        // Bowyer's Tillering Rack holding 4 curved Strung English Yew Longbows!
        val brX = sx + 3.4f; val brZ = sz + 0.2f
        m.addBox(MatId.TIMBER_DARK, brX, dy, brZ, 3.2f, 0.18f, 0.78f, 0.44f, 0.30f, 0.19f, 0.6f)
        m.addBox(MatId.TIMBER_DARK, brX, dy + 1.42f, brZ, 3.2f, 0.14f, 0.22f, 0.44f, 0.30f, 0.19f, 0.6f)
        for (k in 0..3) {
            m.addStrungLongbow(brX - 1.2f + k * 0.80f, dy + 1.15f, brZ + 0.18f, halfLen = 0.88f, curveDirX = 1f)
        }
        // Bowyer's Shaving Horse bench in front of rack
        m.addBox(MatId.TIMBER_BARN, sx - 1.2f, dy + 0.62f, sz + 2.25f, 2.2f, 0.14f, 0.52f, 0.68f, 0.48f, 0.28f, 0.65f)
        for (lx in floatArrayOf(-0.88f, 0.88f)) {
            m.addBox(MatId.TIMBER_DARK, sx - 1.2f + lx, dy, sz + 2.25f, 0.14f, 0.62f, 0.46f, 0.44f, 0.30f, 0.19f, 0.7f)
        }
        m.addShadowQuad(sx, sz, hw + 1.2f, hd + 1.2f, 0.46f)

        // 2. East-South Live Arrow Proving Range & 3 Straw Bullseye Targets with Embedded Arrows!
        val rngX = 14.8f
        val rngY = m.gy(rngX, 8.2f)
        // Safety timber backstop wall behind the proving targets
        m.addBox(MatId.TIMBER_DARK, rngX + 1.65f, rngY - 0.10f, 8.2f, 0.38f, 2.65f, 8.8f, 0.46f, 0.32f, 0.20f, 0.55f)
        for (tz in floatArrayOf(5.2f, 8.2f, 11.2f)) {
            m.addStrawArcheryTarget(rngX, m.gy(rngX, tz), tz, facingWest = true)
        }
        // Shooting-line timber rail & bristling test quiver barrel at lx = +7.8f
        val slX = 7.8f; val slY = m.gy(slX, 8.2f)
        m.addBox(MatId.TIMBER_BARN, slX, slY + 0.82f, 8.2f, 0.14f, 0.12f, 7.2f, 0.62f, 0.44f, 0.26f, 0.7f)
        for (pz in floatArrayOf(4.8f, 8.2f, 11.6f)) {
            m.addBox(MatId.TIMBER_DARK, slX, m.gy(slX, pz), pz, 0.18f, 0.96f, 0.18f, 0.44f, 0.30f, 0.19f, 0.7f)
        }
        m.addQuiverBarrelWithArrows(slX - 0.65f, slY, 6.4f, scale = 1.02f, seed = 19)
    }

    private fun buildArrowMunitionsWagonAndYewGrove(m: ArsenalMeshBuilder) {
        // Authentic 4-Wheeled European Arrow Munitions Delivery Wagon (Center-South Yard!)
        val wx = 2.6f; val wz = 9.4f
        val deckY = m.addEuropeanCargoWagonChassis(wx, wz, blanketR = 0.18f, blanketG = 0.48f, blanketB = 0.24f)

        // Long iron-cornered pine arrow transport crates + 3 upright quiver barrels bristling with arrows + bundled longbows!
        m.addBox(MatId.TIMBER_BARN, wx - 0.82f, deckY, wz - 0.34f, 1.56f, 0.52f, 0.64f, 0.78f, 0.60f, 0.36f, 0.7f)
        m.addBox(MatId.TIMBER_BARN, wx - 0.82f, deckY + 0.52f, wz - 0.34f, 1.56f, 0.44f, 0.60f, 0.74f, 0.56f, 0.33f, 0.7f)
        m.addBox(MatId.CANVAS_COLOR, wx - 1.56f, deckY, wz - 0.34f, 0.08f, 0.96f, 0.66f, 0.26f, 0.28f, 0.32f, 0.8f, CustomWorldMat.SMELTER_IRON)
        m.addBox(MatId.CANVAS_COLOR, wx - 0.08f, deckY, wz - 0.34f, 0.08f, 0.96f, 0.66f, 0.26f, 0.28f, 0.32f, 0.8f, CustomWorldMat.SMELTER_IRON)
        // 3 Upright Quiver Barrels brimming with white & crimson feathered arrows!
        m.addQuiverBarrelWithArrows(wx - 1.15f, deckY, wz + 0.36f, scale = 0.92f, seed = 21)
        m.addQuiverBarrelWithArrows(wx - 0.42f, deckY, wz + 0.36f, scale = 0.92f, seed = 32)
        m.addQuiverBarrelWithArrows(wx + 0.38f, deckY, wz + 0.34f, scale = 0.92f, seed = 43)
        // Bundled curved yew longbows tied along the cargo side
        m.addStrungLongbow(wx + 0.44f, deckY + 0.78f, wz - 0.34f, halfLen = 0.72f, curveDirX = 1f)
        m.addStrungLongbow(wx + 0.56f, deckY + 0.78f, wz - 0.24f, halfLen = 0.72f, curveDirX = 1f)

        // Living Alpha-Cutout English Yew & Oak Grove (MatId.TREE_LEAVES + CustomWorldMat.NONE, live wind sway!)
        m.addLivingYewTree(-17.8f, -13.4f, height = 6.6f, seed = 7)
        m.addLivingYewTree(17.8f, -13.6f, height = 6.9f, seed = 17)
        m.addLivingYewTree(18.0f, 13.8f, height = 6.2f, seed = 29)
        m.addLivingOakTree(-17.6f, 13.6f, scale = 0.88f, seed = 41)
    }

    /** 60fps Animated Master Fletcher & Bowyer Mesh (feathered beret, leather arm-guard, strung yew bow & feathered arrow bundle!). */
    fun buildArrowWorkerUnitMesh(): ArrowWorkerUnitMesh {
        val body = WorldTextileCommon.WorkerVertBuf()
        val coat = WorldTextileCommon.WorkerVertBuf()
        val prop = WorldTextileCommon.WorkerVertBuf()

        // Leather woodland boots & fitted trousers
        body.addBox(-0.10f, 0.00f, 0.02f, 0.13f, 0.24f, 0.22f, 0.34f, 0.22f, 0.13f)
        body.addBox(0.10f, 0.00f, 0.02f, 0.13f, 0.24f, 0.22f, 0.34f, 0.22f, 0.13f)
        body.addBox(-0.10f, 0.24f, 0.0f, 0.14f, 0.54f, 0.16f, 0.36f, 0.32f, 0.24f)
        body.addBox(0.10f, 0.24f, 0.0f, 0.14f, 0.54f, 0.16f, 0.36f, 0.32f, 0.24f)
        // Leather craft belt, waist quiver pouch & archer bracer
        body.addBox(0.0f, 0.74f, 0.0f, 0.42f, 0.08f, 0.28f, 0.38f, 0.24f, 0.14f)
        body.addBox(0.22f, 0.54f, -0.04f, 0.12f, 0.32f, 0.12f, 0.48f, 0.30f, 0.17f)
        // Forearms, neck, head & forest-green feathered fletcher beret!
        body.addBox(-0.22f, 0.90f, 0.15f, 0.095f, 0.095f, 0.26f, 0.93f, 0.75f, 0.61f)
        body.addBox(0.22f, 0.90f, 0.15f, 0.095f, 0.095f, 0.26f, 0.93f, 0.75f, 0.61f)
        body.addBox(0.0f, 1.38f, 0.0f, 0.12f, 0.09f, 0.12f, 0.93f, 0.75f, 0.61f)
        body.addBox(0.0f, 1.46f, 0.0f, 0.21f, 0.22f, 0.21f, 0.94f, 0.76f, 0.62f)
        body.addBox(0.0f, 1.66f, 0.0f, 0.28f, 0.10f, 0.28f, 0.16f, 0.44f, 0.22f)
        // Crisp white goose-feather plume tucked into beret!
        body.addBox(0.14f, 1.74f, -0.06f, 0.05f, 0.18f, 0.06f, 0.98f, 0.97f, 0.94f)

        // Dynamically tinted fletcher guild tunic & sleeves
        coat.addBox(0.0f, 0.80f, 0.0f, 0.40f, 0.56f, 0.26f, 1.0f, 1.0f, 1.0f)
        coat.addBox(-0.24f, 0.96f, 0.02f, 0.12f, 0.36f, 0.14f, 0.94f, 0.94f, 0.94f)
        coat.addBox(0.24f, 0.96f, 0.02f, 0.12f, 0.36f, 0.14f, 0.94f, 0.94f, 0.94f)

        // Bristling bundle of white & crimson feathered arrows + curved golden yew bow stave!
        prop.addBox(-0.18f, 0.76f, 0.30f, 0.14f, 0.58f, 0.14f, 0.76f, 0.58f, 0.34f)
        prop.addBox(-0.18f, 1.32f, 0.30f, 0.20f, 0.16f, 0.20f, 0.98f, 0.97f, 0.94f)
        prop.addBox(-0.14f, 1.36f, 0.33f, 0.09f, 0.12f, 0.09f, 0.90f, 0.22f, 0.20f)
        prop.addBox(0.24f, 0.58f, 0.30f, 0.05f, 0.96f, 0.06f, 0.72f, 0.46f, 0.20f)

        return ArrowWorkerUnitMesh(body.toArray(), coat.toArray(), prop.toArray())
    }

    fun buildArrowWorkerActors(): List<ArrowWorkerActor> = listOf(
        // 3 Master Fletchers gluing feathers & fitting steel bodkins at the open-air benches
        ArrowWorkerActor(ArrowWorkerRole.FLETCHER, -14.0f, 9.6f, 3.14f, 0.22f, 0.56f, 0.28f, 0.3f, 0),
        ArrowWorkerActor(ArrowWorkerRole.FLETCHER, -10.3f, 7.1f, 3.14f, 0.78f, 0.54f, 0.26f, 1.6f, 0),
        ArrowWorkerActor(ArrowWorkerRole.FLETCHER, -6.7f, 9.6f, 3.14f, 0.34f, 0.52f, 0.36f, 2.9f, 0),
        // 3 Bowyers shaping yew staves & testing arrow flights at the proving range
        ArrowWorkerActor(ArrowWorkerRole.BOWYER, 8.6f, -5.2f, 3.14f, 0.64f, 0.44f, 0.24f, 0.8f, 0),
        ArrowWorkerActor(ArrowWorkerRole.BOWYER, 13.0f, -6.6f, 3.14f, 0.20f, 0.48f, 0.34f, 2.2f, 0),
        ArrowWorkerActor(ArrowWorkerRole.BOWYER, 6.8f, 8.2f, (PI * 0.5).toFloat(), 0.26f, 0.60f, 0.30f, 3.5f, 0),
        // 2 Arrow Porters hauling quiver bundles from the fletching pavilion & yew shed to the munitions wagon
        ArrowWorkerActor(ArrowWorkerRole.ARROW_PORTER, 0f, 0f, 0f, 0.56f, 0.42f, 0.24f, 0.0f, 0),
        ArrowWorkerActor(ArrowWorkerRole.ARROW_PORTER, 0f, 0f, 0f, 0.28f, 0.52f, 0.46f, 2.5f, 1)
    )
}
