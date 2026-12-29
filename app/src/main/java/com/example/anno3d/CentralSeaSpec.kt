package com.example.anno3d

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Geographic specification for the "중앙 내해 대륙" (Central Circular Sea / Hinomaru Ring World) map mode.
 *
 * Proportions modeled directly after the Japanese flag (日の丸 · 3:2 aspect ratio, central circle
 * diameter = 3/5 of height):
 * - World canvas: 39,600 x 26,400 (exact 3:2 ratio) -> 1,045.44M sq units total
 * - Central circular sea centered at (0, 0): radius R = 7,920u (diameter 15,840u = 3/5 of 26,400u)
 *   -> sea area = π * 7,920² ≈ 197.06M sq units
 * - Surrounding continuous landmass filling all four sides to the world edge:
 *   -> land area = 1,045.44M - 197.06M ≈ 848.38M sq units ≈ 1.00x the combined land area of all 9 continents (~844M)!
 *
 * Graphics & Resolution:
 * - Uses 100% locked-zone sunlit temperate Anno-1800 PBR graphics (isTemperateUnifiedStyle = true).
 * - Full uniform 50u Aurelia Tier-2 terrain resolution across every single tile of the 39,600 x 26,400 map!
 */
internal object CentralSeaSpec {

    const val WORLD_WIDTH = 39_600f
    const val WORLD_DEPTH = 26_400f
    const val HALF_W = WORLD_WIDTH * 0.5f   // 19,800f
    const val HALF_D = WORLD_DEPTH * 0.5f   // 13,200f

    // Exact Japanese-flag (Hinomaru) central circle proportion: diameter = 3/5 of height (15,840 / 26,400)
    const val SEA_RADIUS = 7_920f

    // Seamless 50u Aurelia-grade multi-tier mesh constants (every boundary is an exact multiple of 50u!)
    // Tier 3L/3R: [-9900..0] and [0..9900] x [-7900..7900] @ 50u -> 198 x 316 cols/rows
    // Tiers 4..11: 4x2 grid of 9,900 x 13,200 tiles covering [-19800..19800] x [-13200..13200] @ 50u -> 198 x 264 cols/rows
    const val INNER_RING_HALF_W = 9_900f
    const val INNER_RING_HALF_D = 7_900f
    const val INNER_RING_STEP = 50f
    const val INNER_RING_HALF_COLS = 198
    const val INNER_RING_ROWS = 316

    const val OUTER_TILE_W = 9_900f
    const val OUTER_TILE_D = 13_200f
    const val OUTER_STEP = 50f
    const val OUTER_COLS = 198
    const val OUTER_ROWS = 264

    // Default camera spawn overlooking the South Royal Harbor on the golden circular sea beach
    const val SPAWN_X = 0f
    const val SPAWN_Z = 8_560f
    const val SPAWN_DISTANCE = 320f

    data class RingCity(
        val id: String,
        val nameKo: String,
        val x: Float,
        val z: Float,
        val scale: Float,
        val houses: Int,
        val isCoastalPort: Boolean
    )

    /**
     * Smooth, C1-continuous circular central sea signed land mask:
     * - Strictly < 0 inside the round central sea (r < SEA_RADIUS), smoothly deepening to -0.88 at center.
     * - Strictly > 0 everywhere on the surrounding 3:2 landmass right up to ±19,800 x ±13,200.
     * - Subtle low-harmonic shore undulation (±78u = 1.0% of radius, zero mean around 2π) preserves an
     *   unmistakably crisp round Japanese-flag silhouette from orbit while giving natural sandy coves up close.
     */
    fun evalLandMask(x: Float, z: Float): Float {
        val r = sqrt(x * x + z * z)
        val ang = atan2(z, x)
        val coveWave = sin(ang * 5f + 0.45f) * 37f +
            cos(ang * 9f - 1.15f) * 24f +
            sin(ang * 13f + 2.05f) * 15f
        val d = r - (SEA_RADIUS + coveWave)
        return if (d >= 0f) {
            val u = (d / 2_860f).coerceIn(0f, 1f)
            val ease = u * (2f - u)
            0.008f + 0.912f * ease
        } else {
            val u = (-d / 3_410f).coerceIn(0f, 1f)
            val ease = u * (2f - u)
            -(0.008f + 0.872f * ease)
        }
    }

    /**
     * Scenic sunlit temperate alpine mountain belts tucked along the four broad outer corners & far flanks,
     * framing the lush coastal ring plains with clean passes for all 8 radial rivers.
     */
    fun outerAlpineBelt(x: Float, z: Float): Float {
        val r = hypot(x, z)
        if (r < 10_800f) return 0f
        var belt = 0f

        // 1. Northwest Crown Range (corner highlands around (-15200, -9450))
        belt = max(belt, cornerRidge(x, z, -15_200f, -9_450f, 3_960f, 2_310f, 0.36f, 0.90f))
        // 2. Northeast Sunlit Alps (corner highlands around (15200, -9450))
        belt = max(belt, cornerRidge(x, z, 15_200f, -9_450f, 3_960f, 2_310f, -0.36f, 0.90f))
        // 3. Southwest Amber Peaks (corner highlands around (-15200, 9450))
        belt = max(belt, cornerRidge(x, z, -15_200f, 9_450f, 3_960f, 2_310f, -0.34f, 0.88f))
        // 4. Southeast Emerald Ridge (corner highlands around (15200, 9450))
        belt = max(belt, cornerRidge(x, z, 15_200f, 9_450f, 3_960f, 2_310f, 0.34f, 0.88f))
        // 5. Far-West Granite Spine (around x = -16,950, with central pass near z = 0 for West River)
        if (abs(x + 16_950f) < 2_420f && abs(z) < 7_040f) {
            val dx = x + 16_950f
            val pass = 1f - 0.92f * exp(-(z * z) / (1_600f * 1_600f))
            val b = exp(-(dx * dx) / (1_010f * 1_010f)) * (1f - smoothstep(4_400f, 7_040f, abs(z))) * pass
            belt = max(belt, b * 0.82f)
        }
        // 6. Far-East Jade Spine (around x = +16,950, with central pass near z = 0 for East River)
        if (abs(x - 16_950f) < 2_420f && abs(z) < 7_040f) {
            val dx = x - 16_950f
            val pass = 1f - 0.92f * exp(-(z * z) / (1_600f * 1_600f))
            val b = exp(-(dx * dx) / (1_010f * 1_010f)) * (1f - smoothstep(4_400f, 7_040f, abs(z))) * pass
            belt = max(belt, b * 0.82f)
        }
        // 7. Far-North & Far-South scenic rim foothills (gently rising behind the North & South plains)
        if (z < -10_900f && abs(x) < 7_920f) {
            val dz = z + 12_200f
            val pass = 1f - 0.94f * exp(-(x * x) / (1_760f * 1_760f))
            val b = exp(-(dz * dz) / (860f * 860f)) * (1f - smoothstep(5_060f, 7_920f, abs(x))) * pass
            belt = max(belt, b * 0.68f)
        }
        if (z > 10_900f && abs(x) < 7_920f) {
            val dz = z - 12_200f
            val pass = 1f - 0.94f * exp(-(x * x) / (1_760f * 1_760f))
            val b = exp(-(dz * dz) / (860f * 860f)) * (1f - smoothstep(5_060f, 7_920f, abs(x))) * pass
            belt = max(belt, b * 0.68f)
        }
        return belt
    }

    private fun cornerRidge(
        x: Float, z: Float,
        cx: Float, cz: Float,
        rx: Float, rz: Float,
        rot: Float,
        peak: Float
    ): Float {
        val dx = x - cx
        val dz = z - cz
        val maxR = max(rx, rz) * 1.9f
        if (abs(dx) > maxR || abs(dz) > maxR) return 0f
        val c = cos(rot); val s = sin(rot)
        val lx = (dx * c + dz * s) / rx
        val lz = (-dx * s + dz * c) / rz
        val d2 = lx * lx + lz * lz
        return if (d2 < 3.2f) exp(-d2 * 1.25f) * peak else 0f
    }

    private fun smoothstep(e0: Float, e1: Float, v: Float): Float {
        val t = ((v - e0) / (e1 - e0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    /**
     * 8 Grand Radial Rivers flowing from the lush outer highlands inward into the Central Circular Sea!
     */
    fun buildRivers(): List<ExpandedRiverSpec> {
        fun radialWaypoints(
            angleRad: Float,
            startR: Float,
            endR: Float = SEA_RADIUS - 280f,
            steps: Int = 6,
            wiggleAmp: Float = 260f,
            phase: Float = 0f
        ): Array<FloatArray> {
            val dx = cos(angleRad); val dz = sin(angleRad)
            val tx = -dz; val tz = dx
            return Array(steps) { i ->
                val f = i.toFloat() / (steps - 1)
                val r = startR + (endR - startR) * f
                val w = sin(f * PI.toFloat() * 2.2f + phase) * wiggleAmp * sin(f * PI.toFloat())
                floatArrayOf(dx * r + tx * w, dz * r + tz * w)
            }
        }

        return listOf(
            ExpandedRiverSpec(
                id = "river_cs_north",
                nameKo = "북부 내해 대하천",
                subtitleKo = "북부 외곽 고원 발원 · 중앙 원형 바다로 흐르는 맑은 대하천",
                waypoints = radialWaypoints(-PI.toFloat() * 0.5f, startR = 12_500f, phase = 0.4f),
                meanderAmp = 96f, meanderFreq = 3.8f, meanderPhase = 0.6f, baseHalfWidth = 112f,
                bridgeTs = floatArrayOf(), millTs = floatArrayOf(), accentHex = 0xFF3E9FD4, rngSeed = 96101, baseSeed = 61101
            ),
            ExpandedRiverSpec(
                id = "river_cs_south",
                nameKo = "남부 왕도 대하천",
                subtitleKo = "남부 곡창 평원 발원 · 왕립 내해 항구 옆을 지나 중앙 바다로 흐르는 강",
                waypoints = radialWaypoints(PI.toFloat() * 0.5f + 0.14f, startR = 12_500f, phase = -0.8f),
                meanderAmp = 98f, meanderFreq = 3.9f, meanderPhase = 1.4f, baseHalfWidth = 114f,
                bridgeTs = floatArrayOf(), millTs = floatArrayOf(), accentHex = 0xFF389BD0, rngSeed = 96147, baseSeed = 61201
            ),
            ExpandedRiverSpec(
                id = "river_cs_west",
                nameKo = "서부 화강암 대하천",
                subtitleKo = "서부 외곽 산맥 발원 · 광활한 서부 평원을 가로질러 중앙 바다로 흐르는 강",
                waypoints = radialWaypoints(PI.toFloat(), startR = 18_480f, steps = 8, wiggleAmp = 370f, phase = 0.9f),
                meanderAmp = 118f, meanderFreq = 4.4f, meanderPhase = 2.1f, baseHalfWidth = 128f,
                bridgeTs = floatArrayOf(), millTs = floatArrayOf(), accentHex = 0xFF3A9AD0, rngSeed = 96193, baseSeed = 61301
            ),
            ExpandedRiverSpec(
                id = "river_cs_east",
                nameKo = "동부 비취 대하천",
                subtitleKo = "동부 비취 산맥 발원 · 동부 대초원을 적시며 중앙 원형 바다로 흐르는 대하천",
                waypoints = radialWaypoints(0f, startR = 18_480f, steps = 8, wiggleAmp = 370f, phase = -1.2f),
                meanderAmp = 118f, meanderFreq = 4.3f, meanderPhase = 0.3f, baseHalfWidth = 128f,
                bridgeTs = floatArrayOf(), millTs = floatArrayOf(), accentHex = 0xFF3C9CD2, rngSeed = 96241, baseSeed = 61401
            ),
            ExpandedRiverSpec(
                id = "river_cs_nw",
                nameKo = "북서 침엽 대하천",
                subtitleKo = "북서 왕관 산맥 기슭 발원 · 북서 원시림을 지나 중앙 바다로 흐르는 맑은 강",
                waypoints = radialWaypoints(-PI.toFloat() * 0.78f, startR = 16_060f, steps = 7, wiggleAmp = 310f, phase = 1.6f),
                meanderAmp = 110f, meanderFreq = 4.1f, meanderPhase = 1.1f, baseHalfWidth = 120f,
                bridgeTs = floatArrayOf(), millTs = floatArrayOf(), accentHex = 0xFF3E9FD4, rngSeed = 96301, baseSeed = 61501
            ),
            ExpandedRiverSpec(
                id = "river_cs_ne",
                nameKo = "북동 햇살 대하천",
                subtitleKo = "북동 알프스 계곡 발원 · 야생화 구릉을 지나 중앙 원형 바다로 흐르는 강",
                waypoints = radialWaypoints(-PI.toFloat() * 0.22f, startR = 16_060f, steps = 7, wiggleAmp = 310f, phase = -0.5f),
                meanderAmp = 110f, meanderFreq = 4.0f, meanderPhase = 2.4f, baseHalfWidth = 120f,
                bridgeTs = floatArrayOf(), millTs = floatArrayOf(), accentHex = 0xFF32BEB4, rngSeed = 96347, baseSeed = 61601
            ),
            ExpandedRiverSpec(
                id = "river_cs_sw",
                nameKo = "남서 호박 대하천",
                subtitleKo = "남서 호박 봉우리 발원 · 숲과 초원을 가로질러 중앙 바다로 흐르는 강",
                waypoints = radialWaypoints(PI.toFloat() * 0.78f, startR = 16_060f, steps = 7, wiggleAmp = 310f, phase = 0.2f),
                meanderAmp = 110f, meanderFreq = 4.2f, meanderPhase = -1.3f, baseHalfWidth = 120f,
                bridgeTs = floatArrayOf(), millTs = floatArrayOf(), accentHex = 0xFF389BD0, rngSeed = 96401, baseSeed = 61701
            ),
            ExpandedRiverSpec(
                id = "river_cs_se",
                nameKo = "남동 청옥 대하천",
                subtitleKo = "남동 비취 능선 발원 · 풍요로운 남동 해안 평원을 지나 중앙 바다로 흐르는 강",
                waypoints = radialWaypoints(PI.toFloat() * 0.22f, startR = 16_060f, steps = 7, wiggleAmp = 310f, phase = 1.9f),
                meanderAmp = 110f, meanderFreq = 4.1f, meanderPhase = 0.8f, baseHalfWidth = 120f,
                bridgeTs = floatArrayOf(), millTs = floatArrayOf(), accentHex = 0xFF32BEB4, rngSeed = 96447, baseSeed = 61801
            )
        )
    }

    /** 12 Scenic Emerald Inland Lakes distributed symmetrically across the 3:2 ring landmass. */
    fun buildLakes(): List<ExpandedLakeSpec> = listOf(
        ExpandedLakeSpec("lake_cs_nw_inner", "북서 은빛 호수", "북서 평원 맑은 수정 호수 · 나무 낚시 부두 · 나룻배", -7_480f, -9_460f, 360f, 255f, 0.30f, 0.85f, 1.1f, 0xFF2FB8B2, 97101, 62101),
        ExpandedLakeSpec("lake_cs_ne_inner", "북동 수정 호수", "북동 구릉 수정 호수 · 보트하우스 · 나무 선착장", 7_480f, -9_460f, 360f, 255f, -0.32f, 2.25f, 2.2f, 0xFF2CB4B0, 97147, 62201),
        ExpandedLakeSpec("lake_cs_sw_inner", "남서 안개 호수", "남서 대초원 잔잔한 호수 · 갈대 호반 · 나룻배", -7_480f, 9_460f, 360f, 255f, -0.28f, -0.65f, 3.3f, 0xFF2EB6B0, 97193, 62301),
        ExpandedLakeSpec("lake_cs_se_inner", "남동 청옥 호수", "남동 구릉 투명한 청옥 호수 · 나무 선착장 · 나룻배", 7_480f, 9_460f, 360f, 255f, 0.34f, -1.95f, 4.4f, 0xFF2AAEB2, 97241, 62401),
        ExpandedLakeSpec("lake_cs_w_north", "서북 초원 대호수", "서부 대평원 북측의 너른 수정 호수 · 보트하우스", -12_980f, -3_520f, 410f, 290f, 0.24f, 0.55f, 1.8f, 0xFF30B8B4, 97301, 62501),
        ExpandedLakeSpec("lake_cs_w_south", "서남 달빛 대호수", "서부 대평원 남측의 고요한 호수 · 나무 낚시 부두", -12_980f, 3_520f, 410f, 290f, -0.26f, -1.15f, 2.9f, 0xFF2FB8B2, 97347, 62601),
        ExpandedLakeSpec("lake_cs_e_north", "동북 비취 대호수", "동부 비취 평원 북측의 에메랄드 대호수 · 선착장", 12_980f, -3_520f, 410f, 290f, -0.24f, 2.45f, 3.7f, 0xFF32BEB4, 97401, 62701),
        ExpandedLakeSpec("lake_cs_e_south", "동남 햇살 대호수", "동부 비취 평원 남측의 따스한 대호수 · 보트하우스", 12_980f, 3_520f, 410f, 290f, 0.26f, -2.30f, 4.8f, 0xFF2CB4B0, 97447, 62801),
        ExpandedLakeSpec("lake_cs_far_nw", "서북 변경 호수", "북서 산맥 아래 침엽수 숲 호수 · 나무 부두", -17_160f, -5_280f, 330f, 240f, 0.40f, 1.05f, 1.5f, 0xFF2FB8B2, 97501, 62901),
        ExpandedLakeSpec("lake_cs_far_ne", "동북 변경 호수", "북동 알프스 아래 맑은 계곡 호수 · 나룻배", 17_160f, -5_280f, 330f, 240f, -0.40f, 2.05f, 2.6f, 0xFF32BEB4, 97547, 63001),
        ExpandedLakeSpec("lake_cs_far_sw", "서남 변경 호수", "남서 산록 참나무 호반 호수 · 선착장", -17_160f, 5_280f, 330f, 240f, -0.35f, -0.85f, 3.9f, 0xFF2EB6B0, 97601, 63101),
        ExpandedLakeSpec("lake_cs_far_se", "동남 변경 호수", "남동 능선 에메랄드 산정 호수 · 나무 부두", 17_160f, 5_280f, 330f, 240f, 0.35f, -1.85f, 5.1f, 0xFF2AAEB2, 97647, 63201)
    )

    /** 8 Sector Boxes covering 100% of the surrounding ring landmass for forests, iron mines & granite quarries. */
    val outerZoneBoxes: Array<SupercontinentSpec.ZoneBox> = arrayOf(
        SupercontinentSpec.ZoneBox("cs_n", "북부 해안 평원", -8_360f, 8_360f, -12_320f, -8_300f),
        SupercontinentSpec.ZoneBox("cs_s", "남부 왕도 평원", -8_360f, 8_360f, 8_300f, 12_320f),
        SupercontinentSpec.ZoneBox("cs_w", "서부 대평원", -18_480f, -8_470f, -6_160f, 6_160f),
        SupercontinentSpec.ZoneBox("cs_e", "동부 비취 평원", 8_470f, 18_480f, -6_160f, 6_160f),
        SupercontinentSpec.ZoneBox("cs_nw", "북서 고원", -18_480f, -6_380f, -12_320f, -5_280f),
        SupercontinentSpec.ZoneBox("cs_ne", "북동 고원", 6_380f, 18_480f, -12_320f, -5_280f),
        SupercontinentSpec.ZoneBox("cs_sw", "남서 구릉", -18_480f, -6_380f, 5_280f, 12_320f),
        SupercontinentSpec.ZoneBox("cs_se", "남동 구릉", 6_380f, 18_480f, 5_280f, 12_320f)
    )

    /** 16 Half-Timbered Anno 1800 Coastal Port & Outer Ring Provincial Cities. */
    val ringCities: List<RingCity> = listOf(
        // 8 Inner-Sea Coastal Port Cities encircling the Circular Central Sea (r ≈ 8,560..8,850)
        RingCity("city_cs_south_port", "남부 왕립 내해항", 0f, 8_560f, 4.4f, 16, true),
        RingCity("city_cs_north_port", "북부 왕관 내해항", 0f, -8_600f, 4.1f, 14, true),
        RingCity("city_cs_west_port", "서부 황금 내해항", -8_650f, 460f, 4.1f, 14, true),
        RingCity("city_cs_east_port", "동부 비취 내해항", 8_650f, -460f, 4.1f, 14, true),
        RingCity("city_cs_nw_port", "북서 호반 포구", -6_250f, -6_250f, 3.8f, 12, true),
        RingCity("city_cs_ne_port", "북동 햇살 포구", 6_250f, -6_250f, 3.8f, 12, true),
        RingCity("city_cs_sw_port", "남서 버들 포구", -6_250f, 6_250f, 3.8f, 12, true),
        RingCity("city_cs_se_port", "남동 진주 포구", 6_250f, 6_250f, 3.8f, 12, true),
        // 8 Outer Ring Provincial Market Towns across the broad 3:2 landmass
        RingCity("city_cs_west_plain", "서부 대초원 영지", -13_860f, -1_320f, 4.0f, 14, false),
        RingCity("city_cs_east_plain", "동부 비취 영지", 13_860f, 1_320f, 4.0f, 14, false),
        RingCity("city_cs_nw_town", "북서 삼림 성읍", -11_440f, -8_360f, 3.7f, 11, false),
        RingCity("city_cs_ne_town", "북동 구릉 성읍", 11_440f, -8_360f, 3.7f, 11, false),
        RingCity("city_cs_sw_town", "남서 목초 성읍", -11_440f, 8_360f, 3.7f, 11, false),
        RingCity("city_cs_se_town", "남동 곡창 성읍", 11_440f, 8_360f, 3.7f, 11, false),
        RingCity("city_cs_north_rim", "북부 고원 영지", -3_520f, -10_560f, 3.7f, 11, false),
        RingCity("city_cs_south_rim", "남부 풍요 영지", 3_520f, 10_560f, 3.7f, 11, false)
    )

    val outerFlowerPrefs: Array<Triple<String, String, FloatArray>> = arrayOf(
        Triple("flower_cs_s1", "남부 왕도 해안 꽃지대", floatArrayOf(-1_210f, 8_960f, 96f)),
        Triple("flower_cs_s2", "남부 대평원 왕립 꽃밭", floatArrayOf(2_420f, 9_460f, 98f)),
        Triple("flower_cs_s3", "남부 곡창 들꽃 평원", floatArrayOf(-3_960f, 10_780f, 94f)),
        Triple("flower_cs_n1", "북부 해안 대꽃지대", floatArrayOf(1_540f, -9_080f, 96f)),
        Triple("flower_cs_n2", "북부 왕관 야생화 지대", floatArrayOf(-2_640f, -9_680f, 96f)),
        Triple("flower_cs_n3", "북부 고원 꽃평원", floatArrayOf(4_180f, -10_780f, 94f)),
        Triple("flower_cs_w1", "서부 해안 대꽃지대", floatArrayOf(-9_300f, -1_540f, 98f)),
        Triple("flower_cs_w2", "서부 초원 왕립 꽃밭", floatArrayOf(-11_660f, 1_980f, 100f)),
        Triple("flower_cs_w3", "서부 대평원 야생화 지대", floatArrayOf(-15_620f, -880f, 96f)),
        Triple("flower_cs_w4", "서끝 언덕 꽃지대", floatArrayOf(-17_380f, 2_640f, 92f)),
        Triple("flower_cs_e1", "동부 비취 해안 꽃지대", floatArrayOf(9_300f, 1_540f, 98f)),
        Triple("flower_cs_e2", "동부 평원 왕립 꽃밭", floatArrayOf(11_660f, -1_980f, 100f)),
        Triple("flower_cs_e3", "동부 대초원 야생화 지대", floatArrayOf(15_620f, 880f, 96f)),
        Triple("flower_cs_e4", "동끝 구릉 꽃지대", floatArrayOf(17_380f, -2_640f, 92f)),
        Triple("flower_cs_nw1", "북서 해안 꽃지대", floatArrayOf(-7_040f, -7_040f, 94f)),
        Triple("flower_cs_nw2", "북서 숲 가장자리 꽃밭", floatArrayOf(-10_340f, -7_480f, 94f)),
        Triple("flower_cs_ne1", "북동 햇살 꽃지대", floatArrayOf(7_040f, -7_040f, 94f)),
        Triple("flower_cs_ne2", "북동 구릉 들꽃 평원", floatArrayOf(10_340f, -7_480f, 94f)),
        Triple("flower_cs_sw1", "남서 버들 꽃지대", floatArrayOf(-7_040f, 7_040f, 94f)),
        Triple("flower_cs_sw2", "남서 초원 야생화 지대", floatArrayOf(-10_340f, 7_480f, 94f)),
        Triple("flower_cs_se1", "남동 진주 꽃지대", floatArrayOf(7_040f, 7_040f, 94f)),
        Triple("flower_cs_se2", "남동 구릉 대꽃평원", floatArrayOf(10_340f, 7_480f, 94f)),
        Triple("flower_cs_wnw", "서북부 벚꽃 언덕", floatArrayOf(-14_520f, -6_160f, 92f)),
        Triple("flower_cs_ese", "동남부 햇살 꽃밭", floatArrayOf(14_520f, 6_160f, 92f))
    )

    val outerMudflatPrefs: Array<Triple<String, String, Triple<FloatArray, WorldGeography.MudflatStyle, Boolean>>> = arrayOf(
        Triple("mudflat_cs_n", "북부 강변 습지 진흙지대", Triple(floatArrayOf(-1_320f, -9_240f, 98f, 76f, 0.22f), WorldGeography.MudflatStyle.ALLUVIAL_MARSH, true)),
        Triple("mudflat_cs_s", "남부 범람원 진흙지대", Triple(floatArrayOf(1_760f, 9_240f, 98f, 76f, -0.26f), WorldGeography.MudflatStyle.ALLUVIAL_MARSH, true)),
        Triple("mudflat_cs_w1", "서부 대평원 점토 진흙지대", Triple(floatArrayOf(-10_120f, 1_210f, 102f, 78f, 0.30f), WorldGeography.MudflatStyle.CLAY_BOG, true)),
        Triple("mudflat_cs_w2", "서끝 이탄 습지 진흙지대", Triple(floatArrayOf(-15_840f, 1_980f, 96f, 74f, -0.18f), WorldGeography.MudflatStyle.PEAT_FEN, false)),
        Triple("mudflat_cs_e1", "동부 비취 습지 진흙지대", Triple(floatArrayOf(10_120f, -1_210f, 102f, 78f, -0.32f), WorldGeography.MudflatStyle.ALLUVIAL_MARSH, true)),
        Triple("mudflat_cs_e2", "동끝 점토 진흙지대", Triple(floatArrayOf(15_840f, -1_980f, 96f, 74f, 0.24f), WorldGeography.MudflatStyle.CLAY_BOG, false)),
        Triple("mudflat_cs_nw", "북서 연안 갯벌 진흙지대", Triple(floatArrayOf(-8_360f, -5_720f, 94f, 72f, 0.42f), WorldGeography.MudflatStyle.PEAT_FEN, true)),
        Triple("mudflat_cs_ne", "북동 계곡 진흙지대", Triple(floatArrayOf(8_360f, -5_720f, 94f, 72f, -0.38f), WorldGeography.MudflatStyle.CLAY_BOG, false)),
        Triple("mudflat_cs_sw", "남서 버들 늪지 진흙지대", Triple(floatArrayOf(-8_360f, 5_720f, 94f, 72f, -0.44f), WorldGeography.MudflatStyle.ALLUVIAL_MARSH, true))
    )

    val outerSandbarDefs: List<SupercontinentSpec.SandbarDef> = listOf(
        SupercontinentSpec.SandbarDef("sb_cs_n_1", "북부 내해강 중류 모래톱", "북부 내해 대하천 물굽이 옆 황금 강변 모래사장", "river_cs_north", 0.36f, 1f, 290f, 148f, 7301),
        SupercontinentSpec.SandbarDef("sb_cs_n_2", "북부 내해강 하구 백사장", "중앙 원형 바다로 흘러드는 고운 강변 모래톱", "river_cs_north", 0.68f, -1f, 295f, 152f, 7302),
        SupercontinentSpec.SandbarDef("sb_cs_s_1", "남부 왕도강 중류 모래톱", "남부 왕도 대하천 햇살 가득한 황금 모래톱", "river_cs_south", 0.36f, -1f, 290f, 148f, 7303),
        SupercontinentSpec.SandbarDef("sb_cs_s_2", "남부 왕도강 하구 백사장", "남부 왕립 항구 인근 고운 강변 백사장", "river_cs_south", 0.68f, 1f, 295f, 152f, 7304),
        SupercontinentSpec.SandbarDef("sb_cs_w_1", "서부 화강암강 상류 모래톱", "서부 대평원 강변 황금 모래사장", "river_cs_west", 0.32f, 1f, 320f, 160f, 7305),
        SupercontinentSpec.SandbarDef("sb_cs_w_2", "서부 화강암강 하구 백사장", "중앙 원형 바다 서안의 너른 충적 모래톱", "river_cs_west", 0.66f, -1f, 325f, 164f, 7306),
        SupercontinentSpec.SandbarDef("sb_cs_e_1", "동부 비취강 상류 모래톱", "동부 비취 평원 따스한 강변 모래톱", "river_cs_east", 0.32f, -1f, 320f, 160f, 7307),
        SupercontinentSpec.SandbarDef("sb_cs_e_2", "동부 비취강 하구 백사장", "중앙 원형 바다 동안의 고운 강변 백사장", "river_cs_east", 0.66f, 1f, 325f, 164f, 7308),
        SupercontinentSpec.SandbarDef("sb_cs_nw_1", "북서 침엽강 중류 모래톱", "북서 침엽 대하천 숲 가장자리 모래톱", "river_cs_nw", 0.36f, 1f, 300f, 154f, 7309),
        SupercontinentSpec.SandbarDef("sb_cs_nw_2", "북서 침엽강 하구 백사장", "중앙 바다 북서안 강변 백사장", "river_cs_nw", 0.68f, -1f, 305f, 156f, 7310),
        SupercontinentSpec.SandbarDef("sb_cs_ne_1", "북동 햇살강 중류 모래톱", "북동 햇살 대하천 물굽이 황금 모래톱", "river_cs_ne", 0.36f, -1f, 300f, 154f, 7311),
        SupercontinentSpec.SandbarDef("sb_cs_ne_2", "북동 햇살강 하구 백사장", "중앙 바다 북동안 강변 백사장", "river_cs_ne", 0.68f, 1f, 305f, 156f, 7312),
        SupercontinentSpec.SandbarDef("sb_cs_sw_1", "남서 호박강 중류 모래톱", "남서 호박 대하천 강변 황금 모래사장", "river_cs_sw", 0.36f, 1f, 300f, 154f, 7313),
        SupercontinentSpec.SandbarDef("sb_cs_sw_2", "남서 호박강 하구 백사장", "중앙 바다 남서안 강변 모래톱", "river_cs_sw", 0.68f, -1f, 305f, 156f, 7314),
        SupercontinentSpec.SandbarDef("sb_cs_se_1", "남동 청옥강 중류 모래톱", "남동 청옥 대하천 초원 옆 모래톱", "river_cs_se", 0.36f, -1f, 300f, 154f, 7315),
        SupercontinentSpec.SandbarDef("sb_cs_se_2", "남동 청옥강 하구 백사장", "중앙 바다 남동안 고운 강변 백사장", "river_cs_se", 0.68f, 1f, 305f, 156f, 7316)
    )

    fun regionNameAt(x: Float, z: Float, mask: Float): String {
        if (mask <= 0f) {
            val r = hypot(x, z)
            return if (r < SEA_RADIUS * 0.55f) "중앙 원형 내해 (심해)" else "중앙 원형 내해 (연안)"
        }
        val ang = atan2(z, x)
        val deg = Math.toDegrees(ang.toDouble()).toFloat()
        return when {
            deg in -22.5f..22.5f -> "동부 비취 대평원"
            deg in 22.5f..67.5f -> "남동 진주 해안 구릉"
            deg in 67.5f..112.5f -> "남부 왕도 해안 평원"
            deg in 112.5f..157.5f -> "남서 호박 구릉"
            deg >= 157.5f || deg < -157.5f -> "서부 화강암 대평원"
            deg in -157.5f..-112.5f -> "북서 침엽 고원"
            deg in -112.5f..-67.5f -> "북부 왕관 해안 평원"
            else -> "북동 햇살 고원"
        }
    }
}
