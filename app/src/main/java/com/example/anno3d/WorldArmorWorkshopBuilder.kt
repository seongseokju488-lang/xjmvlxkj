package com.example.anno3d

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

data class ArmorWorkerUnitMesh(
    val bodyVerts: FloatArray,
    val coatVerts: FloatArray,
    val propVerts: FloatArray
)

enum class ArmorWorkerRole {
    ARMOR_SMITH,
    PLATE_POLISHER,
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
 * Completely Redesigned Anno 1800 Nuremberg & Milanese Master Armorer's Guildhall
 * ("아노 갑옷 제작소" — Stepped-Brick-Gable Guildhall, Verdigris-Copper Bell Tower,
 * Giant 4.8m Waterwheel Trip-Hammer Plate Forge & Timber-Truss Royal Fitting Gallery).
 *
 * Distinct Renaissance Guildhall & Water-Powered Manufactory silhouette and warm color palette
 * (ochre Tuscan stone, terracotta brick, heavy dark-oak half-timbering, sunlit terracotta barrel-tile
 * roofs, verdigris-copper onion cupola, forged black ironwork, and royal cobalt-blue & gold heraldry):
 *  - Cobblestone Guild Courtyard with Low Tuscan-Stone & Timber-Coped Perimeter Walls and 3 Hooded
 *    Timber-and-Terracotta Guild Gatehouses (South +16.4, North -16.4, East +20.4) flying Cobalt Banners
 *  - NW 3-Story Stepped-Gable Master Armorer's Guildhall (-7.6, -8.8): Iconic 7-step Nuremberg brick
 *    crow-step gable, dark-oak half-timbered upper loft with overhanging hoist crane lifting a gleaming
 *    steel cuirass, and a 16.8m Octagonal Brick & Verdigris-Copper Bell Tower with projecting 3D Steel
 *    Cuirass & Visored Armet Helmet Guild Sign!
 *  - NE 2-Story Timber-Truss Royal Fitting & Engraving Hall (+10.6, -8.8): Open-front oak arcade with
 *    cantilevered balcony, sapphire-velvet dais showcasing 5 Museum Full-Plate Knight Suits & engraving bench
 *  - West Water-Powered Trip-Hammer Plate Forge (-11.4, +6.8): Stone millrace canal powering a giant 4.8m
 *    oak-and-iron overshot waterwheel & flume aqueduct driving a horizontal helve trip-hammer, domed brick
 *    beehive annealing furnace, concertina bellows, 14.2m iron-banded brick chimney, twin anvils & quenching trough
 *  - SE Armor Proving Ground & South-Center Copper-Cupola Guild Forging Wellhead (0.6, +10.2), knight's
 *    quintain impact dummy, weapon rack, sandstone grindstone, jib crate crane, spoked cobalt-and-gold armor
 *    wagon, 4 Living Alpha-Cutout Oaks & Yews, and 8 Animated Master Armorers.
 */
object WorldArmorWorkshopBuilder {

    private const val TWO_PI = (PI * 2.0).toFloat()

    fun buildArmorWorkshop(): WorldArsenalMeshData {
        val m = ArsenalMeshBuilder(WorldGeography.ARMOR_WORKSHOP_X, WorldGeography.ARMOR_WORKSHOP_Z)
        buildGuildCourtyardWallsAndThreeGatehouses(m)
        buildNurembergSteppedGableGuildhallAndCopperTower(m)
        WorldArmorWorkshopDetails.buildWestWaterwheelTripHammerForge(m)
        WorldArmorWorkshopDetails.buildNorthEastFittingAndShowcaseHall(m)
        WorldArmorWorkshopDetails.buildProvingGroundWellheadWagonAndTrees(m)
        return m.build()
    }

    // =========================================================================
    // 1. COURTYARD PAVING, TUSCAN-STONE GUILD WALLS & 3 HOODED GATEHOUSES
    // =========================================================================
    private fun buildGuildCourtyardWallsAndThreeGatehouses(m: ArsenalMeshBuilder) {
        // Warm European cobblestone guild courtyard + Tuscan sandstone ceremonial lanes
        m.addTerrainPavingQuad(
            MatId.STONE_LIGHT, -20.4f, -16.4f, 20.4f, 16.4f,
            0.052f, 0.24f, 0.86f, 0.82f, 0.75f, CustomWorldMat.MARKET_COBBLESTONE, subX = 8, subZ = 7
        )
        m.addTerrainPavingQuad(
            MatId.STONE_LIGHT, -3.2f, -16.2f, 3.6f, 16.2f,
            0.078f, 0.26f, 0.92f, 0.86f, 0.76f, CustomWorldMat.VINEYARD_TUSCAN_STONE, subX = 2, subZ = 7
        )
        m.addTerrainPavingQuad(
            MatId.STONE_LIGHT, -8.8f, -2.4f, 20.2f, 2.4f,
            0.078f, 0.26f, 0.92f, 0.86f, 0.76f, CustomWorldMat.VINEYARD_TUSCAN_STONE, subX = 7, subZ = 2
        )

        // Flush Central Guild Medallion at (0.4, 0.8) — 100% flat & walkable for porters!
        val cy0 = m.gy(0.4f, 0.8f)
        m.addCylinder(MatId.STONE_LIGHT, 0.4f, cy0 + 0.055f, 0.8f, 2.55f, 2.50f, 0.045f, 12, 0.90f, 0.84f, 0.74f, CustomWorldMat.RALLY_PARADE_MOSAIC)
        m.addCylinder(MatId.CANVAS_COLOR, 0.4f, cy0 + 0.095f, 0.8f, 1.05f, 1.02f, 0.028f, 10, 0.16f, 0.32f, 0.66f, CustomWorldMat.RALLY_VELVET_DAMASK)
        m.addCylinder(MatId.CANVAS_COLOR, 0.4f, cy0 + 0.120f, 0.8f, 0.42f, 0.40f, 0.022f, 8, 0.95f, 0.79f, 0.28f, CustomWorldMat.PALACE_GOLD)

        // Warm Tuscan-Stone & Timber-Coped Guild Courtyard Wall with Lantern Piers
        fun addGuildWallRun(x0: Float, z0: Float, x1: Float, z1: Float, bays: Int) {
            val horiz = abs(x1 - x0) > abs(z1 - z0)
            for (i in 0..bays) {
                val t = i.toFloat() / bays
                val cx = x0 + (x1 - x0) * t; val cz = z0 + (z1 - z0) * t
                val cy = m.gy(cx, cz)
                m.addBox(MatId.STONE_LIGHT, cx, cy - 0.18f, cz, 0.88f, 1.88f, 0.88f, 0.88f, 0.81f, 0.70f, 0.46f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
                m.addTaperedBox(MatId.ROOF_TERRACOTTA, cx, cy + 1.70f, cz, 1.08f, 1.08f, 0.18f, 0.18f, 0.48f, 0.94f, 0.74f, 0.56f, 0.6f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE)
                if (i == 0 || i == bays) {
                    m.addWroughtIronLantern(cx, cy + 2.22f, cz, scale = 0.82f, warmTint = true)
                }
                if (i < bays) {
                    val nx = x0 + (x1 - x0) * ((i + 1f) / bays); val nz = z0 + (z1 - z0) * ((i + 1f) / bays)
                    val mx = (cx + nx) * 0.5f; val mz = (cz + nz) * 0.5f
                    val my = m.gy(mx, mz)
                    val span = if (horiz) abs(nx - cx) else abs(nz - cz)
                    m.addBox(MatId.STONE_LIGHT, mx, my - 0.16f, mz, if (horiz) span else 0.50f, 1.28f, if (!horiz) span else 0.50f, 0.86f, 0.79f, 0.68f, 0.46f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
                    m.addBox(MatId.TIMBER_DARK, mx, my + 1.12f, mz, if (horiz) span else 0.62f, 0.16f, if (!horiz) span else 0.62f, 0.38f, 0.24f, 0.14f, 0.65f)
                    // Heavy timber railing above low Tuscan stone wall for warm guild-yard silhouette
                    m.addBeam(MatId.TIMBER_BARN, cx, my + 1.66f, cz, nx, my + 1.66f, nz, 0.055f, 0.055f, 5, 0.56f, 0.38f, 0.22f)
                    for (pk in 1..3) {
                        val pt = pk / 4f
                        val pxp = cx + (nx - cx) * pt; val pzp = cz + (nz - cz) * pt
                        m.addBox(MatId.TIMBER_DARK, pxp, m.gy(pxp, pzp) + 1.28f, pzp, 0.10f, 0.42f, 0.10f, 0.38f, 0.24f, 0.14f, 0.7f)
                    }
                }
            }
        }

        // West wall (continuous behind millrace), North & South walls (open at x = -3.4..+3.4), East wall (open at z = -3.0..+3.0)
        addGuildWallRun(-20.4f, -16.4f, -20.4f, 16.4f, 5)
        addGuildWallRun(-20.4f, -16.4f, -3.5f, -16.4f, 3)
        addGuildWallRun(3.5f, -16.4f, 20.4f, -16.4f, 3)
        addGuildWallRun(-20.4f, 16.4f, -3.5f, 16.4f, 3)
        addGuildWallRun(3.5f, 16.4f, 20.4f, 16.4f, 3)
        addGuildWallRun(20.4f, -16.4f, 20.4f, -3.1f, 2)
        addGuildWallRun(20.4f, 3.1f, 20.4f, 16.4f, 2)

        // Hooded Timber-and-Terracotta Guild Gatehouse helper (South & North along Z)
        fun addTimberGateZ(zPos: Float, outSign: Float, grand: Boolean) {
            val gyG = m.gy(0f, zPos)
            val pierH = if (grand) 4.15f else 3.55f
            for (sx in floatArrayOf(-3.55f, 3.55f)) {
                m.addBox(MatId.STONE_LIGHT, sx, gyG - 0.18f, zPos, 1.48f, 2.05f, 1.48f, 0.88f, 0.81f, 0.70f, 0.46f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
                m.addBox(MatId.WALL_BRICK, sx, gyG + 1.85f, zPos, 1.32f, pierH - 1.85f, 1.32f, 0.82f, 0.46f, 0.30f, 0.48f, CustomWorldMat.SMELTER_BRICK)
                // Royal Cobalt-Blue & Gold Milanese Guild Banners + Heater Shields on gate piers!
                val bz = zPos + outSign * 0.72f
                m.addBox(MatId.CANVAS_COLOR, sx, gyG + 1.35f, bz, 0.78f, 2.15f, 0.06f, 0.16f, 0.32f, 0.66f, 0.8f, CustomWorldMat.RALLY_VELVET_DAMASK)
                m.addBox(MatId.CANVAS_COLOR, sx, gyG + 1.28f, bz + outSign * 0.02f, 0.82f, 0.10f, 0.05f, 0.95f, 0.79f, 0.28f, 0.8f, CustomWorldMat.PALACE_GOLD)
                m.addHeraldicShield(sx, gyG + 2.25f, bz + outSign * 0.06f, if (outSign > 0f) 0f else PI.toFloat(), 0.16f, 0.32f, 0.66f)
                m.addWroughtIronLantern(sx * 0.74f, gyG + pierH - 0.95f, zPos + outSign * 0.92f, scale = 0.88f, warmTint = true)
            }
            WorldArmorWorkshopDetails.addRadialArchZ(m, 0f, gyG + 2.15f, zPos, innerR = 2.65f, outerR = 3.28f, depth = 1.35f, segs = 12)
            // Heavy cantilevered timber gatehouse beam + sweeping terracotta barrel-tile pitched hood!
            m.addBox(MatId.TIMBER_DARK, 0f, gyG + pierH - 0.12f, zPos, 8.65f, 0.48f, 1.85f, 0.36f, 0.23f, 0.14f, 0.65f)
            WorldArmorWorkshopDetails.addTerracottaGableRoof(m, 0f, zPos, 8.85f, 2.25f, gyG + pierH + 0.34f, ridgeH = if (grand) 2.25f else 1.75f, ridgeAlongX = true, overhang = 0.48f, includeGables = true)
            if (grand) {
                // Sculpted 3D Gleaming Steel Sallet Helmet & Crossed Halberds cresting South Gatehouse!
                val crestY = gyG + pierH + 2.65f
                m.addSphere(MatId.CANVAS_COLOR, 0f, crestY + 0.42f, zPos, 0.44f, 0.48f, 0.46f, 5, 10, 0.86f, 0.90f, 0.96f, CustomWorldMat.SMELTER_IRON)
                m.addBeam(MatId.CANVAS_COLOR, -1.55f, crestY - 0.15f, zPos, 1.55f, crestY + 1.15f, zPos, 0.048f, 0.028f, 5, 0.95f, 0.79f, 0.28f, CustomWorldMat.PALACE_GOLD, capEnds = true)
                m.addBeam(MatId.CANVAS_COLOR, 1.55f, crestY - 0.15f, zPos, -1.55f, crestY + 1.15f, zPos, 0.048f, 0.028f, 5, 0.95f, 0.79f, 0.28f, CustomWorldMat.PALACE_GOLD, capEnds = true)
            }
        }
        addTimberGateZ(16.4f, 1f, grand = true)
        addTimberGateZ(-16.4f, -1f, grand = false)

        // East Timber-and-Terracotta Supply Gatehouse (x = +20.4, z = 0)
        val gyE = m.gy(20.4f, 0f)
        for (sz in floatArrayOf(-3.15f, 3.15f)) {
            m.addBox(MatId.STONE_LIGHT, 20.4f, gyE - 0.18f, sz, 1.38f, 1.95f, 1.38f, 0.88f, 0.81f, 0.70f, 0.46f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
            m.addBox(MatId.WALL_BRICK, 20.4f, gyE + 1.75f, sz, 1.24f, 1.85f, 1.24f, 0.82f, 0.46f, 0.30f, 0.48f, CustomWorldMat.SMELTER_BRICK)
            m.addHeraldicShield(21.08f, gyE + 2.15f, sz, (PI * 0.5).toFloat(), 0.16f, 0.32f, 0.66f)
            m.addWroughtIronLantern(21.25f, gyE + 2.95f, sz, scale = 0.82f, warmTint = true)
        }
        WorldArmorWorkshopDetails.addRadialArchX(m, 20.4f, gyE + 2.05f, 0f, innerR = 2.40f, outerR = 3.00f, depth = 1.22f, segs = 10)
        m.addBox(MatId.TIMBER_DARK, 20.4f, gyE + 3.55f, 0f, 1.72f, 0.44f, 7.65f, 0.36f, 0.23f, 0.14f, 0.65f)
        WorldArmorWorkshopDetails.addTerracottaGableRoof(m, 20.4f, 0f, 2.05f, 7.85f, gyE + 3.96f, ridgeH = 1.72f, ridgeAlongX = false, overhang = 0.44f, includeGables = true)
    }

    // =========================================================================
    // 2. NW 3-STORY NUREMBERG STEPPED-GABLE MASTER ARMORER'S GUILDHALL &
    //    16.8m OCTAGONAL BRICK-AND-VERDIGRIS-COPPER BELL TOWER
    // =========================================================================
    private fun buildNurembergSteppedGableGuildhallAndCopperTower(m: ArsenalMeshBuilder) {
        val cx = -7.8f; val cz = -8.7f
        val w = 9.8f; val d = 8.6f
        val x0 = cx - w * 0.5f; val x1 = cx + w * 0.5f
        val z0 = cz - d * 0.5f; val z1 = cz + d * 0.5f
        val y0 = m.gy(cx, cz)

        m.addShadowQuad(cx + 0.4f, cz + 0.5f, w * 0.62f, d * 0.62f, 0.52f)

        // --- GROUND FLOOR: Rusticated Tuscan Ochre Stone Vaulted Base (y0..y1) ---
        val y1 = y0 + 3.75f
        m.addBox(MatId.STONE_LIGHT, cx, y0 - 0.24f, cz, w + 0.36f, 1.05f, d + 0.36f, 0.78f, 0.72f, 0.64f, 0.46f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
        m.addBox(MatId.STONE_LIGHT, cx, y0 + 0.80f, cz, w, 2.95f, d, 0.90f, 0.83f, 0.72f, 0.44f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
        // Wide Arched Oak-and-Iron Guildhall Portal on South Facade (cx, z1)
        WorldArmorWorkshopDetails.addRadialArchZ(m, cx, y0 + 1.85f, z1 + 0.08f, innerR = 1.48f, outerR = 1.98f, depth = 0.42f, segs = 10)
        m.addBox(MatId.TIMBER_DARK, cx, y0 + 0.08f, z1 + 0.06f, 2.75f, 2.95f, 0.22f, 0.32f, 0.20f, 0.12f, 0.65f)
        for (by in floatArrayOf(0.82f, 1.92f)) {
            m.addBox(MatId.CANVAS_COLOR, cx, y0 + by, z1 + 0.18f, 2.62f, 0.10f, 0.05f, 0.24f, 0.26f, 0.30f, 0.8f, CustomWorldMat.SMELTER_IRON)
        }
        m.addWroughtIronLantern(cx - 2.15f, y0 + 2.55f, z1 + 0.42f, scale = 0.86f, warmTint = true)
        m.addWroughtIronLantern(cx + 2.15f, y0 + 2.55f, z1 + 0.42f, scale = 0.86f, warmTint = true)
        // Ground-floor arched iron-grilled workshop windows
        for (wx in floatArrayOf(cx - 3.35f, cx + 3.35f)) {
            m.addCasementWindowZ(wx, y0 + 2.15f, z1, 1.38f, 1.62f, facingSouth = true, ironGrille = true, withShutters = false)
            m.addCasementWindowZ(wx, y0 + 2.15f, z0, 1.38f, 1.62f, facingSouth = false, ironGrille = true, withShutters = false)
        }
        m.addCasementWindowX(x0, y0 + 2.15f, cz, 1.48f, 1.62f, facingEast = false, ironGrille = true)

        // --- 2ND STORY: Terracotta Brick & Exposed Heavy Oak Half-Timbered Guild Floor (y1..y2) ---
        val y2 = y1 + 3.55f
        // Carved oak jetty corbel brackets & bressummer beam
        m.addBox(MatId.TIMBER_DARK, cx, y1 - 0.12f, cz, w + 0.64f, 0.34f, d + 0.64f, 0.36f, 0.23f, 0.14f, 0.65f)
        for (kx in floatArrayOf(x0 + 0.8f, cx - 2.0f, cx + 2.0f, x1 - 0.8f)) {
            m.addBeam(MatId.TIMBER_DARK, kx, y1 - 0.72f, z1, kx, y1 + 0.04f, z1 + 0.34f, 0.12f, 0.12f, 4, 0.36f, 0.23f, 0.14f)
        }
        m.addBox(MatId.WALL_BRICK, cx, y1 + 0.20f, cz, w + 0.36f, 3.35f, d + 0.36f, 0.82f, 0.45f, 0.29f, 0.46f, CustomWorldMat.SMELTER_BRICK)
        // Exposed dark-oak Fachwerk corner & bay posts + diagonal braces
        for (px in floatArrayOf(x0 - 0.16f, cx - 1.85f, cx + 1.85f, x1 + 0.16f)) {
            m.addBox(MatId.TIMBER_DARK, px, y1 + 0.18f, z1 + 0.22f, 0.26f, 3.38f, 0.16f, 0.36f, 0.23f, 0.14f, 0.7f)
            m.addBox(MatId.TIMBER_DARK, px, y1 + 0.18f, z0 - 0.22f, 0.26f, 3.38f, 0.16f, 0.36f, 0.23f, 0.14f, 0.7f)
        }
        m.addBox(MatId.TIMBER_DARK, cx, y2 - 0.16f, cz, w + 0.56f, 0.26f, d + 0.56f, 0.36f, 0.23f, 0.14f, 0.65f)
        // 3 2nd-story European 6-pane casement windows with shutters & geranium flower boxes
        for (wx in floatArrayOf(cx - 3.35f, cx, cx + 3.35f)) {
            m.addCasementWindowZ(wx, y1 + 1.85f, z1 + 0.18f, 1.44f, 1.72f, facingSouth = true, ironGrille = false, withShutters = true, withFlowerBox = true)
            m.addCasementWindowZ(wx, y1 + 1.85f, z0 - 0.18f, 1.44f, 1.72f, facingSouth = false, ironGrille = false, withShutters = true, withFlowerBox = false)
        }

        // --- 3RD STORY & ICONIC 7-STEP NUREMBERG BRICK CROW-STEP GABLE + HOIST CRANE! ---
        val ridgeH = 5.45f
        WorldArmorWorkshopDetails.addTerracottaGableRoof(m, cx, cz, w + 0.36f, d + 0.36f, y2 + 0.06f, ridgeH = ridgeH, ridgeAlongX = false, overhang = 0.56f, includeGables = false)
        // Iconic 7-tier Flemish/Nuremberg Stepped Brick Gable Parapets on South (+Z) & North (-Z) ends!
        for (gz in floatArrayOf(z1 + 0.24f, z0 - 0.24f)) {
            val steps = 7
            for (st in 0 until steps) {
                val frac = st.toFloat() / steps
                val sw = (w + 0.72f) * (1f - frac * 0.86f)
                val sh = (ridgeH + 0.72f) / steps
                val sy = y2 + 0.04f + st * sh
                m.addBox(MatId.WALL_BRICK, cx, sy, gz, sw, sh + 0.06f, 0.54f, 0.82f, 0.45f, 0.29f, 0.48f, CustomWorldMat.SMELTER_BRICK)
                // Carved cream sandstone coping cap on every single crow-step!
                m.addBox(MatId.STONE_LIGHT, cx, sy + sh, gz, sw + 0.14f, 0.12f, 0.66f, 0.94f, 0.88f, 0.78f, 0.55f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
            }
            // Gilded wrought-iron gable pinnacle crowning the stepped peak!
            m.addCylinder(MatId.CANVAS_COLOR, cx, y2 + ridgeH + 0.86f, gz, 0.06f, 0.02f, 1.15f, 6, 0.95f, 0.79f, 0.28f, CustomWorldMat.PALACE_GOLD)
            m.addSphere(MatId.CANVAS_COLOR, cx, y2 + ridgeH + 1.38f, gz, 0.16f, 0.16f, 0.16f, 4, 6, 0.96f, 0.82f, 0.30f, CustomWorldMat.PALACE_GOLD)
        }
        // Attic Loft Double Doors + Overhanging Oak Hoist Beam hoisting a gleaming Steel Breastplate!
        m.addBox(MatId.TIMBER_DARK, cx, y2 + 0.85f, z1 + 0.52f, 1.85f, 2.25f, 0.16f, 0.34f, 0.21f, 0.13f, 0.7f)
        m.addBeam(MatId.TIMBER_DARK, cx, y2 + 3.65f, z1 + 0.25f, cx, y2 + 3.65f, z1 + 2.15f, 0.12f, 0.10f, 6, 0.36f, 0.23f, 0.14f, capEnds = true)
        m.addBeam(MatId.CANVAS_COLOR, cx, y2 + 3.62f, z1 + 1.88f, cx, y2 + 1.65f, z1 + 1.88f, 0.022f, 0.022f, 4, 0.24f, 0.26f, 0.30f, CustomWorldMat.SMELTER_IRON)
        m.addCylinder(MatId.CANVAS_COLOR, cx, y2 + 1.15f, z1 + 1.88f, 0.24f, 0.30f, 0.52f, 8, 0.86f, 0.90f, 0.96f, CustomWorldMat.SMELTER_IRON)

        // --- SIGNATURE 16.8m OCTAGONAL BRICK-AND-VERDIGRIS-COPPER BELL & GUILD TOWER (-3.0, -5.2) ---
        run {
            val tx = -3.0f; val tz = -5.2f
            val ty = m.gy(tx, tz)
            // Tuscan-stone octagonal base + tall terracotta-brick tower shaft with stone stringcourses
            m.addCylinder(MatId.STONE_LIGHT, tx, ty - 0.22f, tz, 2.12f, 2.02f, 3.85f, 8, 0.88f, 0.81f, 0.70f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
            m.addCylinder(MatId.WALL_BRICK, tx, ty + 3.62f, tz, 1.96f, 1.88f, 6.25f, 8, 0.82f, 0.45f, 0.29f, CustomWorldMat.SMELTER_BRICK)
            m.addCylinder(MatId.STONE_LIGHT, tx, ty + 9.85f, tz, 1.90f, 2.22f, 0.48f, 8, 0.94f, 0.88f, 0.78f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
            // Open 8-Column Guild Bell Lantern Cupola with Hanging Sculpted Bronze Guild Bell!
            val bellY = ty + 10.32f
            for (k in 0 until 8) {
                val a = k * (TWO_PI / 8f) + (PI / 8.0).toFloat()
                m.addCylinder(MatId.STONE_LIGHT, tx + cos(a) * 1.72f, bellY, tz + sin(a) * 1.72f, 0.14f, 0.12f, 2.05f, 6, 0.94f, 0.88f, 0.78f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
            }
            m.addCylinder(MatId.CANVAS_COLOR, tx, bellY + 0.65f, tz, 0.62f, 0.30f, 0.86f, 10, 0.84f, 0.56f, 0.24f, CustomWorldMat.RALLY_BRONZE_RELIEF)
            m.addCylinder(MatId.STONE_LIGHT, tx, bellY + 2.02f, tz, 2.02f, 2.18f, 0.32f, 8, 0.94f, 0.88f, 0.78f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
            // Iconic Ribbed Verdigris-Copper Onion Cupola & Gilded Spire Finial!
            val domeY = bellY + 2.34f
            m.addCylinder(MatId.ROOF_COPPER, tx, domeY, tz, 2.24f, 1.85f, 0.95f, 8, 0.34f, 0.66f, 0.58f)
            m.addSphere(MatId.ROOF_COPPER, tx, domeY + 1.55f, tz, 1.82f, 1.38f, 1.82f, 5, 10, 0.32f, 0.64f, 0.56f)
            m.addCone(MatId.ROOF_COPPER, tx, domeY + 2.55f, tz, 0.95f, 2.05f, 8, 0.36f, 0.68f, 0.60f)
            m.addSphere(MatId.CANVAS_COLOR, tx, domeY + 4.65f, tz, 0.22f, 0.22f, 0.22f, 4, 8, 0.96f, 0.80f, 0.28f, CustomWorldMat.PALACE_GOLD)

            // SIGNATURE PROJECTING WROUGHT-IRON GUILD SIGN: 3D STEEL CUIRASS & VISORED HELMET!
            val sy = ty + 4.45f
            val sx = tx + 1.95f; val sz = tz + 1.85f
            m.addBeam(MatId.CANVAS_COLOR, tx + 1.15f, sy + 0.82f, tz + 1.15f, sx + 0.75f, sy + 0.82f, sz + 0.45f, 0.055f, 0.048f, 5, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON, capEnds = true)
            m.addBeam(MatId.CANVAS_COLOR, tx + 1.15f, sy - 0.25f, tz + 1.15f, sx + 0.15f, sy + 0.82f, sz + 0.12f, 0.045f, 0.040f, 5, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON)
            m.addCylinder(MatId.CANVAS_COLOR, sx + 0.22f, sy - 0.48f, sz + 0.18f, 0.32f, 0.38f, 0.68f, 10, 0.86f, 0.90f, 0.96f, CustomWorldMat.SMELTER_IRON)
            m.addSphere(MatId.CANVAS_COLOR, sx + 0.22f, sy + 0.40f, sz + 0.18f, 0.24f, 0.28f, 0.24f, 4, 8, 0.96f, 0.80f, 0.28f, CustomWorldMat.PALACE_GOLD)
        }
    }

    /** 60fps Animated Master Plate Armorer (bone-encoded WorkerVertBuf — ZERO walking stretching!). */
    fun buildArmorWorkerUnitMesh(): ArmorWorkerUnitMesh {
        val body = WorldTextileCommon.WorkerVertBuf()
        val coat = WorldTextileCommon.WorkerVertBuf()
        val prop = WorldTextileCommon.WorkerVertBuf(defaultBone = 4)

        // Bone 0: Heavy iron-shod blacksmith boots & charcoal work trousers
        body.addBox(-0.11f, 0.00f, 0.02f, 0.14f, 0.24f, 0.22f, 0.22f, 0.18f, 0.15f, bone = 0)
        body.addBox(0.11f, 0.00f, 0.02f, 0.14f, 0.24f, 0.22f, 0.22f, 0.18f, 0.15f, bone = 0)
        body.addBox(-0.11f, 0.24f, 0.0f, 0.15f, 0.54f, 0.17f, 0.26f, 0.25f, 0.28f, bone = 0)
        body.addBox(0.11f, 0.24f, 0.0f, 0.15f, 0.54f, 0.17f, 0.26f, 0.25f, 0.28f, bone = 0)
        // Bone 1: Heavy leather smithing apron, belt, neck, head & armorer's open steel cap
        body.addBox(0.0f, 0.42f, 0.145f, 0.34f, 0.78f, 0.05f, 0.42f, 0.26f, 0.15f, bone = 1)
        body.addBox(0.0f, 0.74f, 0.0f, 0.44f, 0.09f, 0.30f, 0.26f, 0.17f, 0.11f, bone = 1)
        body.addBox(0.0f, 1.38f, 0.0f, 0.13f, 0.09f, 0.13f, 0.90f, 0.72f, 0.58f, bone = 1)
        body.addBox(0.0f, 1.46f, 0.0f, 0.22f, 0.23f, 0.22f, 0.92f, 0.74f, 0.60f, bone = 1)
        body.addBox(0.0f, 1.66f, 0.0f, 0.27f, 0.10f, 0.27f, 0.68f, 0.72f, 0.78f, bone = 1)
        // Bones 2 & 3: Muscular forearms
        body.addBox(0.24f, 0.92f, 0.16f, 0.10f, 0.10f, 0.28f, 0.90f, 0.72f, 0.58f, bone = 2)
        body.addBox(-0.24f, 0.88f, 0.14f, 0.10f, 0.10f, 0.26f, 0.90f, 0.72f, 0.58f, bone = 3)

        // Dynamically tinted armory guild tunic (Bone 1) & rolled sleeves (Bones 2 & 3)
        coat.addBox(0.0f, 0.80f, 0.0f, 0.42f, 0.58f, 0.28f, 1.0f, 1.0f, 1.0f, bone = 1)
        coat.addBox(0.26f, 0.96f, 0.02f, 0.13f, 0.36f, 0.15f, 0.94f, 0.94f, 0.94f, bone = 2)
        coat.addBox(-0.26f, 0.96f, 0.02f, 0.13f, 0.36f, 0.15f, 0.94f, 0.94f, 0.94f, bone = 3)

        // Bone 4: Rigid carried blacksmith hammer + gleaming steel breastplate!
        prop.addBox(0.26f, 0.86f, 0.29f, 0.05f, 0.38f, 0.05f, 0.56f, 0.38f, 0.20f)
        prop.addBox(0.26f, 1.22f, 0.29f, 0.10f, 0.12f, 0.22f, 0.34f, 0.37f, 0.42f)
        prop.addBox(-0.22f, 0.82f, 0.32f, 0.30f, 0.36f, 0.12f, 0.80f, 0.84f, 0.90f)

        return ArmorWorkerUnitMesh(body.toArray(), coat.toArray(), prop.toArray())
    }

    fun buildArmorWorkerActors(): List<ArmorWorkerActor> = listOf(
        // 3 Master Plate Smiths working at the West Waterwheel Trip-Hammer Forge & Anvils
        ArmorWorkerActor(ArmorWorkerRole.ARMOR_SMITH, -8.3f, 3.65f, -1.57f, 0.18f, 0.36f, 0.72f, 0.2f, 0),
        ArmorWorkerActor(ArmorWorkerRole.ARMOR_SMITH, -8.3f, 6.20f, -1.57f, 0.74f, 0.46f, 0.18f, 1.4f, 0),
        ArmorWorkerActor(ArmorWorkerRole.ARMOR_SMITH, -8.3f, 9.65f, -1.57f, 0.68f, 0.24f, 0.20f, 2.7f, 0),
        // 3 Master Plate Polishers tending the NE Fitting Gallery, SE Proving Yard & Guildhall Portal
        ArmorWorkerActor(ArmorWorkerRole.PLATE_POLISHER, 10.6f, -3.5f, 3.14f, 0.16f, 0.34f, 0.70f, 0.6f, 0),
        ArmorWorkerActor(ArmorWorkerRole.PLATE_POLISHER, 10.5f, 8.4f, 1.57f, 0.82f, 0.64f, 0.24f, 2.1f, 0),
        ArmorWorkerActor(ArmorWorkerRole.PLATE_POLISHER, -7.8f, -3.2f, 0.0f, 0.26f, 0.46f, 0.32f, 3.4f, 0),
        // 2 Armor Porters patrolling cleanly across the wide-open central courtyard (armorLoop0 & armorLoop1)
        ArmorWorkerActor(ArmorWorkerRole.ARMOR_PORTER, 0f, 0f, 0f, 0.18f, 0.36f, 0.72f, 0.0f, 0),
        ArmorWorkerActor(ArmorWorkerRole.ARMOR_PORTER, 0f, 0f, 0f, 0.74f, 0.48f, 0.20f, 2.4f, 1)
    )
}
