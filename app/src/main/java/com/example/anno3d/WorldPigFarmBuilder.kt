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

data class WorldPigFarmData(
    val matChunks: List<WorldMatChunk>,
    val shadowVerts: FloatArray,
    val waterVerts: FloatArray
)

/**
 * Ultra-Precision Anno 1800 Old World Pig Farm ("아노 돼지 농장")
 * Sited immediately outside the locked central village's south-west farm edge at
 * (PIG_FARM_X = -32, PIG_FARM_Z = 82), facing north toward the locked village
 * grain & potato farms (strictly outside ±72 x ±62).
 *
 * Features:
 * - Rich wet churned pigpen mud ground (CustomWorldMat.PIG_MUD_GROUND) with cloven hoof tracks,
 *   glistening damp mud clods, trampled golden straw wisps, dished mud-wallow puddles & sparse
 *   wild grass hugging only the outer fence line
 * - Authentic Anno 1800 half-timbered & red-brick Pigsty Farmhouse with terracotta-tile gable roof,
 *   hayloft dormer, hoist beam, stepped brick chimney & open-front timber pigsty lean-to pens
 *   grounded on deep terrain-measured dressed-stone plinths (ZERO floating or terrain clipping!)
 * - Dedicated mud wallow pools (exact 5-float/vertex animated water), wooden feed/slop troughs,
 *   swill-boiling copper cauldron, oak barrels, nursery farrowing shed, golden straw bales & oaks
 * - Tight 3-rail split-oak hog fences & north entrance archway facing the locked village
 * - 18 Ultra-Precision Anatomically Sculpted 3D Pigs (CustomWorldMat.PIG_SKIN) featuring 14-station
 *   lofted torsos with baked breed coats & mud splashes, concave-bridge wedge heads with flat-oval
 *   rhinarium snouts & nostrils, glossy eyes with eyelids, curved leaf-shaped floppy ears, jointed
 *   legs with split cloven hooves & dewclaws, 10-segment helical curly tails, sow teats & boar tusks
 */
object WorldPigFarmBuilder {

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

    enum class PigBreed { YORKSHIRE_PINK, SADDLEBACK, SPOTTED_BOAR, PINK_PIGLET, SPOTTED_PIGLET }
    private enum class PigPose { ROOTING, FEEDING, WALLOWING, TROTTING }

    data class PigUnitMesh(
        val skinVerts: FloatArray,
        val detailVerts: FloatArray
    )

    /** Exact mud floor surface elevation matching addPigFarmMudBed() so moving pigs' hooves stay planted on the mud! */
    fun pigGroundY(worldX: Float, worldZ: Float): Float {
        val lx = worldX - WorldGeography.PIG_FARM_X
        val lz = worldZ - WorldGeography.PIG_FARM_Z
        val x0 = -16.5f; val x1 = 16.5f; val z0 = -13.5f; val z1 = 13.5f
        val ex = min(lx - x0, x1 - lx)
        val ez = min(lz - z0, z1 - lz)
        val de = min(ex, ez)
        val baseLift = if (de <= 0.01f) -0.14f
        else if (de < 1.25f) -0.14f + 0.24f * (de / 1.25f)
        else 0.10f
        val interiorFade = ((de - 0.8f) / 1.8f).coerceIn(0f, 1f)
        val mudUndulation = (sin(lx * 0.62f + lz * 0.48f) * 0.018f + cos(lx * 1.15f - lz * 0.92f) * 0.012f) * interiorFade
        val dWal = hypot((lx - 8.4f) * 0.82f, (lz - 6.2f) * 1.02f)
        val dish1 = if (dWal < 3.6f) -0.14f * (1f - (dWal / 3.6f)).pow(1.55f) else 0f
        val dPud2 = hypot((lx + 2.2f) * 0.92f, (lz - 5.4f) * 1.12f)
        val dish2 = if (dPud2 < 2.15f) -0.09f * (1f - (dPud2 / 2.15f)).pow(1.55f) else 0f
        return renderedTerrainY(worldX, worldZ) + baseLift + mudUndulation + dish1 + dish2
    }

    private class PigFarmMeshBuilder(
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
                bk.pushVert(wx(lxB, lzB), wy(yBot), wz(lxB, lzB), wnx, nyS, wnz, frac * uScale, vScale, lr * 0.78f, lg * 0.78f, lb * 0.78f)
                bk.pushVert(wx(lxT, lzT), wy(y1), wz(lxT, lzT), wnx, nyS, wnz, frac * uScale, 0f, lr, lg, lb)
            }
            for (i in 0 until segs) {
                val v0 = baseIdx + i * 2
                bk.pushTriIdx(v0, v0 + 1, v0 + 2)
                bk.pushTriIdx(v0 + 2, v0 + 1, v0 + 3)
            }
            if (capTop && rTop > 0.01f) {
                val cIdx = bk.pushVert(wx(cx, cz), wy(y1), wz(cx, cz), 0f, 1f, 0f, 0.5f, 0.5f, lr, lg, lb)
                val rimStart = bk.vertCount
                for (i in 0..segs) {
                    val a = (i.toFloat() / segs) * TWO_PI
                    val ca = cos(a); val sa = sin(a)
                    val lxT = cx + ca * rTop; val lzT = cz + sa * rTop
                    bk.pushVert(wx(lxT, lzT), wy(y1), wz(lxT, lzT), 0f, 1f, 0f, 0.5f + ca * 0.5f, 0.5f + sa * 0.5f, lr * 0.96f, lg * 0.96f, lb * 0.96f)
                }
                for (i in 0 until segs) {
                    bk.pushTriIdx(cIdx, rimStart + i + 1, rimStart + i)
                }
            }
        }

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
                val ao = 0.76f + (sa * 0.5f + 0.5f) * 0.26f
                val wnx = ca * gCos
                val wnz = -ca * gSin
                val lx0 = cx + ca * r0; val ly0 = cy + sa * r0
                val lx1 = cx + ca * r1; val ly1 = cy + sa * r1
                bk.pushVert(wx(lx0, z0), wy(ly0), wz(lx0, z0), wnx, sa, wnz, frac * 2f, 0f, lr * ao, lg * ao, lb * ao)
                bk.pushVert(wx(lx1, z1), wy(ly1), wz(lx1, z1), wnx, sa, wnz, frac * 2f, 1f, lr * ao, lg * ao, lb * ao)
            }
            for (i in 0 until segs) {
                val v0 = baseIdx + i * 2
                bk.pushTriIdx(v0, v0 + 2, v0 + 1)
                bk.pushTriIdx(v0 + 1, v0 + 2, v0 + 3)
            }
            if (capEnds) {
                val c0 = bk.pushVert(wx(cx, z0), wy(cy), wz(cx, z0), -gSin, 0f, -gCos, 0.5f, 0.5f, lr * 0.88f, lg * 0.88f, lb * 0.88f)
                val s0 = bk.vertCount
                for (i in 0..segs) {
                    val a = (i.toFloat() / segs) * TWO_PI
                    val ca = cos(a); val sa = sin(a)
                    bk.pushVert(wx(cx + ca * r0, z0), wy(cy + sa * r0), wz(cx + ca * r0, z0), -gSin, 0f, -gCos, 0.5f + ca * 0.5f, 0.5f + sa * 0.5f, lr * 0.84f, lg * 0.84f, lb * 0.84f)
                }
                for (i in 0 until segs) bk.pushTriIdx(c0, s0 + i, s0 + i + 1)

                val c1 = bk.pushVert(wx(cx, z1), wy(cy), wz(cx, z1), gSin, 0f, gCos, 0.5f, 0.5f, lr * 0.90f, lg * 0.90f, lb * 0.90f)
                val s1 = bk.vertCount
                for (i in 0..segs) {
                    val a = (i.toFloat() / segs) * TWO_PI
                    val ca = cos(a); val sa = sin(a)
                    bk.pushVert(wx(cx + ca * r1, z1), wy(cy + sa * r1), wz(cx + ca * r1, z1), gSin, 0f, gCos, 0.5f + ca * 0.5f, 0.5f + sa * 0.5f, lr * 0.86f, lg * 0.86f, lb * 0.86f)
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
                val ao = 0.72f + (sp * 0.5f + 0.5f) * 0.30f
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
                    bk.pushVert(wx(lx, lz), wy(ly), wz(lx, lz), wnx, lny, wnz, u * 2f, v * 2f + uvBoneOffsetV, lr * ao, lg * ao, lb * ao)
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
                bk.pushVert(wx(px1, pz1), wy(py1), wz(px1, pz1), wnx, lny, wnz, frac, 0f + uvBoneOffsetV, lr * ao, lg * ao, lb * ao)
            }
            for (i in 0 until segs) {
                val v0 = baseIdx + i * 2
                bk.pushTriIdx(v0, v0 + 2, v0 + 1)
                bk.pushTriIdx(v0 + 1, v0 + 2, v0 + 3)
            }
        }

        fun addGableRoof(
            wallMat: MatId, roofMat: MatId,
            cx: Float, yBot: Float, cz: Float,
            w: Float, d: Float, h: Float,
            overhang: Float = 0.40f,
            alongZ: Boolean = false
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
         * Rich Wet Churned Pigpen Mud Ground Bed (CustomWorldMat.PIG_MUD_GROUND):
         * Conforms seamlessly to renderedTerrainY() with beveled fence-tucked perimeter,
         * dished rainwater mud-wallow depressions, glistening wet dark-chocolate mud around
         * wallows/troughs/pigsty stalls, and subtle sun-warmed clay ridges near the courtyard!
         */
        fun addPigFarmMudBed(
            x0: Float, x1: Float, z0: Float, z1: Float,
            barnX: Float, barnZ: Float,
            wallowX: Float, wallowZ: Float,
            puddle2X: Float, puddle2Z: Float,
            trough1X: Float, trough1Z: Float,
            trough2X: Float, trough2Z: Float,
            gateX: Float, gateZ: Float
        ) {
            resetGroup()
            val bk = bucket(MatId.PASTURE_GROUND, CustomWorldMat.PIG_MUD_GROUND, 900)
            val subX = 28
            val subZ = 24
            val w = x1 - x0
            val d = z1 - z0
            val uRepeat = 8.4f
            val vRepeat = 7.0f

            fun edgeLift(lx: Float, lz: Float): Float {
                val ex = min(lx - x0, x1 - lx)
                val ez = min(lz - z0, z1 - lz)
                val de = min(ex, ez)
                val baseLift = if (de <= 0.01f) -0.14f
                else if (de < 1.25f) -0.14f + 0.24f * (de / 1.25f)
                else 0.10f
                // Organic subtle uneven squelchy mud ripples inside the compound
                val interiorFade = ((de - 0.8f) / 1.8f).coerceIn(0f, 1f)
                val mudUndulation = (sin(lx * 0.62f + lz * 0.48f) * 0.018f + cos(lx * 1.15f - lz * 0.92f) * 0.012f) * interiorFade
                // Gently dish the main SE mud wallow basin & secondary SW muddy puddle
                val dWal = hypot((lx - wallowX) * 0.82f, (lz - wallowZ) * 1.02f)
                val dish1 = if (dWal < 3.6f) -0.14f * (1f - (dWal / 3.6f)).pow(1.55f) else 0f
                val dPud2 = hypot((lx - puddle2X) * 0.92f, (lz - puddle2Z) * 1.12f)
                val dish2 = if (dPud2 < 2.15f) -0.09f * (1f - (dPud2 / 2.15f)).pow(1.55f) else 0f
                return baseLift + mudUndulation + dish1 + dish2
            }

            fun vertexTint(lx: Float, lz: Float): FloatArray {
                val wave = sin(lx * 0.34f + lz * 0.28f + 1.4f) * 0.5f + 0.5f
                val micro = cos(lx * 0.92f - lz * 0.81f) * 0.055f

                // Deepest saturated dark-chocolate wet mud around wallow pools, troughs & barn stalls
                val dWal = hypot((lx - wallowX) * 0.72f, (lz - wallowZ) * 0.86f)
                val wetWal = (1f - ((dWal - 1.6f) / 4.4f).coerceIn(0f, 1f)).pow(1.20f)
                val dPud2 = hypot((lx - puddle2X) * 0.85f, (lz - puddle2Z) * 1.00f)
                val wetPud2 = (1f - ((dPud2 - 0.8f) / 2.6f).coerceIn(0f, 1f)).pow(1.25f) * 0.86f
                val dTr1 = hypot((lx - trough1X) * 0.80f, (lz - trough1Z) * 0.72f)
                val dTr2 = hypot((lx - trough2X) * 0.80f, (lz - trough2Z) * 0.72f)
                val wetTrough = max(
                    (1f - ((dTr1 - 0.8f) / 2.6f).coerceIn(0f, 1f)),
                    (1f - ((dTr2 - 0.8f) / 2.6f).coerceIn(0f, 1f))
                ) * 0.72f
                val dBarnPorch = hypot((lx - barnX) * 0.56f, (lz - (barnZ + 4.2f)) * 0.78f)
                val wetPorch = (1f - ((dBarnPorch - 1.4f) / 3.4f).coerceIn(0f, 1f)) * 0.62f

                val wetness = max(max(wetWal, wetPud2), max(wetTrough, wetPorch)).coerceIn(0f, 1f)

                // Slightly drier sun-warmed packed barnyard mud near the north gate courtyard
                val dGate = hypot((lx - gateX) * 0.78f, (lz - (gateZ + 2.4f)) * 0.78f)
                val dryYard = (1f - ((dGate - 1.4f) / 4.2f).coerceIn(0f, 1f)) * 0.42f

                // Warm neutral-rich mud multiplier (lets PIG_MUD_GROUND chocolate clay texture shine!)
                var sr = 0.96f + wave * 0.12f + micro + dryYard * 0.14f
                var sg = 0.93f + wave * 0.10f + micro * 0.85f + dryYard * 0.11f
                var sb = 0.89f + wave * 0.08f + micro * 0.70f + dryYard * 0.06f

                // Darken smoothly into glistening wet dark-chocolate wallow mud
                sr = sr + (0.64f - sr) * wetness
                sg = sg + (0.60f - sg) * wetness
                sb = sb + (0.56f - sb) * wetness

                // Crisp ambient occlusion along perimeter fence & barn stone plinth
                val fenceEdge = min(min(lx - x0, x1 - lx), min(lz - z0, z1 - lz))
                val fenceAo = 0.84f + 0.16f * (fenceEdge / 1.35f).coerceIn(0f, 1f)
                val dBarn = hypot((lx - barnX) * 0.66f, (lz - barnZ) * 0.78f)
                val barnAo = 0.72f + 0.28f * ((dBarn - 3.4f) / 2.2f).coerceIn(0f, 1f)
                val ao = min(fenceAo, barnAo)

                return floatArrayOf(
                    lin((sr * ao).coerceIn(0.36f, 1.15f)),
                    lin((sg * ao).coerceIn(0.32f, 1.10f)),
                    lin((sb * ao).coerceIn(0.28f, 1.04f))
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
                    val hx = (terrainY(lx + 0.7f, lz) + edgeLift(lx + 0.7f, lz)) - (terrainY(lx - 0.7f, lz) + edgeLift(lx - 0.7f, lz))
                    val hz = (terrainY(lx, lz + 0.7f) + edgeLift(lx, lz + 0.7f)) - (terrainY(lx, lz - 0.7f) + edgeLift(lx, lz - 0.7f))
                    var nx = -hx; var ny = 1.4f; var nz = -hz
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

        /** Organic swaying 3D meadow grass, clover & wildflower X-tuft (MatId.PASTURE_GRASS). */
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

        /** Tight 3-rail split-oak hog fence hugging renderedTerrainY() so piglets stay safely penned! */
        fun addHogFenceRun(x0: Float, z0: Float, x1: Float, z1: Float, postSpacing: Float = 2.15f) {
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
                addBox(MatId.PASTURE_TIMBER, CustomWorldMat.NONE, px, py - 0.18f, pz, 0.15f, 1.06f, 0.15f, 0.88f, 0.84f, 0.78f)
                if (i < segs) {
                    val tNext = (i + 1).toFloat() / segs
                    val nx = x0 + dx * tNext
                    val nz = z0 + dz * tNext
                    val ny = terrainY(nx, nz)
                    // 3 tight hog-proof horizontal split-oak rails (low, middle, top)
                    addRod(MatId.PASTURE_TIMBER, CustomWorldMat.NONE, px, py + 0.24f, pz, nx, ny + 0.24f, nz, 0.048f, 0.048f, 5, 0.90f, 0.86f, 0.80f)
                    addRod(MatId.PASTURE_TIMBER, CustomWorldMat.NONE, px, py + 0.50f, pz, nx, ny + 0.50f, nz, 0.050f, 0.050f, 5, 0.94f, 0.90f, 0.84f)
                    addRod(MatId.PASTURE_TIMBER, CustomWorldMat.NONE, px, py + 0.76f, pz, nx, ny + 0.76f, nz, 0.054f, 0.054f, 5, 0.96f, 0.92f, 0.86f)
                }
            }
        }

        /** Sturdy weathered-oak hog feeding trough filled with golden mash/grain. */
        fun addFeedTrough(lx: Float, lz: Float, rotY: Float, len: Float = 2.65f) {
            val (tLo, tHi) = terrainRange(lx, lz, len * 0.5f, 0.65f)
            val baseY = tHi + 0.04f
            val skirt = (baseY - tLo) + 0.72f
            setGroup(lx, baseY, lz, rotY)
            // Outer oak side planks & end caps descending cleanly into terrain slope
            addBox(MatId.PASTURE_TIMBER, CustomWorldMat.NONE, 0f, -skirt, -0.34f, len, skirt + 0.44f, 0.12f, 0.74f, 0.68f, 0.60f)
            addBox(MatId.PASTURE_TIMBER, CustomWorldMat.NONE, 0f, -skirt, 0.34f, len, skirt + 0.44f, 0.12f, 0.74f, 0.68f, 0.60f)
            addBox(MatId.PASTURE_TIMBER, CustomWorldMat.NONE, -len * 0.48f, -skirt, 0f, 0.14f, skirt + 0.46f, 0.80f, 0.70f, 0.64f, 0.56f)
            addBox(MatId.PASTURE_TIMBER, CustomWorldMat.NONE, len * 0.48f, -skirt, 0f, 0.14f, skirt + 0.46f, 0.80f, 0.70f, 0.64f, 0.56f)
            // Golden grain & slop mash heaped inside the trough
            addBox(MatId.WHEAT_GOLD, CustomWorldMat.NONE, 0f, 0.18f, 0f, len - 0.24f, 0.22f, 0.56f, 0.96f, 0.88f, 0.68f)
            resetGroup()
        }

        /** Smoothstep helper for anatomical pig coat patterns & organic mud caking. */
        private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
            val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
            return t * t * (3f - 2f * t)
        }

        /**
         * Evaluates realistic per-vertex pig coat pigmentation + organic mud spatter directly on
         * the continuous lofted pig mesh (ZERO bulky protruding spot blobs!).
         */
        private fun evalPigCoatRgb(
            breed: PigBreed,
            zNorm: Float, // -1 = rump, 0 = mid-belly, +1 = neck/head
            xSide: Float, // -1 = left, +1 = right
            yUp: Float,   // -1 = underside, +1 = dorsal spine
            inMud: Boolean,
            isWallowing: Boolean,
            mudHint: Float = 0f
        ): FloatArray {
            // Base warm realistic porcine skin tones (multiplied with ivory-peach PIG_SKIN texture)
            var cr: Float
            var cg: Float
            var cb: Float
            when (breed) {
                PigBreed.YORKSHIRE_PINK -> {
                    // Warm creamy rosy-pink back transitioning to soft flush-pink belly & flanks
                    val flush = smoothstep(-0.2f, 0.7f, -yUp)
                    cr = 0.99f
                    cg = 0.79f - flush * 0.08f
                    cb = 0.76f - flush * 0.07f
                }
                PigBreed.PINK_PIGLET -> {
                    // Delicate translucent baby-piglet rosy pink
                    cr = 1.00f
                    cg = 0.76f - smoothstep(-0.1f, 0.7f, -yUp) * 0.06f
                    cb = 0.75f - smoothstep(-0.1f, 0.7f, -yUp) * 0.05f
                }
                PigBreed.SADDLEBACK -> {
                    // Authentic Wessex/Hampshire Saddleback: charcoal-black rump & front, crisp pale cream-pink belt across mid-chest!
                    val beltEdge = 0.08f * sin(yUp * 3.1f + xSide * 2.4f)
                    val inBelt = smoothstep(-0.24f + beltEdge, -0.10f + beltEdge, zNorm) *
                        (1f - smoothstep(0.32f + beltEdge, 0.46f + beltEdge, zNorm))
                    val dkR = 0.21f; val dkG = 0.20f; val dkB = 0.21f
                    val ltR = 0.98f; val ltG = 0.84f; val ltB = 0.80f
                    cr = dkR + (ltR - dkR) * inBelt
                    cg = dkG + (ltG - dkG) * inBelt
                    cb = dkB + (ltB - dkB) * inBelt
                }
                PigBreed.SPOTTED_BOAR -> {
                    // Sandy-rosy heritage boar with natural organic charcoal-brown Berkshire/Gloucestershire patches
                    val baseR = 0.94f; val baseG = 0.77f; val baseB = 0.70f
                    val dkR = 0.24f; val dkG = 0.21f; val dkB = 0.20f
                    val p1 = 1f - smoothstep(0.24f, 0.42f, hypot(zNorm - 0.14f, (xSide - 0.62f) * 0.75f) + (yUp - 0.22f) * (yUp - 0.22f) * 0.35f)
                    val p2 = 1f - smoothstep(0.22f, 0.40f, hypot(zNorm + 0.38f, (xSide + 0.56f) * 0.78f) + (yUp - 0.15f) * (yUp - 0.15f) * 0.35f)
                    val p3 = 1f - smoothstep(0.18f, 0.34f, hypot(zNorm + 0.62f, xSide * 0.55f) + (yUp - 0.40f) * (yUp - 0.40f) * 0.40f)
                    val spot = max(max(p1, p2), p3).coerceIn(0f, 1f)
                    cr = baseR + (dkR - baseR) * spot
                    cg = baseG + (dkG - baseG) * spot
                    cb = baseB + (dkB - baseB) * spot
                }
                PigBreed.SPOTTED_PIGLET -> {
                    // Rosy piglet with cute charcoal saddle & rump spots
                    val baseR = 0.99f; val baseG = 0.77f; val baseB = 0.74f
                    val dkR = 0.23f; val dkG = 0.21f; val dkB = 0.21f
                    val p1 = 1f - smoothstep(0.22f, 0.36f, hypot(zNorm + 0.18f, (xSide - 0.45f) * 0.80f))
                    val p2 = 1f - smoothstep(0.18f, 0.32f, hypot(zNorm - 0.38f, (xSide + 0.52f) * 0.80f))
                    val spot = max(p1, p2).coerceIn(0f, 1f)
                    cr = baseR + (dkR - baseR) * spot
                    cg = baseG + (dkG - baseG) * spot
                    cb = baseB + (dkB - baseB) * spot
                }
            }

            // Realistic wet dark-chocolate mud caking on wallowing bellies & subtle mud spatter on all pen pigs!
            val mudWave = sin(zNorm * 6.5f + xSide * 4.8f) * 0.12f
            val mudAmt = when {
                inMud && isWallowing -> smoothstep(0.28f + mudWave, -0.42f + mudWave, yUp) * 0.88f
                isWallowing -> smoothstep(-0.15f + mudWave, -0.78f + mudWave, yUp) * 0.52f
                else -> max(smoothstep(-0.48f + mudWave, -0.92f + mudWave, yUp) * 0.42f, mudHint)
            }.coerceIn(0f, 0.90f)

            if (mudAmt > 0.005f) {
                cr = cr + (0.37f - cr) * mudAmt
                cg = cg + (0.27f - cg) * mudAmt
                cb = cb + (0.20f - cb) * mudAmt
            }
            return floatArrayOf(cr, cg, cb)
        }

        /**
         * Curved Multi-Panel Leaf-Shaped Pig Ear (sweeps forward-and-outward over the brow with
         * rosy inner concavity, pale outer dermal surface & natural drooping tip!).
         */
        private fun addPigEar(
            side: Float, // -1f = left, +1f = right
            baseX: Float, baseY: Float, baseZ: Float,
            headPitchCos: Float, headPitchSin: Float,
            headPivotY: Float, headPivotZ: Float,
            sc: Float,
            isFloppy: Boolean,
            outerR: Float, outerG: Float, outerB: Float,
            innerR: Float, innerG: Float, innerB: Float
        ) {
            fun hpY(ly: Float, lz: Float) = headPivotY + (ly - headPivotY) * headPitchCos - (lz - headPivotZ) * headPitchSin
            fun hpZ(ly: Float, lz: Float) = headPivotZ + (ly - headPivotY) * headPitchSin + (lz - headPivotZ) * headPitchCos

            // 4 longitudinal stations along the leaf blade (root -> wide mid-ear -> curved tip)
            val earLen = (if (isFloppy) 0.215f else 0.175f) * sc
            val maxW = (if (isFloppy) 0.088f else 0.072f) * sc
            val ts = floatArrayOf(0.0f, 0.34f, 0.70f, 1.0f)
            val widths = floatArrayOf(0.55f, 1.00f, 0.76f, 0.14f)
            val thicks = floatArrayOf(0.017f * sc, 0.014f * sc, 0.010f * sc, 0.005f * sc)

            val outerTop = Array(4) { FloatArray(3) }
            val outerBot = Array(4) { FloatArray(3) }
            val innerTop = Array(4) { FloatArray(3) }
            val innerBot = Array(4) { FloatArray(3) }

            for (i in 0 until 4) {
                val t = ts[i]
                // Sweep outward, forward over eyes, rising first then curving forward/downward at the tip
                val outD = (0.015f + t * (if (isFloppy) 0.135f else 0.110f)) * sc
                val fwdD = t * earLen * (if (isFloppy) 0.88f else 0.62f)
                val upD = if (isFloppy) {
                    (sin(t * 2.25f) * 0.068f - t * t * 0.055f) * sc
                } else {
                    (t * 0.125f - t * t * 0.025f) * sc
                }
                val cx = baseX + side * outD
                val cy = baseY + upD
                val cz = baseZ + fwdD
                val hw = maxW * widths[i] * 0.5f
                val th = thicks[i]

                // Slight cup curve across ear width so inner ear looks naturally concave
                val cupX = -side * th * 0.70f
                val cupY = -th * 0.75f

                outerTop[i] = floatArrayOf(cx + side * hw * 0.22f, cy + hw * 0.88f, cz - hw * 0.32f)
                outerBot[i] = floatArrayOf(cx - side * hw * 0.18f, cy - hw * 0.78f, cz + hw * 0.36f)
                innerTop[i] = floatArrayOf(outerTop[i][0] + cupX, outerTop[i][1] + cupY, outerTop[i][2] + th * 0.45f)
                innerBot[i] = floatArrayOf(outerBot[i][0] + cupX, outerBot[i][1] + cupY, outerBot[i][2] + th * 0.45f)

                // Apply head pitch transform
                for (pt in arrayOf(outerTop[i], outerBot[i], innerTop[i], innerBot[i])) {
                    val py = hpY(pt[1], pt[2])
                    val pz = hpZ(pt[1], pt[2])
                    pt[1] = py; pt[2] = pz
                }
            }

            val skinMat = MatId.CANVAS_COLOR
            val skinCustom = CustomWorldMat.PIG_SKIN
            for (i in 0 until 3) {
                val u0 = i / 3f; val u1 = (i + 1) / 3f
                val a0 = outerTop[i]; val b0 = outerBot[i]; val b1 = outerBot[i + 1]; val a1 = outerTop[i + 1]
                val c0 = innerTop[i]; val d0 = innerBot[i]; val d1 = innerBot[i + 1]; val c1 = innerTop[i + 1]
                if (side > 0f) {
                    // Outer dorsal ear face
                    addQuad(skinMat, skinCustom, a0[0], a0[1], a0[2], u0, 0f, a1[0], a1[1], a1[2], u1, 0f, b1[0], b1[1], b1[2], u1, 1f, b0[0], b0[1], b0[2], u0, 1f, outerR, outerG, outerB, 0.96f, 0.98f, 0.88f, 0.86f)
                    // Rosy inner concave ear face
                    addQuad(skinMat, skinCustom, c0[0], c0[1], c0[2], u0, 0f, d0[0], d0[1], d0[2], u0, 1f, d1[0], d1[1], d1[2], u1, 1f, c1[0], c1[1], c1[2], u1, 0f, innerR, innerG, innerB, 0.82f, 0.86f, 0.96f, 0.92f)
                    // Top & bottom rim thickness
                    addQuad(skinMat, skinCustom, a0[0], a0[1], a0[2], u0, 0f, c0[0], c0[1], c0[2], u0, 0.2f, c1[0], c1[1], c1[2], u1, 0.2f, a1[0], a1[1], a1[2], u1, 0f, outerR, outerG, outerB)
                    addQuad(skinMat, skinCustom, b0[0], b0[1], b0[2], u0, 0f, b1[0], b1[1], b1[2], u1, 0f, d1[0], d1[1], d1[2], u1, 0.2f, d0[0], d0[1], d0[2], u0, 0.2f, outerR, outerG, outerB)
                } else {
                    addQuad(skinMat, skinCustom, a0[0], a0[1], a0[2], u0, 0f, b0[0], b0[1], b0[2], u0, 1f, b1[0], b1[1], b1[2], u1, 1f, a1[0], a1[1], a1[2], u1, 0f, outerR, outerG, outerB, 0.96f, 0.86f, 0.88f, 0.98f)
                    addQuad(skinMat, skinCustom, c0[0], c0[1], c0[2], u0, 0f, c1[0], c1[1], c1[2], u1, 0f, d1[0], d1[1], d1[2], u1, 1f, d0[0], d0[1], d0[2], u0, 1f, innerR, innerG, innerB, 0.82f, 0.92f, 0.96f, 0.86f)
                    addQuad(skinMat, skinCustom, a0[0], a0[1], a0[2], u0, 0f, a1[0], a1[1], a1[2], u1, 0f, c1[0], c1[1], c1[2], u1, 0.2f, c0[0], c0[1], c0[2], u0, 0.2f, outerR, outerG, outerB)
                    addQuad(skinMat, skinCustom, b0[0], b0[1], b0[2], u0, 0f, d0[0], d0[1], d0[2], u0, 0.2f, d1[0], d1[1], d1[2], u1, 0.2f, b1[0], b1[1], b1[2], u1, 0f, outerR, outerG, outerB)
                }
            }
        }

        /**
         * Anatomically Jointed Pig Leg: muscular upper shoulder/ham -> distinct knee/hock bend ->
         * slender mud-spattered pastern -> split cloven keratin hooves (2 distinct toes + rear dewclaws)!
         */
        private fun addJointedPigLeg(
            xHip: Float, yHip: Float, zHip: Float,
            isFront: Boolean,
            strideZ: Float,
            sc: Float,
            upperR: Float, upperG: Float, upperB: Float,
            lowerMudFactor: Float
        ) {
            val skinMat = MatId.CANVAS_COLOR
            val skinCustom = CustomWorldMat.PIG_SKIN

            // Joint positions: front knee bends slightly forward; rear hock bends distinctively backward!
            val kneeY = yHip * 0.56f
            val kneeZ = zHip + strideZ * 0.45f + (if (isFront) 0.022f else -0.055f) * sc
            val fetlockY = 0.088f * sc
            val fetlockZ = zHip + strideZ + (if (isFront) 0.015f else -0.015f) * sc
            val hoofY = -0.025f
            val hoofZ = fetlockZ + 0.028f * sc

            // Mud-spattered lower pastern color
            val pasR = upperR + (0.39f - upperR) * lowerMudFactor
            val pasG = upperG + (0.29f - upperG) * lowerMudFactor
            val pasB = upperB + (0.21f - upperB) * lowerMudFactor

            // 1. Muscular upper ham / shoulder -> knee/hock
            addRod(
                skinMat, skinCustom,
                xHip, yHip, zHip,
                xHip, kneeY, kneeZ,
                (if (isFront) 0.082f else 0.092f) * sc, 0.054f * sc,
                8, upperR, upperG, upperB
            )
            // Smooth rounded knee/hock cap
            addEllipsoid(skinMat, skinCustom, xHip, kneeY, kneeZ, 0.054f * sc, 0.052f * sc, 0.056f * sc, 4, 6, upperR * 0.96f, upperG * 0.95f, upperB * 0.94f)
            // 2. Slender cannon / pastern bone -> fetlock
            addRod(
                skinMat, skinCustom,
                xHip, kneeY, kneeZ,
                xHip, fetlockY, fetlockZ,
                0.050f * sc, 0.038f * sc,
                7, pasR, pasG, pasB
            )
            // 3. Split Cloven Keratin Hoof (2 distinct dark pointed toes + 2 rear dewclaws!)
            val hoofR = 0.24f; val hoofG = 0.22f; val hoofB = 0.21f
            for (toeSide in floatArrayOf(-1f, 1f)) {
                val tx0 = xHip + toeSide * 0.017f * sc
                val tx1 = xHip + toeSide * 0.020f * sc
                addRod(
                    MatId.ROOF_SLATE, CustomWorldMat.NONE,
                    tx0, fetlockY + 0.008f * sc, fetlockZ,
                    tx1, hoofY, hoofZ,
                    0.023f * sc, 0.020f * sc,
                    6, hoofR, hoofG, hoofB
                )
                // Tiny rear dewclaw projecting behind the fetlock
                addRod(
                    MatId.ROOF_SLATE, CustomWorldMat.NONE,
                    xHip + toeSide * 0.022f * sc, fetlockY + 0.015f * sc, fetlockZ - 0.010f * sc,
                    xHip + toeSide * 0.026f * sc, fetlockY - 0.022f * sc, fetlockZ - 0.044f * sc,
                    0.013f * sc, 0.008f * sc,
                    5, hoofR * 1.05f, hoofG * 1.05f, hoofB * 1.05f
                )
            }
        }

        /**
         * ULTRA-PRECISION REALISTIC 3D PIG / SOW / BOAR / PIGLET
         * - 14-station x 18-segment continuous anatomically contoured torso loft (arched spine,
         *   muscular shoulder hump, sagging rounded belly, plump hams & thick neck) with smooth
         *   per-vertex Yorkshire/Saddleback/Berkshire coat patterns & realistic mud caking
         * - 10-station x 16-segment pitched wedge head with authentic concave nasal bridge,
         *   heavy jowls, beveled flat-oval pink rhinarium snout disk, 2 recessed nostrils & lower jaw
         * - Expressive glossy dark eyes framed by pink eyelids + curved leaf-shaped floppy ears
         * - Anatomically jointed 4 legs with split cloven hooves & dewclaws + 10-segment helical curly tail
         * - Authentic gender/breed details: adult sow teats & Spotted Boar ivory lower tusks + dorsal ridge!
         */
        fun addSculptedPig(lx: Float, lz: Float, yaw: Float, breed: PigBreed, pose: PigPose, inMud: Boolean = false) {
            val gy = terrainY(lx, lz) + (if (inMud) -0.02f else 0.08f)
            setGroup(lx, gy, lz, yaw)

            val isPiglet = (breed == PigBreed.PINK_PIGLET || breed == PigBreed.SPOTTED_PIGLET)
            val isBoar = (breed == PigBreed.SPOTTED_BOAR)
            val sc = when {
                isBoar -> 1.18f
                isPiglet -> 0.56f
                else -> 1.00f
            }
            val headSc = if (isPiglet) sc * 1.16f else sc
            val isWallowing = (pose == PigPose.WALLOWING)
            val skinMat = MatId.CANVAS_COLOR
            val skinCustom = CustomWorldMat.PIG_SKIN

            val bellyBaseY = (if (isWallowing) 0.25f else 0.48f) * sc

            // -----------------------------------------------------------------
            // 1. 14-STATION x 18-SEGMENT CONTINUOUS ANATOMICAL PIG TORSO LOFT
            //    Each station: (z, yCenter, halfWidth, topRise, botDrop, zNorm)
            // -----------------------------------------------------------------
            val stations = arrayOf(
                floatArrayOf(-0.56f * sc, bellyBaseY + 0.05f * sc, 0.025f * sc, 0.025f * sc, 0.025f * sc, -1.00f), // Tail dock cap
                floatArrayOf(-0.52f * sc, bellyBaseY + 0.05f * sc, 0.145f * sc, 0.125f * sc, 0.135f * sc, -0.90f), // Rear rump round
                floatArrayOf(-0.44f * sc, bellyBaseY + 0.04f * sc, 0.245f * sc, 0.205f * sc, 0.225f * sc, -0.74f), // Upper hams
                floatArrayOf(-0.34f * sc, bellyBaseY + 0.03f * sc, 0.292f * sc, 0.248f * sc, 0.275f * sc, -0.54f), // Peak muscular hams
                floatArrayOf(-0.22f * sc, bellyBaseY + 0.02f * sc, 0.298f * sc, 0.262f * sc, 0.298f * sc, -0.32f), // Flank / loin arch
                floatArrayOf(-0.08f * sc, bellyBaseY + 0.01f * sc, 0.308f * sc, 0.268f * sc, 0.324f * sc, -0.08f), // Deep rounded sagging belly
                floatArrayOf(0.06f * sc,  bellyBaseY + 0.01f * sc, 0.304f * sc, 0.272f * sc, 0.322f * sc,  0.14f), // Mid ribcage
                floatArrayOf(0.20f * sc,  bellyBaseY + 0.03f * sc, 0.296f * sc, 0.280f * sc, 0.296f * sc,  0.38f), // Muscular withers / shoulder hump
                floatArrayOf(0.32f * sc,  bellyBaseY + 0.03f * sc, 0.276f * sc, 0.260f * sc, 0.264f * sc,  0.60f), // Front chest / brisket
                floatArrayOf(0.42f * sc,  bellyBaseY + 0.02f * sc, 0.236f * sc, 0.215f * sc, 0.220f * sc,  0.80f), // Thick jowly pig neck
                floatArrayOf(0.49f * sc,  bellyBaseY + 0.01f * sc, 0.190f * sc, 0.175f * sc, 0.180f * sc,  0.94f), // Neck-head collar
                floatArrayOf(0.53f * sc,  bellyBaseY + 0.01f * sc, 0.035f * sc, 0.035f * sc, 0.035f * sc,  1.00f)  // Interior seal cap
            )
            val segs = 18
            val bkTorso = bucket(skinMat, skinCustom, stations.size * (segs + 1))
            val torsoBaseIdx = bkTorso.vertCount
            for (si in stations.indices) {
                val st = stations[si]
                val sz = st[0]; val cy = st[1]; val rx = st[2]; val rTop = st[3]; val rBot = st[4]; val zN = st[5]
                val vCoord = (si.toFloat() / (stations.size - 1)) * 2.2f
                for (i in 0..segs) {
                    val frac = i.toFloat() / segs
                    val ang = frac * TWO_PI
                    val ca = cos(ang) // X side
                    val sa = sin(ang) // Y up/down
                    // True porcine cross-section: rounded dorsal arch, full mid-sides, slightly flattened heavy belly
                    val ry = if (sa >= 0f) rTop else rBot
                    val spinePinch = if (sa > 0.45f) 1f - 0.08f * ((sa - 0.45f) / 0.55f) else 1f
                    val bellyFull = if (sa < -0.25f) 1f + 0.06f * ((-sa - 0.25f) / 0.75f) else 1f
                    val lxP = ca * rx * spinePinch * bellyFull
                    val lyP = cy + sa * ry

                    // Smooth analytical outward normal
                    var lnx = ca / rx.coerceAtLeast(0.02f)
                    var lny = sa / ry.coerceAtLeast(0.02f)
                    var lnz = if (si == 0) -1.4f else if (si == stations.lastIndex) 1.4f else {
                        val prev = stations[(si - 1).coerceAtLeast(0)]
                        val next = stations[(si + 1).coerceAtMost(stations.lastIndex)]
                        val dRad = ((next[2] - prev[2]) * 0.5f) / ((next[0] - prev[0]).coerceAtLeast(0.02f))
                        -dRad * 0.75f
                    }
                    val nLen = sqrt(lnx * lnx + lny * lny + lnz * lnz).coerceAtLeast(1e-4f)
                    lnx /= nLen; lny /= nLen; lnz /= nLen
                    val wnx = lnx * gCos + lnz * gSin
                    val wnz = -lnx * gSin + lnz * gCos

                    val rgb = evalPigCoatRgb(breed, zN, ca, sa, inMud, isWallowing)
                    val ao = 0.74f + (sa * 0.5f + 0.5f) * 0.28f
                    bkTorso.pushVert(
                        wx(lxP, sz), wy(lyP), wz(lxP, sz),
                        wnx, lny, wnz,
                        frac * 2.0f, vCoord,
                        lin(rgb[0]) * ao, lin(rgb[1]) * ao, lin(rgb[2]) * ao
                    )
                }
            }
            val stride = segs + 1
            for (si in 0 until stations.lastIndex) {
                for (i in 0 until segs) {
                    val v0 = torsoBaseIdx + si * stride + i
                    val v1 = v0 + 1
                    val v2 = v0 + stride
                    val v3 = v2 + 1
                    bkTorso.pushTriIdx(v0, v1, v2)
                    bkTorso.pushTriIdx(v1, v3, v2)
                }
            }

            // Subtle double row of small pink teats under adult standing sows
            if (!isWallowing && !isPiglet && !isBoar) {
                for (tz in floatArrayOf(-0.22f, -0.09f, 0.04f, 0.16f)) {
                    for (tx in floatArrayOf(-0.078f, 0.078f)) {
                        addEllipsoid(skinMat, skinCustom, tx * sc, bellyBaseY - 0.305f * sc, tz * sc, 0.017f * sc, 0.020f * sc, 0.017f * sc, 3, 5, 0.94f, 0.63f, 0.63f)
                    }
                }
            }
            // Coarse bristled dorsal ridge along neck & shoulders on the big Spotted Boar!
            if (isBoar) {
                for (bi in 0 until 7) {
                    val bz = (-0.10f + bi * 0.092f) * sc
                    val by = bellyBaseY + (0.285f + sin(bi * 0.45f) * 0.018f) * sc
                    addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0f, by, bz, 0.032f * sc, 0.048f * sc, 0.072f * sc, 0.24f, 0.21f, 0.19f)
                }
            }

            // -----------------------------------------------------------------
            // 2. 10-STATION x 16-SEGMENT SCULPTED WEDGE HEAD & RHINARIUM SNOUT
            //    Authentic concave dished nasal bridge, heavy cheeks/jowls, flat-oval
            //    upturned pink snout disk, recessed nostrils, lower jaw & glossy eyes!
            // -----------------------------------------------------------------
            val headPivotY = bellyBaseY + (when (pose) {
                PigPose.ROOTING -> -0.02f
                PigPose.FEEDING -> 0.01f
                PigPose.WALLOWING -> 0.02f
                PigPose.TROTTING -> 0.05f
            }) * sc
            val headPivotZ = 0.43f * sc
            val headPitch = when (pose) {
                PigPose.ROOTING -> 0.62f    // Nose dipped right down rooting in the damp mud!
                PigPose.FEEDING -> 0.32f    // Dipping snout into oak slop trough
                PigPose.WALLOWING -> 0.12f  // Relaxed resting head
                PigPose.TROTTING -> 0.05f   // Alert forward snout
            }
            val pCos = cos(headPitch)
            val pSin = sin(headPitch)
            fun hpY(ly: Float, lz: Float) = headPivotY + (ly - headPivotY) * pCos - (lz - headPivotZ) * pSin
            fun hpZ(ly: Float, lz: Float) = headPivotZ + (ly - headPivotY) * pSin + (lz - headPivotZ) * pCos

            // Head stations along local forward axis (zOff from headPivotZ, yOff, halfW, topH, botH, snoutBlend)
            // Notice the concave dished nasal bridge from station 2 (high brow) -> station 4 (dished bridge) -> station 7 (flat-oval rhinarium disk)!
            val headSt = arrayOf(
                floatArrayOf(-0.04f * headSc,  0.00f * headSc, 0.185f * headSc, 0.172f * headSc, 0.182f * headSc, 0.00f), // Back skull / neck blend
                floatArrayOf(0.06f * headSc,   0.01f * headSc, 0.202f * headSc, 0.192f * headSc, 0.198f * headSc, 0.00f), // Broad jowls & ear crown
                floatArrayOf(0.15f * headSc,   0.00f * headSc, 0.188f * headSc, 0.175f * headSc, 0.186f * headSc, 0.05f), // Forehead & cheek bulge
                floatArrayOf(0.23f * headSc,  -0.02f * headSc, 0.146f * headSc, 0.122f * headSc, 0.142f * headSc, 0.18f), // Concave dished nasal bridge (eye plane)
                floatArrayOf(0.31f * headSc,  -0.045f * headSc, 0.114f * headSc, 0.088f * headSc, 0.098f * headSc, 0.45f), // Mid tapered snout
                floatArrayOf(0.385f * headSc, -0.048f * headSc, 0.096f * headSc, 0.078f * headSc, 0.076f * headSc, 0.78f), // Pre-rhinarium snout barrel
                floatArrayOf(0.435f * headSc, -0.042f * headSc, 0.104f * headSc, 0.086f * headSc, 0.078f * headSc, 0.96f), // Raised fleshy rhinarium lip rim!
                floatArrayOf(0.458f * headSc, -0.040f * headSc, 0.096f * headSc, 0.079f * headSc, 0.070f * headSc, 1.00f), // Outer flat-oval snout face rim
                floatArrayOf(0.454f * headSc, -0.040f * headSc, 0.024f * headSc, 0.020f * headSc, 0.018f * headSc, 1.00f)  // Slightly recessed snout disk center
            )
            val hSegs = 16
            val bkHead = bucket(skinMat, skinCustom, headSt.size * (hSegs + 1))
            val headBaseIdx = bkHead.vertCount
            val snR = 0.99f; val snG = 0.62f; val snB = 0.64f
            for (si in headSt.indices) {
                val st = headSt[si]
                val hzLocal = headPivotZ + st[0]
                val hyCenter = headPivotY + st[1]
                val rx = st[2]; val rTop = st[3]; val rBot = st[4]; val snBlend = st[5]
                val vCoord = (si.toFloat() / (headSt.size - 1)) * 1.4f
                for (i in 0..hSegs) {
                    val frac = i.toFloat() / hSegs
                    val ang = frac * TWO_PI
                    val ca = cos(ang); val sa = sin(ang)
                    val ry = if (sa >= 0f) rTop else rBot
                    // Jowl fullness on lower cheeks (stations 1-2) and slightly flatter top of snout
                    val jowlBoost = if (si in 1..2 && sa < -0.1f) 1.08f else 1.0f
                    val lxP = ca * rx * jowlBoost
                    val lyRaw = hyCenter + sa * ry
                    val pyP = hpY(lyRaw, hzLocal)
                    val pzP = hpZ(lyRaw, hzLocal)

                    var lnx = ca
                    var lnyRaw = sa
                    var lnzRaw = if (si >= headSt.lastIndex - 1) 1.6f else if (si == 0) -0.8f else 0.18f
                    val lny = lnyRaw * pCos - lnzRaw * pSin
                    val lnz = lnyRaw * pSin + lnzRaw * pCos
                    val nLen = sqrt(lnx * lnx + lny * lny + lnz * lnz).coerceAtLeast(1e-4f)
                    lnx /= nLen; val nyF = lny / nLen; val nzF = lnz / nLen
                    val wnx = lnx * gCos + nzF * gSin
                    val wnz = -lnx * gSin + nzF * gCos

                    // Head coat blends smoothly into rosy wet pink rhinarium snout (with muddy snout tip when rooting!)
                    val coat = evalPigCoatRgb(breed, 0.92f, ca, sa, inMud, isWallowing)
                    var rC = coat[0] + (snR - coat[0]) * snBlend
                    var gC = coat[1] + (snG - coat[1]) * snBlend
                    var bC = coat[2] + (snB - coat[2]) * snBlend
                    if ((pose == PigPose.ROOTING || inMud) && snBlend > 0.65f) {
                        val mudNose = (snBlend - 0.65f) * 1.45f
                        rC = rC + (0.42f - rC) * mudNose.coerceIn(0f, 0.58f)
                        gC = gC + (0.31f - gC) * mudNose.coerceIn(0f, 0.58f)
                        bC = bC + (0.24f - bC) * mudNose.coerceIn(0f, 0.58f)
                    }
                    val ao = 0.78f + (sa * 0.5f + 0.5f) * 0.24f
                    bkHead.pushVert(
                        wx(lxP, pzP), wy(pyP), wz(lxP, pzP),
                        wnx, nyF, wnz,
                        frac * 1.5f, vCoord,
                        lin(rC) * ao, lin(gC) * ao, lin(bC) * ao
                    )
                }
            }
            val hStride = hSegs + 1
            for (si in 0 until headSt.lastIndex) {
                for (i in 0 until hSegs) {
                    val v0 = headBaseIdx + si * hStride + i
                    val v1 = v0 + 1
                    val v2 = v0 + hStride
                    val v3 = v2 + 1
                    bkHead.pushTriIdx(v0, v1, v2)
                    bkHead.pushTriIdx(v1, v3, v2)
                }
            }

            // Distinct Lower Jaw / Chin tucked under the snout (gives authentic porcine profile!)
            val jawY = hpY(headPivotY - 0.118f * headSc, headPivotZ + 0.245f * headSc)
            val jawZ = hpZ(headPivotY - 0.118f * headSc, headPivotZ + 0.245f * headSc)
            val jawCoat = evalPigCoatRgb(breed, 0.90f, 0f, -0.8f, inMud, isWallowing)
            addEllipsoid(skinMat, skinCustom, 0f, jawY, jawZ, 0.088f * headSc, 0.056f * headSc, 0.132f * headSc, 4, 7, jawCoat[0], jawCoat[1], jawCoat[2])

            // 2 Recessed Dark Oval Nostrils on the flat pink rhinarium snout disk!
            for (ns in floatArrayOf(-1f, 1f)) {
                val nRawY = headPivotY - 0.036f * headSc
                val nRawZ = headPivotZ + 0.456f * headSc
                val ny = hpY(nRawY, nRawZ)
                val nz = hpZ(nRawY, nRawZ)
                // Raised nostril rim + deep dark oval nostril cavity
                addEllipsoid(MatId.ROOF_SLATE, CustomWorldMat.NONE, ns * 0.036f * headSc, ny, nz, 0.020f * headSc, 0.025f * headSc, 0.015f * headSc, 4, 6, 0.16f, 0.10f, 0.11f)
            }

            // Expressive Lifelike Pig Eyes (soft pink eyelid cushions + glossy dark espresso eyeballs + bright catchlight!)
            for (es in floatArrayOf(-1f, 1f)) {
                val eRawY = headPivotY + 0.052f * headSc
                val eRawZ = headPivotZ + 0.215f * headSc
                val ey = hpY(eRawY, eRawZ)
                val ez = hpZ(eRawY, eRawZ)
                val ex = es * 0.142f * headSc
                // Soft rosy eyelid ring
                addEllipsoid(skinMat, skinCustom, ex, ey, ez, 0.030f * headSc, 0.028f * headSc, 0.032f * headSc, 4, 6, snR * 0.94f, snG * 1.04f, snB * 1.04f)
                // Glossy dark espresso-black pupil/eyeball
                addEllipsoid(MatId.ROOF_SLATE, CustomWorldMat.NONE, ex + es * 0.012f * headSc, ey, ez + 0.008f * headSc, 0.021f * headSc, 0.021f * headSc, 0.021f * headSc, 4, 6, 0.08f, 0.07f, 0.08f)
                // Crisp subtle white catchlight dot on upper-front eye
                addEllipsoid(MatId.CANVAS_COLOR, CustomWorldMat.NONE, ex + es * 0.024f * headSc, ey + 0.008f * headSc, ez + 0.017f * headSc, 0.006f * headSc, 0.006f * headSc, 0.006f * headSc, 3, 5, 0.98f, 0.98f, 1.00f)
            }

            // Small curved ivory lower tusks on the big Spotted Boar!
            if (isBoar) {
                for (ts in floatArrayOf(-1f, 1f)) {
                    val t0Y = hpY(headPivotY - 0.102f * headSc, headPivotZ + 0.305f * headSc)
                    val t0Z = hpZ(headPivotY - 0.102f * headSc, headPivotZ + 0.305f * headSc)
                    val t1Y = hpY(headPivotY - 0.035f * headSc, headPivotZ + 0.345f * headSc)
                    val t1Z = hpZ(headPivotY - 0.035f * headSc, headPivotZ + 0.345f * headSc)
                    addRod(MatId.STONE_LIGHT, CustomWorldMat.NONE, ts * 0.078f * headSc, t0Y, t0Z, ts * 0.118f * headSc, t1Y, t1Z, 0.016f * headSc, 0.005f * headSc, 5, 0.96f, 0.93f, 0.84f)
                }
            }

            // Sculpted Curved Leaf-Shaped Pig Ears (floppy forward over brow on sows, perkier on piglets/boar!)
            val earOuter = evalPigCoatRgb(breed, 0.94f, 0.7f, 0.85f, inMud = false, isWallowing = false)
            val isFloppy = !isPiglet && !isBoar
            for (side in floatArrayOf(-1f, 1f)) {
                addPigEar(
                    side = side,
                    baseX = side * 0.118f * headSc,
                    baseY = headPivotY + 0.158f * headSc,
                    baseZ = headPivotZ + 0.075f * headSc,
                    headPitchCos = pCos,
                    headPitchSin = pSin,
                    headPivotY = headPivotY,
                    headPivotZ = headPivotZ,
                    sc = headSc,
                    isFloppy = isFloppy,
                    outerR = earOuter[0], outerG = earOuter[1], outerB = earOuter[2],
                    innerR = snR * 0.96f, innerG = snG * 1.04f, innerB = snB * 1.04f
                )
            }

            // -----------------------------------------------------------------
            // 3. ANATOMICALLY JOINTED 4 LEGS WITH SPLIT CLOVEN HOOVES & DEWCLAWS
            // -----------------------------------------------------------------
            val frontLegCoat = evalPigCoatRgb(breed, 0.34f, 0.5f, -0.35f, inMud, isWallowing)
            val rearLegCoat = evalPigCoatRgb(breed, -0.52f, 0.5f, -0.35f, inMud, isWallowing)
            val lowerMud = if (inMud) 0.85f else 0.52f

            if (!isWallowing) {
                val stride = if (pose == PigPose.TROTTING) 0.095f * sc else 0.018f * sc
                // Front Left & Right legs
                addJointedPigLeg(-0.152f * sc, bellyBaseY - 0.06f * sc,  0.29f * sc, isFront = true,  strideZ =  stride, sc = sc, upperR = frontLegCoat[0], upperG = frontLegCoat[1], upperB = frontLegCoat[2], lowerMudFactor = lowerMud)
                addJointedPigLeg( 0.152f * sc, bellyBaseY - 0.06f * sc,  0.29f * sc, isFront = true,  strideZ = -stride, sc = sc, upperR = frontLegCoat[0], upperG = frontLegCoat[1], upperB = frontLegCoat[2], lowerMudFactor = lowerMud)
                // Rear Left & Right legs
                addJointedPigLeg(-0.158f * sc, bellyBaseY - 0.05f * sc, -0.31f * sc, isFront = false, strideZ = -stride, sc = sc, upperR = rearLegCoat[0],  upperG = rearLegCoat[1],  upperB = rearLegCoat[2],  lowerMudFactor = lowerMud)
                addJointedPigLeg( 0.158f * sc, bellyBaseY - 0.05f * sc, -0.31f * sc, isFront = false, strideZ =  stride, sc = sc, upperR = rearLegCoat[0],  upperG = rearLegCoat[1],  upperB = rearLegCoat[2],  lowerMudFactor = lowerMud)
            } else {
                // Cozy folded legs tucked beside the muddy wallowing belly + visible cloven hooves!
                for (side in floatArrayOf(-1f, 1f)) {
                    val fx0 = side * 0.16f * sc; val fx1 = side * 0.23f * sc; val fx2 = side * 0.18f * sc
                    addRod(skinMat, skinCustom, fx0, 0.11f * sc, 0.18f * sc, fx1, 0.06f * sc, 0.34f * sc, 0.068f * sc, 0.044f * sc, 6, frontLegCoat[0] * 0.72f, frontLegCoat[1] * 0.68f, frontLegCoat[2] * 0.64f)
                    addRod(MatId.ROOF_SLATE, CustomWorldMat.NONE, fx1, 0.06f * sc, 0.34f * sc, fx2, 0.04f * sc, 0.43f * sc, 0.036f * sc, 0.028f * sc, 6, 0.24f, 0.21f, 0.20f)
                    addRod(skinMat, skinCustom, fx0, 0.11f * sc, -0.26f * sc, fx1, 0.06f * sc, -0.42f * sc, 0.072f * sc, 0.044f * sc, 6, rearLegCoat[0] * 0.72f, rearLegCoat[1] * 0.68f, rearLegCoat[2] * 0.64f)
                    addRod(MatId.ROOF_SLATE, CustomWorldMat.NONE, fx1, 0.06f * sc, -0.42f * sc, fx2, 0.04f * sc, -0.50f * sc, 0.036f * sc, 0.028f * sc, 6, 0.24f, 0.21f, 0.20f)
                }
            }

            // -----------------------------------------------------------------
            // 4. TRUE 10-SEGMENT 3D HELICAL CORKSCREW CURLY PIG TAIL!
            // -----------------------------------------------------------------
            val tailCoat = evalPigCoatRgb(breed, -0.96f, 0f, 0.35f, inMud = false, isWallowing = false)
            val tailRootY = bellyBaseY + 0.105f * sc
            val tailRootZ = -0.545f * sc
            var prevX = 0f
            var prevY = tailRootY
            var prevZ = tailRootZ
            val tailSegs = 10
            for (ti in 1..tailSegs) {
                val t = ti.toFloat() / tailSegs
                val spiralA = t * 5.4f
                val rad = (0.042f * sin(t * PI.toFloat()).coerceAtLeast(0.18f)) * sc
                val nx = sin(spiralA) * rad
                val ny = tailRootY + (0.032f + (1f - cos(spiralA)) * 0.034f - t * 0.018f) * sc
                val nz = tailRootZ - (t * 0.135f + sin(spiralA * 0.5f) * 0.022f) * sc
                val r0 = (0.021f * (1f - (ti - 1) * 0.068f)) * sc
                val r1 = (0.021f * (1f - ti * 0.068f)) * sc
                addRod(skinMat, skinCustom, prevX, prevY, prevZ, nx, ny, nz, r0, r1, 5, tailCoat[0], tailCoat[1], tailCoat[2])
                prevX = nx; prevY = ny; prevZ = nz
            }

            resetGroup()
            if (!inMud) addShadowBlob(lx, lz, 0.76f * sc)
        }

        /**
         * Builds a canonical (sc = 1.0f, facing +Z, hooves at y = 0) ultra-precision living pig
         * unit mesh with exact integer UV bone bands (+0..+70) for real-time GPU skeletal animation!
         */
        fun addCanonicalLivingPig(breed: PigBreed) {
            setGroup(0f, 0f, 0f, 0f)
            val isPiglet = (breed == PigBreed.PINK_PIGLET || breed == PigBreed.SPOTTED_PIGLET)
            val isBoar = (breed == PigBreed.SPOTTED_BOAR)
            val sc = 1.0f
            val headSc = if (isPiglet) 1.15f else 1.0f
            val skinMat = MatId.CANVAS_COLOR
            val skinCustom = CustomWorldMat.PIG_SKIN
            val detailMat = MatId.ROOF_SLATE
            val detailCustom = CustomWorldMat.NONE

            val bellyBaseY = 0.48f

            // --- BONE BAND 0 (v + 0): 12-STATION x 18-SEGMENT ANATOMICAL PIG TORSO ---
            setUvBoneOffset(0f)
            val stations = arrayOf(
                floatArrayOf(-0.56f, bellyBaseY + 0.05f, 0.025f, 0.025f, 0.025f, -1.00f),
                floatArrayOf(-0.52f, bellyBaseY + 0.05f, 0.145f, 0.125f, 0.135f, -0.90f),
                floatArrayOf(-0.44f, bellyBaseY + 0.04f, 0.245f, 0.205f, 0.225f, -0.74f),
                floatArrayOf(-0.34f, bellyBaseY + 0.03f, 0.292f, 0.248f, 0.275f, -0.54f),
                floatArrayOf(-0.22f, bellyBaseY + 0.02f, 0.298f, 0.262f, 0.298f, -0.32f),
                floatArrayOf(-0.08f, bellyBaseY + 0.01f, 0.308f, 0.268f, 0.324f, -0.08f),
                floatArrayOf(0.06f,  bellyBaseY + 0.01f, 0.304f, 0.272f, 0.322f,  0.14f),
                floatArrayOf(0.20f,  bellyBaseY + 0.03f, 0.296f, 0.280f, 0.296f,  0.38f),
                floatArrayOf(0.32f,  bellyBaseY + 0.03f, 0.276f, 0.260f, 0.264f,  0.60f),
                floatArrayOf(0.42f,  bellyBaseY + 0.02f, 0.236f, 0.215f, 0.220f,  0.80f),
                floatArrayOf(0.49f,  bellyBaseY + 0.01f, 0.190f, 0.175f, 0.180f,  0.94f),
                floatArrayOf(0.53f,  bellyBaseY + 0.01f, 0.035f, 0.035f, 0.035f,  1.00f)
            )
            val segs = 18
            val bkTorso = bucket(skinMat, skinCustom, stations.size * (segs + 1))
            val torsoBaseIdx = bkTorso.vertCount
            for (si in stations.indices) {
                val st = stations[si]
                val sz = st[0]; val cy = st[1]; val rx = st[2]; val rTop = st[3]; val rBot = st[4]; val zN = st[5]
                val vCoord = (si.toFloat() / (stations.size - 1)) * 2.2f
                for (i in 0..segs) {
                    val frac = i.toFloat() / segs
                    val ang = frac * TWO_PI
                    val ca = cos(ang); val sa = sin(ang)
                    val ry = if (sa >= 0f) rTop else rBot
                    val spinePinch = if (sa > 0.45f) 1f - 0.08f * ((sa - 0.45f) / 0.55f) else 1f
                    val bellyFull = if (sa < -0.25f) 1f + 0.06f * ((-sa - 0.25f) / 0.75f) else 1f
                    val lxP = ca * rx * spinePinch * bellyFull
                    val lyP = cy + sa * ry
                    var lnx = ca / rx.coerceAtLeast(0.02f)
                    var lny = sa / ry.coerceAtLeast(0.02f)
                    var lnz = if (si == 0) -1.4f else if (si == stations.lastIndex) 1.4f else {
                        val prev = stations[(si - 1).coerceAtLeast(0)]
                        val next = stations[(si + 1).coerceAtMost(stations.lastIndex)]
                        val dRad = ((next[2] - prev[2]) * 0.5f) / ((next[0] - prev[0]).coerceAtLeast(0.02f))
                        -dRad * 0.75f
                    }
                    val nLen = sqrt(lnx * lnx + lny * lny + lnz * lnz).coerceAtLeast(1e-4f)
                    lnx /= nLen; lny /= nLen; lnz /= nLen
                    val rgb = evalPigCoatRgb(breed, zN, ca, sa, inMud = false, isWallowing = false)
                    val ao = 0.74f + (sa * 0.5f + 0.5f) * 0.28f
                    bkTorso.pushVert(lxP, lyP, sz, lnx, lny, lnz, frac * 2.0f, vCoord, lin(rgb[0]) * ao, lin(rgb[1]) * ao, lin(rgb[2]) * ao)
                }
            }
            val stride = segs + 1
            for (si in 0 until stations.lastIndex) {
                for (i in 0 until segs) {
                    val v0 = torsoBaseIdx + si * stride + i
                    val v1 = v0 + 1
                    val v2 = v0 + stride
                    val v3 = v2 + 1
                    bkTorso.pushTriIdx(v0, v1, v2)
                    bkTorso.pushTriIdx(v1, v3, v2)
                }
            }
            // Adult sow teats
            if (!isPiglet && !isBoar) {
                for (tz in floatArrayOf(-0.22f, -0.09f, 0.04f, 0.16f)) {
                    for (tx in floatArrayOf(-0.078f, 0.078f)) {
                        addEllipsoid(skinMat, skinCustom, tx, bellyBaseY - 0.305f, tz, 0.017f, 0.020f, 0.017f, 3, 5, 0.94f, 0.63f, 0.63f)
                    }
                }
            }
            // Spotted Boar dorsal bristle ridge
            if (isBoar) {
                for (bi in 0 until 7) {
                    val bz = -0.10f + bi * 0.092f
                    val by = bellyBaseY + 0.285f + sin(bi * 0.45f) * 0.018f
                    addBox(detailMat, detailCustom, 0f, by, bz, 0.032f, 0.048f, 0.072f, 0.20f, 0.17f, 0.16f)
                }
            }

            // --- BONE BAND 5 (v + 50): WEDGE HEAD, CONCAVE BRIDGE, RHINARIUM SNOUT, EYES, NOSTRILS & TUSKS ---
            setUvBoneOffset(50f)
            val headPivotY = bellyBaseY + 0.02f
            val headPivotZ = 0.43f
            val headSt = arrayOf(
                floatArrayOf(-0.04f * headSc,  0.00f * headSc, 0.185f * headSc, 0.172f * headSc, 0.182f * headSc, 0.00f),
                floatArrayOf(0.06f * headSc,   0.01f * headSc, 0.202f * headSc, 0.192f * headSc, 0.198f * headSc, 0.00f),
                floatArrayOf(0.15f * headSc,   0.00f * headSc, 0.188f * headSc, 0.175f * headSc, 0.186f * headSc, 0.05f),
                floatArrayOf(0.23f * headSc,  -0.02f * headSc, 0.146f * headSc, 0.122f * headSc, 0.142f * headSc, 0.18f),
                floatArrayOf(0.31f * headSc,  -0.045f * headSc, 0.114f * headSc, 0.088f * headSc, 0.098f * headSc, 0.45f),
                floatArrayOf(0.385f * headSc, -0.048f * headSc, 0.096f * headSc, 0.078f * headSc, 0.076f * headSc, 0.78f),
                floatArrayOf(0.435f * headSc, -0.042f * headSc, 0.104f * headSc, 0.086f * headSc, 0.078f * headSc, 0.96f),
                floatArrayOf(0.458f * headSc, -0.040f * headSc, 0.096f * headSc, 0.079f * headSc, 0.070f * headSc, 1.00f),
                floatArrayOf(0.454f * headSc, -0.040f * headSc, 0.024f * headSc, 0.020f * headSc, 0.018f * headSc, 1.00f)
            )
            val hSegs = 16
            val bkHead = bucket(skinMat, skinCustom, headSt.size * (hSegs + 1))
            val headBaseIdx = bkHead.vertCount
            val snR = 0.99f; val snG = 0.62f; val snB = 0.64f
            for (si in headSt.indices) {
                val st = headSt[si]
                val hzLocal = headPivotZ + st[0]
                val hyCenter = headPivotY + st[1]
                val rx = st[2]; val rTop = st[3]; val rBot = st[4]; val snBlend = st[5]
                val vCoord = (si.toFloat() / (headSt.size - 1)) * 1.4f + 50f
                for (i in 0..hSegs) {
                    val frac = i.toFloat() / hSegs
                    val ang = frac * TWO_PI
                    val ca = cos(ang); val sa = sin(ang)
                    val ry = if (sa >= 0f) rTop else rBot
                    val jowlBoost = if (si in 1..2 && sa < -0.1f) 1.08f else 1.0f
                    val lxP = ca * rx * jowlBoost
                    val lyP = hyCenter + sa * ry
                    var lnx = ca; var lny = sa
                    var lnz = if (si >= headSt.lastIndex - 1) 1.6f else if (si == 0) -0.8f else 0.18f
                    val nLen = sqrt(lnx * lnx + lny * lny + lnz * lnz).coerceAtLeast(1e-4f)
                    lnx /= nLen; lny /= nLen; lnz /= nLen
                    val coat = evalPigCoatRgb(breed, 0.92f, ca, sa, inMud = false, isWallowing = false)
                    val rC = coat[0] + (snR - coat[0]) * snBlend
                    val gC = coat[1] + (snG - coat[1]) * snBlend
                    val bC = coat[2] + (snB - coat[2]) * snBlend
                    val ao = 0.78f + (sa * 0.5f + 0.5f) * 0.24f
                    bkHead.pushVert(lxP, lyP, hzLocal, lnx, lny, lnz, frac * 1.5f, vCoord, lin(rC) * ao, lin(gC) * ao, lin(bC) * ao)
                }
            }
            val hStride = hSegs + 1
            for (si in 0 until headSt.lastIndex) {
                for (i in 0 until hSegs) {
                    val v0 = headBaseIdx + si * hStride + i
                    val v1 = v0 + 1
                    val v2 = v0 + hStride
                    val v3 = v2 + 1
                    bkHead.pushTriIdx(v0, v1, v2)
                    bkHead.pushTriIdx(v1, v3, v2)
                }
            }
            // Lower jaw / chin
            val jawCoat = evalPigCoatRgb(breed, 0.90f, 0f, -0.8f, inMud = false, isWallowing = false)
            addEllipsoid(skinMat, skinCustom, 0f, headPivotY - 0.118f * headSc, headPivotZ + 0.245f * headSc, 0.088f * headSc, 0.056f * headSc, 0.132f * headSc, 4, 7, jawCoat[0], jawCoat[1], jawCoat[2])
            // 2 Recessed dark oval nostrils on flat pink snout disk
            for (ns in floatArrayOf(-1f, 1f)) {
                addEllipsoid(detailMat, detailCustom, ns * 0.036f * headSc, headPivotY - 0.036f * headSc, headPivotZ + 0.456f * headSc, 0.020f * headSc, 0.025f * headSc, 0.015f * headSc, 4, 6, 0.16f, 0.10f, 0.11f)
            }
            // Expressive eyes: pink eyelid ring + glossy dark eyeball + bright white catchlight
            for (es in floatArrayOf(-1f, 1f)) {
                val ex = es * 0.142f * headSc
                val ey = headPivotY + 0.052f * headSc
                val ez = headPivotZ + 0.215f * headSc
                addEllipsoid(skinMat, skinCustom, ex, ey, ez, 0.030f * headSc, 0.028f * headSc, 0.032f * headSc, 4, 6, snR * 0.94f, snG * 1.04f, snB * 1.04f)
                addEllipsoid(detailMat, detailCustom, ex + es * 0.012f * headSc, ey, ez + 0.008f * headSc, 0.021f * headSc, 0.021f * headSc, 0.021f * headSc, 4, 6, 0.08f, 0.07f, 0.08f)
                addEllipsoid(detailMat, detailCustom, ex + es * 0.024f * headSc, ey + 0.008f * headSc, ez + 0.017f * headSc, 0.006f * headSc, 0.006f * headSc, 0.006f * headSc, 3, 5, 0.98f, 0.98f, 1.00f)
            }
            // Boar curved ivory tusks
            if (isBoar) {
                for (ts in floatArrayOf(-1f, 1f)) {
                    addRod(detailMat, detailCustom, ts * 0.078f * headSc, headPivotY - 0.102f * headSc, headPivotZ + 0.305f * headSc, ts * 0.118f * headSc, headPivotY - 0.035f * headSc, headPivotZ + 0.345f * headSc, 0.016f * headSc, 0.005f * headSc, 5, 0.96f, 0.93f, 0.84f)
                }
            }

            // --- BONE BAND 6 (v + 60): CURVED LEAF-SHAPED FLOPPY PIG EARS ---
            setUvBoneOffset(60f)
            val earOuter = evalPigCoatRgb(breed, 0.94f, 0.7f, 0.85f, inMud = false, isWallowing = false)
            val isFloppy = !isPiglet && !isBoar
            for (side in floatArrayOf(-1f, 1f)) {
                addPigEar(
                    side = side,
                    baseX = side * 0.118f * headSc,
                    baseY = headPivotY + 0.158f * headSc,
                    baseZ = headPivotZ + 0.075f * headSc,
                    headPitchCos = 1f,
                    headPitchSin = 0f,
                    headPivotY = headPivotY,
                    headPivotZ = headPivotZ,
                    sc = headSc,
                    isFloppy = isFloppy,
                    outerR = earOuter[0], outerG = earOuter[1], outerB = earOuter[2],
                    innerR = snR * 0.96f, innerG = snG * 1.04f, innerB = snB * 1.04f
                )
            }

            // --- BONE BANDS 1..4 (v + 10, 20, 30, 40): 4 JOINTED LEGS + SPLIT CLOVEN HOOVES ---
            val frontLegCoat = evalPigCoatRgb(breed, 0.34f, 0.5f, -0.35f, inMud = false, isWallowing = false)
            val rearLegCoat = evalPigCoatRgb(breed, -0.52f, 0.5f, -0.35f, inMud = false, isWallowing = false)
            setUvBoneOffset(10f) // Front-Left
            addJointedPigLeg(-0.152f, bellyBaseY - 0.06f, 0.29f, isFront = true, strideZ = 0f, sc = sc, upperR = frontLegCoat[0], upperG = frontLegCoat[1], upperB = frontLegCoat[2], lowerMudFactor = 0.56f)
            setUvBoneOffset(20f) // Front-Right
            addJointedPigLeg(0.152f, bellyBaseY - 0.06f, 0.29f, isFront = true, strideZ = 0f, sc = sc, upperR = frontLegCoat[0], upperG = frontLegCoat[1], upperB = frontLegCoat[2], lowerMudFactor = 0.56f)
            setUvBoneOffset(30f) // Rear-Left
            addJointedPigLeg(-0.158f, bellyBaseY - 0.05f, -0.31f, isFront = false, strideZ = 0f, sc = sc, upperR = rearLegCoat[0], upperG = rearLegCoat[1], upperB = rearLegCoat[2], lowerMudFactor = 0.56f)
            setUvBoneOffset(40f) // Rear-Right
            addJointedPigLeg(0.158f, bellyBaseY - 0.05f, -0.31f, isFront = false, strideZ = 0f, sc = sc, upperR = rearLegCoat[0], upperG = rearLegCoat[1], upperB = rearLegCoat[2], lowerMudFactor = 0.56f)

            // --- BONE BAND 7 (v + 70): 10-SEGMENT HELICAL CORKSCREW CURLY TAIL ---
            setUvBoneOffset(70f)
            val tailCoat = evalPigCoatRgb(breed, -0.96f, 0f, 0.35f, inMud = false, isWallowing = false)
            val tailRootY = bellyBaseY + 0.105f
            val tailRootZ = -0.545f
            var prevX = 0f; var prevY = tailRootY; var prevZ = tailRootZ
            for (ti in 1..10) {
                val t = ti.toFloat() / 10f
                val spiralA = t * 5.4f
                val rad = 0.042f * sin(t * PI.toFloat()).coerceAtLeast(0.18f)
                val nx = sin(spiralA) * rad
                val ny = tailRootY + (0.032f + (1f - cos(spiralA)) * 0.034f - t * 0.018f)
                val nz = tailRootZ - (t * 0.135f + sin(spiralA * 0.5f) * 0.022f)
                val r0 = 0.021f * (1f - (ti - 1) * 0.068f)
                val r1 = 0.021f * (1f - ti * 0.068f)
                addRod(skinMat, skinCustom, prevX, prevY, prevZ, nx, ny, nz, r0, r1, 5, tailCoat[0], tailCoat[1], tailCoat[2])
                prevX = nx; prevY = ny; prevZ = nz
            }

            setUvBoneOffset(0f)
            resetGroup()
        }

        /** Flattens indexed buckets into unindexed triangle FloatArrays (11 floats/vert) for fast actor glDrawArrays! */
        fun buildPigUnitMesh(): PigUnitMesh {
            var skinTris = 0
            var detailTris = 0
            for (b in buckets) {
                if (b.custom == CustomWorldMat.PIG_SKIN) skinTris += b.idxCount else detailTris += b.idxCount
            }
            val skinArr = FloatArray(skinTris * VERTEX_FLOATS)
            val detailArr = FloatArray(detailTris * VERTEX_FLOATS)
            var sOut = 0
            var dOut = 0
            for (b in buckets) {
                val isSkin = (b.custom == CustomWorldMat.PIG_SKIN)
                val dst = if (isSkin) skinArr else detailArr
                var outPos = if (isSkin) sOut else dOut
                for (ii in 0 until b.idxCount) {
                    val vi = b.indices[ii].toInt() and 0xFFFF
                    val srcOff = vi * VERTEX_FLOATS
                    System.arraycopy(b.verts, srcOff, dst, outPos, VERTEX_FLOATS)
                    outPos += VERTEX_FLOATS
                }
                if (isSkin) sOut = outPos else dOut = outPos
            }
            return PigUnitMesh(skinVerts = skinArr, detailVerts = detailArr)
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

        /** Live animated oval rainwater puddle in mud wallow (exact 5 floats/vertex for OCEAN_FS!). */
        fun addWallowPuddleDisk(cx: Float, cz: Float, rx: Float, rz: Float, ySurf: Float, segs: Int = 18) {
            val need = waterSize + segs * 3 * 5
            if (need > waterArr.size) waterArr = waterArr.copyOf(max(waterArr.size * 2, need))
            fun emit(wxPos: Float, wyPos: Float, wzPos: Float, depthNeg: Float) {
                var o = waterSize
                waterArr[o++] = wxPos; waterArr[o++] = wyPos; waterArr[o++] = wzPos
                waterArr[o++] = depthNeg; waterArr[o++] = 0.0f
                waterSize = o
            }
            val wcx = ox + cx; val wcz = oz + cz
            for (i in 0 until segs) {
                val a0 = (i.toFloat() / segs) * TWO_PI
                val a1 = ((i + 1).toFloat() / segs) * TWO_PI
                val r0 = 1f + 0.08f * sin(a0 * 3f + 0.6f)
                val r1 = 1f + 0.08f * sin(a1 * 3f + 0.6f)
                emit(wcx, ySurf, wcz, -0.22f)
                emit(wcx + cos(a0) * rx * r0, ySurf, wcz + sin(a0) * rz * r0, -0.06f)
                emit(wcx + cos(a1) * rx * r1, ySurf, wcz + sin(a1) * rz * r1, -0.06f)
            }
        }

        fun build(): WorldPigFarmData {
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
            return WorldPigFarmData(
                matChunks = chunks,
                shadowVerts = shadowArr.copyOf(shadowSize),
                waterVerts = waterArr.copyOf(waterSize)
            )
        }
    }

    // =========================================================================
    // MASTER ANNO 1800 PIG FARM BUILDER ("아노 돼지 농장")
    // =========================================================================
    fun buildPigFarm(): WorldPigFarmData {
        val m = PigFarmMeshBuilder(WorldGeography.PIG_FARM_X, WorldGeography.PIG_FARM_Z)

        // Core landmark coordinates inside local farm space (x in -16.5..16.5, z in -13.5..13.5)
        val barnX = -9.2f; val barnZ = -5.8f
        val barnW = 7.4f; val barnD = 4.8f; val barnH = 2.85f
        val styPorchZ = barnD * 0.5f + 1.55f
        val nurseryX = -10.8f; val nurseryZ = 8.4f
        val nurseryW = 4.6f; val nurseryD = 3.2f
        val wallowX = 8.4f; val wallowZ = 6.2f
        val puddle2X = -2.2f; val puddle2Z = 5.4f
        val trough1X = 7.6f; val trough1Z = -4.2f
        val trough2X = -6.8f; val trough2Z = 4.4f
        val boilX = -2.8f; val boilZ = -8.6f
        val gateX = 0.0f; val gateZ = -13.5f

        // ---------------------------------------------------------------------
        // 1. RICH WET CHURNED PIGPEN MUD GROUND + SPARSE OUTER FENCE EDGE WEEDS!
        // ---------------------------------------------------------------------
        m.addPigFarmMudBed(
            x0 = -16.5f, x1 = 16.5f, z0 = -13.5f, z1 = 13.5f,
            barnX = barnX, barnZ = barnZ,
            wallowX = wallowX, wallowZ = wallowZ,
            puddle2X = puddle2X, puddle2Z = puddle2Z,
            trough1X = trough1X, trough1Z = trough1Z,
            trough2X = trough2X, trough2Z = trough2Z,
            gateX = gateX, gateZ = gateZ
        )

        // Sparse muddy-edge wild grass tufts tucked strictly along the outer perimeter fence line
        // so the entire interior pig farm floor remains authentic churned mud!
        val grassRng = FastRng(64193)
        val gXMin = -16.2f; val gXMax = 16.2f
        val gZMin = -13.2f; val gZMax = 13.2f
        val gCols = 22; val gRows = 18
        val gCellW = (gXMax - gXMin) / gCols
        val gCellD = (gZMax - gZMin) / gRows
        for (gr in 0 until gRows) {
            for (gc in 0 until gCols) {
                val gx = gXMin + (gc + 0.14f + grassRng.nextFloat() * 0.72f) * gCellW
                val gz = gZMin + (gr + 0.14f + grassRng.nextFloat() * 0.72f) * gCellD
                val distFence = min(min(gx - (-16.5f), 16.5f - gx), min(gz - (-13.5f), 13.5f - gz))
                // Only keep sparse wild tufts right against the outer fence perimeter (never inside the mud pens!)
                if (distFence > 0.68f) continue
                if (abs(gx - gateX) < 3.4f && gz < -12.0f) continue
                if (grassRng.nextFloat() < 0.66f) continue
                val clumpW = 0.56f + grassRng.nextFloat() * 0.24f
                val clumpH = 0.17f + grassRng.nextFloat() * 0.10f
                m.addPastureGrassClump(gx, gz, clumpW, clumpH, grassRng.nextFloat() * PI.toFloat(), grassRng.nextInt(4), grassRng)
            }
        }

        // ---------------------------------------------------------------------
        // 2. TIGHT 3-RAIL SPLIT-OAK HOG FENCES & NORTH VILLAGE ENTRANCE GATE
        // ---------------------------------------------------------------------
        // Outer perimeter fence (open north entrance gate at x = -2.6..+2.6, z = -13.5 facing locked village!)
        m.addHogFenceRun(-16.5f, -13.5f, -2.8f, -13.5f) // North-west outer fence
        m.addHogFenceRun(2.8f, -13.5f, 16.5f, -13.5f)   // North-east outer fence
        m.addHogFenceRun(16.5f, -13.5f, 16.5f, 13.5f)   // East outer fence
        m.addHogFenceRun(16.5f, 13.5f, -16.5f, 13.5f)   // South outer fence
        m.addHogFenceRun(-16.5f, 13.5f, -16.5f, -13.5f) // West outer fence
        // Internal hog pen dividers with open wooden passages
        m.addHogFenceRun(0.5f, -10.0f, 0.5f, 13.5f)     // East/West central divider
        m.addHogFenceRun(0.5f, 0.4f, 12.6f, 0.4f)       // NE meadow pen / SE mud wallow pen divider
        m.addHogFenceRun(-16.5f, 2.2f, -3.5f, 2.2f)     // Barn yard / SW sow & piglet nursery divider

        // Classic Timber Pig Farm Entrance Archway Gate on North Side (facing locked Anno 1800 village!)
        val gX0 = -2.8f; val gX1 = 2.8f
        val gy0 = m.terrainY(gX0, gateZ); val gy1 = m.terrainY(gX1, gateZ)
        val gTopY = max(gy0, gy1) + 3.05f
        m.resetGroup()
        m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, gX0, gy0 - 0.65f, gateZ, 0.34f, gTopY - (gy0 - 0.65f) + 0.18f, 0.34f)
        m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, gX1, gy1 - 0.65f, gateZ, 0.34f, gTopY - (gy1 - 0.65f) + 0.18f, 0.34f)
        m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0f, gTopY - 0.22f, gateZ, (gX1 - gX0) + 0.96f, 0.28f, 0.38f)
        m.addBox(MatId.ROOF_TERRACOTTA, CustomWorldMat.NONE, 0f, gTopY + 0.06f, gateZ, (gX1 - gX0) + 1.28f, 0.24f, 0.88f)
        m.addRod(MatId.TIMBER_DARK, CustomWorldMat.NONE, gX0, gTopY - 1.05f, gateZ, gX0 + 0.95f, gTopY - 0.15f, gateZ, 0.085f, 0.085f, 5)
        m.addRod(MatId.TIMBER_DARK, CustomWorldMat.NONE, gX1, gTopY - 1.05f, gateZ, gX1 - 0.95f, gTopY - 0.15f, gateZ, 0.085f, 0.085f, 5)

        // ---------------------------------------------------------------------
        // 3. ANNO 1800 HALF-TIMBERED PIGSTY FARMHOUSE & COVERED PIGSTY STALLS
        //    Grounded cleanly on a deep dressed-stone foundation skirt!
        // ---------------------------------------------------------------------
        val (bLo, bHi) = m.terrainRange(barnX, barnZ + 1.1f, barnW * 0.54f, barnD * 0.5f + 1.75f)
        val barnBaseY = bHi + 0.06f
        val barnSkirt = (barnBaseY - bLo) + 1.15f

        m.setGroup(barnX, barnBaseY, barnZ, 0f)
        // Solid dressed ashlar stone foundation plinth under main farmhouse + south open-front pigsty deck!
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, -barnSkirt, 0f, barnW + 0.42f, barnSkirt + 0.42f, barnD + 0.42f, uScale = 3.0f, vScale = 0.72f)
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, -barnSkirt, styPorchZ, barnW + 0.22f, barnSkirt + 0.24f, 2.75f, 0.94f, 0.92f, 0.88f, uScale = 3.0f, vScale = 0.65f)
        // Ground-floor weathered Anno red-brick pigsty wall + upper warm plaster loft with dark-oak beams
        m.addBox(MatId.WALL_BRICK, CustomWorldMat.NONE, 0f, 0.40f, 0f, barnW, barnH * 0.54f, barnD, uScale = 2.8f, vScale = 0.85f)
        m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0f, 0.40f + barnH * 0.53f, 0f, barnW + 0.22f, 0.18f, barnD + 0.22f)
        m.addBox(MatId.WALL_WARM, CustomWorldMat.NONE, 0f, 0.40f + barnH * 0.54f, 0f, barnW, barnH * 0.46f, barnD, uScale = 2.6f, vScale = 0.72f)
        // Corner & mid half-timber posts
        for (sx in floatArrayOf(-1f, 0f, 1f)) {
            for (sz in floatArrayOf(-1f, 1f)) {
                m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, sx * (barnW * 0.49f), 0.40f, sz * (barnD * 0.49f), 0.18f, barnH, 0.18f)
            }
        }
        // Steep Anno 1800 terracotta-tile gable roof + hayloft hoist beam + stepped red-brick chimney!
        val roofY = 0.40f + barnH
        m.addGableRoof(MatId.WALL_WARM, MatId.ROOF_TERRACOTTA, 0f, roofY, 0f, barnW, barnD, 2.35f, overhang = 0.44f, alongZ = false)
        m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0f, roofY + 2.28f, 0f, barnW + 0.92f, 0.16f, 0.18f)
        // Stepped brick farmhouse chimney
        m.addBox(MatId.WALL_BRICK, CustomWorldMat.NONE, -2.1f, roofY + 0.4f, -1.2f, 0.72f, 2.85f, 0.72f)
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, -2.1f, roofY + 3.22f, -1.2f, 0.88f, 0.16f, 0.88f)
        // East gable hayloft door & projecting pulley beam
        m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, barnW * 0.5f + 0.48f, roofY + 1.25f, 0f, 1.15f, 0.16f, 0.16f)
        m.addBox(MatId.PASTURE_TIMBER, CustomWorldMat.NONE, barnW * 0.5f + 0.06f, roofY + 0.18f, 0f, 0.14f, 0.98f, 1.08f, 0.66f, 0.60f, 0.54f)
        // Double timber farm doors on east face + windows on north face
        m.addBox(MatId.PASTURE_TIMBER, CustomWorldMat.NONE, barnW * 0.5f + 0.05f, 0.36f, 0f, 0.14f, 1.75f, 1.68f, 0.68f, 0.60f, 0.52f)
        for (wx in floatArrayOf(-1.9f, 1.9f)) {
            m.addBox(MatId.ROOF_SLATE, CustomWorldMat.NONE, wx, 1.85f, -barnD * 0.5f - 0.04f, 0.82f, 0.92f, 0.08f, 0.24f, 0.28f, 0.34f)
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, wx, 1.78f, -barnD * 0.5f - 0.06f, 0.98f, 0.10f, 0.14f)
        }

        // Covered South Open-Front Pigsty Lean-To Stalls (3 partitioned straw-bedded hog pens!)
        m.addQuad(
            MatId.ROOF_BROWN, CustomWorldMat.NONE,
            -barnW * 0.48f, 1.82f, styPorchZ + 1.25f, 0f, 1.5f,
            barnW * 0.48f, 1.82f, styPorchZ + 1.25f, 3.4f, 1.5f,
            barnW * 0.48f, 2.52f, barnD * 0.5f - 0.04f, 3.4f, 0f,
            -barnW * 0.48f, 2.52f, barnD * 0.5f - 0.04f, 0f, 0f,
            1f, 1f, 1f, 0.86f, 0.86f, 1.00f, 1.00f
        )
        for (px in floatArrayOf(-3.35f, -1.12f, 1.12f, 3.35f)) {
            m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, px, 0.22f, styPorchZ + 1.02f, 0.16f, 1.66f, 0.16f)
            // Low timber stall divider walls between the 3 hog bays
            m.addBox(MatId.PASTURE_TIMBER, CustomWorldMat.NONE, px, 0.22f, styPorchZ - 0.05f, 0.12f, 0.72f, 2.15f, 0.82f, 0.76f, 0.68f)
        }
        // Golden straw bedding spread inside each of the 3 covered hog bays!
        for (bx in floatArrayOf(-2.22f, 0f, 2.22f)) {
            m.addBox(MatId.WHEAT_GOLD, CustomWorldMat.NONE, bx, 0.22f, styPorchZ - 0.10f, 1.98f, 0.12f, 1.95f, 0.98f, 0.92f, 0.76f)
        }
        m.resetGroup()

        // ---------------------------------------------------------------------
        // 4. SWILL-BOILING CAULDRON, OAK BARRELS & SOW NURSERY SHELTER
        // ---------------------------------------------------------------------
        // Stone hearth + copper swill cauldron + oak mash barrels next to barn entrance
        val (boLo, boHi) = m.terrainRange(boilX, boilZ, 1.4f, 1.4f)
        val boilBaseY = boHi + 0.04f
        val boilSkirt = (boilBaseY - boLo) + 0.80f
        m.setGroup(boilX, boilBaseY, boilZ, 0f)
        m.addCylinder(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, -boilSkirt, 0f, 1.38f, 1.32f, boilSkirt + 0.22f, 12, 0.92f, 0.90f, 0.86f)
        // Brick firepit ring + big verdigris/bronze swill cauldron
        m.addCylinder(MatId.WALL_BRICK, CustomWorldMat.NONE, -0.35f, 0.20f, 0f, 0.66f, 0.62f, 0.48f, 10)
        m.addCylinder(MatId.ROOF_COPPER, CustomWorldMat.NONE, -0.35f, 0.62f, 0f, 0.56f, 0.60f, 0.54f, 10, 0.96f, 0.86f, 0.76f)
        // 3 oak swill barrels & 2 plump grain sacks
        for ((bi, bp) in arrayOf(floatArrayOf(0.58f, -0.25f), floatArrayOf(0.68f, 0.42f), floatArrayOf(0.08f, 0.66f)).withIndex()) {
            m.addCylinder(MatId.TIMBER_BARN, CustomWorldMat.NONE, bp[0], 0.20f, bp[1], 0.26f, 0.24f, 0.64f + (bi % 2) * 0.08f, 8)
            m.addCylinder(MatId.TIMBER_DARK, CustomWorldMat.NONE, bp[0], 0.42f, bp[1], 0.27f, 0.27f, 0.06f, 8, capTop = false)
        }
        m.resetGroup()
        m.addShadowBlob(boilX, boilZ, 1.65f)

        // Cozy Open-Front Timber Sow & Piglet Nursery Shelter in the SW Paddock (solid stone/straw floor!)
        val (nuLo, nuHi) = m.terrainRange(nurseryX, nurseryZ, nurseryW * 0.54f, nurseryD * 0.54f)
        val nuBaseY = nuHi + 0.05f
        val nuSkirt = (nuBaseY - nuLo) + 0.90f
        m.setGroup(nurseryX, nuBaseY, nurseryZ, 0f)
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, -nuSkirt, 0f, nurseryW + 0.24f, nuSkirt + 0.20f, nurseryD + 0.24f, 0.92f, 0.90f, 0.86f)
        m.addBox(MatId.WHEAT_GOLD, CustomWorldMat.NONE, 0f, 0.18f, 0f, nurseryW - 0.18f, 0.12f, nurseryD - 0.18f, 0.98f, 0.92f, 0.78f)
        // Back & side weathered timber shelter walls (open to north/+east sun!)
        m.addBox(MatId.PASTURE_TIMBER, CustomWorldMat.NONE, 0f, 0.20f, nurseryD * 0.46f, nurseryW, 1.55f, 0.16f)
        m.addBox(MatId.PASTURE_TIMBER, CustomWorldMat.NONE, -nurseryW * 0.46f, 0.20f, 0f, 0.16f, 1.55f, nurseryD)
        m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, nurseryW * 0.46f, 0.20f, -nurseryD * 0.44f, 0.18f, 1.85f, 0.18f)
        m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, -nurseryW * 0.46f, 0.20f, -nurseryD * 0.44f, 0.18f, 1.85f, 0.18f)
        m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, nurseryW * 0.46f, 0.20f, nurseryD * 0.44f, 0.18f, 1.55f, 0.18f)
        // Sloped brown-shingle shelter roof
        m.addQuad(
            MatId.ROOF_BROWN, CustomWorldMat.NONE,
            -nurseryW * 0.55f, 1.65f, nurseryD * 0.58f, 0f, 1.6f,
            nurseryW * 0.55f, 1.65f, nurseryD * 0.58f, 2.4f, 1.6f,
            nurseryW * 0.55f, 2.18f, -nurseryD * 0.58f, 2.4f, 0f,
            -nurseryW * 0.55f, 2.18f, -nurseryD * 0.58f, 0f, 0f,
            1f, 1f, 1f, 0.86f, 0.86f, 1.00f, 1.00f
        )
        m.resetGroup()

        // ---------------------------------------------------------------------
        // 5. MUD WALLOW RAINWATER PUDDLE, WOODEN FEED TROUGHS, STRAW BALES & OAKS
        // ---------------------------------------------------------------------
        // Shallow animated rainwater puddles sitting cleanly inside the dished SE wallow & SW muddy depression!
        val wallowWaterY = m.terrainY(wallowX, wallowZ) + 0.03f
        m.addWallowPuddleDisk(wallowX, wallowZ, 2.75f, 2.15f, wallowWaterY, segs = 20)
        val puddle2WaterY = m.terrainY(puddle2X, puddle2Z) + 0.05f
        m.addWallowPuddleDisk(puddle2X, puddle2Z, 1.50f, 1.12f, puddle2WaterY, segs = 16)

        // Two long weathered-oak hog feeding troughs heaped with golden mash
        m.addFeedTrough(trough1X, trough1Z, 0.05f, len = 2.85f)
        m.addFeedTrough(trough2X, trough2Z, -0.08f, len = 2.55f)

        // Golden cylindrical straw bales stacked near the NE fence & nursery
        val strawBales = arrayOf(
            floatArrayOf(13.2f, -10.4f, 0.18f),
            floatArrayOf(11.8f, -11.2f, -0.35f),
            floatArrayOf(-14.2f, 4.2f, 0.42f),
            floatArrayOf(-4.2f, 10.6f, -0.22f)
        )
        for (sb in strawBales) {
            val sy = m.terrainY(sb[0], sb[1]) + 0.08f
            m.setGroup(sb[0], sy, sb[1], sb[2])
            m.addCylinderAlongZ(MatId.WHEAT_GOLD, CustomWorldMat.NONE, 0f, 0.42f, -0.52f, 0.52f, 0.46f, 0.46f, 10)
            m.resetGroup()
            m.addShadowBlob(sb[0], sb[1], 0.85f)
        }

        // 4 Ultra-Precision Botanical European Oak Shade Trees (1:1 identical craft to map/village hero oaks:
        // root-flared fissured bark trunks, 4 forked 3D bark limbs, 6-lobe shaded inner foliage core,
        // and 24 cupped V-folded 3D alpha-cutout oak leaf bough sprays swaying in the breeze!)
        val forest = WorldForestBuilder()
        val ox = WorldGeography.PIG_FARM_X
        val oz = WorldGeography.PIG_FARM_Z
        val farmOaks = arrayOf(
            // lx, lz, scale, rotY, seed, sr, sg, sb (exact map VILLAGE_OAK_PAL botanical tints)
            floatArrayOf( 13.8f,  -5.8f, 1.32f, 0.45f, 17f, 0.98f, 1.00f, 0.90f),
            floatArrayOf( 13.6f,  10.4f, 1.28f, 2.15f, 31f, 0.88f, 0.94f, 0.84f),
            floatArrayOf(-14.2f, -10.8f, 1.24f, 3.85f, 47f, 1.06f, 1.02f, 0.84f),
            floatArrayOf( -2.2f,  11.2f, 1.26f, 5.10f, 61f, 0.84f, 0.92f, 0.86f)
        )
        for (t in farmOaks) {
            val lx = t[0]; val lz = t[1]; val sc = t[2]; val rot = t[3]; val seed = t[4].toInt()
            val y0 = m.terrainY(lx, lz) + 0.08f
            forest.addOakTree(ox + lx, y0, oz + lz, sc, rot, seed, t[5], t[6], t[7], detailed = true)
            m.addShadowBlob(lx, lz, 2.15f * sc)
        }
        // Subtle matching botanical woodland shrubs tucked strictly outside the outer fence corners
        val outerShrubs = arrayOf(
            floatArrayOf(-17.3f, -13.9f, 0.72f, 103f, 0.94f, 0.98f, 0.86f),
            floatArrayOf( 17.3f, -13.9f, 0.76f, 119f, 0.86f, 0.94f, 0.84f),
            floatArrayOf( 17.3f,  13.8f, 0.74f, 137f, 1.00f, 1.00f, 0.86f),
            floatArrayOf(-17.1f,  13.8f, 0.68f, 151f, 0.88f, 0.96f, 0.84f)
        )
        for (sh in outerShrubs) {
            val lx = sh[0]; val lz = sh[1]; val sc = sh[2]; val seed = sh[3].toInt()
            val y0 = m.terrainY(lx, lz) - 0.06f
            forest.addShrub(ox + lx, y0, oz + lz, sc, seed, sh[4], sh[5], sh[6])
            m.addShadowBlob(lx, lz, 1.15f * sc)
        }

        // All 18 ultra-precision living pigs are now animated in real time by LivingPigSim + AnnoGlRenderer!
        val farmData = m.build()
        return WorldPigFarmData(
            matChunks = farmData.matChunks + forest.build(),
            shadowVerts = farmData.shadowVerts,
            waterVerts = farmData.waterVerts
        )
    }

    /**
     * Builds the 5 canonical bone-tagged living pig breed meshes (Yorkshire Pink, Saddleback,
     * Spotted Boar, Pink Piglet, Spotted Piglet) for 60fps real-time GPU skeletal animation!
     */
    fun buildLivingPigUnitMeshes(): Array<PigUnitMesh> {
        val breeds = PigBreed.values()
        return Array(breeds.size) { i ->
            val mb = PigFarmMeshBuilder(0f, 0f)
            mb.addCanonicalLivingPig(breeds[i])
            mb.buildPigUnitMesh()
        }
    }
}
