package com.example.anno3d

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class WorldRallyPointData(
    val matChunks: List<WorldMatChunk>,
    val shadowVerts: FloatArray,
    val waterVerts: FloatArray
)

/**
 * Ultra-Precision Anno 1800 / Renaissance Grand Troop Rally Point ("아노 병력 집결지")
 * Sited in the SW Military Staging Meadow at (RALLY_POINT_X = -98, RALLY_POINT_Z = +94),
 * strictly outside the locked ±72 x ±62 village, linked to the Western Military Boulevard.
 *
 * Pure architectural & military staging environment (no animated troops inside):
 * - Expansive 48m x 38m compacted gravel & dressed limestone parade assembly ground
 * - Grand Central 8-Point Stone Compass Rose & Royal Assembly Medallion
 * - 4 Color-Coded Division Assembly Sector Pads (Infantry Crimson, Spearman Cobalt, Archer Emerald, Cavalry/Siege Gold)
 * - Monumental North Triumphal Rally Gate with blazing iron signal braziers & gilded crossed-swords crest
 * - South Elevated 3-Step Marshal's Command Dais with striped crimson-and-ivory Imperial Command Pavilion,
 *   Tactical War-Map Table with miniature unit blocks, Signal War-Drum stand, and 11.8m Royal Standard Mast
 *   flanked by 4 Branch Guidon Flagpoles
 * - West Quartermaster Officer Tent Row with weapon/shield inspection racks & stacked supply crates
 * - East Field Logistics Camp with 4-wheeled Covered Military Supply Wagon, supply barrels, hay bales,
 *   and an animated shimmering Stone Cavalry & Troop Watering Trough
 */
object WorldRallyPointBuilder {

    private const val VERTEX_FLOATS = 11
    private const val TWO_PI = (PI * 2.0).toFloat()
    private const val MAX_VERTS_PER_CHUNK = 24000

    private fun lin(c: Float): Float = c.coerceIn(0f, 1f).pow(2.2f)

    internal fun renderedTerrainY(px: Float, pz: Float): Float =
        WorldMilitaryBarracksBuilder.renderedTerrainY(px, pz)

    private class RallyMeshBuilder(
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

            fun pushTri(a: Int, b: Int, c: Int) {
                ensure(0, 3)
                indices[idxCount++] = a.toShort()
                indices[idxCount++] = b.toShort()
                indices[idxCount++] = c.toShort()
            }
        }

        private val buckets = ArrayList<Bucket>(20)
        private val finishedChunks = ArrayList<WorldMatChunk>(24)
        private var shadowArr = FloatArray(1024 * 3)
        private var shadowSize = 0
        private var waterArr = FloatArray(128 * 5)
        private var waterSize = 0

        fun gy(lx: Float, lz: Float): Float = renderedTerrainY(ox + lx, oz + lz)

        private fun bucket(mat: MatId, custom: CustomWorldMat = CustomWorldMat.NONE, addV: Int = 64): Bucket {
            var b = buckets.firstOrNull { it.mat == mat && it.custom == custom }
            if (b == null) {
                b = Bucket(mat, custom)
                buckets.add(b)
            }
            if (b.vertCount + addV >= MAX_VERTS_PER_CHUNK && b.idxCount > 0) {
                finishedChunks.add(toChunk(b))
                b.vertCount = 0; b.idxCount = 0
                b.minX = Float.POSITIVE_INFINITY; b.maxX = Float.NEGATIVE_INFINITY
                b.minY = Float.POSITIVE_INFINITY; b.maxY = Float.NEGATIVE_INFINITY
                b.minZ = Float.POSITIVE_INFINITY; b.maxZ = Float.NEGATIVE_INFINITY
            }
            return b
        }

        private fun toChunk(b: Bucket): WorldMatChunk {
            val cx = (b.minX + b.maxX) * 0.5f
            val cy = (b.minY + b.maxY) * 0.5f
            val cz = (b.minZ + b.maxZ) * 0.5f
            val dx = (b.maxX - b.minX) * 0.5f
            val dy = (b.maxY - b.minY) * 0.5f
            val dz = (b.maxZ - b.minZ) * 0.5f
            return WorldMatChunk(
                mat = b.mat,
                verts = b.verts.copyOf(b.vertCount * VERTEX_FLOATS),
                indices = b.indices.copyOf(b.idxCount),
                cx = cx, cy = cy, cz = cz,
                radius = sqrt(dx * dx + dy * dy + dz * dz) + 2f,
                customMat = b.custom
            )
        }

        fun build(): WorldRallyPointData {
            for (b in buckets) {
                if (b.idxCount > 0) finishedChunks.add(toChunk(b))
            }
            return WorldRallyPointData(
                matChunks = finishedChunks,
                shadowVerts = shadowArr.copyOf(shadowSize),
                waterVerts = waterArr.copyOf(waterSize)
            )
        }

        fun addTri(
            mat: MatId,
            ax: Float, ay: Float, az: Float,
            bx: Float, by: Float, bz: Float,
            cx: Float, cy: Float, cz: Float,
            ua: Float, va: Float, ub: Float, vb: Float, uc: Float, vc: Float,
            r: Float = 1f, g: Float = 1f, b: Float = 1f,
            custom: CustomWorldMat = CustomWorldMat.NONE
        ) {
            val bk = bucket(mat, custom, 3)
            val ux = bx - ax; val uy = by - ay; val uz = bz - az
            val vx = cx - ax; val vy = cy - ay; val vz = cz - az
            var nx = uy * vz - uz * vy
            var ny = uz * vx - ux * vz
            var nz = ux * vy - uy * vx
            val len = sqrt(nx * nx + ny * ny + nz * nz)
            if (len > 1e-6f) { nx /= len; ny /= len; nz /= len } else { nx = 0f; ny = 1f; nz = 0f }
            val cr = lin(r); val cg = lin(g); val cb = lin(b)
            val ia = bk.pushVert(ox + ax, ay, oz + az, nx, ny, nz, ua, va, cr, cg, cb)
            val ib = bk.pushVert(ox + bx, by, oz + bz, nx, ny, nz, ub, vb, cr, cg, cb)
            val ic = bk.pushVert(ox + cx, cy, oz + cz, nx, ny, nz, uc, vc, cr, cg, cb)
            bk.pushTri(ia, ib, ic)
        }

        fun addQuad(
            mat: MatId,
            ax: Float, ay: Float, az: Float,
            bx: Float, by: Float, bz: Float,
            cx: Float, cy: Float, cz: Float,
            dx: Float, dy: Float, dz: Float,
            u0: Float, v0: Float, u1: Float, v1: Float,
            r: Float = 1f, g: Float = 1f, b: Float = 1f,
            custom: CustomWorldMat = CustomWorldMat.NONE
        ) {
            val bk = bucket(mat, custom, 4)
            val ux = bx - ax; val uy = by - ay; val uz = bz - az
            val vx = dx - ax; val vy = dy - ay; val vz = dz - az
            var nx = uy * vz - uz * vy
            var ny = uz * vx - ux * vz
            var nz = ux * vy - uy * vx
            val len = sqrt(nx * nx + ny * ny + nz * nz)
            if (len > 1e-6f) { nx /= len; ny /= len; nz /= len } else { nx = 0f; ny = 1f; nz = 0f }
            val cr = lin(r); val cg = lin(g); val cb = lin(b)
            val ia = bk.pushVert(ox + ax, ay, oz + az, nx, ny, nz, u0, v0, cr, cg, cb)
            val ib = bk.pushVert(ox + bx, by, oz + bz, nx, ny, nz, u1, v0, cr, cg, cb)
            val ic = bk.pushVert(ox + cx, cy, oz + cz, nx, ny, nz, u1, v1, cr, cg, cb)
            val id = bk.pushVert(ox + dx, dy, oz + dz, nx, ny, nz, u0, v1, cr, cg, cb)
            bk.pushTri(ia, ib, ic)
            bk.pushTri(ia, ic, id)
        }

        fun addDoubleSidedQuad(
            mat: MatId,
            ax: Float, ay: Float, az: Float,
            bx: Float, by: Float, bz: Float,
            cx: Float, cy: Float, cz: Float,
            dx: Float, dy: Float, dz: Float,
            r: Float, g: Float, b: Float,
            custom: CustomWorldMat = CustomWorldMat.NONE
        ) {
            addQuad(mat, ax, ay, az, bx, by, bz, cx, cy, cz, dx, dy, dz, 0f, 0f, 1f, 1f, r, g, b, custom)
            addQuad(mat, bx, by, bz, ax, ay, az, dx, dy, dz, cx, cy, cz, 0f, 0f, 1f, 1f, r * 0.90f, g * 0.90f, b * 0.90f, custom)
        }

        fun addBox(
            mat: MatId,
            cx: Float, y0: Float, cz: Float,
            w: Float, h: Float, d: Float,
            r: Float = 1f, g: Float = 1f, b: Float = 1f,
            uvScale: Float = 0.45f,
            custom: CustomWorldMat = CustomWorldMat.NONE,
            rotY: Float = 0f
        ) {
            val hw = w * 0.5f; val hd = d * 0.5f; val y1 = y0 + h
            val cs = cos(rotY); val sn = sin(rotY)
            fun tx(lx: Float, ly: Float, lz: Float) = floatArrayOf(cx + lx * cs - lz * sn, ly, cz + lx * sn + lz * cs)
            fun face(p0: FloatArray, p1: FloatArray, p2: FloatArray, p3: FloatArray, uSpan: Float, vSpan: Float, sh: Float) {
                addQuad(mat, p0[0], p0[1], p0[2], p1[0], p1[1], p1[2], p2[0], p2[1], p2[2], p3[0], p3[1], p3[2], 0f, 0f, uSpan, vSpan, r * sh, g * sh, b * sh, custom)
            }
            val a = tx(-hw, y0, hd); val bP = tx(hw, y0, hd); val c = tx(hw, y1, hd); val dP = tx(-hw, y1, hd)
            val e = tx(hw, y0, -hd); val f = tx(-hw, y0, -hd); val gP = tx(-hw, y1, -hd); val hP = tx(hw, y1, -hd)
            face(a, bP, c, dP, w * uvScale, h * uvScale, 1.00f)
            face(e, f, gP, hP, w * uvScale, h * uvScale, 0.90f)
            face(bP, e, hP, c, d * uvScale, h * uvScale, 0.96f)
            face(f, a, dP, gP, d * uvScale, h * uvScale, 0.92f)
            face(dP, c, hP, gP, w * uvScale, d * uvScale, 1.03f)
            face(f, e, bP, a, w * uvScale, d * uvScale, 0.72f)
        }

        fun addCylinder(
            mat: MatId,
            cx: Float, y0: Float, cz: Float,
            rBot: Float, rTop: Float, h: Float,
            segs: Int = 10,
            r: Float = 1f, g: Float = 1f, b: Float = 1f,
            custom: CustomWorldMat = CustomWorldMat.NONE,
            capTop: Boolean = true
        ) {
            val y1 = y0 + h
            for (i in 0 until segs) {
                val a0 = i.toFloat() / segs * TWO_PI
                val a1 = (i + 1).toFloat() / segs * TWO_PI
                val c0 = cos(a0); val s0 = sin(a0)
                val c1 = cos(a1); val s1 = sin(a1)
                addQuad(
                    mat,
                    cx + c0 * rBot, y0, cz + s0 * rBot,
                    cx + c1 * rBot, y0, cz + s1 * rBot,
                    cx + c1 * rTop, y1, cz + s1 * rTop,
                    cx + c0 * rTop, y1, cz + s0 * rTop,
                    i.toFloat() / segs * 2f, 0f, (i + 1).toFloat() / segs * 2f, h * 0.5f,
                    r, g, b, custom
                )
                if (capTop && rTop > 0.005f) {
                    addTri(
                        mat,
                        cx, y1, cz,
                        cx + c1 * rTop, y1, cz + s1 * rTop,
                        cx + c0 * rTop, y1, cz + s0 * rTop,
                        0.5f, 0.5f, 0.5f + c1 * 0.5f, 0.5f + s1 * 0.5f, 0.5f + c0 * 0.5f, 0.5f + s0 * 0.5f,
                        r * 1.03f, g * 1.03f, b * 1.03f, custom
                    )
                }
            }
        }

        fun addBeam(
            mat: MatId,
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            rad0: Float, rad1: Float = rad0,
            segs: Int = 6,
            r: Float = 1f, g: Float = 1f, b: Float = 1f,
            custom: CustomWorldMat = CustomWorldMat.NONE,
            capEnds: Boolean = false
        ) {
            val dx = x1 - x0; val dy = y1 - y0; val dz = z1 - z0
            val len = sqrt(dx * dx + dy * dy + dz * dz)
            if (len < 1e-4f) return
            val fx = dx / len; val fy = dy / len; val fz = dz / len
            var ux = 0f; var uy = 1f; var uz = 0f
            if (abs(fy) > 0.92f) { ux = 1f; uy = 0f; uz = 0f }
            var rx = fy * uz - fz * uy; var ry = fz * ux - fx * uz; var rz = fx * uy - fy * ux
            val rl = sqrt(rx * rx + ry * ry + rz * rz)
            if (rl < 1e-5f) return
            rx /= rl; ry /= rl; rz /= rl
            val bx = ry * fz - rz * fy; val by = rz * fx - rx * fz; val bz = rx * fy - ry * fx

            for (i in 0 until segs) {
                val a0 = i.toFloat() / segs * TWO_PI
                val a1 = (i + 1).toFloat() / segs * TWO_PI
                val c0 = cos(a0); val s0 = sin(a0)
                val c1 = cos(a1); val s1 = sin(a1)
                val nx0 = rx * c0 + bx * s0; val ny0 = ry * c0 + by * s0; val nz0 = rz * c0 + bz * s0
                val nx1 = rx * c1 + bx * s1; val ny1 = ry * c1 + by * s1; val nz1 = rz * c1 + bz * s1
                addQuad(
                    mat,
                    x0 + nx0 * rad0, y0 + ny0 * rad0, z0 + nz0 * rad0,
                    x0 + nx1 * rad0, y0 + ny1 * rad0, z0 + nz1 * rad0,
                    x1 + nx1 * rad1, y1 + ny1 * rad1, z1 + nz1 * rad1,
                    x1 + nx0 * rad1, y1 + ny0 * rad1, z1 + nz0 * rad1,
                    0f, 0f, 1f, len * 0.5f,
                    r, g, b, custom
                )
                if (capEnds) {
                    addTri(mat, x1, y1, z1, x1 + nx0 * rad1, y1 + ny0 * rad1, z1 + nz0 * rad1, x1 + nx1 * rad1, y1 + ny1 * rad1, z1 + nz1 * rad1, 0.5f, 0.5f, 1f, 0.5f, 0.5f, 1f, r * 1.04f, g * 1.04f, b * 1.04f, custom)
                    addTri(mat, x0, y0, z0, x0 + nx1 * rad0, y0 + ny1 * rad0, z0 + nz1 * rad0, x0 + nx0 * rad0, y0 + ny0 * rad0, z0 + nz0 * rad0, 0.5f, 0.5f, 1f, 0.5f, 0.5f, 1f, r * 0.85f, g * 0.85f, b * 0.85f, custom)
                }
            }
        }

        fun addSphere(
            mat: MatId,
            cx: Float, cy: Float, cz: Float,
            rx: Float, ry: Float, rz: Float,
            stacks: Int = 5, slices: Int = 8,
            r: Float = 1f, g: Float = 1f, b: Float = 1f,
            custom: CustomWorldMat = CustomWorldMat.NONE
        ) {
            for (st in 0 until stacks) {
                val p0 = -PI.toFloat() * 0.5f + PI.toFloat() * st / stacks
                val p1 = -PI.toFloat() * 0.5f + PI.toFloat() * (st + 1) / stacks
                val cp0 = cos(p0); val sp0 = sin(p0)
                val cp1 = cos(p1); val sp1 = sin(p1)
                for (sl in 0 until slices) {
                    val t0 = TWO_PI * sl / slices
                    val t1 = TWO_PI * (sl + 1) / slices
                    val ct0 = cos(t0); val st0 = sin(t0)
                    val ct1 = cos(t1); val st1 = sin(t1)
                    val sh = 0.84f + 0.16f * (sp0 * 0.5f + 0.5f)
                    addQuad(
                        mat,
                        cx + rx * cp0 * ct0, cy + ry * sp0, cz + rz * cp0 * st0,
                        cx + rx * cp0 * ct1, cy + ry * sp0, cz + rz * cp0 * st1,
                        cx + rx * cp1 * ct1, cy + ry * sp1, cz + rz * cp1 * st1,
                        cx + rx * cp1 * ct0, cy + ry * sp1, cz + rz * cp1 * st0,
                        sl.toFloat() / slices, st.toFloat() / stacks,
                        (sl + 1).toFloat() / slices, (st + 1).toFloat() / stacks,
                        r * sh, g * sh, b * sh, custom
                    )
                }
            }
        }

        fun addTerrainPatch(
            mat: MatId, custom: CustomWorldMat,
            x0: Float, z0: Float, x1: Float, z1: Float,
            nx: Int, nz: Int, yLift: Float,
            uvScale: Float = 0.22f,
            r: Float = 1f, g: Float = 1f, b: Float = 1f
        ) {
            val dx = (x1 - x0) / nx
            val dz = (z1 - z0) / nz
            for (iz in 0 until nz) {
                val za = z0 + iz * dz; val zb = za + dz
                for (ix in 0 until nx) {
                    val xa = x0 + ix * dx; val xb = xa + dx
                    val y00 = gy(xa, za) + yLift
                    val y10 = gy(xb, za) + yLift
                    val y11 = gy(xb, zb) + yLift
                    val y01 = gy(xa, zb) + yLift
                    addQuad(
                        mat,
                        xa, y01, zb,
                        xb, y11, zb,
                        xb, y10, za,
                        xa, y00, za,
                        xa * uvScale, zb * uvScale, xb * uvScale, za * uvScale,
                        r, g, b, custom
                    )
                }
            }
        }

        fun addSpokedWheel(cx: Float, cy: Float, cz: Float, radius: Float, thickness: Float, spokes: Int = 8) {
            val innerR = radius * 0.84f
            val halfT = thickness * 0.5f
            addBeam(MatId.TIMBER_DARK, cx - halfT * 1.45f, cy, cz, cx + halfT * 1.45f, cy, cz, radius * 0.22f, radius * 0.22f, 8, 0.85f, 0.80f, 0.72f, capEnds = true)
            addBeam(MatId.CANVAS_COLOR, cx - halfT * 1.65f, cy, cz, cx + halfT * 1.65f, cy, cz, radius * 0.11f, radius * 0.11f, 6, 0.28f, 0.30f, 0.34f, capEnds = true)
            val rimSegs = 12
            for (i in 0 until rimSegs) {
                val a0 = i.toFloat() / rimSegs * TWO_PI
                val a1 = (i + 1).toFloat() / rimSegs * TWO_PI
                val y0 = cy + sin(a0) * radius; val z0 = cz + cos(a0) * radius
                val y1 = cy + sin(a1) * radius; val z1 = cz + cos(a1) * radius
                val iy0 = cy + sin(a0) * innerR; val iz0 = cz + cos(a0) * innerR
                val iy1 = cy + sin(a1) * innerR; val iz1 = cz + cos(a1) * innerR
                addQuad(MatId.CANVAS_COLOR, cx - halfT, y0, z0, cx + halfT, y0, z0, cx + halfT, y1, z1, cx - halfT, y1, z1, 0f, 0f, 1f, 1f, 0.24f, 0.26f, 0.30f)
                addQuad(MatId.TIMBER_BARN, cx + halfT, iy0, iz0, cx + halfT, y0, z0, cx + halfT, y1, z1, cx + halfT, iy1, iz1, 0f, 0f, 1f, 1f, 0.94f, 0.88f, 0.80f)
                addQuad(MatId.TIMBER_BARN, cx - halfT, y0, z0, cx - halfT, iy0, iz0, cx - halfT, iy1, iz1, cx - halfT, y1, z1, 0f, 0f, 1f, 1f, 0.86f, 0.80f, 0.72f)
            }
            for (s in 0 until spokes) {
                val ang = s.toFloat() / spokes * TWO_PI
                addBeam(MatId.TIMBER_BARN, cx, cy, cz, cx, cy + sin(ang) * innerR, cz + cos(ang) * innerR, radius * 0.065f, radius * 0.052f, 5, 0.95f, 0.88f, 0.80f)
            }
        }

        fun addWaterRect(x0: Float, z0: Float, x1: Float, z1: Float, wy: Float) {
            val need = waterSize + 30
            if (need > waterArr.size) waterArr = waterArr.copyOf(max(waterArr.size * 2, need))
            fun push(px: Float, pz: Float, u: Float, v: Float) {
                waterArr[waterSize++] = ox + px
                waterArr[waterSize++] = wy
                waterArr[waterSize++] = oz + pz
                waterArr[waterSize++] = u
                waterArr[waterSize++] = v
            }
            push(x0, z1, 0f, 1f); push(x1, z1, 1f, 1f); push(x1, z0, 1f, 0f)
            push(x0, z1, 0f, 1f); push(x1, z0, 1f, 0f); push(x0, z0, 0f, 0f)
        }

        fun addShadowBlob(lx: Float, lz: Float, rx: Float, rz: Float) {
            val segs = 10
            val need = shadowSize + segs * 9
            if (need > shadowArr.size) shadowArr = shadowArr.copyOf(max(shadowArr.size * 2, need))
            val cy = gy(lx, lz) + 0.048f
            for (i in 0 until segs) {
                val a0 = i.toFloat() / segs * TWO_PI
                val a1 = (i + 1).toFloat() / segs * TWO_PI
                val x0 = lx + cos(a0) * rx; val z0 = lz + sin(a0) * rz
                val x1 = lx + cos(a1) * rx; val z1 = lz + sin(a1) * rz
                shadowArr[shadowSize++] = ox + lx; shadowArr[shadowSize++] = cy; shadowArr[shadowSize++] = oz + lz
                shadowArr[shadowSize++] = ox + x1; shadowArr[shadowSize++] = gy(x1, z1) + 0.048f; shadowArr[shadowSize++] = oz + z1
                shadowArr[shadowSize++] = ox + x0; shadowArr[shadowSize++] = gy(x0, z0) + 0.048f; shadowArr[shadowSize++] = oz + z0
            }
        }

        fun addBrazier(lx: Float, yBase: Float, lz: Float, scale: Float = 1.0f) {
            // Wrought-iron tripod/pedestal fire basket with glowing orange-amber coal embers!
            addCylinder(MatId.CANVAS_COLOR, lx, yBase, lz, 0.30f * scale, 0.44f * scale, 0.42f * scale, 8, 0.22f, 0.23f, 0.26f, capTop = true)
            addCylinder(MatId.CANVAS_COLOR, lx, yBase + 0.36f * scale, lz, 0.46f * scale, 0.48f * scale, 0.12f * scale, 8, 0.28f, 0.29f, 0.33f, capTop = false)
            // Glowing embers + bright flame core
            addSphere(MatId.CANVAS_COLOR, lx, yBase + 0.46f * scale, lz, 0.34f * scale, 0.18f * scale, 0.34f * scale, 4, 7, 0.98f, 0.38f, 0.08f)
            addSphere(MatId.CANVAS_COLOR, lx, yBase + 0.62f * scale, lz, 0.20f * scale, 0.30f * scale, 0.20f * scale, 4, 6, 1.00f, 0.76f, 0.22f)
        }

        fun addFlagpole(
            lx: Float, lz: Float, height: Float,
            bannerLen: Float, bannerH: Float,
            r: Float, g: Float, b: Float,
            stripeR: Float = 0.96f, stripeG: Float = 0.80f, stripeB: Float = 0.28f,
            dirX: Float = 1f, dirZ: Float = 0.28f,
            hasPlinth: Boolean = false
        ) {
            val y0 = gy(lx, lz) - 0.08f
            val baseH = if (hasPlinth) {
                addCylinder(MatId.STONE_LIGHT, lx, y0, lz, 1.15f, 1.05f, 0.40f, 6, 0.90f, 0.88f, 0.83f, CustomWorldMat.PALACE_LIMESTONE)
                addCylinder(MatId.STONE_LIGHT, lx, y0 + 0.40f, lz, 0.86f, 0.72f, 0.62f, 6, 0.93f, 0.91f, 0.86f, CustomWorldMat.PALACE_LIMESTONE)
                addCylinder(MatId.CANVAS_COLOR, lx, y0 + 1.02f, lz, 0.36f, 0.26f, 0.28f, 8, 0.94f, 0.78f, 0.26f, CustomWorldMat.PALACE_GOLD)
                1.25f
            } else {
                addCylinder(MatId.STONE_LIGHT, lx, y0, lz, 0.34f, 0.28f, 0.35f, 6, 0.88f, 0.86f, 0.82f)
                0.30f
            }
            val poleTop = y0 + baseH + height
            addCylinder(MatId.TIMBER_DARK, lx, y0 + baseH, lz, 0.095f, 0.055f, height, 8, 0.88f, 0.80f, 0.70f)
            // Gilded spearhead & orb finial
            addSphere(MatId.CANVAS_COLOR, lx, poleTop + 0.14f, lz, 0.16f, 0.16f, 0.16f, 4, 7, 0.98f, 0.82f, 0.28f, CustomWorldMat.PALACE_GOLD)
            addCylinder(MatId.CANVAS_COLOR, lx, poleTop + 0.24f, lz, 0.07f, 0.01f, 0.42f, 6, 0.98f, 0.84f, 0.30f, CustomWorldMat.PALACE_GOLD)
            // 4-segment gracefully billowing double-sided banner with gilded center stripe!
            val normLen = sqrt(dirX * dirX + dirZ * dirZ).coerceAtLeast(1e-4f)
            val ux = dirX / normLen; val uz = dirZ / normLen
            val px = -uz; val pz = ux
            val segs = 4
            val yTop = poleTop - 0.18f
            for (s in 0 until segs) {
                val t0 = s.toFloat() / segs; val t1 = (s + 1).toFloat() / segs
                val w0 = sin(t0 * PI.toFloat() * 1.6f) * 0.24f * t0
                val w1 = sin(t1 * PI.toFloat() * 1.6f) * 0.24f * t1
                val d0 = t0 * bannerLen; val d1 = t1 * bannerLen
                val drop0 = t0 * t0 * 0.38f; val drop1 = t1 * t1 * 0.38f
                val h0 = bannerH * (1f - 0.22f * t0); val h1 = bannerH * (1f - 0.22f * t1)
                val x0 = lx + ux * d0 + px * w0; val z0 = lz + uz * d0 + pz * w0
                val x1 = lx + ux * d1 + px * w1; val z1 = lz + uz * d1 + pz * w1
                val shade = 1.0f - 0.12f * (s % 2)
                // Upper & lower main field + central golden stripe
                val m0a = yTop - drop0 - h0 * 0.36f; val m0b = yTop - drop0 - h0 * 0.64f
                val m1a = yTop - drop1 - h1 * 0.36f; val m1b = yTop - drop1 - h1 * 0.64f
                addDoubleSidedQuad(MatId.CANVAS_COLOR, x0, m0a, z0, x1, m1a, z1, x1, yTop - drop1, z1, x0, yTop - drop0, z0, r * shade, g * shade, b * shade)
                addDoubleSidedQuad(MatId.CANVAS_COLOR, x0, m0b, z0, x1, m1b, z1, x1, m1a, z1, x0, m0a, z0, stripeR * shade, stripeG * shade, stripeB * shade)
                addDoubleSidedQuad(MatId.CANVAS_COLOR, x0, yTop - drop0 - h0, z0, x1, yTop - drop1 - h1, z1, x1, m1b, z1, x0, m0b, z0, r * shade, g * shade, b * shade)
            }
            addShadowBlob(lx + 0.5f, lz + 0.4f, if (hasPlinth) 1.8f else 0.9f, if (hasPlinth) 1.6f else 0.8f)
        }

        fun addCampTent(
            cx: Float, cz: Float,
            w: Float, d: Float, wallH: Float, ridgeH: Float,
            rotY: Float,
            accentR: Float, accentG: Float, accentB: Float
        ) {
            val baseY = gy(cx, cz) - 0.08f
            val cs = cos(rotY); val sn = sin(rotY)
            fun pt(lx: Float, ly: Float, lz: Float) = floatArrayOf(cx + lx * cs - lz * sn, baseY + ly, cz + lx * sn + lz * cs)
            val hw = w * 0.5f; val hd = d * 0.5f
            val eaveH = wallH; val topH = wallH + ridgeH
            val crR = 0.94f; val crG = 0.90f; val crB = 0.81f

            // Tapered canvas walls (slightly flared outward at bottom like real taut military pavilions!)
            val fw = hw + 0.24f; val fd = hd + 0.24f
            // Back (-Z), Left (-X), Right (+X) walls
            val bl0 = pt(-fw, 0f, -fd); val br0 = pt(fw, 0f, -fd); val br1 = pt(hw, eaveH, -hd); val bl1 = pt(-hw, eaveH, -hd)
            val fl0 = pt(-fw, 0f,  fd); val fr0 = pt(fw, 0f,  fd); val fr1 = pt(hw, eaveH,  hd); val fl1 = pt(-hw, eaveH,  hd)
            addDoubleSidedQuad(MatId.CANVAS_COLOR, br0[0], br0[1], br0[2], bl0[0], bl0[1], bl0[2], bl1[0], bl1[1], bl1[2], br1[0], br1[1], br1[2], crR * 0.92f, crG * 0.92f, crB * 0.92f)
            addDoubleSidedQuad(MatId.CANVAS_COLOR, bl0[0], bl0[1], bl0[2], fl0[0], fl0[1], fl0[2], fl1[0], fl1[1], fl1[2], bl1[0], bl1[1], bl1[2], crR * 0.95f, crG * 0.95f, crB * 0.95f)
            addDoubleSidedQuad(MatId.CANVAS_COLOR, fr0[0], fr0[1], fr0[2], br0[0], br0[1], br0[2], br1[0], br1[1], br1[2], fr1[0], fr1[1], fr1[2], crR * 0.96f, crG * 0.96f, crB * 0.96f)
            // Front (+Z) split entrance flaps (parted open cleanly!)
            val fMidL0 = pt(-hw * 0.34f, 0f, fd); val fMidL1 = pt(-hw * 0.22f, eaveH, hd)
            val fMidR0 = pt( hw * 0.34f, 0f, fd); val fMidR1 = pt( hw * 0.22f, eaveH, hd)
            addDoubleSidedQuad(MatId.CANVAS_COLOR, fl0[0], fl0[1], fl0[2], fMidL0[0], fMidL0[1], fMidL0[2], fMidL1[0], fMidL1[1], fMidL1[2], fl1[0], fl1[1], fl1[2], crR, crG, crB)
            addDoubleSidedQuad(MatId.CANVAS_COLOR, fMidR0[0], fMidR0[1], fMidR0[2], fr0[0], fr0[1], fr0[2], fr1[0], fr1[1], fr1[2], fMidR1[0], fMidR1[1], fMidR1[2], crR, crG, crB)

            // Striped gabled canvas roof (4 alternating stripe panels per side!)
            val rBack = pt(0f, topH, -hd - 0.14f); val rFront = pt(0f, topH, hd + 0.14f)
            val stripes = 4
            for (i in 0 until stripes) {
                val t0 = i.toFloat() / stripes; val t1 = (i + 1).toFloat() / stripes
                val z0 = -hd - 0.16f + (d + 0.32f) * t0; val z1 = -hd - 0.16f + (d + 0.32f) * t1
                val useAccent = (i % 2 == 0)
                val sr = if (useAccent) accentR else crR
                val sg = if (useAccent) accentG else crG
                val sb = if (useAccent) accentB else crB
                // Left slope
                val la = pt(-hw - 0.16f, eaveH - 0.08f, z0); val lb = pt(-hw - 0.16f, eaveH - 0.08f, z1)
                val lc = pt(0f, topH, z1); val ld = pt(0f, topH, z0)
                addDoubleSidedQuad(MatId.CANVAS_COLOR, la[0], la[1], la[2], lb[0], lb[1], lb[2], lc[0], lc[1], lc[2], ld[0], ld[1], ld[2], sr * 0.94f, sg * 0.94f, sb * 0.94f)
                // Right slope
                val ra = pt(hw + 0.16f, eaveH - 0.08f, z1); val rb = pt(hw + 0.16f, eaveH - 0.08f, z0)
                addDoubleSidedQuad(MatId.CANVAS_COLOR, ra[0], ra[1], ra[2], rb[0], rb[1], rb[2], ld[0], ld[1], ld[2], lc[0], lc[1], lc[2], sr, sg, sb)
            }
            // Front & back gable triangles + accent valance eaves trim
            val rF0 = pt(0f, topH, hd); val rB0 = pt(0f, topH, -hd)
            addTri(MatId.CANVAS_COLOR, fl1[0], fl1[1], fl1[2], fr1[0], fr1[1], fr1[2], rF0[0], rF0[1], rF0[2], 0f, 0f, 1f, 0f, 0.5f, 1f, accentR, accentG, accentB)
            addTri(MatId.CANVAS_COLOR, br1[0], br1[1], br1[2], bl1[0], bl1[1], bl1[2], rB0[0], rB0[1], rB0[2], 0f, 0f, 1f, 0f, 0.5f, 1f, accentR * 0.88f, accentG * 0.88f, accentB * 0.88f)
            // Timber ridge pole, twin upright poles, brass finials & pegged guy-ropes!
            addBeam(MatId.TIMBER_DARK, rBack[0], rBack[1], rBack[2], rFront[0], rFront[1], rFront[2], 0.065f, 0.065f, 6)
            for (ez in floatArrayOf(-hd, hd)) {
                val pB = pt(0f, 0f, ez); val pT = pt(0f, topH + 0.45f, ez)
                addBeam(MatId.TIMBER_DARK, pB[0], pB[1], pB[2], pT[0], pT[1], pT[2], 0.06f, 0.05f, 6)
                addSphere(MatId.CANVAS_COLOR, pT[0], pT[1] + 0.06f, pT[2], 0.11f, 0.11f, 0.11f, 3, 6, 0.96f, 0.80f, 0.26f, CustomWorldMat.PALACE_GOLD)
            }
            // Taut canvas guy-ropes anchored to wooden ground stakes
            for (sx in floatArrayOf(-1f, 1f)) {
                for (sz in floatArrayOf(-hd * 0.85f, hd * 0.85f)) {
                    val topEave = pt(sx * (hw + 0.12f), eaveH, sz)
                    val pegPos = pt(sx * (hw + 1.05f), 0.05f, sz)
                    addBeam(MatId.CANVAS_COLOR, topEave[0], topEave[1], topEave[2], pegPos[0], pegPos[1], pegPos[2], 0.018f, 0.018f, 4, 0.78f, 0.68f, 0.50f)
                    addBox(MatId.TIMBER_DARK, pegPos[0], baseY - 0.02f, pegPos[2], 0.08f, 0.22f, 0.08f, 0.72f, 0.58f, 0.42f)
                }
            }
            addShadowBlob(cx + 0.35f, cz + 0.35f, max(w, d) * 0.64f, max(w, d) * 0.58f)
        }

        fun addPerimeterOak(lx: Float, lz: Float, scale: Float) {
            val baseY = gy(lx, lz) - 0.08f
            addCylinder(MatId.TREE_BARK, lx, baseY, lz, 0.36f * scale, 0.21f * scale, 3.5f * scale, 7, 0.92f, 0.88f, 0.84f)
            val lobes = arrayOf(
                floatArrayOf(0f, 4.4f, 0f, 2.00f, 1.58f, 1.95f),
                floatArrayOf(1.15f, 3.85f, 0.65f, 1.48f, 1.26f, 1.42f),
                floatArrayOf(-1.15f, 3.95f, -0.55f, 1.52f, 1.26f, 1.46f),
                floatArrayOf(0.25f, 3.75f, -1.15f, 1.42f, 1.16f, 1.38f),
                floatArrayOf(-0.42f, 5.15f, 0.22f, 1.38f, 1.12f, 1.32f)
            )
            for (l in lobes) {
                addSphere(MatId.TREE_LEAVES, lx + l[0] * scale, baseY + l[1] * scale, lz + l[2] * scale, l[3] * scale, l[4] * scale, l[5] * scale, 4, 7, 0.40f, 0.60f, 0.25f)
            }
            addShadowBlob(lx + 0.6f, lz + 0.5f, 2.6f * scale, 2.4f * scale)
        }
    }

    fun buildRallyPoint(): WorldRallyPointData {
        val m = RallyMeshBuilder(WorldGeography.RALLY_POINT_X, WorldGeography.RALLY_POINT_Z)

        // =========================================================================
        // 1. GRAND 48m x 38m COMPACTED GRAVEL PARADE GROUND & PROCESSIONAL AVENUES
        // =========================================================================
        // Main compacted warm ochre-gravel assembly square
        m.addTerrainPatch(MatId.DIRT_ROAD, CustomWorldMat.STABLE_SAND, -23.8f, -18.8f, 23.8f, 18.8f, 14, 12, 0.045f, 0.16f, 0.92f, 0.86f, 0.76f)
        // Royal Limestone North-South Processional Avenue (North Triumphal Gate -> Central Medallion -> Marshal's Dais)
        m.addTerrainPatch(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, -3.5f, -19.2f, 3.5f, 11.2f, 4, 12, 0.068f, 0.34f, 0.90f, 0.88f, 0.84f)
        // East-West Cross-Parade Avenue connecting West Quartermaster Camp <-> Central Plaza <-> East Logistics Camp
        m.addTerrainPatch(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, -19.2f, -5.0f, 19.2f, 0.6f, 12, 3, 0.066f, 0.34f, 0.89f, 0.87f, 0.83f)

        // =========================================================================
        // 2. GRAND CENTRAL 8-POINT STONE COMPASS ROSE & ROYAL ASSEMBLY MEDALLION
        // =========================================================================
        val cX = 0f; val cZ = -2.2f
        val cY = m.gy(cX, cZ) + 0.078f
        // Outer octagonal cream travertine curb & dark slate inner ring
        m.addCylinder(MatId.STONE_LIGHT, cX, cY, cZ, 4.95f, 4.88f, 0.09f, 16, 0.95f, 0.93f, 0.88f, CustomWorldMat.PALACE_LIMESTONE)
        m.addCylinder(MatId.ROOF_SLATE, cX, cY + 0.09f, cZ, 4.35f, 4.32f, 0.035f, 16, 0.56f, 0.58f, 0.64f)
        m.addCylinder(MatId.STONE_LIGHT, cX, cY + 0.125f, cZ, 3.82f, 3.80f, 0.025f, 16, 0.94f, 0.91f, 0.85f, CustomWorldMat.PALACE_LIMESTONE)
        // 8-Point Heraldic Compass Star (4 major crimson-gold cardinal points + 4 slate-gold intercardinal points)
        for (p in 0 until 8) {
            val ang = p.toFloat() * (PI.toFloat() * 0.25f)
            val isCardinal = (p % 2 == 0)
            val tipR = if (isCardinal) 3.72f else 2.65f
            val sideAng = PI.toFloat() * 0.115f
            val baseR = 0.92f
            val sy = cY + 0.158f
            val tx = cX + cos(ang) * tipR; val tz = cZ + sin(ang) * tipR
            val lx = cX + cos(ang - sideAng) * baseR; val lz = cZ + sin(ang - sideAng) * baseR
            val rx = cX + cos(ang + sideAng) * baseR; val rz = cZ + sin(ang + sideAng) * baseR
            if (isCardinal) {
                m.addTri(MatId.CANVAS_COLOR, cX, sy, cZ, lx, sy, lz, tx, sy, tz, 0f, 0f, 1f, 0f, 0.5f, 1f, 0.78f, 0.18f, 0.16f)
                m.addTri(MatId.CANVAS_COLOR, cX, sy, cZ, tx, sy, tz, rx, sy, rz, 0f, 0f, 0.5f, 1f, 1f, 0f, 0.94f, 0.78f, 0.26f, CustomWorldMat.PALACE_GOLD)
            } else {
                m.addTri(MatId.ROOF_SLATE, cX, sy, cZ, lx, sy, lz, tx, sy, tz, 0f, 0f, 1f, 0f, 0.5f, 1f, 0.44f, 0.48f, 0.56f)
                m.addTri(MatId.CANVAS_COLOR, cX, sy, cZ, tx, sy, tz, rx, sy, rz, 0f, 0f, 0.5f, 1f, 1f, 0f, 0.88f, 0.72f, 0.24f, CustomWorldMat.PALACE_GOLD)
            }
        }
        // Raised Gilded-Bronze Imperial Rally Crest Medallion at dead center!
        m.addCylinder(MatId.CANVAS_COLOR, cX, cY + 0.155f, cZ, 1.05f, 0.96f, 0.09f, 12, 0.95f, 0.78f, 0.26f, CustomWorldMat.PALACE_GOLD)
        m.addCylinder(MatId.CANVAS_COLOR, cX, cY + 0.245f, cZ, 0.68f, 0.65f, 0.04f, 12, 0.74f, 0.16f, 0.16f)

        // =========================================================================
        // 3. FOUR COLOR-CODED DIVISION ASSEMBLY SECTOR PADS (READY FOR MUSTERING!)
        //    NW: Infantry (Crimson) | NE: Spearmen (Cobalt) | SW: Archers (Emerald) | SE: Cavalry/Siege (Burgundy-Gold)
        // =========================================================================
        data class SectorSpec(val cx: Float, val cz: Float, val w: Float, val d: Float, val r: Float, val g: Float, val b: Float, val kind: Int)
        val sectors = arrayOf(
            SectorSpec(-11.2f, -11.4f, 11.4f, 8.6f, 0.78f, 0.20f, 0.18f, 0), // Infantry Vanguard Pad
            SectorSpec( 11.2f, -11.4f, 11.4f, 8.6f, 0.18f, 0.40f, 0.76f, 1), // Spearman Phalanx Pad
            SectorSpec(-11.2f,   5.4f, 11.4f, 7.6f, 0.18f, 0.56f, 0.28f, 2), // Archer Company Pad
            SectorSpec( 11.2f,   5.4f, 11.4f, 7.6f, 0.66f, 0.18f, 0.28f, 3)  // Cavalry & Siege Pad
        )
        for (sec in sectors) {
            val hw = sec.w * 0.5f; val hd = sec.d * 0.5f
            // Dressed pale-sandstone staging rectangle inlaid smoothly into the parade field
            m.addTerrainPatch(MatId.STONE_LIGHT, CustomWorldMat.NONE, sec.cx - hw, sec.cz - hd, sec.cx + hw, sec.cz + hd, 4, 3, 0.062f, 0.30f, 0.92f, 0.90f, 0.84f)
            // Color-coded recessed heraldic trim strips framing the 4 sides of each division formation square!
            val bw = 0.36f
            m.addTerrainPatch(MatId.CANVAS_COLOR, CustomWorldMat.NONE, sec.cx - hw, sec.cz - hd, sec.cx + hw, sec.cz - hd + bw, 4, 1, 0.074f, 0.4f, sec.r, sec.g, sec.b)
            m.addTerrainPatch(MatId.CANVAS_COLOR, CustomWorldMat.NONE, sec.cx - hw, sec.cz + hd - bw, sec.cx + hw, sec.cz + hd, 4, 1, 0.074f, 0.4f, sec.r, sec.g, sec.b)
            m.addTerrainPatch(MatId.CANVAS_COLOR, CustomWorldMat.NONE, sec.cx - hw, sec.cz - hd, sec.cx - hw + bw, sec.cz + hd, 1, 3, 0.074f, 0.4f, sec.r, sec.g, sec.b)
            m.addTerrainPatch(MatId.CANVAS_COLOR, CustomWorldMat.NONE, sec.cx + hw - bw, sec.cz - hd, sec.cx + hw, sec.cz + hd, 1, 3, 0.074f, 0.4f, sec.r, sec.g, sec.b)
            // Subtle inner rank-alignment chalk/travertine formation lines (3 neat squad rows!)
            for (row in -1..1) {
                val rz = sec.cz + row * (sec.d * 0.24f)
                m.addTerrainPatch(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, sec.cx - hw + 0.9f, rz - 0.09f, sec.cx + hw - 0.9f, rz + 0.09f, 3, 1, 0.075f, 0.5f, 0.98f, 0.96f, 0.90f)
            }
            // 4 Corner Carved Stone Formation Bollards topped with Brass Orb Finials
            for (sx in floatArrayOf(-hw, hw)) {
                for (sz in floatArrayOf(-hd, hd)) {
                    val bx = sec.cx + sx; val bz = sec.cz + sz
                    val by = m.gy(bx, bz) - 0.05f
                    m.addBox(MatId.STONE_LIGHT, bx, by, bz, 0.42f, 0.88f, 0.42f, 0.90f, 0.88f, 0.83f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
                    m.addBox(MatId.CANVAS_COLOR, bx, by + 0.88f, bz, 0.48f, 0.14f, 0.48f, sec.r, sec.g, sec.b)
                    m.addSphere(MatId.CANVAS_COLOR, bx, by + 1.12f, bz, 0.13f, 0.13f, 0.13f, 3, 6, 0.96f, 0.80f, 0.26f, CustomWorldMat.PALACE_GOLD)
                }
            }
            // Branch-specific stationary staging prop along outer edge (keeps center completely open for troop formations!)
            val px = if (sec.cx < 0) sec.cx - hw - 0.95f else sec.cx + hw + 0.95f
            val py = m.gy(px, sec.cz) - 0.04f
            when (sec.kind) {
                0 -> {
                    // Infantry Sector: Oak Shield & Sword Inspection Rack
                    for (dz in floatArrayOf(-1.6f, 1.6f)) {
                        m.addBox(MatId.TIMBER_DARK, px, py, sec.cz + dz, 0.18f, 1.55f, 0.18f)
                    }
                    m.addBox(MatId.TIMBER_BARN, px, py + 0.55f, sec.cz, 0.16f, 0.16f, 3.55f)
                    m.addBox(MatId.TIMBER_BARN, px, py + 1.25f, sec.cz, 0.16f, 0.16f, 3.55f)
                    for (k in -2..2) {
                        m.addBox(MatId.CANVAS_COLOR, px + 0.14f, py + 0.62f, sec.cz + k * 0.62f, 0.08f, 0.78f, 0.44f, 0.78f, 0.18f, 0.16f)
                        m.addSphere(MatId.CANVAS_COLOR, px + 0.20f, py + 1.02f, sec.cz + k * 0.62f, 0.06f, 0.09f, 0.09f, 3, 5, 0.95f, 0.78f, 0.26f, CustomWorldMat.PALACE_GOLD)
                    }
                }
                1 -> {
                    // Spearman Sector: Tall Oak Pike-Rest Rack with 6 resting ceremonial pikes
                    for (dz in floatArrayOf(-1.6f, 1.6f)) {
                        m.addBox(MatId.TIMBER_DARK, px, py, sec.cz + dz, 0.18f, 1.95f, 0.18f)
                    }
                    m.addBox(MatId.TIMBER_BARN, px, py + 1.65f, sec.cz, 0.18f, 0.16f, 3.60f)
                    for (k in -2..2) {
                        val pz = sec.cz + k * 0.60f
                        m.addBeam(MatId.TIMBER_BARN, px - 0.35f, py + 0.04f, pz, px + 0.08f, py + 2.85f, pz, 0.032f, 0.028f, 5, 0.84f, 0.68f, 0.46f)
                        m.addBeam(MatId.CANVAS_COLOR, px + 0.08f, py + 2.85f, pz, px + 0.14f, py + 3.28f, pz, 0.042f, 0.008f, 5, 0.78f, 0.82f, 0.88f)
                    }
                }
                2 -> {
                    // Archer Sector: Arrow Supply Barrels & Oak Quiver Bench
                    m.addBox(MatId.TIMBER_BARN, px, py, sec.cz, 0.75f, 0.72f, 2.85f, 0.86f, 0.76f, 0.62f)
                    for (dz in floatArrayOf(-0.95f, 0f, 0.95f)) {
                        m.addCylinder(MatId.TIMBER_DARK, px, py + 0.72f, sec.cz + dz, 0.28f, 0.30f, 0.68f, 8, 0.76f, 0.62f, 0.44f)
                        m.addCylinder(MatId.CANVAS_COLOR, px, py + 1.38f, sec.cz + dz, 0.22f, 0.25f, 0.26f, 7, 0.22f, 0.62f, 0.30f) // Green arrow fletching cluster
                    }
                }
                3 -> {
                    // Cavalry & Siege Sector: Heavy Oak Horse Hitching Rail & Feed Bin
                    for (dz in floatArrayOf(-2.0f, 0f, 2.0f)) {
                        m.addBox(MatId.TIMBER_DARK, px, py, sec.cz + dz, 0.20f, 1.24f, 0.20f)
                    }
                    m.addBeam(MatId.TIMBER_BARN, px, py + 1.08f, sec.cz - 2.25f, px, py + 1.08f, sec.cz + 2.25f, 0.075f, 0.075f, 6)
                }
            }
            // Branch Guidon Marker Pole right on the inner front corner of each sector
            val fx = if (sec.cx < 0) sec.cx + hw + 0.55f else sec.cx - hw - 0.55f
            val fz = sec.cz - hd + 0.55f
            m.addFlagpole(fx, fz, 4.6f, 1.55f, 0.72f, sec.r, sec.g, sec.b, 0.96f, 0.82f, 0.28f, dirX = if (sec.cx < 0) -0.9f else 0.9f, dirZ = 0.35f)
        }

        // =========================================================================
        // 4. PERIMETER DWARF WALL, PALISADE PICKETS & MONUMENTAL NORTH TRIUMPHAL GATE
        // =========================================================================
        fun addPerimeterWall(x0: Float, z0: Float, x1: Float, z1: Float, segs: Int) {
            val dx = (x1 - x0) / segs; val dz = (z1 - z0) / segs
            val alongX = abs(x1 - x0) >= abs(z1 - z0)
            for (i in 0 until segs) {
                val mx = x0 + (i + 0.5f) * dx
                val mz = z0 + (i + 0.5f) * dz
                val by = m.gy(mx, mz) - 0.10f
                val w = if (alongX) abs(dx) + 0.06f else 0.72f
                val d = if (alongX) 0.72f else abs(dz) + 0.06f
                m.addBox(MatId.STONE_LIGHT, mx, by, mz, w, 1.08f, d, 0.89f, 0.86f, 0.81f, 0.50f, CustomWorldMat.PALACE_LIMESTONE)
                m.addBox(MatId.ROOF_SLATE, mx, by + 1.08f, mz, w + 0.12f, 0.18f, d + 0.12f, 0.78f, 0.80f, 0.84f)
                // Timber & iron rally rail above low stone dwarf-wall
                val postW = if (alongX) 0.24f else 0.28f
                val postD = if (alongX) 0.28f else 0.24f
                m.addBox(MatId.TIMBER_DARK, x0 + i * dx, by + 1.24f, z0 + i * dz, postW, 0.58f, postD, 0.84f, 0.76f, 0.66f)
                m.addBox(MatId.TIMBER_BARN, mx, by + 1.62f, mz, if (alongX) abs(dx) else 0.14f, 0.13f, if (alongX) 0.14f else abs(dz), 0.88f, 0.80f, 0.68f)
            }
        }
        // Split North Wall leaving a majestic 10.4m wide North Triumphal Rally Gate!
        addPerimeterWall(-23.8f, -18.8f, -5.2f, -18.8f, 5)
        addPerimeterWall(  5.2f, -18.8f, 23.8f, -18.8f, 5)
        addPerimeterWall(-23.8f,  18.8f, 23.8f,  18.8f, 12)
        addPerimeterWall(-23.8f, -18.8f, -23.8f, 18.8f, 9)
        addPerimeterWall( 23.8f, -18.8f,  23.8f, 18.8f, 9)

        // 4 Corner Carved Limestone Watch-Brazier Bastions blazing at the four corners!
        for (cx in floatArrayOf(-23.8f, 23.8f)) {
            for (cz in floatArrayOf(-18.8f, 18.8f)) {
                val by = m.gy(cx, cz) - 0.10f
                m.addBox(MatId.STONE_LIGHT, cx, by, cz, 1.65f, 2.35f, 1.65f, 0.92f, 0.90f, 0.85f, 0.48f, CustomWorldMat.PALACE_LIMESTONE)
                m.addBox(MatId.ROOF_SLATE, cx, by + 2.35f, cz, 1.88f, 0.24f, 1.88f, 0.80f, 0.82f, 0.86f)
                m.addBrazier(cx, by + 2.59f, cz, 1.15f)
                m.addShadowBlob(cx + 0.4f, cz + 0.4f, 1.55f, 1.55f)
            }
        }

        // MONUMENTAL NORTH TRIUMPHAL RALLY GATE (lx = ±5.2, lz = -18.8)
        val gY = max(m.gy(-5.2f, -18.8f), m.gy(5.2f, -18.8f)) - 0.12f
        for (sx in floatArrayOf(-5.2f, 5.2f)) {
            // Stepped limestone gate pier + cornice cap + slate spire crown
            m.addBox(MatId.STONE_LIGHT, sx, gY, -18.8f, 2.15f, 0.65f, 2.15f, 0.88f, 0.85f, 0.80f, 0.48f, CustomWorldMat.PALACE_LIMESTONE)
            m.addBox(MatId.STONE_LIGHT, sx, gY + 0.65f, -18.8f, 1.75f, 4.15f, 1.75f, 0.93f, 0.91f, 0.86f, 0.48f, CustomWorldMat.PALACE_LIMESTONE)
            m.addBox(MatId.STONE_LIGHT, sx, gY + 4.80f, -18.8f, 2.08f, 0.36f, 2.08f, 0.96f, 0.94f, 0.89f, 0.50f, CustomWorldMat.PALACE_LIMESTONE)
            m.addBox(MatId.ROOF_SLATE, sx, gY + 5.16f, -18.8f, 1.78f, 0.55f, 1.78f, 0.82f, 0.84f, 0.90f)
            // Blazing wrought-iron gate signal braziers mounted on forward stone corbels
            val bx = sx + (if (sx < 0) -0.95f else 0.95f)
            m.addBox(MatId.STONE_LIGHT, bx, gY + 2.85f, -19.75f, 0.62f, 0.32f, 0.68f, 0.90f, 0.88f, 0.84f)
            m.addBrazier(bx, gY + 3.17f, -19.75f, 0.88f)
            // Tall crimson-and-gold entrance standards crowning both gate piers
            m.addFlagpole(sx, -18.8f, 3.6f, 1.95f, 0.92f, 0.78f, 0.16f, 0.16f, 0.96f, 0.82f, 0.28f, dirX = if (sx < 0) -1f else 1f, dirZ = 0.25f)
        }
        // Spanning Gantry Arch Beam, Red-Tiled Canopy & Gilded-Bronze Imperial Crossed-Swords Shield Crest!
        m.addBox(MatId.TIMBER_DARK, 0f, gY + 4.35f, -18.8f, 11.8f, 0.68f, 1.10f, 0.86f, 0.78f, 0.68f)
        m.addBox(MatId.ROOF_TERRACOTTA, 0f, gY + 5.03f, -18.8f, 12.6f, 0.52f, 1.78f, 0.92f, 0.82f, 0.76f)
        // Gilded-bronze crossed broadswords behind crimson imperial rally crest shield on both front & back faces!
        for (sz in floatArrayOf(-19.42f, -18.18f)) {
            m.addBeam(MatId.CANVAS_COLOR, -1.25f, gY + 3.85f, sz, 1.25f, gY + 5.55f, sz, 0.085f, 0.055f, 6, 0.96f, 0.82f, 0.30f, CustomWorldMat.PALACE_GOLD)
            m.addBeam(MatId.CANVAS_COLOR,  1.25f, gY + 3.85f, sz, -1.25f, gY + 5.55f, sz, 0.085f, 0.055f, 6, 0.96f, 0.82f, 0.30f, CustomWorldMat.PALACE_GOLD)
            m.addBox(MatId.CANVAS_COLOR, 0f, gY + 4.05f, sz + (if (sz < -18.8f) -0.06f else 0.06f), 1.30f, 1.38f, 0.16f, 0.78f, 0.16f, 0.16f)
            m.addBox(MatId.CANVAS_COLOR, 0f, gY + 4.22f, sz + (if (sz < -18.8f) -0.10f else 0.10f), 0.72f, 0.98f, 0.16f, 0.96f, 0.80f, 0.28f, 0.5f, CustomWorldMat.PALACE_GOLD)
        }
        m.addShadowBlob(0f, -18.2f, 6.8f, 2.4f)

        // =========================================================================
        // 5. SOUTH HERO FOCAL POINT: GRAND MARSHAL'S ELEVATED COMMAND DAIS & PAVILION
        // =========================================================================
        val dX = 0f; val dZ = 13.4f
        val dY = m.gy(dX, dZ) - 0.12f
        val dW = 12.6f; val dD = 6.8f
        // 3-Step Ceremonial Granite Command Podium (rising 0.88m overlooking the entire rally ground!)
        m.addBox(MatId.STONE_LIGHT, dX, dY, dZ, dW + 1.2f, 0.30f, dD + 1.2f, 0.86f, 0.84f, 0.79f, 0.48f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.STONE_LIGHT, dX, dY + 0.30f, dZ, dW + 0.55f, 0.30f, dD + 0.55f, 0.90f, 0.88f, 0.83f, 0.48f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.STONE_LIGHT, dX, dY + 0.60f, dZ, dW, 0.30f, dD, 0.94f, 0.92f, 0.87f, 0.48f, CustomWorldMat.PALACE_LIMESTONE)
        val deckY = dY + 0.90f
        // Broad Royal Red Carpet Runner cascading down the central stairs!
        m.addBox(MatId.CANVAS_COLOR, dX, dY + 0.30f, dZ - dD * 0.5f - 0.32f, 3.2f, 0.04f, 0.72f, 0.76f, 0.14f, 0.15f)
        m.addBox(MatId.CANVAS_COLOR, dX, dY + 0.60f, dZ - dD * 0.5f - 0.14f, 3.2f, 0.04f, 0.50f, 0.78f, 0.15f, 0.16f)
        m.addBox(MatId.CANVAS_COLOR, dX, deckY + 0.01f, dZ, 3.2f, 0.04f, dD - 0.4f, 0.80f, 0.16f, 0.17f)
        // Flanking Ceremonial Fire Braziers on Stone Balustrade Pedestals at front stairs
        for (sx in floatArrayOf(-3.2f, 3.2f, -6.0f, 6.0f)) {
            m.addBox(MatId.STONE_LIGHT, sx, deckY, dZ - dD * 0.5f + 0.36f, 0.78f, 1.05f, 0.78f, 0.93f, 0.91f, 0.86f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            if (abs(sx) > 4.5f) {
                m.addBrazier(sx, deckY + 1.05f, dZ - dD * 0.5f + 0.36f, 0.95f)
            } else {
                m.addSphere(MatId.CANVAS_COLOR, sx, deckY + 1.24f, dZ - dD * 0.5f + 0.36f, 0.24f, 0.24f, 0.24f, 4, 7, 0.96f, 0.80f, 0.26f, CustomWorldMat.PALACE_GOLD)
            }
        }
        // Ornate Open-Front Imperial Command Pavilion (8 gilded oak posts, striped crimson-ivory hipped roof!)
        val pW = 10.6f; val pD = 5.4f; val pH = 3.55f; val pRidgeH = 2.45f
        val pHW = pW * 0.5f; val pHD = pD * 0.5f
        for (px in floatArrayOf(-pHW, -pHW * 0.36f, pHW * 0.36f, pHW)) {
            for (pz in floatArrayOf(dZ - pHD, dZ + pHD)) {
                m.addCylinder(MatId.TIMBER_DARK, px, deckY, pz, 0.13f, 0.11f, pH, 8, 0.88f, 0.78f, 0.64f)
                m.addCylinder(MatId.CANVAS_COLOR, px, deckY + pH - 0.28f, pz, 0.16f, 0.16f, 0.24f, 8, 0.96f, 0.80f, 0.28f, CustomWorldMat.PALACE_GOLD)
            }
        }
        // Draped royal crimson backdrop curtain & parted side curtains
        m.addDoubleSidedQuad(MatId.CANVAS_COLOR, -pHW, deckY, dZ + pHD, pHW, deckY, dZ + pHD, pHW, deckY + pH, dZ + pHD, -pHW, deckY + pH, dZ + pHD, 0.68f, 0.14f, 0.16f)
        m.addDoubleSidedQuad(MatId.CANVAS_COLOR, -pHW, deckY, dZ + pHD, -pHW, deckY, dZ + pHD - 2.4f, -pHW, deckY + pH, dZ + pHD - 2.4f, -pHW, deckY + pH, dZ + pHD, 0.74f, 0.16f, 0.18f)
        m.addDoubleSidedQuad(MatId.CANVAS_COLOR,  pHW, deckY, dZ + pHD - 2.4f, pHW, deckY, dZ + pHD, pHW, deckY + pH, dZ + pHD, pHW, deckY + pH, dZ + pHD - 2.4f, 0.74f, 0.16f, 0.18f)
        // Striped Crimson & Ivory Hipped Royal Pavilion Roof (8 crisp stripes across front & back!)
        val eaveY = deckY + pH; val topY = eaveY + pRidgeH
        val rHalf = 2.6f
        val roofStripes = 8
        for (i in 0 until roofStripes) {
            val t0 = i.toFloat() / roofStripes; val t1 = (i + 1).toFloat() / roofStripes
            val x0 = -pHW - 0.45f + (pW + 0.90f) * t0; val x1 = -pHW - 0.45f + (pW + 0.90f) * t1
            val rx0 = -rHalf + rHalf * 2f * t0; val rx1 = -rHalf + rHalf * 2f * t1
            val isRed = (i % 2 == 0)
            val rr = if (isRed) 0.78f else 0.96f
            val rg = if (isRed) 0.16f else 0.93f
            val rb = if (isRed) 0.16f else 0.85f
            // Front (-Z) facing parade ground
            m.addDoubleSidedQuad(MatId.CANVAS_COLOR, x1, eaveY - 0.12f, dZ - pHD - 0.45f, x0, eaveY - 0.12f, dZ - pHD - 0.45f, rx0, topY, dZ, rx1, topY, dZ, rr, rg, rb)
            // Back (+Z)
            m.addDoubleSidedQuad(MatId.CANVAS_COLOR, x0, eaveY - 0.12f, dZ + pHD + 0.45f, x1, eaveY - 0.12f, dZ + pHD + 0.45f, rx1, topY, dZ, rx0, topY, dZ, rr * 0.88f, rg * 0.88f, rb * 0.88f)
            // Decorative gold-trimmed front valance skirt
            m.addBox(MatId.CANVAS_COLOR, (x0 + x1) * 0.5f, eaveY - 0.52f, dZ - pHD - 0.36f, (x1 - x0) * 0.96f, 0.42f, 0.10f, rr, rg, rb)
            m.addBox(MatId.CANVAS_COLOR, (x0 + x1) * 0.5f, eaveY - 0.58f, dZ - pHD - 0.38f, (x1 - x0) * 0.96f, 0.08f, 0.12f, 0.96f, 0.80f, 0.26f, 0.5f, CustomWorldMat.PALACE_GOLD)
        }
        // Left & Right triangular hipped roof ends
        m.addDoubleSidedQuad(MatId.CANVAS_COLOR, -pHW - 0.45f, eaveY - 0.12f, dZ - pHD - 0.45f, -pHW - 0.45f, eaveY - 0.12f, dZ + pHD + 0.45f, -rHalf, topY, dZ, -rHalf, topY, dZ, 0.74f, 0.15f, 0.16f)
        m.addDoubleSidedQuad(MatId.CANVAS_COLOR,  pHW + 0.45f, eaveY - 0.12f, dZ + pHD + 0.45f,  pHW + 0.45f, eaveY - 0.12f, dZ - pHD - 0.45f,  rHalf, topY, dZ,  rHalf, topY, dZ, 0.74f, 0.15f, 0.16f)
        // Twin gilded pavilion spire finials along the ridge!
        m.addBox(MatId.CANVAS_COLOR, 0f, topY - 0.06f, dZ, rHalf * 2.05f, 0.18f, 0.18f, 0.96f, 0.80f, 0.26f, 0.5f, CustomWorldMat.PALACE_GOLD)
        for (fx in floatArrayOf(-rHalf, rHalf)) {
            m.addCylinder(MatId.CANVAS_COLOR, fx, topY, dZ, 0.07f, 0.02f, 1.05f, 6, 0.96f, 0.80f, 0.26f, CustomWorldMat.PALACE_GOLD)
            m.addSphere(MatId.CANVAS_COLOR, fx, topY + 0.26f, dZ, 0.22f, 0.22f, 0.22f, 4, 7, 0.98f, 0.84f, 0.30f, CustomWorldMat.PALACE_GOLD)
        }

        // Interior Tactical War-Map Table, Miniature Formation Blocks, Marshal's Chair & Signal War-Drum!
        val tZ = dZ - 0.35f
        m.addBox(MatId.TIMBER_DARK, 0f, deckY, tZ, 3.10f, 0.88f, 1.75f, 0.78f, 0.64f, 0.48f) // Oak table base
        m.addBox(MatId.TIMBER_BARN, 0f, deckY + 0.88f, tZ, 3.45f, 0.12f, 2.05f, 0.88f, 0.74f, 0.54f) // Carved tabletop
        m.addBox(MatId.CANVAS_COLOR, 0f, deckY + 1.00f, tZ, 2.75f, 0.04f, 1.48f, 0.95f, 0.90f, 0.76f) // Parchment campaign map
        // Miniature colored wooden troop blocks arranged on the war map!
        m.addBox(MatId.CANVAS_COLOR, -0.65f, deckY + 1.04f, tZ - 0.22f, 0.34f, 0.14f, 0.22f, 0.82f, 0.18f, 0.16f)
        m.addBox(MatId.CANVAS_COLOR,  0.10f, deckY + 1.04f, tZ - 0.28f, 0.38f, 0.14f, 0.20f, 0.20f, 0.44f, 0.82f)
        m.addBox(MatId.CANVAS_COLOR,  0.72f, deckY + 1.04f, tZ + 0.18f, 0.32f, 0.14f, 0.24f, 0.20f, 0.62f, 0.30f)
        m.addBox(MatId.CANVAS_COLOR, -0.35f, deckY + 1.04f, tZ + 0.28f, 0.36f, 0.14f, 0.22f, 0.92f, 0.74f, 0.22f, 0.5f, CustomWorldMat.PALACE_GOLD)
        // High-Backed Grand Marshal's Oak Armchair behind the table
        m.addBox(MatId.TIMBER_DARK, 0f, deckY, dZ + 1.48f, 0.92f, 0.56f, 0.84f, 0.80f, 0.66f, 0.50f)
        m.addBox(MatId.CANVAS_COLOR, 0f, deckY + 0.56f, dZ + 1.48f, 0.82f, 0.10f, 0.76f, 0.76f, 0.15f, 0.16f) // Red velvet cushion
        m.addBox(MatId.TIMBER_DARK, 0f, deckY + 0.56f, dZ + 1.84f, 0.92f, 1.32f, 0.14f, 0.78f, 0.64f, 0.48f) // Tall carved backrest
        // Ceremonial Military Signal War-Drum & Bronze Horn Stand at right side of dais!
        val drX = 4.25f; val drZ = dZ - 1.15f
        m.addBeam(MatId.TIMBER_DARK, drX - 0.42f, deckY, drZ - 0.35f, drX + 0.42f, deckY + 1.05f, drZ + 0.35f, 0.045f)
        m.addBeam(MatId.TIMBER_DARK, drX + 0.42f, deckY, drZ - 0.35f, drX - 0.42f, deckY + 1.05f, drZ + 0.35f, 0.045f)
        m.addCylinder(MatId.CANVAS_COLOR, drX, deckY + 0.58f, drZ, 0.46f, 0.46f, 0.58f, 12, 0.76f, 0.18f, 0.16f) // Painted crimson drum shell
        m.addCylinder(MatId.CANVAS_COLOR, drX, deckY + 1.16f, drZ, 0.47f, 0.47f, 0.05f, 12, 0.96f, 0.91f, 0.80f) // Taut calfskin drumhead
        m.addShadowBlob(dX + 0.6f, dZ + 0.5f, 7.6f, 4.8f)

        // MONUMENTAL 11.8m IMPERIAL RALLY STANDARD MAST + 4 BRANCH GUIDON FLAGPOLES BEHIND DAIS!
        m.addFlagpole(0f, 17.5f, 10.6f, 4.4f, 2.05f, 0.78f, 0.14f, 0.16f, 0.98f, 0.82f, 0.26f, dirX = 1.0f, dirZ = 0.22f, hasPlinth = true)
        m.addFlagpole(-8.4f, 16.4f, 6.8f, 2.5f, 1.10f, 0.80f, 0.18f, 0.16f, 0.96f, 0.82f, 0.28f, dirX = 0.95f, dirZ = 0.28f) // Infantry Standard
        m.addFlagpole(-5.4f, 17.1f, 7.4f, 2.6f, 1.15f, 0.18f, 0.40f, 0.78f, 0.96f, 0.82f, 0.28f, dirX = 0.95f, dirZ = 0.25f) // Spearman Standard
        m.addFlagpole( 5.4f, 17.1f, 7.4f, 2.6f, 1.15f, 0.18f, 0.58f, 0.28f, 0.96f, 0.82f, 0.28f, dirX = 0.95f, dirZ = 0.25f) // Archer Standard
        m.addFlagpole( 8.4f, 16.4f, 6.8f, 2.5f, 1.10f, 0.68f, 0.16f, 0.30f, 0.96f, 0.82f, 0.28f, dirX = 0.95f, dirZ = 0.28f) // Cavalry/Siege Standard

        // =========================================================================
        // 6. WEST QUARTERMASTER OFFICER TENT ROW & SUPPLY CRATES (lx = -20.5)
        // =========================================================================
        m.addCampTent(-20.4f, -12.0f, 3.6f, 4.4f, 1.75f, 1.45f,  (PI * 0.5).toFloat(), 0.78f, 0.18f, 0.16f) // Crimson Officer Tent
        m.addCampTent(-20.4f,  -2.2f, 3.6f, 4.4f, 1.75f, 1.45f,  (PI * 0.5).toFloat(), 0.18f, 0.40f, 0.76f) // Cobalt Quartermaster Tent
        m.addCampTent(-20.4f,   7.8f, 3.6f, 4.4f, 1.75f, 1.45f,  (PI * 0.5).toFloat(), 0.18f, 0.56f, 0.28f) // Emerald Scout/Archer Tent
        // Stacked wooden ration crates & water barrels neatly staged beside the West tents
        for (cz in floatArrayOf(-7.2f, 2.8f, 13.4f)) {
            val cy = m.gy(-19.8f, cz) - 0.04f
            m.addBox(MatId.TIMBER_BARN, -20.2f, cy, cz, 1.05f, 0.82f, 1.05f, 0.88f, 0.78f, 0.64f)
            m.addBox(MatId.TIMBER_BARN, -19.0f, cy, cz + 0.25f, 0.92f, 0.74f, 0.92f, 0.82f, 0.72f, 0.58f, rotY = 0.22f)
            m.addBox(MatId.TIMBER_BARN, -19.8f, cy + 0.82f, cz + 0.12f, 0.86f, 0.70f, 0.86f, 0.92f, 0.82f, 0.68f, rotY = -0.18f)
            m.addCylinder(MatId.TIMBER_DARK, -18.5f, cy, cz - 0.75f, 0.34f, 0.32f, 0.86f, 8, 0.76f, 0.62f, 0.46f)
            m.addShadowBlob(-19.5f, cz, 1.7f, 1.4f)
        }

        // =========================================================================
        // 7. EAST FIELD LOGISTICS CAMP, 4-WHEELED COVERED SUPPLY WAGON & WATER TROUGH
        // =========================================================================
        m.addCampTent(20.4f, -12.0f, 3.6f, 4.4f, 1.75f, 1.45f, -(PI * 0.5).toFloat(), 0.76f, 0.18f, 0.18f) // Field Medical / Logistics Tent
        m.addCampTent(20.4f,  -2.2f, 3.6f, 4.4f, 1.75f, 1.45f, -(PI * 0.5).toFloat(), 0.68f, 0.18f, 0.28f) // Cavalry Provisions Tent

        // Detailed 4-Wheeled Covered Military Supply Wagon parked at (+19.6, +6.6)!
        val wx = 19.6f; val wz = 6.6f; val wy = m.gy(wx, wz)
        // 4 Spoked Iron-Rimmed Oak Wagon Wheels + forged axles
        for (axZ in floatArrayOf(wz - 1.55f, wz + 1.55f)) {
            m.addBeam(MatId.TIMBER_DARK, wx - 1.25f, wy + 0.56f, axZ, wx + 1.25f, wy + 0.56f, axZ, 0.08f, 0.08f, 6)
            m.addSpokedWheel(wx - 1.18f, wy + 0.56f, axZ, 0.56f, 0.14f, 8)
            m.addSpokedWheel(wx + 1.18f, wy + 0.56f, axZ, 0.56f, 0.14f, 8)
        }
        // Heavy Oak Plank Wagon Bed & Side Plank Rails
        m.addBox(MatId.TIMBER_BARN, wx, wy + 0.74f, wz, 2.05f, 0.22f, 4.45f, 0.86f, 0.74f, 0.56f)
        m.addBox(MatId.TIMBER_DARK, wx - 0.96f, wy + 0.96f, wz, 0.14f, 0.68f, 4.40f, 0.84f, 0.72f, 0.56f)
        m.addBox(MatId.TIMBER_DARK, wx + 0.96f, wy + 0.96f, wz, 0.14f, 0.68f, 4.40f, 0.84f, 0.72f, 0.56f)
        m.addBox(MatId.TIMBER_DARK, wx, wy + 0.96f, wz + 2.15f, 2.02f, 0.68f, 0.14f, 0.84f, 0.72f, 0.56f)
        // Driver Bench & Twin Wooden Draft Shafts extending North (-Z)
        m.addBox(MatId.TIMBER_BARN, wx, wy + 1.18f, wz - 1.98f, 1.92f, 0.14f, 0.52f, 0.88f, 0.76f, 0.58f)
        for (sx in floatArrayOf(-0.62f, 0.62f)) {
            m.addBeam(MatId.TIMBER_DARK, wx + sx, wy + 0.78f, wz - 2.15f, wx + sx, wy + 0.24f, wz - 3.95f, 0.055f, 0.045f, 5)
        }
        // Arched Canvas Tilt Cover (8 smooth hoop ribs spanning over the wagon bed!)
        val archSegs = 8
        val archR = 1.08f
        val archBaseY = wy + 1.56f
        for (i in 0 until archSegs) {
            val a0 = i.toFloat() / archSegs * PI.toFloat()
            val a1 = (i + 1).toFloat() / archSegs * PI.toFloat()
            val x0 = wx + cos(a0) * archR; val y0 = archBaseY + sin(a0) * 1.18f
            val x1 = wx + cos(a1) * archR; val y1 = archBaseY + sin(a1) * 1.18f
            val sh = 0.88f + 0.12f * sin((a0 + a1) * 0.5f)
            m.addDoubleSidedQuad(MatId.CANVAS_COLOR, x0, y0, wz - 1.72f, x0, y0, wz + 2.18f, x1, y1, wz + 2.18f, x1, y1, wz - 1.72f, 0.95f * sh, 0.91f * sh, 0.82f * sh)
        }
        // Timber cargo barrels peeking inside the open wagon rear
        m.addCylinder(MatId.TIMBER_DARK, wx - 0.42f, wy + 0.96f, wz + 1.45f, 0.34f, 0.34f, 0.85f, 8, 0.78f, 0.64f, 0.46f)
        m.addCylinder(MatId.TIMBER_DARK, wx + 0.42f, wy + 0.96f, wz + 1.45f, 0.34f, 0.34f, 0.85f, 8, 0.76f, 0.62f, 0.44f)
        m.addShadowBlob(wx + 0.4f, wz + 0.3f, 2.2f, 3.2f)

        // Dressed Stone Troop & Cavalry Watering Trough with Real Animated Shimmering Water (lx = +19.2, lz = +13.6)!
        val trX = 19.2f; val trZ = 13.6f; val trY = m.gy(trX, trZ) - 0.06f
        m.addBox(MatId.STONE_LIGHT, trX, trY, trZ, 1.55f, 0.88f, 3.80f, 0.88f, 0.86f, 0.82f, 0.50f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.STONE_LIGHT, trX, trY + 0.14f, trZ, 1.12f, 0.58f, 3.32f, 0.54f, 0.58f, 0.60f) // Dark wet stone basin interior
        m.addWaterRect(trX - 0.54f, trZ - 1.62f, trX + 0.54f, trZ + 1.62f, trY + 0.78f)
        // Golden straw fodder bales beside the watering trough
        m.addBox(MatId.CANVAS_COLOR, 17.6f, trY, 15.6f, 1.15f, 0.72f, 0.76f, 0.88f, 0.76f, 0.38f, rotY = 0.18f)
        m.addBox(MatId.CANVAS_COLOR, 18.8f, trY, 16.0f, 1.15f, 0.72f, 0.76f, 0.85f, 0.72f, 0.35f, rotY = -0.14f)
        m.addBox(MatId.CANVAS_COLOR, 18.2f, trY + 0.72f, 15.8f, 1.08f, 0.68f, 0.72f, 0.92f, 0.80f, 0.40f, rotY = 0.08f)
        m.addShadowBlob(trX + 0.3f, trZ + 0.3f, 1.4f, 2.4f)

        // =========================================================================
        // 8. STATELY PERIMETER AURELIA OAKS FRAMING THE GRAND RALLY GROUND
        // =========================================================================
        m.addPerimeterOak(-24.8f, -15.5f, 1.06f)
        m.addPerimeterOak( 24.8f, -15.5f, 1.02f)
        m.addPerimeterOak(-25.0f,  15.2f, 1.10f)
        m.addPerimeterOak( 25.0f,  15.2f, 1.08f)
        m.addPerimeterOak(-13.8f,  20.0f, 0.96f)
        m.addPerimeterOak( 13.8f,  20.0f, 0.98f)

        return m.build()
    }
}
