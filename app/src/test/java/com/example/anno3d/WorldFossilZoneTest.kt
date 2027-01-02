package com.example.anno3d

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class WorldFossilZoneTest {

    @Test
    fun buildFossilAndRuins_usesSandMudBackgroundNaturalBouldersAndStreakFreeUvs() {
        val data = WorldFossilRuinsBuilder.buildFossilAndRuins(includeAurelia = true, includeOuter = false)
        assertTrue("Expected fossil & ruins chunks", data.matChunks.isNotEmpty())

        val customMats = data.matChunks.map { it.customMat }.toSet()
        assertTrue("Expected STABLE_SAND background chunks", CustomWorldMat.STABLE_SAND in customMats)
        assertTrue("Expected PIG_MUD_GROUND background chunks", CustomWorldMat.PIG_MUD_GROUND in customMats)
        assertTrue("Expected NATURAL_ROCK sculpted boulder chunks", CustomWorldMat.NATURAL_ROCK in customMats)

        // Ensure no fossil ground pad uses linear MatId.DIRT_ROAD texture
        val hasDirtRoadPad = data.matChunks.any { it.mat == MatId.DIRT_ROAD && it.customMat == CustomWorldMat.NONE }
        assertFalse("Fossil zone should not use linear DIRT_ROAD background pads", hasDirtRoadPad)

        // Verify finite vertices, valid 16-bit indices, and smooth continuous local UVs (no radial center UV jump!)
        var boulderTris = 0
        for (chunk in data.matChunks) {
            val vertCount = chunk.verts.size / 11
            assertTrue("Chunk must fit 16-bit indices", vertCount in 3..32767)
            assertTrue("Chunk must have triangles", chunk.indices.size >= 3 && chunk.indices.size % 3 == 0)
            for (v in chunk.verts) {
                assertTrue("All vertex floats must be finite", v.isFinite())
            }
            for (idx in chunk.indices) {
                val u = idx.toInt() and 0xFFFF
                assertTrue("Index out of bounds", u in 0 until vertCount)
            }
            if (chunk.customMat == CustomWorldMat.STABLE_SAND || chunk.customMat == CustomWorldMat.PIG_MUD_GROUND) {
                // Verify no triangle has a huge UV jump (which previously caused radial straight-line streaks!)
                for (ti in chunk.indices.indices step 3) {
                    val i0 = (chunk.indices[ti].toInt() and 0xFFFF) * 11
                    val i1 = (chunk.indices[ti + 1].toInt() and 0xFFFF) * 11
                    val i2 = (chunk.indices[ti + 2].toInt() and 0xFFFF) * 11
                    val duMax = maxOf(
                        abs(chunk.verts[i0 + 6] - chunk.verts[i1 + 6]),
                        abs(chunk.verts[i1 + 6] - chunk.verts[i2 + 6]),
                        abs(chunk.verts[i2 + 6] - chunk.verts[i0 + 6])
                    )
                    val dvMax = maxOf(
                        abs(chunk.verts[i0 + 7] - chunk.verts[i1 + 7]),
                        abs(chunk.verts[i1 + 7] - chunk.verts[i2 + 7]),
                        abs(chunk.verts[i2 + 7] - chunk.verts[i0 + 7])
                    )
                    assertTrue("Sand/mud triangle UV delta must be smooth (du=$duMax, dv=$dvMax)", duMax < 4.0f && dvMax < 4.0f)
                }
            }
            if (chunk.customMat == CustomWorldMat.NATURAL_ROCK) {
                boulderTris += chunk.indices.size / 3
            }
        }
        assertTrue("Expected rich sculpted boulder geometry across fossil sites (got $boulderTris tris)", boulderTris > 6000)
    }

    @Test
    fun buildRuins_emitsUltraDetailedMultiMaterialArchitecture() {
        val prevMode = WorldGeography.currentMapMode
        try {
            WorldGeography.setMapMode(WorldMapMode.NINE_CONTINENTS)
            val data = WorldFossilRuinsBuilder.buildFossilAndRuins(includeAurelia = true, includeOuter = true)
            val customMats = data.matChunks.map { it.customMat }.toSet()

            // Verify multi-material PBR stone, mosaic, bronze relief, verdigris copper, and gilded accents
            assertTrue("Expected PALACE_LIMESTONE classical temple stonework", CustomWorldMat.PALACE_LIMESTONE in customMats)
            assertTrue("Expected FORTRESS_ASHLAR citadel/aqueduct masonry", CustomWorldMat.FORTRESS_ASHLAR in customMats)
            assertTrue("Expected FORTRESS_PLINTH stepped foundation plinths", CustomWorldMat.FORTRESS_PLINTH in customMats)
            assertTrue("Expected KONTOR_MOSAIC_PLAZA or RALLY_PARADE_MOSAIC sanctuary floor",
                CustomWorldMat.KONTOR_MOSAIC_PLAZA in customMats && CustomWorldMat.RALLY_PARADE_MOSAIC in customMats
            )
            assertTrue("Expected RALLY_BRONZE_RELIEF inscribed plaques & reliefs", CustomWorldMat.RALLY_BRONZE_RELIEF in customMats)
            assertTrue("Expected HARBOR_VERDIGRIS_COPPER patinated statues & urns", CustomWorldMat.HARBOR_VERDIGRIS_COPPER in customMats)
            assertTrue("Expected PALACE_GOLD gilded obelisk pyramidion & sun emblems", CustomWorldMat.PALACE_GOLD in customMats)
            assertTrue("Expected MARKET_COBBLESTONE weathered flagstone plazas", CustomWorldMat.MARKET_COBBLESTONE in customMats)
            assertFalse("Ruins must never use SMELTER_MOLTEN", CustomWorldMat.SMELTER_MOLTEN in customMats)

            val totalTris = data.matChunks.sumOf { it.indices.size / 3 }
            assertTrue("Expected high-precision architectural geometry across fossil & ruins sites (got $totalTris tris)", totalTris > 45_000)
            assertTrue("Expected animated reflecting pool & aqueduct water quads", data.waterVerts.size >= 30 * 4)
        } finally {
            WorldGeography.setMapMode(prevMode)
        }
    }
}
