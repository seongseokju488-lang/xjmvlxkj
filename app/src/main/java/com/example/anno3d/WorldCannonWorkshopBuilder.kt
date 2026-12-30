package com.example.anno3d

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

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
 * Ultra-Precision 18th/19th-Century Imperial Royal Bronze Cannon Foundry & Proving Bastion
 * ("아노 대포 제작소") sited at (`CANNON_WORKSHOP_X = 98, CANNON_WORKSHOP_Z = -198`).
 *
 * Architectural & Mechanical Showcase:
 *  - Perimeter: Heavy soot-dark fortress ashlar walls with brick coping, wrought-iron spear
 *    railings, cannonball-finial corner piers, and THREE Arched Imperial Foundry Gatehouses
 *    (West, South, and East connecting straight to the Royal Academic Promenade!) crowned with
 *    sculpted crossed bronze cannons & wrought-iron lanterns
 *  - Central Radial-Spoked Cast-Iron Artillery Turntable Plaza + narrow-gauge twin iron haulage
 *    rails & oak sleepers carrying a 4-wheeled foundry bogie cart loaded with a bronze cannon mold
 *  - NW Hero Landmark (-10.0, -8.2): Smooth 24-Segment Cylindrical Soot-Brick Bronze-Casting
 *    Rotunda braced by 8 stepped radial brick buttresses & 4 riveted iron tension bands, arched
 *    12-voussoir East Haulage Portal with swung-open studded doors & projecting steel I-beam
 *    crucible hoist monorail, 6-tier Verdigris-Copper Ribbed Dome with 12 curved standing seams,
 *    4 ornamental copper dormer vents, 8-column open-louvered steam cupola & golden cannon spire,
 *    linked by a 3-arch brick flue gallery to a colossal 16.2m Tapered Octagonal Blast-Furnace
 *    Smokestack with external steel climbing ladder & billowing live smoke!
 *  - SW Sector (-10.8, +8.4): 8.8m 2-Tier Heavy Oak Vertical Cannon-Boring Mill Derrick with
 *    exposed bull-gear cogwheel & steel boring spindle, arched Brick Reverberatory Melting
 *    Furnace + Molten-Bronze Pouring Launder + Circular Sunken Casting Pit (with live 3D flames
 *    & swirling embers via SmelterFireRenderer!), clay mold flasks & live stone quenching basin
 *  - NE Sector (+10.8, -8.2): Raised Trapezoidal Fortress-Stone Proving Gun-Bastion with curved
 *    iron traverse rails, 3 museum-grade Royal Bronze Cannons with sculpted dolphin handles on
 *    4-stepped 12-spoke carriages, ammo chests, cannonball pyramids, powder kegs & guy-wired flag
 *  - SE Sector (+10.0, +8.4): Artillery Munitions Wagon, Siege Mortar Bench, Foundry Shift Bell,
 *    12-spoke wheel rack, 4 living Oaks & 10 smooth anatomical lofted 3D Royal Artillery Founders!
 */
object WorldCannonWorkshopBuilder {

    private const val TWO_PI = (PI * 2.0).toFloat()

    // Exact 1:1 local coordinates shared with SmelterFireRenderer & chimney smoke!
    const val SMOKESTACK_X = -16.2f
    const val SMOKESTACK_Z = -12.2f
    const val ROTUNDA_X = -10.0f
    const val ROTUNDA_Z = -8.2f
    const val CASTING_PIT_X = -11.4f
    const val CASTING_PIT_Z = 8.2f
    const val FURNACE_X = -15.4f
    const val FURNACE_Z = 11.4f

    fun renderedTerrainY(wx: Float, wz: Float): Float =
        WorldMilitaryBarracksBuilder.renderedTerrainY(wx, wz)

    fun buildCannonWorkshop(): WorldArsenalMeshData {
        val m = ArsenalMeshBuilder(WorldGeography.CANNON_WORKSHOP_X, WorldGeography.CANNON_WORKSHOP_Z)
        buildFoundryYardTurntableAndGates(m)
        buildDomedBronzeCastingRotundaAndSmokestack(m)
        WorldCannonWorkshopDetails.buildVerticalBoringTowerAndCastingPit(m)
        WorldCannonWorkshopDetails.buildFortressProvingGunBastion(m)
        WorldCannonWorkshopDetails.buildArtilleryMunitionsYardAndTrees(m)
        return m.build()
    }

    private fun buildFoundryYardTurntableAndGates(m: ArsenalMeshBuilder) {
        // Soot-dark industrial cobblestone foundry yard + ashlar ordnance haulage lanes to ALL 3 gates!
        m.addTerrainPavingQuad(MatId.STONE_LIGHT, -20.4f, -16.4f, 20.4f, 16.4f, 0.055f, 0.25f, 0.80f, 0.79f, 0.77f, CustomWorldMat.MARKET_COBBLESTONE, subX = 10, subZ = 8)
        m.addTerrainPavingQuad(MatId.STONE_LIGHT, -20.5f, -2.6f, 20.5f, 2.6f, 0.085f, 0.28f, 0.86f, 0.84f, 0.80f, CustomWorldMat.FORTRESS_ASHLAR, subX = 10, subZ = 2)
        m.addTerrainPavingQuad(MatId.STONE_LIGHT, -2.8f, -2.6f, 2.8f, 16.4f, 0.085f, 0.28f, 0.86f, 0.84f, 0.80f, CustomWorldMat.FORTRESS_ASHLAR, subX = 2, subZ = 6)

        // Central Precision Radial-Spoked Cast-Iron Artillery Turntable Plaza (0, 0.4)
        val cy0 = m.gy(0f, 0.4f)
        m.addCylinder(MatId.STONE_LIGHT, 0f, cy0 + 0.05f, 0.4f, 2.95f, 2.86f, 0.10f, 20, 0.82f, 0.80f, 0.77f, CustomWorldMat.FORTRESS_ASHLAR)
        m.addCylinder(MatId.CANVAS_COLOR, 0f, cy0 + 0.14f, 0.4f, 2.48f, 2.48f, 0.055f, 20, 0.24f, 0.26f, 0.30f, CustomWorldMat.SMELTER_IRON)
        m.addCylinder(MatId.STONE_LIGHT, 0f, cy0 + 0.16f, 0.4f, 2.24f, 2.24f, 0.045f, 20, 0.88f, 0.86f, 0.82f, CustomWorldMat.RALLY_PARADE_MOSAIC)
        // Radial cast-iron turntable spokes & central brass pivot medallion
        for (k in 0 until 4) {
            val a = k * (PI.toFloat() * 0.25f)
            val cs = cos(a); val sn = sin(a)
            m.addBeam(MatId.CANVAS_COLOR, -cs * 2.36f, cy0 + 0.21f, 0.4f - sn * 2.36f, cs * 2.36f, cy0 + 0.21f, 0.4f + sn * 2.36f, 0.055f, 0.055f, 4, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON)
        }
        m.addCylinder(MatId.CANVAS_COLOR, 0f, cy0 + 0.19f, 0.4f, 0.72f, 0.66f, 0.06f, 16, 0.78f, 0.16f, 0.18f, CustomWorldMat.RALLY_VELVET_DAMASK)
        m.addCylinder(MatId.CANVAS_COLOR, 0f, cy0 + 0.25f, 0.4f, 0.34f, 0.30f, 0.04f, 12, 0.94f, 0.76f, 0.28f, CustomWorldMat.PALACE_GOLD)

        // Narrow-Gauge Twin Iron Foundry Haulage Rail Track & Oak Sleepers across the yard!
        fun addRailRunX(x0: Float, x1: Float, cz: Float) {
            val steps = ((x1 - x0) / 1.15f).toInt().coerceAtLeast(2)
            for (i in 0..steps) {
                val tx = x0 + (x1 - x0) * (i.toFloat() / steps)
                val ty = m.gy(tx, cz) + 0.10f
                m.addBox(MatId.TIMBER_DARK, tx, ty, cz, 0.18f, 0.06f, 1.48f, 0.38f, 0.25f, 0.15f, 0.7f)
            }
            for (rzOff in floatArrayOf(-0.56f, 0.56f)) {
                val yA = m.gy(x0, cz + rzOff) + 0.16f
                val yB = m.gy(x1, cz + rzOff) + 0.16f
                m.addBeam(MatId.CANVAS_COLOR, x0, yA, cz + rzOff, x1, yB, cz + rzOff, 0.040f, 0.040f, 4, 0.30f, 0.33f, 0.38f, CustomWorldMat.SMELTER_IRON)
            }
        }
        addRailRunX(-19.4f, -3.1f, 0.4f)
        addRailRunX(3.1f, 19.4f, 0.4f)
        // Curved spur track leading from Central Turntable NW toward the Rotunda East Haulage Portal!
        m.addBeam(MatId.CANVAS_COLOR, -1.8f, cy0 + 0.16f, -1.4f, -4.4f, m.gy(-4.4f, -7.8f) + 0.16f, -7.8f, 0.040f, 0.040f, 4, 0.30f, 0.33f, 0.38f, CustomWorldMat.SMELTER_IRON)
        m.addBeam(MatId.CANVAS_COLOR, -0.8f, cy0 + 0.16f, -1.8f, -3.4f, m.gy(-3.4f, -8.2f) + 0.16f, -8.2f, 0.040f, 0.040f, 4, 0.30f, 0.33f, 0.38f, CustomWorldMat.SMELTER_IRON)

        // Heavy 4-Wheeled Cast-Iron Foundry Rail Bogie Cart parked on the West Rail Spur carrying a fresh Bronze Barrel!
        val bogX = -11.2f; val bogZ = 0.4f
        val bogY = m.gy(bogX, bogZ) + 0.16f
        for (ax in floatArrayOf(-0.82f, 0.82f)) {
            for (az in floatArrayOf(-0.56f, 0.56f)) {
                m.addBeam(MatId.CANVAS_COLOR, bogX + ax, bogY + 0.24f, bogZ + az - 0.06f, bogX + ax, bogY + 0.24f, bogZ + az + 0.06f, 0.24f, 0.24f, 10, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON, capEnds = true)
            }
            m.addBeam(MatId.CANVAS_COLOR, bogX + ax, bogY + 0.24f, bogZ - 0.64f, bogX + ax, bogY + 0.24f, bogZ + 0.64f, 0.048f, 0.048f, 6, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON)
        }
        m.addBox(MatId.TIMBER_DARK, bogX, bogY + 0.44f, bogZ, 2.55f, 0.16f, 1.32f, 0.40f, 0.26f, 0.16f, 0.7f)
        m.addBox(MatId.TIMBER_BARN, bogX - 0.58f, bogY + 0.60f, bogZ, 0.22f, 0.24f, 1.05f, 0.48f, 0.32f, 0.18f, 0.7f)
        m.addBox(MatId.TIMBER_BARN, bogX + 0.58f, bogY + 0.60f, bogZ, 0.22f, 0.24f, 1.05f, 0.48f, 0.32f, 0.18f, 0.7f)
        WorldCannonWorkshopDetails.addBronzeCannonBarrel(m, bogX - 1.25f, bogY + 0.94f, bogZ, 1f, 0f, 0f, length = 2.48f, breechR = 0.23f, muzzleR = 0.15f, withDolphins = true)
        m.addShadowQuad(bogX, bogZ, 1.55f, 0.85f, 0.44f)

        // Perimeter Heavy Bastion Walls (ashlar base + brick coping + iron spear pickets)
        fun addHeavyWallSegZ(x0: Float, x1: Float, lz: Float) {
            val len = x1 - x0
            if (len < 0.8f) return
            val cx = (x0 + x1) * 0.5f
            val y = m.gy(cx, lz)
            m.addBox(MatId.STONE_LIGHT, cx, y - 0.14f, lz, len, 1.26f, 0.68f, 0.74f, 0.72f, 0.70f, 0.45f, CustomWorldMat.FORTRESS_ASHLAR)
            m.addBox(MatId.WALL_BRICK, cx, y + 1.12f, lz, len + 0.06f, 0.18f, 0.76f, 0.70f, 0.36f, 0.28f, 0.50f, CustomWorldMat.SMELTER_BRICK)
            m.addBox(MatId.CANVAS_COLOR, cx, y + 1.84f, lz, len, 0.065f, 0.065f, 0.20f, 0.22f, 0.26f, 0.8f, CustomWorldMat.SMELTER_IRON)
            val pickets = (len / 0.95f).toInt().coerceAtLeast(2)
            for (i in 1 until pickets) {
                val px = x0 + len * (i.toFloat() / pickets)
                val py = m.gy(px, lz)
                m.addCylinder(MatId.CANVAS_COLOR, px, py + 1.28f, lz, 0.025f, 0.018f, 0.68f, 4, 0.20f, 0.22f, 0.26f, CustomWorldMat.SMELTER_IRON)
            }
        }

        fun addHeavyWallSegX(lx: Float, z0: Float, z1: Float) {
            val len = z1 - z0
            if (len < 0.8f) return
            val cz = (z0 + z1) * 0.5f
            val y = m.gy(lx, cz)
            m.addBox(MatId.STONE_LIGHT, lx, y - 0.14f, cz, 0.68f, 1.26f, len, 0.74f, 0.72f, 0.70f, 0.45f, CustomWorldMat.FORTRESS_ASHLAR)
            m.addBox(MatId.WALL_BRICK, lx, y + 1.12f, cz, 0.76f, 0.18f, len + 0.06f, 0.70f, 0.36f, 0.28f, 0.50f, CustomWorldMat.SMELTER_BRICK)
            m.addBox(MatId.CANVAS_COLOR, lx, y + 1.84f, cz, 0.065f, 0.065f, len, 0.20f, 0.22f, 0.26f, 0.8f, CustomWorldMat.SMELTER_IRON)
            val pickets = (len / 0.95f).toInt().coerceAtLeast(2)
            for (i in 1 until pickets) {
                val pz = z0 + len * (i.toFloat() / pickets)
                val py = m.gy(lx, pz)
                m.addCylinder(MatId.CANVAS_COLOR, lx, py + 1.28f, pz, 0.025f, 0.018f, 0.68f, 4, 0.20f, 0.22f, 0.26f, CustomWorldMat.SMELTER_IRON)
            }
        }

        // North continuous bastion wall; West, South & newly opened East Royal Gateways!
        addHeavyWallSegZ(-20.4f, 20.4f, -16.4f)
        addHeavyWallSegZ(-20.4f, -3.1f, 16.4f); addHeavyWallSegZ(3.1f, 20.4f, 16.4f)
        addHeavyWallSegX(-20.4f, -16.4f, -3.1f); addHeavyWallSegX(-20.4f, 3.1f, 16.4f)
        addHeavyWallSegX(20.4f, -16.4f, -3.1f); addHeavyWallSegX(20.4f, 3.1f, 16.4f)

        // Corner Piers topped with Oversized Matte-Black Iron Cannonball Finials
        for (px in floatArrayOf(-20.4f, 20.4f)) {
            for (pz in floatArrayOf(-16.4f, 16.4f)) {
                val y = m.gy(px, pz)
                m.addBox(MatId.STONE_LIGHT, px, y - 0.14f, pz, 1.28f, 2.42f, 1.28f, 0.76f, 0.74f, 0.71f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
                m.addTaperedBox(MatId.WALL_BRICK, px, y + 2.28f, pz, 1.40f, 1.40f, 0.96f, 0.96f, 0.28f, 0.72f, 0.36f, 0.28f, 0.5f, CustomWorldMat.SMELTER_BRICK)
                m.addSphere(MatId.CANVAS_COLOR, px, y + 2.86f, pz, 0.38f, 0.38f, 0.38f, 6, 12, 0.18f, 0.20f, 0.24f, CustomWorldMat.SMELTER_IRON)
            }
        }

        // West & East Imperial Foundry Gatehouses crowned by Sculpted Crossed Bronze Cannons!
        for (gx in floatArrayOf(-20.4f, 20.4f)) {
            val outDir = if (gx < 0f) -1f else 1f
            val gyG = m.gy(gx, 0f)
            for (side in floatArrayOf(-3.10f, 3.10f)) {
                val py = m.gy(gx, side)
                m.addBox(MatId.STONE_LIGHT, gx, py - 0.14f, side, 1.38f, 4.05f, 1.38f, 0.76f, 0.74f, 0.71f, 0.45f, CustomWorldMat.FORTRESS_ASHLAR)
                m.addBox(MatId.WALL_BRICK, gx, py + 3.90f, side, 1.52f, 0.28f, 1.52f, 0.72f, 0.36f, 0.28f, 0.5f, CustomWorldMat.SMELTER_BRICK)
                m.addSphere(MatId.CANVAS_COLOR, gx, py + 4.46f, side, 0.35f, 0.35f, 0.35f, 6, 12, 0.18f, 0.20f, 0.24f, CustomWorldMat.SMELTER_IRON)
                m.addWroughtIronLantern(gx - outDir * 0.74f, py + 3.15f, side, scale = 0.84f, warmTint = true)
            }
            m.addBox(MatId.CANVAS_COLOR, gx, gyG + 4.02f, 0f, 0.56f, 0.44f, 6.84f, 0.22f, 0.24f, 0.28f, 0.85f, CustomWorldMat.SMELTER_IRON)
            // Ornamental forged-iron top scrollwork arch over gate lintel
            m.addBeam(MatId.CANVAS_COLOR, gx, gyG + 4.44f, -2.5f, gx, gyG + 5.15f, 0f, 0.055f, 0.055f, 5, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON)
            m.addBeam(MatId.CANVAS_COLOR, gx, gyG + 4.44f, 2.5f, gx, gyG + 5.15f, 0f, 0.055f, 0.055f, 5, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON)
            WorldCannonWorkshopDetails.addBronzeCannonBarrel(m, gx + outDir * 0.28f, gyG + 4.30f, -1.68f, 0f, 0.56f, 0.83f, length = 2.68f, breechR = 0.165f, muzzleR = 0.115f, withDolphins = false)
            WorldCannonWorkshopDetails.addBronzeCannonBarrel(m, gx + outDir * 0.28f, gyG + 4.30f, 1.68f, 0f, 0.56f, -0.83f, length = 2.68f, breechR = 0.165f, muzzleR = 0.115f, withDolphins = false)
        }

        // South Ordnance Gatehouse (x = 0, z = +16.4)
        val gyS = m.gy(0f, 16.4f)
        for (side in floatArrayOf(-3.10f, 3.10f)) {
            val py = m.gy(side, 16.4f)
            m.addBox(MatId.STONE_LIGHT, side, py - 0.14f, 16.4f, 1.38f, 3.95f, 1.38f, 0.76f, 0.74f, 0.71f, 0.45f, CustomWorldMat.FORTRESS_ASHLAR)
            m.addBox(MatId.WALL_BRICK, side, py + 3.80f, 16.4f, 1.50f, 0.28f, 1.50f, 0.72f, 0.36f, 0.28f, 0.5f, CustomWorldMat.SMELTER_BRICK)
            m.addSphere(MatId.CANVAS_COLOR, side, py + 4.36f, 16.4f, 0.34f, 0.34f, 0.34f, 6, 12, 0.18f, 0.20f, 0.24f, CustomWorldMat.SMELTER_IRON)
            m.addWroughtIronLantern(side, py + 3.10f, 16.4f - 0.74f, scale = 0.82f, warmTint = true)
        }
        m.addBox(MatId.CANVAS_COLOR, 0f, gyS + 3.92f, 16.4f, 6.84f, 0.44f, 0.56f, 0.22f, 0.24f, 0.28f, 0.85f, CustomWorldMat.SMELTER_IRON)
        m.addHeraldicShield(0f, gyS + 4.14f, 16.78f, 0f, 0.78f, 0.15f, 0.17f)
    }

    /**
     * NW HERO LANDMARK (-10.0, -8.2): Smooth 24-Segment Cylindrical Soot-Brick Bronze-Casting
     * Rotunda, 12-Voussoir Arched Haulage Portal with Projecting Steel Crucible Hoist Monorail,
     * 6-Tier Ribbed Verdigris-Copper Dome with 4 Dormer Vents & 8-Column Steam Cupola, linked by
     * a 3-Arch Brick Flue Gallery to a Colossal 16.2m Tapered Octagonal Blast-Furnace Smokestack!
     */
    private fun buildDomedBronzeCastingRotundaAndSmokestack(m: ArsenalMeshBuilder) {
        val rx = ROTUNDA_X
        val rz = ROTUNDA_Z
        val ry = m.gy(rx, rz)
        val rotR = 5.55f
        val plinthH = 1.12f
        val drumH = 5.80f
        val eaveY = ry + plinthH + drumH

        // Stepped circular fortress-ashlar foundation + beveled limestone water-table + smooth 24-seg brick drum
        m.addCylinder(MatId.STONE_LIGHT, rx, ry - 0.20f, rz, rotR + 0.62f, rotR + 0.44f, plinthH + 0.20f, 24, 0.76f, 0.74f, 0.71f, CustomWorldMat.FORTRESS_ASHLAR)
        m.addCylinder(MatId.STONE_LIGHT, rx, ry + plinthH - 0.04f, rz, rotR + 0.48f, rotR + 0.16f, 0.22f, 24, 0.88f, 0.86f, 0.82f, CustomWorldMat.PALACE_LIMESTONE)
        m.addCylinder(MatId.WALL_BRICK, rx, ry + plinthH + 0.14f, rz, rotR, rotR - 0.08f, drumH - 0.14f, 24, 0.72f, 0.36f, 0.28f, CustomWorldMat.SMELTER_BRICK)

        // 4 heavy riveted wrought-iron circumferential tension hoops banding the cylindrical foundry drum
        for (hy in floatArrayOf(ry + plinthH + 1.15f, ry + plinthH + 2.65f, ry + plinthH + 4.15f, eaveY - 0.42f)) {
            m.addCylinder(MatId.CANVAS_COLOR, rx, hy, rz, rotR + 0.11f, rotR + 0.11f, 0.16f, 24, 0.20f, 0.22f, 0.26f, CustomWorldMat.SMELTER_IRON, capTop = false)
        }
        // Multi-stepped corbeled ashlar & limestone cornice crown ring
        m.addCylinder(MatId.STONE_LIGHT, rx, eaveY - 0.24f, rz, rotR + 0.26f, rotR + 0.44f, 0.26f, 24, 0.80f, 0.78f, 0.74f, CustomWorldMat.FORTRESS_ASHLAR, capTop = false)
        m.addCylinder(MatId.STONE_LIGHT, rx, eaveY + 0.02f, rz, rotR + 0.50f, rotR + 0.34f, 0.30f, 24, 0.90f, 0.88f, 0.83f, CustomWorldMat.PALACE_LIMESTONE)

        // 8 sculpted radial stepped brick buttresses with limestone weatherings & finial caps (offset 22.5 deg so East portal stays clear!)
        for (i in 0 until 8) {
            val a = i * (TWO_PI / 8f) + (PI.toFloat() / 8f)
            val cs = cos(a); val sn = sin(a)
            val bxLow = rx + cs * (rotR + 0.36f); val bzLow = rz + sn * (rotR + 0.36f)
            val bxHi = rx + cs * (rotR + 0.20f); val bzHi = rz + sn * (rotR + 0.20f)
            m.addRotatedBox(MatId.WALL_BRICK, bxLow, ry + plinthH, bzLow, 0.96f, drumH * 0.52f, 0.96f, a, 0.68f, 0.34f, 0.26f, 0.5f, CustomWorldMat.SMELTER_BRICK)
            m.addRotatedBox(MatId.STONE_LIGHT, bxLow, ry + plinthH + drumH * 0.52f, bzLow, 1.02f, 0.18f, 1.02f, a, 0.88f, 0.86f, 0.81f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            m.addRotatedBox(MatId.WALL_BRICK, bxHi, ry + plinthH + drumH * 0.54f, bzHi, 0.76f, drumH * 0.46f, 0.76f, a, 0.70f, 0.35f, 0.27f, 0.5f, CustomWorldMat.SMELTER_BRICK)
            m.addTaperedBox(MatId.STONE_LIGHT, bxHi, eaveY + 0.24f, bzHi, 0.88f, 0.88f, 0.42f, 0.42f, 0.52f, 0.90f, 0.88f, 0.83f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            m.addSphere(MatId.CANVAS_COLOR, bxHi, eaveY + 0.92f, bzHi, 0.18f, 0.18f, 0.18f, 4, 8, 0.20f, 0.22f, 0.26f, CustomWorldMat.SMELTER_IRON)
        }

        // Realistic 6-Pane Casement Foundry Windows on North, West & South Cardinal Faces
        m.addCasementWindowZ(rx, ry + plinthH + 3.00f, rz - rotR - 0.04f, 1.88f, 2.65f, facingSouth = false, ironGrille = true, withShutters = false)
        m.addCasementWindowX(rx - rotR - 0.04f, ry + plinthH + 3.00f, rz, 1.88f, 2.65f, facingEast = false, ironGrille = true)
        m.addCasementWindowZ(rx, ry + plinthH + 3.00f, rz + rotR + 0.04f, 1.88f, 2.65f, facingSouth = true, ironGrille = true, withShutters = false)

        // GRAND ARCHED EAST FOUNDRY HAULAGE PORTAL + SWUNG-OPEN STUDDED OAK DOORS + PROJECTING CRUCIBLE HOIST MONORAIL!
        val px = rx + rotR + 0.28f
        val pFloor = ry + plinthH
        // Twin ashlar portal piers + 12-voussoir stone arch ring + carved keystone
        m.addBox(MatId.STONE_LIGHT, px, pFloor, rz - 1.66f, 1.05f, 3.25f, 0.86f, 0.82f, 0.80f, 0.76f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
        m.addBox(MatId.STONE_LIGHT, px, pFloor, rz + 1.66f, 1.05f, 3.25f, 0.86f, 0.82f, 0.80f, 0.76f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
        val archCy = pFloor + 2.95f
        for (v in 0 until 11) {
            val ang = -PI.toFloat() * 0.5f + PI.toFloat() * (v + 0.5f) / 11f
            val vz = rz + sin(ang) * 1.48f
            val vy = archCy + cos(ang) * 1.24f
            val isKey = (v == 5)
            m.addBox(
                MatId.STONE_LIGHT,
                px + if (isKey) 0.08f else 0.0f, vy - 0.22f, vz,
                if (isKey) 1.18f else 1.06f, if (isKey) 0.56f else 0.44f, 0.42f,
                if (isKey) 0.94f else 0.86f, if (isKey) 0.92f else 0.84f, if (isKey) 0.86f else 0.79f,
                0.5f, CustomWorldMat.PALACE_LIMESTONE
            )
        }
        // Recessed shadowed foundry interior backing + wide-open iron-strapped oak haulage doors
        m.addBox(MatId.TIMBER_DARK, px - 0.26f, pFloor, rz, 0.34f, 3.65f, 2.55f, 0.14f, 0.11f, 0.10f, 0.7f)
        for (side in floatArrayOf(-1f, 1f)) {
            val doorZ = rz + side * 1.45f
            m.addRotatedBox(MatId.TIMBER_DARK, px + 0.72f, pFloor + 0.04f, doorZ, 1.18f, 3.05f, 0.16f, side * 0.38f, 0.34f, 0.22f, 0.14f, 0.7f)
            m.addWroughtIronLantern(px + 0.62f, pFloor + 2.95f, rz + side * 1.72f, scale = 0.86f, warmTint = true)
        }
        // Projecting Steel I-Beam Hoist Monorail jutting out of the arched portal + suspended Cast-Iron Pouring Crucible Ladle!
        val railY = pFloor + 3.72f
        m.addBox(MatId.CANVAS_COLOR, px + 1.35f, railY, rz, 3.40f, 0.26f, 0.22f, 0.22f, 0.24f, 0.28f, 0.85f, CustomWorldMat.SMELTER_IRON)
        m.addBeam(MatId.CANVAS_COLOR, px + 0.35f, railY + 1.15f, rz, px + 2.65f, railY + 0.14f, rz, 0.048f, 0.048f, 6, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON)
        // Hoist trolley + twin vertical chains + suspended molten-filled pouring crucible ladle!
        val ladX = px + 2.25f
        m.addBox(MatId.CANVAS_COLOR, ladX, railY - 0.18f, rz, 0.56f, 0.22f, 0.44f, 0.24f, 0.26f, 0.30f, 0.85f, CustomWorldMat.SMELTER_IRON)
        m.addBeam(MatId.CANVAS_COLOR, ladX, railY - 0.16f, rz - 0.34f, ladX, railY - 1.55f, rz - 0.42f, 0.030f, 0.030f, 5, 0.24f, 0.26f, 0.30f, CustomWorldMat.SMELTER_IRON)
        m.addBeam(MatId.CANVAS_COLOR, ladX, railY - 0.16f, rz + 0.34f, ladX, railY - 1.55f, rz + 0.42f, 0.030f, 0.030f, 5, 0.24f, 0.26f, 0.30f, CustomWorldMat.SMELTER_IRON)
        m.addCylinder(MatId.CANVAS_COLOR, ladX, railY - 2.38f, rz, 0.42f, 0.52f, 0.86f, 12, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON, capTop = false)
        m.addCylinder(MatId.CANVAS_COLOR, ladX, railY - 1.62f, rz, 0.46f, 0.46f, 0.09f, 12, 1.0f, 0.58f, 0.16f, CustomWorldMat.SMELTER_MOLTEN)

        // SMOOTH 6-TIER 24-SEGMENT OXIDIZED VERDIGRIS-COPPER RIBBED FOUNDRY DOME!
        val domeBaseY = eaveY + 0.30f
        val domeRadii = floatArrayOf(5.48f, 5.26f, 4.78f, 4.02f, 3.06f, 2.02f, 1.58f)
        val domeHeights = floatArrayOf(0.56f, 0.72f, 0.82f, 0.82f, 0.74f, 0.48f)
        var curY = domeBaseY
        for (tier in 0 until 6) {
            val shade = 0.88f + tier * 0.03f
            m.addCylinder(
                MatId.ROOF_SLATE, rx, curY, rz,
                domeRadii[tier], domeRadii[tier + 1], domeHeights[tier], 24,
                0.30f * shade, 0.65f * shade, 0.57f * shade, CustomWorldMat.PALACE_MANSARD, capTop = false
            )
            curY += domeHeights[tier]
        }
        // 12 curved standing-seam dark-bronze dome ribs sweeping from cornice to cupola
        for (i in 0 until 12) {
            val a = i * (TWO_PI / 12f)
            val cs = cos(a); val sn = sin(a)
            var yAcc = domeBaseY
            for (tier in 0 until 6) {
                val yNext = yAcc + domeHeights[tier]
                val rA = domeRadii[tier] + 0.05f
                val rB = domeRadii[tier + 1] + 0.05f
                m.addBeam(
                    MatId.CANVAS_COLOR,
                    rx + cs * rA, yAcc, rz + sn * rA,
                    rx + cs * rB, yNext, rz + sn * rB,
                    0.068f, 0.060f, 5, 0.22f, 0.46f, 0.40f, CustomWorldMat.SMELTER_IRON
                )
                yAcc = yNext
            }
        }
        // 4 Ornamental Copper Louvered Dormer Vents projecting around the lower dome tier!
        for (k in 0 until 4) {
            val a = k * (PI.toFloat() * 0.5f)
            val cs = cos(a); val sn = sin(a)
            val dx = rx + cs * 4.78f; val dz = rz + sn * 4.78f
            m.addRotatedBox(MatId.CANVAS_COLOR, dx, domeBaseY + 0.55f, dz, 1.05f, 1.15f, 1.10f, a, 0.24f, 0.26f, 0.30f, 0.8f, CustomWorldMat.SMELTER_IRON)
            m.addCone(MatId.ROOF_SLATE, dx, domeBaseY + 1.68f, dz, 0.86f, 0.72f, 4, 0.32f, 0.66f, 0.58f, CustomWorldMat.PALACE_MANSARD)
        }
        // 8-Column Open-Louvered Steam Vent Lantern Cupola + Double-Tiered Copper Crown + Golden Cannon Spire!
        m.addCylinder(MatId.STONE_LIGHT, rx, curY - 0.06f, rz, 1.88f, 1.80f, 0.26f, 16, 0.88f, 0.86f, 0.82f, CustomWorldMat.PALACE_LIMESTONE)
        m.addCylinder(MatId.CANVAS_COLOR, rx, curY + 0.18f, rz, 1.38f, 1.34f, 1.62f, 12, 0.18f, 0.20f, 0.24f, CustomWorldMat.SMELTER_IRON)
        for (c in 0 until 8) {
            val a = c * (TWO_PI / 8f)
            m.addCylinder(MatId.STONE_LIGHT, rx + cos(a) * 1.66f, curY + 0.18f, rz + sin(a) * 1.66f, 0.11f, 0.10f, 1.64f, 8, 0.90f, 0.88f, 0.83f, CustomWorldMat.PALACE_LIMESTONE)
        }
        m.addCylinder(MatId.STONE_LIGHT, rx, curY + 1.78f, rz, 1.94f, 1.84f, 0.24f, 16, 0.90f, 0.88f, 0.83f, CustomWorldMat.PALACE_LIMESTONE)
        m.addCone(MatId.ROOF_SLATE, rx, curY + 2.00f, rz, 2.08f, 1.65f, 16, 0.30f, 0.64f, 0.56f, CustomWorldMat.PALACE_MANSARD)
        m.addCylinder(MatId.CANVAS_COLOR, rx, curY + 3.62f, rz, 0.07f, 0.04f, 1.15f, 8, 0.95f, 0.78f, 0.28f, CustomWorldMat.PALACE_GOLD)
        m.addSphere(MatId.CANVAS_COLOR, rx, curY + 4.18f, rz, 0.28f, 0.28f, 0.28f, 6, 12, 0.96f, 0.80f, 0.30f, CustomWorldMat.PALACE_GOLD)

        // COLOSSAL 16.2-METER TAPERED OCTAGONAL BLAST-FURNACE SMOKESTACK (-16.2, -12.2) + 3-ARCH BRICK FLUE GALLERY!
        val sx = SMOKESTACK_X
        val sz = SMOKESTACK_Z
        val sy = m.gy(sx, sz)
        // Elevated 3-arch brick flue gallery duct connecting Rotunda to Blast-Furnace Smokestack
        m.addBeam(MatId.WALL_BRICK, rx - 3.6f, ry + 3.45f, rz - 2.6f, sx + 0.4f, sy + 3.45f, sz + 0.4f, 0.96f, 0.96f, 8, 0.70f, 0.35f, 0.27f, CustomWorldMat.SMELTER_BRICK)
        m.addBox(MatId.STONE_LIGHT, (rx - 3.6f + sx) * 0.5f, sy, (rz - 2.6f + sz) * 0.5f, 1.12f, 2.75f, 1.12f, 0.78f, 0.76f, 0.72f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
        // Massive stepped ashlar chimney plinth + 16.2m iron-banded tapered octagonal brick stack!
        m.addBox(MatId.STONE_LIGHT, sx, sy - 0.18f, sz, 3.35f, 1.10f, 3.35f, 0.76f, 0.74f, 0.71f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
        m.addTaperedBox(MatId.STONE_LIGHT, sx, sy + 0.92f, sz, 3.22f, 3.22f, 2.78f, 2.78f, 2.55f, 0.74f, 0.72f, 0.69f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
        m.addBox(MatId.STONE_LIGHT, sx, sy + 3.42f, sz, 3.04f, 0.28f, 3.04f, 0.88f, 0.86f, 0.82f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        m.addCylinder(MatId.WALL_BRICK, sx, sy + 3.68f, sz, 1.52f, 0.88f, 11.80f, 8, 0.72f, 0.36f, 0.28f, CustomWorldMat.SMELTER_BRICK)
        for (bandFrac in floatArrayOf(0.18f, 0.38f, 0.58f, 0.78f, 0.94f)) {
            val byBand = sy + 3.68f + 11.80f * bandFrac
            val brBand = 1.54f - 0.64f * bandFrac
            m.addCylinder(MatId.CANVAS_COLOR, sx, byBand, sz, brBand + 0.07f, brBand + 0.07f, 0.22f, 8, 0.20f, 0.22f, 0.26f, CustomWorldMat.SMELTER_IRON, capTop = false)
        }
        // External steel chimney maintenance ladder ascending the South-East face of the 16.2m smokestack!
        val ladDirX = 0.707f; val ladDirZ = 0.707f
        val ladBaseX = sx + ladDirX * 1.62f; val ladBaseZ = sz + ladDirZ * 1.62f
        val ladTopX = sx + ladDirX * 0.98f; val ladTopZ = sz + ladDirZ * 0.98f
        m.addBeam(MatId.CANVAS_COLOR, ladBaseX - 0.16f, sy + 3.5f, ladBaseZ + 0.16f, ladTopX - 0.16f, sy + 15.3f, ladTopZ + 0.16f, 0.032f, 0.032f, 4, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON)
        m.addBeam(MatId.CANVAS_COLOR, ladBaseX + 0.16f, sy + 3.5f, ladBaseZ - 0.16f, ladTopX + 0.16f, sy + 15.3f, ladTopZ - 0.16f, 0.032f, 0.032f, 4, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON)
        // Corbeled brick dentil crown + cast-iron flue collar + elevated iron spark-arrestor hood!
        m.addCylinder(MatId.STONE_LIGHT, sx, sy + 15.42f, sz, 1.04f, 1.32f, 0.44f, 8, 0.84f, 0.82f, 0.78f, CustomWorldMat.PALACE_LIMESTONE)
        m.addCylinder(MatId.CANVAS_COLOR, sx, sy + 15.84f, sz, 1.16f, 1.06f, 0.36f, 8, 0.18f, 0.20f, 0.24f, CustomWorldMat.SMELTER_IRON)

        m.addShadowQuad(rx, rz, rotR + 1.8f, rotR + 1.8f, 0.54f)
    }

    /** Billowing Foundry Smokestack, Rotunda Steam Cupola & Reverberatory Furnace Smoke Origins! */
    fun buildCannonWorkshopSmokeOrigins(): List<SmokeOrigin> {
        val ls = WorldGeography.OUTER_LANDMARK_SCALE
        val cx = WorldGeography.CANNON_WORKSHOP_X
        val cz = WorldGeography.CANNON_WORKSHOP_Z
        fun pt(lx: Float, lz: Float, hLocal: Float): SmokeOrigin {
            val wx = cx + lx * ls
            val wz = cz + lz * ls
            val wy = renderedTerrainY(wx, wz) + hLocal * ls
            return SmokeOrigin(wx, wy, wz)
        }
        return listOf(
            pt(SMOKESTACK_X, SMOKESTACK_Z, 16.4f),
            pt(FURNACE_X - 0.18f, FURNACE_Z, 7.2f),
            pt(ROTUNDA_X, ROTUNDA_Z, 14.8f)
        )
    }

    private class CannonPartBuf {
        private var verts = FloatArray(4096)
        private var size = 0
        private fun lin(c: Float): Float = (c.coerceIn(0f, 1f)).let { it * it }
        private fun ensure(addFloats: Int) {
            if (size + addFloats > verts.size) {
                var next = verts.size * 2
                while (next < size + addFloats) next *= 2
                verts = verts.copyOf(next)
            }
        }
        fun tri(x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float, x2: Float, y2: Float, z2: Float, bone: Int, r: Float, g: Float, b: Float) {
            val ux = x1 - x0; val uy = y1 - y0; val uz = z1 - z0
            val vx = x2 - x0; val vy = y2 - y0; val vz = z2 - z0
            var nx = uy * vz - uz * vy; var ny = uz * vx - ux * vz; var nz = ux * vy - uy * vx
            val len = sqrt(nx * nx + ny * ny + nz * nz)
            if (len < 1e-6f) return
            nx /= len; ny /= len; nz /= len
            val lr = lin(r); val lg = lin(g); val lb = lin(b); val bv = 0.5f + bone * 10f
            ensure(33)
            var o = size
            verts[o] = x0; verts[o + 1] = y0; verts[o + 2] = z0; verts[o + 3] = nx; verts[o + 4] = ny; verts[o + 5] = nz; verts[o + 6] = 0.5f; verts[o + 7] = bv; verts[o + 8] = lr; verts[o + 9] = lg; verts[o + 10] = lb; o += 11
            verts[o] = x1; verts[o + 1] = y1; verts[o + 2] = z1; verts[o + 3] = nx; verts[o + 4] = ny; verts[o + 5] = nz; verts[o + 6] = 0.5f; verts[o + 7] = bv; verts[o + 8] = lr; verts[o + 9] = lg; verts[o + 10] = lb; o += 11
            verts[o] = x2; verts[o + 1] = y2; verts[o + 2] = z2; verts[o + 3] = nx; verts[o + 4] = ny; verts[o + 5] = nz; verts[o + 6] = 0.5f; verts[o + 7] = bv; verts[o + 8] = lr; verts[o + 9] = lg; verts[o + 10] = lb
            size = o + 11
        }
        fun quad(x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float, x2: Float, y2: Float, z2: Float, x3: Float, y3: Float, z3: Float, bone: Int, r: Float, g: Float, b: Float) {
            tri(x0, y0, z0, x1, y1, z1, x2, y2, z2, bone, r, g, b)
            tri(x0, y0, z0, x2, y2, z2, x3, y3, z3, bone, r, g, b)
        }
        fun box(x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float, bone: Int, r: Float, g: Float, b: Float) {
            quad(x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, bone, r, g, b)
            quad(x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, bone, r * 0.72f, g * 0.72f, b * 0.72f)
            quad(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, bone, r * 0.96f, g * 0.96f, b * 0.96f)
            quad(x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, bone, r * 0.88f, g * 0.88f, b * 0.88f)
            quad(x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, bone, r * 0.92f, g * 0.92f, b * 0.92f)
            quad(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, bone, r * 0.86f, g * 0.86f, b * 0.86f)
        }
        fun loft(rings: Array<FloatArray>, segs: Int, bone: Int, r: Float, g: Float, b: Float) {
            for (k in 0 until rings.size - 1) {
                val r0 = rings[k]; val r1 = rings[k + 1]
                for (i in 0 until segs) {
                    val a0 = TWO_PI * i / segs; val a1 = TWO_PI * (i + 1) / segs
                    val c0 = cos(a0); val s0 = sin(a0); val c1 = cos(a1); val s1 = sin(a1)
                    val sh = 0.88f + 0.12f * (c0 * 0.5f + 0.5f)
                    quad(
                        r0[0] + c0 * r0[3], r0[1], r0[2] + s0 * r0[4],
                        r0[0] + c1 * r0[3], r0[1], r0[2] + s1 * r0[4],
                        r1[0] + c1 * r1[3], r1[1], r1[2] + s1 * r1[4],
                        r1[0] + c0 * r1[3], r1[1], r1[2] + s0 * r1[4],
                        bone, r * sh, g * sh, b * sh
                    )
                }
            }
        }
        fun sphere(cx: Float, cy: Float, cz: Float, rx: Float, ry: Float, rz: Float, stacks: Int, slices: Int, bone: Int, r: Float, g: Float, b: Float) {
            for (st in 0 until stacks) {
                val p0 = -PI.toFloat() * 0.5f + PI.toFloat() * st / stacks
                val p1 = -PI.toFloat() * 0.5f + PI.toFloat() * (st + 1) / stacks
                val cp0 = cos(p0); val sp0 = sin(p0); val cp1 = cos(p1); val sp1 = sin(p1)
                val sh = 0.86f + 0.14f * (sp0 * 0.5f + 0.5f)
                for (sl in 0 until slices) {
                    val t0 = TWO_PI * sl / slices; val t1 = TWO_PI * (sl + 1) / slices
                    val ct0 = cos(t0); val st0 = sin(t0); val ct1 = cos(t1); val st1 = sin(t1)
                    quad(
                        cx + rx * cp0 * ct0, cy + ry * sp0, cz + rz * cp0 * st0,
                        cx + rx * cp0 * ct1, cy + ry * sp0, cz + rz * cp0 * st1,
                        cx + rx * cp1 * ct1, cy + ry * sp1, cz + rz * cp1 * st1,
                        cx + rx * cp1 * ct0, cy + ry * sp1, cz + rz * cp1 * st0,
                        bone, r * sh, g * sh, b * sh
                    )
                }
            }
        }
        fun toArray(): FloatArray = verts.copyOf(size)
    }

    /** Smooth Anatomical Lofted 60fps Animated Royal Bronze Cannon Founder (bone 0=legs, 1=torso/head, 2/3=arms, 4=rigid bronze ladle & cannonball!). */
    fun buildCannonWorkerUnitMesh(): CannonWorkerUnitMesh {
        val body = CannonPartBuf()
        val coat = CannonPartBuf()
        val prop = CannonPartBuf()

        val skinR = 0.90f; val skinG = 0.72f; val skinB = 0.58f
        val bootR = 0.22f; val bootG = 0.17f; val bootB = 0.13f
        val trouserR = 0.26f; val trouserG = 0.24f; val trouserB = 0.25f

        for (side in floatArrayOf(1f, -1f)) {
            val lx = side * 0.114f
            body.sphere(lx, 0.048f, 0.046f, 0.058f, 0.048f, 0.114f, 4, 7, 0, bootR, bootG, bootB)
            body.loft(arrayOf(floatArrayOf(lx, 0.05f, 0f, 0.058f, 0.062f), floatArrayOf(lx, 0.36f, -0.004f, 0.066f, 0.070f)), 8, 0, bootR * 1.08f, bootG * 1.08f, bootB * 1.08f)
            body.loft(arrayOf(floatArrayOf(lx, 0.35f, -0.004f, 0.072f, 0.078f), floatArrayOf(lx, 0.58f, 0.006f, 0.078f, 0.084f), floatArrayOf(lx, 0.86f, 0f, 0.082f, 0.090f)), 9, 0, trouserR, trouserG, trouserB)
        }
        // Lofted Imperial Artillery Founder Tunic (coat) + Heavy Charcoal Fireproof Leather Apron & Leather Foundry Cap
        coat.loft(arrayOf(floatArrayOf(0f, 0.72f, 0f, 0.208f, 0.148f), floatArrayOf(0f, 1.04f, 0.006f, 0.194f, 0.140f), floatArrayOf(0f, 1.28f, 0.012f, 0.224f, 0.150f), floatArrayOf(0f, 1.44f, 0.008f, 0.234f, 0.140f), floatArrayOf(0f, 1.48f, 0f, 0.146f, 0.110f)), 12, 1, 0.94f, 0.94f, 0.94f)
        body.box(-0.16f, 0.42f, 0.135f, 0.16f, 1.24f, 0.185f, 1, 0.26f, 0.20f, 0.16f)
        body.loft(arrayOf(floatArrayOf(0f, 1.45f, 0.006f, 0.056f, 0.058f), floatArrayOf(0f, 1.53f, 0.008f, 0.054f, 0.056f)), 8, 1, skinR * 0.95f, skinG * 0.94f, skinB * 0.93f)
        body.sphere(0f, 1.62f, 0.012f, 0.096f, 0.112f, 0.104f, 6, 10, 1, skinR, skinG, skinB)
        body.loft(arrayOf(floatArrayOf(0f, 1.67f, 0.004f, 0.146f, 0.150f), floatArrayOf(0f, 1.76f, 0f, 0.108f, 0.112f)), 10, 1, 0.22f, 0.18f, 0.16f)

        for (idx in 0 until 2) {
            val isLeft = (idx == 0); val bone = if (isLeft) 2 else 3
            val ax = if (isLeft) 0.232f else -0.232f
            coat.sphere(ax, 1.37f, 0.004f, 0.070f, 0.070f, 0.070f, 4, 7, bone, 0.94f, 0.94f, 0.94f)
            coat.loft(arrayOf(floatArrayOf(ax, 1.36f, 0.004f, 0.062f, 0.064f), floatArrayOf(ax * 1.05f, 1.18f, 0.016f, 0.056f, 0.058f)), 8, bone, 0.92f, 0.92f, 0.92f)
            body.loft(arrayOf(floatArrayOf(ax * 1.05f, 1.18f, 0.016f, 0.048f, 0.050f), floatArrayOf(ax * 1.09f, 0.96f, 0.042f, 0.044f, 0.046f)), 7, bone, skinR, skinG, skinB)
            body.sphere(ax * 1.10f, 0.90f, 0.054f, 0.042f, 0.054f, 0.046f, 4, 6, bone, 0.26f, 0.20f, 0.16f) // Foundry leather gloves!
        }

        // Bone 4 (Rigid Carried Prop): Long bronze pouring ladle + matte-black iron cannonball!
        prop.box(0.25f, 0.22f, 0.18f, 0.305f, 1.92f, 0.235f, 4, 0.56f, 0.40f, 0.24f)
        prop.sphere(0.28f, 1.96f, 0.21f, 0.10f, 0.08f, 0.10f, 4, 8, 4, 0.92f, 0.72f, 0.26f)
        prop.sphere(-0.24f, 0.88f, 0.26f, 0.12f, 0.12f, 0.12f, 4, 8, 4, 0.20f, 0.22f, 0.27f)

        return CannonWorkerUnitMesh(body.toArray(), coat.toArray(), prop.toArray())
    }

    fun buildCannonWorkerActors(): List<CannonWorkerActor> = listOf(
        // 2 Bronze Founders tending the SW Reverberatory Furnace & Molten Launder
        CannonWorkerActor(CannonWorkerRole.BRONZE_FOUNDER, -13.2f, 11.4f, 4.70f, 0.78f, 0.22f, 0.20f, 0.3f, 0),
        CannonWorkerActor(CannonWorkerRole.BRONZE_FOUNDER, -11.4f, 11.8f, 3.14f, 0.84f, 0.78f, 0.66f, 1.9f, 0),
        // 2 Barrel Borers operating the Vertical Boring Derrick & Quenching Basin
        CannonWorkerActor(CannonWorkerRole.BARREL_BORER, -8.2f, 5.2f, 2.35f, 0.72f, 0.24f, 0.24f, 0.9f, 0),
        CannonWorkerActor(CannonWorkerRole.BARREL_BORER, -7.8f, 9.6f, 1.55f, 0.44f, 0.38f, 0.34f, 3.1f, 0),
        // 2 Master Artillerymen inspecting the Rotunda Crucible Portal & SE Munitions Wagon / Mortar Bench
        CannonWorkerActor(CannonWorkerRole.BARREL_BORER, -2.6f, -8.2f, 4.71f, 0.78f, 0.18f, 0.20f, 4.2f, 0),
        CannonWorkerActor(CannonWorkerRole.BARREL_BORER, 12.6f, 6.2f, 1.60f, 0.26f, 0.38f, 0.56f, 5.0f, 0),
        // 2 Ordnance Porters patrolling cleanly around the Central Artillery Turntable Plaza
        CannonWorkerActor(CannonWorkerRole.ORDNANCE_PORTER, 0f, 0f, 0f, 0.76f, 0.20f, 0.20f, 0.0f, 0),
        CannonWorkerActor(CannonWorkerRole.ORDNANCE_PORTER, 0f, 0f, 0f, 0.48f, 0.32f, 0.24f, 2.5f, 1)
    )
}
