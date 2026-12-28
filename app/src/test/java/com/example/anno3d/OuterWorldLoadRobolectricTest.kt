package com.example.anno3d

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OuterWorldLoadRobolectricTest {

    @Test
    fun worldPbrTexturesGenerateCleanlyOnMultiCore() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val bmps = WorldPbrTextures.generateBitmaps(context.resources)
        try {
            assertEquals(1024, bmps.grassDiff.width)
            assertEquals(1024, bmps.grassBr.width)
            assertEquals(1024, bmps.rockDiff.width)
            assertEquals(1024, bmps.rockBr.width)
            assertEquals(1024, bmps.sandSnowDiff.width)
            assertEquals(1024, bmps.sandSnowBr.width)
            assertEquals(512, bmps.foliageDiff.width)
            assertEquals(512, bmps.fortressAshlarDiff.width)
            assertEquals(512, bmps.fortressPlinthDiff.width)
            assertEquals(512, bmps.rallyParadeMosaicDiff.width)
            assertEquals(512, bmps.rallyParadeMosaicBr.width)
            assertEquals(512, bmps.rallyVelvetDamaskDiff.width)
            assertEquals(512, bmps.rallyVelvetDamaskBr.width)
            assertEquals(512, bmps.rallyBronzeReliefDiff.width)
            assertEquals(512, bmps.rallyBronzeReliefBr.width)
            assertEquals(512, bmps.vineyardTuscanStoneDiff.width)
            assertEquals(512, bmps.vineyardTuscanStoneBr.width)
            assertEquals(512, bmps.vineyardTerracottaTileDiff.width)
            assertEquals(512, bmps.vineyardTerracottaTileBr.width)
            assertEquals(512, bmps.vineyardGrapeFoliageDiff.width)
            assertEquals(512, bmps.vineyardGrapeFoliageBr.width)
            assertEquals(512, bmps.waterNormal.width)
            assertEquals(512, bmps.waterOptics.width)
            assertFalse(bmps.rockDiff.isRecycled)
            assertFalse(bmps.sandSnowDiff.isRecycled)
        } finally {
            WorldPbrTextures.recycleBitmaps(bmps)
        }
    }

    @Test
    fun rallyPointUltraPrecisionMeshAndMaterialsBuildCleanly() {
        val data = WorldRallyPointBuilder.buildRallyPoint()
        assertTrue("Rally Point must emit geometry chunks", data.matChunks.isNotEmpty())
        assertTrue("Rally Point must emit ground shadows", data.shadowVerts.isNotEmpty())
        assertTrue("Rally Point must emit watering trough water", data.waterVerts.isNotEmpty())

        val customMats = data.matChunks.map { it.customMat }.toSet()
        assertTrue("Expected RALLY_PARADE_MOSAIC material", customMats.contains(CustomWorldMat.RALLY_PARADE_MOSAIC))
        assertTrue("Expected RALLY_VELVET_DAMASK material", customMats.contains(CustomWorldMat.RALLY_VELVET_DAMASK))
        assertTrue("Expected RALLY_BRONZE_RELIEF material", customMats.contains(CustomWorldMat.RALLY_BRONZE_RELIEF))

        for (chunk in data.matChunks) {
            assertEquals(0, chunk.verts.size % 11)
            val vertCount = chunk.verts.size / 11
            assertTrue("Chunk vertex count must fit 16-bit signed index range", vertCount in 1..32767)
            for (v in chunk.verts) {
                assertTrue("Vertex coordinate/attribute must be finite", v.isFinite())
            }
            for (idx in chunk.indices) {
                val u = idx.toInt() and 0xFFFF
                assertTrue("Index $u out of range [0, $vertCount)", u in 0 until vertCount)
            }
        }
    }

    @Test
    fun vineyardUltraPrecisionMeshAndMaterialsBuildCleanly() {
        val data = WorldVineyardBuilder.buildVineyard()
        assertTrue("Vineyard must emit geometry chunks", data.matChunks.isNotEmpty())
        assertTrue("Vineyard must emit 5-float shadow quads", data.shadowVerts.isNotEmpty())
        assertEquals("Shadow verts must align to 30-float quads", 0, data.shadowVerts.size % 30)
        assertTrue("Vineyard must emit 5-float rinse trough water", data.waterVerts.isNotEmpty())
        assertEquals("Water verts must align to 30-float quads", 0, data.waterVerts.size % 30)

        val customMats = data.matChunks.map { it.customMat }.toSet()
        assertTrue("Expected VINEYARD_TUSCAN_STONE material", customMats.contains(CustomWorldMat.VINEYARD_TUSCAN_STONE))
        assertTrue("Expected VINEYARD_TERRACOTTA_TILE material", customMats.contains(CustomWorldMat.VINEYARD_TERRACOTTA_TILE))
        assertTrue("Expected VINEYARD_GRAPE_FOLIAGE material", customMats.contains(CustomWorldMat.VINEYARD_GRAPE_FOLIAGE))
        assertFalse(
            "Vineyard windows and lanterns must not use SMELTER_MOLTEN lava texture",
            customMats.contains(CustomWorldMat.SMELTER_MOLTEN)
        )
        assertTrue(
            "Vineyard trees and vines must emit living alpha-cutout MatId.TREE_LEAVES (CustomWorldMat.NONE) boughs",
            data.matChunks.any { it.mat == MatId.TREE_LEAVES && it.customMat == CustomWorldMat.NONE }
        )

        for (chunk in data.matChunks) {
            assertEquals(0, chunk.verts.size % 11)
            val vertCount = chunk.verts.size / 11
            assertTrue("Chunk vertex count must fit 16-bit signed index range", vertCount in 1..32767)
            for (v in chunk.verts) {
                assertTrue("Vertex coordinate/attribute must be finite", v.isFinite())
            }
            for (idx in chunk.indices) {
                val u = idx.toInt() and 0xFFFF
                assertTrue("Index $u out of range [0, $vertCount)", u in 0 until vertCount)
            }
        }

        val workerMesh = WorldVineyardBuilder.buildVineyardWorkerUnitMesh()
        assertTrue("Worker body verts must be non-empty", workerMesh.bodyVerts.isNotEmpty() && workerMesh.bodyVerts.size % 11 == 0)
        assertTrue("Worker coat verts must be non-empty", workerMesh.coatVerts.isNotEmpty() && workerMesh.coatVerts.size % 11 == 0)
        assertTrue("Worker prop verts must be non-empty", workerMesh.propVerts.isNotEmpty() && workerMesh.propVerts.size % 11 == 0)
    }

    @Test
    fun armorAndArrowWorkshopsBuildCleanlyWithLivingTreesAndWorkers() {
        val armor = WorldArmorWorkshopBuilder.buildArmorWorkshop()
        val arrow = WorldArrowWorkshopBuilder.buildArrowWorkshop()
        for ((name, data) in listOf("ArmorWorkshop" to armor, "ArrowWorkshop" to arrow)) {
            assertTrue("$name must emit geometry chunks", data.matChunks.isNotEmpty())
            assertTrue("$name must emit ground shadows", data.shadowVerts.isNotEmpty())
            assertEquals("$name shadows must align to 30-float quads", 0, data.shadowVerts.size % 30)
            assertTrue("$name must emit quenching trough water", data.waterVerts.isNotEmpty())
            assertEquals("$name water must align to 30-float quads", 0, data.waterVerts.size % 30)
            assertTrue(
                "$name must emit living alpha-cutout MatId.TREE_LEAVES (CustomWorldMat.NONE) trees",
                data.matChunks.any { it.mat == MatId.TREE_LEAVES && it.customMat == CustomWorldMat.NONE }
            )
            for (chunk in data.matChunks) {
                assertEquals(0, chunk.verts.size % 11)
                val vertCount = chunk.verts.size / 11
                assertTrue("$name chunk vertex count must fit 16-bit index range", vertCount in 1..32767)
                for (v in chunk.verts) assertTrue("$name vertex attribute must be finite", v.isFinite())
                for (idx in chunk.indices) {
                    val u = idx.toInt() and 0xFFFF
                    assertTrue("$name index $u out of range [0, $vertCount)", u in 0 until vertCount)
                }
            }
        }
        val armorWorkers = WorldArmorWorkshopBuilder.buildArmorWorkerUnitMesh()
        assertTrue(armorWorkers.bodyVerts.isNotEmpty() && armorWorkers.coatVerts.isNotEmpty() && armorWorkers.propVerts.isNotEmpty())
        assertEquals(8, WorldArmorWorkshopBuilder.buildArmorWorkerActors().size)

        val arrowWorkers = WorldArrowWorkshopBuilder.buildArrowWorkerUnitMesh()
        assertTrue(arrowWorkers.bodyVerts.isNotEmpty() && arrowWorkers.coatVerts.isNotEmpty() && arrowWorkers.propVerts.isNotEmpty())
        assertEquals(8, WorldArrowWorkshopBuilder.buildArrowWorkerActors().size)

        val landmarks = WorldGeography.landmarks
        assertTrue("Expected armor_workshop landmark", landmarks.any { it.id == "armor_workshop" })
        assertTrue("Expected arrow_workshop landmark", landmarks.any { it.id == "arrow_workshop" })
    }

    @Test
    fun outerWorldCoreAndInitialStagesBuildCleanlyInBothMapModes() {
        val prevMode = WorldGeography.currentMapMode
        try {
            for (mode in listOf(WorldMapMode.NINE_CONTINENTS, WorldMapMode.SUPERCONTINENT)) {
                WorldGeography.setMapMode(mode)
                val core = WorldExpansionRenderer.buildCoreGeometryOnly()
                try {
                    assertEquals("Expected 13 terrain tiers in $mode", 13, core.indexedChunks.size)
                    assertTrue("Expected ocean chunks in $mode", core.oceanChunks.isNotEmpty())
                    assertNotNull("Expected atlas bitmap in $mode", core.atlasBitmap)
                    assertNotNull("Expected bathymetry bitmap in $mode", core.bathyBitmap)
                    assertFalse("Bathy bitmap must not be recycled in $mode", core.bathyBitmap.isRecycled)
                    assertTrue("Tier 0 must have tiles in $mode", core.indexedChunks[0].tiles.isNotEmpty())
                    assertTrue("Tier 2 must have tiles in $mode", core.indexedChunks[2].tiles.isNotEmpty())
                } finally {
                    if (!core.bathyBitmap.isRecycled) core.bathyBitmap.recycle()
                }
            }

            WorldGeography.setMapMode(WorldMapMode.NINE_CONTINENTS)
            run {
                val stage1 = WorldExpansionRenderer.buildPropsAndSettlementsBatch()
                assertTrue("Stage 1 must contain settlement/forest chunks", stage1.settlementChunks.isNotEmpty())
                assertTrue("Stage 1 must contain shadow chunks", stage1.shadowChunks.isNotEmpty())
            }

            run {
                val stage2 = WorldExpansionRenderer.buildAureliaZonesBatch()
                assertTrue("Stage 2 must contain Aurelia zone chunks", stage2.settlementChunks.isNotEmpty())
                assertTrue("Stage 2 must contain inland water chunks", stage2.waterChunks.isNotEmpty())
            }
        } finally {
            WorldGeography.setMapMode(prevMode)
        }
    }

    @Test
    fun coalesceMatChunksMortonClusteringKeepsBoundsTightAndIndicesValid() {
        fun makeClusterChunk(cx: Float, cz: Float, vertCount: Int): WorldMatChunk {
            val verts = FloatArray(vertCount * 11)
            for (v in 0 until vertCount) {
                val base = v * 11
                verts[base] = cx + (v % 10) * 0.5f
                verts[base + 1] = 2f + (v % 3) * 0.4f
                verts[base + 2] = cz + ((v / 10) % 10) * 0.5f
                verts[base + 4] = 1f
            }
            val indices = ShortArray(6) { idx -> (idx % vertCount).toShort() }
            return WorldMatChunk(
                mat = MatId.TREE_LEAVES,
                verts = verts,
                indices = indices,
                cx = cx,
                cy = 2f,
                cz = cz,
                radius = 500f, // Intentionally inflated source radius to verify exact vertex AABB recomputation
                customMat = CustomWorldMat.NONE
            )
        }

        // Interleave two clusters inside the same 2800f spatial sector so naive order would merge opposite corners
        val input = mutableListOf<WorldMatChunk?>(
            makeClusterChunk(100f, 100f, 15000),
            makeClusterChunk(2400f, 2400f, 15000),
            makeClusterChunk(110f, 110f, 12000),
            makeClusterChunk(2410f, 2410f, 12000)
        )
        val merged = WorldExpansionRenderer.coalesceMatChunks(input)
        assertEquals("Morton sorting should coalesce into 2 spatially local VBOs", 2, merged.size)

        for (chunk in merged) {
            val vCount = chunk.verts.size / 11
            assertTrue("Merged vertex count must stay within 16-bit limit", vCount in 1..28000)
            assertTrue("Recomputed bounding radius should be tightly bounded (< 30f), was ${chunk.radius}", chunk.radius < 30f)
            for (idx in chunk.indices) {
                val u = idx.toInt() and 0xFFFF
                assertTrue("Merged index $u out of bounds [0, $vCount)", u in 0 until vCount)
            }
        }
    }

    @Test
    fun realEarthGlobeMatchesRealShapesScaleAndBuildsCleanly() {
        val prevMode = WorldGeography.currentMapMode
        try {
            // Capture locked central village & Aurelia heartland reference samples in NINE_CONTINENTS
            WorldGeography.setMapMode(WorldMapMode.NINE_CONTINENTS)
            val refCenter = WorldGeography.sampleTerrain(0f, 0f)
            val refHeartland = WorldGeography.sampleTerrain(420f, -310f)

            // Switch to REAL_EARTH
            WorldGeography.setMapMode(WorldMapMode.REAL_EARTH)
            WorldGeography.warmUpCaches()

            // 1. Locked central village & heartland match 1:1
            val earthCenter = WorldGeography.sampleTerrain(0f, 0f)
            val earthHeartland = WorldGeography.sampleTerrain(420f, -310f)
            assertEquals("Center village height must remain locked", refCenter.height, earthCenter.height, 0.01f)
            assertEquals("Inner heartland height must remain locked", refHeartland.height, earthHeartland.height, 0.05f)

            // 2. Iconic real-world continents & islands must be dry land (continentMask > 0)
            val expectedLand = listOf(
                "Korea (Seoul)" to (127.5f to 36.5f),
                "Japan (Honshu)" to (138.5f to 36.2f),
                "Europe (Paris)" to (2.3f to 48.8f),
                "Italy" to (12.5f to 42.5f),
                "Great Britain" to (-1.5f to 52.5f),
                "North America (USA)" to (-98.0f to 40.0f),
                "South America (Brazil)" to (-58.0f to -12.0f),
                "Africa (Central)" to (20.0f to 5.0f),
                "Madagascar" to (46.8f to -19.0f),
                "India" to (78.5f to 22.0f),
                "Australia" to (134.0f to -25.0f),
                "Greenland" to (-42.0f to 72.0f),
                "Antarctica" to (20.0f to -78.0f)
            )
            for ((label, lonLat) in expectedLand) {
                val x = RealEarthSpec.lonToX(lonLat.first)
                val z = RealEarthSpec.latToZ(lonLat.second)
                val mask = WorldGeography.continentMask(x, z)
                assertTrue("Expected $label (${lonLat.first}, ${lonLat.second}) to be dry land, mask=$mask", mask > 0.02f)
            }

            // 3. Major oceans & inland seas must be water (continentMask < 0)
            val expectedOcean = listOf(
                "Pacific Ocean" to (-140.0f to 0.0f),
                "Atlantic Ocean" to (-35.0f to 25.0f),
                "Indian Ocean" to (75.0f to -20.0f),
                "Mediterranean Sea" to (18.0f to 35.0f),
                "Southern Ocean" to (0.0f to -55.0f)
            )
            for ((label, lonLat) in expectedOcean) {
                val x = RealEarthSpec.lonToX(lonLat.first)
                val z = RealEarthSpec.latToZ(lonLat.second)
                val mask = WorldGeography.continentMask(x, z)
                assertTrue("Expected $label (${lonLat.first}, ${lonLat.second}) to be ocean, mask=$mask", mask < -0.02f)
            }

            // 4. Verify total land area is ~1/1,000 of real Earth's land area (148,940 km² = 148.94B sq u)
            val cols = 360
            val rows = 180
            val cellW = RealEarthSpec.WORLD_WIDTH / cols
            val cellD = RealEarthSpec.WORLD_DEPTH / rows
            val cellAreaKm2 = (cellW.toDouble() * cellD.toDouble()) / 1_000_000.0
            var landCells = 0
            var areaWeightedCosLat = 0.0
            var totalCosLat = 0.0
            for (r in 0 until rows) {
                val z = -RealEarthSpec.HALF_D + (r + 0.5f) * cellD
                val latRad = Math.toRadians(RealEarthSpec.zToLat(z).toDouble())
                val cosLat = kotlin.math.cos(latRad).coerceAtLeast(0.0)
                for (c in 0 until cols) {
                    val x = -RealEarthSpec.HALF_W + (c + 0.5f) * cellW
                    totalCosLat += cosLat
                    if (WorldGeography.continentMask(x, z) > 0f) {
                        landCells++
                        areaWeightedCosLat += cosLat
                    }
                }
            }
            val flatLandAreaKm2 = landCells * cellAreaKm2
            val sphericalLandRatio = areaWeightedCosLat / totalCosLat
            val targetKm2 = 148_940.0 // 148,940,000 km² / 1,000
            println("REAL_EARTH_AUDIT flatLandAreaKm2=$flatLandAreaKm2 targetKm2=$targetKm2 flatLandRatio=${landCells.toDouble() / (cols * rows)} sphericalLandRatio=$sphericalLandRatio")
            assertTrue(
                "Flat land area should be within ~7% of exact 1/1,000 of Earth (148,940 km²), was $flatLandAreaKm2 km²",
                flatLandAreaKm2 in 138_000.0..160_000.0
            )

            // 5. Verify full 13-tier geometry, 2:1 atlas, settlements, and zone stages build cleanly (scoped like GPU upload)
            run {
                val core = WorldExpansionRenderer.buildCoreGeometryOnly()
                try {
                    assertEquals("Expected 13 terrain tiers in REAL_EARTH", 13, core.indexedChunks.size)
                    assertEquals("Expected 400px wide 2:1 atlas", 400, core.atlasBitmap.width)
                    assertEquals("Expected 200px tall 2:1 atlas", 200, core.atlasBitmap.height)
                    assertTrue("Expected ocean chunks in REAL_EARTH", core.oceanChunks.isNotEmpty())
                    assertTrue("Ocean chunk count should stay bounded (< 1600), was ${core.oceanChunks.size}", core.oceanChunks.size < 1600)
                } finally {
                    if (!core.bathyBitmap.isRecycled) core.bathyBitmap.recycle()
                    if (!core.atlasBitmap.isRecycled) core.atlasBitmap.recycle()
                }
            }

            run {
                val stage1 = WorldExpansionRenderer.buildPropsAndSettlementsBatch()
                assertTrue("REAL_EARTH stage 1 must emit settlements & flora", stage1.settlementChunks.isNotEmpty())
            }
            run {
                val stage2 = WorldExpansionRenderer.buildAureliaZonesBatch()
                assertTrue("REAL_EARTH stage 2 must emit Aurelia locked zones", stage2.settlementChunks.isNotEmpty())
            }
            run {
                val stage3 = WorldExpansionRenderer.buildOuterZonesBatch()
                assertTrue("REAL_EARTH stage 3 must emit global rivers/lakes/zones", stage3.settlementChunks.isNotEmpty())
                assertTrue("REAL_EARTH stage 3 must emit global freshwater rivers/lakes", stage3.waterChunks.isNotEmpty())
            }

            // 6. Verify SavedMapCatalog includes REAL_EARTH
            assertTrue("SavedMapCatalog must expose real_earth map", SavedMapCatalog.savedMaps.any { it.id == SavedMapCatalog.REAL_EARTH_ID })
        } finally {
            WorldGeography.setMapMode(prevMode)
        }
    }

    @Test
    fun pikeAndCannonWorkshopsBuildCleanlyInNineContinentsMap() {
        val prevMode = WorldGeography.currentMapMode
        try {
            WorldGeography.setMapMode(WorldMapMode.NINE_CONTINENTS)

            val pike = WorldPikeWorkshopBuilder.buildPikeWorkshop()
            val cannon = WorldCannonWorkshopBuilder.buildCannonWorkshop()

            fun verifyArsenalMesh(label: String, data: WorldArsenalMeshData) {
                assertTrue("$label must produce material chunks", data.matChunks.isNotEmpty())
                assertTrue("$label must produce shadow quads", data.shadowVerts.isNotEmpty())
                assertEquals("$label shadow verts must be 30-float aligned", 0, data.shadowVerts.size % 30)
                assertTrue("$label must produce quenching/cooling water quads", data.waterVerts.isNotEmpty())
                assertEquals("$label water verts must be 30-float aligned", 0, data.waterVerts.size % 30)
                // Must have living alpha-cutout trees (MatId.TREE_LEAVES + CustomWorldMat.NONE)
                assertTrue(
                    "$label must contain living MatId.TREE_LEAVES foliage",
                    data.matChunks.any { it.mat == MatId.TREE_LEAVES && it.customMat == CustomWorldMat.NONE }
                )
                for (c in data.matChunks) {
                    assertTrue("$label chunk verts must be non-empty", c.verts.isNotEmpty())
                    assertEquals("$label chunk verts must be 11-float stride", 0, c.verts.size % 11)
                    assertTrue("$label chunk indices must be non-empty", c.indices.isNotEmpty())
                    val maxIdx = c.verts.size / 11
                    for (idx in c.indices) {
                        val u = idx.toInt() and 0xFFFF
                        assertTrue("$label index $u out of bounds ($maxIdx)", u < maxIdx)
                    }
                    for (v in c.verts) {
                        assertTrue("$label vertex must be finite", v.isFinite())
                    }
                }
            }

            verifyArsenalMesh("PikeWorkshop", pike)
            verifyArsenalMesh("CannonWorkshop", cannon)

            // Verify 60fps craftsmen meshes (11-float stride) & 8 actors each
            val pikeMesh = WorldPikeWorkshopBuilder.buildPikeWorkerUnitMesh()
            assertTrue(pikeMesh.bodyVerts.isNotEmpty() && pikeMesh.bodyVerts.size % 11 == 0)
            assertTrue(pikeMesh.coatVerts.isNotEmpty() && pikeMesh.coatVerts.size % 11 == 0)
            assertTrue(pikeMesh.propVerts.isNotEmpty() && pikeMesh.propVerts.size % 11 == 0)
            assertEquals(8, WorldPikeWorkshopBuilder.buildPikeWorkerActors().size)

            val cannonMesh = WorldCannonWorkshopBuilder.buildCannonWorkerUnitMesh()
            assertTrue(cannonMesh.bodyVerts.isNotEmpty() && cannonMesh.bodyVerts.size % 11 == 0)
            assertTrue(cannonMesh.coatVerts.isNotEmpty() && cannonMesh.coatVerts.size % 11 == 0)
            assertTrue(cannonMesh.propVerts.isNotEmpty() && cannonMesh.propVerts.size % 11 == 0)
            assertEquals(8, WorldCannonWorkshopBuilder.buildCannonWorkerActors().size)

            // Verify World Atlas landmarks & close-up location titles
            val landmarks = WorldGeography.landmarks
            assertTrue("Missing pike_workshop landmark", landmarks.any { it.id == "pike_workshop" && it.nameKo == "아노 장창 제작소" })
            assertTrue("Missing cannon_workshop landmark", landmarks.any { it.id == "cannon_workshop" && it.nameKo == "아노 대포 제작소" })
            assertEquals("아노 장창 제작소", WorldGeography.describeLocation(WorldGeography.PIKE_WORKSHOP_X, WorldGeography.PIKE_WORKSHOP_Z, 80f).first)
            assertEquals("아노 대포 제작소", WorldGeography.describeLocation(WorldGeography.CANNON_WORKSHOP_X, WorldGeography.CANNON_WORKSHOP_Z, 80f).first)

            // Verify strictly outside locked ±72 x ±62 village & clear of the Royal Citadel Wall
            assertTrue(
                kotlin.math.abs(WorldGeography.PIKE_WORKSHOP_X) > WorldGeography.VILLAGE_HALF_W ||
                    kotlin.math.abs(WorldGeography.PIKE_WORKSHOP_Z) > WorldGeography.VILLAGE_HALF_D
            )
            assertTrue(
                kotlin.math.abs(WorldGeography.CANNON_WORKSHOP_X) > WorldGeography.VILLAGE_HALF_W ||
                    kotlin.math.abs(WorldGeography.CANNON_WORKSHOP_Z) > WorldGeography.VILLAGE_HALF_D
            )
            assertTrue(
                "Pike Workshop must stay clear of Royal Citadel Wall",
                !WorldGeography.isNearCitadelWall(WorldGeography.PIKE_WORKSHOP_X, WorldGeography.PIKE_WORKSHOP_Z, halfCorridor = 22f)
            )
            assertTrue(
                "Cannon Foundry must stay clear of Royal Citadel Wall",
                !WorldGeography.isNearCitadelWall(WorldGeography.CANNON_WORKSHOP_X, WorldGeography.CANNON_WORKSHOP_Z, halfCorridor = 22f)
            )
        } finally {
            WorldGeography.setMapMode(prevMode)
        }
    }
}
