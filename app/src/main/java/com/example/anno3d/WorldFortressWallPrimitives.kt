package com.example.anno3d

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Low-level high-precision 3D masonry & ironwork mesh primitives for [WorldFortressWallBuilder].
 *
 * Supports both base [MatId] and bespoke photorealistic [CustomWorldMat] PBR materials
 * (e.g., `FORTRESS_ASHLAR`, `FORTRESS_PLINTH`, `MARKET_COBBLESTONE`, `SMELTER_IRON`,
 * `SMELTER_MOLTEN`, `PALACE_GOLD`, `PALACE_MANSARD`) with strict right-handed CCW winding,
 * true sloped face normals, vertical ambient occlusion shading, and continuous world-space UV tiling.
 */
internal class WallMeshBuilder {

    companion object {
        private const val VERTEX_FLOATS = WorldSettlementBuilder.VERTEX_FLOATS
        private const val TWO_PI = (PI * 2.0).toFloat()
        private const val FLUSH_VERT_LIMIT = 24000
        private val SRGB_TO_LIN_LUT = FloatArray(257) { i -> (i / 256f).pow(2.2f) }

        fun lin(c: Float): Float {
            if (c <= 0f) return 0f
            if (c >= 1f) return 1f
            val f = c * 256f
            val i = f.toInt()
            val v0 = SRGB_TO_LIN_LUT[i]
            return v0 + (SRGB_TO_LIN_LUT[i + 1] - v0) * (f - i)
        }

        fun terrainY(x: Float, z: Float): Float = WorldGeography.renderedTerrainY(x, z)
    }

    private data class MatKey(
        val mat: MatId,
        val customMat: CustomWorldMat = CustomWorldMat.NONE
    )

    private class Bucket {
        var verts = FloatArray(512 * VERTEX_FLOATS)
        var vertCount = 0
        var indices = ShortArray(1024)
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

    private val chunks = ArrayList<WorldMatChunk>(96)
    private val buckets = LinkedHashMap<MatKey, Bucket>()
    private var shadowData = FloatArray(4096)
    private var shadowSize = 0

    private fun bucketFor(mat: MatId, customMat: CustomWorldMat = CustomWorldMat.NONE, addV: Int = 24): Bucket {
        val key = MatKey(mat, customMat)
        val cur = buckets[key]
        if (cur != null && cur.vertCount + addV >= FLUSH_VERT_LIMIT) {
            flushChunk()
        }
        return buckets.getOrPut(key) { Bucket() }
    }

    fun flushChunk() {
        for ((key, bk) in buckets) {
            if (bk.vertCount == 0 || bk.idxCount == 0) continue
            val vArr = bk.verts.copyOf(bk.vertCount * VERTEX_FLOATS)
            val iArr = bk.indices.copyOf(bk.idxCount)
            var minX = Float.POSITIVE_INFINITY; var maxX = Float.NEGATIVE_INFINITY
            var minY = Float.POSITIVE_INFINITY; var maxY = Float.NEGATIVE_INFINITY
            var minZ = Float.POSITIVE_INFINITY; var maxZ = Float.NEGATIVE_INFINITY
            var o = 0
            while (o < vArr.size) {
                val vx = vArr[o]; val vy = vArr[o + 1]; val vz = vArr[o + 2]
                if (vx < minX) minX = vx; if (vx > maxX) maxX = vx
                if (vy < minY) minY = vy; if (vy > maxY) maxY = vy
                if (vz < minZ) minZ = vz; if (vz > maxZ) maxZ = vz
                o += VERTEX_FLOATS
            }
            val cx = (minX + maxX) * 0.5f
            val cy = (minY + maxY) * 0.5f
            val cz = (minZ + maxZ) * 0.5f
            val hx = (maxX - minX) * 0.5f
            val hy = (maxY - minY) * 0.5f
            val hz = (maxZ - minZ) * 0.5f
            val rad = sqrt(hx * hx + hy * hy + hz * hz) + 0.5f
            chunks.add(WorldMatChunk(key.mat, vArr, iArr, cx, cy, cz, rad, key.customMat))
        }
        buckets.clear()
    }

    fun build(): WorldFortressWallData {
        flushChunk()
        return WorldFortressWallData(chunks, shadowData.copyOf(shadowSize))
    }

    fun addGroundShadow(cx: Float, cz: Float, rx: Float, rz: Float, rotY: Float) {
        val need = shadowSize + 30
        if (need > shadowData.size) {
            var next = shadowData.size * 2
            while (next < need) next *= 2
            shadowData = shadowData.copyOf(next)
        }
        val c = cos(rotY); val s = sin(rotY)
        fun sx(lx: Float, lz: Float) = cx + lx * c - lz * s
        fun sz(lx: Float, lz: Float) = cz + lx * s + lz * c
        val x0 = sx(-rx, -rz); val z0 = sz(-rx, -rz); val y0 = terrainY(x0, z0) + 0.055f
        val x1 = sx(rx, -rz);  val z1 = sz(rx, -rz);  val y1 = terrainY(x1, z1) + 0.055f
        val x2 = sx(rx, rz);   val z2 = sz(rx, rz);   val y2 = terrainY(x2, z2) + 0.055f
        val x3 = sx(-rx, rz);  val z3 = sz(-rx, rz);  val y3 = terrainY(x3, z3) + 0.055f
        fun push(px: Float, py: Float, pz: Float, u: Float, v: Float) {
            shadowData[shadowSize++] = px
            shadowData[shadowSize++] = py
            shadowData[shadowSize++] = pz
            shadowData[shadowSize++] = u
            shadowData[shadowSize++] = v
        }
        push(x0, y0, z0, -1f, -1f)
        push(x1, y1, z1, 1f, -1f)
        push(x2, y2, z2, 1f, 1f)
        push(x0, y0, z0, -1f, -1f)
        push(x2, y2, z2, 1f, 1f)
        push(x3, y3, z3, -1f, 1f)
    }

    /**
     * Rotated rectangular box with optional bottom face (for overhanging corbels/lintels/cornices)
     * and vertical AO gradient (`botAo` -> `topAo`) for crisp stone contact depth.
     */
    fun addRotBox(
        mat: MatId,
        cx: Float, y0: Float, cz: Float,
        w: Float, h: Float, d: Float,
        rotY: Float,
        r: Float = 1f, g: Float = 1f, b: Float = 1f,
        uvScale: Float = 0.28f,
        customMat: CustomWorldMat = CustomWorldMat.NONE,
        includeBottom: Boolean = false,
        botAo: Float = 0.90f,
        topAo: Float = 1.02f
    ) {
        val addV = if (includeBottom) 24 else 20
        val addI = if (includeBottom) 36 else 30
        val target = bucketFor(mat, customMat, addV)
        target.ensure(addV, addI)
        val lr = lin(r); val lg = lin(g); val lb = lin(b)
        val hw = w * 0.5f; val hd = d * 0.5f
        val y1 = y0 + h
        val c = cos(rotY); val s = sin(rotY)
        fun wx(lx: Float, lz: Float) = cx + lx * c - lz * s
        fun wz(lx: Float, lz: Float) = cz + lx * s + lz * c

        fun vQuad(
            ax: Float, ay: Float, az: Float,
            bx: Float, by: Float, bz: Float,
            cxp: Float, cyp: Float, czp: Float,
            dx: Float, dy: Float, dz: Float,
            nx: Float, ny: Float, nz: Float,
            uw: Float, vh: Float,
            shade: Float,
            sb: Float, st: Float
        ) {
            val br = lr * shade * sb; val bg = lg * shade * sb; val bb = lb * shade * sb
            val tr = lr * shade * st; val tg = lg * shade * st; val tb = lb * shade * st
            val i0 = target.pushVert(ax, ay, az, nx, ny, nz, 0f, 0f, br, bg, bb)
            val i1 = target.pushVert(bx, by, bz, nx, ny, nz, uw, 0f, br, bg, bb)
            val i2 = target.pushVert(cxp, cyp, czp, nx, ny, nz, uw, vh, tr, tg, tb)
            val i3 = target.pushVert(dx, dy, dz, nx, ny, nz, 0f, vh, tr, tg, tb)
            target.pushTri(i0, i1, i2)
            target.pushTri(i0, i2, i3)
        }

        val p0x = wx(-hw, -hd); val p0z = wz(-hw, -hd)
        val p1x = wx(hw, -hd);  val p1z = wz(hw, -hd)
        val p2x = wx(hw, hd);   val p2z = wz(hw, hd)
        val p3x = wx(-hw, hd);  val p3z = wz(-hw, hd)

        vQuad(p3x, y0, p3z, p2x, y0, p2z, p2x, y1, p2z, p3x, y1, p3z, -s, 0f, c, w * uvScale, h * uvScale, 0.96f, botAo, topAo)
        vQuad(p1x, y0, p1z, p0x, y0, p0z, p0x, y1, p0z, p1x, y1, p1z, s, 0f, -c, w * uvScale, h * uvScale, 0.90f, botAo, topAo)
        vQuad(p2x, y0, p2z, p1x, y0, p1z, p1x, y1, p1z, p2x, y1, p2z, c, 0f, s, d * uvScale, h * uvScale, 0.93f, botAo, topAo)
        vQuad(p0x, y0, p0z, p3x, y0, p3z, p3x, y1, p3z, p0x, y1, p0z, -c, 0f, -s, d * uvScale, h * uvScale, 0.87f, botAo, topAo)
        vQuad(p0x, y1, p0z, p3x, y1, p3z, p2x, y1, p2z, p1x, y1, p1z, 0f, 1f, 0f, w * uvScale, d * uvScale, 1.04f, topAo, topAo)
        if (includeBottom) {
            vQuad(p0x, y0, p0z, p1x, y0, p1z, p2x, y0, p2z, p3x, y0, p3z, 0f, -1f, 0f, w * uvScale, d * uvScale, 0.62f, botAo, botAo)
        }
    }

    /**
     * Rotated tapered trapezoid block — ideal for sloped buttress piers, stepped corbel brackets,
     * rain-shedding drip caps, and beveled saddleback merlon coping stones!
     */
    fun addTaperedRotBox(
        mat: MatId,
        cx: Float, y0: Float, cz: Float,
        wBot: Float, dBot: Float,
        wTop: Float, dTop: Float,
        h: Float,
        rotY: Float,
        r: Float = 1f, g: Float = 1f, b: Float = 1f,
        uvScale: Float = 0.28f,
        customMat: CustomWorldMat = CustomWorldMat.NONE,
        includeBottom: Boolean = false,
        botAo: Float = 0.86f,
        topAo: Float = 1.03f
    ) {
        val addV = if (includeBottom) 24 else 20
        val addI = if (includeBottom) 36 else 30
        val target = bucketFor(mat, customMat, addV)
        target.ensure(addV, addI)
        val lr = lin(r); val lg = lin(g); val lb = lin(b)
        val y1 = y0 + h
        val c = cos(rotY); val s = sin(rotY)
        fun wx(lx: Float, lz: Float) = cx + lx * c - lz * s
        fun wz(lx: Float, lz: Float) = cz + lx * s + lz * c

        val hwb = wBot * 0.5f; val hdb = dBot * 0.5f
        val hwt = wTop * 0.5f; val hdt = dTop * 0.5f

        val b0x = wx(-hwb, -hdb); val b0z = wz(-hwb, -hdb)
        val b1x = wx(hwb, -hdb);  val b1z = wz(hwb, -hdb)
        val b2x = wx(hwb, hdb);   val b2z = wz(hwb, hdb)
        val b3x = wx(-hwb, hdb);  val b3z = wz(-hwb, hdb)

        val t0x = wx(-hwt, -hdt); val t0z = wz(-hwt, -hdt)
        val t1x = wx(hwt, -hdt);  val t1z = wz(hwt, -hdt)
        val t2x = wx(hwt, hdt);   val t2z = wz(hwt, hdt)
        val t3x = wx(-hwt, hdt);  val t3z = wz(-hwt, hdt)

        fun faceQuad(
            ax: Float, ay: Float, az: Float,
            bx: Float, by: Float, bz: Float,
            cxp: Float, cyp: Float, czp: Float,
            dx: Float, dy: Float, dz: Float,
            uw: Float, vh: Float,
            shade: Float,
            sb: Float, st: Float
        ) {
            val e1x = bx - ax; val e1y = by - ay; val e1z = bz - az
            val e2x = dx - ax; val e2y = dy - ay; val e2z = dz - az
            var nx = e1y * e2z - e1z * e2y
            var ny = e1z * e2x - e1x * e2z
            var nz = e1x * e2y - e1y * e2x
            val nl = max(1e-4f, sqrt(nx * nx + ny * ny + nz * nz))
            nx /= nl; ny /= nl; nz /= nl
            val br = lr * shade * sb; val bg = lg * shade * sb; val bb = lb * shade * sb
            val tr = lr * shade * st; val tg = lg * shade * st; val tb = lb * shade * st
            val i0 = target.pushVert(ax, ay, az, nx, ny, nz, 0f, 0f, br, bg, bb)
            val i1 = target.pushVert(bx, by, bz, nx, ny, nz, uw, 0f, br, bg, bb)
            val i2 = target.pushVert(cxp, cyp, czp, nx, ny, nz, uw, vh, tr, tg, tb)
            val i3 = target.pushVert(dx, dy, dz, nx, ny, nz, 0f, vh, tr, tg, tb)
            target.pushTri(i0, i1, i2)
            target.pushTri(i0, i2, i3)
        }

        val avgW = (wBot + wTop) * 0.5f
        val avgD = (dBot + dTop) * 0.5f
        faceQuad(b3x, y0, b3z, b2x, y0, b2z, t2x, y1, t2z, t3x, y1, t3z, avgW * uvScale, h * uvScale, 0.96f, botAo, topAo)
        faceQuad(b1x, y0, b1z, b0x, y0, b0z, t0x, y1, t0z, t1x, y1, t1z, avgW * uvScale, h * uvScale, 0.90f, botAo, topAo)
        faceQuad(b2x, y0, b2z, b1x, y0, b1z, t1x, y1, t1z, t2x, y1, t2z, avgD * uvScale, h * uvScale, 0.93f, botAo, topAo)
        faceQuad(b0x, y0, b0z, b3x, y0, b3z, t3x, y1, t3z, t0x, y1, t0z, avgD * uvScale, h * uvScale, 0.87f, botAo, topAo)
        if (wTop > 0.02f && dTop > 0.02f) {
            faceQuad(t0x, y1, t0z, t3x, y1, t3z, t2x, y1, t2z, t1x, y1, t1z, wTop * uvScale, dTop * uvScale, 1.04f, topAo, topAo)
        }
        if (includeBottom && wBot > 0.02f && dBot > 0.02f) {
            faceQuad(b0x, y0, b0z, b1x, y0, b1z, b2x, y0, b2z, b3x, y0, b3z, wBot * uvScale, dBot * uvScale, 0.62f, botAo, botAo)
        }
    }

    /**
     * Terrain-sloping battered fortress wall prism with independent bottom & top half-widths,
     * true tilted outward normals, continuous world-space U coordinates (`uStart`), vertical AO,
     * and optional lateral offset (`latOffset`) for side curbs / breastworks.
     */
    fun addBatteredWallPrism(
        mat: MatId,
        ax: Float, az: Float, ay0: Float, ay1: Float,
        bx: Float, bz: Float, by0: Float, by1: Float,
        botHalfWidth: Float,
        topHalfWidth: Float,
        r: Float = 1f, g: Float = 1f, b: Float = 1f,
        uvScale: Float = 0.25f,
        uStart: Float = 0f,
        latOffset: Float = 0f,
        customMat: CustomWorldMat = CustomWorldMat.NONE,
        botAo: Float = 0.84f,
        topAo: Float = 1.02f,
        includeBottom: Boolean = false
    ) {
        val dx = bx - ax; val dz = bz - az
        val segLen = hypot(dx, dz)
        if (segLen < 0.05f) return
        val tx = dx / segLen; val tz = dz / segLen
        val nx = -tz; val nz = tx

        val addV = if (includeBottom) 24 else 20
        val addI = if (includeBottom) 36 else 30
        val target = bucketFor(mat, customMat, addV)
        target.ensure(addV, addI)
        val lr = lin(r); val lg = lin(g); val lb = lin(b)

        val oax = ax + nx * latOffset; val oaz = az + nz * latOffset
        val obx = bx + nx * latOffset; val obz = bz + nz * latOffset

        val alBx = oax + nx * botHalfWidth; val alBz = oaz + nz * botHalfWidth
        val arBx = oax - nx * botHalfWidth; val arBz = oaz - nz * botHalfWidth
        val blBx = obx + nx * botHalfWidth; val blBz = obz + nz * botHalfWidth
        val brBx = obx - nx * botHalfWidth; val brBz = obz - nz * botHalfWidth

        val alTx = oax + nx * topHalfWidth; val alTz = oaz + nz * topHalfWidth
        val arTx = oax - nx * topHalfWidth; val arTz = oaz - nz * topHalfWidth
        val blTx = obx + nx * topHalfWidth; val blTz = obz + nz * topHalfWidth
        val brTx = obx - nx * topHalfWidth; val brTz = obz - nz * topHalfWidth

        val avgH = max(0.18f, ((ay1 - ay0) + (by1 - by0)) * 0.5f)
        val dW = botHalfWidth - topHalfWidth
        val slopeLen = max(0.18f, sqrt(avgH * avgH + dW * dW))
        val nHoriz = avgH / slopeLen
        val nVert = dW / slopeLen

        val u0 = uStart * uvScale
        val u1 = (uStart + segLen) * uvScale
        val vH = max(0.20f, slopeLen * uvScale)
        val uW = ((botHalfWidth + topHalfWidth)) * uvScale

        fun sideQuad(
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            x2: Float, y2: Float, z2: Float,
            x3: Float, y3: Float, z3: Float,
            fnx: Float, fny: Float, fnz: Float,
            ua: Float, ub: Float, vh: Float,
            shade: Float,
            sb: Float, st: Float
        ) {
            val br = lr * shade * sb; val bg = lg * shade * sb; val bb = lb * shade * sb
            val tr = lr * shade * st; val tg = lg * shade * st; val tb = lb * shade * st
            val i0 = target.pushVert(x0, y0, z0, fnx, fny, fnz, ua, 0f, br, bg, bb)
            val i1 = target.pushVert(x1, y1, z1, fnx, fny, fnz, ub, 0f, br, bg, bb)
            val i2 = target.pushVert(x2, y2, z2, fnx, fny, fnz, ub, vh, tr, tg, tb)
            val i3 = target.pushVert(x3, y3, z3, fnx, fny, fnz, ua, vh, tr, tg, tb)
            target.pushTri(i0, i1, i2)
            target.pushTri(i0, i2, i3)
        }

        // Left (+N) battered face
        sideQuad(
            alBx, ay0, alBz, blBx, by0, blBz, blTx, by1, blTz, alTx, ay1, alTz,
            nx * nHoriz, nVert, nz * nHoriz,
            u0, u1, vH, 0.96f, botAo, topAo
        )
        // Right (-N) battered face
        sideQuad(
            brBx, by0, brBz, arBx, ay0, arBz, arTx, ay1, arTz, brTx, by1, brTz,
            -nx * nHoriz, nVert, -nz * nHoriz,
            u0, u1, vH, 0.90f, botAo, topAo
        )
        // Top walkway / crown face
        sideQuad(
            alTx, ay1, alTz, blTx, by1, blTz, brTx, by1, brTz, arTx, ay1, arTz,
            0f, 1f, 0f,
            u0, u1, topHalfWidth * 2f * uvScale, 1.04f, topAo, topAo
        )
        // End caps (closes bends & water-edge joints cleanly)
        sideQuad(
            arBx, ay0, arBz, alBx, ay0, alBz, alTx, ay1, alTz, arTx, ay1, arTz,
            -tx, 0f, -tz,
            0f, uW, vH, 0.91f, botAo, topAo
        )
        sideQuad(
            blBx, by0, blBz, brBx, by0, brBz, brTx, by1, brTz, blTx, by1, blTz,
            tx, 0f, tz,
            0f, uW, vH, 0.91f, botAo, topAo
        )
        if (includeBottom) {
            sideQuad(
                arBx, ay0, arBz, brBx, by0, brBz, blBx, by0, blBz, alBx, ay0, alBz,
                0f, -1f, 0f,
                u0, u1, botHalfWidth * 2f * uvScale, 0.58f, botAo, botAo
            )
        }
    }

    /**
     * Faceted N-sided frustum (e.g. 8-sided chamfered bastion shaft, battered plinth, cornice ring,
     * timber piling, or forged iron spike) with true outward CCW winding and optional top/bottom caps.
     */
    fun addPolygonalFrustum(
        mat: MatId,
        cx: Float, y0: Float, cz: Float,
        rBot: Float, rTop: Float, h: Float,
        sides: Int = 8,
        rotY: Float = 0f,
        r: Float = 1f, g: Float = 1f, b: Float = 1f,
        uvScale: Float = 0.28f,
        customMat: CustomWorldMat = CustomWorldMat.NONE,
        flatFaceted: Boolean = true,
        capTop: Boolean = true,
        capBottom: Boolean = false,
        botAo: Float = 0.86f,
        topAo: Float = 1.02f
    ) {
        val sideV = if (flatFaceted) sides * 4 else (sides + 1) * 2
        val capV = (if (capTop && rTop > 0.02f) sides + 1 else 0) + (if (capBottom && rBot > 0.02f) sides + 1 else 0)
        val addV = sideV + capV
        val addI = sides * 6 + (if (capTop && rTop > 0.02f) sides * 3 else 0) + (if (capBottom && rBot > 0.02f) sides * 3 else 0)
        val target = bucketFor(mat, customMat, addV)
        target.ensure(addV, addI)
        val lr = lin(r); val lg = lin(g); val lb = lin(b)
        val y1 = y0 + h
        val dR = rBot - rTop
        val slopeLen = max(0.05f, sqrt(h * h + dR * dR))
        val nHoriz = h / slopeLen
        val nVert = dR / slopeLen
        val circum = ((rBot + rTop) * 0.5f) * TWO_PI
        val uStep = (circum / sides) * uvScale
        val vH = max(0.15f, slopeLen * uvScale)

        if (flatFaceted) {
            for (i in 0 until sides) {
                val a0 = rotY + (i.toFloat() / sides) * TWO_PI
                val a1 = rotY + ((i + 1).toFloat() / sides) * TWO_PI
                val am = (a0 + a1) * 0.5f
                val fnx = cos(am) * nHoriz; val fny = nVert; val fnz = sin(am) * nHoriz
                val shade = 0.86f + 0.14f * (cos(am) * 0.5f + 0.5f)
                val br = lr * shade * botAo; val bg = lg * shade * botAo; val bb = lb * shade * botAo
                val tr = lr * shade * topAo; val tg = lg * shade * topAo; val tb = lb * shade * topAo
                val c0 = cos(a0); val s0 = sin(a0)
                val c1 = cos(a1); val s1 = sin(a1)
                val ua = i * uStep; val ub = (i + 1) * uStep
                // Outward CCW: a1_bot -> a0_bot -> a0_top -> a1_top
                val i0 = target.pushVert(cx + c1 * rBot, y0, cz + s1 * rBot, fnx, fny, fnz, ua, 0f, br, bg, bb)
                val i1 = target.pushVert(cx + c0 * rBot, y0, cz + s0 * rBot, fnx, fny, fnz, ub, 0f, br, bg, bb)
                val i2 = target.pushVert(cx + c0 * rTop, y1, cz + s0 * rTop, fnx, fny, fnz, ub, vH, tr, tg, tb)
                val i3 = target.pushVert(cx + c1 * rTop, y1, cz + s1 * rTop, fnx, fny, fnz, ua, vH, tr, tg, tb)
                target.pushTri(i0, i1, i2)
                target.pushTri(i0, i2, i3)
            }
        } else {
            val ringBot = IntArray(sides + 1)
            val ringTop = IntArray(sides + 1)
            for (i in 0..sides) {
                val a = rotY + (i.toFloat() / sides) * TWO_PI
                val ca = cos(a); val sa = sin(a)
                val shade = 0.87f + 0.14f * (ca * 0.5f + 0.5f)
                val u = i * uStep
                ringBot[i] = target.pushVert(
                    cx + ca * rBot, y0, cz + sa * rBot,
                    ca * nHoriz, nVert, sa * nHoriz,
                    u, 0f, lr * shade * botAo, lg * shade * botAo, lb * shade * botAo
                )
                ringTop[i] = target.pushVert(
                    cx + ca * rTop, y1, cz + sa * rTop,
                    ca * nHoriz, nVert, sa * nHoriz,
                    u, vH, lr * shade * topAo, lg * shade * topAo, lb * shade * topAo
                )
            }
            for (i in 0 until sides) {
                target.pushTri(ringBot[i + 1], ringBot[i], ringTop[i])
                target.pushTri(ringBot[i + 1], ringTop[i], ringTop[i + 1])
            }
        }

        if (capTop && rTop > 0.02f) {
            val tr = lr * 1.03f * topAo; val tg = lg * 1.03f * topAo; val tb = lb * 1.03f * topAo
            val center = target.pushVert(cx, y1, cz, 0f, 1f, 0f, 0f, 0f, tr, tg, tb)
            val rim = IntArray(sides)
            for (i in 0 until sides) {
                val a = rotY + (i.toFloat() / sides) * TWO_PI
                val ca = cos(a); val sa = sin(a)
                rim[i] = target.pushVert(
                    cx + ca * rTop, y1, cz + sa * rTop,
                    0f, 1f, 0f, ca * rTop * uvScale, sa * rTop * uvScale, tr, tg, tb
                )
            }
            for (i in 0 until sides) {
                target.pushTri(center, rim[(i + 1) % sides], rim[i])
            }
        }

        if (capBottom && rBot > 0.02f) {
            val br = lr * 0.60f * botAo; val bg = lg * 0.60f * botAo; val bb = lb * 0.60f * botAo
            val center = target.pushVert(cx, y0, cz, 0f, -1f, 0f, 0f, 0f, br, bg, bb)
            val rim = IntArray(sides)
            for (i in 0 until sides) {
                val a = rotY + (i.toFloat() / sides) * TWO_PI
                val ca = cos(a); val sa = sin(a)
                rim[i] = target.pushVert(
                    cx + ca * rBot, y0, cz + sa * rBot,
                    0f, -1f, 0f, ca * rBot * uvScale, sa * rBot * uvScale, br, bg, bb
                )
            }
            for (i in 0 until sides) {
                target.pushTri(center, rim[i], rim[(i + 1) % sides])
            }
        }
    }

    /** Faceted N-sided conical spire roof (8-sided European citadel roof with crisp faceted normals). */
    fun addPolygonalSpireRoof(
        mat: MatId,
        cx: Float, y0: Float, cz: Float,
        radius: Float, h: Float,
        sides: Int = 8,
        rotY: Float = 0f,
        r: Float = 1f, g: Float = 1f, b: Float = 1f,
        customMat: CustomWorldMat = CustomWorldMat.NONE
    ) {
        val target = bucketFor(mat, customMat, sides * 3)
        target.ensure(sides * 3, sides * 3)
        val lr = lin(r); val lg = lin(g); val lb = lin(b)
        val apexY = y0 + h
        val slopeLen = max(0.1f, sqrt(radius * radius + h * h))
        val nHoriz = h / slopeLen
        val nVert = radius / slopeLen
        val uW = max(1.2f, radius * 0.45f)
        val vH = max(1.5f, slopeLen * 0.42f)

        for (i in 0 until sides) {
            val a0 = rotY + (i.toFloat() / sides) * TWO_PI
            val a1 = rotY + ((i + 1).toFloat() / sides) * TWO_PI
            val am = (a0 + a1) * 0.5f
            val fnx = cos(am) * nHoriz; val fny = nVert; val fnz = sin(am) * nHoriz
            val shade = 0.88f + 0.14f * (cos(am) * 0.5f + 0.5f)
            val br = lr * shade * 0.90f; val bg = lg * shade * 0.90f; val bb = lb * shade * 0.90f
            val tr = lr * shade * 1.06f; val tg = lg * shade * 1.06f; val tb = lb * shade * 1.06f
            val i0 = target.pushVert(cx + cos(a1) * radius, y0, cz + sin(a1) * radius, fnx, fny, fnz, 0f, 0f, br, bg, bb)
            val i1 = target.pushVert(cx + cos(a0) * radius, y0, cz + sin(a0) * radius, fnx, fny, fnz, uW, 0f, br, bg, bb)
            val i2 = target.pushVert(cx, apexY, cz, fnx, fny, fnz, uW * 0.5f, vH, tr, tg, tb)
            target.pushTri(i0, i1, i2)
        }
    }

    /**
     * Beveled fortress merlon with an overhanging saddleback sloped stone coping capstone
     * and an optional forged-iron trimmed arrow-slit loophole centered in its face.
     */
    fun addCopingMerlon(
        cx: Float, y0: Float, cz: Float,
        w: Float, h: Float, d: Float,
        rotY: Float,
        withLoophole: Boolean = true
    ) {
        // Main dressed ashlar merlon pier
        addRotBox(
            MatId.STONE_LIGHT, cx, y0, cz, w, h, d, rotY,
            r = 0.98f, g = 0.97f, b = 0.94f,
            uvScale = 0.34f, customMat = CustomWorldMat.FORTRESS_ASHLAR,
            botAo = 0.92f, topAo = 1.03f
        )
        // Overhanging beveled saddleback coping capstone (sheds rainwater & catches bright rim light!)
        addTaperedRotBox(
            MatId.STONE_LIGHT, cx, y0 + h, cz,
            wBot = w + 0.24f, dBot = d + 0.24f,
            wTop = w * 0.72f, dTop = d * 0.42f,
            h = 0.30f, rotY = rotY,
            r = 1.03f, g = 1.01f, b = 0.97f,
            uvScale = 0.36f, customMat = CustomWorldMat.FORTRESS_ASHLAR,
            includeBottom = true, botAo = 0.88f, topAo = 1.06f
        )
        if (withLoophole && w >= 1.15f) {
            // Vertical recessed arrow-slit loophole + cruciform iron trim
            addRotBox(
                MatId.TIMBER_DARK, cx, y0 + h * 0.20f, cz,
                0.18f, h * 0.62f, d + 0.06f, rotY,
                r = 0.22f, g = 0.21f, b = 0.20f,
                uvScale = 0.5f, customMat = CustomWorldMat.SMELTER_IRON,
                botAo = 0.70f, topAo = 0.75f
            )
            addRotBox(
                MatId.TIMBER_DARK, cx, y0 + h * 0.48f, cz,
                0.44f, 0.14f, d + 0.05f, rotY,
                r = 0.28f, g = 0.27f, b = 0.26f,
                uvScale = 0.5f, customMat = CustomWorldMat.SMELTER_IRON,
                botAo = 0.75f, topAo = 0.82f
            )
        }
    }

    /**
     * Forged wrought-iron wall sconce or standing gate brazier with incandescent glowing ember core.
     */
    fun addWroughtIronBrazier(
        cx: Float, y0: Float, cz: Float,
        rotY: Float,
        wallMounted: Boolean,
        scale: Float = 1.0f
    ) {
        if (wallMounted) {
            // Forged iron support arm projecting from the stone wall
            addRotBox(
                MatId.TIMBER_DARK, cx, y0, cz,
                0.16f * scale, 0.18f * scale, 0.88f * scale, rotY,
                r = 0.52f, g = 0.52f, b = 0.54f,
                customMat = CustomWorldMat.SMELTER_IRON, includeBottom = true
            )
        } else {
            // Standing flared stone & iron pedestal post for grand gatehouses
            addPolygonalFrustum(
                MatId.STONE_LIGHT, cx, y0 - 1.45f * scale, cz,
                0.46f * scale, 0.34f * scale, 1.45f * scale, sides = 6, rotY = rotY,
                r = 0.82f, g = 0.80f, b = 0.77f, customMat = CustomWorldMat.FORTRESS_PLINTH
            )
        }
        // Tapered forged iron fire-basket bowl
        addPolygonalFrustum(
            MatId.TIMBER_DARK, cx, y0 + 0.10f * scale, cz,
            0.22f * scale, 0.44f * scale, 0.56f * scale, sides = 6, rotY = rotY,
            r = 0.46f, g = 0.47f, b = 0.50f,
            customMat = CustomWorldMat.SMELTER_IRON, capTop = false, capBottom = true
        )
        // Incandescent molten-ember coal mound & stylized twin flame crest
        addPolygonalFrustum(
            MatId.TIMBER_BARN, cx, y0 + 0.54f * scale, cz,
            0.34f * scale, 0.18f * scale, 0.34f * scale, sides = 6, rotY = rotY,
            r = 1.15f, g = 0.94f, b = 0.72f,
            customMat = CustomWorldMat.SMELTER_MOLTEN, capTop = true
        )
        addPolygonalSpireRoof(
            MatId.TIMBER_BARN, cx, y0 + 0.82f * scale, cz,
            0.20f * scale, 0.52f * scale, sides = 5, rotY = rotY + 0.3f,
            r = 1.22f, g = 1.00f, b = 0.68f, customMat = CustomWorldMat.SMELTER_MOLTEN
        )
    }

    /**
     * Gently billowing 3-segment royal crimson-and-gold pennant banner curving naturally in the wind.
     */
    fun addBillowingBanner(
        poleX: Float, topY: Float, poleZ: Float,
        rotY: Float,
        length: Float = 3.2f,
        height: Float = 1.38f
    ) {
        val c = cos(rotY); val s = sin(rotY)
        val segs = 3
        val segLen = length / segs
        for (i in 0 until segs) {
            val uMid = (i + 0.5f) * segLen + 0.12f
            val waveZ = sin((i + 1) * 1.15f) * 0.24f
            val segH = height * (1f - i * 0.18f)
            val segY = topY - (height - segH) * 0.35f
            val segRot = rotY + cos((i + 0.5f) * 1.15f) * 0.16f
            val wx = poleX + uMid * c - waveZ * s
            val wz = poleZ + uMid * s + waveZ * c
            // Royal crimson silk pennant body
            addRotBox(
                MatId.CANVAS_COLOR, wx, segY, wz,
                segLen + 0.08f, segH, 0.12f, segRot,
                r = 0.88f, g = 0.14f, b = 0.16f,
                uvScale = 0.5f, includeBottom = true, botAo = 0.92f, topAo = 1.04f
            )
            // Gilded top & bottom heraldic trim borders
            addRotBox(
                MatId.TIMBER_BARN, wx, segY + segH - 0.14f, wz,
                segLen + 0.08f, 0.14f, 0.15f, segRot,
                r = 1.02f, g = 0.94f, b = 0.72f,
                customMat = CustomWorldMat.PALACE_GOLD, includeBottom = true
            )
            addRotBox(
                MatId.TIMBER_BARN, wx, segY, wz,
                segLen + 0.08f, 0.12f, 0.15f, segRot,
                r = 1.00f, g = 0.92f, b = 0.70f,
                customMat = CustomWorldMat.PALACE_GOLD, includeBottom = true
            )
        }
    }

    /**
     * True curved semicircular stone voussoir vaulted archway spanning width `2 * archRadius`
     * with real multi-segment barrel-vaulted soffit, solid spandrel masonry above the arch curve,
     * alternating extruded carved stone voussoir blocks, and a prominent central keystone on both faces!
     */
    fun addStoneVoussoirArchway(
        cx: Float, springY: Float, cz: Float,
        archRadius: Float,
        depth: Float,
        spandrelTopY: Float,
        rotY: Float,
        segments: Int = 10
    ) {
        val c = cos(rotY); val s = sin(rotY)
        fun wx(lx: Float, lz: Float) = cx + lx * c - lz * s
        fun wz(lx: Float, lz: Float) = cz + lx * s + lz * c

        val halfD = depth * 0.5f
        val target = bucketFor(MatId.STONE_LIGHT, CustomWorldMat.FORTRESS_ASHLAR, segments * 16)
        target.ensure(segments * 16, segments * 24)
        val lr = lin(0.95f); val lg = lin(0.94f); val lb = lin(0.90f)
        val uvScale = 0.30f

        fun pushQuad(
            ax: Float, ay: Float, az: Float,
            bx: Float, by: Float, bz: Float,
            cxp: Float, cyp: Float, czp: Float,
            dx: Float, dy: Float, dz: Float,
            nx: Float, ny: Float, nz: Float,
            u0: Float, v0: Float, u1: Float, v1: Float,
            shade: Float
        ) {
            val sr = lr * shade; val sg = lg * shade; val sb = lb * shade
            val i0 = target.pushVert(ax, ay, az, nx, ny, nz, u0, v0, sr, sg, sb)
            val i1 = target.pushVert(bx, by, bz, nx, ny, nz, u1, v0, sr, sg, sb)
            val i2 = target.pushVert(cxp, cyp, czp, nx, ny, nz, u1, v1, sr, sg, sb)
            val i3 = target.pushVert(dx, dy, dz, nx, ny, nz, u0, v1, sr, sg, sb)
            target.pushTri(i0, i1, i2)
            target.pushTri(i0, i2, i3)
        }

        // 1. Barrel-vaulted inner soffit + solid stone spandrel faces (front +Z & rear -Z)
        for (i in 0 until segments) {
            val a0 = PI.toFloat() * (i.toFloat() / segments)
            val a1 = PI.toFloat() * ((i + 1).toFloat() / segments)
            val lx0 = -cos(a0) * archRadius; val ly0 = springY + sin(a0) * archRadius
            val lx1 = -cos(a1) * archRadius; val ly1 = springY + sin(a1) * archRadius

            val am = (a0 + a1) * 0.5f
            val inNx = cos(am); val inNy = -sin(am)
            val wInNx = inNx * c; val wInNz = inNx * s

            val f0x = wx(lx0, halfD);  val f0z = wz(lx0, halfD)
            val f1x = wx(lx1, halfD);  val f1z = wz(lx1, halfD)
            val b0x = wx(lx0, -halfD); val b0z = wz(lx0, -halfD)
            val b1x = wx(lx1, -halfD); val b1z = wz(lx1, -halfD)

            // Recessed shaded barrel-vault ceiling soffit
            val soffitShade = 0.56f + 0.14f * sin(am)
            val uS0 = i * (PI.toFloat() * archRadius / segments) * uvScale
            val uS1 = (i + 1) * (PI.toFloat() * archRadius / segments) * uvScale
            pushQuad(
                f0x, ly0, f0z, b0x, ly0, b0z, b1x, ly1, b1z, f1x, ly1, f1z,
                wInNx, inNy, wInNz,
                0f, uS0, depth * uvScale, uS1, soffitShade
            )

            // Front (+Z) spandrel masonry quad from arch rim up to spandrelTopY
            pushQuad(
                f0x, ly0, f0z, f1x, ly1, f1z, f1x, spandrelTopY, f1z, f0x, spandrelTopY, f0z,
                -s, 0f, c,
                (lx0 + archRadius) * uvScale, (ly0 - springY) * uvScale,
                (lx1 + archRadius) * uvScale, (spandrelTopY - springY) * uvScale,
                0.96f
            )
            // Rear (-Z) spandrel masonry quad
            pushQuad(
                b1x, ly1, b1z, b0x, ly0, b0z, b0x, spandrelTopY, b0z, b1x, spandrelTopY, b1z,
                s, 0f, -c,
                (lx1 + archRadius) * uvScale, (ly1 - springY) * uvScale,
                (lx0 + archRadius) * uvScale, (spandrelTopY - springY) * uvScale,
                0.90f
            )
        }

        // 2. Alternating extruded carved stone voussoir blocks & taller central keystone on BOTH faces!
        val voussoirCount = 9
        for (k in 0 until voussoirCount) {
            val isKeystone = (k == voussoirCount / 2)
            val isTall = isKeystone || (k % 2 == 0)
            val ang = PI.toFloat() * ((k + 0.5f) / voussoirCount)
            val radialThick = if (isKeystone) 1.28f else if (isTall) 0.92f else 0.72f
            val rMid = archRadius + radialThick * 0.44f
            val lx = -cos(ang) * rMid
            val ly = springY + sin(ang) * rMid
            val arcW = (PI.toFloat() * archRadius / voussoirCount) * (if (isKeystone) 1.18f else 0.92f)
            val depthOut = if (isKeystone) depth + 0.78f else if (isTall) depth + 0.46f else depth + 0.28f
            val shade = if (isKeystone) 1.05f else if (isTall) 1.01f else 0.92f

            // Build tilted voussoir wedge in local arch plane (tangent along arch, radial outward)
            val tX = sin(ang); val tY = cos(ang)
            val nX = -cos(ang); val nY = sin(ang)
            val hw = arcW * 0.5f; val hh = radialThick * 0.5f; val hd = depthOut * 0.5f

            val bk = bucketFor(MatId.STONE_LIGHT, CustomWorldMat.FORTRESS_ASHLAR, 24)
            bk.ensure(24, 36)
            val vr = lin(shade); val vg = lin(shade * 0.99f); val vb = lin(shade * 0.95f)

            fun vPt(ut: Float, un: Float, uz: Float): Triple<Float, Float, Float> {
                val pxLocal = lx + ut * tX + un * nX
                val pyLocal = ly + ut * tY + un * nY
                return Triple(wx(pxLocal, uz), pyLocal, wz(pxLocal, uz))
            }

            fun vQuad(
                p0: Triple<Float, Float, Float>, p1: Triple<Float, Float, Float>,
                p2: Triple<Float, Float, Float>, p3: Triple<Float, Float, Float>,
                fnx: Float, fny: Float, fnz: Float,
                uw: Float, vh: Float, sh: Float
            ) {
                val sr = vr * sh; val sg = vg * sh; val sb = vb * sh
                val i0 = bk.pushVert(p0.first, p0.second, p0.third, fnx, fny, fnz, 0f, 0f, sr, sg, sb)
                val i1 = bk.pushVert(p1.first, p1.second, p1.third, fnx, fny, fnz, uw, 0f, sr, sg, sb)
                val i2 = bk.pushVert(p2.first, p2.second, p2.third, fnx, fny, fnz, uw, vh, sr, sg, sb)
                val i3 = bk.pushVert(p3.first, p3.second, p3.third, fnx, fny, fnz, 0f, vh, sr, sg, sb)
                bk.pushTri(i0, i1, i2)
                bk.pushTri(i0, i2, i3)
            }

            val f0 = vPt(-hw, -hh, hd); val f1 = vPt(hw, -hh, hd); val f2 = vPt(hw, hh, hd); val f3 = vPt(-hw, hh, hd)
            val b0 = vPt(-hw, -hh, -hd); val b1 = vPt(hw, -hh, -hd); val b2 = vPt(hw, hh, -hd); val b3 = vPt(-hw, hh, -hd)

            // Front (+Z) & Rear (-Z)
            vQuad(f0, f1, f2, f3, -s, 0f, c, arcW * 0.4f, radialThick * 0.4f, 1.00f)
            vQuad(b1, b0, b3, b2, s, 0f, -c, arcW * 0.4f, radialThick * 0.4f, 0.92f)
            // Outer radial extrados
            vQuad(f3, f2, b2, b3, nX * c, nY, nX * s, arcW * 0.4f, depthOut * 0.35f, 1.04f)
            // Inner radial intrados
            vQuad(b0, b1, f1, f0, -nX * c, -nY, -nX * s, arcW * 0.4f, depthOut * 0.35f, 0.70f)
            // Side joints
            vQuad(f1, b1, b2, f2, tX * c, tY, tX * s, depthOut * 0.35f, radialThick * 0.4f, 0.88f)
            vQuad(b0, f0, f3, b3, -tX * c, -tY, -tX * s, depthOut * 0.35f, radialThick * 0.4f, 0.88f)
        }
    }
}
