package com.example.anno3d

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * World-space anchor describing an active volcanic caldera, central lava fountain vent,
 * flank fumaroles, and coastal lava-entry hydrothermal steam zones for real-time GPU eruption FX.
 */
data class VolcanoFxAnchor(
    val id: String,
    val cx: Float,
    val cy: Float,
    val cz: Float,
    val calderaRadius: Float,
    val plumeHeight: Float,
    val fumaroles: List<FloatArray>,     // each = [x, y, z, scale]
    val coastalSteams: List<FloatArray>, // each = [x, y, z, scale]
    val secondaryVents: List<FloatArray> = emptyList() // each = [x, y, z, radius]
)

data class WorldVolcanoMeshData(
    val matChunks: List<WorldMatChunk>,
    val shadowVerts: FloatArray
)

/**
 * Ultra-Precision 3D Volcanic Geology & Megastructure Builder for all active volcanic islands
 * ("이그니스 화산섬", "태양불 화산 무인도", "붉은 칼데라 무인도"):
 *
 *  - Live-flowing 36x7 subdivided incandescent 3D Caldera Magma Lakes (`CustomWorldMat.SMELTER_MOLTEN`)
 *    with 18 fractured dark pahoehoe basalt crust plates & triple erupting spatter vents
 *  - 6–8 steep 3D inner-caldera molten Lavafalls & glowing magma feeder dikes
 *  - 44-segment terrain-hugging downhill-flowing 3D Lava Rivers with crisp UV tiling,
 *    continuous sculpted dark jagged basalt levees, natural cooled lava-tube crust bridges,
 *    and glowing coastal lava deltas
 *  - Monumental stepped 6-sided Hexagonal Columnar Basalt Cliff Organ-Pipes (corrected outward normals!)
 *    ringing the jagged caldera crown, inner slump benches, radial knife-edge volcanic dikes,
 *    and Reynisfjara-style coastal basalt colonnades & natural volcanic sea arches
 *  - Parasitic flank cinder cones, multi-layered sulfur/silica solfatara fumarole chimneys,
 *    angular obsidian boulder talus screes, and charred ash-fringe deadwood snags
 */
object WorldVolcanoBuilder {

    private const val VERTEX_FLOATS = 11
    private const val TWO_PI = (PI * 2.0).toFloat()
    private const val MAX_VERTS = 24000

    private val SRGB_LUT = FloatArray(257) { i -> (i / 256f).pow(2.2f) }
    private fun lin(c: Float): Float {
        if (c <= 0f) return 0f
        if (c >= 1f) return 1f
        val f = c * 256f
        val i = f.toInt()
        val v0 = SRGB_LUT[i]
        return v0 + (SRGB_LUT[i + 1] - v0) * (f - i)
    }

    private class VolcanoMeshBuf {
        private class Bucket(val mat: MatId, val custom: CustomWorldMat) {
            var verts = FloatArray(512 * VERTEX_FLOATS)
            var vertCount = 0
            var indices = ShortArray(1024)
            var idxCount = 0
            var minX = Float.POSITIVE_INFINITY; var maxX = Float.NEGATIVE_INFINITY
            var minY = Float.POSITIVE_INFINITY; var maxY = Float.NEGATIVE_INFINITY
            var minZ = Float.POSITIVE_INFINITY; var maxZ = Float.NEGATIVE_INFINITY

            fun ensure(addV: Int, addI: Int) {
                val needV = (vertCount + addV) * VERTEX_FLOATS
                if (needV > verts.size) {
                    var n = verts.size * 2
                    while (n < needV) n *= 2
                    verts = verts.copyOf(n)
                }
                val needI = idxCount + addI
                if (needI > indices.size) {
                    var n = indices.size * 2
                    while (n < needI) n *= 2
                    indices = indices.copyOf(n)
                }
            }

            fun pushVert(
                px: Float, py: Float, pz: Float,
                nx: Float, ny: Float, nz: Float,
                u: Float, v: Float,
                lr: Float, lg: Float, lb: Float
            ): Int {
                val id = vertCount++
                val o = id * VERTEX_FLOATS
                verts[o] = px; verts[o + 1] = py; verts[o + 2] = pz
                verts[o + 3] = nx; verts[o + 4] = ny; verts[o + 5] = nz
                verts[o + 6] = u; verts[o + 7] = v
                verts[o + 8] = lr; verts[o + 9] = lg; verts[o + 10] = lb
                if (px < minX) minX = px; if (px > maxX) maxX = px
                if (py < minY) minY = py; if (py > maxY) maxY = py
                if (pz < minZ) minZ = pz; if (pz > maxZ) maxZ = pz
                return id
            }

            fun pushTri(a: Int, b: Int, c: Int) {
                indices[idxCount++] = a.toShort()
                indices[idxCount++] = b.toShort()
                indices[idxCount++] = c.toShort()
            }

            fun flushTo(out: MutableList<WorldMatChunk>) {
                if (idxCount <= 0) return
                val cx = (minX + maxX) * 0.5f
                val cy = (minY + maxY) * 0.5f
                val cz = (minZ + maxZ) * 0.5f
                val dx = (maxX - minX) * 0.5f
                val dy = (maxY - minY) * 0.5f
                val dz = (maxZ - minZ) * 0.5f
                val rad = sqrt(dx * dx + dy * dy + dz * dz) + 4f
                out.add(
                    WorldMatChunk(
                        mat = mat,
                        verts = verts.copyOf(vertCount * VERTEX_FLOATS),
                        indices = indices.copyOf(idxCount),
                        cx = cx, cy = cy, cz = cz, radius = rad,
                        customMat = custom
                    )
                )
                vertCount = 0; idxCount = 0
                minX = Float.POSITIVE_INFINITY; maxX = Float.NEGATIVE_INFINITY
                minY = Float.POSITIVE_INFINITY; maxY = Float.NEGATIVE_INFINITY
                minZ = Float.POSITIVE_INFINITY; maxZ = Float.NEGATIVE_INFINITY
            }
        }

        private val buckets = LinkedHashMap<Int, Bucket>(8)
        private val finished = ArrayList<WorldMatChunk>(32)
        private var shadowArr = FloatArray(1024 * 30)
        private var shadowPos = 0

        private fun bucket(mat: MatId, custom: CustomWorldMat, addV: Int): Bucket {
            val key = (custom.ordinal shl 8) or mat.ordinal
            val b = buckets.getOrPut(key) { Bucket(mat, custom) }
            if (b.vertCount + addV > MAX_VERTS) b.flushTo(finished)
            return b
        }

        fun flushIsland() {
            for (b in buckets.values) b.flushTo(finished)
        }

        fun addQuad(
            mat: MatId,
            x0: Float, y0: Float, z0: Float, u0: Float, v0: Float,
            x1: Float, y1: Float, z1: Float, u1: Float, v1: Float,
            x2: Float, y2: Float, z2: Float, u2: Float, v2: Float,
            x3: Float, y3: Float, z3: Float, u3: Float, v3: Float,
            r: Float, g: Float, b: Float,
            custom: CustomWorldMat = CustomWorldMat.NONE
        ) {
            val ux = x1 - x0; val uy = y1 - y0; val uz = z1 - z0
            val vx = x2 - x0; val vy = y2 - y0; val vz = z2 - z0
            var nx = uy * vz - uz * vy; var ny = uz * vx - ux * vz; var nz = ux * vy - uy * vx
            val len = max(1e-5f, sqrt(nx * nx + ny * ny + nz * nz))
            nx /= len; ny /= len; nz /= len
            val bk = bucket(mat, custom, 4)
            bk.ensure(4, 6)
            val lr = lin(r); val lg = lin(g); val lb = lin(b)
            val i0 = bk.pushVert(x0, y0, z0, nx, ny, nz, u0, v0, lr, lg, lb)
            val i1 = bk.pushVert(x1, y1, z1, nx, ny, nz, u1, v1, lr, lg, lb)
            val i2 = bk.pushVert(x2, y2, z2, nx, ny, nz, u2, v2, lr, lg, lb)
            val i3 = bk.pushVert(x3, y3, z3, nx, ny, nz, u3, v3, lr, lg, lb)
            bk.pushTri(i0, i1, i2); bk.pushTri(i0, i2, i3)
        }

        fun addQuadGrad(
            mat: MatId,
            x0: Float, y0: Float, z0: Float, u0: Float, v0: Float, r0: Float, g0: Float, b0: Float,
            x1: Float, y1: Float, z1: Float, u1: Float, v1: Float, r1: Float, g1: Float, b1: Float,
            x2: Float, y2: Float, z2: Float, u2: Float, v2: Float, r2: Float, g2: Float, b2: Float,
            x3: Float, y3: Float, z3: Float, u3: Float, v3: Float, r3: Float, g3: Float, b3: Float,
            custom: CustomWorldMat = CustomWorldMat.NONE
        ) {
            val ux = x1 - x0; val uy = y1 - y0; val uz = z1 - z0
            val vx = x2 - x0; val vy = y2 - y0; val vz = z2 - z0
            var nx = uy * vz - uz * vy; var ny = uz * vx - ux * vz; var nz = ux * vy - uy * vx
            val len = max(1e-5f, sqrt(nx * nx + ny * ny + nz * nz))
            nx /= len; ny /= len; nz /= len
            val bk = bucket(mat, custom, 4)
            bk.ensure(4, 6)
            val i0 = bk.pushVert(x0, y0, z0, nx, ny, nz, u0, v0, lin(r0), lin(g0), lin(b0))
            val i1 = bk.pushVert(x1, y1, z1, nx, ny, nz, u1, v1, lin(r1), lin(g1), lin(b1))
            val i2 = bk.pushVert(x2, y2, z2, nx, ny, nz, u2, v2, lin(r2), lin(g2), lin(b2))
            val i3 = bk.pushVert(x3, y3, z3, nx, ny, nz, u3, v3, lin(r3), lin(g3), lin(b3))
            bk.pushTri(i0, i1, i2); bk.pushTri(i0, i2, i3)
        }

        fun addTri(
            mat: MatId,
            x0: Float, y0: Float, z0: Float, u0: Float, v0: Float,
            x1: Float, y1: Float, z1: Float, u1: Float, v1: Float,
            x2: Float, y2: Float, z2: Float, u2: Float, v2: Float,
            r: Float, g: Float, b: Float,
            custom: CustomWorldMat = CustomWorldMat.NONE
        ) {
            val ux = x1 - x0; val uy = y1 - y0; val uz = z1 - z0
            val vx = x2 - x0; val vy = y2 - y0; val vz = z2 - z0
            var nx = uy * vz - uz * vy; var ny = uz * vx - ux * vz; var nz = ux * vy - uy * vx
            val len = max(1e-5f, sqrt(nx * nx + ny * ny + nz * nz))
            nx /= len; ny /= len; nz /= len
            val bk = bucket(mat, custom, 3)
            bk.ensure(3, 3)
            val lr = lin(r); val lg = lin(g); val lb = lin(b)
            val i0 = bk.pushVert(x0, y0, z0, nx, ny, nz, u0, v0, lr, lg, lb)
            val i1 = bk.pushVert(x1, y1, z1, nx, ny, nz, u1, v1, lr, lg, lb)
            val i2 = bk.pushVert(x2, y2, z2, nx, ny, nz, u2, v2, lr, lg, lb)
            bk.pushTri(i0, i1, i2)
        }

        /**
         * Sculpted polygonal basalt prism / hexagonal column (authentic Giant's Causeway / Reynisfjara
         * volcanic cliff pipe) with TRUE outward-pointing normals, bottom-to-top AO shading,
         * optional lean, and chiseled beveled top fracture cap.
         */
        fun addBasaltColumn(
            cx: Float, y0: Float, cz: Float,
            radBot: Float, radTop: Float, height: Float,
            sides: Int = 6,
            rotY: Float = 0f,
            leanX: Float = 0f, leanZ: Float = 0f,
            r: Float = 0.22f, g: Float = 0.21f, b: Float = 0.22f,
            mat: MatId = MatId.STONE_LIGHT,
            custom: CustomWorldMat = CustomWorldMat.NONE,
            capTop: Boolean = true,
            botHeatR: Float = 0f, botHeatG: Float = 0f
        ) {
            val y1 = y0 + height
            val tx = cx + leanX; val tz = cz + leanZ
            val vScale = max(0.35f, height * 0.14f)
            for (i in 0 until sides) {
                val a0 = rotY + TWO_PI * i / sides
                val a1 = rotY + TWO_PI * (i + 1) / sides
                val c0 = cos(a0); val s0 = sin(a0)
                val c1 = cos(a1); val s1 = sin(a1)
                val sh = 0.84f + 0.22f * (c0 * 0.5f + 0.5f)
                val x00 = cx + c0 * radBot; val z00 = cz + s0 * radBot
                val x01 = cx + c1 * radBot; val z01 = cz + s1 * radBot
                val x10 = tx + c0 * radTop; val z10 = tz + s0 * radTop
                val x11 = tx + c1 * radTop; val z11 = tz + s1 * radTop
                val rb = (r * sh * 0.74f + botHeatR).coerceIn(0f, 1f)
                val gb = (g * sh * 0.74f + botHeatG).coerceIn(0f, 1f)
                val bb = (b * sh * 0.74f).coerceIn(0f, 1f)
                val rt = (r * sh * 1.08f).coerceIn(0f, 1f)
                val gt = (g * sh * 1.08f).coerceIn(0f, 1f)
                val bt = (b * sh * 1.08f).coerceIn(0f, 1f)
                // Outward CCW winding: (bot0 -> top0 -> top1 -> bot1) yields outward normal (+c, ~0, +s)!
                addQuadGrad(
                    mat,
                    x00, y0, z00, i * 0.55f, 0f, rb, gb, bb,
                    x10, y1, z10, i * 0.55f, vScale, rt, gt, bt,
                    x11, y1, z11, (i + 1) * 0.55f, vScale, rt, gt, bt,
                    x01, y0, z01, (i + 1) * 0.55f, 0f, rb, gb, bb,
                    custom
                )
                if (capTop && radTop > 0.25f) {
                    val topLift = height * 0.055f + (i % 2) * 0.35f
                    addTri(
                        mat,
                        tx, y1 + topLift, tz, 0.5f, 0.5f,
                        x11, y1, z11, 0.5f + c1 * 0.45f, 0.5f + s1 * 0.45f,
                        x10, y1, z10, 0.5f + c0 * 0.45f, 0.5f + s0 * 0.45f,
                        (r * 1.18f).coerceIn(0f, 1f),
                        (g * 1.15f).coerceIn(0f, 1f),
                        (b * 1.12f).coerceIn(0f, 1f),
                        custom
                    )
                }
            }
        }

        /** Adds a monumental stepped cluster of 6–10 interlocking hexagonal columnar basalt organ-pipes. */
        fun addColumnarBasaltCluster(
            cx: Float, cz: Float,
            baseRadius: Float, maxH: Float,
            seed: Int,
            scoriaTint: Boolean = false,
            magmaUnderGlow: Boolean = false
        ) {
            val baseY = WorldGeography.renderedTerrainY(cx, cz) - 7.5f
            val count = 6 + (abs(seed) % 4)
            val br = if (scoriaTint) 0.34f else 0.20f
            val bg = if (scoriaTint) 0.17f else 0.195f
            val bb = if (scoriaTint) 0.13f else 0.21f
            val hr = if (magmaUnderGlow) 0.22f else 0f
            val hg = if (magmaUnderGlow) 0.06f else 0f
            // Central tallest hexagonal spire
            addBasaltColumn(
                cx, baseY, cz,
                radBot = baseRadius * 0.54f, radTop = baseRadius * 0.40f, height = maxH,
                sides = 6, rotY = (seed * 0.37f),
                leanX = sin(seed * 1.1f) * maxH * 0.065f,
                leanZ = cos(seed * 1.3f) * maxH * 0.065f,
                r = br, g = bg, b = bb, botHeatR = hr, botHeatG = hg
            )
            // Tightly packed surrounding stepped hexagonal organ-pipe columns
            for (k in 0 until count) {
                val a = (TWO_PI * k / count) + (seed % 7) * 0.22f
                val dist = baseRadius * (0.62f + (k % 2) * 0.26f)
                val px = cx + cos(a) * dist
                val pz = cz + sin(a) * dist
                val py = WorldGeography.renderedTerrainY(px, pz) - 7.0f
                val hScale = 0.42f + ((abs(seed * 31 + k * 17) % 100) / 100f) * 0.50f
                val colR = baseRadius * (0.32f + (k % 3) * 0.07f)
                addBasaltColumn(
                    px, py, pz,
                    radBot = colR, radTop = colR * 0.84f, height = maxH * hScale,
                    sides = 6, rotY = a * 0.5f,
                    leanX = cos(a) * maxH * 0.055f, leanZ = sin(a) * maxH * 0.055f,
                    r = br * (0.88f + (k % 3) * 0.08f),
                    g = bg * (0.88f + (k % 3) * 0.08f),
                    b = bb * (0.90f + (k % 3) * 0.07f),
                    botHeatR = hr * 0.8f, botHeatG = hg * 0.8f
                )
            }
            addShadow(cx, max(WorldGeography.renderedTerrainY(cx, cz), 0.3f) + 0.35f, cz, baseRadius * 1.75f, 0.48f)
        }

        /** Adds a protruding knife-edge volcanic basalt dike fin running radially down a steep barranco rib. */
        fun addRadialDikeWall(
            cx: Float, cz: Float,
            ang: Float, r0: Float, r1: Float,
            thickness: Float, peakH: Float,
            seed: Int
        ) {
            val steps = 6
            val cosA = cos(ang); val sinA = sin(ang)
            val px = -sinA; val pz = cosA
            for (i in 0 until steps) {
                val t0 = i.toFloat() / steps
                val t1 = (i + 1).toFloat() / steps
                val ra = r0 + (r1 - r0) * t0
                val rb = r0 + (r1 - r0) * t1
                val mx0 = cx + cosA * ra; val mz0 = cz + sinA * ra
                val mx1 = cx + cosA * rb; val mz1 = cz + sinA * rb
                val gy0 = WorldGeography.renderedTerrainY(mx0, mz0)
                val gy1 = WorldGeography.renderedTerrainY(mx1, mz1)
                if (gy0 < 8f && gy1 < 8f) continue
                val env0 = sin(t0 * PI.toFloat()).coerceIn(0.25f, 1f)
                val env1 = sin(t1 * PI.toFloat()).coerceIn(0.25f, 1f)
                val h0 = peakH * env0 * (0.85f + 0.28f * sin(i * 2.1f + seed))
                val h1 = peakH * env1 * (0.85f + 0.28f * sin((i + 1) * 2.1f + seed))
                val w0 = thickness * (0.85f + 0.25f * env0)
                val w1 = thickness * (0.85f + 0.25f * env1)
                val wt0 = w0 * 0.30f; val wt1 = w1 * 0.30f
                val yb0 = gy0 - 5f; val yb1 = gy1 - 5f
                val yt0 = gy0 + h0; val yt1 = gy1 + h1
                val scoria = (i + seed) % 3 == 0
                val cr = if (scoria) 0.30f else 0.19f
                val cg = if (scoria) 0.16f else 0.185f
                val cb = if (scoria) 0.12f else 0.20f
                // Left cheek (outward normal -p)
                addQuadGrad(
                    MatId.STONE_LIGHT,
                    mx0 - px * w0, yb0, mz0 - pz * w0, t0 * 3f, 0f, cr * 0.72f, cg * 0.72f, cb * 0.72f,
                    mx1 - px * w1, yb1, mz1 - pz * w1, t1 * 3f, 0f, cr * 0.72f, cg * 0.72f, cb * 0.72f,
                    mx1 - px * wt1, yt1, mz1 - pz * wt1, t1 * 3f, 1.8f, cr * 1.12f, cg * 1.10f, cb * 1.08f,
                    mx0 - px * wt0, yt0, mz0 - pz * wt0, t0 * 3f, 1.8f, cr * 1.12f, cg * 1.10f, cb * 1.08f
                )
                // Right cheek (outward normal +p)
                addQuadGrad(
                    MatId.STONE_LIGHT,
                    mx1 + px * w1, yb1, mz1 + pz * w1, t1 * 3f, 0f, cr * 0.75f, cg * 0.75f, cb * 0.75f,
                    mx0 + px * w0, yb0, mz0 + pz * w0, t0 * 3f, 0f, cr * 0.75f, cg * 0.75f, cb * 0.75f,
                    mx0 + px * wt0, yt0, mz0 + pz * wt0, t0 * 3f, 1.8f, cr * 1.15f, cg * 1.12f, cb * 1.10f,
                    mx1 + px * wt1, yt1, mz1 + pz * wt1, t1 * 3f, 1.8f, cr * 1.15f, cg * 1.12f, cb * 1.10f
                )
                // Narrow knife-edge ridge cap (+Y normal)
                addQuad(
                    MatId.STONE_LIGHT,
                    mx0 - px * wt0, yt0, mz0 - pz * wt0, t0 * 3f, 0f,
                    mx1 - px * wt1, yt1, mz1 - pz * wt1, t1 * 3f, 0f,
                    mx1 + px * wt1, yt1, mz1 + pz * wt1, t1 * 3f, 0.5f,
                    mx0 + px * wt0, yt0, mz0 + pz * wt0, t0 * 3f, 0.5f,
                    cr * 1.20f, cg * 1.16f, cb * 1.14f
                )
            }
        }

        /** Adds a natural cooled dark basalt crust arch / lava tube bridge spanning over a flowing lava river! */
        fun addLavaCrustBridge(
            mx: Float, mz: Float,
            flowAng: Float,
            halfSpan: Float,
            bridgeLength: Float
        ) {
            val cosA = cos(flowAng); val sinA = sin(flowAng)
            val px = -sinA; val pz = cosA
            val gyL = WorldGeography.renderedTerrainY(mx - px * halfSpan, mz - pz * halfSpan)
            val gyR = WorldGeography.renderedTerrainY(mx + px * halfSpan, mz + pz * halfSpan)
            val baseY = max(gyL, gyR) + 1.5f
            val archSegs = 6
            val hl = bridgeLength * 0.5f
            val thick = 3.2f
            for (s in 0 until archSegs) {
                val u0 = -1f + 2f * s / archSegs
                val u1 = -1f + 2f * (s + 1) / archSegs
                val y0 = baseY + (1f - u0 * u0) * (halfSpan * 0.34f + 4.5f)
                val y1 = baseY + (1f - u1 * u1) * (halfSpan * 0.34f + 4.5f)
                val ax0 = mx + px * (u0 * halfSpan * 1.18f); val az0 = mz + pz * (u0 * halfSpan * 1.18f)
                val ax1 = mx + px * (u1 * halfSpan * 1.18f); val az1 = mz + pz * (u1 * halfSpan * 1.18f)
                val fx0 = ax0 - cosA * hl; val fz0 = az0 - sinA * hl
                val fx1 = ax1 - cosA * hl; val fz1 = az1 - sinA * hl
                val bx0 = ax0 + cosA * hl; val bz0 = az0 + sinA * hl
                val bx1 = ax1 + cosA * hl; val bz1 = az1 + sinA * hl
                // Top charred basalt arch deck
                addQuad(
                    MatId.STONE_LIGHT,
                    fx0, y0 + thick, fz0, s * 0.5f, 0f,
                    fx1, y1 + thick, fz1, (s + 1) * 0.5f, 0f,
                    bx1, y1 + thick, bz1, (s + 1) * 0.5f, 1.2f,
                    bx0, y0 + thick, bz0, s * 0.5f, 1.2f,
                    0.15f, 0.14f, 0.15f
                )
                // Front & back arch rim walls (glowing warmly underneath from rushing magma!)
                addQuadGrad(
                    MatId.STONE_LIGHT,
                    fx0, y0, fz0, s * 0.5f, 0f, 0.38f, 0.13f, 0.05f,
                    fx0, y0 + thick, fz0, s * 0.5f, 0.5f, 0.14f, 0.13f, 0.14f,
                    fx1, y1 + thick, fz1, (s + 1) * 0.5f, 0.5f, 0.14f, 0.13f, 0.14f,
                    fx1, y1, fz1, (s + 1) * 0.5f, 0f, 0.38f, 0.13f, 0.05f
                )
                addQuadGrad(
                    MatId.STONE_LIGHT,
                    bx1, y1, bz1, (s + 1) * 0.5f, 0f, 0.38f, 0.13f, 0.05f,
                    bx1, y1 + thick, bz1, (s + 1) * 0.5f, 0.5f, 0.14f, 0.13f, 0.14f,
                    bx0, y0 + thick, bz0, s * 0.5f, 0.5f, 0.14f, 0.13f, 0.14f,
                    bx0, y0, bz0, s * 0.5f, 0f, 0.38f, 0.13f, 0.05f
                )
            }
        }

        /** Adds a multi-layered sulfur/silica solfatara fumarole field & rugged glowing hornito chimney. */
        fun addSulfurFumaroleVent(cx: Float, cz: Float, radius: Float, height: Float, seed: Int) {
            val gy = WorldGeography.renderedTerrainY(cx, cz)
            // Outer pale white-ochre hydrothermal silica/gypsum mineral crust
            addBasaltColumn(
                cx, gy - 1.6f, cz,
                radBot = radius * 1.95f, radTop = radius * 1.38f, height = 2.1f,
                sides = 9, rotY = seed * 0.35f,
                r = 0.72f, g = 0.69f, b = 0.58f,
                mat = MatId.STONE_LIGHT
            )
            // Vivid crystalline lemon-gold sulfur deposit terrace
            addBasaltColumn(
                cx, gy - 1.2f, cz,
                radBot = radius * 1.48f, radTop = radius * 0.88f, height = 3.2f,
                sides = 8, rotY = seed * 0.5f,
                r = 0.90f, g = 0.81f, b = 0.18f,
                mat = MatId.CANVAS_COLOR
            )
            // Rugged dark scoria & sulfur-streaked chimney cone
            addBasaltColumn(
                cx, gy - 2.0f, cz,
                radBot = radius * 1.02f, radTop = radius * 0.46f, height = height,
                sides = 7, rotY = seed * 0.8f,
                r = 0.25f, g = 0.21f, b = 0.17f,
                mat = MatId.STONE_LIGHT, capTop = false,
                botHeatR = 0.08f, botHeatG = 0.03f
            )
            // Glowing incandescent molten vent throat inside the hornito lip
            val topY = gy - 2.0f + height - 0.55f
            val rThroat = radius * 0.44f
            for (i in 0 until 7) {
                val a0 = seed * 0.8f + TWO_PI * i / 7
                val a1 = seed * 0.8f + TWO_PI * (i + 1) / 7
                addTri(
                    MatId.CANVAS_COLOR,
                    cx, topY + 0.45f, cz, 0.5f, 0.5f,
                    cx + cos(a1) * rThroat, topY, cz + sin(a1) * rThroat, 0.5f + cos(a1) * 0.45f, 0.5f + sin(a1) * 0.45f,
                    cx + cos(a0) * rThroat, topY, cz + sin(a0) * rThroat, 0.5f + cos(a0) * 0.45f, 0.5f + sin(a0) * 0.45f,
                    1.0f, 0.72f, 0.20f,
                    custom = CustomWorldMat.SMELTER_MOLTEN
                )
            }
        }

        /** Adds a monumental Reynisfjara / Dyrhólaey hexagonal columnar basalt natural volcanic sea arch! */
        fun addVolcanicSeaArch(cx: Float, cz: Float, rotAng: Float, span: Float, archHeight: Float, seed: Int) {
            val cosA = cos(rotAng); val sinA = sin(rotAng)
            val px = -sinA; val pz = cosA
            val halfSpan = span * 0.5f
            // Twin massive stepped hexagonal basalt sea-stack piers
            for (side in floatArrayOf(-1f, 1f)) {
                val sx = cx + cosA * halfSpan * side
                val sz = cz + sinA * halfSpan * side
                val sy = WorldGeography.renderedTerrainY(sx, sz)
                val base = min(sy, -4f) - 8f
                val h = archHeight - base
                addBasaltColumn(sx, base, sz, radBot = 17f, radTop = 12f, height = h, sides = 6, rotY = rotAng + side * 0.4f, r = 0.16f, g = 0.16f, b = 0.175f)
                for (k in 0 until 4) {
                    val ka = rotAng + TWO_PI * k / 4f + side * 0.3f
                    addBasaltColumn(
                        sx + cos(ka) * 12f, base, sz + sin(ka) * 12f,
                        radBot = 9.5f, radTop = 7.0f, height = h * (0.58f + (k % 2) * 0.22f),
                        sides = 6, rotY = ka, r = 0.18f, g = 0.175f, b = 0.19f
                    )
                }
            }
            // Sculpted basalt lintel arch bridging the two sea stacks high above the surf
            val segs = 7
            val halfW = 10.5f
            for (i in 0 until segs) {
                val u0 = -1f + 2f * i / segs
                val u1 = -1f + 2f * (i + 1) / segs
                val yBot0 = archHeight * 0.62f + (1f - u0 * u0) * archHeight * 0.24f
                val yBot1 = archHeight * 0.62f + (1f - u1 * u1) * archHeight * 0.24f
                val yTop0 = archHeight * (0.94f + 0.10f * sin(u0 * 3f + seed))
                val yTop1 = archHeight * (0.94f + 0.10f * sin(u1 * 3f + seed))
                val x0 = cx + cosA * (u0 * halfSpan); val z0 = cz + sinA * (u0 * halfSpan)
                val x1 = cx + cosA * (u1 * halfSpan); val z1 = cz + sinA * (u1 * halfSpan)
                // Top jagged deck
                addQuad(
                    MatId.STONE_LIGHT,
                    x0 - px * halfW, yTop0, z0 - pz * halfW, i * 0.6f, 0f,
                    x1 - px * halfW, yTop1, z1 - pz * halfW, (i + 1) * 0.6f, 0f,
                    x1 + px * halfW, yTop1, z1 + pz * halfW, (i + 1) * 0.6f, 1.2f,
                    x0 + px * halfW, yTop0, z0 + pz * halfW, i * 0.6f, 1.2f,
                    0.18f, 0.175f, 0.19f
                )
                // Front & back vertical basalt arch faces
                addQuad(
                    MatId.STONE_LIGHT,
                    x0 - px * halfW, yBot0, z0 - pz * halfW, i * 0.6f, 0f,
                    x0 - px * halfW, yTop0, z0 - pz * halfW, i * 0.6f, 1.2f,
                    x1 - px * halfW, yTop1, z1 - pz * halfW, (i + 1) * 0.6f, 1.2f,
                    x1 - px * halfW, yBot1, z1 - pz * halfW, (i + 1) * 0.6f, 0f,
                    0.15f, 0.15f, 0.165f
                )
                addQuad(
                    MatId.STONE_LIGHT,
                    x1 + px * halfW, yBot1, z1 + pz * halfW, (i + 1) * 0.6f, 0f,
                    x1 + px * halfW, yTop1, z1 + pz * halfW, (i + 1) * 0.6f, 1.2f,
                    x0 + px * halfW, yTop0, z0 + pz * halfW, i * 0.6f, 1.2f,
                    x0 + px * halfW, yBot0, z0 + pz * halfW, i * 0.6f, 0f,
                    0.16f, 0.155f, 0.17f
                )
            }
        }

        /** Adds a charred volcanic deadwood snag along the lower ash fringe for dramatic ground-level scale. */
        fun addCharredSnag(x: Float, z: Float, height: Float, seed: Int) {
            val gy = WorldGeography.renderedTerrainY(x, z)
            if (gy < 5f) return
            val lean = (sin(seed * 1.9f) * 1.8f)
            addBasaltColumn(
                x, gy - 0.8f, z,
                radBot = 1.15f, radTop = 0.28f, height = height,
                sides = 5, rotY = seed * 0.7f,
                leanX = lean, leanZ = cos(seed * 1.3f) * 1.5f,
                r = 0.13f, g = 0.11f, b = 0.10f,
                mat = MatId.TREE_BARK
            )
            // Broken dead branch stubs
            val bY = gy + height * 0.58f
            val ba = seed * 1.4f
            addBasaltColumn(
                x + lean * 0.55f, bY, z + cos(seed * 1.3f) * 0.8f,
                radBot = 0.42f, radTop = 0.12f, height = height * 0.36f,
                sides = 4, rotY = ba,
                leanX = cos(ba) * 2.8f, leanZ = sin(ba) * 2.8f,
                r = 0.14f, g = 0.12f, b = 0.11f,
                mat = MatId.TREE_BARK
            )
        }

        fun addShadow(cx: Float, y: Float, cz: Float, rad: Float, alpha: Float) {
            if (shadowPos + 30 > shadowArr.size) shadowArr = shadowArr.copyOf(shadowArr.size * 2)
            val s = shadowArr
            var o = shadowPos
            fun v(px: Float, pz: Float, u: Float, vv: Float) {
                s[o] = px; s[o + 1] = y; s[o + 2] = pz; s[o + 3] = u; s[o + 4] = vv
                o += 5
            }
            val uMax = 1f / max(0.35f, alpha)
            v(cx - rad, cz - rad, -uMax, -uMax)
            v(cx + rad, cz - rad,  uMax, -uMax)
            v(cx + rad, cz + rad,  uMax,  uMax)
            v(cx - rad, cz - rad, -uMax, -uMax)
            v(cx + rad, cz + rad,  uMax,  uMax)
            v(cx - rad, cz + rad, -uMax,  uMax)
            shadowPos = o
        }

        fun build(): WorldVolcanoMeshData {
            flushIsland()
            return WorldVolcanoMeshData(
                matChunks = finished,
                shadowVerts = shadowArr.copyOf(shadowPos)
            )
        }
    }

    /**
     * Computes exact world-space anchors for active volcano eruption plumes, Strombolian lava fountains,
     * sulfur fumaroles, parasitic vents, and coastal hydrothermal lava-meets-sea steam clouds.
     */
    fun getActiveVolcanoFxAnchors(): List<VolcanoFxAnchor> {
        val patches = WorldGeography.activeVolcanoPatches
        if (patches.isEmpty()) return emptyList()
        val out = ArrayList<VolcanoFxAnchor>(patches.size)
        for (vp in patches) {
            val cx = vp.cx
            val cz = vp.cz
            if (vp.isIgnis) {
                val lakeY = WorldGeography.renderedTerrainY(cx, cz)
                val fums = listOf(
                    fumaroleAt(cx, cz, -0.65f, 168f, 1.05f),
                    fumaroleAt(cx, cz,  0.85f, 174f, 0.95f),
                    fumaroleAt(cx, cz,  2.55f, 164f, 1.15f),
                    fumaroleAt(cx, cz, -1.85f, 172f, 1.00f),
                    fumaroleAt(cx, cz, -2.32f, 255f, 1.25f),
                    fumaroleAt(cx, cz,  1.32f, 232f, 1.10f),
                    fumaroleAt(cx, cz, -1.15f, 195f, 1.00f),
                    fumaroleAt(cx, cz,  0.05f, 175f, 0.90f),
                    fumaroleAt(cx, cz,  2.95f, 215f, 1.05f),
                    fumaroleAt(cx, cz, -2.65f, 425f, 1.35f), // NW parasitic cinder cone vent
                    fumaroleAt(cx, cz,  1.68f, 465f, 1.25f)  // South parasitic cinder cone vent
                )
                val steams = listOf(
                    coastalSteamAt(cx, cz, 2.24f, 720f, 1.45f),
                    coastalSteamAt(cx, cz, 2.48f, 705f, 1.30f),
                    coastalSteamAt(cx, cz, -2.26f, 635f, 1.15f),
                    coastalSteamAt(cx, cz, 1.38f, 580f, 1.05f)
                )
                val secVents = listOf(
                    floatArrayOf(cx + cos(-2.65f) * 425f, WorldGeography.renderedTerrainY(cx + cos(-2.65f) * 425f, cz + sin(-2.65f) * 425f) + 4f, cz + sin(-2.65f) * 425f, 22f),
                    floatArrayOf(cx + cos(1.68f) * 465f, WorldGeography.renderedTerrainY(cx + cos(1.68f) * 465f, cz + sin(1.68f) * 465f) + 4f, cz + sin(1.68f) * 465f, 18f)
                )
                out.add(
                    VolcanoFxAnchor(
                        id = vp.id,
                        cx = cx, cy = lakeY + 8f, cz = cz,
                        calderaRadius = 114f,
                        plumeHeight = 1040f,
                        fumaroles = fums,
                        coastalSteams = steams,
                        secondaryVents = secVents
                    )
                )
            } else if (!vp.isHorseshoe) {
                val lakeY = WorldGeography.renderedTerrainY(cx, cz)
                val cosR = cos(vp.rot); val sinR = sin(vp.rot)
                fun rotPt(la: Float, dist: Float, sc: Float): FloatArray {
                    val lx = cos(la) * dist; val lz = sin(la) * dist
                    val wx = cx + lx * cosR - lz * sinR
                    val wz = cz + lx * sinR + lz * cosR
                    return floatArrayOf(wx, WorldGeography.renderedTerrainY(wx, wz) + 4f, wz, sc)
                }
                val fums = listOf(
                    rotPt(0.55f, vp.radius * 0.20f, 1.05f),
                    rotPt(1.65f, vp.radius * 0.21f, 0.95f),
                    rotPt(-1.45f, vp.radius * 0.20f, 1.10f),
                    rotPt(-2.65f, vp.radius * 0.22f, 1.00f),
                    rotPt(2.85f, vp.radius * 0.24f, 1.05f),
                    rotPt(-0.65f, vp.radius * 0.22f, 0.95f)
                )
                val steams = listOf(
                    rotPt(0.14f, vp.radius * 0.74f, 1.30f),
                    rotPt(-0.08f, vp.radius * 0.72f, 1.15f),
                    rotPt(-2.16f, vp.radius * 0.67f, 1.10f),
                    rotPt(2.22f, vp.radius * 0.63f, 1.00f)
                )
                out.add(
                    VolcanoFxAnchor(
                        id = vp.id,
                        cx = cx, cy = lakeY + 8f, cz = cz,
                        calderaRadius = vp.radius * 0.115f,
                        plumeHeight = 900f,
                        fumaroles = fums,
                        coastalSteams = steams
                    )
                )
            } else {
                val cosR = cos(vp.rot); val sinR = sin(vp.rot)
                fun rotPt(la: Float, dist: Float, sc: Float): FloatArray {
                    val lx = cos(la) * dist; val lz = sin(la) * dist
                    val wx = cx + lx * cosR - lz * sinR
                    val wz = cz + lx * sinR + lz * cosR
                    return floatArrayOf(wx, max(WorldGeography.renderedTerrainY(wx, wz), 2f) + 4f, wz, sc)
                }
                val centerPt = rotPt(3.14f, vp.radius * 0.20f, 1f)
                val fums = listOf(
                    rotPt(2.2f, vp.radius * 0.50f, 1.15f),
                    rotPt(-2.2f, vp.radius * 0.50f, 1.15f),
                    rotPt(3.14f, vp.radius * 0.53f, 1.25f),
                    rotPt(1.45f, vp.radius * 0.49f, 1.05f),
                    rotPt(-1.45f, vp.radius * 0.49f, 1.05f),
                    rotPt(2.70f, vp.radius * 0.52f, 1.00f),
                    rotPt(-2.70f, vp.radius * 0.52f, 1.00f)
                )
                val steams = listOf(
                    rotPt(2.4f, vp.radius * 0.30f, 1.35f),
                    rotPt(3.14f, vp.radius * 0.28f, 1.45f),
                    rotPt(-2.4f, vp.radius * 0.30f, 1.35f),
                    rotPt(1.55f, vp.radius * 0.30f, 1.20f),
                    rotPt(-1.55f, vp.radius * 0.30f, 1.20f)
                )
                out.add(
                    VolcanoFxAnchor(
                        id = vp.id,
                        cx = centerPt[0], cy = max(centerPt[1], 18f), cz = centerPt[2],
                        calderaRadius = 96f,
                        plumeHeight = 760f,
                        fumaroles = fums,
                        coastalSteams = steams
                    )
                )
            }
        }
        return out
    }

    private fun fumaroleAt(cx: Float, cz: Float, ang: Float, r: Float, sc: Float): FloatArray {
        val x = cx + cos(ang) * r
        val z = cz + sin(ang) * r
        return floatArrayOf(x, WorldGeography.renderedTerrainY(x, z) + 6f, z, sc)
    }

    private fun coastalSteamAt(cx: Float, cz: Float, ang: Float, r: Float, sc: Float): FloatArray {
        val x = cx + cos(ang) * r
        val z = cz + sin(ang) * r
        return floatArrayOf(x, max(WorldGeography.renderedTerrainY(x, z), 0.5f) + 3f, z, sc)
    }

    /**
     * Builds ultra-detailed 3D volcanic megastructures across all active volcanic islands.
     */
    fun buildActiveVolcanoes(): WorldVolcanoMeshData {
        val patches = WorldGeography.activeVolcanoPatches
        if (patches.isEmpty()) return WorldVolcanoMeshData(emptyList(), FloatArray(0))
        val mb = VolcanoMeshBuf()
        for ((pIdx, vp) in patches.withIndex()) {
            if (vp.isIgnis) {
                buildIgnisVolcanoDetails(mb, vp)
            } else if (!vp.isHorseshoe) {
                buildStratovolcanoIslandDetails(mb, vp, pIdx)
            } else {
                buildHorseshoeCalderaDetails(mb, vp, pIdx)
            }
            mb.flushIsland()
        }
        return mb.build()
    }

    private fun buildIgnisVolcanoDetails(mb: VolcanoMeshBuf, vp: WorldGeography.VolcanoPatchSpec) {
        val cx = vp.cx
        val cz = vp.cz

        // 1. Live Flowing 36x7 Subdivided Caldera Magma Lake + 18 Basalt Crust Plates + Triple Spatter Vents!
        addCalderaMagmaLakeAndSpatterVents(mb, cx, cz, lakeRadius = 108f, spatterRadius = 28f, seed = 101)

        // 2. 6 Dramatic 3D Inner-Caldera Lavafalls & Incandescent Magma Feeder Fissures pouring into the cauldron!
        for ((li, la) in floatArrayOf(-2.45f, -1.25f, -0.25f, 0.85f, 1.65f, 2.75f).withIndex()) {
            addInnerCalderaLavafall(mb, cx, cz, ang = la, rOuter = 152f, rInner = 98f, halfW = 8.5f + (li % 3) * 2.2f, seed = 310 + li * 17)
        }

        // 3. 4 High-Res 44-Segment Downhill 3D Flowing Lava Rivers + Continuous Levee Walls + Natural Crust Bridges + Coastal Lava Delta!
        addFlowingLavaRiverRibbon(mb, cx, cz, baseAng = 2.15f, r0 = 110f, r1 = 720f, w0 = 26f, w1 = 13f, meanderPhase = 0f, forkAtR = 390f, addBridges = true, addCoastalDelta = true)
        addFlowingLavaRiverRibbon(mb, cx, cz, baseAng = -2.32f, r0 = 228f, r1 = 610f, w0 = 18f, w1 = 10f, meanderPhase = 1.9f, forkAtR = 0f, addBridges = true, addCoastalDelta = false)
        addFlowingLavaRiverRibbon(mb, cx, cz, baseAng = -1.15f, r0 = 144f, r1 = 505f, w0 = 16f, w1 = 9f, meanderPhase = 3.8f, forkAtR = 0f, addBridges = false, addCoastalDelta = false)
        addFlowingLavaRiverRibbon(mb, cx, cz, baseAng = 1.32f, r0 = 204f, r1 = 545f, w0 = 15f, w1 = 8.5f, meanderPhase = 5.7f, forkAtR = 0f, addBridges = false, addCoastalDelta = false)

        // 4. 28 Monumental Hexagonal Columnar Basalt Organ-Pipe Crags ringing the jagged caldera crown!
        for (i in 0 until 28) {
            val ang = TWO_PI * i / 28f + 0.08f
            // Keep SSW breached spillway gorge wide open for the primary lava outflow
            var da = ang - 2.15f
            while (da > PI.toFloat()) da -= TWO_PI
            while (da < -PI.toFloat()) da += TWO_PI
            if (abs(da) < 0.20f) continue
            val rimR = 164f + sin(ang * 3f + 0.4f) * 11f + cos(ang * 6f) * 6f
            val px = cx + cos(ang) * rimR
            val pz = cz + sin(ang) * rimR
            val maxH = 26f + ((i * 19) % 28)
            mb.addColumnarBasaltCluster(
                px, pz,
                baseRadius = 10.5f + (i % 3) * 2.5f,
                maxH = maxH,
                seed = 400 + i * 17,
                scoriaTint = (i % 4 == 0),
                magmaUnderGlow = true
            )
        }

        // 5. 14 Inner-Caldera Terraced Slump-Bench Basalt Buttresses framing the magma amphitheater!
        for (i in 0 until 14) {
            val ang = TWO_PI * i / 14f + 0.22f
            val r = 128f + (i % 2) * 14f
            mb.addColumnarBasaltCluster(
                cx + cos(ang) * r, cz + sin(ang) * r,
                baseRadius = 8.2f + (i % 3) * 1.8f,
                maxH = 18f + (i % 4) * 5.5f,
                seed = 650 + i * 23,
                scoriaTint = (i % 3 == 0),
                magmaUnderGlow = true
            )
        }

        // 6. 10 Protruding Knife-Edge Radial Volcanic Basalt Dike Walls along the steep upper barranco ribs!
        for ((di, da) in floatArrayOf(-2.85f, -1.78f, -0.72f, -0.18f, 0.92f, 1.72f, 2.72f, 3.08f, -1.48f, -2.02f).withIndex()) {
            mb.addRadialDikeWall(
                cx, cz, ang = da,
                r0 = 185f + (di % 2) * 35f,
                r1 = 440f + (di % 3) * 85f,
                thickness = 7.5f + (di % 3) * 2.2f,
                peakH = 22f + (di % 4) * 7f,
                seed = 720 + di * 31
            )
        }

        // 7. 36 Flank Basalt Buttress Outcrops & Oxidized Scoria Spires ringing all 360° of the volcano cone
        for (i in 0 until 36) {
            val ang = TWO_PI * i / 36f + (i % 2) * 0.06f
            val r = 245f + (i % 5) * 95f
            val px = cx + cos(ang) * r
            val pz = cz + sin(ang) * r
            val gy = WorldGeography.renderedTerrainY(px, pz)
            if (gy < 10f) continue
            mb.addColumnarBasaltCluster(
                px, pz,
                baseRadius = 8.5f + (i % 4) * 2.3f,
                maxH = 18f + ((i * 23) % 22),
                seed = 800 + i * 29,
                scoriaTint = (i % 3 == 0)
            )
        }

        // 8. 2 Sculpted Parasitic Flank Cinder Cones (NW & South) with dark scoria rims & glowing inner vents!
        addParasiticCinderCone(mb, cx + cos(-2.65f) * 425f, cz + sin(-2.65f) * 425f, craterR = 24f, seed = 910)
        addParasiticCinderCone(mb, cx + cos(1.68f) * 465f, cz + sin(1.68f) * 465f, craterR = 20f, seed = 950)

        // 9. 11 Multi-Layered Sulfur Solfatara Fields & Glowing Hornito Fumarole Chimneys
        val fumSpecs = arrayOf(
            floatArrayOf(-0.65f, 168f, 9.5f, 14f),
            floatArrayOf(0.85f, 174f, 8.8f, 12.5f),
            floatArrayOf(2.55f, 164f, 10.2f, 15f),
            floatArrayOf(-1.85f, 172f, 9.2f, 13.5f),
            floatArrayOf(-2.32f, 255f, 12.5f, 19f),
            floatArrayOf(1.32f, 232f, 10.5f, 16f),
            floatArrayOf(-1.15f, 195f, 9.0f, 13f),
            floatArrayOf(0.05f, 175f, 8.2f, 11.5f),
            floatArrayOf(2.95f, 215f, 9.8f, 14.5f),
            floatArrayOf(-2.72f, 385f, 8.8f, 12.5f),
            floatArrayOf(1.75f, 430f, 8.4f, 11.5f)
        )
        for ((fi, fs) in fumSpecs.withIndex()) {
            mb.addSulfurFumaroleVent(
                cx + cos(fs[0]) * fs[1],
                cz + sin(fs[0]) * fs[1],
                radius = fs[2], height = fs[3], seed = 1200 + fi * 13
            )
        }

        // 10. 56 Scattered Angular Obsidian/Basalt Boulders & Talus Scree Rocks + Charred Ash-Fringe Deadwood Snags
        for (bi in 0 until 56) {
            val ang = TWO_PI * bi / 56f + sin(bi * 2.3f) * 0.08f
            val r = 210f + ((bi * 73) % 490)
            val bx = cx + cos(ang) * r
            val bz = cz + sin(ang) * r
            val by = WorldGeography.renderedTerrainY(bx, bz)
            if (by < 2.5f) continue
            val bRad = 3.2f + (bi % 5) * 1.45f
            mb.addBasaltColumn(
                bx, by - 1.4f, bz,
                radBot = bRad * 1.25f, radTop = bRad * 0.65f, height = bRad * (0.95f + (bi % 3) * 0.35f),
                sides = 5 + (bi % 2), rotY = bi * 0.9f,
                leanX = sin(bi * 1.7f) * 1.2f, leanZ = cos(bi * 1.9f) * 1.2f,
                r = if (bi % 4 == 0) 0.28f else 0.15f,
                g = if (bi % 4 == 0) 0.15f else 0.145f,
                b = if (bi % 4 == 0) 0.12f else 0.16f
            )
            if (bi % 5 == 0 && by in 8f..72f) {
                mb.addCharredSnag(bx + 8f, bz - 6f, height = 10f + (bi % 4) * 3.5f, seed = 1400 + bi)
            }
        }

        // 11. Monumental Offshore Hexagonal Columnar Basalt Sea Stacks + Reynisfjara Natural Volcanic Sea Arch!
        for (si in 0 until 22) {
            val ang = TWO_PI * si / 22f + 0.18f
            val r = 745f + (si % 4) * 38f
            val sx = cx + cos(ang) * r
            val sz = cz + sin(ang) * r
            val sy = WorldGeography.renderedTerrainY(sx, sz)
            if (sy > 12f || sy < -38f) continue
            mb.addBasaltColumn(
                sx, sy - 8f, sz,
                radBot = 14f + (si % 3) * 4.5f, radTop = 9.5f + (si % 3) * 2.5f,
                height = (max(0f, -sy) + 30f + (si % 5) * 11f),
                sides = 6, rotY = si * 0.45f,
                leanX = cos(ang) * 3.5f, leanZ = sin(ang) * 3.5f,
                r = 0.16f, g = 0.16f, b = 0.175f
            )
            for (k in 0 until 2) {
                val offA = ang + 0.55f + k * 2.1f
                mb.addBasaltColumn(
                    sx + cos(offA) * 13f, sy - 8f, sz + sin(offA) * 13f,
                    radBot = 9.5f - k * 1.5f, radTop = 6.5f - k * 1.0f,
                    height = (max(0f, -sy) + 18f + ((si + k) % 4) * 8f),
                    sides = 6, rotY = si * 0.9f + k,
                    r = 0.18f, g = 0.175f, b = 0.19f
                )
            }
        }
        // Iconic coastal volcanic sea arches right off the West and SE volcanic surf zones
        mb.addVolcanicSeaArch(cx + cos(-2.85f) * 785f, cz + sin(-2.85f) * 785f, rotAng = -1.35f, span = 64f, archHeight = 46f, seed = 501)
        mb.addVolcanicSeaArch(cx + cos(0.95f) * 795f, cz + sin(0.95f) * 795f, rotAng = 2.40f, span = 58f, archHeight = 42f, seed = 502)
    }

    private fun buildStratovolcanoIslandDetails(mb: VolcanoMeshBuf, vp: WorldGeography.VolcanoPatchSpec, pIdx: Int) {
        val cx = vp.cx
        val cz = vp.cz
        val rad = vp.radius
        val cosR = cos(vp.rot); val sinR = sin(vp.rot)
        fun toW(lx: Float, lz: Float): FloatArray =
            floatArrayOf(cx + lx * cosR - lz * sinR, cz + lx * sinR + lz * cosR)

        // 1. Live Flowing 36x7 Caldera Magma Lake + 18 Crust Rafts + Triple Spatter Vents
        addCalderaMagmaLakeAndSpatterVents(mb, cx, cz, lakeRadius = rad * 0.118f, spatterRadius = rad * 0.032f, seed = 200 + pIdx * 53)

        // 2. 5 Inner-Caldera Lavafalls plunging into the magma cauldron
        for ((li, la) in floatArrayOf(0.85f, 1.85f, 2.95f, -1.95f, -0.85f).withIndex()) {
            addInnerCalderaLavafall(mb, cx, cz, ang = la + vp.rot, rOuter = rad * 0.168f, rInner = rad * 0.105f, halfW = 7.5f + (li % 2) * 2.5f, seed = 1500 + li * 19)
        }

        // 3. 3 Sinuous Branching 44-Segment 3D Lava Rivers with Levees, Bridges & Coastal Delta!
        val localAngs = floatArrayOf(0.08f, -2.22f, 2.18f)
        val maxRs = floatArrayOf(rad * 0.74f, rad * 0.65f, rad * 0.61f)
        for (ri in localAngs.indices) {
            val worldAng = localAngs[ri] + vp.rot
            addFlowingLavaRiverRibbon(
                mb, cx, cz,
                baseAng = worldAng,
                r0 = rad * 0.12f, r1 = maxRs[ri],
                w0 = 24f, w1 = 12f,
                meanderPhase = ri * 2.1f,
                forkAtR = if (ri == 0) rad * 0.38f else 0f,
                forkSign = -1f,
                addBridges = (ri < 2),
                addCoastalDelta = (ri == 0)
            )
        }

        // 4. 22 Monumental Hexagonal Basalt Crags on the serrated summit rim + 8 Radial Dike Walls + 22 Flank Buttresses
        val rimR = rad * 0.178f
        for (i in 0 until 22) {
            val la = TWO_PI * i / 22f + 0.15f
            var brDa = la - 0.08f
            while (brDa > PI.toFloat()) brDa -= TWO_PI
            while (brDa < -PI.toFloat()) brDa += TWO_PI
            if (abs(brDa) < 0.18f) continue
            val p = toW(cos(la) * rimR, sin(la) * rimR)
            mb.addColumnarBasaltCluster(p[0], p[1], baseRadius = 10.5f + (i % 3) * 2f, maxH = 24f + (i % 4) * 8f, seed = 1600 + i * 19, scoriaTint = (i % 3 == 0), magmaUnderGlow = true)
        }
        for (i in 0 until 8) {
            val worldAng = TWO_PI * i / 8f + 0.45f + vp.rot
            mb.addRadialDikeWall(cx, cz, ang = worldAng, r0 = rad * 0.20f, r1 = rad * 0.50f, thickness = 7.5f, peakH = 22f + (i % 3) * 6f, seed = 1800 + i * 29)
        }
        for (i in 0 until 22) {
            val ang = TWO_PI * i / 22f + vp.rot
            val r = rad * (0.28f + (i % 4) * 0.12f)
            val px = cx + cos(ang) * r; val pz = cz + sin(ang) * r
            if (WorldGeography.renderedTerrainY(px, pz) < 10f) continue
            mb.addColumnarBasaltCluster(px, pz, baseRadius = 8.5f + (i % 3) * 2f, maxH = 18f + (i % 4) * 6f, seed = 1950 + i * 23, scoriaTint = (i % 2 == 0))
        }

        // 5. 6 Multi-Layered Sulfur Fumarole Chimneys + 32 Volcanic Talus Boulders
        for ((fi, fa) in floatArrayOf(0.55f, 1.65f, -1.45f, -2.65f, 2.85f, -0.65f).withIndex()) {
            val p = toW(cos(fa) * (rimR + 18f), sin(fa) * (rimR + 18f))
            mb.addSulfurFumaroleVent(p[0], p[1], radius = 9.5f, height = 14f, seed = 2100 + fi * 17)
        }
        for (bi in 0 until 32) {
            val ang = TWO_PI * bi / 32f + vp.rot
            val r = rad * (0.24f + ((bi * 37) % 52) / 100f)
            val bx = cx + cos(ang) * r; val bz = cz + sin(ang) * r
            val by = WorldGeography.renderedTerrainY(bx, bz)
            if (by < 3f) continue
            val bRad = 3.5f + (bi % 4) * 1.4f
            mb.addBasaltColumn(bx, by - 1.4f, bz, bRad * 1.2f, bRad * 0.65f, bRad * 1.15f, sides = 5, rotY = bi * 0.8f, r = 0.16f, g = 0.155f, b = 0.165f)
        }

        // 6. Coastal Basalt Sea Stacks & Natural Sea Arch
        for (si in 0 until 16) {
            val ang = TWO_PI * si / 16f
            val sx = cx + cos(ang) * (rad * 0.86f)
            val sz = cz + sin(ang) * (rad * 0.86f)
            val sy = WorldGeography.renderedTerrainY(sx, sz)
            if (sy > 12f) continue
            mb.addBasaltColumn(
                sx, sy - 8f, sz,
                radBot = 14f, radTop = 9f,
                height = max(0f, -sy) + 28f + (si % 4) * 10f,
                sides = 6, rotY = si * 0.6f,
                r = 0.16f, g = 0.16f, b = 0.175f
            )
        }
        val archPt = toW(cos(1.15f) * rad * 0.88f, sin(1.15f) * rad * 0.88f)
        mb.addVolcanicSeaArch(archPt[0], archPt[1], rotAng = vp.rot + 2.65f, span = 58f, archHeight = 40f, seed = 2300 + pIdx)
    }

    private fun buildHorseshoeCalderaDetails(mb: VolcanoMeshBuf, vp: WorldGeography.VolcanoPatchSpec, pIdx: Int) {
        val cx = vp.cx
        val cz = vp.cz
        val rad = vp.radius
        val cosR = cos(vp.rot); val sinR = sin(vp.rot)
        fun toW(lx: Float, lz: Float): FloatArray =
            floatArrayOf(cx + lx * cosR - lz * sinR, cz + lx * sinR + lz * cosR)

        // 1. 22 Towering Hexagonal Basalt Amphitheater Rim Cliffs + Inner Terraced Sea Cliffs
        for (i in 0 until 22) {
            val la = 0.56f + (TWO_PI - 1.12f) * i / 21f
            val p = toW(cos(la) * rad * 0.54f, sin(la) * rad * 0.54f)
            mb.addColumnarBasaltCluster(p[0], p[1], baseRadius = 12.5f + (i % 3) * 2.2f, maxH = 30f + (i % 5) * 8f, seed = 2600 + pIdx * 100 + i * 23, scoriaTint = (i % 3 == 0), magmaUnderGlow = true)
            if (i % 2 == 0) {
                val pi = toW(cos(la) * rad * 0.40f, sin(la) * rad * 0.40f)
                if (WorldGeography.renderedTerrainY(pi[0], pi[1]) > 8f) {
                    mb.addColumnarBasaltCluster(pi[0], pi[1], baseRadius = 9.5f, maxH = 22f + (i % 4) * 6f, seed = 2850 + i * 19, scoriaTint = (i % 4 == 0), magmaUnderGlow = true)
                }
            }
        }

        // 2. 7 Incandescent Multi-Segmented 3D Molten Lava Cascades pouring down the inner horseshoe cliffs!
        for ((ci, la) in floatArrayOf(1.25f, 1.85f, 2.45f, 3.14f, -2.45f, -1.85f, -1.25f).withIndex()) {
            val worldAng = la + vp.rot
            val segs = 22
            var prevLx = 0f; var prevLy = 0f; var prevLz = 0f
            var prevRx = 0f; var prevRy = 0f; var prevRz = 0f
            var accumV = 0f
            var prevMx = 0f; var prevMz = 0f
            for (s in 0..segs) {
                val t = s.toFloat() / segs
                val rNow = rad * (0.53f - t * 0.27f)
                val aNow = worldAng + sin(t * 7.5f + ci * 1.4f) * 0.055f
                val mx = cx + cos(aNow) * rNow
                val mz = cz + sin(aNow) * rNow
                val hw = 18f - t * 3.5f
                val perpX = -sin(aNow) * hw
                val perpZ = cos(aNow) * hw
                val lx = mx - perpX; val lz = mz - perpZ
                val rx = mx + perpX; val rz = mz + perpZ
                val ly = max(WorldGeography.renderedTerrainY(lx, lz), 2.5f) + 1.25f
                val ry = max(WorldGeography.renderedTerrainY(rx, rz), 2.5f) + 1.25f
                if (s > 0) {
                    val stepD = sqrt((mx - prevMx) * (mx - prevMx) + (mz - prevMz) * (mz - prevMz))
                    val v0 = accumV
                    accumV += stepD * 0.055f
                    val v1 = accumV
                    mb.addQuad(
                        MatId.CANVAS_COLOR,
                        prevLx, prevLy, prevLz, 0f, v0,
                        prevRx, prevRy, prevRz, 1.4f, v0,
                        rx, ry, rz, 1.4f, v1,
                        lx, ly, lz, 0f, v1,
                        1.0f, 0.62f, 0.16f,
                        custom = CustomWorldMat.SMELTER_MOLTEN
                    )
                }
                if (s in 2 until segs - 1 && s % 3 == 0) {
                    for (side in floatArrayOf(-1f, 1f)) {
                        val bx = mx + perpX * side * 1.38f
                        val bz = mz + perpZ * side * 1.38f
                        val by = WorldGeography.renderedTerrainY(bx, bz) - 3.5f
                        mb.addBasaltColumn(bx, by, bz, hw * 0.42f, hw * 0.25f, 8.5f + (s % 3) * 3f, sides = 6, rotY = aNow, r = 0.14f, g = 0.135f, b = 0.145f, botHeatR = 0.18f, botHeatG = 0.05f)
                    }
                }
                prevLx = lx; prevLy = ly; prevLz = lz
                prevRx = rx; prevRy = ry; prevRz = rz
                prevMx = mx; prevMz = mz
            }
        }

        // 3. Emerging Neo-Kameni Volcanic Lava Dome Island inside the Horseshoe Caldera Bay!
        val domePt = toW(cos(3.14f) * rad * 0.12f, sin(3.14f) * rad * 0.12f)
        addParasiticCinderCone(mb, domePt[0], domePt[1], craterR = 32f, seed = 2990 + pIdx)

        // 4. 7 Sulfur Solfatara Fumarole Chimneys along the upper amphitheater ledges
        for ((fi, fa) in floatArrayOf(2.2f, -2.2f, 3.14f, 1.45f, -1.45f, 2.70f, -2.70f).withIndex()) {
            val p = toW(cos(fa) * rad * 0.49f, sin(fa) * rad * 0.49f)
            mb.addSulfurFumaroleVent(p[0], p[1], radius = 10f, height = 14.5f, seed = 3100 + fi * 19)
        }

        // 5. Flanking Basalt Headland Sea Stacks & Sea Arch guarding the caldera harbor entrance!
        for (side in floatArrayOf(-1f, 1f)) {
            val hp = toW(cos(side * 0.42f) * rad * 0.68f, sin(side * 0.42f) * rad * 0.68f)
            mb.addVolcanicSeaArch(hp[0], hp[1], rotAng = vp.rot + side * 1.4f, span = 56f, archHeight = 42f, seed = 3300 + (if (side > 0) 1 else 2))
        }
    }

    /**
     * Sculpts a high-resolution 36x7 live-flowing incandescent 3D magma lake inside the caldera cauldron,
     * topped with 18 fractured dark basalt crust plates and triple erupting spatter vents.
     */
    private fun addCalderaMagmaLakeAndSpatterVents(
        mb: VolcanoMeshBuf,
        cx: Float, cz: Float,
        lakeRadius: Float,
        spatterRadius: Float,
        seed: Int
    ) {
        val segs = 36
        val rings = 7
        var sumY = 0f
        for (i in 0 until 12) {
            val a = TWO_PI * i / 12f
            sumY += WorldGeography.renderedTerrainY(cx + cos(a) * lakeRadius * 0.52f, cz + sin(a) * lakeRadius * 0.52f)
        }
        val lakeBaseY = sumY / 12f + 1.85f

        for (rg in 0 until rings) {
            val r0 = lakeRadius * (rg.toFloat() / rings)
            val r1 = lakeRadius * ((rg + 1).toFloat() / rings)
            for (i in 0 until segs) {
                val a0 = TWO_PI * i / segs
                val a1 = TWO_PI * (i + 1) / segs
                val c0 = cos(a0); val s0 = sin(a0)
                val c1 = cos(a1); val s1 = sin(a1)
                val x00 = cx + c0 * r0; val z00 = cz + s0 * r0
                val x01 = cx + c1 * r0; val z01 = cz + s1 * r0
                val x10 = cx + c0 * r1; val z10 = cz + s0 * r1
                val x11 = cx + c1 * r1; val z11 = cz + s1 * r1
                val y00 = max(lakeBaseY, WorldGeography.renderedTerrainY(x00, z00) + 1.15f)
                val y01 = max(lakeBaseY, WorldGeography.renderedTerrainY(x01, z01) + 1.15f)
                val y10 = max(lakeBaseY, WorldGeography.renderedTerrainY(x10, z10) + 1.15f)
                val y11 = max(lakeBaseY, WorldGeography.renderedTerrainY(x11, z11) + 1.15f)
                // Dense UV tiling so cracked magma rifts & glowing fissures look razor-sharp up close!
                val v0 = 4.6f - rg * 0.64f
                val v1 = 4.6f - (rg + 1) * 0.64f
                val u0 = i * 0.34f
                val u1 = (i + 1) * 0.34f
                val heatTint = 1.0f - rg * 0.065f
                if (rg == 0) {
                    mb.addTri(
                        MatId.CANVAS_COLOR,
                        cx, max(lakeBaseY + 2.4f, WorldGeography.renderedTerrainY(cx, cz) + 1.5f), cz, u0 + 0.17f, v0,
                        x11, y11, z11, u1, v1,
                        x10, y10, z10, u0, v1,
                        1.0f, 0.88f, 0.38f,
                        custom = CustomWorldMat.SMELTER_MOLTEN
                    )
                } else {
                    mb.addQuad(
                        MatId.CANVAS_COLOR,
                        x00, y00, z00, u0, v0,
                        x01, y01, z01, u1, v0,
                        x11, y11, z11, u1, v1,
                        x10, y10, z10, u0, v1,
                        1.0f, 0.76f * heatTint, 0.22f * heatTint,
                        custom = CustomWorldMat.SMELTER_MOLTEN
                    )
                }
            }
        }

        // 18 Irregular Fractured Dark Pahoehoe Basalt Crust Plates drifting over the boiling magma!
        for (ri in 0 until 18) {
            val a = TWO_PI * ri / 18f + seed * 0.21f + (ri % 3) * 0.14f
            val dist = lakeRadius * (0.34f + ((ri * 29) % 52) / 100f)
            val rx = cx + cos(a) * dist
            val rz = cz + sin(a) * dist
            val ry = max(lakeBaseY, WorldGeography.renderedTerrainY(rx, rz) + 1.15f) - 1.3f
            val slabR = 9.5f + (ri % 4) * 3.8f
            mb.addBasaltColumn(
                rx, ry, rz,
                radBot = slabR * 1.12f, radTop = slabR * 0.88f,
                height = 2.6f + (ri % 3) * 1.1f,
                sides = 5 + (ri % 2), rotY = a + ri * 0.7f,
                r = 0.09f, g = 0.085f, b = 0.095f,
                botHeatR = 0.32f, botHeatG = 0.09f
            )
        }

        // Primary Central Jagged Spatter Cone Chimney + Blazing Molten Throat!
        val ventBaseY = max(lakeBaseY, WorldGeography.renderedTerrainY(cx, cz)) - 4.0f
        for (k in 0 until 8) {
            val a = TWO_PI * k / 8f + 0.25f
            val vx = cx + cos(a) * spatterRadius * 0.70f
            val vz = cz + sin(a) * spatterRadius * 0.70f
            mb.addBasaltColumn(
                vx, ventBaseY, vz,
                radBot = spatterRadius * 0.44f, radTop = spatterRadius * 0.20f,
                height = 28f + (k % 3) * 8.5f,
                sides = 6, rotY = a,
                leanX = -cos(a) * 4.2f, leanZ = -sin(a) * 4.2f,
                r = 0.14f, g = 0.12f, b = 0.12f,
                botHeatR = 0.36f, botHeatG = 0.11f
            )
        }
        // Glowing molten pool brimming inside the central spatter throat!
        val throatY = ventBaseY + 26f
        val tr = spatterRadius * 0.56f
        for (k in 0 until 8) {
            val a0 = TWO_PI * k / 8f
            val a1 = TWO_PI * (k + 1) / 8f
            mb.addTri(
                MatId.CANVAS_COLOR,
                cx, throatY + 1.8f, cz, 0.5f, 0.5f,
                cx + cos(a1) * tr, throatY, cz + sin(a1) * tr, 0.5f + cos(a1) * 0.5f, 0.5f + sin(a1) * 0.5f,
                cx + cos(a0) * tr, throatY, cz + sin(a0) * tr, 0.5f + cos(a0) * 0.5f, 0.5f + sin(a0) * 0.5f,
                1.0f, 0.92f, 0.45f,
                custom = CustomWorldMat.SMELTER_MOLTEN
            )
        }

        // 2 Secondary Bubbling Spatter Hornitos inside the cauldron!
        for (sv in 0 until 2) {
            val sa = seed * 0.7f + sv * 2.75f
            val sx = cx + cos(sa) * lakeRadius * 0.50f
            val sz = cz + sin(sa) * lakeRadius * 0.50f
            val sy = max(lakeBaseY, WorldGeography.renderedTerrainY(sx, sz)) - 2.5f
            mb.addBasaltColumn(sx, sy, sz, radBot = 13f, radTop = 5.5f, height = 16f + sv * 4f, sides = 6, rotY = sa, r = 0.15f, g = 0.12f, b = 0.11f, capTop = false, botHeatR = 0.34f, botHeatG = 0.10f)
            val ty = sy + 15.2f + sv * 4f
            for (i in 0 until 6) {
                val a0 = sa + TWO_PI * i / 6f
                val a1 = sa + TWO_PI * (i + 1) / 6f
                mb.addTri(
                    MatId.CANVAS_COLOR,
                    sx, ty + 0.8f, sz, 0.5f, 0.5f,
                    sx + cos(a1) * 5.0f, ty, sz + sin(a1) * 5.0f, 0.5f + cos(a1) * 0.4f, 0.5f + sin(a1) * 0.4f,
                    sx + cos(a0) * 5.0f, ty, sz + sin(a0) * 5.0f, 0.5f + cos(a0) * 0.4f, 0.5f + sin(a0) * 0.4f,
                    1.0f, 0.80f, 0.25f,
                    custom = CustomWorldMat.SMELTER_MOLTEN
                )
            }
        }
    }

    /** Adds a dramatic steep 3D molten lavafall plunging down the inner caldera amphitheater cliff into the lake! */
    private fun addInnerCalderaLavafall(
        mb: VolcanoMeshBuf,
        cx: Float, cz: Float,
        ang: Float,
        rOuter: Float, rInner: Float,
        halfW: Float,
        seed: Int
    ) {
        val segs = 12
        var prevLx = 0f; var prevLy = 0f; var prevLz = 0f
        var prevRx = 0f; var prevRy = 0f; var prevRz = 0f
        for (s in 0..segs) {
            val t = s.toFloat() / segs
            val rNow = rOuter + (rInner - rOuter) * t
            val aNow = ang + sin(t * 6.0f + seed) * 0.035f
            val mx = cx + cos(aNow) * rNow
            val mz = cz + sin(aNow) * rNow
            val hw = halfW * (0.75f + 0.45f * t)
            val px = -sin(aNow) * hw
            val pz = cos(aNow) * hw
            val lx = mx - px; val lz = mz - pz
            val rx = mx + px; val rz = mz + pz
            val ly = WorldGeography.renderedTerrainY(lx, lz) + 1.35f
            val ry = WorldGeography.renderedTerrainY(rx, rz) + 1.35f
            if (s > 0) {
                // Reverse U/V order so quad faces inward/upward toward caldera center & magma flows DOWN into the lake!
                val v0 = (segs - (s - 1)) * 0.48f
                val v1 = (segs - s) * 0.48f
                mb.addQuad(
                    MatId.CANVAS_COLOR,
                    prevRx, prevRy, prevRz, 0f, v0,
                    prevLx, prevLy, prevLz, 1.2f, v0,
                    lx, ly, lz, 1.2f, v1,
                    rx, ry, rz, 0f, v1,
                    1.0f, 0.72f, 0.22f,
                    custom = CustomWorldMat.SMELTER_MOLTEN
                )
            }
            prevLx = lx; prevLy = ly; prevLz = lz
            prevRx = rx; prevRy = ry; prevRz = rz
        }
    }

    /** Adds a sculpted parasitic flank cinder cone with jagged dark scoria rim & glowing inner molten crater! */
    private fun addParasiticCinderCone(mb: VolcanoMeshBuf, cx: Float, cz: Float, craterR: Float, seed: Int) {
        val rimSegs = 10
        for (k in 0 until rimSegs) {
            val a = TWO_PI * k / rimSegs + seed * 0.17f
            val px = cx + cos(a) * craterR
            val pz = cz + sin(a) * craterR
            val py = WorldGeography.renderedTerrainY(px, pz) - 5.5f
            mb.addBasaltColumn(
                px, py, pz,
                radBot = 9.5f + (k % 3) * 2.5f, radTop = 5.5f + (k % 2) * 1.8f,
                height = 14f + (k % 4) * 4.5f,
                sides = 6, rotY = a,
                r = if (k % 3 == 0) 0.30f else 0.16f,
                g = if (k % 3 == 0) 0.15f else 0.15f,
                b = if (k % 3 == 0) 0.11f else 0.16f,
                botHeatR = 0.24f, botHeatG = 0.07f
            )
        }
        val poolY = WorldGeography.renderedTerrainY(cx, cz) + 2.2f
        val pr = craterR * 0.76f
        for (k in 0 until rimSegs) {
            val a0 = TWO_PI * k / rimSegs
            val a1 = TWO_PI * (k + 1) / rimSegs
            mb.addTri(
                MatId.CANVAS_COLOR,
                cx, poolY + 1.2f, cz, 0.5f, 0.5f,
                cx + cos(a1) * pr, poolY, cz + sin(a1) * pr, 0.5f + cos(a1) * 0.8f, 0.5f + sin(a1) * 0.8f,
                cx + cos(a0) * pr, poolY, cz + sin(a0) * pr, 0.5f + cos(a0) * 0.8f, 0.5f + sin(a0) * 0.8f,
                1.0f, 0.72f, 0.18f,
                custom = CustomWorldMat.SMELTER_MOLTEN
            )
        }
    }

    /**
     * Sculpts a high-resolution 44-segment terrain-hugging downhill-flowing 3D molten lava river
     * (`SMELTER_MOLTEN`) with crisp arc-length UV tiling, continuous dark jagged basalt levees,
     * optional natural cooled lava-tube crust bridges, lower fork, and sizzling coastal lava delta!
     */
    private fun addFlowingLavaRiverRibbon(
        mb: VolcanoMeshBuf,
        cx: Float, cz: Float,
        baseAng: Float,
        r0: Float, r1: Float,
        w0: Float, w1: Float,
        meanderPhase: Float,
        forkAtR: Float,
        forkSign: Float = 1f,
        addBridges: Boolean = false,
        addCoastalDelta: Boolean = false
    ) {
        fun buildBranch(startR: Float, endR: Float, branchAngleBias: Float) {
            val segs = 44
            var prevLx = 0f; var prevLy = 0f; var prevLz = 0f
            var prevRx = 0f; var prevRy = 0f; var prevRz = 0f
            var prevMx = 0f; var prevMz = 0f
            var accumV = 40f // decreases downhill so SMELTER_MOLTEN `-mt` UV scroll visibly surges DOWNHILL!
            for (s in 0..segs) {
                val t = s.toFloat() / segs
                val rNow = startR + (endR - startR) * t
                val prog = ((rNow - r0) / max(1f, r1 - r0)).coerceIn(0f, 1f)
                val meander = sin(prog * 9.5f + meanderPhase) * 0.16f
                val forkShift = if (branchAngleBias != 0f) {
                    val ft = ((rNow - forkAtR) / max(1f, 200f)).coerceIn(0f, 1f)
                    branchAngleBias * (ft * ft * (3f - 2f * ft))
                } else 0f
                val ang = baseAng + meander + forkShift
                val mx = cx + cos(ang) * rNow
                val mz = cz + sin(ang) * rNow
                val hw = (w0 + (w1 - w0) * prog) * (if (branchAngleBias != 0f) 0.72f else 0.88f)
                val px = -sin(ang) * hw
                val pz = cos(ang) * hw
                val lx = mx - px; val lz = mz - pz
                val rx = mx + px; val rz = mz + pz
                val ly = WorldGeography.renderedTerrainY(lx, lz) + 1.05f
                val ry = WorldGeography.renderedTerrainY(rx, rz) + 1.05f
                if (s > 0 && (ly > 0.6f || ry > 0.6f)) {
                    val stepD = sqrt((mx - prevMx) * (mx - prevMx) + (mz - prevMz) * (mz - prevMz))
                    val v0 = accumV
                    accumV -= stepD * 0.068f
                    val v1 = accumV
                    val uSpan = (hw * 0.12f).coerceIn(1.1f, 2.8f)
                    val cool = 1f - prog * 0.28f
                    mb.addQuad(
                        MatId.CANVAS_COLOR,
                        prevLx, prevLy, prevLz, 0f, v0,
                        prevRx, prevRy, prevRz, uSpan, v0,
                        rx, ry, rz, uSpan, v1,
                        lx, ly, lz, 0f, v1,
                        1.0f, 0.64f * cool, 0.15f * cool,
                        custom = CustomWorldMat.SMELTER_MOLTEN
                    )
                }
                // Continuous sculpted dark jagged basalt levee walls lining BOTH banks!
                if (s in 2 until segs - 1 && s % 2 == 0 && (ly > 3.5f || ry > 3.5f)) {
                    for (side in floatArrayOf(-1f, 1f)) {
                        val bx = mx + px * side * 1.38f
                        val bz = mz + pz * side * 1.38f
                        val by = WorldGeography.renderedTerrainY(bx, bz) - 3.8f
                        mb.addBasaltColumn(
                            bx, by, bz,
                            radBot = hw * 0.50f, radTop = hw * 0.28f,
                            height = 7.5f + (s % 4) * 2.5f,
                            sides = 6, rotY = ang + side * 0.5f,
                            r = 0.12f, g = 0.115f, b = 0.125f,
                            botHeatR = 0.26f, botHeatG = 0.08f
                        )
                    }
                }
                // Natural cooled dark basalt lava-tube crust bridges spanning the live river!
                if (addBridges && branchAngleBias == 0f && (s == 12 || s == 26) && ly > 18f) {
                    mb.addLavaCrustBridge(mx, mz, flowAng = ang, halfSpan = hw, bridgeLength = 22f + (s % 3) * 5f)
                }
                // Sizzling Coastal Lava Delta fanning out into black basalt lobes at the foot of the river!
                if (addCoastalDelta && branchAngleBias == 0f && s == segs) {
                    for (dl in -2..2) {
                        val da = ang + dl * 0.26f
                        val dx = mx + cos(da) * (24f + abs(dl) * 8f)
                        val dz = mz + sin(da) * (24f + abs(dl) * 8f)
                        val dy = max(WorldGeography.renderedTerrainY(dx, dz), 0.2f)
                        mb.addBasaltColumn(
                            dx, dy - 3.5f, dz,
                            radBot = 16f - abs(dl) * 2f, radTop = 11f - abs(dl) * 1.5f,
                            height = 5.5f + (2 - abs(dl)) * 1.6f,
                            sides = 6, rotY = da,
                            r = 0.10f, g = 0.095f, b = 0.105f,
                            botHeatR = 0.34f, botHeatG = 0.10f
                        )
                    }
                }
                prevLx = lx; prevLy = ly; prevLz = lz
                prevRx = rx; prevRy = ry; prevRz = rz
                prevMx = mx; prevMz = mz
            }
        }

        buildBranch(r0, r1, 0f)
        if (forkAtR > r0 && forkAtR < r1) {
            buildBranch(forkAtR, r1 * 0.96f, 0.32f * forkSign)
        }
    }
}
