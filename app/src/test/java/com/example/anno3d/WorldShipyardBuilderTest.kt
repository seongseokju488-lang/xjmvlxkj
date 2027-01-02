package com.example.anno3d

import org.junit.Assert.assertTrue
import org.junit.Test

class WorldShipyardBuilderTest {

    @Test
    fun buildShipyard_emitsUltraPrecisionCustomPbrChunksAndValidGeometry() {
        val data = WorldShipyardBuilder.buildShipyard()
        assertTrue("Shipyard should produce material chunks", data.matChunks.isNotEmpty())
        assertTrue("Shipyard should produce ground shadow quads", data.shadowVerts.isNotEmpty())

        val customMats = data.matChunks.map { it.customMat }.toSet()
        assertTrue("Expected SHIPYARD_OAK_HULL chunk", CustomWorldMat.SHIPYARD_OAK_HULL in customMats)
        assertTrue("Expected SHIPYARD_GRANITE_QUAY chunk", CustomWorldMat.SHIPYARD_GRANITE_QUAY in customMats)
        assertTrue("Expected SHIPYARD_SAILCLOTH chunk", CustomWorldMat.SHIPYARD_SAILCLOTH in customMats)
        assertTrue("Expected WINERY_COPPER_STILL chunk for copper-bottomed hulls & cannons", CustomWorldMat.WINERY_COPPER_STILL in customMats)
        assertTrue("Expected PALACE_GOLD chunk for figureheads & stern lanterns", CustomWorldMat.PALACE_GOLD in customMats)
        assertTrue("Expected SMELTER_IRON chunk for anchors, rails & gantry hardware", CustomWorldMat.SMELTER_IRON in customMats)

        var totalTris = 0
        for (chunk in data.matChunks) {
            val vertCount = chunk.verts.size / 11
            assertTrue("Chunk ${chunk.customMat} must fit 16-bit indices", vertCount in 3..32767)
            assertTrue("Chunk ${chunk.customMat} must have triangles", chunk.indices.size >= 3 && chunk.indices.size % 3 == 0)
            for (v in chunk.verts) {
                assertTrue("All vertex floats must be finite", v.isFinite())
            }
            for (idx in chunk.indices) {
                val u = idx.toInt() and 0xFFFF
                assertTrue("Index $u out of range [0, $vertCount)", u in 0 until vertCount)
            }
            totalTris += chunk.indices.size / 3
        }
        assertTrue("Ultra-precision shipyard should have rich triangle detail (got $totalTris)", totalTris > 3500)
    }
}
