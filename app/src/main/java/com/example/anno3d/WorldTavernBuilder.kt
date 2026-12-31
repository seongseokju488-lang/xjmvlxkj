package com.example.anno3d

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Ultra-Precision Redesign of the 19th-Century European Anno 1800 Grand Tavern & Royal Brewhouse
 * ("아노 주점" — Belle Epoque Claret-Brick Brasserie, Clock-Tower Inn, Copper-Kettle Brewhouse
 * & Victorian Bandstand Beer-Garden) sited on the sunlit Northern Royal Civic Boulevard
 * (`TAVERN_X = 52, TAVERN_Z = -172`).
 *
 * Completely distinct Belle Epoque & Victorian Brasserie architectural silhouette & material palette:
 *  - Seamless Dressed Cobblestone & Ivory-Limestone Courtyard with Central Mosaic Medallion,
 *    Low Balustrade-and-Wrought-Iron Perimeter Walls, 4 Living Alpha-Cutout Oaks & Yews, and
 *    Twin Grand Arched Coaching Gateways (North & South at z = ±14.4)
 *  - 3-Story Claret-Brick & Ivory-Limestone Belle Epoque Inn Hall:
 *      * Ground-floor 5-Bay Arched Limestone Arcade Veranda with Emerald-and-Cream Striped Bistro
 *        Awnings, Mahogany Double Doors & Warm Frosted Gaslamps
 *      * 2nd-floor Claret-Brick Banquet Hall with Carved Corner Quoins, 6-Pane Casement Windows
 *        (sky-reflective glass, parted curtains, emerald shutters & geranium boxes) and a Central
 *        Projecting Wrought-Iron Juliet Balcony
 *      * Steep Midnight-Slate Parisian Mansard Roof with Gilded Ridge Cresting, 4 Arched Dormers,
 *        and an Iconic 18.6m Central Belle Epoque Clock & Bell Tower (4 gilded clock faces, open
 *        8-column belfry with hanging bronze bell, ribbed pavilion spire & sculpted 3D Gilded
 *        Hop-Wreath and Twin Crossed Foaming Tankards Inn Sign!)
 *  - East Copper-Domed Royal Craft Brewhouse with Twin Hammered-Copper Brewing Kettle Domes,
 *    Swan-Neck Vapor Pipes, Octagonal Malt-Kiln Pagoda Chimney & Open-Air Brass Draft Tap Pavilion
 *  - SW 8-Column Victorian Bandstand Gazebo (cupola roof, gilded lyre spire, bass drum & music stands)
 *    paired with Burgundy-and-Cream Striped Market-Umbrella Bistro Tables
 *  - Octagonal Stone Rotisserie Hearth (`FIREPIT_X = 4.2, FIREPIT_Z = 6.6` — live 3D fire!),
 *    Tiered Limestone Wine-Cask Courtyard Fountain (`addWaterQuad`), Authentic 4-Wheeled Spoked
 *    Brewer's Dray Wagon, and 10 Animated Innkeepers, Servers & Patrons.
 */
data class WorldTavernData(
    val matChunks: List<WorldMatChunk>,
    val shadowVerts: FloatArray,
    val waterVerts: FloatArray
)

enum class TavernActorRole {
    INNKEEPER_SERVER,
    BEER_GARDEN_PATRON,
    COURTYARD_STROLLER
}

data class TavernActor(
    val role: TavernActorRole,
    val homeLx: Float,
    val homeLz: Float,
    val faceYaw: Float,
    val phaseOffset: Float,
    val loopIndex: Int,
    val coatR: Float,
    val coatG: Float,
    val coatB: Float
)

data class TavernUnitMesh(
    val bodyVerts: FloatArray,
    val coatVerts: FloatArray,
    val propVerts: FloatArray
)

object WorldTavernBuilder {

    private const val TWO_PI = (PI * 2.0).toFloat()

    // Exact 1:1 local coordinates shared with SmelterFireRenderer & chimney smoke!
    const val FIREPIT_X = 4.2f
    const val FIREPIT_Z = 6.6f
    const val CHIMNEY_W_X = -11.4f
    const val CHIMNEY_W_Z = -8.6f
    const val CHIMNEY_E_X = 13.8f
    const val CHIMNEY_E_Z = -9.6f

    fun renderedTerrainY(wx: Float, wz: Float): Float =
        WorldMilitaryBarracksBuilder.renderedTerrainY(wx, wz)

    fun buildTavern(): WorldTavernData {
        val m = ArsenalMeshBuilder(WorldGeography.TAVERN_X, WorldGeography.TAVERN_Z)
        buildBelleEpoqueCourtyardGatesAndTrees(m)
        buildBelleEpoqueClockTowerInnHall(m)
        WorldTavernDetails.buildCopperBrewhouseAndTapPavilion(m)
        WorldTavernDetails.buildBandstandGazeboAndBistroGarden(m)
        WorldTavernDetails.buildRotisserieHearthFountainAndWagon(m)
        val built = m.build()
        return WorldTavernData(built.matChunks, built.shadowVerts, built.waterVerts)
    }

    // =========================================================================
    // 1. COURTYARD PAVING, WROUGHT-IRON BALUSTRADE WALLS, ARCHED GATES & TREES
    // =========================================================================
    private fun buildBelleEpoqueCourtyardGatesAndTrees(m: ArsenalMeshBuilder) {
        // Warm dressed European cobblestone courtyard (zero green border lines!)
        m.addTerrainPavingQuad(
            MatId.STONE_LIGHT, -18.4f, -14.4f, 18.4f, 14.4f,
            yOffset = 0.048f, uvScale = 0.25f,
            r = 0.88f, g = 0.85f, b = 0.79f,
            custom = CustomWorldMat.MARKET_COBBLESTONE, subX = 8, subZ = 7
        )
        // Warm ivory-limestone ceremonial promenades connecting North/South gates & arcade terrace
        m.addTerrainPavingQuad(
            MatId.STONE_LIGHT, -2.6f, -14.2f, 2.6f, 14.2f,
            yOffset = 0.072f, uvScale = 0.28f,
            r = 0.95f, g = 0.92f, b = 0.87f,
            custom = CustomWorldMat.PALACE_LIMESTONE, subX = 2, subZ = 7
        )
        m.addTerrainPavingQuad(
            MatId.STONE_LIGHT, -14.4f, -0.2f, 15.2f, 2.8f,
            yOffset = 0.072f, uvScale = 0.28f,
            r = 0.95f, g = 0.92f, b = 0.87f,
            custom = CustomWorldMat.PALACE_LIMESTONE, subX = 7, subZ = 2
        )
        // Flush inlaid Mosaic Medallion at main promenade crossroads (0.0, 1.5) — 100% walkable!
        val medY = m.gy(0.0f, 1.5f)
        m.addCylinder(MatId.STONE_LIGHT, 0.0f, medY + 0.06f, 1.5f, 2.15f, 2.10f, 0.036f, 16, 0.94f, 0.91f, 0.86f, CustomWorldMat.RALLY_PARADE_MOSAIC)
        m.addCylinder(MatId.CANVAS_COLOR, 0.0f, medY + 0.092f, 1.5f, 0.78f, 0.76f, 0.024f, 12, 0.74f, 0.20f, 0.20f, CustomWorldMat.RALLY_VELVET_DAMASK)
        m.addCylinder(MatId.CANVAS_COLOR, 0.0f, medY + 0.114f, 1.5f, 0.34f, 0.32f, 0.020f, 10, 0.95f, 0.79f, 0.28f, CustomWorldMat.PALACE_GOLD)

        // Refined Belle Epoque Limestone Dwarf Wall + Forged-Iron Scroll Railings & Gaslamp Piers
        fun addIronWallRun(x0: Float, z0: Float, x1: Float, z1: Float, bays: Int) {
            val horiz = kotlin.math.abs(x1 - x0) > kotlin.math.abs(z1 - z0)
            for (i in 0..bays) {
                val t = i.toFloat() / bays
                val cx = x0 + (x1 - x0) * t; val cz = z0 + (z1 - z0) * t
                val cy = m.gy(cx, cz)
                // Limestone pier with molded cap & gilded finial orb
                m.addBox(MatId.STONE_LIGHT, cx, cy - 0.18f, cz, 0.76f, 1.68f, 0.76f, 0.92f, 0.89f, 0.83f, 0.48f, CustomWorldMat.FORTRESS_ASHLAR)
                m.addBox(MatId.STONE_LIGHT, cx, cy + 1.50f, cz, 0.90f, 0.18f, 0.90f, 0.96f, 0.93f, 0.88f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
                if (i == 0 || i == bays) {
                    m.addWroughtIronLantern(cx, cy + 1.72f, cz, scale = 0.86f, warmTint = true)
                } else {
                    m.addSphere(MatId.CANVAS_COLOR, cx, cy + 1.84f, cz, 0.16f, 0.16f, 0.16f, 4, 6, 0.95f, 0.79f, 0.28f, CustomWorldMat.PALACE_GOLD)
                }
                if (i < bays) {
                    val nx = x0 + (x1 - x0) * ((i + 1f) / bays); val nz = z0 + (z1 - z0) * ((i + 1f) / bays)
                    val mx = (cx + nx) * 0.5f; val mz = (cz + nz) * 0.5f
                    val my = m.gy(mx, mz)
                    val span = if (horiz) kotlin.math.abs(nx - cx) else kotlin.math.abs(nz - cz)
                    // Low dressed-stone dwarf wall + limestone coping
                    m.addBox(MatId.STONE_LIGHT, mx, my - 0.16f, mz, if (horiz) span else 0.42f, 0.82f, if (!horiz) span else 0.42f, 0.90f, 0.87f, 0.81f, 0.48f, CustomWorldMat.FORTRESS_ASHLAR)
                    m.addBox(MatId.STONE_LIGHT, mx, my + 0.66f, mz, if (horiz) span else 0.52f, 0.14f, if (!horiz) span else 0.52f, 0.96f, 0.93f, 0.88f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
                    // Wrought-iron top & bottom rails + 5 gilded spearhead pickets per bay
                    m.addBeam(MatId.CANVAS_COLOR, cx, my + 1.54f, cz, nx, my + 1.54f, nz, 0.028f, 0.028f, 4, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON)
                    m.addBeam(MatId.CANVAS_COLOR, cx, my + 0.94f, cz, nx, my + 0.94f, nz, 0.024f, 0.024f, 4, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON)
                    for (pk in 1..5) {
                        val pt = pk / 6f
                        val pxp = cx + (nx - cx) * pt; val pzp = cz + (nz - cz) * pt
                        val pyp = m.gy(pxp, pzp)
                        m.addCylinder(MatId.CANVAS_COLOR, pxp, pyp + 0.80f, pzp, 0.018f, 0.018f, 0.78f, 4, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON, capTop = false)
                        m.addCone(MatId.CANVAS_COLOR, pxp, pyp + 1.58f, pzp, 0.036f, 0.13f, 4, 0.95f, 0.79f, 0.28f, CustomWorldMat.PALACE_GOLD)
                    }
                }
            }
        }

        // West & East walls + North & South walls split cleanly around the 6.8m coaching gates!
        addIronWallRun(-18.4f, -14.4f, -18.4f, 14.4f, 5)
        addIronWallRun(18.4f, -14.4f, 18.4f, 14.4f, 5)
        addIronWallRun(-18.4f, -14.4f, -3.5f, -14.4f, 3)
        addIronWallRun(3.5f, -14.4f, 18.4f, -14.4f, 3)
        addIronWallRun(-18.4f, 14.4f, -3.5f, 14.4f, 3)
        addIronWallRun(3.5f, 14.4f, 18.4f, 14.4f, 3)

        // Twin Grand Belle Epoque Wrought-Iron Arch Coaching Gateways (North z = -14.4, South z = +14.4)
        fun addCoachingGate(zPos: Float, outwardSign: Float) {
            val gyG = m.gy(0f, zPos)
            for (sx in floatArrayOf(-3.55f, 3.55f)) {
                m.addBox(MatId.STONE_LIGHT, sx, gyG - 0.18f, zPos, 1.32f, 0.95f, 1.32f, 0.88f, 0.85f, 0.79f, 0.48f, CustomWorldMat.FORTRESS_ASHLAR)
                m.addBox(MatId.WALL_BRICK, sx, gyG + 0.77f, zPos, 1.12f, 2.75f, 1.12f, 0.72f, 0.24f, 0.22f, 0.48f, CustomWorldMat.MARKET_BRICK)
                m.addBox(MatId.STONE_LIGHT, sx, gyG + 3.52f, zPos, 1.36f, 0.30f, 1.36f, 0.96f, 0.93f, 0.88f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
                // Ornate slate-and-gold obelisk cap + frosted gaslamp
                m.addTaperedBox(MatId.ROOF_SLATE, sx, gyG + 3.82f, zPos, 1.08f, 1.08f, 0.26f, 0.26f, 0.72f, 0.26f, 0.31f, 0.40f, 0.5f, CustomWorldMat.PALACE_MANSARD)
                m.addWroughtIronLantern(sx, gyG + 4.58f, zPos, scale = 0.82f, warmTint = true)
                // Deep burgundy & gold heraldic tavern banner hanging on pier exterior
                val bz = zPos + outwardSign * 0.62f
                m.addBox(MatId.CANVAS_COLOR, sx, gyG + 1.55f, bz, 0.66f, 1.48f, 0.05f, 0.72f, 0.16f, 0.18f, 0.8f, CustomWorldMat.RALLY_VELVET_DAMASK)
                m.addBox(MatId.CANVAS_COLOR, sx, gyG + 2.95f, bz + outwardSign * 0.02f, 0.74f, 0.10f, 0.06f, 0.96f, 0.80f, 0.28f, 0.8f, CustomWorldMat.PALACE_GOLD)
                m.addDisk(MatId.CANVAS_COLOR, sx, gyG + 2.32f, bz + outwardSign * 0.04f, 0.18f, 10, 0f, 0f, outwardSign, 0.96f, 0.80f, 0.28f, CustomWorldMat.PALACE_GOLD)
            }
            // Sweeping Forged-Iron Arch Overthrow spanning the 7.1m gateway + Gilded Crest Medallion + Hanging Lantern!
            val archSegs = 12
            val halfSpan = 3.25f
            for (i in 0 until archSegs) {
                val t0 = i.toFloat() / archSegs; val t1 = (i + 1f) / archSegs
                val a0 = PI.toFloat() * (1f - t0); val a1 = PI.toFloat() * (1f - t1)
                val x0a = cos(a0) * halfSpan; val y0a = gyG + 3.68f + sin(a0) * 1.48f
                val x1a = cos(a1) * halfSpan; val y1a = gyG + 3.68f + sin(a1) * 1.48f
                m.addBeam(MatId.CANVAS_COLOR, x0a, y0a, zPos, x1a, y1a, zPos, 0.065f, 0.065f, 6, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON)
                m.addBeam(MatId.CANVAS_COLOR, x0a, y0a + 0.34f, zPos, x1a, y1a + 0.34f, zPos, 0.045f, 0.045f, 5, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON)
                if (i % 2 == 1) {
                    m.addBeam(MatId.CANVAS_COLOR, x0a, y0a, zPos, x0a, y0a + 0.34f, zPos, 0.025f, 0.025f, 4, 0.95f, 0.79f, 0.28f, CustomWorldMat.PALACE_GOLD)
                }
            }
            // Gilded crown crest at arch apex + hanging frosted entry lantern!
            m.addDisk(MatId.CANVAS_COLOR, 0f, gyG + 5.65f, zPos + outwardSign * 0.03f, 0.44f, 12, 0f, 0f, outwardSign, 0.96f, 0.80f, 0.28f, CustomWorldMat.PALACE_GOLD)
            m.addDisk(MatId.CANVAS_COLOR, 0f, gyG + 5.65f, zPos - outwardSign * 0.03f, 0.44f, 12, 0f, 0f, -outwardSign, 0.96f, 0.80f, 0.28f, CustomWorldMat.PALACE_GOLD)
            m.addBeam(MatId.CANVAS_COLOR, 0f, gyG + 5.15f, zPos, 0f, gyG + 4.35f, zPos, 0.026f, 0.026f, 4, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON)
            m.addWroughtIronLantern(0f, gyG + 3.92f, zPos, scale = 0.92f, warmTint = true)
        }
        addCoachingGate(-14.4f, -1f)
        addCoachingGate(14.4f, 1f)

        // 4 Living Alpha-Cutout Courtyard Trees (exact locked-village wind-swaying foliage!)
        m.addLivingOakTree(-16.1f, -11.9f, scale = 0.92f, seed = 11)
        m.addLivingYewTree(16.4f, -12.1f, height = 6.2f, seed = 17)
        m.addLivingOakTree(-16.1f, 12.1f, scale = 0.96f, seed = 23)
        m.addLivingYewTree(16.5f, 11.9f, height = 5.9f, seed = 29)
    }

    // =========================================================================
    // 2. 3-STORY BELLE EPOQUE CLARET-BRICK BRASSERIE & 18.6m CLOCK-TOWER INN
    // =========================================================================
    private fun buildBelleEpoqueClockTowerInnHall(m: ArsenalMeshBuilder) {
        val x0 = -13.6f; val x1 = 3.6f
        val z0 = -11.6f; val z1 = -2.2f
        val cx = (x0 + x1) * 0.5f // -5.0f
        val cz = (z0 + z1) * 0.5f // -6.9f
        val w = x1 - x0           // 17.2f
        val d = z1 - z0           // 9.4f
        val y0 = m.gy(cx, cz)

        m.addShadowQuad(cx + 0.4f, cz + 0.6f, w * 0.56f, d * 0.62f, 0.52f)

        // --- GROUND FLOOR: Warm Rusticated Ivory Limestone Arcade & Taproom (y0..y0+3.85) ---
        val y1 = y0 + 3.85f
        m.addBox(MatId.STONE_LIGHT, cx, y0 - 0.22f, cz, w + 0.30f, 1.12f, d + 0.30f, 0.86f, 0.83f, 0.77f, 0.46f, CustomWorldMat.FORTRESS_ASHLAR)
        m.addBox(MatId.STONE_LIGHT, cx, y0 + 0.90f, cz, w, 2.95f, d, 0.94f, 0.91f, 0.85f, 0.44f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.STONE_LIGHT, cx, y1 - 0.14f, cz, w + 0.48f, 0.28f, d + 0.48f, 0.97f, 0.94f, 0.89f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)

        // South Shaded Veranda Colonnade (z = -2.2..-0.35) with 6 Fluted Limestone Columns & Striped Bistro Awnings!
        val colZ = z1 + 1.85f // -0.35f
        val colXs = floatArrayOf(-13.2f, -9.9f, -6.7f, -3.3f, -0.1f, 3.2f)
        // Raised stone veranda terrace floor
        m.addBox(MatId.STONE_LIGHT, cx, y0 - 0.08f, z1 + 0.98f, w + 0.24f, 0.24f, 2.12f, 0.93f, 0.90f, 0.85f, 0.45f, CustomWorldMat.PALACE_LIMESTONE)
        for (px in colXs) {
            m.addBox(MatId.STONE_LIGHT, px, y0 + 0.14f, colZ, 0.56f, 0.62f, 0.56f, 0.94f, 0.91f, 0.86f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
            m.addCylinder(MatId.STONE_LIGHT, px, y0 + 0.76f, colZ, 0.22f, 0.19f, 2.74f, 10, 0.96f, 0.93f, 0.88f, CustomWorldMat.PALACE_LIMESTONE)
            m.addBox(MatId.STONE_LIGHT, px, y0 + 3.48f, colZ, 0.58f, 0.24f, 0.58f, 0.97f, 0.94f, 0.89f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
            // Warm wrought-iron sconce gaslamp on center & outer veranda piers
            if (px == -6.7f || px == -3.3f || px == -13.2f || px == 3.2f) {
                m.addWroughtIronLantern(px, y0 + 2.45f, colZ + 0.34f, scale = 0.70f, warmTint = true)
            }
        }
        // Veranda entablature roof slab & decorative wrought-iron parapet rail
        m.addBox(MatId.STONE_LIGHT, cx, y0 + 3.70f, z1 + 1.02f, w + 0.42f, 0.34f, 2.26f, 0.96f, 0.93f, 0.88f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBeam(MatId.CANVAS_COLOR, x0 - 0.1f, y0 + 4.62f, colZ + 0.18f, x1 + 0.1f, y0 + 4.62f, colZ + 0.18f, 0.035f, 0.035f, 5, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON)
        for (pi in 0..22) {
            val bx = x0 + 0.15f + pi * ((w - 0.30f) / 22f)
            m.addCylinder(MatId.CANVAS_COLOR, bx, y0 + 4.04f, colZ + 0.18f, 0.018f, 0.018f, 0.58f, 4, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON, capTop = false)
        }

        // Emerald-and-Cream Striped French Bistro Awnings projecting from the two flanking veranda bays!
        for (bay in arrayOf(floatArrayOf(-12.9f, -7.0f), floatArrayOf(-3.0f, 2.9f))) {
            val bx0 = bay[0]; val bx1 = bay[1]
            val stripes = 8
            val sw = (bx1 - bx0) / stripes
            for (si in 0 until stripes) {
                val sx0 = bx0 + si * sw; val sx1 = sx0 + sw
                val isGreen = si % 2 == 0
                val sr = if (isGreen) 0.14f else 0.96f
                val sg = if (isGreen) 0.44f else 0.93f
                val sb = if (isGreen) 0.28f else 0.84f
                m.addQuad(
                    MatId.CANVAS_COLOR,
                    sx0, y0 + 2.74f, colZ + 0.68f, sx1, y0 + 2.74f, colZ + 0.68f,
                    sx1, y0 + 3.48f, colZ - 0.05f, sx0, y0 + 3.48f, colZ - 0.05f,
                    0f, 0f, 1f, 1f, sr, sg, sb, CustomWorldMat.RALLY_VELVET_DAMASK
                )
                m.addQuad(
                    MatId.CANVAS_COLOR,
                    sx0, y0 + 2.48f, colZ + 0.69f, sx1, y0 + 2.48f, colZ + 0.69f,
                    sx1, y0 + 2.74f, colZ + 0.69f, sx0, y0 + 2.74f, colZ + 0.69f,
                    0f, 0f, 1f, 1f, sr * 0.92f, sg * 0.92f, sb * 0.92f, CustomWorldMat.RALLY_VELVET_DAMASK
                )
            }
        }

        // Grand Recessed Mahogany & Brass Double Doors at Center (cx = -5.0, z = z1)
        m.addBox(MatId.STONE_LIGHT, cx, y0 + 0.14f, z1 + 0.10f, 3.45f, 3.24f, 0.36f, 0.96f, 0.93f, 0.88f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.TIMBER_DARK, cx, y0 + 0.16f, z1 + 0.16f, 2.72f, 2.86f, 0.22f, 0.34f, 0.18f, 0.12f, 0.65f)
        // Brass kickplates, door handles & arched glass transom fanlight above doors!
        m.addBox(MatId.CANVAS_COLOR, cx, y0 + 0.20f, z1 + 0.28f, 2.52f, 0.28f, 0.04f, 0.94f, 0.78f, 0.28f, 0.8f, CustomWorldMat.PALACE_GOLD)
        m.addBox(MatId.CANVAS_COLOR, cx - 0.18f, y0 + 1.42f, z1 + 0.30f, 0.08f, 0.42f, 0.08f, 0.96f, 0.80f, 0.28f, 0.8f, CustomWorldMat.PALACE_GOLD)
        m.addBox(MatId.CANVAS_COLOR, cx + 0.18f, y0 + 1.42f, z1 + 0.30f, 0.08f, 0.42f, 0.08f, 0.96f, 0.80f, 0.28f, 0.8f, CustomWorldMat.PALACE_GOLD)
        m.addGradientQuad(
            MatId.CANVAS_COLOR,
            cx - 1.24f, y0 + 2.48f, z1 + 0.28f, cx + 1.24f, y0 + 2.48f, z1 + 0.28f,
            cx + 1.24f, y0 + 2.94f, z1 + 0.28f, cx - 1.24f, y0 + 2.94f, z1 + 0.28f,
            0.94f, 0.78f, 0.42f, 1.0f, 0.92f, 0.68f, CustomWorldMat.NONE
        )

        // Realistic 6-Pane European Casement Windows on Ground Floor (South, North, West)
        for (wx in floatArrayOf(-11.5f, -8.3f, -1.7f, 1.5f)) {
            m.addCasementWindowZ(wx, y0 + 2.15f, z1, 1.52f, 1.72f, facingSouth = true, ironGrille = false, withShutters = false, withFlowerBox = false)
            m.addCasementWindowZ(wx, y0 + 2.15f, z0, 1.52f, 1.72f, facingSouth = false, ironGrille = false, withShutters = true, withFlowerBox = false)
        }
        for (wz in floatArrayOf(cz - 2.2f, cz + 2.2f)) {
            m.addCasementWindowX(x0, y0 + 2.15f, wz, 1.48f, 1.68f, facingEast = false, ironGrille = false)
        }

        // --- 2ND FLOOR: Rich Claret-Burgundy Dressed Brick Banquet Hall & Corner Quoins (y1..y2) ---
        val y2 = y1 + 3.65f
        m.addBox(MatId.WALL_BRICK, cx, y1, cz, w, y2 - y1, d, 0.72f, 0.24f, 0.22f, 0.46f, CustomWorldMat.MARKET_BRICK)
        // Carved ivory-limestone corner quoins & dentil cornice eaves!
        for (qx in floatArrayOf(x0, x1)) {
            for (qz in floatArrayOf(z0, z1)) {
                for (q in 0 until 5) {
                    val qw = if (q % 2 == 0) 0.56f else 0.40f
                    m.addBox(MatId.STONE_LIGHT, qx, y1 + 0.14f + q * 0.68f, qz, qw, 0.50f, qw, 0.96f, 0.93f, 0.87f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
                }
            }
        }
        m.addBox(MatId.STONE_LIGHT, cx, y2 - 0.18f, cz, w + 0.62f, 0.34f, d + 0.62f, 0.97f, 0.94f, 0.89f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)

        // 2nd-floor tall casement windows with emerald louvered shutters & terracotta geranium flower boxes!
        for (wx in floatArrayOf(-11.5f, -8.3f, -1.7f, 1.5f)) {
            m.addCasementWindowZ(wx, y1 + 1.85f, z1, 1.45f, 1.88f, facingSouth = true, ironGrille = false, withShutters = true, withFlowerBox = true)
            m.addCasementWindowZ(wx, y1 + 1.85f, z0, 1.45f, 1.88f, facingSouth = false, ironGrille = false, withShutters = true, withFlowerBox = false)
        }
        // Center 2nd-floor tall French balcony doors opening onto the veranda terrace!
        m.addCasementWindowZ(cx, y1 + 1.72f, z1, 2.05f, 2.28f, facingSouth = true, ironGrille = false, withShutters = true, withFlowerBox = false)
        for (wz in floatArrayOf(cz - 2.2f, cz + 2.2f)) {
            m.addCasementWindowX(x0, y1 + 1.85f, wz, 1.45f, 1.82f, facingEast = false, ironGrille = false)
        }

        // --- 3RD FLOOR: Steep Parisian Midnight-Slate Mansard Roof + Gilded Cresting + 4 Dormers ---
        val mansardH = 3.65f
        val yRoofTop = y2 + mansardH
        m.addTaperedBox(
            MatId.ROOF_SLATE, cx, y2 + 0.12f, cz,
            w + 0.72f, d + 0.72f, w - 2.40f, d - 2.60f, mansardH,
            0.25f, 0.30f, 0.40f, 0.40f, CustomWorldMat.PALACE_MANSARD
        )
        // Upper gently-hipped zinc-slate deck + gilded Parisian rooftop cresting balustrade!
        m.addTaperedBox(
            MatId.ROOF_SLATE, cx, yRoofTop + 0.10f, cz,
            w - 2.30f, d - 2.50f, w - 4.40f, d - 4.40f, 0.72f,
            0.22f, 0.27f, 0.36f, 0.45f, CustomWorldMat.PALACE_MANSARD
        )
        m.addBox(MatId.CANVAS_COLOR, cx, yRoofTop + 0.12f, cz + (d - 2.55f) * 0.5f, w - 2.36f, 0.34f, 0.10f, 0.96f, 0.80f, 0.28f, 0.7f, CustomWorldMat.PALACE_GOLD)
        m.addBox(MatId.CANVAS_COLOR, cx, yRoofTop + 0.12f, cz - (d - 2.55f) * 0.5f, w - 2.36f, 0.34f, 0.10f, 0.96f, 0.80f, 0.28f, 0.7f, CustomWorldMat.PALACE_GOLD)

        // 4 Sculpted Limestone & Slate Parisian Attic Dormer Windows (South & North mansard slopes!)
        for (dx in floatArrayOf(-11.2f, -8.3f, -1.7f, 1.2f)) {
            for (sideS in booleanArrayOf(true, false)) {
                val dz = if (sideS) z1 - 0.55f else z0 + 0.55f
                m.addBox(MatId.STONE_LIGHT, dx, y2 + 0.55f, dz, 1.56f, 1.85f, 1.35f, 0.95f, 0.92f, 0.87f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
                m.addCasementWindowZ(dx, y2 + 1.48f, dz + (if (sideS) 0.68f else -0.68f), 0.98f, 1.18f, facingSouth = sideS, ironGrille = false, withShutters = false, withFlowerBox = false)
                m.addTaperedBox(MatId.ROOF_SLATE, dx, y2 + 2.38f, dz, 1.72f, 1.52f, 0.24f, 0.90f, 0.72f, 0.24f, 0.29f, 0.38f, 0.55f, CustomWorldMat.PALACE_MANSARD)
            }
        }

        // --- ICONIC 18.6m CENTRAL BELLE EPOQUE CLOCK & BELL TOWER (cx = -5.0, cz = -4.2) ---
        run {
            val tx = cx; val tz = z1 - 2.0f // -4.2f — rises proudly above the grand front facade!
            val tw = 3.85f
            val baseT = y2 + 0.12f
            // Claret-brick & limestone pilastered clock-tower shaft (y2..y2+5.1)
            m.addBox(MatId.WALL_BRICK, tx, baseT, tz, tw, 4.95f, tw, 0.72f, 0.24f, 0.22f, 0.48f, CustomWorldMat.MARKET_BRICK)
            for (sx in floatArrayOf(-1f, 1f)) {
                for (sz in floatArrayOf(-1f, 1f)) {
                    m.addBox(MatId.STONE_LIGHT, tx + sx * (tw * 0.48f), baseT, tz + sz * (tw * 0.48f), 0.46f, 5.05f, 0.46f, 0.96f, 0.93f, 0.88f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
                }
            }
            m.addBox(MatId.STONE_LIGHT, tx, baseT + 4.95f, tz, tw + 0.58f, 0.36f, tw + 0.58f, 0.97f, 0.94f, 0.89f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)

            // 4 Crisp Gilded-Ring Ivory Clock Faces (South, North, East, West) with dark-iron hands!
            val clkY = baseT + 3.05f
            val clkOff = tw * 0.5f + 0.08f
            val faces = arrayOf(
                floatArrayOf(0f, 0f, 1f), floatArrayOf(0f, 0f, -1f),
                floatArrayOf(1f, 0f, 0f), floatArrayOf(-1f, 0f, 0f)
            )
            for (f in faces) {
                val fx = tx + f[0] * clkOff; val fz = tz + f[2] * clkOff
                m.addDisk(MatId.CANVAS_COLOR, fx, clkY, fz, 1.18f, 16, f[0], 0f, f[2], 0.96f, 0.80f, 0.28f, CustomWorldMat.PALACE_GOLD)
                m.addDisk(MatId.WALL_CREAM, fx + f[0] * 0.03f, clkY, fz + f[2] * 0.03f, 0.98f, 16, f[0], 0f, f[2], 0.98f, 0.96f, 0.90f)
                // Dark iron clock hands (10:10 classic showcase pose!)
                val hx = fx + f[0] * 0.06f; val hz = fz + f[2] * 0.06f
                val txDir = -f[2]; val tzDir = f[0]
                m.addBeam(MatId.CANVAS_COLOR, hx, clkY, hz, hx + txDir * 0.52f, clkY + 0.48f, hz + tzDir * 0.52f, 0.042f, 0.025f, 4, 0.14f, 0.15f, 0.18f, CustomWorldMat.SMELTER_IRON)
                m.addBeam(MatId.CANVAS_COLOR, hx, clkY, hz, hx - txDir * 0.42f, clkY + 0.28f, hz - tzDir * 0.42f, 0.052f, 0.030f, 4, 0.14f, 0.15f, 0.18f, CustomWorldMat.SMELTER_IRON)
                m.addSphere(MatId.CANVAS_COLOR, hx, clkY, hz, 0.09f, 0.09f, 0.09f, 3, 6, 0.96f, 0.80f, 0.28f, CustomWorldMat.PALACE_GOLD)
            }

            // Open 8-Column Stone Belfry Lantern Cupola housing a Sculpted Bronze Tavern Dinner Bell!
            val belfryY = baseT + 5.31f
            m.addCylinder(MatId.STONE_LIGHT, tx, belfryY, tz, 1.88f, 1.82f, 0.36f, 8, 0.95f, 0.92f, 0.87f, CustomWorldMat.PALACE_LIMESTONE)
            for (k in 0 until 8) {
                val a = k * (TWO_PI / 8f) + (PI / 8.0).toFloat()
                m.addCylinder(MatId.STONE_LIGHT, tx + cos(a) * 1.54f, belfryY + 0.34f, tz + sin(a) * 1.54f, 0.14f, 0.12f, 2.08f, 7, 0.96f, 0.93f, 0.88f, CustomWorldMat.PALACE_LIMESTONE)
            }
            // Hanging sculpted bronze tavern bell right inside the open belfry!
            m.addBeam(MatId.TIMBER_DARK, tx - 1.35f, belfryY + 2.28f, tz, tx + 1.35f, belfryY + 2.28f, tz, 0.11f, 0.11f, 6, 0.38f, 0.24f, 0.15f)
            m.addCylinder(MatId.CANVAS_COLOR, tx, belfryY + 1.02f, tz, 0.62f, 0.32f, 0.88f, 12, 0.84f, 0.56f, 0.24f, CustomWorldMat.RALLY_BRONZE_RELIEF)
            m.addSphere(MatId.CANVAS_COLOR, tx, belfryY + 1.92f, tz, 0.32f, 0.24f, 0.32f, 4, 8, 0.88f, 0.60f, 0.26f, CustomWorldMat.RALLY_BRONZE_RELIEF)
            m.addCylinder(MatId.STONE_LIGHT, tx, belfryY + 2.40f, tz, 1.88f, 2.04f, 0.34f, 8, 0.97f, 0.94f, 0.89f, CustomWorldMat.PALACE_LIMESTONE)

            // Ribbed Midnight-Slate & Gilded-Brass Bell-Cast Pavilion Spire + Golden Finial!
            val spireY = belfryY + 2.74f
            m.addCylinder(MatId.ROOF_SLATE, tx, spireY, tz, 2.02f, 1.18f, 1.48f, 8, 0.25f, 0.30f, 0.40f, CustomWorldMat.PALACE_MANSARD)
            m.addCone(MatId.ROOF_SLATE, tx, spireY + 1.46f, tz, 1.22f, 2.35f, 8, 0.22f, 0.27f, 0.36f, CustomWorldMat.PALACE_MANSARD)
            for (k in 0 until 8) {
                val a = k * (TWO_PI / 8f) + (PI / 8.0).toFloat()
                val cs = cos(a); val sn = sin(a)
                m.addBeam(MatId.CANVAS_COLOR, tx + cs * 1.98f, spireY + 0.04f, tz + sn * 1.98f, tx + cs * 1.18f, spireY + 1.48f, tz + sn * 1.18f, 0.042f, 0.036f, 5, 0.96f, 0.80f, 0.28f, CustomWorldMat.PALACE_GOLD)
                m.addBeam(MatId.CANVAS_COLOR, tx + cs * 1.18f, spireY + 1.48f, tz + sn * 1.18f, tx, spireY + 3.82f, tz, 0.036f, 0.022f, 5, 0.96f, 0.80f, 0.28f, CustomWorldMat.PALACE_GOLD)
            }
            m.addCylinder(MatId.CANVAS_COLOR, tx, spireY + 3.74f, tz, 0.14f, 0.035f, 1.18f, 8, 0.96f, 0.80f, 0.28f, CustomWorldMat.PALACE_GOLD)
            m.addSphere(MatId.CANVAS_COLOR, tx, spireY + 4.18f, tz, 0.24f, 0.24f, 0.24f, 4, 8, 0.98f, 0.84f, 0.32f, CustomWorldMat.PALACE_GOLD)
        }

        // --- SIGNATURE PROJECTING WROUGHT-IRON INN SIGN: 3D GILDED HOP-WREATH & FOAMING TANKARD! ---
        run {
            val sx = x1 + 0.15f; val sz = colZ + 0.12f
            val sy = y1 + 0.65f
            m.addBeam(MatId.CANVAS_COLOR, sx - 0.15f, sy + 0.82f, sz, sx + 1.95f, sy + 0.82f, sz + 0.45f, 0.055f, 0.050f, 6, 0.20f, 0.22f, 0.26f, CustomWorldMat.SMELTER_IRON, capEnds = true)
            m.addBeam(MatId.CANVAS_COLOR, sx - 0.15f, sy - 0.32f, sz, sx + 1.25f, sy + 0.82f, sz + 0.28f, 0.045f, 0.040f, 5, 0.20f, 0.22f, 0.26f, CustomWorldMat.SMELTER_IRON)
            val signX = sx + 1.28f; val signZ = sz + 0.30f
            // Gilded oval wreath medallion + sculpted 3D foaming beer tankard suspended inside!
            m.addDisk(MatId.CANVAS_COLOR, signX, sy - 0.08f, signZ + 0.04f, 0.78f, 14, 0f, 0f, 1f, 0.96f, 0.80f, 0.28f, CustomWorldMat.PALACE_GOLD)
            m.addDisk(MatId.CANVAS_COLOR, signX, sy - 0.08f, signZ - 0.04f, 0.78f, 14, 0f, 0f, -1f, 0.96f, 0.80f, 0.28f, CustomWorldMat.PALACE_GOLD)
            m.addDisk(MatId.CANVAS_COLOR, signX, sy - 0.08f, signZ + 0.07f, 0.62f, 14, 0f, 0f, 1f, 0.68f, 0.16f, 0.18f, CustomWorldMat.RALLY_VELVET_DAMASK)
            m.addDisk(MatId.CANVAS_COLOR, signX, sy - 0.08f, signZ - 0.07f, 0.62f, 14, 0f, 0f, -1f, 0.68f, 0.16f, 0.18f, CustomWorldMat.RALLY_VELVET_DAMASK)
            m.addCylinder(MatId.CANVAS_COLOR, signX, sy - 0.56f, signZ, 0.30f, 0.27f, 0.72f, 10, 0.96f, 0.78f, 0.24f, CustomWorldMat.PALACE_GOLD)
            m.addSphere(MatId.WALL_CREAM, signX, sy + 0.20f, signZ, 0.34f, 0.18f, 0.34f, 4, 8, 1.0f, 0.98f, 0.93f)
        }

        // --- WEST ORNATE CLARET-BRICK & LIMESTONE HEARTH CHIMNEY (Smoke Origin #1!) ---
        run {
            val chX = CHIMNEY_W_X; val chZ = CHIMNEY_W_Z
            val chY = m.gy(chX, chZ)
            m.addBox(MatId.WALL_BRICK, chX, chY + 7.2f, chZ, 1.38f, 5.85f, 1.38f, 0.72f, 0.25f, 0.22f, 0.48f, CustomWorldMat.MARKET_BRICK)
            m.addBox(MatId.STONE_LIGHT, chX, chY + 13.02f, chZ, 1.66f, 0.36f, 1.66f, 0.96f, 0.93f, 0.88f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
            for (ox in floatArrayOf(-0.30f, 0.30f)) {
                m.addCylinder(MatId.ROOF_TERRACOTTA, chX + ox, chY + 13.36f, chZ, 0.17f, 0.14f, 0.56f, 8, 0.86f, 0.48f, 0.30f)
            }
        }
    }

    // =========================================================================
    // 3. COZY TAVERN HEARTH CHIMNEY & ROASTING-PIT SMOKE ORIGINS
    // =========================================================================
    fun buildTavernSmokeOrigins(): List<SmokeOrigin> {
        val ls = WorldGeography.OUTER_LANDMARK_SCALE
        val cx = WorldGeography.TAVERN_X
        val cz = WorldGeography.TAVERN_Z
        fun pt(lx: Float, lz: Float, hLocal: Float): SmokeOrigin {
            val wx = cx + lx * ls
            val wz = cz + lz * ls
            val wy = renderedTerrainY(wx, wz) + hLocal * ls
            return SmokeOrigin(wx, wy, wz)
        }
        return listOf(
            pt(CHIMNEY_W_X, CHIMNEY_W_Z, 14.0f),
            pt(CHIMNEY_E_X, CHIMNEY_E_Z, 14.4f),
            pt(FIREPIT_X, FIREPIT_Z, 2.05f)
        )
    }

    // =========================================================================
    // 4. TAVERN INNKEEPER / PATRON UNIT MESH & 10 ANIMATED ACTORS
    // =========================================================================
    private class TavernPartBuf {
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

    fun buildTavernUnitMesh(): TavernUnitMesh {
        val body = TavernPartBuf()
        val coat = TavernPartBuf()
        val prop = TavernPartBuf()

        val skinR = 0.90f; val skinG = 0.72f; val skinB = 0.58f
        val bootR = 0.26f; val bootG = 0.17f; val bootB = 0.11f
        val trouserR = 0.24f; val trouserG = 0.23f; val trouserB = 0.26f

        for (side in floatArrayOf(1f, -1f)) {
            val lx = side * 0.114f
            body.sphere(lx, 0.046f, 0.045f, 0.058f, 0.046f, 0.112f, 4, 7, 0, bootR, bootG, bootB)
            body.loft(arrayOf(floatArrayOf(lx, 0.05f, 0f, 0.056f, 0.060f), floatArrayOf(lx, 0.36f, -0.004f, 0.066f, 0.070f)), 8, 0, bootR * 1.06f, bootG * 1.06f, bootB * 1.06f)
            body.loft(arrayOf(floatArrayOf(lx, 0.35f, -0.004f, 0.072f, 0.078f), floatArrayOf(lx, 0.58f, 0.006f, 0.078f, 0.084f), floatArrayOf(lx, 0.86f, 0f, 0.082f, 0.090f)), 9, 0, trouserR, trouserG, trouserB)
        }
        // Smart Belle Epoque waistcoat & crisp bistro apron!
        coat.loft(arrayOf(floatArrayOf(0f, 0.72f, 0f, 0.204f, 0.146f), floatArrayOf(0f, 1.04f, 0.006f, 0.190f, 0.138f), floatArrayOf(0f, 1.28f, 0.012f, 0.220f, 0.148f), floatArrayOf(0f, 1.44f, 0.008f, 0.230f, 0.138f), floatArrayOf(0f, 1.48f, 0f, 0.144f, 0.108f)), 12, 1, 0.94f, 0.94f, 0.94f)
        body.box(-0.15f, 0.56f, 0.13f, 0.15f, 1.18f, 0.175f, 1, 0.96f, 0.94f, 0.88f)
        body.loft(arrayOf(floatArrayOf(0f, 1.45f, 0.006f, 0.056f, 0.058f), floatArrayOf(0f, 1.53f, 0.008f, 0.054f, 0.056f)), 8, 1, skinR * 0.95f, skinG * 0.94f, skinB * 0.93f)
        body.sphere(0f, 1.62f, 0.012f, 0.096f, 0.112f, 0.104f, 6, 10, 1, skinR, skinG, skinB)
        // Classic Belle Epoque bowler / straw boater cap
        body.loft(arrayOf(floatArrayOf(0f, 1.67f, 0.004f, 0.146f, 0.150f), floatArrayOf(0f, 1.77f, 0f, 0.102f, 0.108f)), 10, 1, 0.22f, 0.20f, 0.24f)

        for (idx in 0 until 2) {
            val isLeft = (idx == 0); val bone = if (isLeft) 2 else 3
            val ax = if (isLeft) 0.228f else -0.228f
            coat.sphere(ax, 1.37f, 0.004f, 0.068f, 0.068f, 0.068f, 4, 7, bone, 0.94f, 0.94f, 0.94f)
            coat.loft(arrayOf(floatArrayOf(ax, 1.36f, 0.004f, 0.060f, 0.062f), floatArrayOf(ax * 1.05f, 1.18f, 0.016f, 0.054f, 0.056f)), 8, bone, 0.92f, 0.92f, 0.92f)
            body.loft(arrayOf(floatArrayOf(ax * 1.05f, 1.18f, 0.016f, 0.048f, 0.050f), floatArrayOf(ax * 1.09f, 0.96f, 0.042f, 0.044f, 0.046f)), 7, bone, skinR, skinG, skinB)
            body.sphere(ax * 1.10f, 0.90f, 0.054f, 0.040f, 0.054f, 0.046f, 4, 6, bone, skinR, skinG, skinB)
        }
        // Golden foaming beer tankard raised cheerily in right hand (Bone 3)!
        prop.box(-0.31f, 0.90f, 0.06f, -0.17f, 1.14f, 0.20f, 3, 0.96f, 0.76f, 0.20f)
        prop.box(-0.32f, 1.14f, 0.05f, -0.16f, 1.21f, 0.21f, 3, 1.0f, 0.98f, 0.92f)

        return TavernUnitMesh(body.toArray(), coat.toArray(), prop.toArray())
    }

    fun buildTavernActors(): List<TavernActor> {
        fun yawTo(x0: Float, z0: Float, x1: Float, z1: Float) = atan2(x1 - x0, z1 - z0)
        return listOf(
            // 3 Innkeepers & Bar Servers tending the Brass Draft Tap Bar, Grand Arcade & Rotisserie Hearth
            TavernActor(TavernActorRole.INNKEEPER_SERVER, 10.2f, 0.35f, yawTo(10.2f, 0.35f, 10.2f, 4.0f), 0.2f, -1, 0.74f, 0.18f, 0.20f),
            TavernActor(TavernActorRole.INNKEEPER_SERVER, -5.0f, 0.65f, yawTo(-5.0f, 0.65f, -5.0f, 6.0f), 1.4f, -1, 0.16f, 0.44f, 0.28f),
            TavernActor(TavernActorRole.INNKEEPER_SERVER, 4.2f, 4.35f, yawTo(4.2f, 4.35f, 4.2f, 6.6f), 2.6f, -1, 0.78f, 0.48f, 0.18f),
            // 4 Merry Patrons & Bandstand Musicians around the Striped Umbrella Tables, Bandstand & Rotisserie Hearth
            TavernActor(TavernActorRole.BEER_GARDEN_PATRON, -7.2f, 5.2f, yawTo(-7.2f, 5.2f, -4.8f, 4.9f), 0.7f, -1, 0.22f, 0.36f, 0.62f),
            TavernActor(TavernActorRole.BEER_GARDEN_PATRON, -7.2f, 9.2f, yawTo(-7.2f, 9.2f, -11.0f, 7.2f), 1.9f, -1, 0.64f, 0.26f, 0.38f),
            TavernActor(TavernActorRole.BEER_GARDEN_PATRON, 1.5f, 5.4f, yawTo(1.5f, 5.4f, 4.2f, 6.6f), 3.2f, -1, 0.28f, 0.48f, 0.26f),
            TavernActor(TavernActorRole.BEER_GARDEN_PATRON, 7.4f, 5.6f, yawTo(7.4f, 5.6f, 4.2f, 6.6f), 4.5f, -1, 0.74f, 0.30f, 0.22f),
            // 3 Courtyard Strollers & Servers promenading along tavernLoop0 & tavernLoop1
            TavernActor(TavernActorRole.COURTYARD_STROLLER, 0.0f, 1.4f, 0.0f, 0.5f, 0, 0.80f, 0.56f, 0.20f),
            TavernActor(TavernActorRole.COURTYARD_STROLLER, 8.8f, 1.6f, 0.0f, 2.4f, 0, 0.22f, 0.46f, 0.56f),
            TavernActor(TavernActorRole.COURTYARD_STROLLER, -1.6f, 11.8f, 0.0f, 4.2f, 1, 0.68f, 0.24f, 0.28f)
        )
    }
}
