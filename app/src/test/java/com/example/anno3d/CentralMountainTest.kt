package com.example.anno3d

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class CentralMountainTest {

    @Test
    fun centralAlpineMassif_hasZeroNaNsZeroHolesZeroVerticalTears() {
        val prevMode = WorldGeography.currentMapMode
        try {
            WorldGeography.setMapMode(WorldMapMode.NINE_CONTINENTS)

            // Exhaustively scan the entire central mountain footprint at exact tier1 resolution (16.666m)
            val minX = -1500f
            val maxX = 1650f
            val minZ = -1650f
            val maxZ = -350f
            val step = 16.666666f
            val cols = ((maxX - minX) / step).toInt() + 1
            val rows = ((maxZ - minZ) / step).toInt() + 1
            val gridH = FloatArray(cols * rows)
            val s = TerrainSampleOut()

            var maxNeighborStep = 0f
            var maxStepCoord = ""
            var minCoreHeight = Float.POSITIVE_INFINITY
            var minCoreCoord = ""
            var sampledCount = 0

            for (iz in 0 until rows) {
                val z = minZ + iz * step
                for (ix in 0 until cols) {
                    val x = minX + ix * step
                    WorldGeography.sampleTerrainInto(x, z, s)
                    assertTrue("Non-finite height at ($x, $z): ${s.height}", s.height.isFinite())
                    assertTrue("Non-finite r at ($x, $z): ${s.r}", s.r.isFinite())
                    assertTrue("Non-finite g at ($x, $z): ${s.g}", s.g.isFinite())
                    assertTrue("Non-finite b at ($x, $z): ${s.b}", s.b.isFinite())
                    assertTrue("Non-finite rockWeight at ($x, $z)", s.rockWeight.isFinite())
                    assertTrue("Non-finite sandSnowWeight at ($x, $z)", s.sandSnowWeight.isFinite())
                    assertTrue("Non-finite roughness at ($x, $z)", s.roughness.isFinite())

                    gridH[iz * cols + ix] = s.height
                    sampledCount++

                    // Inside the massif interior, height must NEVER collapse into a y=0 hole
                    val belt = WorldGeography.aureliaInnerAlpineBelt(x, z)
                    if (belt > 0.25f && s.waterDepth <= 0.01f && !WorldGeography.isNearAnyExpandedRiver(x, z, 20f)) {
                        if (s.height < minCoreHeight) {
                            minCoreHeight = s.height
                            minCoreCoord = "($x, $z)"
                        }
                    }

                    // Check adjacent terrain continuity (detects any sliced vertical wall / NaN cliff tear!)
                    if (ix > 0) {
                        val dh = abs(s.height - gridH[iz * cols + (ix - 1)])
                        if (dh > maxNeighborStep) {
                            maxNeighborStep = dh
                            maxStepCoord = "X($x, $z)"
                        }
                    }
                    if (iz > 0) {
                        val dh = abs(s.height - gridH[(iz - 1) * cols + ix])
                        if (dh > maxNeighborStep) {
                            maxNeighborStep = dh
                            maxStepCoord = "Z($x, $z)"
                        }
                    }
                }
            }

            assertTrue("Expected > 10,000 grid samples ($sampledCount)", sampledCount > 10_000)
            assertTrue(
                "Detected hole/collapse inside central mountain core: minCoreHeight=$minCoreHeight at $minCoreCoord",
                minCoreHeight > 45f
            )
            val diag = if (maxNeighborStep >= 32f) {
                val sb = StringBuilder()
                val parts = maxStepCoord.substring(2, maxStepCoord.length - 1).split(", ")
                val cx = parts[0].toFloat()
                val cz = parts[1].toFloat()
                val isX = maxStepCoord.startsWith("X")
                val tmp = TerrainSampleOut()
                for (k in 0..4) {
                    val tx = if (isX) cx - step + step * (k / 4f) else cx
                    val tz = if (isX) cz else cz - step + step * (k / 4f)
                    WorldGeography.sampleTerrainInto(tx, tz, tmp)
                    val b = WorldGeography.aureliaInnerAlpineBelt(tx, tz)
                    sb.append("[$k: h=${tmp.height}, wd=${tmp.waterDepth}, belt=$b] ")
                }
                sb.toString()
            } else ""
            assertTrue(
                "Detected vertical wall/tear in mountain mesh: maxNeighborStep=$maxNeighborStep m over 16.67m at $maxStepCoord -> $diag",
                maxNeighborStep < 38f
            )
        } finally {
            WorldGeography.setMapMode(prevMode)
        }
    }

    @Test
    fun centralAlpineMassif_hasMultiPeakProfileAndZeroImpactOutsideFootprint() {
        val prevMode = WorldGeography.currentMapMode
        try {
            WorldGeography.setMapMode(WorldMapMode.NINE_CONTINENTS)

            // 1. Multi-peak alpine summit verification (scan small window around each peak to account for organic domain warp)
            fun localMaxHeight(cx: Float, cz: Float, radius: Float = 105f, step: Float = 15f): Float {
                var best = Float.NEGATIVE_INFINITY
                val s = TerrainSampleOut()
                var x = cx - radius
                while (x <= cx + radius) {
                    var z = cz - radius
                    while (z <= cz + radius) {
                        WorldGeography.sampleTerrainInto(x, z, s)
                        if (s.height > best) best = s.height
                        z += step
                    }
                    x += step
                }
                return best
            }

            val grandHornMax = localMaxHeight(35f, -895f)
            val westGlacierMax = localMaxHeight(-505f, -845f)
            val eastCragMax = localMaxHeight(590f, -855f)
            val northCrownMax = localMaxHeight(-175f, -1085f)

            assertTrue("Grand Aurelia Horn should rise > 310m, got $grandHornMax", grandHornMax > 310f)
            assertTrue("West Glacier Peak should rise > 235m, got $westGlacierMax", westGlacierMax > 235f)
            assertTrue("East Eagle Crag should rise > 235m, got $eastCragMax", eastCragMax > 235f)
            assertTrue("North Crown Ridge should rise > 205m, got $northCrownMax", northCrownMax > 205f)
            assertTrue("Grand Horn should be taller than flanking peaks", grandHornMax > westGlacierMax && grandHornMax > eastCragMax)

            // Verify alpine biome, granite rock exposure, snowcap, and lush green foothill diversity
            val sample = TerrainSampleOut()
            var alpineCount = 0
            var graniteRockCount = 0
            var snowCapCount = 0
            var greenFoothillCount = 0
            var x = -950f
            while (x <= 950f) {
                var z = -1250f
                while (z <= -430f) {
                    WorldGeography.sampleTerrainInto(x, z, sample)
                    if (sample.biome == WorldBiome.ALPINE_MOUNTAIN) alpineCount++
                    if (sample.rockWeight > 0.50f) graniteRockCount++
                    if (sample.sandSnowWeight > 0.50f) snowCapCount++
                    if (sample.height in 55f..135f && sample.g > sample.r && sample.g > sample.b) greenFoothillCount++
                    z += 40f
                }
                x += 40f
            }
            assertTrue("Expected alpine mountain cells ($alpineCount)", alpineCount > 35)
            assertTrue("Expected exposed stratified granite rock cells ($graniteRockCount)", graniteRockCount > 25)
            assertTrue("Expected alpine snowcap/couloir cells ($snowCapCount)", snowCapCount > 20)
            assertTrue("Expected lush green valley-blended foothill cells ($greenFoothillCount)", greenFoothillCount > 25)

            // 2. Strict zero-impact guarantee on locked central village, Citadel Wall, North Gate, Emerald Lake, and exterior
            val protectedPoints = listOf(
                0f to 0f,             // Locked central village center
                68f to -58f,          // Locked central village NE corner
                0f to -340f,          // Citadel Wall northern edge
                16f to -314f,         // North Royal Gatehouse road terminus
                425f to -205f,        // Emerald Lake
                -420f to -215f,       // Deep Forest
                0f to -375f,          // Exact southern mountain boundary (valleyClear == 0)
                -1350f to -800f,      // Exact western boundary
                1550f to -800f        // Exact eastern boundary
            )
            for ((px, pz) in protectedPoints) {
                val belt = WorldGeography.aureliaInnerAlpineBelt(px, pz)
                assertEquals("Expected exact 0 belt at ($px, $pz)", 0f, belt, 1e-6f)
                val addH = WorldGeography.evalCentralAureliaMountainHeight(px, pz, 0.5f, 0.5f, 0.5f, belt)
                assertEquals("Expected exact 0 mountain height add at ($px, $pz)", 0f, addH, 1e-6f)
            }
            assertTrue("WorldGeography.mountainCanyons must remain empty", WorldGeography.mountainCanyons.isEmpty())
        } finally {
            WorldGeography.setMapMode(prevMode)
        }
    }

    @Test
    fun centralMountainDetails_buildsBoundedConifersAndGraniteCrags() {
        val prevMode = WorldGeography.currentMapMode
        try {
            WorldGeography.setMapMode(WorldMapMode.NINE_CONTINENTS)
            val data = WorldCentralMountainBuilder.buildCentralMountainDetails()

            assertTrue("Expected frustum-culled central mountain detail chunks", data.matChunks.size >= 6)

            var hasConiferLeaves = false
            var hasConiferBark = false
            var hasNaturalRock = false
            var totalVerts = 0

            for (chunk in data.matChunks) {
                assertFalse("Must never emit SMELTER_MOLTEN on natural alpine mountain", chunk.customMat == CustomWorldMat.SMELTER_MOLTEN)
                if (chunk.mat == MatId.TREE_LEAVES) hasConiferLeaves = true
                if (chunk.mat == MatId.TREE_BARK) hasConiferBark = true
                if (chunk.customMat == CustomWorldMat.NATURAL_ROCK) hasNaturalRock = true

                val vCount = chunk.verts.size / 11
                totalVerts += vCount
                assertTrue("Vertex count must fit 16-bit indices ($vCount)", vCount in 1..65535)
                var minX = Float.POSITIVE_INFINITY
                var maxX = Float.NEGATIVE_INFINITY
                var minZ = Float.POSITIVE_INFINITY
                var maxZ = Float.NEGATIVE_INFINITY
                for (i in 0 until vCount) {
                    val o = i * 11
                    val px = chunk.verts[o]
                    val pz = chunk.verts[o + 2]
                    if (px < minX) minX = px
                    if (px > maxX) maxX = px
                    if (pz < minZ) minZ = pz
                    if (pz > maxZ) maxZ = pz
                }
                for (f in chunk.verts) {
                    assertTrue("Non-finite vertex float detected", f.isFinite())
                }
                for (idx in chunk.indices) {
                    val u = idx.toInt() and 0xFFFF
                    assertTrue("Index out of range: $u >= $vCount", u < vCount)
                }
                // Strict safety perimeter: never intrude near Citadel Wall (z=-340) or Emerald Lake (z=-205)
                assertTrue("Chunk maxZ=$maxZ must stay strictly north of -445", maxZ <= -445f)
                assertTrue("Chunk minZ=$minZ must stay inside central mountain massif", minZ >= -1490f)
                assertTrue("Chunk minX=$minX must stay inside central mountain massif", minX >= -1290f)
                assertTrue("Chunk maxX=$maxX must stay inside central mountain massif", maxX <= 1490f)
            }

            assertTrue("Expected alpine conifer foliage chunks", hasConiferLeaves)
            assertTrue("Expected alpine conifer trunk chunks", hasConiferBark)
            assertTrue("Expected sculpted alpine granite crag chunks", hasNaturalRock)
            assertTrue("Expected substantial 3D mountain detail geometry ($totalVerts verts)", totalVerts > 5000)
        } finally {
            WorldGeography.setMapMode(prevMode)
        }
    }
}
