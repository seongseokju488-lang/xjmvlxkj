package com.example.anno3d

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

data class WorldCentralMountainData(
    val matChunks: List<WorldMatChunk>,
    val shadowVerts: FloatArray
)

/**
 * Dedicated 3D environmental detail builder for the Central Aurelia Alpine Mountain Massif
 * (`x in [-1240..1440]`, `z in [-1440..-475]`).
 *
 * Strictly confined inside [WorldGeography.aureliaInnerAlpineBelt] (> 0.12f) and well clear of
 * the locked central village, Citadel Wall, North Gate Road, Emerald Lake, all 4 cardinal river
 * headwaters, and all specialized terrain zones & settlements.
 *
 * Adds two authentic European-Alpine layers:
 * 1. Altitude-graded subalpine timberline spruce/pine conifers (lush tall valley-edge spruces ->
 *    dense dark montane evergreens -> compact frost-dusted upper timberline pines up to ~182m,
 *    strictly on gentle-to-moderate slopes).
 * 2. Sculpted angular Alpine granite crag buttresses, ridge outcrops, and talus scree boulders
 *    ([CustomWorldMat.NATURAL_ROCK]) seated deeply into the mountain flanks and arêtes.
 */
object WorldCentralMountainBuilder {

    private const val TWO_PI = (PI * 2.0).toFloat()

    // Strict inner safety perimeter (leaves >100m buffer inside z = -375f valley skirt)
    private const val MIN_X = -1240f
    private const val MAX_X = 1440f
    private const val MIN_Z = -1440f
    private const val MAX_Z = -475f

    private fun hash01(ix: Int, iz: Int, salt: Int): Float =
        WorldFossilRuinsBuilder.hash01(ix * 73856093 xor iz * 19349663, salt)

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    private fun isSafeMountainPropPos(x: Float, z: Float): Boolean {
        if (x < MIN_X || x > MAX_X || z < MIN_Z || z > MAX_Z) return false
        if (WorldGeography.aureliaInnerAlpineBelt(x, z) <= 0.12f) return false
        if (WorldGeography.isNearAnyExpandedRiver(x, z, extraMargin = 52f)) return false
        if (WorldGeography.isNearCitadelWall(x, z, halfCorridor = 48f)) return false
        for (wz in WorldGeography.wildlifeHotspotZones) {
            if (hypot(x - wz.x, z - wz.z) < wz.radius + 14f) return false
        }
        return true
    }

    /**
     * Multi-tier sculpted European Alpine spruce / mountain pine with deeply seated bark trunk,
     * drooping scalloped evergreen bough whorls, and subtle frost-dusted crown tips near timberline.
     */
    private fun addAlpineSpruce(
        mb: WorldFossilRuinsBuilder.ArchMeshBuilder,
        wx: Float, groundY: Float, wz: Float,
        height: Float,
        baseRadius: Float,
        frostT: Float,
        southSun: Float,
        seed: Int
    ) {
        val h1 = WorldFossilRuinsBuilder.hash01(seed, 11)
        val h2 = WorldFossilRuinsBuilder.hash01(seed, 23)
        val h3 = WorldFossilRuinsBuilder.hash01(seed, 37)

        // Root deeply (-2.2m) so uphill/downhill mountain slopes never expose a floating trunk base
        val rootY = groundY - 2.2f
        val trunkTopY = groundY + height * 0.78f
        val leanX = (h1 - 0.5f) * 0.45f
        val leanZ = (h2 - 0.5f) * 0.45f
        val trunkR0 = (baseRadius * 0.135f).coerceIn(0.32f, 0.78f)
        val trunkR1 = trunkR0 * 0.24f

        val barkR = lerp(0.30f, 0.36f, southSun) * (0.90f + h3 * 0.16f)
        val barkG = lerp(0.24f, 0.28f, southSun) * (0.90f + h3 * 0.16f)
        val barkB = lerp(0.18f, 0.21f, southSun) * (0.90f + h3 * 0.16f)
        mb.addCylinderWorld(
            MatId.TREE_BARK, CustomWorldMat.AMAZON_MOSSY_BARK,
            wx, rootY, wz,
            wx + leanX, trunkTopY, wz + leanZ,
            trunkR0, trunkR1, 5,
            barkR, barkG, barkB,
            capEnds = false
        )

        // 4 or 5 lush tiered evergreen bough cones tapering toward a slender alpine leader spire
        val tiers = if (height >= 13.5f) 5 else 4
        val bk = mb.bucket(MatId.TREE_LEAVES, CustomWorldMat.NONE, tiers * 26)
        val segs = 7
        val baseYaw = h1 * TWO_PI
        // Rich European alpine spruce green — deeper blue-green on north aspect, sunlit olive-spruce on south
        val leafBaseR = lerp(0.11f, 0.17f, southSun) + (h2 - 0.5f) * 0.03f
        val leafBaseG = lerp(0.25f, 0.33f, southSun) + (h3 - 0.5f) * 0.04f
        val leafBaseB = lerp(0.13f, 0.15f, southSun) + (h1 - 0.5f) * 0.02f

        for (ti in 0 until tiers) {
            val tFrac = ti.toFloat() / tiers
            val yBot = groundY + height * (0.14f + tFrac * 0.62f)
            val tierH = height * lerp(0.34f, 0.25f, tFrac)
            val yTop = min(groundY + height * 1.02f, yBot + tierH)
            val rRim = baseRadius * lerp(1.04f, 0.34f, tFrac) * (0.92f + WorldFossilRuinsBuilder.hash01(seed, 41 + ti) * 0.16f)
            val tx = wx + leanX * (tFrac + 0.15f)
            val tz = wz + leanZ * (tFrac + 0.15f)
            val tierYaw = baseYaw + ti * 0.85f

            // Subtle frost/snow dusting on upper canopy tiers near the 150..182m timberline
            val tierFrost = (frostT * smoothstep(0.15f, 0.90f, tFrac)).coerceIn(0f, 0.72f)
            val shadeTop = lerp(0.86f, 1.12f, tFrac)
            val shadeBot = lerp(0.56f, 0.78f, tFrac)
            val topR = WorldFossilRuinsBuilder.lin(lerp((leafBaseR * shadeTop).coerceIn(0.05f, 0.95f), 0.86f, tierFrost))
            val topG = WorldFossilRuinsBuilder.lin(lerp((leafBaseG * shadeTop).coerceIn(0.08f, 0.95f), 0.90f, tierFrost))
            val topB = WorldFossilRuinsBuilder.lin(lerp((leafBaseB * shadeTop).coerceIn(0.06f, 0.98f), 0.94f, tierFrost))
            val botR = WorldFossilRuinsBuilder.lin(lerp((leafBaseR * shadeBot).coerceIn(0.04f, 0.88f), 0.68f, tierFrost * 0.55f))
            val botG = WorldFossilRuinsBuilder.lin(lerp((leafBaseG * shadeBot).coerceIn(0.06f, 0.90f), 0.74f, tierFrost * 0.55f))
            val botB = WorldFossilRuinsBuilder.lin(lerp((leafBaseB * shadeBot).coerceIn(0.05f, 0.92f), 0.80f, tierFrost * 0.55f))

            val apex = bk.pushVert(tx, yTop, tz, 0f, 1f, 0f, 0.5f, 1f, topR, topG, topB)
            val rim = IntArray(segs + 1)
            val invSlopeLen = 1f / hypot(rRim, tierH).coerceAtLeast(0.01f)
            val ny = rRim * invSlopeLen * 0.82f + 0.18f
            val nr = tierH * invSlopeLen
            for (s in 0..segs) {
                val a = tierYaw + (s.toFloat() / segs) * TWO_PI
                val ca = cos(a); val sa = sin(a)
                val boughLobe = 0.86f + 0.24f * (if (s % 2 == 0) 1f else 0.45f)
                val droop = if (s % 2 == 0) -tierH * 0.08f else tierH * 0.04f
                val rx = ca * rRim * boughLobe
                val rz = sa * rRim * boughLobe
                rim[s] = bk.pushVert(
                    tx + rx, yBot + droop, tz + rz,
                    ca * nr, ny, sa * nr,
                    s.toFloat() / segs * 2f, 0f,
                    botR, botG, botB
                )
            }
            for (s in 0 until segs) {
                bk.pushTri(apex, rim[s + 1], rim[s])
            }
        }
    }

    /**
     * Angular stratified Alpine granite crag spire / cliff buttress outcrop that bursts naturally
     * out of steep mountain ridges and arêtes with crystalline flat fracture facets and optional
     * snow-dusted top ledges.
     */
    private fun addAlpineGraniteCrag(
        mb: WorldFossilRuinsBuilder.ArchMeshBuilder,
        wx: Float, groundY: Float, wz: Float,
        radiusX: Float, height: Float, radiusZ: Float,
        yaw: Float, tilt: Float,
        southSun: Float,
        snowDust: Float,
        seed: Int
    ) {
        val segs = 7
        val stacks = 3
        val bk = mb.bucket(MatId.STONE_LIGHT, CustomWorldMat.NATURAL_ROCK, (stacks + 1) * (segs + 1) + 2)
        val cY = cos(yaw); val sY = sin(yaw)
        val cT = cos(tilt); val sT = sin(tilt)
        val p1 = (seed % 29) * 0.41f
        val p2 = (seed % 43) * 0.33f

        // Harmonize granite color directly with WorldGeography's south warm granite / north cool slate
        val baseR = lerp(0.38f, 0.54f, southSun)
        val baseG = lerp(0.41f, 0.51f, southSun)
        val baseB = lerp(0.46f, 0.46f, southSun)

        val baseY = groundY - max(2.6f, height * 0.32f)
        val rings = Array(stacks + 1) { IntArray(segs + 1) }

        for (st in 0..stacks) {
            val t = st.toFloat() / stacks
            val taper = when (st) {
                0 -> 1.12f
                1 -> 0.88f
                2 -> 0.56f
                else -> 0.16f
            }
            val ly0 = t * height
            val ao = lerp(0.68f, 1.06f, t)
            val tierSnow = (snowDust * smoothstep(0.45f, 0.98f, t)).coerceIn(0f, 0.78f)
            val cr = WorldFossilRuinsBuilder.lin(lerp((baseR * ao).coerceIn(0.16f, 0.84f), 0.90f, tierSnow))
            val cg = WorldFossilRuinsBuilder.lin(lerp((baseG * ao).coerceIn(0.18f, 0.84f), 0.93f, tierSnow))
            val cb = WorldFossilRuinsBuilder.lin(lerp((baseB * ao).coerceIn(0.20f, 0.86f), 0.96f, tierSnow))

            for (s in 0..segs) {
                val a = (s.toFloat() / segs) * TWO_PI
                val ca = cos(a); val sa = sin(a)
                // Jagged crystalline fracture profile (angular facets rather than smooth cylinder)
                val cragFacet = 0.78f +
                    0.26f * kotlin.math.abs(sin(a * 2f + p1)) +
                    0.14f * cos(a * 3f + t * 2.4f - p2)
                val lx0 = ca * radiusX * taper * cragFacet
                val lz0 = sa * radiusZ * taper * cragFacet
                val rx = lx0 * cT - ly0 * sT
                val ry = lx0 * sT + ly0 * cT
                val px = wx + rx * cY - lz0 * sY
                val py = baseY + ry
                val pz = wz + rx * sY + lz0 * cY

                val rnx = ca * cT
                val rny = ca * sT + 0.34f * t
                val nx = rnx * cY - sa * sY
                val nz = rnx * sY + sa * cY
                val nLen = sqrt(nx * nx + rny * rny + nz * nz).coerceAtLeast(0.001f)
                rings[st][s] = bk.pushVert(
                    px, py, pz,
                    nx / nLen, rny / nLen, nz / nLen,
                    s.toFloat() / segs * 2.4f, t * height * 0.22f,
                    cr, cg, cb
                )
            }
        }
        for (st in 0 until stacks) {
            for (s in 0 until segs) {
                bk.pushTri(rings[st][s], rings[st][s + 1], rings[st + 1][s + 1])
                bk.pushTri(rings[st][s], rings[st + 1][s + 1], rings[st + 1][s])
            }
        }
        val topSnow = (snowDust * 0.85f).coerceIn(0f, 0.85f)
        val topCr = WorldFossilRuinsBuilder.lin(lerp((baseR * 1.04f).coerceIn(0.20f, 0.88f), 0.93f, topSnow))
        val topCg = WorldFossilRuinsBuilder.lin(lerp((baseG * 1.04f).coerceIn(0.20f, 0.88f), 0.95f, topSnow))
        val topCb = WorldFossilRuinsBuilder.lin(lerp((baseB * 1.04f).coerceIn(0.22f, 0.90f), 0.98f, topSnow))
        val apexLx = -height * sT
        val apexLy = height * cT + 0.35f
        val cTop = bk.pushVert(
            wx + apexLx * cY, baseY + apexLy, wz + apexLx * sY,
            0f, 1f, 0f, 0.5f, 0.5f,
            topCr, topCg, topCb
        )
        for (s in 0 until segs) {
            bk.pushTri(cTop, rings[stacks][s], rings[stacks][s + 1])
        }
    }

    /**
     * Sculpted high-resolution 3D Alpine summit crown pinnacle + radiating arête shoulder buttresses
     * anchored at the exact local rendered apex near ([nomX], [nomZ]).
     *
     * Because the surrounding terrain grid has 16.67m vertex spacing, seating a deeply embedded
     * chiseled granite-and-snow horn directly onto each of the 4 main summits gives crisp,
     * Matterhorn-like silhouettes and sunlit-snow vs wind-scoured granite contrast from every angle
     * without floating seams.
     */
    private fun addAlpineSummitCrown(
        mb: WorldFossilRuinsBuilder.ArchMeshBuilder,
        nomX: Float,
        nomZ: Float,
        baseRadius: Float,
        peakLift: Float,
        areteCount: Int,
        flankCount: Int,
        seed: Int
    ) {
        // 1. Coarse-to-fine scan to find the true domain-warped rendered summit apex
        var bestX = nomX
        var bestZ = nomZ
        var bestY = Float.NEGATIVE_INFINITY
        var ox = -96f
        while (ox <= 96f) {
            var oz = -96f
            while (oz <= 96f) {
                val tx = nomX + ox
                val tz = nomZ + oz
                if (isSafeMountainPropPos(tx, tz)) {
                    val ty = WorldGeography.renderedTerrainY(tx, tz)
                    if (ty > bestY) {
                        bestY = ty
                        bestX = tx
                        bestZ = tz
                    }
                }
                oz += 8f
            }
            ox += 8f
        }
        if (bestY == Float.NEGATIVE_INFINITY || bestY < 165f) return

        // Refine within ±8m at 2m resolution so the crown sits dead-center on the rendered crest
        val coarseX = bestX
        val coarseZ = bestZ
        var fx = -8f
        while (fx <= 8f) {
            var fz = -8f
            while (fz <= 8f) {
                val tx = coarseX + fx
                val tz = coarseZ + fz
                if (isSafeMountainPropPos(tx, tz)) {
                    val ty = WorldGeography.renderedTerrainY(tx, tz)
                    if (ty > bestY) {
                        bestY = ty
                        bestX = tx
                        bestZ = tz
                    }
                }
                fz += 2f
            }
            fx += 2f
        }

        // 2. Central chiseled Alpine Horn summit spire (10-sided x 5-stack fractured granite & snow cap)
        val segs = 10
        val stacks = 5
        val bk = mb.bucket(MatId.STONE_LIGHT, CustomWorldMat.NATURAL_ROCK, (stacks + 1) * (segs + 1) + 2)
        val yaw = WorldFossilRuinsBuilder.hash01(seed, 13) * TWO_PI
        val phase2 = WorldFossilRuinsBuilder.hash01(seed, 29) * TWO_PI
        val peakTopY = bestY + peakLift
        val apexShiftX = (WorldFossilRuinsBuilder.hash01(seed, 41) - 0.5f) * (baseRadius * 0.14f)
        val apexShiftZ = (WorldFossilRuinsBuilder.hash01(seed, 43) - 0.5f) * (baseRadius * 0.14f)

        // Precompute exact terrain skirt heights around the base perimeter so stack 0 embeds seamlessly
        val skirtY = FloatArray(segs + 1)
        val ridgeFacets = FloatArray(segs + 1)
        val ridgeSharpness = FloatArray(segs + 1)
        for (s in 0..segs) {
            val a = (s.toFloat() / segs) * TWO_PI
            val ridgeWave = kotlin.math.abs(cos(a * areteCount * 0.5f + yaw))
            val microCrag = 0.08f * sin(a * 5f + phase2) + 0.05f * cos(a * 7f - yaw)
            val facet = (0.76f + 0.34f * ridgeWave * ridgeWave + microCrag).coerceIn(0.68f, 1.18f)
            ridgeFacets[s] = facet
            ridgeSharpness[s] = ridgeWave * ridgeWave
            val sx = bestX + cos(a) * baseRadius * 1.16f * facet
            val sz = bestZ + sin(a) * baseRadius * 1.16f * facet
            val localGround = WorldGeography.renderedTerrainY(sx, sz)
            skirtY[s] = min(bestY - 4.5f, localGround - 3.8f)
        }

        val rings = Array(stacks + 1) { IntArray(segs + 1) }
        for (st in 0..stacks) {
            val t = st.toFloat() / stacks
            // Concave pyramidal horn taper: broad grounded base sweeping up to a sharp alpine ridge tip
            val taper = when (st) {
                0 -> 1.16f
                1 -> 0.88f
                2 -> 0.62f
                3 -> 0.39f
                4 -> 0.20f
                else -> 0.075f
            }
            val heightCurve = smoothstep(0f, 1f, t) * 0.62f + t * 0.38f

            for (s in 0..segs) {
                val a = (s.toFloat() / segs) * TWO_PI
                val ca = cos(a)
                val sa = sin(a)
                val facet = ridgeFacets[s]
                // Slight spiral twist on upper rock strata for organic Alpine cleavage
                val strataJitter = 1f + 0.055f * sin(t * 7.5f + a * 3f + phase2) * (1f - t * 0.65f)
                val r = baseRadius * taper * facet * strataJitter
                val px = bestX + apexShiftX * t + ca * r
                val pz = bestZ + apexShiftZ * t + sa * r
                val py = lerp(skirtY[s], peakTopY - 0.6f, heightCurve) +
                    sin(a * areteCount + yaw) * (1f - t) * 0.9f

                // Outward-tilted faceted normal for crisp directional alpine lighting
                val slopeUp = lerp(0.32f, 0.72f, t)
                val nxRaw = ca * (1f - slopeUp * 0.35f)
                val nzRaw = sa * (1f - slopeUp * 0.35f)
                val nLen = sqrt(nxRaw * nxRaw + slopeUp * slopeUp + nzRaw * nzRaw).coerceAtLeast(0.001f)
                val nx = nxRaw / nLen
                val ny = slopeUp / nLen
                val nz = nzRaw / nLen

                // Sunlit warm-white vs cool icy-blue shadow snow & exposed wind-scoured granite ribs
                val sunAspect = (nz * 0.52f + nx * 0.34f + 0.52f).coerceIn(0f, 1f)
                val rockR = lerp(0.33f, 0.51f, sunAspect) * lerp(0.86f, 1.04f, t)
                val rockG = lerp(0.36f, 0.49f, sunAspect) * lerp(0.86f, 1.04f, t)
                val rockB = lerp(0.42f, 0.47f, sunAspect) * lerp(0.88f, 1.05f, t)

                val snowR = lerp(0.80f, 0.975f, sunAspect)
                val snowG = lerp(0.875f, 0.985f, sunAspect)
                val snowB = lerp(0.955f, 0.996f, sunAspect)

                // Snow clings heavily to sunlit upper ledges & hollows between ribs; sharp arête spines stay rocky
                val hollowSnow = (1f - ridgeSharpness[s] * 0.55f)
                val elevSnow = smoothstep(0.08f, 0.72f, t)
                val snowBlend = ((elevSnow * 0.84f + 0.16f) * hollowSnow * (0.76f + sunAspect * 0.24f))
                    .coerceIn(0.10f, 0.94f)

                val cr = WorldFossilRuinsBuilder.lin(lerp(rockR, snowR, snowBlend).coerceIn(0.12f, 0.99f))
                val cg = WorldFossilRuinsBuilder.lin(lerp(rockG, snowG, snowBlend).coerceIn(0.14f, 0.99f))
                val cb = WorldFossilRuinsBuilder.lin(lerp(rockB, snowB, snowBlend).coerceIn(0.16f, 0.99f))

                rings[st][s] = bk.pushVert(
                    px, py, pz,
                    nx, ny, nz,
                    s.toFloat() / segs * 3.0f, t * peakLift * 0.28f,
                    cr, cg, cb
                )
            }
        }
        for (st in 0 until stacks) {
            for (s in 0 until segs) {
                bk.pushTri(rings[st][s], rings[st][s + 1], rings[st + 1][s + 1])
                bk.pushTri(rings[st][s], rings[st + 1][s + 1], rings[st + 1][s])
            }
        }
        // Crisp sunlit snow-crowned pinnacle tip
        val tipR = WorldFossilRuinsBuilder.lin(0.965f)
        val tipG = WorldFossilRuinsBuilder.lin(0.980f)
        val tipB = WorldFossilRuinsBuilder.lin(0.996f)
        val apexIdx = bk.pushVert(
            bestX + apexShiftX, peakTopY, bestZ + apexShiftZ,
            0f, 1f, 0f,
            0.5f, 0.5f,
            tipR, tipG, tipB
        )
        for (s in 0 until segs) {
            bk.pushTri(apexIdx, rings[stacks][s], rings[stacks][s + 1])
        }

        // 3. Flanking angular arête buttresses radiating down the peak's primary ridges
        for (fi in 0 until flankCount) {
            val baseAngle = yaw + (fi.toFloat() / flankCount) * TWO_PI +
                (WorldFossilRuinsBuilder.hash01(seed + fi * 19, 61) - 0.5f) * 0.42f
            val dist = baseRadius * lerp(0.92f, 1.48f, WorldFossilRuinsBuilder.hash01(seed + fi * 19, 67))
            val bx = bestX + cos(baseAngle) * dist
            val bz = bestZ + sin(baseAngle) * dist
            if (!isSafeMountainPropPos(bx, bz)) continue

            val by = WorldGeography.renderedTerrainY(bx, bz)
            val sun = (sin(baseAngle) * 0.45f + cos(baseAngle) * 0.25f + 0.55f).coerceIn(0.1f, 1f)
            val radX = lerp(5.2f, 8.6f, WorldFossilRuinsBuilder.hash01(seed + fi * 19, 71))
            val radZ = radX * lerp(0.58f, 0.92f, WorldFossilRuinsBuilder.hash01(seed + fi * 19, 73))
            val h = lerp(8.5f, 14.5f, WorldFossilRuinsBuilder.hash01(seed + fi * 19, 79))
            // Lean buttress slightly inward toward the central summit horn
            val tilt = lerp(-0.24f, -0.10f, WorldFossilRuinsBuilder.hash01(seed + fi * 19, 83))
            val snowDust = lerp(0.62f, 0.88f, sun)
            addAlpineGraniteCrag(
                mb, bx, by, bz,
                radX, h, radZ,
                baseAngle, tilt, sun, snowDust, seed + fi * 97 + 311
            )

            // Secondary lower arête shoulder outcrop stepping further down the ridge
            val dist2 = dist + lerp(11f, 18f, WorldFossilRuinsBuilder.hash01(seed + fi * 19, 89))
            val ang2 = baseAngle + (WorldFossilRuinsBuilder.hash01(seed + fi * 19, 97) - 0.5f) * 0.28f
            val bx2 = bestX + cos(ang2) * dist2
            val bz2 = bestZ + sin(ang2) * dist2
            if (isSafeMountainPropPos(bx2, bz2)) {
                val by2 = WorldGeography.renderedTerrainY(bx2, bz2)
                val r2 = radX * lerp(0.62f, 0.82f, WorldFossilRuinsBuilder.hash01(seed + fi * 19, 101))
                val h2 = h * lerp(0.54f, 0.76f, WorldFossilRuinsBuilder.hash01(seed + fi * 19, 103))
                addAlpineGraniteCrag(
                    mb, bx2, by2, bz2,
                    r2, h2, r2 * 0.75f,
                    ang2 + 0.35f, tilt * 0.7f, sun, (snowDust * 0.85f).coerceIn(0f, 0.86f),
                    seed + fi * 131 + 509
                )
            }
        }

        mb.flushZone()
    }

    /**
     * Builds all sculpted subalpine conifers, granite crag buttresses, summit crowns, and talus boulders
     * strictly inside Aurelia's central alpine massif, partitioned into frustum-culled spatial sectors.
     */
    fun buildCentralMountainDetails(): WorldCentralMountainData {
        if (!WorldGeography.hasLockedCentralVillage) {
            return WorldCentralMountainData(emptyList(), FloatArray(0))
        }

        val mb = WorldFossilRuinsBuilder.ArchMeshBuilder()
        val scratch = TerrainSampleOut()

        // 6 spatial sectors (3 X columns x 2 Z rows) for tight AABB frustum culling
        val xSplits = floatArrayOf(MIN_X, -350f, 540f, MAX_X)
        val zSplits = floatArrayOf(MIN_Z, -955f, MAX_Z)

        for (sx in 0 until 3) {
            for (sz in 0 until 2) {
                val x0 = xSplits[sx]; val x1 = xSplits[sx + 1]
                val z0 = zSplits[sz]; val z1 = zSplits[sz + 1]

                // --- 1. Subalpine Timberline Spruce & Pine Conifer Groves ---
                val treeStep = 56f
                var gx = (x0 / treeStep).toInt()
                val gxEnd = (x1 / treeStep).toInt()
                while (gx <= gxEnd) {
                    var gz = (z0 / treeStep).toInt()
                    val gzEnd = (z1 / treeStep).toInt()
                    while (gz <= gzEnd) {
                        val jx = (hash01(gx, gz, 101) - 0.5f) * (treeStep * 0.78f)
                        val jz = (hash01(gx, gz, 102) - 0.5f) * (treeStep * 0.78f)
                        val wx = gx * treeStep + jx
                        val wz = gz * treeStep + jz
                        if (wx in x0..x1 && wz in z0..z1 && isSafeMountainPropPos(wx, wz)) {
                            WorldGeography.sampleTerrainInto(wx, wz, scratch)
                            val elev = scratch.height
                            if (scratch.waterDepth <= 0f && elev in 66f..184f) {
                                // Estimate local slope & solar aspect from rendered terrain height
                                val yC = WorldGeography.renderedTerrainY(wx, wz)
                                val yX = WorldGeography.renderedTerrainY(wx + 8f, wz)
                                val yZ = WorldGeography.renderedTerrainY(wx, wz + 8f)
                                val dx = (yX - yC) / 8f
                                val dz = (yZ - yC) / 8f
                                val slope = hypot(dx, dz)

                                // Real alpine conifers avoid sheer rock cliffs (slope > 0.44) and thin organically above 145m
                                if (slope < 0.44f) {
                                    val southSun = if (slope > 0.02f) ((dz / slope) * 0.5f + 0.5f).coerceIn(0f, 1f) else 0.55f
                                    // Natural grove clustering wave (forms realistic meadows + wooded alpine spurs)
                                    val groveWave = 0.5f + 0.5f * sin(wx * 0.011f + cos(wz * 0.013f) * 1.8f)
                                    val altDensity = (1f - smoothstep(138f, 184f, elev)) * (0.45f + 0.55f * groveWave)
                                    val slopePenalty = 1f - smoothstep(0.24f, 0.44f, slope) * 0.65f
                                    val spawnProb = (altDensity * slopePenalty * 0.86f).coerceIn(0f, 0.85f)
                                    val roll = hash01(gx, gz, 103)
                                    if (roll < spawnProb) {
                                        val altShrink = lerp(1.05f, 0.56f, smoothstep(82f, 182f, elev))
                                        val hRand = lerp(11.5f, 19.5f, hash01(gx, gz, 104)) * altShrink
                                        val rRand = hRand * lerp(0.26f, 0.34f, hash01(gx, gz, 105))
                                        val frostT = smoothstep(144f, 182f, elev)
                                        val seed = gx * 4999 xor gz * 8191
                                        addAlpineSpruce(mb, wx, yC, wz, hRand, rRand, frostT, southSun, seed)
                                        if (slope < 0.28f) {
                                            mb.addShadowQuad(wx, yC + 0.14f, wz, rRand * 0.92f, rRand * 0.92f)
                                        }

                                        // Companion smaller sapling for natural organic alpine clusters
                                        if (elev < 162f && hash01(gx, gz, 106) < 0.46f) {
                                            val ang = hash01(gx, gz, 107) * TWO_PI
                                            val dist = lerp(rRand * 1.15f, rRand * 1.95f, hash01(gx, gz, 108))
                                            val cx2 = wx + cos(ang) * dist
                                            val cz2 = wz + sin(ang) * dist
                                            if (isSafeMountainPropPos(cx2, cz2)) {
                                                val y2 = WorldGeography.renderedTerrainY(cx2, cz2)
                                                val h2 = hRand * lerp(0.58f, 0.82f, hash01(gx, gz, 109))
                                                val r2 = h2 * 0.31f
                                                addAlpineSpruce(mb, cx2, y2, cz2, h2, r2, frostT, southSun, seed + 17)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        gz++
                    }
                    gx++
                }

                // --- 2. Sculpted Alpine Granite Crag Buttresses & Talus Scree Outcrops ---
                val rockStep = 94f
                var rx = (x0 / rockStep).toInt()
                val rxEnd = (x1 / rockStep).toInt()
                while (rx <= rxEnd) {
                    var rz = (z0 / rockStep).toInt()
                    val rzEnd = (z1 / rockStep).toInt()
                    while (rz <= rzEnd) {
                        val jx = (hash01(rx, rz, 201) - 0.5f) * (rockStep * 0.72f)
                        val jz = (hash01(rx, rz, 202) - 0.5f) * (rockStep * 0.72f)
                        val wx = rx * rockStep + jx
                        val wz = rz * rockStep + jz
                        if (wx in x0..x1 && wz in z0..z1 && isSafeMountainPropPos(wx, wz)) {
                            WorldGeography.sampleTerrainInto(wx, wz, scratch)
                            val elev = scratch.height
                            if (scratch.waterDepth <= 0f && elev in 74f..368f) {
                                val yC = WorldGeography.renderedTerrainY(wx, wz)
                                val yX = WorldGeography.renderedTerrainY(wx + 10f, wz)
                                val yZ = WorldGeography.renderedTerrainY(wx, wz + 10f)
                                val dx = (yX - yC) / 10f
                                val dz = (yZ - yC) / 10f
                                val slope = hypot(dx, dz)
                                val southSun = if (slope > 0.02f) ((dz / slope) * 0.5f + 0.5f).coerceIn(0f, 1f) else 0.55f

                                // Crags favor steeper granite shoulders & mid-to-upper ridges; talus boulders favor foothill aprons
                                val cragProb = when {
                                    slope > 0.36f && elev > 135f -> 0.58f
                                    elev > 175f -> 0.44f
                                    else -> 0.28f
                                }
                                if (hash01(rx, rz, 203) < cragProb) {
                                    val seed = rx * 3571 xor rz * 6133
                                    val yaw = hash01(rx, rz, 204) * TWO_PI
                                    val snowDust = (smoothstep(200f, 290f, elev) * (1f - smoothstep(0.45f, 0.88f, slope) * 0.58f)).coerceIn(0f, 0.90f)
                                    if (elev > 132f && slope > 0.24f) {
                                        // Angular crystalline Alpine granite crag spire / cliff buttress
                                        val cragRadX = lerp(4.2f, 8.8f, hash01(rx, rz, 205))
                                        val cragRadZ = cragRadX * lerp(0.62f, 1.15f, hash01(rx, rz, 206))
                                        val cragH = lerp(6.5f, 15.5f, hash01(rx, rz, 207))
                                        val tilt = (hash01(rx, rz, 208) - 0.5f) * 0.36f
                                        addAlpineGraniteCrag(
                                            mb, wx, yC, wz,
                                            cragRadX, cragH, cragRadZ,
                                            yaw, tilt, southSun, snowDust, seed
                                        )
                                        // Flanking talus boulder embedded beside the crag base
                                        val bx2 = wx + cos(yaw + 1.2f) * (cragRadX * 0.85f)
                                        val bz2 = wz + sin(yaw + 1.2f) * (cragRadX * 0.85f)
                                        if (isSafeMountainPropPos(bx2, bz2)) {
                                            val y2 = WorldGeography.renderedTerrainY(bx2, bz2)
                                            val br = lerp(2.2f, 4.4f, hash01(rx, rz, 209))
                                            val rockR = lerp(0.39f, 0.53f, southSun)
                                            val rockG = lerp(0.41f, 0.50f, southSun)
                                            val rockB = lerp(0.45f, 0.45f, southSun)
                                            mb.addSculptedBoulderWorld(
                                                bx2, y2 - br * 0.32f, bz2,
                                                br * 1.15f, br * 0.72f, br * 0.92f,
                                                yaw + 0.7f, seed + 29,
                                                lerp(rockR, 0.84f, snowDust * 0.4f),
                                                lerp(rockG, 0.88f, snowDust * 0.4f),
                                                lerp(rockB, 0.93f, snowDust * 0.4f),
                                                rings = 4, segs = 8
                                            )
                                        }
                                    } else {
                                        // Foothill & subalpine talus granite boulder cluster
                                        val br = lerp(2.6f, 5.4f, hash01(rx, rz, 210))
                                        val rockR = lerp(0.40f, 0.54f, southSun)
                                        val rockG = lerp(0.42f, 0.51f, southSun)
                                        val rockB = lerp(0.44f, 0.45f, southSun)
                                        mb.addSculptedBoulderWorld(
                                            wx, yC - br * 0.36f, wz,
                                            br * 1.22f, br * 0.74f, br * 0.95f,
                                            yaw, seed,
                                            lerp(rockR, 0.85f, snowDust * 0.45f),
                                            lerp(rockG, 0.88f, snowDust * 0.45f),
                                            lerp(rockB, 0.93f, snowDust * 0.45f),
                                            rings = 4, segs = 8
                                        )
                                        // Second smaller companion scree rock
                                        val bx2 = wx + cos(yaw + 2.1f) * (br * 1.05f)
                                        val bz2 = wz + sin(yaw + 2.1f) * (br * 1.05f)
                                        if (isSafeMountainPropPos(bx2, bz2)) {
                                            val y2 = WorldGeography.renderedTerrainY(bx2, bz2)
                                            val br2 = br * lerp(0.48f, 0.72f, hash01(rx, rz, 211))
                                            mb.addSculptedBoulderWorld(
                                                bx2, y2 - br2 * 0.34f, bz2,
                                                br2 * 1.1f, br2 * 0.68f, br2 * 0.9f,
                                                yaw - 1.1f, seed + 53,
                                                rockR * 0.92f, rockG * 0.92f, rockB * 0.92f,
                                                rings = 4, segs = 7
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        rz++
                    }
                    rx++
                }

                // Flush each spatial sector into independent frustum-culled chunks
                mb.flushZone()
            }
        }

        // --- 3. Sculpted 3D Alpine Summit Crowns on the 4 Main Peaks ---
        // Grand Aurelia Horn (tallest central flagship summit)
        addAlpineSummitCrown(mb, nomX = 35f, nomZ = -895f, baseRadius = 21.0f, peakLift = 13.5f, areteCount = 3, flankCount = 4, seed = 7101)
        // West Glacier Peak
        addAlpineSummitCrown(mb, nomX = -505f, nomZ = -845f, baseRadius = 18.5f, peakLift = 11.2f, areteCount = 4, flankCount = 3, seed = 7202)
        // East Eagle Crag
        addAlpineSummitCrown(mb, nomX = 590f, nomZ = -855f, baseRadius = 17.5f, peakLift = 10.8f, areteCount = 3, flankCount = 4, seed = 7303)
        // North Crown Ridge
        addAlpineSummitCrown(mb, nomX = -175f, nomZ = -1085f, baseRadius = 17.0f, peakLift = 9.5f, areteCount = 3, flankCount = 3, seed = 7404)

        val built = mb.build()
        return WorldCentralMountainData(
            matChunks = built.matChunks,
            shadowVerts = built.shadowVerts
        )
    }
}
