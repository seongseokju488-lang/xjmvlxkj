package com.example.anno3d

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class ArmorWorkerUnitMesh(
    val bodyVerts: FloatArray,
    val coatVerts: FloatArray,
    val propVerts: FloatArray
)

enum class ArmorWorkerRole {
    PLATE_SMITH,
    ARMOR_POLISHER,
    ARMOR_PORTER
}

data class ArmorWorkerActor(
    val role: ArmorWorkerRole,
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
 * Ultra-Precision Anno 1800 Royal Armor Workshop & Master Plate Forge ("아노 갑옷 제작소")
 * Sited on the North Arsenal Terrace at (ARMOR_WORKSHOP_X = -42, ARMOR_WORKSHOP_Z = -142),
 * directly west of the North Suburb and south of the Royal Arrow Workshop.
 */
object WorldArmorWorkshopBuilder {

    fun buildArmorWorkshop(): WorldArsenalMeshData {
        val m = ArsenalMeshBuilder(WorldGeography.ARMOR_WORKSHOP_X, WorldGeography.ARMOR_WORKSHOP_Z)
        buildCourtyardAndPerimeter(m)
        buildArmorerGuildHallAndTwinChimneys(m)
        buildOpenAirPlateForge(m)
        buildRoyalArmorShowcasePavilion(m)
        buildMilitaryArmorWagonAndTrees(m)
        return m.build()
    }

    private fun buildCourtyardAndPerimeter(m: ArsenalMeshBuilder) {
        // Dressed cobblestone industrial yard + ornate central royal armor inspection plaza
        m.addTerrainPavingQuad(MatId.STONE_LIGHT, -20.4f, -16.4f, 20.4f, 16.4f, 0.055f, 0.25f, 0.88f, 0.86f, 0.84f, CustomWorldMat.MARKET_COBBLESTONE, subX = 8, subZ = 7)
        m.addTerrainPavingQuad(MatId.STONE_LIGHT, 2.2f, -13.2f, 16.8f, -1.2f, 0.095f, 0.20f, 0.96f, 0.94f, 0.90f, CustomWorldMat.RALLY_PARADE_MOSAIC, subX = 4, subZ = 4)
        // Wide flagged wagon haulage apron from East Royal Gate into center yard & South Gate
        m.addTerrainPavingQuad(MatId.STONE_LIGHT, -2.6f, -16.2f, 2.6f, 16.2f, 0.085f, 0.28f, 0.92f, 0.90f, 0.86f, CustomWorldMat.FORTRESS_ASHLAR, subX = 2, subZ = 6)
        m.addTerrainPavingQuad(MatId.STONE_LIGHT, 2.2f, -2.5f, 20.5f, 2.5f, 0.085f, 0.28f, 0.92f, 0.90f, 0.86f, CustomWorldMat.FORTRESS_ASHLAR, subX = 5, subZ = 2)

        // Heavy ashlar dwarf wall + limestone coping + wrought-iron spear fence along perimeter
        fun addWallSegZ(x0: Float, x1: Float, lz: Float) {
            val len = x1 - x0
            if (len < 0.8f) return
            val cx = (x0 + x1) * 0.5f
            val y = m.gy(cx, lz)
            m.addBox(MatId.STONE_LIGHT, cx, y - 0.12f, lz, len, 1.05f, 0.54f, 0.88f, 0.86f, 0.83f, 0.45f, CustomWorldMat.FORTRESS_ASHLAR)
            m.addBox(MatId.STONE_LIGHT, cx, y + 0.93f, lz, len + 0.08f, 0.14f, 0.64f, 0.95f, 0.93f, 0.89f, 0.50f, CustomWorldMat.PALACE_LIMESTONE)
            // Wrought-iron top railing & vertical spears
            m.addBox(MatId.CANVAS_COLOR, cx, y + 1.62f, lz, len, 0.055f, 0.055f, 0.24f, 0.26f, 0.30f, 0.8f, CustomWorldMat.SMELTER_IRON)
            val pickets = (len / 0.95f).toInt().coerceAtLeast(2)
            for (i in 1 until pickets) {
                val px = x0 + len * (i.toFloat() / pickets)
                val py = m.gy(px, lz)
                m.addCylinder(MatId.CANVAS_COLOR, px, py + 1.05f, lz, 0.020f, 0.016f, 0.72f, 4, 0.24f, 0.26f, 0.30f, CustomWorldMat.SMELTER_IRON)
            }
        }

        fun addWallSegX(lx: Float, z0: Float, z1: Float) {
            val len = z1 - z0
            if (len < 0.8f) return
            val cz = (z0 + z1) * 0.5f
            val y = m.gy(lx, cz)
            m.addBox(MatId.STONE_LIGHT, lx, y - 0.12f, cz, 0.54f, 1.05f, len, 0.88f, 0.86f, 0.83f, 0.45f, CustomWorldMat.FORTRESS_ASHLAR)
            m.addBox(MatId.STONE_LIGHT, lx, y + 0.93f, cz, 0.64f, 0.14f, len + 0.08f, 0.95f, 0.93f, 0.89f, 0.50f, CustomWorldMat.PALACE_LIMESTONE)
            m.addBox(MatId.CANVAS_COLOR, lx, y + 1.62f, cz, 0.055f, 0.055f, len, 0.24f, 0.26f, 0.30f, 0.8f, CustomWorldMat.SMELTER_IRON)
            val pickets = (len / 0.95f).toInt().coerceAtLeast(2)
            for (i in 1 until pickets) {
                val pz = z0 + len * (i.toFloat() / pickets)
                val py = m.gy(lx, pz)
                m.addCylinder(MatId.CANVAS_COLOR, lx, py + 1.05f, pz, 0.020f, 0.016f, 0.72f, 4, 0.24f, 0.26f, 0.30f, CustomWorldMat.SMELTER_IRON)
            }
        }

        // North wall (with North Arsenal Gate opening lx ∈ [-2.7, +2.7])
        addWallSegZ(-20.4f, -2.8f, -16.4f); addWallSegZ(2.8f, 20.4f, -16.4f)
        // South wall (with South Supply Gate opening lx ∈ [-2.7, +2.7])
        addWallSegZ(-20.4f, -2.8f, 16.4f); addWallSegZ(2.8f, 20.4f, 16.4f)
        // West wall (continuous)
        addWallSegX(-20.4f, -16.4f, 16.4f)
        // East wall (with East Royal Delivery Gate opening lz ∈ [-2.7, +2.7])
        addWallSegX(20.4f, -16.4f, -2.8f); addWallSegX(20.4f, 2.8f, 16.4f)

        // Corner stone piers with clean frosted-glass wrought-iron lanterns
        for (px in floatArrayOf(-20.4f, 20.4f)) {
            for (pz in floatArrayOf(-16.4f, 16.4f)) {
                val y = m.gy(px, pz)
                m.addBox(MatId.STONE_LIGHT, px, y - 0.12f, pz, 1.05f, 2.15f, 1.05f, 0.90f, 0.88f, 0.85f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
                m.addTaperedBox(MatId.STONE_LIGHT, px, y + 2.03f, pz, 1.18f, 1.18f, 0.88f, 0.88f, 0.24f, 0.96f, 0.94f, 0.90f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
                m.addWroughtIronLantern(px, y + 2.30f, pz, scale = 0.90f, warmTint = true)
            }
        }

        // Grand East Royal Gatehouse Arch + Golden Armor Shield Guild Crest!
        val gyE = m.gy(20.4f, 0f)
        for (side in floatArrayOf(-2.85f, 2.85f)) {
            val py = m.gy(20.4f, side)
            m.addBox(MatId.STONE_LIGHT, 20.4f, py - 0.14f, side, 1.16f, 3.65f, 1.16f, 0.90f, 0.88f, 0.84f, 0.45f, CustomWorldMat.FORTRESS_ASHLAR)
            m.addBox(MatId.STONE_LIGHT, 20.4f, py + 3.51f, side, 1.32f, 0.22f, 1.32f, 0.96f, 0.94f, 0.90f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            m.addWroughtIronLantern(20.4f, py + 3.76f, side, scale = 0.95f, warmTint = true)
        }
        // Wrought-iron overhead arch & suspended gilded breastplate emblem
        m.addBeam(MatId.CANVAS_COLOR, 20.4f, gyE + 3.62f, -2.5f, 20.4f, gyE + 4.55f, 0f, 0.065f, 0.065f, 6, 0.24f, 0.26f, 0.30f, CustomWorldMat.SMELTER_IRON)
        m.addBeam(MatId.CANVAS_COLOR, 20.4f, gyE + 4.55f, 0f, 20.4f, gyE + 3.62f, 2.5f, 0.065f, 0.065f, 6, 0.24f, 0.26f, 0.30f, CustomWorldMat.SMELTER_IRON)
        m.addBeam(MatId.CANVAS_COLOR, 20.4f, gyE + 3.55f, -2.5f, 20.4f, gyE + 3.55f, 2.5f, 0.055f, 0.055f, 6, 0.24f, 0.26f, 0.30f, CustomWorldMat.SMELTER_IRON)
        m.addHeraldicShield(20.4f, gyE + 3.68f, 0f, yawRad = (PI * 0.5).toFloat(), fr = 0.82f, fg = 0.16f, fb = 0.18f)

        // North & South Arsenal Gate Piers + lanterns
        for (gz in floatArrayOf(-16.4f, 16.4f)) {
            val gyG = m.gy(0f, gz)
            for (side in floatArrayOf(-2.85f, 2.85f)) {
                val py = m.gy(side, gz)
                m.addBox(MatId.STONE_LIGHT, side, py - 0.14f, gz, 1.10f, 3.25f, 1.10f, 0.90f, 0.88f, 0.84f, 0.45f, CustomWorldMat.FORTRESS_ASHLAR)
                m.addBox(MatId.STONE_LIGHT, side, py + 3.11f, gz, 1.24f, 0.20f, 1.24f, 0.96f, 0.94f, 0.90f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
                m.addWroughtIronLantern(side, py + 3.34f, gz, scale = 0.88f, warmTint = true)
            }
            m.addBeam(MatId.CANVAS_COLOR, -2.4f, gyG + 3.22f, gz, 0f, gyG + 4.02f, gz, 0.055f, 0.055f, 5, 0.24f, 0.26f, 0.30f, CustomWorldMat.SMELTER_IRON)
            m.addBeam(MatId.CANVAS_COLOR, 0f, gyG + 4.02f, gz, 2.4f, gyG + 3.22f, gz, 0.055f, 0.055f, 5, 0.24f, 0.26f, 0.30f, CustomWorldMat.SMELTER_IRON)
            m.addHeraldicShield(0f, gyG + 3.32f, gz, yawRad = 0f, fr = 0.18f, fg = 0.34f, fb = 0.68f)
        }
    }

    private fun buildArmorerGuildHallAndTwinChimneys(m: ArsenalMeshBuilder) {
        val bx = -10.8f; val bz = -7.6f
        val hw = 6.8f; val hd = 4.6f
        val by = m.gy(bx, bz)
        val gH = 3.55f; val uH = 3.15f
        val roofY = by + gH + uH

        // Heavy rusticated fortress plinth & ground story (FORTRESS_PLINTH + FORTRESS_ASHLAR)
        m.addTaperedBox(MatId.STONE_LIGHT, bx, by - 0.30f, bz, hw * 2f + 0.65f, hd * 2f + 0.65f, hw * 2f + 0.25f, hd * 2f + 0.25f, 0.72f, 0.84f, 0.82f, 0.79f, 0.45f, CustomWorldMat.FORTRESS_PLINTH)
        m.addBox(MatId.STONE_LIGHT, bx, by + 0.42f, bz, hw * 2f, gH - 0.42f, hd * 2f, 0.88f, 0.86f, 0.83f, 0.38f, CustomWorldMat.FORTRESS_ASHLAR)
        // Corner stone quoins
        for (sx in floatArrayOf(-1f, 1f)) {
            for (sz in floatArrayOf(-1f, 1f)) {
                m.addBox(MatId.STONE_LIGHT, bx + sx * (hw - 0.15f), by + 0.42f, bz + sz * (hd - 0.15f), 0.56f, gH - 0.42f, 0.56f, 0.96f, 0.94f, 0.90f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            }
        }
        // Timber cornice belt & jettied half-timbered upper story (PLASTER_CREAM + dark oak beams)
        val uHW = hw + 0.24f; val uHD = hd + 0.24f
        m.addBox(MatId.TIMBER_DARK, bx, by + gH - 0.12f, bz, uHW * 2f + 0.14f, 0.24f, uHD * 2f + 0.14f, 0.38f, 0.26f, 0.17f, 0.6f)
        m.addBox(MatId.WALL_CREAM, bx, by + gH + 0.12f, bz, uHW * 2f, uH - 0.12f, uHD * 2f, 0.94f, 0.90f, 0.82f, 0.42f)

        // Half-timbered oak posts & diagonal braces around upper story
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

        // Heavy Iron-Strapped Oak Double Forge Doors facing South Courtyard
        val doorZ = bz + hd + 0.06f
        m.addBox(MatId.STONE_LIGHT, bx, by + 0.42f, doorZ + 0.08f, 3.10f, 2.75f, 0.36f, 0.95f, 0.93f, 0.88f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.TIMBER_DARK, bx, by + 0.42f, doorZ + 0.10f, 2.52f, 2.48f, 0.26f, 0.42f, 0.28f, 0.17f, 0.6f)
        for (hy in floatArrayOf(0.92f, 1.65f, 2.38f)) {
            m.addBox(MatId.CANVAS_COLOR, bx - 0.64f, by + hy, doorZ + 0.25f, 0.95f, 0.09f, 0.06f, 0.24f, 0.26f, 0.30f, 0.8f, CustomWorldMat.SMELTER_IRON)
            m.addBox(MatId.CANVAS_COLOR, bx + 0.64f, by + hy, doorZ + 0.25f, 0.95f, 0.09f, 0.06f, 0.24f, 0.26f, 0.30f, 0.8f, CustomWorldMat.SMELTER_IRON)
        }
        // Flanking clean wrought-iron wall lanterns beside the forge doorway
        for (side in floatArrayOf(-1.95f, 1.95f)) {
            m.addWroughtIronLantern(bx + side, by + 2.55f, doorZ + 0.32f, scale = 0.72f, warmTint = true)
        }

        // Photorealistic 6-Pane European Casement Windows (South, North, East & West facades — ZERO SMELTER_MOLTEN!)
        for (wx in floatArrayOf(bx - 4.2f, bx + 4.2f)) {
            m.addCasementWindowZ(wx, by + 2.02f, bz + hd, 1.32f, 1.44f, facingSouth = true, ironGrille = true, withShutters = false)
            m.addCasementWindowZ(wx, by + gH + 1.65f, bz + uHD, 1.28f, 1.40f, facingSouth = true, ironGrille = false, withShutters = false)
            m.addCasementWindowZ(wx, by + gH + 1.65f, bz - uHD, 1.28f, 1.40f, facingSouth = false, ironGrille = false, withShutters = false)
        }
        m.addCasementWindowZ(bx, by + gH + 1.65f, bz + uHD, 1.42f, 1.46f, facingSouth = true, ironGrille = false, withShutters = false)
        for (wz in floatArrayOf(bz - 1.8f, bz + 1.8f)) {
            m.addCasementWindowX(bx + hw, by + 2.02f, wz, 1.24f, 1.38f, facingEast = true, ironGrille = true)
            m.addCasementWindowX(bx + uHW, by + gH + 1.65f, wz, 1.20f, 1.34f, facingEast = true, ironGrille = false)
            m.addCasementWindowX(bx - uHW, by + gH + 1.65f, wz, 1.20f, 1.34f, facingEast = false, ironGrille = false)
        }

        // Steep Charcoal Mansard Slate Gable Roof + Louvered Ventilation Ridge Cupola!
        val rHW = uHW + 0.65f; val rHD = uHD + 0.62f; val topY = roofY + 3.65f
        m.addQuad(MatId.ROOF_SLATE, bx - rHW, roofY, bz + rHD, bx + rHW, roofY, bz + rHD, bx + rHW, topY, bz, bx - rHW, topY, bz, 0f, 0f, 6.0f, 3.0f, 0.88f, 0.90f, 0.95f, CustomWorldMat.PALACE_MANSARD)
        m.addQuad(MatId.ROOF_SLATE, bx + rHW, roofY, bz - rHD, bx - rHW, roofY, bz - rHD, bx - rHW, topY, bz, bx + rHW, topY, bz, 0f, 0f, 6.0f, 3.0f, 0.80f, 0.82f, 0.88f, CustomWorldMat.PALACE_MANSARD)
        // Timber-framed gable end triangles
        for (side in floatArrayOf(-1f, 1f)) {
            val gx = bx + side * uHW
            m.addQuad(MatId.WALL_CREAM, gx, roofY, bz - uHD, gx, roofY, bz + uHD, gx, topY, bz, gx, topY, bz, 0f, 0f, 2f, 2f, 0.92f, 0.88f, 0.80f)
            m.addBeam(MatId.TIMBER_DARK, gx + side * 0.08f, roofY, bz - rHD, gx + side * 0.08f, topY + 0.08f, bz, 0.14f, 0.14f, 5, 0.36f, 0.24f, 0.16f)
            m.addBeam(MatId.TIMBER_DARK, gx + side * 0.08f, roofY, bz + rHD, gx + side * 0.08f, topY + 0.08f, bz, 0.14f, 0.14f, 5, 0.36f, 0.24f, 0.16f)
        }
        // Ridge crest & ventilated forge cupola with golden knight finial
        m.addBeam(MatId.CANVAS_COLOR, bx - rHW, topY + 0.06f, bz, bx + rHW, topY + 0.06f, bz, 0.14f, 0.14f, 6, 0.30f, 0.32f, 0.36f, CustomWorldMat.SMELTER_IRON, capEnds = true)
        m.addBox(MatId.TIMBER_DARK, bx, topY - 0.18f, bz, 3.8f, 1.15f, 1.85f, 0.38f, 0.27f, 0.18f, 0.6f)
        m.addTaperedBox(MatId.ROOF_SLATE, bx, topY + 0.97f, bz, 4.35f, 2.25f, 2.65f, 0.35f, 0.92f, 0.86f, 0.88f, 0.94f, 0.6f, CustomWorldMat.PALACE_MANSARD)
        m.addCone(MatId.CANVAS_COLOR, bx, topY + 1.88f, bz, 0.14f, 0.95f, 6, 0.96f, 0.80f, 0.28f, CustomWorldMat.PALACE_GOLD)

        // Gabled Hoist Dormer with timber crane beam lifting a gleaming steel breastplate!
        val dmZ = bz + uHD * 0.55f
        m.addBox(MatId.WALL_CREAM, bx, roofY + 0.30f, dmZ, 2.40f, 1.95f, 2.35f, 0.94f, 0.90f, 0.82f, 0.5f)
        m.addQuad(MatId.ROOF_SLATE, bx - 1.48f, roofY + 2.18f, dmZ - 1.25f, bx - 1.48f, roofY + 2.18f, dmZ + 1.45f, bx, roofY + 3.15f, dmZ + 1.45f, bx, roofY + 3.15f, dmZ - 1.25f, 0f, 0f, 1.6f, 1.2f, 0.86f, 0.88f, 0.94f, CustomWorldMat.PALACE_MANSARD)
        m.addQuad(MatId.ROOF_SLATE, bx + 1.48f, roofY + 2.18f, dmZ + 1.45f, bx + 1.48f, roofY + 2.18f, dmZ - 1.25f, bx, roofY + 3.15f, dmZ - 1.25f, bx, roofY + 3.15f, dmZ + 1.45f, 0f, 0f, 1.6f, 1.2f, 0.92f, 0.94f, 0.98f, CustomWorldMat.PALACE_MANSARD)
        m.addBeam(MatId.TIMBER_DARK, bx, roofY + 2.55f, dmZ + 0.4f, bx, roofY + 2.55f, dmZ + 2.45f, 0.10f, 0.08f, 5, 0.40f, 0.28f, 0.18f, capEnds = true)
        m.addBeam(MatId.CANVAS_COLOR, bx, roofY + 2.48f, dmZ + 2.25f, bx, roofY + 0.85f, dmZ + 2.25f, 0.018f, 0.018f, 4, 0.78f, 0.68f, 0.46f)
        m.addCylinder(MatId.CANVAS_COLOR, bx, roofY + 0.22f, dmZ + 2.25f, 0.24f, 0.30f, 0.56f, 8, 0.84f, 0.88f, 0.93f, CustomWorldMat.SMELTER_IRON)

        // Twin Towering Brick-and-Iron Forge Chimneys on West & North walls (SMELTER_BRICK + iron bands!)
        for (chPos in arrayOf(floatArrayOf(bx - hw - 0.55f, bz - 1.6f), floatArrayOf(bx - hw - 0.55f, bz + 2.1f))) {
            val cx = chPos[0]; val cz = chPos[1]
            val cy = m.gy(cx, cz)
            m.addTaperedBox(MatId.CHIMNEY_BRICK, cx, cy - 0.15f, cz, 2.35f, 2.35f, 1.75f, 1.75f, 4.4f, 0.92f, 0.86f, 0.82f, 0.45f, CustomWorldMat.SMELTER_BRICK)
            m.addTaperedBox(MatId.CHIMNEY_BRICK, cx, cy + 4.25f, cz, 1.65f, 1.65f, 1.18f, 1.18f, 7.8f, 0.90f, 0.84f, 0.80f, 0.45f, CustomWorldMat.SMELTER_BRICK)
            for (bandY in floatArrayOf(5.8f, 8.2f, 10.6f)) {
                val bw = 1.62f - (bandY - 4.2f) * 0.055f
                m.addBox(MatId.CANVAS_COLOR, cx, cy + bandY, cz, bw + 0.12f, 0.16f, bw + 0.12f, 0.24f, 0.26f, 0.30f, 0.8f, CustomWorldMat.SMELTER_IRON)
            }
            m.addBox(MatId.STONE_LIGHT, cx, cy + 12.05f, cz, 1.46f, 0.24f, 1.46f, 0.90f, 0.88f, 0.84f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
        }

        // Hanging Guild Signboard on East Wall + Crimson Armory Banners
        m.addBeam(MatId.CANVAS_COLOR, bx + hw, by + 3.45f, bz + 0.2f, bx + hw + 1.55f, by + 3.45f, bz + 0.2f, 0.032f, 0.026f, 5, 0.24f, 0.26f, 0.30f, CustomWorldMat.SMELTER_IRON)
        m.addHeraldicShield(bx + hw + 0.92f, by + 2.52f, bz + 0.2f, yawRad = 0f, fr = 0.84f, fg = 0.18f, fb = 0.20f)
        m.addShadowQuad(bx, bz, hw + 2.4f, hd + 1.8f, 0.56f)
    }

    private fun buildOpenAirPlateForge(m: ArsenalMeshBuilder) {
        val fx = -11.4f; val fz = 7.4f
        val hw = 6.2f; val hd = 4.6f
        val fy = m.gy(fx, fz)

        // Raised soot-darkened heavy stone forge floor
        m.addBox(MatId.STONE_LIGHT, fx, fy - 0.10f, fz, hw * 2f + 0.4f, 0.24f, hd * 2f + 0.4f, 0.72f, 0.70f, 0.68f, 0.40f, CustomWorldMat.FORTRESS_PLINTH)

        // Open timber-posted smithing canopy (6 stout oak posts + sloped slate roof) so forge work is 100% visible!
        val postH = 3.55f
        for (px in floatArrayOf(fx - hw + 0.35f, fx, fx + hw - 0.35f)) {
            for (pz in floatArrayOf(fz - hd + 0.35f, fz + hd - 0.35f)) {
                val py = m.gy(px, pz)
                m.addBox(MatId.STONE_LIGHT, px, py + 0.10f, pz, 0.52f, 0.42f, 0.52f, 0.88f, 0.86f, 0.82f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
                m.addBox(MatId.TIMBER_DARK, px, py + 0.52f, pz, 0.30f, postH - 0.38f, 0.30f, 0.40f, 0.28f, 0.18f, 0.6f)
            }
        }
        val rEave = fy + postH + 0.14f; val rPeak = rEave + 2.15f
        m.addQuad(MatId.ROOF_SLATE, fx - hw - 0.45f, rEave, fz + hd + 0.55f, fx + hw + 0.45f, rEave, fz + hd + 0.55f, fx + hw + 0.45f, rPeak, fz - hd - 0.35f, fx - hw - 0.45f, rPeak, fz - hd - 0.35f, 0f, 0f, 5.2f, 3.2f, 0.86f, 0.88f, 0.94f, CustomWorldMat.PALACE_MANSARD)

        // 2 Brick-and-Iron Blacksmith Hearths with Glowing Coal Beds + Hoods + Leather Bellows!
        for (hx in floatArrayOf(fx - 3.2f, fx + 2.8f)) {
            val hz = fz - 2.35f
            val hy = fy + 0.14f
            m.addBox(MatId.CHIMNEY_BRICK, hx, hy, hz, 2.55f, 1.08f, 1.85f, 0.90f, 0.82f, 0.78f, 0.50f, CustomWorldMat.SMELTER_BRICK)
            // Recessed glowing forge coal bed (strictly inside hearth firepit!)
            m.addBox(MatId.CANVAS_COLOR, hx, hy + 1.02f, hz + 0.08f, 1.55f, 0.14f, 1.08f, 1.0f, 0.72f, 0.24f, 0.8f, CustomWorldMat.SMELTER_MOLTEN)
            // Tapered forged-iron smoke hood & chimney stack piercing roof
            m.addTaperedBox(MatId.CANVAS_COLOR, hx, hy + 1.95f, hz, 2.35f, 1.65f, 0.85f, 0.85f, 1.55f, 0.24f, 0.26f, 0.30f, 0.6f, CustomWorldMat.SMELTER_IRON)
            m.addCylinder(MatId.CANVAS_COLOR, hx, hy + 3.45f, hz, 0.42f, 0.36f, 3.25f, 8, 0.24f, 0.26f, 0.30f, CustomWorldMat.SMELTER_IRON)
            // Twin oak-and-leather blacksmith bellows angled into the side of the hearth!
            m.addRotatedBox(MatId.TIMBER_BARN, hx + 1.55f, hy + 0.92f, hz, 0.92f, 0.28f, 0.62f, -0.22f, 0.54f, 0.36f, 0.22f, 0.7f)
            m.addBeam(MatId.CANVAS_COLOR, hx + 1.15f, hy + 1.04f, hz, hx + 0.75f, hy + 1.04f, hz, 0.055f, 0.032f, 5, 0.26f, 0.28f, 0.32f, CustomWorldMat.SMELTER_IRON)
        }

        // 3 Horned Blacksmith Anvils on Oak Stumps with glowing steel breastplates being hammered!
        m.addHornedAnvilOnStump(fx - 3.3f, fy + 0.14f, fz + 0.95f, glowingWorkpiece = true)
        m.addHornedAnvilOnStump(fx - 0.1f, fy + 0.14f, fz + 1.35f, glowingWorkpiece = true)
        m.addHornedAnvilOnStump(fx + 3.1f, fy + 0.14f, fz + 0.95f, glowingWorkpiece = false)

        // Stone Quenching Water Trough with shimmering live animated water (addWaterQuad)!
        val qtX = fx - 0.2f; val qtZ = fz - 1.95f; val qtY = fy + 0.14f
        m.addBox(MatId.STONE_LIGHT, qtX, qtY, qtZ - 0.56f, 2.35f, 0.82f, 0.22f, 0.88f, 0.86f, 0.83f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
        m.addBox(MatId.STONE_LIGHT, qtX, qtY, qtZ + 0.56f, 2.35f, 0.82f, 0.22f, 0.88f, 0.86f, 0.83f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
        m.addBox(MatId.STONE_LIGHT, qtX - 1.08f, qtY, qtZ, 0.22f, 0.82f, 1.02f, 0.86f, 0.84f, 0.81f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
        m.addBox(MatId.STONE_LIGHT, qtX + 1.08f, qtY, qtZ, 0.22f, 0.82f, 1.02f, 0.86f, 0.84f, 0.81f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
        m.addWaterQuad(qtX, qtY + 0.68f, qtZ, 0.96f, 0.44f)

        // Treadle Sandstone Armor-Polishing Grinding Wheel (East end of forge shed)
        val grX = fx + 5.15f; val grZ = fz + 2.45f
        m.addBox(MatId.TIMBER_DARK, grX, fy + 0.14f, grZ - 0.34f, 1.15f, 0.88f, 0.14f, 0.44f, 0.30f, 0.19f, 0.7f)
        m.addBox(MatId.TIMBER_DARK, grX, fy + 0.14f, grZ + 0.34f, 1.15f, 0.88f, 0.14f, 0.44f, 0.30f, 0.19f, 0.7f)
        m.addBeam(MatId.STONE_LIGHT, grX, fy + 1.02f, grZ - 0.16f, grX, fy + 1.02f, grZ + 0.16f, 0.48f, 0.48f, 14, 0.84f, 0.78f, 0.64f, capEnds = true)
        m.addBeam(MatId.CANVAS_COLOR, grX, fy + 1.02f, grZ - 0.46f, grX, fy + 1.02f, grZ + 0.46f, 0.036f, 0.036f, 6, 0.28f, 0.30f, 0.34f, CustomWorldMat.SMELTER_IRON, capEnds = true)

        // Stacked Refined Steel Ingots & Coal Bunker beside the forge
        val stX = fx - 5.2f; val stZ = fz + 2.95f
        for (layer in 0..2) {
            for (k in 0..3) {
                m.addBox(MatId.CANVAS_COLOR, stX - 0.45f + k * 0.32f, fy + 0.14f + layer * 0.15f, stZ, 0.24f, 0.13f, 0.68f, 0.64f, 0.68f, 0.74f, 0.8f, CustomWorldMat.SMELTER_IRON)
            }
        }
        m.addShadowQuad(fx, fz, hw + 1.2f, hd + 1.2f, 0.50f)
    }

    private fun buildRoyalArmorShowcasePavilion(m: ArsenalMeshBuilder) {
        val px = 9.8f; val pz = -7.6f
        val hw = 6.2f; val hd = 4.4f
        val py = m.gy(px, pz)

        // Raised Royal Limestone Inspection Dais
        m.addBox(MatId.STONE_LIGHT, px, py - 0.08f, pz, hw * 2f, 0.36f, hd * 2f, 0.96f, 0.94f, 0.89f, 0.45f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.STONE_LIGHT, px, py + 0.28f, pz + hd + 0.35f, 4.2f, 0.18f, 0.72f, 0.94f, 0.91f, 0.86f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)

        // Ornate Timber Columns & Crimson-Gold Velvet Pavilion Canopy (RALLY_VELVET_DAMASK + PALACE_GOLD!)
        val cH = 3.55f
        for (cx in floatArrayOf(px - hw + 0.42f, px, px + hw - 0.42f)) {
            for (cz in floatArrayOf(pz - hd + 0.42f, pz + hd - 0.42f)) {
                m.addCylinder(MatId.STONE_LIGHT, cx, py + 0.28f, cz, 0.30f, 0.24f, 0.48f, 8, 0.96f, 0.94f, 0.90f, CustomWorldMat.PALACE_LIMESTONE)
                m.addCylinder(MatId.TIMBER_DARK, cx, py + 0.76f, cz, 0.16f, 0.15f, cH - 0.48f, 8, 0.42f, 0.28f, 0.18f)
                m.addCylinder(MatId.CANVAS_COLOR, cx, py + cH + 0.14f, cz, 0.24f, 0.26f, 0.16f, 8, 0.94f, 0.78f, 0.30f, CustomWorldMat.PALACE_GOLD)
            }
        }
        val rY = py + cH + 0.30f; val topY = rY + 2.05f
        // Steep crimson damask hipped pavilion roof with golden cornice trim & crown spire!
        m.addTaperedBox(MatId.CANVAS_COLOR, px, rY, pz, hw * 2f + 0.75f, hd * 2f + 0.75f, 2.2f, 1.4f, 2.05f, 0.84f, 0.18f, 0.22f, 0.45f, CustomWorldMat.RALLY_VELVET_DAMASK)
        m.addBox(MatId.CANVAS_COLOR, px, rY - 0.12f, pz, hw * 2f + 0.82f, 0.16f, hd * 2f + 0.82f, 0.96f, 0.80f, 0.30f, 0.6f, CustomWorldMat.PALACE_GOLD)
        m.addCone(MatId.CANVAS_COLOR, px, topY, pz, 0.24f, 0.95f, 8, 0.96f, 0.80f, 0.30f, CustomWorldMat.PALACE_GOLD)

        // 6 Ultra-Detailed Full-Plate Knight Armor Mannequins on Display!
        val standY = py + 0.28f
        val plumes = arrayOf(
            floatArrayOf(0.88f, 0.16f, 0.18f), floatArrayOf(0.18f, 0.38f, 0.84f),
            floatArrayOf(0.96f, 0.78f, 0.18f), floatArrayOf(0.18f, 0.64f, 0.34f),
            floatArrayOf(0.88f, 0.16f, 0.18f), floatArrayOf(0.96f, 0.94f, 0.90f)
        )
        for (i in 0 until 6) {
            val col = i % 3; val row = i / 3
            val ax = px - 3.6f + col * 3.6f
            val az = pz - 1.65f + row * 3.15f
            val p = plumes[i]
            m.addFullPlateArmorStand(ax, standY, az, facingYaw = 0f, plumeR = p[0], plumeG = p[1], plumeB = p[2], gildedTrim = i % 2 == 0)
        }

        // Oak Heraldic Shield Rack along North Back Wall of Pavilion (5 Painted Heater Shields!)
        val rackZ = pz - hd + 0.78f
        m.addBox(MatId.TIMBER_DARK, px, standY, rackZ, 8.2f, 0.18f, 0.56f, 0.44f, 0.30f, 0.19f, 0.6f)
        m.addBox(MatId.TIMBER_DARK, px, standY + 0.85f, rackZ - 0.14f, 8.2f, 0.14f, 0.16f, 0.44f, 0.30f, 0.19f, 0.6f)
        val shieldColors = arrayOf(
            floatArrayOf(0.82f, 0.16f, 0.18f), floatArrayOf(0.18f, 0.36f, 0.78f),
            floatArrayOf(0.20f, 0.56f, 0.28f), floatArrayOf(0.76f, 0.24f, 0.48f),
            floatArrayOf(0.24f, 0.26f, 0.34f)
        )
        for (s in shieldColors.indices) {
            val sx = px - 3.2f + s * 1.6f
            val c = shieldColors[s]
            m.addHeraldicShield(sx, standY + 0.18f, rackZ + 0.12f, yawRad = 0f, fr = c[0], fg = c[1], fb = c[2])
        }

        // Hanging frosted-glass lanterns under the showcase pavilion eaves
        for (lx in floatArrayOf(px - 3.2f, px + 3.2f)) {
            m.addWroughtIronLantern(lx, rY - 0.62f, pz + hd - 0.42f, scale = 0.74f, warmTint = true)
        }
        m.addShadowQuad(px, pz, hw + 1.2f, hd + 1.2f, 0.48f)
    }

    private fun buildMilitaryArmorWagonAndTrees(m: ArsenalMeshBuilder) {
        // Authentic 4-Wheeled European Military Armor Delivery Wagon in SE Courtyard!
        val wx = 9.2f; val wz = 8.4f
        val deckY = m.addEuropeanCargoWagonChassis(wx, wz, blanketR = 0.76f, blanketG = 0.18f, blanketB = 0.20f)

        // Iron-bound oak armor crates + strapped gleaming steel breastplates + shields + oil cask!
        m.addBox(MatId.TIMBER_BARN, wx - 1.02f, deckY, wz - 0.36f, 1.05f, 0.66f, 0.72f, 0.70f, 0.52f, 0.32f, 0.7f)
        m.addBox(MatId.CANVAS_COLOR, wx - 1.02f, deckY + 0.66f, wz - 0.36f, 1.09f, 0.06f, 0.76f, 0.26f, 0.28f, 0.32f, 0.8f, CustomWorldMat.SMELTER_IRON)
        m.addBox(MatId.TIMBER_BARN, wx - 1.02f, deckY, wz + 0.38f, 1.05f, 0.66f, 0.72f, 0.68f, 0.50f, 0.30f, 0.7f)
        m.addBox(MatId.CANVAS_COLOR, wx - 1.02f, deckY + 0.66f, wz + 0.38f, 1.09f, 0.06f, 0.76f, 0.26f, 0.28f, 0.32f, 0.8f, CustomWorldMat.SMELTER_IRON)
        // Finished steel cuirasses & knight helmets stacked atop the crates!
        m.addCylinder(MatId.CANVAS_COLOR, wx - 1.02f, deckY + 0.72f, wz - 0.34f, 0.20f, 0.26f, 0.48f, 8, 0.84f, 0.88f, 0.93f, CustomWorldMat.SMELTER_IRON)
        m.addSphere(MatId.CANVAS_COLOR, wx - 1.02f, deckY + 0.88f, wz + 0.38f, 0.18f, 0.20f, 0.18f, 4, 7, 0.86f, 0.90f, 0.95f, CustomWorldMat.SMELTER_IRON)
        // Upright stacked heater shields & quenching oil barrel in forward cargo bay
        m.addHeraldicShield(wx + 0.24f, deckY + 0.08f, wz - 0.36f, yawRad = 0.25f, fr = 0.82f, fg = 0.16f, fb = 0.18f)
        m.addHeraldicShield(wx + 0.44f, deckY + 0.08f, wz - 0.20f, yawRad = 0.25f, fr = 0.18f, fg = 0.36f, fb = 0.78f)
        m.addCylinder(MatId.TIMBER_BARN, wx + 0.26f, deckY, wz + 0.36f, 0.30f, 0.32f, 0.78f, 10, 0.56f, 0.38f, 0.22f)
        m.addCylinder(MatId.CANVAS_COLOR, wx + 0.26f, deckY + 0.18f, wz + 0.36f, 0.32f, 0.32f, 0.05f, 10, 0.26f, 0.28f, 0.32f, CustomWorldMat.SMELTER_IRON, capTop = false)
        m.addCylinder(MatId.CANVAS_COLOR, wx + 0.26f, deckY + 0.62f, wz + 0.36f, 0.33f, 0.33f, 0.05f, 10, 0.26f, 0.28f, 0.32f, CustomWorldMat.SMELTER_IRON, capTop = false)

        // Living Alpha-Cutout European Oak Trees (MatId.TREE_LEAVES + CustomWorldMat.NONE) framing the estate!
        m.addLivingOakTree(-17.8f, -13.6f, scale = 0.92f, seed = 11)
        m.addLivingOakTree(17.6f, -13.4f, scale = 0.96f, seed = 23)
        m.addLivingOakTree(17.4f, 13.2f, scale = 0.88f, seed = 37)
        m.addLivingOakTree(-17.6f, 13.8f, scale = 0.85f, seed = 49)
    }

    /** 60fps Animated Master Armorer Mesh (leather blacksmith apron, cap, forging hammer & gleaming steel shield!). */
    fun buildArmorWorkerUnitMesh(): ArmorWorkerUnitMesh {
        val body = WorldTextileCommon.WorkerVertBuf()
        val coat = WorldTextileCommon.WorkerVertBuf()
        val prop = WorldTextileCommon.WorkerVertBuf()

        // Heavy iron-toed work boots & dark trousers
        body.addBox(-0.11f, 0.00f, 0.02f, 0.14f, 0.24f, 0.23f, 0.24f, 0.18f, 0.14f)
        body.addBox(0.11f, 0.00f, 0.02f, 0.14f, 0.24f, 0.23f, 0.24f, 0.18f, 0.14f)
        body.addBox(-0.11f, 0.24f, 0.0f, 0.15f, 0.54f, 0.17f, 0.30f, 0.28f, 0.26f)
        body.addBox(0.11f, 0.24f, 0.0f, 0.15f, 0.54f, 0.17f, 0.30f, 0.28f, 0.26f)
        // Thick fireproof brown leather armorer's apron & heavy belt
        body.addBox(0.0f, 0.42f, 0.145f, 0.34f, 0.78f, 0.05f, 0.42f, 0.26f, 0.15f)
        body.addBox(0.0f, 0.74f, 0.0f, 0.44f, 0.09f, 0.30f, 0.28f, 0.18f, 0.12f)
        // Muscular forearms, neck, head & dark leather smith's cap
        body.addBox(-0.24f, 0.88f, 0.14f, 0.10f, 0.10f, 0.26f, 0.90f, 0.72f, 0.58f)
        body.addBox(0.24f, 0.92f, 0.16f, 0.10f, 0.10f, 0.28f, 0.90f, 0.72f, 0.58f)
        body.addBox(0.0f, 1.38f, 0.0f, 0.13f, 0.09f, 0.13f, 0.90f, 0.72f, 0.58f)
        body.addBox(0.0f, 1.46f, 0.0f, 0.22f, 0.23f, 0.22f, 0.92f, 0.74f, 0.60f)
        body.addBox(0.0f, 1.66f, -0.01f, 0.25f, 0.10f, 0.25f, 0.26f, 0.20f, 0.16f)

        // Dynamically tinted craftsman linen tunic & rolled sleeves
        coat.addBox(0.0f, 0.80f, 0.0f, 0.42f, 0.58f, 0.28f, 1.0f, 1.0f, 1.0f)
        coat.addBox(-0.26f, 0.96f, 0.02f, 0.13f, 0.36f, 0.15f, 0.94f, 0.94f, 0.94f)
        coat.addBox(0.26f, 0.96f, 0.02f, 0.13f, 0.36f, 0.15f, 0.94f, 0.94f, 0.94f)

        // Right hand blacksmith forging hammer + left hand gleaming steel breastplate/heater shield!
        prop.addBox(0.26f, 0.94f, 0.32f, 0.05f, 0.42f, 0.05f, 0.58f, 0.38f, 0.20f)
        prop.addBox(0.26f, 1.34f, 0.34f, 0.10f, 0.10f, 0.22f, 0.36f, 0.39f, 0.44f)
        prop.addBox(-0.22f, 0.76f, 0.32f, 0.36f, 0.48f, 0.06f, 0.84f, 0.88f, 0.94f)
        prop.addBox(-0.22f, 0.98f, 0.36f, 0.09f, 0.09f, 0.04f, 0.96f, 0.78f, 0.28f)

        return ArmorWorkerUnitMesh(body.toArray(), coat.toArray(), prop.toArray())
    }

    fun buildArmorWorkerActors(): List<ArmorWorkerActor> = listOf(
        // 3 Master Plate-Smiths hammering at the 3 horned anvils under the open-air forge canopy
        ArmorWorkerActor(ArmorWorkerRole.PLATE_SMITH, -14.7f, 9.2f, 3.14f, 0.74f, 0.26f, 0.22f, 0.2f, 0),
        ArmorWorkerActor(ArmorWorkerRole.PLATE_SMITH, -11.5f, 9.6f, 3.14f, 0.84f, 0.78f, 0.68f, 1.4f, 0),
        ArmorWorkerActor(ArmorWorkerRole.PLATE_SMITH, -8.3f, 9.2f, 3.14f, 0.34f, 0.42f, 0.56f, 2.7f, 0),
        // 3 Armor Polishers & Inspectors tending the 6 full-plate armor stands & grinding wheel
        ArmorWorkerActor(ArmorWorkerRole.ARMOR_POLISHER, 6.2f, -4.6f, 3.14f, 0.26f, 0.44f, 0.68f, 0.9f, 0),
        ArmorWorkerActor(ArmorWorkerRole.ARMOR_POLISHER, 11.6f, -4.6f, 3.14f, 0.76f, 0.22f, 0.26f, 2.1f, 0),
        ArmorWorkerActor(ArmorWorkerRole.ARMOR_POLISHER, -5.4f, 10.2f, -1.57f, 0.62f, 0.50f, 0.34f, 3.4f, 0),
        // 2 Armor Porters hauling finished steel cuirasses from forge to showcase pavilion & supply wagon
        ArmorWorkerActor(ArmorWorkerRole.ARMOR_PORTER, 0f, 0f, 0f, 0.52f, 0.32f, 0.26f, 0.0f, 0),
        ArmorWorkerActor(ArmorWorkerRole.ARMOR_PORTER, 0f, 0f, 0f, 0.32f, 0.48f, 0.44f, 2.4f, 1)
    )
}
