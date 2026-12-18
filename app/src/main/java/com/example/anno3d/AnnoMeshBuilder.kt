package com.example.anno3d

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Interleaved vertex buffer (pos3 + norm3 + col3 + uv2 = 11 floats / 44 bytes per vertex)
 * optimized for batched static medieval structures, foliage, ships, and props.
 */
data class MeshData(
    val buffer: FloatBuffer,
    val vertexCount: Int
) {
    companion object {
        const val FLOATS_PER_VERTEX = 11
        const val STRIDE_BYTES = FLOATS_PER_VERTEX * 4
    }
}

/**
 * Indexed mesh chunk with world-space AABB for zero-crack multi-continent terrain & ocean culling.
 */
data class IndexedChunkMesh(
    val vertices: FloatBuffer,
    val indices: ShortBuffer,
    val indexCount: Int,
    val minX: Float,
    val maxX: Float,
    val minZ: Float,
    val maxZ: Float,
    val centerX: Float = (minX + maxX) * 0.5f,
    val centerZ: Float = (minZ + maxZ) * 0.5f,
    val radius: Float = kotlin.math.hypot((maxX - minX) * 0.5f, (maxZ - minZ) * 0.5f)
)

/**
 * Per-continent static 3D geometry bundle with AABB bounds for smooth distance culling.
 */
data class RegionMeshBundle(
    val name: String,
    val centerX: Float,
    val centerZ: Float,
    val radius: Float,
    val staticMesh: MeshData,
    val softShadowsMesh: MeshData
)

class AnnoMeshBuilder(initialVertices: Int = 8192) {
    private var data = FloatArray(initialVertices * MeshData.FLOATS_PER_VERTEX)
    private var count = 0

    private fun ensureCapacity(extraVerts: Int) {
        val needed = (count + extraVerts) * MeshData.FLOATS_PER_VERTEX
        if (needed > data.size) {
            var newSize = data.size * 2
            while (newSize < needed) newSize *= 2
            data = data.copyOf(newSize)
        }
    }

    fun addVertex(
        x: Float, y: Float, z: Float,
        nx: Float, ny: Float, nz: Float,
        r: Float, g: Float, b: Float,
        u: Float, v: Float
    ) {
        ensureCapacity(1)
        val o = count * MeshData.FLOATS_PER_VERTEX
        data[o] = x; data[o + 1] = y; data[o + 2] = z
        data[o + 3] = nx; data[o + 4] = ny; data[o + 5] = nz
        data[o + 6] = r; data[o + 7] = g; data[o + 8] = b
        data[o + 9] = u; data[o + 10] = v
        count++
    }

    fun addTri(
        x0: Float, y0: Float, z0: Float, u0: Float, v0: Float,
        x1: Float, y1: Float, z1: Float, u1: Float, v1: Float,
        x2: Float, y2: Float, z2: Float, u2: Float, v2: Float,
        r: Float, g: Float, b: Float
    ) {
        val ux = x1 - x0; val uy = y1 - y0; val uz = z1 - z0
        val vx = x2 - x0; val vy = y2 - y0; val vz = z2 - z0
        var nx = uy * vz - uz * vy
        var ny = uz * vx - ux * vz
        var nz = ux * vy - uy * vx
        val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)
        nx /= len; ny /= len; nz /= len
        addVertex(x0, y0, z0, nx, ny, nz, r, g, b, u0, v0)
        addVertex(x1, y1, z1, nx, ny, nz, r, g, b, u1, v1)
        addVertex(x2, y2, z2, nx, ny, nz, r, g, b, u2, v2)
    }

    fun addQuad(
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        r: Float, g: Float, b: Float,
        tile: AnnoTextures.Tile
    ) {
        addTri(x0, y0, z0, tile.uMin, tile.vMax, x1, y1, z1, tile.uMax, tile.vMax, x2, y2, z2, tile.uMax, tile.vMin, r, g, b)
        addTri(x0, y0, z0, tile.uMin, tile.vMax, x2, y2, z2, tile.uMax, tile.vMin, x3, y3, z3, tile.uMin, tile.vMin, r, g, b)
    }

    fun addBox(
        cx: Float, yBase: Float, cz: Float,
        w: Float, h: Float, d: Float,
        r: Float, g: Float, b: Float,
        tile: AnnoTextures.Tile
    ) {
        val hw = w * 0.5f; val hd = d * 0.5f
        val x0 = cx - hw; val x1 = cx + hw
        val y0 = yBase; val y1 = yBase + h
        val z0 = cz - hd; val z1 = cz + hd
        addQuad(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, r, g, b, tile)
        addQuad(x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, r * 0.92f, g * 0.92f, b * 0.92f, tile)
        addQuad(x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, r * 1.04f, g * 1.03f, b * 1.02f, tile)
        addQuad(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, r * 0.88f, g * 0.88f, b * 0.90f, tile)
        addQuad(x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, r * 1.06f, g * 1.05f, b * 1.04f, tile)
    }

    /** Pitched gable roof with ridge running along the X axis. */
    fun addGableRoofX(
        cx: Float, yBase: Float, cz: Float,
        w: Float, h: Float, d: Float,
        r: Float, g: Float, b: Float,
        roofTile: AnnoTextures.Tile,
        gableTile: AnnoTextures.Tile = AnnoTextures.Tile.FARMER_WALL
    ) {
        val hw = w * 0.5f; val hd = d * 0.5f
        val x0 = cx - hw; val x1 = cx + hw
        val z0 = cz - hd; val z1 = cz + hd
        val yTop = yBase + h
        addQuad(x0, yBase, z1, x1, yBase, z1, x1, yTop, cz, x0, yTop, cz, r, g, b, roofTile)
        addQuad(x1, yBase, z0, x0, yBase, z0, x0, yTop, cz, x1, yTop, cz, r * 0.94f, g * 0.94f, b * 0.95f, roofTile)
        addTri(x1, yBase, z1, gableTile.uMin, gableTile.vMax, x1, yBase, z0, gableTile.uMax, gableTile.vMax, x1, yTop, cz, (gableTile.uMin + gableTile.uMax) * 0.5f, gableTile.vMin, 0.90f, 0.88f, 0.84f)
        addTri(x0, yBase, z0, gableTile.uMin, gableTile.vMax, x0, yBase, z1, gableTile.uMax, gableTile.vMax, x0, yTop, cz, (gableTile.uMin + gableTile.uMax) * 0.5f, gableTile.vMin, 0.84f, 0.82f, 0.78f)
    }

    /** Pitched gable roof rotated 90 degrees with ridge running along the Z axis. */
    fun addGableRoofZ(
        cx: Float, yBase: Float, cz: Float,
        w: Float, h: Float, d: Float,
        r: Float, g: Float, b: Float,
        roofTile: AnnoTextures.Tile,
        gableTile: AnnoTextures.Tile = AnnoTextures.Tile.FARMER_WALL
    ) {
        val hw = w * 0.5f; val hd = d * 0.5f
        val x0 = cx - hw; val x1 = cx + hw
        val z0 = cz - hd; val z1 = cz + hd
        val yTop = yBase + h
        addQuad(x1, yBase, z1, x1, yBase, z0, cx, yTop, z0, cx, yTop, z1, r * 1.04f, g * 1.03f, b * 1.02f, roofTile)
        addQuad(x0, yBase, z0, x0, yBase, z1, cx, yTop, z1, cx, yTop, z0, r * 0.90f, g * 0.90f, b * 0.92f, roofTile)
        addTri(x0, yBase, z1, gableTile.uMin, gableTile.vMax, x1, yBase, z1, gableTile.uMax, gableTile.vMax, cx, yTop, z1, (gableTile.uMin + gableTile.uMax) * 0.5f, gableTile.vMin, 0.90f, 0.88f, 0.84f)
        addTri(x1, yBase, z0, gableTile.uMin, gableTile.vMax, x0, yBase, z0, gableTile.uMax, gableTile.vMax, cx, yTop, z0, (gableTile.uMin + gableTile.uMax) * 0.5f, gableTile.vMin, 0.84f, 0.82f, 0.78f)
    }

    /** 4-slope European hipped roof. */
    fun addHipRoof(
        cx: Float, yBase: Float, cz: Float,
        w: Float, h: Float, d: Float,
        r: Float, g: Float, b: Float,
        roofTile: AnnoTextures.Tile
    ) {
        val hw = w * 0.5f; val hd = d * 0.5f
        val x0 = cx - hw; val x1 = cx + hw
        val z0 = cz - hd; val z1 = cz + hd
        val yTop = yBase + h
        val ridgeHalf = (hw - hd * 0.45f).coerceAtLeast(hw * 0.20f)
        val rx0 = cx - ridgeHalf; val rx1 = cx + ridgeHalf
        addQuad(x0, yBase, z1, x1, yBase, z1, rx1, yTop, cz, rx0, yTop, cz, r, g, b, roofTile)
        addQuad(x1, yBase, z0, x0, yBase, z0, rx0, yTop, cz, rx1, yTop, cz, r * 0.93f, g * 0.93f, b * 0.95f, roofTile)
        addTri(x1, yBase, z1, roofTile.uMin, roofTile.vMax, x1, yBase, z0, roofTile.uMax, roofTile.vMax, rx1, yTop, cz, (roofTile.uMin + roofTile.uMax) * 0.5f, roofTile.vMin, r * 1.04f, g * 1.03f, b * 1.02f)
        addTri(x0, yBase, z0, roofTile.uMin, roofTile.vMax, x0, yBase, z1, roofTile.uMax, roofTile.vMax, rx0, yTop, cz, (roofTile.uMin + roofTile.uMax) * 0.5f, roofTile.vMin, r * 0.88f, g * 0.88f, b * 0.91f)
    }

    fun addCylinder(
        cx: Float, yBase: Float, cz: Float,
        rBot: Float, rTop: Float, h: Float,
        segs: Int,
        r: Float, g: Float, b: Float,
        tile: AnnoTextures.Tile
    ) {
        val y1 = yBase + h
        for (i in 0 until segs) {
            val a0 = (i.toFloat() / segs) * (2f * PI.toFloat())
            val a1 = ((i + 1).toFloat() / segs) * (2f * PI.toFloat())
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            addQuad(
                cx + c0 * rBot, yBase, cz + s0 * rBot,
                cx + c1 * rBot, yBase, cz + s1 * rBot,
                cx + c1 * rTop, y1, cz + s1 * rTop,
                cx + c0 * rTop, y1, cz + s0 * rTop,
                r, g, b, tile
            )
            if (rTop > 0.01f) {
                addTri(
                    cx, y1, cz, (tile.uMin + tile.uMax) * 0.5f, (tile.vMin + tile.vMax) * 0.5f,
                    cx + c1 * rTop, y1, cz + s1 * rTop, tile.uMax, tile.vMin,
                    cx + c0 * rTop, y1, cz + s0 * rTop, tile.uMin, tile.vMin,
                    r * 1.04f, g * 1.04f, b * 1.04f
                )
            }
        }
    }

    fun addCone(
        cx: Float, yBase: Float, cz: Float,
        radius: Float, h: Float, segs: Int,
        r: Float, g: Float, b: Float,
        tile: AnnoTextures.Tile
    ) {
        val yTop = yBase + h
        for (i in 0 until segs) {
            val a0 = (i.toFloat() / segs) * (2f * PI.toFloat())
            val a1 = ((i + 1).toFloat() / segs) * (2f * PI.toFloat())
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            addTri(
                cx + c0 * radius, yBase, cz + s0 * radius, tile.uMin, tile.vMax,
                cx + c1 * radius, yBase, cz + s1 * radius, tile.uMax, tile.vMax,
                cx, yTop, cz, (tile.uMin + tile.uMax) * 0.5f, tile.vMin,
                r, g, b
            )
        }
    }

    fun addDome(
        cx: Float, yBase: Float, cz: Float,
        radius: Float, height: Float,
        rings: Int, segs: Int,
        r: Float, g: Float, b: Float,
        tile: AnnoTextures.Tile
    ) {
        for (ring in 0 until rings) {
            val p0 = (ring.toFloat() / rings) * (PI.toFloat() * 0.5f)
            val p1 = ((ring + 1).toFloat() / rings) * (PI.toFloat() * 0.5f)
            val r0 = cos(p0) * radius; val y0 = yBase + sin(p0) * height
            val r1 = cos(p1) * radius; val y1 = yBase + sin(p1) * height
            val shade = 0.84f + (ring.toFloat() / rings) * 0.24f
            for (s in 0 until segs) {
                val a0 = (s.toFloat() / segs) * (2f * PI.toFloat())
                val a1 = ((s + 1).toFloat() / segs) * (2f * PI.toFloat())
                val c0 = cos(a0); val s0 = sin(a0)
                val c1 = cos(a1); val s1 = sin(a1)
                addQuad(
                    cx + c0 * r0, y0, cz + s0 * r0,
                    cx + c1 * r0, y0, cz + s1 * r0,
                    cx + c1 * r1, y1, cz + s1 * r1,
                    cx + c0 * r1, y1, cz + s0 * r1,
                    r * shade, g * shade, b * shade, tile
                )
            }
        }
    }

    fun addSoftShadowDisc(cx: Float, y: Float, cz: Float, radius: Float) {
        val x0 = cx - radius; val x1 = cx + radius
        val z0 = cz - radius; val z1 = cz + radius
        val sy = y + 0.05f
        addVertex(x0, sy, z1, 0f, 1f, 0f, 0.05f, 0.06f, 0.05f, 0f, 1f)
        addVertex(x1, sy, z1, 0f, 1f, 0f, 0.05f, 0.06f, 0.05f, 1f, 1f)
        addVertex(x1, sy, z0, 0f, 1f, 0f, 0.05f, 0.06f, 0.05f, 1f, 0f)
        addVertex(x0, sy, z1, 0f, 1f, 0f, 0.05f, 0.06f, 0.05f, 0f, 1f)
        addVertex(x1, sy, z0, 0f, 1f, 0f, 0.05f, 0.06f, 0.05f, 1f, 0f)
        addVertex(x0, sy, z0, 0f, 1f, 0f, 0.05f, 0.06f, 0.05f, 0f, 0f)
    }

    fun build(): MeshData {
        val totalFloats = count * MeshData.FLOATS_PER_VERTEX
        val bb = ByteBuffer.allocateDirect(totalFloats * 4).order(ByteOrder.nativeOrder())
        val fb = bb.asFloatBuffer()
        fb.put(data, 0, totalFloats)
        fb.position(0)
        return MeshData(fb, count)
    }

    companion object {
        fun buildIndexedChunk(
            verts: FloatArray,
            indices: ShortArray,
            minX: Float, maxX: Float,
            minZ: Float, maxZ: Float
        ): IndexedChunkMesh {
            val vb = ByteBuffer.allocateDirect(verts.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
            vb.put(verts)
            vb.position(0)
            val ib = ByteBuffer.allocateDirect(indices.size * 2).order(ByteOrder.nativeOrder()).asShortBuffer()
            ib.put(indices)
            ib.position(0)
            return IndexedChunkMesh(vb, ib, indices.size, minX, maxX, minZ, maxZ)
        }
    }
}
