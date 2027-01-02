package com.example.anno3d

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class WorldHarborData(
    val matChunks: List<WorldMatChunk>,
    val shadowVerts: FloatArray
)

data class HarborWorkerUnitMesh(
    val bodyVerts: FloatArray,
    val coatVerts: FloatArray,
    val metalVerts: FloatArray
)

enum class HarborWorkerRole {
    HARBOR_MASTER,
    DOCK_LOADER,
    CARGO_PORTER
}

data class HarborWorkerActor(
    val role: HarborWorkerRole,
    val localX: Float,
    val localZ: Float,
    val onPier: Boolean,
    val faceLocalYaw: Float,
    val shirtR: Float,
    val shirtG: Float,
    val shirtB: Float,
    val phaseOffset: Float,
    val loopIndex: Int
)

internal class HarborMeshBuilder(
    val pose: WorldGeography.RiverfrontSitePose
) {
    companion object {
        private const val VERTEX_FLOATS = 11
        private const val TWO_PI = (PI * 2.0).toFloat()
        private const val MAX_VERTS_PER_CHUNK = 24000
        private fun lin(c: Float): Float = c.coerceIn(0f, 1f).pow(2.2f)
    }

    val ls: Float = WorldGeography.OUTER_LANDMARK_SCALE

    private class Bucket(val mat: MatId, val custom: CustomWorldMat) {
        var verts = FloatArray(1024 * VERTEX_FLOATS)
        var vertCount = 0
        var indices = ShortArray(2048)
        var idxCount = 0
        var minX = Float.POSITIVE_INFINITY; var maxX = Float.NEGATIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY; var maxY = Float.NEGATIVE_INFINITY
        var minZ = Float.POSITIVE_INFINITY; var maxZ = Float.NEGATIVE_INFINITY

        fun ensure(addV: Int, addI: Int) {
            val needV = (vertCount + addV) * VERTEX_FLOATS
            if (needV > verts.size) {
                var n = verts.size * 2
                while (n < needV) n *= 2
                verts = verts.copyOf(n)
            }
            val needI = idxCount + addI
            if (needI > indices.size) {
                var n = indices.size * 2
                while (n < needI) n *= 2
                indices = indices.copyOf(n)
            }
        }

        fun pushV(px: Float, py: Float, pz: Float, nx: Float, ny: Float, nz: Float, u: Float, v: Float, lr: Float, lg: Float, lb: Float): Int {
            val id = vertCount++
            val o = id * VERTEX_FLOATS
            verts[o] = px; verts[o + 1] = py; verts[o + 2] = pz
            verts[o + 3] = nx; verts[o + 4] = ny; verts[o + 5] = nz
            verts[o + 6] = u; verts[o + 7] = v
            verts[o + 8] = lr; verts[o + 9] = lg; verts[o + 10] = lb
            if (px < minX) minX = px; if (px > maxX) maxX = px
            if (py < minY) minY = py; if (py > maxY) maxY = py
            if (pz < minZ) minZ = pz; if (pz > maxZ) maxZ = pz
            return id
        }

        fun pushTri(a: Int, b: Int, c: Int) {
            indices[idxCount++] = a.toShort()
            indices[idxCount++] = b.toShort()
            indices[idxCount++] = c.toShort()
        }
    }

    private val buckets = LinkedHashMap<Long, Bucket>()
    private val completed = ArrayList<WorldMatChunk>()
    private var shadowVerts = FloatArray(2048)
    private var shadowSize = 0

    private fun wx(lx: Float, lz: Float): Float = pose.centerX + (lx * pose.toWaterX + lz * pose.alongX) * ls
    private fun wz(lx: Float, lz: Float): Float = pose.centerZ + (lx * pose.toWaterZ + lz * pose.alongZ) * ls

    private fun bucket(mat: MatId, custom: CustomWorldMat = CustomWorldMat.NONE): Bucket {
        val key = (mat.ordinal.toLong() shl 8) or custom.ordinal.toLong()
        val b = buckets.getOrPut(key) { Bucket(mat, custom) }
        if (b.vertCount > MAX_VERTS_PER_CHUNK) flush(b)
        return b
    }

    private fun flush(b: Bucket) {
        if (b.idxCount <= 0) return
        val cx = (b.minX + b.maxX) * 0.5f
        val cy = (b.minY + b.maxY) * 0.5f
        val cz = (b.minZ + b.maxZ) * 0.5f
        val hx = (b.maxX - b.minX) * 0.5f
        val hy = (b.maxY - b.minY) * 0.5f
        val hz = (b.maxZ - b.minZ) * 0.5f
        val rad = sqrt(hx * hx + hy * hy + hz * hz) + 1.5f
        completed.add(WorldMatChunk(b.mat, b.verts.copyOf(b.vertCount * VERTEX_FLOATS), b.indices.copyOf(b.idxCount), cx, cy, cz, rad, b.custom))
        b.vertCount = 0; b.idxCount = 0
        b.minX = Float.POSITIVE_INFINITY; b.maxX = Float.NEGATIVE_INFINITY
        b.minY = Float.POSITIVE_INFINITY; b.maxY = Float.NEGATIVE_INFINITY
        b.minZ = Float.POSITIVE_INFINITY; b.maxZ = Float.NEGATIVE_INFINITY
    }

    fun addQuad(
        mat: MatId,
        ax: Float, ay: Float, az: Float,
        bx: Float, by: Float, bz: Float,
        cx: Float, cy: Float, cz: Float,
        dx: Float, dy: Float, dz: Float,
        u0: Float, v0: Float, u1: Float, v1: Float,
        sr: Float = 1f, sg: Float = 1f, sb: Float = 1f,
        custom: CustomWorldMat = CustomWorldMat.NONE
    ) {
        val wax = wx(ax, az); val waz = wz(ax, az)
        val wbx = wx(bx, bz); val wbz = wz(bx, bz)
        val wcx = wx(cx, cz); val wcz = wz(cx, cz)
        val wdx = wx(dx, dz); val wdz = wz(dx, dz)
        val e1x = wbx - wax; val e1y = by - ay; val e1z = wbz - waz
        val e2x = wcx - wax; val e2y = cy - ay; val e2z = wcz - waz
        var nx = e1y * e2z - e1z * e2y
        var ny = e1z * e2x - e1x * e2z
        var nz = e1x * e2y - e1y * e2x
        val len = max(1e-5f, sqrt(nx * nx + ny * ny + nz * nz))
        nx /= len; ny /= len; nz /= len
        val lr = lin(sr); val lg = lin(sg); val lb = lin(sb)
        val b = bucket(mat, custom)
        b.ensure(4, 6)
        val i0 = b.pushV(wax, ay, waz, nx, ny, nz, u0, v0, lr, lg, lb)
        val i1 = b.pushV(wbx, by, wbz, nx, ny, nz, u1, v0, lr, lg, lb)
        val i2 = b.pushV(wcx, cy, wcz, nx, ny, nz, u1, v1, lr, lg, lb)
        val i3 = b.pushV(wdx, dy, wdz, nx, ny, nz, u0, v1, lr, lg, lb)
        b.pushTri(i0, i1, i2); b.pushTri(i0, i2, i3)
    }

    fun addTri(
        mat: MatId,
        ax: Float, ay: Float, az: Float,
        bx: Float, by: Float, bz: Float,
        cx: Float, cy: Float, cz: Float,
        au: Float, av: Float, bu: Float, bv: Float, cu: Float, cv: Float,
        sr: Float = 1f, sg: Float = 1f, sb: Float = 1f,
        custom: CustomWorldMat = CustomWorldMat.NONE
    ) {
        val wax = wx(ax, az); val waz = wz(ax, az)
        val wbx = wx(bx, bz); val wbz = wz(bx, bz)
        val wcx = wx(cx, cz); val wcz = wz(cx, cz)
        val e1x = wbx - wax; val e1y = by - ay; val e1z = wbz - waz
        val e2x = wcx - wax; val e2y = cy - ay; val e2z = wcz - waz
        var nx = e1y * e2z - e1z * e2y
        var ny = e1z * e2x - e1x * e2z
        var nz = e1x * e2y - e1y * e2x
        val len = max(1e-5f, sqrt(nx * nx + ny * ny + nz * nz))
        nx /= len; ny /= len; nz /= len
        val lr = lin(sr); val lg = lin(sg); val lb = lin(sb)
        val b = bucket(mat, custom)
        b.ensure(3, 3)
        val i0 = b.pushV(wax, ay, waz, nx, ny, nz, au, av, lr, lg, lb)
        val i1 = b.pushV(wbx, by, wbz, nx, ny, nz, bu, bv, lr, lg, lb)
        val i2 = b.pushV(wcx, cy, wcz, nx, ny, nz, cu, cv, lr, lg, lb)
        b.pushTri(i0, i1, i2)
    }

    fun addBox(
        mat: MatId,
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        sr: Float = 1f, sg: Float = 1f, sb: Float = 1f,
        uTile: Float = 0.25f,
        custom: CustomWorldMat = CustomWorldMat.NONE
    ) {
        val dx = abs(x1 - x0) * ls; val dy = abs(y1 - y0); val dz = abs(z1 - z0) * ls
        val ux = max(0.35f, dx * uTile); val uy = max(0.35f, dy * uTile); val uz = max(0.35f, dz * uTile)
        addQuad(mat, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, 0f, 0f, ux, uz, sr, sg, sb, custom)
        addQuad(mat, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 0f, 0f, ux, uy, sr * 0.94f, sg * 0.94f, sb * 0.94f, custom)
        addQuad(mat, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 0f, 0f, ux, uy, sr * 0.88f, sg * 0.88f, sb * 0.88f, custom)
        addQuad(mat, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, 0f, 0f, uz, uy, sr * 0.91f, sg * 0.91f, sb * 0.91f, custom)
        addQuad(mat, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, 0f, 0f, uz, uy, sr * 0.86f, sg * 0.86f, sb * 0.86f, custom)
    }

    fun addRotBox(
        mat: MatId,
        cx: Float, y0: Float, cz: Float,
        halfX: Float, y1: Float, halfZ: Float,
        rotY: Float,
        sr: Float = 1f, sg: Float = 1f, sb: Float = 1f,
        uTile: Float = 0.28f,
        custom: CustomWorldMat = CustomWorldMat.NONE
    ) {
        val c = cos(rotY); val s = sin(rotY)
        fun px(x: Float, z: Float) = cx + x * c + z * s
        fun pz(x: Float, z: Float) = cz - x * s + z * c
        val x00 = px(-halfX, -halfZ); val z00 = pz(-halfX, -halfZ)
        val x10 = px(halfX, -halfZ);  val z10 = pz(halfX, -halfZ)
        val x11 = px(halfX, halfZ);   val z11 = pz(halfX, halfZ)
        val x01 = px(-halfX, halfZ);  val z01 = pz(-halfX, halfZ)
        val ux = max(0.3f, halfX * 2f * ls * uTile)
        val uy = max(0.3f, abs(y1 - y0) * uTile)
        val uz = max(0.3f, halfZ * 2f * ls * uTile)
        addQuad(mat, x00, y1, z00, x01, y1, z01, x11, y1, z11, x10, y1, z10, 0f, 0f, ux, uz, sr, sg, sb, custom)
        addQuad(mat, x01, y0, z01, x11, y0, z11, x11, y1, z11, x01, y1, z01, 0f, 0f, ux, uy, sr * 0.94f, sg * 0.94f, sb * 0.94f, custom)
        addQuad(mat, x10, y0, z10, x00, y0, z00, x00, y1, z00, x10, y1, z10, 0f, 0f, ux, uy, sr * 0.88f, sg * 0.88f, sb * 0.88f, custom)
        addQuad(mat, x11, y0, z11, x10, y0, z10, x10, y1, z10, x11, y1, z11, 0f, 0f, uz, uy, sr * 0.91f, sg * 0.91f, sb * 0.91f, custom)
        addQuad(mat, x00, y0, z00, x01, y0, z01, x01, y1, z01, x00, y1, z00, 0f, 0f, uz, uy, sr * 0.86f, sg * 0.86f, sb * 0.86f, custom)
    }

    fun addCylinder(
        mat: MatId,
        cx: Float, y0: Float, cz: Float,
        rBot: Float, rTop: Float, y1: Float,
        segs: Int = 10,
        sr: Float = 1f, sg: Float = 1f, sb: Float = 1f,
        capTop: Boolean = true,
        custom: CustomWorldMat = CustomWorldMat.NONE
    ) {
        for (i in 0 until segs) {
            val a0 = (i.toFloat() / segs) * TWO_PI
            val a1 = ((i + 1).toFloat() / segs) * TWO_PI
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            val bx0 = cx + c0 * rBot; val bz0 = cz + s0 * rBot
            val bx1 = cx + c1 * rBot; val bz1 = cz + s1 * rBot
            val tx0 = cx + c0 * rTop; val tz0 = cz + s0 * rTop
            val tx1 = cx + c1 * rTop; val tz1 = cz + s1 * rTop
            val shade = 0.86f + 0.14f * (0.5f + 0.5f * c0)
            addQuad(mat, bx0, y0, bz0, bx1, y0, bz1, tx1, y1, tz1, tx0, y1, tz0, i.toFloat() / segs, 0f, (i + 1f) / segs, 1f, sr * shade, sg * shade, sb * shade, custom)
            if (capTop && rTop > 0.01f) {
                addTri(mat, cx, y1, cz, tx0, y1, tz0, tx1, y1, tz1, 0.5f, 0.5f, 0f, 1f, 1f, 1f, sr, sg, sb, custom)
            }
        }
    }

    fun addBeam(
        mat: MatId,
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        halfThick: Float,
        sr: Float = 1f, sg: Float = 1f, sb: Float = 1f,
        custom: CustomWorldMat = CustomWorldMat.NONE
    ) {
        val dx = x1 - x0; val dy = y1 - y0; val dz = z1 - z0
        val len = max(1e-4f, sqrt(dx * dx + dy * dy + dz * dz))
        val ux = dx / len; val uy = dy / len; val uz = dz / len
        var sx = -uz; var sy = 0f; var sz = ux
        val sLen = sqrt(sx * sx + sz * sz)
        if (sLen < 1e-3f) { sx = 1f; sy = 0f; sz = 0f } else { sx /= sLen; sz /= sLen }
        val tx = uy * sz - uz * sy
        val ty = uz * sx - ux * sz
        val tz = ux * sy - uy * sx
        val r = halfThick
        val ry = halfThick * ls
        fun v(px: Float, py: Float, pz: Float, a: Float, b: Float) = floatArrayOf(
            px + (sx * a + tx * b) * r,
            py + (sy * a + ty * b) * ry,
            pz + (sz * a + tz * b) * r
        )
        val a0 = v(x0, y0, z0, -1f, -1f); val a1 = v(x0, y0, z0, 1f, -1f)
        val a2 = v(x0, y0, z0, 1f, 1f);  val a3 = v(x0, y0, z0, -1f, 1f)
        val b0 = v(x1, y1, z1, -1f, -1f); val b1 = v(x1, y1, z1, 1f, -1f)
        val b2 = v(x1, y1, z1, 1f, 1f);  val b3 = v(x1, y1, z1, -1f, 1f)
        addQuad(mat, a0[0], a0[1], a0[2], a1[0], a1[1], a1[2], b1[0], b1[1], b1[2], b0[0], b0[1], b0[2], 0f, 0f, 1f, 1f, sr, sg, sb, custom)
        addQuad(mat, a1[0], a1[1], a1[2], a2[0], a2[1], a2[2], b2[0], b2[1], b2[2], b1[0], b1[1], b1[2], 0f, 0f, 1f, 1f, sr * 0.92f, sg * 0.92f, sb * 0.92f, custom)
        addQuad(mat, a2[0], a2[1], a2[2], a3[0], a3[1], a3[2], b3[0], b3[1], b3[2], b2[0], b2[1], b2[2], 0f, 0f, 1f, 1f, sr * 0.86f, sg * 0.86f, sb * 0.86f, custom)
        addQuad(mat, a3[0], a3[1], a3[2], a0[0], a0[1], a0[2], b0[0], b0[1], b0[2], b3[0], b3[1], b3[2], 0f, 0f, 1f, 1f, sr * 0.90f, sg * 0.90f, sb * 0.90f, custom)
    }

    fun addShadowQuad(cx: Float, y: Float, cz: Float, halfX: Float, halfZ: Float) {
        if (shadowSize + 30 > shadowVerts.size) {
            shadowVerts = shadowVerts.copyOf(shadowVerts.size * 2)
        }
        val x0 = wx(cx - halfX, cz - halfZ); val z0 = wz(cx - halfX, cz - halfZ)
        val x1 = wx(cx + halfX, cz - halfZ); val z1 = wz(cx + halfX, cz - halfZ)
        val x2 = wx(cx + halfX, cz + halfZ); val z2 = wz(cx + halfX, cz + halfZ)
        val x3 = wx(cx - halfX, cz + halfZ); val z3 = wz(cx - halfX, cz + halfZ)
        fun p(x: Float, z: Float, u: Float, v: Float) {
            shadowVerts[shadowSize++] = x; shadowVerts[shadowSize++] = y; shadowVerts[shadowSize++] = z
            shadowVerts[shadowSize++] = u; shadowVerts[shadowSize++] = v
        }
        p(x0, z0, -1f, -1f); p(x1, z1, 1f, -1f); p(x2, z2, 1f, 1f)
        p(x0, z0, -1f, -1f); p(x2, z2, 1f, 1f); p(x3, z3, -1f, 1f)
    }

    /** Multi-pane recessed mullioned harbor window with warm glowing amber interior & dressed stone sill. */
    fun addMullionedWindowX(faceX: Float, outwardSign: Float, yBot: Float, yTop: Float, zCenter: Float, halfW: Float) {
        val xOut = faceX + outwardSign * 0.14f
        val xGlow = faceX + outwardSign * 0.06f
        addBox(MatId.CANVAS_COLOR, minOf(faceX, xGlow), yBot + 0.12f * ls, zCenter - halfW + 0.12f, maxOf(faceX, xGlow), yTop - 0.12f * ls, zCenter + halfW - 0.12f, 1.0f, 0.87f, 0.48f)
        val xm0 = minOf(faceX, xOut); val xm1 = maxOf(faceX, xOut)
        addBox(MatId.TIMBER_DARK, xm0, yBot, zCenter - halfW, xm1, yTop, zCenter - halfW + 0.13f, 0.34f, 0.24f, 0.16f)
        addBox(MatId.TIMBER_DARK, xm0, yBot, zCenter + halfW - 0.13f, xm1, yTop, zCenter + halfW, 0.34f, 0.24f, 0.16f)
        addBox(MatId.TIMBER_DARK, xm0, yBot, zCenter - 0.045f, xm1, yTop, zCenter + 0.045f, 0.34f, 0.24f, 0.16f)
        val yMid = (yBot + yTop) * 0.5f
        addBox(MatId.TIMBER_DARK, xm0, yMid - 0.045f * ls, zCenter - halfW, xm1, yMid + 0.045f * ls, zCenter + halfW, 0.34f, 0.24f, 0.16f)
        // Dressed coastal limestone window lintel & sill
        addBox(MatId.STONE_LIGHT, minOf(faceX, faceX + outwardSign * 0.22f), yTop - 0.10f * ls, zCenter - halfW - 0.16f, maxOf(faceX, faceX + outwardSign * 0.22f), yTop + 0.18f * ls, zCenter + halfW + 0.16f, 0.94f, 0.92f, 0.88f, custom = CustomWorldMat.HARBOR_LIGHTHOUSE_STONE)
        addBox(MatId.STONE_LIGHT, minOf(faceX, faceX + outwardSign * 0.22f), yBot - 0.16f * ls, zCenter - halfW - 0.14f, maxOf(faceX, faceX + outwardSign * 0.22f), yBot + 0.06f * ls, zCenter + halfW + 0.14f, 0.92f, 0.90f, 0.86f, custom = CustomWorldMat.HARBOR_LIGHTHOUSE_STONE)
    }

    fun addMullionedWindowZ(faceZ: Float, outwardSign: Float, yBot: Float, yTop: Float, xCenter: Float, halfW: Float) {
        val zOut = faceZ + outwardSign * 0.14f
        val zGlow = faceZ + outwardSign * 0.06f
        addBox(MatId.CANVAS_COLOR, xCenter - halfW + 0.12f, yBot + 0.12f * ls, minOf(faceZ, zGlow), xCenter + halfW - 0.12f, yTop - 0.12f * ls, maxOf(faceZ, zGlow), 1.0f, 0.87f, 0.48f)
        val zm0 = minOf(faceZ, zOut); val zm1 = maxOf(faceZ, zOut)
        addBox(MatId.TIMBER_DARK, xCenter - halfW, yBot, zm0, xCenter - halfW + 0.13f, yTop, zm1, 0.34f, 0.24f, 0.16f)
        addBox(MatId.TIMBER_DARK, xCenter + halfW - 0.13f, yBot, zm0, xCenter + halfW, yTop, zm1, 0.34f, 0.24f, 0.16f)
        addBox(MatId.TIMBER_DARK, xCenter - 0.045f, yBot, zm0, xCenter + 0.045f, yTop, zm1, 0.34f, 0.24f, 0.16f)
        val yMid = (yBot + yTop) * 0.5f
        addBox(MatId.TIMBER_DARK, xCenter - halfW, yMid - 0.045f * ls, zm0, xCenter + halfW, yMid + 0.045f * ls, zm1, 0.34f, 0.24f, 0.16f)
        addBox(MatId.STONE_LIGHT, xCenter - halfW - 0.16f, yTop - 0.10f * ls, minOf(faceZ, faceZ + outwardSign * 0.22f), xCenter + halfW + 0.16f, yTop + 0.18f * ls, maxOf(faceZ, faceZ + outwardSign * 0.22f), 0.94f, 0.92f, 0.88f, custom = CustomWorldMat.HARBOR_LIGHTHOUSE_STONE)
        addBox(MatId.STONE_LIGHT, xCenter - halfW - 0.14f, yBot - 0.16f * ls, minOf(faceZ, faceZ + outwardSign * 0.22f), xCenter + halfW + 0.14f, yBot + 0.06f * ls, maxOf(faceZ, faceZ + outwardSign * 0.22f), 0.92f, 0.90f, 0.86f, custom = CustomWorldMat.HARBOR_LIGHTHOUSE_STONE)
    }

    /** Spoked wooden wheel rotated by rotY around Y-axis (for crane treadwheels & ship helms). */
    fun addSpokedWheel(cx: Float, cy: Float, cz: Float, radius: Float, rotY: Float = 0f, spokes: Int = 8) {
        val c = cos(rotY); val s = sin(rotY)
        val segs = 12
        for (i in 0 until segs) {
            val a0 = (i.toFloat() / segs) * TWO_PI
            val a1 = ((i + 1f) / segs) * TWO_PI
            val r0 = cos(a0) * radius; val y0 = sin(a0) * radius * ls
            val r1 = cos(a1) * radius; val y1 = sin(a1) * radius * ls
            addBeam(MatId.TIMBER_DARK, cx + r0 * c, cy + y0, cz - r0 * s, cx + r1 * c, cy + y1, cz - r1 * s, 0.065f, 0.56f, 0.42f, 0.26f)
        }
        for (k in 0 until spokes) {
            val a = (k.toFloat() / spokes) * TWO_PI
            val r = cos(a) * radius * 1.12f; val y = sin(a) * radius * 1.12f * ls
            addBeam(MatId.TIMBER_BARN, cx, cy, cz, cx + r * c, cy + y, cz - r * s, 0.045f, 0.80f, 0.64f, 0.40f)
        }
    }

    /** Iron-bound seasoned oak maritime trade crate with diagonal wood battens & corner braces. */
    fun addCargoCrate(cx: Float, y0: Float, cz: Float, size: Float, rotY: Float = 0f, r: Float = 0.90f, g: Float = 0.78f, b: Float = 0.62f) {
        val h = size * ls
        addRotBox(MatId.TIMBER_BARN, cx, y0, cz, size * 0.5f, y0 + h, size * 0.5f, rotY, r, g, b, uTile = 0.55f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
        addRotBox(MatId.TIMBER_DARK, cx, y0 + h * 0.88f, cz, size * 0.525f, y0 + h * 1.02f, size * 0.525f, rotY, 0.56f, 0.58f, 0.62f, custom = CustomWorldMat.SMELTER_IRON)
        addRotBox(MatId.TIMBER_DARK, cx, y0, cz, size * 0.525f, y0 + h * 0.12f, size * 0.525f, rotY, 0.56f, 0.58f, 0.62f, custom = CustomWorldMat.SMELTER_IRON)
    }

    /** Hooped seasoned oak wine/rum cask using WINERY_OAK_STAVE + forged iron hoops. */
    fun addBarrel(cx: Float, y0: Float, cz: Float, rad: Float = 0.50f, height: Float = 1.22f) {
        val h = height * ls
        addCylinder(MatId.TIMBER_BARN, cx, y0, cz, rad * 0.86f, rad * 1.04f, y0 + h * 0.5f, 8, 0.88f, 0.78f, 0.66f, capTop = false, custom = CustomWorldMat.WINERY_OAK_STAVE)
        addCylinder(MatId.TIMBER_BARN, cx, y0 + h * 0.5f, cz, rad * 1.04f, rad * 0.86f, y0 + h, 8, 0.88f, 0.78f, 0.66f, capTop = true, custom = CustomWorldMat.WINERY_OAK_STAVE)
        addCylinder(MatId.TIMBER_DARK, cx, y0 + h * 0.22f, cz, rad * 1.02f, rad * 1.04f, y0 + h * 0.30f, 8, 0.54f, 0.56f, 0.60f, capTop = false, custom = CustomWorldMat.SMELTER_IRON)
        addCylinder(MatId.TIMBER_DARK, cx, y0 + h * 0.72f, cz, rad * 1.04f, rad * 1.02f, y0 + h * 0.80f, 8, 0.54f, 0.56f, 0.60f, capTop = false, custom = CustomWorldMat.SMELTER_IRON)
    }

    /** Ornate Wrought-Iron Harbor Gas Lantern Post with stone base, glowing amber cage & verdigris copper hood! */
    fun addHarborLanternPost(cx: Float, y0: Float, cz: Float, postH: Float = 4.6f) {
        val h = postH * ls
        addCylinder(MatId.STONE_LIGHT, cx, y0, cz, 0.36f, 0.26f, y0 + 0.55f * ls, 8, 0.88f, 0.86f, 0.82f, custom = CustomWorldMat.SHIPYARD_GRANITE_QUAY)
        addCylinder(MatId.TIMBER_DARK, cx, y0 + 0.50f * ls, cz, 0.16f, 0.10f, y0 + h, 7, 0.54f, 0.56f, 0.60f, custom = CustomWorldMat.SMELTER_IRON)
        addCylinder(MatId.TIMBER_DARK, cx, y0 + h - 0.12f * ls, cz, 0.34f, 0.26f, y0 + h + 0.04f * ls, 6, 0.54f, 0.56f, 0.60f, custom = CustomWorldMat.SMELTER_IRON)
        addCylinder(MatId.CANVAS_COLOR, cx, y0 + h, cz, 0.24f, 0.32f, y0 + h + 0.76f * ls, 6, 1.0f, 0.91f, 0.54f)
        addCylinder(MatId.ROOF_COPPER, cx, y0 + h + 0.76f * ls, cz, 0.42f, 0.05f, y0 + h + 1.28f * ls, 6, 0.92f, 0.96f, 0.94f, custom = CustomWorldMat.HARBOR_VERDIGRIS_COPPER)
        addCylinder(MatId.TIMBER_BARN, cx, y0 + h + 1.24f * ls, cz, 0.07f, 0.03f, y0 + h + 1.52f * ls, 6, 0.98f, 0.84f, 0.38f, custom = CustomWorldMat.PALACE_GOLD)
    }

    /** Cast-Iron Harbor Mooring Bollard with twin horns & multi-turn coiled hemp hawser rope! */
    fun addMooringBollard(cx: Float, y0: Float, cz: Float) {
        addCylinder(MatId.TIMBER_DARK, cx, y0, cz, 0.42f, 0.34f, y0 + 0.92f * ls, 8, 0.52f, 0.54f, 0.58f, custom = CustomWorldMat.SMELTER_IRON)
        addCylinder(MatId.TIMBER_DARK, cx, y0 + 0.84f * ls, cz, 0.50f, 0.44f, y0 + 1.12f * ls, 8, 0.56f, 0.58f, 0.62f, custom = CustomWorldMat.SMELTER_IRON)
        addBeam(MatId.TIMBER_DARK, cx, y0 + 0.62f * ls, cz - 0.52f, cx, y0 + 0.62f * ls, cz + 0.52f, 0.10f, 0.52f, 0.54f, 0.58f, custom = CustomWorldMat.SMELTER_IRON)
        // Multi-turn coiled hemp hawser ring resting beside bollard
        val rcx = cx + 0.68f; val rcz = cz + 0.36f
        for (t in 0 until 3) {
            val r = 0.54f - t * 0.08f
            val ry = y0 + (0.09f + t * 0.14f) * ls
            for (s in 0 until 8) {
                val a0 = (s / 8f) * TWO_PI; val a1 = ((s + 1f) / 8f) * TWO_PI
                addBeam(MatId.CANVAS_COLOR, rcx + cos(a0) * r, ry, rcz + sin(a0) * r, rcx + cos(a1) * r, ry, rcz + sin(a1) * r, 0.08f, 0.80f - t * 0.04f, 0.68f - t * 0.04f, 0.48f - t * 0.03f)
            }
        }
    }

    /** Detailed Circular Harbor Clock Dial with gilded brass bezel, white enamel face & dark clock hands! */
    fun addClockDialX(faceX: Float, outwardSign: Float, cy: Float, cz: Float, radius: Float) {
        val segs = 12
        val xRing = faceX + outwardSign * 0.10f
        val xFace = faceX + outwardSign * 0.06f
        val xHand = faceX + outwardSign * 0.14f
        // Gilded brass bezel ring
        for (i in 0 until segs) {
            val a0 = (i.toFloat() / segs) * TWO_PI; val a1 = ((i + 1f) / segs) * TWO_PI
            val z0 = cz + cos(a0) * radius; val y0 = cy + sin(a0) * radius * ls
            val z1 = cz + cos(a1) * radius; val y1 = cy + sin(a1) * radius * ls
            addBeam(MatId.TIMBER_BARN, xRing, y0, z0, xRing, y1, z1, 0.09f, 0.98f, 0.84f, 0.38f, custom = CustomWorldMat.PALACE_GOLD)
            // Illuminated cream enamel dial wedge
            if (outwardSign > 0f) {
                addTri(MatId.CANVAS_COLOR, xFace, cy, cz, xFace, y0, z0, xFace, y1, z1, 0.5f, 0.5f, 1f, 0f, 1f, 1f, 1.0f, 0.96f, 0.82f)
            } else {
                addTri(MatId.CANVAS_COLOR, xFace, cy, cz, xFace, y1, z1, xFace, y0, z0, 0.5f, 0.5f, 1f, 1f, 1f, 0f, 1.0f, 0.96f, 0.82f)
            }
        }
        // Forged iron clock hands (10:10 iconic watchmaker pose!)
        addBeam(MatId.TIMBER_DARK, xHand, cy, cz, xHand, cy + radius * 0.65f * ls, cz + radius * 0.45f, 0.055f, 0.18f, 0.18f, 0.20f, custom = CustomWorldMat.SMELTER_IRON)
        addBeam(MatId.TIMBER_DARK, xHand, cy, cz, xHand, cy + radius * 0.42f * ls, cz - radius * 0.48f, 0.065f, 0.18f, 0.18f, 0.20f, custom = CustomWorldMat.SMELTER_IRON)
    }

    fun build(): WorldHarborData {
        for (b in buckets.values) flush(b)
        return WorldHarborData(completed, shadowVerts.copyOf(shadowSize))
    }
}

/**
 * Ultra-Precision Anno 1800 Grand Riverfront Harbor & Imperial Trading Port ("아노 항구")
 * Anchored seamlessly along the western riverbank of the southbound eastern river right alongside the Shipyard.
 */
object WorldHarborBuilder {

    private const val VERTEX_FLOATS = 11
    private const val TWO_PI = (PI * 2.0).toFloat()

    private fun lin(c: Float): Float = c.coerceIn(0f, 1f).pow(2.2f)

    internal fun localToWorldX(pose: WorldGeography.RiverfrontSitePose, lx: Float, lz: Float): Float {
        val ls = WorldGeography.OUTER_LANDMARK_SCALE
        return pose.centerX + (lx * pose.toWaterX + lz * pose.alongX) * ls
    }

    internal fun localToWorldZ(pose: WorldGeography.RiverfrontSitePose, lx: Float, lz: Float): Float {
        val ls = WorldGeography.OUTER_LANDMARK_SCALE
        return pose.centerZ + (lx * pose.toWaterZ + lz * pose.alongZ) * ls
    }

    internal fun localYawToWorldYaw(pose: WorldGeography.RiverfrontSitePose, localYaw: Float): Float {
        val dirX = sin(localYaw) * pose.toWaterX + cos(localYaw) * pose.alongX
        val dirZ = sin(localYaw) * pose.toWaterZ + cos(localYaw) * pose.alongZ
        return atan2(dirX.toDouble(), dirZ.toDouble()).toFloat()
    }

    fun buildHarbor(): WorldHarborData {
        val pose = WorldGeography.harborSite
        val ls = WorldGeography.OUTER_LANDMARK_SCALE
        val mb = HarborMeshBuilder(pose)

        val wy = pose.waterY
        val qy = pose.quayY
        val pierY = wy + 1.38f
        val bedFloorY = wy - 12.5f

        // =========================================================================
        // 1. GRAND CUT-GRANITE SEAWALL, COBBLESTONE TRADING SQUARE & IMPERIAL GATE PIERS
        // =========================================================================
        mb.addBox(MatId.STONE_LIGHT, -36.5f, bedFloorY, -31.5f, 0.4f, qy, 31.5f, 0.88f, 0.86f, 0.82f, uTile = 0.14f, custom = CustomWorldMat.SHIPYARD_GRANITE_QUAY)
        // Bevelled overhanging granite waterfront coping ledge + timber water-fenders & iron mooring rings
        mb.addBox(MatId.STONE_LIGHT, -1.75f, qy - 0.06f, -31.8f, 0.88f, qy + 0.24f * ls, 31.8f, 0.94f, 0.92f, 0.88f, uTile = 0.22f, custom = CustomWorldMat.SHIPYARD_GRANITE_QUAY)
        // Dressed cobblestone central harbor trading apron
        mb.addBox(MatId.STONE_LIGHT, -34.2f, qy - 0.04f, -29.2f, -2.0f, qy + 0.06f, 29.2f, 0.88f, 0.86f, 0.82f, uTile = 0.18f, custom = CustomWorldMat.MARKET_COBBLESTONE)

        // Smooth sloped cobblestone highway approach ramp blending quayY directly into dry terrain highway!
        val rEdgeX = -36.5f
        val rOuterX = -45.5f
        val rampSegs = 4
        for (k in 0 until rampSegs) {
            val zA = -9.5f + k * (19.0f / rampSegs)
            val zB = zA + (19.0f / rampSegs)
            val outYA = WorldGeography.renderedTerrainY(localToWorldX(pose, rOuterX, zA), localToWorldZ(pose, rOuterX, zA)) + 0.12f
            val outYB = WorldGeography.renderedTerrainY(localToWorldX(pose, rOuterX, zB), localToWorldZ(pose, rOuterX, zB)) + 0.12f
            mb.addQuad(MatId.STONE_LIGHT, rOuterX, outYA, zA, rOuterX, outYB, zB, rEdgeX, qy, zB, rEdgeX, qy, zA, 0f, 0f, 2.0f, 1.2f, 0.88f, 0.85f, 0.80f, custom = CustomWorldMat.MARKET_COBBLESTONE)
            if (k == 0) mb.addQuad(MatId.STONE_LIGHT, rOuterX, outYA - 3.0f, zA, rEdgeX, qy - 3.0f, zA, rEdgeX, qy, zA, rOuterX, outYA, zA, 0f, 0f, 1.2f, 1f, 0.82f, 0.80f, 0.76f, custom = CustomWorldMat.SHIPYARD_GRANITE_QUAY)
            if (k == rampSegs - 1) mb.addQuad(MatId.STONE_LIGHT, rEdgeX, qy - 3.0f, zB, rOuterX, outYB - 3.0f, zB, rOuterX, outYB, zB, rEdgeX, qy, zB, 0f, 0f, 1.2f, 1f, 0.82f, 0.80f, 0.76f, custom = CustomWorldMat.SHIPYARD_GRANITE_QUAY)
        }

        // Grand Neoclassical Harbor Entry Gate Piers (granite plinths, limestone shafts, gilded anchor medallions & verdigris copper caps!)
        for (sz in floatArrayOf(-9.8f, 9.8f)) {
            mb.addBox(MatId.STONE_LIGHT, -38.2f, qy - 2.0f, sz - 1.48f, -34.8f, qy + 1.25f * ls, sz + 1.48f, 0.90f, 0.88f, 0.84f, custom = CustomWorldMat.SHIPYARD_GRANITE_QUAY)
            mb.addBox(MatId.STONE_LIGHT, -37.8f, qy + 1.20f * ls, sz - 1.22f, -35.2f, qy + 4.55f * ls, sz + 1.22f, 0.95f, 0.93f, 0.89f, custom = CustomWorldMat.HARBOR_LIGHTHOUSE_STONE)
            mb.addBox(MatId.STONE_LIGHT, -38.15f, qy + 4.48f * ls, sz - 1.45f, -34.85f, qy + 4.92f * ls, sz + 1.45f, 0.96f, 0.94f, 0.90f, custom = CustomWorldMat.HARBOR_LIGHTHOUSE_STONE)
            // Gilded maritime shield medallion on landward gate face
            mb.addBox(MatId.TIMBER_BARN, -37.92f, qy + 2.45f * ls, sz - 0.52f, -37.76f, qy + 3.55f * ls, sz + 0.52f, 0.98f, 0.84f, 0.38f, custom = CustomWorldMat.PALACE_GOLD)
            // Oxidized Verdigris Copper Hipped Pier Cap + Crowning Gas Lantern!
            mb.addCylinder(MatId.ROOF_COPPER, -36.5f, qy + 4.90f * ls, sz, 1.88f, 0.35f, qy + 5.75f * ls, 4, 0.92f, 0.96f, 0.94f, custom = CustomWorldMat.HARBOR_VERDIGRIS_COPPER)
            mb.addHarborLanternPost(-36.5f, qy + 5.65f * ls, sz, postH = 2.4f)
        }

        // Sculpted Stone Quay Balustrade along northern & southern landward edges with rhythmic stone piers!
        for (zSpan in arrayOf(floatArrayOf(-31.4f, -11.2f), floatArrayOf(11.2f, 31.4f))) {
            val z0 = zSpan[0]; val z1 = zSpan[1]
            mb.addBox(MatId.STONE_LIGHT, -36.45f, qy, z0, -35.25f, qy + 0.38f * ls, z1, 0.88f, 0.86f, 0.82f, custom = CustomWorldMat.SHIPYARD_GRANITE_QUAY)
            mb.addBox(MatId.STONE_LIGHT, -36.50f, qy + 1.08f * ls, z0, -35.20f, qy + 1.32f * ls, z1, 0.94f, 0.92f, 0.88f, custom = CustomWorldMat.HARBOR_LIGHTHOUSE_STONE)
            var bz = z0 + 0.6f
            while (bz <= z1 - 0.4f) {
                mb.addCylinder(MatId.STONE_LIGHT, -35.85f, qy + 0.36f * ls, bz, 0.16f, 0.14f, qy + 1.10f * ls, 6, 0.92f, 0.90f, 0.86f, custom = CustomWorldMat.HARBOR_LIGHTHOUSE_STONE)
                bz += 1.65f
            }
        }
        // Waterfront Cast-Iron Mooring Bollards, Timber Fenders & Ornate Gas Lanterns
        for (bz in floatArrayOf(-26f, -13f, -5f, 5f, 13f, 26f)) {
            mb.addMooringBollard(-1.15f, qy + 0.22f * ls, bz)
            mb.addBox(MatId.TIMBER_DARK, 0.34f, wy - 0.25f, bz - 0.22f, 0.70f, qy - 0.20f * ls, bz + 0.22f, 0.44f, 0.34f, 0.24f)
            mb.addBox(MatId.TIMBER_DARK, 0.42f, qy - 0.72f * ls, bz - 0.18f, 0.68f, qy - 0.44f * ls, bz + 0.18f, 0.58f, 0.60f, 0.64f, custom = CustomWorldMat.SMELTER_IRON)
        }
        for (lz in floatArrayOf(-24f, -8f, 8f, 24f)) {
            mb.addHarborLanternPost(-3.2f, qy + 0.06f, lz)
        }

        // =========================================================================
        // 2. ICONIC 2-STORY NEOCLASSICAL HARBOR MASTER'S CUSTOMS HOUSE & VERDIGRIS COPPER CLOCK CUPOLA
        // =========================================================================
        val chX0 = -29.0f; val chX1 = -14.5f
        val chZ0 = -9.2f; val chZ1 = 9.2f
        val chH1 = 4.7f * ls; val chH2 = 9.1f * ls; val chRoofTop = 13.5f * ls
        val cupX = (chX0 + chX1) * 0.5f

        // Stepped Granite Plinth & Rusticated Coastal Limestone 1st-Floor Arcade
        mb.addBox(MatId.STONE_LIGHT, chX0 - 0.55f, qy, chZ0 - 0.55f, chX1 + 0.55f, qy + 1.05f * ls, chZ1 + 0.55f, 0.90f, 0.88f, 0.84f, custom = CustomWorldMat.SHIPYARD_GRANITE_QUAY)
        mb.addBox(MatId.STONE_LIGHT, chX0, qy + 1.00f * ls, chZ0, chX1, qy + chH1, chZ1, 0.94f, 0.92f, 0.88f, uTile = 0.22f, custom = CustomWorldMat.HARBOR_LIGHTHOUSE_STONE)
        // Projecting classical stone pilasters dividing the riverfront (+X) & landward (-X) bays
        for (pilZ in floatArrayOf(chZ0 + 0.3f, -3.1f, 3.1f, chZ1 - 0.3f)) {
            mb.addBox(MatId.STONE_LIGHT, chX1 - 0.10f, qy + 1.00f * ls, pilZ - 0.45f, chX1 + 0.38f, qy + chH2 + 0.10f * ls, pilZ + 0.45f, 0.96f, 0.94f, 0.90f, custom = CustomWorldMat.PALACE_LIMESTONE)
            mb.addBox(MatId.STONE_LIGHT, chX0 - 0.38f, qy + 1.00f * ls, pilZ - 0.45f, chX0 + 0.10f, qy + chH2 + 0.10f * ls, pilZ + 0.45f, 0.94f, 0.92f, 0.88f, custom = CustomWorldMat.PALACE_LIMESTONE)
        }
        // 3 Grand Arched Waterfront Shipping Portals facing +X with Keystones, Oak Double Doors & Steps!
        for (pz in floatArrayOf(-5.6f, 0f, 5.6f)) {
            mb.addBox(MatId.TIMBER_DARK, chX1 - 0.12f, qy + 1.02f * ls, pz - 1.38f, chX1 + 0.18f, qy + 3.95f * ls, pz + 1.38f, 0.64f, 0.50f, 0.36f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
            mb.addBox(MatId.TIMBER_DARK, chX1 + 0.15f, qy + 1.02f * ls, pz - 0.06f, chX1 + 0.24f, qy + 3.95f * ls, pz + 0.06f, 0.48f, 0.50f, 0.54f, custom = CustomWorldMat.SMELTER_IRON)
            // Carved stone architrave & projecting central keystone
            mb.addBox(MatId.STONE_LIGHT, chX1 - 0.05f, qy + 3.88f * ls, pz - 1.62f, chX1 + 0.44f, qy + 4.38f * ls, pz + 1.62f, 0.96f, 0.94f, 0.90f, custom = CustomWorldMat.PALACE_LIMESTONE)
            mb.addBox(MatId.STONE_LIGHT, chX1 + 0.18f, qy + 3.82f * ls, pz - 0.34f, chX1 + 0.58f, qy + 4.52f * ls, pz + 0.34f, 0.98f, 0.96f, 0.92f, custom = CustomWorldMat.PALACE_LIMESTONE)
            // Stone threshold step in front of each portal
            mb.addBox(MatId.STONE_LIGHT, chX1 + 0.45f, qy, pz - 1.65f, chX1 + 1.15f, qy + 0.52f * ls, pz + 1.65f, 0.90f, 0.88f, 0.84f, custom = CustomWorldMat.SHIPYARD_GRANITE_QUAY)
        }

        // 2nd Floor Neoclassical Limestone Facade + Moulded String-Course & Dentilled Cornice!
        mb.addBox(MatId.STONE_LIGHT, chX0 - 0.32f, qy + chH1 - 0.18f * ls, chZ0 - 0.32f, chX1 + 0.32f, qy + chH1 + 0.24f * ls, chZ1 + 0.32f, 0.96f, 0.94f, 0.90f, custom = CustomWorldMat.PALACE_LIMESTONE)
        mb.addBox(MatId.WALL_CREAM, chX0 + 0.12f, qy + chH1 + 0.20f * ls, chZ0 + 0.12f, chX1 - 0.12f, qy + chH2, chZ1 - 0.12f, 0.97f, 0.94f, 0.87f, custom = CustomWorldMat.PALACE_LIMESTONE)
        mb.addBox(MatId.STONE_LIGHT, chX0 - 0.48f, qy + chH2 - 0.35f * ls, chZ0 - 0.48f, chX1 + 0.48f, qy + chH2 + 0.38f * ls, chZ1 + 0.48f, 0.96f, 0.94f, 0.90f, custom = CustomWorldMat.PALACE_LIMESTONE)
        // Recessed Glowing Mullioned Atelier Windows along 2nd floor (+X, -X, -Z, +Z)!
        for (wz in floatArrayOf(-6.2f, -1.6f, 1.6f, 6.2f)) {
            mb.addMullionedWindowX(chX1 - 0.10f, 1f, qy + chH1 + 1.05f * ls, qy + chH1 + 3.25f * ls, wz, halfW = 0.88f)
            mb.addMullionedWindowX(chX0 + 0.10f, -1f, qy + chH1 + 1.05f * ls, qy + chH1 + 3.25f * ls, wz, halfW = 0.88f)
        }
        for (wx in floatArrayOf(-25.8f, -21.75f, -17.7f)) {
            mb.addMullionedWindowZ(chZ0 + 0.10f, -1f, qy + chH1 + 1.05f * ls, qy + chH1 + 3.25f * ls, wx, halfW = 0.90f)
            mb.addMullionedWindowZ(chZ1 - 0.10f, 1f, qy + chH1 + 1.05f * ls, qy + chH1 + 3.25f * ls, wx, halfW = 0.90f)
        }
        // Classical Triangular Front Pediment Gable over the riverfront entrance with Gilded Naval Emblem!
        val rY0 = qy + chH2 + 0.35f * ls
        val rY1 = qy + chRoofTop
        mb.addTri(MatId.STONE_LIGHT, chX1 + 0.45f, rY0, -4.4f, chX1 + 0.45f, rY0, 4.4f, chX1 + 0.45f, rY0 + 2.35f * ls, 0f, 0f, 0f, 2f, 0f, 1f, 1f, 0.96f, 0.94f, 0.90f, custom = CustomWorldMat.PALACE_LIMESTONE)
        mb.addBeam(MatId.STONE_LIGHT, chX1 + 0.48f, rY0, -4.55f, chX1 + 0.48f, rY0 + 2.45f * ls, 0f, 0.22f, 0.98f, 0.96f, 0.92f, custom = CustomWorldMat.PALACE_LIMESTONE)
        mb.addBeam(MatId.STONE_LIGHT, chX1 + 0.48f, rY0, 4.55f, chX1 + 0.48f, rY0 + 2.45f * ls, 0f, 0.22f, 0.98f, 0.96f, 0.92f, custom = CustomWorldMat.PALACE_LIMESTONE)
        mb.addCylinder(MatId.TIMBER_BARN, chX1 + 0.52f, rY0 + 0.45f * ls, 0f, 0.55f, 0.55f, rY0 + 1.35f * ls, 8, 0.98f, 0.84f, 0.38f, custom = CustomWorldMat.PALACE_GOLD)

        // Standing-Seam Oxidized Verdigris Copper Hipped Mansard Roof (HARBOR_VERDIGRIS_COPPER) + Gilded Ridge Cresting!
        val rIn = 3.2f
        mb.addQuad(MatId.ROOF_COPPER, chX0 - 0.65f, rY0, chZ0 - 0.65f, chX0 - 0.65f, rY0, chZ1 + 0.65f, chX0 + rIn, rY1, chZ1 - rIn, chX0 + rIn, rY1, chZ0 + rIn, 0f, 0f, 3.2f, 2.0f, 0.92f, 0.96f, 0.94f, custom = CustomWorldMat.HARBOR_VERDIGRIS_COPPER)
        mb.addQuad(MatId.ROOF_COPPER, chX1 + 0.65f, rY0, chZ1 + 0.65f, chX1 + 0.65f, rY0, chZ0 - 0.65f, chX1 - rIn, rY1, chZ0 + rIn, chX1 - rIn, rY1, chZ1 - rIn, 0f, 0f, 3.2f, 2.0f, 0.96f, 1.0f, 0.98f, custom = CustomWorldMat.HARBOR_VERDIGRIS_COPPER)
        mb.addQuad(MatId.ROOF_COPPER, chX0 - 0.65f, rY0, chZ1 + 0.65f, chX1 + 0.65f, rY0, chZ1 + 0.65f, chX1 - rIn, rY1, chZ1 - rIn, chX0 + rIn, rY1, chZ1 - rIn, 0f, 0f, 3.2f, 2.0f, 0.94f, 0.98f, 0.96f, custom = CustomWorldMat.HARBOR_VERDIGRIS_COPPER)
        mb.addQuad(MatId.ROOF_COPPER, chX1 + 0.65f, rY0, chZ0 - 0.65f, chX0 - 0.65f, rY0, chZ0 - 0.65f, chX0 + rIn, rY1, chZ0 + rIn, chX1 - rIn, rY1, chZ0 + rIn, 0f, 0f, 3.2f, 2.0f, 0.88f, 0.92f, 0.90f, custom = CustomWorldMat.HARBOR_VERDIGRIS_COPPER)
        mb.addQuad(MatId.ROOF_COPPER, chX0 + rIn, rY1, chZ0 + rIn, chX0 + rIn, rY1, chZ1 - rIn, chX1 - rIn, rY1, chZ1 - rIn, chX1 - rIn, rY1, chZ0 + rIn, 0f, 0f, 2.2f, 2.2f, 0.94f, 0.98f, 0.96f, custom = CustomWorldMat.HARBOR_VERDIGRIS_COPPER)
        // Gilded mansard crown rail around upper roof deck
        mb.addBeam(MatId.TIMBER_BARN, chX0 + rIn, rY1 + 0.25f * ls, chZ0 + rIn, chX0 + rIn, rY1 + 0.25f * ls, chZ1 - rIn, 0.10f, 0.98f, 0.84f, 0.38f, custom = CustomWorldMat.PALACE_GOLD)
        mb.addBeam(MatId.TIMBER_BARN, chX1 - rIn, rY1 + 0.25f * ls, chZ0 + rIn, chX1 - rIn, rY1 + 0.25f * ls, chZ1 - rIn, 0.10f, 0.98f, 0.84f, 0.38f, custom = CustomWorldMat.PALACE_GOLD)

        // Towering Central Harbor Clock & Bell Cupola with Circular Clock Dials, Hanging Bronze Bell & Verdigris Dome!
        mb.addBox(MatId.STONE_LIGHT, cupX - 2.55f, rY1 - 0.2f * ls, -2.55f, cupX + 2.55f, rY1 + 3.65f * ls, 2.55f, 0.96f, 0.94f, 0.90f, custom = CustomWorldMat.HARBOR_LIGHTHOUSE_STONE)
        mb.addBox(MatId.STONE_LIGHT, cupX - 2.80f, rY1 + 3.55f * ls, -2.80f, cupX + 2.80f, rY1 + 4.00f * ls, 2.80f, 0.96f, 0.94f, 0.90f, custom = CustomWorldMat.PALACE_LIMESTONE)
        // Circular Gilded Clock Dials on East (river) and West (land) faces!
        mb.addClockDialX(cupX + 2.56f, 1f, rY1 + 1.85f * ls, 0f, radius = 1.28f)
        mb.addClockDialX(cupX - 2.56f, -1f, rY1 + 1.85f * ls, 0f, radius = 1.28f)
        // Open Arched Belfry Columns + Hanging Gilded Bronze Harbor Bell!
        val belY0 = rY1 + 3.98f * ls; val belY1 = rY1 + 6.15f * ls
        for (bi in 0 until 8) {
            val a = (bi / 8f) * TWO_PI
            mb.addCylinder(MatId.STONE_LIGHT, cupX + cos(a) * 1.95f, belY0, sin(a) * 1.95f, 0.20f, 0.18f, belY1, 6, 0.96f, 0.94f, 0.90f, custom = CustomWorldMat.PALACE_LIMESTONE)
        }
        mb.addCylinder(MatId.TIMBER_BARN, cupX, belY0 + 0.55f * ls, 0f, 0.88f, 0.36f, belY0 + 1.65f * ls, 10, 0.98f, 0.84f, 0.38f, custom = CustomWorldMat.PALACE_GOLD)
        // Ribbed Octagonal Verdigris Copper Cupola Dome + Gilded Spire Weathervane!
        mb.addCylinder(MatId.ROOF_COPPER, cupX, belY1, 0f, 2.55f, 1.55f, belY1 + 1.75f * ls, 8, 0.94f, 0.98f, 0.96f, capTop = false, custom = CustomWorldMat.HARBOR_VERDIGRIS_COPPER)
        mb.addCylinder(MatId.ROOF_COPPER, cupX, belY1 + 1.75f * ls, 0f, 1.55f, 0.22f, belY1 + 3.65f * ls, 8, 0.96f, 1.0f, 0.98f, custom = CustomWorldMat.HARBOR_VERDIGRIS_COPPER)
        mb.addCylinder(MatId.TIMBER_BARN, cupX, belY1 + 3.55f * ls, 0f, 0.16f, 0.04f, belY1 + 5.75f * ls, 6, 0.98f, 0.84f, 0.38f, custom = CustomWorldMat.PALACE_GOLD)
        // Royal Navy & Gold Heraldic Maritime Banners flanking riverfront facade!
        for (bz in floatArrayOf(-3.1f, 3.1f)) {
            mb.addBox(MatId.CANVAS_COLOR, chX1 + 0.34f, qy + chH1 + 0.55f * ls, bz - 0.52f, chX1 + 0.48f, qy + chH2 - 0.55f * ls, bz + 0.52f, 0.22f, 0.42f, 0.84f, custom = CustomWorldMat.RALLY_VELVET_DAMASK)
            mb.addBox(MatId.TIMBER_BARN, chX1 + 0.32f, qy + chH2 - 0.62f * ls, bz - 0.64f, chX1 + 0.52f, qy + chH2 - 0.46f * ls, bz + 0.64f, 0.98f, 0.84f, 0.38f, custom = CustomWorldMat.PALACE_GOLD)
        }
        mb.addShadowQuad(cupX, qy + 0.07f, 0f, 8.8f, 10.8f)

        // =========================================================================
        // 3. WATERSIDE RED-BRICK BONDED WAREHOUSE WITH HOIST GABLE & CRATE (x: -29..-14.5, z: 14.5..27.5)
        // =========================================================================
        val whX0 = -29.0f; val whX1 = -14.5f
        val whZ0 = 14.5f; val whZ1 = 27.5f
        val whH = 7.6f * ls; val whPeak = 11.8f * ls
        val whMidZ = (whZ0 + whZ1) * 0.5f

        // Granite plinth + textured red brick warehouse masonry (MARKET_BRICK) + stone corner quoins!
        mb.addBox(MatId.STONE_LIGHT, whX0 - 0.25f, qy, whZ0 - 0.25f, whX1 + 0.25f, qy + 0.90f * ls, whZ1 + 0.25f, 0.88f, 0.86f, 0.82f, custom = CustomWorldMat.SHIPYARD_GRANITE_QUAY)
        mb.addBox(MatId.WALL_BRICK, whX0, qy + 0.85f * ls, whZ0, whX1, qy + whH, whZ1, 0.94f, 0.86f, 0.82f, uTile = 0.22f, custom = CustomWorldMat.MARKET_BRICK)
        // Dressed stone corner quoins & floor belt course
        for (cxQ in floatArrayOf(whX0, whX1)) {
            for (czQ in floatArrayOf(whZ0, whZ1)) {
                mb.addBox(MatId.STONE_LIGHT, cxQ - 0.32f, qy + 0.85f * ls, czQ - 0.32f, cxQ + 0.32f, qy + whH, czQ + 0.32f, 0.92f, 0.90f, 0.86f, custom = CustomWorldMat.HARBOR_LIGHTHOUSE_STONE)
            }
        }
        mb.addBox(MatId.STONE_LIGHT, whX0 - 0.18f, qy + 3.95f * ls, whZ0 - 0.18f, whX1 + 0.18f, qy + 4.25f * ls, whZ1 + 0.18f, 0.92f, 0.90f, 0.86f, custom = CustomWorldMat.HARBOR_LIGHTHOUSE_STONE)
        // Recessed Cargo Bay Portal + Swung-Open Iron-Strapped Oak Double Doors!
        mb.addBox(MatId.TIMBER_DARK, whX1 - 0.18f, qy + 0.05f, whMidZ - 2.15f, whX1 + 0.12f, qy + 3.75f * ls, whMidZ + 2.15f, 0.12f, 0.10f, 0.09f)
        mb.addBox(MatId.STONE_LIGHT, whX1 - 0.08f, qy + 3.70f * ls, whMidZ - 2.55f, whX1 + 0.38f, qy + 4.25f * ls, whMidZ + 2.55f, 0.94f, 0.92f, 0.88f, custom = CustomWorldMat.HARBOR_LIGHTHOUSE_STONE)
        for (dSide in floatArrayOf(-1f, 1f)) {
            val dz = whMidZ + dSide * 2.30f
            mb.addBox(MatId.TIMBER_BARN, whX1 + 0.14f, qy + 0.08f, dz - 0.12f, whX1 + 1.48f, qy + 3.65f * ls, dz + 0.12f, 0.82f, 0.68f, 0.52f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
            mb.addBox(MatId.TIMBER_DARK, whX1 + 0.18f, qy + 2.65f * ls, dz - 0.15f, whX1 + 1.32f, qy + 2.82f * ls, dz + 0.15f, 0.56f, 0.58f, 0.62f, custom = CustomWorldMat.SMELTER_IRON)
        }
        // Upper Loading-Loft Doors + Glowing Mullioned Industrial Warehouse Windows
        mb.addBox(MatId.TIMBER_BARN, whX1 - 0.10f, qy + 4.45f * ls, whMidZ - 1.35f, whX1 + 0.22f, qy + 7.15f * ls, whMidZ + 1.35f, 0.68f, 0.54f, 0.38f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
        for (wz in floatArrayOf(whZ0 + 2.3f, whZ1 - 2.3f)) {
            mb.addMullionedWindowX(whX1 + 0.02f, 1f, qy + 4.85f * ls, qy + 6.65f * ls, wz, halfW = 0.88f)
            mb.addMullionedWindowX(whX0 - 0.02f, -1f, qy + 4.85f * ls, qy + 6.65f * ls, wz, halfW = 0.88f)
        }
        for (wx in floatArrayOf(-26.0f, -21.75f, -17.5f)) {
            mb.addMullionedWindowZ(whZ0 - 0.02f, -1f, qy + 4.85f * ls, qy + 6.65f * ls, wx, halfW = 0.90f)
            mb.addMullionedWindowZ(whZ1 + 0.02f, 1f, qy + 4.85f * ls, qy + 6.65f * ls, wx, halfW = 0.90f)
        }
        // Architectural Dark Slate Gable Roof (PALACE_MANSARD) + Heavy Bargeboards + Brick Chimney
        mb.addQuad(MatId.ROOF_SLATE, whX0 - 0.8f, qy + whH - 0.2f * ls, whZ0 - 0.8f, whX1 + 0.9f, qy + whH - 0.2f * ls, whZ0 - 0.8f, whX1 + 0.9f, qy + whPeak, whMidZ, whX0 - 0.8f, qy + whPeak, whMidZ, 0f, 0f, 3.2f, 2.2f, 0.84f, 0.88f, 0.94f, custom = CustomWorldMat.PALACE_MANSARD)
        mb.addQuad(MatId.ROOF_SLATE, whX1 + 0.9f, qy + whH - 0.2f * ls, whZ1 + 0.8f, whX0 - 0.8f, qy + whH - 0.2f * ls, whZ1 + 0.8f, whX0 - 0.8f, qy + whPeak, whMidZ, whX1 + 0.9f, qy + whPeak, whMidZ, 0f, 0f, 3.2f, 2.2f, 0.78f, 0.82f, 0.88f, custom = CustomWorldMat.PALACE_MANSARD)
        mb.addTri(MatId.WALL_BRICK, whX1, qy + whH, whZ0, whX1, qy + whH, whZ1, whX1, qy + whPeak, whMidZ, 0f, 0f, 2f, 0f, 1f, 1f, 0.94f, 0.86f, 0.82f, custom = CustomWorldMat.MARKET_BRICK)
        mb.addTri(MatId.WALL_BRICK, whX0, qy + whH, whZ1, whX0, qy + whH, whZ0, whX0, qy + whPeak, whMidZ, 0f, 0f, 2f, 0f, 1f, 1f, 0.88f, 0.80f, 0.76f, custom = CustomWorldMat.MARKET_BRICK)
        mb.addBeam(MatId.TIMBER_DARK, whX1 + 0.8f, qy + whH - 0.2f * ls, whZ0 - 0.8f, whX1 + 0.8f, qy + whPeak + 0.08f * ls, whMidZ, 0.18f, 0.36f, 0.26f, 0.18f)
        mb.addBeam(MatId.TIMBER_DARK, whX1 + 0.8f, qy + whH - 0.2f * ls, whZ1 + 0.8f, whX1 + 0.8f, qy + whPeak + 0.08f * ls, whMidZ, 0.18f, 0.36f, 0.26f, 0.18f)
        // Projecting River-Facing Oak Hoist Cathead Beam + Iron Pulley & Suspended Trade Crate!
        mb.addBeam(MatId.TIMBER_DARK, whX1 - 0.5f, qy + whPeak - 1.15f * ls, whMidZ, whX1 + 3.4f, qy + whPeak - 1.15f * ls, whMidZ, 0.24f, 0.56f, 0.44f, 0.32f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
        mb.addBox(MatId.TIMBER_DARK, whX1 + 2.62f, qy + whPeak - 1.85f * ls, whMidZ - 0.28f, whX1 + 3.18f, qy + whPeak - 1.25f * ls, whMidZ + 0.28f, 0.58f, 0.60f, 0.64f, custom = CustomWorldMat.SMELTER_IRON)
        mb.addBeam(MatId.CANVAS_COLOR, whX1 + 2.90f, qy + whPeak - 1.80f * ls, whMidZ, whX1 + 2.90f, qy + 4.55f * ls, whMidZ, 0.07f, 0.80f, 0.72f, 0.52f)
        mb.addCargoCrate(whX1 + 2.90f, qy + 3.05f * ls, whMidZ, 1.50f, 0.25f)
        mb.addShadowQuad((whX0 + whX1) * 0.5f, qy + 0.07f, whMidZ, 8.4f, 7.8f)

        // =========================================================================
        // 4. ICONIC STRIPED COASTAL STONE HARBOR LIGHTHOUSE ON GRANITE BASTION & KEEPER'S COTTAGE
        // =========================================================================
        val lhX = 2.2f; val lhZ = -24.5f
        // Battered Octagonal Granite Breakwater Bastion rising from deep riverbed + Parapet Coping!
        mb.addCylinder(MatId.STONE_LIGHT, lhX, bedFloorY, lhZ, 7.4f, 6.2f, qy + 0.55f * ls, 8, 0.86f, 0.84f, 0.80f, custom = CustomWorldMat.SHIPYARD_GRANITE_QUAY)
        mb.addCylinder(MatId.STONE_LIGHT, lhX, qy + 0.45f * ls, lhZ, 6.45f, 6.35f, qy + 0.92f * ls, 8, 0.92f, 0.90f, 0.86f, custom = CustomWorldMat.SHIPYARD_GRANITE_QUAY)
        // Stepped Dressed-Stone Lighthouse Base Drum + Arched Oak Entry Portal!
        mb.addCylinder(MatId.STONE_LIGHT, lhX, qy + 0.85f * ls, lhZ, 4.65f, 4.10f, qy + 3.05f * ls, 12, 0.94f, 0.92f, 0.88f, custom = CustomWorldMat.HARBOR_LIGHTHOUSE_STONE)
        mb.addBox(MatId.TIMBER_BARN, lhX - 4.45f, qy + 0.88f * ls, lhZ - 0.95f, lhX - 3.70f, qy + 3.15f * ls, lhZ + 0.95f, 0.68f, 0.54f, 0.38f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
        mb.addBox(MatId.STONE_LIGHT, lhX - 4.65f, qy + 3.05f * ls, lhZ - 1.25f, lhX - 3.55f, qy + 3.55f * ls, lhZ + 1.25f, 0.96f, 0.94f, 0.90f, custom = CustomWorldMat.HARBOR_LIGHTHOUSE_STONE)

        // 5 Alternating Dressed Coastal Limestone (White) & Maritime Warning Crimson-Red Tapered Bands!
        val bandH = 3.35f * ls
        val bandIsRed = booleanArrayOf(false, true, false, true, false)
        var curY = qy + 3.05f * ls
        for (bi in bandIsRed.indices) {
            val r0 = 3.85f - bi * 0.27f
            val r1 = 3.85f - (bi + 1) * 0.27f
            val isRed = bandIsRed[bi]
            val customMat = if (isRed) CustomWorldMat.MARKET_BRICK else CustomWorldMat.HARBOR_LIGHTHOUSE_STONE
            val cr = if (isRed) 0.94f else 0.98f
            val cg = if (isRed) 0.28f else 0.96f
            val cb = if (isRed) 0.26f else 0.93f
            mb.addCylinder(MatId.STONE_LIGHT, lhX, curY, lhZ, r0, r1, curY + bandH, 12, cr, cg, cb, capTop = (bi == bandIsRed.lastIndex), custom = customMat)
            // Recessed spiral-staircase glowing slit window on alternating faces!
            val winAng = bi * 1.15f + 0.4f
            val wxL = lhX + cos(winAng) * ((r0 + r1) * 0.5f + 0.04f)
            val wzL = lhZ + sin(winAng) * ((r0 + r1) * 0.5f + 0.04f)
            mb.addBox(MatId.CANVAS_COLOR, wxL - 0.22f, curY + bandH * 0.30f, wzL - 0.22f, wxL + 0.22f, curY + bandH * 0.72f, wzL + 0.22f, 1.0f, 0.88f, 0.48f)
            curY += bandH
        }

        // Corbelled Stone Observation Gallery Deck + Ornate Wrought-Iron Perimeter Railing!
        mb.addCylinder(MatId.STONE_LIGHT, lhX, curY - 0.45f * ls, lhZ, 2.55f, 3.25f, curY + 0.22f * ls, 12, 0.92f, 0.90f, 0.86f, custom = CustomWorldMat.SHIPYARD_GRANITE_QUAY)
        mb.addCylinder(MatId.STONE_LIGHT, lhX, curY + 0.20f * ls, lhZ, 3.30f, 3.30f, curY + 0.72f * ls, 12, 0.94f, 0.92f, 0.88f, custom = CustomWorldMat.HARBOR_LIGHTHOUSE_STONE)
        val railY = curY + 1.65f * ls
        val railSegs = 12
        for (ri in 0 until railSegs) {
            val a0 = (ri.toFloat() / railSegs) * TWO_PI; val a1 = ((ri + 1f) / railSegs) * TWO_PI
            val x0 = lhX + cos(a0) * 3.12f; val z0 = lhZ + sin(a0) * 3.12f
            val x1 = lhX + cos(a1) * 3.12f; val z1 = lhZ + sin(a1) * 3.12f
            mb.addCylinder(MatId.TIMBER_DARK, x0, curY + 0.70f * ls, z0, 0.08f, 0.07f, railY, 6, 0.54f, 0.56f, 0.60f, custom = CustomWorldMat.SMELTER_IRON)
            mb.addBeam(MatId.TIMBER_DARK, x0, railY, z0, x1, railY, z1, 0.07f, 0.56f, 0.58f, 0.62f, custom = CustomWorldMat.SMELTER_IRON)
        }
        // Glass & Wrought-Iron Fresnel Beacon Lantern Room + Ribbed Verdigris Copper Dome + Copper Ventilator Ball!
        val lanBotY = curY + 0.72f * ls; val lanTopY = curY + 3.85f * ls
        mb.addCylinder(MatId.CANVAS_COLOR, lhX, lanBotY, lhZ, 2.08f, 2.08f, lanTopY, 12, 1.0f, 0.93f, 0.56f)
        for (mi in 0 until 8) {
            val a = (mi / 8f) * TWO_PI
            mb.addCylinder(MatId.TIMBER_DARK, lhX + cos(a) * 2.16f, lanBotY, lhZ + sin(a) * 2.16f, 0.09f, 0.09f, lanTopY, 6, 0.52f, 0.54f, 0.58f, custom = CustomWorldMat.SMELTER_IRON)
        }
        mb.addCylinder(MatId.ROOF_COPPER, lhX, lanTopY, lhZ, 2.68f, 1.55f, lanTopY + 1.55f * ls, 10, 0.94f, 0.98f, 0.96f, capTop = false, custom = CustomWorldMat.HARBOR_VERDIGRIS_COPPER)
        mb.addCylinder(MatId.ROOF_COPPER, lhX, lanTopY + 1.55f * ls, lhZ, 1.55f, 0.24f, lanTopY + 3.25f * ls, 10, 0.96f, 1.0f, 0.98f, custom = CustomWorldMat.HARBOR_VERDIGRIS_COPPER)
        // Hammered Copper Ventilator Ball + Gilded Lightning Rod Spire
        mb.addCylinder(MatId.TIMBER_DARK, lhX, lanTopY + 3.20f * ls, lhZ, 0.42f, 0.42f, lanTopY + 3.82f * ls, 8, 0.96f, 0.74f, 0.54f, custom = CustomWorldMat.WINERY_COPPER_STILL)
        mb.addCylinder(MatId.TIMBER_BARN, lhX, lanTopY + 3.78f * ls, lhZ, 0.12f, 0.04f, lanTopY + 5.55f * ls, 6, 0.98f, 0.84f, 0.38f, custom = CustomWorldMat.PALACE_GOLD)

        // Lighthouse Keeper's Coastal Stone Cottage right behind the lighthouse (x: -18.5..-10.5, z: -28.0..-20.5)
        mb.addBox(MatId.STONE_LIGHT, -18.7f, qy, -28.2f, -10.3f, qy + 0.75f * ls, -20.3f, 0.88f, 0.86f, 0.82f, custom = CustomWorldMat.SHIPYARD_GRANITE_QUAY)
        mb.addBox(MatId.WALL_CREAM, -18.5f, qy + 0.70f * ls, -28.0f, -10.5f, qy + 4.55f * ls, -20.5f, 0.96f, 0.94f, 0.88f, custom = CustomWorldMat.HARBOR_LIGHTHOUSE_STONE)
        mb.addBox(MatId.TIMBER_BARN, -10.55f, qy + 0.70f * ls, -25.15f, -10.35f, qy + 3.15f * ls, -23.35f, 0.70f, 0.56f, 0.40f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
        mb.addMullionedWindowZ(-20.48f, 1f, qy + 1.55f * ls, qy + 3.35f * ls, -16.2f, halfW = 0.85f)
        mb.addMullionedWindowZ(-20.48f, 1f, qy + 1.55f * ls, qy + 3.35f * ls, -12.8f, halfW = 0.85f)
        mb.addQuad(MatId.ROOF_TERRACOTTA, -19.2f, qy + 4.45f * ls, -28.6f, -9.8f, qy + 4.45f * ls, -28.6f, -9.8f, qy + 7.55f * ls, -24.25f, -19.2f, qy + 7.55f * ls, -24.25f, 0f, 0f, 2.4f, 1.8f, 0.94f, 0.84f, 0.76f, custom = CustomWorldMat.VINEYARD_TERRACOTTA_TILE)
        mb.addQuad(MatId.ROOF_TERRACOTTA, -9.8f, qy + 4.45f * ls, -19.9f, -19.2f, qy + 4.45f * ls, -19.9f, -19.2f, qy + 7.55f * ls, -24.25f, -9.8f, qy + 7.55f * ls, -24.25f, 0f, 0f, 2.4f, 1.8f, 0.88f, 0.78f, 0.70f, custom = CustomWorldMat.VINEYARD_TERRACOTTA_TILE)
        mb.addTri(MatId.WALL_CREAM, -10.5f, qy + 4.55f * ls, -28.0f, -10.5f, qy + 4.55f * ls, -20.5f, -10.5f, qy + 7.55f * ls, -24.25f, 0f, 0f, 2f, 0f, 1f, 1f, 0.96f, 0.94f, 0.88f, custom = CustomWorldMat.HARBOR_LIGHTHOUSE_STONE)
        mb.addTri(MatId.WALL_CREAM, -18.5f, qy + 4.55f * ls, -20.5f, -18.5f, qy + 4.55f * ls, -28.0f, -18.5f, qy + 7.55f * ls, -24.25f, 0f, 0f, 2f, 0f, 1f, 1f, 0.90f, 0.88f, 0.82f, custom = CustomWorldMat.HARBOR_LIGHTHOUSE_STONE)
        // Brick cottage chimney
        mb.addBox(MatId.WALL_BRICK, -17.2f, qy + 6.4f * ls, -26.5f, -15.8f, qy + 9.2f * ls, -25.1f, 0.92f, 0.82f, 0.76f, custom = CustomWorldMat.MARKET_BRICK)

        // =========================================================================
        // 5. THREE HEAVY OAK-PLANKED TIMBER RIVER PIERS / JETTIES!
        // =========================================================================
        val pierZs = floatArrayOf(-16.5f, 0.0f, 17.5f)
        val pierLengths = floatArrayOf(33.5f, 38.5f, 33.5f)
        val pierHalfWs = floatArrayOf(3.45f, 4.25f, 3.45f)
        for (pi in pierZs.indices) {
            mb.addHarborPier(pierZs[pi], pierLengths[pi], pierHalfWs[pi], qy, pierY, wy, bedFloorY)
        }

        // =========================================================================
        // 6. TWO PIVOTING HARBOR TREADWHEEL CARGO CRANES & QUAYSIDE MARITIME TRADE CARGO!
        // =========================================================================
        mb.addHarborCargoCrane(-5.2f, qy + 0.06f, -9.8f, 0.18f)
        mb.addHarborCargoCrane(-5.2f, qy + 0.06f, 10.6f, -0.22f)

        // Rich quayside cargo stacks: iron-bound crates, hooped oak wine barrels & linen-tarped spice/cotton bales!
        mb.addCargoCrate(-10.8f, qy + 0.06f, 16.5f, 1.85f, 0.12f)
        mb.addCargoCrate(-8.6f, qy + 0.06f, 18.2f, 1.65f, -0.28f)
        mb.addCargoCrate(-10.4f, qy + 0.06f + 1.85f * ls, 17.0f, 1.45f, 0.45f)
        mb.addBarrel(-8.2f, qy + 0.06f, 21.5f)
        mb.addBarrel(-9.4f, qy + 0.06f, 22.4f)
        mb.addBarrel(-7.2f, qy + 0.06f, 22.8f)

        // Linen-tarped spice & cotton cargo pyramid north of Customs House + timber awning canopy!
        mb.addBox(MatId.CANVAS_COLOR, -12.6f, qy + 0.06f, -17.6f, -8.2f, qy + 2.05f * ls, -13.4f, 0.96f, 0.93f, 0.85f, custom = CustomWorldMat.SHIPYARD_SAILCLOTH)
        mb.addBox(MatId.CANVAS_COLOR, -12.0f, qy + 2.02f * ls, -17.0f, -8.8f, qy + 2.85f * ls, -14.0f, 0.98f, 0.95f, 0.88f, custom = CustomWorldMat.SHIPYARD_SAILCLOTH)
        mb.addCargoCrate(-10.5f, qy + 0.06f, -12.2f, 1.55f, 0.35f)
        mb.addBarrel(-8.4f, qy + 0.06f, -12.4f)

        // =========================================================================
        // 7. TWO MUSEUM-GRADE ANNO 1800 MULTI-MASTED SAILING MERCHANT SHIPS MOORED AT THE PIERS!
        // =========================================================================
        // Ship 1: Grand 3-Masted East Indiaman Clipper moored in the northern basin (between Pier 1 & Pier 2)
        mb.addSailingMerchantShip(
            cx = 20.5f, waterY = wy, cz = -8.4f,
            length = 26.5f, beam = 6.3f,
            mastCount = 3, facingZ = 1f,
            hullR = 0.88f, hullG = 0.74f, hullB = 0.58f,
            bannerR = 0.92f, bannerG = 0.22f, bannerB = 0.22f,
            moorPierZ = 0.0f, pierY = pierY
        )
        // Ship 2: 2-Masted Royal Trading Brigantine moored in the southern basin (between Pier 2 & Pier 3)
        mb.addSailingMerchantShip(
            cx = 22.0f, waterY = wy, cz = 9.0f,
            length = 22.0f, beam = 5.6f,
            mastCount = 2, facingZ = -1f,
            hullR = 0.78f, hullG = 0.66f, hullB = 0.52f,
            bannerR = 0.20f, bannerG = 0.44f, bannerB = 0.86f,
            moorPierZ = 0.0f, pierY = pierY
        )

        return mb.build()
    }

    // =========================================================================
    // ANIMATED HARBOR CREW (SAILORS, DOCKWORKERS & HARBOR MASTER)
    // =========================================================================
    private class AnimMesh {
        var verts = FloatArray(1024 * VERTEX_FLOATS)
        var size = 0

        private fun ensure(add: Int) {
            if (size + add > verts.size) {
                var n = verts.size * 2
                while (n < size + add) n *= 2
                verts = verts.copyOf(n)
            }
        }

        private fun pushV(x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float, bone: Int, lr: Float, lg: Float, lb: Float) {
            ensure(VERTEX_FLOATS)
            verts[size++] = x; verts[size++] = y; verts[size++] = z
            verts[size++] = nx; verts[size++] = ny; verts[size++] = nz
            verts[size++] = 0.5f; verts[size++] = 0.5f + bone * 10f
            verts[size++] = lr; verts[size++] = lg; verts[size++] = lb
        }

        fun quad(ax: Float, ay: Float, az: Float, bx: Float, by: Float, bz: Float, cx: Float, cy: Float, cz: Float, dx: Float, dy: Float, dz: Float, bone: Int, sr: Float, sg: Float, sb: Float) {
            val e1x = bx - ax; val e1y = by - ay; val e1z = bz - az
            val e2x = cx - ax; val e2y = cy - ay; val e2z = cz - az
            var nx = e1y * e2z - e1z * e2y; var ny = e1z * e2x - e1x * e2z; var nz = e1x * e2y - e1y * e2x
            val len = max(1e-5f, sqrt(nx * nx + ny * ny + nz * nz))
            nx /= len; ny /= len; nz /= len
            val lr = lin(sr); val lg = lin(sg); val lb = lin(sb)
            pushV(ax, ay, az, nx, ny, nz, bone, lr, lg, lb)
            pushV(bx, by, bz, nx, ny, nz, bone, lr, lg, lb)
            pushV(cx, cy, cz, nx, ny, nz, bone, lr, lg, lb)
            pushV(ax, ay, az, nx, ny, nz, bone, lr, lg, lb)
            pushV(cx, cy, cz, nx, ny, nz, bone, lr, lg, lb)
            pushV(dx, dy, dz, nx, ny, nz, bone, lr, lg, lb)
        }

        fun box(x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float, bone: Int, sr: Float, sg: Float, sb: Float) {
            quad(x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, bone, sr, sg, sb)
            quad(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, bone, sr * 0.94f, sg * 0.94f, sb * 0.94f)
            quad(x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, bone, sr * 0.88f, sg * 0.88f, sb * 0.88f)
            quad(x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, bone, sr * 0.91f, sg * 0.91f, sb * 0.91f)
            quad(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, bone, sr * 0.86f, sg * 0.86f, sb * 0.86f)
        }

        fun sphere(cx: Float, cy: Float, cz: Float, rx: Float, ry: Float, rz: Float, rings: Int, segs: Int, bone: Int, sr: Float, sg: Float, sb: Float) {
            for (r in 0 until rings) {
                val p0 = (r.toFloat() / rings) * PI.toFloat()
                val p1 = ((r + 1).toFloat() / rings) * PI.toFloat()
                val sp0 = sin(p0); val cp0 = cos(p0); val sp1 = sin(p1); val cp1 = cos(p1)
                for (s in 0 until segs) {
                    val t0 = (s.toFloat() / segs) * TWO_PI
                    val t1 = ((s + 1).toFloat() / segs) * TWO_PI
                    val ct0 = cos(t0); val st0 = sin(t0); val ct1 = cos(t1); val st1 = sin(t1)
                    quad(
                        cx + rx * sp0 * ct0, cy + ry * cp0, cz + rz * sp0 * st0,
                        cx + rx * sp1 * ct0, cy + ry * cp1, cz + rz * sp1 * st0,
                        cx + rx * sp1 * ct1, cy + ry * cp1, cz + rz * sp1 * st1,
                        cx + rx * sp0 * ct1, cy + ry * cp0, cz + rz * sp0 * st1,
                        bone, sr, sg, sb
                    )
                }
            }
        }

        fun toArray(): FloatArray = verts.copyOf(size)
    }

    fun buildHarborWorkerUnitMesh(): HarborWorkerUnitMesh {
        val body = AnimMesh()
        val coat = AnimMesh()
        val metal = AnimMesh()
        val skinR = 0.91f; val skinG = 0.74f; val skinB = 0.62f

        // Legs & heavy leather sea boots (Bone 0)
        for (side in floatArrayOf(-0.11f, 0.11f)) {
            body.box(side - 0.08f, 0.0f, -0.09f, side + 0.08f, 0.34f, 0.13f, 0, 0.18f, 0.14f, 0.12f)
            body.box(side - 0.085f, 0.32f, -0.085f, side + 0.085f, 0.88f, 0.085f, 0, 0.20f, 0.24f, 0.34f)
        }
        // Sailor Pea Coat / Dockworker Tunic (coatVerts — tinted per actor)
        coat.box(-0.22f, 0.84f, -0.14f, 0.22f, 1.44f, 0.15f, 1, 0.95f, 0.95f, 0.95f)
        // Brass belt buckle & leather sash
        body.box(-0.23f, 0.86f, -0.15f, 0.23f, 0.96f, 0.16f, 1, 0.24f, 0.16f, 0.11f)
        metal.box(-0.05f, 0.87f, 0.15f, 0.05f, 0.95f, 0.18f, 1, 0.92f, 0.78f, 0.32f)
        // Head & Classic Sailor / Captain Cap
        body.sphere(0f, 1.60f, 0.01f, 0.095f, 0.112f, 0.104f, 5, 8, 1, skinR, skinG, skinB)
        body.sphere(0f, 1.70f, 0.0f, 0.115f, 0.055f, 0.122f, 4, 8, 1, 0.14f, 0.20f, 0.34f)
        body.box(-0.09f, 1.67f, 0.06f, 0.09f, 1.695f, 0.16f, 1, 0.10f, 0.12f, 0.16f)
        // Left & Right Arms (Bones 2 & 3)
        coat.box(0.21f, 0.94f, -0.06f, 0.33f, 1.42f, 0.08f, 2, 0.94f, 0.94f, 0.94f)
        body.sphere(0.27f, 0.89f, 0.02f, 0.045f, 0.055f, 0.045f, 4, 6, 2, skinR, skinG, skinB)
        coat.box(-0.33f, 0.94f, -0.06f, -0.21f, 1.42f, 0.08f, 3, 0.94f, 0.94f, 0.94f)
        body.sphere(-0.27f, 0.89f, 0.02f, 0.045f, 0.055f, 0.045f, 4, 6, 3, skinR, skinG, skinB)
        // Coiled docking rope / iron cargo hook in right hand (Bone 3)
        metal.box(-0.30f, 0.72f, 0.02f, -0.24f, 0.88f, 0.14f, 3, 0.72f, 0.74f, 0.78f)

        return HarborWorkerUnitMesh(body.toArray(), coat.toArray(), metal.toArray())
    }

    fun buildHarborWorkerActors(): List<HarborWorkerActor> = listOf(
        // Harbor Master inspecting manifests right in front of the Customs House arcade
        HarborWorkerActor(HarborWorkerRole.HARBOR_MASTER, -11.8f, 0.0f, false, (PI * 0.5).toFloat(), 0.14f, 0.26f, 0.52f, 0.2f, 0),
        // Dock Loaders heaving crates near cranes, bonded warehouse & piers
        HarborWorkerActor(HarborWorkerRole.DOCK_LOADER, -8.5f, 15.8f, false, 0.6f, 0.78f, 0.44f, 0.24f, 0.9f, 0),
        HarborWorkerActor(HarborWorkerRole.DOCK_LOADER, -7.2f, -10.8f, false, 1.2f, 0.34f, 0.52f, 0.42f, 2.1f, 0),
        HarborWorkerActor(HarborWorkerRole.DOCK_LOADER, 13.0f, -16.2f, true, 0.1f, 0.82f, 0.68f, 0.36f, 1.4f, 0),
        HarborWorkerActor(HarborWorkerRole.DOCK_LOADER, 14.5f, 17.2f, true, -0.3f, 0.68f, 0.28f, 0.24f, 2.7f, 0),
        // Cargo Porters walking along the stone waterfront quay & out onto the central wooden pier!
        HarborWorkerActor(HarborWorkerRole.CARGO_PORTER, -6.5f, -4.0f, false, 0f, 0.26f, 0.44f, 0.68f, 0.0f, 0),
        HarborWorkerActor(HarborWorkerRole.CARGO_PORTER, -6.5f, 8.0f, false, 0f, 0.62f, 0.48f, 0.32f, 2.4f, 1),
        HarborWorkerActor(HarborWorkerRole.CARGO_PORTER, 16.0f, 0.0f, true, 0f, 0.86f, 0.84f, 0.78f, 1.1f, 2)
    )
}
