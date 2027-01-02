package com.example.anno3d

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class WorldShipyardData(
    val matChunks: List<WorldMatChunk>,
    val shadowVerts: FloatArray
)

data class ShipyardWorkerUnitMesh(
    val bodyVerts: FloatArray,
    val coatVerts: FloatArray,
    val metalVerts: FloatArray
)

enum class ShipyardWorkerRole {
    SHIPWRIGHT_HAMMER,
    PLANK_SAWYER,
    TIMBER_CARRIER
}

data class ShipyardWorkerActor(
    val role: ShipyardWorkerRole,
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

internal class ShipyardMeshBuilder(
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

    fun addCylinder(
        mat: MatId,
        cx: Float, y0: Float, cz: Float,
        rBot: Float, rTop: Float, y1: Float,
        segs: Int = 9,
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

    /**
     * Multi-segment 3D curved billowing stitched linen sail (double-sided so luminous from all angles,
     * animated with gentle river breeze flutter via SHIPYARD_SAILCLOTH!).
     */
    fun addCurvedSail(
        xTop: Float, yTop: Float,
        z0: Float, z1: Float,
        yBot: Float,
        bellyX: Float,
        dropForwardX: Float,
        segsZ: Int = 6,
        segsY: Int = 5,
        sr: Float = 0.99f, sg: Float = 0.96f, sb: Float = 0.90f
    ) {
        fun pt(fz: Float, fy: Float): FloatArray {
            val z = z0 + (z1 - z0) * fz
            val y = yTop + (yBot - yTop) * fy
            val archZ = sin(fz * PI.toFloat()).coerceAtLeast(0f).pow(0.75f)
            val archY = sin(fy * PI.toFloat()).coerceAtLeast(0f).pow(0.85f)
            val x = xTop + dropForwardX * fy + bellyX * archZ * archY
            return floatArrayOf(x, y, z)
        }
        for (iz in 0 until segsZ) {
            val fz0 = iz.toFloat() / segsZ
            val fz1 = (iz + 1f) / segsZ
            for (iy in 0 until segsY) {
                val fy0 = iy.toFloat() / segsY
                val fy1 = (iy + 1f) / segsY
                val p00 = pt(fz0, fy0); val p10 = pt(fz1, fy0)
                val p11 = pt(fz1, fy1); val p01 = pt(fz0, fy1)
                val shade = 0.93f + 0.07f * (1f - fy0)
                // Front face (+X)
                addQuad(
                    MatId.CANVAS_COLOR,
                    p00[0], p00[1], p00[2],
                    p10[0], p10[1], p10[2],
                    p11[0], p11[1], p11[2],
                    p01[0], p01[1], p01[2],
                    fz0 * 1.4f, fy0 * 1.2f, fz1 * 1.4f, fy1 * 1.2f,
                    sr * shade, sg * shade, sb * shade,
                    custom = CustomWorldMat.SHIPYARD_SAILCLOTH
                )
                // Back face (-X) for full 360-degree visibility
                addQuad(
                    MatId.CANVAS_COLOR,
                    p10[0], p10[1], p10[2],
                    p00[0], p00[1], p00[2],
                    p01[0], p01[1], p01[2],
                    p11[0], p11[1], p11[2],
                    fz1 * 1.4f, fy0 * 1.2f, fz0 * 1.4f, fy1 * 1.2f,
                    sr * shade * 0.92f, sg * shade * 0.92f, sb * shade * 0.92f,
                    custom = CustomWorldMat.SHIPYARD_SAILCLOTH
                )
            }
        }
    }

    /** Multi-pane recessed mullioned window with warm amber interior lantern glow & stone sill. */
    fun addMullionedWindowX(
        faceX: Float, outwardSign: Float,
        yBot: Float, yTop: Float,
        zCenter: Float, halfW: Float
    ) {
        val xOut = faceX + outwardSign * 0.14f
        val xGlow = faceX + outwardSign * 0.06f
        // Warm glowing amber glass pane
        addBox(MatId.CANVAS_COLOR, minOf(faceX, xGlow), yBot + 0.12f * ls, zCenter - halfW + 0.12f, maxOf(faceX, xGlow), yTop - 0.12f * ls, zCenter + halfW - 0.12f, 1.0f, 0.85f, 0.46f)
        // Dark timber outer jambs, lintel, & center cross-mullions
        val xm0 = minOf(faceX, xOut); val xm1 = maxOf(faceX, xOut)
        addBox(MatId.TIMBER_DARK, xm0, yBot, zCenter - halfW, xm1, yTop, zCenter - halfW + 0.14f, 0.34f, 0.24f, 0.16f)
        addBox(MatId.TIMBER_DARK, xm0, yBot, zCenter + halfW - 0.14f, xm1, yTop, zCenter + halfW, 0.34f, 0.24f, 0.16f)
        addBox(MatId.TIMBER_DARK, xm0, yTop - 0.16f * ls, zCenter - halfW - 0.10f, xm1 + outwardSign * 0.04f, yTop + 0.08f * ls, zCenter + halfW + 0.10f, 0.36f, 0.26f, 0.18f)
        addBox(MatId.TIMBER_DARK, xm0, yBot, zCenter - 0.05f, xm1, yTop, zCenter + 0.05f, 0.34f, 0.24f, 0.16f)
        val yMid = (yBot + yTop) * 0.5f
        addBox(MatId.TIMBER_DARK, xm0, yMid - 0.05f * ls, zCenter - halfW, xm1, yMid + 0.05f * ls, zCenter + halfW, 0.34f, 0.24f, 0.16f)
        // Dressed granite sill projecting slightly outward
        addBox(MatId.STONE_LIGHT, minOf(faceX, faceX + outwardSign * 0.24f), yBot - 0.14f * ls, zCenter - halfW - 0.14f, maxOf(faceX, faceX + outwardSign * 0.24f), yBot + 0.06f * ls, zCenter + halfW + 0.14f, 0.90f, 0.88f, 0.84f, custom = CustomWorldMat.SHIPYARD_GRANITE_QUAY)
    }

    fun addMullionedWindowZ(
        faceZ: Float, outwardSign: Float,
        yBot: Float, yTop: Float,
        xCenter: Float, halfW: Float
    ) {
        val zOut = faceZ + outwardSign * 0.14f
        val zGlow = faceZ + outwardSign * 0.06f
        addBox(MatId.CANVAS_COLOR, xCenter - halfW + 0.12f, yBot + 0.12f * ls, minOf(faceZ, zGlow), xCenter + halfW - 0.12f, yTop - 0.12f * ls, maxOf(faceZ, zGlow), 1.0f, 0.85f, 0.46f)
        val zm0 = minOf(faceZ, zOut); val zm1 = maxOf(faceZ, zOut)
        addBox(MatId.TIMBER_DARK, xCenter - halfW, yBot, zm0, xCenter - halfW + 0.14f, yTop, zm1, 0.34f, 0.24f, 0.16f)
        addBox(MatId.TIMBER_DARK, xCenter + halfW - 0.14f, yBot, zm0, xCenter + halfW, yTop, zm1, 0.34f, 0.24f, 0.16f)
        addBox(MatId.TIMBER_DARK, xCenter - halfW - 0.10f, yTop - 0.16f * ls, zm0, xCenter + halfW + 0.10f, yTop + 0.08f * ls, zm1, 0.36f, 0.26f, 0.18f)
        addBox(MatId.TIMBER_DARK, xCenter - 0.05f, yBot, zm0, xCenter + 0.05f, yTop, zm1, 0.34f, 0.24f, 0.16f)
        val yMid = (yBot + yTop) * 0.5f
        addBox(MatId.TIMBER_DARK, xCenter - halfW, yMid - 0.05f * ls, zm0, xCenter + halfW, yMid + 0.05f * ls, zm1, 0.34f, 0.24f, 0.16f)
        addBox(MatId.STONE_LIGHT, xCenter - halfW - 0.14f, yBot - 0.14f * ls, minOf(faceZ, faceZ + outwardSign * 0.24f), xCenter + halfW + 0.14f, yBot + 0.06f * ls, maxOf(faceZ, faceZ + outwardSign * 0.24f), 0.90f, 0.88f, 0.84f, custom = CustomWorldMat.SHIPYARD_GRANITE_QUAY)
    }

    /** Coiled stacked hemp hawser rope ring resting on quay/catwalk/pier. */
    fun addRopeCoil(cx: Float, y0: Float, cz: Float, outerR: Float = 0.55f, turns: Int = 3) {
        val segs = 10
        for (t in 0 until turns) {
            val r = outerR * (1f - t * 0.14f)
            val cy = y0 + (0.11f + t * 0.16f) * ls
            for (s in 0 until segs) {
                val a0 = (s.toFloat() / segs) * TWO_PI
                val a1 = ((s + 1f) / segs) * TWO_PI
                addBeam(
                    MatId.CANVAS_COLOR,
                    cx + cos(a0) * r, cy, cz + sin(a0) * r,
                    cx + cos(a1) * r, cy, cz + sin(a1) * r,
                    0.09f, 0.80f - t * 0.04f, 0.68f - t * 0.04f, 0.48f - t * 0.03f
                )
            }
        }
    }

    /** Hooped seasoned-oak tar/provision barrel using WINERY_OAK_STAVE + iron hoops. */
    fun addOakBarrel(cx: Float, y0: Float, cz: Float, r: Float = 0.42f, h: Float = 1.05f) {
        val bh = h * ls
        addCylinder(MatId.TIMBER_BARN, cx, y0, cz, r * 0.84f, r, y0 + bh * 0.5f, 8, 0.88f, 0.78f, 0.66f, capTop = false, custom = CustomWorldMat.WINERY_OAK_STAVE)
        addCylinder(MatId.TIMBER_BARN, cx, y0 + bh * 0.5f, cz, r, r * 0.84f, y0 + bh, 8, 0.88f, 0.78f, 0.66f, capTop = true, custom = CustomWorldMat.WINERY_OAK_STAVE)
        for (hf in floatArrayOf(0.22f, 0.78f)) {
            addCylinder(MatId.TIMBER_DARK, cx, y0 + bh * hf, cz, r * 0.96f, r * 0.96f, y0 + bh * (hf + 0.07f), 8, 0.54f, 0.56f, 0.60f, capTop = false, custom = CustomWorldMat.SMELTER_IRON)
        }
    }

    /** Spoked wooden maritime wheel (used for rope-walk twisters, crane winches & ship's helm). */
    fun addSpokedWheel(cx: Float, cy: Float, cz: Float, radius: Float, alongX: Boolean = true, spokes: Int = 6) {
        val segs = 12
        for (s in 0 until segs) {
            val a0 = (s.toFloat() / segs) * TWO_PI
            val a1 = ((s + 1f) / segs) * TWO_PI
            val r0a = cos(a0) * radius; val r0b = sin(a0) * radius * ls
            val r1a = cos(a1) * radius; val r1b = sin(a1) * radius * ls
            if (alongX) {
                addBeam(MatId.TIMBER_DARK, cx + r0a, cy + r0b, cz, cx + r1a, cy + r1b, cz, 0.06f, 0.58f, 0.44f, 0.28f)
            } else {
                addBeam(MatId.TIMBER_DARK, cx, cy + r0b, cz + r0a, cx, cy + r1b, cz + r1a, 0.06f, 0.58f, 0.44f, 0.28f)
            }
        }
        for (k in 0 until spokes) {
            val a = (k.toFloat() / spokes) * TWO_PI
            val ra = cos(a) * radius * 1.15f; val rb = sin(a) * radius * 1.15f * ls
            if (alongX) {
                addBeam(MatId.TIMBER_BARN, cx, cy, cz, cx + ra, cy + rb, cz, 0.045f, 0.78f, 0.60f, 0.36f)
            } else {
                addBeam(MatId.TIMBER_BARN, cx, cy, cz, cx, cy + rb, cz + ra, 0.045f, 0.78f, 0.60f, 0.36f)
            }
        }
    }

    /** Heavy Octagonal Oak Capstan Windlass with radiating capstan bars & iron ratchet base. */
    fun addCapstanWindlass(cx: Float, y0: Float, cz: Float, scale: Float = 1.0f) {
        val r = 0.52f * scale
        val h = 1.38f * scale * ls
        addCylinder(MatId.STONE_LIGHT, cx, y0, cz, r * 1.35f, r * 1.25f, y0 + 0.16f * ls, 8, 0.64f, 0.66f, 0.70f, custom = CustomWorldMat.SMELTER_IRON)
        addCylinder(MatId.TIMBER_BARN, cx, y0 + 0.14f * ls, cz, r * 1.02f, r * 0.78f, y0 + h * 0.60f, 8, 0.84f, 0.72f, 0.56f, capTop = false, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
        addCylinder(MatId.TIMBER_BARN, cx, y0 + h * 0.60f, cz, r * 0.78f, r * 1.12f, y0 + h, 8, 0.88f, 0.76f, 0.58f, capTop = true, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
        addCylinder(MatId.TIMBER_DARK, cx, y0 + h, cz, r * 0.45f, r * 0.30f, y0 + h + 0.14f * ls, 8, 0.96f, 0.82f, 0.36f, custom = CustomWorldMat.PALACE_GOLD)
        // 4 radiating oak capstan turn-bars
        for (bi in 0 until 4) {
            val a = bi * (PI.toFloat() * 0.5f) + 0.35f
            addBeam(
                MatId.TIMBER_BARN,
                cx, y0 + h * 0.84f, cz,
                cx + cos(a) * (1.75f * scale), y0 + h * 0.84f, cz + sin(a) * (1.75f * scale),
                0.08f * scale, 0.82f, 0.64f, 0.40f
            )
        }
    }

    /** Wrought-iron naval harbor lantern post with stone plinth, warm glowing lantern cage & copper cap. */
    fun addLanternPost(cx: Float, y0: Float, cz: Float, postH: Float = 3.8f, armDirX: Float = 0f, armDirZ: Float = 0f) {
        val h = postH * ls
        addCylinder(MatId.STONE_LIGHT, cx, y0, cz, 0.34f, 0.24f, y0 + 0.55f * ls, 8, 0.86f, 0.84f, 0.80f, custom = CustomWorldMat.SHIPYARD_GRANITE_QUAY)
        addCylinder(MatId.TIMBER_DARK, cx, y0 + 0.50f * ls, cz, 0.13f, 0.08f, y0 + h, 7, 0.56f, 0.58f, 0.62f, custom = CustomWorldMat.SMELTER_IRON)
        val lx = cx + armDirX * 0.72f
        val lz = cz + armDirZ * 0.72f
        if (abs(armDirX) > 0.01f || abs(armDirZ) > 0.01f) {
            addBeam(MatId.TIMBER_DARK, cx, y0 + h, cz, lx, y0 + h + 0.10f * ls, lz, 0.06f, 0.56f, 0.58f, 0.62f, custom = CustomWorldMat.SMELTER_IRON)
            addBeam(MatId.TIMBER_DARK, cx, y0 + h - 0.55f * ls, cz, lx * 0.7f + cx * 0.3f, y0 + h + 0.04f * ls, lz * 0.7f + cz * 0.3f, 0.045f, 0.56f, 0.58f, 0.62f, custom = CustomWorldMat.SMELTER_IRON)
        }
        val ly = y0 + h - if (abs(armDirX) > 0.01f || abs(armDirZ) > 0.01f) 0.52f * ls else 0.0f
        addCylinder(MatId.CANVAS_COLOR, lx, ly, lz, 0.20f, 0.26f, ly + 0.58f * ls, 6, 1.0f, 0.90f, 0.50f)
        addCylinder(MatId.TIMBER_DARK, lx, ly + 0.58f * ls, lz, 0.32f, 0.05f, ly + 0.90f * ls, 6, 0.96f, 0.74f, 0.54f, custom = CustomWorldMat.WINERY_COPPER_STILL)
    }

    /** Seasoned oak timber log stack resting on transverse ground skids. */
    fun addTimberLogStack(cx: Float, y0: Float, cz: Float, len: Float, rows: Int) {
        val r = 0.40f
        // Ground timber skids underneath the log pile
        for (sx in floatArrayOf(cx - len * 0.34f, cx + len * 0.34f)) {
            addBox(MatId.TIMBER_DARK, sx - 0.25f, y0, cz - (rows + 2) * r * 1.1f, sx + 0.25f, y0 + 0.24f * ls, cz + (rows + 2) * r * 1.1f, 0.48f, 0.36f, 0.24f)
        }
        for (row in 0 until rows) {
            val count = rows + 2 - row
            val ly = y0 + (0.24f + r * 0.95f + row * r * 1.62f) * ls
            for (i in 0 until count) {
                val lz = cz + (i - (count - 1) * 0.5f) * (r * 2.06f)
                addBeam(MatId.TIMBER_BARN, cx - len * 0.5f, ly, lz, cx + len * 0.5f, ly, lz, r, 0.86f, 0.74f, 0.58f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
                // Pale fresh-sawn heartwood end caps on both log ends
                addBox(MatId.TIMBER_BARN, cx - len * 0.5f - 0.05f, ly - r * 0.72f * ls, lz - r * 0.72f, cx - len * 0.5f + 0.04f, ly + r * 0.72f * ls, lz + r * 0.72f, 0.94f, 0.82f, 0.58f)
                addBox(MatId.TIMBER_BARN, cx + len * 0.5f - 0.04f, ly - r * 0.72f * ls, lz - r * 0.72f, cx + len * 0.5f + 0.05f, ly + r * 0.72f * ls, lz + r * 0.72f, 0.94f, 0.82f, 0.58f)
            }
        }
    }

    /** Ultra-detailed Cast-Iron Naval Anchor with curved crown arms, spade flukes, banded oak stock & coiled chain! */
    fun addNavalAnchor(cx: Float, y0: Float, cz: Float) {
        val y = y0 + 0.22f * ls
        // Heavy tapered iron shank
        addBeam(MatId.TIMBER_DARK, cx - 1.65f, y, cz, cx + 1.65f, y, cz, 0.17f, 0.56f, 0.58f, 0.62f, custom = CustomWorldMat.SMELTER_IRON)
        // Iron-banded heavy oak cross-stock
        addBeam(MatId.TIMBER_BARN, cx - 1.38f, y + 0.04f * ls, cz - 1.25f, cx - 1.38f, y + 0.04f * ls, cz + 1.25f, 0.16f, 0.80f, 0.68f, 0.52f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
        for (szOff in floatArrayOf(-0.85f, 0.85f)) {
            addBox(MatId.TIMBER_DARK, cx - 1.56f, y - 0.14f * ls, cz + szOff - 0.08f, cx - 1.20f, y + 0.22f * ls, cz + szOff + 0.08f, 0.58f, 0.60f, 0.64f, custom = CustomWorldMat.SMELTER_IRON)
        }
        // Forged top iron shackle ring
        val ringX = cx - 1.92f
        for (s in 0 until 8) {
            val a0 = (s / 8f) * TWO_PI; val a1 = ((s + 1f) / 8f) * TWO_PI
            addBeam(MatId.TIMBER_DARK, ringX + cos(a0) * 0.34f, y, cz + sin(a0) * 0.34f, ringX + cos(a1) * 0.34f, y, cz + sin(a1) * 0.34f, 0.07f, 0.60f, 0.62f, 0.66f, custom = CustomWorldMat.SMELTER_IRON)
        }
        // Curved semicircular crown arms + triangular spade flukes/palms
        for (side in floatArrayOf(-1f, 1f)) {
            addBeam(MatId.TIMBER_DARK, cx + 1.65f, y, cz, cx + 1.35f, y, cz + side * 0.92f, 0.16f, 0.56f, 0.58f, 0.62f, custom = CustomWorldMat.SMELTER_IRON)
            addBeam(MatId.TIMBER_DARK, cx + 1.35f, y, cz + side * 0.92f, cx + 0.55f, y, cz + side * 1.48f, 0.15f, 0.56f, 0.58f, 0.62f, custom = CustomWorldMat.SMELTER_IRON)
            // Broad triangular spade fluke palm
            addTri(
                MatId.TIMBER_DARK,
                cx + 0.15f, y + 0.12f * ls, cz + side * 1.68f,
                cx + 0.95f, y + 0.12f * ls, cz + side * 1.05f,
                cx + 0.72f, y + 0.12f * ls, cz + side * 1.65f,
                0f, 0f, 1f, 0f, 0.5f, 1f,
                0.62f, 0.64f, 0.68f,
                custom = CustomWorldMat.SMELTER_IRON
            )
        }
        // Coiled heavy iron anchor chain beside the shank
        for (c in 0 until 6) {
            val ang = c * 0.95f
            val lx = cx - 0.15f + cos(ang) * 0.65f
            val lz = cz + 1.65f + sin(ang) * 0.48f
            addBox(MatId.TIMBER_DARK, lx - 0.20f, y0 + 0.02f, lz - 0.14f, lx + 0.20f, y0 + 0.22f * ls, lz + 0.14f, 0.50f, 0.52f, 0.56f, custom = CustomWorldMat.SMELTER_IRON)
        }
    }

    /** Gleaming Bronze/Brass Naval Cannon mounted on a stepped oak ship-gun carriage with wooden truck wheels. */
    fun addNavalCannon(cx: Float, y0: Float, cz: Float, dirX: Float = 1f, dirZ: Float = 0f, scale: Float = 1.0f) {
        val len = 2.0f * scale
        // Stepped oak gun carriage
        addBox(MatId.TIMBER_BARN, cx - 0.75f * scale, y0 + 0.22f * ls, cz - 0.42f * scale, cx + 0.75f * scale, y0 + 0.72f * ls, cz + 0.42f * scale, 0.84f, 0.70f, 0.54f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
        // 4 Wooden truck wheels
        for (wxOff in floatArrayOf(-0.52f * scale, 0.52f * scale)) {
            for (wzOff in floatArrayOf(-0.48f * scale, 0.48f * scale)) {
                addBox(MatId.TIMBER_DARK, cx + wxOff - 0.22f * scale, y0, cz + wzOff - 0.10f * scale, cx + wxOff + 0.22f * scale, y0 + 0.44f * ls, cz + wzOff + 0.10f * scale, 0.42f, 0.30f, 0.20f)
            }
        }
        // Tapered gleaming bronze/copper cannon barrel + cascabel knob
        addBeam(
            MatId.TIMBER_DARK,
            cx - dirX * (len * 0.42f), y0 + 0.84f * ls, cz - dirZ * (len * 0.42f),
            cx + dirX * (len * 0.58f), y0 + 0.90f * ls, cz + dirZ * (len * 0.58f),
            0.22f * scale, 0.96f, 0.76f, 0.46f,
            custom = CustomWorldMat.WINERY_COPPER_STILL
        )
        addBox(
            MatId.TIMBER_DARK,
            cx - dirX * (len * 0.52f) - 0.16f, y0 + 0.74f * ls, cz - dirZ * (len * 0.52f) - 0.16f,
            cx - dirX * (len * 0.52f) + 0.16f, y0 + 0.98f * ls, cz - dirZ * (len * 0.52f) + 0.16f,
            0.98f, 0.84f, 0.38f,
            custom = CustomWorldMat.PALACE_GOLD
        )
    }

    /** Rotating Timber Wharf Jib-Crane swinging a maritime supply crate over the pier edge! */
    fun addWharfJibCrane(cx: Float, y0: Float, cz: Float, swingDirX: Float, swingDirZ: Float) {
        val mastH = 7.4f * ls
        // Granite crane pedestal + iron turntable collar
        addCylinder(MatId.STONE_LIGHT, cx, y0, cz, 1.15f, 0.95f, y0 + 0.85f * ls, 8, 0.86f, 0.84f, 0.80f, custom = CustomWorldMat.SHIPYARD_GRANITE_QUAY)
        addCylinder(MatId.TIMBER_DARK, cx, y0 + 0.82f * ls, cz, 0.78f, 0.78f, y0 + 1.05f * ls, 8, 0.58f, 0.60f, 0.64f, custom = CustomWorldMat.SMELTER_IRON)
        // Heavy vertical oak kingpost + angled bracing struts
        addCylinder(MatId.TIMBER_DARK, cx, y0 + 0.85f * ls, cz, 0.32f, 0.26f, y0 + mastH, 8, 0.68f, 0.56f, 0.42f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
        val boomTipX = cx + swingDirX * 5.6f
        val boomTipZ = cz + swingDirZ * 5.6f
        val boomTipY = y0 + mastH + 1.85f * ls
        addBeam(MatId.TIMBER_BARN, cx, y0 + 1.65f * ls, cz, boomTipX, boomTipY, boomTipZ, 0.22f, 0.82f, 0.68f, 0.52f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
        addBeam(MatId.TIMBER_DARK, cx, y0 + mastH - 0.35f * ls, cz, boomTipX, boomTipY, boomTipZ, 0.14f, 0.58f, 0.46f, 0.34f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
        // Spoked hoist wheel + hanging rope + slung wooden cargo crate!
        addSpokedWheel(cx - swingDirZ * 0.52f, y0 + 2.35f * ls, cz + swingDirX * 0.52f, radius = 0.82f, alongX = abs(swingDirZ) > 0.5f, spokes = 6)
        val crateY = y0 + 3.2f * ls
        addBeam(MatId.CANVAS_COLOR, boomTipX, boomTipY - 0.1f * ls, boomTipZ, boomTipX, crateY + 1.15f * ls, boomTipZ, 0.06f, 0.80f, 0.70f, 0.52f)
        addBox(MatId.TIMBER_BARN, boomTipX - 0.78f, crateY, boomTipZ - 0.78f, boomTipX + 0.78f, crateY + 1.15f * ls, boomTipZ + 0.78f, 0.88f, 0.74f, 0.54f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
    }

    fun build(): WorldShipyardData {
        for (b in buckets.values) flush(b)
        return WorldShipyardData(completed, shadowVerts.copyOf(shadowSize))
    }
}

/**
 * Ultra-Precision Anno 1800 Imperial Sailing Shipyard & Slipway Dock ("아노 조선소")
 * Positioned alongside the Grand Harbor on the western riverbank of the southbound eastern river.
 */
object WorldShipyardBuilder {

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

    fun buildShipyard(): WorldShipyardData {
        val pose = WorldGeography.shipyardSite
        val ls = WorldGeography.OUTER_LANDMARK_SCALE
        val mb = ShipyardMeshBuilder(pose)

        val wy = pose.waterY
        val qy = pose.quayY
        val pierY = wy + 1.38f
        val bedFloorY = wy - 12.5f

        // =========================================================================
        // 1. MONUMENTAL NAVAL GRANITE QUAY, COBBLESTONE YARD & ADMIRALTY GATEHOUSE
        // =========================================================================
        mb.addBox(MatId.STONE_LIGHT, -38.5f, bedFloorY, -33.0f, 0.4f, qy, 33.0f, 0.88f, 0.86f, 0.82f, uTile = 0.14f, custom = CustomWorldMat.SHIPYARD_GRANITE_QUAY)
        // Dressed cobblestone yard pavement inset across the fabrication yard
        mb.addBox(MatId.STONE_LIGHT, -36.8f, qy - 0.04f, -31.2f, -1.6f, qy + 0.06f, 31.2f, 0.86f, 0.84f, 0.80f, uTile = 0.20f, custom = CustomWorldMat.MARKET_COBBLESTONE)
        // Bevelled overhanging granite seawall coping stones + dark timber water-fenders + iron mooring rings!
        mb.addBox(MatId.STONE_LIGHT, -1.75f, qy - 0.06f, -33.2f, 0.85f, qy + 0.24f * ls, 33.2f, 0.94f, 0.92f, 0.88f, uTile = 0.22f, custom = CustomWorldMat.SHIPYARD_GRANITE_QUAY)
        for (fz in floatArrayOf(-30.5f, -24.5f, -2.5f, 0.5f, 20.5f, 31.2f)) {
            mb.addCylinder(MatId.STONE_LIGHT, -0.55f, qy + 0.20f * ls, fz, 0.36f, 0.30f, qy + 0.95f * ls, 8, 0.90f, 0.88f, 0.84f, custom = CustomWorldMat.SHIPYARD_GRANITE_QUAY)
            mb.addBox(MatId.TIMBER_DARK, 0.32f, wy - 0.3f, fz - 0.22f, 0.68f, qy - 0.25f * ls, fz + 0.22f, 0.44f, 0.34f, 0.24f)
            // Forged iron mooring ring mounted on seawall face
            mb.addBox(MatId.TIMBER_DARK, 0.40f, qy - 0.72f * ls, fz - 0.18f, 0.66f, qy - 0.44f * ls, fz + 0.18f, 0.60f, 0.62f, 0.66f, custom = CustomWorldMat.SMELTER_IRON)
        }
        // Wrought-iron naval harbor lantern posts illuminating quay & slipway heads
        mb.addLanternPost(-1.1f, qy + 0.20f * ls, -23.0f, postH = 4.2f, armDirX = 1f)
        mb.addLanternPost(-1.1f, qy + 0.20f * ls, -1.2f, postH = 4.2f, armDirX = 1f)
        mb.addLanternPost(-1.1f, qy + 0.20f * ls, 20.5f, postH = 4.2f, armDirX = 1f)

        // Smooth sloped cobblestone highway approach ramp (x: -47..-38.5, z: -9.5..9.5) with granite parapet curbs
        val rEdgeX = -38.5f
        val rOuterX = -47.0f
        val rampSegs = 4
        for (k in 0 until rampSegs) {
            val zA = -9.5f + k * (19.0f / rampSegs)
            val zB = zA + (19.0f / rampSegs)
            val outYA = WorldGeography.renderedTerrainY(localToWorldX(pose, rOuterX, zA), localToWorldZ(pose, rOuterX, zA)) + 0.12f
            val outYB = WorldGeography.renderedTerrainY(localToWorldX(pose, rOuterX, zB), localToWorldZ(pose, rOuterX, zB)) + 0.12f
            mb.addQuad(MatId.STONE_LIGHT, rOuterX, outYA, zA, rOuterX, outYB, zB, rEdgeX, qy, zB, rEdgeX, qy, zA, 0f, 0f, 2.0f, 1.2f, 0.86f, 0.84f, 0.78f, custom = CustomWorldMat.MARKET_COBBLESTONE)
        }

        // IMPERIAL ADMIRALTY SHIPYARD GATEHOUSE ARCH (twin brick & granite towers, gilded anchor crest & banners)
        for (sz in floatArrayOf(-9.8f, 9.8f)) {
            // Stepped granite plinth
            mb.addBox(MatId.STONE_LIGHT, -40.0f, qy - 2.0f, sz - 1.55f, -36.8f, qy + 1.35f * ls, sz + 1.55f, 0.90f, 0.88f, 0.84f, custom = CustomWorldMat.SHIPYARD_GRANITE_QUAY)
            // Textured brick gate pier tower
            mb.addBox(MatId.WALL_BRICK, -39.6f, qy + 1.30f * ls, sz - 1.30f, -37.1f, qy + 5.6f * ls, sz + 1.30f, 0.94f, 0.86f, 0.82f, custom = CustomWorldMat.MARKET_BRICK)
            // Granite cornice molding + slate hipped cap + gilded finial!
            mb.addBox(MatId.STONE_LIGHT, -40.0f, qy + 5.55f * ls, sz - 1.52f, -36.7f, qy + 6.00f * ls, sz + 1.52f, 0.94f, 0.92f, 0.88f, custom = CustomWorldMat.SHIPYARD_GRANITE_QUAY)
            mb.addCylinder(MatId.ROOF_SLATE, -38.35f, qy + 6.00f * ls, sz, 1.95f, 0.14f, qy + 7.65f * ls, 4, 0.82f, 0.86f, 0.92f, custom = CustomWorldMat.PALACE_MANSARD)
            mb.addCylinder(MatId.TIMBER_BARN, -38.35f, qy + 7.60f * ls, sz, 0.14f, 0.04f, qy + 8.35f * ls, 6, 0.98f, 0.84f, 0.38f, custom = CustomWorldMat.PALACE_GOLD)
            // Gate lantern + crimson naval banner
            mb.addLanternPost(-36.9f, qy + 0.05f, sz + if (sz < 0f) 1.65f else -1.65f, postH = 3.2f)
            mb.addQuad(MatId.CANVAS_COLOR, -39.72f, qy + 4.9f * ls, sz - 0.65f, -39.72f, qy + 4.9f * ls, sz + 0.65f, -39.72f, qy + 2.3f * ls, sz + 0.55f, -39.72f, qy + 2.3f * ls, sz - 0.55f, 0f, 0f, 1f, 1f, 0.92f, 0.22f, 0.22f, custom = CustomWorldMat.RALLY_VELVET_DAMASK)
        }
        // Overhead Admiralty Archway Bridge with pediment & Gilded Naval Anchor Crest!
        mb.addBox(MatId.TIMBER_DARK, -39.1f, qy + 4.65f * ls, -8.55f, -37.6f, qy + 5.65f * ls, 8.55f, 0.66f, 0.54f, 0.42f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
        mb.addBox(MatId.ROOF_SLATE, -39.45f, qy + 5.62f * ls, -8.70f, -37.25f, qy + 6.15f * ls, 8.70f, 0.80f, 0.84f, 0.90f, custom = CustomWorldMat.PALACE_MANSARD)
        // Central Gilded Crest Pediment & Sculpted Golden Anchor Emblem above archway
        mb.addBox(MatId.STONE_LIGHT, -39.3f, qy + 5.65f * ls, -2.2f, -37.4f, qy + 7.25f * ls, 2.2f, 0.92f, 0.90f, 0.86f, custom = CustomWorldMat.SHIPYARD_GRANITE_QUAY)
        mb.addBox(MatId.TIMBER_BARN, -39.45f, qy + 6.00f * ls, -0.18f, -37.25f, qy + 7.05f * ls, 0.18f, 0.98f, 0.84f, 0.38f, custom = CustomWorldMat.PALACE_GOLD)
        mb.addBox(MatId.TIMBER_BARN, -39.45f, qy + 6.72f * ls, -0.82f, -37.25f, qy + 6.90f * ls, 0.82f, 0.98f, 0.84f, 0.38f, custom = CustomWorldMat.PALACE_GOLD)
        mb.addBeam(MatId.TIMBER_BARN, -39.42f, qy + 6.02f * ls, 0f, -39.42f, qy + 6.42f * ls, -0.95f, 0.11f, 0.98f, 0.84f, 0.38f, custom = CustomWorldMat.PALACE_GOLD)
        mb.addBeam(MatId.TIMBER_BARN, -39.42f, qy + 6.02f * ls, 0f, -39.42f, qy + 6.42f * ls, 0.95f, 0.11f, 0.98f, 0.84f, 0.38f, custom = CustomWorldMat.PALACE_GOLD)

        // =========================================================================
        // 2. GRAND 2-STORY HALF-TIMBERED SHIPBUILDING HALL & SAIL-LOFT (x: -34..-17, z: -29..-10.5)
        // =========================================================================
        val shX0 = -34.0f; val shX1 = -17.0f
        val shZ0 = -29.0f; val shZ1 = -10.5f
        val shMidZ = (shZ0 + shZ1) * 0.5f
        val shH = 8.6f * ls; val shPeak = 13.8f * ls

        // Cut-granite plinth base + textured red brick ground floor + granite belt cornice
        mb.addBox(MatId.STONE_LIGHT, shX0 - 0.25f, qy, shZ0 - 0.25f, shX1 + 0.25f, qy + 0.95f * ls, shZ1 + 0.25f, 0.88f, 0.86f, 0.82f, custom = CustomWorldMat.SHIPYARD_GRANITE_QUAY)
        mb.addBox(MatId.WALL_BRICK, shX0, qy + 0.90f * ls, shZ0, shX1, qy + 4.55f * ls, shZ1, 0.94f, 0.86f, 0.82f, uTile = 0.22f, custom = CustomWorldMat.MARKET_BRICK)
        mb.addBox(MatId.STONE_LIGHT, shX0 - 0.20f, qy + 4.45f * ls, shZ0 - 0.20f, shX1 + 0.20f, qy + 4.82f * ls, shZ1 + 0.20f, 0.92f, 0.90f, 0.86f, custom = CustomWorldMat.SHIPYARD_GRANITE_QUAY)

        // Half-Timbered Upper Sail-Loft Story (slightly jettied outward!)
        mb.addBox(MatId.WALL_CREAM, shX0 - 0.12f, qy + 4.80f * ls, shZ0 - 0.12f, shX1 + 0.12f, qy + shH, shZ1 + 0.12f, 0.94f, 0.90f, 0.80f)
        // Exposed dark-oak timber framing posts, horizontal girts & diagonal X-braces around all 4 facades
        val postXs = floatArrayOf(shX0 - 0.16f, shX0 + 4.2f, shX0 + 8.5f, shX0 + 12.8f, shX1 + 0.16f)
        val postZs = floatArrayOf(shZ0 - 0.16f, shZ0 + 4.6f, shMidZ, shZ1 - 4.6f, shZ1 + 0.16f)
        for (px in postXs) {
            mb.addBox(MatId.TIMBER_DARK, px - 0.18f, qy + 4.78f * ls, shZ0 - 0.22f, px + 0.18f, qy + shH, shZ0 + 0.08f, 0.36f, 0.25f, 0.16f)
            mb.addBox(MatId.TIMBER_DARK, px - 0.18f, qy + 4.78f * ls, shZ1 - 0.08f, px + 0.18f, qy + shH, shZ1 + 0.22f, 0.36f, 0.25f, 0.16f)
        }
        for (pz in postZs) {
            mb.addBox(MatId.TIMBER_DARK, shX0 - 0.22f, qy + 4.78f * ls, pz - 0.18f, shX0 + 0.08f, qy + shH, pz + 0.18f, 0.36f, 0.25f, 0.16f)
            mb.addBox(MatId.TIMBER_DARK, shX1 - 0.08f, qy + 4.78f * ls, pz - 0.18f, shX1 + 0.22f, qy + shH, pz + 0.18f, 0.36f, 0.25f, 0.16f)
        }
        // Horizontal upper-floor timber sill & eave plates + corner diagonal braces
        mb.addBox(MatId.TIMBER_DARK, shX0 - 0.22f, qy + shH - 0.32f * ls, shZ0 - 0.22f, shX1 + 0.22f, qy + shH + 0.06f * ls, shZ1 + 0.22f, 0.34f, 0.24f, 0.16f)
        mb.addBeam(MatId.TIMBER_DARK, shX1 + 0.16f, qy + 4.85f * ls, shZ0 + 0.2f, shX1 + 0.16f, qy + shH - 0.3f * ls, shZ0 + 4.5f, 0.12f, 0.36f, 0.25f, 0.16f)
        mb.addBeam(MatId.TIMBER_DARK, shX1 + 0.16f, qy + 4.85f * ls, shZ1 - 0.2f, shX1 + 0.16f, qy + shH - 0.3f * ls, shZ1 - 4.5f, 0.12f, 0.36f, 0.25f, 0.16f)

        // Twin Grand Arched Slipway Portals facing +X with Granite Voussoir Trim & Open Iron-Strapped Oak Doors!
        for (pz in floatArrayOf(-24.2f, -15.5f)) {
            // Deep recessed shadow opening
            mb.addBox(MatId.TIMBER_DARK, shX1 - 0.22f, qy + 0.04f, pz - 2.35f, shX1 + 0.12f, qy + 4.05f * ls, pz + 2.35f, 0.12f, 0.10f, 0.09f)
            // Dressed granite portal piers & lintel keystone
            mb.addBox(MatId.STONE_LIGHT, shX1 - 0.10f, qy, pz - 2.75f, shX1 + 0.35f, qy + 4.25f * ls, pz - 2.28f, 0.90f, 0.88f, 0.84f, custom = CustomWorldMat.SHIPYARD_GRANITE_QUAY)
            mb.addBox(MatId.STONE_LIGHT, shX1 - 0.10f, qy, pz + 2.28f, shX1 + 0.35f, qy + 4.25f * ls, pz + 2.75f, 0.90f, 0.88f, 0.84f, custom = CustomWorldMat.SHIPYARD_GRANITE_QUAY)
            mb.addBox(MatId.STONE_LIGHT, shX1 - 0.10f, qy + 3.92f * ls, pz - 2.85f, shX1 + 0.40f, qy + 4.42f * ls, pz + 2.85f, 0.94f, 0.92f, 0.88f, custom = CustomWorldMat.SHIPYARD_GRANITE_QUAY)
            // Swung-open heavy oak doors with wrought-iron hinge straps
            for (dSide in floatArrayOf(-1f, 1f)) {
                val dz = pz + dSide * 2.48f
                mb.addBox(MatId.TIMBER_BARN, shX1 + 0.18f, qy + 0.08f, dz - 0.12f, shX1 + 1.55f, qy + 3.88f * ls, dz + 0.12f, 0.82f, 0.68f, 0.52f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
                for (hy in floatArrayOf(1.1f, 2.9f)) {
                    mb.addBox(MatId.TIMBER_DARK, shX1 + 0.22f, qy + hy * ls, dz - 0.15f, shX1 + 1.35f, qy + (hy + 0.16f) * ls, dz + 0.15f, 0.58f, 0.60f, 0.64f, custom = CustomWorldMat.SMELTER_IRON)
                }
            }
        }

        // Recessed Warm Glowing Mullioned Atelier Windows along Sail-Loft & Ground Floor!
        for (wz in floatArrayOf(-26.6f, -22.0f, -17.5f, -12.9f)) {
            mb.addMullionedWindowX(shX1 + 0.12f, 1f, qy + 5.65f * ls, qy + 7.65f * ls, wz, halfW = 1.05f)
            mb.addMullionedWindowX(shX0 - 0.12f, -1f, qy + 5.65f * ls, qy + 7.65f * ls, wz, halfW = 1.05f)
        }
        for (wx in floatArrayOf(-31.2f, -27.2f, -23.2f, -19.5f)) {
            mb.addMullionedWindowZ(shZ1 + 0.12f, 1f, qy + 1.75f * ls, qy + 3.65f * ls, wx, halfW = 0.95f)
            mb.addMullionedWindowZ(shZ1 + 0.12f, 1f, qy + 5.65f * ls, qy + 7.65f * ls, wx, halfW = 0.95f)
            mb.addMullionedWindowZ(shZ0 - 0.12f, -1f, qy + 5.65f * ls, qy + 7.65f * ls, wx, halfW = 0.95f)
        }

        // Soaring Slate Gable Roof (PALACE_MANSARD) + Bargeboards + Clerestory Skylight Monitor + Weathervane!
        mb.addQuad(MatId.ROOF_SLATE, shX0 - 1.0f, qy + shH - 0.25f * ls, shZ0 - 1.0f, shX1 + 1.0f, qy + shH - 0.25f * ls, shZ0 - 1.0f, shX1 + 1.0f, qy + shPeak, shMidZ, shX0 - 1.0f, qy + shPeak, shMidZ, 0f, 0f, 3.8f, 2.4f, 0.84f, 0.88f, 0.94f, custom = CustomWorldMat.PALACE_MANSARD)
        mb.addQuad(MatId.ROOF_SLATE, shX1 + 1.0f, qy + shH - 0.25f * ls, shZ1 + 1.0f, shX0 - 1.0f, qy + shH - 0.25f * ls, shZ1 + 1.0f, shX0 - 1.0f, qy + shPeak, shMidZ, shX1 + 1.0f, qy + shPeak, shMidZ, 0f, 0f, 3.8f, 2.4f, 0.78f, 0.82f, 0.88f, custom = CustomWorldMat.PALACE_MANSARD)
        mb.addTri(MatId.WALL_CREAM, shX1 + 0.10f, qy + shH, shZ0 - 0.10f, shX1 + 0.10f, qy + shH, shZ1 + 0.10f, shX1 + 0.10f, qy + shPeak, shMidZ, 0f, 0f, 2f, 0f, 1f, 1f, 0.94f, 0.90f, 0.80f)
        mb.addTri(MatId.WALL_CREAM, shX0 - 0.10f, qy + shH, shZ1 + 0.10f, shX0 - 0.10f, qy + shH, shZ0 - 0.10f, shX0 - 0.10f, qy + shPeak, shMidZ, 0f, 0f, 2f, 0f, 1f, 1f, 0.88f, 0.84f, 0.74f)
        // Heavy oak gable bargeboards & timber king-post truss on +X & -X gable triangles
        for (gx in floatArrayOf(shX1 + 0.85f, shX0 - 0.85f)) {
            mb.addBeam(MatId.TIMBER_DARK, gx, qy + shH - 0.25f * ls, shZ0 - 1.0f, gx, qy + shPeak + 0.10f * ls, shMidZ, 0.20f, 0.36f, 0.26f, 0.18f)
            mb.addBeam(MatId.TIMBER_DARK, gx, qy + shH - 0.25f * ls, shZ1 + 1.0f, gx, qy + shPeak + 0.10f * ls, shMidZ, 0.20f, 0.36f, 0.26f, 0.18f)
        }
        // Projecting Sail-Loft Cathead Hoist Beam & Pulley at the +X gable peak!
        mb.addBeam(MatId.TIMBER_DARK, shX1 - 0.4f, qy + shPeak - 1.4f * ls, shMidZ, shX1 + 2.8f, qy + shPeak - 1.4f * ls, shMidZ, 0.22f, 0.42f, 0.30f, 0.20f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
        mb.addBox(MatId.TIMBER_DARK, shX1 + 2.25f, qy + shPeak - 2.15f * ls, shMidZ - 0.28f, shX1 + 2.75f, qy + shPeak - 1.50f * ls, shMidZ + 0.28f, 0.60f, 0.62f, 0.66f, custom = CustomWorldMat.SMELTER_IRON)
        mb.addBeam(MatId.CANVAS_COLOR, shX1 + 2.5f, qy + shPeak - 2.1f * ls, shMidZ, shX1 + 2.5f, qy + shH + 0.5f * ls, shMidZ, 0.06f, 0.78f, 0.70f, 0.54f)

        // Pitched Clerestory Skylight Monitor with Mullioned Glowing Glass Bays & Gilded Finials
        mb.addBox(MatId.CANVAS_COLOR, shX0 + 2.4f, qy + shPeak - 0.2f * ls, shMidZ - 1.45f, shX1 - 2.4f, qy + shPeak + 1.45f * ls, shMidZ + 1.45f, 1.0f, 0.90f, 0.56f)
        for (mx in floatArrayOf(shX0 + 2.4f, shX0 + 5.6f, shX0 + 8.5f, shX0 + 11.4f, shX1 - 2.4f)) {
            mb.addBox(MatId.TIMBER_DARK, mx - 0.14f, qy + shPeak - 0.2f * ls, shMidZ - 1.54f, mx + 0.14f, qy + shPeak + 1.50f * ls, shMidZ + 1.54f, 0.34f, 0.24f, 0.16f)
        }
        mb.addQuad(MatId.ROOF_SLATE, shX0 + 2.0f, qy + shPeak + 1.42f * ls, shMidZ - 1.95f, shX1 - 2.0f, qy + shPeak + 1.42f * ls, shMidZ - 1.95f, shX1 - 2.0f, qy + shPeak + 2.55f * ls, shMidZ, shX0 + 2.0f, qy + shPeak + 2.55f * ls, shMidZ, 0f, 0f, 2.5f, 1f, 0.84f, 0.88f, 0.94f, custom = CustomWorldMat.PALACE_MANSARD)
        mb.addQuad(MatId.ROOF_SLATE, shX1 - 2.0f, qy + shPeak + 1.42f * ls, shMidZ + 1.95f, shX0 + 2.0f, qy + shPeak + 1.42f * ls, shMidZ + 1.95f, shX0 + 2.0f, qy + shPeak + 2.55f * ls, shMidZ, shX1 - 2.0f, qy + shPeak + 2.55f * ls, shMidZ, 0f, 0f, 2.5f, 1f, 0.78f, 0.82f, 0.88f, custom = CustomWorldMat.PALACE_MANSARD)
        // Gilded Naval Spire Weathervane at Ridge Peak
        mb.addCylinder(MatId.TIMBER_BARN, shX1 - 2.2f, qy + shPeak + 2.48f * ls, shMidZ, 0.12f, 0.04f, qy + shPeak + 4.05f * ls, 6, 0.98f, 0.84f, 0.38f, custom = CustomWorldMat.PALACE_GOLD)

        // Towering Tapered Brick Anchor-Forge Chimney with Iron Tie-Bands & Cast-Iron Chimney Pots!
        val chX = shX0 - 0.65f; val chZ = shZ0 + 3.0f
        mb.addBox(MatId.STONE_LIGHT, chX - 1.45f, qy, chZ - 1.45f, chX + 1.45f, qy + 3.6f * ls, chZ + 1.45f, 0.86f, 0.84f, 0.80f, custom = CustomWorldMat.SHIPYARD_GRANITE_QUAY)
        mb.addBox(MatId.WALL_BRICK, chX - 1.22f, qy + 3.55f * ls, chZ - 1.22f, chX + 1.22f, qy + 10.8f * ls, chZ + 1.22f, 0.90f, 0.80f, 0.76f, custom = CustomWorldMat.SMELTER_BRICK)
        mb.addBox(MatId.WALL_BRICK, chX - 1.02f, qy + 10.75f * ls, chZ - 1.02f, chX + 1.02f, qy + 16.0f * ls, chZ + 1.02f, 0.88f, 0.78f, 0.74f, custom = CustomWorldMat.SMELTER_BRICK)
        for (bandY in floatArrayOf(6.8f, 10.5f, 13.8f)) {
            mb.addBox(MatId.TIMBER_DARK, chX - 1.26f, qy + bandY * ls, chZ - 1.26f, chX + 1.26f, qy + (bandY + 0.22f) * ls, chZ + 1.26f, 0.56f, 0.58f, 0.62f, custom = CustomWorldMat.SMELTER_IRON)
        }
        mb.addBox(MatId.STONE_LIGHT, chX - 1.28f, qy + 15.85f * ls, chZ - 1.28f, chX + 1.28f, qy + 16.55f * ls, chZ + 1.28f, 0.90f, 0.88f, 0.84f, custom = CustomWorldMat.SHIPYARD_GRANITE_QUAY)
        mb.addCylinder(MatId.TIMBER_DARK, chX - 0.42f, qy + 16.50f * ls, chZ, 0.28f, 0.22f, qy + 17.45f * ls, 8, 0.52f, 0.54f, 0.58f, custom = CustomWorldMat.SMELTER_IRON)
        mb.addCylinder(MatId.TIMBER_DARK, chX + 0.42f, qy + 16.50f * ls, chZ, 0.28f, 0.22f, qy + 17.45f * ls, 8, 0.52f, 0.54f, 0.58f, custom = CustomWorldMat.SMELTER_IRON)

        // Sculpted Gently Billowing Drying Linen Sail hanging outside the Sail-Loft (+X) + Racked Spare Masts!
        mb.addBeam(MatId.TIMBER_DARK, shX1 + 0.1f, qy + shH - 0.7f * ls, shMidZ - 3.6f, shX1 + 2.4f, qy + shH - 0.7f * ls, shMidZ - 3.6f, 0.15f, 0.50f, 0.36f, 0.24f)
        mb.addBeam(MatId.TIMBER_DARK, shX1 + 0.1f, qy + shH - 0.7f * ls, shMidZ + 3.6f, shX1 + 2.4f, qy + shH - 0.7f * ls, shMidZ + 3.6f, 0.15f, 0.50f, 0.36f, 0.24f)
        mb.addBeam(MatId.TIMBER_DARK, shX1 + 2.25f, qy + shH - 0.7f * ls, shMidZ - 3.7f, shX1 + 2.25f, qy + shH - 0.7f * ls, shMidZ + 3.7f, 0.13f, 0.54f, 0.40f, 0.26f)
        mb.addCurvedSail(
            xTop = shX1 + 2.25f,
            yTop = qy + shH - 0.78f * ls,
            z0 = shMidZ - 3.25f,
            z1 = shMidZ + 3.25f,
            yBot = qy + 4.35f * ls,
            bellyX = 0.72f,
            dropForwardX = 0.22f,
            segsZ = 5,
            segsY = 4
        )
        // Racked Spare Pine Masts on A-frame cradles along north side of hall (z = -31.0)
        for (rx in floatArrayOf(-31.0f, -21.0f)) {
            mb.addBeam(MatId.TIMBER_DARK, rx, qy, -31.8f, rx, qy + 1.4f * ls, -31.0f, 0.11f, 0.48f, 0.34f, 0.22f)
            mb.addBeam(MatId.TIMBER_DARK, rx, qy, -30.2f, rx, qy + 1.4f * ls, -31.0f, 0.11f, 0.48f, 0.34f, 0.22f)
        }
        mb.addBeam(MatId.TIMBER_BARN, -33.5f, qy + 1.45f * ls, -31.3f, -18.2f, qy + 1.45f * ls, -31.3f, 0.24f, 0.88f, 0.76f, 0.58f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
        mb.addBeam(MatId.TIMBER_BARN, -33.0f, qy + 1.45f * ls, -30.7f, -19.0f, qy + 1.45f * ls, -30.7f, 0.20f, 0.86f, 0.74f, 0.54f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
        mb.addShadowQuad((shX0 + shX1) * 0.5f, qy + 0.07f, shMidZ, 9.8f, 10.6f)

        // =========================================================================
        // 3. MASTER SHIPWRIGHT'S DRAFTING OFFICE & OPEN-COLONNADE ROPE-WALK GALLERY
        // =========================================================================
        val ofX0 = -33.5f; val ofX1 = -20.0f
        val ofZ0 = 13.0f; val ofZ1 = 23.5f
        val ofMidZ = (ofZ0 + ofZ1) * 0.5f
        val ofH = 5.6f * ls; val ofPeak = 9.4f * ls

        // Granite plinth + cream half-timbered walls + dark oak framing
        mb.addBox(MatId.STONE_LIGHT, ofX0 - 0.2f, qy, ofZ0 - 0.2f, ofX1 + 0.2f, qy + 0.85f * ls, ofZ1 + 0.2f, 0.88f, 0.86f, 0.82f, custom = CustomWorldMat.SHIPYARD_GRANITE_QUAY)
        mb.addBox(MatId.WALL_CREAM, ofX0, qy + 0.80f * ls, ofZ0, ofX1, qy + ofH, ofZ1, 0.96f, 0.92f, 0.82f)
        for (px in floatArrayOf(ofX0, ofX0 + 4.5f, ofX0 + 9.0f, ofX1)) {
            mb.addBox(MatId.TIMBER_DARK, px - 0.16f, qy + 0.80f * ls, ofZ0 - 0.14f, px + 0.16f, qy + ofH, ofZ0 + 0.06f, 0.36f, 0.25f, 0.16f)
            mb.addBox(MatId.TIMBER_DARK, px - 0.16f, qy + 0.80f * ls, ofZ1 - 0.06f, px + 0.16f, qy + ofH, ofZ1 + 0.14f, 0.36f, 0.25f, 0.16f)
        }
        // Pitched Timber Portico Entrance Porch (+X) with Oak Columns, Arched Door & Brass Ship's Bell!
        mb.addBox(MatId.STONE_LIGHT, ofX1 - 0.1f, qy, ofMidZ - 2.1f, ofX1 + 1.95f, qy + 0.35f * ls, ofMidZ + 2.1f, 0.90f, 0.88f, 0.84f, custom = CustomWorldMat.SHIPYARD_GRANITE_QUAY)
        mb.addBox(MatId.TIMBER_BARN, ofX1 - 0.10f, qy + 0.32f * ls, ofMidZ - 1.15f, ofX1 + 0.20f, qy + 3.35f * ls, ofMidZ + 1.15f, 0.72f, 0.56f, 0.40f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
        for (pz in floatArrayOf(ofMidZ - 1.80f, ofMidZ + 1.80f)) {
            mb.addCylinder(MatId.TIMBER_DARK, ofX1 + 1.65f, qy + 0.35f * ls, pz, 0.18f, 0.15f, qy + 3.55f * ls, 7, 0.52f, 0.38f, 0.24f)
        }
        mb.addQuad(MatId.ROOF_TERRACOTTA, ofX1 - 0.1f, qy + 4.45f * ls, ofMidZ - 2.2f, ofX1 - 0.1f, qy + 4.45f * ls, ofMidZ + 2.2f, ofX1 + 2.2f, qy + 3.45f * ls, ofMidZ + 2.2f, ofX1 + 2.2f, qy + 3.45f * ls, ofMidZ - 2.2f, 0f, 0f, 1.5f, 1.0f, 0.94f, 0.82f, 0.74f, custom = CustomWorldMat.VINEYARD_TERRACOTTA_TILE)
        // Brass Ship's Bell hanging under portico
        mb.addCylinder(MatId.TIMBER_BARN, ofX1 + 1.45f, qy + 2.85f * ls, ofMidZ + 1.25f, 0.24f, 0.10f, qy + 3.25f * ls, 8, 0.98f, 0.84f, 0.38f, custom = CustomWorldMat.PALACE_GOLD)

        // Glowing Mullioned Windows on Drafting Office + Exterior Blueprint Drafting Table under Awning (z = 11.4..13.0)
        mb.addMullionedWindowX(ofX1 + 0.02f, 1f, qy + 1.65f * ls, qy + 3.60f * ls, ofZ0 + 2.2f, halfW = 0.92f)
        mb.addMullionedWindowX(ofX1 + 0.02f, 1f, qy + 1.65f * ls, qy + 3.60f * ls, ofZ1 - 2.2f, halfW = 0.92f)
        mb.addMullionedWindowZ(ofZ0 - 0.02f, -1f, qy + 1.65f * ls, qy + 3.60f * ls, ofX0 + 4.0f, halfW = 1.05f)
        mb.addMullionedWindowZ(ofZ0 - 0.02f, -1f, qy + 1.65f * ls, qy + 3.60f * ls, ofX1 - 3.6f, halfW = 1.05f)
        // Exterior Drafting Table with unfurled white linen ship-plan blueprint!
        mb.addBox(MatId.TIMBER_BARN, -25.8f, qy + 0.95f * ls, 11.45f, -22.2f, qy + 1.15f * ls, 12.85f, 0.84f, 0.70f, 0.52f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
        mb.addBox(MatId.CANVAS_COLOR, -25.4f, qy + 1.15f * ls, 11.65f, -22.6f, qy + 1.22f * ls, 12.65f, 0.96f, 0.94f, 0.86f, custom = CustomWorldMat.SHIPYARD_SAILCLOTH)

        // Curved Terracotta Roof (VINEYARD_TERRACOTTA_TILE) + Brick Hearth Chimney
        mb.addQuad(MatId.ROOF_TERRACOTTA, ofX0 - 0.8f, qy + ofH - 0.2f * ls, ofZ0 - 0.8f, ofX1 + 0.8f, qy + ofH - 0.2f * ls, ofZ0 - 0.8f, ofX1 + 0.8f, qy + ofPeak, ofMidZ, ofX0 - 0.8f, qy + ofPeak, ofMidZ, 0f, 0f, 2.8f, 2.0f, 0.94f, 0.84f, 0.76f, custom = CustomWorldMat.VINEYARD_TERRACOTTA_TILE)
        mb.addQuad(MatId.ROOF_TERRACOTTA, ofX1 + 0.8f, qy + ofH - 0.2f * ls, ofZ1 + 0.8f, ofX0 - 0.8f, qy + ofH - 0.2f * ls, ofZ1 + 0.8f, ofX0 - 0.8f, qy + ofPeak, ofMidZ, ofX1 + 0.8f, qy + ofPeak, ofMidZ, 0f, 0f, 2.8f, 2.0f, 0.88f, 0.78f, 0.70f, custom = CustomWorldMat.VINEYARD_TERRACOTTA_TILE)
        mb.addTri(MatId.WALL_CREAM, ofX1, qy + ofH, ofZ0, ofX1, qy + ofH, ofZ1, ofX1, qy + ofPeak, ofMidZ, 0f, 0f, 2f, 0f, 1f, 1f, 0.96f, 0.92f, 0.82f)
        mb.addTri(MatId.WALL_CREAM, ofX0, qy + ofH, ofZ1, ofX0, qy + ofH, ofZ0, ofX0, qy + ofPeak, ofMidZ, 0f, 0f, 2f, 0f, 1f, 1f, 0.90f, 0.86f, 0.76f)
        mb.addBox(MatId.WALL_BRICK, ofX0 + 2.0f, qy + ofPeak - 1.2f * ls, ofZ1 - 2.6f, ofX0 + 3.4f, qy + ofPeak + 2.2f * ls, ofZ1 - 1.2f, 0.90f, 0.80f, 0.74f, custom = CustomWorldMat.MARKET_BRICK)
        mb.addShadowQuad((ofX0 + ofX1) * 0.5f, qy + 0.07f, ofMidZ, 7.6f, 6.2f)

        // OPEN-COLONNADE ROPE-WALK GALLERY along southern edge (x: -34..-12, z: 26.2..29.8)!
        val rwX0 = -34.0f; val rwX1 = -12.0f
        val rwZ0 = 26.2f; val rwZ1 = 29.8f
        val rwMidZ = (rwZ0 + rwZ1) * 0.5f
        val rwH = 3.35f * ls; val rwPeak = 4.95f * ls
        mb.addBox(MatId.STONE_LIGHT, rwX0 - 0.3f, qy, rwZ0 - 0.3f, rwX1 + 0.3f, qy + 0.25f * ls, rwZ1 + 0.3f, 0.88f, 0.86f, 0.82f, custom = CustomWorldMat.SHIPYARD_GRANITE_QUAY)
        // Open timber colonnade bays (7 pairs of oak columns + knee braces!)
        for (bi in 0..6) {
            val bx = rwX0 + (bi / 6f) * (rwX1 - rwX0)
            for (bz in floatArrayOf(rwZ0 + 0.22f, rwZ1 - 0.22f)) {
                mb.addCylinder(MatId.TIMBER_DARK, bx, qy + 0.22f * ls, bz, 0.19f, 0.16f, qy + rwH, 7, 0.60f, 0.48f, 0.34f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
            }
            mb.addBeam(MatId.TIMBER_DARK, bx, qy + rwH, rwZ0, bx, qy + rwH, rwZ1, 0.13f, 0.54f, 0.42f, 0.28f)
        }
        // Pitched terracotta Rope-Walk roof
        mb.addQuad(MatId.ROOF_TERRACOTTA, rwX0 - 0.6f, qy + rwH - 0.12f * ls, rwZ0 - 0.5f, rwX1 + 0.6f, qy + rwH - 0.12f * ls, rwZ0 - 0.5f, rwX1 + 0.6f, qy + rwPeak, rwMidZ, rwX0 - 0.6f, qy + rwPeak, rwMidZ, 0f, 0f, 4.5f, 1.2f, 0.94f, 0.84f, 0.76f, custom = CustomWorldMat.VINEYARD_TERRACOTTA_TILE)
        mb.addQuad(MatId.ROOF_TERRACOTTA, rwX1 + 0.6f, qy + rwH - 0.12f * ls, rwZ1 + 0.5f, rwX0 - 0.6f, qy + rwH - 0.12f * ls, rwZ1 + 0.5f, rwX0 - 0.6f, qy + rwPeak, rwMidZ, rwX1 + 0.6f, qy + rwPeak, rwMidZ, 0f, 0f, 4.5f, 1.2f, 0.88f, 0.78f, 0.70f, custom = CustomWorldMat.VINEYARD_TERRACOTTA_TILE)
        // Twin Spoked Rope-Twisting Wheels at both ends + 4 taut twisted hemp cable strands stretching down the gallery!
        mb.addSpokedWheel(rwX0 + 0.85f, qy + 1.55f * ls, rwMidZ, radius = 0.95f, alongX = false, spokes = 6)
        mb.addSpokedWheel(rwX1 - 0.85f, qy + 1.55f * ls, rwMidZ, radius = 0.95f, alongX = false, spokes = 6)
        for (strandOff in floatArrayOf(-0.65f, -0.22f, 0.22f, 0.65f)) {
            mb.addBeam(MatId.CANVAS_COLOR, rwX0 + 0.95f, qy + 1.55f * ls, rwMidZ + strandOff, rwX1 - 0.95f, qy + 1.55f * ls, rwMidZ + strandOff, 0.06f, 0.82f, 0.72f, 0.52f)
        }
        mb.addRopeCoil(rwX1 - 3.2f, qy + 0.26f * ls, rwMidZ - 0.6f, outerR = 0.62f, turns = 4)
        mb.addRopeCoil(rwX1 - 5.2f, qy + 0.26f * ls, rwMidZ + 0.5f, outerR = 0.58f, turns = 3)

        // =========================================================================
        // 4. FABRICATION YARD CRAFT PROPS: PITCH CAULDRON, ANCHORS, NAVAL CANNONS & SAWHORSES
        // =========================================================================
        // Boiling Pitch & Tar Cauldron on brick hearth with glowing molten embers & oak tar barrels!
        val tarX = -15.5f; val tarZ = 1.6f
        mb.addCylinder(MatId.WALL_BRICK, tarX, qy, tarZ, 1.58f, 1.48f, qy + 1.05f * ls, 10, 0.92f, 0.82f, 0.76f, custom = CustomWorldMat.SMELTER_BRICK)
        mb.addCylinder(MatId.TIMBER_DARK, tarX, qy + 0.85f * ls, tarZ, 1.24f, 1.38f, qy + 1.98f * ls, 10, 0.52f, 0.54f, 0.58f, custom = CustomWorldMat.SMELTER_IRON)
        mb.addCylinder(MatId.TIMBER_DARK, tarX, qy + 1.92f * ls, tarZ, 1.18f, 1.18f, qy + 1.99f * ls, 10, 0.08f, 0.08f, 0.10f)
        // Glowing emissive red-orange coals underneath cauldron firebox
        mb.addBox(MatId.CANVAS_COLOR, tarX - 0.72f, qy + 0.12f * ls, tarZ - 0.72f, tarX + 0.72f, qy + 0.62f * ls, tarZ + 0.72f, 1.0f, 0.56f, 0.18f, custom = CustomWorldMat.SMELTER_MOLTEN)
        // Iron stirring ladle + stacked hooped oak tar barrels beside cauldron
        mb.addBeam(MatId.TIMBER_DARK, tarX, qy + 1.80f * ls, tarZ, tarX + 0.85f, qy + 2.95f * ls, tarZ + 0.55f, 0.06f, 0.56f, 0.58f, 0.62f, custom = CustomWorldMat.SMELTER_IRON)
        mb.addOakBarrel(tarX - 2.35f, qy + 0.05f, tarZ + 0.85f, r = 0.44f, h = 1.08f)
        mb.addOakBarrel(tarX - 2.25f, qy + 0.05f, tarZ + 1.85f, r = 0.44f, h = 1.08f)

        // Seasoned Oak Timber Log Stacks, Ultra-Detailed Naval Anchors & Naval Cannon Rack!
        mb.addTimberLogStack(-26.0f, qy + 0.05f, -3.8f, 9.6f, 3)
        mb.addTimberLogStack(-26.0f, qy + 0.05f, 4.2f, 9.0f, 3)
        mb.addNavalAnchor(-15.5f, qy + 0.05f, -6.2f)
        mb.addNavalAnchor(-15.5f, qy + 0.05f, 5.6f)
        // Naval Ordnance Rack (3 brass cannons on oak gun carriages + stacked cannonball pyramid!)
        mb.addNavalCannon(-22.5f, qy + 0.05f, 8.6f, dirX = 1f, dirZ = 0f, scale = 0.92f)
        mb.addNavalCannon(-18.8f, qy + 0.05f, 8.6f, dirX = 1f, dirZ = 0f, scale = 0.92f)
        mb.addBox(MatId.TIMBER_DARK, -16.8f, qy + 0.05f, 8.1f, -15.8f, qy + 0.52f * ls, 9.1f, 0.44f, 0.46f, 0.50f, custom = CustomWorldMat.SMELTER_IRON)

        // Pair of heavy oak sawhorses with freshly planed ship-hull plank across them (exact clearance for 2 Sawyers!)
        for (sx in floatArrayOf(-18.5f, -13.5f)) {
            mb.addBeam(MatId.TIMBER_DARK, sx, qy, -0.6f, sx, qy + 1.15f * ls, -1.2f, 0.11f, 0.52f, 0.38f, 0.24f)
            mb.addBeam(MatId.TIMBER_DARK, sx, qy, -1.8f, sx, qy + 1.15f * ls, -1.2f, 0.11f, 0.52f, 0.38f, 0.24f)
            mb.addBeam(MatId.TIMBER_DARK, sx, qy + 0.48f * ls, -0.82f, sx, qy + 0.48f * ls, -1.58f, 0.07f, 0.50f, 0.36f, 0.22f)
        }
        mb.addBox(MatId.TIMBER_BARN, -20.0f, qy + 1.12f * ls, -1.56f, -12.0f, qy + 1.38f * ls, -0.84f, 0.92f, 0.80f, 0.62f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)

        // =========================================================================
        // 5. TWO MASSIVE INCLINED WOODEN LAUNCH SLIPWAYS (선대) + HERO WARSHIPS!
        // =========================================================================
        val slipX0 = -11.5f
        val slipX1 = 34.0f
        val slipY0 = qy + 0.15f
        val slipY1 = wy - 1.85f

        // Slipway 1 (North, z = -12.5): 18-Rib Royal Galleon Skeleton + X-Braced Scaffolding + Overhead Gantry Crane!
        mb.addInclinedSlipway(slipX0, slipY0, slipX1, slipY1, zCenter = -12.5f, halfW = 5.2f, bedFloorY = bedFloorY)
        mb.addUnderConstructionShipSkeleton(slipX0 + 1.5f, slipX1 - 6.5f, slipY0 - 0.15f, slipY1 + 0.75f, zCenter = -12.5f)

        // Slipway 2 (South, z = +10.5): 9-Station Copper-Sheathed & Armed Royal Brigantine Ready for Launch!
        mb.addInclinedSlipway(slipX0, slipY0, slipX1, slipY1, zCenter = 10.5f, halfW = 4.8f, bedFloorY = bedFloorY)
        mb.addReadyToLaunchHull(slipX0 + 4.2f, slipX1 - 3.2f, slipY0 - 0.55f, slipY1 + 0.40f, zCenter = 10.5f)

        // =========================================================================
        // 6. FITTING-OUT TIMBER PIER (z = +26.5), WHARF JIB-CRANE & FLOATING CARAVEL!
        // =========================================================================
        val fitZ = 26.5f
        val fitLen = 35.5f
        mb.addBox(MatId.TIMBER_BARN, 0.0f, pierY - 0.55f * ls, fitZ - 3.05f, fitLen, pierY, fitZ + 3.05f, 0.88f, 0.78f, 0.66f, uTile = 0.20f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
        // Heavy outer pier curb timbers & iron-banded cross-braced pilings
        for (side in floatArrayOf(-1f, 1f)) {
            mb.addBeam(MatId.TIMBER_DARK, 0.2f, pierY + 0.10f * ls, fitZ + side * 2.92f, fitLen - 0.2f, pierY + 0.10f * ls, fitZ + side * 2.92f, 0.15f, 0.52f, 0.40f, 0.28f)
        }
        var px = 3.5f
        var prevPierX = -1f
        while (px <= fitLen - 1.0f) {
            for (side in floatArrayOf(-1f, 1f)) {
                val pz = fitZ + side * 2.55f
                mb.addCylinder(MatId.TIMBER_DARK, px, bedFloorY, pz, 0.42f, 0.36f, pierY + 0.82f * ls, 7, 0.56f, 0.46f, 0.36f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
                mb.addCylinder(MatId.TIMBER_DARK, px, pierY - 0.72f * ls, pz, 0.43f, 0.43f, pierY - 0.52f * ls, 7, 0.60f, 0.62f, 0.66f, capTop = false, custom = CustomWorldMat.SMELTER_IRON)
                if (prevPierX > 0f) {
                    mb.addBeam(MatId.TIMBER_DARK, prevPierX, pierY - 0.55f * ls, pz, px, wy + 0.15f, pz, 0.09f, 0.46f, 0.34f, 0.22f)
                }
            }
            prevPierX = px
            px += 5.4f
        }
        // Dressed granite steps from quay down to Fitting-Out Pier
        for (st in 0 until 4) {
            val sy = qy - (qy - pierY) * ((st + 1) / 4f)
            mb.addBox(MatId.STONE_LIGHT, -0.5f + st * 0.82f, bedFloorY, fitZ - 2.35f, 0.36f + st * 0.82f, sy, fitZ + 2.35f, 0.90f, 0.88f, 0.84f, custom = CustomWorldMat.SHIPYARD_GRANITE_QUAY)
        }
        // Pier lantern posts, coiled hawsers & cargo barrels along south pier edge (center walkway clear for Timber Carrier!)
        mb.addLanternPost(8.8f, pierY, fitZ + 2.35f, postH = 3.5f, armDirZ = -1f)
        mb.addLanternPost(21.5f, pierY, fitZ + 2.35f, postH = 3.5f, armDirZ = -1f)
        mb.addOakBarrel(15.2f, pierY, fitZ + 2.15f, r = 0.42f, h = 1.05f)
        mb.addOakBarrel(16.2f, pierY, fitZ + 2.15f, r = 0.42f, h = 1.05f)
        mb.addBox(MatId.TIMBER_BARN, 17.2f, pierY, fitZ + 1.55f, 19.0f, pierY + 1.15f * ls, fitZ + 2.75f, 0.86f, 0.74f, 0.56f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
        mb.addRopeCoil(13.5f, pierY + 0.02f, fitZ - 2.15f, outerR = 0.52f, turns = 3)
        mb.addRopeCoil(27.0f, pierY + 0.02f, fitZ - 2.15f, outerR = 0.52f, turns = 3)

        // Rotating Timber Wharf Jib-Crane at Pierhead swinging a supply crate toward the Floating Caravel!
        mb.addWharfJibCrane(cx = 32.0f, y0 = pierY, cz = fitZ + 0.35f, swingDirX = -0.68f, swingDirZ = -0.73f)

        // Newly-launched Royal Caravel / Sloop floating gracefully beside the Fitting-Out Pier with billowing linen sails!
        mb.addOutfittingSloop(cx = 22.5f, waterY = wy, cz = 19.8f, pierZ = fitZ, pierY = pierY)

        return mb.build()
    }

    // =========================================================================
    // ANIMATED SHIPYARD CREW (MASTER SHIPWRIGHTS, PLANK SAWYERS & TIMBER CARRIERS)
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

    fun buildShipyardWorkerUnitMesh(): ShipyardWorkerUnitMesh {
        val body = AnimMesh()
        val coat = AnimMesh()
        val metal = AnimMesh()
        val skinR = 0.90f; val skinG = 0.73f; val skinB = 0.60f

        // Work Boots & Rugged Canvas Trousers (Bone 0)
        for (side in floatArrayOf(-0.11f, 0.11f)) {
            body.box(side - 0.08f, 0.0f, -0.09f, side + 0.08f, 0.34f, 0.13f, 0, 0.24f, 0.17f, 0.12f)
            body.box(side - 0.085f, 0.32f, -0.085f, side + 0.085f, 0.88f, 0.085f, 0, 0.30f, 0.26f, 0.22f)
        }
        // Shipwright Shirt (coatVerts) + Heavy Leather Carpenter's Apron
        coat.box(-0.22f, 0.84f, -0.14f, 0.22f, 1.44f, 0.15f, 1, 0.94f, 0.94f, 0.94f)
        body.box(-0.16f, 0.56f, 0.14f, 0.16f, 1.26f, 0.18f, 1, 0.44f, 0.28f, 0.16f)
        // Head & Brown Work Cap
        body.sphere(0f, 1.60f, 0.01f, 0.095f, 0.112f, 0.104f, 5, 8, 1, skinR, skinG, skinB)
        body.sphere(0f, 1.70f, 0.0f, 0.112f, 0.055f, 0.118f, 4, 8, 1, 0.34f, 0.26f, 0.18f)
        // Rolled-sleeve Arms (Bones 2 & 3)
        coat.box(0.21f, 1.16f, -0.06f, 0.33f, 1.42f, 0.08f, 2, 0.92f, 0.92f, 0.92f)
        body.box(0.22f, 0.88f, -0.05f, 0.32f, 1.18f, 0.07f, 2, skinR, skinG, skinB)
        coat.box(-0.33f, 1.16f, -0.06f, -0.21f, 1.42f, 0.08f, 3, 0.92f, 0.92f, 0.92f)
        body.box(-0.32f, 0.88f, -0.05f, -0.22f, 1.18f, 0.07f, 3, skinR, skinG, skinB)
        // Shipwright's Heavy Iron-Headed Caulking Mallet / Hammer in Right Hand (Bone 3)
        body.box(-0.29f, 0.86f, 0.04f, -0.25f, 0.94f, 0.48f, 3, 0.62f, 0.44f, 0.26f)
        metal.box(-0.36f, 0.82f, 0.42f, -0.18f, 0.98f, 0.56f, 3, 0.58f, 0.60f, 0.66f)

        return ShipyardWorkerUnitMesh(body.toArray(), coat.toArray(), metal.toArray())
    }

    fun buildShipyardWorkerActors(): List<ShipyardWorkerActor> = listOf(
        // 4 Shipwrights hammering oak hull ribs & planking along the catwalks of Slipway 1 & Slipway 2
        ShipyardWorkerActor(ShipyardWorkerRole.SHIPWRIGHT_HAMMER, -4.0f, -5.6f, false, PI.toFloat(), 0.78f, 0.46f, 0.24f, 0.2f, 0),
        ShipyardWorkerActor(ShipyardWorkerRole.SHIPWRIGHT_HAMMER, 3.5f, -5.6f, false, PI.toFloat(), 0.28f, 0.44f, 0.66f, 1.5f, 0),
        ShipyardWorkerActor(ShipyardWorkerRole.SHIPWRIGHT_HAMMER, -3.5f, 3.8f, false, 0.0f, 0.72f, 0.30f, 0.24f, 2.3f, 0),
        ShipyardWorkerActor(ShipyardWorkerRole.SHIPWRIGHT_HAMMER, 5.5f, 17.2f, false, PI.toFloat(), 0.44f, 0.56f, 0.34f, 0.8f, 0),
        // 2 Plank Sawyers cutting ship hull planking at the sawhorses in the dry yard
        ShipyardWorkerActor(ShipyardWorkerRole.PLANK_SAWYER, -16.8f, -2.2f, false, 0.0f, 0.86f, 0.74f, 0.48f, 0.4f, 0),
        ShipyardWorkerActor(ShipyardWorkerRole.PLANK_SAWYER, -14.8f, -0.2f, false, PI.toFloat(), 0.58f, 0.42f, 0.30f, 1.9f, 0),
        // 3 Timber Carriers walking between the Shipbuilding Hall, Slipways & Fitting-Out Pier
        ShipyardWorkerActor(ShipyardWorkerRole.TIMBER_CARRIER, -14.0f, -12.0f, false, 0f, 0.34f, 0.50f, 0.42f, 0.0f, 0),
        ShipyardWorkerActor(ShipyardWorkerRole.TIMBER_CARRIER, -12.0f, 10.0f, false, 0f, 0.74f, 0.52f, 0.26f, 2.1f, 1),
        ShipyardWorkerActor(ShipyardWorkerRole.TIMBER_CARRIER, 12.0f, 26.5f, true, 0f, 0.30f, 0.38f, 0.60f, 1.2f, 2)
    )
}
