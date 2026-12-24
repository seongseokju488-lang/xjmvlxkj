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

data class WorldBarracksData(
    val matChunks: List<WorldMatChunk>,
    val shadowVerts: FloatArray
)

/**
 * Bone-tagged unit mesh for real-time 60fps GPU-skinned sword-only Royal Infantrymen.
 * UV.y encodes bone index via `uvV + bone * 10f`:
 *   Bone 0: Boots & legs (grounded, subtle martial lunge flex)
 *   Bone 1: Torso, steel cuirass, belt, head & steel morion helmet (twists & leans with sword cut)
 *   Bone 2: Empty left balance arm (counter-swings naturally during slashes — ZERO shield)
 *   Bone 3: Right sword arm + gleaming Steel Broadsword (full overhead/diagonal/reverse slash arcs)
 */
class InfantryUnitMesh(
    val bodyVerts: FloatArray,
    val coatVerts: FloatArray,
    val metalVerts: FloatArray
)

/** World-space spawn descriptor for an animated sword-bearing infantry soldier in the Barracks. */
data class BarracksInfantryActor(
    val x: Float,
    val y: Float,
    val z: Float,
    val yaw: Float,
    val isOfficer: Boolean,
    val isTraining: Boolean,
    val phase: Float,
    val comboStyle: Int
)

/**
 * Ultra-Precision Anno 1800 Royal Infantry Barracks ("아노 보병 병영")
 * Sited immediately outside the locked central village's northeast border at
 * (BARRACKS_X = 98, BARRACKS_Z = -34), directly across the East Highway from the
 * Cattle Ranch and strictly outside the locked ±72 x ±62 village core.
 *
 * Dedicated 100% to pure Sword-Only Infantry (ZERO shields, ZERO spears/halberds,
 * ZERO cannons/artillery, ZERO archery/ranged units):
 * - Terrain-conforming dressed-ashlar fortress courtyard, packed-gravel drill square
 *   & cobblestone marching lanes with deep foundation skirts (ZERO floating, ZERO clipping)
 * - Crenellated ashlar stone perimeter curtain walls, 4 corner watchtower bastions with
 *   steep slate roofs, and a grand fortified South Gatehouse with raised portcullis,
 *   open iron-studded oak gates, gilded crossed-sword crest & sentry boxes
 * - Monumental 2-story red-brick & cream-plaster Main Infantry Barracks Hall with twin
 *   officer wings, projecting command portico, steep slate roofs, 4 dormers, 4 brick
 *   chimneys, and a tall watch-bell tower crowned with a verdigris green-copper cupola
 * - West Infantry Armoury & Blade Forge with terracotta roof, sword-only racks & supply crates
 * - East Infantry Officer Command Tent, 6-dummy swordsmanship training yard, sword racks,
 *   and real-time animated sword-swinging infantrymen practicing combat combos
 * - Central parade square with ceremonial flagstaff, Infantry Drill Commander, and
 *   animated platoons of Royal Swordsmen actively swinging swords in formation
 */
object WorldBarracksBuilder {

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

    private class BarracksMeshBuilder(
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
            r: Float = 1f, g: Float = 1f, b: Float = 1f,
            botAO: Float = 0.80f, topAO: Float = 1.0f,
            capTop: Boolean = true
        ) {
            val bk = bucket(mat, custom, segs * 4 + 2)
            val lr = lin(r); val lg = lin(g); val lb = lin(b)
            val y0 = gy + yBot
            val y1 = y0 + h
            val wcx = gx + cx; val wcz = gz + cz
            val dr = rBot - rTop
            val slantLen = sqrt(h * h + dr * dr).coerceAtLeast(1e-5f)
            val nySlope = dr / slantLen
            val nrSlope = h / slantLen

            for (i in 0 until segs) {
                val a0 = (i.toFloat() / segs) * TWO_PI
                val a1 = ((i + 1).toFloat() / segs) * TWO_PI
                val c0 = cos(a0); val s0 = sin(a0)
                val c1 = cos(a1); val s1 = sin(a1)
                val u0 = i.toFloat() / segs * 2f
                val u1 = (i + 1).toFloat() / segs * 2f
                val i0 = bk.pushVert(wcx + c0 * rBot, y0, wcz + s0 * rBot, c0 * nrSlope, nySlope, s0 * nrSlope, u0, 1f, lr * botAO, lg * botAO, lb * botAO)
                val i1 = bk.pushVert(wcx + c1 * rBot, y0, wcz + s1 * rBot, c1 * nrSlope, nySlope, s1 * nrSlope, u1, 1f, lr * botAO, lg * botAO, lb * botAO)
                val i2 = bk.pushVert(wcx + c1 * rTop, y1, wcz + s1 * rTop, c1 * nrSlope, nySlope, s1 * nrSlope, u1, 0f, lr * topAO, lg * topAO, lb * topAO)
                val i3 = bk.pushVert(wcx + c0 * rTop, y1, wcz + s0 * rTop, c0 * nrSlope, nySlope, s0 * nrSlope, u0, 0f, lr * topAO, lg * topAO, lb * topAO)
                bk.pushTriIdx(i0, i1, i2)
                bk.pushTriIdx(i0, i2, i3)
            }
            if (capTop && rTop > 0.01f) {
                val center = bk.pushVert(wcx, y1, wcz, 0f, 1f, 0f, 0.5f, 0.5f, lr * topAO, lg * topAO, lb * topAO)
                var prev = -1
                var first = -1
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

        /** Horizontal tapered barrel / cylinder pointing along +Z or +X (ideal for brass cannons & axles). */
        fun addHorizontalBarrel(
            mat: MatId, custom: CustomWorldMat = CustomWorldMat.NONE,
            cx: Float, cy: Float, cz: Float,
            rBack: Float, rFront: Float, len: Float,
            yawRad: Float, pitchUpRad: Float = 0.08f,
            segs: Int = 10,
            r: Float = 1f, g: Float = 1f, b: Float = 1f
        ) {
            val bk = bucket(mat, custom, segs * 4 + 4)
            val lr = lin(r); val lg = lin(g); val lb = lin(b)
            val cp = cos(pitchUpRad); val sp = sin(pitchUpRad)
            val sy = sin(yawRad); val cyaw = cos(yawRad)
            // Forward axis
            val fx = sy * cp; val fy = sp; val fz = cyaw * cp
            // Right axis (perpendicular to forward & world-up)
            val rx = cyaw; val ry = 0f; val rz = -sy
            // Local up axis = right x forward
            val ux = ry * fz - rz * fy
            val uy = rz * fx - rx * fz
            val uz = rx * fy - ry * fx

            val half = len * 0.5f
            val bx = gx + cx - fx * half; val by = gy + cy - fy * half; val bz = gz + cz - fz * half
            val tx = gx + cx + fx * half; val ty = gy + cy + fy * half; val tz = gz + cz + fz * half

            for (i in 0 until segs) {
                val a0 = (i.toFloat() / segs) * TWO_PI
                val a1 = ((i + 1).toFloat() / segs) * TWO_PI
                val c0 = cos(a0); val s0 = sin(a0)
                val c1 = cos(a1); val s1 = sin(a1)
                val n0x = rx * c0 + ux * s0; val n0y = ry * c0 + uy * s0; val n0z = rz * c0 + uz * s0
                val n1x = rx * c1 + ux * s1; val n1y = ry * c1 + uy * s1; val n1z = rz * c1 + uz * s1
                val i0 = bk.pushVert(bx + n0x * rBack, by + n0y * rBack, bz + n0z * rBack, n0x, n0y, n0z, 0f, 0f, lr * 0.88f, lg * 0.88f, lb * 0.88f)
                val i1 = bk.pushVert(bx + n1x * rBack, by + n1y * rBack, bz + n1z * rBack, n1x, n1y, n1z, 0f, 1f, lr * 0.88f, lg * 0.88f, lb * 0.88f)
                val i2 = bk.pushVert(tx + n1x * rFront, ty + n1y * rFront, tz + n1z * rFront, n1x, n1y, n1z, 1f, 1f, lr, lg, lb)
                val i3 = bk.pushVert(tx + n0x * rFront, ty + n0y * rFront, tz + n0z * rFront, n0x, n0y, n0z, 1f, 0f, lr, lg, lb)
                bk.pushTriIdx(i0, i1, i2)
                bk.pushTriIdx(i0, i2, i3)
            }
        }

        fun addEllipsoid(
            mat: MatId, custom: CustomWorldMat = CustomWorldMat.NONE,
            cx: Float, cy: Float, cz: Float,
            rx: Float, ry: Float, rz: Float,
            latSegs: Int = 5, lonSegs: Int = 8,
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
                    bk.pushVert(
                        wcx + nx * rx, wcy + ny * ry, wcz + nz * rz,
                        nx, ny, nz,
                        lo.toFloat() / lonSegs * 1.4f, la.toFloat() / latSegs * 1.4f,
                        lr * ao, lg * ao, lb * ao
                    )
                }
            }
            val stride = lonSegs + 1
            for (la in 0 until latSegs) {
                for (lo in 0 until lonSegs) {
                    val i0 = base + la * stride + lo
                    val i1 = i0 + 1
                    val i2 = i0 + stride + 1
                    val i3 = i0 + stride
                    bk.pushTriIdx(i0, i1, i2)
                    bk.pushTriIdx(i0, i2, i3)
                }
            }
        }

        fun addGableRoof(
            gableMat: MatId,
            roofMat: MatId,
            cx: Float, eaveY: Float, cz: Float,
            w: Float, d: Float, ridgeH: Float,
            overhang: Float = 0.36f,
            alongZ: Boolean = false,
            stoneParapet: Boolean = true
        ) {
            val hw = w * 0.5f; val hd = d * 0.5f
            val rY = eaveY + ridgeH
            val oh = overhang
            val eaveDrop = oh * (ridgeH / max(0.3f, if (alongZ) hw else hd)) * 0.85f
            val ey = eaveY - eaveDrop
            val uRoof = max(1.2f, (if (alongZ) d else w) * 0.52f)
            val vRoof = max(1.0f, hypot(if (alongZ) hw + oh else hd + oh, ridgeH) * 0.55f)

            if (!alongZ) {
                addQuad(
                    roofMat, CustomWorldMat.NONE,
                    cx - hw - oh, ey, cz + hd + oh, 0f, vRoof,
                    cx + hw + oh, ey, cz + hd + oh, uRoof, vRoof,
                    cx + hw + oh, rY, cz, uRoof, 0f,
                    cx - hw - oh, rY, cz, 0f, 0f,
                    aoA = 0.88f, aoB = 0.88f, aoC = 1.04f, aoD = 1.04f
                )
                addQuad(
                    roofMat, CustomWorldMat.NONE,
                    cx + hw + oh, ey, cz - hd - oh, 0f, vRoof,
                    cx - hw - oh, ey, cz - hd - oh, uRoof, vRoof,
                    cx - hw - oh, rY, cz, uRoof, 0f,
                    cx + hw + oh, rY, cz, 0f, 0f,
                    aoA = 0.88f, aoB = 0.88f, aoC = 1.04f, aoD = 1.04f
                )
                addTri(gableMat, CustomWorldMat.NONE, cx + hw, eaveY, cz + hd, 0f, 1f, cx + hw, eaveY, cz - hd, 1.4f, 1f, cx + hw, rY, cz, 0.7f, 0f)
                addTri(gableMat, CustomWorldMat.NONE, cx - hw, eaveY, cz - hd, 0f, 1f, cx - hw, eaveY, cz + hd, 1.4f, 1f, cx - hw, rY, cz, 0.7f, 0f)
                addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, cx, rY - 0.04f, cz, w + oh * 2f + 0.12f, 0.16f, 0.22f, 0.78f, 0.78f, 0.80f)
                if (stoneParapet) {
                    for (sx in floatArrayOf(-1f, 1f)) {
                        val px = cx + sx * (hw + 0.08f)
                        addQuad(
                            MatId.STONE_LIGHT, CustomWorldMat.NONE,
                            px - 0.14f, eaveY - 0.06f, cz + hd + 0.18f, 0f, 1f,
                            px + 0.14f, eaveY - 0.06f, cz + hd + 0.18f, 0.2f, 1f,
                            px + 0.14f, rY + 0.16f, cz, 0.2f, 0f,
                            px - 0.14f, rY + 0.16f, cz, 0f, 0f,
                            0.94f, 0.92f, 0.88f
                        )
                        addQuad(
                            MatId.STONE_LIGHT, CustomWorldMat.NONE,
                            px + 0.14f, eaveY - 0.06f, cz - hd - 0.18f, 0f, 1f,
                            px - 0.14f, eaveY - 0.06f, cz - hd - 0.18f, 0.2f, 1f,
                            px - 0.14f, rY + 0.16f, cz, 0.2f, 0f,
                            px + 0.14f, rY + 0.16f, cz, 0f, 0f,
                            0.94f, 0.92f, 0.88f
                        )
                    }
                }
            } else {
                addQuad(
                    roofMat, CustomWorldMat.NONE,
                    cx + hw + oh, ey, cz - hd - oh, 0f, vRoof,
                    cx + hw + oh, ey, cz + hd + oh, uRoof, vRoof,
                    cx, rY, cz + hd + oh, uRoof, 0f,
                    cx, rY, cz - hd - oh, 0f, 0f,
                    aoA = 0.88f, aoB = 0.88f, aoC = 1.04f, aoD = 1.04f
                )
                addQuad(
                    roofMat, CustomWorldMat.NONE,
                    cx - hw - oh, ey, cz + hd + oh, 0f, vRoof,
                    cx - hw - oh, ey, cz - hd - oh, uRoof, vRoof,
                    cx, rY, cz - hd - oh, uRoof, 0f,
                    cx, rY, cz + hd + oh, 0f, 0f,
                    aoA = 0.88f, aoB = 0.88f, aoC = 1.04f, aoD = 1.04f
                )
                addTri(gableMat, CustomWorldMat.NONE, cx - hw, eaveY, cz + hd, 0f, 1f, cx + hw, eaveY, cz + hd, 1.4f, 1f, cx, rY, cz + hd, 0.7f, 0f)
                addTri(gableMat, CustomWorldMat.NONE, cx + hw, eaveY, cz - hd, 0f, 1f, cx - hw, eaveY, cz - hd, 1.4f, 1f, cx, rY, cz - hd, 0.7f, 0f)
                addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, cx, rY - 0.04f, cz, 0.22f, 0.16f, d + oh * 2f + 0.12f, 0.78f, 0.78f, 0.80f)
                if (stoneParapet) {
                    for (sz in floatArrayOf(-1f, 1f)) {
                        val pz = cz + sz * (hd + 0.08f)
                        addQuad(
                            MatId.STONE_LIGHT, CustomWorldMat.NONE,
                            cx - hw - 0.18f, eaveY - 0.06f, pz + 0.14f, 0f, 1f,
                            cx - hw - 0.18f, eaveY - 0.06f, pz - 0.14f, 0.2f, 1f,
                            cx, rY + 0.16f, pz - 0.14f, 0.2f, 0f,
                            cx, rY + 0.16f, pz + 0.14f, 0f, 0f,
                            0.94f, 0.92f, 0.88f
                        )
                        addQuad(
                            MatId.STONE_LIGHT, CustomWorldMat.NONE,
                            cx + hw + 0.18f, eaveY - 0.06f, pz - 0.14f, 0f, 1f,
                            cx + hw + 0.18f, eaveY - 0.06f, pz + 0.14f, 0.2f, 1f,
                            cx, rY + 0.16f, pz + 0.14f, 0.2f, 0f,
                            cx, rY + 0.16f, pz - 0.14f, 0f, 0f,
                            0.94f, 0.92f, 0.88f
                        )
                    }
                }
            }
        }

        /** Authentic Anno 1800 recessed tall casement window with dressed-stone sill, lintel & cross mullions. */
        fun addBarracksWindow(
            cx: Float, yBot: Float, cz: Float,
            w: Float, h: Float,
            facingAxis: Int // 0 = +Z, 1 = -Z, 2 = +X, 3 = -X
        ) {
            val out = when (facingAxis) {
                0, 2 -> 1f
                else -> -1f
            }
            if (facingAxis == 0 || facingAxis == 1) {
                val fz = cz + out * 0.05f
                addBox(MatId.ROOF_SLATE, CustomWorldMat.NONE, cx, yBot + 0.08f, fz, w - 0.12f, h - 0.16f, 0.06f, 0.22f, 0.26f, 0.34f, botAO = 0.72f, topAO = 0.92f)
                addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, cx, yBot - 0.04f, fz + out * 0.05f, w + 0.18f, 0.12f, 0.16f, 0.95f, 0.93f, 0.88f)
                addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, cx, yBot + h - 0.06f, fz + out * 0.04f, w + 0.16f, 0.14f, 0.14f, 0.94f, 0.92f, 0.87f)
                addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, cx, yBot + 0.08f, fz + out * 0.04f, 0.06f, h - 0.16f, 0.05f)
                addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, cx, yBot + h * 0.56f, fz + out * 0.04f, w - 0.10f, 0.06f, 0.05f)
                addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, cx - w * 0.5f, yBot + 0.04f, fz + out * 0.03f, 0.08f, h - 0.06f, 0.07f)
                addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, cx + w * 0.5f, yBot + 0.04f, fz + out * 0.03f, 0.08f, h - 0.06f, 0.07f)
            } else {
                val fx = cx + out * 0.05f
                addBox(MatId.ROOF_SLATE, CustomWorldMat.NONE, fx, yBot + 0.08f, cz, 0.06f, h - 0.16f, w - 0.12f, 0.22f, 0.26f, 0.34f, botAO = 0.72f, topAO = 0.92f)
                addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, fx + out * 0.05f, yBot - 0.04f, cz, 0.16f, 0.12f, w + 0.18f, 0.95f, 0.93f, 0.88f)
                addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, fx + out * 0.04f, yBot + h - 0.06f, cz, 0.14f, 0.14f, w + 0.16f, 0.94f, 0.92f, 0.87f)
                addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, fx + out * 0.04f, yBot + 0.08f, cz, 0.05f, h - 0.16f, 0.06f)
                addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, fx + out * 0.04f, yBot + h * 0.56f, cz, 0.05f, 0.06f, w - 0.10f)
                addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, fx + out * 0.03f, yBot + 0.04f, cz - w * 0.5f, 0.07f, h - 0.06f, 0.08f)
                addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, fx + out * 0.03f, yBot + 0.04f, cz + w * 0.5f, 0.07f, h - 0.06f, 0.08f)
            }
        }

        /** Terrain-conforming beveled courtyard surface (cobblestone lanes + packed drill-yard gravel). */
        fun addGarrisonCourtyard(minX: Float, maxX: Float, minZ: Float, maxZ: Float) {
            resetOrigin()
            val nx = 14
            val nz = 12
            val dx = (maxX - minX) / nx
            val dz = (maxZ - minZ) / nz
            val lift = 0.085f
            val skirtDrop = 0.45f

            val ys = Array(nz + 1) { iz ->
                FloatArray(nx + 1) { ix ->
                    terrainY(minX + ix * dx, minZ + iz * dz) + lift
                }
            }
            for (iz in 0 until nz) {
                for (ix in 0 until nx) {
                    val x0 = minX + ix * dx; val x1 = x0 + dx
                    val z0 = minZ + iz * dz; val z1 = z0 + dz
                    val mx = (x0 + x1) * 0.5f
                    val mz = (z0 + z1) * 0.5f
                    val isEdge = ix == 0 || ix == nx - 1 || iz == 0 || iz == nz - 1
                    val isMarchingLane = abs(mx) < 2.65f || abs(mz - 1.8f) < 2.15f
                    val useCobble = isEdge || isMarchingLane
                    val mat = if (useCobble) MatId.STONE_LIGHT else MatId.DIRT_ROAD
                    val custom = if (useCobble) CustomWorldMat.NONE else CustomWorldMat.DIRT_ROAD
                    val rCol = if (useCobble) 0.87f else 0.90f
                    val gCol = if (useCobble) 0.85f else 0.86f
                    val bCol = if (useCobble) 0.80f else 0.78f
                    val u0 = (x0 - minX) * 0.36f; val u1 = (x1 - minX) * 0.36f
                    val v0 = (z0 - minZ) * 0.36f; val v1 = (z1 - minZ) * 0.36f
                    addQuad(
                        mat, custom,
                        x0, ys[iz + 1][ix], z1, u0, v1,
                        x1, ys[iz + 1][ix + 1], z1, u1, v1,
                        x1, ys[iz][ix + 1], z0, u1, v0,
                        x0, ys[iz][ix], z0, u0, v0,
                        rCol, gCol, bCol,
                        0.96f, 0.96f, 0.96f, 0.96f
                    )
                }
            }
            // Beveled dressed-stone outer courtyard curb skirts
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

            // South Gate Cobblestone Approach Apron leading toward the East Highway
            val apW = 3.2f
            val apZ0 = maxZ - 0.1f
            val apZ1 = maxZ + 3.6f
            val apSteps = 3
            val apDz = (apZ1 - apZ0) / apSteps
            for (s in 0 until apSteps) {
                val za = apZ0 + s * apDz
                val zb = za + apDz
                val y00 = terrainY(-apW, za) + lift
                val y10 = terrainY(apW, za) + lift
                val y01 = terrainY(-apW, zb) + lift
                val y11 = terrainY(apW, zb) + lift
                addQuad(
                    MatId.STONE_LIGHT, CustomWorldMat.NONE,
                    -apW, y01, zb, 0f, (s + 1) * 0.65f,
                    apW, y11, zb, 2.2f, (s + 1) * 0.65f,
                    apW, y10, za, 2.2f, s * 0.65f,
                    -apW, y00, za, 0f, s * 0.65f,
                    0.88f, 0.86f, 0.81f
                )
            }
        }

        /** Crenellated ashlar stone curtain wall segment with deep foundation skirt, parapet & merlons. */
        fun addCurtainWallSegment(x0: Float, z0: Float, x1: Float, z1: Float, wallH: Float = 2.15f) {
            resetOrigin()
            val len = hypot(x1 - x0, z1 - z0)
            val segs = max(2, (len / 2.6f).toInt())
            val isHoriz = abs(x1 - x0) >= abs(z1 - z0)
            val thick = 0.68f
            for (i in 0 until segs) {
                val t0 = i.toFloat() / segs
                val t1 = (i + 1).toFloat() / segs
                val mx = x0 + (x1 - x0) * ((t0 + t1) * 0.5f)
                val mz = z0 + (z1 - z0) * ((t0 + t1) * 0.5f)
                val segLen = len / segs + 0.08f
                val hMin = min(terrainY(x0 + (x1 - x0) * t0, z0 + (z1 - z0) * t0), terrainY(x0 + (x1 - x0) * t1, z0 + (z1 - z0) * t1))
                val hMax = max(terrainY(x0 + (x1 - x0) * t0, z0 + (z1 - z0) * t0), terrainY(x0 + (x1 - x0) * t1, z0 + (z1 - z0) * t1))
                val base = hMax + 0.06f
                val skirt = (base - hMin) + 0.95f
                val w = if (isHoriz) segLen else thick
                val d = if (isHoriz) thick else segLen

                // Stone base plinth + masonry curtain body + cornice cap
                addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, mx, base - skirt, mz, w + 0.10f, skirt + 0.42f, d + 0.10f, 0.88f, 0.86f, 0.82f)
                addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, mx, base + 0.40f, mz, w, wallH - 0.40f, d, 0.93f, 0.91f, 0.86f)
                addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, mx, base + wallH - 0.04f, mz, w + 0.14f, 0.16f, d + 0.14f, 0.96f, 0.94f, 0.90f)

                // Alternating stone crenellation merlons along outer top edge
                val merlonCount = max(2, (segLen / 1.15f).toInt())
                for (mi in 0 until merlonCount) {
                    val f = (mi + 0.5f) / merlonCount - 0.5f
                    val mPosX = if (isHoriz) mx + f * segLen else mx
                    val mPosZ = if (isHoriz) mz else mz + f * segLen
                    val mw = if (isHoriz) 0.58f else 0.34f
                    val md = if (isHoriz) 0.34f else 0.58f
                    addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, mPosX, base + wallH + 0.12f, mPosZ, mw, 0.48f, md, 0.95f, 0.93f, 0.89f)
                    addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, mPosX, base + wallH + 0.58f, mPosZ, mw + 0.08f, 0.09f, md + 0.08f, 0.98f, 0.96f, 0.92f)
                }
            }
        }

        /** Fortified corner watch bastion turret with dressed-stone corbelled gallery & steep slate spire. */
        fun addCornerBastion(lx: Float, lz: Float) {
            val (hLo, hHi) = terrainRange(lx, lz, 1.85f, 1.85f)
            val baseY = hHi + 0.06f
            val skirt = (baseY - hLo) + 1.05f
            setOrigin(lx, baseY, lz)

            // Broad chamfered octagonal stone base + red-brick & ashlar tower shaft
            addCylinder(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, -skirt, 0f, 1.72f, 1.54f, skirt + 1.35f, 8, 0.90f, 0.88f, 0.83f)
            addCylinder(MatId.WALL_BRICK, CustomWorldMat.NONE, 0f, 1.32f, 0f, 1.44f, 1.40f, 2.35f, 8, 0.96f, 0.94f, 0.92f)
            // Stone machicolation corbel ring & battlement watch gallery
            addCylinder(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, 3.62f, 0f, 1.42f, 1.66f, 0.38f, 8, 0.95f, 0.93f, 0.88f)
            addCylinder(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, 3.98f, 0f, 1.66f, 1.66f, 0.72f, 8, 0.96f, 0.94f, 0.89f)
            // 4 Dark embrasure arrow/musket slits around watch chamber
            for (i in 0 until 4) {
                val a = i * (PI.toFloat() * 0.5f)
                val sx = cos(a) * 1.42f
                val sz = sin(a) * 1.42f
                addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, sx, 2.15f, sz, 0.24f, 0.72f, 0.24f, 0.35f, 0.33f, 0.32f)
            }
            // Steep conical Anno charcoal-slate turret roof + gilded spike finial
            addCylinder(MatId.ROOF_SLATE, CustomWorldMat.NONE, 0f, 4.66f, 0f, 1.88f, 0.06f, 2.55f, 8, 0.94f, 0.96f, 1.0f)
            addEllipsoid(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, 0f, 7.22f, 0f, 0.14f, 0.14f, 0.14f, 3, 6)
            addCylinder(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, 0f, 7.34f, 0f, 0.04f, 0.015f, 0.52f, 6)

            resetOrigin()
            addShadowBlob(lx, lz, 2.6f)
        }

        /** Striped timber & canvas Anno Infantry Sentry Guard Box flanking the South Gate. */
        fun addSentryBox(lx: Float, lz: Float) {
            val y = terrainY(lx, lz) + 0.085f
            setOrigin(lx, y, lz)
            addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, -0.25f, 0f, 1.18f, 0.34f, 1.18f, 0.92f, 0.90f, 0.86f)
            addBox(MatId.TIMBER_BARN, CustomWorldMat.NONE, 0f, 0.08f, -0.44f, 1.04f, 1.98f, 0.14f, 0.86f, 0.78f, 0.66f)
            addBox(MatId.TIMBER_BARN, CustomWorldMat.NONE, -0.46f, 0.08f, 0f, 0.14f, 1.98f, 1.04f, 0.86f, 0.78f, 0.66f)
            addBox(MatId.TIMBER_BARN, CustomWorldMat.NONE, 0.46f, 0.08f, 0f, 0.14f, 1.98f, 1.04f, 0.86f, 0.78f, 0.66f)
            addGableRoof(MatId.TIMBER_DARK, MatId.ROOF_SLATE, 0f, 2.04f, 0f, 1.16f, 1.16f, 0.68f, overhang = 0.16f, alongZ = true, stoneParapet = false)
            resetOrigin()
        }

        /** Wooden swordsmanship training pell dummy with straw torso & leather-wrapped cross-arms (zero shields). */
        fun addTrainingDummy(lx: Float, lz: Float) {
            val y = terrainY(lx, lz) + 0.085f
            setOrigin(lx, y, lz)
            addCylinder(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0f, -0.10f, 0f, 0.24f, 0.18f, 0.26f, 8)
            addCylinder(MatId.TIMBER_BARN, CustomWorldMat.NONE, 0f, 0.14f, 0f, 0.09f, 0.08f, 1.56f, 6)
            addCylinder(MatId.WHEAT_GOLD, CustomWorldMat.NONE, 0f, 0.82f, 0f, 0.22f, 0.20f, 0.62f, 8, 0.90f, 0.82f, 0.56f)
            // Crimson leather target sash around straw torso for sword cuts
            addCylinder(MatId.CANVAS_COLOR, CustomWorldMat.NONE, 0f, 1.04f, 0f, 0.225f, 0.215f, 0.14f, 8, 0.74f, 0.18f, 0.16f)
            addBox(MatId.TIMBER_BARN, CustomWorldMat.NONE, 0f, 1.24f, 0f, 1.12f, 0.11f, 0.11f)
            addEllipsoid(MatId.WHEAT_GOLD, CustomWorldMat.NONE, 0f, 1.62f, 0f, 0.17f, 0.19f, 0.17f, 4, 7, 0.92f, 0.84f, 0.60f)
            resetOrigin()
            addShadowBlob(lx, lz, 0.65f)
        }

        /** Pure Sword-Only Infantry Weapon Rack holding gleaming steel broadswords (ZERO shields, ZERO spears). */
        fun addSwordRack(lx: Float, lz: Float) {
            val y = terrainY(lx, lz) + 0.085f
            setOrigin(lx, y, lz)
            addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0f, 0f, -0.92f, 0.44f, 1.14f, 0.10f)
            addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0f, 0f, 0.92f, 0.44f, 1.14f, 0.10f)
            addBox(MatId.TIMBER_BARN, CustomWorldMat.NONE, 0f, 0.20f, 0f, 0.36f, 0.08f, 1.90f)
            addBox(MatId.TIMBER_BARN, CustomWorldMat.NONE, 0f, 0.92f, 0f, 0.20f, 0.08f, 1.90f)
            // 7 Upright Steel Broadswords with gilded pommels, leather grips & gilded crossguards!
            for (k in -3..3) {
                val rz = k * 0.24f
                // Pointed steel blade resting upright on lower rack rail
                addCylinder(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0.05f, 0.28f, rz, 0.012f, 0.026f, 0.78f, 5, 0.90f, 0.92f, 0.97f)
                // Gilded crossguard resting cleanly above upper timber rail
                addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, 0.05f, 1.04f, rz, 0.04f, 0.038f, 0.19f)
                // Dark leather grip + gilded pommel
                addCylinder(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0.05f, 1.07f, rz, 0.020f, 0.018f, 0.18f, 5, 0.34f, 0.24f, 0.18f)
                addEllipsoid(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, 0.05f, 1.27f, rz, 0.032f, 0.032f, 0.032f, 3, 5)
            }
            resetOrigin()
        }

        /** Wrought-iron Anno 1800 gas street lamp illuminating the garrison compound. */
        fun addStreetLamp(lx: Float, lz: Float) {
            val y = terrainY(lx, lz) + 0.085f
            setOrigin(lx, y, lz)
            addCylinder(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0f, -0.20f, 0f, 0.22f, 0.14f, 0.52f, 7)
            addCylinder(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0f, 0.30f, 0f, 0.075f, 0.055f, 2.35f, 6)
            addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0f, 2.60f, 0f, 0.36f, 0.08f, 0.36f)
            addBox(MatId.CANVAS_COLOR, CustomWorldMat.NONE, 0f, 2.68f, 0f, 0.28f, 0.38f, 0.28f, 1.0f, 0.92f, 0.68f)
            addCylinder(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0f, 3.06f, 0f, 0.24f, 0.03f, 0.22f, 6)
            resetOrigin()
        }

        /** Multi-lobe European courtyard shade oak outside the garrison perimeter. */
        fun addCourtyardOak(lx: Float, lz: Float, scale: Float, seed: Int) {
            val y = terrainY(lx, lz)
            setOrigin(lx, y, lz)
            addCylinder(MatId.TREE_BARK, CustomWorldMat.NONE, 0f, -0.35f, 0f, 0.34f * scale, 0.21f * scale, 2.15f * scale, 7)
            val lobes = arrayOf(
                floatArrayOf(0f, 3.45f, 0f, 1.85f, 1.48f, 1.85f),
                floatArrayOf(-1.05f, 2.75f, 0.55f, 1.32f, 1.08f, 1.28f),
                floatArrayOf(1.12f, 2.82f, 0.42f, 1.30f, 1.05f, 1.26f),
                floatArrayOf(0.25f, 2.95f, -1.02f, 1.28f, 1.06f, 1.24f),
                floatArrayOf(-0.62f, 3.85f, -0.35f, 1.15f, 0.96f, 1.15f),
                floatArrayOf(0.58f, 3.92f, 0.38f, 1.08f, 0.92f, 1.08f)
            )
            val shade = 0.88f + ((seed * 37) % 19) * 0.01f
            for (lb in lobes) {
                addEllipsoid(
                    MatId.TREE_LEAVES, CustomWorldMat.NONE,
                    lb[0] * scale, lb[1] * scale, lb[2] * scale,
                    lb[3] * scale, lb[4] * scale, lb[5] * scale,
                    latSegs = 4, lonSegs = 7,
                    r = 0.88f * shade, g = 0.96f * shade, b = 0.82f * shade,
                    botAO = 0.68f, topAO = 1.06f
                )
            }
            resetOrigin()
            addShadowBlob(lx, lz, 2.95f * scale)
        }

        fun addShadowBlob(lx: Float, lz: Float, radius: Float) {
            val wx = ox + lx; val wz = oz + lz
            val y = renderedTerrainY(wx, wz) + 0.105f
            val r = radius
            if (shadowSize + 30 > shadowArr.size) {
                shadowArr = shadowArr.copyOf(shadowArr.size * 2)
            }
            fun push(px: Float, py: Float, pz: Float, u: Float, v: Float) {
                shadowArr[shadowSize++] = px
                shadowArr[shadowSize++] = py
                shadowArr[shadowSize++] = pz
                shadowArr[shadowSize++] = u
                shadowArr[shadowSize++] = v
            }
            push(wx - r, y, wz - r, -1f, -1f)
            push(wx - r, y, wz + r, -1f, 1f)
            push(wx + r, y, wz + r, 1f, 1f)
            push(wx - r, y, wz - r, -1f, -1f)
            push(wx + r, y, wz + r, 1f, 1f)
            push(wx + r, y, wz - r, 1f, -1f)
        }

        fun build(): WorldBarracksData {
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
            return WorldBarracksData(
                matChunks = chunks,
                shadowVerts = shadowArr.copyOf(shadowSize)
            )
        }
    }

    // =========================================================================
    // MASTER ANNO 1800 ROYAL GARRISON BARRACKS BUILDER ("아노 병영")
    // =========================================================================
    fun buildBarracks(): WorldBarracksData {
        val m = BarracksMeshBuilder(WorldGeography.BARRACKS_X, WorldGeography.BARRACKS_Z)

        // ---------------------------------------------------------------------
        // 1. TERRAIN-CONFORMING DRILL COURTYARD & COBBLESTONE MARCHING LANES
        // ---------------------------------------------------------------------
        m.addGarrisonCourtyard(-16.6f, 16.6f, -13.6f, 13.6f)

        // ---------------------------------------------------------------------
        // 2. CRENELLATED FORTRESS PERIMETER CURTAIN WALLS & 4 CORNER BASTIONS
        // ---------------------------------------------------------------------
        val wallX = 15.6f
        val wallZNorth = -12.6f
        val wallZSouth = 12.6f
        m.addCurtainWallSegment(-wallX, wallZNorth, wallX, wallZNorth, 2.25f)
        m.addCurtainWallSegment(-wallX, wallZNorth, -wallX, wallZSouth, 2.15f)
        m.addCurtainWallSegment(wallX, wallZNorth, wallX, wallZSouth, 2.15f)
        // South curtain walls flanking the grand central Gatehouse (gap at x ∈ [-4.6, +4.6])
        m.addCurtainWallSegment(-wallX, wallZSouth, -4.6f, wallZSouth, 2.15f)
        m.addCurtainWallSegment(4.6f, wallZSouth, wallX, wallZSouth, 2.15f)

        // 4 Octagonal Corner Watch Bastions with steep slate roofs
        m.addCornerBastion(-wallX, wallZNorth)
        m.addCornerBastion(wallX, wallZNorth)
        m.addCornerBastion(-wallX, wallZSouth)
        m.addCornerBastion(wallX, wallZSouth)

        // ---------------------------------------------------------------------
        // 3. GRAND FORTIFIED SOUTH GATEHOUSE (Twin Towers, Portcullis & Crest!)
        // ---------------------------------------------------------------------
        run {
            val (gLo, gHi) = m.terrainRange(0f, wallZSouth, 5.2f, 2.6f)
            val gBase = gHi + 0.06f
            val gSkirt = (gBase - gLo) + 1.05f
            m.setOrigin(0f, gBase, wallZSouth)

            // Twin flanking red-brick & ashlar stone gatehouse towers (x = ±3.35)
            for (sx in floatArrayOf(-1f, 1f)) {
                val tx = sx * 3.35f
                m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, tx, -gSkirt, 0f, 2.68f, gSkirt + 1.42f, 3.08f, 0.92f, 0.90f, 0.85f)
                m.addBox(MatId.WALL_BRICK, CustomWorldMat.NONE, tx, 1.40f, 0f, 2.42f, 2.95f, 2.82f)
                m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, tx, 4.30f, 0f, 2.74f, 0.28f, 3.14f, 0.95f, 0.93f, 0.88f)
                // Stone corner quoins
                for (qx in floatArrayOf(-1.14f, 1.14f)) {
                    for (qz in floatArrayOf(-1.34f, 1.34f)) {
                        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, tx + qx, 1.38f, qz, 0.24f, 2.96f, 0.24f)
                    }
                }
                // Tall watch slit window & steep charcoal-slate hipped gable cap
                m.addBarracksWindow(tx, 2.35f, 1.41f, 0.72f, 1.18f, 0)
                m.addGableRoof(MatId.WALL_BRICK, MatId.ROOF_SLATE, tx, 4.56f, 0f, 2.58f, 2.96f, 1.72f, overhang = 0.26f, alongZ = true, stoneParapet = true)
                // Tall crimson-and-gold garrison banner hanging down each gate tower front!
                m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, tx, 4.05f, 1.56f, 1.18f, 0.07f, 0.07f)
                m.addBox(MatId.CANVAS_COLOR, CustomWorldMat.NONE, tx, 2.15f, 1.54f, 0.96f, 1.90f, 0.05f, 0.76f, 0.16f, 0.16f)
                m.addBox(MatId.CANVAS_COLOR, CustomWorldMat.NONE, tx, 2.92f, 1.58f, 0.44f, 0.42f, 0.03f, 0.94f, 0.78f, 0.24f)
            }

            // Overhead stone & brick gatehouse bridge spanning the 4.2m wide archway
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, 2.72f, 0f, 4.55f, 0.42f, 2.62f, 0.94f, 0.92f, 0.87f)
            m.addBox(MatId.WALL_BRICK, CustomWorldMat.NONE, 0f, 3.12f, 0f, 4.45f, 1.18f, 2.44f)
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, 4.26f, 0f, 4.65f, 0.22f, 2.72f, 0.96f, 0.94f, 0.89f)
            // Crenellated merlons across the gatehouse bridge parapet
            for (mx in floatArrayOf(-1.65f, -0.55f, 0.55f, 1.65f)) {
                m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, mx, 4.48f, 1.16f, 0.62f, 0.56f, 0.34f, 0.96f, 0.94f, 0.90f)
                m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, mx, 4.48f, -1.16f, 0.62f, 0.56f, 0.34f, 0.96f, 0.94f, 0.90f)
            }
            // Gilded Royal Crown & Crimson Shield Emblem over the main gate arch!
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, 0f, 3.22f, 1.28f, 1.12f, 0.98f, 0.14f)
            m.addBox(MatId.CANVAS_COLOR, CustomWorldMat.NONE, 0f, 3.32f, 1.34f, 0.86f, 0.74f, 0.08f, 0.76f, 0.16f, 0.16f)
            m.addEllipsoid(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, 0f, 3.68f, 1.40f, 0.24f, 0.24f, 0.10f, 3, 6)

            // Raised dark wrought-iron portcullis grille teeth hanging cleanly at top of archway
            m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0f, 2.18f, 0.72f, 4.05f, 0.10f, 0.09f)
            m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0f, 2.54f, 0.72f, 4.05f, 0.10f, 0.09f)
            for (gi in -4..4) {
                m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, gi * 0.44f, 1.98f, 0.72f, 0.07f, 0.76f, 0.07f)
            }
            // Heavy open iron-studded oak gate doors folded flat against inside of gatehouse passage
            for (sx in floatArrayOf(-1f, 1f)) {
                m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, sx * 1.96f, 0.06f, -0.55f, 0.16f, 2.55f, 1.48f, 0.68f, 0.58f, 0.48f)
            }
            m.resetOrigin()
            m.addShadowBlob(0f, wallZSouth, 4.4f)
        }

        // Flanking stone approach bollards & Sentry Guard Boxes inside the South Gate
        m.resetOrigin()
        for (sx in floatArrayOf(-1f, 1f)) {
            val by = m.terrainY(sx * 3.15f, 15.6f) + 0.085f
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, sx * 3.15f, by - 0.35f, 15.6f, 0.48f, 0.96f, 0.48f, 0.92f, 0.90f, 0.85f)
            m.addEllipsoid(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, sx * 3.15f, by + 0.66f, 15.6f, 0.16f, 0.16f, 0.16f, 3, 6)
            m.addSentryBox(sx * 5.65f, 10.6f)
        }

        // ---------------------------------------------------------------------
        // 4. MONUMENTAL 2-STORY ANNO 1800 MAIN BARRACKS HALL & WATCH BELL TOWER
        // ---------------------------------------------------------------------
        val hallZ = -7.6f
        val mainW = 15.6f; val mainD = 5.6f
        val wingW = 3.8f; val wingD = 7.4f; val wingX = 7.6f
        val portW = 4.4f; val portD = 7.0f

        val (hLo, hHi) = m.terrainRange(0f, hallZ, 9.8f, 4.4f)
        val baseY = hHi + 0.08f
        val skirt = (baseY - hLo) + 1.15f
        val plinthTop = 0.56f
        val groundH = 2.12f
        val upperH = 2.26f
        val eaveY = plinthTop + groundH + upperH // 4.94f

        m.setOrigin(0f, baseY, hallZ)

        // A. Deep dressed-ashlar stone foundation plinth
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, -skirt, 0f, mainW + 0.56f, skirt + plinthTop, mainD + 0.56f, 0.93f, 0.91f, 0.86f, uScale = 4.8f, vScale = 0.85f)
        for (sx in floatArrayOf(-1f, 1f)) {
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, sx * wingX, -skirt, 0.48f, wingW + 0.48f, skirt + plinthTop, wingD + 0.48f, 0.93f, 0.91f, 0.86f, uScale = 2.4f, vScale = 0.85f)
        }
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, -skirt, 0.52f, portW + 0.48f, skirt + plinthTop + 0.04f, portD + 0.48f, 0.95f, 0.93f, 0.88f, uScale = 2.4f, vScale = 0.85f)

        // B. Ground Floor: Authentic Anno 1800 Red Brick Garrison Masonry
        m.addBox(MatId.WALL_BRICK, CustomWorldMat.NONE, 0f, plinthTop, 0f, mainW, groundH, mainD, uScale = 4.6f, vScale = 0.95f)
        for (sx in floatArrayOf(-1f, 1f)) {
            m.addBox(MatId.WALL_BRICK, CustomWorldMat.NONE, sx * wingX, plinthTop, 0.48f, wingW, groundH, wingD, uScale = 2.0f, vScale = 0.95f)
        }
        m.addBox(MatId.WALL_BRICK, CustomWorldMat.NONE, 0f, plinthTop, 0.52f, portW, groundH, portD, uScale = 2.0f, vScale = 0.95f)

        // Dressed-stone belt course separating ground barracks from upper officer floor
        val beltY = plinthTop + groundH
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, beltY - 0.08f, 0f, mainW + 0.36f, 0.20f, mainD + 0.36f)
        for (sx in floatArrayOf(-1f, 1f)) {
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, sx * wingX, beltY - 0.08f, 0.48f, wingW + 0.32f, 0.20f, wingD + 0.32f)
        }
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, beltY - 0.08f, 0.52f, portW + 0.34f, 0.22f, portD + 0.34f)

        // C. Upper Officer Quarters Floor: Warm Anno Cream Plaster with Dressed-Stone Corner Pilasters
        m.addBox(MatId.WALL_CREAM, CustomWorldMat.NONE, 0f, beltY + 0.08f, 0f, mainW, upperH, mainD, uScale = 4.4f, vScale = 1.0f)
        for (sx in floatArrayOf(-1f, 1f)) {
            m.addBox(MatId.WALL_CREAM, CustomWorldMat.NONE, sx * wingX, beltY + 0.08f, 0.48f, wingW, upperH + 0.16f, wingD, uScale = 1.8f, vScale = 1.0f)
            for (cx in floatArrayOf(-wingW * 0.48f, wingW * 0.48f)) {
                for (cz in floatArrayOf(-wingD * 0.48f, wingD * 0.48f)) {
                    m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, sx * wingX + cx, plinthTop, 0.48f + cz, 0.28f, groundH + upperH + 0.18f, 0.28f)
                }
            }
        }
        m.addBox(MatId.WALL_CREAM, CustomWorldMat.NONE, 0f, beltY + 0.08f, 0.52f, portW, upperH + 0.34f, portD, uScale = 1.8f, vScale = 1.05f)
        m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0f, eaveY - 0.04f, 0f, mainW + 0.28f, 0.16f, mainD + 0.28f)

        // D. Central Regimental Command Portal, Stone Columns & Inspection Balcony
        val portFrontZ = 0.52f + portD * 0.5f // 4.02f
        m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0f, plinthTop, portFrontZ + 0.04f, 1.98f, 1.92f, 0.18f, 0.68f, 0.58f, 0.50f)
        m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0f, plinthTop, portFrontZ + 0.12f, 0.12f, 1.92f, 0.08f)
        for (px in floatArrayOf(-1.52f, -1.12f, 1.12f, 1.52f)) {
            m.addCylinder(MatId.STONE_LIGHT, CustomWorldMat.NONE, px, plinthTop, portFrontZ + 0.48f, 0.17f, 0.15f, groundH - 0.04f, 10)
        }
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, beltY - 0.06f, portFrontZ + 0.42f, 3.65f, 0.22f, 1.08f, 0.96f, 0.94f, 0.90f)
        for (bx in floatArrayOf(-1.68f, -0.56f, 0.56f, 1.68f)) {
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, bx, beltY + 0.14f, portFrontZ + 0.86f, 0.18f, 0.68f, 0.18f)
        }
        m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0f, beltY + 0.76f, portFrontZ + 0.86f, 3.48f, 0.08f, 0.08f)
        for (ri in -6..6) {
            m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, ri * 0.26f, beltY + 0.16f, portFrontZ + 0.86f, 0.045f, 0.60f, 0.045f)
        }
        m.addBarracksWindow(0f, beltY + 0.28f, portFrontZ + 0.02f, 1.44f, 1.62f, 0)
        // Gilded Regimental Eagle/Sun Medallion in pediment gable
        m.addCylinder(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, 0f, eaveY + 1.24f, portFrontZ + 0.12f, 0.42f, 0.42f, 0.10f, 12)

        // E. Rhythmic Casement Windows across Main Hall & Flanking Officer Wings
        for (wx in floatArrayOf(-4.55f, -2.95f, 2.95f, 4.55f)) {
            m.addBarracksWindow(wx, plinthTop + 0.48f, mainD * 0.5f, 0.88f, 1.12f, 0)
            m.addBarracksWindow(wx, beltY + 0.46f, mainD * 0.5f, 0.92f, 1.32f, 0)
            m.addBarracksWindow(wx, plinthTop + 0.48f, -mainD * 0.5f, 0.88f, 1.12f, 1)
            m.addBarracksWindow(wx, beltY + 0.46f, -mainD * 0.5f, 0.92f, 1.32f, 1)
        }
        for (sx in floatArrayOf(-1f, 1f)) {
            val wcx = sx * wingX
            m.addBarracksWindow(wcx, plinthTop + 0.48f, 0.48f + wingD * 0.5f, 1.28f, 1.14f, 0)
            m.addBarracksWindow(wcx, beltY + 0.46f, 0.48f + wingD * 0.5f, 1.32f, 1.36f, 0)
            m.addBarracksWindow(wcx, plinthTop + 0.48f, 0.48f - wingD * 0.5f, 1.18f, 1.12f, 1)
            m.addBarracksWindow(wcx, beltY + 0.46f, 0.48f - wingD * 0.5f, 1.24f, 1.34f, 1)
            val sideFace = if (sx > 0f) 2 else 3
            val sideX = wcx + sx * wingW * 0.5f
            for (wz in floatArrayOf(-1.55f, 0.48f, 2.52f)) {
                m.addBarracksWindow(sideX, plinthTop + 0.48f, wz, 0.90f, 1.10f, sideFace)
                m.addBarracksWindow(sideX, beltY + 0.46f, wz, 0.94f, 1.30f, sideFace)
            }
        }

        // F. Steep Charcoal-Slate Gable Roofs, 6 Attic Dormers & 4 Brick Chimneys
        m.addGableRoof(MatId.WALL_CREAM, MatId.ROOF_SLATE, 0f, eaveY, 0f, mainW, mainD, 2.68f, overhang = 0.44f, alongZ = false, stoneParapet = true)
        for (sx in floatArrayOf(-1f, 1f)) {
            m.addGableRoof(MatId.WALL_CREAM, MatId.ROOF_SLATE, sx * wingX, eaveY + 0.16f, 0.48f, wingW, wingD, 2.32f, overhang = 0.36f, alongZ = true, stoneParapet = true)
        }
        m.addGableRoof(MatId.WALL_CREAM, MatId.ROOF_SLATE, 0f, eaveY + 0.34f, 0.52f, portW, portD, 2.52f, overhang = 0.38f, alongZ = true, stoneParapet = true)

        for (dx in floatArrayOf(-4.55f, -2.95f, 2.95f, 4.55f)) {
            val dz = 1.88f
            m.addBox(MatId.WALL_CREAM, CustomWorldMat.NONE, dx, eaveY + 0.56f, dz, 0.88f, 0.90f, 1.12f)
            m.addGableRoof(MatId.WALL_CREAM, MatId.ROOF_SLATE, dx, eaveY + 1.44f, dz, 0.88f, 1.12f, 0.60f, overhang = 0.15f, alongZ = true, stoneParapet = false)
            m.addBox(MatId.ROOF_SLATE, CustomWorldMat.NONE, dx, eaveY + 0.70f, dz + 0.57f, 0.46f, 0.60f, 0.06f, 0.22f, 0.27f, 0.34f)
        }
        for (chX in floatArrayOf(-5.6f, -3.4f, 3.4f, 5.6f)) {
            val chZ = -1.68f
            m.addBox(MatId.WALL_BRICK, CustomWorldMat.NONE, chX, eaveY + 0.4f, chZ, 0.70f, 3.12f, 0.70f)
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, chX, eaveY + 3.48f, chZ, 0.88f, 0.18f, 0.88f)
            m.addCylinder(MatId.ROOF_TERRACOTTA, CustomWorldMat.NONE, chX - 0.15f, eaveY + 3.64f, chZ, 0.10f, 0.085f, 0.32f, 7)
            m.addCylinder(MatId.ROOF_TERRACOTTA, CustomWorldMat.NONE, chX + 0.15f, eaveY + 3.64f, chZ, 0.10f, 0.085f, 0.32f, 7)
        }

        // G. Tall Garrison Watch & Signal Bell Tower with Verdigris Copper Cupola + Royal Standard!
        val towerZ = 0.12f
        val towerBaseY = eaveY + 1.38f
        val shaftW = 2.48f
        val shaftH = 3.15f
        val watchTopY = towerBaseY + shaftH

        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, towerBaseY, towerZ, shaftW + 0.28f, 0.78f, shaftW + 0.28f)
        m.addBox(MatId.WALL_BRICK, CustomWorldMat.NONE, 0f, towerBaseY + 0.74f, towerZ, shaftW, shaftH * 0.52f, shaftW, uScale = 1.5f, vScale = 0.95f)
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, towerBaseY + 0.74f + shaftH * 0.50f, towerZ, shaftW + 0.24f, 0.16f, shaftW + 0.24f)
        m.addBox(MatId.WALL_CREAM, CustomWorldMat.NONE, 0f, towerBaseY + 0.74f + shaftH * 0.52f, towerZ, shaftW, shaftH * 0.48f, shaftW, uScale = 1.5f, vScale = 0.90f)
        for (qx in floatArrayOf(-1f, 1f)) {
            for (qz in floatArrayOf(-1f, 1f)) {
                m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, qx * (shaftW * 0.48f), towerBaseY + 0.72f, towerZ + qz * (shaftW * 0.48f), 0.24f, shaftH, 0.24f)
            }
        }
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, watchTopY - 0.06f, towerZ, shaftW + 0.46f, 0.24f, shaftW + 0.46f)

        // Open octagonal watch-bell gallery + hung brass alarm bell
        val galleryY = watchTopY + 0.16f
        val galleryH = 1.32f
        m.addCylinder(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, galleryY - 0.02f, towerZ, 1.12f, 1.08f, 0.20f, 8)
        for (i in 0 until 8) {
            val a = (i.toFloat() / 8f) * TWO_PI + (PI.toFloat() / 8f)
            m.addCylinder(MatId.STONE_LIGHT, CustomWorldMat.NONE, cos(a) * 0.90f, galleryY + 0.14f, towerZ + sin(a) * 0.90f, 0.11f, 0.09f, galleryH, 6)
        }
        m.addCylinder(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, 0f, galleryY + 0.46f, towerZ, 0.34f, 0.18f, 0.50f, 10)

        // Verdigris green-copper baroque command dome + tall golden garrison spire + crimson banner
        val domeY = galleryY + galleryH + 0.10f
        m.addCylinder(MatId.ROOF_COPPER, CustomWorldMat.NONE, 0f, domeY - 0.04f, towerZ, 1.28f, 1.22f, 0.22f, 8)
        m.addCylinder(MatId.ROOF_COPPER, CustomWorldMat.NONE, 0f, domeY + 0.16f, towerZ, 1.26f, 0.74f, 0.88f, 8)
        m.addEllipsoid(MatId.ROOF_COPPER, CustomWorldMat.NONE, 0f, domeY + 0.48f, towerZ, 1.16f, 0.54f, 1.16f, 5, 8)
        m.addCylinder(MatId.ROOF_COPPER, CustomWorldMat.NONE, 0f, domeY + 0.96f, towerZ, 0.56f, 0.04f, 1.85f, 8)
        m.addEllipsoid(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, 0f, domeY + 2.84f, towerZ, 0.17f, 0.17f, 0.17f, 4, 7)
        m.addCylinder(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, 0f, domeY + 2.96f, towerZ, 0.05f, 0.02f, 1.55f, 6)
        // High crimson-and-gold pennant streaming east from the watchtower peak!
        m.addBox(MatId.CANVAS_COLOR, CustomWorldMat.NONE, 0.68f, domeY + 3.82f, towerZ, 1.28f, 0.58f, 0.05f, 0.78f, 0.16f, 0.16f)
        m.addBox(MatId.CANVAS_COLOR, CustomWorldMat.NONE, 0.58f, domeY + 3.98f, towerZ + 0.03f, 0.46f, 0.24f, 0.03f, 0.96f, 0.80f, 0.24f)

        m.resetOrigin()

        // ---------------------------------------------------------------------
        // 5. WEST WING: ARMOURY, BLACKSMITH FORGE, WEAPON RACKS & SUPPLY YARD
        // ---------------------------------------------------------------------
        run {
            val ax = -11.4f; val az = 2.0f
            val aw = 4.6f; val ad = 8.4f
            val (aLo, aHi) = m.terrainRange(ax, az, aw * 0.55f, ad * 0.55f)
            val aBase = aHi + 0.06f
            val aSkirt = (aBase - aLo) + 0.95f
            m.setOrigin(ax, aBase, az)

            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, -aSkirt, 0f, aw + 0.42f, aSkirt + 0.46f, ad + 0.42f, 0.92f, 0.90f, 0.85f)
            m.addBox(MatId.WALL_BRICK, CustomWorldMat.NONE, 0f, 0.44f, 0f, aw, 2.38f, ad, uScale = 2.8f, vScale = 1.0f)
            // Dark timber corner braces & overhanging eaves beam
            for (cz in floatArrayOf(-ad * 0.48f, 0f, ad * 0.48f)) {
                m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, aw * 0.5f, 0.44f, cz, 0.18f, 2.38f, 0.22f)
            }
            // Wide double iron-strapped armoury cargo doors facing East (+X toward parade ground)
            m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, aw * 0.5f + 0.04f, 0.46f, 0f, 0.16f, 1.98f, 2.15f, 0.65f, 0.56f, 0.46f)
            m.addBarracksWindow(aw * 0.5f, 0.96f, -2.65f, 0.92f, 1.08f, 2)
            m.addBarracksWindow(aw * 0.5f, 0.96f, 2.65f, 0.92f, 1.08f, 2)
            // Warm terracotta pitched roof + heavy brick blacksmith forge chimney
            m.addGableRoof(MatId.WALL_BRICK, MatId.ROOF_TERRACOTTA, 0f, 2.80f, 0f, aw, ad, 1.85f, overhang = 0.36f, alongZ = true, stoneParapet = true)
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, -1.35f, 0.44f, -2.25f, 1.08f, 4.95f, 1.08f, 0.84f, 0.82f, 0.78f)
            m.addBox(MatId.WALL_BRICK, CustomWorldMat.NONE, -1.35f, 5.36f, -2.25f, 0.88f, 0.85f, 0.88f)
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.NONE, -1.35f, 6.20f, -2.25f, 1.04f, 0.16f, 1.04f)
            m.resetOrigin()

            // Outdoor pure sword-only racks + wooden ration crates along the Armoury front!
            m.addSwordRack(-8.45f, -0.6f)
            m.addSwordRack(-8.45f, 4.4f)
            val supplyY = m.terrainY(-8.3f, 7.6f) + 0.085f
            m.setOrigin(-8.3f, supplyY, 7.6f)
            m.addBox(MatId.TIMBER_BARN, CustomWorldMat.NONE, -0.45f, 0f, 0f, 0.95f, 0.86f, 0.95f, 0.88f, 0.78f, 0.64f)
            m.addBox(MatId.TIMBER_BARN, CustomWorldMat.NONE, 0.55f, 0f, -0.25f, 0.82f, 0.74f, 0.82f, 0.84f, 0.74f, 0.60f)
            m.addBox(MatId.TIMBER_BARN, CustomWorldMat.NONE, -0.15f, 0.84f, -0.10f, 0.72f, 0.68f, 0.72f, 0.90f, 0.80f, 0.66f)
            m.resetOrigin()
        }

        // ---------------------------------------------------------------------
        // 6. EAST WING: INFANTRY COMMAND TENT & MELEE SWORDSMANSHIP TRAINING YARD
        // ---------------------------------------------------------------------
        run {
            val tx = 9.4f; val tz = -0.2f
            val ty = m.terrainY(tx, tz) + 0.085f
            m.setOrigin(tx, ty, tz)
            // Wooden campaign platform deck
            m.addBox(MatId.TIMBER_BARN, CustomWorldMat.NONE, 0f, -0.18f, 0f, 4.4f, 0.28f, 5.2f, 0.84f, 0.74f, 0.60f)
            // Corner timber tent poles + cream canvas walls + crimson campaign marquee roof
            for (px in floatArrayOf(-1.90f, 1.90f)) {
                for (pz in floatArrayOf(-2.25f, 2.25f)) {
                    m.addCylinder(MatId.TIMBER_DARK, CustomWorldMat.NONE, px, 0.08f, pz, 0.07f, 0.06f, 2.05f, 6)
                }
            }
            m.addBox(MatId.CANVAS_COLOR, CustomWorldMat.NONE, 1.88f, 0.10f, 0f, 0.08f, 1.92f, 4.50f, 0.94f, 0.90f, 0.82f)
            m.addBox(MatId.CANVAS_COLOR, CustomWorldMat.NONE, 0f, 0.10f, -2.22f, 3.80f, 1.92f, 0.08f, 0.94f, 0.90f, 0.82f)
            val tw = 4.15f; val td = 4.90f; val eY = 2.02f; val rY = 3.36f
            m.addQuad(MatId.CANVAS_COLOR, CustomWorldMat.NONE, -tw * 0.5f, eY, td * 0.5f, 0f, 1f, -tw * 0.5f, eY, -td * 0.5f, 2f, 1f, 0f, rY, -td * 0.5f, 2f, 0f, 0f, rY, td * 0.5f, 0f, 0f, 0.76f, 0.18f, 0.18f)
            m.addQuad(MatId.CANVAS_COLOR, CustomWorldMat.NONE, tw * 0.5f, eY, -td * 0.5f, 0f, 1f, tw * 0.5f, eY, td * 0.5f, 2f, 1f, 0f, rY, td * 0.5f, 2f, 0f, 0f, rY, -td * 0.5f, 0f, 0f, 0.76f, 0.18f, 0.18f)
            m.addTri(MatId.CANVAS_COLOR, CustomWorldMat.NONE, -tw * 0.5f, eY, td * 0.5f, 0f, 1f, tw * 0.5f, eY, td * 0.5f, 1f, 1f, 0f, rY, td * 0.5f, 0.5f, 0f, 0.94f, 0.90f, 0.82f)
            m.addTri(MatId.CANVAS_COLOR, CustomWorldMat.NONE, tw * 0.5f, eY, -td * 0.5f, 0f, 1f, -tw * 0.5f, eY, -td * 0.5f, 1f, 1f, 0f, rY, -td * 0.5f, 0.5f, 0f, 0.94f, 0.90f, 0.82f)
            for (fz in floatArrayOf(-2.38f, 2.38f)) {
                m.addCylinder(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, 0f, rY - 0.04f, fz, 0.05f, 0.02f, 0.48f, 6)
                m.addEllipsoid(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, 0f, rY + 0.44f, fz, 0.11f, 0.11f, 0.11f, 3, 6)
            }
            // Tactical infantry formation table inside the open-west command tent
            m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0f, 0.82f, 0f, 1.48f, 0.10f, 2.15f, 0.68f, 0.56f, 0.44f)
            m.addBox(MatId.CANVAS_COLOR, CustomWorldMat.NONE, 0f, 0.92f, 0f, 1.12f, 0.03f, 1.65f, 0.94f, 0.89f, 0.76f)
            for (lx in floatArrayOf(-0.58f, 0.58f)) {
                for (lz in floatArrayOf(-0.88f, 0.88f)) {
                    m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, lx, 0.08f, lz, 0.10f, 0.76f, 0.10f)
                }
            }
            m.resetOrigin()
            m.addShadowBlob(tx, tz, 3.2f)
        }

        // Expanded Pure Infantry Swordsmanship Training Yard (6 Wooden Pell Dummies + Sword-Only Racks!)
        // (Animated sword-swinging trainees are rendered live at 60fps in front of every dummy!)
        m.addSwordRack(13.6f, -1.8f)
        m.addSwordRack(13.6f, 1.6f)
        for (dx in floatArrayOf(8.0f, 10.6f, 13.2f)) {
            m.addTrainingDummy(dx, 5.2f)
            m.addTrainingDummy(dx, 8.2f)
        }

        // ---------------------------------------------------------------------
        // 7. CENTRAL PARADE SQUARE: ROYAL FLAGSTAFF
        //    (Animated sword-only infantry platoons & commander rendered live!)
        // ---------------------------------------------------------------------
        // Octagonal Stone Ceremonial Flagstaff Dais (x = 0, z = +1.8)
        run {
            val fy = m.terrainY(0f, 1.8f) + 0.085f
            m.setOrigin(0f, fy, 1.8f)
            m.addCylinder(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, -0.35f, 0f, 1.56f, 1.44f, 0.68f, 8, 0.95f, 0.93f, 0.88f)
            m.addCylinder(MatId.STONE_LIGHT, CustomWorldMat.NONE, 0f, 0.32f, 0f, 0.92f, 0.76f, 0.52f, 8, 0.97f, 0.95f, 0.91f)
            m.addCylinder(MatId.TIMBER_BARN, CustomWorldMat.NONE, 0f, 0.80f, 0f, 0.085f, 0.052f, 6.85f, 7, 0.92f, 0.88f, 0.80f)
            m.addEllipsoid(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, 0f, 7.68f, 0f, 0.15f, 0.15f, 0.15f, 4, 7)
            // Grand fluttering Royal Crimson & Gold Infantry Regimental Standard!
            m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0.92f, 7.22f, 0f, 1.86f, 0.06f, 0.06f)
            m.addBox(MatId.CANVAS_COLOR, CustomWorldMat.NONE, 0.95f, 5.76f, 0f, 1.72f, 1.44f, 0.05f, 0.78f, 0.16f, 0.16f)
            m.addBox(MatId.CANVAS_COLOR, CustomWorldMat.NONE, 0.95f, 6.28f, 0.03f, 0.72f, 0.44f, 0.03f, 0.96f, 0.80f, 0.24f)
            m.resetOrigin()
            m.addShadowBlob(0f, 1.8f, 1.85f)
        }

        // ---------------------------------------------------------------------
        // 8. GARRISON GAS LAMPS & PERIMETER EUROPEAN SHADE OAKS
        // ---------------------------------------------------------------------
        val lamps = arrayOf(
            floatArrayOf(-3.1f, 11.2f), floatArrayOf(3.1f, 11.2f),
            floatArrayOf(-5.6f, 2.2f), floatArrayOf(5.6f, 2.2f),
            floatArrayOf(-3.4f, -2.6f), floatArrayOf(3.4f, -2.6f),
            floatArrayOf(-8.2f, -2.8f), floatArrayOf(8.2f, -2.8f)
        )
        for (lp in lamps) m.addStreetLamp(lp[0], lp[1])

        // 4 Lush European Shade Oaks framing the outer corners of the Garrison compound
        m.addCourtyardOak(-18.2f, 14.4f, 1.18f, 19)
        m.addCourtyardOak(18.2f, 14.4f, 1.22f, 37)
        m.addCourtyardOak(-18.2f, -14.2f, 1.15f, 53)
        m.addCourtyardOak(18.2f, -14.2f, 1.20f, 71)

        return m.build()
    }

    // =========================================================================
    // REAL-TIME ANIMATED SWORD-ONLY INFANTRY UNIT MESH & BARRACKS ROSTER
    // (100% Sword-Only: ZERO shields, ZERO spears! Full 60fps GPU sword swings!)
    // =========================================================================

    private class UnitMeshAcc {
        var data = FloatArray(1024 * VERTEX_FLOATS)
        var size = 0

        private fun ensure(floats: Int) {
            if (size + floats > data.size) {
                var next = data.size * 2
                while (next < size + floats) next *= 2
                data = data.copyOf(next)
            }
        }

        private fun pushV(
            px: Float, py: Float, pz: Float,
            nx: Float, ny: Float, nz: Float,
            u: Float, v: Float, bone: Int,
            r: Float, g: Float, b: Float
        ) {
            ensure(VERTEX_FLOATS)
            data[size++] = px; data[size++] = py; data[size++] = pz
            data[size++] = nx; data[size++] = ny; data[size++] = nz
            data[size++] = u; data[size++] = v + bone * 10f
            data[size++] = r; data[size++] = g; data[size++] = b
        }

        fun addTri(
            bone: Int,
            ax: Float, ay: Float, az: Float,
            bx: Float, by: Float, bz: Float,
            cx: Float, cy: Float, cz: Float,
            r: Float, g: Float, b: Float
        ) {
            val ux = bx - ax; val uy = by - ay; val uz = bz - az
            val vx = cx - ax; val vy = cy - ay; val vz = cz - az
            var nx = uy * vz - uz * vy
            var ny = uz * vx - ux * vz
            var nz = ux * vy - uy * vx
            val len = sqrt(nx * nx + ny * ny + nz * nz)
            if (len > 1e-6f) { nx /= len; ny /= len; nz /= len } else { ny = 1f }
            val lr = lin(r); val lg = lin(g); val lb = lin(b)
            pushV(ax, ay, az, nx, ny, nz, 0.25f, 0.25f, bone, lr, lg, lb)
            pushV(bx, by, bz, nx, ny, nz, 0.75f, 0.25f, bone, lr, lg, lb)
            pushV(cx, cy, cz, nx, ny, nz, 0.50f, 0.75f, bone, lr, lg, lb)
        }

        fun addQuad(
            bone: Int,
            ax: Float, ay: Float, az: Float,
            bx: Float, by: Float, bz: Float,
            cx: Float, cy: Float, cz: Float,
            dx: Float, dy: Float, dz: Float,
            r: Float, g: Float, b: Float
        ) {
            addTri(bone, ax, ay, az, bx, by, bz, cx, cy, cz, r, g, b)
            addTri(bone, ax, ay, az, cx, cy, cz, dx, dy, dz, r, g, b)
        }

        fun addBox(
            bone: Int,
            cx: Float, yBot: Float, cz: Float,
            w: Float, h: Float, d: Float,
            r: Float, g: Float, b: Float
        ) {
            val x0 = cx - w * 0.5f; val x1 = cx + w * 0.5f
            val y0 = yBot; val y1 = yBot + h
            val z0 = cz - d * 0.5f; val z1 = cz + d * 0.5f
            addQuad(bone, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, r, g, b)
            addQuad(bone, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, r, g, b)
            addQuad(bone, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, r, g, b)
            addQuad(bone, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, r, g, b)
            addQuad(bone, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, r, g, b)
            addQuad(bone, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, r * 0.82f, g * 0.82f, b * 0.82f)
        }

        fun addCylinder(
            bone: Int,
            cx: Float, yBot: Float, cz: Float,
            rBot: Float, rTop: Float, h: Float,
            segs: Int,
            r: Float, g: Float, b: Float,
            botAO: Float = 0.84f, topAO: Float = 1.0f
        ) {
            val lr = lin(r); val lg = lin(g); val lb = lin(b)
            val y0 = yBot; val y1 = yBot + h
            val dr = rBot - rTop
            val slant = sqrt(h * h + dr * dr).coerceAtLeast(1e-5f)
            val nyS = dr / slant; val nrS = h / slant
            for (i in 0 until segs) {
                val a0 = (i.toFloat() / segs) * TWO_PI
                val a1 = ((i + 1).toFloat() / segs) * TWO_PI
                val c0 = cos(a0); val s0 = sin(a0)
                val c1 = cos(a1); val s1 = sin(a1)
                val x0b = cx + c0 * rBot; val z0b = cz + s0 * rBot
                val x1b = cx + c1 * rBot; val z1b = cz + s1 * rBot
                val x1t = cx + c1 * rTop; val z1t = cz + s1 * rTop
                val x0t = cx + c0 * rTop; val z0t = cz + s0 * rTop
                pushV(x0b, y0, z0b, c0 * nrS, nyS, s0 * nrS, 0.2f, 0.8f, bone, lr * botAO, lg * botAO, lb * botAO)
                pushV(x1b, y0, z1b, c1 * nrS, nyS, s1 * nrS, 0.8f, 0.8f, bone, lr * botAO, lg * botAO, lb * botAO)
                pushV(x1t, y1, z1t, c1 * nrS, nyS, s1 * nrS, 0.8f, 0.2f, bone, lr * topAO, lg * topAO, lb * topAO)
                pushV(x0b, y0, z0b, c0 * nrS, nyS, s0 * nrS, 0.2f, 0.8f, bone, lr * botAO, lg * botAO, lb * botAO)
                pushV(x1t, y1, z1t, c1 * nrS, nyS, s1 * nrS, 0.8f, 0.2f, bone, lr * topAO, lg * topAO, lb * topAO)
                pushV(x0t, y1, z0t, c0 * nrS, nyS, s0 * nrS, 0.2f, 0.2f, bone, lr * topAO, lg * topAO, lb * topAO)
                if (rTop > 0.008f) {
                    pushV(cx, y1, cz, 0f, 1f, 0f, 0.5f, 0.5f, bone, lr * topAO, lg * topAO, lb * topAO)
                    pushV(x0t, y1, z0t, 0f, 1f, 0f, 0.5f, 0.5f, bone, lr * topAO, lg * topAO, lb * topAO)
                    pushV(x1t, y1, z1t, 0f, 1f, 0f, 0.5f, 0.5f, bone, lr * topAO, lg * topAO, lb * topAO)
                }
            }
        }

        /** Oriented tapered cylinder / limb segment connecting point A to point B. */
        fun addSegment(
            bone: Int,
            ax: Float, ay: Float, az: Float,
            bx: Float, by: Float, bz: Float,
            rA: Float, rB: Float,
            segs: Int,
            r: Float, g: Float, b: Float
        ) {
            val dx = bx - ax; val dy = by - ay; val dz = bz - az
            val len = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(1e-5f)
            val fx = dx / len; val fy = dy / len; val fz = dz / len
            val upX = if (abs(fy) < 0.92f) 0f else 1f
            val upY = if (abs(fy) < 0.92f) 1f else 0f
            val upZ = 0f
            var rx = upY * fz - upZ * fy
            var ry = upZ * fx - upX * fz
            var rz = upX * fy - upY * fx
            val rLen = sqrt(rx * rx + ry * ry + rz * rz).coerceAtLeast(1e-5f)
            rx /= rLen; ry /= rLen; rz /= rLen
            val ux = fy * rz - fz * ry
            val uy = fz * rx - fx * rz
            val uz = fx * ry - fy * rx
            val lr = lin(r); val lg = lin(g); val lb = lin(b)

            for (i in 0 until segs) {
                val a0 = (i.toFloat() / segs) * TWO_PI
                val a1 = ((i + 1).toFloat() / segs) * TWO_PI
                val c0 = cos(a0); val s0 = sin(a0)
                val c1 = cos(a1); val s1 = sin(a1)
                val n0x = rx * c0 + ux * s0; val n0y = ry * c0 + uy * s0; val n0z = rz * c0 + uz * s0
                val n1x = rx * c1 + ux * s1; val n1y = ry * c1 + uy * s1; val n1z = rz * c1 + uz * s1
                val p0x = ax + n0x * rA; val p0y = ay + n0y * rA; val p0z = az + n0z * rA
                val p1x = ax + n1x * rA; val p1y = ay + n1y * rA; val p1z = az + n1z * rA
                val p2x = bx + n1x * rB; val p2y = by + n1y * rB; val p2z = bz + n1z * rB
                val p3x = bx + n0x * rB; val p3y = by + n0y * rB; val p3z = bz + n0z * rB
                pushV(p0x, p0y, p0z, n0x, n0y, n0z, 0.2f, 0.8f, bone, lr * 0.90f, lg * 0.90f, lb * 0.90f)
                pushV(p1x, p1y, p1z, n1x, n1y, n1z, 0.8f, 0.8f, bone, lr * 0.90f, lg * 0.90f, lb * 0.90f)
                pushV(p2x, p2y, p2z, n1x, n1y, n1z, 0.8f, 0.2f, bone, lr, lg, lb)
                pushV(p0x, p0y, p0z, n0x, n0y, n0z, 0.2f, 0.8f, bone, lr * 0.90f, lg * 0.90f, lb * 0.90f)
                pushV(p2x, p2y, p2z, n1x, n1y, n1z, 0.8f, 0.2f, bone, lr, lg, lb)
                pushV(p3x, p3y, p3z, n0x, n0y, n0z, 0.2f, 0.2f, bone, lr, lg, lb)
            }
        }

        fun addEllipsoid(
            bone: Int,
            cx: Float, cy: Float, cz: Float,
            rx: Float, ry: Float, rz: Float,
            latSegs: Int, lonSegs: Int,
            r: Float, g: Float, b: Float
        ) {
            val lr = lin(r); val lg = lin(g); val lb = lin(b)
            for (la in 0 until latSegs) {
                val p0 = (la.toFloat() / latSegs - 0.5f) * PI.toFloat()
                val p1 = ((la + 1).toFloat() / latSegs - 0.5f) * PI.toFloat()
                val cp0 = cos(p0); val sp0 = sin(p0)
                val cp1 = cos(p1); val sp1 = sin(p1)
                val ao0 = 0.78f + 0.24f * ((sp0 + 1f) * 0.5f)
                val ao1 = 0.78f + 0.24f * ((sp1 + 1f) * 0.5f)
                for (lo in 0 until lonSegs) {
                    val t0 = (lo.toFloat() / lonSegs) * TWO_PI
                    val t1 = ((lo + 1).toFloat() / lonSegs) * TWO_PI
                    val ct0 = cos(t0); val st0 = sin(t0)
                    val ct1 = cos(t1); val st1 = sin(t1)
                    val n00x = cp0 * ct0; val n00y = sp0; val n00z = cp0 * st0
                    val n01x = cp0 * ct1; val n01y = sp0; val n01z = cp0 * st1
                    val n11x = cp1 * ct1; val n11y = sp1; val n11z = cp1 * st1
                    val n10x = cp1 * ct0; val n10y = sp1; val n10z = cp1 * st0
                    pushV(cx + n00x * rx, cy + n00y * ry, cz + n00z * rz, n00x, n00y, n00z, 0.5f, 0.5f, bone, lr * ao0, lg * ao0, lb * ao0)
                    pushV(cx + n01x * rx, cy + n01y * ry, cz + n01z * rz, n01x, n01y, n01z, 0.5f, 0.5f, bone, lr * ao0, lg * ao0, lb * ao0)
                    pushV(cx + n11x * rx, cy + n11y * ry, cz + n11z * rz, n11x, n11y, n11z, 0.5f, 0.5f, bone, lr * ao1, lg * ao1, lb * ao1)
                    pushV(cx + n00x * rx, cy + n00y * ry, cz + n00z * rz, n00x, n00y, n00z, 0.5f, 0.5f, bone, lr * ao0, lg * ao0, lb * ao0)
                    pushV(cx + n11x * rx, cy + n11y * ry, cz + n11z * rz, n11x, n11y, n11z, 0.5f, 0.5f, bone, lr * ao1, lg * ao1, lb * ao1)
                    pushV(cx + n10x * rx, cy + n10y * ry, cz + n10z * rz, n10x, n10y, n10z, 0.5f, 0.5f, bone, lr * ao1, lg * ao1, lb * ao1)
                }
            }
        }

        fun toArray(): FloatArray = data.copyOf(size)
    }

    /**
     * Builds the compact bone-tagged Royal Sword-Only Infantry unit mesh facing +Z in local space.
     * Right hand is at local -X (`x = -0.21`) holding ONLY a gleaming Steel Broadsword;
     * left arm is at local +X (`x = +0.21`), completely empty-handed for agile swordsman balance!
     */
    fun buildInfantryUnitMesh(): InfantryUnitMesh {
        val body = UnitMeshAcc()
        val coat = UnitMeshAcc()
        val metal = UnitMeshAcc()

        // --- BONE 0: Tall Dark-Leather Boots & Infantry Breeches (grounded at y = 0) ---
        for (sx in floatArrayOf(-0.11f, 0.11f)) {
            val fz = if (sx < 0f) -0.05f else 0.06f // Slight athletic swordsman stance!
            body.addCylinder(0, sx, 0.0f, fz, 0.068f, 0.062f, 0.42f, 6, 0.28f, 0.23f, 0.20f)
            body.addBox(0, sx, 0.0f, fz + 0.045f, 0.11f, 0.08f, 0.15f, 0.25f, 0.20f, 0.18f)
            body.addCylinder(0, sx, 0.40f, fz * 0.55f, 0.072f, 0.076f, 0.34f, 6, 0.84f, 0.82f, 0.76f)
        }

        // --- BONE 1: Torso Surcoat, Steel Cuirass, Belt, Head & Steel Morion Helmet ---
        // Coat tunic & skirt (neutral white vertex color -> tinted crimson for infantry / navy for commander via uActorTint!)
        coat.addCylinder(1, 0f, 0.64f, 0f, 0.205f, 0.165f, 0.60f, 8, 0.96f, 0.96f, 0.96f)
        // Brushed steel breastplate cuirass + steel shoulder collar
        metal.addCylinder(1, 0f, 0.85f, 0.01f, 0.182f, 0.172f, 0.36f, 8, 0.82f, 0.85f, 0.90f)
        // Dark leather waist sword-belt + gilded buckle
        body.addBox(1, 0f, 0.76f, 0f, 0.37f, 0.075f, 0.33f, 0.36f, 0.27f, 0.20f)
        metal.addBox(1, 0f, 0.76f, 0.175f, 0.10f, 0.08f, 0.04f, 0.96f, 0.80f, 0.30f)
        // Neck & head
        body.addCylinder(1, 0f, 1.22f, 0f, 0.062f, 0.058f, 0.12f, 6, 0.90f, 0.75f, 0.64f)
        body.addEllipsoid(1, 0f, 1.38f, 0.01f, 0.115f, 0.125f, 0.115f, 4, 7, 0.93f, 0.78f, 0.67f)
        // Brushed Steel Morion Infantry Helmet + wide upturned brim + gilded crest ridge
        metal.addEllipsoid(1, 0f, 1.48f, 0f, 0.140f, 0.122f, 0.148f, 4, 8, 0.82f, 0.85f, 0.91f)
        metal.addCylinder(1, 0f, 1.44f, 0f, 0.190f, 0.155f, 0.052f, 8, 0.78f, 0.81f, 0.87f)
        metal.addBox(1, 0f, 1.56f, 0f, 0.042f, 0.105f, 0.23f, 0.96f, 0.80f, 0.28f)
        // Small crest plume tinted with regimental color
        coat.addCylinder(1, 0f, 1.65f, -0.05f, 0.036f, 0.016f, 0.16f, 5, 0.98f, 0.95f, 0.92f)

        // --- BONE 2: Empty Left Balance Arm (local +X = +0.21, ZERO shield!) ---
        metal.addEllipsoid(2, 0.21f, 1.20f, 0f, 0.088f, 0.065f, 0.092f, 3, 6, 0.82f, 0.85f, 0.90f)
        coat.addSegment(2, 0.21f, 1.18f, 0.0f, 0.24f, 0.95f, -0.03f, 0.060f, 0.052f, 6, 0.95f, 0.95f, 0.95f)
        coat.addSegment(2, 0.24f, 0.95f, -0.03f, 0.22f, 0.82f, 0.15f, 0.050f, 0.044f, 6, 0.92f, 0.92f, 0.92f)
        // Left leather glove/hand — completely empty!
        body.addEllipsoid(2, 0.22f, 0.81f, 0.18f, 0.048f, 0.044f, 0.056f, 3, 5, 0.34f, 0.26f, 0.20f)

        // --- BONE 3: Right Sword Arm (local -X = -0.21) + Gleaming Long Steel Broadsword ---
        metal.addEllipsoid(3, -0.21f, 1.20f, 0f, 0.088f, 0.065f, 0.092f, 3, 6, 0.82f, 0.85f, 0.90f)
        // Upper arm & forearm poised forward in active swordsman grip
        coat.addSegment(3, -0.21f, 1.18f, 0.0f, -0.23f, 0.95f, 0.06f, 0.060f, 0.052f, 6, 0.95f, 0.95f, 0.95f)
        coat.addSegment(3, -0.23f, 0.95f, 0.06f, -0.20f, 0.90f, 0.27f, 0.050f, 0.045f, 6, 0.92f, 0.92f, 0.92f)
        // Right gauntleted sword hand
        body.addEllipsoid(3, -0.20f, 0.90f, 0.30f, 0.052f, 0.048f, 0.058f, 3, 5, 0.32f, 0.24f, 0.19f)

        // Gleaming Royal Infantry Steel Broadsword (only weapon carried — prominent, readable & sunlit!)
        // Hilt axis runs from pommel (-0.20, 0.78, 0.22) through grip (-0.20, 0.90, 0.30)
        // to crossguard (-0.20, 0.98, 0.36) and blade tip (-0.20, 1.72, 0.90) (~0.92m gleaming blade!)
        metal.addEllipsoid(3, -0.20f, 0.77f, 0.21f, 0.044f, 0.044f, 0.044f, 3, 6, 0.96f, 0.80f, 0.28f) // Gilded pommel
        body.addSegment(3, -0.20f, 0.79f, 0.23f, -0.20f, 0.97f, 0.35f, 0.024f, 0.024f, 5, 0.30f, 0.22f, 0.16f) // Leather grip
        // Wide gilded crossguard perpendicular to blade (along local X)
        metal.addSegment(3, -0.34f, 0.98f, 0.36f, -0.06f, 0.98f, 0.36f, 0.025f, 0.025f, 6, 0.98f, 0.82f, 0.28f)
        metal.addEllipsoid(3, -0.34f, 0.98f, 0.36f, 0.032f, 0.032f, 0.032f, 3, 5, 0.98f, 0.82f, 0.28f)
        metal.addEllipsoid(3, -0.06f, 0.98f, 0.36f, 0.032f, 0.032f, 0.032f, 3, 5, 0.98f, 0.82f, 0.28f)

        // Sculpted double-edged diamond-section Steel Broadsword Blade (catches crisp specular glints while swinging!)
        val gx = -0.20f; val gy0 = 0.99f; val gz0 = 0.37f
        val mx = -0.20f; val my1 = 1.56f; val mz1 = 0.79f
        val tx = -0.20f; val ty2 = 1.78f; val tz2 = 0.95f
        // Spine-up & spine-down bevels along blade edge (local Y/Z perpendicular is `(0, 0.59, -0.81)`, thickness along X = ±0.024)
        val eY = 0.042f * 0.59f; val eZ = -0.042f * 0.81f
        val mY = 0.032f * 0.59f; val mZ = -0.032f * 0.81f
        val tX = 0.022f
        val mX = 0.017f
        val sr = 0.94f; val sg = 0.96f; val sb = 1.00f
        // Lower-to-mid blade 4 beveled facets
        metal.addQuad(3, gx - tX, gy0, gz0, gx, gy0 + eY, gz0 + eZ, mx, my1 + mY, mz1 + mZ, mx - mX, my1, mz1, sr, sg, sb)
        metal.addQuad(3, gx, gy0 + eY, gz0 + eZ, gx + tX, gy0, gz0, mx + mX, my1, mz1, mx, my1 + mY, mz1 + mZ, sr * 0.92f, sg * 0.94f, sb)
        metal.addQuad(3, gx + tX, gy0, gz0, gx, gy0 - eY, gz0 - eZ, mx, my1 - mY, mz1 - mZ, mx + mX, my1, mz1, sr * 0.88f, sg * 0.91f, sb * 0.98f)
        metal.addQuad(3, gx, gy0 - eY, gz0 - eZ, gx - tX, gy0, gz0, mx - mX, my1, mz1, mx, my1 - mY, mz1 - mZ, sr * 0.96f, sg * 0.98f, sb)
        // Tapered sharp sword tip (4 triangular facets)
        metal.addTri(3, mx - mX, my1, mz1, mx, my1 + mY, mz1 + mZ, tx, ty2, tz2, sr, sg, sb)
        metal.addTri(3, mx, my1 + mY, mz1 + mZ, mx + mX, my1, mz1, tx, ty2, tz2, sr * 0.93f, sg * 0.95f, sb)
        metal.addTri(3, mx + mX, my1, mz1, mx, my1 - mY, mz1 - mZ, tx, ty2, tz2, sr * 0.90f, sg * 0.92f, sb * 0.98f)
        metal.addTri(3, mx, my1 - mY, mz1 - mZ, mx - mX, my1, mz1, tx, ty2, tz2, sr * 0.97f, sg * 0.99f, sb)

        return InfantryUnitMesh(
            bodyVerts = body.toArray(),
            coatVerts = coat.toArray(),
            metalVerts = metal.toArray()
        )
    }

    /**
     * Builds the fixed world-space roster of 23 animated sword-only Royal Infantrymen inside
     * the Anno Infantry Barracks:
     * - 6 Swordsmen actively swinging at the 6 wooden combat training dummies
     * - 14 Swordsmen in Parade Square drill platoons executing synchronized sword-swing combos
     * - 1 Regimental Infantry Commander demonstrating sword drills & inspecting formations
     * - 2 South Gatehouse Sentries on alert guard with drawn steel broadswords
     */
    fun buildBarracksInfantryActors(): List<BarracksInfantryActor> {
        val ox = WorldGeography.BARRACKS_X
        val oz = WorldGeography.BARRACKS_Z
        val ls = WorldGeography.OUTER_LANDMARK_SCALE
        val list = ArrayList<BarracksInfantryActor>(24)
        fun add(lx: Float, lz: Float, yaw: Float, officer: Boolean, training: Boolean, phase: Float, style: Int) {
            val wx = ox + lx * ls
            val wz = oz + lz * ls
            val wy = renderedTerrainY(wx, wz) + 0.085f * ls
            list.add(BarracksInfantryActor(wx, wy, wz, yaw, officer, training, phase, style))
        }

        // 1. 6 Swordsmen actively slashing the 6 wooden melee training dummies (facing North -Z at dummies!)
        val dummyXs = floatArrayOf(8.0f, 10.6f, 13.2f)
        for ((i, dx) in dummyXs.withIndex()) {
            add(dx, 6.22f, PI.toFloat(), officer = false, training = true, phase = i * 1.15f, style = i % 3)
            add(dx, 9.22f, PI.toFloat(), officer = false, training = true, phase = i * 1.15f + 0.65f, style = (i + 1) % 3)
        }

        // 2. Central Parade Square Honor Drill Platoon (2x4 = 8 Swordsmen executing sword-swinging training drills!)
        val colXs = floatArrayOf(-2.4f, -0.8f, 0.8f, 2.4f)
        for ((ri, rz) in floatArrayOf(4.6f, 6.3f).withIndex()) {
            for ((ci, cx) in colXs.withIndex()) {
                add(cx, rz, PI.toFloat(), officer = false, training = true, phase = ri * 0.28f + ci * 0.14f, style = (ri + ci) % 3)
            }
        }

        // 3. Flanking Left & Right Sword-Drill Squads (2x3 = 6 Swordsmen training beside the flagstaff!)
        for ((ri, rz) in floatArrayOf(0.5f, 2.2f, 3.9f).withIndex()) {
            add(-4.65f, rz, PI.toFloat() * 0.5f, officer = false, training = true, phase = 0.40f + ri * 0.25f, style = ri % 3)
            add(4.65f, rz, -PI.toFloat() * 0.5f, officer = false, training = true, phase = 0.70f + ri * 0.25f, style = (ri + 2) % 3)
        }

        // 4. Regimental Infantry Commander inspecting & demonstrating sword swings in front of the Barracks Hall
        add(0f, -1.65f, 0f, officer = true, training = true, phase = 0.15f, style = 0)

        // 5. Twin South Gatehouse Sentries holding drawn steel broadswords at alert attention
        add(-2.55f, 13.8f, 0f, officer = false, training = false, phase = 0.2f, style = 0)
        add(2.55f, 13.8f, 0f, officer = false, training = false, phase = 2.4f, style = 1)

        return list
    }
}
