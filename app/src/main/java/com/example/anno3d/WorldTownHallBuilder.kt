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
 * Ultra-Precision Anno 1800 Old World Town Hall ("아노 시청")
 * Sited immediately outside the locked central village's north border at
 * (TOWN_HALL_X = 38, TOWN_HALL_Z = -82), facing south toward the village across
 * the North Avenue from the Imperial Palace (strictly outside ±72 x ±62).
 *
 * Crafted 1:1 with the locked Anno 1800 village architectural language:
 * - Dressed ashlar stone plinth with deep terrain-conforming skirt (ZERO stairs, ZERO floating)
 * - Ground-floor weathered Anno red-brick arcaded facade + upper cream-plaster council hall
 *   with dark-oak timber stringcourses, recessed tall casement windows, mullions & stone lintels
 * - Steep dark charcoal-slate gabled roofs with stone parapet verges, 6 gabled roof dormers,
 *   and twin stepped red-brick chimneys
 * - Projecting central civic entrance pediment with double oak doors, stone pilasters, balcony
 *   & wrought-iron railing
 * - Iconic four-faced civic Clock Tower rising from the ridge with open arcaded bell lantern,
 *   hung bronze civic bell, and steep octagonal verdigris green-copper baroque spire
 * - Terrain-conforming beveled cobblestone civic plaza with floral planter beds, heraldic civic
 *   monument, crimson-and-gold town flagpoles, wrought-iron street lamps, oak benches & shade oaks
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

        /** Classic Anno 1800 framed mullioned civic window with stone sill & lintel cap. */
        fun addCivicWindow(
            cx: Float, yBot: Float, cz: Float,
            w: Float, h: Float,
            facingAxis: Int // 0 = +Z (south), 1 = -Z (north), 2 = +X (east), 3 = -X (west)
        ) {
            val darkR = 0.22f; val darkG = 0.27f; val darkB = 0.34f
            when (facingAxis) {
                0, 1 -> {
                    val s = if (facingAxis == 0) 1f else -1f
                    // Stone sill & lintel
                    addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, cx, yBot - 0.08f, cz + s * 0.06f, w + 0.24f, 0.12f, 0.20f)
                    addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, cx, yBot + h + 0.02f, cz + s * 0.07f, w + 0.28f, 0.14f, 0.22f)
                    // Recessed dark glass pane + timber frame/mullions
                    addBox(MatId.ROOF_SLATE, CustomWorldMat.NONE, cx, yBot + 0.04f, cz + s * 0.02f, w, h, 0.08f, darkR, darkG, darkB)
                    addBox(MatId.WALL_CREAM, CustomWorldMat.NONE, cx, yBot + 0.04f, cz + s * 0.05f, 0.07f, h, 0.06f, 0.96f, 0.94f, 0.88f)
                    addBox(MatId.WALL_CREAM, CustomWorldMat.NONE, cx, yBot + h * 0.56f, cz + s * 0.05f, w, 0.07f, 0.06f, 0.96f, 0.94f, 0.88f)
                }
                else -> {
                    val s = if (facingAxis == 2) 1f else -1f
                    addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, cx + s * 0.06f, yBot - 0.08f, cz, 0.20f, 0.12f, w + 0.24f)
                    addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, cx + s * 0.07f, yBot + h + 0.02f, cz, 0.22f, 0.14f, w + 0.28f)
                    addBox(MatId.ROOF_SLATE, CustomWorldMat.NONE, cx + s * 0.02f, yBot + 0.04f, cz, 0.08f, h, w, darkR, darkG, darkB)
                    addBox(MatId.WALL_CREAM, CustomWorldMat.NONE, cx + s * 0.05f, yBot + 0.04f, cz, 0.06f, h, 0.07f, 0.96f, 0.94f, 0.88f)
                    addBox(MatId.WALL_CREAM, CustomWorldMat.NONE, cx + s * 0.05f, yBot + h * 0.56f, cz, 0.06f, 0.07f, w, 0.96f, 0.94f, 0.88f)
                }
            }
        }

        /** Terrain-conforming beveled cobblestone civic plaza (zero floating flaps, zero Z-fighting!). */
        fun addCobblePlaza(x0: Float, x1: Float, z0: Float, z1: Float, hallCenterZ: Float) {
            resetOrigin()
            val bk = bucket(MatId.STONE_LIGHT, CustomWorldMat.NONE, 400)
            val subX = 16
            val subZ = 14
            val w = x1 - x0
            val d = z1 - z0
            val uRepeat = 7.5f
            val vRepeat = 6.2f

            fun liftAt(lx: Float, lz: Float): Float {
                val ex = min(lx - x0, x1 - lx)
                val ez = min(lz - z0, z1 - lz)
                val de = min(ex, ez)
                return if (de <= 0.01f) -0.14f
                else if (de < 1.10f) -0.14f + 0.24f * (de / 1.10f)
                else 0.10f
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

                    // Subtle Anno cobblestone warmth + decorative geometric paving border & building AO
                    val ex = min(lx - x0, x1 - lx)
                    val ez = min(lz - z0, z1 - lz)
                    val de = min(ex, ez)
                    val isBorder = de in 0.8f..1.85f
                    val dMonument = hypot(lx, lz - 5.2f)
                    val isWalkway = abs(lx) < 2.2f && lz > hallCenterZ + 3.0f
                    val shade = if (isBorder) 0.82f else if (isWalkway) 0.96f else 0.89f
                    val monAo = 0.82f + 0.18f * ((dMonument - 1.3f) / 1.4f).coerceIn(0f, 1f)
                    val wave = sin(lx * 0.42f + lz * 0.36f) * 0.03f
                    val r = lin(((shade + wave) * 0.98f * monAo).coerceIn(0.50f, 1.05f))
                    val g = lin(((shade + wave) * 0.94f * monAo).coerceIn(0.48f, 1.02f))
                    val b = lin(((shade + wave) * 0.85f * monAo).coerceIn(0.44f, 0.95f))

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

        /** Classic wrought-iron Anno 1800 plaza gas lamp post. */
        fun addStreetLamp(lx: Float, lz: Float) {
            resetOrigin()
            val gy = terrainY(lx, lz) + 0.08f
            addCylinder(MatId.TIMBER_DARK, CustomWorldMat.NONE, lx, gy - 0.25f, lz, 0.16f, 0.11f, 0.55f, 8, r = 0.34f, g = 0.36f, b = 0.38f)
            addCylinder(MatId.TIMBER_DARK, CustomWorldMat.NONE, lx, gy + 0.28f, lz, 0.06f, 0.045f, 2.25f, 6, r = 0.30f, g = 0.32f, b = 0.35f)
            // Warm glowing brass-framed lantern head + copper cap
            addBox(MatId.WALL_CREAM, CustomWorldMat.NONE, lx, gy + 2.50f, lz, 0.28f, 0.36f, 0.28f, 1.05f, 0.96f, 0.72f)
            addCylinder(MatId.ROOF_COPPER, CustomWorldMat.NONE, lx, gy + 2.86f, lz, 0.24f, 0.03f, 0.24f, 6)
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
    // MASTER ANNO 1800 TOWN HALL BUILDER ("아노 시청")
    // =========================================================================
    fun buildTownHall(): WorldTownHallData {
        val m = TownHallMeshBuilder(WorldGeography.TOWN_HALL_X, WorldGeography.TOWN_HALL_Z)
        val hallZ = -3.2f

        // ---------------------------------------------------------------------
        // 1. TERRAIN-CONFORMING BEVELED COBBLESTONE CIVIC SQUARE (ZERO STAIRS!)
        // ---------------------------------------------------------------------
        m.addCobblePlaza(-12.2f, 12.2f, -9.8f, 9.6f, hallZ)

        // Low dressed-stone plaza curb bollards along south & side plaza borders (open central entrance!)
        m.resetOrigin()
        for (bx in floatArrayOf(-11.0f, -7.8f, -4.6f, 4.6f, 7.8f, 11.0f)) {
            val by = m.terrainY(bx, 8.6f) + 0.08f
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, bx, by - 0.35f, 8.6f, 0.42f, 0.92f, 0.42f, 0.92f, 0.90f, 0.85f)
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, bx, by + 0.56f, 8.6f, 0.52f, 0.12f, 0.52f, 0.96f, 0.94f, 0.90f)
        }

        // ---------------------------------------------------------------------
        // 2. MAIN ANNO 1800 TOWN HALL BODY (Red-Brick Ground + Cream-Plaster
        //    Council Floor + Flanking Bay Wings + Steep Dark Slate Roofs!)
        // ---------------------------------------------------------------------
        val mainW = 11.8f; val mainD = 5.6f
        val wingW = 3.2f; val wingD = 6.9f; val wingX = 5.5f
        val porticoW = 4.2f; val porticoD = 7.4f

        // Measure terrain range across entire Town Hall footprint so foundation skirt never gaps or clips!
        val (hLo, hHi) = m.terrainRange(0f, hallZ, 7.5f, 4.4f)
        val baseY = hHi + 0.08f
        val skirt = (baseY - hLo) + 1.15f
        val plinthTop = 0.52f
        val groundH = 2.05f
        val upperH = 2.28f
        val eaveY = plinthTop + groundH + upperH // 4.85f (matches locked village Market Hall & Warehouse!)

        m.setOrigin(0f, baseY, hallZ)

        // A. Deep dressed-ashlar stone foundation plinth under main hall, twin wings & central entrance portico
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, -skirt, 0f, mainW + 0.52f, skirt + plinthTop, mainD + 0.52f, 0.94f, 0.92f, 0.87f, uScale = 4.2f, vScale = 0.85f)
        for (sx in floatArrayOf(-1f, 1f)) {
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, sx * wingX, -skirt, 0.25f, wingW + 0.44f, skirt + plinthTop, wingD + 0.44f, 0.94f, 0.92f, 0.87f, uScale = 2.2f, vScale = 0.85f)
        }
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, -skirt, 0.55f, porticoW + 0.46f, skirt + plinthTop + 0.04f, porticoD + 0.46f, 0.96f, 0.94f, 0.89f, uScale = 2.4f, vScale = 0.85f)

        // B. Ground Floor: Authentic Anno 1800 Red Brick Civic Masonry (Main Hall + Twin Side Pavilions + Portico)
        m.addBox(MatId.WALL_BRICK, CustomWorldMat.NONE, 0f, plinthTop, 0f, mainW, groundH, mainD, uScale = 3.8f, vScale = 0.95f)
        for (sx in floatArrayOf(-1f, 1f)) {
            m.addBox(MatId.WALL_BRICK, CustomWorldMat.NONE, sx * wingX, plinthTop, 0.25f, wingW, groundH, wingD, uScale = 1.8f, vScale = 0.95f)
        }
        m.addBox(MatId.WALL_BRICK, CustomWorldMat.NONE, 0f, plinthTop, 0.55f, porticoW, groundH, porticoD, uScale = 1.8f, vScale = 0.95f)

        // Crisp Dressed-Stone & Dark-Oak Civic Belt Course dividing ground floor & council hall
        val beltY = plinthTop + groundH
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, beltY - 0.08f, 0f, mainW + 0.34f, 0.20f, mainD + 0.34f)
        for (sx in floatArrayOf(-1f, 1f)) {
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, sx * wingX, beltY - 0.08f, 0.25f, wingW + 0.30f, 0.20f, wingD + 0.30f)
        }
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, beltY - 0.08f, 0.55f, porticoW + 0.32f, 0.22f, porticoD + 0.32f)

        // C. Second Story Council Hall: Warm Weathered Anno Cream Plaster with Stone Corner Quoins!
        m.addBox(MatId.WALL_CREAM, CustomWorldMat.NONE, 0f, beltY + 0.08f, 0f, mainW, upperH, mainD, uScale = 3.6f, vScale = 1.0f)
        for (sx in floatArrayOf(-1f, 1f)) {
            m.addBox(MatId.WALL_CREAM, CustomWorldMat.NONE, sx * wingX, beltY + 0.08f, 0.25f, wingW, upperH + 0.14f, wingD, uScale = 1.6f, vScale = 1.0f)
            // Dressed stone corner pilasters framing each wing
            for (cx in floatArrayOf(-wingW * 0.48f, wingW * 0.48f)) {
                for (cz in floatArrayOf(-wingD * 0.48f, wingD * 0.48f)) {
                    m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, sx * wingX + cx, plinthTop, 0.25f + cz, 0.28f, groundH + upperH + 0.16f, 0.28f)
                }
            }
        }
        // Central projecting Entrance Pavilion rising slightly taller for a crisp civic pediment!
        m.addBox(MatId.WALL_CREAM, CustomWorldMat.NONE, 0f, beltY + 0.08f, 0.55f, porticoW, upperH + 0.32f, porticoD, uScale = 1.8f, vScale = 1.05f)
        // Dark-oak cornice eaves band
        m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0f, eaveY - 0.04f, 0f, mainW + 0.26f, 0.16f, mainD + 0.26f)

        // D. Grand South Civic Entrance Portal, Paired Stone Columns & Wrought-Iron Proclamation Balcony!
        val portFrontZ = 0.55f + porticoD * 0.5f // 4.25f
        // Deep recessed double carved oak civic doors + arched stone surround
        m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0f, plinthTop, portFrontZ + 0.04f, 1.86f, 1.88f, 0.18f, 0.72f, 0.64f, 0.56f)
        m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0f, plinthTop, portFrontZ + 0.12f, 0.12f, 1.88f, 0.08f)
        // Flanking dressed-stone entrance pilasters & entablature supporting the civic balcony
        for (px in floatArrayOf(-1.42f, -1.04f, 1.04f, 1.42f)) {
            m.addCylinder(MatId.STONE_LIGHT, CustomWorldMat.NONE, px, plinthTop, portFrontZ + 0.48f, 0.16f, 0.14f, groundH - 0.04f, 10)
        }
        // Projecting stone civic balcony slab over the front entry
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, beltY - 0.06f, portFrontZ + 0.42f, 3.45f, 0.22f, 1.05f, 0.96f, 0.94f, 0.90f)
        // Wrought-iron balcony railing & corner stone balusters
        for (bx in floatArrayOf(-1.58f, -0.52f, 0.52f, 1.58f)) {
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, bx, beltY + 0.14f, portFrontZ + 0.84f, 0.18f, 0.68f, 0.18f)
        }
        m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0f, beltY + 0.76f, portFrontZ + 0.84f, 3.28f, 0.08f, 0.08f)
        m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, -1.58f, beltY + 0.76f, portFrontZ + 0.44f, 0.08f, 0.08f, 0.82f)
        m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, 1.58f, beltY + 0.76f, portFrontZ + 0.44f, 0.08f, 0.08f, 0.82f)
        for (ri in -6..6) {
            m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, ri * 0.24f, beltY + 0.16f, portFrontZ + 0.84f, 0.045f, 0.60f, 0.045f)
        }
        // Tall arched Council Balcony French Doors behind the railing + gilded civic emblem above!
        m.addCivicWindow(0f, beltY + 0.26f, portFrontZ + 0.02f, 1.38f, 1.65f, facingAxis = 0)
        m.addCylinder(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, 0f, eaveY + 1.15f, portFrontZ + 0.12f, 0.36f, 0.36f, 0.10f, 12)

        // E. Rhythmic Anno 1800 Mullioned Civic Windows across South, North, East & West Facades
        // Main hall facade bays between portico and side wings
        for (wx in floatArrayOf(-3.05f, 3.05f)) {
            m.addCivicWindow(wx, plinthTop + 0.48f, mainD * 0.5f, 0.92f, 1.12f, 0)
            m.addCivicWindow(wx, beltY + 0.46f, mainD * 0.5f, 0.96f, 1.34f, 0)
            m.addCivicWindow(wx, plinthTop + 0.48f, -mainD * 0.5f, 0.92f, 1.12f, 1)
            m.addCivicWindow(wx, beltY + 0.46f, -mainD * 0.5f, 0.96f, 1.34f, 1)
        }
        // Twin flanking pavilion wings (south front, north rear, and outer east/west facades)
        for (sx in floatArrayOf(-1f, 1f)) {
            val wcx = sx * wingX
            m.addCivicWindow(wcx, plinthTop + 0.48f, 0.25f + wingD * 0.5f, 1.18f, 1.14f, 0)
            m.addCivicWindow(wcx, beltY + 0.46f, 0.25f + wingD * 0.5f, 1.24f, 1.38f, 0)
            m.addCivicWindow(wcx, plinthTop + 0.48f, 0.25f - wingD * 0.5f, 1.12f, 1.12f, 1)
            m.addCivicWindow(wcx, beltY + 0.46f, 0.25f - wingD * 0.5f, 1.18f, 1.34f, 1)
            val sideFace = if (sx > 0f) 2 else 3
            val sideX = wcx + sx * wingW * 0.5f
            for (wz in floatArrayOf(-1.65f, 0.25f, 2.15f)) {
                m.addCivicWindow(sideX, plinthTop + 0.48f, wz, 0.92f, 1.10f, sideFace)
                m.addCivicWindow(sideX, beltY + 0.46f, wz, 0.96f, 1.30f, sideFace)
            }
        }
        // Rear north entrance archway
        m.addCivicWindow(0f, beltY + 0.46f, 0.55f - porticoD * 0.5f, 1.25f, 1.38f, 1)
        m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0f, plinthTop, 0.55f - porticoD * 0.5f - 0.04f, 1.48f, 1.72f, 0.16f)

        // F. Steep Charcoal-Slate Anno 1800 Gable Roofs with Dressed-Stone Parapet Verges!
        val mainRidgeH = 2.65f
        m.addGableRoof(MatId.WALL_CREAM, MatId.ROOF_SLATE, 0f, eaveY, 0f, mainW, mainD, mainRidgeH, overhang = 0.44f, alongZ = false, stoneParapet = true)
        for (sx in floatArrayOf(-1f, 1f)) {
            m.addGableRoof(MatId.WALL_CREAM, MatId.ROOF_SLATE, sx * wingX, eaveY + 0.14f, 0.25f, wingW, wingD, 2.25f, overhang = 0.36f, alongZ = true, stoneParapet = true)
        }
        // Central Civic Pediment Cross-Gable Roof (T-intersection echoing the Market Hall!)
        m.addGableRoof(MatId.WALL_CREAM, MatId.ROOF_SLATE, 0f, eaveY + 0.32f, 0.55f, porticoW, porticoD, 2.48f, overhang = 0.38f, alongZ = true, stoneParapet = true)

        // 4 Classic Gabled Attic Dormer Windows along main slate roof slopes (south & north)
        for (dx in floatArrayOf(-3.05f, 3.05f)) {
            for (sz in floatArrayOf(-1f, 1f)) {
                val dz = sz * 1.85f
                m.addBox(MatId.WALL_CREAM, CustomWorldMat.NONE, dx, eaveY + 0.58f, dz, 0.92f, 0.92f, 1.15f)
                m.addGableRoof(MatId.WALL_CREAM, MatId.ROOF_SLATE, dx, eaveY + 1.48f, dz, 0.92f, 1.15f, 0.62f, overhang = 0.16f, alongZ = true, stoneParapet = false)
                m.addBox(MatId.ROOF_SLATE, CustomWorldMat.NONE, dx, eaveY + 0.72f, dz + sz * 0.59f, 0.48f, 0.62f, 0.06f, 0.22f, 0.27f, 0.34f)
            }
        }

        // Twin Stepped Red-Brick Civic Chimneys with Stone Caps (matching village townhouses!)
        for (sx in floatArrayOf(-1f, 1f)) {
            val chX = sx * 3.85f
            val chZ = -1.65f
            m.addBox(MatId.WALL_BRICK, CustomWorldMat.NONE, chX, eaveY + 0.4f, chZ, 0.72f, 3.15f, 0.72f)
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, chX, eaveY + 3.50f, chZ, 0.92f, 0.18f, 0.92f)
            m.addCylinder(MatId.ROOF_TERRACOTTA, CustomWorldMat.NONE, chX - 0.16f, eaveY + 3.66f, chZ, 0.11f, 0.09f, 0.34f, 7)
            m.addCylinder(MatId.ROOF_TERRACOTTA, CustomWorldMat.NONE, chX + 0.16f, eaveY + 3.66f, chZ, 0.11f, 0.09f, 0.34f, 7)
        }

        // ---------------------------------------------------------------------
        // 3. ICONIC ANNO 1800 CIVIC CLOCK TOWER & VERDIGRIS COPPER BELFRY SPIRE!
        //    Rises cleanly from the central roof intersection (y = 6.2 -> 13.8)
        // ---------------------------------------------------------------------
        val towerZ = 0.15f
        val towerBaseY = eaveY + 1.35f // 6.20f (embedded solidly into the roof intersection)
        val shaftW = 2.38f
        val shaftH = 3.25f
        val clockTopY = towerBaseY + shaftH // 9.45f

        // Lower stone-skirted red-brick & cream clock-tower shaft with corner stone quoins
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, towerBaseY, towerZ, shaftW + 0.26f, 0.75f, shaftW + 0.26f)
        m.addBox(MatId.WALL_BRICK, CustomWorldMat.NONE, 0f, towerBaseY + 0.72f, towerZ, shaftW, shaftH * 0.45f, shaftW, uScale = 1.4f, vScale = 0.9f)
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, towerBaseY + 0.72f + shaftH * 0.43f, towerZ, shaftW + 0.22f, 0.16f, shaftW + 0.22f)
        m.addBox(MatId.WALL_CREAM, CustomWorldMat.NONE, 0f, towerBaseY + 0.72f + shaftH * 0.45f, towerZ, shaftW, shaftH * 0.55f, shaftW, uScale = 1.4f, vScale = 0.9f)
        for (qx in floatArrayOf(-1f, 1f)) {
            for (qz in floatArrayOf(-1f, 1f)) {
                m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, qx * (shaftW * 0.48f), towerBaseY + 0.70f, towerZ + qz * (shaftW * 0.48f), 0.24f, shaftH, 0.24f)
            }
        }
        // Clock tower upper stone cornice balcony
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, clockTopY - 0.06f, towerZ, shaftW + 0.42f, 0.24f, shaftW + 0.42f)

        // Four-Sided Gilded Civic Clock Faces (South, North, East, West!)
        val clockCenterY = clockTopY - 0.88f
        val clockHalf = shaftW * 0.5f + 0.05f
        // South (+Z) & North (-Z) clock dials
        for (sz in floatArrayOf(-1f, 1f)) {
            val fz = towerZ + sz * clockHalf
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, 0f, clockCenterY - 0.52f, fz, 1.06f, 1.06f, 0.08f)
            m.addBox(MatId.WALL_CREAM, CustomWorldMat.NONE, 0f, clockCenterY - 0.44f, fz + sz * 0.03f, 0.88f, 0.88f, 0.06f, 0.98f, 0.97f, 0.93f)
            // Minute & hour hands (10:10 civic display)
            m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0.02f, clockCenterY - 0.03f, fz + sz * 0.07f, 0.06f, 0.34f, 0.04f)
            m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0.14f, clockCenterY - 0.03f, fz + sz * 0.07f, 0.28f, 0.06f, 0.04f)
        }
        // East (+X) & West (-X) clock dials
        for (sx in floatArrayOf(-1f, 1f)) {
            val fx = sx * clockHalf
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, fx, clockCenterY - 0.52f, towerZ, 0.08f, 1.06f, 1.06f)
            m.addBox(MatId.WALL_CREAM, CustomWorldMat.NONE, fx + sx * 0.03f, clockCenterY - 0.44f, towerZ, 0.06f, 0.88f, 0.88f, 0.98f, 0.97f, 0.93f)
            m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, fx + sx * 0.07f, clockCenterY - 0.03f, towerZ + 0.02f, 0.04f, 0.34f, 0.06f)
            m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, fx + sx * 0.07f, clockCenterY - 0.03f, towerZ + 0.14f, 0.04f, 0.06f, 0.28f)
        }

        // Open Octagonal Arcaded Belfry Lantern + Hung Gilded Bronze Civic Bell!
        val belfryY = clockTopY + 0.16f
        val belfryH = 1.38f
        m.addCylinder(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, belfryY - 0.02f, towerZ, 1.08f, 1.04f, 0.20f, 8)
        for (i in 0 until 8) {
            val a = (i.toFloat() / 8f) * TWO_PI + (PI.toFloat() / 8f)
            m.addCylinder(MatId.STONE_LIGHT, CustomWorldMat.NONE, cos(a) * 0.86f, belfryY + 0.14f, towerZ + sin(a) * 0.86f, 0.11f, 0.09f, belfryH, 6)
        }
        // Hung golden bronze civic bell right inside the open lantern!
        m.addCylinder(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, 0f, belfryY + 0.48f, towerZ, 0.34f, 0.18f, 0.52f, 10)
        m.addCylinder(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0f, belfryY + 0.98f, towerZ, 0.06f, 0.06f, 0.48f, 6)

        // Iconic Verdigris Green-Copper Baroque Onion Dome + Lantern Spire + Gilded Finial!
        val domeY = belfryY + belfryH + 0.10f // 11.09f
        m.addCylinder(MatId.ROOF_COPPER, CustomWorldMat.NONE, 0f, domeY - 0.04f, towerZ, 1.24f, 1.18f, 0.22f, 8)
        // Lower flared baroque copper dome bell
        m.addCylinder(MatId.ROOF_COPPER, CustomWorldMat.NONE, 0f, domeY + 0.16f, towerZ, 1.22f, 0.72f, 0.86f, 8)
        m.addEllipsoid(MatId.ROOF_COPPER, CustomWorldMat.NONE, 0f, domeY + 0.48f, towerZ, 1.12f, 0.52f, 1.12f, 5, 8)
        // Upper slender verdigris copper needle spire + gilded orb & civic finial
        m.addCylinder(MatId.ROOF_COPPER, CustomWorldMat.NONE, 0f, domeY + 0.96f, towerZ, 0.54f, 0.04f, 1.85f, 8)
        m.addEllipsoid(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, 0f, domeY + 2.84f, towerZ, 0.16f, 0.16f, 0.16f, 4, 7)
        m.addCylinder(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, 0f, domeY + 2.96f, towerZ, 0.045f, 0.015f, 0.68f, 6)

        m.resetOrigin()

        // ---------------------------------------------------------------------
        // 4. CIVIC FORECOURT MONUMENT, TOWN FLAGPOLES, HEDGES, BENCHES & OAKS
        // ---------------------------------------------------------------------
        // Central Civic Heraldic Monument & Floral Planter in the South Square (z = +5.0)
        val monZ = 5.0f
        val monY = m.terrainY(0f, monZ) + 0.08f
        m.setOrigin(0f, monY, monZ)
        // Octagonal dressed-stone floral planter rim + lush clipped foliage & crimson/gold blossoms
        m.addCylinder(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, -0.45f, 0f, 1.82f, 1.76f, 0.85f, 8, r = 0.95f, g = 0.93f, b = 0.88f)
        m.addCylinder(MatId.FOLIAGE, CustomWorldMat.NONE, 0f, 0.34f, 0f, 1.48f, 1.42f, 0.24f, 8, r = 0.88f, g = 0.96f, b = 0.80f)
        for (i in 0 until 8) {
            val a = (i.toFloat() / 8f) * TWO_PI
            val isGold = (i % 2 == 0)
            m.addEllipsoid(
                MatId.CANVAS_COLOR, CustomWorldMat.NONE,
                cos(a) * 1.15f, 0.58f, sin(a) * 1.15f,
                0.24f, 0.18f, 0.24f, 3, 6,
                if (isGold) 0.94f else 0.78f,
                if (isGold) 0.78f else 0.24f,
                if (isGold) 0.22f else 0.22f
            )
        }
        // Sculpted dressed-stone civic obelisk plinth + verdigris copper heraldic globe crest
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, 0.36f, 0f, 1.12f, 0.92f, 1.12f, 0.96f, 0.94f, 0.90f)
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, 1.26f, 0f, 0.78f, 1.42f, 0.78f, 0.98f, 0.96f, 0.92f)
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, 2.66f, 0f, 0.96f, 0.18f, 0.96f)
        m.addEllipsoid(MatId.ROOF_COPPER, CustomWorldMat.NONE, 0f, 3.20f, 0f, 0.36f, 0.36f, 0.36f, 5, 8)
        m.addCylinder(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, 0f, 3.54f, 0f, 0.05f, 0.02f, 0.42f, 6)
        m.resetOrigin()
        m.addShadowBlob(0f, monZ, 2.15f)

        // Paired Ceremonial Town Flagpoles flanking the Town Hall Entrance (Crimson & Gold Civic Banners!)
        for (sx in floatArrayOf(-1f, 1f)) {
            val fx = sx * 3.25f
            val fz = 2.65f
            val fy = m.terrainY(fx, fz) + 0.08f
            m.setOrigin(fx, fy, fz)
            m.addCylinder(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, -0.35f, 0f, 0.36f, 0.28f, 0.72f, 8)
            m.addCylinder(MatId.TIMBER_BARN, CustomWorldMat.NONE, 0f, 0.32f, 0f, 0.07f, 0.045f, 4.95f, 6, r = 0.92f, g = 0.88f, b = 0.80f)
            m.addEllipsoid(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, 0f, 5.30f, 0f, 0.11f, 0.11f, 0.11f, 3, 6)
            // Fluttering crimson & gold town council banner hanging cleanly from crossbar
            m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0.55f, 4.95f, 0f, 1.12f, 0.06f, 0.06f)
            m.addBox(MatId.CANVAS_COLOR, CustomWorldMat.NONE, 0.58f, 3.72f, 0f, 0.96f, 1.22f, 0.05f, 0.76f, 0.20f, 0.18f)
            m.addBox(MatId.CANVAS_COLOR, CustomWorldMat.NONE, 0.58f, 4.22f, 0.03f, 0.42f, 0.28f, 0.03f, 0.94f, 0.78f, 0.26f)
            m.resetOrigin()
        }

        // Clipped Emerald Boxwood Hedges & Floral Beds framing the flanking Town Hall wings
        for (sx in floatArrayOf(-1f, 1f)) {
            val hx = sx * 5.65f
            val hz = 2.65f
            val hy = m.terrainY(hx, hz) + 0.08f
            m.setOrigin(hx, hy, hz)
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, -0.30f, 0f, 3.15f, 0.56f, 1.18f, 0.94f, 0.92f, 0.87f)
            m.addBox(MatId.FOLIAGE, CustomWorldMat.NONE, 0f, 0.24f, 0f, 2.86f, 0.54f, 0.88f, 0.86f, 0.96f, 0.78f)
            for (bi in -1..1) {
                m.addEllipsoid(MatId.CANVAS_COLOR, CustomWorldMat.NONE, bi * 0.85f, 0.80f, 0f, 0.24f, 0.16f, 0.22f, 3, 6, 0.94f, 0.74f, 0.22f)
            }
            m.resetOrigin()
        }

        // 4 Carved Oak Civic Benches facing the central plaza monument
        for (sx in floatArrayOf(-1f, 1f)) {
            for (bz in floatArrayOf(4.2f, 6.4f)) {
                val bx = sx * 4.45f
                val by = m.terrainY(bx, bz) + 0.08f
                m.setOrigin(bx, by, bz)
                m.addBox(MatId.TIMBER_BARN, CustomWorldMat.NONE, 0f, 0.34f, 0f, 0.52f, 0.09f, 1.56f, 0.86f, 0.78f, 0.68f)
                m.addBox(MatId.TIMBER_BARN, CustomWorldMat.NONE, sx * 0.22f, 0.44f, 0f, 0.08f, 0.42f, 1.56f, 0.84f, 0.76f, 0.66f)
                for (lz in floatArrayOf(-0.58f, 0.58f)) {
                    m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0f, -0.10f, lz, 0.46f, 0.46f, 0.10f)
                }
                m.resetOrigin()
            }
        }

        // 6 Wrought-Iron Anno Gas Lamp Posts illuminating the civic plaza
        val lamps = arrayOf(
            floatArrayOf(-2.65f, 8.2f), floatArrayOf(2.65f, 8.2f),
            floatArrayOf(-7.6f, 4.8f), floatArrayOf(7.6f, 4.8f),
            floatArrayOf(-8.6f, -1.6f), floatArrayOf(8.6f, -1.6f)
        )
        for (lp in lamps) m.addStreetLamp(lp[0], lp[1])

        // 4 Lush European Courtyard Oak Trees framing the four corners of the civic square!
        m.addCourtyardOak(-9.6f, 7.0f, 1.18f, 13)
        m.addCourtyardOak(9.6f, 7.0f, 1.22f, 29)
        m.addCourtyardOak(-10.2f, -7.2f, 1.14f, 41)
        m.addCourtyardOak(10.2f, -7.2f, 1.16f, 59)

        return m.build()
    }
}
