package com.example.anno3d

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class WorldHorseStableData(
    val matChunks: List<WorldMatChunk>,
    val shadowVerts: FloatArray,
    val waterVerts: FloatArray
)

/**
 * Ultra-Precision Anno 1800 European Horse Stables & Pasture ("아노 마구간")
 * Sited in the sunlit southeast meadow at (HORSE_STABLE_X = 66, HORSE_STABLE_Z = 86),
 * strictly outside the locked ±72 x ±62 village, connected directly to the South Avenue.
 *
 * Features:
 * - Grand 2-Story Half-Timbered 6-Stall Horse Stable Barn with stone plinth, warm plaster walls,
 *   steep terracotta roof, overhanging hayloft gable dormer with timber hoist beam & suspended hay bale,
 *   central louvered roof cupola with golden weathervane, 6 open Dutch-door horse stalls with straw
 *   bedding & mangers, front covered timber breezeway, hanging lanterns & leather saddle racks
 * - West Carriage & Tack Barn sheltering a handcrafted 4-wheeled wooden hay wagon with spoked wheels,
 *   oat sacks, water buckets & stacked golden hay bales
 * - East Farrier's Horseshoeing Smithy with stone forge hearth, glowing embers, brick chimney,
 *   iron anvil on oak stump, quenching barrel, spare cart wheels & horse hitching rail
 * - Long Stone & Timber Horse Watering Trough filled with live animated freshwater (OCEAN_FS waterVerts)
 *   fed by a timber hand-pump spout, plus overflowing wooden hay feeder cribs
 * - Split-rail white-oak paddock perimeter fencing, West stone-pier ranch entrance arch,
 *   white-railed oval sand exercising/trotting ring, and shade-casting pasture oak trees
 * - Populated with 14 live 60fps animated unarmored horses & playful foals rendered via StableHorseMesh!
 */
object WorldHorseStableBuilder {

    private const val VERTEX_FLOATS = 11
    private const val TWO_PI = (PI * 2.0).toFloat()
    private const val MAX_VERTS_PER_CHUNK = 24000

    private fun lin(c: Float): Float = c.coerceIn(0f, 1f).pow(2.2f)

    internal fun renderedTerrainY(px: Float, pz: Float): Float =
        WorldMilitaryBarracksBuilder.renderedTerrainY(px, pz)

    private class StableMeshBuilder(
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
                buckets.remove(b)
                b = Bucket(mat, custom)
                buckets.add(b)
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

        fun addQuadWorld(
            mat: MatId,
            x0: Float, y0: Float, z0: Float, u0: Float, v0: Float,
            x1: Float, y1: Float, z1: Float, u1: Float, v1: Float,
            x2: Float, y2: Float, z2: Float, u2: Float, v2: Float,
            x3: Float, y3: Float, z3: Float, u3: Float, v3: Float,
            nx: Float, ny: Float, nz: Float,
            r: Float = 1f, g: Float = 1f, b: Float = 1f,
            doubleSided: Boolean = false
        ) {
            val bk = bucket(mat, CustomWorldMat.NONE, if (doubleSided) 8 else 4)
            val lr = lin(r); val lg = lin(g); val lb = lin(b)
            val i0 = bk.pushVert(x0, y0, z0, nx, ny, nz, u0, v0, lr, lg, lb)
            val i1 = bk.pushVert(x1, y1, z1, nx, ny, nz, u1, v1, lr, lg, lb)
            val i2 = bk.pushVert(x2, y2, z2, nx, ny, nz, u2, v2, lr, lg, lb)
            val i3 = bk.pushVert(x3, y3, z3, nx, ny, nz, u3, v3, lr, lg, lb)
            bk.pushTri(i0, i1, i2); bk.pushTri(i0, i2, i3)
            if (doubleSided) {
                val j0 = bk.pushVert(x0, y0, z0, -nx, -ny, -nz, u0, v0, lr, lg, lb)
                val j1 = bk.pushVert(x1, y1, z1, -nx, -ny, -nz, u1, v1, lr, lg, lb)
                val j2 = bk.pushVert(x2, y2, z2, -nx, -ny, -nz, u2, v2, lr, lg, lb)
                val j3 = bk.pushVert(x3, y3, z3, -nx, -ny, -nz, u3, v3, lr, lg, lb)
                bk.pushTri(j0, j2, j1); bk.pushTri(j0, j3, j2)
            }
        }

        fun addTriWorld(
            mat: MatId,
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            x2: Float, y2: Float, z2: Float,
            r: Float = 1f, g: Float = 1f, b: Float = 1f,
            doubleSided: Boolean = false
        ) {
            val ux = x1 - x0; val uy = y1 - y0; val uz = z1 - z0
            val vx = x2 - x0; val vy = y2 - y0; val vz = z2 - z0
            var nx = uy * vz - uz * vy; var ny = uz * vx - ux * vz; var nz = ux * vy - uy * vx
            val len = max(1e-5f, sqrt(nx * nx + ny * ny + nz * nz))
            nx /= len; ny /= len; nz /= len
            val bk = bucket(mat, CustomWorldMat.NONE, if (doubleSided) 6 else 3)
            val lr = lin(r); val lg = lin(g); val lb = lin(b)
            val i0 = bk.pushVert(x0, y0, z0, nx, ny, nz, 0.2f, 0.2f, lr, lg, lb)
            val i1 = bk.pushVert(x1, y1, z1, nx, ny, nz, 0.8f, 0.2f, lr, lg, lb)
            val i2 = bk.pushVert(x2, y2, z2, nx, ny, nz, 0.5f, 0.8f, lr, lg, lb)
            bk.pushTri(i0, i1, i2)
            if (doubleSided) {
                val j0 = bk.pushVert(x0, y0, z0, -nx, -ny, -nz, 0.2f, 0.2f, lr, lg, lb)
                val j1 = bk.pushVert(x1, y1, z1, -nx, -ny, -nz, 0.8f, 0.2f, lr, lg, lb)
                val j2 = bk.pushVert(x2, y2, z2, -nx, -ny, -nz, 0.5f, 0.8f, lr, lg, lb)
                bk.pushTri(j0, j2, j1)
            }
        }

        fun addBox(
            mat: MatId,
            lx: Float, y0: Float, lz: Float,
            w: Float, h: Float, d: Float,
            rotY: Float = 0f,
            r: Float = 1f, g: Float = 1f, b: Float = 1f,
            uvScale: Float = 0.36f
        ) {
            val wx0 = ox + lx; val wz0 = oz + lz
            val c = cos(rotY); val s = sin(rotY)
            val hw = w * 0.5f; val hd = d * 0.5f
            val y1 = y0 + h
            fun px(a: Float, bb: Float) = wx0 + a * c - bb * s
            fun pz(a: Float, bb: Float) = wz0 + a * s + bb * c
            val x00 = px(-hw, -hd); val z00 = pz(-hw, -hd)
            val x10 = px(hw, -hd);  val z10 = pz(hw, -hd)
            val x11 = px(hw, hd);   val z11 = pz(hw, hd)
            val x01 = px(-hw, hd);  val z01 = pz(-hw, hd)
            val uw = w * uvScale; val ud = d * uvScale; val vh = h * uvScale
            addQuadWorld(mat, x01, y0, z01, 0f, vh, x11, y0, z11, uw, vh, x11, y1, z11, uw, 0f, x01, y1, z01, 0f, 0f, -s, 0f, c, r, g, b)
            addQuadWorld(mat, x10, y0, z10, 0f, vh, x00, y0, z00, uw, vh, x00, y1, z00, uw, 0f, x10, y1, z10, 0f, 0f, s, 0f, -c, r * 0.90f, g * 0.90f, b * 0.90f)
            addQuadWorld(mat, x11, y0, z11, 0f, vh, x10, y0, z10, ud, vh, x10, y1, z10, ud, 0f, x11, y1, z11, 0f, 0f, c, 0f, s, r * 0.95f, g * 0.95f, b * 0.95f)
            addQuadWorld(mat, x00, y0, z00, 0f, vh, x01, y0, z01, ud, vh, x01, y1, z01, ud, 0f, x00, y1, z00, 0f, 0f, -c, 0f, -s, r * 0.92f, g * 0.92f, b * 0.92f)
            addQuadWorld(mat, x00, y1, z00, 0f, 0f, x01, y1, z01, 0f, ud, x11, y1, z11, uw, ud, x10, y1, z10, uw, 0f, 0f, 1f, 0f, min(1f, r * 1.04f), min(1f, g * 1.04f), min(1f, b * 1.04f))
        }

        fun addCylinder(
            mat: MatId,
            lx: Float, y0: Float, lz: Float,
            rBot: Float, rTop: Float, h: Float,
            segs: Int = 8,
            r: Float = 1f, g: Float = 1f, b: Float = 1f
        ) {
            val wx = ox + lx; val wz = oz + lz
            val bk = bucket(mat, CustomWorldMat.NONE, segs * 6 + segs + 2)
            val lr = lin(r); val lg = lin(g); val lb = lin(b)
            val y1 = y0 + h
            val dr = rBot - rTop
            val slant = max(1e-4f, sqrt(h * h + dr * dr))
            val ny = dr / slant; val nr = h / slant
            for (i in 0 until segs) {
                val a0 = (i.toFloat() / segs) * TWO_PI
                val a1 = ((i + 1).toFloat() / segs) * TWO_PI
                val c0 = cos(a0); val s0 = sin(a0)
                val c1 = cos(a1); val s1 = sin(a1)
                val shade0 = 0.88f + 0.12f * c0
                val shade1 = 0.88f + 0.12f * c1
                val i0 = bk.pushVert(wx + c0 * rBot, y0, wz + s0 * rBot, c0 * nr, ny, s0 * nr, i.toFloat() / segs, 1f, lr * shade0 * 0.86f, lg * shade0 * 0.86f, lb * shade0 * 0.86f)
                val i1 = bk.pushVert(wx + c1 * rBot, y0, wz + s1 * rBot, c1 * nr, ny, s1 * nr, (i + 1f) / segs, 1f, lr * shade1 * 0.86f, lg * shade1 * 0.86f, lb * shade1 * 0.86f)
                val i2 = bk.pushVert(wx + c1 * rTop, y1, wz + s1 * rTop, c1 * nr, ny, s1 * nr, (i + 1f) / segs, 0f, lr * shade1, lg * shade1, lb * shade1)
                val i3 = bk.pushVert(wx + c0 * rTop, y1, wz + s0 * rTop, c0 * nr, ny, s0 * nr, i.toFloat() / segs, 0f, lr * shade0, lg * shade0, lb * shade0)
                bk.pushTri(i0, i1, i2); bk.pushTri(i0, i2, i3)
            }
            if (rTop > 0.01f) {
                val ctr = bk.pushVert(wx, y1, wz, 0f, 1f, 0f, 0.5f, 0.5f, lr, lg, lb)
                val rim = IntArray(segs) { i ->
                    val a = (i.toFloat() / segs) * TWO_PI
                    bk.pushVert(wx + cos(a) * rTop, y1, wz + sin(a) * rTop, 0f, 1f, 0f, 0.5f + cos(a) * 0.5f, 0.5f + sin(a) * 0.5f, lr, lg, lb)
                }
                for (i in 0 until segs) bk.pushTri(ctr, rim[(i + 1) % segs], rim[i])
            }
        }

        fun addSegment(
            mat: MatId,
            ax: Float, ay: Float, az: Float,
            bx: Float, by: Float, bz: Float,
            rA: Float, rB: Float,
            segs: Int = 6,
            r: Float = 1f, g: Float = 1f, b: Float = 1f
        ) {
            val wax = ox + ax; val waz = oz + az
            val wbx = ox + bx; val wbz = oz + bz
            val dx = wbx - wax; val dy = by - ay; val dz = wbz - waz
            val len = max(1e-4f, sqrt(dx * dx + dy * dy + dz * dz))
            val fx = dx / len; val fy = dy / len; val fz = dz / len
            val upX = if (kotlin.math.abs(fy) < 0.92f) 0f else 1f
            val upY = if (kotlin.math.abs(fy) < 0.92f) 1f else 0f
            var rx = upY * fz; var ry = -upX * fz; var rz = upX * fy - upY * fx
            val rLen = max(1e-4f, sqrt(rx * rx + ry * ry + rz * rz))
            rx /= rLen; ry /= rLen; rz /= rLen
            val ux = fy * rz - fz * ry; val uy = fz * rx - fx * rz; val uz = fx * ry - fy * rx
            val bk = bucket(mat, CustomWorldMat.NONE, segs * 4)
            val lr = lin(r); val lg = lin(g); val lb = lin(b)
            for (i in 0 until segs) {
                val a0 = (i.toFloat() / segs) * TWO_PI
                val a1 = ((i + 1).toFloat() / segs) * TWO_PI
                val c0 = cos(a0); val s0 = sin(a0); val c1 = cos(a1); val s1 = sin(a1)
                val n0x = rx * c0 + ux * s0; val n0y = ry * c0 + uy * s0; val n0z = rz * c0 + uz * s0
                val n1x = rx * c1 + ux * s1; val n1y = ry * c1 + uy * s1; val n1z = rz * c1 + uz * s1
                val i0 = bk.pushVert(wax + n0x * rA, ay + n0y * rA, waz + n0z * rA, n0x, n0y, n0z, 0.2f, 0.8f, lr * 0.90f, lg * 0.90f, lb * 0.90f)
                val i1 = bk.pushVert(wax + n1x * rA, ay + n1y * rA, waz + n1z * rA, n1x, n1y, n1z, 0.8f, 0.8f, lr * 0.90f, lg * 0.90f, lb * 0.90f)
                val i2 = bk.pushVert(wbx + n1x * rB, by + n1y * rB, wbz + n1z * rB, n1x, n1y, n1z, 0.8f, 0.2f, lr, lg, lb)
                val i3 = bk.pushVert(wbx + n0x * rB, by + n0y * rB, wbz + n0z * rB, n0x, n0y, n0z, 0.2f, 0.2f, lr, lg, lb)
                bk.pushTri(i0, i1, i2); bk.pushTri(i0, i2, i3)
            }
        }

        fun addEllipsoid(
            mat: MatId,
            lx: Float, cy: Float, lz: Float,
            rx: Float, ry: Float, rz: Float,
            latSegs: Int = 5, lonSegs: Int = 8,
            r: Float = 1f, g: Float = 1f, b: Float = 1f
        ) {
            val wx = ox + lx; val wz = oz + lz
            val bk = bucket(mat, CustomWorldMat.NONE, latSegs * lonSegs * 4)
            val lr = lin(r); val lg = lin(g); val lb = lin(b)
            for (la in 0 until latSegs) {
                val p0 = (la.toFloat() / latSegs - 0.5f) * PI.toFloat()
                val p1 = ((la + 1).toFloat() / latSegs - 0.5f) * PI.toFloat()
                val cp0 = cos(p0); val sp0 = sin(p0); val cp1 = cos(p1); val sp1 = sin(p1)
                val ao0 = 0.72f + 0.30f * ((sp0 + 1f) * 0.5f)
                val ao1 = 0.72f + 0.30f * ((sp1 + 1f) * 0.5f)
                for (lo in 0 until lonSegs) {
                    val t0 = (lo.toFloat() / lonSegs) * TWO_PI
                    val t1 = ((lo + 1).toFloat() / lonSegs) * TWO_PI
                    val ct0 = cos(t0); val st0 = sin(t0); val ct1 = cos(t1); val st1 = sin(t1)
                    val n00x = cp0 * ct0; val n00y = sp0; val n00z = cp0 * st0
                    val n01x = cp0 * ct1; val n01y = sp0; val n01z = cp0 * st1
                    val n11x = cp1 * ct1; val n11y = sp1; val n11z = cp1 * st1
                    val n10x = cp1 * ct0; val n10y = sp1; val n10z = cp1 * st0
                    val i0 = bk.pushVert(wx + n00x * rx, cy + n00y * ry, wz + n00z * rz, n00x, n00y, n00z, lo.toFloat() / lonSegs, la.toFloat() / latSegs, lr * ao0, lg * ao0, lb * ao0)
                    val i1 = bk.pushVert(wx + n01x * rx, cy + n01y * ry, wz + n01z * rz, n01x, n01y, n01z, (lo + 1f) / lonSegs, la.toFloat() / latSegs, lr * ao0, lg * ao0, lb * ao0)
                    val i2 = bk.pushVert(wx + n11x * rx, cy + n11y * ry, wz + n11z * rz, n11x, n11y, n11z, (lo + 1f) / lonSegs, (la + 1f) / latSegs, lr * ao1, lg * ao1, lb * ao1)
                    val i3 = bk.pushVert(wx + n10x * rx, cy + n10y * ry, wz + n10z * rz, n10x, n10y, n10z, lo.toFloat() / lonSegs, (la + 1f) / latSegs, lr * ao1, lg * ao1, lb * ao1)
                    bk.pushTri(i0, i1, i2); bk.pushTri(i0, i2, i3)
                }
            }
        }

        /** Pitched gabled roof (ridge runs along X if ridgeAlongX=true, along Z otherwise). */
        fun addGableRoof(
            roofMat: MatId,
            gableMat: MatId,
            lx: Float, yEave: Float, lz: Float,
            w: Float, d: Float, roofH: Float,
            overhang: Float = 0.45f,
            ridgeAlongX: Boolean = true,
            rr: Float = 1f, rg: Float = 1f, rb: Float = 1f,
            gr: Float = 0.96f, gg: Float = 0.92f, gb: Float = 0.84f
        ) {
            val wx = ox + lx; val wz = oz + lz
            val yPeak = yEave + roofH
            if (ridgeAlongX) {
                val hw = w * 0.5f + overhang; val hd = d * 0.5f + overhang
                val hwIn = w * 0.5f; val hdIn = d * 0.5f
                val ny = hd / max(0.01f, sqrt(hd * hd + roofH * roofH))
                val nz = roofH / max(0.01f, sqrt(hd * hd + roofH * roofH))
                val uLen = (hw * 2f) * 0.40f
                val vLen = sqrt(hd * hd + roofH * roofH) * 0.42f
                // South slope (+Z)
                addQuadWorld(roofMat, wx - hw, yEave, wz + hd, 0f, vLen, wx + hw, yEave, wz + hd, uLen, vLen, wx + hw, yPeak, wz, uLen, 0f, wx - hw, yPeak, wz, 0f, 0f, 0f, ny, nz, rr, rg, rb, doubleSided = true)
                // North slope (-Z)
                addQuadWorld(roofMat, wx + hw, yEave, wz - hd, 0f, vLen, wx - hw, yEave, wz - hd, uLen, vLen, wx - hw, yPeak, wz, uLen, 0f, wx + hw, yPeak, wz, 0f, 0f, 0f, ny, -nz, rr * 0.92f, rg * 0.92f, rb * 0.92f, doubleSided = true)
                // East & West triangular gable walls
                addTriWorld(gableMat, wx + hwIn, yEave, wz + hdIn, wx + hwIn, yEave, wz - hdIn, wx + hwIn, yPeak, wz, gr, gg, gb, doubleSided = true)
                addTriWorld(gableMat, wx - hwIn, yEave, wz - hdIn, wx - hwIn, yEave, wz + hdIn, wx - hwIn, yPeak, wz, gr * 0.94f, gg * 0.94f, gb * 0.94f, doubleSided = true)
                // Ridge beam cap
                addBox(MatId.TIMBER_BARN, lx, yPeak - 0.08f, lz, w + overhang * 2f + 0.14f, 0.22f, 0.26f, r = 0.46f, g = 0.32f, b = 0.22f)
            } else {
                val hw = w * 0.5f + overhang; val hd = d * 0.5f + overhang
                val hwIn = w * 0.5f; val hdIn = d * 0.5f
                val ny = hw / max(0.01f, sqrt(hw * hw + roofH * roofH))
                val nx = roofH / max(0.01f, sqrt(hw * hw + roofH * roofH))
                val uLen = (hd * 2f) * 0.40f
                val vLen = sqrt(hw * hw + roofH * roofH) * 0.42f
                // East slope (+X)
                addQuadWorld(roofMat, wx + hw, yEave, wz + hd, 0f, vLen, wx + hw, yEave, wz - hd, uLen, vLen, wx, yPeak, wz - hd, uLen, 0f, wx, yPeak, wz + hd, 0f, 0f, nx, ny, 0f, rr, rg, rb, doubleSided = true)
                // West slope (-X)
                addQuadWorld(roofMat, wx - hw, yEave, wz - hd, 0f, vLen, wx - hw, yEave, wz + hd, uLen, vLen, wx, yPeak, wz + hd, uLen, 0f, wx, yPeak, wz - hd, 0f, 0f, -nx, ny, 0f, rr * 0.92f, rg * 0.92f, rb * 0.92f, doubleSided = true)
                // South & North triangular gable walls
                addTriWorld(gableMat, wx - hwIn, yEave, wz + hdIn, wx + hwIn, yEave, wz + hdIn, wx, yPeak, wz + hdIn, gr, gg, gb, doubleSided = true)
                addTriWorld(gableMat, wx + hwIn, yEave, wz - hdIn, wx - hwIn, yEave, wz - hdIn, wx, yPeak, wz - hdIn, gr * 0.94f, gg * 0.94f, gb * 0.94f, doubleSided = true)
                // Ridge beam cap
                addBox(MatId.TIMBER_BARN, lx, yPeak - 0.08f, lz, 0.26f, 0.22f, d + overhang * 2f + 0.14f, r = 0.46f, g = 0.32f, b = 0.22f)
            }
        }

        /** Draped terrain-conforming ground patch with optional organic feathered skirt that merges seamlessly into grass. */
        fun addTerrainPatch(
            mat: MatId,
            xMin: Float, xMax: Float,
            zMin: Float, zMax: Float,
            nx: Int, nz: Int,
            yLift: Float = 0.08f,
            uvScale: Float = 0.28f,
            r: Float = 1f, g: Float = 1f, b: Float = 1f,
            custom: CustomWorldMat = CustomWorldMat.NONE,
            featherEdges: Boolean = false
        ) {
            val bk = bucket(mat, custom, (nx + 1) * (nz + 1))
            val ids = IntArray((nx + 1) * (nz + 1))
            val halfW = (xMax - xMin) * 0.5f
            val halfD = (zMax - zMin) * 0.5f
            val midX = (xMin + xMax) * 0.5f
            val midZ = (zMin + zMax) * 0.5f
            for (iz in 0..nz) {
                val vz = iz.toFloat() / nz
                val lzBase = zMin + (zMax - zMin) * vz
                for (ix in 0..nx) {
                    val vx = ix.toFloat() / nx
                    val lxBase = xMin + (xMax - xMin) * vx
                    // Subtle organic edge undulation & smooth edge skirt dip so sand feathers naturally into meadow grass
                    val edgeDx = kotlin.math.abs(lxBase - midX) / max(0.1f, halfW)
                    val edgeDz = kotlin.math.abs(lzBase - midZ) / max(0.1f, halfD)
                    val edgeDist = max(edgeDx, edgeDz)
                    val wave = sin(lxBase * 0.42f + lzBase * 0.31f) * 0.045f + cos(lxBase * 0.78f - lzBase * 0.55f) * 0.025f
                    val lift = if (featherEdges && edgeDist > 0.80f) {
                        val t = ((edgeDist - 0.80f) / 0.20f).coerceIn(0f, 1f)
                        val sm = t * t * (3f - 2f * t)
                        yLift * (1f - sm) - 0.035f * sm
                    } else {
                        yLift + wave * 0.08f
                    }
                    // Subtle tonal variation (warm hoof-tracked golden sand vs lighter sunlit sand)
                    val tone = 1.0f + wave * 0.85f
                    val lr = lin((r * tone).coerceIn(0f, 1f))
                    val lg = lin((g * tone).coerceIn(0f, 1f))
                    val lb = lin((b * tone).coerceIn(0f, 1f))
                    val y = gy(lxBase, lzBase) + lift
                    ids[iz * (nx + 1) + ix] = bk.pushVert(ox + lxBase, y, oz + lzBase, 0f, 1f, 0f, lxBase * uvScale, lzBase * uvScale, lr, lg, lb)
                }
            }
            for (iz in 0 until nz) {
                for (ix in 0 until nx) {
                    val a = ids[iz * (nx + 1) + ix]
                    val bId = ids[(iz + 1) * (nx + 1) + ix]
                    val c = ids[(iz + 1) * (nx + 1) + ix + 1]
                    val d = ids[iz * (nx + 1) + ix + 1]
                    bk.pushTri(a, bId, c); bk.pushTri(a, c, d)
                }
            }
        }

        /** Oval terrain-conforming fine equestrian riding sand ring with subtle feathered rim. */
        fun addOvalSandRing(
            cx: Float, cz: Float,
            rx: Float, rz: Float,
            segs: Int = 32,
            yLift: Float = 0.105f
        ) {
            val bk = bucket(MatId.DIRT_ROAD, CustomWorldMat.STABLE_SAND, segs * 2 + 2)
            val lrC = lin(0.95f); val lgC = lin(0.87f); val lbC = lin(0.71f)
            val lrR = lin(0.90f); val lgR = lin(0.82f); val lbR = lin(0.66f)
            val ctr = bk.pushVert(ox + cx, gy(cx, cz) + yLift, oz + cz, 0f, 1f, 0f, cx * 0.24f, cz * 0.24f, lrC, lgC, lbC)
            val inner = IntArray(segs) { i ->
                val a = (i.toFloat() / segs) * TWO_PI
                val lx = cx + cos(a) * rx * 0.86f
                val lz = cz + sin(a) * rz * 0.86f
                bk.pushVert(ox + lx, gy(lx, lz) + yLift, oz + lz, 0f, 1f, 0f, lx * 0.24f, lz * 0.24f, lrC, lgC, lbC)
            }
            val outer = IntArray(segs) { i ->
                val a = (i.toFloat() / segs) * TWO_PI
                val lx = cx + cos(a) * (rx * 1.03f)
                val lz = cz + sin(a) * (rz * 1.03f)
                bk.pushVert(ox + lx, gy(lx, lz) + yLift * 0.15f, oz + lz, 0f, 1f, 0f, lx * 0.24f, lz * 0.24f, lrR, lgR, lbR)
            }
            for (i in 0 until segs) {
                val n = (i + 1) % segs
                bk.pushTri(ctr, inner[n], inner[i])
                bk.pushTri(inner[i], inner[n], outer[n])
                bk.pushTri(inner[i], outer[n], outer[i])
            }
        }

        /** Split-rail oak pasture fence run between (x0,z0) and (x1,z1) conforming smoothly to ground slope. */
        fun addFenceRun(
            x0: Float, z0: Float, x1: Float, z1: Float,
            postSpacing: Float = 2.4f,
            whiteWash: Boolean = false
        ) {
            val dx = x1 - x0; val dz = z1 - z0
            val len = sqrt(dx * dx + dz * dz)
            if (len < 0.4f) return
            val steps = max(1, (len / postSpacing).toInt())
            val r = if (whiteWash) 0.94f else 0.72f
            val g = if (whiteWash) 0.92f else 0.56f
            val b = if (whiteWash) 0.87f else 0.40f
            for (i in 0..steps) {
                val t = i.toFloat() / steps
                val px = x0 + dx * t; val pz = z0 + dz * t
                val py = gy(px, pz)
                addBox(MatId.TIMBER_BARN, px, py - 0.25f, pz, 0.16f, 1.48f, 0.16f, r = r * 0.92f, g = g * 0.92f, b = b * 0.92f)
                if (i < steps) {
                    val tNext = (i + 1f) / steps
                    val nx = x0 + dx * tNext; val nz = z0 + dz * tNext
                    val ny = gy(nx, nz)
                    addSegment(MatId.TIMBER_BARN, px, py + 0.52f, pz, nx, ny + 0.52f, nz, 0.055f, 0.055f, 4, r, g, b)
                    addSegment(MatId.TIMBER_BARN, px, py + 1.02f, pz, nx, ny + 1.02f, nz, 0.055f, 0.055f, 4, r, g, b)
                }
            }
        }

        /** Handcrafted 4-wheeled wooden farm carriage / hay wagon with 8-spoked wheels! */
        fun addWoodenHayWagon(cx: Float, cz: Float, rotY: Float = 0f) {
            val yBase = gy(cx, cz)
            val c = cos(rotY); val s = sin(rotY)
            fun lx(a: Float, bb: Float) = cx + a * c - bb * s
            fun lz(a: Float, bb: Float) = cz + a * s + bb * c

            // Wagon chassis deck & slatted wooden sides
            addBox(MatId.TIMBER_BARN, cx, yBase + 0.76f, cz, 1.56f, 0.14f, 2.75f, rotY, 0.62f, 0.45f, 0.28f)
            // Side rails (left & right)
            addBox(MatId.TIMBER_BARN, lx(-0.74f, 0f), yBase + 0.90f, lz(-0.74f, 0f), 0.10f, 0.66f, 2.75f, rotY, 0.68f, 0.50f, 0.32f)
            addBox(MatId.TIMBER_BARN, lx( 0.74f, 0f), yBase + 0.90f, lz( 0.74f, 0f), 0.10f, 0.66f, 2.75f, rotY, 0.68f, 0.50f, 0.32f)
            // Front & back tailboards + driver bench
            addBox(MatId.TIMBER_BARN, lx(0f, -1.32f), yBase + 0.90f, lz(0f, -1.32f), 1.54f, 0.66f, 0.10f, rotY, 0.65f, 0.47f, 0.30f)
            addBox(MatId.TIMBER_BARN, lx(0f,  1.32f), yBase + 0.90f, lz(0f,  1.32f), 1.54f, 0.58f, 0.10f, rotY, 0.65f, 0.47f, 0.30f)
            addBox(MatId.TIMBER_BARN, lx(0f,  1.06f), yBase + 1.48f, lz(0f,  1.06f), 1.48f, 0.12f, 0.36f, rotY, 0.54f, 0.38f, 0.24f)
            // Piled golden hay bales inside the wagon bed!
            addBox(MatId.WHEAT_GOLD, lx(-0.22f, -0.35f), yBase + 0.90f, lz(-0.22f, -0.35f), 0.96f, 0.85f, 1.60f, rotY, 0.96f, 0.85f, 0.48f)
            addBox(MatId.WHEAT_GOLD, lx( 0.24f, -0.25f), yBase + 1.10f, lz( 0.24f, -0.25f), 0.84f, 0.72f, 1.38f, rotY + 0.08f, 0.94f, 0.82f, 0.44f)
            // Twin forward shafts for hitching horses
            for (sx in floatArrayOf(-0.46f, 0.46f)) {
                addSegment(MatId.TIMBER_BARN, lx(sx, 1.32f), yBase + 0.84f, lz(sx, 1.32f), lx(sx * 0.88f, 2.75f), yBase + 0.62f, lz(sx * 0.88f, 2.75f), 0.048f, 0.036f, 5, 0.58f, 0.42f, 0.26f)
            }
            // Front & rear wooden axles
            addSegment(MatId.TIMBER_BARN, lx(-0.92f,  0.86f), yBase + 0.54f, lz(-0.92f,  0.86f), lx(0.92f,  0.86f), yBase + 0.54f, lz(0.92f,  0.86f), 0.055f, 0.055f, 5, 0.42f, 0.30f, 0.20f)
            addSegment(MatId.TIMBER_BARN, lx(-0.92f, -0.88f), yBase + 0.62f, lz(-0.92f, -0.88f), lx(0.92f, -0.88f), yBase + 0.62f, lz(0.92f, -0.88f), 0.060f, 0.060f, 5, 0.42f, 0.30f, 0.20f)
            // 4 Detailed 8-Spoked Wooden Wheels with dark iron rims!
            val wheelSpecs = arrayOf(
                floatArrayOf(-0.88f,  0.86f, 0.52f),
                floatArrayOf( 0.88f,  0.86f, 0.52f),
                floatArrayOf(-0.88f, -0.88f, 0.60f),
                floatArrayOf( 0.88f, -0.88f, 0.60f)
            )
            for (ws in wheelSpecs) {
                val wxL = ws[0]; val wzL = ws[1]; val wr = ws[2]
                val hubX = lx(wxL, wzL); val hubZ = lz(wxL, wzL); val hubY = yBase + wr
                addEllipsoid(MatId.TIMBER_BARN, hubX, hubY, hubZ, 0.10f, 0.10f, 0.10f, 3, 5, 0.44f, 0.32f, 0.22f)
                val spokes = 8
                for (k in 0 until spokes) {
                    val a0 = (k.toFloat() / spokes) * TWO_PI
                    val a1 = ((k + 1f) / spokes) * TWO_PI
                    val r0z = cos(a0) * wr; val r0y = sin(a0) * wr
                    val r1z = cos(a1) * wr; val r1y = sin(a1) * wr
                    val p0x = lx(wxL, wzL + r0z); val p0z = lz(wxL, wzL + r0z)
                    val p1x = lx(wxL, wzL + r1z); val p1z = lz(wxL, wzL + r1z)
                    // Spoke from hub to rim
                    addSegment(MatId.TIMBER_BARN, hubX, hubY, hubZ, p0x, hubY + r0y, p0z, 0.025f, 0.022f, 4, 0.64f, 0.46f, 0.28f)
                    // Iron-bound rim chord
                    addSegment(MatId.CANVAS_COLOR, p0x, hubY + r0y, p0z, p1x, hubY + r1y, p1z, 0.044f, 0.044f, 4, 0.36f, 0.34f, 0.33f)
                }
            }
            addShadowDisc(cx, cz, 2.0f)
        }

        /** Wooden hay bale stack + round hay mound. */
        fun addHayStack(cx: Float, cz: Float, scale: Float = 1.0f) {
            val y0 = gy(cx, cz)
            addBox(MatId.WHEAT_GOLD, cx - 0.55f * scale, y0, cz, 1.05f * scale, 0.72f * scale, 0.85f * scale, 0.12f, 0.96f, 0.86f, 0.48f)
            addBox(MatId.WHEAT_GOLD, cx + 0.52f * scale, y0, cz + 0.10f * scale, 1.05f * scale, 0.72f * scale, 0.85f * scale, -0.08f, 0.94f, 0.83f, 0.44f)
            addBox(MatId.WHEAT_GOLD, cx, y0 + 0.70f * scale, cz + 0.04f * scale, 1.02f * scale, 0.68f * scale, 0.82f * scale, 0.05f, 0.98f, 0.88f, 0.50f)
            addShadowDisc(cx, cz, 1.25f * scale)
        }

        /** Wooden hay feeder crib stuffed with golden hay for grazing horses. */
        fun addHayFeederCrib(cx: Float, cz: Float, rotY: Float = 0f) {
            val y0 = gy(cx, cz)
            addBox(MatId.TIMBER_BARN, cx, y0 + 0.35f, cz, 2.35f, 0.72f, 1.15f, rotY, 0.62f, 0.44f, 0.28f)
            addBox(MatId.WHEAT_GOLD, cx, y0 + 0.78f, cz, 2.15f, 0.58f, 0.98f, rotY, 0.97f, 0.87f, 0.46f)
            val c = cos(rotY); val s = sin(rotY)
            for (sx in floatArrayOf(-1.08f, 1.08f)) {
                for (sz in floatArrayOf(-0.48f, 0.48f)) {
                    val px = cx + sx * c - sz * s
                    val pz = cz + sx * s + sz * c
                    addBox(MatId.TIMBER_BARN, px, y0 - 0.15f, pz, 0.12f, 1.32f, 0.12f, rotY, 0.48f, 0.34f, 0.22f)
                }
            }
            addShadowDisc(cx, cz, 1.5f)
        }

        /** Warm glowing post lantern. */
        fun addLanternPost(lx: Float, lz: Float, height: Float = 2.95f) {
            val y0 = gy(lx, lz)
            addCylinder(MatId.TIMBER_BARN, lx, y0 - 0.2f, lz, 0.10f, 0.075f, height, 6, 0.42f, 0.30f, 0.20f)
            addBox(MatId.CANVAS_COLOR, lx, y0 + height - 0.15f, lz, 0.34f, 0.08f, 0.34f, r = 0.26f, g = 0.26f, b = 0.28f)
            addBox(MatId.CANVAS_COLOR, lx, y0 + height - 0.07f, lz, 0.24f, 0.32f, 0.24f, r = 1.0f, g = 0.90f, b = 0.62f)
            addCylinder(MatId.CANVAS_COLOR, lx, y0 + height + 0.25f, lz, 0.24f, 0.03f, 0.18f, 6, 0.24f, 0.24f, 0.26f)
        }

        /** Lush spreading European shade oak tree. */
        fun addShadeOak(lx: Float, lz: Float, scale: Float = 1.0f) {
            val y0 = gy(lx, lz)
            addCylinder(MatId.TREE_BARK, lx, y0 - 0.35f, lz, 0.40f * scale, 0.22f * scale, 3.3f * scale, 7, 0.72f, 0.58f, 0.46f)
            val cy = y0 + 3.7f * scale
            addEllipsoid(MatId.TREE_LEAVES, lx, cy + 0.6f * scale, lz, 2.25f * scale, 1.75f * scale, 2.15f * scale, 5, 8, 0.78f, 0.96f, 0.68f)
            addEllipsoid(MatId.TREE_LEAVES, lx - 1.15f * scale, cy + 0.05f * scale, lz + 0.65f * scale, 1.55f * scale, 1.25f * scale, 1.50f * scale, 4, 7, 0.72f, 0.92f, 0.62f)
            addEllipsoid(MatId.TREE_LEAVES, lx + 1.20f * scale, cy + 0.15f * scale, lz - 0.55f * scale, 1.60f * scale, 1.30f * scale, 1.55f * scale, 4, 7, 0.84f, 0.98f, 0.70f)
            addShadowDisc(lx, lz, 2.65f * scale)
        }

        fun addWaterRect(x0: Float, z0: Float, x1: Float, z1: Float, ySurf: Float) {
            val need = waterSize + 6 * 5
            if (need > waterArr.size) waterArr = waterArr.copyOf(max(waterArr.size * 2, need))
            fun emit(lx: Float, lz: Float) {
                var o = waterSize
                waterArr[o++] = ox + lx
                waterArr[o++] = ySurf
                waterArr[o++] = oz + lz
                waterArr[o++] = -0.32f
                waterArr[o++] = 0.0f
                waterSize = o
            }
            emit(x0, z0); emit(x0, z1); emit(x1, z1)
            emit(x0, z0); emit(x1, z1); emit(x1, z0)
        }

        fun addShadowDisc(lx: Float, lz: Float, radius: Float, @Suppress("UNUSED_PARAMETER") segs: Int = 10) {
            val need = shadowSize + 30
            if (need > shadowArr.size) shadowArr = shadowArr.copyOf(max(shadowArr.size * 2, need))
            val lx0 = lx - radius; val lx1 = lx + radius
            val lz0 = lz - radius; val lz1 = lz + radius
            val y00 = gy(lx0, lz0) + 0.09f
            val y10 = gy(lx1, lz0) + 0.09f
            val y11 = gy(lx1, lz1) + 0.09f
            val y01 = gy(lx0, lz1) + 0.09f
            val wx0 = ox + lx0; val wx1 = ox + lx1
            val wz0 = oz + lz0; val wz1 = oz + lz1
            fun emit(px: Float, py: Float, pz: Float, u: Float, v: Float) {
                shadowArr[shadowSize++] = px; shadowArr[shadowSize++] = py; shadowArr[shadowSize++] = pz
                shadowArr[shadowSize++] = u; shadowArr[shadowSize++] = v
            }
            emit(wx0, y00, wz0, -1f, -1f); emit(wx1, y10, wz0, 1f, -1f); emit(wx1, y11, wz1, 1f, 1f)
            emit(wx0, y00, wz0, -1f, -1f); emit(wx1, y11, wz1, 1f, 1f); emit(wx0, y01, wz1, -1f, 1f)
        }

        fun build(): WorldHorseStableData {
            val chunks = ArrayList<WorldMatChunk>(finishedChunks.size + buckets.size)
            chunks.addAll(finishedChunks)
            for (b in buckets) {
                if (b.idxCount > 0) chunks.add(toChunk(b))
            }
            return WorldHorseStableData(
                matChunks = chunks,
                shadowVerts = shadowArr.copyOf(shadowSize),
                waterVerts = waterArr.copyOf(waterSize)
            )
        }
    }

    // =========================================================================
    // MASTER ANNO 1800 HORSE STABLES & PASTURE BUILDER ("아노 마구간")
    // =========================================================================
    fun buildHorseStable(): WorldHorseStableData {
        val m = StableMeshBuilder(WorldGeography.HORSE_STABLE_X, WorldGeography.HORSE_STABLE_Z)

        // 1. TERRAIN-CONFORMING SLIGHTLY SANDY EQUESTRIAN STABLE FLOOR (1024px STABLE_SAND PBR!)
        // Soft golden-beige hoof-trodden sand spreading gently across the stable yard, breezeway,
        // carriage & farrier work pads, and grazing approach — organically feathered into the surrounding meadow!
        m.addTerrainPatch(
            MatId.DIRT_ROAD, -18.8f, 17.8f, -12.6f, 6.2f, 18, 10,
            yLift = 0.072f, uvScale = 0.22f,
            r = 0.89f, g = 0.81f, b = 0.66f,
            custom = CustomWorldMat.STABLE_SAND,
            featherEdges = true
        )
        // Brighter finely raked stable sand right in front of the 6 open horse box stalls & breezeway!
        m.addTerrainPatch(
            MatId.DIRT_ROAD, -12.4f, 12.4f, -8.4f, -2.0f, 12, 5,
            yLift = 0.086f, uvScale = 0.26f,
            r = 0.93f, g = 0.85f, b = 0.70f,
            custom = CustomWorldMat.STABLE_SAND,
            featherEdges = true
        )
        // Light sandy hoof-worn apron around the West watering trough & pasture gateway
        m.addTerrainPatch(
            MatId.DIRT_ROAD, -15.4f, -5.8f, 3.0f, 9.2f, 8, 5,
            yLift = 0.068f, uvScale = 0.23f,
            r = 0.86f, g = 0.79f, b = 0.64f,
            custom = CustomWorldMat.STABLE_SAND,
            featherEdges = true
        )
        // Circular / Oval finely raked golden riding-arena sand ring in the southeast pasture!
        m.addOvalSandRing(cx = 3.5f, cz = 9.2f, rx = 6.9f, rz = 4.3f, segs = 32, yLift = 0.102f)

        // 2. GRAND 2-STORY HALF-TIMBERED 6-STALL HORSE STABLE BARN (North side, lx = 0, lz = -10.8)
        run {
            val bx = 0f; val bz = -10.8f
            val bw = 20.6f; val bd = 6.4f
            val yBase = m.gy(bx, bz)
            val wallH = 3.45f
            val hayloftH = 2.15f

            // Deep stone masonry foundation plinth (zero floating on slopes!)
            m.addBox(MatId.STONE_LIGHT, bx, yBase - 1.4f, bz, bw + 0.5f, 2.05f, bd + 0.5f, r = 0.88f, g = 0.86f, b = 0.82f)
            // Back (-Z) and side (West & East) plastered walls with half-timber oak framing
            m.addBox(MatId.WALL_CREAM, bx, yBase + 0.55f, bz - bd * 0.5f + 0.22f, bw, wallH + hayloftH - 0.55f, 0.44f, r = 0.98f, g = 0.94f, b = 0.85f)
            m.addBox(MatId.WALL_CREAM, bx - bw * 0.5f + 0.22f, yBase + 0.55f, bz, 0.44f, wallH + hayloftH - 0.55f, bd, r = 0.96f, g = 0.92f, b = 0.83f)
            m.addBox(MatId.WALL_CREAM, bx + bw * 0.5f - 0.22f, yBase + 0.55f, bz, 0.44f, wallH + hayloftH - 0.55f, bd, r = 0.96f, g = 0.92f, b = 0.83f)
            // Upper 2nd-story hayloft front wall above the 6 open horse stalls (y = yBase + 3.25 .. yBase + 5.60)
            m.addBox(MatId.WALL_CREAM, bx, yBase + 3.25f, bz + bd * 0.5f - 0.22f, bw, 2.35f, 0.44f, r = 0.99f, g = 0.95f, b = 0.86f)
            // Dark oak horizontal timber sill & lintel beams across front & back
            m.addBox(MatId.TIMBER_BARN, bx, yBase + 3.16f, bz + bd * 0.5f + 0.04f, bw + 0.2f, 0.24f, 0.24f, r = 0.44f, g = 0.30f, b = 0.20f)
            m.addBox(MatId.TIMBER_BARN, bx, yBase + 5.42f, bz + bd * 0.5f + 0.04f, bw + 0.2f, 0.22f, 0.24f, r = 0.44f, g = 0.30f, b = 0.20f)
            // Half-timber vertical posts & diagonal braces on upper facade + warm hayloft windows!
            val postXs = floatArrayOf(-10.1f, -6.6f, -3.3f, 0f, 3.3f, 6.6f, 10.1f)
            for (px in postXs) {
                m.addBox(MatId.TIMBER_BARN, px, yBase + 0.45f, bz + bd * 0.5f + 0.03f, 0.24f, 5.15f, 0.24f, r = 0.44f, g = 0.30f, b = 0.20f)
                m.addBox(MatId.TIMBER_BARN, px, yBase + 0.45f, bz - bd * 0.5f - 0.03f, 0.24f, 5.15f, 0.24f, r = 0.44f, g = 0.30f, b = 0.20f)
            }
            // Glowing upper-story windows flanking the hayloft dormer
            for (wx in floatArrayOf(-8.3f, -4.95f, 4.95f, 8.3f)) {
                m.addBox(MatId.TIMBER_BARN, wx, yBase + 3.92f, bz + bd * 0.5f + 0.04f, 1.24f, 1.12f, 0.14f, r = 0.42f, g = 0.29f, b = 0.19f)
                m.addBox(MatId.CANVAS_COLOR, wx, yBase + 4.02f, bz + bd * 0.5f + 0.09f, 1.00f, 0.90f, 0.08f, r = 1.0f, g = 0.90f, b = 0.64f)
            }

            // 6 OPEN ARCH-TOPPED HORSE BOX STALLS (lx centers: -8.25, -4.95, -1.65, +1.65, +4.95, +8.25)
            // Golden straw bedding floor across all 6 stalls + interior stall partitions + Dutch half-doors!
            m.addBox(MatId.WHEAT_GOLD, bx, yBase + 0.04f, bz + 0.45f, bw - 0.9f, 0.22f, bd - 1.1f, r = 0.92f, g = 0.80f, b = 0.44f)
            // Warm dim stall timber ceiling above stalls
            m.addBox(MatId.TIMBER_BARN, bx, yBase + 3.12f, bz, bw - 0.6f, 0.18f, bd - 0.6f, r = 0.40f, g = 0.28f, b = 0.18f)
            // 5 Interior timber stall partition walls between the 6 stalls
            for (divX in floatArrayOf(-6.6f, -3.3f, 0f, 3.3f, 6.6f)) {
                m.addBox(MatId.TIMBER_BARN, divX, yBase + 0.15f, bz + 0.2f, 0.20f, 2.05f, bd - 0.9f, r = 0.56f, g = 0.40f, b = 0.25f)
            }
            // 6 Dutch Half-Doors along front (lz = bz + bd*0.5 = -7.60): lower door closed (y=0.1..1.24), UPPER HALF OPEN!
            val stallXs = floatArrayOf(-8.25f, -4.95f, -1.65f, 1.65f, 4.95f, 8.25f)
            for (sx in stallXs) {
                val doorZ = bz + bd * 0.5f - 0.02f
                // Lower closed Dutch stall half-door with diagonal plank brace & iron strap hinges
                m.addBox(MatId.TIMBER_BARN, sx, yBase + 0.10f, doorZ, 2.86f, 1.16f, 0.14f, r = 0.66f, g = 0.47f, b = 0.28f)
                m.addBox(MatId.TIMBER_BARN, sx, yBase + 1.22f, doorZ, 2.94f, 0.10f, 0.18f, r = 0.46f, g = 0.32f, b = 0.20f) // Top chew rail
                m.addBox(MatId.CANVAS_COLOR, sx - 1.05f, yBase + 0.88f, doorZ + 0.08f, 0.56f, 0.08f, 0.05f, r = 0.26f, g = 0.26f, b = 0.28f)
                m.addBox(MatId.CANVAS_COLOR, sx - 1.05f, yBase + 0.38f, doorZ + 0.08f, 0.56f, 0.08f, 0.05f, r = 0.26f, g = 0.26f, b = 0.28f)
                // Brass nameplate mounted on the lintel above each stall!
                m.addBox(MatId.CANVAS_COLOR, sx, yBase + 3.04f, doorZ + 0.14f, 0.72f, 0.20f, 0.05f, r = 0.94f, g = 0.78f, b = 0.32f)
                // Interior corner hay manger overflowing with golden straw
                m.addBox(MatId.TIMBER_BARN, sx + 0.85f, yBase + 0.80f, bz - 1.95f, 0.82f, 0.44f, 0.65f, r = 0.52f, g = 0.38f, b = 0.24f)
                m.addBox(MatId.WHEAT_GOLD, sx + 0.85f, yBase + 1.15f, bz - 1.95f, 0.74f, 0.26f, 0.56f, r = 0.98f, g = 0.88f, b = 0.48f)
            }

            // FRONT COVERED TIMBER BREEZEWAY PORCH (lz = -7.6 .. -5.2)
            val porchZ = bz + bd * 0.5f + 2.30f // -5.30
            for (px in postXs) {
                val py = m.gy(px, porchZ)
                m.addBox(MatId.STONE_LIGHT, px, py - 0.35f, porchZ, 0.38f, 0.55f, 0.38f, r = 0.84f, g = 0.82f, b = 0.78f)
                m.addBox(MatId.TIMBER_BARN, px, py + 0.18f, porchZ, 0.22f, 2.75f, 0.22f, r = 0.48f, g = 0.34f, b = 0.22f)
                // Angled timber knee braces
                m.addSegment(MatId.TIMBER_BARN, px, py + 2.35f, porchZ, px, py + 2.90f, porchZ - 0.55f, 0.06f, 0.06f, 4, 0.48f, 0.34f, 0.22f)
            }
            // Porch eave beam + sloped terracotta awning roof
            m.addBox(MatId.TIMBER_BARN, bx, yBase + 2.86f, porchZ, bw + 0.3f, 0.22f, 0.24f, r = 0.44f, g = 0.30f, b = 0.20f)
            val wx0 = WorldGeography.HORSE_STABLE_X - bw * 0.5f - 0.35f
            val wx1 = WorldGeography.HORSE_STABLE_X + bw * 0.5f + 0.35f
            val wzTop = WorldGeography.HORSE_STABLE_Z + bz + bd * 0.5f
            val wzBot = WorldGeography.HORSE_STABLE_Z + porchZ + 0.45f
            m.addQuadWorld(
                MatId.ROOF_TERRACOTTA,
                wx0, yBase + 2.90f, wzBot, 0f, 1.4f,
                wx1, yBase + 2.90f, wzBot, 8.2f, 1.4f,
                wx1, yBase + 3.65f, wzTop, 8.2f, 0f,
                wx0, yBase + 3.65f, wzTop, 0f, 0f,
                0f, 0.94f, 0.34f,
                r = 0.95f, g = 0.78f, b = 0.70f,
                doubleSided = true
            )
            // Hanging glowing brass stable lanterns on porch posts (-6.6, 0, +6.6)
            for (lx in floatArrayOf(-6.6f, 0f, 6.6f)) {
                m.addBox(MatId.CANVAS_COLOR, lx, yBase + 2.32f, porchZ + 0.24f, 0.22f, 0.30f, 0.22f, r = 1.0f, g = 0.90f, b = 0.62f)
                m.addBox(MatId.CANVAS_COLOR, lx, yBase + 2.62f, porchZ + 0.24f, 0.28f, 0.08f, 0.28f, r = 0.25f, g = 0.25f, b = 0.27f)
            }
            // Leather Saddle Rack mounted beside West porch end
            m.addBox(MatId.TIMBER_BARN, -9.6f, yBase + 0.1f, porchZ - 0.95f, 1.6f, 0.95f, 0.52f, r = 0.54f, g = 0.38f, b = 0.24f)
            m.addBox(MatId.TIMBER_BARN, -9.95f, yBase + 0.98f, porchZ - 0.95f, 0.58f, 0.26f, 0.62f, r = 0.38f, g = 0.22f, b = 0.14f) // Leather saddle 1
            m.addBox(MatId.TIMBER_BARN, -9.25f, yBase + 0.98f, porchZ - 0.95f, 0.58f, 0.26f, 0.62f, r = 0.44f, g = 0.26f, b = 0.16f) // Leather saddle 2

            // STEEP TERRACOTTA MAIN ROOF + CENTRAL HAYLOFT GABLE DORMER & HOIST PULLEY!
            val yEave = yBase + 5.55f
            m.addGableRoof(MatId.ROOF_TERRACOTTA, MatId.WALL_CREAM, bx, yEave, bz, bw, bd, roofH = 3.65f, overhang = 0.55f, ridgeAlongX = true, rr = 0.98f, rg = 0.80f, rb = 0.72f)
            // Projecting Central Hayloft Dormer (lx = 0, lz = -7.2) with open double hay doors & hoist pulley!
            m.addBox(MatId.WALL_CREAM, 0f, yBase + 3.45f, -7.25f, 3.8f, 2.95f, 1.85f, r = 0.99f, g = 0.95f, b = 0.86f)
            m.addGableRoof(MatId.ROOF_TERRACOTTA, MatId.WALL_CREAM, 0f, yBase + 6.35f, -7.25f, 3.9f, 2.25f, roofH = 1.85f, overhang = 0.45f, ridgeAlongX = false, rr = 0.98f, rg = 0.80f, rb = 0.72f)
            // Open Hayloft Archway packed with golden hay + swung-open wooden double shutter doors!
            m.addBox(MatId.WHEAT_GOLD, 0f, yBase + 3.65f, -6.38f, 1.68f, 1.85f, 0.32f, r = 0.97f, g = 0.86f, b = 0.46f)
            m.addBox(MatId.TIMBER_BARN, -1.16f, yBase + 3.62f, -6.16f, 0.78f, 1.90f, 0.10f, rotY = 0.42f, r = 0.56f, g = 0.38f, b = 0.24f)
            m.addBox(MatId.TIMBER_BARN,  1.16f, yBase + 3.62f, -6.16f, 0.78f, 1.90f, 0.10f, rotY = -0.42f, r = 0.56f, g = 0.38f, b = 0.24f)
            // Projecting Oak Hay-Hoist Beam + Iron Pulley + Suspended Golden Hay Bale!
            m.addBox(MatId.TIMBER_BARN, 0f, yBase + 7.52f, -5.55f, 0.24f, 0.24f, 2.55f, r = 0.44f, g = 0.30f, b = 0.20f)
            m.addCylinder(MatId.CANVAS_COLOR, 0f, yBase + 7.22f, -4.52f, 0.16f, 0.16f, 0.28f, 8, 0.28f, 0.28f, 0.30f)
            m.addSegment(MatId.WHEAT_GOLD, 0f, yBase + 7.22f, -4.52f, 0f, yBase + 5.15f, -4.52f, 0.025f, 0.025f, 4, 0.86f, 0.78f, 0.56f)
            m.addBox(MatId.WHEAT_GOLD, 0f, yBase + 4.45f, -4.52f, 1.05f, 0.72f, 0.82f, rotY = 0.18f, r = 0.98f, g = 0.88f, b = 0.48f)

            // CENTRAL ROOFTOP TIMBER CUPOLA & GOLDEN WEATHERVANE
            val yCup = yEave + 3.25f
            m.addBox(MatId.WALL_CREAM, 0f, yCup, bz, 2.15f, 1.55f, 2.15f, r = 0.98f, g = 0.95f, b = 0.88f)
            for (cx in floatArrayOf(-0.98f, 0.98f)) for (cz in floatArrayOf(-0.98f, 0.98f)) {
                m.addBox(MatId.TIMBER_BARN, cx, yCup, bz + cz, 0.18f, 1.58f, 0.18f, r = 0.44f, g = 0.30f, b = 0.20f)
            }
            m.addBox(MatId.TIMBER_BARN, 0f, yCup + 0.35f, bz, 2.24f, 0.85f, 1.25f, r = 0.34f, g = 0.26f, b = 0.20f)
            m.addBox(MatId.TIMBER_BARN, 0f, yCup + 0.35f, bz, 1.25f, 0.85f, 2.24f, r = 0.34f, g = 0.26f, b = 0.20f)
            m.addCylinder(MatId.ROOF_SLATE, 0f, yCup + 1.52f, bz, 1.62f, 0.06f, 1.85f, 4, 0.48f, 0.56f, 0.64f)
            // Golden weathervane mast + arrow
            m.addCylinder(MatId.CANVAS_COLOR, 0f, yCup + 3.25f, bz, 0.05f, 0.03f, 1.25f, 6, 0.96f, 0.82f, 0.32f)
            m.addBox(MatId.CANVAS_COLOR, 0f, yCup + 4.18f, bz, 1.05f, 0.12f, 0.08f, r = 0.98f, g = 0.84f, b = 0.34f)
            m.addShadowDisc(bx, bz + 1.2f, 11.2f)
        }

        // 3. WEST CARRIAGE & TACK BARN (서쪽 마차고 · 마구 창고) + HANDCRAFTED 4-WHEELED HAY WAGON
        run {
            val cx = -14.8f; val cz = -6.8f
            val y0 = m.gy(cx, cz)
            // Stone base + timber walls (North, West, South) leaving East side wide open for the wagon!
            m.addBox(MatId.STONE_LIGHT, cx, y0 - 1.2f, cz, 5.4f, 1.65f, 7.6f, r = 0.86f, g = 0.84f, b = 0.80f)
            m.addBox(MatId.WALL_CREAM, cx - 2.45f, y0 + 0.40f, cz, 0.42f, 3.05f, 7.4f, r = 0.96f, g = 0.92f, b = 0.84f)
            m.addBox(MatId.WALL_CREAM, cx, y0 + 0.40f, cz - 3.55f, 5.2f, 3.05f, 0.42f, r = 0.96f, g = 0.92f, b = 0.84f)
            m.addBox(MatId.WALL_CREAM, cx, y0 + 0.40f, cz + 3.55f, 5.2f, 3.05f, 0.42f, r = 0.96f, g = 0.92f, b = 0.84f)
            // Front East support timber posts
            for (pz in floatArrayOf(cz - 3.45f, cz, cz + 3.45f)) {
                m.addBox(MatId.TIMBER_BARN, cx + 2.45f, y0 + 0.35f, pz, 0.24f, 3.15f, 0.24f, r = 0.46f, g = 0.32f, b = 0.20f)
            }
            m.addGableRoof(MatId.ROOF_TERRACOTTA, MatId.WALL_CREAM, cx, y0 + 3.45f, cz, 5.4f, 7.6f, roofH = 2.15f, overhang = 0.45f, ridgeAlongX = false, rr = 0.96f, rg = 0.78f, rb = 0.70f)
            // Handcrafted 4-wheeled wooden hay wagon parked right beside/emerging from the carriage shed!
            m.addWoodenHayWagon(cx + 1.0f, cz + 0.6f, rotY = PI.toFloat() * 0.5f)
            // Stacked golden hay bales & wooden barrels outside the carriage shed
            m.addHayStack(-15.5f, -1.8f, 1.05f)
            m.addCylinder(MatId.TIMBER_BARN, -12.6f, m.gy(-12.6f, -2.2f), -2.2f, 0.34f, 0.32f, 0.88f, 8, 0.58f, 0.42f, 0.26f)
            m.addCylinder(MatId.TIMBER_BARN, -11.9f, m.gy(-11.9f, -2.5f), -2.5f, 0.32f, 0.30f, 0.84f, 8, 0.54f, 0.39f, 0.24f)
            m.addShadowDisc(cx, cz, 4.4f)
        }

        // 4. EAST FARRIER & HORSESHOEING SMITHY (동쪽 장제사 편자 대장간)
        run {
            val fx = 14.6f; val fz = -6.6f
            val y0 = m.gy(fx, fz)
            // Stone base + East masonry forge wall + tall brick chimney
            m.addBox(MatId.STONE_LIGHT, fx, y0 - 1.2f, fz, 5.4f, 1.60f, 7.2f, r = 0.85f, g = 0.83f, b = 0.80f)
            m.addBox(MatId.STONE_LIGHT, fx + 2.35f, y0 + 0.35f, fz, 0.62f, 3.05f, 7.0f, r = 0.82f, g = 0.80f, b = 0.76f)
            m.addBox(MatId.STONE_LIGHT, fx, y0 + 0.35f, fz - 3.35f, 5.2f, 3.05f, 0.48f, r = 0.84f, g = 0.82f, b = 0.78f)
            // Tall red-brick smithy chimney rising above the roof
            m.addBox(MatId.CHIMNEY_BRICK, fx + 2.25f, y0 + 0.4f, fz - 1.4f, 1.15f, 6.85f, 1.15f, r = 0.88f, g = 0.52f, b = 0.44f)
            m.addBox(MatId.STONE_LIGHT, fx + 2.25f, y0 + 7.20f, fz - 1.4f, 1.32f, 0.22f, 1.32f, r = 0.78f, g = 0.76f, b = 0.74f)
            // Glowing Stone Forge Hearth & Ember Bed!
            m.addBox(MatId.STONE_LIGHT, fx + 1.45f, y0 + 0.35f, fz - 1.4f, 1.45f, 1.05f, 1.65f, r = 0.72f, g = 0.70f, b = 0.68f)
            m.addBox(MatId.CANVAS_COLOR, fx + 1.32f, y0 + 1.36f, fz - 1.4f, 0.92f, 0.22f, 1.05f, r = 1.0f, g = 0.46f, b = 0.12f)
            // Open West-facing timber posts + gabled terracotta roof
            for (pz in floatArrayOf(fz - 3.25f, fz, fz + 3.25f)) {
                m.addBox(MatId.TIMBER_BARN, fx - 2.35f, y0 + 0.35f, pz, 0.24f, 3.10f, 0.24f, r = 0.44f, g = 0.30f, b = 0.20f)
            }
            m.addBox(MatId.TIMBER_BARN, fx + 2.35f, y0 + 0.35f, fz + 3.25f, 0.24f, 3.10f, 0.24f, r = 0.44f, g = 0.30f, b = 0.20f)
            m.addGableRoof(MatId.ROOF_TERRACOTTA, MatId.TIMBER_BARN, fx, y0 + 3.40f, fz, 5.4f, 7.2f, roofH = 2.05f, overhang = 0.45f, ridgeAlongX = false, rr = 0.94f, rg = 0.76f, rb = 0.68f)
            // Farrier's Iron Anvil on a thick Oak Stump + Quenching Water Barrel
            m.addCylinder(MatId.TREE_BARK, fx - 0.15f, y0 + 0.35f, fz + 0.35f, 0.36f, 0.34f, 0.74f, 8, 0.62f, 0.46f, 0.32f)
            m.addBox(MatId.CANVAS_COLOR, fx - 0.15f, y0 + 1.08f, fz + 0.35f, 0.82f, 0.32f, 0.36f, r = 0.28f, g = 0.30f, b = 0.34f)
            m.addCylinder(MatId.TIMBER_BARN, fx + 0.85f, y0 + 0.35f, fz + 1.45f, 0.38f, 0.36f, 0.85f, 8, 0.54f, 0.38f, 0.24f)
            // Horse Hitching Rail right outside the Farrier's Forge (lx = 11.4, lz = -5.4)
            val hy = m.gy(11.4f, -5.4f)
            m.addBox(MatId.TIMBER_BARN, 11.4f, hy - 0.2f, -6.9f, 0.16f, 1.38f, 0.16f, r = 0.52f, g = 0.38f, b = 0.24f)
            m.addBox(MatId.TIMBER_BARN, 11.4f, hy - 0.2f, -3.9f, 0.16f, 1.38f, 0.16f, r = 0.52f, g = 0.38f, b = 0.24f)
            m.addSegment(MatId.TIMBER_BARN, 11.4f, hy + 1.06f, -6.9f, 11.4f, hy + 1.06f, -3.9f, 0.06f, 0.06f, 5, 0.58f, 0.42f, 0.26f)
            m.addShadowDisc(fx, fz, 4.2f)
        }

        // 5. LONG STONE & TIMBER HORSE WATERING TROUGH WITH LIVE ANIMATED WATER! (lx = -10.5, lz = +4.8)
        run {
            val tx = -10.5f; val tz = 4.8f
            val y0 = m.gy(tx, tz)
            // Dressed stone trough basin (5.2u long x 1.35u wide)
            m.addBox(MatId.STONE_LIGHT, tx, y0 - 0.35f, tz, 5.2f, 0.72f, 1.38f, r = 0.86f, g = 0.84f, b = 0.80f)
            // Raised outer stone walls around the water cavity
            m.addBox(MatId.STONE_LIGHT, tx, y0 + 0.35f, tz - 0.59f, 5.2f, 0.62f, 0.20f, r = 0.90f, g = 0.88f, b = 0.84f)
            m.addBox(MatId.STONE_LIGHT, tx, y0 + 0.35f, tz + 0.59f, 5.2f, 0.62f, 0.20f, r = 0.90f, g = 0.88f, b = 0.84f)
            m.addBox(MatId.STONE_LIGHT, tx - 2.50f, y0 + 0.35f, tz, 0.20f, 0.62f, 1.38f, r = 0.90f, g = 0.88f, b = 0.84f)
            m.addBox(MatId.STONE_LIGHT, tx + 2.50f, y0 + 0.35f, tz, 0.20f, 0.62f, 1.38f, r = 0.90f, g = 0.88f, b = 0.84f)
            // Shimmering live animated freshwater surface inside the trough!
            m.addWaterRect(tx - 2.42f, tz - 0.50f, tx + 2.42f, tz + 0.50f, y0 + 0.84f)
            // Rustic Timber Well Hand-Pump Post feeding the West end of the trough
            m.addBox(MatId.TIMBER_BARN, tx - 2.95f, y0 - 0.2f, tz, 0.38f, 1.85f, 0.38f, r = 0.52f, g = 0.38f, b = 0.24f)
            m.addBox(MatId.CANVAS_COLOR, tx - 2.55f, y0 + 1.24f, tz, 0.52f, 0.12f, 0.14f, r = 0.30f, g = 0.32f, b = 0.34f)
            m.addSegment(MatId.CANVAS_COLOR, tx - 3.12f, y0 + 1.36f, tz, tx - 3.55f, y0 + 1.05f, tz, 0.035f, 0.030f, 4, 0.30f, 0.32f, 0.34f)
            m.addShadowDisc(tx, tz, 2.8f)
        }

        // 6. HAY FEEDER CRIBS & STACKED HAY BALES IN THE PASTURE
        m.addHayFeederCrib(-12.2f, 10.6f, rotY = 0.22f)
        m.addHayFeederCrib(13.8f, 6.2f, rotY = -0.35f)
        m.addHayStack(14.5f, 1.5f, 1.15f)
        m.addHayStack(-5.2f, 13.0f, 0.95f)

        // 7. WHITEWASHED OVAL EXERCISING / TROTTING RING FENCE (centered at lx = +3.5, lz = +9.2, rx = 6.9, rz = 4.3)
        run {
            val rcx = 3.5f; val rcz = 9.2f; val rx = 6.95f; val rz = 4.35f
            val segs = 22
            for (i in 0 until segs) {
                // Leave a clean 1-segment riding entrance gate open on the North side facing the barn!
                if (i == 16) continue
                val a0 = (i.toFloat() / segs) * TWO_PI
                val a1 = ((i + 1).toFloat() / segs) * TWO_PI
                val x0 = rcx + cos(a0) * rx; val z0 = rcz + sin(a0) * rz
                val x1 = rcx + cos(a1) * rx; val z1 = rcz + sin(a1) * rz
                val y0 = m.gy(x0, z0); val y1 = m.gy(x1, z1)
                m.addBox(MatId.TIMBER_BARN, x0, y0 - 0.2f, z0, 0.14f, 1.32f, 0.14f, r = 0.94f, g = 0.92f, b = 0.87f)
                m.addSegment(MatId.TIMBER_BARN, x0, y0 + 0.56f, z0, x1, y1 + 0.56f, z1, 0.048f, 0.048f, 4, 0.96f, 0.94f, 0.89f)
                m.addSegment(MatId.TIMBER_BARN, x0, y0 + 1.02f, z0, x1, y1 + 1.02f, z1, 0.048f, 0.048f, 4, 0.96f, 0.94f, 0.89f)
            }
            // Extra gate end post
            val aEnd = (17f / segs) * TWO_PI
            val gx = rcx + cos(aEnd) * rx; val gz = rcz + sin(aEnd) * rz
            m.addBox(MatId.TIMBER_BARN, gx, m.gy(gx, gz) - 0.2f, gz, 0.16f, 1.44f, 0.16f, r = 0.94f, g = 0.92f, b = 0.87f)
        }

        // 8. FULL SPLIT-RAIL OAK PERIMETER PADDOCK FENCE + WEST RANCH ENTRANCE ARCH!
        // North perimeter fence behind barn/sheds
        m.addFenceRun(-18.5f, -14.8f, 18.5f, -14.8f)
        // East perimeter fence
        m.addFenceRun(18.5f, -14.8f, 18.5f, 14.8f)
        // South perimeter fence
        m.addFenceRun(18.5f, 14.8f, -18.5f, 14.8f)
        // West perimeter fence split cleanly at the West Entrance Arch (lz ∈ [-1.8, +3.2])
        m.addFenceRun(-18.5f, -14.8f, -18.5f, -1.8f)
        m.addFenceRun(-18.5f, 3.2f, -18.5f, 14.8f)

        // West Stone-Pier Timber Ranch Entrance Arch ("아노 마구간" main gateway facing South Avenue!)
        run {
            val gx = -18.5f; val gzMid = 0.7f
            val yN = m.gy(gx, -1.8f); val yS = m.gy(gx, 3.2f)
            val yTop = max(yN, yS) + 3.65f
            // Twin stone masonry gate piers with timber posts
            m.addBox(MatId.STONE_LIGHT, gx, yN - 0.6f, -1.8f, 0.95f, 2.85f, 0.95f, r = 0.88f, g = 0.86f, b = 0.82f)
            m.addBox(MatId.STONE_LIGHT, gx, yS - 0.6f,  3.2f, 0.95f, 2.85f, 0.95f, r = 0.88f, g = 0.86f, b = 0.82f)
            m.addBox(MatId.TIMBER_BARN, gx, yN + 2.15f, -1.8f, 0.34f, 1.70f, 0.34f, r = 0.48f, g = 0.34f, b = 0.22f)
            m.addBox(MatId.TIMBER_BARN, gx, yS + 2.15f,  3.2f, 0.34f, 1.70f, 0.34f, r = 0.48f, g = 0.34f, b = 0.22f)
            // Overhead timber ranch lintel + pitched terracotta mini-gable roof + golden horseshoe emblem!
            m.addBox(MatId.TIMBER_BARN, gx, yTop, gzMid, 0.42f, 0.36f, 5.8f, r = 0.46f, g = 0.32f, b = 0.20f)
            m.addGableRoof(MatId.ROOF_TERRACOTTA, MatId.TIMBER_BARN, gx, yTop + 0.32f, gzMid, 1.45f, 5.8f, roofH = 1.05f, overhang = 0.25f, ridgeAlongX = false, rr = 0.96f, rg = 0.78f, rb = 0.70f)
            m.addBox(MatId.CANVAS_COLOR, gx - 0.24f, yTop + 0.04f, gzMid, 0.08f, 0.42f, 1.15f, r = 0.96f, g = 0.80f, b = 0.30f) // Signboard plaque
            // Warm glowing gate pier lanterns
            m.addBox(MatId.CANVAS_COLOR, gx - 0.56f, yN + 2.35f, -1.8f, 0.24f, 0.32f, 0.24f, r = 1.0f, g = 0.90f, b = 0.62f)
            m.addBox(MatId.CANVAS_COLOR, gx - 0.56f, yS + 2.35f,  3.2f, 0.24f, 0.32f, 0.24f, r = 1.0f, g = 0.90f, b = 0.62f)
            // Open double wooden ranch gates swung warmly inward
            m.addBox(MatId.TIMBER_BARN, gx + 1.05f, yN + 0.22f, -1.55f, 1.85f, 1.10f, 0.12f, rotY = -0.35f, r = 0.66f, g = 0.48f, b = 0.30f)
            m.addBox(MatId.TIMBER_BARN, gx + 1.05f, yS + 0.22f,  2.95f, 1.85f, 1.10f, 0.12f, rotY =  0.35f, r = 0.66f, g = 0.48f, b = 0.30f)
        }

        // 9. SHADE OAKS & YARD LANTERNS
        m.addShadeOak(-16.2f, 12.2f, 1.08f)
        m.addShadeOak( 16.0f, 12.6f, 1.12f)
        m.addShadeOak(-16.6f, -12.6f, 0.95f)
        m.addShadeOak( 16.4f, -12.4f, 0.98f)
        m.addLanternPost(-5.8f, 2.8f, 2.85f)
        m.addLanternPost( 9.8f, 2.8f, 2.85f)

        return m.build()
    }
}
