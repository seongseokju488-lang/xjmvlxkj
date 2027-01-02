package com.example.anno3d

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

class RabbitRegionTest {

    @After
    fun restoreDefaultMode() {
        WorldGeography.setMapMode(WorldMapMode.NINE_CONTINENTS)
    }

    @Test
    fun allMapModesHaveHeroRabbitRegionLandmarkAndValid3dHabitatGeometry() {
        for (mode in WorldMapMode.entries) {
            WorldGeography.setMapMode(mode)

            val rabbitZones = WorldGeography.wildlifeHotspotZones.filter {
                it.type == WildlifeHotspotType.RABBIT_WARREN
            }
            assertTrue("Mode $mode must define at least 4 rabbit regions", rabbitZones.size >= 4)

            val heroLandmark = WorldGeography.landmarks.firstOrNull { it.id == "rabbit_region" }
            assertNotNull("Mode $mode must expose rabbit_region landmark", heroLandmark)
            val lm = heroLandmark!!
            assertTrue("rabbit_region landmark must sit on dry land in $mode", WorldGeography.sampleTerrain(lm.x, lm.z).waterDepth <= 0.001f)
            assertTrue("rabbit_region landmark must sit inside continent mask in $mode", WorldGeography.continentMask(lm.x, lm.z) > 0.10f)

            val data = WorldRabbitRegionBuilder.buildRabbitRegions(includeAurelia = true, includeOuter = true)
            assertTrue("Mode $mode must emit 3D rabbit region chunks", data.matChunks.isNotEmpty())
            assertTrue("Mode $mode must emit woodland spring freshwater vertices", data.waterVerts.size >= 180)
            assertEquals("Water vertices must be 15-float aligned (3 verts * 5 floats)", 0, data.waterVerts.size % 15)
            assertEquals("Shadow vertices must be 30-float aligned (6 verts * 5 floats)", 0, data.shadowVerts.size % 30)

            var si = 0
            while (si < data.shadowVerts.size) {
                val u = data.shadowVerts[si + 3]
                val v = data.shadowVerts[si + 4]
                assertTrue("Shadow UV ($u, $v) out of range in $mode", u in -1.05f..1.05f && v in -1.05f..1.05f)
                si += 5
            }

            var wi = 0
            while (wi < data.waterVerts.size) {
                val u = data.waterVerts[wi + 3]
                assertTrue("Spring pond vertex U ($u) must be negative for inland freshwater shader", u < 0f)
                wi += 5
            }

            for (chunk in data.matChunks) {
                assertTrue("Chunk verts non-empty in $mode", chunk.verts.isNotEmpty())
                assertTrue("Chunk indices non-empty in $mode", chunk.indices.isNotEmpty())
                assertTrue("Chunk radius finite and positive in $mode", chunk.radius.isFinite() && chunk.radius > 0f)
                val vertCount = chunk.verts.size / 11
                assertEquals("Vertex buffer must be 11-float aligned", 0, chunk.verts.size % 11)
                assertTrue("16-bit index safety violated: $vertCount verts", vertCount <= 32767)
                for (f in chunk.verts) {
                    assertTrue("All vertex floats must be finite", f.isFinite())
                }
                for (idx in chunk.indices) {
                    val i = idx.toInt() and 0xFFFF
                    assertTrue("Index $i out of bounds for $vertCount vertices", i < vertCount)
                }
            }
        }
    }

    @Test
    fun aureliaHeroRabbitRegionIsClearOfNeighborsAndPopulatedWith88Rabbits() {
        WorldGeography.setMapMode(WorldMapMode.NINE_CONTINENTS)
        val hx = WorldGeography.HERO_RABBIT_X
        val hz = WorldGeography.HERO_RABBIT_Z

        assertTrue(
            "Hero rabbit region must be clear of Grand Flower Meadow",
            hypot(hx - WorldGeography.GRAND_FLOWER_X, hz - WorldGeography.GRAND_FLOWER_Z) > 130f
        )
        assertTrue(
            "Hero rabbit region must be clear of Wildflower Meadow",
            hypot(hx - WorldGeography.MEADOW_X, hz - WorldGeography.MEADOW_Z) > 130f
        )
        assertTrue(
            "Hero rabbit region must sit cleanly south of Citadel Wall",
            !WorldGeography.isNearCitadelWall(hx, hz, 36f)
        )
        val sample = WorldGeography.sampleTerrain(hx, hz)
        assertEquals("Hero rabbit region center must be dry land", 0f, sample.waterDepth, 0.001f)
        assertTrue("Hero rabbit region must sit at gentle meadow elevation (${sample.height})", sample.height in 1.5f..80f)

        val groups = WorldWildlifeBuilder.buildWildlifeGroups()
        val heroGroup = groups.firstOrNull { it.id == "wildlife_group_wildlife_rabbit_hero" }
        assertNotNull("Hero rabbit herd must exist", heroGroup)
        assertEquals("Hero rabbit region must host 88 hopping rabbits", 88, heroGroup!!.animals.size)
        assertTrue("All hero rabbit actors must have RABBIT body shape", heroGroup.animals.all { it.species.shape == WildlifeBodyShape.RABBIT })

        val outerRabbitGroups = groups.filter { it.type == WildlifeHotspotType.RABBIT_WARREN && it.id != "wildlife_group_wildlife_rabbit_hero" }
        assertTrue("Must have outer rabbit herds", outerRabbitGroups.size >= 4)
        for (og in outerRabbitGroups) {
            assertEquals("Outer rabbit region ${og.id} must host 64 hopping rabbits", 64, og.animals.size)
        }
    }

    @Test
    fun rabbitRegionsNeverOverlapFlowerMeadowsOrAnyOtherRegionAcrossAllMapModes() {
        for (mode in WorldMapMode.entries) {
            WorldGeography.setMapMode(mode)
            val rabbitZones = WorldGeography.wildlifeHotspotZones.filter { it.type == WildlifeHotspotType.RABBIT_WARREN }
            assertTrue("Mode $mode must define at least 5 rabbit regions (got ${rabbitZones.size})", rabbitZones.size >= 5)

            for (rz in rabbitZones) {
                for (fm in WorldGeography.flowerMeadowSites) {
                    val d = hypot(rz.x - fm.x, rz.z - fm.z)
                    val minClear = rz.radius + fm.radius + 60f
                    assertTrue(
                        "Mode $mode: Rabbit region ${rz.id} (${rz.x},${rz.z}) overlaps flower meadow ${fm.id} (${fm.x},${fm.z}) dist=$d < $minClear",
                        d >= minClear
                    )
                }
                if (WorldGeography.hasLockedCentralVillage) {
                    val dMeadow = hypot(rz.x - WorldGeography.MEADOW_X, rz.z - WorldGeography.MEADOW_Z)
                    val minMeadow = rz.radius + WorldGeography.MEADOW_R + 60f
                    assertTrue(
                        "Mode $mode: Rabbit region ${rz.id} overlaps Wildflower MEADOW dist=$dMeadow < $minMeadow",
                        dMeadow >= minMeadow
                    )
                    val dForest = hypot(rz.x - WorldGeography.FOREST_X, rz.z - WorldGeography.FOREST_Z)
                    assertTrue(
                        "Mode $mode: Rabbit region ${rz.id} overlaps FOREST dist=$dForest",
                        dForest >= rz.radius + WorldGeography.FOREST_R + 50f
                    )
                    val dMine = hypot(rz.x - WorldGeography.IRON_MINE_X, rz.z - WorldGeography.IRON_MINE_Z)
                    assertTrue(
                        "Mode $mode: Rabbit region ${rz.id} overlaps IRON_MINE dist=$dMine",
                        dMine >= rz.radius + WorldGeography.IRON_MINE_R + 50f
                    )
                    val dQuarry = hypot(rz.x - WorldGeography.QUARRY_X, rz.z - WorldGeography.QUARRY_Z)
                    assertTrue(
                        "Mode $mode: Rabbit region ${rz.id} overlaps QUARRY dist=$dQuarry",
                        dQuarry >= rz.radius + WorldGeography.QUARRY_R + 50f
                    )
                }
                for (mf in WorldGeography.mudflatSites) {
                    val d = hypot(rz.x - mf.x, rz.z - mf.z)
                    val minClear = rz.radius + maxOf(mf.rx, mf.rz) + 50f
                    assertTrue(
                        "Mode $mode: Rabbit region ${rz.id} overlaps mudflat ${mf.id} dist=$d < $minClear",
                        d >= minClear
                    )
                }
                for (fs in WorldGeography.fossilSites) {
                    val d = hypot(rz.x - fs.x, rz.z - fs.z)
                    val minClear = rz.radius + maxOf(fs.rx, fs.rz) + 50f
                    assertTrue(
                        "Mode $mode: Rabbit region ${rz.id} overlaps fossil site ${fs.id} dist=$d < $minClear",
                        d >= minClear
                    )
                }
                for (rs in WorldGeography.ruinsSites) {
                    val d = hypot(rz.x - rs.x, rz.z - rs.z)
                    val minClear = rz.radius + maxOf(rs.rx, rs.rz) + 50f
                    assertTrue(
                        "Mode $mode: Rabbit region ${rz.id} overlaps ruins site ${rs.id} dist=$d < $minClear",
                        d >= minClear
                    )
                }
                for (ez in WorldGeography.allExpandedZones) {
                    val d = hypot(rz.x - ez.x, rz.z - ez.z)
                    val minClear = rz.radius + ez.radius + 50f
                    assertTrue(
                        "Mode $mode: Rabbit region ${rz.id} overlaps expanded zone ${ez.id} dist=$d < $minClear",
                        d >= minClear
                    )
                }
                for (l in WorldGeography.expandedLakes) {
                    val d = hypot(rz.x - l.x, rz.z - l.z)
                    val minClear = rz.radius + maxOf(l.rx, l.rz) + 50f
                    assertTrue(
                        "Mode $mode: Rabbit region ${rz.id} overlaps lake ${l.id} dist=$d < $minClear",
                        d >= minClear
                    )
                }
                for (other in WorldGeography.wildlifeHotspotZones) {
                    if (other.id == rz.id) continue
                    val d = hypot(rz.x - other.x, rz.z - other.z)
                    val minClear = rz.radius + other.radius + 100f
                    assertTrue(
                        "Mode $mode: Rabbit region ${rz.id} overlaps wildlife zone ${other.id} dist=$d < $minClear",
                        d >= minClear
                    )
                }
            }
        }
    }

    @Test
    fun ultraPrecisionRabbitMeshHasSmoothNormalsFurUvsAndGroundedAnatomy() {
        val meshes = WorldWildlifeBuilder.buildWildlifeUnitMeshes()
        val rv = meshes.rabbitVerts
        assertEquals("Rabbit mesh must be 11-float aligned", 0, rv.size % 11)
        val vertCount = rv.size / 11
        assertEquals("Rabbit mesh must be triangle-aligned", 0, vertCount % 3)
        assertTrue("Ultra-precision rabbit mesh must have rich sculpted detail (got $vertCount verts)", vertCount >= 6000)

        var minY = Float.POSITIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        var nonConstantUvCount = 0
        var i = 0
        while (i < rv.size) {
            for (k in 0 until 11) {
                assertTrue("Rabbit mesh float must be finite", rv[i + k].isFinite())
            }
            val py = rv[i + 1]
            if (py < minY) minY = py
            if (py > maxY) maxY = py
            val nx = rv[i + 3]; val ny = rv[i + 4]; val nz = rv[i + 5]
            val nLen = kotlin.math.sqrt(nx * nx + ny * ny + nz * nz)
            assertTrue("Rabbit vertex normal must be unit-length ($nLen)", nLen in 0.95f..1.05f)
            val u = rv[i + 6]; val v = rv[i + 7]
            if (kotlin.math.abs(u - 0.5f) > 0.02f || kotlin.math.abs(v - 0.5f) > 0.02f) {
                nonConstantUvCount++
            }
            i += 11
        }
        assertTrue("Rabbit paws must sit cleanly near ground y=0 (minY=$minY)", minY in -0.05f..0.06f)
        assertTrue("Rabbit curved ears must reach natural silhouette height (maxY=$maxY)", maxY >= 1.35f)
        assertTrue("Rabbit mesh must have mapped fur UVs across surface", nonConstantUvCount > vertCount * 3 / 4)
    }
}
