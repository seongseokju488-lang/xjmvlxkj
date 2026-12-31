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

    @Test
    fun marketplaceAiGaitAndUltraPrecisionGraphicsWorkCleanlyInNineContinentsMap() {
        val prevMode = WorldGeography.currentMapMode
        try {
            WorldGeography.setMapMode(WorldMapMode.NINE_CONTINENTS)

            // 1. Ultra-precision Grand Marketplace geometry, living alpha-cutout trees & zero molten windows
            val market = WorldMarketplaceBuilder.buildMarketplace()
            assertTrue("Marketplace must emit material chunks", market.matChunks.isNotEmpty())
            assertTrue("Marketplace must emit shadows", market.shadowVerts.isNotEmpty())
            assertTrue("Marketplace must emit fountain water", market.waterVerts.isNotEmpty())
            assertTrue(
                "Marketplace must emit living alpha-cutout MatId.TREE_LEAVES (CustomWorldMat.NONE) foliage",
                market.matChunks.any { it.mat == MatId.TREE_LEAVES && it.customMat == CustomWorldMat.NONE }
            )
            assertFalse(
                "Marketplace windows/lanterns must never use SMELTER_MOLTEN",
                market.matChunks.any { it.customMat == CustomWorldMat.SMELTER_MOLTEN }
            )
            for (c in market.matChunks) {
                assertEquals("Marketplace chunk verts must be 11-float stride", 0, c.verts.size % 11)
                val vCount = c.verts.size / 11
                assertTrue("Chunk vertex count must fit 16-bit signed index range", vCount in 1..32767)
                for (v in c.verts) assertTrue("Vertex attribute must be finite", v.isFinite())
                for (idx in c.indices) {
                    val u = idx.toInt() and 0xFFFF
                    assertTrue("Index $u out of range [0, $vCount)", u in 0 until vCount)
                }
            }

            // 2. Articulated 1.72m citizen mesh encodes all 4 skeletal bone IDs (0=legs, 1=torso/head, 2=L arm, 3=R arm)
            val mesh = WorldMarketplaceBuilder.buildMarketCitizenUnitMesh()
            assertTrue(mesh.bodyVerts.isNotEmpty() && mesh.bodyVerts.size % 11 == 0)
            assertTrue(mesh.coatVerts.isNotEmpty() && mesh.coatVerts.size % 11 == 0)
            assertTrue(mesh.metalVerts.isNotEmpty() && mesh.metalVerts.size % 11 == 0)
            val observedBones = HashSet<Int>()
            for (arr in listOf(mesh.bodyVerts, mesh.coatVerts, mesh.metalVerts)) {
                var o = 0
                while (o < arr.size) {
                    for (k in 0 until 11) assertTrue("Citizen mesh float must be finite", arr[o + k].isFinite())
                    val bone = kotlin.math.floor(arr[o + 7] * 0.1f + 0.05f).toInt()
                    observedBones.add(bone)
                    o += 11
                }
            }
            assertTrue("Expected legs/torso/left-arm/right-arm bones (0..3), got $observedBones", observedBones.containsAll(listOf(0, 1, 2, 3)))

            // 3. Stateful locked-village-style human AI & distance-integrated bipedal gait simulation
            val actors = WorldMarketplaceBuilder.buildMarketCitizenActors()
            assertEquals("Expected 24 marketplace citizens (10 merchants + 14 shoppers)", 24, actors.size)
            val sim = MarketplaceCitizenSim()
            sim.init(actors)
            assertEquals(24, sim.count)

            var sawWalking = false
            var sawPaused = false
            var totalDisplacement = 0f
            val startLx = FloatArray(sim.count) { sim.citizens[it].lx }
            val startLz = FloatArray(sim.count) { sim.citizens[it].lz }

            // Step 360 frames (~6 seconds at 60 FPS)
            for (frame in 0 until 360) {
                sim.step(1f / 60f)
                for (i in 0 until sim.count) {
                    val c = sim.citizens[i]
                    assertTrue("visX must be finite", sim.visX[i].isFinite())
                    assertTrue("visY must be finite", sim.visY[i].isFinite())
                    assertTrue("visZ must be finite", sim.visZ[i].isFinite())
                    assertTrue("visGait must be finite", sim.visGait[i].isFinite())
                    assertTrue("visWalk must be in [0, 1]", sim.visWalk[i] in 0f..1f)
                    if (c.role == MarketCitizenRole.SHOPPER) {
                        if (c.state == MarketplaceCitizenSim.STATE_WALKING) sawWalking = true
                        if (c.state == MarketplaceCitizenSim.STATE_PAUSED) sawPaused = true
                        // Shoppers must stay cleanly inside cobblestone square & clear of Lion Fountain basin
                        assertTrue("Shopper lx out of plaza: ${c.lx}", c.lx in -12.5f..12.5f)
                        assertTrue("Shopper lz out of plaza: ${c.lz}", c.lz in -7.5f..12.5f)
                        val fDist = kotlin.math.sqrt(c.lx * c.lx + (c.lz - 1.2f) * (c.lz - 1.2f))
                        assertTrue("Shopper clipped into central fountain basin: dist=$fDist", fDist > 2.85f)
                    }
                }
            }
            for (i in 0 until sim.count) {
                if (sim.citizens[i].role == MarketCitizenRole.SHOPPER) {
                    val dx = sim.citizens[i].lx - startLx[i]
                    val dz = sim.citizens[i].lz - startLz[i]
                    totalDisplacement += kotlin.math.sqrt(dx * dx + dz * dz)
                }
            }
            assertTrue("Shoppers must organically walk", sawWalking)
            assertTrue("Shoppers must organically pause to browse", sawPaused)
            assertTrue("Shoppers must travel smoothly across the plaza (disp=$totalDisplacement)", totalDisplacement > 25f)
        } finally {
            WorldGeography.setMapMode(prevMode)
        }
    }

    @Test
    fun allBuildingWorkersEncodeSkeletalBonesWithoutWalkingStretchAndWorkshopsAreDistinct() {
        val prevMode = WorldGeography.currentMapMode
        try {
            WorldGeography.setMapMode(WorldMapMode.NINE_CONTINENTS)

            data class WorkerBuffers(
                val label: String,
                val body: FloatArray,
                val coat: FloatArray,
                val prop: FloatArray
            )

            val allWorkers = listOf(
                WorldArmorWorkshopBuilder.buildArmorWorkerUnitMesh().let { WorkerBuffers("Armor", it.bodyVerts, it.coatVerts, it.propVerts) },
                WorldArrowWorkshopBuilder.buildArrowWorkerUnitMesh().let { WorkerBuffers("Arrow", it.bodyVerts, it.coatVerts, it.propVerts) },
                WorldPikeWorkshopBuilder.buildPikeWorkerUnitMesh().let { WorkerBuffers("Pike", it.bodyVerts, it.coatVerts, it.propVerts) },
                WorldCannonWorkshopBuilder.buildCannonWorkerUnitMesh().let { WorkerBuffers("Cannon", it.bodyVerts, it.coatVerts, it.propVerts) },
                WorldVineyardBuilder.buildVineyardWorkerUnitMesh().let { WorkerBuffers("Vineyard", it.bodyVerts, it.coatVerts, it.propVerts) },
                WorldWineryBuilder.buildWineryWorkerUnitMesh().let { WorkerBuffers("Winery", it.bodyVerts, it.coatVerts, it.propVerts) },
                WorldSilkwormFarmBuilder.buildSilkwormWorkerUnitMesh().let { WorkerBuffers("Silkworm", it.bodyVerts, it.coatVerts, it.propVerts) },
                WorldWeavingMillBuilder.buildWeavingWorkerUnitMesh().let { WorkerBuffers("Weaving", it.bodyVerts, it.coatVerts, it.propVerts) },
                WorldGarmentWorkshopBuilder.buildGarmentWorkerUnitMesh().let { WorkerBuffers("Garment", it.bodyVerts, it.coatVerts, it.propVerts) },
                WorldCoastalEstatesBuilder.buildSaltWorkerUnitMesh().let { WorkerBuffers("Salt", it.bodyVerts, it.coatVerts, it.propVerts) },
                WorldCoastalEstatesBuilder.buildSugarcaneWorkerUnitMesh().let { WorkerBuffers("Sugarcane", it.bodyVerts, it.coatVerts, it.propVerts) },
                WorldTradingPostBuilder.buildTradingPostWorkerUnitMesh().let { WorkerBuffers("TradingPost", it.bodyVerts, it.coatVerts, it.metalVerts) },
                WorldMushroomFarmBuilder.buildMushroomWorkerUnitMesh().let { WorkerBuffers("Mushroom", it.bodyVerts, it.coatVerts, it.metalVerts) },
                WorldPotteryWorkshopBuilder.buildPotteryWorkerUnitMesh().let { WorkerBuffers("Pottery", it.bodyVerts, it.coatVerts, it.metalVerts) },
                WorldHarborBuilder.buildHarborWorkerUnitMesh().let { WorkerBuffers("Harbor", it.bodyVerts, it.coatVerts, it.metalVerts) },
                WorldShipyardBuilder.buildShipyardWorkerUnitMesh().let { WorkerBuffers("Shipyard", it.bodyVerts, it.coatVerts, it.metalVerts) },
                WorldUniversityBuilder.buildUniversityScholarUnitMesh().let { WorkerBuffers("University", it.bodyVerts, it.coatVerts, it.propVerts) },
                WorldResearchInstituteBuilder.buildResearchScientistUnitMesh().let { WorkerBuffers("ResearchInstitute", it.bodyVerts, it.coatVerts, it.propVerts) },
                WorldSanctuaryBuilder.buildSanctuaryClergyUnitMesh().let { WorkerBuffers("Sanctuary", it.bodyVerts, it.coatVerts, it.propVerts) }
            )

            for (w in allWorkers) {
                val bodyBones = HashSet<Int>()
                var o = 0
                assertEquals("${w.label} body stride", 0, w.body.size % 11)
                while (o < w.body.size) {
                    val x = w.body[o]
                    val y = w.body[o + 1]
                    val bone = kotlin.math.floor(w.body[o + 7] * 0.1f + 0.05f).toInt()
                    assertTrue("${w.label} body bone out of range: $bone", bone in 0..4)
                    bodyBones.add(bone)
                    // Critical anti-stretch invariant: NO upper-body/head vertex (y > 0.90) may ever be bone 0 (legs)!
                    if (bone == 0) {
                        assertTrue("${w.label} misclassified upper-body vertex y=$y as leg bone 0!", y <= 0.90f)
                        assertTrue("${w.label} misclassified centerline vertex x=$x as leg bone 0!", kotlin.math.abs(x) >= 0.01f)
                    }
                    o += 11
                }
                assertTrue("${w.label} body must contain legs (0) AND torso/head (1), got $bodyBones", bodyBones.contains(0) && bodyBones.contains(1))

                // Coat/tunic buffer must NEVER contain leg bone 0 (which would rip the tunic in half while walking!)
                o = 0
                assertEquals("${w.label} coat stride", 0, w.coat.size % 11)
                while (o < w.coat.size) {
                    val bone = kotlin.math.floor(w.coat[o + 7] * 0.1f + 0.05f).toInt()
                    assertTrue("${w.label} coat vertex must not be leg bone 0, got $bone", bone in 1..4)
                    o += 11
                }

                // Prop/metal buffer must encode valid bone IDs (never misclassified as legs!)
                o = 0
                assertEquals("${w.label} prop stride", 0, w.prop.size % 11)
                while (o < w.prop.size) {
                    val bone = kotlin.math.floor(w.prop[o + 7] * 0.1f + 0.05f).toInt()
                    assertTrue("${w.label} prop vertex must not be leg bone 0, got $bone", bone in 1..4)
                    o += 11
                }
            }

            // Verify all 4 redesigned Royal Arsenal Workshops have distinct architectural footprints/heights/palettes
            val armor = WorldArmorWorkshopBuilder.buildArmorWorkshop()
            val arrow = WorldArrowWorkshopBuilder.buildArrowWorkshop()
            val pike = WorldPikeWorkshopBuilder.buildPikeWorkshop()
            val cannon = WorldCannonWorkshopBuilder.buildCannonWorkshop()

            fun maxHeight(data: WorldArsenalMeshData): Float {
                var maxY = -1e9f
                var minY = 1e9f
                for (c in data.matChunks) {
                    var i = 1
                    while (i < c.verts.size) {
                        val y = c.verts[i]
                        if (y > maxY) maxY = y
                        if (y < minY) minY = y
                        i += 11
                    }
                }
                return maxY - minY
            }

            val hArmor = maxHeight(armor)
            val hArrow = maxHeight(arrow)
            val hPike = maxHeight(pike)
            val hCannon = maxHeight(cannon)
            assertTrue("Armor Bastion & Keep should have imposing height (>10m), was $hArmor", hArmor > 10f)
            assertTrue("Arrow Wind-Tower should soar (>12m), was $hArrow", hArrow > 12f)
            assertTrue("Pike Basilica & Spear-Spire Belfry should soar (>13m), was $hPike", hPike > 13f)
            assertTrue("Cannon Foundry Smokestack should tower (>14m), was $hCannon", hCannon > 14f)
            assertTrue("Arrow Workshop should feature terracotta clay tile roofing", arrow.matChunks.any { it.mat == MatId.ROOF_TERRACOTTA })
            assertTrue("Pike Workshop should feature Flemish red-brick basilica masonry", pike.matChunks.any { it.mat == MatId.WALL_BRICK && it.customMat == CustomWorldMat.MARKET_BRICK })
            assertTrue("Cannon Workshop should feature brick casting rotunda & smokestack", cannon.matChunks.any { it.mat == MatId.WALL_BRICK && it.customMat == CustomWorldMat.SMELTER_BRICK })
            // Verify SMELTER_MOLTEN in Arrow Workshop is strictly confined to the low recessed arrowhead brazier hearth (never upper windows/lanterns)
            val arrowBaseY = WorldGeography.sampleTerrain(WorldGeography.ARROW_WORKSHOP_X, WorldGeography.ARROW_WORKSHOP_Z).height
            for (c in arrow.matChunks) {
                if (c.customMat == CustomWorldMat.SMELTER_MOLTEN) {
                    var i = 1
                    while (i < c.verts.size) {
                        assertTrue("Arrow Workshop SMELTER_MOLTEN must stay in low hearth, found y=${c.verts[i]}", c.verts[i] < arrowBaseY + 2.2f)
                        i += 11
                    }
                }
            }
        } finally {
            WorldGeography.setMapMode(prevMode)
        }
    }

    @Test
    fun realEarthOrbitalClipRatioAndBathymetryPotEnableCrispMaxZoomOut() {
        // 1. Ground/village & regional distances (<= 25,000) must remain 100% unchanged
        assertEquals(1.0f, AnnoGlRenderer.computeNearClip(20f), 1e-4f)
        assertEquals(2.5f, AnnoGlRenderer.computeNearClip(100f), 1e-4f)
        assertEquals(625f, AnnoGlRenderer.computeNearClip(25000f), 1e-3f)
        assertEquals(14400f, AnnoGlRenderer.computeFarClip(100f), 1e-3f)
        assertEquals(114000f, AnnoGlRenderer.computeFarClip(25000f), 1e-2f)

        // 2. Planetary max zoom-out (d = 860,000) must maintain tight far/near ratio <= 15 for Z-fighting-free coastlines
        val earthD = AnnoGlRenderer.EARTH_MAX_DISTANCE
        val near = AnnoGlRenderer.computeNearClip(earthD)
        val far = AnnoGlRenderer.computeFarClip(earthD)
        val ratio = far / near
        assertTrue("Orbital far/near ratio should be <= 15 for crisp depth precision, was $ratio", ratio <= 15f)
        // Must never clip closest terrain (~320,000+ away at 39 deg pitch) and must cover full 1,008,000x504,000 Earth
        assertTrue("Orbital nearClip ($near) must stay safely below 260,000", near < 260000f)
        assertTrue("Orbital farClip ($far) must comfortably cover full Earth globe (> 1,500,000)", far > 1500000f)

        // 3. REAL_EARTH bathymetry texture must be power-of-two so GLES2 hardware mipmaps activate cleanly
        val prevMode = WorldGeography.currentMapMode
        try {
            WorldGeography.setMapMode(WorldMapMode.REAL_EARTH)
            val (atlas, bathy) = WorldGeography.generateAtlasAndBathymetryBitmaps()
            try {
                val w = bathy.width
                val h = bathy.height
                assertTrue("REAL_EARTH bathymetry width $w must be POT", w > 0 && (w and (w - 1)) == 0)
                assertTrue("REAL_EARTH bathymetry height $h must be POT", h > 0 && (h and (h - 1)) == 0)
            } finally {
                if (!atlas.isRecycled) atlas.recycle()
                if (!bathy.isRecycled) bathy.recycle()
            }
        } finally {
            WorldGeography.setMapMode(prevMode)
        }
    }

    @Test
    fun universityAndResearchInstituteBuildCleanlyWithDistinctArchitectureAndAntiStretchActors() {
        val prevMode = WorldGeography.currentMapMode
        try {
            WorldGeography.setMapMode(WorldMapMode.NINE_CONTINENTS)

            val uni = WorldUniversityBuilder.buildUniversity()
            val res = WorldResearchInstituteBuilder.buildResearchInstitute()

            fun verifyComplex(label: String, data: WorldArsenalMeshData, cx: Float, cz: Float): Float {
                assertTrue("$label must emit material chunks", data.matChunks.isNotEmpty())
                assertTrue("$label must emit contact shadows", data.shadowVerts.isNotEmpty())
                assertTrue("$label must emit live water basin quads", data.waterVerts.isNotEmpty())
                assertTrue(
                    "$label must emit living alpha-cutout MatId.TREE_LEAVES foliage",
                    data.matChunks.any { it.mat == MatId.TREE_LEAVES && it.customMat == CustomWorldMat.NONE }
                )
                assertFalse(
                    "$label windows/lanterns must never use SMELTER_MOLTEN",
                    data.matChunks.any { it.customMat == CustomWorldMat.SMELTER_MOLTEN }
                )
                val baseY = WorldGeography.renderedTerrainY(cx, cz)
                var maxY = -1e9f
                for (c in data.matChunks) {
                    assertEquals("$label chunk stride", 0, c.verts.size % 11)
                    val vCount = c.verts.size / 11
                    assertTrue("$label vertex count must fit signed 16-bit index range", vCount in 1..32767)
                    var i = 0
                    while (i < c.verts.size) {
                        for (k in 0 until 11) assertTrue("$label vertex attribute finite", c.verts[i + k].isFinite())
                        val y = c.verts[i + 1]
                        if (y > maxY) maxY = y
                        i += 11
                    }
                    for (idx in c.indices) {
                        val u = idx.toInt() and 0xFFFF
                        assertTrue("$label index $u out of [0, $vCount)", u in 0 until vCount)
                    }
                }
                return maxY - baseY
            }

            val hUni = verifyComplex("University", uni, WorldGeography.UNIVERSITY_X, WorldGeography.UNIVERSITY_Z)
            val hRes = verifyComplex("ResearchInstitute", res, WorldGeography.RESEARCH_INSTITUTE_X, WorldGeography.RESEARCH_INSTITUTE_Z)
            assertTrue("University copper dome should soar (>13m raw), was $hUni", hUni > 13f)
            assertTrue("Research Institute observatory & spire should soar (>13m raw), was $hRes", hRes > 13f)
            // Keep Town Hall (peak 23.3u) as the tallest building in the world after OUTER_LANDMARK_SCALE (0.78f)
            val scaledUni = hUni * WorldGeography.OUTER_LANDMARK_SCALE
            val scaledRes = hRes * WorldGeography.OUTER_LANDMARK_SCALE
            assertTrue("Scaled University peak ($scaledUni) must remain safely below Town Hall (23.3u)", scaledUni < 20f)
            assertTrue("Scaled Research Institute peak ($scaledRes) must remain safely below Town Hall (23.3u)", scaledRes < 20f)

            // Verify 8 animated actors each
            val scholars = WorldUniversityBuilder.buildUniversityScholarActors()
            val scientists = WorldResearchInstituteBuilder.buildResearchScientistActors()
            assertEquals("University must have 8 scholars", 8, scholars.size)
            assertEquals("Research Institute must have 8 scientists", 8, scientists.size)
            assertTrue("University must include strolling students", scholars.any { it.role == UniversityScholarRole.STUDENT_STROLLER })
            assertTrue("Research Institute must include strolling scientists", scientists.any { it.role == ResearchScientistRole.RESEARCH_STROLLER })

            // Verify landmarks, HUD labels, clearances, and non-overlapping footprints
            val lmIds = WorldGeography.landmarks.map { it.id }.toSet()
            assertTrue("university landmark missing", lmIds.contains("university"))
            assertTrue("research_institute landmark missing", lmIds.contains("research_institute"))
            assertEquals("아노 대학교", WorldGeography.describeLocation(WorldGeography.UNIVERSITY_X, WorldGeography.UNIVERSITY_Z, 80f).first)
            assertEquals("아노 연구소", WorldGeography.describeLocation(WorldGeography.RESEARCH_INSTITUTE_X, WorldGeography.RESEARCH_INSTITUTE_Z, 80f).first)

            // Strictly outside locked ±72 x ±62 village & clear of Royal Citadel Wall
            assertTrue(
                kotlin.math.abs(WorldGeography.UNIVERSITY_X) > WorldGeography.VILLAGE_HALF_W ||
                    kotlin.math.abs(WorldGeography.UNIVERSITY_Z) > WorldGeography.VILLAGE_HALF_D
            )
            assertTrue(
                kotlin.math.abs(WorldGeography.RESEARCH_INSTITUTE_X) > WorldGeography.VILLAGE_HALF_W ||
                    kotlin.math.abs(WorldGeography.RESEARCH_INSTITUTE_Z) > WorldGeography.VILLAGE_HALF_D
            )
            assertFalse(
                "University must stay clear of Royal Citadel Wall",
                WorldGeography.isNearCitadelWall(WorldGeography.UNIVERSITY_X, WorldGeography.UNIVERSITY_Z, halfCorridor = 22f)
            )
            assertFalse(
                "Research Institute must stay clear of Royal Citadel Wall",
                WorldGeography.isNearCitadelWall(WorldGeography.RESEARCH_INSTITUTE_X, WorldGeography.RESEARCH_INSTITUTE_Z, halfCorridor = 22f)
            )

            // Verify clean separation between University, Research Institute, Cannon Foundry, Weaving Mill, and Silkworm Farm
            val s = WorldGeography.OUTER_LANDMARK_SCALE
            fun clearOf(ax: Float, az: Float, ahw: Float, ahd: Float, bx: Float, bz: Float, bhw: Float, bhd: Float): Boolean {
                val dx = kotlin.math.abs(ax - bx)
                val dz = kotlin.math.abs(az - bz)
                return dx > (ahw + bhw) * s + 6f || dz > (ahd + bhd) * s + 6f
            }
            assertTrue(
                "University and Research Institute must not overlap",
                clearOf(
                    WorldGeography.UNIVERSITY_X, WorldGeography.UNIVERSITY_Z, WorldGeography.UNIVERSITY_HALF_W, WorldGeography.UNIVERSITY_HALF_D,
                    WorldGeography.RESEARCH_INSTITUTE_X, WorldGeography.RESEARCH_INSTITUTE_Z, WorldGeography.RESEARCH_INSTITUTE_HALF_W, WorldGeography.RESEARCH_INSTITUTE_HALF_D
                )
            )
            assertTrue(
                "University and Cannon Foundry must not overlap",
                clearOf(
                    WorldGeography.UNIVERSITY_X, WorldGeography.UNIVERSITY_Z, WorldGeography.UNIVERSITY_HALF_W, WorldGeography.UNIVERSITY_HALF_D,
                    WorldGeography.CANNON_WORKSHOP_X, WorldGeography.CANNON_WORKSHOP_Z, WorldGeography.CANNON_WORKSHOP_HALF_W, WorldGeography.CANNON_WORKSHOP_HALF_D
                )
            )
            assertTrue(
                "University and Weaving Mill must not overlap",
                clearOf(
                    WorldGeography.UNIVERSITY_X, WorldGeography.UNIVERSITY_Z, WorldGeography.UNIVERSITY_HALF_W, WorldGeography.UNIVERSITY_HALF_D,
                    WorldGeography.WEAVING_MILL_X, WorldGeography.WEAVING_MILL_Z, WorldGeography.WEAVING_MILL_HALF_W, WorldGeography.WEAVING_MILL_HALF_D
                )
            )
            assertTrue(
                "Research Institute and Silkworm Farm must not overlap",
                clearOf(
                    WorldGeography.RESEARCH_INSTITUTE_X, WorldGeography.RESEARCH_INSTITUTE_Z, WorldGeography.RESEARCH_INSTITUTE_HALF_W, WorldGeography.RESEARCH_INSTITUTE_HALF_D,
                    WorldGeography.SILKWORM_FARM_X, WorldGeography.SILKWORM_FARM_Z, WorldGeography.SILKWORM_FARM_HALF_W, WorldGeography.SILKWORM_FARM_HALF_D
                )
            )
        } finally {
            WorldGeography.setMapMode(prevMode)
        }
    }

    @Test
    fun sanctuaryBuildsCleanlyWithCruciformBasilicaRoseWindowAndAntiStretchClergy() {
        val prevMode = WorldGeography.currentMapMode
        try {
            WorldGeography.setMapMode(WorldMapMode.NINE_CONTINENTS)

            val sanctuary = WorldSanctuaryBuilder.buildSanctuary()
            assertTrue("Sanctuary must emit material chunks", sanctuary.matChunks.isNotEmpty())
            assertTrue("Sanctuary must emit contact shadows", sanctuary.shadowVerts.isNotEmpty())
            assertTrue("Sanctuary must emit live Blessing Pool water quads", sanctuary.waterVerts.isNotEmpty())
            assertTrue(
                "Sanctuary must emit living alpha-cutout MatId.TREE_LEAVES Sacred Cypress & Oak foliage",
                sanctuary.matChunks.any { it.mat == MatId.TREE_LEAVES && it.customMat == CustomWorldMat.NONE }
            )
            assertFalse(
                "Sanctuary stained-glass & candles must never use SMELTER_MOLTEN",
                sanctuary.matChunks.any { it.customMat == CustomWorldMat.SMELTER_MOLTEN }
            )

            val baseY = WorldGeography.renderedTerrainY(WorldGeography.SANCTUARY_X, WorldGeography.SANCTUARY_Z)
            var maxY = -1e9f
            for (c in sanctuary.matChunks) {
                assertEquals("Sanctuary chunk stride", 0, c.verts.size % 11)
                val vCount = c.verts.size / 11
                assertTrue("Sanctuary vertex count must fit signed 16-bit index range", vCount in 1..32767)
                var i = 0
                while (i < c.verts.size) {
                    for (k in 0 until 11) assertTrue("Sanctuary vertex attribute finite", c.verts[i + k].isFinite())
                    val y = c.verts[i + 1]
                    if (y > maxY) maxY = y
                    i += 11
                }
                for (idx in c.indices) {
                    val u = idx.toInt() and 0xFFFF
                    assertTrue("Sanctuary index $u out of [0, $vCount)", u in 0 until vCount)
                }
            }

            val rawHeight = maxY - baseY
            val scaledHeight = rawHeight * WorldGeography.OUTER_LANDMARK_SCALE
            assertTrue("Sanctuary twin bell spires should soar (>14m raw), was $rawHeight", rawHeight > 14f)
            assertTrue("Scaled Sanctuary peak ($scaledHeight) must remain safely below Town Hall (23.3u)", scaledHeight < 20f)

            // Verify 8 animated clergy & pilgrim actors
            val clergy = WorldSanctuaryBuilder.buildSanctuaryClergyActors()
            assertEquals("Sanctuary must have 8 clergy/pilgrim actors", 8, clergy.size)
            assertTrue("Sanctuary must include strolling pilgrims", clergy.any { it.role == SanctuaryClergyRole.PILGRIM_STROLLER })

            // Verify landmark, HUD label, and scenic collision-free placement
            val lmIds = WorldGeography.landmarks.map { it.id }.toSet()
            assertTrue("sanctuary landmark missing", lmIds.contains("sanctuary"))
            assertEquals("아노 성소", WorldGeography.describeLocation(WorldGeography.SANCTUARY_X, WorldGeography.SANCTUARY_Z, 80f).first)
            assertTrue(
                kotlin.math.abs(WorldGeography.SANCTUARY_X) > WorldGeography.VILLAGE_HALF_W ||
                    kotlin.math.abs(WorldGeography.SANCTUARY_Z) > WorldGeography.VILLAGE_HALF_D
            )
            assertFalse(
                "Sanctuary must stay clear of Royal Citadel Wall",
                WorldGeography.isNearCitadelWall(WorldGeography.SANCTUARY_X, WorldGeography.SANCTUARY_Z, halfCorridor = 22f)
            )
            assertTrue(
                "Sanctuary must sit on dry upland well clear of Emerald Lake",
                WorldGeography.emeraldLakeNormDist(WorldGeography.SANCTUARY_X, WorldGeography.SANCTUARY_Z) > 1.25f
            )

            val s = WorldGeography.OUTER_LANDMARK_SCALE
            fun clearOf(bx: Float, bz: Float, bhw: Float, bhd: Float): Boolean {
                val dx = kotlin.math.abs(WorldGeography.SANCTUARY_X - bx)
                val dz = kotlin.math.abs(WorldGeography.SANCTUARY_Z - bz)
                return dx > (WorldGeography.SANCTUARY_HALF_W + bhw) * s + 6f || dz > (WorldGeography.SANCTUARY_HALF_D + bhd) * s + 6f
            }
            assertTrue("Sanctuary must not overlap Silkworm Farm", clearOf(WorldGeography.SILKWORM_FARM_X, WorldGeography.SILKWORM_FARM_Z, WorldGeography.SILKWORM_FARM_HALF_W, WorldGeography.SILKWORM_FARM_HALF_D))
            assertTrue("Sanctuary must not overlap Research Institute", clearOf(WorldGeography.RESEARCH_INSTITUTE_X, WorldGeography.RESEARCH_INSTITUTE_Z, WorldGeography.RESEARCH_INSTITUTE_HALF_W, WorldGeography.RESEARCH_INSTITUTE_HALF_D))
            assertTrue("Sanctuary must not overlap Glassworks", clearOf(WorldGeography.GLASSWORKS_X, WorldGeography.GLASSWORKS_Z, WorldGeography.GLASSWORKS_HALF_W, WorldGeography.GLASSWORKS_HALF_D))
        } finally {
            WorldGeography.setMapMode(prevMode)
        }
    }

    @Test
    fun realEarthContinentCoastlinesAreRoundedSmoothAndPreserveAllMajorLandmasses() {
        val prevMode = WorldGeography.currentMapMode
        try {
            WorldGeography.setMapMode(WorldMapMode.REAL_EARTH)
            RealEarthSpec.warmUp()

            // 1. Verify C1-continuous, zero-jump coastline transition across multiple real continental shores
            val transects = arrayOf(
                // (startLon, endLon, lat) crossing coastlines cleanly
                floatArrayOf(-20f, -10f, 15f),   // West Africa Atlantic coast
                floatArrayOf(-42f, -30f, -8f),   // Brazil Eastern Cape (formerly sharp polygon corner!)
                floatArrayOf(124f, 132f, 36.8f), // Korean Peninsula West & East coasts
                floatArrayOf(110f, 120f, -25f)   // Western Australia coast
            )
            for (tr in transects) {
                val lon0 = tr[0]; val lon1 = tr[1]; val lat = tr[2]
                val wz = RealEarthSpec.latToZ(lat)
                val steps = 240
                var prev = RealEarthSpec.evalLandMask(RealEarthSpec.lonToX(lon0), wz)
                var crossedShore = false
                var maxShoreStep = 0f
                for (i in 1..steps) {
                    val lon = lon0 + (lon1 - lon0) * (i.toFloat() / steps)
                    val cur = RealEarthSpec.evalLandMask(RealEarthSpec.lonToX(lon), wz)
                    if ((prev <= 0f && cur > 0f) || (prev >= 0f && cur < 0f)) {
                        crossedShore = true
                        val jump = kotlin.math.abs(cur - prev)
                        if (jump > maxShoreStep) maxShoreStep = jump
                    }
                    prev = cur
                }
                assertTrue("Transect at lat=$lat must cross a real coastline", crossedShore)
                assertTrue(
                    "Shoreline crossing at lat=$lat must be C1-smooth without step discontinuity (jump=$maxShoreStep)",
                    maxShoreStep < 0.035f
                )
            }

            // 2. Verify all major continents, iconic peninsulas & islands stay cleanly intact after Chaikin + Gaussian rounding
            val mustBeLand = listOf(
                "Central Africa (Origin)" to (15f to 0f),
                "Korea" to (127.5f to 36.8f),
                "Japan Honshu" to (138.0f to 36.2f),
                "Great Britain" to (-1.5f to 53.0f),
                "Italy" to (13.0f to 42.5f),
                "India" to (78.5f to 21.0f),
                "Australia" to (134.0f to -25.0f),
                "Madagascar" to (46.8f to -19.0f),
                "Greenland" to (-42.0f to 72.0f),
                "North America" to (-98.0f to 42.0f),
                "South America" to (-58.0f to -14.0f),
                "Antarctica" to (25.0f to -78.0f)
            )
            for ((name, ll) in mustBeLand) {
                val m = RealEarthSpec.evalLandMask(RealEarthSpec.lonToX(ll.first), RealEarthSpec.latToZ(ll.second))
                assertTrue("$name (${ll.first}, ${ll.second}) must remain land after smoothing (mask=$m)", m > 0.02f)
            }

            // Verify oceans & Caspian Sea remain water
            val mustBeOcean = listOf(
                "Mid Atlantic" to (-35f to 20f),
                "Central Pacific" to (-150f to 0f),
                "Indian Ocean" to (75f to -20f),
                "Caspian Sea" to (51f to 42f)
            )
            for ((name, ll) in mustBeOcean) {
                val m = RealEarthSpec.evalLandMask(RealEarthSpec.lonToX(ll.first), RealEarthSpec.latToZ(ll.second))
                assertTrue("$name must remain water (mask=$m)", m < -0.02f)
            }

            // 3. Verify calibrated global land coverage stays realistic (~22%..36% in equirectangular projection)
            var landSamples = 0
            val nx = 180
            val nz = 90
            for (iz in 0 until nz) {
                val wz = ((iz + 0.5f) / nz - 0.5f) * RealEarthSpec.WORLD_DEPTH
                for (ix in 0 until nx) {
                    val wx = ((ix + 0.5f) / nx - 0.5f) * RealEarthSpec.WORLD_WIDTH
                    if (WorldGeography.continentMask(wx, wz) > 0f) landSamples++
                }
            }
            val landFrac = landSamples.toFloat() / (nx * nz)
            assertTrue("Calibrated Earth land fraction should stay realistic (0.22..0.38), was $landFrac", landFrac in 0.22f..0.38f)
        } finally {
            WorldGeography.setMapMode(prevMode)
        }
    }

    @Test
    fun centralSeaMap_matchesHinomaruShapeCombined9ContinentLandAreaAndLockedGraphics() {
        val prevMode = WorldGeography.currentMapMode
        val pool = java.util.concurrent.Executors.newFixedThreadPool(2)
        try {
            // 1. Measure actual combined land area of all 9 continents in NINE_CONTINENTS mode
            WorldGeography.setMapMode(WorldMapMode.NINE_CONTINENTS)
            val nineW = WorldGeography.activeWorldWidth
            val nineD = WorldGeography.activeWorldDepth
            val gridN = 120
            var nineLandCount = 0
            for (iz in 0 until gridN) {
                val wz = ((iz + 0.5f) / gridN - 0.5f) * nineD
                for (ix in 0 until gridN) {
                    val wx = ((ix + 0.5f) / gridN - 0.5f) * nineW
                    if (WorldGeography.continentMask(wx, wz) > 0f) nineLandCount++
                }
            }
            val nineTotalLandArea = (nineLandCount.toDouble() / (gridN * gridN)) * nineW.toDouble() * nineD.toDouble()

            // 2. Switch to CENTRAL_SEA and validate Japanese-flag proportions & 10x expanded land area
            WorldGeography.setMapMode(WorldMapMode.CENTRAL_SEA)
            assertTrue("CENTRAL_SEA must use locked temperate unified graphics style", WorldGeography.isTemperateUnifiedStyle)
            assertEquals("CENTRAL_SEA width must be 126,000", 126_000f, WorldGeography.activeWorldWidth, 0.1f)
            assertEquals("CENTRAL_SEA depth must be 84,000", 84_000f, WorldGeography.activeWorldDepth, 0.1f)
            assertEquals(
                "CENTRAL_SEA must preserve exact Japanese-flag 3:2 aspect ratio",
                1.5f,
                WorldGeography.activeWorldWidth / WorldGeography.activeWorldDepth,
                0.001f
            )
            assertEquals(
                "Central circular sea diameter must be 3/5 of height (Hinomaru ratio)",
                0.6f,
                (CentralSeaSpec.SEA_RADIUS * 2f) / CentralSeaSpec.WORLD_DEPTH,
                0.001f
            )

            // Verify circular central sea at (0,0) and continuous surrounding land right to all 4 corners
            assertTrue("Center (0,0) must be deep sea", WorldGeography.continentMask(0f, 0f) < -0.5f)
            for (deg in 0 until 360 step 15) {
                val rad = Math.toRadians(deg.toDouble())
                val c = kotlin.math.cos(rad).toFloat()
                val s = kotlin.math.sin(rad).toFloat()
                val innerM = WorldGeography.continentMask(c * 24_400f, s * 24_400f)
                val outerM = WorldGeography.continentMask(c * 26_000f, s * 26_000f)
                assertTrue("Angle $deg inside r=24400 must be circular sea (mask=$innerM)", innerM < -0.02f)
                assertTrue("Angle $deg outside r=26000 must be surrounding land (mask=$outerM)", outerM > 0.02f)
            }
            val corners = arrayOf(
                -62_000f to -41_000f,
                62_000f to -41_000f,
                -62_000f to 41_000f,
                62_000f to 41_000f,
                0f to 41_000f,
                0f to -41_000f,
                -62_000f to 0f,
                62_000f to 0f
            )
            for ((cx, cz) in corners) {
                val m = WorldGeography.continentMask(cx, cz)
                assertTrue("Outer border ($cx, $cz) must be solid land (mask=$m)", m > 0.25f)
            }

            // Verify sampled land area equals ~10.0x combined 9-continent land area
            val csW = WorldGeography.activeWorldWidth
            val csD = WorldGeography.activeWorldDepth
            var csLandCount = 0
            val forbiddenBiomes = setOf(
                WorldBiome.DESERT_DUNES,
                WorldBiome.DESERT_OASIS,
                WorldBiome.CANYON_MESA,
                WorldBiome.SAVANNA,
                WorldBiome.TROPICAL_RAINFOREST,
                WorldBiome.ARCTIC_TUNDRA,
                WorldBiome.GLACIER_ICE,
                WorldBiome.VOLCANO_CALDERA
            )
            for (iz in 0 until gridN) {
                val wz = ((iz + 0.5f) / gridN - 0.5f) * csD
                for (ix in 0 until gridN) {
                    val wx = ((ix + 0.5f) / gridN - 0.5f) * csW
                    val sample = WorldGeography.sampleTerrain(wx, wz)
                    if (WorldGeography.continentMask(wx, wz) > 0f) {
                        csLandCount++
                        assertFalse(
                            "CENTRAL_SEA must preserve locked-zone temperate graphics (found ${sample.biome} at $wx,$wz)",
                            sample.biome in forbiddenBiomes
                        )
                    }
                }
            }
            val csTotalLandArea = (csLandCount.toDouble() / (gridN * gridN)) * csW.toDouble() * csD.toDouble()
            val areaRatio = csTotalLandArea / nineTotalLandArea
            assertTrue(
                "CENTRAL_SEA land area ($csTotalLandArea) must be ~10x combined 9-continent land area ($nineTotalLandArea); ratio=$areaRatio",
                areaRatio in 9.5..10.5
            )

            // 3. Verify spawn, rivers, lakes, coral reefs, coastal estates, catalog & landmarks
            assertTrue(
                "Spawn (${CentralSeaSpec.SPAWN_X}, ${CentralSeaSpec.SPAWN_Z}) must sit on dry land overlooking the southern sea shore",
                WorldGeography.continentMask(CentralSeaSpec.SPAWN_X, CentralSeaSpec.SPAWN_Z) > 0.05f
            )
            assertEquals("CENTRAL_SEA must have 8 radial rivers", 8, WorldGeography.expandedRivers.size)
            assertEquals("CENTRAL_SEA must have 12 inland lakes", 12, WorldGeography.expandedLakes.size)
            assertTrue("CENTRAL_SEA must have coral reefs inside circular sea", WorldGeography.coralReefSites.size >= 8)
            WorldGeography.coralReefSites.forEach { reef ->
                val r = kotlin.math.hypot(reef.x.toDouble(), reef.z.toDouble()).toFloat()
                assertTrue("Coral reef at (${reef.x},${reef.z}) must lie inside circular sea (r=$r)", r < CentralSeaSpec.SEA_RADIUS)
            }
            assertTrue(
                "SavedMapCatalog must register centralSeaMap",
                SavedMapCatalog.savedMaps.any { it.id == SavedMapCatalog.CENTRAL_SEA_ID && it.mapMode == WorldMapMode.CENTRAL_SEA }
            )

            // 4. Verify full WorldExpansionRenderer pipeline (Stage 0..3) builds cleanly
            val core = WorldExpansionRenderer.buildCoreGeometryOnly()
            try {
                assertEquals("Stage 0 must build 13 terrain tiers", 13, core.indexedChunks.size)
                assertTrue("Stage 0 must build circular sea ocean chunks", core.oceanChunks.isNotEmpty())
                assertEquals("Atlas bitmap must be 360x240 (exact 3:2)", 360, core.atlasBitmap.width)
                assertEquals("Atlas bitmap must be 360x240 (exact 3:2)", 240, core.atlasBitmap.height)
                assertEquals("Bathymetry bitmap must be POT 512x512", 512, core.bathyBitmap.width)
                assertEquals("Bathymetry bitmap must be POT 512x512", 512, core.bathyBitmap.height)
                // Verify ocean mesh chunk centers stay strictly inside the circular sea (+ small shoreline overlap)
                val maxAllowedOceanR = CentralSeaSpec.SEA_RADIUS + 3_500f
                core.oceanChunks.forEach { chunk ->
                    val r = kotlin.math.hypot(chunk.cx.toDouble(), chunk.cz.toDouble()).toFloat()
                    assertTrue(
                        "Ocean chunk center (${chunk.cx},${chunk.cz}) must lie inside circular sea basin (r=$r)",
                        r <= maxAllowedOceanR
                    )
                }
            } finally {
                if (!core.bathyBitmap.isRecycled) core.bathyBitmap.recycle()
            }

            val stage1 = WorldExpansionRenderer.buildPropsAndSettlementsBatch()
            assertTrue("Stage 1 must populate surrounding land forests & settlements", stage1.settlementChunks.isNotEmpty())
            assertTrue("Stage 1 must emit tree shadows", stage1.shadowChunks.isNotEmpty())

            val stage2 = WorldExpansionRenderer.buildAureliaZonesBatch()
            assertTrue("Stage 2 must build coastal estates, flower meadows & coral reefs", stage2.settlementChunks.isNotEmpty())
            assertTrue("Stage 2 must build 8 radial rivers & 12 inland lakes", stage2.waterChunks.isNotEmpty())

            val settlements = WorldSettlementBuilder.buildSettlements()
            assertTrue("Stage 3 must build 16 ring port & provincial cities", settlements.matChunks.isNotEmpty())
        } finally {
            pool.shutdownNow()
            WorldGeography.setMapMode(prevMode)
        }
    }

    @Test
    fun citadelWallArchers_areEvenlySpacedAtopRampartsFacingOutwardAndClearOfGatesAndWater() {
        val prevMode = WorldGeography.currentMapMode
        try {
            WorldGeography.setMapMode(WorldMapMode.NINE_CONTINENTS)
            val wallData = WorldFortressWallBuilder.buildCitadelWall()
            assertTrue("Citadel wall masonry chunks must build cleanly", wallData.matChunks.isNotEmpty())

            val gateSystem = CitadelGateSystem()
            gateSystem.init()
            val archers = gateSystem.wallArchers
            assertTrue(
                "Expected balanced garrison of 60..180 wall rampart archers, got ${archers.size}",
                archers.size in 60..180
            )

            // 1. Verify exact outward facing, valid rampart elevation, dry-land placement & gatehouse clearance
            val plan = WorldGeography.citadelWallPlan
            for (a in archers) {
                assertTrue("Archer coordinates must be finite", a.x.isFinite() && a.y.isFinite() && a.z.isFinite())
                val fx = kotlin.math.sin(a.yaw)
                val fz = kotlin.math.cos(a.yaw)
                val dot = fx * a.outX + fz * a.outZ
                assertTrue("Archer yaw must align with outward rampart normal (dot=$dot)", dot > 0.999f)

                val groundY = WorldGeography.renderedTerrainY(a.x, a.z)
                val heightAboveGround = a.y - groundY
                assertTrue(
                    "Archer boots must stand on cobblestone rampart deck (~8.34u above ground), was $heightAboveGround",
                    heightAboveGround in 7.2f..9.5f
                )

                assertTrue(
                    "Rampart archer must not stand over Emerald Lake water",
                    WorldGeography.emeraldLakeNormDist(a.x, a.z) > 1.05f
                )

                for (g in gateSystem.gates) {
                    val dGate = kotlin.math.hypot((a.x - g.cx).toDouble(), (a.z - g.cz).toDouble()).toFloat()
                    assertTrue(
                        "Rampart archer at (${a.x},${a.z}) must stay clear of gatehouse ${g.nameKo} (d=$dGate)",
                        dGate >= WorldFortressWallBuilder.GATEHOUSE_CLEARANCE - 0.8f
                    )
                }

                // Confirm facing agrees with nearest dry wall node's outward normal
                val nearest = plan.allNodes.minByOrNull { node ->
                    kotlin.math.hypot((node.x - a.x).toDouble(), (node.z - a.z).toDouble())
                }
                assertNotNull(nearest)
                val nodeDot = a.outX * nearest!!.outX + a.outZ * nearest.outZ
                assertTrue("Archer must face outward away from citadel interior (nodeDot=$nodeDot)", nodeDot > 0.65f)
            }

            // 2. Verify regular, balanced spacing within every multi-archer curtain wall stretch
            val byStretch = archers.groupBy { it.stretchId }
            var multiArcherStretches = 0
            for ((stretchId, list) in byStretch) {
                if (list.size < 2) continue
                multiArcherStretches++
                var minGap = Float.POSITIVE_INFINITY
                var maxGap = 0f
                for (i in 0 until list.size - 1) {
                    val p0 = list[i]
                    val p1 = list[i + 1]
                    val gap = kotlin.math.hypot((p1.x - p0.x).toDouble(), (p1.z - p0.z).toDouble()).toFloat()
                    assertTrue(
                        "Stretch $stretchId gap[$i]=$gap must stay in balanced interval [10.0, 21.0]",
                        gap in 10.0f..21.0f
                    )
                    if (gap < minGap) minGap = gap
                    if (gap > maxGap) maxGap = gap
                }
                assertTrue(
                    "Stretch $stretchId spacing must be uniform (min=$minGap, max=$maxGap)",
                    (maxGap - minGap) < 1.6f
                )
            }
            assertTrue("Expected multiple multi-archer curtain stretches along the fortress wall", multiArcherStretches >= 10)
        } finally {
            WorldGeography.setMapMode(prevMode)
        }
    }

    @Test
    fun aureliaShadowAndWaterVertexBuffersHaveValidStrideAndNoSpikes() {
        val prevMode = WorldGeography.currentMapMode
        try {
            for (mode in listOf(WorldMapMode.NINE_CONTINENTS, WorldMapMode.CENTRAL_SEA)) {
                WorldGeography.setMapMode(mode)
                val batch = WorldExpansionRenderer.buildAureliaZonesBatch()
                assertTrue("$mode: Expected shadow chunks in Aurelia batch", batch.shadowChunks.isNotEmpty())
                assertTrue("$mode: Expected inland water chunks in Aurelia batch", batch.waterChunks.isNotEmpty())

                // 1. Validate EVERY shadow quad: 5 floats/vert (x, y, z, u, v), 30 floats/quad, u,v in [-1, 1], bounded span & sane Y
                for ((ci, chunk) in batch.shadowChunks.withIndex()) {
                    val d = chunk.verts
                    assertEquals("$mode: Shadow chunk[$ci] size must be multiple of 30 floats (5/vert * 6)", 0, d.size % 30)
                    var off = 0
                    while (off + 30 <= d.size) {
                        var minX = Float.POSITIVE_INFINITY; var maxX = Float.NEGATIVE_INFINITY
                        var minY = Float.POSITIVE_INFINITY; var maxY = Float.NEGATIVE_INFINITY
                        var minZ = Float.POSITIVE_INFINITY; var maxZ = Float.NEGATIVE_INFINITY
                        for (vi in 0 until 6) {
                            val b = off + vi * 5
                            val x = d[b]; val y = d[b + 1]; val z = d[b + 2]; val u = d[b + 3]; val v = d[b + 4]
                            assertTrue("$mode: Shadow vert must be finite", x.isFinite() && y.isFinite() && z.isFinite() && u.isFinite() && v.isFinite())
                            assertTrue("$mode: Shadow UV out of [-1.05, 1.05]: ($u, $v) at ($x,$y,$z)", kotlin.math.abs(u) <= 1.05f && kotlin.math.abs(v) <= 1.05f)
                            assertTrue("$mode: Shadow Y out of range: y=$y at ($x,$z)", y in -50f..450f)
                            if (x < minX) minX = x; if (x > maxX) maxX = x
                            if (y < minY) minY = y; if (y > maxY) maxY = y
                            if (z < minZ) minZ = z; if (z > maxZ) maxZ = z
                        }
                        val spanX = maxX - minX
                        val spanZ = maxZ - minZ
                        assertTrue("$mode: Shadow quad has extreme vertical spike: dy=${maxY - minY} at ($minX,$minZ)", (maxY - minY) < 24f)
                        assertTrue("$mode: Corrupt oversized shadow quad detected: span=($spanX, $spanZ) at ($minX,$minZ)", spanX < 120f && spanZ < 120f)
                        off += 30
                    }
                }

                // 2. Validate EVERY inland water triangle: 5 floats/vert (x, y, z, -depthNorm, flow), 15 floats/tri, sane Y & no sky spikes
                for ((ci, chunk) in batch.waterChunks.withIndex()) {
                    val d = chunk.verts
                    assertEquals("$mode: Water chunk[$ci] size must be multiple of 15 floats (5/vert * 3)", 0, d.size % 15)
                    var off = 0
                    while (off + 15 <= d.size) {
                        var minX = Float.POSITIVE_INFINITY; var maxX = Float.NEGATIVE_INFINITY
                        var minY = Float.POSITIVE_INFINITY; var maxY = Float.NEGATIVE_INFINITY
                        var minZ = Float.POSITIVE_INFINITY; var maxZ = Float.NEGATIVE_INFINITY
                        for (vi in 0 until 3) {
                            val b = off + vi * 5
                            val x = d[b]; val y = d[b + 1]; val z = d[b + 2]; val u = d[b + 3]; val v = d[b + 4]
                            assertTrue("$mode: Water vert must be finite", x.isFinite() && y.isFinite() && z.isFinite() && u.isFinite() && v.isFinite())
                            assertTrue("$mode: Water Y out of range: y=$y at ($x,$z)", y in -50f..450f)
                            assertTrue("$mode: Inland water u must be <= 0.05 (negative depthNorm), was $u at ($x,$y,$z)", u <= 0.05f && u >= -1.2f)
                            assertTrue("$mode: Inland water flow v must be in [-0.05, 1.05], was $v at ($x,$y,$z)", v in -0.05f..1.05f)
                            if (x < minX) minX = x; if (x > maxX) maxX = x
                            if (y < minY) minY = y; if (y > maxY) maxY = y
                            if (z < minZ) minZ = z; if (z > maxZ) maxZ = z
                        }
                        val isAureliaCore = kotlin.math.abs(minX) < 350f && kotlin.math.abs(minZ) < 350f
                        val maxDy = if (isAureliaCore) 10f else 120f
                        assertTrue("$mode: Water triangle has extreme vertical spike: dy=${maxY - minY} at ($minX,$minZ)", (maxY - minY) < maxDy)
                        if (isAureliaCore) {
                            assertTrue(
                                "$mode: Corrupt oversized water triangle inside Aurelia core: span=(${maxX - minX}, ${maxZ - minZ}) at ($minX,$minZ)",
                                (maxX - minX) < 160f && (maxZ - minZ) < 160f
                            )
                        }
                        off += 15
                    }
                }
            }
        } finally {
            WorldGeography.setMapMode(prevMode)
        }
    }

    @Test
    fun centralSeaGeometryIntegrityTest() {
        val prevMode = WorldGeography.currentMapMode
        val issues = ArrayList<String>()
        try {
            WorldGeography.setMapMode(WorldMapMode.CENTRAL_SEA)
            val core = WorldExpansionRenderer.buildCoreGeometryOnly()
            try {
                // 1. Center (0, 0) must be deep Central Sea (never a fake village island plateau!)
                val centerSample = WorldGeography.sampleTerrain(0f, 0f)
                val centerRendered = WorldGeography.renderedTerrainY(0f, 0f)
                if (centerSample.height > -100f || centerRendered > -100f) {
                    issues.add("Center (0,0) should be deep sea, got sampleH=${centerSample.height} renderedY=$centerRendered")
                }

                // 2. Terrain tiers: zero NaN, zero OOB indices, zero un-sampled verts, zero extreme cliff spikes
                for ((ti, tier) in core.indexedChunks.withIndex()) {
                    val vCount = tier.verts.size / 13
                    if (vCount > 65535) issues.add("Terrain tier[$ti] vCount=$vCount > 65535")
                    var bigDy = 0
                    var zeroNorm = 0
                    for (tile in tier.tiles) {
                        var k = 0
                        while (k + 2 < tile.indices.size) {
                            val i0 = tile.indices[k].toInt() and 0xFFFF
                            val i1 = tile.indices[k + 1].toInt() and 0xFFFF
                            val i2 = tile.indices[k + 2].toInt() and 0xFFFF
                            if (i0 >= vCount || i1 >= vCount || i2 >= vCount) {
                                issues.add("Terrain tier[$ti] OOB idx ($i0,$i1,$i2) >= $vCount")
                                break
                            }
                            val o0 = i0 * 13; val o1 = i1 * 13; val o2 = i2 * 13
                            val y0 = tier.verts[o0 + 1]; val y1 = tier.verts[o1 + 1]; val y2 = tier.verts[o2 + 1]
                            val ny0 = tier.verts[o0 + 4]; val ny1 = tier.verts[o1 + 4]; val ny2 = tier.verts[o2 + 4]
                            if (!y0.isFinite() || !y1.isFinite() || !y2.isFinite()) {
                                issues.add("Terrain tier[$ti] NaN y")
                                break
                            }
                            if (ny0 == 0f || ny1 == 0f || ny2 == 0f) zeroNorm++
                            val x0 = tier.verts[o0]; val z0 = tier.verts[o0 + 2]
                            val x1 = tier.verts[o1]; val z1 = tier.verts[o1 + 2]
                            val x2 = tier.verts[o2]; val z2 = tier.verts[o2 + 2]
                            val dy = maxOf(y0, y1, y2) - minOf(y0, y1, y2)
                            val horizSpan = maxOf(
                                kotlin.math.hypot((x1 - x0).toDouble(), (z1 - z0).toDouble()).toFloat(),
                                kotlin.math.hypot((x2 - x1).toDouble(), (z2 - z1).toDouble()).toFloat(),
                                kotlin.math.hypot((x0 - x2).toDouble(), (z0 - z2).toDouble()).toFloat()
                            )
                            val slopeRatio = dy / kotlin.math.max(1f, horizSpan)
                            if (dy > 165f || (dy > 40f && slopeRatio > 2.2f)) {
                                bigDy++
                                if (bigDy <= 2) {
                                    issues.add("Terrain tier[$ti] cliffSpike dy=${dy.toInt()} span=${horizSpan.toInt()} at (${x0.toInt()},${y0.toInt()},${z0.toInt()})")
                                }
                            }
                            k += 3
                        }
                    }
                    if (zeroNorm > 0) issues.add("Terrain tier[$ti] zeroNorm=$zeroNorm")
                }

                // 3. Ocean chunks: aligned to 15 floats/tri, bounded quad span
                for ((ci, oc) in core.oceanChunks.withIndex()) {
                    if (oc.verts.size % 15 != 0) issues.add("Ocean chunk[$ci] size=${oc.verts.size} % 15 != 0")
                    var off = 0
                    while (off + 15 <= oc.verts.size) {
                        val x0 = oc.verts[off]; val z0 = oc.verts[off + 2]
                        val x1 = oc.verts[off + 5]; val z1 = oc.verts[off + 7]
                        val x2 = oc.verts[off + 10]; val z2 = oc.verts[off + 12]
                        val span = maxOf(
                            kotlin.math.abs(x1 - x0), kotlin.math.abs(x2 - x0), kotlin.math.abs(x2 - x1),
                            kotlin.math.abs(z1 - z0), kotlin.math.abs(z2 - z0), kotlin.math.abs(z2 - z1)
                        )
                        if (span > 1400f) {
                            issues.add("Ocean chunk[$ci] huge tri span=$span")
                            break
                        }
                        off += 15
                    }
                }
            } finally {
                if (!core.bathyBitmap.isRecycled) core.bathyBitmap.recycle()
            }

            // 4. Outer river helpers must work beyond legacy 36000x28000 bounds in CENTRAL_SEA
            val eastRiver = WorldGeography.expandedRivers.first { it.id == "river_cs_east" }
            val outerX = eastRiver.pointXAt(0.15f)
            val outerZ = eastRiver.pointZAt(0.15f)
            assertTrue("Expected east river sample beyond 36000, got $outerX", outerX > 38000f)
            assertTrue("isNearAnyExpandedRiver must detect outer CENTRAL_SEA rivers", WorldGeography.isNearAnyExpandedRiver(outerX, outerZ))
            assertNotNull("expandedWaterSurfaceYOrNull must resolve outer CENTRAL_SEA rivers", WorldGeography.expandedWaterSurfaceYOrNull(outerX, outerZ))

            fun auditBatch(tag: String, batch: WorldDetailBatch) {
                for ((si, sc) in batch.shadowChunks.withIndex()) {
                    if (sc.verts.size % 15 != 0) issues.add("$tag shadow[$si] size=${sc.verts.size} % 15 != 0")
                    var off = 0
                    while (off + 15 <= sc.verts.size) {
                        val x0 = sc.verts[off]; val y0 = sc.verts[off + 1]; val z0 = sc.verts[off + 2]
                        val x1 = sc.verts[off + 5]; val y1 = sc.verts[off + 6]; val z1 = sc.verts[off + 7]
                        val x2 = sc.verts[off + 10]; val y2 = sc.verts[off + 11]; val z2 = sc.verts[off + 12]
                        if (!x0.isFinite() || !y0.isFinite() || !z0.isFinite() ||
                            !x1.isFinite() || !y1.isFinite() || !z1.isFinite() ||
                            !x2.isFinite() || !y2.isFinite() || !z2.isFinite()
                        ) {
                            issues.add("$tag shadow[$si] NaN vertex")
                            break
                        }
                        val maxE = maxOf(
                            kotlin.math.hypot((x1 - x0).toDouble(), (z1 - z0).toDouble()).toFloat(),
                            kotlin.math.hypot((x2 - x1).toDouble(), (z2 - z1).toDouble()).toFloat(),
                            kotlin.math.hypot((x0 - x2).toDouble(), (z0 - z2).toDouble()).toFloat()
                        )
                        val dy = maxOf(y0, y1, y2) - minOf(y0, y1, y2)
                        if (maxE > 110f || dy > 25f) {
                            issues.add("$tag shadow[$si] oversized tri maxE=${maxE.toInt()} dy=${dy.toInt()}")
                            break
                        }
                        off += 15
                    }
                }

                for ((ci, ch) in batch.settlementChunks.withIndex()) {
                    val vCount = ch.verts.size / 11
                    if (vCount > 65535) issues.add("$tag matChunk[$ci] vCount=$vCount > 65535")
                    val isRoad = ch.customMat == CustomWorldMat.DIRT_ROAD
                    var k = 0
                    while (k + 2 < ch.indices.size) {
                        val i0 = ch.indices[k].toInt() and 0xFFFF
                        val i1 = ch.indices[k + 1].toInt() and 0xFFFF
                        val i2 = ch.indices[k + 2].toInt() and 0xFFFF
                        if (i0 >= vCount || i1 >= vCount || i2 >= vCount) {
                            issues.add("$tag matChunk[$ci] OOB idx ($i0,$i1,$i2) >= $vCount")
                            break
                        }
                        val o0 = i0 * 11; val o1 = i1 * 11; val o2 = i2 * 11
                        val x0 = ch.verts[o0]; val y0 = ch.verts[o0 + 1]; val z0 = ch.verts[o0 + 2]
                        val x1 = ch.verts[o1]; val y1 = ch.verts[o1 + 1]; val z1 = ch.verts[o1 + 2]
                        val x2 = ch.verts[o2]; val y2 = ch.verts[o2 + 1]; val z2 = ch.verts[o2 + 2]
                        if (!x0.isFinite() || !y0.isFinite() || !z0.isFinite() ||
                            !x1.isFinite() || !y1.isFinite() || !z1.isFinite() ||
                            !x2.isFinite() || !y2.isFinite() || !z2.isFinite()
                        ) {
                            issues.add("$tag matChunk[$ci] NaN vertex")
                            break
                        }
                        val maxE = maxOf(
                            kotlin.math.hypot((x1 - x0).toDouble(), (z1 - z0).toDouble()).toFloat(),
                            kotlin.math.hypot((x2 - x1).toDouble(), (z2 - z1).toDouble()).toFloat(),
                            kotlin.math.hypot((x0 - x2).toDouble(), (z0 - z2).toDouble()).toFloat()
                        )
                        if (isRoad && maxE > 155f) {
                            issues.add("$tag road chunk[$ci] coarse tri maxE=${maxE.toInt()}")
                            break
                        }
                        val mx = (x0 + x1 + x2) / 3f
                        val my = (y0 + y1 + y2) / 3f
                        val mz = (z0 + z1 + z2) / 3f
                        val mm = WorldGeography.continentMask(mx, mz)
                        // Coral reefs & underwater meshes in open ocean must stay submerged below ocean waves (-0.85f)
                        if (!isRoad && mm < -0.03f && my > -0.95f) {
                            issues.add("$tag protruding sea mesh chunk[$ci] (${ch.mat}/${ch.customMat}) y=${"%.2f".format(my)} mask=${"%.3f".format(mm)} at (${mx.toInt()},${mz.toInt()})")
                            break
                        }
                        k += 3
                    }
                }

                for ((ci, wc) in batch.waterChunks.withIndex()) {
                    if (wc.verts.size % 15 != 0) issues.add("$tag water[$ci] size=${wc.verts.size} % 15 != 0")
                    var off = 0
                    while (off + 15 <= wc.verts.size) {
                        val x0 = wc.verts[off]; val y0 = wc.verts[off + 1]; val z0 = wc.verts[off + 2]; val u0 = wc.verts[off + 3]
                        val x1 = wc.verts[off + 5]; val y1 = wc.verts[off + 6]; val z1 = wc.verts[off + 7]; val u1 = wc.verts[off + 8]
                        val x2 = wc.verts[off + 10]; val y2 = wc.verts[off + 11]; val z2 = wc.verts[off + 12]; val u2 = wc.verts[off + 13]
                        if (!x0.isFinite() || !y0.isFinite() || !z0.isFinite() || !u0.isFinite() ||
                            !x1.isFinite() || !y1.isFinite() || !z1.isFinite() || !u1.isFinite() ||
                            !x2.isFinite() || !y2.isFinite() || !z2.isFinite() || !u2.isFinite()
                        ) {
                            issues.add("$tag water[$ci] NaN vertex")
                            break
                        }
                        val maxE = maxOf(
                            kotlin.math.hypot((x1 - x0).toDouble(), (z1 - z0).toDouble()).toFloat(),
                            kotlin.math.hypot((x2 - x1).toDouble(), (z2 - z1).toDouble()).toFloat(),
                            kotlin.math.hypot((x0 - x2).toDouble(), (z0 - z2).toDouble()).toFloat()
                        )
                        val dy = maxOf(y0, y1, y2) - minOf(y0, y1, y2)
                        if (maxE > 320f || dy > 12f) {
                            issues.add("$tag water[$ci] spiky tri maxE=${maxE.toInt()} dy=${dy.toInt()} at (${x0.toInt()},${y0.toInt()},${z0.toInt()})")
                            break
                        }
                        val minM = minOf(
                            WorldGeography.continentMask(x0, z0),
                            WorldGeography.continentMask(x1, z1),
                            WorldGeography.continentMask(x2, z2)
                        )
                        if (minM < -0.01f && (u0 < -0.01f || u1 < -0.01f || u2 < -0.01f)) {
                            issues.add("$tag water[$ci] freshwater protrudes over open ocean minM=${"%.3f".format(minM)} at (${x0.toInt()},${z0.toInt()})")
                            break
                        }
                        off += 15
                    }
                }
            }

            auditBatch("Stage1", WorldExpansionRenderer.buildPropsAndSettlementsBatch())
            auditBatch("Stage2", WorldExpansionRenderer.buildAureliaZonesBatch())
            auditBatch("Stage3", WorldExpansionRenderer.buildOuterZonesBatch())

            assertTrue("CENTRAL_SEA geometry integrity issues:\n" + issues.joinToString("\n"), issues.isEmpty())
        } finally {
            WorldGeography.setMapMode(prevMode)
        }
    }

    @Test
    fun mapModeSwitchConcurrencySafetyTest() {
        val prevMode = WorldGeography.currentMapMode
        val errors = java.util.Collections.synchronizedList(ArrayList<Throwable>())
        try {
            val modes = arrayOf(WorldMapMode.CENTRAL_SEA, WorldMapMode.NINE_CONTINENTS)
            val threads = modes.mapIndexed { idx, mode ->
                Thread({
                    try {
                        repeat(2) {
                            WorldGeography.runInMapMode(mode) {
                                val expectedCenterSea = (mode == WorldMapMode.CENTRAL_SEA)
                                val h = WorldGeography.sampleTerrain(0f, 0f).height
                                if (expectedCenterSea && h > -100f) {
                                    error("Mode race detected: expected deep sea at (0,0) in CENTRAL_SEA, got $h")
                                }
                                if (!expectedCenterSea && h < -10f) {
                                    error("Mode race detected: expected village cradle at (0,0) in NINE_CONTINENTS, got $h")
                                }
                                Thread.sleep(15L)
                                if (WorldGeography.currentMapMode != mode) {
                                    error("Active map mode changed while read lock was held: expected=$mode actual=${WorldGeography.currentMapMode}")
                                }
                            }
                        }
                    } catch (t: Throwable) {
                        errors.add(t)
                    }
                }, "ModeRaceWorker-$idx")
            }
            threads.forEach { it.start() }
            threads.forEach { it.join() }
            assertTrue("Concurrent runInMapMode failures: ${errors.joinToString { it.message ?: it.toString() }}", errors.isEmpty())
        } finally {
            WorldGeography.setMapMode(prevMode)
        }
    }
}




