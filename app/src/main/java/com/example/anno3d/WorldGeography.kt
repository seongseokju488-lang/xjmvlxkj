package com.example.anno3d

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Real-world terrain / biome types represented across the 10,000x expanded multi-continent world.
 */
enum class WorldBiome(val labelKo: String) {
    DEEP_OCEAN("심해 대양"),
    CORAL_REEF("연안 산호초 · 라군"),
    SANDY_BEACH("모래 해변"),
    COASTAL_CLIFF("해안 절벽 · 피오르드"),
    RIVER_LAKE("강 · 삼각주 · 호수"),
    TEMPERATE_PLAINS("온대 평원 · 초원"),
    ROLLING_HILLS("구릉지 · 계곡"),
    TEMPERATE_FOREST("온대 활엽수림"),
    BOREAL_TAIGA("침엽수림 · 타이가"),
    TROPICAL_RAINFOREST("열대우림 · 정글"),
    SAVANNA("사바나 · 스텝"),
    WETLAND_MARSH("습지 · 맹그로브 늪지"),
    DESERT_DUNES("사막 · 사구"),
    DESERT_OASIS("사막 오아시스"),
    CANYON_MESA("협곡 · 붉은 메사"),
    HIGH_PLATEAU("고원 · 고산 초지"),
    ALPINE_MOUNTAIN("만년설 산맥"),
    VOLCANO_CALDERA("화산 · 용암 칼데라"),
    ARCTIC_TUNDRA("극지 툰드라"),
    GLACIER_ICE("빙하 · 극지 만년빙")
}

data class WorldLandmarkPoint(
    val id: String,
    val nameKo: String,
    val subtitleKo: String,
    val x: Float,
    val z: Float,
    val viewDistance: Float,
    val accentHex: Long
)

data class TerrainSample(
    val height: Float,
    val biome: WorldBiome,
    val r: Float,
    val g: Float,
    val b: Float,
    val roughness: Float,
    val lavaGlow: Float,
    val waterDepth: Float,
    val rockWeight: Float = 0f,
    val sandSnowWeight: Float = 0f
)

/**
 * Deterministic 10,000x Expanded Multi-Continent World Geography.
 *
 * Original locked Anno 1800 village footprint: 144 x 124 = 17,856 sq units.
 * Expanded World footprint: 14,400 x 12,400 = 178,560,000 sq units (exact 10,000x area!).
 *
 * Comprises 5 major continents + 7 medium/small islands & archipelagos balanced across
 * all quadrants and latitudes, faithfully incorporating every real-world landform on Earth
 * while preserving a flat, seamless meadow basin at (0, 0) for the untouched Anno 1800 village.
 */
object WorldGeography {
    const val WORLD_WIDTH = 14400f
    const val WORLD_DEPTH = 12400f
    const val HALF_W = WORLD_WIDTH * 0.5f   // 7200f
    const val HALF_D = WORLD_DEPTH * 0.5f   // 6200f

    // Exact untouched village boundary (144 x 124)
    const val VILLAGE_HALF_W = 72f
    const val VILLAGE_HALF_D = 62f

    // =========================================================================
    // 6 ULTRA-PRECISION TERRAIN ZONES CONFORMING NATURALLY TO EXISTING TERRAIN
    // (Strictly outside the locked ±72 x ±62 village, suburbs & highways — ZERO dug pits!)
    // =========================================================================
    const val FOREST_X = -280f
    const val FOREST_Z = -215f
    const val FOREST_R = 98f

    const val IRON_MINE_X = -295f
    const val IRON_MINE_Z = 190f
    const val IRON_MINE_R = 88f

    const val MEADOW_X = 215f
    const val MEADOW_Z = 315f
    const val MEADOW_R = 92f

    // Placed on the gentle eastern Aurelia valley bench where natural terrain is smoothly level across the rim
    const val LAKE_X = 425f
    const val LAKE_Z = -205f
    const val LAKE_RX = 78f
    const val LAKE_RZ = 56f

    const val RIVER_MIN_X = -135f
    const val RIVER_MAX_X = 580f
    const val RIVER_BRIDGE_X = 118f
    const val RIVER_HALF_WIDTH = 13.5f

    const val QUARRY_X = 455f
    const val QUARRY_Z = 35f
    const val QUARRY_R = 94f

    // Grand Imperial Royal Palace — sited on a scenic open terrace strictly outside the locked ±72x±62 village,
    // clear of all suburbs, highways, and specialized terrain zones, framed by the Deep Forest behind it.
    const val PALACE_X = -142f
    const val PALACE_Z = -138f
    const val PALACE_HALF_W = 46f
    const val PALACE_HALF_D = 48f

    /** Deterministic sinuous center-Z of the winding Aurelia Valley River flowing smoothly into Emerald Lake. */
    fun valleyRiverCenterZ(x: Float): Float {
        val t = ((x + 120f) / 545f).coerceIn(0f, 1.45f)
        val base = -340f + (1f - exp(-t * 1.55f)) * 172f
        val distLake = abs(x - LAKE_X)
        val bend = sin((x - LAKE_X) * 0.015f) * 20f * smoothstep(32f, 120f, distLake)
        return base + bend
    }

    /** Organic normalized distance (< 1.0 = inside Emerald Lake water basin). */
    fun emeraldLakeNormDist(x: Float, z: Float): Float {
        val dx = x - LAKE_X
        val dz = z - LAKE_Z
        val ang = kotlin.math.atan2(dz, dx)
        val wobble = 1f + 0.10f * sin(ang * 3f + 0.7f) + 0.05f * cos(ang * 5f - 1.1f)
        return hypot(dx / (LAKE_RX * wobble), dz / (LAKE_RZ * wobble))
    }

    /**
     * Natural water surface elevation of Emerald Lake calibrated directly to the existing natural rim
     * so the lake sits flush in the landscape without excavating a crater pit.
     */
    val lakeWaterY: Float by lazy {
        var minRim = Float.POSITIVE_INFINITY
        var sumRim = 0f
        val samples = 16
        for (i in 0 until samples) {
            val ang = (i.toFloat() / samples) * (PI.toFloat() * 2f)
            val wobble = 1f + 0.10f * sin(ang * 3f + 0.7f) + 0.05f * cos(ang * 5f - 1.1f)
            val rx = LAKE_X + cos(ang) * LAKE_RX * wobble * 1.04f
            val rz = LAKE_Z + sin(ang) * LAKE_RZ * wobble * 1.04f
            val h = sampleBaseNaturalElevation(rx, rz)
            if (h < minRim) minRim = h
            sumRim += h
        }
        val avgRim = sumRim / samples
        // Sit just below the lowest natural shoreline rim (with a subtle blend toward avg) so water never floats above a bank
        max(1.8f, lerp(minRim - 0.55f, avgRim - 1.2f, 0.20f))
    }

    // Precomputed smoothed river surface profile hugging the existing natural terrain along valleyRiverCenterZ(x)
    private const val RIVER_PROFILE_STEPS = 72
    private val riverWaterProfile: FloatArray by lazy {
        val raw = FloatArray(RIVER_PROFILE_STEPS + 1)
        val span = RIVER_MAX_X - RIVER_MIN_X
        for (i in 0..RIVER_PROFILE_STEPS) {
            val x = RIVER_MIN_X + (i.toFloat() / RIVER_PROFILE_STEPS) * span
            val cz = valleyRiverCenterZ(x)
            val hL = sampleBaseNaturalElevation(x, cz - RIVER_HALF_WIDTH * 0.95f)
            val hC = sampleBaseNaturalElevation(x, cz)
            val hR = sampleBaseNaturalElevation(x, cz + RIVER_HALF_WIDTH * 0.95f)
            val bankLow = min(hC, min(hL, hR))
            raw[i] = max(1.6f, bankLow - 0.65f)
        }
        // Smooth profile over +/-3 samples so water surface flows smoothly without jagged kinks
        val smooth = FloatArray(RIVER_PROFILE_STEPS + 1)
        for (i in 0..RIVER_PROFILE_STEPS) {
            var acc = 0f; var w = 0f
            for (k in -3..3) {
                val j = (i + k).coerceIn(0, RIVER_PROFILE_STEPS)
                val wt = 4f - abs(k)
                acc += raw[j] * wt; w += wt
            }
            val x = RIVER_MIN_X + (i.toFloat() / RIVER_PROFILE_STEPS) * span
            val lakeBlend = 1f - smoothstep(LAKE_RX * 0.78f, LAKE_RX * 1.55f, abs(x - LAKE_X))
            smooth[i] = lerp(acc / w, lakeWaterY, lakeBlend)
        }
        smooth
    }

    /** Exact natural water surface elevation at any point inside Emerald Lake or the Aurelia Valley River. */
    fun inlandWaterYAt(x: Float, z: Float): Float {
        val lakeNorm = emeraldLakeNormDist(x, z)
        if (lakeNorm < 1.08f) return lakeWaterY
        val t = (((x - RIVER_MIN_X) / (RIVER_MAX_X - RIVER_MIN_X)) * RIVER_PROFILE_STEPS).coerceIn(0f, RIVER_PROFILE_STEPS.toFloat())
        val i0 = floor(t).toInt().coerceIn(0, RIVER_PROFILE_STEPS - 1)
        val frac = t - i0
        val riverY = riverWaterProfile[i0] + (riverWaterProfile[i0 + 1] - riverWaterProfile[i0]) * frac
        if (lakeNorm < 1.45f) {
            val b = smoothstep(1.08f, 1.45f, lakeNorm)
            return lerp(lakeWaterY, riverY, b)
        }
        return riverY
    }

    /**
     * Returns true ONLY where outer random borderland trees must stay clear:
     * submerged lake/river channels and tight structural footprints (cabin, mine yard,
     * meadow glade, quarry crane yard, pier, bridge, watermill).
     * Leaves all outer zone perimeters open so existing map trees interweave naturally
     * with ZERO circular empty moat!
     */
    fun isInsideSpecializedTerrainZone(x: Float, z: Float): Boolean {
        if (emeraldLakeNormDist(x, z) < 1.09f) return true
        if (x in (RIVER_MIN_X - 8f)..(RIVER_MAX_X + 8f) && abs(z - valleyRiverCenterZ(x)) < RIVER_HALF_WIDTH + 6.5f) return true
        // Tight structural clearings only
        if (hypot(x - (FOREST_X + 6f), z - (FOREST_Z + 5f)) < 21f) return true
        if (hypot(x - IRON_MINE_X, z - IRON_MINE_Z) < 42f) return true
        if (hypot(x - MEADOW_X, z - MEADOW_Z) < 46f) return true
        if (hypot(x - QUARRY_X, z - QUARRY_Z) < 44f) return true
        if (hypot(x - (LAKE_X - 60f), z - (LAKE_Z + 40f)) < 25f) return true
        if (hypot(x - RIVER_BRIDGE_X, z - valleyRiverCenterZ(RIVER_BRIDGE_X)) < 26f) return true
        if (hypot(x - 76f, z - (valleyRiverCenterZ(76f) + 17f)) < 18f) return true
        // Royal Palace & manicured Versailles parterre garden perimeter
        if (abs(x - PALACE_X) < PALACE_HALF_W + 6f && abs(z - PALACE_Z) < PALACE_HALF_D + 6f) return true
        return false
    }

    // Key navigable destinations for the World Atlas HUD
    val landmarks: List<WorldLandmarkPoint> = listOf(
        WorldLandmarkPoint("village", "아노 마을", "중앙 왕관 대륙 · 온대 평원", 2.5f, 8.5f, 102f, 0xFFE5C17B),
        WorldLandmarkPoint("royal_palace", "황실 왕궁", "바로크 대궁전 · 황금 돔 · 분수 정원", PALACE_X, PALACE_Z + 8f, 122f, 0xFFF2C94C),
        WorldLandmarkPoint("forest", "깊은 숲", "참나무·전나무 원시림 · 나무꾼 오두막", FOREST_X, FOREST_Z, 128f, 0xFF4B8E4B),
        WorldLandmarkPoint("iron_mine", "철광산", "적철광 갱도 · 광차 레일 · 제련소", IRON_MINE_X, IRON_MINE_Z, 126f, 0xFFB85D3B),
        WorldLandmarkPoint("meadow", "야생화 초원", "바람에 흔들리는 들꽃 언덕 · 목장 울타리", MEADOW_X, MEADOW_Z, 124f, 0xFF8CC850),
        WorldLandmarkPoint("lake", "에메랄드 호수", "잔잔한 수정 호수 · 나무 부두 · 나룻배", LAKE_X - 18f, LAKE_Z + 12f, 138f, 0xFF2FB8B2),
        WorldLandmarkPoint("river", "아우렐리아 강", "굽이치는 계곡 강 · 삼중 석조 아치교 · 물레방아", RIVER_BRIDGE_X - 10f, valleyRiverCenterZ(RIVER_BRIDGE_X), 124f, 0xFF3E9FD4),
        WorldLandmarkPoint("stone_quarry", "화강암 석산", "계단식 화강암 절벽 · 채석장 기중기", QUARRY_X - 12f, QUARRY_Z + 8f, 140f, 0xFFB2B8BE),
        WorldLandmarkPoint("world_all", "전체 대륙", "10,000배 다대륙 세계 조망", 0f, 0f, 12800f, 0xFF7CB8D9),
        WorldLandmarkPoint("aurelia", "아우렐리아", "온대 평원 · 계곡 · 대하 삼각주 · 설산", 280f, -260f, 3400f, 0xFF88B866),
        WorldLandmarkPoint("nordheim", "노르드하임", "피오르드 · 타이가 · 툰드라 · 빙하", -4150f, -3350f, 3200f, 0xFFB8DCE8),
        WorldLandmarkPoint("solaris", "솔라리스", "붉은 협곡 · 메사 · 고원 · 지구대 호수", 4150f, -3050f, 3200f, 0xFFD98B5A),
        WorldLandmarkPoint("saharania", "사하라니아", "대사막 사구 · 오아시스 · 사바나", -4150f, 2950f, 3200f, 0xFFE5C06E),
        WorldLandmarkPoint("verdantia", "베르단티아", "열대우림 · 맹그로브 습지 · 호수", 4100f, 2850f, 3200f, 0xFF4CA86B),
        WorldLandmarkPoint("ignis", "이그니스 화산섬", "활화산 · 용암 칼데라 · 현무암 절벽", -2450f, 350f, 1550f, 0xFFEF6C3B),
        WorldLandmarkPoint("pelagia", "펠라기아 산호군도", "산호 환초 · 에메랄드 라군 · 백사장", 2520f, 720f, 1650f, 0xFF39C4BD),
        WorldLandmarkPoint("polar_north", "북극 빙산군도", "만년빙 빙붕 · 표류 빙산", 520f, -4950f, 1900f, 0xFFD6F1FA),
        WorldLandmarkPoint("polar_south", "남극 빙하대륙", "남극 만년빙 · 빙하 설봉", -280f, 5150f, 2100f, 0xFFC5E5F5)
    )

    private class LandBlob(
        val cx: Float, val cz: Float,
        val rx: Float, val rz: Float,
        val strength: Float,
        rot: Float = 0f
    ) {
        val cosR: Float = cos(rot)
        val sinR: Float = sin(rot)
        val invRx: Float = 1f / rx
        val invRz: Float = 1f / rz
        // Beyond 1.85 * max(rx, rz), d2 > 3.42 so exp contribution is skipped
        val boundR: Float = max(rx, rz) * 1.90f
    }

    // Balanced multi-continent + archipelago landmass layout across all 4 quadrants & poles
    private val landBlobs = arrayOf(
        // 1. Central Crown Continent — Aurelia (hosts untouched Anno 1800 village at 0,0)
        LandBlob(0f, 0f, 1620f, 1280f, 1.08f, 0.12f),
        LandBlob(-920f, -540f, 1020f, 780f, 0.92f, -0.22f),
        LandBlob(1060f, 360f, 960f, 760f, 0.88f, 0.25f),
        LandBlob(520f, -860f, 920f, 620f, 0.96f, -0.15f),

        // 2. Northwest Glacial Continent — Nordheim (Fjords, Taiga, Tundra, Glaciers, Alpine Peaks)
        LandBlob(-4250f, -3450f, 1780f, 1340f, 1.12f, -0.18f),
        LandBlob(-5350f, -2650f, 1020f, 880f, 0.92f, 0.30f),
        LandBlob(-3000f, -4300f, 1140f, 840f, 0.98f, -0.25f),

        // 3. Northeast Canyon & Plateau Continent — Solaris (Grand Canyons, Red Mesas, High Plateaus, Rift Lake)
        LandBlob(4250f, -3100f, 1840f, 1380f, 1.12f, 0.14f),
        LandBlob(5450f, -2350f, 1040f, 860f, 0.94f, -0.28f),
        LandBlob(3150f, -4250f, 1120f, 820f, 0.92f, 0.20f),

        // 4. Southwest Desert & Savanna Continent — Saharania (Erg Dunes, Oasis, Savanna, River Delta)
        LandBlob(-4200f, 3050f, 1880f, 1380f, 1.12f, 0.16f),
        LandBlob(-5450f, 2350f, 1040f, 840f, 0.90f, -0.22f),
        LandBlob(-3050f, 4150f, 1160f, 820f, 0.92f, 0.24f),

        // 5. Southeast Rainforest & Wetland Continent — Verdantia (Jungle, Marshes, Mangroves, Lakes, Reefs)
        LandBlob(4150f, 2950f, 1860f, 1380f, 1.10f, -0.16f),
        LandBlob(5450f, 2250f, 1020f, 840f, 0.90f, 0.25f),
        LandBlob(3100f, 4150f, 1120f, 820f, 0.92f, -0.22f),

        // 6. Medium & Small Islands / Archipelagos balancing all sea lanes:
        // Ignis Volcanic Caldera Island (West-Center Sea)
        LandBlob(-2450f, 350f, 620f, 540f, 1.06f, 0.20f),
        // Pelagia Coral Atoll Archipelago (East-Center Sea — 3 ring/cay islets)
        LandBlob(2520f, 720f, 520f, 480f, 0.78f, -0.15f),
        LandBlob(2980f, 260f, 300f, 260f, 0.72f, 0.35f),
        LandBlob(2180f, 1260f, 270f, 250f, 0.70f, -0.30f),
        // Northern Polar Iceberg Archipelago
        LandBlob(520f, -4950f, 1180f, 640f, 1.02f, 0.08f),
        LandBlob(-760f, -5250f, 580f, 420f, 0.86f, -0.20f),
        // Austral Southern Polar Ice Continent / Shelf
        LandBlob(-280f, 5150f, 1520f, 700f, 1.08f, -0.06f),
        LandBlob(1320f, 5300f, 660f, 430f, 0.88f, 0.14f),
        // Western Fjord Isles
        LandBlob(-6120f, -380f, 560f, 720f, 0.96f, 0.12f),
        LandBlob(-5680f, 480f, 340f, 310f, 0.80f, -0.25f),
        // Eastern Twin Volcanic & Jungle Isles
        LandBlob(6050f, -340f, 560f, 620f, 0.96f, -0.18f),
        LandBlob(5750f, 520f, 360f, 320f, 0.84f, 0.22f),
        // Southern Savanna & Wetland Stepping-Stone Island
        LandBlob(-1450f, 3680f, 560f, 460f, 0.88f, 0.18f)
    )

    // Floating polar icebergs (positions + scales for 3D sculpted sea ice)
    val polarIcebergs: Array<FloatArray> by lazy {
        val rng = FastRng(88421)
        val list = ArrayList<FloatArray>(48)
        for (i in 0 until 48) {
            val north = i < 26
            val x = (rng.nextFloat() - 0.5f) * 12600f
            val z = if (north) -4100f - rng.nextFloat() * 1850f else 4250f + rng.nextFloat() * 1700f
            val baseMask = continentMask(x, z)
            if (baseMask < -0.04f) {
                val radius = 55f + rng.nextFloat() * 115f
                val height = 22f + rng.nextFloat() * 56f
                list.add(floatArrayOf(x, z, radius, height, rng.nextFloat() * 6.283f))
            }
        }
        list.toTypedArray()
    }

    // Fast deterministic 2D value noise & FBM
    private fun hash2(ix: Int, iz: Int): Float {
        var n = ix * 374761393 + iz * 668265263
        n = (n xor (n ushr 13)) * 1274126177
        return ((n xor (n ushr 16)) ushr 8).toFloat() / 16777216f
    }

    private fun smooth(t: Float): Float = t * t * (3f - 2f * t)

    fun noise2(x: Float, z: Float): Float {
        val ix = floor(x).toInt()
        val iz = floor(z).toInt()
        val fx = smooth(x - ix)
        val fz = smooth(z - iz)
        val v00 = hash2(ix, iz)
        val v10 = hash2(ix + 1, iz)
        val v01 = hash2(ix, iz + 1)
        val v11 = hash2(ix + 1, iz + 1)
        val a = v00 + (v10 - v00) * fx
        val b = v01 + (v11 - v01) * fx
        return a + (b - a) * fz
    }

    fun fbm(x: Float, z: Float, octaves: Int = 4): Float {
        var sum = 0f
        var amp = 0.5f
        var freq = 1f
        var norm = 0f
        for (i in 0 until octaves) {
            sum += noise2(x * freq, z * freq) * amp
            norm += amp
            freq *= 2.04f
            amp *= 0.5f
        }
        return sum / norm
    }

    fun ridgedFbm(x: Float, z: Float, octaves: Int = 4): Float {
        var sum = 0f
        var amp = 0.5f
        var freq = 1f
        var norm = 0f
        for (i in 0 until octaves) {
            val n = 1f - abs(noise2(x * freq, z * freq) * 2f - 1f)
            sum += (n * n) * amp
            norm += amp
            freq *= 2.08f
            amp *= 0.5f
        }
        return sum / norm
    }

    private fun smoothstep(e0: Float, e1: Float, x: Float): Float {
        val t = if (e0 < e1) {
            ((x - e0) / (e1 - e0)).coerceIn(0f, 1f)
        } else if (e0 > e1) {
            ((e0 - x) / (e0 - e1)).coerceIn(0f, 1f)
        } else {
            if (x >= e0) 1f else 0f
        }
        return t * t * (3f - 2f * t)
    }

    /**
     * Signed continental landmass mask:
     * > 0 => above sea level (land)
     * < 0 => below sea level (ocean/lagoon)
     */
    fun continentMask(x: Float, z: Float): Float {
        // Domain-warped organic coastlines (natural peninsulas, bays, fjords)
        val wx = x + (fbm(x * 0.00048f + 11.3f, z * 0.00048f - 4.7f, 3) - 0.5f) * 920f
        val wz = z + (fbm(x * 0.00048f - 8.1f, z * 0.00048f + 15.2f, 3) - 0.5f) * 920f

        var field = 0f
        for (blob in landBlobs) {
            val dx = wx - blob.cx
            if (abs(dx) > blob.boundR) continue
            val dz = wz - blob.cz
            if (abs(dz) > blob.boundR) continue
            val rx = (dx * blob.cosR + dz * blob.sinR) * blob.invRx
            val rz = (-dx * blob.sinR + dz * blob.cosR) * blob.invRz
            val d2 = rx * rx + rz * rz
            if (d2 < 3.4f) {
                val contrib = blob.strength * exp(-d2 * 1.15f)
                field = max(field, contrib) + min(field, contrib) * 0.24f
            }
        }

        // Fine jagged coastline detail + Nordic fjord incisions in NW continent
        val coastDetail = (fbm(x * 0.0018f + 3.1f, z * 0.0018f + 7.4f, 3) - 0.5f) * 0.26f
        var mask = field + coastDetail - 0.44f

        // Carve dramatic fjords into Nordheim (NW) & Western Fjord Isles
        if (x < -2400f && z < -1600f) {
            val fjordWave = abs(sin((x * 0.0042f + z * 0.0028f) + fbm(x * 0.002f, z * 0.002f, 2) * 3.5f))
            if (mask in -0.05f..0.28f && fjordWave < 0.24f) {
                mask -= (0.24f - fjordWave) * 0.72f
            }
        }

        // Carve Pelagia coral atoll central emerald lagoon!
        val dAtoll = hypot(x - 2520f, z - 720f)
        if (dAtoll < 250f) {
            mask -= (1f - dAtoll / 250f) * 0.58f
        }

        // Keep outer world rim gently ocean-bounded
        val edgeX = smoothstep(HALF_W - 750f, HALF_W - 80f, abs(x))
        val edgeZ = smoothstep(HALF_D - 700f, HALF_D - 80f, abs(z))
        mask -= max(edgeX, edgeZ) * 0.95f

        // Guarantee solid green heartland around the untouched Anno 1800 village!
        val distVill = hypot(x, z)
        if (distVill < 480f) {
            val protect = 1f - smoothstep(140f, 480f, distVill)
            mask = max(mask, 0.48f * protect)
        }
        return mask
    }

    /**
     * Evaluates the untouched natural Aurelia valley elevation before any local water/zone features,
     * used to seat Emerald Lake and the winding Aurelia River flush with the existing terrain.
     */
    private fun sampleBaseNaturalElevation(x: Float, z: Float): Float {
        val dxV = max(0f, abs(x) - VILLAGE_HALF_W)
        val dzV = max(0f, abs(z) - VILLAGE_HALF_D)
        val distOutsideVillage = hypot(dxV, dzV)
        if (distOutsideVillage <= 0.01f) return -0.06f

        val mask = continentMask(x, z)
        if (mask <= 0f) return -(mask * -195f).coerceIn(1.5f, 160f)
        val nMacro = fbm(x * 0.00075f + 2.3f, z * 0.00075f - 6.1f, 4)
        val nDetail = fbm(x * 0.0032f - 5.4f, z * 0.0032f + 9.2f, 3)
        val ridge = ridgedFbm(x * 0.0011f + 4.2f, z * 0.0011f - 3.3f, 4)
        val inland = smoothstep(0.0f, 0.42f, mask)
        var elev = mask * 76f + inland * nMacro * 55f + inland * (nDetail - 0.5f) * 18f
        val alpineBeltAurelia = exp(-((z - (-740f)) * (z - (-740f))) / (420f * 420f)) *
            smoothstep(-1350f, -350f, x) * (1f - smoothstep(550f, 1550f, x))
        elev += inland * alpineBeltAurelia * (0.45f + 0.85f * ridge) * 360f
        if (distOutsideVillage < 360f) {
            val blend = smoothstep(0f, 360f, distOutsideVillage)
            val edgeLift = smoothstep(0f, 14f, distOutsideVillage)
            val apronH = lerp(-0.04f, 0.0f, edgeLift)
            elev = lerp(apronH, elev, blend * blend)
        }
        return elev
    }

    /**
     * Samples complete 3D terrain elevation, biome classification, linear-ready surface color,
     * roughness, lava glow, and water depth at any world coordinate (x, z).
     */
    fun sampleTerrain(x: Float, z: Float): TerrainSample {
        // 0. Exact seamless valley cradle for the untouched Anno 1800 village (144 x 124)
        val dxV = max(0f, abs(x) - VILLAGE_HALF_W)
        val dzV = max(0f, abs(z) - VILLAGE_HALF_D)
        val distOutsideVillage = hypot(dxV, dzV)

        val mask = continentMask(x, z)
        val nMacro = fbm(x * 0.00075f + 2.3f, z * 0.00075f - 6.1f, 4)
        val nDetail = fbm(x * 0.0032f - 5.4f, z * 0.0032f + 9.2f, 3)
        val ridge = ridgedFbm(x * 0.0011f + 4.2f, z * 0.0011f - 3.3f, 4)

        // Check special geological landmarks:
        // A. Ignis Volcano & Eastern Volcanic Island
        val dIgnis = hypot(x - (-2450f), z - 350f)
        val dEastVolc = hypot(x - 6050f, z - (-340f))

        // B. Solaris Grand Canyon & Red Rock Mesas (NE continent)
        val inSolaris = smoothstep(2300f, 3400f, x) * smoothstep(-1300f, -2100f, z)
        // C. Saharania Erg Desert & Oasis (SW continent)
        val inSaharania = smoothstep(-2200f, -3300f, x) * smoothstep(1300f, 2150f, z)
        val dOasis1 = hypot(x - (-4350f), z - 2850f)
        val dOasis2 = hypot(x - (-3480f), z - 3520f)
        // D. Verdantia Rainforest & Wetlands (SE continent)
        val inVerdantia = smoothstep(2100f, 3200f, x) * smoothstep(1200f, 2100f, z)
        // E. Nordheim Arctic/Fjord Continent (NW) & Polar Caps
        val inNordheim = smoothstep(-2100f, -3200f, x) * smoothstep(-1400f, -2300f, z)
        val polarNorth = smoothstep(-3750f, -4900f, z)
        val polarSouth = smoothstep(4200f, 5150f, z)
        val polarFactor = max(polarNorth, polarSouth)

        // F. Winding Major Rivers & Inland Lakes
        // Aurelia Great River (outer continental river beyond the inner ±600 valley to the eastern sea)
        val aureliaRiverZ = -580f + sin(x * 0.0022f) * 260f + (nMacro - 0.5f) * 140f
        val dAureliaRiver = if (x in 660f..1950f) abs(z - (aureliaRiverZ + (x - 180f) * 0.42f)) else 9999f
        // Verdantia Jungle River (Amazon-like winding river + delta)
        val verdRiverZ = 2850f + sin((x - 3000f) * 0.0026f) * 420f
        val dVerdRiver = if (x in 2500f..5650f) abs(z - verdRiverZ) else 9999f
        // Saharania Nile-like Savanna River
        val saharaRiverX = -3250f + sin(z * 0.0024f) * 280f
        val dSaharaRiver = if (z in 1800f..4500f) abs(x - saharaRiverX) else 9999f
        // Solaris Rift Lake
        val dRiftLake = hypot((x - 4550f) * 0.72f, (z - (-3350f)) * 1.25f)
        // Verdantia Inland Lake
        val dJungleLake = hypot((x - 4420f) * 0.85f, (z - 2700f) * 1.1f)

        // ---------------- UNDERWATER / OCEAN ----------------
        if (mask <= 0f) {
            val depth = (-mask * 195f).coerceIn(1.5f, 160f)
            val isTropical = (z > -400f && z < 3800f && x > 1400f) || (hypot(x - 2520f, z - 720f) < 950f)
            val isShallow = depth < 24f
            if (isShallow && isTropical) {
                val t = (depth / 24f).coerceIn(0f, 1f)
                val reefRipple = nDetail * 0.14f
                return TerrainSample(
                    height = -depth,
                    biome = WorldBiome.CORAL_REEF,
                    r = lerp(0.24f, 0.07f, t) + reefRipple * 0.35f,
                    g = lerp(0.76f, 0.36f, t) + reefRipple * 0.45f,
                    b = lerp(0.70f, 0.46f, t) + reefRipple * 0.25f,
                    roughness = 0.55f,
                    lavaGlow = 0f,
                    waterDepth = depth
                )
            }
            val t = (depth / 120f).coerceIn(0f, 1f)
            return TerrainSample(
                height = -depth,
                biome = if (depth < 22f) WorldBiome.CORAL_REEF else WorldBiome.DEEP_OCEAN,
                r = lerp(0.11f, 0.03f, t),
                g = lerp(0.32f, 0.09f, t),
                b = lerp(0.42f, 0.20f, t),
                roughness = 0.45f,
                lavaGlow = 0f,
                waterDepth = depth
            )
        }

        // ---------------- CONTINENTAL ELEVATION ----------------
        val inland = smoothstep(0.0f, 0.42f, mask)
        var elev = mask * 76f + inland * nMacro * 55f + inland * (nDetail - 0.5f) * 18f

        // Mountain belts (Alpine ridges across Aurelia North, Nordheim, Solaris East, Austral Ice)
        val alpineBeltAurelia = exp(-((z - (-740f)) * (z - (-740f))) / (420f * 420f)) * smoothstep(-1350f, -350f, x) * (1f - smoothstep(550f, 1550f, x))
        val alpineBeltNord = inNordheim * smoothstep(0.26f, 0.65f, ridge)
        val alpineBeltSolaris = inSolaris * smoothstep(0.45f, 0.80f, ridge)
        val alpineBeltVerd = inVerdantia * smoothstep(0.58f, 0.88f, ridge)
        val alpineBeltSouth = polarSouth * smoothstep(0.30f, 0.72f, ridge)
        val mountainFactor = max(
            max(alpineBeltAurelia * (0.45f + 0.85f * ridge), alpineBeltNord * 1.05f),
            max(alpineBeltSolaris * 0.95f, max(alpineBeltVerd * 0.72f, alpineBeltSouth * 0.90f))
        )
        elev += inland * mountainFactor * 360f

        // Solaris Stepped Flat-Topped Mesas & Deep Carved Grand Canyon!
        var canyonCarve = 0f
        var mesaFactor = 0f
        if (inSolaris > 0.05f && inland > 0.12f) {
            val plateauBase = inSolaris * inland * 118f
            val stepH = floor((plateauBase + nMacro * 62f) / 34f) * 34f
            mesaFactor = inSolaris * smoothstep(0.25f, 0.68f, nMacro)
            elev = lerp(elev, max(elev, stepH + 22f), inSolaris * 0.72f)
            // Grand winding canyon gorge sliced right through Solaris!
            val canyonCurve = -2850f + sin((x - 3200f) * 0.0028f) * 340f
            val dCanyon = abs(z - canyonCurve)
            if (dCanyon < 210f) {
                val cMask = (1f - smoothstep(45f, 210f, dCanyon)) * inSolaris * inland
                canyonCarve = cMask
                elev -= cMask * 95f
            }
        }

        // Saharania Wind-Sculpted Sand Dunes (Erg ridges)
        var duneMask = 0f
        if (inSaharania > 0.05f && inland > 0.08f) {
            duneMask = inSaharania * smoothstep(0.32f, 0.75f, nMacro + 0.15f)
            val duneWaves = sin(x * 0.015f + z * 0.009f + nDetail * 3.8f) * 0.5f + 0.5f
            val duneCrest = 1f - abs(duneWaves * 2f - 1f)
            elev = lerp(elev, 24f + duneCrest * 48f + nMacro * 35f, duneMask * 0.78f)
        }

        // Verdantia Lowland Wetlands & Marshes near coast & rivers
        var wetlandMask = 0f
        if (inVerdantia > 0.05f) {
            val lowMarsh = (1f - smoothstep(0.05f, 0.34f, mask)) * inVerdantia
            val riverMarsh = (1f - smoothstep(70f, 340f, dVerdRiver)) * inVerdantia
            wetlandMask = max(lowMarsh, riverMarsh)
            elev = lerp(elev, 3.8f + nDetail * 4.5f, wetlandMask * 0.80f)
        }
        // Southern stepping-stone marsh island
        val dSouthMarsh = hypot(x - (-1450f), z - 3680f)
        if (dSouthMarsh < 540f) {
            val sm = (1f - smoothstep(140f, 540f, dSouthMarsh))
            wetlandMask = max(wetlandMask, sm * 0.85f)
            elev = lerp(elev, 4.5f + nDetail * 5f, sm * 0.70f)
        }

        // Ignis & Eastern Volcano Cones + Recessed Glowing Magma Calderas!
        var volcanoFactor = 0f
        var lavaGlow = 0f
        if (dIgnis < 540f) {
            val vT = 1f - (dIgnis / 540f)
            volcanoFactor = smoothstep(0.08f, 0.65f, vT)
            val coneH = vT.pow(1.35f) * 355f + ridge * 36f * vT
            if (dIgnis < 118f) {
                // Recessed volcanic caldera crater with glowing lava lake!
                val cT = 1f - (dIgnis / 118f)
                elev = max(elev, coneH - cT * 105f)
                lavaGlow = smoothstep(0.28f, 0.78f, cT)
            } else {
                elev = max(elev, coneH)
            }
        }
        if (dEastVolc < 460f) {
            val vT = 1f - (dEastVolc / 460f)
            volcanoFactor = max(volcanoFactor, smoothstep(0.18f, 0.72f, vT))
            val coneH = vT.pow(1.4f) * 285f + ridge * 28f * vT
            if (dEastVolc < 90f) {
                val cT = 1f - (dEastVolc / 90f)
                elev = max(elev, coneH - cT * 82f)
                lavaGlow = max(lavaGlow, smoothstep(0.32f, 0.80f, cT))
            } else {
                elev = max(elev, coneH)
            }
        }

        // Carve Inland Rivers, Lakes & Desert Oases
        var isInlandWater = false
        var isOasisRim = false
        val riverDist = min(dAureliaRiver, min(dVerdRiver, dSaharaRiver))
        if (riverDist < 95f && distOutsideVillage > 160f) {
            val rT = 1f - smoothstep(26f, 95f, riverDist)
            elev = lerp(elev, -4.5f, rT)
            if (riverDist < 42f) isInlandWater = true
        }
        if (dRiftLake < 310f) {
            val lT = 1f - smoothstep(160f, 310f, dRiftLake)
            elev = lerp(elev, -6.0f, lT)
            if (dRiftLake < 210f) isInlandWater = true
        }
        if (dJungleLake < 270f) {
            val lT = 1f - smoothstep(140f, 270f, dJungleLake)
            elev = lerp(elev, -5.0f, lT)
            if (dJungleLake < 180f) isInlandWater = true
        }
        val dOasis = min(dOasis1, dOasis2)
        if (dOasis < 210f) {
            val oT = 1f - smoothstep(65f, 210f, dOasis)
            elev = lerp(elev, 1.5f, oT)
            if (dOasis < 72f) {
                elev = -3.0f
                isInlandWater = true
            } else {
                isOasisRim = true
            }
        }

        // CRITICAL: Seamlessly cradle the untouched 144x124 Anno 1800 village at (0,0)
        // Inside village bounds -> y = -0.06f (zero Z-fighting underneath untouched village ground at y=0, no drop-off cliff!)
        // Exact locked village meadow perimeter RGB (86, 103, 51) -> (0.337, 0.404, 0.200)
        if (distOutsideVillage < 360f) {
            if (distOutsideVillage <= 0.01f) {
                return TerrainSample(
                    height = -0.06f,
                    biome = WorldBiome.TEMPERATE_PLAINS,
                    r = 0.337f, g = 0.404f, b = 0.200f,
                    roughness = 0.88f, lavaGlow = 0f, waterDepth = 0f
                )
            }
            val blend = smoothstep(0f, 360f, distOutsideVillage)
            val edgeLift = smoothstep(0f, 14f, distOutsideVillage)
            val apronH = lerp(-0.04f, 0.0f, edgeLift)
            elev = lerp(apronH, elev, blend * blend)
        }

        // =========================================================================
        // 6 ULTRA-PRECISION TERRAIN ZONES — SEAMLESSLY INTEGRATED WITH EXISTING MAP
        // ZERO circular boundaries, ZERO hard color cutoffs, ZERO pit digging!
        // Computes only natural elevation conformance & smooth 0.0-based organic blend
        // weights, then blends seamlessly onto the exact existing Aurelia terrain below.
        // =========================================================================
        var zoneWaterDepth = 0f
        var zoneShoreT = 0f
        var zoneMineRockT = 0f
        var zoneMineRustVein = 0f
        var zoneMineDirtT = 0f
        var zoneQuarryRockT = 0f
        var zoneForestMossT = 0f
        var zoneMeadowWarmT = 0f

        if (distOutsideVillage > 95f && abs(x) < 660f && abs(z) < 580f) {
            // Organic multi-octave domain warp so no terrain accent ever forms a circle
            val edgeWarp = (fbm(x * 0.017f + 4.3f, z * 0.017f - 2.7f, 2) - 0.5f) * 34f
            val patchNoise = fbm(x * 0.044f - 1.9f, z * 0.044f + 3.6f, 3)

            // --- ZONE 4 & 5: EMERALD LAKE & WINDING AURELIA VALLEY RIVER ---
            val lakeNorm = emeraldLakeNormDist(x, z)
            val riverEndFade = smoothstep(RIVER_MIN_X - 20f, RIVER_MIN_X + 24f, x) *
                (1f - smoothstep(RIVER_MAX_X - 30f, RIVER_MAX_X + 16f, x))
            val riverDz = abs(z - valleyRiverCenterZ(x))
            val riverW = RIVER_HALF_WIDTH + sin(x * 0.032f) * 2.0f

            val lakeEnv = 1f - smoothstep(1.02f, 1.24f, lakeNorm)
            val riverEnv = (1f - smoothstep(riverW + 1.5f, riverW + 9.5f, riverDz)) * riverEndFade
            val waterEnv = max(lakeEnv, riverEnv)
            if (waterEnv > 0.001f) {
                val localWaterY = inlandWaterYAt(x, z)
                val lakeBedT = 1f - smoothstep(0.55f, 1.03f, lakeNorm)
                val riverBedT = (1f - smoothstep(riverW * 0.42f, riverW + 2.5f, riverDz)) * riverEndFade
                val bedMask = max(lakeBedT, riverBedT)
                if (bedMask > 0.001f) {
                    val bedDepth = if (lakeBedT >= riverBedT) 3.6f else 2.5f
                    val targetBedY = localWaterY - bedDepth * bedMask
                    elev = min(elev, lerp(elev, targetBedY, smoothstep(0f, 0.72f, bedMask)))
                }
                zoneWaterDepth = max(0f, localWaterY - elev)
                // Smoothly fades to exact 0.0 both above +1.35u and across outer waterEnv
                val rawShore = 1f - smoothstep(-0.32f, 1.35f, elev - localWaterY)
                zoneShoreT = max(smoothstep(0f, 0.25f, zoneWaterDepth), rawShore * waterEnv)
            }

            // --- ZONE 2: IRON MINE (Builds strictly UPWARD on uphill SW ridge — flat yard stays seamless grass!) ---
            val dMine = hypot(x - IRON_MINE_X, z - IRON_MINE_Z)
            val dMineW = dMine + edgeWarp * 0.75f
            if (dMineW < IRON_MINE_R + 30f) {
                val mineBlend = 1f - smoothstep(IRON_MINE_R * 0.54f, IRON_MINE_R + 30f, dMineW)
                val lx = x - IRON_MINE_X
                val lz = z - IRON_MINE_Z
                val uphillProj = (-lx * 0.707f + lz * 0.707f) + edgeWarp * 0.35f
                val ridgeMask = smoothstep(-4f, 44f, uphillProj) * (1f - smoothstep(30f, IRON_MINE_R + 6f, dMineW))
                val cragNoise = ridgedFbm(x * 0.030f + 3.1f, z * 0.030f - 2.4f, 3)
                val rawAdd = ridgeMask * (10.5f + cragNoise * 8.0f)
                val steppedAdd = if (rawAdd > 0.5f) {
                    val bench = floor(rawAdd / 3.8f) * 3.8f
                    lerp(rawAdd, bench + (rawAdd - bench) * 0.44f, 0.45f)
                } else 0f
                val addedH = steppedAdd * mineBlend
                elev += addedH
                // Expose iron-slate rock ONLY on the actual rising rocky crags, never as a flat circular disk!
                zoneMineRockT = smoothstep(0.45f, 4.6f, addedH) * smoothstep(0.18f, 0.62f, patchNoise + addedH * 0.09f)
                zoneMineRustVein = smoothstep(0.32f, 0.74f, fbm(x * 0.045f + 7.2f, z * 0.045f - 4.8f, 3))
                // Very subtle organic worn-earth dapple right under the rail yard only (smoothly reaches 0.0)
                val yardDist = hypot(lx - 4f, lz + 4f) + edgeWarp * 0.45f
                zoneMineDirtT = (1f - smoothstep(8f, 34f, yardDist)) * smoothstep(0.35f, 0.78f, patchNoise) * 0.32f
            }

            // --- ZONE 6: GRANITE STONE QUARRY (Natural hillside support behind the sheer stepped 3D granite massif) ---
            val dQuarry = hypot(x - QUARRY_X, z - QUARRY_Z)
            val dQuarryW = dQuarry + edgeWarp * 0.75f
            if (dQuarryW < QUARRY_R + 34f) {
                val qBlend = 1f - smoothstep(QUARRY_R * 0.56f, QUARRY_R + 34f, dQuarryW)
                val lx = x - QUARRY_X
                val lz = z - QUARRY_Z
                // Rise smoothly up behind the eastern quarry cliff face (u > 6); workyard (u < 6) stays 100% natural terrain!
                val cliffProj = lx * 0.82f - lz * 0.57f + edgeWarp * 0.25f
                val peakMask = smoothstep(4f, 58f, cliffProj) * (1f - smoothstep(42f, QUARRY_R + 12f, dQuarryW))
                val graniteRidge = ridgedFbm(x * 0.028f - 1.7f, z * 0.028f + 5.3f, 4)
                val addedH = peakMask * (9.5f + graniteRidge * 7.8f) * qBlend
                elev += addedH
                // Expose warm weathered granite scree ONLY under the rocky mountain ridge & cliff foot — ZERO circular border!
                val footMask = smoothstep(-4f, 22f, cliffProj) * (1f - smoothstep(38f, QUARRY_R + 4f, dQuarryW)) * qBlend
                zoneQuarryRockT = max(
                    smoothstep(0.45f, 4.5f, addedH),
                    footMask * smoothstep(0.28f, 0.72f, patchNoise) * 0.58f
                )
            }

            // --- ZONE 1: DEEP FOREST (100% preserves elevation; natural shaded mossy woodland floor strictly under dense canopy) ---
            val dForestW = hypot(x - FOREST_X, z - FOREST_Z) + edgeWarp * 1.1f
            if (dForestW < FOREST_R + 28f) {
                val fCore = 1f - smoothstep(FOREST_R * 0.34f, FOREST_R + 28f, dForestW)
                zoneForestMossT = fCore * fCore * (0.55f + 0.45f * patchNoise) * 0.62f
            }

            // --- ZONE 3: WILDFLOWER MEADOW (100% preserves elevation; ultra-subtle sunlit olive dapple only) ---
            val dMeadowW = hypot(x - MEADOW_X, z - MEADOW_Z) + edgeWarp
            if (dMeadowW < MEADOW_R + 34f) {
                val mBlend = 1f - smoothstep(MEADOW_R * 0.30f, MEADOW_R + 34f, dMeadowW)
                zoneMeadowWarmT = mBlend * (0.35f + 0.65f * patchNoise) * 0.12f
            }
        }

        // ---------------- BIOME & REALISTIC COLOR CLASSIFICATION ----------------
        if (isInlandWater) {
            return TerrainSample(
                height = elev,
                biome = WorldBiome.RIVER_LAKE,
                r = 0.14f, g = 0.45f, b = 0.54f,
                roughness = 0.28f, lavaGlow = 0f, waterDepth = max(1f, -elev)
            )
        }

        if (isOasisRim) {
            return TerrainSample(
                height = elev,
                biome = WorldBiome.DESERT_OASIS,
                r = 0.28f, g = 0.54f, b = 0.24f,
                roughness = 0.82f, lavaGlow = 0f, waterDepth = 0f
            )
        }

        // 1. Active Volcano & Basalt Caldera
        if (volcanoFactor > 0.30f || lavaGlow > 0.04f) {
            val ashR = lerp(0.24f, 0.14f, volcanoFactor) + nDetail * 0.05f
            val ashG = lerp(0.22f, 0.13f, volcanoFactor) + nDetail * 0.04f
            val ashB = lerp(0.20f, 0.13f, volcanoFactor) + nDetail * 0.04f
            return TerrainSample(
                height = elev,
                biome = WorldBiome.VOLCANO_CALDERA,
                r = lerp(ashR, 0.96f, lavaGlow),
                g = lerp(ashG, 0.36f, lavaGlow),
                b = lerp(ashB, 0.08f, lavaGlow),
                roughness = lerp(0.90f, 0.30f, lavaGlow),
                lavaGlow = lavaGlow,
                waterDepth = 0f,
                rockWeight = (1f - lavaGlow * 0.5f).coerceIn(0.4f, 1f),
                sandSnowWeight = 0f
            )
        }

        // 2. Polar Glaciers & Ice Caps (smooth frost transition into tundra/taiga)
        val glacierBlend = max(smoothstep(0.36f, 0.72f, polarFactor), if (inNordheim > 0.45f) smoothstep(115f, 165f, elev) * inNordheim else 0f)
        if (glacierBlend > 0.50f) {
            val iceT = smoothstep(0.45f, 0.92f, glacierBlend)
            return TerrainSample(
                height = elev,
                biome = WorldBiome.GLACIER_ICE,
                r = lerp(0.68f, 0.90f, iceT),
                g = lerp(0.79f, 0.94f, iceT),
                b = lerp(0.84f, 0.98f, iceT),
                roughness = 0.38f, lavaGlow = 0f, waterDepth = 0f,
                rockWeight = (1f - iceT) * 0.35f,
                sandSnowWeight = 0.65f + iceT * 0.35f
            )
        }

        // 3. Snow-Capped Alpine Mountain Ranges (smooth rock -> scree -> crisp snowline)
        val snowLine = 185f - polarFactor * 80f - inNordheim * 35f + nDetail * 24f
        if (elev > snowLine - 48f) {
            val rockT = smoothstep(snowLine - 48f, snowLine, elev)
            val snowT = smoothstep(snowLine, snowLine + 55f, elev)
            val baseR = lerp(0.38f, 0.52f, rockT)
            val baseG = lerp(0.42f, 0.50f, rockT)
            val baseB = lerp(0.28f, 0.48f, rockT)
            return TerrainSample(
                height = elev,
                biome = WorldBiome.ALPINE_MOUNTAIN,
                r = lerp(baseR, 0.91f, snowT),
                g = lerp(baseG, 0.93f, snowT),
                b = lerp(baseB, 0.96f, snowT),
                roughness = lerp(0.86f, 0.44f, snowT),
                lavaGlow = 0f, waterDepth = 0f,
                rockWeight = (1f - snowT) * 0.88f,
                sandSnowWeight = snowT * 0.95f
            )
        }

        // 4. Sandy Beaches & Coastal Cliffs / Fjords (strictly along true ocean coastlines)
        if (elev < 13.5f && mask < 0.16f && distOutsideVillage > 260f) {
            val shoreT = 1f - smoothstep(4.5f, 13.5f, elev)
            if (inNordheim > 0.35f || (x < -5200f && abs(z) < 1200f)) {
                return TerrainSample(
                    height = elev,
                    biome = WorldBiome.COASTAL_CLIFF,
                    r = 0.36f + nDetail * 0.08f,
                    g = 0.38f + nDetail * 0.07f,
                    b = 0.35f + nDetail * 0.06f,
                    roughness = 0.88f, lavaGlow = 0f, waterDepth = 0f,
                    rockWeight = 0.88f, sandSnowWeight = 0.05f
                )
            }
            if (wetlandMask > 0.40f) {
                return TerrainSample(
                    height = elev,
                    biome = WorldBiome.WETLAND_MARSH,
                    r = 0.23f + nDetail * 0.06f,
                    g = 0.36f + nDetail * 0.07f,
                    b = 0.21f + nDetail * 0.05f,
                    roughness = 0.55f, lavaGlow = 0f, waterDepth = 0f,
                    rockWeight = 0.15f, sandSnowWeight = 0.10f
                )
            }
            return TerrainSample(
                height = elev,
                biome = WorldBiome.SANDY_BEACH,
                r = lerp(0.55f, 0.83f, shoreT) + (nDetail - 0.5f) * 0.05f,
                g = lerp(0.57f, 0.75f, shoreT) + (nDetail - 0.5f) * 0.05f,
                b = lerp(0.35f, 0.55f, shoreT) + (nDetail - 0.5f) * 0.04f,
                roughness = 0.80f, lavaGlow = 0f, waterDepth = 0f,
                rockWeight = 0.08f, sandSnowWeight = 0.88f * shoreT + 0.12f
            )
        }

        // 5. Solaris Grand Canyons, Red Rock Mesas & High Plateaus (smooth strata blending)
        if (inSolaris > 0.30f) {
            val mesaT = smoothstep(0.14f, 0.45f, max(canyonCarve, mesaFactor))
            val strata = sin(elev * 0.18f) * 0.5f + 0.5f
            val canyonR = lerp(0.60f, 0.78f, strata) + (nDetail - 0.5f) * 0.06f
            val canyonG = lerp(0.31f, 0.46f, strata) + (nDetail - 0.5f) * 0.04f
            val canyonB = lerp(0.19f, 0.28f, strata) + (nDetail - 0.5f) * 0.03f
            val platR = 0.62f + (nDetail - 0.5f) * 0.06f
            val platG = 0.54f + (nDetail - 0.5f) * 0.06f
            val platB = 0.35f + (nDetail - 0.5f) * 0.05f
            return TerrainSample(
                height = elev,
                biome = if (mesaT > 0.35f) WorldBiome.CANYON_MESA else WorldBiome.HIGH_PLATEAU,
                r = lerp(platR, canyonR, mesaT),
                g = lerp(platG, canyonG, mesaT),
                b = lerp(platB, canyonB, mesaT),
                roughness = 0.87f, lavaGlow = 0f, waterDepth = 0f,
                rockWeight = lerp(0.55f, 0.94f, mesaT),
                sandSnowWeight = lerp(0.20f, 0.06f, mesaT)
            )
        }

        // 6. Saharania Erg Sand Dunes & Savanna Grasslands (smooth golden dune transition)
        if (inSaharania > 0.30f) {
            val duneT = smoothstep(0.18f, 0.50f, duneMask)
            val savR = 0.64f + (nDetail - 0.5f) * 0.07f
            val savG = 0.58f + (nDetail - 0.5f) * 0.06f
            val savB = 0.29f + (nDetail - 0.5f) * 0.04f
            val dunR = 0.86f + (nDetail - 0.5f) * 0.06f
            val dunG = 0.71f + (nDetail - 0.5f) * 0.05f
            val dunB = 0.42f + (nDetail - 0.5f) * 0.04f
            return TerrainSample(
                height = elev,
                biome = if (duneT > 0.42f) WorldBiome.DESERT_DUNES else WorldBiome.SAVANNA,
                r = lerp(savR, dunR, duneT),
                g = lerp(savG, dunG, duneT),
                b = lerp(savB, dunB, duneT),
                roughness = lerp(0.88f, 0.80f, duneT),
                lavaGlow = 0f, waterDepth = 0f,
                rockWeight = 0.06f,
                sandSnowWeight = lerp(0.16f, 0.94f, duneT)
            )
        }

        // 7. Verdantia Tropical Rainforest & Wetlands (smooth mangrove marsh blend)
        if (inVerdantia > 0.30f || (x > 5200f && z > -200f)) {
            val marshT = smoothstep(0.24f, 0.58f, wetlandMask)
            return TerrainSample(
                height = elev,
                biome = if (marshT > 0.45f) WorldBiome.WETLAND_MARSH else WorldBiome.TROPICAL_RAINFOREST,
                r = lerp(0.18f, 0.24f, marshT) + nDetail * 0.07f,
                g = lerp(0.43f, 0.37f, marshT) + nDetail * 0.09f,
                b = lerp(0.18f, 0.22f, marshT) + nDetail * 0.05f,
                roughness = lerp(0.86f, 0.58f, marshT),
                lavaGlow = 0f, waterDepth = 0f,
                rockWeight = 0.08f, sandSnowWeight = 0.04f
            )
        }

        // 8. Nordheim Tundra & Boreal Taiga (smooth subpolar lichen & frost transition)
        if (inNordheim > 0.30f || z < -2800f) {
            val tundraT = max(smoothstep(-3100f, -3850f, z), smoothstep(68f, 112f, elev))
            return TerrainSample(
                height = elev,
                biome = if (tundraT > 0.45f) WorldBiome.ARCTIC_TUNDRA else WorldBiome.BOREAL_TAIGA,
                r = lerp(0.22f, 0.53f, tundraT) + (nDetail - 0.5f) * 0.07f,
                g = lerp(0.36f, 0.54f, tundraT) + (nDetail - 0.5f) * 0.07f,
                b = lerp(0.23f, 0.43f, tundraT) + (nDetail - 0.5f) * 0.06f,
                roughness = 0.88f, lavaGlow = 0f, waterDepth = 0f,
                rockWeight = lerp(0.18f, 0.34f, tundraT),
                sandSnowWeight = lerp(0.06f, 0.28f, tundraT)
            )
        }

        // 9. Central Aurelia & Temperate Islands (Seamless Village Meadow -> Rolling Hills -> Temperate Forest -> High Plateau)
        if (elev > 130f) {
            return TerrainSample(
                height = elev,
                biome = WorldBiome.HIGH_PLATEAU,
                r = 0.44f + (nDetail - 0.5f) * 0.06f,
                g = 0.47f + (nDetail - 0.5f) * 0.06f,
                b = 0.31f + (nDetail - 0.5f) * 0.05f,
                roughness = 0.88f, lavaGlow = 0f, waterDepth = 0f,
                rockWeight = 0.58f, sandSnowWeight = 0.06f
            )
        }
        val meadowBlend = smoothstep(0f, 420f, distOutsideVillage)
        val forestT = smoothstep(0.50f, 0.66f, nMacro) * smoothstep(14f, 36f, elev) * meadowBlend
        val hillT = smoothstep(32f, 68f, elev) * meadowBlend
        val baseR = lerp(0.337f, 0.365f + (nDetail - 0.5f) * 0.055f, meadowBlend)
        val baseG = lerp(0.404f, 0.435f + (nDetail - 0.5f) * 0.055f, meadowBlend)
        val baseB = lerp(0.200f, 0.208f + (nDetail - 0.5f) * 0.038f, meadowBlend)
        var finalR = lerp(baseR, 0.25f + nDetail * 0.06f, forestT)
        var finalG = lerp(baseG, 0.38f + nDetail * 0.07f, forestT)
        var finalB = lerp(baseB, 0.18f + nDetail * 0.045f, forestT)
        var finalRough = 0.88f
        var finalRockW = hillT * 0.24f
        var finalSandW = 0f
        var finalBiome = when {
            forestT > 0.45f -> WorldBiome.TEMPERATE_FOREST
            hillT > 0.45f -> WorldBiome.ROLLING_HILLS
            else -> WorldBiome.TEMPERATE_PLAINS
        }

        // Seamless organic blending of the 6 specialized terrain zones directly over the exact Aurelia palette
        if (zoneForestMossT > 0.001f) {
            val mossR = 0.22f + nDetail * 0.055f
            val mossG = 0.34f + nDetail * 0.065f
            val mossB = 0.15f + nDetail * 0.035f
            finalR = lerp(finalR, mossR, zoneForestMossT)
            finalG = lerp(finalG, mossG, zoneForestMossT)
            finalB = lerp(finalB, mossB, zoneForestMossT)
            if (zoneForestMossT > 0.18f) finalBiome = WorldBiome.TEMPERATE_FOREST
        }
        if (zoneMeadowWarmT > 0.001f) {
            finalR = lerp(finalR, min(0.46f, finalR * 1.12f), zoneMeadowWarmT)
            finalG = lerp(finalG, min(0.50f, finalG * 1.07f), zoneMeadowWarmT)
            finalB = lerp(finalB, finalB * 0.94f, zoneMeadowWarmT)
        }
        if (zoneMineDirtT > 0.001f) {
            finalR = lerp(finalR, 0.42f + (nDetail - 0.5f) * 0.04f, zoneMineDirtT)
            finalG = lerp(finalG, 0.37f + (nDetail - 0.5f) * 0.04f, zoneMineDirtT)
            finalB = lerp(finalB, 0.24f + (nDetail - 0.5f) * 0.03f, zoneMineDirtT)
            finalRockW = max(finalRockW, zoneMineDirtT * 0.35f)
        }
        if (zoneMineRockT > 0.001f) {
            val slateR = lerp(0.36f, 0.49f, zoneMineRustVein) + (nDetail - 0.5f) * 0.05f
            val slateG = lerp(0.35f, 0.31f, zoneMineRustVein) + (nDetail - 0.5f) * 0.04f
            val slateB = lerp(0.29f, 0.23f, zoneMineRustVein) + (nDetail - 0.5f) * 0.03f
            finalR = lerp(finalR, slateR, zoneMineRockT)
            finalG = lerp(finalG, slateG, zoneMineRockT)
            finalB = lerp(finalB, slateB, zoneMineRockT)
            finalRockW = lerp(finalRockW, 0.84f, zoneMineRockT)
            if (zoneMineRockT > 0.35f) finalBiome = WorldBiome.ROLLING_HILLS
        }
        if (zoneQuarryRockT > 0.001f) {
            val strata = sin(elev * 0.52f + nDetail * 2.4f) * 0.5f + 0.5f
            val granR = lerp(0.48f, 0.63f, strata) + (nDetail - 0.5f) * 0.05f
            val granG = lerp(0.48f, 0.62f, strata) + (nDetail - 0.5f) * 0.05f
            val granB = lerp(0.41f, 0.54f, strata) + (nDetail - 0.5f) * 0.04f
            finalR = lerp(finalR, granR, zoneQuarryRockT)
            finalG = lerp(finalG, granG, zoneQuarryRockT)
            finalB = lerp(finalB, granB, zoneQuarryRockT)
            finalRockW = lerp(finalRockW, 0.88f, zoneQuarryRockT)
            finalSandW = max(finalSandW, zoneQuarryRockT * 0.05f)
            if (zoneQuarryRockT > 0.35f) finalBiome = WorldBiome.HIGH_PLATEAU
        }
        if (zoneShoreT > 0.001f) {
            val bedT = smoothstep(0f, 3.2f, zoneWaterDepth)
            val shoreR = lerp(0.52f, 0.24f, bedT) + (nDetail - 0.5f) * 0.05f
            val shoreG = lerp(0.50f, 0.34f, bedT) + (nDetail - 0.5f) * 0.05f
            val shoreB = lerp(0.34f, 0.29f, bedT) + (nDetail - 0.5f) * 0.04f
            finalR = lerp(finalR, shoreR, zoneShoreT)
            finalG = lerp(finalG, shoreG, zoneShoreT)
            finalB = lerp(finalB, shoreB, zoneShoreT)
            finalRough = lerp(finalRough, 0.58f, zoneShoreT)
            finalRockW = lerp(finalRockW, 0.18f, zoneShoreT)
            finalSandW = lerp(finalSandW, 0.64f, zoneShoreT)
            if (zoneWaterDepth > 0.05f) finalBiome = WorldBiome.RIVER_LAKE
            else if (zoneShoreT > 0.45f) finalBiome = WorldBiome.SANDY_BEACH
        }

        return TerrainSample(
            height = elev,
            biome = finalBiome,
            r = finalR, g = finalG, b = finalB,
            roughness = finalRough, lavaGlow = 0f, waterDepth = zoneWaterDepth,
            rockWeight = finalRockW,
            sandSnowWeight = finalSandW
        )
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t.coerceIn(0f, 1f)

    /**
     * Generates a crisp 2D World Atlas Minimap Bitmap (for UI navigation) AND a compact
     * Ocean Bathymetry & Shoreline Map (for real-time ocean foam & coral-reef water shading).
     */
    fun generateAtlasAndBathymetryBitmaps(): Pair<Bitmap, Bitmap> {
        // 1. UI World Atlas Minimap (200 x 172 — single-pass sampling + neighbor hillshade, < 25ms)
        val mw = 200; val mh = 172
        val heights = FloatArray(mw * mh)
        val baseR = FloatArray(mw * mh)
        val baseG = FloatArray(mw * mh)
        val baseB = FloatArray(mw * mh)
        val isWater = BooleanArray(mw * mh)

        for (py in 0 until mh) {
            val wz = ((py + 0.5f) / mh - 0.5f) * WORLD_DEPTH
            val rowOff = py * mw
            for (px in 0 until mw) {
                val wx = ((px + 0.5f) / mw - 0.5f) * WORLD_WIDTH
                val s = sampleTerrain(wx, wz)
                val i = rowOff + px
                heights[i] = s.height
                baseR[i] = s.r
                baseG[i] = s.g
                baseB[i] = s.b
                isWater[i] = s.waterDepth > 0f
            }
        }

        val atlasPx = IntArray(mw * mh)
        for (py in 0 until mh) {
            val pyNext = (py + 1).coerceAtMost(mh - 1)
            val rowOff = py * mw
            val rowNext = pyNext * mw
            for (px in 0 until mw) {
                val pxNext = (px + 1).coerceAtMost(mw - 1)
                val i = rowOff + px
                val shade = if (isWater[i]) {
                    1.0f
                } else {
                    val dh = (heights[i] - heights[rowOff + pxNext]) + (heights[i] - heights[rowNext + px])
                    (1.0f + dh * 0.0042f).coerceIn(0.70f, 1.24f)
                }
                val r = (baseR[i] * shade * 255f).toInt().coerceIn(0, 255)
                val g = (baseG[i] * shade * 255f).toInt().coerceIn(0, 255)
                val b = (baseB[i] * shade * 255f).toInt().coerceIn(0, 255)
                atlasPx[i] = Color.argb(255, r, g, b)
            }
        }
        val atlasBmp = Bitmap.createBitmap(mw, mh, Bitmap.Config.ARGB_8888)
        atlasBmp.setPixels(atlasPx, 0, mw, 0, 0, mw, mh)

        // 2. Ocean Bathymetry & Coastal Reef Texture (160 x 160 — fast < 12ms)
        val bw = 160; val bh = 160
        val bathyPx = IntArray(bw * bh)
        for (py in 0 until bh) {
            val wz = ((py + 0.5f) / bh - 0.5f) * WORLD_DEPTH
            val rowOff = py * bw
            for (px in 0 until bw) {
                val wx = ((px + 0.5f) / bw - 0.5f) * WORLD_WIDTH
                val m = continentMask(wx, wz)
                val depthNorm = ((-m * 2.2f).coerceIn(0f, 1f))
                val isTrop = if ((wz > -600f && wz < 3900f && wx > 1200f) || hypot(wx - 2520f, wz - 720f) < 1050f) 1f else 0f
                val reefFactor = (isTrop * (1f - smoothstep(0.02f, 0.34f, depthNorm))).coerceIn(0f, 1f)
                val polar = max(smoothstep(-3400f, -5000f, wz), smoothstep(3900f, 5200f, wz))
                val r = (depthNorm * 255f).toInt().coerceIn(0, 255)
                val g = (reefFactor * 255f).toInt().coerceIn(0, 255)
                val b = (polar * 255f).toInt().coerceIn(0, 255)
                bathyPx[rowOff + px] = Color.argb(255, r, g, b)
            }
        }
        val bathyBmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
        bathyBmp.setPixels(bathyPx, 0, bw, 0, 0, bw, bh)

        return atlasBmp to bathyBmp
    }

    /**
     * Human-readable Korean region & landform title for the current camera focus point.
     */
    fun describeLocation(x: Float, z: Float, distance: Float): Pair<String, String> {
        if (distance > 8600f) return "대륙 세계 지도" to "5대륙 · 7군도 · 10,000배 확장 월드"
        if (distance < 420f && abs(x - PALACE_X) < PALACE_HALF_W + 24f && abs(z - PALACE_Z) < PALACE_HALF_D + 24f) {
            return "아우렐리아 황실 왕궁" to "바로크 대궁전 · 황금 돔 · 분수 정원"
        }
        if (abs(x) < 160f && abs(z) < 150f && distance < 320f) {
            return "아노 1800 왕관 마을" to "아우렐리아 중앙 온대 평원"
        }
        if (distance < 480f) {
            when {
                hypot(x - FOREST_X, z - FOREST_Z) < FOREST_R + 24f ->
                    return "아우렐리아 깊은 숲" to "참나무·전나무 원시림 · 나무꾼 오두막"
                hypot(x - IRON_MINE_X, z - IRON_MINE_Z) < IRON_MINE_R + 24f ->
                    return "붉은 철광산" to "적철광 갱도 · 광차 레일 · 제련소"
                hypot(x - MEADOW_X, z - MEADOW_Z) < MEADOW_R + 24f ->
                    return "야생화 바람 초원" to "들꽃 언덕 · 목장 울타리 · 건초 목초지"
                emeraldLakeNormDist(x, z) < 1.38f ->
                    return "에메랄드 호수" to "수정 호수 · 나무 낚시 부두 · 나룻배"
                x in (RIVER_MIN_X - 10f)..(RIVER_MAX_X + 10f) && abs(z - valleyRiverCenterZ(x)) < RIVER_HALF_WIDTH + 42f ->
                    return "아우렐리아 계곡 강" to "굽이치는 강줄기 · 석조 아치교 · 물레방아"
                hypot(x - QUARRY_X, z - QUARRY_Z) < QUARRY_R + 26f ->
                    return "화강암 석산" to "계단식 화강암 절벽 · 채석장 기중기"
            }
        }
        val sample = sampleTerrain(x, z)
        val region = when {
            hypot(x - (-2450f), z - 350f) < 760f -> "이그니스 화산섬"
            hypot(x - 2520f, z - 720f) < 920f -> "펠라기아 산호군도"
            z < -4200f && abs(x) < 1800f -> "북극 빙산군도"
            z > 4250f && abs(x) < 2200f -> "남극 빙하대륙"
            x < -5100f && abs(z) < 1100f -> "서부 피오르드 군도"
            x > 5200f && abs(z) < 1100f -> "동부 화산·정글 군도"
            x < -2100f && z < -1400f -> "노르드하임 대륙"
            x > 2100f && z < -1300f -> "솔라리스 대륙"
            x < -2100f && z > 1300f -> "사하라니아 대륙"
            x > 2000f && z > 1200f -> "베르단티아 대륙"
            abs(x) < 2100f && abs(z) < 1700f -> "아우렐리아 대륙"
            else -> "대양 해역"
        }
        return region to sample.biome.labelKo
    }
}
