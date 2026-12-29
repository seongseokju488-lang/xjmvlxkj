package com.example.anno3d

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class WorldWineryData(
    val matChunks: List<WorldMatChunk>,
    val shadowVerts: FloatArray,
    val waterVerts: FloatArray
)

data class WineryWorkerUnitMesh(
    val bodyVerts: FloatArray,
    val coatVerts: FloatArray,
    val propVerts: FloatArray
)

enum class WineryWorkerRole {
    PRESS_OPERATOR,
    MASTER_VINTNER,
    BARREL_PORTER
}

data class WineryWorkerActor(
    val role: WineryWorkerRole,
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
 * Ultra-Detailed Anno 1800 Grand Estate Winery & Barrel Cellar ("아노 양조장")
 * Sited directly south of the Vineyard Estate at (WINERY_X = -158, WINERY_Z = 144),
 * strictly outside the locked ±72 x ±62 village, receiving fresh purple grapes from the north
 * and dispatching aged oak wine barrels east to the Orchard & Grand Marketplace.
 *
 * Features:
 * - 42m x 34m Flagstone Estate Courtyard & Stone Compound Wall with North Grape-Delivery Gate
 *   (directly facing the Vineyard!) and East Wine-Dispatch Gate crowned with gilded wine-cask finials
 * - Grand 2-Story Château Winery Hall (NW–North): rusticated stone cellar base, recessed oak cellar
 *   arch doors, half-timbered upper tasting hall, sunlit terracotta gable roof, octagonal verdigris
 *   copper bell cupola, and tall red-brick winery chimney
 * - Open-Air Timber Grape Press Pavilion ("포도 압착실", NE): massive vertical oak Screw-Beam Wine
 *   Press crushing burgundy grapes above a wide stone collecting basin filled with shimmering ruby must,
 *   flanked by 3 giant iron-hooped Oak Fermentation Vats with timber inspection catwalk steps
 * - South Shaded Oak-Barrel Aging Arcade ("오크통 숙성고"): open stone-and-timber cellar gallery
 *   stacked 2-high with 14 sculpted horizontal oak wine barrels banded with dark wrought-iron hoops
 * - Central Stone Courtyard Fountain (live animated water), Wine Bottling & Crate Packing Bench
 *   stocked with emerald wine bottles, and a 2-Wheeled Wine Cask Delivery Wagon loaded with oak barrels
 * - 8 Articulated 60fps Winery Artisans (Press Operators, Master Vintners & Barrel Porters)
 */
object WorldWineryBuilder {

    internal fun renderedTerrainY(px: Float, pz: Float): Float = WorldTextileCommon.terrainY(px, pz)

    /** Sculpted horizontal oak wine barrel resting on cradle chocks with dark wrought-iron hoops. */
    private fun WorldTextileCommon.TextileMeshBuilder.addWineBarrelW(
        wx: Float, wy: Float, wz: Float,
        rad: Float = 0.56f, len: Float = 1.42f, alongX: Boolean = false
    ) {
        // Oak barrel staves
        addHorizontalCylinderW(MatId.TIMBER_BARN, wx, wy + rad, wz, rad, len, alongX = alongX, segs = 10, sr = 0.66f, sg = 0.44f, sb = 0.24f)
        // Twin dark iron binding hoops near ends + center belly
        for (off in floatArrayOf(-len * 0.36f, 0f, len * 0.36f)) {
            if (alongX) {
                addHorizontalCylinderW(MatId.TIMBER_DARK, wx + off, wy + rad, wz, rad * 1.035f, 0.08f, alongX = true, segs = 10, sr = 0.22f, sg = 0.22f, sb = 0.24f)
            } else {
                addHorizontalCylinderW(MatId.TIMBER_DARK, wx, wy + rad, wz + off, rad * 1.035f, 0.08f, alongX = false, segs = 10, sr = 0.22f, sg = 0.22f, sb = 0.24f)
            }
        }
    }

    /** Massive open-top vertical oak fermentation vat with iron hoops & rich burgundy fermenting must. */
    private fun WorldTextileCommon.TextileMeshBuilder.addFermentationVat(
        lcx: Float, lcz: Float, rad: Float, height: Float
    ) {
        val wx = ox + lcx; val wz = oz + lcz
        val y = groundY(lcx, lcz)
        addShadowQuad(lcx, lcz, rad * 1.25f, rad * 1.25f)
        // Stone circular plinth ring
        addCylinderW(MatId.STONE_LIGHT, wx, y - 0.08f, wz, rad * 1.08f, rad * 1.05f, 0.26f, 12, 0.64f, 0.62f, 0.58f)
        // Heavy oak vat stave drum
        addCylinderW(MatId.TIMBER_BARN, wx, y + 0.16f, wz, rad, rad * 0.96f, height, 12, 0.62f, 0.42f, 0.23f, capTop = false)
        // 3 dark iron binding hoops around the fermentation vat
        for (hf in floatArrayOf(0.24f, 0.55f, 0.86f)) {
            addCylinderW(MatId.TIMBER_DARK, wx, y + 0.16f + height * hf, wz, rad * 1.02f, rad * 1.02f, 0.11f, 12, 0.22f, 0.22f, 0.25f, capTop = false)
        }
        // Deep ruby-purple fermenting grape must surface at the top of the vat
        addCylinderW(MatId.CANVAS_COLOR, wx, y + 0.16f + height - 0.18f, wz, rad * 0.90f, rad * 0.90f, 0.08f, 12, 0.48f, 0.09f, 0.22f)
    }

    fun buildWinery(): WorldWineryData {
        val ox = WorldGeography.WINERY_X
        val oz = WorldGeography.WINERY_Z
        val mb = WorldTextileCommon.TextileMeshBuilder(ox, oz)

        // 1. WARM FLAGSTONE COURTYARD & STONE ESTATE WALL WITH NORTH & EAST GATES (41m x 34m)
        mb.addTerrainCourtyard(MatId.STONE_LIGHT, 20.5f, 17.0f, cols = 8, rows = 6, sr = 0.85f, sg = 0.82f, sb = 0.74f)
        mb.addCompoundPerimeter(
            wallMat = MatId.STONE_LIGHT,
            postMat = MatId.STONE_LIGHT,
            halfW = 20.5f, halfD = 17.0f,
            wallH = 1.25f,
            gateNorth = true, gateSouth = false, gateEast = true, gateWest = false,
            wr = 0.80f, wg = 0.76f, wb = 0.68f,
            pr = 0.64f, pg = 0.60f, pb = 0.54f
        )
        // North Grape-Delivery Gate Arch (facing Vineyard!) & East Wine-Dispatch Gate Arch with burgundy finials
        mb.addGateArch(0f, -17.0f, alongX = true, pillarMat = MatId.STONE_LIGHT, beamMat = MatId.TIMBER_DARK, accentR = 0.64f, accentG = 0.14f, accentB = 0.24f)
        mb.addGateArch(20.5f, 0f, alongX = false, pillarMat = MatId.STONE_LIGHT, beamMat = MatId.TIMBER_DARK, accentR = 0.64f, accentG = 0.14f, accentB = 0.24f)

        // 2. GRAND 2-STORY CHÂTEAU WINERY & CELLAR HALL (NW Quadrant: lx: -18..-4, lz: -14..-2)
        val hx = -11.4f; val hz = -8.2f
        val hWx = ox + hx; val hWz = oz + hz
        val hy = renderedTerrainY(hWx, hWz)
        mb.addShadowQuad(hx, hz, 8.2f, 6.2f)
        // Heavy vaulted cut-stone cellar ground floor
        mb.addBoxW(MatId.STONE_LIGHT, hWx, hy - 0.18f, hWz, 14.4f, 0.92f, 10.4f, 0.64f, 0.61f, 0.55f)
        mb.addBoxW(MatId.STONE_LIGHT, hWx, hy + 0.72f, hWz, 14.0f, 3.45f, 10.0f, 0.86f, 0.82f, 0.73f)
        // Twin heavy arched oak wine-cellar doors facing the central courtyard (+Z)
        for (dxOff in floatArrayOf(-3.2f, 3.2f)) {
            mb.addBoxW(MatId.TIMBER_DARK, hWx + dxOff, hy + 0.72f, hWz + 5.02f, 2.55f, 2.75f, 0.26f, 0.34f, 0.22f, 0.14f)
            mb.addBoxW(MatId.STONE_LIGHT, hWx + dxOff, hy + 3.42f, hWz + 5.06f, 2.95f, 0.36f, 0.34f, 0.70f, 0.66f, 0.58f)
        }
        // Central burgundy Guild Crest Medallion above cellar doors
        mb.addEllipsoidW(MatId.CANVAS_COLOR, hWx, hy + 3.55f, hWz + 5.12f, 0.72f, 0.72f, 0.18f, 4, 8, 0.66f, 0.14f, 0.24f)

        // 2nd Floor warm cream & ochre tasting hall with classic half-timber beams & glowing amber windows
        mb.addBoxW(MatId.WALL_CREAM, hWx, hy + 4.16f, hWz, 14.4f, 3.25f, 10.4f, 0.97f, 0.92f, 0.80f)
        for (tx in floatArrayOf(-7.1f, -3.55f, 0f, 3.55f, 7.1f)) {
            mb.addBoxW(MatId.TIMBER_DARK, hWx + tx, hy + 4.16f, hWz + 5.22f, 0.24f, 3.25f, 0.16f, 0.36f, 0.24f, 0.14f)
            mb.addBoxW(MatId.TIMBER_DARK, hWx + tx, hy + 4.16f, hWz - 5.22f, 0.24f, 3.25f, 0.16f, 0.36f, 0.24f, 0.14f)
        }
        for (wxOff in floatArrayOf(-5.2f, -1.8f, 1.8f, 5.2f)) {
            mb.addBoxW(MatId.CANVAS_COLOR, hWx + wxOff, hy + 5.05f, hWz + 5.24f, 1.28f, 1.48f, 0.12f, 0.98f, 0.86f, 0.54f)
            mb.addBoxW(MatId.CANVAS_COLOR, hWx + wxOff, hy + 5.05f, hWz - 5.24f, 1.28f, 1.48f, 0.12f, 0.98f, 0.86f, 0.54f)
        }
        // Rich terracotta gable roof + verdigris copper bell cupola + warm red-brick distillation chimney
        mb.addGableRoofW(
            roofMat = MatId.ROOF_TERRACOTTA,
            gableMat = MatId.WALL_CREAM,
            cx = hWx, y0 = hy + 7.40f, cz = hWz,
            w = 15.2f, d = 11.4f, ridgeH = 4.10f,
            ridgeAlongX = true,
            sr = 0.84f, sg = 0.38f, sb = 0.24f,
            gr = 0.96f, gg = 0.91f, gb = 0.80f
        )
        // Central Verdigris Copper Lantern Cupola & Golden Vane
        mb.addCylinderW(MatId.WALL_CREAM, hWx, hy + 10.6f, hWz, 1.15f, 1.08f, 1.65f, 8, 0.95f, 0.90f, 0.80f)
        mb.addCylinderW(MatId.ROOF_COPPER, hWx, hy + 12.2f, hWz, 1.32f, 0.08f, 2.15f, 8, 0.26f, 0.58f, 0.48f, capTop = false)
        mb.addCylinderW(MatId.CANVAS_COLOR, hWx, hy + 14.3f, hWz, 0.06f, 0.04f, 0.95f, 6, 0.95f, 0.80f, 0.34f)
        // Tall Red-Brick Winery Heating & Distillation Chimney on the NW corner
        mb.addBoxW(MatId.CHIMNEY_BRICK, hWx - 5.4f, hy + 6.8f, hWz - 3.6f, 1.55f, 6.2f, 1.55f, 0.76f, 0.36f, 0.26f)
        mb.addBoxW(MatId.STONE_LIGHT, hWx - 5.4f, hy + 12.95f, hWz - 3.6f, 1.85f, 0.34f, 1.85f, 0.86f, 0.82f, 0.74f)

        // 3. NE OPEN-AIR TIMBER GRAPE PRESS PAVILION & 3 GIANT FERMENTATION VATS (lx: 4..18, lz: -14..-2)
        val px = 11.2f; val pz = -8.2f
        val pWx = ox + px; val pWz = oz + pz
        val py = renderedTerrainY(pWx, pWz)
        mb.addShadowQuad(px, pz, 7.6f, 5.6f)
        // Timber pavilion columns & sunlit terracotta canopy roof
        for (cxOff in floatArrayOf(-6.4f, 0f, 6.4f)) {
            for (czOff in floatArrayOf(-4.4f, 4.4f)) {
                val colY = renderedTerrainY(pWx + cxOff, pWz + czOff)
                mb.addBoxW(MatId.STONE_LIGHT, pWx + cxOff, colY - 0.06f, pWz + czOff, 0.62f, 0.65f, 0.62f, 0.66f, 0.62f, 0.56f)
                mb.addBoxW(MatId.TIMBER_DARK, pWx + cxOff, colY + 0.58f, pWz + czOff, 0.32f, 4.15f, 0.32f, 0.42f, 0.28f, 0.18f)
            }
        }
        mb.addGableRoofW(
            roofMat = MatId.ROOF_TERRACOTTA,
            gableMat = MatId.TIMBER_BARN,
            cx = pWx, y0 = py + 4.65f, cz = pWz,
            w = 14.2f, d = 10.2f, ridgeH = 2.65f,
            ridgeAlongX = true,
            sr = 0.86f, sg = 0.42f, sb = 0.26f,
            gr = 0.56f, gg = 0.40f, gb = 0.24f
        )

        // MASSIVE TRADITIONAL SCREW-BEAM WINE PRESS inside the west half of the pavilion (lx = 7.4, lz = -8.2)
        val prWx = ox + 7.4f; val prWz = oz - 8.2f
        val prY = renderedTerrainY(prWx, prWz)
        // Wide stone must-collecting trough with gleaming ruby-burgundy grape juice!
        mb.addBoxW(MatId.STONE_LIGHT, prWx, prY - 0.04f, prWz, 4.2f, 0.72f, 4.2f, 0.80f, 0.76f, 0.70f)
        mb.addBoxW(MatId.CANVAS_COLOR, prWx, prY + 0.64f, prWz, 3.65f, 0.12f, 3.65f, 0.52f, 0.10f, 0.24f)
        // Slatted cylindrical oak grape-press cage overflowing with crushed purple grapes
        mb.addCylinderW(MatId.TIMBER_BARN, prWx, prY + 0.72f, prWz, 1.22f, 1.18f, 1.55f, 12, 0.66f, 0.46f, 0.26f)
        mb.addCylinderW(MatId.TIMBER_DARK, prWx, prY + 1.15f, prWz, 1.25f, 1.25f, 0.12f, 12, 0.24f, 0.22f, 0.24f, capTop = false)
        mb.addCylinderW(MatId.TIMBER_DARK, prWx, prY + 1.85f, prWz, 1.23f, 1.23f, 0.12f, 12, 0.24f, 0.22f, 0.24f, capTop = false)
        // Heavy overhead oak press gantry frame + vertical threaded oak screw + horizontal turn-bar lever!
        mb.addBoxW(MatId.TIMBER_DARK, prWx - 1.75f, prY + 0.65f, prWz, 0.36f, 3.65f, 0.36f, 0.40f, 0.26f, 0.16f)
        mb.addBoxW(MatId.TIMBER_DARK, prWx + 1.75f, prY + 0.65f, prWz, 0.36f, 3.65f, 0.36f, 0.40f, 0.26f, 0.16f)
        mb.addBoxW(MatId.TIMBER_DARK, prWx, prY + 3.85f, prWz, 4.15f, 0.46f, 0.52f, 0.44f, 0.30f, 0.18f)
        mb.addCylinderW(MatId.TIMBER_BARN, prWx, prY + 2.25f, prWz, 0.24f, 0.24f, 2.25f, 10, 0.72f, 0.56f, 0.34f)
        mb.addBoxW(MatId.TIMBER_BARN, prWx, prY + 2.65f, prWz, 3.45f, 0.16f, 0.16f, 0.74f, 0.58f, 0.34f)

        // 3 GIANT OPEN-TOP OAK FERMENTATION VATS inside the east half of the pavilion
        mb.addFermentationVat(13.6f, -10.2f, rad = 1.48f, height = 2.65f)
        mb.addFermentationVat(13.6f, -6.2f, rad = 1.48f, height = 2.65f)
        mb.addFermentationVat(16.6f, -8.2f, rad = 1.35f, height = 2.45f)

        // 4. CENTRAL COURTYARD STONE FOUNTAIN (LIVE ANIMATED WATER) & VINTNER'S SIGNPOST
        val fy = renderedTerrainY(ox, oz + 1.5f)
        mb.addShadowQuad(0f, 1.5f, 2.45f, 2.45f)
        mb.addCylinderW(MatId.STONE_LIGHT, ox, fy - 0.06f, oz + 1.5f, 2.15f, 2.08f, 0.74f, 10, 0.86f, 0.83f, 0.76f)
        mb.addWaterDisk(0f, 1.5f, radius = 1.82f, yOff = 0.62f, depth = 0.45f, segs = 10)
        mb.addCylinderW(MatId.STONE_LIGHT, ox, fy + 0.55f, oz + 1.5f, 0.42f, 0.28f, 1.45f, 8, 0.88f, 0.85f, 0.78f)
        mb.addCylinderW(MatId.STONE_LIGHT, ox, fy + 1.85f, oz + 1.5f, 0.88f, 0.74f, 0.26f, 8, 0.90f, 0.87f, 0.80f)
        mb.addEllipsoidW(MatId.CANVAS_COLOR, ox, fy + 2.28f, oz + 1.5f, 0.26f, 0.34f, 0.26f, 4, 7, 0.66f, 0.14f, 0.26f)

        // 5. SOUTH SHADED OAK-BARREL AGING ARCADE ("오크통 숙성고", 14 Sculpted Oak Wine Barrels!)
        val agx = -6.8f; val agz = 11.4f
        val agWx = ox + agx; val agWz = oz + agz
        val agy = renderedTerrainY(agWx, agWz)
        mb.addShadowQuad(agx, agz, 10.6f, 3.6f)
        // Rear stone cellar wall & front timber arcade posts
        mb.addBoxW(MatId.STONE_LIGHT, agWx, agy - 0.10f, agWz + 2.65f, 19.6f, 3.65f, 0.52f, 0.82f, 0.78f, 0.70f)
        for (pxOff in floatArrayOf(-9.4f, -4.7f, 0f, 4.7f, 9.4f)) {
            val colY = renderedTerrainY(agWx + pxOff, agWz - 2.65f)
            mb.addBoxW(MatId.TIMBER_DARK, agWx + pxOff, colY - 0.06f, agWz - 2.65f, 0.32f, 3.72f, 0.32f, 0.42f, 0.28f, 0.18f)
        }
        // Sloped terracotta lean-to roof protecting the aging oak barrels from direct midday sun
        mb.addGableRoofW(
            roofMat = MatId.ROOF_TERRACOTTA,
            gableMat = MatId.STONE_LIGHT,
            cx = agWx, y0 = agy + 3.62f, cz = agWz,
            w = 20.6f, d = 6.6f, ridgeH = 2.05f,
            ridgeAlongX = true,
            sr = 0.84f, sg = 0.40f, sb = 0.26f,
            gr = 0.84f, gg = 0.80f, gb = 0.72f
        )
        // Heavy oak cradle timber rails + 14 sculpted horizontal oak wine barrels stacked 2-tier high!
        mb.addBoxW(MatId.TIMBER_DARK, agWx, agy + 0.08f, agWz + 0.35f, 18.4f, 0.22f, 1.15f, 0.40f, 0.28f, 0.18f)
        for (bi in 0 until 9) {
            val bxW = agWx - 8.0f + bi * 2.0f
            val byW = renderedTerrainY(bxW, agWz + 0.35f)
            mb.addWineBarrelW(bxW, byW + 0.28f, agWz + 0.35f, rad = 0.56f, len = 1.55f, alongX = false)
        }
        for (bi in 0 until 5) {
            val bxW = agWx - 6.0f + bi * 3.0f
            val byW = renderedTerrainY(bxW, agWz + 0.35f)
            mb.addWineBarrelW(bxW, byW + 1.38f, agWz + 0.35f, rad = 0.52f, len = 1.48f, alongX = false)
        }

        // 6. SE WINE BOTTLING BENCH (GREEN GLASS BOTTLES & CRATES) + WINE CASK DELIVERY WAGON
        val botLx = 12.6f; val botLz = 10.6f
        val botWx = ox + botLx; val botWz = oz + botLz
        val botY = renderedTerrainY(botWx, botWz)
        mb.addShadowQuad(botLx, botLz, 3.2f, 2.2f)
        mb.addBoxW(MatId.TIMBER_BARN, botWx, botY + 0.82f, botWz, 4.6f, 0.16f, 1.55f, 0.68f, 0.50f, 0.30f)
        for (lxOff in floatArrayOf(-2.0f, 2.0f)) {
            for (lzOff in floatArrayOf(-0.58f, 0.58f)) {
                mb.addBoxW(MatId.TIMBER_DARK, botWx + lxOff, botY, botWz + lzOff, 0.14f, 0.84f, 0.14f, 0.44f, 0.30f, 0.18f)
            }
        }
        // Wooden wine-bottle crates filled with glistening dark emerald wine bottles!
        for (ci in -1..1) {
            val cxW = botWx + ci * 1.38f
            mb.addBoxW(MatId.TIMBER_BARN, cxW, botY + 0.98f, botWz, 1.08f, 0.46f, 0.88f, 0.72f, 0.54f, 0.32f)
            for (bx in floatArrayOf(-0.26f, 0f, 0.26f)) {
                for (bz in floatArrayOf(-0.18f, 0.18f)) {
                    mb.addCylinderW(MatId.ROOF_COPPER, cxW + bx, botY + 1.36f, botWz + bz, 0.07f, 0.04f, 0.36f, 6, 0.14f, 0.42f, 0.22f)
                }
            }
        }

        // 2-Wheeled Wine Cask Delivery Wagon parked near East Dispatch Gate loaded with 3 aged oak wine barrels!
        val wLx = 11.4f; val wLz = 3.2f
        val wWx = ox + wLx; val wWz = oz + wLz
        val wY = renderedTerrainY(wWx, wWz)
        mb.addShadowQuad(wLx, wLz, 2.1f, 1.5f)
        mb.addBoxW(MatId.TIMBER_DARK, wWx, wY + 0.64f, wWz, 3.0f, 0.42f, 1.65f, 0.50f, 0.34f, 0.20f)
        mb.addBoxW(MatId.TIMBER_BARN, wWx + 2.05f, wY + 0.74f, wWz - 0.52f, 1.45f, 0.12f, 0.12f, 0.58f, 0.42f, 0.24f)
        mb.addBoxW(MatId.TIMBER_BARN, wWx + 2.05f, wY + 0.74f, wWz + 0.52f, 1.45f, 0.12f, 0.12f, 0.58f, 0.42f, 0.24f)
        for (sz in floatArrayOf(-0.92f, 0.92f)) {
            mb.addCylinderW(MatId.TIMBER_DARK, wWx, wY + 0.58f, wWz + sz, 0.60f, 0.60f, 0.14f, 10, 0.36f, 0.24f, 0.16f)
        }
        mb.addWineBarrelW(wWx - 0.78f, wY + 1.04f, wWz, rad = 0.44f, len = 1.28f, alongX = false)
        mb.addWineBarrelW(wWx + 0.18f, wY + 1.04f, wWz, rad = 0.44f, len = 1.28f, alongX = false)
        mb.addWineBarrelW(wWx - 0.30f, wY + 1.82f, wWz, rad = 0.40f, len = 1.22f, alongX = false)

        val (chunks, shadows, water) = mb.build()
        return WorldWineryData(chunks, shadows, water)
    }

    fun buildWineryWorkerUnitMesh(): WineryWorkerUnitMesh {
        val body = WorldTextileCommon.WorkerVertBuf()
        val coat = WorldTextileCommon.WorkerVertBuf()
        val prop = WorldTextileCommon.WorkerVertBuf(defaultBone = 4)

        // Heavy cellar boots & dark trousers
        body.addBox(-0.11f, 0.00f, 0.0f, 0.13f, 0.24f, 0.20f, 0.28f, 0.20f, 0.14f)
        body.addBox(0.11f, 0.00f, 0.0f, 0.13f, 0.24f, 0.20f, 0.28f, 0.20f, 0.14f)
        body.addBox(-0.11f, 0.24f, 0.0f, 0.14f, 0.54f, 0.16f, 0.34f, 0.30f, 0.28f)
        body.addBox(0.11f, 0.24f, 0.0f, 0.14f, 0.54f, 0.16f, 0.34f, 0.30f, 0.28f)
        // Head & vintner's cloth cap
        body.addBox(0.0f, 1.36f, 0.0f, 0.11f, 0.09f, 0.11f, 0.93f, 0.75f, 0.61f)
        body.addBox(0.0f, 1.44f, 0.0f, 0.23f, 0.25f, 0.23f, 0.95f, 0.77f, 0.63f)
        body.addBox(0.0f, 1.66f, 0.0f, 0.30f, 0.11f, 0.30f, 0.48f, 0.14f, 0.22f)
        body.addBox(-0.22f, 0.88f, 0.14f, 0.10f, 0.10f, 0.26f, 0.93f, 0.75f, 0.61f)
        body.addBox(0.22f, 0.88f, 0.14f, 0.10f, 0.10f, 0.26f, 0.93f, 0.75f, 0.61f)

        // Dynamically tinted vintner tunic & apron
        coat.addBox(0.0f, 0.76f, 0.0f, 0.40f, 0.60f, 0.26f, 1.0f, 1.0f, 1.0f)
        coat.addBox(-0.25f, 0.94f, 0.02f, 0.12f, 0.38f, 0.14f, 0.94f, 0.94f, 0.94f)
        coat.addBox(0.25f, 0.94f, 0.02f, 0.12f, 0.38f, 0.14f, 0.94f, 0.94f, 0.94f)

        // Small oak wine keg / wooden bottle crate carried in front
        prop.addBox(0.0f, 0.84f, 0.34f, 0.34f, 0.28f, 0.28f, 0.64f, 0.42f, 0.22f)
        prop.addBox(0.0f, 0.96f, 0.34f, 0.36f, 0.05f, 0.30f, 0.24f, 0.22f, 0.24f)

        return WineryWorkerUnitMesh(body.toArray(), coat.toArray(), prop.toArray())
    }

    fun buildWineryWorkerActors(): List<WineryWorkerActor> = listOf(
        // 3 Press & Fermentation Operators inside the NE Press Pavilion
        WineryWorkerActor(WineryWorkerRole.PRESS_OPERATOR, 7.4f, -5.2f, PI.toFloat(), 0.64f, 0.18f, 0.26f, 0.2f, 0),
        WineryWorkerActor(WineryWorkerRole.PRESS_OPERATOR, 11.4f, -7.8f, 1.4f, 0.86f, 0.82f, 0.72f, 1.5f, 0),
        WineryWorkerActor(WineryWorkerRole.PRESS_OPERATOR, 14.2f, -3.8f, PI.toFloat(), 0.56f, 0.24f, 0.30f, 2.9f, 0),
        // 3 Master Vintners inspecting the Barrel Aging Arcade, Cellar Doors & Bottling Bench
        WineryWorkerActor(WineryWorkerRole.MASTER_VINTNER, -11.4f, -1.6f, PI.toFloat(), 0.52f, 0.14f, 0.22f, 0.7f, 0),
        WineryWorkerActor(WineryWorkerRole.MASTER_VINTNER, -6.8f, 7.2f, 0.0f, 0.72f, 0.58f, 0.38f, 2.0f, 0),
        WineryWorkerActor(WineryWorkerRole.MASTER_VINTNER, 12.6f, 8.6f, 0.0f, 0.42f, 0.54f, 0.44f, 3.4f, 0),
        // 2 Barrel Porters rolling & carrying wine kegs across the flagstone courtyard
        WineryWorkerActor(WineryWorkerRole.BARREL_PORTER, 0f, 0f, 0f, 0.74f, 0.38f, 0.24f, 0.0f, 0),
        WineryWorkerActor(WineryWorkerRole.BARREL_PORTER, 0f, 0f, 0f, 0.58f, 0.22f, 0.32f, 2.6f, 1)
    )
}
