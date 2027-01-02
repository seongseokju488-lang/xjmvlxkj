package com.example.anno3d

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sqrt

class LakeFishGraphicsTest {

    @After
    fun restoreDefaultMode() {
        WorldGeography.setMapMode(WorldMapMode.NINE_CONTINENTS)
    }

    @Test
    fun ultraPrecisionLakeFishMeshesAreSmoothMappedAndValid() {
        val meshes = WorldAquaticLifeBuilder.buildAquaticUnitMeshes()
        val lakeMeshes = listOf(
            "sleekVerts" to meshes.sleekVerts,
            "deepVerts" to meshes.deepVerts,
            "koiVerts" to meshes.koiVerts,
            "sturgeonVerts" to meshes.sturgeonVerts
        )

        for ((name, verts) in lakeMeshes) {
            assertEquals("$name must align to 11-float vertex stride", 0, verts.size % 11)
            val vertCount = verts.size / 11
            assertEquals("$name must align to 3-vertex triangles", 0, vertCount % 3)
            assertTrue(
                "$name must be high-detail sculpted anatomy (>= 2400 vertices, got $vertCount)",
                vertCount >= 2400
            )

            var nonConstantUvVerts = 0
            var minX = Float.POSITIVE_INFINITY
            var maxX = Float.NEGATIVE_INFINITY
            var minY = Float.POSITIVE_INFINITY
            var maxY = Float.NEGATIVE_INFINITY
            var minZ = Float.POSITIVE_INFINITY
            var maxZ = Float.NEGATIVE_INFINITY

            for (i in 0 until vertCount) {
                val base = i * 11
                val px = verts[base]
                val py = verts[base + 1]
                val pz = verts[base + 2]
                val nx = verts[base + 3]
                val ny = verts[base + 4]
                val nz = verts[base + 5]
                val u = verts[base + 6]
                val v = verts[base + 7]
                val r = verts[base + 8]
                val g = verts[base + 9]
                val b = verts[base + 10]

                assertTrue("$name[$i] floats must be finite",
                    px.isFinite() && py.isFinite() && pz.isFinite() &&
                        nx.isFinite() && ny.isFinite() && nz.isFinite() &&
                        u.isFinite() && v.isFinite() &&
                        r.isFinite() && g.isFinite() && b.isFinite()
                )

                val nLen = sqrt(nx * nx + ny * ny + nz * nz)
                assertTrue("$name[$i] normal must be unit length (got $nLen)", nLen in 0.94f..1.06f)
                assertTrue("$name[$i] RGB must be within [0, 1.35]", r in 0f..1.35f && g in 0f..1.35f && b in 0f..1.35f)

                if (abs(u - 0.5f) > 0.01f || abs(v - 0.5f) > 0.01f) {
                    nonConstantUvVerts++
                }
                if (px < minX) minX = px
                if (px > maxX) maxX = px
                if (py < minY) minY = py
                if (py > maxY) maxY = py
                if (pz < minZ) minZ = pz
                if (pz > maxZ) maxZ = pz
            }

            val uvRatio = nonConstantUvVerts.toFloat() / vertCount.toFloat()
            assertTrue(
                "$name must have rich overlapping scale UV mapping (> 60%, got ${(uvRatio * 100f).toInt()}%)",
                uvRatio > 0.60f
            )
            // Nose points along +Z, tail extends toward -Z, symmetric across X
            assertTrue("$name nose must extend to +Z (maxZ=$maxZ)", maxZ > 0.40f)
            assertTrue("$name tail must extend to -Z (minZ=$minZ)", minZ < -0.55f)
            assertTrue("$name fins/body must have bilateral span (minX=$minX, maxX=$maxX)", minX < -0.18f && maxX > 0.18f)
            assertTrue("$name dorsal/ventral fins must have vertical span (minY=$minY, maxY=$maxY)", minY < -0.15f && maxY > 0.20f)
        }
    }

    @Test
    fun freshwaterLakeSchoolsIncludeAllFourLifelikeLakeFishShapesAcrossAllMapModes() {
        assertEquals(FishBodyShape.KOI, FishSpecies.KOI_CARP.shape)
        assertEquals(FishBodyShape.STURGEON, FishSpecies.RIVER_STURGEON.shape)
        assertEquals(FishBodyShape.SLEEK_SWIMMER, FishSpecies.RAINBOW_TROUT.shape)
        assertEquals(FishBodyShape.DEEP_BODIED, FishSpecies.GOLDEN_CRUCIAN.shape)

        for (mode in WorldMapMode.entries) {
            WorldGeography.setMapMode(mode)
            val schools = WorldAquaticLifeBuilder.buildFishSchools()
            val freshwaterSchools = schools.filter { !it.isOcean }
            assertTrue("Mode $mode must populate freshwater lake & river fish schools", freshwaterSchools.size >= 10)

            val lakeShapes = freshwaterSchools.flatMap { it.fish }.map { it.species.shape }.toSet()
            assertTrue("Mode $mode freshwater schools must include SLEEK_SWIMMER", lakeShapes.contains(FishBodyShape.SLEEK_SWIMMER))
            assertTrue("Mode $mode freshwater schools must include DEEP_BODIED", lakeShapes.contains(FishBodyShape.DEEP_BODIED))
            assertTrue("Mode $mode freshwater schools must include KOI", lakeShapes.contains(FishBodyShape.KOI))
            assertTrue("Mode $mode freshwater schools must include STURGEON", lakeShapes.contains(FishBodyShape.STURGEON))
        }
    }
}
