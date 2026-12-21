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
        return hypot(lx / (rx * wob), lz / (rz * wob))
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
        // Layer natural secondary sinuous meanders perpendicular to the spline tangent
        var xLo = Float.POSITIVE_INFINITY
        var xHi = Float.NEGATIVE_INFINITY
        var zLo = Float.POSITIVE_INFINITY
        var zHi = Float.NEGATIVE_INFINITY
        for (i in 0..SEGMENTS) {
            val iPrev = (i - 1).coerceAtLeast(0)
            val iNext = (i + 1).coerceAtMost(SEGMENTS)
            val tx = rawX[iNext] - rawX[iPrev]
            val tz = rawZ[iNext] - rawZ[iPrev]
            val tLen = max(1e-3f, hypot(tx, tz))
            val nx = -tz / tLen
            val nz = tx / tLen
            val s = i.toFloat() / SEGMENTS
            val env = sin(s * PI.toFloat()).pow(0.60f)
            // Lively multi-scale meandering: tighter rocky bends on the mountain descent + broad lowland S-curves
            val alpineWiggle = cos(s * PI.toFloat() * (meanderFreq * 2.85f) + meanderPhase * 1.4f) *
                (26f * (1f - s * 0.55f)) * sin(s * PI.toFloat()).pow(0.35f)
            val wiggle = (
                sin(s * PI.toFloat() * meanderFreq + meanderPhase) * 0.70f +
                    cos(s * PI.toFloat() * (meanderFreq * 1.68f) - meanderPhase * 0.8f) * 0.30f
                ) * meanderAmp * env + alpineWiggle
            val x = rawX[i] + nx * wiggle
            val z = rawZ[i] + nz * wiggle
            ptsX[i] = x
            ptsZ[i] = z
            if (x < xLo) xLo = x
            if (x > xHi) xHi = x
            if (z < zLo) zLo = z
            if (z > zHi) zHi = z
        }
        val pad = baseHalfWidth * 3.1f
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
        val f = (t.coerceIn(0f, 1f)) * SEGMENTS
        val i = floor(f).toInt().coerceIn(0, SEGMENTS - 1)
        val frac = f - i
        return prof[i] + (prof[i + 1] - prof[i]) * frac
    }

    /** Smooth mountain spring emergence taper (0 -> 1 over the first 5% of course); stays open into ocean at t -> 1. */
    fun sourceFadeAt(t: Float): Float {
        val f0 = (t / 0.05f).coerceIn(0f, 1f)
        return f0 * f0 * (3f - 2f * f0)
    }

    /**
     * Natural mountain-to-sea width profile:
     * - Mountain headwater (t = 0.00..0.14): slender alpine brook (halfW ~ 5..30u)
     * - Valley transition  (t = 0.14..0.28): smooth opening into full grand river (halfW ~ 30..66u)
     * - Midland & lowland  (t = 0.28..0.72): full majestic winding river (halfW ~ 66..77u)
     * - Coastal estuary    (t = 0.72..1.00): sweeping sea mouth into the ocean (halfW ~ 77..120u)
     */
    fun effectiveHalfWidthAt(t: Float): Float {
        val tc = t.coerceIn(0f, 1f)
        val u = (tc / 0.28f).coerceIn(0f, 1f)
        val mountainOpen = u * u * (3f - 2f * u)
        val lowlandGrow = 0.90f + 0.18f * ((tc - 0.24f) / 0.52f).coerceIn(0f, 1f)
        val baseW = 5.0f + (baseHalfWidth * lowlandGrow - 5.0f) * mountainOpen
        val estuary = ((tc - 0.72f) / 0.28f).coerceIn(0f, 1f)
        val estFlare = 1f + estuary * estuary * 0.54f
        val rawW = baseW * estFlare
        val organicW = (
            sin(tc * 34f + meanderPhase) * 0.07f +
                cos(tc * 61f - meanderPhase * 1.3f) * 0.035f
            ) * rawW * sourceFadeAt(tc)
        return (rawW + organicW).coerceAtLeast(4.5f)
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
    const val WORLD_WIDTH = 28800f
    const val WORLD_DEPTH = 25200f
    const val HALF_W = WORLD_WIDTH * 0.5f   // 14400f
    const val HALF_D = WORLD_DEPTH * 0.5f   // 12600f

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

    // Anno 1800 Old World Town Hall ("아노 시청") — sited immediately outside the locked village's
    // north border across the North Avenue from the Imperial Palace (strictly outside z = -62).
    const val TOWN_HALL_X = 38f
    const val TOWN_HALL_Z = -82f
    const val TOWN_HALL_HALF_W = 14.5f
    const val TOWN_HALL_HALF_D = 12.5f

    // Anno 1800 Old World Pig Farm ("아노 돼지 농장") — sited immediately outside the locked village's
    // south-west farm edge beside the grain & potato farms (strictly outside z = +62).
    const val PIG_FARM_X = -32f
    const val PIG_FARM_Z = 82f
    const val PIG_FARM_HALF_W = 18.5f
    const val PIG_FARM_HALF_D = 15.5f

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
        // Anno 1800 Cattle Ranch footprint (strictly outside locked x = +72 village edge)
        if (x in (CATTLE_RANCH_X - CATTLE_RANCH_HALF_W)..(CATTLE_RANCH_X + CATTLE_RANCH_HALF_W) &&
            z in (CATTLE_RANCH_Z - CATTLE_RANCH_HALF_D)..(CATTLE_RANCH_Z + CATTLE_RANCH_HALF_D)
        ) return true
        // Anno 1800 Town Hall civic plaza footprint (strictly outside locked z = -62 village edge)
        if (x in (TOWN_HALL_X - TOWN_HALL_HALF_W)..(TOWN_HALL_X + TOWN_HALL_HALF_W) &&
            z in (TOWN_HALL_Z - TOWN_HALL_HALF_D)..(TOWN_HALL_Z + TOWN_HALL_HALF_D)
        ) return true
        // Anno 1800 Pig Farm compound footprint (strictly outside locked z = +62 village edge)
        if (x in (PIG_FARM_X - PIG_FARM_HALF_W)..(PIG_FARM_X + PIG_FARM_HALF_W) &&
            z in (PIG_FARM_Z - PIG_FARM_HALF_D)..(PIG_FARM_Z + PIG_FARM_HALF_D)
        ) return true
        // Expanded Aurelia Mainland Terrain Zones (keep random macro trees clear of structural yards & dense forest cores)
        for (ez in expandedAureliaZones) {
            val clearR = when (ez.kind) {
                ExpandedZoneKind.FOREST -> ez.radius * 0.92f
                ExpandedZoneKind.IRON_MINE -> 72f
                ExpandedZoneKind.GRANITE_QUARRY -> 76f
            }
            if (hypot(x - ez.x, z - ez.z) < clearR) return true
        }
        // Keep random trees clear of the 4 Grand Winding Cardinal Rivers
        val rOut = FloatArray(2)
        for (river in expandedRivers) {
            if (river.closestTo(x, z, rOut)) {
                val effW = river.effectiveHalfWidthAt(rOut[1])
                if (rOut[0] < effW + 26f) return true
            }
        }
        // Keep random trees clear of the 6 Scenic Expanded Aurelia Lakes
        for (lake in expandedLakes) {
            if (abs(x - lake.x) > lake.maxBoundR || abs(z - lake.z) > lake.maxBoundR) continue
            if (lake.normDist(x, z) < 1.14f) return true
        }
        return false
    }

    /**
     * Returns the water surface elevation if (x, z) lies inside any of the 4 Grand Cardinal Rivers
     * or 6 Scenic Expanded Aurelia Lakes (for underwater shadow culling), or null if on dry land.
     */
    fun expandedWaterSurfaceYOrNull(x: Float, z: Float): Float? {
        if (abs(x) < 620f && abs(z) < 580f) return null
        if (abs(x) > 6600f || abs(z) > 5400f) return null
        for (lake in expandedLakes) {
            if (abs(x - lake.x) > lake.maxBoundR || abs(z - lake.z) > lake.maxBoundR) continue
            if (lake.normDist(x, z) < 1.12f) return lake.waterY
        }
        val rOut = FloatArray(2)
        for (river in expandedRivers) {
            if (river.closestTo(x, z, rOut)) {
                val effW = river.effectiveHalfWidthAt(rOut[1])
                if (rOut[0] < effW + 18f) return river.waterYAtT(rOut[1])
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
            val h = sampleExpandedAureliaBaseElevation(rx, rz)
            if (h < minRim) minRim = h
            sumRim += h
        }
        val avgRim = sumRim / samples
        return max(3.5f, lerp(minRim - 0.8f, avgRim - 2.2f, 0.25f))
    }

    internal fun calibrateExpandedRiverWaterY(river: ExpandedRiverSpec): FloatArray {
        val n = ExpandedRiverSpec.SEGMENTS
        val raw = FloatArray(n + 1)
        for (i in 0..n) {
            val t = i.toFloat() / n
            val cx = river.ptsX[i]; val cz = river.ptsZ[i]
            val mask = continentMask(cx, cz)
            if (mask <= 0.02f) {
                raw[i] = 0f
                continue
            }
            val ang = river.tangentAngleAt(t)
            val nx = -sin(ang); val nz = cos(ang)
            val bankOff = max(8f, river.effectiveHalfWidthAt(t) * 1.12f)
            val hC = sampleExpandedAureliaBaseElevation(cx, cz)
            val hL = sampleExpandedAureliaBaseElevation(cx - nx * bankOff, cz - nz * bankOff)
            val hR = sampleExpandedAureliaBaseElevation(cx + nx * bankOff, cz + nz * bankOff)
            val cutDown = lerp(0.55f, 1.15f, smoothstep(0.05f, 0.35f, t))
            val baseWy = max(0f, min(hC, min(hL, hR)) - cutDown)
            // Smoothly converge to exact ocean level y = 0.0f as the river nears the coastline!
            val coastFade = smoothstep(0.02f, 0.22f, mask)
            raw[i] = baseWy * coastFade
        }
        // Adaptive smoothing: crisp mountain slope tracking near headwaters -> silky lowland flow
        val smooth = FloatArray(n + 1)
        for (i in 0..n) {
            val rad = if (i < 24) 2 else if (i < 42) 3 else 5
            var acc = 0f; var w = 0f
            for (k in -rad..rad) {
                val j = (i + k).coerceIn(0, n)
                val wt = (rad + 1 - abs(k)).toFloat()
                acc += raw[j] * wt; w += wt
            }
            val cx = river.ptsX[i]; val cz = river.ptsZ[i]
            val coastFade = smoothstep(0.01f, 0.16f, continentMask(cx, cz))
            smooth[i] = (acc / w) * coastFade
        }
        return smooth
    }

    // =========================================================================
    // 4 GRAND WINDING CARDINAL RIVERS FLOWING FROM THE CENTRAL MOUNTAIN TO THE SEA
    // (North, East, South, West — 1 each, deeply meandering S-curves via Catmull-Rom splines!)
    // Strictly avoids the locked ±620 inner valley, all 5 inner towns, and all 36 curated anchors!
    // =========================================================================
    val expandedRivers: List<ExpandedRiverSpec> = listOf(
        // 1. NORTH RIVER: Springs from Central Alpine Mountain North slope -> winds North to Northern Ocean
        ExpandedRiverSpec(
            id = "river_north_sea",
            nameKo = "북부 대하천",
            subtitleKo = "중앙 산맥 발원 · 구불구불 북부 대양으로 흐르는 강 · 석조 아치교 · 물레방아",
            waypoints = arrayOf(
                floatArrayOf(60f, -860f),
                floatArrayOf(420f, -1180f),
                floatArrayOf(480f, -1620f),
                floatArrayOf(-140f, -1960f),
                floatArrayOf(-1080f, -2140f),
                floatArrayOf(-1180f, -2760f),
                floatArrayOf(-260f, -3120f),
                floatArrayOf(560f, -3420f),
                floatArrayOf(80f, -3960f),
                floatArrayOf(-420f, -4480f),
                floatArrayOf(-220f, -5050f)
            ),
            meanderAmp = 85f,
            meanderFreq = 5.5f,
            meanderPhase = 0.6f,
            baseHalfWidth = 72f,
            bridgeTs = floatArrayOf(0.32f, 0.64f),
            millTs = floatArrayOf(0.22f, 0.52f),
            accentHex = 0xFF3E9FD4,
            rngSeed = 82101,
            baseSeed = 45101
        ),
        // 2. EAST RIVER: Springs from Central Alpine Mountain NE slope -> winds East to Eastern Ocean
        ExpandedRiverSpec(
            id = "river_east_sea",
            nameKo = "동부 대하천",
            subtitleKo = "중앙 산맥 발원 · 구불구불 동부 대양으로 흐르는 강 · 석조 아치교 · 물레방아",
            waypoints = arrayOf(
                floatArrayOf(760f, -1080f),
                floatArrayOf(920f, -1420f),
                floatArrayOf(1840f, -1240f),
                floatArrayOf(2080f, -440f),
                floatArrayOf(2840f, -260f),
                floatArrayOf(3340f, 380f),
                floatArrayOf(4160f, 640f),
                floatArrayOf(4860f, 120f),
                floatArrayOf(5340f, -420f),
                floatArrayOf(5880f, -40f),
                floatArrayOf(6550f, -220f)
            ),
            meanderAmp = 95f,
            meanderFreq = 6.0f,
            meanderPhase = 1.4f,
            baseHalfWidth = 74f,
            bridgeTs = floatArrayOf(0.32f, 0.66f),
            millTs = floatArrayOf(0.22f, 0.52f),
            accentHex = 0xFF3C9CD2,
            rngSeed = 82147,
            baseSeed = 45301
        ),
        // 3. SOUTH RIVER: Springs from Central Alpine Mountain SE slope -> winds South around heartland to Southern Ocean
        ExpandedRiverSpec(
            id = "river_south_sea",
            nameKo = "남부 대하천",
            subtitleKo = "중앙 산맥 발원 · 구불구불 남부 대양으로 흐르는 강 · 석조 아치교 · 물레방아",
            waypoints = arrayOf(
                floatArrayOf(960f, -640f),
                floatArrayOf(1080f, -180f),
                floatArrayOf(1220f, 360f),
                floatArrayOf(820f, 940f),
                floatArrayOf(160f, 920f),
                floatArrayOf(-680f, 1280f),
                floatArrayOf(-620f, 1980f),
                floatArrayOf(-440f, 2680f),
                floatArrayOf(220f, 3280f),
                floatArrayOf(-240f, 3980f),
                floatArrayOf(180f, 4520f),
                floatArrayOf(-80f, 5100f)
            ),
            meanderAmp = 82f,
            meanderFreq = 6.2f,
            meanderPhase = -0.8f,
            baseHalfWidth = 72f,
            bridgeTs = floatArrayOf(0.38f, 0.68f),
            millTs = floatArrayOf(0.26f, 0.56f),
            accentHex = 0xFF389BD0,
            rngSeed = 82193,
            baseSeed = 45501
        ),
        // 4. WEST RIVER: Springs from Central Alpine Mountain West slope -> winds West to Western Ocean
        ExpandedRiverSpec(
            id = "river_west_sea",
            nameKo = "서부 대하천",
            subtitleKo = "중앙 산맥 발원 · 구불구불 서부 대양으로 흐르는 강 · 석조 아치교 · 물레방아",
            waypoints = arrayOf(
                floatArrayOf(-780f, -880f),
                floatArrayOf(-1040f, -660f),
                floatArrayOf(-1540f, -720f),
                floatArrayOf(-1920f, -1260f),
                floatArrayOf(-2580f, -1280f),
                floatArrayOf(-2980f, -460f),
                floatArrayOf(-3480f, 180f),
                floatArrayOf(-3720f, -680f),
                floatArrayOf(-4760f, -720f),
                floatArrayOf(-5380f, -180f),
                floatArrayOf(-6550f, -420f)
            ),
            meanderAmp = 92f,
            meanderFreq = 6.0f,
            meanderPhase = 2.2f,
            baseHalfWidth = 74f,
            bridgeTs = floatArrayOf(0.32f, 0.66f),
            millTs = floatArrayOf(0.22f, 0.52f),
            accentHex = 0xFF3A9AD0,
            rngSeed = 82241,
            baseSeed = 45701
        )
    )

    // =========================================================================
    // 6 SCENIC EMERALD LAKES ACROSS THE EXPANDED AURELIA MAIN CONTINENT
    // Balanced across NW, NE, East, SE, SW & West — organically contoured coves,
    // strictly clear of the locked ±620 inner valley, all 4 rivers & all 36 anchors!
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
                ExpandedZoneSpec("forest_nw_inner", "북서 내곽 참나무 숲", "울창한 참나무·전나무 원시림 · 나무꾼 오두막", ExpandedZoneKind.FOREST, -1180f, -1080f, 185f, 0f, 0xFF428848, 41011, 14101),
                ExpandedZoneSpec("forest_ne_inner", "북동 계곡 수림", "북동 구릉 활엽·침엽 원시림 · 통나무 야적장", ExpandedZoneKind.FOREST, 1260f, -960f, 185f, 0f, 0xFF468C4B, 41023, 14401),
                ExpandedZoneSpec("forest_se_inner", "남동 언덕 삼림", "남동 평원 고목 수림 · 숲 오두막", ExpandedZoneKind.FOREST, 1380f, 980f, 185f, 0f, 0xFF448A49, 41039, 14701),
                ExpandedZoneSpec("forest_sw_inner", "남서 내곽 전나무 숲", "남서 완구릉 전나무·참나무 숲 · 숲길", ExpandedZoneKind.FOREST, -1260f, 1080f, 185f, 0f, 0xFF3E8446, 41051, 15001),
                ExpandedZoneSpec("forest_north", "북부 산록 대삼림", "북부 산맥 자락 거대 침엽·활엽 수림", ExpandedZoneKind.FOREST, -620f, -2380f, 205f, 0f, 0xFF387B41, 41081, 15301),
                ExpandedZoneSpec("forest_west", "서부 고대 삼림", "서부 평원 대원시림 · 나무꾼 오두막", ExpandedZoneKind.FOREST, -2350f, -680f, 210f, 0f, 0xFF3E8446, 41101, 15601),
                ExpandedZoneSpec("forest_sw", "남서부 전나무 숲", "울창한 남서부 원시림 · 통나무 야적장", ExpandedZoneKind.FOREST, -2180f, 1680f, 205f, 0f, 0xFF3A7E44, 41203, 15901),
                ExpandedZoneSpec("forest_ne", "북동부 왕실 수림", "북동 고원 참나무 대수림 · 산림 오두막", ExpandedZoneKind.FOREST, 2280f, -1880f, 210f, 0f, 0xFF478E4C, 41309, 16201),
                ExpandedZoneSpec("forest_se", "남동부 에메랄드 숲", "남동 구릉 울창한 대삼림 · 숲길", ExpandedZoneKind.FOREST, 2480f, 1580f, 205f, 0f, 0xFF438A4A, 41413, 16501),
                ExpandedZoneSpec("forest_south", "남부 대원시림", "남부 대평원 거대 원시림 · 고목 숲", ExpandedZoneKind.FOREST, 140f, 2580f, 215f, 0f, 0xFF36783F, 41519, 16801),
                ExpandedZoneSpec("forest_far_west", "서부 해안 대수림", "서부 해안 구릉 거대 원시림 · 목재 야적장", ExpandedZoneKind.FOREST, -4280f, -80f, 210f, 0f, 0xFF3C8245, 41611, 17101),
                ExpandedZoneSpec("forest_far_east", "동부 변경 대삼림", "동부 외곽 구릉 참나무·전나무 대삼림", ExpandedZoneKind.FOREST, 4180f, -180f, 210f, 0f, 0xFF458C4B, 41717, 17401),

                // 12 Curated Stepped Iron Mine Anchors
                ExpandedZoneSpec("iron_mine_north_inner", "북부 내곽 철광산", "북부 구릉 적철광 노천갱 · 광차 레일 · 제련소", ExpandedZoneKind.IRON_MINE, -40f, -1380f, 114f, -1.45f, 0xFFB85D3B, 52009, 20101),
                ExpandedZoneSpec("iron_mine_south_inner", "남부 내곽 철광산", "남부 능선 적철광 갱도 · 협궤 선로 · 용광로", ExpandedZoneKind.IRON_MINE, -80f, 1340f, 114f, 1.68f, 0xFFBC603D, 52027, 20401),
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
                    // 3. Keep clear of far-north alpine snow peaks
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
                            if (rTmp[0] < effW + 255f) {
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

    // Key navigable destinations for the World Atlas HUD
    val landmarks: List<WorldLandmarkPoint> = listOf(
        WorldLandmarkPoint("village", "아노 마을", "중앙 왕관 대륙 · 온대 평원", 2.5f, 8.5f, 102f, 0xFFE5C17B),
        WorldLandmarkPoint("town_hall", "아노 시청", "붉은 벽돌 · 슬레이트 지붕 · 청동 시계 종탑 · 시민 광장", TOWN_HALL_X, TOWN_HALL_Z + 1f, 44f, 0xFFB85B46),
        WorldLandmarkPoint("cattle_ranch", "아노 소 목장", "얼룩 젖소 · 황소 목초지 · 외양간 · 풍차 급수대", CATTLE_RANCH_X, CATTLE_RANCH_Z, 56f, 0xFF9C7648),
        WorldLandmarkPoint("pig_farm", "아노 돼지 농장", "진흙 목장 · 초정밀 분홍·얼룩 돼지 · 진흙 웅덩이 · 테라코타 돈사", PIG_FARM_X, PIG_FARM_Z, 52f, 0xFFD98B84),
        WorldLandmarkPoint("forest", "깊은 숲", "참나무·전나무 원시림 · 나무꾼 오두막", FOREST_X, FOREST_Z, 128f, 0xFF4B8E4B),
        WorldLandmarkPoint("iron_mine", "철광산", "적철광 갱도 · 광차 레일 · 제련소", IRON_MINE_X, IRON_MINE_Z, 126f, 0xFFB85D3B),
        WorldLandmarkPoint("meadow", "야생화 초원", "바람에 흔들리는 들꽃 언덕 · 목장 울타리", MEADOW_X, MEADOW_Z, 124f, 0xFF8CC850),
        WorldLandmarkPoint("lake", "에메랄드 호수", "잔잔한 수정 호수 · 나무 부두 · 나룻배", LAKE_X - 18f, LAKE_Z + 12f, 138f, 0xFF2FB8B2),
        WorldLandmarkPoint("river", "아우렐리아 강", "굽이치는 계곡 강 · 삼중 석조 아치교 · 물레방아", RIVER_BRIDGE_X - 10f, valleyRiverCenterZ(RIVER_BRIDGE_X), 124f, 0xFF3E9FD4),
        WorldLandmarkPoint("stone_quarry", "화강암 석산", "계단식 화강암 절벽 · 채석장 기중기", QUARRY_X - 12f, QUARRY_Z + 8f, 140f, 0xFFB2B8BE),
        // Navigable Expanded Main Continent (Aurelia 10x+ — 4 Cardinal Winding Rivers + 6 Scenic Lakes + 75 Quarries/Mines/Forests)
        WorldLandmarkPoint("aurelia", "아우렐리아 대륙", "10배+ 확장 메인 대륙 · 4대 강 · 6대 호수 · 석산·철광·숲 75", 0f, 0f, 8800f, 0xFF88B866),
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
        WorldLandmarkPoint("quarry_west_inner", "서부 내곽 석산", "서부 구릉 계단식 화강암 절벽 · 채석 기중기", -1820f, 520f, 175f, 0xFFB2B8BE),
        WorldLandmarkPoint("quarry_north", "북부 화강암 석산", "북부 고산 계단식 화강암 절벽 · 기중기", 280f, -2420f, 180f, 0xFFB2B8BE),
        WorldLandmarkPoint("quarry_west", "서부 절벽 석산", "서부 외곽 암벽 화강암 산괴 · 석공 작업장", -4180f, -1280f, 180f, 0xFFA6AEB6),
        WorldLandmarkPoint("quarry_ne", "북동부 석산", "북동 고원 화강암 절벽 · 채석장", 3680f, -2080f, 180f, 0xFFAAB2B9),
        WorldLandmarkPoint("quarry_sw", "남서부 석산", "남서 구릉 계단식 화강암 석산", -1320f, 2320f, 180f, 0xFFB6BCC2),
        WorldLandmarkPoint("iron_mine_north_inner", "북부 내곽 철광산", "북부 구릉 적철광 노천갱 · 광차 레일", -40f, -1380f, 170f, 0xFFB85D3B),
        WorldLandmarkPoint("iron_mine_nw", "북서부 철광산", "북서 적철광 노천갱 · 광차 레일 · 제련소", -1850f, -2150f, 175f, 0xFFB85D3B),
        WorldLandmarkPoint("iron_mine_west", "서부 고원 철광산", "서부 외곽 능선 철광 갱도 · 용광로", -3920f, 1080f, 175f, 0xFFC06440),
        WorldLandmarkPoint("iron_mine_east", "동부 능선 철광산", "동부 외곽 적철광 절벽 · 협궤 철도", 3480f, -720f, 175f, 0xFFB45836),
        WorldLandmarkPoint("iron_mine_se", "남동부 철광산", "남동 계곡 적철광산 · 주조소", 1420f, 2320f, 175f, 0xFFBC603D),
        WorldLandmarkPoint("forest_nw_inner", "북서 내곽 숲", "울창한 참나무·전나무 원시림 · 나무꾼 오두막", -1180f, -1080f, 210f, 0xFF428848),
        WorldLandmarkPoint("forest_west", "서부 고대 삼림", "참나무·전나무 대원시림 · 나무꾼 오두막", -2350f, -680f, 220f, 0xFF3E8446),
        WorldLandmarkPoint("forest_ne", "북동부 왕실 수림", "북동 고원 울창한 참나무 수림", 2280f, -1880f, 220f, 0xFF478E4C),
        WorldLandmarkPoint("forest_south", "남부 대원시림", "남부 평원 거대 원시림 · 고목 숲", 140f, 2580f, 230f, 0xFF36783F),
        WorldLandmarkPoint("world_all", "전체 대륙", "10배+ 확장 메인 대륙 · 5대륙 세계 조망", 0f, 0f, 24800f, 0xFF7CB8D9),
        WorldLandmarkPoint("nordheim", "노르드하임", "피오르드 · 타이가 · 툰드라 · 빙하", -9600f, -7600f, 5400f, 0xFFB8DCE8),
        WorldLandmarkPoint("solaris", "솔라리스", "붉은 협곡 · 메사 · 고원 · 지구대 호수", 9600f, -7000f, 5400f, 0xFFD98B5A),
        WorldLandmarkPoint("saharania", "사하라니아", "대사막 사구 · 오아시스 · 사바나", -9600f, 7000f, 5400f, 0xFFE5C06E),
        WorldLandmarkPoint("verdantia", "베르단티아", "열대우림 · 맹그로브 습지 · 호수", 9500f, 6800f, 5400f, 0xFF4CA86B),
        WorldLandmarkPoint("ignis", "이그니스 화산섬", "활화산 · 용암 칼데라 · 현무암 절벽", -7650f, 720f, 2200f, 0xFFEF6C3B),
        WorldLandmarkPoint("pelagia", "펠라기아 산호군도", "산호 환초 · 에메랄드 라군 · 백사장", 7850f, 1380f, 2200f, 0xFF39C4BD),
        WorldLandmarkPoint("polar_north", "북극 빙산군도", "만년빙 빙붕 · 표류 빙산", 1100f, -10400f, 3400f, 0xFFD6F1FA),
        WorldLandmarkPoint("polar_south", "남극 빙하대륙", "남극 만년빙 · 빙하 설봉", -600f, 10600f, 3600f, 0xFFC5E5F5)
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

    // Locked Inner Aurelia Heartland Blobs (NEVER altered inside r <= 720!)
    private val innerAureliaBlobs = arrayOf(
        LandBlob(0f, 0f, 1620f, 1280f, 1.08f, 0.12f),
        LandBlob(-920f, -540f, 1020f, 780f, 0.92f, -0.22f),
        LandBlob(1060f, 360f, 960f, 760f, 0.88f, 0.25f),
        LandBlob(520f, -860f, 920f, 620f, 0.96f, -0.15f)
    )

    // 10x+ Expanded Aurelia Outer Supercontinent Lobes (blended smoothly ONLY outside r > 720!)
    // Total Aurelia land span ~12,600 x 9,800 (~100M+ sq units -> >11.5x original Aurelia area!)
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

    // Outer 4 Continents + Medium & Small Islands framing the 10x+ Expanded Aurelia across wide ocean straits
    private val outerWorldBlobs = arrayOf(
        // 2. Northwest Glacial Continent — Nordheim (Fjords, Taiga, Tundra, Glaciers, Alpine Peaks)
        LandBlob(-9800f, -7800f, 2850f, 2150f, 1.12f, -0.18f),
        LandBlob(-11600f, -6400f, 1650f, 1420f, 0.92f, 0.30f),
        LandBlob(-7600f, -9200f, 1850f, 1360f, 0.98f, -0.25f),

        // 3. Northeast Canyon & Plateau Continent — Solaris (Grand Canyons, Red Mesas, High Plateaus, Rift Lake)
        LandBlob(9800f, -7200f, 2950f, 2200f, 1.12f, 0.14f),
        LandBlob(11800f, -5800f, 1680f, 1380f, 0.94f, -0.28f),
        LandBlob(7800f, -9000f, 1800f, 1340f, 0.92f, 0.20f),

        // 4. Southwest Desert & Savanna Continent — Saharania (Erg Dunes, Oasis, Savanna, River Delta)
        LandBlob(-9800f, 7200f, 3000f, 2200f, 1.12f, 0.16f),
        LandBlob(-11800f, 5800f, 1680f, 1360f, 0.90f, -0.22f),
        LandBlob(-7600f, 9000f, 1860f, 1340f, 0.92f, 0.24f),

        // 5. Southeast Rainforest & Wetland Continent — Verdantia (Jungle, Marshes, Mangroves, Lakes, Reefs)
        LandBlob(9600f, 7000f, 2950f, 2200f, 1.10f, -0.16f),
        LandBlob(11600f, 5600f, 1650f, 1360f, 0.90f, 0.25f),
        LandBlob(7600f, 8800f, 1800f, 1340f, 0.92f, -0.22f),

        // 6. Medium & Small Islands / Archipelagos balancing all sea lanes:
        // Ignis Volcanic Caldera Island (West-Center Sea)
        LandBlob(-7650f, 720f, 820f, 720f, 1.06f, 0.20f),
        // Pelagia Coral Atoll Archipelago (East-Center Sea — 3 ring/cay islets)
        LandBlob(7850f, 1380f, 720f, 660f, 0.78f, -0.15f),
        LandBlob(8520f, 740f, 420f, 360f, 0.72f, 0.35f),
        LandBlob(7320f, 2120f, 380f, 340f, 0.70f, -0.30f),
        // Northern Polar Iceberg Archipelago
        LandBlob(1100f, -10400f, 2100f, 1100f, 1.02f, 0.08f),
        LandBlob(-1800f, -10800f, 1050f, 740f, 0.86f, -0.20f),
        // Austral Southern Polar Ice Continent / Shelf
        LandBlob(-600f, 10600f, 2650f, 1180f, 1.08f, -0.06f),
        LandBlob(2600f, 10850f, 1180f, 760f, 0.88f, 0.14f),
        // Western Fjord Isles
        LandBlob(-12600f, -800f, 920f, 1180f, 0.96f, 0.12f),
        LandBlob(-11800f, 950f, 560f, 520f, 0.80f, -0.25f),
        // Eastern Twin Volcanic & Jungle Isles
        LandBlob(12500f, -700f, 920f, 1020f, 0.96f, -0.18f),
        LandBlob(11900f, 1050f, 580f, 520f, 0.84f, 0.22f),
        // Southern Savanna & Wetland Stepping-Stone Island
        LandBlob(-3600f, 8600f, 940f, 760f, 0.88f, 0.18f)
    )

    // Floating polar icebergs (positions + scales for 3D sculpted sea ice)
    val polarIcebergs: Array<FloatArray> by lazy {
        val rng = FastRng(88421)
        val list = ArrayList<FloatArray>(56)
        for (i in 0 until 56) {
            val north = i < 28
            val x = (rng.nextFloat() - 0.5f) * 24400f
            val z = if (north) -8600f - rng.nextFloat() * 3400f else 8800f + rng.nextFloat() * 3200f
            val baseMask = continentMask(x, z)
            if (baseMask < -0.04f) {
                val radius = 75f + rng.nextFloat() * 145f
                val height = 28f + rng.nextFloat() * 68f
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

        val distVill = hypot(x, z)
        // 1. Exact locked inner Aurelia field (100% preserved inside r <= 720!)
        var field = if (distVill < 3400f) evalBlobField(wx, wz, innerAureliaBlobs) else 0f

        // 2. Smoothly blend in the 10x+ expanded Aurelia supercontinent strictly outside r > 720!
        if (distVill > 720f && abs(x) < 9200f && abs(z) < 7600f) {
            val expandW = smoothstep(720f, 1450f, distVill)
            val expField = evalBlobField(wx, wz, expandedAureliaBlobs) * expandW
            field = max(field, expField)
        }

        // 3. Outer 4 continents & oceanic archipelagos (strictly outside Aurelia sea lanes)
        if (distVill > 4600f) {
            val outerField = evalBlobField(wx, wz, outerWorldBlobs)
            field = max(field, outerField) + min(field, outerField) * 0.24f
        }

        // Fine jagged coastline detail + Nordic fjord incisions in NW continent
        val coastDetail = (fbm(x * 0.0018f + 3.1f, z * 0.0018f + 7.4f, 3) - 0.5f) * 0.26f
        var mask = field + coastDetail - 0.44f

        // Carve dramatic fjords into Nordheim (NW) & Western Fjord Isles
        if (x < -6400f && z < -4600f) {
            val fjordWave = abs(sin((x * 0.0042f + z * 0.0028f) + fbm(x * 0.002f, z * 0.002f, 2) * 3.5f))
            if (mask in -0.05f..0.28f && fjordWave < 0.24f) {
                mask -= (0.24f - fjordWave) * 0.72f
            }
        }

        // Carve Pelagia coral atoll central emerald lagoon!
        val dAtoll = hypot(x - 7850f, z - 1380f)
        if (dAtoll < 340f) {
            mask -= (1f - dAtoll / 340f) * 0.58f
        }

        // Keep outer world rim gently ocean-bounded
        val edgeX = smoothstep(HALF_W - 1100f, HALF_W - 120f, abs(x))
        val edgeZ = smoothstep(HALF_D - 1000f, HALF_D - 120f, abs(z))
        mask -= max(edgeX, edgeZ) * 0.95f

        // Guarantee solid green heartland around the untouched Anno 1800 village!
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
     * Evaluates the untouched natural expanded Aurelia elevation before any local expanded lake/river
     * carving (includes outer northern alpine belt; never reads expandedLakes/expandedRivers).
     */
    private fun sampleExpandedAureliaBaseElevation(x: Float, z: Float): Float {
        val mask = continentMask(x, z)
        if (mask <= 0f) return -(mask * -195f).coerceIn(1.5f, 160f)
        val nMacro = fbm(x * 0.00075f + 2.3f, z * 0.00075f - 6.1f, 4)
        val nDetail = fbm(x * 0.0032f - 5.4f, z * 0.0032f + 9.2f, 3)
        val ridge = ridgedFbm(x * 0.0011f + 4.2f, z * 0.0011f - 3.3f, 4)
        val inland = smoothstep(0.0f, 0.42f, mask)
        var elev = mask * 76f + inland * nMacro * 55f + inland * (nDetail - 0.5f) * 18f
        val alpineInner = exp(-((z - (-740f)) * (z - (-740f))) / (420f * 420f)) *
            smoothstep(-1350f, -350f, x) * (1f - smoothstep(550f, 1550f, x))
        val alpineOuter = exp(-((z - (-3450f)) * (z - (-3450f))) / (520f * 520f)) *
            smoothstep(-3400f, -1800f, x) * (1f - smoothstep(1800f, 3400f, x))
        elev += inland * max(alpineInner, alpineOuter * 0.92f) * (0.45f + 0.85f * ridge) * 360f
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
        val dIgnis = hypot(x - (-7650f), z - 720f)
        val dEastVolc = hypot(x - 12500f, z - (-700f))

        // B. Solaris Grand Canyon & Red Rock Mesas (NE continent)
        val inSolaris = smoothstep(5800f, 7600f, x) * smoothstep(-4200f, -5600f, z)
        // C. Saharania Erg Desert & Oasis (SW continent)
        val inSaharania = smoothstep(-5800f, -7600f, x) * smoothstep(4200f, 5600f, z)
        val dOasis1 = hypot(x - (-9850f), z - 6850f)
        val dOasis2 = hypot(x - (-8450f), z - 7950f)
        // D. Verdantia Rainforest & Wetlands (SE continent)
        val inVerdantia = smoothstep(5600f, 7400f, x) * smoothstep(4000f, 5400f, z)
        // E. Nordheim Arctic/Fjord Continent (NW) & Polar Caps
        val inNordheim = smoothstep(-5800f, -7600f, x) * smoothstep(-4400f, -5800f, z)
        val polarNorth = smoothstep(-8400f, -10400f, z)
        val polarSouth = smoothstep(8800f, 10600f, z)
        val polarFactor = max(polarNorth, polarSouth)

        // F. Winding Major Rivers & Inland Lakes (Outer Continents; Aurelia uses the 4 Cardinal Winding Rivers below)
        val dAureliaRiver = 9999f
        // Verdantia Jungle River (Amazon-like winding river + delta)
        val verdRiverZ = 6850f + sin((x - 7400f) * 0.0020f) * 520f
        val dVerdRiver = if (x in 6800f..11900f) abs(z - verdRiverZ) else 9999f
        // Saharania Nile-like Savanna River
        val saharaRiverX = -8200f + sin(z * 0.0020f) * 360f
        val dSaharaRiver = if (z in 5200f..9800f) abs(x - saharaRiverX) else 9999f
        // Solaris Rift Lake
        val dRiftLake = hypot((x - 10200f) * 0.72f, (z - (-7450f)) * 1.25f)
        // Verdantia Inland Lake
        val dJungleLake = hypot((x - 10050f) * 0.85f, (z - 6650f) * 1.1f)

        // ---------------- UNDERWATER / OCEAN ----------------
        if (mask <= 0f) {
            val depth = (-mask * 195f).coerceIn(1.5f, 160f)
            val isTropical = (z > -800f && z < 8400f && x > 5600f) || (hypot(x - 7850f, z - 1380f) < 1450f)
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

        // Mountain belts (Alpine ridges across Aurelia North & Far-North, Nordheim, Solaris East, Austral Ice)
        val alpineBeltAureliaInner = exp(-((z - (-740f)) * (z - (-740f))) / (420f * 420f)) * smoothstep(-1350f, -350f, x) * (1f - smoothstep(550f, 1550f, x))
        val alpineBeltAureliaOuter = exp(-((z - (-3450f)) * (z - (-3450f))) / (520f * 520f)) * smoothstep(-3400f, -1800f, x) * (1f - smoothstep(1800f, 3400f, x))
        val alpineBeltAurelia = max(alpineBeltAureliaInner, alpineBeltAureliaOuter * 0.92f)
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
            val canyonCurve = -6900f + sin((x - 7600f) * 0.0020f) * 480f
            val dCanyon = abs(z - canyonCurve)
            if (dCanyon < 260f) {
                val cMask = (1f - smoothstep(55f, 260f, dCanyon)) * inSolaris * inland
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
            val riverMarsh = (1f - smoothstep(70f, 380f, dVerdRiver)) * inVerdantia
            wetlandMask = max(lowMarsh, riverMarsh)
            elev = lerp(elev, 3.8f + nDetail * 4.5f, wetlandMask * 0.80f)
        }
        // Southern stepping-stone marsh island
        val dSouthMarsh = hypot(x - (-3600f), z - 8600f)
        if (dSouthMarsh < 760f) {
            val sm = (1f - smoothstep(200f, 760f, dSouthMarsh))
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
        } else if (abs(x) < 6600f && abs(z) < 5400f) {
            // --- 75 EXPANDED AURELIA MAINLAND TERRAIN ZONES (25 Forests, 25 Iron Mines, 25 Granite Quarries) ---
            if (abs(x) < 5600f && abs(z) < 4400f) {
                for (ez in expandedAureliaZones) {
                    val dx = x - ez.x
                    val maxR = ez.radius + 58f
                    if (abs(dx) > maxR) continue
                    val dz = z - ez.z
                    if (abs(dz) > maxR) continue
                    val edgeWarp = (fbm(x * 0.017f + 4.3f, z * 0.017f - 2.7f, 2) - 0.5f) * 34f
                    val patchNoise = fbm(x * 0.044f - 1.9f, z * 0.044f + 3.6f, 3)
                    val dist = hypot(dx, dz)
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

            // --- 4 GRAND WINDING CARDINAL RIVERS (Central Mountain -> North/East/South/West Oceans) ---
            val rQuery = FloatArray(2)
            for (river in expandedRivers) {
                if (!river.closestTo(x, z, rQuery)) continue
                val d = rQuery[0]
                val t = rQuery[1]
                val srcFade = river.sourceFadeAt(t)
                if (srcFade <= 0.01f) continue
                val effW = river.effectiveHalfWidthAt(t)
                // Gentle V-ravine in upper mountain (never a wide crater); Tier-2-safe channel width in lowlands
                val tier2Blend = smoothstep(1680f, 1840f, max(abs(x), abs(z)))
                val minGridChan = lerp(8.5f, 40f, tier2Blend * smoothstep(0.16f, 0.30f, t))
                val chanR = max(effW * 1.18f, minGridChan)
                val haloR = max(effW * 2.15f, chanR + 16f)
                if (d < haloR) {
                    val localWy = river.waterYAtT(t)
                    if (d < chanR) {
                        val u = (d / chanR).coerceIn(0f, 1f)
                        val depthScale = (0.34f + 0.66f * smoothstep(0.0f, 0.38f, t))
                        val bedDepth = (1.6f + (1f - u * u) * 6.4f) * depthScale * srcFade
                        val bedMask = (1f - smoothstep(0.55f, 1.0f, u)) * srcFade
                        val targetBedY = localWy - bedDepth
                        elev = min(elev, lerp(elev, targetBedY, smoothstep(0f, 0.55f, bedMask)))
                    }
                    // Smooth confining riverbank collar (prevents downhill bank dropouts on hillsides; opens cleanly at ocean coast!)
                    val coastBankFade = smoothstep(0.04f, 0.16f, mask)
                    val slopeCradleScale = lerp(0.86f, 0.58f, smoothstep(68f, 130f, elev))
                    val bankWeight = srcFade * coastBankFade * slopeCradleScale
                    if (d in (chanR * 0.90f)..haloR && bankWeight > 0.01f) {
                        val bankCradle = smoothstep(chanR * 0.90f, chanR * 1.24f, d) *
                            (1f - smoothstep(chanR * 1.46f, haloR, d)) * bankWeight
                        if (bankCradle > 0.001f) {
                            val rimLift = lerp(1.5f, 2.8f, smoothstep(0.08f, 0.38f, t))
                            elev = lerp(elev, max(elev, localWy + rimLift), bankCradle)
                        }
                    }
                    val depth = max(0f, localWy - elev) * srcFade
                    zoneWaterDepth = max(zoneWaterDepth, depth)
                    val riverEnv = (1f - smoothstep(effW * 0.96f, effW * 1.42f, d)) * srcFade
                    val rawShore = 1f - smoothstep(-0.32f, 1.8f, elev - localWy)
                    zoneShoreT = max(zoneShoreT, max(smoothstep(0f, 0.30f, depth), rawShore * riverEnv))
                }
            }

            // --- 6 SCENIC EMERALD LAKES ACROSS EXPANDED AURELIA ---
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
                    // Smooth natural shoreline collar cradling the basin rim so water never floats on slopes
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

        // 3. Snow-Capped Alpine Mountain Ranges (smooth rock -> scree -> crisp snowline; let mountain river channels show through)
        val snowLine = 185f - polarFactor * 80f - inNordheim * 35f + nDetail * 24f
        if (elev > snowLine - 48f && zoneWaterDepth <= 0.05f) {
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

        // 4. Sandy Beaches & Coastal Cliffs / Fjords (strictly along true ocean coastlines; keep river mouths as RIVER_LAKE)
        if (elev < 13.5f && mask < 0.16f && distOutsideVillage > 260f && zoneWaterDepth <= 0.05f) {
            val shoreT = 1f - smoothstep(4.5f, 13.5f, elev)
            if (inNordheim > 0.35f || (x < -10800f && abs(z) < 2400f)) {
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
        if (inVerdantia > 0.30f || (x > 10800f && z > -400f)) {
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
        if (inNordheim > 0.30f || z < -7600f) {
            val tundraT = max(smoothstep(-7800f, -9200f, z), smoothstep(68f, 112f, elev))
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
            // High-elevation alpine stream banks are cool wet granite pebbles; lowland banks are warm river sand
            val alpineBank = smoothstep(58f, 115f, elev)
            val dryR = lerp(0.52f, 0.35f, alpineBank)
            val dryG = lerp(0.50f, 0.38f, alpineBank)
            val dryB = lerp(0.34f, 0.35f, alpineBank)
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
            else if (zoneShoreT > 0.45f) finalBiome = if (alpineBank > 0.5f) WorldBiome.ROLLING_HILLS else WorldBiome.SANDY_BEACH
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
                if (s.biome == WorldBiome.RIVER_LAKE && s.waterDepth > 0.25f) {
                    // Gleaming turquoise-emerald freshwater signature on the 2D World Atlas minimap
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
                val isTrop = if ((wz > -900f && wz < 8400f && wx > 5400f) || hypot(wx - 7850f, wz - 1380f) < 1550f) 1f else 0f
                val reefFactor = (isTrop * (1f - smoothstep(0.02f, 0.34f, depthNorm))).coerceIn(0f, 1f)
                val polar = max(smoothstep(-7800f, -10400f, wz), smoothstep(8400f, 10600f, wz))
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
     * Exact barycentric elevation on the 4-tier GPU rendered terrain mesh
     * (Tier 0: ±600 @ 8.33u, Tier 1: ±1800 @ 25u, Tier 2: ±6600x±5400 @ 75u, Tier 3: ±14400x±12600 @ 150u)
     * so every building, quarry cliff, rail, shadow & tree sits 100% flush with zero floating!
     */
    fun renderedTerrainY(px: Float, pz: Float): Float {
        val minX: Float; val minZ: Float; val dx: Float; val dz: Float; val cols: Int; val rows: Int
        when {
            abs(px) < 600f && abs(pz) < 600f -> {
                minX = -600f; minZ = -600f; cols = 144; rows = 144
                dx = 1200f / 144f; dz = 1200f / 144f
            }
            abs(px) < 1800f && abs(pz) < 1800f -> {
                minX = -1800f; minZ = -1800f; cols = 144; rows = 144
                dx = 3600f / 144f; dz = 3600f / 144f
            }
            abs(px) < 6600f && abs(pz) < 5400f -> {
                minX = -6600f; minZ = -5400f; cols = 176; rows = 144
                dx = 13200f / 176f; dz = 10800f / 144f
            }
            else -> {
                minX = -HALF_W; minZ = -HALF_D; cols = 192; rows = 168
                dx = WORLD_WIDTH / 192f; dz = WORLD_DEPTH / 168f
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
        val h00 = sampleTerrain(x0, z0).height
        val h11 = sampleTerrain(x1, z1).height
        return if (u <= v) {
            val h01 = sampleTerrain(x0, z1).height
            h00 + (h01 - h00) * v + (h11 - h01) * u
        } else {
            val h10 = sampleTerrain(x1, z0).height
            h00 + (h10 - h00) * u + (h11 - h10) * v
        }
    }

    /**
     * Human-readable Korean region & landform title for the current camera focus point.
     */
    fun describeLocation(x: Float, z: Float, distance: Float): Pair<String, String> {
        if (distance > 16500f) return "대륙 세계 지도" to "10배+ 확장 메인 대륙 · 5대륙 다대륙 월드"
        if (distance < 420f && abs(x - TOWN_HALL_X) < TOWN_HALL_HALF_W + 22f && abs(z - TOWN_HALL_Z) < TOWN_HALL_HALF_D + 22f) {
            return "아노 시청" to "붉은 벽돌 · 슬레이트 지붕 · 4면 청동 시계 종탑 · 시민 광장"
        }
        if (distance < 420f && abs(x - CATTLE_RANCH_X) < CATTLE_RANCH_HALF_W + 22f && abs(z - CATTLE_RANCH_Z) < CATTLE_RANCH_HALF_D + 22f) {
            return "아노 소 목장" to "얼룩 젖소 · 황소 방목장 · 젖소 외양간 · 풍차 급수대"
        }
        if (distance < 420f && abs(x - PIG_FARM_X) < PIG_FARM_HALF_W + 22f && abs(z - PIG_FARM_Z) < PIG_FARM_HALF_D + 22f) {
            return "아노 돼지 농장" to "진흙 목장 · 초정밀 분홍·얼룩 돼지 · 진흙 웅덩이 · 테라코타 돈사"
        }
        if (abs(x) < 160f && abs(z) < 150f && distance < 320f) {
            return "아노 1800 왕관 마을" to "아우렐리아 중앙 온대 평원"
        }
        if (distance < 520f) {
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
            for (ez in expandedAureliaZones) {
                if (hypot(x - ez.x, z - ez.z) < ez.radius + 45f) {
                    return ez.nameKo to ez.subtitleKo
                }
            }
        }
        if (distance < 1500f && abs(x) < 6600f && abs(z) < 5400f) {
            for (lake in expandedLakes) {
                if (abs(x - lake.x) <= lake.maxBoundR && abs(z - lake.z) <= lake.maxBoundR && lake.normDist(x, z) < 1.36f) {
                    return lake.nameKo to lake.subtitleKo
                }
            }
            val rDesc = FloatArray(2)
            for (river in expandedRivers) {
                if (river.closestTo(x, z, rDesc) && rDesc[0] < river.effectiveHalfWidthAt(rDesc[1]) + 85f) {
                    return river.nameKo to river.subtitleKo
                }
            }
        }
        val sample = sampleTerrain(x, z)
        val region = when {
            hypot(x - (-7650f), z - 720f) < 1100f -> "이그니스 화산섬"
            hypot(x - 7850f, z - 1380f) < 1350f -> "펠라기아 산호군도"
            z < -8800f && abs(x) < 3600f -> "북극 빙산군도"
            z > 9000f && abs(x) < 4200f -> "남극 빙하대륙"
            x < -10800f && abs(z) < 2400f -> "서부 피오르드 군도"
            x > 10800f && abs(z) < 2400f -> "동부 화산·정글 군도"
            x < -6000f && z < -4400f -> "노르드하임 대륙"
            x > 6000f && z < -4200f -> "솔라리스 대륙"
            x < -6000f && z > 4200f -> "사하라니아 대륙"
            x > 5800f && z > 4000f -> "베르단티아 대륙"
            abs(x) < 6400f && abs(z) < 5000f -> "아우렐리아 대륙"
            else -> "대양 해역"
        }
        return region to sample.biome.labelKo
    }
}
