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

data class WorldCattleRanchData(
    val matChunks: List<WorldMatChunk>,
    val shadowVerts: FloatArray,
    val waterVerts: FloatArray
)

/**
 * Ultra-Precision Anno 1800 Old World Cattle Ranch ("아노 소 목장")
 * Sited immediately outside the locked village's southeast sheep pasture border
 * at (CATTLE_RANCH_X = 98, CATTLE_RANCH_Z = 44), strictly outside ±72 x ±62.
 *
 * Features:
 * - 100% GPU-terrain-conforming grazing paddocks, trampled farmyard earth & split-rail oak fences
 * - Authentic Anno 1800 half-timbered & red-brick Dairy Cattle Barn with steep slate roof,
 *   louvered ridge cupola, hayloft hoist beam, milking veranda & round stone silage silo
 * - Wind-powered timber Farm Water Pump (12-blade wheel & tail vane) feeding a long wooden
 *   cattle drinking trough filled with live animated water (exact 5-float/vertex OCEAN_FS format)
 * - 16 Anatomically Sculpted 3D Cattle: Holstein-Friesian black-and-white dairy cows (with saddle
 *   spots & udders), warm chestnut-brown Swiss/Hereford cattle, broad-shouldered horned bulls,
 *   and calves in 4 lifelike poses (grazing, standing alert, drinking at trough, resting in shade)
 * - Covered hay-bale shelter, stacked golden hay bales, tin/copper milk churns, spoked hay cart,
 *   ranch archway entrance gate, and shade-casting European pasture oak trees
 */
object WorldCattleRanchBuilder {

    private const val VERTEX_FLOATS = 11
    private const val TWO_PI = (PI * 2.0).toFloat()
    private const val MAX_VERTS_PER_CHUNK = 24000

    private fun lin(c: Float): Float = c.coerceIn(0f, 1f).pow(2.2f)

    /** Exact GPU Tier-0 terrain height matching WorldExpansionRenderer (fast-cached in WorldGeography). */
    private fun renderedTerrainY(px: Float, pz: Float): Float = WorldGeography.renderedTerrainY(px, pz)

    enum class CowBreed { HOLSTEIN, BROWN_SWISS, HEREFORD_BULL, HOLSTEIN_CALF, BROWN_CALF }

    const val WINDPUMP_LOCAL_X = -3.8f
    const val WINDPUMP_LOCAL_Z = -2.2f
    const val WINDPUMP_TOWER_H = 5.45f
    const val WINDPUMP_HUB_OFFSET_Y = 0.40f

    data class WindpumpUnitMesh(
        val metalVerts: FloatArray,
        val vaneVerts: FloatArray
    )

    /** Exact world-space hub pivot (x, y, z) on top of the Cattle Ranch windpump trestle tower. */
    fun windpumpWorldPivot(): FloatArray {
        val ox = WorldGeography.CATTLE_RANCH_X
        val oz = WorldGeography.CATTLE_RANCH_Z
        var hi = Float.NEGATIVE_INFINITY
        for (sx in floatArrayOf(-1f, 0f, 1f)) {
            for (sz in floatArrayOf(-1f, 0f, 1f)) {
                val h = renderedTerrainY(
                    ox + WINDPUMP_LOCAL_X + sx * 1.25f,
                    oz + WINDPUMP_LOCAL_Z + sz * 1.25f
                )
                if (h > hi) hi = h
            }
        }
        val pumpBaseY = hi + 0.04f
        val origX = ox + WINDPUMP_LOCAL_X
        val origZ = oz + WINDPUMP_LOCAL_Z
        val origY = pumpBaseY + WINDPUMP_TOWER_H + WINDPUMP_HUB_OFFSET_Y
        val ls = WorldGeography.OUTER_LANDMARK_SCALE
        val newX = ox + WINDPUMP_LOCAL_X * ls
        val newZ = oz + WINDPUMP_LOCAL_Z * ls
        val newY = renderedTerrainY(newX, newZ) + (origY - renderedTerrainY(origX, origZ)) * ls
        return floatArrayOf(newX, newY, newZ)
    }

    /** Exact pasture turf elevation matching addPastureTurfBed() so living cows' hooves stay planted on the grass! */
    fun cowGroundY(worldX: Float, worldZ: Float): Float {
        val lx = worldX - WorldGeography.CATTLE_RANCH_X
        val lz = worldZ - WorldGeography.CATTLE_RANCH_Z
        val x0 = -18.0f; val x1 = 18.0f; val z0 = -15.0f; val z1 = 15.0f
        val ex = min(lx - x0, x1 - lx)
        val ez = min(lz - z0, z1 - lz)
        val de = min(ex, ez)
        val lift = if (de <= 0.01f) -0.14f
        else if (de < 1.35f) -0.14f + 0.24f * (de / 1.35f)
        else 0.10f
        return renderedTerrainY(worldX, worldZ) + lift
    }

    private class RanchMeshBuilder(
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
                val idx = vertCount
                val o = idx * VERTEX_FLOATS
                verts[o] = px; verts[o + 1] = py; verts[o + 2] = pz
                verts[o + 3] = nx; verts[o + 4] = ny; verts[o + 5] = nz
                verts[o + 6] = u; verts[o + 7] = v
                verts[o + 8] = cr; verts[o + 9] = cg; verts[o + 10] = cb
                vertCount++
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
        private var shadowArr = FloatArray(512 * 5)
        private var shadowSize = 0
        private var waterArr = FloatArray(128 * 5)
        private var waterSize = 0

        // Local transform stack for rotated cattle, barn wings, carts, etc.
        private var gx = ox
        private var gy = 0f
        private var gz = oz
        private var gCos = 1f
        private var gSin = 0f
        private var uvBoneOffsetV = 0f

        fun setUvBoneOffset(vOff: Float) {
            uvBoneOffsetV = vOff
        }

        fun setGroup(lx: Float, ly: Float, lz: Float, rotY: Float = 0f) {
            gx = ox + lx
            gy = ly
            gz = oz + lz
            gCos = cos(rotY)
            gSin = sin(rotY)
        }

        fun resetGroup() {
            gx = ox; gy = 0f; gz = oz
            gCos = 1f; gSin = 0f
        }

        private fun wx(x: Float, z: Float) = gx + x * gCos + z * gSin
        private fun wy(y: Float) = gy + y
        private fun wz(x: Float, z: Float) = gz - x * gSin + z * gCos

        fun terrainY(lx: Float, lz: Float): Float = renderedTerrainY(ox + lx, oz + lz)

        fun terrainRange(cx: Float, cz: Float, hw: Float, hd: Float): Pair<Float, Float> {
            var lo = Float.POSITIVE_INFINITY
            var hi = Float.NEGATIVE_INFINITY
            for (sx in floatArrayOf(-1f, 0f, 1f)) {
                for (sz in floatArrayOf(-1f, 0f, 1f)) {
                    val h = terrainY(cx + sx * hw, cz + sz * hd)
                    if (h < lo) lo = h
                    if (h > hi) hi = h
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
            val wax = wx(ax, az); val way = wy(ay); val waz = wz(ax, az)
            val wbx = wx(bx, bz); val wby = wy(by); val wbz = wz(bx, bz)
            val wcx = wx(cx, cz); val wcy = wy(cy); val wcz = wz(cx, cz)
            val wdx = wx(dx, dz); val wdy = wy(dy); val wdz = wz(dx, dz)
            val ux = wbx - wax; val uy = wby - way; val uz = wbz - waz
            val vx = wcx - wax; val vy = wcy - way; val vz = wcz - waz
            var nx = uy * vz - uz * vy
            var ny = uz * vx - ux * vz
            var nz = ux * vy - uy * vx
            val len = sqrt(nx * nx + ny * ny + nz * nz)
            if (len > 1e-6f) { nx /= len; ny /= len; nz /= len } else { ny = 1f }
            val lr = lin(r); val lg = lin(g); val lb = lin(b)
            val vo = uvBoneOffsetV
            val i0 = bk.pushVert(wax, way, waz, nx, ny, nz, au, av + vo, lr * aoA, lg * aoA, lb * aoA)
            val i1 = bk.pushVert(wbx, wby, wbz, nx, ny, nz, bu, bv + vo, lr * aoB, lg * aoB, lb * aoB)
            val i2 = bk.pushVert(wcx, wcy, wcz, nx, ny, nz, cu, cv + vo, lr * aoC, lg * aoC, lb * aoC)
            val i3 = bk.pushVert(wdx, wdy, wdz, nx, ny, nz, du, dv + vo, lr * aoD, lg * aoD, lb * aoD)
            bk.pushTriIdx(i0, i1, i2)
            bk.pushTriIdx(i0, i2, i3)
        }

        fun addTri(
            mat: MatId, custom: CustomWorldMat = CustomWorldMat.NONE,
            ax: Float, ay: Float, az: Float, au: Float, av: Float,
            bx: Float, by: Float, bz: Float, bu: Float, bv: Float,
            cx: Float, cy: Float, cz: Float, cu: Float, cv: Float,
            r: Float = 1f, g: Float = 1f, b: Float = 1f,
            aoA: Float = 1f, aoB: Float = 1f, aoC: Float = 1f
        ) {
            val bk = bucket(mat, custom, 3)
            val wax = wx(ax, az); val way = wy(ay); val waz = wz(ax, az)
            val wbx = wx(bx, bz); val wby = wy(by); val wbz = wz(bx, bz)
            val wcx = wx(cx, cz); val wcy = wy(cy); val wcz = wz(cx, cz)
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
            val ux = if (uScale > 0f) uScale else max(0.35f, w * 0.45f)
            val uz = if (uScale > 0f) uScale else max(0.35f, d * 0.45f)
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
            segs: Int = 10,
            r: Float = 1f, g: Float = 1f, b: Float = 1f,
            capTop: Boolean = true,
            uScale: Float = 1.6f, vScale: Float = 1.0f
        ) {
            val bk = bucket(mat, custom, segs * 4 + 4)
            val lr = lin(r); val lg = lin(g); val lb = lin(b)
            val y1 = yBot + h
            val dr = rBot - rTop
            val slopeLen = sqrt(h * h + dr * dr).coerceAtLeast(1e-4f)
            val nyS = dr / slopeLen
            val nrS = h / slopeLen
            val baseIdx = bk.vertCount
            for (i in 0..segs) {
                val frac = i.toFloat() / segs
                val a = frac * TWO_PI
                val ca = cos(a); val sa = sin(a)
                val lnx = ca * nrS; val lnz = sa * nrS
                val wnx = lnx * gCos + lnz * gSin
                val wnz = -lnx * gSin + lnz * gCos
                val lxB = cx + ca * rBot; val lzB = cz + sa * rBot
                val lxT = cx + ca * rTop; val lzT = cz + sa * rTop
                bk.pushVert(wx(lxB, lzB), wy(yBot), wz(lxB, lzB), wnx, nyS, wnz, frac * uScale, vScale + uvBoneOffsetV, lr * 0.78f, lg * 0.78f, lb * 0.78f)
                bk.pushVert(wx(lxT, lzT), wy(y1), wz(lxT, lzT), wnx, nyS, wnz, frac * uScale, uvBoneOffsetV, lr * 1.0f, lg * 1.0f, lb * 1.0f)
            }
            for (i in 0 until segs) {
                val v0 = baseIdx + i * 2
                bk.pushTriIdx(v0, v0 + 1, v0 + 2)
                bk.pushTriIdx(v0 + 2, v0 + 1, v0 + 3)
            }
            if (capTop && rTop > 0.01f) {
                val cIdx = bk.pushVert(wx(cx, cz), wy(y1), wz(cx, cz), 0f, 1f, 0f, 0.5f, 0.5f + uvBoneOffsetV, lr, lg, lb)
                val rimStart = bk.vertCount
                for (i in 0..segs) {
                    val a = (i.toFloat() / segs) * TWO_PI
                    val ca = cos(a); val sa = sin(a)
                    val lxT = cx + ca * rTop; val lzT = cz + sa * rTop
                    bk.pushVert(wx(lxT, lzT), wy(y1), wz(lxT, lzT), 0f, 1f, 0f, 0.5f + ca * 0.5f, 0.5f + sa * 0.5f + uvBoneOffsetV, lr * 0.96f, lg * 0.96f, lb * 0.96f)
                }
                for (i in 0 until segs) {
                    bk.pushTriIdx(cIdx, rimStart + i + 1, rimStart + i)
                }
            }
        }

        /** Horizontal cylinder oriented along local Z (great for cow torsos, hay rolls, barrels, cart axles!). */
        fun addCylinderAlongZ(
            mat: MatId, custom: CustomWorldMat = CustomWorldMat.NONE,
            cx: Float, cy: Float, z0: Float, z1: Float,
            r0: Float, r1: Float,
            segs: Int = 10,
            r: Float = 1f, g: Float = 1f, b: Float = 1f,
            capEnds: Boolean = true
        ) {
            val bk = bucket(mat, custom, segs * 4 + 8)
            val lr = lin(r); val lg = lin(g); val lb = lin(b)
            val baseIdx = bk.vertCount
            for (i in 0..segs) {
                val frac = i.toFloat() / segs
                val a = frac * TWO_PI
                val ca = cos(a); val sa = sin(a)
                val ao = 0.74f + (sa * 0.5f + 0.5f) * 0.28f
                val wnx = ca * gCos
                val wnz = -ca * gSin
                val lx0 = cx + ca * r0; val ly0 = cy + sa * r0
                val lx1 = cx + ca * r1; val ly1 = cy + sa * r1
                bk.pushVert(wx(lx0, z0), wy(ly0), wz(lx0, z0), wnx, sa, wnz, frac * 2f, uvBoneOffsetV, lr * ao, lg * ao, lb * ao)
                bk.pushVert(wx(lx1, z1), wy(ly1), wz(lx1, z1), wnx, sa, wnz, frac * 2f, 1f + uvBoneOffsetV, lr * ao, lg * ao, lb * ao)
            }
            for (i in 0 until segs) {
                val v0 = baseIdx + i * 2
                bk.pushTriIdx(v0, v0 + 2, v0 + 1)
                bk.pushTriIdx(v0 + 1, v0 + 2, v0 + 3)
            }
            if (capEnds) {
                val c0 = bk.pushVert(wx(cx, z0), wy(cy), wz(cx, z0), -gSin, 0f, -gCos, 0.5f, 0.5f + uvBoneOffsetV, lr * 0.88f, lg * 0.88f, lb * 0.88f)
                val s0 = bk.vertCount
                for (i in 0..segs) {
                    val a = (i.toFloat() / segs) * TWO_PI
                    val ca = cos(a); val sa = sin(a)
                    bk.pushVert(wx(cx + ca * r0, z0), wy(cy + sa * r0), wz(cx + ca * r0, z0), -gSin, 0f, -gCos, 0.5f + ca * 0.5f, 0.5f + sa * 0.5f + uvBoneOffsetV, lr * 0.84f, lg * 0.84f, lb * 0.84f)
                }
                for (i in 0 until segs) bk.pushTriIdx(c0, s0 + i, s0 + i + 1)

                val c1 = bk.pushVert(wx(cx, z1), wy(cy), wz(cx, z1), gSin, 0f, gCos, 0.5f, 0.5f + uvBoneOffsetV, lr * 0.90f, lg * 0.90f, lb * 0.90f)
                val s1 = bk.vertCount
                for (i in 0..segs) {
                    val a = (i.toFloat() / segs) * TWO_PI
                    val ca = cos(a); val sa = sin(a)
                    bk.pushVert(wx(cx + ca * r1, z1), wy(cy + sa * r1), wz(cx + ca * r1, z1), gSin, 0f, gCos, 0.5f + ca * 0.5f, 0.5f + sa * 0.5f + uvBoneOffsetV, lr * 0.86f, lg * 0.86f, lb * 0.86f)
                }
                for (i in 0 until segs) bk.pushTriIdx(c1, s1 + i + 1, s1 + i)
            }
        }

        fun addEllipsoid(
            mat: MatId, custom: CustomWorldMat = CustomWorldMat.NONE,
            cx: Float, cy: Float, cz: Float,
            rx: Float, ry: Float, rz: Float,
            rings: Int = 5, segs: Int = 8,
            r: Float = 1f, g: Float = 1f, b: Float = 1f
        ) {
            val bk = bucket(mat, custom, (rings + 1) * (segs + 1))
            val lr = lin(r); val lg = lin(g); val lb = lin(b)
            val baseIdx = bk.vertCount
            for (ir in 0..rings) {
                val v = ir.toFloat() / rings
                val phi = (v - 0.5f) * PI.toFloat()
                val cp = cos(phi); val sp = sin(phi)
                val ao = 0.70f + (sp * 0.5f + 0.5f) * 0.32f
                for (iseg in 0..segs) {
                    val u = iseg.toFloat() / segs
                    val theta = u * TWO_PI
                    val ct = cos(theta); val st = sin(theta)
                    val lnx = cp * ct; val lny = sp; val lnz = cp * st
                    val wnx = lnx * gCos + lnz * gSin
                    val wnz = -lnx * gSin + lnz * gCos
                    val lx = cx + lnx * rx
                    val ly = cy + lny * ry
                    val lz = cz + lnz * rz
                    bk.pushVert(wx(lx, lz), wy(ly), wz(lx, lz), wnx, lny, wnz, u * 2f, v * 2f, lr * ao, lg * ao, lb * ao)
                }
            }
            val stride = segs + 1
            for (ir in 0 until rings) {
                for (iseg in 0 until segs) {
                    val v0 = baseIdx + ir * stride + iseg
                    val v1 = v0 + 1
                    val v2 = v0 + stride
                    val v3 = v2 + 1
                    bk.pushTriIdx(v0, v2, v1)
                    bk.pushTriIdx(v1, v2, v3)
                }
            }
        }

        /** Oriented capsule/segment between two local 3D points (for curved horns, legs, necks, tails, cross-braces!). */
        fun addRod(
            mat: MatId, custom: CustomWorldMat = CustomWorldMat.NONE,
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            r0: Float, r1: Float,
            segs: Int = 6,
            r: Float = 1f, g: Float = 1f, b: Float = 1f
        ) {
            val dx = x1 - x0; val dy = y1 - y0; val dz = z1 - z0
            val len = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(1e-4f)
            val tx = dx / len; val ty = dy / len; val tz = dz / len
            // Pick perpendicular basis (uVec, vVec)
            val refX = if (abs(ty) < 0.9f) 0f else 1f
            val refY = if (abs(ty) < 0.9f) 1f else 0f
            val refZ = 0f
            var ux = ty * refZ - tz * refY
            var uy = tz * refX - tx * refZ
            var uz = tx * refY - ty * refX
            val uLen = sqrt(ux * ux + uy * uy + uz * uz).coerceAtLeast(1e-4f)
            ux /= uLen; uy /= uLen; uz /= uLen
            val vx = ty * uz - tz * uy
            val vy = tz * ux - tx * uz
            val vz = tx * uy - ty * ux

            val bk = bucket(mat, custom, (segs + 1) * 2)
            val lr = lin(r); val lg = lin(g); val lb = lin(b)
            val baseIdx = bk.vertCount
            for (i in 0..segs) {
                val frac = i.toFloat() / segs
                val a = frac * TWO_PI
                val ca = cos(a); val sa = sin(a)
                val lnx = ux * ca + vx * sa
                val lny = uy * ca + vy * sa
                val lnz = uz * ca + vz * sa
                val wnx = lnx * gCos + lnz * gSin
                val wnz = -lnx * gSin + lnz * gCos
                val ao = 0.74f + (lny * 0.5f + 0.5f) * 0.28f
                val px0 = x0 + lnx * r0; val py0 = y0 + lny * r0; val pz0 = z0 + lnz * r0
                val px1 = x1 + lnx * r1; val py1 = y1 + lny * r1; val pz1 = z1 + lnz * r1
                bk.pushVert(wx(px0, pz0), wy(py0), wz(px0, pz0), wnx, lny, wnz, frac, 1f + uvBoneOffsetV, lr * ao, lg * ao, lb * ao)
                bk.pushVert(wx(px1, pz1), wy(py1), wz(px1, pz1), wnx, lny, wnz, frac, uvBoneOffsetV, lr * ao, lg * ao, lb * ao)
            }
            for (i in 0 until segs) {
                val v0 = baseIdx + i * 2
                bk.pushTriIdx(v0, v0 + 2, v0 + 1)
                bk.pushTriIdx(v0 + 1, v0 + 2, v0 + 3)
            }
        }

        /** Steep Anno 1800 Pitched Gable Roof matching the locked village barns & cottages. */
        fun addGableRoof(
            wallMat: MatId, roofMat: MatId,
            cx: Float, yBot: Float, cz: Float,
            w: Float, d: Float, h: Float,
            overhang: Float = 0.42f,
            alongZ: Boolean = true
        ) {
            val hw = w * 0.5f; val hd = d * 0.5f
            val yTop = yBot + h
            if (alongZ) {
                val xL = cx - hw - overhang; val xR = cx + hw + overhang
                val zF = cz + hd + overhang; val zB = cz - hd - overhang
                val uL = max(1f, d * 0.55f); val vL = max(1f, sqrt((hw + overhang) * (hw + overhang) + h * h) * 0.55f)
                addQuad(roofMat, CustomWorldMat.NONE, xL, yBot, zB, 0f, vL, xL, yBot, zF, uL, vL, cx, yTop, zF, uL, 0f, cx, yTop, zB, 0f, 0f, 1f, 1f, 1f, 0.84f, 0.84f, 1.02f, 1.02f)
                addQuad(roofMat, CustomWorldMat.NONE, xR, yBot, zF, 0f, vL, xR, yBot, zB, uL, vL, cx, yTop, zB, uL, 0f, cx, yTop, zF, 0f, 0f, 1f, 1f, 1f, 0.84f, 0.84f, 1.02f, 1.02f)
                addTri(wallMat, CustomWorldMat.NONE, cx - hw, yBot, cz + hd, 0f, 1f, cx + hw, yBot, cz + hd, 1f, 1f, cx, yTop, cz + hd, 0.5f, 0f, 1f, 1f, 1f, 0.86f, 0.86f, 0.98f)
                addTri(wallMat, CustomWorldMat.NONE, cx + hw, yBot, cz - hd, 0f, 1f, cx - hw, yBot, cz - hd, 1f, 1f, cx, yTop, cz - hd, 0.5f, 0f, 1f, 1f, 1f, 0.86f, 0.86f, 0.98f)
            } else {
                val xL = cx - hw - overhang; val xR = cx + hw + overhang
                val zF = cz + hd + overhang; val zB = cz - hd - overhang
                val uL = max(1f, w * 0.55f); val vL = max(1f, sqrt((hd + overhang) * (hd + overhang) + h * h) * 0.55f)
                addQuad(roofMat, CustomWorldMat.NONE, xL, yBot, zF, 0f, vL, xR, yBot, zF, uL, vL, xR, yTop, cz, uL, 0f, xL, yTop, cz, 0f, 0f, 1f, 1f, 1f, 0.84f, 0.84f, 1.02f, 1.02f)
                addQuad(roofMat, CustomWorldMat.NONE, xR, yBot, zB, 0f, vL, xL, yBot, zB, uL, vL, xL, yTop, cz, uL, 0f, xR, yTop, cz, 0f, 0f, 1f, 1f, 1f, 0.84f, 0.84f, 1.02f, 1.02f)
                addTri(wallMat, CustomWorldMat.NONE, cx + hw, yBot, cz + hd, 0f, 1f, cx + hw, yBot, cz - hd, 1f, 1f, cx + hw, yTop, cz, 0.5f, 0f, 1f, 1f, 1f, 0.86f, 0.86f, 0.98f)
                addTri(wallMat, CustomWorldMat.NONE, cx - hw, yBot, cz - hd, 0f, 1f, cx - hw, yBot, cz + hd, 1f, 1f, cx - hw, yTop, cz, 0.5f, 0f, 1f, 1f, 1f, 0.86f, 0.86f, 0.98f)
            }
        }

        /**
         * High-resolution 1024px tiled lush pasture meadow turf & clover bed (MatId.PASTURE_GROUND)
         * matching the locked Anno 1800 village pastures 1:1.
         * Conforms seamlessly to renderedTerrainY(), tucks its outer fence perimeter gently below
         * grade to eliminate floating edges/Z-fighting, and softly tints organic farmyard wear & AO.
         */
        fun addPastureTurfBed(
            x0: Float, x1: Float, z0: Float, z1: Float,
            barnX: Float, barnZ: Float,
            verandaZ: Float,
            pumpX: Float, pumpZ: Float,
            trX: Float, trZ: Float,
            shedX: Float, shedZ: Float,
            gateX: Float, gateZ: Float
        ) {
            resetGroup()
            val bk = bucket(MatId.PASTURE_GROUND, CustomWorldMat.NONE, 640)
            val subX = 24
            val subZ = 20
            val w = x1 - x0
            val d = z1 - z0
            val uRepeat = 7.6f
            val vRepeat = 6.4f

            fun edgeLift(lx: Float, lz: Float): Float {
                val ex = min(lx - x0, x1 - lx)
                val ez = min(lz - z0, z1 - lz)
                val de = min(ex, ez)
                // Smoothly tuck the perimeter right beneath the fence line so zero floating edges ever appear
                return if (de <= 0.01f) -0.14f
                else if (de < 1.35f) -0.14f + 0.24f * (de / 1.35f)
                else 0.10f
            }

            fun vertexTint(lx: Float, lz: Float): FloatArray {
                val wave = sin(lx * 0.28f + lz * 0.24f + 1.4f) * 0.5f + 0.5f
                val micro = cos(lx * 0.85f - lz * 0.72f) * 0.035f

                // Soft organic trodden-loam warmth right in front of milking veranda, gate, pump & watering trough
                val dVeranda = hypot((lx - barnX) * 0.72f, (lz - (verandaZ + 1.35f)) * 0.95f)
                val dGate = hypot((lx - (gateX + 2.2f)) * 0.75f, (lz - gateZ) * 0.85f)
                val dPump = hypot(lx - pumpX, lz - pumpZ)
                val dTrough = hypot((lx - (trX + 0.8f)) * 0.95f, (lz - trZ) * 0.58f)
                val dShed = hypot((lx - shedX) * 0.72f, (lz - shedZ) * 0.88f)

                val yardWear = (1f - ((dVeranda - 1.5f) / 4.2f).coerceIn(0f, 1f)) * 0.42f
                val gateWear = (1f - ((dGate - 1.2f) / 3.8f).coerceIn(0f, 1f)) * 0.36f
                val pumpWear = (1f - ((dPump - 1.0f) / 2.4f).coerceIn(0f, 1f)) * 0.34f
                val troughWear = (1f - ((dTrough - 1.2f) / 2.5f).coerceIn(0f, 1f)) * 0.28f
                val wear = max(max(yardWear, gateWear), max(pumpWear, troughWear)).coerceIn(0f, 0.52f)
                val hayWarm = (1f - ((dShed - 2.0f) / 3.2f).coerceIn(0f, 1f)) * 0.24f

                // Rich lush European clover-meadow green with gentle organic earth/hay warmth
                var sr = 0.90f + wave * 0.10f + micro
                var sg = 0.98f + wave * 0.08f + micro * 0.8f
                var sb = 0.82f + wave * 0.08f + micro * 0.6f
                sr = sr + (1.10f - sr) * wear + hayWarm * 0.14f
                sg = sg + (0.88f - sg) * wear + hayWarm * 0.06f
                sb = sb + (0.74f - sb) * wear - hayWarm * 0.05f

                // Crisp contact AO along outer fences & building bases
                val fenceEdge = min(min(lx - x0, x1 - lx), min(lz - z0, z1 - lz))
                val fenceAo = 0.86f + 0.14f * (fenceEdge / 1.4f).coerceIn(0f, 1f)
                val dBarn = hypot((lx - barnX) * 0.70f, (lz - barnZ) * 0.82f)
                val barnAo = 0.74f + 0.26f * ((dBarn - 3.6f) / 2.2f).coerceIn(0f, 1f)
                val ao = min(fenceAo, barnAo)

                return floatArrayOf(
                    lin((sr * ao).coerceIn(0.46f, 1.12f)),
                    lin((sg * ao).coerceIn(0.50f, 1.12f)),
                    lin((sb * ao).coerceIn(0.40f, 1.02f))
                )
            }

            val baseIdx = bk.vertCount
            val cols = subX + 1
            for (iz in 0..subZ) {
                val tz = iz.toFloat() / subZ
                val lz = z0 + tz * d
                for (ix in 0..subX) {
                    val tx = ix.toFloat() / subX
                    val lx = x0 + tx * w
                    val ly = terrainY(lx, lz) + edgeLift(lx, lz)
                    // Finite-difference terrain normal for natural hillside shading
                    val hx = terrainY(lx + 0.8f, lz) - terrainY(lx - 0.8f, lz)
                    val hz = terrainY(lx, lz + 0.8f) - terrainY(lx, lz - 0.8f)
                    var nx = -hx
                    var ny = 1.6f
                    var nz = -hz
                    val nLen = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-4f)
                    nx /= nLen; ny /= nLen; nz /= nLen
                    val c = vertexTint(lx, lz)
                    bk.pushVert(
                        ox + lx, ly, oz + lz,
                        nx, ny, nz,
                        tx * uRepeat, tz * vRepeat,
                        c[0], c[1], c[2]
                    )
                }
            }
            for (iz in 0 until subZ) {
                for (ix in 0 until subX) {
                    val v00 = baseIdx + iz * cols + ix
                    val v10 = v00 + 1
                    val v01 = v00 + cols
                    val v11 = v01 + 1
                    bk.pushTriIdx(v00, v01, v11)
                    bk.pushTriIdx(v00, v11, v10)
                }
            }
        }

        /**
         * Organic randomly-rotated 3D crossed swaying meadow grass, clover & daisy X-tuft
         * using MatId.PASTURE_GRASS (exact 4-quad alpha-cutout wind-sway atlas as village pastures!).
         */
        fun addPastureGrassClump(
            lx: Float, lz: Float, width: Float, height: Float,
            yaw: Float, quadIdx: Int, rng: FastRng
        ) {
            val bk = bucket(MatId.PASTURE_GRASS, CustomWorldMat.NONE, 8)
            val yBot = terrainY(lx, lz) + 0.08f
            val hw = width * 0.5f
            val wave = sin(lx * 0.45f + lz * 0.37f) * 0.5f + 0.5f
            val micro = (rng.nextFloat() - 0.5f) * 0.12f
            val cr = lin((0.90f + wave * 0.10f + micro).coerceIn(0.76f, 1.04f))
            val cg = lin((0.96f + wave * 0.07f + micro * 0.8f).coerceIn(0.82f, 1.06f))
            val cb = lin((0.82f + wave * 0.08f + micro * 0.6f).coerceIn(0.70f, 0.96f))

            for (c in 0 until 2) {
                val ang = yaw + c * (PI.toFloat() * 0.5f) + (rng.nextFloat() - 0.5f) * 0.28f
                val tx = cos(ang); val tz = sin(ang)
                val nx = -tz; val nz = tx
                val q = (quadIdx + c) and 3
                val flip = ((quadIdx + c) and 1) == 1
                val u0 = if (flip) (q + 1) * 0.25f else q * 0.25f
                val u1 = if (flip) q * 0.25f else (q + 1) * 0.25f
                val lean = (if (c == 0) 0.05f else -0.05f) + (rng.nextFloat() - 0.5f) * 0.03f
                val ax = ox + lx - tx * hw; val az = oz + lz - tz * hw
                val bx = ox + lx + tx * hw; val bz = oz + lz + tz * hw
                val ldx = nx * lean; val ldz = nz * lean
                val i0 = bk.pushVert(ax, yBot, az, nx * 0.45f, 0.89f, nz * 0.45f, u0, 1f, cr, cg, cb)
                val i1 = bk.pushVert(bx, yBot, bz, nx * 0.45f, 0.89f, nz * 0.45f, u1, 1f, cr, cg, cb)
                val i2 = bk.pushVert(bx + ldx, yBot + height, bz + ldz, nx * 0.45f, 0.89f, nz * 0.45f, u1, 0f, cr, cg, cb)
                val i3 = bk.pushVert(ax + ldx, yBot + height, az + ldz, nx * 0.45f, 0.89f, nz * 0.45f, u0, 0f, cr, cg, cb)
                bk.pushTriIdx(i0, i1, i2)
                bk.pushTriIdx(i0, i2, i3)
            }
        }

        /** Weathered oak split-rail pasture fence hugging renderedTerrainY() along any segment. */
        fun addSplitRailFenceRun(x0: Float, z0: Float, x1: Float, z1: Float, postSpacing: Float = 2.35f) {
            resetGroup()
            val dx = x1 - x0; val dz = z1 - z0
            val len = sqrt(dx * dx + dz * dz)
            if (len < 0.4f) return
            val segs = max(1, (len / postSpacing).toInt())
            for (i in 0..segs) {
                val t = i.toFloat() / segs
                val px = x0 + dx * t
                val pz = z0 + dz * t
                val py = terrainY(px, pz)
                addBox(MatId.PASTURE_TIMBER, CustomWorldMat.NONE, px, py - 0.18f, pz, 0.16f, 1.12f, 0.16f, 0.88f, 0.84f, 0.78f)
                if (i < segs) {
                    val tNext = (i + 1).toFloat() / segs
                    val nx = x0 + dx * tNext
                    val nz = z0 + dz * tNext
                    val ny = terrainY(nx, nz)
                    // Lower & upper split oak rails
                    addRod(MatId.PASTURE_TIMBER, CustomWorldMat.NONE, px, py + 0.36f, pz, nx, ny + 0.36f, nz, 0.055f, 0.055f, 5, 0.94f, 0.90f, 0.84f)
                    addRod(MatId.PASTURE_TIMBER, CustomWorldMat.NONE, px, py + 0.76f, pz, nx, ny + 0.76f, nz, 0.058f, 0.058f, 5, 0.96f, 0.92f, 0.86f)
                }
            }
        }

        /** Flattens indexed buckets into unindexed metal & vane triangle arrays (11 floats/vert) for GPU windpump animation! */
        fun buildWindpumpUnitMesh(): WindpumpUnitMesh {
            var metalTris = 0
            var vaneTris = 0
            for (b in buckets) {
                if (b.mat == MatId.TIMBER_BARN) vaneTris += b.idxCount else metalTris += b.idxCount
            }
            val metalArr = FloatArray(metalTris * VERTEX_FLOATS)
            val vaneArr = FloatArray(vaneTris * VERTEX_FLOATS)
            var mOut = 0
            var vOut = 0
            for (b in buckets) {
                val isVane = (b.mat == MatId.TIMBER_BARN)
                val dst = if (isVane) vaneArr else metalArr
                var outPos = if (isVane) vOut else mOut
                for (ii in 0 until b.idxCount) {
                    val vi = b.indices[ii].toInt() and 0xFFFF
                    val srcOff = vi * VERTEX_FLOATS
                    System.arraycopy(b.verts, srcOff, dst, outPos, VERTEX_FLOATS)
                    outPos += VERTEX_FLOATS
                }
                if (isVane) vOut = outPos else mOut = outPos
            }
            return WindpumpUnitMesh(metalVerts = metalArr, vaneVerts = vaneArr)
        }

        /** All 16 hyper-detailed cattle are now animated in real time by LivingCowSim + LivingCowMeshBuilder! */

        /** Soft afternoon shadow quad (exact 5 floats/vertex matching ShadowBuilder!). */
        fun addShadowBlob(lx: Float, lz: Float, radius: Float) {
            val need = shadowSize + 6 * 5
            if (need > shadowArr.size) shadowArr = shadowArr.copyOf(max(shadowArr.size * 2, need))
            val sx = 0.763f; val sz = 0.646f
            val px = -sz; val pz = sx
            val cwx = ox + lx + sx * radius * 0.32f
            val cwz = oz + lz + sz * radius * 0.32f
            val halfL = radius * 1.10f
            val halfW = radius * 0.94f

            val x0 = cwx - sx * halfL - px * halfW; val z0 = cwz - sz * halfL - pz * halfW
            val x1 = cwx + sx * halfL - px * halfW; val z1 = cwz + sz * halfL - pz * halfW
            val x2 = cwx + sx * halfL + px * halfW; val z2 = cwz + sz * halfL + pz * halfW
            val x3 = cwx - sx * halfL + px * halfW; val z3 = cwz - sz * halfL + pz * halfW

            val y0 = renderedTerrainY(x0, z0) + 0.145f
            val y1 = renderedTerrainY(x1, z1) + 0.145f
            val y2 = renderedTerrainY(x2, z2) + 0.145f
            val y3 = renderedTerrainY(x3, z3) + 0.145f

            fun emit(vx: Float, vy: Float, vz: Float, u: Float, v: Float) {
                var o = shadowSize
                shadowArr[o++] = vx; shadowArr[o++] = vy; shadowArr[o++] = vz
                shadowArr[o++] = u; shadowArr[o++] = v
                shadowSize = o
            }
            emit(x0, y0, z0, -1f, -1f); emit(x1, y1, z1, 1f, -1f); emit(x2, y2, z2, 1f, 1f)
            emit(x0, y0, z0, -1f, -1f); emit(x2, y2, z2, 1f, 1f); emit(x3, y3, z3, -1f, 1f)
        }

        /** Live animated trough water quad (exact 5 floats/vertex: x, y, z, -depthNorm, riverFlow). */
        fun addWaterQuad(x0: Float, x1: Float, z0: Float, z1: Float, ySurf: Float) {
            val need = waterSize + 6 * 5
            if (need > waterArr.size) waterArr = waterArr.copyOf(max(waterArr.size * 2, need))
            fun emit(lx: Float, lz: Float) {
                var o = waterSize
                waterArr[o++] = ox + lx; waterArr[o++] = ySurf; waterArr[o++] = oz + lz
                waterArr[o++] = -0.32f; waterArr[o++] = 0.0f
                waterSize = o
            }
            emit(x0, z0); emit(x0, z1); emit(x1, z1)
            emit(x0, z0); emit(x1, z1); emit(x1, z0)
        }

        fun build(): WorldCattleRanchData {
            val chunks = ArrayList<WorldMatChunk>(buckets.size)
            for (b in buckets) {
                if (b.idxCount == 0) continue
                chunks.add(
                    WorldMatChunk(
                        mat = b.mat,
                        customMat = b.custom,
                        verts = b.verts.copyOf(b.vertCount * VERTEX_FLOATS),
                        indices = b.indices.copyOf(b.idxCount),
                        cx = (b.minX + b.maxX) * 0.5f,
                        cy = (b.minY + b.maxY) * 0.5f,
                        cz = (b.minZ + b.maxZ) * 0.5f,
                        radius = sqrt(
                            (b.maxX - b.minX) * (b.maxX - b.minX) +
                                (b.maxY - b.minY) * (b.maxY - b.minY) +
                                (b.maxZ - b.minZ) * (b.maxZ - b.minZ)
                        ) * 0.5f + 1.5f
                    )
                )
            }
            return WorldCattleRanchData(
                matChunks = chunks,
                shadowVerts = shadowArr.copyOf(shadowSize),
                waterVerts = waterArr.copyOf(waterSize)
            )
        }
    }

    // =========================================================================
    // MASTER ANNO 1800 CATTLE RANCH BUILDER
    // =========================================================================
    fun buildCattleRanch(): WorldCattleRanchData {
        val m = RanchMeshBuilder(WorldGeography.CATTLE_RANCH_X, WorldGeography.CATTLE_RANCH_Z)

        // ---------------------------------------------------------------------
        // 1. LUSH 1024px PASTURE TURF BED & SWAYING 3D MEADOW GRASS / CLOVER TUFTS
        //    Matches the locked Anno 1800 village sheep pastures 1:1 with beveled
        //    fence-tucked edges and clean exclusions around every stone foundation!
        // ---------------------------------------------------------------------
        val barnX = -10.2f; val barnZ = -8.4f
        val barnW = 8.4f; val barnD = 5.4f; val barnH = 3.25f
        val porchZ = barnD * 0.5f + 1.35f
        val siloX = -barnW * 0.5f - 1.85f
        val siloZ = -0.65f
        val siloWorldX = barnX + siloX
        val siloWorldZ = barnZ + siloZ
        val pumpX = WINDPUMP_LOCAL_X; val pumpZ = WINDPUMP_LOCAL_Z
        val trX = 0.8f; val trZ = -2.2f
        val trW = 1.35f; val trD = 4.2f
        val shedX = 12.6f; val shedZ = -11.6f
        val shedW = 5.4f; val shedD = 3.6f
        val cartX = -12.5f; val cartZ = -1.2f

        // 1a. Subdivided 1024px pasture meadow turf & clover bed spanning the exact fenced ranch
        m.addPastureTurfBed(
            x0 = -18.0f, x1 = 18.0f, z0 = -15.0f, z1 = 15.0f,
            barnX = barnX, barnZ = barnZ,
            verandaZ = barnZ + porchZ,
            pumpX = pumpX, pumpZ = pumpZ,
            trX = trX, trZ = trZ,
            shedX = shedX, shedZ = shedZ,
            gateX = -18.0f, gateZ = -1.6f
        )

        // 1b. ~390 organic jittered 3D swaying meadow grass, clover & daisy X-tufts across all paddocks
        val grassRng = FastRng(78241)
        val gXMin = -17.4f; val gXMax = 17.4f
        val gZMin = -14.4f; val gZMax = 14.4f
        val gCols = 24; val gRows = 20
        val gCellW = (gXMax - gXMin) / gCols
        val gCellD = (gZMax - gZMin) / gRows
        for (gr in 0 until gRows) {
            for (gc in 0 until gCols) {
                val gx = gXMin + (gc + 0.14f + grassRng.nextFloat() * 0.72f) * gCellW
                val gz = gZMin + (gr + 0.14f + grassRng.nextFloat() * 0.72f) * gCellD

                // Cleanly exclude all solid building stone plinths, silo, pump pad, trough, hay shed & cart!
                if (gx in (barnX - barnW * 0.56f)..(barnX + barnW * 0.56f) &&
                    gz in (barnZ - barnD * 0.56f)..(barnZ + porchZ + 1.55f)
                ) continue
                if (hypot(gx - siloWorldX, gz - siloWorldZ) < 2.25f) continue
                if (hypot(gx - pumpX, gz - pumpZ) < 1.75f) continue
                if (abs(gx - trX) < trW * 0.5f + 0.55f && abs(gz - trZ) < trD * 0.5f + 0.55f) continue
                if (abs(gx - shedX) < shedW * 0.55f + 0.35f && abs(gz - shedZ) < shedD * 0.55f + 0.35f) continue
                if (hypot(gx - cartX, gz - cartZ) < 1.85f) continue

                // Slightly lighter grass density right in the worn farmyard aisle between gate & milking veranda
                val inFarmyardLane = gx in -17.5f..-4.2f && gz in -3.4f..2.0f
                val distFence = min(min(gx - (-18.0f), 18.0f - gx), min(gz - (-15.0f), 15.0f - gz))
                val nearFence = distFence < 1.45f || abs(gx - (-2.5f)) < 0.85f || (gz in 0.0f..1.6f && gx in -2.5f..12.2f)
                if (inFarmyardLane && !nearFence && grassRng.nextFloat() < 0.58f) continue
                if (!nearFence && grassRng.nextFloat() < 0.16f) continue

                val clumpW = if (nearFence) 0.82f + grassRng.nextFloat() * 0.32f else 0.66f + grassRng.nextFloat() * 0.34f
                val clumpH = if (nearFence) 0.28f + grassRng.nextFloat() * 0.14f else 0.18f + grassRng.nextFloat() * 0.12f
                m.addPastureGrassClump(gx, gz, clumpW, clumpH, grassRng.nextFloat() * PI.toFloat(), grassRng.nextInt(4), grassRng)
            }
        }

        // ---------------------------------------------------------------------
        // 2. SPLIT-RAIL OAK PASTURE FENCES & TIMBER ARCHWAY RANCH GATE
        // ---------------------------------------------------------------------
        // Outer perimeter fence (leaving west farmyard gate open at x = -18, z = -3..+1.5)
        m.addSplitRailFenceRun(-18.0f, -15.0f, 18.0f, -15.0f)  // North outer fence
        m.addSplitRailFenceRun(18.0f, -15.0f, 18.0f, 15.0f)    // East outer fence
        m.addSplitRailFenceRun(18.0f, 15.0f, -18.0f, 15.0f)    // South outer fence
        m.addSplitRailFenceRun(-18.0f, 15.0f, -18.0f, 2.2f)    // West-south corral fence
        m.addSplitRailFenceRun(-18.0f, -15.0f, -18.0f, -5.2f)  // West-north barn corner fence
        // Internal pasture dividers with open cattle gates
        m.addSplitRailFenceRun(-2.5f, -15.0f, -2.5f, -5.0f)    // Farmyard -> North pasture divider
        m.addSplitRailFenceRun(-2.5f, 0.2f, -2.5f, 15.0f)      // Farmyard -> South pasture divider
        m.addSplitRailFenceRun(-2.5f, 0.8f, 12.2f, 0.8f)       // North pasture / South pasture divider (open east passage!)
        m.addSplitRailFenceRun(-18.0f, 2.5f, -7.2f, 2.5f)      // Corral north rail (open gate at east end)

        // Classic Timber Ranch Archway Entrance Gate on West Side (facing the locked Anno 1800 village!)
        val gX = -18.0f
        val gZ0 = -4.8f; val gZ1 = 1.6f
        val gy0 = m.terrainY(gX, gZ0); val gy1 = m.terrainY(gX, gZ1)
        val gTopY = max(gy0, gy1) + 3.15f
        m.resetGroup()
        m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, gX, gy0 - 0.65f, gZ0, 0.36f, gTopY - (gy0 - 0.65f) + 0.2f, 0.36f)
        m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, gX, gy1 - 0.65f, gZ1, 0.36f, gTopY - (gy1 - 0.65f) + 0.2f, 0.36f)
        m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, gX, gTopY - 0.22f, (gZ0 + gZ1) * 0.5f, 0.40f, 0.30f, (gZ1 - gZ0) + 1.0f)
        // Sloped miniature timber shingle roof cap over the ranch entrance sign beam
        m.addBox(MatId.ROOF_BROWN, CustomWorldMat.NONE, gX, gTopY + 0.08f, (gZ0 + gZ1) * 0.5f, 0.92f, 0.24f, (gZ1 - gZ0) + 1.35f)
        // Diagonal timber corner braces on ranch archway
        m.addRod(MatId.TIMBER_DARK, CustomWorldMat.NONE, gX, gTopY - 1.15f, gZ0, gX, gTopY - 0.15f, gZ0 + 1.05f, 0.09f, 0.09f, 5)
        m.addRod(MatId.TIMBER_DARK, CustomWorldMat.NONE, gX, gTopY - 1.15f, gZ1, gX, gTopY - 0.15f, gZ1 - 1.05f, 0.09f, 0.09f, 5)

        // ---------------------------------------------------------------------
        // 3. ANNO 1800 HALF-TIMBERED & BRICK DAIRY CATTLE BARN + STONE SILO
        //    Grounded cleanly with a solid stone foundation skirt extending well below
        //    the lowest slope corner and sitting cleanly above the highest terrain point!
        // ---------------------------------------------------------------------
        // Measure terrain height across the ENTIRE Barn + South Milking Porch footprint
        val (bLo, bHi) = m.terrainRange(barnX, barnZ + 1.2f, barnW * 0.54f, barnD * 0.5f + 1.7f)
        val barnBaseY = bHi + 0.06f
        val barnSkirt = (barnBaseY - bLo) + 1.15f

        m.setGroup(barnX, barnBaseY, barnZ, 0f)
        // Solid dressed ashlar stone foundation plinth under the Barn (deep skirt eliminates all gaps/clipping)
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, -barnSkirt, 0f, barnW + 0.44f, barnSkirt + 0.44f, barnD + 0.44f, uScale = 3.2f, vScale = 0.75f)
        // Matching solid stone dairy veranda floor deck under the South Milking Porch & Milk Churns!
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, -barnSkirt, porchZ, barnW + 0.24f, barnSkirt + 0.22f, 2.55f, 0.96f, 0.95f, 0.92f, uScale = 3.2f, vScale = 0.65f)
        // Ground-floor weathered Anno 1800 red-brick stable wall + upper warm plaster hayloft
        m.addBox(MatId.WALL_BRICK, CustomWorldMat.NONE, 0f, 0.42f, 0f, barnW, barnH * 0.55f, barnD, uScale = 3.0f, vScale = 0.85f)
        m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0f, 0.42f + barnH * 0.54f, 0f, barnW + 0.22f, 0.18f, barnD + 0.22f)
        m.addBox(MatId.WALL_WARM, CustomWorldMat.NONE, 0f, 0.42f + barnH * 0.55f, 0f, barnW, barnH * 0.45f, barnD, uScale = 2.8f, vScale = 0.72f)
        // Corner dark-oak half-timber posts
        for (sx in floatArrayOf(-1f, 1f)) {
            for (sz in floatArrayOf(-1f, 1f)) {
                m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, sx * (barnW * 0.49f), 0.42f, sz * (barnD * 0.49f), 0.20f, barnH, 0.20f)
            }
        }
        // Steep pitched dark charcoal-slate barn gable roof (ridge along X)
        val roofY = 0.42f + barnH
        m.addGableRoof(MatId.WALL_WARM, MatId.ROOF_SLATE, 0f, roofY, 0f, barnW, barnD, 2.55f, overhang = 0.48f, alongZ = false)
        // Classic Dairy Barn Louvered Ridge Ventilation Cupola with Verdigris Copper Cap!
        m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0f, roofY + 2.35f, 0f, 1.45f, 1.05f, 1.45f)
        m.addBox(MatId.WALL_CREAM, CustomWorldMat.NONE, 0f, roofY + 2.45f, 0f, 1.25f, 0.80f, 1.52f)
        m.addCylinder(MatId.ROOF_COPPER, CustomWorldMat.NONE, 0f, roofY + 3.38f, 0f, 1.12f, 0.04f, 1.15f, 4)
        m.addCylinder(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, 0f, roofY + 4.48f, 0f, 0.05f, 0.02f, 0.58f, 6)

        // Wide double timber barn doors + projecting hayloft hoist beam on south (+Z) & east (+X) faces
        m.addBox(MatId.PASTURE_TIMBER, CustomWorldMat.NONE, 0f, 0.35f, barnD * 0.5f + 0.06f, 2.25f, 2.15f, 0.16f, 0.66f, 0.60f, 0.54f)
        m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0f, 0.35f, barnD * 0.5f + 0.14f, 0.14f, 2.15f, 0.10f)
        // Hayloft hoist beam protruding from east gable
        m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, barnW * 0.5f + 0.55f, roofY + 1.35f, 0f, 1.25f, 0.18f, 0.18f)
        m.addBox(MatId.PASTURE_TIMBER, CustomWorldMat.NONE, barnW * 0.5f + 0.06f, roofY + 0.22f, 0f, 0.14f, 1.05f, 1.15f, 0.66f, 0.60f, 0.54f)

        // Covered South Milking Lean-To Veranda + Oak Posts seated cleanly on the solid stone porch deck!
        m.addQuad(
            MatId.ROOF_BROWN, CustomWorldMat.NONE,
            -barnW * 0.48f, 2.15f, porchZ + 1.15f, 0f, 1.5f,
            barnW * 0.48f, 2.15f, porchZ + 1.15f, 3.6f, 1.5f,
            barnW * 0.48f, 2.75f, barnD * 0.5f - 0.05f, 3.6f, 0f,
            -barnW * 0.48f, 2.75f, barnD * 0.5f - 0.05f, 0f, 0f,
            1f, 1f, 1f, 0.86f, 0.86f, 1.00f, 1.00f
        )
        for (px in floatArrayOf(-3.6f, -1.6f, 1.6f, 3.6f)) {
            m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, px, 0.20f, porchZ + 0.92f, 0.18f, 2.00f, 0.18f)
        }
        // Wooden milk-churn loading bench seated flush on stone veranda + 5 gleaming milk churns!
        m.addBox(MatId.TIMBER_BARN, CustomWorldMat.NONE, -2.65f, 0.22f, porchZ + 0.15f, 1.85f, 0.36f, 0.95f)
        for (ci in 0 until 5) {
            val cx = -3.35f + ci * 0.35f
            val cz = porchZ + 0.15f + (if (ci % 2 == 0) -0.15f else 0.15f)
            val isCopper = (ci == 2 || ci == 4)
            m.addCylinder(
                if (isCopper) MatId.ROOF_COPPER else MatId.STONE_LIGHT,
                CustomWorldMat.NONE,
                cx, 0.58f, cz, 0.13f, 0.11f, 0.44f, 8,
                if (isCopper) 1.05f else 0.92f, if (isCopper) 0.96f else 0.94f, if (isCopper) 0.88f else 0.98f
            )
            m.addCylinder(MatId.TIMBER_DARK, CustomWorldMat.NONE, cx, 1.00f, cz, 0.09f, 0.09f, 0.08f, 8)
        }
        m.resetGroup()

        // Tall Round Dressed-Stone Silage Tower / Feed Silo with its own exact terrain-measured deep foundation!
        val (sLo, sHi) = m.terrainRange(siloWorldX, siloWorldZ, 1.85f, 1.85f)
        val siloBaseY = sHi + 0.04f
        val siloSkirt = (siloBaseY - sLo) + 1.15f
        m.setGroup(siloWorldX, siloBaseY, siloWorldZ, 0f)
        m.addCylinder(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, -siloSkirt, 0f, 1.74f, 1.66f, siloSkirt + 0.48f, 14, 0.92f, 0.91f, 0.88f)
        m.addCylinder(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, 0.44f, 0f, 1.56f, 1.48f, 5.20f, 14)
        for (hy in floatArrayOf(1.65f, 3.30f, 4.95f)) {
            m.addCylinder(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0f, hy, 0f, 1.56f, 1.56f, 0.14f, 14, capTop = false)
        }
        m.addCylinder(MatId.ROOF_SLATE, CustomWorldMat.NONE, 0f, 5.58f, 0f, 1.84f, 0.05f, 1.95f, 14)
        m.addCylinder(MatId.ROOF_COPPER, CustomWorldMat.NONE, 0f, 7.45f, 0f, 0.06f, 0.02f, 0.55f, 6)
        m.resetGroup()

        // ---------------------------------------------------------------------
        // 4. WIND-POWERED FARM WATER PUMP TOWER & LONG WOODEN CATTLE DRINKING TROUGH
        //    (Static timber trestle, cross-bracing, maintenance deck, wellhead & feed pipe;
        //     upper wind-tracking head, tail rudder, 18-blade galvanized rotor & reciprocating
        //     pump rod are animated in real time to face & spin with the live world wind!)
        // ---------------------------------------------------------------------
        val (pLo, pHi) = m.terrainRange(pumpX, pumpZ, 1.25f, 1.25f)
        val pumpBaseY = pHi + 0.04f
        val pumpSkirt = (pumpBaseY - pLo) + 0.85f
        m.setGroup(pumpX, pumpBaseY, pumpZ, 0f)
        // Circular dressed-stone well foundation pad anchoring all 4 trestle legs cleanly
        m.addCylinder(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, -pumpSkirt, 0f, 1.28f, 1.22f, pumpSkirt + 0.28f, 12, 0.94f, 0.93f, 0.90f)
        // Cast-iron wellhead pump barrel & iron discharge pipe running east toward the cattle trough
        m.addCylinder(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0f, 0.24f, 0f, 0.16f, 0.14f, 1.05f, 10, 0.42f, 0.44f, 0.48f)
        m.addRod(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0.12f, 0.88f, 0f, 3.85f, 0.62f, 0f, 0.055f, 0.055f, 6, 0.45f, 0.47f, 0.50f)
        // 4 tapered timber trestle legs + horizontal girts + authentic diagonal X-bracing
        val legBot = 0.82f; val legTop = 0.24f; val towerH = WINDPUMP_TOWER_H
        for (sx in floatArrayOf(-1f, 1f)) {
            for (sz in floatArrayOf(-1f, 1f)) {
                m.addRod(MatId.TIMBER_BARN, CustomWorldMat.NONE, sx * legBot, 0.18f, sz * legBot, sx * legTop, towerH, sz * legTop, 0.11f, 0.08f, 5)
            }
        }
        val tierYs = floatArrayOf(0.28f, 1.75f, 3.30f, 4.78f)
        for (ti in 1 until tierYs.size) {
            val ty = tierYs[ti]
            val wL = legBot + (legTop - legBot) * (ty / towerH)
            m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0f, ty, wL, wL * 2f, 0.10f, 0.10f)
            m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0f, ty, -wL, wL * 2f, 0.10f, 0.10f)
            m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, wL, ty, 0f, 0.10f, 0.10f, wL * 2f)
            m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, -wL, ty, 0f, 0.10f, 0.10f, wL * 2f)
            // Diagonal X-bracing bars on each trestle face for crisp industrial farm silhouette
            val py = tierYs[ti - 1]
            val pW = legBot + (legTop - legBot) * (py / towerH)
            m.addRod(MatId.TIMBER_DARK, CustomWorldMat.NONE, -pW, py, pW, wL, ty, wL, 0.036f, 0.036f, 4)
            m.addRod(MatId.TIMBER_DARK, CustomWorldMat.NONE, pW, py, pW, -wL, ty, wL, 0.036f, 0.036f, 4)
            m.addRod(MatId.TIMBER_DARK, CustomWorldMat.NONE, -pW, py, -pW, wL, ty, -wL, 0.036f, 0.036f, 4)
            m.addRod(MatId.TIMBER_DARK, CustomWorldMat.NONE, pW, py, -pW, -wL, ty, -wL, 0.036f, 0.036f, 4)
            m.addRod(MatId.TIMBER_DARK, CustomWorldMat.NONE, pW, py, -pW, wL, ty, wL, 0.036f, 0.036f, 4)
            m.addRod(MatId.TIMBER_DARK, CustomWorldMat.NONE, -pW, py, -pW, -wL, ty, wL, 0.036f, 0.036f, 4)
        }
        // Wooden greasing platform collar & steel turntable masthead cap at tower summit
        m.addBox(MatId.TIMBER_BARN, CustomWorldMat.NONE, 0f, towerH - 0.52f, 0f, 0.86f, 0.09f, 0.86f, 0.88f, 0.82f, 0.74f)
        m.addCylinder(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0f, towerH - 0.04f, 0f, 0.25f, 0.19f, 0.22f, 10, 0.44f, 0.46f, 0.50f)
        m.resetGroup()
        m.addShadowBlob(pumpX, pumpZ, 1.65f)

        // Long Timber Cattle Watering Trough just east of the windpump (inside the main grazing pasture!)
        val (trLo, trHi) = m.terrainRange(trX, trZ, trW * 0.5f, trD * 0.5f)
        val trBaseY = trHi + 0.02f
        val trFoot = (trBaseY - trLo) + 0.75f
        m.resetGroup()
        // Outer dark-oak trough walls extending cleanly below the lowest terrain point
        m.addBox(MatId.PASTURE_TIMBER, CustomWorldMat.NONE, trX - trW * 0.44f, trBaseY - trFoot, trZ, 0.18f, trFoot + 0.68f, trD, 0.72f, 0.66f, 0.58f)
        m.addBox(MatId.PASTURE_TIMBER, CustomWorldMat.NONE, trX + trW * 0.44f, trBaseY - trFoot, trZ, 0.18f, trFoot + 0.68f, trD, 0.72f, 0.66f, 0.58f)
        m.addBox(MatId.PASTURE_TIMBER, CustomWorldMat.NONE, trX, trBaseY - trFoot, trZ - trD * 0.46f, trW, trFoot + 0.68f, 0.18f, 0.72f, 0.66f, 0.58f)
        m.addBox(MatId.PASTURE_TIMBER, CustomWorldMat.NONE, trX, trBaseY - trFoot, trZ + trD * 0.46f, trW, trFoot + 0.68f, 0.18f, 0.72f, 0.66f, 0.58f)
        // Dark wet trough bottom & live animated freshwater surface!
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, trX, trBaseY - 0.05f, trZ, trW - 0.24f, 0.22f, trD - 0.24f, 0.42f, 0.46f, 0.48f)
        m.addWaterQuad(trX - trW * 0.38f, trX + trW * 0.38f, trZ - trD * 0.42f, trZ + trD * 0.42f, trBaseY + 0.54f)

        // ---------------------------------------------------------------------
        // 5. OPEN TIMBER HAY SHED, GOLDEN HAY BALES, FEED MANGERS & HAY CART
        //    (Hay shed seated solidly on a dry stone-and-timber hay platform!)
        // ---------------------------------------------------------------------
        val (shLo, shHi) = m.terrainRange(shedX, shedZ, shedW * 0.54f, shedD * 0.54f)
        val shedBaseY = shHi + 0.05f
        val shedSkirt = (shedBaseY - shLo) + 0.95f
        m.setGroup(shedX, shedBaseY, shedZ, 0f)
        // Solid stone-and-timber hay deck extending cleanly below the lowest terrain point
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, -shedSkirt, 0f, shedW + 0.22f, shedSkirt + 0.18f, shedD + 0.22f, 0.92f, 0.90f, 0.86f)
        m.addBox(MatId.TIMBER_BARN, CustomWorldMat.NONE, 0f, 0.16f, 0f, shedW, 0.10f, shedD, 0.88f, 0.84f, 0.78f)
        for (sx in floatArrayOf(-2.45f, 0f, 2.45f)) {
            for (sz in floatArrayOf(-1.55f, 1.55f)) {
                m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, sx, 0.22f, sz, 0.20f, 2.25f, 0.20f)
            }
        }
        m.addGableRoof(MatId.TIMBER_BARN, MatId.ROOF_BROWN, 0f, 2.45f, 0f, shedW, shedD, 1.35f, overhang = 0.42f, alongZ = false)
        // Stacked golden cylindrical hay rolls resting cleanly on the dry timber deck!
        for (ix in -1..1) {
            for (iz in floatArrayOf(-0.68f, 0.68f)) {
                m.addCylinderAlongZ(MatId.WHEAT_GOLD, CustomWorldMat.NONE, ix * 1.35f, 0.76f, iz - 0.52f, iz + 0.52f, 0.52f, 0.52f, 10, 1.00f, 0.96f, 0.86f)
            }
        }
        for (ix in floatArrayOf(-0.68f, 0.68f)) {
            m.addCylinderAlongZ(MatId.WHEAT_GOLD, CustomWorldMat.NONE, ix, 1.62f, -0.54f, 0.54f, 0.50f, 0.50f, 10, 1.02f, 0.98f, 0.88f)
        }
        m.resetGroup()

        // Loose golden pasture hay rolls in South Pasture
        val hayRolls = arrayOf(
            floatArrayOf(14.5f, 11.2f, 0.2f),
            floatArrayOf(13.0f, 12.1f, -0.4f),
            floatArrayOf(15.2f, 9.6f, 0.7f),
            floatArrayOf(-14.6f, 11.5f, 0.3f)
        )
        for (hr in hayRolls) {
            val hy = m.terrainY(hr[0], hr[1]) + 0.08f
            m.setGroup(hr[0], hy, hr[1], hr[2])
            m.addCylinderAlongZ(MatId.WHEAT_GOLD, CustomWorldMat.NONE, 0f, 0.46f, -0.58f, 0.58f, 0.52f, 0.52f, 10)
            m.resetGroup()
            m.addShadowBlob(hr[0], hr[1], 0.95f)
        }

        // Parked Wooden Farm Hay Cart in the farmyard (x = -12.5, z = -1.2)
        val cartY = m.terrainY(cartX, cartZ) + 0.08f
        m.setGroup(cartX, cartY, cartZ, 0.38f)
        // Wooden wagon bed + side slats + overflowing golden hay load
        m.addBox(MatId.TIMBER_BARN, CustomWorldMat.NONE, 0f, 0.52f, 0f, 1.48f, 0.56f, 2.55f)
        m.addEllipsoid(MatId.WHEAT_GOLD, CustomWorldMat.NONE, 0f, 1.24f, 0f, 0.84f, 0.58f, 1.28f, 5, 8)
        // 4 spoked timber cart wheels & pulling shafts
        for (sx in floatArrayOf(-0.82f, 0.82f)) {
            for (sz in floatArrayOf(-0.78f, 0.78f)) {
                m.addCylinder(MatId.TIMBER_DARK, CustomWorldMat.NONE, sx, 0.0f, sz, 0.10f, 0.10f, 0.82f, 8)
                m.addEllipsoid(MatId.TIMBER_DARK, CustomWorldMat.NONE, sx, 0.44f, sz, 0.09f, 0.44f, 0.44f, 4, 8)
            }
            m.addBox(MatId.TIMBER_BARN, CustomWorldMat.NONE, sx * 0.45f, 0.56f, 1.95f, 0.09f, 0.09f, 1.45f)
        }
        m.resetGroup()
        m.addShadowBlob(cartX, cartZ, 1.85f)

        // ---------------------------------------------------------------------
        // 6. ULTRA-PRECISION BOTANICAL EUROPEAN SHADE OAK TREES & WOODLAND SHRUBS
        //    (1:1 identical craft to map & central village hero oaks: root-flared fissured
        //     bark trunks, 4 forked 3D bark limbs, 6-lobe shaded inner foliage core, and
        //     24 cupped V-folded 3D alpha-cutout oak leaf bough sprays swaying in the breeze!)
        // ---------------------------------------------------------------------
        val forest = WorldForestBuilder()
        val ox = WorldGeography.CATTLE_RANCH_X
        val oz = WorldGeography.CATTLE_RANCH_Z
        val ranchOaks = arrayOf(
            // lx, lz, scale, rotY, seed, sr, sg, sb (exact map VILLAGE_OAK_PAL botanical tints)
            floatArrayOf( 15.6f,  -3.4f, 1.36f, 0.62f, 11f, 0.96f, 1.00f, 0.88f),
            floatArrayOf( 14.8f,   5.2f, 1.28f, 2.08f, 23f, 0.88f, 0.95f, 0.84f),
            floatArrayOf(  3.2f,  12.6f, 1.34f, 3.64f, 37f, 1.04f, 1.02f, 0.84f),
            floatArrayOf(-15.5f,   4.8f, 1.22f, 4.95f, 53f, 0.84f, 0.93f, 0.86f),
            floatArrayOf( -4.8f, -13.2f, 1.26f, 1.35f, 67f, 0.92f, 0.98f, 0.86f)
        )
        for (t in ranchOaks) {
            val lx = t[0]; val lz = t[1]; val sc = t[2]; val rot = t[3]; val seed = t[4].toInt()
            val y0 = m.terrainY(lx, lz) + 0.08f
            forest.addOakTree(ox + lx, y0, oz + lz, sc, rot, seed, t[5], t[6], t[7], detailed = true)
            m.addShadowBlob(lx, lz, 2.20f * sc)
        }
        // Subtle matching botanical woodland shrubs tucked organically outside outer ranch fence corners
        val outerShrubs = arrayOf(
            floatArrayOf(-18.8f, -15.5f, 0.78f, 211f, 0.94f, 0.98f, 0.86f),
            floatArrayOf( 18.8f, -15.4f, 0.82f, 227f, 0.88f, 0.95f, 0.84f),
            floatArrayOf( 18.8f,  15.5f, 0.76f, 241f, 1.00f, 1.00f, 0.86f),
            floatArrayOf(-18.7f,  15.4f, 0.72f, 257f, 0.86f, 0.94f, 0.84f),
            floatArrayOf(-18.9f,  -6.2f, 0.68f, 271f, 0.92f, 0.98f, 0.86f)
        )
        for (sh in outerShrubs) {
            val lx = sh[0]; val lz = sh[1]; val sc = sh[2]; val seed = sh[3].toInt()
            val y0 = m.terrainY(lx, lz) - 0.06f
            forest.addShrub(ox + lx, y0, oz + lz, sc, seed, sh[4], sh[5], sh[6])
            m.addShadowBlob(lx, lz, 1.15f * sc)
        }

        // All 16 hyper-detailed living cattle are animated in real time by LivingCowSim + AnnoGlRenderer!
        val ranchData = m.build()
        return WorldCattleRanchData(
            matChunks = ranchData.matChunks + forest.build(),
            shadowVerts = ranchData.shadowVerts,
            waterVerts = ranchData.waterVerts
        )
    }

    /**
     * Builds the high-precision articulated Cattle Ranch Windpump head, 18-blade cupped galvanized
     * turbine wheel, barn-red tail rudder vane, and reciprocating central steel pump rod in local
     * hub-pivot space (0, 0, 0) for 60fps real-time wind-tracking & rotor animation!
     *
     * UV Bone Bands (vOffset = band * 10f):
     * - Band 0 (0f): Cast-iron swivel turntable collar, bevel gearbox hood, drive shaft & tail-boom struts
     * - Band 1 (10f): 18-blade pitched galvanized-steel rotor wheel, double spider hoops, 6 spokes & brass spinner
     * - Band 2 (20f): Painted weathered barn-red timber & iron tail rudder vane (points downwind -Z)
     * - Band 3 (30f): Reciprocating vertical steel pump rod stroking smoothly inside the tower
     */
    fun buildWindpumpUnitMesh(): WindpumpUnitMesh {
        val m = RanchMeshBuilder(0f, 0f)
        m.resetGroup()
        val metalMat = MatId.CANVAS_COLOR
        val vaneMat = MatId.TIMBER_BARN

        // --- BAND 0: Cast-iron swivel collar, hooded bevel gearbox, shaft & twin tail-boom struts ---
        m.setUvBoneOffset(0f)
        // Lower swivel turret sleeve seated flush atop the timber trestle cap
        m.addCylinder(metalMat, CustomWorldMat.NONE, 0f, -0.34f, 0f, 0.18f, 0.16f, 0.34f, 10, 0.32f, 0.34f, 0.37f)
        // Sculpted cast-iron bevel gearbox housing & curved top weather hood
        m.addBox(metalMat, CustomWorldMat.NONE, 0f, -0.16f, 0.02f, 0.30f, 0.34f, 0.62f, 0.30f, 0.32f, 0.35f)
        m.addCylinderAlongZ(metalMat, CustomWorldMat.NONE, 0f, 0.14f, -0.28f, 0.32f, 0.16f, 0.16f, 10, 0.36f, 0.38f, 0.42f)
        // Horizontal steel main rotor axle protruding forward to +Z (into oncoming wind!)
        m.addCylinderAlongZ(metalMat, CustomWorldMat.NONE, 0f, 0f, -0.36f, 0.62f, 0.075f, 0.075f, 10, 0.56f, 0.59f, 0.62f)
        // Twin converging forged-iron tail-boom truss arms supporting the rudder vane behind (-Z)
        m.addRod(metalMat, CustomWorldMat.NONE, -0.07f, 0.07f, -0.26f, 0f, 0.04f, -1.05f, 0.032f, 0.028f, 5, 0.34f, 0.36f, 0.39f)
        m.addRod(metalMat, CustomWorldMat.NONE, 0.07f, 0.07f, -0.26f, 0f, 0.04f, -1.05f, 0.032f, 0.028f, 5, 0.34f, 0.36f, 0.39f)
        m.addRod(metalMat, CustomWorldMat.NONE, 0f, -0.12f, -0.24f, 0f, -0.14f, -1.05f, 0.030f, 0.026f, 5, 0.34f, 0.36f, 0.39f)

        // --- BAND 1: 18-Blade Cupped Galvanized-Steel Farm Windpump Rotor Wheel (at z = +0.58f) ---
        m.setUvBoneOffset(10f)
        val wheelZ = 0.58f
        val innerRimR = 0.62f
        val outerRimR = 1.62f
        // Central cast-iron hub flange + gleaming weathered brass conical nose spinner
        m.addCylinderAlongZ(metalMat, CustomWorldMat.NONE, 0f, 0f, wheelZ - 0.10f, wheelZ + 0.10f, 0.20f, 0.18f, 12, 0.34f, 0.36f, 0.40f)
        m.addCylinderAlongZ(metalMat, CustomWorldMat.NONE, 0f, 0f, wheelZ + 0.10f, wheelZ + 0.28f, 0.15f, 0.03f, 10, 0.82f, 0.68f, 0.36f)
        // 6 wrought-iron radial wheel spider spokes
        for (si in 0 until 6) {
            val a = (si.toFloat() / 6f) * TWO_PI
            val ca = cos(a); val sa = sin(a)
            m.addRod(metalMat, CustomWorldMat.NONE, ca * 0.16f, sa * 0.16f, wheelZ - 0.02f, ca * outerRimR, sa * outerRimR, wheelZ - 0.02f, 0.032f, 0.024f, 5, 0.36f, 0.38f, 0.41f)
        }
        // Inner & outer 18-segment circular forged-steel rim hoops
        val rimSegs = 18
        for (ri in 0 until rimSegs) {
            val a0 = (ri.toFloat() / rimSegs) * TWO_PI
            val a1 = ((ri + 1).toFloat() / rimSegs) * TWO_PI
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            m.addRod(metalMat, CustomWorldMat.NONE, c0 * innerRimR, s0 * innerRimR, wheelZ - 0.02f, c1 * innerRimR, s1 * innerRimR, wheelZ - 0.02f, 0.026f, 0.026f, 4, 0.42f, 0.45f, 0.48f)
            m.addRod(metalMat, CustomWorldMat.NONE, c0 * outerRimR, s0 * outerRimR, wheelZ - 0.02f, c1 * outerRimR, s1 * outerRimR, wheelZ - 0.02f, 0.030f, 0.030f, 4, 0.42f, 0.45f, 0.48f)
        }
        // 18 pitched trapezoidal galvanized sheet-metal turbine blades (front + back faces for crisp 360-deg glint!)
        val bladeCount = 18
        val rIn = 0.56f
        val rOut = 1.60f
        val hwIn = 0.095f
        val hwOut = 0.225f
        val pitchCos = cos(0.46f)
        val pitchSin = sin(0.46f)
        val thick = 0.016f
        for (bi in 0 until bladeCount) {
            val a = (bi.toFloat() / bladeCount) * TWO_PI
            val rx = cos(a); val ry = sin(a)
            val tx = -ry; val ty = rx
            // Chord direction pitched ~26 deg into the wind plane
            val cx = tx * pitchCos; val cy = ty * pitchCos; val cz = pitchSin
            // Outward blade normal (front face points predominantly toward +Z)
            val bnx = ry * pitchSin; val bny = -rx * pitchSin; val bnz = pitchCos
            val bx0 = rx * rIn; val by0 = ry * rIn
            val bx1 = rx * rOut; val by1 = ry * rOut
            val p0x = bx0 - cx * hwIn; val p0y = by0 - cy * hwIn; val p0z = wheelZ - cz * hwIn
            val p1x = bx1 - cx * hwOut; val p1y = by1 - cy * hwOut; val p1z = wheelZ - cz * hwOut
            val p2x = bx1 + cx * hwOut; val p2y = by1 + cy * hwOut; val p2z = wheelZ + cz * hwOut
            val p3x = bx0 + cx * hwIn; val p3y = by0 + cy * hwIn; val p3z = wheelZ + cz * hwIn
            // Subtle galvanized zinc-sheet variation across blades + red-painted outer tip band every 3rd blade
            val zinc = 0.80f + (bi % 3) * 0.035f
            val br = zinc; val bg = zinc + 0.02f; val bb = zinc + 0.05f
            // Front face (+normal)
            m.addQuad(
                metalMat, CustomWorldMat.NONE,
                p0x, p0y, p0z, 0f, 0f,
                p1x, p1y, p1z, 1f, 0f,
                p2x, p2y, p2z, 1f, 1f,
                p3x, p3y, p3z, 0f, 1f,
                br, bg, bb, 0.82f, 1.00f, 1.02f, 0.84f
            )
            // Back face (-normal, offset slightly by blade sheet thickness)
            val oxB = -bnx * thick; val oyB = -bny * thick; val ozB = -bnz * thick
            m.addQuad(
                metalMat, CustomWorldMat.NONE,
                p0x + oxB, p0y + oyB, p0z + ozB, 0f, 0f,
                p3x + oxB, p3y + oyB, p3z + ozB, 0f, 1f,
                p2x + oxB, p2y + oyB, p2z + ozB, 1f, 1f,
                p1x + oxB, p1y + oyB, p1z + ozB, 1f, 0f,
                br * 0.90f, bg * 0.90f, bb * 0.92f, 0.80f, 0.82f, 0.98f, 0.96f
            )
        }

        // --- BAND 2: Weathered Barn-Red Tail Rudder Vane (points downwind -Z) ---
        m.setUvBoneOffset(20f)
        // Tapered trapezoidal timber/sheet rudder fin (narrow near boom, tall & bold at trailing edge)
        val zFront = -0.96f; val zBack = -2.38f
        val yFTop = 0.24f; val yFBot = -0.22f
        val yBTop = 0.56f; val yBBot = -0.44f
        val hTh = 0.030f
        // Right (+X) and Left (-X) faces of barn-red rudder vane
        m.addQuad(
            vaneMat, CustomWorldMat.NONE,
            hTh, yFBot, zFront, 0f, 1f,
            hTh, yBBot, zBack, 1.4f, 1f,
            hTh, yBTop, zBack, 1.4f, 0f,
            hTh, yFTop, zFront, 0f, 0f,
            0.94f, 0.34f, 0.24f, 0.86f, 0.90f, 1.02f, 0.96f
        )
        m.addQuad(
            vaneMat, CustomWorldMat.NONE,
            -hTh, yFBot, zFront, 0f, 1f,
            -hTh, yFTop, zFront, 0f, 0f,
            -hTh, yBTop, zBack, 1.4f, 0f,
            -hTh, yBBot, zBack, 1.4f, 1f,
            0.94f, 0.34f, 0.24f, 0.86f, 0.96f, 1.02f, 0.90f
        )
        // Top, bottom & trailing edge caps closing the rudder solidly
        m.addQuad(vaneMat, CustomWorldMat.NONE, -hTh, yFTop, zFront, 0f, 0f, hTh, yFTop, zFront, 0.2f, 0f, hTh, yBTop, zBack, 0.2f, 1f, -hTh, yBTop, zBack, 0f, 1f, 0.86f, 0.30f, 0.22f)
        m.addQuad(vaneMat, CustomWorldMat.NONE, -hTh, yFBot, zFront, 0f, 0f, -hTh, yBBot, zBack, 0f, 1f, hTh, yBBot, zBack, 0.2f, 1f, hTh, yFBot, zFront, 0.2f, 0f, 0.72f, 0.24f, 0.18f)
        m.addQuad(vaneMat, CustomWorldMat.NONE, -hTh, yBBot, zBack, 0f, 1f, -hTh, yBTop, zBack, 0f, 0f, hTh, yBTop, zBack, 0.2f, 0f, hTh, yBBot, zBack, 0.2f, 1f, 0.82f, 0.28f, 0.20f)
        // Forged-iron horizontal tail stiffener & cream painted center emblem bar on both sides
        m.addRod(metalMat, CustomWorldMat.NONE, 0f, 0.04f, -0.92f, 0f, 0.08f, -2.34f, 0.036f, 0.028f, 5, 0.34f, 0.36f, 0.39f)
        m.addBox(metalMat, CustomWorldMat.NONE, 0f, -0.04f, -1.78f, hTh * 2.35f, 0.16f, 0.88f, 0.94f, 0.90f, 0.80f)

        // --- BAND 3: Reciprocating Vertical Steel Pump Piston Rod ---
        m.setUvBoneOffset(30f)
        m.addCylinder(metalMat, CustomWorldMat.NONE, 0f, -WINDPUMP_TOWER_H - 0.10f, 0f, 0.046f, 0.046f, WINDPUMP_TOWER_H - 0.06f, 6, 0.50f, 0.53f, 0.57f, capTop = false)

        m.setUvBoneOffset(0f)
        return m.buildWindpumpUnitMesh()
    }
}
