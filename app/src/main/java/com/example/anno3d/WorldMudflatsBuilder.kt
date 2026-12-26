package com.example.anno3d

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class WorldMudflatsData(
    val matChunks: List<WorldMatChunk>,
    val shadowVerts: FloatArray,
    val waterVerts: FloatArray
)

/**
 * Ultra-Detailed Multi-Continent Mudland & Tidal Mudflat Builder ("진흙지대").
 *
 * Builds 16 sprawling, terrain-conforming wet mudflats, alluvial marshes, pottery-clay bogs,
 * peat fens, tropical mangrove muds, and coastal intertidal mudflats (갯벌) across Aurelia
 * and all 8 outer continents with:
 * - Organic multi-harmonic mud beds using glistening wet PBR mud (CustomWorldMat.PIG_MUD_GROUND)
 * - Live animated reflective rainwater & tidal mud puddles (exact 5-float/vertex waterVerts)
 * - Sculpted glossy mud mounds, half-sunken river rocks, driftwood logs & sunken cart wheels
 * - Dense clusters of cattails (부들), marsh reeds, floating lily pads & weeping marsh willows / mangroves
 * - Weathered oak duckboard walkways bridging over sticky bog pools
 */
object WorldMudflatsBuilder {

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

    private fun shoreWobble(ang: Float, seed: Int): Float {
        val p1 = (seed % 19) * 0.41f
        val p2 = (seed % 31) * 0.29f
        return 1f + 0.13f * sin(ang * 2f + p1) +
            0.09f * cos(ang * 3f - p2) +
            0.05f * sin(ang * 5f + p1 * 1.4f)
    }

    private data class MudPalette(
        val dryR: Float, val dryG: Float, val dryB: Float,
        val midR: Float, val midG: Float, val midB: Float,
        val wetR: Float, val wetG: Float, val wetB: Float
    )

    private fun paletteFor(style: WorldGeography.MudflatStyle): MudPalette = when (style) {
        WorldGeography.MudflatStyle.ALLUVIAL_MARSH -> MudPalette(
            1.02f, 0.94f, 0.84f,
            0.80f, 0.72f, 0.62f,
            0.40f, 0.36f, 0.31f
        )
        WorldGeography.MudflatStyle.CLAY_BOG -> MudPalette(
            1.08f, 0.92f, 0.74f,
            0.94f, 0.78f, 0.62f,
            0.48f, 0.40f, 0.32f
        )
        WorldGeography.MudflatStyle.COASTAL_TIDAL_FLAT -> MudPalette(
            0.88f, 0.86f, 0.82f,
            0.70f, 0.70f, 0.68f,
            0.38f, 0.40f, 0.42f
        )
        WorldGeography.MudflatStyle.TROPICAL_MANGROVE_MUD -> MudPalette(
            0.84f, 0.78f, 0.66f,
            0.66f, 0.62f, 0.52f,
            0.32f, 0.32f, 0.27f
        )
        WorldGeography.MudflatStyle.RED_CLAY_MIRE -> MudPalette(
            1.10f, 0.78f, 0.58f,
            0.98f, 0.64f, 0.48f,
            0.54f, 0.35f, 0.27f
        )
        WorldGeography.MudflatStyle.PEAT_FEN -> MudPalette(
            0.78f, 0.73f, 0.65f,
            0.60f, 0.56f, 0.50f,
            0.29f, 0.28f, 0.26f
        )
    }

    private data class MudPuddle(
        val lx: Float,
        val lz: Float,
        val rx: Float,
        val rz: Float,
        val rot: Float,
        val wobblePhase: Float
    )

    private class MudMeshBuilder {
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
            // Keep chunks spatially compact per mudflat zone for fast frustum culling!
            activeMap.clear()
        }

        fun bucket(mat: MatId, custom: CustomWorldMat = CustomWorldMat.NONE, needVerts: Int = 64): Bucket {
            val key = (mat.ordinal.toLong() shl 16) or custom.ordinal.toLong()
            val cur = activeMap[key]
            if (cur != null && cur.vertCount + needVerts < MAX_VERTS_PER_CHUNK) return cur
            val b = Bucket(mat, custom)
            buckets.add(b)
            activeMap[key] = b
            return b
        }

        fun addQuadWorld(
            mat: MatId, custom: CustomWorldMat = CustomWorldMat.NONE,
            ax: Float, ay: Float, az: Float, au: Float, av: Float,
            bx: Float, by: Float, bz: Float, bu: Float, bv: Float,
            cx: Float, cy: Float, cz: Float, cu: Float, cv: Float,
            dx: Float, dy: Float, dz: Float, du: Float, dv: Float,
            r: Float = 1f, g: Float = 1f, b: Float = 1f,
            aoA: Float = 1f, aoB: Float = 1f, aoC: Float = 1f, aoD: Float = 1f
        ) {
            val bk = bucket(mat, custom, 4)
            val ux = bx - ax; val uy = by - ay; val uz = bz - az
            val vx = cx - ax; val vy = cy - ay; val vz = cz - az
            var nx = uy * vz - uz * vy
            var ny = uz * vx - ux * vz
            var nz = ux * vy - uy * vx
            val len = sqrt(nx * nx + ny * ny + nz * nz)
            if (len > 1e-6f) { nx /= len; ny /= len; nz /= len } else { ny = 1f }
            val lr = lin(r); val lg = lin(g); val lb = lin(b)
            val i0 = bk.pushVert(ax, ay, az, nx, ny, nz, au, av, lr * aoA, lg * aoA, lb * aoA)
            val i1 = bk.pushVert(bx, by, bz, nx, ny, nz, bu, bv, lr * aoB, lg * aoB, lb * aoB)
            val i2 = bk.pushVert(cx, cy, cz, nx, ny, nz, cu, cv, lr * aoC, lg * aoC, lb * aoC)
            val i3 = bk.pushVert(dx, dy, dz, nx, ny, nz, du, dv, lr * aoD, lg * aoD, lb * aoD)
            bk.pushTri(i0, i1, i2)
            bk.pushTri(i0, i2, i3)
        }

        fun addBoxRot(
            mat: MatId, custom: CustomWorldMat = CustomWorldMat.NONE,
            cx: Float, yBot: Float, cz: Float,
            w: Float, h: Float, d: Float,
            yaw: Float,
            r: Float = 1f, g: Float = 1f, b: Float = 1f
        ) {
            val cY = cos(yaw); val sY = sin(yaw)
            val hw = w * 0.5f; val hd = d * 0.5f
            fun px(lx: Float, lz: Float) = cx + lx * cY - lz * sY
            fun pz(lx: Float, lz: Float) = cz + lx * sY + lz * cY
            val x00 = px(-hw, -hd); val z00 = pz(-hw, -hd)
            val x10 = px(hw, -hd);  val z10 = pz(hw, -hd)
            val x11 = px(hw, hd);   val z11 = pz(hw, hd)
            val x01 = px(-hw, hd);  val z01 = pz(-hw, hd)
            val y0 = yBot; val y1 = yBot + h
            addQuadWorld(mat, custom, x01, y0, z01, 0f, 1f, x11, y0, z11, 1f, 1f, x11, y1, z11, 1f, 0f, x01, y1, z01, 0f, 0f, r, g, b, 0.80f, 0.80f, 1f, 1f)
            addQuadWorld(mat, custom, x10, y0, z10, 0f, 1f, x00, y0, z00, 1f, 1f, x00, y1, z00, 1f, 0f, x10, y1, z10, 0f, 0f, r, g, b, 0.80f, 0.80f, 1f, 1f)
            addQuadWorld(mat, custom, x11, y0, z11, 0f, 1f, x10, y0, z10, 1f, 1f, x10, y1, z10, 1f, 0f, x11, y1, z11, 0f, 0f, r, g, b, 0.80f, 0.80f, 1f, 1f)
            addQuadWorld(mat, custom, x00, y0, z00, 0f, 1f, x01, y0, z01, 1f, 1f, x01, y1, z01, 1f, 0f, x00, y1, z00, 0f, 0f, r, g, b, 0.80f, 0.80f, 1f, 1f)
            addQuadWorld(mat, custom, x01, y1, z01, 0f, 1f, x11, y1, z11, 1f, 1f, x10, y1, z10, 1f, 0f, x00, y1, z00, 0f, 0f, r, g, b, 1f, 1f, 1f, 1f)
        }

        fun addCylinderWorld(
            mat: MatId, custom: CustomWorldMat = CustomWorldMat.NONE,
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            rBot: Float, rTop: Float,
            segs: Int = 7,
            r: Float = 1f, g: Float = 1f, b: Float = 1f,
            capTop: Boolean = true
        ) {
            val bk = bucket(mat, custom, segs * 4 + 4)
            val dx = x1 - x0; val dy = y1 - y0; val dz = z1 - z0
            val len = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(1e-4f)
            val ax = dx / len; val ay = dy / len; val az = dz / len
            // Build orthonormal frame (u, v) perpendicular to axis a
            var ux: Float; var uy: Float; var uz: Float
            if (kotlin.math.abs(ay) < 0.92f) {
                ux = az; uy = 0f; uz = -ax
            } else {
                ux = 1f; uy = 0f; uz = 0f
            }
            val uLen = sqrt(ux * ux + uy * uy + uz * uz).coerceAtLeast(1e-4f)
            ux /= uLen; uy /= uLen; uz /= uLen
            val vx = ay * uz - az * uy
            val vy = az * ux - ax * uz
            val vz = ax * uy - ay * ux

            val lr = lin(r); val lg = lin(g); val lb = lin(b)
            val baseIdx = bk.vertCount
            for (i in 0..segs) {
                val f = i.toFloat() / segs
                val a = f * TWO_PI
                val ca = cos(a); val sa = sin(a)
                val nx = ux * ca + vx * sa
                val ny = uy * ca + vy * sa
                val nz = uz * ca + vz * sa
                bk.pushVert(x0 + nx * rBot, y0 + ny * rBot, z0 + nz * rBot, nx, ny, nz, f * 1.4f, 1f, lr * 0.76f, lg * 0.76f, lb * 0.76f)
                bk.pushVert(x1 + nx * rTop, y1 + ny * rTop, z1 + nz * rTop, nx, ny, nz, f * 1.4f, 0f, lr, lg, lb)
            }
            for (i in 0 until segs) {
                val v0 = baseIdx + i * 2
                bk.pushTri(v0, v0 + 1, v0 + 2)
                bk.pushTri(v0 + 2, v0 + 1, v0 + 3)
            }
            if (capTop && rTop > 0.01f) {
                val cIdx = bk.pushVert(x1, y1, z1, ax, ay, az, 0.5f, 0.5f, lr, lg, lb)
                val rimStart = bk.vertCount
                for (i in 0..segs) {
                    val a = (i.toFloat() / segs) * TWO_PI
                    val ca = cos(a); val sa = sin(a)
                    val nx = ux * ca + vx * sa
                    val ny = uy * ca + vy * sa
                    val nz = uz * ca + vz * sa
                    bk.pushVert(x1 + nx * rTop, y1 + ny * rTop, z1 + nz * rTop, ax, ay, az, 0.5f + ca * 0.5f, 0.5f + sa * 0.5f, lr * 0.96f, lg * 0.96f, lb * 0.96f)
                }
                for (i in 0 until segs) {
                    bk.pushTri(cIdx, rimStart + i + 1, rimStart + i)
                }
            }
        }

        fun addEllipsoidWorld(
            mat: MatId, custom: CustomWorldMat = CustomWorldMat.NONE,
            cx: Float, cy: Float, cz: Float,
            rx: Float, ry: Float, rz: Float,
            rings: Int = 4, segs: Int = 7,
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
                    bk.pushVert(cx + nx * rx, cy + ny * ry, cz + nz * rz, nx, ny, nz, u * 1.8f, v * 1.8f, lr * ao, lg * ao, lb * ao)
                }
            }
            val stride = segs + 1
            for (ir in 0 until rings) {
                for (iseg in 0 until segs) {
                    val v0 = baseIdx + ir * stride + iseg
                    val v1 = v0 + 1
                    val v2 = v0 + stride
                    val v3 = v2 + 1
                    bk.pushTri(v0, v2, v1)
                    bk.pushTri(v1, v2, v3)
                }
            }
        }

        fun addShadowBlob(wx: Float, wz: Float, radius: Float) {
            val need = shadowSize + 6 * 5
            if (need > shadowArr.size) shadowArr = shadowArr.copyOf(max(shadowArr.size * 2, need))
            val sx = 0.763f; val sz = 0.646f
            val px = -sz; val pz = sx
            val cwx = wx + sx * radius * 0.30f
            val cwz = wz + sz * radius * 0.30f
            val halfL = radius * 1.08f
            val halfW = radius * 0.92f
            val x0 = cwx - sx * halfL - px * halfW; val z0 = cwz - sz * halfL - pz * halfW
            val x1 = cwx + sx * halfL - px * halfW; val z1 = cwz + sz * halfL - pz * halfW
            val x2 = cwx + sx * halfL + px * halfW; val z2 = cwz + sz * halfL + pz * halfW
            val x3 = cwx - sx * halfL + px * halfW; val z3 = cwz - sz * halfL + pz * halfW
            val y0 = WorldGeography.renderedTerrainY(x0, z0) + 0.165f
            val y1 = WorldGeography.renderedTerrainY(x1, z1) + 0.165f
            val y2 = WorldGeography.renderedTerrainY(x2, z2) + 0.165f
            val y3 = WorldGeography.renderedTerrainY(x3, z3) + 0.165f
            fun emit(vx: Float, vy: Float, vz: Float, u: Float, v: Float) {
                var o = shadowSize
                shadowArr[o++] = vx; shadowArr[o++] = vy; shadowArr[o++] = vz
                shadowArr[o++] = u; shadowArr[o++] = v
                shadowSize = o
            }
            emit(x0, y0, z0, -1f, -1f); emit(x1, y1, z1, 1f, -1f); emit(x2, y2, z2, 1f, 1f)
            emit(x0, y0, z0, -1f, -1f); emit(x2, y2, z2, 1f, 1f); emit(x3, y3, z3, -1f, 1f)
        }

        /** Live animated terrain-hugging muddy puddle disk (exact 5 floats/vertex for OCEAN_FS!). */
        fun addMudPuddleWater(
            wcx: Float, wcz: Float,
            rx: Float, rz: Float,
            rot: Float,
            wobblePhase: Float,
            segs: Int = 20
        ) {
            val need = waterSize + segs * 3 * 5
            if (need > waterArr.size) waterArr = waterArr.copyOf(max(waterArr.size * 2, need))
            val cR = cos(rot); val sR = sin(rot)
            val cy = WorldGeography.renderedTerrainY(wcx, wcz) + 0.145f
            fun emit(vx: Float, vy: Float, vz: Float, depthNeg: Float) {
                var o = waterSize
                waterArr[o++] = vx; waterArr[o++] = vy; waterArr[o++] = vz
                waterArr[o++] = depthNeg; waterArr[o++] = 0.0f
                waterSize = o
            }
            for (i in 0 until segs) {
                val a0 = (i.toFloat() / segs) * TWO_PI
                val a1 = ((i + 1).toFloat() / segs) * TWO_PI
                val w0 = 1f + 0.12f * sin(a0 * 2f + wobblePhase) + 0.07f * cos(a0 * 3f - wobblePhase * 0.7f)
                val w1 = 1f + 0.12f * sin(a1 * 2f + wobblePhase) + 0.07f * cos(a1 * 3f - wobblePhase * 0.7f)
                val lx0 = cos(a0) * rx * w0; val lz0 = sin(a0) * rz * w0
                val lx1 = cos(a1) * rx * w1; val lz1 = sin(a1) * rz * w1
                val wx0 = wcx + lx0 * cR - lz0 * sR
                val wz0 = wcz + lx0 * sR + lz0 * cR
                val wx1 = wcx + lx1 * cR - lz1 * sR
                val wz1 = wcz + lx1 * sR + lz1 * cR
                val wy0 = WorldGeography.renderedTerrainY(wx0, wz0) + 0.125f
                val wy1 = WorldGeography.renderedTerrainY(wx1, wz1) + 0.125f
                emit(wcx, cy, wcz, -0.34f)
                emit(wx1, wy1, wz1, -0.08f)
                emit(wx0, wy0, wz0, -0.08f)
            }
        }

        fun build(): WorldMudflatsData {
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
                        ) * 0.5f + 2.0f
                    )
                )
            }
            return WorldMudflatsData(
                matChunks = chunks,
                shadowVerts = shadowArr.copyOf(shadowSize),
                waterVerts = waterArr.copyOf(waterSize)
            )
        }
    }

    /** Builds a single lush cluster of wetland reeds & velvety brown cattails (부들). */
    private fun addCattailReedCluster(
        m: MudMeshBuilder,
        wx: Float, wz: Float,
        scale: Float, seed: Int
    ) {
        val gy = WorldGeography.renderedTerrainY(wx, wz) + 0.08f
        val bladeCount = 5 + (seed % 3)
        for (i in 0 until bladeCount) {
            val ang = (i.toFloat() / bladeCount) * TWO_PI + hash01(seed, i * 11) * 0.65f
            val h = (1.25f + hash01(seed, i * 13 + 3) * 1.15f) * scale
            val lean = (0.28f + hash01(seed, i * 17 + 7) * 0.36f) * scale
            val ox = cos(ang) * 0.16f * scale
            val oz = sin(ang) * 0.16f * scale
            val tx = ox + cos(ang) * lean
            val tz = oz + sin(ang) * lean
            val gShade = 0.72f + hash01(seed, i * 19 + 1) * 0.24f
            m.addCylinderWorld(
                MatId.FOLIAGE, CustomWorldMat.NONE,
                wx + ox, gy - 0.12f, wz + oz,
                wx + tx, gy + h, wz + tz,
                0.055f * scale, 0.014f * scale, 5,
                0.56f * gShade, 0.76f * gShade, 0.42f * gShade,
                capTop = false
            )
            // Signature velvety dark-cocoa cattail spike on 2-3 tallest stalks
            if (i < 3) {
                val headBot = 0.62f
                val headTop = 0.88f
                m.addCylinderWorld(
                    MatId.TIMBER_DARK, CustomWorldMat.NONE,
                    wx + ox + (tx - ox) * headBot, gy + h * headBot, wz + oz + (tz - oz) * headBot,
                    wx + ox + (tx - ox) * headTop, gy + h * headTop, wz + oz + (tz - oz) * headTop,
                    0.092f * scale, 0.088f * scale, 6,
                    0.50f, 0.29f, 0.16f,
                    capTop = true
                )
            }
        }
    }

    /** Builds a gnarled weeping marsh willow or tropical stilt-rooted mangrove framing the mudflat edge. */
    private fun addMarshTree(
        m: MudMeshBuilder,
        wx: Float, wz: Float,
        scale: Float,
        isMangrove: Boolean,
        seed: Int
    ) {
        val gy = WorldGeography.renderedTerrainY(wx, wz) + 0.06f
        val leanAng = hash01(seed, 3) * TWO_PI
        val leanX = cos(leanAng) * 0.75f * scale
        val leanZ = sin(leanAng) * 0.75f * scale
        val trunkH = (if (isMangrove) 3.4f else 3.8f) * scale

        // Arching stilt prop-roots rising directly out of the mud for tropical mangroves (or buttress roots for willows)
        val rootCount = if (isMangrove) 6 else 4
        for (i in 0 until rootCount) {
            val ra = (i.toFloat() / rootCount) * TWO_PI + hash01(seed, 10 + i) * 0.45f
            val rReach = (if (isMangrove) 1.85f else 0.95f) * scale
            val rJoinH = (if (isMangrove) 1.55f else 0.75f) * scale
            m.addCylinderWorld(
                MatId.TREE_BARK, CustomWorldMat.NONE,
                wx + cos(ra) * rReach, gy - 0.35f, wz + sin(ra) * rReach,
                wx + leanX * 0.35f, gy + rJoinH, wz + leanZ * 0.35f,
                0.18f * scale, 0.13f * scale, 5,
                0.78f, 0.72f, 0.64f
            )
        }
        // Main gnarled trunk
        m.addCylinderWorld(
            MatId.TREE_BARK, CustomWorldMat.NONE,
            wx, gy - 0.25f, wz,
            wx + leanX, gy + trunkH, wz + leanZ,
            0.42f * scale, 0.22f * scale, 7,
            0.80f, 0.76f, 0.68f
        )
        // Lush marsh willow / mangrove canopy lobes
        val topX = wx + leanX; val topY = gy + trunkH + 0.85f * scale; val topZ = wz + leanZ
        val lr = if (isMangrove) 0.56f else 0.74f
        val lg = if (isMangrove) 0.88f else 0.94f
        val lb = if (isMangrove) 0.48f else 0.62f
        m.addEllipsoidWorld(MatId.TREE_LEAVES, CustomWorldMat.NONE, topX, topY, topZ, 2.25f * scale, 1.55f * scale, 2.25f * scale, 5, 8, lr, lg, lb)
        for (i in 0 until 5) {
            val a = (i.toFloat() / 5f) * TWO_PI + hash01(seed, 30 + i) * 0.5f
            val lx = topX + cos(a) * 1.45f * scale
            val lz = topZ + sin(a) * 1.45f * scale
            val ly = topY - (if (isMangrove) 0.18f else 0.52f) * scale
            m.addEllipsoidWorld(MatId.TREE_LEAVES, CustomWorldMat.NONE, lx, ly, lz, 1.32f * scale, 1.25f * scale, 1.32f * scale, 4, 7, lr * 1.04f, lg * 1.02f, lb)
        }
        m.addShadowBlob(wx, wz, 2.85f * scale)
    }

    /** Builds a weathered timber duckboard walkway bridging safely across the wet mudflat! */
    private fun addMudBoardwalk(
        m: MudMeshBuilder,
        spec: WorldGeography.MudflatSpec,
        cR: Float, sR: Float
    ) {
        val halfSpan = spec.rx * 0.76f
        val plankCount = (halfSpan * 2f / 1.45f).toInt().coerceIn(24, 62)
        val boardW = 2.45f
        val sCurveAmp = spec.rz * 0.14f
        for (i in 0..plankCount) {
            val t = i.toFloat() / plankCount
            val lx = -halfSpan + t * halfSpan * 2f
            val lz = sin(t * PI.toFloat() * 1.5f + (spec.seed % 5) * 0.5f) * sCurveAmp
            val dLx = 1.0f
            val dLz = cos(t * PI.toFloat() * 1.5f + (spec.seed % 5) * 0.5f) * sCurveAmp * (PI.toFloat() * 1.5f / (halfSpan * 2f))
            val wx = spec.x + lx * cR - lz * sR
            val wz = spec.z + lx * sR + lz * cR
            val wDx = dLx * cR - dLz * sR
            val wDz = dLx * sR + dLz * cR
            val yaw = kotlin.math.atan2(wDz, wDx)
            val gy = WorldGeography.renderedTerrainY(wx, wz)
            val deckY = gy + 0.36f + sin(i * 0.7f) * 0.018f
            val tone = 0.78f + hash01(spec.seed, 400 + i) * 0.16f
            // Individual rustic weathered oak cross-plank
            m.addBoxRot(
                MatId.TIMBER_BARN, CustomWorldMat.NONE,
                wx, deckY, wz,
                1.18f, 0.13f, boardW,
                yaw,
                tone * 0.92f, tone * 0.82f, tone * 0.70f
            )
            // Driven timber support pilings every 4 planks + occasional weathered guide post
            if (i % 4 == 0) {
                val nx = -sin(yaw); val nz = cos(yaw)
                for (side in floatArrayOf(-1f, 1f)) {
                    val px = wx + nx * (boardW * 0.44f * side)
                    val pz = wz + nz * (boardW * 0.44f * side)
                    val isGuide = (i % 8 == 0 && ((i / 8) % 2 == 0) == (side > 0f))
                    val postTop = if (isGuide) deckY + 1.05f else deckY + 0.04f
                    m.addCylinderWorld(
                        MatId.TIMBER_DARK, CustomWorldMat.NONE,
                        px, gy - 0.55f, pz,
                        px, postTop, pz,
                        0.15f, 0.12f, 6,
                        0.72f, 0.64f, 0.56f
                    )
                }
            }
        }
    }

    /** Builds a half-sunken spoked wooden cart wheel stuck dramatically in thick wet mud! */
    private fun addSunkenCartWheel(m: MudMeshBuilder, wx: Float, wz: Float, yaw: Float) {
        val gy = WorldGeography.renderedTerrainY(wx, wz) + 0.04f
        val rWheel = 1.05f
        val segs = 12
        val cY = cos(yaw); val sY = sin(yaw)
        // Tilt wheel ~38 degrees into the squelchy mud
        val tilt = 0.64f
        val cT = cos(tilt); val sT = sin(tilt)
        fun wheelPt(a: Float, rad: Float): FloatArray {
            val lx = cos(a) * rad
            val ly = sin(a) * rad * cT
            val lz = sin(a) * rad * sT
            return floatArrayOf(wx + lx * cY - lz * sY, gy + 0.18f + ly, wz + lx * sY + lz * cY)
        }
        // Rim segments & 6 wooden spokes
        for (i in 0 until segs) {
            val a0 = (i.toFloat() / segs) * TWO_PI
            val a1 = ((i + 1).toFloat() / segs) * TWO_PI
            val p0 = wheelPt(a0, rWheel)
            val p1 = wheelPt(a1, rWheel)
            m.addCylinderWorld(MatId.TIMBER_DARK, CustomWorldMat.NONE, p0[0], p0[1], p0[2], p1[0], p1[1], p1[2], 0.10f, 0.10f, 5, 0.72f, 0.60f, 0.48f)
            if (i % 2 == 0) {
                m.addCylinderWorld(MatId.TIMBER_BARN, CustomWorldMat.NONE, wx, gy + 0.18f, wz, p0[0], p0[1], p0[2], 0.065f, 0.055f, 5, 0.76f, 0.65f, 0.54f)
            }
        }
        m.addEllipsoidWorld(MatId.TIMBER_DARK, CustomWorldMat.NONE, wx, gy + 0.18f, wz, 0.22f, 0.22f, 0.22f, 4, 6, 0.66f, 0.56f, 0.46f)
    }

    /** Builds one complete sprawling Mudland / Mudflat zone. */
    private fun buildSingleMudflat(m: MudMeshBuilder, spec: WorldGeography.MudflatSpec) {
        val pal = paletteFor(spec.style)
        val cR = cos(spec.rot)
        val sR = sin(spec.rot)

        fun toWorldX(lx: Float, lz: Float): Float = spec.x + lx * cR - lz * sR
        fun toWorldZ(lx: Float, lz: Float): Float = spec.z + lx * sR + lz * cR

        // 1. Deterministically place 6 organic rainwater/tidal mud puddles across the mudflat
        val puddleCount = if (spec.isAurelia) 6 else 5
        val puddles = ArrayList<MudPuddle>(puddleCount)
        for (i in 0 until puddleCount) {
            val ang = (i.toFloat() / puddleCount) * TWO_PI + hash01(spec.seed, 10 + i) * 0.65f
            val distF = if (i == 0) 0.14f else 0.34f + hash01(spec.seed, 30 + i) * 0.30f
            val lx = cos(ang) * spec.rx * distF
            val lz = sin(ang) * spec.rz * distF
            val prx = (spec.rx * (0.14f + hash01(spec.seed, 50 + i) * 0.09f)).coerceIn(6.5f, 19.5f)
            val prz = (spec.rz * (0.14f + hash01(spec.seed, 70 + i) * 0.08f)).coerceIn(5.5f, 16.0f)
            val prot = hash01(spec.seed, 90 + i) * PI.toFloat()
            val wPhase = hash01(spec.seed, 110 + i) * TWO_PI
            puddles.add(MudPuddle(lx, lz, prx, prz, prot, wPhase))
        }

        // Helper: returns wetness [0..1] from proximity to mud puddles & central low mire
        fun puddleDepthFactor(lx: Float, lz: Float): Float {
            var best = 0f
            for (p in puddles) {
                val dx = lx - p.lx; val dz = lz - p.lz
                val cp = cos(-p.rot); val sp = sin(-p.rot)
                val px = dx * cp - dz * sp
                val pz = dx * sp + dz * cp
                val nd = hypot(px / p.rx, pz / p.rz)
                if (nd < 1.55f) {
                    val v = (1f - ((nd - 0.68f) / 0.87f).coerceIn(0f, 1f))
                    if (v > best) best = v
                }
            }
            return best
        }

        // 2. High-Resolution Organic Polar Concentric-Ring Wet Mud Bed (CustomWorldMat.PIG_MUD_GROUND!)
        val rings = 14
        val segs = 44
        val bk = m.bucket(MatId.PASTURE_GROUND, CustomWorldMat.PIG_MUD_GROUND, (rings + 1) * (segs + 1) + 4)
        val uvScale = 0.14f

        // Center vertex
        val centerWet = max(0.55f, puddleDepthFactor(0f, 0f))
        val cRCol = lin(pal.midR + (pal.wetR - pal.midR) * centerWet)
        val cGCol = lin(pal.midG + (pal.wetG - pal.midG) * centerWet)
        val cBCol = lin(pal.midB + (pal.wetB - pal.midB) * centerWet)
        val centerDip = if (centerWet > 0.62f) -0.07f * ((centerWet - 0.62f) / 0.38f) else 0f
        val cIdx = bk.pushVert(
            spec.x, WorldGeography.renderedTerrainY(spec.x, spec.z) + 0.145f + centerDip, spec.z,
            0f, 1f, 0f, 0f, 0f, cRCol, cGCol, cBCol
        )

        val ringBase = bk.vertCount
        val stride = segs + 1
        for (ir in 1..rings) {
            val rFrac = ir.toFloat() / rings
            // Outer ring tucks -0.22u smoothly beneath natural grass/sand so ZERO floating seam ever shows!
            val edgeLift = when {
                rFrac >= 0.995f -> -0.22f
                rFrac > 0.84f -> -0.22f + 0.365f * ((1f - rFrac) / 0.16f)
                else -> 0.145f
            }
            val dryRimT = ((rFrac - 0.66f) / 0.34f).coerceIn(0f, 1f)
            for (iseg in 0..segs) {
                val ang = (iseg.toFloat() / segs) * TWO_PI
                val wob = shoreWobble(ang, spec.seed)
                val lx = cos(ang) * spec.rx * wob * rFrac
                val lz = sin(ang) * spec.rz * wob * rFrac
                val wx = toWorldX(lx, lz)
                val wz = toWorldZ(lx, lz)
                val baseH = WorldGeography.renderedTerrainY(wx, wz)

                val pWet = puddleDepthFactor(lx, lz)
                val ripple = (sin(lx * 0.24f + lz * 0.19f) * 0.5f + cos(lx * 0.42f - lz * 0.33f) * 0.5f)
                val microLift = if (rFrac < 0.88f) ripple * 0.028f else 0f
                // Dish mud bed gently underneath shimmering water puddles so water sits neatly in sunken hollows
                val puddleDish = if (pWet > 0.48f && rFrac < 0.88f) -0.105f * ((pWet - 0.48f) / 0.52f) else 0f
                val wy = baseH + edgeLift + microLift + puddleDish

                // Smooth terrain normal
                val hx = WorldGeography.renderedTerrainY(wx + 1.2f, wz) - WorldGeography.renderedTerrainY(wx - 1.2f, wz)
                val hz = WorldGeography.renderedTerrainY(wx, wz + 1.2f) - WorldGeography.renderedTerrainY(wx, wz - 1.2f)
                var nx = -hx; var ny = 2.4f; var nz = -hz
                val nLen = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-4f)
                nx /= nLen; ny /= nLen; nz /= nLen

                // Rich moisture color gradient: dry sun-baked clay rim -> squelchy mid-mud -> glossy dark wet mire
                val wetBlend = max(pWet, (1f - rFrac) * 0.48f + (ripple * 0.14f + 0.14f)).coerceIn(0f, 1f)
                val baseR = pal.midR + (pal.dryR - pal.midR) * dryRimT
                val baseG = pal.midG + (pal.dryG - pal.midG) * dryRimT
                val baseB = pal.midB + (pal.dryB - pal.midB) * dryRimT
                val sr = (baseR + (pal.wetR - baseR) * wetBlend + ripple * 0.04f).coerceIn(0.20f, 1.12f)
                val sg = (baseG + (pal.wetG - baseG) * wetBlend + ripple * 0.03f).coerceIn(0.18f, 1.06f)
                val sb = (baseB + (pal.wetB - baseB) * wetBlend + ripple * 0.025f).coerceIn(0.16f, 0.98f)

                bk.pushVert(wx, wy, wz, nx, ny, nz, lx * uvScale, lz * uvScale, lin(sr), lin(sg), lin(sb))
            }
        }
        // Connect center fan (ring 1)
        for (iseg in 0 until segs) {
            bk.pushTri(cIdx, ringBase + iseg + 1, ringBase + iseg)
        }
        // Connect outer concentric rings
        for (ir in 1 until rings) {
            val row0 = ringBase + (ir - 1) * stride
            val row1 = ringBase + ir * stride
            for (iseg in 0 until segs) {
                val v00 = row0 + iseg
                val v01 = v00 + 1
                val v10 = row1 + iseg
                val v11 = v10 + 1
                bk.pushTri(v00, v01, v11)
                bk.pushTri(v00, v11, v10)
            }
        }

        // 3. Emit Shimmering Animated Rainwater & Tidal Mud Puddles + Floating Lily Pads!
        for ((pIdx, p) in puddles.withIndex()) {
            val wcx = toWorldX(p.lx, p.lz)
            val wcz = toWorldZ(p.lx, p.lz)
            m.addMudPuddleWater(wcx, wcz, p.rx * 0.88f, p.rz * 0.88f, spec.rot + p.rot, p.wobblePhase, segs = 18)

            // Floating emerald lily pads & tiny cream marsh blossoms on freshwater mud puddles
            if (spec.style != WorldGeography.MudflatStyle.COASTAL_TIDAL_FLAT && pIdx < 4) {
                val lilyCount = 5 + (pIdx % 3)
                for (li in 0 until lilyCount) {
                    val la = hash01(spec.seed, 200 + pIdx * 23 + li * 7) * TWO_PI
                    val lr = (0.18f + hash01(spec.seed, 201 + pIdx * 23 + li * 7) * 0.45f)
                    val lwx = wcx + cos(la) * p.rx * lr
                    val lwz = wcz + sin(la) * p.rz * lr
                    val lwy = WorldGeography.renderedTerrainY(lwx, lwz) + 0.155f
                    val padR = 0.46f + hash01(spec.seed, 202 + pIdx * 23 + li * 7) * 0.34f
                    m.addCylinderWorld(
                        MatId.FOLIAGE, CustomWorldMat.NONE,
                        lwx, lwy - 0.02f, lwz,
                        lwx, lwy + 0.03f, lwz,
                        padR, padR * 0.96f, 7,
                        0.36f, 0.72f, 0.34f
                    )
                    if (li % 3 == 0) {
                        m.addEllipsoidWorld(MatId.CANVAS_COLOR, CustomWorldMat.NONE, lwx, lwy + 0.11f, lwz, 0.18f, 0.12f, 0.18f, 3, 6, 0.98f, 0.92f, 0.86f)
                    }
                }
            }
        }

        // 4. Sculpted Wet Mud Mounds, Silt Hummocks & Glossy Clay Clods
        val moundCount = if (spec.isAurelia) 24 else 16
        for (i in 0 until moundCount) {
            val ang = hash01(spec.seed, 310 + i * 5) * TWO_PI
            val rF = 0.14f + hash01(spec.seed, 311 + i * 5) * 0.72f
            val wob = shoreWobble(ang, spec.seed)
            val lx = cos(ang) * spec.rx * wob * rF
            val lz = sin(ang) * spec.rz * wob * rF
            val wx = toWorldX(lx, lz); val wz = toWorldZ(lx, lz)
            val gy = WorldGeography.renderedTerrainY(wx, wz)
            val mRx = 1.15f + hash01(spec.seed, 312 + i * 5) * 2.15f
            val mRz = 1.05f + hash01(spec.seed, 313 + i * 5) * 1.95f
            val mRy = 0.28f + hash01(spec.seed, 314 + i * 5) * 0.42f
            val wetTint = 0.72f + hash01(spec.seed, 315 + i * 5) * 0.28f
            m.addEllipsoidWorld(
                MatId.PASTURE_GROUND, CustomWorldMat.PIG_MUD_GROUND,
                wx, gy + 0.04f, wz,
                mRx, mRy, mRz, 4, 7,
                pal.midR * wetTint, pal.midG * wetTint, pal.midB * wetTint
            )
        }

        // 5. Half-Submerged Mossy River Stones & Bleached Tidal Shells (on Coastal Tidal Flats!)
        val rockCount = if (spec.isAurelia) 14 else 10
        for (i in 0 until rockCount) {
            val ang = hash01(spec.seed, 510 + i * 7) * TWO_PI
            val rF = 0.22f + hash01(spec.seed, 511 + i * 7) * 0.68f
            val wob = shoreWobble(ang, spec.seed)
            val wx = toWorldX(cos(ang) * spec.rx * wob * rF, sin(ang) * spec.rz * wob * rF)
            val wz = toWorldZ(cos(ang) * spec.rx * wob * rF, sin(ang) * spec.rz * wob * rF)
            val gy = WorldGeography.renderedTerrainY(wx, wz)
            val rr = 0.55f + hash01(spec.seed, 512 + i * 7) * 0.95f
            m.addEllipsoidWorld(
                MatId.STONE_LIGHT, CustomWorldMat.NONE,
                wx, gy + 0.06f, wz,
                rr * 1.25f, rr * 0.55f, rr, 4, 7,
                0.62f, 0.60f, 0.54f
            )
        }
        if (spec.style == WorldGeography.MudflatStyle.COASTAL_TIDAL_FLAT) {
            for (i in 0 until 26) {
                val ang = hash01(spec.seed, 600 + i * 5) * TWO_PI
                val rF = 0.16f + hash01(spec.seed, 601 + i * 5) * 0.72f
                val wob = shoreWobble(ang, spec.seed)
                val wx = toWorldX(cos(ang) * spec.rx * wob * rF, sin(ang) * spec.rz * wob * rF)
                val wz = toWorldZ(cos(ang) * spec.rx * wob * rF, sin(ang) * spec.rz * wob * rF)
                val gy = WorldGeography.renderedTerrainY(wx, wz) + 0.14f
                // Tiny bleached clam/oyster shell clusters + sculpted mud-crab burrow cones
                if (i % 2 == 0) {
                    m.addEllipsoidWorld(MatId.STONE_LIGHT, CustomWorldMat.NONE, wx, gy + 0.04f, wz, 0.34f, 0.11f, 0.26f, 3, 6, 0.94f, 0.92f, 0.86f)
                    m.addEllipsoidWorld(MatId.STONE_LIGHT, CustomWorldMat.NONE, wx + 0.42f, gy + 0.03f, wz + 0.25f, 0.26f, 0.09f, 0.22f, 3, 6, 0.90f, 0.88f, 0.84f)
                } else {
                    m.addCylinderWorld(MatId.PASTURE_GROUND, CustomWorldMat.PIG_MUD_GROUND, wx, gy - 0.05f, wz, wx, gy + 0.32f, wz, 0.42f, 0.12f, 6, pal.wetR * 1.15f, pal.wetG * 1.15f, pal.wetB * 1.15f)
                }
            }
        }

        // 6. Half-Submerged Mossy Driftwood Logs & Sunken Wooden Cart Wheel Storytelling Prop
        val logCount = if (spec.isAurelia) 6 else 4
        for (i in 0 until logCount) {
            val ang = hash01(spec.seed, 700 + i * 9) * TWO_PI
            val rF = 0.25f + hash01(spec.seed, 701 + i * 9) * 0.56f
            val wob = shoreWobble(ang, spec.seed)
            val wx = toWorldX(cos(ang) * spec.rx * wob * rF, sin(ang) * spec.rz * wob * rF)
            val wz = toWorldZ(cos(ang) * spec.rx * wob * rF, sin(ang) * spec.rz * wob * rF)
            val logYaw = hash01(spec.seed, 702 + i * 9) * TWO_PI
            val logLen = 2.6f + hash01(spec.seed, 703 + i * 9) * 2.4f
            val x1 = wx + cos(logYaw) * logLen
            val z1 = wz + sin(logYaw) * logLen
            val gy0 = WorldGeography.renderedTerrainY(wx, wz) + 0.02f
            val gy1 = WorldGeography.renderedTerrainY(x1, z1) + 0.26f
            m.addCylinderWorld(MatId.TREE_BARK, CustomWorldMat.NONE, wx, gy0, wz, x1, gy1, z1, 0.30f, 0.22f, 6, 0.64f, 0.58f, 0.50f)
        }
        if (spec.isAurelia && spec.hasBoardwalk) {
            val wheelWx = toWorldX(spec.rx * 0.18f, spec.rz * 0.26f)
            val wheelWz = toWorldZ(spec.rx * 0.18f, spec.rz * 0.26f)
            addSunkenCartWheel(m, wheelWx, wheelWz, spec.rot + 0.65f)
        }

        // 7. Dense Clusters of Cattails (부들) & Wetland Reeds ringing puddles and mudflat shores!
        val reedCount = if (spec.isAurelia) 40 else 28
        for (i in 0 until reedCount) {
            val ang = (i.toFloat() / reedCount) * TWO_PI + hash01(spec.seed, 800 + i * 3) * 0.28f
            val wob = shoreWobble(ang, spec.seed)
            val rF = if (i % 3 == 0) 0.42f + hash01(spec.seed, 801 + i * 3) * 0.34f else 0.78f + hash01(spec.seed, 802 + i * 3) * 0.20f
            val wx = toWorldX(cos(ang) * spec.rx * wob * rF, sin(ang) * spec.rz * wob * rF)
            val wz = toWorldZ(cos(ang) * spec.rx * wob * rF, sin(ang) * spec.rz * wob * rF)
            val rScale = 0.85f + hash01(spec.seed, 803 + i * 3) * 0.55f
            addCattailReedCluster(m, wx, wz, rScale, spec.seed + i * 31)
        }

        // 8. Weathered Oak Duckboard Walkway bridging cleanly over the sticky wet mudflat!
        if (spec.hasBoardwalk) {
            addMudBoardwalk(m, spec, cR, sR)
        }

        // 9. Sculpted Marsh Willows / Stilt-Rooted Tropical Mangroves framing the outer mudflat banks
        val isMangrove = spec.style == WorldGeography.MudflatStyle.TROPICAL_MANGROVE_MUD
        val treeCount = if (isMangrove) 10 else if (spec.isAurelia) 8 else 6
        for (i in 0 until treeCount) {
            val ang = (i.toFloat() / treeCount) * TWO_PI + hash01(spec.seed, 900 + i * 5) * 0.42f
            val wob = shoreWobble(ang, spec.seed)
            val rF = if (isMangrove && i % 3 == 0) 0.54f + hash01(spec.seed, 901 + i) * 0.24f else 0.88f + hash01(spec.seed, 902 + i) * 0.12f
            val wx = toWorldX(cos(ang) * spec.rx * wob * rF, sin(ang) * spec.rz * wob * rF)
            val wz = toWorldZ(cos(ang) * spec.rx * wob * rF, sin(ang) * spec.rz * wob * rF)
            if (spec.isAurelia && WorldGeography.isNearCitadelWall(wx, wz, 9.5f)) continue
            val tScale = 1.05f + hash01(spec.seed, 903 + i) * 0.45f
            addMarshTree(m, wx, wz, tScale, isMangrove, spec.seed + i * 53)
        }

        m.flushZone()
    }

    fun buildMudflats(includeAurelia: Boolean, includeOuter: Boolean): WorldMudflatsData {
        val m = MudMeshBuilder()
        for (spec in WorldGeography.mudflatSites) {
            if (spec.isAurelia && !includeAurelia) continue
            if (!spec.isAurelia && !includeOuter) continue
            buildSingleMudflat(m, spec)
        }
        return m.build()
    }
}
