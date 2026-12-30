package com.example.anno3d

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Photorealistic, Ultra-Detailed Woodland Frontier Scout & Reconnaissance Training Camp
 * ("아노 척후병 훈련소") sited on the dry Northeast Frontier Meadow inside the
 * Aurelia Citadel Wall (`SCOUT_CAMP_X = 332, SCOUT_CAMP_Z = -138`).
 *
 * Completely Distinct Woodland-Reconnaissance Architecture (radically different silhouette from
 * the stone octagonal bastion & curved barrel-vault Engineer Camp and all stone/brick barracks):
 *  - Sharpened-Log Timber Palisade Stockade with 4 corner log bastions & carved bark-roofed
 *    West Ranger Gate and South Patrol Gate
 *  - Elevated Timber-Stilt Ranger Briefing Longhouse raised 1.65m on X-braced peeled pine stilts,
 *    wrap-around covered veranda & entry stairs, steep overhanging woodland thatch/shingle lodge
 *    roof with flared ridgehorns, and cobblestone side hearth chimney
 *  - Towering 14.5m Open-Lattice Hexagonal Timber Signal Watchtower with 3 tiers of criss-cross
 *    X-bracing, cantilevered hexagonal crow's-nest lookout deck, mounted brass spyglass, tall
 *    semaphore signal mast, and open-air cantilevered iron Signal-Fire Brazier (live 3D fire!)
 *  - Bivouac Camp: 3 forest-green conical canvas field tents arcing around a stone-ringed scout
 *    campfire (live 3D flames + sparks!), tripod cooking kettle, and split-log benches
 *  - Agility & Stealth Course: shallow forest tracking stream ford (`addWaterRect`), log balance
 *    beam, timber rope-climbing wall, camouflaged crawl tunnel, staggered jump hurdles, elevated
 *    hexagonal homing-pigeon dovecote, 4 woodland bullseye targets, light 2-wheeled scout cart,
 *    and 8 animated hooded Scouts/Rangers.
 */
data class WorldScoutCampData(
    val matChunks: List<WorldMatChunk>,
    val shadowVerts: FloatArray,
    val waterVerts: FloatArray
)

enum class ScoutCampWorkerRole {
    WATCH_LOOKOUT,
    AGILITY_TRAINEE,
    FRONTIER_SCOUT
}

data class ScoutCampWorkerActor(
    val role: ScoutCampWorkerRole,
    val homeLx: Float,
    val homeLz: Float,
    val faceYaw: Float,
    val phaseOffset: Float,
    val loopIndex: Int,
    val coatR: Float,
    val coatG: Float,
    val coatB: Float
)

data class ScoutCampWorkerUnitMesh(
    val bodyVerts: FloatArray,
    val coatVerts: FloatArray,
    val propVerts: FloatArray
)

object WorldScoutCampBuilder {

    private const val TWO_PI = (PI * 2.0).toFloat()

    // Exact local 1:1 fire coordinates shared with SmelterFireRenderer & chimney smoke!
    const val WATCHTOWER_X = 12.2f
    const val WATCHTOWER_Z = -9.6f
    const val BRAZIER_X = 15.25f
    const val BRAZIER_Z = -9.6f
    const val BRAZIER_Y_OFFSET = 9.22f

    const val CAMPFIRE_X = -10.8f
    const val CAMPFIRE_Z = 7.4f

    const val LONGHOUSE_CHIMNEY_X = -16.45f
    const val LONGHOUSE_CHIMNEY_Z = -9.2f

    fun renderedTerrainY(wx: Float, wz: Float): Float =
        WorldMilitaryBarracksBuilder.renderedTerrainY(wx, wz)

    fun buildScoutCamp(): WorldScoutCampData {
        val b = BrickFactoryMeshBuilder(WorldGeography.SCOUT_CAMP_X, WorldGeography.SCOUT_CAMP_Z)
        buildPalisadeAndWoodlandGround(b)
        buildElevatedRangerLonghouse(b)
        buildSignalWatchtowerAndBrazier(b)
        buildTentsCampfireAndDovecote(b)
        buildAgilityCourseTargetsAndCart(b)
        val (chunks, shadows, water) = b.buildRaw()
        return WorldScoutCampData(chunks, shadows, water)
    }

    // =========================================================================
    // 1. WOODLAND FOREST LOAM, SHARPENED-LOG PALISADE STOCKADE & LOG GATES
    // =========================================================================
    private fun buildPalisadeAndWoodlandGround(b: BrickFactoryMeshBuilder) {
        // Warm packed woodland dirt training ground (distinctly earthy vs stone-paved barracks)
        b.addTerrainPatch(
            MatId.DIRT_ROAD, -19.8f, -15.8f, 19.8f, 15.8f,
            lift = 0.044f, nx = 10, nz = 8, uvScale = 0.24f,
            r = 0.78f, g = 0.70f, b = 0.56f,
            custom = CustomWorldMat.STABLE_SAND
        )
        // Verdant mossy woodland grass strips framing the obstacle course & bivouac edges
        b.addTerrainPatch(
            MatId.PASTURE_GROUND, -18.8f, 2.2f, -3.6f, 14.2f,
            lift = 0.050f, nx = 6, nz = 5, uvScale = 0.26f,
            r = 0.62f, g = 0.76f, b = 0.44f
        )
        b.addTerrainPatch(
            MatId.PASTURE_GROUND, 6.2f, -1.8f, 18.6f, 14.2f,
            lift = 0.050f, nx = 6, nz = 6, uvScale = 0.26f,
            r = 0.58f, g = 0.74f, b = 0.42f
        )

        // Helper for sharpened vertical log palisade runs
        fun palisadeX(x0: Float, x1: Float, z: Float) {
            val step = 0.56f
            val count = maxOf(2, ((x1 - x0) / step).toInt())
            val dx = (x1 - x0) / count
            for (i in 0..count) {
                val px = x0 + i * dx
                val ym = b.gy(px, z)
                val hVar = 2.08f + ((i * 37) % 5) * 0.07f
                val shade = 0.76f + ((i * 19) % 4) * 0.06f
                b.addCylinder(MatId.TIMBER_BARN, px, ym - 0.14f, z, 0.21f, 0.19f, hVar, segs = 6, r = shade, g = shade * 0.88f, b = shade * 0.74f, capTop = false)
                // Conical sharpened stake point!
                b.addCylinder(MatId.TIMBER_DARK, px, ym - 0.14f + hVar, z, 0.19f, 0.015f, 0.46f, segs = 6, r = 0.96f, g = 0.88f, b = 0.72f)
            }
            // Horizontal interior lasher rails
            val ymA = b.gy(x0, z); val ymB = b.gy(x1, z)
            b.addBeam(MatId.TIMBER_DARK, x0, ymA + 0.78f, z, x1, ymB + 0.78f, z, 0.11f, 0.68f, 0.56f, 0.44f)
            b.addBeam(MatId.TIMBER_DARK, x0, ymA + 1.62f, z, x1, ymB + 1.62f, z, 0.11f, 0.68f, 0.56f, 0.44f)
        }

        fun palisadeZ(x: Float, z0: Float, z1: Float) {
            val step = 0.56f
            val count = maxOf(2, ((z1 - z0) / step).toInt())
            val dz = (z1 - z0) / count
            for (i in 0..count) {
                val pz = z0 + i * dz
                val ym = b.gy(x, pz)
                val hVar = 2.08f + ((i * 41) % 5) * 0.07f
                val shade = 0.76f + ((i * 23) % 4) * 0.06f
                b.addCylinder(MatId.TIMBER_BARN, x, ym - 0.14f, pz, 0.21f, 0.19f, hVar, segs = 6, r = shade, g = shade * 0.88f, b = shade * 0.74f, capTop = false)
                b.addCylinder(MatId.TIMBER_DARK, x, ym - 0.14f + hVar, pz, 0.19f, 0.015f, 0.46f, segs = 6, r = 0.96f, g = 0.88f, b = 0.72f)
            }
            val ymA = b.gy(x, z0); val ymB = b.gy(x, z1)
            b.addBeam(MatId.TIMBER_DARK, x, ymA + 0.78f, z0, x, ymB + 0.78f, z1, 0.11f, 0.68f, 0.56f, 0.44f)
            b.addBeam(MatId.TIMBER_DARK, x, ymA + 1.62f, z0, x, ymB + 1.62f, z1, 0.11f, 0.68f, 0.56f, 0.44f)
        }

        // North & East continuous sharpened stockade
        palisadeX(-19.4f, 19.4f, -16.2f)
        palisadeZ(20.2f, -15.6f, 15.6f)
        // South stockade split for South Patrol Gate (x = -3.4..+3.4)
        palisadeX(-19.4f, -3.4f, 16.2f)
        palisadeX(3.4f, 19.4f, 16.2f)
        // West stockade split for West Ranger Gate (z = -3.2..+3.2)
        palisadeZ(-20.2f, -15.6f, -3.2f)
        palisadeZ(-20.2f, 3.2f, 15.6f)

        // 4 Corner Timber-Crib Lookout Bastions
        val corners = arrayOf(
            floatArrayOf(-20.2f, -16.2f), floatArrayOf(20.2f, -16.2f),
            floatArrayOf(-20.2f, 16.2f), floatArrayOf(20.2f, 16.2f)
        )
        for (c in corners) {
            val cy = b.gy(c[0], c[1])
            b.addBox(MatId.TIMBER_BARN, c[0] - 1.15f, cy - 0.16f, c[1] - 1.15f, c[0] + 1.15f, cy + 2.55f, c[1] + 1.15f, 0.80f, 0.68f, 0.54f)
            b.addBox(MatId.TIMBER_DARK, c[0] - 1.32f, cy + 2.52f, c[1] - 1.32f, c[0] + 1.32f, cy + 2.74f, c[1] + 1.32f, 0.66f, 0.54f, 0.42f)
            // Corner timber sentry spikes
            for (sx in floatArrayOf(-1.10f, 1.10f)) {
                for (sz in floatArrayOf(-1.10f, 1.10f)) {
                    b.addCylinder(MatId.TIMBER_DARK, c[0] + sx, cy + 2.72f, c[1] + sz, 0.14f, 0.02f, 0.72f, segs = 6, r = 0.85f, g = 0.76f, b = 0.62f)
                }
            }
            b.addShadowBlob(c[0], c[1], 1.75f, 1.75f, 0.34f)
        }

        // West Ranger Log-Arch Gate (lx = -20.2, lz = 0.0)
        run {
            val gyW = b.gy(-20.2f, 0f)
            for (sz in floatArrayOf(-3.2f, 3.2f)) {
                b.addCylinder(MatId.TIMBER_DARK, -20.2f, gyW - 0.18f, sz, 0.36f, 0.31f, 4.6f, segs = 8, r = 0.72f, g = 0.58f, b = 0.44f)
                b.addBeam(MatId.TIMBER_DARK, -20.2f, gyW + 3.0f, sz, -20.2f, gyW + 4.15f, sz * 0.55f, 0.15f, 0.64f, 0.52f, 0.38f)
            }
            b.addBox(MatId.TIMBER_DARK, -20.75f, gyW + 4.10f, -3.75f, -19.65f, gyW + 4.55f, 3.75f, 0.68f, 0.54f, 0.40f)
            // Steep bark-shingle gate hood roof
            b.addPitchedRoof(
                MatId.ROOF_THATCH, -21.25f, -19.15f, -4.05f, 4.05f,
                yEave = gyW + 4.52f, yRidge = gyW + 5.75f,
                ridgeAlongX = false, overhang = 0.35f,
                r = 0.84f, g = 0.76f, b = 0.58f,
                custom = CustomWorldMat.NONE, includeGables = false
            )
            // Forest-emerald ranger banners flanking West Gate
            for (sz in floatArrayOf(-3.55f, 3.55f)) {
                b.addCylinder(MatId.TIMBER_DARK, -20.6f, gyW + 4.5f, sz, 0.06f, 0.04f, 2.2f, segs = 6, r = 0.55f, g = 0.44f, b = 0.34f)
                b.addQuad(
                    MatId.WALL_CREAM,
                    -20.6f, gyW + 5.35f, sz, -20.6f, gyW + 6.55f, sz,
                    -21.55f, gyW + 6.25f, sz, -21.45f, gyW + 5.65f, sz,
                    0f, 0f, 1f, 1f, 0.14f, 0.52f, 0.24f, doubleSided = true
                )
            }
        }

        // South Patrol Log-Arch Gate (lx = 0.0, lz = +16.2)
        run {
            val gyS = b.gy(0f, 16.2f)
            for (sx in floatArrayOf(-3.4f, 3.4f)) {
                b.addCylinder(MatId.TIMBER_DARK, sx, gyS - 0.18f, 16.2f, 0.35f, 0.30f, 4.45f, segs = 8, r = 0.72f, g = 0.58f, b = 0.44f)
                b.addBeam(MatId.TIMBER_DARK, sx, gyS + 2.95f, 16.2f, sx * 0.55f, gyS + 4.05f, 16.2f, 0.14f, 0.64f, 0.52f, 0.38f)
            }
            b.addBox(MatId.TIMBER_DARK, -3.95f, gyS + 4.0f, 15.65f, 3.95f, gyS + 4.42f, 16.75f, 0.68f, 0.54f, 0.40f)
            b.addPitchedRoof(
                MatId.ROOF_THATCH, -4.20f, 4.20f, 15.20f, 17.20f,
                yEave = gyS + 4.40f, yRidge = gyS + 5.58f,
                ridgeAlongX = true, overhang = 0.32f,
                r = 0.84f, g = 0.76f, b = 0.58f,
                custom = CustomWorldMat.NONE, includeGables = false
            )
            // Forest-emerald pennant banners on South Patrol Gate
            for (sx in floatArrayOf(-3.75f, 3.75f)) {
                b.addCylinder(MatId.TIMBER_DARK, sx, gyS + 4.35f, 16.6f, 0.06f, 0.04f, 2.15f, segs = 6, r = 0.55f, g = 0.44f, b = 0.34f)
                b.addQuad(
                    MatId.WALL_CREAM,
                    sx, gyS + 5.20f, 16.6f, sx, gyS + 6.38f, 16.6f,
                    sx, gyS + 6.10f, 17.52f, sx, gyS + 5.50f, 17.42f,
                    0f, 0f, 1f, 1f, 0.14f, 0.52f, 0.24f, doubleSided = true
                )
            }
        }
    }

    // =========================================================================
    // 2. ELEVATED TIMBER-STILT RANGER BRIEFING LONGHOUSE (NW QUADRANT)
    // =========================================================================
    private fun buildElevatedRangerLonghouse(b: BrickFactoryMeshBuilder) {
        val x0 = -15.6f; val x1 = -2.8f
        val z0 = -12.6f; val z1 = -5.8f
        val cx = (x0 + x1) * 0.5f; val cz = (z0 + z1) * 0.5f
        val y0 = b.gy(cx, cz)
        val deckY = y0 + 1.68f

        b.addShadowBlob(cx, cz + 0.6f, 8.2f, 5.2f, 0.46f)

        // Heavy timber stilts with diagonal X-bracing lifting the whole lodge 1.68m off the ground!
        val stiltXs = floatArrayOf(x0 + 0.35f, -11.4f, -7.0f, x1 - 0.35f)
        val stiltZs = floatArrayOf(z0 + 0.35f, -9.2f, z1 - 0.35f, z1 + 1.65f)
        for (sx in stiltXs) {
            for (sz in stiltZs) {
                val gyS = b.gy(sx, sz)
                // Stone footing pad under each timber stilt
                b.addCylinder(MatId.STONE_LIGHT, sx, gyS - 0.10f, sz, 0.34f, 0.28f, 0.36f, segs = 7, r = 0.78f, g = 0.76f, b = 0.72f)
                b.addCylinder(MatId.TIMBER_DARK, sx, gyS + 0.20f, sz, 0.21f, 0.19f, deckY - gyS - 0.15f, segs = 7, r = 0.66f, g = 0.52f, b = 0.38f)
            }
        }
        // X-brace struts between front stilts
        for (i in 0 until stiltXs.size - 1) {
            val xa = stiltXs[i]; val xb = stiltXs[i + 1]
            val zf = z1 + 1.65f
            val ya = b.gy(xa, zf) + 0.28f; val yb = b.gy(xb, zf) + 0.28f
            b.addBeam(MatId.TIMBER_BARN, xa, ya, zf, xb, deckY - 0.10f, zf, 0.08f, 0.74f, 0.60f, 0.44f)
            b.addBeam(MatId.TIMBER_BARN, xb, yb, zf, xa, deckY - 0.10f, zf, 0.08f, 0.74f, 0.60f, 0.44f)
        }
        // Stacked split firewood & birchbark scout canoe stored dry underneath the stilt longhouse!
        for (i in 0..4) {
            b.addCylinder(MatId.TIMBER_BARN, -13.6f + i * 0.34f, y0 + 0.12f, -6.4f, 0.14f, 0.14f, 1.3f, segs = 6, r = 0.82f, g = 0.68f, b = 0.50f)
        }
        b.addBox(MatId.TIMBER_BARN, -8.8f, y0 + 0.26f, -7.2f, -4.4f, y0 + 0.78f, -6.1f, 0.88f, 0.78f, 0.58f)

        // Elevated Timber Veranda Deck (extends South to z1 + 1.95 and East to x1 + 1.15)
        b.addBox(MatId.TIMBER_BARN, x0 - 0.35f, deckY - 0.22f, z0 - 0.35f, x1 + 1.25f, deckY, z1 + 2.05f, 0.84f, 0.70f, 0.52f, skipBottom = false)
        // Veranda deck posts supporting the deep overhanging lodge eaves
        val deckPosts = arrayOf(
            floatArrayOf(x0 - 0.15f, z1 + 1.85f), floatArrayOf(-11.4f, z1 + 1.85f),
            floatArrayOf(-7.0f, z1 + 1.85f), floatArrayOf(x1 - 0.25f, z1 + 1.85f),
            floatArrayOf(x1 + 1.05f, z1 + 1.85f), floatArrayOf(x1 + 1.05f, z0 + 0.15f)
        )
        for (dp in deckPosts) {
            b.addCylinder(MatId.TIMBER_DARK, dp[0], deckY, dp[1], 0.15f, 0.13f, 3.05f, segs = 7, r = 0.68f, g = 0.54f, b = 0.40f)
        }
        // Veranda railing (split at center entry stairs x = -10.2..-8.2)
        b.addBeam(MatId.TIMBER_DARK, x0 - 0.15f, deckY + 0.92f, z1 + 1.85f, -10.2f, deckY + 0.92f, z1 + 1.85f, 0.08f, 0.74f, 0.60f, 0.44f)
        b.addBeam(MatId.TIMBER_DARK, -8.2f, deckY + 0.92f, z1 + 1.85f, x1 + 1.05f, deckY + 0.92f, z1 + 1.85f, 0.08f, 0.74f, 0.60f, 0.44f)
        b.addBeam(MatId.TIMBER_DARK, x1 + 1.05f, deckY + 0.92f, z1 + 1.85f, x1 + 1.05f, deckY + 0.92f, z0 + 0.15f, 0.08f, 0.74f, 0.60f, 0.44f)

        // Wide Timber Entry Staircase descending from Veranda to Woodland Yard (x = -10.2..-8.2, z = -3.75..-1.85)
        for (step in 0 until 6) {
            val sy = deckY - (step + 1) * (1.68f / 6f)
            val sz = (z1 + 2.05f) + step * 0.34f
            b.addBox(MatId.TIMBER_BARN, -10.15f, sy - 0.14f, sz, -8.25f, sy, sz + 0.36f, 0.84f, 0.70f, 0.52f)
        }
        b.addBeam(MatId.TIMBER_DARK, -10.15f, deckY + 0.88f, z1 + 1.90f, -10.15f, y0 + 0.85f, z1 + 4.05f, 0.08f, 0.66f, 0.52f, 0.38f)
        b.addBeam(MatId.TIMBER_DARK, -8.25f, deckY + 0.88f, z1 + 1.90f, -8.25f, y0 + 0.85f, z1 + 4.05f, 0.08f, 0.66f, 0.52f, 0.38f)

        // Main Timber-and-Plaster Ranger Briefing Hall Body
        val eaveY = deckY + 3.10f
        b.addBox(MatId.WALL_WARM, x0, deckY, z0, x1, eaveY, z1, 0.86f, 0.78f, 0.66f, 0.42f)
        // Horizontal peeled-log wainscoting & corner quoins giving authentic frontier lodge look
        for (ly in floatArrayOf(0.28f, 0.68f, 1.08f)) {
            b.addBox(MatId.TIMBER_BARN, x0 - 0.07f, deckY + ly, z0 - 0.07f, x1 + 0.07f, deckY + ly + 0.24f, z1 + 0.07f, 0.76f, 0.60f, 0.44f)
        }
        // Timber doorway & scouting map board on veranda facade
        b.addBox(MatId.TIMBER_DARK, -9.95f, deckY, z1 - 0.06f, -8.45f, deckY + 2.38f, z1 + 0.14f, 0.58f, 0.44f, 0.32f)
        b.addBox(MatId.WALL_CREAM, -6.5f, deckY + 1.15f, z1 + 0.02f, -4.3f, deckY + 2.45f, z1 + 0.14f, 0.96f, 0.90f, 0.74f) // Pinned reconnaissance parchment map!
        b.addBox(MatId.TIMBER_DARK, -6.62f, deckY + 1.05f, z1 + 0.01f, -4.18f, deckY + 1.17f, z1 + 0.16f, 0.54f, 0.40f, 0.28f)
        b.addBox(MatId.TIMBER_DARK, -6.62f, deckY + 2.43f, z1 + 0.01f, -4.18f, deckY + 2.55f, z1 + 0.16f, 0.54f, 0.40f, 0.28f)
        // Framed woodland lookout windows on South & North facades
        for (wx in floatArrayOf(-13.8f, -11.6f)) {
            b.addBox(MatId.TIMBER_DARK, wx - 0.65f, deckY + 1.25f, z1 - 0.04f, wx + 0.65f, deckY + 2.38f, z1 + 0.12f, 0.48f, 0.38f, 0.28f)
            b.addBox(MatId.WALL_CREAM, wx - 0.52f, deckY + 1.38f, z1 + 0.04f, wx + 0.52f, deckY + 2.24f, z1 + 0.14f, 0.94f, 0.84f, 0.56f)
        }

        // Dramatic Steep Sweeping Overhanging Woodland Roof covering main lodge + veranda!
        val ridgeY = eaveY + 3.85f
        b.addPitchedRoof(
            MatId.ROOF_THATCH, x0 - 0.25f, x1 + 1.15f, z0 - 0.35f, z1 + 2.05f,
            yEave = eaveY - 0.12f, yRidge = ridgeY,
            ridgeAlongX = true, overhang = 0.65f,
            r = 0.82f, g = 0.72f, b = 0.52f,
            custom = CustomWorldMat.NONE,
            gableMat = CustomWorldMat.NONE,
            includeGables = true
        )
        // Flared crossed Nordic/Ranger gable ridgehorn finials at both ends of the ridge!
        val rMidZ = (z0 - 0.35f + z1 + 2.05f) * 0.5f
        for (gx in floatArrayOf(x0 - 0.85f, x1 + 1.75f)) {
            b.addBeam(MatId.TIMBER_DARK, gx, ridgeY - 0.45f, rMidZ - 0.52f, gx, ridgeY + 0.92f, rMidZ + 0.48f, 0.11f, 0.58f, 0.44f, 0.32f)
            b.addBeam(MatId.TIMBER_DARK, gx, ridgeY - 0.45f, rMidZ + 0.52f, gx, ridgeY + 0.92f, rMidZ - 0.48f, 0.11f, 0.58f, 0.44f, 0.32f)
        }
        // Heavy mossy timber ridge cap log
        b.addBeam(MatId.TIMBER_DARK, x0 - 0.95f, ridgeY + 0.08f, rMidZ, x1 + 1.85f, ridgeY + 0.08f, rMidZ, 0.19f, 0.52f, 0.40f, 0.28f)

        // Rugged River-Cobblestone Hearth Chimney rising on West Gable (smoke origin!)
        val chX = LONGHOUSE_CHIMNEY_X; val chZ = LONGHOUSE_CHIMNEY_Z
        val chY0 = b.gy(chX, chZ)
        b.addBox(MatId.STONE_LIGHT, chX - 0.85f, chY0 - 0.18f, chZ - 1.05f, chX + 0.85f, chY0 + 4.10f, chZ + 1.05f, 0.78f, 0.76f, 0.72f, 0.45f, CustomWorldMat.FORTRESS_ASHLAR)
        b.addBox(MatId.STONE_LIGHT, chX - 0.62f, chY0 + 4.08f, chZ - 0.72f, chX + 0.62f, chY0 + 9.25f, chZ + 0.72f, 0.80f, 0.78f, 0.74f, 0.45f, CustomWorldMat.FORTRESS_ASHLAR)
        b.addBox(MatId.TIMBER_DARK, chX - 0.74f, chY0 + 9.20f, chZ - 0.84f, chX + 0.74f, chY0 + 9.48f, chZ + 0.84f, 0.48f, 0.44f, 0.40f)
    }

    // =========================================================================
    // 3. TOWERING 14.5m OPEN-LATTICE HEXAGONAL TIMBER SIGNAL WATCHTOWER (NE)
    // =========================================================================
    private fun buildSignalWatchtowerAndBrazier(b: BrickFactoryMeshBuilder) {
        val tx = WATCHTOWER_X; val tz = WATCHTOWER_Z
        val y0 = b.gy(tx, tz)
        b.addShadowBlob(tx, tz, 4.6f, 4.6f, 0.48f)

        val deckY = y0 + 8.40f
        val midY = y0 + 4.30f
        val rBot = 3.35f
        val rMid = 2.75f
        val rTop = 2.18f
        val sides = 6

        // 6 splayed peeled-timber corner legs + stone foundation piers
        val bx = FloatArray(sides); val bz = FloatArray(sides)
        val mx = FloatArray(sides); val mz = FloatArray(sides)
        val topX = FloatArray(sides); val topZ = FloatArray(sides)
        for (i in 0 until sides) {
            val a = TWO_PI * i / sides + PI.toFloat() / 6f
            val ca = cos(a); val sa = sin(a)
            bx[i] = tx + ca * rBot; bz[i] = tz + sa * rBot
            mx[i] = tx + ca * rMid; mz[i] = tz + sa * rMid
            topX[i] = tx + ca * rTop; topZ[i] = tz + sa * rTop
            val pgy = b.gy(bx[i], bz[i])
            b.addCylinder(MatId.STONE_LIGHT, bx[i], pgy - 0.16f, bz[i], 0.46f, 0.36f, 0.65f, segs = 7, r = 0.78f, g = 0.76f, b = 0.72f)
            b.addBeam(MatId.TIMBER_DARK, bx[i], pgy + 0.42f, bz[i], topX[i], deckY + 0.15f, topZ[i], 0.21f, 0.68f, 0.54f, 0.38f, sides = 6)
        }

        // Horizontal hexagonal tie girders & criss-cross X-brace lattice on lower + upper tiers!
        for (i in 0 until sides) {
            val n = (i + 1) % sides
            val gyA = b.gy(bx[i], bz[i]) + 0.55f
            val gyB = b.gy(bx[n], bz[n]) + 0.55f
            // Mid-tier horizontal girder + X-bracing
            b.addBeam(MatId.TIMBER_BARN, mx[i], midY, mz[i], mx[n], midY, mz[n], 0.13f, 0.78f, 0.64f, 0.46f)
            b.addBeam(MatId.TIMBER_BARN, bx[i], gyA, bz[i], mx[n], midY, mz[n], 0.10f, 0.74f, 0.60f, 0.44f)
            b.addBeam(MatId.TIMBER_BARN, bx[n], gyB, bz[n], mx[i], midY, mz[i], 0.10f, 0.74f, 0.60f, 0.44f)
            // Upper-tier horizontal girder + X-bracing
            b.addBeam(MatId.TIMBER_BARN, topX[i], deckY - 0.15f, topZ[i], topX[n], deckY - 0.15f, topZ[n], 0.14f, 0.78f, 0.64f, 0.46f)
            b.addBeam(MatId.TIMBER_BARN, mx[i], midY, mz[i], topX[n], deckY - 0.15f, topZ[n], 0.10f, 0.74f, 0.60f, 0.44f)
            b.addBeam(MatId.TIMBER_BARN, mx[n], midY, mz[n], topX[i], deckY - 0.15f, topZ[i], 0.10f, 0.74f, 0.60f, 0.44f)
        }

        // Mid-height wooden landing deck & zigzag timber ladders inside the open lattice!
        b.addCylinder(MatId.TIMBER_BARN, tx, midY - 0.14f, tz, rMid * 0.92f, rMid * 0.92f, 0.18f, segs = 6, r = 0.80f, g = 0.66f, b = 0.48f)
        // Lower ladder (ground -> mid deck)
        b.addBeam(MatId.TIMBER_DARK, tx - 0.45f, y0, tz + 1.65f, tx - 0.45f, midY + 0.1f, tz + 0.35f, 0.06f, 0.62f, 0.48f, 0.34f)
        b.addBeam(MatId.TIMBER_DARK, tx + 0.45f, y0, tz + 1.65f, tx + 0.45f, midY + 0.1f, tz + 0.35f, 0.06f, 0.62f, 0.48f, 0.34f)
        for (r in 1..9) {
            val t = r / 10f
            val ry = y0 + (midY - y0) * t
            val rz = tz + 1.65f + (0.35f - 1.65f) * t
            b.addBeam(MatId.TIMBER_BARN, tx - 0.45f, ry, rz, tx + 0.45f, ry, rz, 0.04f, 0.84f, 0.70f, 0.52f)
        }
        // Upper ladder (mid deck -> crow's nest)
        b.addBeam(MatId.TIMBER_DARK, tx - 0.45f, midY, tz - 1.35f, tx - 0.45f, deckY + 0.1f, tz - 0.15f, 0.06f, 0.62f, 0.48f, 0.34f)
        b.addBeam(MatId.TIMBER_DARK, tx + 0.45f, midY, tz - 1.35f, tx + 0.45f, deckY + 0.1f, tz - 0.15f, 0.06f, 0.62f, 0.48f, 0.34f)
        for (r in 1..8) {
            val t = r / 9f
            val ry = midY + (deckY - midY) * t
            val rz = tz - 1.35f + (-0.15f + 1.35f) * t
            b.addBeam(MatId.TIMBER_BARN, tx - 0.45f, ry, rz, tx + 0.45f, ry, rz, 0.04f, 0.84f, 0.70f, 0.52f)
        }

        // Cantilevered Hexagonal Crow's-Nest Lookout Platform (y = 8.40m, r = 2.95m)
        val deckR = 2.95f
        b.addCylinder(MatId.TIMBER_BARN, tx, deckY - 0.22f, tz, deckR, deckR, 0.26f, segs = 6, r = 0.84f, g = 0.70f, b = 0.52f, capBot = true)
        // Angled timber brackets supporting the cantilevered overhang
        for (i in 0 until sides) {
            val a = TWO_PI * i / sides + PI.toFloat() / 6f
            val ca = cos(a); val sa = sin(a)
            b.addBeam(MatId.TIMBER_DARK, tx + ca * (rTop * 0.96f), deckY - 1.45f, tz + sa * (rTop * 0.96f), tx + ca * (deckR - 0.12f), deckY - 0.16f, tz + sa * (deckR - 0.12f), 0.12f, 0.66f, 0.52f, 0.38f)
        }
        // Hexagonal log parapet wall + 6 corner roof posts
        val roofEaveY = deckY + 2.45f
        for (i in 0 until sides) {
            val a0 = TWO_PI * i / sides + PI.toFloat() / 6f
            val a1 = TWO_PI * (i + 1) / sides + PI.toFloat() / 6f
            val p0x = tx + cos(a0) * (deckR - 0.15f); val p0z = tz + sin(a0) * (deckR - 0.15f)
            val p1x = tx + cos(a1) * (deckR - 0.15f); val p1z = tz + sin(a1) * (deckR - 0.15f)
            // Solid planked parapet waist wall
            b.addQuad(MatId.TIMBER_BARN, p0x, deckY, p0z, p1x, deckY, p1z, p1x, deckY + 1.05f, p1z, p0x, deckY + 1.05f, p0z, 0f, 0f, 1.4f, 0.6f, 0.78f, 0.64f, 0.46f, doubleSided = true)
            b.addBeam(MatId.TIMBER_DARK, p0x, deckY + 1.08f, p0z, p1x, deckY + 1.08f, p1z, 0.10f, 0.58f, 0.44f, 0.32f)
            // Corner roof post
            b.addCylinder(MatId.TIMBER_DARK, p0x, deckY, p0z, 0.14f, 0.12f, 2.52f, segs = 6, r = 0.62f, g = 0.48f, b = 0.34f)
        }

        // Steep Conical Shingled Hexagonal Lookout Roof (y = 10.75..13.55m)
        b.addCylinder(MatId.ROOF_BROWN, tx, roofEaveY - 0.10f, tz, deckR + 0.78f, 0.08f, 2.85f, segs = 6, r = 0.78f, g = 0.54f, b = 0.34f)
        // Tall Semaphore Signal Mast rising to y = 15.6m with cross-signal arms & crimson/emerald pennants!
        b.addCylinder(MatId.TIMBER_DARK, tx, roofEaveY + 2.55f, tz, 0.11f, 0.06f, 2.55f, segs = 6, r = 0.54f, g = 0.42f, b = 0.30f)
        b.addBeam(MatId.TIMBER_BARN, tx - 1.45f, roofEaveY + 3.95f, tz, tx + 1.45f, roofEaveY + 4.35f, tz, 0.07f, 0.90f, 0.78f, 0.56f)
        // Fluttering emerald-and-gold scout pennant atop the signal mast
        b.addQuad(
            MatId.WALL_CREAM,
            tx, roofEaveY + 4.45f, tz, tx, roofEaveY + 5.10f, tz,
            tx + 1.65f, roofEaveY + 4.92f, tz + 0.35f, tx + 1.55f, roofEaveY + 4.62f, tz + 0.28f,
            0f, 0f, 1f, 1f, 0.14f, 0.56f, 0.26f, doubleSided = true
        )
        // Secondary crimson alert semaphore flag on west arm
        b.addQuad(
            MatId.WALL_CREAM,
            tx - 1.38f, roofEaveY + 3.35f, tz, tx - 1.38f, roofEaveY + 3.95f, tz,
            tx - 0.72f, roofEaveY + 3.85f, tz, tx - 0.72f, roofEaveY + 3.45f, tz,
            0f, 0f, 1f, 1f, 0.84f, 0.18f, 0.14f, doubleSided = true
        )

        // Mounted Brass Spyglass Telescope on the South Lookout Parapet
        val spyZ = tz + deckR - 0.20f
        b.addCylinder(MatId.TIMBER_DARK, tx, deckY + 1.05f, spyZ, 0.06f, 0.05f, 0.52f, segs = 6, r = 0.45f, g = 0.36f, b = 0.28f)
        b.addBeam(MatId.ROOF_COPPER, tx, deckY + 1.56f, spyZ - 0.35f, tx + 0.22f, deckY + 1.48f, spyZ + 0.65f, 0.09f, 0.92f, 0.74f, 0.34f, sides = 8)

        // CANTILEVERED OPEN-AIR IRON SIGNAL-FIRE BRAZIER OUTRIGGER (East side of Crow's Nest!)
        // Positioned outside the conical roof at (BRAZIER_X = 15.25, BRAZIER_Z = -9.6, y = y0 + 9.22)
        // so live 3D volumetric flames & rising sparks from SmelterFireRenderer burn freely into the sky!
        val bzY = y0 + BRAZIER_Y_OFFSET
        b.addBeam(MatId.TIMBER_DARK, tx + 1.85f, deckY - 0.10f, tz - 0.45f, BRAZIER_X + 0.45f, bzY - 0.65f, tz - 0.45f, 0.14f, 0.58f, 0.46f, 0.34f)
        b.addBeam(MatId.TIMBER_DARK, tx + 1.85f, deckY - 0.10f, tz + 0.45f, BRAZIER_X + 0.45f, bzY - 0.65f, tz + 0.45f, 0.14f, 0.58f, 0.46f, 0.34f)
        b.addBeam(MatId.TIMBER_DARK, tx + 2.05f, deckY - 1.55f, tz, BRAZIER_X + 0.15f, bzY - 0.65f, tz, 0.13f, 0.54f, 0.42f, 0.32f)
        // Stone fireproof hearth pan + black iron signal-fire cage basket
        b.addCylinder(MatId.STONE_LIGHT, BRAZIER_X, bzY - 0.65f, BRAZIER_Z, 0.78f, 0.95f, 0.42f, segs = 8, r = 0.64f, g = 0.62f, b = 0.60f)
        b.addCylinder(MatId.ROOF_SLATE, BRAZIER_X, bzY - 0.25f, BRAZIER_Z, 0.88f, 1.02f, 0.28f, segs = 8, r = 0.22f, g = 0.22f, b = 0.24f, capTop = false)
        // Glowing red-hot signal-fire ember coal bed (SmelterFireRenderer draws live 3D fire directly above!)
        b.addCylinder(MatId.WALL_BRICK, BRAZIER_X, bzY - 0.12f, BRAZIER_Z, 0.76f, 0.68f, 0.22f, segs = 8, r = 1.0f, g = 0.95f, b = 0.85f, custom = CustomWorldMat.SMELTER_MOLTEN)
        for (k in 0 until 8) {
            val a = TWO_PI * k / 8f
            val rx0 = BRAZIER_X + cos(a) * 0.84f; val rz0 = BRAZIER_Z + sin(a) * 0.84f
            val rx1 = BRAZIER_X + cos(a) * 1.04f; val rz1 = BRAZIER_Z + sin(a) * 1.04f
            b.addBeam(MatId.ROOF_SLATE, rx0, bzY - 0.22f, rz0, rx1, bzY + 0.52f, rz1, 0.045f, 0.18f, 0.18f, 0.20f)
        }
    }

    // =========================================================================
    // 4. 3 CONICAL CANVAS FIELD TENTS, SCOUT CAMPFIRE & HOMING-PIGEON DOVECOTE
    // =========================================================================
    private fun buildTentsCampfireAndDovecote(b: BrickFactoryMeshBuilder) {
        // 3 Forest-Green Conical Canvas Field Tents arranged around the Scout Campfire!
        val tents = arrayOf(
            floatArrayOf(-15.4f, 4.4f, 0.62f),
            floatArrayOf(-15.6f, 10.6f, -0.45f),
            floatArrayOf(-8.8f, 12.2f, -1.75f)
        )
        for ((idx, t) in tents.withIndex()) {
            val tx = t[0]; val tz = t[1]; val yaw = t[2]
            val ty = b.gy(tx, tz)
            val rad = 2.28f; val h = 3.15f
            b.addShadowBlob(tx, tz, 2.75f, 2.75f, 0.40f)
            // Subtle olive-green variation per field tent
            val gr = 0.24f + idx * 0.03f
            val gg = 0.44f + idx * 0.03f
            val gb = 0.22f + idx * 0.02f
            // Conical canvas body (10-sided smooth pitched tent)
            b.addCylinder(MatId.WALL_CREAM, tx, ty - 0.04f, tz, rad, 0.08f, h, segs = 10, r = gr, g = gg, b = gb)
            // Dark canvas triangular entry flap facing campfire
            val fx = cos(yaw); val fz = sin(yaw)
            val sx = -fz; val sz = fx
            b.addTri(
                MatId.TIMBER_DARK,
                tx + fx * (rad * 0.96f) - sx * 0.62f, ty + 0.02f, tz + fz * (rad * 0.96f) - sz * 0.62f,
                tx + fx * (rad * 0.96f) + sx * 0.62f, ty + 0.02f, tz + fz * (rad * 0.96f) + sz * 0.62f,
                tx + fx * (rad * 0.36f), ty + h * 0.66f, tz + fz * (rad * 0.36f),
                0f, 0f, 1f, 0f, 0.5f, 1f,
                0.24f, 0.20f, 0.16f, doubleSided = true
            )
            // Protruding central timber tent pole & brass finial ring
            b.addCylinder(MatId.TIMBER_DARK, tx, ty + h - 0.15f, tz, 0.06f, 0.04f, 0.72f, segs = 6, r = 0.68f, g = 0.54f, b = 0.38f)
            // Perimeter wooden tent pegs & guy-rope lines
            for (p in 0 until 6) {
                val pa = TWO_PI * p / 6f + yaw
                val px = tx + cos(pa) * (rad + 0.42f); val pz = tz + sin(pa) * (rad + 0.42f)
                val py = b.gy(px, pz)
                b.addCylinder(MatId.TIMBER_DARK, px, py - 0.05f, pz, 0.05f, 0.03f, 0.36f, segs = 5, r = 0.65f, g = 0.52f, b = 0.38f)
            }
        }

        // Stone-Ringed Scout Field Campfire + Tripod Kettle + Split-Log Benches!
        run {
            val fx = CAMPFIRE_X; val fz = CAMPFIRE_Z
            val fy = b.gy(fx, fz)
            b.addShadowBlob(fx, fz, 1.85f, 1.85f, 0.28f)
            // 10 river stones ringing the fire pit
            for (k in 0 until 10) {
                val a = TWO_PI * k / 10f
                val sx = fx + cos(a) * 1.05f; val sz = fz + sin(a) * 1.05f
                b.addSphere(MatId.STONE_LIGHT, sx, fy + 0.14f, sz, 0.28f, 0.20f, 0.26f, stacks = 4, slices = 6, r = 0.74f, g = 0.72f, b = 0.68f)
            }
            // Glowing ember bed & crossed firewood logs (live 3D campfire flames added by SmelterFireRenderer!)
            b.addCylinder(MatId.WALL_BRICK, fx, fy + 0.02f, fz, 0.86f, 0.72f, 0.16f, segs = 8, r = 1.0f, g = 0.94f, b = 0.82f, custom = CustomWorldMat.SMELTER_MOLTEN)
            for (k in 0 until 4) {
                val a = k * (PI.toFloat() * 0.25f) + 0.2f
                b.addBeam(MatId.TIMBER_DARK, fx - cos(a) * 0.75f, fy + 0.14f, fz - sin(a) * 0.75f, fx + cos(a) * 0.75f, fy + 0.26f, fz + sin(a) * 0.75f, 0.09f, 0.34f, 0.24f, 0.18f)
            }
            // Wooden cooking tripod & suspended black iron stew kettle
            for (k in 0 until 3) {
                val a = TWO_PI * k / 3f + 0.35f
                b.addBeam(MatId.TIMBER_DARK, fx + cos(a) * 1.28f, fy - 0.05f, fz + sin(a) * 1.28f, fx, fy + 1.98f, fz, 0.055f, 0.62f, 0.48f, 0.34f)
            }
            b.addBeam(MatId.ROOF_SLATE, fx, fy + 1.92f, fz, fx, fy + 0.96f, fz, 0.025f, 0.22f, 0.22f, 0.24f)
            b.addSphere(MatId.ROOF_SLATE, fx, fy + 0.78f, fz, 0.34f, 0.28f, 0.34f, stacks = 5, slices = 8, r = 0.18f, g = 0.18f, b = 0.20f)
            // 3 Split-Log Benches around the campfire
            val benches = arrayOf(
                floatArrayOf(fx + 2.45f, fz - 0.3f, 0.15f),
                floatArrayOf(fx - 0.6f, fz - 2.35f, 1.55f),
                floatArrayOf(fx + 1.75f, fz + 2.15f, -0.75f)
            )
            for (bn in benches) {
                val bx = bn[0]; val bz = bn[1]; val ang = bn[2]
                val by = b.gy(bx, bz)
                val cx = cos(ang); val cz = sin(ang)
                b.addBeam(MatId.TIMBER_BARN, bx - cz * 1.15f, by + 0.42f, bz + cx * 1.15f, bx + cz * 1.15f, by + 0.42f, bz - cx * 1.15f, 0.22f, 0.78f, 0.64f, 0.48f, sides = 6)
            }
        }

        // Elevated Hexagonal Homing-Pigeon Dovecote & Falconry Perch (lx = 2.6, lz = -9.0)
        run {
            val dx = 2.6f; val dz = -9.0f
            val dy = b.gy(dx, dz)
            b.addShadowBlob(dx, dz, 1.65f, 1.65f, 0.34f)
            b.addCylinder(MatId.STONE_LIGHT, dx, dy - 0.10f, dz, 0.52f, 0.40f, 0.52f, segs = 7, r = 0.80f, g = 0.78f, b = 0.74f)
            b.addCylinder(MatId.TIMBER_DARK, dx, dy + 0.38f, dz, 0.20f, 0.18f, 3.10f, segs = 7, r = 0.66f, g = 0.52f, b = 0.38f)
            // 4 diagonal knee braces supporting pigeon house
            for (k in 0 until 4) {
                val a = k * (PI.toFloat() * 0.5f)
                b.addBeam(MatId.TIMBER_DARK, dx, dy + 2.55f, dz, dx + cos(a) * 0.92f, dy + 3.45f, dz + sin(a) * 0.92f, 0.06f, 0.62f, 0.48f, 0.34f)
            }
            // Hexagonal timber pigeon loft with whitewashed plaster walls & shingled spirelet
            b.addCylinder(MatId.TIMBER_BARN, dx, dy + 3.40f, dz, 1.15f, 1.15f, 0.18f, segs = 6, r = 0.82f, g = 0.68f, b = 0.50f)
            b.addCylinder(MatId.WALL_CREAM, dx, dy + 3.58f, dz, 0.98f, 0.98f, 1.38f, segs = 6, r = 0.94f, g = 0.90f, b = 0.82f)
            // Dark pigeon flight holes on 6 faces
            for (k in 0 until 6) {
                val a = TWO_PI * k / 6f + PI.toFloat() / 6f
                b.addBox(MatId.TIMBER_DARK, dx + cos(a) * 0.88f - 0.14f, dy + 4.05f, dz + sin(a) * 0.88f - 0.14f, dx + cos(a) * 0.88f + 0.14f, dy + 4.42f, dz + sin(a) * 0.88f + 0.14f, 0.24f, 0.18f, 0.14f)
            }
            b.addCylinder(MatId.ROOF_COPPER, dx, dy + 4.92f, dz, 1.34f, 0.05f, 1.55f, segs = 6, r = 0.44f, g = 0.72f, b = 0.62f)
            // Twin falconry T-perches beside dovecote
            for (px in floatArrayOf(dx - 2.15f, dx + 2.15f)) {
                val py = b.gy(px, dz + 0.6f)
                b.addCylinder(MatId.TIMBER_DARK, px, py - 0.08f, dz + 0.6f, 0.07f, 0.06f, 1.55f, segs = 6, r = 0.62f, g = 0.48f, b = 0.34f)
                b.addBeam(MatId.TIMBER_BARN, px - 0.55f, py + 1.48f, dz + 0.6f, px + 0.55f, py + 1.48f, dz + 0.6f, 0.055f, 0.82f, 0.68f, 0.50f)
            }
        }
    }

    // =========================================================================
    // 5. AGILITY OBSTACLE COURSE, TRACKING STREAM FORD, TARGETS & SCOUT CART
    // =========================================================================
    private fun buildAgilityCourseTargetsAndCart(b: BrickFactoryMeshBuilder) {
        // A. Shallow Woodland Tracking Stream Ford (`addWaterRect`) + Peeled-Log Balance Beam
        run {
            val sx0 = 1.6f; val sx1 = 5.4f; val sz0 = 0.4f; val sz1 = 12.2f
            val sy = b.gy((sx0 + sx1) * 0.5f, (sz0 + sz1) * 0.5f)
            // Wet mossy stream bed & river-pebble banks
            b.addBox(MatId.STONE_LIGHT, sx0 - 0.25f, sy - 0.14f, sz0 - 0.25f, sx1 + 0.25f, sy + 0.03f, sz1 + 0.25f, 0.52f, 0.56f, 0.50f)
            // Live shimmering forest stream water!
            b.addWaterRect(sx0, sz0, sx1, sz1, sy + 0.14f, flowDir = 0.38f)
            // Bank cobbles lining both edges
            for (k in 0..8) {
                val kz = sz0 + k * ((sz1 - sz0) / 8f)
                b.addSphere(MatId.STONE_LIGHT, sx0 - 0.12f, sy + 0.14f, kz, 0.34f, 0.22f, 0.42f, stacks = 4, slices = 6, r = 0.72f, g = 0.70f, b = 0.64f)
                b.addSphere(MatId.STONE_LIGHT, sx1 + 0.12f, sy + 0.14f, kz, 0.34f, 0.22f, 0.42f, stacks = 4, slices = 6, r = 0.72f, g = 0.70f, b = 0.64f)
            }
            // Raised Peeled-Log Balance Beam crossing the tracking stream at z = 3.8f!
            val by = sy + 0.92f
            b.addCylinder(MatId.TIMBER_DARK, sx0 - 0.45f, sy - 0.08f, 3.8f, 0.16f, 0.14f, 1.02f, segs = 6, r = 0.62f, g = 0.48f, b = 0.34f)
            b.addCylinder(MatId.TIMBER_DARK, sx1 + 0.45f, sy - 0.08f, 3.8f, 0.16f, 0.14f, 1.02f, segs = 6, r = 0.62f, g = 0.48f, b = 0.34f)
            b.addBeam(MatId.TIMBER_BARN, sx0 - 0.65f, by, 3.8f, sx1 + 0.65f, by, 3.8f, 0.18f, 0.86f, 0.72f, 0.52f, sides = 8)
            // Flat stone stepping-stone ford crossing at z = 9.4f
            for (st in 0..3) {
                val stx = sx0 + 0.55f + st * 0.90f
                val stz = 9.4f + (if (st % 2 == 0) -0.22f else 0.22f)
                b.addCylinder(MatId.STONE_LIGHT, stx, sy + 0.02f, stz, 0.38f, 0.34f, 0.22f, segs = 7, r = 0.80f, g = 0.78f, b = 0.74f)
            }
        }

        // B. 3 Staggered Timber Jump Hurdles (west of tracking stream, x = -1.6..+0.8)
        for (hz in floatArrayOf(2.4f, 5.6f, 8.8f)) {
            val hy = b.gy(-0.4f, hz)
            b.addCylinder(MatId.TIMBER_DARK, -1.55f, hy - 0.08f, hz, 0.09f, 0.08f, 1.15f, segs = 6, r = 0.62f, g = 0.48f, b = 0.34f)
            b.addCylinder(MatId.TIMBER_DARK, 0.75f, hy - 0.08f, hz, 0.09f, 0.08f, 1.15f, segs = 6, r = 0.62f, g = 0.48f, b = 0.34f)
            b.addBeam(MatId.TIMBER_BARN, -1.65f, hy + 0.98f, hz, 0.85f, hy + 0.98f, hz, 0.09f, 0.88f, 0.74f, 0.54f)
        }

        // C. Vertical Timber Rope-Climbing Wall (x = 7.4..11.2, z = 2.0)
        run {
            val wy = b.gy(9.3f, 2.0f)
            b.addShadowBlob(9.3f, 2.0f, 2.4f, 1.4f, 0.34f)
            b.addBox(MatId.TIMBER_BARN, 7.4f, wy - 0.10f, 1.82f, 11.2f, wy + 3.65f, 2.18f, 0.80f, 0.66f, 0.48f)
            // Corner posts & rear angled A-frame braces
            for (px in floatArrayOf(7.45f, 9.30f, 11.15f)) {
                b.addCylinder(MatId.TIMBER_DARK, px, wy - 0.12f, 2.0f, 0.15f, 0.13f, 4.05f, segs = 6, r = 0.58f, g = 0.46f, b = 0.32f)
                b.addBeam(MatId.TIMBER_DARK, px, wy + 3.45f, 2.0f, px, wy - 0.05f, 0.35f, 0.11f, 0.60f, 0.46f, 0.34f)
            }
            // Horizontal climbing cleat bars & hanging hemp climbing ropes on front face
            for (row in 1..4) {
                b.addBox(MatId.TIMBER_DARK, 7.55f, wy + row * 0.72f, 2.16f, 11.05f, wy + row * 0.72f + 0.12f, 2.34f, 0.68f, 0.54f, 0.40f)
            }
            for (rx in floatArrayOf(8.35f, 10.25f)) {
                b.addBeam(MatId.WALL_CREAM, rx, wy + 3.85f, 2.36f, rx, wy + 0.25f, 2.42f, 0.05f, 0.88f, 0.78f, 0.56f)
            }
        }

        // D. Low Camouflage-Net Crawl Tunnel (x = 7.4..13.2, z = 6.8..8.8)
        run {
            val cy = b.gy(10.3f, 7.8f)
            for (hx in floatArrayOf(7.6f, 9.4f, 11.2f, 13.0f)) {
                b.addCylinder(MatId.TIMBER_DARK, hx, cy - 0.06f, 6.8f, 0.07f, 0.06f, 1.15f, segs = 5, r = 0.60f, g = 0.46f, b = 0.34f)
                b.addCylinder(MatId.TIMBER_DARK, hx, cy - 0.06f, 8.8f, 0.07f, 0.06f, 1.15f, segs = 5, r = 0.60f, g = 0.46f, b = 0.34f)
                b.addBeam(MatId.TIMBER_DARK, hx, cy + 1.10f, 6.8f, hx, cy + 1.10f, 8.8f, 0.06f, 0.60f, 0.46f, 0.34f)
            }
            // Camouflage olive netting canopy & leafy foliage clusters on top!
            b.addQuad(MatId.PASTURE_GROUND, 7.45f, cy + 1.16f, 6.72f, 13.15f, cy + 1.16f, 6.72f, 13.15f, cy + 1.16f, 8.88f, 7.45f, cy + 1.16f, 8.88f, 0f, 0f, 2.8f, 1.0f, 0.32f, 0.48f, 0.24f, doubleSided = true)
            for (fx in floatArrayOf(8.2f, 10.3f, 12.2f)) {
                b.addSphere(MatId.PASTURE_GROUND, fx, cy + 1.32f, 7.8f, 0.72f, 0.30f, 0.78f, stacks = 4, slices = 7, r = 0.28f, g = 0.50f, b = 0.22f)
            }
        }

        // E. Stealth Bow & Throwing-Knife Bullseye Target Range (East edge x = 15.6..16.8)
        for ((idx, tz) in floatArrayOf(0.8f, 3.8f, 7.4f, 10.8f).withIndex()) {
            val tx = 16.4f
            val ty = b.gy(tx, tz)
            // Angled timber tripod easel
            b.addBeam(MatId.TIMBER_DARK, tx - 0.15f, ty - 0.05f, tz - 0.52f, tx + 0.05f, ty + 2.10f, tz, 0.065f, 0.62f, 0.48f, 0.34f)
            b.addBeam(MatId.TIMBER_DARK, tx - 0.15f, ty - 0.05f, tz + 0.52f, tx + 0.05f, ty + 2.10f, tz, 0.065f, 0.62f, 0.48f, 0.34f)
            b.addBeam(MatId.TIMBER_DARK, tx + 0.75f, ty - 0.05f, tz, tx + 0.05f, ty + 2.10f, tz, 0.065f, 0.62f, 0.48f, 0.34f)
            // Woven straw target disc facing West (-X) with concentric cream + crimson bullseye
            b.addBox(MatId.ROOF_THATCH, tx - 0.24f, ty + 0.82f, tz - 0.62f, tx + 0.08f, ty + 2.02f, tz + 0.62f, 0.92f, 0.84f, 0.56f)
            b.addBox(MatId.WALL_CREAM, tx - 0.28f, ty + 1.02f, tz - 0.42f, tx - 0.22f, ty + 1.82f, tz + 0.42f, 0.96f, 0.94f, 0.88f)
            b.addBox(MatId.WALL_CREAM, tx - 0.31f, ty + 1.24f, tz - 0.20f, tx - 0.26f, ty + 1.60f, tz + 0.20f, 0.86f, 0.16f, 0.14f)
            // Camouflage conifer shrub beside every second target
            if (idx % 2 == 0) {
                b.addSphere(MatId.PASTURE_GROUND, tx + 1.35f, ty + 0.75f, tz + 0.85f, 0.85f, 0.95f, 0.85f, stacks = 4, slices = 7, r = 0.22f, g = 0.44f, b = 0.20f)
            }
        }

        // F. Fast Light 2-Wheeled Scout Dispatch Cart & Timber Hitching Rail (near West Gate!)
        run {
            val cx = -14.8f; val cz = -1.6f
            val cy = b.gy(cx, cz)
            b.addShadowBlob(cx, cz, 2.0f, 1.5f, 0.34f)
            // Light wooden cart bed + green canvas pack roll + twin shafts
            b.addBox(MatId.TIMBER_BARN, cx - 1.25f, cy + 0.66f, cz - 0.78f, cx + 1.25f, cy + 1.25f, cz + 0.78f, 0.82f, 0.66f, 0.48f)
            b.addCylinder(MatId.WALL_CREAM, cx - 0.15f, cy + 1.25f, cz, 0.42f, 0.42f, 0.78f, segs = 7, r = 0.26f, g = 0.46f, b = 0.24f)
            b.addBeam(MatId.TIMBER_DARK, cx + 1.20f, cy + 0.84f, cz - 0.56f, cx + 2.85f, cy + 0.62f, cz - 0.46f, 0.06f, 0.64f, 0.50f, 0.36f)
            b.addBeam(MatId.TIMBER_DARK, cx + 1.20f, cy + 0.84f, cz + 0.56f, cx + 2.85f, cy + 0.62f, cz + 0.46f, 0.06f, 0.64f, 0.50f, 0.36f)
            // 2 spoked wooden wheels
            for (wz in floatArrayOf(cz - 0.90f, cz + 0.90f)) {
                b.addCylinder(MatId.TIMBER_DARK, cx, cy + 0.62f, wz, 0.62f, 0.62f, 0.12f, segs = 10, r = 0.42f, g = 0.32f, b = 0.22f)
            }
            // Timber horse hitching rail at (-10.8, -1.6)
            val hy = b.gy(-9.6f, -1.6f)
            b.addCylinder(MatId.TIMBER_DARK, -10.8f, hy - 0.08f, -1.6f, 0.09f, 0.08f, 1.25f, segs = 6, r = 0.60f, g = 0.46f, b = 0.34f)
            b.addCylinder(MatId.TIMBER_DARK, -8.2f, hy - 0.08f, -1.6f, 0.09f, 0.08f, 1.25f, segs = 6, r = 0.60f, g = 0.46f, b = 0.34f)
            b.addBeam(MatId.TIMBER_BARN, -10.95f, hy + 1.12f, -1.6f, -8.05f, hy + 1.12f, -1.6f, 0.08f, 0.80f, 0.66f, 0.48f)
        }
    }

    // =========================================================================
    // 6. CHIMNEY, SIGNAL BRAZIER & CAMPFIRE SMOKE ORIGINS
    // =========================================================================
    fun buildScoutCampSmokeOrigins(): List<SmokeOrigin> {
        val ls = WorldGeography.OUTER_LANDMARK_SCALE
        val cx = WorldGeography.SCOUT_CAMP_X
        val cz = WorldGeography.SCOUT_CAMP_Z
        fun pt(lx: Float, lz: Float, hLocal: Float): SmokeOrigin {
            val wx = cx + lx * ls
            val wz = cz + lz * ls
            val wy = renderedTerrainY(wx, wz) + hLocal * ls
            return SmokeOrigin(wx, wy, wz)
        }
        return listOf(
            // 1. Watchtower Open-Air Signal-Fire Brazier smoke beacon!
            pt(BRAZIER_X, BRAZIER_Z, BRAZIER_Y_OFFSET + 1.35f),
            // 2. Ranger Briefing Longhouse cobblestone hearth chimney
            pt(LONGHOUSE_CHIMNEY_X, LONGHOUSE_CHIMNEY_Z, 9.65f),
            // 3. Scout Bivouac Campfire wispy woodsmoke
            pt(CAMPFIRE_X, CAMPFIRE_Z, 1.85f)
        )
    }

    // =========================================================================
    // 7. HOODED SCOUT / RANGER UNIT MESH & 8 ANIMATED ACTORS
    // =========================================================================
    private class ScoutPartBuf {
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
            val len = kotlin.math.sqrt(nx * nx + ny * ny + nz * nz)
            if (len < 1e-6f) return
            nx /= len; ny /= len; nz /= len
            val lr = lin(r); val lg = lin(g); val lb = lin(b); val bf = bone.toFloat()
            ensure(33)
            var o = size
            verts[o] = x0; verts[o + 1] = y0; verts[o + 2] = z0; verts[o + 3] = nx; verts[o + 4] = ny; verts[o + 5] = nz; verts[o + 6] = bf; verts[o + 7] = 0f; verts[o + 8] = lr; verts[o + 9] = lg; verts[o + 10] = lb; o += 11
            verts[o] = x1; verts[o + 1] = y1; verts[o + 2] = z1; verts[o + 3] = nx; verts[o + 4] = ny; verts[o + 5] = nz; verts[o + 6] = bf; verts[o + 7] = 0f; verts[o + 8] = lr; verts[o + 9] = lg; verts[o + 10] = lb; o += 11
            verts[o] = x2; verts[o + 1] = y2; verts[o + 2] = z2; verts[o + 3] = nx; verts[o + 4] = ny; verts[o + 5] = nz; verts[o + 6] = bf; verts[o + 7] = 0f; verts[o + 8] = lr; verts[o + 9] = lg; verts[o + 10] = lb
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

    fun buildScoutWorkerUnitMesh(): ScoutCampWorkerUnitMesh {
        val body = ScoutPartBuf()
        val coat = ScoutPartBuf()
        val prop = ScoutPartBuf()

        val skinR = 0.88f; val skinG = 0.70f; val skinB = 0.56f
        val bootR = 0.28f; val bootG = 0.20f; val bootB = 0.13f
        val trouserR = 0.26f; val trouserG = 0.30f; val trouserB = 0.22f

        for (side in floatArrayOf(1f, -1f)) {
            val lx = side * 0.104f
            body.sphere(lx, 0.046f, 0.045f, 0.058f, 0.046f, 0.112f, 4, 7, 0, bootR, bootG, bootB)
            body.loft(arrayOf(floatArrayOf(lx, 0.05f, 0f, 0.056f, 0.060f), floatArrayOf(lx, 0.38f, -0.004f, 0.066f, 0.070f)), 8, 0, bootR * 1.06f, bootG * 1.06f, bootB * 1.06f)
            body.loft(arrayOf(floatArrayOf(lx, 0.36f, -0.004f, 0.072f, 0.076f), floatArrayOf(lx, 0.58f, 0.006f, 0.078f, 0.082f), floatArrayOf(lx * 0.85f, 0.90f, 0f, 0.094f, 0.096f)), 9, 0, trouserR, trouserG, trouserB)
        }
        // Forest-ranger hooded tunic & sweeping back cloak (coat) + leather utility belt
        coat.loft(arrayOf(floatArrayOf(0f, 0.72f, 0f, 0.198f, 0.140f), floatArrayOf(0f, 1.04f, 0.005f, 0.184f, 0.134f), floatArrayOf(0f, 1.28f, 0.010f, 0.218f, 0.146f), floatArrayOf(0f, 1.44f, 0.006f, 0.228f, 0.138f), floatArrayOf(0f, 1.48f, 0f, 0.144f, 0.108f)), 12, 1, 0.94f, 0.94f, 0.94f)
        coat.box(-0.22f, 0.50f, -0.21f, 0.22f, 1.42f, -0.11f, 1, 0.84f, 0.84f, 0.84f)
        body.loft(arrayOf(floatArrayOf(0f, 0.84f, 0f, 0.205f, 0.152f), floatArrayOf(0f, 0.92f, 0f, 0.205f, 0.152f)), 10, 1, 0.30f, 0.20f, 0.12f)
        body.loft(arrayOf(floatArrayOf(0f, 1.45f, 0.006f, 0.056f, 0.058f), floatArrayOf(0f, 1.53f, 0.008f, 0.054f, 0.056f)), 8, 1, skinR * 0.95f, skinG * 0.94f, skinB * 0.93f)
        body.sphere(0f, 1.62f, 0.014f, 0.094f, 0.110f, 0.102f, 6, 10, 1, skinR, skinG, skinB)
        // Pointed woodland ranger hood arching over head!
        coat.loft(arrayOf(floatArrayOf(0f, 1.52f, -0.020f, 0.134f, 0.142f), floatArrayOf(0f, 1.72f, -0.045f, 0.124f, 0.138f), floatArrayOf(0f, 1.82f, -0.16f, 0.045f, 0.055f)), 10, 1, 0.92f, 0.92f, 0.92f)

        for (idx in 0 until 2) {
            val isLeft = (idx == 0); val bone = if (isLeft) 2 else 3
            val ax = if (isLeft) 0.226f else -0.226f
            coat.sphere(ax, 1.37f, 0.004f, 0.068f, 0.068f, 0.068f, 4, 7, bone, 0.94f, 0.94f, 0.94f)
            coat.loft(arrayOf(floatArrayOf(ax, 1.36f, 0.004f, 0.060f, 0.062f), floatArrayOf(ax * 1.05f, 1.18f, 0.016f, 0.054f, 0.056f)), 8, bone, 0.92f, 0.92f, 0.92f)
            body.loft(arrayOf(floatArrayOf(ax * 1.05f, 1.18f, 0.016f, 0.048f, 0.050f), floatArrayOf(ax * 1.09f, 0.96f, 0.042f, 0.044f, 0.046f)), 7, bone, skinR, skinG, skinB)
            body.sphere(ax * 1.10f, 0.90f, 0.054f, 0.040f, 0.056f, 0.046f, 4, 6, bone, 0.30f, 0.22f, 0.14f)
        }
        // Leather arrow quiver slung on back (Bone 1) + wooden recurve scout bow in right hand (Bone 3)
        prop.box(-0.14f, 0.98f, -0.27f, -0.01f, 1.46f, -0.17f, 1, 0.54f, 0.34f, 0.18f)
        prop.box(-0.12f, 1.44f, -0.25f, -0.02f, 1.60f, -0.19f, 1, 0.94f, 0.90f, 0.80f)
        prop.box(-0.30f, 0.56f, 0.08f, -0.23f, 1.56f, 0.15f, 3, 0.68f, 0.44f, 0.22f)

        return ScoutCampWorkerUnitMesh(body.toArray(), coat.toArray(), prop.toArray())
    }

    fun buildScoutWorkerActors(): List<ScoutCampWorkerActor> = listOf(
        // 2 Watchtower & Dovecote Lookouts
        ScoutCampWorkerActor(ScoutCampWorkerRole.WATCH_LOOKOUT, 10.6f, -5.6f, 0.45f, 0.0f, -1, 0.16f, 0.44f, 0.22f),
        ScoutCampWorkerActor(ScoutCampWorkerRole.WATCH_LOOKOUT, 4.2f, -8.4f, -0.90f, 1.3f, -1, 0.20f, 0.48f, 0.24f),
        // 3 Agility, Target-Range & Campfire Trainees
        ScoutCampWorkerActor(ScoutCampWorkerRole.AGILITY_TRAINEE, 12.6f, 3.8f, 1.55f, 2.1f, -1, 0.24f, 0.42f, 0.20f),
        ScoutCampWorkerActor(ScoutCampWorkerRole.AGILITY_TRAINEE, 8.8f, 4.4f, -0.20f, 3.4f, -1, 0.32f, 0.44f, 0.22f),
        ScoutCampWorkerActor(ScoutCampWorkerRole.AGILITY_TRAINEE, -8.6f, 6.8f, -1.65f, 4.6f, -1, 0.18f, 0.46f, 0.26f),
        // 3 Patrol & Recon Scouts moving cleanly along yard loops
        ScoutCampWorkerActor(ScoutCampWorkerRole.FRONTIER_SCOUT, -5.6f, -1.2f, 0.0f, 0.5f, 0, 0.15f, 0.42f, 0.20f),
        ScoutCampWorkerActor(ScoutCampWorkerRole.FRONTIER_SCOUT, 6.4f, -2.4f, 0.0f, 2.8f, 0, 0.22f, 0.46f, 0.22f),
        ScoutCampWorkerActor(ScoutCampWorkerRole.FRONTIER_SCOUT, -4.8f, 11.4f, 0.0f, 5.1f, 1, 0.28f, 0.40f, 0.20f)
    )
}
