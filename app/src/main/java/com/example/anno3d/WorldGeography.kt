package com.example.anno3d

import android.graphics.Bitmap
import android.graphics.Color
import java.util.concurrent.Callable
import java.util.concurrent.ExecutorService
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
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

enum class OceanHotspotType(
    val badgeKo: String,
    val accentHex: Long,
    val defaultViewDistance: Float
) {
    WHALE_SANCTUARY("고래 출몰", 0xFF2B8CE6, 215f),
    SHARK_TERRITORY("상어 출몰", 0xFFE5534B, 185f),
    ORCA_HUNTING_GROUNDS("범고래 출몰", 0xFF5D76F2, 195f),
    MANTA_RAY_LAGOON("가오리 군무", 0xFF24D2CC, 155f),
    GOLDEN_TUNA_FISHING_GROUND("황금 어장", 0xFFF2BC46, 165f),
    BLUEFIN_TUNA_ZONE("참다랑어 출몰", 0xFF1E7BE8, 168f),
    TROPICAL_REEF_SWARM("열대어 군집", 0xFFFF7090, 145f)
}

data class OceanHotspotZone(
    val id: String,
    val type: OceanHotspotType,
    val nameKo: String,
    val subtitleKo: String,
    val x: Float,
    val z: Float,
    val radius: Float,
    val accentHex: Long = type.accentHex,
    val viewDistance: Float = type.defaultViewDistance,
    val seed: Int = 900
)

enum class FreshwaterHotspotType(
    val badgeKo: String,
    val accentHex: Long,
    val defaultViewDistance: Float
) {
    KOI_SANCTUARY("비단잉어 구역", 0xFFFF6B35, 132f),
    SALMON_RUN("강 연어 회유", 0xFFFA7B6E, 148f),
    STURGEON_DEEP("철갑상어 구역", 0xFF5D8AA8, 152f),
    TROUT_RAPIDS("무지개 송어 구역", 0xFF3EC7D6, 144f),
    MANDARIN_PERCH_HAVEN("황금 쏘가리 구역", 0xFFE8B838, 138f)
}

data class FreshwaterHotspotZone(
    val id: String,
    val type: FreshwaterHotspotType,
    val nameKo: String,
    val subtitleKo: String,
    val x: Float,
    val z: Float,
    val waterY: Float,
    val radius: Float,
    val accentHex: Long = type.accentHex,
    val viewDistance: Float = type.defaultViewDistance,
    val seed: Int = 9500
)

enum class WildlifeHotspotType(
    val badgeKo: String,
    val accentHex: Long,
    val defaultViewDistance: Float
) {
    BEAR_TERRITORY("곰 출몰", 0xFFC47A3C, 138f),
    RABBIT_WARREN("토끼 지역", 0xFFF29EC4, 96f)
}

data class WildlifeHotspotZone(
    val id: String,
    val type: WildlifeHotspotType,
    val nameKo: String,
    val subtitleKo: String,
    val x: Float,
    val z: Float,
    val radius: Float,
    val isColdBiome: Boolean = false,
    val accentHex: Long = type.accentHex,
    val viewDistance: Float = type.defaultViewDistance,
    val seed: Int = 9700
)

data class WorldLandmarkPoint(
    val id: String,
    val nameKo: String,
    val subtitleKo: String,
    val x: Float,
    val z: Float,
    val viewDistance: Float,
    val accentHex: Long,
    val isOceanHotspot: Boolean = false,
    val isFreshwaterHotspot: Boolean = false,
    val isWildlifeHotspot: Boolean = false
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

/** Reusable zero-allocation output container for hot terrain mesh & atlas sampling loops. */
class TerrainSampleOut {
    var height: Float = 0f
    var biome: WorldBiome = WorldBiome.DEEP_OCEAN
    var r: Float = 0f
    var g: Float = 0f
    var b: Float = 0f
    var roughness: Float = 0.85f
    var lavaGlow: Float = 0f
    var waterDepth: Float = 0f
    var rockWeight: Float = 0f
    var sandSnowWeight: Float = 0f

    fun set(
        height: Float,
        biome: WorldBiome,
        r: Float,
        g: Float,
        b: Float,
        roughness: Float,
        lavaGlow: Float,
        waterDepth: Float,
        rockWeight: Float = 0f,
        sandSnowWeight: Float = 0f
    ) {
        this.height = height
        this.biome = biome
        this.r = r
        this.g = g
        this.b = b
        this.roughness = roughness
        this.lavaGlow = lavaGlow
        this.waterDepth = waterDepth
        this.rockWeight = rockWeight
        this.sandSnowWeight = sandSnowWeight
    }

    fun toTerrainSample(): TerrainSample = TerrainSample(
        height = height,
        biome = biome,
        r = r,
        g = g,
        b = b,
        roughness = roughness,
        lavaGlow = lavaGlow,
        waterDepth = waterDepth,
        rockWeight = rockWeight,
        sandSnowWeight = sandSnowWeight
    )
}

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

/**
 * Procedural Mountain Canyon & Towering Waterfall specification carved directly into alpine mountain ranges.
 * Local coordinates along the canyon axis:
 * - s in [-headLength, 0]: high-altitude alpine feeder gorge channeling meltwater to the waterfall crest
 * - s = 0: vertical granite waterfall cliff lip (lipX, lipZ, lipElev)
 * - s = poolOffset: deeply recessed circular turquoise plunge pool (poolX, poolZ, poolWaterY)
 * - s in [poolOffset, gorgeLength]: steep-walled, winding stratified rocky canyon gorge exiting to foothills
 */
class MountainCanyonSpec(
    val id: String,
    val nameKo: String,
    val subtitleKo: String,
    val lipX: Float,
    val lipZ: Float,
    val dirX: Float,
    val dirZ: Float,
    val headLength: Float,
    val gorgeLength: Float,
    val canyonHalfW: Float,
    val poolOffset: Float,
    val poolRadius: Float,
    val lipElev: Float,
    val poolWaterY: Float,
    val mouthWaterY: Float,
    val isAurelia: Boolean,
    val seed: Int
) {
    val perpX: Float = -dirZ
    val perpZ: Float = dirX
    val poolX: Float = lipX + dirX * poolOffset
    val poolZ: Float = lipZ + dirZ * poolOffset
    val mouthX: Float = lipX + dirX * gorgeLength
    val mouthZ: Float = lipZ + dirZ * gorgeLength
    val waterfallDropH: Float = max(18f, lipElev - poolWaterY)
    val rimExtent: Float = max(canyonHalfW * 2.85f, poolRadius * 2.25f)

    val minX: Float
    val maxX: Float
    val minZ: Float
    val maxZ: Float

    init {
        val headX = lipX - dirX * (headLength + canyonHalfW)
        val headZ = lipZ - dirZ * (headLength + canyonHalfW)
        val endX = lipX + dirX * (gorgeLength + canyonHalfW)
        val endZ = lipZ + dirZ * (gorgeLength + canyonHalfW)
        val pad = rimExtent + canyonHalfW * 1.15f
        minX = min(min(headX, lipX), endX) - pad
        maxX = max(max(headX, lipX), endX) + pad
        minZ = min(min(headZ, lipZ), endZ) - pad
        maxZ = max(max(headZ, lipZ), endZ) + pad
    }

    /** Organic S-curve canyon floor meander downstream of the plunge pool. */
    fun meanderAt(s: Float): Float {
        if (s <= poolOffset * 0.65f) return 0f
        val span = max(1f, gorgeLength - poolOffset * 0.65f)
        val u = ((s - poolOffset * 0.65f) / span).coerceIn(0f, 1f)
        val env = smoothStep01(u / 0.28f) * (1f - 0.35f * smoothStep01((u - 0.72f) / 0.28f))
        val phase = (seed % 19) * 0.43f
        return (sin(u * 4.1f + phase) * 0.58f + sin(u * 7.8f - phase * 0.7f) * 0.22f) * canyonHalfW * 0.88f * env
    }

    /** World coordinates of the canyon centerline at longitudinal station s. */
    fun centerX(s: Float): Float = lipX + dirX * s + perpX * meanderAt(s)
    fun centerZ(s: Float): Float = lipZ + dirZ * s + perpZ * meanderAt(s)

    /** Water surface height along the upper feeder stream (s <= 0) or lower canyon gorge (s >= poolOffset). */
    fun upperWaterYAt(s: Float): Float {
        val u = ((-s) / max(1f, headLength)).coerceIn(0f, 1f)
        return (lipElev - 2.6f) + u * (if (isAurelia) 16f else 24f)
    }

    fun lowerWaterYAt(s: Float): Float {
        if (s <= poolOffset) return poolWaterY
        val span = max(1f, gorgeLength - poolOffset)
        val u = ((s - poolOffset) / span).coerceIn(0f, 1f)
        return poolWaterY + (mouthWaterY - poolWaterY) * (u * 0.78f + u * u * 0.22f)
    }

    private fun smoothStep01(t: Float): Float {
        val c = t.coerceIn(0f, 1f)
        return c * c * (3f - 2f * c)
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
    @Volatile
    private var activeMapMode: WorldMapMode = WorldMapMode.NINE_CONTINENTS

    val currentMapMode: WorldMapMode
        get() = activeMapMode

    val isSupercontinentMode: Boolean
        get() = activeMapMode == WorldMapMode.SUPERCONTINENT

    val isRealEarthMode: Boolean
        get() = activeMapMode == WorldMapMode.REAL_EARTH

    val isCentralSeaMode: Boolean
        get() = activeMapMode == WorldMapMode.CENTRAL_SEA

    val isFourContinentsMode: Boolean
        get() = activeMapMode == WorldMapMode.FOUR_CONTINENTS

    val isDonutContinentMode: Boolean
        get() = activeMapMode == WorldMapMode.DONUT_CONTINENT

    val hasLockedCentralVillage: Boolean
        get() = activeMapMode != WorldMapMode.CENTRAL_SEA &&
            activeMapMode != WorldMapMode.FOUR_CONTINENTS &&
            activeMapMode != WorldMapMode.DONUT_CONTINENT

    val isTemperateUnifiedStyle: Boolean
        get() = activeMapMode == WorldMapMode.SUPERCONTINENT ||
            activeMapMode == WorldMapMode.REAL_EARTH ||
            activeMapMode == WorldMapMode.CENTRAL_SEA ||
            activeMapMode == WorldMapMode.FOUR_CONTINENTS ||
            activeMapMode == WorldMapMode.DONUT_CONTINENT

    private val mapModeLock = Any()

    private class ModeCached<T>(private val factory: () -> T) {
        private val values = arrayOfNulls<Any>(WorldMapMode.entries.size)
        private val locks = Array(WorldMapMode.entries.size) { Any() }

        @Suppress("UNCHECKED_CAST")
        fun get(): T {
            val idx = activeMapMode.ordinal
            val existing = values[idx]
            if (existing != null) return existing as T
            synchronized(locks[idx]) {
                val again = values[idx]
                if (again != null) return again as T
                val created = factory()
                values[idx] = created as Any
                return created
            }
        }
    }

    private val modeBuildRwLock = java.util.concurrent.locks.ReentrantReadWriteLock()

    fun setMapMode(mode: WorldMapMode) {
        if (activeMapMode == mode) return
        val wLock = modeBuildRwLock.writeLock()
        wLock.lock()
        try {
            synchronized(mapModeLock) {
                if (activeMapMode == mode) return
                activeMapMode = mode
                clearTierHeightCaches()
            }
        } finally {
            wLock.unlock()
        }
    }

    /**
     * Non-blocking variant for UI-thread callers: switches [activeMapMode] immediately if no
     * background worker holds the read-lock, returning false without stalling the UI thread otherwise.
     */
    fun trySetMapModeNonBlocking(mode: WorldMapMode): Boolean {
        if (activeMapMode == mode) return true
        val wLock = modeBuildRwLock.writeLock()
        if (!wLock.tryLock()) return false
        try {
            synchronized(mapModeLock) {
                if (activeMapMode == mode) return true
                activeMapMode = mode
                clearTierHeightCaches()
            }
            return true
        } finally {
            wLock.unlock()
        }
    }

    /**
     * Executes [block] while holding a shared read-lock guaranteeing that [activeMapMode]
     * and the tier height caches cannot be mutated or cleared mid-build by another thread.
     * Multiple workers building the SAME [mode] run concurrently with zero contention.
     */
    fun <T> runInMapMode(mode: WorldMapMode, block: () -> T): T {
        val rLock = modeBuildRwLock.readLock()
        while (true) {
            if (activeMapMode != mode) {
                setMapMode(mode)
            }
            rLock.lock()
            if (activeMapMode == mode) {
                return try {
                    block()
                } finally {
                    rLock.unlock()
                }
            }
            rLock.unlock()
        }
    }

    const val WORLD_WIDTH = 72000f
    const val WORLD_DEPTH = 56000f
    const val HALF_W = WORLD_WIDTH * 0.5f   // 36000f
    const val HALF_D = WORLD_DEPTH * 0.5f   // 28000f
    const val TIER3_HALF_COLS = 180         // 36000 / 180 = 200f exact stitch with Tier 4..11
    const val TIER3_ROWS = 280              // 56000 / 280 = 200f exact stitch with Tier 4..11
    // Outer continent high-res mesh dimensions: 198 x 162 -> 66.67u spacing, stitchOuterMultiple = 3 (exact 200u stitch with Tier 3!)
    const val OUTER_TIER_COLS = 198
    const val OUTER_TIER_ROWS = 162
    const val OUTER_TIER_STEP = 13200f / OUTER_TIER_COLS // 66.666664f (exact 3x finer than Tier 3's 200u!)

    // 10x Expanded Supercontinent world dimensions (228,000 x 176,400 -> ~7,040 M sq u landmass!)
    // Seamless multi-tier stitching:
    //  - Tier 0 (±600 @ 8.33u), Tier 1 (±1800 @ 16.67u), Tier 2 (±6600x±5400 @ 50u -> stitched 4x = 200u)
    //  - Tiers 4..11: 4x2 grid of 33,000x48,000 tiles covering [-66000..66000] x [-48000..48000] @ 200u (165x240 = 40,006 verts <= 65535, stitched 3x = 600u)
    //  - Tier 3L & 3R: [-114000..0] and [0..114000] x [-88200..88200] @ 600u (190x294 = 56,345 verts <= 65535)
    const val SUPER_WORLD_WIDTH = 228000f
    const val SUPER_WORLD_DEPTH = 176400f
    const val SUPER_HALF_W = SUPER_WORLD_WIDTH * 0.5f  // 114000f
    const val SUPER_HALF_D = SUPER_WORLD_DEPTH * 0.5f  // 88200f
    const val SUPER_TIER3_HALF_COLS = 190              // 114000 / 190 = 600f
    const val SUPER_TIER3_ROWS = 294                   // 176400 / 294 = 600f
    const val SUPER_OUTER_COLS = 165                   // 33000 / 165 = 200f
    const val SUPER_OUTER_ROWS = 240                   // 48000 / 240 = 200f
    const val SUPER_OUTER_TILE_W = 33000f
    const val SUPER_OUTER_TILE_D = 48000f
    const val SUPER_OUTER_STEP = 200f
    const val SUPER_OUTER_MAX_X = 66000f
    const val SUPER_OUTER_MAX_Z = 48000f

    fun worldWidthFor(mode: WorldMapMode): Float = when (mode) {
        WorldMapMode.SUPERCONTINENT -> SUPER_WORLD_WIDTH
        WorldMapMode.REAL_EARTH -> RealEarthSpec.WORLD_WIDTH
        WorldMapMode.CENTRAL_SEA -> CentralSeaSpec.WORLD_WIDTH
        WorldMapMode.FOUR_CONTINENTS -> FourContinentsSpec.WORLD_WIDTH
        WorldMapMode.DONUT_CONTINENT -> DonutContinentSpec.WORLD_WIDTH
        WorldMapMode.NINE_CONTINENTS -> WORLD_WIDTH
    }

    fun worldDepthFor(mode: WorldMapMode): Float = when (mode) {
        WorldMapMode.SUPERCONTINENT -> SUPER_WORLD_DEPTH
        WorldMapMode.REAL_EARTH -> RealEarthSpec.WORLD_DEPTH
        WorldMapMode.CENTRAL_SEA -> CentralSeaSpec.WORLD_DEPTH
        WorldMapMode.FOUR_CONTINENTS -> FourContinentsSpec.WORLD_DEPTH
        WorldMapMode.DONUT_CONTINENT -> DonutContinentSpec.WORLD_DEPTH
        WorldMapMode.NINE_CONTINENTS -> WORLD_DEPTH
    }

    val activeWorldWidth: Float
        get() = worldWidthFor(activeMapMode)
    val activeWorldDepth: Float
        get() = worldDepthFor(activeMapMode)
    val activeHalfW: Float
        get() = activeWorldWidth * 0.5f
    val activeHalfD: Float
        get() = activeWorldDepth * 0.5f

    /**
     * Exact single-world cylindrical East-West wrap render partition around the current camera target.
     * Ensures the rendered world ALWAYS spans strictly one full map width [targetX - halfW, targetX + halfW]:
     *  - Near the right edge (+halfW), Pass 1 renders the LEFT side of the map seamlessly past +halfW (+W shift).
     *  - Near the left edge (-halfW), Pass 1 renders the RIGHT side of the map seamlessly past -halfW (-W shift).
     *  - Pass 0 and Pass 1 partition cleanly at the opposite antipode (antiX) so NO continent is ever duplicated!
     */
    data class WorldWrapPassPlan(
        val hasWrapPass: Boolean,
        val pass0MinX: Float,
        val pass0MaxX: Float,
        val wrapShiftX: Double,
        val pass1MinX: Float,
        val pass1MaxX: Float
    )

    /** Wraps an arbitrary horizontal world X coordinate seamlessly into [-worldWidth/2, +worldWidth/2). */
    fun wrapWorldX(x: Double, worldWidth: Double = activeWorldWidth.toDouble()): Double {
        if (!x.isFinite() || worldWidth <= 0.0) return 0.0
        val hw = worldWidth * 0.5
        var r = (x + hw) % worldWidth
        if (r < 0.0) r += worldWidth
        return r - hw
    }

    /** Float overload of [wrapWorldX] wrapping X into [-worldWidth/2, +worldWidth/2). */
    fun wrapWorldX(x: Float, worldWidth: Float = activeWorldWidth): Float =
        wrapWorldX(x.toDouble(), worldWidth.toDouble()).toFloat()

    /** Shortest signed horizontal displacement from [fromX] to [toX] across the cylindrical East-West seam. */
    fun shortestWrappedDeltaX(
        fromX: Double,
        toX: Double,
        worldWidth: Double = activeWorldWidth.toDouble()
    ): Double {
        if (!fromX.isFinite() || !toX.isFinite() || worldWidth <= 0.0) return 0.0
        val hw = worldWidth * 0.5
        var d = (toX - fromX) % worldWidth
        if (d > hw) d -= worldWidth
        if (d < -hw) d += worldWidth
        return d
    }

    /** Float overload of [shortestWrappedDeltaX]. */
    fun shortestWrappedDeltaX(
        fromX: Float,
        toX: Float,
        worldWidth: Float = activeWorldWidth
    ): Float = shortestWrappedDeltaX(fromX.toDouble(), toX.toDouble(), worldWidth.toDouble()).toFloat()

    /**
     * Computes the exact non-overlapping two-pass cylindrical wrap partition centered on [targetX].
     * Guarantees zero copy-paste duplication and zero seam gap/overlap across the East-West boundary.
     */
    fun computeWrapPassPlan(
        targetX: Double,
        worldWidth: Double = activeWorldWidth.toDouble()
    ): WorldWrapPassPlan {
        val wrappedX = wrapWorldX(targetX, worldWidth)
        val hw = worldWidth * 0.5
        if (abs(wrappedX) < 1e-3) {
            return WorldWrapPassPlan(
                hasWrapPass = false,
                pass0MinX = -1e9f,
                pass0MaxX = 1e9f,
                wrapShiftX = 0.0,
                pass1MinX = 0f,
                pass1MaxX = 0f
            )
        }
        return if (wrappedX > 0.0) {
            // Camera is east of center: left side [-halfW .. antiX] appears seamlessly past the right edge (+W)
            val antiX = (wrappedX - hw).toFloat()
            WorldWrapPassPlan(
                hasWrapPass = true,
                pass0MinX = antiX,
                pass0MaxX = 1e9f,
                wrapShiftX = worldWidth,
                pass1MinX = -1e9f,
                pass1MaxX = antiX
            )
        } else {
            // Camera is west of center: right side [antiX .. +halfW] appears seamlessly past the left edge (-W)
            val antiX = (wrappedX + hw).toFloat()
            WorldWrapPassPlan(
                hasWrapPass = true,
                pass0MinX = -1e9f,
                pass0MaxX = antiX,
                wrapShiftX = -worldWidth,
                pass1MinX = antiX,
                pass1MaxX = 1e9f
            )
        }
    }

    // =========================================================================
    // TRUE RANDOM (X, Z) COORDINATE WORLD LAYOUT GENERATOR
    // Places all 8 equal-area outer continents (13,200 x 10,800 each), polar caps,
    // mid-ocean archipelagos, and 20 uninhabited islands at genuinely random (X, Z)
    // coordinates across the 72,000 x 56,000 ocean — NOT in a circle/ring around Aurelia!
    // Every continent box is snapped to 200u multiples for 100% seamless Tier 3 stitching.
    // =========================================================================
    internal data class RandomWorldLayout(
        val seed: Long,
        val continentDx: FloatArray,
        val continentDz: FloatArray,
        val continentCx: FloatArray,
        val continentCz: FloatArray,
        val ignisX: Float,
        val ignisZ: Float,
        val pelagiaX: Float,
        val pelagiaZ: Float,
        val polarNorthDx: Float,
        val polarNorthDz: Float,
        val polarSouthDx: Float,
        val polarSouthDz: Float,
        val islandCx: FloatArray,
        val islandCz: FloatArray,
        val islandRot: FloatArray
    )

    // Reference local centers of the 8 outer continent shapes (Nordheim, Solaris, Saharania, Verdantia, Valeria, Sylvania, Avalon, Eldoria)
    private val OUTER_BASE_CX = floatArrayOf(-14800f, 14800f, -14800f, 14800f, 0f, 0f, -21000f, 21000f)
    private val OUTER_BASE_CZ = floatArrayOf(-11400f, -11400f, 11400f, 11400f, -12800f, 12800f, 0f, 0f)
    private val UNINHABITED_ISLAND_RADII = floatArrayOf(
        1450f, 1550f, 1280f, 1120f, 1380f,
        1260f, 1260f, 1360f, 1540f, 1220f,
        1450f, 1580f, 1380f, 1460f, 1540f,
        1140f, 1440f, 1400f, 1340f, 1380f
    )

    internal fun generateRandomWorldLayout(seed: Long): RandomWorldLayout {
        val rng = java.util.Random(seed)
        fun randRange(lo: Float, hi: Float): Float = lo + rng.nextFloat() * (hi - lo)
        fun snap200(v: Float): Float = kotlin.math.round(v / 200f) * 200f

        val contHalfW = 6600f
        val contHalfD = 5400f
        // Stay strictly inside the zero-fade interior (HALF_W - 1400 = 34600, HALF_D - 1200 = 26800) so zero area clipping!
        val minCx = -(HALF_W - 1400f - contHalfW) // -28000f
        val maxCx =  (HALF_W - 1400f - contHalfW) // +28000f
        val minCz = -(HALF_D - 1200f - contHalfD) // -21400f
        val maxCz =  (HALF_D - 1200f - contHalfD) // +21400f

        // Box array: [minX, maxX, minZ, maxZ]
        fun boxOverlaps(
            aMinX: Float, aMaxX: Float, aMinZ: Float, aMaxZ: Float,
            boxes: List<FloatArray>, gap: Float
        ): Boolean {
            for (b in boxes) {
                if (aMinX < b[1] + gap && aMaxX > b[0] - gap &&
                    aMinZ < b[3] + gap && aMaxZ > b[2] - gap
                ) return true
            }
            return false
        }

        fun pointClearOfBoxes(px: Float, pz: Float, pad: Float, boxes: List<FloatArray>): Boolean {
            for (b in boxes) {
                if (px > b[0] - pad && px < b[1] + pad && pz > b[2] - pad && pz < b[3] + pad) return false
            }
            return true
        }

        val maxAttempts = 120
        for (attempt in 0 until maxAttempts) {
            val polarNorthDz = -3600f
            val polarNorthDx = snap200(randRange(-23000f, 23000f))
            val polarSouthDz = 3600f
            val polarSouthDx = snap200(randRange(-21000f, 21000f))

            val placedBoxes = ArrayList<FloatArray>(12)
            // 0. Main Continent Aurelia (anchored at (0,0) for the locked central village)
            placedBoxes.add(floatArrayOf(-contHalfW, contHalfW, -contHalfD, contHalfD))
            // 1-2. Polar North & Polar South ice shelves
            placedBoxes.add(floatArrayOf(-10000f + polarNorthDx, 10000f + polarNorthDx, -23800f + polarNorthDz, -18600f + polarNorthDz))
            placedBoxes.add(floatArrayOf(-12500f + polarSouthDx, 12500f + polarSouthDx, 18600f + polarSouthDz, 23800f + polarSouthDz))

            val order = IntArray(8) { it }
            for (i in 7 downTo 1) {
                val j = rng.nextInt(i + 1)
                val tmp = order[i]; order[i] = order[j]; order[j] = tmp
            }

            val cCx = FloatArray(8)
            val cCz = FloatArray(8)
            var allContinentsPlaced = true

            for (ci in order) {
                var placed = false
                for (t in 0 until 320) {
                    val gap = when {
                        t < 140 -> 400f
                        t < 240 -> 200f
                        else -> 0f
                    }
                    val cx = snap200(randRange(minCx, maxCx))
                    val cz = snap200(randRange(minCz, maxCz))
                    if (!boxOverlaps(cx - contHalfW, cx + contHalfW, cz - contHalfD, cz + contHalfD, placedBoxes, gap)) {
                        cCx[ci] = cx
                        cCz[ci] = cz
                        placedBoxes.add(floatArrayOf(cx - contHalfW, cx + contHalfW, cz - contHalfD, cz + contHalfD))
                        placed = true
                        break
                    }
                }
                if (!placed) {
                    allContinentsPlaced = false
                    break
                }
            }
            if (!allContinentsPlaced) continue

            // Reject accidental symmetric/circular ring draws so placement is unmistakably scattered & non-circular!
            if (attempt < maxAttempts - 20) {
                var minR = Float.POSITIVE_INFINITY
                var maxR = 0f
                val angles = FloatArray(8)
                val distinctX = HashSet<Int>(9)
                val distinctZ = HashSet<Int>(9)
                distinctX.add(0); distinctZ.add(0)
                for (i in 0 until 8) {
                    val r = hypot(cCx[i], cCz[i])
                    if (r < minR) minR = r
                    if (r > maxR) maxR = r
                    angles[i] = kotlin.math.atan2(cCz[i], cCx[i])
                    distinctX.add(cCx[i].toInt())
                    distinctZ.add(cCz[i].toInt())
                }
                angles.sort()
                var maxAngGap = (angles[0] + (PI * 2.0).toFloat()) - angles[7]
                for (i in 1 until 8) {
                    val gap = angles[i] - angles[i - 1]
                    if (gap > maxAngGap) maxAngGap = gap
                }
                if ((maxR - minR) < 8200f || maxAngGap < 1.32f || distinctX.size < 8 || distinctZ.size < 8) {
                    continue
                }
            }

            // Place Ignis Volcano Archipelago & Pelagia Coral Atoll at true random open-sea coordinates
            var ignisX = 0f; var ignisZ = 0f; var ignisOk = false
            for (t in 0 until 320) {
                val pad = if (t < 200) 2200f else 1500f
                val rx = randRange(-31800f, 31800f)
                val rz = randRange(-23800f, 23800f)
                if (pointClearOfBoxes(rx, rz, pad, placedBoxes)) {
                    ignisX = rx; ignisZ = rz; ignisOk = true; break
                }
            }
            if (!ignisOk) continue

            var pelagiaX = 0f; var pelagiaZ = 0f; var pelagiaOk = false
            for (t in 0 until 320) {
                val pad = if (t < 200) 2300f else 1600f
                val rx = randRange(-31600f, 31600f)
                val rz = randRange(-23600f, 23600f)
                if (pointClearOfBoxes(rx, rz, pad, placedBoxes) && hypot(rx - ignisX, rz - ignisZ) > 4200f) {
                    pelagiaX = rx; pelagiaZ = rz; pelagiaOk = true; break
                }
            }
            if (!pelagiaOk) continue

            // Place all 20 Uninhabited Islands (무인도) at true random open-ocean coordinates & rotations
            val nIsl = UNINHABITED_ISLAND_RADII.size
            val islCx = FloatArray(nIsl)
            val islCz = FloatArray(nIsl)
            val islRot = FloatArray(nIsl)
            var allIslandsPlaced = true
            for (i in 0 until nIsl) {
                val rad = UNINHABITED_ISLAND_RADII[i]
                val xLim = HALF_W - 1650f - rad
                val zLim = HALF_D - 1450f - rad
                var ok = false
                for (t in 0 until 450) {
                    val boxPad = when {
                        t < 180 -> rad * 1.25f + 480f
                        t < 320 -> rad * 1.05f + 220f
                        else -> rad * 0.72f + 120f
                    }
                    val islGap = if (t < 260) 620f else 220f
                    val archGap = if (t < 260) 2050f else 1450f
                    val rx = randRange(-xLim, xLim)
                    val rz = randRange(-zLim, zLim)
                    if (!pointClearOfBoxes(rx, rz, boxPad, placedBoxes)) continue
                    if (hypot(rx - ignisX, rz - ignisZ) < rad + archGap) continue
                    if (hypot(rx - pelagiaX, rz - pelagiaZ) < rad + archGap) continue
                    var hitOther = false
                    for (j in 0 until i) {
                        if (hypot(rx - islCx[j], rz - islCz[j]) < rad + UNINHABITED_ISLAND_RADII[j] + islGap) {
                            hitOther = true; break
                        }
                    }
                    if (!hitOther) {
                        islCx[i] = rx
                        islCz[i] = rz
                        islRot[i] = randRange(-PI.toFloat(), PI.toFloat())
                        ok = true
                        break
                    }
                }
                if (!ok) {
                    allIslandsPlaced = false
                    break
                }
            }
            if (!allIslandsPlaced) continue

            val cDx = FloatArray(8) { i -> cCx[i] - OUTER_BASE_CX[i] }
            val cDz = FloatArray(8) { i -> cCz[i] - OUTER_BASE_CZ[i] }
            return RandomWorldLayout(
                seed = seed,
                continentDx = cDx,
                continentDz = cDz,
                continentCx = cCx,
                continentCz = cCz,
                ignisX = ignisX,
                ignisZ = ignisZ,
                pelagiaX = pelagiaX,
                pelagiaZ = pelagiaZ,
                polarNorthDx = polarNorthDx,
                polarNorthDz = polarNorthDz,
                polarSouthDx = polarSouthDx,
                polarSouthDz = polarSouthDz,
                islandCx = islCx,
                islandCz = islCz,
                islandRot = islRot
            )
        }
        // Fallback deterministic non-circular seed if an extreme RNG sequence ever failed to pack
        if (seed != 0x5EED_CAFE_1800L) return generateRandomWorldLayout(0x5EED_CAFE_1800L)
        throw IllegalStateException("Failed to pack random world layout")
    }

    // Fixed deterministic seed locking all 8 outer continents, polar caps, Ignis, Pelagia & 20 uninhabited islands
    // permanently at their generated non-circular scattered coordinates across every app launch.
    const val worldLayoutSeed: Long = 0x5EED_CAFE_1800L
    private val worldLayout: RandomWorldLayout = generateRandomWorldLayout(worldLayoutSeed)

    // True random (X, Z) coordinate offsets for all 8 equal-area outer continents (200u-aligned)
    val NORDHEIM_DX: Float  = worldLayout.continentDx[0]; val NORDHEIM_DZ: Float  = worldLayout.continentDz[0]
    val SOLARIS_DX: Float   = worldLayout.continentDx[1]; val SOLARIS_DZ: Float   = worldLayout.continentDz[1]
    val SAHARANIA_DX: Float = worldLayout.continentDx[2]; val SAHARANIA_DZ: Float = worldLayout.continentDz[2]
    val VERDANTIA_DX: Float = worldLayout.continentDx[3]; val VERDANTIA_DZ: Float = worldLayout.continentDz[3]
    val VALERIA_DX: Float   = worldLayout.continentDx[4]; val VALERIA_DZ: Float   = worldLayout.continentDz[4]
    val SYLVANIA_DX: Float  = worldLayout.continentDx[5]; val SYLVANIA_DZ: Float  = worldLayout.continentDz[5]
    val AVALON_DX: Float    = worldLayout.continentDx[6]; val AVALON_DZ: Float    = worldLayout.continentDz[6]
    val ELDORIA_DX: Float   = worldLayout.continentDx[7]; val ELDORIA_DZ: Float   = worldLayout.continentDz[7]

    // True random open-sea archipelago islands & polar caps
    val IGNIS_X: Float = worldLayout.ignisX;   val IGNIS_Z: Float = worldLayout.ignisZ
    val PELAGIA_X: Float = worldLayout.pelagiaX; val PELAGIA_Z: Float = worldLayout.pelagiaZ
    val POLAR_NORTH_DX: Float = worldLayout.polarNorthDx; val POLAR_NORTH_DZ: Float = worldLayout.polarNorthDz
    val POLAR_SOUTH_DX: Float = worldLayout.polarSouthDx; val POLAR_SOUTH_DZ: Float = worldLayout.polarSouthDz

    // Exact 200u-aligned high-res terrain patch bounds for all 8 randomly placed equal-area outer continents
    val TIER4_MIN_X: Float  = -21400f + NORDHEIM_DX;  val TIER4_MAX_X: Float  = -8200f + NORDHEIM_DX;  val TIER4_MIN_Z: Float  = -16800f + NORDHEIM_DZ;  val TIER4_MAX_Z: Float  = -6000f + NORDHEIM_DZ
    val TIER5_MIN_X: Float  =   8200f + SOLARIS_DX;   val TIER5_MAX_X: Float  = 21400f + SOLARIS_DX;   val TIER5_MIN_Z: Float  = -16800f + SOLARIS_DZ;   val TIER5_MAX_Z: Float  = -6000f + SOLARIS_DZ
    val TIER6_MIN_X: Float  = -21400f + SAHARANIA_DX; val TIER6_MAX_X: Float  = -8200f + SAHARANIA_DX; val TIER6_MIN_Z: Float  =   6000f + SAHARANIA_DZ; val TIER6_MAX_Z: Float  = 16800f + SAHARANIA_DZ
    val TIER7_MIN_X: Float  =   8200f + VERDANTIA_DX; val TIER7_MAX_X: Float  = 21400f + VERDANTIA_DX; val TIER7_MIN_Z: Float  =   6000f + VERDANTIA_DZ; val TIER7_MAX_Z: Float  = 16800f + VERDANTIA_DZ
    val TIER8_MIN_X: Float  =  -6600f + VALERIA_DX;   val TIER8_MAX_X: Float  =  6600f + VALERIA_DX;   val TIER8_MIN_Z: Float  = -18200f + VALERIA_DZ;   val TIER8_MAX_Z: Float  = -7400f + VALERIA_DZ
    val TIER9_MIN_X: Float  =  -6600f + SYLVANIA_DX;  val TIER9_MAX_X: Float  =  6600f + SYLVANIA_DX;  val TIER9_MIN_Z: Float  =   7400f + SYLVANIA_DZ;  val TIER9_MAX_Z: Float  = 18200f + SYLVANIA_DZ
    val TIER10_MIN_X: Float = -27600f + AVALON_DX;    val TIER10_MAX_X: Float = -14400f + AVALON_DX;   val TIER10_MIN_Z: Float =  -5400f + AVALON_DZ;    val TIER10_MAX_Z: Float =  5400f + AVALON_DZ
    val TIER11_MIN_X: Float =  14400f + ELDORIA_DX;   val TIER11_MAX_X: Float =  27600f + ELDORIA_DX;  val TIER11_MIN_Z: Float =  -5400f + ELDORIA_DZ;   val TIER11_MAX_Z: Float =  5400f + ELDORIA_DZ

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

    // Dedicated Flagship Rabbit Region ("아노 토끼 지역") — wide-open sunny clover meadow south of Aurelia,
    // cleanly separated from ALL Flower Meadows, Wildflower Meadow, Mudflat, Ruins, Rivers, and Towns
    const val HERO_RABBIT_X = 60f
    const val HERO_RABBIT_Z = 560f
    const val HERO_RABBIT_R = 54f

    // Dedicated Flagship Bear Territory ("아노 불곰 구역") — wide-open western Aurelia foothill clearing,
    // strictly separated from ALL Forests, Flower Meadows, Wildflower Meadow, Iron Mine, Ruins, Rabbit Region, Rivers, and Towns
    const val HERO_BEAR_X = -660f
    const val HERO_BEAR_Z = 180f
    const val HERO_BEAR_R = 60f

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

    // Anno 1800 Royal Coachworks & Wheelwright Manufactory ("아노 마차 제작소") — sited on the sunlit East
    // Logistics & Craft Quarter directly northeast of the Large Warehouse & strictly inside the Royal Fortress Wall.
    const val CARRIAGE_WORKSHOP_X = 262f
    const val CARRIAGE_WORKSHOP_Z = 26f
    const val CARRIAGE_WORKSHOP_HALF_W = 22.5f
    const val CARRIAGE_WORKSHOP_HALF_D = 18.0f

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

    // Anno 1800 Royal Armor Workshop ("아노 갑옷 제작소") & Royal Arrow Workshop ("아노 화살 제작소")
    // Forming the North Arsenal Boulevard west of the North Suburb & inside the North Royal Citadel Wall (strictly outside ±72 x ±62).
    const val ARMOR_WORKSHOP_X = -42f
    const val ARMOR_WORKSHOP_Z = -142f
    const val ARMOR_WORKSHOP_HALF_W = 22.0f
    const val ARMOR_WORKSHOP_HALF_D = 18.0f

    const val ARROW_WORKSHOP_X = -42f
    const val ARROW_WORKSHOP_Z = -196f
    const val ARROW_WORKSHOP_HALF_W = 22.0f
    const val ARROW_WORKSHOP_HALF_D = 18.0f

    // Anno 1800 Royal Pike & Halberd Workshop ("아노 장창 제작소") & Royal Bronze Cannon Foundry ("아노 대포 제작소")
    // Extending the North Arsenal Boulevard symmetrically west & east of the North Royal Road inside the Citadel Wall (strictly outside ±72 x ±62).
    const val PIKE_WORKSHOP_X = -98f
    const val PIKE_WORKSHOP_Z = -196f
    const val PIKE_WORKSHOP_HALF_W = 22.0f
    const val PIKE_WORKSHOP_HALF_D = 18.0f

    const val CANNON_WORKSHOP_X = 98f
    const val CANNON_WORKSHOP_Z = -198f
    const val CANNON_WORKSHOP_HALF_W = 22.0f
    const val CANNON_WORKSHOP_HALF_D = 18.0f

    // Anno 1800 Royal Grand University ("아노 대학교") & Imperial Science Research Institute ("아노 연구소")
    // Anchoring the NE Royal Academic Promenade inside the Aurelia Citadel Wall (east of Cannon Foundry, north of Weaving Mill & Silkworm Farm).
    const val UNIVERSITY_X = 154f
    const val UNIVERSITY_Z = -204f
    const val UNIVERSITY_HALF_W = 24.0f
    const val UNIVERSITY_HALF_D = 19.0f

    const val RESEARCH_INSTITUTE_X = 212f
    const val RESEARCH_INSTITUTE_Z = -204f
    const val RESEARCH_INSTITUTE_HALF_W = 23.0f
    const val RESEARCH_INSTITUTE_HALF_D = 18.5f

    // Anno 1800 Grand Imperial Sanctuary ("아노 성소")
    // Anchoring the serene East-Northeast Sacred Plateau inside the Aurelia Citadel Wall (east of Silkworm Farm,
    // framed by the NE Lavender Meadow, East Botanical Flower Garden, and shimmering Emerald Lake).
    const val SANCTUARY_X = 270f
    const val SANCTUARY_Z = -144f
    const val SANCTUARY_HALF_W = 24.0f
    const val SANCTUARY_HALF_D = 19.5f

    // Anno 1800 Victorian Brick Factory ("아노 벽돌 공장")
    // Anchoring the East-Southeast clay-industrial terrace inside the Aurelia Citadel Wall
    // (south of East Citadel Highway, southeast of Large Warehouse, right beside the Hero Clay Mudflat).
    const val BRICK_FACTORY_X = 272f
    const val BRICK_FACTORY_Z = 108f
    const val BRICK_FACTORY_HALF_W = 22.5f
    const val BRICK_FACTORY_HALF_D = 18.0f

    // Anno 1800 Royal Combat Engineer Training Camp ("아노 공병 훈련소")
    // Anchoring the dry SE Military-Industrial Terrace inside the Aurelia Citadel Wall
    // (south of Medium Warehouse, west of Brick Factory, north of SE Citadel Highway).
    const val ENGINEER_CAMP_X = 188f
    const val ENGINEER_CAMP_Z = 136f
    const val ENGINEER_CAMP_HALF_W = 22.0f
    const val ENGINEER_CAMP_HALF_D = 18.0f

    // Anno 1800 Woodland Frontier Scout & Reconnaissance Training Camp ("아노 척후병 훈련소")
    // Anchoring the dry NE Frontier Meadow inside the Aurelia Citadel Wall
    // (east of Grand Imperial Sanctuary, southwest of Emerald Lake).
    const val SCOUT_CAMP_X = 332f
    const val SCOUT_CAMP_Z = -138f
    const val SCOUT_CAMP_HALF_W = 22.0f
    const val SCOUT_CAMP_HALF_D = 18.0f

    // Anno 1800 Grand Half-Timbered Tavern & Beer Garden ("아노 주점")
    // Anchoring the sunlit Northern Royal Civic Boulevard inside the Aurelia Citadel Wall
    // (between Cannon Foundry West Highway and Garment Workshop West Boutique Avenue).
    const val TAVERN_X = 52f
    const val TAVERN_Z = -172f
    const val TAVERN_HALF_W = 19.5f
    const val TAVERN_HALF_D = 15.5f

    // Anno 1800 Royal Archaeologist Academy & Excavation Training Institute ("아노 고고학자 양성소")
    // Anchoring the sunlit East Academic Terrace inside the Aurelia Citadel Wall
    // (south of Glassworks, east of Medical Clinic, connecting directly to the NE Academic Loop).
    const val ARCHAEOLOGY_ACADEMY_X = 210f
    const val ARCHAEOLOGY_ACADEMY_Z = -44f
    const val ARCHAEOLOGY_ACADEMY_HALF_W = 22.0f
    const val ARCHAEOLOGY_ACADEMY_HALF_D = 18.0f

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

    private val tradingPostSiteCache = ModeCached { computeSouthRiverWestBankPose(TRADING_POST_RIVER_T) }
    private val harborSiteCache = ModeCached { computeSouthRiverWestBankPose(HARBOR_RIVER_T) }
    private val shipyardSiteCache = ModeCached { computeSouthRiverWestBankPose(SHIPYARD_RIVER_T) }
    val tradingPostSite: RiverfrontSitePose get() = tradingPostSiteCache.get()
    val harborSite: RiverfrontSitePose get() = harborSiteCache.get()
    val shipyardSite: RiverfrontSitePose get() = shipyardSiteCache.get()

    fun isNearHarborOrShipyard(x: Float, z: Float, extraPad: Float = 0f): Boolean {
        if (!hasLockedCentralVillage) return false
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
        var bestX: Float
        var bestZ: Float
        if (isFourContinentsMode) {
            // Anchor coastal facilities along NW Capital Continent's sunlit beaches facing the Crossroads & Straits
            val c = FourContinentsSpec.NW
            val shorePt = FourContinentsSpec.pointRelativeToCoast(c, angleRad, offsetInland = 180f)
            bestX = shorePt[0]
            bestZ = shorePt[1]
            var inlandDist = 180f
            while (inlandDist < 5_800f) {
                val pt = FourContinentsSpec.pointRelativeToCoast(c, angleRad, offsetInland = inlandDist)
                val px = pt[0]
                val pz = pt[1]
                val m = continentMask(px, pz)
                val s = sampleTerrain(px, pz)
                if (m >= inlandMask && s.waterDepth <= 0f && s.height >= 1.4f && !isNearAnyExpandedRiver(px, pz, 110f)) {
                    bestX = px
                    bestZ = pz
                    break
                }
                inlandDist += 44f
            }
        } else if (isDonutContinentMode) {
            // Circular inner sea sits at center (r < INNER_SEA_RADIUS) and the ultra-large donut landmass rings it outward:
            // march radially OUTWARD from the inner sea edge until we reach the sunlit coastal terrace!
            var siteR = DonutContinentSpec.INNER_SEA_RADIUS - 320f
            bestX = dx * (DonutContinentSpec.INNER_SEA_RADIUS + 680f)
            bestZ = dz * (DonutContinentSpec.INNER_SEA_RADIUS + 680f)
            while (siteR < DonutContinentSpec.INNER_SEA_RADIUS + 6800f) {
                val px = dx * siteR
                val pz = dz * siteR
                val m = continentMask(px, pz)
                val s = sampleTerrain(px, pz)
                if (m >= inlandMask && s.waterDepth <= 0f && s.height >= 1.4f && !isNearAnyExpandedRiver(px, pz, 110f)) {
                    bestX = px
                    bestZ = pz
                    break
                }
                siteR += 36f
            }
        } else if (isCentralSeaMode) {
            // Circular inland sea sits at center (r < SEA_RADIUS) and land surrounds it outward:
            // march radially OUTWARD from the inner sea edge until we reach the sunlit coastal terrace!
            var siteR = CentralSeaSpec.SEA_RADIUS - 320f
            bestX = dx * (CentralSeaSpec.SEA_RADIUS + 600f)
            bestZ = dz * (CentralSeaSpec.SEA_RADIUS + 600f)
            while (siteR < CentralSeaSpec.SEA_RADIUS + 6400f) {
                val px = dx * siteR
                val pz = dz * siteR
                val m = continentMask(px, pz)
                val s = sampleTerrain(px, pz)
                if (m >= inlandMask && s.waterDepth <= 0f && s.height >= 1.4f && !isNearAnyExpandedRiver(px, pz, 110f)) {
                    bestX = px
                    bestZ = pz
                    break
                }
                siteR += 32f
            }
        } else {
            // March radially outward from mainland toward the sunlit turquoise ocean shoreline
            val maxR = when (activeMapMode) {
                WorldMapMode.REAL_EARTH -> 110000f
                WorldMapMode.SUPERCONTINENT -> 78000f
                WorldMapMode.CENTRAL_SEA, WorldMapMode.FOUR_CONTINENTS, WorldMapMode.DONUT_CONTINENT -> 9800f
                WorldMapMode.NINE_CONTINENTS -> 7200f
            }
            val marchStep = when (activeMapMode) {
                WorldMapMode.REAL_EARTH -> 160f
                WorldMapMode.SUPERCONTINENT -> 96f
                WorldMapMode.CENTRAL_SEA, WorldMapMode.FOUR_CONTINENTS, WorldMapMode.DONUT_CONTINENT -> 24f
                WorldMapMode.NINE_CONTINENTS -> 16f
            }
            var shoreR = when (activeMapMode) {
                WorldMapMode.REAL_EARTH -> 52000f
                WorldMapMode.SUPERCONTINENT -> 45000f
                WorldMapMode.CENTRAL_SEA, WorldMapMode.FOUR_CONTINENTS, WorldMapMode.DONUT_CONTINENT -> CentralSeaSpec.SEA_RADIUS
                WorldMapMode.NINE_CONTINENTS -> 4200f
            }
            var r = when (activeMapMode) {
                WorldMapMode.REAL_EARTH -> 10000f
                WorldMapMode.SUPERCONTINENT -> 24000f
                WorldMapMode.CENTRAL_SEA, WorldMapMode.FOUR_CONTINENTS, WorldMapMode.DONUT_CONTINENT -> 6400f
                WorldMapMode.NINE_CONTINENTS -> 2400f
            }
            while (r < maxR) {
                val px = dx * r
                val pz = dz * r
                if (continentMask(px, pz) <= 0.015f) {
                    shoreR = r
                    break
                }
                r += marchStep
            }
            // Step gently inland from the ocean edge until we reach the target sunlit coastal terrace
            var siteR = shoreR - 24f
            bestX = dx * siteR
            bestZ = dz * siteR
            var step = 0
            val maxInlandSteps = if (isTemperateUnifiedStyle) 120 else 60
            val inlandStep = if (isTemperateUnifiedStyle) 28f else 14f
            while (step < maxInlandSteps) {
                val px = dx * siteR
                val pz = dz * siteR
                val m = continentMask(px, pz)
                val s = sampleTerrain(px, pz)
                if (m >= inlandMask && s.waterDepth <= 0f && s.height >= 1.4f && !isNearAnyExpandedRiver(px, pz, 90f)) {
                    bestX = px
                    bestZ = pz
                    break
                }
                siteR -= inlandStep
                step++
            }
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

    private val saltPanSiteCache = ModeCached { computeCoastalSitePose(angleRad = 0.86f, inlandMask = 0.055f) }
    private val sugarcaneSiteCache = ModeCached { computeCoastalSitePose(angleRad = 0.79f, inlandMask = 0.115f) }
    val saltPanSite: CoastalSitePose get() = saltPanSiteCache.get()
    val sugarcaneSite: CoastalSitePose get() = sugarcaneSiteCache.get()

    private val sandQuarrySiteCacheByMode = arrayOfNulls<CoastalSitePose>(WorldMapMode.entries.size)
    private val currentSandQuarrySiteCache: CoastalSitePose?
        get() = sandQuarrySiteCacheByMode[activeMapMode.ordinal]

    /** Sunlit golden sandy-beach quarry site on South-Southeast shore ("아노 모래 채굴장"). */
    private val sandQuarrySiteModeCache = ModeCached {
        computeCoastalSitePose(angleRad = 1.24f, inlandMask = 0.052f).also {
            sandQuarrySiteCacheByMode[activeMapMode.ordinal] = it
        }
    }
    val sandQuarrySite: CoastalSitePose get() = sandQuarrySiteModeCache.get()

    /** Sunlit deep coastal ocean sanctuary directly seaward of the SE shore for whales & sharks. */
    private val whaleSeaSiteCache = ModeCached {
        if (!hasLockedCentralVillage) {
            return@ModeCached floatArrayOf(280f, -180f)
        }
        val sp = saltPanSite
        val stepDist = when (activeMapMode) {
            WorldMapMode.REAL_EARTH -> 240f
            WorldMapMode.SUPERCONTINENT -> 180f
            WorldMapMode.CENTRAL_SEA, WorldMapMode.FOUR_CONTINENTS, WorldMapMode.DONUT_CONTINENT -> 80f
            WorldMapMode.NINE_CONTINENTS -> 55f
        }
        for (step in 0..48) {
            val dist = 340f + step * stepDist
            val px = sp.centerX + sp.toSeaX * dist
            val pz = sp.centerZ + sp.toSeaZ * dist
            if (continentMask(px, pz) < -0.24f) {
                return@ModeCached floatArrayOf(px, pz)
            }
        }
        resolveSafeOceanHotspotSpot(sp.centerX, sp.centerZ, sp.toSeaX, sp.toSeaZ, maxMask = -0.20f, extraSeaward = 160f)
    }
    val whaleSeaSite: FloatArray get() = whaleSeaSiteCache.get()

    // =========================================================================
    // OCEAN CONCENTRATION ZONES ("바다 집중 구역") — SPECIES-FOCUSED MARINE HOTSPOTS
    // Whale Sanctuaries, Shark Territories, Orca Hunting Grounds, Manta Ray Lagoons,
    // Golden Tuna Baitball Fishing Grounds & Tropical Reef Swarms across ALL 4 maps!
    // =========================================================================
    private fun resolveSafeOceanHotspotSpot(
        startX: Float,
        startZ: Float,
        dirX: Float,
        dirZ: Float,
        maxMask: Float = -0.18f,
        extraSeaward: Float = 140f
    ): FloatArray {
        val halfW = activeWorldWidth * 0.485f
        val halfD = activeWorldDepth * 0.485f
        fun inBounds(px: Float, pz: Float): Boolean = abs(px) <= halfW && abs(pz) <= halfD

        if (inBounds(startX, startZ) && continentMask(startX, startZ) <= maxMask) {
            return floatArrayOf(startX, startZ)
        }
        val len = max(1e-4f, hypot(dirX, dirZ))
        val dx = dirX / len
        val dz = dirZ / len
        val stepSize = when (activeMapMode) {
            WorldMapMode.REAL_EARTH -> 240f
            WorldMapMode.SUPERCONTINENT -> 180f
            WorldMapMode.CENTRAL_SEA, WorldMapMode.FOUR_CONTINENTS, WorldMapMode.DONUT_CONTINENT -> 95f
            WorldMapMode.NINE_CONTINENTS -> 65f
        }
        for (step in 1..64) {
            val px = startX + dx * (step * stepSize)
            val pz = startZ + dz * (step * stepSize)
            if (!inBounds(px, pz)) break
            if (continentMask(px, pz) <= maxMask) {
                val ex = px + dx * extraSeaward
                val ez = pz + dz * extraSeaward
                return if (inBounds(ex, ez) && continentMask(ex, ez) <= maxMask) {
                    floatArrayOf(ex, ez)
                } else {
                    floatArrayOf(px, pz)
                }
            }
        }
        // Fallback radial search in 8 compass directions
        for (ring in 1..40) {
            val r = ring * stepSize * 1.4f
            for (k in 0 until 8) {
                val a = k * (PI.toFloat() * 0.25f)
                val px = startX + cos(a) * r
                val pz = startZ + sin(a) * r
                if (inBounds(px, pz) && continentMask(px, pz) <= maxMask) {
                    return floatArrayOf(px, pz)
                }
            }
        }
        return whaleSeaSite.copyOf()
    }

    private fun marchOffshoreHotspot(
        angleRad: Float,
        startR: Float,
        maxR: Float,
        stepR: Float,
        maxMask: Float,
        extraSeaward: Float
    ): FloatArray {
        val dx = cos(angleRad)
        val dz = sin(angleRad)
        var r = startR
        while (r < maxR) {
            val px = dx * r
            val pz = dz * r
            if (continentMask(px, pz) <= maxMask) {
                val ex = px + dx * extraSeaward
                val ez = pz + dz * extraSeaward
                return if (continentMask(ex, ez) <= maxMask) floatArrayOf(ex, ez) else floatArrayOf(px, pz)
            }
            r += stepR
        }
        return resolveSafeOceanHotspotSpot(dx * maxR, dz * maxR, dx, dz, maxMask, extraSeaward)
    }

    private val oceanHotspotZonesCache = ModeCached {
        val zones = ArrayList<OceanHotspotZone>(14)
        val ws = whaleSeaSite

        when (activeMapMode) {
            WorldMapMode.DONUT_CONTINENT -> {
                // 10 marine concentration zones spanning BOTH the Inner Circular Sea (5) AND the Surrounding Outer Ocean (5)
                val innerSouthWhale = resolveSafeOceanHotspotSpot(1150f, DonutContinentSpec.INNER_SEA_RADIUS - 2800f, -0.2f, -1f, -0.22f, 180f)
                val innerNwOrca = resolveSafeOceanHotspotSpot(-11_800f, -11_200f, 1f, 1f, -0.28f, 0f)
                val innerSeManta = resolveSafeOceanHotspotSpot(13_400f, 12_200f, -0.7f, -0.7f, -0.22f, 0f)
                val innerEastTropical = resolveSafeOceanHotspotSpot(DonutContinentSpec.INNER_SEA_RADIUS - 2200f, -1400f, -1f, 0f, -0.14f, 80f)
                val outerNorthShark = resolveSafeOceanHotspotSpot(0f, -83_800f, 0f, -1f, -0.26f, 0f)
                val outerEastTuna = resolveSafeOceanHotspotSpot(83_800f, 0f, 1f, 0f, -0.26f, 0f)
                val outerWestBluefin = resolveSafeOceanHotspotSpot(-83_800f, 0f, -1f, 0f, -0.26f, 0f)
                val outerSwWhale = resolveSafeOceanHotspotSpot(-68_000f, 68_000f, -0.7f, 0.7f, -0.28f, 0f)
                val outerNeBluefin = resolveSafeOceanHotspotSpot(68_000f, -68_000f, 0.7f, -0.7f, -0.28f, 0f)

                zones.add(
                    OceanHotspotZone(
                        id = "ocean_zone_whale_hero",
                        type = OceanHotspotType.WHALE_SANCTUARY,
                        nameKo = "도넛 내해 중앙 고래 출몰 구역",
                        subtitleKo = "고래 집중 구역 · 안쪽 원형 바다 중앙 혹등고래·대왕고래 24마리 수면 도약 장관",
                        x = ws[0], z = ws[1], radius = 215f, seed = 9201
                    )
                )
                zones.add(
                    OceanHotspotZone(
                        id = "ocean_zone_whale_inner_south",
                        type = OceanHotspotType.WHALE_SANCTUARY,
                        nameKo = "남부 내해항 고래 출몰 구역",
                        subtitleKo = "고래 집중 구역 · 도넛 남부 왕립 내해항 앞바다 · 혹등고래·대왕고래 20마리 회유",
                        x = innerSouthWhale[0], z = innerSouthWhale[1], radius = 195f, seed = 9202
                    )
                )
                zones.add(
                    OceanHotspotZone(
                        id = "ocean_zone_orca_inner_nw",
                        type = OceanHotspotType.ORCA_HUNTING_GROUNDS,
                        nameKo = "북서 내해 범고래 출몰 구역",
                        subtitleKo = "범고래 집중 구역 · 안쪽 원형 바다 북서 해역 범고래 20마리 편대 사냥",
                        x = innerNwOrca[0], z = innerNwOrca[1], radius = 185f, seed = 9203
                    )
                )
                zones.add(
                    OceanHotspotZone(
                        id = "ocean_zone_manta_inner_se",
                        type = OceanHotspotType.MANTA_RAY_LAGOON,
                        nameKo = "남동 내해 가오리 군무 구역",
                        subtitleKo = "가오리 집중 구역 · 안쪽 원형 바다 남동 옥빛 해역 바다 가오리 44마리 대군무",
                        x = innerSeManta[0], z = innerSeManta[1], radius = 140f, seed = 9204
                    )
                )
                zones.add(
                    OceanHotspotZone(
                        id = "ocean_zone_tropical_inner_east",
                        type = OceanHotspotType.TROPICAL_REEF_SWARM,
                        nameKo = "동부 내해 열대어 군집 구역",
                        subtitleKo = "열대어 집중 구역 · 안쪽 원형 바다 동부 여울 흰동가리·블루탱·나비고기 120마리 군무",
                        x = innerEastTropical[0], z = innerEastTropical[1], radius = 135f, seed = 9205
                    )
                )
                zones.add(
                    OceanHotspotZone(
                        id = "ocean_zone_shark_outer_north",
                        type = OceanHotspotType.SHARK_TERRITORY,
                        nameKo = "북부 외해 상어 출몰 구역",
                        subtitleKo = "상어 집중 구역 · 도넛 바깥 북부 대양 백상아리·청상아리 24마리 집중 순찰",
                        x = outerNorthShark[0], z = outerNorthShark[1], radius = 180f, seed = 9206
                    )
                )
                zones.add(
                    OceanHotspotZone(
                        id = "ocean_zone_tuna_outer_east",
                        type = OceanHotspotType.GOLDEN_TUNA_FISHING_GROUND,
                        nameKo = "동부 외해 황금 어장",
                        subtitleKo = "황금 어장 · 도넛 바깥 동부 대양 황금 참치·만새기·정어리 초대형 어군",
                        x = outerEastTuna[0], z = outerEastTuna[1], radius = 165f, seed = 9207
                    )
                )
                zones.add(
                    OceanHotspotZone(
                        id = "ocean_zone_bluefin_outer_west",
                        type = OceanHotspotType.BLUEFIN_TUNA_ZONE,
                        nameKo = "서부 외해 참다랑어 구역",
                        subtitleKo = "참다랑어 집중 구역 · 도넛 바깥 서부 대양 거대 참다랑어 떼 고속 유영 해역",
                        x = outerWestBluefin[0], z = outerWestBluefin[1], radius = 170f, seed = 9208
                    )
                )
                zones.add(
                    OceanHotspotZone(
                        id = "ocean_zone_whale_outer_sw",
                        type = OceanHotspotType.WHALE_SANCTUARY,
                        nameKo = "남서 외해 대왕고래 회유 구역",
                        subtitleKo = "고래 집중 구역 · 도넛 바깥 남서 심해 대왕고래·혹등고래 22마리 대무리 회유",
                        x = outerSwWhale[0], z = outerSwWhale[1], radius = 210f, seed = 9209
                    )
                )
                zones.add(
                    OceanHotspotZone(
                        id = "ocean_zone_bluefin_outer_ne",
                        type = OceanHotspotType.BLUEFIN_TUNA_ZONE,
                        nameKo = "북동 외해 참다랑어 회유 구역",
                        subtitleKo = "참다랑어 집중 구역 · 도넛 바깥 북동 대양 은빛 참다랑어 초대형 무리 회유",
                        x = outerNeBluefin[0], z = outerNeBluefin[1], radius = 170f, seed = 9210
                    )
                )
            }
            WorldMapMode.FOUR_CONTINENTS -> {
                // 10 rich marine concentration zones across the Central Crossroads Sea, inter-continental straits, and outer oceans
                val nwApproachWhale = resolveSafeOceanHotspotSpot(FourContinentsSpec.SPAWN_X + 3400f, FourContinentsSpec.SPAWN_Z + 2800f, 0.7f, 0.7f, -0.24f, 180f)
                val northStraitOrca = resolveSafeOceanHotspotSpot(0f, -26_500f, 0f, -1f, -0.28f, 0f)
                val southStraitShark = resolveSafeOceanHotspotSpot(0f, 26_500f, 0f, 1f, -0.28f, 0f)
                val westStraitManta = resolveSafeOceanHotspotSpot(-38_500f, 0f, -1f, 0f, -0.24f, 0f)
                val eastStraitTuna = resolveSafeOceanHotspotSpot(38_500f, 0f, 1f, 0f, -0.26f, 0f)
                val outerWestBluefin = resolveSafeOceanHotspotSpot(-78_200f, -14_000f, -1f, 0f, -0.28f, 0f)
                val outerEastBluefin = resolveSafeOceanHotspotSpot(78_200f, 14_000f, 1f, 0f, -0.28f, 0f)
                val outerNorthShark = resolveSafeOceanHotspotSpot(18_500f, -52_200f, 0f, -1f, -0.26f, 0f)
                val outerSouthTropical = resolveSafeOceanHotspotSpot(-18_500f, 52_200f, 0f, 1f, -0.20f, 0f)

                zones.add(
                    OceanHotspotZone(
                        id = "ocean_zone_whale_hero",
                        type = OceanHotspotType.WHALE_SANCTUARY,
                        nameKo = "중앙 교차 해역 고래 출몰 구역",
                        subtitleKo = "고래 집중 구역 · 사대 대륙 중앙 해역 혹등고래·대왕고래 24마리 수면 도약 장관",
                        x = ws[0], z = ws[1], radius = 215f, seed = 9151
                    )
                )
                zones.add(
                    OceanHotspotZone(
                        id = "ocean_zone_whale_nw_harbor",
                        type = OceanHotspotType.WHALE_SANCTUARY,
                        nameKo = "아우렐리아 만 고래 출몰 구역",
                        subtitleKo = "고래 집중 구역 · 북서 대륙 왕립 대항구 앞바다 · 혹등고래·대왕고래 20마리 회유",
                        x = nwApproachWhale[0], z = nwApproachWhale[1], radius = 195f, seed = 9152
                    )
                )
                zones.add(
                    OceanHotspotZone(
                        id = "ocean_zone_orca_north_strait",
                        type = OceanHotspotType.ORCA_HUNTING_GROUNDS,
                        nameKo = "북부 해협 범고래 출몰 구역",
                        subtitleKo = "범고래 집중 구역 · 북서·북동 대륙 사이 해협 범고래 20마리 편대 사냥",
                        x = northStraitOrca[0], z = northStraitOrca[1], radius = 185f, seed = 9153
                    )
                )
                zones.add(
                    OceanHotspotZone(
                        id = "ocean_zone_shark_south_strait",
                        type = OceanHotspotType.SHARK_TERRITORY,
                        nameKo = "남부 해협 상어 출몰 구역",
                        subtitleKo = "상어 집중 구역 · 남서·남동 대륙 해협 백상아리·산호 상어 24마리 집중 순찰",
                        x = southStraitShark[0], z = southStraitShark[1], radius = 175f, seed = 9154
                    )
                )
                zones.add(
                    OceanHotspotZone(
                        id = "ocean_zone_manta_west_strait",
                        type = OceanHotspotType.MANTA_RAY_LAGOON,
                        nameKo = "서부 해협 가오리 군무 구역",
                        subtitleKo = "가오리 집중 구역 · 서부 적도 해협 바다 가오리 44마리 나선형 대군무",
                        x = westStraitManta[0], z = westStraitManta[1], radius = 140f, seed = 9155
                    )
                )
                zones.add(
                    OceanHotspotZone(
                        id = "ocean_zone_tuna_east_strait",
                        type = OceanHotspotType.GOLDEN_TUNA_FISHING_GROUND,
                        nameKo = "동부 해협 황금 어장",
                        subtitleKo = "황금 어장 · 동부 적도 해협 황금 참치·정어리 초대형 어군 집중 해역",
                        x = eastStraitTuna[0], z = eastStraitTuna[1], radius = 165f, seed = 9156
                    )
                )
                zones.add(
                    OceanHotspotZone(
                        id = "ocean_zone_bluefin_outer_west",
                        type = OceanHotspotType.BLUEFIN_TUNA_ZONE,
                        nameKo = "서부 외해 참다랑어 구역",
                        subtitleKo = "참다랑어 집중 구역 · 서부 대양 외해 거대 참다랑어 떼 고속 유영 해역",
                        x = outerWestBluefin[0], z = outerWestBluefin[1], radius = 170f, seed = 9157
                    )
                )
                zones.add(
                    OceanHotspotZone(
                        id = "ocean_zone_bluefin_outer_east",
                        type = OceanHotspotType.BLUEFIN_TUNA_ZONE,
                        nameKo = "동부 외해 참다랑어 구역",
                        subtitleKo = "참다랑어 집중 구역 · 동부 대양 외해 참다랑어 초대형 무리 회유 해역",
                        x = outerEastBluefin[0], z = outerEastBluefin[1], radius = 170f, seed = 9158
                    )
                )
                zones.add(
                    OceanHotspotZone(
                        id = "ocean_zone_shark_outer_north",
                        type = OceanHotspotType.SHARK_TERRITORY,
                        nameKo = "북부 외해 상어 출몰 구역",
                        subtitleKo = "상어 집중 구역 · 북부 외해 심해 백상아리·청상아리 24마리 순찰 해역",
                        x = outerNorthShark[0], z = outerNorthShark[1], radius = 175f, seed = 9159
                    )
                )
                zones.add(
                    OceanHotspotZone(
                        id = "ocean_zone_tropical_outer_south",
                        type = OceanHotspotType.TROPICAL_REEF_SWARM,
                        nameKo = "남부 외해 열대어 군집 구역",
                        subtitleKo = "열대어 집중 구역 · 남부 외해 옥빛 여울 열대 산호어·블루탱·흰동가리 대군무",
                        x = outerSouthTropical[0], z = outerSouthTropical[1], radius = 145f, seed = 9160
                    )
                )
            }
            WorldMapMode.CENTRAL_SEA -> {
                // 8 dedicated marine concentration zones distributed across the 50,400u circular central sea
                val southSpawnWhale = resolveSafeOceanHotspotSpot(1150f, CentralSeaSpec.SEA_RADIUS - 2650f, -0.2f, -1f, -0.24f, 180f)
                val westShark = resolveSafeOceanHotspotSpot(-11200f, 3800f, 1f, 0f, -0.28f, 0f)
                val nwOrca = resolveSafeOceanHotspotSpot(-9600f, -10400f, 1f, 1f, -0.28f, 0f)
                val seManta = resolveSafeOceanHotspotSpot(13200f, 11800f, -0.7f, -0.7f, -0.22f, 0f)
                val neTuna = resolveSafeOceanHotspotSpot(10800f, -10200f, -0.7f, 0.7f, -0.28f, 0f)
                val swWhale = resolveSafeOceanHotspotSpot(-12400f, 12600f, 0.7f, -0.7f, -0.26f, 0f)
                val eastTropical = resolveSafeOceanHotspotSpot(CentralSeaSpec.SEA_RADIUS - 2100f, -1200f, -1f, 0f, -0.14f, 80f)
                val northShark = resolveSafeOceanHotspotSpot(1400f, -14800f, 0f, 1f, -0.28f, 0f)
                val seBluefin = resolveSafeOceanHotspotSpot(7600f, 15200f, -0.4f, -0.9f, -0.26f, 0f)
                val westBluefin = resolveSafeOceanHotspotSpot(-14600f, -4600f, 0.9f, 0.3f, -0.26f, 0f)

                zones.add(
                    OceanHotspotZone(
                        id = "ocean_zone_whale_hero",
                        type = OceanHotspotType.WHALE_SANCTUARY,
                        nameKo = "중앙 내해 고래 출몰 구역",
                        subtitleKo = "고래 집중 구역 · 혹등고래·대왕고래 24마리 집중 서식 · 수면 도약 장관",
                        x = ws[0], z = ws[1], radius = 210f, seed = 9101
                    )
                )
                zones.add(
                    OceanHotspotZone(
                        id = "ocean_zone_whale_south_harbor",
                        type = OceanHotspotType.WHALE_SANCTUARY,
                        nameKo = "남부 내해항 고래 출몰 구역",
                        subtitleKo = "고래 집중 구역 · 남부 왕립 내해항 앞바다 · 혹등고래·대왕고래 20마리 회유",
                        x = southSpawnWhale[0], z = southSpawnWhale[1], radius = 195f, seed = 9102
                    )
                )
                zones.add(
                    OceanHotspotZone(
                        id = "ocean_zone_shark_west",
                        type = OceanHotspotType.SHARK_TERRITORY,
                        nameKo = "서부 심해 상어 출몰 구역",
                        subtitleKo = "상어 집중 구역 · 백상아리·산호 상어 24마리 집중 순찰 · 정어리 먹이 무리",
                        x = westShark[0], z = westShark[1], radius = 175f, seed = 9103
                    )
                )
                zones.add(
                    OceanHotspotZone(
                        id = "ocean_zone_orca_nw",
                        type = OceanHotspotType.ORCA_HUNTING_GROUNDS,
                        nameKo = "북서 내해 범고래 출몰 구역",
                        subtitleKo = "범고래 집중 구역 · 범고래 20마리 편대 사냥 · 참다랑어 추적 해역",
                        x = nwOrca[0], z = nwOrca[1], radius = 185f, seed = 9104
                    )
                )
                zones.add(
                    OceanHotspotZone(
                        id = "ocean_zone_manta_se",
                        type = OceanHotspotType.MANTA_RAY_LAGOON,
                        nameKo = "남동 옥빛 가오리 군무 구역",
                        subtitleKo = "가오리 집중 구역 · 바다 가오리 44마리 나선형 대군무",
                        x = seManta[0], z = seManta[1], radius = 135f, seed = 9105
                    )
                )
                zones.add(
                    OceanHotspotZone(
                        id = "ocean_zone_tuna_ne",
                        type = OceanHotspotType.GOLDEN_TUNA_FISHING_GROUND,
                        nameKo = "북동 내해 황금 어장",
                        subtitleKo = "황금 어장 · 도약하는 참다랑어·만새기·은빛 정어리 130마리 대어군",
                        x = neTuna[0], z = neTuna[1], radius = 145f, seed = 9106
                    )
                )
                zones.add(
                    OceanHotspotZone(
                        id = "ocean_zone_whale_sw",
                        type = OceanHotspotType.WHALE_SANCTUARY,
                        nameKo = "남서 내해 대왕고래 회유 구역",
                        subtitleKo = "고래 집중 구역 · 대왕고래·혹등고래 20마리 대형 무리 회유",
                        x = swWhale[0], z = swWhale[1], radius = 205f, seed = 9107
                    )
                )
                zones.add(
                    OceanHotspotZone(
                        id = "ocean_zone_tropical_east",
                        type = OceanHotspotType.TROPICAL_REEF_SWARM,
                        nameKo = "동부 내해 열대어 대군집 구역",
                        subtitleKo = "열대어 집중 구역 · 흰동가리·블루탱·황금 나비고기·천사어 120마리 군무",
                        x = eastTropical[0], z = eastTropical[1], radius = 120f, seed = 9108
                    )
                )
                zones.add(
                    OceanHotspotZone(
                        id = "ocean_zone_shark_north",
                        type = OceanHotspotType.SHARK_TERRITORY,
                        nameKo = "북부 내해 백상아리 회유 구역",
                        subtitleKo = "상어 집중 구역 · 수면 위 등지느러미 백상아리 22마리 집중 무리",
                        x = northShark[0], z = northShark[1], radius = 170f, seed = 9109
                    )
                )
                zones.add(
                    OceanHotspotZone(
                        id = "ocean_zone_bluefin_hero",
                        type = OceanHotspotType.BLUEFIN_TUNA_ZONE,
                        nameKo = "남동 내해 참다랑어 출몰 구역",
                        subtitleKo = "참다랑어 집중 구역 · 거대 참다랑어 104마리 고속 회유 · 수면 도약 대군집",
                        x = seBluefin[0], z = seBluefin[1], radius = 155f, seed = 9110
                    )
                )
                zones.add(
                    OceanHotspotZone(
                        id = "ocean_zone_bluefin_west",
                        type = OceanHotspotType.BLUEFIN_TUNA_ZONE,
                        nameKo = "서부 내해 참다랑어 회유 구역",
                        subtitleKo = "참다랑어 집중 구역 · 은빛 참다랑어 104마리 대어군 고속 회유",
                        x = westBluefin[0], z = westBluefin[1], radius = 155f, seed = 9111
                    )
                )
            }

            WorldMapMode.SUPERCONTINENT -> {
                val sharkEast = marchOffshoreHotspot(0.32f, 24000f, 84000f, 160f, -0.24f, 340f)
                val mantaSouth = marchOffshoreHotspot(1.78f, 24000f, 84000f, 160f, -0.14f, 220f)
                val tunaSw = marchOffshoreHotspot(2.68f, 24000f, 84000f, 160f, -0.22f, 300f)
                val orcaNw = marchOffshoreHotspot(3.92f, 24000f, 84000f, 160f, -0.25f, 380f)
                val whaleNorth = marchOffshoreHotspot(4.85f, 24000f, 84000f, 160f, -0.26f, 420f)
                val sharkNe = marchOffshoreHotspot(5.68f, 24000f, 84000f, 160f, -0.24f, 340f)
                val tropicalSe = marchOffshoreHotspot(1.18f, 24000f, 84000f, 160f, -0.12f, 180f)
                val bluefinSe = marchOffshoreHotspot(0.82f, 24000f, 84000f, 160f, -0.22f, 300f)
                val bluefinWest = marchOffshoreHotspot(3.32f, 24000f, 84000f, 160f, -0.22f, 300f)

                zones.add(
                    OceanHotspotZone(
                        id = "ocean_zone_whale_hero",
                        type = OceanHotspotType.WHALE_SANCTUARY,
                        nameKo = "남동 외해 고래 출몰 구역",
                        subtitleKo = "고래 집중 구역 · 혹등고래·대왕고래 24마리 집중 서식 · 수면 도약 장관",
                        x = ws[0], z = ws[1], radius = 210f, seed = 9201
                    )
                )
                zones.add(
                    OceanHotspotZone(
                        id = "ocean_zone_shark_hero",
                        type = OceanHotspotType.SHARK_TERRITORY,
                        nameKo = "동해안 백상아리 출몰 구역",
                        subtitleKo = "상어 집중 구역 · 백상아리·산호 상어 24마리 집중 순찰 · 정어리 어군",
                        x = sharkEast[0], z = sharkEast[1], radius = 175f, seed = 9202
                    )
                )
                zones.add(
                    OceanHotspotZone(
                        id = "ocean_zone_manta_hero",
                        type = OceanHotspotType.MANTA_RAY_LAGOON,
                        nameKo = "남해 바다 가오리 군무 구역",
                        subtitleKo = "가오리 집중 구역 · 바다 가오리 44마리 나선형 대군무",
                        x = mantaSouth[0], z = mantaSouth[1], radius = 135f, seed = 9203
                    )
                )
                zones.add(
                    OceanHotspotZone(
                        id = "ocean_zone_tuna_hero",
                        type = OceanHotspotType.GOLDEN_TUNA_FISHING_GROUND,
                        nameKo = "남서 해역 황금 어장",
                        subtitleKo = "황금 어장 · 도약하는 참다랑어·만새기·정어리 130마리 대어군",
                        x = tunaSw[0], z = tunaSw[1], radius = 145f, seed = 9204
                    )
                )
                zones.add(
                    OceanHotspotZone(
                        id = "ocean_zone_orca_nw",
                        type = OceanHotspotType.ORCA_HUNTING_GROUNDS,
                        nameKo = "북서 한류 범고래 출몰 구역",
                        subtitleKo = "범고래 집중 구역 · 범고래 20마리 편대 사냥 해역",
                        x = orcaNw[0], z = orcaNw[1], radius = 185f, seed = 9205
                    )
                )
                zones.add(
                    OceanHotspotZone(
                        id = "ocean_zone_whale_north",
                        type = OceanHotspotType.WHALE_SANCTUARY,
                        nameKo = "북해 대왕고래 회유 구역",
                        subtitleKo = "고래 집중 구역 · 대왕고래·혹등고래 22마리 대군 회유",
                        x = whaleNorth[0], z = whaleNorth[1], radius = 205f, seed = 9206
                    )
                )
                zones.add(
                    OceanHotspotZone(
                        id = "ocean_zone_shark_ne",
                        type = OceanHotspotType.SHARK_TERRITORY,
                        nameKo = "북동 외해 상어 출몰 구역",
                        subtitleKo = "상어 집중 구역 · 백상아리·산호 상어 22마리 순찰 해역",
                        x = sharkNe[0], z = sharkNe[1], radius = 175f, seed = 9207
                    )
                )
                zones.add(
                    OceanHotspotZone(
                        id = "ocean_zone_tropical_se",
                        type = OceanHotspotType.TROPICAL_REEF_SWARM,
                        nameKo = "남동 산호 열대어 대군집 구역",
                        subtitleKo = "열대어 집중 구역 · 흰동가리·블루탱·나비고기 120마리 대군무",
                        x = tropicalSe[0], z = tropicalSe[1], radius = 120f, seed = 9208
                    )
                )
                zones.add(
                    OceanHotspotZone(
                        id = "ocean_zone_bluefin_hero",
                        type = OceanHotspotType.BLUEFIN_TUNA_ZONE,
                        nameKo = "남동 해류 참다랑어 출몰 구역",
                        subtitleKo = "참다랑어 집중 구역 · 거대 참다랑어 104마리 고속 회유 · 수면 도약 장관",
                        x = bluefinSe[0], z = bluefinSe[1], radius = 155f, seed = 9209
                    )
                )
                zones.add(
                    OceanHotspotZone(
                        id = "ocean_zone_bluefin_west",
                        type = OceanHotspotType.BLUEFIN_TUNA_ZONE,
                        nameKo = "서해 참다랑어 대어군 구역",
                        subtitleKo = "참다랑어 집중 구역 · 서부 외해 참다랑어 104마리 대규모 회유 무리",
                        x = bluefinWest[0], z = bluefinWest[1], radius = 155f, seed = 9210
                    )
                )
            }

            WorldMapMode.REAL_EARTH -> {
                val pKoreaWhale = resolveSafeOceanHotspotSpot(RealEarthSpec.lonToX(132.5f), RealEarthSpec.latToZ(37.2f), 1f, 0.2f, -0.20f, 180f)
                val pNorthPacOrca = resolveSafeOceanHotspotSpot(RealEarthSpec.lonToX(-158f), RealEarthSpec.latToZ(52f), 0f, -1f, -0.24f, 180f)
                val pAustraliaShark = resolveSafeOceanHotspotSpot(RealEarthSpec.lonToX(136f), RealEarthSpec.latToZ(-38f), 0f, 1f, -0.24f, 180f)
                val pMaldivesManta = resolveSafeOceanHotspotSpot(RealEarthSpec.lonToX(73f), RealEarthSpec.latToZ(3.5f), 0f, 1f, -0.20f, 140f)
                val pNorthAtlTuna = resolveSafeOceanHotspotSpot(RealEarthSpec.lonToX(-40f), RealEarthSpec.latToZ(42f), 0f, 0f, -0.24f, 140f)
                val pAntarcticWhale = resolveSafeOceanHotspotSpot(RealEarthSpec.lonToX(10f), RealEarthSpec.latToZ(-62f), 0f, -1f, -0.24f, 180f)
                val pCaribbeanTropical = resolveSafeOceanHotspotSpot(RealEarthSpec.lonToX(-76f), RealEarthSpec.latToZ(17.5f), 0.5f, 0.5f, -0.15f, 120f)
                val pSouthAfricaShark = resolveSafeOceanHotspotSpot(RealEarthSpec.lonToX(18f), RealEarthSpec.latToZ(-37.5f), 0f, 1f, -0.24f, 180f)
                val pCentralPacWhale = resolveSafeOceanHotspotSpot(RealEarthSpec.lonToX(-156f), RealEarthSpec.latToZ(19f), -0.5f, 0.5f, -0.24f, 180f)
                val pJapanBluefin = resolveSafeOceanHotspotSpot(RealEarthSpec.lonToX(145f), RealEarthSpec.latToZ(32f), 0.7f, 0.4f, -0.22f, 140f)
                val pAzoresBluefin = resolveSafeOceanHotspotSpot(RealEarthSpec.lonToX(-28f), RealEarthSpec.latToZ(35f), 0f, 0f, -0.22f, 140f)

                zones.add(
                    OceanHotspotZone(
                        id = "ocean_zone_whale_hero",
                        type = OceanHotspotType.WHALE_SANCTUARY,
                        nameKo = "아노 연안 고래 출몰 구역",
                        subtitleKo = "고래 집중 구역 · 혹등고래·대왕고래 24마리 집중 서식 · 수면 도약 장관",
                        x = ws[0], z = ws[1], radius = 210f, seed = 9301
                    )
                )
                zones.add(
                    OceanHotspotZone(
                        id = "ocean_zone_whale_east_sea",
                        type = OceanHotspotType.WHALE_SANCTUARY,
                        nameKo = "동해·태평양 고래 출몰 구역",
                        subtitleKo = "고래 집중 구역 · 한반도 동해 심해 · 혹등고래·대왕고래 22마리 회유",
                        x = pKoreaWhale[0], z = pKoreaWhale[1], radius = 205f, seed = 9302
                    )
                )
                zones.add(
                    OceanHotspotZone(
                        id = "ocean_zone_orca_north_pac",
                        type = OceanHotspotType.ORCA_HUNTING_GROUNDS,
                        nameKo = "북태평양 범고래 출몰 구역",
                        subtitleKo = "범고래 집중 구역 · 알래스카·북태평양 범고래 20마리 편대 사냥",
                        x = pNorthPacOrca[0], z = pNorthPacOrca[1], radius = 185f, seed = 9303
                    )
                )
                zones.add(
                    OceanHotspotZone(
                        id = "ocean_zone_shark_australia",
                        type = OceanHotspotType.SHARK_TERRITORY,
                        nameKo = "호주 남해 백상아리 출몰 구역",
                        subtitleKo = "상어 집중 구역 · 백상아리 24마리 집중 출몰 · 남대양 포식자 해역",
                        x = pAustraliaShark[0], z = pAustraliaShark[1], radius = 175f, seed = 9304
                    )
                )
                zones.add(
                    OceanHotspotZone(
                        id = "ocean_zone_manta_indian",
                        type = OceanHotspotType.MANTA_RAY_LAGOON,
                        nameKo = "인도양 몰디브 가오리 군무 구역",
                        subtitleKo = "가오리 집중 구역 · 바다 가오리 46마리 우아한 대군무",
                        x = pMaldivesManta[0], z = pMaldivesManta[1], radius = 140f, seed = 9305
                    )
                )
                zones.add(
                    OceanHotspotZone(
                        id = "ocean_zone_tuna_atlantic",
                        type = OceanHotspotType.GOLDEN_TUNA_FISHING_GROUND,
                        nameKo = "북대서양 황금 어장",
                        subtitleKo = "황금 어장 · 북대서양 참다랑어·만새기·은빛 정어리 135마리 대어군",
                        x = pNorthAtlTuna[0], z = pNorthAtlTuna[1], radius = 150f, seed = 9306
                    )
                )
                zones.add(
                    OceanHotspotZone(
                        id = "ocean_zone_whale_antarctic",
                        type = OceanHotspotType.WHALE_SANCTUARY,
                        nameKo = "남극해 대왕고래 출몰 구역",
                        subtitleKo = "고래 집중 구역 · 대왕고래·혹등고래 24마리 극지 대집결",
                        x = pAntarcticWhale[0], z = pAntarcticWhale[1], radius = 215f, seed = 9307
                    )
                )
                zones.add(
                    OceanHotspotZone(
                        id = "ocean_zone_tropical_caribbean",
                        type = OceanHotspotType.TROPICAL_REEF_SWARM,
                        nameKo = "카리브해 열대어 대군집 구역",
                        subtitleKo = "열대어 집중 구역 · 흰동가리·블루탱·황금 나비고기 125마리 군무",
                        x = pCaribbeanTropical[0], z = pCaribbeanTropical[1], radius = 125f, seed = 9308
                    )
                )
                zones.add(
                    OceanHotspotZone(
                        id = "ocean_zone_shark_cape",
                        type = OceanHotspotType.SHARK_TERRITORY,
                        nameKo = "희망봉 상어 출몰 구역",
                        subtitleKo = "상어 집중 구역 · 대서양·인도양 교차점 백상아리·산호 상어 22마리",
                        x = pSouthAfricaShark[0], z = pSouthAfricaShark[1], radius = 175f, seed = 9309
                    )
                )
                zones.add(
                    OceanHotspotZone(
                        id = "ocean_zone_whale_hawaii",
                        type = OceanHotspotType.WHALE_SANCTUARY,
                        nameKo = "중앙 태평양 혹등고래 번식 구역",
                        subtitleKo = "고래 집중 구역 · 태평양 한복판 혹등고래 22마리 수면 도약 군무",
                        x = pCentralPacWhale[0], z = pCentralPacWhale[1], radius = 205f, seed = 9310
                    )
                )
                zones.add(
                    OceanHotspotZone(
                        id = "ocean_zone_bluefin_hero",
                        type = OceanHotspotType.BLUEFIN_TUNA_ZONE,
                        nameKo = "태평양 쿠로시오 참다랑어 구역",
                        subtitleKo = "참다랑어 집중 구역 · 쿠로시오 해류 거대 참다랑어 104마리 고속 회유",
                        x = pJapanBluefin[0], z = pJapanBluefin[1], radius = 155f, seed = 9311
                    )
                )
                zones.add(
                    OceanHotspotZone(
                        id = "ocean_zone_bluefin_atlantic",
                        type = OceanHotspotType.BLUEFIN_TUNA_ZONE,
                        nameKo = "대서양 아조레스 참다랑어 구역",
                        subtitleKo = "참다랑어 집중 구역 · 대서양 참다랑어 104마리 수면 도약 대군집",
                        x = pAzoresBluefin[0], z = pAzoresBluefin[1], radius = 155f, seed = 9312
                    )
                )
            }

            WorldMapMode.NINE_CONTINENTS -> {
                // 4 easily accessible Aurelia offshore concentration zones + 8 grand outer ocean zones!
                val sharkHero = marchOffshoreHotspot(-0.34f, 2600f, 11800f, 64f, -0.20f, 260f)
                val mantaHero = marchOffshoreHotspot(2.26f, 2400f, 11800f, 60f, -0.11f, 150f)
                val tunaHero = marchOffshoreHotspot(4.18f, 2500f, 11800f, 64f, -0.20f, 230f)
                val bluefinHero = marchOffshoreHotspot(1.62f, 2500f, 11800f, 64f, -0.20f, 240f)

                val orcaNordheim = resolveSafeOceanHotspotSpot(-12400f + NORDHEIM_DX, -10800f + NORDHEIM_DZ, 0.7f, 0.7f, -0.22f, 140f)
                val whaleValeria = resolveSafeOceanHotspotSpot(0f + VALERIA_DX, -9400f + VALERIA_DZ, 0f, 1f, -0.22f, 150f)
                val tropicalPelagia = resolveSafeOceanHotspotSpot(PELAGIA_X + 760f, PELAGIA_Z - 420f, 0.8f, -0.6f, -0.10f, 90f)
                val sharkSaharania = resolveSafeOceanHotspotSpot(-10200f + SAHARANIA_DX, 13200f + SAHARANIA_DZ, 0.7f, -0.7f, -0.22f, 140f)
                val mantaVerdantia = resolveSafeOceanHotspotSpot(14800f + VERDANTIA_DX, 7600f + VERDANTIA_DZ, -0.6f, -0.8f, -0.12f, 110f)
                val whaleEldoria = resolveSafeOceanHotspotSpot(22600f + ELDORIA_DX, 200f + ELDORIA_DZ, 1f, 0f, -0.22f, 150f)
                val tunaSylvania = resolveSafeOceanHotspotSpot(0f + SYLVANIA_DX, 8400f + SYLVANIA_DZ, 0f, -1f, -0.22f, 140f)
                val orcaAvalon = resolveSafeOceanHotspotSpot(-16800f + AVALON_DX, 3000f + AVALON_DZ, 0.8f, 0.6f, -0.22f, 150f)
                val bluefinSolaris = resolveSafeOceanHotspotSpot(12800f + SOLARIS_DX, -7600f + SOLARIS_DZ, -0.6f, 0.8f, -0.22f, 140f)

                zones.add(
                    OceanHotspotZone(
                        id = "ocean_zone_whale_hero",
                        type = OceanHotspotType.WHALE_SANCTUARY,
                        nameKo = "아우렐리아 고래 출몰 구역",
                        subtitleKo = "고래 집중 구역 · 혹등고래·대왕고래 24마리 집중 서식 · 수면 도약 장관",
                        x = ws[0], z = ws[1], radius = 210f, seed = 9401
                    )
                )
                zones.add(
                    OceanHotspotZone(
                        id = "ocean_zone_shark_hero",
                        type = OceanHotspotType.SHARK_TERRITORY,
                        nameKo = "동부 해협 상어 출몰 구역",
                        subtitleKo = "상어 집중 구역 · 백상아리·산호 상어 24마리 집중 순찰 · 정어리 어군",
                        x = sharkHero[0], z = sharkHero[1], radius = 175f, seed = 9402
                    )
                )
                zones.add(
                    OceanHotspotZone(
                        id = "ocean_zone_manta_hero",
                        type = OceanHotspotType.MANTA_RAY_LAGOON,
                        nameKo = "남서 만 바다 가오리 군무 구역",
                        subtitleKo = "가오리 집중 구역 · 바다 가오리 44마리 나선형 대군무",
                        x = mantaHero[0], z = mantaHero[1], radius = 135f, seed = 9403
                    )
                )
                zones.add(
                    OceanHotspotZone(
                        id = "ocean_zone_tuna_hero",
                        type = OceanHotspotType.GOLDEN_TUNA_FISHING_GROUND,
                        nameKo = "북서 해역 황금 어장",
                        subtitleKo = "황금 어장 · 도약하는 참다랑어·만새기·은빛 정어리 130마리 대어군",
                        x = tunaHero[0], z = tunaHero[1], radius = 145f, seed = 9404
                    )
                )
                zones.add(
                    OceanHotspotZone(
                        id = "ocean_zone_orca_nordheim",
                        type = OceanHotspotType.ORCA_HUNTING_GROUNDS,
                        nameKo = "노르드하임 범고래 출몰 구역",
                        subtitleKo = "범고래 집중 구역 · 빙하 피오르드 해역 · 범고래 20마리 편대 사냥",
                        x = orcaNordheim[0], z = orcaNordheim[1], radius = 185f, seed = 9405
                    )
                )
                zones.add(
                    OceanHotspotZone(
                        id = "ocean_zone_whale_valeria",
                        type = OceanHotspotType.WHALE_SANCTUARY,
                        nameKo = "발레리아 북해 고래 회유 구역",
                        subtitleKo = "고래 집중 구역 · 대왕고래·혹등고래 22마리 대군 회유",
                        x = whaleValeria[0], z = whaleValeria[1], radius = 205f, seed = 9406
                    )
                )
                zones.add(
                    OceanHotspotZone(
                        id = "ocean_zone_tropical_pelagia",
                        type = OceanHotspotType.TROPICAL_REEF_SWARM,
                        nameKo = "펠라기아 열대어 대군집 구역",
                        subtitleKo = "열대어 집중 구역 · 산호 환초 흰동가리·블루탱·나비고기 125마리 군무",
                        x = tropicalPelagia[0], z = tropicalPelagia[1], radius = 125f, seed = 9407
                    )
                )
                zones.add(
                    OceanHotspotZone(
                        id = "ocean_zone_shark_saharania",
                        type = OceanHotspotType.SHARK_TERRITORY,
                        nameKo = "사하라니아 남해 상어 출몰 구역",
                        subtitleKo = "상어 집중 구역 · 백상아리·산호 상어 22마리 집중 순찰",
                        x = sharkSaharania[0], z = sharkSaharania[1], radius = 175f, seed = 9408
                    )
                )
                zones.add(
                    OceanHotspotZone(
                        id = "ocean_zone_manta_verdantia",
                        type = OceanHotspotType.MANTA_RAY_LAGOON,
                        nameKo = "베르단티아 가오리 군무 구역",
                        subtitleKo = "가오리 집중 구역 · 에메랄드 열대 만 바다 가오리 42마리 군무",
                        x = mantaVerdantia[0], z = mantaVerdantia[1], radius = 135f, seed = 9409
                    )
                )
                zones.add(
                    OceanHotspotZone(
                        id = "ocean_zone_whale_eldoria",
                        type = OceanHotspotType.WHALE_SANCTUARY,
                        nameKo = "엘도리아 외해 고래 출몰 구역",
                        subtitleKo = "고래 집중 구역 · 혹등고래·대왕고래 20마리 수면 도약 무리",
                        x = whaleEldoria[0], z = whaleEldoria[1], radius = 200f, seed = 9410
                    )
                )
                zones.add(
                    OceanHotspotZone(
                        id = "ocean_zone_tuna_sylvania",
                        type = OceanHotspotType.GOLDEN_TUNA_FISHING_GROUND,
                        nameKo = "실바니아 남해 황금 어장",
                        subtitleKo = "황금 어장 · 참다랑어·만새기·정어리 125마리 대군집",
                        x = tunaSylvania[0], z = tunaSylvania[1], radius = 145f, seed = 9411
                    )
                )
                zones.add(
                    OceanHotspotZone(
                        id = "ocean_zone_orca_avalon",
                        type = OceanHotspotType.ORCA_HUNTING_GROUNDS,
                        nameKo = "아발론 서해 범고래 출몰 구역",
                        subtitleKo = "범고래 집중 구역 · 서부 해협 범고래 18마리 사냥 편대",
                        x = orcaAvalon[0], z = orcaAvalon[1], radius = 185f, seed = 9412
                    )
                )
                zones.add(
                    OceanHotspotZone(
                        id = "ocean_zone_bluefin_hero",
                        type = OceanHotspotType.BLUEFIN_TUNA_ZONE,
                        nameKo = "아우렐리아 남해 참다랑어 구역",
                        subtitleKo = "참다랑어 집중 구역 · 거대 참다랑어 104마리 고속 회유 · 수면 도약 장관",
                        x = bluefinHero[0], z = bluefinHero[1], radius = 155f, seed = 9413
                    )
                )
                zones.add(
                    OceanHotspotZone(
                        id = "ocean_zone_bluefin_solaris",
                        type = OceanHotspotType.BLUEFIN_TUNA_ZONE,
                        nameKo = "솔라리스 남해 참다랑어 구역",
                        subtitleKo = "참다랑어 집중 구역 · 솔라리스 해협 참다랑어 104마리 대규모 회유 무리",
                        x = bluefinSolaris[0], z = bluefinSolaris[1], radius = 155f, seed = 9414
                    )
                )
            }
        }
        zones
    }
    val oceanHotspotZones: List<OceanHotspotZone> get() = oceanHotspotZonesCache.get()

    /** Finds the nearest Ocean Concentration Zone covering world point (x, z), if any. */
    fun findOceanHotspotAt(x: Float, z: Float, extraRadius: Float = 150f): OceanHotspotZone? {
        var best: OceanHotspotZone? = null
        var bestD2 = Float.MAX_VALUE
        for (hz in oceanHotspotZones) {
            val dx = x - hz.x
            val dz = z - hz.z
            val maxR = hz.radius + extraRadius
            val d2 = dx * dx + dz * dz
            if (d2 <= maxR * maxR && d2 < bestD2) {
                bestD2 = d2
                best = hz
            }
        }
        return best
    }

    // =========================================================================
    // FRESHWATER CONCENTRATION ZONES ("민물 집중 구역") — 10 ZONES PER MAP MODE
    // Anchored strictly to real Lakes & Inland Rivers across ALL 4 Map Modes:
    //   • KOI_SANCTUARY       ("비단잉어 구역")
    //   • SALMON_RUN          ("강 연어 회유")
    //   • STURGEON_DEEP       ("철갑상어 구역")
    //   • TROUT_RAPIDS        ("무지개 송어 구역")
    //   • MANDARIN_PERCH_HAVEN("황금 쏘가리 구역")
    // =========================================================================
    private val freshwaterHotspotZonesCache = ModeCached {
        val zones = ArrayList<FreshwaterHotspotZone>(10)
        val lakes = expandedLakes
        val rivers = expandedRivers
        val sandbars = riverSandbarSites
        val usedLakeIds = HashSet<String>()
        val usedRiverIds = HashSet<String>()

        fun isClearOfSandbarsAndZones(px: Float, pz: Float): Boolean {
            for (sb in sandbars) {
                if (abs(px - sb.x) <= sb.boundR + 20f && abs(pz - sb.z) <= sb.boundR + 20f && sb.organicNormDist(px, pz) < 1.25f) {
                    return false
                }
            }
            for (ez in zones) {
                val dx = px - ez.x
                val dz = pz - ez.z
                if (dx * dx + dz * dz < 180f * 180f) return false
            }
            return true
        }

        fun pickLake(preferIdx: Int): ExpandedLakeSpec? {
            if (lakes.isEmpty()) return null
            for (offset in lakes.indices) {
                val cand = lakes[(preferIdx + offset) % lakes.size]
                if (cand.id !in usedLakeIds && continentMask(cand.x, cand.z) > 0.02f) {
                    usedLakeIds.add(cand.id)
                    return cand
                }
            }
            return null
        }

        fun addLakeZone(id: String, type: FreshwaterHotspotType, preferIdx: Int, seed: Int, suffixKo: String, subtitleKo: String) {
            val lake = pickLake(preferIdx) ?: return
            val rad = (minOf(lake.rx, lake.rz) * 0.62f).coerceIn(52f, 132f)
            zones.add(
                FreshwaterHotspotZone(
                    id = id,
                    type = type,
                    nameKo = "${lake.nameKo} $suffixKo",
                    subtitleKo = subtitleKo,
                    x = lake.x,
                    z = lake.z,
                    waterY = lake.waterY,
                    radius = rad,
                    seed = seed
                )
            )
        }

        fun addRiverZone(id: String, type: FreshwaterHotspotType, preferIdx: Int, seed: Int, suffixKo: String, subtitleKo: String) {
            if (rivers.isEmpty()) return
            val candidateTs = floatArrayOf(0.42f, 0.34f, 0.50f, 0.26f, 0.58f, 0.20f, 0.64f, 0.15f)
            for (offset in rivers.indices) {
                val river = rivers[(preferIdx + offset) % rivers.size]
                if (river.id in usedRiverIds) continue
                for (t in candidateTs) {
                    val rx = river.pointXAt(t)
                    val rz = river.pointZAt(t)
                    if (continentMask(rx, rz) <= 0.05f) continue
                    if (hasLockedCentralVillage && isNearHarborOrShipyard(rx, rz, 115f)) continue
                    if (!isClearOfSandbarsAndZones(rx, rz)) continue
                    val wy = river.waterYAtT(t)
                    val rad = (river.effectiveHalfWidthAt(t) * 0.72f).coerceIn(28f, 64f)
                    usedRiverIds.add(river.id)
                    zones.add(
                        FreshwaterHotspotZone(
                            id = id,
                            type = type,
                            nameKo = "${river.nameKo} $suffixKo",
                            subtitleKo = subtitleKo,
                            x = rx,
                            z = rz,
                            waterY = wy,
                            radius = rad,
                            seed = seed
                        )
                    )
                    return
                }
            }
        }

        // 1. KOI SANCTUARY #1 (Hero Emerald Lake right beside the village, or primary lake when no locked village)
        if (hasLockedCentralVillage) {
            zones.add(
                FreshwaterHotspotZone(
                    id = "fresh_zone_koi_hero",
                    type = FreshwaterHotspotType.KOI_SANCTUARY,
                    nameKo = "에메랄드 호수 비단잉어 구역",
                    subtitleKo = "민물 집중 구역 · 홍백·황금 비단잉어·황금 붕어 84마리 화려한 군무",
                    x = LAKE_X - 4f,
                    z = LAKE_Z + 2f,
                    waterY = lakeWaterY,
                    radius = 44f,
                    seed = 9501
                )
            )
        } else {
            addLakeZone(
                id = "fresh_zone_koi_hero",
                type = FreshwaterHotspotType.KOI_SANCTUARY,
                preferIdx = 0,
                seed = 9501,
                suffixKo = "비단잉어 구역",
                subtitleKo = "민물 집중 구역 · 홍백·황금 비단잉어·황금 붕어 84마리 화려한 군무"
            )
        }

        // 2. Four additional curated lake concentration zones (covering Koi #2, Sturgeon #1, Trout #1, Mandarin Perch #1)
        val lakeStride = max(1, lakes.size / 5)
        addLakeZone(
            id = "fresh_zone_sturgeon_lake",
            type = FreshwaterHotspotType.STURGEON_DEEP,
            preferIdx = 1,
            seed = 9502,
            suffixKo = "철갑상어 구역",
            subtitleKo = "민물 집중 구역 · 거대 민물 철갑상어 28마리 심수층 유영 장관"
        )
        addLakeZone(
            id = "fresh_zone_trout_lake",
            type = FreshwaterHotspotType.TROUT_RAPIDS,
            preferIdx = 2,
            seed = 9503,
            suffixKo = "무지개 송어 구역",
            subtitleKo = "민물 집중 구역 · 은빛 무지개 송어·피라미 84마리 수면 도약 군집"
        )
        addLakeZone(
            id = "fresh_zone_perch_lake",
            type = FreshwaterHotspotType.MANDARIN_PERCH_HAVEN,
            preferIdx = 3,
            seed = 9504,
            suffixKo = "황금 쏘가리 구역",
            subtitleKo = "민물 집중 구역 · 황금 쏘가리·민물 농어 78마리 집중 서식지"
        )
        addLakeZone(
            id = "fresh_zone_koi_outer",
            type = FreshwaterHotspotType.KOI_SANCTUARY,
            preferIdx = (lakeStride * 4).coerceAtLeast(4),
            seed = 9505,
            suffixKo = "비단잉어 구역",
            subtitleKo = "민물 집중 구역 · 오색 비단잉어·황금 붕어 84마리 고요한 호반 군집"
        )

        // 3. Five curated river concentration zones (covering Salmon Run #1 & #2, Sturgeon #2, Trout #2, Mandarin Perch #2)
        val riverStride = max(1, rivers.size / 5)
        addRiverZone(
            id = "fresh_zone_salmon_hero",
            type = FreshwaterHotspotType.SALMON_RUN,
            preferIdx = 0,
            seed = 9506,
            suffixKo = "강 연어 회유 구역",
            subtitleKo = "민물 집중 구역 · 물살을 거슬러 도약하는 강 연어 88마리 대회유"
        )
        addRiverZone(
            id = "fresh_zone_trout_river",
            type = FreshwaterHotspotType.TROUT_RAPIDS,
            preferIdx = 1,
            seed = 9507,
            suffixKo = "무지개 송어 여울 구역",
            subtitleKo = "민물 집중 구역 · 청정 강 여울 무지개 송어·은빛 피라미 84마리 군무"
        )
        addRiverZone(
            id = "fresh_zone_sturgeon_river",
            type = FreshwaterHotspotType.STURGEON_DEEP,
            preferIdx = 2,
            seed = 9508,
            suffixKo = "대하천 철갑상어 구역",
            subtitleKo = "민물 집중 구역 · 깊은 강바닥 거대 민물 철갑상어 28마리 집결지"
        )
        addRiverZone(
            id = "fresh_zone_perch_river",
            type = FreshwaterHotspotType.MANDARIN_PERCH_HAVEN,
            preferIdx = 3,
            seed = 9509,
            suffixKo = "황금 쏘가리 여울 구역",
            subtitleKo = "민물 집중 구역 · 강물 바위틈 황금 쏘가리·민물 농어 78마리 집중 출몰"
        )
        addRiverZone(
            id = "fresh_zone_salmon_outer",
            type = FreshwaterHotspotType.SALMON_RUN,
            preferIdx = (riverStride * 4).coerceAtLeast(4),
            seed = 9510,
            suffixKo = "강 연어 산란 회유 구역",
            subtitleKo = "민물 집중 구역 · 붉은 강 연어 88마리 역류 도약 대행렬"
        )

        zones
    }
    val freshwaterHotspotZones: List<FreshwaterHotspotZone> get() = freshwaterHotspotZonesCache.get()

    /** Finds the nearest Freshwater Concentration Zone covering world point (x, z), if any. */
    fun findFreshwaterHotspotAt(x: Float, z: Float, extraRadius: Float = 85f): FreshwaterHotspotZone? {
        var best: FreshwaterHotspotZone? = null
        var bestD2 = Float.MAX_VALUE
        for (fz in freshwaterHotspotZones) {
            val dx = x - fz.x
            val dz = z - fz.z
            val maxR = fz.radius + extraRadius
            val d2 = dx * dx + dz * dz
            if (d2 <= maxR * maxR && d2 < bestD2) {
                bestD2 = d2
                best = fz
            }
        }
        return best
    }

    // =========================================================================
    // TERRESTRIAL WILDLIFE CONCENTRATION ZONES ("곰 구역 · 토끼 구역")
    // 10 curated dry-land wildlife sanctuaries per map mode (5 Bear + 5 Rabbit)
    // =========================================================================
    private val wildlifeHotspotZonesCache = ModeCached {
        val zones = ArrayList<WildlifeHotspotZone>(10)
        val flowers = flowerMeadowSites
        val mudflats = mudflatSites
        val lakes = expandedLakes
        val freshZones = freshwaterHotspotZones
        val expandedZones = allExpandedZones
        val sandbars = riverSandbarSites
        val volcanoes = activeVolcanoPatches
        val hw = activeHalfW - 400f
        val hd = activeHalfD - 400f
        val innerAureliaTowns = arrayOf(
            floatArrayOf(-420f, -680f),
            floatArrayOf(780f, 340f),
            floatArrayOf(-1120f, -280f),
            floatArrayOf(560f, -720f),
            floatArrayOf(-640f, 560f)
        )

        // --- A. 5 BEAR TERRITORIES ("곰 구역") — STRICT ZERO-OVERLAP WITH FORESTS & ALL OTHER REGIONS ---
        fun isClearBearTerritorySpot(px: Float, pz: Float, myRadius: Float): Boolean {
            if (abs(px) >= hw || abs(pz) >= hd) return false
            if (continentMask(px, pz) < 0.16f) return false
            val s = sampleTerrain(px, pz)
            if (s.waterDepth > 0f || s.height < 2.0f || s.height > 155f) return false
            // Verify entire bear territory footprint stays on dry land (no shoreline overhang)
            val probeR = myRadius * 0.88f
            val probeDirs = arrayOf(
                floatArrayOf(probeR, 0f), floatArrayOf(-probeR, 0f),
                floatArrayOf(0f, probeR), floatArrayOf(0f, -probeR)
            )
            for (pd in probeDirs) {
                val tx = px + pd[0]
                val tz = pz + pd[1]
                if (continentMask(tx, tz) < 0.08f) return false
                val ts = sampleTerrain(tx, tz)
                if (ts.waterDepth > 0f || ts.height < 1.2f || ts.height > 170f) return false
            }
            if (hasLockedCentralVillage) {
                // Keep outer bear territories completely outside inner Aurelia core, forests, towns, citadel, and terrain zones
                if (abs(px) < 620f && abs(pz) < 620f) return false
                if (isOnCentralAureliaMountain(px, pz, margin = 140f)) return false
                if (isNearHarborOrShipyard(px, pz, 140f)) return false
                if (isNearCitadelWall(px, pz, 90f)) return false
                if (emeraldLakeNormDist(px, pz) < 1.65f) return false
                if (hypot(px - FOREST_X, pz - FOREST_Z) < FOREST_R + myRadius + 105f) return false
                if (hypot(px - IRON_MINE_X, pz - IRON_MINE_Z) < IRON_MINE_R + myRadius + 85f) return false
                if (hypot(px - MEADOW_X, pz - MEADOW_Z) < MEADOW_R + myRadius + 95f) return false
                if (hypot(px - QUARRY_X, pz - QUARRY_Z) < QUARRY_R + myRadius + 85f) return false
                if (hypot(px - HERO_MUDFLAT_X, pz - HERO_MUDFLAT_Z) < max(HERO_MUDFLAT_RX, HERO_MUDFLAT_RZ) + myRadius + 85f) return false
                if (hypot(px - HERO_RABBIT_X, pz - HERO_RABBIT_Z) < HERO_RABBIT_R + myRadius + 180f) return false
                for (t in innerAureliaTowns) {
                    if (hypot(px - t[0], pz - t[1]) < 240f + myRadius) return false
                }
            }
            if (isNearCoastalEstate(px, pz, extraPad = myRadius + 65f)) return false
            if (isNearAnyExpandedRiver(px, pz, extraMargin = myRadius + 85f)) return false
            for (l in lakes) {
                if (hypot(px - l.x, pz - l.z) < max(l.rx, l.rz) + myRadius + 85f) return false
            }
            for (fm in flowers) {
                if (hypot(px - fm.x, pz - fm.z) < fm.radius + myRadius + 95f) return false
            }
            for (mf in mudflats) {
                if (hypot(px - mf.x, pz - mf.z) < max(mf.rx, mf.rz) + myRadius + 75f) return false
            }
            for (fs in fossilSites) {
                if (hypot(px - fs.x, pz - fs.z) < max(fs.rx, fs.rz) + myRadius + 75f) return false
            }
            for (rs in ruinsSites) {
                if (hypot(px - rs.x, pz - rs.z) < max(rs.rx, rs.rz) + myRadius + 75f) return false
            }
            // STRICT SEPARATION FROM EVERY FOREST, MINE & QUARRY ZONE (sum of radii + 105m forest buffer!)
            for (ez in expandedZones) {
                val pad = if (ez.kind == ExpandedZoneKind.FOREST) 105f else 85f
                if (hypot(px - ez.x, pz - ez.z) < ez.radius + myRadius + pad) return false
            }
            for (vp in volcanoes) {
                if (hypot(px - vp.cx, pz - vp.cz) < vp.radius + myRadius + 160f) return false
            }
            for (sb in sandbars) {
                if (hypot(px - sb.x, pz - sb.z) < sb.boundR + myRadius + 70f) return false
            }
            for (fz in freshZones) {
                if (hypot(px - fz.x, pz - fz.z) < fz.radius + myRadius + 100f) return false
            }
            for (wz in zones) {
                if (hypot(px - wz.x, pz - wz.z) < wz.radius + myRadius + 180f) return false
            }
            return true
        }

        fun resolveBearTerritorySpot(prefX: Float, prefZ: Float, myRadius: Float, startOffset: Float = 0f): FloatArray? {
            if (startOffset <= 0f && isClearBearTerritorySpot(prefX, prefZ, myRadius)) {
                return floatArrayOf(prefX, prefZ)
            }
            val rings = floatArrayOf(
                max(startOffset, 180f),
                max(startOffset + 160f, 340f),
                max(startOffset + 320f, 520f),
                max(startOffset + 520f, 760f),
                max(startOffset + 760f, 1080f),
                max(startOffset + 1080f, 1480f),
                max(startOffset + 1480f, 1960f),
                max(startOffset + 1960f, 2560f)
            )
            for ((ri, rad) in rings.withIndex()) {
                for (k in 0 until 16) {
                    val a = k * (PI.toFloat() * 2f / 16f) + ri * 0.19f
                    val cx = prefX + cos(a) * rad
                    val cz = prefZ + sin(a) * rad
                    if (isClearBearTerritorySpot(cx, cz, myRadius)) {
                        return floatArrayOf(cx, cz)
                    }
                }
            }
            return null
        }

        if (hasLockedCentralVillage) {
            zones.add(
                WildlifeHotspotZone(
                    id = "wildlife_bear_hero",
                    type = WildlifeHotspotType.BEAR_TERRITORY,
                    nameKo = "아노 불곰 구역",
                    subtitleKo = "곰 집중 구역 · 야생 바위 언덕·갈색 불곰·시나몬곰·반달가슴곰·아기 곰 24마리 전용 서식지",
                    x = HERO_BEAR_X,
                    z = HERO_BEAR_Z,
                    radius = HERO_BEAR_R,
                    isColdBiome = false,
                    viewDistance = 104f,
                    seed = 9701
                )
            )
        }

        val targetBearCount = 5
        val outerBearRadius = 66f
        val bearRegionNames = arrayOf(
            "황갈 바위 언덕",
            "북부 설원 능선",
            "서부 고원 지대",
            "동부 야생 협곡",
            "남부 황야 구릉",
            "바람 바위 평원",
            "붉은 대지 언덕",
            "높은 고개 초원"
        )
        // Build broad open-terrain bear sanctuary anchor candidates across active continents (NEVER anchoring on forests!)
        val bearAnchorSeeds = ArrayList<FloatArray>(20)
        when {
            isDonutContinentMode -> {
                bearAnchorSeeds.add(floatArrayOf(DonutContinentSpec.SPAWN_X - 1650f, DonutContinentSpec.SPAWN_Z + 1650f))
                bearAnchorSeeds.add(floatArrayOf(DonutContinentSpec.SPAWN_X + 5200f, DonutContinentSpec.SPAWN_Z + 1950f))
                bearAnchorSeeds.add(floatArrayOf(DonutContinentSpec.SPAWN_X - 5400f, DonutContinentSpec.SPAWN_Z - 2600f))
                bearAnchorSeeds.add(floatArrayOf(DonutContinentSpec.SPAWN_X + 2600f, DonutContinentSpec.SPAWN_Z - 5900f))
                bearAnchorSeeds.add(floatArrayOf(DonutContinentSpec.SPAWN_X - 2400f, DonutContinentSpec.SPAWN_Z - 6600f))
                bearAnchorSeeds.add(floatArrayOf(DonutContinentSpec.SPAWN_X + 7400f, DonutContinentSpec.SPAWN_Z - 2800f))
            }
            isFourContinentsMode -> {
                bearAnchorSeeds.add(floatArrayOf(FourContinentsSpec.SPAWN_X - 950f, FourContinentsSpec.SPAWN_Z + 1150f))
                bearAnchorSeeds.add(floatArrayOf(10800f, -9400f))
                bearAnchorSeeds.add(floatArrayOf(-10800f, 9600f))
                bearAnchorSeeds.add(floatArrayOf(11800f, 7400f))
                bearAnchorSeeds.add(floatArrayOf(-11800f, -8800f))
                bearAnchorSeeds.add(floatArrayOf(FourContinentsSpec.SPAWN_X + 1850f, FourContinentsSpec.SPAWN_Z - 1400f))
            }
            isCentralSeaMode -> {
                bearAnchorSeeds.add(floatArrayOf(CentralSeaSpec.SPAWN_X - 1400f, CentralSeaSpec.SPAWN_Z + 1350f))
                bearAnchorSeeds.add(floatArrayOf(CentralSeaSpec.SPAWN_X + 4600f, CentralSeaSpec.SPAWN_Z + 1400f))
                bearAnchorSeeds.add(floatArrayOf(CentralSeaSpec.SPAWN_X - 4200f, CentralSeaSpec.SPAWN_Z - 2200f))
                bearAnchorSeeds.add(floatArrayOf(CentralSeaSpec.SPAWN_X + 2200f, CentralSeaSpec.SPAWN_Z - 5200f))
                bearAnchorSeeds.add(floatArrayOf(CentralSeaSpec.SPAWN_X - 1800f, CentralSeaSpec.SPAWN_Z - 6000f))
            }
            else -> {
                // Spread widely across open highland/plain regions across all continents (strictly clear of forests!)
                bearAnchorSeeds.add(floatArrayOf(-2450f, -1450f))
                bearAnchorSeeds.add(floatArrayOf(2650f, -980f))
                bearAnchorSeeds.add(floatArrayOf(-1750f, 2250f))
                bearAnchorSeeds.add(floatArrayOf(2450f, 1850f))
                bearAnchorSeeds.add(floatArrayOf(640f, -2450f))
                bearAnchorSeeds.add(floatArrayOf(-3350f, -250f))
                bearAnchorSeeds.add(floatArrayOf(3420f, 680f))
                bearAnchorSeeds.add(floatArrayOf(-820f, 2680f))
            }
        }
        // Supplement with wide offset probes far away from expanded zones so every mode (incl. Real Earth) gets 5 clean spots
        for (i in expandedZones.indices step max(1, expandedZones.size / 10)) {
            val ez = expandedZones[i]
            bearAnchorSeeds.add(floatArrayOf(ez.x - 540f, ez.z + 480f))
        }
        for (i in expandedZones.indices step max(1, expandedZones.size / 8)) {
            val ez = expandedZones[i]
            bearAnchorSeeds.add(floatArrayOf(ez.x + 560f, ez.z + 520f))
        }

        var bearSeq = if (hasLockedCentralVillage) 1 else 0
        var bearSeedIdx = 0
        while (bearSeq < targetBearCount && bearSeedIdx < bearAnchorSeeds.size) {
            val anchor = bearAnchorSeeds[bearSeedIdx++]
            val pos = resolveBearTerritorySpot(anchor[0], anchor[1], outerBearRadius, startOffset = 0f) ?: continue
            val terrainSample = sampleTerrain(pos[0], pos[1])
            val isCold = terrainSample.biome == WorldBiome.BOREAL_TAIGA ||
                terrainSample.biome == WorldBiome.ARCTIC_TUNDRA ||
                terrainSample.biome == WorldBiome.GLACIER_ICE ||
                terrainSample.biome == WorldBiome.ALPINE_MOUNTAIN
            val regionLabel = bearRegionNames[bearSeq % bearRegionNames.size]
            val bearTitle = if (isCold) "$regionLabel 백곰·불곰 구역" else "$regionLabel 불곰 구역"
            val bearSub = if (isCold) {
                "곰 집중 구역 · 설원 북극곰·거대 불곰 24마리 전용 서식지"
            } else {
                "곰 집중 구역 · 거대 갈색 불곰·시나몬곰·반달가슴곰·아기 곰 24마리 전용 서식지"
            }
            zones.add(
                WildlifeHotspotZone(
                    id = if (bearSeq == 0) "wildlife_bear_hero" else "wildlife_bear_$bearSeq",
                    type = WildlifeHotspotType.BEAR_TERRITORY,
                    nameKo = bearTitle,
                    subtitleKo = bearSub,
                    x = pos[0],
                    z = pos[1],
                    radius = outerBearRadius,
                    isColdBiome = isCold,
                    accentHex = if (isCold) 0xFFD9C5A8 else WildlifeHotspotType.BEAR_TERRITORY.accentHex,
                    viewDistance = 112f,
                    seed = 9701 + bearSeq
                )
            )
            bearSeq++
        }

        // --- B. 5 RABBIT REGIONS ("토끼 지역") — STRICT ZERO-OVERLAP WITH FLOWER MEADOWS, FORESTS & ALL OTHER REGIONS ---
        fun isClearRabbitRegionSpot(px: Float, pz: Float, myRadius: Float): Boolean {
            if (abs(px) >= hw || abs(pz) >= hd) return false
            if (continentMask(px, pz) < 0.16f) return false
            val s = sampleTerrain(px, pz)
            if (s.waterDepth > 0f || s.height < 2.0f || s.height > 145f) return false
            // Verify entire rabbit warren footprint stays on dry land (no shoreline overhang)
            val probeR = myRadius * 0.88f
            val probeDirs = arrayOf(
                floatArrayOf(probeR, 0f), floatArrayOf(-probeR, 0f),
                floatArrayOf(0f, probeR), floatArrayOf(0f, -probeR)
            )
            for (pd in probeDirs) {
                val tx = px + pd[0]
                val tz = pz + pd[1]
                if (continentMask(tx, tz) < 0.08f) return false
                val ts = sampleTerrain(tx, tz)
                if (ts.waterDepth > 0f || ts.height < 1.2f || ts.height > 165f) return false
            }
            if (hasLockedCentralVillage) {
                // Keep outer rabbit regions completely outside inner Aurelia core, towns, citadel, and terrain zones
                if (abs(px) < 620f && abs(pz) < 620f) return false
                if (isOnCentralAureliaMountain(px, pz, margin = 140f)) return false
                if (isNearHarborOrShipyard(px, pz, 140f)) return false
                if (isNearCitadelWall(px, pz, 90f)) return false
                if (emeraldLakeNormDist(px, pz) < 1.65f) return false
                if (hypot(px - FOREST_X, pz - FOREST_Z) < FOREST_R + myRadius + 80f) return false
                if (hypot(px - IRON_MINE_X, pz - IRON_MINE_Z) < IRON_MINE_R + myRadius + 80f) return false
                if (hypot(px - MEADOW_X, pz - MEADOW_Z) < MEADOW_R + myRadius + 95f) return false
                if (hypot(px - QUARRY_X, pz - QUARRY_Z) < QUARRY_R + myRadius + 80f) return false
                if (hypot(px - HERO_MUDFLAT_X, pz - HERO_MUDFLAT_Z) < max(HERO_MUDFLAT_RX, HERO_MUDFLAT_RZ) + myRadius + 80f) return false
                if (hypot(px - HERO_BEAR_X, pz - HERO_BEAR_Z) < HERO_BEAR_R + myRadius + 180f) return false
                for (t in innerAureliaTowns) {
                    if (hypot(px - t[0], pz - t[1]) < 240f + myRadius) return false
                }
            }
            if (isNearCoastalEstate(px, pz, extraPad = myRadius + 65f)) return false
            if (isNearAnyExpandedRiver(px, pz, extraMargin = myRadius + 85f)) return false
            for (l in lakes) {
                if (hypot(px - l.x, pz - l.z) < max(l.rx, l.rz) + myRadius + 85f) return false
            }
            // STRICT SEPARATION FROM EVERY FLOWER MEADOW (sum of radii + 100m buffer!)
            for (fm in flowers) {
                if (hypot(px - fm.x, pz - fm.z) < fm.radius + myRadius + 100f) return false
            }
            for (mf in mudflats) {
                if (hypot(px - mf.x, pz - mf.z) < max(mf.rx, mf.rz) + myRadius + 75f) return false
            }
            for (fs in fossilSites) {
                if (hypot(px - fs.x, pz - fs.z) < max(fs.rx, fs.rz) + myRadius + 75f) return false
            }
            for (rs in ruinsSites) {
                if (hypot(px - rs.x, pz - rs.z) < max(rs.rx, rs.rz) + myRadius + 75f) return false
            }
            for (ez in expandedZones) {
                if (hypot(px - ez.x, pz - ez.z) < ez.radius + myRadius + 80f) return false
            }
            for (vp in volcanoes) {
                if (hypot(px - vp.cx, pz - vp.cz) < vp.radius + myRadius + 160f) return false
            }
            for (sb in sandbars) {
                if (hypot(px - sb.x, pz - sb.z) < sb.boundR + myRadius + 70f) return false
            }
            for (fz in freshZones) {
                if (hypot(px - fz.x, pz - fz.z) < fz.radius + myRadius + 100f) return false
            }
            for (wz in zones) {
                if (hypot(px - wz.x, pz - wz.z) < wz.radius + myRadius + 180f) return false
            }
            return true
        }

        fun resolveRabbitRegionSpot(prefX: Float, prefZ: Float, myRadius: Float, startOffset: Float = 0f): FloatArray? {
            if (startOffset <= 0f && isClearRabbitRegionSpot(prefX, prefZ, myRadius)) {
                return floatArrayOf(prefX, prefZ)
            }
            val rings = floatArrayOf(
                max(startOffset, 180f),
                max(startOffset + 160f, 340f),
                max(startOffset + 320f, 520f),
                max(startOffset + 520f, 760f),
                max(startOffset + 760f, 1080f),
                max(startOffset + 1080f, 1480f),
                max(startOffset + 1480f, 1960f),
                max(startOffset + 1960f, 2560f)
            )
            for ((ri, rad) in rings.withIndex()) {
                for (k in 0 until 16) {
                    val a = k * (PI.toFloat() * 2f / 16f) + ri * 0.21f
                    val cx = prefX + cos(a) * rad
                    val cz = prefZ + sin(a) * rad
                    if (isClearRabbitRegionSpot(cx, cz, myRadius)) {
                        return floatArrayOf(cx, cz)
                    }
                }
            }
            return null
        }

        if (hasLockedCentralVillage) {
            zones.add(
                WildlifeHotspotZone(
                    id = "wildlife_rabbit_hero",
                    type = WildlifeHotspotType.RABBIT_WARREN,
                    nameKo = "아노 토끼 지역",
                    subtitleKo = "토끼 지역 · 토끼굴 언덕·당근밭·목조 토끼장·샘물 웅덩이·토끼 88마리 깡충 군무",
                    x = HERO_RABBIT_X,
                    z = HERO_RABBIT_Z,
                    radius = HERO_RABBIT_R,
                    isColdBiome = false,
                    viewDistance = 84f,
                    seed = 9721
                )
            )
        }

        val targetRabbitCount = 5
        val outerRabbitRadius = 58f
        val rabbitRegionNames = arrayOf(
            "클로버 초원",
            "당근 언덕",
            "버드나무 평원",
            "은빛 구릉",
            "햇살 들판",
            "푸른 목초지",
            "산들바람 언덕",
            "새벽 이슬 들판"
        )
        // Build broad open-terrain anchor candidates across active continents (never anchoring on flower meadows!)
        val rabbitAnchorSeeds = ArrayList<FloatArray>(16)
        when {
            isDonutContinentMode -> {
                rabbitAnchorSeeds.add(floatArrayOf(DonutContinentSpec.SPAWN_X + 950f, DonutContinentSpec.SPAWN_Z + 1850f))
                rabbitAnchorSeeds.add(floatArrayOf(DonutContinentSpec.SPAWN_X - 4200f, DonutContinentSpec.SPAWN_Z + 650f))
                rabbitAnchorSeeds.add(floatArrayOf(DonutContinentSpec.SPAWN_X + 4600f, DonutContinentSpec.SPAWN_Z - 1400f))
                rabbitAnchorSeeds.add(floatArrayOf(DonutContinentSpec.SPAWN_X + 1800f, DonutContinentSpec.SPAWN_Z - 6400f))
                rabbitAnchorSeeds.add(floatArrayOf(DonutContinentSpec.SPAWN_X - 5800f, DonutContinentSpec.SPAWN_Z - 4800f))
                rabbitAnchorSeeds.add(floatArrayOf(DonutContinentSpec.SPAWN_X + 6800f, DonutContinentSpec.SPAWN_Z + 3200f))
            }
            isFourContinentsMode -> {
                rabbitAnchorSeeds.add(floatArrayOf(FourContinentsSpec.SPAWN_X + 650f, FourContinentsSpec.SPAWN_Z + 950f))
                rabbitAnchorSeeds.add(floatArrayOf(FourContinentsSpec.SPAWN_X - 1800f, FourContinentsSpec.SPAWN_Z - 1200f))
                rabbitAnchorSeeds.add(floatArrayOf(11500f, -8200f))
                rabbitAnchorSeeds.add(floatArrayOf(-11200f, 8400f))
                rabbitAnchorSeeds.add(floatArrayOf(11200f, 8800f))
                rabbitAnchorSeeds.add(floatArrayOf(-12400f, -7600f))
            }
            isCentralSeaMode -> {
                rabbitAnchorSeeds.add(floatArrayOf(CentralSeaSpec.SPAWN_X + 850f, CentralSeaSpec.SPAWN_Z + 1400f))
                rabbitAnchorSeeds.add(floatArrayOf(CentralSeaSpec.SPAWN_X - 3600f, CentralSeaSpec.SPAWN_Z + 400f))
                rabbitAnchorSeeds.add(floatArrayOf(CentralSeaSpec.SPAWN_X + 4200f, CentralSeaSpec.SPAWN_Z - 1200f))
                rabbitAnchorSeeds.add(floatArrayOf(CentralSeaSpec.SPAWN_X + 1600f, CentralSeaSpec.SPAWN_Z - 5800f))
                rabbitAnchorSeeds.add(floatArrayOf(CentralSeaSpec.SPAWN_X - 4800f, CentralSeaSpec.SPAWN_Z - 4200f))
            }
            else -> {
                // Spread widely across Aurelia open plains & outer continents/regions, away from flower hubs
                rabbitAnchorSeeds.add(floatArrayOf(-1950f, -680f))
                rabbitAnchorSeeds.add(floatArrayOf(2250f, 380f))
                rabbitAnchorSeeds.add(floatArrayOf(980f, 2150f))
                rabbitAnchorSeeds.add(floatArrayOf(-2450f, 1650f))
                rabbitAnchorSeeds.add(floatArrayOf(1950f, -1520f))
                rabbitAnchorSeeds.add(floatArrayOf(-1420f, -2150f))
                rabbitAnchorSeeds.add(floatArrayOf(3120f, -1620f))
                rabbitAnchorSeeds.add(floatArrayOf(-3180f, 420f))
            }
        }
        // Supplement with wide offset probes around non-flower expanded zones & fallback landmarks if any mode needs more
        for (i in expandedZones.indices step max(1, expandedZones.size / 10)) {
            val ez = expandedZones[i]
            rabbitAnchorSeeds.add(floatArrayOf(ez.x + 420f, ez.z - 380f))
        }
        for (i in flowers.indices step max(1, flowers.size / 8)) {
            val fm = flowers[i]
            // Start at least 480m away from any flower meadow center so we land cleanly in open grassland
            rabbitAnchorSeeds.add(floatArrayOf(fm.x + 520f, fm.z + 460f))
        }

        var rabbitSeq = if (hasLockedCentralVillage) 1 else 0
        var seedIdx = 0
        while (rabbitSeq < targetRabbitCount && seedIdx < rabbitAnchorSeeds.size) {
            val anchor = rabbitAnchorSeeds[seedIdx++]
            val pos = resolveRabbitRegionSpot(anchor[0], anchor[1], outerRabbitRadius, startOffset = 0f) ?: continue
            val terrainSample = sampleTerrain(pos[0], pos[1])
            val isCold = terrainSample.biome == WorldBiome.BOREAL_TAIGA ||
                terrainSample.biome == WorldBiome.ARCTIC_TUNDRA ||
                terrainSample.biome == WorldBiome.GLACIER_ICE ||
                terrainSample.biome == WorldBiome.ALPINE_MOUNTAIN
            val regionLabel = rabbitRegionNames[rabbitSeq % rabbitRegionNames.size]
            val rabbitTitle = if (isCold) "$regionLabel 눈토끼 지역" else "$regionLabel 토끼 지역"
            val rabbitCountLabel = if (rabbitSeq == 0) "88마리" else "64마리"
            val rabbitSub = if (isCold) {
                "눈토끼 지역 · 설원 토끼굴·당근 상자·목조 토끼장·하얀 눈토끼 $rabbitCountLabel 서식지"
            } else {
                "토끼 지역 · 토끼굴 언덕·당근밭·목조 토끼장·샘물 웅덩이·토끼 $rabbitCountLabel 깡충 군집"
            }
            zones.add(
                WildlifeHotspotZone(
                    id = if (rabbitSeq == 0) "wildlife_rabbit_hero" else "wildlife_rabbit_$rabbitSeq",
                    type = WildlifeHotspotType.RABBIT_WARREN,
                    nameKo = rabbitTitle,
                    subtitleKo = rabbitSub,
                    x = pos[0],
                    z = pos[1],
                    radius = outerRabbitRadius,
                    isColdBiome = isCold,
                    seed = 9721 + rabbitSeq
                )
            )
            rabbitSeq++
        }

        zones
    }
    val wildlifeHotspotZones: List<WildlifeHotspotZone> get() = wildlifeHotspotZonesCache.get()

    /** Finds the nearest Bear or Rabbit Wildlife Concentration Zone covering world point (x, z), if any. */
    fun findWildlifeHotspotAt(x: Float, z: Float, extraRadius: Float = 72f): WildlifeHotspotZone? {
        var best: WildlifeHotspotZone? = null
        var bestD2 = Float.MAX_VALUE
        for (wz in wildlifeHotspotZones) {
            val dx = x - wz.x
            val dz = z - wz.z
            val maxR = wz.radius + extraRadius
            val d2 = dx * dx + dz * dz
            if (d2 <= maxR * maxR && d2 < bestD2) {
                bestD2 = d2
                best = wz
            }
        }
        return best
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

    private val coralReefSitesCache = ModeCached {
        val list = ArrayList<CoralReefSpec>(16)
        // 1. HERO CORAL REEF SANCTUARY right off the SE shore (between Salt Pan & Whale Sea!)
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

        if (isDonutContinentMode) {
            // 6 Inner-Sea Coastal Coral Reefs + 6 Outer-Ocean Coastal Coral Reefs = 12 vibrant reef gardens!
            val innerReefs = arrayOf(
                Triple("coral_dn_in_s", "남부 내해 왕립 산호초", Pair(1.40f, CoralReefStyle.EMERALD_ATOLL)),
                Triple("coral_dn_in_sw", "남서 내해 산호초 지대", Pair(2.35f, CoralReefStyle.TROPICAL_RAINBOW)),
                Triple("coral_dn_in_nw", "북서 내해 자수정 산호초", Pair(3.65f, CoralReefStyle.DEEP_AMETHYST)),
                Triple("coral_dn_in_n", "북부 내해 왕관 산호초", Pair(4.65f, CoralReefStyle.SUNSET_STAGHORN)),
                Triple("coral_dn_in_ne", "북동 내해 햇살 산호초", Pair(5.55f, CoralReefStyle.TROPICAL_RAINBOW)),
                Triple("coral_dn_in_e", "동부 내해 비취 산호초", Pair(0.28f, CoralReefStyle.EMERALD_ATOLL))
            )
            for ((idx, item) in innerReefs.withIndex()) {
                val ang = item.third.first
                val dx = cos(ang); val dz = sin(ang)
                var r = DonutContinentSpec.INNER_SEA_RADIUS + 260f
                var hitX = dx * (DonutContinentSpec.INNER_SEA_RADIUS - 540f)
                var hitZ = dz * (DonutContinentSpec.INNER_SEA_RADIUS - 540f)
                val minSearchR = DonutContinentSpec.INNER_SEA_RADIUS - 4500f
                while (r > minSearchR) {
                    val px = dx * r; val pz = dz * r
                    if (continentMask(px, pz) < -0.075f) {
                        hitX = px - dx * 95f; hitZ = pz - dz * 95f; break
                    }
                    r -= 40f
                }
                list.add(
                    CoralReefSpec(
                        item.first, item.second,
                        "도넛 안쪽 원형 바다 연안의 투명한 옥빛 산호 군락 · 사슴뿔·테이블·부채산호 · 열대 산호어·가오리 무리",
                        hitX, hitZ, 76f, true, item.third.second, 880 + idx
                    )
                )
            }
            val outerReefs = arrayOf(
                Triple("coral_dn_out_e", "동부 외해 대산호초", Pair(0.22f, CoralReefStyle.TROPICAL_RAINBOW)),
                Triple("coral_dn_out_se", "남동 외해 진주 산호초", Pair(1.05f, CoralReefStyle.DEEP_AMETHYST)),
                Triple("coral_dn_out_sw", "남서 외해 에메랄드 산호초", Pair(2.15f, CoralReefStyle.EMERALD_ATOLL)),
                Triple("coral_dn_out_w", "서부 외해 석양 산호초", Pair(3.25f, CoralReefStyle.SUNSET_STAGHORN)),
                Triple("coral_dn_out_nw", "북서 외해 보랏빛 산호초", Pair(4.25f, CoralReefStyle.DEEP_AMETHYST)),
                Triple("coral_dn_out_ne", "북동 외해 왕관 산호초", Pair(5.30f, CoralReefStyle.TROPICAL_RAINBOW))
            )
            for ((idx, item) in outerReefs.withIndex()) {
                val ang = item.third.first
                val dx = cos(ang); val dz = sin(ang)
                var r = DonutContinentSpec.OUTER_COAST_RADIUS - 1400f
                var hitX = dx * (DonutContinentSpec.OUTER_COAST_RADIUS + 800f)
                var hitZ = dz * (DonutContinentSpec.OUTER_COAST_RADIUS + 800f)
                val maxSearchR = DonutContinentSpec.OUTER_COAST_RADIUS + 6000f
                while (r < maxSearchR) {
                    val px = dx * r; val pz = dz * r
                    if (continentMask(px, pz) < -0.075f) {
                        hitX = px + dx * 110f; hitZ = pz + dz * 110f; break
                    }
                    r += 48f
                }
                list.add(
                    CoralReefSpec(
                        item.first, item.second,
                        "도넛 바깥쪽 대양 연안 대산호초 생태계 · 형형색색 산호 군락·대왕조개 · 열대 산호어·가오리",
                        hitX, hitZ, 84f, false, item.third.second, 890 + idx
                    )
                )
            }
            return@ModeCached list
        }

        if (isFourContinentsMode) {
            val fcReefs = arrayOf(
                Triple("coral_fc_nw_east", "아우렐리아 동부 산호초", Triple(FourContinentsSpec.NW, 0.35f, CoralReefStyle.EMERALD_ATOLL)),
                Triple("coral_fc_nw_west", "북서 외해 자수정 산호초", Triple(FourContinentsSpec.NW, -2.10f, CoralReefStyle.DEEP_AMETHYST)),
                Triple("coral_fc_ne_west", "발레리아 햇살 산호초", Triple(FourContinentsSpec.NE, 2.75f, CoralReefStyle.SUNSET_STAGHORN)),
                Triple("coral_fc_ne_east", "북동 비취 산호초 지대", Triple(FourContinentsSpec.NE, -0.35f, CoralReefStyle.TROPICAL_RAINBOW)),
                Triple("coral_fc_sw_east", "아발론 황금 산호초", Triple(FourContinentsSpec.SW, -0.38f, CoralReefStyle.TROPICAL_RAINBOW)),
                Triple("coral_fc_sw_south", "남서 만 에메랄드 산호초", Triple(FourContinentsSpec.SW, 1.95f, CoralReefStyle.EMERALD_ATOLL)),
                Triple("coral_fc_se_west", "엘도리아 진주 산호초", Triple(FourContinentsSpec.SE, -2.75f, CoralReefStyle.DEEP_AMETHYST)),
                Triple("coral_fc_se_east", "남동 해안 산호초 정원", Triple(FourContinentsSpec.SE, 0.38f, CoralReefStyle.SUNSET_STAGHORN))
            )
            for ((idx, item) in fcReefs.withIndex()) {
                val cfg = item.third
                val pt = FourContinentsSpec.pointRelativeToCoast(cfg.first, cfg.second, offsetInland = -680f)
                list.add(
                    CoralReefSpec(
                        item.first, item.second,
                        "사대 대륙 연안의 투명한 옥빛 산호 군락 · 사슴뿔·테이블·부채산호 · 열대 산호어·참돔·가오리 무리",
                        pt[0], pt[1], 74f, true, cfg.third, 870 + idx
                    )
                )
            }
            return@ModeCached list
        }

        if (isCentralSeaMode) {
            val ringReefs = arrayOf(
                Triple("coral_cs_south", "남부 왕립 해안 산호초", Pair(1.42f, CoralReefStyle.EMERALD_ATOLL)),
                Triple("coral_cs_sw", "남서 만 산호초 지대", Pair(2.18f, CoralReefStyle.TROPICAL_RAINBOW)),
                Triple("coral_cs_west", "서부 황금 해안 산호초", Pair(3.02f, CoralReefStyle.SUNSET_STAGHORN)),
                Triple("coral_cs_nw", "북서 자수정 산호초", Pair(3.78f, CoralReefStyle.DEEP_AMETHYST)),
                Triple("coral_cs_north", "북부 왕관 산호초 정원", Pair(4.58f, CoralReefStyle.EMERALD_ATOLL)),
                Triple("coral_cs_ne", "북동 햇살 산호초", Pair(5.32f, CoralReefStyle.SUNSET_STAGHORN)),
                Triple("coral_cs_east", "동부 비취 산호초 지대", Pair(0.16f, CoralReefStyle.TROPICAL_RAINBOW)),
                Triple("coral_cs_ese", "동남 진주 산호초", Pair(0.56f, CoralReefStyle.DEEP_AMETHYST)),
                Triple("coral_cs_wsw", "서남 에메랄드 산호초", Pair(2.74f, CoralReefStyle.EMERALD_ATOLL))
            )
            for ((idx, item) in ringReefs.withIndex()) {
                val ang = item.third.first
                val dx = cos(ang); val dz = sin(ang)
                var r = CentralSeaSpec.SEA_RADIUS + 260f
                var hitX = dx * (CentralSeaSpec.SEA_RADIUS - 520f)
                var hitZ = dz * (CentralSeaSpec.SEA_RADIUS - 520f)
                val minSearchR = CentralSeaSpec.SEA_RADIUS - 4500f
                while (r > minSearchR) {
                    val px = dx * r; val pz = dz * r
                    if (continentMask(px, pz) < -0.075f) {
                        hitX = px - dx * 90f; hitZ = pz - dz * 90f; break
                    }
                    r -= 36f
                }
                list.add(
                    CoralReefSpec(
                        item.first, item.second,
                        "중앙 원형 바다 연안의 투명한 옥빛 산호 군락 · 사슴뿔·테이블·부채산호 · 열대 산호어·참돔·가오리 무리",
                        hitX, hitZ, 72f, true, item.third.second, 840 + idx
                    )
                )
            }
            return@ModeCached list
        }

        // 2-6. 5 Additional Coastal Coral Reef Gardens encircling the main coastline
        val maxMarchR = when (activeMapMode) {
            WorldMapMode.REAL_EARTH -> 115000f
            WorldMapMode.SUPERCONTINENT -> 80000f
            WorldMapMode.CENTRAL_SEA, WorldMapMode.FOUR_CONTINENTS, WorldMapMode.DONUT_CONTINENT -> 10800f
            WorldMapMode.NINE_CONTINENTS -> 7200f
        }
        val marchStep = when (activeMapMode) {
            WorldMapMode.REAL_EARTH -> 180f
            WorldMapMode.SUPERCONTINENT -> 140f
            WorldMapMode.CENTRAL_SEA, WorldMapMode.FOUR_CONTINENTS, WorldMapMode.DONUT_CONTINENT -> 24f
            WorldMapMode.NINE_CONTINENTS -> 42f
        }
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
            var r = if (isRealEarthMode) 12000f else if (isSupercontinentMode) 24000f else 2400f
            var hitX = dx * (if (isTemperateUnifiedStyle) 48000f else 4200f)
            var hitZ = dz * (if (isTemperateUnifiedStyle) 48000f else 4200f)
            while (r < maxMarchR) {
                val px = dx * r; val pz = dz * r
                if (continentMask(px, pz) < -0.075f) {
                    hitX = px + dx * 65f; hitZ = pz + dz * 65f; break
                }
                r += marchStep
            }
            list.add(
                CoralReefSpec(
                    item.first, item.second,
                    "투명한 옥빛 바다 속 산호 군락 · 사슴뿔·테이블·부채산호 · 열대 산호어·참돔·가오리 무리",
                    hitX, hitZ, 68f, true, item.third.second, 810 + idx
                )
            )
        }

        if (isRealEarthMode) {
            val earthReefs = arrayOf(
                Triple("coral_ea_gbr", "그레이트 배리어 리프 (호주)", Triple(RealEarthSpec.lonToX(149f), RealEarthSpec.latToZ(-18.5f), CoralReefStyle.TROPICAL_RAINBOW)),
                Triple("coral_ea_redsea", "홍해 산호초 지대", Triple(RealEarthSpec.lonToX(38f), RealEarthSpec.latToZ(21.5f), CoralReefStyle.SUNSET_STAGHORN)),
                Triple("coral_ea_maldives", "인도양 몰디브 산호초", Triple(RealEarthSpec.lonToX(73.5f), RealEarthSpec.latToZ(4.0f), CoralReefStyle.EMERALD_ATOLL)),
                Triple("coral_ea_caribbean", "카리브해 대산호초", Triple(RealEarthSpec.lonToX(-79f), RealEarthSpec.latToZ(19.5f), CoralReefStyle.TROPICAL_RAINBOW)),
                Triple("coral_ea_okinawa", "동중국해 제주·오키나와 산호초", Triple(RealEarthSpec.lonToX(127.5f), RealEarthSpec.latToZ(27.5f), CoralReefStyle.DEEP_AMETHYST)),
                Triple("coral_ea_indonesia", "인도네시아 산호 삼각지대", Triple(RealEarthSpec.lonToX(121.5f), RealEarthSpec.latToZ(-4.5f), CoralReefStyle.EMERALD_ATOLL))
            )
            for ((idx, item) in earthReefs.withIndex()) {
                val pos = resolveSafeCoralReefSpot(item.third.first, item.third.second, 0.7f, 0.7f)
                list.add(
                    CoralReefSpec(
                        item.first, item.second,
                        "지구 대양 산호초 생태계 · 형형색색 산호 군락·대왕조개 · 열대 산호어·가오리",
                        pos[0], pos[1], 92f, false, item.third.third, 860 + idx
                    )
                )
            }
        } else if (isSupercontinentMode) {
            val scOuterReefs = arrayOf(
                Triple("coral_sc_e_horn", "동끝 항만 대산호초", Pair(0.42f, CoralReefStyle.TROPICAL_RAINBOW)),
                Triple("coral_sc_se_bay", "남동 만 에메랄드 산호초", Pair(1.12f, CoralReefStyle.EMERALD_ATOLL)),
                Triple("coral_sc_s_gulf", "남해 대산호초 정원", Pair(1.95f, CoralReefStyle.SUNSET_STAGHORN)),
                Triple("coral_sc_sw_cape", "남서 호박 곶 산호초", Pair(2.85f, CoralReefStyle.TROPICAL_RAINBOW)),
                Triple("coral_sc_w_horn", "서끝 곶 자수정 산호초", Pair(3.55f, CoralReefStyle.DEEP_AMETHYST)),
                Triple("coral_sc_nw_bay", "북서 만 산호초 지대", Pair(4.35f, CoralReefStyle.EMERALD_ATOLL)),
                Triple("coral_sc_n_gulf", "북해 왕관 산호초 지대", Pair(5.15f, CoralReefStyle.SUNSET_STAGHORN)),
                Triple("coral_sc_ne_cape", "북동 태양 산호초 지대", Pair(5.90f, CoralReefStyle.TROPICAL_RAINBOW))
            )
            for ((idx, item) in scOuterReefs.withIndex()) {
                val ang = item.third.first
                val dx = cos(ang); val dz = sin(ang)
                var r = 24000f
                var hitX = dx * 52000f; var hitZ = dz * 52000f
                while (r < 82000f) {
                    val px = dx * r; val pz = dz * r
                    if (continentMask(px, pz) < -0.08f) {
                        hitX = px + dx * 80f; hitZ = pz + dz * 80f; break
                    }
                    r += 140f
                }
                list.add(
                    CoralReefSpec(
                        item.first, item.second,
                        "초대륙 연안 대산호초 생태계 · 형형색색 산호 군락·대왕조개 · 흰동가리·블루탱·나비고기·산호 상어·가오리",
                        hitX, hitZ, 88f, false, item.third.second, 840 + idx
                    )
                )
            }
        } else {
            // 7-14. 8 Grand Outer-Continent & Atoll Coral Reefs across the Ocean World!
            data class OuterReefSeed(val id: String, val name: String, val sx: Float, val sz: Float, val dx: Float, val dz: Float, val rad: Float, val style: CoralReefStyle)
            val outerSeeds = arrayOf(
                OuterReefSeed("coral_pelagia_1", "펠라기아 대산호초 지대", PELAGIA_X, PELAGIA_Z, 0.9f, 0.4f, 94f, CoralReefStyle.TROPICAL_RAINBOW),
                OuterReefSeed("coral_pelagia_2", "펠라기아 에메랄드 산호 정원", PELAGIA_X, PELAGIA_Z, -0.7f, -0.7f, 84f, CoralReefStyle.EMERALD_ATOLL),
                OuterReefSeed("coral_verdantia_1", "베르단티아 열대 산호초 지대", 14800f + VERDANTIA_DX, 8200f + VERDANTIA_DZ, -0.4f, -0.9f, 88f, CoralReefStyle.TROPICAL_RAINBOW),
                OuterReefSeed("coral_verdantia_2", "베르단티아 보랏빛 산호 만", 16200f + VERDANTIA_DX, 12200f + VERDANTIA_DZ, 0.8f, 0.5f, 82f, CoralReefStyle.DEEP_AMETHYST),
                OuterReefSeed("coral_eldoria_lagoon", "엘도리아 내해 산호초 지대", 21400f + ELDORIA_DX, 100f + ELDORIA_DZ, 0.9f, 0.1f, 90f, CoralReefStyle.EMERALD_ATOLL),
                OuterReefSeed("coral_sylvania_gulf", "실바니아 남해 산호초 지대", 0f + SYLVANIA_DX, 9200f + SYLVANIA_DZ, 0.2f, -0.95f, 84f, CoralReefStyle.SUNSET_STAGHORN),
                OuterReefSeed("coral_avalon_bay", "아발론 서해 산호초 지대", -17400f + AVALON_DX, 2200f + AVALON_DZ, 0.85f, 0.45f, 82f, CoralReefStyle.DEEP_AMETHYST),
                OuterReefSeed("coral_saharania_cove", "사하라니아 황금 산호초 지대", -11400f + SAHARANIA_DX, 12600f + SAHARANIA_DZ, 0.75f, 0.65f, 82f, CoralReefStyle.SUNSET_STAGHORN),
                OuterReefSeed("coral_atoll_uninhabited_1", "옥빛 초승달 무인도 산호초", 15400f, -2800f, 0.4f, 0.9f, 92f, CoralReefStyle.TROPICAL_RAINBOW),
                OuterReefSeed("coral_atoll_uninhabited_2", "진주 환초 무인도 산호 정원", 28400f, 4800f, -0.5f, 0.85f, 90f, CoralReefStyle.EMERALD_ATOLL)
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
        }
        list
    }
    val coralReefSites: List<CoralReefSpec> get() = coralReefSitesCache.get()

    fun isNearCoastalEstate(x: Float, z: Float, extraPad: Float = 0f): Boolean {
        if (!isTemperateUnifiedStyle && (x < 200f || x > 6200f || z < 1600f || z > 6200f)) return false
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

    private val flowerMeadowSitesCache = ModeCached {
        val list = ArrayList<FlowerMeadowSpec>(76)
        if (isDonutContinentMode) {
            for (i in DonutContinentSpec.outerFlowerPrefs.indices) {
                val p = DonutContinentSpec.outerFlowerPrefs[i]
                val pos = resolveSafeFlowerSpot(p.third[0], p.third[1])
                val st = when (i % 3) {
                    0 -> FlowerMeadowStyle.ROYAL_BOTANICAL
                    1 -> FlowerMeadowStyle.TEMPERATE_GARDEN
                    else -> FlowerMeadowStyle.COASTAL_WILDFLOWER
                }
                list.add(FlowerMeadowSpec(p.first, p.second, "도넛 초대륙 온대 초원 12종 오색 꽃밭 · 장미·튤립·해바라기·수국·라벤더 · 꿀벌과 나비 군무", pos[0], pos[1], p.third[2], false, st, 780 + i))
            }
            return@ModeCached list
        }
        if (isFourContinentsMode) {
            for (i in FourContinentsSpec.outerFlowerPrefs.indices) {
                val p = FourContinentsSpec.outerFlowerPrefs[i]
                val pos = resolveSafeFlowerSpot(p.third[0], p.third[1])
                val st = when (i % 3) {
                    0 -> FlowerMeadowStyle.ROYAL_BOTANICAL
                    1 -> FlowerMeadowStyle.TEMPERATE_GARDEN
                    else -> FlowerMeadowStyle.COASTAL_WILDFLOWER
                }
                list.add(FlowerMeadowSpec(p.first, p.second, "사대 대륙 온대 초원 12종 오색 꽃밭 · 장미·튤립·해바라기·수국·라벤더 · 꿀벌과 나비 군무", pos[0], pos[1], p.third[2], false, st, 750 + i))
            }
            return@ModeCached list
        }
        if (isCentralSeaMode) {
            for (i in CentralSeaSpec.outerFlowerPrefs.indices) {
                val p = CentralSeaSpec.outerFlowerPrefs[i]
                val pos = resolveSafeFlowerSpot(p.third[0], p.third[1])
                val st = when (i % 3) {
                    0 -> FlowerMeadowStyle.ROYAL_BOTANICAL
                    1 -> FlowerMeadowStyle.TEMPERATE_GARDEN
                    else -> FlowerMeadowStyle.COASTAL_WILDFLOWER
                }
                list.add(FlowerMeadowSpec(p.first, p.second, "중앙 내해 대륙 온대 초원 12종 오색 꽃밭 · 장미·튤립·해바라기·수국·라벤더 · 꿀벌과 나비 군무", pos[0], pos[1], p.third[2], false, st, 720 + i))
            }
            return@ModeCached list
        }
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

        if (isRealEarthMode) {
            for (i in RealEarthSpec.outerFlowerPrefs.indices) {
                val p = RealEarthSpec.outerFlowerPrefs[i]
                val pos = resolveSafeFlowerSpot(p.third[0], p.third[1])
                val st = when (i % 3) {
                    0 -> FlowerMeadowStyle.ROYAL_BOTANICAL
                    1 -> FlowerMeadowStyle.TEMPERATE_GARDEN
                    else -> FlowerMeadowStyle.COASTAL_WILDFLOWER
                }
                list.add(FlowerMeadowSpec(p.first, p.second, "지구 대륙 온대 초원 12종 오색 꽃밭 · 장미·튤립·해바라기·수국·라벤더 · 꿀벌과 나비 군무", pos[0], pos[1], p.third[2], false, st, 680 + i))
            }
            return@ModeCached list
        }
        if (isSupercontinentMode) {
            for (i in SupercontinentSpec.outerFlowerPrefs.indices) {
                val p = SupercontinentSpec.outerFlowerPrefs[i]
                val pos = resolveSafeFlowerSpot(p.third[0], p.third[1])
                val st = when (i % 3) {
                    0 -> FlowerMeadowStyle.ROYAL_BOTANICAL
                    1 -> FlowerMeadowStyle.TEMPERATE_GARDEN
                    else -> FlowerMeadowStyle.COASTAL_WILDFLOWER
                }
                list.add(FlowerMeadowSpec(p.first, p.second, "초대륙 온대 초원 12종 오색 꽃밭 · 장미·튤립·해바라기·수국·라벤더·백합 · 꿀벌과 나비 대군무", pos[0], pos[1], p.third[2], false, st, 640 + i))
            }
            return@ModeCached list
        }

        // 27-32. Nordheim Continent — 6 Expansive Alpine & Fjord Wildflower Meadows
        val nordPrefs = arrayOf(
            Triple("flower_no_1", "노르드하임 남서 피오르드 꽃지대", floatArrayOf(-18600f + NORDHEIM_DX, -8400f + NORDHEIM_DZ, 86f)),
            Triple("flower_no_2", "노르드하임 중앙 능선 꽃지대", floatArrayOf(-15800f + NORDHEIM_DX, -10400f + NORDHEIM_DZ, 84f)),
            Triple("flower_no_3", "노르드하임 설원 대꽃지대", floatArrayOf(-13600f + NORDHEIM_DX, -12100f + NORDHEIM_DZ, 86f)),
            Triple("flower_no_4", "노르드하임 북동 반도 꽃지대", floatArrayOf(-11000f + NORDHEIM_DX, -14100f + NORDHEIM_DZ, 82f)),
            Triple("flower_no_5", "노르드하임 북서 섬 꽃지대", floatArrayOf(-19000f + NORDHEIM_DX, -14600f + NORDHEIM_DZ, 82f)),
            Triple("flower_no_6", "노르드하임 남동 섬 꽃지대", floatArrayOf(-11200f + NORDHEIM_DX, -7900f + NORDHEIM_DZ, 80f))
        )
        for (i in nordPrefs.indices) {
            val p = nordPrefs[i]
            val pos = resolveSafeFlowerSpot(p.third[0], p.third[1])
            list.add(FlowerMeadowSpec(p.first, p.second, "고산 용담·헤더·에델바이스·은방울꽃·수선화·라벤더 대꽃밭 · 꿀벌과 나비 군무", pos[0], pos[1], p.third[2], false, FlowerMeadowStyle.ALPINE_BLOOM, 540 + i))
        }

        // 33-37. Solaris Continent — 5 Sunlit Canyon Marigold, Poppy & Sunflower Meadows
        val solPrefs = arrayOf(
            Triple("flower_so_1", "솔라리스 황금 협곡 꽃지대", floatArrayOf(14800f + SOLARIS_DX, -11400f + SOLARIS_DZ, 88f)),
            Triple("flower_so_2", "솔라리스 북서 고원 대꽃지대", floatArrayOf(11200f + SOLARIS_DX, -13900f + SOLARIS_DZ, 84f)),
            Triple("flower_so_3", "솔라리스 남동 모루 대꽃지대", floatArrayOf(18200f + SOLARIS_DX, -9000f + SOLARIS_DZ, 86f)),
            Triple("flower_so_4", "솔라리스 서부 절벽 꽃지대", floatArrayOf(9600f + SOLARIS_DX, -11400f + SOLARIS_DZ, 82f)),
            Triple("flower_so_5", "솔라리스 동부 메사 꽃지대", floatArrayOf(19500f + SOLARIS_DX, -11400f + SOLARIS_DZ, 82f))
        )
        for (i in solPrefs.indices) {
            val p = solPrefs[i]
            val pos = resolveSafeFlowerSpot(p.third[0], p.third[1])
            list.add(FlowerMeadowSpec(p.first, p.second, "붉은 양귀비·황금 해바라기·메리골드·코스모스·장미 대꽃밭 · 꿀벌과 나비 군무", pos[0], pos[1], p.third[2], false, FlowerMeadowStyle.MESA_MARIGOLD, 550 + i))
        }

        // 38-42. Saharania Continent — 5 Oasis & Savanna Blossom Gardens
        val sahPrefs = arrayOf(
            Triple("flower_sa_1", "사하라니아 북부 오아시스 대꽃지대", floatArrayOf(-15000f + SAHARANIA_DX, 8100f + SAHARANIA_DZ, 88f)),
            Triple("flower_sa_2", "사하라니아 서남 곶 대꽃지대", floatArrayOf(-17400f + SAHARANIA_DX, 12600f + SAHARANIA_DZ, 86f)),
            Triple("flower_sa_3", "사하라니아 서부 사구 대꽃지대", floatArrayOf(-18400f + SAHARANIA_DX, 8400f + SAHARANIA_DZ, 84f)),
            Triple("flower_sa_4", "사하라니아 동부 초원 꽃지대", floatArrayOf(-11200f + SAHARANIA_DX, 8300f + SAHARANIA_DZ, 82f)),
            Triple("flower_sa_5", "사하라니아 남동 섬 꽃지대", floatArrayOf(-10200f + SAHARANIA_DX, 13400f + SAHARANIA_DZ, 80f))
        )
        for (i in sahPrefs.indices) {
            val p = sahPrefs[i]
            val pos = resolveSafeFlowerSpot(p.third[0], p.third[1])
            list.add(FlowerMeadowSpec(p.first, p.second, "부겐빌레아·자스민·히비스커스·사막 백합·붓꽃 대꽃밭 · 꿀벌과 나비 군무", pos[0], pos[1], p.third[2], false, FlowerMeadowStyle.OASIS_BOUGAINVILLEA, 560 + i))
        }

        // 43-48. Verdantia Continent — 6 Tropical Orchid, Hibiscus & Bird-of-Paradise Groves
        val verPrefs = arrayOf(
            Triple("flower_ve_1", "베르단티아 북서 섬 대꽃지대", floatArrayOf(10400f + VERDANTIA_DX, 7900f + VERDANTIA_DZ, 90f)),
            Triple("flower_ve_2", "베르단티아 중앙 해협 꽃지대", floatArrayOf(12200f + VERDANTIA_DX, 9300f + VERDANTIA_DZ, 86f)),
            Triple("flower_ve_3", "베르단티아 남동 섬 대꽃지대", floatArrayOf(19300f + VERDANTIA_DX, 14200f + VERDANTIA_DZ, 86f)),
            Triple("flower_ve_4", "베르단티아 북동 섬 꽃지대", floatArrayOf(18800f + VERDANTIA_DX, 8200f + VERDANTIA_DZ, 84f)),
            Triple("flower_ve_5", "베르단티아 남서 우림 꽃지대", floatArrayOf(12200f + VERDANTIA_DX, 14500f + VERDANTIA_DZ, 84f)),
            Triple("flower_ve_6", "베르단티아 남부 만 꽃지대", floatArrayOf(14600f + VERDANTIA_DX, 15300f + VERDANTIA_DZ, 82f))
        )
        for (i in verPrefs.indices) {
            val p = verPrefs[i]
            val pos = resolveSafeFlowerSpot(p.third[0], p.third[1])
            list.add(FlowerMeadowSpec(p.first, p.second, "열대 난초·히비스커스·극락조화·수국·백합 대꽃밭 · 꿀벌과 나비 군무", pos[0], pos[1], p.third[2], false, FlowerMeadowStyle.TROPICAL_ORCHID, 570 + i))
        }

        // 49-72. Four Aurelia-Style Sister Continents (Valeria, Sylvania, Avalon, Eldoria — 6 each = 24 vast meadows!)
        val sisterPrefs = arrayOf(
            // Valeria (Horizontal Butterfly Twin-Wing)
            Triple("flower_va_1", "발레리아 서부 날개 대꽃지대", floatArrayOf(-4400f + VALERIA_DX, -12800f + VALERIA_DZ, 88f)),
            Triple("flower_va_2", "발레리아 동부 날개 대꽃지대", floatArrayOf(4100f + VALERIA_DX, -12600f + VALERIA_DZ, 88f)),
            Triple("flower_va_3", "발레리아 중앙 지협 꽃평원", floatArrayOf(-100f + VALERIA_DX, -12850f + VALERIA_DZ, 92f)),
            Triple("flower_va_4", "발레리아 북서 언덕 꽃지대", floatArrayOf(-4000f + VALERIA_DX, -15400f + VALERIA_DZ, 84f)),
            Triple("flower_va_5", "발레리아 북동 해안 꽃지대", floatArrayOf(4500f + VALERIA_DX, -15200f + VALERIA_DZ, 84f)),
            Triple("flower_va_6", "발레리아 남서 곶 꽃지대", floatArrayOf(-4600f + VALERIA_DX, -10000f + VALERIA_DZ, 82f)),
            // Sylvania (Sweeping 3-Armed Sea-Star)
            Triple("flower_sy_1", "실바니아 서북 반도 대꽃지대", floatArrayOf(-3200f + SYLVANIA_DX, 10800f + SYLVANIA_DZ, 88f)),
            Triple("flower_sy_2", "실바니아 동북 반도 대꽃지대", floatArrayOf(3200f + SYLVANIA_DX, 11800f + SYLVANIA_DZ, 88f)),
            Triple("flower_sy_3", "실바니아 중앙 왕립 꽃평원", floatArrayOf(-100f + SYLVANIA_DX, 12650f + SYLVANIA_DZ, 92f)),
            Triple("flower_sy_4", "실바니아 남부 꼬리 반도 꽃지대", floatArrayOf(800f + SYLVANIA_DX, 15600f + SYLVANIA_DZ, 86f)),
            Triple("flower_sy_5", "실바니아 서부 곶 꽃지대", floatArrayOf(-5100f + SYLVANIA_DX, 9200f + SYLVANIA_DZ, 82f)),
            Triple("flower_sy_6", "실바니아 동부 곶 꽃지대", floatArrayOf(5200f + SYLVANIA_DX, 10700f + SYLVANIA_DZ, 82f)),
            // Avalon (Tall Vertical Boot-Spine + Western Emerald Isle)
            Triple("flower_av_1", "아발론 북부 능선 대꽃지대", floatArrayOf(-19000f + AVALON_DX, -3400f + AVALON_DZ, 88f)),
            Triple("flower_av_2", "아발론 남부 평원 대꽃지대", floatArrayOf(-19400f + AVALON_DX, 1200f + AVALON_DZ, 88f)),
            Triple("flower_av_3", "아발론 남동 반도 대꽃평원", floatArrayOf(-16800f + AVALON_DX, 3200f + AVALON_DZ, 92f)),
            Triple("flower_av_4", "아발론 서부 섬 북쪽 꽃지대", floatArrayOf(-25400f + AVALON_DX, -1200f + AVALON_DZ, 84f)),
            Triple("flower_av_5", "아발론 서부 섬 남쪽 꽃지대", floatArrayOf(-25100f + AVALON_DX, 2200f + AVALON_DZ, 84f)),
            Triple("flower_av_6", "아발론 서부 에메랄드 꽃지대", floatArrayOf(-25500f + AVALON_DX, 300f + AVALON_DZ, 82f)),
            // Eldoria (360° Ring-Atoll + Royal Central Citadel Island)
            Triple("flower_el_1", "엘도리아 북부 환초 대꽃지대", floatArrayOf(21300f + ELDORIA_DX, -4300f + ELDORIA_DZ, 88f)),
            Triple("flower_el_2", "엘도리아 남부 환초 대꽃지대", floatArrayOf(21300f + ELDORIA_DX, 4300f + ELDORIA_DZ, 88f)),
            Triple("flower_el_3", "엘도리아 서부 고리 꽃평원", floatArrayOf(16000f + ELDORIA_DX, -400f + ELDORIA_DZ, 92f)),
            Triple("flower_el_4", "엘도리아 북동 곶 꽃지대", floatArrayOf(24900f + ELDORIA_DX, -3100f + ELDORIA_DZ, 84f)),
            Triple("flower_el_5", "엘도리아 북서 만 꽃지대", floatArrayOf(18000f + ELDORIA_DX, -3400f + ELDORIA_DZ, 84f)),
            Triple("flower_el_6", "엘도리아 내해 왕립 섬 꽃지대", floatArrayOf(21000f + ELDORIA_DX, 0f + ELDORIA_DZ, 82f))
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

        // 73-75. Pelagia Coral Atoll & Wildflower Sanctuary Uninhabited Island Blossom Meadows
        val islandPrefs = arrayOf(
            Triple("flower_pe_1", "펠라기아 산호섬 꽃지대", floatArrayOf(PELAGIA_X, PELAGIA_Z, 68f)),
            Triple("flower_pe_2", "펠라기아 동부 섬 꽃지대", floatArrayOf(PELAGIA_X + 1050f, PELAGIA_Z - 850f, 56f)),
            Triple("flower_uninhabited_mist", "안개 야생화 무인도 꽃밭", floatArrayOf(-3050f, 8100f, 76f))
        )
        for (i in islandPrefs.indices) {
            val p = islandPrefs[i]
            val pos = resolveSafeFlowerSpot(p.third[0], p.third[1], minMask = 0.14f)
            list.add(FlowerMeadowSpec(p.first, p.second, "열대 히비스커스·난초·극락조화·백합 섬 꽃밭 · 꿀벌과 나비", pos[0], pos[1], p.third[2], false, FlowerMeadowStyle.TROPICAL_ORCHID, 620 + i))
        }
        list
    }
    val flowerMeadowSites: List<FlowerMeadowSpec> get() = flowerMeadowSitesCache.get()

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

    private val coastalMudflatSiteCache = ModeCached { computeCoastalSitePose(angleRad = 2.52f, inlandMask = 0.048f) }
    val coastalMudflatSite: CoastalSitePose get() = coastalMudflatSiteCache.get()

    private val mudflatSitesCache = ModeCached {
        val list = ArrayList<MudflatSpec>(20)
        if (isDonutContinentMode) {
            val cm = coastalMudflatSite
            val coastalRot = kotlin.math.atan2(cm.alongZ, cm.alongX)
            list.add(
                MudflatSpec(
                    "mudflat_coastal", "도넛 내해 갯벌 진흙지대",
                    "도넛 안쪽 원형 바다 연안 조간대 갯벌 · 반짝이는 갯골 물웅덩이 · 조개껍데기 · 목조 갯벌 잔교 · 염생 갈대숲",
                    cm.centerX, cm.centerZ, 86f, 62f, coastalRot,
                    true, MudflatStyle.COASTAL_TIDAL_FLAT, hasBoardwalk = true, seed = 906
                )
            )
            for ((idx, item) in DonutContinentSpec.outerMudflatPrefs.withIndex()) {
                val cfg = item.third.first
                val pos = resolveSafeMudflatSpot(cfg[0], cfg[1])
                list.add(
                    MudflatSpec(
                        item.first, item.second,
                        "도넛 초대륙 저지대 광활한 진흙 습지 · 젖은 진흙 웅덩이 · 부들·갈대 군락과 버드나무",
                        pos[0], pos[1], cfg[2], cfg[3], cfg[4],
                        false, item.third.second, hasBoardwalk = item.third.third, seed = 998 + idx
                    )
                )
            }
            return@ModeCached list
        }
        if (isFourContinentsMode) {
            val cm = coastalMudflatSite
            val coastalRot = kotlin.math.atan2(cm.alongZ, cm.alongX)
            list.add(
                MudflatSpec(
                    "mudflat_coastal", "사대 대륙 연안 갯벌 진흙지대",
                    "북서 대륙 연안 조간대 갯벌 · 반짝이는 갯골 물웅덩이 · 조개껍데기 · 목조 갯벌 잔교 · 염생 갈대숲",
                    cm.centerX, cm.centerZ, 84f, 60f, coastalRot,
                    true, MudflatStyle.COASTAL_TIDAL_FLAT, hasBoardwalk = true, seed = 905
                )
            )
            for ((idx, item) in FourContinentsSpec.outerMudflatPrefs.withIndex()) {
                val cfg = item.third.first
                val pos = resolveSafeMudflatSpot(cfg[0], cfg[1])
                list.add(
                    MudflatSpec(
                        item.first, item.second,
                        "사대 대륙 저지대 광활한 진흙 습지 · 젖은 진흙 웅덩이 · 부들·갈대 군락과 버드나무",
                        pos[0], pos[1], cfg[2], cfg[3], cfg[4],
                        false, item.third.second, hasBoardwalk = item.third.third, seed = 990 + idx
                    )
                )
            }
            return@ModeCached list
        }
        if (isCentralSeaMode) {
            val cm = coastalMudflatSite
            val coastalRot = kotlin.math.atan2(cm.alongZ, cm.alongX)
            list.add(
                MudflatSpec(
                    "mudflat_coastal", "중앙 내해 갯벌 진흙지대",
                    "중앙 원형 바다 연안 조간대 갯벌 · 반짝이는 갯골 물웅덩이 · 조개껍데기 · 목조 갯벌 잔교 · 염생 갈대숲",
                    cm.centerX, cm.centerZ, 84f, 60f, coastalRot,
                    true, MudflatStyle.COASTAL_TIDAL_FLAT, hasBoardwalk = true, seed = 904
                )
            )
            for ((idx, item) in CentralSeaSpec.outerMudflatPrefs.withIndex()) {
                val cfg = item.third.first
                val pos = resolveSafeMudflatSpot(cfg[0], cfg[1])
                list.add(
                    MudflatSpec(
                        item.first, item.second,
                        "중앙 내해 대륙 저지대 광활한 진흙 습지 · 젖은 진흙 웅덩이 · 부들·갈대 군락과 버드나무",
                        pos[0], pos[1], cfg[2], cfg[3], cfg[4],
                        false, item.third.second, hasBoardwalk = item.third.third, seed = 980 + idx
                    )
                )
            }
            return@ModeCached list
        }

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

        if (isRealEarthMode) {
            for ((idx, item) in RealEarthSpec.outerMudflatPrefs.withIndex()) {
                val cfg = item.third.first
                val pos = resolveSafeMudflatSpot(cfg[0], cfg[1])
                list.add(
                    MudflatSpec(
                        item.first, item.second,
                        "지구 대륙 연안·범람원 진흙 습지 · 젖은 진흙 웅덩이 · 부들·갈대 군락과 버드나무",
                        pos[0], pos[1], cfg[2], cfg[3], cfg[4],
                        false, item.third.second, hasBoardwalk = item.third.third, seed = 960 + idx
                    )
                )
            }
            return@ModeCached list
        }
        if (isSupercontinentMode) {
            for ((idx, item) in SupercontinentSpec.outerMudflatPrefs.withIndex()) {
                val cfg = item.third.first
                val pos = resolveSafeMudflatSpot(cfg[0], cfg[1])
                list.add(
                    MudflatSpec(
                        item.first, item.second,
                        "초대륙 저지대 광활한 진흙 습지 · 젖은 진흙 웅덩이 · 부들·갈대 군락과 버드나무",
                        pos[0], pos[1], cfg[2], cfg[3], cfg[4],
                        false, item.third.second, hasBoardwalk = item.third.third, seed = 940 + idx
                    )
                )
            }
            return@ModeCached list
        }

        // 9-16. All 8 Outer Continents — 1 Signature Sprawling Mudflat / Bog Zone per Continent!
        val outerMuds = arrayOf(
            Triple("mudflat_valeria", "발레리아 늪지 진흙지대", Triple(floatArrayOf(-4500f + VALERIA_DX, -11200f + VALERIA_DZ, 88f, 68f, 0.30f), MudflatStyle.ALLUVIAL_MARSH, true)),
            Triple("mudflat_sylvania", "실바니아 점토 진흙지대", Triple(floatArrayOf(2200f + SYLVANIA_DX, 12100f + SYLVANIA_DZ, 88f, 68f, -0.25f), MudflatStyle.CLAY_BOG, true)),
            Triple("mudflat_avalon", "아발론 계곡 진흙지대", Triple(floatArrayOf(-17200f + AVALON_DX, 3000f + AVALON_DZ, 88f, 66f, 0.48f), MudflatStyle.ALLUVIAL_MARSH, false)),
            Triple("mudflat_eldoria", "엘도리아 내해 갯벌 진흙지대", Triple(floatArrayOf(16100f + ELDORIA_DX, 1200f + ELDORIA_DZ, 90f, 68f, -0.32f), MudflatStyle.COASTAL_TIDAL_FLAT, true)),
            Triple("mudflat_verdantia", "베르단티아 맹그로브 진흙지대", Triple(floatArrayOf(12600f + VERDANTIA_DX, 14600f + VERDANTIA_DZ, 94f, 74f, 0.18f), MudflatStyle.TROPICAL_MANGROVE_MUD, false)),
            Triple("mudflat_saharania", "사하라니아 오아시스 점토 진흙지대", Triple(floatArrayOf(-16800f + SAHARANIA_DX, 9400f + SAHARANIA_DZ, 84f, 64f, -0.50f), MudflatStyle.CLAY_BOG, false)),
            Triple("mudflat_solaris", "솔라리스 붉은 점토 진흙지대", Triple(floatArrayOf(15200f + SOLARIS_DX, -11000f + SOLARIS_DZ, 84f, 64f, 0.38f), MudflatStyle.RED_CLAY_MIRE, false)),
            Triple("mudflat_nordheim", "노르드하임 북방 이탄 진흙지대", Triple(floatArrayOf(-18500f + NORDHEIM_DX, -8200f + NORDHEIM_DZ, 86f, 66f, -0.15f), MudflatStyle.PEAT_FEN, false))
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
    val mudflatSites: List<MudflatSpec> get() = mudflatSitesCache.get()

    // =========================================================================
    // FOSSIL TERRAIN ("화석 지형") & ANCIENT RUINS TERRAIN ("유적 지형")
    // Placed across ALL 5 map modes (9 Continents, Supercontinent, Real Earth,
    // Central Sea, Four Continents) with hero excavation / ruin landmarks near
    // spawn plus rich regional sites on every continent.
    // =========================================================================
    enum class FossilStyle {
        DINOSAUR_BADLANDS,   // Ochre & terracotta sandstone dig with giant theropod/sauropod skeleton
        LIMESTONE_QUARRY,    // Pale cream stratified limestone shelves with giant ribbed leviathan & ammonites
        AMMONITE_SHALE,      // Slate-ochre marine fossil shale with giant spiral ammonites & trilobite slabs
        LEVIATHAN_BASIN      // Sun-bleached chalk-sandstone basin with massive curved fossil ribcage & expedition camp
    }

    data class FossilSiteSpec(
        val id: String,
        val nameKo: String,
        val subtitleKo: String,
        val x: Float,
        val z: Float,
        val rx: Float,
        val rz: Float,
        val rot: Float,
        val isAurelia: Boolean,
        val style: FossilStyle,
        val hasDigCamp: Boolean,
        val seed: Int
    )

    enum class RuinsStyle {
        CLASSICAL_TEMPLE,    // Fluted marble/limestone colonnade, broken pediment, fallen drums & sunken steps
        SUNKEN_CITADEL,      // Weathered stone triumphal arch, ruined fortress walls, overgrown courtyard & rainwater pool
        MEGALITH_SANCTUARY,  // Ancient stone circle, carved obelisk, altar dais & mossy flagstones
        ANCIENT_AQUEDUCT     // Broken multi-arch stone aqueduct colonnade, mossy basin & crumbling watch-pillar
    }

    data class RuinsSiteSpec(
        val id: String,
        val nameKo: String,
        val subtitleKo: String,
        val x: Float,
        val z: Float,
        val rx: Float,
        val rz: Float,
        val rot: Float,
        val isAurelia: Boolean,
        val style: RuinsStyle,
        val hasWaterPool: Boolean,
        val seed: Int
    )

    private fun resolveSafeArcheologySpot(
        prefX: Float,
        prefZ: Float,
        minMask: Float = 0.16f,
        avoidPoints: List<FloatArray> = emptyList(),
        allowCloseToAureliaOutskirts: Boolean = false
    ): FloatArray {
        val hw = activeHalfW - 420f
        val hd = activeHalfD - 420f
        fun isSpotValid(px: Float, pz: Float, maskReq: Float): Boolean {
            if (abs(px) >= hw || abs(pz) >= hd) return false
            if (continentMask(px, pz) < maskReq) return false
            val s = sampleTerrain(px, pz)
            if (s.waterDepth > 0f || s.height < 1.5f || s.height > 142f) return false
            if (hasLockedCentralVillage) {
                val minCore = if (allowCloseToAureliaOutskirts) 205f else 310f
                if (abs(px) < minCore && abs(pz) < minCore) return false
                if (isNearCitadelWall(px, pz, 54f)) return false
                if (isNearHarborOrShipyard(px, pz, 98f)) return false
                if (isNearCoastalEstate(px, pz, 85f)) return false
                if (emeraldLakeNormDist(px, pz) < 1.48f) return false
            }
            if (isOnCentralAureliaMountain(px, pz, margin = 128f)) return false
            if (isNearAnyExpandedRiver(px, pz, extraMargin = 128f)) return false
            for (l in expandedLakes) {
                if (hypot(px - l.x, pz - l.z) < max(l.rx, l.rz) + 115f) return false
            }
            for (fm in flowerMeadowSites) {
                if (hypot(px - fm.x, pz - fm.z) < fm.radius + 92f) return false
            }
            for (mf in mudflatSites) {
                if (hypot(px - mf.x, pz - mf.z) < max(mf.rx, mf.rz) + 92f) return false
            }
            for (pt in avoidPoints) {
                if (hypot(px - pt[0], pz - pt[1]) < 215f) return false
            }
            return true
        }
        if (isSpotValid(prefX, prefZ, minMask)) return floatArrayOf(prefX, prefZ)
        for (ring in 1..20) {
            val rad = ring * 135f
            val spokes = 12
            for (k in 0 until spokes) {
                val a = k * (PI.toFloat() * 2f / spokes) + ring * 0.37f
                val cx = prefX + cos(a) * rad
                val cz = prefZ + sin(a) * rad
                if (isSpotValid(cx, cz, minMask)) return floatArrayOf(cx, cz)
            }
        }
        for (ring in 1..24) {
            val rad = ring * 260f
            for (k in 0 until 12) {
                val a = k * (PI.toFloat() * 2f / 12f) + ring * 0.53f
                val cx = prefX + cos(a) * rad
                val cz = prefZ + sin(a) * rad
                if (isSpotValid(cx, cz, 0.08f)) return floatArrayOf(cx, cz)
            }
        }
        return floatArrayOf(prefX, prefZ)
    }

    private data class ArcheologySeedCfg(
        val id: String,
        val nameKo: String,
        val subtitleKo: String,
        val prefX: Float,
        val prefZ: Float,
        val rx: Float,
        val rz: Float,
        val rot: Float,
        val isAurelia: Boolean,
        val styleIdx: Int,
        val featureFlag: Boolean,
        val seed: Int,
        val closeOutskirts: Boolean = false
    )

    private val fossilSitesCache = ModeCached {
        val placed = ArrayList<FloatArray>(16)
        val out = ArrayList<FossilSiteSpec>(16)
        val styles = FossilStyle.entries
        fun addAll(cfgs: List<ArcheologySeedCfg>) {
            for (cfg in cfgs) {
                val pos = resolveSafeArcheologySpot(
                    prefX = cfg.prefX,
                    prefZ = cfg.prefZ,
                    minMask = if (cfg.closeOutskirts) 0.14f else 0.18f,
                    avoidPoints = placed,
                    allowCloseToAureliaOutskirts = cfg.closeOutskirts
                )
                placed.add(pos)
                out.add(
                    FossilSiteSpec(
                        id = cfg.id,
                        nameKo = cfg.nameKo,
                        subtitleKo = cfg.subtitleKo,
                        x = pos[0],
                        z = pos[1],
                        rx = cfg.rx,
                        rz = cfg.rz,
                        rot = cfg.rot,
                        isAurelia = cfg.isAurelia,
                        style = styles[cfg.styleIdx % styles.size],
                        hasDigCamp = cfg.featureFlag,
                        seed = cfg.seed
                    )
                )
            }
        }

        when {
            isDonutContinentMode -> {
                addAll(
                    listOf(
                        ArcheologySeedCfg("fossil_hero", "도넛 남부 공룡 화석 지대", "남부 내해 구릉 층상 사암 퇴적 분지 · 거대 공룡 전신 골격 화석 · 나선형 암모나이트 · 왕립 발굴 캠프", DonutContinentSpec.SPAWN_X + 2_750f, DonutContinentSpec.SPAWN_Z + 1_450f, 76f, 60f, 0.24f, true, 0, true, 7601),
                        ArcheologySeedCfg("fossil_dn_sw", "도넛 남서 석회암 화석 지대", "층상 석회암 퇴적 구덩이 · 거대 고대 해룡 늑골·척추 화석 · 발굴 도르래와 통로", -34_000f, 34_000f, 74f, 58f, -0.45f, false, 1, true, 7602),
                        ArcheologySeedCfg("fossil_dn_west", "도넛 서부 암모나이트 화석지", "고대 해저 셰일층 · 거대 암모나이트·삼엽충 화석 석판 · 탐사 천막", -58_500f, -6_800f, 72f, 56f, 0.36f, false, 2, true, 7603),
                        ArcheologySeedCfg("fossil_dn_nw", "도넛 북서 리바이어던 화석 분지", "황백색 퇴적암 분지 · 거대 고생물 골격 화석 · 측량 격자와 표본 상자", -42_000f, -42_000f, 74f, 58f, -0.28f, false, 3, true, 7604),
                        ArcheologySeedCfg("fossil_dn_north", "도넛 북부 왕관 공룡 화석 지대", "북부 외환 붉은 사암층 · 거대 공룡 두개골과 갈비뼈 아치 · 발굴 캠프", 5_400f, -59_200f, 74f, 58f, 0.52f, false, 0, true, 7605),
                        ArcheologySeedCfg("fossil_dn_ne", "도넛 북동 알프스 석회암 화석지", "계단식 석회암 지층 · 거대 공룡 척추 화석과 암모나이트 암반", 42_600f, -41_400f, 72f, 56f, -0.18f, false, 1, false, 7606),
                        ArcheologySeedCfg("fossil_dn_east", "도넛 동부 비취 셰일 화석 지대", "고대 내해 셰일 퇴적지 · 거대 나선형 암모나이트 화석 · 탐사 기중기", 58_400f, 6_600f, 72f, 56f, 0.64f, false, 2, true, 7607),
                        ArcheologySeedCfg("fossil_dn_se", "도넛 남동 진주 화석 분지", "황토 사암 화석 발굴지 · 반쯤 드러난 거대 흉곽 화석 · 발굴 캠프", 35_200f, 34_600f, 72f, 58f, -0.50f, false, 3, true, 7608)
                    )
                )
            }
            isFourContinentsMode -> {
                val nwHero = FourContinentsSpec.pointRelativeToCoast(FourContinentsSpec.NW, 0.88f, 2_800f)
                val nwWest = FourContinentsSpec.pointRelativeToCoast(FourContinentsSpec.NW, 2.75f, 4_200f)
                val neSouth = FourContinentsSpec.pointRelativeToCoast(FourContinentsSpec.NE, 2.10f, 3_600f)
                val neNorth = FourContinentsSpec.pointRelativeToCoast(FourContinentsSpec.NE, -0.85f, 3_800f)
                val swNorth = FourContinentsSpec.pointRelativeToCoast(FourContinentsSpec.SW, -0.65f, 3_600f)
                val swSouth = FourContinentsSpec.pointRelativeToCoast(FourContinentsSpec.SW, 1.35f, 3_400f)
                val seWest = FourContinentsSpec.pointRelativeToCoast(FourContinentsSpec.SE, -2.55f, 3_800f)
                val seEast = FourContinentsSpec.pointRelativeToCoast(FourContinentsSpec.SE, 0.35f, 3_600f)
                addAll(
                    listOf(
                        ArcheologySeedCfg("fossil_hero", "아우렐리아 공룡 화석 지대", "층상 석회암·사암 퇴적 분지 · 거대 공룡 전신 골격 화석 · 나선형 암모나이트 석판 · 고생물 발굴 천막과 도르래 기중기", nwHero[0], nwHero[1], 72f, 56f, 0.28f, true, 0, true, 7101),
                        ArcheologySeedCfg("fossil_fc_nw_shale", "북서 대륙 암모나이트 화석 지대", "고대 해저 셰일 퇴적층 · 초대형 암모나이트·삼엽충 화석 암반 · 고생물 탐사대 발굴지", nwWest[0], nwWest[1], 68f, 54f, -0.42f, false, 2, true, 7102),
                        ArcheologySeedCfg("fossil_fc_ne_ridge", "발레리아 석회암 화석 협곡", "하얀 석회암 계단식 퇴적층 · 거대 고대 해룡 늑골 화석 · 발굴 측량 말뚝과 나무 통로", neSouth[0], neSouth[1], 70f, 56f, 0.55f, false, 1, true, 7103),
                        ArcheologySeedCfg("fossil_fc_ne_north", "발레리아 북부 고생물 화석 분지", "황토 사암 화석 구릉 · 거대 용각류 척추·갈비뼈 화석 · 암모나이트 표본 상자", neNorth[0], neNorth[1], 66f, 52f, -0.20f, false, 3, false, 7104),
                        ArcheologySeedCfg("fossil_fc_sw_amber", "아발론 붉은 사암 화석 지대", "붉은 황토 퇴적 지반 · 거대 육식 공룡 두개골과 척추 화석 · 발굴 천막과 크레인", swNorth[0], swNorth[1], 72f, 56f, 0.18f, false, 0, true, 7105),
                        ArcheologySeedCfg("fossil_fc_sw_horn", "아발론 남부 리바이어던 화석지", "고대 퇴적암 분지 · 반쯤 드러난 거대 흉곽 화석 · 암모나이트 화석군", swSouth[0], swSouth[1], 66f, 52f, -0.62f, false, 3, false, 7106),
                        ArcheologySeedCfg("fossil_fc_se_jade", "엘도리아 석회암 화석 지대", "층상 석회암 발굴 구덩이 · 거대 공룡 골격과 암모나이트 석판 · 학술 탐사 캠프", seWest[0], seWest[1], 70f, 54f, 0.44f, false, 1, true, 7107),
                        ArcheologySeedCfg("fossil_fc_se_claw", "엘도리아 동부 셰일 화석 구릉", "고대 해저 셰일 지층 · 거대 나선형 암모나이트와 화석 골격 · 표본 채집지", seEast[0], seEast[1], 66f, 52f, -0.35f, false, 2, false, 7108)
                    )
                )
            }
            isCentralSeaMode -> {
                addAll(
                    listOf(
                        ArcheologySeedCfg("fossil_hero", "중앙 내해 공룡 화석 지대", "남부 내해 구릉 층상 사암 퇴적 분지 · 거대 공룡 전신 골격 화석 · 나선형 암모나이트 · 왕립 발굴 캠프", CentralSeaSpec.SPAWN_X + 2_650f, CentralSeaSpec.SPAWN_Z + 1_350f, 74f, 58f, 0.24f, true, 0, true, 7201),
                        ArcheologySeedCfg("fossil_cs_sw", "남서 내해 석회암 화석 지대", "층상 석회암 퇴적 구덩이 · 거대 고대 해룡 늑골·척추 화석 · 발굴 도르래와 통로", -29_500f, 22_800f, 72f, 56f, -0.45f, false, 1, true, 7202),
                        ArcheologySeedCfg("fossil_cs_west", "서부 대평원 암모나이트 화석지", "고대 해저 셰일층 · 거대 암모나이트·삼엽충 화석 석판 · 탐사 천막", -43_200f, -6_400f, 70f, 54f, 0.36f, false, 2, true, 7203),
                        ArcheologySeedCfg("fossil_cs_nw", "북서 고원 리바이어던 화석 분지", "황백색 퇴적암 분지 · 거대 고생물 골격 화석 · 측량 격자와 표본 상자", -33_800f, -25_400f, 72f, 56f, -0.28f, false, 3, true, 7204),
                        ArcheologySeedCfg("fossil_cs_north", "북부 왕관 공룡 화석 지대", "북부 내해안 붉은 사암층 · 거대 공룡 두개골과 갈비뼈 아치 · 발굴 캠프", 4_800f, -29_200f, 72f, 56f, 0.52f, false, 0, true, 7205),
                        ArcheologySeedCfg("fossil_cs_ne", "북동 햇살 석회암 화석 지대", "계단식 석회암 지층 · 거대 공룡 척추 화석과 암모나이트 암반", 34_600f, -24_800f, 70f, 54f, -0.18f, false, 1, false, 7206),
                        ArcheologySeedCfg("fossil_cs_east", "동부 비취 셰일 화석 지대", "고대 내해 셰일 퇴적지 · 거대 나선형 암모나이트 화석 · 탐사 기중기", 42_800f, 6_200f, 70f, 54f, 0.64f, false, 2, true, 7207),
                        ArcheologySeedCfg("fossil_cs_se", "남동 진주 화석 분지", "황토 사암 화석 발굴지 · 반쯤 드러난 거대 흉곽 화석 · 발굴 캠프", 31_400f, 23_200f, 70f, 56f, -0.50f, false, 3, true, 7208)
                    )
                )
            }
            else -> {
                // Hero + Aurelia Fossil Sites (shared across 9 Continents, Supercontinent, Real Earth)
                addAll(
                    listOf(
                        ArcheologySeedCfg("fossil_hero", "아노 공룡 화석 지대", "층상 사암·석회암 퇴적 분지 · 거대 공룡 전신 골격 화석 · 나선형 암모나이트 석판 · 왕립 고생물 발굴 천막과 도르래 기중기", 345f, -275f, 66f, 52f, 0.26f, true, 0, true, 7001, closeOutskirts = true),
                        ArcheologySeedCfg("fossil_au_north", "아우렐리아 북부 석회암 화석지", "하얀 층상 석회암 퇴적 구덩이 · 거대 고대 해룡 늑골·척추 화석 · 발굴 측량선과 나무 통로", -1_480f, -1_720f, 74f, 58f, -0.38f, true, 1, true, 7002),
                        ArcheologySeedCfg("fossil_au_west", "아우렐리아 서부 암모나이트 화석지", "고대 해저 셰일 지층 · 초대형 나선형 암모나이트와 삼엽충 석판 · 고생물 탐사 캠프", -2_580f, -680f, 72f, 56f, 0.48f, true, 2, true, 7003),
                        ArcheologySeedCfg("fossil_au_south", "아우렐리아 남부 리바이어던 분지", "황토 사암 화석 분지 · 거대 고생물 흉곽과 두개골 화석 · 표본 채집지", 2_120f, 1_960f, 74f, 58f, -0.22f, true, 3, false, 7004)
                    )
                )
                if (isRealEarthMode) {
                    addAll(
                        listOf(
                            ArcheologySeedCfg("fossil_earth_gobi", "고비 사막 공룡 화석 지대", "중앙아시아 붉은 사암층 · 거대 육식·초식 공룡 전신 화석 · 고생물 발굴 캠프", RealEarthSpec.lonToX(103.5f), RealEarthSpec.latToZ(43.8f), 84f, 66f, 0.22f, false, 0, true, 7301),
                            ArcheologySeedCfg("fossil_earth_hellcreek", "북미 헬크릭 공룡 화석 지대", "로키 동부 백악기 지층 · 거대 공룡 두개골과 갈비뼈 아치 · 발굴 크레인", RealEarthSpec.lonToX(-106.5f), RealEarthSpec.latToZ(47.2f), 84f, 66f, -0.34f, false, 0, true, 7302),
                            ArcheologySeedCfg("fossil_earth_haenam", "한반도 해남 공룡 화석 지대", "한반도 남부 퇴적 분지 · 거대 공룡 골격과 층상 화석 암반 · 학술 탐사 캠프", RealEarthSpec.lonToX(126.7f), RealEarthSpec.latToZ(34.7f), 74f, 58f, 0.40f, false, 1, true, 7303),
                            ArcheologySeedCfg("fossil_earth_patagonia", "파타고니아 거대 공룡 화석지", "남미 안데스 산록 사암층 · 초대형 용각류 척추·흉곽 화석 · 탐사 캠프", RealEarthSpec.lonToX(-69.2f), RealEarthSpec.latToZ(-40.5f), 84f, 66f, -0.48f, false, 3, true, 7304),
                            ArcheologySeedCfg("fossil_earth_jurassic", "유럽 쥐라기 해안 암모나이트 화석지", "영국·유럽 석회암 셰일층 · 거대 나선형 암모나이트와 해룡 화석 · 발굴지", RealEarthSpec.lonToX(-2.6f), RealEarthSpec.latToZ(50.8f), 76f, 60f, 0.16f, false, 2, true, 7305),
                            ArcheologySeedCfg("fossil_earth_solnhofen", "중부 유럽 석회암 화석 지대", "졸른호펜 층상 석회암 채석지 · 정밀 고생물 골격·암모나이트 화석", RealEarthSpec.lonToX(11.1f), RealEarthSpec.latToZ(48.9f), 76f, 60f, -0.25f, false, 1, false, 7306),
                            ArcheologySeedCfg("fossil_earth_kemkem", "사하라 켐켐 거대 화석 지대", "북아프리카 붉은 사암 퇴적지 · 거대 공룡 골격 화석 · 사막 발굴 캠프", RealEarthSpec.lonToX(-4.5f), RealEarthSpec.latToZ(30.8f), 84f, 66f, 0.55f, false, 0, true, 7307),
                            ArcheologySeedCfg("fossil_earth_outback", "호주 아웃백 고생물 화석 분지", "호주 내륙 적갈색 퇴적층 · 거대 고대 척추·늑골 화석 · 탐사대 캠프", RealEarthSpec.lonToX(142.8f), RealEarthSpec.latToZ(-23.0f), 82f, 64f, -0.30f, false, 3, true, 7308)
                        )
                    )
                } else if (isSupercontinentMode) {
                    val s = SupercontinentSpec.FEATURE_SCALE
                    addAll(
                        listOf(
                            ArcheologySeedCfg("fossil_sc_nw", "초대륙 북서 공룡 화석 협곡", "붉은 사암 퇴적 분지 · 거대 공룡 골격 화석 · 발굴 캠프", -6_800f * s, -7_400f * s, 82f, 64f, 0.25f, false, 0, true, 7401),
                            ArcheologySeedCfg("fossil_sc_north", "초대륙 북부 석회암 화석지", "하얀 석회암 계단층 · 거대 해룡 늑골 화석 · 발굴 기중기", 2_400f * s, -9_800f * s, 82f, 64f, -0.38f, false, 1, true, 7402),
                            ArcheologySeedCfg("fossil_sc_ne", "초대륙 북동 암모나이트 분지", "고대 해저 셰일층 · 거대 나선형 암모나이트와 삼엽충 화석", 9_400f * s, -6_200f * s, 80f, 62f, 0.44f, false, 2, true, 7403),
                            ArcheologySeedCfg("fossil_sc_east", "초대륙 동부 리바이어던 화석지", "황토 퇴적 분지 · 초대형 고생물 척추·흉곽 화석 · 발굴 천막", 11_600f * s, 1_800f * s, 82f, 64f, -0.22f, false, 3, true, 7404),
                            ArcheologySeedCfg("fossil_sc_se", "초대륙 남동 사암 화석 지대", "적갈색 사암 화석지 · 거대 공룡 두개골과 갈비뼈 화석", 7_200f * s, 8_600f * s, 80f, 62f, 0.56f, false, 0, false, 7405),
                            ArcheologySeedCfg("fossil_sc_south", "초대륙 남부 석회암 화석 분지", "층상 석회암 발굴 구덩이 · 거대 골격과 암모나이트 석판", -1_800f * s, 10_200f * s, 80f, 64f, -0.45f, false, 1, true, 7406),
                            ArcheologySeedCfg("fossil_sc_sw", "초대륙 남서 셰일 화석 지대", "고대 셰일 퇴적층 · 초대형 암모나이트 화석군 · 탐사 캠프", -9_600f * s, 6_800f * s, 80f, 62f, 0.30f, false, 2, true, 7407),
                            ArcheologySeedCfg("fossil_sc_west", "초대륙 서부 공룡 화석 분지", "황백색 사암 분지 · 거대 공룡 전신 화석 · 표본 채집소", -11_200f * s, -1_400f * s, 82f, 64f, -0.18f, false, 3, false, 7408)
                        )
                    )
                } else {
                    // 8 Outer Continents — 1 Signature Fossil Excavation Zone per Continent!
                    addAll(
                        listOf(
                            ArcheologySeedCfg("fossil_valeria", "발레리아 석회암 화석 지대", "발레리아 구릉 층상 석회암 · 거대 고대 용각류 골격 화석 · 왕립 발굴 캠프", -1_200f + VALERIA_DX, -12_400f + VALERIA_DZ, 82f, 64f, 0.32f, false, 1, true, 7501),
                            ArcheologySeedCfg("fossil_sylvania", "실바니아 고대 숲 화석 분지", "실바니아 퇴적 분지 · 이끼 낀 거대 공룡 척추·갈비뼈 화석 · 암모나이트 석판", -2_400f + SYLVANIA_DX, 11_400f + SYLVANIA_DZ, 80f, 62f, -0.28f, false, 2, true, 7502),
                            ArcheologySeedCfg("fossil_avalon", "아발론 황금 사암 화석 지대", "아발론 고원 사암층 · 거대 육식 공룡 두개골과 흉곽 화석 · 발굴 기중기", -15_800f + AVALON_DX, -1_600f + AVALON_DZ, 82f, 64f, 0.44f, false, 0, true, 7503),
                            ArcheologySeedCfg("fossil_eldoria", "엘도리아 해저 셰일 화석 지대", "엘도리아 고대 내해 셰일층 · 초대형 암모나이트와 해룡 화석 · 발굴 캠프", 14_800f + ELDORIA_DX, -2_200f + ELDORIA_DZ, 82f, 64f, -0.36f, false, 2, true, 7504),
                            ArcheologySeedCfg("fossil_verdantia", "베르단티아 밀림 화석 분지", "열대 퇴적암 분지 · 반쯤 드러난 거대 리바이어던 골격 화석 · 탐사 캠프", 11_400f + VERDANTIA_DX, 12_200f + VERDANTIA_DZ, 84f, 66f, 0.20f, false, 3, true, 7505),
                            ArcheologySeedCfg("fossil_saharania", "사하라니아 사막 공룡 화석 지대", "황금 사막 붉은 사암층 · 거대 공룡 전신 골격 화석 · 사막 발굴 천막", -14_200f + SAHARANIA_DX, 12_400f + SAHARANIA_DZ, 84f, 66f, -0.48f, false, 0, true, 7506),
                            ArcheologySeedCfg("fossil_solaris", "솔라리스 적색 협곡 화석 지대", "솔라리스 붉은 협곡 퇴적층 · 거대 공룡 갈비뼈 아치와 두개골 · 도르래 기중기", 13_400f + SOLARIS_DX, -12_800f + SOLARIS_DZ, 84f, 66f, 0.36f, false, 0, true, 7507),
                            ArcheologySeedCfg("fossil_nordheim", "노르드하임 빙하 석회암 화석지", "북방 고원 석회암 퇴적층 · 거대 고대 해룡·매머드급 골격 화석 · 탐사 캠프", -15_400f + NORDHEIM_DX, -10_600f + NORDHEIM_DZ, 82f, 64f, -0.22f, false, 1, true, 7508)
                        )
                    )
                }
            }
        }
        out
    }
    val fossilSites: List<FossilSiteSpec> get() = fossilSitesCache.get()

    private val ruinsSitesCache = ModeCached {
        val placed = ArrayList<FloatArray>(32)
        for (fs in fossilSites) placed.add(floatArrayOf(fs.x, fs.z))
        val out = ArrayList<RuinsSiteSpec>(16)
        val styles = RuinsStyle.entries
        fun addAll(cfgs: List<ArcheologySeedCfg>) {
            for (cfg in cfgs) {
                val pos = resolveSafeArcheologySpot(
                    prefX = cfg.prefX,
                    prefZ = cfg.prefZ,
                    minMask = if (cfg.closeOutskirts) 0.14f else 0.18f,
                    avoidPoints = placed,
                    allowCloseToAureliaOutskirts = cfg.closeOutskirts
                )
                placed.add(pos)
                out.add(
                    RuinsSiteSpec(
                        id = cfg.id,
                        nameKo = cfg.nameKo,
                        subtitleKo = cfg.subtitleKo,
                        x = pos[0],
                        z = pos[1],
                        rx = cfg.rx,
                        rz = cfg.rz,
                        rot = cfg.rot,
                        isAurelia = cfg.isAurelia,
                        style = styles[cfg.styleIdx % styles.size],
                        hasWaterPool = cfg.featureFlag,
                        seed = cfg.seed
                    )
                )
            }
        }

        when {
            isDonutContinentMode -> {
                addAll(
                    listOf(
                        ArcheologySeedCfg("ruins_hero", "도넛 남부 고대 신전 유적", "남부 내해 전망 대리석 열주 신전 · 반파된 박공과 쓰러진 기둥 · 석조 개선문 · 고인 빗물 연못과 고목", DonutContinentSpec.SPAWN_X - 2_850f, DonutContinentSpec.SPAWN_Z + 1_350f, 78f, 62f, -0.22f, true, 0, true, 8601),
                        ArcheologySeedCfg("ruins_dn_se", "도넛 남동 외해 성채 유적", "무너진 석조 아치 관문 · 허물어진 망루와 이끼 낀 중정 연못", 43_200f, 43_200f, 76f, 60f, 0.38f, false, 1, true, 8602),
                        ArcheologySeedCfg("ruins_dn_east", "도넛 동부 비취 거석 성소 유적", "고대 원형 삼석탑 거석열 · 조각 오벨리스크와 이끼 낀 석판 광장", 60_200f, -6_200f, 74f, 58f, -0.44f, false, 2, false, 8603),
                        ArcheologySeedCfg("ruins_dn_ne", "도넛 북동 고원 수로교 유적", "끊어진 고대 석조 아치 수로교 · 이끼 낀 석조 수조와 쓰러진 기둥", 34_200f, -34_200f, 76f, 60f, 0.28f, false, 3, true, 8604),
                        ArcheologySeedCfg("ruins_dn_north", "도넛 북부 왕관 신전 유적", "북부 내해안 고전 열주 신전 · 반파된 박공 지붕과 대리석 계단", -5_800f, -38_400f, 76f, 60f, -0.32f, false, 0, true, 8605),
                        ArcheologySeedCfg("ruins_dn_nw", "도넛 북서 침엽 성채 유적", "침엽수림 속 무너진 고대 석조 요새 아치 · 빗물 웅덩이와 석재 폐허", -44_600f, -40_800f, 74f, 58f, 0.50f, false, 1, true, 8606),
                        ArcheologySeedCfg("ruins_dn_west", "도넛 서부 대평원 거석 유적", "광활한 평원 위 고대 환상열석과 조각 방첨탑 · 제단 기단", -60_200f, 6_400f, 74f, 58f, -0.18f, false, 2, false, 8607),
                        ArcheologySeedCfg("ruins_dn_sw", "도넛 남서 외환 수로교 유적", "고대 제국 석조 아치 수로교 폐허 · 이끼 덮인 수로 기단과 고목", -43_600f, 42_800f, 74f, 58f, 0.42f, false, 3, true, 8608)
                    )
                )
            }
            isFourContinentsMode -> {
                val nwHero = FourContinentsSpec.pointRelativeToCoast(FourContinentsSpec.NW, 0.08f, 3_100f)
                val nwNorth = FourContinentsSpec.pointRelativeToCoast(FourContinentsSpec.NW, -1.65f, 3_800f)
                val neEast = FourContinentsSpec.pointRelativeToCoast(FourContinentsSpec.NE, 0.45f, 3_600f)
                val neWest = FourContinentsSpec.pointRelativeToCoast(FourContinentsSpec.NE, 2.75f, 3_400f)
                val swWest = FourContinentsSpec.pointRelativeToCoast(FourContinentsSpec.SW, 2.65f, 3_800f)
                val swEast = FourContinentsSpec.pointRelativeToCoast(FourContinentsSpec.SW, 0.35f, 3_400f)
                val seNorth = FourContinentsSpec.pointRelativeToCoast(FourContinentsSpec.SE, -1.15f, 3_600f)
                val seSouth = FourContinentsSpec.pointRelativeToCoast(FourContinentsSpec.SE, 1.45f, 3_600f)
                addAll(
                    listOf(
                        ArcheologySeedCfg("ruins_hero", "아우렐리아 고대 신전 유적", "이끼 낀 대리석 계단 기단 · 부러진 홈파기 열주와 박공 지붕 · 무너진 석조 개선문 · 빗물 반사 연못과 고목", nwHero[0], nwHero[1], 74f, 58f, -0.24f, true, 0, true, 8101),
                        ArcheologySeedCfg("ruins_fc_nw_megalith", "북서 대륙 거석 제단 유적", "고대 원형 거석열과 조각 오벨리스크 · 이끼 낀 제단 기단 · 고대 참나무 숲", nwNorth[0], nwNorth[1], 68f, 54f, 0.42f, false, 2, false, 8102),
                        ArcheologySeedCfg("ruins_fc_ne_citadel", "발레리아 침몰 성채 유적", "무너진 고대 석조 아치 성문 · 허물어진 성벽과 탑 기단 · 고인 빗물 연못", neEast[0], neEast[1], 72f, 56f, -0.36f, false, 1, true, 8103),
                        ArcheologySeedCfg("ruins_fc_ne_aqueduct", "발레리아 고대 수로교 유적", "끊어진 3연 석조 아치 수로교 · 무너진 석주 조각과 이끼 낀 석조 수조", neWest[0], neWest[1], 70f, 54f, 0.55f, false, 3, true, 8104),
                        ArcheologySeedCfg("ruins_fc_sw_temple", "아발론 태양 신전 유적", "고대 석조 열주 회랑 · 반파된 삼각 박공과 쓰러진 기둥 드럼 · 오벨리스크", swWest[0], swWest[1], 72f, 56f, 0.18f, false, 0, true, 8105),
                        ArcheologySeedCfg("ruins_fc_sw_megalith", "아발론 드루이드 거석 유적", "고대 석조 삼석탑 환상열석 · 조각된 방첨탑과 이끼 덮인 석재 바닥", swEast[0], swEast[1], 68f, 54f, -0.52f, false, 2, false, 8106),
                        ArcheologySeedCfg("ruins_fc_se_citadel", "엘도리아 비취 궁전 유적", "화려한 고대 개선문과 열주 중정 · 잔잔한 빗물 연못 · 덩굴과 고대 사이프러스", seNorth[0], seNorth[1], 72f, 56f, 0.34f, false, 1, true, 8107),
                        ArcheologySeedCfg("ruins_fc_se_aqueduct", "엘도리아 고대 석조 수로 유적", "무너진 석조 아치 수로교 · 이끼 낀 수로 기단과 쓰러진 석재", seSouth[0], seSouth[1], 68f, 54f, -0.40f, false, 3, true, 8108)
                    )
                )
            }
            isCentralSeaMode -> {
                addAll(
                    listOf(
                        ArcheologySeedCfg("ruins_hero", "중앙 내해 고대 신전 유적", "남부 내해 전망 대리석 열주 신전 · 반파된 박공과 쓰러진 기둥 · 석조 개선문 · 고인 빗물 연못과 고목", CentralSeaSpec.SPAWN_X - 2_750f, CentralSeaSpec.SPAWN_Z + 1_250f, 76f, 60f, -0.22f, true, 0, true, 8201),
                        ArcheologySeedCfg("ruins_cs_se", "남동 해안 고대 성채 유적", "무너진 석조 아치 관문 · 허물어진 망루와 이끼 낀 중정 연못", 27_600f, 24_800f, 74f, 58f, 0.38f, false, 1, true, 8202),
                        ArcheologySeedCfg("ruins_cs_east", "동부 비취 거석 성소 유적", "고대 원형 삼석탑 거석열 · 조각 오벨리스크와 이끼 낀 석판 광장", 44_600f, -5_600f, 72f, 56f, -0.44f, false, 2, false, 8203),
                        ArcheologySeedCfg("ruins_cs_ne", "북동 고원 수로교 유적", "끊어진 고대 석조 아치 수로교 · 이끼 낀 석조 수조와 쓰러진 기둥", 32_800f, -26_400f, 74f, 58f, 0.28f, false, 3, true, 8204),
                        ArcheologySeedCfg("ruins_cs_north", "북부 왕관 신전 유적", "북부 내해안 고전 열주 신전 · 반파된 박공 지붕과 대리석 계단", -5_600f, -29_800f, 74f, 58f, -0.32f, false, 0, true, 8205),
                        ArcheologySeedCfg("ruins_cs_nw", "북서 침엽 성채 유적", "침엽수림 속 무너진 고대 석조 요새 아치 · 빗물 웅덩이와 석재 폐허", -35_200f, -23_800f, 72f, 56f, 0.50f, false, 1, true, 8206),
                        ArcheologySeedCfg("ruins_cs_west", "서부 대평원 거석 유적", "광활한 평원 위 고대 환상열석과 조각 방첨탑 · 제단 기단", -44_800f, 5_800f, 72f, 56f, -0.18f, false, 2, false, 8207),
                        ArcheologySeedCfg("ruins_cs_sw", "남서 구릉 수로교 유적", "고대 제국 석조 아치 수로교 폐허 · 이끼 덮인 수로 기단과 고목", -32_400f, 24_600f, 72f, 56f, 0.42f, false, 3, true, 8208)
                    )
                )
            }
            else -> {
                // Hero + Aurelia Ancient Ruins Sites (shared across 9 Continents, Supercontinent, Real Earth)
                addAll(
                    listOf(
                        ArcheologySeedCfg("ruins_hero", "아노 고대 신전 유적", "이끼 낀 대리석 계단 기단 · 부러진 홈파기 열주와 반파된 박공 · 무너진 석조 개선문 · 빗물 반사 연못과 고대 참나무", -350f, 265f, 68f, 54f, -0.26f, true, 0, true, 8001, closeOutskirts = true),
                        ArcheologySeedCfg("ruins_au_east", "아우렐리아 동부 성채 유적", "무너진 고대 석조 아치 성문 · 허물어진 성벽과 석탑 기단 · 빗물 고인 중정 연못", 2_380f, -1_220f, 76f, 60f, 0.36f, true, 1, true, 8002),
                        ArcheologySeedCfg("ruins_au_north", "아우렐리아 북부 거석 성소", "고대 원형 삼석탑 거석열과 조각 오벨리스크 · 이끼 덮인 제단 광장", 1_560f, -2_180f, 74f, 58f, -0.44f, true, 2, false, 8003),
                        ArcheologySeedCfg("ruins_au_west", "아우렐리아 서부 수로교 유적", "끊어진 3연 석조 아치 수로교 · 무너진 석주 조각과 이끼 낀 석조 수조", -2_460f, 1_840f, 76f, 60f, 0.22f, true, 3, true, 8004)
                    )
                )
                if (isRealEarthMode) {
                    addAll(
                        listOf(
                            ArcheologySeedCfg("ruins_earth_athens", "그리스 파르테논 신전 유적", "지중해 대리석 열주 신전 · 반파된 삼각 박공과 쓰러진 기둥 드럼 · 고대 광장", RealEarthSpec.lonToX(23.7f), RealEarthSpec.latToZ(38.0f), 82f, 66f, 0.18f, false, 0, true, 8301),
                            ArcheologySeedCfg("ruins_earth_rome", "로마 포룸·수로교 유적", "고대 로마 석조 개선문과 끊어진 아치 수로교 · 대리석 열주 회랑", RealEarthSpec.lonToX(12.5f), RealEarthSpec.latToZ(41.9f), 82f, 66f, -0.28f, false, 3, true, 8302),
                            ArcheologySeedCfg("ruins_earth_luxor", "이집트 카르나크·오벨리스크 유적", "나일강변 사암 거대 열주와 조각 오벨리스크 · 석조 관문과 성소 연못", RealEarthSpec.lonToX(32.6f), RealEarthSpec.latToZ(25.7f), 86f, 68f, 0.34f, false, 2, true, 8303),
                            ArcheologySeedCfg("ruins_earth_gyeongju", "한반도 경주 고대 왕궁 유적", "천년 고도 석조 기단과 연못 정원 · 고대 석탑·석축 유적과 고목", RealEarthSpec.lonToX(129.2f), RealEarthSpec.latToZ(35.8f), 76f, 60f, -0.22f, false, 1, true, 8304),
                            ArcheologySeedCfg("ruins_earth_machupicchu", "안데스 마추픽추 석조 유적", "고산 계단식 석조 신전과 제단 광장 · 무너진 아치와 이끼 낀 석벽", RealEarthSpec.lonToX(-72.5f), RealEarthSpec.latToZ(-13.2f), 84f, 66f, 0.45f, false, 1, true, 8305),
                            ArcheologySeedCfg("ruins_earth_chichen", "유카탄 고대 마야 신전 유적", "열대 밀림 속 계단식 석조 제단과 열주 회랑 · 조각 석비와 성소 연못", RealEarthSpec.lonToX(-88.6f), RealEarthSpec.latToZ(20.7f), 84f, 66f, -0.36f, false, 2, true, 8306),
                            ArcheologySeedCfg("ruins_earth_angkor", "동남아 앙코르 밀림 사원 유적", "거대 고목 뿌리가 감싼 석조 아치 회랑 · 반사 연못과 무너진 석탑", RealEarthSpec.lonToX(103.9f), RealEarthSpec.latToZ(13.4f), 86f, 68f, 0.26f, false, 1, true, 8307),
                            ArcheologySeedCfg("ruins_earth_petra", "서아시아 페트라·바빌론 유적", "사암 협곡 고대 석조 개선문과 열주 신전 · 수로교 폐허", RealEarthSpec.lonToX(35.4f), RealEarthSpec.latToZ(30.3f), 82f, 64f, -0.42f, false, 0, false, 8308)
                        )
                    )
                } else if (isSupercontinentMode) {
                    val s = SupercontinentSpec.FEATURE_SCALE
                    addAll(
                        listOf(
                            ArcheologySeedCfg("ruins_sc_nw", "초대륙 북서 고대 신전 유적", "대리석 열주와 반파된 박공 · 쓰러진 석주와 빗물 연못", -9_400f * s, -4_800f * s, 84f, 66f, 0.20f, false, 0, true, 8401),
                            ArcheologySeedCfg("ruins_sc_north", "초대륙 북부 거석 성소 유적", "고대 원형 거석열과 조각 방첨탑 · 이끼 낀 석판 제단", -2_800f * s, -9_400f * s, 82f, 64f, -0.35f, false, 2, false, 8402),
                            ArcheologySeedCfg("ruins_sc_ne", "초대륙 북동 침몰 성채 유적", "무너진 석조 아치 관문과 성벽 폐허 · 빗물 중정 연못", 6_600f * s, -8_600f * s, 84f, 66f, 0.42f, false, 1, true, 8403),
                            ArcheologySeedCfg("ruins_sc_east", "초대륙 동부 수로교 유적", "끊어진 3연 석조 아치 수로교 · 이끼 낀 석조 수조", 10_400f * s, -2_400f * s, 82f, 64f, -0.26f, false, 3, true, 8404),
                            ArcheologySeedCfg("ruins_sc_se", "초대륙 남동 밀림 신전 유적", "고목과 덩굴에 덮인 열주 신전 · 무너진 개선문과 연못", 9_200f * s, 6_400f * s, 84f, 66f, 0.50f, false, 0, true, 8405),
                            ArcheologySeedCfg("ruins_sc_south", "초대륙 남부 제국 성채 유적", "거대 석조 아치 폐허와 망루 기단 · 고인 연못", 2_600f * s, 9_800f * s, 82f, 64f, -0.40f, false, 1, true, 8406),
                            ArcheologySeedCfg("ruins_sc_sw", "초대륙 남서 태양 거석 유적", "고대 삼석탑 환상열석과 조각 오벨리스크 · 제단 광장", -6_800f * s, 8_800f * s, 82f, 64f, 0.32f, false, 2, false, 8407),
                            ArcheologySeedCfg("ruins_sc_west", "초대륙 서부 고대 수로교 유적", "무너진 석조 아치 수로와 쓰러진 기둥 드럼 · 이끼 광장", -10_600f * s, 2_600f * s, 82f, 64f, -0.18f, false, 3, true, 8408)
                        )
                    )
                } else {
                    // 8 Outer Continents — 1 Signature Ancient Ruins Complex per Continent!
                    addAll(
                        listOf(
                            ArcheologySeedCfg("ruins_valeria", "발레리아 대리석 신전 유적", "발레리아 고원 고전 열주 신전 · 반파된 삼각 박공과 쓰러진 석주 · 빗물 연못", 2_600f + VALERIA_DX, -10_800f + VALERIA_DZ, 84f, 66f, 0.24f, false, 0, true, 8501),
                            ArcheologySeedCfg("ruins_sylvania", "실바니아 숲속 드루이드 유적", "고대 삼림 속 원형 삼석탑 거석열과 조각 방첨탑 · 이끼 덮인 제단", 3_400f + SYLVANIA_DX, 10_600f + SYLVANIA_DZ, 82f, 64f, -0.34f, false, 2, false, 8502),
                            ArcheologySeedCfg("ruins_avalon", "아발론 황금 성채 유적", "무너진 고대 왕국 석조 개선문 · 허물어진 성벽과 중정 반사 연못", -14_800f + AVALON_DX, 3_600f + AVALON_DZ, 84f, 66f, 0.40f, false, 1, true, 8503),
                            ArcheologySeedCfg("ruins_eldoria", "엘도리아 내해 수로교 유적", "끊어진 3연 석조 아치 수로교 · 무너진 열주와 이끼 낀 석조 수조", 14_400f + ELDORIA_DX, 3_400f + ELDORIA_DZ, 84f, 66f, -0.28f, false, 3, true, 8504),
                            ArcheologySeedCfg("ruins_verdantia", "베르단티아 밀림 사원 유적", "열대 고목과 덩굴이 감싼 고대 석조 아치 신전 · 빗물 반사 연못", 13_800f + VERDANTIA_DX, 11_400f + VERDANTIA_DZ, 86f, 68f, 0.18f, false, 1, true, 8505),
                            ArcheologySeedCfg("ruins_saharania", "사하라니아 모래 신전·오벨리스크", "사막 모래에 반쯤 묻힌 사암 열주와 조각 오벨리스크 · 고대 개선문", -13_800f + SAHARANIA_DX, 8_600f + SAHARANIA_DZ, 84f, 66f, -0.46f, false, 2, false, 8506),
                            ArcheologySeedCfg("ruins_solaris", "솔라리스 태양 수로교 유적", "붉은 협곡 위 끊어진 석조 아치 수로교 · 태양 제단과 쓰러진 기둥", 14_600f + SOLARIS_DX, -9_400f + SOLARIS_DZ, 84f, 66f, 0.34f, false, 3, true, 8507),
                            ArcheologySeedCfg("ruins_nordheim", "노르드하임 북방 거석 신전 유적", "북방 침엽 고원 고대 석조 열주와 룬 오벨리스크 · 이끼 낀 계단 기단", -16_200f + NORDHEIM_DX, -6_400f + NORDHEIM_DZ, 82f, 64f, -0.22f, false, 0, true, 8508)
                        )
                    )
                }
            }
        }
        out
    }
    val ruinsSites: List<RuinsSiteSpec> get() = ruinsSitesCache.get()

    // =========================================================================
    // 12 NATURAL RIVERSIDE SANDBAR / RIVER-BEACH ZONES ("강변 모래지형 / 모래톱")
    // Placed right alongside winding rivers across all 8 NON-SAND continents
    // (5 across Aurelia's 4 cardinal rivers + 1 each on Valeria, Sylvania,
    //  Avalon, Eldoria, Verdantia, Solaris, Nordheim).
    // STRICTLY EXCLUDES Saharania (desert/sand continent) and all sandy islands!
    // =========================================================================
    data class RiverSandbarSpec(
        val id: String,
        val nameKo: String,
        val subtitleKo: String,
        val riverId: String,
        val riverT: Float,
        val side: Float,
        val x: Float,
        val z: Float,
        val waterY: Float,
        val rxAlong: Float,
        val rzAcross: Float,
        val rot: Float,
        val cosR: Float,
        val sinR: Float,
        val boundR: Float,
        val sandR: Float,
        val sandG: Float,
        val sandB: Float,
        val isAurelia: Boolean,
        val seed: Int
    ) {
        /** Organic noise-warped normalized distance (< 1.0 = inside the riverside sandbar). */
        fun organicNormDist(wx: Float, wz: Float): Float {
            val dx = wx - x
            val dz = wz - z
            val lx = dx * cosR + dz * sinR
            val lz = -dx * sinR + dz * cosR
            val wobble = fbm(wx * 0.0075f + seed * 0.73f, wz * 0.0075f - seed * 0.41f, 2) - 0.5f
            val taper = 1f + 0.16f * sin((lx / rxAlong) * 2.5f + seed * 0.85f)
            val ux = lx / rxAlong
            val uz = (lz - wobble * rzAcross * 0.36f) / (rzAcross * taper)
            return sqrt(ux * ux + uz * uz) + wobble * 0.14f
        }
    }

    private fun buildRiverSandbarSpec(
        id: String,
        nameKo: String,
        subtitleKo: String,
        riverId: String,
        prefT: Float,
        prefSide: Float,
        rxAlong: Float,
        rzAcross: Float,
        sandR: Float,
        sandG: Float,
        sandB: Float,
        isAurelia: Boolean,
        seed: Int,
        existing: List<RiverSandbarSpec>
    ): RiverSandbarSpec? {
        // Hard guard: never place on Saharania desert rivers
        if (riverId.contains("saharania", ignoreCase = true)) return null
        val river = expandedRivers.firstOrNull { it.id == riverId } ?: return null

        val rOut = FloatArray(3)
        val boundR = max(rxAlong, rzAcross) * 1.24f
        fun tryCandidate(t: Float, side: Float): RiverSandbarSpec? {
            if (t !in 0.16f..0.84f) return null
            val rcx = river.pointXAt(t)
            val rcz = river.pointZAt(t)
            if (continentMask(rcx, rcz) < 0.22f) return null
            val ang = river.tangentAngleAt(t)
            val cosR = cos(ang)
            val sinR = sin(ang)
            val nx = -sinR
            val nz = cosR
            val effW = river.effectiveHalfWidthAt(t)
            val waterY = river.waterYAtT(t)
            if (!waterY.isFinite() || waterY < 0.2f || waterY > 138f) return null

            // Center sits cleanly on dry bank outside the river channel while the river-facing edge
            // extends right to the waterline (no green gap between water and sand!)
            val centerOff = effW * 1.12f + rzAcross * 0.48f
            val sx = rcx + nx * side * centerOff
            val sz = rcz + nz * side * centerOff

            // Strictly outside Aurelia inner heartland & central mountain
            if (abs(sx) < 680f && abs(sz) < 680f) return null
            if (isOnCentralAureliaMountain(sx, sz, margin = 185f)) return null
            // Keep clear of Saharania bounding box in 9-continent mode
            if (!isTemperateUnifiedStyle && sx in TIER6_MIN_X..TIER6_MAX_X && sz in TIER6_MIN_Z..TIER6_MAX_Z) return null
            // Keep clear of river_south_sea upper reach (village / trading post / harbor / shipyard)
            if (riverId == "river_south_sea" && t < 0.50f) return null

            // Verify solid dry land at center + both longitudinal wings + inland edge
            if (continentMask(sx, sz) < 0.21f) return null
            if (continentMask(sx + cosR * rxAlong * 0.50f, sz + sinR * rxAlong * 0.50f) < 0.14f) return null
            if (continentMask(sx - cosR * rxAlong * 0.50f, sz - sinR * rxAlong * 0.50f) < 0.14f) return null
            if (continentMask(sx + nx * side * rzAcross * 0.50f, sz + nz * side * rzAcross * 0.50f) < 0.14f) return null

            val baseH = sampleNaturalContinentBaseElevation(sx, sz)
            if (!baseH.isFinite() || baseH < 2.2f || baseH > 148f) return null

            // Enforce clean separation from all previously placed sandbars
            for (ex in existing) {
                val minSep = (boundR + ex.boundR) * 0.80f
                if (hypot(sx - ex.x, sz - ex.z) < minSep) return null
            }

            // Clear of all expanded lakes
            for (lake in expandedLakes) {
                if (hypot(sx - lake.x, sz - lake.z) < max(lake.rx, lake.rz) + max(rxAlong, rzAcross) * 0.65f + 40f) {
                    return null
                }
            }
            // Clear of all OTHER rivers
            for (other in expandedRivers) {
                if (other.id == riverId) continue
                if (other.closestTo(sx, sz, rOut)) {
                    val oW = other.effectiveHalfWidthAt(rOut[1])
                    if (rOut[0] < oW + rzAcross + 45f) return null
                }
            }

            return RiverSandbarSpec(
                id = id,
                nameKo = nameKo,
                subtitleKo = subtitleKo,
                riverId = riverId,
                riverT = t,
                side = side,
                x = sx,
                z = sz,
                waterY = waterY,
                rxAlong = rxAlong,
                rzAcross = rzAcross,
                rot = ang,
                cosR = cosR,
                sinR = sinR,
                boundR = boundR,
                sandR = sandR,
                sandG = sandG,
                sandB = sandB,
                isAurelia = isAurelia,
                seed = seed
            )
        }

        val tOffsets = floatArrayOf(0f, 0.03f, -0.03f, 0.06f, -0.06f, 0.10f, -0.10f, 0.14f, -0.14f, 0.18f, -0.18f, 0.24f, -0.24f)
        for (dt in tOffsets) {
            tryCandidate(prefT + dt, prefSide)?.let { return it }
            tryCandidate(prefT + dt, -prefSide)?.let { return it }
        }
        return null
    }

    private val riverSandbarSitesCache = ModeCached {
        val list = ArrayList<RiverSandbarSpec>(42)
        fun addBar(
            id: String, nameKo: String, subtitleKo: String,
            riverId: String, prefT: Float, prefSide: Float,
            rxAlong: Float, rzAcross: Float,
            sandR: Float, sandG: Float, sandB: Float,
            isAurelia: Boolean, seed: Int
        ) {
            buildRiverSandbarSpec(
                id, nameKo, subtitleKo, riverId, prefT, prefSide,
                rxAlong, rzAcross, sandR, sandG, sandB, isAurelia, seed, list
            )?.let { list.add(it) }
        }

        if (isDonutContinentMode) {
            for (d in DonutContinentSpec.outerSandbarDefs) {
                addBar(
                    d.id, d.nameKo, d.subtitleKo,
                    d.riverId, d.prefT, d.prefSide,
                    d.rxAlong, d.rzAcross,
                    0.86f, 0.78f, 0.56f, false, d.seed
                )
            }
            return@ModeCached list
        }
        if (isFourContinentsMode) {
            for (d in FourContinentsSpec.outerSandbarDefs) {
                addBar(
                    d.id, d.nameKo, d.subtitleKo,
                    d.riverId, d.prefT, d.prefSide,
                    d.rxAlong, d.rzAcross,
                    0.86f, 0.78f, 0.56f, false, d.seed
                )
            }
            return@ModeCached list
        }
        if (isCentralSeaMode) {
            for (d in CentralSeaSpec.outerSandbarDefs) {
                addBar(
                    d.id, d.nameKo, d.subtitleKo,
                    d.riverId, d.prefT, d.prefSide,
                    d.rxAlong, d.rzAcross,
                    0.86f, 0.78f, 0.56f, false, d.seed
                )
            }
            return@ModeCached list
        }

        // =========================================================================
        // 1-11. AURELIA (Main Continent) — 11 Scenic Natural Riverside Sandbars
        //       distributed on alternating riverbanks along all 4 cardinal rivers!
        // =========================================================================
        // North River (3 sandbars: upper, mid, lower)
        addBar(
            "sandbar_au_north_upper", "북부 상류 강변 모래톱",
            "북부 대하천 상류 계곡 물굽이 옆 따스한 강변 모래사장 · 강자갈과 유목",
            "river_north_sea", 0.24f, -1f, 245f, 128f, 0.84f, 0.76f, 0.53f, true, 6101
        )
        addBar(
            "sandbar_au_north_mid", "북부 강변 황금 모래톱",
            "북부 대하천 중류 물굽이 옆 따스한 천연 강변 모래사장 · 둥근 강자갈과 유목",
            "river_north_sea", 0.45f, 1f, 265f, 138f, 0.85f, 0.77f, 0.54f, true, 6102
        )
        addBar(
            "sandbar_au_north_lower", "북부 하류 백사장",
            "북부 대하천 하류 해안으로 향하는 너른 충적 강변 모래톱 · 고운 강모래",
            "river_north_sea", 0.65f, -1f, 255f, 134f, 0.86f, 0.79f, 0.57f, true, 6103
        )
        // East River (3 sandbars: upper, mid, lower)
        addBar(
            "sandbar_au_east_upper", "동부 상류 모래사장",
            "동부 대하천 상류 햇살 가득한 황금빛 강변 모래지형 · 강자갈과 모래톱 풀숲",
            "river_east_sea", 0.28f, 1f, 265f, 136f, 0.87f, 0.78f, 0.55f, true, 6104
        )
        addBar(
            "sandbar_au_east_mid", "동부 대하천 모래사장",
            "동부 대하천 중류 굽이진 강변의 너른 황금 모래톱 · 반짝이는 강모래와 유목",
            "river_east_sea", 0.50f, -1f, 285f, 144f, 0.86f, 0.78f, 0.55f, true, 6105
        )
        addBar(
            "sandbar_au_east_lower", "동부 하류 황금 모래톱",
            "동부 대하천 하류 완만한 충적 모래사장 · 고운 강모래와 유목",
            "river_east_sea", 0.72f, 1f, 275f, 140f, 0.86f, 0.79f, 0.57f, true, 6106
        )
        // South River (2 sandbars: mid-south & lower-south, strictly clear of village/harbor/shipyard!)
        addBar(
            "sandbar_au_south_mid", "남부 대하천 백사장",
            "남부 대하천 중하류 고운 충적 백사장 · 반짝이는 강변 모래톱과 강자갈",
            "river_south_sea", 0.58f, 1f, 270f, 138f, 0.86f, 0.79f, 0.58f, true, 6107
        )
        addBar(
            "sandbar_au_south_lower", "남부 하류 황금 모래톱",
            "남부 대하천 하구 인근 너른 강변 모래사장 · 잔잔한 물결과 고운 백사장",
            "river_south_sea", 0.76f, -1f, 265f, 136f, 0.87f, 0.80f, 0.59f, true, 6108
        )
        // West River (3 sandbars: upper, mid, lower)
        addBar(
            "sandbar_au_west_upper", "서부 상류 강변 모래톱",
            "서부 대하천 상류 평원 강변의 고운 충적 모래사장 · 둥근 강자갈",
            "river_west_sea", 0.28f, 1f, 250f, 130f, 0.84f, 0.76f, 0.53f, true, 6109
        )
        addBar(
            "sandbar_au_west_mid", "서부 강변 모래톱",
            "서부 대하천 굽이진 강변 천연 모래사장 · 잔잔한 물결과 고운 강모래",
            "river_west_sea", 0.50f, -1f, 268f, 138f, 0.85f, 0.77f, 0.54f, true, 6110
        )
        addBar(
            "sandbar_au_west_lower", "서부 하류 백사장",
            "서부 대하천 하류 서해로 이어지는 밝은 황금 강변 모래톱 · 유목과 풀숲",
            "river_west_sea", 0.72f, 1f, 258f, 134f, 0.86f, 0.79f, 0.57f, true, 6111
        )

        if (isRealEarthMode) {
            for (d in RealEarthSpec.outerSandbarDefs) {
                addBar(
                    d.id, d.nameKo, d.subtitleKo,
                    d.riverId, d.prefT, d.prefSide,
                    d.rxAlong, d.rzAcross,
                    0.86f, 0.78f, 0.56f, false, d.seed
                )
            }
            return@ModeCached list
        }
        if (isSupercontinentMode) {
            for (d in SupercontinentSpec.outerSandbarDefs) {
                addBar(
                    d.id, d.nameKo, d.subtitleKo,
                    d.riverId, d.prefT, d.prefSide,
                    d.rxAlong, d.rzAcross,
                    0.86f, 0.78f, 0.56f, false, d.seed
                )
            }
            return@ModeCached list
        }

        // =========================================================================
        // 12-36. ALL 7 NON-SAND OUTER CONTINENTS (ALL 14 NON-SAND OUTER RIVERS!)
        // STRICTLY EXCLUDES Saharania desert continent & all sandy uninhabited islands!
        // =========================================================================
        // Valeria (4 sandbars across both West & East wing rivers)
        addBar(
            "sandbar_valeria_w1", "발레리아 서부 상류 모래톱",
            "발레리아 서부 대하천 초원 옆 완만한 황금 강모래 백사장",
            "river_valeria_west", 0.34f, -1f, 285f, 146f, 0.86f, 0.78f, 0.55f, false, 6201
        )
        addBar(
            "sandbar_valeria_w2", "발레리아 서부 하류 모래사장",
            "발레리아 서부 대하천 하류 햇살 가득한 충적 모래톱",
            "river_valeria_west", 0.64f, 1f, 290f, 148f, 0.87f, 0.79f, 0.57f, false, 6202
        )
        addBar(
            "sandbar_valeria_e1", "발레리아 동부 상류 모래톱",
            "발레리아 동부 대하천 구릉 옆 밝은 강변 모래지형",
            "river_valeria_east", 0.36f, 1f, 280f, 144f, 0.85f, 0.77f, 0.54f, false, 6203
        )
        addBar(
            "sandbar_valeria_e2", "발레리아 동부 하류 백사장",
            "발레리아 동부 대하천 남동 해안 인근 고운 강변 백사장",
            "river_valeria_east", 0.66f, -1f, 285f, 146f, 0.87f, 0.80f, 0.58f, false, 6204
        )
        // Sylvania (4 sandbars across both NW & NE arm rivers)
        addBar(
            "sandbar_sylvania_nw1", "실바니아 서북 상류 모래톱",
            "실바니아 서북 반도 강 푸른 숲 가장자리 강변 모래사장",
            "river_sylvania_nw", 0.34f, 1f, 280f, 144f, 0.85f, 0.77f, 0.54f, false, 6205
        )
        addBar(
            "sandbar_sylvania_nw2", "실바니아 서북 하류 백사장",
            "실바니아 서북 반도 강 하류 완만한 충적 모래톱",
            "river_sylvania_nw", 0.64f, -1f, 285f, 146f, 0.86f, 0.79f, 0.56f, false, 6206
        )
        addBar(
            "sandbar_sylvania_ne1", "실바니아 동북 강변 모래사장",
            "실바니아 청록 대하천 숲 가장자리 따스한 강변 모래톱",
            "river_sylvania_ne", 0.36f, -1f, 285f, 146f, 0.85f, 0.77f, 0.54f, false, 6207
        )
        addBar(
            "sandbar_sylvania_ne2", "실바니아 동북 하류 모래톱",
            "실바니아 청록 대하천 하류 고운 황금빛 강모래 백사장",
            "river_sylvania_ne", 0.66f, 1f, 280f, 144f, 0.86f, 0.78f, 0.56f, false, 6208
        )
        // Avalon (3 sandbars across both Main Boot-Spine & Emerald Isle rivers)
        addBar(
            "sandbar_avalon_n1", "아발론 본섬 상류 모래톱",
            "아발론 본섬 대하천 푸른 구릉 옆 고운 상아빛 강변 모래사장",
            "river_avalon_north", 0.34f, 1f, 290f, 146f, 0.86f, 0.79f, 0.58f, false, 6209
        )
        addBar(
            "sandbar_avalon_n2", "아발론 본섬 하류 백사장",
            "아발론 본섬 대하천 하류 완만하게 펼쳐진 황금 모래톱",
            "river_avalon_north", 0.64f, -1f, 290f, 148f, 0.87f, 0.80f, 0.59f, false, 6210
        )
        addBar(
            "sandbar_avalon_s1", "아발론 서부 섬 강변 모래톱",
            "아발론 서부 에메랄드 섬 초원 강 옆 천연 모래사장",
            "river_avalon_south", 0.48f, 1f, 275f, 142f, 0.86f, 0.79f, 0.58f, false, 6211
        )
        // Eldoria (4 sandbars across both Northern & Southern ring rivers)
        addBar(
            "sandbar_eldoria_n1", "엘도리아 북부 상류 백사장",
            "엘도리아 북부 환초 강 옆 햇빛에 반짝이는 고운 석영 강모래톱",
            "river_eldoria_north", 0.34f, -1f, 285f, 146f, 0.88f, 0.82f, 0.63f, false, 6212
        )
        addBar(
            "sandbar_eldoria_n2", "엘도리아 북부 하류 모래톱",
            "엘도리아 북부 환초 강 동쪽 곶 인근 밝은 석영 모래사장",
            "river_eldoria_north", 0.66f, 1f, 285f, 146f, 0.89f, 0.83f, 0.64f, false, 6213
        )
        addBar(
            "sandbar_eldoria_s1", "엘도리아 남부 상류 모래톱",
            "엘도리아 남부 환초 강 구릉 아래 고운 백사장 모래지형",
            "river_eldoria_inland", 0.36f, 1f, 280f, 144f, 0.88f, 0.81f, 0.62f, false, 6214
        )
        addBar(
            "sandbar_eldoria_s2", "엘도리아 남부 하류 백사장",
            "엘도리아 남부 환초 강 하류 잔잔한 물가의 백사장 모래톱",
            "river_eldoria_inland", 0.66f, -1f, 285f, 146f, 0.89f, 0.83f, 0.64f, false, 6215
        )
        // Amazon (3 warm alluvial ochre-silt sandbars across Amazon Mainstem & Rio Negro)
        addBar(
            "sandbar_verdantia_a1", "아마존 본류 상류 황토 모래톱",
            "아마존 대하 상류 짙은 우림 사이 황토빛 충적 모래톱 · 카이만 일광욕 지대",
            "river_verdantia_amazon", 0.36f, 1f, 295f, 150f, 0.80f, 0.68f, 0.44f, false, 6216
        )
        addBar(
            "sandbar_verdantia_a2", "아마존 본류 하류 삼각주 모래톱",
            "아마존 대하 하류 맹그로브 굽이 옆 황금 충적 모래사장",
            "river_verdantia_amazon", 0.66f, -1f, 295f, 150f, 0.82f, 0.70f, 0.46f, false, 6217
        )
        addBar(
            "sandbar_verdantia_n1", "리오 네그로 강변 모래톱",
            "리오 네그로 검은 강물과 열대우림 사이 고운 강변 모래톱",
            "river_verdantia_north", 0.48f, -1f, 275f, 142f, 0.83f, 0.74f, 0.52f, false, 6218
        )
        // Solaris (4 sandbars across both Grand Rift Canyon & West Red-Rock rivers)
        addBar(
            "sandbar_solaris_c1", "솔라리스 대협곡 상류 모래톱",
            "솔라리스 대협곡 강 붉은 암벽 아래 퇴적된 호박빛 강변 모래사장",
            "river_solaris_canyon", 0.34f, 1f, 280f, 144f, 0.85f, 0.71f, 0.47f, false, 6219
        )
        addBar(
            "sandbar_solaris_c2", "솔라리스 대협곡 하류 모래사장",
            "솔라리스 대협곡 강 남동 계곡 옆 따뜻한 황금빛 협곡 모래톱",
            "river_solaris_canyon", 0.64f, -1f, 285f, 146f, 0.86f, 0.72f, 0.48f, false, 6220
        )
        addBar(
            "sandbar_solaris_w1", "솔라리스 붉은 강 상류 모래톱",
            "솔라리스 붉은 강 고원 계곡 물굽이 옆 적황빛 강모래 지형",
            "river_solaris_west", 0.28f, -1f, 275f, 142f, 0.84f, 0.70f, 0.46f, false, 6221
        )
        addBar(
            "sandbar_solaris_w2", "솔라리스 붉은 강 하류 모래사장",
            "솔라리스 붉은 강 하류 협곡 해안으로 이어지는 강변 모래톱",
            "river_solaris_west", 0.58f, 1f, 278f, 144f, 0.85f, 0.72f, 0.48f, false, 6222
        )
        // Nordheim (3 sandbars across both Fjord & North Arctic Island rivers)
        addBar(
            "sandbar_nordheim_f1", "노르드 빙하강 상류 모래톱",
            "노르드 빙하 대하천 침엽수림 아래 펼쳐진 은빛 석영 강모래 지대",
            "river_nordheim_fjord", 0.36f, 1f, 275f, 142f, 0.80f, 0.78f, 0.68f, false, 6223
        )
        addBar(
            "sandbar_nordheim_f2", "노르드 빙하강 하류 백사장",
            "노르드 빙하 대하천 피오르드 하류 고운 은빛 강변 모래사장",
            "river_nordheim_fjord", 0.66f, -1f, 278f, 144f, 0.81f, 0.79f, 0.69f, false, 6224
        )
        addBar(
            "sandbar_nordheim_n1", "노르드 북서 섬 강변 모래톱",
            "노르드 북서 섬 빙하강 옆 밝은 석영 강모래 백사장",
            "river_nordheim_north", 0.48f, -1f, 265f, 138f, 0.80f, 0.78f, 0.70f, false, 6225
        )
        list
    }
    val riverSandbarSites: List<RiverSandbarSpec> get() = riverSandbarSitesCache.get()

    private val riverSandbarGridCache = ModeCached {
        val hw = activeHalfW
        val hd = activeHalfD
        val invX = activeSpInvCellX
        val invZ = activeSpInvCellZ
        val buckets = arrayOfNulls<ArrayList<RiverSandbarSpec>>(SP_GRID_COLS * SP_GRID_ROWS)
        for (sb in riverSandbarSites) {
            val pad = sb.boundR + 24f
            val gx0 = ((sb.x - pad + hw) * invX).toInt().coerceIn(0, SP_GRID_COLS - 1)
            val gx1 = ((sb.x + pad + hw) * invX).toInt().coerceIn(0, SP_GRID_COLS - 1)
            val gz0 = ((sb.z - pad + hd) * invZ).toInt().coerceIn(0, SP_GRID_ROWS - 1)
            val gz1 = ((sb.z + pad + hd) * invZ).toInt().coerceIn(0, SP_GRID_ROWS - 1)
            for (gz in gz0..gz1) {
                val rowOff = gz * SP_GRID_COLS
                for (gx in gx0..gx1) {
                    val idx = rowOff + gx
                    val list = buckets[idx] ?: ArrayList<RiverSandbarSpec>(2).also { buckets[idx] = it }
                    list.add(sb)
                }
            }
        }
        Array(buckets.size) { i -> buckets[i]?.toTypedArray() }
    }
    private val riverSandbarGrid: Array<Array<RiverSandbarSpec>?> get() = riverSandbarGridCache.get()

    /** Returns true if (x, z) lies inside any curated riverside sandbar beach (O(1) grid lookup). */
    fun isInsideRiverSandbar(x: Float, z: Float, marginScale: Float = 0.94f): Boolean {
        val hw = activeHalfW
        val hd = activeHalfD
        if (abs(x) >= hw || abs(z) >= hd) return false
        val gx = ((x + hw) * activeSpInvCellX).toInt().coerceIn(0, SP_GRID_COLS - 1)
        val gz = ((z + hd) * activeSpInvCellZ).toInt().coerceIn(0, SP_GRID_ROWS - 1)
        val local = riverSandbarGrid[gz * SP_GRID_COLS + gx] ?: return false
        for (i in local.indices) {
            val sb = local[i]
            if (abs(x - sb.x) > sb.boundR || abs(z - sb.z) > sb.boundR) continue
            if (sb.organicNormDist(x, z) < marginScale) return true
        }
        return false
    }

    // =========================================================================
    // AURELIA ROYAL CITADEL PERIMETER FORTRESS WALL ("아우렐리아 왕립 외성벽")
    // Encloses the locked central village (±72 x ±62), all 4 immediate suburbs,
    // and all 25 surrounding Anno 1800 buildings & estates.
    // Strictly obeys all 4 construction rules:
    //  1. Mudflats ("진흙지대"): builds directly ON TOP of mudflats with deep footings.
    //  2. Forests ("숲지대"): clears trees along the wall corridor and builds right through.
    //  3. Water ("물"): NEVER builds over water — stops at dry shore with a bastion tower
    //     and resumes on the opposite dry bank.
    //  4. Iron Mines & Stone Quarries ("철광산/석산"): automatically detours cleanly around them.
    // =========================================================================
    data class CitadelWallNode(
        val x: Float,
        val z: Float,
        val isWater: Boolean,
        val isMudflat: Boolean,
        val isForest: Boolean,
        val isGate: Boolean,
        val gateNameKo: String?,
        val outX: Float = 0f,
        val outZ: Float = 0f
    )

    data class CitadelWallSpan(
        val nodes: List<CitadelWallNode>,
        val startsAtWater: Boolean,
        val endsAtWater: Boolean
    )

    data class CitadelWallPlan(
        val allNodes: List<CitadelWallNode>,
        val drySpans: List<CitadelWallSpan>,
        val minX: Float,
        val maxX: Float,
        val minZ: Float,
        val maxZ: Float
    ) {
        fun gateByName(nameKo: String): CitadelWallNode? =
            allNodes.firstOrNull { it.isGate && it.gateNameKo == nameKo }
    }

    private fun isCitadelWallWaterAt(x: Float, z: Float): Boolean {
        if (emeraldLakeNormDist(x, z) < 1.12f) return true
        if (isNearAnyExpandedRiver(x, z, extraMargin = 4f)) return true
        val s = sampleTerrain(x, z)
        return s.waterDepth > 0.04f || s.height < 0.25f
    }

    private fun isCitadelWallMudflatAt(x: Float, z: Float): Boolean {
        for (mf in mudflatSites) {
            if (!mf.isAurelia) continue
            val dx = x - mf.x
            val dz = z - mf.z
            val c = cos(-mf.rot)
            val s = sin(-mf.rot)
            val lx = dx * c - dz * s
            val lz = dx * s + dz * c
            val nd = hypot(lx / mf.rx, lz / mf.rz)
            if (nd < 1.02f) return true
        }
        return false
    }

    private fun isCitadelWallForestAt(x: Float, z: Float): Boolean {
        if (hypot(x - FOREST_X, z - FOREST_Z) < FOREST_R + 28f) return true
        for (ez in expandedAureliaZones) {
            if (ez.kind == ExpandedZoneKind.FOREST && hypot(x - ez.x, z - ez.z) < ez.radius + 18f) {
                return true
            }
        }
        return false
    }

    private val citadelWallPlanCache = ModeCached {
        if (!hasLockedCentralVillage) {
            return@ModeCached CitadelWallPlan(
                allNodes = emptyList(),
                drySpans = emptyList(),
                minX = 0f,
                maxX = 0f,
                minZ = 0f,
                maxZ = 0f
            )
        }
        // 1. Base closed outer perimeter enclosing locked village (±72 x ±62), 4 suburbs, & all 25 estates:
        //    - NW sweeps through FOREST (-280, -215, r=98) & across mudflat_nw_bog (-135, -265)
        //    - N/NE crosses Emerald Lake (425, -205) cleanly north->south along x=408 (clear of SW pier)
        //    - E approaches QUARRY (455, 35, r=94) -> detour solver curves cleanly WEST around quarry!
        //    - SE sweeps right across HERO_MUDFLAT (320, 185, rx=62, rz=48)
        //    - S runs cleanly south of South Suburb, Orchard & Winery (z ≈ 186..196)
        //    - SW approaches IRON_MINE (-295, 190, r=88) -> detour solver curves cleanly EAST around mine!
        val rawAnchors = arrayOf(
            floatArrayOf(-216f, -108f),  // West wall (north of West Suburb & Sawmill)
            floatArrayOf(-228f, -196f),  // Cuts right through primeval FOREST (-280, -215, r=98)!
            floatArrayOf(-178f, -250f),  // Forest -> NW bog transition
            floatArrayOf(-124f, -260f),  // Directly ON TOP of mudflat_nw_bog (-135, -265)!
            floatArrayOf(-45f, -258f),   // North-west straight curtain
            floatArrayOf(16f, -252f),    // North Gatehouse (over North Avenue)
            floatArrayOf(135f, -250f),   // North curtain
            floatArrayOf(275f, -254f),   // North-east curtain
            floatArrayOf(398f, -268f),   // Dry north shore overlooking Emerald Lake
            floatArrayOf(408f, -205f),   // Crosses Emerald Lake water (Condition 3: skipped!)
            floatArrayOf(404f, -136f),   // Dry south shore opposite Emerald Lake (clear of pier at 365,-165)
            floatArrayOf(362f, -68f),    // East curtain approaching Quarry
            floatArrayOf(362f, 35f),     // Approaches QUARRY (455, 35, r=94) -> pushed cleanly West by detour solver!
            floatArrayOf(354f, 118f),    // South of Quarry cliff -> heading into Hero Mudflat
            floatArrayOf(320f, 185f),    // Directly ON TOP of HERO_MUDFLAT (320, 185)!
            floatArrayOf(270f, 208f),    // SE bastion turn
            floatArrayOf(168f, 196f),    // South-east curtain
            floatArrayOf(82f, 188f),     // South curtain
            floatArrayOf(24f, 186f),     // South Gatehouse (over South Highway)
            floatArrayOf(-68f, 186f),    // South-west curtain (cleanly between Hero & Grand Flower Meadows)
            floatArrayOf(-158f, 184f),   // South of Winery (-158, 144)
            floatArrayOf(-210f, 178f),   // Approaches IRON_MINE (-295, 190, r=88) -> pushed cleanly East by detour solver!
            floatArrayOf(-214f, 110f),   // West of Vineyard (-158, 92)
            floatArrayOf(-214f, 16f),    // West Gatehouse (over West Highway)
            floatArrayOf(-214f, -54f)    // West of Smelter (-152, -48)
        )

        // 2. Resample closed polygon into uniform ~10.0u wall stations
        val ptsX = ArrayList<Float>(260)
        val ptsZ = ArrayList<Float>(260)
        val stepLen = 10.0f
        for (i in rawAnchors.indices) {
            val a = rawAnchors[i]
            val b = rawAnchors[(i + 1) % rawAnchors.size]
            val segLen = hypot(b[0] - a[0], b[1] - a[1])
            val steps = max(1, (segLen / stepLen).toInt())
            for (k in 0 until steps) {
                val t = k.toFloat() / steps
                ptsX.add(lerp(a[0], b[0], t))
                ptsZ.add(lerp(a[1], b[1], t))
            }
        }
        val n = ptsX.size
        val wx = FloatArray(n) { ptsX[it] }
        val wz = FloatArray(n) { ptsZ[it] }

        // 3. Condition 4 Detour Solver: Automatically route around ALL Iron Mines & Stone Quarries!
        //    Includes inner IRON_MINE (-295, 190, r=88), inner QUARRY (455, 35, r=94),
        //    and any expanded Aurelia IRON_MINE / GRANITE_QUARRY near the perimeter.
        val avoidZones = ArrayList<FloatArray>(6)
        avoidZones.add(floatArrayOf(IRON_MINE_X, IRON_MINE_Z, IRON_MINE_R + 18f)) // 106u clearance
        avoidZones.add(floatArrayOf(QUARRY_X, QUARRY_Z, QUARRY_R + 22f))         // 116u clearance
        for (ez in expandedAureliaZones) {
            if ((ez.kind == ExpandedZoneKind.IRON_MINE || ez.kind == ExpandedZoneKind.GRANITE_QUARRY) &&
                hypot(ez.x, ez.z) < 950f
            ) {
                avoidZones.add(floatArrayOf(ez.x, ez.z, ez.radius + 20f))
            }
        }

        // Also gently guard against pushing a detoured node into any enclosed building footprint
        fun enforceMineQuarryDetours() {
            for (i in 0 until n) {
                for (az in avoidZones) {
                    val dx = wx[i] - az[0]
                    val dz = wz[i] - az[1]
                    val d = hypot(dx, dz)
                    if (d < az[2]) {
                        val safeD = max(0.01f, d)
                        wx[i] = az[0] + (dx / safeD) * az[2]
                        wz[i] = az[1] + (dz / safeD) * az[2]
                    }
                }
            }
        }
        enforceMineQuarryDetours()
        // Smooth transition curves around detours while strictly preserving mine/quarry clearance
        val tmpX = FloatArray(n)
        val tmpZ = FloatArray(n)
        repeat(6) {
            for (i in 0 until n) {
                val prev = (i - 1 + n) % n
                val next = (i + 1) % n
                tmpX[i] = wx[i] * 0.56f + (wx[prev] + wx[next]) * 0.22f
                tmpZ[i] = wz[i] * 0.56f + (wz[prev] + wz[next]) * 0.22f
            }
            System.arraycopy(tmpX, 0, wx, 0, n)
            System.arraycopy(tmpZ, 0, wz, 0, n)
            enforceMineQuarryDetours()
        }

        // 4. Locate the 5 Cardinal & SE Road Gatehouse nodes (dry land only, well-spaced!)
        val gateTargets = arrayOf(
            Triple(-214f, 16f, "왕관 서부 성문"),     // West Highway crossing
            Triple(16f, -252f, "왕관 북부 성문"),     // North Royal Road crossing
            Triple(352f, 118f, "왕관 동부 성문"),     // East Highway crossing (south of Quarry, clear of buildings)
            Triple(242f, 202f, "왕관 남동 성문"),     // Southeast Highway crossing
            Triple(30f, 186f, "왕관 남부 성문")       // South Highway crossing
        )
        val gateNodeIdx = IntArray(gateTargets.size) { -1 }
        val waterFlags = BooleanArray(n) { isCitadelWallWaterAt(wx[it], wz[it]) }
        for (g in gateTargets.indices) {
            val gx = gateTargets[g].first
            val gz = gateTargets[g].second
            var bestI = -1
            var bestD = Float.POSITIVE_INFINITY
            for (i in 0 until n) {
                if (waterFlags[i]) continue
                // Ensure the 2 immediate neighbors are also dry so gatehouse towers sit on dry ground
                if (waterFlags[(i - 1 + n) % n] || waterFlags[(i + 1) % n]) continue
                // Keep every gatehouse comfortably separated from previously placed gates
                var tooClose = false
                for (pg in 0 until g) {
                    val prevIdx = gateNodeIdx[pg]
                    if (prevIdx >= 0) {
                        val diff = min(abs(i - prevIdx), n - abs(i - prevIdx))
                        if (diff < 6) {
                            tooClose = true
                            break
                        }
                    }
                }
                if (tooClose) continue
                val d = hypot(wx[i] - gx, wz[i] - gz)
                if (d < bestD) {
                    bestD = d
                    bestI = i
                }
            }
            if (bestI >= 0 && bestD < 64f) {
                gateNodeIdx[g] = bestI
            }
        }

        // 5. Build classified wall nodes with exact outward unit normals & bounding box
        var minX = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var minZ = Float.POSITIVE_INFINITY
        var maxZ = Float.NEGATIVE_INFINITY
        val allNodes = ArrayList<CitadelWallNode>(n)
        for (i in 0 until n) {
            val x = wx[i]
            val z = wz[i]
            if (x < minX) minX = x
            if (x > maxX) maxX = x
            if (z < minZ) minZ = z
            if (z > maxZ) maxZ = z
            val prev = (i - 1 + n) % n
            val next = (i + 1) % n
            val tx = wx[next] - wx[prev]
            val tz = wz[next] - wz[prev]
            val tLen = max(1e-4f, hypot(tx, tz))
            // Clockwise loop tangent (tx, tz) -> outward normal is (tz, -tx)
            var outX = tz / tLen
            var outZ = -tx / tLen
            if (outX * x + outZ * z < 0f) {
                outX = -outX
                outZ = -outZ
            }
            var gateName: String? = null
            for (g in gateNodeIdx.indices) {
                if (gateNodeIdx[g] == i) {
                    gateName = gateTargets[g].third
                    break
                }
            }
            allNodes.add(
                CitadelWallNode(
                    x = x,
                    z = z,
                    isWater = waterFlags[i],
                    isMudflat = !waterFlags[i] && isCitadelWallMudflatAt(x, z),
                    isForest = !waterFlags[i] && isCitadelWallForestAt(x, z),
                    isGate = gateName != null,
                    gateNameKo = gateName,
                    outX = outX,
                    outZ = outZ
                )
            )
        }

        // 6. Condition 3: Split closed ring at every water crossing into contiguous dry-land spans!
        val drySpans = ArrayList<CitadelWallSpan>(4)
        val firstWaterIdx = (0 until n).firstOrNull { allNodes[it].isWater }
        if (firstWaterIdx == null) {
            // No water encountered: single closed dry loop
            val closed = ArrayList<CitadelWallNode>(n + 1)
            closed.addAll(allNodes)
            closed.add(allNodes[0])
            drySpans.add(CitadelWallSpan(closed, startsAtWater = false, endsAtWater = false))
        } else {
            // Walk circularly starting from a water node so every contiguous dry run is cleanly bounded
            var curRun: ArrayList<CitadelWallNode>? = null
            for (step in 0 until n) {
                val idx = (firstWaterIdx + step) % n
                val node = allNodes[idx]
                if (node.isWater) {
                    val finished = curRun
                    if (finished != null && finished.size >= 2) {
                        drySpans.add(CitadelWallSpan(finished, startsAtWater = true, endsAtWater = true))
                    }
                    curRun = null
                } else {
                    if (curRun == null) curRun = ArrayList(64)
                    curRun.add(node)
                }
            }
            val trailing = curRun
            if (trailing != null && trailing.size >= 2) {
                drySpans.add(CitadelWallSpan(trailing, startsAtWater = true, endsAtWater = true))
            }
        }

        CitadelWallPlan(
            allNodes = allNodes,
            drySpans = drySpans,
            minX = minX,
            maxX = maxX,
            minZ = minZ,
            maxZ = maxZ
        )
    }

    val citadelWallPlan: CitadelWallPlan
        get() = citadelWallPlanCache.get()

    /**
     * Returns true if (x, z) lies within [halfCorridor] units of any dry-land Citadel Fortress Wall span.
     * Used to clear forest & countryside trees cleanly along the wall path (Condition 2).
     */
    fun isNearCitadelWall(x: Float, z: Float, halfCorridor: Float = 11.5f): Boolean {
        if (!hasLockedCentralVillage) return false
        if (x < -360f - halfCorridor || x > 480f + halfCorridor ||
            z < -340f - halfCorridor || z > 300f + halfCorridor
        ) return false
        val plan = citadelWallPlan
        if (plan.drySpans.isEmpty()) return false
        if (x < plan.minX - halfCorridor || x > plan.maxX + halfCorridor ||
            z < plan.minZ - halfCorridor || z > plan.maxZ + halfCorridor
        ) return false
        val r2 = halfCorridor * halfCorridor
        val spans = plan.drySpans
        for (si in spans.indices) {
            val nodes = spans[si].nodes
            for (i in 0 until nodes.size - 1) {
                val a = nodes[i]
                val b = nodes[i + 1]
                val minSegX = min(a.x, b.x) - halfCorridor
                val maxSegX = max(a.x, b.x) + halfCorridor
                if (x < minSegX || x > maxSegX) continue
                val minSegZ = min(a.z, b.z) - halfCorridor
                val maxSegZ = max(a.z, b.z) + halfCorridor
                if (z < minSegZ || z > maxSegZ) continue
                val abx = b.x - a.x
                val abz = b.z - a.z
                val len2 = abx * abx + abz * abz
                val t = if (len2 > 1e-5f) (((x - a.x) * abx + (z - a.z) * abz) / len2).coerceIn(0f, 1f) else 0f
                val px = a.x + abx * t
                val pz = a.z + abz * t
                val dx = x - px
                val dz = z - pz
                if (dx * dx + dz * dz < r2) return true
            }
        }
        return false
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
        if (hypot(x - HERO_RABBIT_X, z - HERO_RABBIT_Z) < HERO_RABBIT_R + 4f) return true
        if (hasLockedCentralVillage && hypot(x - HERO_BEAR_X, z - HERO_BEAR_Z) < HERO_BEAR_R + 10f) return true
        // Keep ALL Bear Territories & Rabbit Regions completely free of random continental forest trees!
        for (wz in wildlifeHotspotZones) {
            if (hypot(x - wz.x, z - wz.z) < wz.radius + 10f) return true
        }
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
        // Anno 1800 Royal Coachworks & Wheelwright Manufactory footprint (strictly outside locked ±72 x ±62 village)
        if (abs(x - CARRIAGE_WORKSHOP_X) <= CARRIAGE_WORKSHOP_HALF_W * s + pad &&
            abs(z - CARRIAGE_WORKSHOP_Z) <= CARRIAGE_WORKSHOP_HALF_D * s + pad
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
        // Anno 1800 Royal Armor Workshop & Royal Arrow Workshop footprints (North Arsenal Boulevard)
        if (abs(x - ARMOR_WORKSHOP_X) <= ARMOR_WORKSHOP_HALF_W * s + pad &&
            abs(z - ARMOR_WORKSHOP_Z) <= ARMOR_WORKSHOP_HALF_D * s + pad
        ) return true
        if (abs(x - ARROW_WORKSHOP_X) <= ARROW_WORKSHOP_HALF_W * s + pad &&
            abs(z - ARROW_WORKSHOP_Z) <= ARROW_WORKSHOP_HALF_D * s + pad
        ) return true
        if (abs(x - PIKE_WORKSHOP_X) <= PIKE_WORKSHOP_HALF_W * s + pad &&
            abs(z - PIKE_WORKSHOP_Z) <= PIKE_WORKSHOP_HALF_D * s + pad
        ) return true
        if (abs(x - CANNON_WORKSHOP_X) <= CANNON_WORKSHOP_HALF_W * s + pad &&
            abs(z - CANNON_WORKSHOP_Z) <= CANNON_WORKSHOP_HALF_D * s + pad
        ) return true
        // Anno 1800 Royal Grand University & Imperial Science Research Institute footprints (NE Royal Academic Promenade)
        if (abs(x - UNIVERSITY_X) <= UNIVERSITY_HALF_W * s + pad &&
            abs(z - UNIVERSITY_Z) <= UNIVERSITY_HALF_D * s + pad
        ) return true
        if (abs(x - RESEARCH_INSTITUTE_X) <= RESEARCH_INSTITUTE_HALF_W * s + pad &&
            abs(z - RESEARCH_INSTITUTE_Z) <= RESEARCH_INSTITUTE_HALF_D * s + pad
        ) return true
        // Anno 1800 Grand Imperial Sanctuary footprint (East-Northeast Sacred Plateau)
        if (abs(x - SANCTUARY_X) <= SANCTUARY_HALF_W * s + pad &&
            abs(z - SANCTUARY_Z) <= SANCTUARY_HALF_D * s + pad
        ) return true
        // Anno 1800 Victorian Brick Factory footprint (East-Southeast Clay-Industrial Terrace)
        if (abs(x - BRICK_FACTORY_X) <= BRICK_FACTORY_HALF_W * s + pad &&
            abs(z - BRICK_FACTORY_Z) <= BRICK_FACTORY_HALF_D * s + pad
        ) return true
        // Anno 1800 Royal Combat Engineer Training Camp footprint (SE Military-Industrial Terrace)
        if (abs(x - ENGINEER_CAMP_X) <= ENGINEER_CAMP_HALF_W * s + pad &&
            abs(z - ENGINEER_CAMP_Z) <= ENGINEER_CAMP_HALF_D * s + pad
        ) return true
        // Anno 1800 Woodland Frontier Scout Training Camp footprint (NE Frontier Meadow)
        if (abs(x - SCOUT_CAMP_X) <= SCOUT_CAMP_HALF_W * s + pad &&
            abs(z - SCOUT_CAMP_Z) <= SCOUT_CAMP_HALF_D * s + pad
        ) return true
        // Anno 1800 Grand Half-Timbered Tavern & Beer Garden footprint (Northern Royal Civic Boulevard)
        if (abs(x - TAVERN_X) <= TAVERN_HALF_W * s + pad &&
            abs(z - TAVERN_Z) <= TAVERN_HALF_D * s + pad
        ) return true
        // Anno 1800 Royal Archaeologist Academy & Excavation Training Institute footprint (East Academic Terrace)
        if (abs(x - ARCHAEOLOGY_ACADEMY_X) <= ARCHAEOLOGY_ACADEMY_HALF_W * s + pad &&
            abs(z - ARCHAEOLOGY_ACADEMY_Z) <= ARCHAEOLOGY_ACADEMY_HALF_D * s + pad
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
        // Keep random forest trees strictly clear of all Fossil ("화석 지형") & Ancient Ruins ("유적 지형") sites
        for (i in fossilSites.indices) {
            val fs = fossilSites[i]
            val clearR = max(fs.rx, fs.rz) * 0.96f + 4f
            val dx = x - fs.x
            if (abs(dx) >= clearR) continue
            val dz = z - fs.z
            if (abs(dz) >= clearR) continue
            if (dx * dx + dz * dz < clearR * clearR) return true
        }
        for (i in ruinsSites.indices) {
            val rs = ruinsSites[i]
            val clearR = max(rs.rx, rs.rz) * 0.96f + 4f
            val dx = x - rs.x
            if (abs(dx) >= clearR) continue
            val dz = z - rs.z
            if (abs(dz) >= clearR) continue
            if (dx * dx + dz * dz < clearR * clearR) return true
        }
        // Keep random forest trees strictly clear of all 36 Natural Riverside Sandbar Beaches ("강변 모래지형")
        if (isInsideRiverSandbar(x, z, marginScale = 0.95f)) return true
        // Condition 2: Clear all countryside & forest trees along the Aurelia Citadel Fortress Wall corridor!
        if (isNearCitadelWall(x, z, halfCorridor = 11.5f)) return true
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
        } else if (abs(x) < activeHalfW && abs(z) < activeHalfD) {
            // Outer Continent / Supercontinent Ultra-Detailed Terrain Zones (O(1) spatial grid lookup)
            val gx = ((x + activeHalfW) * activeOzInvCellX).toInt().coerceIn(0, OZ_GRID_COLS - 1)
            val gz = ((z + activeHalfD) * activeOzInvCellZ).toInt().coerceIn(0, OZ_GRID_ROWS - 1)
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
        if (abs(x) > activeHalfW || abs(z) > activeHalfD) return false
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
        if (hasLockedCentralVillage && abs(x) < 300f && abs(z) < 300f) return null
        if (abs(x) > activeHalfW || abs(z) > activeHalfD) return null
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
            if (!mask.isFinite() || mask <= 0.03f) {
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
            // Smoothly converge to exact ocean surface level y = -0.85f before the shoreline!
            val coastFade = smoothstep(0.04f, 0.28f, mask)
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
            val coastFade = if (cx.isFinite() && cz.isFinite()) smoothstep(0.035f, 0.24f, continentMask(cx, cz)) else 0f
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
    private val nineContinentRivers: List<ExpandedRiverSpec> = listOf(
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
        // 16 GRAND WINDING RIVERS ACROSS ALL 8 ORGANICALLY PLACED OUTER CONTINENTS (2 EACH)
        // Exact same silky Catmull-Rom ribbon & flowing-water shader quality as Aurelia!
        // =========================================================================
        // 5. NORDHEIM DIAGONAL FJORD RIVER (SW Spine -> NE Glacial Fjord Sea)
        ExpandedRiverSpec(
            id = "river_nordheim_fjord",
            nameKo = "노르드 빙하 대하천",
            subtitleKo = "노르드하임 대각선 피오르드 산맥을 따라 북동으로 흐르는 빙하 대하천",
            waypoints = arrayOf(
                floatArrayOf(-18800f + NORDHEIM_DX, -8100f + NORDHEIM_DZ),
                floatArrayOf(-17200f + NORDHEIM_DX, -9300f + NORDHEIM_DZ),
                floatArrayOf(-15800f + NORDHEIM_DX, -10500f + NORDHEIM_DZ),
                floatArrayOf(-14400f + NORDHEIM_DX, -11500f + NORDHEIM_DZ),
                floatArrayOf(-13100f + NORDHEIM_DX, -12400f + NORDHEIM_DZ),
                floatArrayOf(-11800f + NORDHEIM_DX, -13400f + NORDHEIM_DZ),
                floatArrayOf(-10200f + NORDHEIM_DX, -14600f + NORDHEIM_DZ)
            ),
            meanderAmp = 72f, meanderFreq = 3.8f, meanderPhase = 0.5f,
            baseHalfWidth = 108f, bridgeTs = floatArrayOf(), millTs = floatArrayOf(),
            accentHex = 0xFF54B6DB, rngSeed = 83101, baseSeed = 46101
        ),
        // 6. NORDHEIM NORTH ARCTIC ISLAND RIVER (NW Detached Island -> Arctic Channel)
        ExpandedRiverSpec(
            id = "river_nordheim_north",
            nameKo = "노르드 북서 섬 빙하강",
            subtitleKo = "노르드하임 북서 극지 섬을 가로질러 빙하 해협으로 흐르는 청정 강",
            waypoints = arrayOf(
                floatArrayOf(-20400f + NORDHEIM_DX, -15100f + NORDHEIM_DZ),
                floatArrayOf(-19500f + NORDHEIM_DX, -14750f + NORDHEIM_DZ),
                floatArrayOf(-18600f + NORDHEIM_DX, -14400f + NORDHEIM_DZ),
                floatArrayOf(-17700f + NORDHEIM_DX, -14500f + NORDHEIM_DZ),
                floatArrayOf(-16900f + NORDHEIM_DX, -14100f + NORDHEIM_DZ)
            ),
            meanderAmp = 68f, meanderFreq = 3.6f, meanderPhase = 1.7f,
            baseHalfWidth = 102f, bridgeTs = floatArrayOf(), millTs = floatArrayOf(),
            accentHex = 0xFF4EB0D6, rngSeed = 83147, baseSeed = 46201
        ),
        // 7. SOLARIS GRAND RIFT CANYON RIVER (NW Tableland -> Isthmus -> SE Sun Anvil)
        ExpandedRiverSpec(
            id = "river_solaris_canyon",
            nameKo = "솔라리스 대협곡 강",
            subtitleKo = "솔라리스 북서 고원에서 중앙 지협을 지나 남동 붉은 모루로 흐르는 대협곡 강",
            waypoints = arrayOf(
                floatArrayOf(10400f + SOLARIS_DX, -14200f + SOLARIS_DZ),
                floatArrayOf(11900f + SOLARIS_DX, -13400f + SOLARIS_DZ),
                floatArrayOf(13500f + SOLARIS_DX, -12400f + SOLARIS_DZ),
                floatArrayOf(14800f + SOLARIS_DX, -11400f + SOLARIS_DZ),
                floatArrayOf(16300f + SOLARIS_DX, -10300f + SOLARIS_DZ),
                floatArrayOf(17800f + SOLARIS_DX, -9300f + SOLARIS_DZ),
                floatArrayOf(19200f + SOLARIS_DX, -8100f + SOLARIS_DZ)
            ),
            meanderAmp = 78f, meanderFreq = 4.1f, meanderPhase = 0.9f,
            baseHalfWidth = 112f, bridgeTs = floatArrayOf(), millTs = floatArrayOf(),
            accentHex = 0xFF3E9FD2, rngSeed = 83201, baseSeed = 46301
        ),
        // 8. SOLARIS WEST RED-ROCK RIVER (NW Tableland -> Western Sea)
        ExpandedRiverSpec(
            id = "river_solaris_west",
            nameKo = "솔라리스 붉은 강",
            subtitleKo = "솔라리스 북서 고원 발원 · 서부 협곡 해안으로 흐르는 대하천",
            waypoints = arrayOf(
                floatArrayOf(13500f + SOLARIS_DX, -14900f + SOLARIS_DZ),
                floatArrayOf(12200f + SOLARIS_DX, -14200f + SOLARIS_DZ),
                floatArrayOf(11000f + SOLARIS_DX, -13300f + SOLARIS_DZ),
                floatArrayOf(10000f + SOLARIS_DX, -12200f + SOLARIS_DZ),
                floatArrayOf(9200f + SOLARIS_DX, -11200f + SOLARIS_DZ),
                floatArrayOf(8400f + SOLARIS_DX, -10400f + SOLARIS_DZ)
            ),
            meanderAmp = 70f, meanderFreq = 3.9f, meanderPhase = 2.1f,
            baseHalfWidth = 104f, bridgeTs = floatArrayOf(), millTs = floatArrayOf(),
            accentHex = 0xFF3C98CA, rngSeed = 83247, baseSeed = 46401
        ),
        // 9. SAHARANIA GREAT OASIS NILE (SW Tapered Desert Cape -> Northern Sea)
        ExpandedRiverSpec(
            id = "river_saharania_nile",
            nameKo = "사하라니아 대오아시스 강",
            subtitleKo = "사하라니아 남서 곶 발원 · 대사막을 종단해 북부 바다로 흐르는 생명 강",
            waypoints = arrayOf(
                floatArrayOf(-17900f + SAHARANIA_DX, 15200f + SAHARANIA_DZ),
                floatArrayOf(-17500f + SAHARANIA_DX, 13400f + SAHARANIA_DZ),
                floatArrayOf(-17200f + SAHARANIA_DX, 11400f + SAHARANIA_DZ),
                floatArrayOf(-16600f + SAHARANIA_DX, 9500f + SAHARANIA_DZ),
                floatArrayOf(-15800f + SAHARANIA_DX, 8100f + SAHARANIA_DZ),
                floatArrayOf(-15200f + SAHARANIA_DX, 6800f + SAHARANIA_DZ)
            ),
            meanderAmp = 82f, meanderFreq = 4.3f, meanderPhase = 1.2f,
            baseHalfWidth = 118f, bridgeTs = floatArrayOf(), millTs = floatArrayOf(),
            accentHex = 0xFF38A4C8, rngSeed = 83301, baseSeed = 46501
        ),
        // 10. SAHARANIA NORTH WEDGE RIVER (Eastern Savanna -> Western Erg Coast)
        ExpandedRiverSpec(
            id = "river_saharania_west",
            nameKo = "사하라 북부 오아시스 강",
            subtitleKo = "사하라니아 동부 사바나 발원 · 북부 대사막을 가로질러 서해로 흐르는 강",
            waypoints = arrayOf(
                floatArrayOf(-11200f + SAHARANIA_DX, 8300f + SAHARANIA_DZ),
                floatArrayOf(-13000f + SAHARANIA_DX, 8100f + SAHARANIA_DZ),
                floatArrayOf(-15000f + SAHARANIA_DX, 8000f + SAHARANIA_DZ),
                floatArrayOf(-17000f + SAHARANIA_DX, 8200f + SAHARANIA_DZ),
                floatArrayOf(-19100f + SAHARANIA_DX, 8400f + SAHARANIA_DZ)
            ),
            meanderAmp = 68f, meanderFreq = 3.6f, meanderPhase = -0.7f,
            baseHalfWidth = 104f, bridgeTs = floatArrayOf(), millTs = floatArrayOf(),
            accentHex = 0xFF3EA8CC, rngSeed = 83347, baseSeed = 46601
        ),
        // 11. AMAZON GREAT RIVER / SOLIMÕES (SW Rainforest -> Western Mangrove Strait; wide serpentine Amazon course)
        ExpandedRiverSpec(
            id = "river_verdantia_amazon",
            nameKo = "아마존 대하 본류",
            subtitleKo = "아마존 남서 원시 밀림 발원 · 황토빛 대하가 맹그로브 해협으로 굽이치는 대열대강 · 빅토리아 수련·분홍돌고래",
            waypoints = arrayOf(
                floatArrayOf(15200f + VERDANTIA_DX, 15300f + VERDANTIA_DZ),
                floatArrayOf(13900f + VERDANTIA_DX, 14900f + VERDANTIA_DZ),
                floatArrayOf(12400f + VERDANTIA_DX, 14500f + VERDANTIA_DZ),
                floatArrayOf(11100f + VERDANTIA_DX, 14200f + VERDANTIA_DZ),
                floatArrayOf(9900f + VERDANTIA_DX, 13800f + VERDANTIA_DZ)
            ),
            meanderAmp = 114f, meanderFreq = 4.6f, meanderPhase = 0.4f,
            baseHalfWidth = 136f, bridgeTs = floatArrayOf(), millTs = floatArrayOf(),
            accentHex = 0xFFA87D42, rngSeed = 83401, baseSeed = 46701
        ),
        // 12. AMAZON RIO NEGRO TRIBUTARY (NE Rainforest -> North Sea; deep tannin blackwater river)
        ExpandedRiverSpec(
            id = "river_verdantia_north",
            nameKo = "리오 네그로 지류",
            subtitleKo = "아마존 북동 우림 고지 발원 · 짙은 흑수(黑水)가 맹그로브·아사이 야자 숲을 가르는 열대 지류",
            waypoints = arrayOf(
                floatArrayOf(20100f + VERDANTIA_DX, 10300f + VERDANTIA_DZ),
                floatArrayOf(19500f + VERDANTIA_DX, 9200f + VERDANTIA_DZ),
                floatArrayOf(18700f + VERDANTIA_DX, 8100f + VERDANTIA_DZ),
                floatArrayOf(17900f + VERDANTIA_DX, 7200f + VERDANTIA_DZ)
            ),
            meanderAmp = 94f, meanderFreq = 4.3f, meanderPhase = 2.4f,
            baseHalfWidth = 118f, bridgeTs = floatArrayOf(), millTs = floatArrayOf(),
            accentHex = 0xFF1E7B68, rngSeed = 83447, baseSeed = 46801
        ),
        // 12b. AMAZON TAPAJÓS TRIBUTARY (NW Rainforest Island — winding serpentine canopy corridor)
        ExpandedRiverSpec(
            id = "river_verdantia_tapajos",
            nameKo = "타파조스 아마존 지류",
            subtitleKo = "아마존 북서 원시 섬을 사선으로 굽이치는 열대 지류 · 수상 팔라피타 마을·빅토리아 수련 군락",
            waypoints = arrayOf(
                floatArrayOf(13150f + VERDANTIA_DX, 9950f + VERDANTIA_DZ),
                floatArrayOf(12150f + VERDANTIA_DX, 9200f + VERDANTIA_DZ),
                floatArrayOf(11150f + VERDANTIA_DX, 8450f + VERDANTIA_DZ),
                floatArrayOf(10150f + VERDANTIA_DX, 7750f + VERDANTIA_DZ),
                floatArrayOf(9150f + VERDANTIA_DX, 7050f + VERDANTIA_DZ)
            ),
            meanderAmp = 104f, meanderFreq = 4.5f, meanderPhase = 1.1f,
            baseHalfWidth = 112f, bridgeTs = floatArrayOf(), millTs = floatArrayOf(),
            accentHex = 0xFF9E7744, rngSeed = 83471, baseSeed = 46841
        ),
        // 12c. AMAZON XINGU TRIBUTARY (SE Rainforest Island — deep jungle emerald river)
        ExpandedRiverSpec(
            id = "river_verdantia_xingu",
            nameKo = "싱구 아마존 지류",
            subtitleKo = "아마존 남동 밀림 섬을 가로지르는 열대 지류 · 고대 밀림 신전 인근 맹그로브 강변",
            waypoints = arrayOf(
                floatArrayOf(20550f + VERDANTIA_DX, 15050f + VERDANTIA_DZ),
                floatArrayOf(19750f + VERDANTIA_DX, 14500f + VERDANTIA_DZ),
                floatArrayOf(18950f + VERDANTIA_DX, 14050f + VERDANTIA_DZ),
                floatArrayOf(18150f + VERDANTIA_DX, 13550f + VERDANTIA_DZ)
            ),
            meanderAmp = 92f, meanderFreq = 4.2f, meanderPhase = -0.8f,
            baseHalfWidth = 106f, bridgeTs = floatArrayOf(), millTs = floatArrayOf(),
            accentHex = 0xFF22846E, rngSeed = 83489, baseSeed = 46871
        ),
        // 13. VALERIA WEST WING RIVER (NW Highlands -> SW Wing Coast)
        ExpandedRiverSpec(
            id = "river_valeria_west",
            nameKo = "발레리아 서부 대하천",
            subtitleKo = "발레리아 서부 날개 북단 발원 · 초원 계곡을 종단해 남서 해안으로 흐르는 맑은 강",
            waypoints = arrayOf(
                floatArrayOf(-4100f + VALERIA_DX, -15800f + VALERIA_DZ),
                floatArrayOf(-4300f + VALERIA_DX, -14300f + VALERIA_DZ),
                floatArrayOf(-4450f + VALERIA_DX, -12800f + VALERIA_DZ),
                floatArrayOf(-4600f + VALERIA_DX, -11300f + VALERIA_DZ),
                floatArrayOf(-4800f + VALERIA_DX, -9700f + VALERIA_DZ),
                floatArrayOf(-5000f + VALERIA_DX, -8400f + VALERIA_DZ)
            ),
            meanderAmp = 74f, meanderFreq = 4.0f, meanderPhase = 0.8f,
            baseHalfWidth = 110f, bridgeTs = floatArrayOf(), millTs = floatArrayOf(),
            accentHex = 0xFF3E9FD4, rngSeed = 83501, baseSeed = 46901
        ),
        // 14. VALERIA EAST WING RIVER (NE Highlands -> SE Wing Coast)
        ExpandedRiverSpec(
            id = "river_valeria_east",
            nameKo = "발레리아 동부 대하천",
            subtitleKo = "발레리아 동부 날개 고원 발원 · 남동 해안으로 굽이치는 에메랄드 강",
            waypoints = arrayOf(
                floatArrayOf(4600f + VALERIA_DX, -15500f + VALERIA_DZ),
                floatArrayOf(4350f + VALERIA_DX, -14000f + VALERIA_DZ),
                floatArrayOf(4150f + VALERIA_DX, -12600f + VALERIA_DZ),
                floatArrayOf(4200f + VALERIA_DX, -11100f + VALERIA_DZ),
                floatArrayOf(4350f + VALERIA_DX, -9600f + VALERIA_DZ),
                floatArrayOf(4450f + VALERIA_DX, -8400f + VALERIA_DZ)
            ),
            meanderAmp = 72f, meanderFreq = 3.8f, meanderPhase = 1.9f,
            baseHalfWidth = 108f, bridgeTs = floatArrayOf(), millTs = floatArrayOf(),
            accentHex = 0xFF3C9CD2, rngSeed = 83547, baseSeed = 47001
        ),
        // 15. SYLVANIA NORTHWEST ARM RIVER (Central Heartland -> WNW Finger Cape)
        ExpandedRiverSpec(
            id = "river_sylvania_nw",
            nameKo = "실바니아 서북 반도 강",
            subtitleKo = "실바니아 중앙 구릉 발원 · 서북 반도를 가로질러 바다로 흐르는 강",
            waypoints = arrayOf(
                floatArrayOf(-400f + SYLVANIA_DX, 12700f + SYLVANIA_DZ),
                floatArrayOf(-1800f + SYLVANIA_DX, 11700f + SYLVANIA_DZ),
                floatArrayOf(-3250f + SYLVANIA_DX, 10750f + SYLVANIA_DZ),
                floatArrayOf(-4550f + SYLVANIA_DX, 9700f + SYLVANIA_DZ),
                floatArrayOf(-5750f + SYLVANIA_DX, 8700f + SYLVANIA_DZ)
            ),
            meanderAmp = 76f, meanderFreq = 4.1f, meanderPhase = 0.6f,
            baseHalfWidth = 112f, bridgeTs = floatArrayOf(), millTs = floatArrayOf(),
            accentHex = 0xFF389BD0, rngSeed = 83601, baseSeed = 47101
        ),
        // 16. SYLVANIA NORTHEAST ARM RIVER (Central Highlands -> ENE Sabre Cape)
        ExpandedRiverSpec(
            id = "river_sylvania_ne",
            nameKo = "실바니아 청록 대하천",
            subtitleKo = "실바니아 중앙 고원 발원 · 동북 반도 초원을 관통해 흐르는 대하천",
            waypoints = arrayOf(
                floatArrayOf(400f + SYLVANIA_DX, 12500f + SYLVANIA_DZ),
                floatArrayOf(1900f + SYLVANIA_DX, 12100f + SYLVANIA_DZ),
                floatArrayOf(3400f + SYLVANIA_DX, 11600f + SYLVANIA_DZ),
                floatArrayOf(4800f + SYLVANIA_DX, 10900f + SYLVANIA_DZ),
                floatArrayOf(6050f + SYLVANIA_DX, 10100f + SYLVANIA_DZ)
            ),
            meanderAmp = 74f, meanderFreq = 3.9f, meanderPhase = 2.2f,
            baseHalfWidth = 108f, bridgeTs = floatArrayOf(), millTs = floatArrayOf(),
            accentHex = 0xFF3A9AD0, rngSeed = 83647, baseSeed = 47201
        ),
        // 17. AVALON EASTERN BOOT-SPINE RIVER (Northern Spine -> SE Boot Heel Coast)
        ExpandedRiverSpec(
            id = "river_avalon_north",
            nameKo = "아발론 본섬 대하천",
            subtitleKo = "아발론 북부 능선 발원 · 장화 반도를 종단해 남동 곶 대양으로 흐르는 강",
            waypoints = arrayOf(
                floatArrayOf(-18900f + AVALON_DX, -3900f + AVALON_DZ),
                floatArrayOf(-19250f + AVALON_DX, -2100f + AVALON_DZ),
                floatArrayOf(-19400f + AVALON_DX, -200f + AVALON_DZ),
                floatArrayOf(-19300f + AVALON_DX, 1500f + AVALON_DZ),
                floatArrayOf(-17800f + AVALON_DX, 2800f + AVALON_DZ),
                floatArrayOf(-15800f + AVALON_DX, 3600f + AVALON_DZ)
            ),
            meanderAmp = 74f, meanderFreq = 4.0f, meanderPhase = 1.1f,
            baseHalfWidth = 110f, bridgeTs = floatArrayOf(), millTs = floatArrayOf(),
            accentHex = 0xFF3E9FD4, rngSeed = 83701, baseSeed = 47301
        ),
        // 18. AVALON WESTERN EMERALD ISLE RIVER (North Emerald Isle -> South Emerald Coast)
        ExpandedRiverSpec(
            id = "river_avalon_south",
            nameKo = "아발론 서부 섬 초원 강",
            subtitleKo = "아발론 서부 에메랄드 섬 북단 발원 · 푸른 구릉을 지나 남해로 흐르는 강",
            waypoints = arrayOf(
                floatArrayOf(-25500f + AVALON_DX, -2600f + AVALON_DZ),
                floatArrayOf(-25450f + AVALON_DX, -800f + AVALON_DZ),
                floatArrayOf(-25300f + AVALON_DX, 1000f + AVALON_DZ),
                floatArrayOf(-25050f + AVALON_DX, 2500f + AVALON_DZ),
                floatArrayOf(-24750f + AVALON_DX, 3800f + AVALON_DZ)
            ),
            meanderAmp = 72f, meanderFreq = 3.8f, meanderPhase = 2.6f,
            baseHalfWidth = 106f, bridgeTs = floatArrayOf(), millTs = floatArrayOf(),
            accentHex = 0xFF3C9CD2, rngSeed = 83747, baseSeed = 47401
        ),
        // 19. ELDORIA NORTHERN RING RIVER (Western Arc -> Northern Ring -> NE Cape)
        ExpandedRiverSpec(
            id = "river_eldoria_north",
            nameKo = "엘도리아 북부 환초 강",
            subtitleKo = "엘도리아 서부 산록 발원 · 북쪽 환형 반도를 따라 굽이치는 맑은 강",
            waypoints = arrayOf(
                floatArrayOf(16200f + ELDORIA_DX, -1600f + ELDORIA_DZ),
                floatArrayOf(17800f + ELDORIA_DX, -3400f + ELDORIA_DZ),
                floatArrayOf(20200f + ELDORIA_DX, -4250f + ELDORIA_DZ),
                floatArrayOf(22600f + ELDORIA_DX, -4250f + ELDORIA_DZ),
                floatArrayOf(24900f + ELDORIA_DX, -3150f + ELDORIA_DZ),
                floatArrayOf(26200f + ELDORIA_DX, -2200f + ELDORIA_DZ)
            ),
            meanderAmp = 72f, meanderFreq = 3.9f, meanderPhase = 0.7f,
            baseHalfWidth = 108f, bridgeTs = floatArrayOf(), millTs = floatArrayOf(),
            accentHex = 0xFF389BD0, rngSeed = 83801, baseSeed = 47501
        ),
        // 20. ELDORIA SOUTHERN RING RIVER (SW Arc -> Southern Ring -> SE Cape)
        ExpandedRiverSpec(
            id = "river_eldoria_inland",
            nameKo = "엘도리아 남부 환초 강",
            subtitleKo = "엘도리아 남서 구릉 발원 · 남쪽 환형 반도를 따라 동해로 흐르는 대하천",
            waypoints = arrayOf(
                floatArrayOf(16200f + ELDORIA_DX, 1600f + ELDORIA_DZ),
                floatArrayOf(17800f + ELDORIA_DX, 3400f + ELDORIA_DZ),
                floatArrayOf(20200f + ELDORIA_DX, 4250f + ELDORIA_DZ),
                floatArrayOf(22600f + ELDORIA_DX, 4250f + ELDORIA_DZ),
                floatArrayOf(24900f + ELDORIA_DX, 3150f + ELDORIA_DZ),
                floatArrayOf(26200f + ELDORIA_DX, 2200f + ELDORIA_DZ)
            ),
            meanderAmp = 68f, meanderFreq = 3.6f, meanderPhase = 1.8f,
            baseHalfWidth = 106f, bridgeTs = floatArrayOf(), millTs = floatArrayOf(),
            accentHex = 0xFF3A9AD0, rngSeed = 83847, baseSeed = 47601
        )
    )

    private val supercontinentRivers: List<ExpandedRiverSpec> by lazy { SupercontinentSpec.buildRivers() }
    private val realEarthRivers: List<ExpandedRiverSpec> by lazy { RealEarthSpec.buildRivers() }
    private val centralSeaRivers: List<ExpandedRiverSpec> by lazy { CentralSeaSpec.buildRivers() }
    private val fourContinentsRivers: List<ExpandedRiverSpec> by lazy { FourContinentsSpec.buildRivers() }
    private val donutContinentRivers: List<ExpandedRiverSpec> by lazy { DonutContinentSpec.buildRivers() }

    val expandedRivers: List<ExpandedRiverSpec>
        get() = when (activeMapMode) {
            WorldMapMode.SUPERCONTINENT -> supercontinentRivers
            WorldMapMode.REAL_EARTH -> realEarthRivers
            WorldMapMode.CENTRAL_SEA -> centralSeaRivers
            WorldMapMode.FOUR_CONTINENTS -> fourContinentsRivers
            WorldMapMode.DONUT_CONTINENT -> donutContinentRivers
            WorldMapMode.NINE_CONTINENTS -> nineContinentRivers
        }

    // =========================================================================
    // 22 SCENIC EMERALD LAKES ACROSS AURELIA (6) & ALL 8 OUTER CONTINENTS (16)
    // =========================================================================
    private val nineContinentLakes: List<ExpandedLakeSpec> = listOf(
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
        // --- 16 SCENIC OUTER-CONTINENT LAKES (2 PER CONTINENT, SHIFTED WITH EACH CONTINENT) ---
        ExpandedLakeSpec(
            id = "lake_nordheim_glacier",
            nameKo = "노르드 빙하 호수",
            subtitleKo = "노르드하임 서부 수정 빙하 호수 · 전나무 호반 · 나무 선착장",
            x = -16600f + NORDHEIM_DX, z = -9700f + NORDHEIM_DZ, rx = 285f, rz = 205f, rot = 0.30f,
            pierAngle = 0.75f, wobblePhase = 1.1f, accentHex = 0xFF4CC6D8,
            rngSeed = 89101, baseSeed = 50101
        ),
        ExpandedLakeSpec(
            id = "lake_nordheim_fjord",
            nameKo = "피오르드 수정 호수",
            subtitleKo = "노르드하임 북동 타이가 호수 · 보트하우스 · 나무 부두 · 나룻배",
            x = -11400f + NORDHEIM_DX, z = -13800f + NORDHEIM_DZ, rx = 260f, rz = 185f, rot = -0.38f,
            pierAngle = 2.10f, wobblePhase = 2.7f, accentHex = 0xFF44BCD0,
            rngSeed = 89147, baseSeed = 50201
        ),
        ExpandedLakeSpec(
            id = "lake_solaris_rift",
            nameKo = "솔라리스 지구대 호수",
            subtitleKo = "솔라리스 남동 모루 청록 지구대 호수 · 붉은 암벽 호반 · 선착장",
            x = 18200f + SOLARIS_DX, z = -9000f + SOLARIS_DZ, rx = 295f, rz = 205f, rot = -0.25f,
            pierAngle = -2.20f, wobblePhase = 3.4f, accentHex = 0xFF32B2C2,
            rngSeed = 89201, baseSeed = 50301
        ),
        ExpandedLakeSpec(
            id = "lake_solaris_mesa",
            nameKo = "붉은 메사 호수",
            subtitleKo = "솔라리스 북서 고원 오아시스 호수 · 나무 부두 · 나룻배",
            x = 11200f + SOLARIS_DX, z = -13800f + SOLARIS_DZ, rx = 250f, rz = 178f, rot = 0.42f,
            pierAngle = 0.90f, wobblePhase = 4.6f, accentHex = 0xFF38B8C0,
            rngSeed = 89247, baseSeed = 50401
        ),
        ExpandedLakeSpec(
            id = "lake_saharania_oasis_west",
            nameKo = "황금 오아시스 호수",
            subtitleKo = "사하라니아 서남 사구 야자수 오아시스 · 에메랄드 물가 · 선착장",
            x = -17200f + SAHARANIA_DX, z = 10800f + SAHARANIA_DZ, rx = 275f, rz = 195f, rot = 0.22f,
            pierAngle = -0.55f, wobblePhase = 1.8f, accentHex = 0xFF2EC2B0,
            rngSeed = 89301, baseSeed = 50501
        ),
        ExpandedLakeSpec(
            id = "lake_saharania_oasis_east",
            nameKo = "에메랄드 사바나 호수",
            subtitleKo = "사하라니아 남동 섬 사바나 호수 · 야자수·아카시아 호반 · 보트하우스",
            x = -10200f + SAHARANIA_DX, z = 13200f + SAHARANIA_DZ, rx = 260f, rz = 185f, rot = -0.32f,
            pierAngle = 2.45f, wobblePhase = 5.1f, accentHex = 0xFF30C4B4,
            rngSeed = 89347, baseSeed = 50601
        ),
        ExpandedLakeSpec(
            id = "lake_verdantia_emerald",
            nameKo = "아마존 비취 우각호",
            subtitleKo = "아마존 북동 우림 우각호 · 거대 빅토리아 수련 · 맹그로브 호반 · 나무 부두",
            x = 18700f + VERDANTIA_DX, z = 8200f + VERDANTIA_DZ, rx = 285f, rz = 205f, rot = -0.28f,
            pierAngle = -1.75f, wobblePhase = 2.3f, accentHex = 0xFF28C0AC,
            rngSeed = 89401, baseSeed = 50701
        ),
        ExpandedLakeSpec(
            id = "lake_verdantia_lagoon",
            nameKo = "아마존 빅토리아 수련 호수",
            subtitleKo = "아마존 남서 바르제아 홍수림 호수 · 거대 빅토리아 수련 · 맹그로브 · 보트하우스",
            x = 12200f + VERDANTIA_DX, z = 14400f + VERDANTIA_DZ, rx = 275f, rz = 195f, rot = 0.36f,
            pierAngle = 0.65f, wobblePhase = 3.9f, accentHex = 0xFF2ABAB0,
            rngSeed = 89447, baseSeed = 50801
        ),
        ExpandedLakeSpec(
            id = "lake_valeria_crown",
            nameKo = "발레리아 서부 호수",
            subtitleKo = "발레리아 서부 날개 수정 호수 · 참나무 호반 · 나무 선착장 · 나룻배",
            x = -4400f + VALERIA_DX, z = -12900f + VALERIA_DZ, rx = 265f, rz = 190f, rot = 0.28f,
            pierAngle = 0.72f, wobblePhase = 1.4f, accentHex = 0xFF2FB8B2,
            rngSeed = 89501, baseSeed = 50901
        ),
        ExpandedLakeSpec(
            id = "lake_valeria_east",
            nameKo = "발레리아 에메랄드 호수",
            subtitleKo = "발레리아 동부 날개 호수 · 보트하우스 · 낚시 부두 · 나룻배",
            x = 4100f + VALERIA_DX, z = -12600f + VALERIA_DZ, rx = 255f, rz = 182f, rot = -0.34f,
            pierAngle = 2.15f, wobblePhase = 2.9f, accentHex = 0xFF2CB4B0,
            rngSeed = 89547, baseSeed = 51001
        ),
        ExpandedLakeSpec(
            id = "lake_sylvania_west",
            nameKo = "실바니아 숲 호수",
            subtitleKo = "실바니아 서북 반도 맑은 호수 · 참나무 호반 · 선착장 · 나룻배",
            x = -2800f + SYLVANIA_DX, z = 11000f + SYLVANIA_DZ, rx = 260f, rz = 185f, rot = 0.40f,
            pierAngle = -0.75f, wobblePhase = 3.6f, accentHex = 0xFF30B8B4,
            rngSeed = 89601, baseSeed = 51101
        ),
        ExpandedLakeSpec(
            id = "lake_sylvania_south",
            nameKo = "실바니아 남부 호수",
            subtitleKo = "실바니아 남쪽 꼬리 반도 청옥 호수 · 나무 부두 · 보트하우스 · 나룻배",
            x = 900f + SYLVANIA_DX, z = 15800f + SYLVANIA_DZ, rx = 255f, rz = 180f, rot = -0.26f,
            pierAngle = 1.85f, wobblePhase = 4.8f, accentHex = 0xFF2AAEB2,
            rngSeed = 89647, baseSeed = 51201
        ),
        ExpandedLakeSpec(
            id = "lake_avalon_mist",
            nameKo = "아발론 안개 호수",
            subtitleKo = "아발론 본섬 평원 수정 호수 · 참나무·전나무 호반 · 선착장",
            x = -19300f + AVALON_DX, z = -1200f + AVALON_DZ, rx = 265f, rz = 188f, rot = 0.32f,
            pierAngle = -2.10f, wobblePhase = 1.7f, accentHex = 0xFF2EB6B0,
            rngSeed = 89701, baseSeed = 51301
        ),
        ExpandedLakeSpec(
            id = "lake_avalon_meadow",
            nameKo = "아발론 초원 호수",
            subtitleKo = "아발론 서부 에메랄드 섬 호수 · 보트하우스 · 나룻배",
            x = -25400f + AVALON_DX, z = -600f + AVALON_DZ, rx = 250f, rz = 178f, rot = -0.35f,
            pierAngle = 0.55f, wobblePhase = 5.2f, accentHex = 0xFF32BEB4,
            rngSeed = 89747, baseSeed = 51401
        ),
        ExpandedLakeSpec(
            id = "lake_eldoria_north",
            nameKo = "엘도리아 북부 호수",
            subtitleKo = "엘도리아 북부 환초 수정 호수 · 나무 낚시 부두 · 나룻배",
            x = 21250f + ELDORIA_DX, z = -4300f + ELDORIA_DZ, rx = 255f, rz = 180f, rot = -0.28f,
            pierAngle = 2.30f, wobblePhase = 2.4f, accentHex = 0xFF2FB8B2,
            rngSeed = 89801, baseSeed = 51501
        ),
        ExpandedLakeSpec(
            id = "lake_eldoria_south",
            nameKo = "엘도리아 남부 호수",
            subtitleKo = "엘도리아 남부 환초 청옥 호수 · 보트하우스 · 나무 부두 · 나룻배",
            x = 21250f + ELDORIA_DX, z = 4300f + ELDORIA_DZ, rx = 265f, rz = 186f, rot = 0.30f,
            pierAngle = -1.65f, wobblePhase = 4.1f, accentHex = 0xFF2CB4B0,
            rngSeed = 89847, baseSeed = 51601
        )
    )

    private val supercontinentLakes: List<ExpandedLakeSpec> by lazy { SupercontinentSpec.buildLakes() }
    private val realEarthLakes: List<ExpandedLakeSpec> by lazy { RealEarthSpec.buildLakes() }
    private val centralSeaLakes: List<ExpandedLakeSpec> by lazy { CentralSeaSpec.buildLakes() }
    private val fourContinentsLakes: List<ExpandedLakeSpec> by lazy { FourContinentsSpec.buildLakes() }
    private val donutContinentLakes: List<ExpandedLakeSpec> by lazy { DonutContinentSpec.buildLakes() }

    val expandedLakes: List<ExpandedLakeSpec>
        get() = when (activeMapMode) {
            WorldMapMode.SUPERCONTINENT -> supercontinentLakes
            WorldMapMode.REAL_EARTH -> realEarthLakes
            WorldMapMode.CENTRAL_SEA -> centralSeaLakes
            WorldMapMode.FOUR_CONTINENTS -> fourContinentsLakes
            WorldMapMode.DONUT_CONTINENT -> donutContinentLakes
            WorldMapMode.NINE_CONTINENTS -> nineContinentLakes
        }

    // =========================================================================
    // 75 BALANCED TERRAIN ZONES ACROSS THE 10x+ EXPANDED AURELIA MAIN CONTINENT
    // (25 Grand Primeval Forests, 25 Stepped Hematite Iron Mines, 25 Monumental Granite Quarries)
    // 36 curated anchors + 39 deterministic geography-verified, 8-sector balanced zones!
    // Strictly outside the locked ±620 heartland, all 5 inner Aurelia towns, and the Great River.
    // =========================================================================
    private val expandedAureliaZonesCache = ModeCached {
        if (!hasLockedCentralVillage) return@ModeCached emptyList<ExpandedZoneSpec>()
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

    val expandedAureliaZones: List<ExpandedZoneSpec> get() = expandedAureliaZonesCache.get()

    private val expandedZoneGridCache = ModeCached {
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
    private val expandedZoneGrid: Array<IntArray?> get() = expandedZoneGridCache.get()

    // =========================================================================
    // 80 ULTRA-DETAILED OUTER TERRAIN ZONES (10 PER CONTINENT / PROVINCE:
    // 4 Grand Biome Forests + 3 Stepped Iron Mines + 3 Monumental Quarries each)
    // Geography-verified on dry, non-river, non-lake land!
    // =========================================================================
    private val expandedOuterZonesCache = ModeCached {
        val zones = ArrayList<ExpandedZoneSpec>(80)
        data class ContinentBox(
            val idPrefix: String,
            val labelKo: String,
            val minX: Float, val maxX: Float,
            val minZ: Float, val maxZ: Float,
            val forestLabel: String,
            val forestSub: String,
            val forestAccent: Long
        )
        val boxes = when (activeMapMode) {
            WorldMapMode.SUPERCONTINENT -> SupercontinentSpec.outerZoneBoxes.map { b ->
                ContinentBox(
                    b.idPrefix, b.labelKo, b.minX, b.maxX, b.minZ, b.maxZ,
                    "원시 삼림", "${b.labelKo} 온대 참나무·전나무 대원시림 · 나무꾼 오두막", 0xFF428848L
                )
            }.toTypedArray()
            WorldMapMode.REAL_EARTH -> RealEarthSpec.outerZoneBoxes.map { b ->
                ContinentBox(
                    b.idPrefix, b.labelKo, b.minX, b.maxX, b.minZ, b.maxZ,
                    "원시 삼림", "${b.labelKo} 온대 참나무·전나무 대원시림 · 나무꾼 오두막", 0xFF428848L
                )
            }.toTypedArray()
            WorldMapMode.CENTRAL_SEA -> CentralSeaSpec.outerZoneBoxes.map { b ->
                ContinentBox(
                    b.idPrefix, b.labelKo, b.minX, b.maxX, b.minZ, b.maxZ,
                    "원시 삼림", "${b.labelKo} 온대 참나무·전나무 대원시림 · 나무꾼 오두막", 0xFF428848L
                )
            }.toTypedArray()
            WorldMapMode.FOUR_CONTINENTS -> FourContinentsSpec.outerZoneBoxes.map { b ->
                ContinentBox(
                    b.idPrefix, b.labelKo, b.minX, b.maxX, b.minZ, b.maxZ,
                    "원시 삼림", "${b.labelKo} 온대 참나무·전나무 대원시림 · 나무꾼 오두막", 0xFF428848L
                )
            }.toTypedArray()
            WorldMapMode.DONUT_CONTINENT -> DonutContinentSpec.outerZoneBoxes.map { b ->
                ContinentBox(
                    b.idPrefix, b.labelKo, b.minX, b.maxX, b.minZ, b.maxZ,
                    "원시 삼림", "${b.labelKo} 온대 참나무·전나무 대원시림 · 나무꾼 오두막", 0xFF428848L
                )
            }.toTypedArray()
            WorldMapMode.NINE_CONTINENTS -> arrayOf(
                ContinentBox("nord", "노르드하임", TIER4_MIN_X + 700f, TIER4_MAX_X - 700f, TIER4_MIN_Z + 700f, TIER4_MAX_Z - 700f, "타이가 대수림", "노르드하임 전나무·가문비 원시림 · 나무꾼 오두막", 0xFF3E8A68L),
                ContinentBox("sol", "솔라리스", TIER5_MIN_X + 700f, TIER5_MAX_X - 700f, TIER5_MIN_Z + 700f, TIER5_MAX_Z - 700f, "고원 삼림", "솔라리스 붉은 고원 계곡 수림 · 나무꾼 오두막", 0xFF6A9446L),
                ContinentBox("sah", "사하라니아", TIER6_MIN_X + 700f, TIER6_MAX_X - 700f, TIER6_MIN_Z + 700f, TIER6_MAX_Z - 700f, "오아시스 수림", "사하라니아 야자수·아카시아 대수림 · 사막 오두막", 0xFF569E48L),
                ContinentBox("verd", "아마존 대우림", TIER7_MIN_X + 700f, TIER7_MAX_X - 700f, TIER7_MIN_Z + 700f, TIER7_MAX_Z - 700f, "아마존 대원시림", "아마존 거대 카폭나무·아사이 야자·헬리코니아 원시 밀림 군락 · 정글 오두막", 0xFF1F8A44L),
                ContinentBox("val", "발레리아", TIER8_MIN_X + 700f, TIER8_MAX_X - 700f, TIER8_MIN_Z + 700f, TIER8_MAX_Z - 700f, "원시 삼림", "발레리아 온대 참나무·전나무 대원시림 · 나무꾼 오두막", 0xFF428848L),
                ContinentBox("syl", "실바니아", TIER9_MIN_X + 700f, TIER9_MAX_X - 700f, TIER9_MIN_Z + 700f, TIER9_MAX_Z - 700f, "원시 삼림", "실바니아 온대 참나무·전나무 대원시림 · 나무꾼 오두막", 0xFF428848L),
                ContinentBox("ava", "아발론", TIER10_MIN_X + 700f, TIER10_MAX_X - 700f, TIER10_MIN_Z + 700f, TIER10_MAX_Z - 700f, "원시 삼림", "아발론 온대 참나무·전나무 대원시림 · 나무꾼 오두막", 0xFF428848L),
                ContinentBox("eld", "엘도리아", TIER11_MIN_X + 700f, TIER11_MAX_X - 700f, TIER11_MIN_Z + 700f, TIER11_MAX_Z - 700f, "원시 삼림", "엘도리아 온대 참나무·전나무 대원시림 · 나무꾼 오두막", 0xFF428848L)
            )
        }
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
    val expandedOuterZones: List<ExpandedZoneSpec> get() = expandedOuterZonesCache.get()

    private val allExpandedZonesCache = ModeCached {
        ArrayList<ExpandedZoneSpec>(expandedAureliaZones.size + expandedOuterZones.size).apply {
            addAll(expandedAureliaZones)
            addAll(expandedOuterZones)
        }
    }
    val allExpandedZones: List<ExpandedZoneSpec> get() = allExpandedZonesCache.get()

    // Uniform 2D spatial acceleration grid for outer zones (O(1) lookup)
    private const val OZ_GRID_COLS = 36
    private const val OZ_GRID_ROWS = 30
    private val activeOzInvCellX: Float get() = OZ_GRID_COLS / activeWorldWidth
    private val activeOzInvCellZ: Float get() = OZ_GRID_ROWS / activeWorldDepth

    private val outerZoneGridCache = ModeCached {
        val hw = activeHalfW
        val hd = activeHalfD
        val invX = activeOzInvCellX
        val invZ = activeOzInvCellZ
        val lists = Array<ArrayList<Int>?>(OZ_GRID_COLS * OZ_GRID_ROWS) { null }
        val zones = expandedOuterZones
        for (i in zones.indices) {
            val ez = zones[i]
            val maxR = ez.radius + 64f
            val x0 = floor((ez.x - maxR + hw) * invX).toInt().coerceIn(0, OZ_GRID_COLS - 1)
            val x1 = floor((ez.x + maxR + hw) * invX).toInt().coerceIn(0, OZ_GRID_COLS - 1)
            val z0 = floor((ez.z - maxR + hd) * invZ).toInt().coerceIn(0, OZ_GRID_ROWS - 1)
            val z1 = floor((ez.z + maxR + hd) * invZ).toInt().coerceIn(0, OZ_GRID_ROWS - 1)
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
    private val outerZoneGrid: Array<IntArray?> get() = outerZoneGridCache.get()

    private val riverQueryTls = ThreadLocal.withInitial { FloatArray(2) }

    // 13-tier GPU terrain vertex height cache — sized to accommodate 9-Continents, 10x Supercontinent, Real Earth & Central Sea tiles!
    private val tier3CacheSize = max(
        max(
            max(
                max(
                    max((TIER3_HALF_COLS + 1) * (TIER3_ROWS + 1), (SUPER_TIER3_HALF_COLS + 1) * (SUPER_TIER3_ROWS + 1)),
                    (RealEarthSpec.INNER_RING_HALF_COLS + 1) * (RealEarthSpec.INNER_RING_ROWS + 1)
                ),
                (CentralSeaSpec.INNER_RING_HALF_COLS + 1) * (CentralSeaSpec.INNER_RING_ROWS + 1)
            ),
            (FourContinentsSpec.INNER_RING_HALF_COLS + 1) * (FourContinentsSpec.INNER_RING_ROWS + 1)
        ),
        (DonutContinentSpec.INNER_RING_HALF_COLS + 1) * (DonutContinentSpec.INNER_RING_ROWS + 1)
    )
    private val outerTierCacheSize = max(
        max(
            max(
                max(
                    max((OUTER_TIER_COLS + 1) * (OUTER_TIER_ROWS + 1), (SUPER_OUTER_COLS + 1) * (SUPER_OUTER_ROWS + 1)),
                    (RealEarthSpec.OUTER_COLS + 1) * (RealEarthSpec.OUTER_ROWS + 1)
                ),
                (CentralSeaSpec.OUTER_COLS + 1) * (CentralSeaSpec.OUTER_ROWS + 1)
            ),
            (FourContinentsSpec.OUTER_COLS + 1) * (FourContinentsSpec.OUTER_ROWS + 1)
        ),
        (DonutContinentSpec.OUTER_COLS + 1) * (DonutContinentSpec.OUTER_ROWS + 1)
    )
    private val tier0HeightCache = FloatArray(145 * 145).apply { fill(Float.NaN) }
    private val tier1HeightCache = FloatArray(217 * 217).apply { fill(Float.NaN) }
    private val tier2HeightCache = FloatArray(265 * 217).apply { fill(Float.NaN) }
    private val tier3LHeightCache = FloatArray(tier3CacheSize).apply { fill(Float.NaN) }
    private val tier3RHeightCache = FloatArray(tier3CacheSize).apply { fill(Float.NaN) }
    private val tier4HeightCache = FloatArray(outerTierCacheSize).apply { fill(Float.NaN) }
    private val tier5HeightCache = FloatArray(outerTierCacheSize).apply { fill(Float.NaN) }
    private val tier6HeightCache = FloatArray(outerTierCacheSize).apply { fill(Float.NaN) }
    private val tier7HeightCache = FloatArray(outerTierCacheSize).apply { fill(Float.NaN) }
    private val tier8HeightCache = FloatArray(outerTierCacheSize).apply { fill(Float.NaN) }
    private val tier9HeightCache = FloatArray(outerTierCacheSize).apply { fill(Float.NaN) }
    private val tier10HeightCache = FloatArray(outerTierCacheSize).apply { fill(Float.NaN) }
    private val tier11HeightCache = FloatArray(outerTierCacheSize).apply { fill(Float.NaN) }

    /**
     * Ultra-high-resolution 200u-snapped terrain patch covering an active volcanic island on Tier 3
     * (20u spacing on Ignis, 25u spacing on volcanic uninhabited islands — 64x–100x finer than Tier 3!)
     * with exact border stitching to the surrounding 200u Tier 3 ocean grid.
     */
    data class VolcanoPatchSpec(
        val id: String,
        val cx: Float,
        val cz: Float,
        val minX: Float,
        val maxX: Float,
        val minZ: Float,
        val maxZ: Float,
        val cols: Int,
        val rows: Int,
        val step: Float,
        val stitchMult: Int,
        val isIgnis: Boolean,
        val radius: Float,
        val isHorseshoe: Boolean,
        val rot: Float,
        val hasInnerPatch: Boolean = false,
        val innerMinX: Float = 0f,
        val innerMaxX: Float = 0f,
        val innerMinZ: Float = 0f,
        val innerMaxZ: Float = 0f,
        val innerCols: Int = 0,
        val innerRows: Int = 0,
        val innerStep: Float = 0f,
        val innerStitchMult: Int = 1
    )

    private fun buildClampedVolcanoPatch(
        id: String,
        cx: Float,
        cz: Float,
        halfW: Float,
        halfD: Float,
        step: Float,
        stitchMult: Int,
        isIgnis: Boolean,
        radius: Float,
        isHorseshoe: Boolean,
        rot: Float,
        forbiddenBoxes: List<FloatArray>,
        innerHalfTarget: Float = 600f,
        innerStitchMult: Int = 3
    ): VolcanoPatchSpec? {
        fun snap200(v: Float): Float = kotlin.math.round(v / 200f) * 200f
        fun snapStep(v: Float): Float = kotlin.math.round(v / step) * step
        var x0 = (snap200(cx) - halfW).coerceAtLeast(-HALF_W + 200f)
        var x1 = (snap200(cx) + halfW).coerceAtMost(HALF_W - 200f)
        var z0 = (snap200(cz) - halfD).coerceAtLeast(-HALF_D + 200f)
        var z1 = (snap200(cz) + halfD).coerceAtMost(HALF_D - 200f)
        for (b in forbiddenBoxes) {
            if (x0 < b[1] && x1 > b[0] && z0 < b[3] && z1 > b[2]) {
                val penW = min(x1 - b[0], b[1] - x0)
                val penD = min(z1 - b[2], b[3] - z0)
                if (penW <= penD) {
                    if (cx < (b[0] + b[1]) * 0.5f) x1 = min(x1, b[0]) else x0 = max(x0, b[1])
                } else {
                    if (cz < (b[2] + b[3]) * 0.5f) z1 = min(z1, b[2]) else z0 = max(z0, b[3])
                }
            }
        }
        x0 = kotlin.math.ceil(x0 / 200f) * 200f
        x1 = floor(x1 / 200f) * 200f
        z0 = kotlin.math.ceil(z0 / 200f) * 200f
        z1 = floor(z1 / 200f) * 200f
        if (x1 - x0 < 600f || z1 - z0 < 600f) return null
        val cols = kotlin.math.round((x1 - x0) / step).toInt()
        val rows = kotlin.math.round((z1 - z0) / step).toInt()
        if ((cols + 1) * (rows + 1) >= 60000) return null

        // Build nested Ultra-HD summit patch (6.67u spacing!) aligned strictly to outer `step` grid & inset by >= 100u
        val margin = step * 5f
        val scx = snapStep(cx)
        val scz = snapStep(cz)
        val ix0 = (scx - snapStep(innerHalfTarget)).coerceAtLeast(x0 + margin)
        val ix1 = (scx + snapStep(innerHalfTarget)).coerceAtMost(x1 - margin)
        val iz0 = (scz - snapStep(innerHalfTarget)).coerceAtLeast(z0 + margin)
        val iz1 = (scz + snapStep(innerHalfTarget)).coerceAtMost(z1 - margin)
        val innerStep = step / innerStitchMult.toFloat()
        val iCols = kotlin.math.round((ix1 - ix0) / innerStep).toInt()
        val iRows = kotlin.math.round((iz1 - iz0) / innerStep).toInt()
        val validInner = (ix1 - ix0 >= step * 16f) && (iz1 - iz0 >= step * 16f) &&
            ((iCols + 1) * (iRows + 1) < 58000)

        return VolcanoPatchSpec(
            id = id, cx = cx, cz = cz,
            minX = x0, maxX = x1, minZ = z0, maxZ = z1,
            cols = cols, rows = rows, step = step, stitchMult = stitchMult,
            isIgnis = isIgnis, radius = radius, isHorseshoe = isHorseshoe, rot = rot,
            hasInnerPatch = validInner,
            innerMinX = if (validInner) ix0 else 0f,
            innerMaxX = if (validInner) ix1 else 0f,
            innerMinZ = if (validInner) iz0 else 0f,
            innerMaxZ = if (validInner) iz1 else 0f,
            innerCols = if (validInner) iCols else 0,
            innerRows = if (validInner) iRows else 0,
            innerStep = if (validInner) innerStep else 0f,
            innerStitchMult = if (validInner) innerStitchMult else 1
        )
    }

    private val nineContinentVolcanoPatches: List<VolcanoPatchSpec> by lazy {
        val forbidden = ArrayList<FloatArray>(12).apply {
            add(floatArrayOf(-6600f, 6600f, -5400f, 5400f))
            add(floatArrayOf(TIER4_MIN_X, TIER4_MAX_X, TIER4_MIN_Z, TIER4_MAX_Z))
            add(floatArrayOf(TIER5_MIN_X, TIER5_MAX_X, TIER5_MIN_Z, TIER5_MAX_Z))
            add(floatArrayOf(TIER6_MIN_X, TIER6_MAX_X, TIER6_MIN_Z, TIER6_MAX_Z))
            add(floatArrayOf(TIER7_MIN_X, TIER7_MAX_X, TIER7_MIN_Z, TIER7_MAX_Z))
            add(floatArrayOf(TIER8_MIN_X, TIER8_MAX_X, TIER8_MIN_Z, TIER8_MAX_Z))
            add(floatArrayOf(TIER9_MIN_X, TIER9_MAX_X, TIER9_MIN_Z, TIER9_MAX_Z))
            add(floatArrayOf(TIER10_MIN_X, TIER10_MAX_X, TIER10_MIN_Z, TIER10_MAX_Z))
            add(floatArrayOf(TIER11_MIN_X, TIER11_MAX_X, TIER11_MIN_Z, TIER11_MAX_Z))
        }
        val out = ArrayList<VolcanoPatchSpec>(3)
        buildClampedVolcanoPatch(
            id = "ignis",
            cx = IGNIS_X, cz = IGNIS_Z,
            halfW = 1200f, halfD = 1200f,
            step = 20f, stitchMult = 10,
            isIgnis = true, radius = 800f, isHorseshoe = false, rot = 0f,
            forbiddenBoxes = forbidden,
            innerHalfTarget = 640f,
            innerStitchMult = 3
        )?.let { p ->
            out.add(p)
            forbidden.add(floatArrayOf(p.minX, p.maxX, p.minZ, p.maxZ))
        }
        for (isl in nineContinentUninhabitedIslands) {
            if (isl.biome == UninhabitedIslandBiome.VOLCANIC_CALDERA && isl.hasActiveLava) {
                val isHorse = (isl.shape == UninhabitedIslandShape.HORSESHOE_CALDERA)
                buildClampedVolcanoPatch(
                    id = isl.id,
                    cx = isl.cx, cz = isl.cz,
                    halfW = 1600f, halfD = 1600f,
                    step = 20f, stitchMult = 10,
                    isIgnis = false,
                    radius = isl.radius,
                    isHorseshoe = isHorse,
                    rot = isl.rot,
                    forbiddenBoxes = forbidden,
                    innerHalfTarget = if (isHorse) 720f else 640f,
                    innerStitchMult = 3
                )?.let { p ->
                    out.add(p)
                    forbidden.add(floatArrayOf(p.minX, p.maxX, p.minZ, p.maxZ))
                }
            }
        }
        out
    }

    val activeVolcanoPatches: List<VolcanoPatchSpec>
        get() = if (currentMapMode == WorldMapMode.NINE_CONTINENTS) nineContinentVolcanoPatches else emptyList()

    private val volcanoPatchHeightCaches = arrayOfNulls<FloatArray>(4)
    private val volcanoInnerHeightCaches = arrayOfNulls<FloatArray>(4)

    private fun clearTierHeightCaches() {
        tier0HeightCache.fill(Float.NaN)
        tier1HeightCache.fill(Float.NaN)
        tier2HeightCache.fill(Float.NaN)
        tier3LHeightCache.fill(Float.NaN)
        tier3RHeightCache.fill(Float.NaN)
        tier4HeightCache.fill(Float.NaN)
        tier5HeightCache.fill(Float.NaN)
        tier6HeightCache.fill(Float.NaN)
        tier7HeightCache.fill(Float.NaN)
        tier8HeightCache.fill(Float.NaN)
        tier9HeightCache.fill(Float.NaN)
        tier10HeightCache.fill(Float.NaN)
        tier11HeightCache.fill(Float.NaN)
        for (i in volcanoPatchHeightCaches.indices) volcanoPatchHeightCaches[i] = null
        for (i in volcanoInnerHeightCaches.indices) volcanoInnerHeightCaches[i] = null
    }

    // 72 x 56 uniform spatial acceleration grids
    // Eliminates O(N) linear scans of ~108 outer blobs, 20 uninhabited islands, 22 lakes & 24 rivers per vertex!
    private const val SP_GRID_COLS = 72
    private const val SP_GRID_ROWS = 56
    private const val SP_INV_CELL = 1f / 1000f
    private val activeSpInvCellX: Float get() = SP_GRID_COLS / activeWorldWidth
    private val activeSpInvCellZ: Float get() = SP_GRID_ROWS / activeWorldDepth

    private val outerBlobGrid: Array<Array<LandBlob>?> by lazy {
        val buckets = arrayOfNulls<ArrayList<LandBlob>>(SP_GRID_COLS * SP_GRID_ROWS)
        for (blob in outerWorldBlobs) {
            val pad = blob.boundR + 500f // covers max ±460u domain warp with safety margin
            val gx0 = ((blob.cx - pad + HALF_W) * SP_INV_CELL).toInt().coerceIn(0, SP_GRID_COLS - 1)
            val gx1 = ((blob.cx + pad + HALF_W) * SP_INV_CELL).toInt().coerceIn(0, SP_GRID_COLS - 1)
            val gz0 = ((blob.cz - pad + HALF_D) * SP_INV_CELL).toInt().coerceIn(0, SP_GRID_ROWS - 1)
            val gz1 = ((blob.cz + pad + HALF_D) * SP_INV_CELL).toInt().coerceIn(0, SP_GRID_ROWS - 1)
            for (gz in gz0..gz1) {
                val rowOff = gz * SP_GRID_COLS
                for (gx in gx0..gx1) {
                    val idx = rowOff + gx
                    val list = buckets[idx] ?: ArrayList<LandBlob>(6).also { buckets[idx] = it }
                    list.add(blob)
                }
            }
        }
        Array(buckets.size) { i -> buckets[i]?.toTypedArray() }
    }

    private val uninhabitedIslandGrid: Array<Array<UninhabitedIslandSpec>?> by lazy {
        val buckets = arrayOfNulls<ArrayList<UninhabitedIslandSpec>>(SP_GRID_COLS * SP_GRID_ROWS)
        for (isl in uninhabitedIslands) {
            val pad = isl.boundR + 60f
            val gx0 = ((isl.cx - pad + HALF_W) * SP_INV_CELL).toInt().coerceIn(0, SP_GRID_COLS - 1)
            val gx1 = ((isl.cx + pad + HALF_W) * SP_INV_CELL).toInt().coerceIn(0, SP_GRID_COLS - 1)
            val gz0 = ((isl.cz - pad + HALF_D) * SP_INV_CELL).toInt().coerceIn(0, SP_GRID_ROWS - 1)
            val gz1 = ((isl.cz + pad + HALF_D) * SP_INV_CELL).toInt().coerceIn(0, SP_GRID_ROWS - 1)
            for (gz in gz0..gz1) {
                val rowOff = gz * SP_GRID_COLS
                for (gx in gx0..gx1) {
                    val idx = rowOff + gx
                    val list = buckets[idx] ?: ArrayList<UninhabitedIslandSpec>(2).also { buckets[idx] = it }
                    list.add(isl)
                }
            }
        }
        Array(buckets.size) { i -> buckets[i]?.toTypedArray() }
    }

    private val lakeGridCache = ModeCached {
        val hw = activeHalfW
        val hd = activeHalfD
        val invX = activeSpInvCellX
        val invZ = activeSpInvCellZ
        val buckets = arrayOfNulls<ArrayList<ExpandedLakeSpec>>(SP_GRID_COLS * SP_GRID_ROWS)
        for (lake in expandedLakes) {
            val pad = lake.maxBoundR + 40f
            val gx0 = ((lake.x - pad + hw) * invX).toInt().coerceIn(0, SP_GRID_COLS - 1)
            val gx1 = ((lake.x + pad + hw) * invX).toInt().coerceIn(0, SP_GRID_COLS - 1)
            val gz0 = ((lake.z - pad + hd) * invZ).toInt().coerceIn(0, SP_GRID_ROWS - 1)
            val gz1 = ((lake.z + pad + hd) * invZ).toInt().coerceIn(0, SP_GRID_ROWS - 1)
            for (gz in gz0..gz1) {
                val rowOff = gz * SP_GRID_COLS
                for (gx in gx0..gx1) {
                    val idx = rowOff + gx
                    val list = buckets[idx] ?: ArrayList<ExpandedLakeSpec>(2).also { buckets[idx] = it }
                    list.add(lake)
                }
            }
        }
        Array(buckets.size) { i -> buckets[i]?.toTypedArray() }
    }
    private val lakeGrid: Array<Array<ExpandedLakeSpec>?> get() = lakeGridCache.get()

    private val riverGridCache = ModeCached {
        val hw = activeHalfW
        val hd = activeHalfD
        val invX = activeSpInvCellX
        val invZ = activeSpInvCellZ
        val buckets = arrayOfNulls<ArrayList<ExpandedRiverSpec>>(SP_GRID_COLS * SP_GRID_ROWS)
        for (river in expandedRivers) {
            val pad = 160f
            val gx0 = ((river.minX - pad + hw) * invX).toInt().coerceIn(0, SP_GRID_COLS - 1)
            val gx1 = ((river.maxX + pad + hw) * invX).toInt().coerceIn(0, SP_GRID_COLS - 1)
            val gz0 = ((river.minZ - pad + hd) * invZ).toInt().coerceIn(0, SP_GRID_ROWS - 1)
            val gz1 = ((river.maxZ + pad + hd) * invZ).toInt().coerceIn(0, SP_GRID_ROWS - 1)
            for (gz in gz0..gz1) {
                val rowOff = gz * SP_GRID_COLS
                for (gx in gx0..gx1) {
                    val idx = rowOff + gx
                    val list = buckets[idx] ?: ArrayList<ExpandedRiverSpec>(2).also { buckets[idx] = it }
                    list.add(river)
                }
            }
        }
        Array(buckets.size) { i -> buckets[i]?.toTypedArray() }
    }
    private val riverGrid: Array<Array<ExpandedRiverSpec>?> get() = riverGridCache.get()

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
        if (dst.size >= heights.size) {
            for (i in heights.indices) {
                val h = heights[i]
                dst[i] = if (h.isFinite()) h else 0f
            }
        }
    }

    internal fun cacheVolcanoPatchHeights(patchIdx: Int, heights: FloatArray) {
        if (patchIdx !in volcanoPatchHeightCaches.indices) return
        val copy = FloatArray(heights.size) { i ->
            val h = heights[i]
            if (h.isFinite()) h else 0f
        }
        volcanoPatchHeightCaches[patchIdx] = copy
    }

    internal fun cacheVolcanoInnerHeights(patchIdx: Int, heights: FloatArray) {
        if (patchIdx !in volcanoInnerHeightCaches.indices) return
        val copy = FloatArray(heights.size) { i ->
            val h = heights[i]
            if (h.isFinite()) h else 0f
        }
        volcanoInnerHeightCaches[patchIdx] = copy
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

    /** Mountain canyons & waterfalls disabled per user request. */
    val mountainCanyons: List<MountainCanyonSpec> = emptyList()

    /** Pre-warms all lazy geography tables once so parallel terrain builders suffer zero lock contention. */
    fun warmUpCaches(pool: ExecutorService? = null) {
        // Initialize fast spatial lookup grids first (microseconds each, zero lock contention during parallel tasks)
        if (isRealEarthMode) RealEarthSpec.warmUp()
        outerBlobGrid
        uninhabitedIslandGrid
        lakeGrid
        riverGrid
        expandedZoneGrid
        outerZoneGrid
        if (pool != null) {
            val tasks = ArrayList<Callable<Unit>>(6)
            tasks.add(Callable {
                for (r in expandedRivers) r.waterProfile
                riverSandbarGrid
                Unit
            })
            tasks.add(Callable { for (l in expandedLakes) l.waterY; Unit })
            tasks.add(Callable {
                if (hasLockedCentralVillage) {
                    tradingPostSite
                    harborSite
                    shipyardSite
                }
                Unit
            })
            tasks.add(Callable {
                saltPanSite
                sugarcaneSite
                sandQuarrySite
                Unit
            })
            tasks.add(Callable {
                coralReefSites
                oceanHotspotZones
                freshwaterHotspotZones
                flowerMeadowSites
                wildlifeHotspotZones
                polarIcebergs
                if (hasLockedCentralVillage) citadelWallPlan
                Unit
            })
            val futures = tasks.map { pool.submit(it) }
            for (f in futures) f.get()
        } else {
            for (r in expandedRivers) r.waterProfile
            riverSandbarGrid
            for (l in expandedLakes) l.waterY
            if (hasLockedCentralVillage) {
                tradingPostSite
                harborSite
                shipyardSite
            }
            saltPanSite
            sugarcaneSite
            sandQuarrySite
            coralReefSites
            oceanHotspotZones
            freshwaterHotspotZones
            flowerMeadowSites
            wildlifeHotspotZones
            polarIcebergs
            if (hasLockedCentralVillage) citadelWallPlan
        }
    }

    private fun fastDist(dx: Float, dz: Float): Float = sqrt(dx * dx + dz * dz)

    // Key navigable destinations for the World Atlas HUD
    private val landmarksCache = ModeCached {
        if (isDonutContinentMode) {
            val heroReef = coralReefSites.first()
            val dnCity = DonutContinentSpec.donutCities.associateBy { it.id }
            val northPort = dnCity["city_dn_in_n"]
            val eastMid = dnCity["city_dn_mid_e"]
            val westMid = dnCity["city_dn_mid_w"]
            val outerSouth = dnCity["city_dn_out_s"]
            val outerNorth = dnCity["city_dn_out_n"]
            val dnBase = mutableListOf(
                WorldLandmarkPoint("donut_continent_all", "도넛 초대륙 전경", "안쪽 원형 내해 + 바깥쪽 사방 대양을 품은 초대형 도넛 대륙 (180,000×180,000)", 0f, 0f, 245000f, 0xFF3E9FD4),
                WorldLandmarkPoint("dn_south_capital", "도넛 남부 왕립 내해항", "수도 · 도넛 남부 안쪽 원형 바다 전망 왕립 항구 도시 · 온대 평원", DonutContinentSpec.SPAWN_X, DonutContinentSpec.SPAWN_Z, DonutContinentSpec.SPAWN_DISTANCE, 0xFFE5C17B),
                WorldLandmarkPoint("dn_inner_sea", "도넛 중앙 원형 내해", "도넛 한가운데 펼쳐진 광활한 원형 에메랄드·사파이어 내해 · 고래·범고래·산호초", whaleSeaSite[0], whaleSeaSite[1], 2200f, 0xFF1F7CB8),
                WorldLandmarkPoint("dn_outer_ocean", "도넛 바깥쪽 대양", "도넛 대륙을 사방으로 감싸는 광활한 외해 대양 · 상어·참다랑어·고래 회유", 83_800f, -58_000f, 6800f, 0xFF195F94),
                WorldLandmarkPoint("dn_north_port", "북부 왕관 내해항", "안쪽 원형 바다 북안 항구 도시 · 북부 내해 대하천 하구", northPort?.x ?: 0f, northPort?.z ?: -29_400f, 680f, 0xFF68B454),
                WorldLandmarkPoint("dn_east_plain", "동부 비취 대평원", "도넛 동부 초대형 온대 평원 · 비취 성읍 · 동부 외해 대하천", eastMid?.x ?: 51_500f, eastMid?.z ?: 0f, 7600f, 0xFF64B252),
                WorldLandmarkPoint("dn_west_plain", "서부 화강 대평원", "도넛 서부 초대형 온대 평원 · 서부 대초원 영지 · 화강암 산맥", westMid?.x ?: -51_500f, westMid?.z ?: 0f, 7600f, 0xFF5FA84E),
                WorldLandmarkPoint("dn_outer_south", "남부 대양 외항", "도넛 남쪽 바깥 바다에 면한 대양 무역 외항", outerSouth?.x ?: 0f, outerSouth?.z ?: 73_800f, 960f, 0xFF72B454),
                WorldLandmarkPoint("dn_outer_north", "북부 극해 외항", "도넛 북쪽 바깥 바다를 조망하는 북부 외항", outerNorth?.x ?: 0f, outerNorth?.z ?: -73_800f, 960f, 0xFF4F9A58),
                WorldLandmarkPoint("salt_pan", "아노 염전", "도넛 내해 남동안 바닷물 증발지 · 하얀 천일염 산 · 해수 풍차", saltPanSite.centerX, saltPanSite.centerZ, 96f, 0xFFE8EEF2),
                WorldLandmarkPoint("sugarcane_farm", "아노 사탕수수 재배지", "도넛 내해 남동안 사탕수수 밭 · 관개 수로 · 2층 제당소", sugarcaneSite.centerX, sugarcaneSite.centerZ, 96f, 0xFF7CC442),
                WorldLandmarkPoint("sand_quarry", "아노 모래 채굴장", "도넛 내해 남동안 황금 해안 채사장 · 기중기 · 선적 잔교", sandQuarrySite.centerX, sandQuarrySite.centerZ, 102f, 0xFFE2BE6E),
                WorldLandmarkPoint("coral_reef", heroReef.nameKo, heroReef.subtitleKo, heroReef.x, heroReef.z, 118f, 0xFF2ED4C8, isOceanHotspot = true),
                WorldLandmarkPoint("mudflat_coastal", "도넛 내해 갯벌 진흙지대", "안쪽 원형 바다 연안 갯벌 · 갯골 물웅덩이 · 목조 잔교", coastalMudflatSite.centerX, coastalMudflatSite.centerZ, 118f, 0xFF8C735B)
            )
            fossilSites.firstOrNull()?.let { heroFossil ->
                dnBase.add(WorldLandmarkPoint("fossil_hero", heroFossil.nameKo, heroFossil.subtitleKo, heroFossil.x, heroFossil.z, 114f, 0xFFD4A25A))
            }
            ruinsSites.firstOrNull()?.let { heroRuins ->
                dnBase.add(WorldLandmarkPoint("ruins_hero", heroRuins.nameKo, heroRuins.subtitleKo, heroRuins.x, heroRuins.z, 116f, 0xFFA2B8A8))
            }
            wildlifeHotspotZones.firstOrNull { it.type == WildlifeHotspotType.RABBIT_WARREN }?.let { heroRabbit ->
                dnBase.add(WorldLandmarkPoint("rabbit_region", heroRabbit.nameKo, heroRabbit.subtitleKo, heroRabbit.x, heroRabbit.z, 92f, 0xFFF29EC4))
            }
            for (hz in oceanHotspotZones) {
                dnBase.add(
                    WorldLandmarkPoint(
                        id = if (hz.id == "ocean_zone_whale_hero") "whale_sea" else hz.id,
                        nameKo = hz.nameKo,
                        subtitleKo = hz.subtitleKo,
                        x = hz.x,
                        z = hz.z,
                        viewDistance = hz.viewDistance,
                        accentHex = hz.accentHex,
                        isOceanHotspot = true
                    )
                )
            }
            for (fz in freshwaterHotspotZones) {
                dnBase.add(
                    WorldLandmarkPoint(
                        id = fz.id,
                        nameKo = fz.nameKo,
                        subtitleKo = fz.subtitleKo,
                        x = fz.x,
                        z = fz.z,
                        viewDistance = fz.viewDistance,
                        accentHex = fz.accentHex,
                        isFreshwaterHotspot = true
                    )
                )
            }
            for (wz in wildlifeHotspotZones) {
                dnBase.add(
                    WorldLandmarkPoint(
                        id = wz.id,
                        nameKo = wz.nameKo,
                        subtitleKo = wz.subtitleKo,
                        x = wz.x,
                        z = wz.z,
                        viewDistance = wz.viewDistance,
                        accentHex = wz.accentHex,
                        isWildlifeHotspot = true
                    )
                )
            }
            return@ModeCached dnBase
        }
        if (isFourContinentsMode) {
            val heroReef = coralReefSites.first()
            val fcCity = FourContinentsSpec.continentCities.associateBy { it.id }
            val neCap = fcCity["city_fc_ne_capital"]
            val swCap = fcCity["city_fc_sw_capital"]
            val seCap = fcCity["city_fc_se_capital"]
            val fcBase = mutableListOf(
                WorldLandmarkPoint("four_continents_all", "사대 대륙 전경", "바다로 둘러싸인 4개의 독립 대륙 · 각 대륙 중앙 내해 육지의 1/4 규모 · 고정 구역 온대 그래픽", 0f, 0f, 215000f, 0xFF3E9FD4),
                WorldLandmarkPoint("fc_nw_capital", "아우렐리아 왕립 대항구", "북서 대륙 수도 · 중앙 교차 해역 전망 항구 도시 · 온대 평원", FourContinentsSpec.SPAWN_X, FourContinentsSpec.SPAWN_Z, FourContinentsSpec.SPAWN_DISTANCE, 0xFFE5C17B),
                WorldLandmarkPoint("fc_central_crossroads", "중앙 교차 해역 (심해)", "4개 대륙이 마주하는 푸른 대양 중심 해역 · 해양 집중 구역", whaleSeaSite[0], whaleSeaSite[1], 2200f, 0xFF1F7CB8),
                WorldLandmarkPoint("fc_nw_continent", "아우렐리아 북서 대륙", "북서 대륙 온대 평원 · 침엽 산맥 · 대하천과 호수 · 4대 도시", FourContinentsSpec.NW.cx, FourContinentsSpec.NW.cz, 18500f, 0xFF68B454),
                WorldLandmarkPoint("fc_ne_continent", "발레리아 북동 대륙", "북동 대륙 햇살 평원 · 알프스 능선 · 발레리아 대항구", neCap?.x ?: FourContinentsSpec.NE.cx, neCap?.z ?: FourContinentsSpec.NE.cz, 9200f, 0xFF72B862),
                WorldLandmarkPoint("fc_sw_continent", "아발론 남서 대륙", "남서 대륙 대초원 · 호박 산맥 · 아발론 황금 대항구", swCap?.x ?: FourContinentsSpec.SW.cx, swCap?.z ?: FourContinentsSpec.SW.cz, 9200f, 0xFFD9B262),
                WorldLandmarkPoint("fc_se_continent", "엘도리아 남동 대륙", "남동 대륙 비취 구릉 · 청옥 호수 · 엘도리아 진주 대항구", seCap?.x ?: FourContinentsSpec.SE.cx, seCap?.z ?: FourContinentsSpec.SE.cz, 9200f, 0xFF5FBAD4),
                WorldLandmarkPoint("salt_pan", "아노 염전", "북서 대륙 남안 바닷물 증발지 · 하얀 천일염 산 · 해수 풍차", saltPanSite.centerX, saltPanSite.centerZ, 96f, 0xFFE8EEF2),
                WorldLandmarkPoint("sugarcane_farm", "아노 사탕수수 재배지", "북서 대륙 해안 사탕수수 밭 · 관개 수로 · 2층 제당소", sugarcaneSite.centerX, sugarcaneSite.centerZ, 96f, 0xFF7CC442),
                WorldLandmarkPoint("sand_quarry", "아노 모래 채굴장", "북서 대륙 황금 해안 채사장 · 기중기 · 선적 잔교", sandQuarrySite.centerX, sandQuarrySite.centerZ, 102f, 0xFFE2BE6E),
                WorldLandmarkPoint("coral_reef", heroReef.nameKo, heroReef.subtitleKo, heroReef.x, heroReef.z, 118f, 0xFF2ED4C8, isOceanHotspot = true),
                WorldLandmarkPoint("mudflat_coastal", "사대 대륙 연안 갯벌", "북서 대륙 해안 조간대 갯벌 · 갯골 물웅덩이 · 목조 잔교", coastalMudflatSite.centerX, coastalMudflatSite.centerZ, 118f, 0xFF8C735B)
            )
            fossilSites.firstOrNull()?.let { heroFossil ->
                fcBase.add(WorldLandmarkPoint("fossil_hero", heroFossil.nameKo, heroFossil.subtitleKo, heroFossil.x, heroFossil.z, 114f, 0xFFD4A25A))
            }
            ruinsSites.firstOrNull()?.let { heroRuins ->
                fcBase.add(WorldLandmarkPoint("ruins_hero", heroRuins.nameKo, heroRuins.subtitleKo, heroRuins.x, heroRuins.z, 116f, 0xFFA2B8A8))
            }
            wildlifeHotspotZones.firstOrNull { it.type == WildlifeHotspotType.RABBIT_WARREN }?.let { heroRabbit ->
                fcBase.add(WorldLandmarkPoint("rabbit_region", heroRabbit.nameKo, heroRabbit.subtitleKo, heroRabbit.x, heroRabbit.z, 92f, 0xFFF29EC4))
            }
            for (hz in oceanHotspotZones) {
                fcBase.add(
                    WorldLandmarkPoint(
                        id = if (hz.id == "ocean_zone_whale_hero") "whale_sea" else hz.id,
                        nameKo = hz.nameKo,
                        subtitleKo = hz.subtitleKo,
                        x = hz.x,
                        z = hz.z,
                        viewDistance = hz.viewDistance,
                        accentHex = hz.accentHex,
                        isOceanHotspot = true
                    )
                )
            }
            for (fz in freshwaterHotspotZones) {
                fcBase.add(
                    WorldLandmarkPoint(
                        id = fz.id,
                        nameKo = fz.nameKo,
                        subtitleKo = fz.subtitleKo,
                        x = fz.x,
                        z = fz.z,
                        viewDistance = fz.viewDistance,
                        accentHex = fz.accentHex,
                        isFreshwaterHotspot = true
                    )
                )
            }
            for (wz in wildlifeHotspotZones) {
                fcBase.add(
                    WorldLandmarkPoint(
                        id = wz.id,
                        nameKo = wz.nameKo,
                        subtitleKo = wz.subtitleKo,
                        x = wz.x,
                        z = wz.z,
                        viewDistance = wz.viewDistance,
                        accentHex = wz.accentHex,
                        isWildlifeHotspot = true
                    )
                )
            }
            return@ModeCached fcBase
        }
        if (isCentralSeaMode) {
            val heroReef = coralReefSites.first()
            val csCity = CentralSeaSpec.ringCities.associateBy { it.id }
            val northPort = csCity["city_cs_north_port"]
            val westPlain = csCity["city_cs_west_plain"]
            val eastPlain = csCity["city_cs_east_plain"]
            val nwTown = csCity["city_cs_nw_town"]
            val neTown = csCity["city_cs_ne_town"]
            val swTown = csCity["city_cs_sw_town"]
            val seTown = csCity["city_cs_se_town"]
            val csBase = mutableListOf(
                WorldLandmarkPoint("central_sea_all", "중앙 내해 대륙 전경", "일본 국기 비율 3:2 원형 내해 대륙 · 9개 대륙 합산 10배 규모 온대 육지", 0f, 0f, 156000f, 0xFF3E9FD4),
                WorldLandmarkPoint("cs_south_capital", "남부 왕립 내해항", "중앙 원형 바다 남안 왕립 항구 도시 · 온대 평원 · 해안 대도로", CentralSeaSpec.SPAWN_X, CentralSeaSpec.SPAWN_Z, CentralSeaSpec.SPAWN_DISTANCE, 0xFFE5C17B),
                WorldLandmarkPoint("cs_central_sea", "중앙 원형 내해 (심해)", "대륙 한가운데 펼쳐진 둥근 에메랄드·사파이어 내해 · 해양 집중 구역 분포", whaleSeaSite[0], whaleSeaSite[1], 1800f, 0xFF1F7CB8),
                WorldLandmarkPoint("cs_north_port", "북부 왕관 내해항", "중앙 바다 북안 온대 평원 항구 도시 · 북부 내해 대하천 하구", northPort?.x ?: 0f, northPort?.z ?: -26350f, 620f, 0xFF68B454),
                WorldLandmarkPoint("cs_west_plain", "서부 화강암 대평원", "서부 광활한 온대 평원 · 서부 내해항 · 화강암 산맥", westPlain?.x ?: -44100f, westPlain?.z ?: -4200f, 6400f, 0xFF5FA84E),
                WorldLandmarkPoint("cs_east_plain", "동부 비취 대평원", "동부 광활한 온대 평원 · 동부 내해항 · 비취 호수", eastPlain?.x ?: 44100f, eastPlain?.z ?: 4200f, 6400f, 0xFF64B252),
                WorldLandmarkPoint("cs_nw_highland", "북서 침엽 고원", "북서 산악 구릉 · 원시 침엽수림 · 북서 호반 포구", nwTown?.x ?: -36400f, nwTown?.z ?: -26600f, 5800f, 0xFF4F9A58),
                WorldLandmarkPoint("cs_ne_highland", "북동 햇살 고원", "북동 햇살 고원 · 철광산·석산 · 북동 햇살 포구", neTown?.x ?: 36400f, neTown?.z ?: -26600f, 5800f, 0xFF66B056),
                WorldLandmarkPoint("cs_sw_highland", "남서 호박 구릉", "남서 구릉 평원 · 목초 성읍 · 남서 버들 포구", swTown?.x ?: -36400f, swTown?.z ?: 26600f, 5800f, 0xFF72B454),
                WorldLandmarkPoint("cs_se_highland", "남동 진주 해안 구릉", "남동 곡창 성읍 · 해안 염전·사탕수수 재배지 · 남동 진주 포구", seTown?.x ?: 36400f, seTown?.z ?: 26600f, 5800f, 0xFF68B258),
                WorldLandmarkPoint("salt_pan", "아노 염전", "중앙 내해 남동안 바닷물 증발지 · 하얀 천일염 산 · 해수 풍차", saltPanSite.centerX, saltPanSite.centerZ, 96f, 0xFFE8EEF2),
                WorldLandmarkPoint("sugarcane_farm", "아노 사탕수수 재배지", "중앙 내해 남동안 사탕수수 밭 · 관개 수로 · 2층 제당소", sugarcaneSite.centerX, sugarcaneSite.centerZ, 96f, 0xFF7CC442),
                WorldLandmarkPoint("sand_quarry", "아노 모래 채굴장", "중앙 내해 남동안 황금 해안 채사장 · 기중기 · 선적 잔교", sandQuarrySite.centerX, sandQuarrySite.centerZ, 102f, 0xFFE2BE6E),
                WorldLandmarkPoint("coral_reef", heroReef.nameKo, heroReef.subtitleKo, heroReef.x, heroReef.z, 118f, 0xFF2ED4C8, isOceanHotspot = true),
                WorldLandmarkPoint("mudflat_coastal", "중앙 내해 갯벌 진흙지대", "중앙 원형 바다 남서안 갯벌 · 갯골 물웅덩이 · 목조 잔교", coastalMudflatSite.centerX, coastalMudflatSite.centerZ, 118f, 0xFF8C735B)
            )
            fossilSites.firstOrNull()?.let { heroFossil ->
                csBase.add(WorldLandmarkPoint("fossil_hero", heroFossil.nameKo, heroFossil.subtitleKo, heroFossil.x, heroFossil.z, 114f, 0xFFD4A25A))
            }
            ruinsSites.firstOrNull()?.let { heroRuins ->
                csBase.add(WorldLandmarkPoint("ruins_hero", heroRuins.nameKo, heroRuins.subtitleKo, heroRuins.x, heroRuins.z, 116f, 0xFFA2B8A8))
            }
            wildlifeHotspotZones.firstOrNull { it.type == WildlifeHotspotType.RABBIT_WARREN }?.let { heroRabbit ->
                csBase.add(WorldLandmarkPoint("rabbit_region", heroRabbit.nameKo, heroRabbit.subtitleKo, heroRabbit.x, heroRabbit.z, 92f, 0xFFF29EC4))
            }
            for (hz in oceanHotspotZones) {
                csBase.add(
                    WorldLandmarkPoint(
                        id = if (hz.id == "ocean_zone_whale_hero") "whale_sea" else hz.id,
                        nameKo = hz.nameKo,
                        subtitleKo = hz.subtitleKo,
                        x = hz.x,
                        z = hz.z,
                        viewDistance = hz.viewDistance,
                        accentHex = hz.accentHex,
                        isOceanHotspot = true
                    )
                )
            }
            for (fz in freshwaterHotspotZones) {
                csBase.add(
                    WorldLandmarkPoint(
                        id = fz.id,
                        nameKo = fz.nameKo,
                        subtitleKo = fz.subtitleKo,
                        x = fz.x,
                        z = fz.z,
                        viewDistance = fz.viewDistance,
                        accentHex = fz.accentHex,
                        isFreshwaterHotspot = true
                    )
                )
            }
            for (wz in wildlifeHotspotZones) {
                csBase.add(
                    WorldLandmarkPoint(
                        id = wz.id,
                        nameKo = wz.nameKo,
                        subtitleKo = wz.subtitleKo,
                        x = wz.x,
                        z = wz.z,
                        viewDistance = wz.viewDistance,
                        accentHex = wz.accentHex,
                        isWildlifeHotspot = true
                    )
                )
            }
            return@ModeCached csBase
        }
        val mainGate = citadelWallPlan.allNodes.firstOrNull { it.isGate }
            ?: citadelWallPlan.allNodes.firstOrNull()
        val base = mutableListOf(
            WorldLandmarkPoint("village", "아노 마을", "중앙 왕관 대륙 · 온대 평원", 2.5f, 8.5f, 102f, 0xFFE5C17B),
            WorldLandmarkPoint(
                "citadel_wall",
                "왕립 외성벽",
                "초정밀 화강암 경사 기단·정밀 마름돌 성벽 · 8각 보루탑·첨탑 지붕 · 곡면 아치 성문·철제 쇠창살·화로",
                mainGate?.x ?: 0f,
                mainGate?.z ?: 190f,
                52f,
                0xFFC8BEAC
            ),
            WorldLandmarkPoint("town_hall", "아노 시청", "월드 최대 규모 메인 3층 대시청 · 쌍둥이 구리 돔 날개관 · 초대형 4면 시계 종탑 · 왕립 시민 광장", TOWN_HALL_X, TOWN_HALL_Z + 2f, 56f, 0xFFB85B46),
            WorldLandmarkPoint("cattle_ranch", "아노 소 목장", "얼룩 젖소 · 황소 목초지 · 외양간 · 풍차 급수대", CATTLE_RANCH_X, CATTLE_RANCH_Z, 46f, 0xFF9C7648),
            WorldLandmarkPoint("pig_farm", "아노 돼지 농장", "진흙 목장 · 초정밀 분홍·얼룩 돼지 · 진흙 웅덩이 · 테라코타 돈사", PIG_FARM_X, PIG_FARM_Z, 44f, 0xFFD98B84),
            WorldLandmarkPoint("poultry_farm", "아노 양계장", "방목 닭장 · 수탉·암탉·병아리 무리 · 모이통 · 달걀 선별 오두막", POULTRY_FARM_X, POULTRY_FARM_Z, 40f, 0xFFE6B552),
            WorldLandmarkPoint("rabbit_region", "아노 토끼 지역", "토끼 지역 · 토끼굴 언덕·당근밭·목조 토끼장·샘물 웅덩이·토끼 88마리 깡충 군무", HERO_RABBIT_X, HERO_RABBIT_Z, 84f, 0xFFF29EC4),
            WorldLandmarkPoint("horse_stable", "아노 마구간", "6칸 개방형 목조 마구간 · 건초 도르래 · 편자 대장간 · 마차고 · 급수대 · 방목 말과 망아지", HORSE_STABLE_X, HORSE_STABLE_Z, 45f, 0xFFA66B3C),
            WorldLandmarkPoint("barracks", "아노 보병 병영", "검병 전용 병영 · 2층 병영 본관 · 연병장 · 목인 검술 훈련 · 검 무기고 · 검병대", BARRACKS_X, BARRACKS_Z + 1f, 45f, 0xFFC43B3B),
            WorldLandmarkPoint("archery_barracks", "아노 궁수 훈련소", "궁수 전용 훈련소 · 장궁 사격장 · 8개 과녁 · 화살 비행 사격 훈련 · 궁수대", ARCHERY_BARRACKS_X, ARCHERY_BARRACKS_Z + 1f, 45f, 0xFF2B8A4E),
            WorldLandmarkPoint("spear_barracks", "아노 창병 병영", "창병 전용 병영 · 2층 창병 본관 · 장창 찌르기 훈련장 · 창 무기고 · 창병대", SPEAR_BARRACKS_X, SPEAR_BARRACKS_Z + 1f, 45f, 0xFF2E5DB8),
            WorldLandmarkPoint("cavalry_barracks", "아노 기병 훈련소", "기병 전용 훈련소 · 2층 왕립 마구간 · 타원 마장 질주 · 장애물 도약 · 기마 창병대", CAVALRY_BARRACKS_X, CAVALRY_BARRACKS_Z + 1f, 48f, 0xFF8C243B),
            WorldLandmarkPoint("siege_workshop", "아노 공성제작소", "대형 공성 병기 제작관 · 실시간 발사 투석기 · 공성추 · 공성탑 · 발리스타 · 대장간 · 공병대", SIEGE_WORKSHOP_X, SIEGE_WORKSHOP_Z + 1f, 48f, 0xFFD07A28),
            WorldLandmarkPoint("armor_workshop", "아노 갑옷 제작소", "뉘른베르크 7단 계단식 벽돌 박공 갑옷 길드관 · 16.8m 청동 구리 양파돔 종탑·3D 강철 흉갑 간판 · 서측 수로 4.8m 대형 물레방아·수력 트립해머·벌집형 벽돌 가마·풀무·14.2m 벽돌 굴뚝 · 동북 목조 갤러리·사파이어 벨벳 갑주 전시장(풀플레이트 5기) · 동남 갑옷 시험대·숫돌·기중기·청금 마차 · 구리 돔 우물 · 갑옷 장인 8명", ARMOR_WORKSHOP_X, ARMOR_WORKSHOP_Z + 1f, 46f, 0xFF2B5BA8),
            WorldLandmarkPoint("arrow_workshop", "아노 화살 제작소", "2층 반목조 왕립 궁시 공방 · 개방형 화살 깃·촉 작업대 · 주목나무 활 건조·진열관 · 화살 시험 사격 과녁 · 군수 화살 마차 · 궁시 장인", ARROW_WORKSHOP_X, ARROW_WORKSHOP_Z + 1f, 46f, 0xFF2F7D4A),
            WorldLandmarkPoint("pike_workshop", "아노 장창 제작소", "2층 석조·반목조 왕립 장창 공방 · 창날 화덕·모루·담금질 수조 · 물푸레 창대 선반 작업대 · 28자루 장창·할버드 진열관 · 군수 장창 마차 · 장창 장인", PIKE_WORKSHOP_X, PIKE_WORKSHOP_Z + 1f, 46f, 0xFF2B5698),
            WorldLandmarkPoint("cannon_workshop", "아노 대포 제작소", "초정밀 24각 청동 주조 로툰다·청록 구리 립 돔·도가니 모노레일 · 16.2m 철띠 팔각 굴뚝(실시간 연기) · 톱니바퀴 수직 포신 천공탑·반사로·용해 구덩이(실시간 불꽃·불티) · 철도 턴테이블·포신 대차 · 요새 시사 포대·돌고래 손잡이 청동 대포 3문 · 포병 마차·공성 박격포·주조공 8명", CANNON_WORKSHOP_X, CANNON_WORKSHOP_Z + 1f, 48f, 0xFFB8452C),
            WorldLandmarkPoint("university", "아노 대학교", "U자형 신고전주의 왕립 종합대학교 · 6열 코린트 석주 중앙 강당·청록 구리 돔 · 왕립 대도서관·법학동 회랑 · 중앙 잔디 광장·학자의 분수대 · 야외 원형 철학 강연장 · 도서 마차 · 교수와 대학생", UNIVERSITY_X, UNIVERSITY_Z + 1f, 50f, 0xFF28588E),
            WorldLandmarkPoint("research_institute", "아노 연구소", "12각 빅토리아 왕립 과학연구소 · 회전 황동 천문대 돔·대형 굴절 망원경 · 황금 혼천의·태양계 오러리 광장 · 철골 유리 식물 온실·연금술 증류대 · 전자기 관측 첨탑 · 수력 터빈 수조 · 과학자", RESEARCH_INSTITUTE_X, RESEARCH_INSTITUTE_Z + 1f, 50f, 0xFF228C88),
            WorldLandmarkPoint("sanctuary", "아노 성소", "십자형 백대리석 고딕·비잔틴 대성소 · 12잎 스테인드글라스 장미창 · 8기 플라잉 버트레스 · 청옥 쌍둥이 종탑·청동 대종 · 서쪽 회랑 축복 수조 · 동쪽 8주 성유물전·3종 타종벽 · 사제와 순례자", SANCTUARY_X, SANCTUARY_Z + 1f, 52f, 0xFFD8B04A),
            WorldLandmarkPoint("rally_point", "아노 병력 집결지", "4개 병과 집결 구역 · 사령관 천막 · 중앙 나침반 광장 · 황실 대군기 · 군수 보급 마차 · 집결 개선문", RALLY_POINT_X, RALLY_POINT_Z + 1f, 52f, 0xFFC89B3C),
            WorldLandmarkPoint("marketplace", "아노 대시장", "초정밀 부채꼴 석재 광장 · 바로크 2층 아케이드 본관·4면 시계종탑 · 16각 사자 분수대 · 10개 길드 간판 노점 · 덮개 마차 · 상인·시민 20명", MARKETPLACE_X, MARKETPLACE_Z + 1f, 46f, 0xFFE29638),
            WorldLandmarkPoint("smelter", "아노 제련소", "초정밀 빅토리아 벽돌·리벳 강철 제련관 · 쌍둥이 벽돌 굴뚝 · 대형 용광로·열풍로·풀무 · 쇳물 주조장·도가니 기중기 · 광석 경사 레일·광차 · 모루·주괴 마차 · 제련공 8명", SMELTER_X, SMELTER_Z + 1f, 48f, 0xFFD95B26),
            WorldLandmarkPoint("brick_factory", "아노 벽돌 공장", "빅토리아 호프만 연속 윤요(3연 아치 불꽃 가마) · 15m 테이퍼드 벽돌 굴뚝 · 점토 성형관·반죽기·점토 수비 수조 · 개방형 생벽돌 건조장 2동 · 협궤 가마 레일·벽돌 화차 · 벽돌 마차 · 벽돌공 8명", BRICK_FACTORY_X, BRICK_FACTORY_Z + 1f, 48f, 0xFFC84B31),
            WorldLandmarkPoint("engineer_camp", "아노 공병 훈련소", "8각 총안 석조 요새 본관·청동 구리 측량 돔 · 반원형 강철 아치 배럴볼트 공병 조립고 · 도하 훈련 수로·부교·A형 항타기 · 보방식 토루·개비온·모래주머니·거마 · 공성 사다리·공병 마차 · 왕립 공병 8명", ENGINEER_CAMP_X, ENGINEER_CAMP_Z + 1f, 48f, 0xFF3E6A9C),
            WorldLandmarkPoint("scout_camp", "아노 척후병 훈련소", "통나무 목책·고상식(기둥) 정찰 본부 장가 · 14.5m 개방 격자 6각 목조 봉화 망루(실시간 봉화 불꽃·망원경·수기 신호대) · 3동 원뿔 야전 천막·모닥불 솥 · 전서구 비둘기장 · 수로 균형대·암벽·위장 포복·과녁 사격장 · 척후병 8명", SCOUT_CAMP_X, SCOUT_CAMP_Z + 1f, 48f, 0xFF2E7842),
            WorldLandmarkPoint("tavern", "아노 주점", "벨 에포크 3층 와인빛 벽돌·석회석 아케이드 대주점 · 18.6m 4면 시계·청동 종탑·황금 맥주잔 간판 · 동측 쌍둥이 구리 양조솥 돔·야외 황동 생맥주 바 · 서남 8각 빅토리아 밴드스탠드 정자·줄무늬 파라솔 비어가든 · 8각 석조 통구이 화덕(실시간 불꽃) · 오크통 분수대·살바퀴 마차 · 주점 직원·손님 10명", TAVERN_X, TAVERN_Z + 1f, 44f, 0xFFD98B2B),
            WorldLandmarkPoint("archaeology_academy", "아노 고고학자 양성소", "신고전주의 사암·테라코타 왕립 고고학 본관 · 6열 이오니아 석주 현관·청동 채광 돔 · 동측 목조 화석·유물 복원관 · 서남 야외 발굴 실습장(공룡 갈비뼈·고대 석주·측량 격자·도르래·탐사 천막) · 동남 측량 데오돌라이트·아치 복원 모형·유물 세척 수조·탐사 보급 마차 · 고고학자·훈련생 10명", ARCHAEOLOGY_ACADEMY_X, ARCHAEOLOGY_ACADEMY_Z + 1f, 46f, 0xFFC99B4E),
            WorldLandmarkPoint("orchard", "아노 과수원", "24그루 사과·배·복숭아 과수 숲 · 2층 사과주 양조·선별관 · 수확 사다리·과일 마차 · 양봉장 · 농부", ORCHARD_X, ORCHARD_Z + 1f, 46f, 0xFF66A832),
            WorldLandmarkPoint("sawmill", "아노 제재소", "2층 반목조 제재소 본관·3D 원형 톱날 길드 간판·채광창 모니터 지붕 · 4날 왕복 갱쏘·톱니 기어·모노레일 호이스트 · 실시간 회전 20버킷 물레방아·석조 아치 수로·고각 수로교·수문·폭포·원목 침수 연못 · 목재 기중기·판재 건조장·숫돌·12살 목재 마차 · 참나무·주목 숲 · 제재공 6명", SAWMILL_X, SAWMILL_Z + 1f, 46f, 0xFFA8763E),
            WorldLandmarkPoint("clinic", "아노 의료소", "2층 적십자 중앙 병원관 · 구리 돔 종탑 · 약초 치유 정원·온실 · 구급 마차 · 의사와 간호사", CLINIC_X, CLINIC_Z + 1f, 44f, 0xFFD63B3B),
            WorldLandmarkPoint("small_warehouse", "소형 창고", "단층 반목조 소형 보관고 · 다락 도르래·곡물 자루 · 목재 하역대 · 수레와 오크통", SMALL_WAREHOUSE_X, SMALL_WAREHOUSE_Z + 1f, 34f, 0xFFC28C4E),
            WorldLandmarkPoint("medium_warehouse", "중형 창고", "2층 붉은 벽돌 상업 창고 · 쌍둥이 호이스트·회전 크레인 · 덮개 화물 마차 · 하역장 · 검수원", MEDIUM_WAREHOUSE_X, MEDIUM_WAREHOUSE_Z + 1f, 42f, 0xFFB8633B),
            WorldLandmarkPoint("large_warehouse", "대형 창고", "3층 황실 대물류창고 · 중앙 시계 지휘탑 · 쌍둥이 갠트리 크레인 · 화물 철도·화차 · 물류 작업반", LARGE_WAREHOUSE_X, LARGE_WAREHOUSE_Z + 1f, 54f, 0xFF7D5A44),
            WorldLandmarkPoint("trading_post", "아노 무역소", "강변 대무역회관(콘토르) · 황금 시계종탑 · 항구·조선소 인접 부두 · 천막 경매장 · 무역 범선 · 상단 인부", tradingPostSite.centerX, tradingPostSite.centerZ, 88f, 0xFFC98B2E),
            WorldLandmarkPoint("harbor", "아노 항구", "동부 강변 석조 부두 · 세관·항만청 · 줄무늬 등대 · 3개 목조 잔교 · 회전 크레인 · 정박 범선 2척 · 항만 인부", harborSite.centerX, harborSite.centerZ, 88f, 0xFF2F84C4),
            WorldLandmarkPoint("shipyard", "아노 조선소", "대형 선박 건조관 · 2기 경사 진수대(선대) · 건조 중인 3돛 범선 뼈대·비계 · 대형 갠트리 크레인 · 의장 부두 · 조선공", shipyardSite.centerX, shipyardSite.centerZ, 92f, 0xFF9E5A34),
            WorldLandmarkPoint("pottery", "아노 도예 공방", "2층 도예·유약 공방관 · 물레 작업장 4기 · 쌍둥이 돔 벽돌 가마 · 점토 수비조 · 청자·백자·테라코타 건조대 · 도공", POTTERY_X, POTTERY_Z + 1f, 44f, 0xFFCC6838),
            WorldLandmarkPoint("glassworks", "아노 유리 제작소", "채광창 붉은 벽돌 유리 본관 · 원뿔형 대형 유리 용해 가마 굴뚝 · 규사 모래 저장고 · 유리 블로잉 작업대·냉각 수조 · 판유리·스테인드글라스 진열관 · 유리 장인", GLASSWORKS_X, GLASSWORKS_Z + 1f, 46f, 0xFF56C2DC),
            WorldLandmarkPoint("carriage_workshop", "아노 마차 제작소", "2층 반목조 마차 조립 본관 · 바퀴 인양 크레인 · 수레바퀴·철테 대장간·냉각 수조 · 완성 왕실 금장 마차·조립 차대·포장 마차·2륜 전령 마차 · 마차 장인", CARRIAGE_WORKSHOP_X, CARRIAGE_WORKSHOP_Z + 1f, 46f, 0xFFB8793A),
            WorldLandmarkPoint("mushroom_farm", "아노 버섯 재배장", "반목조 균사 접종·건조 본관·구리 첨탑 환기구 · 분무 관수 버섯 재배사 2동 · 덩굴 파고라 참나무 표고 원목장 · 석조 침수 수조·펌프 · 건조 가랜드·황동 저울·수확 수레", MUSHROOM_FARM_X, MUSHROOM_FARM_Z + 1f, 44f, 0xFF8E6A42),
            WorldLandmarkPoint("silkworm_farm", "아노 누에 농가", "2층 통풍 잠실 본관 · 뽕나무 과수원 14그루 · 대나무 누에 채반 · 고치 삶기·제사 가마솥 · 실뽑기 물레 · 누에 농부", SILKWORM_FARM_X, SILKWORM_FARM_Z + 1f, 45f, 0xFF7CB84E),
            WorldLandmarkPoint("weaving_mill", "아노 직조 공장", "톱니 채광창 붉은 벽돌 방직공장 · 대형 굴뚝·증기 플라이휠 · 동력 베틀 3기 · 4색 천연 염색 수조 · 오색 비단 건조대 · 직공", WEAVING_MILL_X, WEAVING_MILL_Z + 1f, 46f, 0xFF3A6FA8),
            WorldLandmarkPoint("garment_workshop", "아노 의류 제작소", "프랑스식 망사르 지붕 양장 본관 · 고급 비단 재단실 · 6기 마네킹 의상 쇼룸 · 의복 행거 · 중앙 정원 분수 · 재단사와 재봉사", GARMENT_WORKSHOP_X, GARMENT_WORKSHOP_Z + 1f, 44f, 0xFFB83E5E),
            WorldLandmarkPoint("vineyard", "아노 포도 재배지", "8열 햇볕 포도 덩굴 시렁 · 주렁주렁 익은 보랏빛 포도송이 · 2층 포도원 관리관·파고라 · 포도 수확 마차 · 포도원 농부", VINEYARD_X, VINEYARD_Z + 1f, 46f, 0xFF7B3B8C),
            WorldLandmarkPoint("winery", "아노 양조장", "보르도 2층 석조·반목조 샤토 양조 본관 · 청동 종탑·쌍둥이 구리 증류기 · 대형 나사 포도 압착기 · 오크 발효조 3기 · 16기 오크통 숙성고 · 포도 덩굴 병입 파고라 · 4륜 와인 마차 · 양조사", WINERY_X, WINERY_Z + 1f, 46f, 0xFF8C243E),
            WorldLandmarkPoint("salt_pan", "아노 염전", "해안가 바닷물 증발지·결정지 9면 · 하얀 천일염 소금 산 · 해수 양수 풍차 · 소금 창고·잔교 · 염전 인부", saltPanSite.centerX, saltPanSite.centerZ, 68f, 0xFF88D4E8),
            WorldLandmarkPoint("sugarcane_farm", "아노 사탕수수 재배지", "해안가 햇볕 사탕수수 밭 · 관개 수로 · 2층 제당소·압착 물레방아 · 당밀 가마솥 · 사탕수수 농부", sugarcaneSite.centerX, sugarcaneSite.centerZ, 68f, 0xFF56B846),
            WorldLandmarkPoint("sand_quarry", "아노 모래 채굴장", "메인 대륙 황금 해안 모래 채굴장 · 계단식 채사장 · 목조 모래 선별·채사탑 · 쌍둥이 기중기 · 모래 광차 레일 · 모래 세척조 · 선적 잔교·바지선", sandQuarrySite.centerX, sandQuarrySite.centerZ, 72f, 0xFFE6C273),
            WorldLandmarkPoint("coral_reef", "아노 산호초 지대", "투명한 옥빛 바다 속 사슴뿔·테이블·뇌산호·부채산호 군락 · 대왕조개 · 흰동가리·블루탱·나비고기·가오리 대군무", coralReefSites[0].x, coralReefSites[0].z, 138f, 0xFFFF6E7F, isOceanHotspot = true),
            WorldLandmarkPoint("whale_sea", oceanHotspotZones.first().nameKo, oceanHotspotZones.first().subtitleKo, whaleSeaSite[0], whaleSeaSite[1], oceanHotspotZones.first().viewDistance, oceanHotspotZones.first().accentHex, isOceanHotspot = true),
            WorldLandmarkPoint("flower_meadow", "아노 꽃지대", "장미·튤립·해바라기·수국·백합·라벤더·양귀비·수선화 12종 초정밀 꽃밭 · 양봉 벌통 · 꿀벌과 나비 군무", HERO_FLOWER_X, HERO_FLOWER_Z, 56f, 0xFFE8568C),
            WorldLandmarkPoint("flower_south_grand", "아노 대꽃밭", "광활한 왕립 식물원 꽃 평원 · 12종 초정밀 다층 꽃 군락 · 정원 아치 · 양봉 벌통 · 꿀벌 대군무", GRAND_FLOWER_X, GRAND_FLOWER_Z, 78f, 0xFFFF6BA8),
            WorldLandmarkPoint("mudflat_hero", "아노 진흙지대", "촉촉한 충적 진흙 늪지 · 반짝이는 빗물 진흙 웅덩이 · 나무 판자길 · 부들·갈대 군락 · 버드나무", HERO_MUDFLAT_X, HERO_MUDFLAT_Z, 94f, 0xFF7B5A3C),
            WorldLandmarkPoint("mudflat_coastal", "해안 갯벌 진흙지대", "바닷가 조간대 진흙 갯벌 · 반짝이는 갯골 물웅덩이 · 조개껍데기와 목조 갯벌 잔교 · 염생 갈대숲", coastalMudflatSite.centerX, coastalMudflatSite.centerZ, 118f, 0xFF6B6254),
            WorldLandmarkPoint("fossil_hero", fossilSites.first().nameKo, fossilSites.first().subtitleKo, fossilSites.first().x, fossilSites.first().z, 108f, 0xFFD4A25A),
            WorldLandmarkPoint("ruins_hero", ruinsSites.first().nameKo, ruinsSites.first().subtitleKo, ruinsSites.first().x, ruinsSites.first().z, 110f, 0xFFA2B8A8),
            WorldLandmarkPoint("forest", "깊은 숲", "참나무·전나무 원시림 · 나무꾼 오두막", FOREST_X, FOREST_Z, 128f, 0xFF4B8E4B),
            WorldLandmarkPoint("iron_mine", "철광산", "적철광 갱도 · 광차 레일 · 제련소", IRON_MINE_X, IRON_MINE_Z, 126f, 0xFFB85D3B),
            WorldLandmarkPoint("meadow", "야생화 초원", "바람에 흔들리는 들꽃 언덕 · 목장 울타리", MEADOW_X, MEADOW_Z, 124f, 0xFF8CC850),
            WorldLandmarkPoint("lake", "에메랄드 호수", "잔잔한 수정 호수 · 나무 부두 · 나룻배", LAKE_X - 18f, LAKE_Z + 12f, 138f, 0xFF2FB8B2),
            WorldLandmarkPoint("stone_quarry", "화강암 석산", "계단식 화강암 절벽 · 채석장 기중기", QUARRY_X - 12f, QUARRY_Z + 8f, 140f, 0xFFB2B8BE),
        )
        if (isRealEarthMode) {
            base.addAll(
                listOf(
                    WorldLandmarkPoint("earth_all", "실제 지구 전경 (1/1,000)", "실제 지구본 대륙 형태 · 실제 육지 면적 1/1,000 (~148,940 km²) · 고정 구역 동일 그래픽", 0f, 0f, 680000f, 0xFF4CA8D8),
                    WorldLandmarkPoint("earth_korea", "아시아 · 한반도", "한반도·백두대간·한강·서해 갯벌·한양 왕립 도시", RealEarthSpec.lonToX(127.5f), RealEarthSpec.latToZ(36.8f), 18000f, 0xFFE5C17B),
                    WorldLandmarkPoint("earth_japan", "아시아 · 일본 열도", "혼슈·홋카이도·규슈 열도 · 일본 알프스 · 도쿄", RealEarthSpec.lonToX(138.2f), RealEarthSpec.latToZ(36.5f), 22000f, 0xFFE8A4B4),
                    WorldLandmarkPoint("earth_europe", "유럽 대륙", "알프스·이탈리아·이베리아·스칸디나비아·영국·다뉴브강", RealEarthSpec.lonToX(10f), RealEarthSpec.latToZ(49f), 52000f, 0xFF83C763),
                    WorldLandmarkPoint("earth_asia", "유라시아 · 동아시아", "히말라야·양쯔강·바이칼 호수·인도·동남아 열도", RealEarthSpec.lonToX(98f), RealEarthSpec.latToZ(35f), 96000f, 0xFF68BE78),
                    WorldLandmarkPoint("earth_north_america", "북아메리카 대륙", "로키 산맥·오대호·미시시피강·알래스카·플로리다", RealEarthSpec.lonToX(-98f), RealEarthSpec.latToZ(42f), 96000f, 0xFF7CB85C),
                    WorldLandmarkPoint("earth_south_america", "남아메리카 대륙", "안데스 산맥·아마존강·브라질 고원·파타고니아", RealEarthSpec.lonToX(-60f), RealEarthSpec.latToZ(-15f), 86000f, 0xFF56B87A),
                    WorldLandmarkPoint("earth_africa", "아프리카 대륙", "나일강·빅토리아 호수·동아프리카 고원·마다가스카르", RealEarthSpec.lonToX(20f), RealEarthSpec.latToZ(2f), 88000f, 0xFF9AC85A),
                    WorldLandmarkPoint("earth_oceania", "오세아니아 · 호주", "호주 대륙·그레이트 배리어 리프·뉴질랜드", RealEarthSpec.lonToX(136f), RealEarthSpec.latToZ(-26f), 64000f, 0xFF5FBAD4),
                    WorldLandmarkPoint("earth_greenland", "그린란드 빙하", "북대서양 백설 빙하 대섬 · 아이슬란드 인접", RealEarthSpec.lonToX(-42f), RealEarthSpec.latToZ(72f), 54000f, 0xFFA6D8F0),
                    WorldLandmarkPoint("earth_antarctica", "남극 대륙", "남극 반도·남극 횡단 산맥·백설 대륙", RealEarthSpec.lonToX(15f), RealEarthSpec.latToZ(-76f), 92000f, 0xFFCDE6F6)
                )
            )
        } else if (isSupercontinentMode) {
            val sf = SupercontinentSpec.FEATURE_SCALE
            base.addAll(
                listOf(
                    WorldLandmarkPoint("supercontinent_all", "10배 광활 초대륙 전경", "기존 초대륙 10배 확장 단일 온대 대륙 · 16대 강 · 20대 호수 · 강변 모래지형 40", 0f, 0f, 185000f, 0xFF7EC864),
                    WorldLandmarkPoint("sc_north_plateau", "북부 왕관 고원", "북부 대하천·왕관 산맥·호수·숲과 광산 영지", -400f * sf, -9400f * sf, 18000f, 0xFF7CB85C),
                    WorldLandmarkPoint("sc_south_basin", "남부 풍요 분지", "남부 대하천·풍요 대평원·왕실 대호수·꽃지대", 400f * sf, 9400f * sf, 18000f, 0xFF78B458),
                    WorldLandmarkPoint("sc_west_highlands", "서부 화강암 고원", "서부 대하천·화강암 산맥·서끝 곶 반도", -12200f * sf, -600f * sf, 18000f, 0xFF82BE62),
                    WorldLandmarkPoint("sc_east_plains", "동부 비취 평원", "동부 비취 대하천·에메랄드 산맥·동끝 항만 반도", 12400f * sf, -200f * sf, 18000f, 0xFF68BE78),
                    WorldLandmarkPoint("sc_nw_peninsula", "북서 반도", "북서 반도 대하천·침엽수 호수·원시 삼림", -10600f * sf, -7900f * sf, 17500f, 0xFF5FA868),
                    WorldLandmarkPoint("sc_ne_peninsula", "북동 태양 반도", "북동 태양 대하천·햇살 호수·구릉 초원", 10900f * sf, -8100f * sf, 17500f, 0xFF9AC85A),
                    WorldLandmarkPoint("sc_sw_cape", "남서 호박 곶", "남서 호박 대하천·호박 호수·광활한 숲과 석산", -10400f * sf, 8100f * sf, 17500f, 0xFFA2C45E),
                    WorldLandmarkPoint("sc_se_peninsula", "남동 비취 반도", "남동 비취 대하천·청옥 대호수·해안 염전과 산호초", 10600f * sf, 7900f * sf, 17500f, 0xFF58BC8E),
                    WorldLandmarkPoint("river_north_sea", "북부 대하천", "중앙 산맥 발원 · 초대륙 북해까지 이어지는 대하천", -480f, -2520f, 520f, 0xFF3E9FD4),
                    WorldLandmarkPoint("river_east_sea", "동부 대하천", "중앙 산맥 발원 · 초대륙 동해까지 이어지는 대하천", 3180f, 180f, 520f, 0xFF3C9CD2),
                    WorldLandmarkPoint("river_south_sea", "남부 대하천", "중앙 산맥 발원 · 초대륙 남해까지 이어지는 대하천", -580f, 2050f, 520f, 0xFF389BD0),
                    WorldLandmarkPoint("river_west_sea", "서부 대하천", "중앙 산맥 발원 · 초대륙 서해까지 이어지는 대하천", -3120f, -420f, 520f, 0xFF3A9AD0),
                    WorldLandmarkPoint("lake_nw_silver", "북서 은빛 호수", "북서 고원 수정 호수 · 나무 낚시 부두 · 나룻배", -2520f, -2420f, 440f, 0xFF2FB8B2),
                    WorldLandmarkPoint("lake_ne_crystal", "북동 수정 호수", "북동 계곡 맑은 호수 · 나무 부두 · 보트하우스", 2820f, -2680f, 430f, 0xFF2CB4B0),
                    WorldLandmarkPoint("lake_east_jade", "동부 비취 호수", "동부 평원 에메랄드 호수 · 선착장 · 갈대숲", 2120f, 540f, 410f, 0xFF32BEB4),
                    WorldLandmarkPoint("lake_se_sapphire", "남동 청옥 호수", "남동 구릉 청옥 호수 · 보트하우스 · 나룻배", 2480f, 2760f, 440f, 0xFF2AAEB2),
                    WorldLandmarkPoint("lake_sw_mist", "남서 안개 호수", "남서 평원 잔잔한 호수 · 나무 부두 · 나룻배", -3340f, 1920f, 440f, 0xFF2EB6B0),
                    WorldLandmarkPoint("lake_west_moon", "서부 달빛 호수", "서부 구릉 초승달 호수 · 선착장 · 나룻배", -2550f, 420f, 400f, 0xFF30B8B4)
                )
            )
        } else {
            base.addAll(
                listOf(
                    WorldLandmarkPoint("aurelia", "아우렐리아 대륙", "메인 대륙 · 4대 강 · 6대 호수 · 석산·철광·숲 75", 0f, 0f, 8800f, 0xFF88B866),
                    WorldLandmarkPoint("world_all", "전체 9대륙 · 무인도", "무작위 좌표 배치 9대륙 · 다양한 형태와 생태의 20개 무인도", 0f, 0f, 60000f, 0xFF7CB8D9),
                    WorldLandmarkPoint("valeria", "발레리아 대륙", "나비형 쌍날개·중앙 지협 대륙 · 온대 초원 · 2대 강·호수", 0f + VALERIA_DX, -12800f + VALERIA_DZ, 9200f, 0xFF7CB85C),
                    WorldLandmarkPoint("sylvania", "실바니아 대륙", "비대칭 삼지창 불가사리 대륙 · 온대 구릉 · 2대 강·호수", 0f + SYLVANIA_DX, 12800f + SYLVANIA_DZ, 9200f, 0xFF78B458),
                    WorldLandmarkPoint("avalon", "아발론 대륙", "장화 반도 & 독립 서부섬 대륙 · 에메랄드 해협 · 2대 강·호수", -21000f + AVALON_DX, 0f + AVALON_DZ, 9200f, 0xFF82BE62),
                    WorldLandmarkPoint("eldoria", "엘도리아 대륙", "360° 환초 내해 & 중앙 왕립섬 대륙 · 2대 강·호수", 21000f + ELDORIA_DX, 0f + ELDORIA_DZ, 9200f, 0xFF80BA5E),
                    WorldLandmarkPoint("nordheim", "노르드하임 대륙", "대각선 피오르드 척추 & 2개 북극 외섬 대륙 · 빙하 강 · 타이가 숲", -14800f + NORDHEIM_DX, -11400f + NORDHEIM_DZ, 9200f, 0xFFB8DCE8),
                    WorldLandmarkPoint("solaris", "솔라리스 대륙", "쌍괴 지협 평원 대륙 · 붉은 대지 · 강과 호수", 14800f + SOLARIS_DX, -11400f + SOLARIS_DZ, 9200f, 0xFFD98B5A),
                    WorldLandmarkPoint("saharania", "사하라니아 대륙", "쐐기 사막 대륙 & 분리된 남동 섬 · 대사구 · 오아시스 강", -14800f + SAHARANIA_DX, 11400f + SAHARANIA_DZ, 9200f, 0xFFE5C06E),
                    WorldLandmarkPoint("verdantia", "아마존 대우림 대륙", "초정밀 아마존 열대우림 · 거대 카폭나무 · 바르제아 맹그로브 · 빅토리아 수련 · 아마존 대하", 14800f + VERDANTIA_DX, 11400f + VERDANTIA_DZ, 9200f, 0xFF22A055),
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
                    WorldLandmarkPoint("ignis", "이그니스 화산섬", "칼데라 활화산 · 용암 협곡 · 현무암 절벽", IGNIS_X, IGNIS_Z, 2000f, 0xFFEF6C3B),
                    WorldLandmarkPoint("pelagia", "펠라기아 산호군도", "5연 산호 목걸이 환초 · 에메랄드 라군 · 백사장", PELAGIA_X, PELAGIA_Z, 2400f, 0xFF39C4BD),
                    WorldLandmarkPoint("isle_crimson_caldera", nineContinentUninhabitedIslands[0].nameKo, nineContinentUninhabitedIslands[0].subtitleKo, nineContinentUninhabitedIslands[0].cx, nineContinentUninhabitedIslands[0].cz, 2200f, nineContinentUninhabitedIslands[0].accentHex),
                    WorldLandmarkPoint("isle_turquoise_atoll", nineContinentUninhabitedIslands[1].nameKo, nineContinentUninhabitedIslands[1].subtitleKo, nineContinentUninhabitedIslands[1].cx, nineContinentUninhabitedIslands[1].cz, 2300f, nineContinentUninhabitedIslands[1].accentHex),
                    WorldLandmarkPoint("isle_crimson_butte", nineContinentUninhabitedIslands[5].nameKo, nineContinentUninhabitedIslands[5].subtitleKo, nineContinentUninhabitedIslands[5].cx, nineContinentUninhabitedIslands[5].cz, 2100f, nineContinentUninhabitedIslands[5].accentHex),
                    WorldLandmarkPoint("isle_mist_wildflower", nineContinentUninhabitedIslands[6].nameKo, nineContinentUninhabitedIslands[6].subtitleKo, nineContinentUninhabitedIslands[6].cx, nineContinentUninhabitedIslands[6].cz, 2100f, nineContinentUninhabitedIslands[6].accentHex),
                    WorldLandmarkPoint("isle_frost_fang", nineContinentUninhabitedIslands[8].nameKo, nineContinentUninhabitedIslands[8].subtitleKo, nineContinentUninhabitedIslands[8].cx, nineContinentUninhabitedIslands[8].cz, 2400f, nineContinentUninhabitedIslands[8].accentHex),
                    WorldLandmarkPoint("polar_north", "북극 빙산군도", "6개 유빙 섬이 흩어진 북극 해빙 군도 · 표류 빙산", 400f + POLAR_NORTH_DX, -21300f + POLAR_NORTH_DZ, 4200f, 0xFFD6F1FA),
                    WorldLandmarkPoint("polar_south", "남극 빙하대륙", "거대 연속 남극 대빙벽 · 3대 빙하 설봉 반도 · 만년빙", -400f + POLAR_SOUTH_DX, 21500f + POLAR_SOUTH_DZ, 4800f, 0xFFC5E5F5)
                )
            )
        }
        // Append all additional Ocean Concentration Zones (Shark, Orca, Manta Ray, Golden Tuna, Bluefin Tuna, Tropical Swarm, outer Whale Zones)
        for (hz in oceanHotspotZones) {
            if (hz.id == "ocean_zone_whale_hero") continue // already registered as "whale_sea"
            base.add(
                WorldLandmarkPoint(
                    id = hz.id,
                    nameKo = hz.nameKo,
                    subtitleKo = hz.subtitleKo,
                    x = hz.x,
                    z = hz.z,
                    viewDistance = hz.viewDistance,
                    accentHex = hz.accentHex,
                    isOceanHotspot = true
                )
            )
        }
        // Append all Freshwater Concentration Zones (Koi Sanctuary, Salmon Run, Sturgeon Deep, Trout Rapids, Mandarin Perch Haven)
        for (fz in freshwaterHotspotZones) {
            base.add(
                WorldLandmarkPoint(
                    id = fz.id,
                    nameKo = fz.nameKo,
                    subtitleKo = fz.subtitleKo,
                    x = fz.x,
                    z = fz.z,
                    viewDistance = fz.viewDistance,
                    accentHex = fz.accentHex,
                    isFreshwaterHotspot = true
                )
            )
        }
        // Append all Terrestrial Wildlife Concentration Zones (Bear Territories & Rabbit Warrens)
        for (wz in wildlifeHotspotZones) {
            base.add(
                WorldLandmarkPoint(
                    id = wz.id,
                    nameKo = wz.nameKo,
                    subtitleKo = wz.subtitleKo,
                    x = wz.x,
                    z = wz.z,
                    viewDistance = wz.viewDistance,
                    accentHex = wz.accentHex,
                    isWildlifeHotspot = true
                )
            )
        }
        base
    }
    val landmarks: List<WorldLandmarkPoint> get() = landmarksCache.get()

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

    // =========================================================================
    // 20 DIVERSE UNINHABITED ISLANDS ("무인도") — 10 DISTINCT SHAPES x 10 BIOMES
    // Scattered organically across open ocean channels, straits & deep seas!
    // ZERO settlements, ZERO buildings — pure wild uncharted natural islands!
    // =========================================================================
    enum class UninhabitedIslandBiome(val labelKo: String) {
        VOLCANIC_CALDERA("화산 칼데라 무인도"),
        CORAL_ATOLL("산호 환초 무인도"),
        TROPICAL_JUNGLE("열대 밀림 무인도"),
        GOLDEN_DUNE("황금 사구 무인도"),
        RED_MESA("붉은 협곡 메사 무인도"),
        ARCTIC_GLACIER("빙하 설산 무인도"),
        EMERALD_FJORD_CLIFF("절벽 침엽수 무인도"),
        WILDFLOWER_SANCTUARY("야생화 초원 무인도"),
        MANGROVE_LAGOON("맹그로브 석호 무인도"),
        BASALT_SEA_STACKS("현무암 기암괴석 무인도")
    }

    enum class UninhabitedIslandShape {
        HORSESHOE_CALDERA,   // C-shaped volcanic ring enclosing a central bay / crater
        CRESCENT_ATOLL,      // Slender sweeping coral crescent + 2 satellite cays around a turquoise lagoon
        TWIN_SPIRES,         // Two dramatic steep peaks split by a crisp ocean channel
        FORKED_COVE,         // Y-shaped forked jungle/mangrove bay sheltering an inner cove
        KNIFE_SANDBAR,       // Long graceful S-curved sandbank / spit tapering at both ends
        STEPPED_MESA_BUTTE,  // Angular flat-topped mesa fortress island + companion rock pillar
        THREE_ISLET_CLUSTER, // Asymmetric triad of rocky / conifer skerries with channels between
        HOOKED_PENINSULA,    // J-hook curved sanctuary enclosing a calm bay
        JAGGED_ARCHIPELAGO,  // Diagonal 4-islet chain of jagged volcanic / glacial spires
        DOME_PEAK_ISLE       // Dramatic central mountain peak with 3 asymmetric coastal spurs
    }

    data class UninhabitedIslandSpec(
        val id: String,
        val nameKo: String,
        val subtitleKo: String,
        val cx: Float,
        val cz: Float,
        val radius: Float,
        val rot: Float,
        val biome: UninhabitedIslandBiome,
        val shape: UninhabitedIslandShape,
        val accentHex: Long,
        val hasActiveLava: Boolean = false
    ) {
        val cosR: Float = cos(rot)
        val sinR: Float = sin(rot)
        val boundR: Float = radius * 1.48f
    }

    private val nineContinentUninhabitedIslands: List<UninhabitedIslandSpec> = listOf(
        UninhabitedIslandSpec("isle_crimson_caldera", "붉은 칼데라 무인도", "말굽형 활화산 칼데라 · 이글거리는 용암 호수 · 원시 현무암 무인도", worldLayout.islandCx[0], worldLayout.islandCz[0], UNINHABITED_ISLAND_RADII[0], worldLayout.islandRot[0], UninhabitedIslandBiome.VOLCANIC_CALDERA, UninhabitedIslandShape.HORSESHOE_CALDERA, 0xFFE55B34, hasActiveLava = true),
        UninhabitedIslandSpec("isle_turquoise_atoll", "옥빛 초승달 산호 무인도", "초승달 산호 환초 · 투명 에메랄드 라군 · 순백 야자 해변 무인도", worldLayout.islandCx[1], worldLayout.islandCz[1], UNINHABITED_ISLAND_RADII[1], worldLayout.islandRot[1], UninhabitedIslandBiome.CORAL_ATOLL, UninhabitedIslandShape.CRESCENT_ATOLL, 0xFF32D4C8),
        UninhabitedIslandSpec("isle_emerald_fork", "비취 만 열대 무인도", "두 갈래 천연 만 · 울창한 원시 열대 밀림 · 옥빛 산호 해안 무인도", worldLayout.islandCx[2], worldLayout.islandCz[2], UNINHABITED_ISLAND_RADII[2], worldLayout.islandRot[2], UninhabitedIslandBiome.TROPICAL_JUNGLE, UninhabitedIslandShape.FORKED_COVE, 0xFF28A85A),
        UninhabitedIslandSpec("isle_obsidian_spires", "흑요석 쌍둥이 바위섬", "해협을 마주한 거대 쌍둥이 현무암 봉우리 · 기암 절벽 무인도", worldLayout.islandCx[3], worldLayout.islandCz[3], UNINHABITED_ISLAND_RADII[3], worldLayout.islandRot[3], UninhabitedIslandBiome.BASALT_SEA_STACKS, UninhabitedIslandShape.TWIN_SPIRES, 0xFF5A646E),
        UninhabitedIslandSpec("isle_golden_cay", "황금 모래톱 무인도", "유려한 S자 곡선 황금 사구 · 바람결 모래 언덕 무인도", worldLayout.islandCx[4], worldLayout.islandCz[4], UNINHABITED_ISLAND_RADII[4], worldLayout.islandRot[4], UninhabitedIslandBiome.GOLDEN_DUNE, UninhabitedIslandShape.KNIFE_SANDBAR, 0xFFE8C46A),
        UninhabitedIslandSpec("isle_crimson_butte", "적암 메사 요새 무인도", "계단식 붉은 사암 메사 절벽 · 각진 협곡 고원 무인도", worldLayout.islandCx[5], worldLayout.islandCz[5], UNINHABITED_ISLAND_RADII[5], worldLayout.islandRot[5], UninhabitedIslandBiome.RED_MESA, UninhabitedIslandShape.STEPPED_MESA_BUTTE, 0xFFD46F48),
        UninhabitedIslandSpec("isle_mist_wildflower", "안개 야생화 무인도", "갈고리 반도 천연 들꽃 초원 · 안개 낀 순수 자연 무인도", worldLayout.islandCx[6], worldLayout.islandCz[6], UNINHABITED_ISLAND_RADII[6], worldLayout.islandRot[6], UninhabitedIslandBiome.WILDFLOWER_SANCTUARY, UninhabitedIslandShape.HOOKED_PENINSULA, 0xFF9AD458),
        UninhabitedIslandSpec("isle_pine_skerries", "침엽수 삼형제 바위섬", "세 개의 험준한 해안 암초 섬 · 전나무 원시림 절벽 무인도", worldLayout.islandCx[7], worldLayout.islandCz[7], UNINHABITED_ISLAND_RADII[7], worldLayout.islandRot[7], UninhabitedIslandBiome.EMERALD_FJORD_CLIFF, UninhabitedIslandShape.THREE_ISLET_CLUSTER, 0xFF3E7E5B),
        UninhabitedIslandSpec("isle_frost_fang", "서리 송곳니 빙하 무인도", "대각선 4연 톱니 빙하 군도 · 만년설과 푸른 빙벽 무인도", worldLayout.islandCx[8], worldLayout.islandCz[8], UNINHABITED_ISLAND_RADII[8], worldLayout.islandRot[8], UninhabitedIslandBiome.ARCTIC_GLACIER, UninhabitedIslandShape.JAGGED_ARCHIPELAGO, 0xFFC8EBF8),
        UninhabitedIslandSpec("isle_mangrove_delta", "맹그로브 석호 무인도", "갈라진 갯벌 석호 · 울창한 맹그로브 원시 습지 무인도", worldLayout.islandCx[9], worldLayout.islandCz[9], UNINHABITED_ISLAND_RADII[9], worldLayout.islandRot[9], UninhabitedIslandBiome.MANGROVE_LAGOON, UninhabitedIslandShape.FORKED_COVE, 0xFF448A5C),
        UninhabitedIslandSpec("isle_sunfire_cone", "태양불 화산 무인도", "3갈래 용암 능선을 품은 원뿔 활화산 · 용암 분화구 무인도", worldLayout.islandCx[10], worldLayout.islandCz[10], UNINHABITED_ISLAND_RADII[10], worldLayout.islandRot[10], UninhabitedIslandBiome.VOLCANIC_CALDERA, UninhabitedIslandShape.DOME_PEAK_ISLE, 0xFFEC6A32, hasActiveLava = true),
        UninhabitedIslandSpec("isle_pearl_necklace", "진주 환초 무인도", "옥빛 라군을 감싼 대형 산호 환초와 두 개의 백사장 소도", worldLayout.islandCx[11], worldLayout.islandCz[11], UNINHABITED_ISLAND_RADII[11], worldLayout.islandRot[11], UninhabitedIslandBiome.CORAL_ATOLL, UninhabitedIslandShape.CRESCENT_ATOLL, 0xFF42DFD2),
        UninhabitedIslandSpec("isle_sunken_basalt", "절벽 기암 무인도", "파도 치는 3연 현무암 주상절리 군도 · 이끼 바위 무인도", worldLayout.islandCx[12], worldLayout.islandCz[12], UNINHABITED_ISLAND_RADII[12], worldLayout.islandRot[12], UninhabitedIslandBiome.BASALT_SEA_STACKS, UninhabitedIslandShape.THREE_ISLET_CLUSTER, 0xFF56606A),
        UninhabitedIslandSpec("isle_drift_glacier", "표류 빙산 무인도", "한류 위 쌍둥이 빙하 첨봉 · 순백 설산 무인도", worldLayout.islandCx[13], worldLayout.islandCz[13], UNINHABITED_ISLAND_RADII[13], worldLayout.islandRot[13], UninhabitedIslandBiome.ARCTIC_GLACIER, UninhabitedIslandShape.TWIN_SPIRES, 0xFFD4F2FC),
        UninhabitedIslandSpec("isle_dune_crescent", "사막 초승달 무인도", "거대한 황금 모래 갈고리 반도 · 사막 사구 무인도", worldLayout.islandCx[14], worldLayout.islandCz[14], UNINHABITED_ISLAND_RADII[14], worldLayout.islandRot[14], UninhabitedIslandBiome.GOLDEN_DUNE, UninhabitedIslandShape.HOOKED_PENINSULA, 0xFFE2B962),
        UninhabitedIslandSpec("isle_red_spire", "붉은 협곡 바위섬", "좁은 해협을 사이에 둔 쌍둥이 붉은 사암 메사 무인도", worldLayout.islandCx[15], worldLayout.islandCz[15], UNINHABITED_ISLAND_RADII[15], worldLayout.islandRot[15], UninhabitedIslandBiome.RED_MESA, UninhabitedIslandShape.TWIN_SPIRES, 0xFFCF6642),
        UninhabitedIslandSpec("isle_wild_orchid", "야생 난초 정글 무인도", "말굽형 칼데라 석호를 품은 원시 열대우림 무인도", worldLayout.islandCx[16], worldLayout.islandCz[16], UNINHABITED_ISLAND_RADII[16], worldLayout.islandRot[16], UninhabitedIslandBiome.TROPICAL_JUNGLE, UninhabitedIslandShape.HORSESHOE_CALDERA, 0xFF34B062),
        UninhabitedIslandSpec("isle_northern_fjord", "절벽 침엽수 무인도", "세 갈래 암벽 능선이 뻗은 원시 침엽수 설봉 무인도", worldLayout.islandCx[17], worldLayout.islandCz[17], UNINHABITED_ISLAND_RADII[17], worldLayout.islandRot[17], UninhabitedIslandBiome.EMERALD_FJORD_CLIFF, UninhabitedIslandShape.DOME_PEAK_ISLE, 0xFF3C785E),
        UninhabitedIslandSpec("isle_amber_sandbar", "호박빛 모래섬 무인도", "외해의 길고 좁은 황금빛 곡선 모래톱 무인도", worldLayout.islandCx[18], worldLayout.islandCz[18], UNINHABITED_ISLAND_RADII[18], worldLayout.islandRot[18], UninhabitedIslandBiome.GOLDEN_DUNE, UninhabitedIslandShape.KNIFE_SANDBAR, 0xFFE6BE68),
        UninhabitedIslandSpec("isle_boreal_crown", "오로라 빙하 군도 무인도", "해협에 줄지어 떠 있는 4연 빙하 설산 무인도", worldLayout.islandCx[19], worldLayout.islandCz[19], UNINHABITED_ISLAND_RADII[19], worldLayout.islandRot[19], UninhabitedIslandBiome.ARCTIC_GLACIER, UninhabitedIslandShape.JAGGED_ARCHIPELAGO, 0xFFBCE6F6)
    )

    private fun evalUninhabitedIslandField(wx: Float, wz: Float, isl: UninhabitedIslandSpec): Float {
        val dx = wx - isl.cx
        val dz = wz - isl.cz
        val lx = (dx * isl.cosR + dz * isl.sinR) / isl.radius
        val lz = (-dx * isl.sinR + dz * isl.cosR) / isl.radius
        val r2 = lx * lx + lz * lz
        if (r2 > 2.25f) return 0f
        fun g(px: Float, pz: Float, rx: Float, rz: Float, s: Float): Float {
            val u = (lx - px) / rx
            val v = (lz - pz) / rz
            val d2 = u * u + v * v
            return if (d2 < 3.4f) s * fastExpNeg(d2 * 1.18f) else 0f
        }
        return when (isl.shape) {
            UninhabitedIslandShape.HORSESHOE_CALDERA -> {
                val r = sqrt(r2)
                val ringD = (r - 0.56f) / 0.25f
                var f = 1.06f * exp(-ringD * ringD * 1.25f)
                // Open one side into a dramatic horseshoe sea bay
                val ang = kotlin.math.atan2(lz, lx)
                val gapW = exp(-(ang * ang) / 0.36f)
                f -= gapW * 0.92f
                // Carve crisp central caldera lagoon
                if (r < 0.42f) f -= (1f - r / 0.42f) * 0.78f
                max(0f, f)
            }
            UninhabitedIslandShape.CRESCENT_ATOLL -> {
                val r = sqrt(r2)
                val ringD = (r - 0.64f) / 0.20f
                val ang = kotlin.math.atan2(lz, lx)
                // Main sweeping crescent (~215 deg arc on the -lx side)
                val arcMask = smoothstep(0.45f, 1.05f, abs(ang))
                var f = 0.96f * exp(-ringD * ringD * 1.35f) * arcMask
                // 2 detached outer coral cays framing the lagoon entrance
                f = max(f, g(0.60f, -0.34f, 0.26f, 0.20f, 0.88f))
                f = max(f, g(0.64f, 0.30f, 0.24f, 0.19f, 0.86f))
                // Guarantee shallow turquoise central lagoon
                if (r < 0.46f) f -= (1f - r / 0.46f) * 0.65f
                max(0f, f)
            }
            UninhabitedIslandShape.TWIN_SPIRES -> {
                val a = g(-0.46f, -0.14f, 0.42f, 0.46f, 1.12f)
                val b = g(0.48f, 0.16f, 0.38f, 0.42f, 1.08f)
                var f = max(a, b)
                // Carve crisp dividing strait between the two spires
                val cut = g(0.02f, 0.02f, 0.24f, 0.85f, 0.95f)
                max(0f, f - cut)
            }
            UninhabitedIslandShape.FORKED_COVE -> {
                val hub = g(-0.34f, 0.02f, 0.46f, 0.48f, 1.10f)
                val armN = g(0.32f, -0.44f, 0.48f, 0.28f, 1.04f)
                val armS = g(0.30f, 0.46f, 0.46f, 0.28f, 1.02f)
                var f = max(hub, max(armN, armS))
                val cove = g(0.36f, 0.02f, 0.44f, 0.32f, 0.96f)
                max(0f, f - cove)
            }
            UninhabitedIslandShape.KNIFE_SANDBAR -> {
                val spineZ = 0.22f * sin(lx * 2.5f)
                val distZ = (lz - spineZ) / (0.24f * (1f - 0.32f * min(1f, lx * lx)))
                val lenFade = 1f - smoothstep(0.68f, 1.12f, abs(lx))
                val d2 = distZ * distZ
                if (d2 < 3.4f) 1.04f * exp(-d2 * 1.18f) * lenFade else 0f
            }
            UninhabitedIslandShape.STEPPED_MESA_BUTTE -> {
                val oct = max(max(abs(lx) * 0.92f, abs(lz) * 1.18f), (abs(lx) + abs(lz)) * 0.72f)
                var f = 1.14f * (1f - smoothstep(0.48f, 0.88f, oct))
                // Companion sandstone rock pillar across a narrow cleft
                f = max(f, g(0.84f, 0.32f, 0.26f, 0.28f, 0.98f))
                f
            }
            UninhabitedIslandShape.THREE_ISLET_CLUSTER -> {
                val i1 = g(-0.42f, -0.18f, 0.42f, 0.38f, 1.10f)
                val i2 = g(0.46f, -0.30f, 0.34f, 0.32f, 1.04f)
                val i3 = g(0.16f, 0.50f, 0.34f, 0.30f, 1.02f)
                val f = max(i1, max(i2, i3))
                val ch = g(0.06f, 0.04f, 0.26f, 0.26f, 0.75f)
                max(0f, f - ch)
            }
            UninhabitedIslandShape.HOOKED_PENINSULA -> {
                val stem = g(-0.42f, -0.10f, 0.34f, 0.76f, 1.10f)
                val bend = g(0.02f, 0.54f, 0.48f, 0.30f, 1.06f)
                val hook = g(0.46f, 0.24f, 0.28f, 0.34f, 1.02f)
                var f = max(stem, max(bend, hook))
                val bay = g(0.16f, -0.16f, 0.38f, 0.42f, 0.96f)
                max(0f, f - bay)
            }
            UninhabitedIslandShape.JAGGED_ARCHIPELAGO -> {
                val p1 = g(-0.78f, -0.34f, 0.32f, 0.26f, 1.04f)
                val p2 = g(-0.22f, -0.06f, 0.36f, 0.32f, 1.10f)
                val p3 = g(0.32f, 0.22f, 0.34f, 0.28f, 1.06f)
                val p4 = g(0.76f, -0.16f, 0.26f, 0.24f, 0.98f)
                max(max(p1, p2), max(p3, p4))
            }
            UninhabitedIslandShape.DOME_PEAK_ISLE -> {
                val core = g(0f, 0f, 0.56f, 0.52f, 1.15f)
                val spur1 = g(0.62f, 0.05f, 0.38f, 0.22f, 0.96f)
                val spur2 = g(-0.44f, -0.52f, 0.26f, 0.36f, 0.94f)
                val spur3 = g(-0.38f, 0.54f, 0.30f, 0.32f, 0.94f)
                max(max(core, spur1), max(spur2, spur3))
            }
        }
    }

    val uninhabitedIslands: List<UninhabitedIslandSpec>
        get() = if (isTemperateUnifiedStyle) emptyList() else nineContinentUninhabitedIslands

    fun findUninhabitedIslandAt(x: Float, z: Float): UninhabitedIslandSpec? {
        if (isTemperateUnifiedStyle) return null
        if (abs(x) >= HALF_W || abs(z) >= HALF_D) return null
        val gx = ((x + HALF_W) * SP_INV_CELL).toInt().coerceIn(0, SP_GRID_COLS - 1)
        val gz = ((z + HALF_D) * SP_INV_CELL).toInt().coerceIn(0, SP_GRID_ROWS - 1)
        val bucket = uninhabitedIslandGrid[gz * SP_GRID_COLS + gx] ?: return null
        for (isl in bucket) {
            val dx = x - isl.cx
            if (abs(dx) > isl.boundR) continue
            val dz = z - isl.cz
            if (abs(dz) > isl.boundR) continue
            if (dx * dx + dz * dz < isl.boundR * isl.boundR) return isl
        }
        return null
    }

    private fun smoothBoxMask(
        x: Float, z: Float,
        minX: Float, maxX: Float,
        minZ: Float, maxZ: Float,
        feather: Float = 850f
    ): Float {
        val mx = smoothstep(minX - feather, minX + feather * 0.35f, x) *
            (1f - smoothstep(maxX - feather * 0.35f, maxX + feather, x))
        val mz = smoothstep(minZ - feather, minZ + feather * 0.35f, z) *
            (1f - smoothstep(maxZ - feather * 0.35f, maxZ + feather, z))
        return mx * mz
    }

    // 8 COMPLETELY UNIQUE EQUAL-AREA (~80M sq u each, 1:1 with Aurelia!) ORGANICALLY PLACED OUTER CONTINENTS + POLES & ARCHIPELAGOS
    private val outerWorldBlobs = arrayOf(
        // 2. NORDHEIM (WNW, Tier 4) — Bold SW->NE Diagonal Scandinavian Fjord Blade + 2 Large Detached Arctic Islands!
        LandBlob(-19250f + NORDHEIM_DX, -7750f + NORDHEIM_DZ, 2750f, 2050f, 1.15f, -0.56f),
        LandBlob(-16650f + NORDHEIM_DX, -9750f + NORDHEIM_DZ, 3150f, 2350f, 1.17f, -0.60f),
        LandBlob(-13950f + NORDHEIM_DX, -11850f + NORDHEIM_DZ, 3250f, 2400f, 1.17f, -0.60f),
        LandBlob(-11250f + NORDHEIM_DX, -13950f + NORDHEIM_DZ, 3050f, 2250f, 1.15f, -0.56f),
        LandBlob(-9250f + NORDHEIM_DX, -15350f + NORDHEIM_DZ, 2350f, 1850f, 1.12f, -0.40f),
        LandBlob(-19000f + NORDHEIM_DX, -14650f + NORDHEIM_DZ, 2950f, 2120f, 1.15f, 0.28f),
        LandBlob(-11200f + NORDHEIM_DX, -7900f + NORDHEIM_DZ, 2850f, 2020f, 1.14f, -0.25f),

        // 3. SOLARIS (far NNE, Tier 5) — Twin-Block Angular Tectonic Rift (NW Tableland + SE Anvil linked by narrow Central Isthmus)
        LandBlob(11100f + SOLARIS_DX, -14050f + SOLARIS_DZ, 3150f, 2400f, 1.15f, 0.10f),
        LandBlob(9550f + SOLARIS_DX, -11350f + SOLARIS_DZ, 2220f, 2150f, 1.11f, -0.18f),
        LandBlob(13750f + SOLARIS_DX, -14950f + SOLARIS_DZ, 2500f, 1780f, 1.11f, 0.04f),
        LandBlob(14800f + SOLARIS_DX, -11400f + SOLARIS_DZ, 1920f, 1450f, 1.11f, 0.52f),
        LandBlob(18250f + SOLARIS_DX, -8950f + SOLARIS_DZ, 3250f, 2450f, 1.16f, -0.14f),
        LandBlob(19750f + SOLARIS_DX, -11750f + SOLARIS_DZ, 2220f, 2180f, 1.11f, 0.18f),
        LandBlob(15850f + SOLARIS_DX, -7250f + SOLARIS_DZ, 2500f, 1720f, 1.10f, -0.08f),

        // 4. SAHARANIA (SSW, Tier 6) — Broad Northern Desert Wedge tapering to Sharp SW Cape + Tall Detached Madagascar SE Island!
        LandBlob(-18850f + SAHARANIA_DX, 8300f + SAHARANIA_DZ, 2720f, 2000f, 1.13f, 0.08f),
        LandBlob(-15000f + SAHARANIA_DX, 8000f + SAHARANIA_DZ, 3500f, 2100f, 1.15f, -0.05f),
        LandBlob(-10950f + SAHARANIA_DX, 8300f + SAHARANIA_DZ, 2520f, 1800f, 1.11f, -0.20f),
        LandBlob(-17250f + SAHARANIA_DX, 11150f + SAHARANIA_DZ, 2940f, 2520f, 1.13f, 0.16f),
        LandBlob(-17650f + SAHARANIA_DX, 13700f + SAHARANIA_DZ, 2260f, 2100f, 1.11f, -0.10f),
        LandBlob(-18000f + SAHARANIA_DX, 15500f + SAHARANIA_DZ, 1560f, 1420f, 1.06f, 0.14f),
        LandBlob(-10150f + SAHARANIA_DX, 13350f + SAHARANIA_DZ, 1880f, 3120f, 1.14f, 0.20f),

        // 5. VERDANTIA (ESE, Tier 7) — Fragmented Multi-Island Tropical Archipelago (4 Bold Jungle Islands + 3 Coral Islets!)
        LandBlob(10150f + VERDANTIA_DX, 7750f + VERDANTIA_DZ, 2440f, 1600f, 1.14f, 0.56f),
        LandBlob(12350f + VERDANTIA_DX, 9400f + VERDANTIA_DZ, 2480f, 1590f, 1.14f, 0.52f),
        LandBlob(12000f + VERDANTIA_DX, 14500f + VERDANTIA_DZ, 3240f, 2240f, 1.16f, -0.18f),
        LandBlob(14800f + VERDANTIA_DX, 15400f + VERDANTIA_DZ, 2240f, 1660f, 1.11f, 0.14f),
        LandBlob(18700f + VERDANTIA_DX, 8100f + VERDANTIA_DZ, 2790f, 2040f, 1.15f, -0.24f),
        LandBlob(20050f + VERDANTIA_DX, 10180f + VERDANTIA_DZ, 1880f, 1900f, 1.11f, 0.15f),
        LandBlob(19300f + VERDANTIA_DX, 14250f + VERDANTIA_DZ, 2640f, 2150f, 1.15f, -0.32f),
        LandBlob(14800f + VERDANTIA_DX, 7480f + VERDANTIA_DZ, 1400f, 1050f, 1.06f, 0.30f),
        LandBlob(15350f + VERDANTIA_DX, 11400f + VERDANTIA_DZ, 1520f, 1150f, 1.07f, -0.22f),
        LandBlob(9400f + VERDANTIA_DX, 12250f + VERDANTIA_DZ, 1460f, 1210f, 1.06f, 0.38f),

        // 6. VALERIA (NNW, Tier 8) — Horizontal Butterfly / Pinched Dumbbell Twin-Wing Continent!
        LandBlob(-4380f + VALERIA_DX, -12900f + VALERIA_DZ, 2560f, 4220f, 1.15f, -0.10f),
        LandBlob(-4780f + VALERIA_DX, -9700f + VALERIA_DZ, 1940f, 2020f, 1.09f, 0.22f),
        LandBlob(-3920f + VALERIA_DX, -16000f + VALERIA_DZ, 1940f, 1720f, 1.08f, -0.18f),
        LandBlob(-100f + VALERIA_DX, -12850f + VALERIA_DZ, 2520f, 1480f, 1.12f, 0.04f),
        LandBlob(4080f + VALERIA_DX, -12650f + VALERIA_DZ, 2760f, 3920f, 1.15f, 0.14f),
        LandBlob(4680f + VALERIA_DX, -15750f + VALERIA_DZ, 2040f, 1820f, 1.09f, -0.22f),
        LandBlob(4280f + VALERIA_DX, -9650f + VALERIA_DZ, 1940f, 1720f, 1.08f, 0.18f),

        // 7. SYLVANIA (SSE, Tier 9) — Bold Sweeping 3-Armed Asymmetric Sea-Star / Kraken Trident!
        LandBlob(-100f + SYLVANIA_DX, 12650f + SYLVANIA_DZ, 3550f, 3100f, 1.20f, 0.08f),
        LandBlob(-3250f + SYLVANIA_DX, 10750f + SYLVANIA_DZ, 3680f, 2220f, 1.18f, 0.50f),
        LandBlob(-5450f + SYLVANIA_DX, 9000f + SYLVANIA_DZ, 2850f, 2050f, 1.15f, 0.65f),
        LandBlob(3200f + SYLVANIA_DX, 11800f + SYLVANIA_DZ, 3780f, 2320f, 1.18f, -0.22f),
        LandBlob(5450f + SYLVANIA_DX, 10550f + SYLVANIA_DZ, 2950f, 2120f, 1.16f, -0.50f),
        LandBlob(400f + SYLVANIA_DX, 15350f + SYLVANIA_DZ, 2750f, 3380f, 1.18f, -0.22f),
        LandBlob(1700f + SYLVANIA_DX, 17100f + SYLVANIA_DZ, 2600f, 2150f, 1.15f, -0.36f),

        // 8. AVALON (far WSW, Tier 10) — Tall Vertical Britain/Italy Boot-Spine + Large Detached Emerald Western Isle (Ireland)!
        LandBlob(-18850f + AVALON_DX, -3800f + AVALON_DZ, 2750f, 2150f, 1.16f, -0.18f),
        LandBlob(-19300f + AVALON_DX, -1400f + AVALON_DZ, 2420f, 2750f, 1.16f, 0.06f),
        LandBlob(-19400f + AVALON_DX, 1300f + AVALON_DZ, 2520f, 2750f, 1.16f, -0.08f),
        LandBlob(-16750f + AVALON_DX, 3200f + AVALON_DZ, 3250f, 1950f, 1.16f, 0.28f),
        LandBlob(-15050f + AVALON_DX, 3780f + AVALON_DZ, 1980f, 1520f, 1.11f, 0.12f),
        LandBlob(-25450f + AVALON_DX, -800f + AVALON_DZ, 2820f, 3700f, 1.17f, -0.12f),
        LandBlob(-25050f + AVALON_DX, 2550f + AVALON_DZ, 2450f, 2200f, 1.14f, 0.24f),

        // 9. ELDORIA (far ENE, Tier 11) — THE ONLY 360° Ring-Atoll Continent + Royal Central Citadel Island in Inland Sea!
        LandBlob(15900f + ELDORIA_DX, 0f + ELDORIA_DZ, 1860f, 3550f, 1.16f, 0f),
        LandBlob(17720f + ELDORIA_DX, -3400f + ELDORIA_DZ, 2630f, 1610f, 1.15f, -0.50f),
        LandBlob(21250f + ELDORIA_DX, -4340f + ELDORIA_DZ, 3220f, 1570f, 1.15f, 0.04f),
        LandBlob(25000f + ELDORIA_DX, -3080f + ELDORIA_DZ, 2340f, 1740f, 1.14f, 0.58f),
        LandBlob(17720f + ELDORIA_DX, 3400f + ELDORIA_DZ, 2630f, 1610f, 1.15f, 0.50f),
        LandBlob(21250f + ELDORIA_DX, 4340f + ELDORIA_DZ, 3220f, 1570f, 1.15f, -0.04f),
        LandBlob(25000f + ELDORIA_DX, 3080f + ELDORIA_DZ, 2340f, 1740f, 1.14f, -0.58f),

        // 10. Signature Mid-Ocean Landmarks (Pure Ignis Stratovolcano Cone & Pelagia 5-Cay Coral Atoll)
        LandBlob(IGNIS_X, IGNIS_Z, 820f, 820f, 1.05f, 0.0f),
        LandBlob(PELAGIA_X, PELAGIA_Z, 980f, 900f, 0.84f, -0.15f),
        LandBlob(PELAGIA_X + 1100f, PELAGIA_Z - 950f, 540f, 440f, 0.78f, 0.38f),
        LandBlob(PELAGIA_X + 1650f, PELAGIA_Z - 1920f, 410f, 350f, 0.76f, -0.25f),
        LandBlob(PELAGIA_X - 750f, PELAGIA_Z + 1120f, 500f, 420f, 0.77f, -0.32f),
        LandBlob(PELAGIA_X - 1650f, PELAGIA_Z + 1850f, 380f, 320f, 0.74f, 0.28f),

        // 11. NORTHERN POLAR — Shattered Curved Arctic Drift-Ice Archipelago (6 Staggered Ice Islands, asymmetrically offset!)
        LandBlob(-6400f + POLAR_NORTH_DX, -20900f + POLAR_NORTH_DZ, 1280f, 720f, 0.98f, -0.28f),
        LandBlob(-3700f + POLAR_NORTH_DX, -21750f + POLAR_NORTH_DZ, 1480f, 820f, 1.02f, 0.22f),
        LandBlob(-900f + POLAR_NORTH_DX, -20650f + POLAR_NORTH_DZ, 1180f, 680f, 0.97f, -0.35f),
        LandBlob(1650f + POLAR_NORTH_DX, -21800f + POLAR_NORTH_DZ, 1780f, 880f, 1.04f, 0.14f),
        LandBlob(4450f + POLAR_NORTH_DX, -20950f + POLAR_NORTH_DZ, 1280f, 760f, 0.98f, -0.24f),
        LandBlob(6850f + POLAR_NORTH_DX, -21700f + POLAR_NORTH_DZ, 1080f, 620f, 0.94f, 0.32f),

        // 12. SOUTHERN POLAR — Massive Continuous Antarctic Ice-Shelf Wall with 3 Northward Glacier Tongues (offset!)
        LandBlob(-6800f + POLAR_SOUTH_DX, 22100f + POLAR_SOUTH_DZ, 3900f, 1350f, 1.10f, 0.04f),
        LandBlob(-400f + POLAR_SOUTH_DX, 22200f + POLAR_SOUTH_DZ, 4200f, 1400f, 1.12f, -0.03f),
        LandBlob(6200f + POLAR_SOUTH_DX, 22050f + POLAR_SOUTH_DZ, 3800f, 1320f, 1.10f, 0.05f),
        LandBlob(-7600f + POLAR_SOUTH_DX, 20600f + POLAR_SOUTH_DZ, 1380f, 1480f, 1.04f, -0.24f),
        LandBlob(-800f + POLAR_SOUTH_DX, 20450f + POLAR_SOUTH_DZ, 1650f, 1580f, 1.06f, 0.16f),
        LandBlob(5800f + POLAR_SOUTH_DX, 20650f + POLAR_SOUTH_DZ, 1420f, 1420f, 1.04f, -0.18f)
    )

    // Floating polar icebergs (positions + scales for 3D sculpted sea ice)
    private val polarIcebergsCache = ModeCached {
        if (isTemperateUnifiedStyle) return@ModeCached emptyArray<FloatArray>()
        val rng = FastRng(88421)
        val list = ArrayList<FloatArray>(72)
        for (i in 0 until 72) {
            val north = i < 36
            val x = (rng.nextFloat() - 0.5f) * 58000f
            val z = if (north) -22800f - rng.nextFloat() * 4400f else 22800f + rng.nextFloat() * 4400f
            val baseMask = continentMask(x, z)
            if (baseMask < -0.04f) {
                val radius = 85f + rng.nextFloat() * 165f
                val height = 32f + rng.nextFloat() * 72f
                list.add(floatArrayOf(x, z, radius, height, rng.nextFloat() * 6.283f))
            }
        }
        list.toTypedArray()
    }
    val polarIcebergs: Array<FloatArray> get() = polarIcebergsCache.get()

    // 512-entry fast exp(-t) LUT for t in [0, 8] (< 0.00003 max error, ~6x faster than StrictMath.exp)
    private val expNegLut = FloatArray(513) { i -> exp(-(i / 64f)) }

    private fun fastExpNeg(t: Float): Float {
        if (t <= 0f) return 1f
        if (t >= 8f) return 0f
        val f = t * 64f
        val i = f.toInt()
        val v0 = expNegLut[i]
        return v0 + (expNegLut[i + 1] - v0) * (f - i)
    }

    // Fast deterministic 2D value noise & FBM
    private fun hash2(ix: Int, iz: Int): Float {
        var n = ix * 374761393 + iz * 668265263
        n = (n xor (n ushr 13)) * 1274126177
        return ((n xor (n ushr 16)) ushr 8).toFloat() * (1f / 16777216f)
    }

    private fun smooth(t: Float): Float = t * t * (3f - 2f * t)

    fun noise2(x: Float, z: Float): Float {
        val ix0 = x.toInt()
        val ix = if (x < ix0) ix0 - 1 else ix0
        val iz0 = z.toInt()
        val iz = if (z < iz0) iz0 - 1 else iz0
        val tx = x - ix
        val tz = z - iz
        val fx = tx * tx * (3f - 2f * tx)
        val fz = tz * tz * (3f - 2f * tz)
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
                val contrib = blob.strength * fastExpNeg(d2 * 1.15f)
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
        if (isDonutContinentMode) {
            return DonutContinentSpec.evalLandMask(x, z)
        }
        if (isFourContinentsMode) {
            return FourContinentsSpec.evalLandMask(x, z)
        }
        if (isCentralSeaMode) {
            return CentralSeaSpec.evalLandMask(x, z)
        }
        if (isRealEarthMode) {
            val distVill = sqrt(x * x + z * z)
            val earthSdf = RealEarthSpec.evalLandMask(x, z)
            if (distVill <= 1080f) {
                val baseWarpX = (fbm(x * 0.00048f + 11.3f, z * 0.00048f - 4.7f, 3) - 0.5f) * 920f
                val baseWarpZ = (fbm(x * 0.00048f - 8.1f, z * 0.00048f + 15.2f, 3) - 0.5f) * 920f
                val innerField = evalBlobField(x + baseWarpX, z + baseWarpZ, innerAureliaBlobs)
                val coastDetailInner = (fbm(x * 0.0018f + 3.1f, z * 0.0018f + 7.4f, 3) - 0.5f) * 0.26f
                var innerMask = innerField + coastDetailInner - 0.44f
                if (distVill < 480f) {
                    val protect = 1f - smoothstep(140f, 480f, distVill)
                    innerMask = max(innerMask, 0.48f * protect)
                }
                if (distVill <= 720f) return innerMask
                val blend = smoothstep(720f, 1080f, distVill)
                return lerp(innerMask, max(earthSdf, 0.62f), blend)
            }
            var mask = earthSdf
            // Gentle, low-frequency coastal undulation (wavelength ~8,300u >> 1,200u mesh step)
            // keeps Real Earth continent coastlines silky-round without sub-grid sawtooth jaggies!
            if (abs(mask) < 0.34f) {
                val shoreW = 1f - smoothstep(0.06f, 0.34f, abs(mask))
                val micro = (fbm(x * 0.00012f + 3.1f, z * 0.00012f + 7.4f, 1) - 0.5f) * 0.032f
                mask += micro * shoreW
            }
            val edgeX = smoothstep(RealEarthSpec.HALF_W - 5200f, RealEarthSpec.HALF_W - 600f, abs(x))
            val edgeZ = smoothstep(RealEarthSpec.HALF_D - 4200f, RealEarthSpec.HALF_D - 600f, abs(z))
            val edgeFade = sqrt(edgeX * edgeX + edgeZ * edgeZ).coerceAtMost(1f)
            mask -= edgeFade * 0.92f
            return mask
        }

        if (isSupercontinentMode) {
            // Fast open-ocean early-out beyond the 10x expanded supercontinent's maximum reach
            if (abs(x) > 78000f || abs(z) > 62000f) {
                val coastDetail = (fbm(x * 0.0018f + 3.1f, z * 0.0018f + 7.4f, 3) - 0.5f) * 0.26f
                var mask = coastDetail - 0.44f
                val edgeX = smoothstep(SUPER_HALF_W - 4200f, SUPER_HALF_W - 500f, abs(x))
                val edgeZ = smoothstep(SUPER_HALF_D - 3600f, SUPER_HALF_D - 500f, abs(z))
                mask -= max(edgeX, edgeZ) * 0.95f
                return mask
            }
            val distVill = sqrt(x * x + z * z)
            val baseWarpX = (fbm(x * 0.00048f + 11.3f, z * 0.00048f - 4.7f, 3) - 0.5f) * 920f
            val baseWarpZ = (fbm(x * 0.00048f - 8.1f, z * 0.00048f + 15.2f, 3) - 0.5f) * 920f
            // Preserve exact inner warp for r <= 3400, then blend macro peninsula warp for crisp 10x coastlines
            val macroW = smoothstep(3400f, 9600f, distVill)
            val macroWarpX = if (macroW > 0.001f) (fbm(x * 0.00018f + 5.2f, z * 0.00018f - 9.3f, 3) - 0.5f) * 2100f * macroW else 0f
            val macroWarpZ = if (macroW > 0.001f) (fbm(x * 0.00018f - 12.7f, z * 0.00018f + 6.4f, 3) - 0.5f) * 2100f * macroW else 0f
            val wx = x + baseWarpX + macroWarpX
            val wz = z + baseWarpZ + macroWarpZ
            // 1. Exact locked inner Aurelia heartland preserved 100% unchanged for r <= 720
            var field = if (distVill < 3400f) evalBlobField(wx, wz, innerAureliaBlobs) else 0f
            // 2. Smoothly blend in the 10x expanded Supercontinent landmass strictly outside r > 720
            if (distVill > 720f) {
                val expandW = smoothstep(720f, 1040f, distVill)
                val scField = SupercontinentSpec.evalField(wx, wz)
                field = lerp(field, max(field, scField), expandW)
            }
            val coastDetail = (fbm(x * 0.0018f + 3.1f, z * 0.0018f + 7.4f, 3) - 0.5f) * 0.26f
            var mask = field + coastDetail - 0.44f
            mask = SupercontinentSpec.applyCoastalBays(wx, wz, mask)
            val edgeX = smoothstep(SUPER_HALF_W - 4200f, SUPER_HALF_W - 500f, abs(x))
            val edgeZ = smoothstep(SUPER_HALF_D - 3600f, SUPER_HALF_D - 500f, abs(z))
            mask -= max(edgeX, edgeZ) * 0.95f
            if (distVill < 480f) {
                val protect = 1f - smoothstep(140f, 480f, distVill)
                mask = max(mask, 0.48f * protect)
            }
            return mask
        }

        val inAureliaBox = abs(x) < 9200f && abs(z) < 7600f
        val distVillSq = x * x + z * z

        // O(1) spatial grid lookups for outer continents & 20 uninhabited islands
        val spCellIdx = if (abs(x) < HALF_W && abs(z) < HALF_D) {
            val gx = ((x + HALF_W) * SP_INV_CELL).toInt().coerceIn(0, SP_GRID_COLS - 1)
            val gz = ((z + HALF_D) * SP_INV_CELL).toInt().coerceIn(0, SP_GRID_ROWS - 1)
            gz * SP_GRID_COLS + gx
        } else -1
        val outerBucket = if (spCellIdx >= 0 && distVillSq > 6600f * 6600f) outerBlobGrid[spCellIdx] else null
        val islBucket = if (spCellIdx >= 0 && distVillSq > 6600f * 6600f) uninhabitedIslandGrid[spCellIdx] else null

        // Fast open-ocean early-out: when outside Aurelia & no outer continent blob or uninhabited island
        // is within reach, skip both 3-octave domain-warp FBM calls and all 8 continental carve blocks!
        if (!inAureliaBox && outerBucket == null && islBucket == null &&
            !(x in (TIER11_MIN_X - 200f)..(TIER11_MAX_X + 200f) && z in (TIER11_MIN_Z - 200f)..(TIER11_MAX_Z + 200f))
        ) {
            val coastDetail = (fbm(x * 0.0018f + 3.1f, z * 0.0018f + 7.4f, 3) - 0.5f) * 0.26f
            var mask = coastDetail - 0.44f
            val edgeX = smoothstep(HALF_W - 1400f, HALF_W - 160f, abs(x))
            val edgeZ = smoothstep(HALF_D - 1200f, HALF_D - 160f, abs(z))
            mask -= max(edgeX, edgeZ) * 0.95f
            return mask
        }

        // Domain-warped organic coastlines (natural peninsulas, bays, fjords)
        val wx = x + (fbm(x * 0.00048f + 11.3f, z * 0.00048f - 4.7f, 3) - 0.5f) * 920f
        val wz = z + (fbm(x * 0.00048f - 8.1f, z * 0.00048f + 15.2f, 3) - 0.5f) * 920f

        val distVill = sqrt(distVillSq)
        // 1. Exact locked inner Aurelia field (100% preserved inside r <= 720!)
        var field = if (distVill < 3400f) evalBlobField(wx, wz, innerAureliaBlobs) else 0f

        // 2. Smoothly blend in the 10x+ expanded Aurelia supercontinent strictly outside r > 720!
        // Use lerp(field, max(field, expField), expandW) instead of max(field, expField * expandW)
        // so the transition ring (r = 720..1040) stays strictly positive and never creates an inland sea sinkhole!
        if (distVill > 720f && inAureliaBox) {
            val expandW = smoothstep(720f, 1040f, distVill)
            val expField = evalBlobField(wx, wz, expandedAureliaBlobs)
            field = lerp(field, max(field, expField), expandW)
        }

        // 3. Outer 8 equal-area continents, oceanic archipelagos & 20 diverse uninhabited islands (O(1) cell lookup!)
        if (outerBucket != null) {
            val outerField = evalBlobField(wx, wz, outerBucket)
            field = max(field, outerField) + min(field, outerField) * 0.24f
        }
        if (islBucket != null) {
            val wxSoft = lerp(x, wx, 0.38f)
            val wzSoft = lerp(z, wz, 0.38f)
            for (isl in islBucket) {
                if (abs(x - isl.cx) < isl.boundR && abs(z - isl.cz) < isl.boundR) {
                    val islField = evalUninhabitedIslandField(wxSoft, wzSoft, isl)
                    if (islField > field) field = islField
                }
            }
        }

        // Fine jagged coastline detail + distinct iconic continental gulf/fjord sculpting
        val coastDetail = (fbm(x * 0.0018f + 3.1f, z * 0.0018f + 7.4f, 3) - 0.5f) * 0.26f
        var mask = field + coastDetail - 0.44f

        // A. NORDHEIM (Tier 4) — Carve 4 Crisp Glacial Fjords + Clean Straits Isolating the 2 Detached Arctic Islands!
        if (x in (TIER4_MIN_X - 400f)..(TIER4_MAX_X + 400f) && z in (TIER4_MIN_Z - 400f)..(TIER4_MAX_Z + 400f)) {
            val lwx = wx - NORDHEIM_DX
            val lwz = wz - NORDHEIM_DZ
            val fj1x = (lwx - (-17800f)) / 740f
            val fj1z = (lwz - (-11200f)) / 960f
            val fj1 = fj1x * fj1x + fj1z * fj1z
            if (fj1 < 2.0f) mask -= exp(-fj1 * 1.62f) * 0.90f

            val fj2x = (lwx - (-14700f)) / 780f
            val fj2z = (lwz - (-9200f)) / 980f
            val fj2 = fj2x * fj2x + fj2z * fj2z
            if (fj2 < 2.0f) mask -= exp(-fj2 * 1.62f) * 0.90f

            val fj3x = (lwx - (-13150f)) / 760f
            val fj3z = (lwz - (-14450f)) / 940f
            val fj3 = fj3x * fj3x + fj3z * fj3z
            if (fj3 < 2.0f) mask -= exp(-fj3 * 1.62f) * 0.88f

            val fj4x = (lwx - (-10700f)) / 740f
            val fj4z = (lwz - (-11450f)) / 960f
            val fj4 = fj4x * fj4x + fj4z * fj4z
            if (fj4 < 2.0f) mask -= exp(-fj4 * 1.62f) * 0.88f

            // Clean sea channels separating NW & SE offshore islands from the diagonal spine
            val chNWx = (lwx - (-16550f)) / 1350f
            val chNWz = (lwz - (-12950f)) / 1200f
            val chNW = chNWx * chNWx + chNWz * chNWz
            if (chNW < 2.2f) mask -= exp(-chNW * 1.48f) * 1.14f

            val chSEx = (lwx - (-13400f)) / 1380f
            val chSEz = (lwz - (-9600f)) / 1180f
            val chSE = chSEx * chSEx + chSEz * chSEz
            if (chSE < 2.2f) mask -= exp(-chSE * 1.48f) * 1.14f

            val fjordEdgeFade = smoothBoxMask(x, z, TIER4_MIN_X, TIER4_MAX_X, TIER4_MIN_Z, TIER4_MAX_Z, 500f)
            val fjordWave = abs(sin((x * 0.0046f + z * 0.0034f) + fbm(x * 0.0022f, z * 0.0022f, 2) * 3.8f))
            if (fjordEdgeFade > 0.001f && mask in -0.05f..0.28f && fjordWave < 0.25f) {
                mask -= (0.25f - fjordWave) * 0.80f * fjordEdgeFade
            }
        }

        // B. SOLARIS (Tier 5) — Carve Deep Opposing SW & NE Tectonic Rift Channels splitting NW Tableland & SE Anvil!
        if (x in (TIER5_MIN_X - 400f)..(TIER5_MAX_X + 400f) && z in (TIER5_MIN_Z - 400f)..(TIER5_MAX_Z + 400f)) {
            val lwx = wx - SOLARIS_DX
            val lwz = wz - SOLARIS_DZ
            val srx1 = (lwx - 11450f) / 1850f
            val srz1 = (lwz - (-7850f)) / 1550f
            val sr1 = srx1 * srx1 + srz1 * srz1
            if (sr1 < 2.3f) mask -= exp(-sr1 * 1.40f) * 1.12f

            val srx2 = (lwx - 13200f) / 1300f
            val srz2 = (lwz - (-9600f)) / 1220f
            val sr2 = srx2 * srx2 + srz2 * srz2
            if (sr2 < 2.2f) mask -= exp(-sr2 * 1.48f) * 1.04f

            val nrx1 = (lwx - 17950f) / 1850f
            val nrz1 = (lwz - (-15000f)) / 1550f
            val nr1 = nrx1 * nrx1 + nrz1 * nrz1
            if (nr1 < 2.3f) mask -= exp(-nr1 * 1.40f) * 1.12f

            val nrx2 = (lwx - 16250f) / 1280f
            val nrz2 = (lwz - (-13300f)) / 1200f
            val nr2 = nrx2 * nrx2 + nrz2 * nrz2
            if (nr2 < 2.2f) mask -= exp(-nr2 * 1.48f) * 1.02f

            val mesaEdge = (ridgedFbm(x * 0.0020f + 5.1f, z * 0.0020f - 2.3f, 2) - 0.5f) * 0.14f
            mask += mesaEdge
        }

        // C. SAHARANIA (Tier 6) — Carve Wide SE Mozambique Channel separating the Tapered Desert Wedge from Madagascar Island!
        if (x in (TIER6_MIN_X - 400f)..(TIER6_MAX_X + 400f) && z in (TIER6_MIN_Z - 400f)..(TIER6_MAX_Z + 400f)) {
            val lwx = wx - SAHARANIA_DX
            val lwz = wz - SAHARANIA_DZ
            val mcx = (lwx - (-13400f)) / 2150f
            val mcz = (lwz - 13000f) / 2250f
            val mcD2 = mcx * mcx + mcz * mcz
            if (mcD2 < 2.4f) mask -= exp(-mcD2 * 1.38f) * 1.20f

            val scx = (lwx - (-13950f)) / 1780f
            val scz = (lwz - 15500f) / 1700f
            val scD2 = scx * scx + scz * scz
            if (scD2 < 2.2f) mask -= exp(-scD2 * 1.46f) * 1.08f

            val wbx = (lwx - (-20900f)) / 1620f
            val wbz = (lwz - 13500f) / 1850f
            val wbD2 = wbx * wbx + wbz * wbz
            if (wbD2 < 2.1f) mask -= exp(-wbD2 * 1.52f) * 0.88f
        }

        // D. VERDANTIA (Tier 7) — Carve Crisp Turquoise Sea Straits keeping all 4 Major Islands & 3 Islets cleanly separated!
        if (x in (TIER7_MIN_X - 400f)..(TIER7_MAX_X + 400f) && z in (TIER7_MIN_Z - 400f)..(TIER7_MAX_Z + 400f)) {
            val lwx = wx - VERDANTIA_DX
            val lwz = wz - VERDANTIA_DZ
            val st1x = (lwx - 12450f) / 1750f
            val st1z = (lwz - 11750f) / 1150f
            val st1 = st1x * st1x + st1z * st1z
            if (st1 < 2.3f) mask -= exp(-st1 * 1.46f) * 1.26f

            val st2x = (lwx - 16950f) / 1280f
            val st2z = (lwz - 10300f) / 1680f
            val st2 = st2x * st2x + st2z * st2z
            if (st2 < 2.3f) mask -= exp(-st2 * 1.46f) * 1.24f

            val st3x = (lwx - 16750f) / 1380f
            val st3z = (lwz - 14450f) / 1750f
            val st3 = st3x * st3x + st3z * st3z
            if (st3 < 2.3f) mask -= exp(-st3 * 1.46f) * 1.28f

            val st4x = (lwx - 19050f) / 1680f
            val st4z = (lwz - 11900f) / 940f
            val st4 = st4x * st4x + st4z * st4z
            if (st4 < 2.2f) mask -= exp(-st4 * 1.50f) * 1.22f
        }

        // E. VALERIA (Tier 8) — Carve Deep Opposing North & South Gulfs for Horizontal Butterfly / Dumbbell Silhouette!
        if (x in (TIER8_MIN_X - 200f)..(TIER8_MAX_X + 200f) && z in (TIER8_MIN_Z - 200f)..(TIER8_MAX_Z + 200f)) {
            val lwx = wx - VALERIA_DX
            val lwz = wz - VALERIA_DZ
            val ngx = (lwx - (-100f)) / 2320f
            val ngz = (lwz - (-16550f)) / 2020f
            val ngD2 = ngx * ngx + ngz * ngz
            if (ngD2 < 2.4f) mask -= exp(-ngD2 * 1.38f) * 1.16f

            val sgx = (lwx - 100f) / 2420f
            val sgz = (lwz - (-9150f)) / 2080f
            val sgD2 = sgx * sgx + sgz * sgz
            if (sgD2 < 2.4f) mask -= exp(-sgD2 * 1.38f) * 1.16f
        }

        // F. SYLVANIA (Tier 9) — Carve 3 Huge Deep Bays separating the 3 Sweeping Sea-Star Arms!
        if (x in (TIER9_MIN_X - 200f)..(TIER9_MAX_X + 200f) && z in (TIER9_MIN_Z - 200f)..(TIER9_MAX_Z + 200f)) {
            val lwx = wx - SYLVANIA_DX
            val lwz = wz - SYLVANIA_DZ
            val sngx = (lwx - 350f) / 2150f
            val sngz = (lwz - 8150f) / 1780f
            val sngD2 = sngx * sngx + sngz * sngz
            if (sngD2 < 2.4f) mask -= exp(-sngD2 * 1.44f) * 1.24f

            val swbx = (lwx - (-4650f)) / 2320f
            val swbz = (lwz - 15700f) / 2080f
            val swbD2 = swbx * swbx + swbz * swbz
            if (swbD2 < 2.4f) mask -= exp(-swbD2 * 1.44f) * 1.24f

            val sebx = (lwx - 5150f) / 2180f
            val sebz = (lwz - 15650f) / 2020f
            val sebD2 = sebx * sebx + sebz * sebz
            if (sebD2 < 2.4f) mask -= exp(-sebD2 * 1.44f) * 1.24f
        }

        // G. AVALON (Tier 10) — Carve Crisp Vertical Irish-Sea Strait separating Boot-Spine & Western Emerald Isle!
        if (x in (TIER10_MIN_X - 200f)..(TIER10_MAX_X + 200f) && z in (TIER10_MIN_Z - 200f)..(TIER10_MAX_Z + 200f)) {
            val lwx = wx - AVALON_DX
            val lwz = wz - AVALON_DZ
            val stx = (lwx - (-22300f)) / 1220f
            val stz = (lwz - (-300f)) / 4600f
            val stD2 = stx * stx + stz * stz
            if (stD2 < 2.6f) mask -= exp(-stD2 * 1.44f) * 1.38f

            val ebx = (lwx - (-15950f)) / 1920f
            val ebz = (lwz - (-1100f)) / 2100f
            val ebD2 = ebx * ebx + ebz * ebz
            if (ebD2 < 2.3f) mask -= exp(-ebD2 * 1.42f) * 1.12f
        }

        // H. ELDORIA (Tier 11) — Carve Wide 360° Inland Sea Moat + Eastern Sea Gate + Raise Bold Royal Central Citadel Island!
        if (x in (TIER11_MIN_X - 200f)..(TIER11_MAX_X + 200f) && z in (TIER11_MIN_Z - 200f)..(TIER11_MAX_Z + 200f)) {
            val exSoft = lerp(x, wx, 0.55f) - ELDORIA_DX
            val ezSoft = lerp(z, wz, 0.55f) - ELDORIA_DZ
            val eix = (exSoft - 21000f) / 3150f
            val eiz = (ezSoft - 0f) / 2500f
            val eiD2 = eix * eix + eiz * eiz
            if (eiD2 < 2.4f) mask -= exp(-eiD2 * 1.38f) * 1.24f

            val ecx = (exSoft - 26000f) / 1850f
            val ecz = (ezSoft - 0f) / 1180f
            val ecD2 = ecx * ecx + ecz * ecz
            if (ecD2 < 2.3f) mask -= exp(-ecD2 * 1.45f) * 1.12f

            val cix = (exSoft - 21000f) / 1720f
            val ciz = (ezSoft - 0f) / 1360f
            val ciD2 = cix * cix + ciz * ciz
            if (ciD2 < 2.4f) {
                val citadelIsland = exp(-ciD2 * 1.32f) * 1.24f + coastDetail * 0.45f - 0.44f
                mask = max(mask, citadelIsland)
            }
        }

        // I. SOUTHERN POLAR — Carve 2 Deep Weddell & Ross Ice Bays between the 3 Antarctic Glacier Tongues!
        if (z > 18600f + POLAR_SOUTH_DZ && abs(x - POLAR_SOUTH_DX) < 12000f) {
            val lwx = wx - POLAR_SOUTH_DX
            val lwz = wz - POLAR_SOUTH_DZ
            val wb1x = (lwx - (-4200f)) / 2050f
            val wb1z = (lwz - 20350f) / 1380f
            val wb1 = wb1x * wb1x + wb1z * wb1z
            if (wb1 < 2.2f) mask -= exp(-wb1 * 1.48f) * 0.96f

            val wb2x = (lwx - 2550f) / 2050f
            val wb2z = (lwz - 20250f) / 1380f
            val wb2 = wb2x * wb2x + wb2z * wb2z
            if (wb2 < 2.2f) mask -= exp(-wb2 * 1.48f) * 0.96f
        }

        // Pure Ignis Stratovolcano footprint: tighten coastline directly around the volcano cone itself
        // with natural volcanic headland ripples and ZERO flat outer lowland apron or companion islets!
        val dxIg = x - IGNIS_X
        val dzIg = z - IGNIS_Z
        if (abs(dxIg) < 1650f && abs(dzIg) < 1650f) {
            val dIg = fastDist(dxIg, dzIg)
            if (dIg < 1650f) {
                val angIg = kotlin.math.atan2(dzIg, dxIg)
                val coastRipple = 1f + sin(angIg * 5f + 0.6f) * 0.045f + cos(angIg * 9f - 0.8f) * 0.025f
                val effR = 780f * coastRipple
                val u = dIg / effR
                val coneField = 1.18f * fastExpNeg(u * u * 1.12f)
                val ignisMask = coneField + coastDetail * 0.42f - 0.44f
                val fade = smoothstep(1180f, 1620f, dIg)
                mask = lerp(ignisMask, min(mask, -0.35f), fade)
            }
        }

        // Carve Pelagia coral atoll central emerald lagoon!
        val dAtoll = fastDist(x - PELAGIA_X, z - PELAGIA_Z)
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
    internal fun aureliaInnerAlpineBelt(x: Float, z: Float): Float {
        val raw = exp(-((z - (-760f)) * (z - (-760f))) / (370f * 370f)) *
            smoothstep(-1350f, -350f, x) * (1f - smoothstep(550f, 1550f, x))
        val valleyClear = smoothstep(-375f, -640f, z)
        return raw * valleyClear
    }

    /**
     * Reusable zero-allocation geomorphology output for the Central Aurelia Alpine Massif:
     * - [height]: added mountain elevation (meters), strictly 0.0 outside [aureliaInnerAlpineBelt]
     * - [arete]: 0..1 knife-edge granite ridge crest intensity
     * - [cirque]: 0..1 concave glacial cirque bowl & snow couloir shelter intensity
     * - [strata]: 0..1 stratified granite cliff ledge band signal
     */
    internal class CentralMountainOut {
        var height: Float = 0f
        var arete: Float = 0f
        var cirque: Float = 0f
        var strata: Float = 0f
        val acScratch: FloatArray = FloatArray(2)
    }

    private val centralMountainScratch = ThreadLocal.withInitial { CentralMountainOut() }

    /** Smoothly blends two heights (soft-max) so adjoining Alpine peaks form natural saddles/cols. */
    private fun smoothMax(a: Float, b: Float, k: Float): Float {
        val h = max(k - abs(a - b), 0f) / k
        return max(a, b) + h * h * k * 0.25f
    }

    /** Distance from (px, pz) to segment (ax, az)-(bx, bz) plus parameter t in 0..1. */
    private fun segDistAndT(px: Float, pz: Float, ax: Float, az: Float, bx: Float, bz: Float): Long {
        val abx = bx - ax
        val abz = bz - az
        val lenSq = (abx * abx + abz * abz).coerceAtLeast(1f)
        val t = (((px - ax) * abx + (pz - az) * abz) / lenSq).coerceIn(0f, 1f)
        val cx = ax + abx * t
        val cz = az + abz * t
        val d = hypot(px - cx, pz - cz)
        return (d.toBits().toLong() shl 32) or (t.toBits().toLong() and 0xFFFFFFFFL)
    }

    /**
     * Evaluates a single glacial-sculpted Alpine pyramidal horn peak with curved radiating arêtes
     * and concave glacial cirque bowls carved between the ridges. 100% NaN-safe across all inputs.
     */
    private fun evalAlpineHornPeak(
        wx: Float, wz: Float,
        px: Float, pz: Float,
        radX: Float, radZ: Float,
        maxH: Float,
        areteCount: Float,
        phase: Float,
        twist: Float,
        outAreteCirque: FloatArray
    ): Float {
        val dx = (wx - px) / radX
        val dz = (wz - pz) / radZ
        val d = hypot(dx, dz)
        if (d >= 1.48f) {
            outAreteCirque[0] = 0f
            outAreteCirque[1] = 0f
            return 0f
        }
        val ang = atan2(dz, dx)
        // Curved radiating knife-edge arêtes (strictly non-negative before pow!)
        val ridgeWave = abs(cos(ang * areteCount * 0.5f + phase + d * twist)).coerceIn(0f, 1f)
        val sharpArete = ridgeWave * sqrt(ridgeWave) // x^1.5, fast and 100% NaN-free
        // Secondary sub-ribs between major arêtes
        val subWave = abs(cos(ang * (areteCount * 1.0f + 1.5f) - phase * 1.3f + d * twist * 1.4f)).coerceIn(0f, 1f)
        // Concave glacial cirque hollows form strictly between arêtes on mid-to-upper flanks
        val cirqueBand = smoothstep(0.12f, 0.36f, d) * (1f - smoothstep(0.72f, 1.18f, d))
        val invArete = (1f - sharpArete).coerceIn(0f, 1f)
        val cirqueBowl = invArete * sqrt(invArete) * cirqueBand

        // Smooth concave alpine profile: crisp continuous pyramidal summit flaring into curved knife-edge arêtes
        val radialDecay = fastExpNeg(d * d * 1.44f) * (1f - smoothstep(0.96f, 1.48f, d))
        val apexSmooth = smoothstep(0.0f, 0.30f, d)
        val hornApex = fastExpNeg(sqrt(d * d + 0.032f) * 1.65f) * 0.165f * (1f - smoothstep(0.85f, 1.35f, d))
        val areteLift = sharpArete * (0.24f * apexSmooth) * radialDecay
        val subRibLift = subWave * 0.050f * smoothstep(0.14f, 0.52f, d) * radialDecay
        val cirqueCarve = cirqueBowl * 0.13f * radialDecay

        val h = maxH * (radialDecay * 0.87f + hornApex + areteLift + subRibLift - cirqueCarve).coerceAtLeast(0f)
        outAreteCirque[0] = (sharpArete * smoothstep(0.04f, 0.24f, d) * radialDecay).coerceIn(0f, 1f)
        outAreteCirque[1] = (cirqueBowl * radialDecay * 1.58f).coerceIn(0f, 1f)
        return h
    }

    /**
     * Sculpted European-Alpine multi-peak central massif strictly bounded inside
     * [aureliaInnerAlpineBelt] (`x in [-1350..1550]`, `z in [-1580..-375]`).
     * Uses organic radiating foothill ridges so there is zero rectangular edge wall, zero NaN
     * cutouts, and exact 0.0 height change outside the belt (preserving locked village, Citadel
     * Wall, buildings, Emerald Lake, and all 4 river headwaters).
     */
    internal fun evalCentralAureliaMountain(
        x: Float, z: Float,
        nMacro: Float, nDetail: Float, ridge: Float,
        belt: Float,
        out: CentralMountainOut
    ): Float {
        if (belt <= 0.0005f) {
            out.height = 0f; out.arete = 0f; out.cirque = 0f; out.strata = 0f
            return 0f
        }
        // Organic geological domain warp so arêtes, valleys, and foothill skirts curve naturally
        val warpEnv = smoothstep(0.02f, 0.22f, belt)
        val warpX = (fbm(x * 0.00145f + 11.7f, z * 0.00145f - 4.3f, 2) - 0.5f) * 135f
        val warpZ = (fbm(x * 0.00145f - 7.9f, z * 0.00145f + 13.1f, 2) - 0.5f) * 105f
        val wx = x + warpX * warpEnv
        val wz = z + warpZ * warpEnv

        val ac = out.acScratch
        var peakH = 0f
        var maxArete = 0f
        var maxCirque = 0f

        // 1. Grand Aurelia Horn (Dominant central Matterhorn-style pyramidal summit)
        run {
            val h = evalAlpineHornPeak(wx, wz, 35f, -895f, 495f, 365f, 272f, 4f, 0.35f, 0.52f, ac)
            peakH = h; maxArete = ac[0]; maxCirque = ac[1]
        }
        // 2. West Glacier Peak (Majestic western alpine summit)
        run {
            val h = evalAlpineHornPeak(wx, wz, -505f, -845f, 440f, 340f, 218f, 3f, 1.15f, -0.48f, ac)
            peakH = smoothMax(peakH, h, 44f)
            if (ac[0] > maxArete) maxArete = ac[0]
            if (ac[1] > maxCirque) maxCirque = ac[1]
        }
        // 3. East Eagle Crag (Sculpted eastern twin summit)
        run {
            val h = evalAlpineHornPeak(wx, wz, 590f, -855f, 440f, 345f, 226f, 4f, -0.45f, 0.45f, ac)
            peakH = smoothMax(peakH, h, 44f)
            if (ac[0] > maxArete) maxArete = ac[0]
            if (ac[1] > maxCirque) maxCirque = ac[1]
        }
        // 4. North Crown Ridge Peak (Northern alpine shoulder)
        run {
            val h = evalAlpineHornPeak(wx, wz, -175f, -1085f, 360f, 275f, 186f, 3f, 2.05f, 0.38f, ac)
            peakH = smoothMax(peakH, h, 38f)
            if (ac[0] > maxArete) maxArete = ac[0]
            if (ac[1] > maxCirque) maxCirque = ac[1]
        }
        // 5. Organic Radiating Foothill Spurs (break up perimeter into natural green-forested mountain ridges!)
        run {
            val hSw = evalAlpineHornPeak(wx, wz, -285f, -650f, 285f, 205f, 108f, 3f, 0.80f, -0.28f, ac)
            peakH = smoothMax(peakH, hSw, 34f)
            maxArete = max(maxArete, ac[0] * 0.65f)
            val hSe = evalAlpineHornPeak(wx, wz, 335f, -660f, 290f, 205f, 112f, 3f, -0.90f, 0.28f, ac)
            peakH = smoothMax(peakH, hSe, 34f)
            maxArete = max(maxArete, ac[0] * 0.65f)
            val hFarW = evalAlpineHornPeak(wx, wz, -815f, -775f, 305f, 245f, 122f, 3f, 0.45f, 0.26f, ac)
            peakH = smoothMax(peakH, hFarW, 36f)
            val hFarE = evalAlpineHornPeak(wx, wz, 905f, -795f, 305f, 245f, 126f, 3f, -0.55f, -0.26f, ac)
            peakH = smoothMax(peakH, hFarE, 36f)
            val hNe = evalAlpineHornPeak(wx, wz, 245f, -1065f, 300f, 235f, 138f, 3f, 1.40f, -0.32f, ac)
            peakH = smoothMax(peakH, hNe, 36f)
        }

        // 6. High Alpine Connecting Spine Cols (100% NaN-safe concave ridge saddles linking the peaks!)
        fun addColSpine(ax: Float, az: Float, bx: Float, bz: Float, halfW: Float, crestH: Float, dipFrac: Float) {
            val packed = segDistAndT(wx, wz, ax, az, bx, bz)
            val dist = Float.fromBits((packed ushr 32).toInt())
            if (dist >= halfW * 1.9f) return
            val t = Float.fromBits((packed and 0xFFFFFFFFL).toInt()).coerceIn(0f, 1f)
            // CRITICAL: sin(1.0f * PI.toFloat()) is slightly negative (-8.7e-8f) due to Float PI rounding;
            // clamp >= 0f and use st * sqrt(st) so saddleProfile is strictly finite & NaN-free everywhere!
            val st = sin(t * PI.toFloat()).coerceIn(0f, 1f)
            val saddleProfile = 1f - dipFrac * (st * sqrt(st))
            val u = dist / halfW
            val ridgeCross = fastExpNeg(u * u * 1.65f) * (1f - smoothstep(1.15f, 1.9f, u))
            val colH = crestH * saddleProfile * ridgeCross
            peakH = smoothMax(peakH, colH, 38f)
            maxArete = max(maxArete, (1f - smoothstep(0f, 0.55f, u)) * ridgeCross * 0.80f)
        }
        addColSpine(-505f, -845f, 35f, -895f, 195f, 162f, 0.24f)
        addColSpine(35f, -895f, 590f, -855f, 195f, 168f, 0.24f)
        addColSpine(35f, -895f, -175f, -1085f, 175f, 150f, 0.22f)
        addColSpine(-505f, -845f, -815f, -775f, 155f, 112f, 0.26f)
        addColSpine(590f, -855f, 905f, -795f, 155f, 116f, 0.26f)

        // 7. Dendritic Alpine Erosion Ribs, Avalanche Couloirs & Subtle Granite Strata
        val fineRidge = ridgedFbm(wx * 0.0024f - 3.1f, wz * 0.0024f + 5.7f, 3).coerceIn(0f, 1f)
        val microCrag = ridgedFbm(wx * 0.0052f + 8.4f, wz * 0.0052f - 2.6f, 2).coerceIn(0f, 1f)
        val slopeMidBand = smoothstep(42f, 125f, peakH) * (1f - smoothstep(220f, 290f, peakH) * 0.35f)
        val invFine = (1f - fineRidge).coerceIn(0f, 1f)
        val couloirCut = invFine * invFine * slopeMidBand
        val ribBoost = (ridge * 0.52f + fineRidge * 0.32f + microCrag * 0.16f - 0.44f) *
            (14f + 0.10f * peakH)
        val strataWave = sin(peakH * 0.085f + nMacro * 3.6f + nDetail * 1.3f)
        val strataStep = strataWave * 2.2f * smoothstep(80f, 175f, peakH)

        // Smooth natural valley skirt — NO rectangular pedestal wall!
        // Multiply by organic perimeter taper inside belt so foothills feather seamlessly into the plains
        val beltSmooth = smoothstep(0.0f, 0.26f, belt)
        val rawSculpted = (peakH + ribBoost - couloirCut * 14f + strataStep).coerceAtLeast(0f)
        var sculptedH = rawSculpted * beltSmooth

        // Smoothly preserve all 4 cardinal river headwater springs on the perimeter (zero abrupt cliffs)
        val gentleSpringH = belt * (0.35f + 0.55f * ridge) * 180f
        var riverSpringBlend = 0f
        fun checkRiverSpring(sx: Float, sz: Float) {
            val dSq = (x - sx) * (x - sx) + (z - sz) * (z - sz)
            if (dSq < 250f * 250f) {
                val b = 1f - smoothstep(65f, 250f, sqrt(dSq))
                if (b > riverSpringBlend) riverSpringBlend = b
            }
        }
        checkRiverSpring(180f, -1320f)   // North River headwater
        checkRiverSpring(1350f, -880f)   // East River headwater
        checkRiverSpring(660f, -455f)    // South River headwater
        checkRiverSpring(-1150f, -810f)  // West River headwater
        if (riverSpringBlend > 0.001f) {
            sculptedH = lerp(sculptedH, gentleSpringH, riverSpringBlend)
        }

        // Strict outer envelope & NaN-free guarantee
        val finalH = if (sculptedH.isFinite()) (sculptedH * smoothstep(0.0f, 0.08f, belt)).coerceAtLeast(0f) else 0f
        out.height = finalH
        out.arete = (maxArete * 0.72f + fineRidge * 0.28f * smoothstep(75f, 195f, finalH)).coerceIn(0f, 1f)
        out.cirque = max(maxCirque, couloirCut * 0.90f).coerceIn(0f, 1f)
        out.strata = (strataWave * 0.5f + 0.5f).coerceIn(0f, 1f)
        return finalH
    }

    internal fun evalCentralAureliaMountainHeight(
        x: Float, z: Float,
        nMacro: Float, nDetail: Float, ridge: Float,
        belt: Float
    ): Float {
        if (belt <= 0.0005f) return 0f
        val out = centralMountainScratch.get()!!
        return evalCentralAureliaMountain(x, z, nMacro, nDetail, ridge, belt, out)
    }

    /**
     * Returns true if (x, z) lies anywhere on the central alpine mountain massif of the main
     * continent (Aurelia), including its slopes and foothill skirt.
     * Keeps the central mountain clear of settlements, roads, towns, rivers, mines, quarries,
     * and generic lowland forest props (dedicated alpine timberline conifers and granite crags
     * are placed exclusively by [WorldCentralMountainBuilder]).
     */
    fun isOnCentralAureliaMountain(x: Float, z: Float, margin: Float = 0f): Boolean {
        if (!hasLockedCentralVillage) return false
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
        if (hasLockedCentralVillage && distOutsideVillage <= 0.01f) return -0.06f

        val mask = continentMask(x, z)
        if (mask <= 0f) return -(mask * -195f).coerceIn(1.5f, 160f)
        val nMacro = fbm(x * 0.00075f + 2.3f, z * 0.00075f - 6.1f, 4)
        val nDetail = fbm(x * 0.0032f - 5.4f, z * 0.0032f + 9.2f, 3)
        val ridge = ridgedFbm(x * 0.0011f + 4.2f, z * 0.0011f - 3.3f, 4)
        val inland = smoothstep(0.0f, 0.42f, mask)
        var elev = mask * 76f + inland * nMacro * 55f + inland * (nDetail - 0.5f) * 18f
        val alpineBeltAurelia = aureliaInnerAlpineBelt(x, z)
        if (alpineBeltAurelia > 0.0005f) {
            elev += inland * evalCentralAureliaMountainHeight(x, z, nMacro, nDetail, ridge, alpineBeltAurelia)
        }
        if (hasLockedCentralVillage && distOutsideVillage < 360f) {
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

        if (isDonutContinentMode) {
            val dnAlpine = DonutContinentSpec.outerAlpineBelt(x, z) * (0.45f + 0.85f * ridge)
            elev += inland * dnAlpine * 340f
            return elev
        }
        if (isFourContinentsMode) {
            val fcAlpine = FourContinentsSpec.outerAlpineBelt(x, z) * (0.45f + 0.85f * ridge)
            elev += inland * fcAlpine * 340f
            return elev
        }
        if (isCentralSeaMode) {
            val csAlpine = CentralSeaSpec.outerAlpineBelt(x, z) * (0.45f + 0.85f * ridge)
            elev += inland * csAlpine * 340f
            return elev
        }
        if (abs(x) < 6600f && abs(z) < 5400f) {
            val alpineInner = aureliaInnerAlpineBelt(x, z)
            val northRiverPass = 1f - 0.90f * exp(-((x - (-180f)) * (x - (-180f))) / (1150f * 1150f))
            val alpineOuter = exp(-((z - (-3450f)) * (z - (-3450f))) / (520f * 520f)) *
                smoothstep(-3400f, -1800f, x) * (1f - smoothstep(1800f, 3400f, x)) * northRiverPass
            val centralAdd = if (alpineInner > 0.0005f) {
                evalCentralAureliaMountainHeight(x, z, nMacro, nDetail, ridge, alpineInner)
            } else 0f
            val outerAdd = alpineOuter * 0.92f * (0.45f + 0.85f * ridge) * 360f
            elev += inland * max(centralAdd, outerAdd)
            return elev
        }

        if (isRealEarthMode) {
            val eaAlpine = RealEarthSpec.outerAlpineBelt(x, z) * (0.48f + 0.82f * ridge)
            elev += inland * eaAlpine * 365f
            return elev
        }
        if (isSupercontinentMode) {
            val scAlpine = SupercontinentSpec.outerAlpineBelt(x, z) * (0.45f + 0.85f * ridge)
            elev += inland * scAlpine * 340f
            return elev
        }

        val inNordheim = smoothBoxMask(x, z, TIER4_MIN_X, TIER4_MAX_X, TIER4_MIN_Z, TIER4_MAX_Z)
        val inSolaris = smoothBoxMask(x, z, TIER5_MIN_X, TIER5_MAX_X, TIER5_MIN_Z, TIER5_MAX_Z)
        val inSaharania = smoothBoxMask(x, z, TIER6_MIN_X, TIER6_MAX_X, TIER6_MIN_Z, TIER6_MAX_Z)
        val inVerdantia = smoothBoxMask(x, z, TIER7_MIN_X, TIER7_MAX_X, TIER7_MIN_Z, TIER7_MAX_Z)
        val polarSouth = smoothstep(19000f + POLAR_SOUTH_DZ, 21200f + POLAR_SOUTH_DZ, z) *
            (1f - smoothstep(9400f, 12800f, abs(x - POLAR_SOUTH_DX)))

        // Aurelia-identical temperate alpine mountain belts shifted with each of the 4 unique sister continents
        val vxL = x - VALERIA_DX; val vzL = z - VALERIA_DZ
        val sxL = x - SYLVANIA_DX; val szL = z - SYLVANIA_DZ
        val axL = x - AVALON_DX; val azL = z - AVALON_DZ
        val exL = x - ELDORIA_DX; val ezL = z - ELDORIA_DZ
        val alpineValeria = exp(-((vzL - (-15200f)) * (vzL - (-15200f))) / (480f * 480f)) *
            smoothstep(2400f, 3400f, abs(vxL)) * (1f - smoothstep(5000f, 6200f, abs(vxL)))
        val alpineSylvania = exp(-((szL - 13600f) * (szL - 13600f)) / (460f * 460f)) *
            smoothstep(-2000f, -700f, sxL) * (1f - smoothstep(900f, 2200f, sxL))
        val alpineAvalon = exp(-((axL - (-19200f)) * (axL - (-19200f))) / (520f * 520f)) *
            smoothstep(-3600f, -2200f, azL) * (1f - smoothstep(-200f, 1000f, azL))
        val alpineEldoria = exp(-((exL - 15950f) * (exL - 15950f)) / (520f * 520f)) *
            smoothstep(-2200f, -800f, ezL) * (1f - smoothstep(800f, 2200f, ezL))
        val sisterAlpine = max(max(alpineValeria, alpineSylvania), max(alpineAvalon, alpineEldoria)) * (0.45f + 0.85f * ridge)

        val alpineBeltSouth = polarSouth * smoothstep(0.30f, 0.72f, ridge)
        val mountainFactor = max(sisterAlpine * 0.90f, alpineBeltSouth * 0.90f)
        elev += inland * mountainFactor * 340f

        if (inSolaris > 0.05f) {
            // Solaris is completely mountain-free: smooth, gentle sunlit red-earth plains
            val flatPlain = mask * 26f + inland * nMacro * 14f + inland * (nDetail - 0.5f) * 5f
            elev = lerp(elev, flatPlain, inSolaris)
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

    private val sampleTerrainTls = object : ThreadLocal<TerrainSampleOut>() {
        override fun initialValue(): TerrainSampleOut = TerrainSampleOut()
    }

    // Hoisted constant lava river tables so sampleTerrainInto remains 100% allocation-free across ~200k+ volcano vertices
    private val CONE_RIVER_ANGS = floatArrayOf(0.08f, -2.22f, 2.18f)
    private val CONE_RIVER_MAX_R = floatArrayOf(0.75f, 0.66f, 0.62f)
    private val IGNIS_RV_ANG = floatArrayOf(2.15f, -2.32f, -1.15f, 1.32f)
    private val IGNIS_RV_R0  = floatArrayOf(116f,  230f,   145f,   205f)
    private val IGNIS_RV_R1  = floatArrayOf(730f,  620f,   510f,   550f)
    private val IGNIS_RV_W0  = floatArrayOf(30f,   21f,    19f,    17f)
    private val IGNIS_RV_W1  = floatArrayOf(15f,   12f,    11f,    10f)

    /**
     * Samples complete 3D terrain elevation, biome classification, linear-ready surface color,
     * roughness, lava glow, and water depth at any world coordinate (x, z).
     */
    fun sampleTerrain(x: Float, z: Float): TerrainSample {
        val out = sampleTerrainTls.get()!!
        sampleTerrainInto(x, z, out)
        return out.toTerrainSample()
    }

    /**
     * Zero-allocation terrain sampler for tight terrain-grid and atlas pixel generation loops.
     * Produces 100% identical values to [sampleTerrain] without allocating per-vertex objects.
     */
    fun sampleTerrainInto(x: Float, z: Float, out: TerrainSampleOut) {
        // 0. Exact seamless valley cradle for the untouched Anno 1800 village (144 x 124) — immediate early-out!
        // In CENTRAL_SEA & FOUR_CONTINENTS modes (0, 0) is open ocean — never emit a village island plateau there!
        val dxV = max(0f, abs(x) - VILLAGE_HALF_W)
        val dzV = max(0f, abs(z) - VILLAGE_HALF_D)
        val distOutsideVillage = fastDist(dxV, dzV)
        if (hasLockedCentralVillage && distOutsideVillage <= 0.01f) {
            out.set(
                height = -0.06f,
                biome = WorldBiome.TEMPERATE_PLAINS,
                r = 0.337f, g = 0.404f, b = 0.200f,
                roughness = 0.88f, lavaGlow = 0f, waterDepth = 0f
            )
            return
        }

        val mask = continentMask(x, z)

        // ---------------- UNDERWATER / OCEAN (fast early-out skips 11 FBM octaves + continent math!) ----------------
        if (mask <= 0f) {
            val depth = (-mask * 195f).coerceIn(1.5f, 160f)
            val isShallow = depth < 24f
            if (isShallow) {
                val islShallow = findUninhabitedIslandAt(x, z)
                val isIslCoral = islShallow != null && (
                    islShallow.biome == UninhabitedIslandBiome.CORAL_ATOLL ||
                        islShallow.biome == UninhabitedIslandBiome.TROPICAL_JUNGLE ||
                        islShallow.biome == UninhabitedIslandBiome.MANGROVE_LAGOON
                    )
                val isTropical = !isTemperateUnifiedStyle && (isIslCoral ||
                    (x in (TIER7_MIN_X - 1000f)..(TIER7_MAX_X + 1000f) && z in (TIER7_MIN_Z - 1000f)..(TIER7_MAX_Z + 1000f)) ||
                    (fastDist(x - PELAGIA_X, z - PELAGIA_Z) < 2200f))
                if (isTropical) {
                    val t = (depth / 24f).coerceIn(0f, 1f)
                    val reefRipple = fbm(x * 0.0032f - 5.4f, z * 0.0032f + 9.2f, 3) * 0.14f
                    out.set(
                        height = -depth,
                        biome = WorldBiome.CORAL_REEF,
                        r = lerp(0.24f, 0.07f, t) + reefRipple * 0.35f,
                        g = lerp(0.76f, 0.36f, t) + reefRipple * 0.45f,
                        b = lerp(0.70f, 0.46f, t) + reefRipple * 0.25f,
                        roughness = 0.55f,
                        lavaGlow = 0f,
                        waterDepth = depth
                    )
                    return
                }
            }
            val t = (depth / 120f).coerceIn(0f, 1f)
            out.set(
                height = -depth,
                biome = if (depth < 22f) WorldBiome.CORAL_REEF else WorldBiome.DEEP_OCEAN,
                r = lerp(0.11f, 0.03f, t),
                g = lerp(0.32f, 0.09f, t),
                b = lerp(0.42f, 0.20f, t),
                roughness = 0.45f,
                lavaGlow = 0f,
                waterDepth = depth
            )
            return
        }

        val nMacro = fbm(x * 0.00075f + 2.3f, z * 0.00075f - 6.1f, 4)
        val nDetail = fbm(x * 0.0032f - 5.4f, z * 0.0032f + 9.2f, 3)
        val ridge = ridgedFbm(x * 0.0011f + 4.2f, z * 0.0011f - 3.3f, 4)

        // Check special uninhabited islands ("무인도") FIRST — distinct elevations, colors & biomes!
        val uninhabitedIsl = if (abs(x) > 6200f || abs(z) > 5000f) findUninhabitedIslandAt(x, z) else null
        if (uninhabitedIsl != null) {
            val inlandIsl = smoothstep(0.0f, 0.36f, mask)
            val dCenter = fastDist(x - uninhabitedIsl.cx, z - uninhabitedIsl.cz)
            val normR = (dCenter / uninhabitedIsl.radius).coerceIn(0f, 1.5f)
            when (uninhabitedIsl.biome) {
                UninhabitedIslandBiome.VOLCANIC_CALDERA -> {
                    val dxI = x - uninhabitedIsl.cx
                    val dzI = z - uninhabitedIsl.cz
                    val lxI = dxI * uninhabitedIsl.cosR + dzI * uninhabitedIsl.sinR
                    val lzI = -dxI * uninhabitedIsl.sinR + dzI * uninhabitedIsl.cosR
                    val angI = kotlin.math.atan2(lzI, lxI)
                    val barrancoWarp = (nDetail - 0.5f) * 1.30f + (nMacro - 0.5f) * 0.72f
                    val barrancoRaw = abs(sin(angI * 5.0f + barrancoWarp))
                    val barrancoFine = abs(sin(angI * 12.0f - barrancoWarp * 1.35f + normR * 4.5f))
                    val barrancoRib = barrancoRaw.pow(1.48f) * 0.72f + barrancoFine.pow(1.75f) * 0.28f
                    val barrancoGully = (1f - barrancoRaw).pow(2.35f) * 0.75f + (1f - barrancoFine).pow(2.5f) * 0.25f

                    var elevI = mask * 74f + inlandIsl * (64f + ridge * 92f)
                    var lavaG = 0f
                    var sulfurT = 0f
                    var scoriaT = 0f
                    var silicaT = 0f
                    var channelCarve = 0f

                    if (uninhabitedIsl.shape == UninhabitedIslandShape.DOME_PEAK_ISLE) {
                        // Hyper-Detailed Concave Stratovolcano Cone (Mt. Etna / Sakurajima / Arenal)
                        val rCone = (normR / 0.88f).coerceIn(0f, 1.5f)
                        val skirtT = (1f - rCone).coerceAtLeast(0f)
                        val concaveH = skirtT.pow(1.60f) * 378f
                        val rimJagged = (sin(angI * 3.0f + 0.6f) * 17f + cos(angI * 7.0f - 0.4f) * 11f + sin(angI * 13.0f + 1.2f) * 6.5f + (ridge - 0.5f) * 34f) * smoothstep(0.08f, 0.30f, normR)
                        val radialRelief = (barrancoRib * 34f - barrancoGully * 22f) * smoothstep(0.13f, 0.32f, normR) * (1f - smoothstep(0.62f, 0.88f, normR))
                        // Breached spillway notch on the primary lava outflow (local ang ≈ 0.08)
                        var brDa = angI - 0.08f
                        while (brDa > PI.toFloat()) brDa -= (PI * 2.0).toFloat()
                        while (brDa < -PI.toFloat()) brDa += (PI * 2.0).toFloat()
                        val breachCut = exp(-(brDa * brDa) / 0.09f) * smoothstep(0.12f, 0.18f, normR) * (1f - smoothstep(0.20f, 0.36f, normR)) * 38f
                        var coneElev = concaveH + rimJagged * skirtT + radialRelief - breachCut + ridge * 30f * skirtT

                        // 3 Sinuous Branching Molten Lava Rivers pouring down the 3 volcanic ridge chutes!
                        if (uninhabitedIsl.hasActiveLava && normR in 0.11f..0.76f) {
                            val riverAngs = CONE_RIVER_ANGS
                            val riverMaxR = CONE_RIVER_MAX_R
                            for (ri in riverAngs.indices) {
                                val rEnd = riverMaxR[ri]
                                if (normR > rEnd) continue
                                val meander = sin(normR * 18.5f + ri * 2.1f) * 0.14f + (nDetail - 0.5f) * 0.14f
                                var dA = angI - (riverAngs[ri] + meander)
                                while (dA > PI.toFloat()) dA -= (PI * 2.0).toFloat()
                                while (dA < -PI.toFloat()) dA += (PI * 2.0).toFloat()
                                var arcDist = abs(dA) * max(normR, 0.15f)
                                // Primary river forks near lower flank
                                if (ri == 0 && normR > 0.38f) {
                                    val fk = smoothstep(0.38f, 0.62f, normR)
                                    var dA2 = angI - (riverAngs[0] + meander - 0.28f * fk)
                                    while (dA2 > PI.toFloat()) dA2 -= (PI * 2.0).toFloat()
                                    while (dA2 < -PI.toFloat()) dA2 += (PI * 2.0).toFloat()
                                    arcDist = min(arcDist, abs(dA2) * normR)
                                }
                                val halfW = lerp(0.042f, 0.020f, (normR - 0.11f) / (rEnd - 0.11f))
                                if (arcDist < halfW * 2.6f) {
                                    val core = 1f - smoothstep(halfW * 0.30f, halfW, arcDist)
                                    val levee = smoothstep(halfW * 0.72f, halfW * 1.24f, arcDist) * (1f - smoothstep(halfW * 1.24f, halfW * 2.25f, arcDist))
                                    val heatHalo = (1f - smoothstep(halfW * 0.85f, halfW * 2.4f, arcDist)) * 0.12f
                                    val lenFade = (1f - smoothstep(rEnd - 0.14f, rEnd, normR)) * smoothstep(0.10f, 0.17f, normR)
                                    lavaG = max(lavaG, max(core * lerp(0.97f, 0.62f, normR / rEnd), heatHalo) * lenFade)
                                    channelCarve = max(channelCarve, core * lenFade * 14f)
                                    coneElev += levee * lenFade * 7.2f
                                }
                            }
                        }

                        // Deep Double-Terraced Inner Caldera Amphitheater + Churning Magma Lake + Central Spatter Vent!
                        val rimR = 0.175f + sin(angI * 3f + 0.5f) * 0.013f + cos(angI * 7f) * 0.006f
                        if (normR < rimR) {
                            val cT = (1f - normR / rimR).coerceIn(0f, 1f)
                            val benchStep = smoothstep(0.0f, 0.32f, cT) * 96f + smoothstep(0.36f, 0.64f, cT) * 42f
                            coneElev -= benchStep
                            if (uninhabitedIsl.hasActiveLava) {
                                val lakeT = smoothstep(0.42f, 0.66f, cT)
                                // Ambient magma bounce glow warming the steep inner caldera cliffs!
                                val cliffGlow = smoothstep(0.05f, 0.44f, cT) * (0.09f + 0.07f * nDetail)
                                lavaG = max(lavaG, max(lakeT * (0.88f + 0.12f * nDetail), cliffGlow))
                                if (normR < 0.046f) {
                                    val spT = 1f - normR / 0.046f
                                    coneElev += spT * spT * 24f
                                    lavaG = max(lavaG, 0.99f)
                                }
                            }
                            sulfurT = max(sulfurT, smoothstep(0.04f, 0.34f, cT) * (1f - smoothstep(0.34f, 0.58f, cT)) * smoothstep(0.36f, 0.72f, nDetail))
                            silicaT = max(silicaT, smoothstep(0.10f, 0.38f, cT) * (1f - smoothstep(0.38f, 0.60f, cT)) * smoothstep(0.55f, 0.82f, nMacro))
                        } else if (normR < rimR + 0.10f) {
                            sulfurT = max(sulfurT, (1f - smoothstep(rimR, rimR + 0.10f, normR)) * smoothstep(0.42f, 0.76f, nDetail))
                            silicaT = max(silicaT, (1f - smoothstep(rimR, rimR + 0.08f, normR)) * smoothstep(0.56f, 0.82f, nMacro))
                        }
                        coneElev -= channelCarve
                        elevI = max(elevI, coneElev)
                        scoriaT = smoothstep(0.38f, 0.78f, sin(elevI * 0.082f + nDetail * 3.1f) * 0.5f + 0.5f) * smoothstep(0.12f, 0.52f, skirtT)
                    } else {
                        // HORSESHOE_CALDERA: Santorini / Krakatoa collapsed volcanic amphitheater with terraced inner lava cascades!
                        val cliffBand = exp(-((normR - 0.54f) / 0.21f).let { it * it } * 1.35f)
                        val jagged = (barrancoRib * 36f - barrancoGully * 20f + ridge * 68f) * cliffBand
                        val strataStep = sin(normR * 28f + nDetail * 2.2f) * 6.5f * cliffBand
                        elevI = max(elevI, mask * 98f + cliffBand * 184f + jagged + strataStep)
                        if (uninhabitedIsl.hasActiveLava && normR in 0.25f..0.62f && mask > 0.12f) {
                            val shelfGlow = smoothstep(0.46f, 0.27f, normR) * 0.92f
                            val cascadeAng = abs(sin(angI * 3.5f + nDetail * 1.4f))
                            val cascades = smoothstep(0.82f, 0.96f, cascadeAng) * smoothstep(0.60f, 0.32f, normR) * 0.88f
                            val cliffBounce = smoothstep(0.58f, 0.36f, normR) * 0.09f
                            lavaG = max(max(shelfGlow, cascades), cliffBounce)
                            sulfurT = smoothstep(0.42f, 0.55f, normR) * (1f - smoothstep(0.55f, 0.68f, normR)) * smoothstep(0.40f, 0.74f, nDetail)
                            silicaT = smoothstep(0.45f, 0.57f, normR) * (1f - smoothstep(0.57f, 0.68f, normR)) * smoothstep(0.55f, 0.82f, nMacro)
                        }
                        scoriaT = smoothstep(0.40f, 0.80f, sin(elevI * 0.088f + nMacro * 3.4f) * 0.5f + 0.5f) * cliffBand
                    }

                    // Realistic Volcanic Surface Stratification: Wet Black Sand -> Lichen -> Basalt -> Red Scoria -> Silica -> Sulfur -> Magma
                    val blackSandT = 1f - smoothstep(1.5f, 16f, elevI)
                    val coastMossT = smoothstep(12f, 36f, elevI) * (1f - smoothstep(42f, 94f, elevI)) * smoothstep(0.46f, 0.74f, nMacro) * (1f - lavaG)
                    val tuffStrata = smoothstep(0.52f, 0.86f, sin(elevI * 0.16f + nDetail * 2.4f) * 0.5f + 0.5f) * (1f - blackSandT) * (1f - lavaG)
                    var vR = lerp(0.145f, 0.085f, blackSandT) + (nDetail - 0.5f) * 0.055f
                    var vG = lerp(0.138f, 0.086f, blackSandT) + (nDetail - 0.5f) * 0.045f
                    var vB = lerp(0.142f, 0.094f, blackSandT) + (nDetail - 0.5f) * 0.045f
                    // Pale pyroclastic ash-tuff strata layers
                    vR = lerp(vR, 0.25f, tuffStrata * 0.36f)
                    vG = lerp(vG, 0.23f, tuffStrata * 0.36f)
                    vB = lerp(vB, 0.21f, tuffStrata * 0.36f)
                    // Oxidized rust-red scoria & iron-rich hematite bands
                    vR = lerp(vR, 0.40f + nDetail * 0.07f, scoriaT * 0.64f)
                    vG = lerp(vG, 0.15f + nDetail * 0.04f, scoriaT * 0.64f)
                    vB = lerp(vB, 0.10f + nDetail * 0.03f, scoriaT * 0.64f)
                    // Pioneer coastal volcanic olive-bronze moss on sheltered lower skirts
                    vR = lerp(vR, 0.24f, coastMossT * 0.65f)
                    vG = lerp(vG, 0.29f, coastMossT * 0.65f)
                    vB = lerp(vB, 0.13f, coastMossT * 0.65f)
                    // Hydrothermal bleached silica/gypsum crust around upper vents
                    vR = lerp(vR, 0.66f, silicaT * 0.52f)
                    vG = lerp(vG, 0.63f, silicaT * 0.52f)
                    vB = lerp(vB, 0.55f, silicaT * 0.52f)
                    // Vivid crystalline sulfur-yellow fumarole mineral crust near crater vents
                    vR = lerp(vR, 0.86f, sulfurT * 0.82f)
                    vG = lerp(vG, 0.78f, sulfurT * 0.82f)
                    vB = lerp(vB, 0.18f, sulfurT * 0.82f)

                    out.set(
                        height = elevI,
                        biome = WorldBiome.VOLCANO_CALDERA,
                        r = lerp(vR, 0.98f, lavaG),
                        g = lerp(vG, 0.42f, lavaG),
                        b = lerp(vB, 0.08f, lavaG),
                        roughness = lerp(lerp(0.88f, 0.36f, blackSandT), 0.24f, lavaG),
                        lavaGlow = lavaG,
                        waterDepth = 0f,
                        rockWeight = lerp(0.95f, 0.34f, max(blackSandT * 0.6f, lavaG * 0.65f)),
                        sandSnowWeight = blackSandT * 0.45f
                    )
                    return
                }
                UninhabitedIslandBiome.CORAL_ATOLL -> {
                    val elevI = 3.5f + mask * 26f + inlandIsl * nDetail * 10f
                    val palmT = smoothstep(0.20f, 0.44f, mask)
                    out.set(
                        height = elevI,
                        biome = if (palmT > 0.55f) WorldBiome.TROPICAL_RAINFOREST else WorldBiome.SANDY_BEACH,
                        r = lerp(0.92f, 0.32f, palmT * 0.75f) + (nDetail - 0.5f) * 0.04f,
                        g = lerp(0.87f, 0.56f, palmT * 0.75f) + (nDetail - 0.5f) * 0.04f,
                        b = lerp(0.70f, 0.26f, palmT * 0.75f) + (nDetail - 0.5f) * 0.03f,
                        roughness = 0.78f, lavaGlow = 0f, waterDepth = 0f,
                        rockWeight = 0.04f,
                        sandSnowWeight = lerp(0.94f, 0.18f, palmT)
                    )
                    return
                }
                UninhabitedIslandBiome.TROPICAL_JUNGLE -> {
                    val elevI = mask * 68f + inlandIsl * (nMacro * 58f + ridge * 62f)
                    val beachT = 1f - smoothstep(0.04f, 0.16f, mask)
                    out.set(
                        height = elevI,
                        biome = if (beachT > 0.5f) WorldBiome.SANDY_BEACH else WorldBiome.TROPICAL_RAINFOREST,
                        r = lerp(0.15f + nDetail * 0.07f, 0.86f, beachT),
                        g = lerp(0.45f + nDetail * 0.09f, 0.78f, beachT),
                        b = lerp(0.16f + nDetail * 0.05f, 0.55f, beachT),
                        roughness = 0.84f, lavaGlow = 0f, waterDepth = 0f,
                        rockWeight = lerp(0.14f, 0.05f, beachT),
                        sandSnowWeight = beachT * 0.90f
                    )
                    return
                }
                UninhabitedIslandBiome.GOLDEN_DUNE -> {
                    val duneW = sin(x * 0.015f + z * 0.010f + nDetail * 3.4f) * 0.5f + 0.5f
                    val crest = 1f - abs(duneW * 2f - 1f)
                    val elevI = 4.5f + mask * 34f + inlandIsl * (crest * 34f + nMacro * 24f)
                    out.set(
                        height = elevI,
                        biome = WorldBiome.DESERT_DUNES,
                        r = 0.88f + (crest - 0.5f) * 0.07f + (nDetail - 0.5f) * 0.04f,
                        g = 0.74f + (crest - 0.5f) * 0.06f + (nDetail - 0.5f) * 0.04f,
                        b = 0.44f + (crest - 0.5f) * 0.05f,
                        roughness = 0.80f, lavaGlow = 0f, waterDepth = 0f,
                        rockWeight = 0.05f, sandSnowWeight = 0.94f
                    )
                    return
                }
                UninhabitedIslandBiome.RED_MESA -> {
                    val rawH = mask * 95f + inlandIsl * (nMacro * 68f + 35f)
                    val stepH = floor(rawH / 26f) * 26f + 16f
                    val elevI = lerp(rawH, stepH, 0.76f)
                    val strata = sin(elevI * 0.22f) * 0.5f + 0.5f
                    out.set(
                        height = elevI,
                        biome = WorldBiome.CANYON_MESA,
                        r = lerp(0.62f, 0.82f, strata) + (nDetail - 0.5f) * 0.05f,
                        g = lerp(0.30f, 0.45f, strata) + (nDetail - 0.5f) * 0.04f,
                        b = lerp(0.18f, 0.27f, strata) + (nDetail - 0.5f) * 0.03f,
                        roughness = 0.86f, lavaGlow = 0f, waterDepth = 0f,
                        rockWeight = 0.92f, sandSnowWeight = 0.08f
                    )
                    return
                }
                UninhabitedIslandBiome.ARCTIC_GLACIER -> {
                    val elevI = mask * 76f + inlandIsl * (ridge * 128f + nMacro * 42f)
                    val iceT = smoothstep(0.08f, 0.42f, mask)
                    out.set(
                        height = elevI,
                        biome = WorldBiome.GLACIER_ICE,
                        r = lerp(0.68f, 0.91f, iceT) + (nDetail - 0.5f) * 0.04f,
                        g = lerp(0.80f, 0.95f, iceT) + (nDetail - 0.5f) * 0.04f,
                        b = lerp(0.86f, 0.98f, iceT) + (nDetail - 0.5f) * 0.03f,
                        roughness = 0.40f, lavaGlow = 0f, waterDepth = 0f,
                        rockWeight = (1f - iceT) * 0.35f,
                        sandSnowWeight = 0.72f + iceT * 0.28f
                    )
                    return
                }
                UninhabitedIslandBiome.EMERALD_FJORD_CLIFF -> {
                    val elevI = mask * 84f + inlandIsl * (ridge * 112f + nMacro * 46f)
                    val cliffT = smoothstep(0.05f, 0.22f, mask)
                    val peakRock = smoothstep(108f, 158f, elevI)
                    out.set(
                        height = elevI,
                        biome = if (cliffT < 0.45f) WorldBiome.COASTAL_CLIFF else WorldBiome.BOREAL_TAIGA,
                        r = lerp(0.36f, lerp(0.20f, 0.42f, peakRock), cliffT) + (nDetail - 0.5f) * 0.06f,
                        g = lerp(0.38f, lerp(0.38f, 0.43f, peakRock), cliffT) + (nDetail - 0.5f) * 0.06f,
                        b = lerp(0.36f, lerp(0.24f, 0.40f, peakRock), cliffT) + (nDetail - 0.5f) * 0.05f,
                        roughness = 0.88f, lavaGlow = 0f, waterDepth = 0f,
                        rockWeight = lerp(0.88f, 0.28f + peakRock * 0.62f, cliffT),
                        sandSnowWeight = 0.04f
                    )
                    return
                }
                UninhabitedIslandBiome.WILDFLOWER_SANCTUARY -> {
                    val elevI = mask * 54f + inlandIsl * (nMacro * 38f + nDetail * 14f)
                    val beachT = 1f - smoothstep(0.03f, 0.13f, mask)
                    val bloomPatch = smoothstep(0.46f, 0.72f, fbm(x * 0.0042f, z * 0.0042f, 3))
                    val fR = lerp(0.34f, 0.64f, bloomPatch * 0.55f)
                    val fG = lerp(0.48f, 0.50f, bloomPatch * 0.55f)
                    val fB = lerp(0.21f, 0.42f, bloomPatch * 0.55f)
                    out.set(
                        height = elevI,
                        biome = if (beachT > 0.5f) WorldBiome.SANDY_BEACH else WorldBiome.TEMPERATE_PLAINS,
                        r = lerp(fR, 0.85f, beachT),
                        g = lerp(fG, 0.77f, beachT),
                        b = lerp(fB, 0.54f, beachT),
                        roughness = 0.86f, lavaGlow = 0f, waterDepth = 0f,
                        rockWeight = 0.06f, sandSnowWeight = beachT * 0.86f
                    )
                    return
                }
                UninhabitedIslandBiome.MANGROVE_LAGOON -> {
                    val elevI = 2.8f + mask * 22f + inlandIsl * nMacro * 18f
                    val siltT = 1f - smoothstep(0.06f, 0.30f, mask)
                    out.set(
                        height = elevI,
                        biome = WorldBiome.WETLAND_MARSH,
                        r = lerp(0.20f, 0.30f, siltT) + nDetail * 0.06f,
                        g = lerp(0.40f, 0.33f, siltT) + nDetail * 0.07f,
                        b = lerp(0.18f, 0.22f, siltT) + nDetail * 0.04f,
                        roughness = lerp(0.76f, 0.48f, siltT),
                        lavaGlow = 0f, waterDepth = 0f,
                        rockWeight = 0.12f, sandSnowWeight = 0.08f
                    )
                    return
                }
                UninhabitedIslandBiome.BASALT_SEA_STACKS -> {
                    val elevI = mask * 98f + inlandIsl * (ridge * 145f + nMacro * 42f)
                    val mossT = smoothstep(0.28f, 0.62f, nMacro) * (1f - smoothstep(95f, 155f, elevI))
                    out.set(
                        height = elevI,
                        biome = WorldBiome.COASTAL_CLIFF,
                        r = lerp(0.24f, 0.28f, mossT) + (nDetail - 0.5f) * 0.05f,
                        g = lerp(0.25f, 0.38f, mossT) + (nDetail - 0.5f) * 0.05f,
                        b = lerp(0.27f, 0.24f, mossT) + (nDetail - 0.5f) * 0.04f,
                        roughness = 0.88f, lavaGlow = 0f, waterDepth = 0f,
                        rockWeight = lerp(0.94f, 0.48f, mossT),
                        sandSnowWeight = 0.02f
                    )
                    return
                }
            }
        }

        // Check special geological landmarks & 4 organically positioned biome continents via smoothBoxMask:
        // In Supercontinent & Real Earth modes, keep 100% exact locked-zone sunlit temperate graphics across landmasses!
        val dIgnis = if (isTemperateUnifiedStyle) 1e9f else fastDist(x - IGNIS_X, z - IGNIS_Z)
        val inNordheim = if (isTemperateUnifiedStyle) 0f else smoothBoxMask(x, z, TIER4_MIN_X, TIER4_MAX_X, TIER4_MIN_Z, TIER4_MAX_Z)
        val inSolaris = if (isTemperateUnifiedStyle) 0f else smoothBoxMask(x, z, TIER5_MIN_X, TIER5_MAX_X, TIER5_MIN_Z, TIER5_MAX_Z)
        val inSaharania = if (isTemperateUnifiedStyle) 0f else smoothBoxMask(x, z, TIER6_MIN_X, TIER6_MAX_X, TIER6_MIN_Z, TIER6_MAX_Z)
        val inVerdantia = if (isTemperateUnifiedStyle) 0f else smoothBoxMask(x, z, TIER7_MIN_X, TIER7_MAX_X, TIER7_MIN_Z, TIER7_MAX_Z)
        val polarNorth = if (isTemperateUnifiedStyle) 0f else smoothstep(-19000f + POLAR_NORTH_DZ, -21200f + POLAR_NORTH_DZ, z) *
            (1f - smoothstep(7400f, 9800f, abs(x - POLAR_NORTH_DX)))
        val polarSouth = if (isTemperateUnifiedStyle) 0f else smoothstep(19000f + POLAR_SOUTH_DZ, 21200f + POLAR_SOUTH_DZ, z) *
            (1f - smoothstep(9400f, 12800f, abs(x - POLAR_SOUTH_DX)))
        val polarFactor = if (isRealEarthMode) RealEarthSpec.polarIceFactor(x, z) else max(polarNorth, polarSouth)

        // ---------------- CONTINENTAL ELEVATION ----------------
        val inland = smoothstep(0.0f, 0.42f, mask)
        var elev = mask * 76f + inland * nMacro * 55f + inland * (nDetail - 0.5f) * 18f

        // Mountain belts (range-guarded per continent so we skip 5 unused exp() calls on every land vertex!)
        var alpineBeltTemperate = 0f
        var centralMtBelt = 0f
        var centralMtH = 0f
        var centralMtArete = 0f
        var centralMtCirque = 0f
        var centralMtStrata = 0.5f
        if (isDonutContinentMode) {
            alpineBeltTemperate = DonutContinentSpec.outerAlpineBelt(x, z)
        } else if (isFourContinentsMode) {
            alpineBeltTemperate = FourContinentsSpec.outerAlpineBelt(x, z)
        } else if (isCentralSeaMode) {
            alpineBeltTemperate = CentralSeaSpec.outerAlpineBelt(x, z)
        } else if (abs(x) < 6600f && abs(z) < 5400f) {
            val alpineBeltAureliaInner = if (abs(x) < 2600f && abs(z) < 2600f) aureliaInnerAlpineBelt(x, z) else 0f
            if (alpineBeltAureliaInner > 0.0005f) {
                centralMtBelt = alpineBeltAureliaInner
                val cm = centralMountainScratch.get()!!
                centralMtH = evalCentralAureliaMountain(x, z, nMacro, nDetail, ridge, alpineBeltAureliaInner, cm)
                centralMtArete = cm.arete
                centralMtCirque = cm.cirque
                centralMtStrata = cm.strata
            }
            val dzAO = z - (-3450f)
            val alpineBeltAureliaOuter = if (abs(dzAO) < 1600f && abs(x) < 3400f) {
                val dxPass = x - (-180f)
                val northRiverPass = 1f - 0.90f * fastExpNeg((dxPass * dxPass) / (1150f * 1150f))
                fastExpNeg((dzAO * dzAO) / (520f * 520f)) *
                    smoothstep(-3400f, -1800f, x) * (1f - smoothstep(1800f, 3400f, x)) * northRiverPass
            } else 0f
            alpineBeltTemperate = alpineBeltAureliaOuter * 0.92f
        } else if (isRealEarthMode) {
            alpineBeltTemperate = RealEarthSpec.outerAlpineBelt(x, z)
        } else if (isSupercontinentMode) {
            alpineBeltTemperate = SupercontinentSpec.outerAlpineBelt(x, z)
        } else {
            val vxL = x - VALERIA_DX; val vzL = z - VALERIA_DZ
            if (abs(vzL - (-15200f)) < 1500f && abs(vxL) in 2400f..6200f) {
                val d = vzL - (-15200f)
                alpineBeltTemperate = max(
                    alpineBeltTemperate,
                    fastExpNeg((d * d) / (480f * 480f)) *
                        smoothstep(2400f, 3400f, abs(vxL)) * (1f - smoothstep(5000f, 6200f, abs(vxL))) * 0.90f
                )
            }
            val sxL = x - SYLVANIA_DX; val szL = z - SYLVANIA_DZ
            if (abs(szL - 13600f) < 1450f && sxL in -2000f..2200f) {
                val d = szL - 13600f
                alpineBeltTemperate = max(
                    alpineBeltTemperate,
                    fastExpNeg((d * d) / (460f * 460f)) *
                        smoothstep(-2000f, -700f, sxL) * (1f - smoothstep(900f, 2200f, sxL)) * 0.90f
                )
            }
            val axL = x - AVALON_DX; val azL = z - AVALON_DZ
            if (abs(axL - (-19200f)) < 1600f && azL in -3600f..1000f) {
                val d = axL - (-19200f)
                alpineBeltTemperate = max(
                    alpineBeltTemperate,
                    fastExpNeg((d * d) / (520f * 520f)) *
                        smoothstep(-3600f, -2200f, azL) * (1f - smoothstep(-200f, 1000f, azL)) * 0.90f
                )
            }
            val exL = x - ELDORIA_DX; val ezL = z - ELDORIA_DZ
            if (abs(exL - 15950f) < 1600f && ezL in -2200f..2200f) {
                val d = exL - 15950f
                alpineBeltTemperate = max(
                    alpineBeltTemperate,
                    fastExpNeg((d * d) / (520f * 520f)) *
                        smoothstep(-2200f, -800f, ezL) * (1f - smoothstep(800f, 2200f, ezL)) * 0.90f
                )
            }
        }
        val alpineBeltSouth = polarSouth * smoothstep(0.30f, 0.72f, ridge)
        val otherMountainH = max(
            alpineBeltTemperate * (0.45f + 0.85f * ridge),
            alpineBeltSouth * 0.90f
        ) * 360f
        elev += inland * max(centralMtH, otherMountainH)

        // --- MOUNTAIN CANYON GORGES & WATERFALL AMPHITHEATERS ---
        // Carves steep stratified granite canyon walls, sheer waterfall headwall cliffs,
        // deep recessed turquoise plunge pools, and high alpine feeder sluices directly into mountain belts.
        // Solaris Sunlit Red-Earth Plains (all mountains, stepped mesa cliffs, and high peaks removed!)
        var canyonCarve = 0f
        var mesaFactor = 0f
        if (inSolaris > 0.05f) {
            mesaFactor = inSolaris * smoothstep(0.25f, 0.68f, nMacro)
            val flatPlain = mask * 26f + inland * nMacro * 14f + inland * (nDetail - 0.5f) * 5f
            elev = lerp(elev, flatPlain, inSolaris)
        }

        // Saharania Wind-Sculpted Sand Dunes (Erg ridges across Northern Shield; golden savanna in Southern Horn)
        var duneMask = 0f
        if (inSaharania > 0.05f && inland > 0.08f) {
            val northDesertBias = smoothstep(14200f + SAHARANIA_DZ, 10200f + SAHARANIA_DZ, z) * 0.22f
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

        // Ignis Stratovolcano: Ultra-Precision Concave Cone, Radial Barrancos, Breached Caldera,
        // Stepped Inner Amphitheater, Central Magma Lake + Spatter Cone & 4 Branching Lava Rivers!
        var volcanoFactor = 0f
        var lavaGlow = 0f
        var volcanoSulfur = 0f
        var volcanoScoria = 0f
        var volcanoBlackSand = 0f
        if (dIgnis < 900f) {
            val idxV = x - IGNIS_X
            val idzV = z - IGNIS_Z
            val angV = kotlin.math.atan2(idzV, idxV)
            val vT = (1f - (dIgnis / 800f)).coerceAtLeast(0f)
            // Keep 100% of Ignis dry land strictly volcanic basalt/scoria/black-sand (zero green apron)
            volcanoFactor = max(0.45f, smoothstep(0.0f, 0.45f, (1f - dIgnis / 840f).coerceAtLeast(0f)))

            if (dIgnis < 850f) {
                val barrancoWarp = (nDetail - 0.5f) * 1.35f + (nMacro - 0.5f) * 0.74f
                val barrancoRaw = abs(sin(angV * 5.5f + barrancoWarp))
                val barrancoFine = abs(sin(angV * 13.0f - barrancoWarp * 1.3f + dIgnis * 0.008f))
                val barrancoRib = barrancoRaw.pow(1.48f) * 0.70f + barrancoFine.pow(1.80f) * 0.30f
                val barrancoGully = (1f - barrancoRaw).pow(2.35f) * 0.74f + (1f - barrancoFine).pow(2.6f) * 0.26f

                // Authentic concave stratovolcano profile peaking at ~435m with serrated northern spire & deep SSW spillway gorge
                val concaveCone = vT.pow(1.56f) * 432f
                val rimUndulation = (sin(angV * 2.0f + 1.1f) * 24f + cos(angV * 5.0f - 0.7f) * 16f + sin(angV * 11.0f) * 9.5f) *
                    smoothstep(75f, 165f, dIgnis) * (1f - smoothstep(260f, 760f, dIgnis))
                // Breached caldera spillway lip on the SSW flank (ang ≈ +2.15 rad) where primary lava overflows!
                var breachDa = angV - 2.15f
                while (breachDa > PI.toFloat()) breachDa -= (PI * 2.0).toFloat()
                while (breachDa < -PI.toFloat()) breachDa += (PI * 2.0).toFloat()
                val breachNotch = exp(-(breachDa * breachDa) / 0.12f) * smoothstep(105f, 160f, dIgnis) * (1f - smoothstep(175f, 355f, dIgnis)) * 54f

                val radialSculpt = (barrancoRib * 38f - barrancoGully * 26f) * smoothstep(125f, 225f, dIgnis) * (1f - smoothstep(560f, 850f, dIgnis))
                var coneH = concaveCone + rimUndulation - breachNotch + radialSculpt + ridge * 38f * vT

                // 2 Parasitic Adventive Flank Cinder Cones (NW at ang -2.65 r=420, South at ang +1.68 r=470 — clear of ENE Fortress!)
                val paraDistNW = fastDist(idxV - cos(-2.65f) * 425f, idzV - sin(-2.65f) * 425f)
                if (paraDistNW < 96f) {
                    val pT = 1f - paraDistNW / 96f
                    var pH = pT.pow(1.45f) * 62f
                    if (paraDistNW < 26f) {
                        val cT = 1f - paraDistNW / 26f
                        pH -= cT * cT * 24f
                        lavaGlow = max(lavaGlow, cT * 0.88f)
                    }
                    coneH += pH
                }
                val paraDistS = fastDist(idxV - cos(1.68f) * 465f, idzV - sin(1.68f) * 465f)
                if (paraDistS < 84f) {
                    val pT = 1f - paraDistS / 84f
                    var pH = pT.pow(1.45f) * 52f
                    if (paraDistS < 22f) {
                        val cT = 1f - paraDistS / 22f
                        pH -= cT * cT * 20f
                        lavaGlow = max(lavaGlow, cT * 0.84f)
                    }
                    coneH += pH
                }

                // 4 Winding Branching Molten Lava Rivers (steered clear of ENE Volcanic Fortress at ang ≈ +0.32 rad!)
                var riverCarve = 0f
                var leveeLift = 0f
                if (dIgnis in 112f..760f) {
                    val rvAng = IGNIS_RV_ANG
                    val rvR0  = IGNIS_RV_R0
                    val rvR1  = IGNIS_RV_R1
                    val rvW0  = IGNIS_RV_W0
                    val rvW1  = IGNIS_RV_W1
                    for (ri in 0 until 4) {
                        if (dIgnis < rvR0[ri] || dIgnis > rvR1[ri]) continue
                        val prog = ((dIgnis - rvR0[ri]) / (rvR1[ri] - rvR0[ri])).coerceIn(0f, 1f)
                        val meander = sin(prog * 9.5f + ri * 1.9f) * 0.16f + (nDetail - 0.5f) * 0.12f
                        var targetAng = rvAng[ri] + meander
                        var dA = angV - targetAng
                        while (dA > PI.toFloat()) dA -= (PI * 2.0).toFloat()
                        while (dA < -PI.toFloat()) dA += (PI * 2.0).toFloat()
                        var arcD = abs(dA) * dIgnis
                        // Primary SSW lava river forks into 2 glowing distributaries below r = 390f!
                        if (ri == 0 && dIgnis > 390f) {
                            val forkT = smoothstep(390f, 590f, dIgnis)
                            var dA2 = angV - (rvAng[0] + meander + 0.34f * forkT)
                            while (dA2 > PI.toFloat()) dA2 -= (PI * 2.0).toFloat()
                            while (dA2 < -PI.toFloat()) dA2 += (PI * 2.0).toFloat()
                            arcD = min(arcD, abs(dA2) * dIgnis)
                        }
                        val hw = lerp(rvW0[ri], rvW1[ri], prog)
                        if (arcD < hw * 2.7f) {
                            val core = 1f - smoothstep(hw * 0.28f, hw, arcD)
                            val levee = smoothstep(hw * 0.72f, hw * 1.28f, arcD) * (1f - smoothstep(hw * 1.28f, hw * 2.25f, arcD))
                            val heatHalo = (1f - smoothstep(hw * 0.85f, hw * 2.55f, arcD)) * 0.12f
                            val fadeEnd = 1f - smoothstep(0.78f, 1.0f, prog)
                            val fadeStart = smoothstep(0.0f, 0.08f, prog)
                            val flowEnv = fadeStart * fadeEnd
                            lavaGlow = max(lavaGlow, max(core * lerp(0.98f, 0.58f, prog), heatHalo) * flowEnv)
                            riverCarve = max(riverCarve, core * flowEnv * 15.0f)
                            leveeLift = max(leveeLift, levee * flowEnv * 8.2f)
                        }
                    }
                }
                coneH = coneH - riverCarve + leveeLift

                // Double-Terraced Inner Caldera Amphitheater + Churning Lava Lake + Central Bubbling Spatter Vent!
                val rimRadius = 162f + sin(angV * 3.0f + 0.4f) * 12f + cos(angV * 6.0f) * 7f + sin(angV * 11.0f) * 3.5f
                if (dIgnis < rimRadius) {
                    val cT = (1f - dIgnis / rimRadius).coerceIn(0f, 1f)
                    val drop = smoothstep(0.0f, 0.30f, cT) * 102f + smoothstep(0.35f, 0.60f, cT) * 48f
                    var innerH = coneH - drop
                    val lakeT = smoothstep(0.40f, 0.64f, cT)
                    // Ambient fiery bounce glow illuminating the steep inner caldera walls + radial magma fissures!
                    val wallGlow = smoothstep(0.04f, 0.42f, cT) * (0.10f + 0.08f * smoothstep(0.60f, 0.92f, abs(sin(angV * 7f + nDetail * 2f))))
                    lavaGlow = max(lavaGlow, max(lakeT * (0.90f + 0.10f * nDetail), wallGlow))
                    // Central bubbling spatter cone & incandescent vent throat inside the caldera lake!
                    if (dIgnis < 38f) {
                        val spT = 1f - dIgnis / 38f
                        innerH += spT * spT * 30f
                        lavaGlow = max(lavaGlow, 0.99f)
                    }
                    volcanoSulfur = max(volcanoSulfur, smoothstep(0.04f, 0.34f, cT) * (1f - smoothstep(0.34f, 0.56f, cT)) * smoothstep(0.34f, 0.70f, nDetail))
                    elev = max(elev, innerH)
                } else {
                    val shoreTaper = smoothstep(0.0f, 0.08f, mask)
                    elev = max(elev, coneH * shoreTaper)
                    if (dIgnis < rimRadius + 105f) {
                        volcanoSulfur = max(volcanoSulfur, (1f - smoothstep(rimRadius, rimRadius + 105f, dIgnis)) * smoothstep(0.42f, 0.76f, nDetail))
                    }
                }
                volcanoScoria = smoothstep(0.36f, 0.78f, sin(elev * 0.076f + nDetail * 3.1f) * 0.5f + 0.5f) * smoothstep(0.08f, 0.55f, vT)
            }
            volcanoBlackSand = (1f - smoothstep(1.5f, 16f, elev)) * volcanoFactor
        }

        // CRITICAL: Seamlessly cradle the untouched 144x124 Anno 1800 village at (0,0)
        if (hasLockedCentralVillage && distOutsideVillage < 360f) {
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

        if (hasLockedCentralVillage && distOutsideVillage > 95f && abs(x) < 660f && abs(z) < 580f) {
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
            if (hasLockedCentralVillage && abs(x) < 5600f && abs(z) < 4400f) {
                val gx = ((x - EZ_MIN_X) * EZ_INV_CELL_X).toInt().coerceIn(0, EZ_GRID_COLS - 1)
                val gz = ((z - EZ_MIN_Z) * EZ_INV_CELL_Z).toInt().coerceIn(0, EZ_GRID_ROWS - 1)
                bucket = expandedZoneGrid[gz * EZ_GRID_COLS + gx]
                zonesList = if (bucket != null) expandedAureliaZones else null
            } else if (abs(x) < activeHalfW && abs(z) < activeHalfD) {
                val gx = ((x + activeHalfW) * activeOzInvCellX).toInt().coerceIn(0, OZ_GRID_COLS - 1)
                val gz = ((z + activeHalfD) * activeOzInvCellZ).toInt().coerceIn(0, OZ_GRID_ROWS - 1)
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
                    val d2 = dx * dx + dz * dz
                    if (d2 > maxR * maxR) continue
                    val edgeWarp = (fbm(x * 0.017f + 4.3f, z * 0.017f - 2.7f, 2) - 0.5f) * 34f
                    val patchNoise = fbm(x * 0.044f - 1.9f, z * 0.044f + 3.6f, 3)
                    val dist = sqrt(d2)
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

            // --- SCENIC EXPANDED LAKES (O(1) SPATIAL GRID!) ---
            val spCell = if (abs(x) < activeHalfW && abs(z) < activeHalfD) {
                val gx = ((x + activeHalfW) * activeSpInvCellX).toInt().coerceIn(0, SP_GRID_COLS - 1)
                val gz = ((z + activeHalfD) * activeSpInvCellZ).toInt().coerceIn(0, SP_GRID_ROWS - 1)
                gz * SP_GRID_COLS + gx
            } else -1
            val localLakes = if (spCell >= 0) lakeGrid[spCell] else null
            if (localLakes != null) {
                for (lake in localLakes) {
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
        }

        // --- GRAND WINDING RIVERS (O(1) SPATIAL GRID!) ---
        if ((!hasLockedCentralVillage || distOutsideVillage > 160f) && abs(x) < activeHalfW && abs(z) < activeHalfD) {
            val rgx = ((x + activeHalfW) * activeSpInvCellX).toInt().coerceIn(0, SP_GRID_COLS - 1)
            val rgz = ((z + activeHalfD) * activeSpInvCellZ).toInt().coerceIn(0, SP_GRID_ROWS - 1)
            val localRivers = riverGrid[rgz * SP_GRID_COLS + rgx]
            if (localRivers != null) {
                val rQuery = riverQueryTls.get()!!
                val inAureliaCore = hasLockedCentralVillage && abs(x) < 6600f && abs(z) < 5400f
                for (river in localRivers) {
                    if (!river.closestTo(x, z, rQuery)) continue
                    val d = rQuery[0]
                    val t = rQuery[1]
                    val srcFade = river.sourceFadeAt(t)
                    if (srcFade <= 0.01f) continue
                    val effW = river.effectiveHalfWidthAt(t)
                    val localGridStep = if (inAureliaCore) {
                        val tier2Blend = smoothstep(1680f, 1840f, max(abs(x), abs(z)))
                        lerp(16.7f, 50.0f, tier2Blend)
                    } else if (isDonutContinentMode) {
                        DonutContinentSpec.OUTER_STEP
                    } else if (isFourContinentsMode) {
                        FourContinentsSpec.OUTER_STEP
                    } else if (isCentralSeaMode) {
                        CentralSeaSpec.OUTER_STEP
                    } else if (isRealEarthMode) {
                        RealEarthSpec.OUTER_STEP
                    } else if (isSupercontinentMode) {
                        SUPER_OUTER_STEP
                    } else {
                        OUTER_TIER_STEP
                    }
                    val chanR = max(effW * 1.08f, effW + localGridStep * 0.52f)
                    val haloR = chanR * 1.72f + 22f
                if (d < haloR) {
                    val localWy = river.waterYAtT(t)
                    if (localWy.isFinite()) {
                        if (d < chanR) {
                            val u = (d / chanR).coerceIn(0f, 1f)
                            val depthScale = (0.78f + 0.22f * smoothstep(0.0f, 0.30f, t))
                            val bankProfile = 1f - smoothstep(0.48f, 1.0f, u)
                            val bedDepth = (2.4f + (1f - u * u) * 9.6f) * bankProfile * depthScale * srcFade
                            val bedMask = (1f - smoothstep(0.68f, 1.0f, u)) * srcFade
                            val targetBedY = localWy - bedDepth
                            elev = min(elev, lerp(elev, targetBedY, smoothstep(0f, 0.52f, bedMask)))
                        }
                        val coastBankFade = smoothstep(0.04f, 0.16f, mask)
                        val slopeCradleScale = lerp(0.58f, 0.38f, smoothstep(68f, 130f, elev))
                        val bankWeight = srcFade * coastBankFade * slopeCradleScale
                        if (d in (chanR * 1.02f)..haloR && bankWeight > 0.01f) {
                            val bankCradle = smoothstep(chanR * 1.02f, chanR * 1.30f, d) *
                                (1f - smoothstep(chanR * 1.46f, haloR, d)) * bankWeight
                            if (bankCradle > 0.001f) {
                                val rimLift = lerp(1.1f, 2.0f, smoothstep(0.08f, 0.38f, t))
                                elev = lerp(elev, max(elev, localWy + rimLift), bankCradle)
                            }
                        }
                        // Keep dark submerged riverbed depth strictly inside the water ribbon footprint
                        // so coarse diagonal terrain grid triangles outside the water edge never show dark sawtooth teeth!
                        val waterFootprint = (1f - smoothstep(effW * 0.90f, effW * 1.06f, d)) * srcFade
                        val depth = max(0f, localWy - elev) * waterFootprint
                        zoneWaterDepth = max(zoneWaterDepth, depth)
                        val riverEnv = (1f - smoothstep(effW * 0.88f, chanR * 1.18f, d)) * srcFade
                        val rawShore = (1f - smoothstep(-0.25f, 1.85f, elev - localWy)) * 0.65f
                        zoneShoreT = max(zoneShoreT, max(smoothstep(0f, 0.35f, depth), rawShore * riverEnv))
                    }
                }
                }
            }
        }

        // ---------------- BIOME & REALISTIC COLOR CLASSIFICATION ----------------
        // 1. Active Volcano & Basalt Caldera (Black Sand -> Coastal Lichen -> Basalt -> Red Scoria -> Sulfur -> Magma!)
        if (volcanoFactor > 0.24f || lavaGlow > 0.03f) {
            val coastMoss = smoothstep(12f, 38f, elev) * (1f - smoothstep(52f, 118f, elev)) *
                smoothstep(0.42f, 0.74f, nMacro) * (1f - lavaGlow) * (1f - volcanoSulfur)
            var ashR = lerp(0.20f, 0.12f, volcanoFactor) + (nDetail - 0.5f) * 0.055f
            var ashG = lerp(0.19f, 0.115f, volcanoFactor) + (nDetail - 0.5f) * 0.048f
            var ashB = lerp(0.18f, 0.12f, volcanoFactor) + (nDetail - 0.5f) * 0.045f
            // Jet-black glossy volcanic shoreline sand & tidal basalt shelf
            ashR = lerp(ashR, 0.095f, volcanoBlackSand * 0.80f)
            ashG = lerp(ashG, 0.095f, volcanoBlackSand * 0.80f)
            ashB = lerp(ashB, 0.105f, volcanoBlackSand * 0.80f)
            // Oxidized iron-red scoria & stratified pyroclastic tuff bands
            ashR = lerp(ashR, 0.37f + nDetail * 0.06f, volcanoScoria * 0.56f)
            ashG = lerp(ashG, 0.16f + nDetail * 0.04f, volcanoScoria * 0.56f)
            ashB = lerp(ashB, 0.11f + nDetail * 0.03f, volcanoScoria * 0.56f)
            // Hardy olive-bronze pioneer volcanic lichen on sheltered lower coastal aprons
            ashR = lerp(ashR, 0.24f, coastMoss * 0.68f)
            ashG = lerp(ashG, 0.29f, coastMoss * 0.68f)
            ashB = lerp(ashB, 0.13f, coastMoss * 0.68f)
            // Bright lemon-golden sulfur fumarole mineral encrustations near summit vents
            ashR = lerp(ashR, 0.82f, volcanoSulfur * 0.78f)
            ashG = lerp(ashG, 0.76f, volcanoSulfur * 0.78f)
            ashB = lerp(ashB, 0.20f, volcanoSulfur * 0.78f)

            out.set(
                height = elev,
                biome = WorldBiome.VOLCANO_CALDERA,
                r = lerp(ashR, 0.99f, lavaGlow),
                g = lerp(ashG, 0.44f, lavaGlow),
                b = lerp(ashB, 0.08f, lavaGlow),
                roughness = lerp(lerp(0.88f, 0.44f, volcanoBlackSand), 0.24f, lavaGlow),
                lavaGlow = lavaGlow,
                waterDepth = 0f,
                rockWeight = lerp(0.94f, 0.34f, max(volcanoBlackSand * 0.55f, lavaGlow * 0.65f)),
                sandSnowWeight = volcanoBlackSand * 0.42f
            )
            return
        }

        // 2. Polar Glaciers & Ice Caps (smooth frost transition into tundra/taiga; rivers cut cleanly through!)
        val glacierBlend = smoothstep(0.36f, 0.72f, polarFactor)
        if (glacierBlend > 0.50f && zoneWaterDepth <= 0.05f) {
            val iceT = smoothstep(0.45f, 0.92f, glacierBlend)
            out.set(
                height = elev,
                biome = WorldBiome.GLACIER_ICE,
                r = lerp(0.68f, 0.90f, iceT),
                g = lerp(0.79f, 0.94f, iceT),
                b = lerp(0.84f, 0.98f, iceT),
                roughness = 0.38f, lavaGlow = 0f, waterDepth = 0f,
                rockWeight = (1f - iceT) * 0.35f,
                sandSnowWeight = 0.65f + iceT * 0.35f
            )
            return
        }

        // 3. Snow-Capped Alpine Mountain Ranges (let river channels cut cleanly through!
        //    Central Aurelia massif uses dedicated slope/aspect/couloir Alpine ecological shading below.)
        val snowLine = 185f - polarFactor * 80f + nDetail * 24f
        if (centralMtBelt <= 0.008f && inNordheim < 0.5f && inVerdantia < 0.5f && inSolaris < 0.5f && elev > snowLine - 48f && zoneWaterDepth <= 0.05f) {
            val rockT = smoothstep(snowLine - 48f, snowLine, elev)
            val snowT = smoothstep(snowLine, snowLine + 55f, elev)
            val baseR = lerp(0.38f, 0.52f, rockT)
            val baseG = lerp(0.42f, 0.50f, rockT)
            val baseB = lerp(0.28f, 0.48f, rockT)
            out.set(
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
            return
        }

        // 4. Sandy Beaches & Coastal Cliffs / Fjords (strictly along true ocean coastlines)
        if (elev < 13.5f && mask < 0.16f && distOutsideVillage > 260f && zoneWaterDepth <= 0.05f) {
            val shoreT = 1f - smoothstep(4.5f, 13.5f, elev)
            if (inNordheim > 0.35f) {
                out.set(
                    height = elev,
                    biome = WorldBiome.COASTAL_CLIFF,
                    r = 0.36f + nDetail * 0.08f,
                    g = 0.38f + nDetail * 0.07f,
                    b = 0.35f + nDetail * 0.06f,
                    roughness = 0.88f, lavaGlow = 0f, waterDepth = 0f,
                    rockWeight = 0.88f, sandSnowWeight = 0.05f
                )
                return
            }
            val sqBeach = currentSandQuarrySiteCache
            val nearSandQuarry = sqBeach != null &&
                abs(x - sqBeach.centerX) < 94f && abs(z - sqBeach.centerZ) < 94f &&
                hypot(x - sqBeach.centerX, z - sqBeach.centerZ) < 88f
            if (wetlandMask > 0.40f && !nearSandQuarry) {
                out.set(
                    height = elev,
                    biome = WorldBiome.WETLAND_MARSH,
                    r = 0.23f + nDetail * 0.06f,
                    g = 0.36f + nDetail * 0.07f,
                    b = 0.21f + nDetail * 0.05f,
                    roughness = 0.55f, lavaGlow = 0f, waterDepth = 0f,
                    rockWeight = 0.15f, sandSnowWeight = 0.10f
                )
                return
            }
            val quarryBoost = if (nearSandQuarry) 1f else 0f
            val sandT = max(shoreT, quarryBoost * 0.92f)
            out.set(
                height = elev,
                biome = WorldBiome.SANDY_BEACH,
                r = lerp(0.55f, 0.85f, sandT) + (nDetail - 0.5f) * 0.05f,
                g = lerp(0.57f, 0.76f, sandT) + (nDetail - 0.5f) * 0.05f,
                b = lerp(0.35f, 0.53f, sandT) + (nDetail - 0.5f) * 0.04f,
                roughness = 0.80f, lavaGlow = 0f, waterDepth = 0f,
                rockWeight = 0.06f, sandSnowWeight = max(0.88f * shoreT + 0.12f, quarryBoost * 0.94f)
            )
            return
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
            // 5. Solaris Sunlit Red-Earth Plains (mountain-free terracotta flatlands)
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
                finalRockW = lerp(0.18f, 0.38f, mesaT)
                finalSandW = lerp(0.28f, 0.16f, mesaT)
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
            // 7. Amazon Rainforest & Várzea Floodplain Wetlands (exact landmass silhouette preserved!)
            inVerdantia > 0.30f -> {
                val marshT = smoothstep(0.18f, 0.52f, wetlandMask)
                val ridgeT = smoothstep(42f, 96f, elev)
                val terraRossa = smoothstep(0.64f, 0.86f, nMacro) * (1f - marshT) * 0.28f
                val canopyDapple = smoothstep(0.28f, 0.74f, nDetail)
                val microMoss = smoothstep(0.42f, 0.78f, fbm(x * 0.0085f + 19.3f, z * 0.0085f - 11.7f, 2))
                finalBiome = if (marshT > 0.40f) WorldBiome.WETLAND_MARSH else WorldBiome.TROPICAL_RAINFOREST
                // Satellite-authentic deep brooding Amazon viridian-emerald canopy floor + rich Terra Rossa red-ochre earth + glossy dark flooded Várzea marsh
                val forestR = lerp(0.055f, 0.118f, canopyDapple) + ridgeT * 0.025f + terraRossa * 0.25f
                val forestG = lerp(0.215f, 0.335f, canopyDapple) + microMoss * 0.045f + ridgeT * 0.02f - terraRossa * 0.07f
                val forestB = lerp(0.062f, 0.108f, canopyDapple) - terraRossa * 0.03f
                val marshR = 0.075f + nDetail * 0.045f
                val marshG = 0.195f + nDetail * 0.065f
                val marshB = 0.105f + nDetail * 0.040f
                finalR = lerp(forestR, marshR, marshT)
                finalG = lerp(forestG, marshG, marshT)
                finalB = lerp(forestB, marshB, marshT)
                finalRough = lerp(0.76f, 0.38f, marshT)
                finalRockW = lerp(0.04f, 0.18f, ridgeT)
                finalSandW = lerp(0.01f, 0.06f, marshT) + terraRossa * 0.16f
            }
            // 8. Nordheim Tundra & Boreal Taiga
            inNordheim > 0.30f -> {
                val tundraT = max(smoothstep(-12600f + NORDHEIM_DZ, -15200f + NORDHEIM_DZ, z), smoothstep(76f, 124f, elev))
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

        // 9b. Central Aurelia Alpine Massif — Realistic Ecological Zonation, Stratified Granite Crags,
        //     Slope-Aware Snow Shedding, Aspect Shading & Sheltered Couloir Snow Veins
        //     (blends seamlessly from Aurelia's sunlit green plains into forested alpine foothills,
        //      weathered warm/cool granite ridges, and crisp sunlit snow-capped peaks!)
        if (centralMtBelt > 0.006f && centralMtH > 1.5f && zoneWaterDepth <= 0.05f && inNordheim < 0.5f && inVerdantia < 0.5f && inSolaris < 0.5f) {
            val eps = 12f
            val bx = aureliaInnerAlpineBelt(x + eps, z)
            val bz = aureliaInnerAlpineBelt(x, z + eps)
            val hx = evalCentralAureliaMountainHeight(x + eps, z, nMacro, nDetail, ridge, bx)
            val hz = evalCentralAureliaMountainHeight(x, z + eps, nMacro, nDetail, ridge, bz)
            val gx = (hx - centralMtH) / eps
            val gz = (hz - centralMtH) / eps
            val gradMag = hypot(gx, gz)
            val slope01 = (gradMag / 0.85f).coerceIn(0f, 1f)
            // +Z faces south toward the sunlit Aurelia valley; -Z faces cool shaded alpine north
            val southSun = if (gradMag > 0.02f) ((gz / gradMag) * 0.5f + 0.5f).coerceIn(0f, 1f) else 0.55f

            // Feather blend smoothly by actual mountain rise (centralMtH) so flat perimeter grass stays 100% seamless!
            val mtBlend = smoothstep(4f, 48f, centralMtH) * smoothstep(0.01f, 0.14f, centralMtBelt)

            // Vertical ecological belts harmonized with Aurelia's sunlit emerald valley
            val montaneT = smoothstep(82f, 150f, elev)
            val subalpineHeathT = smoothstep(145f, 200f, elev)

            // 1) Lush valley emerald foothill -> deep pine-forest alpine slope -> warm olive-moss alpine meadow
            var vegR = lerp(0.335f, 0.195f, montaneT)
            var vegG = lerp(0.415f, 0.345f, montaneT)
            var vegB = lerp(0.198f, 0.150f, montaneT)
            vegR = lerp(vegR, 0.31f + (nDetail - 0.5f) * 0.05f, subalpineHeathT)
            vegG = lerp(vegG, 0.36f + (nDetail - 0.5f) * 0.05f, subalpineHeathT)
            vegB = lerp(vegB, 0.185f + (nDetail - 0.5f) * 0.03f, subalpineHeathT)
            val warmValleySun = southSun * (1f - subalpineHeathT * 0.65f)
            vegR += warmValleySun * 0.028f
            vegG += warmValleySun * 0.028f

            // 2) Stratified Alpine granite & talus scree (emerges naturally above timberline & on steep upper faces,
            //    leaving lower foothills lush green so the mountain roots organically into the valley!)
            val rockAltT = smoothstep(168f, 238f, elev)
            val rockSlopeT = smoothstep(0.36f, 0.68f, slope01) * smoothstep(118f, 168f, elev)
            val rockAreteT = centralMtArete * smoothstep(140f, 208f, elev) * 0.85f
            val rockExpose = max(rockAltT, max(rockSlopeT, rockAreteT)).coerceIn(0f, 1f)

            val strataShade = 0.86f + 0.22f * centralMtStrata + (nDetail - 0.5f) * 0.10f
            val creviceDark = 1f - centralMtCirque * 0.14f
            // Warm earthy Alpine granite on sunlit slopes, natural weathered slate-gray on shaded north faces
            val southRockR = 0.50f; val southRockG = 0.47f; val southRockB = 0.42f
            val northRockR = 0.35f; val northRockG = 0.38f; val northRockB = 0.41f
            val rockR = (lerp(northRockR, southRockR, southSun) * strataShade * creviceDark).coerceIn(0.18f, 0.68f)
            val rockG = (lerp(northRockG, southRockG, southSun) * strataShade * creviceDark).coerceIn(0.20f, 0.66f)
            val rockB = (lerp(northRockB, southRockB, southSun) * strataShade * creviceDark).coerceIn(0.21f, 0.64f)

            var mtR = lerp(vegR, rockR, rockExpose)
            var mtG = lerp(vegG, rockG, rockExpose)
            var mtB = lerp(vegB, rockB, rockExpose)

            // 3) Slope-aware Alpine snowfields + wind-scoured summit granite arêtes + sheltered couloir snow tongues
            val localSnowLine = 190f + (southSun - 0.5f) * 26f - centralMtCirque * 42f + (nDetail - 0.5f) * 16f
            val altSnow = smoothstep(localSnowLine - 16f, localSnowLine + 44f, elev)
            // Steep cliff faces and wind-scoured knife-edge arêtes shed snow to reveal chiseled dark granite ribs right up to the peaks
            val windScourArete = centralMtArete * smoothstep(0.24f, 0.58f, slope01) * smoothstep(205f, 285f, elev) * 0.44f
            val cliffShed = (1f - smoothstep(0.42f, 0.82f, slope01) * (0.78f - smoothstep(275f, 360f, elev) * 0.26f) - windScourArete)
                .coerceIn(0.14f, 1f)
            val couloirSnowBoost = centralMtCirque * smoothstep(152f, 210f, elev) * (1f - smoothstep(0.68f, 0.94f, slope01)) * 0.84f
            val snowT = max(altSnow * cliffShed, couloirSnowBoost).coerceIn(0f, 1f)

            // Crisp luminous sunlit Alpine summit snow vs cool sky-blue glacier shadow snow on shaded north faces
            val peakSunBoost = smoothstep(235f, 335f, elev) * southSun * 0.03f
            val glacialTint = ((1f - southSun) * 0.52f + centralMtCirque * 0.34f).coerceIn(0f, 1f)
            val snowR = (lerp(0.975f, 0.82f, glacialTint) + peakSunBoost).coerceAtMost(0.995f)
            val snowG = (lerp(0.982f, 0.885f, glacialTint) + peakSunBoost).coerceAtMost(0.995f)
            val snowB = (lerp(0.995f, 0.955f, glacialTint) + peakSunBoost * 0.5f).coerceAtMost(1.0f)

            mtR = lerp(mtR, snowR, snowT)
            mtG = lerp(mtG, snowG, snowT)
            mtB = lerp(mtB, snowB, snowT)

            val mtRough = lerp(lerp(0.88f, 0.83f, rockExpose), 0.38f, snowT)
            val mtRockW = (rockExpose * (1f - snowT * 0.90f) * 0.94f).coerceIn(0f, 0.95f)
            val mtSandW = (snowT * 0.96f).coerceIn(0f, 0.96f)

            finalR = lerp(finalR, mtR, mtBlend)
            finalG = lerp(finalG, mtG, mtBlend)
            finalB = lerp(finalB, mtB, mtBlend)
            finalRough = lerp(finalRough, mtRough, mtBlend)
            finalRockW = lerp(finalRockW, mtRockW, mtBlend)
            finalSandW = lerp(finalSandW, mtSandW, mtBlend)
            if (mtBlend > 0.35f && (elev > 175f || snowT > 0.25f || rockExpose > 0.62f)) {
                finalBiome = WorldBiome.ALPINE_MOUNTAIN
            } else if (mtBlend > 0.35f && elev > 125f) {
                finalBiome = WorldBiome.HIGH_PLATEAU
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
                    // Authentic Amazon mossy-laterite alluvial riverbanks (warm ochre-clay mudbank + velvety dark rainforest bank moss)
                    val mossPatch = smoothstep(0.34f, 0.70f, nDetail)
                    dryR = lerp(0.44f, 0.09f, mossPatch)
                    dryG = lerp(0.30f, 0.26f, mossPatch)
                    dryB = lerp(0.15f, 0.09f, mossPatch)
                }
                else -> {
                    dryR = lerp(0.52f, 0.35f, alpineBank)
                    dryG = lerp(0.50f, 0.38f, alpineBank)
                    dryB = lerp(0.34f, 0.35f, alpineBank)
                }
            }
            val bedR = if (inVerdantia > 0.30f) 0.30f else 0.24f
            val bedG = if (inVerdantia > 0.30f) 0.22f else 0.34f
            val bedB = if (inVerdantia > 0.30f) 0.12f else 0.29f
            val shoreR = lerp(dryR, bedR, bedT) + (nDetail - 0.5f) * 0.05f
            val shoreG = lerp(dryG, bedG, bedT) + (nDetail - 0.5f) * 0.05f
            val shoreB = lerp(dryB, bedB, bedT) + (nDetail - 0.5f) * 0.04f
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

        // Seamless golden beach-sand dune apron around the Coastal Sand Quarry ("아노 모래 채굴장")
        val sqApron = currentSandQuarrySiteCache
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

        // Natural Riverside Sandbar / River-Beach Terrain Zones ("강변 모래지형 / 모래톱")
        // across all 8 non-sand continents (O(1) spatial grid; strictly excludes Saharania & sandy islands)
        if (zoneWaterDepth <= 0.14f && mask > 0.08f && abs(x) < activeHalfW && abs(z) < activeHalfD) {
            val sbgx = ((x + activeHalfW) * activeSpInvCellX).toInt().coerceIn(0, SP_GRID_COLS - 1)
            val sbgz = ((z + activeHalfD) * activeSpInvCellZ).toInt().coerceIn(0, SP_GRID_ROWS - 1)
            val sandbars = riverSandbarGrid[sbgz * SP_GRID_COLS + sbgx]
            if (sandbars != null) {
                for (i in sandbars.indices) {
                    val sb = sandbars[i]
                    if (abs(x - sb.x) > sb.boundR || abs(z - sb.z) > sb.boundR) continue
                    val nd = sb.organicNormDist(x, z)
                    if (nd >= 1.04f) continue
                    val sbT = 1f - smoothstep(0.60f, 1.04f, nd)
                    if (sbT > 0.001f) {
                        // Gently grade steep grassy riverbanks into a soft, sunlit sloping sandbar beach
                        val targetSandY = max(sb.waterY + 1.15f, min(elev, sb.waterY + 3.8f))
                        val ripple = sin((x * 0.055f + z * 0.072f) + nDetail * 2.4f) * 0.20f
                        val gradedY = max(max(0.90f, sb.waterY + 0.80f), lerp(elev, targetSandY + ripple, sbT * 0.52f))
                        elev = gradedY
                        // Subtle damp-to-dry golden alluvial sand color gradient & fine grain micro-variation
                        val dryCrest = smoothstep(0.9f, 3.6f, elev - sb.waterY)
                        val dampMul = lerp(0.91f, 1.03f, dryCrest)
                        val grain = (nDetail - 0.5f) * 0.06f
                        finalR = lerp(finalR, (sb.sandR * dampMul + grain).coerceIn(0.45f, 0.96f), sbT)
                        finalG = lerp(finalG, (sb.sandG * dampMul + grain * 0.85f).coerceIn(0.42f, 0.92f), sbT)
                        finalB = lerp(finalB, (sb.sandB * dampMul + grain * 0.70f).coerceIn(0.32f, 0.82f), sbT)
                        finalRough = lerp(finalRough, lerp(0.68f, 0.81f, dryCrest), sbT)
                        finalRockW = lerp(finalRockW, 0.04f, sbT)
                        finalSandW = max(finalSandW, 0.94f * sbT)
                        if (sbT > 0.28f) finalBiome = WorldBiome.SANDY_BEACH
                    }
                }
            }
        }

        out.set(
            height = elev,
            biome = finalBiome,
            r = finalR, g = finalG, b = finalB,
            roughness = finalRough, lavaGlow = 0f, waterDepth = zoneWaterDepth,
            rockWeight = finalRockW,
            sandSnowWeight = finalSandW
        )
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t.coerceIn(0f, 1f)

    private val cachedAtlasPixelsByMode = arrayOfNulls<IntArray>(WorldMapMode.entries.size)
    private val cachedBathyPixelsByMode = arrayOfNulls<IntArray>(WorldMapMode.entries.size)

    /**
     * Generates ONLY the lightweight 2D World Atlas Minimap Bitmap (for MapSelectionScreen preview),
     * skipping the heavy 512x512 ocean bathymetry pass until the 3D world is actually entered.
     * Caches the pixel array in cachedAtlasPixelsByMode so 3D world entry reuses it with zero duplicate work.
     */
    fun generateAtlasBitmapOnly(pool: ExecutorService? = null): Bitmap {
        val mw = when {
            isRealEarthMode -> 400
            isDonutContinentMode -> 300
            isCentralSeaMode || isFourContinentsMode -> 360
            else -> 300
        }
        val mh = when {
            isRealEarthMode -> 200
            isDonutContinentMode -> 300
            else -> 240
        }
        val modeIdx = currentMapMode.ordinal
        cachedAtlasPixelsByMode[modeIdx]?.let { cached ->
            val atlasBmp = Bitmap.createBitmap(mw, mh, Bitmap.Config.ARGB_8888)
            atlasBmp.setPixels(cached, 0, mw, 0, 0, mw, mh)
            return atlasBmp
        }

        val heights = FloatArray(mw * mh)
        val baseR = FloatArray(mw * mh)
        val baseG = FloatArray(mw * mh)
        val baseB = FloatArray(mw * mh)
        val isWater = BooleanArray(mw * mh)
        val atlasW = activeWorldWidth
        val atlasD = activeWorldDepth

        fun fillAtlasRows(yStart: Int, yEnd: Int) {
            val s = TerrainSampleOut()
            for (py in yStart until yEnd) {
                val wz = ((py + 0.5f) / mh - 0.5f) * atlasD
                val rowOff = py * mw
                for (px in 0 until mw) {
                    val wx = ((px + 0.5f) / mw - 0.5f) * atlasW
                    sampleTerrainInto(wx, wz, s)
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
        }

        if (pool != null) {
            val strips = 4
            val futs = ArrayList<java.util.concurrent.Future<Unit>>(strips)
            for (s in 0 until strips) {
                val ay0 = (mh * s) / strips
                val ay1 = (mh * (s + 1)) / strips
                futs.add(pool.submit(Callable { fillAtlasRows(ay0, ay1) }))
            }
            for (f in futs) f.get()
        } else {
            fillAtlasRows(0, mh)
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
        cachedAtlasPixelsByMode[modeIdx] = atlasPx
        val atlasBmp = Bitmap.createBitmap(mw, mh, Bitmap.Config.ARGB_8888)
        atlasBmp.setPixels(atlasPx, 0, mw, 0, 0, mw, mh)
        return atlasBmp
    }

    /**
     * Generates a crisp 2D World Atlas Minimap Bitmap (for UI navigation) AND a compact
     * Ocean Bathymetry & Shoreline Map (for real-time ocean foam & coral-reef water shading).
     * Reuses cached pixel arrays per WorldMapMode so MapSelection preview and 3D world entry never compute twice.
     */
    fun generateAtlasAndBathymetryBitmaps(pool: ExecutorService? = null): Pair<Bitmap, Bitmap> =
        submitAtlasAndBathymetryBitmaps(pool).invoke()

    /**
     * Non-blocking strip submitter for Atlas & Ocean Bathymetry bitmaps:
     * directly submits row strips into [pool] without holding any pool worker blocked on nested futures!
     */
    fun submitAtlasAndBathymetryBitmaps(pool: ExecutorService? = null): () -> Pair<Bitmap, Bitmap> {
        // 1. UI World Atlas Minimap (400 x 200 for 2:1 Real Earth; 360 x 240 for 3:2 Central Sea; 300 x 240 for others)
        val mw = when {
            isRealEarthMode -> 400
            isDonutContinentMode -> 300
            isCentralSeaMode || isFourContinentsMode -> 360
            else -> 300
        }
        val mh = when {
            isRealEarthMode -> 200
            isDonutContinentMode -> 300
            else -> 240
        }
        val bw = 512
        val bh = when {
            isRealEarthMode -> 256
            isCentralSeaMode || isFourContinentsMode || isDonutContinentMode -> 512
            else -> 384
        }
        val modeIdx = currentMapMode.ordinal
        val cachedAtlas = cachedAtlasPixelsByMode[modeIdx]
        val cachedBathy = cachedBathyPixelsByMode[modeIdx]
        if (cachedAtlas != null && cachedBathy != null) {
            return {
                val atlasBmp = Bitmap.createBitmap(mw, mh, Bitmap.Config.ARGB_8888)
                atlasBmp.setPixels(cachedAtlas, 0, mw, 0, 0, mw, mh)
                val bathyBmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
                bathyBmp.setPixels(cachedBathy, 0, bw, 0, 0, bw, bh)
                atlasBmp to bathyBmp
            }
        }
        val needAtlas = cachedAtlas == null
        val heights = if (needAtlas) FloatArray(mw * mh) else FloatArray(0)
        val baseR = if (needAtlas) FloatArray(mw * mh) else FloatArray(0)
        val baseG = if (needAtlas) FloatArray(mw * mh) else FloatArray(0)
        val baseB = if (needAtlas) FloatArray(mw * mh) else FloatArray(0)
        val isWater = if (needAtlas) BooleanArray(mw * mh) else BooleanArray(0)

        val atlasW = activeWorldWidth
        val atlasD = activeWorldDepth
        fun fillAtlasRows(yStart: Int, yEnd: Int) {
            val s = TerrainSampleOut()
            for (py in yStart until yEnd) {
                val wz = ((py + 0.5f) / mh - 0.5f) * atlasD
                val rowOff = py * mw
                for (px in 0 until mw) {
                    val wx = ((px + 0.5f) / mw - 0.5f) * atlasW
                    sampleTerrainInto(wx, wz, s)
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
        }

        // 2. Crisp Ocean Bathymetry & Coastal Reef Texture (512 x 384, GL_LINEAR filtered across ocean)
        val bathyPx = IntArray(bw * bh)
        val reefSitesSnap = coralReefSites

        fun fillBathyRows(yStart: Int, yEnd: Int) {
            for (py in yStart until yEnd) {
                val wz = ((py + 0.5f) / bh - 0.5f) * atlasD
                val rowOff = py * bw
                for (px in 0 until bw) {
                    val wx = ((px + 0.5f) / bw - 0.5f) * atlasW
                    val m = continentMask(wx, wz)
                    val depthNorm = ((-m * 2.25f).coerceIn(0f, 1f))
                    val islB = findUninhabitedIslandAt(wx, wz)
                    val isIslTrop = islB != null && (
                        islB.biome == UninhabitedIslandBiome.CORAL_ATOLL ||
                            islB.biome == UninhabitedIslandBiome.TROPICAL_JUNGLE ||
                            islB.biome == UninhabitedIslandBiome.MANGROVE_LAGOON
                        )
                    val isTrop = if (!isTemperateUnifiedStyle && (isIslTrop ||
                        (wx in (TIER7_MIN_X - 1000f)..(TIER7_MAX_X + 1000f) && wz in (TIER7_MIN_Z - 1000f)..(TIER7_MAX_Z + 1000f)) ||
                        fastDist(wx - PELAGIA_X, wz - PELAGIA_Z) < 2200f)
                    ) 1f else 0f
                    var reefGlow = (isTrop * (1f - smoothstep(0.015f, 0.36f, depthNorm)))
                    if (m < 0.02f && m > -0.35f) {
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
                    val polar = if (isRealEarthMode) {
                        RealEarthSpec.polarIceFactor(wx, wz)
                    } else if (isSupercontinentMode || isCentralSeaMode || isFourContinentsMode || isDonutContinentMode) {
                        0f
                    } else {
                        val polarNorthB = smoothstep(-18800f + POLAR_NORTH_DZ, -21400f + POLAR_NORTH_DZ, wz) *
                            (1f - smoothstep(7400f, 9800f, abs(wx - POLAR_NORTH_DX)))
                        val polarSouthB = smoothstep(18800f + POLAR_SOUTH_DZ, 21400f + POLAR_SOUTH_DZ, wz) *
                            (1f - smoothstep(9400f, 12800f, abs(wx - POLAR_SOUTH_DX)))
                        val nordCold = smoothBoxMask(wx, wz, TIER4_MIN_X, TIER4_MAX_X, TIER4_MIN_Z, TIER4_MAX_Z, 1100f) * 0.65f
                        val islArcticCold = if (islB != null && islB.biome == UninhabitedIslandBiome.ARCTIC_GLACIER) 0.72f else 0f
                        max(max(polarNorthB, polarSouthB), max(nordCold, islArcticCold))
                    }
                    val r = (depthNorm * 255f).toInt().coerceIn(0, 255)
                    val g = (reefFactor * 255f).toInt().coerceIn(0, 255)
                    val b = (polar * 255f).toInt().coerceIn(0, 255)
                    bathyPx[rowOff + px] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                }
            }
        }

        val futs = if (pool != null) {
            val strips = 8
            val list = ArrayList<java.util.concurrent.Future<Unit>>(if (needAtlas) strips * 2 else strips)
            for (s in 0 until strips) {
                if (needAtlas) {
                    val ay0 = (mh * s) / strips; val ay1 = (mh * (s + 1)) / strips
                    list.add(pool.submit(Callable { fillAtlasRows(ay0, ay1) }))
                }
                val by0 = (bh * s) / strips; val by1 = (bh * (s + 1)) / strips
                list.add(pool.submit(Callable { fillBathyRows(by0, by1) }))
            }
            list
        } else {
            null
        }

        return {
            if (futs != null) {
                for (f in futs) f.get()
            } else {
                if (needAtlas) fillAtlasRows(0, mh)
                fillBathyRows(0, bh)
            }

            val atlasPx = cachedAtlas ?: IntArray(mw * mh).also { pxArr ->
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
                        pxArr[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                    }
                }
                cachedAtlasPixelsByMode[modeIdx] = pxArr
            }
            cachedBathyPixelsByMode[modeIdx] = bathyPx

            val atlasBmp = Bitmap.createBitmap(mw, mh, Bitmap.Config.ARGB_8888)
            atlasBmp.setPixels(atlasPx, 0, mw, 0, 0, mw, mh)

            val bathyBmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
            bathyBmp.setPixels(bathyPx, 0, bw, 0, 0, bw, bh)

            atlasBmp to bathyBmp
        }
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
            isDonutContinentMode -> {
                if (abs(px) < DonutContinentSpec.INNER_RING_HALF_W && abs(pz) < DonutContinentSpec.INNER_RING_HALF_D) {
                    minX = if (px < 0f) -DonutContinentSpec.INNER_RING_HALF_W else 0f
                    minZ = -DonutContinentSpec.INNER_RING_HALF_D
                    cols = DonutContinentSpec.INNER_RING_HALF_COLS
                    rows = DonutContinentSpec.INNER_RING_ROWS
                    dx = DonutContinentSpec.INNER_RING_STEP
                    dz = DonutContinentSpec.INNER_RING_STEP
                    cache = if (px < 0f) tier3LHeightCache else tier3RHeightCache
                } else {
                    val colIdx = ((px + DonutContinentSpec.HALF_W) / DonutContinentSpec.OUTER_TILE_W).toInt().coerceIn(0, 3)
                    val rowIdx = if (pz < 0f) 0 else 1
                    minX = -DonutContinentSpec.HALF_W + colIdx * DonutContinentSpec.OUTER_TILE_W
                    minZ = if (rowIdx == 0) -DonutContinentSpec.HALF_D else 0f
                    cols = DonutContinentSpec.OUTER_COLS
                    rows = DonutContinentSpec.OUTER_ROWS
                    dx = DonutContinentSpec.OUTER_STEP
                    dz = DonutContinentSpec.OUTER_STEP
                    cache = when (rowIdx * 4 + colIdx) {
                        0 -> tier4HeightCache
                        1 -> tier5HeightCache
                        2 -> tier6HeightCache
                        3 -> tier7HeightCache
                        4 -> tier8HeightCache
                        5 -> tier9HeightCache
                        6 -> tier10HeightCache
                        else -> tier11HeightCache
                    }
                }
            }
            isFourContinentsMode -> {
                if (abs(px) < FourContinentsSpec.INNER_RING_HALF_W && abs(pz) < FourContinentsSpec.INNER_RING_HALF_D) {
                    minX = if (px < 0f) -FourContinentsSpec.INNER_RING_HALF_W else 0f
                    minZ = -FourContinentsSpec.INNER_RING_HALF_D
                    cols = FourContinentsSpec.INNER_RING_HALF_COLS
                    rows = FourContinentsSpec.INNER_RING_ROWS
                    dx = FourContinentsSpec.INNER_RING_STEP
                    dz = FourContinentsSpec.INNER_RING_STEP
                    cache = if (px < 0f) tier3LHeightCache else tier3RHeightCache
                } else {
                    val colIdx = ((px + FourContinentsSpec.HALF_W) / FourContinentsSpec.OUTER_TILE_W).toInt().coerceIn(0, 3)
                    val rowIdx = if (pz < 0f) 0 else 1
                    minX = -FourContinentsSpec.HALF_W + colIdx * FourContinentsSpec.OUTER_TILE_W
                    minZ = if (rowIdx == 0) -FourContinentsSpec.HALF_D else 0f
                    cols = FourContinentsSpec.OUTER_COLS
                    rows = FourContinentsSpec.OUTER_ROWS
                    dx = FourContinentsSpec.OUTER_STEP
                    dz = FourContinentsSpec.OUTER_STEP
                    cache = when (rowIdx * 4 + colIdx) {
                        0 -> tier4HeightCache
                        1 -> tier5HeightCache
                        2 -> tier6HeightCache
                        3 -> tier7HeightCache
                        4 -> tier8HeightCache
                        5 -> tier9HeightCache
                        6 -> tier10HeightCache
                        else -> tier11HeightCache
                    }
                }
            }
            isCentralSeaMode -> {
                if (abs(px) < CentralSeaSpec.INNER_RING_HALF_W && abs(pz) < CentralSeaSpec.INNER_RING_HALF_D) {
                    minX = if (px < 0f) -CentralSeaSpec.INNER_RING_HALF_W else 0f
                    minZ = -CentralSeaSpec.INNER_RING_HALF_D
                    cols = CentralSeaSpec.INNER_RING_HALF_COLS
                    rows = CentralSeaSpec.INNER_RING_ROWS
                    dx = CentralSeaSpec.INNER_RING_STEP
                    dz = CentralSeaSpec.INNER_RING_STEP
                    cache = if (px < 0f) tier3LHeightCache else tier3RHeightCache
                } else {
                    val colIdx = ((px + CentralSeaSpec.HALF_W) / CentralSeaSpec.OUTER_TILE_W).toInt().coerceIn(0, 3)
                    val rowIdx = if (pz < 0f) 0 else 1
                    minX = -CentralSeaSpec.HALF_W + colIdx * CentralSeaSpec.OUTER_TILE_W
                    minZ = if (rowIdx == 0) -CentralSeaSpec.HALF_D else 0f
                    cols = CentralSeaSpec.OUTER_COLS
                    rows = CentralSeaSpec.OUTER_ROWS
                    dx = CentralSeaSpec.OUTER_STEP
                    dz = CentralSeaSpec.OUTER_STEP
                    cache = when (rowIdx * 4 + colIdx) {
                        0 -> tier4HeightCache
                        1 -> tier5HeightCache
                        2 -> tier6HeightCache
                        3 -> tier7HeightCache
                        4 -> tier8HeightCache
                        5 -> tier9HeightCache
                        6 -> tier10HeightCache
                        else -> tier11HeightCache
                    }
                }
            }
            isRealEarthMode -> {
                if (abs(px) < RealEarthSpec.INNER_RING_HALF_W && abs(pz) < RealEarthSpec.INNER_RING_HALF_D) {
                    minX = if (px < 0f) -RealEarthSpec.INNER_RING_HALF_W else 0f
                    minZ = -RealEarthSpec.INNER_RING_HALF_D
                    cols = RealEarthSpec.INNER_RING_HALF_COLS
                    rows = RealEarthSpec.INNER_RING_ROWS
                    dx = RealEarthSpec.INNER_RING_STEP
                    dz = RealEarthSpec.INNER_RING_STEP
                    cache = if (px < 0f) tier3LHeightCache else tier3RHeightCache
                } else {
                    val colIdx = ((px + RealEarthSpec.HALF_W) / RealEarthSpec.OUTER_TILE_W).toInt().coerceIn(0, 3)
                    val rowIdx = if (pz < 0f) 0 else 1
                    minX = -RealEarthSpec.HALF_W + colIdx * RealEarthSpec.OUTER_TILE_W
                    minZ = if (rowIdx == 0) -RealEarthSpec.HALF_D else 0f
                    cols = RealEarthSpec.OUTER_COLS
                    rows = RealEarthSpec.OUTER_ROWS
                    dx = RealEarthSpec.OUTER_STEP
                    dz = RealEarthSpec.OUTER_STEP
                    cache = when (rowIdx * 4 + colIdx) {
                        0 -> tier4HeightCache
                        1 -> tier5HeightCache
                        2 -> tier6HeightCache
                        3 -> tier7HeightCache
                        4 -> tier8HeightCache
                        5 -> tier9HeightCache
                        6 -> tier10HeightCache
                        else -> tier11HeightCache
                    }
                }
            }
            isSupercontinentMode -> {
                if (px >= -SUPER_OUTER_MAX_X && px <= SUPER_OUTER_MAX_X && pz >= -SUPER_OUTER_MAX_Z && pz <= SUPER_OUTER_MAX_Z) {
                    val colIdx = ((px + SUPER_OUTER_MAX_X) / SUPER_OUTER_TILE_W).toInt().coerceIn(0, 3)
                    val rowIdx = if (pz < 0f) 0 else 1
                    minX = -SUPER_OUTER_MAX_X + colIdx * SUPER_OUTER_TILE_W
                    minZ = if (rowIdx == 0) -SUPER_OUTER_MAX_Z else 0f
                    cols = SUPER_OUTER_COLS; rows = SUPER_OUTER_ROWS
                    dx = SUPER_OUTER_STEP; dz = SUPER_OUTER_STEP
                    cache = when (rowIdx * 4 + colIdx) {
                        0 -> tier4HeightCache
                        1 -> tier5HeightCache
                        2 -> tier6HeightCache
                        3 -> tier7HeightCache
                        4 -> tier8HeightCache
                        5 -> tier9HeightCache
                        6 -> tier10HeightCache
                        else -> tier11HeightCache
                    }
                } else if (px < 0f) {
                    minX = -SUPER_HALF_W; minZ = -SUPER_HALF_D
                    cols = SUPER_TIER3_HALF_COLS; rows = SUPER_TIER3_ROWS
                    dx = 600f; dz = 600f
                    cache = tier3LHeightCache
                } else {
                    minX = 0f; minZ = -SUPER_HALF_D
                    cols = SUPER_TIER3_HALF_COLS; rows = SUPER_TIER3_ROWS
                    dx = 600f; dz = 600f
                    cache = tier3RHeightCache
                }
            }
            px >= TIER4_MIN_X && px <= TIER4_MAX_X && pz >= TIER4_MIN_Z && pz <= TIER4_MAX_Z -> {
                minX = TIER4_MIN_X; minZ = TIER4_MIN_Z; cols = OUTER_TIER_COLS; rows = OUTER_TIER_ROWS
                dx = OUTER_TIER_STEP; dz = OUTER_TIER_STEP
                cache = tier4HeightCache
            }
            px >= TIER5_MIN_X && px <= TIER5_MAX_X && pz >= TIER5_MIN_Z && pz <= TIER5_MAX_Z -> {
                minX = TIER5_MIN_X; minZ = TIER5_MIN_Z; cols = OUTER_TIER_COLS; rows = OUTER_TIER_ROWS
                dx = OUTER_TIER_STEP; dz = OUTER_TIER_STEP
                cache = tier5HeightCache
            }
            px >= TIER6_MIN_X && px <= TIER6_MAX_X && pz >= TIER6_MIN_Z && pz <= TIER6_MAX_Z -> {
                minX = TIER6_MIN_X; minZ = TIER6_MIN_Z; cols = OUTER_TIER_COLS; rows = OUTER_TIER_ROWS
                dx = OUTER_TIER_STEP; dz = OUTER_TIER_STEP
                cache = tier6HeightCache
            }
            px >= TIER7_MIN_X && px <= TIER7_MAX_X && pz >= TIER7_MIN_Z && pz <= TIER7_MAX_Z -> {
                minX = TIER7_MIN_X; minZ = TIER7_MIN_Z; cols = OUTER_TIER_COLS; rows = OUTER_TIER_ROWS
                dx = OUTER_TIER_STEP; dz = OUTER_TIER_STEP
                cache = tier7HeightCache
            }
            px >= TIER8_MIN_X && px <= TIER8_MAX_X && pz >= TIER8_MIN_Z && pz <= TIER8_MAX_Z -> {
                minX = TIER8_MIN_X; minZ = TIER8_MIN_Z; cols = OUTER_TIER_COLS; rows = OUTER_TIER_ROWS
                dx = OUTER_TIER_STEP; dz = OUTER_TIER_STEP
                cache = tier8HeightCache
            }
            px >= TIER9_MIN_X && px <= TIER9_MAX_X && pz >= TIER9_MIN_Z && pz <= TIER9_MAX_Z -> {
                minX = TIER9_MIN_X; minZ = TIER9_MIN_Z; cols = OUTER_TIER_COLS; rows = OUTER_TIER_ROWS
                dx = OUTER_TIER_STEP; dz = OUTER_TIER_STEP
                cache = tier9HeightCache
            }
            px >= TIER10_MIN_X && px <= TIER10_MAX_X && pz >= TIER10_MIN_Z && pz <= TIER10_MAX_Z -> {
                minX = TIER10_MIN_X; minZ = TIER10_MIN_Z; cols = OUTER_TIER_COLS; rows = OUTER_TIER_ROWS
                dx = OUTER_TIER_STEP; dz = OUTER_TIER_STEP
                cache = tier10HeightCache
            }
            px >= TIER11_MIN_X && px <= TIER11_MAX_X && pz >= TIER11_MIN_Z && pz <= TIER11_MAX_Z -> {
                minX = TIER11_MIN_X; minZ = TIER11_MIN_Z; cols = OUTER_TIER_COLS; rows = OUTER_TIER_ROWS
                dx = OUTER_TIER_STEP; dz = OUTER_TIER_STEP
                cache = tier11HeightCache
            }
            else -> {
                var matchedVolc: VolcanoPatchSpec? = null
                var matchedVolcIdx = -1
                val vPatches = activeVolcanoPatches
                for (vi in vPatches.indices) {
                    val vp = vPatches[vi]
                    if (px >= vp.minX && px <= vp.maxX && pz >= vp.minZ && pz <= vp.maxZ) {
                        matchedVolc = vp
                        matchedVolcIdx = vi
                        break
                    }
                }
                val vInnerCache = if (matchedVolcIdx in volcanoInnerHeightCaches.indices) volcanoInnerHeightCaches[matchedVolcIdx] else null
                val vCache = if (matchedVolcIdx in volcanoPatchHeightCaches.indices) volcanoPatchHeightCaches[matchedVolcIdx] else null
                if (matchedVolc != null && matchedVolc.hasInnerPatch && vInnerCache != null &&
                    px >= matchedVolc.innerMinX && px <= matchedVolc.innerMaxX &&
                    pz >= matchedVolc.innerMinZ && pz <= matchedVolc.innerMaxZ
                ) {
                    minX = matchedVolc.innerMinX; minZ = matchedVolc.innerMinZ
                    cols = matchedVolc.innerCols; rows = matchedVolc.innerRows
                    dx = matchedVolc.innerStep; dz = matchedVolc.innerStep
                    cache = vInnerCache
                } else if (matchedVolc != null && vCache != null) {
                    minX = matchedVolc.minX; minZ = matchedVolc.minZ
                    cols = matchedVolc.cols; rows = matchedVolc.rows
                    dx = matchedVolc.step; dz = matchedVolc.step
                    cache = vCache
                } else if (px < 0f) {
                    minX = -HALF_W; minZ = -HALF_D; cols = TIER3_HALF_COLS; rows = TIER3_ROWS
                    dx = 200f; dz = 200f
                    cache = tier3LHeightCache
                } else {
                    minX = 0f; minZ = -HALF_D; cols = TIER3_HALF_COLS; rows = TIER3_ROWS
                    dx = 200f; dz = 200f
                    cache = tier3RHeightCache
                }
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
            isDonutContinentMode -> {
                if (abs(px) < DonutContinentSpec.INNER_RING_HALF_W && abs(pz) < DonutContinentSpec.INNER_RING_HALF_D) {
                    minX = if (px < 0f) -DonutContinentSpec.INNER_RING_HALF_W else 0f
                    minZ = -DonutContinentSpec.INNER_RING_HALF_D
                    cols = DonutContinentSpec.INNER_RING_HALF_COLS
                    rows = DonutContinentSpec.INNER_RING_ROWS
                    dx = DonutContinentSpec.INNER_RING_STEP
                    dz = DonutContinentSpec.INNER_RING_STEP
                    cache = if (px < 0f) tier3LHeightCache else tier3RHeightCache
                } else {
                    val colIdx = ((px + DonutContinentSpec.HALF_W) / DonutContinentSpec.OUTER_TILE_W).toInt().coerceIn(0, 3)
                    val rowIdx = if (pz < 0f) 0 else 1
                    minX = -DonutContinentSpec.HALF_W + colIdx * DonutContinentSpec.OUTER_TILE_W
                    minZ = if (rowIdx == 0) -DonutContinentSpec.HALF_D else 0f
                    cols = DonutContinentSpec.OUTER_COLS
                    rows = DonutContinentSpec.OUTER_ROWS
                    dx = DonutContinentSpec.OUTER_STEP
                    dz = DonutContinentSpec.OUTER_STEP
                    cache = when (rowIdx * 4 + colIdx) {
                        0 -> tier4HeightCache
                        1 -> tier5HeightCache
                        2 -> tier6HeightCache
                        3 -> tier7HeightCache
                        4 -> tier8HeightCache
                        5 -> tier9HeightCache
                        6 -> tier10HeightCache
                        else -> tier11HeightCache
                    }
                }
            }
            isFourContinentsMode -> {
                if (abs(px) < FourContinentsSpec.INNER_RING_HALF_W && abs(pz) < FourContinentsSpec.INNER_RING_HALF_D) {
                    minX = if (px < 0f) -FourContinentsSpec.INNER_RING_HALF_W else 0f
                    minZ = -FourContinentsSpec.INNER_RING_HALF_D
                    cols = FourContinentsSpec.INNER_RING_HALF_COLS
                    rows = FourContinentsSpec.INNER_RING_ROWS
                    dx = FourContinentsSpec.INNER_RING_STEP
                    dz = FourContinentsSpec.INNER_RING_STEP
                    cache = if (px < 0f) tier3LHeightCache else tier3RHeightCache
                } else {
                    val colIdx = ((px + FourContinentsSpec.HALF_W) / FourContinentsSpec.OUTER_TILE_W).toInt().coerceIn(0, 3)
                    val rowIdx = if (pz < 0f) 0 else 1
                    minX = -FourContinentsSpec.HALF_W + colIdx * FourContinentsSpec.OUTER_TILE_W
                    minZ = if (rowIdx == 0) -FourContinentsSpec.HALF_D else 0f
                    cols = FourContinentsSpec.OUTER_COLS
                    rows = FourContinentsSpec.OUTER_ROWS
                    dx = FourContinentsSpec.OUTER_STEP
                    dz = FourContinentsSpec.OUTER_STEP
                    cache = when (rowIdx * 4 + colIdx) {
                        0 -> tier4HeightCache
                        1 -> tier5HeightCache
                        2 -> tier6HeightCache
                        3 -> tier7HeightCache
                        4 -> tier8HeightCache
                        5 -> tier9HeightCache
                        6 -> tier10HeightCache
                        else -> tier11HeightCache
                    }
                }
            }
            isCentralSeaMode -> {
                if (abs(px) < CentralSeaSpec.INNER_RING_HALF_W && abs(pz) < CentralSeaSpec.INNER_RING_HALF_D) {
                    minX = if (px < 0f) -CentralSeaSpec.INNER_RING_HALF_W else 0f
                    minZ = -CentralSeaSpec.INNER_RING_HALF_D
                    cols = CentralSeaSpec.INNER_RING_HALF_COLS
                    rows = CentralSeaSpec.INNER_RING_ROWS
                    dx = CentralSeaSpec.INNER_RING_STEP
                    dz = CentralSeaSpec.INNER_RING_STEP
                    cache = if (px < 0f) tier3LHeightCache else tier3RHeightCache
                } else {
                    val colIdx = ((px + CentralSeaSpec.HALF_W) / CentralSeaSpec.OUTER_TILE_W).toInt().coerceIn(0, 3)
                    val rowIdx = if (pz < 0f) 0 else 1
                    minX = -CentralSeaSpec.HALF_W + colIdx * CentralSeaSpec.OUTER_TILE_W
                    minZ = if (rowIdx == 0) -CentralSeaSpec.HALF_D else 0f
                    cols = CentralSeaSpec.OUTER_COLS
                    rows = CentralSeaSpec.OUTER_ROWS
                    dx = CentralSeaSpec.OUTER_STEP
                    dz = CentralSeaSpec.OUTER_STEP
                    cache = when (rowIdx * 4 + colIdx) {
                        0 -> tier4HeightCache
                        1 -> tier5HeightCache
                        2 -> tier6HeightCache
                        3 -> tier7HeightCache
                        4 -> tier8HeightCache
                        5 -> tier9HeightCache
                        6 -> tier10HeightCache
                        else -> tier11HeightCache
                    }
                }
            }
            isRealEarthMode -> {
                if (abs(px) < RealEarthSpec.INNER_RING_HALF_W && abs(pz) < RealEarthSpec.INNER_RING_HALF_D) {
                    minX = if (px < 0f) -RealEarthSpec.INNER_RING_HALF_W else 0f
                    minZ = -RealEarthSpec.INNER_RING_HALF_D
                    cols = RealEarthSpec.INNER_RING_HALF_COLS
                    rows = RealEarthSpec.INNER_RING_ROWS
                    dx = RealEarthSpec.INNER_RING_STEP
                    dz = RealEarthSpec.INNER_RING_STEP
                    cache = if (px < 0f) tier3LHeightCache else tier3RHeightCache
                } else {
                    val colIdx = ((px + RealEarthSpec.HALF_W) / RealEarthSpec.OUTER_TILE_W).toInt().coerceIn(0, 3)
                    val rowIdx = if (pz < 0f) 0 else 1
                    minX = -RealEarthSpec.HALF_W + colIdx * RealEarthSpec.OUTER_TILE_W
                    minZ = if (rowIdx == 0) -RealEarthSpec.HALF_D else 0f
                    cols = RealEarthSpec.OUTER_COLS
                    rows = RealEarthSpec.OUTER_ROWS
                    dx = RealEarthSpec.OUTER_STEP
                    dz = RealEarthSpec.OUTER_STEP
                    cache = when (rowIdx * 4 + colIdx) {
                        0 -> tier4HeightCache
                        1 -> tier5HeightCache
                        2 -> tier6HeightCache
                        3 -> tier7HeightCache
                        4 -> tier8HeightCache
                        5 -> tier9HeightCache
                        6 -> tier10HeightCache
                        else -> tier11HeightCache
                    }
                }
            }
            isSupercontinentMode -> {
                if (px >= -SUPER_OUTER_MAX_X && px <= SUPER_OUTER_MAX_X && pz >= -SUPER_OUTER_MAX_Z && pz <= SUPER_OUTER_MAX_Z) {
                    val colIdx = ((px + SUPER_OUTER_MAX_X) / SUPER_OUTER_TILE_W).toInt().coerceIn(0, 3)
                    val rowIdx = if (pz < 0f) 0 else 1
                    minX = -SUPER_OUTER_MAX_X + colIdx * SUPER_OUTER_TILE_W
                    minZ = if (rowIdx == 0) -SUPER_OUTER_MAX_Z else 0f
                    cols = SUPER_OUTER_COLS; rows = SUPER_OUTER_ROWS
                    dx = SUPER_OUTER_STEP; dz = SUPER_OUTER_STEP
                    cache = when (rowIdx * 4 + colIdx) {
                        0 -> tier4HeightCache
                        1 -> tier5HeightCache
                        2 -> tier6HeightCache
                        3 -> tier7HeightCache
                        4 -> tier8HeightCache
                        5 -> tier9HeightCache
                        6 -> tier10HeightCache
                        else -> tier11HeightCache
                    }
                } else if (px < 0f) {
                    minX = -SUPER_HALF_W; minZ = -SUPER_HALF_D
                    cols = SUPER_TIER3_HALF_COLS; rows = SUPER_TIER3_ROWS
                    dx = 600f; dz = 600f
                    cache = tier3LHeightCache
                } else {
                    minX = 0f; minZ = -SUPER_HALF_D
                    cols = SUPER_TIER3_HALF_COLS; rows = SUPER_TIER3_ROWS
                    dx = 600f; dz = 600f
                    cache = tier3RHeightCache
                }
            }
            px >= TIER4_MIN_X && px <= TIER4_MAX_X && pz >= TIER4_MIN_Z && pz <= TIER4_MAX_Z -> {
                minX = TIER4_MIN_X; minZ = TIER4_MIN_Z; cols = OUTER_TIER_COLS; rows = OUTER_TIER_ROWS
                dx = OUTER_TIER_STEP; dz = OUTER_TIER_STEP
                cache = tier4HeightCache
            }
            px >= TIER5_MIN_X && px <= TIER5_MAX_X && pz >= TIER5_MIN_Z && pz <= TIER5_MAX_Z -> {
                minX = TIER5_MIN_X; minZ = TIER5_MIN_Z; cols = OUTER_TIER_COLS; rows = OUTER_TIER_ROWS
                dx = OUTER_TIER_STEP; dz = OUTER_TIER_STEP
                cache = tier5HeightCache
            }
            px >= TIER6_MIN_X && px <= TIER6_MAX_X && pz >= TIER6_MIN_Z && pz <= TIER6_MAX_Z -> {
                minX = TIER6_MIN_X; minZ = TIER6_MIN_Z; cols = OUTER_TIER_COLS; rows = OUTER_TIER_ROWS
                dx = OUTER_TIER_STEP; dz = OUTER_TIER_STEP
                cache = tier6HeightCache
            }
            px >= TIER7_MIN_X && px <= TIER7_MAX_X && pz >= TIER7_MIN_Z && pz <= TIER7_MAX_Z -> {
                minX = TIER7_MIN_X; minZ = TIER7_MIN_Z; cols = OUTER_TIER_COLS; rows = OUTER_TIER_ROWS
                dx = OUTER_TIER_STEP; dz = OUTER_TIER_STEP
                cache = tier7HeightCache
            }
            px >= TIER8_MIN_X && px <= TIER8_MAX_X && pz >= TIER8_MIN_Z && pz <= TIER8_MAX_Z -> {
                minX = TIER8_MIN_X; minZ = TIER8_MIN_Z; cols = OUTER_TIER_COLS; rows = OUTER_TIER_ROWS
                dx = OUTER_TIER_STEP; dz = OUTER_TIER_STEP
                cache = tier8HeightCache
            }
            px >= TIER9_MIN_X && px <= TIER9_MAX_X && pz >= TIER9_MIN_Z && pz <= TIER9_MAX_Z -> {
                minX = TIER9_MIN_X; minZ = TIER9_MIN_Z; cols = OUTER_TIER_COLS; rows = OUTER_TIER_ROWS
                dx = OUTER_TIER_STEP; dz = OUTER_TIER_STEP
                cache = tier9HeightCache
            }
            px >= TIER10_MIN_X && px <= TIER10_MAX_X && pz >= TIER10_MIN_Z && pz <= TIER10_MAX_Z -> {
                minX = TIER10_MIN_X; minZ = TIER10_MIN_Z; cols = OUTER_TIER_COLS; rows = OUTER_TIER_ROWS
                dx = OUTER_TIER_STEP; dz = OUTER_TIER_STEP
                cache = tier10HeightCache
            }
            px >= TIER11_MIN_X && px <= TIER11_MAX_X && pz >= TIER11_MIN_Z && pz <= TIER11_MAX_Z -> {
                minX = TIER11_MIN_X; minZ = TIER11_MIN_Z; cols = OUTER_TIER_COLS; rows = OUTER_TIER_ROWS
                dx = OUTER_TIER_STEP; dz = OUTER_TIER_STEP
                cache = tier11HeightCache
            }
            else -> {
                var matchedVolc: VolcanoPatchSpec? = null
                var matchedVolcIdx = -1
                val vPatches = activeVolcanoPatches
                for (vi in vPatches.indices) {
                    val vp = vPatches[vi]
                    if (px >= vp.minX && px <= vp.maxX && pz >= vp.minZ && pz <= vp.maxZ) {
                        matchedVolc = vp
                        matchedVolcIdx = vi
                        break
                    }
                }
                val vInnerCache = if (matchedVolcIdx in volcanoInnerHeightCaches.indices) volcanoInnerHeightCaches[matchedVolcIdx] else null
                val vCache = if (matchedVolcIdx in volcanoPatchHeightCaches.indices) volcanoPatchHeightCaches[matchedVolcIdx] else null
                if (matchedVolc != null && matchedVolc.hasInnerPatch && vInnerCache != null &&
                    px >= matchedVolc.innerMinX && px <= matchedVolc.innerMaxX &&
                    pz >= matchedVolc.innerMinZ && pz <= matchedVolc.innerMaxZ
                ) {
                    minX = matchedVolc.innerMinX; minZ = matchedVolc.innerMinZ
                    cols = matchedVolc.innerCols; rows = matchedVolc.innerRows
                    dx = matchedVolc.innerStep; dz = matchedVolc.innerStep
                    cache = vInnerCache
                } else if (matchedVolc != null && vCache != null) {
                    minX = matchedVolc.minX; minZ = matchedVolc.minZ
                    cols = matchedVolc.cols; rows = matchedVolc.rows
                    dx = matchedVolc.step; dz = matchedVolc.step
                    cache = vCache
                } else if (px < 0f) {
                    minX = -HALF_W; minZ = -HALF_D; cols = TIER3_HALF_COLS; rows = TIER3_ROWS
                    dx = 200f; dz = 200f
                    cache = tier3LHeightCache
                } else {
                    minX = 0f; minZ = -HALF_D; cols = TIER3_HALF_COLS; rows = TIER3_ROWS
                    dx = 200f; dz = 200f
                    cache = tier3RHeightCache
                }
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
        if (isDonutContinentMode && distance > 96000f) {
            return "도넛 초대륙 지도" to "안쪽 원형 내해 + 바깥쪽 사방 대양을 품은 초대형 도넛 대륙 · 24개 도시 · 12대 강 · 16대 호수"
        }
        if (isFourContinentsMode && distance > 82000f) {
            return "사대 대륙 지도" to "바다로 둘러싸인 4개 독립 대륙 · 각 대륙 중앙 내해 육지 1/4 규모 · 8대 강 · 12대 호수"
        }
        if (isCentralSeaMode && distance > 68000f) {
            return "중앙 내해 대륙 지도" to "3:2 원형 내해 대륙 · 9개 대륙 합산 10배 규모 온대 육지 · 8대 강 · 12대 호수"
        }
        if (isRealEarthMode && distance > 110000f) {
            return "실제 지구 대륙 지도 (1/1,000)" to "실제 지구본 대륙 형태 · 7대륙 · 실제 육지 면적 1/1,000 (~148,940 km²)"
        }
        if (!isRealEarthMode && !isCentralSeaMode && !isFourContinentsMode && !isDonutContinentMode && distance > 31000f) {
            return if (isSupercontinentMode) {
                "단일 초대륙 지도" to "9개 대륙 합산 규모 단일 온대 초대륙 · 16대 강 · 20대 호수"
            } else {
                "대륙 세계 지도" to "동일 크기 9대륙 · 각기 다른 대륙 형태 · 초정밀 다대륙 월드"
            }
        }
        if (hasLockedCentralVillage) {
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
        if (distance < 420f && abs(x - ARMOR_WORKSHOP_X) < ARMOR_WORKSHOP_HALF_W + 22f && abs(z - ARMOR_WORKSHOP_Z) < ARMOR_WORKSHOP_HALF_D + 22f) {
            return "아노 갑옷 제작소" to "7단 계단식 벽돌 박공 갑옷 길드관 · 청동 구리 종탑·강철 흉갑 간판 · 4.8m 수력 물레방아 트립해머 대장간·벌집 가마 · 목조 갑주 전시장(풀플레이트 5기) · 시험대·구리 돔 우물 · 갑옷 장인 8명"
        }
        if (distance < 420f && abs(x - ARROW_WORKSHOP_X) < ARROW_WORKSHOP_HALF_W + 22f && abs(z - ARROW_WORKSHOP_Z) < ARROW_WORKSHOP_HALF_D + 22f) {
            return "아노 화살 제작소" to "왕립 궁시 공방 · 개방형 화살 깃·촉 작업장 · 주목나무 활 건조관 · 시험 사격 과녁 · 화살 보급 마차 · 궁시 장인"
        }
        if (distance < 420f && abs(x - PIKE_WORKSHOP_X) < PIKE_WORKSHOP_HALF_W + 22f && abs(z - PIKE_WORKSHOP_Z) < PIKE_WORKSHOP_HALF_D + 22f) {
            return "아노 장창 제작소" to "왕립 장창 공방 · 창날 화덕·모루·담금질 수조 · 물푸레 창대 작업대 · 장창·할버드 진열관 · 군수 장창 마차 · 장창 장인"
        }
        if (distance < 420f && abs(x - CANNON_WORKSHOP_X) < CANNON_WORKSHOP_HALF_W + 22f && abs(z - CANNON_WORKSHOP_Z) < CANNON_WORKSHOP_HALF_D + 22f) {
            return "아노 대포 제작소" to "초정밀 청동 주조 로툰다·구리 립 돔·도가니 호이스트 · 16.2m 팔각 굴뚝 · 톱니바퀴 수직 천공탑·반사로·주조 구덩이(실시간 불꽃) · 철도 턴테이블 · 요새 시사 포대·청동 대포 3문 · 주조공 8명"
        }
        if (distance < 420f && abs(x - UNIVERSITY_X) < UNIVERSITY_HALF_W + 22f && abs(z - UNIVERSITY_Z) < UNIVERSITY_HALF_D + 22f) {
            return "아노 대학교" to "U자형 신고전주의 왕립 종합대학교 · 코린트 석주 본관·청록 구리 돔 · 왕립 대도서관·회랑 · 학자의 분수대 · 야외 원형 철학 강연장 · 교수와 학생"
        }
        if (distance < 420f && abs(x - RESEARCH_INSTITUTE_X) < RESEARCH_INSTITUTE_HALF_W + 22f && abs(z - RESEARCH_INSTITUTE_Z) < RESEARCH_INSTITUTE_HALF_D + 22f) {
            return "아노 연구소" to "12각 왕립 과학연구소 · 회전 황동 천문대 돔·대형 망원경 · 혼천의·행성 오러리 · 유리 식물 온실·연금술 증류대 · 전자기 관측탑 · 과학자"
        }
        if (distance < 420f && abs(x - SANCTUARY_X) < SANCTUARY_HALF_W + 22f && abs(z - SANCTUARY_Z) < SANCTUARY_HALF_D + 22f) {
            return "아노 성소" to "십자형 백대리석 대성소 · 12잎 스테인드글라스 장미창 · 쌍둥이 종탑·플라잉 버트레스 · 서쪽 축복 수조 · 동쪽 성유물 정자 · 사제와 순례자"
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
        if (distance < 420f && abs(x - BRICK_FACTORY_X) < BRICK_FACTORY_HALF_W + 22f && abs(z - BRICK_FACTORY_Z) < BRICK_FACTORY_HALF_D + 22f) {
            return "아노 벽돌 공장" to "호프만 연속 윤요(3연 아치 불꽃 가마) · 대형 벽돌 굴뚝 · 점토 성형관·반죽기·수비 수조 · 생벽돌 건조장 2동 · 가마 레일·화차 · 벽돌 마차"
        }
        if (distance < 420f && abs(x - ENGINEER_CAMP_X) < ENGINEER_CAMP_HALF_W + 22f && abs(z - ENGINEER_CAMP_Z) < ENGINEER_CAMP_HALF_D + 22f) {
            return "아노 공병 훈련소" to "8각 석조 요새 본관·구리 측량 돔 · 아치형 배럴볼트 공병 조립고 · 도하 부교 수로·항타기 · 토루·개비온·거마 · 왕립 공병 8명"
        }
        if (distance < 420f && abs(x - SCOUT_CAMP_X) < SCOUT_CAMP_HALF_W + 22f && abs(z - SCOUT_CAMP_Z) < SCOUT_CAMP_HALF_D + 22f) {
            return "아노 척후병 훈련소" to "통나무 목책 · 고상식 정찰 본부 · 14.5m 격자 목조 봉화 망루(실시간 불꽃) · 야전 천막·모닥불 · 전서구장 · 장애물·과녁 훈련장 · 척후병 8명"
        }
        if (distance < 420f && abs(x - TAVERN_X) < TAVERN_HALF_W + 22f && abs(z - TAVERN_Z) < TAVERN_HALF_D + 22f) {
            return "아노 주점" to "벨 에포크 와인빛 벽돌 대주점 · 4면 시계·청동 종탑 · 쌍둥이 구리 양조관·황동 생맥주 바 · 8각 밴드스탠드 정자·파라솔 비어가든 · 통구이 화덕(실시간 불꽃) · 오크통 분수대 · 주점 직원·손님 10명"
        }
        if (distance < 420f && abs(x - ARCHAEOLOGY_ACADEMY_X) < ARCHAEOLOGY_ACADEMY_HALF_W + 22f && abs(z - ARCHAEOLOGY_ACADEMY_Z) < ARCHAEOLOGY_ACADEMY_HALF_D + 22f) {
            return "아노 고고학자 양성소" to "신고전주의 사암 본관·청동 채광 돔 · 목조 유물·화석 복원관 · 야외 발굴 실습장(공룡 골격·고대 석주·측량 격자·탐사 천막) · 측량 데오돌라이트·유물 세척 수조·탐사 마차 · 고고학자·훈련생 10명"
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
        if (distance < 420f && abs(x - CARRIAGE_WORKSHOP_X) < CARRIAGE_WORKSHOP_HALF_W + 20f && abs(z - CARRIAGE_WORKSHOP_Z) < CARRIAGE_WORKSHOP_HALF_D + 20f) {
            return "아노 마차 제작소" to "2층 반목조 마차 조립 본관 · 수레바퀴·철테 대장간 · 왕실 금장 마차·조립 차대·포장 상단 마차·2륜 전령 마차 · 마차 장인"
        }
        if (distance < 420f && abs(x - MUSHROOM_FARM_X) < MUSHROOM_FARM_HALF_W + 20f && abs(z - MUSHROOM_FARM_Z) < MUSHROOM_FARM_HALF_D + 20f) {
            return "아노 버섯 재배장" to "반목조 균사 접종·건조 본관·구리 환기탑 · 분무 버섯 재배사 2동 · 덩굴 파고라 참나무 표고 원목장 · 석조 침수 수조·펌프 · 건조 가랜드·황동 저울·수확 수레"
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
            return "아노 양조장" to "보르도 2층 석조·반목조 샤토 양조 본관 · 청동 종탑·쌍둥이 구리 증류기 · 대형 나사 포도 압착기 · 오크 발효조 3기 · 16기 오크통 숙성고 · 포도 덩굴 병입 파고라 · 4륜 와인 마차 · 양조사"
        }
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
        if (distance < 660f) {
            for (fs in fossilSites) {
                if (hypot(x - fs.x, z - fs.z) < max(fs.rx, fs.rz) + 30f) {
                    return fs.nameKo to fs.subtitleKo
                }
            }
            for (rs in ruinsSites) {
                if (hypot(x - rs.x, z - rs.z) < max(rs.rx, rs.rz) + 30f) {
                    return rs.nameKo to rs.subtitleKo
                }
            }
        }
        if (distance < 780f) {
            for (sb in riverSandbarSites) {
                if (abs(x - sb.x) <= sb.boundR && abs(z - sb.z) <= sb.boundR && sb.organicNormDist(x, z) < 1.05f) {
                    return sb.nameKo to sb.subtitleKo
                }
            }
        }
        if (distance < 2100f) {
            var nearestReef: CoralReefSpec? = null
            var nearestReefDist = Float.MAX_VALUE
            if (distance < 780f) {
                for (cr in coralReefSites) {
                    val d = hypot(x - cr.x, z - cr.z)
                    if (d < cr.radius + 75f && d < nearestReefDist) {
                        nearestReefDist = d
                        nearestReef = cr
                    }
                }
            }
            val hotspot = findOceanHotspotAt(x, z, extraRadius = 175f)
            val hotspotDist = if (hotspot != null) hypot(x - hotspot.x, z - hotspot.z) else Float.MAX_VALUE
            if (nearestReef != null && nearestReefDist <= hotspotDist) {
                return nearestReef.nameKo to nearestReef.subtitleKo
            }
            if (hotspot != null) {
                return hotspot.nameKo to hotspot.subtitleKo
            }
        }
        if (distance < 1350f) {
            val freshHotspot = findFreshwaterHotspotAt(x, z, extraRadius = 85f)
            if (freshHotspot != null) {
                return freshHotspot.nameKo to freshHotspot.subtitleKo
            }
        }
        if (distance < 1150f) {
            val wildHotspot = findWildlifeHotspotAt(x, z, extraRadius = 72f)
            if (wildHotspot != null) {
                return wildHotspot.nameKo to wildHotspot.subtitleKo
            }
        }
        if (hasLockedCentralVillage && abs(x) < 160f && abs(z) < 150f && distance < 320f) {
            return "아노 1800 왕관 마을" to "아우렐리아 중앙 온대 평원"
        }
        if (hasLockedCentralVillage && distance < 480f && isNearCitadelWall(x, z, halfCorridor = 18f)) {
            for (node in citadelWallPlan.allNodes) {
                if (node.isGate && node.gateNameKo != null && hypot(x - node.x, z - node.z) < 26f) {
                    return node.gateNameKo to "아우렐리아 왕립 외성벽 · 쌍둥이 석조 성문 망루 · 아치형 통행문 · 왕실 깃발"
                }
            }
            return "아우렐리아 왕립 외성벽" to "왕관 마을과 외곽 지구를 두르는 석조 성벽 · 성가퀴 흉벽 · 원형·사각 망루 · 수변 보루"
        }
        if (distance < 680f) {
            if (hasLockedCentralVillage) {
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
        val nearUninhabited = findUninhabitedIslandAt(x, z)
        if (nearUninhabited != null && distance < 5200f) {
            return nearUninhabited.nameKo to nearUninhabited.subtitleKo
        }
        val region = if (isDonutContinentMode) {
            DonutContinentSpec.regionNameAt(x, z, continentMask(x, z))
        } else if (isFourContinentsMode) {
            FourContinentsSpec.regionNameAt(x, z, continentMask(x, z))
        } else if (isCentralSeaMode) {
            CentralSeaSpec.regionNameAt(x, z, continentMask(x, z))
        } else if (isRealEarthMode) {
            RealEarthSpec.regionNameAt(x, z, continentMask(x, z))
        } else if (isSupercontinentMode) {
            SupercontinentSpec.provinceNameAt(x, z, continentMask(x, z))
        } else {
            when {
                nearUninhabited != null -> nearUninhabited.nameKo
                hypot(x - IGNIS_X, z - IGNIS_Z) < 1050f -> "이그니스 화산섬"
                hypot(x - PELAGIA_X, z - PELAGIA_Z) < 1850f -> "펠라기아 산호군도"
                z < -19000f + POLAR_NORTH_DZ && abs(x - POLAR_NORTH_DX) < 9200f -> "북극 빙산군도"
                z > 19000f + POLAR_SOUTH_DZ && abs(x - POLAR_SOUTH_DX) < 11800f -> "남극 빙하대륙"
                x in TIER4_MIN_X..TIER4_MAX_X && z in TIER4_MIN_Z..TIER4_MAX_Z -> "노르드하임 대륙"
                x in TIER5_MIN_X..TIER5_MAX_X && z in TIER5_MIN_Z..TIER5_MAX_Z -> "솔라리스 대륙"
                x in TIER6_MIN_X..TIER6_MAX_X && z in TIER6_MIN_Z..TIER6_MAX_Z -> "사하라니아 대륙"
                x in TIER7_MIN_X..TIER7_MAX_X && z in TIER7_MIN_Z..TIER7_MAX_Z -> "아마존 대우림 대륙"
                x in TIER8_MIN_X..TIER8_MAX_X && z in TIER8_MIN_Z..TIER8_MAX_Z -> "발레리아 대륙"
                x in TIER9_MIN_X..TIER9_MAX_X && z in TIER9_MIN_Z..TIER9_MAX_Z -> "실바니아 대륙"
                x in TIER10_MIN_X..TIER10_MAX_X && z in TIER10_MIN_Z..TIER10_MAX_Z -> "아발론 대륙"
                x in TIER11_MIN_X..TIER11_MAX_X && z in TIER11_MIN_Z..TIER11_MAX_Z -> "엘도리아 대륙"
                abs(x) < 6600f && abs(z) < 5400f -> "아우렐리아 대륙"
                else -> "대양 해역"
            }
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
