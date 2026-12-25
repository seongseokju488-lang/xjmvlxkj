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

data class WorldTownHallData(
    val matChunks: List<WorldMatChunk>,
    val shadowVerts: FloatArray
)

/**
 * Ultra-Precision Monumental Anno 1800 Grand Imperial Town Hall ("아노 시청")
 * Sited on the open northern civic esplanade at (TOWN_HALL_X = 46, TOWN_HALL_Z = -96),
 * facing south toward the locked central village (strictly outside ±72 x ±62) and
 * connected via the Grand Ceremonial Boulevard directly to North Avenue.
 *
 * STANDING WORLD ARCHITECTURE RULE:
 * Town Hall ("아노 시청") is the LARGEST and TALLEST centerpiece building in the entire world
 * (~42u wide x 24.5u deep 3-story palatial U-shaped massing, 38.8u tall grand clock & bell
 * tower spire, twin 25.4u verdigris copper wing cupolas, and a 56u x 53u royal civic square)
 * — larger than every existing landmark (including Large Warehouse) and all future buildings.
 */
object WorldTownHallBuilder {

    private const val VERTEX_FLOATS = 11
    private const val TWO_PI = (PI * 2.0).toFloat()
    private const val MAX_VERTS_PER_CHUNK = 24000

    private fun lin(c: Float): Float = c.coerceIn(0f, 1f).pow(2.2f)

    /** Exact GPU Tier-0 terrain height matching WorldExpansionRenderer (144x144 over [-600, 600]). */
    private fun renderedTerrainY(px: Float, pz: Float): Float {
        if (abs(px) >= 600f || abs(pz) >= 600f) return WorldGeography.sampleTerrain(px, pz).height
        val minX = -600f
        val minZ = -600f
        val cols = 144
        val rows = 144
        val dx = 1200f / cols
        val dz = 1200f / rows
        val fx = ((px - minX) / dx).coerceIn(0f, cols - 0.0001f)
        val fz = ((pz - minZ) / dz).coerceIn(0f, rows - 0.0001f)
        val ix = fx.toInt().coerceIn(0, cols - 1)
        val iz = fz.toInt().coerceIn(0, rows - 1)
        val u = fx - ix
        val v = fz - iz
        val x0 = minX + ix * dx
        val x1 = x0 + dx
        val z0 = minZ + iz * dz
        val z1 = z0 + dz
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

    private class TownHallMeshBuilder(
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
        private var shadowArr = FloatArray(256 * 5)
        private var shadowSize = 0

        private var gx = ox
        private var gy = 0f
        private var gz = oz

        fun setOrigin(lx: Float, ly: Float, lz: Float) {
            gx = ox + lx
            gy = ly
            gz = oz + lz
        }

        fun resetOrigin() {
            gx = ox; gy = 0f; gz = oz
        }

        fun terrainY(lx: Float, lz: Float): Float = renderedTerrainY(ox + lx, oz + lz)

        fun terrainRange(cx: Float, cz: Float, hw: Float, hd: Float): Pair<Float, Float> {
            var lo = Float.POSITIVE_INFINITY
            var hi = Float.NEGATIVE_INFINITY
            for (sx in floatArrayOf(-1f, -0.5f, 0f, 0.5f, 1f)) {
                for (sz in floatArrayOf(-1f, -0.5f, 0f, 0.5f, 1f)) {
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
            val wax = gx + ax; val way = gy + ay; val waz = gz + az
            val wbx = gx + bx; val wby = gy + by; val wbz = gz + bz
            val wcx = gx + cx; val wcy = gy + cy; val wcz = gz + cz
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
            segs: Int = 10,
            angleOffset: Float = 0f,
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
                val a = angleOffset + frac * TWO_PI
                val ca = cos(a); val sa = sin(a)
                val nx = ca * nrS; val nz = sa * nrS
                bk.pushVert(gx + cx + ca * rBot, gy + yBot, gz + cz + sa * rBot, nx, nyS, nz, frac * uScale, vScale, lr * 0.78f, lg * 0.78f, lb * 0.78f)
                bk.pushVert(gx + cx + ca * rTop, gy + y1, gz + cz + sa * rTop, nx, nyS, nz, frac * uScale, 0f, lr, lg, lb)
            }
            for (i in 0 until segs) {
                val v0 = baseIdx + i * 2
                bk.pushTriIdx(v0, v0 + 1, v0 + 2)
                bk.pushTriIdx(v0 + 2, v0 + 1, v0 + 3)
            }
            if (capTop && rTop > 0.01f) {
                val cIdx = bk.pushVert(gx + cx, gy + y1, gz + cz, 0f, 1f, 0f, 0.5f, 0.5f, lr, lg, lb)
                val rimStart = bk.vertCount
                for (i in 0..segs) {
                    val a = angleOffset + (i.toFloat() / segs) * TWO_PI
                    val ca = cos(a); val sa = sin(a)
                    bk.pushVert(gx + cx + ca * rTop, gy + y1, gz + cz + sa * rTop, 0f, 1f, 0f, 0.5f + ca * 0.5f, 0.5f + sa * 0.5f, lr * 0.96f, lg * 0.96f, lb * 0.96f)
                }
                for (i in 0 until segs) {
                    bk.pushTriIdx(cIdx, rimStart + i + 1, rimStart + i)
                }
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
                val ao = 0.72f + (sp * 0.5f + 0.5f) * 0.30f
                for (iseg in 0..segs) {
                    val u = iseg.toFloat() / segs
                    val theta = u * TWO_PI
                    val ct = cos(theta); val st = sin(theta)
                    val nx = cp * ct; val ny = sp; val nz = cp * st
                    bk.pushVert(gx + cx + nx * rx, gy + cy + ny * ry, gz + cz + nz * rz, nx, ny, nz, u * 2f, v * 2f, lr * ao, lg * ao, lb * ao)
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

        /** Steep Anno 1800 pitched gable roof with dressed-stone parapet verges (matching Market Hall & Grand Warehouse!). */
        fun addGableRoof(
            wallMat: MatId, roofMat: MatId,
            cx: Float, yBot: Float, cz: Float,
            w: Float, d: Float, h: Float,
            overhang: Float = 0.42f,
            alongZ: Boolean = false,
            stoneParapet: Boolean = true
        ) {
            val hw = w * 0.5f; val hd = d * 0.5f
            val yTop = yBot + h
            if (alongZ) {
                val xL = cx - hw - overhang; val xR = cx + hw + overhang
                val zF = cz + hd + overhang; val zB = cz - hd - overhang
                val uL = max(1f, d * 0.55f)
                val vL = max(1f, sqrt((hw + overhang) * (hw + overhang) + h * h) * 0.58f)
                addQuad(roofMat, CustomWorldMat.NONE, xL, yBot, zB, 0f, vL, xL, yBot, zF, uL, vL, cx, yTop, zF, uL, 0f, cx, yTop, zB, 0f, 0f, 1f, 1f, 1f, 0.84f, 0.84f, 1.02f, 1.02f)
                addQuad(roofMat, CustomWorldMat.NONE, xR, yBot, zF, 0f, vL, xR, yBot, zB, uL, vL, cx, yTop, zB, uL, 0f, cx, yTop, zF, 0f, 0f, 1f, 1f, 1f, 0.84f, 0.84f, 1.02f, 1.02f)
                addTri(wallMat, CustomWorldMat.NONE, cx - hw, yBot, cz + hd, 0f, 1f, cx + hw, yBot, cz + hd, 1f, 1f, cx, yTop, cz + hd, 0.5f, 0f, 1f, 1f, 1f, 0.86f, 0.86f, 0.98f)
                addTri(wallMat, CustomWorldMat.NONE, cx + hw, yBot, cz - hd, 0f, 1f, cx - hw, yBot, cz - hd, 1f, 1f, cx, yTop, cz - hd, 0.5f, 0f, 1f, 1f, 1f, 0.86f, 0.86f, 0.98f)
                // Timber ridge cap
                addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, cx, yTop - 0.08f, cz, 0.20f, 0.18f, d + overhang * 2.04f)
                if (stoneParapet) {
                    // Crisp dressed stone pediment cornice & gable bargeboard trim on front (+Z) & back (-Z)
                    for (sz in floatArrayOf(-1f, 1f)) {
                        val gzFace = cz + sz * (hd + 0.06f)
                        addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, cx, yBot - 0.10f, gzFace, w + 0.36f, 0.18f, 0.24f)
                        val steps = 5
                        for (s in 0..steps) {
                            val t = s.toFloat() / steps
                            val px = hw * (1f - t)
                            val py = yBot + h * t
                            addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, cx - px, py - 0.05f, gzFace, 0.30f, 0.18f, 0.26f)
                            if (px > 0.05f) {
                                addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, cx + px, py - 0.05f, gzFace, 0.30f, 0.18f, 0.26f)
                            }
                        }
                    }
                }
            } else {
                val xL = cx - hw - overhang; val xR = cx + hw + overhang
                val zF = cz + hd + overhang; val zB = cz - hd - overhang
                val uL = max(1f, w * 0.55f)
                val vL = max(1f, sqrt((hd + overhang) * (hd + overhang) + h * h) * 0.58f)
                addQuad(roofMat, CustomWorldMat.NONE, xL, yBot, zF, 0f, vL, xR, yBot, zF, uL, vL, xR, yTop, cz, uL, 0f, xL, yTop, cz, 0f, 0f, 1f, 1f, 1f, 0.84f, 0.84f, 1.02f, 1.02f)
                addQuad(roofMat, CustomWorldMat.NONE, xR, yBot, zB, 0f, vL, xL, yBot, zB, uL, vL, xL, yTop, cz, uL, 0f, xR, yTop, cz, 0f, 0f, 1f, 1f, 1f, 0.84f, 0.84f, 1.02f, 1.02f)
                addTri(wallMat, CustomWorldMat.NONE, cx + hw, yBot, cz + hd, 0f, 1f, cx + hw, yBot, cz - hd, 1f, 1f, cx + hw, yTop, cz, 0.5f, 0f, 1f, 1f, 1f, 0.86f, 0.86f, 0.98f)
                addTri(wallMat, CustomWorldMat.NONE, cx - hw, yBot, cz - hd, 0f, 1f, cx - hw, yBot, cz + hd, 1f, 1f, cx - hw, yTop, cz, 0.5f, 0f, 1f, 1f, 1f, 0.86f, 0.86f, 0.98f)
                addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, cx, yTop - 0.08f, cz, w + overhang * 2.04f, 0.18f, 0.20f)
                if (stoneParapet) {
                    for (sx in floatArrayOf(-1f, 1f)) {
                        val gxFace = cx + sx * (hw + 0.06f)
                        addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, gxFace, yBot - 0.10f, cz, 0.24f, 0.18f, d + 0.36f)
                        val steps = 5
                        for (s in 0..steps) {
                            val t = s.toFloat() / steps
                            val pz = hd * (1f - t)
                            val py = yBot + h * t
                            addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, gxFace, py - 0.05f, cz - pz, 0.26f, 0.18f, 0.30f)
                            if (pz > 0.05f) {
                                addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, gxFace, py - 0.05f, cz + pz, 0.26f, 0.18f, 0.30f)
                            }
                        }
                    }
                }
            }
        }

        /** Classic Anno 1800 framed mullioned civic window with stone sill, keystone lintel & cross-bars. */
        fun addCivicWindow(
            cx: Float, yBot: Float, cz: Float,
            w: Float, h: Float,
            facingAxis: Int // 0 = +Z (south), 1 = -Z (north), 2 = +X (east), 3 = -X (west)
        ) {
            val darkR = 0.21f; val darkG = 0.26f; val darkB = 0.34f
            val sillH = max(0.14f, h * 0.085f)
            val lintelH = max(0.18f, h * 0.10f)
            val mulT = max(0.08f, w * 0.062f)
            when (facingAxis) {
                0, 1 -> {
                    val s = if (facingAxis == 0) 1f else -1f
                    // Stone sill, entablature lintel & keystone
                    addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, cx, yBot - sillH * 0.7f, cz + s * 0.09f, w + 0.38f, sillH, 0.28f)
                    addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, cx, yBot + h + 0.02f, cz + s * 0.11f, w + 0.46f, lintelH, 0.32f)
                    addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, cx, yBot + h + lintelH * 0.5f, cz + s * 0.14f, w * 0.26f, lintelH * 0.72f, 0.28f)
                    // Recessed dark glass pane + crisp cream casement mullions
                    addBox(MatId.ROOF_SLATE, CustomWorldMat.NONE, cx, yBot + 0.04f, cz + s * 0.03f, w, h, 0.10f, darkR, darkG, darkB)
                    addBox(MatId.WALL_CREAM, CustomWorldMat.NONE, cx, yBot + 0.04f, cz + s * 0.07f, mulT, h, 0.08f, 0.96f, 0.94f, 0.88f)
                    addBox(MatId.WALL_CREAM, CustomWorldMat.NONE, cx, yBot + h * 0.36f, cz + s * 0.07f, w, mulT * 0.85f, 0.08f, 0.96f, 0.94f, 0.88f)
                    addBox(MatId.WALL_CREAM, CustomWorldMat.NONE, cx, yBot + h * 0.68f, cz + s * 0.07f, w, mulT, 0.08f, 0.96f, 0.94f, 0.88f)
                }
                else -> {
                    val s = if (facingAxis == 2) 1f else -1f
                    addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, cx + s * 0.09f, yBot - sillH * 0.7f, cz, 0.28f, sillH, w + 0.38f)
                    addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, cx + s * 0.11f, yBot + h + 0.02f, cz, 0.32f, lintelH, w + 0.46f)
                    addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, cx + s * 0.14f, yBot + h + lintelH * 0.5f, cz, 0.28f, lintelH * 0.72f, w * 0.26f)
                    addBox(MatId.ROOF_SLATE, CustomWorldMat.NONE, cx + s * 0.03f, yBot + 0.04f, cz, 0.10f, h, w, darkR, darkG, darkB)
                    addBox(MatId.WALL_CREAM, CustomWorldMat.NONE, cx + s * 0.07f, yBot + 0.04f, cz, 0.08f, h, mulT, 0.96f, 0.94f, 0.88f)
                    addBox(MatId.WALL_CREAM, CustomWorldMat.NONE, cx + s * 0.07f, yBot + h * 0.36f, cz, 0.08f, mulT * 0.85f, w, 0.96f, 0.94f, 0.88f)
                    addBox(MatId.WALL_CREAM, CustomWorldMat.NONE, cx + s * 0.07f, yBot + h * 0.68f, cz, 0.08f, mulT, w, 0.96f, 0.94f, 0.88f)
                }
            }
        }

        /** Terrain-conforming beveled royal cobblestone civic plaza (zero floating flaps, zero Z-fighting!). */
        fun addCobblePlaza(x0: Float, x1: Float, z0: Float, z1: Float, hallCenterZ: Float, monZ: Float) {
            resetOrigin()
            val subX = 24
            val subZ = 22
            val bk = bucket(MatId.STONE_LIGHT, CustomWorldMat.NONE, (subX + 1) * (subZ + 1) + 16)
            val w = x1 - x0
            val d = z1 - z0
            val uRepeat = 16.0f
            val vRepeat = 15.0f

            fun liftAt(lx: Float, lz: Float): Float {
                val ex = min(lx - x0, x1 - lx)
                val ez = min(lz - z0, z1 - lz)
                val de = min(ex, ez)
                return if (de <= 0.01f) -0.18f
                else if (de < 1.65f) -0.18f + 0.30f * (de / 1.65f)
                else 0.12f
            }

            val baseIdx = bk.vertCount
            val cols = subX + 1
            for (iz in 0..subZ) {
                val tz = iz.toFloat() / subZ
                val lz = z0 + tz * d
                for (ix in 0..subX) {
                    val tx = ix.toFloat() / subX
                    val lx = x0 + tx * w
                    val ly = terrainY(lx, lz) + liftAt(lx, lz)
                    val hx = terrainY(lx + 0.8f, lz) - terrainY(lx - 0.8f, lz)
                    val hz = terrainY(lx, lz + 0.8f) - terrainY(lx, lz - 0.8f)
                    var nx = -hx; var ny = 1.6f; var nz = -hz
                    val nLen = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-4f)
                    nx /= nLen; ny /= nLen; nz /= nLen

                    // Royal cobblestone geometric paving borders, ceremonial promenade & monument AO
                    val ex = min(lx - x0, x1 - lx)
                    val ez = min(lz - z0, z1 - lz)
                    val de = min(ex, ez)
                    val isBorder = de in 1.1f..2.65f
                    val dMonument = hypot(lx, lz - monZ)
                    val isSouthWalkway = abs(lx) < 4.6f && lz > hallCenterZ + 7.5f
                    val isWestApproach = abs(lz - 18.0f) < 3.4f && lx < -3.0f
                    val isRingWalk = dMonument in 4.2f..6.4f
                    val shade = when {
                        isBorder -> 0.80f
                        isSouthWalkway || isWestApproach || isRingWalk -> 0.97f
                        else -> 0.88f
                    }
                    val monAo = 0.80f + 0.20f * ((dMonument - 3.0f) / 2.2f).coerceIn(0f, 1f)
                    val wave = sin(lx * 0.28f + lz * 0.26f) * 0.03f
                    val r = lin(((shade + wave) * 0.98f * monAo).coerceIn(0.48f, 1.05f))
                    val g = lin(((shade + wave) * 0.94f * monAo).coerceIn(0.46f, 1.02f))
                    val b = lin(((shade + wave) * 0.85f * monAo).coerceIn(0.42f, 0.95f))

                    bk.pushVert(ox + lx, ly, oz + lz, nx, ny, nz, tx * uRepeat, tz * vRepeat, r, g, b)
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

        /** European deciduous courtyard oak tree matching locked village trees. */
        fun addCourtyardOak(lx: Float, lz: Float, scale: Float, seed: Int) {
            resetOrigin()
            val gy = terrainY(lx, lz) + 0.08f
            val trunkH = 2.15f * scale
            // Low stone tree planter ring
            addCylinder(MatId.STONE_LIGHT, CustomWorldMat.NONE, lx, gy - 0.35f, lz, 0.78f * scale, 0.74f * scale, 0.58f, 10, r = 0.92f, g = 0.90f, b = 0.85f)
            addCylinder(MatId.TREE_BARK, CustomWorldMat.NONE, lx, gy - 0.15f, lz, 0.28f * scale, 0.17f * scale, trunkH + 0.25f, 7, r = 0.92f, g = 0.88f, b = 0.82f)
            val cr = 0.88f + (seed % 3) * 0.04f
            val cg = 0.97f + ((seed / 3) % 3) * 0.03f
            val cb = 0.80f + (seed % 2) * 0.04f
            val topY = gy + trunkH + 0.95f * scale
            addEllipsoid(MatId.TREE_LEAVES, CustomWorldMat.NONE, lx, topY, lz, 1.55f * scale, 1.32f * scale, 1.55f * scale, 5, 8, cr, cg, cb)
            val lobes = arrayOf(
                floatArrayOf(-0.88f, -0.22f, 0.55f, 1.05f),
                floatArrayOf(0.92f, -0.18f, 0.48f, 1.00f),
                floatArrayOf(-0.48f, -0.22f, -0.88f, 1.02f),
                floatArrayOf(0.72f, -0.25f, -0.72f, 0.96f),
                floatArrayOf(0.08f, 0.76f, -0.06f, 0.98f)
            )
            for (l in lobes) {
                addEllipsoid(MatId.TREE_LEAVES, CustomWorldMat.NONE, lx + l[0] * scale, topY + l[1] * scale, lz + l[2] * scale, l[3] * scale, l[3] * 0.82f * scale, l[3] * scale, 4, 7, cr * 1.02f, cg * 1.03f, cb)
            }
            addShadowBlob(lx, lz, 1.95f * scale)
        }

        /** Classic grand wrought-iron Anno 1800 plaza gas lamp post. */
        fun addStreetLamp(lx: Float, lz: Float) {
            resetOrigin()
            val gy = terrainY(lx, lz) + 0.10f
            addCylinder(MatId.TIMBER_DARK, CustomWorldMat.NONE, lx, gy - 0.30f, lz, 0.24f, 0.16f, 0.72f, 8, r = 0.34f, g = 0.36f, b = 0.38f)
            addCylinder(MatId.TIMBER_DARK, CustomWorldMat.NONE, lx, gy + 0.40f, lz, 0.085f, 0.06f, 2.85f, 6, r = 0.30f, g = 0.32f, b = 0.35f)
            // Warm glowing brass-framed lantern head + verdigris copper cap
            addBox(MatId.WALL_CREAM, CustomWorldMat.NONE, lx, gy + 3.20f, lz, 0.38f, 0.48f, 0.38f, 1.06f, 0.97f, 0.74f)
            addCylinder(MatId.ROOF_COPPER, CustomWorldMat.NONE, lx, gy + 3.68f, lz, 0.34f, 0.04f, 0.34f, 6)
        }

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

        fun build(): WorldTownHallData {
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
            return WorldTownHallData(
                matChunks = chunks,
                shadowVerts = shadowArr.copyOf(shadowSize)
            )
        }
    }

    // =========================================================================
    // MASTER MONUMENTAL ANNO 1800 GRAND IMPERIAL TOWN HALL BUILDER ("아노 시청")
    // Largest & Tallest Main Centerpiece Building in the Entire World!
    // Building: 42.0u wide x 24.5u deep | 3 Stories (eave 14.4u, ridge 20.8u)
    // Wing Copper Cupolas: 25.4u | Central Imperial Clock Spire: 38.8u
    // Royal Civic Plaza: 56.0u wide x 53.0u deep (native 1.0 monumental scale)
    // =========================================================================
    fun buildTownHall(): WorldTownHallData {
        val m = TownHallMeshBuilder(WorldGeography.TOWN_HALL_X, WorldGeography.TOWN_HALL_Z)
        val hallZ = -6.5f
        val monZ = 15.0f

        // ---------------------------------------------------------------------
        // 1. GRAND ROYAL COBBLESTONE CIVIC SQUARE (56u wide x 53u deep!)
        // ---------------------------------------------------------------------
        m.addCobblePlaza(-28.0f, 28.0f, -25.5f, 27.5f, hallZ, monZ)

        // Dressed-stone plaza perimeter bollards along south & east edges (open south & west boulevards!)
        m.resetOrigin()
        for (bx in floatArrayOf(-25.5f, -20.5f, -15.5f, -10.5f, -6.2f, 6.2f, 10.5f, 15.5f, 20.5f, 25.5f)) {
            val by = m.terrainY(bx, 26.0f) + 0.10f
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, bx, by - 0.45f, 26.0f, 0.62f, 1.25f, 0.62f, 0.92f, 0.90f, 0.85f)
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, bx, by + 0.78f, 26.0f, 0.76f, 0.16f, 0.76f, 0.96f, 0.94f, 0.90f)
        }
        for (bz in floatArrayOf(-20.0f, -12.0f, -4.0f, 4.0f, 12.0f, 20.0f)) {
            val by = m.terrainY(26.4f, bz) + 0.10f
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, 26.4f, by - 0.45f, bz, 0.62f, 1.25f, 0.62f, 0.92f, 0.90f, 0.85f)
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, 26.4f, by + 0.78f, bz, 0.76f, 0.16f, 0.76f, 0.96f, 0.94f, 0.90f)
        }

        // ---------------------------------------------------------------------
        // 2. MONUMENTAL 3-STORY PALATIAL TOWN HALL BODY (42.0u wide x 24.5u deep!)
        //    - Ground Floor: Weathered Anno Red-Brick Civic Arcade
        //    - 2nd Floor Piano Nobile: Warm Cream Plaster + Stone Corner Quoins
        //    - 3rd Floor Imperial Assembly Gallery: Cream Plaster + Stone Cornice
        //    - Twin Projecting 3-Story Senate Wings + Twin Verdigris Copper Domes
        //    - Central Projecting Triumphal Entrance Portico + Proclamation Balcony
        // ---------------------------------------------------------------------
        val mainW = 28.0f; val mainD = 12.6f
        val wingW = 8.4f; val wingD = 18.4f; val wingX = 16.8f; val wingZ = 2.4f
        val porticoW = 10.6f; val porticoD = 15.6f; val porticoZ = 1.4f

        // Measure terrain range across entire 44u x 24u building footprint so foundation skirt never gaps or clips!
        val (hLo, hHi) = m.terrainRange(0f, hallZ + 1.5f, 22.0f, 12.0f)
        val baseY = hHi + 0.12f
        val skirt = (baseY - hLo) + 1.85f
        val plinthTop = 1.45f
        val groundH = 4.35f
        val belt1Y = plinthTop + groundH      // 5.80f
        val midH = 4.50f
        val belt2Y = belt1Y + midH            // 10.30f
        val topH = 4.10f
        val eaveY = belt2Y + topH             // 14.40f

        m.setOrigin(0f, baseY, hallZ)

        // A. Deep Dressed-Ashlar Stone Podium Plinth under Main Hall, Twin Senate Wings & Triumphal Portico
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, -skirt, 0f, mainW + 1.20f, skirt + plinthTop, mainD + 1.20f, 0.94f, 0.92f, 0.87f, uScale = 9.0f, vScale = 1.2f)
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, plinthTop - 0.18f, 0f, mainW + 1.44f, 0.24f, mainD + 1.44f, 0.97f, 0.95f, 0.90f)
        for (sx in floatArrayOf(-1f, 1f)) {
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, sx * wingX, -skirt, wingZ, wingW + 1.05f, skirt + plinthTop, wingD + 1.05f, 0.94f, 0.92f, 0.87f, uScale = 4.5f, vScale = 1.2f)
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, sx * wingX, plinthTop - 0.18f, wingZ, wingW + 1.28f, 0.24f, wingD + 1.28f, 0.97f, 0.95f, 0.90f)
        }
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, -skirt, porticoZ, porticoW + 1.10f, skirt + plinthTop + 0.08f, porticoD + 1.10f, 0.96f, 0.94f, 0.89f, uScale = 5.2f, vScale = 1.2f)
        // Grand front colonnade podium deck extending south under the 6 monumental entrance columns
        val portFrontZ = porticoZ + porticoD * 0.5f // 9.20f
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, -skirt, portFrontZ + 1.15f, porticoW + 0.60f, skirt + plinthTop + 0.06f, 2.60f, 0.96f, 0.94f, 0.89f)

        // B. Ground Floor: Authentic Anno 1800 Weathered Red-Brick Civic Arcade (y = 1.45 -> 5.80)
        m.addBox(MatId.WALL_BRICK, CustomWorldMat.NONE, 0f, plinthTop, 0f, mainW, groundH, mainD, uScale = 8.4f, vScale = 1.85f)
        for (sx in floatArrayOf(-1f, 1f)) {
            m.addBox(MatId.WALL_BRICK, CustomWorldMat.NONE, sx * wingX, plinthTop, wingZ, wingW, groundH, wingD, uScale = 4.2f, vScale = 1.85f)
        }
        m.addBox(MatId.WALL_BRICK, CustomWorldMat.NONE, 0f, plinthTop, porticoZ, porticoW, groundH, porticoD, uScale = 4.4f, vScale = 1.85f)

        // Heavy Dressed-Stone 1st Belt Course dividing Red-Brick Ground Arcade & 2nd Floor Piano Nobile
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, belt1Y - 0.14f, 0f, mainW + 0.72f, 0.36f, mainD + 0.72f)
        for (sx in floatArrayOf(-1f, 1f)) {
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, sx * wingX, belt1Y - 0.14f, wingZ, wingW + 0.64f, 0.36f, wingD + 0.64f)
        }
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, belt1Y - 0.14f, porticoZ, porticoW + 0.68f, 0.40f, porticoD + 0.68f)

        // C. 2nd Floor Piano Nobile & 3rd Floor Imperial Assembly Gallery (Warm Cream Plaster + Stone Pilasters!)
        val upperTotalH = midH + topH
        m.addBox(MatId.WALL_CREAM, CustomWorldMat.NONE, 0f, belt1Y + 0.18f, 0f, mainW, upperTotalH, mainD, uScale = 8.2f, vScale = 3.2f)
        // 2nd Stone Stringcourse dividing 2nd & 3rd Floors
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, belt2Y - 0.10f, 0f, mainW + 0.56f, 0.28f, mainD + 0.56f)

        for (sx in floatArrayOf(-1f, 1f)) {
            val wx = sx * wingX
            m.addBox(MatId.WALL_CREAM, CustomWorldMat.NONE, wx, belt1Y + 0.18f, wingZ, wingW, upperTotalH + 0.35f, wingD, uScale = 4.0f, vScale = 3.3f)
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, wx, belt2Y - 0.10f, wingZ, wingW + 0.52f, 0.28f, wingD + 0.52f)
            // Monumental Full-Height Dressed-Stone Corner Quoins & Pilasters framing both Senate Wings
            for (cx in floatArrayOf(-wingW * 0.48f, wingW * 0.48f)) {
                for (cz in floatArrayOf(-wingD * 0.48f, wingD * 0.48f)) {
                    m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, wx + cx, plinthTop, wingZ + cz, 0.64f, groundH + upperTotalH + 0.38f, 0.64f)
                }
            }
            // Wing top entablature cornice
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, wx, eaveY + 0.20f, wingZ, wingW + 0.72f, 0.36f, wingD + 0.72f)
        }

        // Central Projecting Triumphal Entrance Pavilion rising slightly proud for an imperial pediment!
        m.addBox(MatId.WALL_CREAM, CustomWorldMat.NONE, 0f, belt1Y + 0.18f, porticoZ, porticoW, upperTotalH + 0.65f, porticoD, uScale = 4.4f, vScale = 3.4f)
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, belt2Y - 0.10f, porticoZ, porticoW + 0.56f, 0.30f, porticoD + 0.56f)
        for (px in floatArrayOf(-porticoW * 0.48f, porticoW * 0.48f)) {
            for (pz in floatArrayOf(-porticoD * 0.48f, porticoD * 0.48f)) {
                m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, px, plinthTop, porticoZ + pz, 0.66f, groundH + upperTotalH + 0.68f, 0.66f)
            }
        }
        // Main Hall heavy dressed-stone & dark-oak eave entablature cornice
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, eaveY - 0.18f, 0f, mainW + 0.78f, 0.34f, mainD + 0.78f)
        m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0f, eaveY + 0.12f, 0f, mainW + 0.58f, 0.22f, mainD + 0.58f)

        // D. Grand South Triumphal Entrance Portal, 6 Classical Columns & Imperial Proclamation Balcony!
        // Recessed giant carved double oak civic doors + arched stone surround
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, plinthTop, portFrontZ + 0.04f, 4.45f, 3.85f, 0.32f, 0.95f, 0.93f, 0.88f)
        m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0f, plinthTop, portFrontZ + 0.14f, 3.60f, 3.48f, 0.26f, 0.72f, 0.64f, 0.56f)
        m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0f, plinthTop, portFrontZ + 0.28f, 0.22f, 3.48f, 0.14f)
        // Gilded door transom crest
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, 0f, plinthTop + 3.48f, portFrontZ + 0.22f, 3.55f, 0.24f, 0.16f)

        // 6 Monumental Classical Limestone Columns supporting the Grand Proclamation Balcony
        for (px in floatArrayOf(-4.35f, -3.20f, -2.05f, 2.05f, 3.20f, 4.35f)) {
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, px, plinthTop, portFrontZ + 1.55f, 0.76f, 0.42f, 0.76f)
            m.addCylinder(MatId.STONE_LIGHT, CustomWorldMat.NONE, px, plinthTop + 0.40f, portFrontZ + 1.55f, 0.30f, 0.26f, groundH - 0.68f, 12)
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, px, belt1Y - 0.34f, portFrontZ + 1.55f, 0.76f, 0.28f, 0.76f)
        }
        // Deep Projecting Imperial Proclamation Balcony Slab over the South Entrance
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, belt1Y - 0.14f, portFrontZ + 1.15f, 9.65f, 0.42f, 2.45f, 0.96f, 0.94f, 0.90f)
        // Ornate Stone & Wrought-Iron Balcony Balustrade
        for (bx in floatArrayOf(-4.65f, -2.32f, 0f, 2.32f, 4.65f)) {
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, bx, belt1Y + 0.26f, portFrontZ + 2.22f, 0.36f, 1.12f, 0.36f)
        }
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, belt1Y + 1.32f, portFrontZ + 2.22f, 9.55f, 0.18f, 0.28f)
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, -4.65f, belt1Y + 1.32f, portFrontZ + 1.14f, 0.26f, 0.18f, 2.24f)
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, 4.65f, belt1Y + 1.32f, portFrontZ + 1.14f, 0.26f, 0.18f, 2.24f)
        for (ri in -16..16) {
            if (ri % 8 == 0) continue
            m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, ri * 0.28f, belt1Y + 0.28f, portFrontZ + 2.22f, 0.08f, 1.04f, 0.08f)
        }
        // Monumental 2nd-Floor Trio of Arched Balcony French Doors & 3rd-Floor Imperial Assembly Windows
        m.addCivicWindow(0f, belt1Y + 0.42f, portFrontZ + 0.04f, 2.45f, 3.25f, facingAxis = 0)
        for (sx in floatArrayOf(-1f, 1f)) {
            m.addCivicWindow(sx * 3.15f, belt1Y + 0.56f, portFrontZ + 0.04f, 1.65f, 2.85f, facingAxis = 0)
            // Paired Classical Upper Columns framing the 2nd & 3rd story central triumphal bay!
            m.addCylinder(MatId.STONE_LIGHT, CustomWorldMat.NONE, sx * 1.85f, belt1Y + 0.24f, portFrontZ + 0.42f, 0.28f, 0.24f, upperTotalH + 0.28f, 10)
            m.addCylinder(MatId.STONE_LIGHT, CustomWorldMat.NONE, sx * 4.55f, belt1Y + 0.24f, portFrontZ + 0.42f, 0.28f, 0.24f, upperTotalH + 0.28f, 10)
        }
        m.addCivicWindow(0f, belt2Y + 0.58f, portFrontZ + 0.04f, 2.30f, 2.55f, facingAxis = 0)
        for (sx in floatArrayOf(-1f, 1f)) {
            m.addCivicWindow(sx * 3.15f, belt2Y + 0.62f, portFrontZ + 0.04f, 1.60f, 2.38f, facingAxis = 0)
        }
        // Giant Gilded Imperial Civic Sunburst Medallion mounted vertically on the South Triumphal Pediment!
        m.addEllipsoid(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, 0f, eaveY + 2.75f, portFrontZ + 0.14f, 1.24f, 1.24f, 0.20f, 6, 14)
        m.addEllipsoid(MatId.ROOF_COPPER, CustomWorldMat.NONE, 0f, eaveY + 2.75f, portFrontZ + 0.26f, 0.68f, 0.68f, 0.16f, 5, 12)

        // E. Rhythmic 3-Story Anno 1800 Mullioned Civic Windows across South, North, East & West Facades
        // Main Hall Facade Bays (3 bays each side between central portico and twin Senate Wings!)
        for (wx in floatArrayOf(-10.8f, -8.5f, -6.4f, 6.4f, 8.5f, 10.8f)) {
            // South (+Z)
            m.addCivicWindow(wx, plinthTop + 0.88f, mainD * 0.5f, 1.48f, 2.30f, 0)
            m.addCivicWindow(wx, belt1Y + 0.78f, mainD * 0.5f, 1.56f, 2.68f, 0)
            m.addCivicWindow(wx, belt2Y + 0.72f, mainD * 0.5f, 1.48f, 2.22f, 0)
            // North (-Z)
            m.addCivicWindow(wx, plinthTop + 0.88f, -mainD * 0.5f, 1.48f, 2.30f, 1)
            m.addCivicWindow(wx, belt1Y + 0.78f, -mainD * 0.5f, 1.56f, 2.68f, 1)
            m.addCivicWindow(wx, belt2Y + 0.72f, -mainD * 0.5f, 1.48f, 2.22f, 1)
        }
        // Twin Flanking 3-Story Senate Wings (South, North, Outer East/West, and Inner Courtyard Facades!)
        for (sx in floatArrayOf(-1f, 1f)) {
            val wcx = sx * wingX
            // Twin South & North wing front windows per floor
            for (oxW in floatArrayOf(-1.95f, 1.95f)) {
                m.addCivicWindow(wcx + oxW, plinthTop + 0.88f, wingZ + wingD * 0.5f, 1.62f, 2.35f, 0)
                m.addCivicWindow(wcx + oxW, belt1Y + 0.78f, wingZ + wingD * 0.5f, 1.70f, 2.75f, 0)
                m.addCivicWindow(wcx + oxW, belt2Y + 0.72f, wingZ + wingD * 0.5f, 1.60f, 2.28f, 0)
                m.addCivicWindow(wcx + oxW, plinthTop + 0.88f, wingZ - wingD * 0.5f, 1.56f, 2.30f, 1)
                m.addCivicWindow(wcx + oxW, belt1Y + 0.78f, wingZ - wingD * 0.5f, 1.64f, 2.68f, 1)
                m.addCivicWindow(wcx + oxW, belt2Y + 0.72f, wingZ - wingD * 0.5f, 1.56f, 2.24f, 1)
            }
            // Outer East (+X) / West (-X) 5-bay majestic side facades!
            val sideFace = if (sx > 0f) 2 else 3
            val sideX = wcx + sx * wingW * 0.5f
            for (wz in floatArrayOf(-4.4f, -1.0f, 2.4f, 5.8f, 9.2f)) {
                m.addCivicWindow(sideX, plinthTop + 0.88f, wz, 1.55f, 2.30f, sideFace)
                m.addCivicWindow(sideX, belt1Y + 0.78f, wz, 1.62f, 2.68f, sideFace)
                m.addCivicWindow(sideX, belt2Y + 0.72f, wz, 1.55f, 2.22f, sideFace)
            }
            // Inner courtyard-facing wing bays (south of main hall!)
            val innerFace = if (sx > 0f) 3 else 2
            val innerX = wcx - sx * wingW * 0.5f
            for (wz in floatArrayOf(7.8f, 10.2f)) {
                m.addCivicWindow(innerX, plinthTop + 0.88f, wz, 1.38f, 2.22f, innerFace)
                m.addCivicWindow(innerX, belt1Y + 0.78f, wz, 1.44f, 2.58f, innerFace)
                m.addCivicWindow(innerX, belt2Y + 0.72f, wz, 1.38f, 2.16f, innerFace)
            }
        }
        // Grand Rear North Portal & Upper Gallery Windows
        val portBackZ = porticoZ - porticoD * 0.5f
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, plinthTop, portBackZ - 0.08f, 3.85f, 3.60f, 0.28f)
        m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0f, plinthTop, portBackZ - 0.16f, 3.10f, 3.25f, 0.24f, 0.72f, 0.64f, 0.56f)
        for (nxW in floatArrayOf(-2.85f, 0f, 2.85f)) {
            m.addCivicWindow(nxW, belt1Y + 0.78f, portBackZ - 0.04f, 1.65f, 2.68f, 1)
            m.addCivicWindow(nxW, belt2Y + 0.72f, portBackZ - 0.04f, 1.58f, 2.25f, 1)
        }

        // F. Steep Charcoal-Slate Anno 1800 Gable Roofs + Twin Verdigris Copper Wing Cupola Domes!
        val mainRidgeH = 6.40f // ridge at y = 20.80f
        m.addGableRoof(MatId.WALL_CREAM, MatId.ROOF_SLATE, 0f, eaveY, 0f, mainW, mainD, mainRidgeH, overhang = 0.74f, alongZ = false, stoneParapet = true)
        for (sx in floatArrayOf(-1f, 1f)) {
            val wx = sx * wingX
            m.addGableRoof(MatId.WALL_CREAM, MatId.ROOF_SLATE, wx, eaveY + 0.35f, wingZ, wingW, wingD, 5.20f, overhang = 0.62f, alongZ = true, stoneParapet = true)

            // Twin Octagonal Verdigris Green-Copper Pavilion Cupolas crowning both Senate Wings (y = 18.0 -> 25.4u!)
            val cupZ = wingZ + 3.8f
            val cupBaseY = eaveY + 3.40f // 17.80f (seated cleanly on the wing roof ridge)
            m.addCylinder(MatId.STONE_LIGHT, CustomWorldMat.NONE, wx, cupBaseY, cupZ, 2.15f, 2.08f, 1.85f, 8)
            m.addCylinder(MatId.STONE_LIGHT, CustomWorldMat.NONE, wx, cupBaseY + 1.80f, cupZ, 2.34f, 2.28f, 0.32f, 8)
            // Fluted copper baroque cupola dome
            m.addCylinder(MatId.ROOF_COPPER, CustomWorldMat.NONE, wx, cupBaseY + 2.08f, cupZ, 2.18f, 1.32f, 1.68f, 8)
            m.addEllipsoid(MatId.ROOF_COPPER, CustomWorldMat.NONE, wx, cupBaseY + 2.75f, cupZ, 2.02f, 1.05f, 2.02f, 5, 8)
            m.addCylinder(MatId.ROOF_COPPER, CustomWorldMat.NONE, wx, cupBaseY + 3.68f, cupZ, 0.92f, 0.08f, 2.45f, 8)
            m.addEllipsoid(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, wx, cupBaseY + 6.20f, cupZ, 0.28f, 0.28f, 0.28f, 4, 7)
            m.addCylinder(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, wx, cupBaseY + 6.45f, cupZ, 0.08f, 0.025f, 1.15f, 6)
        }
        // Central Triumphal Pediment Cross-Gable Roof (ridge at y = 20.85f)
        m.addGableRoof(MatId.WALL_CREAM, MatId.ROOF_SLATE, 0f, eaveY + 0.65f, porticoZ, porticoW, porticoD, 5.80f, overhang = 0.66f, alongZ = true, stoneParapet = true)

        // 12 Classic Gabled Attic Dormer Windows along main slate roof slopes (6 south + 6 north!)
        for (dx in floatArrayOf(-11.2f, -8.8f, -6.6f, 6.6f, 8.8f, 11.2f)) {
            for (sz in floatArrayOf(-1f, 1f)) {
                val dz = sz * 4.15f
                m.addBox(MatId.WALL_CREAM, CustomWorldMat.NONE, dx, eaveY + 1.25f, dz, 1.68f, 1.85f, 2.25f)
                m.addGableRoof(MatId.WALL_CREAM, MatId.ROOF_SLATE, dx, eaveY + 3.08f, dz, 1.68f, 2.25f, 1.18f, overhang = 0.26f, alongZ = true, stoneParapet = false)
                m.addBox(MatId.ROOF_SLATE, CustomWorldMat.NONE, dx, eaveY + 1.52f, dz + sz * 1.15f, 0.96f, 1.24f, 0.10f, 0.22f, 0.27f, 0.34f)
            }
        }

        // 4 Tall Stepped Red-Brick & Dressed-Stone Civic Chimneys with Terracotta Chimney Pots
        for (chX in floatArrayOf(-12.2f, -7.8f, 7.8f, 12.2f)) {
            val chZ = -3.45f
            m.addBox(MatId.WALL_BRICK, CustomWorldMat.NONE, chX, eaveY + 0.9f, chZ, 1.38f, 6.20f, 1.38f)
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, chX, eaveY + 7.05f, chZ, 1.72f, 0.36f, 1.72f)
            for (po in floatArrayOf(-0.32f, 0.32f)) {
                m.addCylinder(MatId.ROOF_TERRACOTTA, CustomWorldMat.NONE, chX + po, eaveY + 7.38f, chZ, 0.19f, 0.15f, 0.65f, 7)
            }
        }

        // ---------------------------------------------------------------------
        // 3. COLOSSAL CENTRAL IMPERIAL CLOCK & BELL TOWER (y = 17.6 -> 38.8u!)
        //    Soars high above every landmark on the map as the main world beacon!
        // ---------------------------------------------------------------------
        val towerZ = 0.45f
        val towerBaseY = eaveY + 3.20f // 17.60f (anchored deep into the central roof intersection)
        val shaftW = 5.60f
        val shaftH = 9.40f
        val clockTopY = towerBaseY + shaftH // 27.00f

        // Tiered stone podium + red-brick lower shaft + stone gallery belt + cream upper clock chamber
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, towerBaseY, towerZ, shaftW + 0.72f, 2.15f, shaftW + 0.72f)
        m.addBox(MatId.WALL_BRICK, CustomWorldMat.NONE, 0f, towerBaseY + 2.05f, towerZ, shaftW, shaftH * 0.42f, shaftW, uScale = 2.6f, vScale = 1.6f)
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, towerBaseY + 2.00f + shaftH * 0.40f, towerZ, shaftW + 0.64f, 0.42f, shaftW + 0.64f)
        m.addBox(MatId.WALL_CREAM, CustomWorldMat.NONE, 0f, towerBaseY + 2.05f + shaftH * 0.42f, towerZ, shaftW, shaftH * 0.58f, shaftW, uScale = 2.6f, vScale = 1.8f)
        // Corner stone quoins framing the clock tower shaft
        for (qx in floatArrayOf(-1f, 1f)) {
            for (qz in floatArrayOf(-1f, 1f)) {
                m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, qx * (shaftW * 0.48f), towerBaseY + 2.00f, towerZ + qz * (shaftW * 0.48f), 0.62f, shaftH + 0.10f, 0.62f)
            }
        }
        // Projecting corbelled stone viewing balcony cornice + corner stone pinnacles at clockTopY
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, clockTopY - 0.12f, towerZ, shaftW + 1.25f, 0.56f, shaftW + 1.25f)
        for (qx in floatArrayOf(-1f, 1f)) {
            for (qz in floatArrayOf(-1f, 1f)) {
                val px = qx * (shaftW * 0.54f)
                val pz = towerZ + qz * (shaftW * 0.54f)
                m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, px, clockTopY + 0.42f, pz, 0.64f, 1.35f, 0.64f)
                m.addCylinder(MatId.ROOF_COPPER, CustomWorldMat.NONE, px, clockTopY + 1.75f, pz, 0.34f, 0.04f, 0.92f, 6)
            }
        }

        // Four Gigantic Gold-Rimmed Civic Clock Faces (2.70u x 2.70u on South, North, East, West!)
        val clockCenterY = clockTopY - 2.15f
        val clockHalf = shaftW * 0.5f + 0.12f
        for (sz in floatArrayOf(-1f, 1f)) {
            val fz = towerZ + sz * clockHalf
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, 0f, clockCenterY - 1.35f, fz, 2.70f, 2.70f, 0.20f)
            m.addBox(MatId.WALL_CREAM, CustomWorldMat.NONE, 0f, clockCenterY - 1.14f, fz + sz * 0.08f, 2.28f, 2.28f, 0.14f, 0.99f, 0.98f, 0.94f)
            // Bold clock hands (10:10 civic display) + center brass boss
            m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0.05f, clockCenterY - 0.06f, fz + sz * 0.16f, 0.14f, 0.92f, 0.08f)
            m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0.34f, clockCenterY - 0.06f, fz + sz * 0.16f, 0.72f, 0.14f, 0.08f)
        }
        for (sx in floatArrayOf(-1f, 1f)) {
            val fx = sx * clockHalf
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, fx, clockCenterY - 1.35f, towerZ, 0.20f, 2.70f, 2.70f)
            m.addBox(MatId.WALL_CREAM, CustomWorldMat.NONE, fx + sx * 0.08f, clockCenterY - 1.14f, towerZ, 0.14f, 2.28f, 2.28f, 0.99f, 0.98f, 0.94f)
            m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, fx + sx * 0.16f, clockCenterY - 0.06f, towerZ + 0.05f, 0.08f, 0.92f, 0.14f)
            m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, fx + sx * 0.16f, clockCenterY - 0.06f, towerZ + 0.34f, 0.08f, 0.14f, 0.72f)
        }

        // Open Octagonal Arcaded Belfry Lantern + Massive Hung Gilded-Bronze Civic Bell!
        val belfryY = clockTopY + 0.42f // 27.42f
        val belfryH = 3.45f
        m.addCylinder(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, belfryY - 0.06f, towerZ, 2.65f, 2.52f, 0.48f, 8)
        for (i in 0 until 8) {
            val a = (i.toFloat() / 8f) * TWO_PI + (PI.toFloat() / 8f)
            m.addCylinder(MatId.STONE_LIGHT, CustomWorldMat.NONE, cos(a) * 2.12f, belfryY + 0.36f, towerZ + sin(a) * 2.12f, 0.28f, 0.23f, belfryH, 8)
        }
        // Massive hung golden bronze civic bell visible inside the open octagonal belfry!
        m.addCylinder(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, 0f, belfryY + 1.05f, towerZ, 0.92f, 0.48f, 1.45f, 12)
        m.addCylinder(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0f, belfryY + 2.48f, towerZ, 0.14f, 0.14f, 1.25f, 6)

        // Soaring Verdigris Green-Copper Baroque Onion Dome + Octagonal Spire + Gilded Orb & Sunburst Finial!
        val domeY = belfryY + belfryH + 0.25f // 31.12f
        m.addCylinder(MatId.ROOF_COPPER, CustomWorldMat.NONE, 0f, domeY - 0.10f, towerZ, 2.95f, 2.82f, 0.54f, 8)
        // Flared baroque copper dome bell
        m.addCylinder(MatId.ROOF_COPPER, CustomWorldMat.NONE, 0f, domeY + 0.40f, towerZ, 2.90f, 1.72f, 2.05f, 8)
        m.addEllipsoid(MatId.ROOF_COPPER, CustomWorldMat.NONE, 0f, domeY + 1.20f, towerZ, 2.68f, 1.28f, 2.68f, 6, 10)
        // Upper lantern ring + slender verdigris copper needle spire reaching 38.8u!
        m.addCylinder(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, 0f, domeY + 2.38f, towerZ, 1.42f, 1.32f, 0.30f, 8)
        m.addCylinder(MatId.ROOF_COPPER, CustomWorldMat.NONE, 0f, domeY + 2.62f, towerZ, 1.28f, 0.10f, 3.65f, 8)
        m.addEllipsoid(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, 0f, domeY + 6.32f, towerZ, 0.42f, 0.42f, 0.42f, 5, 8)
        m.addCylinder(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, 0f, domeY + 6.65f, towerZ, 0.11f, 0.03f, 1.25f, 6)

        m.resetOrigin()

        // Rich soft shadow grounding beneath the monumental 3-story Town Hall & Senate Wings
        m.addShadowBlob(0f, hallZ, 16.5f)
        m.addShadowBlob(-wingX, hallZ + wingZ, 10.5f)
        m.addShadowBlob(wingX, hallZ + wingZ, 10.5f)

        // ---------------------------------------------------------------------
        // 4. ROYAL CIVIC FORECOURT: MONUMENTAL OBELISK, 4 IMPERIAL FLAGPOLES,
        //    PARTERRE HEDGES, CARVED OAK BENCHES, GAS LAMPS & 6 SHADE OAKS
        // ---------------------------------------------------------------------
        // Monumental Central Civic Obelisk & Octagonal Royal Floral Planter Square (z = +15.0)
        val monY = m.terrainY(0f, monZ) + 0.10f
        m.setOrigin(0f, monY, monZ)
        m.addCylinder(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, -0.65f, 0f, 3.55f, 3.42f, 1.28f, 8, r = 0.95f, g = 0.93f, b = 0.88f)
        m.addCylinder(MatId.FOLIAGE, CustomWorldMat.NONE, 0f, 0.55f, 0f, 2.95f, 2.84f, 0.42f, 8, r = 0.88f, g = 0.96f, b = 0.80f)
        for (i in 0 until 12) {
            val a = (i.toFloat() / 12f) * TWO_PI
            val isGold = (i % 2 == 0)
            m.addEllipsoid(
                MatId.CANVAS_COLOR, CustomWorldMat.NONE,
                cos(a) * 2.32f, 0.98f, sin(a) * 2.32f,
                0.42f, 0.28f, 0.42f, 3, 6,
                if (isGold) 0.96f else 0.78f,
                if (isGold) 0.78f else 0.22f,
                if (isGold) 0.22f else 0.22f
            )
        }
        // Tiered Dressed-Stone Civic Obelisk + Gilded Imperial Heraldic Globe Crest (height ~7.8u!)
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, 0.58f, 0f, 2.18f, 1.55f, 2.18f, 0.96f, 0.94f, 0.90f)
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, 2.10f, 0f, 1.52f, 2.65f, 1.52f, 0.98f, 0.96f, 0.92f)
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, 4.72f, 0f, 1.82f, 0.34f, 1.82f)
        m.addCylinder(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, 5.04f, 0f, 0.68f, 0.42f, 1.35f, 8)
        m.addEllipsoid(MatId.ROOF_COPPER, CustomWorldMat.NONE, 0f, 6.72f, 0f, 0.64f, 0.64f, 0.64f, 5, 8)
        m.addCylinder(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, 0f, 7.32f, 0f, 0.09f, 0.03f, 0.78f, 6)
        m.resetOrigin()
        m.addShadowBlob(0f, monZ, 4.2f)

        // 4 Tall Ceremonial Imperial Flagpoles flanking the Entrance & Royal Square (height ~8.4u!)
        val flagCoords = arrayOf(
            floatArrayOf(-6.8f, 8.2f), floatArrayOf(6.8f, 8.2f),
            floatArrayOf(-11.8f, 17.2f), floatArrayOf(11.8f, 17.2f)
        )
        for (fc in flagCoords) {
            val fx = fc[0]; val fz = fc[1]
            val fy = m.terrainY(fx, fz) + 0.10f
            m.setOrigin(fx, fy, fz)
            m.addCylinder(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, -0.45f, 0f, 0.56f, 0.44f, 1.05f, 8)
            m.addCylinder(MatId.TIMBER_BARN, CustomWorldMat.NONE, 0f, 0.55f, 0f, 0.10f, 0.065f, 7.85f, 6, r = 0.92f, g = 0.88f, b = 0.80f)
            m.addEllipsoid(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, 0f, 8.44f, 0f, 0.17f, 0.17f, 0.17f, 3, 6)
            // Fluttering crimson & gold imperial civic banner hanging cleanly from crossbar
            m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0.92f, 7.90f, 0f, 1.85f, 0.09f, 0.09f)
            m.addBox(MatId.CANVAS_COLOR, CustomWorldMat.NONE, 0.96f, 5.75f, 0f, 1.62f, 2.12f, 0.07f, 0.76f, 0.18f, 0.18f)
            m.addBox(MatId.CANVAS_COLOR, CustomWorldMat.NONE, 0.96f, 6.62f, 0.05f, 0.72f, 0.48f, 0.04f, 0.96f, 0.78f, 0.24f)
            m.resetOrigin()
        }

        // Clipped Emerald Boxwood Hedges & Royal Floral Parterres framing both Senate Wings!
        for (sx in floatArrayOf(-1f, 1f)) {
            val hx = sx * 16.8f
            val hz = 9.6f
            val hy = m.terrainY(hx, hz) + 0.10f
            m.setOrigin(hx, hy, hz)
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, -0.40f, 0f, 7.60f, 0.82f, 2.25f, 0.94f, 0.92f, 0.87f)
            m.addBox(MatId.FOLIAGE, CustomWorldMat.NONE, 0f, 0.40f, 0f, 7.05f, 0.86f, 1.75f, 0.86f, 0.96f, 0.78f)
            for (bi in -2..2) {
                m.addEllipsoid(MatId.CANVAS_COLOR, CustomWorldMat.NONE, bi * 1.45f, 1.28f, 0f, 0.36f, 0.24f, 0.34f, 3, 6, 0.96f, 0.74f, 0.22f)
            }
            m.resetOrigin()
        }

        // 8 Carved Oak Civic Benches framing the Royal Obelisk Plaza
        for (sx in floatArrayOf(-1f, 1f)) {
            for (bz in floatArrayOf(11.6f, 14.8f, 18.0f, 21.2f)) {
                val bx = sx * 8.4f
                val by = m.terrainY(bx, bz) + 0.10f
                m.setOrigin(bx, by, bz)
                m.addBox(MatId.TIMBER_BARN, CustomWorldMat.NONE, 0f, 0.42f, 0f, 0.68f, 0.12f, 2.15f, 0.86f, 0.78f, 0.68f)
                m.addBox(MatId.TIMBER_BARN, CustomWorldMat.NONE, sx * 0.28f, 0.54f, 0f, 0.10f, 0.52f, 2.15f, 0.84f, 0.76f, 0.66f)
                for (lz in floatArrayOf(-0.82f, 0.82f)) {
                    m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0f, -0.14f, lz, 0.58f, 0.58f, 0.14f)
                }
                m.resetOrigin()
            }
        }

        // 10 Tall Wrought-Iron Anno Gas Lamp Posts illuminating the Grand Civic Square & West Boulevard
        val lamps = arrayOf(
            floatArrayOf(-5.2f, 25.0f), floatArrayOf(5.2f, 25.0f),
            floatArrayOf(-15.5f, 23.0f), floatArrayOf(15.5f, 23.0f),
            floatArrayOf(-24.0f, 13.5f), floatArrayOf(24.0f, 13.5f),
            floatArrayOf(-24.5f, 21.8f),
            floatArrayOf(-24.5f, -4.5f), floatArrayOf(24.5f, -4.5f),
            floatArrayOf(0f, -21.5f)
        )
        for (lp in lamps) m.addStreetLamp(lp[0], lp[1])

        // 6 Lush Grand Courtyard Shade Oak Trees framing the corners and flanks of the Royal Plaza!
        m.addCourtyardOak(-23.2f, 23.8f, 1.55f, 13)
        m.addCourtyardOak(23.2f, 23.8f, 1.60f, 29)
        m.addCourtyardOak(-23.8f, 5.2f, 1.48f, 37)
        m.addCourtyardOak(23.8f, 5.2f, 1.52f, 53)
        m.addCourtyardOak(-23.5f, -20.5f, 1.50f, 41)
        m.addCourtyardOak(23.5f, -20.5f, 1.54f, 59)

        return m.build()
    }
}
