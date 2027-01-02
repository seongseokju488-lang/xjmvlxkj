package com.example.anno3d

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sin

enum class WorldMapMode(val id: String) {
    NINE_CONTINENTS("nine_continents"),
    SUPERCONTINENT("supercontinent"),
    REAL_EARTH("real_earth"),
    CENTRAL_SEA("central_sea"),
    FOUR_CONTINENTS("four_continents"),
    DONUT_CONTINENT("donut_continent")
}

/**
 * Geographic definitions for the "단일 초대륙" (Unified Supercontinent) map mode.
 *
 * Expanded to ~10x the combined landmass area of all 9 continents (~7,040M sq units;
 * linear span ~118,000u x ~88,000u inside a 228,000 x 176,400 world canvas) as ONE continuous,
 * organically sculpted supercontinent centered on the locked Anno 1800 Royal Village (r <= 720).
 * Rendered with the exact same high-resolution terrain tiers, shaders, and lush sunlit temperate
 * Anno-1800 graphics as the locked heartland, populated with every user-requested terrain & landmark.
 */
internal object SupercontinentSpec {

    data class Lobe(
        val cx: Float,
        val cz: Float,
        val rx: Float,
        val rz: Float,
        val strength: Float,
        val rot: Float
    ) {
        val cosR: Float = cos(rot)
        val sinR: Float = sin(rot)
        val invRx: Float = 1f / rx
        val invRz: Float = 1f / rz
        val boundR: Float = max(rx, rz) * 1.90f
    }

    data class BayCarve(
        val cx: Float,
        val cz: Float,
        val rx: Float,
        val rz: Float,
        val depth: Float,
        val decay: Float = 1.45f
    )

    data class ZoneBox(
        val idPrefix: String,
        val labelKo: String,
        val minX: Float,
        val maxX: Float,
        val minZ: Float,
        val maxZ: Float
    )

    data class SandbarDef(
        val id: String,
        val nameKo: String,
        val subtitleKo: String,
        val riverId: String,
        val prefT: Float,
        val prefSide: Float,
        val rxAlong: Float,
        val rzAcross: Float,
        val seed: Int
    )

    // Linear scale factor for 10x area expansion (sqrt(10) ≈ 3.1623)
    const val FEATURE_SCALE = 3.1623f

    // Calibrated so total landmass area equals ~10.0x all 9 continents combined (~7,040M sq units)
    private const val LAND_SCALE = 0.912f * FEATURE_SCALE // ~2.884f

    val lobes: Array<Lobe> = arrayOf(
        // Broad central heartland shield seamlessly embracing Aurelia
        Lobe(0f, 150f * LAND_SCALE, 12600f * LAND_SCALE, 9900f * LAND_SCALE, 1.18f, 0.05f),
        // Western Highlands Wing & Far-West Peninsula
        Lobe(-11200f * LAND_SCALE, -1500f * LAND_SCALE, 7400f * LAND_SCALE, 6100f * LAND_SCALE, 1.10f, -0.16f),
        Lobe(-16800f * LAND_SCALE, 2400f * LAND_SCALE, 5200f * LAND_SCALE, 4500f * LAND_SCALE, 1.05f, 0.22f),
        Lobe(-10600f * LAND_SCALE, -7900f * LAND_SCALE, 6400f * LAND_SCALE, 4800f * LAND_SCALE, 1.07f, -0.24f),
        // Northern Royal Plateau
        Lobe(-500f * LAND_SCALE, -9400f * LAND_SCALE, 8400f * LAND_SCALE, 5000f * LAND_SCALE, 1.09f, 0.06f),
        // Northeast Sun Peninsula
        Lobe(10900f * LAND_SCALE, -8100f * LAND_SCALE, 6600f * LAND_SCALE, 4900f * LAND_SCALE, 1.07f, 0.20f),
        // Eastern Emerald Wing & Far-East Horn
        Lobe(11800f * LAND_SCALE, -500f * LAND_SCALE, 7500f * LAND_SCALE, 6200f * LAND_SCALE, 1.10f, 0.12f),
        Lobe(17200f * LAND_SCALE, 3100f * LAND_SCALE, 5100f * LAND_SCALE, 4300f * LAND_SCALE, 1.04f, -0.20f),
        // Southeast Grand Peninsula
        Lobe(10600f * LAND_SCALE, 7900f * LAND_SCALE, 6500f * LAND_SCALE, 5000f * LAND_SCALE, 1.07f, -0.16f),
        // Southern Fertile Basin
        Lobe(400f * LAND_SCALE, 9300f * LAND_SCALE, 8500f * LAND_SCALE, 5100f * LAND_SCALE, 1.09f, -0.05f),
        // Southwest Amber Cape
        Lobe(-10400f * LAND_SCALE, 8100f * LAND_SCALE, 6400f * LAND_SCALE, 4900f * LAND_SCALE, 1.06f, 0.18f)
    )

    // Organic coastal bays & gulfs sculpting natural peninsulas without splitting the supercontinent
    val coastalBays: Array<BayCarve> = arrayOf(
        BayCarve(-17600f * LAND_SCALE, -5400f * LAND_SCALE, 2900f * LAND_SCALE, 2400f * LAND_SCALE, 0.72f),
        BayCarve(18200f * LAND_SCALE, -5200f * LAND_SCALE, 2900f * LAND_SCALE, 2350f * LAND_SCALE, 0.72f),
        BayCarve(-6200f * LAND_SCALE, -14200f * LAND_SCALE, 2800f * LAND_SCALE, 2200f * LAND_SCALE, 0.68f),
        BayCarve(6400f * LAND_SCALE, 14000f * LAND_SCALE, 2850f * LAND_SCALE, 2250f * LAND_SCALE, 0.68f),
        BayCarve(-16200f * LAND_SCALE, 9800f * LAND_SCALE, 2600f * LAND_SCALE, 2100f * LAND_SCALE, 0.64f),
        BayCarve(16400f * LAND_SCALE, 10200f * LAND_SCALE, 2650f * LAND_SCALE, 2150f * LAND_SCALE, 0.64f)
    )

    fun evalField(wx: Float, wz: Float): Float {
        var best = 0f
        var sum = 0f
        for (i in lobes.indices) {
            val b = lobes[i]
            val dx = wx - b.cx
            if (abs(dx) > b.boundR) continue
            val dz = wz - b.cz
            if (abs(dz) > b.boundR) continue
            val lx = (dx * b.cosR + dz * b.sinR) * b.invRx
            val lz = (-dx * b.sinR + dz * b.cosR) * b.invRz
            val d2 = lx * lx + lz * lz
            if (d2 < 3.42f) {
                val v = b.strength * exp(-d2 * 1.18f)
                if (v > best) best = v
                sum += v * 0.24f
            }
        }
        return best + (sum - best * 0.24f) * 0.45f
    }

    fun applyCoastalBays(wx: Float, wz: Float, mask: Float): Float {
        var m = mask
        for (bay in coastalBays) {
            val dx = (wx - bay.cx) / bay.rx
            val dz = (wz - bay.cz) / bay.rz
            val d2 = dx * dx + dz * dz
            if (d2 < 2.35f) {
                m -= exp(-d2 * bay.decay) * bay.depth
            }
        }
        return m
    }

    /**
     * Scenic temperate alpine mountain belts deep inside the 10x supercontinent,
     * with broad river passes so all 16 rivers wind smoothly from highlands to the sea.
     */
    fun outerAlpineBelt(x: Float, z: Float): Float {
        val s = FEATURE_SCALE
        var belt = 0f
        // 1. North Crown Range (around z = -25900, with pass near x = -700 for North Great River)
        val nZ = -8200f * s
        if (abs(z - nZ) < 2800f && x in (-9200f * s)..(9200f * s)) {
            val d = z - nZ
            val pass = 1f - 0.94f * exp(-((x + 700f) * (x + 700f)) / (2600f * 2600f))
            val b = exp(-(d * d) / (1150f * 1150f)) *
                smoothstep(-9200f * s, -6400f * s, x) * (1f - smoothstep(6400f * s, 9200f * s, x)) * pass
            belt = max(belt, b * 0.92f)
        }
        // 2. West Granite Spine (around x = -35400, with pass near z = -600 for West Great River)
        val wX = -11200f * s
        if (abs(x - wX) < 2800f && z in (-6800f * s)..(6800f * s)) {
            val d = x - wX
            val pass = 1f - 0.94f * exp(-((z + 600f) * (z + 600f)) / (2600f * 2600f))
            val b = exp(-(d * d) / (1150f * 1150f)) *
                smoothstep(-6800f * s, -4400f * s, z) * (1f - smoothstep(4400f * s, 6800f * s, z)) * pass
            belt = max(belt, b * 0.90f)
        }
        // 3. East Emerald Peaks (around x = +36700, with pass near z = -200 for East Great River)
        val eX = 11600f * s
        if (abs(x - eX) < 2800f && z in (-6800f * s)..(6800f * s)) {
            val d = x - eX
            val pass = 1f - 0.94f * exp(-((z + 200f) * (z + 200f)) / (2600f * 2600f))
            val b = exp(-(d * d) / (1150f * 1150f)) *
                smoothstep(-6800f * s, -4400f * s, z) * (1f - smoothstep(4400f * s, 6800f * s, z)) * pass
            belt = max(belt, b * 0.90f)
        }
        // 4. South Highland Ridge (around z = +27200, with pass near x = -200 for South Great River)
        val sZ = 8600f * s
        if (abs(z - sZ) < 2800f && x in (-9000f * s)..(9000f * s)) {
            val d = z - sZ
            val pass = 1f - 0.94f * exp(-((x + 200f) * (x + 200f)) / (2600f * 2600f))
            val b = exp(-(d * d) / (1150f * 1150f)) *
                smoothstep(-9000f * s, -6200f * s, x) * (1f - smoothstep(6200f * s, 9000f * s, x)) * pass
            belt = max(belt, b * 0.88f)
        }
        // 5. Mid-ring gentle scenic ridges halfway out (~13,500u from center) for dramatic relief between Aurelia & outer provinces
        if (abs(z - (-13200f)) < 1900f && x in -14000f..14000f) {
            val d = z + 13200f
            val pass = 1f - 0.94f * exp(-((x + 600f) * (x + 600f)) / (2200f * 2200f))
            val b = exp(-(d * d) / (760f * 760f)) *
                smoothstep(-14000f, -9500f, x) * (1f - smoothstep(9500f, 14000f, x)) * pass
            belt = max(belt, b * 0.72f)
        }
        if (abs(z - 13800f) < 1900f && x in -14000f..14000f) {
            val d = z - 13800f
            val pass = 1f - 0.94f * exp(-((x + 300f) * (x + 300f)) / (2200f * 2200f))
            val b = exp(-(d * d) / (760f * 760f)) *
                smoothstep(-14000f, -9500f, x) * (1f - smoothstep(9500f, 14000f, x)) * pass
            belt = max(belt, b * 0.72f)
        }
        return belt
    }

    private fun smoothstep(e0: Float, e1: Float, v: Float): Float {
        val t = ((v - e0) / (e1 - e0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    private fun scaledWaypoints(vararg pts: Pair<Float, Float>): Array<FloatArray> =
        Array(pts.size) { i -> floatArrayOf(pts[i].first * FEATURE_SCALE, pts[i].second * FEATURE_SCALE) }

    /**
     * 16 Grand Supercontinent Rivers:
     * - 1..4: Exact Aurelia 4 cardinal inner rivers (preserves Trading Post, Harbor, Shipyard & central sandbars!)
     * - 5..8: Seamless lower reaches extending all 4 cardinal rivers across the 10x supercontinent to its N/E/S/W ocean shores
     * - 9..16: 8 sweeping provincial rivers winding across NW, NE, SW, SE, Far-West & Far-East provinces
     */
    fun buildRivers(): List<ExpandedRiverSpec> = listOf(
        // 1-4: Inner 4 cardinal rivers (identical waypoints to Aurelia heartland)
        ExpandedRiverSpec(
            id = "river_north_sea",
            nameKo = "북부 대하천 (상류)",
            subtitleKo = "중앙 산 입구 발원 · 초대륙 북부 대평원으로 이어지는 대하천 상류",
            waypoints = arrayOf(
                floatArrayOf(180f, -1320f), floatArrayOf(220f, -1680f), floatArrayOf(-140f, -1960f),
                floatArrayOf(-1080f, -2140f), floatArrayOf(-1180f, -2760f), floatArrayOf(-260f, -3120f),
                floatArrayOf(520f, -3460f), floatArrayOf(80f, -3960f), floatArrayOf(-380f, -4480f),
                floatArrayOf(-220f, -5050f)
            ),
            meanderAmp = 76f, meanderFreq = 4.2f, meanderPhase = 0.6f, baseHalfWidth = 112f,
            bridgeTs = floatArrayOf(), millTs = floatArrayOf(), accentHex = 0xFF3E9FD4, rngSeed = 82101, baseSeed = 45101
        ),
        ExpandedRiverSpec(
            id = "river_east_sea",
            nameKo = "동부 대하천 (상류)",
            subtitleKo = "중앙 산 입구 발원 · 초대륙 동부 비취 평원으로 이어지는 대하천 상류",
            waypoints = arrayOf(
                floatArrayOf(1350f, -880f), floatArrayOf(1740f, -1040f), floatArrayOf(2060f, -720f),
                floatArrayOf(2360f, -360f), floatArrayOf(2880f, -220f), floatArrayOf(3340f, 380f),
                floatArrayOf(4160f, 640f), floatArrayOf(4860f, 120f), floatArrayOf(5340f, -360f),
                floatArrayOf(5880f, -80f), floatArrayOf(6550f, -220f)
            ),
            meanderAmp = 82f, meanderFreq = 4.4f, meanderPhase = 1.4f, baseHalfWidth = 116f,
            bridgeTs = floatArrayOf(), millTs = floatArrayOf(), accentHex = 0xFF3C9CD2, rngSeed = 82147, baseSeed = 45301
        ),
        ExpandedRiverSpec(
            id = "river_south_sea",
            nameKo = "남부 대하천 (상류)",
            subtitleKo = "중앙 산 입구 발원 · 왕립 항구·조선소·무역소를 지나 남부 분지로 흐르는 대하천",
            waypoints = arrayOf(
                floatArrayOf(660f, -455f), floatArrayOf(1080f, -220f), floatArrayOf(1320f, 360f),
                floatArrayOf(840f, 940f), floatArrayOf(160f, 920f), floatArrayOf(-680f, 1280f),
                floatArrayOf(-620f, 1980f), floatArrayOf(-440f, 2680f), floatArrayOf(200f, 3280f),
                floatArrayOf(-220f, 3980f), floatArrayOf(160f, 4520f), floatArrayOf(-80f, 5100f)
            ),
            meanderAmp = 74f, meanderFreq = 4.5f, meanderPhase = -0.8f, baseHalfWidth = 112f,
            bridgeTs = floatArrayOf(), millTs = floatArrayOf(), accentHex = 0xFF389BD0, rngSeed = 82193, baseSeed = 45501
        ),
        ExpandedRiverSpec(
            id = "river_west_sea",
            nameKo = "서부 대하천 (상류)",
            subtitleKo = "중앙 산 입구 발원 · 초대륙 서부 구릉으로 이어지는 대하천 상류",
            waypoints = arrayOf(
                floatArrayOf(-1150f, -810f), floatArrayOf(-1540f, -860f), floatArrayOf(-1920f, -1260f),
                floatArrayOf(-2580f, -1280f), floatArrayOf(-2980f, -520f), floatArrayOf(-3440f, -120f),
                floatArrayOf(-3960f, -640f), floatArrayOf(-4760f, -720f), floatArrayOf(-5380f, -220f),
                floatArrayOf(-6550f, -420f)
            ),
            meanderAmp = 80f, meanderFreq = 4.3f, meanderPhase = 2.2f, baseHalfWidth = 116f,
            bridgeTs = floatArrayOf(), millTs = floatArrayOf(), accentHex = 0xFF3A9AD0, rngSeed = 82241, baseSeed = 45701
        ),
        // 5-8: Seamless lower reaches extending all 4 cardinal rivers to the 10x supercontinent's true ocean shore!
        ExpandedRiverSpec(
            id = "river_sc_north_lower",
            nameKo = "북부 왕관 대하천",
            subtitleKo = "북부 대하천을 이어받아 북부 왕관 고원을 지나 북해로 흐르는 장대한 대하천",
            waypoints = arrayOf(
                floatArrayOf(-220f, -4950f), floatArrayOf(-680f, -11800f), floatArrayOf(-520f, -19500f),
                floatArrayOf(-720f, -26400f), floatArrayOf(480f, -34200f), floatArrayOf(-420f, -43000f),
                floatArrayOf(220f, -53500f)
            ),
            meanderAmp = 220f, meanderFreq = 4.2f, meanderPhase = 0.9f, baseHalfWidth = 152f,
            bridgeTs = floatArrayOf(), millTs = floatArrayOf(), accentHex = 0xFF3E9FD4, rngSeed = 94101, baseSeed = 54101
        ),
        ExpandedRiverSpec(
            id = "river_sc_east_lower",
            nameKo = "동부 비취 대하천",
            subtitleKo = "동부 대하천을 이어받아 비취 산맥 협곡을 지나 동해로 흐르는 대하천",
            waypoints = arrayOf(
                floatArrayOf(6450f, -210f), floatArrayOf(14800f, -960f), floatArrayOf(24600f, -380f),
                floatArrayOf(36400f, -220f), floatArrayOf(46800f, 780f), floatArrayOf(57200f, -340f),
                floatArrayOf(68500f, 380f)
            ),
            meanderAmp = 230f, meanderFreq = 4.4f, meanderPhase = 1.6f, baseHalfWidth = 156f,
            bridgeTs = floatArrayOf(), millTs = floatArrayOf(), accentHex = 0xFF3C9CD2, rngSeed = 94147, baseSeed = 54201
        ),
        ExpandedRiverSpec(
            id = "river_sc_south_lower",
            nameKo = "남부 풍요 대하천",
            subtitleKo = "남부 대하천을 이어받아 남부 풍요 분지를 가로질러 남해로 흐르는 대하천",
            waypoints = arrayOf(
                floatArrayOf(-80f, 5000f), floatArrayOf(-480f, 12400f), floatArrayOf(-260f, 20200f),
                floatArrayOf(-180f, 27600f), floatArrayOf(680f, 35800f), floatArrayOf(-420f, 44400f),
                floatArrayOf(260f, 54200f)
            ),
            meanderAmp = 220f, meanderFreq = 4.3f, meanderPhase = -0.6f, baseHalfWidth = 156f,
            bridgeTs = floatArrayOf(), millTs = floatArrayOf(), accentHex = 0xFF389BD0, rngSeed = 94193, baseSeed = 54301
        ),
        ExpandedRiverSpec(
            id = "river_sc_west_lower",
            nameKo = "서부 화강암 대하천",
            subtitleKo = "서부 대하천을 이어받아 서부 화강암 산맥을 지나 서해로 흐르는 대하천",
            waypoints = arrayOf(
                floatArrayOf(-6450f, -410f), floatArrayOf(-14800f, -640f), floatArrayOf(-24600f, -480f),
                floatArrayOf(-35600f, -620f), floatArrayOf(-46200f, 520f), floatArrayOf(-56800f, -380f),
                floatArrayOf(-68500f, 240f)
            ),
            meanderAmp = 230f, meanderFreq = 4.1f, meanderPhase = 2.0f, baseHalfWidth = 156f,
            bridgeTs = floatArrayOf(), millTs = floatArrayOf(), accentHex = 0xFF3A9AD0, rngSeed = 94241, baseSeed = 54401
        ),
        // 9-16: 8 Grand Outer Provincial Rivers across every corner of the 10x Supercontinent!
        ExpandedRiverSpec(
            id = "river_sc_nw",
            nameKo = "북서 반도 대하천",
            subtitleKo = "서부 화강암 산맥 북단 발원 · 북서 초원 반도를 가로질러 바다로 흐르는 맑은 강",
            waypoints = scaledWaypoints(
                -7600f to -5400f, -9200f to -6800f, -11200f to -8400f,
                -13200f to -10100f, -15200f to -11800f, -17400f to -13400f
            ),
            meanderAmp = 200f, meanderFreq = 4.0f, meanderPhase = 0.7f, baseHalfWidth = 146f,
            bridgeTs = floatArrayOf(), millTs = floatArrayOf(), accentHex = 0xFF3E9FD4, rngSeed = 94301, baseSeed = 54501
        ),
        ExpandedRiverSpec(
            id = "river_sc_ne",
            nameKo = "북동 태양 대하천",
            subtitleKo = "북부 왕관 고원 동단 발원 · 북동 구릉과 대초원을 지나 북동 해안으로 흐르는 강",
            waypoints = scaledWaypoints(
                7400f to -5200f, 9200f to -6700f, 11200f to -8200f,
                13300f to -9800f, 15400f to -11500f, 17800f to -13200f
            ),
            meanderAmp = 205f, meanderFreq = 4.1f, meanderPhase = 1.3f, baseHalfWidth = 146f,
            bridgeTs = floatArrayOf(), millTs = floatArrayOf(), accentHex = 0xFF3C9CD2, rngSeed = 94347, baseSeed = 54601
        ),
        ExpandedRiverSpec(
            id = "river_sc_sw",
            nameKo = "남서 호박 대하천",
            subtitleKo = "서부 산맥 남단 발원 · 남서 호박 곶의 숲과 초원을 가로지르는 대하천",
            waypoints = scaledWaypoints(
                -7200f to 5200f, -8900f to 6600f, -10800f to 8200f,
                -12800f to 9800f, -14900f to 11400f, -17200f to 13200f
            ),
            meanderAmp = 200f, meanderFreq = 4.2f, meanderPhase = -1.1f, baseHalfWidth = 146f,
            bridgeTs = floatArrayOf(), millTs = floatArrayOf(), accentHex = 0xFF389BD0, rngSeed = 94401, baseSeed = 54701
        ),
        ExpandedRiverSpec(
            id = "river_sc_se",
            nameKo = "남동 비취 대하천",
            subtitleKo = "동부 비취 산맥 남단 발원 · 남동 대반도를 가로질러 남동 해안으로 흐르는 대하천",
            waypoints = scaledWaypoints(
                7200f to 5100f, 9000f to 6500f, 10900f to 8100f,
                12900f to 9700f, 15000f to 11300f, 17400f to 13100f
            ),
            meanderAmp = 205f, meanderFreq = 4.0f, meanderPhase = 2.3f, baseHalfWidth = 148f,
            bridgeTs = floatArrayOf(), millTs = floatArrayOf(), accentHex = 0xFF32BEB4, rngSeed = 94447, baseSeed = 54801
        ),
        ExpandedRiverSpec(
            id = "river_sc_far_west",
            nameKo = "서끝 곶 강",
            subtitleKo = "서부 평원 발원 · 서쪽 끝 반도를 가로질러 외해로 흐르는 강",
            waypoints = scaledWaypoints(
                -13200f to 2400f, -15200f to 2900f, -17200f to 3400f,
                -19400f to 3900f, -21800f to 4600f
            ),
            meanderAmp = 185f, meanderFreq = 3.8f, meanderPhase = 0.4f, baseHalfWidth = 140f,
            bridgeTs = floatArrayOf(), millTs = floatArrayOf(), accentHex = 0xFF3A9AD0, rngSeed = 94501, baseSeed = 54901
        ),
        ExpandedRiverSpec(
            id = "river_sc_far_east",
            nameKo = "동끝 항만 강",
            subtitleKo = "동부 평원 발원 · 동쪽 끝 반도를 가로질러 동부 대양으로 흐르는 강",
            waypoints = scaledWaypoints(
                13400f to 2800f, 15400f to 3300f, 17400f to 3900f,
                19600f to 4400f, 22200f to 5000f
            ),
            meanderAmp = 185f, meanderFreq = 3.9f, meanderPhase = 1.9f, baseHalfWidth = 140f,
            bridgeTs = floatArrayOf(), millTs = floatArrayOf(), accentHex = 0xFF3C9CD2, rngSeed = 94547, baseSeed = 55001
        ),
        ExpandedRiverSpec(
            id = "river_sc_north_wing",
            nameKo = "북부 초원 강",
            subtitleKo = "북부 고원 동측 발원 · 북동 해안 만으로 흐르는 청정 초원 강",
            waypoints = scaledWaypoints(
                3800f to -7200f, 4600f to -9100f, 5200f to -11100f,
                5800f to -13200f, 6400f to -15600f
            ),
            meanderAmp = 180f, meanderFreq = 3.8f, meanderPhase = -0.5f, baseHalfWidth = 138f,
            bridgeTs = floatArrayOf(), millTs = floatArrayOf(), accentHex = 0xFF3E9FD4, rngSeed = 94601, baseSeed = 55101
        ),
        ExpandedRiverSpec(
            id = "river_sc_south_wing",
            nameKo = "남부 초원 강",
            subtitleKo = "남부 분지 서측 발원 · 남서 해안으로 흐르는 완만한 평원 강",
            waypoints = scaledWaypoints(
                -3800f to 7100f, -4600f to 9000f, -5200f to 11000f,
                -5800f to 13200f, -6400f to 15600f
            ),
            meanderAmp = 180f, meanderFreq = 3.7f, meanderPhase = 1.1f, baseHalfWidth = 138f,
            bridgeTs = floatArrayOf(), millTs = floatArrayOf(), accentHex = 0xFF389BD0, rngSeed = 94647, baseSeed = 55201
        )
    )

    /** 20 Scenic Lakes across the 10x unified supercontinent (6 inner Aurelia + 14 outer supercontinent lakes). */
    fun buildLakes(): List<ExpandedLakeSpec> = listOf(
        // 1-6: Inner Aurelia lakes (100% preserved)
        ExpandedLakeSpec("lake_nw_silver", "북서 은빛 호수", "북서 고원 수정 호수 · 나무 낚시 부두 · 나룻배", -2520f, -2420f, 250f, 180f, 0.35f, 0.85f, 0.9f, 0xFF2FB8B2, 88101, 48101),
        ExpandedLakeSpec("lake_ne_crystal", "북동 수정 호수", "북동 계곡 맑은 호수 · 나무 부두 · 보트하우스", 2820f, -2680f, 240f, 175f, -0.40f, 2.25f, 2.0f, 0xFF2CB4B0, 88147, 48301),
        ExpandedLakeSpec("lake_east_jade", "동부 비취 호수", "동부 평원 에메랄드 호수 · 선착장 · 갈대숲", 2120f, 540f, 235f, 170f, 0.25f, -2.45f, 3.1f, 0xFF32BEB4, 88193, 48501),
        ExpandedLakeSpec("lake_se_sapphire", "남동 청옥 호수", "남동 구릉 청옥 호수 · 나무 선착장 · 호반 오두막 · 나룻배", 2480f, 2760f, 260f, 185f, -0.30f, -1.95f, 4.2f, 0xFF2AAEB2, 88241, 48701),
        ExpandedLakeSpec("lake_sw_mist", "남서 안개 호수", "남서 대평원 잔잔한 호수 · 나무 부두 · 갈대 호반 · 나룻배", -3340f, 1920f, 260f, 182f, 0.45f, -0.65f, 5.3f, 0xFF2EB6B0, 88289, 48901),
        ExpandedLakeSpec("lake_west_moon", "서부 달빛 호수", "서부 구릉 초승달 호수 · 나무 선착장 · 보트하우스 · 나룻배", -2550f, 420f, 220f, 158f, -0.25f, 0.45f, 2.6f, 0xFF30B8B4, 88337, 49101),
        // 7-20: 14 Grand Supercontinent Inland Lakes spanning the 10x landmass
        ExpandedLakeSpec("lake_sc_n_west", "북부 왕관 호수", "북부 왕관 고원 서측의 맑은 거울 호수 · 참나무 호반 · 선착장", -3400f * FEATURE_SCALE, -10400f * FEATURE_SCALE, 460f, 325f, 0.28f, 0.70f, 1.2f, 0xFF2FB8B2, 95101, 56101),
        ExpandedLakeSpec("lake_sc_n_east", "북부 수정 대호수", "북부 고원 동측의 광활한 수정 호수 · 보트하우스 · 나룻배", 2600f * FEATURE_SCALE, -10600f * FEATURE_SCALE, 450f, 320f, -0.32f, 2.15f, 2.5f, 0xFF2CB4B0, 95147, 56201),
        ExpandedLakeSpec("lake_sc_nw_crown", "북서 침엽수 호수", "북서 반도 전나무 숲에 둘러싸인 푸른 호수 · 나무 부두", -10200f * FEATURE_SCALE, -9400f * FEATURE_SCALE, 435f, 310f, 0.36f, -1.20f, 3.3f, 0xFF32BEB4, 95201, 56301),
        ExpandedLakeSpec("lake_sc_ne_sun", "북동 햇살 호수", "북동 태양 반도의 따스한 호수 · 갈대숲 · 선착장", 10400f * FEATURE_SCALE, -9200f * FEATURE_SCALE, 435f, 310f, -0.26f, 1.45f, 4.1f, 0xFF2FB8B2, 95247, 56401),
        ExpandedLakeSpec("lake_sc_w_high", "서부 화강암 호수", "서부 산맥 기슭의 에메랄드 산정 호수 · 나무 낚시 부두", -8800f * FEATURE_SCALE, -2600f * FEATURE_SCALE, 430f, 305f, 0.22f, 0.45f, 1.9f, 0xFF2EB6B0, 95301, 56501),
        ExpandedLakeSpec("lake_sc_w_meadow", "서부 초원 대호수", "서부 대평원의 너른 청옥 호수 · 보트하우스 · 나룻배", -14200f * FEATURE_SCALE, -1800f * FEATURE_SCALE, 470f, 335f, -0.34f, -2.10f, 2.8f, 0xFF30B8B4, 95347, 56601),
        ExpandedLakeSpec("lake_sc_fw_cape", "서끝 만 호수", "서쪽 끝 반도 내륙의 잔잔한 호수 · 나무 선착장", -16600f * FEATURE_SCALE, 1400f * FEATURE_SCALE, 415f, 292f, 0.30f, 0.90f, 3.7f, 0xFF2FB8B2, 95401, 56701),
        ExpandedLakeSpec("lake_sc_e_jade", "동부 대비취 호수", "동부 비취 평원의 맑은 에메랄드 대호수 · 보트하우스 · 나룻배", 8800f * FEATURE_SCALE, 2600f * FEATURE_SCALE, 450f, 320f, -0.28f, -1.75f, 4.5f, 0xFF32BEB4, 95447, 56801),
        ExpandedLakeSpec("lake_sc_e_valley", "동부 계곡 호수", "동부 산맥 너머 계곡의 깊은 청록 호수 · 나무 부두", 14400f * FEATURE_SCALE, -2200f * FEATURE_SCALE, 465f, 328f, 0.34f, 1.95f, 5.2f, 0xFF2CB4B0, 95501, 56901),
        ExpandedLakeSpec("lake_sc_fe_horn", "동끝 항만 호수", "동쪽 끝 반도의 온화한 해안 인접 호수 · 선착장", 16800f * FEATURE_SCALE, 1600f * FEATURE_SCALE, 405f, 288f, -0.22f, -0.85f, 1.6f, 0xFF2AAEB2, 95547, 57001),
        ExpandedLakeSpec("lake_sc_sw_amber", "남서 호박 호수", "남서 호박 곶 초원의 잔잔한 호수 · 갈대 호반 · 나룻배", -10400f * FEATURE_SCALE, 6400f * FEATURE_SCALE, 445f, 312f, 0.40f, 2.30f, 2.9f, 0xFF2EB6B0, 95601, 57101),
        ExpandedLakeSpec("lake_sc_se_bay", "남동 청옥 대호수", "남동 대반도 구릉의 투명한 청옥 호수 · 보트하우스", 10600f * FEATURE_SCALE, 6200f * FEATURE_SCALE, 445f, 312f, -0.36f, -1.45f, 3.8f, 0xFF2AAEB2, 95647, 57201),
        ExpandedLakeSpec("lake_sc_s_west", "남부 풍요 호수", "남부 분지 서측의 비옥한 평원 호수 · 나무 부두 · 나룻배", -2800f * FEATURE_SCALE, 10600f * FEATURE_SCALE, 455f, 322f, 0.24f, 0.55f, 4.9f, 0xFF2FB8B2, 95701, 57301),
        ExpandedLakeSpec("lake_sc_s_east", "남부 왕실 대호수", "남부 분지 동측의 거대한 왕실 호수 · 선착장 · 보트하우스", 3400f * FEATURE_SCALE, 10200f * FEATURE_SCALE, 470f, 332f, -0.30f, -2.35f, 5.5f, 0xFF32BEB4, 95747, 57401)
    )

    val outerZoneBoxes: Array<ZoneBox> = arrayOf(
        ZoneBox("sc_n", "북부 왕관", -7800f * FEATURE_SCALE, 7800f * FEATURE_SCALE, -12400f * FEATURE_SCALE, -5600f),
        ZoneBox("sc_s", "남부 분지", -7800f * FEATURE_SCALE, 7800f * FEATURE_SCALE, 5600f, 12400f * FEATURE_SCALE),
        ZoneBox("sc_w", "서부 고원", -16800f * FEATURE_SCALE, -6600f, -5400f * FEATURE_SCALE, 5400f * FEATURE_SCALE),
        ZoneBox("sc_e", "동부 평원", 6600f, 16800f * FEATURE_SCALE, -5400f * FEATURE_SCALE, 5400f * FEATURE_SCALE),
        ZoneBox("sc_nw", "북서 반도", -14800f * FEATURE_SCALE, -6400f * FEATURE_SCALE, -11400f * FEATURE_SCALE, -5000f * FEATURE_SCALE),
        ZoneBox("sc_ne", "북동 반도", 6400f * FEATURE_SCALE, 14800f * FEATURE_SCALE, -11400f * FEATURE_SCALE, -5000f * FEATURE_SCALE),
        ZoneBox("sc_sw", "남서 곶", -14800f * FEATURE_SCALE, -6400f * FEATURE_SCALE, 5000f * FEATURE_SCALE, 11400f * FEATURE_SCALE),
        ZoneBox("sc_se", "남동 반도", 6400f * FEATURE_SCALE, 14800f * FEATURE_SCALE, 5000f * FEATURE_SCALE, 11400f * FEATURE_SCALE)
    )

    val outerFlowerPrefs: Array<Triple<String, String, FloatArray>> = arrayOf(
        Triple("flower_sc_n1", "북부 왕관 대꽃지대", floatArrayOf(-4200f * FEATURE_SCALE, -7200f * FEATURE_SCALE, 112f)),
        Triple("flower_sc_n2", "북부 고원 야생화 지대", floatArrayOf(1800f * FEATURE_SCALE, -7600f * FEATURE_SCALE, 110f)),
        Triple("flower_sc_n3", "북부 해안 꽃평원", floatArrayOf(-1600f * FEATURE_SCALE, -11400f * FEATURE_SCALE, 108f)),
        Triple("flower_sc_n4", "북동 초원 대꽃밭", floatArrayOf(5800f * FEATURE_SCALE, -8600f * FEATURE_SCALE, 106f)),
        Triple("flower_sc_nw1", "북서 반도 대꽃지대", floatArrayOf(-9200f * FEATURE_SCALE, -6600f * FEATURE_SCALE, 110f)),
        Triple("flower_sc_nw2", "북서 숲 가장자리 꽃밭", floatArrayOf(-12400f * FEATURE_SCALE, -8800f * FEATURE_SCALE, 106f)),
        Triple("flower_sc_nw3", "북서 만 야생화 언덕", floatArrayOf(-8200f * FEATURE_SCALE, -10400f * FEATURE_SCALE, 104f)),
        Triple("flower_sc_ne1", "북동 태양 대꽃지대", floatArrayOf(9400f * FEATURE_SCALE, -6400f * FEATURE_SCALE, 110f)),
        Triple("flower_sc_ne2", "북동 구릉 꽃평원", floatArrayOf(12600f * FEATURE_SCALE, -8400f * FEATURE_SCALE, 106f)),
        Triple("flower_sc_ne3", "북동 해안 들꽃 지대", floatArrayOf(8600f * FEATURE_SCALE, -10400f * FEATURE_SCALE, 104f)),
        Triple("flower_sc_w1", "서부 고원 대꽃지대", floatArrayOf(-8200f * FEATURE_SCALE, -2200f * FEATURE_SCALE, 112f)),
        Triple("flower_sc_w2", "서부 초원 왕립 꽃밭", floatArrayOf(-9600f * FEATURE_SCALE, 2400f * FEATURE_SCALE, 110f)),
        Triple("flower_sc_w3", "서부 대평원 꽃지대", floatArrayOf(-13600f * FEATURE_SCALE, 600f * FEATURE_SCALE, 108f)),
        Triple("flower_sc_w4", "서끝 곶 야생화 지대", floatArrayOf(-16000f * FEATURE_SCALE, 2600f * FEATURE_SCALE, 104f)),
        Triple("flower_sc_e1", "동부 비취 대꽃지대", floatArrayOf(8400f * FEATURE_SCALE, -2200f * FEATURE_SCALE, 112f)),
        Triple("flower_sc_e2", "동부 평원 왕립 꽃밭", floatArrayOf(9600f * FEATURE_SCALE, 2600f * FEATURE_SCALE, 110f)),
        Triple("flower_sc_e3", "동부 계곡 대꽃평원", floatArrayOf(13800f * FEATURE_SCALE, 400f * FEATURE_SCALE, 108f)),
        Triple("flower_sc_e4", "동끝 항만 야생화 지대", floatArrayOf(16200f * FEATURE_SCALE, 2800f * FEATURE_SCALE, 104f)),
        Triple("flower_sc_sw1", "남서 호박 대꽃지대", floatArrayOf(-8800f * FEATURE_SCALE, 6200f * FEATURE_SCALE, 110f)),
        Triple("flower_sc_sw2", "남서 초원 들꽃 평원", floatArrayOf(-12200f * FEATURE_SCALE, 8600f * FEATURE_SCALE, 106f)),
        Triple("flower_sc_sw3", "남서 해안 꽃지대", floatArrayOf(-8200f * FEATURE_SCALE, 10400f * FEATURE_SCALE, 104f)),
        Triple("flower_sc_se1", "남동 비취 대꽃지대", floatArrayOf(8800f * FEATURE_SCALE, 6200f * FEATURE_SCALE, 110f)),
        Triple("flower_sc_se2", "남동 구릉 들꽃 평원", floatArrayOf(12200f * FEATURE_SCALE, 8600f * FEATURE_SCALE, 106f)),
        Triple("flower_sc_se3", "남동 만 야생화 지대", floatArrayOf(8200f * FEATURE_SCALE, 10200f * FEATURE_SCALE, 104f)),
        Triple("flower_sc_s1", "남부 풍요 대꽃지대", floatArrayOf(-3800f * FEATURE_SCALE, 7200f * FEATURE_SCALE, 112f)),
        Triple("flower_sc_s2", "남부 중앙 왕립 꽃밭", floatArrayOf(2400f * FEATURE_SCALE, 7400f * FEATURE_SCALE, 112f)),
        Triple("flower_sc_s3", "남부 분지 대꽃평원", floatArrayOf(-1400f * FEATURE_SCALE, 11400f * FEATURE_SCALE, 108f)),
        Triple("flower_sc_s4", "남부 해안 꽃지대", floatArrayOf(4200f * FEATURE_SCALE, 11200f * FEATURE_SCALE, 106f))
    )

    val outerMudflatPrefs: Array<Triple<String, String, Triple<FloatArray, WorldGeography.MudflatStyle, Boolean>>> = arrayOf(
        Triple("mudflat_sc_n", "북부 왕관 습지 진흙지대", Triple(floatArrayOf(-2400f * FEATURE_SCALE, -7200f * FEATURE_SCALE, 118f, 90f, 0.25f), WorldGeography.MudflatStyle.ALLUVIAL_MARSH, true)),
        Triple("mudflat_sc_nw", "북서 이탄 진흙지대", Triple(floatArrayOf(-9800f * FEATURE_SCALE, -7800f * FEATURE_SCALE, 115f, 88f, -0.32f), WorldGeography.MudflatStyle.PEAT_FEN, false)),
        Triple("mudflat_sc_ne", "북동 계곡 진흙지대", Triple(floatArrayOf(9800f * FEATURE_SCALE, -7600f * FEATURE_SCALE, 115f, 88f, 0.40f), WorldGeography.MudflatStyle.CLAY_BOG, true)),
        Triple("mudflat_sc_w1", "서부 범람원 진흙지대", Triple(floatArrayOf(-8600f * FEATURE_SCALE, 1400f * FEATURE_SCALE, 120f, 92f, -0.22f), WorldGeography.MudflatStyle.ALLUVIAL_MARSH, true)),
        Triple("mudflat_sc_w2", "서끝 갯벌 진흙지대", Triple(floatArrayOf(-15200f * FEATURE_SCALE, 1200f * FEATURE_SCALE, 115f, 88f, 0.18f), WorldGeography.MudflatStyle.CLAY_BOG, false)),
        Triple("mudflat_sc_e1", "동부 비취 습지 진흙지대", Triple(floatArrayOf(8600f * FEATURE_SCALE, 1400f * FEATURE_SCALE, 120f, 92f, 0.30f), WorldGeography.MudflatStyle.ALLUVIAL_MARSH, true)),
        Triple("mudflat_sc_e2", "동끝 점토 진흙지대", Triple(floatArrayOf(15400f * FEATURE_SCALE, 1200f * FEATURE_SCALE, 115f, 88f, -0.28f), WorldGeography.MudflatStyle.CLAY_BOG, false)),
        Triple("mudflat_sc_sw", "남서 호박 늪지 진흙지대", Triple(floatArrayOf(-9800f * FEATURE_SCALE, 7600f * FEATURE_SCALE, 118f, 90f, 0.44f), WorldGeography.MudflatStyle.PEAT_FEN, true)),
        Triple("mudflat_sc_se", "남동 만 갯벌 진흙지대", Triple(floatArrayOf(9800f * FEATURE_SCALE, 7600f * FEATURE_SCALE, 118f, 90f, -0.36f), WorldGeography.MudflatStyle.COASTAL_TIDAL_FLAT, true)),
        Triple("mudflat_sc_s1", "남부 분지 점토 진흙지대", Triple(floatArrayOf(-2200f * FEATURE_SCALE, 8800f * FEATURE_SCALE, 120f, 92f, 0.16f), WorldGeography.MudflatStyle.CLAY_BOG, true)),
        Triple("mudflat_sc_s2", "남부 하류 범람원 진흙지대", Triple(floatArrayOf(2600f * FEATURE_SCALE, 11400f * FEATURE_SCALE, 115f, 88f, -0.42f), WorldGeography.MudflatStyle.ALLUVIAL_MARSH, false)),
        Triple("mudflat_sc_n2", "북부 하류 이탄 진흙지대", Triple(floatArrayOf(1800f * FEATURE_SCALE, -11200f * FEATURE_SCALE, 115f, 88f, 0.22f), WorldGeography.MudflatStyle.PEAT_FEN, false))
    )

    // 29 natural sunlit golden riverside sandbars distributed along all 12 outer supercontinent rivers!
    val outerSandbarDefs: List<SandbarDef> = listOf(
        SandbarDef("sb_sc_nl_1", "북부 왕관강 중류 모래톱", "북부 왕관 대하천 물굽이 옆 황금빛 강변 모래사장", "river_sc_north_lower", 0.28f, 1f, 380f, 192f, 7101),
        SandbarDef("sb_sc_nl_2", "북부 왕관강 하류 백사장", "북부 왕관 대하천 하류 고운 충적 강모래 지대", "river_sc_north_lower", 0.54f, -1f, 395f, 198f, 7102),
        SandbarDef("sb_sc_nl_3", "북부 왕관강 하구 모래톱", "북해로 향하는 너른 강변 모래지형 · 유목과 강자갈", "river_sc_north_lower", 0.74f, 1f, 375f, 188f, 7103),
        SandbarDef("sb_sc_el_1", "동부 비취강 중류 모래톱", "동부 비취 대하천 햇살 가득한 황금 모래톱", "river_sc_east_lower", 0.26f, -1f, 385f, 194f, 7104),
        SandbarDef("sb_sc_el_2", "동부 비취강 하류 백사장", "동부 비취 대하천 하류 너른 강변 백사장", "river_sc_east_lower", 0.52f, 1f, 400f, 200f, 7105),
        SandbarDef("sb_sc_el_3", "동부 비취강 하구 모래사장", "동해 앞바다로 이어지는 고운 강모래 지형", "river_sc_east_lower", 0.74f, -1f, 375f, 188f, 7106),
        SandbarDef("sb_sc_sl_1", "남부 풍요강 중류 모래톱", "남부 풍요 대하천 물굽이 옆 황금빛 강변 모래사장", "river_sc_south_lower", 0.28f, 1f, 385f, 194f, 7107),
        SandbarDef("sb_sc_sl_2", "남부 풍요강 하류 백사장", "남부 풍요 대하천 하류 고운 충적 모래톱", "river_sc_south_lower", 0.54f, -1f, 400f, 200f, 7108),
        SandbarDef("sb_sc_sl_3", "남부 풍요강 하구 모래지형", "남해로 이어지는 너른 강변 모래사장", "river_sc_south_lower", 0.74f, 1f, 375f, 188f, 7109),
        SandbarDef("sb_sc_wl_1", "서부 화강암강 중류 모래톱", "서부 화강암 대하천 계곡 옆 황금 강변 모래톱", "river_sc_west_lower", 0.26f, -1f, 385f, 194f, 7110),
        SandbarDef("sb_sc_wl_2", "서부 화강암강 하류 백사장", "서부 화강암 대하천 하류 따스한 강변 모래사장", "river_sc_west_lower", 0.52f, 1f, 400f, 200f, 7111),
        SandbarDef("sb_sc_wl_3", "서부 화강암강 하구 모래톱", "서해 앞바다로 흐르는 강변 충적 모래지형", "river_sc_west_lower", 0.74f, -1f, 375f, 188f, 7112),
        SandbarDef("sb_sc_nw_1", "북서 반도강 상류 모래톱", "북서 반도 대하천 상류 강변 모래사장", "river_sc_nw", 0.34f, 1f, 365f, 186f, 7113),
        SandbarDef("sb_sc_nw_2", "북서 반도강 하류 백사장", "북서 반도 대하천 하류 너른 모래톱", "river_sc_nw", 0.62f, -1f, 375f, 190f, 7114),
        SandbarDef("sb_sc_ne_1", "북동 태양강 상류 모래톱", "북동 태양 대하천 상류 황금 모래지형", "river_sc_ne", 0.34f, -1f, 365f, 186f, 7115),
        SandbarDef("sb_sc_ne_2", "북동 태양강 하류 백사장", "북동 태양 대하천 하류 고운 강변 모래사장", "river_sc_ne", 0.62f, 1f, 375f, 190f, 7116),
        SandbarDef("sb_sc_sw_1", "남서 호박강 상류 모래톱", "남서 호박 대하천 상류 황금빛 모래톱", "river_sc_sw", 0.34f, 1f, 365f, 186f, 7117),
        SandbarDef("sb_sc_sw_2", "남서 호박강 하류 백사장", "남서 호박 대하천 하류 너른 백사장", "river_sc_sw", 0.62f, -1f, 375f, 190f, 7118),
        SandbarDef("sb_sc_se_1", "남동 비취강 상류 모래톱", "남동 비취 대하천 상류 따스한 강변 모래지형", "river_sc_se", 0.34f, -1f, 365f, 186f, 7119),
        SandbarDef("sb_sc_se_2", "남동 비취강 하류 백사장", "남동 비취 대하천 하류 고운 충적 모래톱", "river_sc_se", 0.62f, 1f, 375f, 190f, 7120),
        SandbarDef("sb_sc_fw_1", "서끝 곶 강 중류 모래톱", "서쪽 끝 반도 강변의 황금 모래사장", "river_sc_far_west", 0.36f, 1f, 355f, 180f, 7121),
        SandbarDef("sb_sc_fw_2", "서끝 곶 강 하류 백사장", "서쪽 끝 반도 하류 고운 강모래 지대", "river_sc_far_west", 0.64f, -1f, 355f, 180f, 7122),
        SandbarDef("sb_sc_fe_1", "동끝 항만강 중류 모래톱", "동쪽 끝 반도 강변의 너른 황금 모래톱", "river_sc_far_east", 0.36f, -1f, 355f, 180f, 7123),
        SandbarDef("sb_sc_fe_2", "동끝 항만강 하류 백사장", "동쪽 끝 반도 하류 따스한 강변 백사장", "river_sc_far_east", 0.64f, 1f, 355f, 180f, 7124),
        SandbarDef("sb_sc_nwng_1", "북부 초원강 중류 모래톱", "북부 초원 강 굽이 옆 황금 모래사장", "river_sc_north_wing", 0.38f, 1f, 350f, 178f, 7125),
        SandbarDef("sb_sc_nwng_2", "북부 초원강 하류 백사장", "북부 초원 강 하류 고운 강변 모래톱", "river_sc_north_wing", 0.66f, -1f, 350f, 178f, 7126),
        SandbarDef("sb_sc_swng_1", "남부 초원강 중류 모래톱", "남부 초원 강 굽이 옆 따스한 모래지형", "river_sc_south_wing", 0.38f, 1f, 350f, 178f, 7127),
        SandbarDef("sb_sc_swng_2", "남부 초원강 하류 백사장", "남부 초원 강 하류 너른 충적 백사장", "river_sc_south_wing", 0.66f, -1f, 350f, 178f, 7128),
        SandbarDef("sb_sc_sl_4", "남부 풍요강 상류 모래톱", "남부 풍요 대하천 상류 햇볕 모래사장", "river_sc_south_lower", 0.16f, -1f, 360f, 182f, 7129)
    )

    fun provinceNameAt(x: Float, z: Float, mask: Float): String {
        if (mask <= 0f) return "초대륙 외해"
        if (abs(x) < 6600f && abs(z) < 5400f) return "아우렐리아 중앙 평원"
        val zCut = 5200f * FEATURE_SCALE
        val xCut = 5600f * FEATURE_SCALE
        val xFar = 14000f * FEATURE_SCALE
        return when {
            z < -zCut && x < -xCut -> "북서 반도 영지"
            z < -zCut && x > xCut -> "북동 태양 반도"
            z < -zCut -> "북부 왕관 고원"
            z > zCut && x < -xCut -> "남서 호박 곶"
            z > zCut && x > xCut -> "남동 비취 반도"
            z > zCut -> "남부 풍요 분지"
            x < -xFar -> "서끝 곶 반도"
            x > xFar -> "동끝 항만 반도"
            x < 0f -> "서부 화강암 고원"
            else -> "동부 비취 평원"
        }
    }
}
