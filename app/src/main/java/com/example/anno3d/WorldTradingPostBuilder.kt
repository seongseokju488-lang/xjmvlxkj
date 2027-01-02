package com.example.anno3d

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class WorldTradingPostData(
    val matChunks: List<WorldMatChunk>,
    val shadowVerts: FloatArray
)

data class TradingPostWorkerUnitMesh(
    val bodyVerts: FloatArray,
    val coatVerts: FloatArray,
    val metalVerts: FloatArray
)

enum class TradingPostWorkerRole {
    CHIEF_FACTOR,
    CUSTOMS_CLERK,
    TRADE_PORTER
}

data class TradingPostWorkerActor(
    val role: TradingPostWorkerRole,
    val localX: Float,
    val localZ: Float,
    val faceLocalYaw: Float,
    val onPier: Boolean,
    val shirtR: Float,
    val shirtG: Float,
    val shirtB: Float,
    val phaseOffset: Float,
    val loopIndex: Int
)

/**
 * Shared 11-float PBR mesh builder for the Anno 1800 Grand Maritime Trading Post ("아노 무역소"),
 * supporting full custom PBR material buckets, rotated beams/boxes, mullioned arched windows,
 * illuminated trade clock dials, spoked hoist/helm wheels, iron-bound crates, hooped barrels,
 * and 3D curved wind-filled linen sails.
 */
internal class KontorMeshBuilder(
    private val pose: WorldGeography.RiverfrontSitePose
) {
    internal val ls = WorldGeography.OUTER_LANDMARK_SCALE

    private companion object {
        const val VERTEX_FLOATS = 11
        const val TWO_PI = (PI * 2.0).toFloat()
        const val MAX_VERTS_PER_CHUNK = 24000
    }

    private fun lin(c: Float): Float = c.coerceIn(0f, 1f).pow(2.2f)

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

        fun pushV(
            px: Float, py: Float, pz: Float,
            nx: Float, ny: Float, nz: Float,
            u: Float, v: Float,
            lr: Float, lg: Float, lb: Float
        ): Int {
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
        completed.add(
            WorldMatChunk(
                b.mat,
                b.verts.copyOf(b.vertCount * VERTEX_FLOATS),
                b.indices.copyOf(b.idxCount),
                cx, cy, cz, rad,
                b.custom
            )
        )
        b.vertCount = 0; b.idxCount = 0
        b.minX = Float.POSITIVE_INFINITY; b.maxX = Float.NEGATIVE_INFINITY
        b.minY = Float.POSITIVE_INFINITY; b.maxY = Float.NEGATIVE_INFINITY
        b.minZ = Float.POSITIVE_INFINITY; b.maxZ = Float.NEGATIVE_INFINITY
    }

    fun addQuad(
        mat: MatId,
        lx0: Float, y0: Float, lz0: Float,
        lx1: Float, y1: Float, lz1: Float,
        lx2: Float, y2: Float, lz2: Float,
        lx3: Float, y3: Float, lz3: Float,
        u0: Float = 0f, v0: Float = 0f, u1: Float = 1f, v1: Float = 1f,
        sr: Float = 1f, sg: Float = 1f, sb: Float = 1f,
        doubleSided: Boolean = false,
        custom: CustomWorldMat = CustomWorldMat.NONE
    ) {
        val x0 = wx(lx0, lz0); val z0 = wz(lx0, lz0)
        val x1 = wx(lx1, lz1); val z1 = wz(lx1, lz1)
        val x2 = wx(lx2, lz2); val z2 = wz(lx2, lz2)
        val x3 = wx(lx3, lz3); val z3 = wz(lx3, lz3)
        val ux = x1 - x0; val uy = y1 - y0; val uz = z1 - z0
        val vx = x2 - x0; val vy = y2 - y0; val vz = z2 - z0
        var nx = uy * vz - uz * vy
        var ny = uz * vx - ux * vz
        var nz = ux * vy - uy * vx
        val len = max(1e-5f, sqrt(nx * nx + ny * ny + nz * nz))
        nx /= len; ny /= len; nz /= len
        val bk = bucket(mat, custom)
        bk.ensure(if (doubleSided) 8 else 4, if (doubleSided) 12 else 6)
        val lr = lin(sr); val lg = lin(sg); val lb = lin(sb)
        val i0 = bk.pushV(x0, y0, z0, nx, ny, nz, u0, v0, lr, lg, lb)
        val i1 = bk.pushV(x1, y1, z1, nx, ny, nz, u0, v1, lr, lg, lb)
        val i2 = bk.pushV(x2, y2, z2, nx, ny, nz, u1, v1, lr, lg, lb)
        val i3 = bk.pushV(x3, y3, z3, nx, ny, nz, u1, v0, lr, lg, lb)
        bk.pushTri(i0, i1, i2); bk.pushTri(i0, i2, i3)
        if (doubleSided) {
            val j0 = bk.pushV(x0, y0, z0, -nx, -ny, -nz, u0, v0, lr * 0.92f, lg * 0.92f, lb * 0.92f)
            val j1 = bk.pushV(x1, y1, z1, -nx, -ny, -nz, u0, v1, lr * 0.92f, lg * 0.92f, lb * 0.92f)
            val j2 = bk.pushV(x2, y2, z2, -nx, -ny, -nz, u1, v1, lr * 0.92f, lg * 0.92f, lb * 0.92f)
            val j3 = bk.pushV(x3, y3, z3, -nx, -ny, -nz, u1, v0, lr * 0.92f, lg * 0.92f, lb * 0.92f)
            bk.pushTri(j0, j2, j1); bk.pushTri(j0, j3, j2)
        }
    }

    fun addTri(
        mat: MatId,
        lx0: Float, y0: Float, lz0: Float,
        lx1: Float, y1: Float, lz1: Float,
        lx2: Float, y2: Float, lz2: Float,
        sr: Float = 1f, sg: Float = 1f, sb: Float = 1f,
        doubleSided: Boolean = false,
        custom: CustomWorldMat = CustomWorldMat.NONE
    ) {
        val x0 = wx(lx0, lz0); val z0 = wz(lx0, lz0)
        val x1 = wx(lx1, lz1); val z1 = wz(lx1, lz1)
        val x2 = wx(lx2, lz2); val z2 = wz(lx2, lz2)
        val ux = x1 - x0; val uy = y1 - y0; val uz = z1 - z0
        val vx = x2 - x0; val vy = y2 - y0; val vz = z2 - z0
        var nx = uy * vz - uz * vy
        var ny = uz * vx - ux * vz
        var nz = ux * vy - uy * vx
        val len = max(1e-5f, sqrt(nx * nx + ny * ny + nz * nz))
        nx /= len; ny /= len; nz /= len
        val bk = bucket(mat, custom)
        bk.ensure(if (doubleSided) 6 else 3, if (doubleSided) 6 else 3)
        val lr = lin(sr); val lg = lin(sg); val lb = lin(sb)
        val i0 = bk.pushV(x0, y0, z0, nx, ny, nz, 0f, 1f, lr, lg, lb)
        val i1 = bk.pushV(x1, y1, z1, nx, ny, nz, 1f, 1f, lr, lg, lb)
        val i2 = bk.pushV(x2, y2, z2, nx, ny, nz, 0.5f, 0f, lr, lg, lb)
        bk.pushTri(i0, i1, i2)
        if (doubleSided) {
            val j0 = bk.pushV(x0, y0, z0, -nx, -ny, -nz, 0f, 1f, lr * 0.92f, lg * 0.92f, lb * 0.92f)
            val j1 = bk.pushV(x1, y1, z1, -nx, -ny, -nz, 1f, 1f, lr * 0.92f, lg * 0.92f, lb * 0.92f)
            val j2 = bk.pushV(x2, y2, z2, -nx, -ny, -nz, 0.5f, 0f, lr * 0.92f, lg * 0.92f, lb * 0.92f)
            bk.pushTri(j0, j2, j1)
        }
    }

    fun addBox(
        mat: MatId,
        lx0: Float, y0: Float, lz0: Float,
        lx1: Float, y1: Float, lz1: Float,
        sr: Float = 1f, sg: Float = 1f, sb: Float = 1f,
        uTile: Float = 0.25f,
        custom: CustomWorldMat = CustomWorldMat.NONE
    ) {
        val dx = abs(lx1 - lx0) * uTile
        val dy = abs(y1 - y0) * uTile
        val dz = abs(lz1 - lz0) * uTile
        addQuad(mat, lx1, y1, lz1, lx1, y0, lz1, lx1, y0, lz0, lx1, y1, lz0, 0f, 0f, dz, dy, sr, sg, sb, custom = custom)
        addQuad(mat, lx0, y1, lz0, lx0, y0, lz0, lx0, y0, lz1, lx0, y1, lz1, 0f, 0f, dz, dy, sr * 0.91f, sg * 0.91f, sb * 0.91f, custom = custom)
        addQuad(mat, lx0, y1, lz1, lx0, y0, lz1, lx1, y0, lz1, lx1, y1, lz1, 0f, 0f, dx, dy, sr * 0.96f, sg * 0.96f, sb * 0.96f, custom = custom)
        addQuad(mat, lx1, y1, lz0, lx1, y0, lz0, lx0, y0, lz0, lx0, y1, lz0, 0f, 0f, dx, dy, sr * 0.89f, sg * 0.89f, sb * 0.89f, custom = custom)
        addQuad(mat, lx0, y1, lz0, lx0, y1, lz1, lx1, y1, lz1, lx1, y1, lz0, 0f, 0f, dx, dz, minOf(1f, sr * 1.04f), minOf(1f, sg * 1.04f), minOf(1f, sb * 1.04f), custom = custom)
    }

    fun addRotBox(
        mat: MatId,
        cx: Float, y0: Float, cz: Float,
        hx: Float, y1: Float, hz: Float,
        rotY: Float,
        sr: Float = 1f, sg: Float = 1f, sb: Float = 1f,
        uTile: Float = 0.25f,
        custom: CustomWorldMat = CustomWorldMat.NONE
    ) {
        val c = cos(rotY); val s = sin(rotY)
        fun rx(x: Float, z: Float) = cx + x * c + z * s
        fun rz(x: Float, z: Float) = cz - x * s + z * c
        val x0 = rx(-hx, -hz); val z0 = rz(-hx, -hz)
        val x1 = rx(hx, -hz); val z1 = rz(hx, -hz)
        val x2 = rx(hx, hz); val z2 = rz(hx, hz)
        val x3 = rx(-hx, hz); val z3 = rz(-hx, hz)
        val uX = (hx * 2f) * uTile
        val uZ = (hz * 2f) * uTile
        val vY = abs(y1 - y0) * uTile
        addQuad(mat, x1, y1, z1, x1, y0, z1, x0, y0, z0, x0, y1, z0, 0f, 0f, uX, vY, sr * 0.91f, sg * 0.91f, sb * 0.91f, custom = custom)
        addQuad(mat, x2, y1, z2, x2, y0, z2, x1, y0, z1, x1, y1, z1, 0f, 0f, uZ, vY, sr, sg, sb, custom = custom)
        addQuad(mat, x3, y1, z3, x3, y0, z3, x2, y0, z2, x2, y1, z2, 0f, 0f, uX, vY, sr * 0.95f, sg * 0.95f, sb * 0.95f, custom = custom)
        addQuad(mat, x0, y1, z0, x0, y0, z0, x3, y0, z3, x3, y1, z3, 0f, 0f, uZ, vY, sr * 0.88f, sg * 0.88f, sb * 0.88f, custom = custom)
        addQuad(mat, x0, y1, z0, x3, y1, z3, x2, y1, z2, x1, y1, z1, 0f, 0f, uX, uZ, minOf(1f, sr * 1.04f), minOf(1f, sg * 1.04f), minOf(1f, sb * 1.04f), custom = custom)
    }

    fun addBeam(
        mat: MatId,
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        r: Float,
        sr: Float = 1f, sg: Float = 1f, sb: Float = 1f,
        custom: CustomWorldMat = CustomWorldMat.NONE
    ) {
        val dx = x1 - x0; val dy = y1 - y0; val dz = z1 - z0
        val len = sqrt(dx * dx + dy * dy + dz * dz)
        if (len < 1e-4f) return
        val ax = dx / len; val ay = dy / len; val az = dz / len
        val ux = if (abs(ay) < 0.9f) 0f else 1f
        val uy = if (abs(ay) < 0.9f) 1f else 0f
        var bx = ay * 0f - az * uy
        var by = az * ux - ax * 0f
        var bz = ax * uy - ay * ux
        val bl = max(1e-5f, sqrt(bx * bx + by * by + bz * bz))
        bx = (bx / bl) * r; by = (by / bl) * r; bz = (bz / bl) * r
        var cx = ay * bz - az * by
        var cy = az * bx - ax * bz
        var cz = ax * by - ay * bx
        val cl = max(1e-5f, sqrt(cx * cx + cy * cy + cz * cz))
        cx = (cx / cl) * r; cy = (cy / cl) * r; cz = (cz / cl) * r

        val dirs = arrayOf(
            floatArrayOf(bx, by, bz),
            floatArrayOf(cx, cy, cz),
            floatArrayOf(-bx, -by, -bz),
            floatArrayOf(-cx, -cy, -cz)
        )
        val uSpan = len * 0.25f
        for (i in 0 until 4) {
            val dA = dirs[i]; val dB = dirs[(i + 1) and 3]
            val shade = 0.88f + 0.04f * i
            addQuad(
                mat,
                x0 + dA[0], y0 + dA[1], z0 + dA[2],
                x1 + dA[0], y1 + dA[1], z1 + dA[2],
                x1 + dB[0], y1 + dB[1], z1 + dB[2],
                x0 + dB[0], y0 + dB[1], z0 + dB[2],
                0f, 0f, uSpan, 1f,
                sr * shade, sg * shade, sb * shade,
                custom = custom
            )
        }
    }

    fun addCylinder(
        mat: MatId,
        lcx: Float, y0: Float, lcz: Float,
        rBot: Float, rTop: Float, h: Float,
        segs: Int = 10,
        sr: Float = 1f, sg: Float = 1f, sb: Float = 1f,
        capTop: Boolean = true,
        custom: CustomWorldMat = CustomWorldMat.NONE
    ) {
        val y1 = y0 + h
        for (i in 0 until segs) {
            val a0 = (i.toFloat() / segs) * TWO_PI
            val a1 = ((i + 1).toFloat() / segs) * TWO_PI
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            addQuad(
                mat,
                lcx + c0 * rTop, y1, lcz + s0 * rTop,
                lcx + c0 * rBot, y0, lcz + s0 * rBot,
                lcx + c1 * rBot, y0, lcz + s1 * rBot,
                lcx + c1 * rTop, y1, lcz + s1 * rTop,
                i.toFloat() / segs, 0f, (i + 1).toFloat() / segs, max(0.5f, h * 0.25f),
                sr, sg, sb,
                custom = custom
            )
            if (capTop && rTop > 0.01f) {
                addTri(
                    mat,
                    lcx, y1, lcz,
                    lcx + c1 * rTop, y1, lcz + s1 * rTop,
                    lcx + c0 * rTop, y1, lcz + s0 * rTop,
                    minOf(1f, sr * 1.04f), minOf(1f, sg * 1.04f), minOf(1f, sb * 1.04f),
                    custom = custom
                )
            }
        }
    }

    fun addHippedRoof(
        mat: MatId,
        lx0: Float, lz0: Float, lx1: Float, lz1: Float,
        yBase: Float, yTop: Float, insetX: Float, insetZ: Float,
        sr: Float, sg: Float, sb: Float,
        custom: CustomWorldMat = CustomWorldMat.NONE
    ) {
        val ix0 = lx0 + insetX; val ix1 = lx1 - insetX
        val iz0 = lz0 + insetZ; val iz1 = lz1 - insetZ
        addQuad(mat, ix1, yTop, iz1, lx1, yBase, lz1, lx1, yBase, lz0, ix1, yTop, iz0, 0f, 0f, 3.6f, 2.2f, sr, sg, sb, custom = custom)
        addQuad(mat, ix0, yTop, iz0, lx0, yBase, lz0, lx0, yBase, lz1, ix0, yTop, iz1, 0f, 0f, 3.6f, 2.2f, sr * 0.90f, sg * 0.90f, sb * 0.90f, custom = custom)
        addQuad(mat, ix0, yTop, iz1, lx0, yBase, lz1, lx1, yBase, lz1, ix1, yTop, iz1, 0f, 0f, 3.0f, 2.2f, sr * 0.95f, sg * 0.95f, sb * 0.95f, custom = custom)
        addQuad(mat, ix1, yTop, iz0, lx1, yBase, lz0, lx0, yBase, lz0, ix0, yTop, iz0, 0f, 0f, 3.0f, 2.2f, sr * 0.88f, sg * 0.88f, sb * 0.88f, custom = custom)
        addQuad(mat, ix0, yTop, iz0, ix0, yTop, iz1, ix1, yTop, iz1, ix1, yTop, iz0, 0f, 0f, 2.4f, 2.4f, minOf(1f, sr * 1.05f), minOf(1f, sg * 1.05f), minOf(1f, sb * 1.05f), custom = custom)
    }

    fun addShadow(lcx: Float, y: Float, lcz: Float, hw: Float, hd: Float) {
        val x0 = wx(lcx - hw, lcz - hd); val z0 = wz(lcx - hw, lcz - hd)
        val x1 = wx(lcx + hw, lcz - hd); val z1 = wz(lcx + hw, lcz - hd)
        val x2 = wx(lcx + hw, lcz + hd); val z2 = wz(lcx + hw, lcz + hd)
        val x3 = wx(lcx - hw, lcz + hd); val z3 = wz(lcx - hw, lcz + hd)
        if (shadowSize + 30 > shadowVerts.size) shadowVerts = shadowVerts.copyOf(shadowVerts.size * 2)
        fun emit(px: Float, py: Float, pz: Float, u: Float, v: Float) {
            shadowVerts[shadowSize++] = px; shadowVerts[shadowSize++] = py; shadowVerts[shadowSize++] = pz
            shadowVerts[shadowSize++] = u; shadowVerts[shadowSize++] = v
        }
        emit(x0, y, z0, -1f, -1f); emit(x1, y, z1, 1f, -1f); emit(x2, y, z2, 1f, 1f)
        emit(x0, y, z0, -1f, -1f); emit(x2, y, z2, 1f, 1f); emit(x3, y, z3, -1f, 1f)
    }

    /** Multi-pane warm glowing mullioned window mounted on an X-facing facade (+X or -X). */
    fun addMullionedWindowX(
        xWall: Float, yCenter: Float, zCenter: Float,
        w: Float, h: Float, facePlusX: Boolean
    ) {
        val dir = if (facePlusX) 1f else -1f
        val hw = w * 0.5f; val hh = h * 0.5f
        // Carved stone sill + projecting lintel pediment
        addBox(MatId.STONE_LIGHT, xWall - 0.08f, yCenter - hh - 0.18f * ls, zCenter - hw - 0.20f, xWall + dir * 0.34f, yCenter - hh + 0.04f * ls, zCenter + hw + 0.20f, 0.94f, 0.90f, 0.82f, custom = CustomWorldMat.KONTOR_GUILD_STONE)
        addBox(MatId.STONE_LIGHT, xWall - 0.08f, yCenter + hh - 0.02f * ls, zCenter - hw - 0.24f, xWall + dir * 0.38f, yCenter + hh + 0.22f * ls, zCenter + hw + 0.24f, 0.96f, 0.92f, 0.84f, custom = CustomWorldMat.KONTOR_GUILD_STONE)
        // Dark timber outer casing + warm glowing amber glass pane
        val xPane0 = minOf(xWall, xWall + dir * 0.18f)
        val xPane1 = maxOf(xWall, xWall + dir * 0.18f)
        addBox(MatId.CANVAS_COLOR, xPane0, yCenter - hh, zCenter - hw, xPane1, yCenter + hh, zCenter + hw, 1.0f, 0.89f, 0.54f)
        // Crossed timber mullions (vertical center + 2 horizontal bars)
        val xBar0 = minOf(xWall + dir * 0.12f, xWall + dir * 0.24f)
        val xBar1 = maxOf(xWall + dir * 0.12f, xWall + dir * 0.24f)
        addBox(MatId.TIMBER_DARK, xBar0, yCenter - hh, zCenter - 0.06f, xBar1, yCenter + hh, zCenter + 0.06f, 0.36f, 0.24f, 0.14f)
        addBox(MatId.TIMBER_DARK, xBar0, yCenter - 0.05f * ls, zCenter - hw, xBar1, yCenter + 0.05f * ls, zCenter + hw, 0.36f, 0.24f, 0.14f)
    }

    /** Multi-pane warm glowing mullioned window mounted on a Z-facing facade (+Z or -Z). */
    fun addMullionedWindowZ(
        xCenter: Float, yCenter: Float, zWall: Float,
        w: Float, h: Float, facePlusZ: Boolean
    ) {
        val dir = if (facePlusZ) 1f else -1f
        val hw = w * 0.5f; val hh = h * 0.5f
        val zPane0 = minOf(zWall, zWall + dir * 0.16f)
        val zPane1 = maxOf(zWall, zWall + dir * 0.16f)
        addBox(MatId.CANVAS_COLOR, xCenter - hw, yCenter - hh, zPane0, xCenter + hw, yCenter + hh, zPane1, 1.0f, 0.89f, 0.54f)
        val zBar0 = minOf(zWall + dir * 0.10f, zWall + dir * 0.22f)
        val zBar1 = maxOf(zWall + dir * 0.10f, zWall + dir * 0.22f)
        addBox(MatId.TIMBER_DARK, xCenter - 0.05f, yCenter - hh, zBar0, xCenter + 0.05f, yCenter + hh, zBar1, 0.36f, 0.24f, 0.14f)
        addBox(MatId.TIMBER_DARK, xCenter - hw, yCenter - 0.05f * ls, zBar0, xCenter + hw, yCenter + 0.05f * ls, zBar1, 0.36f, 0.24f, 0.14f)
    }

    /** Circular Illuminated Gilded Merchant Trade Clock Dial with 12 markers & forged iron hands. */
    fun addClockDialX(xFace: Float, yCenter: Float, zCenter: Float, radius: Float, facePlusX: Boolean) {
        val dir = if (facePlusX) 1f else -1f
        val segs = 12
        // Gilded outer bezel ring + luminous ivory clock face
        for (i in 0 until segs) {
            val a0 = (i.toFloat() / segs) * TWO_PI
            val a1 = ((i + 1).toFloat() / segs) * TWO_PI
            val rIn = radius * 0.84f
            val rOut = radius
            val z0i = zCenter + cos(a0) * rIn; val y0i = yCenter + sin(a0) * rIn * ls
            val z1i = zCenter + cos(a1) * rIn; val y1i = yCenter + sin(a1) * rIn * ls
            val z0o = zCenter + cos(a0) * rOut; val y0o = yCenter + sin(a0) * rOut * ls
            val z1o = zCenter + cos(a1) * rOut; val y1o = yCenter + sin(a1) * rOut * ls
            // Illuminated dial wedge
            addTri(MatId.CANVAS_COLOR, xFace + dir * 0.06f, yCenter, zCenter, xFace + dir * 0.06f, y0i, z0i, xFace + dir * 0.06f, y1i, z1i, 1.0f, 0.94f, 0.72f, doubleSided = true)
            // Gilded bezel segment (PALACE_GOLD)
            addQuad(MatId.TIMBER_BARN, xFace + dir * 0.12f, y0o, z0o, xFace + dir * 0.12f, y0i, z0i, xFace + dir * 0.12f, y1i, z1i, xFace + dir * 0.12f, y1o, z1o, 0f, 0f, 1f, 0.4f, 0.98f, 0.84f, 0.36f, doubleSided = true, custom = CustomWorldMat.PALACE_GOLD)
        }
        // Forged iron clock hands (10:10 classical presentation!)
        addBeam(MatId.TIMBER_DARK, xFace + dir * 0.16f, yCenter, zCenter, xFace + dir * 0.16f, yCenter + radius * 0.62f * ls, zCenter + radius * 0.34f, 0.055f, 0.24f, 0.26f, 0.30f, custom = CustomWorldMat.SMELTER_IRON)
        addBeam(MatId.TIMBER_DARK, xFace + dir * 0.16f, yCenter, zCenter, xFace + dir * 0.16f, yCenter + radius * 0.44f * ls, zCenter - radius * 0.46f, 0.065f, 0.24f, 0.26f, 0.30f, custom = CustomWorldMat.SMELTER_IRON)
    }

    fun addClockDialZ(xCenter: Float, yCenter: Float, zFace: Float, radius: Float, facePlusZ: Boolean) {
        val dir = if (facePlusZ) 1f else -1f
        val segs = 12
        for (i in 0 until segs) {
            val a0 = (i.toFloat() / segs) * TWO_PI
            val a1 = ((i + 1).toFloat() / segs) * TWO_PI
            val rIn = radius * 0.84f
            val rOut = radius
            val x0i = xCenter + cos(a0) * rIn; val y0i = yCenter + sin(a0) * rIn * ls
            val x1i = xCenter + cos(a1) * rIn; val y1i = yCenter + sin(a1) * rIn * ls
            val x0o = xCenter + cos(a0) * rOut; val y0o = yCenter + sin(a0) * rOut * ls
            val x1o = xCenter + cos(a1) * rOut; val y1o = yCenter + sin(a1) * rOut * ls
            addTri(MatId.CANVAS_COLOR, xCenter, yCenter, zFace + dir * 0.06f, x0i, y0i, zFace + dir * 0.06f, x1i, y1i, zFace + dir * 0.06f, 1.0f, 0.94f, 0.72f, doubleSided = true)
            addQuad(MatId.TIMBER_BARN, x0o, y0o, zFace + dir * 0.12f, x0i, y0i, zFace + dir * 0.12f, x1i, y1i, zFace + dir * 0.12f, x1o, y1o, zFace + dir * 0.12f, 0f, 0f, 1f, 0.4f, 0.98f, 0.84f, 0.36f, doubleSided = true, custom = CustomWorldMat.PALACE_GOLD)
        }
        addBeam(MatId.TIMBER_DARK, xCenter, yCenter, zFace + dir * 0.16f, xCenter + radius * 0.34f, yCenter + radius * 0.62f * ls, zFace + dir * 0.16f, 0.055f, 0.24f, 0.26f, 0.30f, custom = CustomWorldMat.SMELTER_IRON)
        addBeam(MatId.TIMBER_DARK, xCenter, yCenter, zFace + dir * 0.16f, xCenter - radius * 0.46f, yCenter + radius * 0.44f * ls, zFace + dir * 0.16f, 0.065f, 0.24f, 0.26f, 0.30f, custom = CustomWorldMat.SMELTER_IRON)
    }

    /** Spoked wooden wheel (hoist wheel or ship's helm wheel). */
    fun addSpokedWheel(cx: Float, cy: Float, cz: Float, radius: Float, rotY: Float, spokes: Int = 8) {
        val c = cos(rotY); val s = sin(rotY)
        for (i in 0 until spokes) {
            val a0 = (i.toFloat() / spokes) * TWO_PI
            val a1 = ((i + 1).toFloat() / spokes) * TWO_PI
            val r0x = cos(a0) * radius; val r0y = sin(a0) * radius * ls
            val r1x = cos(a1) * radius; val r1y = sin(a1) * radius * ls
            addBeam(MatId.TIMBER_DARK, cx, cy, cz, cx + r0x * c, cy + r0y, cz - r0x * s, 0.055f, 0.54f, 0.38f, 0.24f)
            addBeam(MatId.TIMBER_DARK, cx + r0x * c, cy + r0y, cz - r0x * s, cx + r1x * c, cy + r1y, cz - r1x * s, 0.075f, 0.48f, 0.34f, 0.20f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
        }
    }

    /** Cast-iron twin-horn maritime mooring bollard with multi-turn coiled hemp hawser rope. */
    fun addMooringBollard(lx: Float, y: Float, lz: Float) {
        addCylinder(MatId.TIMBER_DARK, lx, y, lz, 0.44f, 0.42f, 0.18f * ls, 8, 0.46f, 0.48f, 0.52f, custom = CustomWorldMat.SMELTER_IRON)
        addCylinder(MatId.TIMBER_DARK, lx, y + 0.16f * ls, lz, 0.30f, 0.25f, 0.78f * ls, 8, 0.50f, 0.52f, 0.56f, custom = CustomWorldMat.SMELTER_IRON)
        addCylinder(MatId.TIMBER_DARK, lx, y + 0.88f * ls, lz, 0.38f, 0.36f, 0.18f * ls, 8, 0.56f, 0.58f, 0.62f, custom = CustomWorldMat.SMELTER_IRON)
        addBeam(MatId.TIMBER_DARK, lx - 0.50f, y + 0.62f * ls, lz, lx + 0.50f, y + 0.62f * ls, lz, 0.08f, 0.54f, 0.56f, 0.60f, custom = CustomWorldMat.SMELTER_IRON)
        // Coiled hemp hawser rope ring wrapped around base
        addCylinder(MatId.CANVAS_COLOR, lx, y + 0.18f * ls, lz, 0.37f, 0.35f, 0.28f * ls, 8, 0.82f, 0.72f, 0.50f, capTop = false)
    }

    /** Ornate Cast-Iron & Verdigris-Copper Maritime Guild Lantern Post with warm glowing glass. */
    fun addLanternPost(lx: Float, y: Float, lz: Float) {
        addCylinder(MatId.TIMBER_DARK, lx, y, lz, 0.30f, 0.22f, 0.65f * ls, 8, 0.46f, 0.48f, 0.52f, custom = CustomWorldMat.SMELTER_IRON)
        addCylinder(MatId.TIMBER_DARK, lx, y + 0.60f * ls, lz, 0.13f, 0.09f, 2.75f * ls, 6, 0.48f, 0.50f, 0.54f, custom = CustomWorldMat.SMELTER_IRON)
        // Brass gallery collar + warm glowing amber lantern glass + verdigris copper hood + gilded finial
        addCylinder(MatId.TIMBER_BARN, lx, y + 3.22f * ls, lz, 0.36f, 0.28f, 0.16f * ls, 6, 0.96f, 0.82f, 0.36f, custom = CustomWorldMat.PALACE_GOLD)
        addBox(MatId.CANVAS_COLOR, lx - 0.28f, y + 3.36f * ls, lz - 0.28f, lx + 0.28f, y + 4.02f * ls, lz + 0.28f, 1.0f, 0.90f, 0.54f)
        addCylinder(MatId.ROOF_COPPER, lx, y + 4.00f * ls, lz, 0.44f, 0.06f, 0.48f * ls, 6, 0.84f, 0.96f, 0.90f, capTop = false, custom = CustomWorldMat.HARBOR_VERDIGRIS_COPPER)
        addCylinder(MatId.TIMBER_BARN, lx, y + 4.46f * ls, lz, 0.07f, 0.03f, 0.24f * ls, 6, 0.98f, 0.84f, 0.36f, custom = CustomWorldMat.PALACE_GOLD)
    }

    /** Seasoned-oak merchant cargo crate reinforced with forged iron corner straps. */
    fun addCargoCrate(cx: Float, y0: Float, cz: Float, size: Float, rotY: Float = 0f) {
        val h = size * 0.5f
        addRotBox(MatId.TIMBER_BARN, cx, y0, cz, h, y0 + size * ls, h, rotY, 0.86f, 0.74f, 0.58f, uTile = 0.55f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
        addRotBox(MatId.TIMBER_DARK, cx, y0 + size * 0.14f * ls, cz, h + 0.03f, y0 + size * 0.24f * ls, h + 0.03f, rotY, 0.52f, 0.54f, 0.58f, custom = CustomWorldMat.SMELTER_IRON)
        addRotBox(MatId.TIMBER_DARK, cx, y0 + size * 0.76f * ls, cz, h + 0.03f, y0 + size * 0.86f * ls, h + 0.03f, rotY, 0.52f, 0.54f, 0.58f, custom = CustomWorldMat.SMELTER_IRON)
    }

    /** Bulging hooped oak wine/spice barrel (WINERY_OAK_STAVE + SMELTER_IRON hoops). */
    fun addBarrel(cx: Float, y0: Float, cz: Float, r: Float, h: Float) {
        val midY = y0 + h * 0.5f
        addCylinder(MatId.TIMBER_BARN, cx, y0, cz, r * 0.86f, r, h * 0.5f, 8, 0.88f, 0.76f, 0.62f, capTop = false, custom = CustomWorldMat.WINERY_OAK_STAVE)
        addCylinder(MatId.TIMBER_BARN, cx, midY, cz, r, r * 0.86f, h * 0.5f, 8, 0.88f, 0.76f, 0.62f, capTop = true, custom = CustomWorldMat.WINERY_OAK_STAVE)
        addCylinder(MatId.TIMBER_DARK, cx, y0 + h * 0.18f, cz, r * 0.96f, r * 0.98f, h * 0.09f, 8, 0.52f, 0.54f, 0.58f, capTop = false, custom = CustomWorldMat.SMELTER_IRON)
        addCylinder(MatId.TIMBER_DARK, cx, y0 + h * 0.73f, cz, r * 0.98f, r * 0.96f, h * 0.09f, 8, 0.52f, 0.54f, 0.58f, capTop = false, custom = CustomWorldMat.SMELTER_IRON)
    }

    /**
     * 3D Multi-Segment Curved Billowing Linen Sail spanning along X with wind belly along +Z.
     * Clamps sin() >= 0 before pow() to eliminate IEEE 754 float NaN at boundary f=1.0!
     */
    fun addCurvedSailZ(
        cx: Float,
        zYard: Float,
        yBot: Float,
        yTop: Float,
        halfWTop: Float,
        halfWBot: Float,
        bellyZ: Float,
        r: Float,
        g: Float,
        b: Float,
        custom: CustomWorldMat = CustomWorldMat.SHIPYARD_SAILCLOTH
    ) {
        val segX = 6
        val segY = 5
        for (iy in 0 until segY) {
            val v0 = iy.toFloat() / segY
            val v1 = (iy + 1).toFloat() / segY
            val y0 = yBot + (yTop - yBot) * v0
            val y1 = yBot + (yTop - yBot) * v1
            val hw0 = halfWBot + (halfWTop - halfWBot) * v0
            val hw1 = halfWBot + (halfWTop - halfWBot) * v1
            val bv0 = sin(v0 * PI.toFloat()).coerceAtLeast(0f).pow(0.75f)
            val bv1 = sin(v1 * PI.toFloat()).coerceAtLeast(0f).pow(0.75f)
            for (ix in 0 until segX) {
                val u0 = ix.toFloat() / segX
                val u1 = (ix + 1).toFloat() / segX
                val bu0 = sin(u0 * PI.toFloat()).coerceAtLeast(0f).pow(0.55f)
                val bu1 = sin(u1 * PI.toFloat()).coerceAtLeast(0f).pow(0.55f)
                val x00 = cx + (u0 * 2f - 1f) * hw0
                val x10 = cx + (u1 * 2f - 1f) * hw0
                val x01 = cx + (u0 * 2f - 1f) * hw1
                val x11 = cx + (u1 * 2f - 1f) * hw1
                val z00 = zYard + bellyZ * bv0 * bu0
                val z10 = zYard + bellyZ * bv0 * bu1
                val z01 = zYard + bellyZ * bv1 * bu0
                val z11 = zYard + bellyZ * bv1 * bu1
                addQuad(
                    MatId.CANVAS_COLOR,
                    x01, y1, z01,
                    x00, y0, z00,
                    x10, y0, z10,
                    x11, y1, z11,
                    u0, v0, u1, v1,
                    r, g, b,
                    doubleSided = true,
                    custom = custom
                )
            }
        }
    }

    fun build(): WorldTradingPostData {
        for (b in buckets.values) flush(b)
        return WorldTradingPostData(completed, shadowVerts.copyOf(shadowSize))
    }
}

/**
 * Ultra-Detailed Anno 1800 Grand Maritime Trading Post / Kontor ("아노 무역소")
 * Anchored seamlessly along the western riverbank of the southbound eastern river (river_south_sea),
 * directly alongside the Grand Riverfront Harbor ("아노 항구") and Imperial Shipyard ("아노 조선소"),
 * forming a unified 3-estate Imperial Maritime Trade Waterfront.
 *
 * Features:
 * - Dressed granite waterfront seawall (`SHIPYARD_GRANITE_QUAY`) with timber rubbing fenders,
 *   forged iron mooring rings, ornate geometric merchant mosaic plaza (`KONTOR_MOSAIC_PLAZA`),
 *   inlaid gilded compass medallion, cobblestone trade highway ramp (`MARKET_COBBLESTONE`),
 *   balustrades, twin-horn iron bollards, verdigris lanterns & Grand Gilded Merchant Guild Gatehouse
 * - Iconic 3-Story Grand Kontor / Trading Hall ("대무역회관 본관") built with golden-ochre carved
 *   ashlar guild stone (`KONTOR_GUILD_STONE`), textured red brick (`MARKET_BRICK`), classical pilasters,
 *   3 arched trading portals with swung-open oak doors, multi-pane mullioned glowing windows,
 *   triangular riverfront pediment with gilded merchant crest, flowing crimson velvet guild banners
 *   (`RALLY_VELVET_DAMASK`), standing-seam verdigris copper mansard roof (`HARBOR_VERDIGRIS_COPPER`),
 *   and a soaring octagonal 4-face Illuminated Trade-Clock & Open Belfry Bell Tower crowned by a
 *   ribbed copper spire and 4-point gilded compass finial (`PALACE_GOLD`)
 * - North Quay Open-Air Commodity Exchange & Auction Pavilions with striped crimson velvet & woven
 *   linen canopies, piled saffron/paprika/indigo spice sacks, copper urns, hooped wine barrels, and
 *   an ornate Public Brass Weighing Scale Stand with twin hanging copper weighing pans
 * - South Quay Red-Brick Bonded Export Vault & Tally House with terracotta hipped roof
 *   (`VINEYARD_TERRACOTTA_TILE`), stone quoins, cantilevered roof hoist & staged waterfront cargo
 * - 2 Heavy Oak-Planked Trading Piers on cross-braced iron-banded pilings, a Pivoting Pier Cargo
 *   Crane hoisting a cargo crate, and a 9-station Sculpted Royal Merchant Trading Schooner floating
 *   at exact waterY with copper-sheathed hull, gilded trim & 3D curved billowing linen sails
 * - 8 Animated 60fps Trading Post Crew (Chief Factor, Customs Clerks & Trade Porters)
 */
object WorldTradingPostBuilder {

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

    fun buildTradingPost(): WorldTradingPostData {
        val pose = WorldGeography.tradingPostSite
        val ls = WorldGeography.OUTER_LANDMARK_SCALE
        val mb = KontorMeshBuilder(pose)

        val wy = pose.waterY
        val qy = pose.quayY
        val pierY = wy + 1.38f
        val bedFloorY = wy - 12.5f

        // =========================================================================
        // 1. DRESSED GRANITE SEAWALL, GEOMETRIC MOSAIC PLAZA & GILDED GUILD GATEHOUSE
        // =========================================================================
        mb.addBox(MatId.STONE_LIGHT, -36.5f, bedFloorY, -29.5f, 0.4f, qy, 29.5f, 0.88f, 0.86f, 0.82f, uTile = 0.14f, custom = CustomWorldMat.SHIPYARD_GRANITE_QUAY)
        // Bevelled waterfront granite coping curb
        mb.addBox(MatId.STONE_LIGHT, -1.6f, qy - 0.08f, -29.8f, 0.85f, qy + 0.24f * ls, 29.8f, 0.94f, 0.91f, 0.86f, uTile = 0.22f, custom = CustomWorldMat.SHIPYARD_GRANITE_QUAY)
        // Vertical oak seawall rubbing fenders + forged iron mooring rings along river edge
        for (fz in floatArrayOf(-26f, -18f, -6f, 0f, 6f, 18f, 26f)) {
            mb.addBox(MatId.TIMBER_DARK, 0.40f, wy - 1.2f, fz - 0.32f, 0.78f, qy - 0.12f, fz + 0.32f, 0.56f, 0.44f, 0.30f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
            mb.addCylinder(MatId.TIMBER_DARK, 0.52f, qy - 0.85f * ls, fz, 0.22f, 0.22f, 0.16f * ls, 8, 0.56f, 0.58f, 0.62f, capTop = false, custom = CustomWorldMat.SMELTER_IRON)
        }
        // Ornate Geometric Merchant Guild Mosaic Stone Plaza (KONTOR_MOSAIC_PLAZA)
        mb.addBox(MatId.STONE_LIGHT, -34.2f, qy - 0.04f, -27.2f, -1.8f, qy + 0.06f, 27.2f, 0.96f, 0.93f, 0.88f, uTile = 0.16f, custom = CustomWorldMat.KONTOR_MOSAIC_PLAZA)
        // Flush inlaid gilded bronze compass medallion ring in center square (clear for Chief Factor!)
        mb.addCylinder(MatId.TIMBER_BARN, -6.5f, qy + 0.055f, 0.0f, 3.25f, 3.25f, 0.03f, 16, 0.94f, 0.80f, 0.38f, custom = CustomWorldMat.PALACE_GOLD)
        mb.addCylinder(MatId.STONE_LIGHT, -6.5f, qy + 0.075f, 0.0f, 2.75f, 2.75f, 0.025f, 16, 0.94f, 0.90f, 0.84f, custom = CustomWorldMat.KONTOR_MOSAIC_PLAZA)
        mb.addCylinder(MatId.TIMBER_BARN, -6.5f, qy + 0.095f, 0.0f, 0.95f, 0.95f, 0.02f, 12, 0.98f, 0.84f, 0.36f, custom = CustomWorldMat.PALACE_GOLD)

        // Smooth sloped landward cobblestone approach ramp blending quayY into dry terrain trade road
        val rEdgeX = -36.5f
        val rOuterX = -45.5f
        val rampSegs = 4
        for (k in 0 until rampSegs) {
            val zA = -9.5f + k * (19.0f / rampSegs)
            val zB = zA + (19.0f / rampSegs)
            val outYA = WorldGeography.renderedTerrainY(localToWorldX(pose, rOuterX, zA), localToWorldZ(pose, rOuterX, zA)) + 0.12f
            val outYB = WorldGeography.renderedTerrainY(localToWorldX(pose, rOuterX, zB), localToWorldZ(pose, rOuterX, zB)) + 0.12f
            mb.addQuad(MatId.STONE_LIGHT, rOuterX, outYA, zA, rOuterX, outYB, zB, rEdgeX, qy, zB, rEdgeX, qy, zA, 0f, 0f, 2.2f, 1.4f, 0.92f, 0.89f, 0.84f, custom = CustomWorldMat.MARKET_COBBLESTONE)
            if (k == 0) mb.addQuad(MatId.STONE_LIGHT, rOuterX, outYA - 3.0f, zA, rEdgeX, qy - 3.0f, zA, rEdgeX, qy, zA, rOuterX, outYA, zA, 0f, 0f, 1.6f, 1.2f, 0.84f, 0.82f, 0.78f, custom = CustomWorldMat.SHIPYARD_GRANITE_QUAY)
            if (k == rampSegs - 1) mb.addQuad(MatId.STONE_LIGHT, rEdgeX, qy - 3.0f, zB, rOuterX, outYB - 3.0f, zB, rOuterX, outYB, zB, rEdgeX, qy, zB, 0f, 0f, 1.6f, 1.2f, 0.84f, 0.82f, 0.78f, custom = CustomWorldMat.SHIPYARD_GRANITE_QUAY)
        }

        // Grand Gilded Merchant Guild Entry Gatehouse framing the landward entrance (z = -9.8, +9.8)
        for (sz in floatArrayOf(-9.8f, 9.8f)) {
            mb.addBox(MatId.STONE_LIGHT, -38.3f, qy - 2.0f, sz - 1.50f, -34.7f, qy + 0.95f * ls, sz + 1.50f, 0.90f, 0.88f, 0.84f, custom = CustomWorldMat.SHIPYARD_GRANITE_QUAY)
            mb.addBox(MatId.STONE_LIGHT, -38.0f, qy + 0.95f * ls, sz - 1.25f, -35.0f, qy + 4.85f * ls, sz + 1.25f, 0.96f, 0.92f, 0.86f, uTile = 0.24f, custom = CustomWorldMat.KONTOR_GUILD_STONE)
            // Moulded gilded capital & crown cornice
            mb.addBox(MatId.TIMBER_BARN, -38.25f, qy + 4.80f * ls, sz - 1.45f, -34.75f, qy + 5.38f * ls, sz + 1.45f, 0.98f, 0.84f, 0.36f, custom = CustomWorldMat.PALACE_GOLD)
            mb.addLanternPost(-36.5f, qy + 5.38f * ls, sz)
        }
        // Heavy dark-oak & forged-iron overhead guild archway bridge + Crimson & Gold Crest Shield!
        mb.addBox(MatId.TIMBER_DARK, -37.05f, qy + 4.42f * ls, -9.8f, -35.95f, qy + 5.10f * ls, 9.8f, 0.56f, 0.42f, 0.28f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
        mb.addBox(MatId.TIMBER_DARK, -37.12f, qy + 4.35f * ls, -9.6f, -35.88f, qy + 4.48f * ls, 9.6f, 0.54f, 0.56f, 0.60f, custom = CustomWorldMat.SMELTER_IRON)
        // Diagonal timber arch knee-braces supporting gate bridge
        for (side in floatArrayOf(-1f, 1f)) {
            mb.addBeam(MatId.TIMBER_DARK, -36.5f, qy + 2.85f * ls, side * 8.6f, -36.5f, qy + 4.55f * ls, side * 6.4f, 0.22f, 0.54f, 0.40f, 0.26f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
        }
        // Central Crimson Velvet & Gilded Filigree Merchant Crest Shield crowning the gate
        mb.addBox(MatId.TIMBER_BARN, -37.25f, qy + 5.05f * ls, -3.9f, -35.75f, qy + 6.55f * ls, 3.9f, 0.98f, 0.84f, 0.36f, custom = CustomWorldMat.PALACE_GOLD)
        mb.addBox(MatId.CANVAS_COLOR, -37.34f, qy + 5.24f * ls, -3.45f, -35.66f, qy + 6.34f * ls, 3.45f, 0.90f, 0.22f, 0.24f, custom = CustomWorldMat.RALLY_VELVET_DAMASK)
        // Sculpted golden balance emblem centered on shield
        mb.addBox(MatId.TIMBER_BARN, -37.42f, qy + 5.42f * ls, -0.18f, -35.58f, qy + 6.18f * ls, 0.18f, 1.0f, 0.88f, 0.40f, custom = CustomWorldMat.PALACE_GOLD)
        mb.addBox(MatId.TIMBER_BARN, -37.42f, qy + 5.95f * ls, -1.65f, -35.58f, qy + 6.12f * ls, 1.65f, 1.0f, 0.88f, 0.40f, custom = CustomWorldMat.PALACE_GOLD)

        // Sculpted stone quay balustrades with rhythmic balusters & granite cap rail
        for ((zStart, zEnd) in arrayOf(-29.6f to -11.2f, 11.2f to 29.6f)) {
            mb.addBox(MatId.STONE_LIGHT, -36.5f, qy, zStart, -35.2f, qy + 0.34f * ls, zEnd, 0.90f, 0.88f, 0.84f, custom = CustomWorldMat.SHIPYARD_GRANITE_QUAY)
            mb.addBox(MatId.STONE_LIGHT, -36.6f, qy + 1.08f * ls, zStart, -35.1f, qy + 1.28f * ls, zEnd, 0.94f, 0.91f, 0.86f, custom = CustomWorldMat.KONTOR_GUILD_STONE)
            var bz = zStart + 0.8f
            while (bz < zEnd - 0.5f) {
                mb.addCylinder(MatId.STONE_LIGHT, -35.85f, qy + 0.34f * ls, bz, 0.18f, 0.15f, 0.76f * ls, 6, 0.92f, 0.89f, 0.82f, capTop = false, custom = CustomWorldMat.KONTOR_GUILD_STONE)
                bz += 1.65f
            }
        }
        for (bz in floatArrayOf(-24f, -12f, -4f, 4f, 12f, 24f)) mb.addMooringBollard(-1.2f, qy + 0.16f * ls, bz)
        for (lz in floatArrayOf(-22f, -7f, 7f, 22f)) mb.addLanternPost(-3.2f, qy + 0.06f, lz)

        // =========================================================================
        // 2. ICONIC 3-STORY GRAND KONTOR / TRADING HALL & GILDED CLOCK-BELL TOWER
        //    (x: -30.0..-13.5, z: -10.5..10.5 — keeps Chief Factor at (-9.2, 0.0) clear!)
        // =========================================================================
        val kx0 = -30.0f; val kx1 = -13.5f
        val kz0 = -10.5f; val kz1 = 10.5f
        val kH1 = 4.6f * ls; val kH2 = 8.9f * ls; val kH3 = 12.8f * ls
        mb.addShadow(-21.5f, qy + 0.09f, 0f, 10.2f, 12.5f)

        // Stepped dressed granite foundation plinth (SHIPYARD_GRANITE_QUAY)
        mb.addBox(MatId.STONE_LIGHT, kx0 - 0.75f, qy, kz0 - 0.75f, kx1 + 0.75f, qy + 0.65f * ls, kz1 + 0.75f, 0.88f, 0.86f, 0.82f, uTile = 0.18f, custom = CustomWorldMat.SHIPYARD_GRANITE_QUAY)
        mb.addBox(MatId.STONE_LIGHT, kx0 - 0.45f, qy + 0.65f * ls, kz0 - 0.45f, kx1 + 0.45f, qy + 1.25f * ls, kz1 + 0.45f, 0.92f, 0.90f, 0.85f, uTile = 0.20f, custom = CustomWorldMat.SHIPYARD_GRANITE_QUAY)

        // 1st Floor Rusticated Golden-Sandstone Guild Arcade (KONTOR_GUILD_STONE)
        mb.addBox(MatId.STONE_LIGHT, kx0, qy + 1.25f * ls, kz0, kx1, qy + kH1, kz1, 0.96f, 0.93f, 0.88f, uTile = 0.22f, custom = CustomWorldMat.KONTOR_GUILD_STONE)

        // 3 Grand Recessed Arched Waterfront Trading Portals facing river (+X) with oak double doors & keystones!
        for (pz in floatArrayOf(-5.8f, 0f, 5.8f)) {
            // Granite entry steps tight against facade
            mb.addBox(MatId.STONE_LIGHT, kx1 + 0.45f, qy, pz - 2.05f, kx1 + 1.15f, qy + 0.48f * ls, pz + 2.05f, 0.90f, 0.88f, 0.84f, custom = CustomWorldMat.SHIPYARD_GRANITE_QUAY)
            mb.addBox(MatId.STONE_LIGHT, kx1 + 0.05f, qy + 0.48f * ls, pz - 1.85f, kx1 + 0.80f, qy + 0.96f * ls, pz + 1.85f, 0.92f, 0.90f, 0.86f, custom = CustomWorldMat.SHIPYARD_GRANITE_QUAY)
            // Recessed dark vaulted archway interior + iron-strapped oak double doors
            mb.addBox(MatId.TIMBER_DARK, kx1 - 0.15f, qy + 0.96f * ls, pz - 1.55f, kx1 + 0.18f, qy + 3.95f * ls, pz + 1.55f, 0.28f, 0.20f, 0.14f)
            mb.addBox(MatId.TIMBER_BARN, kx1 + 0.04f, qy + 0.96f * ls, pz - 1.42f, kx1 + 0.26f, qy + 3.72f * ls, pz - 0.06f, 0.72f, 0.54f, 0.36f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
            mb.addBox(MatId.TIMBER_BARN, kx1 + 0.04f, qy + 0.96f * ls, pz + 0.06f, kx1 + 0.26f, qy + 3.72f * ls, pz + 1.42f, 0.72f, 0.54f, 0.36f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
            // Forged iron door strap hinges
            for (hy in floatArrayOf(1.65f, 3.05f)) {
                mb.addBox(MatId.TIMBER_DARK, kx1 + 0.24f, qy + hy * ls, pz - 1.38f, kx1 + 0.32f, qy + (hy + 0.14f) * ls, pz + 1.38f, 0.50f, 0.52f, 0.56f, custom = CustomWorldMat.SMELTER_IRON)
            }
            // Flanking stone arcade pilasters, lintel & gilded keystone (PALACE_GOLD)
            mb.addBox(MatId.STONE_LIGHT, kx1 - 0.05f, qy + 1.25f * ls, pz - 2.05f, kx1 + 0.44f, qy + 4.10f * ls, pz - 1.55f, 0.96f, 0.93f, 0.86f, custom = CustomWorldMat.KONTOR_GUILD_STONE)
            mb.addBox(MatId.STONE_LIGHT, kx1 - 0.05f, qy + 1.25f * ls, pz + 1.55f, kx1 + 0.44f, qy + 4.10f * ls, pz + 2.05f, 0.96f, 0.93f, 0.86f, custom = CustomWorldMat.KONTOR_GUILD_STONE)
            mb.addBox(MatId.STONE_LIGHT, kx1 - 0.05f, qy + 3.92f * ls, pz - 2.10f, kx1 + 0.48f, qy + 4.50f * ls, pz + 2.10f, 0.98f, 0.95f, 0.88f, custom = CustomWorldMat.KONTOR_GUILD_STONE)
            mb.addBox(MatId.TIMBER_BARN, kx1 + 0.22f, qy + 3.85f * ls, pz - 0.34f, kx1 + 0.58f, qy + 4.62f * ls, pz + 0.34f, 0.98f, 0.84f, 0.36f, custom = CustomWorldMat.PALACE_GOLD)
        }

        // 2nd Floor Golden-Sandstone Exchange Hall (KONTOR_GUILD_STONE) + Classical Pilasters & Belt Cornice
        mb.addBox(MatId.STONE_LIGHT, kx0 - 0.35f, qy + kH1 - 0.28f * ls, kz0 - 0.35f, kx1 + 0.35f, qy + kH1 + 0.26f * ls, kz1 + 0.35f, 0.96f, 0.93f, 0.88f, custom = CustomWorldMat.HARBOR_LIGHTHOUSE_STONE)
        mb.addBox(MatId.STONE_LIGHT, kx0 + 0.14f, qy + kH1 + 0.26f * ls, kz0 + 0.14f, kx1 - 0.14f, qy + kH2, kz1 - 0.14f, 0.98f, 0.94f, 0.88f, uTile = 0.24f, custom = CustomWorldMat.KONTOR_GUILD_STONE)
        // Rhythmic classical facade pilasters along river (+X) and land (-X) walls
        for (pz in floatArrayOf(-9.6f, -4.8f, 0f, 4.8f, 9.6f)) {
            mb.addBox(MatId.STONE_LIGHT, kx1 - 0.18f, qy + kH1 + 0.26f * ls, pz - 0.42f, kx1 + 0.26f, qy + kH2, pz + 0.42f, 0.98f, 0.95f, 0.88f, custom = CustomWorldMat.HARBOR_LIGHTHOUSE_STONE)
            mb.addBox(MatId.STONE_LIGHT, kx0 - 0.26f, qy + kH1 + 0.26f * ls, pz - 0.42f, kx0 + 0.18f, qy + kH2, pz + 0.42f, 0.94f, 0.91f, 0.84f, custom = CustomWorldMat.HARBOR_LIGHTHOUSE_STONE)
        }

        // 3rd Floor Textured Red-Brick Guild Chamber (MARKET_BRICK) + Corner Stone Quoins & Entablature Cornice
        mb.addBox(MatId.STONE_LIGHT, kx0 - 0.34f, qy + kH2 - 0.28f * ls, kz0 - 0.34f, kx1 + 0.34f, qy + kH2 + 0.30f * ls, kz1 + 0.34f, 0.96f, 0.93f, 0.88f, custom = CustomWorldMat.HARBOR_LIGHTHOUSE_STONE)
        mb.addBox(MatId.WALL_BRICK, kx0 + 0.42f, qy + kH2 + 0.30f * ls, kz0 + 0.42f, kx1 - 0.42f, qy + kH3, kz1 - 0.42f, 0.92f, 0.72f, 0.62f, uTile = 0.28f, custom = CustomWorldMat.MARKET_BRICK)
        // Corner ashlar stone quoins on 3rd floor
        for (qx in floatArrayOf(kx0 + 0.36f, kx1 - 0.36f)) {
            for (qz in floatArrayOf(kz0 + 0.36f, kz1 - 0.36f)) {
                mb.addBox(MatId.STONE_LIGHT, qx - 0.48f, qy + kH2 + 0.30f * ls, qz - 0.48f, qx + 0.48f, qy + kH3, qz + 0.48f, 0.96f, 0.93f, 0.86f, custom = CustomWorldMat.KONTOR_GUILD_STONE)
            }
        }
        // Grand projecting top entablature cornice
        mb.addBox(MatId.STONE_LIGHT, kx0 - 0.46f, qy + kH3 - 0.36f * ls, kz0 - 0.46f, kx1 + 0.46f, qy + kH3 + 0.34f * ls, kz1 + 0.46f, 0.96f, 0.93f, 0.88f, custom = CustomWorldMat.HARBOR_LIGHTHOUSE_STONE)

        // Multi-Pane Glowing Mullioned Windows on 2nd & 3rd Floors (River, Land & Gable Sides)
        for (wz in floatArrayOf(-7.2f, -2.4f, 2.4f, 7.2f)) {
            mb.addMullionedWindowX(kx1 - 0.14f, qy + kH1 + 2.15f * ls, wz, 1.85f, 2.05f * ls, facePlusX = true)
            mb.addMullionedWindowX(kx0 + 0.14f, qy + kH1 + 2.15f * ls, wz, 1.85f, 2.05f * ls, facePlusX = false)
            mb.addMullionedWindowX(kx1 - 0.42f, qy + kH2 + 1.95f * ls, wz, 1.55f, 1.75f * ls, facePlusX = true)
            mb.addMullionedWindowX(kx0 + 0.42f, qy + kH2 + 1.95f * ls, wz, 1.55f, 1.75f * ls, facePlusX = false)
        }
        for (wxPos in floatArrayOf(-25.5f, -18.0f)) {
            mb.addMullionedWindowZ(wxPos, qy + kH1 + 2.15f * ls, kz0 + 0.14f, 1.75f, 2.0f * ls, facePlusZ = false)
            mb.addMullionedWindowZ(wxPos, qy + kH1 + 2.15f * ls, kz1 - 0.14f, 1.75f, 2.0f * ls, facePlusZ = true)
            mb.addMullionedWindowZ(wxPos, qy + kH2 + 1.95f * ls, kz0 + 0.42f, 1.50f, 1.7f * ls, facePlusZ = false)
            mb.addMullionedWindowZ(wxPos, qy + kH2 + 1.95f * ls, kz1 - 0.42f, 1.50f, 1.7f * ls, facePlusZ = true)
        }

        // Triangular Classical Riverfront Pediment with Sculpted Gilded Merchant Crest (PALACE_GOLD)
        val pedBaseY = qy + kH3 + 0.34f * ls
        val pedPeakY = pedBaseY + 2.75f * ls
        mb.addTri(MatId.STONE_LIGHT, kx1 + 0.36f, pedBaseY, -4.6f, kx1 + 0.36f, pedBaseY, 4.6f, kx1 + 0.36f, pedPeakY, 0f, 0.96f, 0.93f, 0.86f, doubleSided = true, custom = CustomWorldMat.KONTOR_GUILD_STONE)
        mb.addBeam(MatId.STONE_LIGHT, kx1 + 0.44f, pedBaseY, -4.85f, kx1 + 0.44f, pedPeakY + 0.18f * ls, 0f, 0.24f, 0.98f, 0.95f, 0.88f, custom = CustomWorldMat.HARBOR_LIGHTHOUSE_STONE)
        mb.addBeam(MatId.STONE_LIGHT, kx1 + 0.44f, pedBaseY, 4.85f, kx1 + 0.44f, pedPeakY + 0.18f * ls, 0f, 0.24f, 0.98f, 0.95f, 0.88f, custom = CustomWorldMat.HARBOR_LIGHTHOUSE_STONE)
        // Gilded circular guild medallion + balance emblem in pediment tympanum
        mb.addBox(MatId.TIMBER_BARN, kx1 + 0.36f, pedBaseY + 0.55f * ls, -1.15f, kx1 + 0.58f, pedBaseY + 1.75f * ls, 1.15f, 0.98f, 0.84f, 0.36f, custom = CustomWorldMat.PALACE_GOLD)

        // Flowing Royal Crimson Velvet & Gold-Trimmed Maritime Trade Guild Banners hanging on Riverfront!
        for (bz in floatArrayOf(-4.8f, 4.8f)) {
            // Forged iron banner crossbar bracket
            mb.addBox(MatId.TIMBER_DARK, kx1 + 0.18f, qy + kH3 - 0.55f * ls, bz - 1.15f, kx1 + 0.46f, qy + kH3 - 0.35f * ls, bz + 1.15f, 0.54f, 0.56f, 0.60f, custom = CustomWorldMat.SMELTER_IRON)
            // Crimson damask banner cloth (RALLY_VELVET_DAMASK) + central gilded stripe (PALACE_GOLD) + swallowtail tip
            mb.addBox(MatId.CANVAS_COLOR, kx1 + 0.24f, qy + kH1 + 0.85f * ls, bz - 0.92f, kx1 + 0.40f, qy + kH3 - 0.48f * ls, bz + 0.92f, 0.92f, 0.20f, 0.22f, custom = CustomWorldMat.RALLY_VELVET_DAMASK)
            mb.addBox(MatId.TIMBER_BARN, kx1 + 0.32f, qy + kH1 + 1.35f * ls, bz - 0.34f, kx1 + 0.46f, qy + kH3 - 1.05f * ls, bz + 0.34f, 0.98f, 0.84f, 0.36f, custom = CustomWorldMat.PALACE_GOLD)
            mb.addTri(MatId.CANVAS_COLOR, kx1 + 0.34f, qy + kH1 + 0.85f * ls, bz - 0.92f, kx1 + 0.34f, qy + kH1 + 0.85f * ls, bz, kx1 + 0.34f, qy + kH1 - 0.15f * ls, bz - 0.72f, 0.88f, 0.18f, 0.20f, doubleSided = true, custom = CustomWorldMat.RALLY_VELVET_DAMASK)
            mb.addTri(MatId.CANVAS_COLOR, kx1 + 0.34f, qy + kH1 + 0.85f * ls, bz, kx1 + 0.34f, qy + kH1 + 0.85f * ls, bz + 0.92f, kx1 + 0.34f, qy + kH1 - 0.15f * ls, bz + 0.72f, 0.88f, 0.18f, 0.20f, doubleSided = true, custom = CustomWorldMat.RALLY_VELVET_DAMASK)
        }

        // Standing-Seam Oxidized Verdigris Copper Hipped Mansard Roof (HARBOR_VERDIGRIS_COPPER) + Gilded Cresting!
        val kRoofTop = kH3 + 4.5f * ls
        mb.addHippedRoof(
            MatId.ROOF_COPPER,
            kx0 - 0.85f, kz0 - 0.85f, kx1 + 0.85f, kz1 + 0.85f,
            qy + kH3 + 0.28f * ls, qy + kRoofTop,
            3.8f, 4.2f,
            0.84f, 0.96f, 0.90f,
            custom = CustomWorldMat.HARBOR_VERDIGRIS_COPPER
        )
        // Gilded mansard roof crest railing & 4 corner urn finials (PALACE_GOLD)
        val rix0 = kx0 - 0.85f + 3.8f; val rix1 = kx1 + 0.85f - 3.8f
        val riz0 = kz0 - 0.85f + 4.2f; val riz1 = kz1 + 0.85f - 4.2f
        mb.addBox(MatId.TIMBER_BARN, rix0, qy + kRoofTop, riz0, rix1, qy + kRoofTop + 0.48f * ls, riz0 + 0.16f, 0.98f, 0.84f, 0.36f, custom = CustomWorldMat.PALACE_GOLD)
        mb.addBox(MatId.TIMBER_BARN, rix0, qy + kRoofTop, riz1 - 0.16f, rix1, qy + kRoofTop + 0.48f * ls, riz1, 0.98f, 0.84f, 0.36f, custom = CustomWorldMat.PALACE_GOLD)
        mb.addBox(MatId.TIMBER_BARN, rix0, qy + kRoofTop, riz0, rix0 + 0.16f, qy + kRoofTop + 0.48f * ls, riz1, 0.98f, 0.84f, 0.36f, custom = CustomWorldMat.PALACE_GOLD)
        mb.addBox(MatId.TIMBER_BARN, rix1 - 0.16f, qy + kRoofTop, riz0, rix1, qy + kRoofTop + 0.48f * ls, riz1, 0.98f, 0.84f, 0.36f, custom = CustomWorldMat.PALACE_GOLD)
        for (fx in floatArrayOf(rix0, rix1)) {
            for (fz in floatArrayOf(riz0, riz1)) {
                mb.addCylinder(MatId.TIMBER_BARN, fx, qy + kRoofTop, fz, 0.24f, 0.08f, 1.15f * ls, 8, 0.98f, 0.84f, 0.36f, custom = CustomWorldMat.PALACE_GOLD)
            }
        }
        // 2 Copper-roofed Dormer Windows peeking from the riverfront mansard slope
        for (dz in floatArrayOf(-5.6f, 5.6f)) {
            mb.addBox(MatId.STONE_LIGHT, kx1 - 2.35f, qy + kH3 + 0.95f * ls, dz - 0.95f, kx1 - 0.85f, qy + kH3 + 2.65f * ls, dz + 0.95f, 0.96f, 0.93f, 0.86f, custom = CustomWorldMat.KONTOR_GUILD_STONE)
            mb.addMullionedWindowX(kx1 - 0.86f, qy + kH3 + 1.80f * ls, dz, 1.25f, 1.25f * ls, facePlusX = true)
            mb.addHippedRoof(MatId.ROOF_COPPER, kx1 - 2.55f, dz - 1.15f, kx1 - 0.65f, dz + 1.15f, qy + kH3 + 2.62f * ls, qy + kH3 + 3.45f * ls, 0.55f, 0.55f, 0.84f, 0.96f, 0.90f, custom = CustomWorldMat.HARBOR_VERDIGRIS_COPPER)
        }

        // Soaring Central Octagonal Gilded Trade-Clock & Open Belfry Bell Tower crowning the Kontor!
        val tcX = (kx0 + kx1) * 0.5f
        val clockBaseY = qy + kRoofTop - 0.35f * ls
        val clockDrumH = 4.25f * ls
        // Octagonal KONTOR_GUILD_STONE clock drum + projecting cornice collar
        mb.addCylinder(MatId.STONE_LIGHT, tcX, clockBaseY, 0f, 3.35f, 3.18f, clockDrumH, 8, 0.96f, 0.93f, 0.86f, custom = CustomWorldMat.KONTOR_GUILD_STONE)
        mb.addCylinder(MatId.STONE_LIGHT, tcX, clockBaseY + clockDrumH - 0.25f * ls, 0f, 3.48f, 3.48f, 0.42f * ls, 8, 0.96f, 0.93f, 0.88f, custom = CustomWorldMat.HARBOR_LIGHTHOUSE_STONE)

        // 4-Sided Circular Illuminated Gilded Trade Clock Dials with Forged Iron Hands!
        val dialY = clockBaseY + clockDrumH * 0.55f
        mb.addClockDialX(tcX + 3.06f, dialY, 0f, 1.32f, facePlusX = true)
        mb.addClockDialX(tcX - 3.06f, dialY, 0f, 1.32f, facePlusX = false)
        mb.addClockDialZ(tcX, dialY, 3.06f, 1.32f, facePlusZ = true)
        mb.addClockDialZ(tcX, dialY, -3.06f, 1.32f, facePlusZ = false)

        // Open 8-Column Arched Belfry Gallery housing a Hanging Gilded Bronze Merchant Exchange Bell!
        val belfryY0 = clockBaseY + clockDrumH + 0.16f * ls
        val belfryH = 2.65f * ls
        val belfryR = 2.48f
        for (i in 0 until 8) {
            val ang = (i.toFloat() / 8f) * (PI * 2.0).toFloat()
            val colX = tcX + cos(ang) * belfryR
            val colZ = sin(ang) * belfryR
            mb.addCylinder(MatId.STONE_LIGHT, colX, belfryY0, colZ, 0.22f, 0.19f, belfryH, 6, 0.96f, 0.93f, 0.88f, custom = CustomWorldMat.HARBOR_LIGHTHOUSE_STONE)
        }
        // Hanging Gilded Bronze Bell (PALACE_GOLD) inside open belfry
        mb.addBox(MatId.TIMBER_DARK, tcX - 0.85f, belfryY0 + belfryH - 0.45f * ls, -0.18f, tcX + 0.85f, belfryY0 + belfryH - 0.15f * ls, 0.18f, 0.50f, 0.36f, 0.22f)
        mb.addCylinder(MatId.TIMBER_BARN, tcX, belfryY0 + 0.55f * ls, 0f, 1.05f, 0.52f, 1.48f * ls, 10, 0.98f, 0.84f, 0.36f, custom = CustomWorldMat.PALACE_GOLD)
        mb.addCylinder(MatId.TIMBER_BARN, tcX, belfryY0 + 0.42f * ls, 0f, 1.18f, 1.05f, 0.22f * ls, 10, 1.0f, 0.88f, 0.40f, capTop = false, custom = CustomWorldMat.PALACE_GOLD)

        // Ribbed Octagonal Verdigris Copper Spire (HARBOR_VERDIGRIS_COPPER) + 4-Point Gilded Compass Finial!
        val spireY0 = belfryY0 + belfryH
        val spireH = 5.65f * ls
        mb.addCylinder(MatId.STONE_LIGHT, tcX, spireY0 - 0.22f * ls, 0f, 3.05f, 3.12f, 0.38f * ls, 8, 0.96f, 0.93f, 0.88f, custom = CustomWorldMat.HARBOR_LIGHTHOUSE_STONE)
        mb.addCylinder(MatId.ROOF_COPPER, tcX, spireY0 + 0.12f * ls, 0f, 3.22f, 0.18f, spireH, 8, 0.84f, 0.96f, 0.90f, capTop = false, custom = CustomWorldMat.HARBOR_VERDIGRIS_COPPER)
        // 8 Gilded spire ribs climbing up the copper cone
        for (i in 0 until 8) {
            val ang = (i.toFloat() / 8f) * (PI * 2.0).toFloat()
            mb.addBeam(MatId.TIMBER_BARN, tcX + cos(ang) * 3.16f, spireY0 + 0.14f * ls, sin(ang) * 3.16f, tcX + cos(ang) * 0.18f, spireY0 + spireH, sin(ang) * 0.18f, 0.07f, 0.98f, 0.84f, 0.36f, custom = CustomWorldMat.PALACE_GOLD)
        }
        // Crowning Gilded Orb & 4-Point Maritime Compass Finial (PALACE_GOLD)
        val finialY0 = spireY0 + spireH
        mb.addCylinder(MatId.TIMBER_BARN, tcX, finialY0 - 0.10f * ls, 0f, 0.42f, 0.42f, 0.55f * ls, 8, 1.0f, 0.86f, 0.38f, custom = CustomWorldMat.PALACE_GOLD)
        mb.addCylinder(MatId.TIMBER_BARN, tcX, finialY0 + 0.40f * ls, 0f, 0.16f, 0.06f, 2.35f * ls, 6, 1.0f, 0.86f, 0.38f, custom = CustomWorldMat.PALACE_GOLD)
        mb.addBox(MatId.TIMBER_BARN, tcX - 0.10f, finialY0 + 1.48f * ls, -1.65f, tcX + 0.10f, finialY0 + 1.88f * ls, 1.65f, 1.0f, 0.88f, 0.38f, custom = CustomWorldMat.PALACE_GOLD)
        mb.addBox(MatId.TIMBER_BARN, tcX - 1.65f, finialY0 + 1.48f * ls, -0.10f, tcX + 1.65f, finialY0 + 1.88f * ls, 0.10f, 1.0f, 0.88f, 0.38f, custom = CustomWorldMat.PALACE_GOLD)

        // =========================================================================
        // 3. NORTH QUAY OPEN-AIR COMMODITY EXCHANGE, AUCTION PAVILIONS & BRASS WEIGHING SCALE
        //    (x: -26..-8, z: -26..-13 — keeps Customs Clerk at (-6.2, -16.8) clear!)
        // =========================================================================
        mb.addShadow(-17.0f, qy + 0.09f, -19.5f, 9.8f, 6.6f)
        for (czOff in floatArrayOf(-23.2f, -16.4f)) {
            // Chamfered oak timber pavilion posts seated on dressed granite plinth blocks + knee-braces
            for (px in floatArrayOf(-24.8f, -17.0f, -9.2f)) {
                for (pz in floatArrayOf(-2.2f, 2.2f)) {
                    mb.addBox(MatId.STONE_LIGHT, px - 0.30f, qy, czOff + pz - 0.30f, px + 0.30f, qy + 0.45f * ls, czOff + pz + 0.30f, 0.90f, 0.88f, 0.84f, custom = CustomWorldMat.SHIPYARD_GRANITE_QUAY)
                    mb.addBox(MatId.TIMBER_BARN, px - 0.18f, qy + 0.45f * ls, czOff + pz - 0.18f, px + 0.18f, qy + 3.45f * ls, czOff + pz + 0.18f, 0.68f, 0.54f, 0.38f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
                    // Diagonal carved knee-brace into eaves beam
                    val dirZ = if (pz < 0f) 1f else -1f
                    mb.addBeam(MatId.TIMBER_DARK, px, qy + 2.55f * ls, czOff + pz, px, qy + 3.35f * ls, czOff + pz + dirZ * 0.85f, 0.09f, 0.54f, 0.40f, 0.26f)
                }
            }
            // Longitudinal timber eaves beams + ridge pole + gilded gable finials
            mb.addBox(MatId.TIMBER_DARK, -25.2f, qy + 3.22f * ls, czOff - 2.32f, -8.8f, qy + 3.48f * ls, czOff - 2.06f, 0.52f, 0.38f, 0.24f)
            mb.addBox(MatId.TIMBER_DARK, -25.2f, qy + 3.22f * ls, czOff + 2.06f, -8.8f, qy + 3.48f * ls, czOff + 2.32f, 0.52f, 0.38f, 0.24f)
            mb.addBox(MatId.TIMBER_DARK, -25.5f, qy + 4.30f * ls, czOff - 0.12f, -8.5f, qy + 4.52f * ls, czOff + 0.12f, 0.52f, 0.38f, 0.24f)
            mb.addCylinder(MatId.TIMBER_BARN, -25.4f, qy + 4.45f * ls, czOff, 0.14f, 0.04f, 0.68f * ls, 6, 0.98f, 0.84f, 0.36f, custom = CustomWorldMat.PALACE_GOLD)
            mb.addCylinder(MatId.TIMBER_BARN, -8.6f, qy + 4.45f * ls, czOff, 0.14f, 0.04f, 0.68f * ls, 6, 0.98f, 0.84f, 0.36f, custom = CustomWorldMat.PALACE_GOLD)

            // Alternating Royal Crimson Velvet (RALLY_VELVET_DAMASK) & Woven Linen (SHIPYARD_SAILCLOTH) striped pitched canopies + scalloped valances!
            for (si in 0 until 6) {
                val sx0 = -25.4f + si * 2.8f
                val sx1 = sx0 + 2.8f
                val isRed = (si % 2 == 0)
                val customMat = if (isRed) CustomWorldMat.RALLY_VELVET_DAMASK else CustomWorldMat.SHIPYARD_SAILCLOTH
                val cr = if (isRed) 0.92f else 0.98f
                val cg = if (isRed) 0.22f else 0.95f
                val cb = if (isRed) 0.24f else 0.88f
                mb.addQuad(MatId.CANVAS_COLOR, sx0, qy + 4.42f * ls, czOff, sx0, qy + 3.24f * ls, czOff + 2.78f, sx1, qy + 3.24f * ls, czOff + 2.78f, sx1, qy + 4.42f * ls, czOff, 0f, 0f, 1f, 1.4f, cr, cg, cb, doubleSided = true, custom = customMat)
                mb.addQuad(MatId.CANVAS_COLOR, sx1, qy + 4.42f * ls, czOff, sx1, qy + 3.24f * ls, czOff - 2.78f, sx0, qy + 3.24f * ls, czOff - 2.78f, sx0, qy + 4.42f * ls, czOff, 0f, 0f, 1f, 1.4f, cr * 0.92f, cg * 0.92f, cb * 0.92f, doubleSided = true, custom = customMat)
                // Hanging awning valance skirt along both eaves
                mb.addQuad(MatId.CANVAS_COLOR, sx0, qy + 3.24f * ls, czOff + 2.78f, sx0, qy + 2.86f * ls, czOff + 2.78f, sx1, qy + 2.86f * ls, czOff + 2.78f, sx1, qy + 3.24f * ls, czOff + 2.78f, 0f, 0f, 1f, 0.4f, cr * 0.95f, cg * 0.95f, cb * 0.95f, doubleSided = true, custom = customMat)
                mb.addQuad(MatId.CANVAS_COLOR, sx1, qy + 3.24f * ls, czOff - 2.78f, sx1, qy + 2.86f * ls, czOff - 2.78f, sx0, qy + 2.86f * ls, czOff - 2.78f, sx0, qy + 3.24f * ls, czOff - 2.78f, 0f, 0f, 1f, 0.4f, cr * 0.88f, cg * 0.88f, cb * 0.88f, doubleSided = true, custom = customMat)
            }

            // Heavy Seasoned-Oak Merchant Display Counters piled with Spice Sacks, Silk Bolts, Hammered Copper Urns & Hooped Wine Barrels!
            mb.addBox(MatId.TIMBER_BARN, -23.8f, qy, czOff - 1.15f, -10.2f, qy + 0.96f * ls, czOff + 1.15f, 0.84f, 0.72f, 0.56f, uTile = 0.35f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
            // Bulging cylindrical spice sacks (saffron gold, crimson paprika, indigo dye, cream cotton)
            mb.addCylinder(MatId.CANVAS_COLOR, -22.2f, qy + 0.96f * ls, czOff - 0.35f, 0.58f, 0.46f, 0.92f * ls, 8, 0.96f, 0.74f, 0.22f, custom = CustomWorldMat.SHIPYARD_SAILCLOTH)
            mb.addCylinder(MatId.CANVAS_COLOR, -21.1f, qy + 0.96f * ls, czOff + 0.35f, 0.54f, 0.42f, 0.84f * ls, 8, 0.98f, 0.80f, 0.28f, custom = CustomWorldMat.SHIPYARD_SAILCLOTH)
            mb.addCylinder(MatId.CANVAS_COLOR, -19.2f, qy + 0.96f * ls, czOff, 0.62f, 0.48f, 0.95f * ls, 8, 0.84f, 0.22f, 0.20f, custom = CustomWorldMat.RALLY_VELVET_DAMASK)
            mb.addCylinder(MatId.CANVAS_COLOR, -16.8f, qy + 0.96f * ls, czOff - 0.25f, 0.58f, 0.46f, 0.88f * ls, 8, 0.24f, 0.46f, 0.82f, custom = CustomWorldMat.SHIPYARD_SAILCLOTH)
            // Hammered Copper Spice Urn (WINERY_COPPER_STILL) & Hooped Oak Wine Cask (WINERY_OAK_STAVE)
            mb.addCylinder(MatId.TIMBER_BARN, -14.6f, qy + 0.96f * ls, czOff + 0.15f, 0.38f, 0.52f, 0.55f * ls, 8, 0.96f, 0.76f, 0.56f, capTop = false, custom = CustomWorldMat.WINERY_COPPER_STILL)
            mb.addCylinder(MatId.TIMBER_BARN, -14.6f, qy + 1.50f * ls, czOff + 0.15f, 0.52f, 0.24f, 0.45f * ls, 8, 0.96f, 0.76f, 0.56f, custom = CustomWorldMat.WINERY_COPPER_STILL)
            mb.addBarrel(-12.2f, qy + 0.96f * ls, czOff, 0.50f, 1.08f * ls)
        }

        // Ornate Public Brass Weighing Scale Stand at (-6.1, -19.5) with Twin Hanging Hammered-Copper Weighing Pans!
        val scX = -6.1f; val scZ = -19.5f
        mb.addCylinder(MatId.STONE_LIGHT, scX, qy, scZ, 1.25f, 1.08f, 0.72f * ls, 8, 0.90f, 0.88f, 0.84f, custom = CustomWorldMat.SHIPYARD_GRANITE_QUAY)
        mb.addCylinder(MatId.TIMBER_BARN, scX, qy + 0.72f * ls, scZ, 0.20f, 0.14f, 3.05f * ls, 8, 0.98f, 0.84f, 0.36f, custom = CustomWorldMat.PALACE_GOLD)
        mb.addCylinder(MatId.TIMBER_BARN, scX, qy + 3.74f * ls, scZ, 0.22f, 0.05f, 0.55f * ls, 6, 1.0f, 0.88f, 0.40f, custom = CustomWorldMat.PALACE_GOLD)
        // Gilded horizontal balance crossbar
        mb.addBox(MatId.TIMBER_BARN, scX - 0.14f, qy + 3.38f * ls, scZ - 1.85f, scX + 0.14f, qy + 3.58f * ls, scZ + 1.85f, 0.98f, 0.84f, 0.36f, custom = CustomWorldMat.PALACE_GOLD)
        // Twin Hanging Hammered-Copper Weighing Pans suspended by 3 brass chains each!
        for ((panDz, panDrop) in arrayOf(-1.62f to 1.65f, 1.62f to 1.85f)) {
            val panZ = scZ + panDz
            val panY = qy + (3.42f - panDrop) * ls
            for (ci in 0 until 3) {
                val ang = ci * (TWO_PI_F / 3f)
                mb.addBeam(MatId.TIMBER_BARN, scX, qy + 3.42f * ls, panZ, scX + cos(ang) * 0.56f, panY, panZ + sin(ang) * 0.56f, 0.03f, 0.96f, 0.82f, 0.34f, custom = CustomWorldMat.PALACE_GOLD)
            }
            mb.addCylinder(MatId.TIMBER_BARN, scX, panY - 0.22f * ls, panZ, 0.36f, 0.62f, 0.24f * ls, 8, 0.96f, 0.74f, 0.52f, custom = CustomWorldMat.WINERY_COPPER_STILL)
        }
        // Golden trade weight on north pan + crimson spice bundle on south pan
        mb.addCylinder(MatId.TIMBER_BARN, scX, qy + 1.78f * ls, scZ - 1.62f, 0.26f, 0.20f, 0.42f * ls, 8, 1.0f, 0.86f, 0.36f, custom = CustomWorldMat.PALACE_GOLD)
        mb.addCylinder(MatId.CANVAS_COLOR, scX, qy + 1.58f * ls, scZ + 1.62f, 0.34f, 0.26f, 0.48f * ls, 8, 0.88f, 0.22f, 0.22f, custom = CustomWorldMat.RALLY_VELVET_DAMASK)

        // =========================================================================
        // 4. SOUTH QUAY RED-BRICK BONDED EXPORT VAULT & TALLY HOUSE (x: -27..-12.5, z: 14.5..25.5)
        //    (keeps Customs Clerk at (-9.5, 17.5) unobstructed!)
        // =========================================================================
        mb.addShadow(-19.5f, qy + 0.09f, 20.0f, 8.6f, 7.0f)
        // Dressed granite foundation plinth
        mb.addBox(MatId.STONE_LIGHT, -26.85f, qy, 14.15f, -12.15f, qy + 0.85f * ls, 25.85f, 0.88f, 0.86f, 0.82f, custom = CustomWorldMat.SHIPYARD_GRANITE_QUAY)
        // Textured red-brick bonded vault walls (MARKET_BRICK) + stone corner quoins & floor belt cornice
        mb.addBox(MatId.WALL_BRICK, -26.5f, qy + 0.85f * ls, 14.5f, -12.5f, qy + 6.6f * ls, 25.5f, 0.92f, 0.72f, 0.62f, uTile = 0.26f, custom = CustomWorldMat.MARKET_BRICK)
        mb.addBox(MatId.STONE_LIGHT, -26.75f, qy + 3.55f * ls, 14.25f, -12.25f, qy + 3.92f * ls, 25.75f, 0.96f, 0.93f, 0.86f, custom = CustomWorldMat.KONTOR_GUILD_STONE)
        mb.addBox(MatId.STONE_LIGHT, -26.80f, qy + 6.32f * ls, 14.20f, -12.20f, qy + 6.72f * ls, 25.80f, 0.96f, 0.93f, 0.86f, custom = CustomWorldMat.HARBOR_LIGHTHOUSE_STONE)
        for (qx in floatArrayOf(-26.5f, -12.5f)) {
            for (qz in floatArrayOf(14.5f, 25.5f)) {
                mb.addBox(MatId.STONE_LIGHT, qx - 0.45f, qy + 0.85f * ls, qz - 0.45f, qx + 0.45f, qy + 6.32f * ls, qz + 0.45f, 0.96f, 0.93f, 0.86f, custom = CustomWorldMat.KONTOR_GUILD_STONE)
            }
        }
        // Iron-strapped double oak vault doors + glowing mullioned tally windows
        mb.addBox(MatId.TIMBER_BARN, -12.55f, qy + 0.85f * ls, 18.4f, -12.28f, qy + 3.45f * ls, 21.6f, 0.72f, 0.56f, 0.38f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
        mb.addBox(MatId.TIMBER_DARK, -12.30f, qy + 1.55f * ls, 18.5f, -12.22f, qy + 1.72f * ls, 21.5f, 0.52f, 0.54f, 0.58f, custom = CustomWorldMat.SMELTER_IRON)
        mb.addBox(MatId.TIMBER_DARK, -12.30f, qy + 2.65f * ls, 18.5f, -12.22f, qy + 2.82f * ls, 21.5f, 0.52f, 0.54f, 0.58f, custom = CustomWorldMat.SMELTER_IRON)
        mb.addBox(MatId.STONE_LIGHT, -12.60f, qy + 3.42f * ls, 18.1f, -12.15f, qy + 3.88f * ls, 21.9f, 0.96f, 0.93f, 0.86f, custom = CustomWorldMat.KONTOR_GUILD_STONE)
        for (wz in floatArrayOf(16.4f, 23.6f)) {
            mb.addMullionedWindowX(-12.50f, qy + 2.25f * ls, wz, 1.45f, 1.55f * ls, facePlusX = true)
            mb.addMullionedWindowX(-12.50f, qy + 5.05f * ls, wz, 1.45f, 1.50f * ls, facePlusX = true)
        }
        mb.addMullionedWindowZ(-22.0f, qy + 5.05f * ls, 14.50f, 1.60f, 1.55f * ls, facePlusZ = false)
        mb.addMullionedWindowZ(-16.8f, qy + 5.05f * ls, 14.50f, 1.60f, 1.55f * ls, facePlusZ = false)

        // Curved Mediterranean Terracotta Hipped Roof (VINEYARD_TERRACOTTA_TILE) + Brick Tally Chimney
        mb.addHippedRoof(
            MatId.ROOF_TERRACOTTA,
            -27.3f, 13.7f, -11.7f, 26.3f,
            qy + 6.68f * ls, qy + 10.6f * ls,
            3.2f, 3.4f,
            0.96f, 0.78f, 0.66f,
            custom = CustomWorldMat.VINEYARD_TERRACOTTA_TILE
        )
        // Brick chimney rising from south slope
        mb.addBox(MatId.WALL_BRICK, -23.5f, qy + 8.4f * ls, 21.8f, -21.9f, qy + 12.2f * ls, 23.4f, 0.88f, 0.66f, 0.56f, custom = CustomWorldMat.MARKET_BRICK)
        mb.addBox(MatId.STONE_LIGHT, -23.7f, qy + 12.1f * ls, 21.6f, -21.7f, qy + 12.48f * ls, 23.6f, 0.94f, 0.91f, 0.84f, custom = CustomWorldMat.HARBOR_LIGHTHOUSE_STONE)

        // Cantilevered Oak Roof Hoist Beam, Iron Pulley Wheel, Taut Cable & Suspended Export Crate
        mb.addBox(MatId.TIMBER_BARN, -12.8f, qy + 5.85f * ls, 19.72f, -8.8f, qy + 6.28f * ls, 20.28f, 0.66f, 0.52f, 0.36f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
        mb.addBeam(MatId.TIMBER_DARK, -12.5f, qy + 4.35f * ls, 20.0f, -10.2f, qy + 5.90f * ls, 20.0f, 0.14f, 0.54f, 0.40f, 0.26f)
        mb.addBox(MatId.TIMBER_DARK, -9.6f, qy + 5.55f * ls, 19.82f, -9.1f, qy + 5.95f * ls, 20.18f, 0.54f, 0.56f, 0.60f, custom = CustomWorldMat.SMELTER_IRON)
        mb.addBeam(MatId.CANVAS_COLOR, -9.35f, qy + 5.60f * ls, 20.0f, -9.35f, qy + 3.95f * ls, 20.0f, 0.045f, 0.82f, 0.74f, 0.54f)
        mb.addCargoCrate(-9.35f, qy + 2.45f * ls, 20.0f, 1.48f, 0.18f)

        // Staged Iron-Bound Export Crates & Hooped Oak Wine Barrels along South Apron (keeping (-9.5, 17.5) clerk clear!)
        for (i in 0 until 4) {
            val cz = 14.8f + i * 2.95f
            mb.addCargoCrate(-6.9f, qy, cz, 1.42f, 0.12f * (i - 1))
            mb.addBarrel(-5.2f, qy, cz + 0.35f, 0.48f, 1.22f * ls)
        }

        // =========================================================================
        // 5. TWO HEAVY OAK TRADING PIERS, PIVOTING PIER CRANE & ROYAL MERCHANT SCHOONER!
        // =========================================================================
        mb.addTradingTimberPier(
            xStart = 0.0f, xEnd = 28.5f, zCenter = -12.0f, halfW = 3.25f,
            qy = qy, pierY = pierY, wy = wy, bedY = bedFloorY, isNorthPier = true
        )
        mb.addTradingTimberPier(
            xStart = 0.0f, xEnd = 28.5f, zCenter = 12.0f, halfW = 3.25f,
            qy = qy, pierY = pierY, wy = wy, bedY = bedFloorY, isNorthPier = false
        )
        // Compact Pivoting Timber & Granite Pier Cargo Crane along North Pier edge reaching over Schooner!
        mb.addTradingPierCrane(crX = 10.6f, pierY = pierY, crZ = -13.55f, boomAngle = -0.82f)

        // Museum-Grade 9-Station Sculpted Royal Merchant Trading Schooner berthed between the two piers!
        mb.addMerchantTradingSchooner(cx = 17.5f, cz = 0.0f, waterY = wy, pierY = pierY)

        return mb.build()
    }

    private const val TWO_PI_F = (PI * 2.0).toFloat()

    fun buildTradingPostWorkerUnitMesh(): TradingPostWorkerUnitMesh {
        val body = WorldTextileCommon.WorkerVertBuf()
        val coat = WorldTextileCommon.WorkerVertBuf()
        val metal = WorldTextileCommon.WorkerVertBuf(defaultBone = 4)

        // Leather merchant boots & tailored trousers
        body.addBox(-0.11f, 0.00f, 0.0f, 0.13f, 0.24f, 0.20f, 0.24f, 0.18f, 0.14f)
        body.addBox(0.11f, 0.00f, 0.0f, 0.13f, 0.24f, 0.20f, 0.24f, 0.18f, 0.14f)
        body.addBox(-0.11f, 0.24f, 0.0f, 0.14f, 0.54f, 0.16f, 0.28f, 0.30f, 0.36f)
        body.addBox(0.11f, 0.24f, 0.0f, 0.14f, 0.54f, 0.16f, 0.28f, 0.30f, 0.36f)
        // Head & dignified Anno merchant tricorne / guild cap
        body.addBox(0.0f, 1.36f, 0.0f, 0.11f, 0.09f, 0.11f, 0.93f, 0.75f, 0.61f)
        body.addBox(0.0f, 1.44f, 0.0f, 0.23f, 0.25f, 0.23f, 0.95f, 0.77f, 0.63f)
        body.addBox(0.0f, 1.66f, 0.0f, 0.38f, 0.06f, 0.38f, 0.22f, 0.22f, 0.26f)
        body.addBox(0.0f, 1.72f, 0.0f, 0.24f, 0.14f, 0.24f, 0.26f, 0.24f, 0.28f)
        body.addBox(-0.22f, 0.88f, 0.14f, 0.10f, 0.10f, 0.26f, 0.93f, 0.75f, 0.61f)
        body.addBox(0.22f, 0.88f, 0.14f, 0.10f, 0.10f, 0.26f, 0.93f, 0.75f, 0.61f)

        // Dynamically tinted merchant guild coat
        coat.addBox(0.0f, 0.74f, 0.0f, 0.42f, 0.62f, 0.28f, 1.0f, 1.0f, 1.0f)
        coat.addBox(-0.26f, 0.94f, 0.02f, 0.12f, 0.38f, 0.14f, 0.94f, 0.94f, 0.94f)
        coat.addBox(0.26f, 0.94f, 0.02f, 0.12f, 0.38f, 0.14f, 0.94f, 0.94f, 0.94f)

        // Brass-bound merchant ledger & trade goods box
        metal.addBox(0.0f, 0.88f, 0.34f, 0.34f, 0.22f, 0.28f, 0.82f, 0.64f, 0.28f)
        metal.addBox(0.0f, 1.02f, 0.34f, 0.28f, 0.06f, 0.24f, 0.96f, 0.92f, 0.80f)

        return TradingPostWorkerUnitMesh(body.toArray(), coat.toArray(), metal.toArray())
    }

    fun buildTradingPostWorkerActors(): List<TradingPostWorkerActor> = listOf(
        // Chief Factor & Customs Clerks welcoming merchant ships & tallying trade auctions
        TradingPostWorkerActor(TradingPostWorkerRole.CHIEF_FACTOR, -9.2f, 0.0f, (PI * 0.5).toFloat(), false, 0.74f, 0.18f, 0.22f, 0.2f, 0),
        TradingPostWorkerActor(TradingPostWorkerRole.CUSTOMS_CLERK, -6.2f, -16.8f, 0.0f, false, 0.24f, 0.42f, 0.66f, 1.4f, 0),
        TradingPostWorkerActor(TradingPostWorkerRole.CUSTOMS_CLERK, -9.5f, 17.5f, (PI * 0.5).toFloat(), false, 0.78f, 0.60f, 0.24f, 2.7f, 0),
        TradingPostWorkerActor(TradingPostWorkerRole.CUSTOMS_CLERK, 15.5f, -12.0f, PI.toFloat(), true, 0.32f, 0.52f, 0.42f, 3.6f, 0),
        // 4 Trade Porters actively walking the merchant square & both trading piers!
        TradingPostWorkerActor(TradingPostWorkerRole.TRADE_PORTER, 0f, 0f, 0f, false, 0.76f, 0.48f, 0.26f, 0.0f, 0),
        TradingPostWorkerActor(TradingPostWorkerRole.TRADE_PORTER, 0f, 0f, 0f, false, 0.36f, 0.56f, 0.72f, 1.8f, 1),
        TradingPostWorkerActor(TradingPostWorkerRole.TRADE_PORTER, 0f, 0f, 0f, true, 0.68f, 0.34f, 0.28f, 0.9f, 2),
        TradingPostWorkerActor(TradingPostWorkerRole.TRADE_PORTER, 0f, 0f, 0f, true, 0.44f, 0.62f, 0.36f, 2.9f, 3)
    )
}
