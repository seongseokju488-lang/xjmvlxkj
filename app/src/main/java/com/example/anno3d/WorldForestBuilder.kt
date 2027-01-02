package com.example.anno3d

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Spatially-tiled 16-bit indexed builder for photorealistic 3D trees & shrubs across the entire
 * 10,000x expanded world (village borderlands + all continental biomes).
 * Uses the exact same MatId.TREE_BARK, MatId.FOLIAGE, and alpha-cutout MatId.TREE_LEAVES
 * 3D botanical bough cards & AAA transferred canopy normals as the central Anno 1800 village,
 * eliminating every smooth sphere/balloon tree across the entire map.
 */
internal class WorldForestBuilder {

    private class MatBucket {
        var verts = FloatArray(256 * VERTEX_FLOATS)
        var vertCount = 0
        var indices = ShortArray(512)
        var idxCount = 0

        fun ensure(addV: Int, addI: Int) {
            val needV = (vertCount + addV) * VERTEX_FLOATS
            if (needV > verts.size) {
                var next = verts.size * 2
                while (next < needV) next *= 2
                verts = verts.copyOf(next)
            }
            val needI = idxCount + addI
            if (needI > indices.size) {
                var next = indices.size * 2
                while (next < needI) next *= 2
                indices = indices.copyOf(next)
            }
        }

        fun pushVert(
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
            return id
        }

        fun pushTri(a: Int, b: Int, c: Int) {
            indices[idxCount++] = a.toShort()
            indices[idxCount++] = b.toShort()
            indices[idxCount++] = c.toShort()
        }
    }

    private data class CellKey(
        val cellX: Int,
        val cellZ: Int,
        val mat: MatId,
        val customMat: CustomWorldMat = CustomWorldMat.NONE
    )

    private val cellBuckets = LinkedHashMap<CellKey, MatBucket>()
    private val completedChunks = ArrayList<WorldMatChunk>()

    // Active tree local transform
    private var gx = 0f
    private var gy = 0f
    private var gz = 0f
    private var gCos = 1f
    private var gSin = 0f
    private var gScale = 1f
    private var curCellX = 0
    private var curCellZ = 0

    private fun setTreeTransform(x: Float, y: Float, z: Float, rotY: Float, scale: Float) {
        gx = x; gy = y; gz = z
        gCos = cos(rotY); gSin = sin(rotY)
        gScale = scale
        // Fine spatial grid in borderlands (260u), expanded Aurelia (520u), dense Amazon Rainforest (900u),
        // and coarser 1800u grid on other outer continents for crisp close-up frustum culling.
        val inAmazonBox = x in WorldGeography.TIER7_MIN_X..WorldGeography.TIER7_MAX_X &&
            z in WorldGeography.TIER7_MIN_Z..WorldGeography.TIER7_MAX_Z
        val cellSize = when {
            abs(x) < 620f && abs(z) < 620f -> 260f
            abs(x) < 6400f && abs(z) < 5200f -> 520f
            inAmazonBox -> 900f
            else -> 1800f
        }
        val tierTag = when {
            cellSize < 300f -> 0
            cellSize < 700f -> 5000
            cellSize < 1200f -> 10000
            else -> 20000
        }
        curCellX = floor(x / cellSize).toInt() + tierTag
        curCellZ = floor(z / cellSize).toInt() + tierTag
    }

    private fun wx(lx: Float, lz: Float) = gx + (lx * gCos + lz * gSin) * gScale
    private fun wy(ly: Float) = gy + ly * gScale
    private fun wz(lx: Float, lz: Float) = gz + (-lx * gSin + lz * gCos) * gScale
    private fun wnx(nx: Float, nz: Float) = nx * gCos + nz * gSin
    private fun wnz(nx: Float, nz: Float) = -nx * gSin + nz * gCos

    private fun lin(c: Float): Float = c.coerceIn(0f, 1f).pow(2.2f)

    private fun bucket(mat: MatId, customMat: CustomWorldMat = CustomWorldMat.NONE): MatBucket {
        val key = CellKey(curCellX, curCellZ, mat, customMat)
        val b = cellBuckets.getOrPut(key) { MatBucket() }
        if (b.vertCount > 26000) {
            flushBucket(mat, customMat, b)
        }
        return b
    }

    private fun flushBucket(mat: MatId, customMat: CustomWorldMat, b: MatBucket) {
        if (b.idxCount <= 0) return
        val vArr = b.verts.copyOf(b.vertCount * VERTEX_FLOATS)
        val iArr = b.indices.copyOf(b.idxCount)
        var minX = Float.POSITIVE_INFINITY; var minY = Float.POSITIVE_INFINITY; var minZ = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY; var maxY = Float.NEGATIVE_INFINITY; var maxZ = Float.NEGATIVE_INFINITY
        var i = 0
        while (i + 2 < vArr.size) {
            val x = vArr[i]; val y = vArr[i + 1]; val z = vArr[i + 2]
            if (x < minX) minX = x; if (x > maxX) maxX = x
            if (y < minY) minY = y; if (y > maxY) maxY = y
            if (z < minZ) minZ = z; if (z > maxZ) maxZ = z
            i += VERTEX_FLOATS
        }
        val cx = (minX + maxX) * 0.5f
        val cy = (minY + maxY) * 0.5f
        val cz = (minZ + maxZ) * 0.5f
        val dx = (maxX - minX) * 0.5f
        val dy = (maxY - minY) * 0.5f
        val dz = (maxZ - minZ) * 0.5f
        val radius = sqrt(dx * dx + dy * dy + dz * dz) + 12f
        completedChunks.add(WorldMatChunk(mat, vArr, iArr, cx, cy, cz, radius, customMat))
        b.vertCount = 0
        b.idxCount = 0
    }

    // Root-flared tapered bark trunk (MatId.TREE_BARK or CustomWorldMat.AMAZON_MOSSY_BARK)
    private fun addBarkTrunk(
        rBot: Float, rTop: Float, h: Float,
        flareAmt: Float, seed: Float, segs: Int, stacks: Int = 3,
        customMat: CustomWorldMat = CustomWorldMat.NONE
    ) {
        val b = bucket(MatId.TREE_BARK, customMat)
        val ringVerts = segs + 1
        val totalVerts = (stacks + 1) * ringVerts
        val totalIdx = stacks * segs * 6
        b.ensure(totalVerts, totalIdx)
        val base = b.vertCount
        val invH = 1f / max(0.01f, h)
        val tiltN = (rBot - rTop) * invH * 0.35f
        val vScale = max(1.2f, h * 0.85f)

        for (st in 0..stacks) {
            val t = st.toFloat() / stacks
            val ly = -0.35f + (h + 0.35f) * t
            val v = (1f - t) * vScale
            val ao = 0.56f + 0.44f * t
            val bendX = sin(t * 2.4f + seed) * rBot * 0.14f
            val bendZ = cos(t * 2.1f + seed * 1.3f) * rBot * 0.12f
            val flare = (1f - t).let { it * it * it } * flareAmt
            val baseRad = rBot + (rTop - rBot) * t

            for (i in 0..segs) {
                val frac = i.toFloat() / segs
                val a = frac * TWO_PI
                val c = cos(a); val s = sin(a)
                val root = 0.55f + 0.45f * cos(a * 4f + seed)
                val rad = baseRad * (1f + flare * root)
                val px = bendX + c * rad
                val pz = bendZ + s * rad
                b.pushVert(wx(px, pz), wy(ly), wz(px, pz), wnx(c, s), tiltN, wnz(c, s), frac * 2f, v, ao, ao, ao)
            }
        }
        for (st in 0 until stacks) {
            val r0 = base + st * ringVerts
            val r1 = r0 + ringVerts
            for (i in 0 until segs) {
                b.pushTri(r0 + i, r0 + i + 1, r1 + i + 1)
                b.pushTri(r0 + i, r1 + i + 1, r1 + i)
            }
        }
    }

    // Tapered angled 3D bark limb forking from trunk into crown (MatId.TREE_BARK or AMAZON_MOSSY_BARK)
    private fun addBarkBranch(
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        r0: Float, r1: Float, segs: Int = 5,
        customMat: CustomWorldMat = CustomWorldMat.NONE
    ) {
        val b = bucket(MatId.TREE_BARK, customMat)
        val dx = x1 - x0; val dy = y1 - y0; val dz = z1 - z0
        val len = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.01f)
        val ax = dx / len; val ay = dy / len; val az = dz / len
        var ux = 0f; var uy = 1f; var uz = 0f
        if (abs(ay) > 0.90f) { ux = 1f; uy = 0f }
        var tx = uy * az - uz * ay
        var ty = uz * ax - ux * az
        var tz = ux * ay - uy * ax
        val tl = sqrt(tx * tx + ty * ty + tz * tz).coerceAtLeast(1e-5f)
        tx /= tl; ty /= tl; tz /= tl
        val bx = ay * tz - az * ty; val by = az * tx - ax * tz; val bz = ax * ty - ay * tx

        val ringVerts = segs + 1
        b.ensure(ringVerts * 2, segs * 6)
        val base = b.vertCount
        val vLen = max(0.8f, len * 0.9f)
        for (i in 0..segs) {
            val frac = i.toFloat() / segs
            val a = frac * TWO_PI
            val cs = cos(a); val sn = sin(a)
            val nlx = tx * cs + bx * sn; val nly = ty * cs + by * sn; val nlz = tz * cs + bz * sn
            val wnxv = wnx(nlx, nlz); val wnzv = wnz(nlx, nlz)
            b.pushVert(wx(x0 + nlx * r0, z0 + nlz * r0), wy(y0 + nly * r0), wz(x0 + nlx * r0, z0 + nlz * r0), wnxv, nly, wnzv, frac, vLen, 0.72f, 0.72f, 0.72f)
            b.pushVert(wx(x1 + nlx * r1, z1 + nlz * r1), wy(y1 + nly * r1), wz(x1 + nlx * r1, z1 + nlz * r1), wnxv, nly, wnzv, frac, 0f, 0.88f, 0.88f, 0.88f)
        }
        for (i in 0 until segs) {
            val b0 = base + i * 2; val t0 = b0 + 1
            val b1 = b0 + 2; val t1 = b1 + 1
            b.pushTri(b0, b1, t1)
            b.pushTri(b0, t1, t0)
        }
    }

    // Compact shaded inner foliage core (MatId.FOLIAGE or CustomWorldMat.AMAZON_CANOPY)
    private fun addInnerFoliageCore(
        cx: Float, cy: Float, cz: Float,
        rx: Float, ry: Float, rz: Float,
        sr: Float, sg: Float, sb: Float,
        aoStrength: Float = 0.42f,
        customMat: CustomWorldMat = CustomWorldMat.NONE
    ) {
        val b = bucket(MatId.FOLIAGE, customMat)
        val count = (CORE_RINGS + 1) * (CORE_SEGS + 1)
        b.ensure(count, CORE_RINGS * CORE_SEGS * 6)
        val base = b.vertCount
        val lr = lin(sr); val lg = lin(sg); val lb = lin(sb)
        val minShade = 1f - aoStrength
        var uIdx = 0
        for (k in 0 until count) {
            val ux = CORE_UNIT[uIdx++]
            val uy = CORE_UNIT[uIdx++]
            val uz = CORE_UNIT[uIdx++]
            val u = CORE_UV[k * 2]
            val v = CORE_UV[k * 2 + 1]
            var nx = ux / max(0.05f, rx)
            var ny = uy / max(0.05f, ry)
            var nz = uz / max(0.05f, rz)
            val inv = 1f / max(1e-5f, sqrt(nx * nx + ny * ny + nz * nz))
            nx *= inv; ny *= inv; nz *= inv
            val shade = (minShade + aoStrength * (ny * 0.5f + 0.5f)).coerceIn(0.48f, 1.04f)
            val lx = cx + ux * rx
            val ly = cy + uy * ry
            val lz = cz + uz * rz
            b.pushVert(wx(lx, lz), wy(ly), wz(lx, lz), wnx(nx, nz), ny, wnz(nx, nz), u, v, lr * shade, lg * shade, lb * shade)
        }
        val rowStride = CORE_SEGS + 1
        for (ri in 0 until CORE_RINGS) {
            for (si in 0 until CORE_SEGS) {
                val i0 = base + ri * rowStride + si
                val i1 = i0 + 1
                val i2 = i0 + rowStride
                val i3 = i2 + 1
                if (ri > 0) b.pushTri(i0, i2, i1)
                if (ri < CORE_RINGS - 1) b.pushTri(i1, i2, i3)
            }
        }
    }

    // Cupped V-folded 3D alpha-cutout botanical leaf bough spray (MatId.TREE_LEAVES) with AAA transferred canopy normals!
    private fun addLeafBoughCard(
        bx: Float, by: Float, bz: Float,
        dirX: Float, dirY: Float, dirZ: Float,
        boughLen: Float, boughWid: Float,
        rollRad: Float,
        crownCy: Float,
        isConifer: Boolean, tileIdx: Int,
        lr: Float, lg: Float, lb: Float,
        innerAo: Float, tipAo: Float,
        cupDepth: Float = 0.19f,
        droopMul: Float = -1f
    ) {
        val b = bucket(MatId.TREE_LEAVES)
        val dLen = sqrt(dirX * dirX + dirY * dirY + dirZ * dirZ).coerceAtLeast(1e-5f)
        val fx = dirX / dLen; val fy = dirY / dLen; val fz = dirZ / dLen
        var rx = -fz; var ry = 0f; var rz = fx
        val rLen = sqrt(rx * rx + rz * rz)
        if (rLen < 1e-4f) { rx = 1f; ry = 0f; rz = 0f } else { rx /= rLen; rz /= rLen }
        val ux0 = fy * rz - fz * ry
        val uy0 = fz * rx - fx * rz
        val uz0 = fx * ry - fy * rx
        val cr = cos(rollRad); val sr = sin(rollRad)
        val sx = rx * cr + ux0 * sr; val sy = ry * cr + uy0 * sr; val sz = rz * cr + uz0 * sr
        val ux = -rx * sr + ux0 * cr; val uy = -ry * sr + uy0 * cr; val uz = -rz * sr + uz0 * cr

        val hw = boughWid * 0.5f
        val cup = boughWid * cupDepth
        val droop = if (droopMul >= 0f) -boughLen * droopMul else if (isConifer) -boughLen * 0.14f else -boughLen * 0.05f

        val p1x = bx + fx * boughLen; val p1y = by + fy * boughLen + droop; val p1z = bz + fz * boughLen
        val col = ((tileIdx % 3) + 3) % 3
        val u0 = col / 3f + 0.008f; val u1 = (col + 1) / 3f - 0.008f; val um = (u0 + u1) * 0.5f
        val vTip = if (isConifer) 0.508f else 0.008f
        val vBase = if (isConifer) 0.992f else 0.492f

        b.ensure(6, 12)
        fun pv(lx: Float, ly: Float, lz: Float, u: Float, v: Float, ao: Float): Int {
            var nx = lx; var ny = (ly - crownCy) * 1.15f + 0.34f; var nz = lz
            val nl = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)
            nx /= nl; ny /= nl; nz /= nl
            return b.pushVert(wx(lx, lz), wy(ly), wz(lx, lz), wnx(nx, nz), ny, wnz(nx, nz), u, v, lr * ao, lg * ao, lb * ao)
        }
        val vL0 = pv(bx - sx * hw - ux * cup * 0.45f, by - sy * hw - uy * cup * 0.45f, bz - sz * hw - uz * cup * 0.45f, u0, vBase, innerAo * 0.94f)
        val vC0 = pv(bx, by, bz, um, vBase, innerAo)
        val vR0 = pv(bx + sx * hw - ux * cup * 0.45f, by + sy * hw - uy * cup * 0.45f, bz + sz * hw - uz * cup * 0.45f, u1, vBase, innerAo * 0.94f)
        val vL1 = pv(p1x - sx * hw - ux * cup, p1y - sy * hw - uy * cup, p1z - sz * hw - uz * cup, u0, vTip, tipAo * 0.96f)
        val vC1 = pv(p1x, p1y, p1z, um, vTip, tipAo)
        val vR1 = pv(p1x + sx * hw - ux * cup, p1y + sy * hw - uy * cup, p1z + sz * hw - uz * cup, u1, vTip, tipAo * 0.96f)

        b.pushTri(vL0, vC0, vC1); b.pushTri(vL0, vC1, vL1)
        b.pushTri(vC0, vR0, vR1); b.pushTri(vC0, vR1, vC1)
    }

    /** Photorealistic European Oak Tree (identical craft to central Anno 1800 village oaks!) */
    fun addOakTree(
        x: Float, y0: Float, z: Float, scale: Float, rot: Float, seed: Int,
        sr: Float, sg: Float, sb: Float, detailed: Boolean = true
    ) {
        setTreeTransform(x, y0, z, rot, scale)
        val fSeed = seed * 1.73f
        val lr = lin(sr); val lg = lin(sg); val lb = lin(sb)

        // 1. Root-flared fissured bark trunk + visible primary limbs
        addBarkTrunk(rBot = 0.36f, rTop = 0.17f, h = 2.48f, flareAmt = 0.36f, seed = fSeed, segs = if (detailed) 8 else 5, stacks = if (detailed) 3 else 2)
        val limbN = if (detailed) 4 else 2
        for (li in 0 until limbN) {
            val ang = (li.toFloat() / limbN) * TWO_PI + sin(fSeed + li * 2.1f) * 0.42f
            val yS = 1.52f + (li % 2) * 0.24f
            val reach = 0.86f + (li % 2) * 0.18f
            val yE = 2.36f + (li % 2) * 0.26f
            addBarkBranch(0f, yS, 0f, cos(ang) * reach, yE, sin(ang) * reach, 0.15f, 0.065f, segs = 4)
        }

        // 2. Compact shaded photographic inner foliage core
        val crS = sr * 0.80f; val cgS = sg * 0.84f; val cbS = sb * 0.78f
        if (detailed) {
            addInnerFoliageCore(0f, 2.86f, 0f, 1.12f, 0.86f, 1.12f, crS, cgS, cbS)
            addInnerFoliageCore(-0.68f, 2.42f, 0.40f, 0.80f, 0.66f, 0.78f, crS * 0.90f, cgS * 0.92f, cbS * 0.90f)
            addInnerFoliageCore(0.70f, 2.46f, -0.36f, 0.82f, 0.68f, 0.80f, crS * 0.98f, cgS * 0.98f, cbS * 0.96f)
            addInnerFoliageCore(0.36f, 2.54f, 0.66f, 0.76f, 0.64f, 0.76f, crS * 0.93f, cgS * 0.94f, cbS * 0.92f)
            addInnerFoliageCore(-0.42f, 2.50f, -0.62f, 0.78f, 0.65f, 0.76f, crS * 0.88f, cgS * 0.90f, cbS * 0.88f)
            addInnerFoliageCore(0.08f, 3.36f, -0.08f, 0.76f, 0.64f, 0.76f, crS * 1.04f, cgS * 1.04f, cbS * 1.00f)
        } else {
            addInnerFoliageCore(0f, 2.74f, 0f, 1.44f, 1.04f, 1.44f, crS, cgS, cbS)
        }

        // 3. Layered 3D alpha-cutout European Oak bough sprays bursting outward from the crown!
        val crownCy = 2.74f
        val lowerN = if (detailed) 8 else 4
        val midN = if (detailed) 9 else 4
        val topN = if (detailed) 7 else 2
        val bScale = if (detailed) 1.0f else 1.18f
        for (i in 0 until lowerN) {
            val ang = (i.toFloat() / lowerN) * TWO_PI + sin(fSeed + i * 1.9f) * 0.28f
            val by = 2.06f + sin(fSeed + i * 2.7f) * 0.18f
            addLeafBoughCard(
                cos(ang) * 0.42f, by, sin(ang) * 0.42f,
                cos(ang), 0.14f + sin(fSeed + i * 3.1f) * 0.14f, sin(ang),
                (1.38f + (i % 3) * 0.14f) * bScale, (1.18f + (i % 2) * 0.16f) * bScale,
                sin(fSeed + i * 4.3f) * 0.52f, crownCy, false, seed + i,
                lr, lg, lb, 0.56f, 0.96f
            )
        }
        for (i in 0 until midN) {
            val ang = ((i + 0.5f) / midN) * TWO_PI + cos(fSeed + i * 2.3f) * 0.26f
            val by = 2.68f + cos(fSeed + i * 2.1f) * 0.22f
            addLeafBoughCard(
                cos(ang) * 0.38f, by, sin(ang) * 0.38f,
                cos(ang), 0.38f + sin(fSeed + i * 1.7f) * 0.16f, sin(ang),
                (1.36f + ((i + 1) % 3) * 0.13f) * bScale, (1.16f + (i % 2) * 0.15f) * bScale,
                cos(fSeed + i * 3.5f) * 0.58f, crownCy, false, seed + i + 1,
                lr, lg, lb, 0.66f, 1.08f
            )
        }
        for (i in 0 until topN) {
            val ang = (i.toFloat() / topN) * TWO_PI + sin(fSeed * 1.3f + i * 2.6f) * 0.35f
            val by = 3.24f + (i % 2) * 0.18f
            addLeafBoughCard(
                cos(ang) * 0.22f, by, sin(ang) * 0.22f,
                cos(ang) * 0.72f, 0.78f + (i % 3) * 0.14f, sin(ang) * 0.72f,
                (1.14f + (i % 2) * 0.14f) * bScale, (1.02f + (i % 2) * 0.12f) * bScale,
                sin(fSeed + i * 2.9f) * 0.65f, crownCy, false, seed + i + 2,
                lr, lg, lb, 0.76f, 1.15f
            )
        }
    }

    /** Photorealistic Norway Spruce / Pine Conifer (identical craft to central village conifers!) */
    fun addConiferTree(
        x: Float, y0: Float, z: Float, scale: Float, rot: Float, seed: Int,
        sr: Float, sg: Float, sb: Float, detailed: Boolean = true
    ) {
        setTreeTransform(x, y0, z, rot, scale)
        val fSeed = seed * 1.41f
        val lr = lin(sr); val lg = lin(sg); val lb = lin(sb)

        addBarkTrunk(rBot = 0.30f, rTop = 0.08f, h = 4.05f, flareAmt = 0.28f, seed = fSeed, segs = if (detailed) 7 else 5, stacks = if (detailed) 2 else 1)
        val crS = sr * 0.68f; val cgS = sg * 0.76f; val cbS = sb * 0.72f
        if (detailed) {
            addInnerFoliageCore(0f, 1.56f, 0f, 0.92f, 0.52f, 0.92f, crS * 0.86f, cgS * 0.88f, cbS * 0.88f)
            addInnerFoliageCore(0f, 2.38f, 0f, 0.76f, 0.50f, 0.76f, crS * 0.92f, cgS * 0.94f, cbS * 0.92f)
            addInnerFoliageCore(0f, 3.16f, 0f, 0.58f, 0.48f, 0.58f, crS * 0.98f, cgS * 1.00f, cbS * 0.98f)
            addInnerFoliageCore(0f, 3.88f, 0f, 0.38f, 0.44f, 0.38f, crS * 1.04f, cgS * 1.06f, cbS * 1.02f)
        } else {
            addInnerFoliageCore(0f, 1.88f, 0f, 0.96f, 0.92f, 0.96f, crS * 0.88f, cgS * 0.90f, cbS * 0.88f)
            addInnerFoliageCore(0f, 3.28f, 0f, 0.62f, 0.92f, 0.62f, crS * 0.98f, cgS * 1.00f, cbS * 0.98f)
        }

        val crownCy = 2.65f
        val whorls = if (detailed) {
            arrayOf(
                floatArrayOf(1.55f, 6f, 1.62f, 1.16f, -0.30f, 0.54f, 0.92f),
                floatArrayOf(2.26f, 5f, 1.42f, 1.04f, -0.24f, 0.60f, 0.98f),
                floatArrayOf(2.96f, 5f, 1.18f, 0.90f, -0.16f, 0.66f, 1.04f),
                floatArrayOf(3.62f, 4f, 0.92f, 0.74f, -0.06f, 0.74f, 1.10f),
                floatArrayOf(4.18f, 3f, 0.68f, 0.58f,  0.22f, 0.82f, 1.16f)
            )
        } else {
            arrayOf(
                floatArrayOf(1.62f, 4f, 1.80f, 1.36f, -0.28f, 0.54f, 0.92f),
                floatArrayOf(2.64f, 3f, 1.46f, 1.16f, -0.20f, 0.64f, 1.02f),
                floatArrayOf(3.64f, 3f, 0.98f, 0.84f,  0.04f, 0.76f, 1.12f)
            )
        }
        for (wi in whorls.indices) {
            val w = whorls[wi]
            val cnt = w[1].toInt()
            val twist = wi * 0.58f + fSeed * 0.3f
            for (bi in 0 until cnt) {
                val ang = twist + (bi.toFloat() / cnt) * TWO_PI + sin(fSeed + wi * 3.1f + bi * 1.7f) * 0.18f
                val by = w[0] + sin(fSeed + bi * 2.3f + wi) * 0.10f
                addLeafBoughCard(
                    cos(ang) * 0.12f, by, sin(ang) * 0.12f,
                    cos(ang), w[4], sin(ang),
                    w[2], w[3], sin(fSeed + wi * 2.1f + bi * 3.4f) * 0.22f,
                    crownCy, true, seed + wi + bi,
                    lr, lg, lb, w[5], w[6], cupDepth = 0.14f
                )
            }
        }
        val apexCnt = if (detailed) 2 else 1
        for (ai in 0 until apexCnt) {
            val ang = fSeed + ai * (PI.toFloat() * 0.5f)
            addLeafBoughCard(
                0f, 4.22f, 0f,
                cos(ang) * 0.14f, 0.98f, sin(ang) * 0.14f,
                0.76f, 0.52f, ang, crownCy, true, seed + ai,
                lr, lg, lb, 0.84f, 1.18f, cupDepth = 0.10f
            )
        }
    }

    /** Photorealistic Borderland Woodland Shrub / Bush (matches village bushes 1:1!) */
    fun addShrub(
        x: Float, y0: Float, z: Float, scale: Float, seed: Int,
        sr: Float, sg: Float, sb: Float
    ) {
        setTreeTransform(x, y0, z, (seed % 360) * (TWO_PI / 360f), scale)
        val lr = lin(sr); val lg = lin(sg); val lb = lin(sb)
        addInnerFoliageCore(0f, 0.26f, 0f, 0.86f, 0.52f, 0.82f, sr * 0.78f, sg * 0.82f, sb * 0.76f)
        val fSeed = seed * 2.17f
        for (bi in 0 until 6) {
            val ang = (bi.toFloat() / 6f) * TWO_PI + sin(fSeed + bi * 1.9f) * 0.26f
            addLeafBoughCard(
                cos(ang) * 0.10f, 0.14f + (bi % 2) * 0.08f, sin(ang) * 0.10f,
                cos(ang), 0.44f + (bi % 2) * 0.20f, sin(ang),
                1.18f + (bi % 2) * 0.16f, 1.00f + (bi % 3) * 0.10f,
                sin(fSeed + bi * 3.1f) * 0.48f, 0.34f, false, seed + bi,
                lr, lg, lb, 0.58f, 1.04f
            )
        }
    }

    /** Photorealistic Tropical Rainforest / Wetland Jungle Tree */
    fun addJungleTree(
        x: Float, y0: Float, z: Float, scale: Float, rot: Float, seed: Int,
        sr: Float, sg: Float, sb: Float
    ) {
        setTreeTransform(x, y0, z, rot, scale)
        val fSeed = seed * 1.61f
        val lr = lin(sr); val lg = lin(sg); val lb = lin(sb)
        addBarkTrunk(rBot = 0.48f, rTop = 0.22f, h = 3.35f, flareAmt = 0.48f, seed = fSeed, segs = 5, stacks = 2)
        for (li in 0 until 2) {
            val ang = (li.toFloat() / 2f) * TWO_PI + 0.4f
            addBarkBranch(0f, 2.35f, 0f, cos(ang) * 1.15f, 3.15f, sin(ang) * 1.15f, 0.18f, 0.08f, segs = 4)
        }
        val crS = sr * 0.78f; val cgS = sg * 0.84f; val cbS = sb * 0.76f
        addInnerFoliageCore(0f, 3.45f, 0f, 2.02f, 1.02f, 1.94f, crS, cgS, cbS)

        val crownCy = 3.45f
        for (i in 0 until 5) {
            val ang = (i.toFloat() / 5f) * TWO_PI + sin(fSeed + i * 1.7f) * 0.24f
            addLeafBoughCard(
                cos(ang) * 0.58f, 2.95f + (i % 2) * 0.22f, sin(ang) * 0.58f,
                cos(ang), 0.18f, sin(ang),
                2.15f, 1.82f, sin(fSeed + i * 3.2f) * 0.42f, crownCy, false, seed + i,
                lr, lg, lb, 0.56f, 1.02f
            )
        }
        for (i in 0 until 4) {
            val ang = ((i + 0.5f) / 4f) * TWO_PI + cos(fSeed + i * 2.1f) * 0.26f
            addLeafBoughCard(
                cos(ang) * 0.36f, 3.62f + (i % 2) * 0.18f, sin(ang) * 0.36f,
                cos(ang) * 0.84f, 0.52f, sin(ang) * 0.84f,
                1.88f, 1.62f, cos(fSeed + i * 2.8f) * 0.50f, crownCy, false, seed + i + 1,
                lr, lg, lb, 0.70f, 1.14f
            )
        }
    }

    /** Photorealistic Savanna Flat-Topped Umbrella Acacia */
    fun addSavannaAcacia(x: Float, y0: Float, z: Float, scale: Float, rot: Float, seed: Int) {
        setTreeTransform(x, y0, z, rot, scale)
        val fSeed = seed * 1.87f
        val sr = 1.08f; val sg = 1.00f; val sb = 0.66f
        val lr = lin(sr); val lg = lin(sg); val lb = lin(sb)

        addBarkTrunk(rBot = 0.32f, rTop = 0.15f, h = 2.45f, flareAmt = 0.30f, seed = fSeed, segs = 5, stacks = 1)
        for (li in 0 until 3) {
            val ang = (li.toFloat() / 3f) * TWO_PI + 0.35f
            addBarkBranch(0f, 1.88f, 0f, cos(ang) * 1.38f, 3.16f, sin(ang) * 1.38f, 0.13f, 0.055f, segs = 4)
        }
        addInnerFoliageCore(0f, 3.32f, 0f, 1.94f, 0.42f, 1.82f, sr * 0.78f, sg * 0.82f, sb * 0.74f)
        val crownCy = 3.28f
        for (i in 0 until 6) {
            val ang = (i.toFloat() / 6f) * TWO_PI + sin(fSeed + i * 1.5f) * 0.22f
            addLeafBoughCard(
                cos(ang) * 0.62f, 3.16f + (i % 2) * 0.14f, sin(ang) * 0.62f,
                cos(ang), 0.06f, sin(ang),
                2.12f, 1.72f, sin(fSeed + i * 2.4f) * 0.24f, crownCy, false, seed + i,
                lr, lg, lb, 0.60f, 1.06f, cupDepth = 0.10f
            )
        }
        for (i in 0 until 2) {
            val ang = (i.toFloat() / 2f) * TWO_PI + 0.6f
            addLeafBoughCard(
                cos(ang) * 0.28f, 3.44f, sin(ang) * 0.28f,
                cos(ang) * 0.92f, 0.28f, sin(ang) * 0.92f,
                1.52f, 1.36f, 0.18f, crownCy, false, seed + i + 2,
                lr, lg, lb, 0.74f, 1.14f, cupDepth = 0.10f
            )
        }
    }

    /** Photorealistic Desert Oasis Date Palm (curved bark stem + arching feathery frond sprays!) */
    fun addOasisPalm(x: Float, y0: Float, z: Float, scale: Float, rot: Float, seed: Int) {
        setTreeTransform(x, y0, z, rot, scale)
        val leanX = 0.58f
        addBarkBranch(0f, -0.45f, 0f, leanX * 0.45f, 1.85f, 0f, 0.28f, 0.19f, segs = 5)
        addBarkBranch(leanX * 0.45f, 1.80f, 0f, leanX, 3.88f, 0f, 0.19f, 0.13f, segs = 5)

        val lr = lin(0.96f); val lg = lin(1.12f); val lb = lin(0.76f)
        val crownCy = 3.88f
        for (f in 0 until 5) {
            val ang = (f.toFloat() / 5f) * TWO_PI + (seed % 5) * 0.18f
            addLeafBoughCard(
                leanX + cos(ang) * 0.10f, 3.84f, sin(ang) * 0.10f,
                cos(ang), 0.12f, sin(ang),
                2.08f, 1.12f, 0f, crownCy, true, seed + f,
                lr, lg, lb, 0.68f, 1.06f, cupDepth = 0.16f, droopMul = 0.34f
            )
        }
        for (f in 0 until 3) {
            val ang = ((f + 0.5f) / 3f) * TWO_PI + (seed % 3) * 0.25f
            addLeafBoughCard(
                leanX + cos(ang) * 0.06f, 3.92f, sin(ang) * 0.06f,
                cos(ang) * 0.76f, 0.64f, sin(ang) * 0.76f,
                1.56f, 0.94f, 0f, crownCy, true, seed + f + 1,
                lr, lg, lb, 0.78f, 1.14f, cupDepth = 0.14f, droopMul = 0.22f
            )
        }
    }

    // =========================================================================
    // ULTRA-PRECISION AMAZON RAINFOREST BOTANICAL FLORA (6 DISTINCT SPECIES)
    // Uses photorealistic CustomWorldMat.AMAZON_MOSSY_BARK, CustomWorldMat.AMAZON_CANOPY,
    // and alpha-cutout MatId.TREE_LEAVES for multi-tier emergent Ceiba/Kapok giants,
    // dense broadleaf canopy, riverbank stilt-root mangroves, multi-stem Açaí palms,
    // Giant Rainforest Tree Ferns with scarlet Heliconia spikes, and floating
    // Giant Victoria Amazonica Water Lilies with blossoms!
    // =========================================================================

    private fun addButtressFin(
        angle: Float,
        innerRad: Float,
        outerRad: Float,
        heightTop: Float,
        thickness: Float
    ) {
        val b = bucket(MatId.TREE_BARK, CustomWorldMat.AMAZON_MOSSY_BARK)
        val c = cos(angle)
        val s = sin(angle)
        val px = -s
        val pz = c
        val halfT = thickness * 0.5f
        val yBase = -0.58f
        val yMid = heightTop * 0.42f
        val rMid = innerRad + (outerRad - innerRad) * 0.58f
        b.ensure(12, 24)

        val nLx = wnx(px, pz); val nLz = wnz(px, pz)
        val nRx = -nLx; val nRz = -nLz
        val spDx = outerRad - innerRad
        val spDy = heightTop - yBase
        val spLen = sqrt(spDx * spDx + spDy * spDy).coerceAtLeast(0.01f)
        val spNr = spDy / spLen
        val spNy = spDx / spLen
        val nSx = wnx(c * spNr, s * spNr); val nSz = wnz(c * spNr, s * spNr)

        val vL0 = b.pushVert(wx(c * innerRad + px * halfT, s * innerRad + pz * halfT), wy(heightTop), wz(c * innerRad + px * halfT, s * innerRad + pz * halfT), nLx, 0.12f, nLz, 0.0f, 1.8f, 0.80f, 0.84f, 0.78f)
        val vL1 = b.pushVert(wx(c * innerRad + px * halfT * 1.35f, s * innerRad + pz * halfT * 1.35f), wy(yBase), wz(c * innerRad + px * halfT * 1.35f, s * innerRad + pz * halfT * 1.35f), nLx, 0.05f, nLz, 0.0f, 0.0f, 0.54f, 0.62f, 0.52f)
        val vL2 = b.pushVert(wx(c * rMid + px * halfT * 0.72f, s * rMid + pz * halfT * 0.72f), wy(yMid), wz(c * rMid + px * halfT * 0.72f, s * rMid + pz * halfT * 0.72f), nLx, 0.18f, nLz, 0.9f, 0.9f, 0.72f, 0.78f, 0.68f)
        val vL3 = b.pushVert(wx(c * outerRad + px * halfT * 0.45f, s * outerRad + pz * halfT * 0.45f), wy(yBase), wz(c * outerRad + px * halfT * 0.45f, s * outerRad + pz * halfT * 0.45f), nLx, 0.08f, nLz, 1.7f, 0.0f, 0.56f, 0.64f, 0.52f)
        b.pushTri(vL0, vL1, vL2)
        b.pushTri(vL2, vL1, vL3)

        val vR0 = b.pushVert(wx(c * innerRad - px * halfT, s * innerRad - pz * halfT), wy(heightTop), wz(c * innerRad - px * halfT, s * innerRad - pz * halfT), nRx, 0.12f, nRz, 0.0f, 1.8f, 0.80f, 0.84f, 0.78f)
        val vR1 = b.pushVert(wx(c * innerRad - px * halfT * 1.35f, s * innerRad - pz * halfT * 1.35f), wy(yBase), wz(c * innerRad - px * halfT * 1.35f, s * innerRad - pz * halfT * 1.35f), nRx, 0.05f, nRz, 0.0f, 0.0f, 0.54f, 0.62f, 0.52f)
        val vR2 = b.pushVert(wx(c * rMid - px * halfT * 0.72f, s * rMid - pz * halfT * 0.72f), wy(yMid), wz(c * rMid - px * halfT * 0.72f, s * rMid - pz * halfT * 0.72f), nRx, 0.18f, nRz, 0.9f, 0.9f, 0.72f, 0.78f, 0.68f)
        val vR3 = b.pushVert(wx(c * outerRad - px * halfT * 0.45f, s * outerRad - pz * halfT * 0.45f), wy(yBase), wz(c * outerRad - px * halfT * 0.45f, s * outerRad - pz * halfT * 0.45f), nRx, 0.08f, nRz, 1.7f, 0.0f, 0.56f, 0.64f, 0.52f)
        b.pushTri(vR0, vR2, vR1)
        b.pushTri(vR2, vR3, vR1)

        val vT0 = b.pushVert(wx(c * innerRad + px * halfT, s * innerRad + pz * halfT), wy(heightTop), wz(c * innerRad + px * halfT, s * innerRad + pz * halfT), nSx, spNy, nSz, 0.0f, 1.8f, 0.84f, 0.90f, 0.80f)
        val vT1 = b.pushVert(wx(c * innerRad - px * halfT, s * innerRad - pz * halfT), wy(heightTop), wz(c * innerRad - px * halfT, s * innerRad - pz * halfT), nSx, spNy, nSz, 0.35f, 1.8f, 0.84f, 0.90f, 0.80f)
        val vT2 = b.pushVert(wx(c * rMid + px * halfT * 0.72f, s * rMid + pz * halfT * 0.72f), wy(yMid), wz(c * rMid + px * halfT * 0.72f, s * rMid + pz * halfT * 0.72f), nSx, spNy, nSz, 0.0f, 0.9f, 0.78f, 0.86f, 0.74f)
        val vT3 = b.pushVert(wx(c * rMid - px * halfT * 0.72f, s * rMid - pz * halfT * 0.72f), wy(yMid), wz(c * rMid - px * halfT * 0.72f, s * rMid - pz * halfT * 0.72f), nSx, spNy, nSz, 0.35f, 0.9f, 0.78f, 0.86f, 0.74f)
        b.pushTri(vT0, vT2, vT1)
        b.pushTri(vT1, vT2, vT3)
        b.pushTri(vT2, vL3, vT3)
        b.pushTri(vT3, vL3, vR3)
    }

    private fun addHangingLiana(x0: Float, y0: Float, z0: Float, dropLen: Float, swayAng: Float) {
        val sx = cos(swayAng) * 0.22f
        val sz = sin(swayAng) * 0.22f
        val midY = y0 - dropLen * 0.52f
        val botY = y0 - dropLen
        addBarkBranch(x0, y0, z0, x0 + sx, midY, z0 + sz, 0.055f, 0.042f, segs = 3, customMat = CustomWorldMat.AMAZON_MOSSY_BARK)
        addBarkBranch(x0 + sx, midY, z0 + sz, x0 + sx * 0.65f, botY, z0 + sz * 0.65f, 0.042f, 0.028f, segs = 3, customMat = CustomWorldMat.AMAZON_MOSSY_BARK)
    }

    /** 1. ULTRA-PRECISION AMAZON KAPOK EMERGENT GIANT (Ceiba pentandra / 아마존 거대 카폭나무) */
    fun addAmazonKapokGiant(x: Float, y0: Float, z: Float, scale: Float, rot: Float, seed: Int) {
        setTreeTransform(x, y0, z, rot, scale)
        val fSeed = seed * 1.47f
        val sr = 0.72f + (seed % 5) * 0.03f
        val sg = 1.06f + ((seed / 3) % 4) * 0.03f
        val sb = 0.64f + ((seed / 7) % 3) * 0.03f
        val lr = lin(sr); val lg = lin(sg); val lb = lin(sb)

        addBarkTrunk(
            rBot = 0.54f, rTop = 0.25f, h = 5.15f,
            flareAmt = 0.42f, seed = fSeed, segs = 7, stacks = 4,
            customMat = CustomWorldMat.AMAZON_MOSSY_BARK
        )
        for (bi in 0 until 5) {
            val ang = (bi.toFloat() / 5f) * TWO_PI + sin(fSeed + bi * 1.7f) * 0.18f
            val reach = 1.38f + (bi % 2) * 0.26f
            val hTop = 1.75f + ((bi + seed) % 3) * 0.24f
            addButtressFin(ang, innerRad = 0.34f, outerRad = reach, heightTop = hTop, thickness = 0.22f)
        }
        for (li in 0 until 5) {
            val ang = (li.toFloat() / 5f) * TWO_PI + 0.28f + sin(fSeed + li * 2.1f) * 0.16f
            val reach = 2.05f + (li % 2) * 0.34f
            val tipY = 5.15f + (li % 3) * 0.32f
            val tx = cos(ang) * reach
            val tz = sin(ang) * reach
            addBarkBranch(0f, 3.85f + (li % 2) * 0.22f, 0f, tx, tipY, tz, 0.21f, 0.09f, segs = 5, customMat = CustomWorldMat.AMAZON_MOSSY_BARK)
            addHangingLiana(tx * 0.72f, tipY - 0.18f, tz * 0.72f, 1.95f + (li % 3) * 0.55f, ang + 1.1f)
        }

        addInnerFoliageCore(0f, 5.75f, 0f, 2.25f, 0.92f, 2.15f, sr * 0.96f, sg * 1.02f, sb * 0.92f, aoStrength = 0.38f, customMat = CustomWorldMat.AMAZON_CANOPY)
        addInnerFoliageCore(0f, 6.28f, 0f, 1.38f, 0.66f, 1.34f, sr * 1.06f, sg * 1.08f, sb * 0.96f, aoStrength = 0.30f, customMat = CustomWorldMat.AMAZON_CANOPY)
        for (ci in 0 until 5) {
            val ang = (ci.toFloat() / 5f) * TWO_PI + 0.28f
            val dist = 1.65f + (ci % 2) * 0.24f
            val cy = 5.38f + (ci % 3) * 0.24f
            val rx = 1.32f + (ci % 2) * 0.18f
            addInnerFoliageCore(
                cos(ang) * dist, cy, sin(ang) * dist,
                rx, 0.72f, rx * 0.94f,
                sr * (0.90f + (ci % 2) * 0.08f), sg * (0.98f + (ci % 3) * 0.04f), sb * 0.88f,
                aoStrength = 0.40f,
                customMat = CustomWorldMat.AMAZON_CANOPY
            )
        }

        val crownCy = 5.55f
        for (i in 0 until 10) {
            val ang = (i.toFloat() / 10f) * TWO_PI + sin(fSeed + i * 1.3f) * 0.16f
            val dist = 1.55f + (i % 2) * 0.35f
            addLeafBoughCard(
                cos(ang) * dist, 5.20f + (i % 3) * 0.26f, sin(ang) * dist,
                cos(ang), 0.14f + (i % 2) * 0.10f, sin(ang),
                2.55f, 2.05f, sin(fSeed + i * 2.1f) * 0.24f, crownCy, false, seed + i,
                lr, lg, lb, 0.54f, 1.08f, cupDepth = 0.22f
            )
        }
        for (i in 0 until 6) {
            val ang = ((i + 0.5f) / 6f) * TWO_PI + sin(fSeed + i * 1.9f) * 0.18f
            addLeafBoughCard(
                cos(ang) * 0.78f, 5.95f + (i % 2) * 0.22f, sin(ang) * 0.78f,
                cos(ang) * 0.84f, 0.52f, sin(ang) * 0.84f,
                2.15f, 1.75f, sin(fSeed + i * 2.7f) * 0.22f, crownCy, false, seed + i + 10,
                lr, lg, lb, 0.68f, 1.14f, cupDepth = 0.20f
            )
        }
        for (i in 0 until 2) {
            val ang = i * PI.toFloat() + 0.7f
            addLeafBoughCard(
                cos(ang) * 0.18f, 6.42f, sin(ang) * 0.18f,
                cos(ang) * 0.45f, 0.88f, sin(ang) * 0.45f,
                1.65f, 1.48f, 0.15f, crownCy, false, seed + i + 16,
                lr, lg, lb, 0.78f, 1.18f, cupDepth = 0.18f
            )
        }
    }

    /** 2. ULTRA-PRECISION AMAZON BROADLEAF CANOPY TREE (아마존 밀림 수관목) */
    fun addAmazonCanopyTree(
        x: Float, y0: Float, z: Float, scale: Float, rot: Float, seed: Int,
        sr: Float = 0.74f, sg: Float = 1.04f, sb: Float = 0.66f
    ) {
        setTreeTransform(x, y0, z, rot, scale)
        val fSeed = seed * 1.63f
        val lr = lin(sr); val lg = lin(sg); val lb = lin(sb)

        addBarkTrunk(
            rBot = 0.42f, rTop = 0.20f, h = 3.65f,
            flareAmt = 0.56f, seed = fSeed, segs = 6, stacks = 3,
            customMat = CustomWorldMat.AMAZON_MOSSY_BARK
        )
        for (bi in 0 until 3) {
            val ang = (bi.toFloat() / 3f) * TWO_PI + fSeed * 0.4f
            addButtressFin(ang, innerRad = 0.26f, outerRad = 0.92f, heightTop = 1.12f, thickness = 0.17f)
        }
        for (li in 0 until 4) {
            val ang = (li.toFloat() / 4f) * TWO_PI + 0.35f + sin(fSeed + li) * 0.20f
            val tx = cos(ang) * 1.48f
            val tz = sin(ang) * 1.48f
            val ty = 3.78f + (li % 2) * 0.30f
            addBarkBranch(0f, 2.70f, 0f, tx, ty, tz, 0.16f, 0.07f, segs = 4, customMat = CustomWorldMat.AMAZON_MOSSY_BARK)
            if (li % 2 == 0) {
                addHangingLiana(tx * 0.74f, ty - 0.15f, tz * 0.74f, 1.45f + (li % 3) * 0.35f, ang + 0.8f)
            }
        }

        addInnerFoliageCore(0f, 4.22f, 0f, 1.78f, 0.96f, 1.70f, sr * 0.92f, sg * 1.00f, sb * 0.90f, aoStrength = 0.40f, customMat = CustomWorldMat.AMAZON_CANOPY)
        for (ci in 0 until 3) {
            val ang = (ci.toFloat() / 3f) * TWO_PI + 0.45f + fSeed * 0.25f
            addInnerFoliageCore(
                cos(ang) * 1.12f, 3.85f + (ci % 2) * 0.26f, sin(ang) * 1.12f,
                1.14f, 0.74f, 1.08f,
                sr * 0.88f, sg * 0.96f, sb * 0.86f,
                aoStrength = 0.42f,
                customMat = CustomWorldMat.AMAZON_CANOPY
            )
        }

        val crownCy = 4.05f
        for (i in 0 until 8) {
            val ang = (i.toFloat() / 8f) * TWO_PI + sin(fSeed + i * 1.6f) * 0.20f
            addLeafBoughCard(
                cos(ang) * 0.98f, 3.72f + (i % 2) * 0.32f, sin(ang) * 0.98f,
                cos(ang), 0.18f + (i % 2) * 0.12f, sin(ang),
                2.28f, 1.88f, sin(fSeed + i * 2.3f) * 0.26f, crownCy, false, seed + i,
                lr, lg, lb, 0.54f, 1.08f, cupDepth = 0.21f
            )
        }
        for (i in 0 until 4) {
            val ang = ((i + 0.4f) / 4f) * TWO_PI + sin(fSeed + i * 2.1f) * 0.22f
            addLeafBoughCard(
                cos(ang) * 0.42f, 4.48f, sin(ang) * 0.42f,
                cos(ang) * 0.78f, 0.62f, sin(ang) * 0.78f,
                1.82f, 1.56f, sin(fSeed + i * 1.9f) * 0.22f, crownCy, false, seed + i + 8,
                lr, lg, lb, 0.70f, 1.16f, cupDepth = 0.19f
            )
        }
    }

    /** 3. ULTRA-PRECISION AMAZON RIVERBANK STILT-ROOT MANGROVE (아마존 강변 맹그로브 / 홍수림) */
    fun addAmazonStiltMangrove(x: Float, y0: Float, z: Float, scale: Float, rot: Float, seed: Int) {
        setTreeTransform(x, y0, z, rot, scale)
        val fSeed = seed * 1.91f
        val sr = 0.66f + (seed % 3) * 0.04f
        val sg = 1.05f + ((seed / 2) % 3) * 0.04f
        val sb = 0.68f + (seed % 2) * 0.04f
        val lr = lin(sr); val lg = lin(sg); val lb = lin(sb)

        for (ri in 0 until 7) {
            val ang = (ri.toFloat() / 7f) * TWO_PI + sin(fSeed + ri * 1.4f) * 0.16f
            val attachY = 1.18f + (ri % 3) * 0.24f
            val kneeR = 0.72f + (ri % 2) * 0.18f
            val kneeY = 0.56f + (ri % 2) * 0.14f
            val footR = 1.24f + (ri % 3) * 0.22f
            val kx = cos(ang) * kneeR
            val kz = sin(ang) * kneeR
            val fx = cos(ang) * footR
            val fz = sin(ang) * footR
            addBarkBranch(0f, attachY, 0f, kx, kneeY, kz, 0.11f, 0.085f, segs = 4, customMat = CustomWorldMat.AMAZON_MOSSY_BARK)
            addBarkBranch(kx, kneeY, kz, fx, -1.15f, fz, 0.085f, 0.06f, segs = 4, customMat = CustomWorldMat.AMAZON_MOSSY_BARK)
        }
        addBarkBranch(0f, 0.95f, 0f, 0.16f, 2.55f, 0.08f, 0.26f, 0.18f, segs = 5, customMat = CustomWorldMat.AMAZON_MOSSY_BARK)
        for (li in 0 until 3) {
            val ang = (li.toFloat() / 3f) * TWO_PI + 0.5f
            addBarkBranch(0.14f, 2.25f, 0.06f, 0.14f + cos(ang) * 1.22f, 3.05f + (li % 2) * 0.20f, 0.06f + sin(ang) * 1.22f, 0.14f, 0.065f, segs = 4, customMat = CustomWorldMat.AMAZON_MOSSY_BARK)
        }

        addInnerFoliageCore(0.14f, 3.12f, 0.06f, 1.56f, 0.78f, 1.48f, sr * 0.92f, sg * 1.00f, sb * 0.92f, aoStrength = 0.38f, customMat = CustomWorldMat.AMAZON_CANOPY)
        addInnerFoliageCore(0.95f, 2.75f, 0.42f, 0.96f, 0.60f, 0.92f, sr * 0.88f, sg * 0.96f, sb * 0.90f, aoStrength = 0.40f, customMat = CustomWorldMat.AMAZON_CANOPY)
        addInnerFoliageCore(-0.78f, 2.84f, -0.52f, 0.92f, 0.58f, 0.88f, sr * 0.90f, sg * 0.98f, sb * 0.88f, aoStrength = 0.40f, customMat = CustomWorldMat.AMAZON_CANOPY)

        val crownCy = 3.02f
        for (i in 0 until 9) {
            val ang = (i.toFloat() / 9f) * TWO_PI + sin(fSeed + i * 1.7f) * 0.18f
            addLeafBoughCard(
                0.12f + cos(ang) * 0.72f, 2.88f + (i % 3) * 0.18f, 0.06f + sin(ang) * 0.72f,
                cos(ang), 0.10f + (i % 2) * 0.16f, sin(ang),
                1.92f, 1.54f, sin(fSeed + i * 2.0f) * 0.22f, crownCy, false, seed + i,
                lr, lg, lb, 0.58f, 1.10f, cupDepth = 0.20f
            )
        }
    }

    /** 4. ULTRA-PRECISION MULTI-STEM AMAZON AÇAÍ PALM CLUSTER (아마존 아사이 야자) */
    fun addAmazonAcaiPalm(x: Float, y0: Float, z: Float, scale: Float, rot: Float, seed: Int) {
        setTreeTransform(x, y0, z, rot, scale)
        val stemCount = if (seed % 3 == 0) 3 else 2
        val lr = lin(0.76f); val lg = lin(1.12f); val lb = lin(0.64f)

        for (st in 0 until stemCount) {
            val stAng = (st.toFloat() / stemCount) * TWO_PI + (seed % 5) * 0.25f
            val h = 4.45f - st * 0.58f
            val lean = 0.72f + st * 0.24f
            val bx = cos(stAng) * 0.16f
            val bz = sin(stAng) * 0.16f
            val mx = bx + cos(stAng) * lean * 0.48f
            val mz = bz + sin(stAng) * lean * 0.48f
            val tx = bx + cos(stAng) * lean
            val tz = bz + sin(stAng) * lean

            addBarkBranch(bx, -0.52f, bz, mx, h * 0.48f, mz, 0.18f, 0.13f, segs = 5, customMat = CustomWorldMat.AMAZON_MOSSY_BARK)
            addBarkBranch(mx, h * 0.46f, mz, tx, h, tz, 0.13f, 0.09f, segs = 5, customMat = CustomWorldMat.AMAZON_MOSSY_BARK)
            addInnerFoliageCore(tx, h - 0.08f, tz, 0.24f, 0.42f, 0.24f, 0.64f, 0.96f, 0.54f, aoStrength = 0.30f, customMat = CustomWorldMat.AMAZON_CANOPY)

            for (f in 0 until 5) {
                val ang = (f.toFloat() / 5f) * TWO_PI + st * 0.62f + (seed % 4) * 0.2f
                addLeafBoughCard(
                    tx + cos(ang) * 0.08f, h + 0.04f, tz + sin(ang) * 0.08f,
                    cos(ang), 0.16f, sin(ang),
                    2.18f, 1.06f, 0f, h, true, seed + st * 7 + f,
                    lr, lg, lb, 0.64f, 1.12f, cupDepth = 0.18f, droopMul = 0.42f
                )
            }
            for (f in 0 until 3) {
                val ang = ((f + 0.5f) / 3f) * TWO_PI + st * 0.5f
                addLeafBoughCard(
                    tx + cos(ang) * 0.05f, h + 0.12f, tz + sin(ang) * 0.05f,
                    cos(ang) * 0.72f, 0.68f, sin(ang) * 0.72f,
                    1.64f, 0.92f, 0f, h, true, seed + st * 7 + f + 5,
                    lr, lg, lb, 0.74f, 1.18f, cupDepth = 0.15f, droopMul = 0.26f
                )
            }
        }
    }

    /** 5. ULTRA-PRECISION AMAZON GIANT TREE FERN & SCARLET HELICONIA (아마존 거대 양치류 · 헬리코니아) */
    fun addAmazonGiantFern(x: Float, y0: Float, z: Float, scale: Float, rot: Float, seed: Int) {
        setTreeTransform(x, y0, z, rot, scale)
        val lr = lin(0.68f); val lg = lin(1.08f); val lb = lin(0.58f)

        addBarkTrunk(
            rBot = 0.24f, rTop = 0.18f, h = 0.92f,
            flareAmt = 0.25f, seed = seed * 1.3f, segs = 5, stacks = 1,
            customMat = CustomWorldMat.AMAZON_MOSSY_BARK
        )
        addInnerFoliageCore(0f, 1.05f, 0f, 0.62f, 0.42f, 0.62f, 0.62f, 1.00f, 0.52f, aoStrength = 0.34f, customMat = CustomWorldMat.AMAZON_CANOPY)

        val crownCy = 1.05f
        for (f in 0 until 8) {
            val ang = (f.toFloat() / 8f) * TWO_PI + (seed % 7) * 0.12f
            val lift = if (f % 2 == 0) 0.18f else 0.44f
            val len = if (f % 2 == 0) 1.78f else 1.46f
            addLeafBoughCard(
                cos(ang) * 0.14f, 0.96f, sin(ang) * 0.14f,
                cos(ang), lift, sin(ang),
                len, 0.96f, 0f, crownCy, true, seed + f,
                lr, lg, lb, 0.58f, 1.12f, cupDepth = 0.16f, droopMul = 0.38f
            )
        }
        for (hi in 0 until 3) {
            val ang = (hi.toFloat() / 3f) * TWO_PI + 0.4f + (seed % 5) * 0.3f
            val hx = cos(ang) * 0.46f
            val hz = sin(ang) * 0.46f
            val hy = 1.38f + (hi % 2) * 0.22f
            addInnerFoliageCore(hx, hy, hz, 0.18f, 0.36f, 0.18f, 1.00f, 0.32f + hi * 0.10f, 0.14f, aoStrength = 0.20f, customMat = CustomWorldMat.NONE)
            addInnerFoliageCore(hx * 1.12f, hy + 0.22f, hz * 1.12f, 0.12f, 0.22f, 0.12f, 1.00f, 0.72f, 0.18f, aoStrength = 0.18f, customMat = CustomWorldMat.NONE)
        }
    }

    /** 6. ULTRA-PRECISION GIANT VICTORIA AMAZONICA WATER LILY (빅토리아 수련) */
    fun addVictoriaLilyPad(
        x: Float, waterY: Float, z: Float,
        scale: Float, rot: Float, seed: Int,
        withFlower: Boolean = true
    ) {
        setTreeTransform(x, waterY + 0.08f, z, rot, scale)
        val bPad = bucket(MatId.FOLIAGE, CustomWorldMat.AMAZON_CANOPY)
        val segs = 12
        val padRad = 1.0f
        val rimH = 0.14f
        val activeSegs = segs - 1
        bPad.ensure(1 + (activeSegs + 1) * 3, activeSegs * 15)

        val lrC = lin(0.58f + (seed % 3) * 0.04f)
        val lgC = lin(0.96f + ((seed / 2) % 3) * 0.04f)
        val lbC = lin(0.52f)
        val lrRim = lin(0.76f)
        val lgRim = lin(0.94f)
        val lbRim = lin(0.50f)
        val lrExt = lin(0.68f)
        val lgExt = lin(0.28f)
        val lbExt = lin(0.24f)

        val cIdx = bPad.pushVert(wx(0f, 0f), wy(0.01f), wz(0f, 0f), 0f, 1f, 0f, 0.5f, 0.5f, lrC, lgC, lbC)
        val innerRing = IntArray(activeSegs + 1)
        val lipRing = IntArray(activeSegs + 1)
        val baseRing = IntArray(activeSegs + 1)

        val totalSpan = TWO_PI * 0.95f
        for (i in 0..activeSegs) {
            val frac = i.toFloat() / activeSegs
            val a = frac * totalSpan
            val ca = cos(a)
            val sa = sin(a)
            val u = 0.5f + ca * 0.46f
            val v = 0.5f + sa * 0.46f
            val nOx = wnx(ca, sa)
            val nOz = wnz(ca, sa)
            val rIn = padRad * 0.94f
            innerRing[i] = bPad.pushVert(wx(ca * rIn, sa * rIn), wy(0.015f), wz(ca * rIn, sa * rIn), 0f, 1f, 0f, u, v, lrC * 0.96f, lgC * 0.98f, lbC * 0.96f)
            lipRing[i] = bPad.pushVert(wx(ca * padRad, sa * padRad), wy(rimH), wz(ca * padRad, sa * padRad), nOx * 0.45f, 0.89f, nOz * 0.45f, u, v, lrRim, lgRim, lbRim)
            baseRing[i] = bPad.pushVert(wx(ca * padRad, sa * padRad), wy(-0.02f), wz(ca * padRad, sa * padRad), nOx, 0.08f, nOz, frac * 2f, 0.1f, lrExt, lgExt, lbExt)
        }
        for (i in 0 until activeSegs) {
            bPad.pushTri(cIdx, innerRing[i + 1], innerRing[i])
            bPad.pushTri(innerRing[i], innerRing[i + 1], lipRing[i + 1])
            bPad.pushTri(innerRing[i], lipRing[i + 1], lipRing[i])
            bPad.pushTri(lipRing[i], lipRing[i + 1], baseRing[i + 1])
            bPad.pushTri(lipRing[i], baseRing[i + 1], baseRing[i])
        }

        if (withFlower) {
            val isRose = (seed % 3 == 0)
            val pr = if (isRose) 0.98f else 0.99f
            val pg = if (isRose) 0.66f else 0.96f
            val pb = if (isRose) 0.76f else 0.88f
            val fOffX = cos(seed * 1.1f) * 0.22f
            val fOffZ = sin(seed * 1.1f) * 0.22f
            for (p in 0 until 6) {
                val pa = (p.toFloat() / 6f) * TWO_PI + seed * 0.4f
                addInnerFoliageCore(
                    fOffX + cos(pa) * 0.17f, 0.14f, fOffZ + sin(pa) * 0.17f,
                    0.13f, 0.08f, 0.13f,
                    pr, pg, pb, aoStrength = 0.16f, customMat = CustomWorldMat.NONE
                )
            }
            addInnerFoliageCore(fOffX, 0.19f, fOffZ, 0.11f, 0.10f, 0.11f, 1.00f, 0.86f, 0.36f, aoStrength = 0.14f, customMat = CustomWorldMat.NONE)
        }
    }

    /**
     * 7. INTERLOCKING MULTI-CROWN AMAZON RAINFOREST CANOPY GROVE (아마존 밀림 연속 수관 군락)
     * Creates a dense, billowing, cauliflower-textured multi-tier canopy sea that seals the
     * rainforest floor with overlapping photorealistic AMAZON_CANOPY PBR domes, mossy trunks,
     * drooping liana curtains, and bursting tropical leaf sprays.
     */
    fun addAmazonCanopyGrove(x: Float, y0: Float, z: Float, scale: Float, rot: Float, seed: Int) {
        setTreeTransform(x, y0, z, rot, scale)

        // 3 interlocked mossy rainforest trunks supporting staggered multi-height canopy tiers
        val subX = floatArrayOf(0f, 1.85f, -1.72f)
        val subZ = floatArrayOf(0f, 1.24f, 1.38f)
        val subH = floatArrayOf(3.45f, 2.75f, 2.55f)
        val crPal = floatArrayOf(0.56f, 0.68f, 0.50f)
        val cgPal = floatArrayOf(0.96f, 1.08f, 0.88f)
        val cbPal = floatArrayOf(0.48f, 0.56f, 0.44f)

        for (t in 0 until 3) {
            val tx = subX[t]
            val tz = subZ[t]
            val th = subH[t] + ((seed + t * 5) % 4) * 0.18f
            val rBot = if (t == 0) 0.46f else 0.34f
            addBarkBranch(
                tx, -0.35f, tz,
                tx + ((t - 1) * 0.18f), th * 0.92f, tz + (if (t == 0) 0f else 0.14f),
                rBot, rBot * 0.58f,
                segs = 5, customMat = CustomWorldMat.AMAZON_MOSSY_BARK
            )
            val domeRx = (if (t == 0) 2.55f else 2.15f) + ((seed + t * 3) % 3) * 0.16f
            val domeRy = (if (t == 0) 1.38f else 1.15f)
            val domeRz = (if (t == 0) 2.45f else 2.05f) + ((seed + t * 7) % 3) * 0.16f
            val cr = crPal[t]
            val cg = cgPal[t]
            val cb = cbPal[t]
            addInnerFoliageCore(
                tx, th, tz, domeRx, domeRy, domeRz,
                cr, cg, cb, aoStrength = 0.42f, customMat = CustomWorldMat.AMAZON_CANOPY
            )
            // Secondary billowy sub-dome for rich Amazon cauliflower-canopy silhouette from orbit & close-up
            val subAng = t * 2.1f + (seed % 9) * 0.35f
            addInnerFoliageCore(
                tx + cos(subAng) * domeRx * 0.56f, th + domeRy * 0.24f, tz + sin(subAng) * domeRz * 0.56f,
                domeRx * 0.68f, domeRy * 0.72f, domeRz * 0.68f,
                (cr + 0.08f).coerceAtMost(0.95f), (cg + 0.06f).coerceAtMost(1.14f), cb,
                aoStrength = 0.34f, customMat = CustomWorldMat.AMAZON_CANOPY
            )
            val lr = lin(cr); val lg = lin(cg); val lb = lin(cb)
            val sprayCount = if (t == 0) 6 else 4
            for (k in 0 until sprayCount) {
                val a = (k.toFloat() / sprayCount) * TWO_PI + t * 0.75f + (seed % 5) * 0.22f
                addLeafBoughCard(
                    tx + cos(a) * domeRx * 0.45f, th + 0.18f, tz + sin(a) * domeRz * 0.45f,
                    cos(a), 0.22f + (k % 2) * 0.26f, sin(a),
                    2.25f, 1.55f, tx, th, true, seed + t * 19 + k,
                    lr, lg, lb, 0.54f, 1.12f, cupDepth = 0.20f, droopMul = 0.26f
                )
            }
        }
        // Hanging jungle lianas draping down between the interlocked canopy trunks
        for (vi in 0 until 3) {
            val va = vi * 2.1f + (seed % 7) * 0.4f
            addHangingLiana(cos(va) * 1.48f, subH[0] - 0.15f, sin(va) * 1.48f, 2.25f + (vi % 2) * 0.45f, va + 0.7f)
        }
    }

    /**
     * 8. VIBRANT AMAZON MACAW FLOCK (아마존 붉은 금강앵무 · 청황 금강앵무 편대 비행)
     * Soaring sculptural Scarlet & Blue-and-Gold Macaws gliding gracefully above the emerald canopy.
     */
    fun addAmazonMacawFlock(x: Float, y: Float, z: Float, scale: Float, rot: Float, seed: Int) {
        setTreeTransform(x, y, z, rot, scale)
        val b = bucket(MatId.FOLIAGE, CustomWorldMat.NONE)
        val birdCount = 4
        b.ensure(birdCount * 16, birdCount * 30)

        for (bi in 0 until birdCount) {
            val isBlueGold = ((seed + bi) % 2 == 1)
            // V-formation spread
            val bx = (bi - 1.5f) * 3.8f + (((seed + bi * 7) % 5) - 2) * 0.45f
            val by = (bi % 2) * 1.35f - abs(bi - 1.5f) * 0.45f
            val bz = -abs(bi - 1.5f) * 2.9f + (bi % 3) * 0.4f
            val flap = if (bi % 2 == 0) 0.42f else -0.22f

            // Body & wing pigments (vivid scarlet/gold/cobalt OR cobalt-turquoise/golden-yellow)
            val bodyR = lin(if (isBlueGold) 0.12f else 0.96f)
            val bodyG = lin(if (isBlueGold) 0.62f else 0.14f)
            val bodyB = lin(if (isBlueGold) 0.94f else 0.12f)
            val midR = lin(0.99f); val midG = lin(0.82f); val midB = lin(0.10f)
            val tipR = lin(if (isBlueGold) 0.08f else 0.12f)
            val tipG = lin(if (isBlueGold) 0.34f else 0.36f)
            val tipB = lin(if (isBlueGold) 0.88f else 0.95f)

            // Elongated macaw torso + flowing tail + outstretched swept double-sided wings
            val vHead = b.pushVert(wx(bx, bz + 1.15f), wy(by + 0.12f), wz(bx, bz + 1.15f), 0f, 1f, 0f, 0.5f, 0.1f, bodyR, bodyG, bodyB)
            val vChest = b.pushVert(wx(bx, bz + 0.25f), wy(by - 0.14f), wz(bx, bz + 0.25f), 0f, 1f, 0f, 0.5f, 0.4f, midR, midG, midB)
            val vBack = b.pushVert(wx(bx, bz - 0.15f), wy(by + 0.22f), wz(bx, bz - 0.15f), 0f, 1f, 0f, 0.5f, 0.5f, bodyR, bodyG, bodyB)
            val vTailL = b.pushVert(wx(bx - 0.24f, bz - 2.35f), wy(by - 0.04f), wz(bx - 0.24f, bz - 2.35f), 0f, 1f, 0f, 0.4f, 0.95f, bodyR, bodyG, bodyB)
            val vTailR = b.pushVert(wx(bx + 0.24f, bz - 2.35f), wy(by - 0.04f), wz(bx + 0.24f, bz - 2.35f), 0f, 1f, 0f, 0.6f, 0.95f, bodyR, bodyG, bodyB)
            // Left & right golden mid-wings + royal-blue swept wingtips
            val vLInner = b.pushVert(wx(bx - 1.35f, bz + 0.22f), wy(by + flap * 0.65f + 0.15f), wz(bx - 1.35f, bz + 0.22f), 0f, 1f, 0f, 0.2f, 0.4f, midR, midG, midB)
            val vLTip = b.pushVert(wx(bx - 2.85f, bz - 0.58f), wy(by + flap * 1.45f), wz(bx - 2.85f, bz - 0.58f), 0f, 1f, 0f, 0.02f, 0.7f, tipR, tipG, tipB)
            val vRInner = b.pushVert(wx(bx + 1.35f, bz + 0.22f), wy(by + flap * 0.65f + 0.15f), wz(bx + 1.35f, bz + 0.22f), 0f, 1f, 0f, 0.8f, 0.4f, midR, midG, midB)
            val vRTip = b.pushVert(wx(bx + 2.85f, bz - 0.58f), wy(by + flap * 1.45f), wz(bx + 2.85f, bz - 0.58f), 0f, 1f, 0f, 0.98f, 0.7f, tipR, tipG, tipB)

            // Double-sided triangles so soaring macaws stay vivid from both above and below
            b.pushTri(vHead, vLInner, vBack); b.pushTri(vHead, vBack, vLInner)
            b.pushTri(vHead, vBack, vRInner); b.pushTri(vHead, vRInner, vBack)
            b.pushTri(vLInner, vLTip, vBack); b.pushTri(vLInner, vBack, vLTip)
            b.pushTri(vRInner, vBack, vRTip); b.pushTri(vRInner, vRTip, vBack)
            b.pushTri(vBack, vTailL, vTailR); b.pushTri(vBack, vTailR, vTailL)
            b.pushTri(vHead, vChest, vBack); b.pushTri(vHead, vBack, vChest)
        }
    }

    /**
     * 9. ULTRA-PRECISION AMAZON BLACK CAIMAN (아마존 카이만 악어)
     * Basking armored Amazon caiman with tapered snout, ridged dorsal scutes, clawed limbs & curving tail.
     */
    fun addAmazonCaiman(x: Float, y0: Float, z: Float, scale: Float, rot: Float, seed: Int) {
        setTreeTransform(x, y0 + 0.08f, z, rot, scale)
        // Armored dark olive-obsidian torso & raised dorsal osteoderm ridge
        addInnerFoliageCore(0f, 0.34f, 0f, 0.62f, 0.34f, 1.55f, 0.22f, 0.28f, 0.16f, aoStrength = 0.38f, customMat = CustomWorldMat.NONE)
        addInnerFoliageCore(0f, 0.58f, -0.05f, 0.34f, 0.18f, 1.25f, 0.15f, 0.20f, 0.11f, aoStrength = 0.42f, customMat = CustomWorldMat.NONE)
        // Broad muscular skull + long tapered snout + raised yellow-olive brow ridges
        addInnerFoliageCore(0f, 0.40f, 1.62f, 0.46f, 0.28f, 0.62f, 0.24f, 0.30f, 0.17f, aoStrength = 0.32f, customMat = CustomWorldMat.NONE)
        addInnerFoliageCore(0f, 0.30f, 2.38f, 0.30f, 0.18f, 0.78f, 0.26f, 0.31f, 0.18f, aoStrength = 0.28f, customMat = CustomWorldMat.NONE)
        addInnerFoliageCore(-0.22f, 0.58f, 1.68f, 0.10f, 0.10f, 0.12f, 0.78f, 0.72f, 0.24f, aoStrength = 0.16f, customMat = CustomWorldMat.NONE)
        addInnerFoliageCore(0.22f, 0.58f, 1.68f, 0.10f, 0.10f, 0.12f, 0.78f, 0.72f, 0.24f, aoStrength = 0.16f, customMat = CustomWorldMat.NONE)
        // Splayed muscular front & hind legs
        for (lx in floatArrayOf(-0.68f, 0.68f)) {
            addInnerFoliageCore(lx, 0.18f, 0.78f, 0.34f, 0.16f, 0.24f, 0.24f, 0.28f, 0.16f, aoStrength = 0.30f, customMat = CustomWorldMat.NONE)
            addInnerFoliageCore(lx * 1.06f, 0.18f, -0.82f, 0.38f, 0.18f, 0.28f, 0.22f, 0.27f, 0.15f, aoStrength = 0.30f, customMat = CustomWorldMat.NONE)
        }
        // Long curving segmented armored tail sweeping organically left or right
        val curveDir = if (seed % 2 == 0) 1f else -1f
        addInnerFoliageCore(curveDir * 0.18f, 0.28f, -1.85f, 0.40f, 0.26f, 0.95f, 0.19f, 0.24f, 0.14f, aoStrength = 0.36f, customMat = CustomWorldMat.NONE)
        addInnerFoliageCore(curveDir * 0.56f, 0.22f, -2.85f, 0.26f, 0.20f, 0.92f, 0.16f, 0.21f, 0.12f, aoStrength = 0.36f, customMat = CustomWorldMat.NONE)
        addInnerFoliageCore(curveDir * 1.08f, 0.16f, -3.72f, 0.14f, 0.14f, 0.78f, 0.14f, 0.18f, 0.10f, aoStrength = 0.36f, customMat = CustomWorldMat.NONE)
    }

    /**
     * 10. ICONIC AMAZON PINK RIVER DOLPHIN / BOTO (아마존 분홍돌고래 · 보토)
     * Graceful rose-pink freshwater dolphin arching above the Amazon rivers & oxbow lakes.
     */
    fun addAmazonPinkDolphin(x: Float, waterY: Float, z: Float, scale: Float, rot: Float, seed: Int) {
        setTreeTransform(x, waterY + 0.05f, z, rot, scale)
        // Arching rose-pink body cresting smoothly through the water surface
        val pr = 0.96f; val pg = 0.62f + (seed % 3) * 0.04f; val pb = 0.70f + (seed % 2) * 0.05f
        addInnerFoliageCore(0f, 0.36f, 0.15f, 0.44f, 0.42f, 1.25f, pr, pg, pb, aoStrength = 0.24f, customMat = CustomWorldMat.NONE)
        // Characteristic rounded bulbous melon forehead & long slender Amazon boto snout
        addInnerFoliageCore(0f, 0.28f, 1.28f, 0.32f, 0.30f, 0.46f, pr * 0.98f, pg * 0.96f, pb * 0.98f, aoStrength = 0.20f, customMat = CustomWorldMat.NONE)
        addInnerFoliageCore(0f, 0.14f, 1.92f, 0.12f, 0.11f, 0.52f, 0.92f, 0.56f, 0.65f, aoStrength = 0.20f, customMat = CustomWorldMat.NONE)
        // Low broad Amazon river-dolphin dorsal ridge
        addInnerFoliageCore(0f, 0.72f, -0.18f, 0.11f, 0.24f, 0.56f, 0.90f, 0.52f, 0.62f, aoStrength = 0.22f, customMat = CustomWorldMat.NONE)
        // Swept pectoral flippers + arching tail stock & broad pink tail fluke
        addInnerFoliageCore(-0.56f, 0.14f, 0.35f, 0.42f, 0.09f, 0.26f, 0.92f, 0.56f, 0.64f, aoStrength = 0.20f, customMat = CustomWorldMat.NONE)
        addInnerFoliageCore(0.56f, 0.14f, 0.35f, 0.42f, 0.09f, 0.26f, 0.92f, 0.56f, 0.64f, aoStrength = 0.20f, customMat = CustomWorldMat.NONE)
        addInnerFoliageCore(0f, 0.22f, -1.25f, 0.26f, 0.25f, 0.78f, pr * 0.94f, pg * 0.94f, pb * 0.95f, aoStrength = 0.26f, customMat = CustomWorldMat.NONE)
        addInnerFoliageCore(0f, 0.06f, -2.02f, 0.74f, 0.09f, 0.32f, 0.90f, 0.52f, 0.62f, aoStrength = 0.20f, customMat = CustomWorldMat.NONE)
    }

    fun build(): List<WorldMatChunk> {
        val order = arrayOf(
            MatId.TREE_BARK to CustomWorldMat.NONE,
            MatId.TREE_BARK to CustomWorldMat.AMAZON_MOSSY_BARK,
            MatId.FOLIAGE to CustomWorldMat.NONE,
            MatId.FOLIAGE to CustomWorldMat.AMAZON_CANOPY,
            MatId.TREE_LEAVES to CustomWorldMat.NONE
        )
        val flushed = HashSet<CellKey>()
        for ((mat, customMat) in order) {
            for ((key, bucket) in cellBuckets) {
                if (key.mat == mat && key.customMat == customMat) {
                    flushBucket(mat, customMat, bucket)
                    flushed.add(key)
                }
            }
        }
        for ((key, bucket) in cellBuckets) {
            if (key !in flushed) {
                flushBucket(key.mat, key.customMat, bucket)
            }
        }
        cellBuckets.clear()
        return completedChunks
    }

    companion object {
        private const val VERTEX_FLOATS = 11
        private const val TWO_PI = (PI * 2.0).toFloat()
        private const val CORE_RINGS = 3
        private const val CORE_SEGS = 6

        private val CORE_UNIT = FloatArray((CORE_RINGS + 1) * (CORE_SEGS + 1) * 3)
        private val CORE_UV = FloatArray((CORE_RINGS + 1) * (CORE_SEGS + 1) * 2)

        init {
            var uIdx = 0
            var uvIdx = 0
            for (r in 0..CORE_RINGS) {
                val phi = (r.toFloat() / CORE_RINGS) * PI.toFloat()
                val sinP = sin(phi); val cosP = cos(phi)
                val v = (r.toFloat() / CORE_RINGS) * 1.8f
                for (s in 0..CORE_SEGS) {
                    val th = (s.toFloat() / CORE_SEGS) * TWO_PI
                    CORE_UNIT[uIdx++] = sinP * cos(th)
                    CORE_UNIT[uIdx++] = cosP
                    CORE_UNIT[uIdx++] = sinP * sin(th)
                    CORE_UV[uvIdx++] = (s.toFloat() / CORE_SEGS) * 2.2f
                    CORE_UV[uvIdx++] = v
                }
            }
        }
    }
}
