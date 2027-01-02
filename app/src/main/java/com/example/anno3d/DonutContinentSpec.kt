package com.example.anno3d

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Geographic specification for the "도넛 초대륙" (Ultra-Large Donut Ring Continent) map mode.
 *
 * Architecture & Ultra-Large Land Area Calibration:
 * - World canvas: 180,000 x 180,000 (exact 1:1 square for a perfectly symmetric donut ring
 *   surrounded by deep navigable open ocean on all four outer edges N/S/E/W).
 * - Inner Circular Sea centered at (0, 0): radius R_in = 27,500u (diameter 55,000u)
 *   -> inner sea area = π * 27,500² ≈ 2,375.8M sq units
 * - Outer Donut Coastline centered at (0, 0): radius R_out = 76,500u (diameter 153,000u)
 *   -> leaves >= 11,550u of deep open outer ocean at every cardinal edge and ~50,800u at corners!
 * - Ultra-Large Donut Ring Landmass:
 *   -> radial land width = 49,000u around a ~326,700u mid-ring circumference
 *   -> total land area = π * (76,500² - 27,500²) ≈ 16,009.6M sq units
 *   -> ~19x the combined land area of all 9 continents (~844M) and ~1.86x Central Sea (~8,589M)!
 *
 * Graphics & Seamless 13-Tier Mesh:
 * - Uses 100% locked-zone sunlit temperate Anno-1800 PBR graphics (isTemperateUnifiedStyle = true).
 * - Seamless 300u uniform terrain grid across the entire 180,000 x 180,000 world:
 *   Tier 2 (±6,600 x ±5,400 @ 50u) stitches 6x -> 300u cleanly onto Tier 3L/3R (150 x 300 = 45,451 verts),
 *   and Tier 3L/3R stitch 1x -> 300u cleanly onto the 8 outer tiles (4x2 of 45,000 x 90,000 @ 300u = 45,451 verts).
 */
internal object DonutContinentSpec {

    const val WORLD_WIDTH = 180_000f
    const val WORLD_DEPTH = 180_000f
    const val HALF_W = WORLD_WIDTH * 0.5f   // 90,000f
    const val HALF_D = WORLD_DEPTH * 0.5f   // 90,000f

    // Donut annulus radii: Inner Circular Sea (R = 27,500) + Ultra-Large Ring Landmass (27,500..76,500) + Outer Open Ocean (76,500..90,000+)
    const val INNER_SEA_RADIUS = 27_500f
    const val OUTER_COAST_RADIUS = 76_500f
    const val MID_RING_RADIUS = (INNER_SEA_RADIUS + OUTER_COAST_RADIUS) * 0.5f // 52,000f

    // Seamless 300u multi-tier mesh constants (every boundary is an exact multiple of 300u, 45,451 verts/tile <= 65,535!)
    const val INNER_RING_HALF_W = 45_000f
    const val INNER_RING_HALF_D = 45_000f
    const val INNER_RING_STEP = 300f
    const val INNER_RING_HALF_COLS = 150
    const val INNER_RING_ROWS = 300

    const val OUTER_TILE_W = 45_000f
    const val OUTER_TILE_D = 90_000f
    const val OUTER_STEP = 300f
    const val OUTER_COLS = 150
    const val OUTER_ROWS = 300

    // Default camera spawn overlooking the South Inner-Sea Royal Harbor facing the central lagoon
    const val SPAWN_X = 0f
    const val SPAWN_Z = 29_200f
    const val SPAWN_DISTANCE = 360f

    data class DonutCity(
        val id: String,
        val nameKo: String,
        val x: Float,
        val z: Float,
        val scale: Float,
        val houses: Int,
        val isCoastalPort: Boolean
    )

    private fun innerRadiusAt(ang: Float): Float {
        return INNER_SEA_RADIUS +
            sin(ang * 5f + 0.35f) * 340f +
            cos(ang * 9f - 0.90f) * 230f +
            sin(ang * 13f + 1.85f) * 150f
    }

    private fun outerRadiusAt(ang: Float): Float {
        return OUTER_COAST_RADIUS +
            sin(ang * 6f - 0.55f) * 920f +
            cos(ang * 11f + 1.20f) * 610f +
            sin(ang * 17f - 1.90f) * 420f
    }

    private val alpineCx = FloatArray(8)
    private val alpineCz = FloatArray(8)
    private val alpineCos = FloatArray(8)
    private val alpineSin = FloatArray(8)
    private val alpinePeak = FloatArray(8)
    private const val ALPINE_INV_RX = 1f / 12_800f
    private const val ALPINE_INV_RZ = 1f / 5_200f
    private const val ALPINE_MAX_R = 12_800f * 1.9f
    private const val ALPINE_MIN_R2 = 38_000f * 38_000f
    private const val ALPINE_MAX_R2 = 67_500f * 67_500f
    private const val INNER_DEEP_R2 = 15_500f * 15_500f
    private const val INNER_FLAT_LAND_R2 = 39_500f * 39_500f
    private const val OUTER_FLAT_LAND_R2 = 64_000f * 64_000f
    private const val OUTER_DEEP_R2 = 89_000f * 89_000f

    init {
        for (i in 0 until 8) {
            val ang = ((i * 45.0) + 22.5) * PI / 180.0
            alpineCx[i] = (cos(ang) * 52_500.0).toFloat()
            alpineCz[i] = (sin(ang) * 52_500.0).toFloat()
            val rot = ang + PI * 0.5
            alpineCos[i] = cos(rot).toFloat()
            alpineSin[i] = sin(rot).toFloat()
            alpinePeak[i] = if (i % 2 == 0) 0.90f else 0.86f
        }
    }

    private fun fastExpNeg(x: Float): Float {
        if (x <= 0f) return 1f
        if (x > 9.5f) return 0f
        val t = 1f + x * (0.25f + x * (0.03125f + x * 0.002604167f))
        val t2 = t * t
        return 1f / (t2 * t2)
    }

    /**
     * Smooth, C1-continuous Donut Ring signed land mask:
     * - Strictly < 0 inside the round Inner Sea (r < ~27,500), deepening to -0.88 at center.
     * - Strictly > 0 across the massive 49,000u-wide Donut Ring landmass (~27,500 < r < ~76,500).
     * - Strictly < 0 across the entire Outer Ocean (r > ~76,500) surrounding all four world edges!
     */
    fun evalLandMask(x: Float, z: Float): Float {
        val r2 = x * x + z * z
        // Exact fast-paths: saturated inner deep ocean, saturated donut plateau, or saturated outer deep ocean
        if (r2 <= INNER_DEEP_R2 || r2 >= OUTER_DEEP_R2) return -0.88f
        if (r2 >= INNER_FLAT_LAND_R2 && r2 <= OUTER_FLAT_LAND_R2) return 0.92f
        val r = sqrt(r2)
        val ang = atan2(z, x)
        // Only evaluate the coast on the active side of the donut ring (halves trig calls!)
        val d = if (r < MID_RING_RADIUS) r - innerRadiusAt(ang) else outerRadiusAt(ang) - r
        return if (d >= 0f) {
            val u = (d / 10_500f).coerceIn(0f, 1f)
            val ease = u * (2f - u)
            0.008f + 0.912f * ease
        } else {
            val u = (-d / 10_500f).coerceIn(0f, 1f)
            val ease = u * (2f - u)
            -(0.008f + 0.872f * ease)
        }
    }

    /**
     * Eight sunlit temperate alpine mountain massifs crowning the mid-ring spine (r ≈ 52,500)
     * of the ultra-large donut continent, with broad fertile valley passes for rivers and highways.
     */
    fun outerAlpineBelt(x: Float, z: Float): Float {
        val r2 = x * x + z * z
        if (r2 < ALPINE_MIN_R2 || r2 > ALPINE_MAX_R2) return 0f
        var belt = 0f
        for (i in 0 until 8) {
            val dx = x - alpineCx[i]
            if (abs(dx) > ALPINE_MAX_R) continue
            val dz = z - alpineCz[i]
            if (abs(dz) > ALPINE_MAX_R) continue
            val c = alpineCos[i]
            val s = alpineSin[i]
            val lx = (dx * c + dz * s) * ALPINE_INV_RX
            val lz = (-dx * s + dz * c) * ALPINE_INV_RZ
            val d2 = lx * lx + lz * lz
            if (d2 < 3.2f) {
                val v = fastExpNeg(d2 * 1.25f) * alpinePeak[i]
                if (v > belt) belt = v
            }
        }
        return belt
    }

    /**
     * 12 Grand Radial Rivers springing from the donut's mid-ring alpine spine:
     * - 6 Inward Rivers flowing down across the inner coastal plains into the Central Inner Sea
     * - 6 Outward Rivers flowing down across the outer coastal plains into the Surrounding Outer Ocean
     */
    fun buildRivers(): List<ExpandedRiverSpec> {
        fun radialWaypoints(
            angleRad: Float,
            startR: Float,
            endR: Float,
            steps: Int = 9,
            wiggleAmp: Float = 960f,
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

        val pi = PI.toFloat()
        return listOf(
            // 6 Inward-Flowing Rivers (Mid-ring highlands -> Inner Circular Sea)
            ExpandedRiverSpec(
                id = "river_dn_in_north",
                nameKo = "북부 내해 대하천",
                subtitleKo = "도넛 북부 산맥 발원 · 안쪽 원형 바다로 흐르는 수정 대하천",
                waypoints = radialWaypoints(-pi * 0.5f, startR = 49_800f, endR = INNER_SEA_RADIUS - 320f, phase = 0.4f),
                meanderAmp = 225f, meanderFreq = 4.3f, meanderPhase = 0.5f, baseHalfWidth = 178f,
                bridgeTs = floatArrayOf(), millTs = floatArrayOf(), accentHex = 0xFF3E9FD4, rngSeed = 94101, baseSeed = 71101
            ),
            ExpandedRiverSpec(
                id = "river_dn_in_south",
                nameKo = "남부 왕도 내해강",
                subtitleKo = "도넛 남부 고원 발원 · 왕립 내해항 옆을 지나 안쪽 바다로 흐르는 강",
                waypoints = radialWaypoints(pi * 0.5f + 0.12f, startR = 49_800f, endR = INNER_SEA_RADIUS - 320f, phase = -0.7f),
                meanderAmp = 225f, meanderFreq = 4.4f, meanderPhase = 1.4f, baseHalfWidth = 180f,
                bridgeTs = floatArrayOf(), millTs = floatArrayOf(), accentHex = 0xFF389BD0, rngSeed = 94147, baseSeed = 71201
            ),
            ExpandedRiverSpec(
                id = "river_dn_in_ene",
                nameKo = "동북 비취 내해강",
                subtitleKo = "동북 산맥 기슭 발원 · 동부 내해 평원을 적시며 안쪽 바다로 흐르는 강",
                waypoints = radialWaypoints(-pi / 6f, startR = 49_800f, endR = INNER_SEA_RADIUS - 320f, phase = 1.1f),
                meanderAmp = 220f, meanderFreq = 4.3f, meanderPhase = 2.0f, baseHalfWidth = 175f,
                bridgeTs = floatArrayOf(), millTs = floatArrayOf(), accentHex = 0xFF32BEB4, rngSeed = 94193, baseSeed = 71301
            ),
            ExpandedRiverSpec(
                id = "river_dn_in_ese",
                nameKo = "동남 진주 내해강",
                subtitleKo = "동남 구릉 발원 · 라벤더 평원을 가로질러 안쪽 바다로 흐르는 강",
                waypoints = radialWaypoints(pi / 6f, startR = 49_800f, endR = INNER_SEA_RADIUS - 320f, phase = -1.2f),
                meanderAmp = 220f, meanderFreq = 4.5f, meanderPhase = 0.8f, baseHalfWidth = 175f,
                bridgeTs = floatArrayOf(), millTs = floatArrayOf(), accentHex = 0xFF3C9CD2, rngSeed = 94241, baseSeed = 71401
            ),
            ExpandedRiverSpec(
                id = "river_dn_in_wsw",
                nameKo = "서남 호박 내해강",
                subtitleKo = "서남 산맥 발원 · 황금 곡창을 지나 안쪽 원형 바다로 흐르는 강",
                waypoints = radialWaypoints(pi * 5f / 6f, startR = 49_800f, endR = INNER_SEA_RADIUS - 320f, phase = 0.6f),
                meanderAmp = 220f, meanderFreq = 4.4f, meanderPhase = -0.9f, baseHalfWidth = 175f,
                bridgeTs = floatArrayOf(), millTs = floatArrayOf(), accentHex = 0xFF3A9AD0, rngSeed = 94301, baseSeed = 71501
            ),
            ExpandedRiverSpec(
                id = "river_dn_in_wnw",
                nameKo = "서북 침엽 내해강",
                subtitleKo = "서북 원시림 고원 발원 · 안쪽 원형 바다로 흐르는 맑은 대하천",
                waypoints = radialWaypoints(-pi * 5f / 6f, startR = 49_800f, endR = INNER_SEA_RADIUS - 320f, phase = -0.4f),
                meanderAmp = 220f, meanderFreq = 4.2f, meanderPhase = 1.7f, baseHalfWidth = 175f,
                bridgeTs = floatArrayOf(), millTs = floatArrayOf(), accentHex = 0xFF3E9FD4, rngSeed = 94347, baseSeed = 71601
            ),

            // 6 Outward-Flowing Rivers (Mid-ring highlands -> Surrounding Outer Open Ocean)
            ExpandedRiverSpec(
                id = "river_dn_out_east",
                nameKo = "동부 외해 대하천",
                subtitleKo = "도넛 동부 척추 산맥 발원 · 바깥쪽 동부 대양으로 흐르는 장대한 강",
                waypoints = radialWaypoints(0f, startR = 54_800f, endR = OUTER_COAST_RADIUS + 420f, phase = 0.8f),
                meanderAmp = 235f, meanderFreq = 4.5f, meanderPhase = 0.4f, baseHalfWidth = 185f,
                bridgeTs = floatArrayOf(), millTs = floatArrayOf(), accentHex = 0xFF32BEB4, rngSeed = 94401, baseSeed = 71701
            ),
            ExpandedRiverSpec(
                id = "river_dn_out_west",
                nameKo = "서부 외해 대하천",
                subtitleKo = "도넛 서부 화강암 산맥 발원 · 바깥쪽 서부 대양으로 흐르는 대하천",
                waypoints = radialWaypoints(pi, startR = 54_800f, endR = OUTER_COAST_RADIUS + 420f, phase = -0.9f),
                meanderAmp = 235f, meanderFreq = 4.6f, meanderPhase = 1.9f, baseHalfWidth = 185f,
                bridgeTs = floatArrayOf(), millTs = floatArrayOf(), accentHex = 0xFF3A9AD0, rngSeed = 94447, baseSeed = 71801
            ),
            ExpandedRiverSpec(
                id = "river_dn_out_nne",
                nameKo = "북동 외해 햇살강",
                subtitleKo = "북동 알프스 산록 발원 · 북동 바깥 대양으로 흘러드는 맑은 강",
                waypoints = radialWaypoints(-pi / 3f, startR = 54_800f, endR = OUTER_COAST_RADIUS + 420f, phase = 1.3f),
                meanderAmp = 225f, meanderFreq = 4.4f, meanderPhase = 2.3f, baseHalfWidth = 178f,
                bridgeTs = floatArrayOf(), millTs = floatArrayOf(), accentHex = 0xFF3C9CD2, rngSeed = 94501, baseSeed = 71901
            ),
            ExpandedRiverSpec(
                id = "river_dn_out_sse",
                nameKo = "남동 외해 청옥강",
                subtitleKo = "남동 비취 능선 발원 · 남동 바깥 대양으로 흐르는 푸른 대하천",
                waypoints = radialWaypoints(pi / 3f, startR = 54_800f, endR = OUTER_COAST_RADIUS + 420f, phase = -1.1f),
                meanderAmp = 225f, meanderFreq = 4.3f, meanderPhase = -0.6f, baseHalfWidth = 178f,
                bridgeTs = floatArrayOf(), millTs = floatArrayOf(), accentHex = 0xFF32BEB4, rngSeed = 94547, baseSeed = 72001
            ),
            ExpandedRiverSpec(
                id = "river_dn_out_ssw",
                nameKo = "남서 외해 버들강",
                subtitleKo = "남서 호박 산맥 발원 · 남서 바깥 대양으로 흐르는 비옥한 강",
                waypoints = radialWaypoints(pi * 2f / 3f, startR = 54_800f, endR = OUTER_COAST_RADIUS + 420f, phase = 0.5f),
                meanderAmp = 225f, meanderFreq = 4.5f, meanderPhase = 1.2f, baseHalfWidth = 178f,
                bridgeTs = floatArrayOf(), millTs = floatArrayOf(), accentHex = 0xFF389BD0, rngSeed = 94601, baseSeed = 72101
            ),
            ExpandedRiverSpec(
                id = "river_dn_out_nnw",
                nameKo = "북서 외해 왕관강",
                subtitleKo = "북서 왕관 산맥 발원 · 북서 바깥 대양으로 흐르는 수정 대하천",
                waypoints = radialWaypoints(-pi * 2f / 3f, startR = 54_800f, endR = OUTER_COAST_RADIUS + 420f, phase = -0.6f),
                meanderAmp = 225f, meanderFreq = 4.4f, meanderPhase = -1.4f, baseHalfWidth = 178f,
                bridgeTs = floatArrayOf(), millTs = floatArrayOf(), accentHex = 0xFF3E9FD4, rngSeed = 94647, baseSeed = 72201
            )
        )
    }

    /** 16 Scenic Emerald Inland Lakes (8 Inner-Ring Terrace + 8 Outer-Ring Terrace around the giant donut). */
    fun buildLakes(): List<ExpandedLakeSpec> {
        val namesIn = arrayOf(
            "동부 내환 비취 호수", "남동 내환 진주 호수", "남부 내환 왕도 호수", "남서 내환 호박 호수",
            "서부 내환 은빛 호수", "북서 내환 침엽 호수", "북부 내환 왕관 호수", "북동 내환 햇살 호수"
        )
        val namesOut = arrayOf(
            "동부 외환 청옥 호수", "남동 외환 라벤더 호수", "남부 외환 곡창 호수", "남서 외환 달빛 호수",
            "서부 외환 화강 호수", "북서 외환 숲 호수", "북부 외환 설수 호수", "북동 외환 수정 호수"
        )
        val list = ArrayList<ExpandedLakeSpec>(16)
        for (i in 0 until 8) {
            val angIn = ((i * 45.0) + 12.0) * PI / 180.0
            val rIn = 39_200f
            list.add(
                ExpandedLakeSpec(
                    id = "lake_dn_in_$i",
                    nameKo = namesIn[i],
                    subtitleKo = "도넛 내환 온대 평원 수정 호수 · 나무 낚시 부두 · 나룻배",
                    x = (cos(angIn) * rIn).toFloat(),
                    z = (sin(angIn) * rIn).toFloat(),
                    rx = 590f, rz = 415f,
                    rot = (angIn + 0.35).toFloat(),
                    pierAngle = (angIn + PI).toFloat(),
                    wobblePhase = 1.1f + i * 0.9f,
                    accentHex = if (i % 2 == 0) 0xFF2FB8B2 else 0xFF32BEB4,
                    rngSeed = 95101 + i * 47,
                    baseSeed = 73101 + i * 100
                )
            )
            val angOut = ((i * 45.0) + 33.0) * PI / 180.0
            val rOut = 64_200f
            list.add(
                ExpandedLakeSpec(
                    id = "lake_dn_out_$i",
                    nameKo = namesOut[i],
                    subtitleKo = "도넛 외환 해안 구릉 에메랄드 대호수 · 보트하우스 · 선착장",
                    x = (cos(angOut) * rOut).toFloat(),
                    z = (sin(angOut) * rOut).toFloat(),
                    rx = 640f, rz = 445f,
                    rot = (angOut - 0.32).toFloat(),
                    pierAngle = angOut.toFloat(),
                    wobblePhase = 2.4f + i * 0.85f,
                    accentHex = if (i % 2 == 0) 0xFF2CB4B0 else 0xFF30B8B4,
                    rngSeed = 95501 + i * 47,
                    baseSeed = 74101 + i * 100
                )
            )
        }
        return list
    }

    /** 8 Sector Boxes covering 100% of the ultra-large donut ring landmass for dense forests, iron mines & quarries. */
    val outerZoneBoxes: Array<SupercontinentSpec.ZoneBox> = arrayOf(
        SupercontinentSpec.ZoneBox("dn_n", "도넛 북부 대평원", -46_000f, 46_000f, -77_000f, -28_000f),
        SupercontinentSpec.ZoneBox("dn_s", "도넛 남부 왕도 평원", -46_000f, 46_000f, 28_000f, 77_000f),
        SupercontinentSpec.ZoneBox("dn_w", "도넛 서부 화강 대평원", -77_000f, -28_000f, -46_000f, 46_000f),
        SupercontinentSpec.ZoneBox("dn_e", "도넛 동부 비취 대평원", 28_000f, 77_000f, -46_000f, 46_000f),
        SupercontinentSpec.ZoneBox("dn_nw", "도넛 북서 고원", -72_000f, -22_000f, -72_000f, -22_000f),
        SupercontinentSpec.ZoneBox("dn_ne", "도넛 북동 알프스", 22_000f, 72_000f, -72_000f, -22_000f),
        SupercontinentSpec.ZoneBox("dn_sw", "도넛 남서 곡창", -72_000f, -22_000f, 22_000f, 72_000f),
        SupercontinentSpec.ZoneBox("dn_se", "도넛 남동 화원", 22_000f, 72_000f, 22_000f, 72_000f)
    )

    /**
     * 24 Half-Timbered Anno 1800 Cities across the ultra-large donut ring:
     * - 8 Inner-Sea Coastal Ports (encircling the Inner Circular Sea)
     * - 8 Mid-Ring Provincial Capitals (in the fertile valley passes along the ring spine)
     * - 8 Outer-Ocean Harbors (lining the surrounding Outer Ocean coast)
     */
    val donutCities: List<DonutCity> by lazy {
        val list = ArrayList<DonutCity>(24)
        val innerDefs = arrayOf(
            Triple("city_dn_in_s", "도넛 남부 왕립 내해항", 90.0),
            Triple("city_dn_in_se", "남동 진주 내해항", 45.0),
            Triple("city_dn_in_e", "동부 비취 내해항", 0.0),
            Triple("city_dn_in_ne", "북동 햇살 내해항", -45.0),
            Triple("city_dn_in_n", "북부 왕관 내해항", -90.0),
            Triple("city_dn_in_nw", "북서 침엽 내해항", -135.0),
            Triple("city_dn_in_w", "서부 황금 내해항", 180.0),
            Triple("city_dn_in_sw", "남서 버들 내해항", 135.0)
        )
        for ((idx, d) in innerDefs.withIndex()) {
            val rad = d.third * PI / 180.0
            val r = if (idx == 0) 29_200f else (innerRadiusAt(rad.toFloat()) + 1_850f)
            val x = if (idx == 0) SPAWN_X else (cos(rad) * r).toFloat()
            val z = if (idx == 0) SPAWN_Z else (sin(rad) * r).toFloat()
            list.add(
                DonutCity(
                    id = d.first,
                    nameKo = d.second,
                    x = x, z = z,
                    scale = if (idx == 0) 4.5f else 4.0f,
                    houses = if (idx == 0) 16 else 13,
                    isCoastalPort = true
                )
            )
        }
        val midDefs = arrayOf(
            Triple("city_dn_mid_s", "남부 대환상 영지", 90.0),
            Triple("city_dn_mid_se", "남동 구릉 성읍", 45.0),
            Triple("city_dn_mid_e", "동부 비취 성읍", 0.0),
            Triple("city_dn_mid_ne", "북동 햇살 성읍", -45.0),
            Triple("city_dn_mid_n", "북부 고원 영지", -90.0),
            Triple("city_dn_mid_nw", "북서 삼림 성읍", -135.0),
            Triple("city_dn_mid_w", "서부 대초원 영지", 180.0),
            Triple("city_dn_mid_sw", "남서 목초 성읍", 135.0)
        )
        for (d in midDefs) {
            val rad = d.third * PI / 180.0
            val r = 51_500f
            list.add(
                DonutCity(
                    id = d.first,
                    nameKo = d.second,
                    x = (cos(rad) * r).toFloat(),
                    z = (sin(rad) * r).toFloat(),
                    scale = 4.0f,
                    houses = 14,
                    isCoastalPort = false
                )
            )
        }
        val outerDefs = arrayOf(
            Triple("city_dn_out_s", "남부 대양 외항", 90.0),
            Triple("city_dn_out_se", "남동 산호 외항", 45.0),
            Triple("city_dn_out_e", "동부 대양 외항", 0.0),
            Triple("city_dn_out_ne", "북동 피오르드 외항", -45.0),
            Triple("city_dn_out_n", "북부 극해 외항", -90.0),
            Triple("city_dn_out_nw", "북서 등대 외항", -135.0),
            Triple("city_dn_out_w", "서부 대양 외항", 180.0),
            Triple("city_dn_out_sw", "남서 황금 외항", 135.0)
        )
        for (d in outerDefs) {
            val rad = d.third * PI / 180.0
            val r = outerRadiusAt(rad.toFloat()) - 2_600f
            list.add(
                DonutCity(
                    id = d.first,
                    nameKo = d.second,
                    x = (cos(rad) * r).toFloat(),
                    z = (sin(rad) * r).toFloat(),
                    scale = 4.1f,
                    houses = 14,
                    isCoastalPort = true
                )
            )
        }
        list
    }

    /** 24 Sunlit Flower Meadows distributed across the inner, mid, and outer belts of the giant donut ring. */
    val outerFlowerPrefs: Array<Triple<String, String, FloatArray>> by lazy {
        val list = ArrayList<Triple<String, String, FloatArray>>(24)
        val sectorNames = arrayOf("동부", "남동부", "남부", "남서부", "서부", "북서부", "북부", "북동부")
        val beltNames = arrayOf("내해 꽃지대", "대초원 야생화 지대", "외해 해안 꽃밭")
        val radii = floatArrayOf(34_200f, 47_600f, 68_400f)
        val angleOffsets = doubleArrayOf(8.0, -10.0, 14.0)
        for (s in 0 until 8) {
            for (b in 0 until 3) {
                val deg = s * 45.0 + angleOffsets[b]
                val rad = deg * PI / 180.0
                val r = radii[b]
                list.add(
                    Triple(
                        "flower_dn_${s}_$b",
                        "도넛 ${sectorNames[s]} ${beltNames[b]}",
                        floatArrayOf((cos(rad) * r).toFloat(), (sin(rad) * r).toFloat(), 96f)
                    )
                )
            }
        }
        list.toTypedArray()
    }

    /** 12 Inland Mudflats across both inner and outer river terraces of the giant donut. */
    val outerMudflatPrefs: Array<Triple<String, String, Triple<FloatArray, WorldGeography.MudflatStyle, Boolean>>> by lazy {
        val list = ArrayList<Triple<String, String, Triple<FloatArray, WorldGeography.MudflatStyle, Boolean>>>(12)
        val styles = arrayOf(
            WorldGeography.MudflatStyle.ALLUVIAL_MARSH,
            WorldGeography.MudflatStyle.CLAY_BOG,
            WorldGeography.MudflatStyle.PEAT_FEN
        )
        for (i in 0 until 12) {
            val deg = i * 30.0 + 15.0
            val rad = deg * PI / 180.0
            val r = if (i % 2 == 0) 36_800f else 66_400f
            val label = if (i % 2 == 0) "내환 강변 습지 진흙지대" else "외환 연안 범람원 진흙지대"
            list.add(
                Triple(
                    "mudflat_dn_$i",
                    "도넛 ${i + 1}구역 $label",
                    Triple(
                        floatArrayOf((cos(rad) * r).toFloat(), (sin(rad) * r).toFloat(), 98f, 76f, (i * 0.27f) - 1.5f),
                        styles[i % styles.size],
                        i % 2 == 0
                    )
                )
            )
        }
        list.toTypedArray()
    }

    /** 24 Natural River Sandbars (2 per river across all 12 inward & outward rivers). */
    val outerSandbarDefs: List<SupercontinentSpec.SandbarDef> by lazy {
        val riverIds = arrayOf(
            "river_dn_in_north" to "북부 내해강",
            "river_dn_in_south" to "남부 왕도 내해강",
            "river_dn_in_ene" to "동북 비취 내해강",
            "river_dn_in_ese" to "동남 진주 내해강",
            "river_dn_in_wsw" to "서남 호박 내해강",
            "river_dn_in_wnw" to "서북 침엽 내해강",
            "river_dn_out_east" to "동부 외해강",
            "river_dn_out_west" to "서부 외해강",
            "river_dn_out_nne" to "북동 외해강",
            "river_dn_out_sse" to "남동 외해강",
            "river_dn_out_ssw" to "남서 외해강",
            "river_dn_out_nnw" to "북서 외해강"
        )
        val out = ArrayList<SupercontinentSpec.SandbarDef>(24)
        for ((idx, pair) in riverIds.withIndex()) {
            val (rid, rName) = pair
            out.add(
                SupercontinentSpec.SandbarDef(
                    "sb_dn_${idx}_a", "$rName 중류 모래톱", "$rName 물굽이 옆 황금 모래사장",
                    rid, 0.35f, if (idx % 2 == 0) 1f else -1f, 380f, 194f, 7701 + idx * 2
                )
            )
            out.add(
                SupercontinentSpec.SandbarDef(
                    "sb_dn_${idx}_b", "$rName 하구 백사장", "$rName 바다 합류부 고운 강변 백사장",
                    rid, 0.68f, if (idx % 2 == 0) -1f else 1f, 390f, 198f, 7702 + idx * 2
                )
            )
        }
        out
    }

    fun regionNameAt(x: Float, z: Float, mask: Float): String {
        val r = hypot(x, z)
        if (mask <= 0f) {
            return if (r < MID_RING_RADIUS) {
                if (r < INNER_SEA_RADIUS * 0.55f) "도넛 중앙 내해 (심해)" else "도넛 중앙 내해 (연안)"
            } else {
                val ang = atan2(z, x)
                val deg = Math.toDegrees(ang.toDouble()).toFloat()
                when {
                    deg in -45f..45f -> "도넛 동부 외해 (대양)"
                    deg in 45f..135f -> "도넛 남부 외해 (대양)"
                    deg >= 135f || deg < -135f -> "도넛 서부 외해 (대양)"
                    else -> "도넛 북부 외해 (대양)"
                }
            }
        }
        val beltPrefix = when {
            r < 42_000f -> "내해"
            r > 62_000f -> "외해"
            else -> "고원"
        }
        val ang = atan2(z, x)
        val deg = Math.toDegrees(ang.toDouble()).toFloat()
        return when {
            deg in -22.5f..22.5f -> "도넛 동부 $beltPrefix 대평원"
            deg in 22.5f..67.5f -> "도넛 남동 $beltPrefix 화원"
            deg in 67.5f..112.5f -> "도넛 남부 $beltPrefix 왕도"
            deg in 112.5f..157.5f -> "도넛 남서 $beltPrefix 곡창"
            deg >= 157.5f || deg < -157.5f -> "도넛 서부 $beltPrefix 대평원"
            deg in -157.5f..-112.5f -> "도넛 북서 $beltPrefix 삼림"
            deg in -112.5f..-67.5f -> "도넛 북부 $beltPrefix 왕관"
            else -> "도넛 북동 $beltPrefix 알프스"
        }
    }
}
