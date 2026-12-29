package com.example.anno3d

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class WorldPotteryData(
    val matChunks: List<WorldMatChunk>,
    val shadowVerts: FloatArray,
    val waterVerts: FloatArray
)

data class PotteryWorkerUnitMesh(
    val bodyVerts: FloatArray,
    val coatVerts: FloatArray,
    val metalVerts: FloatArray
)

enum class PotteryWorkerRole {
    WHEEL_POTTER,
    KILN_STOKER,
    POTTERY_PORTER
}

data class PotteryWorkerActor(
    val role: PotteryWorkerRole,
    val homeLx: Float,
    val homeLz: Float,
    val faceYaw: Float,
    val shirtR: Float,
    val shirtG: Float,
    val shirtB: Float,
    val phaseOffset: Float,
    val loopIndex: Int
)

/**
 * Ultra-Detailed Anno 1800 Artisan Pottery Workshop & Brick Kiln Estate ("아노 도예 공방")
 * Sited on the sunlit NE Artisan Terrace at (POTTERY_X = 152, POTTERY_Z = -100),
 * strictly outside the locked ±72 x ±62 village, connected to the Clinic & NE Boulevard.
 *
 * Features:
 * - 40m x 32m warm limestone & terracotta-brick courtyard with dwarf walls, brass lanterns,
 *   and twin arched terracotta-brick portals crowned with giant ornamental ceramic amphora finials
 * - Grand 2-Story Half-Timbered Pottery Studio & Glazing Hall with terracotta clay-tile roof,
 *   gilded amphora guild signboard, arched workshop windows, and shaded South Potter's Wheel Veranda
 *   housing 4 detailed kick-wheel potter's stations with clay vessels in progress
 * - East Wing: Twin Domed Brick Beehive Kilns bound with forged iron tension hoops, tall brick flue
 *   chimneys, glowing molten-ember firebox on Kiln 1, freshly fired amphorae visible inside Kiln 2,
 *   and a covered split-firewood fuel shed
 * - West Wing: Sunken timber-framed Clay Levigation & Settling Pool (animated waterVerts), sculpted
 *   wet terracotta clay mounds, wooden pug-mill mixing vat, and raw clay kneading workbench
 * - South Courtyard: 3 multi-tier canvas-shaded Ceramic Drying Racks lined with 40+ lathe-turned
 *   terracotta amphorae, celadon jade vases, white moon jars, cobalt-blue porcelain & ochre pitchers,
 *   plus a Glaze Painting Table with colorful glaze buckets and a pottery shipping handcart
 * - 8 Animated Articulated Potters, Kiln Stokers & Ceramic Porters bringing the estate to life
 */
object WorldPotteryWorkshopBuilder {

    private const val VERTEX_FLOATS = 11
    private const val TWO_PI = (PI * 2.0).toFloat()
    private const val MAX_VERTS_PER_CHUNK = 24000

    private fun lin(c: Float): Float = c.coerceIn(0f, 1f).pow(2.2f)

    internal fun renderedTerrainY(px: Float, pz: Float): Float =
        WorldMilitaryBarracksBuilder.renderedTerrainY(px, pz)

    private class PotteryMeshBuilder(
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

        private val completed = ArrayList<WorldMatChunk>()
        private val buckets = LinkedHashMap<Pair<MatId, CustomWorldMat>, Bucket>()
        private var shadowBuf = FloatArray(4096)
        private var shadowSize = 0
        private var waterBuf = FloatArray(1024)
        private var waterSize = 0

        private fun groundY(lx: Float, lz: Float): Float = renderedTerrainY(ox + lx, oz + lz)

        private fun bucketFor(mat: MatId, custom: CustomWorldMat = CustomWorldMat.NONE, needV: Int = 64): Bucket {
            val key = mat to custom
            var b = buckets[key]
            if (b != null && b.vertCount + needV > MAX_VERTS_PER_CHUNK) {
                flushBucket(b)
                b = null
            }
            if (b == null) {
                b = Bucket(mat, custom)
                buckets[key] = b
            }
            return b
        }

        private fun flushBucket(b: Bucket) {
            if (b.idxCount <= 0) return
            val cx = (b.minX + b.maxX) * 0.5f
            val cy = (b.minY + b.maxY) * 0.5f
            val cz = (b.minZ + b.maxZ) * 0.5f
            val dx = b.maxX - cx; val dy = b.maxY - cy; val dz = b.maxZ - cz
            val radius = sqrt(dx * dx + dy * dy + dz * dz) + 1.5f
            completed.add(
                WorldMatChunk(
                    b.mat,
                    b.verts.copyOf(b.vertCount * VERTEX_FLOATS),
                    b.indices.copyOf(b.idxCount),
                    cx, cy, cz, radius, b.custom
                )
            )
        }

        fun addShadowQuad(lx: Float, lz: Float, rx: Float, rz: Float, @Suppress("UNUSED_PARAMETER") alpha: Float = 0.42f) {
            val need = shadowSize + 30
            if (need > shadowBuf.size) shadowBuf = shadowBuf.copyOf(max(shadowBuf.size * 2, need))
            val wx = ox + lx; val wz = oz + lz
            val y0 = renderedTerrainY(wx - rx, wz - rz) + 0.055f
            val y1 = renderedTerrainY(wx + rx, wz - rz) + 0.055f
            val y2 = renderedTerrainY(wx + rx, wz + rz) + 0.055f
            val y3 = renderedTerrainY(wx - rx, wz + rz) + 0.055f
            fun put(px: Float, py: Float, pz: Float, u: Float, v: Float) {
                shadowBuf[shadowSize++] = px; shadowBuf[shadowSize++] = py; shadowBuf[shadowSize++] = pz
                shadowBuf[shadowSize++] = u; shadowBuf[shadowSize++] = v
            }
            put(wx - rx, y0, wz - rz, -1f, -1f)
            put(wx - rx, y3, wz + rz, -1f, 1f)
            put(wx + rx, y2, wz + rz, 1f, 1f)
            put(wx - rx, y0, wz - rz, -1f, -1f)
            put(wx + rx, y2, wz + rz, 1f, 1f)
            put(wx + rx, y1, wz - rz, 1f, -1f)
        }

        fun addWaterQuad(
            lx0: Float, lz0: Float, lx1: Float, lz1: Float, yOff: Float,
            @Suppress("UNUSED_PARAMETER") r: Float = 0.46f,
            @Suppress("UNUSED_PARAMETER") g: Float = 0.36f,
            @Suppress("UNUSED_PARAMETER") b: Float = 0.28f,
            depth: Float = 0.45f
        ) {
            val need = waterSize + 30
            if (need > waterBuf.size) waterBuf = waterBuf.copyOf(max(waterBuf.size * 2, need))
            val cy = groundY((lx0 + lx1) * 0.5f, (lz0 + lz1) * 0.5f) + yOff
            val x0 = ox + lx0; val x1 = ox + lx1
            val z0 = oz + lz0; val z1 = oz + lz1
            val waterU = -depth.coerceIn(0.25f, 0.55f)
            fun put(px: Float, pz: Float) {
                waterBuf[waterSize++] = px; waterBuf[waterSize++] = cy; waterBuf[waterSize++] = pz
                waterBuf[waterSize++] = waterU; waterBuf[waterSize++] = 0f
            }
            put(x0, z0); put(x0, z1); put(x1, z1)
            put(x0, z0); put(x1, z1); put(x1, z0)
        }

        fun addQuadW(
            mat: MatId,
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            x2: Float, y2: Float, z2: Float,
            x3: Float, y3: Float, z3: Float,
            u0: Float, v0: Float, u1: Float, v1: Float,
            sr: Float, sg: Float, sb: Float,
            custom: CustomWorldMat = CustomWorldMat.NONE
        ) {
            val ux = x1 - x0; val uy = y1 - y0; val uz = z1 - z0
            val vx = x3 - x0; val vy = y3 - y0; val vz = z3 - z0
            var nx = uy * vz - uz * vy
            var ny = uz * vx - ux * vz
            var nz = ux * vy - uy * vx
            val len = sqrt(nx * nx + ny * ny + nz * nz)
            if (len > 1e-6f) { nx /= len; ny /= len; nz /= len } else { nx = 0f; ny = 1f; nz = 0f }
            val lr = lin(sr); val lg = lin(sg); val lb = lin(sb)
            val b = bucketFor(mat, custom, 4)
            val i0 = b.pushVert(x0, y0, z0, nx, ny, nz, u0, v0, lr, lg, lb)
            val i1 = b.pushVert(x1, y1, z1, nx, ny, nz, u1, v0, lr, lg, lb)
            val i2 = b.pushVert(x2, y2, z2, nx, ny, nz, u1, v1, lr, lg, lb)
            val i3 = b.pushVert(x3, y3, z3, nx, ny, nz, u0, v1, lr, lg, lb)
            b.pushTri(i0, i1, i2)
            b.pushTri(i0, i2, i3)
        }

        fun addTriW(
            mat: MatId,
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            x2: Float, y2: Float, z2: Float,
            u0: Float, v0: Float, u1: Float, v1: Float, u2: Float, v2: Float,
            sr: Float, sg: Float, sb: Float,
            custom: CustomWorldMat = CustomWorldMat.NONE
        ) {
            val ux = x1 - x0; val uy = y1 - y0; val uz = z1 - z0
            val vx = x2 - x0; val vy = y2 - y0; val vz = z2 - z0
            var nx = uy * vz - uz * vy
            var ny = uz * vx - ux * vz
            var nz = ux * vy - uy * vx
            val len = sqrt(nx * nx + ny * ny + nz * nz)
            if (len > 1e-6f) { nx /= len; ny /= len; nz /= len } else { nx = 0f; ny = 1f; nz = 0f }
            val lr = lin(sr); val lg = lin(sg); val lb = lin(sb)
            val b = bucketFor(mat, custom, 3)
            val i0 = b.pushVert(x0, y0, z0, nx, ny, nz, u0, v0, lr, lg, lb)
            val i1 = b.pushVert(x1, y1, z1, nx, ny, nz, u1, v1, lr, lg, lb)
            val i2 = b.pushVert(x2, y2, z2, nx, ny, nz, u2, v2, lr, lg, lb)
            b.pushTri(i0, i1, i2)
        }

        /** Terrain-conforming ground apron subdivided into smooth grid cells. */
        fun addTerrainGrid(
            mat: MatId,
            lx0: Float, lz0: Float, lx1: Float, lz1: Float,
            nxCells: Int, nzCells: Int,
            yOff: Float, uScale: Float, vScale: Float,
            sr: Float, sg: Float, sb: Float,
            custom: CustomWorldMat = CustomWorldMat.NONE
        ) {
            val dx = (lx1 - lx0) / nxCells
            val dz = (lz1 - lz0) / nzCells
            for (ix in 0 until nxCells) {
                val ax = lx0 + ix * dx; val bx = ax + dx
                for (iz in 0 until nzCells) {
                    val az = lz0 + iz * dz; val bz = az + dz
                    val y00 = groundY(ax, az) + yOff
                    val y10 = groundY(bx, az) + yOff
                    val y11 = groundY(bx, bz) + yOff
                    val y01 = groundY(ax, bz) + yOff
                    addQuadW(
                        mat,
                        ox + ax, y00, oz + az,
                        ox + ax, y01, oz + bz,
                        ox + bx, y11, oz + bz,
                        ox + bx, y10, oz + az,
                        ax * uScale, az * vScale, bx * uScale, bz * vScale,
                        sr, sg, sb, custom
                    )
                }
            }
        }

        /** Axis-aligned box grounded relative to its center's terrain Y (or explicit baseY). */
        fun addBox(
            mat: MatId,
            lx0: Float, ly0: Float, lz0: Float,
            lx1: Float, ly1: Float, lz1: Float,
            sr: Float, sg: Float, sb: Float,
            uTile: Float = 0.25f,
            baseY: Float? = null,
            custom: CustomWorldMat = CustomWorldMat.NONE
        ) {
            val by = baseY ?: groundY((lx0 + lx1) * 0.5f, (lz0 + lz1) * 0.5f)
            val x0 = ox + lx0; val x1 = ox + lx1
            val y0 = by + ly0; val y1 = by + ly1
            val z0 = oz + lz0; val z1 = oz + lz1
            val w = abs(lx1 - lx0); val h = abs(ly1 - ly0); val d = abs(lz1 - lz0)
            // Top
            addQuadW(mat, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, 0f, 0f, w * uTile, d * uTile, sr, sg, sb, custom)
            // Front (+Z)
            addQuadW(mat, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 0f, 0f, w * uTile, h * uTile, sr * 0.94f, sg * 0.94f, sb * 0.94f, custom)
            // Back (-Z)
            addQuadW(mat, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 0f, 0f, w * uTile, h * uTile, sr * 0.88f, sg * 0.88f, sb * 0.88f, custom)
            // Right (+X)
            addQuadW(mat, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, 0f, 0f, d * uTile, h * uTile, sr * 0.91f, sg * 0.91f, sb * 0.91f, custom)
            // Left (-X)
            addQuadW(mat, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, 0f, 0f, d * uTile, h * uTile, sr * 0.86f, sg * 0.86f, sb * 0.86f, custom)
        }

        /** Rotated box around local center (cx, cz) with yaw rotY. */
        fun addRotBox(
            mat: MatId,
            cx: Float, ly0: Float, cz: Float,
            hx: Float, hy: Float, hz: Float,
            rotY: Float,
            sr: Float, sg: Float, sb: Float,
            uTile: Float = 0.25f,
            baseY: Float? = null,
            custom: CustomWorldMat = CustomWorldMat.NONE
        ) {
            val by = baseY ?: groundY(cx, cz)
            val c = cos(rotY); val s = sin(rotY)
            fun vx(dx: Float, dz: Float) = ox + cx + dx * c + dz * s
            fun vz(dx: Float, dz: Float) = oz + cz - dx * s + dz * c
            val y0 = by + ly0; val y1 = by + ly0 + hy
            val x00 = vx(-hx, -hz); val z00 = vz(-hx, -hz)
            val x10 = vx(hx, -hz); val z10 = vz(hx, -hz)
            val x11 = vx(hx, hz); val z11 = vz(hx, hz)
            val x01 = vx(-hx, hz); val z01 = vz(-hx, hz)
            val w = hx * 2f; val d = hz * 2f
            addQuadW(mat, x00, y1, z00, x01, y1, z01, x11, y1, z11, x10, y1, z10, 0f, 0f, w * uTile, d * uTile, sr, sg, sb, custom)
            addQuadW(mat, x01, y0, z01, x11, y0, z11, x11, y1, z11, x01, y1, z01, 0f, 0f, w * uTile, hy * uTile, sr * 0.94f, sg * 0.94f, sb * 0.94f, custom)
            addQuadW(mat, x10, y0, z10, x00, y0, z00, x00, y1, z00, x10, y1, z10, 0f, 0f, w * uTile, hy * uTile, sr * 0.88f, sg * 0.88f, sb * 0.88f, custom)
            addQuadW(mat, x11, y0, z11, x10, y0, z10, x10, y1, z10, x11, y1, z11, 0f, 0f, d * uTile, hy * uTile, sr * 0.91f, sg * 0.91f, sb * 0.91f, custom)
            addQuadW(mat, x00, y0, z00, x01, y0, z01, x01, y1, z01, x00, y1, z00, 0f, 0f, d * uTile, hy * uTile, sr * 0.86f, sg * 0.86f, sb * 0.86f, custom)
        }

        /** Smooth tapered cylinder / column / chimney drum. */
        fun addCylinder(
            mat: MatId,
            cx: Float, ly0: Float, cz: Float,
            rBot: Float, rTop: Float, h: Float,
            segs: Int,
            sr: Float, sg: Float, sb: Float,
            capTop: Boolean = true,
            baseY: Float? = null,
            custom: CustomWorldMat = CustomWorldMat.NONE
        ) {
            val by = baseY ?: groundY(cx, cz)
            val y0 = by + ly0; val y1 = y0 + h
            val wx = ox + cx; val wz = oz + cz
            for (i in 0 until segs) {
                val a0 = (i.toFloat() / segs) * TWO_PI
                val a1 = ((i + 1).toFloat() / segs) * TWO_PI
                val c0 = cos(a0); val s0 = sin(a0); val c1 = cos(a1); val s1 = sin(a1)
                val shade = 0.88f + 0.12f * c0
                addQuadW(
                    mat,
                    wx + c0 * rBot, y0, wz + s0 * rBot,
                    wx + c1 * rBot, y0, wz + s1 * rBot,
                    wx + c1 * rTop, y1, wz + s1 * rTop,
                    wx + c0 * rTop, y1, wz + s0 * rTop,
                    i.toFloat() / segs, 0f, (i + 1).toFloat() / segs, h * 0.5f,
                    sr * shade, sg * shade, sb * shade, custom
                )
                if (capTop && rTop > 0.01f) {
                    addTriW(
                        mat,
                        wx, y1, wz,
                        wx + c1 * rTop, y1, wz + s1 * rTop,
                        wx + c0 * rTop, y1, wz + s0 * rTop,
                        0.5f, 0.5f, 0.5f + c1 * 0.5f, 0.5f + s1 * 0.5f, 0.5f + c0 * 0.5f, 0.5f + s0 * 0.5f,
                        sr * 1.02f, sg * 1.02f, sb * 1.02f, custom
                    )
                }
            }
        }

        /** Smooth multi-ring lathe-revolved 3D geometry (for kilns, ceramic vases, amphorae, moon jars & bowls!). */
        fun addLathe(
            mat: MatId,
            cx: Float, ly0: Float, cz: Float,
            profile: Array<FloatArray>, // each element: [y, radius]
            segs: Int,
            sr: Float, sg: Float, sb: Float,
            capTop: Boolean = true,
            baseY: Float? = null,
            custom: CustomWorldMat = CustomWorldMat.NONE
        ) {
            val by = baseY ?: groundY(cx, cz)
            val wx = ox + cx; val wz = oz + cz
            for (r in 0 until profile.size - 1) {
                val y0 = by + ly0 + profile[r][0]; val r0 = profile[r][1]
                val y1 = by + ly0 + profile[r + 1][0]; val r1 = profile[r + 1][1]
                val v0 = r.toFloat() / (profile.size - 1)
                val v1 = (r + 1).toFloat() / (profile.size - 1)
                for (s in 0 until segs) {
                    val a0 = (s.toFloat() / segs) * TWO_PI
                    val a1 = ((s + 1).toFloat() / segs) * TWO_PI
                    val c0 = cos(a0); val s0 = sin(a0); val c1 = cos(a1); val s1 = sin(a1)
                    val shade = 0.87f + 0.13f * (c0 * 0.6f + s0 * 0.4f)
                    addQuadW(
                        mat,
                        wx + c0 * r0, y0, wz + s0 * r0,
                        wx + c1 * r0, y0, wz + s1 * r0,
                        wx + c1 * r1, y1, wz + s1 * r1,
                        wx + c0 * r1, y1, wz + s0 * r1,
                        s.toFloat() / segs, v0, (s + 1).toFloat() / segs, v1,
                        sr * shade, sg * shade, sb * shade, custom
                    )
                }
            }
            if (capTop) {
                val topY = by + ly0 + profile.last()[0]
                val topR = profile.last()[1]
                if (topR > 0.015f) {
                    for (s in 0 until segs) {
                        val a0 = (s.toFloat() / segs) * TWO_PI
                        val a1 = ((s + 1).toFloat() / segs) * TWO_PI
                        addTriW(
                            mat,
                            wx, topY, wz,
                            wx + cos(a1) * topR, topY, wz + sin(a1) * topR,
                            wx + cos(a0) * topR, topY, wz + sin(a0) * topR,
                            0.5f, 0.5f, 0.8f, 0.5f, 0.5f, 0.8f,
                            sr * 0.62f, sg * 0.62f, sb * 0.62f, custom
                        )
                    }
                }
            }
        }

        /**
         * Procedurally lathe-turned 3D Ceramic Vessel!
         * style:
         * 0 = Terracotta Amphora (with twin handles!)
         * 1 = Goryeo Celadon Jade Vase (청자 매병)
         * 2 = White Porcelain Moon Jar (백자 달항아리)
         * 3 = Cobalt-Blue & White Porcelain Vase (청화백자)
         * 4 = Glazed Chestnut-Ochre Earthenware Crock (옹기)
         * 5 = Wide Terracotta Shallow Bowl
         */
        fun addCeramicVessel(
            cx: Float, ly0: Float, cz: Float,
            scale: Float, style: Int,
            baseY: Float? = null,
            rotY: Float = 0f
        ) {
            val by = baseY ?: groundY(cx, cz)
            when (style) {
                0 -> { // Terracotta Amphora with flared lip & twin curved handles
                    val p = arrayOf(
                        floatArrayOf(0.00f * scale, 0.16f * scale),
                        floatArrayOf(0.18f * scale, 0.28f * scale),
                        floatArrayOf(0.46f * scale, 0.36f * scale),
                        floatArrayOf(0.68f * scale, 0.24f * scale),
                        floatArrayOf(0.86f * scale, 0.13f * scale),
                        floatArrayOf(1.00f * scale, 0.20f * scale)
                    )
                    addLathe(MatId.CANVAS_COLOR, cx, ly0, cz, p, 9, 0.82f, 0.44f, 0.26f, capTop = true, baseY = by)
                    // Twin amphora handles
                    val ca = cos(rotY); val sa = sin(rotY)
                    for (side in floatArrayOf(-1f, 1f)) {
                        val hx = cx + side * 0.28f * scale * ca
                        val hz = cz - side * 0.28f * scale * sa
                        addRotBox(MatId.CANVAS_COLOR, hx, ly0 + 0.58f * scale, hz, 0.045f * scale, 0.30f * scale, 0.045f * scale, rotY, 0.78f, 0.40f, 0.23f, baseY = by)
                        addRotBox(MatId.CANVAS_COLOR, cx + side * 0.20f * scale * ca, ly0 + 0.84f * scale, cz - side * 0.20f * scale * sa, 0.10f * scale, 0.05f * scale, 0.045f * scale, rotY, 0.78f, 0.40f, 0.23f, baseY = by)
                    }
                }
                1 -> { // Celadon Jade Vase (청자 매병)
                    val p = arrayOf(
                        floatArrayOf(0.00f * scale, 0.16f * scale),
                        floatArrayOf(0.28f * scale, 0.25f * scale),
                        floatArrayOf(0.64f * scale, 0.38f * scale),
                        floatArrayOf(0.82f * scale, 0.34f * scale),
                        floatArrayOf(0.92f * scale, 0.11f * scale),
                        floatArrayOf(1.02f * scale, 0.15f * scale)
                    )
                    addLathe(MatId.CANVAS_COLOR, cx, ly0, cz, p, 9, 0.46f, 0.72f, 0.62f, capTop = true, baseY = by)
                }
                2 -> { // White Porcelain Moon Jar (달항아리)
                    val p = arrayOf(
                        floatArrayOf(0.00f * scale, 0.20f * scale),
                        floatArrayOf(0.18f * scale, 0.38f * scale),
                        floatArrayOf(0.45f * scale, 0.45f * scale),
                        floatArrayOf(0.72f * scale, 0.38f * scale),
                        floatArrayOf(0.86f * scale, 0.24f * scale),
                        floatArrayOf(0.94f * scale, 0.25f * scale)
                    )
                    addLathe(MatId.CANVAS_COLOR, cx, ly0, cz, p, 10, 0.95f, 0.94f, 0.90f, capTop = true, baseY = by)
                }
                3 -> { // Cobalt-Blue & White Porcelain Vase (청화백자)
                    val pBot = arrayOf(
                        floatArrayOf(0.00f * scale, 0.18f * scale),
                        floatArrayOf(0.24f * scale, 0.32f * scale),
                        floatArrayOf(0.42f * scale, 0.36f * scale)
                    )
                    val pMid = arrayOf(
                        floatArrayOf(0.42f * scale, 0.365f * scale),
                        floatArrayOf(0.66f * scale, 0.34f * scale)
                    )
                    val pTop = arrayOf(
                        floatArrayOf(0.66f * scale, 0.335f * scale),
                        floatArrayOf(0.86f * scale, 0.16f * scale),
                        floatArrayOf(1.00f * scale, 0.22f * scale)
                    )
                    addLathe(MatId.CANVAS_COLOR, cx, ly0, cz, pBot, 9, 0.94f, 0.95f, 0.97f, capTop = false, baseY = by)
                    addLathe(MatId.CANVAS_COLOR, cx, ly0, cz, pMid, 9, 0.20f, 0.36f, 0.78f, capTop = false, baseY = by)
                    addLathe(MatId.CANVAS_COLOR, cx, ly0, cz, pTop, 9, 0.94f, 0.95f, 0.97f, capTop = true, baseY = by)
                }
                4 -> { // Deep Chestnut Glazed Earthenware Crock (옹기)
                    val p = arrayOf(
                        floatArrayOf(0.00f * scale, 0.22f * scale),
                        floatArrayOf(0.28f * scale, 0.36f * scale),
                        floatArrayOf(0.62f * scale, 0.39f * scale),
                        floatArrayOf(0.84f * scale, 0.28f * scale),
                        floatArrayOf(0.94f * scale, 0.32f * scale)
                    )
                    addLathe(MatId.CANVAS_COLOR, cx, ly0, cz, p, 9, 0.42f, 0.24f, 0.16f, capTop = true, baseY = by)
                }
                else -> { // Shallow Terracotta Bowl / Basin
                    val p = arrayOf(
                        floatArrayOf(0.00f * scale, 0.18f * scale),
                        floatArrayOf(0.14f * scale, 0.34f * scale),
                        floatArrayOf(0.32f * scale, 0.42f * scale),
                        floatArrayOf(0.38f * scale, 0.44f * scale)
                    )
                    addLathe(MatId.CANVAS_COLOR, cx, ly0, cz, p, 9, 0.86f, 0.50f, 0.30f, capTop = true, baseY = by)
                }
            }
        }

        /** Pitched gabled roof (ridge runs along X axis from lx0..lx1). */
        fun addGabledRoofX(
            mat: MatId,
            lx0: Float, lx1: Float, lz0: Float, lz1: Float,
            eaveY: Float, ridgeY: Float,
            sr: Float, sg: Float, sb: Float,
            baseY: Float
        ) {
            val x0 = ox + lx0; val x1 = ox + lx1
            val z0 = oz + lz0; val z1 = oz + lz1
            val zm = (z0 + z1) * 0.5f
            val ye = baseY + eaveY; val yr = baseY + ridgeY
            val len = abs(lx1 - lx0)
            val slope = sqrt(((lz1 - lz0) * 0.5f).let { it * it } + (ridgeY - eaveY).let { it * it })
            // South slope
            addQuadW(mat, x0, ye, z1, x1, ye, z1, x1, yr, zm, x0, yr, zm, 0f, 0f, len * 0.32f, slope * 0.32f, sr, sg, sb)
            // North slope
            addQuadW(mat, x1, ye, z0, x0, ye, z0, x0, yr, zm, x1, yr, zm, 0f, 0f, len * 0.32f, slope * 0.32f, sr * 0.90f, sg * 0.90f, sb * 0.90f)
            // Gable triangles (West & East)
            addTriW(MatId.WALL_CREAM, x0, ye, z0, x0, ye, z1, x0, yr, zm, 0f, 0f, 1f, 0f, 0.5f, 1f, 0.92f, 0.88f, 0.80f)
            addTriW(MatId.WALL_CREAM, x1, ye, z1, x1, ye, z0, x1, yr, zm, 0f, 0f, 1f, 0f, 0.5f, 1f, 0.94f, 0.90f, 0.82f)
            // Ridge cap beam
            addBox(MatId.ROOF_TERRACOTTA, lx0 - 0.12f, ridgeY - 0.14f, (lz0 + lz1) * 0.5f - 0.18f, lx1 + 0.12f, ridgeY + 0.18f, (lz0 + lz1) * 0.5f + 0.18f, sr * 0.85f, sg * 0.85f, sb * 0.85f, baseY = baseY)
        }

        /** Warm brass courtyard lantern post. */
        fun addLanternPost(lx: Float, lz: Float) {
            val by = groundY(lx, lz)
            addBox(MatId.STONE_LIGHT, lx - 0.24f, 0f, lz - 0.24f, lx + 0.24f, 0.42f, lz + 0.24f, 0.82f, 0.79f, 0.74f, baseY = by)
            addCylinder(MatId.TIMBER_DARK, lx, 0.42f, lz, 0.08f, 0.06f, 2.55f, 6, 0.22f, 0.20f, 0.20f, baseY = by)
            addBox(MatId.CANVAS_COLOR, lx - 0.18f, 2.95f, lz - 0.18f, lx + 0.18f, 3.38f, lz + 0.18f, 1.00f, 0.88f, 0.52f, baseY = by)
            addCylinder(MatId.ROOF_SLATE, lx, 3.38f, lz, 0.28f, 0.03f, 0.26f, 6, 0.24f, 0.26f, 0.28f, baseY = by)
        }

        /** Ornamental courtyard foliage shrub / olive tree inside a terracotta pot. */
        fun addPottedOlivePlanter(lx: Float, lz: Float, scale: Float = 1f) {
            val by = groundY(lx, lz)
            val potP = arrayOf(
                floatArrayOf(0.0f, 0.34f * scale),
                floatArrayOf(0.45f * scale, 0.48f * scale),
                floatArrayOf(0.68f * scale, 0.54f * scale),
                floatArrayOf(0.76f * scale, 0.58f * scale)
            )
            addLathe(MatId.CANVAS_COLOR, lx, 0f, lz, potP, 8, 0.80f, 0.44f, 0.26f, capTop = true, baseY = by)
            addCylinder(MatId.TREE_BARK, lx, 0.72f * scale, lz, 0.09f * scale, 0.06f * scale, 0.95f * scale, 6, 0.42f, 0.32f, 0.22f, baseY = by)
            val crownP = arrayOf(
                floatArrayOf(0.0f, 0.18f * scale),
                floatArrayOf(0.32f * scale, 0.78f * scale),
                floatArrayOf(0.78f * scale, 0.88f * scale),
                floatArrayOf(1.22f * scale, 0.56f * scale),
                floatArrayOf(1.48f * scale, 0.08f * scale)
            )
            addLathe(MatId.FOLIAGE, lx, 1.45f * scale, lz, crownP, 8, 0.46f, 0.64f, 0.36f, capTop = true, baseY = by)
            addShadowQuad(lx, lz, 1.15f * scale, 1.15f * scale, 0.30f)
        }

        /** Traditional Brick Beehive Pottery Kiln with iron tension hoops, arched firebox & tall chimney! */
        fun addBeehiveKiln(cx: Float, cz: Float, activeFiring: Boolean) {
            val by = groundY(cx, cz)
            // Raised octagonal/square cut-stone hearth platform
            addBox(MatId.STONE_LIGHT, cx - 3.6f, -0.35f, cz - 3.6f, cx + 3.6f, 0.48f, cz + 3.6f, 0.82f, 0.78f, 0.72f, baseY = by)
            addShadowQuad(cx, cz, 4.4f, 4.4f, 0.48f)

            // Main Brick Beehive Dome (lathe-turned rounded refractory red-brick body)
            val domeProfile = arrayOf(
                floatArrayOf(0.00f, 2.85f),
                floatArrayOf(0.95f, 2.82f),
                floatArrayOf(1.85f, 2.66f),
                floatArrayOf(2.65f, 2.34f),
                floatArrayOf(3.35f, 1.82f),
                floatArrayOf(3.92f, 1.15f),
                floatArrayOf(4.28f, 0.56f),
                floatArrayOf(4.42f, 0.42f)
            )
            addLathe(MatId.WALL_BRICK, cx, 0.48f, cz, domeProfile, 14, 0.86f, 0.48f, 0.34f, capTop = true, baseY = by)

            // 3 Forged Wrought-Iron Tension Bands wrapping the brick kiln drum
            for (bandY in floatArrayOf(1.10f, 2.05f, 2.95f)) {
                val bandR = when {
                    bandY < 1.5f -> 2.87f
                    bandY < 2.5f -> 2.69f
                    else -> 2.36f
                }
                addCylinder(MatId.TIMBER_DARK, cx, bandY, cz, bandR, bandR, 0.16f, 14, 0.18f, 0.19f, 0.22f, capTop = false, baseY = by)
            }

            // Crown Vent Cap & Brick Collar
            addCylinder(MatId.CHIMNEY_BRICK, cx, 4.86f, cz, 0.52f, 0.46f, 0.72f, 8, 0.74f, 0.38f, 0.28f, baseY = by)

            // Projecting West-Facing Brick Firebox / Loading Arch Portal (-X side facing courtyard)
            addBox(MatId.WALL_BRICK, cx - 3.45f, 0.48f, cz - 1.25f, cx - 2.20f, 2.55f, cz + 1.25f, 0.82f, 0.44f, 0.32f, baseY = by)
            addBox(MatId.STONE_LIGHT, cx - 3.55f, 2.48f, cz - 1.38f, cx - 2.15f, 2.74f, cz + 1.38f, 0.80f, 0.76f, 0.70f, baseY = by)

            if (activeFiring) {
                // Dark soot-rimmed firebox opening + GLOWING MOLTEN ORANGE COAL BED & FLAME CORE!
                addBox(MatId.TIMBER_DARK, cx - 3.50f, 0.54f, cz - 0.82f, cx - 3.35f, 2.08f, cz + 0.82f, 0.14f, 0.12f, 0.12f, baseY = by)
                addBox(MatId.CANVAS_COLOR, cx - 3.53f, 0.62f, cz - 0.68f, cx - 3.42f, 1.52f, cz + 0.68f, 1.00f, 0.44f, 0.08f, baseY = by)
                addBox(MatId.CANVAS_COLOR, cx - 3.56f, 0.74f, cz - 0.42f, cx - 3.48f, 1.28f, cz + 0.42f, 1.00f, 0.82f, 0.22f, baseY = by)
                // Iron stoking rail & resting long iron rake
                addBox(MatId.TIMBER_DARK, cx - 3.60f, 0.48f, cz - 0.90f, cx - 3.42f, 0.64f, cz + 0.90f, 0.20f, 0.20f, 0.22f, baseY = by)
            } else {
                // Unloading kiln: dark interior alcove revealing freshly fired terracotta & porcelain jars inside!
                addBox(MatId.TIMBER_DARK, cx - 3.48f, 0.54f, cz - 0.86f, cx - 3.36f, 2.12f, cz + 0.86f, 0.18f, 0.14f, 0.12f, baseY = by)
                addCeramicVessel(cx - 3.58f, 0.48f, cz - 0.42f, 0.86f, 0, baseY = by, rotY = 0.4f)
                addCeramicVessel(cx - 3.58f, 0.48f, cz + 0.42f, 0.78f, 1, baseY = by)
                addCeramicVessel(cx - 3.85f, 0.48f, cz + 0.02f, 0.68f, 2, baseY = by)
            }

            // Tall Tapered Square Brick Flue Chimney on the East (+X) side of the kiln
            val chX = cx + 2.85f
            addBox(MatId.CHIMNEY_BRICK, chX - 0.88f, 0.48f, cz - 0.88f, chX + 0.88f, 4.20f, cz + 0.88f, 0.82f, 0.44f, 0.32f, baseY = by)
            addBox(MatId.CHIMNEY_BRICK, chX - 0.68f, 4.20f, cz - 0.68f, chX + 0.68f, 8.60f, cz + 0.68f, 0.78f, 0.40f, 0.30f, baseY = by)
            addBox(MatId.STONE_LIGHT, chX - 0.86f, 8.55f, cz - 0.86f, chX + 0.86f, 8.95f, cz + 0.86f, 0.76f, 0.72f, 0.68f, baseY = by)
            // Connecting flue tunnel between dome & chimney
            addBox(MatId.WALL_BRICK, cx + 1.80f, 0.48f, cz - 0.68f, chX, 2.25f, cz + 0.68f, 0.80f, 0.42f, 0.31f, baseY = by)
        }

        /** Detailed Traditional Kick-Wheel Potter's Station (flywheel, spindle, wheelhead, wet clay pot & stool). */
        fun addPottersWheelStation(cx: Float, cz: Float, baseY: Float, potStyle: Int) {
            // Timber workbench frame
            addBox(MatId.TIMBER_BARN, cx - 0.82f, 0.0f, cz - 0.56f, cx + 0.82f, 0.08f, cz + 0.56f, 0.62f, 0.46f, 0.30f, baseY = baseY)
            for (sx in floatArrayOf(-0.68f, 0.68f)) {
                for (sz in floatArrayOf(-0.44f, 0.44f)) {
                    addBox(MatId.TIMBER_DARK, cx + sx - 0.06f, 0.08f, cz + sz - 0.06f, cx + sx + 0.06f, 0.92f, cz + sz + 0.06f, 0.42f, 0.30f, 0.18f, baseY = baseY)
                }
            }
            // Heavy stone/oak lower kick flywheel
            addCylinder(MatId.STONE_LIGHT, cx, 0.24f, cz, 0.46f, 0.46f, 0.12f, 10, 0.68f, 0.64f, 0.58f, baseY = baseY)
            // Vertical iron spindle
            addCylinder(MatId.TIMBER_DARK, cx, 0.12f, cz, 0.04f, 0.04f, 0.92f, 6, 0.22f, 0.24f, 0.26f, baseY = baseY)
            // Workbench surround & splash tray
            addBox(MatId.TIMBER_BARN, cx - 0.82f, 0.86f, cz - 0.56f, cx + 0.82f, 0.96f, cz + 0.56f, 0.72f, 0.55f, 0.36f, baseY = baseY)
            // Upper spinning round wheelhead disk
            addCylinder(MatId.TIMBER_BARN, cx, 0.96f, cz, 0.30f, 0.30f, 0.07f, 10, 0.78f, 0.62f, 0.44f, baseY = baseY)
            // Wet clay vessel currently being shaped on the wheel!
            addCeramicVessel(cx, 1.03f, cz, 0.66f, potStyle, baseY = baseY)
            // Small clay slip water bowl next to wheel
            addCeramicVessel(cx + 0.54f, 0.96f, cz + 0.22f, 0.34f, 5, baseY = baseY)
            // Potter's wooden bench stool on the South (+Z) side
            addBox(MatId.TIMBER_DARK, cx - 0.32f, 0.0f, cz + 0.74f, cx + 0.32f, 0.50f, cz + 1.06f, 0.48f, 0.34f, 0.22f, baseY = baseY)
        }

        /** Multi-Tier Wooden Pottery Drying Rack shaded by a striped canvas awning, loaded with vessels! */
        fun addPotteryDryingRack(cx: Float, cz: Float, lenX: Float, rackSeed: Int) {
            val by = groundY(cx, cz)
            val hw = lenX * 0.5f
            addShadowQuad(cx, cz, hw + 0.6f, 1.5f, 0.34f)
            // 4 corner timber posts
            for (sx in floatArrayOf(-hw, hw)) {
                for (sz in floatArrayOf(-0.68f, 0.68f)) {
                    addBox(MatId.TIMBER_DARK, cx + sx - 0.09f, 0f, cz + sz - 0.09f, cx + sx + 0.09f, 2.55f, cz + sz + 0.09f, 0.40f, 0.28f, 0.18f, baseY = by)
                }
            }
            // 3 Horizontal Timber Drying Shelves (0.68m, 1.32m, 1.92m)
            val shelfYs = floatArrayOf(0.68f, 1.32f, 1.92f)
            for (sy in shelfYs) {
                addBox(MatId.TIMBER_BARN, cx - hw - 0.06f, sy - 0.08f, cz - 0.72f, cx + hw + 0.06f, sy, cz + 0.72f, 0.72f, 0.56f, 0.38f, baseY = by)
            }
            // Striped Terracotta & Cream Canvas Sun-Awning Roof
            val awZ0 = oz + cz - 1.08f; val awZ1 = oz + cz + 1.08f
            val awX0 = ox + cx - hw - 0.32f; val awX1 = ox + cx + hw + 0.32f
            val yLow = by + 2.46f; val yHigh = by + 2.86f
            val stripes = 6
            val dx = (awX1 - awX0) / stripes
            for (st in 0 until stripes) {
                val x0 = awX0 + st * dx; val x1 = x0 + dx
                val isTerracotta = (st + rackSeed) % 2 == 0
                val cr = if (isTerracotta) 0.84f else 0.95f
                val cg = if (isTerracotta) 0.42f else 0.90f
                val cb = if (isTerracotta) 0.26f else 0.80f
                addQuadW(MatId.CANVAS_COLOR, x0, yHigh, awZ0, x0, yLow, awZ1, x1, yLow, awZ1, x1, yHigh, awZ0, 0f, 0f, 1f, 1f, cr, cg, cb)
            }
            // Populate all 3 shelves with a diverse gallery of lathe-turned 3D ceramic vessels!
            val slots = max(4, (lenX / 0.86f).toInt())
            for (si in shelfYs.indices) {
                val sy = shelfYs[si]
                for (k in 0 until slots) {
                    val u = (k + 0.5f) / slots
                    val px = cx - hw + 0.35f + u * (lenX - 0.70f)
                    val pz = cz + (if ((k + si) % 2 == 0) -0.22f else 0.22f)
                    val style = (k + si * 2 + rackSeed) % 6
                    val sc = if (style == 5) 0.56f else 0.50f + ((k * 17 + si * 7) % 10) * 0.015f
                    addCeramicVessel(px, sy, pz, sc, style, baseY = by, rotY = (k * 0.7f))
                }
            }
        }

        /** Arched Terracotta-Brick Portal crowned with decorative ceramic amphora finials! */
        fun addPotteryGatePortal(cx: Float, cz: Float, alongX: Boolean) {
            val by = groundY(cx, cz)
            if (alongX) {
                for (side in floatArrayOf(-2.45f, 2.45f)) {
                    addBox(MatId.WALL_BRICK, cx + side - 0.55f, -0.25f, cz - 0.58f, cx + side + 0.55f, 3.65f, cz + 0.58f, 0.86f, 0.48f, 0.34f, baseY = by)
                    addBox(MatId.STONE_LIGHT, cx + side - 0.68f, 3.60f, cz - 0.70f, cx + side + 0.68f, 3.92f, cz + 0.70f, 0.86f, 0.82f, 0.76f, baseY = by)
                    // Giant Ornamental Terracotta Amphora Finial atop each gate pier!
                    addCeramicVessel(cx + side, 3.92f, cz, 1.15f, 0, baseY = by, rotY = 0f)
                }
                addBox(MatId.TIMBER_DARK, cx - 2.65f, 3.32f, cz - 0.28f, cx + 2.65f, 3.74f, cz + 0.28f, 0.38f, 0.26f, 0.16f, baseY = by)
                addGabledRoofX(MatId.ROOF_TERRACOTTA, cx - 3.05f, cx + 3.05f, cz - 0.88f, cz + 0.88f, 3.72f, 4.42f, 0.88f, 0.44f, 0.28f, baseY = by)
                addLanternPost(cx - 3.45f, cz + 0.85f)
                addLanternPost(cx + 3.45f, cz + 0.85f)
            } else {
                for (side in floatArrayOf(-2.45f, 2.45f)) {
                    addBox(MatId.WALL_BRICK, cx - 0.58f, -0.25f, cz + side - 0.55f, cx + 0.58f, 3.65f, cz + side + 0.55f, 0.86f, 0.48f, 0.34f, baseY = by)
                    addBox(MatId.STONE_LIGHT, cx - 0.70f, 3.60f, cz + side - 0.68f, cx + 0.70f, 3.92f, cz + side + 0.68f, 0.86f, 0.82f, 0.76f, baseY = by)
                    addCeramicVessel(cx, 3.92f, cz + side, 1.15f, 1, baseY = by, rotY = (PI * 0.5).toFloat())
                }
                addBox(MatId.TIMBER_DARK, cx - 0.28f, 3.32f, cz - 2.65f, cx + 0.28f, 3.74f, cz + 2.65f, 0.38f, 0.26f, 0.16f, baseY = by)
                addLanternPost(cx - 0.85f, cz - 3.45f)
                addLanternPost(cx - 0.85f, cz + 3.45f)
            }
        }

        fun build(): WorldPotteryData {
            for (b in buckets.values) flushBucket(b)
            return WorldPotteryData(completed, shadowBuf.copyOf(shadowSize), waterBuf.copyOf(waterSize))
        }
    }

    fun buildPotteryWorkshop(): WorldPotteryData {
        val mb = PotteryMeshBuilder(WorldGeography.POTTERY_X, WorldGeography.POTTERY_Z)

        // =========================================================================
        // 1. COURTYARD APRON, TERRACOTTA WALKWAYS & PERIMETER WALLS (40m x 32m)
        // =========================================================================
        mb.addTerrainGrid(MatId.STONE_LIGHT, -20.0f, -16.0f, 20.0f, 16.0f, 8, 6, 0.04f, 0.18f, 0.18f, 0.86f, 0.79f, 0.70f)
        // Warm terracotta-brick central artisan promenade cross-paths
        mb.addTerrainGrid(MatId.WALL_BRICK, -2.8f, -1.5f, 2.8f, 16.2f, 2, 4, 0.068f, 0.30f, 0.30f, 0.84f, 0.52f, 0.38f)
        mb.addTerrainGrid(MatId.WALL_BRICK, -20.2f, -2.0f, 20.2f, 2.4f, 8, 2, 0.068f, 0.30f, 0.30f, 0.84f, 0.52f, 0.38f)

        // Perimeter Stone-and-Brick Dwarf Walls with South Gate (x = -2.4..+2.4), West Gate & East Gate (z = -2.4..+2.4)
        // North wall
        mb.addBox(MatId.STONE_LIGHT, -20.0f, -0.35f, -16.2f, 20.0f, 1.35f, -15.4f, 0.84f, 0.78f, 0.70f)
        mb.addBox(MatId.ROOF_TERRACOTTA, -20.1f, 1.35f, -16.35f, 20.1f, 1.56f, -15.25f, 0.86f, 0.44f, 0.28f)
        // East wall (split for East Artisan Gate linking cleanly to Glassworks)
        mb.addBox(MatId.STONE_LIGHT, 19.4f, -0.35f, -16.0f, 20.2f, 1.25f, -2.9f, 0.84f, 0.78f, 0.70f)
        mb.addBox(MatId.ROOF_TERRACOTTA, 19.25f, 1.25f, -16.1f, 20.35f, 1.46f, -2.8f, 0.86f, 0.44f, 0.28f)
        mb.addBox(MatId.STONE_LIGHT, 19.4f, -0.35f, 2.9f, 20.2f, 1.25f, 16.0f, 0.84f, 0.78f, 0.70f)
        mb.addBox(MatId.ROOF_TERRACOTTA, 19.25f, 1.25f, 2.8f, 20.35f, 1.46f, 16.1f, 0.86f, 0.44f, 0.28f)
        // South wall (split for South Trade Gate)
        mb.addBox(MatId.STONE_LIGHT, -20.0f, -0.35f, 15.4f, -2.9f, 1.25f, 16.2f, 0.84f, 0.78f, 0.70f)
        mb.addBox(MatId.ROOF_TERRACOTTA, -20.1f, 1.25f, 15.25f, -2.8f, 1.46f, 16.35f, 0.86f, 0.44f, 0.28f)
        mb.addBox(MatId.STONE_LIGHT, 2.9f, -0.35f, 15.4f, 20.0f, 1.25f, 16.2f, 0.84f, 0.78f, 0.70f)
        mb.addBox(MatId.ROOF_TERRACOTTA, 2.8f, 1.25f, 15.25f, 20.1f, 1.46f, 16.35f, 0.86f, 0.44f, 0.28f)
        // West wall (split for West Craft Gate)
        mb.addBox(MatId.STONE_LIGHT, -20.2f, -0.35f, -16.0f, -19.4f, 1.25f, -2.9f, 0.84f, 0.78f, 0.70f)
        mb.addBox(MatId.ROOF_TERRACOTTA, -20.35f, 1.25f, -16.1f, -19.25f, 1.46f, -2.8f, 0.86f, 0.44f, 0.28f)
        mb.addBox(MatId.STONE_LIGHT, -20.2f, -0.35f, 2.9f, -19.4f, 1.25f, 16.0f, 0.84f, 0.78f, 0.70f)
        mb.addBox(MatId.ROOF_TERRACOTTA, -20.35f, 1.25f, 2.8f, -19.25f, 1.46f, 16.1f, 0.86f, 0.44f, 0.28f)

        // Corner Stone Piers crowned with glazed celadon & terracotta amphorae
        for (cx in floatArrayOf(-19.8f, 19.8f)) {
            for (cz in floatArrayOf(-15.8f, 15.8f)) {
                val pby = renderedTerrainY(WorldGeography.POTTERY_X + cx, WorldGeography.POTTERY_Z + cz)
                mb.addBox(MatId.WALL_BRICK, cx - 0.55f, -0.3f, cz - 0.55f, cx + 0.55f, 2.15f, cz + 0.55f, 0.84f, 0.46f, 0.32f, baseY = pby)
                mb.addBox(MatId.STONE_LIGHT, cx - 0.65f, 2.10f, cz - 0.65f, cx + 0.65f, 2.34f, cz + 0.65f, 0.86f, 0.82f, 0.76f, baseY = pby)
                mb.addCeramicVessel(cx, 2.34f, cz, 0.92f, if (cx > 0f) 0 else 2, baseY = pby)
            }
        }
        mb.addPotteryGatePortal(0f, 15.8f, alongX = true)
        mb.addPotteryGatePortal(-19.8f, 0f, alongX = false)
        mb.addPotteryGatePortal(19.8f, 0f, alongX = false)

        // =========================================================================
        // 2. MAIN 2-STORY HALF-TIMBERED POTTERY STUDIO & POTTER'S WHEEL VERANDA
        // =========================================================================
        val hallX0 = -9.6f; val hallX1 = 7.4f
        val hallZ0 = -13.6f; val hallZ1 = -5.2f
        val hallCx = (hallX0 + hallX1) * 0.5f
        val hallCz = (hallZ0 + hallZ1) * 0.5f
        val hallY = renderedTerrainY(WorldGeography.POTTERY_X + hallCx, WorldGeography.POTTERY_Z + hallCz)
        mb.addShadowQuad(hallCx, hallCz + 1.5f, 10.6f, 7.6f, 0.46f)

        // Cut-stone plinth & ground floor brick-and-stone workshop story
        mb.addBox(MatId.STONE_LIGHT, hallX0 - 0.35f, -0.55f, hallZ0 - 0.35f, hallX1 + 0.35f, 0.65f, hallZ1 + 0.35f, 0.82f, 0.78f, 0.72f, baseY = hallY)
        mb.addBox(MatId.WALL_BRICK, hallX0, 0.65f, hallZ0, hallX1, 4.15f, hallZ1, 0.86f, 0.52f, 0.38f, baseY = hallY)
        // Timber cornice beam separating ground & overhanging upper half-timbered studio
        mb.addBox(MatId.TIMBER_DARK, hallX0 - 0.22f, 4.08f, hallZ0 - 0.22f, hallX1 + 0.22f, 4.44f, hallZ1 + 0.22f, 0.34f, 0.24f, 0.16f, baseY = hallY)
        // Upper story: warm cream plaster glazing & ceramic-painting studio
        mb.addBox(MatId.WALL_CREAM, hallX0 - 0.18f, 4.44f, hallZ0 - 0.18f, hallX1 + 0.18f, 7.65f, hallZ1 + 0.18f, 0.96f, 0.92f, 0.84f, baseY = hallY)

        // Half-timbered vertical & horizontal oak framing along upper story front & back
        for (tx in floatArrayOf(-9.6f, -6.2f, -2.8f, 0.6f, 4.0f, 7.4f)) {
            mb.addBox(MatId.TIMBER_DARK, tx - 0.14f, 4.44f, hallZ1 + 0.12f, tx + 0.14f, 7.68f, hallZ1 + 0.28f, 0.34f, 0.23f, 0.15f, baseY = hallY)
            mb.addBox(MatId.TIMBER_DARK, tx - 0.14f, 4.44f, hallZ0 - 0.28f, tx + 0.14f, 7.68f, hallZ0 - 0.12f, 0.34f, 0.23f, 0.15f, baseY = hallY)
        }
        mb.addBox(MatId.TIMBER_DARK, hallX0 - 0.20f, 5.95f, hallZ1 + 0.14f, hallX1 + 0.20f, 6.18f, hallZ1 + 0.28f, 0.34f, 0.23f, 0.15f, baseY = hallY)
        mb.addBox(MatId.TIMBER_DARK, hallX0 - 0.20f, 7.46f, hallZ1 + 0.14f, hallX1 + 0.20f, 7.72f, hallZ1 + 0.28f, 0.34f, 0.23f, 0.15f, baseY = hallY)

        // Glowing sunlit upper studio windows & ground-floor arched workshop windows
        for (wx in floatArrayOf(-7.9f, -4.5f, -1.1f, 2.3f, 5.7f)) {
            // Upper painting-studio mullioned windows
            mb.addBox(MatId.TIMBER_DARK, wx - 0.72f, 5.10f, hallZ1 + 0.16f, wx + 0.72f, 6.86f, hallZ1 + 0.30f, 0.36f, 0.25f, 0.16f, baseY = hallY)
            mb.addBox(MatId.CANVAS_COLOR, wx - 0.58f, 5.24f, hallZ1 + 0.24f, wx + 0.58f, 6.72f, hallZ1 + 0.32f, 0.98f, 0.88f, 0.62f, baseY = hallY)
            mb.addBox(MatId.TIMBER_DARK, wx - 0.06f, 5.24f, hallZ1 + 0.28f, wx + 0.06f, 6.72f, hallZ1 + 0.35f, 0.34f, 0.23f, 0.15f, baseY = hallY)
            // Ground-floor windows (skip center doorway at wx = -1.1)
            if (abs(wx - (-1.1f)) > 0.5f) {
                mb.addBox(MatId.STONE_LIGHT, wx - 0.68f, 1.55f, hallZ1 - 0.02f, wx + 0.68f, 3.25f, hallZ1 + 0.14f, 0.84f, 0.80f, 0.74f, baseY = hallY)
                mb.addBox(MatId.CANVAS_COLOR, wx - 0.52f, 1.70f, hallZ1 + 0.08f, wx + 0.52f, 3.10f, hallZ1 + 0.17f, 0.96f, 0.84f, 0.58f, baseY = hallY)
            }
        }

        // Wide Double Oak Workshop Doors at center-south of main hall
        mb.addBox(MatId.STONE_LIGHT, -2.55f, 0.65f, hallZ1 - 0.05f, 0.35f, 3.65f, hallZ1 + 0.18f, 0.82f, 0.78f, 0.72f, baseY = hallY)
        mb.addBox(MatId.TIMBER_BARN, -2.25f, 0.65f, hallZ1 + 0.05f, 0.05f, 3.38f, hallZ1 + 0.22f, 0.48f, 0.32f, 0.20f, baseY = hallY)
        mb.addBox(MatId.TIMBER_DARK, -1.16f, 0.65f, hallZ1 + 0.16f, -1.04f, 3.38f, hallZ1 + 0.26f, 0.22f, 0.16f, 0.12f, baseY = hallY)

        // Steep Terracotta Clay-Tile Main Roof + Central Dormer + Studio Chimney
        mb.addGabledRoofX(MatId.ROOF_TERRACOTTA, hallX0 - 0.85f, hallX1 + 0.85f, hallZ0 - 0.75f, hallZ1 + 0.75f, 7.58f, 11.45f, 0.90f, 0.45f, 0.28f, baseY = hallY)
        // Central hoist dormer facing the courtyard
        mb.addBox(MatId.WALL_CREAM, -2.6f, 7.60f, hallZ1 - 1.2f, 0.4f, 9.65f, hallZ1 + 0.55f, 0.96f, 0.92f, 0.84f, baseY = hallY)
        mb.addGabledRoofX(MatId.ROOF_TERRACOTTA, -3.0f, 0.8f, hallZ1 - 1.4f, hallZ1 + 0.95f, 9.55f, 10.65f, 0.88f, 0.43f, 0.26f, baseY = hallY)
        // Hanging Ceramic Amphora Guild Signboard projecting from the dormer!
        mb.addBox(MatId.TIMBER_DARK, -1.2f, 8.95f, hallZ1 + 0.50f, -1.0f, 9.15f, hallZ1 + 2.15f, 0.24f, 0.20f, 0.18f, baseY = hallY)
        mb.addCeramicVessel(-1.1f, 7.85f, hallZ1 + 1.85f, 0.95f, 0, baseY = hallY)
        // Workshop hearth brick chimney on west roof ridge
        mb.addBox(MatId.CHIMNEY_BRICK, -7.2f, 8.2f, hallCz - 0.65f, -5.8f, 12.65f, hallCz + 0.65f, 0.80f, 0.42f, 0.30f, baseY = hallY)
        mb.addBox(MatId.STONE_LIGHT, -7.35f, 12.60f, hallCz - 0.78f, -5.65f, 12.92f, hallCz + 0.78f, 0.78f, 0.74f, 0.68f, baseY = hallY)

        // OPEN-AIR COVERED POTTER'S WHEEL VERANDA (z = -5.2 .. -0.4, x = -9.4 .. +7.2)
        val verZ0 = -5.2f; val verZ1 = -0.35f
        mb.addBox(MatId.STONE_LIGHT, -9.5f, -0.35f, verZ0, 7.3f, 0.32f, verZ1, 0.86f, 0.80f, 0.72f, baseY = hallY)
        // Timber colonnade posts & shaded lean-to terracotta tile roof
        val verPostsX = floatArrayOf(-9.2f, -5.1f, -1.0f, 3.1f, 7.0f)
        for (px in verPostsX) {
            mb.addBox(MatId.TIMBER_DARK, px - 0.14f, 0.32f, verZ1 - 0.28f, px + 0.14f, 3.35f, verZ1, 0.36f, 0.25f, 0.16f, baseY = hallY)
        }
        mb.addBox(MatId.TIMBER_DARK, -9.4f, 3.25f, verZ1 - 0.32f, 7.2f, 3.55f, verZ1 + 0.05f, 0.36f, 0.25f, 0.16f, baseY = hallY)
        // Sloped lean-to terracotta roof over wheel veranda
        mb.addQuadW(
            MatId.ROOF_TERRACOTTA,
            WorldGeography.POTTERY_X - 9.8f, hallY + 4.35f, WorldGeography.POTTERY_Z + verZ0,
            WorldGeography.POTTERY_X - 9.8f, hallY + 3.30f, WorldGeography.POTTERY_Z + verZ1 + 0.55f,
            WorldGeography.POTTERY_X + 7.6f, hallY + 3.30f, WorldGeography.POTTERY_Z + verZ1 + 0.55f,
            WorldGeography.POTTERY_X + 7.6f, hallY + 4.35f, WorldGeography.POTTERY_Z + verZ0,
            0f, 0f, 5.8f, 1.8f, 0.88f, 0.44f, 0.28f
        )

        // 4 Detailed Kick-Wheel Potter's Stations right under the sunlit Veranda!
        mb.addPottersWheelStation(-7.2f, -2.5f, hallY + 0.32f, potStyle = 0)
        mb.addPottersWheelStation(-3.3f, -2.5f, hallY + 0.32f, potStyle = 1)
        mb.addPottersWheelStation(1.3f, -2.5f, hallY + 0.32f, potStyle = 2)
        mb.addPottersWheelStation(5.1f, -2.5f, hallY + 0.32f, potStyle = 3)

        // =========================================================================
        // 3. EAST WING: TWIN DOMED BRICK BEEHIVE KILNS & FIREWOOD FUEL SHED
        // =========================================================================
        mb.addBeehiveKiln(cx = 13.6f, cz = -5.6f, activeFiring = true)
        mb.addBeehiveKiln(cx = 13.6f, cz = 4.6f, activeFiring = false)

        // Covered Timber Firewood & Charcoal Fuel Shed (NE corner, behind Kiln 1)
        val shedX0 = 10.6f; val shedX1 = 18.2f; val shedZ0 = -14.4f; val shedZ1 = -10.8f
        val shedY = renderedTerrainY(WorldGeography.POTTERY_X + 14.4f, WorldGeography.POTTERY_Z - 12.6f)
        mb.addShadowQuad(14.4f, -12.6f, 4.4f, 2.5f, 0.36f)
        for (sx in floatArrayOf(shedX0 + 0.2f, 14.4f, shedX1 - 0.2f)) {
            for (sz in floatArrayOf(shedZ0 + 0.2f, shedZ1 - 0.2f)) {
                mb.addBox(MatId.TIMBER_DARK, sx - 0.12f, 0f, sz - 0.12f, sx + 0.12f, 2.85f, sz + 0.12f, 0.38f, 0.26f, 0.16f, baseY = shedY)
            }
        }
        mb.addGabledRoofX(MatId.ROOF_BROWN, shedX0 - 0.35f, shedX1 + 0.35f, shedZ0 - 0.35f, shedZ1 + 0.35f, 2.80f, 3.85f, 0.60f, 0.44f, 0.32f, baseY = shedY)
        // Neat cords of split pine firewood stacked ready for kiln stoking
        for (row in 0 until 4) {
            for (col in 0 until 6) {
                val lx = 11.4f + col * 0.62f
                val ly = 0.22f + row * 0.36f
                mb.addRotBox(MatId.TIMBER_BARN, lx, ly, -12.6f, 0.26f, 0.30f, 1.15f, 0f, 0.72f, 0.54f, 0.34f, baseY = shedY)
            }
        }
        // Charcoal sacks beside Kiln 1 stoking pit
        for (k in 0 until 4) {
            mb.addCylinder(MatId.CANVAS_COLOR, 9.6f + (k % 2) * 0.68f, 0f, -8.8f + (k / 2) * 0.68f, 0.32f, 0.24f, 0.78f, 7, 0.32f, 0.30f, 0.28f)
        }

        // =========================================================================
        // 4. WEST WING: CLAY LEVIGATION POOL, WET CLAY MOUNDS, PUG-MILL & KNEADING BENCH
        // =========================================================================
        // Timber-framed Sunken Clay Levigation & Settling Basin (animated shimmering waterVerts!)
        val poolX0 = -18.2f; val poolX1 = -12.2f; val poolZ0 = -11.6f; val poolZ1 = -5.4f
        val poolY = renderedTerrainY(WorldGeography.POTTERY_X - 15.2f, WorldGeography.POTTERY_Z - 8.5f)
        // Low timber & stone curb walls around settling basin
        mb.addBox(MatId.STONE_LIGHT, poolX0 - 0.45f, -0.35f, poolZ0 - 0.45f, poolX1 + 0.45f, 0.58f, poolZ0, 0.78f, 0.74f, 0.68f, baseY = poolY)
        mb.addBox(MatId.STONE_LIGHT, poolX0 - 0.45f, -0.35f, poolZ1, poolX1 + 0.45f, 0.58f, poolZ1 + 0.45f, 0.78f, 0.74f, 0.68f, baseY = poolY)
        mb.addBox(MatId.STONE_LIGHT, poolX0 - 0.45f, -0.35f, poolZ0, poolX0, 0.58f, poolZ1, 0.78f, 0.74f, 0.68f, baseY = poolY)
        mb.addBox(MatId.STONE_LIGHT, poolX1, -0.35f, poolZ0, poolX1 + 0.45f, 0.58f, poolZ1, 0.78f, 0.74f, 0.68f, baseY = poolY)
        // Clay-tinted muddy pool bed + animated water surface
        mb.addBox(MatId.CROP_SOIL, poolX0, -0.10f, poolZ0, poolX1, 0.16f, poolZ1, 0.62f, 0.38f, 0.26f, baseY = poolY, custom = CustomWorldMat.PIG_MUD_GROUND)
        mb.addWaterQuad(poolX0 + 0.05f, poolZ0 + 0.05f, poolX1 - 0.05f, poolZ1 - 0.05f, yOff = 0.42f, r = 0.54f, g = 0.44f, b = 0.34f, depth = 0.45f)

        // Sculpted Raw Wet Terracotta & Gray Clay Mounds beside the settling pool
        val clayMoundProfile = arrayOf(
            floatArrayOf(0.0f, 1.75f),
            floatArrayOf(0.45f, 1.52f),
            floatArrayOf(0.92f, 1.05f),
            floatArrayOf(1.26f, 0.42f),
            floatArrayOf(1.38f, 0.06f)
        )
        mb.addLathe(MatId.CROP_SOIL, -16.8f, 0f, -2.8f, clayMoundProfile, 10, 0.78f, 0.42f, 0.26f, custom = CustomWorldMat.PIG_MUD_GROUND)
        mb.addLathe(MatId.CROP_SOIL, -13.8f, 0f, -3.2f, clayMoundProfile, 10, 0.66f, 0.58f, 0.52f, custom = CustomWorldMat.PIG_MUD_GROUND)

        // Wooden Pug-Mill Clay Mixing Vat (SW-West Yard)
        val pugX = -15.6f; val pugZ = 5.4f
        val pugY = renderedTerrainY(WorldGeography.POTTERY_X + pugX, WorldGeography.POTTERY_Z + pugZ)
        mb.addShadowQuad(pugX, pugZ, 2.2f, 2.2f, 0.34f)
        mb.addCylinder(MatId.TIMBER_BARN, pugX, 0f, pugZ, 1.15f, 1.24f, 1.55f, 12, 0.66f, 0.48f, 0.32f, baseY = pugY)
        mb.addCylinder(MatId.TIMBER_DARK, pugX, 0.38f, pugZ, 1.22f, 1.22f, 0.10f, 12, 0.20f, 0.20f, 0.22f, capTop = false, baseY = pugY)
        mb.addCylinder(MatId.TIMBER_DARK, pugX, 1.15f, pugZ, 1.26f, 1.26f, 0.10f, 12, 0.20f, 0.20f, 0.22f, capTop = false, baseY = pugY)
        // Wet clay filling inside vat + central timber sweep shaft & horizontal arm
        mb.addCylinder(MatId.CROP_SOIL, pugX, 1.32f, pugZ, 1.08f, 1.08f, 0.26f, 10, 0.72f, 0.40f, 0.26f, baseY = pugY)
        mb.addCylinder(MatId.TIMBER_DARK, pugX, 1.45f, pugZ, 0.14f, 0.12f, 1.35f, 8, 0.40f, 0.28f, 0.18f, baseY = pugY)
        mb.addRotBox(MatId.TIMBER_DARK, pugX + 1.15f, 2.25f, pugZ, 1.45f, 0.16f, 0.16f, 0.22f, 0.42f, 0.30f, 0.18f, baseY = pugY)

        // Heavy Oak Clay Kneading Table with neatly cut raw clay loaves
        val knX = -11.4f; val knZ = 5.4f
        val knY = renderedTerrainY(WorldGeography.POTTERY_X + knX, WorldGeography.POTTERY_Z + knZ)
        mb.addBox(MatId.TIMBER_BARN, knX - 1.55f, 0.88f, knZ - 0.78f, knX + 1.55f, 1.02f, knZ + 0.78f, 0.74f, 0.58f, 0.40f, baseY = knY)
        for (sx in floatArrayOf(-1.35f, 1.35f)) {
            for (sz in floatArrayOf(-0.62f, 0.62f)) {
                mb.addBox(MatId.TIMBER_DARK, knX + sx - 0.08f, 0f, knZ + sz - 0.08f, knX + sx + 0.08f, 0.88f, knZ + sz + 0.08f, 0.40f, 0.28f, 0.18f, baseY = knY)
            }
        }
        // Raw red & gray clay loaves stacked on kneading bench
        for (k in 0 until 4) {
            mb.addBox(MatId.CANVAS_COLOR, knX - 1.15f + k * 0.62f, 1.02f, knZ - 0.34f, knX - 0.68f + k * 0.62f, 1.32f, knZ + 0.28f, if (k % 2 == 0) 0.74f else 0.62f, if (k % 2 == 0) 0.42f else 0.56f, if (k % 2 == 0) 0.30f else 0.50f, baseY = knY)
        }

        // =========================================================================
        // 5. SOUTH COURTYARD: 3 CERAMIC DRYING RACKS, GLAZE TABLE & SHIPPING CART
        // =========================================================================
        mb.addPotteryDryingRack(cx = -13.6f, cz = 11.4f, lenX = 7.4f, rackSeed = 0)
        mb.addPotteryDryingRack(cx = -5.6f, cz = 5.2f, lenX = 5.6f, rackSeed = 2)
        mb.addPotteryDryingRack(cx = 11.4f, cz = 11.6f, lenX = 7.6f, rackSeed = 4)

        // Glazing & Masterwork Showcase Table (East-Central Courtyard)
        val glX = 5.4f; val glZ = 5.2f
        val glY = renderedTerrainY(WorldGeography.POTTERY_X + glX, WorldGeography.POTTERY_Z + glZ)
        mb.addShadowQuad(glX, glZ, 2.6f, 1.8f, 0.30f)
        mb.addBox(MatId.TIMBER_BARN, glX - 1.95f, 0.86f, glZ - 0.88f, glX + 1.95f, 1.00f, glZ + 0.88f, 0.74f, 0.58f, 0.40f, baseY = glY)
        for (sx in floatArrayOf(-1.75f, 1.75f)) {
            for (sz in floatArrayOf(-0.72f, 0.72f)) {
                mb.addBox(MatId.TIMBER_DARK, glX + sx - 0.08f, 0f, glZ + sz - 0.08f, glX + sx + 0.08f, 0.86f, glZ + sz + 0.08f, 0.40f, 0.28f, 0.18f, baseY = glY)
            }
        }
        // Prized masterwork vases displayed on table (Celadon, Moon Jar, Cobalt-Blue Porcelain, Terracotta Amphora)
        mb.addCeramicVessel(glX - 1.25f, 1.00f, glZ - 0.15f, 0.78f, 1, baseY = glY)
        mb.addCeramicVessel(glX - 0.35f, 1.00f, glZ + 0.12f, 0.82f, 2, baseY = glY)
        mb.addCeramicVessel(glX + 0.55f, 1.00f, glZ - 0.12f, 0.80f, 3, baseY = glY)
        mb.addCeramicVessel(glX + 1.38f, 1.00f, glZ + 0.10f, 0.74f, 0, baseY = glY, rotY = 0.5f)
        // 5 Vivid Colored Glaze Vats lined along the base of the glazing table (Celadon, Cobalt, Vermilion, Ochre, Ivory)
        val glazeColors = arrayOf(
            floatArrayOf(0.42f, 0.76f, 0.62f),
            floatArrayOf(0.18f, 0.36f, 0.82f),
            floatArrayOf(0.84f, 0.30f, 0.22f),
            floatArrayOf(0.86f, 0.64f, 0.22f),
            floatArrayOf(0.95f, 0.94f, 0.88f)
        )
        for (gi in glazeColors.indices) {
            val gx = glX - 1.60f + gi * 0.80f
            val gz = glZ + 1.32f
            mb.addCylinder(MatId.TIMBER_BARN, gx, 0f, gz, 0.26f, 0.29f, 0.52f, 8, 0.62f, 0.46f, 0.30f, capTop = false, baseY = glY)
            mb.addCylinder(MatId.CANVAS_COLOR, gx, 0.44f, gz, 0.25f, 0.25f, 0.08f, 8, glazeColors[gi][0], glazeColors[gi][1], glazeColors[gi][2], baseY = glY)
        }

        // 2-Wheeled Pottery Merchant Handcart & Straw-Packed Shipping Crates near South Gate
        val cartX = 5.4f; val cartZ = 11.4f
        val cartY = renderedTerrainY(WorldGeography.POTTERY_X + cartX, WorldGeography.POTTERY_Z + cartZ)
        mb.addShadowQuad(cartX, cartZ, 2.0f, 1.6f, 0.34f)
        mb.addBox(MatId.TIMBER_BARN, cartX - 1.25f, 0.68f, cartZ - 0.82f, cartX + 1.25f, 1.22f, cartZ + 0.82f, 0.68f, 0.50f, 0.32f, baseY = cartY)
        // Twin wooden spoked wheels (left & right of cart)
        for (wz in floatArrayOf(-0.92f, 0.92f)) {
            mb.addRotBox(MatId.TIMBER_DARK, cartX, 0.0f, cartZ + wz, 0.58f, 1.16f, 0.09f, 0f, 0.38f, 0.26f, 0.16f, baseY = cartY)
            mb.addRotBox(MatId.TIMBER_DARK, cartX, 0.0f, cartZ + wz, 0.58f, 1.16f, 0.09f, 0.785f, 0.38f, 0.26f, 0.16f, baseY = cartY)
        }
        // Pull shafts pointing toward South Gate
        mb.addBox(MatId.TIMBER_DARK, cartX - 2.45f, 0.72f, cartZ - 0.52f, cartX - 1.20f, 0.84f, cartZ - 0.38f, 0.42f, 0.30f, 0.18f, baseY = cartY)
        mb.addBox(MatId.TIMBER_DARK, cartX - 2.45f, 0.72f, cartZ + 0.38f, cartX - 1.20f, 0.84f, cartZ + 0.52f, 0.42f, 0.30f, 0.18f, baseY = cartY)
        // Freshly glazed ceramic amphorae & vases packed inside the merchant cart!
        mb.addCeramicVessel(cartX - 0.55f, 1.18f, cartZ - 0.25f, 0.72f, 0, baseY = cartY)
        mb.addCeramicVessel(cartX + 0.25f, 1.18f, cartZ + 0.22f, 0.68f, 1, baseY = cartY)
        mb.addCeramicVessel(cartX + 0.72f, 1.18f, cartZ - 0.24f, 0.66f, 3, baseY = cartY)

        // Straw-packed shipping crates & clustered amphora display near SW courtyard
        mb.addBox(MatId.TIMBER_BARN, -6.4f, 0f, 10.6f, -4.8f, 1.15f, 12.2f, 0.74f, 0.56f, 0.36f)
        mb.addBox(MatId.TIMBER_BARN, -4.6f, 0f, 11.2f, -3.4f, 0.92f, 12.4f, 0.70f, 0.52f, 0.34f)
        mb.addCeramicVessel(-5.6f, 1.15f, 11.4f, 0.78f, 4)
        mb.addCeramicVessel(-4.0f, 0.92f, 11.8f, 0.68f, 0)
        mb.addCeramicVessel(-3.9f, 0.0f, 9.8f, 0.96f, 0, rotY = 0.6f)
        mb.addCeramicVessel(-4.9f, 0.0f, 9.4f, 0.84f, 2)

        // Ornamental Potted Olive Planters framing the Studio & Courtyard Gates
        mb.addPottedOlivePlanter(-10.8f, -1.8f, 1.05f)
        mb.addPottedOlivePlanter(8.6f, -1.8f, 1.05f)
        mb.addPottedOlivePlanter(-4.2f, 14.0f, 0.96f)
        mb.addPottedOlivePlanter(4.2f, 14.0f, 0.96f)
        mb.addPottedOlivePlanter(-17.8f, 13.8f, 1.05f)
        mb.addPottedOlivePlanter(17.6f, 13.8f, 1.05f)

        return mb.build()
    }

    // =========================================================================
    // ARTICULATED POTTERY WORKSHOP ARTISANS (1.74m Potters, Kiln Stokers & Porters)
    // =========================================================================
    private class DynPartBuf {
        var verts = FloatArray(4096)
        var size = 0

        private fun ensure(addFloats: Int) {
            if (size + addFloats > verts.size) {
                var next = verts.size * 2
                while (next < size + addFloats) next *= 2
                verts = verts.copyOf(next)
            }
        }

        private fun pushV(px: Float, py: Float, pz: Float, nx: Float, ny: Float, nz: Float, u: Float, bone: Float, cr: Float, cg: Float, cb: Float) {
            ensure(11)
            verts[size++] = px; verts[size++] = py; verts[size++] = pz
            verts[size++] = nx; verts[size++] = ny; verts[size++] = nz
            verts[size++] = u; verts[size++] = bone
            verts[size++] = cr; verts[size++] = cg; verts[size++] = cb
        }

        fun quad(
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            x2: Float, y2: Float, z2: Float,
            x3: Float, y3: Float, z3: Float,
            bone: Int, sr: Float, sg: Float, sb: Float
        ) {
            val ux = x1 - x0; val uy = y1 - y0; val uz = z1 - z0
            val vx = x3 - x0; val vy = y3 - y0; val vz = z3 - z0
            var nx = uy * vz - uz * vy; var ny = uz * vx - ux * vz; var nz = ux * vy - uy * vx
            val len = sqrt(nx * nx + ny * ny + nz * nz)
            if (len > 1e-6f) { nx /= len; ny /= len; nz /= len } else { nx = 0f; ny = 1f; nz = 0f }
            val lr = lin(sr); val lg = lin(sg); val lb = lin(sb); val bf = 0.5f + bone * 10f
            pushV(x0, y0, z0, nx, ny, nz, 0f, bf, lr, lg, lb)
            pushV(x1, y1, z1, nx, ny, nz, 1f, bf, lr, lg, lb)
            pushV(x2, y2, z2, nx, ny, nz, 1f, bf, lr, lg, lb)
            pushV(x0, y0, z0, nx, ny, nz, 0f, bf, lr, lg, lb)
            pushV(x2, y2, z2, nx, ny, nz, 1f, bf, lr, lg, lb)
            pushV(x3, y3, z3, nx, ny, nz, 0f, bf, lr, lg, lb)
        }

        fun box(x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float, bone: Int, sr: Float, sg: Float, sb: Float) {
            quad(x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, bone, sr, sg, sb)
            quad(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, bone, sr * 0.94f, sg * 0.94f, sb * 0.94f)
            quad(x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, bone, sr * 0.88f, sg * 0.88f, sb * 0.88f)
            quad(x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, bone, sr * 0.91f, sg * 0.91f, sb * 0.91f)
            quad(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, bone, sr * 0.86f, sg * 0.86f, sb * 0.86f)
        }

        fun sphere(cx: Float, cy: Float, cz: Float, rx: Float, ry: Float, rz: Float, rings: Int, segs: Int, bone: Int, sr: Float, sg: Float, sb: Float) {
            for (r in 0 until rings) {
                val p0 = (r.toFloat() / rings) * PI.toFloat()
                val p1 = ((r + 1).toFloat() / rings) * PI.toFloat()
                val sp0 = sin(p0); val cp0 = cos(p0); val sp1 = sin(p1); val cp1 = cos(p1)
                for (s in 0 until segs) {
                    val t0 = (s.toFloat() / segs) * TWO_PI
                    val t1 = ((s + 1).toFloat() / segs) * TWO_PI
                    val ct0 = cos(t0); val st0 = sin(t0); val ct1 = cos(t1); val st1 = sin(t1)
                    quad(
                        cx + rx * sp0 * ct0, cy + ry * cp0, cz + rz * sp0 * st0,
                        cx + rx * sp1 * ct0, cy + ry * cp1, cz + rz * sp1 * st0,
                        cx + rx * sp1 * ct1, cy + ry * cp1, cz + rz * sp1 * st1,
                        cx + rx * sp0 * ct1, cy + ry * cp0, cz + rz * sp0 * st1,
                        bone, sr, sg, sb
                    )
                }
            }
        }

        fun toArray(): FloatArray = verts.copyOf(size)
    }

    fun buildPotteryWorkerUnitMesh(): PotteryWorkerUnitMesh {
        val body = DynPartBuf()
        val coat = DynPartBuf()
        val metal = DynPartBuf()
        val skinR = 0.90f; val skinG = 0.74f; val skinB = 0.60f

        // Leather work shoes & artisan trousers (Bone 0)
        for (side in floatArrayOf(-0.11f, 0.11f)) {
            body.box(side - 0.08f, 0.0f, -0.09f, side + 0.08f, 0.30f, 0.13f, 0, 0.24f, 0.18f, 0.14f)
            body.box(side - 0.085f, 0.28f, -0.085f, side + 0.085f, 0.88f, 0.085f, 0, 0.30f, 0.28f, 0.26f)
        }
        // Artisan Shirt (coatVerts — tinted per actor) + Clay-Dusted Canvas Potter's Apron!
        coat.box(-0.22f, 0.84f, -0.14f, 0.22f, 1.44f, 0.15f, 1, 0.95f, 0.95f, 0.95f)
        body.box(-0.18f, 0.48f, 0.14f, 0.18f, 1.28f, 0.19f, 1, 0.82f, 0.72f, 0.60f)
        // Subtle terracotta clay smudges on apron front
        body.box(-0.11f, 0.74f, 0.18f, 0.09f, 0.96f, 0.20f, 1, 0.76f, 0.46f, 0.30f)
        // Head, hair & rolled linen artisan headscarf
        body.sphere(0f, 1.60f, 0.01f, 0.094f, 0.110f, 0.102f, 5, 8, 1, skinR, skinG, skinB)
        body.sphere(0f, 1.68f, -0.02f, 0.106f, 0.068f, 0.108f, 4, 8, 1, 0.30f, 0.22f, 0.16f)
        // Rolled-sleeve Arms (Bones 2 & 3)
        coat.box(0.21f, 1.16f, -0.06f, 0.33f, 1.42f, 0.08f, 2, 0.94f, 0.94f, 0.94f)
        body.box(0.22f, 0.88f, -0.05f, 0.32f, 1.18f, 0.07f, 2, skinR, skinG, skinB)
        coat.box(-0.33f, 1.16f, -0.06f, -0.21f, 1.42f, 0.08f, 3, 0.94f, 0.94f, 0.94f)
        body.box(-0.32f, 0.88f, -0.05f, -0.22f, 1.18f, 0.07f, 3, skinR, skinG, skinB)
        // Freshly turned terracotta ceramic vase held in right hand (Bone 3)
        body.sphere(-0.27f, 0.86f, 0.18f, 0.095f, 0.135f, 0.095f, 4, 7, 3, 0.82f, 0.44f, 0.26f)
        metal.box(-0.32f, 0.97f, 0.13f, -0.22f, 1.02f, 0.23f, 3, 0.86f, 0.50f, 0.30f)

        return PotteryWorkerUnitMesh(body.toArray(), coat.toArray(), metal.toArray())
    }

    fun buildPotteryWorkerActors(): List<PotteryWorkerActor> = listOf(
        // 4 Master Potters & Glaze Painters shaping vessels at the veranda kick-wheels & glazing bench
        PotteryWorkerActor(PotteryWorkerRole.WHEEL_POTTER, -7.2f, -1.4f, PI.toFloat(), 0.78f, 0.44f, 0.28f, 0.2f, 0),
        PotteryWorkerActor(PotteryWorkerRole.WHEEL_POTTER, -3.3f, -1.4f, PI.toFloat(), 0.34f, 0.56f, 0.50f, 1.4f, 0),
        PotteryWorkerActor(PotteryWorkerRole.WHEEL_POTTER, 1.3f, -1.4f, PI.toFloat(), 0.28f, 0.44f, 0.70f, 2.6f, 0),
        PotteryWorkerActor(PotteryWorkerRole.WHEEL_POTTER, 5.4f, 3.8f, 0.0f, 0.82f, 0.64f, 0.32f, 0.9f, 0),
        // 2 Kiln Stokers & Clay Kneaders tending the glowing beehive kiln & kneading raw clay
        PotteryWorkerActor(PotteryWorkerRole.KILN_STOKER, 8.9f, -5.6f, (PI * 0.5).toFloat(), 0.74f, 0.30f, 0.24f, 0.5f, 0),
        PotteryWorkerActor(PotteryWorkerRole.KILN_STOKER, -11.4f, 4.0f, 0.0f, 0.56f, 0.46f, 0.34f, 2.0f, 0),
        // 2 Ceramic Porters walking continuous loops between wheels, drying racks, kilns & shipping cart
        PotteryWorkerActor(PotteryWorkerRole.POTTERY_PORTER, 0.0f, 2.0f, 0f, 0.42f, 0.54f, 0.36f, 0.0f, 0),
        PotteryWorkerActor(PotteryWorkerRole.POTTERY_PORTER, -8.0f, 8.0f, 0f, 0.66f, 0.42f, 0.30f, 2.5f, 1)
    )
}
