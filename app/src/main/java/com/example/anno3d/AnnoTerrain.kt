package com.example.anno3d

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Named camera presets for instant cinematic flight across all 5 continents of the 100x world.
 */
data class WorldContinentPreset(
    val id: String,
    val labelKo: String,
    val focusX: Float,
    val focusZ: Float,
    val distance: Float,
    val pitch: Float,
    val yaw: Float
)

/**
 * 100x Area Multi-Continent Medieval World Terrain Engine (1,320 x 1,040 world units):
 * - 5 distinct, organically sculpted continents + 4 strategic ocean archipelago islands
 *   with balanced temperate, alpine snow/fjord, autumn highland, desert dune/oasis,
 *   Mediterranean terrace, and active volcanic caldera biomes.
 * - Non-uniform 8x8 = 64 zero-crack indexed chunks giving ultra-fine detail in the Central
 *   Royal Capital while seamlessly spanning 100x total surface area at 60 FPS.
 * - Precomputed terrain cavity AO + smooth continuous biome coloring + full-world depth-aware
 *   ocean chunks & cascading mountain waterfalls.
 */
object AnnoTerrain {

    // Exact 10x width x 10x depth = 100x total world area! (1320 x 1040 units)
    const val HALF_W = 660f
    const val HALF_D = 520f
    const val WATER_LEVEL = -0.32f
    const val CITY_BASE_Y = 0.85f

    // Non-uniform 8x8 chunk boundaries: razor-sharp resolution inside Capital [-72..72, -56..56]
    // and silky smooth coverage across all 5 outer continents with 100% stitched shared edges!
    val CHUNK_X = floatArrayOf(-660f, -440f, -230f, -72f, 0f, 72f, 230f, 440f, 660f)
    val CHUNK_Z = floatArrayOf(-520f, -340f, -168f, -56f, 0f, 56f, 168f, 340f, 520f)
    private const val CELLS_PER_CHUNK = 44

    val CONTINENT_PRESETS = listOf(
        WorldContinentPreset("world", "세계 전경", 0f, 10f, 520f, 0.86f, 0.0f),
        WorldContinentPreset("heartland", "중앙 왕국", 5.5f, 1.5f, 62f, 0.69f, 0.0f),
        WorldContinentPreset("nordic", "북방 설산", -372f, -262f, 118f, 0.66f, 0.24f),
        WorldContinentPreset("sylvan", "동부 고원", 376f, -252f, 122f, 0.68f, -0.22f),
        WorldContinentPreset("desert", "남서 사막", -375f, 255f, 126f, 0.67f, 0.18f),
        WorldContinentPreset("volcanic", "남동 군도", 408f, 278f, 148f, 0.66f, -0.26f)
    )

    // --- Fast deterministic smooth procedural noise (multi-octave fBM without allocations) ---
    private fun fbm2(x: Float, z: Float): Float {
        var v = 0f
        var amp = 0.52f
        var fx = x
        var fz = z
        for (i in 0 until 4) {
            val n = sin(fx * 1.13f + cos(fz * 0.97f + i * 1.7f)) *
                cos(fz * 1.07f - sin(fx * 0.89f - i * 1.3f))
            v += n * amp
            val nfx = fx * 2.03f - fz * 0.41f + 1.9f
            val nfz = fz * 2.01f + fx * 0.39f - 2.3f
            fx = nfx; fz = nfz
            amp *= 0.50f
        }
        return v
    }

    private fun ridgedNoise(x: Float, z: Float): Float {
        val n1 = 1f - abs(sin(x * 0.028f + cos(z * 0.024f) * 1.4f))
        val n2 = 1f - abs(cos(x * 0.061f - z * 0.053f + sin(x * 0.019f) * 2.1f))
        val n3 = 1f - abs(sin(x * 0.125f + z * 0.118f))
        return (n1 * n1 * 0.58f + n2 * n2 * 0.28f + n3 * 0.14f)
    }

    // --- Heartland Capital River (exact match for central landmark area) ---
    fun riverCenterZ(x: Float): Float {
        return when {
            x < -16f -> -22.2f + (-16f - x) * 0.14f
            x < 14f -> -22.2f - sin((x + 16f) * 0.08f) * 1.15f
            else -> {
                val t = (x - 14f)
                -22.9f - t * 0.44f - sin(t * 0.14f) * 1.4f
            }
        }
    }

    fun riverHalfWidth(x: Float): Float {
        val widen = if (x > 14f) ((x - 14f) * 0.045f).coerceAtMost(4.5f) else 0f
        return 2.35f + sin(x * 0.17f) * 0.35f + widen
    }

    // --- Sylvan Continent Great River (NE) ---
    fun sylvanRiverCenterZ(x: Float): Float =
        -245f + (x - 365f) * -0.42f + sin((x - 240f) * 0.028f) * 24f

    // --- Smooth organic continent mask (1.0 = inland, 0.0 = deep ocean) ---
    private fun islandBlob(
        x: Float, z: Float,
        cx: Float, cz: Float,
        rx: Float, rz: Float,
        warpScale: Float,
        warpAmp: Float
    ): Float {
        val wx = fbm2(x * warpScale + 3.1f, z * warpScale - 1.7f) * warpAmp
        val wz = fbm2(x * warpScale - 5.4f, z * warpScale + 4.2f) * warpAmp
        val dx = (x + wx - cx) / rx
        val dz = (z + wz - cz) / rz
        val d = sqrt(dx * dx + dz * dz)
        return smoothstep(1.06f, 0.58f, d)
    }

    /**
     * Evaluates continent influence weights at (x, z) for both terrain elevation and biome coloring.
     */
    private fun continentMasks(x: Float, z: Float): FloatArray {
        // 0: Heartland (Center — broad medieval Europe continent)
        val mHeart = max(
            islandBlob(x, z, 6f, 8f, 152f, 126f, 0.011f, 26f),
            // Guarantee the central Capital core [-62..+62, -48..+48] stays solid land!
            smoothRange(x, -86f, -64f, 64f, 88f) * smoothRange(z, -70f, -50f, 50f, 72f)
        )
        // Carve a graceful southern coastal harbor bay into Heartland (x: 4..55, z: 75..128)
        val heartBay = exp(-(((x - 26f) / 30f).let { it * it } + ((z - 102f) / 26f).let { it * it })) * 0.72f
        val heartland = (mHeart - heartBay).coerceIn(0f, 1f)

        // 1: Nordic Alpine & Fjord Continent (NW)
        val mNordicRaw = islandBlob(x, z, -385f, -275f, 195f, 155f, 0.0095f, 36f)
        // Dramatic glacial fjord inlet cutting from SE into the heart of the Nordic continent
        val fjordD = abs((z + 258f) - (x + 345f) * 0.42f) / 17f
        val fjordAlong = smoothRange(x, -398f, -365f, -225f, -195f)
        val fjordCut = exp(-fjordD * fjordD * 1.4f) * fjordAlong * 0.92f
        val nordic = (mNordicRaw - fjordCut).coerceIn(0f, 1f)

        // 2: Sylvan Highland & Great River Continent (NE)
        val sylvan = islandBlob(x, z, 392f, -268f, 196f, 156f, 0.0095f, 34f)

        // 3: Sun-Scorched Dune & Oasis Continent (SW)
        val desert = islandBlob(x, z, -390f, 275f, 198f, 156f, 0.009f, 34f)

        // 4: Mediterranean Sunlit Peninsula (SE-inner)
        val mMedRaw = islandBlob(x, z, 312f, 224f, 134f, 112f, 0.011f, 24f)
        // Sheltered crescent harbor bay facing the central sea
        val medBay = exp(-(((x - 252f) / 26f).let { it * it } + ((z - 172f) / 22f).let { it * it })) * 0.65f
        val med = (mMedRaw - medBay).coerceIn(0f, 1f)

        // 5: Active Volcanic Caldera Island — Mount Ignis (SE-outer)
        val volcano = islandBlob(x, z, 505f, 348f, 94f, 88f, 0.014f, 16f)

        // 6: Archipelago Strait Islands (West Lighthouse, North Atoll, South Twin Isles)
        val isl1 = islandBlob(x, z, -206f, 18f, 44f, 38f, 0.022f, 9f)
        val isl2 = islandBlob(x, z, 28f, -295f, 52f, 42f, 0.020f, 10f)
        val isl3 = islandBlob(x, z, -52f, 318f, 48f, 40f, 0.020f, 10f)
        val isl4 = islandBlob(x, z, 118f, 286f, 42f, 34f, 0.022f, 8f)
        val archipelago = max(max(isl1, isl2), max(isl3, isl4))

        return floatArrayOf(heartland, nordic, sylvan, desert, med, volcano, archipelago)
    }

    /** Exact Capital core elevation (preserves the famous mountain, waterfall, river & town plateau!). */
    private fun capitalCoreHeight(x: Float, z: Float): Float {
        val gentleRoll = sin(x * 0.045f + 0.4f) * cos(z * 0.05f) * 0.35f +
            sin(x * 0.11f - z * 0.09f) * 0.12f
        var h = CITY_BASE_Y + gentleRoll

        val inFlatX = smoothRange(x, -26f, -21f, 48f, 54f)
        val inFlatZ = smoothRange(z, -17f, -13f, 34f, 40f)
        h = lerp(h, CITY_BASE_Y, inFlatX * inFlatZ * 0.90f)

        // Top-left Craggy Granite Mountain & Waterfall Ravine
        val mx = (x + 33.5f) / 16.5f
        val mz = (z + 29.0f) / 14.5f
        val mDist2 = mx * mx + mz * mz
        if (mDist2 < 3.4f) {
            val basePeak = exp(-mDist2 * 1.05f) * 21.5f
            val ex = (x + 21.5f) / 8.8f
            val ez = (z + 32.5f) / 9.2f
            val eastShoulder = exp(-(ex * ex + ez * ez) * 1.25f) * 11.5f
            val ridge = abs(sin(x * 0.28f + z * 0.19f)) * 2.1f +
                abs(cos(x * 0.56f - z * 0.43f)) * 0.95f +
                sin(x * 1.05f + z * 0.85f) * 0.38f
            val mFade = smoothstep(3.4f, 0.4f, mDist2)
            var mAdd = (basePeak + eastShoulder) + ridge * mFade * 0.85f
            val wfX = (x + 17.2f + (z + 28f) * 0.16f) / 2.6f
            val wfZ = smoothRange(z, -36f, -33f, -24f, -21f)
            val chute = exp(-wfX * wfX * 1.4f) * wfZ
            mAdd -= chute * 3.8f
            h += max(0f, mAdd)
        }

        if (x < -24f) {
            h += smoothstep(-24f, -56f, x) * (3.2f + sin(z * 0.14f) * 0.9f)
        }
        val kilnTerrace = smoothRange(x, -12f, -6f, 16f, 22f) * smoothRange(z, -44f, -38f, -27.5f, -25.0f)
        h = lerp(h, 1.35f, kilnTerrace * 0.85f)

        // Winding Northern River flowing out to the NE strait
        val rz = riverCenterZ(x)
        val rHalf = riverHalfWidth(x)
        val distRiver = abs(z - rz)
        if (x > -21f && x < 120f && distRiver < rHalf + 3.8f) {
            val bankT = smoothstep(rHalf + 3.8f, rHalf * 0.50f, distRiver)
            val targetBed = WATER_LEVEL - 1.35f + sin(x * 0.4f) * 0.12f
            h = lerp(h, targetBed, bankT)
        }
        return h
    }

    /**
     * Master deterministic heightfield for the entire 1,320 x 1,040 (100x) multi-continent world!
     */
    fun heightAt(x: Float, z: Float): Float {
        val masks = continentMasks(x, z)
        val mHeart = masks[0]
        val mNordic = masks[1]
        val mSylvan = masks[2]
        val mDesert = masks[3]
        val mMed = masks[4]
        val mVolcano = masks[5]
        val mArch = masks[6]

        val landMask = max(max(max(mHeart, mNordic), max(mSylvan, mDesert)), max(max(mMed, mVolcano), mArch))

        // Deep realistic ocean floor (-15.0f deep abyss rising gently to sandy coastal shelf)
        val seabedRipple = fbm2(x * 0.015f, z * 0.015f) * 2.2f
        val oceanFloor = -13.5f + seabedRipple

        if (landMask <= 0.001f) return oceanFloor

        val macroFbm = fbm2(x * 0.012f, z * 0.012f)
        val detailFbm = fbm2(x * 0.042f, z * 0.042f)
        val ridge = ridgedNoise(x, z)

        // Base coastal-to-inland elevation curve (realistic gentle beach shelf -> fertile lowland)
        val coastElev = lerp(oceanFloor, 1.0f, smoothstep(0.0f, 0.42f, landMask))
        var h = coastElev

        // 1. HEARTLAND EMPIRE (Center)
        if (mHeart > 0.01f) {
            val capMask = smoothRange(x, -76f, -54f, 56f, 80f) * smoothRange(z, -60f, -44f, 44f, 64f)
            // Outer Heartland rolling European hills, western ridges & vineyard valleys
            val outerHills = 1.6f + max(0f, macroFbm * 7.5f) + ridge * 5.8f * smoothstep(0.45f, 0.92f, mHeart) + detailFbm * 1.1f
            // Eastern Heartland ridge & western pine highlands
            val westHigh = exp(-(((x + 98f) / 42f).let { it * it } + ((z - 22f) / 48f).let { it * it })) * (12f + ridge * 7f)
            val eastHill = exp(-(((x - 102f) / 44f).let { it * it } + ((z + 10f) / 52f).let { it * it })) * (10f + ridge * 5f)
            val heartOuter = lerp(coastElev, outerHills + westHigh + eastHill, smoothstep(0.32f, 0.72f, mHeart))
            val heartCore = capitalCoreHeight(x, z)
            val heartH = lerp(heartOuter, heartCore, capMask)
            h = max(h, heartH)
        }

        // 2. NORDIC ALPINE & FJORD CONTINENT (NW)
        if (mNordic > 0.01f) {
            val inland = smoothstep(0.32f, 0.85f, mNordic)
            // Dramatic towering Alpine spine across northern half of Nordic continent (height up to 52!)
            val alpineDist = hypot((x + 415f) / 115f, (z + 322f) / 72f)
            val alpineSpine = exp(-alpineDist * alpineDist * 1.15f) * (32f + ridge * 24f)
            // Secondary western glacial peak
            val peak2 = exp(-(((x + 485f) / 62f).let { it * it } + ((z + 215f) / 58f).let { it * it })) * (22f + ridge * 16f)
            val foothills = (2.4f + ridge * 9.5f + macroFbm * 5.0f + detailFbm * 1.2f) * inland
            // Flatten a scenic shelf at Valgard Fortress (-332, -238)
            val fortFlat = exp(-(((x + 332f) / 22f).let { it * it } + ((z + 238f) / 18f).let { it * it }))
            var nH = lerp(coastElev, foothills + alpineSpine + peak2, inland)
            nH = lerp(nH, 5.2f, fortFlat * 0.78f)
            h = max(h, nH)
        }

        // 3. SYLVAN HIGHLAND & GREAT RIVER CONTINENT (NE)
        if (mSylvan > 0.01f) {
            val inland = smoothstep(0.30f, 0.82f, mSylvan)
            // Terraced highland plateaus + NE limestone peaks
            val peakNE = exp(-(((x - 465f) / 88f).let { it * it } + ((z + 335f) / 76f).let { it * it })) * (26f + ridge * 16f)
            val rolling = (2.8f + (macroFbm * 0.5f + 0.5f) * 10.5f + ridge * 6.5f + detailFbm * 1.2f) * inland
            var sH = lerp(coastElev, rolling + peakNE, inland)
            // Carve the wide winding Sylvan Great River valley across the continent
            val srz = sylvanRiverCenterZ(x)
            val sDist = abs(z - srz)
            if (x in 220f..480f && sDist < 18f) {
                val rT = smoothstep(18f, 6.5f, sDist) * smoothRange(x, 215f, 245f, 445f, 480f)
                sH = lerp(sH, WATER_LEVEL - 1.8f, rT)
            }
            // Scenic plateau for Aurelia High Abbey at (358, -286)
            val abbeyFlat = exp(-(((x - 358f) / 20f).let { it * it } + ((z + 286f) / 18f).let { it * it }))
            sH = lerp(sH, 8.8f, abbeyFlat * 0.75f)
            h = max(h, sH)
        }

        // 4. SUN-SCORCHED DUNE & OASIS CONTINENT (SW)
        if (mDesert > 0.01f) {
            val inland = smoothstep(0.30f, 0.80f, mDesert)
            // Sculpted wind-swept crescent sand dunes
            val duneWave = (1f - abs(sin(x * 0.036f + z * 0.018f + macroFbm * 2.2f))) * 6.8f +
                sin(x * 0.085f - z * 0.042f) * 1.3f
            // Flat-topped Red Sandstone Desert Mesas in far SW (-470, +335) & (-435, +210)
            val mesa1Raw = exp(-(((x + 472f) / 56f).let { it * it } + ((z - 332f) / 48f).let { it * it }))
            val mesa1 = smoothstep(0.18f, 0.56f, mesa1Raw) * (24f + detailFbm * 2.2f)
            val mesa2Raw = exp(-(((x + 448f) / 40f).let { it * it } + ((z - 202f) / 36f).let { it * it }))
            val mesa2 = smoothstep(0.20f, 0.60f, mesa2Raw) * (17f + detailFbm * 1.8f)

            var dH = lerp(coastElev, 1.8f + duneWave * inland + mesa1 + mesa2, inland)

            // Carve crystal-clear sunken Emerald Oasis Lake at (-342, +246)!
            val oasisDist = hypot((x + 342f) / 28f, (z - 246f) / 22f)
            if (oasisDist < 1.85f) {
                val basin = smoothstep(1.85f, 0.65f, oasisDist)
                dH = lerp(dH, WATER_LEVEL - 2.6f, basin)
            }
            // Citadel terrace beside oasis at (-386, +268)
            val citFlat = exp(-(((x + 386f) / 24f).let { it * it } + ((z - 268f) / 22f).let { it * it }))
            dH = lerp(dH, 3.8f, citFlat * 0.82f)
            h = max(h, dH)
        }

        // 5. MEDITERRANEAN PENINSULA (SE-inner)
        if (mMed > 0.01f) {
            val inland = smoothstep(0.28f, 0.80f, mMed)
            val medHills = 1.6f + (macroFbm * 0.5f + 0.5f) * 9.5f + ridge * 7.8f + detailFbm * 1.1f
            // Harbor terrace at Port Valenza (278, 198)
            val portFlat = exp(-(((x - 278f) / 24f).let { it * it } + ((z - 198f) / 20f).let { it * it }))
            var medH = lerp(coastElev, medHills, inland)
            medH = lerp(medH, 2.2f, portFlat * 0.78f)
            h = max(h, medH)
        }

        // 6. MOUNT IGNIS VOLCANIC ISLAND (SE-outer)
        if (mVolcano > 0.01f) {
            val inland = smoothstep(0.26f, 0.75f, mVolcano)
            val vd = hypot(x - 505f, z - 348f)
            // Steep dramatic volcanic cone rising to y = 47, with deep sunken magma crater inside radius 18!
            val cone = exp(-(vd / 46f) * (vd / 46f)) * 49f + ridge * 5.2f * inland
            val craterDip = smoothstep(22f, 7f, vd) * 19.5f
            val vH = lerp(coastElev, 1.5f + max(0f, cone - craterDip), inland)
            h = max(h, vH)
        }

        // 7. ARCHIPELAGO STRAIT ISLANDS
        if (mArch > 0.01f) {
            val inland = smoothstep(0.28f, 0.82f, mArch)
            val aH = lerp(coastElev, 1.8f + ridge * 8.5f + max(0f, macroFbm * 4.5f), inland)
            h = max(h, aH)
        }

        return h
    }

    // --- Capital street & field masks preserved cleanly ---
    fun isCityStreet(x: Float, z: Float): Boolean {
        val inMainCity = x in -24.4f..45.2f && z in -15.6f..9.8f
        val inLowerRightCity = x in 15.6f..45.2f && z in 8.8f..17.6f
        if (!inMainCity && !inLowerRightCity) return false
        if (x < -14.2f && z < -6.8f) return false

        val vStreets = floatArrayOf(-23.6f, -12.8f, -2.0f, 8.8f, 19.6f, 30.4f, 41.2f)
        val hStreets = floatArrayOf(-14.6f, -6.4f, 1.4f, 9.0f, 16.8f)
        val halfW = 0.88f
        for (vx in vStreets) {
            if (abs(x - vx) < halfW && z >= -14.8f && (z <= 9.6f || (vx >= 18f && z <= 17.4f))) return true
        }
        for (hz in hStreets) {
            if (abs(z - hz) < halfW) {
                if (hz < -10f && x < -2.6f) continue
                if (hz > 12f && x < 16.0f) continue
                return true
            }
        }
        if (x in 20.6f..30.6f && z in 9.0f..15.8f) return true
        return false
    }

    fun isDirtHighway(x: Float, z: Float): Boolean {
        if (abs(z - 9.0f) < 0.90f && x < -23.0f && x > -58f) return true
        if (abs(x - 11.8f) < 0.88f && z in -33.5f..-14.6f) return true
        if (abs(x + 7.2f) < 0.85f && z in 9.0f..27.4f) return true
        if (abs(x - 15.6f) < 0.85f && z in 9.0f..27.4f) return true
        if (abs(z - 26.6f) < 0.88f && x in -18.0f..24.5f) return true
        if (abs(x - 24.4f) < 0.85f && z in 16.8f..36.0f) return true
        return false
    }

    fun isGoldenWheatField(x: Float, z: Float): Boolean =
        x in -6.3f..14.7f && z in 10.0f..25.6f

    fun isSheepPasture(x: Float, z: Float): Boolean =
        x in -17.4f..-8.1f && z in 10.1f..24.2f

    fun isPotatoField(x: Float, z: Float): Boolean =
        x in 25.3f..46.0f && z in 18.8f..35.4f

    /**
     * Evaluates smooth photorealistic biome RGB albedo + special surface tag at any world point (x, z, h, slope).
     * Returns floatArrayOf(r, g, b, surfTag)
     */
    private fun biomeColorAndTag(x: Float, z: Float, h: Float, slope: Float): FloatArray {
        val masks = continentMasks(x, z)
        val mHeart = masks[0]
        val mNordic = masks[1]
        val mSylvan = masks[2]
        val mDesert = masks[3]
        val mMed = masks[4]
        val mVolcano = masks[5]

        val mottle = fbm2(x * 0.025f, z * 0.025f) * 0.08f

        // 0. Underwater sandy seabed & coral shelf
        if (h < WATER_LEVEL - 0.15f) {
            val deep = smoothstep(WATER_LEVEL - 0.15f, -7.5f, h)
            val isVolc = mVolcano > 0.35f
            val r = lerp(if (isVolc) 0.24f else 0.72f, 0.16f, deep)
            val g = lerp(if (isVolc) 0.22f else 0.65f, 0.24f, deep)
            val b = lerp(if (isVolc) 0.20f else 0.48f, 0.28f, deep)
            return floatArrayOf(r, g, b, 0.0f)
        }

        // 1. Capital special surfaces (cobblestone lanes, dirt roads, golden wheat, plowed fields, pastures)
        if (abs(x) < 64f && abs(z) < 52f) {
            when {
                isGoldenWheatField(x, z) -> return floatArrayOf(0.84f + mottle * 0.4f, 0.67f + mottle * 0.3f, 0.26f, 0.75f)
                isPotatoField(x, z) -> return floatArrayOf(0.36f + mottle * 0.2f, 0.29f + mottle * 0.2f, 0.20f, 0.75f)
                isSheepPasture(x, z) -> return floatArrayOf(0.35f + mottle * 0.3f, 0.46f + mottle * 0.3f, 0.21f, 0.0f)
                x in -20.2f..-8.2f && z in -14.2f..-7.2f -> return floatArrayOf(0.54f, 0.50f, 0.43f, 0.75f)
                isCityStreet(x, z) -> {
                    val inner = x in -12.4f..41.5f && z in -6.8f..17.4f
                    return if (inner) floatArrayOf(0.57f, 0.53f, 0.45f, 0.75f)
                    else floatArrayOf(0.59f, 0.49f, 0.35f, 0.75f)
                }
                isDirtHighway(x, z) -> return floatArrayOf(0.59f, 0.49f, 0.35f, 0.75f)
            }
        }

        // 2. Volcanic Island — Mount Ignis (SE-outer): dark basalt, ash slopes & glowing molten magma crater!
        if (mVolcano > 0.32f) {
            val vd = hypot(x - 505f, z - 348f)
            if (vd < 12.5f && h > 16f) {
                val glow = smoothstep(12.5f, 6.5f, vd)
                return floatArrayOf(lerp(0.28f, 0.98f, glow), lerp(0.18f, 0.36f, glow), lerp(0.14f, 0.08f, glow), lerp(0.0f, 1.0f, glow))
            }
            val ashT = smoothstep(5f, 32f, h)
            val r = lerp(0.25f, 0.19f, ashT) + mottle * 0.4f
            val g = lerp(0.26f, 0.18f, ashT) + mottle * 0.4f
            val b = lerp(0.21f, 0.17f, ashT) + mottle * 0.3f
            return floatArrayOf(r.coerceIn(0.10f, 0.55f), g.coerceIn(0.10f, 0.55f), b.coerceIn(0.10f, 0.50f), 0.0f)
        }

        // 3. Sun-Scorched Desert & Oasis Continent (SW)
        if (mDesert > 0.30f && mDesert >= mHeart) {
            val oasisDist = hypot((x + 342f) / 34f, (z - 246f) / 28f)
            if (oasisDist < 1.65f) {
                val lush = smoothstep(1.65f, 0.85f, oasisDist)
                val r = lerp(0.78f, 0.28f, lush)
                val g = lerp(0.64f, 0.46f, lush)
                val b = lerp(0.42f, 0.21f, lush)
                return floatArrayOf(r, g, b, lerp(0.25f, 0.0f, lush))
            }
            // Red sandstone mesas at high elevation vs golden wind-swept dunes vs coastal scrub
            val mesaT = smoothstep(11f, 20f, h)
            val scrubT = smoothstep(3.2f, 0.5f, h) * smoothstep(235f, 155f, z)
            var r = lerp(0.82f, 0.68f, mesaT) + mottle * 0.5f
            var g = lerp(0.68f, 0.41f, mesaT) + mottle * 0.4f
            var b = lerp(0.45f, 0.28f, mesaT) + mottle * 0.3f
            r = lerp(r, 0.56f, scrubT * 0.45f)
            g = lerp(g, 0.54f, scrubT * 0.45f)
            b = lerp(b, 0.33f, scrubT * 0.45f)
            return floatArrayOf(r.coerceIn(0.25f, 0.94f), g.coerceIn(0.22f, 0.85f), b.coerceIn(0.16f, 0.65f), 0.25f)
        }

        // 4. Sandy / Pebble Shoreline Beach Band on temperate & Mediterranean coasts (h: -0.15 .. +1.15)
        if (h < 1.15f && slope < 0.24f) {
            val beachT = smoothstep(1.15f, 0.22f, h)
            val isMedCoast = mMed > 0.35f
            val sandR = if (isMedCoast) 0.86f else 0.74f
            val sandG = if (isMedCoast) 0.79f else 0.66f
            val sandB = if (isMedCoast) 0.64f else 0.50f
            val grassR = if (mNordic > 0.35f) 0.29f else 0.38f
            val grassG = if (mNordic > 0.35f) 0.40f else 0.48f
            val grassB = if (mNordic > 0.35f) 0.24f else 0.23f
            return floatArrayOf(
                lerp(grassR, sandR, beachT),
                lerp(grassG, sandG, beachT),
                lerp(grassB, sandB, beachT),
                0.0f
            )
        }

        // 5. Nordic Alpine & Fjord Continent (NW): Deep pine tundra + high glacial snowcaps!
        if (mNordic > 0.30f && mNordic >= mHeart) {
            val snowLine = 14.5f + mottle * 28f + slope * 18f
            val snowT = smoothstep(snowLine - 3.5f, snowLine + 4.5f, h) * smoothstep(0.46f, 0.16f, slope)
            val taigaR = 0.27f + mottle * 0.5f
            val taigaG = 0.38f + mottle * 0.5f
            val taigaB = 0.24f + mottle * 0.3f
            val r = lerp(taigaR, 0.93f, snowT)
            val g = lerp(taigaG, 0.95f, snowT)
            val b = lerp(taigaB, 0.98f, snowT)
            return floatArrayOf(r.coerceIn(0.16f, 0.98f), g.coerceIn(0.20f, 0.98f), b.coerceIn(0.16f, 1.0f), lerp(0.0f, 0.50f, snowT))
        }

        // 6. Sylvan Highland Continent (NE): Emerald forests, golden-autumn patches & high snow peaks
        if (mSylvan > 0.30f && mSylvan >= mHeart) {
            val snowT = smoothstep(23f, 30f, h) * smoothstep(0.40f, 0.14f, slope)
            val autumnPatch = smoothstep(0.02f, 0.10f, fbm2(x * 0.018f + 4.2f, z * 0.018f - 2.1f))
            var r = lerp(0.32f, 0.58f, autumnPatch) + mottle * 0.5f
            var g = lerp(0.47f, 0.46f, autumnPatch) + mottle * 0.4f
            var b = lerp(0.22f, 0.19f, autumnPatch) + mottle * 0.2f
            r = lerp(r, 0.92f, snowT)
            g = lerp(g, 0.94f, snowT)
            b = lerp(b, 0.97f, snowT)
            return floatArrayOf(r.coerceIn(0.18f, 0.96f), g.coerceIn(0.22f, 0.96f), b.coerceIn(0.14f, 0.99f), lerp(0.0f, 0.50f, snowT))
        }

        // 7. Mediterranean Peninsula (SE-inner): Sun-baked olive hills & warm terracotta scrub
        if (mMed > 0.30f) {
            val dryHill = smoothstep(3.5f, 12.0f, h)
            val r = lerp(0.44f, 0.58f, dryHill) + mottle * 0.5f
            val g = lerp(0.51f, 0.53f, dryHill) + mottle * 0.4f
            val b = lerp(0.25f, 0.30f, dryHill) + mottle * 0.3f
            return floatArrayOf(r.coerceIn(0.25f, 0.78f), g.coerceIn(0.28f, 0.72f), b.coerceIn(0.16f, 0.50f), 0.0f)
        }

        // 8. Default Heartland & Strait Islands: Naturalistic European olive-emerald meadow & highland heather
        val highT = smoothstep(6.0f, 18.0f, h)
        val r = lerp(0.37f + mottle * 0.6f, 0.46f, highT)
        val g = lerp(0.47f + mottle * 0.6f, 0.47f, highT)
        val b = lerp(0.22f + mottle * 0.4f, 0.36f, highT)
        return floatArrayOf(r.coerceIn(0.20f, 0.72f), g.coerceIn(0.24f, 0.74f), b.coerceIn(0.14f, 0.58f), 0.0f)
    }

    /**
     * Builds all 64 zero-crack indexed terrain chunks covering the full 1,320 x 1,040 (100x) world!
     */
    fun buildTerrainChunks(): List<IndexedChunkMesh> {
        val chunks = ArrayList<IndexedChunkMesh>(64)
        val n = CELLS_PER_CHUNK
        val stride = n + 1

        // Shared triangle index pattern reused for every chunk (n*n*6 shorts)
        val indices = ShortArray(n * n * 6)
        var ii = 0
        for (iz in 0 until n) {
            for (ix in 0 until n) {
                val i00 = (iz * stride + ix).toShort()
                val i10 = (iz * stride + ix + 1).toShort()
                val i01 = ((iz + 1) * stride + ix).toShort()
                val i11 = ((iz + 1) * stride + ix + 1).toShort()
                indices[ii++] = i01; indices[ii++] = i11; indices[ii++] = i10
                indices[ii++] = i01; indices[ii++] = i10; indices[ii++] = i00
            }
        }

        for (cz in 0 until CHUNK_Z.size - 1) {
            val z0 = CHUNK_Z[cz]
            val z1 = CHUNK_Z[cz + 1]
            val dz = (z1 - z0) / n
            for (cx in 0 until CHUNK_X.size - 1) {
                val x0 = CHUNK_X[cx]
                val x1 = CHUNK_X[cx + 1]
                val dx = (x1 - x0) / n
                val eps = min(dx, dz).coerceIn(0.75f, 2.6f)

                val verts = FloatArray(stride * stride * MeshData.FLOATS_PER_VERTEX)
                var vo = 0
                for (iz in 0..n) {
                    val z = z0 + iz * dz
                    for (ix in 0..n) {
                        val x = x0 + ix * dx
                        val h = heightAt(x, z)
                        val hL = heightAt(x - eps, z)
                        val hR = heightAt(x + eps, z)
                        val hD = heightAt(x, z - eps)
                        val hU = heightAt(x, z + eps)

                        val snx = hL - hR
                        val sny = 2f * eps
                        val snz = hD - hU
                        val nLen = sqrt(snx * snx + sny * sny + snz * snz).coerceAtLeast(1e-4f)
                        val nx = snx / nLen; val ny = sny / nLen; val nz = snz / nLen
                        val slope = 1f - ny

                        // Precomputed cavity / valley ambient occlusion from local Laplacian curvature
                        val avgNeighbors = (hL + hR + hD + hU) * 0.25f
                        val concavity = (h - avgNeighbors) / eps
                        val ao = (0.94f + concavity * 0.28f).coerceIn(0.62f, 1.06f)

                        val bc = biomeColorAndTag(x, z, h, slope)
                        verts[vo++] = x; verts[vo++] = h; verts[vo++] = z
                        verts[vo++] = nx; verts[vo++] = ny; verts[vo++] = nz
                        verts[vo++] = bc[0]; verts[vo++] = bc[1]; verts[vo++] = bc[2]
                        verts[vo++] = ao; verts[vo++] = bc[3]
                    }
                }
                chunks.add(AnnoMeshBuilder.buildIndexedChunk(verts, indices, x0, x1, z0, z1))
            }
        }
        return chunks
    }

    /**
     * Builds full-world depth-aware Ocean Chunks (with exact seabed depth per vertex so coastal
     * reefs glow turquoise and animated surf waves break cleanly along every continent's shore!).
     */
    fun buildOceanChunks(): List<IndexedChunkMesh> {
        val chunks = ArrayList<IndexedChunkMesh>(64)
        val n = 16
        val stride = n + 1
        val indices = ShortArray(n * n * 6)
        var ii = 0
        for (iz in 0 until n) {
            for (ix in 0 until n) {
                val i00 = (iz * stride + ix).toShort()
                val i10 = (iz * stride + ix + 1).toShort()
                val i01 = ((iz + 1) * stride + ix).toShort()
                val i11 = ((iz + 1) * stride + ix + 1).toShort()
                indices[ii++] = i01; indices[ii++] = i11; indices[ii++] = i10
                indices[ii++] = i01; indices[ii++] = i10; indices[ii++] = i00
            }
        }

        // Extend outer ocean horizon far beyond continents so the sea meets the misty sky seamlessly!
        val oceanX = floatArrayOf(-1100f, -660f, -440f, -230f, -72f, 0f, 72f, 230f, 440f, 660f, 1100f)
        val oceanZ = floatArrayOf(-920f, -520f, -340f, -168f, -56f, 0f, 56f, 168f, 340f, 520f, 920f)

        for (cz in 0 until oceanZ.size - 1) {
            val z0 = oceanZ[cz]; val z1 = oceanZ[cz + 1]; val dz = (z1 - z0) / n
            for (cx in 0 until oceanX.size - 1) {
                val x0 = oceanX[cx]; val x1 = oceanX[cx + 1]; val dx = (x1 - x0) / n
                val verts = FloatArray(stride * stride * MeshData.FLOATS_PER_VERTEX)
                var hasWater = false
                var vo = 0
                for (iz in 0..n) {
                    val z = z0 + iz * dz
                    for (ix in 0..n) {
                        val x = x0 + ix * dx
                        val th = if (abs(x) <= HALF_W && abs(z) <= HALF_D) heightAt(x, z) else -13.5f
                        if (th < WATER_LEVEL + 0.6f) hasWater = true
                        val depthNorm = ((WATER_LEVEL - th) / 11.5f).coerceIn(0f, 1f)
                        verts[vo++] = x; verts[vo++] = WATER_LEVEL; verts[vo++] = z
                        verts[vo++] = 0f; verts[vo++] = 1f; verts[vo++] = 0f
                        verts[vo++] = 0f; verts[vo++] = depthNorm; verts[vo++] = 0f
                        verts[vo++] = x * 0.02f; verts[vo++] = z * 0.02f
                    }
                }
                if (hasWater) {
                    chunks.add(AnnoMeshBuilder.buildIndexedChunk(verts, indices, x0, x1, z0, z1))
                }
            }
        }
        return chunks
    }

    /**
     * Builds dramatic cascading waterfalls across the world:
     * 1) Capital Mountain Waterfall (Heartland)
     * 2) Nordic Glacial Fjord Waterfall (NW Alpine)
     * 3) Sylvan Limestone Highland Waterfall (NE)
     */
    fun buildWaterfallsMesh(): MeshData {
        val mb = AnnoMeshBuilder(2048)

        // 1. Heartland Capital Waterfall plunging down top-left granite cliff into river
        addWaterfallChute(mb, -18.6f, -34.2f, 15.2f, -15.4f, -22.2f, WATER_LEVEL + 0.08f, 1.05f, 2.45f, 0.45f, 0.36f, 0.81f)

        // 2. Nordic Alpine Glacier Waterfall plunging down fjord cliff at (-382, -296) -> (-362, -270)
        addWaterfallChute(mb, -384f, -298f, 24.5f, -360f, -268f, WATER_LEVEL + 0.1f, 2.2f, 4.8f, 0.55f, 0.32f, 0.77f)

        // 3. Sylvan Highland Waterfall feeding the Great River at (444, -294) -> (426, -272)
        addWaterfallChute(mb, 446f, -296f, 18.5f, 424f, -270f, WATER_LEVEL + 0.1f, 1.8f, 4.2f, -0.52f, 0.34f, 0.78f)

        return mb.build()
    }

    private fun addWaterfallChute(
        mb: AnnoMeshBuilder,
        xStart: Float, zStart: Float, yStart: Float,
        xEnd: Float, zEnd: Float, yEnd: Float,
        wStart: Float, wEnd: Float,
        nx: Float, ny: Float, nz: Float
    ) {
        val segs = 20
        val dx = xEnd - xStart; val dz = zEnd - zStart
        val dLen = hypot(dx, dz).coerceAtLeast(0.01f)
        val px = -dz / dLen; val pz = dx / dLen // perpendicular width vector
        for (i in 0 until segs) {
            val f0 = i.toFloat() / segs
            val f1 = (i + 1).toFloat() / segs
            val x0 = lerp(xStart, xEnd, f0); val z0 = lerp(zStart, zEnd, f0)
            val x1 = lerp(xStart, xEnd, f1); val z1 = lerp(zStart, zEnd, f1)
            val w0 = lerp(wStart, wEnd, f0); val w1 = lerp(wStart, wEnd, f1)
            val y0 = max(yEnd, lerp(yStart, yEnd, f0 * f0 * 0.55f + f0 * 0.45f) + sin(f0 * PI.toFloat()) * 1.4f)
            val y1 = max(yEnd, lerp(yStart, yEnd, f1 * f1 * 0.55f + f1 * 0.45f) + sin(f1 * PI.toFloat()) * 1.4f)
            val v0 = f0 * 7f; val v1 = f1 * 7f
            mb.addVertex(x0 - px * w0, y0, z0 - pz * w0, nx, ny, nz, 1f, 0.1f, 0f, 0f, v0)
            mb.addVertex(x0 + px * w0, y0, z0 + pz * w0, nx, ny, nz, 1f, 0.1f, 0f, 1f, v0)
            mb.addVertex(x1 + px * w1, y1, z1 + pz * w1, nx, ny, nz, 1f, 0.1f, 0f, 1f, v1)

            mb.addVertex(x0 - px * w0, y0, z0 - pz * w0, nx, ny, nz, 1f, 0.1f, 0f, 0f, v0)
            mb.addVertex(x1 + px * w1, y1, z1 + pz * w1, nx, ny, nz, 1f, 0.1f, 0f, 1f, v1)
            mb.addVertex(x1 - px * w1, y1, z1 - pz * w1, nx, ny, nz, 1f, 0.1f, 0f, 0f, v1)
        }
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    private fun smoothRange(x: Float, in0: Float, in1: Float, out0: Float, out1: Float): Float =
        smoothstep(in0, in1, x) * smoothstep(out1, out0, x)
}
