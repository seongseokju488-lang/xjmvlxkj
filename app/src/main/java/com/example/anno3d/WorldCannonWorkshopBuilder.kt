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
 * Distinct Architectural Form #4: Domed Cylindrical Brick Bronze-Casting Rotunda, 15m Blast-Furnace
 * Smokestack, Vertical Cannon-Boring Derrick Tower & Fortress Proving Gun-Bastion ("아노 대포 제작소").
 *
 * Designed specifically for heavy 18th-century bronze ordnance founding & artillery proving:
 *  - Perimeter: Heavy soot-dark fortress masonry walls, cast-iron cannonball-finial piers, and
 *    West & South arched foundry gates crowned with sculpted crossed bronze cannons
 *  - NW Hero Landmark (-10.4, -7.8): Monumental Cylindrical Soot-Weathered Brick Bronze-Casting
 *    Rotunda (r = 5.6m) braced by 8 exterior brick buttresses & iron tension hoops, realistic
 *    6-pane arched foundry windows (ZERO SMELTER_MOLTEN), Oxidized Verdigris-Copper Ribbed Dome
 *    with circular steam cupola, plus a colossal 15.2-meter Tapered Octagonal Iron-Banded Blast
 *    Furnace Smokestack at (-16.4, -12.0)
 *  - SW Sector (-10.8, +8.4): Exposed 8.4-meter 2-Tier Heavy Oak Vertical Cannon-Boring Mill
 *    Derrick Tower suspending a gleaming bronze cannon barrel VERTICALLY over a circular sunken
 *    molten-bronze casting pit + reverberatory furnace hearth + gleaming bronze ingot stacks
 *    + live stone cooling water trough
 *  - NE Sector (+10.8, -7.8): Raised Trapezoidal Fortress-Stone Proving Gun-Bastion Rampart
 *    (h = 1.48m, sloped escarpment, embrasured brick parapet, cobbled artillery ramp — NO shed roof!)
 *    mounting 3 ultra-detailed 3D Bronze Cannons on 4-wheeled spoked oak carriages + iron
 *    cannonball pyramids + powder kegs + tall imperial crimson-gold artillery flagstaff
 *  - SE Sector (+10.4, +8.6): Heavy Artillery Munitions Wagon carrying a strapped spare bronze
 *    cannon barrel, spare spoked carriage wheel rack, cannonball supply depot + 4 living Oaks
 */
object WorldCannonWorkshopBuilder {

    fun buildCannonWorkshop(): WorldArsenalMeshData {
        val m = ArsenalMeshBuilder(WorldGeography.CANNON_WORKSHOP_X, WorldGeography.CANNON_WORKSHOP_Z)
        buildFoundryYardAndBastionWalls(m)
        buildDomedBronzeCastingRotunda(m)
        buildVerticalBoringTowerAndCastingPit(m)
        buildFortressProvingGunBastion(m)
        buildArtilleryMunitionsYardAndTrees(m)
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

        for (azOff in floatArrayOf(-0.62f, 0.56f)) {
            val az = cz + azOff * fz
            m.addBeam(MatId.TIMBER_DARK, cx - 0.68f, axleY, az, cx + 0.68f, axleY, az, 0.075f, 0.075f, 6, 0.38f, 0.24f, 0.14f, capEnds = true)
            m.addSpokedWheel(cx - 0.56f, axleY, az, radius = wheelR, alongZAxis = false, spokes = 8)
            m.addSpokedWheel(cx + 0.56f, axleY, az, radius = wheelR, alongZAxis = false, spokes = 8)
        }

        m.addBox(MatId.TIMBER_DARK, cx, axleY + 0.04f, cz, cheekHalfSep * 2f + 0.14f, 0.16f, 1.56f, 0.42f, 0.27f, 0.16f, 0.65f)
        for (side in floatArrayOf(-1f, 1f)) {
            val sx = cx + side * cheekHalfSep
            m.addBox(MatId.TIMBER_BARN, sx, axleY + 0.16f, cz - 0.04f * fz, 0.16f, 0.42f, 1.62f, 0.48f, 0.31f, 0.18f, 0.65f)
            m.addBox(MatId.TIMBER_BARN, sx, axleY + 0.56f, cz + 0.16f * fz, 0.16f, 0.24f, 1.18f, 0.48f, 0.31f, 0.18f, 0.65f)
            m.addBox(MatId.TIMBER_BARN, sx, axleY + 0.78f, cz + 0.36f * fz, 0.16f, 0.18f, 0.72f, 0.46f, 0.30f, 0.17f, 0.65f)
            m.addBox(MatId.CANVAS_COLOR, sx, axleY + 0.94f, cz + 0.34f * fz, 0.18f, 0.10f, 0.34f, 0.24f, 0.27f, 0.32f, 0.85f, CustomWorldMat.SMELTER_IRON)
            m.addBox(MatId.CANVAS_COLOR, sx + side * 0.09f, axleY + 0.42f, cz + 0.34f * fz, 0.04f, 0.52f, 0.10f, 0.24f, 0.27f, 0.32f, 0.85f, CustomWorldMat.SMELTER_IRON)
        }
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

    private fun buildFoundryYardAndBastionWalls(m: ArsenalMeshBuilder) {
        // Soot-dark industrial cobblestone foundry yard + heavy iron-tracked ordnance haulage lanes
        m.addTerrainPavingQuad(MatId.STONE_LIGHT, -20.4f, -16.4f, 20.4f, 16.4f, 0.055f, 0.25f, 0.80f, 0.79f, 0.77f, CustomWorldMat.MARKET_COBBLESTONE, subX = 8, subZ = 7)
        m.addTerrainPavingQuad(MatId.STONE_LIGHT, -20.5f, -2.5f, 3.2f, 2.8f, 0.085f, 0.28f, 0.86f, 0.84f, 0.80f, CustomWorldMat.FORTRESS_ASHLAR, subX = 5, subZ = 2)
        m.addTerrainPavingQuad(MatId.STONE_LIGHT, -2.8f, -2.5f, 2.8f, 16.4f, 0.085f, 0.28f, 0.86f, 0.84f, 0.80f, CustomWorldMat.FORTRESS_ASHLAR, subX = 2, subZ = 5)

        // Central Iron-Ringed Artillery Turntable Plaza (0, 0.4)
        val cy0 = m.gy(0f, 0.4f)
        m.addCylinder(MatId.STONE_LIGHT, 0f, cy0 + 0.05f, 0.4f, 2.75f, 2.66f, 0.09f, 12, 0.82f, 0.80f, 0.77f, CustomWorldMat.FORTRESS_ASHLAR)
        m.addCylinder(MatId.CANVAS_COLOR, 0f, cy0 + 0.13f, 0.4f, 2.22f, 2.22f, 0.045f, 16, 0.24f, 0.26f, 0.30f, CustomWorldMat.SMELTER_IRON)
        m.addCylinder(MatId.CANVAS_COLOR, 0f, cy0 + 0.16f, 0.4f, 0.72f, 0.66f, 0.05f, 12, 0.78f, 0.16f, 0.18f, CustomWorldMat.RALLY_VELVET_DAMASK)

        fun addHeavyWallSegZ(x0: Float, x1: Float, lz: Float) {
            val len = x1 - x0
            if (len < 0.8f) return
            val cx = (x0 + x1) * 0.5f
            val y = m.gy(cx, lz)
            m.addBox(MatId.STONE_LIGHT, cx, y - 0.14f, lz, len, 1.24f, 0.66f, 0.74f, 0.72f, 0.70f, 0.45f, CustomWorldMat.FORTRESS_ASHLAR)
            m.addBox(MatId.WALL_BRICK, cx, y + 1.10f, lz, len + 0.06f, 0.18f, 0.74f, 0.70f, 0.36f, 0.28f, 0.50f, CustomWorldMat.SMELTER_BRICK)
            m.addBox(MatId.CANVAS_COLOR, cx, y + 1.80f, lz, len, 0.06f, 0.06f, 0.20f, 0.22f, 0.26f, 0.8f, CustomWorldMat.SMELTER_IRON)
            val pickets = (len / 1.0f).toInt().coerceAtLeast(2)
            for (i in 1 until pickets) {
                val px = x0 + len * (i.toFloat() / pickets)
                val py = m.gy(px, lz)
                m.addCylinder(MatId.CANVAS_COLOR, px, py + 1.26f, lz, 0.024f, 0.020f, 0.64f, 4, 0.20f, 0.22f, 0.26f, CustomWorldMat.SMELTER_IRON)
            }
        }

        fun addHeavyWallSegX(lx: Float, z0: Float, z1: Float) {
            val len = z1 - z0
            if (len < 0.8f) return
            val cz = (z0 + z1) * 0.5f
            val y = m.gy(lx, cz)
            m.addBox(MatId.STONE_LIGHT, lx, y - 0.14f, cz, 0.66f, 1.24f, len, 0.74f, 0.72f, 0.70f, 0.45f, CustomWorldMat.FORTRESS_ASHLAR)
            m.addBox(MatId.WALL_BRICK, lx, y + 1.10f, cz, 0.74f, 0.18f, len + 0.06f, 0.70f, 0.36f, 0.28f, 0.50f, CustomWorldMat.SMELTER_BRICK)
            m.addBox(MatId.CANVAS_COLOR, lx, y + 1.80f, cz, 0.06f, 0.06f, len, 0.20f, 0.22f, 0.26f, 0.8f, CustomWorldMat.SMELTER_IRON)
            val pickets = (len / 1.0f).toInt().coerceAtLeast(2)
            for (i in 1 until pickets) {
                val pz = z0 + len * (i.toFloat() / pickets)
                val py = m.gy(lx, pz)
                m.addCylinder(MatId.CANVAS_COLOR, lx, py + 1.26f, pz, 0.024f, 0.020f, 0.64f, 4, 0.20f, 0.22f, 0.26f, CustomWorldMat.SMELTER_IRON)
            }
        }

        // North & East continuous heavy bastion walls; West & South Ordnance Gateways
        addHeavyWallSegZ(-20.4f, 20.4f, -16.4f)
        addHeavyWallSegX(20.4f, -16.4f, 16.4f)
        addHeavyWallSegZ(-20.4f, -3.1f, 16.4f); addHeavyWallSegZ(3.1f, 20.4f, 16.4f)
        addHeavyWallSegX(-20.4f, -16.4f, -3.1f); addHeavyWallSegX(-20.4f, 3.1f, 16.4f)

        // Corner Piers topped with Oversized Matte-Black Iron Cannonball Finials & Lanterns
        for (px in floatArrayOf(-20.4f, 20.4f)) {
            for (pz in floatArrayOf(-16.4f, 16.4f)) {
                val y = m.gy(px, pz)
                m.addBox(MatId.STONE_LIGHT, px, y - 0.14f, pz, 1.20f, 2.38f, 1.20f, 0.76f, 0.74f, 0.71f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
                m.addTaperedBox(MatId.WALL_BRICK, px, y + 2.24f, pz, 1.32f, 1.32f, 0.94f, 0.94f, 0.26f, 0.72f, 0.36f, 0.28f, 0.5f, CustomWorldMat.SMELTER_BRICK)
                m.addSphere(MatId.CANVAS_COLOR, px, y + 2.78f, pz, 0.36f, 0.36f, 0.36f, 5, 10, 0.18f, 0.20f, 0.24f, CustomWorldMat.SMELTER_IRON)
            }
        }

        // West Main Imperial Foundry Gatehouse (x = -20.4, z = 0) crowned by Sculpted Crossed Bronze Cannons!
        val gyW = m.gy(-20.4f, 0f)
        for (side in floatArrayOf(-3.10f, 3.10f)) {
            val py = m.gy(-20.4f, side)
            m.addBox(MatId.STONE_LIGHT, -20.4f, py - 0.14f, side, 1.32f, 3.95f, 1.32f, 0.76f, 0.74f, 0.71f, 0.45f, CustomWorldMat.FORTRESS_ASHLAR)
            m.addBox(MatId.WALL_BRICK, -20.4f, py + 3.80f, side, 1.46f, 0.26f, 1.46f, 0.72f, 0.36f, 0.28f, 0.5f, CustomWorldMat.SMELTER_BRICK)
            m.addSphere(MatId.CANVAS_COLOR, -20.4f, py + 4.34f, side, 0.34f, 0.34f, 0.34f, 5, 10, 0.18f, 0.20f, 0.24f, CustomWorldMat.SMELTER_IRON)
            m.addWroughtIronLantern(-20.4f + 0.72f, py + 3.10f, side, scale = 0.84f, warmTint = true)
        }
        m.addBox(MatId.CANVAS_COLOR, -20.4f, gyW + 3.92f, 0f, 0.54f, 0.42f, 6.80f, 0.22f, 0.24f, 0.28f, 0.85f, CustomWorldMat.SMELTER_IRON)
        addBronzeCannonBarrel(m, -20.65f, gyW + 4.25f, -1.65f, 0f, 0.56f, 0.83f, length = 2.60f, breechR = 0.16f, muzzleR = 0.11f)
        addBronzeCannonBarrel(m, -20.65f, gyW + 4.25f, 1.65f, 0f, 0.56f, -0.83f, length = 2.60f, breechR = 0.16f, muzzleR = 0.11f)

        // South Ordnance Gatehouse (x = 0, z = +16.4)
        val gyS = m.gy(0f, 16.4f)
        for (side in floatArrayOf(-3.10f, 3.10f)) {
            val py = m.gy(side, 16.4f)
            m.addBox(MatId.STONE_LIGHT, side, py - 0.14f, 16.4f, 1.32f, 3.85f, 1.32f, 0.76f, 0.74f, 0.71f, 0.45f, CustomWorldMat.FORTRESS_ASHLAR)
            m.addBox(MatId.WALL_BRICK, side, py + 3.70f, 16.4f, 1.44f, 0.26f, 1.44f, 0.72f, 0.36f, 0.28f, 0.5f, CustomWorldMat.SMELTER_BRICK)
            m.addSphere(MatId.CANVAS_COLOR, side, py + 4.22f, 16.4f, 0.32f, 0.32f, 0.32f, 5, 10, 0.18f, 0.20f, 0.24f, CustomWorldMat.SMELTER_IRON)
        }
        m.addBox(MatId.CANVAS_COLOR, 0f, gyS + 3.82f, 16.4f, 6.80f, 0.42f, 0.54f, 0.22f, 0.24f, 0.28f, 0.85f, CustomWorldMat.SMELTER_IRON)
        m.addHeraldicShield(0f, gyS + 4.02f, 16.75f, 0f, 0.78f, 0.15f, 0.17f)
    }

    /**
     * NW HERO LANDMARK (-10.0, -8.2): Monumental Cylindrical Soot-Brick Bronze-Casting Rotunda with
     * Oxidized Verdigris-Copper Ribbed Dome, Steam Cupola & Colossal 15.2-Meter Tapered Octagonal
     * Iron-Banded Blast-Furnace Smokestack!
     */
    private fun buildDomedBronzeCastingRotunda(m: ArsenalMeshBuilder) {
        val rx = -10.0f
        val rz = -8.2f
        val ry = m.gy(rx, rz)
        val rotR = 5.45f
        val plinthH = 1.05f
        val drumH = 5.65f
        val eaveY = ry + plinthH + drumH

        // Heavy circular fortress-ashlar foundation ring + soot-weathered cylindrical brick rotunda drum
        m.addCylinder(MatId.STONE_LIGHT, rx, ry - 0.18f, rz, rotR + 0.52f, rotR + 0.38f, plinthH + 0.18f, 16, 0.76f, 0.74f, 0.71f, CustomWorldMat.FORTRESS_ASHLAR)
        m.addCylinder(MatId.WALL_BRICK, rx, ry + plinthH, rz, rotR, rotR - 0.10f, drumH, 16, 0.72f, 0.36f, 0.28f, CustomWorldMat.SMELTER_BRICK)

        // 3 heavy wrought-iron circumferential tension hoops banding the cylindrical foundry drum
        for (hy in floatArrayOf(ry + plinthH + 1.35f, ry + plinthH + 3.35f, eaveY - 0.45f)) {
            m.addCylinder(MatId.CANVAS_COLOR, rx, hy, rz, rotR + 0.10f, rotR + 0.10f, 0.16f, 16, 0.20f, 0.22f, 0.26f, CustomWorldMat.SMELTER_IRON, capTop = false)
        }
        // Heavy corbeled stone cornice crown ring
        m.addCylinder(MatId.STONE_LIGHT, rx, eaveY - 0.15f, rz, rotR + 0.42f, rotR + 0.24f, 0.38f, 16, 0.84f, 0.82f, 0.78f, CustomWorldMat.FORTRESS_ASHLAR)

        // 8 heavy radial brick buttress piers around the rotunda drum (skip South-East portal face at +45 deg)
        for (i in 0 until 8) {
            val a = i * (2f * PI.toFloat() / 8f)
            val bx = rx + cos(a) * (rotR + 0.20f)
            val bz = rz + sin(a) * (rotR + 0.20f)
            m.addBox(MatId.WALL_BRICK, bx, ry + plinthH, bz, 0.82f, drumH - 0.10f, 0.82f, 0.68f, 0.34f, 0.26f, 0.5f, CustomWorldMat.SMELTER_BRICK)
            m.addTaperedBox(MatId.STONE_LIGHT, bx, eaveY + 0.10f, bz, 0.94f, 0.94f, 0.52f, 0.52f, 0.48f, 0.86f, 0.84f, 0.80f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
        }

        // Realistic 6-pane Casement Foundry Windows on Cardinal Faces (North, South, East, West — ZERO SMELTER_MOLTEN!)
        m.addCasementWindowZ(rx, ry + plinthH + 2.92f, rz - rotR - 0.04f, 1.80f, 2.55f, facingSouth = false, ironGrille = true, withShutters = false)
        m.addCasementWindowX(rx - rotR - 0.04f, ry + plinthH + 2.92f, rz, 1.80f, 2.55f, facingEast = false, ironGrille = true)
        // Grand East Foundry Arched Haulage Portal facing central turntable plaza
        m.addBox(MatId.STONE_LIGHT, rx + rotR + 0.18f, ry + plinthH, rz, 0.88f, 4.10f, 3.40f, 0.82f, 0.80f, 0.76f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
        m.addBox(MatId.TIMBER_DARK, rx + rotR + 0.32f, ry + plinthH, rz, 0.62f, 3.25f, 2.35f, 0.30f, 0.20f, 0.14f, 0.7f)
        m.addWroughtIronLantern(rx + rotR + 0.68f, ry + plinthH + 2.85f, rz - 1.48f, scale = 0.82f, warmTint = true)
        m.addWroughtIronLantern(rx + rotR + 0.68f, ry + plinthH + 2.85f, rz + 1.48f, scale = 0.82f, warmTint = true)
        // South Upper Foundry Window
        m.addCasementWindowZ(rx, ry + plinthH + 2.92f, rz + rotR + 0.04f, 1.80f, 2.55f, facingSouth = true, ironGrille = true, withShutters = false)

        // OXIDIZED VERDIGRIS-COPPER RIBBED FOUNDRY DOME (completely distinct from Armor's dark charcoal slate dome!)
        val domeBaseY = eaveY + 0.22f
        val domeRadii = floatArrayOf(5.30f, 4.95f, 4.15f, 2.95f, 1.65f)
        val domeHeights = floatArrayOf(0.82f, 1.05f, 1.02f, 0.88f)
        var curY = domeBaseY
        for (tier in 0 until 4) {
            val shade = 0.90f + tier * 0.04f
            m.addCylinder(
                MatId.ROOF_SLATE, rx, curY, rz,
                domeRadii[tier], domeRadii[tier + 1], domeHeights[tier], 16,
                0.32f * shade, 0.66f * shade, 0.58f * shade, CustomWorldMat.PALACE_MANSARD, capTop = false
            )
            curY += domeHeights[tier]
        }
        // 8 raised dark-bronze dome ribs curving from cornice to steam cupola
        for (i in 0 until 8) {
            val a = i * (2f * PI.toFloat() / 8f)
            val ca = cos(a); val sa = sin(a)
            m.addBeam(MatId.CANVAS_COLOR, rx + ca * 5.32f, domeBaseY, rz + sa * 5.32f, rx + ca * 3.00f, domeBaseY + 2.85f, rz + sa * 3.00f, 0.09f, 0.08f, 5, 0.22f, 0.44f, 0.39f, CustomWorldMat.SMELTER_IRON)
            m.addBeam(MatId.CANVAS_COLOR, rx + ca * 3.00f, domeBaseY + 2.85f, rz + sa * 3.00f, rx + ca * 1.65f, curY, rz + sa * 1.65f, 0.08f, 0.07f, 5, 0.22f, 0.44f, 0.39f, CustomWorldMat.SMELTER_IRON)
        }
        // Circular Louvered Iron-and-Copper Steam Vent Cupola + Golden Cannon Finial
        m.addCylinder(MatId.CANVAS_COLOR, rx, curY, rz, 1.72f, 1.66f, 1.45f, 12, 0.24f, 0.26f, 0.30f, CustomWorldMat.SMELTER_IRON)
        m.addCone(MatId.ROOF_SLATE, rx, curY + 1.42f, rz, 1.98f, 1.48f, 12, 0.30f, 0.64f, 0.56f, CustomWorldMat.PALACE_MANSARD)
        m.addSphere(MatId.CANVAS_COLOR, rx, curY + 3.08f, rz, 0.28f, 0.28f, 0.28f, 5, 10, 0.95f, 0.78f, 0.28f, CustomWorldMat.PALACE_GOLD)

        // COLOSSAL 15.2-METER TAPERED OCTAGONAL BLAST-FURNACE SMOKESTACK (-16.2, -12.2) linked by a brick flue arch!
        val sx = -16.2f
        val sz = -12.2f
        val sy = m.gy(sx, sz)
        // Brick flue duct connecting Rotunda to Blast-Furnace Smokestack
        m.addBeam(MatId.WALL_BRICK, rx - 3.6f, ry + 3.2f, rz - 2.6f, sx + 0.4f, sy + 3.2f, sz + 0.4f, 0.92f, 0.92f, 6, 0.70f, 0.35f, 0.27f, CustomWorldMat.SMELTER_BRICK)
        // Massive square stone chimney base + 15.2m tapered octagonal iron-banded brick stack
        m.addBox(MatId.STONE_LIGHT, sx, sy - 0.18f, sz, 3.10f, 3.40f, 3.10f, 0.74f, 0.72f, 0.69f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
        m.addCylinder(MatId.WALL_BRICK, sx, sy + 3.20f, sz, 1.46f, 0.86f, 11.40f, 8, 0.72f, 0.36f, 0.28f, CustomWorldMat.SMELTER_BRICK)
        for (bandFrac in floatArrayOf(0.22f, 0.46f, 0.70f, 0.92f)) {
            val byBand = sy + 3.20f + 11.40f * bandFrac
            val brBand = 1.48f - 0.60f * bandFrac
            m.addCylinder(MatId.CANVAS_COLOR, sx, byBand, sz, brBand + 0.06f, brBand + 0.06f, 0.22f, 8, 0.20f, 0.22f, 0.26f, CustomWorldMat.SMELTER_IRON, capTop = false)
        }
        // Corbeled cast-iron smokestack crown collar
        m.addCylinder(MatId.STONE_LIGHT, sx, sy + 14.55f, sz, 1.12f, 1.24f, 0.52f, 8, 0.80f, 0.78f, 0.74f, CustomWorldMat.FORTRESS_ASHLAR)
        m.addCylinder(MatId.CANVAS_COLOR, sx, sy + 15.05f, sz, 1.02f, 0.94f, 0.32f, 8, 0.16f, 0.18f, 0.22f, CustomWorldMat.SMELTER_IRON)

        m.addShadowQuad(rx, rz, rotR + 1.5f, rotR + 1.5f, 0.52f)
    }

    /**
     * SW SECTOR (-10.8, +8.4): Exposed 8.4-Meter 2-Tier Heavy Oak Vertical Cannon-Boring Mill Derrick Tower
     * suspending a gleaming 3.2m bronze cannon barrel VERTICALLY inside a timber boring rig over a circular
     * sunken molten-bronze casting pit + reverberatory hearth + stacked bronze ingots + live cooling trough!
     */
    private fun buildVerticalBoringTowerAndCastingPit(m: ArsenalMeshBuilder) {
        val bx = -10.8f
        val bz = 8.4f
        val by = m.gy(bx, bz)

        // Heavy stone industrial casting apron
        m.addBox(MatId.STONE_LIGHT, bx, by - 0.14f, bz, 12.6f, 0.30f, 10.2f, 0.78f, 0.76f, 0.73f, 0.45f, CustomWorldMat.FORTRESS_ASHLAR)
        val floorY = by + 0.16f

        // 1. CIRCULAR SUNKEN MOLTEN-BRONZE CASTING PIT (centered at x = -11.4, z = 8.2)
        val tx = -11.4f
        val tz = 8.2f
        m.addCylinder(MatId.STONE_LIGHT, tx, floorY, tz, 2.30f, 2.22f, 0.46f, 12, 0.80f, 0.78f, 0.74f, CustomWorldMat.FORTRESS_ASHLAR)
        // Molten glowing bronze strictly recessed inside the circular stone pit ring!
        m.addCylinder(MatId.CANVAS_COLOR, tx, floorY + 0.14f, tz, 1.52f, 1.52f, 0.22f, 12, 1.0f, 0.54f, 0.14f, CustomWorldMat.SMELTER_MOLTEN)

        // 2. EXPOSED 8.4m-TALL 2-TIER HEAVY OAK VERTICAL CANNON-BORING DERRICK TOWER directly straddling the pit!
        val colOff = 2.45f
        val tier1Y = floorY + 4.05f
        val tier2Y = floorY + 7.55f
        for (sx in floatArrayOf(-colOff, colOff)) {
            for (sz in floatArrayOf(-colOff, colOff)) {
                // Slightly battered heavy timber corner leg rising 7.6m to hoist head
                m.addBeam(MatId.TIMBER_DARK, tx + sx, floorY, tz + sz, tx + sx * 0.74f, tier2Y, tz + sz * 0.74f, 0.22f, 0.18f, 6, 0.38f, 0.24f, 0.14f, capEnds = true)
            }
        }
        // Mid-tier timber catwalk deck & diagonal X-bracing
        m.addBox(MatId.TIMBER_BARN, tx, tier1Y, tz - colOff * 0.86f, colOff * 1.95f, 0.24f, 0.34f, 0.54f, 0.36f, 0.20f, 0.65f)
        m.addBox(MatId.TIMBER_BARN, tx, tier1Y, tz + colOff * 0.86f, colOff * 1.95f, 0.24f, 0.34f, 0.54f, 0.36f, 0.20f, 0.65f)
        m.addBox(MatId.TIMBER_BARN, tx - colOff * 0.86f, tier1Y, tz, 0.34f, 0.24f, colOff * 1.95f, 0.54f, 0.36f, 0.20f, 0.65f)
        m.addBox(MatId.TIMBER_BARN, tx + colOff * 0.86f, tier1Y, tz, 0.34f, 0.24f, colOff * 1.95f, 0.54f, 0.36f, 0.20f, 0.65f)
        // Diagonal timber X-braces on North & West faces of the derrick tower
        m.addBeam(MatId.TIMBER_BARN, tx - colOff, floorY + 0.2f, tz - colOff, tx + colOff * 0.86f, tier1Y, tz - colOff * 0.86f, 0.10f, 0.10f, 5, 0.48f, 0.32f, 0.18f)
        m.addBeam(MatId.TIMBER_BARN, tx + colOff, floorY + 0.2f, tz - colOff, tx - colOff * 0.86f, tier1Y, tz - colOff * 0.86f, 0.10f, 0.10f, 5, 0.48f, 0.32f, 0.18f)
        m.addBeam(MatId.TIMBER_BARN, tx - colOff, floorY + 0.2f, tz - colOff, tx - colOff * 0.86f, tier1Y, tz + colOff * 0.86f, 0.10f, 0.10f, 5, 0.48f, 0.32f, 0.18f)
        m.addBeam(MatId.TIMBER_BARN, tx - colOff, floorY + 0.2f, tz + colOff, tx - colOff * 0.86f, tier1Y, tz - colOff * 0.86f, 0.10f, 0.10f, 5, 0.48f, 0.32f, 0.18f)

        // Upper Hoist Head Frame + Small Pyramidal Copper Cap Roof over the Windlass Gear!
        m.addBox(MatId.TIMBER_DARK, tx, tier2Y - 0.15f, tz, colOff * 1.65f, 0.36f, colOff * 1.65f, 0.36f, 0.23f, 0.14f, 0.7f)
        m.addCone(MatId.ROOF_SLATE, tx, tier2Y + 0.20f, tz, 2.85f, 1.35f, 4, 0.30f, 0.64f, 0.56f, CustomWorldMat.PALACE_MANSARD)
        // Giant Iron Hoist Pulley Wheel + Heavy Vertical Chain suspending a GLEAMING 3.2m BRONZE CANNON BARREL VERTICALLY!
        m.addCylinder(MatId.CANVAS_COLOR, tx, tier2Y - 0.65f, tz, 0.62f, 0.62f, 0.22f, 10, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON)
        m.addBeam(MatId.CANVAS_COLOR, tx, tier2Y - 0.65f, tz, tx, floorY + 4.95f, tz, 0.048f, 0.048f, 6, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON)
        // Vertically suspended gleaming cast-bronze cannon barrel (muzzle pointing straight up into the boring spindle!)
        addBronzeCannonBarrel(
            m,
            breechX = tx, breechY = floorY + 1.55f, breechZ = tz,
            dirX = 0f, dirY = 1f, dirZ = 0f,
            length = 3.15f, breechR = 0.34f, muzzleR = 0.22f
        )

        // 3. COMPACT BRICK REVERBERATORY MELTING HEARTH (West side x = -15.4, z = 11.4) + Live Cooling Trough + Bronze Ingot Stacks!
        val hx = -15.4f
        val hz = 11.4f
        m.addBox(MatId.WALL_BRICK, hx, floorY, hz, 2.40f, 1.50f, 2.20f, 0.74f, 0.36f, 0.28f, 0.5f, CustomWorldMat.SMELTER_BRICK)
        m.addBox(MatId.CANVAS_COLOR, hx + 0.65f, floorY + 0.82f, hz, 1.15f, 0.45f, 1.15f, 1.0f, 0.52f, 0.14f, 0.9f, CustomWorldMat.SMELTER_MOLTEN)
        m.addTaperedBox(MatId.WALL_BRICK, hx - 0.15f, floorY + 1.50f, hz, 2.15f, 2.00f, 0.95f, 0.95f, 2.25f, 0.72f, 0.36f, 0.28f, 0.5f, CustomWorldMat.SMELTER_BRICK)
        m.addBox(MatId.WALL_BRICK, hx - 0.15f, floorY + 3.75f, hz, 0.92f, 2.40f, 0.92f, 0.70f, 0.35f, 0.27f, 0.5f, CustomWorldMat.SMELTER_BRICK)

        // Live stone cooling water trough (East side of SW apron x = -6.6, z = 8.4)
        m.addBox(MatId.STONE_LIGHT, -6.6f, floorY, 8.4f, 1.45f, 0.78f, 3.60f, 0.80f, 0.78f, 0.74f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
        m.addWaterQuad(-6.6f, floorY + 0.64f, 8.4f, 0.52f, 1.58f)

        // Gleaming Stacked Cast-Bronze Ingot Bars ready for the furnace (x = -6.8, z = 11.8)
        for (row in 0..2) {
            for (col in 0..2) {
                m.addTaperedBox(
                    MatId.CANVAS_COLOR,
                    -7.35f + col * 0.52f, floorY + row * 0.20f, 11.8f,
                    0.44f, 0.92f, 0.36f, 0.84f, 0.19f,
                    0.86f, 0.66f, 0.26f, 0.85f, CustomWorldMat.PALACE_GOLD
                )
            }
        }
    }

    /**
     * NE SECTOR (+10.8, -8.2): OPEN-AIR RAISED TRAPEZOIDAL FORTRESS-STONE PROVING GUN-BASTION RAMPART!
     * Sloped fortified ashlar escarpment (1.48m tall) + embrasured brick parapet + cobbled artillery ramp
     * mounting 3 ULTRA-DETAILED BRONZE CANNONS ON 4-WHEELED SPOKED CARRIAGES aimed south, flanked by
     * iron cannonball pyramids, powder kegs & a soaring imperial crimson-gold artillery flagstaff!
     */
    private fun buildFortressProvingGunBastion(m: ArsenalMeshBuilder) {
        val px = 10.8f
        val pz = -8.2f
        val hw = 6.8f
        val hd = 4.9f
        val py = m.gy(px, pz)
        val deckH = 1.48f
        val deckY = py + deckH

        // Sloped Battered Fortress-Stone Bastion Platform (trapezoidal fortress escarpment — ZERO rectangular shed roof!)
        m.addTaperedBox(
            MatId.STONE_LIGHT, px, py - 0.18f, pz,
            hw * 2f + 1.20f, hd * 2f + 1.20f,
            hw * 2f, hd * 2f,
            deckH + 0.18f,
            0.80f, 0.78f, 0.74f, 0.45f, CustomWorldMat.FORTRESS_ASHLAR
        )
        // Top paved stone gun-deck mosaic surface
        m.addBox(MatId.STONE_LIGHT, px, deckY - 0.06f, pz, hw * 2f - 0.12f, 0.10f, hd * 2f - 0.12f, 0.90f, 0.88f, 0.84f, 0.35f, CustomWorldMat.RALLY_PARADE_MOSAIC)

        // Wide Sloped Cobbled Artillery Access Ramp descending on the West side (x = px - hw - 1.5, z = pz)
        m.addQuad(
            MatId.STONE_LIGHT,
            px - hw - 2.65f, py + 0.06f, pz - 1.85f,
            px - hw, deckY + 0.04f, pz - 1.85f,
            px - hw, deckY + 0.04f, pz + 1.85f,
            px - hw - 2.65f, py + 0.06f, pz + 1.85f,
            0f, 0f, 2.0f, 2.0f, 0.88f, 0.86f, 0.82f, CustomWorldMat.FORTRESS_ASHLAR
        )
        // Ramp side curb walls
        for (rzOff in floatArrayOf(-1.95f, 1.95f)) {
            m.addBeam(MatId.STONE_LIGHT, px - hw - 2.65f, py + 0.25f, pz + rzOff, px - hw, deckY + 0.25f, pz + rzOff, 0.22f, 0.22f, 5, 0.80f, 0.78f, 0.74f, CustomWorldMat.FORTRESS_ASHLAR)
        }

        // Embrasured Brick-and-Stone Artillery Parapet Merlons along South, North & East gun-deck edges!
        // Rear North brick curtain parapet + 3 heraldic artillery shields
        m.addBox(MatId.WALL_BRICK, px, deckY, pz - hd + 0.38f, hw * 2f, 1.18f, 0.76f, 0.74f, 0.38f, 0.28f, 0.5f, CustomWorldMat.SMELTER_BRICK)
        m.addBox(MatId.STONE_LIGHT, px, deckY + 1.18f, pz - hd + 0.38f, hw * 2f + 0.14f, 0.16f, 0.88f, 0.92f, 0.90f, 0.86f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        // East parapet wall
        m.addBox(MatId.WALL_BRICK, px + hw - 0.38f, deckY, pz, 0.76f, 1.18f, hd * 2f - 0.8f, 0.74f, 0.38f, 0.28f, 0.5f, CustomWorldMat.SMELTER_BRICK)
        m.addBox(MatId.STONE_LIGHT, px + hw - 0.38f, deckY + 1.18f, pz, 0.88f, 0.16f, hd * 2f - 0.6f, 0.92f, 0.90f, 0.86f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        // South Front Gun-Embrasure Merlons (4 thick merlons framing 3 wide cannon embrasure openings!)
        val merlonX = floatArrayOf(px - 6.05f, px - 2.05f, px + 2.05f, px + 6.05f)
        for (mx in merlonX) {
            m.addBox(MatId.WALL_BRICK, mx, deckY, pz + hd - 0.42f, 1.55f, 1.22f, 0.84f, 0.74f, 0.38f, 0.28f, 0.5f, CustomWorldMat.SMELTER_BRICK)
            m.addBox(MatId.STONE_LIGHT, mx, deckY + 1.22f, pz + hd - 0.42f, 1.68f, 0.16f, 0.94f, 0.92f, 0.90f, 0.86f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        }
        // Corner bastion watch-lanterns & heraldic crimson shields along the North parapet
        for (sx in floatArrayOf(px - 4.1f, px, px + 4.1f)) {
            m.addHeraldicShield(sx, deckY + 0.62f, pz - hd + 0.82f, 0f, 0.78f, 0.15f, 0.17f)
        }
        m.addWroughtIronLantern(px - 6.05f, deckY + 1.42f, pz + hd - 0.42f, scale = 0.82f, warmTint = true)
        m.addWroughtIronLantern(px + 6.05f, deckY + 1.42f, pz + hd - 0.42f, scale = 0.82f, warmTint = true)

        // Soaring 7.6m Imperial Artillery Flagstaff on the NE corner of the Proving Bastion!
        val fx = px + hw - 0.75f
        val fz = pz - hd + 0.75f
        m.addCylinder(MatId.TIMBER_DARK, fx, deckY + 1.20f, fz, 0.11f, 0.065f, 6.40f, 8, 0.36f, 0.23f, 0.14f)
        m.addSphere(MatId.CANVAS_COLOR, fx, deckY + 7.66f, fz, 0.18f, 0.18f, 0.18f, 4, 8, 0.95f, 0.79f, 0.28f, CustomWorldMat.PALACE_GOLD)
        // Imperial Crimson & Gold Swallows-Tail Artillery Pennant
        m.addBox(MatId.CANVAS_COLOR, fx - 1.35f, deckY + 6.15f, fz, 2.65f, 1.20f, 0.06f, 0.80f, 0.15f, 0.17f, 0.85f, CustomWorldMat.RALLY_VELVET_DAMASK)
        m.addBox(MatId.CANVAS_COLOR, fx - 1.35f, deckY + 6.66f, fz, 2.65f, 0.22f, 0.08f, 0.95f, 0.79f, 0.30f, 0.85f, CustomWorldMat.PALACE_GOLD)

        // 3 ULTRA-DETAILED FINISHED ANNO 1800 BRONZE CANNONS ON 4-WHEELED SPOKED OAK CARRIAGES aiming through the embrasures!
        for (cx in floatArrayOf(px - 4.05f, px, px + 4.05f)) {
            addDetailedBronzeCannonOnCarriage(m, cx, deckY + 0.04f, pz + 1.25f, facingSouth = true)
        }

        // Stacked Matte-Black Iron Cannonball Pyramids + Banded Gunpowder Kegs & Artillery Rammer Racks on the Gun Deck!
        addCannonballPyramid(m, px - 2.05f, deckY + 0.04f, pz + 2.35f, ballR = 0.155f)
        addCannonballPyramid(m, px + 2.05f, deckY + 0.04f, pz + 2.35f, ballR = 0.155f)
        for (kx in floatArrayOf(px - 5.45f, px + 5.45f)) {
            m.addCylinder(MatId.TIMBER_DARK, kx, deckY + 0.04f, pz - 2.35f, 0.32f, 0.32f, 0.86f, 10, 0.38f, 0.25f, 0.15f)
            m.addCylinder(MatId.CANVAS_COLOR, kx, deckY + 0.20f, pz - 2.35f, 0.335f, 0.335f, 0.06f, 10, 0.76f, 0.16f, 0.16f, CustomWorldMat.RALLY_VELVET_DAMASK, capTop = false)
            m.addCylinder(MatId.CANVAS_COLOR, kx, deckY + 0.70f, pz - 2.35f, 0.335f, 0.335f, 0.06f, 10, 0.24f, 0.26f, 0.30f, CustomWorldMat.SMELTER_IRON, capTop = false)
            m.addBeam(MatId.TIMBER_BARN, kx, deckY + 0.04f, pz - 3.35f, kx, deckY + 2.35f, pz - 3.55f, 0.030f, 0.028f, 5, 0.78f, 0.60f, 0.36f)
            m.addCylinder(MatId.CANVAS_COLOR, kx, deckY + 2.18f, pz - 3.54f, 0.11f, 0.11f, 0.28f, 8, 0.90f, 0.86f, 0.76f)
        }
        m.addShadowQuad(px, pz, hw + 1.4f, hd + 1.4f, 0.48f)
    }

    private fun buildArtilleryMunitionsYardAndTrees(m: ArsenalMeshBuilder) {
        // Heavy 4-Wheeled Spoked European Artillery Munitions Wagon carrying a strapped spare bronze cannon barrel!
        val wx = 10.2f; val wz = 8.4f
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
        m.addLivingOakTree(-17.8f, -13.8f, scale = 0.90f, seed = 6201)
        m.addLivingOakTree(18.0f, -13.8f, scale = 0.92f, seed = 6202)
        m.addLivingOakTree(17.6f, 13.4f, scale = 0.98f, seed = 6203)
        m.addLivingOakTree(-17.8f, 13.8f, scale = 0.90f, seed = 6204)
    }

    /** 60fps Animated Royal Bronze Cannon Founder with explicit skeletal bone IDs (0=legs, 1=torso/head, 2/3=arms, 4=rigid carried ladle & cannonball!). */
    fun buildCannonWorkerUnitMesh(): CannonWorkerUnitMesh {
        val body = WorldTextileCommon.WorkerVertBuf()
        val coat = WorldTextileCommon.WorkerVertBuf()
        val prop = WorldTextileCommon.WorkerVertBuf(defaultBone = 4)

        // Bone 0: Heavy foundry boots & dark trousers (strictly left/right separated around x = 0)
        body.addBox(-0.11f, 0.00f, 0.02f, 0.14f, 0.24f, 0.23f, 0.20f, 0.16f, 0.13f, bone = 0)
        body.addBox(0.11f, 0.00f, 0.02f, 0.14f, 0.24f, 0.23f, 0.20f, 0.16f, 0.13f, bone = 0)
        body.addBox(-0.11f, 0.24f, 0.0f, 0.15f, 0.54f, 0.17f, 0.26f, 0.24f, 0.24f, bone = 0)
        body.addBox(0.11f, 0.24f, 0.0f, 0.15f, 0.54f, 0.17f, 0.26f, 0.24f, 0.24f, bone = 0)

        // Bone 1: Fireproof charcoal leather apron, belt, neck, head & founder cap
        body.addBox(0.0f, 0.38f, 0.145f, 0.35f, 0.82f, 0.055f, 0.28f, 0.22f, 0.18f, bone = 1)
        body.addBox(0.0f, 0.74f, 0.0f, 0.44f, 0.09f, 0.30f, 0.22f, 0.16f, 0.12f, bone = 1)
        body.addBox(0.0f, 1.38f, 0.0f, 0.13f, 0.09f, 0.13f, 0.90f, 0.72f, 0.58f, bone = 1)
        body.addBox(0.0f, 1.46f, 0.0f, 0.22f, 0.23f, 0.22f, 0.92f, 0.74f, 0.60f, bone = 1)
        body.addBox(0.0f, 1.66f, -0.01f, 0.26f, 0.10f, 0.26f, 0.24f, 0.20f, 0.20f, bone = 1)

        // Bone 2 (Left forearm/hand) & Bone 3 (Right forearm/hand)
        body.addBox(0.24f, 0.92f, 0.16f, 0.10f, 0.10f, 0.28f, 0.90f, 0.72f, 0.58f, bone = 2)
        body.addBox(-0.24f, 0.88f, 0.14f, 0.10f, 0.10f, 0.26f, 0.90f, 0.72f, 0.58f, bone = 3)

        // Dynamically tinted imperial artillery founder tunic (bone 1) & sleeves (bone 2/3)
        coat.addBox(0.0f, 0.80f, 0.0f, 0.42f, 0.58f, 0.28f, 1.0f, 1.0f, 1.0f, bone = 1)
        coat.addBox(0.26f, 0.96f, 0.02f, 0.13f, 0.36f, 0.15f, 0.94f, 0.94f, 0.94f, bone = 2)
        coat.addBox(-0.26f, 0.96f, 0.02f, 0.13f, 0.36f, 0.15f, 0.94f, 0.94f, 0.94f, bone = 3)

        // Bone 4 (Rigid Carried Prop): Long bronze casting ladle/rammer + matte-black iron cannonball (never bends or stretches!)
        prop.addBox(0.28f, 0.20f, 0.20f, 0.055f, 1.72f, 0.055f, 0.66f, 0.48f, 0.28f, bone = 4)
        prop.addBox(0.28f, 1.88f, 0.20f, 0.16f, 0.16f, 0.16f, 0.88f, 0.70f, 0.28f, bone = 4)
        prop.addBox(-0.24f, 0.80f, 0.30f, 0.22f, 0.22f, 0.22f, 0.20f, 0.22f, 0.26f, bone = 4)

        return CannonWorkerUnitMesh(body.toArray(), coat.toArray(), prop.toArray())
    }

    fun buildCannonWorkerActors(): List<CannonWorkerActor> = listOf(
        // 2 Bronze Founders tending the SW Reverberatory Furnace & Vertical Casting Pit
        CannonWorkerActor(CannonWorkerRole.BRONZE_FOUNDER, -13.2f, 11.4f, 4.70f, 0.78f, 0.22f, 0.20f, 0.3f, 0),
        CannonWorkerActor(CannonWorkerRole.BRONZE_FOUNDER, -11.4f, 11.6f, 3.14f, 0.84f, 0.78f, 0.66f, 1.9f, 0),
        // 2 Barrel Borers operating the Vertical Boring Derrick & Cooling Water Trough
        CannonWorkerActor(CannonWorkerRole.BARREL_BORER, -8.2f, 5.2f, 2.35f, 0.72f, 0.24f, 0.24f, 0.9f, 0),
        CannonWorkerActor(CannonWorkerRole.BARREL_BORER, -7.8f, 9.6f, 1.55f, 0.44f, 0.38f, 0.34f, 3.1f, 0),
        // 2 Master Artillerymen inspecting the Rotunda Portal & SE Artillery Munitions Wagon
        CannonWorkerActor(CannonWorkerRole.BARREL_BORER, -3.4f, -8.2f, 4.71f, 0.78f, 0.18f, 0.20f, 4.2f, 0),
        CannonWorkerActor(CannonWorkerRole.BARREL_BORER, 12.6f, 6.2f, 1.60f, 0.26f, 0.38f, 0.56f, 5.0f, 0),
        // 2 Ordnance Porters patrolling cleanly around the Central Turntable Plaza
        CannonWorkerActor(CannonWorkerRole.ORDNANCE_PORTER, 0f, 0f, 0f, 0.76f, 0.20f, 0.20f, 0.0f, 0),
        CannonWorkerActor(CannonWorkerRole.ORDNANCE_PORTER, 0f, 0f, 0f, 0.48f, 0.32f, 0.24f, 2.5f, 1)
    )
}
