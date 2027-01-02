package com.example.anno3d

import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AmazonContinentTest {

    @Test
    fun easternContinentKeepsOriginalShapeWhileTransformingIntoAmazonRainforest() {
        val prevMode = WorldGeography.currentMapMode
        try {
            WorldGeography.setMapMode(WorldMapMode.NINE_CONTINENTS)

            // 1. Verify TIER7 sits directly right (+X) of Aurelia (0, 0)
            val cx = (WorldGeography.TIER7_MIN_X + WorldGeography.TIER7_MAX_X) * 0.5f
            val cz = (WorldGeography.TIER7_MIN_Z + WorldGeography.TIER7_MAX_Z) * 0.5f
            assertTrue("Eastern Amazon continent must be right (+X) of Aurelia, cx=$cx", cx > 10000f)
            assertTrue("Eastern Amazon continent Z center must stay near main band, cz=$cz", cz in -4000f..4000f)

            // 2. Verify original multi-island silhouette is strictly preserved (4 main islands dry, central channel water)
            val preservedIslands = listOf(
                "NW Island" to (10150f + WorldGeography.VERDANTIA_DX to 7750f + WorldGeography.VERDANTIA_DZ),
                "SW Island" to (12000f + WorldGeography.VERDANTIA_DX to 14500f + WorldGeography.VERDANTIA_DZ),
                "NE Island" to (18700f + WorldGeography.VERDANTIA_DX to 8100f + WorldGeography.VERDANTIA_DZ),
                "SE Island" to (19300f + WorldGeography.VERDANTIA_DX to 14250f + WorldGeography.VERDANTIA_DZ),
                "Central Islet" to (15350f + WorldGeography.VERDANTIA_DX to 11400f + WorldGeography.VERDANTIA_DZ)
            )
            for ((label, pt) in preservedIslands) {
                val mask = WorldGeography.continentMask(pt.first, pt.second)
                assertTrue("Preserved $label must remain dry land, mask=$mask", mask > 0.20f)
            }
            // Open sea strait separating the preserved islands must remain water (proving map shape was NOT altered!)
            val straitMask = WorldGeography.continentMask(
                16800f + WorldGeography.VERDANTIA_DX,
                10600f + WorldGeography.VERDANTIA_DZ
            )
            assertTrue("Inter-island sea strait must remain water to preserve original shape, mask=$straitMask", straitMask < 0f)

            // 3. Verify Amazon Rainforest labels in SavedMapCatalog & WorldGeography
            val nineMap = SavedMapCatalog.savedMaps.first { it.id == SavedMapCatalog.NINE_CONTINENTS_ID }
            val amazonMarker = nineMap.continents.first { it.id == "verdantia" }
            assertTrue("Expected Amazon continent nameKo, got ${amazonMarker.nameKo}", amazonMarker.nameKo.contains("아마존"))
            val loc = WorldGeography.describeLocation(cx, cz, 4500f)
            assertTrue("Expected Amazon region description, got ${loc.first}", loc.first.contains("아마존"))

            val amazonRiver = WorldGeography.expandedRivers.first { it.id == "river_verdantia_amazon" }
            val rioNegro = WorldGeography.expandedRivers.first { it.id == "river_verdantia_north" }
            val tapajos = WorldGeography.expandedRivers.first { it.id == "river_verdantia_tapajos" }
            val xingu = WorldGeography.expandedRivers.first { it.id == "river_verdantia_xingu" }
            assertTrue("Amazon river name should mention 아마존, got ${amazonRiver.nameKo}", amazonRiver.nameKo.contains("아마존"))
            assertTrue("Tributary name should mention 리오 네그로, got ${rioNegro.nameKo}", rioNegro.nameKo.contains("리오 네그로"))
            assertTrue("Tapajós river name should mention 타파조스, got ${tapajos.nameKo}", tapajos.nameKo.contains("타파조스"))
            assertTrue("Xingu river name should mention 싱구, got ${xingu.nameKo}", xingu.nameKo.contains("싱구"))

            val oxbowLake = WorldGeography.expandedLakes.first { it.id == "lake_verdantia_emerald" }
            val lilyLake = WorldGeography.expandedLakes.first { it.id == "lake_verdantia_lagoon" }
            assertTrue("Expected Amazon oxbow lake name, got ${oxbowLake.nameKo}", oxbowLake.nameKo.contains("아마존"))
            assertTrue("Expected Amazon Victoria lily lake name, got ${lilyLake.nameKo}", lilyLake.nameKo.contains("빅토리아 수련"))

            // 4. Verify rainforest & várzea wetland biomes dominate dry land across TIER7
            var drySamples = 0
            var amazonBiomeSamples = 0
            val grid = 24
            for (ix in 1 until grid) {
                val x = WorldGeography.TIER7_MIN_X + (WorldGeography.TIER7_MAX_X - WorldGeography.TIER7_MIN_X) * (ix.toFloat() / grid)
                for (iz in 1 until grid) {
                    val z = WorldGeography.TIER7_MIN_Z + (WorldGeography.TIER7_MAX_Z - WorldGeography.TIER7_MIN_Z) * (iz.toFloat() / grid)
                    val s = WorldGeography.sampleTerrain(x, z)
                    if (s.waterDepth <= 0f && s.height > 2.5f) {
                        drySamples++
                        if (s.biome == WorldBiome.TROPICAL_RAINFOREST || s.biome == WorldBiome.WETLAND_MARSH || s.biome == WorldBiome.RIVER_LAKE) {
                            amazonBiomeSamples++
                        }
                    }
                }
            }
            assertTrue("Eastern continent must have ample dry land samples ($drySamples)", drySamples >= 80)
            val ratio = amazonBiomeSamples.toFloat() / drySamples.toFloat()
            assertTrue("Amazon rainforest/wetland biomes should dominate TIER7 (> 85%), was ${(ratio * 100f)}%", ratio > 0.85f)

            // 5. Verify Amazonian Palafita Villages & Overgrown Jungle Pyramids replaced European wheat/pasture towns on TIER7
            val settlements = WorldSettlementBuilder.buildSettlements()
            val amazonChunks = settlements.matChunks.filter { ch ->
                ch.cx in WorldGeography.TIER7_MIN_X..WorldGeography.TIER7_MAX_X &&
                    ch.cz in WorldGeography.TIER7_MIN_Z..WorldGeography.TIER7_MAX_Z
            }
            assertTrue("Expected Amazonian settlement/pyramid chunks on TIER7", amazonChunks.isNotEmpty())
            assertTrue(
                "Expected overgrown AMAZON_CANOPY vines on TIER7 villages & jungle pyramids",
                amazonChunks.any { it.customMat == CustomWorldMat.AMAZON_CANOPY }
            )
            assertTrue(
                "TIER7 should have ZERO European wheat fields (MatId.WHEAT_BLADES)",
                amazonChunks.none { it.mat == MatId.WHEAT_BLADES }
            )
            assertTrue(
                "TIER7 should have ZERO European sheep pastures (MatId.PASTURE_GROUND)",
                amazonChunks.none { it.mat == MatId.PASTURE_GROUND }
            )
        } finally {
            WorldGeography.setMapMode(prevMode)
        }
    }

    @Test
    fun allSixUltraPrecisionAmazonFloraSpeciesEmitCleanPbrGeometry() {
        val builder = WorldForestBuilder()
        val bx = (WorldGeography.TIER7_MIN_X + WorldGeography.TIER7_MAX_X) * 0.5f
        val bz = (WorldGeography.TIER7_MIN_Z + WorldGeography.TIER7_MAX_Z) * 0.5f

        builder.addAmazonKapokGiant(bx, 10f, bz, 6.5f, 0.3f, 101)
        builder.addAmazonCanopyTree(bx + 30f, 10f, bz, 5.5f, 1.1f, 202)
        builder.addAmazonStiltMangrove(bx + 60f, 2f, bz, 5.0f, 2.0f, 303)
        builder.addAmazonAcaiPalm(bx + 90f, 8f, bz, 5.2f, 2.7f, 404)
        builder.addAmazonGiantFern(bx + 120f, 8f, bz, 4.4f, 3.4f, 505)
        builder.addVictoriaLilyPad(bx + 150f, 0.5f, bz, 8.5f, 0.8f, 606, withFlower = true)
        builder.addVictoriaLilyPad(bx + 170f, 0.5f, bz, 6.0f, 2.1f, 607, withFlower = false)
        builder.addAmazonCanopyGrove(bx + 210f, 10f, bz, 11.0f, 0.9f, 708)
        builder.addAmazonMacawFlock(bx + 210f, 62f, bz, 4.8f, 1.4f, 809)
        builder.addAmazonCaiman(bx + 250f, 1.2f, bz, 5.2f, 0.5f, 910)
        builder.addAmazonPinkDolphin(bx + 275f, 0.5f, bz, 4.6f, 2.2f, 1011)

        val chunks = builder.build()
        assertTrue("Amazon flora must emit material chunks", chunks.isNotEmpty())

        val customMats = chunks.map { it.customMat }.toSet()
        assertTrue("Expected CustomWorldMat.AMAZON_MOSSY_BARK chunk", CustomWorldMat.AMAZON_MOSSY_BARK in customMats)
        assertTrue("Expected CustomWorldMat.AMAZON_CANOPY chunk", CustomWorldMat.AMAZON_CANOPY in customMats)
        assertTrue("Expected alpha-cutout MatId.TREE_LEAVES chunk", chunks.any { it.mat == MatId.TREE_LEAVES && it.customMat == CustomWorldMat.NONE })

        var totalTris = 0
        for (chunk in chunks) {
            assertEquals("Vertices must align to 11-float stride", 0, chunk.verts.size % 11)
            val vCount = chunk.verts.size / 11
            assertTrue("Vertex count must fit 16-bit signed index range", vCount in 1..32767)
            assertEquals("Indices must form complete triangles", 0, chunk.indices.size % 3)
            totalTris += chunk.indices.size / 3

            for (v in chunk.verts) {
                assertTrue("Vertex attribute must be finite", v.isFinite())
            }
            var o = 0
            while (o < chunk.verts.size) {
                val nx = chunk.verts[o + 3]
                val ny = chunk.verts[o + 4]
                val nz = chunk.verts[o + 5]
                val nLen = sqrt(nx * nx + ny * ny + nz * nz)
                assertTrue("Normal length must be valid (~1.0), got $nLen", nLen in 0.85f..1.15f)
                o += 11
            }
            for (idx in chunk.indices) {
                val u = idx.toInt() and 0xFFFF
                assertTrue("Index $u out of range [0, $vCount)", u in 0 until vCount)
            }
        }
        assertTrue("Ultra-precision Amazon flora & wildlife set should emit rich geometry (> 900 tris), got $totalTris", totalTris > 900)
    }
}
