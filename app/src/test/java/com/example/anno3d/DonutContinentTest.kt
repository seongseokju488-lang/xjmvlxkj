package com.example.anno3d

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

class DonutContinentTest {

    private lateinit var prevMode: WorldMapMode

    @Before
    fun setUp() {
        prevMode = WorldGeography.currentMapMode
        WorldGeography.setMapMode(WorldMapMode.DONUT_CONTINENT)
    }

    @After
    fun tearDown() {
        WorldGeography.setMapMode(prevMode)
    }

    @Test
    fun donutTopology_hasInnerSea_continuousRingLandmass_andOuterOcean() {
        // 1. Center and inner circular sea (r <= 24,000u) must be strictly ocean
        assertTrue(
            "Origin (0, 0) must be deep inside the inner sea",
            WorldGeography.continentMask(0f, 0f) < -0.5f
        )
        for (r in floatArrayOf(8_000f, 16_000f, 23_500f)) {
            for (deg in 0 until 360 step 30) {
                val rad = deg * PI / 180.0
                val x = (cos(rad) * r).toFloat()
                val z = (sin(rad) * r).toFloat()
                val m = WorldGeography.continentMask(x, z)
                assertTrue("Inner sea point (r=$r, deg=$deg) must be ocean, got mask=$m", m < 0f)
            }
        }

        // 2. Continuous ultra-large donut ring landmass (r in 33,000..69,000u) must be 100% dry land around all 360 degrees
        for (r in floatArrayOf(34_000f, 45_000f, 52_000f, 62_000f, 69_000f)) {
            for (deg in 0 until 360 step 15) {
                val rad = deg * PI / 180.0
                val x = (cos(rad) * r).toFloat()
                val z = (sin(rad) * r).toFloat()
                val m = WorldGeography.continentMask(x, z)
                assertTrue("Donut ring point (r=$r, deg=$deg) must be dry land, got mask=$m", m > 0.15f)
            }
        }

        // 3. Outer surrounding ocean (cardinal edges r = 83,500u + all 4 corners) must be strictly ocean
        for (deg in 0 until 360 step 15) {
            val rad = deg * PI / 180.0
            val x = (cos(rad) * 84_500f).toFloat()
            val z = (sin(rad) * 84_500f).toFloat()
            val m = WorldGeography.continentMask(x, z)
            assertTrue("Outer ocean point (r=84500, deg=$deg) must be ocean, got mask=$m", m < 0f)
        }
        val corners = arrayOf(
            floatArrayOf(-82_000f, -82_000f),
            floatArrayOf(82_000f, -82_000f),
            floatArrayOf(-82_000f, 82_000f),
            floatArrayOf(82_000f, 82_000f)
        )
        for (c in corners) {
            val m = WorldGeography.continentMask(c[0], c[1])
            assertTrue("Outer corner (${c[0]}, ${c[1]}) must be ocean, got mask=$m", m < -0.5f)
        }
    }

    @Test
    fun donutLandArea_isUltraLarge_exceedingCentralSeaByWideMargin() {
        fun estimateLandArea(mode: WorldMapMode, gridN: Int): Double {
            WorldGeography.setMapMode(mode)
            val w = WorldGeography.worldWidthFor(mode).toDouble()
            val d = WorldGeography.worldDepthFor(mode).toDouble()
            val cellArea = (w / gridN) * (d / gridN)
            var landCells = 0
            for (iz in 0 until gridN) {
                val z = ((iz + 0.5) / gridN - 0.5) * d
                for (ix in 0 until gridN) {
                    val x = ((ix + 0.5) / gridN - 0.5) * w
                    if (WorldGeography.continentMask(x.toFloat(), z.toFloat()) > 0f) {
                        landCells++
                    }
                }
            }
            return landCells * cellArea
        }

        val centralSeaArea = estimateLandArea(WorldMapMode.CENTRAL_SEA, 120)
        val donutArea = estimateLandArea(WorldMapMode.DONUT_CONTINENT, 120)
        val ratio = donutArea / centralSeaArea

        assertTrue(
            "Donut land area must exceed 14.5B sq u (got ${"%.2f".format(donutArea / 1e9)}B)",
            donutArea > 14.5e9
        )
        assertTrue(
            "Donut land area must be at least 1.6x Central Sea land area (got ${"%.2f".format(ratio)}x)",
            ratio >= 1.60
        )
    }

    @Test
    fun donutWorldSystems_populatedAndValid() {
        assertFalse("Donut Continent has no locked Aurelia (0,0) village", WorldGeography.hasLockedCentralVillage)
        assertTrue("Donut Continent uses unified temperate style", WorldGeography.isTemperateUnifiedStyle)
        assertEquals(DonutContinentSpec.WORLD_WIDTH, WorldGeography.activeWorldWidth, 0.5f)
        assertEquals(DonutContinentSpec.WORLD_DEPTH, WorldGeography.activeWorldDepth, 0.5f)
        assertEquals(12, WorldGeography.expandedRivers.size)
        assertEquals(16, WorldGeography.expandedLakes.size)
        assertTrue("Mountain canyons should be removed", WorldGeography.mountainCanyons.isEmpty())
        assertTrue(
            "Waterfall/canyon landmark should be removed",
            WorldGeography.landmarks.none { it.id == "canyon_waterfall_hero" }
        )
        assertEquals(24, DonutContinentSpec.donutCities.size)
        assertEquals(10, WorldGeography.oceanHotspotZones.size)
        assertEquals(13, WorldGeography.coralReefSites.size)
        assertTrue("Donut landmarks should be populated", WorldGeography.landmarks.size >= 16)

        // Verify ocean hotspots cover BOTH inner circular sea AND outer surrounding ocean
        val innerSeaHotspots = WorldGeography.oceanHotspotZones.count {
            hypot(it.x, it.z) < DonutContinentSpec.INNER_SEA_RADIUS
        }
        val outerOceanHotspots = WorldGeography.oceanHotspotZones.count {
            hypot(it.x, it.z) > DonutContinentSpec.OUTER_COAST_RADIUS
        }
        assertTrue("Must have ocean hotspots inside the inner sea (got $innerSeaHotspots)", innerSeaHotspots >= 4)
        assertTrue("Must have ocean hotspots in the outer ocean (got $outerOceanHotspots)", outerOceanHotspots >= 4)

        // Verify spawn point is on dry land on the southern inner coast
        val spawnSample = WorldGeography.sampleTerrain(DonutContinentSpec.SPAWN_X, DonutContinentSpec.SPAWN_Z)
        assertTrue("Spawn point must be on dry land (waterDepth=${spawnSample.waterDepth})", spawnSample.waterDepth <= 0f)
        assertTrue("Spawn point elevation must be positive (h=${spawnSample.height})", spawnSample.height > 1.0f)

        // Verify catalog registration
        val catalogMap = SavedMapCatalog.findById(SavedMapCatalog.DONUT_CONTINENT_ID)
        assertEquals(WorldMapMode.DONUT_CONTINENT, catalogMap.mapMode)
        assertTrue("SavedMapCatalog.savedMaps must include Donut Continent", SavedMapCatalog.savedMaps.any { it.id == SavedMapCatalog.DONUT_CONTINENT_ID })
    }

    @Test
    fun donutCylindricalWrap_wrapsEastWestSeamlessly() {
        val w = DonutContinentSpec.WORLD_WIDTH
        val halfW = DonutContinentSpec.HALF_W
        val wrappedRight = WorldGeography.wrapWorldX(halfW + 1_250f)
        assertEquals(-halfW + 1_250f, wrappedRight, 0.5f)
        val wrappedLeft = WorldGeography.wrapWorldX(-halfW - 2_400f)
        assertEquals(halfW - 2_400f, wrappedLeft, 0.5f)
        assertEquals(0f, WorldGeography.wrapWorldX(w), 0.5f)
    }

    @Test
    fun donutMeshTileVertexCounts_fitWithin16BitIndexLimit() {
        val innerTileVerts = (DonutContinentSpec.INNER_RING_HALF_COLS + 1) * (DonutContinentSpec.INNER_RING_ROWS + 1)
        val outerTileVerts = (DonutContinentSpec.OUTER_COLS + 1) * (DonutContinentSpec.OUTER_ROWS + 1)
        assertTrue("Inner ring tile verts ($innerTileVerts) must be <= 65535", innerTileVerts <= 65535)
        assertTrue("Outer ring tile verts ($outerTileVerts) must be <= 65535", outerTileVerts <= 65535)
    }
}
