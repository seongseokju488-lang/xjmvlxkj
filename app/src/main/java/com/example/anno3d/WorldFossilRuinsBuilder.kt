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

    internal fun lin(c: Float): Float = c.coerceIn(0f, 1f).pow(2.2f)

    internal fun hash01(seed: Int, salt: Int): Float {
        var x = seed * 374761393 + salt * 668265263
        x = (x xor (x ushr 13)) * 1274126177
        x = x xor (x ushr 16)
        return (x and 0x7FFFFFFF).toFloat() / 0x7FFFFFFF.toFloat()
    }

    internal fun organicWobble(ang: Float, seed: Int): Float {
        val p1 = (seed % 23) * 0.39f
        val p2 = (seed % 37) * 0.27f
        return 1f + 0.11f * sin(ang * 2f + p1) +
            0.08f * cos(ang * 3f - p2) +
            0.04f * sin(ang * 5f + p1 * 1.3f)
    }

    internal class ArchMeshBuilder {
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

        /**
         * Sculpted angular-faceted natural 3D boulder / rock formation with multi-frequency
         * seeded radial perturbation, flattened seated underside for sand/mud embedding, and
         * smooth per-vertex shading using the 1024x1024 NATURAL_ROCK PBR material.
         */
        fun addSculptedBoulderWorld(
            cx: Float, cy: Float, cz: Float,
            rx: Float, ry: Float, rz: Float,
            yaw: Float, seed: Int,
            r: Float, g: Float, b: Float,
            rings: Int = 5, segs: Int = 10
        ) {
            val bk = bucket(MatId.STONE_LIGHT, CustomWorldMat.NATURAL_ROCK, (rings + 1) * (segs + 1))
            val lr = lin(r); val lg = lin(g); val lb = lin(b)
            val cY = cos(yaw); val sY = sin(yaw)
            val p1 = (seed % 31) * 0.43f
            val p2 = (seed % 47) * 0.31f
            val p3 = (seed % 61) * 0.23f
            val p4 = (seed % 19) * 0.57f
            val rows = Array(rings + 1) { IntArray(segs + 1) }

            for (ri in 0..rings) {
                val phi = (ri.toFloat() / rings) * PI.toFloat()
                val sp = sin(phi)
                val cp = cos(phi)
                val baseAo = 0.72f + 0.28f * ((cp + 1f) * 0.5f)
                val strataBand = 0.94f + 0.08f * sin(cp * 7.5f + p4)
                for (si in 0..segs) {
                    val th = (si.toFloat() / segs) * TWO_PI
                    val cT = cos(th); val sT = sin(th)
                    val dx0 = sp * cT
                    val dy0 = cp
                    val dz0 = sp * sT
                    // Multi-octave angular rock facet displacement
                    val facet = 1f +
                        0.19f * sin(th * 2f + p1) * sp +
                        0.13f * cos(th * 3f - p2) * sp +
                        0.08f * sin(th * 5f + phi * 2f + p3) * sp +
                        0.09f * cos(phi * 3f + p4)
                    val lx = dx0 * rx * facet
                    val yFlat = if (dy0 < -0.15f) 0.54f else 1.0f
                    val ly = dy0 * ry * facet * yFlat
                    val lz = dz0 * rz * facet
                    val wx = cx + lx * cY - lz * sY
                    val wz = cz + lx * sY + lz * cY
                    val wy = cy + ly
                    // Approximate outward normal rotated into world space
                    val rnx = dx0 * cY - dz0 * sY
                    val rnz = dx0 * sY + dz0 * cY
                    val nLen = sqrt(rnx * rnx + dy0 * dy0 + rnz * rnz).coerceAtLeast(0.001f)
                    val shade = (baseAo * strataBand).coerceIn(0.60f, 1.08f)
                    rows[ri][si] = bk.pushVert(
                        wx, wy, wz,
                        rnx / nLen, dy0 / nLen, rnz / nLen,
                        si.toFloat() / segs * 2.2f, ri.toFloat() / rings * 1.6f,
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

        /**
         * Tapered rectangular prism (bottom half-extents bx/bz -> top half-extents tx/tz)
         * for stepped stylobates, battered fortress walls, chamfered cornices, and crisp 4-sided obelisks.
         */
        fun addTaperedBoxWorld(
            mat: MatId, custom: CustomWorldMat,
            cx: Float, baseY: Float, cz: Float,
            bx: Float, bz: Float,
            tx: Float, tz: Float,
            height: Float,
            yaw: Float,
            r: Float, g: Float, b: Float,
            topTint: Float = 1.04f,
            botTint: Float = 0.88f
        ) {
            val bk = bucket(mat, custom, 24)
            val lr = lin(r); val lg = lin(g); val lb = lin(b)
            val c = cos(yaw); val s = sin(yaw)
            fun wx(lx: Float, lz: Float) = cx + lx * c - lz * s
            fun wz(lx: Float, lz: Float) = cz + lx * s + lz * c
            val topY = baseY + height
            val uScale = (max(bx, tx) * 0.45f).coerceAtLeast(0.35f)
            val wScale = (max(bz, tz) * 0.45f).coerceAtLeast(0.35f)
            val vScale = (height * 0.38f).coerceAtLeast(0.35f)

            fun quad(
                ax: Float, ay: Float, az: Float, ta: Float,
                px: Float, py: Float, pz: Float, tp: Float,
                dx: Float, dy: Float, dz: Float, td: Float,
                ex: Float, ey: Float, ez: Float, te: Float,
                lnx: Float, lny: Float, lnz: Float,
                us: Float, vs: Float
            ) {
                val nLen = sqrt(lnx * lnx + lny * lny + lnz * lnz).coerceAtLeast(0.001f)
                val nnx = lnx / nLen; val nny = lny / nLen; val nnz = lnz / nLen
                val nx = nnx * c - nnz * s
                val nz = nnx * s + nnz * c
                val i0 = bk.pushVert(wx(ax, az), ay, wz(ax, az), nx, nny, nz, 0f, 0f, lr * ta, lg * ta, lb * ta)
                val i1 = bk.pushVert(wx(px, pz), py, wz(px, pz), nx, nny, nz, us, 0f, lr * tp, lg * tp, lb * tp)
                val i2 = bk.pushVert(wx(dx, dz), dy, wz(dx, dz), nx, nny, nz, us, vs, lr * td, lg * td, lb * td)
                val i3 = bk.pushVert(wx(ex, ez), ey, wz(ex, ez), nx, nny, nz, 0f, vs, lr * te, lg * te, lb * te)
                bk.pushTri(i0, i1, i2)
                bk.pushTri(i0, i2, i3)
            }
            val dzSlope = bz - tz
            val dxSlope = bx - tx
            // Top cap
            if (tx > 0.01f && tz > 0.01f) {
                quad(
                    -tx, topY, -tz, topTint,
                    -tx, topY, tz, topTint,
                    tx, topY, tz, topTint,
                    tx, topY, -tz, topTint,
                    0f, 1f, 0f, uScale, wScale
                )
            }
            // +Z front
            quad(
                -bx, baseY, bz, botTint,
                bx, baseY, bz, botTint,
                tx, topY, tz, topTint,
                -tx, topY, tz, topTint,
                0f, dzSlope, height, uScale, vScale
            )
            // -Z back
            quad(
                bx, baseY, -bz, botTint,
                -bx, baseY, -bz, botTint,
                -tx, topY, -tz, topTint,
                tx, topY, -tz, topTint,
                0f, dzSlope, -height, uScale, vScale
            )
            // +X right
            quad(
                bx, baseY, bz, botTint,
                bx, baseY, -bz, botTint,
                tx, topY, -tz, topTint,
                tx, topY, tz, topTint,
                height, dxSlope, 0f, wScale, vScale
            )
            // -X left
            quad(
                -bx, baseY, -bz, botTint,
                -bx, baseY, bz, botTint,
                -tx, topY, tz, topTint,
                -tx, topY, -tz, topTint,
                -height, dxSlope, 0f, wScale, vScale
            )
        }

        /**
         * Oriented 3D box supporting yaw + pitch (around local Z) for radial wedge arch voussoirs,
         * leaning megaliths, fallen broken lintels, and tilted ruined flagstones.
         */
        fun addTiltedBoxWorld(
            mat: MatId, custom: CustomWorldMat,
            cx: Float, cy: Float, cz: Float,
            hx: Float, hy: Float, hz: Float,
            yaw: Float, tiltZ: Float,
            r: Float, g: Float, b: Float
        ) {
            val bk = bucket(mat, custom, 24)
            val lr = lin(r); val lg = lin(g); val lb = lin(b)
            val cyaw = cos(yaw); val syaw = sin(yaw)
            val ct = cos(tiltZ); val st = sin(tiltZ)
            fun vx(lx: Float, ly: Float, lz: Float): Float {
                val rx = lx * ct - ly * st
                return cx + rx * cyaw - lz * syaw
            }
            fun vy(lx: Float, ly: Float): Float = cy + lx * st + ly * ct
            fun vz(lx: Float, ly: Float, lz: Float): Float {
                val rx = lx * ct - ly * st
                return cz + rx * syaw + lz * cyaw
            }
            fun quad(
                ax: Float, ay: Float, az: Float,
                bx: Float, by: Float, bz: Float,
                dx: Float, dy: Float, dz: Float,
                ex: Float, ey: Float, ez: Float,
                lnx: Float, lny: Float, lnz: Float,
                us: Float, vs: Float
            ) {
                val rnx = lnx * ct - lny * st
                val rny = lnx * st + lny * ct
                val nx = rnx * cyaw - lnz * syaw
                val nz = rnx * syaw + lnz * cyaw
                val i0 = bk.pushVert(vx(ax, ay, az), vy(ax, ay), vz(ax, ay, az), nx, rny, nz, 0f, 0f, lr, lg, lb)
                val i1 = bk.pushVert(vx(bx, by, bz), vy(bx, by), vz(bx, by, bz), nx, rny, nz, us, 0f, lr, lg, lb)
                val i2 = bk.pushVert(vx(dx, dy, dz), vy(dx, dy), vz(dx, dy, dz), nx, rny, nz, us, vs, lr, lg, lb)
                val i3 = bk.pushVert(vx(ex, ey, ez), vy(ex, ey), vz(ex, ey, ez), nx, rny, nz, 0f, vs, lr, lg, lb)
                bk.pushTri(i0, i1, i2)
                bk.pushTri(i0, i2, i3)
            }
            val uX = (hx * 0.45f).coerceAtLeast(0.35f)
            val uZ = (hz * 0.45f).coerceAtLeast(0.35f)
            val vY = (hy * 0.45f).coerceAtLeast(0.35f)
            // Top
            quad(-hx, hy, -hz, -hx, hy, hz, hx, hy, hz, hx, hy, -hz, 0f, 1f, 0f, uX, uZ)
            // Bottom
            quad(-hx, -hy, hz, -hx, -hy, -hz, hx, -hy, -hz, hx, -hy, hz, 0f, -1f, 0f, uX, uZ)
            // +Z
            quad(-hx, -hy, hz, hx, -hy, hz, hx, hy, hz, -hx, hy, hz, 0f, 0f, 1f, uX, vY)
            // -Z
            quad(hx, -hy, -hz, -hx, -hy, -hz, -hx, hy, -hz, hx, hy, -hz, 0f, 0f, -1f, uX, vY)
            // +X
            quad(hx, -hy, hz, hx, -hy, -hz, hx, hy, -hz, hx, hy, hz, 1f, 0f, 0f, uZ, vY)
            // -X
            quad(-hx, -hy, -hz, -hx, -hy, hz, -hx, hy, hz, -hx, hy, -hz, -1f, 0f, 0f, uZ, vY)
        }

        /**
         * True sculpted classical fluted column shaft (or fallen fluted drum) with real geometric
         * concave flutes, classical entasis taper, and optional jagged diagonal fracture top.
         */
        fun addFlutedShaftWorld(
            mat: MatId, custom: CustomWorldMat,
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            r0: Float, r1: Float,
            fluteCount: Int = 10,
            fluteDepth: Float = 0.085f,
            entasis: Float = 0.045f,
            brokenTop: Boolean = false,
            seed: Int = 0,
            r: Float, g: Float, b: Float
        ) {
            val segs = fluteCount * 2
            val stacks = if (brokenTop) 4 else 3
            val bk = bucket(mat, custom, (segs + 1) * (stacks + 1) + (segs + 2) * 2)
            val dx = x1 - x0; val dy = y1 - y0; val dz = z1 - z0
            val len = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.001f)
            val ax = dx / len; val ay = dy / len; val az = dz / len
            val refX = if (kotlin.math.abs(ay) > 0.9f) 1f else 0f
            val refY = if (kotlin.math.abs(ay) > 0.9f) 0f else 1f
            var ux = -az * refY
            var uy = az * refX
            var uz = ax * refY - ay * refX
            val uL = sqrt(ux * ux + uy * uy + uz * uz).coerceAtLeast(0.001f)
            ux /= uL; uy /= uL; uz /= uL
            val vx = ay * uz - az * uy
            val vy = az * ux - ax * uz
            val vz = ax * uy - ay * ux
            val lr = lin(r); val lg = lin(g); val lb = lin(b)
            val vLen = (len * 0.42f).coerceAtLeast(0.5f)
            val breakPhase = (seed % 17) * 0.37f

            val rings = Array(stacks + 1) { IntArray(segs + 1) }
            for (st in 0..stacks) {
                val t = st.toFloat() / stacks
                // Classical entasis slight mid-shaft convex swell + gentle weathering darkening at base
                val bulge = 1f + entasis * sin(t * PI.toFloat())
                val baseRad = (r0 * (1f - t) + r1 * t) * bulge
                val vertShade = 0.87f + 0.14f * t
                for (s in 0..segs) {
                    val a = (s.toFloat() / segs) * TWO_PI
                    val ca = cos(a); val sa = sin(a)
                    val isGroove = (s and 1) == 1
                    val fluteFactor = if (isGroove) (1f - fluteDepth) else 1.0f
                    val fluteAo = if (isGroove) 0.84f else 1.03f
                    val rad = baseRad * fluteFactor
                    val breakOff = if (brokenTop && st == stacks) {
                        val jag = 0.42f * sin(a + breakPhase) + 0.22f * cos(a * 3f - breakPhase) + 0.12f * sin(a * 5f)
                        jag * r1
                    } else 0f
                    val hDist = len * t + breakOff
                    val nx = ux * ca + vx * sa
                    val ny = uy * ca + vy * sa
                    val nz = uz * ca + vz * sa
                    val shade = vertShade * fluteAo
                    rings[st][s] = bk.pushVert(
                        x0 + ax * hDist + nx * rad,
                        y0 + ay * hDist + ny * rad,
                        z0 + az * hDist + nz * rad,
                        nx, ny, nz,
                        s.toFloat() / segs * 2.5f, t * vLen,
                        lr * shade, lg * shade, lb * shade
                    )
                }
            }
            for (st in 0 until stacks) {
                for (s in 0 until segs) {
                    bk.pushTri(rings[st][s], rings[st][s + 1], rings[st + 1][s + 1])
                    bk.pushTri(rings[st][s], rings[st + 1][s + 1], rings[st + 1][s])
                }
            }
            // Top cap (jagged broken stone face if brokenTop, smooth flat top otherwise)
            val topShade = if (brokenTop) 0.82f else 0.98f
            val cTop = bk.pushVert(x1, y1, z1, ax, ay, az, 0.5f, 0.5f, lr * topShade, lg * topShade, lb * topShade)
            val topRing = IntArray(segs + 1)
            for (s in 0..segs) {
                val a = (s.toFloat() / segs) * TWO_PI
                val ca = cos(a); val sa = sin(a)
                val fluteFactor = if ((s and 1) == 1) (1f - fluteDepth) else 1.0f
                val rad = r1 * fluteFactor
                val breakOff = if (brokenTop) {
                    (0.42f * sin(a + breakPhase) + 0.22f * cos(a * 3f - breakPhase) + 0.12f * sin(a * 5f)) * r1
                } else 0f
                val hDist = len + breakOff
                val nx = ux * ca + vx * sa; val ny = uy * ca + vy * sa; val nz = uz * ca + vz * sa
                topRing[s] = bk.pushVert(
                    x0 + ax * hDist + nx * rad,
                    y0 + ay * hDist + ny * rad,
                    z0 + az * hDist + nz * rad,
                    ax, ay, az, 0.5f + ca * 0.5f, 0.5f + sa * 0.5f,
                    lr * topShade, lg * topShade, lb * topShade
                )
            }
            for (s in 0 until segs) bk.pushTri(cTop, topRing[s], topRing[s + 1])
            // Bottom cap
            val cBot = bk.pushVert(x0, y0, z0, -ax, -ay, -az, 0.5f, 0.5f, lr * 0.82f, lg * 0.82f, lb * 0.82f)
            val botRing = IntArray(segs + 1)
            for (s in 0..segs) {
                val a = (s.toFloat() / segs) * TWO_PI
                val ca = cos(a); val sa = sin(a)
                val fluteFactor = if ((s and 1) == 1) (1f - fluteDepth) else 1.0f
                val rad = r0 * fluteFactor
                val nx = ux * ca + vx * sa; val ny = uy * ca + vy * sa; val nz = uz * ca + vz * sa
                botRing[s] = bk.pushVert(
                    x0 + nx * rad, y0 + ny * rad, z0 + nz * rad,
                    -ax, -ay, -az, 0.5f + ca * 0.5f, 0.5f + sa * 0.5f,
                    lr * 0.82f, lg * 0.82f, lb * 0.82f
                )
            }
            for (s in 0 until segs) bk.pushTri(cBot, botRing[s + 1], botRing[s])
        }

        /**
         * Horizontal torus molding ring (for Attic column bases, brazier rims, amphora necks, sundial rings).
         */
        fun addTorusRingWorld(
            mat: MatId, custom: CustomWorldMat,
            cx: Float, cy: Float, cz: Float,
            majorR: Float, minorR: Float,
            majorSegs: Int = 14, minorSegs: Int = 6,
            r: Float, g: Float, b: Float
        ) {
            val bk = bucket(mat, custom, (majorSegs + 1) * (minorSegs + 1))
            val lr = lin(r); val lg = lin(g); val lb = lin(b)
            val grid = Array(majorSegs + 1) { IntArray(minorSegs + 1) }
            for (i in 0..majorSegs) {
                val u = (i.toFloat() / majorSegs) * TWO_PI
                val cu = cos(u); val su = sin(u)
                for (j in 0..minorSegs) {
                    val v = (j.toFloat() / minorSegs) * TWO_PI
                    val cv = cos(v); val sv = sin(v)
                    val rr = majorR + minorR * cv
                    val px = cx + rr * cu
                    val py = cy + minorR * sv
                    val pz = cz + rr * su
                    val nx = cv * cu; val ny = sv; val nz = cv * su
                    val shade = 0.82f + 0.18f * ((sv + 1f) * 0.5f)
                    grid[i][j] = bk.pushVert(
                        px, py, pz, nx, ny, nz,
                        i.toFloat() / majorSegs * 2f, j.toFloat() / minorSegs,
                        lr * shade, lg * shade, lb * shade
                    )
                }
            }
            for (i in 0 until majorSegs) {
                for (j in 0 until minorSegs) {
                    val a = grid[i][j]; val c0 = grid[i + 1][j]
                    val d = grid[i][j + 1]; val e = grid[i + 1][j + 1]
                    bk.pushTri(a, c0, e)
                    bk.pushTri(a, e, d)
                }
            }
        }

        /**
         * Rough-hewn beveled standing megalith stone with faceted shoulders and weathered strata shading.
         */
        fun addSculptedMegalithWorld(
            mat: MatId, custom: CustomWorldMat,
            cx: Float, baseY: Float, cz: Float,
            halfW: Float, height: Float, halfD: Float,
            yaw: Float, leanZ: Float, seed: Int,
            r: Float, g: Float, b: Float
        ) {
            val stacks = 5
            val segs = 10
            val bk = bucket(mat, custom, (stacks + 1) * (segs + 1) + segs + 2)
            val lr = lin(r); val lg = lin(g); val lb = lin(b)
            val cyaw = cos(yaw); val syaw = sin(yaw)
            val ct = cos(leanZ); val st = sin(leanZ)
            val p1 = (seed % 29) * 0.41f
            val p2 = (seed % 43) * 0.29f
            val rings = Array(stacks + 1) { IntArray(segs + 1) }

            for (stIdx in 0..stacks) {
                val t = stIdx.toFloat() / stacks
                val taper = when {
                    t > 0.85f -> 0.88f - (t - 0.85f) * 1.15f
                    else -> 1.04f - t * 0.16f
                }
                val ao = 0.78f + 0.24f * t + 0.05f * sin(t * 14f + p1)
                for (s in 0..segs) {
                    val a = (s.toFloat() / segs) * TWO_PI
                    val ca = cos(a); val sa = sin(a)
                    // Squircle cross-section (flat megalith slabs with chiseled chamfered corners)
                    val sx = kotlin.math.sign(ca) * kotlin.math.abs(ca).pow(0.55f)
                    val sz = kotlin.math.sign(sa) * kotlin.math.abs(sa).pow(0.55f)
                    val chip = 1f + 0.08f * sin(a * 3f + t * 5f + p1) + 0.05f * cos(a * 5f - t * 7f + p2)
                    val lx0 = sx * halfW * taper * chip
                    val ly0 = t * height
                    val lz0 = sz * halfD * taper * chip
                    val rx = lx0 * ct - ly0 * st
                    val ry = lx0 * st + ly0 * ct
                    val wx = cx + rx * cyaw - lz0 * syaw
                    val wy = baseY + ry
                    val wz = cz + rx * syaw + lz0 * cyaw
                    val rnx = ca * ct
                    val rny = ca * st + 0.12f * t
                    val nx = rnx * cyaw - sa * syaw
                    val nz = rnx * syaw + sa * cyaw
                    val nLen = sqrt(nx * nx + rny * rny + nz * nz).coerceAtLeast(0.001f)
                    rings[stIdx][s] = bk.pushVert(
                        wx, wy, wz,
                        nx / nLen, rny / nLen, nz / nLen,
                        s.toFloat() / segs * 2.2f, t * height * 0.35f,
                        lr * ao, lg * ao, lb * ao
                    )
                }
            }
            for (stIdx in 0 until stacks) {
                for (s in 0 until segs) {
                    bk.pushTri(rings[stIdx][s], rings[stIdx][s + 1], rings[stIdx + 1][s + 1])
                    bk.pushTri(rings[stIdx][s], rings[stIdx + 1][s + 1], rings[stIdx + 1][s])
                }
            }
            // Top weathered cap
            val topLx = -height * st
            val topLy = height * ct
            val cTop = bk.pushVert(cx + topLx * cyaw, baseY + topLy, cz + topLx * syaw, 0f, 1f, 0f, 0.5f, 0.5f, lr * 0.96f, lg * 0.96f, lb * 0.96f)
            for (s in 0 until segs) {
                bk.pushTri(cTop, rings[stacks][s], rings[stacks][s + 1])
            }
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
    // SHARED ORGANIC GROUND DISC / TERRACE BUILDER (TERRAIN-CONFORMING, STREAK-FREE UVs)
    // =========================================================================
    private fun terrainNormalAt(px: Float, pz: Float): FloatArray {
        val eps = 1.6f
        val yL = WorldGeography.renderedTerrainY(px - eps, pz)
        val yR = WorldGeography.renderedTerrainY(px + eps, pz)
        val yD = WorldGeography.renderedTerrainY(px, pz - eps)
        val yU = WorldGeography.renderedTerrainY(px, pz + eps)
        val nx = yL - yR
        val ny = 2f * eps
        val nz = yD - yU
        val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(0.001f)
        return floatArrayOf(nx / len, ny / len, nz / len)
    }

    internal fun addOrganicGroundPad(
        m: ArchMeshBuilder,
        mat: MatId,
        cx: Float, cz: Float,
        rx: Float, rz: Float,
        rot: Float, seed: Int,
        innerR: Float, innerG: Float, innerB: Float,
        outerR: Float, outerG: Float, outerB: Float,
        centerLift: Float,
        rimLift: Float,
        custom: CustomWorldMat = CustomWorldMat.NONE,
        rings: Int = 10,
        segs: Int = 44,
        uvScale: Float = 0.055f,
        edgeSkirtDrop: Float = -0.26f
    ) {
        val cR = cos(rot); val sR = sin(rot)
        fun wx(lx: Float, lz: Float) = cx + lx * cR - lz * sR
        fun wz(lx: Float, lz: Float) = cz + lx * sR + lz * cR

        val bk = m.bucket(mat, custom, 1 + rings * (segs + 1))
        val cy = WorldGeography.renderedTerrainY(cx, cz) + centerLift
        val cn = terrainNormalAt(cx, cz)
        // Local-relative UV (0,0) at center matches ((px - cx) * uvScale, (pz - cz) * uvScale)
        // on all surrounding rings — zero UV discontinuity and zero radial straight-line streaks!
        val cIdx = bk.pushVert(cx, cy, cz, cn[0], cn[1], cn[2], 0f, 0f, lin(innerR), lin(innerG), lin(innerB))
        val ringIdx = Array(rings) { IntArray(segs + 1) }
        for (ri in 0 until rings) {
            val t = (ri + 1).toFloat() / rings
            val lift = when {
                ri == rings - 1 -> edgeSkirtDrop
                ri == rings - 2 -> rimLift * 0.55f + edgeSkirtDrop * 0.45f
                else -> {
                    val u = t / ((rings - 2).toFloat() / rings).coerceAtLeast(0.01f)
                    val s = u * u * (3f - 2f * u)
                    centerLift * (1f - s) + rimLift * s
                }
            }
            val colorBlend = t * t * (3f - 2f * t)
            val baseR = innerR * (1f - colorBlend) + outerR * colorBlend
            val baseG = innerG * (1f - colorBlend) + outerG * colorBlend
            val baseB = innerB * (1f - colorBlend) + outerB * colorBlend
            for (si in 0..segs) {
                val a = (si.toFloat() / segs) * TWO_PI
                val wob = organicWobble(a, seed)
                val lx = cos(a) * rx * wob * t
                val lz = sin(a) * rz * wob * t
                val px = wx(lx, lz); val pz = wz(lx, lz)
                val gy = WorldGeography.renderedTerrainY(px, pz) + lift
                val n = terrainNormalAt(px, pz)
                // Gentle organic mineral/moisture tint variation (breaks up flat uniform discs)
                val dX = px - cx; val dZ = pz - cz
                val mottle = 1f + 0.045f * sin(dX * 0.11f + seed) * cos(dZ * 0.11f - seed * 0.7f)
                val lr = lin((baseR * mottle).coerceIn(0f, 1f))
                val lg = lin((baseG * mottle).coerceIn(0f, 1f))
                val lb = lin((baseB * mottle).coerceIn(0f, 1f))
                ringIdx[ri][si] = bk.pushVert(px, gy, pz, n[0], n[1], n[2], dX * uvScale, dZ * uvScale, lr, lg, lb)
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
        val outerMat: CustomWorldMat,
        val innerMat: CustomWorldMat,
        val bedInnerR: Float, val bedInnerG: Float, val bedInnerB: Float,
        val bedOuterR: Float, val bedOuterG: Float, val bedOuterB: Float,
        val mudInnerR: Float, val mudInnerG: Float, val mudInnerB: Float,
        val mudOuterR: Float, val mudOuterG: Float, val mudOuterB: Float,
        val rockR: Float, val rockG: Float, val rockB: Float,
        val boneR: Float, val boneG: Float, val boneB: Float,
        val ammoniteR: Float, val ammoniteG: Float, val ammoniteB: Float
    )

    private fun fossilPalette(style: WorldGeography.FossilStyle): FossilPalette = when (style) {
        WorldGeography.FossilStyle.DINOSAUR_BADLANDS -> FossilPalette(
            // Sunlit golden-ochre desert sand outer basin + rich damp clay-mud inner dig bed
            outerMat = CustomWorldMat.STABLE_SAND,
            innerMat = CustomWorldMat.PIG_MUD_GROUND,
            bedInnerR = 0.88f, bedInnerG = 0.74f, bedInnerB = 0.50f,
            bedOuterR = 0.78f, bedOuterG = 0.64f, bedOuterB = 0.42f,
            mudInnerR = 0.96f, mudInnerG = 0.84f, mudInnerB = 0.70f,
            mudOuterR = 0.86f, mudOuterG = 0.74f, mudOuterB = 0.60f,
            rockR = 0.76f, rockG = 0.58f, rockB = 0.42f,
            boneR = 0.94f, boneG = 0.90f, boneB = 0.79f,
            ammoniteR = 0.86f, ammoniteG = 0.78f, ammoniteB = 0.62f
        )
        WorldGeography.FossilStyle.LIMESTONE_QUARRY -> FossilPalette(
            // Pale sun-bleached chalky sand outer basin + damp pale-silt mud inner excavation floor
            outerMat = CustomWorldMat.STABLE_SAND,
            innerMat = CustomWorldMat.PIG_MUD_GROUND,
            bedInnerR = 0.90f, bedInnerG = 0.84f, bedInnerB = 0.70f,
            bedOuterR = 0.80f, bedOuterG = 0.74f, bedOuterB = 0.60f,
            mudInnerR = 0.98f, mudInnerG = 0.92f, mudInnerB = 0.80f,
            mudOuterR = 0.88f, mudOuterG = 0.82f, mudOuterB = 0.70f,
            rockR = 0.82f, rockG = 0.79f, rockB = 0.71f,
            boneR = 0.96f, boneG = 0.94f, boneB = 0.87f,
            ammoniteR = 0.80f, ammoniteG = 0.77f, ammoniteB = 0.68f
        )
        WorldGeography.FossilStyle.AMMONITE_SHALE -> FossilPalette(
            // Rich ancient seabed wet mud outer basin + damp silty sand inner fossil bed
            outerMat = CustomWorldMat.PIG_MUD_GROUND,
            innerMat = CustomWorldMat.STABLE_SAND,
            bedInnerR = 0.90f, bedInnerG = 0.84f, bedInnerB = 0.76f,
            bedOuterR = 0.78f, bedOuterG = 0.74f, bedOuterB = 0.68f,
            mudInnerR = 0.74f, mudInnerG = 0.68f, mudInnerB = 0.56f,
            mudOuterR = 0.66f, mudOuterG = 0.61f, mudOuterB = 0.50f,
            rockR = 0.62f, rockG = 0.60f, rockB = 0.56f,
            boneR = 0.92f, boneG = 0.88f, boneB = 0.78f,
            ammoniteR = 0.88f, ammoniteG = 0.79f, ammoniteB = 0.60f
        )
        WorldGeography.FossilStyle.LEVIATHAN_BASIN -> FossilPalette(
            // Warm alluvial delta sand outer basin + damp dark riverbed mud inner bed
            outerMat = CustomWorldMat.STABLE_SAND,
            innerMat = CustomWorldMat.PIG_MUD_GROUND,
            bedInnerR = 0.88f, bedInnerG = 0.78f, bedInnerB = 0.58f,
            bedOuterR = 0.76f, bedOuterG = 0.66f, bedOuterB = 0.48f,
            mudInnerR = 0.94f, mudInnerG = 0.85f, mudInnerB = 0.72f,
            mudOuterR = 0.82f, mudOuterG = 0.74f, mudOuterB = 0.62f,
            rockR = 0.76f, rockG = 0.68f, rockB = 0.54f,
            boneR = 0.95f, boneG = 0.91f, boneB = 0.81f,
            ammoniteR = 0.84f, ammoniteG = 0.76f, ammoniteB = 0.60f
        )
    }

    private fun buildSingleFossilSite(m: ArchMeshBuilder, spec: WorldGeography.FossilSiteSpec) {
        val pal = fossilPalette(spec.style)
        val cR = cos(spec.rot); val sR = sin(spec.rot)
        fun wx(lx: Float, lz: Float) = spec.x + lx * cR - lz * sR
        fun wz(lx: Float, lz: Float) = spec.z + lx * sR + lz * cR

        // 1. Natural Organic Sand & Mud Excavation Basin (high-res terrain-hugging, zero straight lines!)
        addOrganicGroundPad(
            m, MatId.STONE_LIGHT, spec.x, spec.z, spec.rx, spec.rz, spec.rot, spec.seed,
            pal.bedInnerR, pal.bedInnerG, pal.bedInnerB,
            pal.bedOuterR, pal.bedOuterG, pal.bedOuterB,
            centerLift = 0.34f, rimLift = 0.28f,
            custom = pal.outerMat,
            rings = 10, segs = 44, uvScale = 0.055f, edgeSkirtDrop = -0.26f
        )
        // Inner mud / sand sedimentary fossil bed (cleanly raised above outer basin, zero z-fighting)
        addOrganicGroundPad(
            m, MatId.STONE_LIGHT, spec.x, spec.z, spec.rx * 0.62f, spec.rz * 0.58f, spec.rot + 0.14f, spec.seed + 17,
            pal.mudInnerR, pal.mudInnerG, pal.mudInnerB,
            pal.mudOuterR, pal.mudOuterG, pal.mudOuterB,
            centerLift = 0.44f, rimLift = 0.38f,
            custom = pal.innerMat,
            rings = 8, segs = 36, uvScale = 0.065f, edgeSkirtDrop = 0.20f
        )
        // 3 Organic secondary sand/mud sediment drift patches for natural geological transitions
        val driftOffsets = arrayOf(
            floatArrayOf(-spec.rx * 0.40f, spec.rz * 0.22f, spec.rx * 0.22f, spec.rz * 0.18f),
            floatArrayOf(spec.rx * 0.38f, -spec.rz * 0.20f, spec.rx * 0.24f, spec.rz * 0.19f),
            floatArrayOf(spec.rx * 0.14f, spec.rz * 0.38f, spec.rx * 0.20f, spec.rz * 0.16f)
        )
        for ((di, df) in driftOffsets.withIndex()) {
            val dx = wx(df[0], df[1])
            val dz = wz(df[0], df[1])
            val patchMat = if (di % 2 == 0) pal.innerMat else pal.outerMat
            val pr = if (patchMat == pal.innerMat) pal.mudInnerR else pal.bedInnerR
            val pg = if (patchMat == pal.innerMat) pal.mudInnerG else pal.bedInnerG
            val pb = if (patchMat == pal.innerMat) pal.mudInnerB else pal.bedInnerB
            addOrganicGroundPad(
                m, MatId.STONE_LIGHT, dx, dz, df[2], df[3], spec.rot + di * 0.9f, spec.seed + 71 + di * 13,
                pr, pg, pb, pr * 0.92f, pg * 0.92f, pb * 0.92f,
                centerLift = 0.46f, rimLift = 0.40f,
                custom = patchMat,
                rings = 5, segs = 24, uvScale = 0.07f, edgeSkirtDrop = 0.22f
            )
        }

        // 2. Sculpted Natural Boulder Outcrops & Rock Clusters framing the sand/mud basin rim
        val rimClusterCount = if (spec.isAurelia) 20 else 15
        for (i in 0 until rimClusterCount) {
            val ang = (i.toFloat() / rimClusterCount) * TWO_PI + hash01(spec.seed, 10 + i * 5) * 0.22f
            val wob = organicWobble(ang, spec.seed)
            val rF = 0.72f + hash01(spec.seed, 11 + i * 5) * 0.18f
            val px = wx(cos(ang) * spec.rx * wob * rF, sin(ang) * spec.rz * wob * rF)
            val pz = wz(cos(ang) * spec.rx * wob * rF, sin(ang) * spec.rz * wob * rF)
            val gy = WorldGeography.renderedTerrainY(px, pz) + 0.24f
            val brx = 2.6f + hash01(spec.seed, 12 + i * 5) * 2.4f
            val bry = 1.45f + hash01(spec.seed, 13 + i * 5) * 1.75f
            val brz = 2.0f + hash01(spec.seed, 14 + i * 5) * 1.9f
            val yaw = hash01(spec.seed, 15 + i * 5) * TWO_PI
            val tint = 0.84f + hash01(spec.seed, 16 + i * 5) * 0.26f
            // Hero sculpted perimeter boulder embedded naturally into the sand/mud rim
            m.addSculptedBoulderWorld(
                px, gy + bry * 0.34f, pz,
                brx, bry, brz, yaw, spec.seed + 300 + i * 17,
                pal.rockR * tint, pal.rockG * tint, pal.rockB * tint,
                rings = 5, segs = 10
            )
            m.addShadowQuad(px, gy + 0.08f, pz, brx * 1.18f, brz * 1.18f)

            // Companion leaning boulder nestled beside the hero rock
            val sideAng = yaw + 1.35f + hash01(spec.seed, 17 + i * 5) * 0.9f
            val dist2 = (brx + brz) * 0.44f
            val sx = px + cos(sideAng) * dist2
            val sz = pz + sin(sideAng) * dist2
            val sgy = WorldGeography.renderedTerrainY(sx, sz) + 0.24f
            val srx = brx * (0.48f + hash01(spec.seed, 18 + i * 5) * 0.22f)
            val sry = bry * (0.46f + hash01(spec.seed, 19 + i * 5) * 0.24f)
            val srz = brz * (0.48f + hash01(spec.seed, 20 + i * 5) * 0.22f)
            val tint2 = 0.78f + hash01(spec.seed, 21 + i * 5) * 0.24f
            m.addSculptedBoulderWorld(
                sx, sgy + sry * 0.30f, sz,
                srx, sry, srz, yaw + 1.1f, spec.seed + 600 + i * 19,
                pal.rockR * tint2, pal.rockG * tint2, pal.rockB * tint2,
                rings = 4, segs = 8
            )

            // Half-buried accent cobble stone resting at the base
            val cAng = sideAng + 2.15f
            val cx2 = px + cos(cAng) * (brx * 0.75f + 0.8f)
            val cz2 = pz + sin(cAng) * (brz * 0.75f + 0.8f)
            val cgy = WorldGeography.renderedTerrainY(cx2, cz2) + 0.24f
            val cr = 0.75f + hash01(spec.seed, 22 + i * 5) * 0.75f
            m.addSculptedBoulderWorld(
                cx2, cgy + cr * 0.24f, cz2,
                cr * 1.18f, cr * 0.62f, cr * 0.95f, cAng, spec.seed + 900 + i * 23,
                pal.rockR * 0.92f, pal.rockG * 0.90f, pal.rockB * 0.88f,
                rings = 4, segs = 8
            )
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

        // 5. Mid-Basin Scattered Natural Boulders, Cobble Piles & Fossil-Framing Accent Stones
        val scatterCount = if (spec.isAurelia) 22 else 16
        val spineHalfLen = min(spec.rx * 1.02f, 42f) * 0.56f
        for (i in 0 until scatterCount) {
            val ang = hash01(spec.seed, 140 + i * 7) * TWO_PI
            val rF = 0.26f + hash01(spec.seed, 141 + i * 7) * 0.44f
            val lx = cos(ang) * spec.rx * rF
            val lz = sin(ang) * spec.rz * rF
            // Keep center dinosaur skeleton ribcage & expedition tent completely unobstructed
            if (kotlin.math.abs(lx) < spineHalfLen && kotlin.math.abs(lz) < 10.5f) continue
            if (spec.hasDigCamp && hypot(lx + spec.rx * 0.48f, lz + spec.rz * 0.16f) < 8.5f) continue
            val bx = wx(lx, lz); val bz = wz(lx, lz)
            val gy = WorldGeography.renderedTerrainY(bx, bz) + 0.38f
            val brx = 1.05f + hash01(spec.seed, 142 + i * 7) * 1.85f
            val bry = 0.65f + hash01(spec.seed, 143 + i * 7) * 1.15f
            val brz = 0.90f + hash01(spec.seed, 144 + i * 7) * 1.55f
            val yaw = hash01(spec.seed, 145 + i * 7) * TWO_PI
            val tint = 0.80f + hash01(spec.seed, 146 + i * 7) * 0.28f
            m.addSculptedBoulderWorld(
                bx, gy + bry * 0.28f, bz,
                brx, bry, brz, yaw, spec.seed + 1200 + i * 29,
                pal.rockR * tint, pal.rockG * tint, pal.rockB * tint,
                rings = 4, segs = 9
            )
            m.addShadowQuad(bx, gy + 0.06f, bz, brx * 1.15f, brz * 1.15f)
            // Half the scatter sites include a smaller nested companion cobble
            if (i % 2 == 0) {
                val nx = bx + cos(yaw) * (brx + 0.65f)
                val nz = bz + sin(yaw) * (brz + 0.65f)
                val ngy = WorldGeography.renderedTerrainY(nx, nz) + 0.38f
                val nr = 0.55f + hash01(spec.seed, 147 + i * 7) * 0.55f
                m.addSculptedBoulderWorld(
                    nx, ngy + nr * 0.25f, nz,
                    nr * 1.2f, nr * 0.62f, nr * 0.95f, yaw + 1.4f, spec.seed + 1500 + i * 31,
                    pal.rockR * (tint * 0.92f), pal.rockG * (tint * 0.92f), pal.rockB * (tint * 0.92f),
                    rings = 3, segs = 7
                )
            }
        }

        // 6. Victorian Paleontology Excavation Camp (Tent, A-Frame Hoist, Crates & Natural Cairn Rocks)
        if (spec.hasDigCamp) {
            buildExcavationCamp(m, spec, pal, cR, sR)
        }

        // 7. Sparse Dryland Scrub Bushes tucked beside perimeter boulders
        val bushCount = if (spec.isAurelia) 12 else 9
        for (i in 0 until bushCount) {
            val ang = (i.toFloat() / bushCount) * TWO_PI + hash01(spec.seed, 220 + i) * 0.36f
            val wob = organicWobble(ang, spec.seed)
            val rF = 0.85f + hash01(spec.seed, 221 + i) * 0.13f
            val bx = wx(cos(ang) * spec.rx * wob * rF, sin(ang) * spec.rz * wob * rF)
            val bz = wz(cos(ang) * spec.rx * wob * rF, sin(ang) * spec.rz * wob * rF)
            val gy = WorldGeography.renderedTerrainY(bx, bz) + 0.12f
            val br = 1.05f + hash01(spec.seed, 222 + i) * 0.80f
            m.addEllipsoidWorld(
                MatId.TREE_LEAVES, CustomWorldMat.NONE,
                bx, gy + br * 0.52f, bz,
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
            val gy = WorldGeography.renderedTerrainY(px, pz) + 0.46f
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
                m.addShadowQuad(spineX[i], WorldGeography.renderedTerrainY(spineX[i], spineZ[i]) + 0.50f, spineZ[i], 2.2f, 2.2f)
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
                val p3y = WorldGeography.renderedTerrainY(p3x, p3z) + 0.46f + ribArchH * 0.35f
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
        m.addShadowQuad(skullBaseX + cH * 1.4f, skullGy + 0.04f, skullBaseZ + sH * 1.4f, 4.2f, 3.6f)

        // Pelvis & Heavy Fossilized Femur Bones resting beside the hip & shoulder
        val hipX = spineX[6]; val hipZ = spineZ[6]; val hipY = spineY[6]
        m.addEllipsoidWorld(MatId.STONE_LIGHT, CustomWorldMat.NONE, hipX, hipY + 0.35f, hipZ, 2.2f, 1.4f, 2.6f, 4, 7, pal.boneR * 0.94f, pal.boneG * 0.92f, pal.boneB * 0.86f)
        val femEndX = hipX - sH * 6.2f + cH * 1.4f
        val femEndZ = hipZ + cH * 6.2f + sH * 1.4f
        val femEndY = WorldGeography.renderedTerrainY(femEndX, femEndZ) + 0.72f
        m.addCylinderWorld(MatId.STONE_LIGHT, CustomWorldMat.NONE, hipX, hipY + 0.25f, hipZ, femEndX, femEndY, femEndZ, 0.66f, 0.52f, 7, pal.boneR, pal.boneG, pal.boneB)
        m.addEllipsoidWorld(MatId.STONE_LIGHT, CustomWorldMat.NONE, femEndX, femEndY, femEndZ, 0.95f, 0.72f, 0.95f, 4, 6, pal.boneR, pal.boneG, pal.boneB)

        // Low weathered accent boulders partially emerging from sand/mud around the skeleton flanks
        val flankRocks = arrayOf(
            floatArrayOf(spineX[2] - sH * 3.8f, spineZ[2] + cH * 3.8f, 1.35f, 0.75f, 1.10f),
            floatArrayOf(spineX[4] + sH * 4.4f, spineZ[4] - cH * 4.4f, 1.15f, 0.65f, 0.95f),
            floatArrayOf(skullBaseX + cH * 4.6f + sH * 3.2f, skullBaseZ + sH * 4.6f - cH * 3.2f, 1.45f, 0.85f, 1.25f),
            floatArrayOf(skullBaseX + cH * 2.4f - sH * 4.2f, skullBaseZ + sH * 2.4f + cH * 4.2f, 1.10f, 0.62f, 0.98f)
        )
        for ((ri, fr) in flankRocks.withIndex()) {
            val rgy = WorldGeography.renderedTerrainY(fr[0], fr[1]) + 0.42f
            m.addSculptedBoulderWorld(
                fr[0], rgy + fr[3] * 0.28f, fr[1],
                fr[2], fr[3], fr[4], headYaw + ri * 1.3f, spec.seed + 2100 + ri * 17,
                pal.rockR * 0.90f, pal.rockG * 0.88f, pal.rockB * 0.84f,
                rings = 4, segs = 8
            )
        }
    }

    private fun buildSpiralAmmoniteSlab(
        m: ArchMeshBuilder,
        cx: Float, cz: Float,
        scale: Float, yaw: Float,
        pal: FossilPalette, seed: Int
    ) {
        val gy = WorldGeography.renderedTerrainY(cx, cz) + 0.34f
        // Sculpted natural sedimentary rock matrix boulder holding the fossil
        m.addSculptedBoulderWorld(
            cx, gy + 0.24f * scale, cz,
            scale * 1.92f, 0.56f * scale, scale * 1.62f, yaw, seed + 19,
            pal.rockR * 0.86f, pal.rockG * 0.84f, pal.rockB * 0.80f,
            rings = 4, segs = 10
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
        // Small trilobite / shell relief nodule + framing accent pebbles next to the ammonite
        val off = scale * 1.48f
        val tx = cx + cos(yaw + 1.2f) * off
        val tz = cz + sin(yaw + 1.2f) * off
        val tgy = WorldGeography.renderedTerrainY(tx, tz) + 0.42f
        m.addEllipsoidWorld(MatId.STONE_LIGHT, CustomWorldMat.NONE, tx, tgy, tz, 0.72f * scale, 0.26f * scale, 0.44f * scale, 3, 6, pal.boneR * 0.88f, pal.boneG * 0.84f, pal.boneB * 0.75f)
        for (pi in 0 until 2) {
            val pAng = yaw + 2.6f + pi * 2.2f
            val rx = cx + cos(pAng) * (scale * 2.1f)
            val rz = cz + sin(pAng) * (scale * 1.85f)
            val rgy = WorldGeography.renderedTerrainY(rx, rz) + 0.38f
            val pr = (0.45f + pi * 0.22f) * scale
            m.addSculptedBoulderWorld(rx, rgy + pr * 0.24f, rz, pr * 1.15f, pr * 0.58f, pr * 0.92f, pAng, seed + 83 + pi * 11, pal.rockR * 0.90f, pal.rockG * 0.88f, pal.rockB * 0.85f, rings = 3, segs = 7)
        }
        m.addShadowQuad(cx, gy + 0.08f, cz, scale * 2.15f, scale * 1.85f)
    }

    private fun buildExcavationCamp(
        m: ArchMeshBuilder,
        spec: WorldGeography.FossilSiteSpec,
        pal: FossilPalette,
        cR: Float, sR: Float
    ) {
        fun wx(lx: Float, lz: Float) = spec.x + lx * cR - lz * sR
        fun wz(lx: Float, lz: Float) = spec.z + lx * sR + lz * cR

        // 1. Canvas Paleontology Expedition Tent (off to one side of the excavation pit)
        val tentX = wx(-spec.rx * 0.48f, -spec.rz * 0.16f)
        val tentZ = wz(-spec.rx * 0.48f, -spec.rz * 0.16f)
        val tgy = WorldGeography.renderedTerrainY(tentX, tentZ) + 0.36f
        val tentYaw = spec.rot + 0.35f
        // Tent walls & pitched cream-canvas roof
        m.addBoxWorld(MatId.CANVAS_COLOR, CustomWorldMat.NONE, tentX, tgy + 1.35f, tentZ, 3.2f, 1.35f, 2.4f, tentYaw, 0.90f, 0.86f, 0.75f)
        m.addWedgePedimentWorld(MatId.CANVAS_COLOR, CustomWorldMat.NONE, tentX, tgy + 2.68f, tentZ, 3.55f, 1.75f, 2.65f, tentYaw + PI.toFloat() * 0.5f, 0.94f, 0.90f, 0.80f)
        m.addShadowQuad(tentX, tgy + 0.04f, tentZ, 4.4f, 3.6f)

        // 2. Timber A-Frame Excavation Hoist / Pulley Rig near the ribcage
        val hoistX = wx(spec.rx * 0.12f, -spec.rz * 0.30f)
        val hoistZ = wz(spec.rx * 0.12f, -spec.rz * 0.30f)
        val hgy = WorldGeography.renderedTerrainY(hoistX, hoistZ) + 0.38f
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

        // 3. Natural Rock Cairns & Excavation Boulders anchoring the camp perimeter (replaces harsh straight grid lines!)
        val cairnSpots = arrayOf(
            floatArrayOf(-spec.rx * 0.46f, -spec.rz * 0.28f),
            floatArrayOf(spec.rx * 0.44f, -spec.rz * 0.26f),
            floatArrayOf(spec.rx * 0.44f, spec.rz * 0.26f),
            floatArrayOf(-spec.rx * 0.44f, spec.rz * 0.26f)
        )
        for ((ci, cs) in cairnSpots.withIndex()) {
            val rx = wx(cs[0], cs[1]); val rz = wz(cs[0], cs[1])
            val rgy = WorldGeography.renderedTerrainY(rx, rz) + 0.36f
            m.addSculptedBoulderWorld(rx, rgy + 0.42f, rz, 1.35f, 0.82f, 1.15f, spec.rot + ci * 1.1f, spec.seed + 1800 + ci * 17, pal.rockR * 0.92f, pal.rockG * 0.90f, pal.rockB * 0.86f, rings = 4, segs = 8)
            m.addSculptedBoulderWorld(rx + 0.65f, rgy + 0.24f, rz + 0.45f, 0.75f, 0.48f, 0.68f, spec.rot + ci * 1.7f, spec.seed + 1850 + ci * 19, pal.rockR * 0.84f, pal.rockG * 0.82f, pal.rockB * 0.78f, rings = 3, segs = 7)
        }

        // 4. Specimen crates near expedition tent
        for (ci in 0 until 3) {
            val cx = wx(-spec.rx * 0.38f + ci * 2.1f, -spec.rz * 0.24f + (ci % 2) * 1.4f)
            val cz = wz(-spec.rx * 0.38f + ci * 2.1f, -spec.rz * 0.24f + (ci % 2) * 1.4f)
            val cgy = WorldGeography.renderedTerrainY(cx, cz) + 0.38f
            m.addBoxWorld(MatId.TIMBER_BARN, CustomWorldMat.NONE, cx, cgy + 0.58f, cz, 0.85f, 0.58f, 0.72f, spec.rot + ci * 0.35f, 0.68f, 0.50f, 0.32f)
        }
    }

    // =========================================================================
    // PART 2: ANCIENT RUINS TERRAIN ("유적 지형") — Delegated to WorldRuinsDetailBuilder
    // =========================================================================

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
            WorldRuinsDetailBuilder.buildSingleRuinsSite(m, spec)
        }
        return m.build()
    }
}
