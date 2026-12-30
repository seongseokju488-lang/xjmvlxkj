package com.example.anno3d

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Modular mesh builder & ultra-detailed Victorian industrial brickmaking prop helpers
 * for the Anno 1800 Brick Factory ("아노 벽돌 공장").
 *
 * Built at 1:1 local meters around `(ox, oz)` so `WorldTerrainZonesBuilder.scaleLandmarkChunks`
 * scales the entire compound once by `OUTER_LANDMARK_SCALE`, matching the exact world scale of
 * the Sawmill, Cannon Foundry, University, Research Institute, Sanctuary, road gates, and workers.
 */
internal class BrickFactoryMeshBuilder(
    val ox: Float,
    val oz: Float
) {
    companion object {
        const val TWO_PI = (PI * 2.0).toFloat()
        private const val MAX_VERTS_PER_CHUNK = 60000
    }

    val baseY: Float = WorldMilitaryBarracksBuilder.renderedTerrainY(ox, oz)

    fun gy(lx: Float, lz: Float): Float =
        WorldMilitaryBarracksBuilder.renderedTerrainY(ox + lx, oz + lz) - baseY

    private class Bucket(val mat: MatId, val customMat: CustomWorldMat) {
        var verts = FloatArray(16384 * 11)
        var vertCount = 0
        var indices = ShortArray(32768)
        var idxCount = 0
        var minX = Float.POSITIVE_INFINITY; var minY = Float.POSITIVE_INFINITY; var minZ = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY; var maxY = Float.NEGATIVE_INFINITY; var maxZ = Float.NEGATIVE_INFINITY

        fun reset() {
            vertCount = 0; idxCount = 0
            minX = Float.POSITIVE_INFINITY; minY = Float.POSITIVE_INFINITY; minZ = Float.POSITIVE_INFINITY
            maxX = Float.NEGATIVE_INFINITY; maxY = Float.NEGATIVE_INFINITY; maxZ = Float.NEGATIVE_INFINITY
        }

        fun ensureVerts(extra: Int) {
            val need = (vertCount + extra) * 11
            if (need > verts.size) verts = verts.copyOf(max(verts.size * 2, need))
        }

        fun ensureIdx(extra: Int) {
            val need = idxCount + extra
            if (need > indices.size) indices = indices.copyOf(max(indices.size * 2, need))
        }

        fun pushVert(
            px: Float, py: Float, pz: Float,
            nx: Float, ny: Float, nz: Float,
            u: Float, v: Float,
            r: Float, g: Float, b: Float
        ): Int {
            ensureVerts(1)
            val o = vertCount * 11
            verts[o] = px; verts[o + 1] = py; verts[o + 2] = pz
            verts[o + 3] = nx; verts[o + 4] = ny; verts[o + 5] = nz
            verts[o + 6] = u; verts[o + 7] = v
            verts[o + 8] = r; verts[o + 9] = g; verts[o + 10] = b
            if (px < minX) minX = px; if (px > maxX) maxX = px
            if (py < minY) minY = py; if (py > maxY) maxY = py
            if (pz < minZ) minZ = pz; if (pz > maxZ) maxZ = pz
            return vertCount++
        }

        fun pushTriIdx(i0: Int, i1: Int, i2: Int) {
            ensureIdx(3)
            indices[idxCount++] = i0.toShort()
            indices[idxCount++] = i1.toShort()
            indices[idxCount++] = i2.toShort()
        }
    }

    private val buckets = ArrayList<Bucket>()
    private val bucketMap = HashMap<Long, Bucket>()
    private val finishedChunks = ArrayList<WorldMatChunk>()

    private var shadowArr = FloatArray(16384)
    private var shadowSize = 0
    private var waterArr = FloatArray(2048)
    private var waterSize = 0

    private fun getBucket(mat: MatId, customMat: CustomWorldMat = CustomWorldMat.NONE, extraVerts: Int = 4): Bucket {
        val key = (mat.ordinal.toLong() shl 16) or customMat.ordinal.toLong()
        val b = bucketMap.getOrPut(key) {
            Bucket(mat, customMat).also { buckets.add(it) }
        }
        if (b.vertCount + extraVerts > MAX_VERTS_PER_CHUNK && b.idxCount > 0) {
            finishedChunks.add(toChunk(b))
            b.reset()
        }
        return b
    }

    private fun toChunk(b: Bucket): WorldMatChunk {
        val cx = (b.minX + b.maxX) * 0.5f
        val cy = (b.minY + b.maxY) * 0.5f
        val cz = (b.minZ + b.maxZ) * 0.5f
        val dx = b.maxX - cx; val dy = b.maxY - cy; val dz = b.maxZ - cz
        val radius = sqrt(dx * dx + dy * dy + dz * dz) + 1.5f
        return WorldMatChunk(
            mat = b.mat,
            verts = b.verts.copyOf(b.vertCount * 11),
            indices = b.indices.copyOf(b.idxCount),
            cx = cx, cy = cy, cz = cz, radius = radius,
            customMat = b.customMat
        )
    }

    fun addQuad(
        mat: MatId,
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        u0: Float, v0: Float, u1: Float, v1: Float,
        r: Float = 1f, g: Float = 1f, b: Float = 1f,
        custom: CustomWorldMat = CustomWorldMat.NONE,
        doubleSided: Boolean = false
    ) {
        val ux = x1 - x0; val uy = y1 - y0; val uz = z1 - z0
        val vx = x3 - x0; val vy = y3 - y0; val vz = z3 - z0
        var nx = uy * vz - uz * vy
        var ny = uz * vx - ux * vz
        var nz = ux * vy - uy * vx
        val len = sqrt(nx * nx + ny * ny + nz * nz)
        if (len < 1e-6f) return
        nx /= len; ny /= len; nz /= len
        val bk = getBucket(mat, custom, if (doubleSided) 8 else 4)
        val i0 = bk.pushVert(ox + x0, baseY + y0, oz + z0, nx, ny, nz, u0, v0, r, g, b)
        val i1 = bk.pushVert(ox + x1, baseY + y1, oz + z1, nx, ny, nz, u1, v0, r, g, b)
        val i2 = bk.pushVert(ox + x2, baseY + y2, oz + z2, nx, ny, nz, u1, v1, r, g, b)
        val i3 = bk.pushVert(ox + x3, baseY + y3, oz + z3, nx, ny, nz, u0, v1, r, g, b)
        bk.pushTriIdx(i0, i1, i2)
        bk.pushTriIdx(i0, i2, i3)
        if (doubleSided) {
            val j0 = bk.pushVert(ox + x0, baseY + y0, oz + z0, -nx, -ny, -nz, u0, v0, r, g, b)
            val j1 = bk.pushVert(ox + x1, baseY + y1, oz + z1, -nx, -ny, -nz, u1, v0, r, g, b)
            val j2 = bk.pushVert(ox + x2, baseY + y2, oz + z2, -nx, -ny, -nz, u1, v1, r, g, b)
            val j3 = bk.pushVert(ox + x3, baseY + y3, oz + z3, -nx, -ny, -nz, u0, v1, r, g, b)
            bk.pushTriIdx(j0, j2, j1)
            bk.pushTriIdx(j0, j3, j2)
        }
    }

    fun addTri(
        mat: MatId,
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        u0: Float, v0: Float, u1: Float, v1: Float, u2: Float, v2: Float,
        r: Float = 1f, g: Float = 1f, b: Float = 1f,
        custom: CustomWorldMat = CustomWorldMat.NONE,
        doubleSided: Boolean = false
    ) {
        val ux = x1 - x0; val uy = y1 - y0; val uz = z1 - z0
        val vx = x2 - x0; val vy = y2 - y0; val vz = z2 - z0
        var nx = uy * vz - uz * vy
        var ny = uz * vx - ux * vz
        var nz = ux * vy - uy * vx
        val len = sqrt(nx * nx + ny * ny + nz * nz)
        if (len < 1e-6f) return
        nx /= len; ny /= len; nz /= len
        val bk = getBucket(mat, custom, if (doubleSided) 6 else 3)
        val i0 = bk.pushVert(ox + x0, baseY + y0, oz + z0, nx, ny, nz, u0, v0, r, g, b)
        val i1 = bk.pushVert(ox + x1, baseY + y1, oz + z1, nx, ny, nz, u1, v1, r, g, b)
        val i2 = bk.pushVert(ox + x2, baseY + y2, oz + z2, nx, ny, nz, u2, v2, r, g, b)
        bk.pushTriIdx(i0, i1, i2)
        if (doubleSided) {
            val j0 = bk.pushVert(ox + x0, baseY + y0, oz + z0, -nx, -ny, -nz, u0, v0, r, g, b)
            val j1 = bk.pushVert(ox + x1, baseY + y1, oz + z1, -nx, -ny, -nz, u1, v1, r, g, b)
            val j2 = bk.pushVert(ox + x2, baseY + y2, oz + z2, -nx, -ny, -nz, u2, v2, r, g, b)
            bk.pushTriIdx(j0, j2, j1)
        }
    }

    fun addBox(
        mat: MatId,
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        r: Float = 1f, g: Float = 1f, b: Float = 1f,
        uvScale: Float = 0.42f,
        custom: CustomWorldMat = CustomWorldMat.NONE,
        skipBottom: Boolean = true
    ) {
        val xa = min(x0, x1); val xb = max(x0, x1)
        val ya = min(y0, y1); val yb = max(y0, y1)
        val za = min(z0, z1); val zb = max(z0, z1)
        val dx = (xb - xa) * uvScale
        val dy = (yb - ya) * uvScale
        val dz = (zb - za) * uvScale
        // Top (+Y)
        addQuad(mat, xa, yb, zb, xb, yb, zb, xb, yb, za, xa, yb, za, 0f, 0f, dx, dz, r, g, b, custom)
        if (!skipBottom) {
            addQuad(mat, xa, ya, za, xb, ya, za, xb, ya, zb, xa, ya, zb, 0f, 0f, dx, dz, r * 0.72f, g * 0.72f, b * 0.72f, custom)
        }
        // South (+Z) & North (-Z)
        addQuad(mat, xa, ya, zb, xb, ya, zb, xb, yb, zb, xa, yb, zb, 0f, 0f, dx, dy, r * 0.96f, g * 0.96f, b * 0.96f, custom)
        addQuad(mat, xb, ya, za, xa, ya, za, xa, yb, za, xb, yb, za, 0f, 0f, dx, dy, r * 0.88f, g * 0.88f, b * 0.88f, custom)
        // East (+X) & West (-X)
        addQuad(mat, xb, ya, zb, xb, ya, za, xb, yb, za, xb, yb, zb, 0f, 0f, dz, dy, r * 0.92f, g * 0.92f, b * 0.92f, custom)
        addQuad(mat, xa, ya, za, xa, ya, zb, xa, yb, zb, xa, yb, za, 0f, 0f, dz, dy, r * 0.86f, g * 0.86f, b * 0.86f, custom)
    }

    fun addCylinder(
        mat: MatId,
        cx: Float, y0: Float, cz: Float,
        rBot: Float, rTop: Float, height: Float,
        segs: Int = 12,
        r: Float = 1f, g: Float = 1f, b: Float = 1f,
        custom: CustomWorldMat = CustomWorldMat.NONE,
        capTop: Boolean = true,
        capBot: Boolean = false,
        uvScale: Float = 0.55f
    ) {
        val y1 = y0 + height
        val circ = TWO_PI * ((rBot + rTop) * 0.5f) * uvScale
        val vh = height * uvScale
        for (i in 0 until segs) {
            val a0 = TWO_PI * i / segs
            val a1 = TWO_PI * (i + 1) / segs
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            val u0 = circ * i / segs
            val u1 = circ * (i + 1) / segs
            val sh = 0.88f + 0.12f * (c0 * 0.5f + 0.5f)
            addQuad(
                mat,
                cx + c0 * rBot, y0, cz + s0 * rBot,
                cx + c1 * rBot, y0, cz + s1 * rBot,
                cx + c1 * rTop, y1, cz + s1 * rTop,
                cx + c0 * rTop, y1, cz + s0 * rTop,
                u0, 0f, u1, vh,
                r * sh, g * sh, b * sh, custom
            )
            if (capTop && rTop > 0.002f) {
                addTri(
                    mat,
                    cx, y1, cz,
                    cx + c1 * rTop, y1, cz + s1 * rTop,
                    cx + c0 * rTop, y1, cz + s0 * rTop,
                    0.5f, 0.5f, 0.5f + c1 * 0.5f, 0.5f + s1 * 0.5f, 0.5f + c0 * 0.5f, 0.5f + s0 * 0.5f,
                    r * 0.96f, g * 0.96f, b * 0.96f, custom
                )
            }
            if (capBot && rBot > 0.002f) {
                addTri(
                    mat,
                    cx, y0, cz,
                    cx + c0 * rBot, y0, cz + s0 * rBot,
                    cx + c1 * rBot, y0, cz + s1 * rBot,
                    0.5f, 0.5f, 0.5f + c0 * 0.5f, 0.5f + s0 * 0.5f, 0.5f + c1 * 0.5f, 0.5f + s1 * 0.5f,
                    r * 0.78f, g * 0.78f, b * 0.78f, custom
                )
            }
        }
    }

    fun addBeam(
        mat: MatId,
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        radius: Float,
        r: Float = 1f, g: Float = 1f, b: Float = 1f,
        custom: CustomWorldMat = CustomWorldMat.NONE,
        sides: Int = 4
    ) {
        val dx = x1 - x0; val dy = y1 - y0; val dz = z1 - z0
        val len = sqrt(dx * dx + dy * dy + dz * dz)
        if (len < 1e-4f) return
        val ax = dx / len; val ay = dy / len; val az = dz / len
        val refX = if (kotlin.math.abs(ay) < 0.9f) 0f else 1f
        val refY = if (kotlin.math.abs(ay) < 0.9f) 1f else 0f
        var bx = ay * 0f - az * refY
        var by = az * refX - ax * 0f
        var bz = ax * refY - ay * refX
        val bl = sqrt(bx * bx + by * by + bz * bz)
        if (bl < 1e-5f) return
        bx /= bl; by /= bl; bz /= bl
        val cx = ay * bz - az * by
        val cy = az * bx - ax * bz
        val cz = ax * by - ay * bx
        for (i in 0 until sides) {
            val a0 = TWO_PI * i / sides + PI.toFloat() * 0.25f
            val a1 = TWO_PI * (i + 1) / sides + PI.toFloat() * 0.25f
            val ox0 = (bx * cos(a0) + cx * sin(a0)) * radius
            val oy0 = (by * cos(a0) + cy * sin(a0)) * radius
            val oz0 = (bz * cos(a0) + cz * sin(a0)) * radius
            val ox1 = (bx * cos(a1) + cx * sin(a1)) * radius
            val oy1 = (by * cos(a1) + cy * sin(a1)) * radius
            val oz1 = (bz * cos(a1) + cz * sin(a1)) * radius
            addQuad(
                mat,
                x0 + ox0, y0 + oy0, z0 + oz0,
                x0 + ox1, y0 + oy1, z0 + oz1,
                x1 + ox1, y1 + oy1, z1 + oz1,
                x1 + ox0, y1 + oy0, z1 + oz0,
                0f, 0f, 0.35f, len * 0.5f,
                r, g, b, custom
            )
        }
    }

    fun addSphere(
        mat: MatId,
        cx: Float, cy: Float, cz: Float,
        rx: Float, ry: Float, rz: Float,
        stacks: Int = 5, slices: Int = 9,
        r: Float = 1f, g: Float = 1f, b: Float = 1f,
        custom: CustomWorldMat = CustomWorldMat.NONE
    ) {
        for (st in 0 until stacks) {
            val p0 = -PI.toFloat() * 0.5f + PI.toFloat() * st / stacks
            val p1 = -PI.toFloat() * 0.5f + PI.toFloat() * (st + 1) / stacks
            val cp0 = cos(p0); val sp0 = sin(p0)
            val cp1 = cos(p1); val sp1 = sin(p1)
            val sh = 0.84f + 0.16f * (sp0 * 0.5f + 0.5f)
            for (sl in 0 until slices) {
                val t0 = TWO_PI * sl / slices
                val t1 = TWO_PI * (sl + 1) / slices
                val ct0 = cos(t0); val st0 = sin(t0)
                val ct1 = cos(t1); val st1 = sin(t1)
                addQuad(
                    mat,
                    cx + rx * cp0 * ct0, cy + ry * sp0, cz + rz * cp0 * st0,
                    cx + rx * cp0 * ct1, cy + ry * sp0, cz + rz * cp0 * st1,
                    cx + rx * cp1 * ct1, cy + ry * sp1, cz + rz * cp1 * st1,
                    cx + rx * cp1 * ct0, cy + ry * sp1, cz + rz * cp1 * st0,
                    sl.toFloat() / slices, st.toFloat() / stacks,
                    (sl + 1f) / slices, (st + 1f) / stacks,
                    r * sh, g * sh, b * sh, custom
                )
            }
        }
    }

    fun addTerrainPatch(
        mat: MatId,
        x0: Float, z0: Float, x1: Float, z1: Float,
        lift: Float = 0.045f,
        nx: Int = 8, nz: Int = 8,
        uvScale: Float = 0.24f,
        r: Float = 1f, g: Float = 1f, b: Float = 1f,
        custom: CustomWorldMat = CustomWorldMat.NONE
    ) {
        val dx = (x1 - x0) / nx
        val dz = (z1 - z0) / nz
        for (iz in 0 until nz) {
            val za = z0 + iz * dz; val zb = za + dz
            for (ix in 0 until nx) {
                val xa = x0 + ix * dx; val xb = xa + dx
                val y00 = gy(xa, za) + lift
                val y10 = gy(xb, za) + lift
                val y11 = gy(xb, zb) + lift
                val y01 = gy(xa, zb) + lift
                addQuad(
                    mat,
                    xa, y01, zb, xb, y11, zb, xb, y10, za, xa, y00, za,
                    (xa - x0) * uvScale, (za - z0) * uvScale,
                    (xb - x0) * uvScale, (zb - z0) * uvScale,
                    r, g, b, custom
                )
            }
        }
    }

    fun addWaterRect(x0: Float, z0: Float, x1: Float, z1: Float, yLocal: Float, flowDir: Float = 0.25f) {
        val need = waterSize + 6 * 9
        if (need > waterArr.size) waterArr = waterArr.copyOf(max(waterArr.size * 2, need))
        val wx0 = ox + x0; val wx1 = ox + x1
        val wz0 = oz + z0; val wz1 = oz + z1
        val wy = baseY + yLocal
        fun push(px: Float, py: Float, pz: Float, u: Float, v: Float) {
            waterArr[waterSize++] = px; waterArr[waterSize++] = py; waterArr[waterSize++] = pz
            waterArr[waterSize++] = 0f; waterArr[waterSize++] = 1f; waterArr[waterSize++] = 0f
            waterArr[waterSize++] = u; waterArr[waterSize++] = v; waterArr[waterSize++] = flowDir
        }
        push(wx0, wy, wz1, 0f, 1f); push(wx1, wy, wz1, 1f, 1f); push(wx1, wy, wz0, 1f, 0f)
        push(wx0, wy, wz1, 0f, 1f); push(wx1, wy, wz0, 1f, 0f); push(wx0, wy, wz0, 0f, 0f)
    }

    fun addShadowBlob(cx: Float, cz: Float, rx: Float, rz: Float, alpha: Float = 0.42f, segs: Int = 12) {
        val need = shadowSize + segs * 3 * 4
        if (need > shadowArr.size) shadowArr = shadowArr.copyOf(max(shadowArr.size * 2, need))
        val cy = baseY + gy(cx, cz) + 0.055f
        val wxC = ox + cx; val wzC = oz + cz
        for (i in 0 until segs) {
            val a0 = TWO_PI * i / segs
            val a1 = TWO_PI * (i + 1) / segs
            val lx0 = cx + cos(a0) * rx; val lz0 = cz + sin(a0) * rz
            val lx1 = cx + cos(a1) * rx; val lz1 = cz + sin(a1) * rz
            val y0 = baseY + gy(lx0, lz0) + 0.055f
            val y1 = baseY + gy(lx1, lz1) + 0.055f
            shadowArr[shadowSize++] = wxC; shadowArr[shadowSize++] = cy; shadowArr[shadowSize++] = wzC; shadowArr[shadowSize++] = alpha
            shadowArr[shadowSize++] = ox + lx0; shadowArr[shadowSize++] = y0; shadowArr[shadowSize++] = oz + lz0; shadowArr[shadowSize++] = 0f
            shadowArr[shadowSize++] = ox + lx1; shadowArr[shadowSize++] = y1; shadowArr[shadowSize++] = oz + lz1; shadowArr[shadowSize++] = 0f
        }
    }

    fun addPitchedRoof(
        mat: MatId,
        x0: Float, x1: Float, z0: Float, z1: Float,
        yEave: Float, yRidge: Float,
        ridgeAlongX: Boolean = true,
        overhang: Float = 0.42f,
        r: Float = 1f, g: Float = 1f, b: Float = 1f,
        custom: CustomWorldMat = CustomWorldMat.VINEYARD_TERRACOTTA_TILE,
        gableMat: CustomWorldMat = CustomWorldMat.MARKET_BRICK,
        includeGables: Boolean = true
    ) {
        val ox0 = x0 - overhang; val ox1 = x1 + overhang
        val oz0 = z0 - overhang; val oz1 = z1 + overhang
        if (ridgeAlongX) {
            val zm = (z0 + z1) * 0.5f
            val uSpan = (ox1 - ox0) * 0.42f
            val vSpan = sqrt((zm - oz0) * (zm - oz0) + (yRidge - yEave) * (yRidge - yEave)) * 0.48f
            // South slope
            addQuad(mat, ox0, yEave, oz1, ox1, yEave, oz1, ox1, yRidge, zm, ox0, yRidge, zm, 0f, 0f, uSpan, vSpan, r, g, b, custom, doubleSided = true)
            // North slope
            addQuad(mat, ox1, yEave, oz0, ox0, yEave, oz0, ox0, yRidge, zm, ox1, yRidge, zm, 0f, 0f, uSpan, vSpan, r * 0.90f, g * 0.90f, b * 0.90f, custom, doubleSided = true)
            // Ridge cap
            addBox(MatId.ROOF_TERRACOTTA, ox0 - 0.04f, yRidge - 0.08f, zm - 0.14f, ox1 + 0.04f, yRidge + 0.14f, zm + 0.14f, 0.92f, 0.86f, 0.82f, 0.6f, custom)
            if (includeGables) {
                addTri(MatId.WALL_BRICK, x0, yEave, z0, x0, yEave, z1, x0, yRidge, zm, 0f, 0f, 2f, 0f, 1f, 1.2f, 0.90f, 0.88f, 0.86f, gableMat, doubleSided = true)
                addTri(MatId.WALL_BRICK, x1, yEave, z1, x1, yEave, z0, x1, yRidge, zm, 0f, 0f, 2f, 0f, 1f, 1.2f, 0.94f, 0.92f, 0.90f, gableMat, doubleSided = true)
            }
        } else {
            val xm = (x0 + x1) * 0.5f
            val uSpan = (oz1 - oz0) * 0.42f
            val vSpan = sqrt((xm - ox0) * (xm - ox0) + (yRidge - yEave) * (yRidge - yEave)) * 0.48f
            // East slope
            addQuad(mat, ox1, yEave, oz1, ox1, yEave, oz0, xm, yRidge, oz0, xm, yRidge, oz1, 0f, 0f, uSpan, vSpan, r, g, b, custom, doubleSided = true)
            // West slope
            addQuad(mat, ox0, yEave, oz0, ox0, yEave, oz1, xm, yRidge, oz1, xm, yRidge, oz0, 0f, 0f, uSpan, vSpan, r * 0.90f, g * 0.90f, b * 0.90f, custom, doubleSided = true)
            // Ridge cap
            addBox(MatId.ROOF_TERRACOTTA, xm - 0.14f, yRidge - 0.08f, oz0 - 0.04f, xm + 0.14f, yRidge + 0.14f, oz1 + 0.04f, 0.92f, 0.86f, 0.82f, 0.6f, custom)
            if (includeGables) {
                addTri(MatId.WALL_BRICK, x0, yEave, z1, x1, yEave, z1, xm, yRidge, z1, 0f, 0f, 2f, 0f, 1f, 1.2f, 0.94f, 0.92f, 0.90f, gableMat, doubleSided = true)
                addTri(MatId.WALL_BRICK, x1, yEave, z0, x0, yEave, z0, xm, yRidge, z0, 0f, 0f, 2f, 0f, 1f, 1.2f, 0.88f, 0.86f, 0.84f, gableMat, doubleSided = true)
            }
        }
    }

    // =========================================================================
    // VICTORIAN BRICK FACTORY ARCHITECTURAL & INDUSTRIAL PROP HELPERS
    // =========================================================================

    fun addArchedFactoryWindowZ(cx: Float, yBot: Float, zFace: Float, halfW: Float, height: Float, outSign: Float) {
        val zOut = zFace + outSign * 0.06f
        val zDeep = zFace + outSign * 0.02f
        val yArch = yBot + height - halfW * 0.82f
        // Limestone sill & dripstone
        addBox(MatId.WALL_CREAM, cx - halfW - 0.12f, yBot - 0.10f, zFace - 0.08f, cx + halfW + 0.12f, yBot + 0.05f, zFace + outSign * 0.16f, 0.94f, 0.91f, 0.86f, 0.8f, CustomWorldMat.PALACE_LIMESTONE)
        // Dark glazed window pane
        addBox(MatId.ROOF_SLATE, cx - halfW + 0.06f, yBot + 0.05f, min(zDeep, zOut), cx + halfW - 0.06f, yArch + halfW * 0.55f, max(zDeep, zOut), 0.24f, 0.30f, 0.36f, 0.5f, CustomWorldMat.SMELTER_IRON)
        // Iron sash frame & industrial mullions
        addBox(MatId.ROOF_SLATE, cx - halfW, yBot + 0.04f, zFace, cx - halfW + 0.08f, yArch, zOut + outSign * 0.04f, 0.20f, 0.22f, 0.25f, 0.6f, CustomWorldMat.SMELTER_IRON)
        addBox(MatId.ROOF_SLATE, cx + halfW - 0.08f, yBot + 0.04f, zFace, cx + halfW, yArch, zOut + outSign * 0.04f, 0.20f, 0.22f, 0.25f, 0.6f, CustomWorldMat.SMELTER_IRON)
        addBox(MatId.ROOF_SLATE, cx - 0.03f, yBot + 0.05f, zOut, cx + 0.03f, yArch + halfW * 0.52f, zOut + outSign * 0.04f, 0.22f, 0.24f, 0.27f, 0.6f, CustomWorldMat.SMELTER_IRON)
        for (m in 1..2) {
            val my = yBot + (yArch - yBot) * (m / 3f)
            addBox(MatId.ROOF_SLATE, cx - halfW + 0.06f, my - 0.025f, zOut, cx + halfW - 0.06f, my + 0.025f, zOut + outSign * 0.04f, 0.22f, 0.24f, 0.27f, 0.6f, CustomWorldMat.SMELTER_IRON)
        }
        // Brick voussoir arch stones + limestone keystone
        val segs = 7
        for (i in 0 until segs) {
            val a = PI.toFloat() * (i + 0.5f) / segs
            val vx = cx - cos(a) * (halfW + 0.04f)
            val vy = yArch + sin(a) * (halfW * 0.85f)
            val isKey = (i == segs / 2)
            val cm = if (isKey) CustomWorldMat.PALACE_LIMESTONE else CustomWorldMat.MARKET_BRICK
            val vr = if (isKey) 0.96f else 0.88f
            val vg = if (isKey) 0.93f else 0.64f
            val vb = if (isKey) 0.86f else 0.54f
            addBox(MatId.WALL_BRICK, vx - 0.10f, vy - 0.09f, zFace - 0.04f, vx + 0.10f, vy + 0.10f, zOut + outSign * 0.09f, vr, vg, vb, 0.7f, cm)
        }
    }

    fun addArchedFactoryWindowX(xFace: Float, yBot: Float, cz: Float, halfW: Float, height: Float, outSign: Float) {
        val xOut = xFace + outSign * 0.06f
        val xDeep = xFace + outSign * 0.02f
        val yArch = yBot + height - halfW * 0.82f
        addBox(MatId.WALL_CREAM, xFace - 0.08f, yBot - 0.10f, cz - halfW - 0.12f, xFace + outSign * 0.16f, yBot + 0.05f, cz + halfW + 0.12f, 0.94f, 0.91f, 0.86f, 0.8f, CustomWorldMat.PALACE_LIMESTONE)
        addBox(MatId.ROOF_SLATE, min(xDeep, xOut), yBot + 0.05f, cz - halfW + 0.06f, max(xDeep, xOut), yArch + halfW * 0.55f, cz + halfW - 0.06f, 0.24f, 0.30f, 0.36f, 0.5f, CustomWorldMat.SMELTER_IRON)
        addBox(MatId.ROOF_SLATE, xFace, yBot + 0.04f, cz - halfW, xOut + outSign * 0.04f, yArch, cz - halfW + 0.08f, 0.20f, 0.22f, 0.25f, 0.6f, CustomWorldMat.SMELTER_IRON)
        addBox(MatId.ROOF_SLATE, xFace, yBot + 0.04f, cz + halfW - 0.08f, xOut + outSign * 0.04f, yArch, cz + halfW, 0.20f, 0.22f, 0.25f, 0.6f, CustomWorldMat.SMELTER_IRON)
        addBox(MatId.ROOF_SLATE, xOut, yBot + 0.05f, cz - 0.03f, xOut + outSign * 0.04f, yArch + halfW * 0.52f, cz + 0.03f, 0.22f, 0.24f, 0.27f, 0.6f, CustomWorldMat.SMELTER_IRON)
        for (m in 1..2) {
            val my = yBot + (yArch - yBot) * (m / 3f)
            addBox(MatId.ROOF_SLATE, xOut, my - 0.025f, cz - halfW + 0.06f, xOut + outSign * 0.04f, my + 0.025f, cz + halfW - 0.06f, 0.22f, 0.24f, 0.27f, 0.6f, CustomWorldMat.SMELTER_IRON)
        }
        val segs = 7
        for (i in 0 until segs) {
            val a = PI.toFloat() * (i + 0.5f) / segs
            val vz = cz - cos(a) * (halfW + 0.04f)
            val vy = yArch + sin(a) * (halfW * 0.85f)
            val isKey = (i == segs / 2)
            val cm = if (isKey) CustomWorldMat.PALACE_LIMESTONE else CustomWorldMat.MARKET_BRICK
            addBox(MatId.WALL_BRICK, xFace - 0.04f, vy - 0.09f, vz - 0.10f, xOut + outSign * 0.09f, vy + 0.10f, vz + 0.10f, if (isKey) 0.96f else 0.88f, if (isKey) 0.93f else 0.64f, if (isKey) 0.86f else 0.54f, 0.7f, cm)
        }
    }

    /**
     * Builds a deeply recessed vaulted Hoffmann Kiln arched firing chamber facing +Z at `(cx, y0, zFace)`.
     * Features a blackened firebrick chamber interior, live animated incandescent ember bed
     * (`SMELTER_MOLTEN`), cast-iron grate bars, red brick voussoir arch + limestone keystone,
     * and heavy cast-iron damper frame — ready for live 3D volumetric fire & embers in `SmelterFireRenderer`!
     */
    fun addKilnArchFirebox(cx: Float, y0: Float, zFace: Float, halfW: Float = 1.05f, archH: Float = 2.05f) {
        val recessDepth = 1.25f
        val zBack = zFace - recessDepth
        val ySpring = y0 + archH * 0.56f
        val archR = halfW * 0.94f

        // Heavy stone hearth apron extending forward in front of the firing chamber
        addBox(MatId.STONE_LIGHT, cx - halfW - 0.55f, y0 - 0.04f, zBack - 0.10f, cx + halfW + 0.55f, y0 + 0.18f, zFace + 1.15f, 0.74f, 0.70f, 0.66f, 0.45f, CustomWorldMat.FORTRESS_ASHLAR)

        // Deeply recessed blackened firebrick side jambs & back wall (creates genuine 3D dark depth behind flames!)
        addBox(MatId.WALL_BRICK, cx - halfW - 0.42f, y0 + 0.14f, zBack - 0.10f, cx - halfW + 0.06f, y0 + archH + 0.36f, zFace + 0.16f, 0.42f, 0.34f, 0.30f, 0.55f, CustomWorldMat.SMELTER_BRICK)
        addBox(MatId.WALL_BRICK, cx + halfW - 0.06f, y0 + 0.14f, zBack - 0.10f, cx + halfW + 0.42f, y0 + archH + 0.36f, zFace + 0.16f, 0.42f, 0.34f, 0.30f, 0.55f, CustomWorldMat.SMELTER_BRICK)
        addBox(MatId.WALL_BRICK, cx - halfW, y0 + 0.16f, zBack - 0.14f, cx + halfW, y0 + archH + 0.12f, zBack + 0.10f, 0.24f, 0.16f, 0.14f, 0.6f, CustomWorldMat.SMELTER_BRICK)

        // Vaulted dark firebrick ceiling hood above the firing arch
        val archSegs = 9
        for (i in 0 until archSegs) {
            val a = PI.toFloat() * (i + 0.5f) / archSegs
            val vx = cx - cos(a) * (archR + 0.14f)
            val vy = ySpring + sin(a) * (archR * 0.92f)
            val isKey = (i == archSegs / 2)
            addBox(
                MatId.WALL_BRICK,
                vx - 0.20f, vy - 0.14f, zBack,
                vx + 0.20f, vy + 0.22f, zFace + 0.26f,
                if (isKey) 0.94f else 0.78f,
                if (isKey) 0.90f else 0.52f,
                if (isKey) 0.82f else 0.42f,
                0.65f,
                if (isKey) CustomWorldMat.PALACE_LIMESTONE else CustomWorldMat.MARKET_BRICK
            )
        }

        // Animated glowing incandescent coal & red-hot fired brick bed inside the chamber!
        addBox(MatId.WALL_BRICK, cx - halfW + 0.10f, y0 + 0.18f, zBack + 0.08f, cx + halfW - 0.10f, y0 + 0.42f, zFace + 0.02f, 1.0f, 0.88f, 0.62f, 0.6f, CustomWorldMat.SMELTER_MOLTEN)
        // Stacked glowing bricks being fired deep inside the kiln vault
        addBox(MatId.WALL_BRICK, cx - halfW + 0.22f, y0 + 0.40f, zBack + 0.12f, cx + halfW - 0.22f, y0 + 1.12f, zBack + 0.54f, 1.0f, 0.74f, 0.44f, 0.75f, CustomWorldMat.SMELTER_MOLTEN)

        // Heavy cast-iron arched damper frame & low vertical ash-grate bars
        addBox(MatId.ROOF_SLATE, cx - halfW - 0.04f, y0 + 0.18f, zFace + 0.14f, cx - halfW + 0.10f, ySpring + 0.10f, zFace + 0.30f, 0.22f, 0.22f, 0.25f, 0.6f, CustomWorldMat.SMELTER_IRON)
        addBox(MatId.ROOF_SLATE, cx + halfW - 0.10f, y0 + 0.18f, zFace + 0.14f, cx + halfW + 0.04f, ySpring + 0.10f, zFace + 0.30f, 0.22f, 0.22f, 0.25f, 0.6f, CustomWorldMat.SMELTER_IRON)
        // Low horizontal stoking sill & 4 short cast-iron grate bars (leaves full center open for live billowing flames!)
        addBox(MatId.ROOF_SLATE, cx - halfW, y0 + 0.18f, zFace + 0.16f, cx + halfW, y0 + 0.32f, zFace + 0.32f, 0.24f, 0.24f, 0.27f, 0.6f, CustomWorldMat.SMELTER_IRON)
        for (gIdx in -2..2) {
            val gx = cx + gIdx * (halfW * 0.36f)
            addBox(MatId.ROOF_SLATE, gx - 0.03f, y0 + 0.26f, zFace + 0.18f, gx + 0.03f, y0 + 0.56f, zFace + 0.26f, 0.26f, 0.25f, 0.28f, 0.6f, CustomWorldMat.SMELTER_IRON)
        }
        // Forged iron soot-hood deflector & sliding overhead kiln damper plate
        addBox(MatId.ROOF_SLATE, cx - halfW - 0.18f, y0 + archH + 0.22f, zFace + 0.14f, cx + halfW + 0.18f, y0 + archH + 0.38f, zFace + 0.44f, 0.22f, 0.23f, 0.26f, 0.6f, CustomWorldMat.SMELTER_IRON)
    }

    /**
     * Adds a hyper-detailed banded pallet of stacked red terracotta bricks, dark clinker bricks,
     * or buff sun-dried clay bricks with individual brick courses & oak pallet runners!
     */
    fun addBrickStack(
        cx: Float, cz: Float,
        width: Float = 1.65f, depth: Float = 1.25f, courses: Int = 5,
        rawClay: Boolean = false,
        clinker: Boolean = false
    ) {
        val y0 = gy(cx, cz)
        val hw = width * 0.5f; val hd = depth * 0.5f
        addShadowBlob(cx, cz, hw + 0.55f, hd + 0.55f, 0.36f, 10)

        // Oak shipping pallet base (3 runners + 5 deck slats)
        for (rx in floatArrayOf(-hw * 0.78f, 0f, hw * 0.78f)) {
            addBox(MatId.TIMBER_DARK, cx + rx - 0.07f, y0, cz - hd, cx + rx + 0.07f, y0 + 0.12f, cz + hd, 0.78f, 0.68f, 0.56f, 0.6f)
        }
        for (s in 0 until 5) {
            val sz = cz - hd + 0.10f + s * ((depth - 0.20f) / 4f)
            addBox(MatId.TIMBER_BARN, cx - hw, y0 + 0.12f, sz - 0.08f, cx + hw, y0 + 0.18f, sz + 0.08f, 0.86f, 0.76f, 0.62f, 0.6f)
        }

        // Stacked courses of crisp terracotta / clinker / sun-dried clay bricks
        val courseH = 0.22f
        val baseCustom = when {
            rawClay -> CustomWorldMat.STABLE_SAND
            clinker -> CustomWorldMat.SMELTER_BRICK
            else -> CustomWorldMat.MARKET_BRICK
        }
        for (c in 0 until courses) {
            val cy0 = y0 + 0.18f + c * courseH
            val cy1 = cy0 + courseH - 0.025f
            val inset = if (c == courses - 1) 0.10f else (c % 2) * 0.03f
            val cw = hw - 0.06f - inset
            val cd = hd - 0.06f - inset * 0.6f
            val shade = 0.90f + ((c * 17) % 5) * 0.03f
            val br = when {
                rawClay -> 0.80f * shade
                clinker -> 0.66f * shade
                else -> 1.02f * shade
            }
            val bg = when {
                rawClay -> 0.66f * shade
                clinker -> 0.44f * shade
                else -> 0.64f * shade
            }
            val bb = when {
                rawClay -> 0.50f * shade
                clinker -> 0.36f * shade
                else -> 0.48f * shade
            }
            // Split each course into 2 distinct sub-packs with a crisp air-flue gap so it reads unmistakably as brick stacks!
            if (c % 2 == 0) {
                addBox(MatId.WALL_BRICK, cx - cw, cy0, cz - cd, cx - 0.04f, cy1, cz + cd, br, bg, bb, 0.95f, baseCustom)
                addBox(MatId.WALL_BRICK, cx + 0.04f, cy0, cz - cd, cx + cw, cy1, cz + cd, br * 0.96f, bg * 0.95f, bb * 0.95f, 0.95f, baseCustom)
            } else {
                addBox(MatId.WALL_BRICK, cx - cw, cy0, cz - cd, cx + cw, cy1, cz - 0.04f, br * 0.98f, bg * 0.96f, bb * 0.96f, 0.95f, baseCustom)
                addBox(MatId.WALL_BRICK, cx - cw, cy0, cz + 0.04f, cx + cw, cy1, cz + cd, br * 0.94f, bg * 0.93f, bb * 0.92f, 0.95f, baseCustom)
            }
        }
        // Forged iron strapping bands wrapping finished fired brick packs
        if (!rawClay) {
            val topY = y0 + 0.18f + courses * courseH
            for (sx in floatArrayOf(-hw * 0.46f, hw * 0.46f)) {
                addBox(MatId.ROOF_SLATE, cx + sx - 0.03f, y0 + 0.16f, cz - hd + 0.04f, cx + sx + 0.03f, topY + 0.02f, cz + hd - 0.04f, 0.24f, 0.25f, 0.28f, 0.8f, CustomWorldMat.SMELTER_IRON)
            }
        }
    }

    /**
     * Adds an open-sided Victorian "Hack" Green-Brick Drying Shed with timber bays,
     * terracotta-tile pitched roof, and 4 slatted shelves lined with sun-drying clay bricks!
     */
    fun addBrickDryingShed(cx: Float, cz: Float, lengthX: Float = 8.4f, widthZ: Float = 3.2f) {
        val y0 = gy(cx, cz)
        val hx = lengthX * 0.5f; val hz = widthZ * 0.5f
        addShadowBlob(cx, cz, hx + 0.85f, hz + 0.85f, 0.40f, 12)

        // Compacted sand drying pad underneath
        addTerrainPatch(MatId.DIRT_ROAD, cx - hx - 0.35f, cz - hz - 0.35f, cx + hx + 0.35f, cz + hz + 0.35f, lift = 0.05f, nx = 4, nz = 2, uvScale = 0.35f, r = 0.90f, g = 0.84f, b = 0.74f, custom = CustomWorldMat.STABLE_SAND)

        val bays = 4
        val postH = 2.75f
        for (i in 0..bays) {
            val px = cx - hx + i * (lengthX / bays)
            for (sz in floatArrayOf(-hz + 0.18f, hz - 0.18f)) {
                val py = gy(px, cz + sz)
                // Brick pier footing
                addBox(MatId.WALL_BRICK, px - 0.20f, py - 0.10f, cz + sz - 0.20f, px + 0.20f, py + 0.36f, cz + sz + 0.20f, 0.90f, 0.68f, 0.58f, 0.7f, CustomWorldMat.MARKET_BRICK)
                // Oak timber post
                addBox(MatId.TIMBER_DARK, px - 0.11f, py + 0.34f, cz + sz - 0.11f, px + 0.11f, y0 + postH, cz + sz + 0.11f, 0.76f, 0.64f, 0.52f, 0.6f)
                // Diagonal knee braces
                if (i < bays) {
                    addBeam(MatId.TIMBER_DARK, px + 0.05f, y0 + postH - 0.65f, cz + sz, px + 0.65f, y0 + postH - 0.08f, cz + sz, 0.055f, 0.74f, 0.62f, 0.50f)
                }
            }
            // Cross tie-beam & king-post truss
            addBox(MatId.TIMBER_DARK, px - 0.09f, y0 + postH - 0.14f, cz - hz, px + 0.09f, y0 + postH + 0.06f, cz + hz, 0.74f, 0.62f, 0.50f, 0.6f)
            addBox(MatId.TIMBER_DARK, px - 0.07f, y0 + postH + 0.04f, cz - 0.07f, px + 0.07f, y0 + postH + 1.05f, cz + 0.07f, 0.74f, 0.62f, 0.50f, 0.6f)
        }
        // Top eaves beams
        for (sz in floatArrayOf(-hz + 0.18f, hz - 0.18f)) {
            addBox(MatId.TIMBER_DARK, cx - hx - 0.15f, y0 + postH - 0.10f, cz + sz - 0.10f, cx + hx + 0.15f, y0 + postH + 0.08f, cz + sz + 0.10f, 0.76f, 0.64f, 0.52f, 0.6f)
        }

        // 4 tiers of slatted oak drying shelves packed with rows of sun-drying buff clay bricks!
        for (tier in 0 until 4) {
            val sy = y0 + 0.44f + tier * 0.52f
            for (rowZ in floatArrayOf(-0.62f, 0.62f)) {
                // Wooden drying plank
                addBox(MatId.TIMBER_BARN, cx - hx + 0.24f, sy - 0.04f, cz + rowZ - 0.36f, cx + hx - 0.24f, sy + 0.03f, cz + rowZ + 0.36f, 0.88f, 0.78f, 0.64f, 0.6f)
                // Rows of individual molded raw clay bricks spaced to catch the breeze
                val brickPacks = 6
                val packSpan = (lengthX - 0.90f) / brickPacks
                for (p in 0 until brickPacks) {
                    val bx = cx - hx + 0.45f + (p + 0.5f) * packSpan
                    val dryTint = 0.86f + ((p + tier) % 3) * 0.05f
                    addBox(
                        MatId.WALL_BRICK,
                        bx - packSpan * 0.38f, sy + 0.03f, cz + rowZ - 0.28f,
                        bx + packSpan * 0.38f, sy + 0.27f, cz + rowZ + 0.28f,
                        0.84f * dryTint, 0.66f * dryTint, 0.50f * dryTint,
                        1.1f, CustomWorldMat.STABLE_SAND
                    )
                }
            }
        }

        // Pitched terracotta-tile shelter roof (open gables for cross-ventilation!)
        addPitchedRoof(
            MatId.ROOF_TERRACOTTA,
            cx - hx, cx + hx, cz - hz, cz + hz,
            yEave = y0 + postH + 0.04f,
            yRidge = y0 + postH + 1.18f,
            ridgeAlongX = true,
            overhang = 0.46f,
            r = 0.98f, g = 0.92f, b = 0.88f,
            custom = CustomWorldMat.VINEYARD_TERRACOTTA_TILE,
            includeGables = false
        )
    }

    /** Adds a Victorian wooden brick-crowding wheelbarrow loaded with fresh bricks. */
    fun addBrickWheelbarrow(cx: Float, cz: Float, yawRad: Float, rawClay: Boolean = false) {
        val y0 = gy(cx, cz)
        val c = cos(yawRad); val s = sin(yawRad)
        fun tx(lx: Float, lz: Float) = cx + lx * c - lz * s
        fun tz(lx: Float, lz: Float) = cz + lx * s + lz * c
        addShadowBlob(cx, cz, 1.05f, 0.72f, 0.30f, 8)

        // Two long oak frame shafts & handles
        for (side in floatArrayOf(-0.30f, 0.30f)) {
            addBeam(MatId.TIMBER_DARK, tx(-0.92f, side), y0 + 0.56f, tz(-0.92f, side), tx(0.76f, side * 0.55f), y0 + 0.34f, tz(0.76f, side * 0.55f), 0.045f, 0.80f, 0.66f, 0.52f)
            // Rear resting legs
            addBeam(MatId.TIMBER_DARK, tx(-0.42f, side), y0 + 0.46f, tz(-0.42f, side), tx(-0.46f, side), y0 + 0.02f, tz(-0.46f, side), 0.038f, 0.74f, 0.60f, 0.46f)
        }
        // Front iron-rimmed wheel (octagonal rim + hub)
        val wx = tx(0.78f, 0f); val wz = tz(0.78f, 0f)
        addCylinder(MatId.ROOF_SLATE, wx, y0 + 0.24f, wz, 0.28f, 0.28f, 0.10f, 10, 0.24f, 0.25f, 0.28f, CustomWorldMat.SMELTER_IRON, capTop = true, capBot = true)
        // Slatted deck + backrest + brick load
        addBox(MatId.TIMBER_BARN, cx - 0.46f, y0 + 0.46f, cz - 0.36f, cx + 0.46f, y0 + 0.54f, cz + 0.36f, 0.86f, 0.74f, 0.60f, 0.7f)
        val cm = if (rawClay) CustomWorldMat.STABLE_SAND else CustomWorldMat.MARKET_BRICK
        addBox(MatId.WALL_BRICK, cx - 0.36f, y0 + 0.54f, cz - 0.28f, cx + 0.36f, y0 + 0.96f, cz + 0.28f, if (rawClay) 0.82f else 1.0f, if (rawClay) 0.66f else 0.62f, if (rawClay) 0.50f else 0.48f, 1.0f, cm)
    }

    /** Adds a narrow-gauge steel kiln railcar loaded with stacked bricks along an X-axis tramway. */
    fun addKilnRailcar(cx: Float, cz: Float, fired: Boolean = true) {
        val y0 = gy(cx, cz) + 0.10f
        addShadowBlob(cx, cz, 1.35f, 0.92f, 0.36f, 10)
        // 4 flanged cast-iron tram wheels + axles
        for (wx in floatArrayOf(-0.68f, 0.68f)) {
            addBeam(MatId.ROOF_SLATE, cx + wx, y0 + 0.24f, cz - 0.58f, cx + wx, y0 + 0.24f, cz + 0.58f, 0.045f, 0.26f, 0.27f, 0.30f, CustomWorldMat.SMELTER_IRON)
            for (wz in floatArrayOf(-0.54f, 0.54f)) {
                addBox(MatId.ROOF_SLATE, cx + wx - 0.22f, y0 + 0.02f, cz + wz - 0.06f, cx + wx + 0.22f, y0 + 0.46f, cz + wz + 0.06f, 0.24f, 0.25f, 0.29f, 0.7f, CustomWorldMat.SMELTER_IRON)
            }
        }
        // Riveted iron flatcar chassis + timber deck + push rails
        addBox(MatId.ROOF_SLATE, cx - 1.12f, y0 + 0.38f, cz - 0.66f, cx + 1.12f, y0 + 0.52f, cz + 0.66f, 0.28f, 0.30f, 0.34f, 0.6f, CustomWorldMat.SMELTER_IRON)
        addBox(MatId.TIMBER_DARK, cx - 1.04f, y0 + 0.52f, cz - 0.60f, cx + 1.04f, y0 + 0.60f, cz + 0.60f, 0.78f, 0.66f, 0.52f, 0.6f)
        // End iron push-handle hoops
        for (ex in floatArrayOf(-1.04f, 1.04f)) {
            for (ez in floatArrayOf(-0.48f, 0.48f)) {
                addBeam(MatId.ROOF_SLATE, cx + ex, y0 + 0.56f, cz + ez, cx + ex, y0 + 1.38f, cz + ez, 0.032f, 0.26f, 0.27f, 0.30f, CustomWorldMat.SMELTER_IRON)
            }
            addBeam(MatId.ROOF_SLATE, cx + ex, y0 + 1.36f, cz - 0.48f, cx + ex, y0 + 1.36f, cz + 0.48f, 0.032f, 0.26f, 0.27f, 0.30f, CustomWorldMat.SMELTER_IRON)
        }
        // Stacked brick cargo on the railcar
        val cm = if (fired) CustomWorldMat.MARKET_BRICK else CustomWorldMat.STABLE_SAND
        val br = if (fired) 1.02f else 0.82f
        val bg = if (fired) 0.64f else 0.66f
        val bb = if (fired) 0.48f else 0.50f
        for (c in 0 until 4) {
            val cy = y0 + 0.60f + c * 0.22f
            addBox(MatId.WALL_BRICK, cx - 0.86f, cy, cz - 0.48f, cx + 0.86f, cy + 0.19f, cz + 0.48f, br * (0.94f + (c % 2) * 0.06f), bg * (0.94f + (c % 2) * 0.06f), bb * (0.94f + (c % 2) * 0.06f), 0.95f, cm)
        }
    }

    /** Adds a heavy 4-wheeled Victorian Brick Dray Wagon loaded with banded red terracotta bricks. */
    fun addHeavyBrickCart(cx: Float, cz: Float) {
        val y0 = gy(cx, cz)
        addShadowBlob(cx, cz, 2.65f, 1.48f, 0.42f, 12)

        // 4 large iron-rimmed spoked oak wheels (aligned along X travel direction)
        for (wx in floatArrayOf(-1.26f, 1.26f)) {
            val rad = if (wx > 0f) 0.62f else 0.52f
            addBeam(MatId.ROOF_SLATE, cx + wx, y0 + rad, cz - 0.98f, cx + wx, y0 + rad, cz + 0.98f, 0.06f, 0.24f, 0.25f, 0.28f, CustomWorldMat.SMELTER_IRON)
            for (wz in floatArrayOf(-0.96f, 0.96f)) {
                // Wheel hub
                addBox(MatId.TIMBER_DARK, cx + wx - 0.12f, y0 + rad - 0.12f, cz + wz - 0.10f, cx + wx + 0.12f, y0 + rad + 0.12f, cz + wz + 0.10f, 0.72f, 0.58f, 0.44f, 0.8f)
                // Octagonal wooden rim + iron tire + 8 spokes
                val segs = 10
                for (k in 0 until segs) {
                    val a0 = TWO_PI * k / segs
                    val a1 = TWO_PI * (k + 1) / segs
                    val rx0 = cx + wx + cos(a0) * rad; val ry0 = y0 + rad + sin(a0) * rad
                    val rx1 = cx + wx + cos(a1) * rad; val ry1 = y0 + rad + sin(a1) * rad
                    addBeam(MatId.ROOF_SLATE, rx0, ry0, cz + wz, rx1, ry1, cz + wz, 0.055f, 0.26f, 0.25f, 0.24f, CustomWorldMat.SMELTER_IRON)
                    if (k % 2 == 0) {
                        addBeam(MatId.TIMBER_DARK, cx + wx, y0 + rad, cz + wz, rx0, ry0, cz + wz, 0.032f, 0.78f, 0.64f, 0.48f)
                    }
                }
            }
        }

        // Heavy oak flatbed chassis & low sideboards
        addBox(MatId.TIMBER_DARK, cx - 2.05f, y0 + 0.96f, cz - 0.88f, cx + 2.05f, y0 + 1.14f, cz + 0.88f, 0.78f, 0.66f, 0.52f, 0.55f)
        for (sz in floatArrayOf(-0.84f, 0.84f)) {
            addBox(MatId.TIMBER_BARN, cx - 2.00f, y0 + 1.14f, cz + sz - 0.05f, cx + 2.00f, y0 + 1.44f, cz + sz + 0.05f, 0.82f, 0.70f, 0.56f, 0.6f)
        }
        // Front driver's bench & brass lantern + twin hitch shafts pointing west (-X) toward the Dispatch Gate!
        addBox(MatId.TIMBER_DARK, cx - 2.10f, y0 + 1.42f, cz - 0.82f, cx - 1.56f, y0 + 1.58f, cz + 0.82f, 0.72f, 0.58f, 0.44f, 0.7f)
        addBox(MatId.WALL_CREAM, cx - 2.06f, y0 + 1.58f, cz + 0.76f, cx - 1.92f, y0 + 1.84f, cz + 0.90f, 1.0f, 0.86f, 0.42f, 0.8f, CustomWorldMat.PALACE_GOLD)
        for (hz in floatArrayOf(-0.46f, 0.46f)) {
            addBeam(MatId.TIMBER_DARK, cx - 2.02f, y0 + 0.96f, cz + hz, cx - 3.65f, y0 + 0.72f, cz + hz * 0.82f, 0.052f, 0.76f, 0.64f, 0.50f)
        }

        // Tall stacked load of freshly fired red terracotta bricks bound with iron chains
        for (pack in 0 until 2) {
            val px = cx - 0.48f + pack * 1.44f
            for (c in 0 until 4) {
                val cy = y0 + 1.14f + c * 0.23f
                addBox(MatId.WALL_BRICK, px - 0.62f, cy, cz - 0.68f, px + 0.62f, cy + 0.20f, cz + 0.68f, 1.02f - c * 0.02f, 0.64f - c * 0.01f, 0.48f, 0.95f, CustomWorldMat.MARKET_BRICK)
            }
            addBox(MatId.ROOF_SLATE, px - 0.03f, y0 + 1.12f, cz - 0.72f, px + 0.03f, y0 + 2.08f, cz + 0.72f, 0.24f, 0.25f, 0.28f, 0.8f, CustomWorldMat.SMELTER_IRON)
        }
    }

    /** Adds a timber-cribbed raw material bunker (wet clay, tempering sand, or glossy coal). */
    fun addRawMaterialBunker(
        cx: Float, cz: Float,
        halfW: Float, halfD: Float,
        wallH: Float,
        heapMat: CustomWorldMat,
        r: Float, g: Float, b: Float
    ) {
        val y0 = gy(cx, cz)
        addShadowBlob(cx, cz, halfW + 0.55f, halfD + 0.55f, 0.34f, 10)
        // Heavy oak timber cribbing walls on North, West, East (open South for shoveling!)
        addBox(MatId.TIMBER_DARK, cx - halfW, y0 - 0.05f, cz - halfD, cx + halfW, y0 + wallH, cz - halfD + 0.20f, 0.74f, 0.62f, 0.50f, 0.55f)
        addBox(MatId.TIMBER_DARK, cx - halfW, y0 - 0.05f, cz - halfD, cx - halfW + 0.20f, y0 + wallH, cz + halfD, 0.72f, 0.60f, 0.48f, 0.55f)
        addBox(MatId.TIMBER_DARK, cx + halfW - 0.20f, y0 - 0.05f, cz - halfD, cx + halfW, y0 + wallH, cz + halfD, 0.72f, 0.60f, 0.48f, 0.55f)
        // Corner vertical oak posts
        for (px in floatArrayOf(-halfW + 0.10f, halfW - 0.10f)) {
            for (pz in floatArrayOf(-halfD + 0.10f, halfD - 0.10f)) {
                addBox(MatId.TIMBER_DARK, cx + px - 0.14f, y0 - 0.06f, cz + pz - 0.14f, cx + px + 0.14f, y0 + wallH + 0.26f, cz + pz + 0.14f, 0.68f, 0.56f, 0.44f, 0.7f)
            }
        }
        // Sculpted mounded raw material heap inside
        addSphere(MatId.DIRT_ROAD, cx, y0 + 0.12f, cz - 0.14f, halfW * 0.88f, wallH * 0.92f, halfD * 0.86f, 5, 10, r, g, b, heapMat)
        addSphere(MatId.DIRT_ROAD, cx - halfW * 0.32f, y0 + 0.08f, cz + halfD * 0.22f, halfW * 0.46f, wallH * 0.56f, halfD * 0.52f, 4, 8, r * 0.94f, g * 0.94f, b * 0.94f, heapMat)
        addSphere(MatId.DIRT_ROAD, cx + halfW * 0.30f, y0 + 0.06f, cz + halfD * 0.26f, halfW * 0.42f, wallH * 0.50f, halfD * 0.48f, 4, 8, r * 0.90f, g * 0.90f, b * 0.90f, heapMat)
    }

    fun buildRaw(): Triple<List<WorldMatChunk>, FloatArray, FloatArray> {
        for (bk in buckets) {
            if (bk.idxCount > 0) finishedChunks.add(toChunk(bk))
        }
        return Triple(
            finishedChunks,
            shadowArr.copyOf(shadowSize),
            waterArr.copyOf(waterSize)
        )
    }

    fun build(): WorldBrickFactoryData {
        val (chunks, shadows, water) = buildRaw()
        return WorldBrickFactoryData(chunks, shadows, water)
    }
}
