package com.example.anno3d

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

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
 * Distinct Architectural Form #3: Flemish Red-Brick Longitudinal Polearm Basilica & Pike Cloister ("아노 장창 제작소").
 *
 * Designed specifically around the craft of turning 5-meter ash pike shafts & forging steel halberds:
 *  - Perimeter: Warm Flemish red-brick dwarf walls with white limestone coping, iron spear-picket
 *    railings, and iconic Dutch Crow-Stepped Red-Brick East & South Guild Gate Gables
 *  - Full North Span Hero Landmark (-13.8..+13.8, z = -9.8): A single sweeping 27.6-meter-long
 *    narrow Flemish Red-Brick Basilica Hall with stepped crow-step gables at East & West ends,
 *    navy-blue slate lower aisles, full-length raised Glazed Clerestory Daylight Monitor Roof
 *    (realistic sky-reflective casement windows, ZERO SMELTER_MOLTEN), and a slender central
 *    Spear-Spire Belfry crowned by a giant 3.8m gilded halberd finial
 *  - SW Sector (-11.4, +8.6): Exposed 7.4-meter Pivoting Heavy Oak Log-Derrick Crane hoisting a
 *    6-meter seasoned ash log over timber cribs, horizontal 5.2m shaft-planing lathe bench,
 *    brick spearhead hearth (molten glow strictly inside recessed firebox), twin horned anvils,
 *    and live stone quenching canal
 *  - SE Sector (+11.0, +8.4): Open Semicircular Stepped Stone Pike-Forest Cloister displaying a
 *    sweeping angled phalanx fan of 24 gleaming 3D pikes & gilded winged halberds under arched
 *    royal-navy & gold guild standards + Long-Bed Pike Haulage Wagon (+1.2, +10.0) + 4 living Oaks
 */
object WorldPikeWorkshopBuilder {

    fun buildPikeWorkshop(): WorldArsenalMeshData {
        val m = ArsenalMeshBuilder(WorldGeography.PIKE_WORKSHOP_X, WorldGeography.PIKE_WORKSHOP_Z)
        buildCourtyardAndFlemishWalls(m)
        buildLongitudinalPolearmBasilica(m)
        buildLogDerrickAndSpearheadYard(m)
        buildSemicircularPikeCloister(m)
        buildPikeWagonAndLivingOaks(m)
        return m.build()
    }

    private fun buildCourtyardAndFlemishWalls(m: ArsenalMeshBuilder) {
        // Warm Flemish brick-bordered cobblestone yard + central wide East-West pike-turning avenue
        m.addTerrainPavingQuad(MatId.STONE_LIGHT, -20.4f, -16.4f, 20.4f, 16.4f, 0.055f, 0.25f, 0.88f, 0.85f, 0.82f, CustomWorldMat.MARKET_COBBLESTONE, subX = 8, subZ = 7)
        // Broad East-West Flagstone Spine connecting East Gate to West Crane Yard in front of the 28m Basilica
        m.addTerrainPavingQuad(MatId.STONE_LIGHT, -17.6f, -4.6f, 20.4f, 2.4f, 0.088f, 0.24f, 0.94f, 0.92f, 0.88f, CustomWorldMat.FORTRESS_ASHLAR, subX = 7, subZ = 2)
        // South Gate Avenue meeting central spine
        m.addTerrainPavingQuad(MatId.STONE_LIGHT, -2.8f, 1.8f, 2.8f, 16.4f, 0.088f, 0.26f, 0.93f, 0.91f, 0.87f, CustomWorldMat.FORTRESS_ASHLAR, subX = 2, subZ = 4)
        // SE Parade Mosaic Apron beneath the Semicircular Pike-Forest Cloister
        m.addTerrainPavingQuad(MatId.STONE_LIGHT, 4.4f, 2.8f, 17.6f, 14.2f, 0.095f, 0.20f, 0.95f, 0.93f, 0.89f, CustomWorldMat.RALLY_PARADE_MOSAIC, subX = 4, subZ = 4)

        // Central Royal Navy & Limestone Compass-Rose Plaque along the Basilica Axis
        val cy0 = m.gy(0f, -1.0f)
        m.addCylinder(MatId.STONE_LIGHT, 0f, cy0 + 0.05f, -1.0f, 2.30f, 2.22f, 0.09f, 12, 0.92f, 0.90f, 0.86f, CustomWorldMat.PALACE_LIMESTONE)
        m.addCylinder(MatId.CANVAS_COLOR, 0f, cy0 + 0.13f, -1.0f, 1.45f, 1.40f, 0.045f, 12, 0.15f, 0.30f, 0.60f, CustomWorldMat.RALLY_VELVET_DAMASK)
        m.addCylinder(MatId.CANVAS_COLOR, 0f, cy0 + 0.17f, -1.0f, 0.42f, 0.36f, 0.04f, 8, 0.94f, 0.78f, 0.30f, CustomWorldMat.PALACE_GOLD)

        fun addBrickWallSegZ(x0: Float, x1: Float, lz: Float) {
            val len = x1 - x0
            if (len < 0.8f) return
            val cx = (x0 + x1) * 0.5f
            val y = m.gy(cx, lz)
            m.addBox(MatId.WALL_BRICK, cx, y - 0.12f, lz, len, 1.06f, 0.52f, 0.84f, 0.46f, 0.34f, 0.45f, CustomWorldMat.MARKET_BRICK)
            m.addBox(MatId.STONE_LIGHT, cx, y + 0.94f, lz, len + 0.08f, 0.14f, 0.62f, 0.96f, 0.94f, 0.90f, 0.50f, CustomWorldMat.PALACE_LIMESTONE)
            m.addBox(MatId.CANVAS_COLOR, cx, y + 1.62f, lz, len, 0.052f, 0.052f, 0.22f, 0.25f, 0.30f, 0.8f, CustomWorldMat.SMELTER_IRON)
            val pickets = (len / 0.95f).toInt().coerceAtLeast(2)
            for (i in 1 until pickets) {
                val px = x0 + len * (i.toFloat() / pickets)
                val py = m.gy(px, lz)
                m.addCylinder(MatId.CANVAS_COLOR, px, py + 1.06f, lz, 0.020f, 0.014f, 0.76f, 4, 0.22f, 0.25f, 0.30f, CustomWorldMat.SMELTER_IRON)
                m.addCone(MatId.CANVAS_COLOR, px, py + 1.82f, lz, 0.042f, 0.15f, 4, 0.92f, 0.76f, 0.28f, CustomWorldMat.PALACE_GOLD)
            }
        }

        fun addBrickWallSegX(lx: Float, z0: Float, z1: Float) {
            val len = z1 - z0
            if (len < 0.8f) return
            val cz = (z0 + z1) * 0.5f
            val y = m.gy(lx, cz)
            m.addBox(MatId.WALL_BRICK, lx, y - 0.12f, cz, 0.52f, 1.06f, len, 0.84f, 0.46f, 0.34f, 0.45f, CustomWorldMat.MARKET_BRICK)
            m.addBox(MatId.STONE_LIGHT, lx, y + 0.94f, cz, 0.62f, 0.14f, len + 0.08f, 0.96f, 0.94f, 0.90f, 0.50f, CustomWorldMat.PALACE_LIMESTONE)
            m.addBox(MatId.CANVAS_COLOR, lx, y + 1.62f, cz, 0.052f, 0.052f, len, 0.22f, 0.25f, 0.30f, 0.8f, CustomWorldMat.SMELTER_IRON)
            val pickets = (len / 0.95f).toInt().coerceAtLeast(2)
            for (i in 1 until pickets) {
                val pz = z0 + len * (i.toFloat() / pickets)
                val py = m.gy(lx, pz)
                m.addCylinder(MatId.CANVAS_COLOR, lx, py + 1.06f, pz, 0.020f, 0.014f, 0.76f, 4, 0.22f, 0.25f, 0.30f, CustomWorldMat.SMELTER_IRON)
                m.addCone(MatId.CANVAS_COLOR, lx, py + 1.82f, pz, 0.042f, 0.15f, 4, 0.92f, 0.76f, 0.28f, CustomWorldMat.PALACE_GOLD)
            }
        }

        // North & West continuous Flemish brick walls; East & South grand crow-stepped guild gates
        addBrickWallSegZ(-20.4f, 20.4f, -16.4f)
        addBrickWallSegX(-20.4f, -16.4f, 16.4f)
        addBrickWallSegZ(-20.4f, -3.1f, 16.4f); addBrickWallSegZ(3.1f, 20.4f, 16.4f)
        addBrickWallSegX(20.4f, -16.4f, -4.1f); addBrickWallSegX(20.4f, 2.1f, 16.4f)

        // Brick corner obelisk piers with limestone bands & warm wrought-iron lanterns
        for (px in floatArrayOf(-20.4f, 20.4f)) {
            for (pz in floatArrayOf(-16.4f, 16.4f)) {
                val y = m.gy(px, pz)
                m.addBox(MatId.WALL_BRICK, px, y - 0.12f, pz, 1.06f, 2.25f, 1.06f, 0.84f, 0.46f, 0.34f, 0.5f, CustomWorldMat.MARKET_BRICK)
                m.addBox(MatId.STONE_LIGHT, px, y + 1.10f, pz, 1.14f, 0.16f, 1.14f, 0.96f, 0.94f, 0.90f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
                m.addTaperedBox(MatId.STONE_LIGHT, px, y + 2.13f, pz, 1.20f, 1.20f, 0.86f, 0.86f, 0.26f, 0.96f, 0.94f, 0.90f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
                m.addWroughtIronLantern(px, y + 2.42f, pz, scale = 0.88f, warmTint = true)
            }
        }

        // East Crow-Stepped Red-Brick Guild Gatehouse (centered at z = -1.0f along the Basilica Spine!)
        val gateEz = -1.0f
        val gyE = m.gy(20.4f, gateEz)
        for (side in floatArrayOf(-3.10f, 3.10f)) {
            val pz = gateEz + side
            val py = m.gy(20.4f, pz)
            m.addBox(MatId.WALL_BRICK, 20.4f, py - 0.14f, pz, 1.22f, 3.95f, 1.22f, 0.84f, 0.46f, 0.34f, 0.45f, CustomWorldMat.MARKET_BRICK)
            m.addBox(MatId.STONE_LIGHT, 20.4f, py + 1.85f, pz, 1.32f, 0.18f, 1.32f, 0.96f, 0.94f, 0.90f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            m.addBox(MatId.STONE_LIGHT, 20.4f, py + 3.80f, pz, 1.38f, 0.22f, 1.38f, 0.96f, 0.94f, 0.90f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            m.addWroughtIronLantern(20.4f, py + 4.08f, pz, scale = 0.92f, warmTint = true)
        }
        // Dutch stepped brick pediment lintel over East Gate + crossed gilded pikes!
        m.addBox(MatId.WALL_BRICK, 20.4f, gyE + 3.82f, gateEz, 0.88f, 0.72f, 7.20f, 0.84f, 0.46f, 0.34f, 0.5f, CustomWorldMat.MARKET_BRICK)
        m.addBox(MatId.WALL_BRICK, 20.4f, gyE + 4.54f, gateEz, 0.82f, 0.62f, 4.80f, 0.82f, 0.44f, 0.32f, 0.5f, CustomWorldMat.MARKET_BRICK)
        m.addBox(MatId.WALL_BRICK, 20.4f, gyE + 5.16f, gateEz, 0.76f, 0.58f, 2.40f, 0.80f, 0.42f, 0.30f, 0.5f, CustomWorldMat.MARKET_BRICK)
        m.addBox(MatId.STONE_LIGHT, 20.4f, gyE + 5.74f, gateEz, 0.90f, 0.16f, 2.60f, 0.96f, 0.94f, 0.90f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBeam(MatId.CANVAS_COLOR, 20.88f, gyE + 4.10f, gateEz - 1.95f, 20.88f, gyE + 6.45f, gateEz + 1.95f, 0.058f, 0.048f, 6, 0.95f, 0.80f, 0.30f, CustomWorldMat.PALACE_GOLD, capEnds = true)
        m.addBeam(MatId.CANVAS_COLOR, 20.88f, gyE + 4.10f, gateEz + 1.95f, 20.88f, gyE + 6.45f, gateEz - 1.95f, 0.058f, 0.048f, 6, 0.95f, 0.80f, 0.30f, CustomWorldMat.PALACE_GOLD, capEnds = true)

        // South Crow-Stepped Red-Brick Guild Gatehouse (x = 0, z = +16.4)
        val gyS = m.gy(0f, 16.4f)
        for (side in floatArrayOf(-3.10f, 3.10f)) {
            val py = m.gy(side, 16.4f)
            m.addBox(MatId.WALL_BRICK, side, py - 0.14f, 16.4f, 1.22f, 3.85f, 1.22f, 0.84f, 0.46f, 0.34f, 0.45f, CustomWorldMat.MARKET_BRICK)
            m.addBox(MatId.STONE_LIGHT, side, py + 3.70f, 16.4f, 1.36f, 0.22f, 1.36f, 0.96f, 0.94f, 0.90f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            m.addWroughtIronLantern(side, py + 3.98f, 16.4f, scale = 0.88f, warmTint = true)
        }
        m.addBox(MatId.WALL_BRICK, 0f, gyS + 3.72f, 16.4f, 7.20f, 0.68f, 0.86f, 0.84f, 0.46f, 0.34f, 0.5f, CustomWorldMat.MARKET_BRICK)
        m.addBox(MatId.WALL_BRICK, 0f, gyS + 4.40f, 16.4f, 4.60f, 0.58f, 0.80f, 0.82f, 0.44f, 0.32f, 0.5f, CustomWorldMat.MARKET_BRICK)
        m.addBox(MatId.WALL_BRICK, 0f, gyS + 4.98f, 16.4f, 2.20f, 0.54f, 0.74f, 0.80f, 0.42f, 0.30f, 0.5f, CustomWorldMat.MARKET_BRICK)
        m.addBox(MatId.STONE_LIGHT, 0f, gyS + 5.52f, 16.4f, 2.40f, 0.16f, 0.88f, 0.96f, 0.94f, 0.90f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        m.addHeraldicShield(0f, gyS + 4.45f, 16.92f, 0f, 0.16f, 0.32f, 0.64f)
    }

    /**
     * HERO LANDMARK: 27.6-Meter Longitudinal Flemish Red-Brick Polearm Basilica Hall with
     * Dutch Crow-Stepped Gables, Full-Length Raised Clerestory Daylight Monitor & Central Spear-Spire Belfry!
     */
    private fun buildLongitudinalPolearmBasilica(m: ArsenalMeshBuilder) {
        val bx = 0.0f
        val bz = -10.2f
        val hw = 13.8f // 27.6m wide east-to-west nave — unmistakably linear & longitudinal!
        val hd = 3.75f // 7.5m deep north-to-south (south face at z = -6.45, leaving a wide sunny spine!)
        val by = m.gy(bx, bz)
        val plinthH = 0.82f
        val wallH = 4.35f
        val eaveY = by + plinthH + wallH

        // Dressed ashlar plinth + long Flemish red-brick basilica body
        m.addBox(MatId.STONE_LIGHT, bx, by - 0.18f, bz, hw * 2f + 0.55f, plinthH + 0.18f, hd * 2f + 0.55f, 0.86f, 0.84f, 0.80f, 0.45f, CustomWorldMat.FORTRESS_ASHLAR)
        m.addBox(MatId.WALL_BRICK, bx, by + plinthH, bz, hw * 2f, wallH, hd * 2f, 0.85f, 0.46f, 0.34f, 0.45f, CustomWorldMat.MARKET_BRICK)
        // White limestone stringcourse & cornice bands running the entire 27.6m length
        m.addBox(MatId.STONE_LIGHT, bx, by + plinthH + 0.02f, bz, hw * 2f + 0.24f, 0.18f, hd * 2f + 0.24f, 0.96f, 0.94f, 0.90f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.STONE_LIGHT, bx, eaveY - 0.22f, bz, hw * 2f + 0.30f, 0.24f, hd * 2f + 0.30f, 0.96f, 0.94f, 0.90f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)

        // 7 rhythmic vertical brick pilaster buttresses with limestone quoins dividing the South & North facades into 6 bays
        for (i in 0..6) {
            val px = bx - hw + i * (hw * 2f / 6f)
            for (sz in floatArrayOf(bz + hd + 0.08f, bz - hd - 0.08f)) {
                m.addBox(MatId.WALL_BRICK, px, by + plinthH, sz, 0.54f, wallH, 0.30f, 0.78f, 0.40f, 0.29f, 0.5f, CustomWorldMat.MARKET_BRICK)
                m.addBox(MatId.STONE_LIGHT, px, by + plinthH + wallH * 0.48f, sz, 0.62f, 0.20f, 0.36f, 0.96f, 0.94f, 0.90f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            }
        }

        // Tall central arched Limestone Portal Doorway facing South (x = 0, z = bz + hd) + twin wrought-iron lanterns
        val southZ = bz + hd
        m.addBox(MatId.STONE_LIGHT, bx, by + plinthH, southZ + 0.26f, 3.60f, 3.90f, 0.56f, 0.95f, 0.93f, 0.89f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.TIMBER_DARK, bx, by + plinthH, southZ + 0.38f, 2.40f, 3.20f, 0.44f, 0.36f, 0.23f, 0.14f, 0.65f)
        m.addBox(MatId.STONE_LIGHT, bx, by - 0.04f, southZ + 0.95f, 3.85f, 0.46f, 1.35f, 0.90f, 0.88f, 0.84f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.STONE_LIGHT, bx, by + 0.42f, southZ + 0.62f, 3.55f, 0.40f, 0.72f, 0.94f, 0.92f, 0.88f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        m.addHeraldicShield(bx, by + plinthH + 3.45f, southZ + 0.60f, 0f, 0.15f, 0.32f, 0.64f)
        for (side in floatArrayOf(-2.05f, 2.05f)) {
            m.addWroughtIronLantern(bx + side, by + plinthH + 2.65f, southZ + 0.46f, scale = 0.78f, warmTint = true)
            // Royal Navy & Gold vertical guild banners flanking the portal
            m.addBox(MatId.CANVAS_COLOR, bx + side * 1.48f, by + plinthH + 1.30f, southZ + 0.18f, 0.95f, 2.55f, 0.06f, 0.15f, 0.32f, 0.64f, 0.8f, CustomWorldMat.RALLY_VELVET_DAMASK)
            m.addBox(MatId.CANVAS_COLOR, bx + side * 1.48f, by + plinthH + 3.84f, southZ + 0.20f, 1.12f, 0.10f, 0.10f, 0.94f, 0.78f, 0.30f, 0.85f, CustomWorldMat.PALACE_GOLD)
        }

        // Realistic sky-reflective 6-pane Casement Windows along all 6 South & North bays (ZERO SMELTER_MOLTEN!)
        val bayCenters = floatArrayOf(-11.5f, -6.9f, -2.3f, 2.3f, 6.9f, 11.5f)
        for ((idx, wx) in bayCenters.withIndex()) {
            // Skip center bays where portal sits on south wall? No, portal is x = -1.8..+1.8, so -2.3 and +2.3 are clear if we shift them to -3.0/+3.0 or skip 2/3.
            val southWx = when (idx) {
                2 -> -4.2f
                3 -> 4.2f
                else -> wx
            }
            if (idx != 2 && idx != 3) {
                m.addCasementWindowZ(bx + southWx, by + plinthH + 2.20f, southZ + 0.04f, 1.55f, 2.30f, facingSouth = true, ironGrille = false, withShutters = false)
            }
            m.addCasementWindowZ(bx + wx, by + plinthH + 2.20f, bz - hd - 0.04f, 1.55f, 2.30f, facingSouth = false, ironGrille = false, withShutters = false)
        }
        // End-wall casement windows on East & West Flemish gables
        for (dz in floatArrayOf(-1.55f, 1.55f)) {
            m.addCasementWindowX(bx + hw + 0.04f, by + plinthH + 2.22f, bz + dz, 1.35f, 2.15f, facingEast = true, ironGrille = false)
            m.addCasementWindowX(bx - hw - 0.04f, by + plinthH + 2.22f, bz + dz, 1.35f, 2.15f, facingEast = false, ironGrille = false)
        }

        // Lower Navy-Blue Slate Pitched Basilica Roof Aisles sloping up to the Raised Clerestory Monitor!
        val monHalfD = 1.55f
        val monBaseY = eaveY + 1.55f
        val monH = 1.65f
        val monTopY = monBaseY + monH
        val ridgeY = monTopY + 1.45f
        val ovX = 0.25f // tucked neatly inside the proud crow-stepped brick gables!
        val ovZ = 0.62f

        // South & North lower navy-slate aisle slopes
        m.addQuad(
            MatId.ROOF_SLATE,
            bx - hw + ovX, eaveY - 0.12f, bz + hd + ovZ,
            bx + hw - ovX, eaveY - 0.12f, bz + hd + ovZ,
            bx + hw - ovX, monBaseY, bz + monHalfD,
            bx - hw + ovX, monBaseY, bz + monHalfD,
            0f, 0f, 9.0f, 2.0f, 0.56f, 0.68f, 0.86f, CustomWorldMat.PALACE_MANSARD
        )
        m.addQuad(
            MatId.ROOF_SLATE,
            bx + hw - ovX, eaveY - 0.12f, bz - hd - ovZ,
            bx - hw + ovX, eaveY - 0.12f, bz - hd - ovZ,
            bx - hw + ovX, monBaseY, bz - monHalfD,
            bx + hw - ovX, monBaseY, bz - monHalfD,
            0f, 0f, 9.0f, 2.0f, 0.48f, 0.60f, 0.78f, CustomWorldMat.PALACE_MANSARD
        )

        // RAISED FULL-LENGTH GLAZED CLERESTORY DAYLIGHT MONITOR GALLERY (25.2m long!)
        val monHw = hw - 1.15f
        m.addBox(MatId.WALL_CREAM, bx, monBaseY - 0.15f, bz, monHw * 2f, monH + 0.15f, monHalfD * 2f, 0.94f, 0.91f, 0.85f, 0.5f)
        // 8 rhythmic Clerestory Casement Windows along BOTH South & North monitor walls!
        for (k in 0 until 8) {
            val wx = bx - monHw + 1.55f + k * ((monHw * 2f - 3.10f) / 7f)
            m.addCasementWindowZ(wx, monBaseY + 0.78f, bz + monHalfD + 0.04f, 2.15f, 1.18f, facingSouth = true, ironGrille = false, withShutters = false)
            m.addCasementWindowZ(wx, monBaseY + 0.78f, bz - monHalfD - 0.04f, 2.15f, 1.18f, facingSouth = false, ironGrille = false, withShutters = false)
        }
        // Upper Monitor Navy-Slate Gable Roof + Gilded Ridge Cresting
        m.addQuad(
            MatId.ROOF_SLATE,
            bx - monHw - 0.35f, monTopY - 0.08f, bz + monHalfD + 0.45f,
            bx + monHw + 0.35f, monTopY - 0.08f, bz + monHalfD + 0.45f,
            bx + monHw + 0.35f, ridgeY, bz,
            bx - monHw - 0.35f, ridgeY, bz,
            0f, 0f, 8.5f, 1.6f, 0.62f, 0.74f, 0.92f, CustomWorldMat.PALACE_MANSARD
        )
        m.addQuad(
            MatId.ROOF_SLATE,
            bx + monHw + 0.35f, monTopY - 0.08f, bz - monHalfD - 0.45f,
            bx - monHw - 0.35f, monTopY - 0.08f, bz - monHalfD - 0.45f,
            bx - monHw - 0.35f, ridgeY, bz,
            bx + monHw + 0.35f, ridgeY, bz,
            0f, 0f, 8.5f, 1.6f, 0.54f, 0.66f, 0.84f, CustomWorldMat.PALACE_MANSARD
        )
        m.addBox(MatId.CANVAS_COLOR, bx, ridgeY - 0.05f, bz, monHw * 2f + 0.7f, 0.16f, 0.18f, 0.94f, 0.78f, 0.30f, 0.85f, CustomWorldMat.PALACE_GOLD)

        // ICONIC DUTCH / FLEMISH CROW-STEPPED RED-BRICK END GABLES (West & East ends of the 27.6m nave!)
        val stepDepths = floatArrayOf(7.80f, 6.20f, 4.70f, 3.30f, 2.00f, 0.95f)
        val stepH = 0.86f
        for (endSide in floatArrayOf(-1f, 1f)) {
            val gx = bx + endSide * (hw - 0.18f)
            for ((sIdx, dSpan) in stepDepths.withIndex()) {
                val sy = eaveY - 0.10f + sIdx * stepH
                m.addBox(MatId.WALL_BRICK, gx, sy, bz, 0.64f, stepH + 0.04f, dSpan, 0.84f, 0.45f, 0.33f, 0.45f, CustomWorldMat.MARKET_BRICK)
                // Crisp white limestone coping cap on every stair step!
                m.addBox(MatId.STONE_LIGHT, gx, sy + stepH, bz, 0.78f, 0.12f, dSpan + 0.14f, 0.97f, 0.95f, 0.91f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            }
            // Gilded spear finial crowning each crow-stepped gable apex
            val apexY = eaveY - 0.10f + stepDepths.size * stepH + 0.12f
            m.addCylinder(MatId.CANVAS_COLOR, gx, apexY, bz, 0.05f, 0.03f, 1.45f, 6, 0.95f, 0.80f, 0.30f, CustomWorldMat.PALACE_GOLD)
            m.addCone(MatId.CANVAS_COLOR, gx, apexY + 1.42f, bz, 0.12f, 0.45f, 6, 0.96f, 0.82f, 0.32f, CustomWorldMat.PALACE_GOLD)
        }

        // SLENDER CENTRAL OCTAGONAL SPEAR-SPIRE BELFRY TOWER rising from the Basilica Ridge + 3.8m Giant Gilded Halberd Finial!
        val belBaseY = ridgeY - 0.20f
        m.addBox(MatId.WALL_BRICK, bx, belBaseY, bz, 2.60f, 1.35f, 2.60f, 0.82f, 0.44f, 0.32f, 0.5f, CustomWorldMat.MARKET_BRICK)
        m.addBox(MatId.STONE_LIGHT, bx, belBaseY + 1.35f, bz, 2.86f, 0.20f, 2.86f, 0.96f, 0.94f, 0.90f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        // Open 8-column lantern belfry housing a gleaming bronze guild bell
        val colBaseY = belBaseY + 1.55f
        for (i in 0 until 8) {
            val a = i * (2f * PI.toFloat() / 8f)
            m.addCylinder(MatId.STONE_LIGHT, bx + cos(a) * 1.05f, colBaseY, bz + sin(a) * 1.05f, 0.11f, 0.10f, 1.75f, 6, 0.95f, 0.93f, 0.89f, CustomWorldMat.PALACE_LIMESTONE)
        }
        m.addCone(MatId.CANVAS_COLOR, bx, colBaseY + 0.42f, bz, 0.42f, 0.72f, 10, 0.88f, 0.72f, 0.28f, CustomWorldMat.PALACE_GOLD)
        // Tall needle-sharp Navy-Slate Octagonal Spire + Giant Gilded Halberd Weathervane
        val spireBaseY = colBaseY + 1.75f
        m.addCylinder(MatId.STONE_LIGHT, bx, spireBaseY, bz, 1.32f, 1.28f, 0.24f, 8, 0.96f, 0.94f, 0.90f, CustomWorldMat.PALACE_LIMESTONE)
        m.addCone(MatId.ROOF_SLATE, bx, spireBaseY + 0.22f, bz, 1.24f, 3.65f, 8, 0.54f, 0.68f, 0.88f, CustomWorldMat.PALACE_MANSARD)
        val finY = spireBaseY + 3.85f
        m.addCylinder(MatId.CANVAS_COLOR, bx, finY, bz, 0.055f, 0.035f, 2.15f, 6, 0.96f, 0.82f, 0.30f, CustomWorldMat.PALACE_GOLD)
        m.addCone(MatId.CANVAS_COLOR, bx, finY + 2.10f, bz, 0.14f, 0.75f, 6, 0.98f, 0.86f, 0.36f, CustomWorldMat.PALACE_GOLD)
        // Sculpted gilded halberd axe-blade & rear beak on the spire!
        m.addBox(MatId.CANVAS_COLOR, bx + 0.38f, finY + 1.35f, bz, 0.65f, 0.78f, 0.08f, 0.96f, 0.82f, 0.30f, 0.9f, CustomWorldMat.PALACE_GOLD)
        m.addBeam(MatId.CANVAS_COLOR, bx - 0.04f, finY + 1.65f, bz, bx - 0.62f, finY + 1.35f, bz, 0.10f, 0.02f, 4, 0.96f, 0.82f, 0.30f, CustomWorldMat.PALACE_GOLD, capEnds = true)

        m.addShadowQuad(bx, bz, hw + 1.6f, hd + 1.6f, 0.50f)
    }

    /**
     * SW SECTOR (-11.2, +8.8): Exposed 7.4-Meter Pivoting Timber Log-Derrick Crane hoisting a 6m ash log,
     * 5.2-meter Horizontal Ash-Shaft Planing Bench, Brick Spearhead Forge Hearth, Horned Anvils & Quenching Canal!
     */
    private fun buildLogDerrickAndSpearheadYard(m: ArsenalMeshBuilder) {
        val fx = -11.2f
        val fz = 8.8f
        val fy = m.gy(fx, fz)

        // Stone-flagged industrial timber & smithing apron
        m.addBox(MatId.STONE_LIGHT, fx, fy - 0.12f, fz, 12.8f, 0.28f, 9.8f, 0.84f, 0.82f, 0.78f, 0.45f, CustomWorldMat.FORTRESS_ASHLAR)

        // 1. TOWERING 7.4m PIVOTING OAK TIMBER LOG-DERRICK CRANE (West side of SW yard, x = -14.6, z = 7.4)
        val cx = -14.6f
        val cz = 7.4f
        val cy = fy + 0.16f
        // Heavy stepped circular stone pivot pedestal
        m.addCylinder(MatId.STONE_LIGHT, cx, cy, cz, 1.35f, 1.25f, 0.65f, 8, 0.88f, 0.86f, 0.82f, CustomWorldMat.FORTRESS_ASHLAR)
        // Main vertical oak kingpost mast (7.4m tall!) + 4 angled guy-struts
        m.addCylinder(MatId.TIMBER_DARK, cx, cy + 0.60f, cz, 0.24f, 0.20f, 6.80f, 8, 0.42f, 0.27f, 0.16f)
        for (aDeg in floatArrayOf(135f, 225f)) {
            val a = aDeg * PI.toFloat() / 180f
            m.addBeam(MatId.TIMBER_DARK, cx + cos(a) * 2.4f, cy + 0.05f, cz + sin(a) * 2.4f, cx, cy + 5.2f, cz, 0.13f, 0.11f, 6, 0.38f, 0.24f, 0.14f)
        }
        // Long diagonal cantilevered timber boom arm reaching East over the ash-log crib stack!
        val boomTipX = cx + 5.10f
        val boomTipY = cy + 6.95f
        val boomTipZ = cz + 0.85f
        m.addBeam(MatId.TIMBER_BARN, cx, cy + 2.45f, cz, boomTipX, boomTipY, boomTipZ, 0.18f, 0.14f, 6, 0.56f, 0.38f, 0.22f, capEnds = true)
        m.addBeam(MatId.CANVAS_COLOR, cx, cy + 7.20f, cz, boomTipX, boomTipY, boomTipZ, 0.036f, 0.036f, 5, 0.22f, 0.25f, 0.29f, CustomWorldMat.SMELTER_IRON)
        // Hoist iron pulley block, sling chains, and a suspended 5.8-meter raw ash-wood trunk in mid-air!
        m.addCylinder(MatId.CANVAS_COLOR, boomTipX, boomTipY - 0.32f, boomTipZ, 0.26f, 0.26f, 0.14f, 8, 0.26f, 0.28f, 0.32f, CustomWorldMat.SMELTER_IRON)
        val logY = cy + 3.10f
        m.addBeam(MatId.CANVAS_COLOR, boomTipX, boomTipY - 0.30f, boomTipZ, boomTipX, logY + 0.55f, boomTipZ, 0.030f, 0.030f, 5, 0.22f, 0.25f, 0.29f, CustomWorldMat.SMELTER_IRON)
        m.addBeam(MatId.CANVAS_COLOR, boomTipX, logY + 0.55f, boomTipZ, boomTipX - 1.15f, logY, boomTipZ - 0.25f, 0.025f, 0.025f, 4, 0.26f, 0.28f, 0.32f, CustomWorldMat.SMELTER_IRON)
        m.addBeam(MatId.CANVAS_COLOR, boomTipX, logY + 0.55f, boomTipZ, boomTipX + 1.15f, logY, boomTipZ + 0.25f, 0.025f, 0.025f, 4, 0.26f, 0.28f, 0.32f, CustomWorldMat.SMELTER_IRON)
        m.addBeam(MatId.TIMBER_BARN, boomTipX - 2.65f, logY, boomTipZ - 0.55f, boomTipX + 2.65f, logY, boomTipZ + 0.55f, 0.24f, 0.21f, 8, 0.72f, 0.56f, 0.36f, capEnds = true)

        // Stacked raw ash logs on oak sleepers right underneath the crane boom
        for (row in 0..2) {
            val count = 3 - row
            for (k in 0 until count) {
                val lz = boomTipZ - (count - 1) * 0.24f + k * 0.48f
                val ly = cy + 0.24f + row * 0.38f
                m.addBeam(MatId.TIMBER_BARN, boomTipX - 2.4f, ly, lz, boomTipX + 2.4f, ly, lz, 0.21f, 0.19f, 7, 0.76f, 0.60f, 0.38f, capEnds = true)
            }
        }

        // 2. OPEN-AIR BRICK SPEARHEAD FORGE HEARTH & TALL CHIMNEY (South-West corner x = -14.8, z = 11.8)
        val hx = -14.8f
        val hz = 11.8f
        m.addBox(MatId.WALL_BRICK, hx, cy, hz, 2.65f, 1.45f, 2.30f, 0.80f, 0.42f, 0.30f, 0.45f, CustomWorldMat.MARKET_BRICK)
        // Molten glowing coal bed STRICTLY recessed inside the open hearth firebox!
        m.addBox(MatId.CANVAS_COLOR, hx + 0.62f, cy + 1.12f, hz, 1.25f, 0.32f, 1.35f, 1.0f, 0.52f, 0.14f, 0.9f, CustomWorldMat.SMELTER_MOLTEN)
        // Tapered brick hood & tall slender iron-banded spearhead chimney
        m.addTaperedBox(MatId.WALL_BRICK, hx - 0.10f, cy + 2.25f, hz, 2.45f, 2.15f, 1.05f, 1.05f, 2.20f, 0.78f, 0.40f, 0.29f, 0.5f, CustomWorldMat.MARKET_BRICK)
        m.addBox(MatId.WALL_BRICK, hx - 0.10f, cy + 4.45f, hz, 1.02f, 3.80f, 1.02f, 0.76f, 0.38f, 0.28f, 0.5f, CustomWorldMat.MARKET_BRICK)
        m.addBox(MatId.STONE_LIGHT, hx - 0.10f, cy + 8.20f, hz, 1.24f, 0.22f, 1.24f, 0.95f, 0.93f, 0.89f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)

        // Twin Horned Spearhead Anvils + Live Stone Quenching Canal right beside the hearth
        m.addHornedAnvilOnStump(hx + 2.85f, cy, hz - 0.45f, glowingWorkpiece = true)
        m.addHornedAnvilOnStump(hx + 2.85f, cy, hz + 1.10f, glowingWorkpiece = false)
        // Live water quenching trough
        val qx = -9.6f
        val qz = 11.8f
        m.addBox(MatId.STONE_LIGHT, qx, cy, qz, 2.80f, 0.72f, 1.18f, 0.88f, 0.86f, 0.82f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
        m.addWaterQuad(qx, cy + 0.60f, qz, 1.18f, 0.42f)

        // 3. LONG 5.4m HORIZONTAL ASH-SHAFT PLANING & FITTING BENCH (x = -8.4, z = 5.4)
        val bx = -8.4f
        val bz = 5.4f
        m.addBox(MatId.TIMBER_BARN, bx, cy + 0.88f, bz, 5.40f, 0.16f, 1.08f, 0.58f, 0.40f, 0.24f, 0.65f)
        for (lx in floatArrayOf(bx - 2.35f, bx, bx + 2.35f)) {
            m.addBox(MatId.TIMBER_DARK, lx, cy, bz - 0.36f, 0.18f, 0.90f, 0.18f, 0.38f, 0.25f, 0.14f, 0.65f)
            m.addBox(MatId.TIMBER_DARK, lx, cy, bz + 0.36f, 0.18f, 0.90f, 0.18f, 0.38f, 0.25f, 0.14f, 0.65f)
        }
        // 5 freshly planed pale ash pike shafts + steel spearheads mounted on the bench
        for (p in 0 until 5) {
            val pz = bz - 0.34f + p * 0.17f
            m.addBeam(MatId.TIMBER_BARN, bx - 2.55f, cy + 1.09f, pz, bx + 2.25f, cy + 1.09f, pz, 0.032f, 0.028f, 5, 0.86f, 0.73f, 0.48f, capEnds = true)
            m.addBeam(MatId.CANVAS_COLOR, bx + 2.22f, cy + 1.09f, pz, bx + 2.78f, cy + 1.09f, pz, 0.056f, 0.008f, 5, 0.88f, 0.92f, 0.96f, CustomWorldMat.SMELTER_IRON, capEnds = true)
        }
        // Spearhead crate brimming with gleaming forged steel tips
        m.addBox(MatId.TIMBER_BARN, -6.4f, cy, 11.4f, 1.40f, 0.80f, 1.05f, 0.56f, 0.38f, 0.22f, 0.65f)
        for (i in 0 until 7) {
            val sx = -6.88f + i * 0.16f
            m.addBeam(MatId.CANVAS_COLOR, sx, cy + 0.64f, 11.25f, sx + 0.06f, cy + 1.28f, 11.55f, 0.052f, 0.010f, 5, 0.86f, 0.90f, 0.95f, CustomWorldMat.SMELTER_IRON, capEnds = true)
        }
    }

    /** Ultra-detailed vertical/angled 3D Pike or Royal Halberd with ash shaft, steel spearhead, halberd blade & silk tassel! */
    private fun addVerticalPikeOrHalberd(
        m: ArsenalMeshBuilder,
        x: Float, y0: Float, z: Float,
        height: Float, leanX: Float, leanZ: Float,
        isHalberd: Boolean,
        tasselRed: Boolean
    ) {
        val topX = x + leanX; val topY = y0 + height; val topZ = z + leanZ
        m.addBeam(MatId.CANVAS_COLOR, x, y0, z, x + leanX * 0.08f, y0 + 0.28f, z + leanZ * 0.08f, 0.036f, 0.032f, 5, 0.42f, 0.46f, 0.52f, CustomWorldMat.SMELTER_IRON)
        m.addBeam(MatId.TIMBER_BARN, x + leanX * 0.08f, y0 + 0.26f, z + leanZ * 0.08f, topX, topY, topZ, 0.030f, 0.026f, 5, 0.85f, 0.71f, 0.47f)
        m.addCylinder(MatId.CANVAS_COLOR, topX, topY - 0.08f, topZ, 0.048f, 0.048f, 0.08f, 6, 0.95f, 0.80f, 0.30f, CustomWorldMat.PALACE_GOLD)
        val tr = if (tasselRed) 0.88f else 0.16f
        val tg = if (tasselRed) 0.18f else 0.34f
        val tb = if (tasselRed) 0.18f else 0.72f
        m.addBeam(MatId.CANVAS_COLOR, topX, topY - 0.08f, topZ, topX + 0.08f, topY - 0.40f, topZ + 0.05f, 0.034f, 0.058f, 5, tr, tg, tb, CustomWorldMat.RALLY_VELVET_DAMASK)
        val tipH = if (isHalberd) 0.74f else 0.86f
        m.addBeam(MatId.CANVAS_COLOR, topX, topY, topZ, topX + leanX * 0.14f, topY + tipH, topZ + leanZ * 0.14f, 0.068f, 0.008f, 5, 0.88f, 0.92f, 0.97f, CustomWorldMat.SMELTER_IRON, capEnds = true)
        if (isHalberd) {
            m.addBox(MatId.CANVAS_COLOR, topX + 0.18f, topY - 0.02f, topZ, 0.30f, 0.44f, 0.045f, 0.86f, 0.90f, 0.95f, 0.85f, CustomWorldMat.SMELTER_IRON)
            m.addBeam(MatId.CANVAS_COLOR, topX - 0.02f, topY + 0.16f, topZ, topX - 0.28f, topY + 0.06f, topZ, 0.055f, 0.012f, 4, 0.84f, 0.88f, 0.94f, CustomWorldMat.SMELTER_IRON, capEnds = true)
        } else {
            m.addBeam(MatId.CANVAS_COLOR, topX - 0.16f, topY + 0.04f, topZ, topX + 0.16f, topY + 0.04f, topZ, 0.028f, 0.022f, 4, 0.84f, 0.88f, 0.94f, CustomWorldMat.SMELTER_IRON, capEnds = true)
        }
    }

    /**
     * SE SECTOR (+11.2, +8.4): Open-Air Semicircular Stepped Stone Pike-Forest Cloister & Weapon-Wall!
     * Curved brick-and-limestone arcade curving around the SE corner displaying a bristling Swiss-pikeman
     * phalanx fan of 24 tall 3.8m–4.2m pikes & winged halberds — ZERO rectangular shed roof!
     */
    private fun buildSemicircularPikeCloister(m: ArsenalMeshBuilder) {
        val cx = 11.0f
        val cz = 8.4f
        val py = m.gy(cx, cz)
        val innerR = 4.6f
        val outerR = 5.4f

        // Two-tier semicircular limestone display dais
        m.addCylinder(MatId.STONE_LIGHT, cx, py - 0.12f, cz, outerR + 0.45f, outerR + 0.35f, 0.34f, 18, 0.88f, 0.86f, 0.82f, CustomWorldMat.FORTRESS_ASHLAR)
        m.addCylinder(MatId.STONE_LIGHT, cx, py + 0.20f, cz, outerR - 0.25f, outerR - 0.35f, 0.22f, 18, 0.95f, 0.93f, 0.89f, CustomWorldMat.PALACE_LIMESTONE)

        // Curved brick cloister back-arc & 7 piers curving from East (0 deg) through South (+90 deg) to South-West (+140 deg)
        val startDeg = -35f
        val endDeg = 145f
        val segs = 6
        for (i in 0..segs) {
            val a = (startDeg + (endDeg - startDeg) * (i.toFloat() / segs)) * PI.toFloat() / 180f
            val px = cx + cos(a) * innerR
            val pz = cz + sin(a) * innerR
            // Tall slender brick-and-limestone arcade pier with golden finial orb
            m.addBox(MatId.WALL_BRICK, px, py + 0.38f, pz, 0.62f, 3.65f, 0.62f, 0.84f, 0.46f, 0.34f, 0.5f, CustomWorldMat.MARKET_BRICK)
            m.addBox(MatId.STONE_LIGHT, px, py + 4.02f, pz, 0.78f, 0.20f, 0.78f, 0.96f, 0.94f, 0.90f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            if (i % 2 == 0) {
                m.addWroughtIronLantern(px, py + 4.26f, pz, scale = 0.72f, warmTint = true)
            } else {
                m.addSphere(MatId.CANVAS_COLOR, px, py + 4.40f, pz, 0.18f, 0.22f, 0.18f, 4, 8, 0.95f, 0.80f, 0.30f, CustomWorldMat.PALACE_GOLD)
            }

            if (i < segs) {
                val aNext = (startDeg + (endDeg - startDeg) * ((i + 1).toFloat() / segs)) * PI.toFloat() / 180f
                val nx = cx + cos(aNext) * innerR
                val nz = cz + sin(aNext) * innerR
                val mx = (px + nx) * 0.5f
                val mz = (pz + nz) * 0.5f
                // Low brick parapet + elevated curved oak beam lintel + Navy velvet valance between piers
                m.addBeam(MatId.WALL_BRICK, px, py + 0.85f, pz, nx, py + 0.85f, nz, 0.24f, 0.24f, 6, 0.82f, 0.44f, 0.32f, CustomWorldMat.MARKET_BRICK)
                m.addBeam(MatId.TIMBER_DARK, px, py + 3.82f, pz, nx, py + 3.82f, nz, 0.20f, 0.20f, 6, 0.38f, 0.24f, 0.14f)
                m.addBeam(MatId.CANVAS_COLOR, px, py + 3.48f, pz, nx, py + 3.48f, nz, 0.16f, 0.16f, 6, 0.16f, 0.32f, 0.64f, CustomWorldMat.RALLY_VELVET_DAMASK)
                // Bristling fan of 4 tall angled Pikes & Winged Halberds leaning outward in each cloister bay (24 total!)
                val midA = (a + aNext) * 0.5f
                val inwardX = -cos(midA)
                val inwardZ = -sin(midA)
                for (k in 0 until 4) {
                    val t = (k + 0.5f) / 4f
                    val wx = px + (nx - px) * t + inwardX * 0.42f
                    val wz = pz + (nz - pz) * t + inwardZ * 0.42f
                    val isHalberd = (i + k) % 2 == 0
                    val pikeH = if (isHalberd) 3.45f else 4.05f
                    addVerticalPikeOrHalberd(
                        m, wx, py + 0.42f, wz,
                        height = pikeH,
                        leanX = inwardX * 0.68f,
                        leanZ = inwardZ * 0.68f,
                        isHalberd = isHalberd,
                        tasselRed = (i + k) % 3 == 0
                    )
                }
            }
        }

        // Central Royal Pikeman Trophy Pyramid in the middle of the semicircular cloister
        m.addCylinder(MatId.STONE_LIGHT, cx, py + 0.40f, cz, 0.95f, 0.82f, 0.55f, 8, 0.92f, 0.90f, 0.86f, CustomWorldMat.PALACE_LIMESTONE)
        for (k in 0 until 6) {
            val a = k * (2f * PI.toFloat() / 6f)
            addVerticalPikeOrHalberd(
                m,
                cx + cos(a) * 0.45f, py + 0.90f, cz + sin(a) * 0.45f,
                height = 3.95f,
                leanX = -cos(a) * 0.42f,
                leanZ = -sin(a) * 0.42f,
                isHalberd = k % 2 == 0,
                tasselRed = k % 2 == 1
            )
        }
        m.addShadowQuad(cx, cz, outerR + 0.6f, outerR + 0.6f, 0.44f)
    }

    private fun buildPikeWagonAndLivingOaks(m: ArsenalMeshBuilder) {
        // Long-Bed European Pike Munitions Wagon positioned cleanly in the South-Central loading bay (x = 1.6, z = 10.2)
        val wx = 1.6f
        val wz = 10.2f
        val wy = m.gy(wx, wz)
        val deckY = m.addEuropeanCargoWagonChassis(wx, wz, blanketR = 0.16f, blanketG = 0.32f, blanketB = 0.64f)
        for (row in 0..2) {
            for (col in 0..3) {
                val py = deckY + 0.18f + row * 0.14f
                val pz = wz - 0.42f + col * 0.28f
                m.addBeam(MatId.TIMBER_BARN, wx - 2.65f, py, pz, wx + 1.05f, py + 0.12f, pz, 0.034f, 0.030f, 5, 0.85f, 0.71f, 0.47f, capEnds = true)
                m.addBeam(MatId.CANVAS_COLOR, wx - 2.65f, py, pz, wx - 3.22f, py - 0.02f, pz, 0.056f, 0.008f, 5, 0.88f, 0.92f, 0.96f, CustomWorldMat.SMELTER_IRON, capEnds = true)
            }
        }
        // Linseed oil casks beside the wagon
        for (bx in floatArrayOf(wx + 2.2f, wx + 3.05f)) {
            m.addCylinder(MatId.TIMBER_BARN, bx, wy + 0.04f, wz + 2.4f, 0.34f, 0.34f, 0.92f, 10, 0.54f, 0.36f, 0.21f)
            m.addCylinder(MatId.CANVAS_COLOR, bx, wy + 0.22f, wz + 2.4f, 0.355f, 0.355f, 0.06f, 10, 0.24f, 0.26f, 0.30f, CustomWorldMat.SMELTER_IRON, capTop = false)
            m.addCylinder(MatId.CANVAS_COLOR, bx, wy + 0.74f, wz + 2.4f, 0.355f, 0.355f, 0.06f, 10, 0.24f, 0.26f, 0.30f, CustomWorldMat.SMELTER_IRON, capTop = false)
        }

        // 4 Living Alpha-Cutout Oak Trees framing the corners (MatId.TREE_LEAVES + CustomWorldMat.NONE — ZERO clay spheres!)
        m.addLivingOakTree(-17.8f, -13.6f, scale = 0.94f, seed = 6101)
        m.addLivingOakTree(17.8f, -13.6f, scale = 0.94f, seed = 6102)
        m.addLivingOakTree(17.8f, 13.6f, scale = 0.96f, seed = 6103)
        m.addLivingOakTree(-17.8f, 13.8f, scale = 0.88f, seed = 6104)
    }

    /** 60fps Animated Master Polearm Craftsman with explicit skeletal bone IDs (0=legs, 1=torso/head, 2/3=arms, 4=rigid carried pike & mallet!). */
    fun buildPikeWorkerUnitMesh(): PikeWorkerUnitMesh {
        val body = WorldTextileCommon.WorkerVertBuf()
        val coat = WorldTextileCommon.WorkerVertBuf()
        val prop = WorldTextileCommon.WorkerVertBuf(defaultBone = 4)

        // Bone 0: Boots & trousers (strictly left/right separated around x = 0)
        body.addBox(-0.11f, 0.00f, 0.02f, 0.14f, 0.24f, 0.23f, 0.24f, 0.18f, 0.14f, bone = 0)
        body.addBox(0.11f, 0.00f, 0.02f, 0.14f, 0.24f, 0.23f, 0.24f, 0.18f, 0.14f, bone = 0)
        body.addBox(-0.11f, 0.24f, 0.0f, 0.15f, 0.54f, 0.17f, 0.28f, 0.30f, 0.34f, bone = 0)
        body.addBox(0.11f, 0.24f, 0.0f, 0.15f, 0.54f, 0.17f, 0.28f, 0.30f, 0.34f, bone = 0)

        // Bone 1: Leather workshop apron, belt, neck, head & guild cap
        body.addBox(0.0f, 0.42f, 0.145f, 0.34f, 0.78f, 0.05f, 0.46f, 0.29f, 0.16f, bone = 1)
        body.addBox(0.0f, 0.74f, 0.0f, 0.44f, 0.09f, 0.30f, 0.28f, 0.18f, 0.12f, bone = 1)
        body.addBox(0.0f, 1.38f, 0.0f, 0.13f, 0.09f, 0.13f, 0.90f, 0.72f, 0.58f, bone = 1)
        body.addBox(0.0f, 1.46f, 0.0f, 0.22f, 0.23f, 0.22f, 0.92f, 0.74f, 0.60f, bone = 1)
        body.addBox(0.0f, 1.66f, -0.01f, 0.26f, 0.10f, 0.26f, 0.16f, 0.30f, 0.54f, bone = 1)

        // Bone 2 (Left forearm/hand) & Bone 3 (Right forearm/hand)
        body.addBox(0.24f, 0.92f, 0.16f, 0.10f, 0.10f, 0.28f, 0.90f, 0.72f, 0.58f, bone = 2)
        body.addBox(-0.24f, 0.88f, 0.14f, 0.10f, 0.10f, 0.26f, 0.90f, 0.72f, 0.58f, bone = 3)

        // Dynamically tinted craftsman guild tunic (bone 1) & sleeves (bone 2/3)
        coat.addBox(0.0f, 0.80f, 0.0f, 0.42f, 0.58f, 0.28f, 1.0f, 1.0f, 1.0f, bone = 1)
        coat.addBox(0.26f, 0.96f, 0.02f, 0.13f, 0.36f, 0.15f, 0.94f, 0.94f, 0.94f, bone = 2)
        coat.addBox(-0.26f, 0.96f, 0.02f, 0.13f, 0.36f, 0.15f, 0.94f, 0.94f, 0.94f, bone = 3)

        // Bone 4 (Rigid Carried Prop): Tall gleaming steel-headed pike + craftsman mallet (never bends or stretches!)
        prop.addBox(0.28f, 0.08f, 0.20f, 0.055f, 2.38f, 0.055f, 0.84f, 0.70f, 0.46f, bone = 4)
        prop.addBox(0.28f, 2.42f, 0.20f, 0.11f, 0.52f, 0.055f, 0.88f, 0.92f, 0.97f, bone = 4)
        prop.addBox(0.28f, 2.34f, 0.20f, 0.12f, 0.12f, 0.10f, 0.94f, 0.78f, 0.30f, bone = 4)
        prop.addBox(-0.26f, 0.86f, 0.28f, 0.055f, 0.36f, 0.055f, 0.58f, 0.38f, 0.20f, bone = 4)
        prop.addBox(-0.26f, 1.20f, 0.30f, 0.16f, 0.11f, 0.11f, 0.38f, 0.42f, 0.48f, bone = 4)

        return PikeWorkerUnitMesh(body.toArray(), coat.toArray(), prop.toArray())
    }

    fun buildPikeWorkerActors(): List<PikeWorkerActor> = listOf(
        // 2 Polearm Smiths at the SW Spearhead Hearth & Horned Anvils
        PikeWorkerActor(PikeWorkerRole.POLEARM_SMITH, -11.2f, 11.4f, 4.70f, 0.20f, 0.38f, 0.68f, 0.3f, 0),
        PikeWorkerActor(PikeWorkerRole.POLEARM_SMITH, -11.4f, 12.8f, 4.55f, 0.78f, 0.74f, 0.64f, 1.7f, 0),
        // 2 Ash-Shaft Turners at the SW Planing Bench & Log-Derrick Crane
        PikeWorkerActor(PikeWorkerRole.SHAFT_TURNER, -8.4f, 4.2f, 0.05f, 0.26f, 0.46f, 0.72f, 1.0f, 0),
        PikeWorkerActor(PikeWorkerRole.SHAFT_TURNER, -12.6f, 5.2f, 2.35f, 0.62f, 0.48f, 0.32f, 2.9f, 0),
        // 2 Pike Inspectors at the North Basilica Portal & SE Semicircular Pike-Forest Cloister
        PikeWorkerActor(PikeWorkerRole.SHAFT_TURNER, -3.2f, -4.6f, 0.0f, 0.18f, 0.34f, 0.64f, 4.1f, 0),
        PikeWorkerActor(PikeWorkerRole.SHAFT_TURNER, 8.2f, 6.4f, 0.78f, 0.76f, 0.26f, 0.24f, 5.0f, 0),
        // 2 Pike Porters patrolling along the wide unobstructed East-West Basilica Spine
        PikeWorkerActor(PikeWorkerRole.PIKE_PORTER, 0f, 0f, 0f, 0.24f, 0.44f, 0.74f, 0.0f, 0),
        PikeWorkerActor(PikeWorkerRole.PIKE_PORTER, 0f, 0f, 0f, 0.46f, 0.34f, 0.28f, 2.5f, 1)
    )
}
