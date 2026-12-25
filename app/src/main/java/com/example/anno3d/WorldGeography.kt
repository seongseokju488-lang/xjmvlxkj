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

enum class ExpandedZoneKind {
    FOREST,
    IRON_MINE,
    GRANITE_QUARRY
}

data class ExpandedZoneSpec(
    val id: String,
    val nameKo: String,
    val subtitleKo: String,
    val kind: ExpandedZoneKind,
    val x: Float,
    val z: Float,
    val radius: Float,
    val rot: Float,
    val accentHex: Long,
    val rngSeed: Int,
    val baseSeed: Int
)

class ExpandedLakeSpec(
    val id: String,
    val nameKo: String,
    val subtitleKo: String,
    val x: Float,
    val z: Float,
    val rx: Float,
    val rz: Float,
    val rot: Float,
    val pierAngle: Float,
    val wobblePhase: Float,
    val accentHex: Long,
    val rngSeed: Int,
    val baseSeed: Int
) {
    val cosR: Float = cos(-rot)
    val sinR: Float = sin(-rot)
    val maxBoundR: Float = max(rx, rz) * 1.65f

    /** Multi-harmonic organic cove/peninsula shoreline factor around angle ang. */
    fun wobbleAt(ang: Float): Float =
        1f + 0.11f * sin(ang * 2f + wobblePhase) +
            0.09f * sin(ang * 3f - wobblePhase * 0.7f) +
            0.05f * cos(ang * 5f + wobblePhase * 1.3f)

    /** Normalized organic distance (< 1.0 = inside lake water surface). */
    fun normDist(px: Float, pz: Float): Float {
        val dx = px - x
        val dz = pz - z
        val lx = dx * cosR - dz * sinR
        val lz = dx * sinR + dz * cosR
        val ang = kotlin.math.atan2(lz, lx)
        val wob = wobbleAt(ang)
        val nx = lx / (rx * wob)
        val nz = lz / (rz * wob)
        return sqrt(nx * nx + nz * nz)
    }

    /** World point on the organic shoreline at local angle ang and radial scale. */
    fun shorePointX(ang: Float, scale: Float = 1f): Float {
        val wob = wobbleAt(ang)
        val lx = cos(ang) * rx * wob * scale
        val lz = sin(ang) * rz * wob * scale
        return x + lx * cos(rot) - lz * sin(rot)
    }

    fun shorePointZ(ang: Float, scale: Float = 1f): Float {
        val wob = wobbleAt(ang)
        val lx = cos(ang) * rx * wob * scale
        val lz = sin(ang) * rz * wob * scale
        return z + lx * sin(rot) + lz * cos(rot)
    }

    val waterY: Float by lazy {
        WorldGeography.calibrateExpandedLakeWaterY(this)
    }
}

class ExpandedRiverSpec(
    val id: String,
    val nameKo: String,
    val subtitleKo: String,
    waypoints: Array<FloatArray>,
    val meanderAmp: Float,
    val meanderFreq: Float,
    val meanderPhase: Float,
    val baseHalfWidth: Float,
    val bridgeTs: FloatArray,
    val millTs: FloatArray,
    val accentHex: Long,
    val rngSeed: Int,
    val baseSeed: Int
) {
    companion object {
        const val SEGMENTS = 128
        const val CHUNKS = 8
        const val SEGS_PER_CHUNK = SEGMENTS / CHUNKS
    }

    val ptsX = FloatArray(SEGMENTS + 1)
    val ptsZ = FloatArray(SEGMENTS + 1)
    val minX: Float
    val maxX: Float
    val minZ: Float
    val maxZ: Float
    private val chunkMinX = FloatArray(CHUNKS)
    private val chunkMaxX = FloatArray(CHUNKS)
    private val chunkMinZ = FloatArray(CHUNKS)
    private val chunkMaxZ = FloatArray(CHUNKS)

    init {
        val wpCount = waypoints.size
        val rawX = FloatArray(SEGMENTS + 1)
        val rawZ = FloatArray(SEGMENTS + 1)
        // Smooth Catmull-Rom spline through all organic control waypoints
        for (i in 0..SEGMENTS) {
            val u = (i.toFloat() / SEGMENTS) * (wpCount - 1)
            val seg = floor(u).toInt().coerceIn(0, wpCount - 2)
            val t = u - seg
            val p0 = waypoints[(seg - 1).coerceAtLeast(0)]
            val p1 = waypoints[seg]
            val p2 = waypoints[(seg + 1).coerceAtMost(wpCount - 1)]
            val p3 = waypoints[(seg + 2).coerceAtMost(wpCount - 1)]
            val t2 = t * t
            val t3 = t2 * t
            rawX[i] = 0.5f * (
                (2f * p1[0]) +
                    (-p0[0] + p2[0]) * t +
                    (2f * p0[0] - 5f * p1[0] + 4f * p2[0] - p3[0]) * t2 +
                    (-p0[0] + 3f * p1[0] - 3f * p2[0] + p3[0]) * t3
                )
            rawZ[i] = 0.5f * (
                (2f * p1[1]) +
                    (-p0[1] + p2[1]) * t +
                    (2f * p0[1] - 5f * p1[1] + 4f * p2[1] - p3[1]) * t2 +
                    (-p0[1] + 3f * p1[1] - 3f * p2[1] + p3[1]) * t3
                )
        }
        // Layer natural broad sinuous meanders perpendicular to the spline tangent
        for (i in 0..SEGMENTS) {
            val iPrev = (i - 1).coerceAtLeast(0)
            val iNext = (i + 1).coerceAtMost(SEGMENTS)
            val tx = rawX[iNext] - rawX[iPrev]
            val tz = rawZ[iNext] - rawZ[iPrev]
            val tLen = max(1e-3f, hypot(tx, tz))
            val nx = -tz / tLen
            val nz = tx / tLen
            val s = i.toFloat() / SEGMENTS
            // Note: in Float precision, PI.toFloat() > pi so sin(1f * PI.toFloat()) is slightly negative (-8.7e-8f).
            // Raising a negative float to a fractional power produces NaN, which previously poisoned river mouths!
            val env = if (i == 0 || i == SEGMENTS) 0f else max(0f, sin(s * PI.toFloat())).pow(0.65f)
            // Graceful broad European river S-curves (no tight high-frequency kinks that could fold a wide ribbon!)
            val wiggle = (
                sin(s * PI.toFloat() * meanderFreq + meanderPhase) * 0.74f +
                    cos(s * PI.toFloat() * (meanderFreq * 1.42f) - meanderPhase * 0.8f) * 0.26f
                ) * meanderAmp * env
            val px = rawX[i] + nx * wiggle
            val pz = rawZ[i] + nz * wiggle
            ptsX[i] = if (px.isFinite()) px else rawX[i]
            ptsZ[i] = if (pz.isFinite()) pz else rawZ[i]
        }
        // 5 passes of endpoint-pinned Laplacian smoothing guarantee large bend curvature radii (ZERO bow-tie folds!)
        val tmpX = FloatArray(SEGMENTS + 1)
        val tmpZ = FloatArray(SEGMENTS + 1)
        repeat(5) {
            tmpX[0] = ptsX[0]; tmpZ[0] = ptsZ[0]
            tmpX[SEGMENTS] = ptsX[SEGMENTS]; tmpZ[SEGMENTS] = ptsZ[SEGMENTS]
            for (i in 1 until SEGMENTS) {
                tmpX[i] = ptsX[i] * 0.50f + (ptsX[i - 1] + ptsX[i + 1]) * 0.25f
                tmpZ[i] = ptsZ[i] * 0.50f + (ptsZ[i - 1] + ptsZ[i + 1]) * 0.25f
            }
            System.arraycopy(tmpX, 0, ptsX, 0, SEGMENTS + 1)
            System.arraycopy(tmpZ, 0, ptsZ, 0, SEGMENTS + 1)
        }
        for (i in 0..SEGMENTS) {
            if (!ptsX[i].isFinite()) ptsX[i] = rawX[i]
            if (!ptsZ[i].isFinite()) ptsZ[i] = rawZ[i]
        }
        var xLo = Float.POSITIVE_INFINITY
        var xHi = Float.NEGATIVE_INFINITY
        var zLo = Float.POSITIVE_INFINITY
        var zHi = Float.NEGATIVE_INFINITY
        for (i in 0..SEGMENTS) {
            val x = ptsX[i]; val z = ptsZ[i]
            if (x < xLo) xLo = x
            if (x > xHi) xHi = x
            if (z < zLo) zLo = z
            if (z > zHi) zHi = z
        }
        val pad = baseHalfWidth * 4.2f
        minX = xLo - pad
        maxX = xHi + pad
        minZ = zLo - pad
        maxZ = zHi + pad
        for (c in 0 until CHUNKS) {
            val s0 = c * SEGS_PER_CHUNK
            val s1 = s0 + SEGS_PER_CHUNK
            var cxLo = Float.POSITIVE_INFINITY; var cxHi = Float.NEGATIVE_INFINITY
            var czLo = Float.POSITIVE_INFINITY; var czHi = Float.NEGATIVE_INFINITY
            for (i in s0..s1) {
                val x = ptsX[i]; val z = ptsZ[i]
                if (x < cxLo) cxLo = x; if (x > cxHi) cxHi = x
                if (z < czLo) czLo = z; if (z > czHi) czHi = z
            }
            chunkMinX[c] = cxLo - pad
            chunkMaxX[c] = cxHi + pad
            chunkMinZ[c] = czLo - pad
            chunkMaxZ[c] = czHi + pad
        }
    }

    val waterProfile: FloatArray by lazy {
        WorldGeography.calibrateExpandedRiverWaterY(this)
    }

    fun pointXAt(t: Float): Float {
        val f = (t.coerceIn(0f, 1f)) * SEGMENTS
        val i = floor(f).toInt().coerceIn(0, SEGMENTS - 1)
        val frac = f - i
        return ptsX[i] + (ptsX[i + 1] - ptsX[i]) * frac
    }

    fun pointZAt(t: Float): Float {
        val f = (t.coerceIn(0f, 1f)) * SEGMENTS
        val i = floor(f).toInt().coerceIn(0, SEGMENTS - 1)
        val frac = f - i
        return ptsZ[i] + (ptsZ[i + 1] - ptsZ[i]) * frac
    }

    fun tangentAngleAt(t: Float): Float {
        val t0 = (t - 0.008f).coerceIn(0f, 1f)
        val t1 = (t + 0.008f).coerceIn(0f, 1f)
        return kotlin.math.atan2(pointZAt(t1) - pointZAt(t0), pointXAt(t1) - pointXAt(t0))
    }

    fun waterYAtT(t: Float): Float {
        val prof = waterProfile
        val tc = if (t.isFinite()) t.coerceIn(0f, 1f) else 0f
        val f = tc * SEGMENTS
        val i = floor(f).toInt().coerceIn(0, SEGMENTS - 1)
        val frac = f - i
        val wy = prof[i] + (prof[i + 1] - prof[i]) * frac
        return if (wy.isFinite()) wy else -0.85f
    }

    /** Smooth rounded spring emergence taper (0 -> 1 over the first 3.5% of course); stays open into ocean at t -> 1. */
    fun sourceFadeAt(t: Float): Float {
        val f0 = (t / 0.035f).coerceIn(0f, 1f)
        return f0 * f0 * (3f - 2f * f0)
    }

    /**
     * Grand wide natural river width profile:
     * - Mountain entrance  (t = 0.00..0.14): broad clear river right from the mountain foot (halfW ~ 34..76u)
     * - Valley transition  (t = 0.14..0.28): smooth opening into full grand river (halfW ~ 76..108u)
     * - Midland & lowland  (t = 0.28..0.72): wide majestic winding river (halfW ~ 108..126u)
     * - Coastal estuary    (t = 0.72..1.00): sweeping sea mouth into the ocean (halfW ~ 126..182u)
     */
    fun effectiveHalfWidthAt(t: Float): Float {
        val tc = t.coerceIn(0f, 1f)
        val u = (tc / 0.26f).coerceIn(0f, 1f)
        val mountainOpen = u * u * (3f - 2f * u)
        val lowlandGrow = 0.92f + 0.18f * ((tc - 0.24f) / 0.52f).coerceIn(0f, 1f)
        val baseW = 34.0f + (baseHalfWidth * lowlandGrow - 34.0f) * mountainOpen
        val estuary = ((tc - 0.72f) / 0.28f).coerceIn(0f, 1f)
        val estFlare = 1f + estuary * estuary * 0.48f
        val rawW = baseW * estFlare
        val organicW = (
            sin(tc * 30f + meanderPhase) * 0.06f +
                cos(tc * 54f - meanderPhase * 1.3f) * 0.03f
            ) * rawW * sourceFadeAt(tc)
        return (rawW + organicW).coerceAtLeast(30.0f)
    }

    /**
     * Hierarchical AABB-accelerated distance query to the 96-segment river centerline.
     * Writes [dist, bestT] into out2 if near any chunk; otherwise returns false immediately.
     */
    fun closestTo(x: Float, z: Float, out2: FloatArray): Boolean {
        if (x < minX || x > maxX || z < minZ || z > maxZ) return false
        var bestD2 = Float.POSITIVE_INFINITY
        var bestT = 0f
        var hitAny = false
        for (c in 0 until CHUNKS) {
            if (x < chunkMinX[c] || x > chunkMaxX[c] || z < chunkMinZ[c] || z > chunkMaxZ[c]) continue
            hitAny = true
            val s0 = c * SEGS_PER_CHUNK
            val s1 = s0 + SEGS_PER_CHUNK
            for (i in s0 until s1) {
                val ax = ptsX[i]; val az = ptsZ[i]
                val bx = ptsX[i + 1]; val bz = ptsZ[i + 1]
                val abx = bx - ax; val abz = bz - az
                val abLen2 = max(1e-4f, abx * abx + abz * abz)
                val proj = (((x - ax) * abx + (z - az) * abz) / abLen2).coerceIn(0f, 1f)
                val cx = ax + abx * proj
                val cz = az + abz * proj
                val dx = x - cx; val dz = z - cz
                val d2 = dx * dx + dz * dz
                if (d2 < bestD2) {
                    bestD2 = d2
                    bestT = (i + proj) / SEGMENTS
                }
            }
        }
        if (!hitAny) return false
        out2[0] = sqrt(bestD2)
        out2[1] = bestT
        return true
    }
}



/**
 * Deterministic Multi-Continent World Geography with 10x+ Expanded Aurelia Main Continent.
 *
 * Original locked Anno 1800 village footprint: 144 x 124 = 17,856 sq units.
 * Expanded World footprint: 28,800 x 25,200 = 725,760,000 sq units, hosting a >11x expanded
 * Aurelia main continent (~100M+ sq units) surrounded by 4 outer continents & archipelagos,
 * while keeping the locked ±620 inner valley & ±72 x ±62 village 100% untouched.
 */
object WorldGeography {
    const val WORLD_WIDTH = 60000f
    const val WORLD_DEPTH = 48000f
    const val HALF_W = WORLD_WIDTH * 0.5f   // 30000f
    const val HALF_D = WORLD_DEPTH * 0.5f   // 24000f

    // Exact 200u-aligned high-res 50u terrain patch bounds for all 8 equal-sized outer continents (264 x 216 each = 1:1 with Aurelia Tier 2!)
    const val TIER4_MIN_X = -21400f; const val TIER4_MAX_X = -8200f;  const val TIER4_MIN_Z = -16800f; const val TIER4_MAX_Z = -6000f // Nordheim (NW)
    const val TIER5_MIN_X = 8200f;   const val TIER5_MAX_X = 21400f;  const val TIER5_MIN_Z = -16800f; const val TIER5_MAX_Z = -6000f // Solaris (NE)
    const val TIER6_MIN_X = -21400f; const val TIER6_MAX_X = -8200f;  const val TIER6_MIN_Z = 6000f;   const val TIER6_MAX_Z = 16800f // Saharania (SW)
    const val TIER7_MIN_X = 8200f;   const val TIER7_MAX_X = 21400f;  const val TIER7_MIN_Z = 6000f;   const val TIER7_MAX_Z = 16800f // Verdantia (SE)
    const val TIER8_MIN_X = -6600f;  const val TIER8_MAX_X = 6600f;   const val TIER8_MIN_Z = -18200f; const val TIER8_MAX_Z = -7400f // Valeria (North — Aurelia graphics)
    const val TIER9_MIN_X = -6600f;  const val TIER9_MAX_X = 6600f;   const val TIER9_MIN_Z = 7400f;   const val TIER9_MAX_Z = 18200f // Sylvania (South — Aurelia graphics)
    const val TIER10_MIN_X = -27600f; const val TIER10_MAX_X = -14400f; const val TIER10_MIN_Z = -5400f; const val TIER10_MAX_Z = 5400f // Avalon (West — Aurelia graphics)
    const val TIER11_MIN_X = 14400f;  const val TIER11_MAX_X = 27600f;  const val TIER11_MIN_Z = -5400f; const val TIER11_MAX_Z = 5400f // Eldoria (East — Aurelia graphics)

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

    // Anno 1800 Cattle Ranch ("아노 소 목장") — sited immediately outside the locked village's
    // southeast sheep pasture edge (strictly outside x = +72, south of the East Highway).
    const val CATTLE_RANCH_X = 98f
    const val CATTLE_RANCH_Z = 44f
    const val CATTLE_RANCH_HALF_W = 20.5f
    const val CATTLE_RANCH_HALF_D = 17.5f

    // Global uniform scale factor applied to all generated structures & landmarks outside the locked ±72 x ±62 village
    const val OUTER_LANDMARK_SCALE = 0.78f

    // SUPREME MAIN LANDMARK — Anno 1800 Grand Imperial Town Hall ("아노 시청")
    // Must ALWAYS remain the LARGEST and TALLEST building in the entire world (built at TOWN_HALL_SCALE = 0.60f:
    // ~25.2u wide x 14.7u deep 3-story palace + twin copper-domed wings + 23.3u grand clock tower on a 33.6u x 31.8u civic plaza,
    // cleanly larger & taller than Large Warehouse's main hall (20.9u x 9.7u, 22.1u spire) while well-proportioned beside the village).
    const val TOWN_HALL_X = 46f
    const val TOWN_HALL_Z = -96f
    const val TOWN_HALL_SCALE = 0.60f
    const val TOWN_HALL_HALF_W = 17.5f
    const val TOWN_HALL_HALF_D = 17.0f

    // Anno 1800 Old World Pig Farm ("아노 돼지 농장") — sited immediately outside the locked village's
    // south-west farm edge beside the grain & potato farms (strictly outside z = +62).
    const val PIG_FARM_X = -32f
    const val PIG_FARM_Z = 82f
    const val PIG_FARM_HALF_W = 18.5f
    const val PIG_FARM_HALF_D = 15.5f

    // Anno 1800 Poultry Farm ("아노 양계장") — sited immediately outside the locked village's
    // north-west meadow border, west of the North Avenue (strictly outside z = -62).
    const val POULTRY_FARM_X = -38f
    const val POULTRY_FARM_Z = -84f
    const val POULTRY_FARM_HALF_W = 17.5f
    const val POULTRY_FARM_HALF_D = 14.5f

    // Anno 1800 Royal Garrison Barracks ("아노 보병 병영") — sited immediately outside the locked village's
    // northeast border directly north of the East Highway (strictly outside x = +72).
    const val BARRACKS_X = 98f
    const val BARRACKS_Z = -34f
    const val BARRACKS_HALF_W = 20.5f
    const val BARRACKS_HALF_D = 17.5f

    // Anno 1800 Archery Training Barracks ("아노 궁수 훈련소") — sited immediately outside the locked village's
    // southwest border directly south of the West Highway (strictly outside x = -72).
    const val ARCHERY_BARRACKS_X = -98f
    const val ARCHERY_BARRACKS_Z = 44f
    const val ARCHERY_BARRACKS_HALF_W = 20.5f
    const val ARCHERY_BARRACKS_HALF_D = 17.5f

    // Anno 1800 Spearman / Pikeman Barracks ("아노 창병 병영") — sited immediately outside the locked village's
    // northwest border directly north of the West Highway (strictly outside x = -72).
    const val SPEAR_BARRACKS_X = -98f
    const val SPEAR_BARRACKS_Z = -34f
    const val SPEAR_BARRACKS_HALF_W = 20.5f
    const val SPEAR_BARRACKS_HALF_D = 17.5f

    // Anno 1800 Cavalry Training Grounds & Stables ("아노 기병 훈련소") — sited in the NE Military Quarter
    // directly north of the Sword Infantry Barracks (strictly outside x = +72, z = -62).
    const val CAVALRY_BARRACKS_X = 98f
    const val CAVALRY_BARRACKS_Z = -82f
    const val CAVALRY_BARRACKS_HALF_W = 22.5f
    const val CAVALRY_BARRACKS_HALF_D = 18.5f

    // Anno 1800 Horse Stables & Pasture ("아노 마구간") — sited in the sunny southeast meadow
    // east of the South Avenue and south of the locked village & Cattle Ranch (strictly outside z = +62).
    const val HORSE_STABLE_X = 66f
    const val HORSE_STABLE_Z = 86f
    const val HORSE_STABLE_HALF_W = 21.0f
    const val HORSE_STABLE_HALF_D = 17.0f

    // Anno 1800 Master Siege Workshop ("아노 공성제작소") — sited in the NW Military Industrial Quarter
    // directly north of the Spearman Barracks, symmetric with the Cavalry Training Grounds (strictly outside ±72 x ±62).
    const val SIEGE_WORKSHOP_X = -98f
    const val SIEGE_WORKSHOP_Z = -82f
    const val SIEGE_WORKSHOP_HALF_W = 22.5f
    const val SIEGE_WORKSHOP_HALF_D = 18.5f

    // Anno 1800 Grand Troop Rally Point ("아노 병력 집결지") — sited in the SW Military Staging Meadow
    // directly south of the Archery Barracks along the Western Military Corridor (strictly outside ±72 x ±62).
    const val RALLY_POINT_X = -98f
    const val RALLY_POINT_Z = 94f
    const val RALLY_POINT_HALF_W = 25.5f
    const val RALLY_POINT_HALF_D = 20.5f

    // Anno 1800 Grand Old World Marketplace ("아노 대시장") — sited in the sunny SE Commercial Quarter
    // south of the Cattle Ranch and east of the Horse Stables (strictly outside ±72 x ±62).
    const val MARKETPLACE_X = 120f
    const val MARKETPLACE_Z = 90f
    const val MARKETPLACE_HALF_W = 22.0f
    const val MARKETPLACE_HALF_D = 18.0f

    // Anno 1800 Industrial Blast-Furnace Smelter & Iron Foundry ("아노 제련소") — sited in the NW Industrial Bench
    // west of the Spearman Barracks & south-west of the Siege Workshop (strictly outside ±72 x ±62).
    const val SMELTER_X = -152f
    const val SMELTER_Z = -48f
    const val SMELTER_HALF_W = 22.0f
    const val SMELTER_HALF_D = 18.0f

    // Anno 1800 Sunlit Fruit Orchard & Cider Press Estate ("아노 과수원") — sited in the sunny SW-South meadow
    // south of the Pig Farm & west of the South Suburb (strictly outside ±72 x ±62).
    const val ORCHARD_X = -32f
    const val ORCHARD_Z = 132f
    const val ORCHARD_HALF_W = 23.0f
    const val ORCHARD_HALF_D = 18.5f

    // Anno 1800 Water-Powered Timber Sawmill & Lumberyard ("아노 제재소") — sited in the NW Timber Valley
    // north of the Smelter & west of the Siege Workshop along the Deep Forest corridor (strictly outside ±72 x ±62).
    const val SAWMILL_X = -152f
    const val SAWMILL_Z = -102f
    const val SAWMILL_HALF_W = 22.5f
    const val SAWMILL_HALF_D = 18.0f

    // Anno 1800 Old World Medical Clinic & Apothecary Infirmary ("아노 의료소") — sited on the serene NE Health Terrace
    // east of the Barracks & north of the East Suburb (strictly outside ±72 x ±62).
    const val CLINIC_X = 152f
    const val CLINIC_Z = -48f
    const val CLINIC_HALF_W = 21.0f
    const val CLINIC_HALF_D = 17.5f

    // Anno 1800 Small Timber Warehouse ("소형 창고") — sited in the SE Trade & Logistics Quarter
    // south of the East Suburb & northeast of the Grand Marketplace (strictly outside ±72 x ±62).
    const val SMALL_WAREHOUSE_X = 168f
    const val SMALL_WAREHOUSE_Z = 58f
    const val SMALL_WAREHOUSE_HALF_W = 14.0f
    const val SMALL_WAREHOUSE_HALF_D = 12.0f

    // Anno 1800 Medium Brick Trading Warehouse ("중형 창고") — sited directly east of the Grand Marketplace
    // and south of the Small Warehouse along the SE Logistics Corridor (strictly outside ±72 x ±62).
    const val MEDIUM_WAREHOUSE_X = 174f
    const val MEDIUM_WAREHOUSE_Z = 96f
    const val MEDIUM_WAREHOUSE_HALF_W = 18.5f
    const val MEDIUM_WAREHOUSE_HALF_D = 15.5f

    // Anno 1800 Grand Imperial Large Warehouse & Rail Depot ("대형 창고") — sited on the broad eastern trade apron
    // directly east of the Small & Medium Warehouses forming the 3-tier Logistics Hub (strictly outside ±72 x ±62).
    const val LARGE_WAREHOUSE_X = 224f
    const val LARGE_WAREHOUSE_Z = 82f
    const val LARGE_WAREHOUSE_HALF_W = 24.5f
    const val LARGE_WAREHOUSE_HALF_D = 20.5f

    // Anno 1800 Artisan Pottery Workshop & Brick Kiln Estate ("아노 도예 공방") — sited on the sunlit NE Artisan Terrace
    // north of the Medical Clinic and east of the Cavalry Training Grounds (strictly outside ±72 x ±62).
    const val POTTERY_X = 152f
    const val POTTERY_Z = -100f
    const val POTTERY_HALF_W = 21.5f
    const val POTTERY_HALF_D = 17.5f

    // Anno 1800 Grand Glassworks & Crystal Foundry ("아노 유리 제작소") — sited on the sunlit NE Artisan Quarter
    // directly east of the Pottery Workshop and south of the Silkworm Farm (strictly outside ±72 x ±62 village).
    const val GLASSWORKS_X = 208f
    const val GLASSWORKS_Z = -96f
    const val GLASSWORKS_HALF_W = 22.0f
    const val GLASSWORKS_HALF_D = 18.0f

    // Anno 1800 Woodland Mushroom Cultivation Farm ("아노 버섯 재배장") — sited on the shady NW Forest Edge
    // north of the Siege Workshop and northeast of the Sawmill along the Deep Forest corridor (strictly outside ±72 x ±62).
    const val MUSHROOM_FARM_X = -98f
    const val MUSHROOM_FARM_Z = -138f
    const val MUSHROOM_FARM_HALF_W = 21.5f
    const val MUSHROOM_FARM_HALF_D = 17.5f

    // Anno 1800 Silk & Textile Production Chain ("누에 농가 -> 직조 공장 -> 의류 제작소")
    // Forming a sunlit East-to-West Artisan Boulevard on the Northeast Terrace (strictly outside ±72 x ±62 village).
    const val SILKWORM_FARM_X = 208f
    const val SILKWORM_FARM_Z = -148f
    const val SILKWORM_FARM_HALF_W = 22.0f
    const val SILKWORM_FARM_HALF_D = 18.0f

    const val WEAVING_MILL_X = 152f
    const val WEAVING_MILL_Z = -152f
    const val WEAVING_MILL_HALF_W = 22.0f
    const val WEAVING_MILL_HALF_D = 18.0f

    const val GARMENT_WORKSHOP_X = 98f
    const val GARMENT_WORKSHOP_Z = -148f
    const val GARMENT_WORKSHOP_HALF_W = 21.5f
    const val GARMENT_WORKSHOP_HALF_D = 17.5f

    // Anno 1800 Sunlit Vineyard Estate ("아노 포도 재배지") & Grand Estate Winery ("아노 양조장")
    // Forming a sunlit Viticulture & Winemaking Estate on the SW Agricultural Terrace (strictly outside ±72 x ±62 village).
    const val VINEYARD_X = -158f
    const val VINEYARD_Z = 92f
    const val VINEYARD_HALF_W = 22.5f
    const val VINEYARD_HALF_D = 18.0f

    const val WINERY_X = -158f
    const val WINERY_Z = 144f
    const val WINERY_HALF_W = 22.0f
    const val WINERY_HALF_D = 18.0f

    // Anno 1800 Grand Maritime Trading Post ("아노 무역소"), Riverfront Harbor ("아노 항구") & Imperial Shipyard ("아노 조선소")
    // Anchored side-by-side along the west bank of the southbound river directly east of the locked village (river_south_sea).
    const val TRADING_POST_RIVER_T = 0.142f
    const val HARBOR_RIVER_T = 0.158f
    const val SHIPYARD_RIVER_T = 0.175f

    data class RiverfrontSitePose(
        val centerX: Float,
        val centerZ: Float,
        val alongX: Float,
        val alongZ: Float,
        val toWaterX: Float,
        val toWaterZ: Float,
        val waterY: Float,
        val quayY: Float,
        val effHalfWidth: Float,
        val landGateX: Float,
        val landGateZ: Float
    )

    private fun computeSouthRiverWestBankPose(t: Float): RiverfrontSitePose {
        val river = expandedRivers[2] // river_south_sea — flows southward immediately east of the locked village
        val rcx = river.pointXAt(t)
        val rcz = river.pointZAt(t)
        val ang = river.tangentAngleAt(t)
        val alongX = cos(ang)
        val alongZ = sin(ang)
        var toLandX = -sin(ang)
        var toLandZ = cos(ang)
        // Guarantee toLand always points toward the locked village (West bank) and toWater points east into the river
        if ((-rcx) * toLandX + (-rcz) * toLandZ < 0f) {
            toLandX = -toLandX
            toLandZ = -toLandZ
        }
        val toWaterX = -toLandX
        val toWaterZ = -toLandZ
        val effW = river.effectiveHalfWidthAt(t)
        val waterY = river.waterYAtT(t)
        // Seat the stone seawall front line right at the visible turquoise shoreline (0.90 * effW)
        val shoreDist = effW * 0.90f
        val centerX = rcx + toLandX * shoreDist
        val centerZ = rcz + toLandZ * shoreDist

        val ls = OUTER_LANDMARK_SCALE
        var sumBank = 0f
        var maxBank = Float.NEGATIVE_INFINITY
        val probeOffsets = floatArrayOf(-18f, 0f, 18f)
        for (pzOff in probeOffsets) {
            val px = centerX + toLandX * (32f * ls) + alongX * (pzOff * ls)
            val pz = centerZ + toLandZ * (32f * ls) + alongZ * (pzOff * ls)
            val h = sampleTerrain(px, pz).height
            sumBank += h
            if (h > maxBank) maxBank = h
        }
        val avgBank = sumBank / probeOffsets.size
        val quayY = max(waterY + 2.75f, min(waterY + 7.2f, max(avgBank + 0.35f, maxBank - 0.35f)))
        val landGateX = centerX + toLandX * (42f * ls)
        val landGateZ = centerZ + toLandZ * (42f * ls)
        return RiverfrontSitePose(
            centerX = centerX,
            centerZ = centerZ,
            alongX = alongX,
            alongZ = alongZ,
            toWaterX = toWaterX,
            toWaterZ = toWaterZ,
            waterY = waterY,
            quayY = quayY,
            effHalfWidth = effW,
            landGateX = landGateX,
            landGateZ = landGateZ
        )
    }

    val tradingPostSite: RiverfrontSitePose by lazy { computeSouthRiverWestBankPose(TRADING_POST_RIVER_T) }
    val harborSite: RiverfrontSitePose by lazy { computeSouthRiverWestBankPose(HARBOR_RIVER_T) }
    val shipyardSite: RiverfrontSitePose by lazy { computeSouthRiverWestBankPose(SHIPYARD_RIVER_T) }

    fun isNearHarborOrShipyard(x: Float, z: Float, extraPad: Float = 0f): Boolean {
        if (x < 900f || x > 1480f || z < -60f || z > 620f) return false
        val r = 46f + extraPad
        val r2 = r * r
        val tp = tradingPostSite
        val tdx = x - (tp.centerX - tp.toWaterX * 10f)
        val tdz = z - (tp.centerZ - tp.toWaterZ * 10f)
        if (tdx * tdx + tdz * tdz < r2) return true
        val h = harborSite
        val hdx = x - (h.centerX - h.toWaterX * 10f)
        val hdz = z - (h.centerZ - h.toWaterZ * 10f)
        if (hdx * hdx + hdz * hdz < r2) return true
        val s = shipyardSite
        val sdx = x - (s.centerX - s.toWaterX * 10f)
        val sdz = z - (s.centerZ - s.toWaterZ * 10f)
        return (sdx * sdx + sdz * sdz) < r2
    }

    // =========================================================================
    // COASTAL SALT PAN ("아노 염전") & COASTAL SUGARCANE PLANTATION ("아노 사탕수수 재배지")
    // Anchored along Aurelia's warm, sunlit Southeastern Sandy Seashore (clear of rivers & lakes).
    // =========================================================================
    data class CoastalSitePose(
        val centerX: Float,
        val centerZ: Float,
        val toSeaX: Float,
        val toSeaZ: Float,
        val alongX: Float,
        val alongZ: Float,
        val baseY: Float
    )

    private fun computeCoastalSitePose(angleRad: Float, inlandMask: Float): CoastalSitePose {
        val dx = cos(angleRad)
        val dz = sin(angleRad)
        // March radially outward from Aurelia SE mainland toward the sunlit turquoise ocean shoreline
        var shoreR = 4200f
        var r = 2400f
        while (r < 7200f) {
            val px = dx * r
            val pz = dz * r
            if (continentMask(px, pz) <= 0.015f) {
                shoreR = r
                break
            }
            r += 16f
        }
        // Step gently inland from the ocean edge until we reach the target sunlit coastal terrace
        var siteR = shoreR - 24f
        var bestX = dx * siteR
        var bestZ = dz * siteR
        var step = 0
        while (step < 60) {
            val px = dx * siteR
            val pz = dz * siteR
            val m = continentMask(px, pz)
            val s = sampleTerrain(px, pz)
            if (m >= inlandMask && s.waterDepth <= 0f && s.height >= 1.4f && !isNearAnyExpandedRiver(px, pz, 90f)) {
                bestX = px
                bestZ = pz
                break
            }
            siteR -= 14f
            step++
        }
        // Estimate local outward coastline normal via finite-difference gradient of continentMask
        val eps = 28f
        val gx = continentMask(bestX + eps, bestZ) - continentMask(bestX - eps, bestZ)
        val gz = continentMask(bestX, bestZ + eps) - continentMask(bestX, bestZ - eps)
        val gLen = max(1e-4f, hypot(gx, gz))
        // -gradient points toward lower mask = toward the sea
        val toSeaX = -gx / gLen
        val toSeaZ = -gz / gLen
        val alongX = -toSeaZ
        val alongZ = toSeaX
        val baseY = sampleTerrain(bestX, bestZ).height
        return CoastalSitePose(bestX, bestZ, toSeaX, toSeaZ, alongX, alongZ, baseY)
    }

    val saltPanSite: CoastalSitePose by lazy { computeCoastalSitePose(angleRad = 0.86f, inlandMask = 0.055f) }
    val sugarcaneSite: CoastalSitePose by lazy { computeCoastalSitePose(angleRad = 0.79f, inlandMask = 0.115f) }

    @Volatile
    private var sandQuarrySiteCache: CoastalSitePose? = null

    /** Sunlit golden sandy-beach quarry site on Aurelia's South-Southeast shore ("아노 모래 채굴장"). */
    val sandQuarrySite: CoastalSitePose by lazy {
        computeCoastalSitePose(angleRad = 1.24f, inlandMask = 0.052f).also {
            sandQuarrySiteCache = it
        }
    }

    /** Sunlit deep coastal ocean sanctuary directly seaward of Aurelia's SE shore for whales & sharks. */
    val whaleSeaSite: FloatArray by lazy {
        val sp = saltPanSite
        var wx = sp.centerX + sp.toSeaX * 420f
        var wz = sp.centerZ + sp.toSeaZ * 420f
        for (step in 0..24) {
            val px = sp.centerX + sp.toSeaX * (340f + step * 55f)
            val pz = sp.centerZ + sp.toSeaZ * (340f + step * 55f)
            if (continentMask(px, pz) < -0.24f) {
                wx = px; wz = pz; break
            }
        }
        floatArrayOf(wx, wz)
    }

    // =========================================================================
    // OCEAN CORAL REEF ZONES ("바다 산호초 지대") — 14 VIBRANT UNDERWATER REEFS
    // Encircling Aurelia's sunlit shores, Pelagia Atoll & Outer Continent Bays!
    // =========================================================================
    enum class CoralReefStyle {
        TROPICAL_RAINBOW,
        EMERALD_ATOLL,
        SUNSET_STAGHORN,
        DEEP_AMETHYST
    }

    data class CoralReefSpec(
        val id: String,
        val nameKo: String,
        val subtitleKo: String,
        val x: Float,
        val z: Float,
        val radius: Float,
        val isAurelia: Boolean,
        val style: CoralReefStyle,
        val seed: Int
    )

    private fun resolveSafeCoralReefSpot(
        startX: Float,
        startZ: Float,
        dirX: Float,
        dirZ: Float,
        minMask: Float = -0.22f,
        maxMask: Float = -0.055f
    ): FloatArray {
        val len = max(1e-4f, hypot(dirX, dirZ))
        val dx = dirX / len
        val dz = dirZ / len
        for (step in 0..42) {
            val px = startX + dx * (step * 42f)
            val pz = startZ + dz * (step * 42f)
            val m = continentMask(px, pz)
            if (m in minMask..maxMask) {
                return floatArrayOf(px, pz)
            }
        }
        // Fallback: first guaranteed ocean water spot
        for (step in 0..56) {
            val px = startX + dx * (step * 48f)
            val pz = startZ + dz * (step * 48f)
            if (continentMask(px, pz) < -0.045f) return floatArrayOf(px, pz)
        }
        return floatArrayOf(startX + dx * 300f, startZ + dz * 300f)
    }

    val coralReefSites: List<CoralReefSpec> by lazy {
        val list = ArrayList<CoralReefSpec>(14)
        // 1. HERO CORAL REEF SANCTUARY right off Aurelia's SE shore (between Salt Pan & Whale Sea!)
        val sp = saltPanSite
        val heroPos = resolveSafeCoralReefSpot(
            sp.centerX + sp.alongX * 140f,
            sp.centerZ + sp.alongZ * 140f,
            sp.toSeaX, sp.toSeaZ,
            minMask = -0.18f, maxMask = -0.065f
        )
        list.add(
            CoralReefSpec(
                "coral_hero", "아노 산호초 지대",
                "형형색색 사슴뿔·테이블·뇌산호·부채산호 군락 · 대왕조개·해초 숲 · 열대 산호어·흰동가리·블루탱·가오리 대군무",
                heroPos[0], heroPos[1], 78f, true, CoralReefStyle.TROPICAL_RAINBOW, 801
            )
        )

        // 2-6. 5 Additional Coastal Coral Reef Gardens encircling Aurelia's coastline
        val auReefs = arrayOf(
            Triple("coral_au_east", "동부 해안 산호초 지대", Pair(0.18f, CoralReefStyle.SUNSET_STAGHORN)),
            Triple("coral_au_south", "남부 에메랄드 산호초", Pair(1.52f, CoralReefStyle.EMERALD_ATOLL)),
            Triple("coral_au_sw", "남서 만 산호초 지대", Pair(2.38f, CoralReefStyle.TROPICAL_RAINBOW)),
            Triple("coral_au_nw", "북서 자수정 산호초", Pair(3.75f, CoralReefStyle.DEEP_AMETHYST)),
            Triple("coral_au_ne", "북동 산호초 정원", Pair(5.42f, CoralReefStyle.SUNSET_STAGHORN))
        )
        for ((idx, item) in auReefs.withIndex()) {
            val ang = item.third.first
            val dx = cos(ang); val dz = sin(ang)
            var r = 2400f
            var hitX = dx * 4200f; var hitZ = dz * 4200f
            while (r < 7200f) {
                val px = dx * r; val pz = dz * r
                if (continentMask(px, pz) < -0.075f) {
                    hitX = px + dx * 65f; hitZ = pz + dz * 65f; break
                }
                r += 42f
            }
            list.add(
                CoralReefSpec(
                    item.first, item.second,
                    "투명한 옥빛 바다 속 산호 군락 · 사슴뿔·테이블·부채산호 · 열대 산호어·참돔·가오리 무리",
                    hitX, hitZ, 68f, true, item.third.second, 810 + idx
                )
            )
        }

        // 7-14. 8 Grand Outer-Continent & Atoll Coral Reefs across the Ocean World!
        data class OuterReefSeed(val id: String, val name: String, val sx: Float, val sz: Float, val dx: Float, val dz: Float, val rad: Float, val style: CoralReefStyle)
        val outerSeeds = arrayOf(
            OuterReefSeed("coral_pelagia_1", "펠라기아 대산호초 지대", 11600f, 1200f, 0.9f, 0.4f, 94f, CoralReefStyle.TROPICAL_RAINBOW),
            OuterReefSeed("coral_pelagia_2", "펠라기아 에메랄드 산호 정원", 11600f, 1200f, -0.7f, -0.7f, 84f, CoralReefStyle.EMERALD_ATOLL),
            OuterReefSeed("coral_verdantia_1", "베르단티아 열대 산호초 지대", 14800f, 8200f, -0.4f, -0.9f, 88f, CoralReefStyle.TROPICAL_RAINBOW),
            OuterReefSeed("coral_verdantia_2", "베르단티아 보랏빛 산호 만", 16200f, 12200f, 0.8f, 0.5f, 82f, CoralReefStyle.DEEP_AMETHYST),
            OuterReefSeed("coral_eldoria_lagoon", "엘도리아 내해 산호초 지대", 21400f, 100f, 0.9f, 0.1f, 90f, CoralReefStyle.EMERALD_ATOLL),
            OuterReefSeed("coral_sylvania_gulf", "실바니아 남해 산호초 지대", 0f, 9200f, 0.2f, -0.95f, 84f, CoralReefStyle.SUNSET_STAGHORN),
            OuterReefSeed("coral_avalon_bay", "아발론 서해 산호초 지대", -17400f, 2200f, 0.85f, 0.45f, 82f, CoralReefStyle.DEEP_AMETHYST),
            OuterReefSeed("coral_saharania_cove", "사하라니아 황금 산호초 지대", -11400f, 12600f, 0.75f, 0.65f, 82f, CoralReefStyle.SUNSET_STAGHORN)
        )
        for ((idx, os) in outerSeeds.withIndex()) {
            val pos = if (continentMask(os.sx, os.sz) in -0.26f..-0.05f) {
                floatArrayOf(os.sx, os.sz)
            } else {
                resolveSafeCoralReefSpot(os.sx, os.sz, os.dx, os.dz)
            }
            list.add(
                CoralReefSpec(
                    os.id, os.name,
                    "대양 산호초 생태계 · 형형색색 산호 군락·대왕조개 · 흰동가리·블루탱·나비고기·산호 상어·가오리",
                    pos[0], pos[1], os.rad, false, os.style, 820 + idx
                )
            )
        }
        list
    }

    fun isNearCoastalEstate(x: Float, z: Float, extraPad: Float = 0f): Boolean {
        if (x < 200f || x > 6200f || z < 1600f || z > 6200f) return false
        val r = 42f + extraPad
        val r2 = r * r
        val sp = saltPanSite
        val dx1 = x - sp.centerX; val dz1 = z - sp.centerZ
        if (dx1 * dx1 + dz1 * dz1 < r2) return true
        val sc = sugarcaneSite
        val dx2 = x - sc.centerX; val dz2 = z - sc.centerZ
        if (dx2 * dx2 + dz2 * dz2 < r2) return true
        val sq = sandQuarrySite
        val rq = 56f + extraPad
        val dx3 = x - sq.centerX; val dz3 = z - sq.centerZ
        return (dx3 * dx3 + dz3 * dz3) < rq * rq
    }

    // =========================================================================
    // MULTI-CONTINENT ULTRA-BOTANICAL FLOWER MEADOWS ("꽃지대") WITH HONEYBEES & BUTTERFLIES
    // 74 sprawling flower meadows spanning Inner Aurelia, Expanded Aurelia, ALL 8 Outer Continents & Islands!
    // =========================================================================
    enum class FlowerMeadowStyle {
        TEMPERATE_GARDEN,
        ROYAL_BOTANICAL,
        ALPINE_BLOOM,
        MESA_MARIGOLD,
        OASIS_BOUGAINVILLEA,
        TROPICAL_ORCHID,
        COASTAL_WILDFLOWER
    }

    data class FlowerMeadowSpec(
        val id: String,
        val nameKo: String,
        val subtitleKo: String,
        val x: Float,
        val z: Float,
        val radius: Float,
        val isAurelia: Boolean,
        val style: FlowerMeadowStyle,
        val seed: Int
    )

    const val HERO_FLOWER_X = -98f
    const val HERO_FLOWER_Z = 146f
    const val HERO_FLOWER_R = 34.5f

    const val GRAND_FLOWER_X = -92f
    const val GRAND_FLOWER_Z = 245f
    const val GRAND_FLOWER_R = 58.0f

    const val NW_FLOWER_X = -152f
    const val NW_FLOWER_Z = -152f
    const val NW_FLOWER_R = 32.0f

    private fun resolveSafeFlowerSpot(prefX: Float, prefZ: Float, minMask: Float = 0.24f): FloatArray {
        fun isDryValid(px: Float, pz: Float): Boolean {
            if (continentMask(px, pz) < minMask) return false
            val s = sampleTerrain(px, pz)
            if (s.waterDepth > 0f || s.height < 2.2f || s.height > 175f) return false
            if (isOnCentralAureliaMountain(px, pz, margin = 120f)) return false
            if (isNearAnyExpandedRiver(px, pz, extraMargin = 145f)) return false
            for (l in expandedLakes) {
                if (hypot(px - l.x, pz - l.z) < max(l.rx, l.rz) + 125f) return false
            }
            return true
        }
        if (isDryValid(prefX, prefZ)) return floatArrayOf(prefX, prefZ)
        for (ring in 1..14) {
            val rad = ring * 135f
            for (k in 0 until 12) {
                val a = k * (PI.toFloat() * 2f / 12f) + ring * 0.35f
                val cx = prefX + cos(a) * rad
                val cz = prefZ + sin(a) * rad
                if (isDryValid(cx, cz)) return floatArrayOf(cx, cz)
            }
        }
        return floatArrayOf(prefX, prefZ)
    }

    val flowerMeadowSites: List<FlowerMeadowSpec> by lazy {
        val list = ArrayList<FlowerMeadowSpec>(76)
        // 1-8. Inner Aurelia Sprawling Flower Meadows right around the village outskirts!
        list.add(FlowerMeadowSpec("flower_hero", "아노 꽃지대", "장미·튤립·해바라기·수국·백합·라벤더·양귀비·수선화 12종 초정밀 꽃밭 · 양봉 벌통 · 꿀벌과 나비 군무", HERO_FLOWER_X, HERO_FLOWER_Z, HERO_FLOWER_R, true, FlowerMeadowStyle.ROYAL_BOTANICAL, 501))
        list.add(FlowerMeadowSpec("flower_south_grand", "아노 대꽃밭", "광활한 왕립 식물원 꽃 평원 · 12종 초정밀 다층 꽃 군락 · 정원 아치 · 양봉 벌통 6기 · 꿀벌 대군무", GRAND_FLOWER_X, GRAND_FLOWER_Z, GRAND_FLOWER_R, true, FlowerMeadowStyle.ROYAL_BOTANICAL, 502))
        list.add(FlowerMeadowSpec("flower_nw", "북서 숲 꽃지대", "숲 가장자리 장미·은방울꽃·수레국화·코스모스·라벤더 꽃밭 · 꿀벌과 나비 군무", NW_FLOWER_X, NW_FLOWER_Z, NW_FLOWER_R, true, FlowerMeadowStyle.TEMPERATE_GARDEN, 503))
        list.add(FlowerMeadowSpec("flower_se_tulip", "남동 튤립 꽃지대", "광활한 오색 튤립·수선화·작약·데이지 꽃밭 · 양봉 벌통 · 꿀벌과 나비", 125f, 205f, 50f, true, FlowerMeadowStyle.TEMPERATE_GARDEN, 504))
        list.add(FlowerMeadowSpec("flower_east_botanical", "동부 화원 꽃지대", "수국·장미·백합·붓꽃·라벤더 대정원 · 정원 아치 · 꿀벌 군무", 290f, -65f, 48f, true, FlowerMeadowStyle.ROYAL_BOTANICAL, 505))
        list.add(FlowerMeadowSpec("flower_ne_lavender", "북동 라벤더 꽃지대", "보랏빛 라벤더·루핀·수국·데이지 언덕 · 양봉 벌통 · 꿀벌과 나비", 270f, -215f, 48f, true, FlowerMeadowStyle.TEMPERATE_GARDEN, 506))
        list.add(FlowerMeadowSpec("flower_west_poppy", "서부 양귀비 꽃지대", "붉은 양귀비·해바라기·금잔화·코스모스 대초원 · 꿀벌 군무", -265f, 10f, 52f, true, FlowerMeadowStyle.MESA_MARIGOLD, 507))
        list.add(FlowerMeadowSpec("flower_north_royal", "북부 왕실 꽃지대", "왕실 장미·튤립·백합·수국·은방울꽃 대꽃밭 · 꿀벌과 나비", 25f, -245f, 52f, true, FlowerMeadowStyle.ROYAL_BOTANICAL, 508))

        // 9-26. Expanded Aurelia Mainland — 18 Vast Flower Meadows across plains, foothills & coasts!
        val aureliaPrefs = arrayOf(
            Triple("flower_au_e1", "동부 평원 대꽃지대", floatArrayOf(1850f, -680f, 76f)),
            Triple("flower_au_e2", "동부 해안 야생화 지대", floatArrayOf(3420f, -860f, 74f)),
            Triple("flower_au_e3", "동남 구릉 꽃지대", floatArrayOf(2980f, 940f, 78f)),
            Triple("flower_au_se1", "남동 해안 대꽃지대", floatArrayOf(2420f, 1780f, 82f)),
            Triple("flower_au_se2", "남동 곶 야생화 지대", floatArrayOf(3450f, 2320f, 72f)),
            Triple("flower_au_s1", "남부 언덕 대꽃지대", floatArrayOf(-1280f, 1960f, 82f)),
            Triple("flower_au_s2", "남부 중앙 꽃평원", floatArrayOf(460f, 2480f, 84f)),
            Triple("flower_au_s3", "남부 해안 꽃지대", floatArrayOf(-420f, 3380f, 76f)),
            Triple("flower_au_sw1", "남서 초원 대꽃지대", floatArrayOf(-2650f, 2240f, 78f)),
            Triple("flower_au_sw2", "남서 계곡 꽃지대", floatArrayOf(-1880f, 1280f, 74f)),
            Triple("flower_au_w1", "서부 초원 대꽃지대", floatArrayOf(-2180f, 760f, 82f)),
            Triple("flower_au_w2", "서부 해안 꽃지대", floatArrayOf(-3820f, -120f, 76f)),
            Triple("flower_au_w3", "서부 구릉 꽃지대", floatArrayOf(-3240f, 1080f, 74f)),
            Triple("flower_au_nw1", "북서 고원 대꽃지대", floatArrayOf(-2450f, -1520f, 80f)),
            Triple("flower_au_nw2", "북서 만 야생화 지대", floatArrayOf(-3680f, -1820f, 74f)),
            Triple("flower_au_n1", "북부 대초원 꽃지대", floatArrayOf(-1120f, -2780f, 80f)),
            Triple("flower_au_ne1", "북동 계곡 대꽃지대", floatArrayOf(2150f, -2050f, 80f)),
            Triple("flower_au_ne2", "북동 해안 꽃지대", floatArrayOf(3360f, -2420f, 74f))
        )
        for (i in aureliaPrefs.indices) {
            val p = aureliaPrefs[i]
            val pos = resolveSafeFlowerSpot(p.third[0], p.third[1])
            val st = when (i % 3) {
                0 -> FlowerMeadowStyle.ROYAL_BOTANICAL
                1 -> FlowerMeadowStyle.TEMPERATE_GARDEN
                else -> FlowerMeadowStyle.COASTAL_WILDFLOWER
            }
            list.add(FlowerMeadowSpec(p.first, p.second, "광활하게 만개한 12종 오색 들꽃 · 장미·튤립·해바라기·수국·라벤더 · 꿀벌과 나비 군무", pos[0], pos[1], p.third[2], true, st, 510 + i))
        }

        // 27-32. Nordheim Continent (NW) — 6 Expansive Alpine & Fjord Wildflower Meadows
        val nordPrefs = arrayOf(
            Triple("flower_no_1", "노르드하임 설원 대꽃지대", floatArrayOf(-17200f, -12400f, 86f)),
            Triple("flower_no_2", "노르드하임 피오르드 꽃지대", floatArrayOf(-14200f, -14600f, 84f)),
            Triple("flower_no_3", "노르드하임 남부 대꽃지대", floatArrayOf(-16400f, -8600f, 86f)),
            Triple("flower_no_4", "노르드하임 서부 고원 꽃지대", floatArrayOf(-19200f, -11200f, 82f)),
            Triple("flower_no_5", "노르드하임 동부 만 꽃지대", floatArrayOf(-11200f, -13400f, 82f)),
            Triple("flower_no_6", "노르드하임 남동 해안 꽃지대", floatArrayOf(-13400f, -8000f, 80f))
        )
        for (i in nordPrefs.indices) {
            val p = nordPrefs[i]
            val pos = resolveSafeFlowerSpot(p.third[0], p.third[1])
            list.add(FlowerMeadowSpec(p.first, p.second, "고산 용담·헤더·에델바이스·은방울꽃·수선화·라벤더 대꽃밭 · 꿀벌과 나비 군무", pos[0], pos[1], p.third[2], false, FlowerMeadowStyle.ALPINE_BLOOM, 540 + i))
        }

        // 33-37. Solaris Continent (NE) — 5 Sunlit Canyon Marigold, Poppy & Sunflower Meadows
        val solPrefs = arrayOf(
            Triple("flower_so_1", "솔라리스 황금 대꽃지대", floatArrayOf(15200f, -12000f, 88f)),
            Triple("flower_so_2", "솔라리스 협곡 대꽃지대", floatArrayOf(11000f, -12400f, 84f)),
            Triple("flower_so_3", "솔라리스 동부 대꽃지대", floatArrayOf(18200f, -10600f, 86f)),
            Triple("flower_so_4", "솔라리스 북부 고원 꽃지대", floatArrayOf(14800f, -14800f, 82f)),
            Triple("flower_so_5", "솔라리스 남서 분지 꽃지대", floatArrayOf(10800f, -9200f, 82f))
        )
        for (i in solPrefs.indices) {
            val p = solPrefs[i]
            val pos = resolveSafeFlowerSpot(p.third[0], p.third[1])
            list.add(FlowerMeadowSpec(p.first, p.second, "붉은 양귀비·황금 해바라기·메리골드·코스모스·장미 대꽃밭 · 꿀벌과 나비 군무", pos[0], pos[1], p.third[2], false, FlowerMeadowStyle.MESA_MARIGOLD, 550 + i))
        }

        // 38-42. Saharania Continent (SW) — 5 Oasis & Savanna Blossom Gardens
        val sahPrefs = arrayOf(
            Triple("flower_sa_1", "사하라니아 오아시스 대꽃지대", floatArrayOf(-14600f, 9800f, 88f)),
            Triple("flower_sa_2", "사하라니아 사바나 대꽃지대", floatArrayOf(-13800f, 13400f, 86f)),
            Triple("flower_sa_3", "사하라니아 서부 대꽃지대", floatArrayOf(-17800f, 9800f, 84f)),
            Triple("flower_sa_4", "사하라니아 동부 초원 꽃지대", floatArrayOf(-11400f, 9200f, 82f)),
            Triple("flower_sa_5", "사하라니아 남부 곶 꽃지대", floatArrayOf(-12200f, 14800f, 80f))
        )
        for (i in sahPrefs.indices) {
            val p = sahPrefs[i]
            val pos = resolveSafeFlowerSpot(p.third[0], p.third[1])
            list.add(FlowerMeadowSpec(p.first, p.second, "부겐빌레아·자스민·히비스커스·사막 백합·붓꽃 대꽃밭 · 꿀벌과 나비 군무", pos[0], pos[1], p.third[2], false, FlowerMeadowStyle.OASIS_BOUGAINVILLEA, 560 + i))
        }

        // 43-48. Verdantia Continent (SE) — 6 Tropical Orchid, Hibiscus & Bird-of-Paradise Groves
        val verPrefs = arrayOf(
            Triple("flower_ve_1", "베르단티아 열대 대꽃지대", floatArrayOf(14800f, 11400f, 90f)),
            Triple("flower_ve_2", "베르단티아 북서 대꽃지대", floatArrayOf(11400f, 9200f, 86f)),
            Triple("flower_ve_3", "베르단티아 남동 대꽃지대", floatArrayOf(18000f, 13800f, 86f)),
            Triple("flower_ve_4", "베르단티아 북동 반도 꽃지대", floatArrayOf(18200f, 8800f, 84f)),
            Triple("flower_ve_5", "베르단티아 남서 석호 꽃지대", floatArrayOf(11600f, 14000f, 84f)),
            Triple("flower_ve_6", "베르단티아 남부 해안 꽃지대", floatArrayOf(15000f, 14600f, 82f))
        )
        for (i in verPrefs.indices) {
            val p = verPrefs[i]
            val pos = resolveSafeFlowerSpot(p.third[0], p.third[1])
            list.add(FlowerMeadowSpec(p.first, p.second, "열대 난초·히비스커스·극락조화·수국·백합 대꽃밭 · 꿀벌과 나비 군무", pos[0], pos[1], p.third[2], false, FlowerMeadowStyle.TROPICAL_ORCHID, 570 + i))
        }

        // 49-72. Four Aurelia-Style Sister Continents (Valeria, Sylvania, Avalon, Eldoria — 6 each = 24 vast meadows!)
        val sisterPrefs = arrayOf(
            // Valeria (North)
            Triple("flower_va_1", "발레리아 서부 대꽃지대", floatArrayOf(-3800f, -11600f, 88f)),
            Triple("flower_va_2", "발레리아 동부 대꽃지대", floatArrayOf(3800f, -11800f, 88f)),
            Triple("flower_va_3", "발레리아 북부 중앙 꽃평원", floatArrayOf(0f, -15200f, 92f)),
            Triple("flower_va_4", "발레리아 북서 언덕 꽃지대", floatArrayOf(-3400f, -14200f, 84f)),
            Triple("flower_va_5", "발레리아 북동 해안 꽃지대", floatArrayOf(3600f, -14200f, 84f)),
            Triple("flower_va_6", "발레리아 남서 곶 꽃지대", floatArrayOf(-3600f, -9400f, 82f)),
            // Sylvania (South)
            Triple("flower_sy_1", "실바니아 북서 대꽃지대", floatArrayOf(-3400f, 10600f, 88f)),
            Triple("flower_sy_2", "실바니아 북동 대꽃지대", floatArrayOf(3800f, 10400f, 88f)),
            Triple("flower_sy_3", "실바니아 중앙 왕립 꽃평원", floatArrayOf(200f, 12900f, 92f)),
            Triple("flower_sy_4", "실바니아 남부 반도 꽃지대", floatArrayOf(200f, 15800f, 86f)),
            Triple("flower_sy_5", "실바니아 서부 곶 꽃지대", floatArrayOf(-4600f, 9200f, 82f)),
            Triple("flower_sy_6", "실바니아 동부 곶 꽃지대", floatArrayOf(4800f, 9400f, 82f)),
            // Avalon (West)
            Triple("flower_av_1", "아발론 북동 대꽃지대", floatArrayOf(-18200f, -1600f, 88f)),
            Triple("flower_av_2", "아발론 서남 대꽃지대", floatArrayOf(-23600f, 1800f, 88f)),
            Triple("flower_av_3", "아발론 중앙 대꽃평원", floatArrayOf(-21000f, 100f, 92f)),
            Triple("flower_av_4", "아발론 북부 능선 꽃지대", floatArrayOf(-20400f, -3100f, 84f)),
            Triple("flower_av_5", "아발론 남부 구릉 꽃지대", floatArrayOf(-21200f, 3200f, 84f)),
            Triple("flower_av_6", "아발론 서부 만 꽃지대", floatArrayOf(-25000f, 200f, 82f)),
            // Eldoria (East)
            Triple("flower_el_1", "엘도리아 북부 대꽃지대", floatArrayOf(22200f, -2600f, 88f)),
            Triple("flower_el_2", "엘도리아 남부 대꽃지대", floatArrayOf(22000f, 2600f, 88f)),
            Triple("flower_el_3", "엘도리아 서부 내해 꽃평원", floatArrayOf(17600f, 100f, 92f)),
            Triple("flower_el_4", "엘도리아 북동 반도 꽃지대", floatArrayOf(24600f, -2600f, 84f)),
            Triple("flower_el_5", "엘도리아 남동 반도 꽃지대", floatArrayOf(24600f, 2600f, 84f)),
            Triple("flower_el_6", "엘도리아 서남 해안 꽃지대", floatArrayOf(19200f, 2200f, 82f))
        )
        for (i in sisterPrefs.indices) {
            val p = sisterPrefs[i]
            val pos = resolveSafeFlowerSpot(p.third[0], p.third[1])
            val st = when (i % 3) {
                0 -> FlowerMeadowStyle.ROYAL_BOTANICAL
                1 -> FlowerMeadowStyle.TEMPERATE_GARDEN
                else -> FlowerMeadowStyle.COASTAL_WILDFLOWER
            }
            list.add(FlowerMeadowSpec(p.first, p.second, "광활한 12종 오색 꽃밭 · 장미·튤립·해바라기·수국·라벤더·백합 · 꿀벌과 나비 대군무", pos[0], pos[1], p.third[2], false, st, 580 + i))
        }

        // 73-74. Pelagia Coral Atoll Archipelago — Sun-drenched Island Blossom Meadows
        val islandPrefs = arrayOf(
            Triple("flower_pe_1", "펠라기아 산호섬 꽃지대", floatArrayOf(11600f, 1200f, 68f)),
            Triple("flower_pe_2", "펠라기아 동부 섬 꽃지대", floatArrayOf(12650f, 350f, 56f))
        )
        for (i in islandPrefs.indices) {
            val p = islandPrefs[i]
            val pos = resolveSafeFlowerSpot(p.third[0], p.third[1], minMask = 0.14f)
            list.add(FlowerMeadowSpec(p.first, p.second, "열대 히비스커스·난초·극락조화·백합 섬 꽃밭 · 꿀벌과 나비", pos[0], pos[1], p.third[2], false, FlowerMeadowStyle.TROPICAL_ORCHID, 620 + i))
        }
        list
    }

    // =========================================================================
    // MULTI-CONTINENT ULTRA-DETAILED MUDLAND & TIDAL MUDFLAT ZONES ("진흙지대")
    // 16 sprawling wet-mud bogs, alluvial clay flats, mangrove muds & coastal tidal flats!
    // =========================================================================
    enum class MudflatStyle {
        ALLUVIAL_MARSH,       // Rich dark-chocolate river-valley mud with cattails, reeds & duckboards
        CLAY_BOG,             // Warm umber-ochre pottery-clay mud pits & glistening rainwater pools
        COASTAL_TIDAL_FLAT,   // Silvery-brown sea-edge intertidal mudflats (갯벌) with shells & tidal channels
        TROPICAL_MANGROVE_MUD,// Deep jungle silt-mud with stilt-rooted mangrove arches & emerald lily pools
        RED_CLAY_MIRE,        // Warm terracotta-brown canyon clay mire
        PEAT_FEN              // Deep charcoal-umber northern peat bog with mossy driftwood & sedges
    }

    data class MudflatSpec(
        val id: String,
        val nameKo: String,
        val subtitleKo: String,
        val x: Float,
        val z: Float,
        val rx: Float,
        val rz: Float,
        val rot: Float,
        val isAurelia: Boolean,
        val style: MudflatStyle,
        val hasBoardwalk: Boolean,
        val seed: Int
    )

    const val HERO_MUDFLAT_X = 320f
    const val HERO_MUDFLAT_Z = 185f
    const val HERO_MUDFLAT_RX = 62f
    const val HERO_MUDFLAT_RZ = 48f

    private fun resolveSafeMudflatSpot(prefX: Float, prefZ: Float, minMask: Float = 0.20f): FloatArray {
        fun isMudValid(px: Float, pz: Float): Boolean {
            if (continentMask(px, pz) < minMask) return false
            val s = sampleTerrain(px, pz)
            if (s.waterDepth > 0f || s.height < 1.2f || s.height > 118f) return false
            if (isOnCentralAureliaMountain(px, pz, margin = 135f)) return false
            if (isNearAnyExpandedRiver(px, pz, extraMargin = 135f)) return false
            for (l in expandedLakes) {
                if (hypot(px - l.x, pz - l.z) < max(l.rx, l.rz) + 120f) return false
            }
            for (fm in flowerMeadowSites) {
                if (hypot(px - fm.x, pz - fm.z) < fm.radius + 95f) return false
            }
            return true
        }
        if (isMudValid(prefX, prefZ)) return floatArrayOf(prefX, prefZ)
        for (ring in 1..14) {
            val rad = ring * 145f
            for (k in 0 until 12) {
                val a = k * (PI.toFloat() * 2f / 12f) + ring * 0.41f
                val cx = prefX + cos(a) * rad
                val cz = prefZ + sin(a) * rad
                if (isMudValid(cx, cz)) return floatArrayOf(cx, cz)
            }
        }
        return floatArrayOf(prefX, prefZ)
    }

    val coastalMudflatSite: CoastalSitePose by lazy { computeCoastalSitePose(angleRad = 2.52f, inlandMask = 0.048f) }

    val mudflatSites: List<MudflatSpec> by lazy {
        val list = ArrayList<MudflatSpec>(16)

        // 1-3. Inner Aurelia Hero & Outskirts Mudlands (right near the village & waterways!)
        list.add(
            MudflatSpec(
                "mudflat_hero", "아노 진흙지대",
                "촉촉하게 젖은 충적 진흙 늪지 · 반짝이는 빗물 진흙 웅덩이 · 나무 판자길 · 부들·갈대 군락 · 수련 잎과 버드나무",
                HERO_MUDFLAT_X, HERO_MUDFLAT_Z, HERO_MUDFLAT_RX, HERO_MUDFLAT_RZ, 0.28f,
                true, MudflatStyle.ALLUVIAL_MARSH, hasBoardwalk = true, seed = 901
            )
        )
        list.add(
            MudflatSpec(
                "mudflat_nw_bog", "북서 습지 진흙지대",
                "숲 가장자리 깊은 이탄·진흙 습지 · 고인 늪지 물웅덩이 · 젖은 유목·이끼 바위 · 부들과 습지 사초 군락",
                -135f, -265f, 54f, 42f, -0.35f,
                true, MudflatStyle.PEAT_FEN, hasBoardwalk = true, seed = 902
            )
        )
        list.add(
            MudflatSpec(
                "mudflat_sw_clay", "남서 점토 진흙지대",
                "도예용 황갈색 찰흙 진흙밭 · 웅덩이와 진흙 둔덕 · 판자 통로 · 갈대와 습지 풀숲",
                -215f, 305f, 56f, 44f, 0.52f,
                true, MudflatStyle.CLAY_BOG, hasBoardwalk = true, seed = 903
            )
        )

        // 4. Aurelia Southwestern Coastal Tidal Mudflat ("해안 갯벌 진흙지대")
        val cm = coastalMudflatSite
        val coastalRot = kotlin.math.atan2(cm.alongZ, cm.alongX)
        list.add(
            MudflatSpec(
                "mudflat_coastal", "해안 갯벌 진흙지대",
                "바닷가 조간대 진흙 갯벌 · 반짝이는 갯골 물웅덩이 · 조개껍데기와 갯벌 흙무더기 · 목조 갯벌 잔교 · 염생 갈대숲",
                cm.centerX, cm.centerZ, 82f, 58f, coastalRot,
                true, MudflatStyle.COASTAL_TIDAL_FLAT, hasBoardwalk = true, seed = 904
            )
        )

        // 5-8. Expanded Aurelia Mainland — 4 Vast Lowland & Floodplain Mudland Zones!
        val auMuds = arrayOf(
            Triple("mudflat_au_east_marsh", "동부 범람원 진흙지대", Triple(floatArrayOf(2620f, -150f, 84f, 64f, 0.22f), MudflatStyle.ALLUVIAL_MARSH, true)),
            Triple("mudflat_au_north_bog", "북부 이탄 진흙지대", Triple(floatArrayOf(-1560f, -2120f, 80f, 62f, -0.44f), MudflatStyle.PEAT_FEN, false)),
            Triple("mudflat_au_south_fen", "남부 저지대 진흙 습지", Triple(floatArrayOf(1150f, 2680f, 86f, 66f, 0.65f), MudflatStyle.CLAY_BOG, true)),
            Triple("mudflat_au_west_mire", "서부 점토 진흙지대", Triple(floatArrayOf(-2920f, 1180f, 82f, 62f, -0.18f), MudflatStyle.CLAY_BOG, false))
        )
        for ((idx, item) in auMuds.withIndex()) {
            val cfg = item.third.first
            val pos = resolveSafeMudflatSpot(cfg[0], cfg[1])
            list.add(
                MudflatSpec(
                    item.first, item.second,
                    "광활한 젖은 진흙 늪지대 · 빗물 웅덩이와 진흙 둔덕 · 부들·갈대·수련 군락 · 이끼 낀 유목과 버드나무",
                    pos[0], pos[1], cfg[2], cfg[3], cfg[4],
                    true, item.third.second, hasBoardwalk = item.third.third, seed = 910 + idx
                )
            )
        }

        // 9-16. All 8 Outer Continents — 1 Signature Sprawling Mudflat / Bog Zone per Continent!
        val outerMuds = arrayOf(
            Triple("mudflat_valeria", "발레리아 늪지 진흙지대", Triple(floatArrayOf(-2100f, -13200f, 88f, 68f, 0.30f), MudflatStyle.ALLUVIAL_MARSH, true)),
            Triple("mudflat_sylvania", "실바니아 점토 진흙지대", Triple(floatArrayOf(2150f, 13400f, 88f, 68f, -0.25f), MudflatStyle.CLAY_BOG, true)),
            Triple("mudflat_avalon", "아발론 계곡 진흙지대", Triple(floatArrayOf(-22400f, -1450f, 88f, 66f, 0.48f), MudflatStyle.ALLUVIAL_MARSH, false)),
            Triple("mudflat_eldoria", "엘도리아 내해 갯벌 진흙지대", Triple(floatArrayOf(19600f, 1450f, 90f, 68f, -0.32f), MudflatStyle.COASTAL_TIDAL_FLAT, true)),
            Triple("mudflat_verdantia", "베르단티아 맹그로브 진흙지대", Triple(floatArrayOf(13200f, 12600f, 94f, 74f, 0.18f), MudflatStyle.TROPICAL_MANGROVE_MUD, false)),
            Triple("mudflat_saharania", "사하라니아 오아시스 점토 진흙지대", Triple(floatArrayOf(-15800f, 11400f, 84f, 64f, -0.50f), MudflatStyle.CLAY_BOG, false)),
            Triple("mudflat_solaris", "솔라리스 붉은 점토 진흙지대", Triple(floatArrayOf(13400f, -10400f, 84f, 64f, 0.38f), MudflatStyle.RED_CLAY_MIRE, false)),
            Triple("mudflat_nordheim", "노르드하임 북방 이탄 진흙지대", Triple(floatArrayOf(-16400f, -10200f, 86f, 66f, -0.15f), MudflatStyle.PEAT_FEN, false))
        )
        for ((idx, item) in outerMuds.withIndex()) {
            val cfg = item.third.first
            val pos = resolveSafeMudflatSpot(cfg[0], cfg[1])
            val sub = when (item.third.second) {
                MudflatStyle.TROPICAL_MANGROVE_MUD -> "열대 맹그로브 뿌리 진흙 늪지 · 고인 열대 수로와 수련 · 짙은 밀림 진흙 갯벌"
                MudflatStyle.COASTAL_TIDAL_FLAT -> "내해 연안 갯벌 진흙지대 · 반짝이는 갯골 웅덩이 · 조개껍데기와 갈대 군락"
                MudflatStyle.RED_CLAY_MIRE -> "협곡 저지대 붉은 황토·점토 진흙 늪지 · 빗물 웅덩이와 진흙 균열 지반"
                MudflatStyle.PEAT_FEN -> "북방 한대 이탄 진흙 늪지대 · 검고 촉촉한 이탄 진흙 · 습지 갈대와 이끼 고사목"
                else -> "대륙 저지대 광활한 진흙 습지 · 젖은 진흙 웅덩이 · 부들·갈대 군락과 버드나무"
            }
            list.add(
                MudflatSpec(
                    item.first, item.second, sub,
                    pos[0], pos[1], cfg[2], cfg[3], cfg[4],
                    false, item.third.second, hasBoardwalk = item.third.third, seed = 920 + idx
                )
            )
        }
        list
    }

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

    /** Exact natural water surface elevation for Emerald Lake (the inner valley river has been filled in). */
    fun inlandWaterYAt(@Suppress("UNUSED_PARAMETER") x: Float, @Suppress("UNUSED_PARAMETER") z: Float): Float =
        lakeWaterY

    /**
     * Returns true ONLY where outer random borderland trees must stay clear:
     * submerged Emerald Lake basin and tight structural footprints (cabin, mine yard,
     * meadow glade, quarry crane yard, lakeside pier).
     * Leaves all outer zone perimeters open so existing map trees interweave naturally
     * with ZERO circular empty moat!
     */
    fun isInsideSpecializedTerrainZone(x: Float, z: Float): Boolean {
        if (isOnCentralAureliaMountain(x, z, margin = 35f)) return true
        if (emeraldLakeNormDist(x, z) < 1.09f) return true
        // Tight structural clearings only
        if (hypot(x - (FOREST_X + 6f), z - (FOREST_Z + 5f)) < 21f) return true
        if (hypot(x - IRON_MINE_X, z - IRON_MINE_Z) < 42f) return true
        if (hypot(x - MEADOW_X, z - MEADOW_Z) < 46f) return true
        if (hypot(x - QUARRY_X, z - QUARRY_Z) < 44f) return true
        if (hypot(x - (LAKE_X - 60f), z - (LAKE_Z + 40f)) < 25f) return true
        val s = OUTER_LANDMARK_SCALE
        val pad = 1.6f
        // Anno 1800 Cattle Ranch footprint (strictly outside locked x = +72 village edge)
        if (abs(x - CATTLE_RANCH_X) <= CATTLE_RANCH_HALF_W * s + pad &&
            abs(z - CATTLE_RANCH_Z) <= CATTLE_RANCH_HALF_D * s + pad
        ) return true
        // Supreme Main Landmark: Anno 1800 Grand Imperial Town Hall plaza footprint (native 1.0 monumental scale!)
        if (abs(x - TOWN_HALL_X) <= TOWN_HALL_HALF_W + pad + 1.5f &&
            abs(z - TOWN_HALL_Z) <= TOWN_HALL_HALF_D + pad + 1.5f
        ) return true
        // Anno 1800 Pig Farm compound footprint (strictly outside locked z = +62 village edge)
        if (abs(x - PIG_FARM_X) <= PIG_FARM_HALF_W * s + pad &&
            abs(z - PIG_FARM_Z) <= PIG_FARM_HALF_D * s + pad
        ) return true
        // Anno 1800 Poultry Farm compound footprint (strictly outside locked z = -62 village edge)
        if (abs(x - POULTRY_FARM_X) <= POULTRY_FARM_HALF_W * s + pad &&
            abs(z - POULTRY_FARM_Z) <= POULTRY_FARM_HALF_D * s + pad
        ) return true
        // Anno 1800 Royal Garrison Barracks compound footprint (strictly outside locked x = +72 village edge)
        if (abs(x - BARRACKS_X) <= BARRACKS_HALF_W * s + pad &&
            abs(z - BARRACKS_Z) <= BARRACKS_HALF_D * s + pad
        ) return true
        // Anno 1800 Archery Training Barracks compound footprint (strictly outside locked x = -72 village edge)
        if (abs(x - ARCHERY_BARRACKS_X) <= ARCHERY_BARRACKS_HALF_W * s + pad &&
            abs(z - ARCHERY_BARRACKS_Z) <= ARCHERY_BARRACKS_HALF_D * s + pad
        ) return true
        // Anno 1800 Spearman Barracks compound footprint (strictly outside locked x = -72 village edge)
        if (abs(x - SPEAR_BARRACKS_X) <= SPEAR_BARRACKS_HALF_W * s + pad &&
            abs(z - SPEAR_BARRACKS_Z) <= SPEAR_BARRACKS_HALF_D * s + pad
        ) return true
        // Anno 1800 Cavalry Training Grounds & Stables footprint (strictly outside locked ±72 x ±62 village)
        if (abs(x - CAVALRY_BARRACKS_X) <= CAVALRY_BARRACKS_HALF_W * s + pad &&
            abs(z - CAVALRY_BARRACKS_Z) <= CAVALRY_BARRACKS_HALF_D * s + pad
        ) return true
        // Anno 1800 Horse Stables & Pasture footprint (strictly outside locked z = +62 village edge)
        if (abs(x - HORSE_STABLE_X) <= HORSE_STABLE_HALF_W * s + pad &&
            abs(z - HORSE_STABLE_Z) <= HORSE_STABLE_HALF_D * s + pad
        ) return true
        // Anno 1800 Master Siege Workshop footprint (strictly outside locked ±72 x ±62 village)
        if (abs(x - SIEGE_WORKSHOP_X) <= SIEGE_WORKSHOP_HALF_W * s + pad &&
            abs(z - SIEGE_WORKSHOP_Z) <= SIEGE_WORKSHOP_HALF_D * s + pad
        ) return true
        // Anno 1800 Grand Troop Rally Point footprint (strictly outside locked ±72 x ±62 village)
        if (abs(x - RALLY_POINT_X) <= RALLY_POINT_HALF_W * s + pad &&
            abs(z - RALLY_POINT_Z) <= RALLY_POINT_HALF_D * s + pad
        ) return true
        // Anno 1800 Grand Marketplace footprint (strictly outside locked ±72 x ±62 village)
        if (abs(x - MARKETPLACE_X) <= MARKETPLACE_HALF_W * s + pad &&
            abs(z - MARKETPLACE_Z) <= MARKETPLACE_HALF_D * s + pad
        ) return true
        // Anno 1800 Industrial Smelter & Iron Foundry footprint (strictly outside locked ±72 x ±62 village)
        if (abs(x - SMELTER_X) <= SMELTER_HALF_W * s + pad &&
            abs(z - SMELTER_Z) <= SMELTER_HALF_D * s + pad
        ) return true
        // Anno 1800 Sunlit Fruit Orchard footprint (strictly outside locked ±72 x ±62 village)
        if (abs(x - ORCHARD_X) <= ORCHARD_HALF_W * s + pad &&
            abs(z - ORCHARD_Z) <= ORCHARD_HALF_D * s + pad
        ) return true
        // Anno 1800 Water-Powered Timber Sawmill footprint (strictly outside locked ±72 x ±62 village)
        if (abs(x - SAWMILL_X) <= SAWMILL_HALF_W * s + pad &&
            abs(z - SAWMILL_Z) <= SAWMILL_HALF_D * s + pad
        ) return true
        // Anno 1800 Medical Clinic & Infirmary footprint (strictly outside locked ±72 x ±62 village)
        if (abs(x - CLINIC_X) <= CLINIC_HALF_W * s + pad &&
            abs(z - CLINIC_Z) <= CLINIC_HALF_D * s + pad
        ) return true
        // Anno 1800 Small, Medium, and Large Warehouse footprints (strictly outside locked ±72 x ±62 village)
        if (abs(x - SMALL_WAREHOUSE_X) <= SMALL_WAREHOUSE_HALF_W * s + pad &&
            abs(z - SMALL_WAREHOUSE_Z) <= SMALL_WAREHOUSE_HALF_D * s + pad
        ) return true
        if (abs(x - MEDIUM_WAREHOUSE_X) <= MEDIUM_WAREHOUSE_HALF_W * s + pad &&
            abs(z - MEDIUM_WAREHOUSE_Z) <= MEDIUM_WAREHOUSE_HALF_D * s + pad
        ) return true
        if (abs(x - LARGE_WAREHOUSE_X) <= LARGE_WAREHOUSE_HALF_W * s + pad &&
            abs(z - LARGE_WAREHOUSE_Z) <= LARGE_WAREHOUSE_HALF_D * s + pad
        ) return true
        // Anno 1800 Artisan Pottery Workshop & Kiln Estate footprint (strictly outside locked ±72 x ±62 village)
        if (abs(x - POTTERY_X) <= POTTERY_HALF_W * s + pad &&
            abs(z - POTTERY_Z) <= POTTERY_HALF_D * s + pad
        ) return true
        // Anno 1800 Grand Glassworks & Crystal Foundry footprint (strictly outside locked ±72 x ±62 village)
        if (abs(x - GLASSWORKS_X) <= GLASSWORKS_HALF_W * s + pad &&
            abs(z - GLASSWORKS_Z) <= GLASSWORKS_HALF_D * s + pad
        ) return true
        // Anno 1800 Woodland Mushroom Cultivation Farm footprint (strictly outside locked ±72 x ±62 village)
        if (abs(x - MUSHROOM_FARM_X) <= MUSHROOM_FARM_HALF_W * s + pad &&
            abs(z - MUSHROOM_FARM_Z) <= MUSHROOM_FARM_HALF_D * s + pad
        ) return true
        // Anno 1800 Silkworm Farm, Weaving Mill & Garment Workshop footprints (NE Silk & Textile Boulevard)
        if (abs(x - SILKWORM_FARM_X) <= SILKWORM_FARM_HALF_W * s + pad &&
            abs(z - SILKWORM_FARM_Z) <= SILKWORM_FARM_HALF_D * s + pad
        ) return true
        if (abs(x - WEAVING_MILL_X) <= WEAVING_MILL_HALF_W * s + pad &&
            abs(z - WEAVING_MILL_Z) <= WEAVING_MILL_HALF_D * s + pad
        ) return true
        if (abs(x - GARMENT_WORKSHOP_X) <= GARMENT_WORKSHOP_HALF_W * s + pad &&
            abs(z - GARMENT_WORKSHOP_Z) <= GARMENT_WORKSHOP_HALF_D * s + pad
        ) return true
        // Anno 1800 Sunlit Vineyard Estate & Grand Estate Winery footprints (SW Agricultural Terrace)
        if (abs(x - VINEYARD_X) <= VINEYARD_HALF_W * s + pad &&
            abs(z - VINEYARD_Z) <= VINEYARD_HALF_D * s + pad
        ) return true
        if (abs(x - WINERY_X) <= WINERY_HALF_W * s + pad &&
            abs(z - WINERY_Z) <= WINERY_HALF_D * s + pad
        ) return true
        // Anno 1800 Riverfront Trading Post, Harbor & Shipyard footprints along the eastern southbound river
        if (isNearHarborOrShipyard(x, z, extraPad = 6f)) return true
        // Coastal Salt Pan, Coastal Sugarcane Plantation & ALL 74 Multi-Continent Flower Meadows
        if (isNearCoastalEstate(x, z, extraPad = 6f)) return true
        for (i in flowerMeadowSites.indices) {
            val fm = flowerMeadowSites[i]
            val clearR = fm.radius * 0.94f + 3f
            val dx = x - fm.x
            if (abs(dx) >= clearR) continue
            val dz = z - fm.z
            if (abs(dz) >= clearR) continue
            if (dx * dx + dz * dz < clearR * clearR) return true
        }
        // Keep random forest trees strictly clear of all 16 Mudland / Mudflat Zones ("진흙지대")
        for (i in mudflatSites.indices) {
            val mf = mudflatSites[i]
            val clearR = max(mf.rx, mf.rz) * 0.96f + 4f
            val dx = x - mf.x
            if (abs(dx) >= clearR) continue
            val dz = z - mf.z
            if (abs(dz) >= clearR) continue
            if (dx * dx + dz * dz < clearR * clearR) return true
        }
        // Expanded Aurelia Mainland Terrain Zones (O(1) spatial grid lookup + squared distance, zero sqrt/hypot)
        if (abs(x) < 5600f && abs(z) < 4400f) {
            val gx = ((x - EZ_MIN_X) * EZ_INV_CELL_X).toInt().coerceIn(0, EZ_GRID_COLS - 1)
            val gz = ((z - EZ_MIN_Z) * EZ_INV_CELL_Z).toInt().coerceIn(0, EZ_GRID_ROWS - 1)
            val bucket = expandedZoneGrid[gz * EZ_GRID_COLS + gx]
            if (bucket != null) {
                val zones = expandedAureliaZones
                for (bi in bucket.indices) {
                    val ez = zones[bucket[bi]]
                    val clearR = when (ez.kind) {
                        ExpandedZoneKind.FOREST -> ez.radius * 0.92f
                        ExpandedZoneKind.IRON_MINE -> 72f
                        ExpandedZoneKind.GRANITE_QUARRY -> 76f
                    }
                    val dx = x - ez.x
                    if (abs(dx) >= clearR) continue
                    val dz = z - ez.z
                    if (abs(dz) >= clearR) continue
                    if (dx * dx + dz * dz < clearR * clearR) return true
                }
            }
        } else if (abs(x) < HALF_W && abs(z) < HALF_D) {
            // Outer 4-Continent Ultra-Detailed Terrain Zones (O(1) spatial grid lookup)
            val gx = ((x + HALF_W) * OZ_INV_CELL_X).toInt().coerceIn(0, OZ_GRID_COLS - 1)
            val gz = ((z + HALF_D) * OZ_INV_CELL_Z).toInt().coerceIn(0, OZ_GRID_ROWS - 1)
            val bucket = outerZoneGrid[gz * OZ_GRID_COLS + gx]
            if (bucket != null) {
                val zones = expandedOuterZones
                for (bi in bucket.indices) {
                    val ez = zones[bucket[bi]]
                    val clearR = when (ez.kind) {
                        ExpandedZoneKind.FOREST -> ez.radius * 0.92f
                        ExpandedZoneKind.IRON_MINE -> 76f
                        ExpandedZoneKind.GRANITE_QUARRY -> 80f
                    }
                    val dx = x - ez.x
                    if (abs(dx) >= clearR) continue
                    val dz = z - ez.z
                    if (abs(dz) >= clearR) continue
                    if (dx * dx + dz * dz < clearR * clearR) return true
                }
            }
        }
        // Keep random trees & props strictly clear of all 12 Grand Winding Rivers (Aurelia + 4 Outer Continents)
        val rOut = riverQueryTls.get()!!
        for (river in expandedRivers) {
            if (river.closestTo(x, z, rOut)) {
                val effW = river.effectiveHalfWidthAt(rOut[1])
                if (rOut[0] < max(effW * 1.38f, effW + 68f)) return true
            }
        }
        // Keep random trees clear of all 14 Scenic Expanded Lakes
        for (lake in expandedLakes) {
            if (abs(x - lake.x) > lake.maxBoundR || abs(z - lake.z) > lake.maxBoundR) continue
            if (lake.normDist(x, z) < 1.14f) return true
        }
        return false
    }

    /**
     * Returns true if (x, z) lies inside or within [extraMargin] units of any of the 12 Grand Rivers.
     * Guarantees zero buildings, structures, mines, quarries, cabins, or river-obstructing props ever appear on a river.
     */
    fun isNearAnyExpandedRiver(x: Float, z: Float, extraMargin: Float = 0f): Boolean {
        if (abs(x) > HALF_W || abs(z) > HALF_D) return false
        val rOut = riverQueryTls.get()!!
        for (river in expandedRivers) {
            if (x < river.minX - extraMargin || x > river.maxX + extraMargin ||
                z < river.minZ - extraMargin || z > river.maxZ + extraMargin
            ) continue
            if (river.closestTo(x, z, rOut)) {
                val effW = river.effectiveHalfWidthAt(rOut[1])
                if (rOut[0] < max(effW * 1.24f, effW + 46f) + extraMargin) return true
            }
        }
        return false
    }

    /**
     * Returns the water surface elevation if (x, z) lies inside any of the 12 Grand Rivers
     * or 14 Scenic Expanded Lakes (for underwater shadow culling), or null if on dry land.
     */
    fun expandedWaterSurfaceYOrNull(x: Float, z: Float): Float? {
        if (abs(x) < 300f && abs(z) < 300f) return null
        if (abs(x) > HALF_W || abs(z) > HALF_D) return null
        for (lake in expandedLakes) {
            if (abs(x - lake.x) > lake.maxBoundR || abs(z - lake.z) > lake.maxBoundR) continue
            if (lake.normDist(x, z) < 1.12f) return lake.waterY
        }
        val rOut = riverQueryTls.get()!!
        for (river in expandedRivers) {
            if (river.closestTo(x, z, rOut)) {
                val effW = river.effectiveHalfWidthAt(rOut[1])
                if (rOut[0] < max(effW * 1.28f, effW + 52f)) return river.waterYAtT(rOut[1])
            }
        }
        return null
    }

    internal fun calibrateExpandedLakeWaterY(lake: ExpandedLakeSpec): Float {
        var minRim = Float.POSITIVE_INFINITY
        var sumRim = 0f
        val samples = 24
        for (i in 0 until samples) {
            val ang = (i.toFloat() / samples) * (PI.toFloat() * 2f)
            val rx = lake.shorePointX(ang, 1.08f)
            val rz = lake.shorePointZ(ang, 1.08f)
            val h = sampleNaturalContinentBaseElevation(rx, rz)
            if (h < minRim) minRim = h
            sumRim += h
        }
        val avgRim = sumRim / samples
        return max(3.5f, lerp(minRim - 0.8f, avgRim - 2.2f, 0.25f))
    }

    internal fun calibrateExpandedRiverWaterY(river: ExpandedRiverSpec): FloatArray {
        val oceanY = -0.85f
        val n = ExpandedRiverSpec.SEGMENTS
        val raw = FloatArray(n + 1)
        for (i in 0..n) {
            val t = i.toFloat() / n
            val cx = river.ptsX[i]; val cz = river.ptsZ[i]
            if (!cx.isFinite() || !cz.isFinite()) {
                raw[i] = oceanY
                continue
            }
            val mask = continentMask(cx, cz)
            if (!mask.isFinite() || mask <= 0.02f) {
                raw[i] = oceanY
                continue
            }
            val ang = river.tangentAngleAt(t)
            val nx = -sin(ang); val nz = cos(ang)
            val bankOff = max(12f, river.effectiveHalfWidthAt(t) * 1.15f)
            val hC = sampleNaturalContinentBaseElevation(cx, cz)
            val hL = sampleNaturalContinentBaseElevation(cx - nx * bankOff, cz - nz * bankOff)
            val hR = sampleNaturalContinentBaseElevation(cx + nx * bankOff, cz + nz * bankOff)
            val cutDown = lerp(1.05f, 1.95f, smoothstep(0.05f, 0.35f, t))
            val baseWy = max(oceanY, min(hC, min(hL, hR)) - cutDown)
            // Smoothly converge to exact ocean surface level y = -0.85f as the river reaches the coast!
            val coastFade = smoothstep(0.03f, 0.24f, mask)
            val candidate = lerp(oceanY, baseWy, coastFade)
            raw[i] = if (candidate.isFinite()) candidate else oceanY
        }
        // Smooth longitudinal elevation profile (prevents sudden vertical steps & floating water ledges)
        val smooth = FloatArray(n + 1)
        for (i in 0..n) {
            val rad = if (i < 20) 3 else 6
            var acc = 0f; var w = 0f
            for (k in -rad..rad) {
                val j = (i + k).coerceIn(0, n)
                val wt = (rad + 1 - abs(k)).toFloat()
                val v = raw[j]
                if (v.isFinite()) {
                    acc += v * wt; w += wt
                }
            }
            val avg = if (w > 0f) acc / w else oceanY
            val cx = river.ptsX[i]; val cz = river.ptsZ[i]
            val coastFade = if (cx.isFinite() && cz.isFinite()) smoothstep(0.02f, 0.20f, continentMask(cx, cz)) else 0f
            val finalY = lerp(oceanY, avg, coastFade)
            smooth[i] = if (finalY.isFinite()) finalY else oceanY
        }
        return smooth
    }

    // =========================================================================
    // 4 GRAND WINDING CARDINAL RIVERS FLOWING FROM THE CENTRAL MOUNTAIN TO THE SEA
    // (North, East, South, West — 1 each, deeply meandering S-curves via Catmull-Rom splines!)
    // Strictly avoids the locked ±620 inner valley, all 5 inner towns, and all 36 curated anchors!
    // =========================================================================
    val expandedRivers: List<ExpandedRiverSpec> = listOf(
        // 1. NORTH RIVER: Springs right at the Northern entrance/base of the Central Mountain -> winds North to Northern Ocean
        ExpandedRiverSpec(
            id = "river_north_sea",
            nameKo = "북부 대하천",
            subtitleKo = "중앙 산 입구 발원 · 구불구불 북부 대양으로 흐르는 순수 자연 대하천",
            waypoints = arrayOf(
                floatArrayOf(180f, -1320f),
                floatArrayOf(220f, -1680f),
                floatArrayOf(-140f, -1960f),
                floatArrayOf(-1080f, -2140f),
                floatArrayOf(-1180f, -2760f),
                floatArrayOf(-260f, -3120f),
                floatArrayOf(520f, -3460f),
                floatArrayOf(80f, -3960f),
                floatArrayOf(-380f, -4480f),
                floatArrayOf(-220f, -5050f)
            ),
            meanderAmp = 76f,
            meanderFreq = 4.2f,
            meanderPhase = 0.6f,
            baseHalfWidth = 112f,
            bridgeTs = floatArrayOf(),
            millTs = floatArrayOf(),
            accentHex = 0xFF3E9FD4,
            rngSeed = 82101,
            baseSeed = 45101
        ),
        // 2. EAST RIVER: Springs right at the Eastern entrance/base of the Central Mountain -> winds East to Eastern Ocean
        ExpandedRiverSpec(
            id = "river_east_sea",
            nameKo = "동부 대하천",
            subtitleKo = "중앙 산 입구 발원 · 구불구불 동부 대양으로 흐르는 순수 자연 대하천",
            waypoints = arrayOf(
                floatArrayOf(1350f, -880f),
                floatArrayOf(1740f, -1040f),
                floatArrayOf(2060f, -720f),
                floatArrayOf(2360f, -360f),
                floatArrayOf(2880f, -220f),
                floatArrayOf(3340f, 380f),
                floatArrayOf(4160f, 640f),
                floatArrayOf(4860f, 120f),
                floatArrayOf(5340f, -360f),
                floatArrayOf(5880f, -80f),
                floatArrayOf(6550f, -220f)
            ),
            meanderAmp = 82f,
            meanderFreq = 4.4f,
            meanderPhase = 1.4f,
            baseHalfWidth = 116f,
            bridgeTs = floatArrayOf(),
            millTs = floatArrayOf(),
            accentHex = 0xFF3C9CD2,
            rngSeed = 82147,
            baseSeed = 45301
        ),
        // 3. SOUTH RIVER: Springs right at the Southern entrance/base of the Central Mountain -> winds around heartland to Southern Ocean
        ExpandedRiverSpec(
            id = "river_south_sea",
            nameKo = "남부 대하천",
            subtitleKo = "중앙 산 입구 발원 · 구불구불 남부 대양으로 흐르는 순수 자연 대하천",
            waypoints = arrayOf(
                floatArrayOf(660f, -455f),
                floatArrayOf(1080f, -220f),
                floatArrayOf(1320f, 360f),
                floatArrayOf(840f, 940f),
                floatArrayOf(160f, 920f),
                floatArrayOf(-680f, 1280f),
                floatArrayOf(-620f, 1980f),
                floatArrayOf(-440f, 2680f),
                floatArrayOf(200f, 3280f),
                floatArrayOf(-220f, 3980f),
                floatArrayOf(160f, 4520f),
                floatArrayOf(-80f, 5100f)
            ),
            meanderAmp = 74f,
            meanderFreq = 4.5f,
            meanderPhase = -0.8f,
            baseHalfWidth = 112f,
            bridgeTs = floatArrayOf(),
            millTs = floatArrayOf(),
            accentHex = 0xFF389BD0,
            rngSeed = 82193,
            baseSeed = 45501
        ),
        // 4. WEST RIVER: Springs right at the Western entrance/base of the Central Mountain -> winds West to Western Ocean
        ExpandedRiverSpec(
            id = "river_west_sea",
            nameKo = "서부 대하천",
            subtitleKo = "중앙 산 입구 발원 · 구불구불 서부 대양으로 흐르는 순수 자연 대하천",
            waypoints = arrayOf(
                floatArrayOf(-1150f, -810f),
                floatArrayOf(-1540f, -860f),
                floatArrayOf(-1920f, -1260f),
                floatArrayOf(-2580f, -1280f),
                floatArrayOf(-2980f, -520f),
                floatArrayOf(-3440f, -120f),
                floatArrayOf(-3960f, -640f),
                floatArrayOf(-4760f, -720f),
                floatArrayOf(-5380f, -220f),
                floatArrayOf(-6550f, -420f)
            ),
            meanderAmp = 80f,
            meanderFreq = 4.3f,
            meanderPhase = 2.2f,
            baseHalfWidth = 116f,
            bridgeTs = floatArrayOf(),
            millTs = floatArrayOf(),
            accentHex = 0xFF3A9AD0,
            rngSeed = 82241,
            baseSeed = 45701
        ),
        // =========================================================================
        // 8 GRAND WINDING RIVERS ACROSS THE 4 EQUAL-SIZED OUTER CONTINENTS (2 EACH)
        // Exact same silky Catmull-Rom ribbon & flowing-water shader quality as Aurelia!
        // =========================================================================
        // 5. NORDHEIM WEST GLACIAL RIVER (NW Crescent Spine -> Central Fjord Sea)
        ExpandedRiverSpec(
            id = "river_nordheim_fjord",
            nameKo = "노르드 빙하 대하천",
            subtitleKo = "노르드하임 서부 설산 발원 · 중앙 피오르드 만으로 흐르는 빙하 대하천",
            waypoints = arrayOf(
                floatArrayOf(-18200f, -13800f),
                floatArrayOf(-17400f, -13100f),
                floatArrayOf(-16600f, -12100f),
                floatArrayOf(-16200f, -11200f),
                floatArrayOf(-15300f, -10800f),
                floatArrayOf(-14200f, -10500f),
                floatArrayOf(-13200f, -10100f)
            ),
            meanderAmp = 72f, meanderFreq = 3.8f, meanderPhase = 0.5f,
            baseHalfWidth = 108f, bridgeTs = floatArrayOf(), millTs = floatArrayOf(),
            accentHex = 0xFF54B6DB, rngSeed = 83101, baseSeed = 46101
        ),
        // 6. NORDHEIM NORTH TAIGA RIVER (Northern Arm -> Northeast Glacial Sea)
        ExpandedRiverSpec(
            id = "river_nordheim_north",
            nameKo = "노르드 북부 타이가 강",
            subtitleKo = "노르드하임 북부 고원 발원 · 북동 해안으로 굽이치는 청정 강",
            waypoints = arrayOf(
                floatArrayOf(-15200f, -14600f),
                floatArrayOf(-13800f, -14200f),
                floatArrayOf(-12400f, -14500f),
                floatArrayOf(-11200f, -13800f),
                floatArrayOf(-9800f, -13900f),
                floatArrayOf(-8600f, -13200f)
            ),
            meanderAmp = 74f, meanderFreq = 4.0f, meanderPhase = 1.7f,
            baseHalfWidth = 106f, bridgeTs = floatArrayOf(), millTs = floatArrayOf(),
            accentHex = 0xFF4EB0D6, rngSeed = 83147, baseSeed = 46201
        ),
        // 7. SOLARIS GRAND CANYON RIVER (NE Red Plateau -> Southern Sun Gulf)
        ExpandedRiverSpec(
            id = "river_solaris_canyon",
            nameKo = "솔라리스 대협곡 강",
            subtitleKo = "솔라리스 붉은 고원 발원 · 대협곡을 가로질러 남부 만으로 흐르는 강",
            waypoints = arrayOf(
                floatArrayOf(18600f, -13600f),
                floatArrayOf(17500f, -12600f),
                floatArrayOf(16400f, -11800f),
                floatArrayOf(15200f, -11200f),
                floatArrayOf(14400f, -10100f),
                floatArrayOf(13800f, -8900f),
                floatArrayOf(13300f, -7500f)
            ),
            meanderAmp = 78f, meanderFreq = 4.1f, meanderPhase = 0.9f,
            baseHalfWidth = 112f, bridgeTs = floatArrayOf(), millTs = floatArrayOf(),
            accentHex = 0xFF3E9FD2, rngSeed = 83201, baseSeed = 46301
        ),
        // 8. SOLARIS WEST RED-ROCK RIVER (Central Mesa -> Western Sea)
        ExpandedRiverSpec(
            id = "river_solaris_west",
            nameKo = "솔라리스 붉은 강",
            subtitleKo = "솔라리스 중앙 메사 발원 · 서부 협곡 해안으로 흐르는 대하천",
            waypoints = arrayOf(
                floatArrayOf(14400f, -13400f),
                floatArrayOf(13200f, -13000f),
                floatArrayOf(12100f, -12200f),
                floatArrayOf(10800f, -12500f),
                floatArrayOf(9600f, -11800f),
                floatArrayOf(8500f, -11400f)
            ),
            meanderAmp = 70f, meanderFreq = 3.9f, meanderPhase = 2.1f,
            baseHalfWidth = 104f, bridgeTs = floatArrayOf(), millTs = floatArrayOf(),
            accentHex = 0xFF3C98CA, rngSeed = 83247, baseSeed = 46401
        ),
        // 9. SAHARANIA GREAT OASIS NILE (Southern Savanna Horn -> Northern Sea)
        ExpandedRiverSpec(
            id = "river_saharania_nile",
            nameKo = "사하라니아 대오아시스 강",
            subtitleKo = "사하라니아 남부 사바나 발원 · 대사막을 가로질러 북부 바다로 흐르는 생명 강",
            waypoints = arrayOf(
                floatArrayOf(-12400f, 14600f),
                floatArrayOf(-13200f, 13400f),
                floatArrayOf(-13800f, 12000f),
                floatArrayOf(-14600f, 10600f),
                floatArrayOf(-14200f, 9100f),
                floatArrayOf(-14800f, 7600f),
                floatArrayOf(-14600f, 6400f)
            ),
            meanderAmp = 82f, meanderFreq = 4.3f, meanderPhase = 1.2f,
            baseHalfWidth = 118f, bridgeTs = floatArrayOf(), millTs = floatArrayOf(),
            accentHex = 0xFF38A4C8, rngSeed = 83301, baseSeed = 46501
        ),
        // 10. SAHARANIA WEST SAVANNA RIVER (Central Erg -> Southwest Gulf)
        ExpandedRiverSpec(
            id = "river_saharania_west",
            nameKo = "사하라 서부 오아시스 강",
            subtitleKo = "사하라니아 중앙 오아시스 발원 · 서남부 만으로 흐르는 강",
            waypoints = arrayOf(
                floatArrayOf(-15600f, 10200f),
                floatArrayOf(-16600f, 11000f),
                floatArrayOf(-17200f, 12100f),
                floatArrayOf(-18200f, 12900f),
                floatArrayOf(-19400f, 14000f)
            ),
            meanderAmp = 68f, meanderFreq = 3.6f, meanderPhase = -0.7f,
            baseHalfWidth = 104f, bridgeTs = floatArrayOf(), millTs = floatArrayOf(),
            accentHex = 0xFF3EA8CC, rngSeed = 83347, baseSeed = 46601
        ),
        // 11. VERDANTIA GREAT AMAZON RIVER (SE Highlands -> West Delta Bay)
        ExpandedRiverSpec(
            id = "river_verdantia_amazon",
            nameKo = "베르단티아 대정글 강",
            subtitleKo = "베르단티아 남동 열대우림 발원 · 서부 맹그로브 삼각주로 흐르는 거대 강",
            waypoints = arrayOf(
                floatArrayOf(18600f, 13800f),
                floatArrayOf(17200f, 13200f),
                floatArrayOf(15800f, 12600f),
                floatArrayOf(14400f, 11800f),
                floatArrayOf(12800f, 12200f),
                floatArrayOf(11200f, 11600f),
                floatArrayOf(9600f, 11400f)
            ),
            meanderAmp = 88f, meanderFreq = 4.4f, meanderPhase = 0.4f,
            baseHalfWidth = 122f, bridgeTs = floatArrayOf(), millTs = floatArrayOf(),
            accentHex = 0xFF2CB6AE, rngSeed = 83401, baseSeed = 46701
        ),
        // 12. VERDANTIA NORTH EMERALD RIVER (Central Rainforest -> North Coral Bay)
        ExpandedRiverSpec(
            id = "river_verdantia_north",
            nameKo = "베르단티아 에메랄드 강",
            subtitleKo = "베르단티아 중앙 우림 발원 · 북부 산호 만으로 흐르는 비취 강",
            waypoints = arrayOf(
                floatArrayOf(15600f, 11600f),
                floatArrayOf(15200f, 10400f),
                floatArrayOf(14600f, 9400f),
                floatArrayOf(15100f, 8300f),
                floatArrayOf(14800f, 7000f)
            ),
            meanderAmp = 72f, meanderFreq = 3.8f, meanderPhase = 2.4f,
            baseHalfWidth = 108f, bridgeTs = floatArrayOf(), millTs = floatArrayOf(),
            accentHex = 0xFF2EBAB2, rngSeed = 83447, baseSeed = 46801
        ),
        // =========================================================================
        // 8 GRAND WINDING RIVERS ACROSS THE 4 NEW AURELIA-STYLE TEMPERATE CONTINENTS
        // =========================================================================
        // 13. VALERIA WEST MEADOW RIVER (Northern Crown -> Western Emerald Coast)
        ExpandedRiverSpec(
            id = "river_valeria_west",
            nameKo = "발레리아 서부 대하천",
            subtitleKo = "발레리아 북부 능선 발원 · 초원 계곡을 지나 서부 해안으로 흐르는 맑은 강",
            waypoints = arrayOf(
                floatArrayOf(-2600f, -15200f),
                floatArrayOf(-3100f, -14100f),
                floatArrayOf(-3600f, -12900f),
                floatArrayOf(-4400f, -11800f),
                floatArrayOf(-5300f, -10800f),
                floatArrayOf(-6200f, -10100f)
            ),
            meanderAmp = 74f, meanderFreq = 4.0f, meanderPhase = 0.8f,
            baseHalfWidth = 110f, bridgeTs = floatArrayOf(), millTs = floatArrayOf(),
            accentHex = 0xFF3E9FD4, rngSeed = 83501, baseSeed = 46901
        ),
        // 14. VALERIA HORSESHOE BAY RIVER (NE Crown -> Central Sheltered Bay)
        ExpandedRiverSpec(
            id = "river_valeria_east",
            nameKo = "발레리아 초승달 강",
            subtitleKo = "발레리아 북동 고원 발원 · 남쪽 초승달 만으로 굽이치는 에메랄드 강",
            waypoints = arrayOf(
                floatArrayOf(3400f, -15000f),
                floatArrayOf(2800f, -13800f),
                floatArrayOf(2100f, -12800f),
                floatArrayOf(1500f, -11800f),
                floatArrayOf(800f, -10600f)
            ),
            meanderAmp = 72f, meanderFreq = 3.8f, meanderPhase = 1.9f,
            baseHalfWidth = 108f, bridgeTs = floatArrayOf(), millTs = floatArrayOf(),
            accentHex = 0xFF3C9CD2, rngSeed = 83547, baseSeed = 47001
        ),
        // 15. SYLVANIA NORTHWEST PENINSULA RIVER (Central Basin -> NW Cape Coast)
        ExpandedRiverSpec(
            id = "river_sylvania_nw",
            nameKo = "실바니아 북서 대하천",
            subtitleKo = "실바니아 중앙 구릉 발원 · 북서 반도를 가로질러 바다로 흐르는 강",
            waypoints = arrayOf(
                floatArrayOf(-1100f, 13200f),
                floatArrayOf(-1900f, 12200f),
                floatArrayOf(-2800f, 11200f),
                floatArrayOf(-3800f, 10200f),
                floatArrayOf(-4900f, 9200f),
                floatArrayOf(-5800f, 8400f)
            ),
            meanderAmp = 76f, meanderFreq = 4.1f, meanderPhase = 0.6f,
            baseHalfWidth = 112f, bridgeTs = floatArrayOf(), millTs = floatArrayOf(),
            accentHex = 0xFF389BD0, rngSeed = 83601, baseSeed = 47101
        ),
        // 16. SYLVANIA NORTHEAST PENINSULA RIVER (Central Highlands -> NE Headland Coast)
        ExpandedRiverSpec(
            id = "river_sylvania_ne",
            nameKo = "실바니아 청록 대하천",
            subtitleKo = "실바니아 중앙 고원 발원 · 북동 반도 초원을 관통해 흐르는 대하천",
            waypoints = arrayOf(
                floatArrayOf(1200f, 13400f),
                floatArrayOf(2100f, 12400f),
                floatArrayOf(3100f, 11400f),
                floatArrayOf(4200f, 10400f),
                floatArrayOf(5400f, 9400f),
                floatArrayOf(6200f, 8600f)
            ),
            meanderAmp = 74f, meanderFreq = 3.9f, meanderPhase = 2.2f,
            baseHalfWidth = 108f, bridgeTs = floatArrayOf(), millTs = floatArrayOf(),
            accentHex = 0xFF3A9AD0, rngSeed = 83647, baseSeed = 47201
        ),
        // 17. AVALON NORTHEAST CROWN RIVER (Central Neck -> NE Headland Ocean)
        ExpandedRiverSpec(
            id = "river_avalon_north",
            nameKo = "아발론 북동 대하천",
            subtitleKo = "아발론 중앙 구릉 발원 · 북동 곶 초원을 지나 대양으로 흐르는 강",
            waypoints = arrayOf(
                floatArrayOf(-21400f, 200f),
                floatArrayOf(-20400f, -600f),
                floatArrayOf(-19400f, -1500f),
                floatArrayOf(-18200f, -2200f),
                floatArrayOf(-16900f, -2900f),
                floatArrayOf(-15600f, -3800f)
            ),
            meanderAmp = 74f, meanderFreq = 4.0f, meanderPhase = 1.1f,
            baseHalfWidth = 110f, bridgeTs = floatArrayOf(), millTs = floatArrayOf(),
            accentHex = 0xFF3E9FD4, rngSeed = 83701, baseSeed = 47301
        ),
        // 18. AVALON SOUTHWEST GULF RIVER (SW Plateau -> SE Sheltered Gulf)
        ExpandedRiverSpec(
            id = "river_avalon_south",
            nameKo = "아발론 남부 초원 강",
            subtitleKo = "아발론 남서 고원 발원 · 초원 계곡을 따라 남동 만으로 흐르는 강",
            waypoints = arrayOf(
                floatArrayOf(-24400f, 2400f),
                floatArrayOf(-23200f, 2100f),
                floatArrayOf(-21800f, 2400f),
                floatArrayOf(-20400f, 2100f),
                floatArrayOf(-19000f, 2600f),
                floatArrayOf(-17600f, 3000f)
            ),
            meanderAmp = 72f, meanderFreq = 3.8f, meanderPhase = 2.6f,
            baseHalfWidth = 106f, bridgeTs = floatArrayOf(), millTs = floatArrayOf(),
            accentHex = 0xFF3C9CD2, rngSeed = 83747, baseSeed = 47401
        ),
        // 19. ELDORIA NORTHERN ARM RIVER (Western Spine -> NE Cape Coast)
        ExpandedRiverSpec(
            id = "river_eldoria_north",
            nameKo = "엘도리아 북부 대하천",
            subtitleKo = "엘도리아 서부 산록 발원 · 북쪽 만곡 반도를 따라 흐르는 맑은 강",
            waypoints = arrayOf(
                floatArrayOf(18200f, -1800f),
                floatArrayOf(19400f, -2500f),
                floatArrayOf(20800f, -3100f),
                floatArrayOf(22200f, -3400f),
                floatArrayOf(23800f, -3100f),
                floatArrayOf(25200f, -3800f)
            ),
            meanderAmp = 72f, meanderFreq = 3.9f, meanderPhase = 0.7f,
            baseHalfWidth = 108f, bridgeTs = floatArrayOf(), millTs = floatArrayOf(),
            accentHex = 0xFF389BD0, rngSeed = 83801, baseSeed = 47501
        ),
        // 20. ELDORIA INLAND SEA RIVER (SW Backbone -> Sheltered Emerald Inland Sea)
        ExpandedRiverSpec(
            id = "river_eldoria_inland",
            nameKo = "엘도리아 내해 대하천",
            subtitleKo = "엘도리아 남서 구릉 발원 · 중앙 에메랄드 내해로 흘러드는 강",
            waypoints = arrayOf(
                floatArrayOf(17800f, 2600f),
                floatArrayOf(18800f, 2200f),
                floatArrayOf(19800f, 1700f),
                floatArrayOf(20800f, 1100f),
                floatArrayOf(21800f, 500f)
            ),
            meanderAmp = 68f, meanderFreq = 3.6f, meanderPhase = 1.8f,
            baseHalfWidth = 106f, bridgeTs = floatArrayOf(), millTs = floatArrayOf(),
            accentHex = 0xFF3A9AD0, rngSeed = 83847, baseSeed = 47601
        )
    )

    // =========================================================================
    // 14 SCENIC EMERALD LAKES ACROSS AURELIA (6) & ALL 4 OUTER CONTINENTS (8)
    // =========================================================================
    val expandedLakes: List<ExpandedLakeSpec> = listOf(
        ExpandedLakeSpec(
            id = "lake_nw_silver",
            nameKo = "북서 은빛 호수",
            subtitleKo = "북서 고원 수정 호수 · 나무 낚시 부두 · 호반 보트하우스 · 나룻배",
            x = -2520f, z = -2420f, rx = 270f, rz = 188f, rot = 0.35f,
            pierAngle = 0.85f, wobblePhase = 0.7f, accentHex = 0xFF2FB8B2,
            rngSeed = 88101, baseSeed = 48101
        ),
        ExpandedLakeSpec(
            id = "lake_ne_crystal",
            nameKo = "북동 수정 호수",
            subtitleKo = "북동 계곡 맑은 호수 · 참나무 호반 · 나무 부두 · 나룻배",
            x = 2820f, z = -2680f, rx = 255f, rz = 178f, rot = -0.42f,
            pierAngle = 2.25f, wobblePhase = 1.9f, accentHex = 0xFF2CB4B0,
            rngSeed = 88147, baseSeed = 48301
        ),
        ExpandedLakeSpec(
            id = "lake_east_jade",
            nameKo = "동부 비취 호수",
            subtitleKo = "동부 평원 에메랄드 호수 · 낚시 부두 · 보트하우스 · 갈대숲",
            x = 2120f, z = 540f, rx = 230f, rz = 168f, rot = 0.28f,
            pierAngle = -2.45f, wobblePhase = 3.1f, accentHex = 0xFF32BEB4,
            rngSeed = 88193, baseSeed = 48501
        ),
        ExpandedLakeSpec(
            id = "lake_se_sapphire",
            nameKo = "남동 청옥 호수",
            subtitleKo = "남동 구릉 청옥 호수 · 나무 선착장 · 호반 오두막 · 나룻배",
            x = 2480f, z = 2760f, rx = 260f, rz = 185f, rot = -0.30f,
            pierAngle = -1.95f, wobblePhase = 4.2f, accentHex = 0xFF2AAEB2,
            rngSeed = 88241, baseSeed = 48701
        ),
        ExpandedLakeSpec(
            id = "lake_sw_mist",
            nameKo = "남서 안개 호수",
            subtitleKo = "남서 대평원 잔잔한 호수 · 나무 부두 · 갈대 호반 · 나룻배",
            x = -3340f, z = 1920f, rx = 260f, rz = 182f, rot = 0.45f,
            pierAngle = -0.65f, wobblePhase = 5.3f, accentHex = 0xFF2EB6B0,
            rngSeed = 88289, baseSeed = 48901
        ),
        ExpandedLakeSpec(
            id = "lake_west_moon",
            nameKo = "서부 달빛 호수",
            subtitleKo = "서부 구릉 초승달 호수 · 나무 선착장 · 보트하우스 · 나룻배",
            x = -2550f, z = 420f, rx = 220f, rz = 158f, rot = -0.25f,
            pierAngle = 0.45f, wobblePhase = 2.6f, accentHex = 0xFF30B8B4,
            rngSeed = 88337, baseSeed = 49101
        ),
        // --- 8 SCENIC OUTER-CONTINENT LAKES (2 PER CONTINENT) ---
        ExpandedLakeSpec(
            id = "lake_nordheim_glacier",
            nameKo = "노르드 빙하 호수",
            subtitleKo = "노르드하임 서부 수정 빙하 호수 · 전나무 호반 · 나무 선착장",
            x = -17400f, z = -9800f, rx = 285f, rz = 205f, rot = 0.30f,
            pierAngle = 0.75f, wobblePhase = 1.1f, accentHex = 0xFF4CC6D8,
            rngSeed = 89101, baseSeed = 50101
        ),
        ExpandedLakeSpec(
            id = "lake_nordheim_fjord",
            nameKo = "피오르드 수정 호수",
            subtitleKo = "노르드하임 북부 타이가 호수 · 보트하우스 · 나무 부두 · 나룻배",
            x = -12600f, z = -13400f, rx = 260f, rz = 185f, rot = -0.38f,
            pierAngle = 2.10f, wobblePhase = 2.7f, accentHex = 0xFF44BCD0,
            rngSeed = 89147, baseSeed = 50201
        ),
        ExpandedLakeSpec(
            id = "lake_solaris_rift",
            nameKo = "솔라리스 지구대 호수",
            subtitleKo = "솔라리스 동부 고원 청록 지구대 호수 · 붉은 암벽 호반 · 선착장",
            x = 17600f, z = -9800f, rx = 295f, rz = 205f, rot = -0.25f,
            pierAngle = -2.20f, wobblePhase = 3.4f, accentHex = 0xFF32B2C2,
            rngSeed = 89201, baseSeed = 50301
        ),
        ExpandedLakeSpec(
            id = "lake_solaris_mesa",
            nameKo = "붉은 메사 호수",
            subtitleKo = "솔라리스 서부 고원 오아시스 호수 · 나무 부두 · 나룻배",
            x = 11400f, z = -10400f, rx = 250f, rz = 178f, rot = 0.42f,
            pierAngle = 0.90f, wobblePhase = 4.6f, accentHex = 0xFF38B8C0,
            rngSeed = 89247, baseSeed = 50401
        ),
        ExpandedLakeSpec(
            id = "lake_saharania_oasis_west",
            nameKo = "황금 오아시스 호수",
            subtitleKo = "사하라니아 서부 사구 야자수 오아시스 · 에메랄드 물가 · 선착장",
            x = -17200f, z = 9200f, rx = 275f, rz = 195f, rot = 0.22f,
            pierAngle = -0.55f, wobblePhase = 1.8f, accentHex = 0xFF2EC2B0,
            rngSeed = 89301, baseSeed = 50501
        ),
        ExpandedLakeSpec(
            id = "lake_saharania_oasis_east",
            nameKo = "에메랄드 사바나 호수",
            subtitleKo = "사하라니아 동부 사바나 호수 · 야자수·아카시아 호반 · 보트하우스",
            x = -11800f, z = 9600f, rx = 260f, rz = 185f, rot = -0.32f,
            pierAngle = 2.45f, wobblePhase = 5.1f, accentHex = 0xFF30C4B4,
            rngSeed = 89347, baseSeed = 50601
        ),
        ExpandedLakeSpec(
            id = "lake_verdantia_emerald",
            nameKo = "베르단티아 비취 호수",
            subtitleKo = "베르단티아 북동 열대우림 호수 · 정글 수림 호반 · 나무 부두",
            x = 17400f, z = 9800f, rx = 285f, rz = 205f, rot = -0.28f,
            pierAngle = -1.75f, wobblePhase = 2.3f, accentHex = 0xFF28C0AC,
            rngSeed = 89401, baseSeed = 50701
        ),
        ExpandedLakeSpec(
            id = "lake_verdantia_lagoon",
            nameKo = "열대우림 에메랄드 석호",
            subtitleKo = "베르단티아 남서 맹그로브 호수 · 보트하우스 · 갈대숲 · 나룻배",
            x = 12800f, z = 13600f, rx = 275f, rz = 195f, rot = 0.36f,
            pierAngle = 0.65f, wobblePhase = 3.9f, accentHex = 0xFF2ABAB0,
            rngSeed = 89447, baseSeed = 50801
        ),
        // --- 8 SCENIC TEMPERATE LAKES ON THE 4 NEW AURELIA-STYLE CONTINENTS (2 EACH) ---
        ExpandedLakeSpec(
            id = "lake_valeria_crown",
            nameKo = "발레리아 왕관 호수",
            subtitleKo = "발레리아 서부 초원 수정 호수 · 참나무 호반 · 나무 선착장 · 나룻배",
            x = -4600f, z = -13200f, rx = 265f, rz = 190f, rot = 0.28f,
            pierAngle = 0.72f, wobblePhase = 1.4f, accentHex = 0xFF2FB8B2,
            rngSeed = 89501, baseSeed = 50901
        ),
        ExpandedLakeSpec(
            id = "lake_valeria_east",
            nameKo = "발레리아 에메랄드 호수",
            subtitleKo = "발레리아 동부 반도 호수 · 보트하우스 · 낚시 부두 · 나룻배",
            x = 4200f, z = -12400f, rx = 255f, rz = 182f, rot = -0.34f,
            pierAngle = 2.15f, wobblePhase = 2.9f, accentHex = 0xFF2CB4B0,
            rngSeed = 89547, baseSeed = 51001
        ),
        ExpandedLakeSpec(
            id = "lake_sylvania_west",
            nameKo = "실바니아 숲 호수",
            subtitleKo = "실바니아 서부 구릉 맑은 호수 · 참나무 호반 · 선착장 · 나룻배",
            x = -2600f, z = 12600f, rx = 260f, rz = 185f, rot = 0.40f,
            pierAngle = -0.75f, wobblePhase = 3.6f, accentHex = 0xFF30B8B4,
            rngSeed = 89601, baseSeed = 51101
        ),
        ExpandedLakeSpec(
            id = "lake_sylvania_south",
            nameKo = "실바니아 남부 호수",
            subtitleKo = "실바니아 남쪽 반도 청옥 호수 · 나무 부두 · 보트하우스 · 나룻배",
            x = 1200f, z = 16000f, rx = 255f, rz = 180f, rot = -0.26f,
            pierAngle = 1.85f, wobblePhase = 4.8f, accentHex = 0xFF2AAEB2,
            rngSeed = 89647, baseSeed = 51201
        ),
        ExpandedLakeSpec(
            id = "lake_avalon_mist",
            nameKo = "아발론 안개 호수",
            subtitleKo = "아발론 북동 평원 수정 호수 · 참나무·전나무 호반 · 선착장",
            x = -17600f, z = -1200f, rx = 265f, rz = 188f, rot = 0.32f,
            pierAngle = -2.10f, wobblePhase = 1.7f, accentHex = 0xFF2EB6B0,
            rngSeed = 89701, baseSeed = 51301
        ),
        ExpandedLakeSpec(
            id = "lake_avalon_meadow",
            nameKo = "아발론 초원 호수",
            subtitleKo = "아발론 남서 구릉 에메랄드 호수 · 보트하우스 · 나룻배",
            x = -22800f, z = 3400f, rx = 250f, rz = 178f, rot = -0.35f,
            pierAngle = 0.55f, wobblePhase = 5.2f, accentHex = 0xFF32BEB4,
            rngSeed = 89747, baseSeed = 51401
        ),
        ExpandedLakeSpec(
            id = "lake_eldoria_north",
            nameKo = "엘도리아 북부 호수",
            subtitleKo = "엘도리아 북부 반도 수정 호수 · 나무 낚시 부두 · 나룻배",
            x = 22400f, z = -2200f, rx = 255f, rz = 180f, rot = -0.28f,
            pierAngle = 2.30f, wobblePhase = 2.4f, accentHex = 0xFF2FB8B2,
            rngSeed = 89801, baseSeed = 51501
        ),
        ExpandedLakeSpec(
            id = "lake_eldoria_south",
            nameKo = "엘도리아 남부 호수",
            subtitleKo = "엘도리아 남부 초원 청옥 호수 · 보트하우스 · 나무 부두 · 나룻배",
            x = 22200f, z = 2800f, rx = 265f, rz = 186f, rot = 0.30f,
            pierAngle = -1.65f, wobblePhase = 4.1f, accentHex = 0xFF2CB4B0,
            rngSeed = 89847, baseSeed = 51601
        )
    )

    // =========================================================================
    // 75 BALANCED TERRAIN ZONES ACROSS THE 10x+ EXPANDED AURELIA MAIN CONTINENT
    // (25 Grand Primeval Forests, 25 Stepped Hematite Iron Mines, 25 Monumental Granite Quarries)
    // 36 curated anchors + 39 deterministic geography-verified, 8-sector balanced zones!
    // Strictly outside the locked ±620 heartland, all 5 inner Aurelia towns, and the Great River.
    // =========================================================================
    val expandedAureliaZones: List<ExpandedZoneSpec> by lazy {
        val zones = ArrayList<ExpandedZoneSpec>(75)
        // --- 36 CURATED ANCHOR ZONES (12 Forests + 12 Iron Mines + 12 Granite Quarries) ---
        zones.addAll(
            listOf(
                // 12 Curated Grand Forest Anchors
                ExpandedZoneSpec("forest_nw_inner", "북서 내곽 참나무 숲", "울창한 참나무·전나무 원시림 · 나무꾼 오두막", ExpandedZoneKind.FOREST, -1580f, -1680f, 185f, 0f, 0xFF428848, 41011, 14101),
                ExpandedZoneSpec("forest_ne_inner", "북동 계곡 수림", "북동 구릉 활엽·침엽 원시림 · 통나무 야적장", ExpandedZoneKind.FOREST, 940f, -2060f, 185f, 0f, 0xFF468C4B, 41023, 14401),
                ExpandedZoneSpec("forest_se_inner", "남동 언덕 삼림", "남동 평원 고목 수림 · 숲 오두막", ExpandedZoneKind.FOREST, 1380f, 980f, 185f, 0f, 0xFF448A49, 41039, 14701),
                ExpandedZoneSpec("forest_sw_inner", "남서 내곽 전나무 숲", "남서 완구릉 전나무·참나무 숲 · 숲길", ExpandedZoneKind.FOREST, -1260f, 1080f, 185f, 0f, 0xFF3E8446, 41051, 15001),
                ExpandedZoneSpec("forest_north", "북부 산록 대삼림", "북부 산맥 자락 거대 침엽·활엽 수림", ExpandedZoneKind.FOREST, -620f, -2380f, 205f, 0f, 0xFF387B41, 41081, 15301),
                ExpandedZoneSpec("forest_west", "서부 고대 삼림", "서부 평원 대원시림 · 나무꾼 오두막", ExpandedZoneKind.FOREST, -2220f, -480f, 210f, 0f, 0xFF3E8446, 41101, 15601),
                ExpandedZoneSpec("forest_sw", "남서부 전나무 숲", "울창한 남서부 원시림 · 통나무 야적장", ExpandedZoneKind.FOREST, -2180f, 1680f, 205f, 0f, 0xFF3A7E44, 41203, 15901),
                ExpandedZoneSpec("forest_ne", "북동부 왕실 수림", "북동 고원 참나무 대수림 · 산림 오두막", ExpandedZoneKind.FOREST, 2280f, -1880f, 210f, 0f, 0xFF478E4C, 41309, 16201),
                ExpandedZoneSpec("forest_se", "남동부 에메랄드 숲", "남동 구릉 울창한 대삼림 · 숲길", ExpandedZoneKind.FOREST, 2480f, 1580f, 205f, 0f, 0xFF438A4A, 41413, 16501),
                ExpandedZoneSpec("forest_south", "남부 대원시림", "남부 대평원 거대 원시림 · 고목 숲", ExpandedZoneKind.FOREST, 140f, 2580f, 215f, 0f, 0xFF36783F, 41519, 16801),
                ExpandedZoneSpec("forest_far_west", "서부 해안 대수림", "서부 해안 구릉 거대 원시림 · 목재 야적장", ExpandedZoneKind.FOREST, -4280f, -80f, 210f, 0f, 0xFF3C8245, 41611, 17101),
                ExpandedZoneSpec("forest_far_east", "동부 변경 대삼림", "동부 외곽 구릉 참나무·전나무 대삼림", ExpandedZoneKind.FOREST, 4180f, -180f, 210f, 0f, 0xFF458C4B, 41717, 17401),

                // 12 Curated Stepped Iron Mine Anchors
                ExpandedZoneSpec("iron_mine_north_inner", "북부 내곽 철광산", "북부 구릉 적철광 노천갱 · 광차 레일 · 제련소", ExpandedZoneKind.IRON_MINE, 1680f, -2380f, 114f, -1.45f, 0xFFB85D3B, 52009, 20101),
                ExpandedZoneSpec("iron_mine_south_inner", "남부 내곽 철광산", "남부 능선 적철광 갱도 · 협궤 선로 · 용광로", ExpandedZoneKind.IRON_MINE, -120f, 1680f, 114f, 1.68f, 0xFFBC603D, 52027, 20401),
                ExpandedZoneSpec("iron_mine_east_inner", "동부 내곽 철광산", "동부 계곡 적철광 노천갱 · 권양탑 · 주조소", ExpandedZoneKind.IRON_MINE, 1540f, -460f, 114f, 0.32f, 0xFFB45836, 52051, 20701),
                ExpandedZoneSpec("iron_mine_west_inner", "서부 내곽 철광산", "서부 구릉 적철광 절벽 · 광차 레일 · 제련소", ExpandedZoneKind.IRON_MINE, -1680f, -140f, 114f, 2.98f, 0xFFC06440, 52069, 21001),
                ExpandedZoneSpec("iron_mine_nw", "북서부 적철광산", "북서 계단식 적철광 노천갱 · 광차 레일 · 용광로", ExpandedZoneKind.IRON_MINE, -1850f, -2150f, 118f, 2.15f, 0xFFB85D3B, 52103, 21301),
                ExpandedZoneSpec("iron_mine_sw_mid", "남서부 능선 철광산", "남서 적철광 절벽 · 협궤 철도 · 제련소", ExpandedZoneKind.IRON_MINE, -2980f, 880f, 118f, 2.68f, 0xFFBE623F, 52147, 21601),
                ExpandedZoneSpec("iron_mine_ne_mid", "북동부 적철광산", "북동 고원 노천 철광 · 광차 선로 · 주조소", ExpandedZoneKind.IRON_MINE, 2580f, -940f, 118f, -0.42f, 0xFFB65B38, 52183, 21901),
                ExpandedZoneSpec("iron_mine_se", "남동부 계곡 철광산", "남동 계곡 노천 철광 · 광차 선로 · 제련소", ExpandedZoneKind.IRON_MINE, 1420f, 2320f, 118f, -0.72f, 0xFFBC603D, 52237, 22201),
                ExpandedZoneSpec("iron_mine_west", "서부 고원 철광산", "서부 외곽 능선 철광 갱도 · 권양탑 · 제련소", ExpandedZoneKind.IRON_MINE, -3920f, 1080f, 122f, 2.55f, 0xFFC06440, 52289, 22501),
                ExpandedZoneSpec("iron_mine_east", "동부 능선 철광산", "동부 외곽 적철광 절벽 · 협궤 철도 · 주조소", ExpandedZoneKind.IRON_MINE, 3480f, -720f, 122f, 0.48f, 0xFFB45836, 52311, 22801),
                ExpandedZoneSpec("iron_mine_far_north", "북부 산록 대철광산", "북부 산맥 자락 대형 적철광 노천갱 · 용광로", ExpandedZoneKind.IRON_MINE, 1260f, -2780f, 120f, -1.18f, 0xFFB85D3B, 52363, 23101),
                ExpandedZoneSpec("iron_mine_far_sw", "남서 변경 철광산", "남서 해안 구릉 적철광산 · 광차 레일 · 제련소", ExpandedZoneKind.IRON_MINE, -2620f, 2720f, 120f, 2.35f, 0xFFBE613E, 52417, 23401),

                // 12 Curated Monumental Granite Quarry Anchors
                ExpandedZoneSpec("quarry_west_inner", "서부 내곽 화강암 석산", "서부 구릉 계단식 화강암 절벽 · 채석 기중기", ExpandedZoneKind.GRANITE_QUARRY, -1820f, 520f, 118f, 2.82f, 0xFFB2B8BE, 63011, 25101),
                ExpandedZoneSpec("quarry_ne_inner", "북동 내곽 화강암 석산", "북동 암벽 계단식 화강암 석산 · 석공 작업장", ExpandedZoneKind.GRANITE_QUARRY, 1380f, -1680f, 118f, -0.82f, 0xFFAAB2B9, 63029, 25401),
                ExpandedZoneSpec("quarry_se_inner", "남동 내곽 화강암 석산", "남동 구릉 화강암 채석장 · 석재 더미 · 기중기", ExpandedZoneKind.GRANITE_QUARRY, 1840f, 1480f, 118f, 0.68f, 0xFFB6BCC2, 63047, 25701),
                ExpandedZoneSpec("quarry_south_inner", "남부 내곽 화강암 석산", "남부 언덕 계단식 화강암 석산 · 석재 야적장", ExpandedZoneKind.GRANITE_QUARRY, 680f, 1520f, 118f, 1.18f, 0xFFAEC0C8, 63067, 26001),
                ExpandedZoneSpec("quarry_north", "북부 고산 화강암 석산", "거대 계단식 화강암 절벽 · 채석 기중기 · 석공소", ExpandedZoneKind.GRANITE_QUARRY, 280f, -2420f, 124f, -1.35f, 0xFFB2B8BE, 63107, 26301),
                ExpandedZoneSpec("quarry_sw", "남서부 화강암 석산", "남서 구릉 계단식 석산 · 채석 절벽 · 석재 더미", ExpandedZoneKind.GRANITE_QUARRY, -1320f, 2320f, 122f, 2.10f, 0xFFB6BCC2, 63149, 26601),
                ExpandedZoneSpec("quarry_nw_mid", "북서부 암벽 석산", "북서 고원 화강암 산괴 · 이중 기중기 · 석공소", ExpandedZoneKind.GRANITE_QUARRY, -3120f, -1620f, 124f, -2.45f, 0xFFA8B0B7, 63199, 26901),
                ExpandedZoneSpec("quarry_east_mid", "동부 고원 화강암 석산", "동부 능선 계단식 화강암 석산 · 석재 레일", ExpandedZoneKind.GRANITE_QUARRY, 2860f, 920f, 122f, 0.35f, 0xFFB4BAC0, 63241, 27201),
                ExpandedZoneSpec("quarry_ne", "북동부 절벽 석산", "북동 외곽 화강암 암봉 · 석재 야적장 · 기중기", ExpandedZoneKind.GRANITE_QUARRY, 3680f, -2080f, 126f, -0.52f, 0xFFAAB2B9, 63281, 27501),
                ExpandedZoneSpec("quarry_west", "서부 해안 절벽 석산", "서부 외곽 암벽 화강암 산괴 · 대형 기중기", ExpandedZoneKind.GRANITE_QUARRY, -4180f, -1280f, 126f, 2.85f, 0xFFA6AEB6, 63313, 27801),
                ExpandedZoneSpec("quarry_far_south", "남부 변경 화강암 석산", "남부 해안 구릉 계단식 석산 · 석재 야적장", ExpandedZoneKind.GRANITE_QUARRY, -520f, 3260f, 124f, 1.78f, 0xFFB0B7BD, 63367, 28101),
                ExpandedZoneSpec("quarry_far_se", "남동 변경 절벽 석산", "남동 외곽 화강암 절벽 · 채석 기중기 · 석공소", ExpandedZoneKind.GRANITE_QUARRY, 3320f, 2280f, 124f, 0.88f, 0xFFAEB5BC, 63419, 28401)
            )
        )

        // --- 39 ADDITIONAL GEOGRAPHY-VERIFIED, 8-SECTOR BALANCED ZONES (+13 Each -> 25/25/25 = 75 Total) ---
        val lockedTowns = arrayOf(
            floatArrayOf(-420f, -680f),
            floatArrayOf(780f, 340f),
            floatArrayOf(-1120f, -280f),
            floatArrayOf(560f, -720f),
            floatArrayOf(-640f, 560f)
        )
        val sectorNames = arrayOf("동부", "남동부", "남부", "남서부", "서부", "북서부", "북부", "북동부")
        val sectorCounts = Array(3) { IntArray(8) }
        fun sectorOf(x: Float, z: Float): Int {
            var a = kotlin.math.atan2(z, x)
            if (a < 0f) a += (PI * 2.0).toFloat()
            return (((a / (PI * 2.0).toFloat()) * 8f + 0.5f).toInt()) and 7
        }
        for (z in zones) {
            sectorCounts[z.kind.ordinal][sectorOf(z.x, z.z)]++
        }

        val rng = FastRng(948271)
        val kindCycle = arrayOf(ExpandedZoneKind.FOREST, ExpandedZoneKind.IRON_MINE, ExpandedZoneKind.GRANITE_QUARRY)
        var extraSeq = 1
        // 13 rounds x 3 kinds = 39 balanced extra zones (25 Forests + 25 Iron Mines + 25 Granite Quarries)
        for (round in 0 until 13) {
            for (kind in kindCycle) {
                // Pick the compass sector with fewest existing zones of this kind for uniform balance
                val counts = sectorCounts[kind.ordinal]
                var minCnt = Int.MAX_VALUE
                for (c in counts) if (c < minCnt) minCnt = c
                val startSec = (round * 3 + kind.ordinal * 2) and 7
                var targetSector = startSec
                for (k in 0 until 8) {
                    val s = (startSec + k) and 7
                    if (counts[s] == minCnt) {
                        targetSector = s
                        break
                    }
                }

                var placed = false
                for (attempt in 0 until 260) {
                    // First 160 attempts target the least-populated sector; fallback searches whole mainland
                    val sec = if (attempt < 160) targetSector else (rng.nextInt(8))
                    val baseAng = (sec * (PI / 4.0)).toFloat()
                    val ang = baseAng + (rng.nextFloat() - 0.5f) * 0.72f
                    // Stratified radial rings from inner-mid (920) to outer frontier (4850)
                    val ringBias = ((round + attempt) % 4)
                    val minR = when (ringBias) {
                        0 -> 940f
                        1 -> 1650f
                        2 -> 2550f
                        else -> 3400f
                    }
                    val maxR = when (ringBias) {
                        0 -> 1750f
                        1 -> 2650f
                        2 -> 3600f
                        else -> 4850f
                    }
                    val rad = minR + rng.nextFloat() * (maxR - minR)
                    val cx = cos(ang) * rad * 1.06f
                    val cz = sin(ang) * rad * 0.84f

                    // 1. Strictly outside locked ±620 heartland (extra safety margin ±700)
                    if (abs(cx) < 700f && abs(cz) < 700f) continue
                    // 2. Strictly inside expanded Aurelia dry mainland (never ocean, beach, or coastal cliff)
                    if (abs(cx) > 5150f || abs(cz) > 3850f) continue
                    if (continentMask(cx, cz) < 0.25f) continue
                    // 3. Keep clear of central alpine mountain & far-north alpine snow peaks
                    if (isOnCentralAureliaMountain(cx, cz, margin = 240f)) continue
                    if (cz < -3000f && abs(cx) < 3350f) continue
                    // 4. Keep clear of the Aurelia Great River channel
                    if (cx in 580f..5980f) {
                        val riverCenterZ = -580f + sin(cx * 0.0018f) * 260f + min(cx - 180f, 2200f) * 0.34f + max(0f, cx - 2380f) * 0.14f
                        if (abs(cz - riverCenterZ) < 340f) continue
                    }
                    // 5. Keep clear of all 5 locked inner Aurelia towns
                    var nearTown = false
                    for (t in lockedTowns) {
                        if (hypot(cx - t[0], cz - t[1]) < 320f) {
                            nearTown = true
                            break
                        }
                    }
                    if (nearTown) continue
                    // 5B. Keep clear of all 4 Grand Winding Cardinal Rivers & 6 Scenic Lakes
                    var nearFreshwater = false
                    val rTmp = FloatArray(2)
                    for (river in expandedRivers) {
                        if (river.closestTo(cx, cz, rTmp)) {
                            val effW = river.effectiveHalfWidthAt(rTmp[1])
                            if (rTmp[0] < effW + 340f) {
                                nearFreshwater = true
                                break
                            }
                        }
                    }
                    if (!nearFreshwater) {
                        for (lake in expandedLakes) {
                            if (hypot(cx - lake.x, cz - lake.z) < max(lake.rx, lake.rz) + 280f) {
                                nearFreshwater = true
                                break
                            }
                        }
                    }
                    if (nearFreshwater) continue
                    // 6. Enforce clean pairwise spacing across all 75 zones
                    var tooClose = false
                    for (ex in zones) {
                        val minGap = if (kind == ExpandedZoneKind.FOREST || ex.kind == ExpandedZoneKind.FOREST) 480f else 415f
                        if (hypot(cx - ex.x, cz - ex.z) < minGap) {
                            tooClose = true
                            break
                        }
                    }
                    if (tooClose) continue

                    val actualSec = sectorOf(cx, cz)
                    val secLabel = sectorNames[actualSec]
                    val idxNum = extraSeq++
                    val zoneRadius = when (kind) {
                        ExpandedZoneKind.FOREST -> 185f + rng.nextFloat() * 32f
                        ExpandedZoneKind.IRON_MINE -> 114f + rng.nextFloat() * 10f
                        ExpandedZoneKind.GRANITE_QUARRY -> 118f + rng.nextFloat() * 10f
                    }
                    val rot = (rng.nextFloat() - 0.5f) * (PI * 2.0).toFloat()
                    val idPrefix: String
                    val nameKo: String
                    val subKo: String
                    val accent: Long
                    when (kind) {
                        ExpandedZoneKind.FOREST -> {
                            idPrefix = "forest_auto_$idxNum"
                            nameKo = "$secLabel 원시 삼림"
                            subKo = "$secLabel 구릉 참나무·전나무 대원시림 · 나무꾼 오두막"
                            accent = 0xFF3F8647L
                        }
                        ExpandedZoneKind.IRON_MINE -> {
                            idPrefix = "iron_mine_auto_$idxNum"
                            nameKo = "$secLabel 적철광산"
                            subKo = "$secLabel 능선 계단식 적철광 노천갱 · 광차 레일 · 제련소"
                            accent = 0xFFBA5F3CL
                        }
                        ExpandedZoneKind.GRANITE_QUARRY -> {
                            idPrefix = "quarry_auto_$idxNum"
                            nameKo = "$secLabel 화강암 석산"
                            subKo = "$secLabel 암벽 계단식 화강암 절벽 · 채석 기중기 · 석공소"
                            accent = 0xFFB0B6BCL
                        }
                    }
                    zones.add(
                        ExpandedZoneSpec(
                            id = idPrefix,
                            nameKo = nameKo,
                            subtitleKo = subKo,
                            kind = kind,
                            x = cx,
                            z = cz,
                            radius = zoneRadius,
                            rot = if (kind == ExpandedZoneKind.FOREST) 0f else rot,
                            accentHex = accent,
                            rngSeed = 71000 + idxNum * 137,
                            baseSeed = 31000 + idxNum * 311
                        )
                    )
                    sectorCounts[kind.ordinal][actualSec]++
                    placed = true
                    break
                }
                if (!placed) continue
            }
        }
        zones
    }

    // Uniform 2D spatial acceleration grid for the 75 expanded Aurelia zones (O(1) lookup vs 75-zone scan)
    private const val EZ_GRID_COLS = 24
    private const val EZ_GRID_ROWS = 20
    private const val EZ_MIN_X = -5600f
    private const val EZ_MIN_Z = -4400f
    private const val EZ_INV_CELL_X = EZ_GRID_COLS / 11200f
    private const val EZ_INV_CELL_Z = EZ_GRID_ROWS / 8800f

    private val expandedZoneGrid: Array<IntArray?> by lazy {
        val lists = Array<ArrayList<Int>?>(EZ_GRID_COLS * EZ_GRID_ROWS) { null }
        val zones = expandedAureliaZones
        for (i in zones.indices) {
            val ez = zones[i]
            val maxR = ez.radius + 58f
            val x0 = floor((ez.x - maxR - EZ_MIN_X) * EZ_INV_CELL_X).toInt().coerceIn(0, EZ_GRID_COLS - 1)
            val x1 = floor((ez.x + maxR - EZ_MIN_X) * EZ_INV_CELL_X).toInt().coerceIn(0, EZ_GRID_COLS - 1)
            val z0 = floor((ez.z - maxR - EZ_MIN_Z) * EZ_INV_CELL_Z).toInt().coerceIn(0, EZ_GRID_ROWS - 1)
            val z1 = floor((ez.z + maxR - EZ_MIN_Z) * EZ_INV_CELL_Z).toInt().coerceIn(0, EZ_GRID_ROWS - 1)
            for (gz in z0..z1) {
                val row = gz * EZ_GRID_COLS
                for (gx in x0..x1) {
                    val cell = row + gx
                    val bucket = lists[cell] ?: ArrayList<Int>(2).also { lists[cell] = it }
                    bucket.add(i)
                }
            }
        }
        Array(lists.size) { idx ->
            val b = lists[idx]
            if (b == null) null else IntArray(b.size) { b[it] }
        }
    }

    // =========================================================================
    // 40 ULTRA-DETAILED OUTER-CONTINENT TERRAIN ZONES (10 PER CONTINENT:
    // 4 Grand Biome Forests + 3 Stepped Iron Mines + 3 Monumental Quarries each)
    // Geography-verified on dry, non-river, non-lake land across all 4 continents!
    // =========================================================================
    val expandedOuterZones: List<ExpandedZoneSpec> by lazy {
        val zones = ArrayList<ExpandedZoneSpec>(40)
        data class ContinentBox(
            val idPrefix: String,
            val labelKo: String,
            val minX: Float, val maxX: Float,
            val minZ: Float, val maxZ: Float,
            val forestLabel: String,
            val forestSub: String,
            val forestAccent: Long
        )
        val boxes = arrayOf(
            ContinentBox("nord", "노르드하임", TIER4_MIN_X + 700f, TIER4_MAX_X - 700f, TIER4_MIN_Z + 700f, TIER4_MAX_Z - 700f, "타이가 대수림", "노르드하임 전나무·가문비 원시림 · 나무꾼 오두막", 0xFF3E8A68L),
            ContinentBox("sol", "솔라리스", TIER5_MIN_X + 700f, TIER5_MAX_X - 700f, TIER5_MIN_Z + 700f, TIER5_MAX_Z - 700f, "고원 삼림", "솔라리스 붉은 고원 계곡 수림 · 나무꾼 오두막", 0xFF6A9446L),
            ContinentBox("sah", "사하라니아", TIER6_MIN_X + 700f, TIER6_MAX_X - 700f, TIER6_MIN_Z + 700f, TIER6_MAX_Z - 700f, "오아시스 수림", "사하라니아 야자수·아카시아 대수림 · 사막 오두막", 0xFF569E48L),
            ContinentBox("verd", "베르단티아", TIER7_MIN_X + 700f, TIER7_MAX_X - 700f, TIER7_MIN_Z + 700f, TIER7_MAX_Z - 700f, "열대 대원시림", "베르단티아 울창한 열대우림 거목 군락 · 정글 오두막", 0xFF2D8C4CL),
            ContinentBox("val", "발레리아", TIER8_MIN_X + 700f, TIER8_MAX_X - 700f, TIER8_MIN_Z + 700f, TIER8_MAX_Z - 700f, "원시 삼림", "발레리아 온대 참나무·전나무 대원시림 · 나무꾼 오두막", 0xFF428848L),
            ContinentBox("syl", "실바니아", TIER9_MIN_X + 700f, TIER9_MAX_X - 700f, TIER9_MIN_Z + 700f, TIER9_MAX_Z - 700f, "원시 삼림", "실바니아 온대 참나무·전나무 대원시림 · 나무꾼 오두막", 0xFF428848L),
            ContinentBox("ava", "아발론", TIER10_MIN_X + 700f, TIER10_MAX_X - 700f, TIER10_MIN_Z + 700f, TIER10_MAX_Z - 700f, "원시 삼림", "아발론 온대 참나무·전나무 대원시림 · 나무꾼 오두막", 0xFF428848L),
            ContinentBox("eld", "엘도리아", TIER11_MIN_X + 700f, TIER11_MAX_X - 700f, TIER11_MIN_Z + 700f, TIER11_MAX_Z - 700f, "원시 삼림", "엘도리아 온대 참나무·전나무 대원시림 · 나무꾼 오두막", 0xFF428848L)
        )
        val kindPlan = arrayOf(
            ExpandedZoneKind.FOREST, ExpandedZoneKind.FOREST, ExpandedZoneKind.FOREST, ExpandedZoneKind.FOREST,
            ExpandedZoneKind.IRON_MINE, ExpandedZoneKind.IRON_MINE, ExpandedZoneKind.IRON_MINE,
            ExpandedZoneKind.GRANITE_QUARRY, ExpandedZoneKind.GRANITE_QUARRY, ExpandedZoneKind.GRANITE_QUARRY
        )
        val rng = FastRng(614923)
        var seq = 1
        val rTmp = FloatArray(2)
        for (box in boxes) {
            val cZones = ArrayList<ExpandedZoneSpec>(10)
            for (kIdx in kindPlan.indices) {
                val kind = kindPlan[kIdx]
                for (attempt in 0 until 280) {
                    val cx = box.minX + rng.nextFloat() * (box.maxX - box.minX)
                    val cz = box.minZ + rng.nextFloat() * (box.maxZ - box.minZ)
                    val m = continentMask(cx, cz)
                    if (m < 0.24f) continue
                    val baseH = sampleNaturalContinentBaseElevation(cx, cz)
                    if (baseH < 12f || baseH > 195f) continue
                    // Keep strictly clear of all 12 rivers & 14 lakes
                    var blocked = false
                    for (river in expandedRivers) {
                        if (river.closestTo(cx, cz, rTmp)) {
                            val effW = river.effectiveHalfWidthAt(rTmp[1])
                            if (rTmp[0] < effW + 340f) { blocked = true; break }
                        }
                    }
                    if (blocked) continue
                    for (lake in expandedLakes) {
                        if (hypot(cx - lake.x, cz - lake.z) < max(lake.rx, lake.rz) + 320f) { blocked = true; break }
                    }
                    if (blocked) continue
                    // Enforce spacious distribution across the continent
                    for (ex in cZones) {
                        if (hypot(cx - ex.x, cz - ex.z) < 1150f) { blocked = true; break }
                    }
                    if (blocked) continue

                    val idxNum = seq++
                    val zoneRadius = when (kind) {
                        ExpandedZoneKind.FOREST -> 205f + rng.nextFloat() * 35f
                        ExpandedZoneKind.IRON_MINE -> 122f + rng.nextFloat() * 12f
                        ExpandedZoneKind.GRANITE_QUARRY -> 126f + rng.nextFloat() * 12f
                    }
                    val rot = (rng.nextFloat() - 0.5f) * (PI * 2.0).toFloat()
                    val nameKo: String
                    val subKo: String
                    val accent: Long
                    when (kind) {
                        ExpandedZoneKind.FOREST -> {
                            nameKo = "${box.labelKo} ${box.forestLabel}"
                            subKo = box.forestSub
                            accent = box.forestAccent
                        }
                        ExpandedZoneKind.IRON_MINE -> {
                            nameKo = "${box.labelKo} 적철광산"
                            subKo = "${box.labelKo} 계단식 적철광 노천갱 · 광차 레일 · 제련소"
                            accent = 0xFFBA5F3CL
                        }
                        ExpandedZoneKind.GRANITE_QUARRY -> {
                            nameKo = "${box.labelKo} 화강암 석산"
                            subKo = "${box.labelKo} 계단식 암벽 채석장 · 대형 기중기 · 석공소"
                            accent = 0xFFB0B6BCL
                        }
                    }
                    val spec = ExpandedZoneSpec(
                        id = "${box.idPrefix}_zone_$idxNum",
                        nameKo = nameKo,
                        subtitleKo = subKo,
                        kind = kind,
                        x = cx,
                        z = cz,
                        radius = zoneRadius,
                        rot = if (kind == ExpandedZoneKind.FOREST) 0f else rot,
                        accentHex = accent,
                        rngSeed = 78000 + idxNum * 151,
                        baseSeed = 38000 + idxNum * 317
                    )
                    cZones.add(spec)
                    zones.add(spec)
                    break
                }
            }
        }
        zones
    }

    val allExpandedZones: List<ExpandedZoneSpec> by lazy {
        ArrayList<ExpandedZoneSpec>(expandedAureliaZones.size + expandedOuterZones.size).apply {
            addAll(expandedAureliaZones)
            addAll(expandedOuterZones)
        }
    }

    // Uniform 2D spatial acceleration grid for outer-continent 40 zones (O(1) lookup)
    private const val OZ_GRID_COLS = 36
    private const val OZ_GRID_ROWS = 30
    private const val OZ_INV_CELL_X = OZ_GRID_COLS / WORLD_WIDTH
    private const val OZ_INV_CELL_Z = OZ_GRID_ROWS / WORLD_DEPTH

    private val outerZoneGrid: Array<IntArray?> by lazy {
        val lists = Array<ArrayList<Int>?>(OZ_GRID_COLS * OZ_GRID_ROWS) { null }
        val zones = expandedOuterZones
        for (i in zones.indices) {
            val ez = zones[i]
            val maxR = ez.radius + 64f
            val x0 = floor((ez.x - maxR + HALF_W) * OZ_INV_CELL_X).toInt().coerceIn(0, OZ_GRID_COLS - 1)
            val x1 = floor((ez.x + maxR + HALF_W) * OZ_INV_CELL_X).toInt().coerceIn(0, OZ_GRID_COLS - 1)
            val z0 = floor((ez.z - maxR + HALF_D) * OZ_INV_CELL_Z).toInt().coerceIn(0, OZ_GRID_ROWS - 1)
            val z1 = floor((ez.z + maxR + HALF_D) * OZ_INV_CELL_Z).toInt().coerceIn(0, OZ_GRID_ROWS - 1)
            for (gz in z0..z1) {
                val row = gz * OZ_GRID_COLS
                for (gx in x0..x1) {
                    val cell = row + gx
                    val bucket = lists[cell] ?: ArrayList<Int>(2).also { lists[cell] = it }
                    bucket.add(i)
                }
            }
        }
        Array(lists.size) { idx ->
            val b = lists[idx]
            if (b == null) null else IntArray(b.size) { b[it] }
        }
    }

    private val riverQueryTls = ThreadLocal.withInitial { FloatArray(2) }

    // 13-tier GPU terrain vertex height cache — exact 50u resolution on Aurelia AND all 8 outer continents!
    private val tier0HeightCache = FloatArray(145 * 145) { Float.NaN }
    private val tier1HeightCache = FloatArray(217 * 217) { Float.NaN }
    private val tier2HeightCache = FloatArray(265 * 217) { Float.NaN }
    private val tier3LHeightCache = FloatArray(151 * 241) { Float.NaN }
    private val tier3RHeightCache = FloatArray(151 * 241) { Float.NaN }
    private val tier4HeightCache = FloatArray(265 * 217) { Float.NaN }
    private val tier5HeightCache = FloatArray(265 * 217) { Float.NaN }
    private val tier6HeightCache = FloatArray(265 * 217) { Float.NaN }
    private val tier7HeightCache = FloatArray(265 * 217) { Float.NaN }
    private val tier8HeightCache = FloatArray(265 * 217) { Float.NaN }
    private val tier9HeightCache = FloatArray(265 * 217) { Float.NaN }
    private val tier10HeightCache = FloatArray(265 * 217) { Float.NaN }
    private val tier11HeightCache = FloatArray(265 * 217) { Float.NaN }

    internal fun cacheTierGridHeights(tier: Int, heights: FloatArray) {
        val dst = when (tier) {
            0 -> tier0HeightCache
            1 -> tier1HeightCache
            2 -> tier2HeightCache
            3 -> tier3LHeightCache
            4 -> tier4HeightCache
            5 -> tier5HeightCache
            6 -> tier6HeightCache
            7 -> tier7HeightCache
            8 -> tier8HeightCache
            9 -> tier9HeightCache
            10 -> tier10HeightCache
            11 -> tier11HeightCache
            else -> tier3RHeightCache
        }
        if (dst.size == heights.size) {
            for (i in heights.indices) {
                val h = heights[i]
                dst[i] = if (h.isFinite()) h else 0f
            }
        }
    }

    private fun cachedTierHeight(cache: FloatArray, vx: Int, ix: Int, iz: Int, wx: Float, wz: Float): Float {
        val idx = iz * vx + ix
        val h = cache[idx]
        if (h.isFinite()) return h
        val computed = sampleTerrain(wx, wz).height
        val safe = if (computed.isFinite()) computed else 0f
        cache[idx] = safe
        return safe
    }

    /** Pre-warms all lazy geography tables once so parallel terrain builders suffer zero lock contention. */
    fun warmUpCaches() {
        expandedZoneGrid
        outerZoneGrid
        for (r in expandedRivers) r.waterProfile
        for (l in expandedLakes) l.waterY
        tradingPostSite
        harborSite
        shipyardSite
        saltPanSite
        sugarcaneSite
        sandQuarrySite
        coralReefSites
        flowerMeadowSites
        polarIcebergs
    }

    private fun fastDist(dx: Float, dz: Float): Float = sqrt(dx * dx + dz * dz)

    // Key navigable destinations for the World Atlas HUD
    val landmarks: List<WorldLandmarkPoint> by lazy {
        listOf(
            WorldLandmarkPoint("village", "아노 마을", "중앙 왕관 대륙 · 온대 평원", 2.5f, 8.5f, 102f, 0xFFE5C17B),
            WorldLandmarkPoint("town_hall", "아노 시청", "월드 최대 규모 메인 3층 대시청 · 쌍둥이 구리 돔 날개관 · 초대형 4면 시계 종탑 · 왕립 시민 광장", TOWN_HALL_X, TOWN_HALL_Z + 2f, 56f, 0xFFB85B46),
            WorldLandmarkPoint("cattle_ranch", "아노 소 목장", "얼룩 젖소 · 황소 목초지 · 외양간 · 풍차 급수대", CATTLE_RANCH_X, CATTLE_RANCH_Z, 46f, 0xFF9C7648),
            WorldLandmarkPoint("pig_farm", "아노 돼지 농장", "진흙 목장 · 초정밀 분홍·얼룩 돼지 · 진흙 웅덩이 · 테라코타 돈사", PIG_FARM_X, PIG_FARM_Z, 44f, 0xFFD98B84),
            WorldLandmarkPoint("poultry_farm", "아노 양계장", "방목 닭장 · 수탉·암탉·병아리 무리 · 모이통 · 달걀 선별 오두막", POULTRY_FARM_X, POULTRY_FARM_Z, 40f, 0xFFE6B552),
            WorldLandmarkPoint("horse_stable", "아노 마구간", "6칸 개방형 목조 마구간 · 건초 도르래 · 편자 대장간 · 마차고 · 급수대 · 방목 말과 망아지", HORSE_STABLE_X, HORSE_STABLE_Z, 45f, 0xFFA66B3C),
            WorldLandmarkPoint("barracks", "아노 보병 병영", "검병 전용 병영 · 2층 병영 본관 · 연병장 · 목인 검술 훈련 · 검 무기고 · 검병대", BARRACKS_X, BARRACKS_Z + 1f, 45f, 0xFFC43B3B),
            WorldLandmarkPoint("archery_barracks", "아노 궁수 훈련소", "궁수 전용 훈련소 · 장궁 사격장 · 8개 과녁 · 화살 비행 사격 훈련 · 궁수대", ARCHERY_BARRACKS_X, ARCHERY_BARRACKS_Z + 1f, 45f, 0xFF2B8A4E),
            WorldLandmarkPoint("spear_barracks", "아노 창병 병영", "창병 전용 병영 · 2층 창병 본관 · 장창 찌르기 훈련장 · 창 무기고 · 창병대", SPEAR_BARRACKS_X, SPEAR_BARRACKS_Z + 1f, 45f, 0xFF2E5DB8),
            WorldLandmarkPoint("cavalry_barracks", "아노 기병 훈련소", "기병 전용 훈련소 · 2층 왕립 마구간 · 타원 마장 질주 · 장애물 도약 · 기마 창병대", CAVALRY_BARRACKS_X, CAVALRY_BARRACKS_Z + 1f, 48f, 0xFF8C243B),
            WorldLandmarkPoint("siege_workshop", "아노 공성제작소", "대형 공성 병기 제작관 · 실시간 발사 투석기 · 공성추 · 공성탑 · 발리스타 · 대장간 · 공병대", SIEGE_WORKSHOP_X, SIEGE_WORKSHOP_Z + 1f, 48f, 0xFFD07A28),
            WorldLandmarkPoint("rally_point", "아노 병력 집결지", "4개 병과 집결 구역 · 사령관 천막 · 중앙 나침반 광장 · 황실 대군기 · 군수 보급 마차 · 집결 개선문", RALLY_POINT_X, RALLY_POINT_Z + 1f, 52f, 0xFFC89B3C),
            WorldLandmarkPoint("marketplace", "아노 대시장", "초정밀 부채꼴 석재 광장 · 바로크 2층 아케이드 본관·4면 시계종탑 · 16각 사자 분수대 · 10개 길드 간판 노점 · 덮개 마차 · 상인·시민 20명", MARKETPLACE_X, MARKETPLACE_Z + 1f, 46f, 0xFFE29638),
            WorldLandmarkPoint("smelter", "아노 제련소", "초정밀 빅토리아 벽돌·리벳 강철 제련관 · 쌍둥이 벽돌 굴뚝 · 대형 용광로·열풍로·풀무 · 쇳물 주조장·도가니 기중기 · 광석 경사 레일·광차 · 모루·주괴 마차 · 제련공 8명", SMELTER_X, SMELTER_Z + 1f, 48f, 0xFFD95B26),
            WorldLandmarkPoint("orchard", "아노 과수원", "24그루 사과·배·복숭아 과수 숲 · 2층 사과주 양조·선별관 · 수확 사다리·과일 마차 · 양봉장 · 농부", ORCHARD_X, ORCHARD_Z + 1f, 46f, 0xFF66A832),
            WorldLandmarkPoint("sawmill", "아노 제재소", "실시간 회전 물레방아 수로 · 개방형 제재소 본관 · 목재 기중기 · 통나무·각재 건조장 · 벌목·제재공", SAWMILL_X, SAWMILL_Z + 1f, 46f, 0xFFA8763E),
            WorldLandmarkPoint("clinic", "아노 의료소", "2층 적십자 중앙 병원관 · 구리 돔 종탑 · 약초 치유 정원·온실 · 구급 마차 · 의사와 간호사", CLINIC_X, CLINIC_Z + 1f, 44f, 0xFFD63B3B),
            WorldLandmarkPoint("small_warehouse", "소형 창고", "단층 반목조 소형 보관고 · 다락 도르래·곡물 자루 · 목재 하역대 · 수레와 오크통", SMALL_WAREHOUSE_X, SMALL_WAREHOUSE_Z + 1f, 34f, 0xFFC28C4E),
            WorldLandmarkPoint("medium_warehouse", "중형 창고", "2층 붉은 벽돌 상업 창고 · 쌍둥이 호이스트·회전 크레인 · 덮개 화물 마차 · 하역장 · 검수원", MEDIUM_WAREHOUSE_X, MEDIUM_WAREHOUSE_Z + 1f, 42f, 0xFFB8633B),
            WorldLandmarkPoint("large_warehouse", "대형 창고", "3층 황실 대물류창고 · 중앙 시계 지휘탑 · 쌍둥이 갠트리 크레인 · 화물 철도·화차 · 물류 작업반", LARGE_WAREHOUSE_X, LARGE_WAREHOUSE_Z + 1f, 54f, 0xFF7D5A44),
            WorldLandmarkPoint("trading_post", "아노 무역소", "강변 대무역회관(콘토르) · 황금 시계종탑 · 항구·조선소 인접 부두 · 천막 경매장 · 무역 범선 · 상단 인부", tradingPostSite.centerX, tradingPostSite.centerZ, 88f, 0xFFC98B2E),
            WorldLandmarkPoint("harbor", "아노 항구", "동부 강변 석조 부두 · 세관·항만청 · 줄무늬 등대 · 3개 목조 잔교 · 회전 크레인 · 정박 범선 2척 · 항만 인부", harborSite.centerX, harborSite.centerZ, 88f, 0xFF2F84C4),
            WorldLandmarkPoint("shipyard", "아노 조선소", "대형 선박 건조관 · 2기 경사 진수대(선대) · 건조 중인 3돛 범선 뼈대·비계 · 대형 갠트리 크레인 · 의장 부두 · 조선공", shipyardSite.centerX, shipyardSite.centerZ, 92f, 0xFF9E5A34),
            WorldLandmarkPoint("pottery", "아노 도예 공방", "2층 도예·유약 공방관 · 물레 작업장 4기 · 쌍둥이 돔 벽돌 가마 · 점토 수비조 · 청자·백자·테라코타 건조대 · 도공", POTTERY_X, POTTERY_Z + 1f, 44f, 0xFFCC6838),
            WorldLandmarkPoint("glassworks", "아노 유리 제작소", "채광창 붉은 벽돌 유리 본관 · 원뿔형 대형 유리 용해 가마 굴뚝 · 규사 모래 저장고 · 유리 블로잉 작업대·냉각 수조 · 판유리·스테인드글라스 진열관 · 유리 장인", GLASSWORKS_X, GLASSWORKS_Z + 1f, 46f, 0xFF56C2DC),
            WorldLandmarkPoint("mushroom_farm", "아노 버섯 재배장", "2층 균사 접종·건조 본관 · 그늘 버섯 재배사 2동 · 참나무 원목 표고 재배장 · 원목 침수 수조 · 햇볕 건조대·수확 마차 · 재배 농부", MUSHROOM_FARM_X, MUSHROOM_FARM_Z + 1f, 44f, 0xFF8E6A42),
            WorldLandmarkPoint("silkworm_farm", "아노 누에 농가", "2층 통풍 잠실 본관 · 뽕나무 과수원 14그루 · 대나무 누에 채반 · 고치 삶기·제사 가마솥 · 실뽑기 물레 · 누에 농부", SILKWORM_FARM_X, SILKWORM_FARM_Z + 1f, 45f, 0xFF7CB84E),
            WorldLandmarkPoint("weaving_mill", "아노 직조 공장", "톱니 채광창 붉은 벽돌 방직공장 · 대형 굴뚝·증기 플라이휠 · 동력 베틀 3기 · 4색 천연 염색 수조 · 오색 비단 건조대 · 직공", WEAVING_MILL_X, WEAVING_MILL_Z + 1f, 46f, 0xFF3A6FA8),
            WorldLandmarkPoint("garment_workshop", "아노 의류 제작소", "프랑스식 망사르 지붕 양장 본관 · 고급 비단 재단실 · 6기 마네킹 의상 쇼룸 · 의복 행거 · 중앙 정원 분수 · 재단사와 재봉사", GARMENT_WORKSHOP_X, GARMENT_WORKSHOP_Z + 1f, 44f, 0xFFB83E5E),
            WorldLandmarkPoint("vineyard", "아노 포도 재배지", "8열 햇볕 포도 덩굴 시렁 · 주렁주렁 익은 보랏빛 포도송이 · 2층 포도원 관리관·파고라 · 포도 수확 마차 · 포도원 농부", VINEYARD_X, VINEYARD_Z + 1f, 46f, 0xFF7B3B8C),
            WorldLandmarkPoint("winery", "아노 양조장", "2층 석조·반목조 와인 양조 본관 · 구리 종탑·굴뚝 · 대형 나사 포도 압착기 · 발효조 3기 · 오크통 숙성고 · 양조사", WINERY_X, WINERY_Z + 1f, 46f, 0xFF8C243E),
            WorldLandmarkPoint("salt_pan", "아노 염전", "해안가 바닷물 증발지·결정지 9면 · 하얀 천일염 소금 산 · 해수 양수 풍차 · 소금 창고·잔교 · 염전 인부", saltPanSite.centerX, saltPanSite.centerZ, 68f, 0xFF88D4E8),
            WorldLandmarkPoint("sugarcane_farm", "아노 사탕수수 재배지", "해안가 햇볕 사탕수수 밭 · 관개 수로 · 2층 제당소·압착 물레방아 · 당밀 가마솥 · 사탕수수 농부", sugarcaneSite.centerX, sugarcaneSite.centerZ, 68f, 0xFF56B846),
            WorldLandmarkPoint("sand_quarry", "아노 모래 채굴장", "메인 대륙 황금 해안 모래 채굴장 · 계단식 채사장 · 목조 모래 선별·채사탑 · 쌍둥이 기중기 · 모래 광차 레일 · 모래 세척조 · 선적 잔교·바지선", sandQuarrySite.centerX, sandQuarrySite.centerZ, 72f, 0xFFE6C273),
            WorldLandmarkPoint("coral_reef", "아노 산호초 지대", "투명한 옥빛 바다 속 사슴뿔·테이블·뇌산호·부채산호 군락 · 대왕조개 · 흰동가리·블루탱·나비고기·가오리 대군무", coralReefSites[0].x, coralReefSites[0].z, 138f, 0xFFFF6E7F),
            WorldLandmarkPoint("whale_sea", "고래·상어 해역", "깊은 푸른 바다 · 도약하는 혹등고래·대왕고래·범고래 무리 · 등지느러미를 드러낸 백상아리·산호 상어", whaleSeaSite[0], whaleSeaSite[1], 195f, 0xFF1F6FA8),
            WorldLandmarkPoint("flower_meadow", "아노 꽃지대", "장미·튤립·해바라기·수국·백합·라벤더·양귀비·수선화 12종 초정밀 꽃밭 · 양봉 벌통 · 꿀벌과 나비 군무", HERO_FLOWER_X, HERO_FLOWER_Z, 56f, 0xFFE8568C),
            WorldLandmarkPoint("flower_south_grand", "아노 대꽃밭", "광활한 왕립 식물원 꽃 평원 · 12종 초정밀 다층 꽃 군락 · 정원 아치 · 양봉 벌통 · 꿀벌 대군무", GRAND_FLOWER_X, GRAND_FLOWER_Z, 78f, 0xFFFF6BA8),
            WorldLandmarkPoint("mudflat_hero", "아노 진흙지대", "촉촉한 충적 진흙 늪지 · 반짝이는 빗물 진흙 웅덩이 · 나무 판자길 · 부들·갈대 군락 · 버드나무", HERO_MUDFLAT_X, HERO_MUDFLAT_Z, 94f, 0xFF7B5A3C),
            WorldLandmarkPoint("mudflat_coastal", "해안 갯벌 진흙지대", "바닷가 조간대 진흙 갯벌 · 반짝이는 갯골 물웅덩이 · 조개껍데기와 목조 갯벌 잔교 · 염생 갈대숲", coastalMudflatSite.centerX, coastalMudflatSite.centerZ, 118f, 0xFF6B6254),
            WorldLandmarkPoint("forest", "깊은 숲", "참나무·전나무 원시림 · 나무꾼 오두막", FOREST_X, FOREST_Z, 128f, 0xFF4B8E4B),
            WorldLandmarkPoint("iron_mine", "철광산", "적철광 갱도 · 광차 레일 · 제련소", IRON_MINE_X, IRON_MINE_Z, 126f, 0xFFB85D3B),
            WorldLandmarkPoint("meadow", "야생화 초원", "바람에 흔들리는 들꽃 언덕 · 목장 울타리", MEADOW_X, MEADOW_Z, 124f, 0xFF8CC850),
            WorldLandmarkPoint("lake", "에메랄드 호수", "잔잔한 수정 호수 · 나무 부두 · 나룻배", LAKE_X - 18f, LAKE_Z + 12f, 138f, 0xFF2FB8B2),
            WorldLandmarkPoint("stone_quarry", "화강암 석산", "계단식 화강암 절벽 · 채석장 기중기", QUARRY_X - 12f, QUARRY_Z + 8f, 140f, 0xFFB2B8BE),
        // Navigable Expanded Main Continent & 8 Equal-Sized Distinct Outer Continents (4 Sister Temperate + 4 Biome Continents)
        WorldLandmarkPoint("aurelia", "아우렐리아 대륙", "중앙 메인 대륙 · 4대 강 · 6대 호수 · 석산·철광·숲 75", 0f, 0f, 8800f, 0xFF88B866),
        WorldLandmarkPoint("world_all", "전체 9대륙", "중앙 대륙 크기의 9대륙 · 각기 다른 대륙 형태 · 초정밀 다대륙 월드", 0f, 0f, 49500f, 0xFF7CB8D9),
        WorldLandmarkPoint("valeria", "발레리아 대륙", "북부 쌍둥이 곶·초승달 만 대륙 · 온대 초원 · 참나무 숲 · 2대 강·호수", 0f, -12800f, 9200f, 0xFF7CB85C),
        WorldLandmarkPoint("sylvania", "실바니아 대륙", "남부 삼지창 반도 대륙 · 온대 구릉 · 들꽃 초원 · 2대 강·호수", 0f, 12800f, 9200f, 0xFF78B458),
        WorldLandmarkPoint("avalon", "아발론 대륙", "서부 S자 곡선 대륙 · 온대 평원 · 계곡 숲 · 2대 강·호수", -21000f, 0f, 9200f, 0xFF82BE62),
        WorldLandmarkPoint("eldoria", "엘도리아 대륙", "동부 환형 내해 반도 대륙 · 에메랄드 내해 · 온대 초원 · 2대 강·호수", 21000f, 0f, 9200f, 0xFF80BA5E),
        WorldLandmarkPoint("nordheim", "노르드하임 대륙", "초승달 피오르드 대륙 · 빙하 강 · 타이가 숲 · 북유럽 도시", -14800f, -11400f, 9200f, 0xFFB8DCE8),
        WorldLandmarkPoint("solaris", "솔라리스 대륙", "쌍뿔 협곡 대륙 · 붉은 메사 · 대협곡 강 · 고원 성채", 14800f, -11400f, 9200f, 0xFFD98B5A),
        WorldLandmarkPoint("saharania", "사하라니아 대륙", "방패·뿔 대륙 · 대사막 사구 · 오아시스 강 · 사바나 도시", -14800f, 11400f, 9200f, 0xFFE5C06E),
        WorldLandmarkPoint("verdantia", "베르단티아 대륙", "4반도 별모양 대륙 · 열대우림 · 대정글 강 · 에메랄드 석호", 14800f, 11400f, 9200f, 0xFF4CA86B),
        WorldLandmarkPoint("river_north_sea", "북부 대하천", "중앙 산맥 발원 · 북부 대양으로 흐르는 구불구불한 강", -480f, -2520f, 520f, 0xFF3E9FD4),
        WorldLandmarkPoint("river_east_sea", "동부 대하천", "중앙 산맥 발원 · 동부 대양으로 흐르는 구불구불한 강", 3180f, 180f, 520f, 0xFF3C9CD2),
        WorldLandmarkPoint("river_south_sea", "남부 대하천", "중앙 산맥 발원 · 남부 대양으로 흐르는 구불구불한 강", -580f, 2050f, 520f, 0xFF389BD0),
        WorldLandmarkPoint("river_west_sea", "서부 대하천", "중앙 산맥 발원 · 서부 대양으로 흐르는 구불구불한 강", -3120f, -420f, 520f, 0xFF3A9AD0),
        WorldLandmarkPoint("lake_nw_silver", "북서 은빛 호수", "북서 고원 수정 호수 · 나무 낚시 부두 · 나룻배", -2520f, -2420f, 440f, 0xFF2FB8B2),
        WorldLandmarkPoint("lake_ne_crystal", "북동 수정 호수", "북동 계곡 맑은 호수 · 나무 부두 · 보트하우스", 2820f, -2680f, 430f, 0xFF2CB4B0),
        WorldLandmarkPoint("lake_east_jade", "동부 비취 호수", "동부 평원 에메랄드 호수 · 선착장 · 갈대숲", 2120f, 540f, 410f, 0xFF32BEB4),
        WorldLandmarkPoint("lake_se_sapphire", "남동 청옥 호수", "남동 구릉 청옥 호수 · 보트하우스 · 나룻배", 2480f, 2760f, 440f, 0xFF2AAEB2),
        WorldLandmarkPoint("lake_sw_mist", "남서 안개 호수", "남서 평원 잔잔한 호수 · 나무 부두 · 나룻배", -3340f, 1920f, 440f, 0xFF2EB6B0),
        WorldLandmarkPoint("lake_west_moon", "서부 달빛 호수", "서부 구릉 초승달 호수 · 선착장 · 나룻배", -2550f, 420f, 400f, 0xFF30B8B4),
        WorldLandmarkPoint("ignis", "이그니스 화산섬", "활화산 · 용암 칼데라 · 현무암 절벽", -11600f, 600f, 2400f, 0xFFEF6C3B),
        WorldLandmarkPoint("pelagia", "펠라기아 산호군도", "산호 환초 · 에메랄드 라군 · 백사장", 11600f, 1200f, 2400f, 0xFF39C4BD),
        WorldLandmarkPoint("polar_north", "북극 빙산군도", "만년빙 빙붕 · 표류 빙산", 600f, -21400f, 3800f, 0xFFD6F1FA),
        WorldLandmarkPoint("polar_south", "남극 빙하대륙", "남극 만년빙 · 빙하 설봉", -600f, 21400f, 4000f, 0xFFC5E5F5)
        )
    }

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

    // Locked Inner Aurelia Heartland Blobs (NEVER altered inside r <= 720!)
    private val innerAureliaBlobs = arrayOf(
        LandBlob(0f, 0f, 1620f, 1280f, 1.08f, 0.12f),
        LandBlob(-920f, -540f, 1020f, 780f, 0.92f, -0.22f),
        LandBlob(1060f, 360f, 960f, 760f, 0.88f, 0.25f),
        LandBlob(520f, -860f, 920f, 620f, 0.96f, -0.15f)
    )

    // 10x+ Expanded Aurelia Outer Supercontinent Lobes (blended smoothly ONLY outside r > 720!)
    // Total Aurelia land span ~12,400 x 9,600 (~100M+ sq units) — 100% UNCHANGED!
    private val expandedAureliaBlobs = arrayOf(
        LandBlob(0f, 120f, 5400f, 4250f, 1.06f, 0.08f),
        LandBlob(-3250f, -650f, 2950f, 2350f, 0.96f, -0.18f),
        LandBlob(3350f, -150f, 2850f, 2250f, 0.94f, 0.16f),
        LandBlob(-450f, -2650f, 3150f, 1950f, 0.98f, -0.10f),
        LandBlob(2650f, -2350f, 2400f, 1850f, 0.92f, 0.22f),
        LandBlob(-200f, 2550f, 3350f, 2050f, 0.96f, 0.10f),
        LandBlob(-2850f, 2150f, 2350f, 1850f, 0.90f, -0.20f),
        LandBlob(2750f, 2050f, 2300f, 1800f, 0.90f, 0.18f)
    )

    // 4 EQUAL-SIZED (~100M sq u each, matching Aurelia!) OUTER CONTINENTS WITH 4 DISTINCT SILHOUETTES + ISLANDS
    private val outerWorldBlobs = arrayOf(
        // 2. NORDHEIM (NW) — Sweeping Scandinavian Dragon-Jaw Crescent wrapping a deep central Fjord Sea
        // Box: X in [-21400..-8200], Z in [-16800..-6000]
        LandBlob(-17600f, -11400f, 3150f, 4350f, 1.10f, 0.14f),
        LandBlob(-13600f, -14200f, 4650f, 2250f, 1.08f, -0.08f),
        LandBlob(-10200f, -13200f, 2250f, 2150f, 0.98f, 0.28f),
        LandBlob(-18600f, -14300f, 2350f, 1950f, 1.04f, -0.22f),
        LandBlob(-16600f, -8300f, 3450f, 1980f, 1.04f, 0.20f),
        LandBlob(-12600f, -7700f, 2200f, 1500f, 0.92f, -0.16f),
        LandBlob(-15400f, -12400f, 2450f, 1950f, 1.02f, -0.18f),

        // 3. SOLARIS (NE) — Angular Twin-Horned Anvil / Hammerhead Mesa-Canyon Continent
        // Box: X in [8200..21400], Z in [-16800..-6000]
        LandBlob(14800f, -11600f, 4450f, 3150f, 1.08f, 0.22f),
        LandBlob(10600f, -12600f, 2500f, 2300f, 1.02f, -0.28f),
        LandBlob(10200f, -9200f, 2200f, 1900f, 0.96f, 0.24f),
        LandBlob(14400f, -14400f, 3850f, 1950f, 1.04f, -0.06f),
        LandBlob(18400f, -13800f, 2650f, 2350f, 1.06f, 0.18f),
        LandBlob(18700f, -10200f, 2500f, 2750f, 1.04f, -0.16f),
        LandBlob(17400f, -7900f, 2700f, 1700f, 0.98f, 0.22f),

        // 4. SAHARANIA (SW) — Broad Northern Erg Shield tapering into a Curved Southern Savanna Horn (Africa/Arabia)
        // Box: X in [-21400..-8200], Z in [6000..16800]
        LandBlob(-14800f, 9400f, 5250f, 2850f, 1.08f, -0.05f),
        LandBlob(-18300f, 9800f, 2700f, 2800f, 1.04f, 0.14f),
        LandBlob(-10800f, 8900f, 2500f, 2300f, 1.00f, -0.18f),
        LandBlob(-14600f, 11800f, 3900f, 2700f, 1.06f, 0.10f),
        LandBlob(-13600f, 13800f, 2900f, 2250f, 1.02f, -0.16f),
        LandBlob(-11800f, 14900f, 2400f, 1500f, 0.96f, 0.24f),
        LandBlob(-17100f, 12300f, 2200f, 1900f, 0.94f, -0.22f),

        // 5. VERDANTIA (SE) — 4-Winged Tropical Star / Multi-Peninsula Rainforest Continent
        // Box: X in [8200..21400], Z in [6000..16800]
        LandBlob(14800f, 11400f, 3900f, 3150f, 1.08f, -0.10f),
        LandBlob(11000f, 8800f, 2800f, 2100f, 1.04f, 0.36f),
        LandBlob(18400f, 8600f, 2700f, 2150f, 1.04f, -0.32f),
        LandBlob(11200f, 14200f, 2750f, 2050f, 1.02f, -0.34f),
        LandBlob(18500f, 14200f, 2800f, 2150f, 1.04f, 0.30f),
        LandBlob(19200f, 11400f, 2050f, 1800f, 0.96f, -0.12f),
        LandBlob(14800f, 14600f, 2350f, 1700f, 0.98f, 0.08f),

        // 6. VALERIA (North, Tier 8) — Twin-Cape Horseshoe Crown wrapping a deep southern bay!
        // Box: X in [-6600..6600], Z in [-18200..-7400] (EXACT Aurelia size & temperate graphics!)
        LandBlob(0f, -14800f, 5200f, 2550f, 1.08f, 0.04f),
        LandBlob(-3600f, -13400f, 2750f, 2550f, 1.04f, -0.22f),
        LandBlob(-4450f, -10400f, 2100f, 2450f, 1.02f, 0.16f),
        LandBlob(-2800f, -8900f, 1850f, 1350f, 0.94f, -0.18f),
        LandBlob(3650f, -13500f, 2700f, 2450f, 1.04f, 0.20f),
        LandBlob(4250f, -10600f, 2250f, 2350f, 1.02f, -0.16f),
        LandBlob(2600f, -9200f, 1750f, 1300f, 0.92f, 0.24f),

        // 7. SYLVANIA (South, Tier 9) — Bold Tri-Peninsula Trident Star with 3 carved emerald bays!
        // Box: X in [-6600..6600], Z in [7400..18200] (EXACT Aurelia size & temperate graphics!)
        LandBlob(0f, 12800f, 3650f, 2850f, 1.08f, -0.06f),
        LandBlob(-3400f, 10600f, 2850f, 2250f, 1.05f, 0.34f),
        LandBlob(-4900f, 8950f, 1850f, 1550f, 0.96f, -0.18f),
        LandBlob(3600f, 10500f, 2900f, 2150f, 1.05f, -0.32f),
        LandBlob(5100f, 9100f, 1800f, 1500f, 0.96f, 0.22f),
        LandBlob(150f, 15600f, 2850f, 2250f, 1.06f, 0.10f),
        LandBlob(-1650f, 16200f, 1750f, 1350f, 0.92f, -0.24f),
        LandBlob(2050f, 16000f, 1800f, 1400f, 0.94f, 0.20f),

        // 8. AVALON (West, Tier 10) — Sweeping S-Curved Serpentine Ridge with NW & SE opposing bays!
        // Box: X in [-27600..-14400], Z in [-5400..5400] (EXACT Aurelia size & temperate graphics!)
        LandBlob(-21000f, 0f, 3600f, 2750f, 1.08f, -0.34f),
        LandBlob(-24100f, 2300f, 3050f, 2500f, 1.06f, 0.16f),
        LandBlob(-25200f, 300f, 2200f, 2150f, 1.00f, -0.18f),
        LandBlob(-21200f, 3250f, 2400f, 1650f, 0.98f, 0.12f),
        LandBlob(-17900f, -2250f, 3050f, 2450f, 1.06f, -0.20f),
        LandBlob(-16600f, -350f, 2100f, 2050f, 0.98f, 0.26f),
        LandBlob(-20600f, -3150f, 2450f, 1650f, 0.98f, -0.14f),

        // 9. ELDORIA (East, Tier 11) — Dramatic Ring-Lagoon Archipelago Crown enclosing a central Inland Sea!
        // Box: X in [14400..27600], Z in [-5400..5400] (EXACT Aurelia size & temperate graphics!)
        LandBlob(17600f, 0f, 2950f, 4350f, 1.09f, 0.08f),
        LandBlob(20800f, -3250f, 4150f, 1950f, 1.06f, -0.10f),
        LandBlob(24600f, -2650f, 2350f, 2000f, 1.02f, 0.28f),
        LandBlob(21200f, 3200f, 4250f, 1950f, 1.06f, 0.10f),
        LandBlob(24800f, 2700f, 2300f, 1950f, 1.00f, -0.26f),
        LandBlob(19200f, -1800f, 2200f, 1800f, 0.96f, 0.18f),
        LandBlob(19300f, 1850f, 2200f, 1800f, 0.96f, -0.18f),

        // 10. Mid-Ocean Islands & Polar Archipelagos framing the wide inter-continental sea lanes:
        // Ignis Volcanic Caldera Island (West Strait between Aurelia & Avalon)
        LandBlob(-11600f, 600f, 1150f, 980f, 1.06f, 0.20f),
        // Pelagia Coral Atoll Archipelago (East Strait between Aurelia & Eldoria — 3 ring/cay islets)
        LandBlob(11600f, 1200f, 980f, 900f, 0.80f, -0.15f),
        LandBlob(12650f, 350f, 520f, 450f, 0.74f, 0.35f),
        LandBlob(10900f, 2250f, 480f, 420f, 0.72f, -0.30f),
        // Northern Polar Iceberg Archipelago (Far-North Polar Rim beyond Valeria)
        LandBlob(600f, -21400f, 3100f, 1450f, 1.04f, 0.08f),
        LandBlob(-3400f, -21700f, 1450f, 950f, 0.88f, -0.20f),
        // Austral Southern Polar Ice Continent / Shelf (Far-South Polar Rim beyond Sylvania)
        LandBlob(-600f, 21400f, 3600f, 1550f, 1.08f, -0.06f),
        LandBlob(3600f, 21700f, 1550f, 980f, 0.88f, 0.14f)
    )

    // Floating polar icebergs (positions + scales for 3D sculpted sea ice)
    val polarIcebergs: Array<FloatArray> by lazy {
        val rng = FastRng(88421)
        val list = ArrayList<FloatArray>(72)
        for (i in 0 until 72) {
            val north = i < 36
            val x = (rng.nextFloat() - 0.5f) * 48000f
            val z = if (north) -19400f - rng.nextFloat() * 4000f else 19400f + rng.nextFloat() * 4000f
            val baseMask = continentMask(x, z)
            if (baseMask < -0.04f) {
                val radius = 85f + rng.nextFloat() * 165f
                val height = 32f + rng.nextFloat() * 72f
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

    private fun evalBlobField(wx: Float, wz: Float, blobs: Array<LandBlob>): Float {
        var field = 0f
        for (blob in blobs) {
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
        return field
    }

    /**
     * Signed continental landmass mask:
     * > 0 => above sea level (land)
     * < 0 => below sea level (ocean/lagoon)
     * Strictly preserves inner locked heartland (r <= 720) 100% unchanged while expanding
     * the Aurelia main continent outward to >11.5x its original landmass area!
     */
    fun continentMask(x: Float, z: Float): Float {
        // Domain-warped organic coastlines (natural peninsulas, bays, fjords)
        val wx = x + (fbm(x * 0.00048f + 11.3f, z * 0.00048f - 4.7f, 3) - 0.5f) * 920f
        val wz = z + (fbm(x * 0.00048f - 8.1f, z * 0.00048f + 15.2f, 3) - 0.5f) * 920f

        val distVill = fastDist(x, z)
        // 1. Exact locked inner Aurelia field (100% preserved inside r <= 720!)
        var field = if (distVill < 3400f) evalBlobField(wx, wz, innerAureliaBlobs) else 0f

        // 2. Smoothly blend in the 10x+ expanded Aurelia supercontinent strictly outside r > 720!
        if (distVill > 720f && abs(x) < 9200f && abs(z) < 7600f) {
            val expandW = smoothstep(720f, 1450f, distVill)
            val expField = evalBlobField(wx, wz, expandedAureliaBlobs) * expandW
            field = max(field, expField)
        }

        // 3. Outer 4 equal-sized continents & oceanic archipelagos (strictly outside Aurelia sea lanes)
        if (distVill > 6600f) {
            val outerField = evalBlobField(wx, wz, outerWorldBlobs)
            field = max(field, outerField) + min(field, outerField) * 0.24f
        }

        // Fine jagged coastline detail + distinct iconic continental gulf/fjord sculpting
        val coastDetail = (fbm(x * 0.0018f + 3.1f, z * 0.0018f + 7.4f, 3) - 0.5f) * 0.26f
        var mask = field + coastDetail - 0.44f

        // A. NORDHEIM (NW) — Carve deep central Grand Fjord Sea (C-crescent silhouette) + jagged Nordic coastal fjords
        if (x < -7600f && z < -5600f) {
            val bx = (wx - (-13100f)) / 2400f
            val bz = (wz - (-10200f)) / 1700f
            val bayD2 = bx * bx + bz * bz
            if (bayD2 < 2.2f) {
                mask -= exp(-bayD2 * 1.45f) * 0.88f
            }
            val mouthX = (wx - (-11200f)) / 1950f
            val mouthZ = (wz - (-9200f)) / 1450f
            val mouthD2 = mouthX * mouthX + mouthZ * mouthZ
            if (mouthD2 < 2.0f) {
                mask -= exp(-mouthD2 * 1.55f) * 0.72f
            }
            val fjordEdgeFade = smoothstep(-7600f, -8600f, x) * smoothstep(-5600f, -6600f, z)
            val fjordWave = abs(sin((x * 0.0040f + z * 0.0028f) + fbm(x * 0.002f, z * 0.002f, 2) * 3.5f))
            if (fjordEdgeFade > 0.001f && mask in -0.05f..0.28f && fjordWave < 0.24f) {
                mask -= (0.24f - fjordWave) * 0.72f * fjordEdgeFade
            }
        }

        // B. SOLARIS (NE) — Carve dramatic indented Southern Sun Gulf for bold twin-horned Anvil silhouette
        if (x > 8200f && z < -6000f) {
            val gx = (wx - 13400f) / 2050f
            val gz = (wz - (-7600f)) / 1650f
            val gD2 = gx * gx + gz * gz
            if (gD2 < 2.2f) {
                mask -= exp(-gD2 * 1.50f) * 0.86f
            }
        }

        // C. SAHARANIA (SW) — Carve SW Gulf & Eastern Savanna Bight for sweeping Africa/Arabia shield-and-horn silhouette
        if (x < -8200f && z > 6000f) {
            val swx = (wx - (-18800f)) / 2450f
            val swz = (wz - 14800f) / 2050f
            val swD2 = swx * swx + swz * swz
            if (swD2 < 2.2f) {
                mask -= exp(-swD2 * 1.45f) * 0.88f
            }
            val ebx = (wx - (-9900f)) / 1750f
            val ebz = (wz - 12200f) / 1600f
            val ebD2 = ebx * ebx + ebz * ebz
            if (ebD2 < 2.0f) {
                mask -= exp(-ebD2 * 1.50f) * 0.74f
            }
        }

        // D. VERDANTIA (SE) — Carve 3 turquoise bays between the 4 lush peninsulas for a Tropical Starfish silhouette
        if (x > 8200f && z > 6000f) {
            val nbx = (wx - 14800f) / 1700f
            val nbz = (wz - 7300f) / 1450f
            val nbD2 = nbx * nbx + nbz * nbz
            if (nbD2 < 2.1f) mask -= exp(-nbD2 * 1.50f) * 0.84f

            val wbx = (wx - 9700f) / 1850f
            val wbz = (wz - 11500f) / 1550f
            val wbD2 = wbx * wbx + wbz * wbz
            if (wbD2 < 2.1f) mask -= exp(-wbD2 * 1.50f) * 0.86f

            val sbx = (wx - 16600f) / 1600f
            val sbz = (wz - 15400f) / 1400f
            val sbD2 = sbx * sbx + sbz * sbz
            if (sbD2 < 2.0f) mask -= exp(-sbD2 * 1.50f) * 0.72f
        }

        // E. VALERIA (North, Tier 8) — Carve Deep Southern Horseshoe Bay + Northern Cove for Twin-Cape Crown silhouette!
        if (x in -6800f..6800f && z in -18400f..-7200f) {
            val vbx = (wx - 0f) / 2150f
            val vbz = (wz - (-10600f)) / 1850f
            val vbD2 = vbx * vbx + vbz * vbz
            if (vbD2 < 2.3f) mask -= exp(-vbD2 * 1.42f) * 0.92f

            val vmx = (wx - 0f) / 1850f
            val vmz = (wz - (-8500f)) / 1650f
            val vmD2 = vmx * vmx + vmz * vmz
            if (vmD2 < 2.2f) mask -= exp(-vmD2 * 1.48f) * 0.85f

            val vnx = (wx - (-1200f)) / 1450f
            val vnz = (wz - (-17400f)) / 1150f
            val vnD2 = vnx * vnx + vnz * vnz
            if (vnD2 < 2.0f) mask -= exp(-vnD2 * 1.55f) * 0.68f
        }

        // F. SYLVANIA (South, Tier 9) — Carve Northern Gulf, SW Fjord Bay & SE Azure Bay for Tri-Peninsula Trident silhouette!
        if (x in -6800f..6800f && z in 7200f..18400f) {
            val sgx = (wx - 0f) / 1950f
            val sgz = (wz - 8800f) / 1750f
            val sgD2 = sgx * sgx + sgz * sgz
            if (sgD2 < 2.2f) mask -= exp(-sgD2 * 1.46f) * 0.90f

            val swbx = (wx - (-4500f)) / 1900f
            val swbz = (wz - 15000f) / 1750f
            val swbD2 = swbx * swbx + swbz * swbz
            if (swbD2 < 2.2f) mask -= exp(-swbD2 * 1.48f) * 0.88f

            val sebx = (wx - 4600f) / 1900f
            val sebz = (wz - 15000f) / 1750f
            val sebD2 = sebx * sebx + sebz * sebz
            if (sebD2 < 2.2f) mask -= exp(-sebD2 * 1.48f) * 0.88f
        }

        // G. AVALON (West, Tier 10) — Carve Deep NW Bay & SE Gulf for bold S-Curved Serpentine silhouette!
        if (x in -27800f..-14200f && z in -5600f..5600f) {
            val anwx = (wx - (-25200f)) / 2150f
            val anwz = (wz - (-3100f)) / 1850f
            val anwD2 = anwx * anwx + anwz * anwz
            if (anwD2 < 2.2f) mask -= exp(-anwD2 * 1.44f) * 0.92f

            val asex = (wx - (-16800f)) / 2250f
            val asez = (wz - 3050f) / 1850f
            val aseD2 = asex * asex + asez * asez
            if (aseD2 < 2.2f) mask -= exp(-aseD2 * 1.44f) * 0.92f
        }

        // H. ELDORIA (East, Tier 11) — Carve Sparkling Central Inland Sea + Eastern Sea Channel for Ring-Lagoon Crown silhouette!
        if (x in 14200f..27800f && z in -5600f..5600f) {
            val eix = (wx - 22400f) / 2350f
            val eiz = (wz - 150f) / 1750f
            val eiD2 = eix * eix + eiz * eiz
            if (eiD2 < 2.3f) mask -= exp(-eiD2 * 1.38f) * 0.96f

            val ecx = (wx - 25800f) / 1950f
            val ecz = (wz - 250f) / 1350f
            val ecD2 = ecx * ecx + ecz * ecz
            if (ecD2 < 2.2f) mask -= exp(-ecD2 * 1.46f) * 0.88f
        }

        // Carve Pelagia coral atoll central emerald lagoon!
        val dAtoll = fastDist(x - 11600f, z - 1200f)
        if (dAtoll < 440f) {
            mask -= (1f - dAtoll / 440f) * 0.62f
        }

        // Keep outer world rim gently ocean-bounded
        val edgeX = smoothstep(HALF_W - 1400f, HALF_W - 160f, abs(x))
        val edgeZ = smoothstep(HALF_D - 1200f, HALF_D - 160f, abs(z))
        mask -= max(edgeX, edgeZ) * 0.95f

        // Guarantee solid green heartland around the untouched Anno 1800 village!
        if (distVill < 480f) {
            val protect = 1f - smoothstep(140f, 480f, distVill)
            mask = max(mask, 0.48f * protect)
        }
        return mask
    }

    /**
     * Northern Aurelia alpine mountain belt centered at z = -760, with a smooth southern foothill
     * skirt keeping the Aurelia Valley River (z = -340..-168) and Emerald Lake (z = -205) on gentle
     * sunlit green meadow instead of cutting a deep shadowed canyon cliff into the mountain wall.
     */
    private fun aureliaInnerAlpineBelt(x: Float, z: Float): Float {
        val raw = exp(-((z - (-760f)) * (z - (-760f))) / (370f * 370f)) *
            smoothstep(-1350f, -350f, x) * (1f - smoothstep(550f, 1550f, x))
        val valleyClear = smoothstep(-375f, -640f, z)
        return raw * valleyClear
    }

    /**
     * Returns true if (x, z) lies anywhere on the central alpine mountain massif of the main
     * continent (Aurelia), including its slopes and foothill skirt.
     * Keeps the central mountain 100% pure terrain with zero trees, boulders, roads, towns,
     * rivers, mines, quarries, or forest props.
     */
    fun isOnCentralAureliaMountain(x: Float, z: Float, margin: Float = 0f): Boolean {
        if (x < -1420f - margin || x > 1620f + margin || z < -1580f - margin || z > -360f + margin) return false
        if (aureliaInnerAlpineBelt(x, z) > 0.004f) return true
        if (margin > 0f) {
            if (aureliaInnerAlpineBelt(x - margin, z) > 0.004f ||
                aureliaInnerAlpineBelt(x + margin, z) > 0.004f ||
                aureliaInnerAlpineBelt(x, z - margin) > 0.004f ||
                aureliaInnerAlpineBelt(x, z + margin) > 0.004f
            ) return true
        }
        return false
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
        val alpineBeltAurelia = aureliaInnerAlpineBelt(x, z)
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
     * Evaluates the untouched natural continent elevation across the entire 5-continent world
     * before any local lake/river/zone carving (used to calibrate all 14 lakes, 12 rivers,
     * and 40 outer-continent resource zones with zero recursion).
     */
    private fun sampleNaturalContinentBaseElevation(x: Float, z: Float): Float {
        val mask = continentMask(x, z)
        if (mask <= 0f) return -(mask * -195f).coerceIn(1.5f, 160f)
        val nMacro = fbm(x * 0.00075f + 2.3f, z * 0.00075f - 6.1f, 4)
        val nDetail = fbm(x * 0.0032f - 5.4f, z * 0.0032f + 9.2f, 3)
        val ridge = ridgedFbm(x * 0.0011f + 4.2f, z * 0.0011f - 3.3f, 4)
        val inland = smoothstep(0.0f, 0.42f, mask)
        var elev = mask * 76f + inland * nMacro * 55f + inland * (nDetail - 0.5f) * 18f

        if (abs(x) < 6600f && abs(z) < 5400f) {
            val alpineInner = aureliaInnerAlpineBelt(x, z)
            val northRiverPass = 1f - 0.90f * exp(-((x - (-180f)) * (x - (-180f))) / (1150f * 1150f))
            val alpineOuter = exp(-((z - (-3450f)) * (z - (-3450f))) / (520f * 520f)) *
                smoothstep(-3400f, -1800f, x) * (1f - smoothstep(1800f, 3400f, x)) * northRiverPass
            elev += inland * max(alpineInner, alpineOuter * 0.92f) * (0.45f + 0.85f * ridge) * 360f
            return elev
        }

        val inNordheim = smoothstep(-7400f, -9200f, x) * smoothstep(-5200f, -6800f, z)
        val inSolaris = smoothstep(7400f, 9200f, x) * smoothstep(-5200f, -6800f, z)
        val inSaharania = smoothstep(-7400f, -9200f, x) * smoothstep(5200f, 6800f, z)
        val inVerdantia = smoothstep(7400f, 9200f, x) * smoothstep(5200f, 6800f, z)
        val polarSouth = smoothstep(19000f, 21200f, z) * (1f - smoothstep(5200f, 8400f, abs(x)))

        // Aurelia-identical temperate alpine mountain belts on each of the 4 new sister continents
        val alpineValeria = exp(-((z - (-15500f)) * (z - (-15500f))) / (480f * 480f)) *
            smoothstep(-3200f, -1400f, x) * (1f - smoothstep(1400f, 3200f, x))
        val alpineSylvania = exp(-((z - 14400f) * (z - 14400f)) / (460f * 460f)) *
            smoothstep(-2200f, -800f, x) * (1f - smoothstep(800f, 2200f, x))
        val alpineAvalon = exp(-((x - (-23200f)) * (x - (-23200f))) / (520f * 520f)) *
            smoothstep(-1600f, -300f, z) * (1f - smoothstep(1000f, 2200f, z))
        val alpineEldoria = exp(-((x - 17200f) * (x - 17200f)) / (520f * 520f)) *
            smoothstep(-2000f, -600f, z) * (1f - smoothstep(600f, 2000f, z))
        val sisterAlpine = max(max(alpineValeria, alpineSylvania), max(alpineAvalon, alpineEldoria)) * (0.45f + 0.85f * ridge)

        val alpineBeltSolaris = inSolaris * smoothstep(0.48f, 0.82f, ridge)
        val alpineBeltSouth = polarSouth * smoothstep(0.30f, 0.72f, ridge)
        val mountainFactor = max(sisterAlpine * 0.90f, max(alpineBeltSolaris * 0.88f, alpineBeltSouth * 0.90f))
        elev += inland * mountainFactor * 340f

        if (inSolaris > 0.05f && inland > 0.12f) {
            val plateauBase = inSolaris * inland * 108f
            val stepH = floor((plateauBase + nMacro * 58f) / 34f) * 34f
            elev = lerp(elev, max(elev, stepH + 22f), inSolaris * 0.68f)
            if (x in 11800f..19800f && z in -15200f..-7200f) {
                val sProj = ((x - 13400f) / 5200f).coerceIn(-0.15f, 1.15f)
                val canyonTargetZ = -7600f - sProj * 6000f + sin(sProj * 7.2f) * 360f
                val dCanyon = abs(z - canyonTargetZ)
                if (dCanyon < 360f) {
                    val cMask = (1f - smoothstep(70f, 360f, dCanyon)) * inSolaris * inland
                    elev = max(12f, elev - cMask * 86f)
                }
            }
        }
        if (inSaharania > 0.05f && inland > 0.08f) {
            val duneMask = inSaharania * smoothstep(0.30f, 0.74f, nMacro + 0.14f)
            val duneWaves = sin(x * 0.012f + z * 0.008f + nDetail * 3.6f) * 0.5f + 0.5f
            val duneCrest = 1f - abs(duneWaves * 2f - 1f)
            elev = lerp(elev, 22f + duneCrest * 44f + nMacro * 32f, duneMask * 0.76f)
        }
        if (inVerdantia > 0.05f) {
            val lowMarsh = (1f - smoothstep(0.05f, 0.34f, mask)) * inVerdantia
            elev = lerp(elev, 4.2f + nDetail * 4.8f, lowMarsh * 0.78f)
        }
        return elev
    }

    /**
     * Samples complete 3D terrain elevation, biome classification, linear-ready surface color,
     * roughness, lava glow, and water depth at any world coordinate (x, z).
     */
    fun sampleTerrain(x: Float, z: Float): TerrainSample {
        // 0. Exact seamless valley cradle for the untouched Anno 1800 village (144 x 124) — immediate early-out!
        val dxV = max(0f, abs(x) - VILLAGE_HALF_W)
        val dzV = max(0f, abs(z) - VILLAGE_HALF_D)
        val distOutsideVillage = fastDist(dxV, dzV)
        if (distOutsideVillage <= 0.01f) {
            return TerrainSample(
                height = -0.06f,
                biome = WorldBiome.TEMPERATE_PLAINS,
                r = 0.337f, g = 0.404f, b = 0.200f,
                roughness = 0.88f, lavaGlow = 0f, waterDepth = 0f
            )
        }

        val mask = continentMask(x, z)

        // ---------------- UNDERWATER / OCEAN (fast early-out skips 11 FBM octaves + continent math!) ----------------
        if (mask <= 0f) {
            val depth = (-mask * 195f).coerceIn(1.5f, 160f)
            val isShallow = depth < 24f
            if (isShallow) {
                val isTropical = (z > 4200f && x > 7600f) || (fastDist(x - 11600f, z - 1200f) < 2200f)
                if (isTropical) {
                    val t = (depth / 24f).coerceIn(0f, 1f)
                    val reefRipple = fbm(x * 0.0032f - 5.4f, z * 0.0032f + 9.2f, 3) * 0.14f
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

        val nMacro = fbm(x * 0.00075f + 2.3f, z * 0.00075f - 6.1f, 4)
        val nDetail = fbm(x * 0.0032f - 5.4f, z * 0.0032f + 9.2f, 3)
        val ridge = ridgedFbm(x * 0.0011f + 4.2f, z * 0.0011f - 3.3f, 4)

        // Check special geological landmarks & 4 diagonal biome continents:
        // A. Ignis Volcano Island (West Strait between Aurelia & Avalon)
        val dIgnis = fastDist(x - (-11600f), z - 600f)

        // B. Solaris Twin-Horned Anvil Continent (NE: Red Rock Mesas & Diagonal Grand Canyon)
        val inSolaris = smoothstep(7400f, 9200f, x) * smoothstep(-5200f, -6800f, z)
        // C. Saharania Shield-and-Horn Desert Continent (SW: Golden Erg Dunes & Savanna)
        val inSaharania = smoothstep(-7400f, -9200f, x) * smoothstep(5200f, 6800f, z)
        // D. Verdantia 4-Peninsula Tropical Star Continent (SE: Rainforest & Wetlands)
        val inVerdantia = smoothstep(7400f, 9200f, x) * smoothstep(5200f, 6800f, z)
        // E. Nordheim Dragon-Jaw Crescent Continent (NW: Fjords, Alpine Ridges & Taiga)
        val inNordheim = smoothstep(-7400f, -9200f, x) * smoothstep(-5200f, -6800f, z)
        // Polar Caps strictly gated to far polar rims beyond Valeria & Sylvania!
        val polarNorth = smoothstep(-19000f, -21200f, z) * (1f - smoothstep(4800f, 8200f, abs(x)))
        val polarSouth = smoothstep(19000f, 21200f, z) * (1f - smoothstep(5200f, 8400f, abs(x)))
        val polarFactor = max(polarNorth, polarSouth)

        // ---------------- CONTINENTAL ELEVATION ----------------
        val inland = smoothstep(0.0f, 0.42f, mask)
        var elev = mask * 76f + inland * nMacro * 55f + inland * (nDetail - 0.5f) * 18f

        // Mountain belts (Aurelia untouched; 4 new temperate continents share Aurelia's exact alpine belt formula!)
        val alpineBeltAureliaInner = aureliaInnerAlpineBelt(x, z)
        val northRiverPass = 1f - 0.90f * exp(-((x - (-180f)) * (x - (-180f))) / (1150f * 1150f))
        val alpineBeltAureliaOuter = exp(-((z - (-3450f)) * (z - (-3450f))) / (520f * 520f)) *
            smoothstep(-3400f, -1800f, x) * (1f - smoothstep(1800f, 3400f, x)) * northRiverPass
        val alpineValeria = exp(-((z - (-15500f)) * (z - (-15500f))) / (480f * 480f)) *
            smoothstep(-3200f, -1400f, x) * (1f - smoothstep(1400f, 3200f, x))
        val alpineSylvania = exp(-((z - 14400f) * (z - 14400f)) / (460f * 460f)) *
            smoothstep(-2200f, -800f, x) * (1f - smoothstep(800f, 2200f, x))
        val alpineAvalon = exp(-((x - (-23200f)) * (x - (-23200f))) / (520f * 520f)) *
            smoothstep(-1600f, -300f, z) * (1f - smoothstep(1000f, 2200f, z))
        val alpineEldoria = exp(-((x - 17200f) * (x - 17200f)) / (520f * 520f)) *
            smoothstep(-2000f, -600f, z) * (1f - smoothstep(600f, 2000f, z))
        val alpineBeltTemperate = max(
            max(alpineBeltAureliaInner, alpineBeltAureliaOuter * 0.92f),
            max(max(alpineValeria, alpineSylvania), max(alpineAvalon, alpineEldoria)) * 0.90f
        )
        val alpineBeltSolaris = inSolaris * smoothstep(0.48f, 0.82f, ridge)
        val alpineBeltSouth = polarSouth * smoothstep(0.30f, 0.72f, ridge)
        val mountainFactor = max(
            alpineBeltTemperate * (0.45f + 0.85f * ridge),
            max(alpineBeltSolaris * 0.88f, alpineBeltSouth * 0.90f)
        )
        elev += inland * mountainFactor * 360f

        // Solaris Stepped Flat-Topped Red Mesas & Diagonal Grand Rift Canyon!
        var canyonCarve = 0f
        var mesaFactor = 0f
        if (inSolaris > 0.05f && inland > 0.12f) {
            val plateauBase = inSolaris * inland * 108f
            val stepH = floor((plateauBase + nMacro * 58f) / 34f) * 34f
            mesaFactor = inSolaris * smoothstep(0.25f, 0.68f, nMacro)
            elev = lerp(elev, max(elev, stepH + 22f), inSolaris * 0.68f)
            if (x in 11800f..19800f && z in -15200f..-7200f) {
                val sProj = ((x - 13400f) / 5200f).coerceIn(-0.15f, 1.15f)
                val canyonTargetZ = -7600f - sProj * 6000f + sin(sProj * 7.2f) * 360f
                val dCanyon = abs(z - canyonTargetZ)
                if (dCanyon < 360f) {
                    val cMask = (1f - smoothstep(70f, 360f, dCanyon)) * inSolaris * inland
                    canyonCarve = cMask
                    elev = max(12f, elev - cMask * 86f)
                }
            }
        }

        // Saharania Wind-Sculpted Sand Dunes (Erg ridges across Northern Shield; golden savanna in Southern Horn)
        var duneMask = 0f
        if (inSaharania > 0.05f && inland > 0.08f) {
            val northDesertBias = smoothstep(14200f, 10200f, z) * 0.22f
            duneMask = inSaharania * smoothstep(0.30f, 0.74f, nMacro + 0.08f + northDesertBias)
            val duneWaves = sin(x * 0.012f + z * 0.008f + nDetail * 3.6f) * 0.5f + 0.5f
            val duneCrest = 1f - abs(duneWaves * 2f - 1f)
            elev = lerp(elev, 22f + duneCrest * 44f + nMacro * 32f, duneMask * 0.76f)
        }

        // Verdantia Lowland Wetlands & Mangrove Deltas along carved coastal bays
        var wetlandMask = 0f
        if (inVerdantia > 0.05f) {
            wetlandMask = (1f - smoothstep(0.05f, 0.34f, mask)) * inVerdantia
            elev = lerp(elev, 4.2f + nDetail * 4.8f, wetlandMask * 0.78f)
        }

        // Ignis Volcano Cone + Recessed Glowing Magma Caldera!
        var volcanoFactor = 0f
        var lavaGlow = 0f
        if (dIgnis < 740f) {
            val vT = (1f - (dIgnis / 740f)).coerceAtLeast(0f)
            volcanoFactor = smoothstep(0.08f, 0.65f, vT)
            val coneH = vT.pow(1.35f) * 375f + ridge * 38f * vT
            if (dIgnis < 150f) {
                val cT = 1f - (dIgnis / 150f)
                elev = max(elev, coneH - cT * 112f)
                lavaGlow = smoothstep(0.28f, 0.78f, cT)
            } else {
                elev = max(elev, coneH)
            }
        }

        // CRITICAL: Seamlessly cradle the untouched 144x124 Anno 1800 village at (0,0)
        if (distOutsideVillage < 360f) {
            val blend = smoothstep(0f, 360f, distOutsideVillage)
            val edgeLift = smoothstep(0f, 14f, distOutsideVillage)
            val apronH = lerp(-0.04f, 0.0f, edgeLift)
            elev = lerp(apronH, elev, blend * blend)
        }

        // =========================================================================
        // ULTRA-PRECISION TERRAIN ZONES (LOCKED INNER 6 + 75 AURELIA + 40 OUTER CONTINENTS)
        // + 14 SCENIC EXPANDED LAKES + 12 GRAND WINDING RIVERS ACROSS ALL 5 CONTINENTS!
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
            // LOCKED INNER 6 ZONES — 100% UNCHANGED!
            val edgeWarp = (fbm(x * 0.017f + 4.3f, z * 0.017f - 2.7f, 2) - 0.5f) * 34f
            val patchNoise = fbm(x * 0.044f - 1.9f, z * 0.044f + 3.6f, 3)

            // --- ZONE 4: EMERALD LAKE ---
            val lakeNorm = emeraldLakeNormDist(x, z)
            val lakeEnv = 1f - smoothstep(1.02f, 1.24f, lakeNorm)
            val lakeGrade = 1f - smoothstep(0.95f, 2.05f, lakeNorm)
            if (lakeGrade > 0.001f || lakeEnv > 0.001f) {
                val localWaterY = lakeWaterY
                if (lakeGrade > 0.001f) {
                    val bankTargetY = localWaterY + 1.65f
                    if (elev > bankTargetY) {
                        elev = lerp(elev, bankTargetY + (elev - bankTargetY) * 0.10f, lakeGrade)
                    }
                    val shoreRim = smoothstep(0.96f, 1.12f, lakeNorm) * (1f - smoothstep(1.18f, 1.48f, lakeNorm))
                    if (shoreRim > 0.001f && elev < localWaterY + 1.15f) {
                        elev = lerp(elev, localWaterY + 1.15f, shoreRim * 0.85f)
                    }
                }
                if (lakeEnv > 0.001f) {
                    val lakeBedT = 1f - smoothstep(0.55f, 1.03f, lakeNorm)
                    if (lakeBedT > 0.001f) {
                        val targetBedY = localWaterY - 3.4f * lakeBedT
                        elev = min(elev, lerp(elev, targetBedY, smoothstep(0f, 0.72f, lakeBedT)))
                    }
                    zoneWaterDepth = max(0f, localWaterY - elev)
                    val rawShore = 1f - smoothstep(-0.32f, 1.35f, elev - localWaterY)
                    zoneShoreT = max(smoothstep(0f, 0.25f, zoneWaterDepth), rawShore * lakeEnv)
                }
            }

            // --- ZONE 2: IRON MINE ---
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
                zoneMineRockT = smoothstep(0.45f, 4.6f, addedH) * smoothstep(0.18f, 0.62f, patchNoise + addedH * 0.09f)
                zoneMineRustVein = smoothstep(0.32f, 0.74f, fbm(x * 0.045f + 7.2f, z * 0.045f - 4.8f, 3))
                val yardDist = hypot(lx - 4f, lz + 4f) + edgeWarp * 0.45f
                zoneMineDirtT = (1f - smoothstep(8f, 34f, yardDist)) * smoothstep(0.35f, 0.78f, patchNoise) * 0.32f
            }

            // --- ZONE 6: GRANITE STONE QUARRY ---
            val dQuarry = hypot(x - QUARRY_X, z - QUARRY_Z)
            val dQuarryW = dQuarry + edgeWarp * 0.75f
            if (dQuarryW < QUARRY_R + 34f) {
                val qBlend = 1f - smoothstep(QUARRY_R * 0.56f, QUARRY_R + 34f, dQuarryW)
                val lx = x - QUARRY_X
                val lz = z - QUARRY_Z
                val cliffProj = lx * 0.82f - lz * 0.57f + edgeWarp * 0.25f
                val peakMask = smoothstep(4f, 58f, cliffProj) * (1f - smoothstep(42f, QUARRY_R + 12f, dQuarryW))
                val graniteRidge = ridgedFbm(x * 0.028f - 1.7f, z * 0.028f + 5.3f, 4)
                val addedH = peakMask * (9.5f + graniteRidge * 7.8f) * qBlend
                elev += addedH
                val footMask = smoothstep(-4f, 22f, cliffProj) * (1f - smoothstep(38f, QUARRY_R + 4f, dQuarryW)) * qBlend
                zoneQuarryRockT = max(
                    smoothstep(0.45f, 4.5f, addedH),
                    footMask * smoothstep(0.28f, 0.72f, patchNoise) * 0.58f
                )
            }

            // --- ZONE 1: DEEP FOREST ---
            val dForestW = hypot(x - FOREST_X, z - FOREST_Z) + edgeWarp * 1.1f
            if (dForestW < FOREST_R + 28f) {
                val fCore = 1f - smoothstep(FOREST_R * 0.34f, FOREST_R + 28f, dForestW)
                zoneForestMossT = fCore * fCore * (0.55f + 0.45f * patchNoise) * 0.62f
            }

            // --- ZONE 3: WILDFLOWER MEADOW ---
            val dMeadowW = hypot(x - MEADOW_X, z - MEADOW_Z) + edgeWarp
            if (dMeadowW < MEADOW_R + 34f) {
                val mBlend = 1f - smoothstep(MEADOW_R * 0.30f, MEADOW_R + 34f, dMeadowW)
                zoneMeadowWarmT = mBlend * (0.35f + 0.65f * patchNoise) * 0.12f
            }
        } else {
            // --- 75 AURELIA ZONES + 40 OUTER CONTINENT ZONES (O(1) SPATIAL GRID LOOKUP) ---
            val bucket: IntArray?
            val zonesList: List<ExpandedZoneSpec>?
            if (abs(x) < 5600f && abs(z) < 4400f) {
                val gx = ((x - EZ_MIN_X) * EZ_INV_CELL_X).toInt().coerceIn(0, EZ_GRID_COLS - 1)
                val gz = ((z - EZ_MIN_Z) * EZ_INV_CELL_Z).toInt().coerceIn(0, EZ_GRID_ROWS - 1)
                bucket = expandedZoneGrid[gz * EZ_GRID_COLS + gx]
                zonesList = if (bucket != null) expandedAureliaZones else null
            } else if (abs(x) < HALF_W && abs(z) < HALF_D) {
                val gx = ((x + HALF_W) * OZ_INV_CELL_X).toInt().coerceIn(0, OZ_GRID_COLS - 1)
                val gz = ((z + HALF_D) * OZ_INV_CELL_Z).toInt().coerceIn(0, OZ_GRID_ROWS - 1)
                bucket = outerZoneGrid[gz * OZ_GRID_COLS + gx]
                zonesList = if (bucket != null) expandedOuterZones else null
            } else {
                bucket = null
                zonesList = null
            }
            if (bucket != null && zonesList != null) {
                for (bi in bucket.indices) {
                    val ez = zonesList[bucket[bi]]
                    val dx = x - ez.x
                    val maxR = ez.radius + 58f
                    if (abs(dx) > maxR) continue
                    val dz = z - ez.z
                    if (abs(dz) > maxR) continue
                    val edgeWarp = (fbm(x * 0.017f + 4.3f, z * 0.017f - 2.7f, 2) - 0.5f) * 34f
                    val patchNoise = fbm(x * 0.044f - 1.9f, z * 0.044f + 3.6f, 3)
                    val dist = fastDist(dx, dz)
                    when (ez.kind) {
                        ExpandedZoneKind.FOREST -> {
                            val dW = dist + edgeWarp * 1.1f
                            if (dW < ez.radius + 36f) {
                                val fCore = 1f - smoothstep(ez.radius * 0.34f, ez.radius + 36f, dW)
                                zoneForestMossT = max(zoneForestMossT, fCore * fCore * (0.55f + 0.45f * patchNoise) * 0.62f)
                            }
                        }
                        ExpandedZoneKind.IRON_MINE -> {
                            val dW = dist + edgeWarp * 0.75f
                            if (dW < ez.radius + 34f) {
                                val mBlend = 1f - smoothstep(ez.radius * 0.54f, ez.radius + 34f, dW)
                                val fx = cos(ez.rot); val fz = sin(ez.rot)
                                val uphillProj = (dx * fx + dz * fz) + edgeWarp * 0.35f
                                val ridgeMask = smoothstep(-4f, 44f, uphillProj) * (1f - smoothstep(32f, ez.radius + 8f, dW))
                                val cragNoise = ridgedFbm(x * 0.030f + 3.1f, z * 0.030f - 2.4f, 3)
                                val rawAdd = ridgeMask * (11.5f + cragNoise * 8.5f)
                                val steppedAdd = if (rawAdd > 0.5f) {
                                    val bench = floor(rawAdd / 3.8f) * 3.8f
                                    lerp(rawAdd, bench + (rawAdd - bench) * 0.44f, 0.45f)
                                } else 0f
                                val addedH = steppedAdd * mBlend
                                elev += addedH
                                zoneMineRockT = max(zoneMineRockT, smoothstep(0.45f, 4.6f, addedH) * smoothstep(0.18f, 0.62f, patchNoise + addedH * 0.09f))
                                zoneMineRustVein = max(zoneMineRustVein, smoothstep(0.32f, 0.74f, fbm(x * 0.045f + 7.2f, z * 0.045f - 4.8f, 3)))
                                val yardDist = dist + edgeWarp * 0.45f
                                zoneMineDirtT = max(zoneMineDirtT, (1f - smoothstep(10f, 38f, yardDist)) * smoothstep(0.35f, 0.78f, patchNoise) * 0.32f)
                            }
                        }
                        ExpandedZoneKind.GRANITE_QUARRY -> {
                            val dW = dist + edgeWarp * 0.75f
                            if (dW < ez.radius + 38f) {
                                val qBlend = 1f - smoothstep(ez.radius * 0.56f, ez.radius + 38f, dW)
                                val fx = cos(ez.rot); val fz = sin(ez.rot)
                                val cliffProj = (dx * fx + dz * fz) + edgeWarp * 0.25f
                                val peakMask = smoothstep(4f, 58f, cliffProj) * (1f - smoothstep(44f, ez.radius + 14f, dW))
                                val graniteRidge = ridgedFbm(x * 0.028f - 1.7f, z * 0.028f + 5.3f, 4)
                                val addedH = peakMask * (10.5f + graniteRidge * 8.2f) * qBlend
                                elev += addedH
                                val footMask = smoothstep(-4f, 22f, cliffProj) * (1f - smoothstep(40f, ez.radius + 6f, dW)) * qBlend
                                val rockT = max(smoothstep(0.45f, 4.5f, addedH), footMask * smoothstep(0.28f, 0.72f, patchNoise) * 0.58f)
                                zoneQuarryRockT = max(zoneQuarryRockT, rockT)
                            }
                        }
                    }
                }
            }

            // --- 14 SCENIC EXPANDED LAKES ACROSS ALL 5 CONTINENTS ---
            for (lake in expandedLakes) {
                if (abs(x - lake.x) > lake.maxBoundR || abs(z - lake.z) > lake.maxBoundR) continue
                val nDist = lake.normDist(x, z)
                if (nDist < 1.52f) {
                    val wy = lake.waterY
                    if (nDist < 1.06f) {
                        val bedMask = 1f - smoothstep(0.62f, 1.06f, nDist)
                        val bedDepth = 2.8f + (1f - (nDist / 1.06f) * (nDist / 1.06f)) * 7.8f
                        val targetBedY = wy - bedDepth
                        elev = min(elev, lerp(elev, targetBedY, smoothstep(0f, 0.58f, bedMask)))
                    }
                    if (nDist in 0.96f..1.52f) {
                        val bankCradle = smoothstep(0.96f, 1.18f, nDist) * (1f - smoothstep(1.26f, 1.52f, nDist))
                        if (bankCradle > 0.001f) {
                            elev = lerp(elev, max(elev, wy + 2.8f), bankCradle * 0.88f)
                        }
                    }
                    val depth = max(0f, wy - elev)
                    zoneWaterDepth = max(zoneWaterDepth, depth)
                    val lakeEnv = 1f - smoothstep(1.02f, 1.32f, nDist)
                    val rawShore = 1f - smoothstep(-0.35f, 2.2f, elev - wy)
                    zoneShoreT = max(zoneShoreT, max(smoothstep(0f, 0.35f, depth), rawShore * lakeEnv))
                }
            }
        }

        // --- 12 GRAND WINDING RIVERS ACROSS ALL 5 CONTINENTS (4 Aurelia + 8 Outer Continents) ---
        if (distOutsideVillage > 160f) {
            val rQuery = riverQueryTls.get()!!
            val inAureliaCore = abs(x) < 6600f && abs(z) < 5400f
            for (river in expandedRivers) {
                if (!river.closestTo(x, z, rQuery)) continue
                val d = rQuery[0]
                val t = rQuery[1]
                val srcFade = river.sourceFadeAt(t)
                if (srcFade <= 0.01f) continue
                val effW = river.effectiveHalfWidthAt(t)
                val localGridStep = if (inAureliaCore) {
                    val tier2Blend = smoothstep(1680f, 1840f, max(abs(x), abs(z)))
                    lerp(16.7f, 50.0f, tier2Blend)
                } else {
                    50.0f // All 4 outer continents run at exact 50u Aurelia Tier 2 precision!
                }
                val chanR = max(effW * 1.24f, effW + localGridStep * 0.90f)
                val haloR = chanR * 1.82f + 24f
                if (d < haloR) {
                    val localWy = river.waterYAtT(t)
                    if (localWy.isFinite()) {
                        if (d < chanR) {
                            val u = (d / chanR).coerceIn(0f, 1f)
                            val depthScale = (0.78f + 0.22f * smoothstep(0.0f, 0.30f, t))
                            val bedDepth = (6.2f + (1f - u * u) * 6.8f) * depthScale * srcFade
                            val bedMask = (1f - smoothstep(0.72f, 1.0f, u)) * srcFade
                            val targetBedY = localWy - bedDepth
                            elev = min(elev, lerp(elev, targetBedY, smoothstep(0f, 0.50f, bedMask)))
                        }
                        val coastBankFade = smoothstep(0.04f, 0.16f, mask)
                        val slopeCradleScale = lerp(0.58f, 0.38f, smoothstep(68f, 130f, elev))
                        val bankWeight = srcFade * coastBankFade * slopeCradleScale
                        if (d in (chanR * 1.04f)..haloR && bankWeight > 0.01f) {
                            val bankCradle = smoothstep(chanR * 1.04f, chanR * 1.34f, d) *
                                (1f - smoothstep(chanR * 1.48f, haloR, d)) * bankWeight
                            if (bankCradle > 0.001f) {
                                val rimLift = lerp(1.1f, 2.0f, smoothstep(0.08f, 0.38f, t))
                                elev = lerp(elev, max(elev, localWy + rimLift), bankCradle)
                            }
                        }
                        val depth = max(0f, localWy - elev) * srcFade
                        zoneWaterDepth = max(zoneWaterDepth, depth)
                        val riverEnv = (1f - smoothstep(effW * 0.90f, chanR * 1.28f, d)) * srcFade
                        val rawShore = 1f - smoothstep(-0.32f, 2.2f, elev - localWy)
                        zoneShoreT = max(zoneShoreT, max(smoothstep(0f, 0.30f, depth), rawShore * riverEnv))
                    }
                }
            }
        }

        // ---------------- BIOME & REALISTIC COLOR CLASSIFICATION ----------------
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

        // 2. Polar Glaciers & Ice Caps (smooth frost transition into tundra/taiga; rivers cut cleanly through!)
        val glacierBlend = smoothstep(0.36f, 0.72f, polarFactor)
        if (glacierBlend > 0.50f && zoneWaterDepth <= 0.05f) {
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

        // 3. Snow-Capped Alpine Mountain Ranges (let river channels cut cleanly through!)
        val snowLine = 185f - polarFactor * 80f + nDetail * 24f
        if (inNordheim < 0.5f && inVerdantia < 0.5f && elev > snowLine - 48f && zoneWaterDepth <= 0.05f) {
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
        if (elev < 13.5f && mask < 0.16f && distOutsideVillage > 260f && zoneWaterDepth <= 0.05f) {
            val shoreT = 1f - smoothstep(4.5f, 13.5f, elev)
            if (inNordheim > 0.35f) {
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
            val sqBeach = sandQuarrySiteCache
            val nearSandQuarry = sqBeach != null &&
                abs(x - sqBeach.centerX) < 94f && abs(z - sqBeach.centerZ) < 94f &&
                hypot(x - sqBeach.centerX, z - sqBeach.centerZ) < 88f
            if (wetlandMask > 0.40f && !nearSandQuarry) {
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
            val quarryBoost = if (nearSandQuarry) 1f else 0f
            val sandT = max(shoreT, quarryBoost * 0.92f)
            return TerrainSample(
                height = elev,
                biome = WorldBiome.SANDY_BEACH,
                r = lerp(0.55f, 0.85f, sandT) + (nDetail - 0.5f) * 0.05f,
                g = lerp(0.57f, 0.76f, sandT) + (nDetail - 0.5f) * 0.05f,
                b = lerp(0.35f, 0.53f, sandT) + (nDetail - 0.5f) * 0.04f,
                roughness = 0.80f, lavaGlow = 0f, waterDepth = 0f,
                rockWeight = 0.06f, sandSnowWeight = max(0.88f * shoreT + 0.12f, quarryBoost * 0.94f)
            )
        }

        // Compute base continental biome color & PBR parameters, then seamlessly blend all specialized zones
        // (forests, mines, quarries, riverbanks & lakeshores) across ALL 5 continents identically to Aurelia!
        var finalR: Float
        var finalG: Float
        var finalB: Float
        var finalRough = 0.88f
        var finalRockW = 0f
        var finalSandW = 0f
        var finalBiome: WorldBiome

        when {
            // 5. Solaris Grand Canyons, Red Rock Mesas & High Plateaus
            inSolaris > 0.30f -> {
                val mesaT = smoothstep(0.14f, 0.45f, max(canyonCarve, mesaFactor))
                val strata = sin(elev * 0.18f) * 0.5f + 0.5f
                val canyonR = lerp(0.60f, 0.78f, strata) + (nDetail - 0.5f) * 0.06f
                val canyonG = lerp(0.31f, 0.46f, strata) + (nDetail - 0.5f) * 0.04f
                val canyonB = lerp(0.19f, 0.28f, strata) + (nDetail - 0.5f) * 0.03f
                val platR = 0.62f + (nDetail - 0.5f) * 0.06f
                val platG = 0.54f + (nDetail - 0.5f) * 0.06f
                val platB = 0.35f + (nDetail - 0.5f) * 0.05f
                finalBiome = if (mesaT > 0.35f) WorldBiome.CANYON_MESA else WorldBiome.HIGH_PLATEAU
                finalR = lerp(platR, canyonR, mesaT)
                finalG = lerp(platG, canyonG, mesaT)
                finalB = lerp(platB, canyonB, mesaT)
                finalRough = 0.87f
                finalRockW = lerp(0.55f, 0.94f, mesaT)
                finalSandW = lerp(0.20f, 0.06f, mesaT)
            }
            // 6. Saharania Erg Sand Dunes & Savanna Grasslands
            inSaharania > 0.30f -> {
                val duneT = smoothstep(0.18f, 0.50f, duneMask)
                val savR = 0.64f + (nDetail - 0.5f) * 0.07f
                val savG = 0.58f + (nDetail - 0.5f) * 0.06f
                val savB = 0.29f + (nDetail - 0.5f) * 0.04f
                val dunR = 0.86f + (nDetail - 0.5f) * 0.06f
                val dunG = 0.71f + (nDetail - 0.5f) * 0.05f
                val dunB = 0.42f + (nDetail - 0.5f) * 0.04f
                finalBiome = if (duneT > 0.42f) WorldBiome.DESERT_DUNES else WorldBiome.SAVANNA
                finalR = lerp(savR, dunR, duneT)
                finalG = lerp(savG, dunG, duneT)
                finalB = lerp(savB, dunB, duneT)
                finalRough = lerp(0.88f, 0.80f, duneT)
                finalRockW = 0.06f
                finalSandW = lerp(0.16f, 0.94f, duneT)
            }
            // 7. Verdantia Tropical Rainforest & Wetlands
            inVerdantia > 0.30f -> {
                val marshT = smoothstep(0.24f, 0.58f, wetlandMask)
                finalBiome = if (marshT > 0.45f) WorldBiome.WETLAND_MARSH else WorldBiome.TROPICAL_RAINFOREST
                finalR = lerp(0.18f, 0.24f, marshT) + nDetail * 0.07f
                finalG = lerp(0.43f, 0.37f, marshT) + nDetail * 0.09f
                finalB = lerp(0.18f, 0.22f, marshT) + nDetail * 0.05f
                finalRough = lerp(0.86f, 0.58f, marshT)
                finalRockW = 0.08f
                finalSandW = 0.04f
            }
            // 8. Nordheim Tundra & Boreal Taiga
            inNordheim > 0.30f -> {
                val tundraT = max(smoothstep(-12600f, -15200f, z), smoothstep(76f, 124f, elev))
                finalBiome = if (tundraT > 0.45f) WorldBiome.ARCTIC_TUNDRA else WorldBiome.BOREAL_TAIGA
                finalR = lerp(0.22f, 0.53f, tundraT) + (nDetail - 0.5f) * 0.07f
                finalG = lerp(0.36f, 0.54f, tundraT) + (nDetail - 0.5f) * 0.07f
                finalB = lerp(0.23f, 0.43f, tundraT) + (nDetail - 0.5f) * 0.06f
                finalRough = 0.88f
                finalRockW = lerp(0.18f, 0.34f, tundraT)
                finalSandW = lerp(0.06f, 0.28f, tundraT)
            }
            // 9. Central Aurelia & Temperate Islands (100% preserved Aurelia palette!)
            elev > 130f -> {
                finalBiome = WorldBiome.HIGH_PLATEAU
                finalR = 0.44f + (nDetail - 0.5f) * 0.06f
                finalG = 0.47f + (nDetail - 0.5f) * 0.06f
                finalB = 0.31f + (nDetail - 0.5f) * 0.05f
                finalRough = 0.88f
                finalRockW = 0.58f
                finalSandW = 0.06f
            }
            else -> {
                val meadowBlend = smoothstep(0f, 420f, distOutsideVillage)
                val forestT = smoothstep(0.50f, 0.66f, nMacro) * smoothstep(14f, 36f, elev) * meadowBlend
                val hillT = smoothstep(32f, 68f, elev) * meadowBlend
                val baseR = lerp(0.337f, 0.365f + (nDetail - 0.5f) * 0.055f, meadowBlend)
                val baseG = lerp(0.404f, 0.435f + (nDetail - 0.5f) * 0.055f, meadowBlend)
                val baseB = lerp(0.200f, 0.208f + (nDetail - 0.5f) * 0.038f, meadowBlend)
                finalR = lerp(baseR, 0.25f + nDetail * 0.06f, forestT)
                finalG = lerp(baseG, 0.38f + nDetail * 0.07f, forestT)
                finalB = lerp(baseB, 0.18f + nDetail * 0.045f, forestT)
                finalRough = 0.88f
                finalRockW = hillT * 0.24f
                finalSandW = 0f
                finalBiome = when {
                    forestT > 0.45f -> WorldBiome.TEMPERATE_FOREST
                    hillT > 0.45f -> WorldBiome.ROLLING_HILLS
                    else -> WorldBiome.TEMPERATE_PLAINS
                }
            }
        }

        // Seamless organic blending of specialized terrain zones across ALL 5 continents!
        if (zoneForestMossT > 0.001f) {
            val mossR = if (inSaharania > 0.3f) 0.26f + nDetail * 0.06f else 0.22f + nDetail * 0.055f
            val mossG = if (inSaharania > 0.3f) 0.48f + nDetail * 0.07f else 0.34f + nDetail * 0.065f
            val mossB = if (inSaharania > 0.3f) 0.20f + nDetail * 0.04f else 0.15f + nDetail * 0.035f
            finalR = lerp(finalR, mossR, zoneForestMossT)
            finalG = lerp(finalG, mossG, zoneForestMossT)
            finalB = lerp(finalB, mossB, zoneForestMossT)
            if (zoneForestMossT > 0.18f) {
                finalBiome = when {
                    inNordheim > 0.3f -> WorldBiome.BOREAL_TAIGA
                    inSaharania > 0.3f -> WorldBiome.DESERT_OASIS
                    inVerdantia > 0.3f -> WorldBiome.TROPICAL_RAINFOREST
                    else -> WorldBiome.TEMPERATE_FOREST
                }
            }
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
            if (zoneMineRockT > 0.35f && abs(x) < 6600f && abs(z) < 5400f) finalBiome = WorldBiome.ROLLING_HILLS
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
            if (zoneQuarryRockT > 0.35f && abs(x) < 6600f && abs(z) < 5400f) finalBiome = WorldBiome.HIGH_PLATEAU
        }
        if (zoneShoreT > 0.001f) {
            val bedT = smoothstep(0f, 3.2f, zoneWaterDepth)
            val alpineBank = smoothstep(58f, 115f, elev)
            val dryR: Float
            val dryG: Float
            val dryB: Float
            when {
                inSaharania > 0.30f -> {
                    // Lush emerald desert oasis ribbon bordering Saharania's rivers & oasis lakes!
                    dryR = 0.29f; dryG = 0.53f; dryB = 0.24f
                }
                inSolaris > 0.30f -> {
                    // Warm terracotta canyon sandstone riverbanks
                    dryR = 0.58f; dryG = 0.38f; dryB = 0.24f
                }
                inNordheim > 0.30f -> {
                    // Cool Nordic glacial river granite pebbles
                    dryR = 0.35f; dryG = 0.39f; dryB = 0.38f
                }
                inVerdantia > 0.30f -> {
                    // Lush mossy rainforest riverbanks
                    dryR = 0.22f; dryG = 0.40f; dryB = 0.22f
                }
                else -> {
                    dryR = lerp(0.52f, 0.35f, alpineBank)
                    dryG = lerp(0.50f, 0.38f, alpineBank)
                    dryB = lerp(0.34f, 0.35f, alpineBank)
                }
            }
            val shoreR = lerp(dryR, 0.24f, bedT) + (nDetail - 0.5f) * 0.05f
            val shoreG = lerp(dryG, 0.34f, bedT) + (nDetail - 0.5f) * 0.05f
            val shoreB = lerp(dryB, 0.29f, bedT) + (nDetail - 0.5f) * 0.04f
            finalR = lerp(finalR, shoreR, zoneShoreT)
            finalG = lerp(finalG, shoreG, zoneShoreT)
            finalB = lerp(finalB, shoreB, zoneShoreT)
            finalRough = lerp(finalRough, 0.58f, zoneShoreT)
            finalRockW = lerp(finalRockW, lerp(0.18f, 0.72f, alpineBank), zoneShoreT)
            finalSandW = lerp(finalSandW, lerp(0.64f, 0.14f, alpineBank), zoneShoreT)
            if (zoneWaterDepth > 0.05f) finalBiome = WorldBiome.RIVER_LAKE
            else if (zoneShoreT > 0.45f) {
                finalBiome = when {
                    inSaharania > 0.30f -> WorldBiome.DESERT_OASIS
                    alpineBank > 0.5f -> WorldBiome.ROLLING_HILLS
                    else -> WorldBiome.SANDY_BEACH
                }
            }
        }

        // Seamless golden beach-sand dune apron around Aurelia's Coastal Sand Quarry ("아노 모래 채굴장")
        val sqApron = sandQuarrySiteCache
        if (sqApron != null && zoneWaterDepth <= 0.05f &&
            abs(x - sqApron.centerX) < 94f && abs(z - sqApron.centerZ) < 94f
        ) {
            val dSq = hypot(x - sqApron.centerX, z - sqApron.centerZ)
            val sqT = 1f - smoothstep(42f, 88f, dSq)
            if (sqT > 0.001f) {
                finalR = lerp(finalR, 0.84f + (nDetail - 0.5f) * 0.05f, sqT)
                finalG = lerp(finalG, 0.75f + (nDetail - 0.5f) * 0.04f, sqT)
                finalB = lerp(finalB, 0.52f + (nDetail - 0.5f) * 0.04f, sqT)
                finalRough = lerp(finalRough, 0.80f, sqT)
                finalRockW = lerp(finalRockW, 0.05f, sqT)
                finalSandW = max(finalSandW, 0.94f * sqT)
                if (sqT > 0.35f) finalBiome = WorldBiome.SANDY_BEACH
            }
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
        // 1. UI World Atlas Minimap (300 x 240 — crisp relief across all 9 equal-sized continents!)
        val mw = 300; val mh = 240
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
                if (s.biome == WorldBiome.RIVER_LAKE && s.waterDepth > 0.25f) {
                    baseR[i] = 0.14f
                    baseG[i] = 0.52f
                    baseB[i] = 0.58f
                } else {
                    baseR[i] = s.r
                    baseG[i] = s.g
                    baseB[i] = s.b
                }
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

        // 2. Ultra-Precision Ocean Bathymetry & Coastal Reef Texture (640 x 512 — crisp shorelines across all 9 continents!)
        val bw = 640; val bh = 512
        val bathyPx = IntArray(bw * bh)
        val reefSitesSnap = coralReefSites
        for (py in 0 until bh) {
            val wz = ((py + 0.5f) / bh - 0.5f) * WORLD_DEPTH
            val rowOff = py * bw
            for (px in 0 until bw) {
                val wx = ((px + 0.5f) / bw - 0.5f) * WORLD_WIDTH
                val m = continentMask(wx, wz)
                val depthNorm = ((-m * 2.25f).coerceIn(0f, 1f))
                val isTrop = if ((wz > 4200f && wx > 7600f) || hypot(wx - 11600f, wz - 1200f) < 2200f) 1f else 0f
                var reefGlow = (isTrop * (1f - smoothstep(0.015f, 0.36f, depthNorm)))
                if (m < 0.02f) {
                    for (cr in reefSitesSnap) {
                        val dx = wx - cr.x
                        val dz = wz - cr.z
                        val bound = cr.radius * 3.2f
                        if (abs(dx) < bound && abs(dz) < bound) {
                            val d = sqrt(dx * dx + dz * dz)
                            val g = 1f - smoothstep(cr.radius * 0.75f, bound, d)
                            if (g > reefGlow) reefGlow = g
                        }
                    }
                }
                val reefFactor = reefGlow.coerceIn(0f, 1f)
                val polarNorthB = smoothstep(-18800f, -21400f, wz) * (1f - smoothstep(4800f, 8200f, abs(wx)))
                val polarSouthB = smoothstep(18800f, 21400f, wz) * (1f - smoothstep(5200f, 8400f, abs(wx)))
                val nordCold = smoothstep(-7400f, -10000f, wx) * smoothstep(-5200f, -7200f, wz) * 0.65f
                val polar = max(max(polarNorthB, polarSouthB), nordCold)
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
     * Exact barycentric elevation on the 8-tier GPU rendered terrain mesh:
     * Tier 0 (±600 @ 8.33u), Tier 1 (±1800 @ 16.67u), Tier 2 Aurelia (±6600x±5400 @ 50u),
     * Tier 4..7 Nordheim/Solaris/Saharania/Verdantia (each 13200x10800 @ 50u),
     * Tier 3 Ocean & Islands (45600x37200 @ 200u)
     * so every building, quarry cliff, rail, shadow & tree sits 100% flush with zero floating!
     */
    fun renderedTerrainY(px: Float, pz: Float): Float {
        if (!px.isFinite() || !pz.isFinite()) return 0f
        val minX: Float; val minZ: Float; val dx: Float; val dz: Float; val cols: Int; val rows: Int
        val cache: FloatArray
        when {
            abs(px) < 600f && abs(pz) < 600f -> {
                minX = -600f; minZ = -600f; cols = 144; rows = 144
                dx = 1200f / 144f; dz = 1200f / 144f
                cache = tier0HeightCache
            }
            abs(px) < 1800f && abs(pz) < 1800f -> {
                minX = -1800f; minZ = -1800f; cols = 216; rows = 216
                dx = 3600f / 216f; dz = 3600f / 216f
                cache = tier1HeightCache
            }
            abs(px) < 6600f && abs(pz) < 5400f -> {
                minX = -6600f; minZ = -5400f; cols = 264; rows = 216
                dx = 50f; dz = 50f
                cache = tier2HeightCache
            }
            px >= TIER4_MIN_X && px <= TIER4_MAX_X && pz >= TIER4_MIN_Z && pz <= TIER4_MAX_Z -> {
                minX = TIER4_MIN_X; minZ = TIER4_MIN_Z; cols = 264; rows = 216
                dx = 50f; dz = 50f
                cache = tier4HeightCache
            }
            px >= TIER5_MIN_X && px <= TIER5_MAX_X && pz >= TIER5_MIN_Z && pz <= TIER5_MAX_Z -> {
                minX = TIER5_MIN_X; minZ = TIER5_MIN_Z; cols = 264; rows = 216
                dx = 50f; dz = 50f
                cache = tier5HeightCache
            }
            px >= TIER6_MIN_X && px <= TIER6_MAX_X && pz >= TIER6_MIN_Z && pz <= TIER6_MAX_Z -> {
                minX = TIER6_MIN_X; minZ = TIER6_MIN_Z; cols = 264; rows = 216
                dx = 50f; dz = 50f
                cache = tier6HeightCache
            }
            px >= TIER7_MIN_X && px <= TIER7_MAX_X && pz >= TIER7_MIN_Z && pz <= TIER7_MAX_Z -> {
                minX = TIER7_MIN_X; minZ = TIER7_MIN_Z; cols = 264; rows = 216
                dx = 50f; dz = 50f
                cache = tier7HeightCache
            }
            px >= TIER8_MIN_X && px <= TIER8_MAX_X && pz >= TIER8_MIN_Z && pz <= TIER8_MAX_Z -> {
                minX = TIER8_MIN_X; minZ = TIER8_MIN_Z; cols = 264; rows = 216
                dx = 50f; dz = 50f
                cache = tier8HeightCache
            }
            px >= TIER9_MIN_X && px <= TIER9_MAX_X && pz >= TIER9_MIN_Z && pz <= TIER9_MAX_Z -> {
                minX = TIER9_MIN_X; minZ = TIER9_MIN_Z; cols = 264; rows = 216
                dx = 50f; dz = 50f
                cache = tier9HeightCache
            }
            px >= TIER10_MIN_X && px <= TIER10_MAX_X && pz >= TIER10_MIN_Z && pz <= TIER10_MAX_Z -> {
                minX = TIER10_MIN_X; minZ = TIER10_MIN_Z; cols = 264; rows = 216
                dx = 50f; dz = 50f
                cache = tier10HeightCache
            }
            px >= TIER11_MIN_X && px <= TIER11_MAX_X && pz >= TIER11_MIN_Z && pz <= TIER11_MAX_Z -> {
                minX = TIER11_MIN_X; minZ = TIER11_MIN_Z; cols = 264; rows = 216
                dx = 50f; dz = 50f
                cache = tier11HeightCache
            }
            px < 0f -> {
                minX = -HALF_W; minZ = -HALF_D; cols = 150; rows = 240
                dx = 200f; dz = 200f
                cache = tier3LHeightCache
            }
            else -> {
                minX = 0f; minZ = -HALF_D; cols = 150; rows = 240
                dx = 200f; dz = 200f
                cache = tier3RHeightCache
            }
        }
        val fx = ((px - minX) / dx).coerceIn(0f, cols - 0.0001f)
        val fz = ((pz - minZ) / dz).coerceIn(0f, rows - 0.0001f)
        val ix = fx.toInt().coerceIn(0, cols - 1)
        val iz = fz.toInt().coerceIn(0, rows - 1)
        val u = fx - ix
        val v = fz - iz
        val x0 = minX + ix * dx; val x1 = x0 + dx
        val z0 = minZ + iz * dz; val z1 = z0 + dz
        val vx = cols + 1
        val h00 = cachedTierHeight(cache, vx, ix, iz, x0, z0)
        val h11 = cachedTierHeight(cache, vx, ix + 1, iz + 1, x1, z1)
        val res = if (u <= v) {
            val h01 = cachedTierHeight(cache, vx, ix, iz + 1, x0, z1)
            h00 + (h01 - h00) * v + (h11 - h01) * u
        } else {
            val h10 = cachedTierHeight(cache, vx, ix + 1, iz, x1, z0)
            h00 + (h10 - h00) * u + (h11 - h10) * v
        }
        return if (res.isFinite()) res else 0f
    }

    /**
     * Zero-allocation cached barycentric height & surface normal on the 8-tier GPU terrain mesh.
     * Writes [height, nx, ny, nz] into out4.
     */
    fun renderedTerrainSurface(px: Float, pz: Float, out4: FloatArray) {
        if (!px.isFinite() || !pz.isFinite()) {
            out4[0] = 0f; out4[1] = 0f; out4[2] = 1f; out4[3] = 0f
            return
        }
        val minX: Float; val minZ: Float; val dx: Float; val dz: Float; val cols: Int; val rows: Int
        val cache: FloatArray
        when {
            abs(px) < 600f && abs(pz) < 600f -> {
                minX = -600f; minZ = -600f; cols = 144; rows = 144
                dx = 1200f / 144f; dz = 1200f / 144f
                cache = tier0HeightCache
            }
            abs(px) < 1800f && abs(pz) < 1800f -> {
                minX = -1800f; minZ = -1800f; cols = 216; rows = 216
                dx = 3600f / 216f; dz = 3600f / 216f
                cache = tier1HeightCache
            }
            abs(px) < 6600f && abs(pz) < 5400f -> {
                minX = -6600f; minZ = -5400f; cols = 264; rows = 216
                dx = 50f; dz = 50f
                cache = tier2HeightCache
            }
            px >= TIER4_MIN_X && px <= TIER4_MAX_X && pz >= TIER4_MIN_Z && pz <= TIER4_MAX_Z -> {
                minX = TIER4_MIN_X; minZ = TIER4_MIN_Z; cols = 264; rows = 216
                dx = 50f; dz = 50f
                cache = tier4HeightCache
            }
            px >= TIER5_MIN_X && px <= TIER5_MAX_X && pz >= TIER5_MIN_Z && pz <= TIER5_MAX_Z -> {
                minX = TIER5_MIN_X; minZ = TIER5_MIN_Z; cols = 264; rows = 216
                dx = 50f; dz = 50f
                cache = tier5HeightCache
            }
            px >= TIER6_MIN_X && px <= TIER6_MAX_X && pz >= TIER6_MIN_Z && pz <= TIER6_MAX_Z -> {
                minX = TIER6_MIN_X; minZ = TIER6_MIN_Z; cols = 264; rows = 216
                dx = 50f; dz = 50f
                cache = tier6HeightCache
            }
            px >= TIER7_MIN_X && px <= TIER7_MAX_X && pz >= TIER7_MIN_Z && pz <= TIER7_MAX_Z -> {
                minX = TIER7_MIN_X; minZ = TIER7_MIN_Z; cols = 264; rows = 216
                dx = 50f; dz = 50f
                cache = tier7HeightCache
            }
            px >= TIER8_MIN_X && px <= TIER8_MAX_X && pz >= TIER8_MIN_Z && pz <= TIER8_MAX_Z -> {
                minX = TIER8_MIN_X; minZ = TIER8_MIN_Z; cols = 264; rows = 216
                dx = 50f; dz = 50f
                cache = tier8HeightCache
            }
            px >= TIER9_MIN_X && px <= TIER9_MAX_X && pz >= TIER9_MIN_Z && pz <= TIER9_MAX_Z -> {
                minX = TIER9_MIN_X; minZ = TIER9_MIN_Z; cols = 264; rows = 216
                dx = 50f; dz = 50f
                cache = tier9HeightCache
            }
            px >= TIER10_MIN_X && px <= TIER10_MAX_X && pz >= TIER10_MIN_Z && pz <= TIER10_MAX_Z -> {
                minX = TIER10_MIN_X; minZ = TIER10_MIN_Z; cols = 264; rows = 216
                dx = 50f; dz = 50f
                cache = tier10HeightCache
            }
            px >= TIER11_MIN_X && px <= TIER11_MAX_X && pz >= TIER11_MIN_Z && pz <= TIER11_MAX_Z -> {
                minX = TIER11_MIN_X; minZ = TIER11_MIN_Z; cols = 264; rows = 216
                dx = 50f; dz = 50f
                cache = tier11HeightCache
            }
            px < 0f -> {
                minX = -HALF_W; minZ = -HALF_D; cols = 150; rows = 240
                dx = 200f; dz = 200f
                cache = tier3LHeightCache
            }
            else -> {
                minX = 0f; minZ = -HALF_D; cols = 150; rows = 240
                dx = 200f; dz = 200f
                cache = tier3RHeightCache
            }
        }
        val fx = ((px - minX) / dx).coerceIn(0f, cols - 0.0001f)
        val fz = ((pz - minZ) / dz).coerceIn(0f, rows - 0.0001f)
        val ix = fx.toInt().coerceIn(0, cols - 1)
        val iz = fz.toInt().coerceIn(0, rows - 1)
        val u = fx - ix
        val v = fz - iz
        val x0 = minX + ix * dx; val x1 = x0 + dx
        val z0 = minZ + iz * dz; val z1 = z0 + dz
        val vx = cols + 1
        val h00 = cachedTierHeight(cache, vx, ix, iz, x0, z0)
        val h11 = cachedTierHeight(cache, vx, ix + 1, iz + 1, x1, z1)
        val h: Float
        val dhdx: Float
        val dhdz: Float
        if (u <= v) {
            val h01 = cachedTierHeight(cache, vx, ix, iz + 1, x0, z1)
            h = h00 + (h01 - h00) * v + (h11 - h01) * u
            dhdx = (h11 - h01) / dx
            dhdz = (h01 - h00) / dz
        } else {
            val h10 = cachedTierHeight(cache, vx, ix + 1, iz, x1, z0)
            h = h00 + (h10 - h00) * u + (h11 - h10) * v
            dhdx = (h10 - h00) / dx
            dhdz = (h11 - h10) / dz
        }
        var nx = -dhdx; var ny = 1f; var nz = -dhdz
        val invLen = 1f / max(1e-5f, sqrt(nx * nx + ny * ny + nz * nz))
        nx *= invLen; ny *= invLen; nz *= invLen
        if (h.isFinite() && nx.isFinite() && ny.isFinite() && nz.isFinite()) {
            out4[0] = h
            out4[1] = nx
            out4[2] = ny
            out4[3] = nz
        } else {
            out4[0] = 0f; out4[1] = 0f; out4[2] = 1f; out4[3] = 0f
        }
    }

    /**
     * Human-readable Korean region & landform title for the current camera focus point.
     */
    fun describeLocation(x: Float, z: Float, distance: Float): Pair<String, String> {
        if (distance > 31000f) return "대륙 세계 지도" to "동일 크기 9대륙 · 각기 다른 대륙 형태 · 초정밀 다대륙 월드"
        if (distance < 520f && abs(x - TOWN_HALL_X) < TOWN_HALL_HALF_W + 24f && abs(z - TOWN_HALL_Z) < TOWN_HALL_HALF_D + 24f) {
            return "아노 시청" to "월드 최대 규모 메인 3층 대시청 · 쌍둥이 구리 돔 날개관 · 초대형 4면 청동 시계 종탑 · 왕립 시민 광장"
        }
        if (distance < 420f && abs(x - CATTLE_RANCH_X) < CATTLE_RANCH_HALF_W + 22f && abs(z - CATTLE_RANCH_Z) < CATTLE_RANCH_HALF_D + 22f) {
            return "아노 소 목장" to "얼룩 젖소 · 황소 방목장 · 젖소 외양간 · 풍차 급수대"
        }
        if (distance < 420f && abs(x - PIG_FARM_X) < PIG_FARM_HALF_W + 22f && abs(z - PIG_FARM_Z) < PIG_FARM_HALF_D + 22f) {
            return "아노 돼지 농장" to "진흙 목장 · 초정밀 분홍·얼룩 돼지 · 진흙 웅덩이 · 테라코타 돈사"
        }
        if (distance < 420f && abs(x - POULTRY_FARM_X) < POULTRY_FARM_HALF_W + 22f && abs(z - POULTRY_FARM_Z) < POULTRY_FARM_HALF_D + 22f) {
            return "아노 양계장" to "방목 닭장 · 수탉·암탉·병아리 무리 · 모이통 · 달걀 선별 오두막"
        }
        if (distance < 420f && abs(x - BARRACKS_X) < BARRACKS_HALF_W + 22f && abs(z - BARRACKS_Z) < BARRACKS_HALF_D + 22f) {
            return "아노 보병 병영" to "검병 전용 병영 · 2층 병영 본관 · 연병장 · 목인 검술 훈련 · 검 무기고 · 검병대"
        }
        if (distance < 420f && abs(x - ARCHERY_BARRACKS_X) < ARCHERY_BARRACKS_HALF_W + 22f && abs(z - ARCHERY_BARRACKS_Z) < ARCHERY_BARRACKS_HALF_D + 22f) {
            return "아노 궁수 훈련소" to "궁수 전용 훈련소 · 장궁 사격장 · 과녁 · 실시간 화살 사격 훈련 · 궁수대"
        }
        if (distance < 420f && abs(x - SPEAR_BARRACKS_X) < SPEAR_BARRACKS_HALF_W + 22f && abs(z - SPEAR_BARRACKS_Z) < SPEAR_BARRACKS_HALF_D + 22f) {
            return "아노 창병 병영" to "창병 전용 병영 · 2층 창병 본관 · 장창 찌르기 훈련장 · 창 무기고 · 창병대"
        }
        if (distance < 420f && abs(x - CAVALRY_BARRACKS_X) < CAVALRY_BARRACKS_HALF_W + 22f && abs(z - CAVALRY_BARRACKS_Z) < CAVALRY_BARRACKS_HALF_D + 22f) {
            return "아노 기병 훈련소" to "기병 전용 훈련소 · 2층 왕립 마구간 · 타원 마장 질주 · 장애물 도약 · 기마 창병대"
        }
        if (distance < 420f && abs(x - HORSE_STABLE_X) < HORSE_STABLE_HALF_W + 22f && abs(z - HORSE_STABLE_Z) < HORSE_STABLE_HALF_D + 22f) {
            return "아노 마구간" to "6칸 목조 마구간 · 건초 다락 도르래 · 편자 대장간 · 마차고 · 말 급수대 · 방목 말과 망아지"
        }
        if (distance < 420f && abs(x - SIEGE_WORKSHOP_X) < SIEGE_WORKSHOP_HALF_W + 22f && abs(z - SIEGE_WORKSHOP_Z) < SIEGE_WORKSHOP_HALF_D + 22f) {
            return "아노 공성제작소" to "대형 공성 병기 제작관 · 실시간 발사 투석기 · 공성추 · 공성탑 · 발리스타 · 주물 대장간 · 공병대"
        }
        if (distance < 420f && abs(x - RALLY_POINT_X) < RALLY_POINT_HALF_W + 24f && abs(z - RALLY_POINT_Z) < RALLY_POINT_HALF_D + 24f) {
            return "아노 병력 집결지" to "4개 병과 집결 구역 · 사령관 지휘 천막 · 중앙 나침반 광장 · 황실 대군기 · 군수 보급 마차 · 집결 개선문"
        }
        if (distance < 420f && abs(x - MARKETPLACE_X) < MARKETPLACE_HALF_W + 22f && abs(z - MARKETPLACE_Z) < MARKETPLACE_HALF_D + 22f) {
            return "아노 대시장" to "초정밀 부채꼴 석재·나침반 광장 · 바로크 2층 아케이드 본관·4면 시계종탑 · 16각 사자 분수대 · 10개 길드 노점 · 덮개 마차 · 상인·시민"
        }
        if (distance < 420f && abs(x - SMELTER_X) < SMELTER_HALF_W + 22f && abs(z - SMELTER_Z) < SMELTER_HALF_D + 22f) {
            return "아노 제련소" to "초정밀 벽돌·리벳 강철 제련관 · 쌍둥이 굴뚝 · 용광로·열풍로·쇳물 주조장 · 도가니 기중기 · 광석 호이스트·광차 · 모루·주괴 마차"
        }
        if (distance < 420f && abs(x - ORCHARD_X) < ORCHARD_HALF_W + 22f && abs(z - ORCHARD_Z) < ORCHARD_HALF_D + 22f) {
            return "아노 과수원" to "사과·배·복숭아 24그루 과수 숲 · 2층 사과주 양조·선별관 · 양봉장 · 수확 마차 · 과수원 농부"
        }
        if (distance < 420f && abs(x - SAWMILL_X) < SAWMILL_HALF_W + 22f && abs(z - SAWMILL_Z) < SAWMILL_HALF_D + 22f) {
            return "아노 제재소" to "실시간 회전 물레방아 수로 · 제재소 본관 · 목재 기중기 · 통나무 연못 · 각재 야적장 · 제재공"
        }
        if (distance < 420f && abs(x - CLINIC_X) < CLINIC_HALF_W + 20f && abs(z - CLINIC_Z) < CLINIC_HALF_D + 20f) {
            return "아노 의료소" to "2층 적십자 중앙 병원관 · 구리 돔 종탑 · 약초 치유 정원·분수대 · 유리 온실 · 구급 마차 · 의사와 간호사"
        }
        if (distance < 420f && abs(x - SMALL_WAREHOUSE_X) < SMALL_WAREHOUSE_HALF_W + 14f && abs(z - SMALL_WAREHOUSE_Z) < SMALL_WAREHOUSE_HALF_D + 14f) {
            return "아노 소형 창고" to "반목조 소형 보관고 · 다락 도르래 · 목재 하역대 · 수레 · 곡물 자루·오크통 · 창고 관리인"
        }
        if (distance < 420f && abs(x - MEDIUM_WAREHOUSE_X) < MEDIUM_WAREHOUSE_HALF_W + 16f && abs(z - MEDIUM_WAREHOUSE_Z) < MEDIUM_WAREHOUSE_HALF_D + 16f) {
            return "아노 중형 창고" to "2층 붉은 벽돌 상업 창고 · 쌍둥이 호이스트·목재 크레인 · 덮개 화물 마차 · 하역장 · 검수원"
        }
        if (distance < 420f && abs(x - LARGE_WAREHOUSE_X) < LARGE_WAREHOUSE_HALF_W + 20f && abs(z - LARGE_WAREHOUSE_Z) < LARGE_WAREHOUSE_HALF_D + 20f) {
            return "아노 대형 창고" to "3층 황실 대물류창고 · 중앙 시계 지휘탑 · 쌍둥이 갠트리 크레인 · 화물 철도·화차 · 물류 작업반"
        }
        if (distance < 520f && hypot(x - tradingPostSite.centerX, z - tradingPostSite.centerZ) < 64f) {
            return "아노 무역소" to "강변 대무역회관(콘토르) · 황금 시계종탑 · 항구·조선소 인접 석조 부두 · 천막 경매장 · 무역 범선 · 상단 인부"
        }
        if (distance < 520f && hypot(x - harborSite.centerX, z - harborSite.centerZ) < 62f) {
            return "아노 항구" to "동부 강변 석조 부두 · 세관·항만청 · 줄무늬 등대 · 목조 잔교 · 회전 크레인 · 정박 범선 · 항만 인부"
        }
        if (distance < 520f && hypot(x - shipyardSite.centerX, z - shipyardSite.centerZ) < 64f) {
            return "아노 조선소" to "대형 선박 건조관 · 경사 진수대(선대) · 건조 중인 범선 골조·비계 · 갠트리 크레인 · 의장 부두 · 조선공"
        }
        if (distance < 420f && abs(x - POTTERY_X) < POTTERY_HALF_W + 20f && abs(z - POTTERY_Z) < POTTERY_HALF_D + 20f) {
            return "아노 도예 공방" to "2층 도예·유약 공방관 · 물레 작업장 4기 · 쌍둥이 돔 벽돌 가마 · 점토 수비조 · 도자기 건조대·전시대 · 도공"
        }
        if (distance < 420f && abs(x - GLASSWORKS_X) < GLASSWORKS_HALF_W + 20f && abs(z - GLASSWORKS_Z) < GLASSWORKS_HALF_D + 20f) {
            return "아노 유리 제작소" to "채광창 붉은 벽돌 유리 본관 · 원뿔형 대형 유리 용해 가마 굴뚝 · 규사 원료고 · 블로잉·냉각 수조 · 판유리·스테인드글라스 진열관 · 유리 장인"
        }
        if (distance < 420f && abs(x - MUSHROOM_FARM_X) < MUSHROOM_FARM_HALF_W + 20f && abs(z - MUSHROOM_FARM_Z) < MUSHROOM_FARM_HALF_D + 20f) {
            return "아노 버섯 재배장" to "2층 균사 접종·건조 본관 · 그늘 버섯 재배사 2동 · 참나무 원목 표고 재배장 · 원목 침수 수조 · 햇볕 건조대 · 재배 농부"
        }
        if (distance < 420f && abs(x - SILKWORM_FARM_X) < SILKWORM_FARM_HALF_W + 20f && abs(z - SILKWORM_FARM_Z) < SILKWORM_FARM_HALF_D + 20f) {
            return "아노 누에 농가" to "2층 통풍 잠실 본관 · 뽕나무 밭 14그루 · 대나무 누에 채반 · 고치 삶기·제사 가마솥 · 실뽑기 작업장 · 누에 농부"
        }
        if (distance < 420f && abs(x - WEAVING_MILL_X) < WEAVING_MILL_HALF_W + 20f && abs(z - WEAVING_MILL_Z) < WEAVING_MILL_HALF_D + 20f) {
            return "아노 직조 공장" to "붉은 벽돌 채광창 방직공장 · 벽돌 굴뚝 · 동력 베틀 작업장 · 4색 염색 수조 · 형형색색 비단 건조대 · 직공"
        }
        if (distance < 420f && abs(x - GARMENT_WORKSHOP_X) < GARMENT_WORKSHOP_HALF_W + 20f && abs(z - GARMENT_WORKSHOP_Z) < GARMENT_WORKSHOP_HALF_D + 20f) {
            return "아노 의류 제작소" to "망사르 지붕 왕립 양장 본관 · 비단 재단실 · 마네킹 의복 쇼룸 · 의상 진열대 · 정원 분수 · 재단사와 재봉사"
        }
        if (distance < 420f && abs(x - VINEYARD_X) < VINEYARD_HALF_W + 20f && abs(z - VINEYARD_Z) < VINEYARD_HALF_D + 20f) {
            return "아노 포도 재배지" to "8열 햇볕 포도 덩굴 시렁 · 주렁주렁 익은 보랏빛 포도송이 · 2층 포도원 관리관·파고라 · 포도 수확 마차 · 포도원 농부"
        }
        if (distance < 420f && abs(x - WINERY_X) < WINERY_HALF_W + 20f && abs(z - WINERY_Z) < WINERY_HALF_D + 20f) {
            return "아노 양조장" to "2층 석조·반목조 와인 양조 본관 · 구리 종탑·굴뚝 · 대형 나사 포도 압착기 · 발효조 3기 · 오크통 숙성고 · 양조사"
        }
        if (distance < 520f && hypot(x - saltPanSite.centerX, z - saltPanSite.centerZ) < 62f) {
            return "아노 염전" to "해안가 바닷물 증발지·결정지 · 하얀 천일염 소금 산 · 해수 양수 풍차 · 소금 창고·잔교 · 염전 인부"
        }
        if (distance < 520f && hypot(x - sugarcaneSite.centerX, z - sugarcaneSite.centerZ) < 64f) {
            return "아노 사탕수수 재배지" to "해안가 사탕수수 밭 · 관개 수로 · 2층 제당소·압착 방아 · 당밀 가마솥 · 사탕수수 농부"
        }
        if (distance < 520f && hypot(x - sandQuarrySite.centerX, z - sandQuarrySite.centerZ) < 68f) {
            return "아노 모래 채굴장" to "메인 대륙 황금 해안 모래 채굴장 · 계단식 채사장 · 목조 선별·채사탑 · 쌍둥이 기중기 · 모래 광차 레일 · 모래 세척조 · 선적 잔교와 바지선"
        }
        if (distance < 540f) {
            for (fm in flowerMeadowSites) {
                if (hypot(x - fm.x, z - fm.z) < fm.radius + 24f) {
                    return fm.nameKo to fm.subtitleKo
                }
            }
        }
        if (distance < 620f) {
            for (mf in mudflatSites) {
                if (hypot(x - mf.x, z - mf.z) < max(mf.rx, mf.rz) + 28f) {
                    return mf.nameKo to mf.subtitleKo
                }
            }
        }
        if (distance < 780f) {
            for (cr in coralReefSites) {
                if (hypot(x - cr.x, z - cr.z) < cr.radius + 75f) {
                    return cr.nameKo to cr.subtitleKo
                }
            }
        }
        if (abs(x) < 160f && abs(z) < 150f && distance < 320f) {
            return "아노 1800 왕관 마을" to "아우렐리아 중앙 온대 평원"
        }
        if (distance < 680f) {
            when {
                hypot(x - FOREST_X, z - FOREST_Z) < FOREST_R + 24f ->
                    return "아우렐리아 깊은 숲" to "참나무·전나무 원시림 · 나무꾼 오두막"
                hypot(x - IRON_MINE_X, z - IRON_MINE_Z) < IRON_MINE_R + 24f ->
                    return "붉은 철광산" to "적철광 갱도 · 광차 레일 · 제련소"
                hypot(x - MEADOW_X, z - MEADOW_Z) < MEADOW_R + 24f ->
                    return "야생화 바람 초원" to "들꽃 언덕 · 목장 울타리 · 건초 목초지"
                emeraldLakeNormDist(x, z) < 1.38f ->
                    return "에메랄드 호수" to "민물 서식지 · 비단잉어·황금 붕어·무지개 송어·쏘가리"
                hypot(x - QUARRY_X, z - QUARRY_Z) < QUARRY_R + 26f ->
                    return "화강암 석산" to "계단식 화강암 절벽 · 채석장 기중기"
            }
            for (ez in allExpandedZones) {
                if (hypot(x - ez.x, z - ez.z) < ez.radius + 55f) {
                    return ez.nameKo to ez.subtitleKo
                }
            }
        }
        if (distance < 1800f) {
            for (lake in expandedLakes) {
                if (abs(x - lake.x) <= lake.maxBoundR && abs(z - lake.z) <= lake.maxBoundR && lake.normDist(x, z) < 1.36f) {
                    val sub = if (distance < 520f) "민물 서식지 · 비단잉어·무지개 송어·붕어·쏘가리" else lake.subtitleKo
                    return lake.nameKo to sub
                }
            }
            val rDesc = riverQueryTls.get()!!
            for (river in expandedRivers) {
                if (river.closestTo(x, z, rDesc) && rDesc[0] < river.effectiveHalfWidthAt(rDesc[1]) + 85f) {
                    val sub = if (distance < 520f) "민물 서식지 · 강 연어·무지개 송어·비단잉어·쏘가리" else river.subtitleKo
                    return river.nameKo to sub
                }
            }
        }
        val sample = sampleTerrain(x, z)
        val region = when {
            hypot(x - (-11600f), z - 600f) < 1500f -> "이그니스 화산섬"
            hypot(x - 11600f, z - 1200f) < 1850f -> "펠라기아 산호군도"
            z < -19000f && abs(x) < 7600f -> "북극 빙산군도"
            z > 19000f && abs(x) < 7800f -> "남극 빙하대륙"
            x in TIER8_MIN_X..TIER8_MAX_X && z in TIER8_MIN_Z..TIER8_MAX_Z -> "발레리아 대륙"
            x in TIER9_MIN_X..TIER9_MAX_X && z in TIER9_MIN_Z..TIER9_MAX_Z -> "실바니아 대륙"
            x in TIER10_MIN_X..TIER10_MAX_X && z in TIER10_MIN_Z..TIER10_MAX_Z -> "아발론 대륙"
            x in TIER11_MIN_X..TIER11_MAX_X && z in TIER11_MIN_Z..TIER11_MAX_Z -> "엘도리아 대륙"
            x < -7800f && z < -5600f -> "노르드하임 대륙"
            x > 7800f && z < -5600f -> "솔라리스 대륙"
            x < -7800f && z > 5600f -> "사하라니아 대륙"
            x > 7800f && z > 5600f -> "베르단티아 대륙"
            abs(x) < 6600f && abs(z) < 5400f -> "아우렐리아 대륙"
            else -> "대양 해역"
        }
        val biomeSub = if (distance < 920f && (sample.biome == WorldBiome.CORAL_REEF || sample.biome == WorldBiome.DEEP_OCEAN)) {
            if (sample.biome == WorldBiome.CORAL_REEF) {
                "바다 서식지 · 열대 산호어·블루탱·산호 상어·바다 가오리"
            } else {
                "바다 서식지 · 혹등고래·대왕고래·범고래·백상아리·참다랑어"
            }
        } else {
            sample.biome.labelKo
        }
        return region to biomeSub
    }
}
