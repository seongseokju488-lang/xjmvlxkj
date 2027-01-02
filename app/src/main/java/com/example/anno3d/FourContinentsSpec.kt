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
 * Geographic specification for the "사대 대륙" (Four Continents / Ocean Archipelago) map mode.
 *
 * World architecture & area calibration:
 * - Central Sea landmass = 126,000 * 84,000 - pi * 25,200^2 ≈ 8,588.96M sq units.
 * - Target per-continent landmass = 1/4 of Central Sea landmass ≈ 2,147.24M sq units each.
 * - World canvas: 168,000 x 112,000 (exact 3:2 ratio). Total canvas area = 18,816M sq units
 *   (~45.6% land / ~54.4% open ocean).
 * - Four unmistakably distinct continental silhouettes separated by wide navigable central ocean
 *   straits (x = 0, z = 0) and completely surrounded on all four outer edges by open ocean:
 *     1. NW (아우렐리아 북서 대륙): Sweeping Crescent Gulf opening South with stout West arm & SE royal peninsula
 *     2. NE (발레리아 북동 대륙): Diagonal SW-to-NE S-Wing with Northern Fjord Cape, NW fjord bight & SE gulf
 *     3. SW (아발론 남서 대륙): Broad Triangular Shield wide across the North, tapering boldly to a Southern Horn
 *     4. SE (엘도리아 남동 대륙): Twin-Claw Isthmus with tall Western heartland & forked Eastern arms around a deep Eastern Gulf
 *
 * Graphics & Resolution:
 * - Uses 100% locked-zone sunlit temperate Anno-1800 PBR graphics (isTemperateUnifiedStyle = true).
 * - Seamless 200u uniform 13-tier terrain mesh across the entire 168,000 x 112,000 world
 *   (59,291 verts/tile, stitching 4x cleanly to Tier 2's 50u with zero T-junctions).
 */
internal object FourContinentsSpec {

    const val WORLD_WIDTH = 168_000f
    const val WORLD_DEPTH = 112_000f
    const val HALF_W = WORLD_WIDTH * 0.5f   // 84,000f
    const val HALF_D = WORLD_DEPTH * 0.5f   // 56,000f

    // Seamless 200u multi-tier mesh constants (every boundary is an exact multiple of 200u, <= 59,291 verts/tile!)
    const val INNER_RING_HALF_W = 42_000f
    const val INNER_RING_HALF_D = 28_000f
    const val INNER_RING_STEP = 200f
    const val INNER_RING_HALF_COLS = 210
    const val INNER_RING_ROWS = 280

    const val OUTER_TILE_W = 42_000f
    const val OUTER_TILE_D = 56_000f
    const val OUTER_STEP = 200f
    const val OUTER_COLS = 210
    const val OUTER_ROWS = 280

    const val SPAWN_DISTANCE = 360f

    class SdfLobe(
        val cx: Float,
        val cz: Float,
        val rx: Float,
        val rz: Float,
        rot: Float
    ) {
        val invRx: Float = 1f / rx
        val invRz: Float = 1f / rz
        val cosRot: Float = cos(rot)
        val sinRot: Float = sin(rot)
        val geomR: Float = sqrt(rx * rz)

        fun eval(x: Float, z: Float): Float {
            val dx = x - cx
            val dz = z - cz
            val lx = (dx * cosRot + dz * sinRot) * invRx
            val lz = (-dx * sinRot + dz * cosRot) * invRz
            return (1f - sqrt(lx * lx + lz * lz)) * geomR
        }
    }

    class ContinentDef(
        val id: String,
        val nameKo: String,
        val cx: Float,
        val cz: Float,
        val landLobes: Array<SdfLobe>,
        val bayCarves: Array<SdfLobe>,
        val unionSmoothK: Float,
        val carveSmoothK: Float,
        val contourOffset: Float,
        val coastSeed: Float
    )

    data class ContinentCity(
        val id: String,
        val continentId: String,
        val nameKo: String,
        val x: Float,
        val z: Float,
        val scale: Float,
        val houses: Int,
        val isCoastalPort: Boolean
    )

    // 1. NW: Sweeping Crescent Gulf opening southward — broad northern arch, stout western downward arm,
    //    prominent southeastern royal peninsula, and a deep turquoise southern bay.
    val NW = ContinentDef(
        id = "fc_nw",
        nameKo = "아우렐리아 북서 대륙",
        cx = -44_000f,
        cz = -35_000f,
        landLobes = arrayOf(
            SdfLobe(-44_000f, -37_500f, 30_000f, 13_500f, 0.06f),   // Northern sweeping arch
            SdfLobe(-62_500f, -24_000f, 14_500f, 20_500f, -0.14f),  // Stout western arm stretching south
            SdfLobe(-22_500f, -22_500f, 15_500f, 14_500f, 0.40f),   // Southeastern royal peninsula
            SdfLobe(-70_000f, -36_000f, 9_500f, 11_000f, 0.18f)     // Far northwestern headland
        ),
        bayCarves = arrayOf(
            SdfLobe(-43_500f, -11_000f, 17_500f, 16_500f, -0.04f),  // Deep Crescent Gulf from the south
            SdfLobe(-28_000f, -51_500f, 12_000f, 8_500f, 0.14f)     // Northern coastal cove
        ),
        unionSmoothK = 6_800f,
        carveSmoothK = 5_200f,
        contourOffset = 780f,
        coastSeed = 1.15f
    )

    // 2. NE: Diagonal SW-to-NE S-Wing / Fjord Cape — long diagonal continental spine slashing SW -> NE,
    //    towering northern fjord cape, bulbous eastern headland, tapered SW boot, deep NW fjord & SE gulf.
    val NE = ContinentDef(
        id = "fc_ne",
        nameKo = "발레리아 북동 대륙",
        cx = 44_500f,
        cz = -29_500f,
        landLobes = arrayOf(
            SdfLobe(43_500f, -28_500f, 32_000f, 14_000f, -0.48f),   // Sweeping diagonal SW->NE spine
            SdfLobe(49_500f, -42_000f, 18_500f, 11_000f, 0.18f),    // Towering northern fjord cape
            SdfLobe(66_000f, -31_000f, 13_500f, 15_000f, -0.14f),   // Eastern bulbous headland
            SdfLobe(21_000f, -16_500f, 14_500f, 10_000f, -0.36f)    // Tapered SW boot peninsula
        ),
        bayCarves = arrayOf(
            SdfLobe(19_500f, -41_000f, 18_000f, 14_500f, 0.18f),    // Wide NW Fjord Bight
            SdfLobe(60_500f, -9_500f, 20_000f, 13_500f, -0.12f)     // Deep SE Open Gulf
        ),
        unionSmoothK = 7_000f,
        carveSmoothK = 5_400f,
        contourOffset = 1_000f,
        coastSeed = 3.42f
    )

    // 3. SW: Bold Triangular Shield & Southern Horn — broad wide northern plateau spanning west-to-east,
    //    tapering decisively southward into a dramatic southern horn flanked by wide SW and SE bights.
    val SW = ContinentDef(
        id = "fc_sw",
        nameKo = "아발론 남서 대륙",
        cx = -42_000f,
        cz = 24_000f,
        landLobes = arrayOf(
            SdfLobe(-42_500f, 19_000f, 35_000f, 13_800f, -0.04f),   // Broad northern continental shelf
            SdfLobe(-41_500f, 28_500f, 24_500f, 16_000f, 0.10f),    // Central triangular shield body
            SdfLobe(-37_500f, 41_000f, 13_500f, 11_000f, 0.24f),    // Tapered Southern Horn cape
            SdfLobe(-68_500f, 20_000f, 11_500f, 10_500f, -0.28f)    // Rugged northwestern promontory
        ),
        bayCarves = arrayOf(
            SdfLobe(-70_000f, 44_000f, 20_500f, 16_500f, 0.22f),    // Sweeping SW Bight accentuating triangle
            SdfLobe(-13_500f, 43_000f, 16_500f, 15_500f, -0.20f),   // Sweeping SE Bight accentuating triangle
            SdfLobe(-41_500f, 4_500f, 10_500f, 6_000f, 0.0f)        // Shallow northern strait bay
        ),
        unionSmoothK = 6_800f,
        carveSmoothK = 5_200f,
        contourOffset = 1_450f,
        coastSeed = 5.87f
    )

    // 4. SE: Twin-Claw Isthmus & Deep Eastern Gulf — tall western heartland mass joined via central isthmus
    //    to forked northeastern & southeastern pincer arms embracing a deep turquoise eastern gulf.
    val SE = ContinentDef(
        id = "fc_se",
        nameKo = "엘도리아 남동 대륙",
        cx = 29_500f,
        cz = 29_500f,
        landLobes = arrayOf(
            SdfLobe(26_500f, 29_000f, 17_200f, 22_500f, 0.08f),     // Tall western heartland mass
            SdfLobe(43_500f, 29_500f, 15_000f, 11_800f, -0.05f),    // Central connecting isthmus
            SdfLobe(60_000f, 17_500f, 17_800f, 10_400f, -0.20f),    // Hooked northeastern arm
            SdfLobe(60_500f, 42_000f, 17_800f, 10_800f, 0.22f)      // Broad southeastern claw arm
        ),
        bayCarves = arrayOf(
            SdfLobe(74_000f, 29_500f, 21_000f, 10_800f, 0.0f),      // Deep Eastern Open-Sea Gulf between pincers
            SdfLobe(44_000f, 9_000f, 11_000f, 9_800f, 0.04f),       // Northern Isthmus Bay
            SdfLobe(44_000f, 50_500f, 11_800f, 9_800f, -0.06f)      // Southern Isthmus Bay
        ),
        unionSmoothK = 6_600f,
        carveSmoothK = 5_000f,
        contourOffset = 1_150f,
        coastSeed = 8.21f
    )

    val continents: Array<ContinentDef> = arrayOf(NW, NE, SW, SE)

    private fun sMax(a: Float, b: Float, k: Float): Float {
        val h = max(k - abs(a - b), 0f) / k
        return max(a, b) + h * h * k * 0.25f
    }

    private fun sSub(land: Float, bay: Float, k: Float): Float {
        val nb = -bay
        val h = max(k - abs(land - nb), 0f) / k
        return min(land, nb) - h * h * k * 0.25f
    }

    private fun coastWarp(x: Float, z: Float, seed: Float): Float {
        val w1 = sin(x * 0.00021f + z * 0.00014f + seed) * cos(z * 0.00023f - x * 0.00012f + seed * 1.7f)
        val w2 = sin(x * 0.00047f - z * 0.00039f + seed * 2.3f) * cos(x * 0.00033f + z * 0.00051f - seed * 0.9f)
        val w3 = sin(x * 0.00105f + z * 0.00088f - seed * 1.3f) * cos(z * 0.00112f - x * 0.00076f + seed * 2.9f)
        return w1 * 2_250f + w2 * 1_100f + w3 * 440f
    }

    private fun evalSingleContinentSignedDist(x: Float, z: Float, c: ContinentDef): Float {
        val lobes = c.landLobes
        var d = lobes[0].eval(x, z)
        for (i in 1 until lobes.size) {
            d = sMax(d, lobes[i].eval(x, z), c.unionSmoothK)
        }
        val bays = c.bayCarves
        for (i in bays.indices) {
            d = sSub(d, bays[i].eval(x, z), c.carveSmoothK)
        }
        d += coastWarp(x, z, c.coastSeed) + c.contourOffset

        // Guarantee clean navigable ocean margins around all 4 quadrants and outer world edges via smooth SDF box intersection
        val distCentralX = abs(x)
        val distCentralZ = abs(z)
        val distOuterX = HALF_W - abs(x)
        val distOuterZ = HALF_D - abs(z)
        val minWaterMarginX = if (distCentralX < distOuterX) distCentralX else distOuterX
        val minWaterMarginZ = if (distCentralZ < distOuterZ) distCentralZ else distOuterZ
        val boxLimitX = minWaterMarginX - 4_600f
        val boxLimitZ = minWaterMarginZ - 3_600f
        d = sSub(d, -boxLimitX, 2_800f)
        d = sSub(d, -boxLimitZ, 2_400f)
        return d
    }

    /**
     * Smooth C1 signed land mask across all 4 distinctly shaped continents:
     * - Strictly > 0 on the 4 unique organic continents (each ~2,147M sq u = 1/4 of Central Sea landmass).
     * - Strictly < 0 across the central crossroads ocean, inter-continental straits, and all 4 outer ocean borders.
     */
    fun evalLandMask(x: Float, z: Float): Float {
        val c = if (z < 0f) {
            if (x < 0f) NW else NE
        } else {
            if (x < 0f) SW else SE
        }
        val d = evalSingleContinentSignedDist(x, z, c)
        return if (d >= 0f) {
            val u = (d / 8_200f).coerceIn(0f, 1f)
            val ease = u * (2f - u)
            0.008f + 0.912f * ease
        } else {
            val u = (-d / 9_500f).coerceIn(0f, 1f)
            val ease = u * (2f - u)
            -(0.008f + 0.872f * ease)
        }
    }

    /**
     * Finds a point along the ray from [c]'s heartland center at [angleRad] at [offsetInland] units
     * inside the coast (positive = inland dry terrace; negative = offshore open ocean water).
     * Handles concave bays & peninsulas cleanly by tracking both first and outermost coast crossings.
     */
    fun pointRelativeToCoast(c: ContinentDef, angleRad: Float, offsetInland: Float): FloatArray {
        val dirX = cos(angleRad)
        val dirZ = sin(angleRad)
        var r = 1_000f
        var prevLand = evalLandMask(c.cx + dirX * r, c.cz + dirZ * r) > 0f
        var firstCoastR = -1f
        var lastCoastR = -1f
        while (r < 54_000f) {
            r += 160f
            val px = c.cx + dirX * r
            val pz = c.cz + dirZ * r
            val inBounds = abs(px) < HALF_W - 800f && abs(pz) < HALF_D - 800f
            val nowLand = inBounds && evalLandMask(px, pz) > 0f
            if (prevLand && !nowLand) {
                if (firstCoastR < 0f) firstCoastR = r
                lastCoastR = r
            }
            prevLand = nowLand
            if (!inBounds) break
        }
        val chosenCoastR = when {
            offsetInland < 0f && lastCoastR > 0f -> lastCoastR
            firstCoastR > 0f -> firstCoastR
            lastCoastR > 0f -> lastCoastR
            else -> 14_000f
        }
        // Refine exact shoreline crossing via bisection
        var lo = max(600f, chosenCoastR - 200f)
        var hi = chosenCoastR
        repeat(10) {
            val mid = (lo + hi) * 0.5f
            if (evalLandMask(c.cx + dirX * mid, c.cz + dirZ * mid) > 0f) lo = mid else hi = mid
        }
        var targetR = (lo - offsetInland).coerceAtLeast(800f)
        if (offsetInland > 0f) {
            // Ensure inland coastal cities/spawns stay safely on dry land even near narrow peninsulas
            var guard = 0
            while (guard < 12 && evalLandMask(c.cx + dirX * targetR, c.cz + dirZ * targetR) < 0.06f) {
                targetR = (targetR - 400f).coerceAtLeast(800f)
                guard++
            }
        }
        return floatArrayOf(c.cx + dirX * targetR, c.cz + dirZ * targetR)
    }

    // Default camera spawn overlooking the NW Continent's Royal Harbor on the SE peninsula facing the Central Sea
    private val spawnPoint: FloatArray by lazy { pointRelativeToCoast(NW, angleRad = 0.50f, offsetInland = 1_150f) }
    val SPAWN_X: Float get() = spawnPoint[0]
    val SPAWN_Z: Float get() = spawnPoint[1]

    private class AlpineRidge(
        val cx: Float,
        val cz: Float,
        rx: Float,
        rz: Float,
        rot: Float,
        val peak: Float
    ) {
        val invRx = 1f / rx
        val invRz = 1f / rz
        val cosRot = cos(rot)
        val sinRot = sin(rot)
        val maxR = max(rx, rz) * 1.9f

        fun eval(x: Float, z: Float): Float {
            val dx = x - cx
            if (abs(dx) > maxR) return 0f
            val dz = z - cz
            if (abs(dz) > maxR) return 0f
            val lx = (dx * cosRot + dz * sinRot) * invRx
            val lz = (-dx * sinRot + dz * cosRot) * invRz
            val d2 = lx * lx + lz * lz
            if (d2 >= 3.2f) return 0f
            val t = 1f + (d2 * 1.25f) * (0.25f + (d2 * 1.25f) * (0.03125f + (d2 * 1.25f) * 0.002604167f))
            val t2 = t * t
            return (1f / (t2 * t2)) * peak
        }
    }

    private val ridgeNwA = AlpineRidge(-44_500f, -39_500f, 11_500f, 3_600f, 0.08f, 0.88f)
    private val ridgeNwB = AlpineRidge(-63_500f, -26_500f, 3_900f, 7_800f, -0.18f, 0.80f)
    private val ridgeNeA = AlpineRidge(46_000f, -31_000f, 11_500f, 3_700f, -0.48f, 0.88f)
    private val ridgeNeB = AlpineRidge(51_500f, -42_500f, 7_200f, 3_400f, 0.22f, 0.82f)
    private val ridgeSwA = AlpineRidge(-47_000f, 20_500f, 12_000f, 3_600f, -0.06f, 0.86f)
    private val ridgeSwB = AlpineRidge(-38_500f, 35_000f, 4_200f, 7_200f, 0.24f, 0.80f)
    private val ridgeSeA = AlpineRidge(26_000f, 31_500f, 4_400f, 9_200f, 0.12f, 0.86f)
    private val ridgeSeB = AlpineRidge(58_000f, 42_000f, 8_200f, 3_400f, 0.22f, 0.78f)

    /**
     * Scenic sunlit alpine mountain belts crowning the unique backbone of each of the 4 continents,
     * with broad gentle passes so all 8 rivers flow cleanly down from the mountains to the ocean.
     */
    fun outerAlpineBelt(x: Float, z: Float): Float {
        return if (z < 0f) {
            if (x < 0f) max(ridgeNwA.eval(x, z), ridgeNwB.eval(x, z))
            else max(ridgeNeA.eval(x, z), ridgeNeB.eval(x, z))
        } else {
            if (x < 0f) max(ridgeSwA.eval(x, z), ridgeSwB.eval(x, z))
            else max(ridgeSeA.eval(x, z), ridgeSeB.eval(x, z))
        }
    }

    /**
     * 8 Grand Winding Rivers (2 per continent), sculpted to follow each continent's unique silhouette
     * from its alpine backbone down across sunlit meadows into the surrounding bays and oceans.
     */
    fun buildRivers(): List<ExpandedRiverSpec> {
        fun continentRiverWaypoints(
            c: ContinentDef,
            startX: Float, startZ: Float,
            mouthAngleRad: Float,
            steps: Int = 9,
            wiggleAmp: Float = 860f,
            phase: Float = 0f
        ): Array<FloatArray> {
            val mouth = pointRelativeToCoast(c, mouthAngleRad, offsetInland = -260f)
            val dx = mouth[0] - startX
            val dz = mouth[1] - startZ
            val len = max(1f, hypot(dx, dz))
            val tx = -dz / len
            val tz = dx / len
            return Array(steps) { i ->
                val f = i.toFloat() / (steps - 1)
                val w = sin(f * PI.toFloat() * 2.1f + phase) * wiggleAmp * sin(f * PI.toFloat())
                floatArrayOf(startX + dx * f + tx * w, startZ + dz * f + tz * w)
            }
        }

        return listOf(
            // NW Crescent Continent (2 rivers: one into SE coast, one down western arm into Crescent Gulf)
            ExpandedRiverSpec(
                id = "river_fc_nw_inner",
                nameKo = "아우렐리아 왕도 대하천",
                subtitleKo = "북서 초승달 대륙 북부 산맥 발원 · 남동 반도 해역으로 흐르는 맑은 대하천",
                waypoints = continentRiverWaypoints(NW, -42_000f, -37_500f, mouthAngleRad = 0.30f, phase = 0.5f),
                meanderAmp = 215f, meanderFreq = 4.4f, meanderPhase = 0.7f, baseHalfWidth = 170f,
                bridgeTs = floatArrayOf(), millTs = floatArrayOf(), accentHex = 0xFF3E9FD4, rngSeed = 98101, baseSeed = 64101
            ),
            ExpandedRiverSpec(
                id = "river_fc_nw_outer",
                nameKo = "북서 초승달 외해강",
                subtitleKo = "북서 대륙 서부 산록 발원 · 서남 해안으로 흐르는 푸른 강",
                waypoints = continentRiverWaypoints(NW, -58_000f, -35_000f, mouthAngleRad = 2.48f, phase = -0.9f),
                meanderAmp = 205f, meanderFreq = 4.2f, meanderPhase = 1.6f, baseHalfWidth = 162f,
                bridgeTs = floatArrayOf(), millTs = floatArrayOf(), accentHex = 0xFF389BD0, rngSeed = 98147, baseSeed = 64201
            ),
            // NE Diagonal S-Wing Continent (2 rivers: SW boot river & eastern headland river)
            ExpandedRiverSpec(
                id = "river_fc_ne_inner",
                nameKo = "발레리아 햇살 대하천",
                subtitleKo = "북동 대륙 사선 산맥 발원 · 남서 반도를 따라 중앙 해역으로 흐르는 강",
                waypoints = continentRiverWaypoints(NE, 44_500f, -31_000f, mouthAngleRad = 2.66f, phase = -0.6f),
                meanderAmp = 215f, meanderFreq = 4.5f, meanderPhase = 2.1f, baseHalfWidth = 170f,
                bridgeTs = floatArrayOf(), millTs = floatArrayOf(), accentHex = 0xFF32BEB4, rngSeed = 98193, baseSeed = 64301
            ),
            ExpandedRiverSpec(
                id = "river_fc_ne_outer",
                nameKo = "북동 피오르드 외해강",
                subtitleKo = "북동 대륙 북부 곶 발원 · 동부 대양으로 흐르는 맑은 대하천",
                waypoints = continentRiverWaypoints(NE, 50_000f, -38_000f, mouthAngleRad = -0.10f, phase = 1.2f),
                meanderAmp = 205f, meanderFreq = 4.3f, meanderPhase = 0.4f, baseHalfWidth = 162f,
                bridgeTs = floatArrayOf(), millTs = floatArrayOf(), accentHex = 0xFF3C9CD2, rngSeed = 98241, baseSeed = 64401
            ),
            // SW Triangular Shield Continent (2 rivers: east central strait river & NW shelf river)
            ExpandedRiverSpec(
                id = "river_fc_sw_inner",
                nameKo = "아발론 버들 대하천",
                subtitleKo = "남서 방패 대륙 중앙 고원 발원 · 동부 해협으로 흐르는 풍요의 강",
                waypoints = continentRiverWaypoints(SW, -43_000f, 25_000f, mouthAngleRad = -0.22f, phase = 1.4f),
                meanderAmp = 215f, meanderFreq = 4.4f, meanderPhase = -1.1f, baseHalfWidth = 170f,
                bridgeTs = floatArrayOf(), millTs = floatArrayOf(), accentHex = 0xFF3A9AD0, rngSeed = 98301, baseSeed = 64501
            ),
            ExpandedRiverSpec(
                id = "river_fc_sw_outer",
                nameKo = "남서 삼각곶 외해강",
                subtitleKo = "남서 대륙 북부 능선 발원 · 남부 곶 해안으로 흐르는 맑은 강",
                waypoints = continentRiverWaypoints(SW, -44_500f, 23_000f, mouthAngleRad = 1.42f, phase = -1.3f),
                meanderAmp = 205f, meanderFreq = 4.2f, meanderPhase = 0.9f, baseHalfWidth = 162f,
                bridgeTs = floatArrayOf(), millTs = floatArrayOf(), accentHex = 0xFF3E9FD4, rngSeed = 98347, baseSeed = 64601
            ),
            // SE Twin-Claw Isthmus Continent (2 rivers: west heartland river & eastern gulf river)
            ExpandedRiverSpec(
                id = "river_fc_se_inner",
                nameKo = "엘도리아 청옥 대하천",
                subtitleKo = "남동 쌍익 대륙 서부 산맥 발원 · 중앙 해협으로 흐르는 수정 대하천",
                waypoints = continentRiverWaypoints(SE, 29_500f, 30_500f, mouthAngleRad = -2.68f, phase = -0.4f),
                meanderAmp = 215f, meanderFreq = 4.5f, meanderPhase = 1.8f, baseHalfWidth = 170f,
                bridgeTs = floatArrayOf(), millTs = floatArrayOf(), accentHex = 0xFF32BEB4, rngSeed = 98401, baseSeed = 64701
            ),
            ExpandedRiverSpec(
                id = "river_fc_se_outer",
                nameKo = "남동 지협 진주강",
                subtitleKo = "남동 대륙 중앙 지협 발원 · 동부 대만으로 흐르는 맑은 강",
                waypoints = continentRiverWaypoints(SE, 36_000f, 29_500f, mouthAngleRad = 0.44f, phase = 0.8f),
                meanderAmp = 205f, meanderFreq = 4.3f, meanderPhase = -0.5f, baseHalfWidth = 162f,
                bridgeTs = floatArrayOf(), millTs = floatArrayOf(), accentHex = 0xFF389BD0, rngSeed = 98447, baseSeed = 64801
            )
        )
    }

    /** 12 Scenic Emerald Inland Lakes (3 per continent, nestled inside each continent's unique shape). */
    fun buildLakes(): List<ExpandedLakeSpec> = listOf(
        // NW Crescent Continent (northern arch, western arm, SE royal peninsula)
        ExpandedLakeSpec("lake_fc_nw_1", "아우렐리아 은빛 호수", "북서 초승달 대륙 북부 평원 맑은 수정 호수 · 나무 낚시 부두 · 나룻배", -41_000f, -34_200f, 540f, 385f, 0.28f, 0.85f, 1.1f, 0xFF2FB8B2, 99101, 65101),
        ExpandedLakeSpec("lake_fc_nw_2", "북서 침엽 산정 호수", "북서 대륙 서부 반도 원시림 호수 · 보트하우스 · 나무 선착장", -61_500f, -26_500f, 490f, 355f, -0.34f, 1.95f, 2.2f, 0xFF2CB4B0, 99147, 65201),
        ExpandedLakeSpec("lake_fc_nw_3", "북서 반도 갈대 호수", "북서 대륙 남동 반도 들꽃 호반 · 나룻배 · 낚시 부두", -24_500f, -25_000f, 480f, 345f, 0.22f, -0.75f, 3.3f, 0xFF30B8B4, 99193, 65301),
        // NE Diagonal S-Wing Continent (central spine, northern cape, eastern headland)
        ExpandedLakeSpec("lake_fc_ne_1", "발레리아 수정 호수", "북동 사선 대륙 중앙 초원 수정 호수 · 보트하우스 · 나무 부두", 40_500f, -26_500f, 540f, 385f, -0.30f, 2.25f, 1.5f, 0xFF32BEB4, 99241, 65401),
        ExpandedLakeSpec("lake_fc_ne_2", "북동 피오르드 계곡 호수", "북동 대륙 북부 곶 고원 에메랄드 호수 · 나무 선착장", 50_500f, -39_500f, 490f, 355f, 0.36f, 0.65f, 2.7f, 0xFF2EB6B0, 99301, 65501),
        ExpandedLakeSpec("lake_fc_ne_3", "북동 동부 햇살 호수", "북동 대륙 동부 반도 잔잔한 호수 · 나룻배", 62_000f, -30_000f, 480f, 345f, -0.24f, -1.35f, 3.8f, 0xFF2AAEB2, 99347, 65601),
        // SW Triangular Shield Continent (northern shelf west, central shield, southern horn)
        ExpandedLakeSpec("lake_fc_sw_1", "아발론 달빛 호수", "남서 방패 대륙 중앙 대초원 호수 · 나무 낚시 부두 · 나룻배", -41_500f, 24_500f, 540f, 385f, -0.26f, -0.95f, 1.9f, 0xFF2FB8B2, 99401, 65701),
        ExpandedLakeSpec("lake_fc_sw_2", "남서 서부 산록 호수", "남서 대륙 북서 평원 참나무 호반 · 보트하우스 · 선착장", -59_000f, 20_500f, 490f, 355f, 0.32f, 1.45f, 3.0f, 0xFF2CB4B0, 99447, 65801),
        ExpandedLakeSpec("lake_fc_sw_3", "남서 삼각곶 평원 호수", "남서 대륙 남부 곶 구릉 맑은 호수 · 나룻배", -37_500f, 37_500f, 480f, 345f, -0.20f, 2.55f, 4.1f, 0xFF30B8B4, 99501, 65901),
        // SE Twin-Claw Isthmus Continent (west heartland, NE claw, SE claw)
        ExpandedLakeSpec("lake_fc_se_1", "엘도리아 청옥 호수", "남동 쌍익 대륙 서부 평원 청옥빛 호수 · 보트하우스 · 부두", 27_000f, 28_000f, 540f, 385f, 0.30f, -1.85f, 2.3f, 0xFF32BEB4, 99547, 66001),
        ExpandedLakeSpec("lake_fc_se_2", "남동 북익 비취 호수", "남동 대륙 북동 반도 맑은 호수 · 나무 선착장", 56_000f, 19_000f, 490f, 355f, -0.36f, -0.45f, 3.4f, 0xFF2EB6B0, 99601, 66101),
        ExpandedLakeSpec("lake_fc_se_3", "남동 남익 진주 호수", "남동 대륙 남동 반도 투명한 호수 · 나룻배", 56_500f, 41_500f, 480f, 345f, 0.24f, 1.15f, 4.5f, 0xFF2AAEB2, 99647, 66201)
    )

    /** 8 Sector Boxes (2 per continent) for dense forests, iron mines & granite quarries. */
    val outerZoneBoxes: Array<SupercontinentSpec.ZoneBox> = arrayOf(
        SupercontinentSpec.ZoneBox("fc_nw_w", "아우렐리아 서부 반도", -75_000f, -44_000f, -48_000f, -10_000f),
        SupercontinentSpec.ZoneBox("fc_nw_e", "아우렐리아 북동 아치", -44_000f, -10_000f, -48_000f, -10_000f),
        SupercontinentSpec.ZoneBox("fc_ne_w", "발레리아 남서 곶", 10_000f, 44_000f, -48_000f, -10_000f),
        SupercontinentSpec.ZoneBox("fc_ne_e", "발레리아 북동 고원", 44_000f, 76_000f, -48_000f, -10_000f),
        SupercontinentSpec.ZoneBox("fc_sw_w", "아발론 서부 구릉", -75_000f, -42_000f, 10_000f, 49_000f),
        SupercontinentSpec.ZoneBox("fc_sw_e", "아발론 남부 방패", -42_000f, -10_000f, 10_000f, 49_000f),
        SupercontinentSpec.ZoneBox("fc_se_w", "엘도리아 서부 평원", 10_000f, 42_000f, 10_000f, 49_000f),
        SupercontinentSpec.ZoneBox("fc_se_e", "엘도리아 쌍익 반도", 42_000f, 76_000f, 10_000f, 49_000f)
    )

    /** 16 Half-Timbered Anno 1800 Coastal Port & Inland Market Cities (4 per continent). */
    val continentCities: List<ContinentCity> by lazy {
        val nwInner = pointRelativeToCoast(NW, 0.50f, 1_150f)
        val nwOuter = pointRelativeToCoast(NW, 2.50f, 1_250f)
        val neInner = pointRelativeToCoast(NE, 2.55f, 1_200f)
        val neOuter = pointRelativeToCoast(NE, -0.35f, 1_250f)
        val swInner = pointRelativeToCoast(SW, -0.52f, 1_200f)
        val swOuter = pointRelativeToCoast(SW, 1.48f, 1_250f)
        val seInner = pointRelativeToCoast(SE, -2.55f, 1_200f)
        val seOuter = pointRelativeToCoast(SE, 0.45f, 1_250f)

        listOf(
            // NW Crescent Continent
            ContinentCity("city_fc_nw_capital", "fc_nw", "아우렐리아 왕립 대항구", nwInner[0], nwInner[1], 4.4f, 16, true),
            ContinentCity("city_fc_nw_west_port", "fc_nw", "북서 초승달 외항", nwOuter[0], nwOuter[1], 3.9f, 13, true),
            ContinentCity("city_fc_nw_inland_e", "fc_nw", "아우렐리아 북부 성읍", -42_000f, -38_000f, 4.0f, 14, false),
            ContinentCity("city_fc_nw_inland_w", "fc_nw", "북서 반도 영지", -61_500f, -21_500f, 3.8f, 12, false),
            // NE Diagonal S-Wing Continent
            ContinentCity("city_fc_ne_capital", "fc_ne", "발레리아 햇살 대항구", neInner[0], neInner[1], 4.3f, 15, true),
            ContinentCity("city_fc_ne_east_port", "fc_ne", "동부 피오르드 외항", neOuter[0], neOuter[1], 3.9f, 13, true),
            ContinentCity("city_fc_ne_inland_w", "fc_ne", "발레리아 중앙 성읍", 43_000f, -29_500f, 4.0f, 14, false),
            ContinentCity("city_fc_ne_inland_e", "fc_ne", "북동 곶 고원 영지", 54_500f, -39_500f, 3.8f, 12, false),
            // SW Triangular Shield Continent
            ContinentCity("city_fc_sw_capital", "fc_sw", "아발론 황금 대항구", swInner[0], swInner[1], 4.3f, 15, true),
            ContinentCity("city_fc_sw_west_port", "fc_sw", "남서 삼각곶 외항", swOuter[0], swOuter[1], 3.9f, 13, true),
            ContinentCity("city_fc_sw_inland_e", "fc_sw", "아발론 중앙 성읍", -38_500f, 22_000f, 4.0f, 14, false),
            ContinentCity("city_fc_sw_inland_w", "fc_sw", "남서 북서곶 영지", -56_000f, 20_500f, 3.8f, 12, false),
            // SE Twin-Claw Isthmus Continent
            ContinentCity("city_fc_se_capital", "fc_se", "엘도리아 진주 대항구", seInner[0], seInner[1], 4.3f, 15, true),
            ContinentCity("city_fc_se_east_port", "fc_se", "남동 쌍익 외항", seOuter[0], seOuter[1], 3.9f, 13, true),
            ContinentCity("city_fc_se_inland_w", "fc_se", "엘도리아 서부 성읍", 27_500f, 33_000f, 4.0f, 14, false),
            ContinentCity("city_fc_se_inland_e", "fc_se", "남동 지협 영지", 44_500f, 29_500f, 3.8f, 12, false)
        )
    }

    /** 24 Sunlit Flower Meadows (6 per continent, tailored to each continent's unique silhouette). */
    val outerFlowerPrefs: Array<Triple<String, String, FloatArray>> = arrayOf(
        // NW Crescent Continent
        Triple("flower_fc_nw1", "아우렐리아 반도 꽃지대", floatArrayOf(-23_500f, -21_500f, 98f)),
        Triple("flower_fc_nw2", "북서 아치 대꽃밭", floatArrayOf(-38_000f, -35_500f, 96f)),
        Triple("flower_fc_nw3", "북서 숲 가장자리 꽃지대", floatArrayOf(-53_500f, -38_000f, 94f)),
        Triple("flower_fc_nw4", "북서 서부팔 야생화 지대", floatArrayOf(-61_000f, -28_000f, 94f)),
        Triple("flower_fc_nw5", "북서 서남 라벤더 꽃밭", floatArrayOf(-61_500f, -16_000f, 92f)),
        Triple("flower_fc_nw6", "서북부 벚꽃 평원", floatArrayOf(-67_000f, -35_000f, 92f)),
        // NE Diagonal S-Wing Continent
        Triple("flower_fc_ne1", "발레리아 남서곶 꽃지대", floatArrayOf(24_500f, -18_500f, 98f)),
        Triple("flower_fc_ne2", "북동 사선 평원 대꽃밭", floatArrayOf(38_500f, -25_500f, 96f)),
        Triple("flower_fc_ne3", "북동 피오르드 들꽃 지대", floatArrayOf(49_500f, -41_000f, 94f)),
        Triple("flower_fc_ne4", "북동 중앙 야생화 지대", floatArrayOf(50_000f, -30_500f, 94f)),
        Triple("flower_fc_ne5", "북동 동부 튤립 꽃밭", floatArrayOf(63_500f, -34_000f, 92f)),
        Triple("flower_fc_ne6", "동북부 비취 꽃평원", floatArrayOf(64_500f, -25_000f, 92f)),
        // SW Triangular Shield Continent
        Triple("flower_fc_sw1", "아발론 북동 황금 꽃지대", floatArrayOf(-24_000f, 18_500f, 98f)),
        Triple("flower_fc_sw2", "남서 방패 중앙 대꽃밭", floatArrayOf(-40_000f, 22_000f, 96f)),
        Triple("flower_fc_sw3", "남서 서부 들꽃 지대", floatArrayOf(-56_000f, 19_000f, 94f)),
        Triple("flower_fc_sw4", "남서 북서곶 야생화 지대", floatArrayOf(-65_500f, 20_500f, 94f)),
        Triple("flower_fc_sw5", "남서 중앙 수국 꽃밭", floatArrayOf(-42_500f, 30_500f, 92f)),
        Triple("flower_fc_sw6", "남서 삼각곶 해바라기 평원", floatArrayOf(-38_000f, 40_000f, 92f)),
        // SE Twin-Claw Isthmus Continent
        Triple("flower_fc_se1", "엘도리아 서북 진주 꽃지대", floatArrayOf(25_000f, 21_500f, 98f)),
        Triple("flower_fc_se2", "남동 서부 평원 대꽃밭", floatArrayOf(28_000f, 35_000f, 96f)),
        Triple("flower_fc_se3", "남동 지협 들꽃 지대", floatArrayOf(42_500f, 29_500f, 94f)),
        Triple("flower_fc_se4", "남동 북익 야생화 지대", floatArrayOf(58_000f, 18_500f, 94f)),
        Triple("flower_fc_se5", "남동 남익 장미 꽃밭", floatArrayOf(58_000f, 41_500f, 92f)),
        Triple("flower_fc_se6", "동남부 햇살 꽃평원", floatArrayOf(26_500f, 42_000f, 92f))
    )

    /** 8 Inland Mudflats (2 per continent). */
    val outerMudflatPrefs: Array<Triple<String, String, Triple<FloatArray, WorldGeography.MudflatStyle, Boolean>>> = arrayOf(
        Triple("mudflat_fc_nw1", "아우렐리아 아치 습지 진흙지대", Triple(floatArrayOf(-34_000f, -33_500f, 98f, 76f, 0.25f), WorldGeography.MudflatStyle.ALLUVIAL_MARSH, true)),
        Triple("mudflat_fc_nw2", "북서 서부팔 점토 진흙지대", Triple(floatArrayOf(-60_000f, -20_500f, 94f, 72f, -0.30f), WorldGeography.MudflatStyle.CLAY_BOG, false)),
        Triple("mudflat_fc_ne1", "발레리아 사선 범람원 진흙지대", Triple(floatArrayOf(34_000f, -23_500f, 98f, 76f, -0.22f), WorldGeography.MudflatStyle.ALLUVIAL_MARSH, true)),
        Triple("mudflat_fc_ne2", "북동 고원 이탄 진흙지대", Triple(floatArrayOf(58_500f, -33_500f, 94f, 72f, 0.34f), WorldGeography.MudflatStyle.PEAT_FEN, false)),
        Triple("mudflat_fc_sw1", "아발론 북부 늪지 진흙지대", Triple(floatArrayOf(-31_000f, 19_500f, 98f, 76f, -0.28f), WorldGeography.MudflatStyle.ALLUVIAL_MARSH, true)),
        Triple("mudflat_fc_sw2", "남서 중앙 점토 진흙지대", Triple(floatArrayOf(-48_000f, 26_500f, 94f, 72f, 0.20f), WorldGeography.MudflatStyle.CLAY_BOG, false)),
        Triple("mudflat_fc_se1", "엘도리아 서부 습지 진흙지대", Triple(floatArrayOf(28_000f, 24_000f, 98f, 76f, 0.32f), WorldGeography.MudflatStyle.ALLUVIAL_MARSH, true)),
        Triple("mudflat_fc_se2", "남동 지협 이탄 진흙지대", Triple(floatArrayOf(48_500f, 34_500f, 94f, 72f, -0.24f), WorldGeography.MudflatStyle.PEAT_FEN, false))
    )

    /** 16 Natural River Sandbars (2 per river). */
    val outerSandbarDefs: List<SupercontinentSpec.SandbarDef> = listOf(
        SupercontinentSpec.SandbarDef("sb_fc_nw_in_1", "아우렐리아강 중류 모래톱", "아우렐리아 왕도 대하천 물굽이 옆 황금 모래사장", "river_fc_nw_inner", 0.36f, 1f, 370f, 188f, 7501),
        SupercontinentSpec.SandbarDef("sb_fc_nw_in_2", "아우렐리아강 하구 백사장", "남동 반도 해역으로 흘러드는 고운 강변 모래톱", "river_fc_nw_inner", 0.68f, -1f, 380f, 194f, 7502),
        SupercontinentSpec.SandbarDef("sb_fc_nw_out_1", "북서 외해강 중류 모래톱", "북서 초승달 외해강 숲 가장자리 모래톱", "river_fc_nw_outer", 0.36f, -1f, 360f, 184f, 7503),
        SupercontinentSpec.SandbarDef("sb_fc_nw_out_2", "북서 외해강 하구 백사장", "서부 외해로 향하는 고운 강변 백사장", "river_fc_nw_outer", 0.68f, 1f, 368f, 188f, 7504),
        SupercontinentSpec.SandbarDef("sb_fc_ne_in_1", "발레리아강 중류 모래톱", "발레리아 햇살 대하천 물굽이 황금 모래톱", "river_fc_ne_inner", 0.36f, -1f, 370f, 188f, 7505),
        SupercontinentSpec.SandbarDef("sb_fc_ne_in_2", "발레리아강 하구 백사장", "중앙 교차 해역 북동안 강변 백사장", "river_fc_ne_inner", 0.68f, 1f, 380f, 194f, 7506),
        SupercontinentSpec.SandbarDef("sb_fc_ne_out_1", "북동 피오르드강 중류 모래톱", "북동 피오르드 외해강 강변 황금 모래사장", "river_fc_ne_outer", 0.36f, 1f, 360f, 184f, 7507),
        SupercontinentSpec.SandbarDef("sb_fc_ne_out_2", "북동 피오르드강 하구 백사장", "동부 외해로 흘러드는 충적 모래톱", "river_fc_ne_outer", 0.68f, -1f, 368f, 188f, 7508),
        SupercontinentSpec.SandbarDef("sb_fc_sw_in_1", "아발론강 중류 모래톱", "아발론 버들 대하천 강변 황금 모래사장", "river_fc_sw_inner", 0.36f, 1f, 370f, 188f, 7509),
        SupercontinentSpec.SandbarDef("sb_fc_sw_in_2", "아발론강 하구 백사장", "중앙 교차 해역 남서안 강변 백사장", "river_fc_sw_inner", 0.68f, -1f, 380f, 194f, 7510),
        SupercontinentSpec.SandbarDef("sb_fc_sw_out_1", "남서 삼각곶강 중류 모래톱", "남서 삼각곶 외해강 물굽이 모래톱", "river_fc_sw_outer", 0.36f, -1f, 360f, 184f, 7511),
        SupercontinentSpec.SandbarDef("sb_fc_sw_out_2", "남서 삼각곶강 하구 백사장", "남부 곶 해역으로 흘러드는 고운 강변 모래톱", "river_fc_sw_outer", 0.68f, 1f, 368f, 188f, 7512),
        SupercontinentSpec.SandbarDef("sb_fc_se_in_1", "엘도리아강 중류 모래톱", "엘도리아 청옥 대하천 초원 옆 모래톱", "river_fc_se_inner", 0.36f, -1f, 370f, 188f, 7513),
        SupercontinentSpec.SandbarDef("sb_fc_se_in_2", "엘도리아강 하구 백사장", "중앙 교차 해역 남동안 고운 백사장", "river_fc_se_inner", 0.68f, 1f, 380f, 194f, 7514),
        SupercontinentSpec.SandbarDef("sb_fc_se_out_1", "남동 지협강 중류 모래톱", "남동 지협 진주강 물굽이 황금 모래톱", "river_fc_se_outer", 0.36f, 1f, 360f, 184f, 7515),
        SupercontinentSpec.SandbarDef("sb_fc_se_out_2", "남동 지협강 하구 백사장", "동부 대만으로 흘러드는 고운 강변 백사장", "river_fc_se_outer", 0.68f, -1f, 368f, 188f, 7516)
    )

    fun regionNameAt(x: Float, z: Float, mask: Float): String {
        if (mask <= 0f) {
            return when {
                abs(x) < 15_000f && abs(z) < 12_000f -> "중앙 교차 해역 (심해)"
                abs(x) < 14_000f && z < 0f -> "북부 중앙 해협"
                abs(x) < 14_000f && z >= 0f -> "남부 중앙 해협"
                abs(z) < 11_000f && x < 0f -> "서부 적도 해협"
                abs(z) < 11_000f && x >= 0f -> "동부 적도 해협"
                x < -20_000f && x > -62_000f && z > -24_000f && z < 0f -> "아우렐리아 초승달 대만"
                x > 52_000f && z > 18_000f && z < 41_000f -> "엘도리아 동부 대만"
                z < -44_000f -> "북부 대양 (외해)"
                z > 44_000f -> "남부 대양 (외해)"
                x < -68_000f -> "서부 대양 (외해)"
                x > 68_000f -> "동부 대양 (외해)"
                else -> "사대 대륙 연안 해역"
            }
        }
        return if (z < 0f) {
            if (x < 0f) NW.nameKo else NE.nameKo
        } else {
            if (x < 0f) SW.nameKo else SE.nameKo
        }
    }
}
