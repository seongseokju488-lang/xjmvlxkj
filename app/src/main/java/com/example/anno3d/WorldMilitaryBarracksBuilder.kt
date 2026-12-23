package com.example.anno3d

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Ultra-Precision Anno 1800 Specialized Military Training Barracks:
 * 1. Archery Training Barracks ("아노 궁수 훈련소") at (ARCHERY_BARRACKS_X = -98, ARCHERY_BARRACKS_Z = 44)
 *    - Timber & stone fortified perimeter, corner watchtowers, North Gatehouse facing West Highway,
 *      2-story Fletcher & Bowyer Lodge, Arrowsmith Depot with longbow racks & arrow barrels,
 *      covered firing-line shooting pavilion, 8 concentric straw archery targets & timber arrow berm.
 * 2. Spearman / Pikeman Barracks ("아노 창병 병영") at (SPEAR_BARRACKS_X = -98, SPEAR_BARRACKS_Z = -34)
 *    - Crenellated ashlar fortress walls, 4 corner watch bastions, South Gatehouse with Royal Blue & Gold
 *      banners, 2-story Spearman Garrison Hall + belfry tower, West Pike Workshop with spear/halberd racks,
 *      East Royal Blue Command Tent & 6 padded thrusting pell targets.
 * 3. Cavalry Training Grounds & Stables Barracks ("아노 기병 훈련소") at (CAVALRY_BARRACKS_X = 98, CAVALRY_BARRACKS_Z = -82)
 *    - Grand Imperial Equestrian Barracks with stone walls, 4 corner turrets, South Gatehouse with
 *      burgundy-gold pennants, 2-story Royal Cavalry Stables with arched horse stalls & hayloft dormers,
 *      West Farrier's Smithy & Lance Racks, and a wide white-railed oval sand Riding & Jousting Arena
 *      complete with show-jumping hurdles and spinning quintain posts!
 *
 * All three complexes conform 100% to existing terrain with deep foundation skirts (zero floating,
 * zero clipping) and sit strictly outside the locked ±72 x ±62 central village.
 */
object WorldMilitaryBarracksBuilder {

    private const val VERTEX_FLOATS = 11
    private const val TWO_PI = (PI * 2.0).toFloat()
    private const val MAX_VERTS_PER_CHUNK = 24000

    private fun lin(c: Float): Float = c.coerceIn(0f, 1f).pow(2.2f)

    /** Exact GPU Tier-0 terrain height matching WorldExpansionRenderer (144x144 over [-600, 600]). */
    internal fun renderedTerrainY(px: Float, pz: Float): Float {
        if (abs(px) >= 600f || abs(pz) >= 600f) return WorldGeography.sampleTerrain(px, pz).height
        val minX = -600f; val minZ = -600f
        val cols = 144; val rows = 144
        val dx = 1200f / cols; val dz = 1200f / rows
        val fx = ((px - minX) / dx).coerceIn(0f, cols - 0.0001f)
        val fz = ((pz - minZ) / dz).coerceIn(0f, rows - 0.0001f)
        val ix = fx.toInt().coerceIn(0, cols - 1)
        val iz = fz.toInt().coerceIn(0, rows - 1)
        val u = fx - ix; val v = fz - iz
        val x0 = minX + ix * dx; val x1 = x0 + dx
        val z0 = minZ + iz * dz; val z1 = z0 + dz
        val h00 = WorldGeography.sampleTerrain(x0, z0).height
        val h11 = WorldGeography.sampleTerrain(x1, z1).height
        return if (u <= v) {
            val h01 = WorldGeography.sampleTerrain(x0, z1).height
            h00 + (h01 - h00) * v + (h11 - h01) * u
        } else {
            val h10 = WorldGeography.sampleTerrain(x1, z0).height
            h00 + (h10 - h00) * u + (h11 - h10) * v
        }
    }

    private class CompoundMeshBuilder(
        private val ox: Float,
        private val oz: Float
    ) {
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

            fun pushTriIdx(i0: Int, i1: Int, i2: Int) {
                ensure(0, 3)
                indices[idxCount++] = i0.toShort()
                indices[idxCount++] = i1.toShort()
                indices[idxCount++] = i2.toShort()
            }
        }

        private val buckets = ArrayList<Bucket>()
        private val activeMap = HashMap<Long, Bucket>()
        private var shadowArr = FloatArray(256 * 5)
        private var shadowSize = 0
        private var gx = ox; private var gy = 0f; private var gz = oz

        fun setOrigin(lx: Float, ly: Float, lz: Float) { gx = ox + lx; gy = ly; gz = oz + lz }
        fun resetOrigin() { gx = ox; gy = 0f; gz = oz }
        fun terrainY(lx: Float, lz: Float): Float = renderedTerrainY(ox + lx, oz + lz)

        fun terrainRange(cx: Float, cz: Float, hw: Float, hd: Float): Pair<Float, Float> {
            var lo = Float.POSITIVE_INFINITY; var hi = Float.NEGATIVE_INFINITY
            for (sx in floatArrayOf(-1f, -0.5f, 0f, 0.5f, 1f)) {
                for (sz in floatArrayOf(-1f, -0.5f, 0f, 0.5f, 1f)) {
                    val h = terrainY(cx + sx * hw, cz + sz * hd)
                    if (h < lo) lo = h; if (h > hi) hi = h
                }
            }
            return lo to hi
        }

        private fun bucket(mat: MatId, custom: CustomWorldMat = CustomWorldMat.NONE, needVerts: Int = 64): Bucket {
            val key = (mat.ordinal.toLong() shl 16) or custom.ordinal.toLong()
            val cur = activeMap[key]
            if (cur != null && cur.vertCount + needVerts < MAX_VERTS_PER_CHUNK) return cur
            val b = Bucket(mat, custom)
            buckets.add(b)
            activeMap[key] = b
            return b
        }

        fun addQuad(
            mat: MatId, custom: CustomWorldMat = CustomWorldMat.NONE,
            ax: Float, ay: Float, az: Float, au: Float, av: Float,
            bx: Float, by: Float, bz: Float, bu: Float, bv: Float,
            cx: Float, cy: Float, cz: Float, cu: Float, cv: Float,
            dx: Float, dy: Float, dz: Float, du: Float, dv: Float,
            r: Float = 1f, g: Float = 1f, b: Float = 1f,
            aoA: Float = 1f, aoB: Float = 1f, aoC: Float = 1f, aoD: Float = 1f
        ) {
            val bk = bucket(mat, custom, 4)
            val wax = gx + ax; val way = gy + ay; val waz = gz + az
            val wbx = gx + bx; val wby = gy + by; val wbz = gz + bz
            val wcx = gx + cx; val wcy = gy + cy; val wcz = gz + cz
            val wdx = gx + dx; val wdy = gy + dy; val wdz = gz + dz
            val ux = wbx - wax; val uy = wby - way; val uz = wbz - waz
            val vx = wcx - wax; val vy = wcy - way; val vz = wcz - waz
            var nx = uy * vz - uz * vy
            var ny = uz * vx - ux * vz
            var nz = ux * vy - uy * vx
            val len = sqrt(nx * nx + ny * ny + nz * nz)
            if (len > 1e-6f) { nx /= len; ny /= len; nz /= len } else { ny = 1f }
            val lr = lin(r); val lg = lin(g); val lb = lin(b)
            val i0 = bk.pushVert(wax, way, waz, nx, ny, nz, au, av, lr * aoA, lg * aoA, lb * aoA)
            val i1 = bk.pushVert(wbx, wby, wbz, nx, ny, nz, bu, bv, lr * aoB, lg * aoB, lb * aoB)
            val i2 = bk.pushVert(wcx, wcy, wcz, nx, ny, nz, cu, cv, lr * aoC, lg * aoC, lb * aoC)
            val i3 = bk.pushVert(wdx, wdy, wdz, nx, ny, nz, du, dv, lr * aoD, lg * aoD, lb * aoD)
            bk.pushTriIdx(i0, i1, i2); bk.pushTriIdx(i0, i2, i3)
        }

        fun addTri(
            mat: MatId, custom: CustomWorldMat = CustomWorldMat.NONE,
            ax: Float, ay: Float, az: Float, au: Float, av: Float,
            bx: Float, by: Float, bz: Float, bu: Float, bv: Float,
            cx: Float, cy: Float, cz: Float, cu: Float, cv: Float,
            r: Float = 1f, g: Float = 1f, b: Float = 1f
        ) {
            val bk = bucket(mat, custom, 3)
            val wax = gx + ax; val way = gy + ay; val waz = gz + az
            val wbx = gx + bx; val wby = gy + by; val wbz = gz + bz
            val wcx = gx + cx; val wcy = gy + cy; val wcz = gz + cz
            val ux = wbx - wax; val uy = wby - way; val uz = wbz - waz
            val vx = wcx - wax; val vy = wcy - way; val vz = wcz - waz
            var nx = uy * vz - uz * vy; var ny = uz * vx - ux * vz; var nz = ux * vy - uy * vx
            val len = sqrt(nx * nx + ny * ny + nz * nz)
            if (len > 1e-6f) { nx /= len; ny /= len; nz /= len } else { ny = 1f }
            val lr = lin(r); val lg = lin(g); val lb = lin(b)
            val i0 = bk.pushVert(wax, way, waz, nx, ny, nz, au, av, lr, lg, lb)
            val i1 = bk.pushVert(wbx, wby, wbz, nx, ny, nz, bu, bv, lr, lg, lb)
            val i2 = bk.pushVert(wcx, wcy, wcz, nx, ny, nz, cu, cv, lr, lg, lb)
            bk.pushTriIdx(i0, i1, i2)
        }

        fun addBox(
            mat: MatId, custom: CustomWorldMat = CustomWorldMat.NONE,
            cx: Float, yBot: Float, cz: Float,
            w: Float, h: Float, d: Float,
            r: Float = 1f, g: Float = 1f, b: Float = 1f,
            uScale: Float = -1f, vScale: Float = -1f,
            botAO: Float = 0.78f, topAO: Float = 1.0f,
            includeTop: Boolean = true
        ) {
            val x0 = cx - w * 0.5f; val x1 = cx + w * 0.5f
            val y0 = yBot; val y1 = yBot + h
            val z0 = cz - d * 0.5f; val z1 = cz + d * 0.5f
            val ux = if (uScale > 0f) uScale else max(0.35f, w * 0.42f)
            val uz = if (uScale > 0f) uScale else max(0.35f, d * 0.42f)
            val vy = if (vScale > 0f) vScale else max(0.35f, h * 0.45f)
            addQuad(mat, custom, x0, y0, z1, 0f, vy, x1, y0, z1, ux, vy, x1, y1, z1, ux, 0f, x0, y1, z1, 0f, 0f, r, g, b, botAO, botAO, topAO, topAO)
            addQuad(mat, custom, x1, y0, z0, 0f, vy, x0, y0, z0, ux, vy, x0, y1, z0, ux, 0f, x1, y1, z0, 0f, 0f, r, g, b, botAO, botAO, topAO, topAO)
            addQuad(mat, custom, x1, y0, z1, 0f, vy, x1, y0, z0, uz, vy, x1, y1, z0, uz, 0f, x1, y1, z1, 0f, 0f, r, g, b, botAO, botAO, topAO, topAO)
            addQuad(mat, custom, x0, y0, z0, 0f, vy, x0, y0, z1, uz, vy, x0, y1, z1, uz, 0f, x0, y1, z0, 0f, 0f, r, g, b, botAO, botAO, topAO, topAO)
            if (includeTop) {
                addQuad(mat, custom, x0, y1, z1, 0f, uz, x1, y1, z1, ux, uz, x1, y1, z0, ux, 0f, x0, y1, z0, 0f, 0f, r, g, b, topAO, topAO, topAO, topAO)
            }
        }

        fun addCylinder(
            mat: MatId, custom: CustomWorldMat = CustomWorldMat.NONE,
            cx: Float, yBot: Float, cz: Float,
            rBot: Float, rTop: Float, h: Float,
            segs: Int = 8,
            r: Float = 1f, g: Float = 1f, b: Float = 1f,
            botAO: Float = 0.80f, topAO: Float = 1.0f,
            capTop: Boolean = true
        ) {
            val bk = bucket(mat, custom, segs * 4 + 2)
            val lr = lin(r); val lg = lin(g); val lb = lin(b)
            val y0 = gy + yBot; val y1 = y0 + h
            val wcx = gx + cx; val wcz = gz + cz
            val dr = rBot - rTop
            val slant = sqrt(h * h + dr * dr).coerceAtLeast(1e-5f)
            val nyS = dr / slant; val nrS = h / slant
            for (i in 0 until segs) {
                val a0 = (i.toFloat() / segs) * TWO_PI
                val a1 = ((i + 1).toFloat() / segs) * TWO_PI
                val c0 = cos(a0); val s0 = sin(a0); val c1 = cos(a1); val s1 = sin(a1)
                val u0 = i.toFloat() / segs * 2f; val u1 = (i + 1).toFloat() / segs * 2f
                val i0 = bk.pushVert(wcx + c0 * rBot, y0, wcz + s0 * rBot, c0 * nrS, nyS, s0 * nrS, u0, 1f, lr * botAO, lg * botAO, lb * botAO)
                val i1 = bk.pushVert(wcx + c1 * rBot, y0, wcz + s1 * rBot, c1 * nrS, nyS, s1 * nrS, u1, 1f, lr * botAO, lg * botAO, lb * botAO)
                val i2 = bk.pushVert(wcx + c1 * rTop, y1, wcz + s1 * rTop, c1 * nrS, nyS, s1 * nrS, u1, 0f, lr * topAO, lg * topAO, lb * topAO)
                val i3 = bk.pushVert(wcx + c0 * rTop, y1, wcz + s0 * rTop, c0 * nrS, nyS, s0 * nrS, u0, 0f, lr * topAO, lg * topAO, lb * topAO)
                bk.pushTriIdx(i0, i1, i2); bk.pushTriIdx(i0, i2, i3)
            }
            if (capTop && rTop > 0.01f) {
                val center = bk.pushVert(wcx, y1, wcz, 0f, 1f, 0f, 0.5f, 0.5f, lr * topAO, lg * topAO, lb * topAO)
                var prev = -1; var first = -1
                for (i in 0 until segs) {
                    val a = (i.toFloat() / segs) * TWO_PI
                    val c = cos(a); val s = sin(a)
                    val vi = bk.pushVert(wcx + c * rTop, y1, wcz + s * rTop, 0f, 1f, 0f, 0.5f + c * 0.5f, 0.5f + s * 0.5f, lr * topAO, lg * topAO, lb * topAO)
                    if (first < 0) first = vi
                    if (prev >= 0) bk.pushTriIdx(center, prev, vi)
                    prev = vi
                }
                if (prev >= 0 && first >= 0) bk.pushTriIdx(center, prev, first)
            }
        }

        fun addEllipsoid(
            mat: MatId, custom: CustomWorldMat = CustomWorldMat.NONE,
            cx: Float, cy: Float, cz: Float,
            rx: Float, ry: Float, rz: Float,
            latSegs: Int = 4, lonSegs: Int = 7,
            r: Float = 1f, g: Float = 1f, b: Float = 1f,
            botAO: Float = 0.72f, topAO: Float = 1.05f
        ) {
            val bk = bucket(mat, custom, (latSegs + 1) * (lonSegs + 1))
            val lr = lin(r); val lg = lin(g); val lb = lin(b)
            val wcx = gx + cx; val wcy = gy + cy; val wcz = gz + cz
            val base = bk.vertCount
            for (la in 0..latSegs) {
                val phi = (la.toFloat() / latSegs - 0.5f) * PI.toFloat()
                val cp = cos(phi); val sp = sin(phi)
                val ao = botAO + (topAO - botAO) * ((sp + 1f) * 0.5f)
                for (lo in 0..lonSegs) {
                    val th = (lo.toFloat() / lonSegs) * TWO_PI
                    val ct = cos(th); val st = sin(th)
                    val nx = cp * ct; val ny = sp; val nz = cp * st
                    bk.pushVert(wcx + nx * rx, wcy + ny * ry, wcz + nz * rz, nx, ny, nz, lo.toFloat() / lonSegs, la.toFloat() / latSegs, lr * ao, lg * ao, lb * ao)
                }
            }
            val stride = lonSegs + 1
            for (la in 0 until latSegs) {
                for (lo in 0 until lonSegs) {
                    val i0 = base + la * stride + lo
                    bk.pushTriIdx(i0, i0 + 1, i0 + stride + 1)
                    bk.pushTriIdx(i0, i0 + stride + 1, i0 + stride)
                }
            }
        }

        /** Horizontal disc facing along -Z or +Z (ideal for concentric straw archery targets!). */
        fun addDiscFacingZ(
            mat: MatId, custom: CustomWorldMat = CustomWorldMat.NONE,
            cx: Float, cy: Float, cz: Float,
            radius: Float, segs: Int = 12,
            facingNorth: Boolean = true,
            r: Float = 1f, g: Float = 1f, b: Float = 1f
        ) {
            val bk = bucket(mat, custom, segs + 2)
            val lr = lin(r); val lg = lin(g); val lb = lin(b)
            val nz = if (facingNorth) -1f else 1f
            val wcx = gx + cx; val wcy = gy + cy; val wcz = gz + cz
            val center = bk.pushVert(wcx, wcy, wcz, 0f, 0f, nz, 0.5f, 0.5f, lr, lg, lb)
            var first = -1; var prev = -1
            for (i in 0 until segs) {
                val a = (i.toFloat() / segs) * TWO_PI
                val c = cos(a); val s = sin(a)
                val vi = bk.pushVert(wcx + c * radius, wcy + s * radius, wcz, 0f, 0f, nz, 0.5f + c * 0.5f, 0.5f + s * 0.5f, lr, lg, lb)
                if (first < 0) first = vi
                if (prev >= 0) {
                    if (facingNorth) bk.pushTriIdx(center, vi, prev) else bk.pushTriIdx(center, prev, vi)
                }
                prev = vi
            }
            if (prev >= 0 && first >= 0) {
                if (facingNorth) bk.pushTriIdx(center, first, prev) else bk.pushTriIdx(center, prev, first)
            }
        }

        fun addGableRoof(
            gableMat: MatId, roofMat: MatId,
            cx: Float, eaveY: Float, cz: Float,
            w: Float, d: Float, ridgeH: Float,
            overhang: Float = 0.34f,
            alongZ: Boolean = false
        ) {
            val hw = w * 0.5f; val hd = d * 0.5f
            val rY = eaveY + ridgeH
            val oh = overhang
            val eaveDrop = oh * (ridgeH / max(0.3f, if (alongZ) hw else hd)) * 0.85f
            val ey = eaveY - eaveDrop
            val uRoof = max(1.2f, (if (alongZ) d else w) * 0.52f)
            val vRoof = max(1.0f, hypot(if (alongZ) hw + oh else hd + oh, ridgeH) * 0.55f)
            if (!alongZ) {
                addQuad(roofMat, CustomWorldMat.NONE, cx - hw - oh, ey, cz + hd + oh, 0f, vRoof, cx + hw + oh, ey, cz + hd + oh, uRoof, vRoof, cx + hw + oh, rY, cz, uRoof, 0f, cx - hw - oh, rY, cz, 0f, 0f, aoA = 0.88f, aoB = 0.88f, aoC = 1.04f, aoD = 1.04f)
                addQuad(roofMat, CustomWorldMat.NONE, cx + hw + oh, ey, cz - hd - oh, 0f, vRoof, cx - hw - oh, ey, cz - hd - oh, uRoof, vRoof, cx - hw - oh, rY, cz, uRoof, 0f, cx + hw + oh, rY, cz, 0f, 0f, aoA = 0.88f, aoB = 0.88f, aoC = 1.04f, aoD = 1.04f)
                addTri(gableMat, CustomWorldMat.NONE, cx + hw, eaveY, cz + hd, 0f, 1f, cx + hw, eaveY, cz - hd, 1.4f, 1f, cx + hw, rY, cz, 0.7f, 0f)
                addTri(gableMat, CustomWorldMat.NONE, cx - hw, eaveY, cz - hd, 0f, 1f, cx - hw, eaveY, cz + hd, 1.4f, 1f, cx - hw, rY, cz, 0.7f, 0f)
                addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, cx, rY - 0.04f, cz, w + oh * 2f + 0.12f, 0.15f, 0.20f, 0.78f, 0.78f, 0.80f)
            } else {
                addQuad(roofMat, CustomWorldMat.NONE, cx + hw + oh, ey, cz - hd - oh, 0f, vRoof, cx + hw + oh, ey, cz + hd + oh, uRoof, vRoof, cx, rY, cz + hd + oh, uRoof, 0f, cx, rY, cz - hd - oh, 0f, 0f, aoA = 0.88f, aoB = 0.88f, aoC = 1.04f, aoD = 1.04f)
                addQuad(roofMat, CustomWorldMat.NONE, cx - hw - oh, ey, cz + hd + oh, 0f, vRoof, cx - hw - oh, ey, cz - hd - oh, uRoof, vRoof, cx, rY, cz - hd - oh, uRoof, 0f, cx, rY, cz + hd + oh, 0f, 0f, aoA = 0.88f, aoB = 0.88f, aoC = 1.04f, aoD = 1.04f)
                addTri(gableMat, CustomWorldMat.NONE, cx - hw, eaveY, cz + hd, 0f, 1f, cx + hw, eaveY, cz + hd, 1.4f, 1f, cx, rY, cz + hd, 0.7f, 0f)
                addTri(gableMat, CustomWorldMat.NONE, cx + hw, eaveY, cz - hd, 0f, 1f, cx - hw, eaveY, cz - hd, 1.4f, 1f, cx, rY, cz - hd, 0.7f, 0f)
                addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, cx, rY - 0.04f, cz, 0.20f, 0.15f, d + oh * 2f + 0.12f, 0.78f, 0.78f, 0.80f)
            }
        }

        fun addWindow(cx: Float, yBot: Float, cz: Float, w: Float, h: Float, facingAxis: Int) {
            val out = if (facingAxis == 0 || facingAxis == 2) 1f else -1f
            if (facingAxis == 0 || facingAxis == 1) {
                val fz = cz + out * 0.05f
                addBox(MatId.ROOF_SLATE, CustomWorldMat.NONE, cx, yBot + 0.08f, fz, w - 0.12f, h - 0.16f, 0.06f, 0.22f, 0.26f, 0.34f)
                addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, cx, yBot - 0.04f, fz + out * 0.05f, w + 0.16f, 0.12f, 0.15f, 0.94f, 0.92f, 0.88f)
                addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, cx, yBot + h - 0.06f, fz + out * 0.04f, w + 0.14f, 0.13f, 0.13f, 0.94f, 0.92f, 0.87f)
                addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, cx, yBot + 0.08f, fz + out * 0.04f, 0.06f, h - 0.16f, 0.05f)
                addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, cx, yBot + h * 0.56f, fz + out * 0.04f, w - 0.10f, 0.06f, 0.05f)
            } else {
                val fx = cx + out * 0.05f
                addBox(MatId.ROOF_SLATE, CustomWorldMat.NONE, fx, yBot + 0.08f, cz, 0.06f, h - 0.16f, w - 0.12f, 0.22f, 0.26f, 0.34f)
                addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, fx + out * 0.05f, yBot - 0.04f, cz, 0.15f, 0.12f, w + 0.16f, 0.94f, 0.92f, 0.88f)
                addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, fx + out * 0.04f, yBot + h - 0.06f, cz, 0.13f, 0.13f, w + 0.14f, 0.94f, 0.92f, 0.87f)
                addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, fx + out * 0.04f, yBot + 0.08f, cz, 0.05f, h - 0.16f, 0.06f)
                addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, fx + out * 0.04f, yBot + h * 0.56f, cz, 0.05f, 0.06f, w - 0.10f)
            }
        }

        fun addCourtyard(
            minX: Float, maxX: Float, minZ: Float, maxZ: Float,
            gateOnNorth: Boolean = false,
            sandArena: Boolean = false
        ) {
            resetOrigin()
            val nx = 14; val nz = 12
            val dx = (maxX - minX) / nx; val dz = (maxZ - minZ) / nz
            val lift = 0.085f; val skirtDrop = 0.45f
            val ys = Array(nz + 1) { iz -> FloatArray(nx + 1) { ix -> terrainY(minX + ix * dx, minZ + iz * dz) + lift } }
            for (iz in 0 until nz) {
                for (ix in 0 until nx) {
                    val x0 = minX + ix * dx; val x1 = x0 + dx
                    val z0 = minZ + iz * dz; val z1 = z0 + dz
                    val mx = (x0 + x1) * 0.5f; val mz = (z0 + z1) * 0.5f
                    val isEdge = ix == 0 || ix == nx - 1 || iz == 0 || iz == nz - 1
                    val inOvalArena = sandArena && ((mx / 12.2f) * (mx / 12.2f) + ((mz - 2.2f) / 7.8f) * ((mz - 2.2f) / 7.8f) < 1.0f)
                    val isLane = !sandArena && (abs(mx) < 2.65f || abs(mz - 1.2f) < 2.1f)
                    val useCobble = isEdge || isLane
                    val mat = if (useCobble) MatId.STONE_LIGHT else MatId.DIRT_ROAD
                    val custom = if (useCobble) CustomWorldMat.NONE else CustomWorldMat.DIRT_ROAD
                    val rCol = when {
                        inOvalArena -> 0.96f
                        useCobble -> 0.87f
                        else -> 0.90f
                    }
                    val gCol = when {
                        inOvalArena -> 0.89f
                        useCobble -> 0.85f
                        else -> 0.86f
                    }
                    val bCol = when {
                        inOvalArena -> 0.74f
                        useCobble -> 0.80f
                        else -> 0.78f
                    }
                    val u0 = (x0 - minX) * 0.36f; val u1 = (x1 - minX) * 0.36f
                    val v0 = (z0 - minZ) * 0.36f; val v1 = (z1 - minZ) * 0.36f
                    addQuad(mat, custom, x0, ys[iz + 1][ix], z1, u0, v1, x1, ys[iz + 1][ix + 1], z1, u1, v1, x1, ys[iz][ix + 1], z0, u1, v0, x0, ys[iz][ix], z0, u0, v0, rCol, gCol, bCol, 0.96f, 0.96f, 0.96f, 0.96f)
                }
            }
            for (ix in 0 until nx) {
                val x0 = minX + ix * dx; val x1 = x0 + dx
                addQuad(MatId.STONE_LIGHT, CustomWorldMat.NONE, x0, ys[nz][ix] - skirtDrop, maxZ, 0f, 0.5f, x1, ys[nz][ix + 1] - skirtDrop, maxZ, 1f, 0.5f, x1, ys[nz][ix + 1], maxZ, 1f, 0f, x0, ys[nz][ix], maxZ, 0f, 0f, 0.84f, 0.82f, 0.78f, 0.65f, 0.65f, 0.92f, 0.92f)
                addQuad(MatId.STONE_LIGHT, CustomWorldMat.NONE, x1, ys[0][ix + 1] - skirtDrop, minZ, 0f, 0.5f, x0, ys[0][ix] - skirtDrop, minZ, 1f, 0.5f, x0, ys[0][ix], minZ, 1f, 0f, x1, ys[0][ix + 1], minZ, 0f, 0f, 0.84f, 0.82f, 0.78f, 0.65f, 0.65f, 0.92f, 0.92f)
            }
            for (iz in 0 until nz) {
                val z0 = minZ + iz * dz; val z1 = z0 + dz
                addQuad(MatId.STONE_LIGHT, CustomWorldMat.NONE, maxX, ys[iz + 1][nx] - skirtDrop, z1, 0f, 0.5f, maxX, ys[iz][nx] - skirtDrop, z0, 1f, 0.5f, maxX, ys[iz][nx], z0, 1f, 0f, maxX, ys[iz + 1][nx], z1, 0f, 0f, 0.84f, 0.82f, 0.78f, 0.65f, 0.65f, 0.92f, 0.92f)
                addQuad(MatId.STONE_LIGHT, CustomWorldMat.NONE, minX, ys[iz][0] - skirtDrop, z0, 0f, 0.5f, minX, ys[iz + 1][0] - skirtDrop, z1, 1f, 0.5f, minX, ys[iz + 1][0], z1, 1f, 0f, minX, ys[iz][0], z0, 0f, 0f, 0.84f, 0.82f, 0.78f, 0.65f, 0.65f, 0.92f, 0.92f)
            }
            val apW = 3.2f
            val apZ0 = if (gateOnNorth) minZ - 3.6f else maxZ - 0.1f
            val apZ1 = if (gateOnNorth) minZ + 0.1f else maxZ + 3.6f
            val apDz = (apZ1 - apZ0) / 3f
            for (s in 0 until 3) {
                val za = apZ0 + s * apDz; val zb = za + apDz
                addQuad(
                    MatId.STONE_LIGHT, CustomWorldMat.NONE,
                    -apW, terrainY(-apW, zb) + lift, zb, 0f, (s + 1) * 0.65f,
                    apW, terrainY(apW, zb) + lift, zb, 2.2f, (s + 1) * 0.65f,
                    apW, terrainY(apW, za) + lift, za, 2.2f, s * 0.65f,
                    -apW, terrainY(-apW, za) + lift, za, 0f, s * 0.65f,
                    0.88f, 0.86f, 0.81f
                )
            }
        }

        fun addCurtainWall(x0: Float, z0: Float, x1: Float, z1: Float, wallH: Float = 2.05f, timberPalisade: Boolean = false) {
            resetOrigin()
            val len = hypot(x1 - x0, z1 - z0)
            val segs = max(2, (len / 2.6f).toInt())
            val isHoriz = abs(x1 - x0) >= abs(z1 - z0)
            val thick = if (timberPalisade) 0.52f else 0.66f
            for (i in 0 until segs) {
                val t0 = i.toFloat() / segs; val t1 = (i + 1).toFloat() / segs
                val mx = x0 + (x1 - x0) * ((t0 + t1) * 0.5f)
                val mz = z0 + (z1 - z0) * ((t0 + t1) * 0.5f)
                val segLen = len / segs + 0.08f
                val hA = terrainY(x0 + (x1 - x0) * t0, z0 + (z1 - z0) * t0)
                val hB = terrainY(x0 + (x1 - x0) * t1, z0 + (z1 - z0) * t1)
                val base = max(hA, hB) + 0.06f
                val skirt = (base - min(hA, hB)) + 0.95f
                val w = if (isHoriz) segLen else thick
                val d = if (isHoriz) thick else segLen
                addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, mx, base - skirt, mz, w + 0.10f, skirt + 0.56f, d + 0.10f, 0.88f, 0.86f, 0.82f)
                if (timberPalisade) {
                    addBox(MatId.TIMBER_BARN, CustomWorldMat.NONE, mx, base + 0.52f, mz, w, wallH - 0.52f, d, 0.86f, 0.78f, 0.66f)
                    addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, mx, base + wallH - 0.06f, mz, w + 0.12f, 0.16f, d + 0.12f)
                } else {
                    addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, mx, base + 0.50f, mz, w, wallH - 0.50f, d, 0.93f, 0.91f, 0.86f)
                    addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, mx, base + wallH - 0.04f, mz, w + 0.14f, 0.16f, d + 0.14f, 0.96f, 0.94f, 0.90f)
                    val mc = max(2, (segLen / 1.15f).toInt())
                    for (mi in 0 until mc) {
                        val f = (mi + 0.5f) / mc - 0.5f
                        val px = if (isHoriz) mx + f * segLen else mx
                        val pz = if (isHoriz) mz else mz + f * segLen
                        addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, px, base + wallH + 0.12f, pz, if (isHoriz) 0.56f else 0.34f, 0.46f, if (isHoriz) 0.34f else 0.56f, 0.95f, 0.93f, 0.89f)
                    }
                }
            }
        }

        fun addCornerBastion(lx: Float, lz: Float, roofMat: MatId = MatId.ROOF_SLATE) {
            val (hLo, hHi) = terrainRange(lx, lz, 1.75f, 1.75f)
            val baseY = hHi + 0.06f
            val skirt = (baseY - hLo) + 1.05f
            setOrigin(lx, baseY, lz)
            addCylinder(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, -skirt, 0f, 1.66f, 1.48f, skirt + 1.32f, 8, 0.90f, 0.88f, 0.83f)
            addCylinder(MatId.WALL_BRICK, CustomWorldMat.NONE, 0f, 1.30f, 0f, 1.38f, 1.34f, 2.25f, 8, 0.96f, 0.94f, 0.92f)
            addCylinder(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, 3.52f, 0f, 1.36f, 1.60f, 0.36f, 8, 0.95f, 0.93f, 0.88f)
            addCylinder(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, 3.86f, 0f, 1.60f, 1.60f, 0.68f, 8, 0.96f, 0.94f, 0.89f)
            addCylinder(roofMat, CustomWorldMat.NONE, 0f, 4.50f, 0f, 1.82f, 0.06f, 2.45f, 8)
            addEllipsoid(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, 0f, 6.96f, 0f, 0.13f, 0.13f, 0.13f, 3, 6)
            addCylinder(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, 0f, 7.08f, 0f, 0.038f, 0.015f, 0.48f, 6)
            resetOrigin()
            addShadowBlob(lx, lz, 2.5f)
        }

        fun addGatehouse(
            gateZ: Float,
            facingSouth: Boolean,
            bannerR: Float, bannerG: Float, bannerB: Float,
            roofMat: MatId = MatId.ROOF_SLATE
        ) {
            val (gLo, gHi) = terrainRange(0f, gateZ, 5.0f, 2.5f)
            val gBase = gHi + 0.06f
            val gSkirt = (gBase - gLo) + 1.05f
            val out = if (facingSouth) 1f else -1f
            setOrigin(0f, gBase, gateZ)
            for (sx in floatArrayOf(-1f, 1f)) {
                val tx = sx * 3.35f
                addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, tx, -gSkirt, 0f, 2.64f, gSkirt + 1.40f, 3.04f, 0.92f, 0.90f, 0.85f)
                addBox(MatId.WALL_BRICK, CustomWorldMat.NONE, tx, 1.38f, 0f, 2.38f, 2.90f, 2.78f)
                addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, tx, 4.24f, 0f, 2.68f, 0.26f, 3.08f, 0.95f, 0.93f, 0.88f)
                addWindow(tx, 2.30f, out * 1.40f, 0.72f, 1.15f, if (facingSouth) 0 else 1)
                addGableRoof(MatId.WALL_BRICK, roofMat, tx, 4.48f, 0f, 2.54f, 2.92f, 1.68f, overhang = 0.25f, alongZ = true)
                // Regimental colored garrison banners!
                addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, tx, 4.00f, out * 1.54f, 1.16f, 0.07f, 0.07f)
                addBox(MatId.CANVAS_COLOR, CustomWorldMat.NONE, tx, 2.12f, out * 1.52f, 0.94f, 1.88f, 0.05f, bannerR, bannerG, bannerB)
                addBox(MatId.CANVAS_COLOR, CustomWorldMat.NONE, tx, 2.88f, out * 1.56f, 0.44f, 0.42f, 0.03f, 0.95f, 0.80f, 0.24f)
            }
            addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, 2.72f, 0f, 4.55f, 0.42f, 2.60f, 0.94f, 0.92f, 0.87f)
            addBox(MatId.WALL_BRICK, CustomWorldMat.NONE, 0f, 3.12f, 0f, 4.45f, 1.16f, 2.42f)
            addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, 4.24f, 0f, 4.65f, 0.22f, 2.70f, 0.96f, 0.94f, 0.89f)
            for (mx in floatArrayOf(-1.65f, -0.55f, 0.55f, 1.65f)) {
                addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, mx, 4.46f, 1.14f, 0.60f, 0.54f, 0.34f, 0.96f, 0.94f, 0.90f)
                addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, mx, 4.46f, -1.14f, 0.60f, 0.54f, 0.34f, 0.96f, 0.94f, 0.90f)
            }
            // Gilded Emblem over arch
            addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, 0f, 3.22f, out * 1.28f, 1.08f, 0.94f, 0.14f)
            addBox(MatId.CANVAS_COLOR, CustomWorldMat.NONE, 0f, 3.32f, out * 1.34f, 0.82f, 0.72f, 0.08f, bannerR, bannerG, bannerB)
            // Raised portcullis grille
            addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0f, 2.22f, out * 0.70f, 4.00f, 0.10f, 0.09f)
            for (gi in -4..4) {
                addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, gi * 0.44f, 1.98f, out * 0.70f, 0.07f, 0.76f, 0.07f)
            }
            for (sx in floatArrayOf(-1f, 1f)) {
                addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, sx * 1.96f, 0.06f, -out * 0.55f, 0.16f, 2.55f, 1.44f, 0.68f, 0.58f, 0.48f)
            }
            resetOrigin()
            addShadowBlob(0f, gateZ, 4.2f)
        }

        fun addFlagstaff(lx: Float, lz: Float, r: Float, g: Float, b: Float) {
            val fy = terrainY(lx, lz) + 0.085f
            setOrigin(lx, fy, lz)
            addCylinder(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, -0.35f, 0f, 1.48f, 1.36f, 0.64f, 8, 0.95f, 0.93f, 0.88f)
            addCylinder(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, 0.28f, 0f, 0.86f, 0.72f, 0.48f, 8, 0.97f, 0.95f, 0.91f)
            addCylinder(MatId.TIMBER_BARN, CustomWorldMat.NONE, 0f, 0.74f, 0f, 0.082f, 0.050f, 6.65f, 7, 0.92f, 0.88f, 0.80f)
            addEllipsoid(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, 0f, 7.42f, 0f, 0.15f, 0.15f, 0.15f, 4, 7)
            addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0.90f, 6.96f, 0f, 1.82f, 0.06f, 0.06f)
            addBox(MatId.CANVAS_COLOR, CustomWorldMat.NONE, 0.92f, 5.54f, 0f, 1.68f, 1.40f, 0.05f, r, g, b)
            addBox(MatId.CANVAS_COLOR, CustomWorldMat.NONE, 0.92f, 6.04f, 0.03f, 0.70f, 0.42f, 0.03f, 0.96f, 0.80f, 0.24f)
            resetOrigin()
            addShadowBlob(lx, lz, 1.7f)
        }

        fun addStreetLamp(lx: Float, lz: Float) {
            val y = terrainY(lx, lz) + 0.085f
            setOrigin(lx, y, lz)
            addCylinder(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0f, -0.20f, 0f, 0.20f, 0.13f, 0.50f, 6)
            addCylinder(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0f, 0.28f, 0f, 0.07f, 0.052f, 2.30f, 6)
            addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0f, 2.54f, 0f, 0.34f, 0.08f, 0.34f)
            addBox(MatId.CANVAS_COLOR, CustomWorldMat.NONE, 0f, 2.62f, 0f, 0.26f, 0.36f, 0.26f, 1.0f, 0.92f, 0.68f)
            addCylinder(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0f, 2.98f, 0f, 0.22f, 0.03f, 0.20f, 6)
            resetOrigin()
        }

        fun addOak(lx: Float, lz: Float, scale: Float, seed: Int) {
            val y = terrainY(lx, lz)
            setOrigin(lx, y, lz)
            addCylinder(MatId.TREE_BARK, CustomWorldMat.NONE, 0f, -0.35f, 0f, 0.34f * scale, 0.20f * scale, 2.15f * scale, 7)
            val lobes = arrayOf(
                floatArrayOf(0f, 3.45f, 0f, 1.82f, 1.45f, 1.82f),
                floatArrayOf(-1.02f, 2.75f, 0.52f, 1.30f, 1.05f, 1.26f),
                floatArrayOf(1.10f, 2.82f, 0.40f, 1.28f, 1.04f, 1.24f),
                floatArrayOf(0.24f, 2.95f, -1.00f, 1.26f, 1.04f, 1.22f),
                floatArrayOf(-0.60f, 3.85f, -0.34f, 1.12f, 0.94f, 1.12f)
            )
            val shade = 0.88f + ((seed * 37) % 19) * 0.01f
            for (lb in lobes) {
                addEllipsoid(MatId.TREE_LEAVES, CustomWorldMat.NONE, lb[0] * scale, lb[1] * scale, lb[2] * scale, lb[3] * scale, lb[4] * scale, lb[5] * scale, 4, 7, 0.88f * shade, 0.96f * shade, 0.82f * shade, 0.68f, 1.06f)
            }
            resetOrigin()
            addShadowBlob(lx, lz, 2.85f * scale)
        }

        fun addShadowBlob(lx: Float, lz: Float, radius: Float) {
            val wx = ox + lx; val wz = oz + lz
            val y = renderedTerrainY(wx, wz) + 0.105f
            if (shadowSize + 30 > shadowArr.size) shadowArr = shadowArr.copyOf(shadowArr.size * 2)
            fun push(px: Float, py: Float, pz: Float, u: Float, v: Float) {
                shadowArr[shadowSize++] = px; shadowArr[shadowSize++] = py; shadowArr[shadowSize++] = pz
                shadowArr[shadowSize++] = u; shadowArr[shadowSize++] = v
            }
            push(wx - radius, y, wz - radius, -1f, -1f)
            push(wx - radius, y, wz + radius, -1f, 1f)
            push(wx + radius, y, wz + radius, 1f, 1f)
            push(wx - radius, y, wz - radius, -1f, -1f)
            push(wx + radius, y, wz + radius, 1f, 1f)
            push(wx + radius, y, wz - radius, 1f, -1f)
        }

        fun build(): WorldBarracksData {
            val chunks = ArrayList<WorldMatChunk>(buckets.size)
            for (b in buckets) {
                if (b.idxCount == 0) continue
                chunks.add(
                    WorldMatChunk(
                        mat = b.mat, customMat = b.custom,
                        verts = b.verts.copyOf(b.vertCount * VERTEX_FLOATS),
                        indices = b.indices.copyOf(b.idxCount),
                        cx = (b.minX + b.maxX) * 0.5f,
                        cy = (b.minY + b.maxY) * 0.5f,
                        cz = (b.minZ + b.maxZ) * 0.5f,
                        radius = sqrt((b.maxX - b.minX) * (b.maxX - b.minX) + (b.maxY - b.minY) * (b.maxY - b.minY) + (b.maxZ - b.minZ) * (b.maxZ - b.minZ)) * 0.5f + 1.5f
                    )
                )
            }
            return WorldBarracksData(chunks, shadowArr.copyOf(shadowSize))
        }
    }

    // =========================================================================
    // 1. ARCHERY TRAINING BARRACKS ("아노 궁수 훈련소") at (-98, +44)
    // =========================================================================
    fun buildArcheryBarracks(): WorldBarracksData {
        val m = CompoundMeshBuilder(WorldGeography.ARCHERY_BARRACKS_X, WorldGeography.ARCHERY_BARRACKS_Z)
        val wallX = 15.6f; val wallZN = -12.6f; val wallZS = 12.6f

        m.addCourtyard(-16.6f, 16.6f, -13.6f, 13.6f, gateOnNorth = true)

        // Stone-plinth & stout oak timber fortress palisade walls + 4 corner archery watchtowers
        m.addCurtainWall(-wallX, wallZS, wallX, wallZS, 2.20f, timberPalisade = true)
        m.addCurtainWall(-wallX, wallZN, -wallX, wallZS, 2.05f, timberPalisade = true)
        m.addCurtainWall(wallX, wallZN, wallX, wallZS, 2.05f, timberPalisade = true)
        m.addCurtainWall(-wallX, wallZN, -4.6f, wallZN, 2.05f, timberPalisade = true)
        m.addCurtainWall(4.6f, wallZN, wallX, wallZN, 2.05f, timberPalisade = true)

        m.addCornerBastion(-wallX, wallZN, MatId.ROOF_TERRACOTTA)
        m.addCornerBastion(wallX, wallZN, MatId.ROOF_TERRACOTTA)
        m.addCornerBastion(-wallX, wallZS, MatId.ROOF_TERRACOTTA)
        m.addCornerBastion(wallX, wallZS, MatId.ROOF_TERRACOTTA)

        // Fortified North Gatehouse facing the West Highway with Forest-Green & Gold Archery Banners!
        m.addGatehouse(wallZN, facingSouth = false, bannerR = 0.16f, bannerG = 0.54f, bannerB = 0.26f, roofMat = MatId.ROOF_TERRACOTTA)

        // West 2-Story Fletcher & Master Bowyer Hall (x = -10.8, z = -3.4)
        run {
            val hx = -10.4f; val hz = -3.6f; val hw = 6.2f; val hd = 11.4f
            val (hLo, hHi) = m.terrainRange(hx, hz, hw * 0.55f, hd * 0.55f)
            val baseY = hHi + 0.08f; val skirt = (baseY - hLo) + 1.05f
            m.setOrigin(hx, baseY, hz)
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, -skirt, 0f, hw + 0.45f, skirt + 0.52f, hd + 0.45f, 0.92f, 0.90f, 0.85f)
            m.addBox(MatId.WALL_BRICK, CustomWorldMat.NONE, 0f, 0.50f, 0f, hw, 2.15f, hd)
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, 2.60f, 0f, hw + 0.28f, 0.18f, hd + 0.28f)
            m.addBox(MatId.WALL_CREAM, CustomWorldMat.NONE, 0f, 2.74f, 0f, hw + 0.14f, 2.18f, hd + 0.14f)
            // Timber framing posts & front archery lodge entrance facing East (+X)
            for (pz in floatArrayOf(-5.4f, -1.8f, 1.8f, 5.4f)) {
                m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, hw * 0.5f + 0.06f, 2.74f, pz, 0.16f, 2.18f, 0.18f)
            }
            m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, hw * 0.5f + 0.04f, 0.52f, 0f, 0.18f, 1.98f, 1.86f, 0.65f, 0.56f, 0.46f)
            for (wz in floatArrayOf(-3.6f, 3.6f)) {
                m.addWindow(hw * 0.5f, 1.02f, wz, 0.96f, 1.08f, 2)
                m.addWindow(hw * 0.5f + 0.07f, 3.22f, wz, 1.04f, 1.24f, 2)
            }
            m.addWindow(hw * 0.5f + 0.07f, 3.22f, 0f, 1.12f, 1.26f, 2)
            m.addGableRoof(MatId.WALL_CREAM, MatId.ROOF_TERRACOTTA, 0f, 4.90f, 0f, hw + 0.14f, hd + 0.14f, 2.45f, overhang = 0.38f, alongZ = true)
            // Brick fletching hearth chimneys
            for (cz in floatArrayOf(-3.2f, 3.2f)) {
                m.addBox(MatId.WALL_BRICK, CustomWorldMat.NONE, -1.4f, 5.1f, cz, 0.72f, 2.85f, 0.72f)
                m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, -1.4f, 7.90f, cz, 0.90f, 0.18f, 0.90f)
            }
            m.resetOrigin()
            m.addShadowBlob(hx, hz, 4.8f)
        }

        // East Bowyer's Arrow Depot & Covered Longbow Rack Shed (x = 10.6, z = -5.4)
        run {
            val sx = 10.6f; val sz = -5.4f; val sw = 5.4f; val sd = 7.4f
            val (sLo, sHi) = m.terrainRange(sx, sz, sw * 0.55f, sd * 0.55f)
            val sBase = sHi + 0.06f; val sSkirt = (sBase - sLo) + 0.95f
            m.setOrigin(sx, sBase, sz)
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, -sSkirt, 0f, sw + 0.35f, sSkirt + 0.42f, sd + 0.35f, 0.92f, 0.90f, 0.85f)
            m.addBox(MatId.WALL_CREAM, CustomWorldMat.NONE, 0f, 0.40f, 0f, sw, 2.35f, sd)
            m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, -sw * 0.5f - 0.04f, 0.44f, 0f, 0.16f, 1.92f, 2.05f, 0.65f, 0.56f, 0.46f)
            m.addWindow(-sw * 0.5f, 0.96f, -2.35f, 0.88f, 1.04f, 3)
            m.addWindow(-sw * 0.5f, 0.96f, 2.35f, 0.88f, 1.04f, 3)
            m.addGableRoof(MatId.WALL_CREAM, MatId.ROOF_TERRACOTTA, 0f, 2.74f, 0f, sw, sd, 1.78f, overhang = 0.34f, alongZ = true)
            m.resetOrigin()
            m.addShadowBlob(sx, sz, 3.6f)
        }

        // Timber Bow Racks & Arrow Quiver Barrels flanking the Firing Line!
        for (rx in floatArrayOf(-5.8f, 6.2f)) {
            val ry = m.terrainY(rx, -4.6f) + 0.085f
            m.setOrigin(rx, ry, -4.6f)
            m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, -0.82f, 0f, 0f, 0.10f, 1.24f, 0.44f)
            m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0.82f, 0f, 0f, 0.10f, 1.24f, 0.44f)
            m.addBox(MatId.TIMBER_BARN, CustomWorldMat.NONE, 0f, 0.24f, 0f, 1.72f, 0.08f, 0.34f)
            m.addBox(MatId.TIMBER_BARN, CustomWorldMat.NONE, 0f, 1.04f, 0f, 1.72f, 0.08f, 0.20f)
            // Upright yew longbows resting along rack
            for (k in -2..2) {
                m.addCylinder(MatId.TIMBER_BARN, CustomWorldMat.NONE, k * 0.30f, 0.22f, 0.05f, 0.022f, 0.018f, 1.38f, 5, 0.72f, 0.52f, 0.30f)
            }
            // Arrow quiver barrel beside rack
            m.addCylinder(MatId.TIMBER_BARN, CustomWorldMat.NONE, 1.32f, 0f, 0f, 0.24f, 0.22f, 0.76f, 8, 0.76f, 0.62f, 0.46f)
            m.addCylinder(MatId.CANVAS_COLOR, CustomWorldMat.NONE, 1.32f, 0.74f, 0f, 0.18f, 0.22f, 0.28f, 7, 0.94f, 0.92f, 0.86f) // White arrow fletching plumes!
            m.resetOrigin()
        }

        // Covered Wooden Firing-Line Pavilion Roof spanning x ∈ [-10.5, +10.5] at z = +0.8 (Archers stand at z = +1.4 shooting south to z = +10.2!)
        run {
            val py = m.terrainY(0f, 0.8f) + 0.085f
            m.setOrigin(0f, py, 0.8f)
            for (px in floatArrayOf(-10.2f, -5.1f, 0f, 5.1f, 10.2f)) {
                m.addCylinder(MatId.TIMBER_DARK, CustomWorldMat.NONE, px, -0.15f, -0.95f, 0.11f, 0.10f, 2.75f, 6)
                m.addCylinder(MatId.TIMBER_DARK, CustomWorldMat.NONE, px, -0.15f, 0.95f, 0.11f, 0.10f, 2.48f, 6)
            }
            // Sloped timber canopy sheltering the firing line
            m.addQuad(MatId.ROOF_TERRACOTTA, CustomWorldMat.NONE, -10.8f, 2.38f, 1.35f, 0f, 1.4f, 10.8f, 2.38f, 1.35f, 8.5f, 1.4f, 10.8f, 2.72f, -1.35f, 8.5f, 0f, -10.8f, 2.72f, -1.35f, 0f, 0f)
            m.addBox(MatId.TIMBER_BARN, CustomWorldMat.NONE, 0f, 0.06f, 1.08f, 20.6f, 0.14f, 0.24f, 0.82f, 0.72f, 0.58f) // Low wooden shooting line curb
            m.resetOrigin()
        }

        // 8 Concentric Red/White/Gold Straw Archery Bullseye Targets at z = +10.2 + Timber Arrow Backstop Berm!
        val targetXs = floatArrayOf(-9.6f, -6.9f, -4.2f, -1.5f, 1.5f, 4.2f, 6.9f, 9.6f)
        for (tx in targetXs) {
            val ty = m.terrainY(tx, 10.2f) + 0.085f
            m.setOrigin(tx, ty, 10.2f)
            // Sturdy timber tripod easel
            m.addCylinder(MatId.TIMBER_DARK, CustomWorldMat.NONE, -0.36f, -0.12f, 0.05f, 0.05f, 0.045f, 1.68f, 5)
            m.addCylinder(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0.36f, -0.12f, 0.05f, 0.05f, 0.045f, 1.68f, 5)
            m.addCylinder(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0f, -0.12f, 0.56f, 0.05f, 0.045f, 1.60f, 5)
            // Thick straw target boss + concentric white / crimson / gold bullseye rings facing North (-Z toward archers!)
            m.addBox(MatId.WHEAT_GOLD, CustomWorldMat.NONE, 0f, 0.68f, 0.06f, 1.08f, 1.08f, 0.28f, 0.92f, 0.84f, 0.56f)
            m.addDiscFacingZ(MatId.CANVAS_COLOR, CustomWorldMat.NONE, 0f, 1.22f, -0.10f, 0.52f, 14, facingNorth = true, r = 0.96f, g = 0.95f, b = 0.92f)
            m.addDiscFacingZ(MatId.CANVAS_COLOR, CustomWorldMat.NONE, 0f, 1.22f, -0.115f, 0.36f, 14, facingNorth = true, r = 0.82f, g = 0.16f, b = 0.16f)
            m.addDiscFacingZ(MatId.CANVAS_COLOR, CustomWorldMat.NONE, 0f, 1.22f, -0.130f, 0.22f, 12, facingNorth = true, r = 0.96f, g = 0.95f, b = 0.92f)
            m.addDiscFacingZ(MatId.CANVAS_COLOR, CustomWorldMat.NONE, 0f, 1.22f, -0.145f, 0.11f, 10, facingNorth = true, r = 0.98f, g = 0.80f, b = 0.18f)
            m.resetOrigin()
            m.addShadowBlob(tx, 10.2f, 0.72f)
        }
        // Timber-and-straw arrow backstop wall behind the targets
        run {
            val by = m.terrainY(0f, 11.4f) + 0.085f
            m.setOrigin(0f, by, 11.4f)
            m.addBox(MatId.TIMBER_BARN, CustomWorldMat.NONE, 0f, -0.25f, 0f, 22.8f, 2.25f, 0.42f, 0.74f, 0.62f, 0.48f)
            m.resetOrigin()
        }

        // Ceremonial Forest-Green & Gold Archery Guild Flagstaff + Gas Lamps + Shade Oaks
        m.addFlagstaff(0f, -5.6f, 0.16f, 0.54f, 0.26f)
        for (lp in arrayOf(floatArrayOf(-3.2f, -10.4f), floatArrayOf(3.2f, -10.4f), floatArrayOf(-6.4f, -1.2f), floatArrayOf(6.4f, -1.2f))) {
            m.addStreetLamp(lp[0], lp[1])
        }
        m.addOak(-18.2f, -14.2f, 1.18f, 11); m.addOak(18.2f, -14.2f, 1.15f, 23)
        m.addOak(-18.2f, 14.2f, 1.22f, 41); m.addOak(18.2f, 14.2f, 1.16f, 59)

        return m.build()
    }

    // =========================================================================
    // 2. SPEARMAN / PIKEMAN BARRACKS ("아노 창병 병영") at (-98, -34)
    // =========================================================================
    fun buildSpearmanBarracks(): WorldBarracksData {
        val m = CompoundMeshBuilder(WorldGeography.SPEAR_BARRACKS_X, WorldGeography.SPEAR_BARRACKS_Z)
        val wallX = 15.6f; val wallZN = -12.6f; val wallZS = 12.6f

        m.addCourtyard(-16.6f, 16.6f, -13.6f, 13.6f, gateOnNorth = false)

        // Crenellated Stone Fortress Perimeter Walls + 4 Corner Watch Bastions + South Gatehouse (Royal Blue & Gold!)
        m.addCurtainWall(-wallX, wallZN, wallX, wallZN, 2.22f)
        m.addCurtainWall(-wallX, wallZN, -wallX, wallZS, 2.12f)
        m.addCurtainWall(wallX, wallZN, wallX, wallZS, 2.12f)
        m.addCurtainWall(-wallX, wallZS, -4.6f, wallZS, 2.12f)
        m.addCurtainWall(4.6f, wallZS, wallX, wallZS, 2.12f)

        m.addCornerBastion(-wallX, wallZN); m.addCornerBastion(wallX, wallZN)
        m.addCornerBastion(-wallX, wallZS); m.addCornerBastion(wallX, wallZS)
        m.addGatehouse(wallZS, facingSouth = true, bannerR = 0.16f, bannerG = 0.34f, bannerB = 0.72f)

        // Monumental 2-Story Spearman Garrison Hall & Pike Belfry Tower on North Side (z = -7.6)
        run {
            val hallZ = -7.6f; val mainW = 15.4f; val mainD = 5.6f; val wingW = 3.8f; val wingD = 7.2f; val wingX = 7.5f
            val (hLo, hHi) = m.terrainRange(0f, hallZ, 9.6f, 4.2f)
            val baseY = hHi + 0.08f; val skirt = (baseY - hLo) + 1.15f
            val plinthTop = 0.56f; val groundH = 2.12f; val upperH = 2.24f; val eaveY = plinthTop + groundH + upperH
            m.setOrigin(0f, baseY, hallZ)

            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, -skirt, 0f, mainW + 0.54f, skirt + plinthTop, mainD + 0.54f, 0.93f, 0.91f, 0.86f)
            m.addBox(MatId.WALL_BRICK, CustomWorldMat.NONE, 0f, plinthTop, 0f, mainW, groundH, mainD)
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, plinthTop + groundH - 0.08f, 0f, mainW + 0.34f, 0.20f, mainD + 0.34f)
            m.addBox(MatId.WALL_CREAM, CustomWorldMat.NONE, 0f, plinthTop + groundH + 0.08f, 0f, mainW, upperH, mainD)
            for (sx in floatArrayOf(-1f, 1f)) {
                m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, sx * wingX, -skirt, 0.45f, wingW + 0.44f, skirt + plinthTop, wingD + 0.44f, 0.93f, 0.91f, 0.86f)
                m.addBox(MatId.WALL_BRICK, CustomWorldMat.NONE, sx * wingX, plinthTop, 0.45f, wingW, groundH, wingD)
                m.addBox(MatId.WALL_CREAM, CustomWorldMat.NONE, sx * wingX, plinthTop + groundH + 0.08f, 0.45f, wingW, upperH + 0.14f, wingD)
                m.addGableRoof(MatId.WALL_CREAM, MatId.ROOF_SLATE, sx * wingX, eaveY + 0.14f, 0.45f, wingW, wingD, 2.25f, overhang = 0.35f, alongZ = true)
                m.addWindow(sx * wingX, plinthTop + 0.48f, 0.45f + wingD * 0.5f, 1.24f, 1.12f, 0)
                m.addWindow(sx * wingX, plinthTop + groundH + 0.46f, 0.45f + wingD * 0.5f, 1.28f, 1.32f, 0)
            }
            m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0f, plinthTop, mainD * 0.5f + 0.05f, 2.05f, 1.95f, 0.18f, 0.65f, 0.56f, 0.46f)
            for (wx in floatArrayOf(-4.2f, -2.4f, 2.4f, 4.2f)) {
                m.addWindow(wx, plinthTop + 0.48f, mainD * 0.5f, 0.88f, 1.10f, 0)
                m.addWindow(wx, plinthTop + groundH + 0.46f, mainD * 0.5f, 0.92f, 1.28f, 0)
            }
            m.addGableRoof(MatId.WALL_CREAM, MatId.ROOF_SLATE, 0f, eaveY, 0f, mainW, mainD, 2.62f, overhang = 0.42f, alongZ = false)

            // Central Belfry & Royal Blue Pennant Spire
            val tb = eaveY + 1.40f
            m.addBox(MatId.WALL_BRICK, CustomWorldMat.NONE, 0f, tb, 0f, 2.42f, 2.55f, 2.42f)
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, tb + 2.52f, 0f, 2.74f, 0.22f, 2.74f)
            m.addCylinder(MatId.ROOF_COPPER, CustomWorldMat.NONE, 0f, tb + 2.72f, 0f, 1.48f, 0.06f, 2.35f, 8)
            m.addEllipsoid(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, 0f, tb + 5.10f, 0f, 0.16f, 0.16f, 0.16f, 3, 6)
            m.addCylinder(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, 0f, tb + 5.24f, 0f, 0.045f, 0.02f, 1.35f, 6)
            m.addBox(MatId.CANVAS_COLOR, CustomWorldMat.NONE, 0.62f, tb + 5.98f, 0f, 1.22f, 0.54f, 0.05f, 0.16f, 0.34f, 0.72f)
            m.resetOrigin()
        }

        // West Pike & Spear Armoury + Upright Spear Racks!
        run {
            val ax = -11.4f; val az = 2.0f; val aw = 4.6f; val ad = 8.4f
            val (aLo, aHi) = m.terrainRange(ax, az, aw * 0.55f, ad * 0.55f)
            val aBase = aHi + 0.06f; val aSkirt = (aBase - aLo) + 0.95f
            m.setOrigin(ax, aBase, az)
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, -aSkirt, 0f, aw + 0.40f, aSkirt + 0.46f, ad + 0.40f, 0.92f, 0.90f, 0.85f)
            m.addBox(MatId.WALL_BRICK, CustomWorldMat.NONE, 0f, 0.44f, 0f, aw, 2.36f, ad)
            m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, aw * 0.5f + 0.04f, 0.46f, 0f, 0.16f, 1.96f, 2.10f, 0.65f, 0.56f, 0.46f)
            m.addWindow(aw * 0.5f, 0.96f, -2.6f, 0.90f, 1.06f, 2)
            m.addWindow(aw * 0.5f, 0.96f, 2.6f, 0.90f, 1.06f, 2)
            m.addGableRoof(MatId.WALL_BRICK, MatId.ROOF_TERRACOTTA, 0f, 2.78f, 0f, aw, ad, 1.82f, overhang = 0.34f, alongZ = true)
            m.resetOrigin()
        }

        // Helper for Pure Spear/Pike Racks (long ash poles + gleaming steel spearheads!)
        fun addSpearRack(lx: Float, lz: Float) {
            val y = m.terrainY(lx, lz) + 0.085f
            m.setOrigin(lx, y, lz)
            m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0f, 0f, -0.92f, 0.44f, 1.24f, 0.10f)
            m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0f, 0f, 0.92f, 0.44f, 1.24f, 0.10f)
            m.addBox(MatId.TIMBER_BARN, CustomWorldMat.NONE, 0f, 0.18f, 0f, 0.36f, 0.08f, 1.90f)
            m.addBox(MatId.TIMBER_BARN, CustomWorldMat.NONE, 0f, 1.10f, 0f, 0.18f, 0.08f, 1.90f)
            for (k in -3..3) {
                val rz = k * 0.24f
                m.addCylinder(MatId.TIMBER_BARN, CustomWorldMat.NONE, 0.05f, 0.18f, rz, 0.022f, 0.020f, 1.82f, 5, 0.64f, 0.50f, 0.34f)
                m.addCylinder(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0.05f, 1.98f, rz, 0.032f, 0.006f, 0.40f, 5, 0.92f, 0.94f, 0.98f)
            }
            m.resetOrigin()
        }
        addSpearRack(-8.45f, -0.6f); addSpearRack(-8.45f, 4.4f)
        addSpearRack(13.6f, -1.8f); addSpearRack(13.6f, 1.6f)

        // East Royal Blue Campaign Command Tent + 6 Heavy Straw Thrusting Pell Targets!
        run {
            val tx = 9.4f; val tz = -0.2f
            val ty = m.terrainY(tx, tz) + 0.085f
            m.setOrigin(tx, ty, tz)
            m.addBox(MatId.TIMBER_BARN, CustomWorldMat.NONE, 0f, -0.18f, 0f, 4.4f, 0.28f, 5.2f, 0.84f, 0.74f, 0.60f)
            for (px in floatArrayOf(-1.90f, 1.90f)) {
                for (pz in floatArrayOf(-2.25f, 2.25f)) {
                    m.addCylinder(MatId.TIMBER_DARK, CustomWorldMat.NONE, px, 0.08f, pz, 0.07f, 0.06f, 2.05f, 6)
                }
            }
            m.addBox(MatId.CANVAS_COLOR, CustomWorldMat.NONE, 1.88f, 0.10f, 0f, 0.08f, 1.92f, 4.50f, 0.94f, 0.90f, 0.82f)
            m.addBox(MatId.CANVAS_COLOR, CustomWorldMat.NONE, 0f, 0.10f, -2.22f, 3.80f, 1.92f, 0.08f, 0.94f, 0.90f, 0.82f)
            val tw = 4.15f; val td = 4.90f; val eY = 2.02f; val rY = 3.36f
            m.addQuad(MatId.CANVAS_COLOR, CustomWorldMat.NONE, -tw * 0.5f, eY, td * 0.5f, 0f, 1f, -tw * 0.5f, eY, -td * 0.5f, 2f, 1f, 0f, rY, -td * 0.5f, 2f, 0f, 0f, rY, td * 0.5f, 0f, 0f, 0.16f, 0.34f, 0.72f)
            m.addQuad(MatId.CANVAS_COLOR, CustomWorldMat.NONE, tw * 0.5f, eY, -td * 0.5f, 0f, 1f, tw * 0.5f, eY, td * 0.5f, 2f, 1f, 0f, rY, td * 0.5f, 2f, 0f, 0f, rY, -td * 0.5f, 0f, 0f, 0.16f, 0.34f, 0.72f)
            m.addTri(MatId.CANVAS_COLOR, CustomWorldMat.NONE, -tw * 0.5f, eY, td * 0.5f, 0f, 1f, tw * 0.5f, eY, td * 0.5f, 1f, 1f, 0f, rY, td * 0.5f, 0.5f, 0f, 0.94f, 0.90f, 0.82f)
            m.addTri(MatId.CANVAS_COLOR, CustomWorldMat.NONE, tw * 0.5f, eY, -td * 0.5f, 0f, 1f, -tw * 0.5f, eY, -td * 0.5f, 1f, 1f, 0f, rY, -td * 0.5f, 0.5f, 0f, 0.94f, 0.90f, 0.82f)
            m.resetOrigin()
            m.addShadowBlob(tx, tz, 3.2f)
        }
        // 6 Padded Timber-and-Straw Spear-Thrusting Pell Posts (spearmen thrust straight into these!)
        for (dx in floatArrayOf(8.0f, 10.6f, 13.2f)) {
            for (dz in floatArrayOf(5.0f, 8.2f)) {
                val dy = m.terrainY(dx, dz) + 0.085f
                m.setOrigin(dx, dy, dz)
                m.addCylinder(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0f, -0.10f, 0f, 0.25f, 0.19f, 0.26f, 8)
                m.addCylinder(MatId.TIMBER_BARN, CustomWorldMat.NONE, 0f, 0.14f, 0f, 0.10f, 0.09f, 1.62f, 6)
                m.addCylinder(MatId.WHEAT_GOLD, CustomWorldMat.NONE, 0f, 0.78f, 0f, 0.25f, 0.23f, 0.74f, 8, 0.90f, 0.82f, 0.56f)
                m.addCylinder(MatId.CANVAS_COLOR, CustomWorldMat.NONE, 0f, 1.06f, 0f, 0.255f, 0.245f, 0.16f, 8, 0.18f, 0.36f, 0.74f)
                m.resetOrigin()
                m.addShadowBlob(dx, dz, 0.65f)
            }
        }

        m.addFlagstaff(0f, 1.8f, 0.16f, 0.34f, 0.72f)
        for (lp in arrayOf(floatArrayOf(-3.1f, 11.2f), floatArrayOf(3.1f, 11.2f), floatArrayOf(-5.6f, 2.2f), floatArrayOf(5.6f, 2.2f))) {
            m.addStreetLamp(lp[0], lp[1])
        }
        m.addOak(-18.2f, 14.4f, 1.18f, 17); m.addOak(18.2f, 14.4f, 1.20f, 31)
        m.addOak(-18.2f, -14.2f, 1.15f, 47); m.addOak(18.2f, -14.2f, 1.22f, 63)

        return m.build()
    }

    // =========================================================================
    // 3. CAVALRY TRAINING GROUNDS & STABLES ("아노 기병 훈련소") at (+98, -82)
    // =========================================================================
    fun buildCavalryBarracks(): WorldBarracksData {
        val m = CompoundMeshBuilder(WorldGeography.CAVALRY_BARRACKS_X, WorldGeography.CAVALRY_BARRACKS_Z)
        val wallX = 17.6f; val wallZN = -14.0f; val wallZS = 14.0f

        m.addCourtyard(-18.6f, 18.6f, -15.0f, 15.0f, gateOnNorth = false, sandArena = true)

        // Imperial Stone Perimeter Walls + 4 Corner Bastions + South Gatehouse (Royal Gold & Burgundy Pennants!)
        m.addCurtainWall(-wallX, wallZN, wallX, wallZN, 2.15f)
        m.addCurtainWall(-wallX, wallZN, -wallX, wallZS, 2.08f)
        m.addCurtainWall(wallX, wallZN, wallX, wallZS, 2.08f)
        m.addCurtainWall(-wallX, wallZS, -4.6f, wallZS, 2.08f)
        m.addCurtainWall(4.6f, wallZS, wallX, wallZS, 2.08f)

        m.addCornerBastion(-wallX, wallZN); m.addCornerBastion(wallX, wallZN)
        m.addCornerBastion(-wallX, wallZS); m.addCornerBastion(wallX, wallZS)
        m.addGatehouse(wallZS, facingSouth = true, bannerR = 0.56f, bannerG = 0.14f, bannerB = 0.24f)

        // Monumental 2-Story Royal Cavalry Stables & Horseman Quarters along North Side (z = -9.6)
        run {
            val sz = -9.6f; val sw = 21.6f; val sd = 5.4f
            val (sLo, sHi) = m.terrainRange(0f, sz, sw * 0.52f, sd * 0.55f)
            val baseY = sHi + 0.08f; val skirt = (baseY - sLo) + 1.15f
            val plinthTop = 0.46f; val groundH = 2.38f; val upperH = 1.88f; val eaveY = plinthTop + groundH + upperH
            m.setOrigin(0f, baseY, sz)

            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, -skirt, 0f, sw + 0.54f, skirt + plinthTop, sd + 0.54f, 0.93f, 0.91f, 0.86f)
            m.addBox(MatId.WALL_BRICK, CustomWorldMat.NONE, 0f, plinthTop, 0f, sw, groundH, sd)
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, plinthTop + groundH - 0.06f, 0f, sw + 0.34f, 0.18f, sd + 0.34f)
            m.addBox(MatId.WALL_CREAM, CustomWorldMat.NONE, 0f, plinthTop + groundH + 0.08f, 0f, sw, upperH, sd)

            // 6 Dark-Oak Horse Stall Doors along the Ground-Floor Stables Facade!
            for (sx in floatArrayOf(-8.2f, -5.0f, -1.8f, 1.8f, 5.0f, 8.2f)) {
                m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, sx, plinthTop + 0.04f, sd * 0.5f + 0.04f, 1.72f, 2.02f, 0.16f, 0.58f, 0.46f, 0.36f)
                m.addBox(MatId.TIMBER_BARN, CustomWorldMat.NONE, sx, plinthTop + 0.06f, sd * 0.5f + 0.10f, 1.48f, 1.06f, 0.08f, 0.78f, 0.64f, 0.48f) // Lower Dutch stall door
                m.addWindow(sx, plinthTop + groundH + 0.36f, sd * 0.5f, 1.02f, 1.12f, 0)
            }
            // Steep Charcoal-Slate Stable Roof + Central Hayloft Gable + Gilded Equestrian Cupola!
            m.addGableRoof(MatId.WALL_CREAM, MatId.ROOF_SLATE, 0f, eaveY, 0f, sw, sd, 2.65f, overhang = 0.44f, alongZ = false)
            m.addBox(MatId.WALL_CREAM, CustomWorldMat.NONE, 0f, eaveY - 0.20f, 0.45f, 4.2f, 1.95f, sd + 0.42f)
            m.addGableRoof(MatId.WALL_CREAM, MatId.ROOF_SLATE, 0f, eaveY + 1.72f, 0.45f, 4.2f, sd + 0.42f, 1.75f, overhang = 0.32f, alongZ = true)
            m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0f, eaveY + 0.12f, sd * 0.5f + 0.70f, 1.48f, 1.38f, 0.10f, 0.56f, 0.44f, 0.34f) // Hayloft shutter
            m.addCylinder(MatId.ROOF_COPPER, CustomWorldMat.NONE, 0f, eaveY + 3.25f, 0.15f, 0.92f, 0.06f, 1.95f, 8)
            m.addEllipsoid(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, 0f, eaveY + 5.24f, 0.15f, 0.16f, 0.16f, 0.16f, 3, 6)
            m.addCylinder(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, 0f, eaveY + 5.38f, 0.15f, 0.04f, 0.015f, 0.95f, 6)
            m.resetOrigin()
        }

        // West Farrier's Forge, Oak Water Trough, Hay Bales & Jousting Lance Racks!
        run {
            val fx = -14.2f; val fz = 1.8f; val fw = 3.8f; val fd = 6.8f
            val (fLo, fHi) = m.terrainRange(fx, fz, fw * 0.55f, fd * 0.55f)
            val fBase = fHi + 0.06f; val fSkirt = (fBase - fLo) + 0.95f
            m.setOrigin(fx, fBase, fz)
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, -fSkirt, 0f, fw + 0.36f, fSkirt + 0.44f, fd + 0.36f, 0.92f, 0.90f, 0.85f)
            m.addBox(MatId.WALL_BRICK, CustomWorldMat.NONE, 0f, 0.42f, 0f, fw, 2.28f, fd)
            m.addGableRoof(MatId.WALL_BRICK, MatId.ROOF_TERRACOTTA, 0f, 2.68f, 0f, fw, fd, 1.65f, overhang = 0.32f, alongZ = true)
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, -0.95f, 0.42f, -1.8f, 0.96f, 4.85f, 0.96f, 0.84f, 0.82f, 0.78f)
            m.resetOrigin()

            // Golden hay stacks & water trough near stables
            val hy = m.terrainY(13.8f, -3.6f) + 0.085f
            m.setOrigin(13.8f, hy, -3.6f)
            m.addBox(MatId.WHEAT_GOLD, CustomWorldMat.NONE, 0f, 0f, 0f, 1.65f, 0.92f, 1.25f, 0.94f, 0.86f, 0.56f)
            m.addBox(MatId.WHEAT_GOLD, CustomWorldMat.NONE, 0.15f, 0.90f, 0.05f, 1.25f, 0.78f, 1.02f, 0.96f, 0.88f, 0.58f)
            m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, -0.2f, 0f, 2.15f, 0.95f, 0.56f, 2.25f, 0.56f, 0.46f, 0.36f) // Horse trough
            m.addBox(MatId.ROOF_COPPER, CustomWorldMat.NONE, -0.2f, 0.44f, 2.15f, 0.75f, 0.08f, 2.02f, 0.24f, 0.58f, 0.72f) // Water shimmer
            m.resetOrigin()
        }

        // White-Painted Oval Equestrian Riding & Jousting Ring Fence (center (0, 2.2), rx = 11.4, rz = 7.4)
        run {
            val rx = 11.4f; val rz = 7.4f; val cz = 2.2f
            val posts = 28
            for (i in 0 until posts) {
                val a0 = (i.toFloat() / posts) * TWO_PI
                val a1 = ((i + 1).toFloat() / posts) * TWO_PI
                val x0 = cos(a0) * rx; val z0 = cz + sin(a0) * rz
                val x1 = cos(a1) * rx; val z1 = cz + sin(a1) * rz
                // Leave a crisp 4.2m wide arena gate gap on the South side facing the Gatehouse!
                if (z0 > cz + rz * 0.86f && abs((x0 + x1) * 0.5f) < 2.2f) continue
                val y0 = m.terrainY(x0, z0) + 0.085f
                val y1 = m.terrainY(x1, z1) + 0.085f
                m.resetOrigin()
                m.addBox(MatId.CANVAS_COLOR, CustomWorldMat.NONE, x0, y0 - 0.15f, z0, 0.15f, 1.12f, 0.15f, 0.94f, 0.92f, 0.88f)
                // Upper & lower horizontal white timber arena rails
                val mx = (x0 + x1) * 0.5f; val mz = (z0 + z1) * 0.5f; val my = (y0 + y1) * 0.5f
                val dx = x1 - x0; val dz = z1 - z0
                val segLen = hypot(dx, dz)
                val nx = -dz / max(0.01f, segLen) * 0.045f
                val nz = dx / max(0.01f, segLen) * 0.045f
                for (rh in floatArrayOf(0.42f, 0.82f)) {
                    m.addQuad(MatId.CANVAS_COLOR, CustomWorldMat.NONE, x0 + nx, y0 + rh, z0 + nz, 0f, 1f, x1 + nx, y1 + rh, z1 + nz, 1f, 1f, x1 + nx, y1 + rh + 0.11f, z1 + nz, 1f, 0f, x0 + nx, y0 + rh + 0.11f, z0 + nz, 0f, 0f, 0.95f, 0.93f, 0.89f)
                    m.addQuad(MatId.CANVAS_COLOR, CustomWorldMat.NONE, x1 - nx, y1 + rh, z1 - nz, 0f, 1f, x0 - nx, y0 + rh, z0 - nz, 1f, 1f, x0 - nx, y0 + rh + 0.11f, z0 - nz, 1f, 0f, x1 - nx, y1 + rh + 0.11f, z1 - nz, 0f, 0f, 0.92f, 0.90f, 0.86f)
                    m.addQuad(MatId.CANVAS_COLOR, CustomWorldMat.NONE, x0 - nx, y0 + rh + 0.11f, z0 - nz, 0f, 1f, x1 - nx, y1 + rh + 0.11f, z1 - nz, 1f, 1f, x1 + nx, y1 + rh + 0.11f, z1 + nz, 1f, 0f, x0 + nx, y0 + rh + 0.11f, z0 + nz, 0f, 0f, 0.97f, 0.95f, 0.91f)
                }
                if (i == 0) { val unused = my + mx + mz } // keep variables cleanly used
            }
            // Central Jousting Tilt Barrier & Spinning Quintain Training Targets inside the oval!
            val cy0 = m.terrainY(0f, cz) + 0.085f
            m.setOrigin(0f, cy0, cz)
            m.addBox(MatId.TIMBER_BARN, CustomWorldMat.NONE, 0f, 0.04f, 0f, 8.8f, 0.86f, 0.24f, 0.88f, 0.82f, 0.72f)
            m.addBox(MatId.CANVAS_COLOR, CustomWorldMat.NONE, 0f, 0.88f, 0f, 9.0f, 0.14f, 0.30f, 0.58f, 0.14f, 0.24f)
            for (qx in floatArrayOf(-5.6f, 5.6f)) {
                m.addCylinder(MatId.TIMBER_DARK, CustomWorldMat.NONE, qx, -0.10f, 0f, 0.11f, 0.09f, 2.05f, 6)
                m.addBox(MatId.TIMBER_BARN, CustomWorldMat.NONE, qx, 1.56f, 0f, 1.48f, 0.12f, 0.12f)
                m.addBox(MatId.CANVAS_COLOR, CustomWorldMat.NONE, qx - 0.62f, 1.32f, 0f, 0.08f, 0.56f, 0.44f, 0.58f, 0.14f, 0.24f) // Quintain target paddle
                m.addEllipsoid(MatId.WHEAT_GOLD, CustomWorldMat.NONE, qx + 0.65f, 1.38f, 0f, 0.18f, 0.24f, 0.18f, 3, 6) // Counterweight sandbag
            }
            m.resetOrigin()

            // Low Striped Cavalry Jumping Hurdles along the North & South straightaways of the riding track!
            for (hz in floatArrayOf(cz - 4.7f, cz + 4.7f)) {
                val hy = m.terrainY(0f, hz) + 0.085f
                m.setOrigin(0f, hy, hz)
                m.addBox(MatId.CANVAS_COLOR, CustomWorldMat.NONE, 0f, 0f, -1.05f, 0.18f, 0.92f, 0.18f, 0.95f, 0.93f, 0.88f)
                m.addBox(MatId.CANVAS_COLOR, CustomWorldMat.NONE, 0f, 0f, 1.05f, 0.18f, 0.92f, 0.18f, 0.95f, 0.93f, 0.88f)
                m.addBox(MatId.CANVAS_COLOR, CustomWorldMat.NONE, 0f, 0.44f, 0f, 0.14f, 0.14f, 2.20f, 0.58f, 0.14f, 0.24f)
                m.addBox(MatId.CANVAS_COLOR, CustomWorldMat.NONE, 0f, 0.72f, 0f, 0.14f, 0.14f, 2.20f, 0.95f, 0.93f, 0.88f)
                m.resetOrigin()
            }
        }

        // Royal Burgundy & Gold Cavalry Standard Flagstaff + Gas Lamps + Shade Oaks
        m.addFlagstaff(0f, -4.6f, 0.56f, 0.14f, 0.24f)
        for (lp in arrayOf(floatArrayOf(-3.4f, 12.2f), floatArrayOf(3.4f, 12.2f), floatArrayOf(-12.8f, -5.2f), floatArrayOf(12.8f, -5.2f))) {
            m.addStreetLamp(lp[0], lp[1])
        }
        m.addOak(-20.2f, 15.6f, 1.20f, 13); m.addOak(20.2f, 15.6f, 1.18f, 29)
        m.addOak(-20.2f, -15.4f, 1.16f, 43); m.addOak(20.2f, -15.4f, 1.22f, 67)

        return m.build()
    }
}
