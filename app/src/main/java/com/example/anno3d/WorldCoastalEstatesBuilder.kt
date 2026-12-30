package com.example.anno3d

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class WorldSaltPanData(
    val matChunks: List<WorldMatChunk>,
    val shadowVerts: FloatArray,
    val waterVerts: FloatArray
)

data class WorldSugarcaneFarmData(
    val matChunks: List<WorldMatChunk>,
    val shadowVerts: FloatArray,
    val waterVerts: FloatArray
)

data class CoastalWorkerUnitMesh(
    val bodyVerts: FloatArray,
    val coatVerts: FloatArray,
    val propVerts: FloatArray
)

enum class SaltWorkerRole { SALT_RAKER, BRINE_TENDER, SALT_PORTER }
enum class CaneWorkerRole { CANE_CUTTER, MILL_OPERATOR, CANE_PORTER }

data class SaltWorkerActor(
    val role: SaltWorkerRole,
    val homeLx: Float,
    val homeLz: Float,
    val faceYaw: Float,
    val shirtR: Float,
    val shirtG: Float,
    val shirtB: Float,
    val phaseOffset: Float,
    val loopIndex: Int
)

data class CaneWorkerActor(
    val role: CaneWorkerRole,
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
 * Builds the 2 sunlit SE coastal agricultural & maritime-production estates on Aurelia's seashore:
 *
 * 1. **아노 염전 (Coastal Salt Pan)** at `WorldGeography.saltPanSite`:
 *    - 3x3 stepped seawater evaporation & crystallization basins with live animated seawater & brine
 *    - 6 glistening snow-white pyramidal sea-salt harvest mounds on draining decks
 *    - Wooden seawater windpump tower with 4 angled canvas sails & wooden brine intake flume
 *    - Timber-and-stone Salt Warehouse with terracotta gable roof, loading porch, salt sacks & cart
 *    - Coastal wooden brine-intake jetty reaching toward the sea + 8 animated salt harvesters
 *
 * 2. **아노 사탕수수 재배지 (Coastal Sugarcane Plantation)** at `WorldGeography.sugarcaneSite`:
 *    - 4 lush dense 3D tall jointed sugarcane field plots with arching green foliage crowns
 *    - 3 live animated freshwater irrigation channels & coastal stone cistern
 *    - 2-story Sugarcane Crushing Mill & Molasses Boiling House with tall brick furnace chimney
 *    - Outdoor twin-roller cane crusher, 3 copper boiling kettles over glowing hearths, oak barrels & cane wagon
 *    - 8 animated sugarcane cutters, mill operators & cane porters
 */
object WorldCoastalEstatesBuilder {

    private const val TWO_PI = (PI * 2.0).toFloat()

    private fun groundY(px: Float, pz: Float): Float = WorldGeography.renderedTerrainY(px, pz)

    // =========================================================================
    // 1. COASTAL SALT PAN ("아노 염전")
    // =========================================================================
    fun buildSaltPan(): WorldSaltPanData {
        val site = WorldGeography.saltPanSite
        val ox = site.centerX
        val oz = site.centerZ
        val mb = WorldTextileCommon.TextileMeshBuilder(ox, oz)

        // 1. Sunlit sandy coastal clay terrace & perimeter timber embankments
        mb.addTerrainCourtyard(
            mat = MatId.DIRT_ROAD,
            halfW = 23.0f, halfD = 18.5f,
            cols = 10, rows = 8,
            sr = 0.88f, sg = 0.82f, sb = 0.68f,
            yBias = 0.06f,
            custom = CustomWorldMat.STABLE_SAND
        )

        // Low coastal wooden retaining bund along perimeter with open inland & shore access
        mb.addCompoundPerimeter(
            wallMat = MatId.TIMBER_BARN,
            postMat = MatId.STONE_LIGHT,
            halfW = 22.8f, halfD = 18.3f,
            wallH = 0.78f,
            gateNorth = true, gateSouth = true, gateEast = true, gateWest = true,
            wr = 0.66f, wg = 0.56f, wb = 0.42f,
            pr = 0.78f, pg = 0.76f, pb = 0.70f
        )

        // 2. 3x3 STEPPED SEAWATER EVAPORATION & CRYSTALLIZATION PONDS (9 basins!)
        // Left-to-right (x = -17.5..+7.5, z = -12.5..+12.5):
        // Col 0 (East/Seaward intake): deep turquoise seawater (depth 0.74)
        // Col 1 (Middle concentration): bright aqua-mineral brine (depth 0.36)
        // Col 2 (West crystallization): shallow crystalline brine + white salt beds (depth 0.14)
        val pondCentersX = floatArrayOf(4.2f, -4.4f, -13.0f)
        val pondCentersZ = floatArrayOf(-8.2f, 0.0f, 8.2f)
        val pondW = 7.4f
        val pondD = 7.0f

        for (col in 0 until 3) {
            val px = pondCentersX[col]
            for (row in 0 until 3) {
                val pz = pondCentersZ[row]
                val wx = ox + px
                val wz = oz + pz
                val baseY = groundY(wx, wz)

                // Crisp raised timber-and-clay pond bund walls forming the salt-pan grid
                val wallH = 0.58f
                val bundR = if (col == 2) 0.84f else 0.72f
                val bundG = if (col == 2) 0.81f else 0.64f
                val bundB = if (col == 2) 0.75f else 0.50f
                // North & South bunds
                mb.addBoxW(MatId.TIMBER_BARN, wx, baseY - 0.12f, wz - pondD * 0.5f, pondW + 0.56f, wallH, 0.52f, bundR, bundG, bundB)
                mb.addBoxW(MatId.TIMBER_BARN, wx, baseY - 0.12f, wz + pondD * 0.5f, pondW + 0.56f, wallH, 0.52f, bundR, bundG, bundB)
                // East & West bunds
                mb.addBoxW(MatId.TIMBER_BARN, wx - pondW * 0.5f, baseY - 0.12f, wz, 0.52f, wallH, pondD, bundR, bundG, bundB)
                mb.addBoxW(MatId.TIMBER_BARN, wx + pondW * 0.5f, baseY - 0.12f, wz, 0.52f, wallH, pondD, bundR, bundG, bundB)

                // Pond bed slab (dark slate-tile evaporation floor in col 0/1, crystalline white salt crust in col 2!)
                if (col == 2) {
                    mb.addBoxW(MatId.CANVAS_COLOR, wx, baseY + 0.04f, wz, pondW - 0.45f, 0.18f, pondD - 0.45f, 0.96f, 0.98f, 1.00f)
                    // Raked white sea-salt ridges inside the crystallization pond
                    for (ri in -1..1) {
                        val rx = wx + ri * 1.85f
                        mb.addBoxW(MatId.CANVAS_COLOR, rx, baseY + 0.22f, wz, 0.56f, 0.24f, pondD - 1.6f, 0.99f, 0.99f, 1.00f)
                    }
                } else if (col == 1) {
                    mb.addBoxW(MatId.STONE_LIGHT, wx, baseY + 0.02f, wz, pondW - 0.45f, 0.14f, pondD - 0.45f, 0.62f, 0.66f, 0.68f)
                    // Frosty salt crust edging around the concentrating brine pond
                    mb.addBoxW(MatId.CANVAS_COLOR, wx, baseY + 0.36f, wz - pondD * 0.5f + 0.38f, pondW - 0.9f, 0.09f, 0.26f, 0.96f, 0.98f, 1.00f)
                    mb.addBoxW(MatId.CANVAS_COLOR, wx, baseY + 0.36f, wz + pondD * 0.5f - 0.38f, pondW - 0.9f, 0.09f, 0.26f, 0.96f, 0.98f, 1.00f)
                } else {
                    mb.addBoxW(MatId.ROOF_SLATE, wx, baseY + 0.02f, wz, pondW - 0.45f, 0.12f, pondD - 0.45f, 0.34f, 0.40f, 0.46f)
                }

                // Live animated 5-float seawater/brine surface inside every pond
                val depth = when (col) {
                    0 -> 0.74f
                    1 -> 0.36f
                    else -> 0.14f
                }
                val yWater = if (col == 2) 0.29f else 0.39f
                mb.addWaterQuad(
                    px - pondW * 0.5f + 0.26f, pz - pondD * 0.5f + 0.26f,
                    px + pondW * 0.5f - 0.26f, pz + pondD * 0.5f - 0.26f,
                    yOff = yWater, depth = depth, flow = 0.06f
                )

                // Wooden sluice gate connecting adjacent evaporation stages
                if (col < 2) {
                    val gx = wx - pondW * 0.5f - 0.42f
                    val gy = groundY(gx, wz)
                    mb.addBoxW(MatId.TIMBER_DARK, gx, gy + 0.12f, wz, 1.15f, 0.24f, 0.78f, 0.48f, 0.34f, 0.20f)
                    mb.addBoxW(MatId.TIMBER_DARK, gx, gy + 0.36f, wz - 0.36f, 0.16f, 0.86f, 0.16f, 0.42f, 0.30f, 0.18f)
                    mb.addBoxW(MatId.TIMBER_DARK, gx, gy + 0.36f, wz + 0.36f, 0.16f, 0.86f, 0.16f, 0.42f, 0.30f, 0.18f)
                    mb.addBoxW(MatId.TIMBER_DARK, gx, gy + 1.08f, wz, 0.20f, 0.16f, 0.92f, 0.42f, 0.30f, 0.18f)
                }
            }
        }

        // 3. 6 GLEAMING SNOW-WHITE PYRAMIDAL SEA-SALT MOUNDS ("천일염 소금 산")
        // Iconic bright white conical/pyramidal salt heaps on raised wooden draining platforms!
        val saltMounds = arrayOf(
            floatArrayOf(-18.8f, -10.8f, 2.05f, 2.35f),
            floatArrayOf(-18.8f, -5.6f, 1.85f, 2.05f),
            floatArrayOf(-18.8f, 0.0f, 2.25f, 2.60f),
            floatArrayOf(-18.8f, 5.6f, 1.90f, 2.15f),
            floatArrayOf(-18.8f, 10.8f, 2.05f, 2.30f),
            floatArrayOf(-8.6f, 14.5f, 2.30f, 2.65f)
        )
        for (m in saltMounds) {
            val mx = ox + m[0]; val mz = oz + m[1]
            val my = groundY(mx, mz)
            val rad = m[2]; val h = m[3]
            mb.addShadowQuad(m[0], m[1], rad * 1.15f, rad * 1.15f)
            // Raised timber draining pallet under salt mound
            mb.addBoxW(MatId.TIMBER_BARN, mx, my - 0.06f, mz, rad * 2.15f, 0.26f, rad * 2.15f, 0.62f, 0.46f, 0.28f)
            // Multi-faceted crystalline snow-white sea-salt pyramid (stacked octagonal cones for crisp sunlit facets!)
            mb.addCylinderW(MatId.CANVAS_COLOR, mx, my + 0.18f, mz, rad * 0.98f, rad * 0.46f, h * 0.56f, 6, 0.97f, 0.99f, 1.00f)
            mb.addCylinderW(MatId.CANVAS_COLOR, mx, my + 0.18f + h * 0.54f, mz, rad * 0.48f, 0.06f, h * 0.48f, 6, 1.00f, 1.00f, 1.00f, capTop = false)
            // Wooden salt shovel leaning against the mound
            mb.addRotBoxW(MatId.TIMBER_DARK, mx + rad * 0.72f, my + 0.20f, mz + 0.25f, 0.10f, 1.65f, 0.10f, 0.35f, 0.52f, 0.36f, 0.22f)
        }

        // 4. WOODEN SEAWATER WINDPUMP TOWER ("해수 양수 풍차") on the SE seaward corner
        run {
            val wLx = 14.5f; val wLz = -9.5f
            val wx = ox + wLx; val wz = oz + wLz
            val wy = groundY(wx, wz)
            mb.addShadowQuad(wLx, wLz, 4.2f, 4.2f)
            // Stone masonry foundation plinth
            mb.addCylinderW(MatId.STONE_LIGHT, wx, wy - 0.20f, wz, 3.15f, 2.75f, 1.65f, 8, 0.78f, 0.76f, 0.70f)
            // Tapered octagonal timber windpump tower
            mb.addCylinderW(MatId.TIMBER_BARN, wx, wy + 1.42f, wz, 2.48f, 1.42f, 6.20f, 8, 0.66f, 0.50f, 0.32f)
            // Conical copper-green cap roof
            mb.addCylinderW(MatId.ROOF_COPPER, wx, wy + 7.55f, wz, 1.72f, 0.12f, 1.85f, 8, 0.30f, 0.62f, 0.52f, capTop = false)
            // Windshaft hub facing seaward (+X)
            val hubY = wy + 6.95f
            val hubX = wx + 1.85f
            mb.addHorizontalCylinderW(MatId.TIMBER_DARK, wx + 1.15f, hubY, wz, 0.32f, 1.95f, alongX = true, segs = 8, sr = 0.40f, sg = 0.28f, sb = 0.18f)
            // 4 Large Canvas-and-Timber Lattice Sails rotated at a breezy 28-degree angle
            val sailAngles = floatArrayOf(0.48f, 0.48f + (PI * 0.5).toFloat(), 0.48f + PI.toFloat(), 0.48f + (PI * 1.5).toFloat())
            for (ang in sailAngles) {
                val dy = cos(ang); val dz = sin(ang)
                // Main wooden spar + cream canvas sail panel
                for (step in 1..4) {
                    val dist = step * 1.05f
                    val sy = hubY + dy * dist
                    val sz = wz + dz * dist
                    mb.addBoxW(MatId.TIMBER_DARK, hubX + 0.08f, sy - 0.10f, sz, 0.16f, 0.20f, 0.20f, 0.46f, 0.32f, 0.20f)
                    mb.addBoxW(MatId.CANVAS_COLOR, hubX + 0.18f, sy - 0.36f, sz + dy * 0.45f, 0.08f, 0.84f, 0.84f, 0.96f, 0.93f, 0.84f)
                }
            }
            // Elevated wooden seawater flume running from windpump to Col 0 intake ponds
            mb.addBoxW(MatId.TIMBER_DARK, wx - 3.6f, wy + 1.25f, wz + 1.1f, 6.8f, 0.34f, 0.76f, 0.50f, 0.36f, 0.22f)
            mb.addWaterQuad(wLx - 6.8f, wLz + 0.85f, wLx - 0.6f, wLz + 1.35f, yOff = 1.56f, depth = 0.58f, flow = 0.42f)
            for (px in floatArrayOf(-1.6f, -3.8f, -6.0f)) {
                mb.addBoxW(MatId.TIMBER_DARK, wx + px, wy - 0.08f, wz + 1.1f, 0.26f, 1.38f, 0.26f, 0.44f, 0.30f, 0.18f)
            }
        }

        // 5. TIMBER SALT STORAGE WAREHOUSE ("소금 창고") on the sunlit East/South apron
        run {
            val hLx = 14.5f; val hLz = 6.2f
            val hx = ox + hLx; val hz = oz + hLz
            val hy = groundY(hx, hz)
            mb.addShadowQuad(hLx, hLz, 6.2f, 5.4f)
            // Elevated dry stone foundation plinth
            mb.addBoxW(MatId.STONE_LIGHT, hx, hy - 0.25f, hz, 10.6f, 0.92f, 8.6f, 0.78f, 0.76f, 0.70f)
            // Whitewashed plaster & maritime timber-framed walls
            mb.addBoxW(MatId.WALL_CREAM, hx, hy + 0.66f, hz, 10.0f, 3.85f, 8.0f, 0.95f, 0.93f, 0.88f)
            // Timber corner & mid posts
            for (px in floatArrayOf(-4.92f, 0f, 4.92f)) {
                for (pz in floatArrayOf(-3.92f, 3.92f)) {
                    mb.addBoxW(MatId.TIMBER_DARK, hx + px, hy + 0.66f, hz + pz, 0.32f, 3.88f, 0.32f, 0.42f, 0.30f, 0.18f)
                }
            }
            // Wide barn loading door facing the salt ponds (-X)
            mb.addBoxW(MatId.TIMBER_BARN, hx - 5.04f, hy + 0.76f, hz, 0.16f, 2.75f, 3.10f, 0.56f, 0.40f, 0.24f)
            // Warm terracotta gable roof
            mb.addGableRoofW(
                roofMat = MatId.ROOF_TERRACOTTA,
                gableMat = MatId.WALL_CREAM,
                cx = hx, y0 = hy + 4.46f, cz = hz,
                w = 11.2f, d = 9.2f, ridgeH = 2.85f,
                ridgeAlongX = true,
                sr = 0.86f, sg = 0.44f, sb = 0.28f
            )
            // Loading porch + stacked snow-white burlap salt sacks & wooden salt barrels!
            mb.addBoxW(MatId.TIMBER_BARN, hx - 6.1f, hy + 0.35f, hz, 2.2f, 0.36f, 7.6f, 0.62f, 0.46f, 0.28f)
            for (si in 0 until 5) {
                val sz = hz - 2.6f + si * 1.25f
                mb.addEllipsoidW(MatId.CANVAS_COLOR, hx - 6.1f, hy + 1.05f, sz, 0.42f, 0.38f, 0.48f, 3, 6, 0.96f, 0.95f, 0.90f)
                if (si % 2 == 0) {
                    mb.addEllipsoidW(MatId.CANVAS_COLOR, hx - 6.0f, hy + 1.62f, sz + 0.25f, 0.36f, 0.32f, 0.42f, 3, 6, 0.99f, 0.98f, 0.95f)
                }
            }
            // Wooden Salt Transport Cart parked south of the warehouse
            val cx = hx - 2.2f; val cz = hz + 6.4f
            val cy = groundY(cx, cz)
            mb.addShadowQuad(hLx - 2.2f, hLz + 6.4f, 1.85f, 1.35f)
            mb.addBoxW(MatId.TIMBER_DARK, cx, cy + 0.58f, cz, 2.55f, 0.68f, 1.42f, 0.52f, 0.36f, 0.22f)
            for (wz in floatArrayOf(-0.82f, 0.82f)) {
                mb.addCylinderW(MatId.TIMBER_DARK, cx, cy + 0.56f, cz + wz, 0.56f, 0.56f, 0.14f, 10, 0.38f, 0.26f, 0.16f)
            }
            // Heaped white sea-salt load inside the cart
            mb.addEllipsoidW(MatId.CANVAS_COLOR, cx, cy + 1.38f, cz, 1.05f, 0.56f, 0.58f, 4, 7, 0.99f, 0.99f, 1.00f)
        }

        // 6. COASTAL TIMBER BRINE-INTAKE JETTY extending out toward the sea
        run {
            val dx = site.toSeaX; val dz = site.toSeaZ
            val yaw = atan2(dx.toDouble(), dz.toDouble()).toFloat()
            val startR = 19.5f
            for (seg in 0 until 6) {
                val dist = startR + seg * 3.4f
                val jx = ox + dx * dist
                val jz = oz + dz * dist
                val jy = groundY(jx, jz).coerceAtLeast(-0.15f)
                val deckY = (groundY(ox + dx * startR, oz + dz * startR) + 0.55f).coerceAtLeast(1.35f)
                // Twin timber pilings anchored down into seabed
                val px = -dz * 1.45f; val pz = dx * 1.45f
                mb.addCylinderW(MatId.TIMBER_DARK, jx + px, jy - 1.2f, jz + pz, 0.22f, 0.20f, (deckY - jy) + 1.85f, 6, 0.42f, 0.30f, 0.18f)
                mb.addCylinderW(MatId.TIMBER_DARK, jx - px, jy - 1.2f, jz - pz, 0.22f, 0.20f, (deckY - jy) + 1.85f, 6, 0.42f, 0.30f, 0.18f)
                // Plank jetty deck segment
                mb.addRotBoxW(MatId.TIMBER_BARN, jx, deckY, jz, 3.25f, 0.24f, 3.55f, yaw, 0.66f, 0.50f, 0.32f)
            }
        }

        val (chunks, shadows, water) = mb.build()
        return WorldSaltPanData(chunks, shadows, water)
    }

    // =========================================================================
    // 2. COASTAL SUGARCANE PLANTATION ("아노 사탕수수 재배지")
    // =========================================================================
    fun buildSugarcaneFarm(): WorldSugarcaneFarmData {
        val site = WorldGeography.sugarcaneSite
        val ox = site.centerX
        val oz = site.centerZ
        val mb = WorldTextileCommon.TextileMeshBuilder(ox, oz)

        // 1. Rich warm coastal loam plantation apron & perimeter stone-and-timber fence
        mb.addTerrainCourtyard(
            mat = MatId.CROP_SOIL,
            halfW = 24.5f, halfD = 19.5f,
            cols = 10, rows = 8,
            sr = 0.72f, sg = 0.62f, sb = 0.46f,
            yBias = 0.06f
        )
        mb.addCompoundPerimeter(
            wallMat = MatId.STONE_LIGHT,
            postMat = MatId.TIMBER_DARK,
            halfW = 24.2f, halfD = 19.2f,
            wallH = 0.92f,
            gateNorth = true, gateSouth = true, gateEast = false, gateWest = true,
            wr = 0.80f, wg = 0.76f, wb = 0.66f,
            pr = 0.56f, pg = 0.42f, pb = 0.26f
        )

        // 2. 4 LUSH DENSE 3D TALL SUGARCANE FIELD PLOTS + 3 LIVE IRRIGATION CHANNELS
        // Placed across the western & southern sunlit plantation terraces
        val plotBounds = arrayOf(
            floatArrayOf(-21.5f, -6.5f, -15.5f, -2.5f),   // NW Sugarcane Field
            floatArrayOf(-21.5f, -6.5f, 1.5f, 14.5f),     // SW Sugarcane Field
            floatArrayOf(-3.5f, 9.5f, 2.5f, 15.0f),       // South-Central Sugarcane Field
            floatArrayOf(11.8f, 21.5f, 2.5f, 15.0f)       // SE Coastal Sugarcane Field
        )

        // 3 Live animated freshwater irrigation channels between the cane plots!
        val irrChannels = arrayOf(
            floatArrayOf(-21.5f, -1.1f, -6.2f, 0.2f),     // E-W channel separating NW & SW plots
            floatArrayOf(-5.6f, -15.2f, -4.3f, 15.2f),    // N-S main irrigation canal
            floatArrayOf(10.0f, 2.5f, 11.2f, 15.2f)       // SE branch irrigation ditch
        )
        for (ch in irrChannels) {
            val cx = ox + (ch[0] + ch[2]) * 0.5f
            val cz = oz + (ch[1] + ch[3]) * 0.5f
            val cw = ch[2] - ch[0]
            val cd = ch[3] - ch[1]
            val cy = groundY(cx, cz)
            // Stone-lined canal curb walls
            mb.addBoxW(MatId.STONE_LIGHT, cx, cy - 0.08f, cz, cw + 0.42f, 0.36f, cd + 0.42f, 0.70f, 0.68f, 0.62f)
            mb.addWaterQuad(ch[0], ch[1], ch[2], ch[3], yOff = 0.32f, depth = 0.48f, flow = 0.35f)
        }

        // Helper: add a sculpted 3D tall jointed sugarcane clump (3 stalks + arching leaf blades + ivory tassel plume)
        fun addSugarcaneClump(lx: Float, lz: Float, seed: Int) {
            val baseX = ox + lx
            val baseZ = oz + lz
            val by = groundY(baseX, baseZ)
            val stalks = 3
            for (k in 0 until stalks) {
                val hHash = ((seed * 73 + k * 41) and 0xFF) / 255f
                val ang = (k.toFloat() / stalks) * TWO_PI + hHash * 1.4f
                val offR = 0.16f + hHash * 0.14f
                val sx = baseX + cos(ang) * offR
                val sz = baseZ + sin(ang) * offR
                val stalkH = 2.35f + hHash * 0.95f
                val leanX = cos(ang + 0.5f) * 0.16f
                val leanZ = sin(ang + 0.5f) * 0.16f
                // Lower yellow-green jointed cane stalk
                mb.addCylinderW(
                    MatId.CANVAS_COLOR, sx, by, sz,
                    0.095f, 0.075f, stalkH * 0.55f, 5,
                    0.60f + hHash * 0.12f, 0.76f, 0.28f
                )
                // Upper vibrant emerald cane stalk
                mb.addCylinderW(
                    MatId.CANVAS_COLOR, sx + leanX * 0.45f, by + stalkH * 0.52f, sz + leanZ * 0.45f,
                    0.075f, 0.045f, stalkH * 0.48f, 5,
                    0.34f, 0.70f + hHash * 0.10f, 0.22f
                )
                // Arching sword-like green sugarcane leaf blades at the crown (4 radiating blades)
                val crownY = by + stalkH * 0.86f
                val crownX = sx + leanX
                val crownZ = sz + leanZ
                for (li in 0 until 4) {
                    val la = ang + li * (PI * 0.5).toFloat() + 0.35f
                    val dx = cos(la); val dz = sin(la)
                    val px = -dz * 0.16f; val pz = dx * 0.16f
                    val reach = 0.78f + hHash * 0.24f
                    val midX = crownX + dx * reach * 0.52f
                    val midZ = crownZ + dz * reach * 0.52f
                    val tipX = crownX + dx * reach
                    val tipZ = crownZ + dz * reach
                    val midY = crownY + 0.34f
                    val tipY = crownY - 0.18f
                    val gVar = 0.64f + ((li + seed) % 3) * 0.07f
                    mb.addQuadW(
                        MatId.TREE_LEAVES,
                        crownX - px, crownY, crownZ - pz,
                        crownX + px, crownY, crownZ + pz,
                        midX + px * 0.75f, midY, midZ + pz * 0.75f,
                        midX - px * 0.75f, midY, midZ - pz * 0.75f,
                        sr = 0.26f, sg = gVar, sb = 0.20f, doubleSided = true
                    )
                    mb.addQuadW(
                        MatId.TREE_LEAVES,
                        midX - px * 0.72f, midY, midZ - pz * 0.72f,
                        midX + px * 0.72f, midY, midZ + pz * 0.72f,
                        tipX, tipY, tipZ,
                        tipX, tipY, tipZ,
                        sr = 0.36f, sg = gVar + 0.06f, sb = 0.22f, doubleSided = true
                    )
                }
                // Feathery golden-ivory cane tassel plume on tallest stalks
                if (k == 0 && (seed % 2 == 0)) {
                    mb.addCylinderW(
                        MatId.CANVAS_COLOR, crownX, by + stalkH * 0.96f, crownZ,
                        0.09f, 0.02f, 0.56f, 5,
                        0.92f, 0.88f, 0.72f, capTop = false
                    )
                }
            }
        }

        // Populate all 4 sugarcane plots with raised dark soil ridges & lush rows of sugarcane clumps
        var seedAcc = 101
        for (p in plotBounds) {
            val x0 = p[0]; val x1 = p[1]; val z0 = p[2]; val z1 = p[3]
            // Soil planting rows along X
            var rz = z0 + 1.15f
            while (rz <= z1 - 0.8f) {
                val rCx = ox + (x0 + x1) * 0.5f
                val rCz = oz + rz
                val ry = groundY(rCx, rCz)
                mb.addBoxW(MatId.CROP_SOIL, rCx, ry - 0.04f, rCz, (x1 - x0) - 0.6f, 0.22f, 0.96f, 0.46f, 0.36f, 0.24f)
                var rx = x0 + 1.1f
                while (rx <= x1 - 0.9f) {
                    val jitterX = (((seedAcc * 29) and 31) / 31f - 0.5f) * 0.38f
                    val jitterZ = (((seedAcc * 53) and 31) / 31f - 0.5f) * 0.28f
                    addSugarcaneClump(rx + jitterX, rz + jitterZ, seedAcc++)
                    rx += 2.25f
                }
                rz += 2.35f
            }
        }

        // 3. 2-STORY SUGARCANE CRUSHING MILL & MOLASSES BOILING HOUSE ("사탕수수 착즙·제당소") on NE terrace
        run {
            val mLx = 7.6f; val mLz = -10.2f
            val mx = ox + mLx; val mz = oz + mLz
            val my = groundY(mx, mz)
            mb.addShadowQuad(mLx, mLz, 7.6f, 6.0f)

            // Raised stone courtyard foundation
            mb.addBoxW(MatId.STONE_LIGHT, mx, my - 0.22f, mz, 13.6f, 0.82f, 9.6f, 0.76f, 0.73f, 0.66f)
            // Ground floor warm colonial ochre-cream stucco + upper timber-framed sugar loft
            mb.addBoxW(MatId.WALL_WARM, mx, my + 0.58f, mz, 12.6f, 3.65f, 8.6f, 0.95f, 0.88f, 0.72f)
            mb.addBoxW(MatId.WALL_CREAM, mx, my + 4.20f, mz, 12.9f, 2.55f, 8.9f, 0.96f, 0.92f, 0.82f)
            // Timber half-timber framing & horizontal floor belt
            mb.addBoxW(MatId.TIMBER_DARK, mx, my + 4.10f, mz, 13.1f, 0.26f, 9.1f, 0.44f, 0.30f, 0.18f)
            for (px in floatArrayOf(-6.3f, -2.1f, 2.1f, 6.3f)) {
                for (pz in floatArrayOf(-4.35f, 4.35f)) {
                    mb.addBoxW(MatId.TIMBER_DARK, mx + px, my + 0.60f, mz + pz, 0.30f, 6.18f, 0.30f, 0.44f, 0.30f, 0.18f)
                }
            }
            // Sunlit terracotta gable roof
            mb.addGableRoofW(
                roofMat = MatId.ROOF_TERRACOTTA,
                gableMat = MatId.WALL_CREAM,
                cx = mx, y0 = my + 6.72f, cz = mz,
                w = 13.9f, d = 10.0f, ridgeH = 3.15f,
                ridgeAlongX = true,
                sr = 0.88f, sg = 0.42f, sb = 0.24f
            )
            // Tall tapered Red-Brick Boiling-House Chimney
            val chX = mx + 4.8f; val chZ = mz - 3.6f
            mb.addBoxW(MatId.CHIMNEY_BRICK, chX, my + 0.58f, chZ, 1.95f, 5.2f, 1.95f, 0.78f, 0.36f, 0.26f)
            mb.addCylinderW(MatId.CHIMNEY_BRICK, chX, my + 5.75f, chZ, 0.96f, 0.64f, 6.40f, 8, 0.80f, 0.38f, 0.28f)
            mb.addCylinderW(MatId.STONE_LIGHT, chX, my + 12.10f, chZ, 0.76f, 0.78f, 0.36f, 8, 0.78f, 0.76f, 0.70f)

            // Covered Crushing Veranda on the South (+Z) front of the Mill House
            val vZ = mz + 5.6f
            mb.addBoxW(MatId.ROOF_TERRACOTTA, mx - 1.5f, my + 3.65f, vZ, 9.8f, 0.24f, 3.2f, 0.84f, 0.42f, 0.24f)
            for (px in floatArrayOf(-6.0f, -1.5f, 3.0f)) {
                mb.addBoxW(MatId.TIMBER_DARK, mx + px, my + 0.58f, vZ + 1.35f, 0.28f, 3.10f, 0.28f, 0.44f, 0.30f, 0.18f)
            }
            // Twin-Roller Vertical Cane Crusher Mill under veranda
            val crX = mx - 3.6f; val crZ = vZ - 0.15f
            mb.addBoxW(MatId.TIMBER_DARK, crX, my + 0.60f, crZ, 2.4f, 0.48f, 1.8f, 0.46f, 0.32f, 0.20f)
            mb.addCylinderW(MatId.STONE_LIGHT, crX - 0.48f, my + 1.08f, crZ, 0.42f, 0.42f, 1.55f, 10, 0.56f, 0.54f, 0.52f)
            mb.addCylinderW(MatId.STONE_LIGHT, crX + 0.48f, my + 1.08f, crZ, 0.42f, 0.42f, 1.55f, 10, 0.56f, 0.54f, 0.52f)
            mb.addBoxW(MatId.TIMBER_DARK, crX, my + 2.62f, crZ, 2.5f, 0.24f, 0.48f, 0.44f, 0.30f, 0.18f)

            // 3 Copper Molasses Boiling Kettles set into a brick furnace hearth
            val hearthX = mx + 1.2f; val hearthZ = vZ - 0.2f
            mb.addBoxW(MatId.CHIMNEY_BRICK, hearthX, my + 0.60f, hearthZ, 4.4f, 0.92f, 1.65f, 0.76f, 0.38f, 0.28f)
            for (ki in -1..1) {
                val kx = hearthX + ki * 1.32f
                mb.addCylinderW(MatId.ROOF_COPPER, kx, my + 1.48f, hearthZ, 0.52f, 0.58f, 0.34f, 10, 0.78f, 0.46f, 0.24f)
                // Golden-amber bubbling cane syrup inside each copper kettle!
                mb.addCylinderW(MatId.CANVAS_COLOR, kx, my + 1.76f, hearthZ, 0.48f, 0.48f, 0.08f, 10, 0.92f, 0.62f, 0.16f)
            }
        }

        // 4. OAK MOLASSES BARRELS, RAW SUGAR CRATES, CUT CANE BUNDLES & HARVEST WAGON
        // Clustered in the sunlit yard east of the mill (lx = 16..21, lz = -13..-3)
        for (bi in 0 until 6) {
            val bx = ox + 17.2f + (bi % 3) * 1.28f
            val bz = oz - 11.4f + (bi / 3) * 1.35f
            val by = groundY(bx, bz)
            mb.addCylinderW(MatId.TIMBER_BARN, bx, by, bz, 0.42f, 0.44f, 1.05f, 8, 0.58f, 0.40f, 0.22f)
            mb.addCylinderW(MatId.TIMBER_DARK, bx, by + 0.25f, bz, 0.45f, 0.45f, 0.08f, 8, 0.24f, 0.24f, 0.26f)
            mb.addCylinderW(MatId.TIMBER_DARK, bx, by + 0.76f, bz, 0.45f, 0.45f, 0.08f, 8, 0.24f, 0.24f, 0.26f)
        }
        // Stacked Raw-Sugar Burlap Sacks & Cut Green Cane Bundles
        for (si in 0 until 3) {
            val sx = ox + 17.6f + si * 1.4f
            val sz = oz - 6.6f
            val sy = groundY(sx, sz)
            mb.addHorizontalCylinderW(MatId.CANVAS_COLOR, sx, sy + 0.34f, sz, 0.34f, 2.15f, alongX = false, segs = 7, sr = 0.48f, sg = 0.74f, sb = 0.26f)
        }
        // Heavy 2-Wheeled Sugarcane Harvest Wagon loaded with freshly cut green cane stalks!
        run {
            val wLx = 1.6f; val wLz = -1.2f
            val wx = ox + wLx; val wz = oz + wLz
            val wy = groundY(wx, wz)
            mb.addShadowQuad(wLx, wLz, 2.0f, 1.4f)
            mb.addBoxW(MatId.TIMBER_DARK, wx, wy + 0.60f, wz, 2.85f, 0.62f, 1.52f, 0.52f, 0.36f, 0.22f)
            for (sz in floatArrayOf(-0.88f, 0.88f)) {
                mb.addCylinderW(MatId.TIMBER_DARK, wx, wy + 0.58f, wz + sz, 0.58f, 0.58f, 0.14f, 10, 0.38f, 0.26f, 0.16f)
            }
            for (ci in -1..1) {
                mb.addHorizontalCylinderW(MatId.CANVAS_COLOR, wx, wy + 1.38f, wz + ci * 0.42f, 0.26f, 2.75f, alongX = true, segs = 7, sr = 0.46f, sg = 0.76f, sb = 0.24f)
            }
        }

        val (chunks, shadows, water) = mb.build()
        return WorldSugarcaneFarmData(chunks, shadows, water)
    }

    // =========================================================================
    // 3. ARTICULATED WORKER MESHES & ACTORS (8 SALT + 8 SUGARCANE WORKERS)
    // =========================================================================
    fun buildSaltWorkerUnitMesh(): CoastalWorkerUnitMesh {
        val body = WorldTextileCommon.WorkerVertBuf()
        val coat = WorldTextileCommon.WorkerVertBuf()
        val prop = WorldTextileCommon.WorkerVertBuf(defaultBone = 4)

        // Sun-tanned legs, dark coastal boots & rolled cotton trousers
        body.addBox(-0.11f, 0.00f, 0.0f, 0.13f, 0.24f, 0.20f, 0.30f, 0.24f, 0.18f)
        body.addBox(0.11f, 0.00f, 0.0f, 0.13f, 0.24f, 0.20f, 0.30f, 0.24f, 0.18f)
        body.addBox(-0.11f, 0.24f, 0.0f, 0.14f, 0.54f, 0.16f, 0.76f, 0.72f, 0.62f)
        body.addBox(0.11f, 0.24f, 0.0f, 0.14f, 0.54f, 0.16f, 0.76f, 0.72f, 0.62f)
        // Neck, head & wide woven coastal straw sunhat
        body.addBox(0.0f, 1.36f, 0.0f, 0.11f, 0.09f, 0.11f, 0.88f, 0.68f, 0.54f)
        body.addBox(0.0f, 1.44f, 0.0f, 0.23f, 0.25f, 0.23f, 0.90f, 0.70f, 0.56f)
        body.addBox(0.0f, 1.65f, 0.0f, 0.54f, 0.05f, 0.54f, 0.92f, 0.80f, 0.48f)
        body.addBox(0.0f, 1.70f, 0.0f, 0.28f, 0.12f, 0.28f, 0.86f, 0.72f, 0.40f)
        body.addBox(-0.22f, 0.88f, 0.15f, 0.10f, 0.10f, 0.28f, 0.88f, 0.68f, 0.54f)
        body.addBox(0.22f, 0.88f, 0.15f, 0.10f, 0.10f, 0.28f, 0.88f, 0.68f, 0.54f)

        // Dynamically tinted coastal linen shirt
        coat.addBox(0.0f, 0.76f, 0.0f, 0.40f, 0.60f, 0.26f, 1.0f, 1.0f, 1.0f)
        coat.addBox(-0.25f, 0.94f, 0.02f, 0.12f, 0.36f, 0.14f, 0.95f, 0.95f, 0.95f)
        coat.addBox(0.25f, 0.94f, 0.02f, 0.12f, 0.36f, 0.14f, 0.95f, 0.95f, 0.95f)

        // Long wooden salt-pan pusher rake + glistening white sea-salt scoop!
        prop.addBox(0.0f, 0.86f, 0.38f, 0.07f, 0.07f, 1.25f, 0.64f, 0.46f, 0.26f)
        prop.addBox(0.0f, 0.76f, 0.98f, 0.68f, 0.22f, 0.08f, 0.58f, 0.42f, 0.24f)
        prop.addBox(0.0f, 0.78f, 1.04f, 0.52f, 0.14f, 0.10f, 0.99f, 0.99f, 1.00f)

        return CoastalWorkerUnitMesh(body.toArray(), coat.toArray(), prop.toArray())
    }

    fun buildSugarcaneWorkerUnitMesh(): CoastalWorkerUnitMesh {
        val body = WorldTextileCommon.WorkerVertBuf()
        val coat = WorldTextileCommon.WorkerVertBuf()
        val prop = WorldTextileCommon.WorkerVertBuf(defaultBone = 4)

        // Boots & plantation work trousers
        body.addBox(-0.11f, 0.00f, 0.0f, 0.13f, 0.24f, 0.20f, 0.32f, 0.22f, 0.14f)
        body.addBox(0.11f, 0.00f, 0.0f, 0.13f, 0.24f, 0.20f, 0.32f, 0.22f, 0.14f)
        body.addBox(-0.11f, 0.24f, 0.0f, 0.14f, 0.54f, 0.16f, 0.46f, 0.42f, 0.32f)
        body.addBox(0.11f, 0.24f, 0.0f, 0.14f, 0.54f, 0.16f, 0.46f, 0.42f, 0.32f)
        // Neck, head & wide-brim tropical plantation hat
        body.addBox(0.0f, 1.36f, 0.0f, 0.11f, 0.09f, 0.11f, 0.86f, 0.66f, 0.52f)
        body.addBox(0.0f, 1.44f, 0.0f, 0.23f, 0.25f, 0.23f, 0.88f, 0.68f, 0.54f)
        body.addBox(0.0f, 1.65f, 0.0f, 0.56f, 0.05f, 0.56f, 0.86f, 0.74f, 0.44f)
        body.addBox(0.0f, 1.70f, 0.0f, 0.28f, 0.12f, 0.28f, 0.78f, 0.64f, 0.36f)
        body.addBox(-0.22f, 0.88f, 0.15f, 0.10f, 0.10f, 0.26f, 0.86f, 0.66f, 0.52f)
        body.addBox(0.22f, 0.88f, 0.15f, 0.10f, 0.10f, 0.26f, 0.86f, 0.66f, 0.52f)

        // Dynamically tinted tunic
        coat.addBox(0.0f, 0.76f, 0.0f, 0.40f, 0.60f, 0.26f, 1.0f, 1.0f, 1.0f)
        coat.addBox(-0.25f, 0.94f, 0.02f, 0.12f, 0.36f, 0.14f, 0.94f, 0.94f, 0.94f)
        coat.addBox(0.25f, 0.94f, 0.02f, 0.12f, 0.36f, 0.14f, 0.94f, 0.94f, 0.94f)

        // Freshly harvested bundle of bright green sugarcane stalks carried in front!
        prop.addBox(0.0f, 0.90f, 0.32f, 0.62f, 0.16f, 0.22f, 0.48f, 0.78f, 0.26f)
        prop.addBox(0.0f, 0.94f, 0.32f, 0.68f, 0.08f, 0.12f, 0.64f, 0.84f, 0.32f)

        return CoastalWorkerUnitMesh(body.toArray(), coat.toArray(), prop.toArray())
    }

    fun buildSaltWorkerActors(): List<SaltWorkerActor> = listOf(
        // 3 Salt Rakers working the crystallization basins & salt mounds
        SaltWorkerActor(SaltWorkerRole.SALT_RAKER, -16.8f, -8.2f, 1.57f, 0.94f, 0.96f, 0.98f, 0.3f, 0),
        SaltWorkerActor(SaltWorkerRole.SALT_RAKER, -16.8f, 0.0f, 1.57f, 0.52f, 0.74f, 0.88f, 1.5f, 0),
        SaltWorkerActor(SaltWorkerRole.SALT_RAKER, -16.8f, 8.2f, 1.57f, 0.92f, 0.88f, 0.76f, 2.8f, 0),
        // 3 Brine & Windpump Tenders along the evaporation dikes
        SaltWorkerActor(SaltWorkerRole.BRINE_TENDER, -8.6f, -4.0f, -0.6f, 0.38f, 0.64f, 0.78f, 0.9f, 0),
        SaltWorkerActor(SaltWorkerRole.BRINE_TENDER, 0.0f, 4.0f, 0.8f, 0.86f, 0.72f, 0.46f, 2.2f, 0),
        SaltWorkerActor(SaltWorkerRole.BRINE_TENDER, 9.5f, -7.8f, -1.2f, 0.72f, 0.84f, 0.92f, 3.4f, 0),
        // 2 Salt Porters ferrying salt loads from crystallization mounds to the Salt Warehouse
        SaltWorkerActor(SaltWorkerRole.SALT_PORTER, 0f, 0f, 0f, 0.95f, 0.92f, 0.84f, 0.0f, 0),
        SaltWorkerActor(SaltWorkerRole.SALT_PORTER, 0f, 0f, 0f, 0.46f, 0.68f, 0.82f, 2.6f, 1)
    )

    fun buildSugarcaneWorkerActors(): List<CaneWorkerActor> = listOf(
        // 3 Sugarcane Cutters working the sunlit cane rows
        CaneWorkerActor(CaneWorkerRole.CANE_CUTTER, -14.0f, -1.6f, 0.0f, 0.88f, 0.78f, 0.48f, 0.4f, 0),
        CaneWorkerActor(CaneWorkerRole.CANE_CUTTER, -8.0f, 6.2f, -1.5f, 0.42f, 0.68f, 0.42f, 1.7f, 0),
        CaneWorkerActor(CaneWorkerRole.CANE_CUTTER, 4.5f, 1.2f, 0.3f, 0.84f, 0.56f, 0.36f, 2.9f, 0),
        // 3 Crushing Mill & Boiling Kettle Operators at the Mill Veranda
        CaneWorkerActor(CaneWorkerRole.MILL_OPERATOR, 4.0f, -3.2f, PI.toFloat(), 0.94f, 0.90f, 0.80f, 0.8f, 0),
        CaneWorkerActor(CaneWorkerRole.MILL_OPERATOR, 8.8f, -3.2f, PI.toFloat(), 0.76f, 0.46f, 0.32f, 2.1f, 0),
        CaneWorkerActor(CaneWorkerRole.MILL_OPERATOR, 15.2f, -9.2f, 1.2f, 0.54f, 0.66f, 0.44f, 3.5f, 0),
        // 2 Cane Porters carrying freshly cut sugarcane bundles from fields to the crushing mill
        CaneWorkerActor(CaneWorkerRole.CANE_PORTER, 0f, 0f, 0f, 0.92f, 0.82f, 0.52f, 0.0f, 0),
        CaneWorkerActor(CaneWorkerRole.CANE_PORTER, 0f, 0f, 0f, 0.48f, 0.66f, 0.44f, 2.5f, 1)
    )
}
