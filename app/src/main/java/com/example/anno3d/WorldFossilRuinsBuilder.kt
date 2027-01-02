package com.example.anno3d

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class WorldFossilRuinsData(
    val matChunks: List<WorldMatChunk>,
    val shadowVerts: FloatArray,
    val waterVerts: FloatArray
)

/**
 * Ultra-Detailed Multi-Continent Fossil Terrain ("화석 지형") & Ancient Ruins ("유적 지형") Builder.
 *
 * Emits PBR-ready 11-float vertex chunks (frustum-culled per site via flushZone()), soft ground
 * contact shadows, and live reflective rainwater pools (exact 5-float/vertex waterVerts):
 * - Fossil Terrain: Stratified sandstone/limestone/shale excavation basin, giant S-curved dinosaur
 *   skeleton (articulated vertebrae, arched ribcage pairs, sculpted crested skull & jaw, limb bones),
 *   spiral giant ammonite & trilobite fossil slabs, and Victorian paleontology excavation camp.
 * - Ancient Ruins: Overgrown mossy flagstone terrace, style-specific monuments (Classical Temple
 *   colonnade & broken pediment, Sunken Citadel triumphal arch & ruined walls, Megalith Sanctuary
 *   trilithon ring & carved obelisk, Ancient Aqueduct multi-arch arcade), fallen column drums,
 *   sunken reflective courtyard pools, and overgrown ancient oaks/cypresses & ivy bushes.
 */
object WorldFossilRuinsBuilder {

    private const val VERTEX_FLOATS = 11
    private const val TWO_PI = (PI * 2.0).toFloat()
    private const val MAX_VERTS_PER_CHUNK = 24000

    private fun lin(c: Float): Float = c.coerceIn(0f, 1f).pow(2.2f)

    private fun hash01(seed: Int, salt: Int): Float {
        var x = seed * 374761393 + salt * 668265263
        x = (x xor (x ushr 13)) * 1274126177
        x = x xor (x ushr 16)
        return (x and 0x7FFFFFFF).toFloat() / 0x7FFFFFFF.toFloat()
    }

    private fun organicWobble(ang: Float, seed: Int): Float {
        val p1 = (seed % 23) * 0.39f
        val p2 = (seed % 37) * 0.27f
        return 1f + 0.11f * sin(ang * 2f + p1) +
            0.08f * cos(ang * 3f - p2) +
            0.04f * sin(ang * 5f + p1 * 1.3f)
    }

    private class ArchMeshBuilder {
        class Bucket(val mat: MatId, val custom: CustomWorldMat) {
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

            fun pushTri(i0: Int, i1: Int, i2: Int) {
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
        private var waterArr = FloatArray(512 * 5)
        private var waterSize = 0

        fun flushZone() {
            activeMap.clear()
        }

        fun bucket(mat: MatId, custom: CustomWorldMat = CustomWorldMat.NONE, needVerts: Int = 64): Bucket {
            val key = (mat.ordinal.toLong() shl 16) or custom.ordinal.toLong()
            val cur = activeMap[key]
            if (cur != null && cur.vertCount + needVerts < MAX_VERTS_PER_CHUNK) return cur
            val fresh = Bucket(mat, custom)
            buckets.add(fresh)
            activeMap[key] = fresh
            return fresh
        }

        fun addShadowQuad(cx: Float, y: Float, cz: Float, rx: Float, rz: Float) {
            val need = shadowSize + 30
            if (need > shadowArr.size) {
                var next = shadowArr.size * 2
                while (next < need) next *= 2
                shadowArr = shadowArr.copyOf(next)
            }
            val x0 = cx - rx; val x1 = cx + rx
            val z0 = cz - rz; val z1 = cz + rz
            var o = shadowSize
            shadowArr[o++] = x0; shadowArr[o++] = y; shadowArr[o++] = z0; shadowArr[o++] = -1f; shadowArr[o++] = -1f
            shadowArr[o++] = x0; shadowArr[o++] = y; shadowArr[o++] = z1; shadowArr[o++] = -1f; shadowArr[o++] = 1f
            shadowArr[o++] = x1; shadowArr[o++] = y; shadowArr[o++] = z1; shadowArr[o++] = 1f; shadowArr[o++] = 1f
            shadowArr[o++] = x0; shadowArr[o++] = y; shadowArr[o++] = z0; shadowArr[o++] = -1f; shadowArr[o++] = -1f
            shadowArr[o++] = x1; shadowArr[o++] = y; shadowArr[o++] = z1; shadowArr[o++] = 1f; shadowArr[o++] = 1f
            shadowArr[o++] = x1; shadowArr[o++] = y; shadowArr[o++] = z0; shadowArr[o++] = 1f; shadowArr[o++] = -1f
            shadowSize = o
        }

        fun addWaterQuad(
            x0: Float, z0: Float, x1: Float, z1: Float,
            x2: Float, z2: Float, x3: Float, z3: Float,
            y: Float,
            depthNeg: Float = -1.45f
        ) {
            val need = waterSize + 30
            if (need > waterArr.size) {
                var next = waterArr.size * 2
                while (next < need) next *= 2
                waterArr = waterArr.copyOf(next)
            }
            var o = waterSize
            waterArr[o++] = x0; waterArr[o++] = y; waterArr[o++] = z0; waterArr[o++] = depthNeg; waterArr[o++] = 0f
            waterArr[o++] = x1; waterArr[o++] = y; waterArr[o++] = z1; waterArr[o++] = depthNeg; waterArr[o++] = 0f
            waterArr[o++] = x2; waterArr[o++] = y; waterArr[o++] = z2; waterArr[o++] = depthNeg; waterArr[o++] = 0f
            waterArr[o++] = x0; waterArr[o++] = y; waterArr[o++] = z0; waterArr[o++] = depthNeg; waterArr[o++] = 0f
            waterArr[o++] = x2; waterArr[o++] = y; waterArr[o++] = z2; waterArr[o++] = depthNeg; waterArr[o++] = 0f
            waterArr[o++] = x3; waterArr[o++] = y; waterArr[o++] = z3; waterArr[o++] = depthNeg; waterArr[o++] = 0f
            waterSize = o
        }

        fun addBoxWorld(
            mat: MatId, custom: CustomWorldMat,
            cx: Float, cy: Float, cz: Float,
            hx: Float, hy: Float, hz: Float,
            yaw: Float,
            r: Float, g: Float, b: Float
        ) {
            val bk = bucket(mat, custom, 24)
            val lr = lin(r); val lg = lin(g); val lb = lin(b)
            val c = cos(yaw); val s = sin(yaw)
            fun tx(lx: Float, lz: Float) = cx + lx * c - lz * s
            fun tz(lx: Float, lz: Float) = cz + lx * s + lz * c
            fun quad(
                ax: Float, ay: Float, az: Float,
                bx: Float, by: Float, bz: Float,
                dx: Float, dy: Float, dz: Float,
                ex: Float, ey: Float, ez: Float,
                lnx: Float, lny: Float, lnz: Float,
                uScale: Float, vScale: Float
            ) {
                val nx = lnx * c - lnz * s
                val nz = lnx * s + lnz * c
                val i0 = bk.pushVert(tx(ax, az), cy + ay, tz(ax, az), nx, lny, nz, 0f, 0f, lr, lg, lb)
                val i1 = bk.pushVert(tx(bx, bz), cy + by, tz(bx, bz), nx, lny, nz, uScale, 0f, lr, lg, lb)
                val i2 = bk.pushVert(tx(dx, dz), cy + dy, tz(dx, dz), nx, lny, nz, uScale, vScale, lr, lg, lb)
                val i3 = bk.pushVert(tx(ex, ez), cy + ey, tz(ex, ez), nx, lny, nz, 0f, vScale, lr, lg, lb)
                bk.pushTri(i0, i1, i2)
                bk.pushTri(i0, i2, i3)
            }
            val uX = (hx * 0.45f).coerceAtLeast(0.4f)
            val uZ = (hz * 0.45f).coerceAtLeast(0.4f)
            val vY = (hy * 0.45f).coerceAtLeast(0.4f)
            // Top
            quad(-hx, hy, -hz, -hx, hy, hz, hx, hy, hz, hx, hy, -hz, 0f, 1f, 0f, uX, uZ)
            // +Z front
            quad(-hx, -hy, hz, hx, -hy, hz, hx, hy, hz, -hx, hy, hz, 0f, 0f, 1f, uX, vY)
            // -Z back
            quad(hx, -hy, -hz, -hx, -hy, -hz, -hx, hy, -hz, hx, hy, -hz, 0f, 0f, -1f, uX, vY)
            // +X right
            quad(hx, -hy, hz, hx, -hy, -hz, hx, hy, -hz, hx, hy, hz, 1f, 0f, 0f, uZ, vY)
            // -X left
            quad(-hx, -hy, -hz, -hx, -hy, hz, -hx, hy, hz, -hx, hy, -hz, -1f, 0f, 0f, uZ, vY)
        }

        fun addCylinderWorld(
            mat: MatId, custom: CustomWorldMat,
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            r0: Float, r1: Float, segs: Int,
            r: Float, g: Float, b: Float,
            capEnds: Boolean = true
        ) {
            val bk = bucket(mat, custom, (segs + 1) * 2 + if (capEnds) (segs + 2) * 2 else 0)
            val dx = x1 - x0; val dy = y1 - y0; val dz = z1 - z0
            val len = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.001f)
            val ax = dx / len; val ay = dy / len; val az = dz / len
            val refX = if (kotlin.math.abs(ay) > 0.9f) 1f else 0f
            val refY = if (kotlin.math.abs(ay) > 0.9f) 0f else 1f
            var ux = ay * 0f - az * refY
            var uy = az * refX - ax * 0f
            var uz = ax * refY - ay * refX
            val uL = sqrt(ux * ux + uy * uy + uz * uz).coerceAtLeast(0.001f)
            ux /= uL; uy /= uL; uz /= uL
            val vx = ay * uz - az * uy
            val vy = az * ux - ax * uz
            val vz = ax * uy - ay * ux
            val lr = lin(r); val lg = lin(g); val lb = lin(b)
            val bot = IntArray(segs + 1)
            val top = IntArray(segs + 1)
            val vLen = (len * 0.45f).coerceAtLeast(0.5f)
            for (s in 0..segs) {
                val a = (s.toFloat() / segs) * TWO_PI
                val ca = cos(a); val sa = sin(a)
                val nx = ux * ca + vx * sa
                val ny = uy * ca + vy * sa
                val nz = uz * ca + vz * sa
                val u = s.toFloat() / segs * 2f
                bot[s] = bk.pushVert(x0 + nx * r0, y0 + ny * r0, z0 + nz * r0, nx, ny, nz, u, 0f, lr, lg, lb)
                top[s] = bk.pushVert(x1 + nx * r1, y1 + ny * r1, z1 + nz * r1, nx, ny, nz, u, vLen, lr, lg, lb)
            }
            for (s in 0 until segs) {
                bk.pushTri(bot[s], bot[s + 1], top[s + 1])
                bk.pushTri(bot[s], top[s + 1], top[s])
            }
            if (capEnds && r1 > 0.02f) {
                val cTop = bk.pushVert(x1, y1, z1, ax, ay, az, 0.5f, 0.5f, lr, lg, lb)
                val ring = IntArray(segs + 1)
                for (s in 0..segs) {
                    val a = (s.toFloat() / segs) * TWO_PI
                    val ca = cos(a); val sa = sin(a)
                    val nx = ux * ca + vx * sa; val ny = uy * ca + vy * sa; val nz = uz * ca + vz * sa
                    ring[s] = bk.pushVert(x1 + nx * r1, y1 + ny * r1, z1 + nz * r1, ax, ay, az, 0.5f + ca * 0.5f, 0.5f + sa * 0.5f, lr, lg, lb)
                }
                for (s in 0 until segs) bk.pushTri(cTop, ring[s], ring[s + 1])
            }
            if (capEnds && r0 > 0.02f) {
                val cBot = bk.pushVert(x0, y0, z0, -ax, -ay, -az, 0.5f, 0.5f, lr, lg, lb)
                val ring = IntArray(segs + 1)
                for (s in 0..segs) {
                    val a = (s.toFloat() / segs) * TWO_PI
                    val ca = cos(a); val sa = sin(a)
                    val nx = ux * ca + vx * sa; val ny = uy * ca + vy * sa; val nz = uz * ca + vz * sa
                    ring[s] = bk.pushVert(x0 + nx * r0, y0 + ny * r0, z0 + nz * r0, -ax, -ay, -az, 0.5f + ca * 0.5f, 0.5f + sa * 0.5f, lr, lg, lb)
                }
                for (s in 0 until segs) bk.pushTri(cBot, ring[s + 1], ring[s])
            }
        }

        fun addEllipsoidWorld(
            mat: MatId, custom: CustomWorldMat,
            cx: Float, cy: Float, cz: Float,
            rx: Float, ry: Float, rz: Float,
            rings: Int, segs: Int,
            r: Float, g: Float, b: Float
        ) {
            val bk = bucket(mat, custom, (rings + 1) * (segs + 1))
            val lr = lin(r); val lg = lin(g); val lb = lin(b)
            val rows = Array(rings + 1) { IntArray(segs + 1) }
            for (ri in 0..rings) {
                val phi = (ri.toFloat() / rings) * PI.toFloat()
                val sp = sin(phi); val cp = cos(phi)
                val shade = 0.78f + 0.22f * ((cp + 1f) * 0.5f)
                for (si in 0..segs) {
                    val th = (si.toFloat() / segs) * TWO_PI
                    val nx = sp * cos(th); val ny = cp; val nz = sp * sin(th)
                    rows[ri][si] = bk.pushVert(
                        cx + nx * rx, cy + ny * ry, cz + nz * rz,
                        nx, ny, nz,
                        si.toFloat() / segs * 2f, ri.toFloat() / rings * 2f,
                        lr * shade, lg * shade, lb * shade
                    )
                }
            }
            for (ri in 0 until rings) {
                for (si in 0 until segs) {
                    val a = rows[ri][si]; val c0 = rows[ri][si + 1]
                    val d = rows[ri + 1][si]; val e = rows[ri + 1][si + 1]
                    bk.pushTri(a, d, e)
                    bk.pushTri(a, e, c0)
                }
            }
        }

        fun addWedgePedimentWorld(
            mat: MatId, custom: CustomWorldMat,
            cx: Float, baseY: Float, cz: Float,
            halfSpanX: Float, peakH: Float, halfDepthZ: Float,
            yaw: Float,
            r: Float, g: Float, b: Float
        ) {
            val bk = bucket(mat, custom, 18)
            val lr = lin(r); val lg = lin(g); val lb = lin(b)
            val c = cos(yaw); val s = sin(yaw)
            fun wx(lx: Float, lz: Float) = cx + lx * c - lz * s
            fun wz(lx: Float, lz: Float) = cz + lx * s + lz * c
            // Front triangle (+Z)
            val fnx = -s; val fnz = c
            val f0 = bk.pushVert(wx(-halfSpanX, halfDepthZ), baseY, wz(-halfSpanX, halfDepthZ), fnx, 0f, fnz, 0f, 0f, lr, lg, lb)
            val f1 = bk.pushVert(wx(halfSpanX, halfDepthZ), baseY, wz(halfSpanX, halfDepthZ), fnx, 0f, fnz, 2f, 0f, lr, lg, lb)
            val f2 = bk.pushVert(wx(0f, halfDepthZ), baseY + peakH, wz(0f, halfDepthZ), fnx, 0f, fnz, 1f, 1f, lr, lg, lb)
            bk.pushTri(f0, f1, f2)
            // Back triangle (-Z)
            val b0 = bk.pushVert(wx(halfSpanX, -halfDepthZ), baseY, wz(halfSpanX, -halfDepthZ), -fnx, 0f, -fnz, 0f, 0f, lr, lg, lb)
            val b1 = bk.pushVert(wx(-halfSpanX, -halfDepthZ), baseY, wz(-halfSpanX, -halfDepthZ), -fnx, 0f, -fnz, 2f, 0f, lr, lg, lb)
            val b2 = bk.pushVert(wx(0f, -halfDepthZ), baseY + peakH, wz(0f, -halfDepthZ), -fnx, 0f, -fnz, 1f, 1f, lr, lg, lb)
            bk.pushTri(b0, b1, b2)
            // Left & right roof slopes
            val slopeL = hypot(halfSpanX, peakH).coerceAtLeast(0.01f)
            val snxL = -peakH / slopeL; val sny = halfSpanX / slopeL
            val lnx = snxL * c; val lnz = snxL * s
            val ls0 = bk.pushVert(wx(-halfSpanX, -halfDepthZ), baseY, wz(-halfSpanX, -halfDepthZ), lnx, sny, lnz, 0f, 0f, lr, lg, lb)
            val ls1 = bk.pushVert(wx(-halfSpanX, halfDepthZ), baseY, wz(-halfSpanX, halfDepthZ), lnx, sny, lnz, 1f, 0f, lr, lg, lb)
            val ls2 = bk.pushVert(wx(0f, halfDepthZ), baseY + peakH, wz(0f, halfDepthZ), lnx, sny, lnz, 1f, 1f, lr, lg, lb)
            val ls3 = bk.pushVert(wx(0f, -halfDepthZ), baseY + peakH, wz(0f, -halfDepthZ), lnx, sny, lnz, 0f, 1f, lr, lg, lb)
            bk.pushTri(ls0, ls1, ls2); bk.pushTri(ls0, ls2, ls3)

            val rnx = -snxL * c; val rnz = -snxL * s
            val rs0 = bk.pushVert(wx(halfSpanX, halfDepthZ), baseY, wz(halfSpanX, halfDepthZ), rnx, sny, rnz, 0f, 0f, lr, lg, lb)
            val rs1 = bk.pushVert(wx(halfSpanX, -halfDepthZ), baseY, wz(halfSpanX, -halfDepthZ), rnx, sny, rnz, 1f, 0f, lr, lg, lb)
            val rs2 = bk.pushVert(wx(0f, -halfDepthZ), baseY + peakH, wz(0f, -halfDepthZ), rnx, sny, rnz, 1f, 1f, lr, lg, lb)
            val rs3 = bk.pushVert(wx(0f, halfDepthZ), baseY + peakH, wz(0f, halfDepthZ), rnx, sny, rnz, 0f, 1f, lr, lg, lb)
            bk.pushTri(rs0, rs1, rs2); bk.pushTri(rs0, rs2, rs3)
        }

        fun build(): WorldFossilRuinsData {
            val chunks = ArrayList<WorldMatChunk>(buckets.size)
            for (bk in buckets) {
                if (bk.idxCount == 0) continue
                chunks.add(
                    WorldMatChunk(
                        mat = bk.mat,
                        customMat = bk.custom,
                        verts = bk.verts.copyOf(bk.vertCount * VERTEX_FLOATS),
                        indices = bk.indices.copyOf(bk.idxCount),
                        cx = (bk.minX + bk.maxX) * 0.5f,
                        cy = (bk.minY + bk.maxY) * 0.5f,
                        cz = (bk.minZ + bk.maxZ) * 0.5f,
                        radius = sqrt(
                            (bk.maxX - bk.minX) * (bk.maxX - bk.minX) +
                                (bk.maxY - bk.minY) * (bk.maxY - bk.minY) +
                                (bk.maxZ - bk.minZ) * (bk.maxZ - bk.minZ)
                        ) * 0.5f + 2.0f
                    )
                )
            }
            return WorldFossilRuinsData(
                matChunks = chunks,
                shadowVerts = shadowArr.copyOf(shadowSize),
                waterVerts = waterArr.copyOf(waterSize)
            )
        }
    }

    // =========================================================================
    // SHARED ORGANIC GROUND DISC / TERRACE BUILDER (TERRAIN-CONFORMING)
    // =========================================================================
    private fun addOrganicGroundPad(
        m: ArchMeshBuilder,
        mat: MatId,
        cx: Float, cz: Float,
        rx: Float, rz: Float,
        rot: Float, seed: Int,
        innerR: Float, innerG: Float, innerB: Float,
        outerR: Float, outerG: Float, outerB: Float,
        centerLift: Float,
        rimLift: Float
    ) {
        val rings = 5
        val segs = 32
        val cR = cos(rot); val sR = sin(rot)
        fun wx(lx: Float, lz: Float) = cx + lx * cR - lz * sR
        fun wz(lx: Float, lz: Float) = cz + lx * sR + lz * cR

        val bk = m.bucket(mat, CustomWorldMat.NONE, 1 + rings * (segs + 1))
        val cy = WorldGeography.renderedTerrainY(cx, cz) + centerLift
        val cIdx = bk.pushVert(cx, cy, cz, 0f, 1f, 0f, 0.5f, 0.5f, lin(innerR), lin(innerG), lin(innerB))
        val ringIdx = Array(rings) { IntArray(segs + 1) }
        for (ri in 0 until rings) {
            val t = (ri + 1).toFloat() / rings
            val lift = if (ri == rings - 1) -0.18f else centerLift * (1f - t) + rimLift * t
            val cr = innerR * (1f - t) + outerR * t
            val cg = innerG * (1f - t) + outerG * t
            val cb = innerB * (1f - t) + outerB * t
            val lr = lin(cr); val lg = lin(cg); val lb = lin(cb)
            for (si in 0..segs) {
                val a = (si.toFloat() / segs) * TWO_PI
                val wob = organicWobble(a, seed)
                val lx = cos(a) * rx * wob * t
                val lz = sin(a) * rz * wob * t
                val px = wx(lx, lz); val pz = wz(lx, lz)
                val gy = WorldGeography.renderedTerrainY(px, pz) + lift
                ringIdx[ri][si] = bk.pushVert(px, gy, pz, 0f, 1f, 0f, px * 0.06f, pz * 0.06f, lr, lg, lb)
            }
        }
        for (si in 0 until segs) bk.pushTri(cIdx, ringIdx[0][si + 1], ringIdx[0][si])
        for (ri in 0 until rings - 1) {
            for (si in 0 until segs) {
                val a = ringIdx[ri][si]; val b = ringIdx[ri][si + 1]
                val d = ringIdx[ri + 1][si]; val e = ringIdx[ri + 1][si + 1]
                bk.pushTri(a, b, e)
                bk.pushTri(a, e, d)
            }
        }
    }

    // =========================================================================
    // PART 1: FOSSIL TERRAIN ("화석 지형")
    // =========================================================================
    private data class FossilPalette(
        val bedInnerR: Float, val bedInnerG: Float, val bedInnerB: Float,
        val bedOuterR: Float, val bedOuterG: Float, val bedOuterB: Float,
        val strataR: Float, val strataG: Float, val strataB: Float,
        val boneR: Float, val boneG: Float, val boneB: Float,
        val ammoniteR: Float, val ammoniteG: Float, val ammoniteB: Float
    )

    private fun fossilPalette(style: WorldGeography.FossilStyle): FossilPalette = when (style) {
        WorldGeography.FossilStyle.DINOSAUR_BADLANDS -> FossilPalette(
            0.76f, 0.56f, 0.38f, 0.62f, 0.44f, 0.30f,
            0.72f, 0.48f, 0.32f,
            0.93f, 0.89f, 0.78f,
            0.84f, 0.76f, 0.60f
        )
        WorldGeography.FossilStyle.LIMESTONE_QUARRY -> FossilPalette(
            0.82f, 0.79f, 0.70f, 0.68f, 0.66f, 0.58f,
            0.86f, 0.83f, 0.74f,
            0.96f, 0.94f, 0.87f,
            0.78f, 0.75f, 0.66f
        )
        WorldGeography.FossilStyle.AMMONITE_SHALE -> FossilPalette(
            0.54f, 0.53f, 0.50f, 0.44f, 0.45f, 0.43f,
            0.58f, 0.56f, 0.52f,
            0.90f, 0.86f, 0.76f,
            0.86f, 0.77f, 0.58f
        )
        WorldGeography.FossilStyle.LEVIATHAN_BASIN -> FossilPalette(
            0.80f, 0.72f, 0.56f, 0.66f, 0.58f, 0.44f,
            0.78f, 0.68f, 0.50f,
            0.95f, 0.91f, 0.81f,
            0.82f, 0.74f, 0.58f
        )
    }

    private fun buildSingleFossilSite(m: ArchMeshBuilder, spec: WorldGeography.FossilSiteSpec) {
        val pal = fossilPalette(spec.style)
        val cR = cos(spec.rot); val sR = sin(spec.rot)
        fun wx(lx: Float, lz: Float) = spec.x + lx * cR - lz * sR
        fun wz(lx: Float, lz: Float) = spec.z + lx * sR + lz * cR

        // 1. Stratified Sedimentary Excavation Basin + Inner Chalk/Sandstone Dig Floor
        addOrganicGroundPad(
            m, MatId.DIRT_ROAD, spec.x, spec.z, spec.rx, spec.rz, spec.rot, spec.seed,
            pal.bedInnerR, pal.bedInnerG, pal.bedInnerB,
            pal.bedOuterR, pal.bedOuterG, pal.bedOuterB,
            centerLift = 0.24f, rimLift = 0.48f
        )
        addOrganicGroundPad(
            m, MatId.STONE_LIGHT, spec.x, spec.z, spec.rx * 0.62f, spec.rz * 0.58f, spec.rot + 0.12f, spec.seed + 17,
            pal.strataR, pal.strataG, pal.strataB,
            pal.bedInnerR, pal.bedInnerG, pal.bedInnerB,
            centerLift = 0.34f, rimLift = 0.26f
        )

        // 2. Stepped Sedimentary Cliff Ledges & Fossil-Bearing Outcrops around the basin perimeter
        val ledgeCount = if (spec.isAurelia) 18 else 14
        for (i in 0 until ledgeCount) {
            val ang = (i.toFloat() / ledgeCount) * TWO_PI + hash01(spec.seed, 10 + i * 3) * 0.22f
            val wob = organicWobble(ang, spec.seed)
            val rF = 0.68f + hash01(spec.seed, 11 + i * 3) * 0.22f
            val px = wx(cos(ang) * spec.rx * wob * rF, sin(ang) * spec.rz * wob * rF)
            val pz = wz(cos(ang) * spec.rx * wob * rF, sin(ang) * spec.rz * wob * rF)
            val gy = WorldGeography.renderedTerrainY(px, pz)
            val lw = 3.2f + hash01(spec.seed, 12 + i * 3) * 3.8f
            val ld = 2.0f + hash01(spec.seed, 13 + i * 3) * 2.2f
            val lh = 1.1f + hash01(spec.seed, 14 + i * 3) * 1.8f
            val yaw = spec.rot + ang + PI.toFloat() * 0.5f
            val tint = 0.88f + hash01(spec.seed, 15 + i * 3) * 0.20f
            // Lower broad sedimentary stratum
            m.addBoxWorld(MatId.STONE_LIGHT, CustomWorldMat.NONE, px, gy + lh * 0.45f, pz, lw, lh * 0.55f, ld, yaw, pal.strataR * tint, pal.strataG * tint, pal.strataB * tint)
            // Upper stepped shelf stratum (darker ochre/limestone band)
            m.addBoxWorld(MatId.STONE_LIGHT, CustomWorldMat.NONE, px, gy + lh * 1.10f, pz, lw * 0.72f, lh * 0.36f, ld * 0.72f, yaw + 0.08f, pal.bedOuterR * tint * 1.08f, pal.bedOuterG * tint * 1.08f, pal.bedOuterB * tint * 1.08f)
        }

        // 3. HERO CENTERPIECE: Giant S-Curved Prehistoric Dinosaur / Leviathan Skeleton!
        buildGiantDinosaurSkeleton(m, spec, pal, cR, sR)

        // 4. Giant Spiral Ammonite & Trilobite Fossil Slabs around the dig floor
        val ammoniteSpots = arrayOf(
            floatArrayOf(-spec.rx * 0.38f, spec.rz * 0.26f, 2.3f, 0.3f),
            floatArrayOf(spec.rx * 0.36f, -spec.rz * 0.28f, 2.0f, 1.4f),
            floatArrayOf(spec.rx * 0.24f, spec.rz * 0.36f, 1.7f, 2.2f),
            floatArrayOf(-spec.rx * 0.30f, -spec.rz * 0.34f, 1.9f, -0.8f)
        )
        for ((idx, sp) in ammoniteSpots.withIndex()) {
            val ax = wx(sp[0], sp[1])
            val az = wz(sp[0], sp[1])
            val scale = sp[2] * (if (spec.style == WorldGeography.FossilStyle.AMMONITE_SHALE) 1.32f else 1.0f)
            buildSpiralAmmoniteSlab(m, ax, az, scale, spec.rot + sp[3], pal, spec.seed + idx * 41)
        }

        // 5. Victorian Paleontology Excavation Camp (Tent, A-Frame Hoist, String Grid, Crates, Walkways)
        if (spec.hasDigCamp) {
            buildExcavationCamp(m, spec, cR, sR)
        }

        // 6. Sparse Dryland Scrub Bushes & Weathered Sandstone Boulders around the outer rim
        val bushCount = if (spec.isAurelia) 14 else 10
        for (i in 0 until bushCount) {
            val ang = (i.toFloat() / bushCount) * TWO_PI + hash01(spec.seed, 220 + i) * 0.36f
            val wob = organicWobble(ang, spec.seed)
            val rF = 0.84f + hash01(spec.seed, 221 + i) * 0.14f
            val bx = wx(cos(ang) * spec.rx * wob * rF, sin(ang) * spec.rz * wob * rF)
            val bz = wz(cos(ang) * spec.rx * wob * rF, sin(ang) * spec.rz * wob * rF)
            val gy = WorldGeography.renderedTerrainY(bx, bz)
            val br = 1.05f + hash01(spec.seed, 222 + i) * 0.85f
            m.addEllipsoidWorld(
                MatId.TREE_LEAVES, CustomWorldMat.NONE,
                bx, gy + br * 0.55f, bz,
                br * 1.15f, br * 0.72f, br * 1.05f, 4, 7,
                0.38f + hash01(spec.seed, 223 + i) * 0.10f,
                0.48f + hash01(spec.seed, 224 + i) * 0.10f,
                0.24f
            )
        }

        m.flushZone()
    }

    private fun buildGiantDinosaurSkeleton(
        m: ArchMeshBuilder,
        spec: WorldGeography.FossilSiteSpec,
        pal: FossilPalette,
        cR: Float, sR: Float
    ) {
        fun wx(lx: Float, lz: Float) = spec.x + lx * cR - lz * sR
        fun wz(lx: Float, lz: Float) = spec.z + lx * sR + lz * cR

        val spineLen = min(spec.rx * 1.02f, 42f)
        val vertSteps = 22
        val spineX = FloatArray(vertSteps)
        val spineZ = FloatArray(vertSteps)
        val spineY = FloatArray(vertSteps)

        // S-curve along local X from tail (-spineLen*0.52) to neck/skull (+spineLen*0.48)
        for (i in 0 until vertSteps) {
            val t = i.toFloat() / (vertSteps - 1)
            val lx = (t - 0.50f) * spineLen
            val lz = sin(t * PI.toFloat() * 1.65f - 0.45f) * (spineLen * 0.16f)
            val px = wx(lx, lz); val pz = wz(lx, lz)
            val gy = WorldGeography.renderedTerrainY(px, pz) + 0.36f
            // Gentle ribcage swell lift along the torso
            val torsoLift = sin(t.coerceIn(0.25f, 0.85f) * PI.toFloat()).coerceAtLeast(0f) * 0.72f
            spineX[i] = px; spineZ[i] = pz; spineY[i] = gy + 0.42f + torsoLift
        }

        // Articulated Vertebrae + Neural Dorsal Spines
        for (i in 0 until vertSteps - 1) {
            val t = i.toFloat() / (vertSteps - 1)
            val radius = (0.34f + sin(t * PI.toFloat()) * 0.52f) * (if (t < 0.25f) 0.65f + t * 1.4f else 1f)
            val tone = 0.92f + (i % 3) * 0.04f
            m.addCylinderWorld(
                MatId.STONE_LIGHT, CustomWorldMat.NONE,
                spineX[i], spineY[i], spineZ[i],
                spineX[i + 1], spineY[i + 1], spineZ[i + 1],
                radius * 0.92f, radius * 0.84f, 7,
                pal.boneR * tone, pal.boneG * tone, pal.boneB * tone
            )
            // Dorsal neural fin / bone ridge projecting upward from each vertebra
            val finH = radius * 1.75f
            m.addCylinderWorld(
                MatId.STONE_LIGHT, CustomWorldMat.NONE,
                spineX[i], spineY[i] + radius * 0.45f, spineZ[i],
                spineX[i], spineY[i] + finH, spineZ[i],
                radius * 0.44f, radius * 0.18f, 6,
                pal.boneR * 0.96f, pal.boneG * 0.94f, pal.boneB * 0.90f
            )
            if (i % 3 == 0) {
                m.addShadowQuad(spineX[i], WorldGeography.renderedTerrainY(spineX[i], spineZ[i]) + 0.36f, spineZ[i], 2.2f, 2.2f)
            }
        }

        // Sweeping Arched Fossil Ribcage (10 dramatic paired ribs arcing up and outward!)
        for (i in 6..15) {
            val frac = (i - 6).toFloat() / 9f
            val env = sin((0.12f + frac * 0.76f) * PI.toFloat())
            val ribSpan = (3.4f + env * 4.4f)
            val ribArchH = (2.6f + env * 3.8f)
            val tx = spineX[i + 1] - spineX[i - 1]
            val tz = spineZ[i + 1] - spineZ[i - 1]
            val tLen = hypot(tx, tz).coerceAtLeast(0.01f)
            val perpX = -tz / tLen
            val perpZ = tx / tLen

            for (side in -1..1 step 2) {
                val sf = side.toFloat()
                // 3-segment curved bone rib arching upward & outward from vertebra
                val p0x = spineX[i]; val p0y = spineY[i] + 0.12f; val p0z = spineZ[i]
                val p1x = p0x + perpX * sf * (ribSpan * 0.56f)
                val p1z = p0z + perpZ * sf * (ribSpan * 0.56f)
                val p1y = p0y + ribArchH * 0.74f
                val p2x = p0x + perpX * sf * (ribSpan * 0.96f)
                val p2z = p0z + perpZ * sf * (ribSpan * 0.96f)
                val p2y = p0y + ribArchH * 1.02f
                val p3x = p0x + perpX * sf * (ribSpan * 0.72f)
                val p3z = p0z + perpZ * sf * (ribSpan * 0.72f)
                val p3y = WorldGeography.renderedTerrainY(p3x, p3z) + 0.35f + ribArchH * 0.35f
                val rThick = 0.24f + env * 0.16f
                m.addCylinderWorld(MatId.STONE_LIGHT, CustomWorldMat.NONE, p0x, p0y, p0z, p1x, p1y, p1z, rThick, rThick * 0.88f, 6, pal.boneR, pal.boneG, pal.boneB)
                m.addCylinderWorld(MatId.STONE_LIGHT, CustomWorldMat.NONE, p1x, p1y, p1z, p2x, p2y, p2z, rThick * 0.86f, rThick * 0.68f, 6, pal.boneR * 1.02f, pal.boneG * 1.01f, pal.boneB * 0.99f)
                m.addCylinderWorld(MatId.STONE_LIGHT, CustomWorldMat.NONE, p2x, p2y, p2z, p3x, p3y, p3z, rThick * 0.66f, rThick * 0.34f, 6, pal.boneR * 0.95f, pal.boneG * 0.93f, pal.boneB * 0.88f)
            }
        }

        // Sculpted Prehistoric Dinosaur Skull & Open Lower Jaw at the head end!
        val headX = spineX[vertSteps - 1]
        val headZ = spineZ[vertSteps - 1]
        val headDirX = headX - spineX[vertSteps - 3]
        val headDirZ = headZ - spineZ[vertSteps - 3]
        val headYaw = atan2(headDirZ, headDirX)
        val cH = cos(headYaw); val sH = sin(headYaw)
        val skullBaseX = headX + cH * 2.2f
        val skullBaseZ = headZ + sH * 2.2f
        val skullGy = WorldGeography.renderedTerrainY(skullBaseX, skullBaseZ) + 0.48f
        // Cranium dome
        m.addEllipsoidWorld(MatId.STONE_LIGHT, CustomWorldMat.NONE, skullBaseX, skullGy + 1.55f, skullBaseZ, 2.5f, 1.55f, 1.9f, 5, 8, pal.boneR, pal.boneG, pal.boneB)
        // Elongated upper snout
        val snoutX = skullBaseX + cH * 3.1f
        val snoutZ = skullBaseZ + sH * 3.1f
        m.addCylinderWorld(
            MatId.STONE_LIGHT, CustomWorldMat.NONE,
            skullBaseX + cH * 0.6f, skullGy + 1.75f, skullBaseZ + sH * 0.6f,
            snoutX + cH * 1.4f, skullGy + 1.30f, snoutZ + sH * 1.4f,
            1.28f, 0.58f, 8, pal.boneR * 0.98f, pal.boneG * 0.96f, pal.boneB * 0.92f
        )
        // Parted lower jawbone resting on the sediment
        m.addCylinderWorld(
            MatId.STONE_LIGHT, CustomWorldMat.NONE,
            skullBaseX + cH * 0.4f, skullGy + 0.55f, skullBaseZ + sH * 0.4f,
            snoutX + cH * 1.1f, skullGy + 0.42f, snoutZ + sH * 1.1f,
            0.88f, 0.36f, 7, pal.boneR * 0.90f, pal.boneG * 0.87f, pal.boneB * 0.80f
        )
        // Recessed dark orbital sockets & fossil teeth pegs
        val perpHX = -sH; val perpHZ = cH
        for (side in -1..1 step 2) {
            val ox = skullBaseX + cH * 1.2f + perpHX * side * 1.15f
            val oz = skullBaseZ + sH * 1.2f + perpHZ * side * 1.15f
            m.addEllipsoidWorld(MatId.STONE_LIGHT, CustomWorldMat.NONE, ox, skullGy + 1.78f, oz, 0.52f, 0.58f, 0.52f, 4, 6, 0.24f, 0.21f, 0.18f)
            for (ti in 0 until 4) {
                val tx = skullBaseX + cH * (2.2f + ti * 0.72f) + perpHX * side * 0.62f
                val tz = skullBaseZ + sH * (2.2f + ti * 0.72f) + perpHZ * side * 0.62f
                m.addCylinderWorld(MatId.STONE_LIGHT, CustomWorldMat.NONE, tx, skullGy + 1.18f, tz, tx, skullGy + 0.76f, tz, 0.14f, 0.04f, 5, 0.98f, 0.96f, 0.90f)
            }
        }
        m.addShadowQuad(skullBaseX + cH * 1.4f, skullGy - 0.10f, skullBaseZ + sH * 1.4f, 4.2f, 3.6f)

        // Pelvis & Heavy Fossilized Femur Bones resting beside the hip & shoulder
        val hipX = spineX[6]; val hipZ = spineZ[6]; val hipY = spineY[6]
        m.addEllipsoidWorld(MatId.STONE_LIGHT, CustomWorldMat.NONE, hipX, hipY + 0.35f, hipZ, 2.2f, 1.4f, 2.6f, 4, 7, pal.boneR * 0.94f, pal.boneG * 0.92f, pal.boneB * 0.86f)
        val femEndX = hipX - sH * 6.2f + cH * 1.4f
        val femEndZ = hipZ + cH * 6.2f + sH * 1.4f
        val femEndY = WorldGeography.renderedTerrainY(femEndX, femEndZ) + 0.68f
        m.addCylinderWorld(MatId.STONE_LIGHT, CustomWorldMat.NONE, hipX, hipY + 0.25f, hipZ, femEndX, femEndY, femEndZ, 0.66f, 0.52f, 7, pal.boneR, pal.boneG, pal.boneB)
        m.addEllipsoidWorld(MatId.STONE_LIGHT, CustomWorldMat.NONE, femEndX, femEndY, femEndZ, 0.95f, 0.72f, 0.95f, 4, 6, pal.boneR, pal.boneG, pal.boneB)
    }

    private fun buildSpiralAmmoniteSlab(
        m: ArchMeshBuilder,
        cx: Float, cz: Float,
        scale: Float, yaw: Float,
        pal: FossilPalette, seed: Int
    ) {
        val gy = WorldGeography.renderedTerrainY(cx, cz)
        // Sedimentary rock matrix slab holding the fossil
        m.addEllipsoidWorld(
            MatId.STONE_LIGHT, CustomWorldMat.NONE,
            cx, gy + 0.26f * scale, cz,
            scale * 1.85f, 0.52f * scale, scale * 1.55f, 4, 8,
            pal.strataR * 0.84f, pal.strataG * 0.82f, pal.strataB * 0.78f
        )
        // Coiled Logarithmic Spiral Ammonite Shell (18 connected ribbed segments!)
        val segCount = 18
        var prevX = cx; var prevZ = cz
        val shellY = gy + 0.68f * scale
        for (i in 0..segCount) {
            val t = i.toFloat() / segCount
            val theta = yaw + t * TWO_PI * 2.15f
            val rad = (0.14f + t * 1.18f) * scale
            val px = cx + cos(theta) * rad
            val pz = cz + sin(theta) * rad
            if (i > 0) {
                val r0 = (0.08f + (i - 1).toFloat() / segCount * 0.34f) * scale
                val r1 = (0.08f + t * 0.36f) * scale
                val ribTone = if (i % 2 == 0) 1.04f else 0.90f
                m.addCylinderWorld(
                    MatId.STONE_LIGHT, CustomWorldMat.NONE,
                    prevX, shellY, prevZ,
                    px, shellY + t * 0.14f * scale, pz,
                    r0, r1, 6,
                    pal.ammoniteR * ribTone, pal.ammoniteG * ribTone, pal.ammoniteB * ribTone
                )
            }
            prevX = px; prevZ = pz
        }
        // Small trilobite / shell relief nodule next to the ammonite
        val off = scale * 1.45f
        val tx = cx + cos(yaw + 1.2f) * off
        val tz = cz + sin(yaw + 1.2f) * off
        val tgy = WorldGeography.renderedTerrainY(tx, tz) + 0.35f
        m.addEllipsoidWorld(MatId.STONE_LIGHT, CustomWorldMat.NONE, tx, tgy, tz, 0.75f * scale, 0.28f * scale, 0.45f * scale, 3, 6, pal.boneR * 0.88f, pal.boneG * 0.84f, pal.boneB * 0.75f)
        m.addShadowQuad(cx, gy + 0.28f, cz, scale * 2.1f, scale * 1.8f)
    }

    private fun buildExcavationCamp(
        m: ArchMeshBuilder,
        spec: WorldGeography.FossilSiteSpec,
        cR: Float, sR: Float
    ) {
        fun wx(lx: Float, lz: Float) = spec.x + lx * cR - lz * sR
        fun wz(lx: Float, lz: Float) = spec.z + lx * sR + lz * cR

        // 1. Canvas Paleontology Expedition Tent (off to one side of the excavation pit)
        val tentX = wx(-spec.rx * 0.48f, -spec.rz * 0.16f)
        val tentZ = wz(-spec.rx * 0.48f, -spec.rz * 0.16f)
        val tgy = WorldGeography.renderedTerrainY(tentX, tentZ) + 0.22f
        val tentYaw = spec.rot + 0.35f
        // Tent walls & pitched cream-canvas roof
        m.addBoxWorld(MatId.CANVAS_COLOR, CustomWorldMat.NONE, tentX, tgy + 1.35f, tentZ, 3.2f, 1.35f, 2.4f, tentYaw, 0.90f, 0.86f, 0.75f)
        m.addWedgePedimentWorld(MatId.CANVAS_COLOR, CustomWorldMat.NONE, tentX, tgy + 2.68f, tentZ, 3.55f, 1.75f, 2.65f, tentYaw + PI.toFloat() * 0.5f, 0.94f, 0.90f, 0.80f)
        m.addShadowQuad(tentX, tgy + 0.04f, tentZ, 4.4f, 3.6f)

        // 2. Timber A-Frame Excavation Hoist / Pulley Rig near the ribcage
        val hoistX = wx(spec.rx * 0.12f, -spec.rz * 0.30f)
        val hoistZ = wz(spec.rx * 0.12f, -spec.rz * 0.30f)
        val hgy = WorldGeography.renderedTerrainY(hoistX, hoistZ) + 0.24f
        val cH = cos(spec.rot); val sH = sin(spec.rot)
        val topX = hoistX; val topY = hgy + 6.4f; val topZ = hoistZ
        for (side in -1..1 step 2) {
            val bx = hoistX + cH * side * 2.4f - sH * 1.4f
            val bz = hoistZ + sH * side * 2.4f + cH * 1.4f
            m.addCylinderWorld(MatId.TIMBER_BARN, CustomWorldMat.NONE, bx, hgy, bz, topX, topY, topZ, 0.22f, 0.18f, 6, 0.58f, 0.42f, 0.26f)
        }
        val backX = hoistX + sH * 2.6f; val backZ = hoistZ - cH * 2.6f
        m.addCylinderWorld(MatId.TIMBER_BARN, CustomWorldMat.NONE, backX, hgy, backZ, topX, topY, topZ, 0.22f, 0.18f, 6, 0.58f, 0.42f, 0.26f)
        // Hanging hoist rope & fossil specimen crate
        m.addCylinderWorld(MatId.TIMBER_DARK, CustomWorldMat.NONE, topX, topY, topZ, topX, hgy + 2.2f, topZ, 0.07f, 0.07f, 5, 0.76f, 0.68f, 0.52f)
        m.addBoxWorld(MatId.TIMBER_BARN, CustomWorldMat.NONE, topX, hgy + 1.55f, topZ, 1.05f, 0.65f, 0.85f, spec.rot, 0.72f, 0.54f, 0.34f)

        // 3. Archaeological String-Grid Stakes framing the skeleton pit + Specimen Crates
        val stakeCorners = arrayOf(
            floatArrayOf(-spec.rx * 0.46f, -spec.rz * 0.28f),
            floatArrayOf(spec.rx * 0.46f, -spec.rz * 0.28f),
            floatArrayOf(spec.rx * 0.46f, spec.rz * 0.28f),
            floatArrayOf(-spec.rx * 0.46f, spec.rz * 0.28f)
        )
        for (i in 0 until 4) {
            val a = stakeCorners[i]; val b = stakeCorners[(i + 1) % 4]
            val ax = wx(a[0], a[1]); val az = wz(a[0], a[1])
            val bx = wx(b[0], b[1]); val bz = wz(b[0], b[1])
            val agy = WorldGeography.renderedTerrainY(ax, az) + 0.24f
            val bgy = WorldGeography.renderedTerrainY(bx, bz) + 0.24f
            m.addCylinderWorld(MatId.TIMBER_DARK, CustomWorldMat.NONE, ax, agy, az, ax, agy + 1.45f, az, 0.14f, 0.12f, 5, 0.56f, 0.40f, 0.24f)
            // Taut pale linen archaeological tape line
            m.addCylinderWorld(MatId.CANVAS_COLOR, CustomWorldMat.NONE, ax, agy + 1.15f, az, bx, bgy + 1.15f, bz, 0.06f, 0.06f, 4, 0.94f, 0.90f, 0.78f)
        }

        // Specimen crates & wooden walkway near tent
        for (ci in 0 until 3) {
            val cx = wx(-spec.rx * 0.38f + ci * 2.1f, -spec.rz * 0.24f + (ci % 2) * 1.4f)
            val cz = wz(-spec.rx * 0.38f + ci * 2.1f, -spec.rz * 0.24f + (ci % 2) * 1.4f)
            val cgy = WorldGeography.renderedTerrainY(cx, cz) + 0.24f
            m.addBoxWorld(MatId.TIMBER_BARN, CustomWorldMat.NONE, cx, cgy + 0.58f, cz, 0.85f, 0.58f, 0.72f, spec.rot + ci * 0.35f, 0.68f, 0.50f, 0.32f)
        }
    }

    // =========================================================================
    // PART 2: ANCIENT RUINS TERRAIN ("유적 지형")
    // =========================================================================
    private data class RuinsPalette(
        val stoneR: Float, val stoneG: Float, val stoneB: Float,
        val trimR: Float, val trimG: Float, val trimB: Float,
        val floorInnerR: Float, val floorInnerG: Float, val floorInnerB: Float,
        val floorOuterR: Float, val floorOuterG: Float, val floorOuterB: Float,
        val mossR: Float, val mossG: Float, val mossB: Float
    )

    private fun ruinsPalette(style: WorldGeography.RuinsStyle): RuinsPalette = when (style) {
        WorldGeography.RuinsStyle.CLASSICAL_TEMPLE -> RuinsPalette(
            0.88f, 0.85f, 0.78f,
            0.76f, 0.73f, 0.66f,
            0.74f, 0.72f, 0.64f,
            0.46f, 0.52f, 0.38f,
            0.30f, 0.48f, 0.24f
        )
        WorldGeography.RuinsStyle.SUNKEN_CITADEL -> RuinsPalette(
            0.72f, 0.70f, 0.66f,
            0.58f, 0.57f, 0.53f,
            0.60f, 0.60f, 0.54f,
            0.38f, 0.46f, 0.34f,
            0.26f, 0.46f, 0.22f
        )
        WorldGeography.RuinsStyle.MEGALITH_SANCTUARY -> RuinsPalette(
            0.66f, 0.67f, 0.64f,
            0.54f, 0.55f, 0.52f,
            0.58f, 0.60f, 0.52f,
            0.36f, 0.48f, 0.30f,
            0.28f, 0.50f, 0.24f
        )
        WorldGeography.RuinsStyle.ANCIENT_AQUEDUCT -> RuinsPalette(
            0.84f, 0.76f, 0.64f,
            0.70f, 0.62f, 0.52f,
            0.70f, 0.64f, 0.54f,
            0.44f, 0.50f, 0.36f,
            0.30f, 0.48f, 0.25f
        )
    }

    private fun buildSingleRuinsSite(m: ArchMeshBuilder, spec: WorldGeography.RuinsSiteSpec) {
        val pal = ruinsPalette(spec.style)
        val cR = cos(spec.rot); val sR = sin(spec.rot)
        fun wx(lx: Float, lz: Float) = spec.x + lx * cR - lz * sR
        fun wz(lx: Float, lz: Float) = spec.z + lx * sR + lz * cR

        // 1. Overgrown Mossy Flagstone Plaza & Sunken Courtyard Base
        addOrganicGroundPad(
            m, MatId.STONE_LIGHT, spec.x, spec.z, spec.rx, spec.rz, spec.rot, spec.seed,
            pal.floorInnerR, pal.floorInnerG, pal.floorInnerB,
            pal.floorOuterR, pal.floorOuterG, pal.floorOuterB,
            centerLift = 0.26f, rimLift = 0.14f
        )

        // 2. Monumental Style-Specific Ruin Centerpiece
        when (spec.style) {
            WorldGeography.RuinsStyle.CLASSICAL_TEMPLE -> buildClassicalTempleRuins(m, spec, pal, cR, sR)
            WorldGeography.RuinsStyle.SUNKEN_CITADEL -> buildSunkenCitadelRuins(m, spec, pal, cR, sR)
            WorldGeography.RuinsStyle.MEGALITH_SANCTUARY -> buildMegalithSanctuaryRuins(m, spec, pal, cR, sR)
            WorldGeography.RuinsStyle.ANCIENT_AQUEDUCT -> buildAncientAqueductRuins(m, spec, pal, cR, sR)
        }

        // 3. Secondary Ruins Relics: Tall Tapered Carved Obelisk + Fallen Column Drums & Scattered Ashlar Blocks
        val obX = wx(spec.rx * 0.42f, -spec.rz * 0.24f)
        val obZ = wz(spec.rx * 0.42f, -spec.rz * 0.24f)
        buildCarvedObelisk(m, obX, obZ, spec.rot + 0.25f, pal, height = if (spec.isAurelia) 13.5f else 11.8f)

        val rubbleCount = if (spec.isAurelia) 16 else 12
        for (i in 0 until rubbleCount) {
            val ang = hash01(spec.seed, 310 + i * 5) * TWO_PI
            val rF = 0.34f + hash01(spec.seed, 311 + i * 5) * 0.48f
            val rxp = wx(cos(ang) * spec.rx * rF, sin(ang) * spec.rz * rF)
            val rzp = wz(cos(ang) * spec.rx * rF, sin(ang) * spec.rz * rF)
            val rgy = WorldGeography.renderedTerrainY(rxp, rzp) + 0.26f
            val yaw = hash01(spec.seed, 312 + i * 5) * TWO_PI
            if (i % 3 == 0) {
                // Fallen fluted column drum lying on its side
                val len = 2.6f + hash01(spec.seed, 313 + i * 5) * 2.2f
                val rad = 0.72f + hash01(spec.seed, 314 + i * 5) * 0.22f
                m.addCylinderWorld(
                    MatId.STONE_LIGHT, CustomWorldMat.NONE,
                    rxp - cos(yaw) * len * 0.5f, rgy + rad * 0.75f, rzp - sin(yaw) * len * 0.5f,
                    rxp + cos(yaw) * len * 0.5f, rgy + rad * 0.75f, rzp + sin(yaw) * len * 0.5f,
                    rad, rad, 8, pal.stoneR * 0.94f, pal.stoneG * 0.94f, pal.stoneB * 0.92f
                )
            } else {
                // Weathered carved ashlar stone block
                val bw = 0.95f + hash01(spec.seed, 315 + i * 5) * 1.15f
                val bh = 0.55f + hash01(spec.seed, 316 + i * 5) * 0.75f
                val bd = 0.80f + hash01(spec.seed, 317 + i * 5) * 0.95f
                m.addBoxWorld(MatId.STONE_LIGHT, CustomWorldMat.NONE, rxp, rgy + bh * 0.5f, rzp, bw, bh, bd, yaw, pal.trimR, pal.trimG, pal.trimB)
            }
        }

        // 4. Optional Sunken Reflective Courtyard Rainwater Pool (live animated waterVerts!)
        if (spec.hasWaterPool) {
            val poolX = wx(-spec.rx * 0.36f, spec.rz * 0.26f)
            val poolZ = wz(-spec.rx * 0.36f, spec.rz * 0.26f)
            buildSunkenReflectingPool(m, poolX, poolZ, 9.5f, 6.2f, spec.rot, pal)
        }

        // 5. Overgrown Ancient Temple Oaks / Cypresses & Creeping Mossy Ivy Bushes (MatId.TREE_LEAVES)
        val treeCount = if (spec.isAurelia) 8 else 6
        for (i in 0 until treeCount) {
            val ang = (i.toFloat() / treeCount) * TWO_PI + hash01(spec.seed, 410 + i * 3) * 0.38f
            val wob = organicWobble(ang, spec.seed)
            val rF = 0.78f + hash01(spec.seed, 411 + i * 3) * 0.18f
            val tx = wx(cos(ang) * spec.rx * wob * rF, sin(ang) * spec.rz * wob * rF)
            val tz = wz(cos(ang) * spec.rx * wob * rF, sin(ang) * spec.rz * wob * rF)
            val tScale = 1.05f + hash01(spec.seed, 412 + i * 3) * 0.50f
            addAncientRuinsTree(m, tx, tz, tScale, isCypress = (i % 2 == 0), spec.seed + i * 61)
        }

        // Mossy ivy & fern clusters hugging the ruin stones
        val ivyCount = if (spec.isAurelia) 18 else 12
        for (i in 0 until ivyCount) {
            val ang = hash01(spec.seed, 510 + i * 3) * TWO_PI
            val rF = 0.22f + hash01(spec.seed, 511 + i * 3) * 0.56f
            val ix = wx(cos(ang) * spec.rx * rF, sin(ang) * spec.rz * rF)
            val iz = wz(cos(ang) * spec.rx * rF, sin(ang) * spec.rz * rF)
            val igy = WorldGeography.renderedTerrainY(ix, iz) + 0.25f
            val ir = 0.95f + hash01(spec.seed, 512 + i * 3) * 0.90f
            m.addEllipsoidWorld(
                MatId.TREE_LEAVES, CustomWorldMat.NONE,
                ix, igy + ir * 0.45f, iz,
                ir * 1.25f, ir * 0.58f, ir * 1.10f, 4, 7,
                pal.mossR * (0.90f + hash01(spec.seed, 513 + i) * 0.22f),
                pal.mossG * (0.90f + hash01(spec.seed, 514 + i) * 0.22f),
                pal.mossB
            )
        }

        m.flushZone()
    }

    private fun addFlutedColumn(
        m: ArchMeshBuilder,
        cx: Float, baseY: Float, cz: Float,
        height: Float, radius: Float,
        intactCapital: Boolean,
        yaw: Float,
        pal: RuinsPalette
    ) {
        // Plinth base
        m.addBoxWorld(MatId.STONE_LIGHT, CustomWorldMat.NONE, cx, baseY + 0.42f, cz, radius * 1.42f, 0.42f, radius * 1.42f, yaw, pal.trimR, pal.trimG, pal.trimB)
        // Tapered fluted shaft (10-sided cylinder)
        m.addCylinderWorld(
            MatId.STONE_LIGHT, CustomWorldMat.NONE,
            cx, baseY + 0.80f, cz,
            cx, baseY + height, cz,
            radius, radius * 0.88f, 10,
            pal.stoneR, pal.stoneG, pal.stoneB
        )
        if (intactCapital) {
            // Flared Doric/Ionic capital + abacus slab
            m.addCylinderWorld(
                MatId.STONE_LIGHT, CustomWorldMat.NONE,
                cx, baseY + height - 0.15f, cz,
                cx, baseY + height + 0.65f, cz,
                radius * 0.90f, radius * 1.32f, 10,
                pal.stoneR * 1.03f, pal.stoneG * 1.03f, pal.stoneB * 1.02f
            )
            m.addBoxWorld(MatId.STONE_LIGHT, CustomWorldMat.NONE, cx, baseY + height + 0.90f, cz, radius * 1.42f, 0.28f, radius * 1.42f, yaw, pal.stoneR, pal.stoneG, pal.stoneB)
        }
        m.addShadowQuad(cx, baseY + 0.06f, cz, radius * 2.4f, radius * 2.4f)
    }

    private fun addStoneArchway(
        m: ArchMeshBuilder,
        cx: Float, cz: Float,
        spanHalf: Float, pierHeight: Float, archThickness: Float, depthHalf: Float,
        yaw: Float,
        pal: RuinsPalette
    ) {
        val c = cos(yaw); val s = sin(yaw)
        fun wx(lx: Float, lz: Float) = cx + lx * c - lz * s
        fun wz(lx: Float, lz: Float) = cz + lx * s + lz * c
        val gy = WorldGeography.renderedTerrainY(cx, cz) + 0.24f

        // Left & Right Stone Piers + Cornice Caps
        for (side in -1..1 step 2) {
            val px = wx(side * (spanHalf + archThickness * 0.55f), 0f)
            val pz = wz(side * (spanHalf + archThickness * 0.55f), 0f)
            m.addBoxWorld(MatId.STONE_LIGHT, CustomWorldMat.NONE, px, gy + pierHeight * 0.5f, pz, archThickness * 0.68f, pierHeight * 0.5f, depthHalf, yaw, pal.stoneR, pal.stoneG, pal.stoneB)
            m.addBoxWorld(MatId.STONE_LIGHT, CustomWorldMat.NONE, px, gy + pierHeight + 0.30f, pz, archThickness * 0.80f, 0.32f, depthHalf * 1.12f, yaw, pal.trimR, pal.trimG, pal.trimB)
            m.addShadowQuad(px, gy + 0.05f, pz, archThickness * 1.5f, depthHalf * 1.8f)
        }
        // Semicircular 9-Voussoir Curved Stone Arch Ring
        val archSegs = 9
        val rArch = spanHalf + archThickness * 0.12f
        val springY = gy + pierHeight + 0.22f
        for (i in 0 until archSegs) {
            val a0 = PI.toFloat() * (i.toFloat() / archSegs)
            val a1 = PI.toFloat() * ((i + 1).toFloat() / archSegs)
            val p0x = wx(cos(a0) * rArch, 0f); val p0z = wz(cos(a0) * rArch, 0f)
            val p1x = wx(cos(a1) * rArch, 0f); val p1z = wz(cos(a1) * rArch, 0f)
            val y0 = springY + sin(a0) * rArch * 0.85f
            val y1 = springY + sin(a1) * rArch * 0.85f
            val shade = if (i % 2 == 0) 1.02f else 0.92f
            m.addCylinderWorld(
                MatId.STONE_LIGHT, CustomWorldMat.NONE,
                p0x, y0, p0z, p1x, y1, p1z,
                archThickness * 0.46f, archThickness * 0.46f, 7,
                pal.stoneR * shade, pal.stoneG * shade, pal.stoneB * shade
            )
        }
        // Crown Attics / Broken Entablature Beam above arch
        val crownY = springY + rArch * 0.85f + archThickness * 0.55f
        m.addBoxWorld(MatId.STONE_LIGHT, CustomWorldMat.NONE, cx, crownY, cz, spanHalf + archThickness * 1.05f, 0.72f, depthHalf * 0.95f, yaw, pal.trimR * 1.05f, pal.trimG * 1.05f, pal.trimB * 1.05f)
    }

    private fun buildClassicalTempleRuins(
        m: ArchMeshBuilder,
        spec: WorldGeography.RuinsSiteSpec,
        pal: RuinsPalette,
        cR: Float, sR: Float
    ) {
        fun wx(lx: Float, lz: Float) = spec.x + lx * cR - lz * sR
        fun wz(lx: Float, lz: Float) = spec.z + lx * sR + lz * cR

        val baseGy = WorldGeography.renderedTerrainY(spec.x, spec.z) + 0.24f
        val podW = 16.5f; val podD = 11.5f
        // 2-tier classical stylobate marble/limestone podium
        m.addBoxWorld(MatId.STONE_LIGHT, CustomWorldMat.NONE, spec.x, baseGy + 0.65f, spec.z, podW + 1.8f, 0.65f, podD + 1.8f, spec.rot, pal.trimR, pal.trimG, pal.trimB)
        m.addBoxWorld(MatId.STONE_LIGHT, CustomWorldMat.NONE, spec.x, baseGy + 1.75f, spec.z, podW, 0.55f, podD, spec.rot, pal.stoneR, pal.stoneG, pal.stoneB)
        val deckY = baseGy + 2.30f

        // Colonnade: 5x2 grand fluted columns; front portico intact supporting broken pediment, rear columns broken!
        val colHFull = 9.4f
        val xSlots = floatArrayOf(-13.2f, -6.6f, 0f, 6.6f, 13.2f)
        val zSlots = floatArrayOf(-8.2f, 8.2f)
        for ((xi, lx) in xSlots.withIndex()) {
            for ((zi, lz) in zSlots.withIndex()) {
                val px = wx(lx, lz); val pz = wz(lx, lz)
                val isIntactPortico = xi <= 2 && (zi == 0 || xi <= 1)
                val h = when {
                    isIntactPortico -> colHFull
                    xi == 3 && zi == 0 -> colHFull * 0.66f
                    xi == 4 && zi == 0 -> colHFull * 0.34f
                    xi == 2 && zi == 1 -> colHFull * 0.72f
                    xi == 3 && zi == 1 -> colHFull * 0.42f
                    else -> colHFull * 0.24f
                }
                addFlutedColumn(m, px, deckY, pz, h, 0.96f, intactCapital = isIntactPortico, yaw = spec.rot, pal = pal)
            }
        }
        // Intact Western Architrave & Half-Collapsed Triangular Pediment over the front portico
        val archiX = wx(-7.2f, 0f); val archiZ = wz(-7.2f, 0f)
        val entY = deckY + colHFull + 1.55f
        m.addBoxWorld(MatId.STONE_LIGHT, CustomWorldMat.NONE, wx(-7.2f, -8.2f), entY, wz(-7.2f, -8.2f), 7.6f, 0.85f, 1.35f, spec.rot, pal.stoneR, pal.stoneG, pal.stoneB)
        m.addBoxWorld(MatId.STONE_LIGHT, CustomWorldMat.NONE, wx(-9.8f, 8.2f), entY, wz(-9.8f, 8.2f), 4.6f, 0.85f, 1.35f, spec.rot, pal.stoneR, pal.stoneG, pal.stoneB)
        // Cross architrave & dramatic triangular Greek temple pediment on west gable!
        val gableX = wx(-13.2f, 0f); val gableZ = wz(-13.2f, 0f)
        m.addBoxWorld(MatId.STONE_LIGHT, CustomWorldMat.NONE, gableX, entY, gableZ, 1.45f, 0.88f, 9.6f, spec.rot, pal.stoneR, pal.stoneG, pal.stoneB)
        m.addWedgePedimentWorld(MatId.STONE_LIGHT, CustomWorldMat.NONE, gableX, entY + 0.85f, gableZ, 9.9f, 3.85f, 1.65f, spec.rot + PI.toFloat() * 0.5f, pal.stoneR * 1.02f, pal.stoneG * 1.02f, pal.stoneB * 1.00f)

        // Broken Triumphal Entrance Archway leading onto the temple plaza
        addStoneArchway(m, wx(spec.rx * 0.36f, spec.rz * 0.14f), wz(spec.rx * 0.36f, spec.rz * 0.14f), 3.2f, 5.4f, 1.65f, 1.45f, spec.rot + PI.toFloat() * 0.5f, pal)
        m.addShadowQuad(archiX, baseGy + 0.08f, archiZ, 18f, 13f)
    }

    private fun buildSunkenCitadelRuins(
        m: ArchMeshBuilder,
        spec: WorldGeography.RuinsSiteSpec,
        pal: RuinsPalette,
        cR: Float, sR: Float
    ) {
        fun wx(lx: Float, lz: Float) = spec.x + lx * cR - lz * sR
        fun wz(lx: Float, lz: Float) = spec.z + lx * sR + lz * cR

        // Monumental Triumphal Citadel Gate Arch at the center
        addStoneArchway(m, wx(0f, -6f), wz(0f, -6f), 4.4f, 7.2f, 2.2f, 2.1f, spec.rot, pal)

        // Jagged Ruined Curtain Wall Wings + Collapsed Round Corner Watchtower
        val wallSegs = arrayOf(
            floatArrayOf(-12.5f, -6f, 6.2f, 4.6f, 1.55f, 0f),
            floatArrayOf(12.2f, -6f, 5.8f, 3.4f, 1.55f, 0f),
            floatArrayOf(-17.8f, 4.5f, 1.55f, 3.8f, 8.8f, 0f),
            floatArrayOf(16.8f, 3.2f, 1.55f, 2.9f, 7.2f, 0f)
        )
        for (ws in wallSegs) {
            val px = wx(ws[0], ws[1]); val pz = wz(ws[0], ws[1])
            val gy = WorldGeography.renderedTerrainY(px, pz) + 0.24f
            m.addBoxWorld(MatId.STONE_LIGHT, CustomWorldMat.NONE, px, gy + ws[3] * 0.5f, pz, ws[2], ws[3] * 0.5f, ws[4], spec.rot + ws[5], pal.stoneR * 0.94f, pal.stoneG * 0.94f, pal.stoneB * 0.92f)
            // Crenellation teeth remnants on top of intact wall sections
            if (ws[2] > 3f) {
                for (ci in -1..1) {
                    val mx = wx(ws[0] + ci * 3.4f, ws[1]); val mz = wz(ws[0] + ci * 3.4f, ws[1])
                    m.addBoxWorld(MatId.STONE_LIGHT, CustomWorldMat.NONE, mx, gy + ws[3] + 0.72f, mz, 0.95f, 0.72f, ws[4] * 0.92f, spec.rot, pal.trimR, pal.trimG, pal.trimB)
                }
            }
        }
        // Broken Round Citadel Watchtower Stump
        val twX = wx(-18.2f, -6.2f); val twZ = wz(-18.2f, -6.2f)
        val twGy = WorldGeography.renderedTerrainY(twX, twZ) + 0.24f
        m.addCylinderWorld(MatId.STONE_LIGHT, CustomWorldMat.NONE, twX, twGy, twZ, twX, twGy + 8.6f, twZ, 4.1f, 3.8f, 12, pal.stoneR * 0.92f, pal.stoneG * 0.92f, pal.stoneB * 0.90f)
        m.addShadowQuad(twX, twGy + 0.06f, twZ, 5.2f, 5.2f)
    }

    private fun buildMegalithSanctuaryRuins(
        m: ArchMeshBuilder,
        spec: WorldGeography.RuinsSiteSpec,
        pal: RuinsPalette,
        cR: Float, sR: Float
    ) {
        fun wx(lx: Float, lz: Float) = spec.x + lx * cR - lz * sR
        fun wz(lx: Float, lz: Float) = spec.z + lx * sR + lz * cR

        val cGy = WorldGeography.renderedTerrainY(spec.x, spec.z) + 0.24f
        // Central Stepped Circular Sun-Altar Dais
        m.addCylinderWorld(MatId.STONE_LIGHT, CustomWorldMat.NONE, spec.x, cGy, spec.z, spec.x, cGy + 0.95f, spec.z, 7.6f, 7.2f, 16, pal.trimR, pal.trimG, pal.trimB)
        m.addCylinderWorld(MatId.STONE_LIGHT, CustomWorldMat.NONE, spec.x, cGy + 0.95f, spec.z, spec.x, cGy + 1.85f, spec.z, 5.2f, 4.9f, 14, pal.stoneR, pal.stoneG, pal.stoneB)
        m.addBoxWorld(MatId.STONE_LIGHT, CustomWorldMat.NONE, spec.x, cGy + 2.55f, spec.z, 2.2f, 0.72f, 1.35f, spec.rot, pal.stoneR * 1.04f, pal.stoneG * 1.04f, pal.stoneB * 1.02f)

        // Grand Stonehenge-style Ring of 8 Colossal Standing Megaliths & 4 Lintel Trilithons
        val ringR = 16.5f
        val pairCount = 6
        for (i in 0 until pairCount) {
            val aCenter = spec.rot + (i.toFloat() / pairCount) * TWO_PI
            val tang = aCenter + PI.toFloat() * 0.5f
            val h1 = 6.8f + (i % 3) * 1.4f
            val h2 = if (i % 2 == 0) h1 else h1 * 0.62f
            val p1x = spec.x + cos(aCenter - 0.14f) * ringR
            val p1z = spec.z + sin(aCenter - 0.14f) * ringR
            val p2x = spec.x + cos(aCenter + 0.14f) * ringR
            val p2z = spec.z + sin(aCenter + 0.14f) * ringR
            val gy1 = WorldGeography.renderedTerrainY(p1x, p1z) + 0.22f
            val gy2 = WorldGeography.renderedTerrainY(p2x, p2z) + 0.22f
            m.addBoxWorld(MatId.STONE_LIGHT, CustomWorldMat.NONE, p1x, gy1 + h1 * 0.5f, p1z, 1.25f, h1 * 0.5f, 0.95f, tang, pal.stoneR, pal.stoneG, pal.stoneB)
            m.addBoxWorld(MatId.STONE_LIGHT, CustomWorldMat.NONE, p2x, gy2 + h2 * 0.5f, p2z, 1.25f, h2 * 0.5f, 0.95f, tang, pal.stoneR * 0.95f, pal.stoneG * 0.95f, pal.stoneB * 0.94f)
            // Intact massive horizontal lintel cap across matched trilithon pairs!
            if (i % 2 == 0) {
                val mx = (p1x + p2x) * 0.5f; val mz = (p1z + p2z) * 0.5f
                val topY = max(gy1, gy2) + h1 + 0.72f
                m.addBoxWorld(MatId.STONE_LIGHT, CustomWorldMat.NONE, mx, topY, mz, 3.85f, 0.78f, 1.18f, tang, pal.trimR * 1.08f, pal.trimG * 1.08f, pal.trimB * 1.08f)
            }
            m.addShadowQuad(p1x, gy1 + 0.06f, p1z, 2.4f, 2.4f)
            m.addShadowQuad(p2x, gy2 + 0.06f, p2z, 2.4f, 2.4f)
        }
    }

    private fun buildAncientAqueductRuins(
        m: ArchMeshBuilder,
        spec: WorldGeography.RuinsSiteSpec,
        pal: RuinsPalette,
        cR: Float, sR: Float
    ) {
        fun wx(lx: Float, lz: Float) = spec.x + lx * cR - lz * sR
        fun wz(lx: Float, lz: Float) = spec.z + lx * sR + lz * cR

        // Dramatic 4-Span Roman Stone Aqueduct Arcade cutting cleanly across the ruin site
        val spanStep = 10.6f
        for (i in -1..1) {
            val lx = i * spanStep
            addStoneArchway(m, wx(lx, -4.5f), wz(lx, -4.5f), 3.9f, 7.6f, 1.65f, 1.85f, spec.rot, pal)
        }
        // Broken End Pier standing alone across a collapsed gap
        val endX = wx(2.15f * spanStep, -4.5f); val endZ = wz(2.15f * spanStep, -4.5f)
        val eGy = WorldGeography.renderedTerrainY(endX, endZ) + 0.24f
        m.addBoxWorld(MatId.STONE_LIGHT, CustomWorldMat.NONE, endX, eGy + 3.4f, endZ, 1.45f, 3.4f, 1.85f, spec.rot, pal.stoneR, pal.stoneG, pal.stoneB)

        // Overhead Ancient Stone Water-Channel Trough Walls along the intact 3-arch span
        val channelCenterY = WorldGeography.renderedTerrainY(wx(0f, -4.5f), wz(0f, -4.5f)) + 13.05f
        for (side in -1..1 step 2) {
            val px = wx(0f, -4.5f + side * 1.45f); val pz = wz(0f, -4.5f + side * 1.45f)
            m.addBoxWorld(MatId.STONE_LIGHT, CustomWorldMat.NONE, px, channelCenterY, pz, spanStep * 1.52f, 0.78f, 0.36f, spec.rot, pal.trimR, pal.trimG, pal.trimB)
        }
    }

    private fun buildCarvedObelisk(
        m: ArchMeshBuilder,
        cx: Float, cz: Float,
        yaw: Float,
        pal: RuinsPalette,
        height: Float
    ) {
        val gy = WorldGeography.renderedTerrainY(cx, cz) + 0.24f
        // Stepped Pedestal Base
        m.addBoxWorld(MatId.STONE_LIGHT, CustomWorldMat.NONE, cx, gy + 0.65f, cz, 2.35f, 0.65f, 2.35f, yaw, pal.trimR, pal.trimG, pal.trimB)
        m.addBoxWorld(MatId.STONE_LIGHT, CustomWorldMat.NONE, cx, gy + 1.65f, cz, 1.72f, 0.45f, 1.72f, yaw, pal.stoneR, pal.stoneG, pal.stoneB)
        // Tapered 4-Sided Obelisk Shaft + Pyramidion Apex
        m.addCylinderWorld(MatId.STONE_LIGHT, CustomWorldMat.NONE, cx, gy + 2.0f, cz, cx, gy + height - 1.6f, cz, 1.25f, 0.76f, 4, pal.stoneR * 1.02f, pal.stoneG * 1.02f, pal.stoneB)
        m.addCylinderWorld(MatId.STONE_LIGHT, CustomWorldMat.NONE, cx, gy + height - 1.6f, cz, cx, gy + height, cz, 0.76f, 0.04f, 4, pal.stoneR * 1.08f, pal.stoneG * 1.06f, pal.stoneB * 0.96f)
        m.addShadowQuad(cx, gy + 0.06f, cz, 3.2f, 3.2f)
    }

    private fun buildSunkenReflectingPool(
        m: ArchMeshBuilder,
        cx: Float, cz: Float,
        halfW: Float, halfD: Float,
        yaw: Float,
        pal: RuinsPalette
    ) {
        val c = cos(yaw); val s = sin(yaw)
        fun wx(lx: Float, lz: Float) = cx + lx * c - lz * s
        fun wz(lx: Float, lz: Float) = cz + lx * s + lz * c
        val gy = WorldGeography.renderedTerrainY(cx, cz) + 0.24f

        // 4 Weathered Stone Pool Coping Curbs
        m.addBoxWorld(MatId.STONE_LIGHT, CustomWorldMat.NONE, wx(0f, -halfD), gy + 0.45f, wz(0f, -halfD), halfW + 0.75f, 0.45f, 0.75f, yaw, pal.trimR, pal.trimG, pal.trimB)
        m.addBoxWorld(MatId.STONE_LIGHT, CustomWorldMat.NONE, wx(0f, halfD), gy + 0.45f, wz(0f, halfD), halfW + 0.75f, 0.45f, 0.75f, yaw, pal.trimR, pal.trimG, pal.trimB)
        m.addBoxWorld(MatId.STONE_LIGHT, CustomWorldMat.NONE, wx(-halfW, 0f), gy + 0.45f, wz(-halfW, 0f), 0.75f, 0.45f, halfD, yaw, pal.trimR, pal.trimG, pal.trimB)
        m.addBoxWorld(MatId.STONE_LIGHT, CustomWorldMat.NONE, wx(halfW, 0f), gy + 0.45f, wz(halfW, 0f), 0.75f, 0.45f, halfD, yaw, pal.trimR, pal.trimG, pal.trimB)
        // Dark Mossy Basin Floor
        m.addBoxWorld(MatId.STONE_LIGHT, CustomWorldMat.NONE, cx, gy + 0.16f, cz, halfW - 0.55f, 0.16f, halfD - 0.55f, yaw, 0.24f, 0.30f, 0.26f)
        // Live Reflective Rainwater Surface (5-float/vertex waterVerts!)
        val wY = gy + 0.54f
        val x0 = wx(-halfW + 0.55f, -halfD + 0.55f); val z0 = wz(-halfW + 0.55f, -halfD + 0.55f)
        val x1 = wx(-halfW + 0.55f, halfD - 0.55f); val z1 = wz(-halfW + 0.55f, halfD - 0.55f)
        val x2 = wx(halfW - 0.55f, halfD - 0.55f); val z2 = wz(halfW - 0.55f, halfD - 0.55f)
        val x3 = wx(halfW - 0.55f, -halfD + 0.55f); val z3 = wz(halfW - 0.55f, -halfD + 0.55f)
        m.addWaterQuad(x0, z0, x1, z1, x2, z2, x3, z3, wY, depthNeg = -1.45f)
    }

    private fun addAncientRuinsTree(
        m: ArchMeshBuilder,
        cx: Float, cz: Float,
        scale: Float,
        isCypress: Boolean,
        seed: Int
    ) {
        val gy = WorldGeography.renderedTerrainY(cx, cz) + 0.16f
        if (isCypress) {
            // Tall slender Mediterranean temple cypress
            val h = 11.2f * scale
            m.addCylinderWorld(MatId.TREE_BARK, CustomWorldMat.NONE, cx, gy, cz, cx, gy + h * 0.35f, cz, 0.42f * scale, 0.26f * scale, 6, 0.42f, 0.32f, 0.22f)
            for (tier in 0 until 3) {
                val ty = gy + (2.8f + tier * 2.5f) * scale
                val tr = (1.65f - tier * 0.34f) * scale
                val th = (2.8f - tier * 0.25f) * scale
                val shade = 0.88f + tier * 0.08f
                m.addEllipsoidWorld(MatId.TREE_LEAVES, CustomWorldMat.NONE, cx, ty, cz, tr, th, tr, 4, 7, 0.20f * shade, 0.40f * shade, 0.22f * shade)
            }
            m.addShadowQuad(cx, gy + 0.08f, cz, 2.4f * scale, 2.4f * scale)
        } else {
            // Gnarled ancient temple oak with multi-crown living MatId.TREE_LEAVES canopy
            val h = 5.4f * scale
            val leanX = (hash01(seed, 1) - 0.5f) * 1.4f * scale
            val leanZ = (hash01(seed, 2) - 0.5f) * 1.4f * scale
            m.addCylinderWorld(MatId.TREE_BARK, CustomWorldMat.NONE, cx, gy, cz, cx + leanX, gy + h, cz + leanZ, 0.68f * scale, 0.42f * scale, 7, 0.44f, 0.35f, 0.25f)
            for (ci in 0 until 4) {
                val ang = ci * (TWO_PI * 0.25f) + hash01(seed, 10 + ci) * 0.6f
                val dist = (if (ci == 0) 0f else 2.2f) * scale
                val bx = cx + leanX + cos(ang) * dist
                val bz = cz + leanZ + sin(ang) * dist
                val by = gy + h + (if (ci == 0) 1.8f else 0.7f) * scale
                val cr = (if (ci == 0) 3.4f else 2.5f) * scale
                val gTint = 0.90f + hash01(seed, 20 + ci) * 0.18f
                m.addEllipsoidWorld(MatId.TREE_LEAVES, CustomWorldMat.NONE, bx, by, bz, cr, cr * 0.68f, cr, 4, 8, 0.26f * gTint, 0.48f * gTint, 0.20f * gTint)
            }
            m.addShadowQuad(cx + leanX * 0.5f, gy + 0.08f, cz + leanZ * 0.5f, 4.4f * scale, 4.4f * scale)
        }
    }

    fun buildFossilAndRuins(includeAurelia: Boolean, includeOuter: Boolean): WorldFossilRuinsData {
        val m = ArchMeshBuilder()
        for (spec in WorldGeography.fossilSites) {
            if (spec.isAurelia && !includeAurelia) continue
            if (!spec.isAurelia && !includeOuter) continue
            buildSingleFossilSite(m, spec)
        }
        for (spec in WorldGeography.ruinsSites) {
            if (spec.isAurelia && !includeAurelia) continue
            if (!spec.isAurelia && !includeOuter) continue
            buildSingleRuinsSite(m, spec)
        }
        return m.build()
    }
}
