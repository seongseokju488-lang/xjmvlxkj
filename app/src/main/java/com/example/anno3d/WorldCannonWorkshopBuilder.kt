package com.example.anno3d

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class CannonWorkerUnitMesh(
    val bodyVerts: FloatArray,
    val coatVerts: FloatArray,
    val propVerts: FloatArray
)

enum class CannonWorkerRole { BRONZE_FOUNDER, BARREL_BORER, ORDNANCE_PORTER }

data class CannonWorkerActor(
    val role: CannonWorkerRole,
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
 * Ultra-Precision Anno 1800 Royal Bronze Cannon Foundry & Artillery Works ("아노 대포 제작소").
 *
 * Sited on the North-East Arsenal Terrace at (CANNON_WORKSHOP_X = 98, CANNON_WORKSHOP_Z = -198),
 * directly east of the North Arsenal Crossroads (16, -198) and north of the Garment Workshop &
 * Cavalry Quarter, strictly outside the locked ±72 x ±62 village and well inside the Royal Citadel Wall:
 *  - Terrain-conforming cobblestone & fortress-ashlar foundry yard with iron-railed stone walls,
 *    grand West/South arched foundry gates crowned by sculpted crossed bronze cannons & black iron
 *    cannonball finials
 *  - NW Sector: Monumental 2-story Victorian Brick & Fortress-Stone Royal Cannon Foundry Hall
 *    with realistic 6-pane casement windows (ZERO SMELTER_MOLTEN!), twin towering iron-banded brick
 *    foundry chimneys, raised smoke-monitor cupola, and heavy timber A-frame gantry hoist lifting
 *    a newly cast gleaming bronze cannon barrel
 *  - SW Sector: Open-air Bronze Reverberatory Casting Furnace (molten glow strictly inside hearth),
 *    vertical casting mold pit, horizontal oak barrel-boring lathe turning a massive bronze cannon
 *    tube, stacked gleaming bronze ingots, and live stone cooling water trough
 *  - NE Sector: Royal Proving Battery & Carriage Assembly Terrace featuring 3 ultra-detailed 3D
 *    Anno 1800 Naval/Field Bronze Cannons mounted on 4-wheeled spoked oak-and-iron gun carriages,
 *    stacked iron cannonball pyramids, powder kegs, and imperial crimson-gold striped awning
 *  - SE Sector: Heavy 4-wheeled spoked European Artillery Munitions Wagon loaded with a strapped
 *    spare bronze cannon barrel, cannonball pyramids, powder casks, spare spoked carriage wheels
 *    + 4 living alpha-cutout oak trees (exact locked-village wind-sway foliage)
 */
object WorldCannonWorkshopBuilder {

    fun buildCannonWorkshop(): WorldArsenalMeshData {
        val m = ArsenalMeshBuilder(WorldGeography.CANNON_WORKSHOP_X, WorldGeography.CANNON_WORKSHOP_Z)
        buildCourtyardAndPerimeter(m)
        buildCannonFoundryHall(m)
        buildBronzeCastingAndBoringShed(m)
        buildProvingBatteryPavilion(m)
        buildArtilleryYardAndTrees(m)
        return m.build()
    }

    /** Neat 3D Pyramid of Matte-Black Cast-Iron Cannonballs on an oak curb frame (3x3 -> 2x2 -> 1 = 14 balls!). */
    private fun addCannonballPyramid(m: ArsenalMeshBuilder, cx: Float, y0: Float, cz: Float, ballR: Float = 0.155f) {
        val spacing = ballR * 2.04f
        val frameW = spacing * 3.15f
        m.addBox(MatId.TIMBER_DARK, cx, y0, cz, frameW, 0.12f, frameW, 0.38f, 0.25f, 0.15f, 0.7f)
        val yL0 = y0 + 0.12f + ballR * 0.85f
        for (ix in -1..1) {
            for (iz in -1..1) {
                m.addSphere(MatId.CANVAS_COLOR, cx + ix * spacing, yL0, cz + iz * spacing, ballR, ballR, ballR, 3, 7, 0.18f, 0.20f, 0.24f, CustomWorldMat.SMELTER_IRON)
            }
        }
        val yL1 = yL0 + ballR * 1.44f
        for (ix in floatArrayOf(-0.5f, 0.5f)) {
            for (iz in floatArrayOf(-0.5f, 0.5f)) {
                m.addSphere(MatId.CANVAS_COLOR, cx + ix * spacing, yL1, cz + iz * spacing, ballR, ballR, ballR, 3, 7, 0.20f, 0.22f, 0.26f, CustomWorldMat.SMELTER_IRON)
            }
        }
        val yL2 = yL1 + ballR * 1.44f
        m.addSphere(MatId.CANVAS_COLOR, cx, yL2, cz, ballR, ballR, ballR, 3, 7, 0.22f, 0.24f, 0.29f, CustomWorldMat.SMELTER_IRON)
    }

    /** Tapered multi-ringed cast-bronze 18th-century Anno 1800 cannon barrel along a 3D direction vector! */
    private fun addBronzeCannonBarrel(
        m: ArsenalMeshBuilder,
        breechX: Float, breechY: Float, breechZ: Float,
        dirX: Float, dirY: Float, dirZ: Float,
        length: Float = 2.65f,
        breechR: Float = 0.25f,
        muzzleR: Float = 0.160f
    ) {
        fun px(t: Float) = breechX + dirX * length * t
        fun py(t: Float) = breechY + dirY * length * t
        fun pz(t: Float) = breechZ + dirZ * length * t

        // Cascabel pommel knob + 1st reinforce + 2nd reinforce + chase taper + flared muzzle swell & bore!
        m.addSphere(MatId.CANVAS_COLOR, px(-0.07f), py(-0.07f), pz(-0.07f), breechR * 0.44f, breechR * 0.44f, breechR * 0.44f, 4, 8, 0.84f, 0.66f, 0.26f, CustomWorldMat.PALACE_GOLD)
        m.addBeam(MatId.CANVAS_COLOR, px(0.00f), py(0.00f), pz(0.00f), px(0.36f), py(0.36f), pz(0.36f), breechR, breechR * 0.90f, 12, 0.80f, 0.62f, 0.24f, CustomWorldMat.PALACE_GOLD, capEnds = true)
        m.addBeam(MatId.CANVAS_COLOR, px(0.36f), py(0.36f), pz(0.36f), px(0.68f), py(0.68f), pz(0.68f), breechR * 0.88f, breechR * 0.74f, 12, 0.83f, 0.65f, 0.26f, CustomWorldMat.PALACE_GOLD)
        m.addBeam(MatId.CANVAS_COLOR, px(0.68f), py(0.68f), pz(0.68f), px(0.93f), py(0.93f), pz(0.93f), breechR * 0.73f, muzzleR, 12, 0.85f, 0.68f, 0.28f, CustomWorldMat.PALACE_GOLD)
        m.addBeam(MatId.CANVAS_COLOR, px(0.91f), py(0.91f), pz(0.91f), px(1.00f), py(1.00f), pz(1.00f), muzzleR * 1.18f, muzzleR * 1.06f, 12, 0.90f, 0.72f, 0.30f, CustomWorldMat.PALACE_GOLD, capEnds = true)
        m.addDisk(MatId.CANVAS_COLOR, px(1.008f), py(1.008f), pz(1.008f), muzzleR * 0.66f, 10, dirX, dirY, dirZ, 0.08f, 0.08f, 0.10f)
        for (rt in floatArrayOf(0.04f, 0.36f, 0.68f, 0.88f)) {
            val rr = breechR * (1.06f - rt * 0.32f)
            m.addBeam(MatId.CANVAS_COLOR, px(rt - 0.02f), py(rt - 0.02f), pz(rt - 0.02f), px(rt + 0.02f), py(rt + 0.02f), pz(rt + 0.02f), rr, rr, 12, 0.94f, 0.76f, 0.32f, CustomWorldMat.PALACE_GOLD)
        }
    }

    /** Ultra-Detailed Anno 1800 Naval/Field Bronze Cannon mounted on a 4-wheeled Spoked Oak-and-Iron Carriage! */
    private fun addDetailedBronzeCannonOnCarriage(
        m: ArsenalMeshBuilder,
        cx: Float, y0: Float, cz: Float,
        facingSouth: Boolean = true
    ) {
        val fz = if (facingSouth) 1f else -1f
        val wheelR = 0.44f
        val axleY = y0 + wheelR + 0.02f
        val cheekHalfSep = 0.34f

        // Front & rear heavy iron-capped oak axles + 4 real spoked carriage wheels (hubs along X -> alongZAxis = false)
        for (azOff in floatArrayOf(-0.62f, 0.56f)) {
            val az = cz + azOff * fz
            m.addBeam(MatId.TIMBER_DARK, cx - 0.68f, axleY, az, cx + 0.68f, axleY, az, 0.075f, 0.075f, 6, 0.38f, 0.24f, 0.14f, capEnds = true)
            m.addSpokedWheel(cx - 0.56f, axleY, az, radius = wheelR, alongZAxis = false, spokes = 8)
            m.addSpokedWheel(cx + 0.56f, axleY, az, radius = wheelR, alongZAxis = false, spokes = 8)
        }

        // Carriage oak bed transom & twin stepped naval carriage cheeks with wrought-iron capsquare straps
        m.addBox(MatId.TIMBER_DARK, cx, axleY + 0.04f, cz, cheekHalfSep * 2f + 0.14f, 0.16f, 1.56f, 0.42f, 0.27f, 0.16f, 0.65f)
        for (side in floatArrayOf(-1f, 1f)) {
            val sx = cx + side * cheekHalfSep
            m.addBox(MatId.TIMBER_BARN, sx, axleY + 0.16f, cz - 0.04f * fz, 0.16f, 0.42f, 1.62f, 0.48f, 0.31f, 0.18f, 0.65f)
            m.addBox(MatId.TIMBER_BARN, sx, axleY + 0.56f, cz + 0.16f * fz, 0.16f, 0.24f, 1.18f, 0.48f, 0.31f, 0.18f, 0.65f)
            m.addBox(MatId.TIMBER_BARN, sx, axleY + 0.78f, cz + 0.36f * fz, 0.16f, 0.18f, 0.72f, 0.46f, 0.30f, 0.17f, 0.65f)
            m.addBox(MatId.CANVAS_COLOR, sx, axleY + 0.94f, cz + 0.34f * fz, 0.18f, 0.10f, 0.34f, 0.24f, 0.27f, 0.32f, 0.85f, CustomWorldMat.SMELTER_IRON)
            m.addBox(MatId.CANVAS_COLOR, sx + side * 0.09f, axleY + 0.42f, cz + 0.34f * fz, 0.04f, 0.52f, 0.10f, 0.24f, 0.27f, 0.32f, 0.85f, CustomWorldMat.SMELTER_IRON)
        }
        // Wooden elevation quoin wedge + side bronze trunnions
        m.addBox(MatId.TIMBER_DARK, cx, axleY + 0.22f, cz - 0.52f * fz, 0.36f, 0.34f, 0.44f, 0.34f, 0.22f, 0.13f, 0.7f)
        val trunnionY = axleY + 0.96f
        val trunnionZ = cz + 0.34f * fz
        m.addBeam(MatId.CANVAS_COLOR, cx - 0.48f, trunnionY, trunnionZ, cx + 0.48f, trunnionY, trunnionZ, 0.085f, 0.085f, 8, 0.82f, 0.64f, 0.25f, CustomWorldMat.PALACE_GOLD, capEnds = true)

        val elev = 0.105f
        val dirZ = fz * cos(elev)
        val dirY = sin(elev)
        addBronzeCannonBarrel(
            m,
            breechX = cx,
            breechY = trunnionY - dirY * 1.05f + 0.04f,
            breechZ = trunnionZ - dirZ * 1.05f,
            dirX = 0f, dirY = dirY, dirZ = dirZ,
            length = 2.62f, breechR = 0.245f, muzzleR = 0.158f
        )
        m.addShadowQuad(cx, cz + 0.15f * fz, 1.05f, 1.55f, 0.48f)
    }

    private fun buildCourtyardAndPerimeter(m: ArsenalMeshBuilder) {
        // Terrain-conforming dressed cobblestone yard, proving battery apron & ashlar ordnance haulage lanes
        m.addTerrainPavingQuad(MatId.STONE_LIGHT, -20.4f, -16.4f, 20.4f, 16.4f, 0.055f, 0.25f, 0.86f, 0.84f, 0.82f, CustomWorldMat.MARKET_COBBLESTONE, subX = 8, subZ = 7)
        m.addTerrainPavingQuad(MatId.STONE_LIGHT, 2.2f, -13.6f, 17.6f, -1.6f, 0.095f, 0.20f, 0.95f, 0.93f, 0.89f, CustomWorldMat.RALLY_PARADE_MOSAIC, subX = 4, subZ = 4)
        m.addTerrainPavingQuad(MatId.STONE_LIGHT, -20.5f, -2.6f, 2.6f, 2.6f, 0.085f, 0.28f, 0.90f, 0.88f, 0.84f, CustomWorldMat.FORTRESS_ASHLAR, subX = 5, subZ = 2)
        m.addTerrainPavingQuad(MatId.STONE_LIGHT, -2.6f, -2.6f, 2.6f, 16.4f, 0.085f, 0.28f, 0.90f, 0.88f, 0.84f, CustomWorldMat.FORTRESS_ASHLAR, subX = 2, subZ = 5)

        // Central Royal Ordnance octagonal turntable plaza
        val cy0 = m.gy(0f, 0f)
        m.addCylinder(MatId.STONE_LIGHT, 0f, cy0 + 0.05f, 0f, 2.70f, 2.62f, 0.09f, 8, 0.84f, 0.82f, 0.78f, CustomWorldMat.PALACE_LIMESTONE)
        m.addCylinder(MatId.CANVAS_COLOR, 0f, cy0 + 0.12f, 0f, 2.15f, 2.15f, 0.04f, 12, 0.28f, 0.30f, 0.34f, CustomWorldMat.SMELTER_IRON)
        m.addCylinder(MatId.CANVAS_COLOR, 0f, cy0 + 0.15f, 0f, 0.70f, 0.64f, 0.05f, 8, 0.78f, 0.16f, 0.18f, CustomWorldMat.RALLY_VELVET_DAMASK)

        fun addWallSegZ(x0: Float, x1: Float, lz: Float) {
            val len = x1 - x0
            if (len < 0.8f) return
            val cx = (x0 + x1) * 0.5f
            val y = m.gy(cx, lz)
            m.addBox(MatId.STONE_LIGHT, cx, y - 0.12f, lz, len, 1.08f, 0.56f, 0.86f, 0.84f, 0.80f, 0.45f, CustomWorldMat.FORTRESS_ASHLAR)
            m.addBox(MatId.STONE_LIGHT, cx, y + 0.96f, lz, len + 0.08f, 0.14f, 0.66f, 0.94f, 0.92f, 0.88f, 0.50f, CustomWorldMat.PALACE_LIMESTONE)
            m.addBox(MatId.CANVAS_COLOR, cx, y + 1.66f, lz, len, 0.058f, 0.058f, 0.22f, 0.24f, 0.28f, 0.8f, CustomWorldMat.SMELTER_IRON)
            val pickets = (len / 0.95f).toInt().coerceAtLeast(2)
            for (i in 1 until pickets) {
                val px = x0 + len * (i.toFloat() / pickets)
                val py = m.gy(px, lz)
                m.addCylinder(MatId.CANVAS_COLOR, px, py + 1.08f, lz, 0.022f, 0.018f, 0.72f, 4, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON)
            }
        }

        fun addWallSegX(lx: Float, z0: Float, z1: Float) {
            val len = z1 - z0
            if (len < 0.8f) return
            val cz = (z0 + z1) * 0.5f
            val y = m.gy(lx, cz)
            m.addBox(MatId.STONE_LIGHT, lx, y - 0.12f, cz, 0.56f, 1.08f, len, 0.86f, 0.84f, 0.80f, 0.45f, CustomWorldMat.FORTRESS_ASHLAR)
            m.addBox(MatId.STONE_LIGHT, lx, y + 0.96f, cz, 0.66f, 0.14f, len + 0.08f, 0.94f, 0.92f, 0.88f, 0.50f, CustomWorldMat.PALACE_LIMESTONE)
            m.addBox(MatId.CANVAS_COLOR, lx, y + 1.66f, cz, 0.058f, 0.058f, len, 0.22f, 0.24f, 0.28f, 0.8f, CustomWorldMat.SMELTER_IRON)
            val pickets = (len / 0.95f).toInt().coerceAtLeast(2)
            for (i in 1 until pickets) {
                val pz = z0 + len * (i.toFloat() / pickets)
                val py = m.gy(lx, pz)
                m.addCylinder(MatId.CANVAS_COLOR, lx, py + 1.08f, pz, 0.022f, 0.018f, 0.72f, 4, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON)
            }
        }

        // North & East continuous perimeter walls; West & South wide Artillery Foundry Gate openings
        addWallSegZ(-20.4f, 20.4f, -16.4f)
        addWallSegX(20.4f, -16.4f, 16.4f)
        addWallSegX(-20.4f, -16.4f, -3.1f); addWallSegX(-20.4f, 3.1f, 16.4f)
        addWallSegZ(-20.4f, -3.1f, 16.4f); addWallSegZ(3.1f, 20.4f, 16.4f)

        // Corner stone piers crowned with matte-black iron cannonball finials + warm lanterns
        for (px in floatArrayOf(-20.4f, 20.4f)) {
            for (pz in floatArrayOf(-16.4f, 16.4f)) {
                val y = m.gy(px, pz)
                m.addBox(MatId.STONE_LIGHT, px, y - 0.12f, pz, 1.08f, 2.18f, 1.08f, 0.88f, 0.86f, 0.83f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
                m.addBox(MatId.STONE_LIGHT, px, y + 2.06f, pz, 1.22f, 0.20f, 1.22f, 0.96f, 0.94f, 0.90f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
                m.addSphere(MatId.CANVAS_COLOR, px, y + 2.48f, pz, 0.26f, 0.26f, 0.26f, 4, 8, 0.20f, 0.22f, 0.26f, CustomWorldMat.SMELTER_IRON)
            }
        }

        // West Grand Royal Cannon Foundry Gatehouse Arch (connects straight to North Arsenal Crossroads)
        val gyW = m.gy(-20.4f, 0f)
        for (side in floatArrayOf(-3.10f, 3.10f)) {
            val py = m.gy(-20.4f, side)
            m.addBox(MatId.STONE_LIGHT, -20.4f, py - 0.14f, side, 1.22f, 3.65f, 1.22f, 0.88f, 0.86f, 0.82f, 0.45f, CustomWorldMat.FORTRESS_ASHLAR)
            m.addBox(MatId.STONE_LIGHT, -20.4f, py + 3.51f, side, 1.38f, 0.22f, 1.38f, 0.96f, 0.94f, 0.90f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            m.addSphere(MatId.CANVAS_COLOR, -20.4f, py + 4.02f, side, 0.32f, 0.32f, 0.32f, 4, 8, 0.20f, 0.22f, 0.26f, CustomWorldMat.SMELTER_IRON)
            m.addWroughtIronLantern(-20.98f, py + 2.68f, side, scale = 0.88f, warmTint = true)
        }
        m.addBeam(MatId.CANVAS_COLOR, -20.4f, gyW + 3.60f, -2.75f, -20.4f, gyW + 4.62f, 0f, 0.075f, 0.075f, 6, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON)
        m.addBeam(MatId.CANVAS_COLOR, -20.4f, gyW + 4.62f, 0f, -20.4f, gyW + 3.60f, 2.75f, 0.075f, 0.075f, 6, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON)
        // Sculpted crossed gleaming bronze cannon barrels emblem over West Gate!
        m.addBeam(MatId.CANVAS_COLOR, -20.46f, gyW + 3.85f, -1.15f, -20.46f, gyW + 5.10f, 1.15f, 0.11f, 0.075f, 8, 0.88f, 0.70f, 0.28f, CustomWorldMat.PALACE_GOLD, capEnds = true)
        m.addBeam(MatId.CANVAS_COLOR, -20.46f, gyW + 3.85f, 1.15f, -20.46f, gyW + 5.10f, -1.15f, 0.11f, 0.075f, 8, 0.88f, 0.70f, 0.28f, CustomWorldMat.PALACE_GOLD, capEnds = true)

        // South Artillery Supply Gatehouse Arch (connects down to Garment Workshop & East Spine)
        val gyS = m.gy(0f, 16.4f)
        for (side in floatArrayOf(-3.10f, 3.10f)) {
            val py = m.gy(side, 16.4f)
            m.addBox(MatId.STONE_LIGHT, side, py - 0.14f, 16.4f, 1.18f, 3.45f, 1.18f, 0.88f, 0.86f, 0.82f, 0.45f, CustomWorldMat.FORTRESS_ASHLAR)
            m.addBox(MatId.STONE_LIGHT, side, py + 3.31f, 16.4f, 1.32f, 0.20f, 1.32f, 0.96f, 0.94f, 0.90f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            m.addSphere(MatId.CANVAS_COLOR, side, py + 3.80f, 16.4f, 0.30f, 0.30f, 0.30f, 4, 8, 0.20f, 0.22f, 0.26f, CustomWorldMat.SMELTER_IRON)
            m.addWroughtIronLantern(side, py + 2.58f, 16.96f, scale = 0.86f, warmTint = true)
        }
        m.addBeam(MatId.CANVAS_COLOR, -2.75f, gyS + 3.42f, 16.4f, 0f, gyS + 4.38f, 16.4f, 0.072f, 0.072f, 6, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON)
        m.addBeam(MatId.CANVAS_COLOR, 0f, gyS + 4.38f, 16.4f, 2.75f, gyS + 3.42f, 16.4f, 0.072f, 0.072f, 6, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON)
        m.addBeam(MatId.CANVAS_COLOR, -1.10f, gyS + 3.68f, 16.46f, 1.10f, gyS + 4.88f, 16.46f, 0.105f, 0.070f, 8, 0.88f, 0.70f, 0.28f, CustomWorldMat.PALACE_GOLD, capEnds = true)
        m.addBeam(MatId.CANVAS_COLOR, 1.10f, gyS + 3.68f, 16.46f, -1.10f, gyS + 4.88f, 16.46f, 0.105f, 0.070f, 8, 0.88f, 0.70f, 0.28f, CustomWorldMat.PALACE_GOLD, capEnds = true)
    }

    private fun buildCannonFoundryHall(m: ArsenalMeshBuilder) {
        val bx = -10.8f; val bz = -8.2f
        val hw = 6.9f; val hd = 4.6f
        val by = m.gy(bx, bz)
        val wallH = 7.0f
        val roofY = by + wallH

        // Heavy rusticated fortress plinth + 2-story Victorian red-brick foundry hall + limestone cornices
        m.addTaperedBox(MatId.STONE_LIGHT, bx, by - 0.30f, bz, hw * 2f + 0.65f, hd * 2f + 0.65f, hw * 2f + 0.25f, hd * 2f + 0.25f, 1.25f, 0.82f, 0.80f, 0.76f, 0.45f, CustomWorldMat.FORTRESS_PLINTH)
        m.addBox(MatId.CHIMNEY_BRICK, bx, by + 0.95f, bz, hw * 2f, wallH - 0.95f, hd * 2f, 0.92f, 0.84f, 0.78f, 0.42f, CustomWorldMat.SMELTER_BRICK)
        m.addBox(MatId.STONE_LIGHT, bx, by + 3.85f, bz, hw * 2f + 0.34f, 0.26f, hd * 2f + 0.34f, 0.94f, 0.92f, 0.88f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.STONE_LIGHT, bx, roofY - 0.22f, bz, hw * 2f + 0.44f, 0.30f, hd * 2f + 0.44f, 0.96f, 0.94f, 0.90f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        for (sx in floatArrayOf(-1f, 1f)) {
            for (sz in floatArrayOf(-1f, 1f)) {
                m.addBox(MatId.STONE_LIGHT, bx + sx * (hw - 0.14f), by + 0.95f, bz + sz * (hd - 0.14f), 0.62f, wallH - 0.95f, 0.62f, 0.92f, 0.90f, 0.86f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
            }
        }

        // Steep Charcoal Slate Roof + Full-Length Raised Clerestory Smoke-Monitor Cupola!
        val rHW = hw + 0.70f; val rHD = hd + 0.68f; val topY = roofY + 3.95f
        m.addQuad(MatId.ROOF_SLATE, bx - rHW, roofY, bz + rHD, bx + rHW, roofY, bz + rHD, bx + rHW, topY, bz, bx - rHW, topY, bz, 0f, 0f, 6.0f, 3.0f, 0.84f, 0.86f, 0.92f, CustomWorldMat.PALACE_MANSARD)
        m.addQuad(MatId.ROOF_SLATE, bx + rHW, roofY, bz - rHD, bx - rHW, roofY, bz - rHD, bx - rHW, topY, bz, bx + rHW, topY, bz, 0f, 0f, 6.0f, 3.0f, 0.76f, 0.78f, 0.84f, CustomWorldMat.PALACE_MANSARD)
        for (side in floatArrayOf(-1f, 1f)) {
            val gx = bx + side * hw
            m.addQuad(MatId.CHIMNEY_BRICK, gx, roofY, bz - hd, gx, roofY, bz + hd, gx, topY, bz, gx, topY, bz, 0f, 0f, 2.5f, 2.0f, 0.90f, 0.82f, 0.76f, CustomWorldMat.SMELTER_BRICK)
        }
        val monY = topY - 0.45f
        m.addBox(MatId.TIMBER_DARK, bx, monY, bz, 8.4f, 1.25f, 2.15f, 0.30f, 0.26f, 0.24f, 0.7f)
        m.addTaperedBox(MatId.ROOF_SLATE, bx, monY + 1.22f, bz, 9.0f, 2.55f, 7.6f, 0.35f, 0.95f, 0.82f, 0.84f, 0.90f, 0.6f, CustomWorldMat.PALACE_MANSARD)

        // Twin Towering Iron-Banded Brick Foundry Chimneys on North Foundry Wall!
        for (chX in floatArrayOf(bx - 4.6f, bx + 4.6f)) {
            val chZ = bz - hd - 0.55f
            val cy = m.gy(chX, chZ)
            m.addTaperedBox(MatId.CHIMNEY_BRICK, chX, cy - 0.15f, chZ, 2.35f, 2.35f, 1.72f, 1.72f, 4.6f, 0.92f, 0.85f, 0.80f, 0.45f, CustomWorldMat.SMELTER_BRICK)
            m.addTaperedBox(MatId.CHIMNEY_BRICK, chX, cy + 4.45f, chZ, 1.65f, 1.65f, 1.18f, 1.18f, 8.2f, 0.90f, 0.84f, 0.78f, 0.45f, CustomWorldMat.SMELTER_BRICK)
            for (bandY in floatArrayOf(6.2f, 8.8f, 11.4f)) {
                val bw = 1.62f - (bandY - 4.5f) * 0.052f
                m.addBox(MatId.CANVAS_COLOR, chX, cy + bandY, chZ, bw, 0.18f, bw, 0.22f, 0.24f, 0.28f, 0.85f, CustomWorldMat.SMELTER_IRON)
            }
            m.addBox(MatId.STONE_LIGHT, chX, cy + 12.65f, chZ, 1.54f, 0.30f, 1.54f, 0.94f, 0.92f, 0.88f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        }

        // Wide Foundry Delivery Doors (South) + Imperial Crimson-Gold Artillery Banners
        val doorZ = bz + hd + 0.06f
        m.addBox(MatId.STONE_LIGHT, bx - 1.3f, by + 0.40f, doorZ + 0.08f, 3.25f, 3.15f, 0.34f, 0.94f, 0.92f, 0.88f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.TIMBER_DARK, bx - 1.3f, by + 0.40f, doorZ + 0.10f, 2.55f, 2.85f, 0.24f, 0.32f, 0.22f, 0.14f, 0.7f)
        for (side in floatArrayOf(-1f, 1f)) {
            val bnrX = bx - 1.3f + side * 2.15f
            m.addBox(MatId.CANVAS_COLOR, bnrX, by + 4.35f, doorZ + 0.28f, 0.78f, 2.02f, 0.06f, 0.78f, 0.15f, 0.17f, 0.8f, CustomWorldMat.RALLY_VELVET_DAMASK)
            m.addBox(MatId.CANVAS_COLOR, bnrX, by + 4.42f, doorZ + 0.32f, 0.16f, 1.84f, 0.04f, 0.94f, 0.78f, 0.30f, 0.85f, CustomWorldMat.PALACE_GOLD)
            m.addWroughtIronLantern(bx - 1.3f + side * 1.92f, by + 2.65f, doorZ + 0.32f, scale = 0.78f, warmTint = true)
        }

        // Heavy Timber A-Frame Gantry Hoist Crane beside the Foundry Door suspending a newly cast Bronze Cannon Barrel!
        val gx = bx + 3.95f; val gz = bz + hd + 1.55f
        val gyG = m.gy(gx, gz)
        for (side in floatArrayOf(-1.62f, 1.62f)) {
            m.addBeam(MatId.TIMBER_DARK, gx + side, gyG + 0.04f, gz - 0.85f, gx + side, gyG + 3.65f, gz, 0.13f, 0.11f, 6, 0.40f, 0.26f, 0.16f)
            m.addBeam(MatId.TIMBER_DARK, gx + side, gyG + 0.04f, gz + 0.85f, gx + side, gyG + 3.65f, gz, 0.13f, 0.11f, 6, 0.40f, 0.26f, 0.16f)
        }
        m.addBeam(MatId.TIMBER_DARK, gx - 2.05f, gyG + 3.65f, gz, gx + 2.05f, gyG + 3.65f, gz, 0.15f, 0.15f, 6, 0.44f, 0.29f, 0.18f, capEnds = true)
        for (cxOff in floatArrayOf(-0.62f, 0.62f)) {
            m.addBeam(MatId.CANVAS_COLOR, gx + cxOff, gyG + 3.60f, gz, gx + cxOff, gyG + 1.58f, gz, 0.032f, 0.032f, 5, 0.24f, 0.26f, 0.30f, CustomWorldMat.SMELTER_IRON)
        }
        addBronzeCannonBarrel(m, gx - 1.32f, gyG + 1.58f, gz, 1f, 0f, 0f, length = 2.64f, breechR = 0.24f, muzzleR = 0.155f)

        // Photorealistic 6-Pane Industrial Casement Windows with wrought-iron forge grilles (ZERO SMELTER_MOLTEN!)
        for (wx in floatArrayOf(bx - 5.0f, bx + 2.6f, bx + 5.1f)) {
            m.addCasementWindowZ(wx, by + 2.25f, bz + hd, 1.38f, 1.52f, facingSouth = true, ironGrille = true, withShutters = false)
        }
        for (wx in floatArrayOf(bx - 4.8f, bx - 1.6f, bx + 1.6f, bx + 4.8f)) {
            m.addCasementWindowZ(wx, by + 5.25f, bz + hd, 1.32f, 1.48f, facingSouth = true, ironGrille = true, withShutters = false)
            m.addCasementWindowZ(wx, by + 5.25f, bz - hd, 1.32f, 1.48f, facingSouth = false, ironGrille = true, withShutters = false)
            m.addCasementWindowZ(wx, by + 2.25f, bz - hd, 1.32f, 1.48f, facingSouth = false, ironGrille = true, withShutters = false)
        }
        for (wz in floatArrayOf(bz - 2.0f, bz + 2.0f)) {
            m.addCasementWindowX(bx + hw, by + 2.25f, wz, 1.28f, 1.48f, facingEast = true, ironGrille = true)
            m.addCasementWindowX(bx + hw, by + 5.25f, wz, 1.28f, 1.48f, facingEast = true, ironGrille = true)
            m.addCasementWindowX(bx - hw, by + 5.25f, wz, 1.28f, 1.48f, facingEast = false, ironGrille = true)
        }
        m.addShadowQuad(bx, bz, hw + 1.5f, hd + 1.5f, 0.56f)
    }

    private fun buildBronzeCastingAndBoringShed(m: ArsenalMeshBuilder) {
        val sx = -10.8f; val sz = 8.6f
        val hw = 6.9f; val hd = 4.6f
        val sy = m.gy(sx, sz)
        val postH = 3.85f

        // Heavy stone casting shed floor + oak posts + dark slate roof
        m.addBox(MatId.STONE_LIGHT, sx, sy - 0.14f, sz, hw * 2f + 0.4f, 0.38f, hd * 2f + 0.4f, 0.84f, 0.82f, 0.78f, 0.45f, CustomWorldMat.FORTRESS_ASHLAR)
        for (px in floatArrayOf(sx - hw + 0.3f, sx - 2.3f, sx + 2.3f, sx + hw - 0.3f)) {
            for (pz in floatArrayOf(sz - hd + 0.3f, sz + hd - 0.3f)) {
                m.addBox(MatId.STONE_LIGHT, px, sy + 0.24f, pz, 0.54f, 0.45f, 0.54f, 0.90f, 0.88f, 0.84f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
                m.addBox(MatId.TIMBER_DARK, px, sy + 0.69f, pz, 0.34f, postH - 0.45f, 0.34f, 0.36f, 0.23f, 0.14f, 0.7f)
            }
        }
        val rY = sy + postH + 0.24f
        val topY = rY + 2.80f
        m.addQuad(MatId.ROOF_SLATE, sx - hw - 0.68f, rY, sz + hd + 0.68f, sx + hw + 0.68f, rY, sz + hd + 0.68f, sx + hw + 0.68f, topY, sz, sx - hw - 0.68f, topY, sz, 0f, 0f, 5.5f, 2.5f, 0.84f, 0.86f, 0.92f, CustomWorldMat.PALACE_MANSARD)
        m.addQuad(MatId.ROOF_SLATE, sx + hw + 0.68f, rY, sz - hd - 0.68f, sx - hw - 0.68f, rY, sz - hd - 0.68f, sx - hw - 0.68f, topY, sz, sx + hw + 0.68f, topY, sz, 0f, 0f, 5.5f, 2.5f, 0.76f, 0.78f, 0.84f, CustomWorldMat.PALACE_MANSARD)
        m.addShadowQuad(sx, sz, hw + 1.2f, hd + 1.2f, 0.50f)

        // Brick Reverberatory Bronze Smelting Furnace (West end — molten bronze strictly inside hearth!)
        val fx = sx - 4.7f; val fz = sz + 0.2f
        m.addBox(MatId.CHIMNEY_BRICK, fx, sy + 0.24f, fz, 2.95f, 2.35f, 2.75f, 0.92f, 0.84f, 0.78f, 0.5f, CustomWorldMat.SMELTER_BRICK)
        m.addBox(MatId.CANVAS_COLOR, fx + 1.48f, sy + 0.72f, fz, 0.14f, 1.05f, 1.25f, 1.0f, 0.60f, 0.16f, 0.95f, CustomWorldMat.SMELTER_MOLTEN)
        m.addBox(MatId.CANVAS_COLOR, fx, sy + 1.85f, fz, 3.08f, 0.18f, 2.88f, 0.22f, 0.24f, 0.28f, 0.85f, CustomWorldMat.SMELTER_IRON)
        m.addTaperedBox(MatId.CHIMNEY_BRICK, fx - 0.15f, sy + 2.58f, fz, 2.35f, 2.15f, 1.18f, 1.18f, 2.10f, 0.90f, 0.83f, 0.78f, 0.5f, CustomWorldMat.SMELTER_BRICK)
        m.addBox(MatId.CHIMNEY_BRICK, fx - 0.15f, sy + 4.68f, fz, 1.16f, 3.90f, 1.16f, 0.90f, 0.83f, 0.78f, 0.5f, CustomWorldMat.SMELTER_BRICK)
        m.addBox(MatId.STONE_LIGHT, fx - 0.15f, sy + 8.56f, fz, 1.38f, 0.24f, 1.38f, 0.94f, 0.92f, 0.88f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)

        // Circular Earthen Vertical Bronze Casting Pit + Iron-Banded Mold + Molten Bronze Top
        val pitX = sx - 1.2f; val pitZ = sz + 0.3f
        m.addCylinder(MatId.STONE_LIGHT, pitX, sy + 0.24f, pitZ, 1.45f, 1.40f, 0.42f, 12, 0.84f, 0.82f, 0.78f, CustomWorldMat.FORTRESS_ASHLAR)
        m.addCylinder(MatId.CANVAS_COLOR, pitX, sy + 0.54f, pitZ, 0.56f, 0.48f, 1.18f, 10, 0.46f, 0.38f, 0.32f, CustomWorldMat.SMELTER_IRON)
        m.addCylinder(MatId.CANVAS_COLOR, pitX, sy + 1.70f, pitZ, 0.40f, 0.40f, 0.08f, 10, 1.0f, 0.62f, 0.18f, CustomWorldMat.SMELTER_MOLTEN)

        // Horizontal Heavy Oak Cannon-Barrel Boring Lathe (East side of casting shed!)
        val lx = sx + 3.2f; val lz = sz - 1.1f
        m.addBox(MatId.TIMBER_DARK, lx, sy + 0.24f, lz - 0.46f, 5.20f, 0.84f, 0.26f, 0.38f, 0.25f, 0.15f, 0.7f)
        m.addBox(MatId.TIMBER_DARK, lx, sy + 0.24f, lz + 0.46f, 5.20f, 0.84f, 0.26f, 0.38f, 0.25f, 0.15f, 0.7f)
        m.addBox(MatId.TIMBER_DARK, lx - 2.25f, sy + 0.24f, lz, 0.55f, 1.72f, 1.30f, 0.36f, 0.23f, 0.14f, 0.7f)
        m.addBox(MatId.TIMBER_DARK, lx + 2.25f, sy + 0.24f, lz, 0.55f, 1.72f, 1.30f, 0.36f, 0.23f, 0.14f, 0.7f)
        addBronzeCannonBarrel(m, lx - 1.95f, sy + 1.46f, lz, 1f, 0f, 0f, length = 2.55f, breechR = 0.24f, muzzleR = 0.16f)
        m.addBeam(MatId.CANVAS_COLOR, lx + 0.55f, sy + 1.46f, lz, lx + 2.65f, sy + 1.46f, lz, 0.075f, 0.075f, 8, 0.34f, 0.38f, 0.44f, CustomWorldMat.SMELTER_IRON)
        m.addSpokedWheel(lx + 2.68f, sy + 1.46f, lz, radius = 0.72f, alongZAxis = false, spokes = 8)

        // Stone Cooling Water Trough (live animated water quad!) + Gleaming Bronze Ingots Stack
        val qx = sx + 2.6f; val qz = sz + 2.3f
        m.addBox(MatId.STONE_LIGHT, qx, sy + 0.24f, qz, 2.45f, 0.86f, 1.38f, 0.84f, 0.82f, 0.78f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
        m.addWaterQuad(qx, sy + 1.02f, qz, 1.02f, 0.48f)
        for (row in 0..2) {
            for (col in 0..(2 - row)) {
                val ix = sx + 5.05f + (col - (2 - row) * 0.5f) * 0.38f
                val iy = sy + 0.26f + row * 0.20f
                m.addBox(MatId.CANVAS_COLOR, ix, iy, sz + 2.35f, 0.32f, 0.18f, 0.88f, 0.86f, 0.68f, 0.26f, 0.85f, CustomWorldMat.PALACE_GOLD)
            }
        }
    }

    private fun buildProvingBatteryPavilion(m: ArsenalMeshBuilder) {
        val px = 10.6f; val pz = -8.2f
        val hw = 6.8f; val hd = 4.6f
        val py = m.gy(px, pz)
        val postH = 4.15f

        // Raised fortress-stone Artillery Carriage Assembly & Proving Terrace
        m.addBox(MatId.STONE_LIGHT, px, py - 0.14f, pz, hw * 2f + 0.5f, 0.48f, hd * 2f + 0.5f, 0.88f, 0.86f, 0.82f, 0.45f, CustomWorldMat.FORTRESS_ASHLAR)
        m.addBox(MatId.CHIMNEY_BRICK, px, py + 0.34f, pz - hd + 0.26f, hw * 2f, postH, 0.46f, 0.92f, 0.84f, 0.78f, 0.5f, CustomWorldMat.SMELTER_BRICK)
        m.addBox(MatId.CANVAS_COLOR, px, py + 1.55f, pz - hd + 0.54f, 5.4f, 2.35f, 0.08f, 0.78f, 0.15f, 0.17f, 0.8f, CustomWorldMat.RALLY_VELVET_DAMASK)
        m.addBox(MatId.CANVAS_COLOR, px, py + 1.65f, pz - hd + 0.59f, 5.1f, 0.14f, 0.06f, 0.95f, 0.79f, 0.30f, 0.85f, CustomWorldMat.PALACE_GOLD)
        m.addBox(MatId.CANVAS_COLOR, px, py + 3.68f, pz - hd + 0.59f, 5.1f, 0.14f, 0.06f, 0.95f, 0.79f, 0.30f, 0.85f, CustomWorldMat.PALACE_GOLD)
        for (sx in floatArrayOf(px - 4.5f, px, px + 4.5f)) {
            m.addHeraldicShield(sx, py + 2.32f, pz - hd + 0.60f, 0f, 0.78f, 0.15f, 0.17f)
        }

        // Open timber arcade posts + charcoal slate roof + imperial crimson & ivory striped awning valance
        for (cx in floatArrayOf(px - hw + 0.3f, px - 2.3f, px + 2.3f, px + hw - 0.3f)) {
            m.addBox(MatId.TIMBER_DARK, cx, py + 0.34f, pz + hd - 0.3f, 0.34f, postH, 0.34f, 0.36f, 0.23f, 0.14f, 0.7f)
        }
        val rY = py + postH + 0.34f
        val topY = rY + 2.85f
        m.addQuad(MatId.ROOF_SLATE, px - hw - 0.68f, rY, pz + hd + 0.68f, px + hw + 0.68f, rY, pz + hd + 0.68f, px + hw + 0.68f, topY, pz, px - hw - 0.68f, topY, pz, 0f, 0f, 5.5f, 2.5f, 0.84f, 0.86f, 0.92f, CustomWorldMat.PALACE_MANSARD)
        m.addQuad(MatId.ROOF_SLATE, px + hw + 0.68f, rY, pz - hd - 0.68f, px - hw - 0.68f, rY, pz - hd - 0.68f, px - hw - 0.68f, topY, pz, px + hw + 0.68f, topY, pz, 0f, 0f, 5.5f, 2.5f, 0.76f, 0.78f, 0.84f, CustomWorldMat.PALACE_MANSARD)
        for (s in 0 until 10) {
            val sx = px - hw + 0.68f + s * 1.36f
            val isCrimson = s % 2 == 0
            m.addBox(
                MatId.CANVAS_COLOR, sx, py + postH - 0.24f, pz + hd + 0.38f, 1.34f, 0.58f, 0.14f,
                if (isCrimson) 0.78f else 0.96f, if (isCrimson) 0.16f else 0.92f, if (isCrimson) 0.18f else 0.84f, 0.75f
            )
        }
        for (lx in floatArrayOf(px - 3.2f, px + 3.2f)) {
            m.addWroughtIronLantern(lx, rY - 0.62f, pz + hd - 0.42f, scale = 0.74f, warmTint = true)
        }
        m.addShadowQuad(px, pz, hw + 1.2f, hd + 1.2f, 0.48f)

        // 3 ULTRA-DETAILED FINISHED ANNO 1800 BRONZE CANNONS ON 4-WHEELED SPOKED OAK CARRIAGES!
        for (cx in floatArrayOf(px - 4.2f, px, px + 4.2f)) {
            addDetailedBronzeCannonOnCarriage(m, cx, py + 0.34f, pz + 0.85f, facingSouth = true)
        }

        // Stacked Matte-Black Iron Cannonball Pyramids + Banded Gunpowder Kegs & Artillery Rammer Racks!
        addCannonballPyramid(m, px - 2.15f, py + 0.34f, pz + 2.35f, ballR = 0.155f)
        addCannonballPyramid(m, px + 2.15f, py + 0.34f, pz + 2.35f, ballR = 0.155f)
        for (kx in floatArrayOf(px - 5.85f, px + 5.85f)) {
            m.addCylinder(MatId.TIMBER_DARK, kx, py + 0.34f, pz + 2.35f, 0.32f, 0.32f, 0.86f, 10, 0.38f, 0.25f, 0.15f)
            m.addCylinder(MatId.CANVAS_COLOR, kx, py + 0.50f, pz + 2.35f, 0.335f, 0.335f, 0.06f, 10, 0.76f, 0.16f, 0.16f, CustomWorldMat.RALLY_VELVET_DAMASK, capTop = false)
            m.addCylinder(MatId.CANVAS_COLOR, kx, py + 1.00f, pz + 2.35f, 0.335f, 0.335f, 0.06f, 10, 0.24f, 0.26f, 0.30f, CustomWorldMat.SMELTER_IRON, capTop = false)
            m.addBeam(MatId.TIMBER_BARN, kx, py + 0.34f, pz + 1.55f, kx, py + 2.65f, pz + 1.25f, 0.030f, 0.028f, 5, 0.78f, 0.60f, 0.36f)
            m.addCylinder(MatId.CANVAS_COLOR, kx, py + 2.48f, pz + 1.26f, 0.11f, 0.11f, 0.28f, 8, 0.90f, 0.86f, 0.76f)
        }
    }

    private fun buildArtilleryYardAndTrees(m: ArsenalMeshBuilder) {
        // Heavy 4-Wheeled Spoked European Artillery Munitions Wagon carrying a strapped spare bronze cannon barrel!
        val wx = 9.4f; val wz = 8.4f
        val wy = m.gy(wx, wz)
        val deckY = m.addEuropeanCargoWagonChassis(wx, wz, blanketR = 0.78f, blanketG = 0.16f, blanketB = 0.18f)
        m.addBox(MatId.TIMBER_DARK, wx - 0.65f, deckY + 0.02f, wz, 0.24f, 0.28f, 1.10f, 0.42f, 0.28f, 0.16f, 0.7f)
        m.addBox(MatId.TIMBER_DARK, wx + 0.35f, deckY + 0.02f, wz, 0.24f, 0.28f, 1.10f, 0.42f, 0.28f, 0.16f, 0.7f)
        addBronzeCannonBarrel(m, wx - 1.55f, deckY + 0.42f, wz, 1f, 0f, 0f, length = 2.55f, breechR = 0.235f, muzzleR = 0.155f)

        // Yard Cannonball Supply Depot Pyramids + Gunpowder Casks + Spare Spoked Artillery Carriage Wheels!
        addCannonballPyramid(m, wx - 3.6f, wy + 0.04f, wz + 2.9f, ballR = 0.165f)
        addCannonballPyramid(m, wx - 2.0f, wy + 0.04f, wz + 2.9f, ballR = 0.165f)
        for (bx in floatArrayOf(wx + 0.2f, wx + 1.05f, wx + 1.9f)) {
            m.addCylinder(MatId.TIMBER_DARK, bx, wy + 0.04f, wz + 3.0f, 0.34f, 0.34f, 0.92f, 10, 0.40f, 0.26f, 0.16f)
            m.addCylinder(MatId.CANVAS_COLOR, bx, wy + 0.24f, wz + 3.0f, 0.355f, 0.355f, 0.06f, 10, 0.24f, 0.26f, 0.30f, CustomWorldMat.SMELTER_IRON, capTop = false)
            m.addCylinder(MatId.CANVAS_COLOR, bx, wy + 0.76f, wz + 3.0f, 0.355f, 0.355f, 0.06f, 10, 0.76f, 0.16f, 0.16f, CustomWorldMat.RALLY_VELVET_DAMASK, capTop = false)
        }
        val wrX = 15.2f; val wrZ = 11.8f
        val wrY = m.gy(wrX, wrZ)
        m.addBeam(MatId.TIMBER_DARK, wrX - 1.5f, wrY + 0.62f, wrZ, wrX + 1.5f, wrY + 0.62f, wrZ, 0.08f, 0.08f, 5, 0.40f, 0.26f, 0.16f, capEnds = true)
        for (offX in floatArrayOf(-0.95f, 0f, 0.95f)) {
            m.addSpokedWheel(wrX + offX, wrY + 0.56f, wrZ + 0.18f, radius = 0.52f, alongZAxis = true, spokes = 8)
        }

        // 4 Living Alpha-Cutout Oak Trees (MatId.TREE_LEAVES + CustomWorldMat.NONE — ZERO clay spheres!)
        m.addLivingOakTree(-17.8f, -13.8f, scale = 0.94f, seed = 6201)
        m.addLivingOakTree(17.8f, -13.6f, scale = 0.94f, seed = 6202)
        m.addLivingOakTree(17.6f, 13.4f, scale = 0.98f, seed = 6203)
        m.addLivingOakTree(-17.8f, 13.8f, scale = 0.90f, seed = 6204)
    }

    /** 60fps Animated Royal Bronze Cannon Founder (11-float WorkerVertBuf carrying bronze rammer/ladle & iron cannonball!). */
    fun buildCannonWorkerUnitMesh(): CannonWorkerUnitMesh {
        val body = WorldTextileCommon.WorkerVertBuf()
        val coat = WorldTextileCommon.WorkerVertBuf()
        val prop = WorldTextileCommon.WorkerVertBuf()

        // Heavy foundry boots, dark trousers, fireproof charcoal leather apron & cap
        body.addBox(-0.11f, 0.00f, 0.02f, 0.14f, 0.24f, 0.23f, 0.20f, 0.16f, 0.13f)
        body.addBox(0.11f, 0.00f, 0.02f, 0.14f, 0.24f, 0.23f, 0.20f, 0.16f, 0.13f)
        body.addBox(-0.11f, 0.24f, 0.0f, 0.15f, 0.54f, 0.17f, 0.26f, 0.24f, 0.24f)
        body.addBox(0.11f, 0.24f, 0.0f, 0.15f, 0.54f, 0.17f, 0.26f, 0.24f, 0.24f)
        body.addBox(0.0f, 0.38f, 0.145f, 0.35f, 0.82f, 0.055f, 0.28f, 0.22f, 0.18f)
        body.addBox(0.0f, 0.74f, 0.0f, 0.44f, 0.09f, 0.30f, 0.22f, 0.16f, 0.12f)
        body.addBox(-0.24f, 0.88f, 0.14f, 0.10f, 0.10f, 0.26f, 0.90f, 0.72f, 0.58f)
        body.addBox(0.24f, 0.92f, 0.16f, 0.10f, 0.10f, 0.28f, 0.90f, 0.72f, 0.58f)
        body.addBox(0.0f, 1.38f, 0.0f, 0.13f, 0.09f, 0.13f, 0.90f, 0.72f, 0.58f)
        body.addBox(0.0f, 1.46f, 0.0f, 0.22f, 0.23f, 0.22f, 0.92f, 0.74f, 0.60f)
        body.addBox(0.0f, 1.66f, -0.01f, 0.26f, 0.10f, 0.26f, 0.24f, 0.20f, 0.20f)

        // Dynamically tinted imperial artillery founder tunic & sleeves
        coat.addBox(0.0f, 0.80f, 0.0f, 0.42f, 0.58f, 0.28f, 1.0f, 1.0f, 1.0f)
        coat.addBox(-0.26f, 0.96f, 0.02f, 0.13f, 0.36f, 0.15f, 0.94f, 0.94f, 0.94f)
        coat.addBox(0.26f, 0.96f, 0.02f, 0.13f, 0.36f, 0.15f, 0.94f, 0.94f, 0.94f)

        // Right hand long bronze casting ladle/rammer + left hand heavy matte-black iron cannonball!
        prop.addBox(0.28f, 0.20f, 0.20f, 0.055f, 1.72f, 0.055f, 0.66f, 0.48f, 0.28f)
        prop.addBox(0.28f, 1.88f, 0.20f, 0.16f, 0.16f, 0.16f, 0.88f, 0.70f, 0.28f)
        prop.addBox(-0.24f, 0.80f, 0.30f, 0.22f, 0.22f, 0.22f, 0.20f, 0.22f, 0.26f)

        return CannonWorkerUnitMesh(body.toArray(), coat.toArray(), prop.toArray())
    }

    fun buildCannonWorkerActors(): List<CannonWorkerActor> = listOf(
        // 2 Bronze Founders tending the SW Reverberatory Furnace & Vertical Casting Mold Pit
        CannonWorkerActor(CannonWorkerRole.BRONZE_FOUNDER, -12.6f, 9.2f, 1.55f, 0.78f, 0.22f, 0.20f, 0.3f, 0),
        CannonWorkerActor(CannonWorkerRole.BRONZE_FOUNDER, -10.8f, 10.6f, 3.10f, 0.84f, 0.78f, 0.66f, 1.9f, 0),
        // 2 Barrel Borers operating the Horizontal Oak Boring Lathe & Cooling Water Trough
        CannonWorkerActor(CannonWorkerRole.BARREL_BORER, -7.6f, 6.2f, 0.05f, 0.72f, 0.24f, 0.24f, 0.9f, 0),
        CannonWorkerActor(CannonWorkerRole.BARREL_BORER, -7.2f, 10.2f, 1.50f, 0.44f, 0.38f, 0.34f, 3.1f, 0),
        // 2 Master Artillerymen inspecting the 3 Bronze Cannons on the NE Proving Battery & SE Wagon
        CannonWorkerActor(CannonWorkerRole.BARREL_BORER, 9.2f, -4.6f, 3.14f, 0.78f, 0.18f, 0.20f, 4.2f, 0),
        CannonWorkerActor(CannonWorkerRole.BARREL_BORER, 12.2f, 6.2f, 1.60f, 0.26f, 0.38f, 0.56f, 5.0f, 0),
        // 2 Ordnance Porters patrolling between Foundry Gantry, Casting Shed, Proving Battery & Wagon
        CannonWorkerActor(CannonWorkerRole.ORDNANCE_PORTER, 0f, 0f, 0f, 0.76f, 0.20f, 0.20f, 0.0f, 0),
        CannonWorkerActor(CannonWorkerRole.ORDNANCE_PORTER, 0f, 0f, 0f, 0.48f, 0.32f, 0.24f, 2.5f, 1)
    )
}
