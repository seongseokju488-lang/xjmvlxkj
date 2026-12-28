package com.example.anno3d

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

data class WorldArsenalMeshData(
    val matChunks: List<WorldMatChunk>,
    val shadowVerts: FloatArray,
    val waterVerts: FloatArray
)

/**
 * Shared Ultra-Precision 3D Architectural, Botanical, Wagon & Arms Primitives
 * for the Anno 1800 Royal Armor Workshop ("아노 갑옷 제작소") and Royal Arrow Workshop ("아노 화살 제작소").
 *
 * Guarantees across both workshops:
 * - Living alpha-cutout trees & foliage via MatId.TREE_LEAVES + CustomWorldMat.NONE (exact locked-village shader & live wind sway).
 * - Realistic 6-pane European casement windows (sky-reflective gradient glass + parted curtains + white sash muntins + stone sills/lintels).
 * - Authentic 4-wheeled European cargo wagon chassis (4 cambered spoked wheels, axles, bolster, C-scroll springs, staked bed, driver seat & lantern).
 * - Sculpted 3D plate-armor mannequins, heraldic shields, horned anvils, bristling arrow quiver barrels, strung yew longbows, and straw targets.
 */
internal class ArsenalMeshBuilder(val ox: Float, val oz: Float) {
    private class Bucket {
        var verts = FloatArray(11 * 128)
        var vCount = 0
        var indices = ShortArray(192)
        var iCount = 0
        var minX = Float.POSITIVE_INFINITY; var maxX = Float.NEGATIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY; var maxY = Float.NEGATIVE_INFINITY
        var minZ = Float.POSITIVE_INFINITY; var maxZ = Float.NEGATIVE_INFINITY

        fun ensureV(add: Int) {
            val need = (vCount + add) * 11
            if (need > verts.size) verts = verts.copyOf(max(need, verts.size * 2))
        }

        fun ensureI(add: Int) {
            val need = iCount + add
            if (need > indices.size) indices = indices.copyOf(max(need, indices.size * 2))
        }

        fun pushVertex(
            x: Float, y: Float, z: Float,
            nx: Float, ny: Float, nz: Float,
            u: Float, v: Float,
            r: Float, g: Float, b: Float
        ): Int {
            ensureV(1)
            val o = vCount * 11
            verts[o] = x; verts[o + 1] = y; verts[o + 2] = z
            verts[o + 3] = nx; verts[o + 4] = ny; verts[o + 5] = nz
            verts[o + 6] = u; verts[o + 7] = v
            verts[o + 8] = r; verts[o + 9] = g; verts[o + 10] = b
            if (x < minX) minX = x; if (x > maxX) maxX = x
            if (y < minY) minY = y; if (y > maxY) maxY = y
            if (z < minZ) minZ = z; if (z > maxZ) maxZ = z
            return vCount++
        }

        fun pushTri(i0: Int, i1: Int, i2: Int) {
            ensureI(3)
            indices[iCount++] = i0.toShort()
            indices[iCount++] = i1.toShort()
            indices[iCount++] = i2.toShort()
        }
    }

    private data class Key(val mat: MatId, val custom: CustomWorldMat)
    private val active = LinkedHashMap<Key, Bucket>(16)
    private val finished = ArrayList<WorldMatChunk>(24)
    private var shadowBuf = FloatArray(5 * 6 * 32)
    private var shadowCount = 0
    private var waterBuf = FloatArray(5 * 6 * 8)
    private var waterCount = 0

    private fun bucket(mat: MatId, custom: CustomWorldMat, needVerts: Int = 24): Bucket {
        val k = Key(mat, custom)
        var b = active[k]
        if (b != null && b.vCount + needVerts > 26000) {
            flushBucket(k, b)
            b = null
        }
        if (b == null) {
            b = Bucket()
            active[k] = b
        }
        return b
    }

    private fun flushBucket(k: Key, b: Bucket) {
        if (b.iCount == 0) return
        val cx = (b.minX + b.maxX) * 0.5f
        val cy = (b.minY + b.maxY) * 0.5f
        val cz = (b.minZ + b.maxZ) * 0.5f
        val dx = (b.maxX - b.minX) * 0.5f
        val dy = (b.maxY - b.minY) * 0.5f
        val dz = (b.maxZ - b.minZ) * 0.5f
        finished.add(
            WorldMatChunk(
                mat = k.mat,
                verts = b.verts.copyOf(b.vCount * 11),
                indices = b.indices.copyOf(b.iCount),
                cx = cx,
                cy = cy,
                cz = cz,
                radius = sqrt(dx * dx + dy * dy + dz * dz) + 1.5f,
                customMat = k.custom
            )
        )
    }

    fun gy(lx: Float, lz: Float): Float = WorldTextileCommon.terrainY(ox + lx, oz + lz)

    fun addShadowQuad(lcx: Float, lcz: Float, hw: Float, hd: Float, darkness: Float = 0.50f) {
        val need = shadowCount + 30
        if (need > shadowBuf.size) shadowBuf = shadowBuf.copyOf(max(need, shadowBuf.size * 2))
        val wx0 = ox + lcx - hw; val wx1 = ox + lcx + hw
        val wz0 = oz + lcz - hd; val wz1 = oz + lcz + hd
        val y00 = WorldTextileCommon.terrainY(wx0, wz0) + 0.06f
        val y10 = WorldTextileCommon.terrainY(wx1, wz0) + 0.06f
        val y11 = WorldTextileCommon.terrainY(wx1, wz1) + 0.06f
        val y01 = WorldTextileCommon.terrainY(wx0, wz1) + 0.06f
        fun put(x: Float, y: Float, z: Float, u: Float, v: Float) {
            val o = shadowCount
            shadowBuf[o] = x; shadowBuf[o + 1] = y; shadowBuf[o + 2] = z
            shadowBuf[o + 3] = u; shadowBuf[o + 4] = v
            shadowCount += 5
        }
        val d = darkness.coerceIn(0.15f, 0.78f)
        put(wx0, y00, wz0, -1f, -d); put(wx1, y10, wz0, 1f, -d); put(wx1, y11, wz1, 1f, d)
        put(wx0, y00, wz0, -1f, -d); put(wx1, y11, wz1, 1f, d); put(wx0, y01, wz1, -1f, d)
    }

    fun addWaterQuad(lcx: Float, wy: Float, lcz: Float, hw: Float, hd: Float) {
        val need = waterCount + 30
        if (need > waterBuf.size) waterBuf = waterBuf.copyOf(max(need, waterBuf.size * 2))
        val x0 = ox + lcx - hw; val x1 = ox + lcx + hw
        val z0 = oz + lcz - hd; val z1 = oz + lcz + hd
        fun put(x: Float, z: Float, u: Float, v: Float) {
            val o = waterCount
            waterBuf[o] = x; waterBuf[o + 1] = wy; waterBuf[o + 2] = z
            waterBuf[o + 3] = u; waterBuf[o + 4] = v
            waterCount += 5
        }
        put(x0, z0, 0f, 0f); put(x1, z0, 1f, 0f); put(x1, z1, 1f, 1f)
        put(x0, z0, 0f, 0f); put(x1, z1, 1f, 1f); put(x0, z1, 0f, 1f)
    }

    fun addQuad(
        mat: MatId,
        lx0: Float, y0: Float, lz0: Float,
        lx1: Float, y1: Float, lz1: Float,
        lx2: Float, y2: Float, lz2: Float,
        lx3: Float, y3: Float, lz3: Float,
        u0: Float, v0: Float, u1: Float, v1: Float,
        r: Float, g: Float, b: Float,
        custom: CustomWorldMat = CustomWorldMat.NONE
    ) {
        val bk = bucket(mat, custom, 4)
        val e1x = lx1 - lx0; val e1y = y1 - y0; val e1z = lz1 - lz0
        val e2x = lx2 - lx0; val e2y = y2 - y0; val e2z = lz2 - lz0
        var nx = e1y * e2z - e1z * e2y
        var ny = e1z * e2x - e1x * e2z
        var nz = e1x * e2y - e1y * e2x
        val inv = 1f / max(1e-5f, sqrt(nx * nx + ny * ny + nz * nz))
        nx *= inv; ny *= inv; nz *= inv
        val i0 = bk.pushVertex(ox + lx0, y0, oz + lz0, nx, ny, nz, u0, v0, r, g, b)
        val i1 = bk.pushVertex(ox + lx1, y1, oz + lz1, nx, ny, nz, u1, v0, r, g, b)
        val i2 = bk.pushVertex(ox + lx2, y2, oz + lz2, nx, ny, nz, u1, v1, r, g, b)
        val i3 = bk.pushVertex(ox + lx3, y3, oz + lz3, nx, ny, nz, u0, v1, r, g, b)
        bk.pushTri(i0, i1, i2); bk.pushTri(i0, i2, i3)
    }

    fun addGradientQuad(
        mat: MatId,
        lx0: Float, y0: Float, lz0: Float,
        lx1: Float, y1: Float, lz1: Float,
        lx2: Float, y2: Float, lz2: Float,
        lx3: Float, y3: Float, lz3: Float,
        rBot: Float, gBot: Float, bBot: Float,
        rTop: Float, gTop: Float, bTop: Float,
        custom: CustomWorldMat = CustomWorldMat.NONE
    ) {
        val bk = bucket(mat, custom, 4)
        val e1x = lx1 - lx0; val e1y = y1 - y0; val e1z = lz1 - lz0
        val e2x = lx2 - lx0; val e2y = y2 - y0; val e2z = lz2 - lz0
        var nx = e1y * e2z - e1z * e2y
        var ny = e1z * e2x - e1x * e2z
        var nz = e1x * e2y - e1y * e2x
        val inv = 1f / max(1e-5f, sqrt(nx * nx + ny * ny + nz * nz))
        nx *= inv; ny *= inv; nz *= inv
        val i0 = bk.pushVertex(ox + lx0, y0, oz + lz0, nx, ny, nz, 0f, 0f, rBot, gBot, bBot)
        val i1 = bk.pushVertex(ox + lx1, y1, oz + lz1, nx, ny, nz, 1f, 0f, rBot, gBot, bBot)
        val i2 = bk.pushVertex(ox + lx2, y2, oz + lz2, nx, ny, nz, 1f, 1f, rTop, gTop, bTop)
        val i3 = bk.pushVertex(ox + lx3, y3, oz + lz3, nx, ny, nz, 0f, 1f, rTop, gTop, bTop)
        bk.pushTri(i0, i1, i2); bk.pushTri(i0, i2, i3)
    }

    fun addTerrainPavingQuad(
        mat: MatId,
        lx0: Float, lz0: Float, lx1: Float, lz1: Float,
        yOffset: Float, uvScale: Float,
        r: Float, g: Float, b: Float,
        custom: CustomWorldMat = CustomWorldMat.NONE,
        subX: Int = 4, subZ: Int = 4
    ) {
        val bk = bucket(mat, custom, (subX + 1) * (subZ + 1))
        val cols = subX + 1
        val start = bk.vCount
        for (iz in 0..subZ) {
            val tz = iz.toFloat() / subZ
            val lz = lz0 + (lz1 - lz0) * tz
            for (ix in 0..subX) {
                val tx = ix.toFloat() / subX
                val lx = lx0 + (lx1 - lx0) * tx
                val y = gy(lx, lz) + yOffset
                bk.pushVertex(ox + lx, y, oz + lz, 0f, 1f, 0f, (lx - lx0) * uvScale, (lz - lz0) * uvScale, r, g, b)
            }
        }
        for (iz in 0 until subZ) {
            for (ix in 0 until subX) {
                val v00 = start + iz * cols + ix
                val v10 = v00 + 1
                val v01 = v00 + cols
                val v11 = v01 + 1
                bk.pushTri(v00, v01, v11); bk.pushTri(v00, v11, v10)
            }
        }
    }

    fun addBox(
        mat: MatId,
        lcx: Float, y0: Float, lcz: Float,
        w: Float, h: Float, d: Float,
        r: Float, g: Float, b: Float,
        uvScale: Float = 0.45f,
        custom: CustomWorldMat = CustomWorldMat.NONE
    ) {
        val hw = w * 0.5f; val hd = d * 0.5f
        val x0 = lcx - hw; val x1 = lcx + hw
        val z0 = lcz - hd; val z1 = lcz + hd
        val y1 = y0 + h
        val uw = max(0.25f, w * uvScale)
        val uh = max(0.25f, h * uvScale)
        val ud = max(0.25f, d * uvScale)
        addQuad(mat, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, 0f, 0f, uw, ud, r * 1.04f, g * 1.04f, b * 1.03f, custom)
        addQuad(mat, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 0f, 0f, uw, uh, r, g, b, custom)
        addQuad(mat, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 0f, 0f, uw, uh, r * 0.88f, g * 0.88f, b * 0.90f, custom)
        addQuad(mat, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, 0f, 0f, ud, uh, r * 0.94f, g * 0.94f, b * 0.94f, custom)
        addQuad(mat, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, 0f, 0f, ud, uh, r * 0.90f, g * 0.90f, b * 0.92f, custom)
    }

    fun addRotatedBox(
        mat: MatId,
        lcx: Float, y0: Float, lcz: Float,
        w: Float, h: Float, d: Float,
        yawRad: Float,
        r: Float, g: Float, b: Float,
        uvScale: Float = 0.5f,
        custom: CustomWorldMat = CustomWorldMat.NONE
    ) {
        val cs = cos(yawRad); val sn = sin(yawRad)
        val hw = w * 0.5f; val hd = d * 0.5f
        fun rx(lx: Float, lz: Float) = lcx + lx * cs - lz * sn
        fun rz(lx: Float, lz: Float) = lcz + lx * sn + lz * cs
        val p0x = rx(-hw, -hd); val p0z = rz(-hw, -hd)
        val p1x = rx(hw, -hd); val p1z = rz(hw, -hd)
        val p2x = rx(hw, hd); val p2z = rz(hw, hd)
        val p3x = rx(-hw, hd); val p3z = rz(-hw, hd)
        val y1 = y0 + h
        val uw = max(0.25f, w * uvScale); val ud = max(0.25f, d * uvScale); val uh = max(0.25f, h * uvScale)
        addQuad(mat, p3x, y1, p3z, p2x, y1, p2z, p1x, y1, p1z, p0x, y1, p0z, 0f, 0f, uw, ud, r * 1.04f, g * 1.04f, b * 1.03f, custom)
        addQuad(mat, p3x, y0, p3z, p2x, y0, p2z, p2x, y1, p2z, p3x, y1, p3z, 0f, 0f, uw, uh, r, g, b, custom)
        addQuad(mat, p1x, y0, p1z, p0x, y0, p0z, p0x, y1, p0z, p1x, y1, p1z, 0f, 0f, uw, uh, r * 0.88f, g * 0.88f, b * 0.90f, custom)
        addQuad(mat, p2x, y0, p2z, p1x, y0, p1z, p1x, y1, p1z, p2x, y1, p2z, 0f, 0f, ud, uh, r * 0.94f, g * 0.94f, b * 0.94f, custom)
        addQuad(mat, p0x, y0, p0z, p3x, y0, p3z, p3x, y1, p3z, p0x, y1, p0z, 0f, 0f, ud, uh, r * 0.90f, g * 0.90f, b * 0.92f, custom)
    }

    fun addTaperedBox(
        mat: MatId,
        lcx: Float, y0: Float, lcz: Float,
        wBot: Float, dBot: Float, wTop: Float, dTop: Float, h: Float,
        r: Float, g: Float, b: Float,
        uvScale: Float = 0.5f,
        custom: CustomWorldMat = CustomWorldMat.NONE
    ) {
        val hwb = wBot * 0.5f; val hdb = dBot * 0.5f
        val hwt = wTop * 0.5f; val hdt = dTop * 0.5f
        val y1 = y0 + h
        val uw = max(0.25f, max(wBot, wTop) * uvScale)
        val ud = max(0.25f, max(dBot, dTop) * uvScale)
        val uh = max(0.25f, h * uvScale)
        if (wTop > 0.01f && dTop > 0.01f) {
            addQuad(mat, lcx - hwt, y1, lcz + hdt, lcx + hwt, y1, lcz + hdt, lcx + hwt, y1, lcz - hdt, lcx - hwt, y1, lcz - hdt, 0f, 0f, uw, ud, r * 1.05f, g * 1.05f, b * 1.04f, custom)
        }
        addQuad(mat, lcx - hwb, y0, lcz + hdb, lcx + hwb, y0, lcz + hdb, lcx + hwt, y1, lcz + hdt, lcx - hwt, y1, lcz + hdt, 0f, 0f, uw, uh, r, g, b, custom)
        addQuad(mat, lcx + hwb, y0, lcz - hdb, lcx - hwb, y0, lcz - hdb, lcx - hwt, y1, lcz - hdt, lcx + hwt, y1, lcz - hdt, 0f, 0f, uw, uh, r * 0.88f, g * 0.88f, b * 0.90f, custom)
        addQuad(mat, lcx + hwb, y0, lcz + hdb, lcx + hwb, y0, lcz - hdb, lcx + hwt, y1, lcz - hdt, lcx + hwt, y1, lcz + hdt, 0f, 0f, ud, uh, r * 0.94f, g * 0.94f, b * 0.94f, custom)
        addQuad(mat, lcx - hwb, y0, lcz - hdb, lcx - hwb, y0, lcz + hdb, lcx - hwt, y1, lcz + hdt, lcx - hwt, y1, lcz - hdt, 0f, 0f, ud, uh, r * 0.90f, g * 0.90f, b * 0.92f, custom)
    }

    fun addBeam(
        mat: MatId,
        lx0: Float, y0: Float, lz0: Float,
        lx1: Float, y1: Float, lz1: Float,
        r0: Float, r1: Float, segs: Int,
        r: Float, g: Float, b: Float,
        custom: CustomWorldMat = CustomWorldMat.NONE,
        capEnds: Boolean = false
    ) {
        val dx = lx1 - lx0; val dy = y1 - y0; val dz = lz1 - lz0
        val len = sqrt(dx * dx + dy * dy + dz * dz)
        if (len < 1e-4f) return
        val ax = dx / len; val ay = dy / len; val az = dz / len
        val refX = if (abs(ay) < 0.9f) 0f else 1f
        val refY = if (abs(ay) < 0.9f) 1f else 0f
        var ux = refY * az; var uy = -refX * az; var uz = refX * ay - refY * ax
        val uLen = max(1e-5f, sqrt(ux * ux + uy * uy + uz * uz))
        ux /= uLen; uy /= uLen; uz /= uLen
        val vx = ay * uz - az * uy; val vy = az * ux - ax * uz; val vz = ax * uy - ay * ux

        val bk = bucket(mat, custom, (segs + 1) * 2 + if (capEnds) segs * 2 + 2 else 0)
        val ringStart = bk.vCount
        val twoPi = (PI * 2.0).toFloat()
        for (i in 0..segs) {
            val ang = i.toFloat() / segs * twoPi
            val cs = cos(ang); val sn = sin(ang)
            val nx = ux * cs + vx * sn; val ny = uy * cs + vy * sn; val nz = uz * cs + vz * sn
            val u = i.toFloat() / segs * 2f
            bk.pushVertex(ox + lx0 + nx * r0, y0 + ny * r0, oz + lz0 + nz * r0, nx, ny, nz, u, 0f, r, g, b)
            bk.pushVertex(ox + lx1 + nx * r1, y1 + ny * r1, oz + lz1 + nz * r1, nx, ny, nz, u, len * 0.6f, r * 1.03f, g * 1.03f, b * 1.02f)
        }
        for (i in 0 until segs) {
            val a0 = ringStart + i * 2; val a1 = a0 + 1; val b0 = a0 + 2; val b1 = a0 + 3
            bk.pushTri(a0, b0, b1); bk.pushTri(a0, b1, a1)
        }
        if (capEnds) {
            val cEnd = bk.pushVertex(ox + lx1, y1, oz + lz1, ax, ay, az, 0.5f, 0.5f, r * 1.04f, g * 1.04f, b * 1.04f)
            val cStart = bk.pushVertex(ox + lx0, y0, oz + lz0, -ax, -ay, -az, 0.5f, 0.5f, r * 0.90f, g * 0.90f, b * 0.90f)
            for (i in 0 until segs) {
                val p0 = ringStart + i * 2 + 1; val p1 = ringStart + (i + 1) * 2 + 1
                bk.pushTri(cEnd, p0, p1)
                val q0 = ringStart + i * 2; val q1 = ringStart + (i + 1) * 2
                bk.pushTri(cStart, q1, q0)
            }
        }
    }

    fun addCylinder(
        mat: MatId,
        lcx: Float, y0: Float, lcz: Float,
        rBot: Float, rTop: Float, h: Float, segs: Int,
        r: Float, g: Float, b: Float,
        custom: CustomWorldMat = CustomWorldMat.NONE,
        capTop: Boolean = true
    ) {
        val bk = bucket(mat, custom, (segs + 1) * 2 + if (capTop) segs + 2 else 0)
        val y1 = y0 + h
        val start = bk.vCount
        val twoPi = (PI * 2.0).toFloat()
        for (i in 0..segs) {
            val a = i.toFloat() / segs * twoPi
            val cs = cos(a); val sn = sin(a)
            val u = i.toFloat() / segs * 2f
            bk.pushVertex(ox + lcx + cs * rBot, y0, oz + lcz + sn * rBot, cs, 0.12f, sn, u, 0f, r * 0.92f, g * 0.92f, b * 0.93f)
            bk.pushVertex(ox + lcx + cs * rTop, y1, oz + lcz + sn * rTop, cs, 0.12f, sn, u, h * 0.65f, r * 1.03f, g * 1.03f, b * 1.02f)
        }
        for (i in 0 until segs) {
            val a0 = start + i * 2; val a1 = a0 + 1; val b0 = a0 + 2; val b1 = a0 + 3
            bk.pushTri(a0, b0, b1); bk.pushTri(a0, b1, a1)
        }
        if (capTop && rTop > 0.005f) {
            val tc = bk.pushVertex(ox + lcx, y1, oz + lcz, 0f, 1f, 0f, 0.5f, 0.5f, r * 1.06f, g * 1.06f, b * 1.05f)
            for (i in 0 until segs) {
                val p0 = start + i * 2 + 1; val p1 = start + (i + 1) * 2 + 1
                bk.pushTri(tc, p1, p0)
            }
        }
    }

    fun addCone(
        mat: MatId,
        lcx: Float, y0: Float, lcz: Float,
        radius: Float, h: Float, segs: Int,
        r: Float, g: Float, b: Float,
        custom: CustomWorldMat = CustomWorldMat.NONE
    ) {
        val bk = bucket(mat, custom, segs * 3)
        val y1 = y0 + h
        val twoPi = (PI * 2.0).toFloat()
        for (i in 0 until segs) {
            val a0 = i.toFloat() / segs * twoPi
            val a1 = (i + 1).toFloat() / segs * twoPi
            val am = (a0 + a1) * 0.5f
            val nx = cos(am) * 0.85f; val ny = 0.52f; val nz = sin(am) * 0.85f
            val i0 = bk.pushVertex(ox + lcx + cos(a0) * radius, y0, oz + lcz + sin(a0) * radius, nx, ny, nz, 0f, 0f, r * 0.94f, g * 0.94f, b * 0.94f)
            val i1 = bk.pushVertex(ox + lcx + cos(a1) * radius, y0, oz + lcz + sin(a1) * radius, nx, ny, nz, 1f, 0f, r * 0.94f, g * 0.94f, b * 0.94f)
            val i2 = bk.pushVertex(ox + lcx, y1, oz + lcz, nx, ny, nz, 0.5f, 1f, r * 1.06f, g * 1.06f, b * 1.05f)
            bk.pushTri(i0, i1, i2)
        }
    }

    fun addSphere(
        mat: MatId,
        lcx: Float, cy: Float, lcz: Float,
        rx: Float, ry: Float, rz: Float,
        rings: Int, segs: Int,
        r: Float, g: Float, b: Float,
        custom: CustomWorldMat = CustomWorldMat.NONE,
        uvRepeat: Float = 1.6f
    ) {
        val bk = bucket(mat, custom, (rings + 1) * (segs + 1))
        val start = bk.vCount
        val cols = segs + 1
        for (ri in 0..rings) {
            val phi = -PI.toFloat() * 0.5f + PI.toFloat() * ri / rings
            val cp = cos(phi); val sp = sin(phi)
            val shade = 0.78f + 0.28f * (sp * 0.5f + 0.5f)
            for (si in 0..segs) {
                val th = (PI * 2.0).toFloat() * si / segs
                val ct = cos(th); val st = sin(th)
                val nx = cp * ct; val ny = sp; val nz = cp * st
                bk.pushVertex(
                    ox + lcx + nx * rx, cy + ny * ry, oz + lcz + nz * rz,
                    nx, ny, nz,
                    si.toFloat() / segs * uvRepeat, ri.toFloat() / rings * uvRepeat,
                    r * shade, g * shade, b * shade
                )
            }
        }
        for (ri in 0 until rings) {
            for (si in 0 until segs) {
                val a = start + ri * cols + si
                val b0 = a + 1
                val c = a + cols
                val d = c + 1
                bk.pushTri(a, c, d); bk.pushTri(a, d, b0)
            }
        }
    }

    fun addDisk(
        mat: MatId,
        lcx: Float, cy: Float, lcz: Float,
        radius: Float, segs: Int,
        nx: Float, ny: Float, nz: Float,
        r: Float, g: Float, b: Float,
        custom: CustomWorldMat = CustomWorldMat.NONE
    ) {
        val refX = if (abs(ny) < 0.9f) 0f else 1f
        val refY = if (abs(ny) < 0.9f) 1f else 0f
        var ux = refY * nz; var uy = -refX * nz; var uz = refX * ny - refY * nx
        val uLen = max(1e-5f, sqrt(ux * ux + uy * uy + uz * uz))
        ux /= uLen; uy /= uLen; uz /= uLen
        val vx = ny * uz - nz * uy; val vy = nz * ux - nx * uz; val vz = nx * uy - ny * ux
        val bk = bucket(mat, custom, segs + 2)
        val c = bk.pushVertex(ox + lcx, cy, oz + lcz, nx, ny, nz, 0.5f, 0.5f, r, g, b)
        val start = bk.vCount
        val twoPi = (PI * 2.0).toFloat()
        for (i in 0..segs) {
            val a = i.toFloat() / segs * twoPi
            val cs = cos(a); val sn = sin(a)
            bk.pushVertex(
                ox + lcx + (ux * cs + vx * sn) * radius,
                cy + (uy * cs + vy * sn) * radius,
                oz + lcz + (uz * cs + vz * sn) * radius,
                nx, ny, nz, 0.5f + 0.5f * cs, 0.5f + 0.5f * sn, r, g, b
            )
        }
        for (i in 0 until segs) {
            bk.pushTri(c, start + i, start + i + 1)
        }
    }

    /** Clean frosted-glass wrought-iron courtyard lantern (NO molten lava texture!). */
    fun addWroughtIronLantern(
        lx: Float, y0: Float, lz: Float,
        scale: Float = 1.0f,
        warmTint: Boolean = true
    ) {
        val h = 0.42f * scale
        val rBot = 0.12f * scale
        val rTop = 0.16f * scale
        addCylinder(MatId.CANVAS_COLOR, lx, y0 - 0.04f * scale, lz, rBot * 0.95f, rBot * 1.15f, 0.055f * scale, 6, 0.24f, 0.26f, 0.30f, CustomWorldMat.SMELTER_IRON)
        val gr = if (warmTint) 0.98f else 0.92f
        val gg = if (warmTint) 0.92f else 0.95f
        val gb = if (warmTint) 0.78f else 0.98f
        addCylinder(MatId.CANVAS_COLOR, lx, y0 + 0.015f * scale, lz, rBot * 0.88f, rTop * 0.88f, h, 6, gr, gg, gb, CustomWorldMat.NONE, capTop = false)
        for (k in 0 until 4) {
            val ang = k * (PI * 0.5).toFloat() + 0.785f
            val cs = cos(ang); val sn = sin(ang)
            addBeam(MatId.CANVAS_COLOR, lx + cs * rBot, y0, lz + sn * rBot, lx + cs * rTop, y0 + h + 0.02f * scale, lz + sn * rTop, 0.014f * scale, 0.014f * scale, 4, 0.24f, 0.26f, 0.30f, CustomWorldMat.SMELTER_IRON)
        }
        addCone(MatId.CANVAS_COLOR, lx, y0 + h + 0.01f * scale, lz, rTop * 1.24f, 0.20f * scale, 6, 0.24f, 0.26f, 0.30f, CustomWorldMat.SMELTER_IRON)
        addSphere(MatId.CANVAS_COLOR, lx, y0 + h + 0.23f * scale, lz, 0.045f * scale, 0.045f * scale, 0.045f * scale, 3, 5, 0.86f, 0.72f, 0.32f, CustomWorldMat.PALACE_GOLD)
    }

    /**
     * Photorealistic Recessed 6-Pane European Casement Window facing ±Z.
     * Features: carved limestone sill + sill brackets + keystone lintel, recessed dark timber frame,
     * smooth sky-reflective gradient glass + diagonal sunlit glare + parted interior curtains,
     * white-painted 6-pane sash muntins, and either wrought-iron forge grille OR olive louvered shutters + flower box.
     */
    fun addCasementWindowZ(
        wx: Float, wy: Float, wz: Float,
        w: Float, h: Float,
        facingSouth: Boolean,
        ironGrille: Boolean = false,
        withShutters: Boolean = true,
        withFlowerBox: Boolean = false
    ) {
        val s = if (facingSouth) 1f else -1f
        val hw = w * 0.5f; val hh = h * 0.5f
        val frameZ = wz + s * 0.07f
        val glassZ = wz + s * 0.085f
        val sashZ = wz + s * 0.115f
        val sillZ = wz + s * 0.16f

        // Carved limestone sill + 2 corbel brackets + lintel & keystone
        addBox(MatId.STONE_LIGHT, wx, wy - hh - 0.16f, sillZ, w + 0.34f, 0.15f, 0.30f, 0.96f, 0.94f, 0.89f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        addBox(MatId.STONE_LIGHT, wx - hw + 0.08f, wy - hh - 0.30f, wz + s * 0.12f, 0.16f, 0.16f, 0.22f, 0.92f, 0.89f, 0.84f, 0.6f, CustomWorldMat.PALACE_LIMESTONE)
        addBox(MatId.STONE_LIGHT, wx + hw - 0.08f, wy - hh - 0.30f, wz + s * 0.12f, 0.16f, 0.16f, 0.22f, 0.92f, 0.89f, 0.84f, 0.6f, CustomWorldMat.PALACE_LIMESTONE)
        addBox(MatId.STONE_LIGHT, wx, wy + hh + 0.04f, wz + s * 0.11f, w + 0.28f, 0.18f, 0.24f, 0.95f, 0.92f, 0.86f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        addTaperedBox(MatId.STONE_LIGHT, wx, wy + hh + 0.01f, wz + s * 0.14f, 0.22f, 0.20f, 0.30f, 0.22f, 0.26f, 0.98f, 0.95f, 0.89f, 0.6f, CustomWorldMat.PALACE_LIMESTONE)

        // Deep recessed dark oak outer frame
        addBox(MatId.TIMBER_DARK, wx, wy - hh, frameZ, w + 0.10f, h + 0.08f, 0.09f, 0.42f, 0.30f, 0.20f, 0.7f)

        // Smooth sky-reflective European window glass gradient (clean CANVAS_COLOR, CustomWorldMat.NONE)
        val gHW = hw - 0.06f; val gHH = hh - 0.06f
        if (facingSouth) {
            addGradientQuad(MatId.CANVAS_COLOR, wx - gHW, wy - gHH, glassZ, wx + gHW, wy - gHH, glassZ, wx + gHW, wy + gHH, glassZ, wx - gHW, wy + gHH, glassZ, 0.18f, 0.25f, 0.34f, 0.46f, 0.63f, 0.78f, CustomWorldMat.NONE)
            // Soft parted cream interior curtains + sunlit diagonal reflection glint
            addQuad(MatId.CANVAS_COLOR, wx - gHW, wy - gHH, glassZ + 0.008f, wx - gHW + w * 0.22f, wy - gHH, glassZ + 0.008f, wx - gHW + w * 0.15f, wy + gHH, glassZ + 0.008f, wx - gHW, wy + gHH, glassZ + 0.008f, 0f, 0f, 1f, 1f, 0.82f, 0.78f, 0.68f, CustomWorldMat.NONE)
            addQuad(MatId.CANVAS_COLOR, wx + gHW - w * 0.22f, wy - gHH, glassZ + 0.008f, wx + gHW, wy - gHH, glassZ + 0.008f, wx + gHW, wy + gHH, glassZ + 0.008f, wx + gHW - w * 0.15f, wy + gHH, glassZ + 0.008f, 0f, 0f, 1f, 1f, 0.82f, 0.78f, 0.68f, CustomWorldMat.NONE)
            addQuad(MatId.CANVAS_COLOR, wx - gHW * 0.50f, wy - gHH * 0.18f, glassZ + 0.014f, wx - gHW * 0.14f, wy - gHH * 0.18f, glassZ + 0.014f, wx + gHW * 0.56f, wy + gHH * 0.84f, glassZ + 0.014f, wx + gHW * 0.20f, wy + gHH * 0.84f, glassZ + 0.014f, 0f, 0f, 1f, 1f, 0.86f, 0.92f, 0.97f, CustomWorldMat.NONE)
        } else {
            addGradientQuad(MatId.CANVAS_COLOR, wx + gHW, wy - gHH, glassZ, wx - gHW, wy - gHH, glassZ, wx - gHW, wy + gHH, glassZ, wx + gHW, wy + gHH, glassZ, 0.16f, 0.22f, 0.30f, 0.42f, 0.58f, 0.74f, CustomWorldMat.NONE)
            addQuad(MatId.CANVAS_COLOR, wx + gHW, wy - gHH, glassZ - 0.008f, wx + gHW - w * 0.20f, wy - gHH, glassZ - 0.008f, wx + gHW - w * 0.14f, wy + gHH, glassZ - 0.008f, wx + gHW, wy + gHH, glassZ - 0.008f, 0f, 0f, 1f, 1f, 0.78f, 0.74f, 0.65f, CustomWorldMat.NONE)
            addQuad(MatId.CANVAS_COLOR, wx - gHW + w * 0.20f, wy - gHH, glassZ - 0.008f, wx - gHW, wy - gHH, glassZ - 0.008f, wx - gHW, wy + gHH, glassZ - 0.008f, wx - gHW + w * 0.14f, wy + gHH, glassZ - 0.008f, 0f, 0f, 1f, 1f, 0.78f, 0.74f, 0.65f, CustomWorldMat.NONE)
        }

        // Crisp white-painted wooden 6-pane casement sash muntins
        addBox(MatId.WALL_CREAM, wx, wy - gHH, sashZ, 0.06f, h - 0.08f, 0.045f, 0.95f, 0.93f, 0.88f, 0.8f)
        for (ry in floatArrayOf(-0.22f, 0.24f)) {
            addBox(MatId.WALL_CREAM, wx, wy + h * ry - 0.025f, sashZ, w - 0.08f, 0.048f, 0.042f, 0.95f, 0.93f, 0.88f, 0.8f)
        }
        addBox(MatId.WALL_CREAM, wx - gHW, wy - gHH, sashZ, 0.055f, h - 0.06f, 0.045f, 0.93f, 0.91f, 0.86f, 0.8f)
        addBox(MatId.WALL_CREAM, wx + gHW, wy - gHH, sashZ, 0.055f, h - 0.06f, 0.045f, 0.93f, 0.91f, 0.86f, 0.8f)

        if (ironGrille) {
            val gZ = wz + s * 0.165f
            for (bi in -2..2) {
                addCylinder(MatId.CANVAS_COLOR, wx + bi * (w * 0.19f), wy - hh + 0.04f, gZ, 0.015f, 0.015f, h - 0.08f, 5, 0.24f, 0.26f, 0.30f, CustomWorldMat.SMELTER_IRON)
            }
            addBox(MatId.CANVAS_COLOR, wx, wy - hh * 0.35f, gZ, w + 0.04f, 0.032f, 0.032f, 0.24f, 0.26f, 0.30f, 0.8f, CustomWorldMat.SMELTER_IRON)
            addBox(MatId.CANVAS_COLOR, wx, wy + hh * 0.35f, gZ, w + 0.04f, 0.032f, 0.032f, 0.24f, 0.26f, 0.30f, 0.8f, CustomWorldMat.SMELTER_IRON)
        }

        if (withShutters) {
            val shW = w * 0.44f
            val shZ = wz + s * 0.135f
            for (side in floatArrayOf(-1f, 1f)) {
                val sx = wx + side * (hw + shW * 0.5f + 0.05f)
                addBox(MatId.TIMBER_BARN, sx, wy - hh, shZ, shW, h, 0.05f, 0.25f, 0.42f, 0.27f, 0.75f)
                for (sl in 0..4) {
                    val sy = wy - hh + 0.16f + sl * ((h - 0.32f) / 4f)
                    addBox(MatId.TIMBER_BARN, sx, sy, shZ + s * 0.03f, shW - 0.10f, 0.06f, 0.028f, 0.20f, 0.35f, 0.22f, 0.8f)
                }
                for (hy in floatArrayOf(-hh * 0.62f, hh * 0.62f)) {
                    addBox(MatId.CANVAS_COLOR, wx + side * (hw + 0.09f), wy + hy, shZ + s * 0.04f, 0.18f, 0.05f, 0.028f, 0.26f, 0.28f, 0.32f, 0.8f, CustomWorldMat.SMELTER_IRON)
                }
            }
        }

        if (withFlowerBox) {
            val fbZ = wz + s * 0.26f
            addTaperedBox(MatId.ROOF_TERRACOTTA, wx, wy - hh - 0.18f, fbZ, w * 0.84f, 0.22f, w * 0.94f, 0.28f, 0.22f, 0.90f, 0.48f, 0.28f, 0.6f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE)
            for (fx in floatArrayOf(-0.32f, 0f, 0.32f)) {
                val bx = wx + fx * w
                addLeafBoughCard(bx, wy - hh + 0.06f, fbZ, 0.26f, 0.22f, 0.4f + fx, 0.15f, 0.30f, 0.56f, 0.24f, row = 0, col = 1)
                addSphere(MatId.CANVAS_COLOR, bx, wy - hh + 0.16f, fbZ + s * 0.03f, 0.085f, 0.08f, 0.085f, 3, 5, 0.94f, 0.22f, 0.24f)
            }
        }
    }

    /** Photorealistic Recessed 6-Pane European Casement Window facing ±X. */
    fun addCasementWindowX(
        wx: Float, wy: Float, wz: Float,
        w: Float, h: Float,
        facingEast: Boolean,
        ironGrille: Boolean = false
    ) {
        val s = if (facingEast) 1f else -1f
        val hw = w * 0.5f; val hh = h * 0.5f
        val frameX = wx + s * 0.07f
        val glassX = wx + s * 0.085f
        val sashX = wx + s * 0.115f
        addBox(MatId.STONE_LIGHT, wx + s * 0.15f, wy - hh - 0.15f, wz, 0.28f, 0.14f, w + 0.32f, 0.96f, 0.93f, 0.88f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        addBox(MatId.STONE_LIGHT, wx + s * 0.11f, wy + hh + 0.04f, wz, 0.24f, 0.16f, w + 0.26f, 0.94f, 0.91f, 0.85f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        addBox(MatId.TIMBER_DARK, frameX, wy - hh, wz, 0.09f, h + 0.08f, w + 0.10f, 0.42f, 0.30f, 0.20f, 0.7f)
        val gHW = hw - 0.06f; val gHH = hh - 0.06f
        if (facingEast) {
            addGradientQuad(MatId.CANVAS_COLOR, glassX, wy - gHH, wz + gHW, glassX, wy - gHH, wz - gHW, glassX, wy + gHH, wz - gHW, glassX, wy + gHH, wz + gHW, 0.18f, 0.25f, 0.34f, 0.46f, 0.62f, 0.78f, CustomWorldMat.NONE)
            addQuad(MatId.CANVAS_COLOR, glassX + 0.010f, wy - gHH * 0.15f, wz + gHW * 0.45f, glassX + 0.010f, wy - gHH * 0.15f, wz + gHW * 0.10f, glassX + 0.010f, wy + gHH * 0.80f, wz - gHW * 0.52f, glassX + 0.010f, wy + gHH * 0.80f, wz - gHW * 0.18f, 0f, 0f, 1f, 1f, 0.86f, 0.92f, 0.97f, CustomWorldMat.NONE)
        } else {
            addGradientQuad(MatId.CANVAS_COLOR, glassX, wy - gHH, wz - gHW, glassX, wy - gHH, wz + gHW, glassX, wy + gHH, wz + gHW, glassX, wy + gHH, wz - gHW, 0.16f, 0.23f, 0.32f, 0.44f, 0.60f, 0.76f, CustomWorldMat.NONE)
        }
        addBox(MatId.WALL_CREAM, sashX, wy - gHH, wz, 0.045f, h - 0.08f, 0.055f, 0.95f, 0.93f, 0.88f, 0.8f)
        for (ry in floatArrayOf(-0.22f, 0.24f)) {
            addBox(MatId.WALL_CREAM, sashX, wy + h * ry - 0.022f, wz, 0.042f, 0.045f, w - 0.08f, 0.95f, 0.93f, 0.88f, 0.8f)
        }
        if (ironGrille) {
            val gX = wx + s * 0.16f
            for (bi in -2..2) {
                addCylinder(MatId.CANVAS_COLOR, gX, wy - hh + 0.04f, wz + bi * (w * 0.19f), 0.015f, 0.015f, h - 0.08f, 5, 0.24f, 0.26f, 0.30f, CustomWorldMat.SMELTER_IRON)
            }
        }
    }

    /**
     * Exact Locked-Village Living Alpha-Cutout 3D V-Cupped Leaf Bough Card (MatId.TREE_LEAVES + CustomWorldMat.NONE).
     * Row 0 = broadleaf oak/olive sprays; Row 1 = conifer/yew needle fronds.
     */
    fun addLeafBoughCard(
        lcx: Float, cy: Float, lcz: Float,
        cardW: Float, cardH: Float,
        yaw: Float, tilt: Float,
        cr: Float, cg: Float, cb: Float,
        row: Int, col: Int,
        crownCx: Float = lcx, crownCy: Float = cy - 0.5f, crownCz: Float = lcz
    ) {
        val bk = bucket(MatId.TREE_LEAVES, CustomWorldMat.NONE, 6)
        val u0 = col / 3f + 0.012f; val u1 = (col + 1) / 3f - 0.012f; val uMid = (u0 + u1) * 0.5f
        val v0 = row / 2f + 0.014f; val v1 = (row + 1) / 2f - 0.014f
        val cs = cos(yaw); val sn = sin(yaw)
        val ct = cos(tilt); val st = sin(tilt)
        val hw = cardW * 0.5f; val hh = cardH * 0.5f; val cupDepth = cardW * 0.16f
        fun pushPt(lx: Float, ly: Float, lz: Float, u: Float, v: Float, bright: Float): Int {
            val ty = ly * ct - lz * st; val tz = ly * st + lz * ct
            val plx = lcx + lx * cs + tz * sn
            val ply = cy + ty
            val plz = lcz - lx * sn + tz * cs
            var nx = (plx - crownCx) * 0.72f
            var ny = (ply - crownCy) * 0.85f + 0.42f
            var nz = (plz - crownCz) * 0.72f
            val inv = 1f / max(1e-4f, sqrt(nx * nx + ny * ny + nz * nz))
            nx *= inv; ny *= inv; nz *= inv
            return bk.pushVertex(ox + plx, ply, oz + plz, nx, ny, nz, u, v, (cr * bright).coerceAtMost(1.22f), (cg * bright).coerceAtMost(1.22f), (cb * bright).coerceAtMost(1.22f))
        }
        val bL = pushPt(-hw, -hh, cupDepth, u0, v1, 0.82f)
        val bM = pushPt(0f, -hh, -cupDepth * 0.35f, uMid, v1, 0.86f)
        val bR = pushPt(hw, -hh, cupDepth, u1, v1, 0.82f)
        val tL = pushPt(-hw, hh, cupDepth, u0, v0, 1.09f)
        val tM = pushPt(0f, hh, -cupDepth * 0.35f, uMid, v0, 1.13f)
        val tR = pushPt(hw, hh, cupDepth, u1, v0, 1.09f)
        bk.pushTri(bL, bM, tM); bk.pushTri(bL, tM, tL)
        bk.pushTri(bM, bR, tR); bk.pushTri(bM, tR, tM)
    }

    /** Root-flared gnarled bark trunk matching locked-village trees. */
    fun addBarkTrunk(
        lcx: Float, y0: Float, lcz: Float,
        rBot: Float, rTop: Float, h: Float,
        r: Float, g: Float, b: Float
    ) {
        addCylinder(MatId.TREE_BARK, lcx, y0 - 0.14f, lcz, rBot * 1.48f, rBot * 1.05f, h * 0.24f + 0.14f, 8, r * 0.88f, g * 0.86f, b * 0.84f, capTop = false)
        addCylinder(MatId.TREE_BARK, lcx, y0 + h * 0.22f, lcz, rBot * 1.05f, rTop, h * 0.78f, 8, r, g, b, capTop = true)
        for (k in 0 until 4) {
            val a = k * 1.57f + 0.35f
            addBeam(MatId.TREE_BARK, lcx + cos(a) * rBot * 1.55f, y0 - 0.08f, lcz + sin(a) * rBot * 1.55f, lcx + cos(a) * rBot * 0.65f, y0 + h * 0.26f, lcz + sin(a) * rBot * 0.65f, rBot * 0.38f, rBot * 0.22f, 5, r * 0.84f, g * 0.82f, b * 0.80f)
        }
    }

    /** Living Broadleaf European Oak Tree with root-flared bark trunk, forking limbs & 28 alpha-cutout living leaf sprays! */
    fun addLivingOakTree(lcx: Float, lcz: Float, scale: Float = 1.0f, seed: Int = 1) {
        val y0 = gy(lcx, lcz)
        val trH = 2.65f * scale
        addBarkTrunk(lcx, y0, lcz, 0.34f * scale, 0.22f * scale, trH, 0.44f, 0.34f, 0.24f)
        val crownCy = y0 + trH + 1.55f * scale
        for (i in 0 until 4) {
            val a = i * 1.57f + seed * 0.55f
            addBeam(MatId.TREE_BARK, lcx, y0 + trH * 0.82f, lcz, lcx + cos(a) * 1.38f * scale, y0 + trH + 1.08f * scale, lcz + sin(a) * 1.38f * scale, 0.14f * scale, 0.06f * scale, 6, 0.43f, 0.33f, 0.23f)
        }
        // Compact dark interior foliage core so crown reads full from any angle
        addSphere(MatId.FOLIAGE, lcx, crownCy, lcz, 1.35f * scale, 1.05f * scale, 1.35f * scale, 4, 7, 0.20f, 0.42f, 0.15f)
        // 3 lush tiers of alpha-cutout living broadleaf bough cards (exact locked-village wind-sway shader!)
        for (tier in 0..2) {
            val count = when (tier) { 0 -> 10; 1 -> 10; else -> 8 }
            val rRing = when (tier) { 0 -> 1.85f; 1 -> 1.48f; else -> 0.72f } * scale
            val ty = crownCy + when (tier) { 0 -> -0.58f; 1 -> 0.28f; else -> 1.06f } * scale
            val cardW = when (tier) { 0 -> 2.18f; 1 -> 1.98f; else -> 1.65f } * scale
            val cardH = cardW * 0.88f
            val tilt = when (tier) { 0 -> 0.42f; 1 -> 0.22f; else -> -0.25f }
            val sun = 0.88f + tier * 0.10f
            for (k in 0 until count) {
                val ang = k * (PI * 2.0 / count).toFloat() + tier * 0.52f + seed * 0.31f
                val bx = lcx + cos(ang) * rRing
                val bz = lcz + sin(ang) * rRing
                val by = ty + sin(ang * 2f + seed) * 0.18f * scale
                val col = (k + tier + seed) % 3
                val shade = sun * (0.94f + ((k * 7 + seed) % 4) * 0.035f)
                addLeafBoughCard(bx, by, bz, cardW, cardH, ang + 1.57f, tilt, 0.30f * shade, 0.58f * shade, 0.20f * shade, row = 0, col = col, crownCx = lcx, crownCy = crownCy, crownCz = lcz)
            }
        }
        addShadowQuad(lcx, lcz, 2.75f * scale, 2.75f * scale, 0.44f)
    }

    /** Living English Yew Tree (prized longbow wood!) with fissured reddish-brown bark & layered emerald conifer fronds! */
    fun addLivingYewTree(lcx: Float, lcz: Float, height: Float = 6.2f, seed: Int = 1) {
        val y0 = gy(lcx, lcz)
        val sc = height / 6.2f
        addBarkTrunk(lcx, y0, lcz, 0.28f * sc, 0.14f * sc, height * 0.42f, 0.48f, 0.30f, 0.22f)
        val crownCy = y0 + height * 0.58f
        addCone(MatId.FOLIAGE, lcx, y0 + height * 0.24f, lcz, 1.05f * sc, height * 0.70f, 7, 0.15f, 0.34f, 0.14f)
        for (w in 0..5) {
            val t = w / 5f
            val wy = y0 + height * (0.28f + t * 0.60f)
            val rad = (1.35f * (1f - t * 0.72f)) * sc
            val count = if (w < 4) 6 else 4
            val cw = (1.85f * (1f - t * 0.45f)) * sc
            val ch = cw * 0.84f
            for (k in 0 until count) {
                val ang = k * (PI * 2.0 / count).toFloat() + w * 0.58f + seed * 0.37f
                val bx = lcx + cos(ang) * rad
                val bz = lcz + sin(ang) * rad
                val lift = 0.84f + t * 0.22f
                addLeafBoughCard(bx, wy, bz, cw, ch, ang + 1.57f, 0.32f - t * 0.28f, 0.20f * lift, 0.46f * lift, 0.18f * lift, row = 1, col = (w + k + seed) % 3, crownCx = lcx, crownCy = crownCy, crownCz = lcz)
            }
        }
        addLeafBoughCard(lcx, y0 + height * 0.94f, lcz, 0.95f * sc, 1.05f * sc, 0.4f, 0f, 0.24f, 0.52f, 0.20f, row = 1, col = 0, crownCx = lcx, crownCy = crownCy, crownCz = lcz)
        addLeafBoughCard(lcx, y0 + height * 0.94f, lcz, 0.95f * sc, 1.05f * sc, 1.97f, 0f, 0.24f, 0.52f, 0.20f, row = 1, col = 1, crownCx = lcx, crownCy = crownCy, crownCz = lcz)
        addShadowQuad(lcx, lcz, 1.95f * sc, 1.95f * sc, 0.42f)
    }

    /** Multi-spoked cambered wooden carriage wheel with forged iron tire rim & oak hub. */
    fun addSpokedWheel(
        lcx: Float, cy: Float, lcz: Float,
        radius: Float, alongZAxis: Boolean,
        spokes: Int = 10
    ) {
        val rimThick = radius * 0.12f
        val hubLen = 0.24f
        val twoPi = (PI * 2.0).toFloat()
        if (alongZAxis) {
            addBeam(MatId.TIMBER_DARK, lcx, cy, lcz - hubLen * 0.5f, lcx, cy, lcz + hubLen * 0.5f, radius * 0.17f, radius * 0.17f, 8, 0.42f, 0.28f, 0.17f, capEnds = true)
            for (s in 0 until spokes) {
                val a0 = s.toFloat() / spokes * twoPi; val a1 = (s + 1).toFloat() / spokes * twoPi
                addBeam(MatId.TIMBER_BARN, lcx, cy, lcz, lcx + cos(a0) * (radius - rimThick * 0.4f), cy + sin(a0) * (radius - rimThick * 0.4f), lcz, 0.026f, 0.022f, 5, 0.58f, 0.40f, 0.24f)
                addBeam(MatId.TIMBER_BARN, lcx + cos(a0) * (radius - rimThick * 0.5f), cy + sin(a0) * (radius - rimThick * 0.5f), lcz, lcx + cos(a1) * (radius - rimThick * 0.5f), cy + sin(a1) * (radius - rimThick * 0.5f), lcz, 0.044f, 0.044f, 5, 0.52f, 0.35f, 0.20f)
                addBeam(MatId.CANVAS_COLOR, lcx + cos(a0) * radius, cy + sin(a0) * radius, lcz, lcx + cos(a1) * radius, cy + sin(a1) * radius, lcz, 0.026f, 0.026f, 4, 0.26f, 0.28f, 0.32f, CustomWorldMat.SMELTER_IRON)
            }
        } else {
            addBeam(MatId.TIMBER_DARK, lcx - hubLen * 0.5f, cy, lcz, lcx + hubLen * 0.5f, cy, lcz, radius * 0.17f, radius * 0.17f, 8, 0.42f, 0.28f, 0.17f, capEnds = true)
            for (s in 0 until spokes) {
                val a0 = s.toFloat() / spokes * twoPi; val a1 = (s + 1).toFloat() / spokes * twoPi
                addBeam(MatId.TIMBER_BARN, lcx, cy, lcz, lcx, cy + sin(a0) * (radius - rimThick * 0.4f), lcz + cos(a0) * (radius - rimThick * 0.4f), 0.026f, 0.022f, 5, 0.58f, 0.40f, 0.24f)
                addBeam(MatId.TIMBER_BARN, lcx, cy + sin(a0) * (radius - rimThick * 0.5f), lcz + cos(a0) * (radius - rimThick * 0.5f), lcx, cy + sin(a1) * (radius - rimThick * 0.5f), lcz + cos(a1) * (radius - rimThick * 0.5f), 0.044f, 0.044f, 5, 0.52f, 0.35f, 0.20f)
                addBeam(MatId.CANVAS_COLOR, lcx, cy + sin(a0) * radius, lcz + cos(a0) * radius, lcx, cy + sin(a1) * radius, lcz + cos(a1) * radius, 0.026f, 0.026f, 4, 0.26f, 0.28f, 0.32f, CustomWorldMat.SMELTER_IRON)
            }
        }
    }

    /**
     * Authentic 4-Wheeled European Cargo Wagon Chassis (oriented facing +X).
     * Returns deckY so caller can pack custom cargo (armor crates / arrow barrels / longbows).
     */
    fun addEuropeanCargoWagonChassis(
        cx: Float, cz: Float,
        blanketR: Float, blanketG: Float, blanketB: Float
    ): Float {
        val y0 = gy(cx, cz)
        val frontR = 0.46f; val rearR = 0.58f
        val frontX = cx + 1.18f; val rearX = cx - 1.18f
        val trackHalfZ = 0.86f
        val deckY = y0 + 0.90f

        addSpokedWheel(frontX, y0 + frontR, cz - trackHalfZ, frontR, alongZAxis = true, spokes = 10)
        addSpokedWheel(frontX, y0 + frontR, cz + trackHalfZ, frontR, alongZAxis = true, spokes = 10)
        addSpokedWheel(rearX, y0 + rearR, cz - trackHalfZ, rearR, alongZAxis = true, spokes = 12)
        addSpokedWheel(rearX, y0 + rearR, cz + trackHalfZ, rearR, alongZAxis = true, spokes = 12)

        addBeam(MatId.TIMBER_DARK, frontX, y0 + frontR, cz - trackHalfZ - 0.12f, frontX, y0 + frontR, cz + trackHalfZ + 0.12f, 0.072f, 0.072f, 6, 0.40f, 0.27f, 0.17f, capEnds = true)
        addBeam(MatId.TIMBER_DARK, rearX, y0 + rearR, cz - trackHalfZ - 0.12f, rearX, y0 + rearR, cz + trackHalfZ + 0.12f, 0.082f, 0.082f, 6, 0.40f, 0.27f, 0.17f, capEnds = true)
        addBox(MatId.TIMBER_DARK, frontX, y0 + frontR + 0.06f, cz, 0.32f, deckY - (y0 + frontR + 0.06f), 1.48f, 0.42f, 0.29f, 0.18f, 0.7f)
        addBox(MatId.TIMBER_DARK, rearX, y0 + rearR + 0.06f, cz, 0.34f, deckY - (y0 + rearR + 0.06f), 1.48f, 0.42f, 0.29f, 0.18f, 0.7f)
        addBeam(MatId.TIMBER_DARK, rearX - 0.18f, y0 + 0.56f, cz, frontX + 0.18f, y0 + 0.52f, cz, 0.075f, 0.070f, 6, 0.42f, 0.28f, 0.17f)

        // Forged-iron C-scroll leaf springs & longitudinal chassis rails
        for (side in floatArrayOf(-1f, 1f)) {
            val sz = side * 0.64f
            addBeam(MatId.CANVAS_COLOR, rearX - 0.44f, deckY - 0.08f, cz + sz, rearX, y0 + rearR + 0.06f, cz + sz, 0.034f, 0.034f, 5, 0.26f, 0.28f, 0.32f, CustomWorldMat.SMELTER_IRON)
            addBeam(MatId.CANVAS_COLOR, rearX, y0 + rearR + 0.06f, cz + sz, rearX + 0.44f, deckY - 0.08f, cz + sz, 0.034f, 0.034f, 5, 0.26f, 0.28f, 0.32f, CustomWorldMat.SMELTER_IRON)
            addBox(MatId.TIMBER_DARK, cx, deckY - 0.11f, cz + sz, 3.66f, 0.11f, 0.12f, 0.44f, 0.30f, 0.19f, 0.65f)
        }

        // Planked oak cargo bed + flared iron-strapped stake sideboards
        addBox(MatId.TIMBER_BARN, cx, deckY, cz, 3.68f, 0.10f, 1.66f, 0.66f, 0.47f, 0.29f, 0.55f)
        val cMinX = cx - 1.78f; val cMaxX = cx + 1.04f
        for (side in floatArrayOf(-1f, 1f)) {
            addBox(MatId.TIMBER_BARN, (cMinX + cMaxX) * 0.5f, deckY + 0.10f, cz + side * 0.80f, cMaxX - cMinX, 0.32f, 0.08f, 0.68f, 0.49f, 0.30f, 0.65f)
            addBox(MatId.TIMBER_BARN, (cMinX + cMaxX) * 0.5f, deckY + 0.50f, cz + side * 0.84f, cMaxX - cMinX, 0.12f, 0.07f, 0.64f, 0.45f, 0.28f, 0.65f)
            addBox(MatId.TIMBER_BARN, (cMinX + cMaxX) * 0.5f, deckY + 0.72f, cz + side * 0.87f, cMaxX - cMinX + 0.06f, 0.12f, 0.08f, 0.60f, 0.42f, 0.26f, 0.65f)
            for (k in 0..4) {
                val px = cMinX + 0.12f + k * ((cMaxX - cMinX - 0.24f) / 4f)
                addBeam(MatId.TIMBER_DARK, px, deckY + 0.06f, cz + side * 0.80f, px, deckY + 0.88f, cz + side * 0.89f, 0.038f, 0.034f, 5, 0.44f, 0.30f, 0.19f)
                addBox(MatId.CANVAS_COLOR, px, deckY + 0.18f, cz + side * 0.85f, 0.08f, 0.10f, 0.05f, 0.26f, 0.28f, 0.32f, 0.8f, CustomWorldMat.SMELTER_IRON)
            }
        }
        // Rear drop tailgate with iron chains & headboard
        addBox(MatId.TIMBER_BARN, cMinX, deckY + 0.10f, cz, 0.09f, 0.48f, 1.62f, 0.62f, 0.44f, 0.27f, 0.65f)
        addBox(MatId.TIMBER_BARN, cMaxX, deckY + 0.10f, cz, 0.10f, 0.76f, 1.64f, 0.60f, 0.42f, 0.25f, 0.65f)
        for (side in floatArrayOf(-1f, 1f)) {
            addBeam(MatId.CANVAS_COLOR, cMinX + 0.14f, deckY + 0.80f, cz + side * 0.86f, cMinX - 0.02f, deckY + 0.54f, cz + side * 0.80f, 0.018f, 0.018f, 4, 0.26f, 0.28f, 0.32f, CustomWorldMat.SMELTER_IRON)
        }

        // Front elevated driver's seat, wool blanket, angled footboard & hanging brass lantern
        val seatX = cx + 1.38f
        addBox(MatId.TIMBER_BARN, seatX, deckY + 0.10f, cz, 0.54f, 0.46f, 1.50f, 0.56f, 0.39f, 0.24f, 0.65f)
        addBox(MatId.CANVAS_COLOR, seatX + 0.02f, deckY + 0.56f, cz, 0.46f, 0.12f, 1.38f, blanketR, blanketG, blanketB, 0.7f, CustomWorldMat.RALLY_VELVET_DAMASK)
        addBox(MatId.TIMBER_BARN, seatX - 0.24f, deckY + 0.56f, cz, 0.08f, 0.42f, 1.50f, 0.58f, 0.40f, 0.24f, 0.65f)
        addBox(MatId.TIMBER_DARK, cx + 1.76f, deckY + 0.08f, cz, 0.14f, 0.38f, 1.46f, 0.46f, 0.31f, 0.19f, 0.65f)
        addBeam(MatId.CANVAS_COLOR, cMaxX - 0.04f, deckY + 0.86f, cz + 0.86f, cMaxX + 0.06f, deckY + 1.34f, cz + 0.94f, 0.020f, 0.018f, 4, 0.26f, 0.28f, 0.32f, CustomWorldMat.SMELTER_IRON)
        addWroughtIronLantern(cMaxX + 0.06f, deckY + 1.00f, cz + 0.94f, scale = 0.66f, warmTint = true)

        // Draft shafts + whiffletree bar resting on timber prop
        addBeam(MatId.TIMBER_DARK, cx + 1.78f, deckY - 0.04f, cz - 0.48f, cx + 3.45f, y0 + 0.44f, cz - 0.38f, 0.046f, 0.036f, 6, 0.48f, 0.33f, 0.20f, capEnds = true)
        addBeam(MatId.TIMBER_DARK, cx + 1.78f, deckY - 0.04f, cz + 0.48f, cx + 3.45f, y0 + 0.44f, cz + 0.38f, 0.046f, 0.036f, 6, 0.48f, 0.33f, 0.20f, capEnds = true)
        addBeam(MatId.TIMBER_BARN, cx + 2.02f, y0 + 0.72f, cz - 0.54f, cx + 2.02f, y0 + 0.72f, cz + 0.54f, 0.038f, 0.038f, 5, 0.56f, 0.39f, 0.24f, capEnds = true)
        addBeam(MatId.TIMBER_DARK, cx + 2.95f, y0, cz, cx + 2.95f, y0 + 0.56f, cz, 0.032f, 0.032f, 5, 0.44f, 0.30f, 0.19f)
        addShadowQuad(cx + 0.15f, cz, 2.38f, 1.32f, 0.50f)
        return deckY + 0.10f
    }

    /** Sculpted 3D Full-Plate Knight Armor Stand (Mannequin) with steel cuirass, pauldrons, visored helmet & plume! */
    fun addFullPlateArmorStand(
        lcx: Float, y0: Float, lcz: Float,
        facingYaw: Float = 0f,
        plumeR: Float = 0.84f, plumeG: Float = 0.16f, plumeB: Float = 0.18f,
        gildedTrim: Boolean = true
    ) {
        val cs = cos(facingYaw); val sn = sin(facingYaw)
        fun px(dx: Float, dz: Float) = lcx + dx * cs - dz * sn
        fun pz(dx: Float, dz: Float) = lcz + dx * sn + dz * cs

        // Stepped oak display pedestal + vertical stand post
        addCylinder(MatId.TIMBER_DARK, lcx, y0, lcz, 0.38f, 0.34f, 0.14f, 8, 0.42f, 0.28f, 0.17f)
        addCylinder(MatId.TIMBER_BARN, lcx, y0 + 0.14f, lcz, 0.055f, 0.050f, 1.68f, 7, 0.54f, 0.37f, 0.22f)
        // Crossbar supporting pauldrons
        addBeam(MatId.TIMBER_BARN, px(-0.42f, 0f), y0 + 1.44f, pz(-0.42f, 0f), px(0.42f, 0f), y0 + 1.44f, pz(0.42f, 0f), 0.035f, 0.035f, 5, 0.52f, 0.36f, 0.21f, capEnds = true)

        // Polished steel greaves & fauld/tassets (lower armor skirt)
        for (side in floatArrayOf(-0.15f, 0.15f)) {
            addCylinder(MatId.CANVAS_COLOR, px(side, 0.02f), y0 + 0.16f, pz(side, 0.02f), 0.085f, 0.095f, 0.56f, 8, 0.78f, 0.82f, 0.87f, CustomWorldMat.SMELTER_IRON)
            addSphere(MatId.CANVAS_COLOR, px(side, 0.07f), y0 + 0.68f, pz(side, 0.07f), 0.085f, 0.075f, 0.08f, 3, 6, 0.84f, 0.87f, 0.92f, CustomWorldMat.SMELTER_IRON)
        }
        // Sculpted steel cuirass (tapered waist flaring to broad keeled chest!)
        addCylinder(MatId.CANVAS_COLOR, lcx, y0 + 0.72f, lcz, 0.28f, 0.21f, 0.24f, 10, 0.74f, 0.78f, 0.84f, CustomWorldMat.SMELTER_IRON, capTop = false)
        addCylinder(MatId.CANVAS_COLOR, lcx, y0 + 0.96f, lcz, 0.21f, 0.29f, 0.54f, 10, 0.82f, 0.86f, 0.91f, CustomWorldMat.SMELTER_IRON)
        // Central breastplate keel ridge & gilded collar gorget
        addBeam(MatId.CANVAS_COLOR, px(0f, 0.21f), y0 + 0.98f, pz(0f, 0.21f), px(0f, 0.29f), y0 + 1.46f, pz(0f, 0.29f), 0.032f, 0.028f, 5, 0.92f, 0.94f, 0.98f, CustomWorldMat.SMELTER_IRON)
        if (gildedTrim) {
            addCylinder(MatId.CANVAS_COLOR, lcx, y0 + 1.47f, lcz, 0.24f, 0.18f, 0.08f, 10, 0.94f, 0.78f, 0.32f, CustomWorldMat.PALACE_GOLD)
            addCylinder(MatId.CANVAS_COLOR, lcx, y0 + 0.94f, lcz, 0.225f, 0.225f, 0.045f, 10, 0.92f, 0.76f, 0.30f, CustomWorldMat.PALACE_GOLD, capTop = false)
        }

        // Articulated steel pauldrons + upper vambraces
        for (side in floatArrayOf(-1f, 1f)) {
            addSphere(MatId.CANVAS_COLOR, px(side * 0.34f, 0f), y0 + 1.42f, pz(side * 0.34f, 0f), 0.16f, 0.14f, 0.17f, 4, 7, 0.85f, 0.88f, 0.93f, CustomWorldMat.SMELTER_IRON)
            addCylinder(MatId.CANVAS_COLOR, px(side * 0.38f, 0f), y0 + 1.00f, pz(side * 0.38f, 0f), 0.072f, 0.088f, 0.38f, 7, 0.78f, 0.82f, 0.87f, CustomWorldMat.SMELTER_IRON)
        }

        // Visored Knight Armet Helmet + Crest Plume!
        addSphere(MatId.CANVAS_COLOR, lcx, y0 + 1.72f, lcz, 0.16f, 0.19f, 0.18f, 4, 8, 0.86f, 0.89f, 0.94f, CustomWorldMat.SMELTER_IRON)
        // Pointed visor beak facing forward
        addBeam(MatId.CANVAS_COLOR, px(0f, 0.12f), y0 + 1.72f, pz(0f, 0.12f), px(0f, 0.24f), y0 + 1.70f, pz(0f, 0.24f), 0.095f, 0.032f, 6, 0.82f, 0.86f, 0.92f, CustomWorldMat.SMELTER_IRON, capEnds = true)
        // Sweeping colored feather crest plume arcing from helmet crown!
        addBeam(MatId.CANVAS_COLOR, px(0f, 0.04f), y0 + 1.88f, pz(0f, 0.04f), px(0f, -0.06f), y0 + 2.18f, pz(0f, -0.06f), 0.042f, 0.072f, 6, plumeR, plumeG, plumeB, CustomWorldMat.RALLY_VELVET_DAMASK, capEnds = true)
        addBeam(MatId.CANVAS_COLOR, px(0f, -0.06f), y0 + 2.16f, pz(0f, -0.06f), px(0f, -0.24f), y0 + 1.98f, pz(0f, -0.24f), 0.068f, 0.030f, 6, plumeR * 0.92f, plumeG * 0.92f, plumeB * 0.92f, CustomWorldMat.RALLY_VELVET_DAMASK, capEnds = true)
    }

    /** Sculpted Heraldic Heater Shield with steel rim & central gilded boss. */
    fun addHeraldicShield(
        lcx: Float, y0: Float, lcz: Float,
        yawRad: Float,
        fr: Float, fg: Float, fb: Float
    ) {
        addRotatedBox(MatId.CANVAS_COLOR, lcx, y0, lcz, 0.54f, 0.78f, 0.07f, yawRad, 0.74f, 0.78f, 0.84f, 0.8f, CustomWorldMat.SMELTER_IRON)
        addRotatedBox(MatId.CANVAS_COLOR, lcx, y0 + 0.05f, lcz, 0.44f, 0.68f, 0.088f, yawRad, fr, fg, fb, 0.8f, CustomWorldMat.RALLY_VELVET_DAMASK)
        addSphere(MatId.CANVAS_COLOR, lcx + sin(yawRad) * 0.05f, y0 + 0.42f, lcz + cos(yawRad) * 0.05f, 0.08f, 0.08f, 0.08f, 3, 6, 0.96f, 0.80f, 0.30f, CustomWorldMat.PALACE_GOLD)
    }

    /** Heavy Iron-Banded Oak Stump + Double-Ended Horned Blacksmith Anvil with optional glowing steel plate! */
    fun addHornedAnvilOnStump(
        lcx: Float, y0: Float, lcz: Float,
        glowingWorkpiece: Boolean = true
    ) {
        addCylinder(MatId.TREE_BARK, lcx, y0, lcz, 0.40f, 0.36f, 0.62f, 10, 0.46f, 0.34f, 0.22f)
        addCylinder(MatId.CANVAS_COLOR, lcx, y0 + 0.46f, lcz, 0.375f, 0.375f, 0.055f, 10, 0.26f, 0.28f, 0.32f, CustomWorldMat.SMELTER_IRON, capTop = false)
        // Anvil flared foot, waist, flat face, and tapered bick horn
        addTaperedBox(MatId.CANVAS_COLOR, lcx, y0 + 0.62f, lcz, 0.56f, 0.36f, 0.34f, 0.22f, 0.14f, 0.28f, 0.30f, 0.35f, 0.8f, CustomWorldMat.SMELTER_IRON)
        addBox(MatId.CANVAS_COLOR, lcx, y0 + 0.76f, lcz, 0.28f, 0.16f, 0.20f, 0.26f, 0.28f, 0.33f, 0.8f, CustomWorldMat.SMELTER_IRON)
        addBox(MatId.CANVAS_COLOR, lcx - 0.06f, y0 + 0.92f, lcz, 0.64f, 0.16f, 0.26f, 0.38f, 0.41f, 0.46f, 0.8f, CustomWorldMat.SMELTER_IRON)
        addBeam(MatId.CANVAS_COLOR, lcx + 0.24f, y0 + 1.00f, lcz, lcx + 0.64f, y0 + 1.01f, lcz, 0.105f, 0.022f, 7, 0.38f, 0.41f, 0.46f, CustomWorldMat.SMELTER_IRON, capEnds = true)
        if (glowingWorkpiece) {
            // Heated steel armor plate being forged on the anvil face!
            addBox(MatId.CANVAS_COLOR, lcx - 0.06f, y0 + 1.08f, lcz, 0.34f, 0.04f, 0.20f, 1.0f, 0.64f, 0.20f, 0.8f, CustomWorldMat.SMELTER_MOLTEN)
        }
    }

    /** Oak/Leather Quiver Barrel bristling with a realistic fan of 3D feathered arrows! */
    fun addQuiverBarrelWithArrows(
        lcx: Float, y0: Float, lcz: Float,
        scale: Float = 1.0f,
        seed: Int = 1
    ) {
        val h = 0.82f * scale
        val rB = 0.28f * scale; val rT = 0.32f * scale
        addCylinder(MatId.TIMBER_BARN, lcx, y0, lcz, rB, rT, h, 10, 0.56f, 0.38f, 0.22f)
        addCylinder(MatId.CANVAS_COLOR, lcx, y0 + h * 0.18f, lcz, rB * 1.05f, rB * 1.06f, 0.05f * scale, 10, 0.26f, 0.28f, 0.32f, CustomWorldMat.SMELTER_IRON, capTop = false)
        addCylinder(MatId.CANVAS_COLOR, lcx, y0 + h * 0.78f, lcz, rT * 1.02f, rT * 1.03f, 0.05f * scale, 10, 0.26f, 0.28f, 0.32f, CustomWorldMat.SMELTER_IRON, capTop = false)
        // Fan of 14 distinct wooden arrow shafts with crisp white & crimson goose-feather fletching!
        val twoPi = (PI * 2.0).toFloat()
        for (i in 0 until 14) {
            val a = i * (twoPi / 14f) + seed * 0.43f
            val ringR = (if (i < 5) 0.09f else 0.19f) * scale
            val lean = (if (i < 5) 0.05f else 0.16f) * scale
            val x0 = lcx + cos(a) * ringR; val z0 = lcz + sin(a) * ringR
            val x1 = lcx + cos(a) * (ringR + lean); val z1 = lcz + sin(a) * (ringR + lean)
            val tipY = y0 + h + (0.48f + (i % 3) * 0.06f) * scale
            addBeam(MatId.TIMBER_BARN, x0, y0 + h * 0.70f, z0, x1, tipY, z1, 0.014f * scale, 0.012f * scale, 4, 0.78f, 0.62f, 0.38f)
            val isRed = (i + seed) % 3 == 0
            val fr = if (isRed) 0.90f else 0.98f
            val fg = if (isRed) 0.22f else 0.97f
            val fb = if (isRed) 0.20f else 0.94f
            // Paired angled feather fletching vanes near top nock
            addBeam(MatId.CANVAS_COLOR, x1, tipY - 0.16f * scale, z1, x1 + cos(a) * 0.045f * scale, tipY - 0.02f * scale, z1 + sin(a) * 0.045f * scale, 0.022f * scale, 0.010f * scale, 4, fr, fg, fb)
            addBeam(MatId.CANVAS_COLOR, x1, tipY - 0.16f * scale, z1, x1 - sin(a) * 0.042f * scale, tipY - 0.02f * scale, z1 + cos(a) * 0.042f * scale, 0.022f * scale, 0.010f * scale, 4, fr, fg, fb)
        }
    }

    /** Round Woven Straw Archery Proving Target on Oak A-Frame Easel with embedded 3D test arrows! */
    fun addStrawArcheryTarget(lcx: Float, y0: Float, lcz: Float, facingWest: Boolean = true) {
        val dir = if (facingWest) -1f else 1f
        // Oak tripod A-frame easel legs
        addBeam(MatId.TIMBER_DARK, lcx - dir * 0.12f, y0, lcz - 0.56f, lcx, y0 + 2.08f, lcz, 0.055f, 0.045f, 5, 0.44f, 0.30f, 0.19f)
        addBeam(MatId.TIMBER_DARK, lcx - dir * 0.12f, y0, lcz + 0.56f, lcx, y0 + 2.08f, lcz, 0.055f, 0.045f, 5, 0.44f, 0.30f, 0.19f)
        addBeam(MatId.TIMBER_DARK, lcx - dir * 0.88f, y0, lcz, lcx, y0 + 2.05f, lcz, 0.052f, 0.044f, 5, 0.42f, 0.28f, 0.18f)

        // Thick coiled golden straw target boss
        val tcY = y0 + 1.24f
        val tcX = lcx + dir * 0.10f
        addBeam(MatId.WHEAT_GOLD, tcX - dir * 0.18f, tcY, lcz, tcX + dir * 0.10f, tcY, lcz, 0.68f, 0.68f, 16, 0.90f, 0.78f, 0.44f, capEnds = true)

        // Concentric crisp target face rings (white -> blue -> red -> gold bullseye!)
        val faceX = tcX + dir * 0.115f
        addDisk(MatId.CANVAS_COLOR, faceX, tcY, lcz, 0.60f, 16, dir, 0f, 0f, 0.96f, 0.95f, 0.90f)
        addDisk(MatId.CANVAS_COLOR, faceX + dir * 0.010f, tcY, lcz, 0.44f, 16, dir, 0f, 0f, 0.18f, 0.42f, 0.78f)
        addDisk(MatId.CANVAS_COLOR, faceX + dir * 0.020f, tcY, lcz, 0.28f, 14, dir, 0f, 0f, 0.86f, 0.18f, 0.18f)
        addDisk(MatId.CANVAS_COLOR, faceX + dir * 0.030f, tcY, lcz, 0.14f, 12, dir, 0f, 0f, 0.98f, 0.82f, 0.20f)

        // 4 real 3D test arrows struck directly into the bullseye & red ring!
        val hits = arrayOf(
            floatArrayOf(0.03f, 0.04f), floatArrayOf(-0.06f, -0.05f),
            floatArrayOf(0.14f, -0.10f), floatArrayOf(-0.12f, 0.15f)
        )
        for ((idx, h) in hits.withIndex()) {
            val ay = tcY + h[0]; val az = lcz + h[1]
            addBeam(MatId.TIMBER_BARN, faceX, ay, az, faceX + dir * 0.68f, ay + 0.06f, az + 0.03f, 0.013f, 0.012f, 4, 0.78f, 0.62f, 0.36f)
            val isRed = idx % 2 == 0
            addBeam(MatId.CANVAS_COLOR, faceX + dir * 0.56f, ay + 0.05f, az + 0.025f, faceX + dir * 0.69f, ay + 0.09f, az + 0.055f, 0.022f, 0.008f, 4, if (isRed) 0.92f else 0.98f, if (isRed) 0.22f else 0.97f, if (isRed) 0.20f else 0.94f)
        }
        addShadowQuad(lcx - dir * 0.20f, lcz, 0.78f, 0.72f, 0.42f)
    }

    /** Curved English Yew Longbow with leather grip & taut pale linen bowstring (vertical or angled). */
    fun addStrungLongbow(lcx: Float, cy: Float, lcz: Float, halfLen: Float = 0.82f, curveDirX: Float = 1f) {
        val segs = 6
        var prevX = 0f; var prevY = 0f
        for (i in 0..segs) {
            val t = -1f + 2f * i / segs
            val bx = lcx + curveDirX * (1f - t * t) * 0.24f
            val by = cy + t * halfLen
            if (i > 0) {
                val thick = 0.028f * (1f - abs(t) * 0.42f)
                addBeam(MatId.TIMBER_BARN, prevX, prevY, lcz, bx, by, lcz, thick, thick, 5, 0.74f, 0.48f, 0.22f)
            }
            prevX = bx; prevY = by
        }
        // Leather grip wrap at center + taut linen bowstring
        addCylinder(MatId.TIMBER_DARK, lcx + curveDirX * 0.24f, cy - 0.11f, lcz, 0.034f, 0.034f, 0.22f, 6, 0.34f, 0.20f, 0.12f)
        addBeam(MatId.CANVAS_COLOR, lcx, cy - halfLen, lcz, lcx, cy + halfLen, lcz, 0.008f, 0.008f, 4, 0.92f, 0.90f, 0.84f)
    }

    fun build(): WorldArsenalMeshData {
        for ((k, b) in active) flushBucket(k, b)
        return WorldArsenalMeshData(
            matChunks = finished,
            shadowVerts = shadowBuf.copyOf(shadowCount),
            waterVerts = waterBuf.copyOf(waterCount)
        )
    }
}
