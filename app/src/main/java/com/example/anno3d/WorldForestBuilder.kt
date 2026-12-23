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

    private data class CellKey(val cellX: Int, val cellZ: Int, val mat: MatId)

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
        // Fine spatial grid in borderlands (260u cells) & expanded Aurelia continent (520u cells)
        // for tight close-up frustum culling, coarser 1800u grid on distant continents.
        val cellSize = when {
            abs(x) < 620f && abs(z) < 620f -> 260f
            abs(x) < 6400f && abs(z) < 5200f -> 520f
            else -> 1800f
        }
        val tierTag = when {
            cellSize < 300f -> 0
            cellSize < 800f -> 5000
            else -> 10000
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

    private fun bucket(mat: MatId): MatBucket {
        val key = CellKey(curCellX, curCellZ, mat)
        val b = cellBuckets.getOrPut(key) { MatBucket() }
        if (b.vertCount > 26000) {
            flushBucket(mat, b)
        }
        return b
    }

    private fun flushBucket(mat: MatId, b: MatBucket) {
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
        completedChunks.add(WorldMatChunk(mat, vArr, iArr, cx, cy, cz, radius, CustomWorldMat.NONE))
        b.vertCount = 0
        b.idxCount = 0
    }

    // Root-flared tapered bark trunk (MatId.TREE_BARK)
    private fun addBarkTrunk(
        rBot: Float, rTop: Float, h: Float,
        flareAmt: Float, seed: Float, segs: Int, stacks: Int = 3
    ) {
        val b = bucket(MatId.TREE_BARK)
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

    // Tapered angled 3D bark limb forking from trunk into crown (MatId.TREE_BARK)
    private fun addBarkBranch(
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        r0: Float, r1: Float, segs: Int = 5
    ) {
        val b = bucket(MatId.TREE_BARK)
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

    // Compact shaded inner foliage core (MatId.FOLIAGE) using photorealistic oak foliage texture
    private fun addInnerFoliageCore(
        cx: Float, cy: Float, cz: Float,
        rx: Float, ry: Float, rz: Float,
        sr: Float, sg: Float, sb: Float,
        aoStrength: Float = 0.42f
    ) {
        val b = bucket(MatId.FOLIAGE)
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

    fun build(): List<WorldMatChunk> {
        // Flush grouped by MatId so drawSettlements batches identical materials consecutively!
        val order = arrayOf(MatId.TREE_BARK, MatId.FOLIAGE, MatId.TREE_LEAVES)
        for (mat in order) {
            for ((key, bucket) in cellBuckets) {
                if (key.mat == mat) {
                    flushBucket(mat, bucket)
                }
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
