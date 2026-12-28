package com.example.anno3d

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * High-precision smooth-shaded 3D geometry & living-leaf botanical primitive builder for the
 * Anno 1800 Sunlit Tuscan Vineyard Estate ("아노 포도 재배지").
 *
 * Uses the exact same alpha-cutout 3D V-cupped living botanical leaf bough cards
 * (`MatId.TREE_LEAVES` + `CustomWorldMat.NONE`, activating shader `groundMode = -7f`
 * and live wind sway `0.068f`) as the locked central village's trees so cypresses,
 * olive trees, grapevines & rose bushes feature airy individual living leaves instead
 * of solid spheres.
 *
 * Guarantees exact vertex formats:
 * - WorldMatChunk: 11 floats/vert (px, py, pz, nx, ny, nz, u, v, linR, linG, linB)
 * - shadowVerts:   5 floats/vert (x, y, z, u, v) with u, v in {-1, +1} (30 floats/quad)
 * - waterVerts:    5 floats/vert (x, y, z, -depthNorm, flow) (30 floats/quad for OCEAN_FS)
 */
internal class VineyardMeshBuilder(
    val ox: Float,
    val oz: Float
) {
    companion object {
        private const val VERTEX_FLOATS = 11
        private const val TWO_PI = (PI * 2.0).toFloat()
        private const val MAX_VERTS_PER_CHUNK = 24000
        private fun lin(c: Float): Float = c.coerceIn(0f, 1.35f).pow(2.2f)
    }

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
            cr: Float, cg: Float, cb: Float
        ): Int {
            ensure(1, 0)
            val idx = vertCount++
            val o = idx * VERTEX_FLOATS
            verts[o] = px; verts[o + 1] = py; verts[o + 2] = pz
            verts[o + 3] = nx; verts[o + 4] = ny; verts[o + 5] = nz
            verts[o + 6] = u; verts[o + 7] = v
            verts[o + 8] = cr; verts[o + 9] = cg; verts[o + 10] = cb
            if (px < minX) minX = px; if (px > maxX) maxX = px
            if (py < minY) minY = py; if (py > maxY) maxY = py
            if (pz < minZ) minZ = pz; if (pz > maxZ) maxZ = pz
            return idx
        }

        fun pushTri(a: Int, b: Int, c: Int) {
            ensure(0, 3)
            indices[idxCount++] = a.toShort()
            indices[idxCount++] = b.toShort()
            indices[idxCount++] = c.toShort()
        }
    }

    private val buckets = ArrayList<Bucket>(24)
    private val finishedChunks = ArrayList<WorldMatChunk>(36)
    private var shadowArr = FloatArray(1024 * 5)
    private var shadowSize = 0
    private var waterArr = FloatArray(256 * 5)
    private var waterSize = 0

    fun gy(lx: Float, lz: Float): Float = WorldVineyardBuilder.renderedTerrainY(ox + lx, oz + lz)

    private fun bucket(mat: MatId, custom: CustomWorldMat = CustomWorldMat.NONE, addV: Int = 64): Bucket {
        var b = buckets.firstOrNull { it.mat == mat && it.custom == custom }
        if (b == null) {
            b = Bucket(mat, custom)
            buckets.add(b)
        }
        if (b.vertCount + addV >= MAX_VERTS_PER_CHUNK && b.idxCount > 0) {
            finishedChunks.add(toChunk(b))
            b.vertCount = 0; b.idxCount = 0
            b.minX = Float.POSITIVE_INFINITY; b.maxX = Float.NEGATIVE_INFINITY
            b.minY = Float.POSITIVE_INFINITY; b.maxY = Float.NEGATIVE_INFINITY
            b.minZ = Float.POSITIVE_INFINITY; b.maxZ = Float.NEGATIVE_INFINITY
        }
        return b
    }

    private fun toChunk(b: Bucket): WorldMatChunk {
        val cx = (b.minX + b.maxX) * 0.5f
        val cy = (b.minY + b.maxY) * 0.5f
        val cz = (b.minZ + b.maxZ) * 0.5f
        val dx = (b.maxX - b.minX) * 0.5f
        val dy = (b.maxY - b.minY) * 0.5f
        val dz = (b.maxZ - b.minZ) * 0.5f
        return WorldMatChunk(
            mat = b.mat,
            verts = b.verts.copyOf(b.vertCount * VERTEX_FLOATS),
            indices = b.indices.copyOf(b.idxCount),
            cx = cx, cy = cy, cz = cz,
            radius = sqrt(dx * dx + dy * dy + dz * dz) + 1.8f,
            customMat = b.custom
        )
    }

    fun build(): WorldVineyardData {
        for (b in buckets) {
            if (b.idxCount > 0) finishedChunks.add(toChunk(b))
        }
        return WorldVineyardData(
            matChunks = finishedChunks,
            shadowVerts = shadowArr.copyOf(shadowSize),
            waterVerts = waterArr.copyOf(waterSize)
        )
    }

    /** Exact 5-float shadow quad (x, y, z, u, v) with u,v in {-1, +1} (30 floats/quad). */
    fun addShadowQuad(lcx: Float, lcz: Float, halfW: Float, halfD: Float) {
        val wx = ox + lcx + 0.763f * halfW * 0.30f
        val wz = oz + lcz + 0.646f * halfD * 0.30f
        val x0 = wx - halfW; val z0 = wz - halfD
        val x1 = wx + halfW; val z1 = wz - halfD
        val x2 = wx + halfW; val z2 = wz + halfD
        val x3 = wx - halfW; val z3 = wz + halfD
        val y0 = WorldVineyardBuilder.renderedTerrainY(x0, z0) + 0.08f
        val y1 = WorldVineyardBuilder.renderedTerrainY(x1, z1) + 0.08f
        val y2 = WorldVineyardBuilder.renderedTerrainY(x2, z2) + 0.08f
        val y3 = WorldVineyardBuilder.renderedTerrainY(x3, z3) + 0.08f
        if (shadowSize + 30 > shadowArr.size) shadowArr = shadowArr.copyOf(shadowArr.size * 2)
        fun emit(px: Float, py: Float, pz: Float, u: Float, v: Float) {
            shadowArr[shadowSize++] = px; shadowArr[shadowSize++] = py; shadowArr[shadowSize++] = pz
            shadowArr[shadowSize++] = u; shadowArr[shadowSize++] = v
        }
        emit(x0, y0, z0, -1f, -1f); emit(x1, y1, z1, 1f, -1f); emit(x2, y2, z2, 1f, 1f)
        emit(x0, y0, z0, -1f, -1f); emit(x2, y2, z2, 1f, 1f); emit(x3, y3, z3, -1f, 1f)
    }

    /** Exact 5-float live animated water quad (x, y, z, -depthNorm, flow) for OCEAN_FS. */
    fun addWaterQuad(
        lx0: Float, lz0: Float, lx1: Float, lz1: Float,
        wy: Float, depth: Float = 0.44f, flow: Float = 0f
    ) {
        val x0 = ox + lx0; val z0 = oz + lz0
        val x1 = ox + lx1; val z1 = oz + lz1
        val uVal = -depth.coerceIn(0.08f, 1.0f)
        if (waterSize + 30 > waterArr.size) waterArr = waterArr.copyOf(waterArr.size * 2)
        fun emit(px: Float, py: Float, pz: Float) {
            waterArr[waterSize++] = px; waterArr[waterSize++] = py; waterArr[waterSize++] = pz
            waterArr[waterSize++] = uVal; waterArr[waterSize++] = flow
        }
        emit(x0, wy, z0); emit(x0, wy, z1); emit(x1, wy, z1)
        emit(x0, wy, z0); emit(x1, wy, z1); emit(x1, wy, z0)
    }

    fun addTri(
        mat: MatId,
        ax: Float, ay: Float, az: Float,
        bx: Float, by: Float, bz: Float,
        cx: Float, cy: Float, cz: Float,
        ua: Float, va: Float, ub: Float, vb: Float, uc: Float, vc: Float,
        r: Float = 1f, g: Float = 1f, b: Float = 1f,
        custom: CustomWorldMat = CustomWorldMat.NONE
    ) {
        val bk = bucket(mat, custom, 3)
        val ux = bx - ax; val uy = by - ay; val uz = bz - az
        val vx = cx - ax; val vy = cy - ay; val vz = cz - az
        var nx = uy * vz - uz * vy
        var ny = uz * vx - ux * vz
        var nz = ux * vy - uy * vx
        val len = sqrt(nx * nx + ny * ny + nz * nz)
        if (len > 1e-6f) { nx /= len; ny /= len; nz /= len } else { nx = 0f; ny = 1f; nz = 0f }
        val cr = lin(r); val cg = lin(g); val cb = lin(b)
        val ia = bk.pushVert(ox + ax, ay, oz + az, nx, ny, nz, ua, va, cr, cg, cb)
        val ib = bk.pushVert(ox + bx, by, oz + bz, nx, ny, nz, ub, vb, cr, cg, cb)
        val ic = bk.pushVert(ox + cx, cy, oz + cz, nx, ny, nz, uc, vc, cr, cg, cb)
        bk.pushTri(ia, ib, ic)
    }

    fun addQuad(
        mat: MatId,
        ax: Float, ay: Float, az: Float,
        bx: Float, by: Float, bz: Float,
        cx: Float, cy: Float, cz: Float,
        dx: Float, dy: Float, dz: Float,
        u0: Float, v0: Float, u1: Float, v1: Float,
        r: Float = 1f, g: Float = 1f, b: Float = 1f,
        custom: CustomWorldMat = CustomWorldMat.NONE,
        aoBot: Float = 1.0f,
        aoTop: Float = 1.0f
    ) {
        val bk = bucket(mat, custom, 4)
        val ux = bx - ax; val uy = by - ay; val uz = bz - az
        val vx = dx - ax; val vy = dy - ay; val vz = dz - az
        var nx = uy * vz - uz * vy
        var ny = uz * vx - ux * vz
        var nz = ux * vy - uy * vx
        val len = sqrt(nx * nx + ny * ny + nz * nz)
        if (len > 1e-6f) { nx /= len; ny /= len; nz /= len } else { nx = 0f; ny = 1f; nz = 0f }
        val rb = lin(r * aoBot); val gb = lin(g * aoBot); val bb = lin(b * aoBot)
        val rt = lin(r * aoTop); val gt = lin(g * aoTop); val bt = lin(b * aoTop)
        val ia = bk.pushVert(ox + ax, ay, oz + az, nx, ny, nz, u0, v0, rb, gb, bb)
        val ib = bk.pushVert(ox + bx, by, oz + bz, nx, ny, nz, u1, v0, rb, gb, bb)
        val ic = bk.pushVert(ox + cx, cy, oz + cz, nx, ny, nz, u1, v1, rt, gt, bt)
        val id = bk.pushVert(ox + dx, dy, oz + dz, nx, ny, nz, u0, v1, rt, gt, bt)
        bk.pushTri(ia, ib, ic)
        bk.pushTri(ia, ic, id)
    }

    /** Vertical color-gradient quad (ideal for sky-reflective realistic architectural window panes!). */
    fun addGradientQuad(
        mat: MatId,
        ax: Float, ay: Float, az: Float,
        bx: Float, by: Float, bz: Float,
        cx: Float, cy: Float, cz: Float,
        dx: Float, dy: Float, dz: Float,
        rBot: Float, gBot: Float, bBot: Float,
        rTop: Float, gTop: Float, bTop: Float,
        custom: CustomWorldMat = CustomWorldMat.NONE
    ) {
        val bk = bucket(mat, custom, 4)
        val ux = bx - ax; val uy = by - ay; val uz = bz - az
        val vx = dx - ax; val vy = dy - ay; val vz = dz - az
        var nx = uy * vz - uz * vy
        var ny = uz * vx - ux * vz
        var nz = ux * vy - uy * vx
        val len = sqrt(nx * nx + ny * ny + nz * nz)
        if (len > 1e-6f) { nx /= len; ny /= len; nz /= len } else { nx = 0f; ny = 1f; nz = 0f }
        val rb = lin(rBot); val gb = lin(gBot); val bb = lin(bBot)
        val rt = lin(rTop); val gt = lin(gTop); val bt = lin(bTop)
        val ia = bk.pushVert(ox + ax, ay, oz + az, nx, ny, nz, 0f, 0f, rb, gb, bb)
        val ib = bk.pushVert(ox + bx, by, oz + bz, nx, ny, nz, 1f, 0f, rb, gb, bb)
        val ic = bk.pushVert(ox + cx, cy, oz + cz, nx, ny, nz, 1f, 1f, rt, gt, bt)
        val id = bk.pushVert(ox + dx, dy, oz + dz, nx, ny, nz, 0f, 1f, rt, gt, bt)
        bk.pushTri(ia, ib, ic)
        bk.pushTri(ia, ic, id)
    }

    fun addSmoothQuad(
        mat: MatId,
        ax: Float, ay: Float, az: Float, nax: Float, nay: Float, naz: Float,
        bx: Float, by: Float, bz: Float, nbx: Float, nby: Float, nbz: Float,
        cx: Float, cy: Float, cz: Float, ncx: Float, ncy: Float, ncz: Float,
        dx: Float, dy: Float, dz: Float, ndx: Float, ndy: Float, ndz: Float,
        u0: Float, v0: Float, u1: Float, v1: Float,
        r: Float = 1f, g: Float = 1f, b: Float = 1f,
        custom: CustomWorldMat = CustomWorldMat.NONE,
        aoBot: Float = 1.0f,
        aoTop: Float = 1.0f
    ) {
        val bk = bucket(mat, custom, 4)
        val rb = lin(r * aoBot); val gb = lin(g * aoBot); val bb = lin(b * aoBot)
        val rt = lin(r * aoTop); val gt = lin(g * aoTop); val bt = lin(b * aoTop)
        val ia = bk.pushVert(ox + ax, ay, oz + az, nax, nay, naz, u0, v0, rb, gb, bb)
        val ib = bk.pushVert(ox + bx, by, oz + bz, nbx, nby, nbz, u1, v0, rb, gb, bb)
        val ic = bk.pushVert(ox + cx, cy, oz + cz, ncx, ncy, ncz, u1, v1, rt, gt, bt)
        val id = bk.pushVert(ox + dx, dy, oz + dz, ndx, ndy, ndz, u0, v1, rt, gt, bt)
        bk.pushTri(ia, ib, ic)
        bk.pushTri(ia, ic, id)
    }

    fun addBox(
        mat: MatId,
        cx: Float, y0: Float, cz: Float,
        w: Float, h: Float, d: Float,
        r: Float = 1f, g: Float = 1f, b: Float = 1f,
        uvScale: Float = 0.42f,
        custom: CustomWorldMat = CustomWorldMat.NONE,
        rotY: Float = 0f,
        aoBot: Float = 0.86f
    ) {
        val hw = w * 0.5f; val hd = d * 0.5f; val y1 = y0 + h
        val cs = cos(rotY); val sn = sin(rotY)
        fun tx(lx: Float, ly: Float, lz: Float) = floatArrayOf(cx + lx * cs - lz * sn, ly, cz + lx * sn + lz * cs)
        fun side(p0: FloatArray, p1: FloatArray, p2: FloatArray, p3: FloatArray, uSpan: Float, vSpan: Float, sh: Float) {
            addQuad(mat, p0[0], p0[1], p0[2], p1[0], p1[1], p1[2], p2[0], p2[1], p2[2], p3[0], p3[1], p3[2], 0f, 0f, uSpan, vSpan, r * sh, g * sh, b * sh, custom, aoBot, 1.02f)
        }
        val a = tx(-hw, y0, hd); val bP = tx(hw, y0, hd); val c = tx(hw, y1, hd); val dP = tx(-hw, y1, hd)
        val e = tx(hw, y0, -hd); val f = tx(-hw, y0, -hd); val gP = tx(-hw, y1, -hd); val hP = tx(hw, y1, -hd)
        side(a, bP, c, dP, w * uvScale, h * uvScale, 1.00f)
        side(e, f, gP, hP, w * uvScale, h * uvScale, 0.90f)
        side(bP, e, hP, c, d * uvScale, h * uvScale, 0.96f)
        side(f, a, dP, gP, d * uvScale, h * uvScale, 0.92f)
        addQuad(mat, dP[0], dP[1], dP[2], c[0], c[1], c[2], hP[0], hP[1], hP[2], gP[0], gP[1], gP[2], 0f, 0f, w * uvScale, d * uvScale, r * 1.04f, g * 1.04f, b * 1.04f, custom)
        addQuad(mat, f[0], f[1], f[2], e[0], e[1], e[2], bP[0], bP[1], bP[2], a[0], a[1], a[2], 0f, 0f, w * uvScale, d * uvScale, r * 0.72f, g * 0.72f, b * 0.72f, custom)
    }

    fun addTaperedBox(
        mat: MatId,
        cx: Float, y0: Float, cz: Float,
        wBot: Float, dBot: Float, wTop: Float, dTop: Float, h: Float,
        r: Float = 1f, g: Float = 1f, b: Float = 1f,
        uvScale: Float = 0.42f,
        custom: CustomWorldMat = CustomWorldMat.NONE,
        rotY: Float = 0f,
        aoBot: Float = 0.84f
    ) {
        val hw0 = wBot * 0.5f; val hd0 = dBot * 0.5f
        val hw1 = wTop * 0.5f; val hd1 = dTop * 0.5f
        val y1 = y0 + h
        val cs = cos(rotY); val sn = sin(rotY)
        fun tx(lx: Float, ly: Float, lz: Float) = floatArrayOf(cx + lx * cs - lz * sn, ly, cz + lx * sn + lz * cs)
        val a = tx(-hw0, y0, hd0); val bP = tx(hw0, y0, hd0); val c = tx(hw1, y1, hd1); val dP = tx(-hw1, y1, hd1)
        val e = tx(hw0, y0, -hd0); val f = tx(-hw0, y0, -hd0); val gP = tx(-hw1, y1, -hd1); val hP = tx(hw1, y1, -hd1)
        val wAvg = (wBot + wTop) * 0.5f; val dAvg = (dBot + dTop) * 0.5f
        addQuad(mat, a[0], a[1], a[2], bP[0], bP[1], bP[2], c[0], c[1], c[2], dP[0], dP[1], dP[2], 0f, 0f, wAvg * uvScale, h * uvScale, r, g, b, custom, aoBot, 1.02f)
        addQuad(mat, e[0], e[1], e[2], f[0], f[1], f[2], gP[0], gP[1], gP[2], hP[0], hP[1], hP[2], 0f, 0f, wAvg * uvScale, h * uvScale, r * 0.90f, g * 0.90f, b * 0.90f, custom, aoBot, 1.02f)
        addQuad(mat, bP[0], bP[1], bP[2], e[0], e[1], e[2], hP[0], hP[1], hP[2], c[0], c[1], c[2], 0f, 0f, dAvg * uvScale, h * uvScale, r * 0.96f, g * 0.96f, b * 0.96f, custom, aoBot, 1.02f)
        addQuad(mat, f[0], f[1], f[2], a[0], a[1], a[2], dP[0], dP[1], dP[2], gP[0], gP[1], gP[2], 0f, 0f, dAvg * uvScale, h * uvScale, r * 0.92f, g * 0.92f, b * 0.92f, custom, aoBot, 1.02f)
        if (wTop > 0.01f && dTop > 0.01f) {
            addQuad(mat, dP[0], dP[1], dP[2], c[0], c[1], c[2], hP[0], hP[1], hP[2], gP[0], gP[1], gP[2], 0f, 0f, wTop * uvScale, dTop * uvScale, r * 1.04f, g * 1.04f, b * 1.04f, custom)
        }
    }

    fun addCylinder(
        mat: MatId,
        cx: Float, y0: Float, cz: Float,
        rBot: Float, rTop: Float, h: Float,
        segs: Int = 10,
        r: Float = 1f, g: Float = 1f, b: Float = 1f,
        custom: CustomWorldMat = CustomWorldMat.NONE,
        capTop: Boolean = true,
        aoBot: Float = 0.88f,
        uvRepeats: Float = 2f
    ) {
        val y1 = y0 + h
        val dr = rBot - rTop
        val slopeLen = sqrt(h * h + dr * dr).coerceAtLeast(1e-4f)
        val nRadial = h / slopeLen
        val nUp = dr / slopeLen
        for (i in 0 until segs) {
            val a0 = i.toFloat() / segs * TWO_PI
            val a1 = (i + 1).toFloat() / segs * TWO_PI
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            addSmoothQuad(
                mat,
                cx + c0 * rBot, y0, cz + s0 * rBot, c0 * nRadial, nUp, s0 * nRadial,
                cx + c1 * rBot, y0, cz + s1 * rBot, c1 * nRadial, nUp, s1 * nRadial,
                cx + c1 * rTop, y1, cz + s1 * rTop, c1 * nRadial, nUp, s1 * nRadial,
                cx + c0 * rTop, y1, cz + s0 * rTop, c0 * nRadial, nUp, s0 * nRadial,
                i.toFloat() / segs * uvRepeats, 0f, (i + 1).toFloat() / segs * uvRepeats, h * 0.55f,
                r, g, b, custom, aoBot, 1.02f
            )
            if (capTop && rTop > 0.005f) {
                addTri(
                    mat, cx, y1, cz,
                    cx + c1 * rTop, y1, cz + s1 * rTop,
                    cx + c0 * rTop, y1, cz + s0 * rTop,
                    0.5f, 0.5f, 0.5f + c1 * 0.5f, 0.5f + s1 * 0.5f, 0.5f + c0 * 0.5f, 0.5f + s0 * 0.5f,
                    r * 1.04f, g * 1.04f, b * 1.04f, custom
                )
            }
        }
    }

    fun addBeam(
        mat: MatId,
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        rad0: Float, rad1: Float = rad0,
        segs: Int = 6,
        r: Float = 1f, g: Float = 1f, b: Float = 1f,
        custom: CustomWorldMat = CustomWorldMat.NONE,
        capEnds: Boolean = false
    ) {
        val dx = x1 - x0; val dy = y1 - y0; val dz = z1 - z0
        val len = sqrt(dx * dx + dy * dy + dz * dz)
        if (len < 1e-4f) return
        val fx = dx / len; val fy = dy / len; val fz = dz / len
        var ux = 0f; var uy = 1f; var uz = 0f
        if (abs(fy) > 0.92f) { ux = 1f; uy = 0f; uz = 0f }
        var rx = fy * uz - fz * uy; var ry = fz * ux - fx * uz; var rz = fx * uy - fy * ux
        val rl = sqrt(rx * rx + ry * ry + rz * rz)
        if (rl < 1e-5f) return
        rx /= rl; ry /= rl; rz /= rl
        val bx = ry * fz - rz * fy; val by = rz * fx - rx * fz; val bz = rx * fy - ry * fx

        for (i in 0 until segs) {
            val a0 = i.toFloat() / segs * TWO_PI
            val a1 = (i + 1).toFloat() / segs * TWO_PI
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            val nx0 = rx * c0 + bx * s0; val ny0 = ry * c0 + by * s0; val nz0 = rz * c0 + bz * s0
            val nx1 = rx * c1 + bx * s1; val ny1 = ry * c1 + by * s1; val nz1 = rz * c1 + bz * s1
            addSmoothQuad(
                mat,
                x0 + nx0 * rad0, y0 + ny0 * rad0, z0 + nz0 * rad0, nx0, ny0, nz0,
                x0 + nx1 * rad0, y0 + ny1 * rad0, z0 + nz1 * rad0, nx1, ny1, nz1,
                x1 + nx1 * rad1, y1 + ny1 * rad1, z1 + nz1 * rad1, nx1, ny1, nz1,
                x1 + nx0 * rad1, y1 + ny0 * rad1, z1 + nz0 * rad1, nx0, ny0, nz0,
                0f, 0f, 1f, len * 0.55f, r, g, b, custom
            )
            if (capEnds) {
                addTri(mat, x1, y1, z1, x1 + nx0 * rad1, y1 + ny0 * rad1, z1 + nz0 * rad1, x1 + nx1 * rad1, y1 + ny1 * rad1, z1 + nz1 * rad1, 0.5f, 0.5f, 1f, 0.5f, 0.5f, 1f, r * 1.04f, g * 1.04f, b * 1.04f, custom)
                addTri(mat, x0, y0, z0, x0 + nx1 * rad0, y0 + ny1 * rad0, z0 + nz1 * rad0, x0 + nx0 * rad0, y0 + ny0 * rad0, z0 + nz0 * rad0, 0.5f, 0.5f, 1f, 0.5f, 0.5f, 1f, r * 0.85f, g * 0.85f, b * 0.85f, custom)
            }
        }
    }

    fun addSphere(
        mat: MatId,
        cx: Float, cy: Float, cz: Float,
        rx: Float, ry: Float, rz: Float,
        stacks: Int = 5, slices: Int = 8,
        r: Float = 1f, g: Float = 1f, b: Float = 1f,
        custom: CustomWorldMat = CustomWorldMat.NONE,
        uvRepeat: Float = 1.6f
    ) {
        for (st in 0 until stacks) {
            val p0 = -PI.toFloat() * 0.5f + PI.toFloat() * st / stacks
            val p1 = -PI.toFloat() * 0.5f + PI.toFloat() * (st + 1) / stacks
            val cp0 = cos(p0); val sp0 = sin(p0)
            val cp1 = cos(p1); val sp1 = sin(p1)
            val sh0 = 0.78f + 0.24f * (sp0 * 0.5f + 0.5f)
            val sh1 = 0.78f + 0.24f * (sp1 * 0.5f + 0.5f)
            for (sl in 0 until slices) {
                val t0 = TWO_PI * sl / slices
                val t1 = TWO_PI * (sl + 1) / slices
                val ct0 = cos(t0); val st0 = sin(t0)
                val ct1 = cos(t1); val st1 = sin(t1)
                addSmoothQuad(
                    mat,
                    cx + rx * cp0 * ct0, cy + ry * sp0, cz + rz * cp0 * st0, cp0 * ct0, sp0, cp0 * st0,
                    cx + rx * cp0 * ct1, cy + ry * sp0, cz + rz * cp0 * st1, cp0 * ct1, sp0, cp0 * st1,
                    cx + rx * cp1 * ct1, cy + ry * sp1, cz + rz * cp1 * st1, cp1 * ct1, sp1, cp1 * st1,
                    cx + rx * cp1 * ct0, cy + ry * sp1, cz + rz * cp1 * st0, cp1 * ct0, sp1, cp1 * st0,
                    sl.toFloat() / slices * uvRepeat, st.toFloat() / stacks * uvRepeat,
                    (sl + 1).toFloat() / slices * uvRepeat, (st + 1).toFloat() / stacks * uvRepeat,
                    r, g, b, custom, sh0, sh1
                )
            }
        }
    }

    fun addTerrainPatch(
        mat: MatId, custom: CustomWorldMat,
        x0: Float, z0: Float, x1: Float, z1: Float,
        nx: Int, nz: Int, yLift: Float,
        uvScale: Float = 0.28f,
        r: Float = 1f, g: Float = 1f, b: Float = 1f
    ) {
        val dx = (x1 - x0) / nx
        val dz = (z1 - z0) / nz
        for (iz in 0 until nz) {
            val za = z0 + iz * dz; val zb = za + dz
            for (ix in 0 until nx) {
                val xa = x0 + ix * dx; val xb = xa + dx
                val y00 = gy(xa, za) + yLift
                val y10 = gy(xb, za) + yLift
                val y11 = gy(xb, zb) + yLift
                val y01 = gy(xa, zb) + yLift
                addQuad(
                    mat,
                    xa, y01, zb, xb, y11, zb, xb, y10, za, xa, y00, za,
                    xa * uvScale, zb * uvScale, xb * uvScale, za * uvScale,
                    r, g, b, custom
                )
            }
        }
    }

    /** True curved Tuscan limestone voussoir arch with raised alternating limestone blocks, keystone & spandrels! */
    fun addTuscanStoneArch(
        cx: Float, springY: Float, cz: Float,
        innerR: Float, outerR: Float, depth: Float,
        segments: Int = 12,
        spandrelTopY: Float = Float.NaN
    ) {
        val halfD = depth * 0.5f
        val dStep = PI.toFloat() / segments
        for (i in 0 until segments) {
            val a0 = i * dStep; val a1 = (i + 1) * dStep
            val isKey = (i == segments / 2 || (segments % 2 == 0 && i == segments / 2 - 1))
            val isRaised = (i % 2 == 0) || isKey
            val rIn = if (isKey) innerR - 0.05f else innerR
            val rOut = if (isKey) outerR + 0.16f else if (isRaised) outerR + 0.05f else outerR
            val zOff = if (isKey) halfD + 0.10f else if (isRaised) halfD + 0.04f else halfD
            val c0 = cos(a0); val s0 = sin(a0); val c1 = cos(a1); val s1 = sin(a1)
            val xIn0 = cx + c0 * rIn; val yIn0 = springY + s0 * rIn
            val xIn1 = cx + c1 * rIn; val yIn1 = springY + s1 * rIn
            val xOut0 = cx + c0 * rOut; val yOut0 = springY + s0 * rOut
            val xOut1 = cx + c1 * rOut; val yOut1 = springY + s1 * rOut
            val cMat = if (isKey) CustomWorldMat.PALACE_LIMESTONE else CustomWorldMat.VINEYARD_TUSCAN_STONE
            val t = if (isKey) 0.98f else if (isRaised) 0.96f else 0.90f
            addQuad(MatId.STONE_LIGHT, xIn0, yIn0, cz - zOff, xOut0, yOut0, cz - zOff, xOut1, yOut1, cz - zOff, xIn1, yIn1, cz - zOff, 0f, 0f, 0.7f, 0.7f, t, t * 0.97f, t * 0.92f, cMat)
            addQuad(MatId.STONE_LIGHT, xOut0, yOut0, cz + zOff, xIn0, yIn0, cz + zOff, xIn1, yIn1, cz + zOff, xOut1, yOut1, cz + zOff, 0f, 0f, 0.7f, 0.7f, t * 0.94f, t * 0.91f, t * 0.86f, cMat)
            addQuad(MatId.STONE_LIGHT, xIn0, yIn0, cz + zOff, xIn0, yIn0, cz - zOff, xIn1, yIn1, cz - zOff, xIn1, yIn1, cz + zOff, 0f, 0f, 0.8f, 0.5f, 0.72f, 0.69f, 0.62f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
            addQuad(MatId.STONE_LIGHT, xOut0, yOut0, cz - zOff, xOut0, yOut0, cz + zOff, xOut1, yOut1, cz + zOff, xOut1, yOut1, cz - zOff, 0f, 0f, 0.8f, 0.5f, t * 1.02f, t * 0.99f, t * 0.94f, cMat)
            if (!spandrelTopY.isNaN()) {
                val sx0 = cx + c0 * outerR; val sy0 = springY + s0 * outerR
                val sx1 = cx + c1 * outerR; val sy1 = springY + s1 * outerR
                if (spandrelTopY > sy0 + 0.02f || spandrelTopY > sy1 + 0.02f) {
                    val top0 = max(spandrelTopY, sy0); val top1 = max(spandrelTopY, sy1)
                    val spZ = halfD - 0.03f
                    addQuad(MatId.STONE_LIGHT, sx0, sy0, cz - spZ, sx0, top0, cz - spZ, sx1, top1, cz - spZ, sx1, sy1, cz - spZ, 0f, 0f, 0.5f, 0.6f, 0.95f, 0.92f, 0.86f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
                    addQuad(MatId.STONE_LIGHT, sx1, sy1, cz + spZ, sx1, top1, cz + spZ, sx0, top0, cz + spZ, sx0, sy0, cz + spZ, 0f, 0f, 0.5f, 0.6f, 0.90f, 0.87f, 0.82f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
                }
            }
        }
    }

    /** Clean wrought-iron Tuscan lantern with warm frosted honey-cream glass panes (zero lava texture!) & iron corner ribs. */
    fun addWroughtIronLantern(lx: Float, yBot: Float, lz: Float, scale: Float = 1.0f) {
        val s = scale
        // Base iron saucer + warm frosted glass core + 4 slender wrought-iron corner ribs + peaked iron cap
        addCylinder(MatId.CANVAS_COLOR, lx, yBot, lz, 0.16f * s, 0.14f * s, 0.05f * s, 6, 0.28f, 0.30f, 0.34f, CustomWorldMat.SMELTER_IRON)
        addCylinder(MatId.CANVAS_COLOR, lx, yBot + 0.05f * s, lz, 0.12f * s, 0.15f * s, 0.28f * s, 6, 1.06f, 0.95f, 0.72f)
        for (k in 0 until 4) {
            val a = k * (TWO_PI / 4f) + 0.4f
            val ca = cos(a); val sa = sin(a)
            addBeam(MatId.CANVAS_COLOR, lx + ca * 0.135f * s, yBot + 0.04f * s, lz + sa * 0.135f * s, lx + ca * 0.165f * s, yBot + 0.34f * s, lz + sa * 0.165f * s, 0.015f * s, 0.015f * s, 4, 0.26f, 0.28f, 0.32f, CustomWorldMat.SMELTER_IRON)
        }
        addCylinder(MatId.CANVAS_COLOR, lx, yBot + 0.33f * s, lz, 0.21f * s, 0.03f * s, 0.17f * s, 6, 0.28f, 0.30f, 0.34f, CustomWorldMat.SMELTER_IRON, capTop = false)
    }

    /** True 12-spoke cambered oak harvest wagon wheel with forged-iron tire band, oak felloe rim & bronze hubcap! */
    fun addSpokedWagonWheel(
        cx: Float, cy: Float, cz: Float,
        radius: Float = 0.60f, rimWidth: Float = 0.11f, spokes: Int = 12
    ) {
        val innerR = radius * 0.82f
        val hw = rimWidth * 0.5f
        val segs = 16
        for (i in 0 until segs) {
            val a0 = i.toFloat() / segs * TWO_PI
            val a1 = (i + 1).toFloat() / segs * TWO_PI
            val c0 = cos(a0); val s0 = sin(a0); val c1 = cos(a1); val s1 = sin(a1)
            val ox0 = cx + c0 * radius; val oy0 = cy + s0 * radius
            val ox1 = cx + c1 * radius; val oy1 = cy + s1 * radius
            val ix0 = cx + c0 * innerR; val iy0 = cy + s0 * innerR
            val ix1 = cx + c1 * innerR; val iy1 = cy + s1 * innerR
            // Outer forged-iron tire band
            addQuad(MatId.CANVAS_COLOR, ox0, oy0, cz - hw, ox1, oy1, cz - hw, ox1, oy1, cz + hw, ox0, oy0, cz + hw, 0f, 0f, 0.5f, 0.4f, 0.32f, 0.34f, 0.38f, CustomWorldMat.SMELTER_IRON)
            // Inner wooden felloe ring
            addQuad(MatId.TIMBER_DARK, ix1, iy1, cz - hw, ix0, iy0, cz - hw, ix0, iy0, cz + hw, ix1, iy1, cz + hw, 0f, 0f, 0.5f, 0.4f, 0.64f, 0.46f, 0.30f)
            // Side oak felloe cheeks
            addQuad(MatId.TIMBER_DARK, ix0, iy0, cz + hw, ox0, oy0, cz + hw, ox1, oy1, cz + hw, ix1, iy1, cz + hw, 0f, 0f, 0.4f, 0.4f, 0.72f, 0.54f, 0.36f)
            addQuad(MatId.TIMBER_DARK, ox0, oy0, cz - hw, ix0, iy0, cz - hw, ix1, iy1, cz - hw, ox1, oy1, cz - hw, 0f, 0f, 0.4f, 0.4f, 0.66f, 0.48f, 0.32f)
        }
        // Central turned oak hub, iron hub band & chased-bronze axle cap
        addBeam(MatId.TIMBER_DARK, cx, cy, cz - hw * 1.9f, cx, cy, cz + hw * 1.9f, radius * 0.21f, radius * 0.19f, 10, 0.64f, 0.46f, 0.28f, capEnds = true)
        addBeam(MatId.CANVAS_COLOR, cx, cy, cz - hw * 2.25f, cx, cy, cz + hw * 2.25f, radius * 0.105f, radius * 0.105f, 8, 1.02f, 0.86f, 0.36f, CustomWorldMat.RALLY_BRONZE_RELIEF, capEnds = true)
        // 12 radial turned oak spokes
        for (k in 0 until spokes) {
            val a = k.toFloat() / spokes * TWO_PI
            val sx = cx + cos(a) * (innerR + 0.02f)
            val sy = cy + sin(a) * (innerR + 0.02f)
            addBeam(MatId.TIMBER_BARN, cx, cy, cz, sx, sy, cz, 0.024f, 0.019f, 5, 0.76f, 0.58f, 0.38f)
        }
    }

    /** Bilged Tuscan oak wine barrel (upright) with 4 forged-iron hoops! */
    fun addOakWineBarrel(
        lx: Float, yBase: Float, lz: Float,
        radius: Float = 0.36f, height: Float = 0.92f
    ) {
        val bellyR = radius * 1.15f
        val endR = radius * 0.89f
        val h1 = height * 0.28f; val h2 = height * 0.44f; val h3 = height * 0.28f
        addCylinder(MatId.TIMBER_DARK, lx, yBase, lz, endR, bellyR, h1, 10, 0.76f, 0.56f, 0.36f, capTop = false, aoBot = 0.78f)
        addCylinder(MatId.TIMBER_DARK, lx, yBase + h1, lz, bellyR, bellyR, h2, 10, 0.82f, 0.62f, 0.40f, capTop = false, aoBot = 0.95f)
        addCylinder(MatId.TIMBER_DARK, lx, yBase + h1 + h2, lz, bellyR, endR, h3, 10, 0.78f, 0.58f, 0.38f, capTop = true, aoBot = 0.98f)
        for (pair in arrayOf(0.10f to endR * 1.04f, 0.34f to bellyR * 1.02f, 0.66f to bellyR * 1.02f, 0.88f to endR * 1.04f)) {
            addCylinder(MatId.CANVAS_COLOR, lx, yBase + height * pair.first, lz, pair.second, pair.second, 0.052f, 10, 0.32f, 0.34f, 0.38f, CustomWorldMat.SMELTER_IRON, capTop = false)
        }
    }

    /** Horizontal cradled oak wine cask resting on timber chocks with iron hoops & brass spigot! */
    fun addHorizontalWineCask(
        cx: Float, cy: Float, cz: Float,
        radius: Float = 0.32f, length: Float = 0.82f
    ) {
        val hl = length * 0.5f
        val bellyR = radius * 1.12f
        val endR = radius * 0.90f
        // Timber chock wedges underneath
        addBox(MatId.TIMBER_DARK, cx - hl * 0.48f, cy - radius - 0.06f, cz, 0.14f, 0.14f, radius * 1.75f, 0.54f, 0.38f, 0.22f)
        addBox(MatId.TIMBER_DARK, cx + hl * 0.48f, cy - radius - 0.06f, cz, 0.14f, 0.14f, radius * 1.75f, 0.54f, 0.38f, 0.22f)
        // 3-section bilged horizontal oak cask along X
        addBeam(MatId.TIMBER_DARK, cx - hl, cy, cz, cx - hl * 0.44f, cy, cz, endR, bellyR, 10, 0.78f, 0.58f, 0.38f, capEnds = true)
        addBeam(MatId.TIMBER_DARK, cx - hl * 0.44f, cy, cz, cx + hl * 0.44f, cy, cz, bellyR, bellyR, 10, 0.84f, 0.64f, 0.42f)
        addBeam(MatId.TIMBER_DARK, cx + hl * 0.44f, cy, cz, cx + hl, cy, cz, bellyR, endR, 10, 0.78f, 0.58f, 0.38f, capEnds = true)
        // 4 forged-iron hoops + brass tap spigot
        for (hp in arrayOf(-0.82f to endR * 1.04f, -0.34f to bellyR * 1.03f, 0.34f to bellyR * 1.03f, 0.82f to endR * 1.04f)) {
            addBeam(MatId.CANVAS_COLOR, cx + hl * hp.first - 0.025f, cy, cz, cx + hl * hp.first + 0.025f, cy, cz, hp.second, hp.second, 10, 0.30f, 0.32f, 0.36f, CustomWorldMat.SMELTER_IRON)
        }
        addBeam(MatId.CANVAS_COLOR, cx - hl, cy - radius * 0.24f, cz, cx - hl - 0.12f, cy - radius * 0.24f, cz, 0.028f, 0.022f, 6, 1.02f, 0.86f, 0.36f, CustomWorldMat.RALLY_BRONZE_RELIEF, capEnds = true)
    }

    /** Sculpted conical 3D hanging grape cluster (6 plump glossy berries + woody stem) in Cabernet, Pinot ruby, or Chardonnay gold! */
    fun addHangingGrapeBunch(
        lx: Float, topY: Float, lz: Float,
        variety: Int = 0,
        scale: Float = 1.0f
    ) {
        val (r, g, b) = when (variety % 3) {
            1 -> Triple(0.62f, 0.12f, 0.32f)
            2 -> Triple(0.84f, 0.86f, 0.32f)
            else -> Triple(0.38f, 0.12f, 0.56f)
        }
        addBeam(MatId.TREE_BARK, lx, topY + 0.14f * scale, lz, lx, topY, lz, 0.016f * scale, 0.012f * scale, 4, 0.44f, 0.50f, 0.24f)
        val radTop = 0.090f * scale
        for (k in 0 until 3) {
            val a = k * (TWO_PI / 3f) + variety * 0.7f
            addSphere(
                MatId.CANVAS_COLOR,
                lx + cos(a) * 0.068f * scale, topY - 0.06f * scale, lz + sin(a) * 0.068f * scale,
                radTop, radTop * 1.08f, radTop, 4, 6,
                r * (0.96f + k * 0.04f), g, b * (1.02f - k * 0.02f)
            )
        }
        val radMid = 0.080f * scale
        for (k in 0 until 2) {
            val a = k * PI.toFloat() + 0.55f + variety * 0.4f
            addSphere(
                MatId.CANVAS_COLOR,
                lx + cos(a) * 0.045f * scale, topY - 0.17f * scale, lz + sin(a) * 0.045f * scale,
                radMid, radMid * 1.06f, radMid, 3, 6,
                r * 0.92f, g * 0.95f, b * 1.05f
            )
        }
        addSphere(
            MatId.CANVAS_COLOR,
            lx, topY - 0.28f * scale, lz,
            0.068f * scale, 0.078f * scale, 0.068f * scale, 3, 6,
            r * 0.88f, g * 0.90f, b * 1.08f
        )
    }

    /** Flared woven wicker grape harvest basket with braided rim, handles, heaped sculpted berries & living leaf sprigs! */
    fun addWickerGrapeBasket(
        lx: Float, yBase: Float, lz: Float,
        scale: Float = 1.0f,
        variety: Int = 0
    ) {
        val s = scale
        addCylinder(MatId.ROOF_THATCH, lx, yBase, lz, 0.30f * s, 0.44f * s, 0.46f * s, 10, 0.84f, 0.68f, 0.40f, capTop = false, aoBot = 0.78f)
        addCylinder(MatId.ROOF_THATCH, lx, yBase + 0.43f * s, lz, 0.45f * s, 0.46f * s, 0.07f * s, 10, 0.90f, 0.74f, 0.46f, capTop = true)
        addCylinder(MatId.TIMBER_DARK, lx, yBase + 0.22f * s, lz, 0.38f * s, 0.39f * s, 0.05f * s, 10, 0.62f, 0.46f, 0.26f, capTop = false)
        for (sx in floatArrayOf(-1f, 1f)) {
            addBeam(MatId.ROOF_THATCH, lx + sx * 0.44f * s, yBase + 0.44f * s, lz - 0.12f * s, lx + sx * 0.50f * s, yBase + 0.56f * s, lz, 0.025f * s, 0.025f * s, 5, 0.82f, 0.64f, 0.36f)
            addBeam(MatId.ROOF_THATCH, lx + sx * 0.44f * s, yBase + 0.44f * s, lz + 0.12f * s, lx + sx * 0.50f * s, yBase + 0.56f * s, lz, 0.025f * s, 0.025f * s, 5, 0.82f, 0.64f, 0.36f)
        }
        val (r, g, b) = when (variety % 3) {
            1 -> Triple(0.58f, 0.13f, 0.34f)
            2 -> Triple(0.78f, 0.82f, 0.30f)
            else -> Triple(0.42f, 0.13f, 0.56f)
        }
        // Clusters of individual plump wine berries mounded in the basket (zero big smooth balls)
        for (k in 0 until 7) {
            val a = k * (TWO_PI / 7f) + variety * 0.5f
            val rad = if (k == 6) 0.04f else 0.20f
            val yOff = if (k == 6) 0.58f else 0.50f + (k % 2) * 0.05f
            addSphere(MatId.CANVAS_COLOR, lx + cos(a) * rad * s, yBase + yOff * s, lz + sin(a) * rad * s, 0.115f * s, 0.105f * s, 0.115f * s, 3, 6, r * (0.92f + (k % 2) * 0.12f), g, b * (1.04f - (k % 2) * 0.08f))
        }
        // Crisp living alpha-cutout green grape leaf sprig tucked at basket rim!
        addLeafBoughCard(
            lx + 0.16f * s, yBase + 0.48f * s, lz + 0.12f * s,
            0.7f, 0.55f, 0.5f,
            0.42f * s, 0.34f * s, 0.25f,
            lx, yBase + 0.52f * s, lz,
            isConifer = false, tileIdx = variety,
            sr = 0.72f, sg = 0.94f, sb = 0.54f, innerAo = 0.78f, tipAo = 1.06f
        )
    }

    /**
     * Exact locked-village gently cupped V-folded 3D botanical leaf bough spray (`MatId.TREE_LEAVES`,
     * `CustomWorldMat.NONE`) with AAA transferred spherical canopy normals, crisp alpha-cutout
     * individual leaf silhouettes, backlit translucency, and live wind animation!
     */
    fun addLeafBoughCard(
        bx: Float, by: Float, bz: Float,
        dirX: Float, dirY: Float, dirZ: Float,
        boughLen: Float, boughWid: Float,
        rollRad: Float,
        crownCx: Float, crownCy: Float, crownCz: Float,
        isConifer: Boolean, tileIdx: Int,
        sr: Float, sg: Float, sb: Float,
        innerAo: Float, tipAo: Float,
        cupDepth: Float = 0.19f
    ) {
        val bk = bucket(MatId.TREE_LEAVES, CustomWorldMat.NONE, 6)
        val lr = lin(sr); val lg = lin(sg); val lb = lin(sb)
        val dLen = sqrt(dirX * dirX + dirY * dirY + dirZ * dirZ).coerceAtLeast(1e-5f)
        val fx = dirX / dLen; val fy = dirY / dLen; val fz = dirZ / dLen

        var rx = -fz; var ry = 0f; var rz = fx
        val rLen = sqrt(rx * rx + rz * rz)
        if (rLen < 1e-4f) { rx = 1f; ry = 0f; rz = 0f } else { rx /= rLen; rz /= rLen }
        val ux0 = fy * rz - fz * ry
        val uy0 = fz * rx - fx * rz
        val uz0 = fx * ry - fy * rx
        val cr = cos(rollRad); val srR = sin(rollRad)
        val sx = rx * cr + ux0 * srR; val sy = ry * cr + uy0 * srR; val sz = rz * cr + uz0 * srR
        val ux = -rx * srR + ux0 * cr; val uy = -ry * srR + uy0 * cr; val uz = -rz * srR + uz0 * cr

        val hw = boughWid * 0.5f
        val cup = boughWid * cupDepth
        val droop = if (isConifer) -boughLen * 0.08f else -boughLen * 0.05f

        val p0x = bx; val p0y = by; val p0z = bz
        val p1x = bx + fx * boughLen; val p1y = by + fy * boughLen + droop; val p1z = bz + fz * boughLen
        val pLx0 = p0x - sx * hw - ux * cup * 0.45f; val pLy0 = p0y - sy * hw - uy * cup * 0.45f; val pLz0 = p0z - sz * hw - uz * cup * 0.45f
        val pRx0 = p0x + sx * hw - ux * cup * 0.45f; val pRy0 = p0y + sy * hw - uy * cup * 0.45f; val pRz0 = p0z + sz * hw - uz * cup * 0.45f
        val pLx1 = p1x - sx * hw - ux * cup;         val pLy1 = p1y - sy * hw - uy * cup;         val pLz1 = p1z - sz * hw - uz * cup
        val pRx1 = p1x + sx * hw - ux * cup;         val pRy1 = p1y + sy * hw - uy * cup;         val pRz1 = p1z + sz * hw - uz * cup

        val col = ((tileIdx % 3) + 3) % 3
        val u0 = col / 3f + 0.008f
        val u1 = (col + 1) / 3f - 0.008f
        val uMid = (u0 + u1) * 0.5f
        val vTip = if (isConifer) 0.508f else 0.008f
        val vBase = if (isConifer) 0.992f else 0.492f

        fun pushV(lx: Float, ly: Float, lz: Float, u: Float, v: Float, ao: Float): Int {
            var nx = lx - crownCx
            var ny = (ly - crownCy) * 1.15f + 0.34f
            var nz = lz - crownCz
            val nl = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)
            nx /= nl; ny /= nl; nz /= nl
            return bk.pushVert(ox + lx, ly, oz + lz, nx, ny, nz, u, v, lr * ao, lg * ao, lb * ao)
        }

        val vL0 = pushV(pLx0, pLy0, pLz0, u0, vBase, innerAo * 0.94f)
        val vC0 = pushV(p0x,  p0y,  p0z,  uMid, vBase, innerAo)
        val vR0 = pushV(pRx0, pRy0, pRz0, u1, vBase, innerAo * 0.94f)
        val vL1 = pushV(pLx1, pLy1, pLz1, u0, vTip, tipAo * 0.96f)
        val vC1 = pushV(p1x,  p1y,  p1z,  uMid, vTip, tipAo)
        val vR1 = pushV(pRx1, pRy1, pRz1, u1, vTip, tipAo * 0.96f)

        bk.pushTri(vL0, vC0, vC1); bk.pushTri(vL0, vC1, vL1)
        bk.pushTri(vC0, vR0, vR1); bk.pushTri(vC0, vR1, vC1)
    }

    /** Root-flared fissured organic bark trunk matching the locked central village trees (`MatId.TREE_BARK`). */
    private fun addBarkTrunk(
        cx: Float, y0: Float, cz: Float,
        rBot: Float, rTop: Float, h: Float,
        flareAmt: Float, seed: Float, segs: Int = 8
    ) {
        val rings = 5
        val invH = 1f / h.coerceAtLeast(0.1f)
        for (rg in 0 until rings) {
            val t0 = rg.toFloat() / rings; val t1 = (rg + 1).toFloat() / rings
            val ly0 = y0 + t0 * h; val ly1 = y0 + t1 * h
            val ao0 = 0.64f + t0 * 0.34f; val ao1 = 0.64f + t1 * 0.34f
            val bx0 = sin(t0 * 2.4f + seed) * rBot * 0.16f
            val bz0 = cos(t0 * 2.1f + seed * 1.3f) * rBot * 0.14f
            val bx1 = sin(t1 * 2.4f + seed) * rBot * 0.16f
            val bz1 = cos(t1 * 2.1f + seed * 1.3f) * rBot * 0.14f
            val flare0 = (1f - t0).let { it * it * it } * flareAmt
            val flare1 = (1f - t1).let { it * it * it } * flareAmt
            val tiltN = (rBot - rTop) * invH * 0.35f
            for (i in 0 until segs) {
                val a0 = i.toFloat() / segs * TWO_PI
                val a1 = (i + 1).toFloat() / segs * TWO_PI
                val c0 = cos(a0); val s0 = sin(a0); val c1 = cos(a1); val s1 = sin(a1)
                val root0 = 0.55f + 0.45f * cos(a0 * 4f + seed)
                val root1 = 0.55f + 0.45f * cos(a1 * 4f + seed)
                val rad00 = (rBot + (rTop - rBot) * t0) * (1f + flare0 * root0)
                val rad01 = (rBot + (rTop - rBot) * t0) * (1f + flare0 * root1)
                val rad10 = (rBot + (rTop - rBot) * t1) * (1f + flare1 * root0)
                val rad11 = (rBot + (rTop - rBot) * t1) * (1f + flare1 * root1)
                addSmoothQuad(
                    MatId.TREE_BARK,
                    cx + bx0 + c0 * rad00, ly0, cz + bz0 + s0 * rad00, c0, tiltN, s0,
                    cx + bx0 + c1 * rad01, ly0, cz + bz0 + s1 * rad01, c1, tiltN, s1,
                    cx + bx1 + c1 * rad11, ly1, cz + bz1 + s1 * rad11, c1, tiltN, s1,
                    cx + bx1 + c0 * rad10, ly1, cz + bz1 + s0 * rad10, c0, tiltN, s0,
                    i.toFloat() / segs * 2f, t0 * h * 0.65f, (i + 1).toFloat() / segs * 2f, t1 * h * 0.65f,
                    0.96f, 0.92f, 0.86f, CustomWorldMat.NONE, ao0, ao1
                )
            }
        }
    }

    /**
     * Living-Leaf Italian Tuscan Cypress Tree (matching the locked village's photorealistic conifer shader!):
     * Root-flared fissured bark trunk + slender shaded evergreen heart + 7 ascending whorls of
     * alpha-cutout V-cupped 3D conifer needle fronds swaying gently in the wind (zero clay balls!).
     */
    fun addItalianCypressTree(lx: Float, lz: Float, scale: Float = 1.0f, seed: Int = 1) {
        val y0 = gy(lx, lz) - 0.08f
        val s = scale
        val fSeed = seed * 1.57f
        addShadowQuad(lx, lz, 1.45f * s, 1.45f * s)

        // 1. Root-flared fissured bark trunk ascending into the cypress column
        addBarkTrunk(lx, y0, lz, rBot = 0.25f * s, rTop = 0.07f * s, h = 4.95f * s, flareAmt = 0.30f, seed = fSeed, segs = 8)

        // 2. Slender shaded inner evergreen heart (MatId.FOLIAGE) tucked deep inside for solid shadow mass
        addSphere(MatId.FOLIAGE, lx, y0 + 2.10f * s, lz, 0.42f * s, 0.85f * s, 0.42f * s, 4, 7, 0.40f, 0.58f, 0.38f)
        addSphere(MatId.FOLIAGE, lx, y0 + 3.45f * s, lz, 0.34f * s, 0.82f * s, 0.34f * s, 4, 7, 0.44f, 0.62f, 0.40f)
        addSphere(MatId.FOLIAGE, lx, y0 + 4.55f * s, lz, 0.22f * s, 0.64f * s, 0.22f * s, 3, 6, 0.48f, 0.66f, 0.44f)

        // 3. 7 Ascending Whorls of Upward-Swept 3D Alpha-Cutout Conifer Needle Fronds (MatId.TREE_LEAVES row 1!)
        val crownCy = y0 + 3.40f * s
        val whorls = arrayOf(
            // yOff, count, len, wid, pitchUp, innerAo, tipAo
            floatArrayOf(1.25f, 6f, 1.05f, 0.82f, 0.48f, 0.56f, 0.94f),
            floatArrayOf(1.95f, 6f, 1.08f, 0.84f, 0.54f, 0.60f, 0.98f),
            floatArrayOf(2.68f, 6f, 1.02f, 0.80f, 0.58f, 0.64f, 1.02f),
            floatArrayOf(3.40f, 5f, 0.92f, 0.72f, 0.64f, 0.68f, 1.06f),
            floatArrayOf(4.08f, 5f, 0.80f, 0.64f, 0.70f, 0.74f, 1.10f),
            floatArrayOf(4.72f, 4f, 0.68f, 0.54f, 0.78f, 0.80f, 1.14f),
            floatArrayOf(5.26f, 3f, 0.54f, 0.42f, 0.88f, 0.84f, 1.18f)
        )
        for (wi in whorls.indices) {
            val w = whorls[wi]
            val cnt = w[1].toInt()
            val twist = wi * 0.62f + fSeed * 0.4f
            for (bi in 0 until cnt) {
                val ang = twist + (bi.toFloat() / cnt) * TWO_PI + sin(fSeed + wi * 2.9f + bi * 1.7f) * 0.16f
                val by = y0 + (w[0] + sin(fSeed + bi * 2.1f + wi) * 0.08f) * s
                val rIn = 0.08f * s
                addLeafBoughCard(
                    bx = lx + cos(ang) * rIn, by = by, bz = lz + sin(ang) * rIn,
                    dirX = cos(ang) * 0.58f, dirY = w[4], dirZ = sin(ang) * 0.58f,
                    boughLen = w[2] * s, boughWid = w[3] * s,
                    rollRad = sin(fSeed + wi * 1.9f + bi * 3.1f) * 0.28f,
                    crownCx = lx, crownCy = crownCy, crownCz = lz,
                    isConifer = true, tileIdx = seed + wi + bi,
                    sr = 0.46f, sg = 0.74f, sb = 0.44f,
                    innerAo = w[5], tipAo = w[6], cupDepth = 0.16f
                )
            }
        }
        // Crossed apical flame-tip cypress leader fronds
        for (ai in 0 until 2) {
            val ang = fSeed + ai * (PI.toFloat() * 0.5f)
            addLeafBoughCard(
                lx, y0 + 5.38f * s, lz,
                cos(ang) * 0.10f, 0.99f, sin(ang) * 0.10f,
                0.76f * s, 0.44f * s, ang,
                lx, crownCy, lz,
                isConifer = true, tileIdx = seed + ai,
                sr = 0.50f, sg = 0.78f, sb = 0.46f,
                innerAo = 0.84f, tipAo = 1.18f, cupDepth = 0.12f
            )
        }
    }

    /**
     * Living-Leaf Mediterranean Olive / Tuscan Estate Tree (exact locked-village photorealistic tree architecture!):
     * Root-flared gnarled bark trunk + 4 spreading visible bark limbs + compact shaded inner core +
     * 26+ radiating 3D alpha-cutout silvery-olive broadleaf bough sprays swaying live in the breeze!
     */
    fun addMediterraneanOliveTree(lx: Float, lz: Float, scale: Float = 1.0f, seed: Int = 7) {
        val y0 = gy(lx, lz) - 0.08f
        val s = scale
        val fSeed = seed * 1.83f
        addShadowQuad(lx, lz, 2.25f * s, 2.15f * s)

        // 1. Root-flared gnarled bark trunk (MatId.TREE_BARK)
        addBarkTrunk(lx, y0, lz, rBot = 0.34f * s, rTop = 0.17f * s, h = 2.15f * s, flareAmt = 0.38f, seed = fSeed, segs = 9)

        // 2. 4 Visible gnarled primary limbs forking up into the silvery-olive crown
        for (li in 0 until 4) {
            val ang = (li.toFloat() / 4f) * TWO_PI + sin(fSeed + li * 2.1f) * 0.38f
            val yStart = y0 + (1.36f + (li % 2) * 0.22f) * s
            val reach = (0.94f + (li % 2) * 0.18f) * s
            val yEnd = y0 + (2.22f + (li % 2) * 0.24f) * s
            addBeam(MatId.TREE_BARK, lx, yStart, lz, lx + cos(ang) * reach, yEnd, lz + sin(ang) * reach, 0.14f * s, 0.062f * s, 6, 0.88f, 0.82f, 0.72f)
        }

        // 3. Compact shaded inner foliage core (MatId.FOLIAGE) - tucked cleanly inside the radiating living leaves
        addSphere(MatId.FOLIAGE, lx, y0 + 2.66f * s, lz, 0.92f * s, 0.68f * s, 0.92f * s, 4, 8, 0.56f, 0.70f, 0.48f)
        addSphere(MatId.FOLIAGE, lx - 0.58f * s, y0 + 2.34f * s, lz + 0.32f * s, 0.64f * s, 0.52f * s, 0.64f * s, 3, 7, 0.52f, 0.66f, 0.46f)
        addSphere(MatId.FOLIAGE, lx + 0.58f * s, y0 + 2.38f * s, lz - 0.30f * s, 0.66f * s, 0.54f * s, 0.66f * s, 3, 7, 0.58f, 0.72f, 0.50f)

        // 4. 26 Layered 3D Alpha-Cutout Living Broadleaf Bough Sprays (MatId.TREE_LEAVES row 0!)
        val crownCy = y0 + 2.62f * s
        val sr = 0.70f; val sg = 0.86f; val sb = 0.58f
        // Tier 1: Lower overhanging leafy boughs (9 sprays)
        for (i in 0 until 9) {
            val ang = (i.toFloat() / 9f) * TWO_PI + sin(fSeed + i * 1.9f) * 0.24f
            val rIn = 0.38f * s
            addLeafBoughCard(
                lx + cos(ang) * rIn, y0 + (1.96f + sin(fSeed + i * 2.7f) * 0.16f) * s, lz + sin(ang) * rIn,
                cos(ang), 0.14f + sin(fSeed + i * 3.1f) * 0.14f, sin(ang),
                (1.34f + (i % 3) * 0.14f) * s, (1.14f + (i % 2) * 0.16f) * s, sin(fSeed + i * 4.3f) * 0.50f,
                lx, crownCy, lz,
                isConifer = false, tileIdx = seed + i,
                sr = sr, sg = sg, sb = sb, innerAo = 0.58f, tipAo = 0.98f
            )
        }
        // Tier 2: Dense mid-crown organic leafy sprays (10 sprays)
        for (i in 0 until 10) {
            val ang = ((i + 0.5f) / 10f) * TWO_PI + cos(fSeed + i * 2.3f) * 0.24f
            val rIn = 0.34f * s
            addLeafBoughCard(
                lx + cos(ang) * rIn, y0 + (2.56f + cos(fSeed + i * 2.1f) * 0.20f) * s, lz + sin(ang) * rIn,
                cos(ang), 0.38f + sin(fSeed + i * 1.7f) * 0.16f, sin(ang),
                (1.30f + ((i + 1) % 3) * 0.12f) * s, (1.12f + (i % 2) * 0.14f) * s, cos(fSeed + i * 3.5f) * 0.56f,
                lx, crownCy, lz,
                isConifer = false, tileIdx = seed + i + 1,
                sr = sr * 1.03f, sg = sg * 1.03f, sb = sb * 1.02f, innerAo = 0.68f, tipAo = 1.08f
            )
        }
        // Tier 3: Sunlit upper crown apical leafy tufts (7 sprays)
        for (i in 0 until 7) {
            val ang = (i.toFloat() / 7f) * TWO_PI + sin(fSeed * 1.3f + i * 2.6f) * 0.32f
            val rIn = 0.20f * s
            addLeafBoughCard(
                lx + cos(ang) * rIn, y0 + (3.10f + (i % 2) * 0.16f) * s, lz + sin(ang) * rIn,
                cos(ang) * 0.72f, 0.76f + (i % 3) * 0.14f, sin(ang) * 0.72f,
                (1.08f + (i % 2) * 0.12f) * s, (0.98f + (i % 2) * 0.12f) * s, sin(fSeed + i * 2.9f) * 0.62f,
                lx, crownCy, lz,
                isConifer = false, tileIdx = seed + i + 2,
                sr = sr * 1.06f, sg = sg * 1.06f, sb = sb * 1.04f, innerAo = 0.78f, tipAo = 1.15f
            )
        }
    }

    /** Classic European vineyard sentinel rose bush with radiating living alpha-cutout leaves & crimson/blush rose blossoms! */
    fun addSentinelRoseBush(lx: Float, lz: Float, pinkTone: Boolean = false, seed: Int = 3) {
        val y0 = gy(lx, lz)
        addCylinder(MatId.TREE_BARK, lx, y0 - 0.02f, lz, 0.05f, 0.03f, 0.34f, 5, 0.46f, 0.34f, 0.22f)
        // Compact dark inner shrub core + 6 radiating living alpha-cutout leaf sprigs!
        addSphere(MatId.FOLIAGE, lx, y0 + 0.36f, lz, 0.22f, 0.20f, 0.22f, 3, 6, 0.44f, 0.64f, 0.36f)
        for (k in 0 until 6) {
            val a = k * (TWO_PI / 6f) + seed * 0.4f
            addLeafBoughCard(
                lx, y0 + 0.28f + (k % 2) * 0.08f, lz,
                cos(a), 0.45f + (k % 2) * 0.22f, sin(a),
                0.48f, 0.42f, sin(a * 2f) * 0.35f,
                lx, y0 + 0.40f, lz,
                isConifer = false, tileIdx = seed + k,
                sr = 0.56f, sg = 0.84f, sb = 0.44f, innerAo = 0.68f, tipAo = 1.05f
            )
        }
        val (rr, rg, rb) = if (pinkTone) Triple(0.98f, 0.44f, 0.60f) else Triple(0.88f, 0.15f, 0.24f)
        for (k in 0 until 5) {
            val a = k * (TWO_PI / 5f) + 0.3f
            val hOff = 0.48f + (k % 2) * 0.16f
            val rad = if (k == 4) 0.04f else 0.28f
            addSphere(MatId.CANVAS_COLOR, lx + cos(a) * rad, y0 + hOff, lz + sin(a) * rad, 0.068f, 0.064f, 0.068f, 3, 6, rr, rg, rb)
        }
    }
}
