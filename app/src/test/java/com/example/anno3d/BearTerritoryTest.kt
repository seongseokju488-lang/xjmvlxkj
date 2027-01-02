package com.example.anno3d

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sqrt

class BearTerritoryTest {

    @After
    fun restoreDefaultMode() {
        WorldGeography.setMapMode(WorldMapMode.NINE_CONTINENTS)
    }

    @Test
    fun bearTerritoriesNeverOverlapForestsOrAnyOtherRegionAcrossAllMapModes() {
        for (mode in WorldMapMode.entries) {
            WorldGeography.setMapMode(mode)
            val bearZones = WorldGeography.wildlifeHotspotZones.filter {
                it.type == WildlifeHotspotType.BEAR_TERRITORY
            }
            assertTrue("Mode $mode must define 5 bear territories (got ${bearZones.size})", bearZones.size >= 5)

            val groups = WorldWildlifeBuilder.buildWildlifeGroups()
            for (bz in bearZones) {
                // 1. Must sit solidly on dry land at center + 4 perimeter probes
                assertTrue(
                    "Mode $mode: Bear territory ${bz.id} center must sit inside continent mask",
                    WorldGeography.continentMask(bz.x, bz.z) > 0.12f
                )
                val centerSample = WorldGeography.sampleTerrain(bz.x, bz.z)
                assertEquals("Mode $mode: Bear territory ${bz.id} center must be dry land", 0f, centerSample.waterDepth, 0.001f)
                val probeR = bz.radius * 0.85f
                val probes = arrayOf(
                    floatArrayOf(probeR, 0f), floatArrayOf(-probeR, 0f),
                    floatArrayOf(0f, probeR), floatArrayOf(0f, -probeR)
                )
                for (p in probes) {
                    val ps = WorldGeography.sampleTerrain(bz.x + p[0], bz.z + p[1])
                    assertEquals("Mode $mode: Bear territory ${bz.id} perimeter must be dry land", 0f, ps.waterDepth, 0.001f)
                }

                // 2. Must NOT be inside a forest or borrow a forest name
                assertFalse("Mode $mode: Bear territory ${bz.id} must not be named '깊은 숲'", bz.nameKo.contains("깊은 숲"))
                assertTrue(
                    "Mode $mode: Bear territory ${bz.id} must exclude random continental trees via isInsideSpecializedTerrainZone",
                    WorldGeography.isInsideSpecializedTerrainZone(bz.x, bz.z)
                )

                // 3. STRICT ZERO-OVERLAP with inner Aurelia zones (FOREST, IRON_MINE, MEADOW, QUARRY, HERO_RABBIT, HERO_MUDFLAT)
                if (WorldGeography.hasLockedCentralVillage) {
                    val dForest = hypot(bz.x - WorldGeography.FOREST_X, bz.z - WorldGeography.FOREST_Z)
                    val minForest = bz.radius + WorldGeography.FOREST_R + 70f
                    assertTrue(
                        "Mode $mode: Bear territory ${bz.id} (${bz.x},${bz.z}) overlaps inner FOREST dist=$dForest < $minForest",
                        dForest >= minForest
                    )
                    val dMine = hypot(bz.x - WorldGeography.IRON_MINE_X, bz.z - WorldGeography.IRON_MINE_Z)
                    assertTrue(
                        "Mode $mode: Bear territory ${bz.id} overlaps IRON_MINE dist=$dMine",
                        dMine >= bz.radius + WorldGeography.IRON_MINE_R + 60f
                    )
                    val dMeadow = hypot(bz.x - WorldGeography.MEADOW_X, bz.z - WorldGeography.MEADOW_Z)
                    assertTrue(
                        "Mode $mode: Bear territory ${bz.id} overlaps MEADOW dist=$dMeadow",
                        dMeadow >= bz.radius + WorldGeography.MEADOW_R + 60f
                    )
                    val dQuarry = hypot(bz.x - WorldGeography.QUARRY_X, bz.z - WorldGeography.QUARRY_Z)
                    assertTrue(
                        "Mode $mode: Bear territory ${bz.id} overlaps QUARRY dist=$dQuarry",
                        dQuarry >= bz.radius + WorldGeography.QUARRY_R + 60f
                    )
                    val dHeroRabbit = hypot(bz.x - WorldGeography.HERO_RABBIT_X, bz.z - WorldGeography.HERO_RABBIT_Z)
                    assertTrue(
                        "Mode $mode: Bear territory ${bz.id} overlaps HERO_RABBIT dist=$dHeroRabbit",
                        dHeroRabbit >= bz.radius + WorldGeography.HERO_RABBIT_R + 120f
                    )
                    assertFalse(
                        "Mode $mode: Bear territory ${bz.id} must stay clear of Citadel Wall",
                        WorldGeography.isNearCitadelWall(bz.x, bz.z, 45f)
                    )
                }

                // 4. STRICT ZERO-OVERLAP with EVERY Expanded Zone (ALL Forests, Iron Mines, Granite Quarries!)
                for (ez in WorldGeography.allExpandedZones) {
                    val d = hypot(bz.x - ez.x, bz.z - ez.z)
                    val minClear = bz.radius + ez.radius + if (ez.kind == ExpandedZoneKind.FOREST) 80f else 60f
                    assertTrue(
                        "Mode $mode: Bear territory ${bz.id} (${bz.x},${bz.z}) overlaps ${ez.kind} ${ez.id} (${ez.x},${ez.z}) dist=$d < $minClear",
                        d >= minClear
                    )
                }

                // 5. STRICT ZERO-OVERLAP with Flower Meadows, Mudflats, Fossils, Ruins, Lakes, Sandbars, Volcanoes, Other Wildlife
                for (fm in WorldGeography.flowerMeadowSites) {
                    val d = hypot(bz.x - fm.x, bz.z - fm.z)
                    val minClear = bz.radius + fm.radius + 60f
                    assertTrue(
                        "Mode $mode: Bear territory ${bz.id} overlaps flower meadow ${fm.id} dist=$d < $minClear",
                        d >= minClear
                    )
                }
                for (mf in WorldGeography.mudflatSites) {
                    val d = hypot(bz.x - mf.x, bz.z - mf.z)
                    val minClear = bz.radius + maxOf(mf.rx, mf.rz) + 50f
                    assertTrue(
                        "Mode $mode: Bear territory ${bz.id} overlaps mudflat ${mf.id} dist=$d < $minClear",
                        d >= minClear
                    )
                }
                for (fs in WorldGeography.fossilSites) {
                    val d = hypot(bz.x - fs.x, bz.z - fs.z)
                    val minClear = bz.radius + maxOf(fs.rx, fs.rz) + 50f
                    assertTrue(
                        "Mode $mode: Bear territory ${bz.id} overlaps fossil site ${fs.id} dist=$d < $minClear",
                        d >= minClear
                    )
                }
                for (rs in WorldGeography.ruinsSites) {
                    val d = hypot(bz.x - rs.x, bz.z - rs.z)
                    val minClear = bz.radius + maxOf(rs.rx, rs.rz) + 50f
                    assertTrue(
                        "Mode $mode: Bear territory ${bz.id} overlaps ruins site ${rs.id} dist=$d < $minClear",
                        d >= minClear
                    )
                }
                for (l in WorldGeography.expandedLakes) {
                    val d = hypot(bz.x - l.x, bz.z - l.z)
                    val minClear = bz.radius + maxOf(l.rx, l.rz) + 50f
                    assertTrue(
                        "Mode $mode: Bear territory ${bz.id} overlaps lake ${l.id} dist=$d < $minClear",
                        d >= minClear
                    )
                }
                for (vp in WorldGeography.activeVolcanoPatches) {
                    val d = hypot(bz.x - vp.cx, bz.z - vp.cz)
                    val minClear = bz.radius + vp.radius + 100f
                    assertTrue(
                        "Mode $mode: Bear territory ${bz.id} overlaps volcano dist=$d < $minClear",
                        d >= minClear
                    )
                }
                for (other in WorldGeography.wildlifeHotspotZones) {
                    if (other.id == bz.id) continue
                    val d = hypot(bz.x - other.x, bz.z - other.z)
                    val minClear = bz.radius + other.radius + 120f
                    assertTrue(
                        "Mode $mode: Bear territory ${bz.id} overlaps wildlife zone ${other.id} dist=$d < $minClear",
                        d >= minClear
                    )
                }

                // 6. Location banner & bear population integrity
                val desc = WorldGeography.describeLocation(bz.x, bz.z, bz.viewDistance)
                assertEquals("Mode $mode: describeLocation at ${bz.id} must match nameKo", bz.nameKo, desc.first)

                val group = groups.firstOrNull { it.id == "wildlife_group_${bz.id}" }
                assertNotNull("Mode $mode: Bear group must exist for ${bz.id}", group)
                assertEquals("Mode $mode: Bear group ${bz.id} must host 24 bears", 24, group!!.animals.size)
                assertTrue(
                    "Mode $mode: All actors in ${bz.id} must have BEAR shape",
                    group.animals.all { it.species.shape == WildlifeBodyShape.BEAR }
                )
            }
        }
    }

    @Test
    fun ultraPrecisionBearMeshHasSmoothNormalsFurUvsAndLifelikeUrsineAnatomy() {
        val meshes = WorldWildlifeBuilder.buildWildlifeUnitMeshes()
        val bv = meshes.bearVerts
        assertEquals("Bear mesh must be 11-float aligned", 0, bv.size % 11)
        val vertCount = bv.size / 11
        assertEquals("Bear mesh must be triangle-aligned", 0, vertCount % 3)
        assertTrue("Ultra-precision bear mesh must have rich sculpted anatomical detail (got $vertCount verts)", vertCount >= 6000)

        var minY = Float.POSITIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        var minZ = Float.POSITIVE_INFINITY
        var maxZ = Float.NEGATIVE_INFINITY
        var nonConstantUvCount = 0
        var i = 0
        while (i < bv.size) {
            for (k in 0 until 11) {
                assertTrue("Bear mesh float must be finite", bv[i + k].isFinite())
            }
            val py = bv[i + 1]
            val pz = bv[i + 2]
            if (py < minY) minY = py
            if (py > maxY) maxY = py
            if (pz < minZ) minZ = pz
            if (pz > maxZ) maxZ = pz
            val nx = bv[i + 3]; val ny = bv[i + 4]; val nz = bv[i + 5]
            val nLen = sqrt(nx * nx + ny * ny + nz * nz)
            assertTrue("Bear vertex normal must be unit-length ($nLen)", nLen in 0.95f..1.05f)
            val u = bv[i + 6]; val v = bv[i + 7]
            if (abs(u - 0.5f) > 0.02f || abs(v - 0.5f) > 0.02f) {
                nonConstantUvCount++
            }
            i += 11
        }
        assertTrue("Bear plantigrade paws must sit grounded near y=0 (minY=$minY)", minY in -0.05f..0.06f)
        assertTrue("Bear grizzly shoulder hump & ears must reach lifelike silhouette height (maxY=$maxY)", maxY >= 1.52f)
        assertTrue("Bear muzzle & body must span full ursine length (minZ=$minZ, maxZ=$maxZ)", maxZ >= 1.35f && minZ <= -1.10f)
        assertTrue("Bear mesh must have mapped shaggy fur UVs across surface", nonConstantUvCount > vertCount * 3 / 4)
    }
}
