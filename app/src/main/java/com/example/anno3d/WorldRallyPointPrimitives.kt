package com.example.anno3d

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * High-precision smooth-shaded 3D geometry & PBR primitive builder for the
 * Anno 1800 / Renaissance Grand Troop Rally Point ("아노 병력 집결지").
 *
 * Uses smooth radial/spherical normals, vertical ambient-occlusion grounding,
 * genuine curved stone voussoir arches, catenary-draped military canvas roofs,
 * forged-iron fire cauldrons, bilged oak barrels, framed ration crates, and
 * 12-spoke cambered supply wagon wheels mapped onto existing 512px PBR textures.
 */
internal class RallyMeshBuilder(
    private val ox: Float,
    private val oz: Float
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
    private var shadowArr = FloatArray(1024 * 3)
    private var shadowSize = 0
    private var waterArr = FloatArray(128 * 5)
    private var waterSize = 0

    fun gy(lx: Float, lz: Float): Float = WorldRallyPointBuilder.renderedTerrainY(ox + lx, oz + lz)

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
            radius = sqrt(dx * dx + dy * dy + dz * dz) + 2f,
            customMat = b.custom
        )
    }

    fun build(): WorldRallyPointData {
        for (b in buckets) {
            if (b.idxCount > 0) finishedChunks.add(toChunk(b))
        }
        return WorldRallyPointData(
            matChunks = finishedChunks,
            shadowVerts = shadowArr.copyOf(shadowSize),
            waterVerts = waterArr.copyOf(waterSize)
        )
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

    fun addDoubleSidedQuad(
        mat: MatId,
        ax: Float, ay: Float, az: Float,
        bx: Float, by: Float, bz: Float,
        cx: Float, cy: Float, cz: Float,
        dx: Float, dy: Float, dz: Float,
        r: Float, g: Float, b: Float,
        custom: CustomWorldMat = CustomWorldMat.NONE,
        uScale: Float = 1.4f,
        vScale: Float = 1.4f,
        aoBot: Float = 1.0f,
        aoTop: Float = 1.0f
    ) {
        addQuad(mat, ax, ay, az, bx, by, bz, cx, cy, cz, dx, dy, dz, 0f, 0f, uScale, vScale, r, g, b, custom, aoBot, aoTop)
        addQuad(mat, bx, by, bz, ax, ay, az, dx, dy, dz, cx, cy, cz, 0f, 0f, uScale, vScale, r * 0.88f, g * 0.88f, b * 0.88f, custom, aoBot, aoTop)
    }

    fun addBox(
        mat: MatId,
        cx: Float, y0: Float, cz: Float,
        w: Float, h: Float, d: Float,
        r: Float = 1f, g: Float = 1f, b: Float = 1f,
        uvScale: Float = 0.45f,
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

    /** Tapered/battered architectural frustum box (for masonry plinths, corbels, spire roofs & chamfered caps). */
    fun addTaperedBox(
        mat: MatId,
        cx: Float, y0: Float, cz: Float,
        wBot: Float, dBot: Float,
        wTop: Float, dTop: Float,
        h: Float,
        r: Float = 1f, g: Float = 1f, b: Float = 1f,
        uvScale: Float = 0.45f,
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

    /** Smooth-shaded cylinder/frustum with accurate radial slope normals so columns, masts & brass gleam cleanly. */
    fun addCylinder(
        mat: MatId,
        cx: Float, y0: Float, cz: Float,
        rBot: Float, rTop: Float, h: Float,
        segs: Int = 12,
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
                    mat,
                    cx, y1, cz,
                    cx + c1 * rTop, y1, cz + s1 * rTop,
                    cx + c0 * rTop, y1, cz + s0 * rTop,
                    0.5f, 0.5f, 0.5f + c1 * 0.5f, 0.5f + s1 * 0.5f, 0.5f + c0 * 0.5f, 0.5f + s0 * 0.5f,
                    r * 1.04f, g * 1.04f, b * 1.04f, custom
                )
            }
        }
    }

    /** Smooth-shaded cylindrical beam/pole between any two 3D points. */
    fun addBeam(
        mat: MatId,
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        rad0: Float, rad1: Float = rad0,
        segs: Int = 7,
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
                0f, 0f, 1f, len * 0.55f,
                r, g, b, custom
            )
            if (capEnds) {
                addTri(mat, x1, y1, z1, x1 + nx0 * rad1, y1 + ny0 * rad1, z1 + nz0 * rad1, x1 + nx1 * rad1, y1 + ny1 * rad1, z1 + nz1 * rad1, 0.5f, 0.5f, 1f, 0.5f, 0.5f, 1f, r * 1.04f, g * 1.04f, b * 1.04f, custom)
                addTri(mat, x0, y0, z0, x0 + nx1 * rad0, y0 + ny1 * rad0, z0 + nz1 * rad0, x0 + nx0 * rad0, y0 + ny0 * rad0, z0 + nz0 * rad0, 0.5f, 0.5f, 1f, 0.5f, 0.5f, 1f, r * 0.85f, g * 0.85f, b * 0.85f, custom)
            }
        }
    }

    /** Smooth-shaded ellipsoid/sphere with exact analytic normals. */
    fun addSphere(
        mat: MatId,
        cx: Float, cy: Float, cz: Float,
        rx: Float, ry: Float, rz: Float,
        stacks: Int = 6, slices: Int = 10,
        r: Float = 1f, g: Float = 1f, b: Float = 1f,
        custom: CustomWorldMat = CustomWorldMat.NONE
    ) {
        for (st in 0 until stacks) {
            val p0 = -PI.toFloat() * 0.5f + PI.toFloat() * st / stacks
            val p1 = -PI.toFloat() * 0.5f + PI.toFloat() * (st + 1) / stacks
            val cp0 = cos(p0); val sp0 = sin(p0)
            val cp1 = cos(p1); val sp1 = sin(p1)
            val sh0 = 0.80f + 0.22f * (sp0 * 0.5f + 0.5f)
            val sh1 = 0.80f + 0.22f * (sp1 * 0.5f + 0.5f)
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
                    sl.toFloat() / slices, st.toFloat() / stacks,
                    (sl + 1).toFloat() / slices, (st + 1).toFloat() / stacks,
                    r, g, b, custom, sh0, sh1
                )
            }
        }
    }

    fun addTerrainPatch(
        mat: MatId, custom: CustomWorldMat,
        x0: Float, z0: Float, x1: Float, z1: Float,
        nx: Int, nz: Int, yLift: Float,
        uvScale: Float = 0.22f,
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
                    xa, y01, zb,
                    xb, y11, zb,
                    xb, y10, za,
                    xa, y00, za,
                    xa * uvScale, zb * uvScale, xb * uvScale, za * uvScale,
                    r, g, b, custom
                )
            }
        }
    }

    /** True Renaissance semicircular stone voussoir arch with alternating raised limestone blocks, keystone & exact spandrels! */
    fun addStoneVoussoirArch(
        cx: Float, springY: Float, cz: Float,
        innerR: Float, outerR: Float, depth: Float,
        segments: Int = 14,
        spandrelTopY: Float = Float.NaN
    ) {
        val halfD = depth * 0.5f
        val dStep = PI.toFloat() / segments
        for (i in 0 until segments) {
            val a0 = i * dStep
            val a1 = (i + 1) * dStep
            val isKeystone = (i == segments / 2 || (segments % 2 == 0 && i == segments / 2 - 1))
            val isRaised = (i % 2 == 0) || isKeystone
            val rIn = if (isKeystone) innerR - 0.06f else innerR
            val rOut = if (isKeystone) outerR + 0.22f else if (isRaised) outerR + 0.07f else outerR
            val zOff = if (isKeystone) halfD + 0.14f else if (isRaised) halfD + 0.05f else halfD
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)

            val xIn0 = cx + c0 * rIn; val yIn0 = springY + s0 * rIn
            val xIn1 = cx + c1 * rIn; val yIn1 = springY + s1 * rIn
            val xOut0 = cx + c0 * rOut; val yOut0 = springY + s0 * rOut
            val xOut1 = cx + c1 * rOut; val yOut1 = springY + s1 * rOut

            val mat = if (isKeystone || isRaised) CustomWorldMat.PALACE_LIMESTONE else CustomWorldMat.FORTRESS_ASHLAR
            val tint = if (isKeystone) 0.98f else if (isRaised) 0.94f else 0.87f
            // Front (-Z) & Back (+Z) arch faces
            addQuad(MatId.STONE_LIGHT, xIn0, yIn0, cz - zOff, xOut0, yOut0, cz - zOff, xOut1, yOut1, cz - zOff, xIn1, yIn1, cz - zOff, 0f, 0f, 0.7f, 0.7f, tint, tint * 0.98f, tint * 0.93f, mat)
            addQuad(MatId.STONE_LIGHT, xOut0, yOut0, cz + zOff, xIn0, yIn0, cz + zOff, xIn1, yIn1, cz + zOff, xOut1, yOut1, cz + zOff, 0f, 0f, 0.7f, 0.7f, tint * 0.92f, tint * 0.90f, tint * 0.86f, mat)
            // Embossed chased-bronze relief medallion inset on front & back keystone faces
            if (isKeystone && i == segments / 2) {
                val kx = cx + cos((a0 + a1) * 0.5f) * ((rIn + rOut) * 0.5f)
                val ky = springY + sin((a0 + a1) * 0.5f) * ((rIn + rOut) * 0.5f)
                addSphere(MatId.CANVAS_COLOR, kx, ky, cz - zOff - 0.04f, 0.16f, 0.22f, 0.06f, 4, 7, 1.02f, 0.88f, 0.36f, CustomWorldMat.RALLY_BRONZE_RELIEF)
                addSphere(MatId.CANVAS_COLOR, kx, ky, cz + zOff + 0.04f, 0.16f, 0.22f, 0.06f, 4, 7, 1.00f, 0.86f, 0.34f, CustomWorldMat.RALLY_BRONZE_RELIEF)
            }
            // Inner coffered barrel-vault soffit (dark recessed underside!)
            addQuad(MatId.STONE_LIGHT, xIn0, yIn0, cz + zOff, xIn0, yIn0, cz - zOff, xIn1, yIn1, cz - zOff, xIn1, yIn1, cz + zOff, 0f, 0f, 0.9f, 0.5f, 0.66f, 0.65f, 0.62f, CustomWorldMat.FORTRESS_ASHLAR)
            // Outer extrados crown
            addQuad(MatId.STONE_LIGHT, xOut0, yOut0, cz - zOff, xOut0, yOut0, cz + zOff, xOut1, yOut1, cz + zOff, xOut1, yOut1, cz - zOff, 0f, 0f, 0.9f, 0.5f, tint * 1.02f, tint, tint * 0.95f, mat)
            // Raised voussoir cheek returns for crisp 3D shadow relief
            if (isKeystone || isRaised) {
                addQuad(MatId.STONE_LIGHT, xIn0, yIn0, cz - halfD, xIn0, yIn0, cz - zOff, xOut0, yOut0, cz - zOff, xOut0, yOut0, cz - halfD, 0f, 0f, 0.2f, 0.7f, tint * 0.84f, tint * 0.82f, tint * 0.78f, mat)
                addQuad(MatId.STONE_LIGHT, xOut1, yOut1, cz - halfD, xOut1, yOut1, cz - zOff, xIn1, yIn1, cz - zOff, xIn1, yIn1, cz - halfD, 0f, 0f, 0.2f, 0.7f, tint * 0.84f, tint * 0.82f, tint * 0.78f, mat)
            }
            // Exact curved ashlar spandrel fill rising cleanly from outer arch curve up to spandrelTopY!
            if (!spandrelTopY.isNaN()) {
                val sx0 = cx + c0 * outerR; val sy0 = springY + s0 * outerR
                val sx1 = cx + c1 * outerR; val sy1 = springY + s1 * outerR
                if (spandrelTopY > sy0 + 0.02f || spandrelTopY > sy1 + 0.02f) {
                    val topY0 = max(spandrelTopY, sy0)
                    val topY1 = max(spandrelTopY, sy1)
                    val spZ = halfD - 0.04f
                    addQuad(MatId.STONE_LIGHT, sx0, sy0, cz - spZ, sx0, topY0, cz - spZ, sx1, topY1, cz - spZ, sx1, sy1, cz - spZ, 0f, 0f, 0.5f, 0.7f, 0.90f, 0.88f, 0.83f, CustomWorldMat.FORTRESS_ASHLAR)
                    addQuad(MatId.STONE_LIGHT, sx1, sy1, cz + spZ, sx1, topY1, cz + spZ, sx0, topY0, cz + spZ, sx0, sy0, cz + spZ, 0f, 0f, 0.5f, 0.7f, 0.85f, 0.83f, 0.79f, CustomWorldMat.FORTRESS_ASHLAR)
                }
            }
        }
    }

    /** Hand-forged wrought-iron tripod fire cauldron overflowing with glowing embers & sculpted flame tongues! */
    fun addForgedBrazier(lx: Float, yBase: Float, lz: Float, scale: Float = 1.0f) {
        val s = scale
        // Cast-iron octagonal foot plate & 3 splayed forged tripod legs
        addCylinder(MatId.CANVAS_COLOR, lx, yBase, lz, 0.34f * s, 0.28f * s, 0.08f * s, 8, 0.32f, 0.34f, 0.38f, CustomWorldMat.SMELTER_IRON)
        for (k in 0 until 3) {
            val a = k * (TWO_PI / 3f) + 0.35f
            val ca = cos(a); val sa = sin(a)
            addBeam(
                MatId.CANVAS_COLOR,
                lx + ca * 0.26f * s, yBase + 0.04f * s, lz + sa * 0.26f * s,
                lx + ca * 0.44f * s, yBase + 0.56f * s, lz + sa * 0.44f * s,
                0.045f * s, 0.036f * s, 6, 0.34f, 0.36f, 0.40f, CustomWorldMat.SMELTER_IRON, capEnds = true
            )
        }
        // Forged iron bowl base + lower & upper riveted basket rings + 8 curved iron fire-cage ribs
        addCylinder(MatId.CANVAS_COLOR, lx, yBase + 0.24f * s, lz, 0.22f * s, 0.42f * s, 0.24f * s, 10, 0.28f, 0.30f, 0.34f, CustomWorldMat.SMELTER_IRON)
        addCylinder(MatId.CANVAS_COLOR, lx, yBase + 0.46f * s, lz, 0.45f * s, 0.46f * s, 0.07f * s, 12, 0.38f, 0.40f, 0.44f, CustomWorldMat.SMELTER_IRON, capTop = false)
        addCylinder(MatId.CANVAS_COLOR, lx, yBase + 0.68f * s, lz, 0.50f * s, 0.51f * s, 0.07f * s, 12, 0.40f, 0.42f, 0.46f, CustomWorldMat.SMELTER_IRON, capTop = false)
        for (k in 0 until 8) {
            val a = k * (TWO_PI / 8f)
            val ca = cos(a); val sa = sin(a)
            addBeam(
                MatId.CANVAS_COLOR,
                lx + ca * 0.36f * s, yBase + 0.36f * s, lz + sa * 0.36f * s,
                lx + ca * 0.50f * s, yBase + 0.78f * s, lz + sa * 0.50f * s,
                0.024f * s, 0.020f * s, 5, 0.36f, 0.38f, 0.42f, CustomWorldMat.SMELTER_IRON
            )
        }
        // Glowing bed of hot charred coals (SMELTER_MOLTEN luminous PBR) + sculpted multi-tongue flame cluster
        addSphere(MatId.CANVAS_COLOR, lx, yBase + 0.56f * s, lz, 0.38f * s, 0.16f * s, 0.38f * s, 5, 10, 1.15f, 0.46f, 0.12f, CustomWorldMat.SMELTER_MOLTEN)
        addCylinder(MatId.CANVAS_COLOR, lx, yBase + 0.58f * s, lz, 0.24f * s, 0.02f * s, 0.62f * s, 8, 1.25f, 0.88f, 0.28f, CustomWorldMat.SMELTER_MOLTEN, capTop = false)
        for (f in 0 until 3) {
            val fa = f * (TWO_PI / 3f) + 0.5f
            val fx = lx + cos(fa) * 0.16f * s
            val fz = lz + sin(fa) * 0.16f * s
            addBeam(
                MatId.CANVAS_COLOR,
                fx, yBase + 0.56f * s, fz,
                lx + cos(fa + 0.3f) * 0.06f * s, yBase + (0.96f + f * 0.08f) * s, lz + sin(fa + 0.3f) * 0.06f * s,
                0.13f * s, 0.015f * s, 6, 1.22f, 0.68f, 0.18f, CustomWorldMat.SMELTER_MOLTEN
            )
        }
    }

    /** Carved-plinth gilded flagpole with banded oak mast, rope halyard, eagle-orb finial & rippling 7-segment banner. */
    fun addHeraldicFlagpole(
        lx: Float, lz: Float, height: Float,
        bannerLen: Float, bannerH: Float,
        r: Float, g: Float, b: Float,
        stripeR: Float = 0.96f, stripeG: Float = 0.82f, stripeB: Float = 0.28f,
        dirX: Float = 1f, dirZ: Float = 0.28f,
        hasPlinth: Boolean = false
    ) {
        val y0 = gy(lx, lz) - 0.08f
        val baseH = if (hasPlinth) {
            addCylinder(MatId.STONE_LIGHT, lx, y0, lz, 1.42f, 1.32f, 0.42f, 8, 0.86f, 0.84f, 0.80f, CustomWorldMat.FORTRESS_PLINTH)
            addCylinder(MatId.STONE_LIGHT, lx, y0 + 0.42f, lz, 1.12f, 0.96f, 0.64f, 8, 0.93f, 0.91f, 0.86f, CustomWorldMat.FORTRESS_ASHLAR)
            addCylinder(MatId.STONE_LIGHT, lx, y0 + 1.06f, lz, 1.04f, 0.82f, 0.20f, 8, 0.96f, 0.94f, 0.89f, CustomWorldMat.PALACE_LIMESTONE)
            addCylinder(MatId.CANVAS_COLOR, lx, y0 + 1.26f, lz, 0.42f, 0.26f, 0.34f, 10, 1.02f, 0.88f, 0.36f, CustomWorldMat.RALLY_BRONZE_RELIEF)
            1.55f
        } else {
            addCylinder(MatId.STONE_LIGHT, lx, y0, lz, 0.44f, 0.36f, 0.28f, 8, 0.86f, 0.84f, 0.80f, CustomWorldMat.FORTRESS_PLINTH)
            addCylinder(MatId.STONE_LIGHT, lx, y0 + 0.28f, lz, 0.32f, 0.24f, 0.22f, 8, 0.94f, 0.92f, 0.87f, CustomWorldMat.PALACE_LIMESTONE)
            addCylinder(MatId.CANVAS_COLOR, lx, y0 + 0.50f, lz, 0.16f, 0.13f, 0.12f, 8, 1.00f, 0.86f, 0.34f, CustomWorldMat.RALLY_BRONZE_RELIEF)
            0.58f
        }
        val poleTop = y0 + baseH + height
        addCylinder(MatId.TIMBER_DARK, lx, y0 + baseH, lz, 0.105f, 0.052f, height, 10, 0.86f, 0.78f, 0.66f)
        // Chased bronze mounting rings along mast
        for (f in floatArrayOf(0.32f, 0.68f, 0.96f)) {
            val ry = y0 + baseH + height * f
            val rr = 0.108f - 0.048f * f
            addCylinder(MatId.CANVAS_COLOR, lx, ry, lz, rr, rr, 0.08f, 10, 1.02f, 0.88f, 0.36f, CustomWorldMat.RALLY_BRONZE_RELIEF)
        }
        // Gilded bronze orb, crescent collar & spearhead finial
        addSphere(MatId.CANVAS_COLOR, lx, poleTop + 0.16f, lz, 0.17f, 0.17f, 0.17f, 5, 10, 1.04f, 0.90f, 0.38f, CustomWorldMat.RALLY_BRONZE_RELIEF)
        addCylinder(MatId.CANVAS_COLOR, lx, poleTop + 0.28f, lz, 0.075f, 0.008f, 0.48f, 8, 1.04f, 0.90f, 0.38f, CustomWorldMat.RALLY_BRONZE_RELIEF)

        // 7-segment gracefully undulating woven silk-velvet damask standard (RALLY_VELVET_DAMASK PBR) with chased bronze trim
        val normLen = sqrt(dirX * dirX + dirZ * dirZ).coerceAtLeast(1e-4f)
        val ux = dirX / normLen; val uz = dirZ / normLen
        val px = -uz; val pz = ux
        val segs = 7
        val yTop = poleTop - 0.18f
        for (s in 0 until segs) {
            val t0 = s.toFloat() / segs; val t1 = (s + 1).toFloat() / segs
            val w0 = sin(t0 * PI.toFloat() * 2.15f) * 0.28f * t0
            val w1 = sin(t1 * PI.toFloat() * 2.15f) * 0.28f * t1
            val d0 = t0 * bannerLen; val d1 = t1 * bannerLen
            val drop0 = t0 * t0 * 0.42f; val drop1 = t1 * t1 * 0.42f
            val h0 = bannerH * (1f - 0.20f * t0); val h1 = bannerH * (1f - 0.20f * t1)
            val x0 = lx + ux * d0 + px * w0; val z0 = lz + uz * d0 + pz * w0
            val x1 = lx + ux * d1 + px * w1; val z1 = lz + uz * d1 + pz * w1
            val waveShade = 0.94f + 0.08f * cos(t0 * PI.toFloat() * 2.15f)
            val topEdge0 = yTop - drop0; val topEdge1 = yTop - drop1
            val gT0 = topEdge0 - h0 * 0.08f; val gT1 = topEdge1 - h1 * 0.08f
            val m0a = topEdge0 - h0 * 0.38f; val m0b = topEdge0 - h0 * 0.62f
            val m1a = topEdge1 - h1 * 0.38f; val m1b = topEdge1 - h1 * 0.62f
            val gB0 = topEdge0 - h0 * 0.92f; val gB1 = topEdge1 - h1 * 0.92f
            val bot0 = topEdge0 - h0; val bot1 = topEdge1 - h1
            // Chased bronze-gold top, center & bottom brocade trim + damask velvet fields
            addDoubleSidedQuad(MatId.CANVAS_COLOR, x0, gT0, z0, x1, gT1, z1, x1, topEdge1, z1, x0, topEdge0, z0, stripeR * waveShade, stripeG * waveShade, stripeB * waveShade, CustomWorldMat.RALLY_BRONZE_RELIEF)
            addDoubleSidedQuad(MatId.CANVAS_COLOR, x0, m0a, z0, x1, m1a, z1, x1, gT1, z1, x0, gT0, z0, r * waveShade, g * waveShade, b * waveShade, CustomWorldMat.RALLY_VELVET_DAMASK)
            addDoubleSidedQuad(MatId.CANVAS_COLOR, x0, m0b, z0, x1, m1b, z1, x1, m1a, z1, x0, m0a, z0, stripeR * waveShade, stripeG * waveShade, stripeB * waveShade, CustomWorldMat.RALLY_BRONZE_RELIEF)
            addDoubleSidedQuad(MatId.CANVAS_COLOR, x0, gB0, z0, x1, gB1, z1, x1, m1b, z1, x0, m0b, z0, r * waveShade, g * waveShade, b * waveShade, CustomWorldMat.RALLY_VELVET_DAMASK)
            addDoubleSidedQuad(MatId.CANVAS_COLOR, x0, bot0, z0, x1, bot1, z1, x1, gB1, z1, x0, gB0, z0, stripeR * waveShade, stripeG * waveShade, stripeB * waveShade, CustomWorldMat.RALLY_BRONZE_RELIEF)
        }
        addShadowBlob(lx + 0.5f, lz + 0.4f, if (hasPlinth) 2.0f else 0.95f, if (hasPlinth) 1.8f else 0.85f)
    }

    /** Photorealistic Renaissance officer tent with catenary sagging canvas roof, duckboard, interior table & glowing iron lantern. */
    fun addMilitaryTent(
        cx: Float, cz: Float,
        w: Float, d: Float, wallH: Float, ridgeH: Float,
        rotY: Float,
        accentR: Float, accentG: Float, accentB: Float
    ) {
        val baseY = gy(cx, cz) - 0.08f
        val cs = cos(rotY); val sn = sin(rotY)
        fun pt(lx: Float, ly: Float, lz: Float) = floatArrayOf(cx + lx * cs - lz * sn, baseY + ly, cz + lx * sn + lz * cs)
        val hw = w * 0.5f; val hd = d * 0.5f
        val eaveH = wallH; val topH = wallH + ridgeH
        val crR = 0.95f; val crG = 0.91f; val crB = 0.82f

        // Raised timber floorboard deck & slatted wooden entry duckboard
        addBox(MatId.TIMBER_BARN, cx, baseY + 0.04f, cz, w + 0.16f, 0.14f, d + 0.16f, 0.72f, 0.62f, 0.48f, 0.55f, rotY = rotY)
        val entryPt = pt(0f, 0.08f, hd + 0.68f)
        addBox(MatId.TIMBER_BARN, entryPt[0], baseY + 0.04f, entryPt[2], w * 0.58f, 0.08f, 0.92f, 0.78f, 0.68f, 0.54f, 0.60f, rotY = rotY)
        // Interior campaign table & officer footlocker peeking through parted entrance flaps
        val intTab = pt(0f, 0.18f, -hd * 0.18f)
        addBox(MatId.TIMBER_DARK, intTab[0], baseY + 0.18f, intTab[2], w * 0.42f, 0.74f, d * 0.24f, 0.68f, 0.56f, 0.42f, 0.5f, rotY = rotY)
        addBox(MatId.CANVAS_COLOR, intTab[0], baseY + 0.92f, intTab[2], w * 0.30f, 0.04f, d * 0.16f, 0.92f, 0.86f, 0.72f, 0.5f, rotY = rotY)

        // Tapered woven-canvas walls with subtle pleated fold relief (6 segments per wall)
        val fw = hw + 0.26f; val fd = hd + 0.26f
        val wallSegs = 6
        for (i in 0 until wallSegs) {
            val t0 = i.toFloat() / wallSegs; val t1 = (i + 1).toFloat() / wallSegs
            val z0b = -fd + fd * 2f * t0; val z1b = -fd + fd * 2f * t1
            val z0t = -hd + hd * 2f * t0; val z1t = -hd + hd * 2f * t1
            val fold0 = if (i % 2 == 0) 0.045f else -0.025f
            val fold1 = if ((i + 1) % 2 == 0) 0.045f else -0.025f
            // Left (-X) & Right (+X) walls
            val l0 = pt(-fw - fold0, 0.08f, z0b); val l1 = pt(-fw - fold1, 0.08f, z1b)
            val l2 = pt(-hw, eaveH, z1t); val l3 = pt(-hw, eaveH, z0t)
            addDoubleSidedQuad(MatId.CANVAS_COLOR, l0[0], l0[1], l0[2], l1[0], l1[1], l1[2], l2[0], l2[1], l2[2], l3[0], l3[1], l3[2], crR * 0.94f, crG * 0.94f, crB * 0.94f, CustomWorldMat.RALLY_VELVET_DAMASK, aoBot = 0.82f)
            val r0 = pt(fw + fold1, 0.08f, z1b); val r1 = pt(fw + fold0, 0.08f, z0b)
            val r2 = pt(hw, eaveH, z0t); val r3 = pt(hw, eaveH, z1t)
            addDoubleSidedQuad(MatId.CANVAS_COLOR, r0[0], r0[1], r0[2], r1[0], r1[1], r1[2], r2[0], r2[1], r2[2], r3[0], r3[1], r3[2], crR * 0.96f, crG * 0.96f, crB * 0.96f, CustomWorldMat.RALLY_VELVET_DAMASK, aoBot = 0.82f)
        }
        // Back (-Z) wall
        val bl0 = pt(-fw, 0.08f, -fd); val br0 = pt(fw, 0.08f, -fd); val br1 = pt(hw, eaveH, -hd); val bl1 = pt(-hw, eaveH, -hd)
        addDoubleSidedQuad(MatId.CANVAS_COLOR, br0[0], br0[1], br0[2], bl0[0], bl0[1], bl0[2], bl1[0], bl1[1], bl1[2], br1[0], br1[1], br1[2], crR * 0.90f, crG * 0.90f, crB * 0.90f, CustomWorldMat.RALLY_VELVET_DAMASK, aoBot = 0.80f)
        // Front (+Z) gracefully tied-back entrance curtains!
        val fl0 = pt(-fw, 0.08f, fd); val fl1 = pt(-hw, eaveH, hd)
        val fr0 = pt(fw, 0.08f, fd); val fr1 = pt(hw, eaveH, hd)
        val fTieL = pt(-hw * 0.58f, eaveH * 0.45f, fd + 0.04f); val fTopL = pt(-hw * 0.14f, eaveH, hd)
        val fTieR = pt(hw * 0.58f, eaveH * 0.45f, fd + 0.04f); val fTopR = pt(hw * 0.14f, eaveH, hd)
        val fBotL = pt(-hw * 0.42f, 0.08f, fd); val fBotR = pt(hw * 0.42f, 0.08f, fd)
        addDoubleSidedQuad(MatId.CANVAS_COLOR, fl0[0], fl0[1], fl0[2], fBotL[0], fBotL[1], fBotL[2], fTieL[0], fTieL[1], fTieL[2], fl1[0], fl1[1], fl1[2], crR, crG, crB, CustomWorldMat.RALLY_VELVET_DAMASK, aoBot = 0.82f)
        addTri(MatId.CANVAS_COLOR, fl1[0], fl1[1], fl1[2], fTieL[0], fTieL[1], fTieL[2], fTopL[0], fTopL[1], fTopL[2], 0f, 1f, 0.5f, 0f, 1f, 1f, accentR, accentG, accentB, CustomWorldMat.RALLY_VELVET_DAMASK)
        addTri(MatId.CANVAS_COLOR, fTopL[0], fTopL[1], fTopL[2], fTieL[0], fTieL[1], fTieL[2], fl1[0], fl1[1], fl1[2], 1f, 1f, 0.5f, 0f, 0f, 1f, accentR * 0.88f, accentG * 0.88f, accentB * 0.88f, CustomWorldMat.RALLY_VELVET_DAMASK)
        addDoubleSidedQuad(MatId.CANVAS_COLOR, fBotR[0], fBotR[1], fBotR[2], fr0[0], fr0[1], fr0[2], fr1[0], fr1[1], fr1[2], fTieR[0], fTieR[1], fTieR[2], crR, crG, crB, CustomWorldMat.RALLY_VELVET_DAMASK, aoBot = 0.82f)
        addTri(MatId.CANVAS_COLOR, fTopR[0], fTopR[1], fTopR[2], fTieR[0], fTieR[1], fTieR[2], fr1[0], fr1[1], fr1[2], 0f, 1f, 0.5f, 0f, 1f, 1f, accentR, accentG, accentB, CustomWorldMat.RALLY_VELVET_DAMASK)
        addTri(MatId.CANVAS_COLOR, fr1[0], fr1[1], fr1[2], fTieR[0], fTieR[1], fTieR[2], fTopR[0], fTopR[1], fTopR[2], 1f, 1f, 0.5f, 0f, 0f, 1f, accentR * 0.88f, accentG * 0.88f, accentB * 0.88f, CustomWorldMat.RALLY_VELVET_DAMASK)

        // Catenary-curved striped gabled brocade canvas roof (6 crisp stripes x 3 slope subdivisions!)
        val stripes = 6
        val slopeSegs = 3
        val roofW = hw + 0.24f
        for (i in 0 until stripes) {
            val t0 = i.toFloat() / stripes; val t1 = (i + 1).toFloat() / stripes
            val z0 = -hd - 0.22f + (d + 0.44f) * t0; val z1 = -hd - 0.22f + (d + 0.44f) * t1
            val useAccent = (i % 2 == 0)
            val sr = if (useAccent) accentR else crR
            val sg = if (useAccent) accentG else crG
            val sb = if (useAccent) accentB else crB
            for (k in 0 until slopeSegs) {
                val u0 = k.toFloat() / slopeSegs; val u1 = (k + 1).toFloat() / slopeSegs
                val sag0 = sin(u0 * PI.toFloat()) * 0.16f
                val sag1 = sin(u1 * PI.toFloat()) * 0.16f
                val xA = roofW * (1f - u0); val yA = (eaveH - 0.08f) + (topH - eaveH + 0.08f) * u0 - sag0
                val xB = roofW * (1f - u1); val yB = (eaveH - 0.08f) + (topH - eaveH + 0.08f) * u1 - sag1
                val la = pt(-xA, yA, z0); val lb = pt(-xA, yA, z1); val lc = pt(-xB, yB, z1); val ld = pt(-xB, yB, z0)
                addDoubleSidedQuad(MatId.CANVAS_COLOR, la[0], la[1], la[2], lb[0], lb[1], lb[2], lc[0], lc[1], lc[2], ld[0], ld[1], ld[2], sr * 0.94f, sg * 0.94f, sb * 0.94f, CustomWorldMat.RALLY_VELVET_DAMASK)
                val ra = pt(xA, yA, z1); val rb = pt(xA, yA, z0); val rc = pt(xB, yB, z0); val rd = pt(xB, yB, z1)
                addDoubleSidedQuad(MatId.CANVAS_COLOR, ra[0], ra[1], ra[2], rb[0], rb[1], rb[2], rc[0], rc[1], rc[2], rd[0], rd[1], rd[2], sr, sg, sb, CustomWorldMat.RALLY_VELVET_DAMASK)
            }
            // Scalloped eaves valance with chased bronze gold fringe
            val vL = pt(-roofW + 0.03f, eaveH - 0.30f, (z0 + z1) * 0.5f)
            val vR = pt(roofW - 0.03f, eaveH - 0.30f, (z0 + z1) * 0.5f)
            addBox(MatId.CANVAS_COLOR, vL[0], vL[1], vL[2], 0.08f, 0.24f, (z1 - z0) * 0.94f, sr, sg, sb, 0.6f, CustomWorldMat.RALLY_VELVET_DAMASK, rotY)
            addBox(MatId.CANVAS_COLOR, vR[0], vR[1], vR[2], 0.08f, 0.24f, (z1 - z0) * 0.94f, sr, sg, sb, 0.6f, CustomWorldMat.RALLY_VELVET_DAMASK, rotY)
            addBox(MatId.CANVAS_COLOR, vL[0], vL[1] - 0.05f, vL[2], 0.10f, 0.06f, (z1 - z0) * 0.94f, 1.02f, 0.88f, 0.36f, 0.6f, CustomWorldMat.RALLY_BRONZE_RELIEF, rotY)
            addBox(MatId.CANVAS_COLOR, vR[0], vR[1] - 0.05f, vR[2], 0.10f, 0.06f, (z1 - z0) * 0.94f, 1.02f, 0.88f, 0.36f, 0.6f, CustomWorldMat.RALLY_BRONZE_RELIEF, rotY)
        }
        // Front & back gable triangles
        val rF0 = pt(0f, topH, hd); val rB0 = pt(0f, topH, -hd)
        addTri(MatId.CANVAS_COLOR, fl1[0], fl1[1], fl1[2], fr1[0], fr1[1], fr1[2], rF0[0], rF0[1], rF0[2], 0f, 0f, 1f, 0f, 0.5f, 1f, accentR, accentG, accentB, CustomWorldMat.RALLY_VELVET_DAMASK)
        addTri(MatId.CANVAS_COLOR, br1[0], br1[1], br1[2], bl1[0], bl1[1], bl1[2], rB0[0], rB0[1], rB0[2], 0f, 0f, 1f, 0f, 0.5f, 1f, accentR * 0.88f, accentG * 0.88f, accentB * 0.88f, CustomWorldMat.RALLY_VELVET_DAMASK)
        // Timber ridge pole, twin upright masts, chased bronze finials & miniature fluttering roof pennants!
        val rBack = pt(0f, topH, -hd - 0.22f); val rFront = pt(0f, topH, hd + 0.28f)
        addBeam(MatId.TIMBER_DARK, rBack[0], rBack[1], rBack[2], rFront[0], rFront[1], rFront[2], 0.068f, 0.068f, 8)
        for (ez in floatArrayOf(-hd, hd)) {
            val pB = pt(0f, 0.08f, ez); val pT = pt(0f, topH + 0.66f, ez)
            addBeam(MatId.TIMBER_DARK, pB[0], pB[1], pB[2], pT[0], pT[1], pT[2], 0.062f, 0.044f, 8)
            addSphere(MatId.CANVAS_COLOR, pT[0], pT[1] + 0.08f, pT[2], 0.12f, 0.12f, 0.12f, 5, 8, 1.02f, 0.88f, 0.36f, CustomWorldMat.RALLY_BRONZE_RELIEF)
            val pnA = pt(0f, topH + 0.38f, ez); val pnB = pt(0f, topH + 0.60f, ez)
            val pnTip = pt(0.62f, topH + 0.46f, ez + 0.12f)
            addTri(MatId.CANVAS_COLOR, pnA[0], pnA[1], pnA[2], pnTip[0], pnTip[1], pnTip[2], pnB[0], pnB[1], pnB[2], 0f, 0f, 1f, 0.5f, 0f, 1f, accentR, accentG, accentB, CustomWorldMat.RALLY_VELVET_DAMASK)
            addTri(MatId.CANVAS_COLOR, pnB[0], pnB[1], pnB[2], pnTip[0], pnTip[1], pnTip[2], pnA[0], pnA[1], pnA[2], 0f, 1f, 1f, 0.5f, 0f, 0f, accentR * 0.88f, accentG * 0.88f, accentB * 0.88f, CustomWorldMat.RALLY_VELVET_DAMASK)
        }
        // Hanging wrought-iron & warm-glowing camp lantern suspended from front ridge overhang!
        val lTop = pt(0f, topH - 0.02f, hd + 0.22f)
        val lBot = pt(0f, eaveH + 0.24f, hd + 0.22f)
        addBeam(MatId.CANVAS_COLOR, lTop[0], lTop[1], lTop[2], lBot[0], lBot[1], lBot[2], 0.016f, 0.016f, 4, 0.30f, 0.32f, 0.36f, CustomWorldMat.SMELTER_IRON)
        addCylinder(MatId.CANVAS_COLOR, lBot[0], lBot[1] - 0.22f, lBot[2], 0.11f, 0.13f, 0.20f, 6, 1.15f, 0.84f, 0.34f, CustomWorldMat.SMELTER_MOLTEN)
        addCylinder(MatId.CANVAS_COLOR, lBot[0], lBot[1] - 0.02f, lBot[2], 0.16f, 0.04f, 0.10f, 6, 0.32f, 0.34f, 0.38f, CustomWorldMat.SMELTER_IRON)
        addCylinder(MatId.CANVAS_COLOR, lBot[0], lBot[1] - 0.26f, lBot[2], 0.13f, 0.13f, 0.05f, 6, 0.32f, 0.34f, 0.38f, CustomWorldMat.SMELTER_IRON)

        // Taut hemp guy-ropes anchored to angled wooden ground stakes
        for (sx in floatArrayOf(-1f, 1f)) {
            for (sz in floatArrayOf(-hd * 0.86f, 0f, hd * 0.86f)) {
                val topEave = pt(sx * (hw + 0.18f), eaveH, sz)
                val pegPos = pt(sx * (hw + 1.12f), 0.08f, sz)
                addBeam(MatId.CANVAS_COLOR, topEave[0], topEave[1], topEave[2], pegPos[0], pegPos[1], pegPos[2], 0.018f, 0.018f, 4, 0.80f, 0.70f, 0.52f)
                addBox(MatId.TIMBER_DARK, pegPos[0], baseY - 0.02f, pegPos[2], 0.08f, 0.24f, 0.08f, 0.70f, 0.56f, 0.40f, rotY = rotY)
            }
        }
        addShadowBlob(cx + 0.35f, cz + 0.35f, max(w, d) * 0.68f, max(w, d) * 0.62f)
    }

    /** Bilged oak supply barrel with curved wooden staves and 4 hammered-iron hoops! */
    fun addBandedBarrel(lx: Float, yBase: Float, lz: Float, radius: Float = 0.34f, height: Float = 0.88f) {
        val bellyR = radius * 1.14f
        val endR = radius * 0.90f
        val h1 = height * 0.28f; val h2 = height * 0.44f; val h3 = height * 0.28f
        addCylinder(MatId.TIMBER_DARK, lx, yBase, lz, endR, bellyR, h1, 10, 0.82f, 0.68f, 0.50f, capTop = false, aoBot = 0.78f)
        addCylinder(MatId.TIMBER_DARK, lx, yBase + h1, lz, bellyR, bellyR, h2, 10, 0.86f, 0.72f, 0.54f, capTop = false, aoBot = 0.96f)
        addCylinder(MatId.TIMBER_DARK, lx, yBase + h1 + h2, lz, bellyR, endR, h3, 10, 0.84f, 0.70f, 0.52f, capTop = true, aoBot = 0.98f)
        // 4 forged-iron hoops
        for (pair in arrayOf(0.10f to endR * 1.04f, 0.34f to bellyR * 1.02f, 0.66f to bellyR * 1.02f, 0.88f to endR * 1.04f)) {
            addCylinder(MatId.CANVAS_COLOR, lx, yBase + height * pair.first, lz, pair.second, pair.second, 0.055f, 10, 0.34f, 0.36f, 0.40f, CustomWorldMat.SMELTER_IRON, capTop = false)
        }
    }

    /** Framed wooden military ration/ammunition crate with corner battens & forged-iron brackets! */
    fun addDetailedCrate(lx: Float, yBase: Float, lz: Float, w: Float, h: Float, d: Float, rotY: Float = 0f) {
        addBox(MatId.TIMBER_BARN, lx, yBase, lz, w * 0.92f, h * 0.94f, d * 0.92f, 0.86f, 0.75f, 0.58f, 0.58f, rotY = rotY, aoBot = 0.82f)
        // Raised outer hardwood frame slats top/bottom + vertical corner posts
        addBox(MatId.TIMBER_DARK, lx, yBase, lz, w, 0.11f, d, 0.76f, 0.64f, 0.48f, 0.55f, rotY = rotY)
        addBox(MatId.TIMBER_DARK, lx, yBase + h - 0.11f, lz, w, 0.11f, d, 0.80f, 0.68f, 0.52f, 0.55f, rotY = rotY)
        val cs = cos(rotY); val sn = sin(rotY)
        val hw = w * 0.46f; val hd = d * 0.46f
        for (sx in floatArrayOf(-hw, hw)) {
            for (sz in floatArrayOf(-hd, hd)) {
                val px = lx + sx * cs - sz * sn
                val pz = lz + sx * sn + sz * cs
                addBox(MatId.TIMBER_DARK, px, yBase, pz, 0.11f, h, 0.11f, 0.74f, 0.62f, 0.46f, 0.5f, rotY = rotY)
                // Forged-iron corner strap brackets
                addBox(MatId.CANVAS_COLOR, px, yBase + h - 0.14f, pz, 0.13f, 0.12f, 0.13f, 0.36f, 0.38f, 0.42f, 0.6f, CustomWorldMat.SMELTER_IRON, rotY)
            }
        }
    }

    /** 12-Spoke iron-rimmed military wagon wheel with bronze hubcap & tapered oak spokes! */
    fun addDetailedSpokedWheel(cx: Float, cy: Float, cz: Float, radius: Float, thickness: Float, spokes: Int = 12) {
        val innerR = radius * 0.82f
        val halfT = thickness * 0.5f
        addBeam(MatId.TIMBER_DARK, cx - halfT * 1.55f, cy, cz, cx + halfT * 1.55f, cy, cz, radius * 0.23f, radius * 0.23f, 10, 0.82f, 0.74f, 0.62f, capEnds = true)
        addBeam(MatId.CANVAS_COLOR, cx - halfT * 1.78f, cy, cz, cx + halfT * 1.78f, cy, cz, radius * 0.12f, radius * 0.12f, 8, 0.36f, 0.38f, 0.42f, CustomWorldMat.SMELTER_IRON, capEnds = true)
        addBeam(MatId.CANVAS_COLOR, cx - halfT * 1.25f, cy, cz, cx + halfT * 1.25f, cy, cz, radius * 0.245f, radius * 0.245f, 10, 0.94f, 0.78f, 0.28f, CustomWorldMat.PALACE_GOLD)
        val rimSegs = 16
        for (i in 0 until rimSegs) {
            val a0 = i.toFloat() / rimSegs * TWO_PI
            val a1 = (i + 1).toFloat() / rimSegs * TWO_PI
            val y0 = cy + sin(a0) * radius; val z0 = cz + cos(a0) * radius
            val y1 = cy + sin(a1) * radius; val z1 = cz + cos(a1) * radius
            val iy0 = cy + sin(a0) * innerR; val iz0 = cz + cos(a0) * innerR
            val iy1 = cy + sin(a1) * innerR; val iz1 = cz + cos(a1) * innerR
            // Outer forged-iron tire tread (SMELTER_IRON PBR)
            addQuad(MatId.CANVAS_COLOR, cx - halfT, y0, z0, cx + halfT, y0, z0, cx + halfT, y1, z1, cx - halfT, y1, z1, 0f, 0f, 1f, 1f, 0.34f, 0.36f, 0.40f, CustomWorldMat.SMELTER_IRON)
            // Inner felloe rim
            addQuad(MatId.TIMBER_DARK, cx + halfT * 0.88f, iy0, iz0, cx - halfT * 0.88f, iy0, iz0, cx - halfT * 0.88f, iy1, iz1, cx + halfT * 0.88f, iy1, iz1, 0f, 0f, 1f, 1f, 0.76f, 0.66f, 0.52f)
            // Side oak wooden felloe faces
            addQuad(MatId.TIMBER_BARN, cx + halfT * 0.92f, iy0, iz0, cx + halfT * 0.92f, y0, z0, cx + halfT * 0.92f, y1, z1, cx + halfT * 0.92f, iy1, iz1, 0f, 0f, 1f, 1f, 0.92f, 0.84f, 0.72f)
            addQuad(MatId.TIMBER_BARN, cx - halfT * 0.92f, y0, z0, cx - halfT * 0.92f, iy0, iz0, cx - halfT * 0.92f, iy1, iz1, cx - halfT * 0.92f, y1, z1, 0f, 0f, 1f, 1f, 0.84f, 0.76f, 0.64f)
        }
        for (s in 0 until spokes) {
            val ang = s.toFloat() / spokes * TWO_PI
            addBeam(MatId.TIMBER_BARN, cx, cy, cz, cx, cy + sin(ang) * innerR, cz + cos(ang) * innerR, radius * 0.058f, radius * 0.044f, 6, 0.92f, 0.84f, 0.72f)
        }
    }

    /** Multi-branch Aurelia Oak with root buttresses, gnarled limbs & 9-lobe sunlit-to-shaded botanical canopy. */
    fun addPerimeterOak(lx: Float, lz: Float, scale: Float) {
        val baseY = gy(lx, lz) - 0.12f
        val s = scale
        // Flared root buttresses & gnarled trunk
        addCylinder(MatId.TREE_BARK, lx, baseY, lz, 0.56f * s, 0.36f * s, 1.15f * s, 8, 0.86f, 0.82f, 0.78f)
        addCylinder(MatId.TREE_BARK, lx, baseY + 1.05f * s, lz, 0.36f * s, 0.22f * s, 2.65f * s, 8, 0.92f, 0.88f, 0.84f)
        // 3 primary angled oak limbs supporting the upper crown
        val limbs = arrayOf(
            floatArrayOf(1.05f, 3.85f, 0.58f),
            floatArrayOf(-1.08f, 3.95f, -0.48f),
            floatArrayOf(0.22f, 3.80f, -1.02f)
        )
        for (lb in limbs) {
            addBeam(MatId.TREE_BARK, lx, baseY + 2.65f * s, lz, lx + lb[0] * s, baseY + lb[1] * s, lz + lb[2] * s, 0.16f * s, 0.09f * s, 6, 0.90f, 0.86f, 0.82f)
        }
        // Rich 9-lobe layered canopy with warm sunlit upper crowns & deep shaded lower foliage
        val lobes = arrayOf(
            floatArrayOf(0.00f, 4.65f, 0.00f, 1.95f, 1.52f, 1.90f, 0.42f, 0.62f, 0.26f),
            floatArrayOf(1.22f, 3.85f, 0.68f, 1.52f, 1.24f, 1.44f, 0.36f, 0.55f, 0.22f),
            floatArrayOf(-1.24f, 3.95f, -0.56f, 1.56f, 1.24f, 1.48f, 0.38f, 0.57f, 0.23f),
            floatArrayOf(0.28f, 3.72f, -1.20f, 1.46f, 1.18f, 1.42f, 0.34f, 0.52f, 0.21f),
            floatArrayOf(-0.55f, 3.78f, 1.15f, 1.42f, 1.16f, 1.38f, 0.39f, 0.58f, 0.24f),
            floatArrayOf(-0.45f, 5.45f, 0.22f, 1.40f, 1.12f, 1.36f, 0.46f, 0.66f, 0.28f),
            floatArrayOf(0.72f, 5.18f, -0.36f, 1.32f, 1.06f, 1.28f, 0.44f, 0.64f, 0.27f),
            floatArrayOf(-1.05f, 4.78f, 0.45f, 1.22f, 1.00f, 1.20f, 0.41f, 0.61f, 0.25f),
            floatArrayOf(0.12f, 5.98f, -0.08f, 1.05f, 0.88f, 1.02f, 0.48f, 0.68f, 0.30f)
        )
        for (l in lobes) {
            addSphere(MatId.TREE_LEAVES, lx + l[0] * s, baseY + l[1] * s, lz + l[2] * s, l[3] * s, l[4] * s, l[5] * s, 5, 8, l[6], l[7], l[8])
        }
        addShadowBlob(lx + 0.65f, lz + 0.55f, 2.8f * s, 2.6f * s)
    }

    fun addWaterRect(x0: Float, z0: Float, x1: Float, z1: Float, wy: Float) {
        val need = waterSize + 30
        if (need > waterArr.size) waterArr = waterArr.copyOf(max(waterArr.size * 2, need))
        fun push(px: Float, pz: Float) {
            waterArr[waterSize++] = ox + px
            waterArr[waterSize++] = wy
            waterArr[waterSize++] = oz + pz
            waterArr[waterSize++] = -0.36f
            waterArr[waterSize++] = 0.0f
        }
        push(x0, z1); push(x1, z1); push(x1, z0)
        push(x0, z1); push(x1, z0); push(x0, z0)
    }

    fun addShadowBlob(lx: Float, lz: Float, rx: Float, rz: Float) {
        val need = shadowSize + 30
        if (need > shadowArr.size) shadowArr = shadowArr.copyOf(max(shadowArr.size * 2, need))
        val lx0 = lx - rx; val lx1 = lx + rx
        val lz0 = lz - rz; val lz1 = lz + rz
        val y00 = gy(lx0, lz0) + 0.065f
        val y10 = gy(lx1, lz0) + 0.065f
        val y11 = gy(lx1, lz1) + 0.065f
        val y01 = gy(lx0, lz1) + 0.065f
        val wx0 = ox + lx0; val wx1 = ox + lx1
        val wz0 = oz + lz0; val wz1 = oz + lz1
        fun emit(px: Float, py: Float, pz: Float, u: Float, v: Float) {
            shadowArr[shadowSize++] = px; shadowArr[shadowSize++] = py; shadowArr[shadowSize++] = pz
            shadowArr[shadowSize++] = u; shadowArr[shadowSize++] = v
        }
        emit(wx0, y00, wz0, -1f, -1f); emit(wx1, y10, wz0, 1f, -1f); emit(wx1, y11, wz1, 1f, 1f)
        emit(wx0, y00, wz0, -1f, -1f); emit(wx1, y11, wz1, 1f, 1f); emit(wx0, y01, wz1, -1f, 1f)
    }
}
