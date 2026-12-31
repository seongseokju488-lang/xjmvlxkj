package com.example.anno3d

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

data class WorldCoralReefsData(
    val matChunks: List<WorldMatChunk>
)

/**
 * Builds 14 Lush, Multi-Species 3D Underwater Coral Reef Zones ("바다 산호초 지대")
 * across Aurelia's sunlit coastal shelves, Pelagia Coral Atoll, and outer continent lagoons!
 *
 * Rendered BEFORE the translucent turquoise ocean shader so every reef colony glows vividly
 * through the sunlit reef caustics right beneath the ocean surface (`OCEAN_Y = -0.85f`):
 * - Raised white-sand & porous limestone reef bommies & crescent lagoon shelves
 * - 6 Distinct sculpted 3D marine coral species:
 *   1. Staghorn & Elkhorn Branching Corals (사슴뿔 산호)
 *   2. Tiered Table / Plate Acropora Corals (테이블 산호)
 *   3. Domed Brain & Star Corals (뇌산호)
 *   4. Clustered Marine Tube Sponges & Organ-Pipe Corals (관해면·파이프 산호)
 *   5. Radiating Gorgonian Sea Fans (부채 산호)
 *   6. Iridescent Giant Clams (대왕조개), Starfish & Swaying Emerald Ocean Kelp Beds
 */
object WorldCoralReefsBuilder {

    private const val TWO_PI = (PI * 2.0).toFloat()
    private const val OCEAN_Y = -0.85f

    private fun hash01(seed: Int, salt: Int): Float {
        var x = seed * 374761393 + salt * 668265263
        x = (x xor (x ushr 13)) * 1274126177
        x = x xor (x ushr 16)
        return (x and 0x7FFFFFFF).toFloat() / 0x7FFFFFFF.toFloat()
    }

    /** 7 vibrant marine coral RGB palettes tailored to each reef region. */
    private fun paletteFor(style: WorldGeography.CoralReefStyle): Array<FloatArray> = when (style) {
        WorldGeography.CoralReefStyle.TROPICAL_RAINBOW -> arrayOf(
            floatArrayOf(1.00f, 0.36f, 0.44f), // Vivid Coral Pink
            floatArrayOf(1.00f, 0.56f, 0.14f), // Tangerine Staghorn Orange
            floatArrayOf(0.94f, 0.22f, 0.64f), // Electric Reef Magenta
            floatArrayOf(1.00f, 0.84f, 0.18f), // Luminous Saffron Gold
            floatArrayOf(0.24f, 0.88f, 0.78f), // Glowing Seafoam Turquoise
            floatArrayOf(0.68f, 0.34f, 0.98f), // Royal Amethyst Violet
            floatArrayOf(0.98f, 0.24f, 0.22f)  // Crimson Organ-Pipe Red
        )
        WorldGeography.CoralReefStyle.EMERALD_ATOLL -> arrayOf(
            floatArrayOf(0.20f, 0.90f, 0.76f), // Atoll Turquoise
            floatArrayOf(1.00f, 0.46f, 0.36f), // Warm Peach Coral
            floatArrayOf(0.42f, 0.92f, 0.54f), // Mint Brain Coral
            floatArrayOf(1.00f, 0.80f, 0.22f), // Sunlit Honey Gold
            floatArrayOf(0.96f, 0.34f, 0.58f), // Rose Acropora
            floatArrayOf(0.28f, 0.68f, 0.98f), // Lagoon Azure
            floatArrayOf(1.00f, 0.64f, 0.24f)  // Amber Sea Fan
        )
        WorldGeography.CoralReefStyle.SUNSET_STAGHORN -> arrayOf(
            floatArrayOf(1.00f, 0.30f, 0.24f), // Vermilion Reef Red
            floatArrayOf(1.00f, 0.58f, 0.12f), // Sunset Tangerine
            floatArrayOf(1.00f, 0.84f, 0.20f), // Marigold Coral
            floatArrayOf(0.98f, 0.42f, 0.56f), // Flamingo Pink
            floatArrayOf(0.84f, 0.26f, 0.68f), // Orchid Magenta
            floatArrayOf(0.32f, 0.82f, 0.72f), // Jade Accent
            floatArrayOf(0.98f, 0.74f, 0.48f)  // Apricot Plate Coral
        )
        WorldGeography.CoralReefStyle.DEEP_AMETHYST -> arrayOf(
            floatArrayOf(0.66f, 0.30f, 0.98f), // Deep Amethyst Violet
            floatArrayOf(0.94f, 0.24f, 0.66f), // Neon Fuchsia Coral
            floatArrayOf(0.26f, 0.64f, 1.00f), // Sapphire Tube Sponge
            floatArrayOf(0.24f, 0.92f, 0.84f), // Aquamarine Tip
            floatArrayOf(1.00f, 0.48f, 0.58f), // Rose Quartz Coral
            floatArrayOf(1.00f, 0.82f, 0.28f), // Star Gold
            floatArrayOf(0.80f, 0.46f, 0.98f)  // Lavender Staghorn
        )
    }

    fun buildCoralReefs(includeAurelia: Boolean, includeOuter: Boolean): WorldCoralReefsData {
        val allChunks = ArrayList<WorldMatChunk>(96)
        for (site in WorldGeography.coralReefSites) {
            if (site.isAurelia && !includeAurelia) continue
            if (!site.isAurelia && !includeOuter) continue
            allChunks.addAll(buildSingleCoralReef(site))
        }
        return WorldCoralReefsData(allChunks)
    }

    private fun buildSingleCoralReef(site: WorldGeography.CoralReefSpec): List<WorldMatChunk> {
        val ox = site.x
        val oz = site.z
        val rad = site.radius
        val isHero = site.id == "coral_hero"
        val mb = WorldTextileCommon.TextileMeshBuilder(ox, oz)
        val pal = paletteFor(site.style)
        val sc = if (site.isAurelia) 1.25f else 1.55f
        val seedBase = site.seed * 131

        val subCeilingY = OCEAN_Y - 0.42f

        // Helper: Branching Staghorn / Acropora Coral ("사슴뿔 산호")
        fun addStaghornCoral(wx: Float, baseY: Float, wz: Float, cr: Float, cg: Float, cb: Float, cSc: Float, sSeed: Int) {
            val maxAvailH = max(0.24f, subCeilingY - baseY)
            val hMain = min(maxAvailH, (1.65f + hash01(sSeed, 1) * 0.95f) * cSc)
            val trunkR = 0.24f * cSc
            // Solid calcified stalk
            mb.addCylinderW(
                MatId.CANVAS_COLOR, wx, baseY - 0.18f, wz,
                trunkR * 1.15f, trunkR * 0.72f, hMain * 0.52f, 6,
                cr * 0.82f, cg * 0.82f, cb * 0.82f
            )
            // 5 radiating antler branches with bright luminous growth tips!
            val numBranches = 5
            val rot0 = hash01(sSeed, 2) * TWO_PI
            for (b in 0 until numBranches) {
                val a = rot0 + (b.toFloat() / numBranches) * TWO_PI + (hash01(sSeed, 10 + b) - 0.5f) * 0.35f
                val reach = (0.85f + hash01(sSeed, 20 + b) * 0.65f) * cSc
                val bTopY = min(subCeilingY, baseY + hMain * (0.82f + hash01(sSeed, 30 + b) * 0.24f))
                val bx = wx + cos(a) * reach
                val bz = wz + sin(a) * reach
                val midY = baseY + (bTopY - baseY) * 0.45f
                val mx = wx + cos(a) * reach * 0.46f
                val mz = wz + sin(a) * reach * 0.46f
                // Primary tilted coral arm
                val armY0 = baseY + 0.12f * cSc
                val armH = max(0.18f, min(bTopY - armY0, (midY - baseY) + 0.28f * cSc))
                mb.addRotBoxW(
                    MatId.CANVAS_COLOR, (wx + mx) * 0.5f, armY0, (wz + mz) * 0.5f,
                    0.34f * cSc, armH, 0.34f * cSc, a,
                    cr * 0.92f, cg * 0.92f, cb * 0.92f
                )
                // Upper antler spire + bright pale coral growth tip
                val tipBaseY = midY - 0.10f * cSc
                val tipH = max(0.16f, bTopY - tipBaseY)
                mb.addCylinderW(
                    MatId.CANVAS_COLOR, bx, tipBaseY, bz,
                    0.22f * cSc, 0.09f * cSc, tipH, 6,
                    min(1f, cr * 1.08f), min(1f, cg * 1.08f), min(1f, cb * 1.08f)
                )
                // Secondary lateral fork
                val a2 = a + 0.55f
                val fx = mx + cos(a2) * reach * 0.68f
                val fz = mz + sin(a2) * reach * 0.68f
                val forkTop = min(subCeilingY - 0.04f, bTopY - 0.12f * cSc)
                val forkH = max(0.14f, forkTop - midY)
                mb.addCylinderW(
                    MatId.CANVAS_COLOR, fx, midY, fz,
                    0.16f * cSc, 0.07f * cSc, forkH, 5,
                    min(1f, cr * 1.15f + 0.12f), min(1f, cg * 1.12f + 0.10f), min(1f, cb * 1.12f + 0.10f)
                )
            }
        }

        // Helper: Layered Table / Plate Acropora Coral ("테이블 산호")
        fun addTableCoral(wx: Float, baseY: Float, wz: Float, cr: Float, cg: Float, cb: Float, cSc: Float, sSeed: Int) {
            val tiers = 3
            val rot0 = hash01(sSeed, 4) * TWO_PI
            val stalkH = min(max(0.24f, subCeilingY - 0.34f * cSc - baseY), (0.75f + hash01(sSeed, 5) * 0.35f) * cSc)
            mb.addCylinderW(
                MatId.STONE_LIGHT, wx, baseY - 0.22f, wz,
                0.55f * cSc, 0.38f * cSc, stalkH, 7,
                0.78f, 0.74f, 0.66f
            )
            val plateMaxY = subCeilingY - 0.36f * cSc
            for (t in 0 until tiers) {
                val ty = min(plateMaxY, baseY + stalkH * 0.65f + t * 0.36f * cSc)
                val tRad = (1.65f - t * 0.34f) * cSc * (0.90f + hash01(sSeed, 10 + t) * 0.24f)
                val offR = t * 0.35f * cSc
                val ang = rot0 + t * 2.15f
                val tx = wx + cos(ang) * offR
                val tz = wz + sin(ang) * offR
                val bright = 0.90f + t * 0.08f
                mb.addCylinderW(
                    MatId.CANVAS_COLOR, tx, ty, tz,
                    tRad * 0.86f, tRad, 0.24f * cSc, 9,
                    min(1f, cr * bright), min(1f, cg * bright), min(1f, cb * bright)
                )
                // Luminous pale coral rim ring along top plate edge
                mb.addCylinderW(
                    MatId.CANVAS_COLOR, tx, ty + 0.20f * cSc, tz,
                    tRad * 0.96f, tRad * 0.72f, 0.12f * cSc, 9,
                    min(1f, cr * 1.14f + 0.10f), min(1f, cg * 1.12f + 0.10f), min(1f, cb * 1.10f + 0.08f)
                )
            }
        }

        // Helper: Domed Brain & Star Coral ("뇌산호")
        fun addBrainCoral(wx: Float, baseY: Float, wz: Float, cr: Float, cg: Float, cb: Float, cSc: Float, sSeed: Int) {
            val rx = (1.15f + hash01(sSeed, 1) * 0.55f) * cSc
            val rz = rx * (0.86f + hash01(sSeed, 2) * 0.28f)
            // Ellipsoid top is at baseY + 1.42 * ry, so cap ry strictly to keep top <= subCeilingY!
            val maxRy = max(0.24f, (subCeilingY - baseY) / 1.44f)
            val ry = min(maxRy, rx * (0.68f + hash01(sSeed, 3) * 0.22f))
            mb.addEllipsoidW(
                MatId.CANVAS_COLOR, wx, baseY + ry * 0.42f, wz,
                rx, ry, rz, rings = 4, segs = 9,
                sr = cr, sg = cg, sb = cb
            )
            // Secondary satellite coral dome nestled beside the main boulder
            val a = hash01(sSeed, 4) * TWO_PI
            val sx = wx + cos(a) * rx * 0.78f
            val sz = wz + sin(a) * rz * 0.78f
            mb.addEllipsoidW(
                MatId.CANVAS_COLOR, sx, baseY + ry * 0.26f, sz,
                rx * 0.58f, ry * 0.62f, rz * 0.58f, rings = 3, segs = 8,
                sr = min(1f, cr * 1.10f), sg = min(1f, cg * 1.06f), sb = min(1f, cb * 1.08f)
            )
        }

        // Helper: Clustered Tube Sponges & Organ-Pipe Coral ("관해면·파이프 산호")
        fun addTubeSpongeCluster(wx: Float, baseY: Float, wz: Float, cr: Float, cg: Float, cb: Float, cSc: Float, sSeed: Int) {
            val pipes = 5
            val rot0 = hash01(sSeed, 1) * TWO_PI
            for (p in 0 until pipes) {
                val a = rot0 + (p.toFloat() / pipes) * TWO_PI
                val dist = if (p == 0) 0f else (0.48f + hash01(sSeed, 10 + p) * 0.36f) * cSc
                val px = wx + cos(a) * dist
                val pz = wz + sin(a) * dist
                val maxH = max(0.24f, subCeilingY - baseY)
                val h = min(maxH, (1.15f + hash01(sSeed, 20 + p) * 1.10f) * cSc)
                val rBot = (0.22f + hash01(sSeed, 30 + p) * 0.12f) * cSc
                val rTop = rBot * 1.24f
                val v = 0.88f + hash01(sSeed, 40 + p) * 0.20f
                mb.addCylinderW(
                    MatId.CANVAS_COLOR, px, baseY - 0.16f, pz,
                    rBot, rTop, h, 7,
                    min(1f, cr * v), min(1f, cg * v), min(1f, cb * v), capTop = false
                )
                // Dark hollow interior cap recessed at the tube mouth
                mb.addCylinderW(
                    MatId.CANVAS_COLOR, px, baseY + h - 0.18f * cSc, pz,
                    rTop * 0.72f, rTop * 0.72f, 0.08f * cSc, 7,
                    cr * 0.35f, cg * 0.35f, cb * 0.35f
                )
            }
        }

        // Helper: Gorgonian Sea Fan Plume ("부채 산호")
        fun addSeaFan(wx: Float, baseY: Float, wz: Float, cr: Float, cg: Float, cb: Float, cSc: Float, sSeed: Int) {
            val rot = hash01(sSeed, 1) * TWO_PI
            val maxH = max(0.28f, (subCeilingY - baseY) * 0.84f)
            val h = min(maxH, (1.65f + hash01(sSeed, 2) * 0.75f) * cSc)
            val fanW = (1.65f + hash01(sSeed, 3) * 0.85f) * cSc
            val crestY = min(subCeilingY, baseY + h * 1.16f)
            // 2 slightly angled overlapping sea-fan fronds creating rich volume from every camera angle
            for (k in 0..1) {
                val a = rot + k * 0.42f
                val ca = cos(a); val sa = sin(a)
                val xL = wx - ca * fanW * 0.5f; val zL = wz - sa * fanW * 0.5f
                val xR = wx + ca * fanW * 0.5f; val zR = wz + sa * fanW * 0.5f
                val xBL = wx - ca * fanW * 0.14f; val zBL = wz - sa * fanW * 0.14f
                val xBR = wx + ca * fanW * 0.14f; val zBR = wz + sa * fanW * 0.14f
                val shade = if (k == 0) 1.0f else 0.88f
                mb.addQuadW(
                    MatId.CANVAS_COLOR,
                    xBL, baseY - 0.10f, zBL,
                    xBR, baseY - 0.10f, zBR,
                    xR, baseY + h, zR,
                    xL, baseY + h, zL,
                    0f, 1f, 1f, 0f,
                    cr * shade, cg * shade, cb * shade, doubleSided = true
                )
                // Central scalloped crest triangle
                mb.addQuadW(
                    MatId.CANVAS_COLOR,
                    xL, baseY + h * 0.92f, zL,
                    xR, baseY + h * 0.92f, zR,
                    wx + ca * fanW * 0.25f, crestY, wz + sa * fanW * 0.25f,
                    wx - ca * fanW * 0.25f, crestY, wz - sa * fanW * 0.25f,
                    0f, 1f, 1f, 0f,
                    min(1f, cr * 1.12f), min(1f, cg * 1.10f), min(1f, cb * 1.10f), doubleSided = true
                )
            }
        }

        // Helper: Iridescent Giant Clam ("대왕조개") with glowing turquoise-violet mantle!
        fun addGiantClam(wx: Float, baseY: Float, wz: Float, cSc: Float, sSeed: Int) {
            val rot = hash01(sSeed, 1) * TWO_PI
            val w = 1.35f * cSc
            val h = 0.62f * cSc
            // Creamy fluted calcified outer shell base
            mb.addRotBoxW(MatId.STONE_LIGHT, wx, baseY - 0.08f, wz, w, h * 0.72f, w * 0.82f, rot, 0.94f, 0.91f, 0.82f)
            // Glowing iridescent sapphire-turquoise velvet mantle peeking from the open shell lip!
            val isViolet = hash01(sSeed, 2) > 0.5f
            val mr = if (isViolet) 0.42f else 0.12f
            val mg = if (isViolet) 0.30f else 0.88f
            val mbCol = if (isViolet) 0.98f else 0.96f
            mb.addRotBoxW(MatId.CANVAS_COLOR, wx, baseY + h * 0.45f, wz, w * 0.86f, h * 0.34f, w * 0.48f, rot, mr, mg, mbCol)
        }

        // Helper: Swaying Emerald Ocean Kelp / Seagrass Bed ("해초 숲")
        fun addKelpCluster(wx: Float, baseY: Float, wz: Float, cSc: Float, sSeed: Int) {
            val blades = 4
            val maxKelpH = max(0.24f, subCeilingY - baseY)
            for (k in 0 until blades) {
                val a = hash01(sSeed, 10 + k) * TWO_PI
                val bW = 0.55f * cSc
                val bH = min(maxKelpH, (1.65f + hash01(sSeed, 20 + k) * 0.95f) * cSc)
                val bx = wx + cos(a) * 0.35f * cSc
                val bz = wz + sin(a) * 0.35f * cSc
                val ca = cos(a + 0.6f); val sa = sin(a + 0.6f)
                val leanX = cos(a) * 0.45f * cSc
                val leanZ = sin(a) * 0.45f * cSc
                val gTone = 0.72f + hash01(sSeed, 30 + k) * 0.24f
                mb.addQuadW(
                    MatId.FOLIAGE,
                    bx - ca * bW * 0.5f, baseY - 0.14f, bz - sa * bW * 0.5f,
                    bx + ca * bW * 0.5f, baseY - 0.14f, bz + sa * bW * 0.5f,
                    bx + leanX + ca * bW * 0.26f, baseY + bH, bz + leanZ + sa * bW * 0.26f,
                    bx + leanX - ca * bW * 0.26f, baseY + bH, bz + leanZ - sa * bW * 0.26f,
                    0f, 1f, 1f, 0f,
                    0.18f * gTone, 0.80f * gTone, 0.46f * gTone, doubleSided = true
                )
            }
        }

        // =========================================================================
        // 1. SCULPTED CRESCENT / RING CORAL REEF BOMMIES & WHITE-SAND SHOALS
        // Every bommy rises cleanly from the seabed to a sunlit table right below OCEAN_Y (-0.85f)!
        // =========================================================================
        val bommyCount = if (isHero) 12 else if (site.isAurelia) 9 else 10
        val bommyCenters = ArrayList<FloatArray>(bommyCount)

        for (bi in 0 until bommyCount) {
            val s = seedBase + bi * 41
            val ang = (bi.toFloat() / bommyCount) * TWO_PI + (hash01(s, 1) - 0.5f) * 0.26f
            // Organic crescent-atoll ring with inner lagoon patches
            val ringFrac = if (bi % 4 == 0) (0.18f + hash01(s, 2) * 0.26f) else (0.50f + hash01(s, 2) * 0.36f)
            val bx = ox + cos(ang) * rad * ringFrac
            val bz = oz + sin(ang) * rad * ringFrac
            // Ensure bommy sits in ocean water (never on dry continent land)
            if (WorldGeography.continentMask(bx, bz) > -0.025f) continue

            val bRad = (10.5f + hash01(s, 3) * 8.5f) * (if (isHero) 1.12f else 1.0f)
            val bedY = WorldGeography.renderedTerrainY(bx, bz)
            val footY = min(bedY - 2.2f, -9.2f)
            // Top of sunlit coral table sits cleanly 1.4m–2.3m below ocean surface (-0.85f) so corals glow right below the waves!
            val tableY = OCEAN_Y - (1.45f + hash01(s, 4) * 0.90f)
            val h = max(1.8f, tableY - footY)

            // Broad pale white-coral-sand base mound anchoring the reef shelf into the ocean floor
            mb.addCylinderW(
                MatId.STONE_LIGHT, bx, footY, bz,
                bRad * 1.24f, bRad * 0.95f, h * 0.72f, 10,
                0.92f, 0.89f, 0.76f
            )
            // Porous stepped limestone reef terrace crown
            mb.addCylinderW(
                MatId.STONE_LIGHT, bx, footY + h * 0.68f, bz,
                bRad * 0.96f, bRad * 0.82f, h * 0.34f, 10,
                0.86f, 0.85f, 0.75f
            )

            // On 3 key bommies, add a submerged sunlit coral-rock shelf glowing beneath the turquoise waves
            // (always kept cleanly below OCEAN_Y so zero brown rock lumps poke above open ocean!)
            if (bi % 4 == 1) {
                val tx = bx + (hash01(s, 5) - 0.5f) * bRad * 0.55f
                val tz = bz + (hash01(s, 6) - 0.5f) * bRad * 0.55f
                val headTopY = OCEAN_Y - (0.48f + hash01(s, 7) * 0.28f)
                val headBaseY = tableY - 0.4f
                val headH = max(0.25f, headTopY - headBaseY)
                mb.addCylinderW(
                    MatId.STONE_LIGHT, tx, headBaseY, tz,
                    bRad * 0.36f, bRad * 0.22f, headH, 8,
                    0.90f, 0.86f, 0.74f
                )
            }

            bommyCenters.add(floatArrayOf(bx, tableY, bz, bRad))

            // =========================================================================
            // 2. DENSE MULTI-SPECIES CORAL COLONIES BLANKETING EVERY REEF BOMMY!
            // =========================================================================
            val coralCount = if (isHero) 16 else 12
            for (ci in 0 until coralCount) {
                val cs = s * 19 + ci * 31
                val ca = hash01(cs, 1) * TWO_PI
                val crDist = sqrt(hash01(cs, 2)) * bRad * 0.78f
                val cx = bx + cos(ca) * crDist
                val cz = bz + sin(ca) * crDist
                val cColor = pal[(ci + bi * 2) % pal.size]
                val cScale = sc * (0.85f + hash01(cs, 3) * 0.55f)
                val kind = (ci + bi) % 7
                when (kind) {
                    0, 1 -> addStaghornCoral(cx, tableY, cz, cColor[0], cColor[1], cColor[2], cScale, cs)
                    2 -> addTableCoral(cx, tableY, cz, cColor[0], cColor[1], cColor[2], cScale, cs)
                    3 -> addBrainCoral(cx, tableY, cz, cColor[0], cColor[1], cColor[2], cScale, cs)
                    4 -> addTubeSpongeCluster(cx, tableY, cz, cColor[0], cColor[1], cColor[2], cScale, cs)
                    5 -> addSeaFan(cx, tableY, cz, cColor[0], cColor[1], cColor[2], cScale, cs)
                    else -> {
                        if (ci % 2 == 0) addGiantClam(cx, tableY, cz, cScale, cs)
                        else addKelpCluster(cx, tableY, cz, cScale * 1.15f, cs)
                    }
                }
            }

            // Additional vibrant kelp ribbons & scarlet starfish framing the bommy perimeter
            for (ki in 0 until 4) {
                val ks = s * 29 + ki * 17
                val ka = (ki.toFloat() / 4f) * TWO_PI + hash01(ks, 1) * 0.8f
                val kx = bx + cos(ka) * bRad * 0.82f
                val kz = bz + sin(ka) * bRad * 0.82f
                addKelpCluster(kx, tableY - 0.15f, kz, sc * 1.15f, ks)
            }
            // Bright crimson-orange 5-point sea star resting on the sunlit sandy terrace
            if (bi % 2 == 0) {
                val sx = bx + (hash01(s, 91) - 0.5f) * bRad * 0.65f
                val sz = bz + (hash01(s, 92) - 0.5f) * bRad * 0.65f
                for (arm in 0 until 5) {
                    val aa = arm * (TWO_PI / 5f)
                    mb.addRotBoxW(
                        MatId.CANVAS_COLOR,
                        sx + cos(aa) * 0.42f * sc, tableY + 0.04f, sz + sin(aa) * 0.42f * sc,
                        0.85f * sc, 0.12f * sc, 0.24f * sc, aa,
                        1.00f, 0.34f, 0.16f
                    )
                }
            }
        }

        // Flush cleanly into spatially tight MatId chunks
        return mb.build().first
    }
}
