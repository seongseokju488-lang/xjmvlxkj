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

data class WorldPoultryFarmData(
    val matChunks: List<WorldMatChunk>,
    val shadowVerts: FloatArray,
    val waterVerts: FloatArray
)

/**
 * Ultra-Precision Anno 1800 Old World Poultry Farm ("아노 양계장")
 * Sited immediately outside the locked village's north-west meadow edge
 * at (POULTRY_FARM_X = -38, POULTRY_FARM_Z = -84), strictly outside ±72 x ±62.
 *
 * Architectural & Agricultural Craft:
 * - Terrain-conforming clover-meadow & scratched-loam poultry yard bed with scattered golden grain
 *   and swaying 3D alpha-cutout meadow clover/daisy tufts around perimeter corners
 * - Authentic half-timbered Poultry Keeper's Cottage & Egg-Packing Barn with dressed ashlar stone
 *   plinth, red-brick wainscot, terracotta gable roof, dormer window, brick chimney, and front
 *   sorting porch holding wicker baskets brimming with fresh white & brown eggs + wooden egg crates
 * - Three elevated timber Chicken Coops on stilts (Grand Ridge-Cupola Coop A, Shed-Roof Run Coop B,
 *   and Chick Brooder Coop C) with cleated chicken ramps, pop-hole doors, protruding side egg-laying
 *   nesting boxes with hinged lids & golden straw bedding
 * - Oak-and-wire poultry run perimeter fences, south archway entrance gate with pitched terracotta
 *   awning & hanging farm sign, covered grain feed shed, 2 wooden V-trough grain feeders brimming
 *   with corn, 2 round stone-and-copper poultry water founts with live animated water, stacked
 *   golden straw bales, farm wheelbarrow, and ultra-precision WorldForestBuilder shade oaks!
 * - All 28 living chickens (Roosters, White/Red/Speckled Hens & Golden Chicks) are simulated &
 *   GPU-animated in real time by LivingChickenSim + LivingChickenMeshBuilder!
 */
object WorldPoultryFarmBuilder {

    private const val VERTEX_FLOATS = 11
    private const val TWO_PI = (PI * 2.0).toFloat()
    private const val MAX_VERTS_PER_CHUNK = 24000

    private fun lin(c: Float): Float = c.coerceIn(0f, 1f).pow(2.2f)

    /** Exact GPU Tier-0 terrain height matching WorldExpansionRenderer (fast-cached in WorldGeography). */
    private fun renderedTerrainY(px: Float, pz: Float): Float = WorldGeography.renderedTerrainY(px, pz)

    enum class ChickenBreed { ROOSTER, WHITE_HEN, RED_HEN, SPECKLED_HEN, CHICK }

    /** Exact poultry yard elevation matching addPoultryTurfBed() so living chickens' feet stay planted! */
    fun chickenGroundY(worldX: Float, worldZ: Float): Float {
        val lx = worldX - WorldGeography.POULTRY_FARM_X
        val lz = worldZ - WorldGeography.POULTRY_FARM_Z
        val x0 = -15.6f; val x1 = 15.6f; val z0 = -12.6f; val z1 = 12.6f
        val ex = min(lx - x0, x1 - lx)
        val ez = min(lz - z0, z1 - lz)
        val de = min(ex, ez)
        val lift = if (de <= 0.01f) -0.14f
        else if (de < 1.25f) -0.14f + 0.24f * (de / 1.25f)
        else 0.10f
        return renderedTerrainY(worldX, worldZ) + lift
    }

    private class PoultryMeshBuilder(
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

        private var gx = ox
        private var gy = 0f
        private var gz = oz
        private var gCos = 1f
        private var gSin = 0f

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
            uTile: Float = 0.5f, vTile: Float = 0.5f,
            botAo: Float = 0.80f, topAo: Float = 1.0f,
            topFace: Boolean = true, botFace: Boolean = false
        ) {
            val x0 = cx - w * 0.5f; val x1 = cx + w * 0.5f
            val y0 = yBot; val y1 = yBot + h
            val z0 = cz - d * 0.5f; val z1 = cz + d * 0.5f
            val uw = max(0.35f, w * uTile)
            val ud = max(0.35f, d * uTile)
            val vh = max(0.35f, h * vTile)
            // +Z Front
            addQuad(mat, custom, x0, y0, z1, 0f, vh, x1, y0, z1, uw, vh, x1, y1, z1, uw, 0f, x0, y1, z1, 0f, 0f, r, g, b, botAo, botAo, topAo, topAo)
            // -Z Back
            addQuad(mat, custom, x1, y0, z0, 0f, vh, x0, y0, z0, uw, vh, x0, y1, z0, uw, 0f, x1, y1, z0, 0f, 0f, r, g, b, botAo, botAo, topAo, topAo)
            // +X Right
            addQuad(mat, custom, x1, y0, z1, 0f, vh, x1, y0, z0, ud, vh, x1, y1, z0, ud, 0f, x1, y1, z1, 0f, 0f, r, g, b, botAo, botAo, topAo, topAo)
            // -X Left
            addQuad(mat, custom, x0, y0, z0, 0f, vh, x0, y0, z1, ud, vh, x0, y1, z1, ud, 0f, x0, y1, z0, 0f, 0f, r, g, b, botAo, botAo, topAo, topAo)
            if (topFace) {
                addQuad(mat, custom, x0, y1, z1, 0f, ud, x1, y1, z1, uw, ud, x1, y1, z0, uw, 0f, x0, y1, z0, 0f, 0f, r, g, b, topAo, topAo, topAo, topAo)
            }
            if (botFace) {
                addQuad(mat, custom, x0, y0, z0, 0f, ud, x1, y0, z0, uw, ud, x1, y0, z1, uw, 0f, x0, y0, z1, 0f, 0f, r * 0.72f, g * 0.72f, b * 0.72f)
            }
        }

        fun addCylinder(
            mat: MatId, custom: CustomWorldMat = CustomWorldMat.NONE,
            cx: Float, yBot: Float, cz: Float,
            rBot: Float, rTop: Float, h: Float,
            segs: Int = 12,
            r: Float = 1f, g: Float = 1f, b: Float = 1f,
            capTop: Boolean = true
        ) {
            val bk = bucket(mat, custom, (segs + 1) * 3)
            val lr = lin(r); val lg = lin(g); val lb = lin(b)
            val yTop = yBot + h
            val uScale = max(1f, (rBot + rTop) * 1.4f)
            val vScale = max(0.5f, h * 0.6f)
            val baseIdx = bk.vertCount
            for (i in 0..segs) {
                val frac = i.toFloat() / segs
                val a = frac * TWO_PI
                val ca = cos(a); val sa = sin(a)
                val wnx = ca * gCos + sa * gSin
                val wnz = -ca * gSin + sa * gCos
                val u = frac * uScale
                bk.pushVert(wx(cx + ca * rBot, cz + sa * rBot), wy(yBot), wz(cx + ca * rBot, cz + sa * rBot), wnx, 0.08f, wnz, u, vScale, lr * 0.80f, lg * 0.80f, lb * 0.80f)
                bk.pushVert(wx(cx + ca * rTop, cz + sa * rTop), wy(yTop), wz(cx + ca * rTop, cz + sa * rTop), wnx, 0.08f, wnz, u, 0f, lr, lg, lb)
            }
            for (i in 0 until segs) {
                val b0 = baseIdx + i * 2
                val t0 = b0 + 1
                val b1 = b0 + 2
                val t1 = b0 + 3
                bk.pushTriIdx(b0, b1, t1)
                bk.pushTriIdx(b0, t1, t0)
            }
            if (capTop && rTop > 0.005f) {
                val cIdx = bk.pushVert(wx(cx, cz), wy(yTop), wz(cx, cz), 0f, 1f, 0f, 0.5f, 0.5f, lr, lg, lb)
                val rimBase = bk.vertCount
                for (i in 0..segs) {
                    val a = (i.toFloat() / segs) * TWO_PI
                    val ca = cos(a); val sa = sin(a)
                    bk.pushVert(wx(cx + ca * rTop, cz + sa * rTop), wy(yTop), wz(cx + ca * rTop, cz + sa * rTop), 0f, 1f, 0f, 0.5f + ca * 0.45f, 0.5f + sa * 0.45f, lr * 0.94f, lg * 0.94f, lb * 0.94f)
                }
                for (i in 0 until segs) {
                    bk.pushTriIdx(cIdx, rimBase + i + 1, rimBase + i)
                }
            }
        }

        fun addCylinderAlongZ(
            mat: MatId, custom: CustomWorldMat = CustomWorldMat.NONE,
            cx: Float, cy: Float, z0: Float, z1: Float,
            rad0: Float, rad1: Float, segs: Int = 10,
            r: Float = 1f, g: Float = 1f, b: Float = 1f
        ) {
            val bk = bucket(mat, custom, (segs + 1) * 4)
            val lr = lin(r); val lg = lin(g); val lb = lin(b)
            val baseIdx = bk.vertCount
            for (i in 0..segs) {
                val frac = i.toFloat() / segs
                val a = frac * TWO_PI
                val ca = cos(a); val sa = sin(a)
                val wnx = ca * gCos
                val wnz = -ca * gSin
                val ao = 0.80f + (sa * 0.5f + 0.5f) * 0.22f
                bk.pushVert(wx(cx + ca * rad0, z0), wy(cy + sa * rad0), wz(cx + ca * rad0, z0), wnx, sa, wnz, frac * 2f, 0f, lr * ao, lg * ao, lb * ao)
                bk.pushVert(wx(cx + ca * rad1, z1), wy(cy + sa * rad1), wz(cx + ca * rad1, z1), wnx, sa, wnz, frac * 2f, 1.5f, lr * ao, lg * ao, lb * ao)
            }
            for (i in 0 until segs) {
                val p0 = baseIdx + i * 2
                val q0 = p0 + 1
                val p1 = p0 + 2
                val q1 = p0 + 3
                bk.pushTriIdx(p0, p1, q1)
                bk.pushTriIdx(p0, q1, q0)
            }
            val c0 = bk.pushVert(wx(cx, z0), wy(cy), wz(cx, z0), -gSin, 0f, -gCos, 0.5f, 0.5f, lr * 0.88f, lg * 0.88f, lb * 0.88f)
            val c1 = bk.pushVert(wx(cx, z1), wy(cy), wz(cx, z1), gSin, 0f, gCos, 0.5f, 0.5f, lr * 0.92f, lg * 0.92f, lb * 0.92f)
            for (i in 0 until segs) {
                bk.pushTriIdx(c0, baseIdx + i * 2 + 2, baseIdx + i * 2)
                bk.pushTriIdx(c1, baseIdx + i * 2 + 1, baseIdx + i * 2 + 3)
            }
        }

        fun addEllipsoid(
            mat: MatId, custom: CustomWorldMat = CustomWorldMat.NONE,
            cx: Float, cy: Float, cz: Float,
            rx: Float, ry: Float, rz: Float,
            rings: Int = 5, segs: Int = 8,
            r: Float = 1f, g: Float = 1f, b: Float = 1f,
            aoMin: Float = 0.72f
        ) {
            val bk = bucket(mat, custom, (rings + 1) * (segs + 1))
            val lr = lin(r); val lg = lin(g); val lb = lin(b)
            val baseIdx = bk.vertCount
            val stride = segs + 1
            for (ir in 0..rings) {
                val v = ir.toFloat() / rings
                val phi = (v - 0.5f) * PI.toFloat()
                val cp = cos(phi); val sp = sin(phi)
                val ao = aoMin + (sp * 0.5f + 0.5f) * (1.02f - aoMin)
                for (iseg in 0..segs) {
                    val u = iseg.toFloat() / segs
                    val theta = u * TWO_PI
                    val ct = cos(theta); val st = sin(theta)
                    val lnx = cp * ct; val lny = sp; val lnz = cp * st
                    val wnx = lnx * gCos + lnz * gSin
                    val wnz = -lnx * gSin + lnz * gCos
                    bk.pushVert(
                        wx(cx + lnx * rx, cz + lnz * rz),
                        wy(cy + lny * ry),
                        wz(cx + lnx * rx, cz + lnz * rz),
                        wnx, lny, wnz,
                        u * 1.4f, v * 1.4f,
                        lr * ao, lg * ao, lb * ao
                    )
                }
            }
            for (ir in 0 until rings) {
                for (iseg in 0 until segs) {
                    val i0 = baseIdx + ir * stride + iseg
                    val i1 = i0 + 1
                    val i2 = i0 + stride
                    val i3 = i2 + 1
                    bk.pushTriIdx(i0, i2, i1)
                    bk.pushTriIdx(i1, i2, i3)
                }
            }
        }

        fun addRod(
            mat: MatId, custom: CustomWorldMat = CustomWorldMat.NONE,
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            r0: Float, r1: Float, segs: Int = 6,
            r: Float = 1f, g: Float = 1f, b: Float = 1f
        ) {
            val dx = x1 - x0; val dy = y1 - y0; val dz = z1 - z0
            val len = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(1e-4f)
            val tx = dx / len; val ty = dy / len; val tz = dz / len
            val refX = if (abs(ty) < 0.9f) 0f else 1f
            val refY = if (abs(ty) < 0.9f) 1f else 0f
            var ux = -tz * refY
            var uy = tz * refX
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
                val nx = ux * ca + vx * sa
                val ny = uy * ca + vy * sa
                val nz = uz * ca + vz * sa
                val wnx = nx * gCos + nz * gSin
                val wnz = -nx * gSin + nz * gCos
                val ao = 0.80f + (ny * 0.5f + 0.5f) * 0.22f
                bk.pushVert(wx(x0 + nx * r0, z0 + nz * r0), wy(y0 + ny * r0), wz(x0 + nx * r0, z0 + nz * r0), wnx, ny, wnz, frac, 0f, lr * ao, lg * ao, lb * ao)
                bk.pushVert(wx(x1 + nx * r1, z1 + nz * r1), wy(y1 + ny * r1), wz(x1 + nx * r1, z1 + nz * r1), wnx, ny, wnz, frac, len * 0.8f, lr * ao, lg * ao, lb * ao)
            }
            for (i in 0 until segs) {
                val p0 = baseIdx + i * 2
                val q0 = p0 + 1
                val p1 = p0 + 2
                val q1 = p0 + 3
                bk.pushTriIdx(p0, p1, q1)
                bk.pushTriIdx(p0, q1, q0)
            }
        }

        /** Steep Anno 1800 gable roof (ridge runs along X axis, eaves along +/-Z) with gable infill & ridge beam. */
        fun addGableRoofX(
            roofMat: MatId, wallMat: MatId,
            cx: Float, yEave: Float, cz: Float,
            w: Float, d: Float, ridgeH: Float, overhang: Float = 0.34f,
            roofR: Float = 1f, roofG: Float = 1f, roofB: Float = 1f
        ) {
            val hx = w * 0.5f
            val hz = d * 0.5f
            val rx = hx + overhang
            val rz = hz + overhang
            val yTop = yEave + ridgeH
            val yDrop = yEave - overhang * (ridgeH / max(0.35f, hz))
            val uSpan = max(1.2f, rx * 0.95f)
            val vSpan = max(1.0f, hypot(rz, ridgeH) * 0.85f)

            // Front (+Z) & Back (-Z) roof slopes
            addQuad(
                roofMat, CustomWorldMat.NONE,
                cx - rx, yDrop, cz + rz, 0f, vSpan,
                cx + rx, yDrop, cz + rz, uSpan, vSpan,
                cx + rx, yTop, cz, uSpan, 0f,
                cx - rx, yTop, cz, 0f, 0f,
                roofR, roofG, roofB, 0.86f, 0.86f, 1.02f, 1.02f
            )
            addQuad(
                roofMat, CustomWorldMat.NONE,
                cx + rx, yDrop, cz - rz, 0f, vSpan,
                cx - rx, yDrop, cz - rz, uSpan, vSpan,
                cx - rx, yTop, cz, uSpan, 0f,
                cx + rx, yTop, cz, 0f, 0f,
                roofR, roofG, roofB, 0.86f, 0.86f, 1.02f, 1.02f
            )
            // Left (-X) & Right (+X) gable triangles
            addTri(wallMat, CustomWorldMat.NONE, cx - hx, yEave, cz - hz, 0f, 1f, cx - hx, yEave, cz + hz, 1.4f, 1f, cx - hx, yTop, cz, 0.7f, 0f, 0.94f, 0.92f, 0.88f, 0.88f, 0.88f, 1.0f)
            addTri(wallMat, CustomWorldMat.NONE, cx + hx, yEave, cz + hz, 0f, 1f, cx + hx, yEave, cz - hz, 1.4f, 1f, cx + hx, yTop, cz, 0.7f, 0f, 0.94f, 0.92f, 0.88f, 0.88f, 0.88f, 1.0f)
            // Dark oak ridge cap & gable bargeboards
            addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, cx, yTop - 0.06f, cz, rx * 2f + 0.10f, 0.14f, 0.18f)
            for (sx in floatArrayOf(-rx + 0.04f, rx - 0.04f)) {
                addRod(MatId.TIMBER_DARK, CustomWorldMat.NONE, cx + sx, yDrop, cz + rz, cx + sx, yTop, cz, 0.065f, 0.065f, 5)
                addRod(MatId.TIMBER_DARK, CustomWorldMat.NONE, cx + sx, yDrop, cz - rz, cx + sx, yTop, cz, 0.065f, 0.065f, 5)
            }
        }

        /**
         * Terrain-conforming lush clover-meadow & warm scratched-earth/scattered-grain poultry yard bed.
         */
        fun addPoultryTurfBed(
            cottageX: Float, cottageZ: Float,
            coopAX: Float, coopAZ: Float,
            coopBX: Float, coopBZ: Float,
            coopCX: Float, coopCZ: Float,
            feed1X: Float, feed1Z: Float,
            feed2X: Float, feed2Z: Float,
            water1X: Float, water1Z: Float,
            water2X: Float, water2Z: Float,
            gateX: Float, gateZ: Float
        ) {
            resetGroup()
            val bk = bucket(MatId.PASTURE_GROUND, CustomWorldMat.NONE, 640)
            val x0 = -15.6f; val x1 = 15.6f
            val z0 = -12.6f; val z1 = 12.6f
            val subX = 24
            val subZ = 20
            val w = x1 - x0
            val d = z1 - z0
            val uRepeat = 6.8f
            val vRepeat = 5.6f

            fun edgeLift(lx: Float, lz: Float): Float {
                val ex = min(lx - x0, x1 - lx)
                val ez = min(lz - z0, z1 - lz)
                val de = min(ex, ez)
                return if (de <= 0.01f) -0.14f
                else if (de < 1.25f) -0.14f + 0.24f * (de / 1.25f)
                else 0.10f
            }

            fun vertexTint(lx: Float, lz: Float): FloatArray {
                val wave = sin(lx * 0.30f + lz * 0.26f + 0.8f) * 0.5f + 0.5f
                val micro = cos(lx * 0.90f - lz * 0.78f) * 0.036f

                // Warm scratched-loam & scattered straw/corn patches around coops, feeders, waterers & cottage porch
                val dPorch = hypot((lx - cottageX) * 0.75f, (lz - (cottageZ + 3.4f)) * 0.95f)
                val dCoopA = hypot((lx - coopAX) * 0.72f, (lz - (coopAZ + 2.1f)) * 0.88f)
                val dCoopB = hypot((lx - (coopBX - 2.0f)) * 0.88f, (lz - coopBZ) * 0.78f)
                val dCoopC = hypot((lx - (coopCX + 1.8f)) * 0.88f, (lz - coopCZ) * 0.80f)
                val dFeed1 = hypot((lx - feed1X) * 0.82f, (lz - feed1Z) * 0.82f)
                val dFeed2 = hypot((lx - feed2X) * 0.82f, (lz - feed2Z) * 0.82f)
                val dWater1 = hypot(lx - water1X, lz - water1Z)
                val dWater2 = hypot(lx - water2X, lz - water2Z)
                val dGate = hypot((lx - gateX) * 0.85f, (lz - (gateZ - 1.4f)) * 0.78f)

                val porchWear = (1f - ((dPorch - 1.4f) / 3.6f).coerceIn(0f, 1f)) * 0.44f
                val coopWear = max(
                    (1f - ((dCoopA - 1.2f) / 3.2f).coerceIn(0f, 1f)) * 0.46f,
                    max(
                        (1f - ((dCoopB - 1.1f) / 2.8f).coerceIn(0f, 1f)) * 0.42f,
                        (1f - ((dCoopC - 1.0f) / 2.6f).coerceIn(0f, 1f)) * 0.40f
                    )
                )
                val grainWarm = max(
                    (1f - ((dFeed1 - 1.1f) / 2.8f).coerceIn(0f, 1f)) * 0.46f,
                    (1f - ((dFeed2 - 1.1f) / 2.8f).coerceIn(0f, 1f)) * 0.46f
                )
                val waterWear = max(
                    (1f - ((dWater1 - 0.8f) / 2.2f).coerceIn(0f, 1f)) * 0.34f,
                    (1f - ((dWater2 - 0.8f) / 2.2f).coerceIn(0f, 1f)) * 0.34f
                )
                val gateWear = (1f - ((dGate - 1.1f) / 3.2f).coerceIn(0f, 1f)) * 0.38f
                val wear = max(max(porchWear, coopWear), max(waterWear, gateWear)).coerceIn(0f, 0.56f)

                // Sunlit European clover-meadow green blended with warm golden straw & scratched earth
                var sr = 0.90f + wave * 0.10f + micro
                var sg = 0.98f + wave * 0.08f + micro * 0.8f
                var sb = 0.82f + wave * 0.08f + micro * 0.6f
                sr = sr + (1.12f - sr) * wear + grainWarm * 0.22f
                sg = sg + (0.90f - sg) * wear + grainWarm * 0.14f
                sb = sb + (0.72f - sb) * wear - grainWarm * 0.12f

                val fenceEdge = min(min(lx - x0, x1 - lx), min(lz - z0, z1 - lz))
                val fenceAo = 0.86f + 0.14f * (fenceEdge / 1.3f).coerceIn(0f, 1f)
                val dCot = hypot((lx - cottageX) * 0.72f, (lz - cottageZ) * 0.86f)
                val cotAo = 0.74f + 0.26f * ((dCot - 3.2f) / 2.1f).coerceIn(0f, 1f)
                val ao = min(fenceAo, cotAo)

                return floatArrayOf(
                    lin((sr * ao).coerceIn(0.46f, 1.14f)),
                    lin((sg * ao).coerceIn(0.50f, 1.12f)),
                    lin((sb * ao).coerceIn(0.38f, 1.00f))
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
                    val hx = terrainY(lx + 0.8f, lz) - terrainY(lx - 0.8f, lz)
                    val hz = terrainY(lx, lz + 0.8f) - terrainY(lx, lz - 0.8f)
                    var nx = -hx; var ny = 1.6f; var nz = -hz
                    val nLen = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-4f)
                    nx /= nLen; ny /= nLen; nz /= nLen
                    val c = vertexTint(lx, lz)
                    bk.pushVert(ox + lx, ly, oz + lz, nx, ny, nz, tx * uRepeat, tz * vRepeat, c[0], c[1], c[2])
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

        /** Swaying 3D meadow clover & daisy X-tuft using MatId.PASTURE_GRASS. */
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

        /**
         * Authentic Anno 1800 Poultry Paddock Fence:
         * Oak posts + lower/upper wooden rails + vertical picket/poultry-run slats keeping hens safely inside!
         */
        fun addPoultryFenceRun(x0: Float, z0: Float, x1: Float, z1: Float, postSpacing: Float = 2.25f) {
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
                // Main oak corner/line fence post
                addBox(MatId.PASTURE_TIMBER, CustomWorldMat.NONE, px, py - 0.18f, pz, 0.15f, 1.24f, 0.15f, 0.88f, 0.83f, 0.76f)
                if (i < segs) {
                    val tNext = (i + 1).toFloat() / segs
                    val nx = x0 + dx * tNext
                    val nz = z0 + dz * tNext
                    val ny = terrainY(nx, nz)
                    // Lower, middle, and top timber rails (tighter chicken-run spacing)
                    addRod(MatId.PASTURE_TIMBER, CustomWorldMat.NONE, px, py + 0.24f, pz, nx, ny + 0.24f, nz, 0.045f, 0.045f, 5, 0.94f, 0.89f, 0.82f)
                    addRod(MatId.PASTURE_TIMBER, CustomWorldMat.NONE, px, py + 0.62f, pz, nx, ny + 0.62f, nz, 0.042f, 0.042f, 5, 0.94f, 0.89f, 0.82f)
                    addRod(MatId.PASTURE_TIMBER, CustomWorldMat.NONE, px, py + 0.96f, pz, nx, ny + 0.96f, nz, 0.048f, 0.048f, 5, 0.96f, 0.91f, 0.84f)
                    // 4 fine vertical chicken-picket / wire-mesh upright slats per bay
                    for (k in 1..4) {
                        val kt = k / 5f
                        val sx = px + (nx - px) * kt
                        val sz = pz + (nz - pz) * kt
                        val sy = terrainY(sx, sz)
                        addBox(MatId.TIMBER_BARN, CustomWorldMat.NONE, sx, sy + 0.02f, sz, 0.042f, 0.98f, 0.042f, 0.86f, 0.80f, 0.72f)
                    }
                }
            }
        }

        /** Woven wicker basket overflowing with sculpted white & warm-brown fresh eggs! */
        fun addEggBasket(cx: Float, yBase: Float, cz: Float, scale: Float = 1.0f) {
            // Wicker basket body + rim + arched carrying handle
            addCylinder(MatId.WHEAT_GOLD, CustomWorldMat.NONE, cx, yBase, cz, 0.24f * scale, 0.31f * scale, 0.28f * scale, 10, 0.84f, 0.66f, 0.38f)
            addCylinder(MatId.TIMBER_BARN, CustomWorldMat.NONE, cx, yBase + 0.26f * scale, cz, 0.32f * scale, 0.32f * scale, 0.045f * scale, 10, 0.78f, 0.58f, 0.34f)
            // Soft straw lining inside basket
            addEllipsoid(MatId.WHEAT_GOLD, CustomWorldMat.NONE, cx, yBase + 0.25f * scale, cz, 0.27f * scale, 0.07f * scale, 0.27f * scale, 3, 8, 0.96f, 0.86f, 0.46f)
            // 7 gleaming fresh white & brown eggs nestled in the straw!
            val eggs = arrayOf(
                floatArrayOf( 0.00f,  0.00f, 0.31f, 0.98f, 0.96f, 0.90f),
                floatArrayOf( 0.11f,  0.06f, 0.30f, 0.88f, 0.68f, 0.48f),
                floatArrayOf(-0.11f,  0.05f, 0.30f, 0.98f, 0.97f, 0.92f),
                floatArrayOf( 0.05f, -0.11f, 0.30f, 0.92f, 0.78f, 0.60f),
                floatArrayOf(-0.08f, -0.09f, 0.30f, 0.98f, 0.95f, 0.88f),
                floatArrayOf( 0.00f,  0.12f, 0.30f, 0.86f, 0.64f, 0.44f),
                floatArrayOf( 0.03f,  0.02f, 0.35f, 0.99f, 0.98f, 0.94f)
            )
            for (e in eggs) {
                addEllipsoid(
                    MatId.CANVAS_COLOR, CustomWorldMat.NONE,
                    cx + e[0] * scale, yBase + e[2] * scale, cz + e[1] * scale,
                    0.052f * scale, 0.042f * scale, 0.068f * scale,
                    3, 6, e[3], e[4], e[5], aoMin = 0.82f
                )
            }
            // Arched woven wicker basket handle
            val hSegs = 6
            for (hi in 0 until hSegs) {
                val a0 = (hi.toFloat() / hSegs) * PI.toFloat()
                val a1 = ((hi + 1).toFloat() / hSegs) * PI.toFloat()
                addRod(
                    MatId.TIMBER_BARN, CustomWorldMat.NONE,
                    cx + cos(a0) * 0.29f * scale, yBase + (0.28f + sin(a0) * 0.26f) * scale, cz,
                    cx + cos(a1) * 0.29f * scale, yBase + (0.28f + sin(a1) * 0.26f) * scale, cz,
                    0.022f * scale, 0.022f * scale, 4, 0.80f, 0.60f, 0.36f
                )
            }
        }

        /** Slatted wooden egg shipping crate filled with straw & eggs. */
        fun addEggCrate(cx: Float, yBase: Float, cz: Float, scale: Float = 1.0f) {
            val hw = 0.34f * scale; val hd = 0.26f * scale; val ch = 0.36f * scale
            for (sx in floatArrayOf(-hw + 0.03f, hw - 0.03f)) {
                for (sz in floatArrayOf(-hd + 0.03f, hd - 0.03f)) {
                    addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, cx + sx, yBase, cz + sz, 0.055f * scale, ch, 0.055f * scale)
                }
            }
            for (ty in floatArrayOf(0.08f, 0.24f)) {
                addBox(MatId.TIMBER_BARN, CustomWorldMat.NONE, cx, yBase + ty * scale, cz + hd, hw * 2f, 0.10f * scale, 0.035f * scale, 0.94f, 0.88f, 0.78f)
                addBox(MatId.TIMBER_BARN, CustomWorldMat.NONE, cx, yBase + ty * scale, cz - hd, hw * 2f, 0.10f * scale, 0.035f * scale, 0.94f, 0.88f, 0.78f)
                addBox(MatId.TIMBER_BARN, CustomWorldMat.NONE, cx + hw, yBase + ty * scale, cz, 0.035f * scale, 0.10f * scale, hd * 2f, 0.90f, 0.84f, 0.74f)
                addBox(MatId.TIMBER_BARN, CustomWorldMat.NONE, cx - hw, yBase + ty * scale, cz, 0.035f * scale, 0.10f * scale, hd * 2f, 0.90f, 0.84f, 0.74f)
            }
            addBox(MatId.WHEAT_GOLD, CustomWorldMat.NONE, cx, yBase + 0.04f * scale, cz, hw * 1.85f, 0.22f * scale, hd * 1.85f, 0.96f, 0.86f, 0.48f)
            for (ex in floatArrayOf(-0.14f, 0f, 0.14f)) {
                for (ez in floatArrayOf(-0.08f, 0.08f)) {
                    val isBrown = ((ex * 10 + ez * 20).toInt() and 1) == 0
                    addEllipsoid(
                        MatId.CANVAS_COLOR, CustomWorldMat.NONE,
                        cx + ex * scale, yBase + 0.29f * scale, cz + ez * scale,
                        0.046f * scale, 0.038f * scale, 0.056f * scale,
                        3, 6,
                        if (isBrown) 0.90f else 0.99f,
                        if (isBrown) 0.72f else 0.97f,
                        if (isBrown) 0.52f else 0.92f
                    )
                }
            }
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

        /** Live animated circular water disk (5 floats/vertex: x, y, z, -depthNorm, riverFlow). */
        fun addWaterDisk(cx: Float, cz: Float, radius: Float, ySurf: Float, segs: Int = 12) {
            val need = waterSize + segs * 3 * 5
            if (need > waterArr.size) waterArr = waterArr.copyOf(max(waterArr.size * 2, need))
            fun emit(lx: Float, lz: Float) {
                var o = waterSize
                waterArr[o++] = ox + lx; waterArr[o++] = ySurf; waterArr[o++] = oz + lz
                waterArr[o++] = -0.28f; waterArr[o++] = 0.0f
                waterSize = o
            }
            for (i in 0 until segs) {
                val a0 = (i.toFloat() / segs) * TWO_PI
                val a1 = ((i + 1).toFloat() / segs) * TWO_PI
                emit(cx, cz)
                emit(cx + cos(a1) * radius, cz + sin(a1) * radius)
                emit(cx + cos(a0) * radius, cz + sin(a0) * radius)
            }
        }

        fun build(): WorldPoultryFarmData {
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
            return WorldPoultryFarmData(
                matChunks = chunks,
                shadowVerts = shadowArr.copyOf(shadowSize),
                waterVerts = waterArr.copyOf(waterSize)
            )
        }
    }

    // =========================================================================
    // MASTER ANNO 1800 POULTRY FARM BUILDER
    // =========================================================================
    fun buildPoultryFarm(): WorldPoultryFarmData {
        val m = PoultryMeshBuilder(WorldGeography.POULTRY_FARM_X, WorldGeography.POULTRY_FARM_Z)

        // Key compound layout anchors (local coords within [-15.6..+15.6] x [-12.6..+12.6])
        val cottageX = -9.4f; val cottageZ = -6.8f
        val cottageW = 6.8f; val cottageD = 4.6f; val cottageH = 2.95f

        val coopAX = 6.2f; val coopAZ = -7.6f     // Grand Raised Ridged Chicken Coop (facing South +Z)
        val coopBX = 11.2f; val coopBZ = 1.2f     // East Run Elevated Hen House (facing West -X)
        val coopCX = -11.4f; val coopCZ = 4.6f    // South-West Brooder & Chick Coop (facing East +X)

        val shedX = -1.2f; val shedZ = -9.6f      // Covered Grain & Straw Feed Shed
        val feed1X = 4.6f; val feed1Z = -1.4f     // North-East Long Grain Hopper Feeder
        val feed2X = 7.4f; val feed2Z = 6.4f      // South-East Long Grain Hopper Feeder
        val water1X = 2.0f; val water1Z = 3.2f    // East Run Stone & Copper Poultry Water Fount
        val water2X = -5.4f; val water2Z = 2.4f   // West Courtyard Stone & Copper Water Fount
        val barrowX = -6.6f; val barrowZ = -0.6f  // Farmyard Wheelbarrow with Egg Basket
        val gateX = -4.8f; val gateZ = 12.6f      // South Archway Farm Entrance Gate

        // ---------------------------------------------------------------------
        // 1. LUSH CLOVER-MEADOW & SCRATCHED POULTRY YARD BED + SWAYING GRASS TUFTS
        // ---------------------------------------------------------------------
        m.addPoultryTurfBed(
            cottageX = cottageX, cottageZ = cottageZ,
            coopAX = coopAX, coopAZ = coopAZ,
            coopBX = coopBX, coopBZ = coopBZ,
            coopCX = coopCX, coopCZ = coopCZ,
            feed1X = feed1X, feed1Z = feed1Z,
            feed2X = feed2X, feed2Z = feed2Z,
            water1X = water1X, water1Z = water1Z,
            water2X = water2X, water2Z = water2Z,
            gateX = gateX, gateZ = gateZ
        )

        val grassRng = FastRng(18084)
        for (i in 0 until 210) {
            val gx = -15.0f + grassRng.nextFloat() * 30.0f
            val gz = -12.0f + grassRng.nextFloat() * 24.0f
            // Keep clear of buildings, coops, feeders, waterers & scratched main lanes
            if (gx in (cottageX - 4.2f)..(cottageX + 4.2f) && gz in (cottageZ - 3.0f)..(cottageZ + 4.6f)) continue
            if (gx in (coopAX - 3.6f)..(coopAX + 3.6f) && gz in (coopAZ - 2.6f)..(coopAZ + 3.6f)) continue
            if (gx in (coopBX - 3.4f)..(coopBX + 2.6f) && gz in (coopBZ - 2.8f)..(coopBZ + 2.8f)) continue
            if (gx in (coopCX - 2.4f)..(coopCX + 3.0f) && gz in (coopCZ - 2.4f)..(coopCZ + 2.4f)) continue
            if (gx in (shedX - 2.4f)..(shedX + 2.4f) && gz in (shedZ - 2.0f)..(shedZ + 2.2f)) continue
            if (hypot(gx - feed1X, gz - feed1Z) < 2.2f) continue
            if (hypot(gx - feed2X, gz - feed2Z) < 2.2f) continue
            if (hypot(gx - water1X, gz - water1Z) < 1.8f) continue
            if (hypot(gx - water2X, gz - water2Z) < 1.8f) continue
            if (hypot(gx - gateX, gz - gateZ) < 2.6f) continue
            if (hypot(gx - barrowX, gz - barrowZ) < 1.5f) continue

            val nearFence = abs(gx) > 12.6f || abs(gz) > 9.8f
            val wTuft = if (nearFence) 0.56f + grassRng.nextFloat() * 0.36f else 0.42f + grassRng.nextFloat() * 0.28f
            val hTuft = if (nearFence) 0.30f + grassRng.nextFloat() * 0.20f else 0.20f + grassRng.nextFloat() * 0.14f
            m.addPastureGrassClump(gx, gz, wTuft, hTuft, grassRng.nextFloat() * TWO_PI, grassRng.nextInt(4), grassRng)
        }

        // ---------------------------------------------------------------------
        // 2. HALF-TIMBERED POULTRY KEEPER'S COTTAGE & EGG-PACKING VERANDA
        // ---------------------------------------------------------------------
        val (cotLo, cotHi) = m.terrainRange(cottageX, cottageZ, cottageW * 0.56f, cottageD * 0.65f)
        val cotBaseY = cotHi + 0.04f
        val cotPlinthH = (cotHi - cotLo) + 0.85f
        m.setGroup(cottageX, cotBaseY, cottageZ, 0f)

        // Deep dressed ashlar stone plinth conforming to terrain with zero floating gaps
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, -cotPlinthH + 0.42f, 0f, cottageW + 0.40f, cotPlinthH, cottageD + 0.40f, 0.92f, 0.90f, 0.86f)
        // Lower red-brick wainscot band + upper half-timbered cream plaster walls
        val brickH = 1.02f
        m.addBox(MatId.WALL_BRICK, CustomWorldMat.NONE, 0f, 0.42f, 0f, cottageW, brickH, cottageD, 0.98f, 0.94f, 0.90f)
        m.addBox(MatId.WALL_CREAM, CustomWorldMat.NONE, 0f, 0.42f + brickH, 0f, cottageW - 0.06f, cottageH - brickH, cottageD - 0.06f, 0.98f, 0.96f, 0.91f)

        // Heavy dark oak corner posts, horizontal girth beams, window frames & X-braces
        val halfW = cottageW * 0.5f; val halfD = cottageD * 0.5f
        val yWallTop = 0.42f + cottageH
        for (px in floatArrayOf(-halfW, -halfW * 0.34f, halfW * 0.34f, halfW)) {
            for (pz in floatArrayOf(-halfD, halfD)) {
                m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, px, 0.42f, pz, 0.16f, cottageH, 0.16f)
            }
        }
        m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0f, 0.42f + brickH - 0.06f, 0f, cottageW + 0.10f, 0.14f, cottageD + 0.10f)
        m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0f, yWallTop - 0.12f, 0f, cottageW + 0.12f, 0.16f, cottageD + 0.12f)
        // Diagonal timber braces on front & gable ends
        m.addRod(MatId.TIMBER_DARK, CustomWorldMat.NONE, -halfW + 0.08f, 0.42f + brickH, halfD + 0.03f, -halfW * 0.38f, yWallTop - 0.12f, halfD + 0.03f, 0.06f, 0.06f, 4)
        m.addRod(MatId.TIMBER_DARK, CustomWorldMat.NONE, halfW - 0.08f, 0.42f + brickH, halfD + 0.03f, halfW * 0.38f, yWallTop - 0.12f, halfD + 0.03f, 0.06f, 0.06f, 4)

        // Arched wooden cottage door + warm glowing mullioned windows with green shutters
        m.addBox(MatId.TIMBER_BARN, CustomWorldMat.NONE, -0.75f, 0.44f, halfD + 0.04f, 1.05f, 1.88f, 0.10f, 0.72f, 0.52f, 0.34f)
        m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, -0.75f, 0.44f, halfD + 0.07f, 1.18f, 0.10f, 0.12f)
        m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, -0.75f, 2.28f, halfD + 0.07f, 1.18f, 0.12f, 0.14f)
        for (wx in floatArrayOf(-2.25f, 1.45f)) {
            m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, wx, 1.36f, halfD + 0.04f, 0.96f, 0.96f, 0.10f)
            m.addBox(MatId.CANVAS_COLOR, CustomWorldMat.NONE, wx, 1.44f, halfD + 0.07f, 0.76f, 0.78f, 0.06f, 0.98f, 0.90f, 0.68f)
            // Forest-green painted wooden shutters flanking each window
            m.addBox(MatId.TIMBER_BARN, CustomWorldMat.NONE, wx - 0.60f, 1.38f, halfD + 0.06f, 0.24f, 0.92f, 0.06f, 0.36f, 0.54f, 0.38f)
            m.addBox(MatId.TIMBER_BARN, CustomWorldMat.NONE, wx + 0.60f, 1.38f, halfD + 0.06f, 0.24f, 0.92f, 0.06f, 0.36f, 0.54f, 0.38f)
        }

        // Steep Terracotta Tile Gable Roof + Front Roof Dormer + Red-Brick Chimney + Rooster Weathervane!
        m.addGableRoofX(MatId.ROOF_TERRACOTTA, MatId.WALL_CREAM, 0f, yWallTop, 0f, cottageW, cottageD, 2.38f, overhang = 0.38f)
        // Charming front roof dormer with pitched terracotta hood
        m.addBox(MatId.WALL_CREAM, CustomWorldMat.NONE, 0.45f, yWallTop + 0.50f, halfD * 0.42f, 1.32f, 0.96f, 1.12f)
        m.addBox(MatId.CANVAS_COLOR, CustomWorldMat.NONE, 0.45f, yWallTop + 0.64f, halfD * 0.42f + 0.57f, 0.70f, 0.62f, 0.06f, 0.98f, 0.92f, 0.74f)
        m.addGableRoofX(MatId.ROOF_TERRACOTTA, MatId.WALL_CREAM, 0.45f, yWallTop + 1.44f, halfD * 0.42f, 1.38f, 1.24f, 0.58f, overhang = 0.14f)
        // Red-brick chimney & limestone crown
        m.addBox(MatId.WALL_BRICK, CustomWorldMat.NONE, -2.15f, yWallTop + 0.65f, -0.78f, 0.72f, 2.25f, 0.72f)
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, -2.15f, yWallTop + 2.86f, -0.78f, 0.86f, 0.16f, 0.86f)
        // Decorative wrought-iron finial & golden rooster weathervane silhouette atop the ridge!
        m.addCylinder(MatId.TIMBER_DARK, CustomWorldMat.NONE, 2.15f, yWallTop + 2.32f, 0f, 0.032f, 0.024f, 0.92f, 6)
        m.addRod(MatId.CANVAS_COLOR, CustomWorldMat.NONE, 1.82f, yWallTop + 2.94f, 0f, 2.48f, yWallTop + 2.94f, 0f, 0.022f, 0.022f, 4, 0.86f, 0.70f, 0.30f)
        m.addEllipsoid(MatId.CANVAS_COLOR, CustomWorldMat.NONE, 2.15f, yWallTop + 3.16f, 0f, 0.18f, 0.13f, 0.045f, 4, 6, 0.92f, 0.76f, 0.30f)

        // Covered Front Egg-Packing Veranda (timber deck + lean-to terracotta awning + sorting table & egg baskets!)
        val porchD = 1.95f
        val porchZ = halfD + porchD * 0.5f
        m.addBox(MatId.TIMBER_BARN, CustomWorldMat.NONE, 0f, 0.12f, porchZ, cottageW - 0.15f, 0.30f, porchD, 0.88f, 0.80f, 0.68f)
        // Stone entry steps down to the farmyard
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, -0.75f, -0.30f, halfD + porchD + 0.32f, 1.65f, 0.50f, 0.68f, 0.90f, 0.88f, 0.84f)
        // Veranda support posts & lean-to terracotta awning
        for (px in floatArrayOf(-halfW + 0.25f, -1.65f, 0.35f, halfW - 0.25f)) {
            m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, px, 0.40f, halfD + porchD - 0.12f, 0.15f, 2.05f, 0.15f)
        }
        m.addQuad(
            MatId.ROOF_TERRACOTTA, CustomWorldMat.NONE,
            -halfW - 0.12f, 2.34f, halfD + porchD + 0.22f, 0f, 1.6f,
            halfW + 0.12f, 2.34f, halfD + porchD + 0.22f, 4.2f, 1.6f,
            halfW + 0.12f, 3.04f, halfD - 0.04f, 4.2f, 0f,
            -halfW - 0.12f, 3.04f, halfD - 0.04f, 0f, 0f,
            0.98f, 0.96f, 0.94f, 0.88f, 0.88f, 1.0f, 1.0f
        )
        // Wooden Egg-Sorting Table on the right side of the porch with 2 brimming wicker egg baskets!
        m.addBox(MatId.TIMBER_BARN, CustomWorldMat.NONE, 1.85f, 1.06f, porchZ - 0.05f, 1.85f, 0.10f, 0.88f, 0.92f, 0.84f, 0.72f)
        for (tx in floatArrayOf(1.06f, 2.64f)) {
            for (tz in floatArrayOf(porchZ - 0.40f, porchZ + 0.30f)) {
                m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, tx, 0.42f, tz, 0.09f, 0.64f, 0.09f)
            }
        }
        m.addEggBasket(1.42f, 1.16f, porchZ - 0.02f, scale = 0.95f)
        m.addEggBasket(2.26f, 1.16f, porchZ + 0.04f, scale = 0.92f)
        // Stacked wooden egg crates & plump burlap feed sacks on left porch
        m.addEggCrate(-2.45f, 0.42f, porchZ + 0.10f, scale = 1.0f)
        m.addEggCrate(-2.45f, 0.78f, porchZ + 0.10f, scale = 0.94f)
        m.addEllipsoid(MatId.CANVAS_COLOR, CustomWorldMat.NONE, -1.78f, 0.74f, porchZ - 0.20f, 0.32f, 0.36f, 0.28f, 4, 8, 0.74f, 0.64f, 0.46f)
        m.addEllipsoid(MatId.CANVAS_COLOR, CustomWorldMat.NONE, -2.55f, 0.68f, porchZ - 0.42f, 0.28f, 0.30f, 0.25f, 4, 8, 0.70f, 0.60f, 0.44f)
        m.resetGroup()
        m.addShadowBlob(cottageX, cottageZ + 0.8f, 5.2f)

        // ---------------------------------------------------------------------
        // 3. THREE AUTHENTIC ELEVATED TIMBER CHICKEN COOPS (닭장)
        // ---------------------------------------------------------------------
        // Helper to build a raised stilt timber chicken coop with side nesting boxes, ramp & roost bar
        fun buildChickenCoop(
            lx: Float, lz: Float, rotY: Float,
            cw: Float, cd: Float, bodyH: Float, legH: Float, ridgeH: Float,
            roofMat: MatId, hasCupola: Boolean
        ) {
            val (cLo, cHi) = m.terrainRange(lx, lz, cw * 0.55f, cd * 0.55f)
            val baseY = cHi + 0.06f
            val legSink = (cHi - cLo) + 0.55f
            m.setGroup(lx, baseY, lz, rotY)

            val hw = cw * 0.5f; val hd = cd * 0.5f
            // 6 sturdy dark-oak elevated stilt legs with diagonal sway braces
            val xs = if (cw > 3.2f) floatArrayOf(-hw + 0.16f, 0f, hw - 0.16f) else floatArrayOf(-hw + 0.15f, hw - 0.15f)
            for (px in xs) {
                for (pz in floatArrayOf(-hd + 0.15f, hd - 0.15f)) {
                    m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, px, -legSink, pz, 0.16f, legH + legSink + 0.08f, 0.16f)
                }
            }
            // Floor joist deck platform
            m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0f, legH - 0.06f, 0f, cw + 0.14f, 0.12f, cd + 0.14f)
            // Main horizontal timber clapboard hen-house body
            m.addBox(MatId.TIMBER_BARN, CustomWorldMat.NONE, 0f, legH + 0.06f, 0f, cw, bodyH, cd, 0.96f, 0.90f, 0.80f)
            // Corner dark-oak battens & trim framing
            for (px in floatArrayOf(-hw, hw)) {
                for (pz in floatArrayOf(-hd, hd)) {
                    m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, px, legH + 0.04f, pz, 0.12f, bodyH + 0.04f, 0.12f)
                }
            }
            // Front dark arched pop-hole chicken entry doorway + straw bedding peeking out!
            val doorW = 0.64f; val doorH = 0.78f
            m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0f, legH + 0.08f, hd + 0.02f, doorW + 0.16f, doorH + 0.12f, 0.08f)
            m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0f, legH + 0.10f, hd + 0.04f, doorW, doorH, 0.06f, 0.22f, 0.18f, 0.15f)
            m.addBox(MatId.WHEAT_GOLD, CustomWorldMat.NONE, 0f, legH + 0.08f, hd + 0.07f, doorW * 0.86f, 0.10f, 0.16f, 0.96f, 0.84f, 0.42f)

            // Front screened ventilation windows flanking the pop-hole door
            if (cw >= 2.8f) {
                for (wx in floatArrayOf(-hw * 0.56f, hw * 0.56f)) {
                    m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, wx, legH + bodyH * 0.42f, hd + 0.03f, 0.64f, 0.52f, 0.08f)
                    m.addBox(MatId.CANVAS_COLOR, CustomWorldMat.NONE, wx, legH + bodyH * 0.48f, hd + 0.06f, 0.50f, 0.38f, 0.04f, 0.42f, 0.38f, 0.34f)
                }
            }

            // Cleated Sloped Timber Chicken Access Ramp descending smoothly from pop-hole to the yard!
            val rampLen = legH * 1.95f + 0.45f
            val rampTopY = legH + 0.08f
            val rampBotY = -0.06f
            val rampZ0 = hd + 0.06f
            val rampZ1 = hd + 0.06f + rampLen
            val rHw = 0.34f
            m.addQuad(
                MatId.TIMBER_BARN, CustomWorldMat.NONE,
                -rHw, rampBotY, rampZ1, 0f, 1.8f,
                rHw, rampBotY, rampZ1, 0.8f, 1.8f,
                rHw, rampTopY, rampZ0, 0.8f, 0f,
                -rHw, rampTopY, rampZ0, 0f, 0f,
                0.92f, 0.84f, 0.72f
            )
            // Side rails & 6 horizontal wooden climbing cleats along the chicken ramp
            m.addRod(MatId.TIMBER_DARK, CustomWorldMat.NONE, -rHw, rampTopY + 0.02f, rampZ0, -rHw, rampBotY + 0.02f, rampZ1, 0.035f, 0.035f, 4)
            m.addRod(MatId.TIMBER_DARK, CustomWorldMat.NONE, rHw, rampTopY + 0.02f, rampZ0, rHw, rampBotY + 0.02f, rampZ1, 0.035f, 0.035f, 4)
            for (ci in 1..6) {
                val ct = ci / 7f
                val czRamp = rampZ0 + (rampZ1 - rampZ0) * ct
                val cyRamp = rampTopY + (rampBotY - rampTopY) * ct + 0.03f
                m.addRod(MatId.TIMBER_DARK, CustomWorldMat.NONE, -rHw + 0.03f, cyRamp, czRamp, rHw - 0.03f, cyRamp, czRamp, 0.026f, 0.026f, 4)
            }

            // Protruding Side Egg-Laying Nesting Box Bay (+X side) with slanted hinged roof & divider bays!
            val nestD = cd * 0.74f
            val nestW = 0.62f
            val nestH = 0.64f
            val nestY = legH + 0.16f
            m.addBox(MatId.TIMBER_BARN, CustomWorldMat.NONE, hw + nestW * 0.5f, nestY, 0f, nestW, nestH, nestD, 0.92f, 0.84f, 0.72f)
            // Slanted overhanging nesting box hinged lid
            m.addQuad(
                roofMat, CustomWorldMat.NONE,
                hw + nestW + 0.12f, nestY + nestH - 0.06f, nestD * 0.54f, 0f, 1.0f,
                hw + nestW + 0.12f, nestY + nestH - 0.06f, -nestD * 0.54f, 1.8f, 1.0f,
                hw - 0.02f, nestY + nestH + 0.24f, -nestD * 0.54f, 1.8f, 0f,
                hw - 0.02f, nestY + nestH + 0.24f, nestD * 0.54f, 0f, 0f,
                0.98f, 0.96f, 0.94f
            )
            // Support corbels under the nesting box bay
            for (nz in floatArrayOf(-nestD * 0.36f, nestD * 0.36f)) {
                m.addRod(MatId.TIMBER_DARK, CustomWorldMat.NONE, hw, legH - 0.04f, nz, hw + nestW - 0.04f, nestY + 0.02f, nz, 0.04f, 0.04f, 4)
            }

            // Steep Pitched Gable Roof
            val yRoof = legH + 0.06f + bodyH
            m.addGableRoofX(roofMat, MatId.TIMBER_BARN, 0f, yRoof, 0f, cw, cd, ridgeH, overhang = 0.28f)

            // Optional Louvered Ridge Ventilation Cupola on the Grand Coop
            if (hasCupola) {
                val cupY = yRoof + ridgeH - 0.22f
                m.addBox(MatId.WALL_CREAM, CustomWorldMat.NONE, 0f, cupY, 0f, 1.05f, 0.72f, 0.92f)
                m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0f, cupY + 0.16f, 0.47f, 0.68f, 0.38f, 0.05f)
                m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0f, cupY + 0.16f, -0.47f, 0.68f, 0.38f, 0.05f)
                m.addGableRoofX(MatId.ROOF_SLATE, MatId.TIMBER_DARK, 0f, cupY + 0.70f, 0f, 1.15f, 1.02f, 0.52f, overhang = 0.14f)
            }

            // Outdoor Wooden Roosting Perch Bar tucked beside the coop
            m.addCylinder(MatId.TIMBER_DARK, CustomWorldMat.NONE, -hw - 0.55f, -0.15f, -0.55f, 0.045f, 0.045f, 0.72f, 5)
            m.addCylinder(MatId.TIMBER_DARK, CustomWorldMat.NONE, -hw - 0.55f, -0.15f, 0.55f, 0.045f, 0.045f, 0.72f, 5)
            m.addRod(MatId.TIMBER_BARN, CustomWorldMat.NONE, -hw - 0.55f, 0.52f, -0.62f, -hw - 0.55f, 0.52f, 0.62f, 0.036f, 0.036f, 5)

            m.resetGroup()
            m.addShadowBlob(lx, lz, max(cw, cd) * 0.72f)
        }

        // Grand Coop A (North-East run, facing south +Z toward feeders & yard)
        buildChickenCoop(coopAX, coopAZ, 0f, cw = 4.6f, cd = 2.75f, bodyH = 1.65f, legH = 0.66f, ridgeH = 1.25f, roofMat = MatId.ROOF_TERRACOTTA, hasCupola = true)
        // Coop B (East run, facing west -X into the sunlit meadow run)
        buildChickenCoop(coopBX, coopBZ, -PI.toFloat() * 0.5f, cw = 3.5f, cd = 2.35f, bodyH = 1.48f, legH = 0.58f, ridgeH = 1.05f, roofMat = MatId.ROOF_BROWN, hasCupola = false)
        // Brooder & Chick Coop C (South-West yard, facing east +X toward courtyard)
        buildChickenCoop(coopCX, coopCZ, PI.toFloat() * 0.5f, cw = 3.1f, cd = 2.15f, bodyH = 1.36f, legH = 0.48f, ridgeH = 0.94f, roofMat = MatId.ROOF_BROWN, hasCupola = false)

        // ---------------------------------------------------------------------
        // 4. COVERED GRAIN FEED SHED, LONG GRAIN HOPPER FEEDERS & LIVE WATER FOUNTS
        // ---------------------------------------------------------------------
        // Covered Grain & Straw Feed Shed (North-Center, x = -1.2, z = -9.6)
        val (shLo, shHi) = m.terrainRange(shedX, shedZ, 1.9f, 1.4f)
        m.setGroup(shedX, shHi + 0.04f, shedZ, 0f)
        val shSink = (shHi - shLo) + 0.45f
        for (sx in floatArrayOf(-1.55f, 1.55f)) {
            m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, sx, -shSink, -1.05f, 0.15f, 2.25f + shSink, 0.15f)
            m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, sx, -shSink, 1.05f, 0.15f, 1.90f + shSink, 0.15f)
        }
        // Back slatted windbreak wall & pitched terracotta roof
        m.addBox(MatId.TIMBER_BARN, CustomWorldMat.NONE, 0f, -0.20f, -1.08f, 3.25f, 2.30f, 0.12f, 0.90f, 0.84f, 0.74f)
        m.addQuad(
            MatId.ROOF_TERRACOTTA, CustomWorldMat.NONE,
            -1.92f, 1.80f, 1.38f, 0f, 1.6f,
            1.92f, 1.80f, 1.38f, 2.6f, 1.6f,
            1.92f, 2.40f, -1.36f, 2.6f, 0f,
            -1.92f, 2.40f, -1.36f, 0f, 0f
        )
        // Stacked golden straw bales + wooden grain barrel & burlap grain sacks inside shed
        m.addBox(MatId.WHEAT_GOLD, CustomWorldMat.NONE, -0.78f, 0.0f, -0.25f, 1.18f, 0.56f, 0.76f, 0.96f, 0.86f, 0.46f)
        m.addBox(MatId.WHEAT_GOLD, CustomWorldMat.NONE, -0.74f, 0.56f, -0.22f, 1.08f, 0.52f, 0.70f, 0.98f, 0.88f, 0.48f)
        m.addCylinder(MatId.TIMBER_BARN, CustomWorldMat.NONE, 0.82f, 0.0f, -0.22f, 0.42f, 0.46f, 0.88f, 10, 0.82f, 0.66f, 0.48f)
        m.addEllipsoid(MatId.WHEAT_GOLD, CustomWorldMat.NONE, 0.82f, 0.88f, -0.22f, 0.40f, 0.14f, 0.40f, 3, 8, 1.00f, 0.88f, 0.36f)
        m.addEllipsoid(MatId.CANVAS_COLOR, CustomWorldMat.NONE, 0.18f, 0.32f, 0.38f, 0.30f, 0.34f, 0.26f, 4, 8, 0.76f, 0.66f, 0.48f)
        m.resetGroup()
        m.addShadowBlob(shedX, shedZ, 2.4f)

        // Helper for Long Wooden Poultry V-Trough Grain Feeders brimming with golden corn/wheat!
        fun addGrainFeeder(fx: Float, fz: Float, rotY: Float) {
            val fy = m.terrainY(fx, fz) + 0.09f
            m.setGroup(fx, fy, fz, rotY)
            // A-frame end trestles + wooden grain hopper trough
            for (ez in floatArrayOf(-1.25f, 1.25f)) {
                m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0f, -0.10f, ez, 0.68f, 0.66f, 0.10f)
            }
            m.addBox(MatId.TIMBER_BARN, CustomWorldMat.NONE, -0.24f, 0.10f, 0f, 0.07f, 0.28f, 2.52f, 0.90f, 0.82f, 0.70f)
            m.addBox(MatId.TIMBER_BARN, CustomWorldMat.NONE, 0.24f, 0.10f, 0f, 0.07f, 0.28f, 2.52f, 0.90f, 0.82f, 0.70f)
            m.addBox(MatId.TIMBER_BARN, CustomWorldMat.NONE, 0f, 0.08f, 0f, 0.46f, 0.08f, 2.52f, 0.84f, 0.76f, 0.64f)
            // Bright golden cracked-corn & wheat grain filling + anti-roost top wooden spinner rail
            m.addBox(MatId.WHEAT_GOLD, CustomWorldMat.NONE, 0f, 0.16f, 0f, 0.42f, 0.18f, 2.42f, 1.02f, 0.88f, 0.34f)
            m.addEllipsoid(MatId.WHEAT_GOLD, CustomWorldMat.NONE, 0f, 0.34f, 0f, 0.19f, 0.09f, 1.16f, 3, 8, 1.02f, 0.90f, 0.36f)
            m.addRod(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0f, 0.54f, -1.26f, 0f, 0.54f, 1.26f, 0.032f, 0.032f, 5)
            // Small spilled golden grain mounds beside feeder where chickens peck!
            m.addEllipsoid(MatId.WHEAT_GOLD, CustomWorldMat.NONE, 0.58f, 0.02f, 0.35f, 0.32f, 0.045f, 0.28f, 2, 6, 1.00f, 0.86f, 0.34f)
            m.addEllipsoid(MatId.WHEAT_GOLD, CustomWorldMat.NONE, -0.56f, 0.02f, -0.42f, 0.28f, 0.042f, 0.34f, 2, 6, 0.98f, 0.84f, 0.34f)
            m.resetGroup()
            m.addShadowBlob(fx, fz, 1.35f)
        }
        addGrainFeeder(feed1X, feed1Z, 0.18f)
        addGrainFeeder(feed2X, feed2Z, 1.32f)

        // Helper for Round Stone & Copper-Bell Poultry Water Founts with Live Animated Water!
        fun addWaterFount(wx: Float, wz: Float) {
            val wy = m.terrainY(wx, wz) + 0.08f
            m.setGroup(wx, wy, wz, 0f)
            // Carved circular stone drinking basin rim (ring of 10 stone curb segments around water dish)
            val rimR = 0.78f
            m.addCylinder(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, -0.14f, 0f, rimR + 0.16f, rimR + 0.12f, 0.30f, 12, 0.88f, 0.86f, 0.82f)
            m.addCylinder(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, 0.14f, 0f, rimR - 0.04f, rimR - 0.04f, 0.06f, 12, 0.42f, 0.46f, 0.48f)
            for (si in 0 until 10) {
                val a0 = (si.toFloat() / 10f) * TWO_PI
                val a1 = ((si + 1).toFloat() / 10f) * TWO_PI
                m.addRod(
                    MatId.STONE_LIGHT, CustomWorldMat.NONE,
                    cos(a0) * rimR, 0.25f, sin(a0) * rimR,
                    cos(a1) * rimR, 0.25f, sin(a1) * rimR,
                    0.09f, 0.09f, 5, 0.94f, 0.92f, 0.88f
                )
            }
            // Central domed galvanized/copper gravity water fount canister sitting in the middle of the dish!
            m.addCylinder(MatId.CANVAS_COLOR, CustomWorldMat.NONE, 0f, 0.20f, 0f, 0.28f, 0.26f, 0.58f, 10, 0.76f, 0.52f, 0.34f)
            m.addEllipsoid(MatId.CANVAS_COLOR, CustomWorldMat.NONE, 0f, 0.78f, 0f, 0.26f, 0.14f, 0.26f, 4, 10, 0.84f, 0.58f, 0.36f)
            m.addCylinder(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0f, 0.90f, 0f, 0.04f, 0.04f, 0.12f, 6)
            m.resetGroup()
            // Live shimmering water surface inside the circular stone basin!
            m.addWaterDisk(wx, wz, rimR - 0.05f, wy + 0.24f, segs = 12)
            m.addShadowBlob(wx, wz, 1.15f)
        }
        addWaterFount(water1X, water1Z)
        addWaterFount(water2X, water2Z)

        // Farmyard Wooden Wheelbarrow loaded with straw & egg basket (x = -6.6, z = -0.6)
        val bY = m.terrainY(barrowX, barrowZ) + 0.08f
        m.setGroup(barrowX, bY, barrowZ, 0.55f)
        m.addBox(MatId.TIMBER_BARN, CustomWorldMat.NONE, 0f, 0.34f, 0f, 0.76f, 0.36f, 1.10f, 0.90f, 0.82f, 0.70f)
        m.addEllipsoid(MatId.WHEAT_GOLD, CustomWorldMat.NONE, 0f, 0.68f, -0.04f, 0.36f, 0.20f, 0.48f, 3, 6, 0.96f, 0.86f, 0.44f)
        m.addEggBasket(0f, 0.72f, 0.05f, scale = 0.78f)
        // Front wooden spoked wheel, rear standing legs & twin handles
        m.addEllipsoid(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0f, 0.26f, 0.76f, 0.07f, 0.26f, 0.26f, 4, 8)
        for (sx in floatArrayOf(-0.28f, 0.28f)) {
            m.addRod(MatId.TIMBER_DARK, CustomWorldMat.NONE, sx, 0.36f, -1.08f, sx * 0.45f, 0.26f, 0.76f, 0.036f, 0.036f, 5)
            m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, sx, 0.0f, -0.36f, 0.06f, 0.36f, 0.06f)
        }
        m.resetGroup()
        m.addShadowBlob(barrowX, barrowZ, 1.05f)

        // Loose Golden Straw Bales tucked in East Run corner
        val strawBales = arrayOf(
            floatArrayOf(13.2f, -8.8f, 0.25f),
            floatArrayOf(12.6f, -7.6f, -0.30f),
            floatArrayOf(13.4f, 9.8f, 0.45f)
        )
        for (sb in strawBales) {
            val sby = m.terrainY(sb[0], sb[1]) + 0.08f
            m.setGroup(sb[0], sby, sb[1], sb[2])
            m.addCylinderAlongZ(MatId.WHEAT_GOLD, CustomWorldMat.NONE, 0f, 0.38f, -0.48f, 0.48f, 0.42f, 0.42f, 10, 0.96f, 0.86f, 0.46f)
            m.resetGroup()
            m.addShadowBlob(sb[0], sb[1], 0.80f)
        }

        // ---------------------------------------------------------------------
        // 5. OAK-AND-PICKET POULTRY RUN FENCING & SOUTH ARCHWAY ENTRANCE GATE
        // ---------------------------------------------------------------------
        val fx0 = -15.4f; val fx1 = 15.4f
        val fz0 = -12.4f; val fz1 = 12.4f
        // North, West, East outer poultry-run fences
        m.addPoultryFenceRun(fx0, fz0, fx1, fz0)
        m.addPoultryFenceRun(fx0, fz0, fx0, fz1)
        m.addPoultryFenceRun(fx1, fz0, fx1, fz1)
        // South outer fence split cleanly for the South Archway Gate (centered at gateX = -4.8, width 3.4)
        m.addPoultryFenceRun(fx0, fz1, gateX - 1.70f, fz1)
        m.addPoultryFenceRun(gateX + 1.70f, fz1, fx1, fz1)
        // Interior run divider fence separating West Courtyard & East Free-Range Run (open passage z = +1.8..+5.8!)
        m.addPoultryFenceRun(-1.4f, -7.8f, -1.4f, 1.8f)
        m.addPoultryFenceRun(-1.4f, 5.8f, -1.4f, fz1)

        // South Poultry Farm Timber Archway Gate with Terracotta Roof Awning & Hanging Signboard!
        val gBaseY = m.terrainY(gateX, fz1)
        m.setGroup(gateX, gBaseY, fz1, 0f)
        for (gx in floatArrayOf(-1.68f, 1.68f)) {
            m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, gx, -0.24f, 0f, 0.24f, 2.75f, 0.24f)
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, gx, -0.22f, 0f, 0.42f, 0.46f, 0.42f)
        }
        m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0f, 2.26f, 0f, 3.85f, 0.22f, 0.26f)
        m.addGableRoofX(MatId.ROOF_TERRACOTTA, MatId.TIMBER_BARN, 0f, 2.48f, 0f, 3.80f, 0.92f, 0.62f, overhang = 0.20f)
        // Warm cream wooden farm sign hanging under the gate lintel
        m.addBox(MatId.WALL_CREAM, CustomWorldMat.NONE, 0f, 1.86f, 0.04f, 1.48f, 0.38f, 0.08f, 0.96f, 0.90f, 0.74f)
        // Open wooden picket gate leaves swung invitingly inward
        m.addBox(MatId.TIMBER_BARN, CustomWorldMat.NONE, -1.52f, 0.08f, -0.68f, 0.08f, 1.06f, 1.32f, 0.92f, 0.85f, 0.74f)
        m.addBox(MatId.TIMBER_BARN, CustomWorldMat.NONE, 1.52f, 0.08f, -0.68f, 0.08f, 1.06f, 1.32f, 0.92f, 0.85f, 0.74f)
        // Threshold stone pavers leading cleanly from the gate toward the village meadow
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, -0.04f, 0.25f, 2.85f, 0.14f, 1.35f, 0.88f, 0.85f, 0.80f)
        m.resetGroup()
        m.addShadowBlob(gateX, fz1, 2.1f)

        // ---------------------------------------------------------------------
        // 6. ULTRA-PRECISION BOTANICAL EUROPEAN SHADE OAK TREES & OUTER SHRUBS
        //    (Exact WorldForestBuilder hero oaks matching the rest of the map!)
        // ---------------------------------------------------------------------
        val forest = WorldForestBuilder()
        val ox = WorldGeography.POULTRY_FARM_X
        val oz = WorldGeography.POULTRY_FARM_Z
        val farmOaks = arrayOf(
            // lx, lz, scale, rotY, seed, sr, sg, sb
            floatArrayOf( 12.6f,  -4.8f, 1.24f, 0.85f, 311f, 0.96f, 1.00f, 0.88f),
            floatArrayOf( 12.8f,   8.6f, 1.28f, 2.35f, 331f, 0.88f, 0.95f, 0.84f),
            floatArrayOf(  2.6f,   9.8f, 1.18f, 4.10f, 353f, 1.02f, 1.02f, 0.84f),
            floatArrayOf(-13.4f,  -1.4f, 1.16f, 5.25f, 373f, 0.90f, 0.97f, 0.86f)
        )
        for (t in farmOaks) {
            val lx = t[0]; val lz = t[1]; val sc = t[2]; val rot = t[3]; val seed = t[4].toInt()
            val y0 = m.terrainY(lx, lz) + 0.08f
            forest.addOakTree(ox + lx, y0, oz + lz, sc, rot, seed, t[5], t[6], t[7], detailed = true)
            m.addShadowBlob(lx, lz, 2.10f * sc)
        }
        val outerShrubs = arrayOf(
            floatArrayOf(-16.2f, -12.8f, 0.78f, 401f, 0.94f, 0.98f, 0.86f),
            floatArrayOf( 16.2f, -12.7f, 0.82f, 419f, 0.88f, 0.95f, 0.84f),
            floatArrayOf( 16.2f,  12.8f, 0.76f, 433f, 1.00f, 1.00f, 0.86f),
            floatArrayOf(-16.1f,  12.7f, 0.74f, 449f, 0.86f, 0.94f, 0.84f),
            floatArrayOf(  1.2f, -13.2f, 0.70f, 461f, 0.92f, 0.98f, 0.86f),
            floatArrayOf(-16.2f,   3.2f, 0.68f, 479f, 0.90f, 0.96f, 0.85f)
        )
        for (sh in outerShrubs) {
            val lx = sh[0]; val lz = sh[1]; val sc = sh[2]; val seed = sh[3].toInt()
            val y0 = m.terrainY(lx, lz) - 0.06f
            forest.addShrub(ox + lx, y0, oz + lz, sc, seed, sh[4], sh[5], sh[6])
            m.addShadowBlob(lx, lz, 1.10f * sc)
        }

        val farmData = m.build()
        return WorldPoultryFarmData(
            matChunks = farmData.matChunks + forest.build(),
            shadowVerts = farmData.shadowVerts,
            waterVerts = farmData.waterVerts
        )
    }
}
