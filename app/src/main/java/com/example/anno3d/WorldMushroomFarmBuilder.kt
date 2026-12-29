package com.example.anno3d

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class WorldMushroomFarmData(
    val matChunks: List<WorldMatChunk>,
    val shadowVerts: FloatArray,
    val waterVerts: FloatArray
)

data class MushroomWorkerUnitMesh(
    val bodyVerts: FloatArray,
    val coatVerts: FloatArray,
    val metalVerts: FloatArray
)

enum class MushroomWorkerRole {
    LOG_TENDER,
    SHED_HARVESTER,
    BASKET_PORTER
}

data class MushroomWorkerActor(
    val role: MushroomWorkerRole,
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
 * Ultra-Detailed Anno 1800 Woodland Mushroom Cultivation Farm ("아노 버섯 재배장")
 * Sited on the shady NW Forest Edge at (MUSHROOM_FARM_X = -98, MUSHROOM_FARM_Z = -138),
 * strictly outside the locked ±72 x ±62 village, connected to the Sawmill & NW Corridor.
 *
 * Features:
 * - 40m x 32m mossy timber-and-fieldstone woodland compound with twin arched gates crowned with
 *   sculpted ornamental giant porcini mushroom finials, copper lanterns & framing woodland oak trees
 * - North Center: 2-Story Half-Timbered Spore-Inoculation & Drying Barn with steep slate roof,
 *   louvered ridge ventilation cupola, brick drying chimney, gilded mushroom guild sign & front
 *   sorting veranda lined with overflowing mushroom harvest baskets
 * - East Wing: Twin Shaded Timber & Reed-Thatch Mushroom Cultivation Houses with open louvered
 *   sides revealing 3-tier dark compost beds packed with sculpted white button & oyster mushrooms
 * - West Wing: Slatted-Pergola Shaded Oak-Log Shiitake Cultivation Yard (4 A-frame leaning oak-log
 *   rows studded with sculpted Shiitake clusters) + Sunken Stone Springwater Log-Soaking Trough
 *   with live animated water (5-float OCEAN_FS format), soaking oak logs & wooden water pump
 * - South Courtyard: Timber Compost & Oak-Sawdust Substrate Bays, Multi-Tier Mushroom Sun-Drying
 *   Frames, Harvest Weighing Table & 2-Wheeled Mushroom Market Handcart loaded with baskets
 * - 8 Animated Articulated Mushroom Farmers (Log Tenders, Shed Harvesters & Basket Porters)
 */
object WorldMushroomFarmBuilder {

    private const val VERTEX_FLOATS = 11
    private const val TWO_PI = (PI * 2.0).toFloat()
    private const val MAX_VERTS_PER_CHUNK = 24000

    private fun lin(c: Float): Float = c.coerceIn(0f, 1f).pow(2.2f)

    internal fun renderedTerrainY(px: Float, pz: Float): Float =
        WorldMilitaryBarracksBuilder.renderedTerrainY(px, pz)

    private class MushroomMeshBuilder(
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

        /** Exact 5-float/vertex (x, y, z, u, v) ground shadow quad matching SHADOW_BLOB_VS (30 floats). */
        fun addShadowQuad(lx: Float, lz: Float, rx: Float, rz: Float) {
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

        /** Exact 5-float/vertex (x, y, z, waterU, 0f) animated water quad matching OCEAN_FS (30 floats). */
        fun addWaterQuad(lx0: Float, lz0: Float, lx1: Float, lz1: Float, yOff: Float, depth: Float = 0.44f) {
            val need = waterSize + 30
            if (need > waterBuf.size) waterBuf = waterBuf.copyOf(max(waterBuf.size * 2, need))
            val cy = groundY((lx0 + lx1) * 0.5f, (lz0 + lz1) * 0.5f) + yOff
            val x0 = ox + lx0; val x1 = ox + lx1
            val z0 = oz + lz0; val z1 = oz + lz1
            val waterU = -depth.coerceIn(0.24f, 0.55f)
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
            b.pushTri(i0, i1, i2); b.pushTri(i0, i2, i3)
        }

        fun addTriW(
            mat: MatId,
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            x2: Float, y2: Float, z2: Float,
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
            val i0 = b.pushVert(x0, y0, z0, nx, ny, nz, 0f, 0f, lr, lg, lb)
            val i1 = b.pushVert(x1, y1, z1, nx, ny, nz, 1f, 0f, lr, lg, lb)
            val i2 = b.pushVert(x2, y2, z2, nx, ny, nz, 0.5f, 1f, lr, lg, lb)
            b.pushTri(i0, i1, i2)
        }

        fun addBoxW(
            mat: MatId,
            cx: Float, y0: Float, cz: Float,
            w: Float, h: Float, d: Float,
            sr: Float, sg: Float, sb: Float,
            yaw: Float = 0f,
            uvScale: Float = 0.25f,
            custom: CustomWorldMat = CustomWorldMat.NONE
        ) {
            val hw = w * 0.5f; val hd = d * 0.5f
            val y1 = y0 + h
            val ca = cos(yaw); val sa = sin(yaw)
            fun tx(lx: Float, lz: Float) = cx + lx * ca - lz * sa
            fun tz(lx: Float, lz: Float) = cz + lx * sa + lz * ca
            val x00 = tx(-hw, -hd); val z00 = tz(-hw, -hd)
            val x10 = tx(hw, -hd); val z10 = tz(hw, -hd)
            val x11 = tx(hw, hd); val z11 = tz(hw, hd)
            val x01 = tx(-hw, hd); val z01 = tz(-hw, hd)
            val uw = w * uvScale; val ud = d * uvScale; val vh = h * uvScale
            addQuadW(mat, x01, y0, z01, x11, y0, z11, x11, y1, z11, x01, y1, z01, 0f, 0f, uw, vh, sr, sg, sb, custom)
            addQuadW(mat, x10, y0, z10, x00, y0, z00, x00, y1, z00, x10, y1, z10, 0f, 0f, uw, vh, sr * 0.90f, sg * 0.90f, sb * 0.90f, custom)
            addQuadW(mat, x11, y0, z11, x10, y0, z10, x10, y1, z10, x11, y1, z11, 0f, 0f, ud, vh, sr * 0.95f, sg * 0.95f, sb * 0.95f, custom)
            addQuadW(mat, x00, y0, z00, x01, y0, z01, x01, y1, z01, x00, y1, z00, 0f, 0f, ud, vh, sr * 0.88f, sg * 0.88f, sb * 0.88f, custom)
            addQuadW(mat, x00, y1, z00, x01, y1, z01, x11, y1, z11, x10, y1, z10, 0f, 0f, uw, ud, sr * 1.04f, sg * 1.04f, sb * 1.04f, custom)
        }

        fun addBoxL(
            mat: MatId,
            lx: Float, yOff: Float, lz: Float,
            w: Float, h: Float, d: Float,
            sr: Float, sg: Float, sb: Float,
            yaw: Float = 0f,
            uvScale: Float = 0.25f,
            custom: CustomWorldMat = CustomWorldMat.NONE
        ) {
            val by = groundY(lx, lz) + yOff
            addBoxW(mat, ox + lx, by, oz + lz, w, h, d, sr, sg, sb, yaw, uvScale, custom)
        }

        fun addCylinderW(
            mat: MatId,
            cx: Float, y0: Float, cz: Float,
            rBot: Float, rTop: Float, h: Float,
            segs: Int,
            sr: Float, sg: Float, sb: Float,
            capTop: Boolean = true,
            custom: CustomWorldMat = CustomWorldMat.NONE
        ) {
            val b = bucketFor(mat, custom, segs * 4 + 4)
            val lr = lin(sr); val lg = lin(sg); val lb = lin(sb)
            val y1 = y0 + h
            val topCenter = if (capTop && rTop > 0.01f) b.pushVert(cx, y1, cz, 0f, 1f, 0f, 0.5f, 0.5f, lr, lg, lb) else -1
            val slope = (rBot - rTop) / max(h, 0.01f)
            val nLen = sqrt(1f + slope * slope)
            for (s in 0 until segs) {
                val a0 = (s.toFloat() / segs) * TWO_PI
                val a1 = ((s + 1).toFloat() / segs) * TWO_PI
                val c0 = cos(a0); val s0 = sin(a0)
                val c1 = cos(a1); val s1 = sin(a1)
                val nx0 = c0 / nLen; val ny = slope / nLen; val nz0 = s0 / nLen
                val nx1 = c1 / nLen; val nz1 = s1 / nLen
                val u0 = s.toFloat() / segs; val u1 = (s + 1).toFloat() / segs
                val i0 = b.pushVert(cx + c0 * rBot, y0, cz + s0 * rBot, nx0, ny, nz0, u0, 0f, lr, lg, lb)
                val i1 = b.pushVert(cx + c1 * rBot, y0, cz + s1 * rBot, nx1, ny, nz1, u1, 0f, lr, lg, lb)
                val i2 = b.pushVert(cx + c1 * rTop, y1, cz + s1 * rTop, nx1, ny, nz1, u1, 1f, lr, lg, lb)
                val i3 = b.pushVert(cx + c0 * rTop, y1, cz + s0 * rTop, nx0, ny, nz0, u0, 1f, lr, lg, lb)
                b.pushTri(i0, i1, i2); b.pushTri(i0, i2, i3)
                if (topCenter >= 0) {
                    val t0 = b.pushVert(cx + c0 * rTop, y1, cz + s0 * rTop, 0f, 1f, 0f, 0.5f + c0 * 0.5f, 0.5f + s0 * 0.5f, lr, lg, lb)
                    val t1 = b.pushVert(cx + c1 * rTop, y1, cz + s1 * rTop, 0f, 1f, 0f, 0.5f + c1 * 0.5f, 0.5f + s1 * 0.5f, lr, lg, lb)
                    b.pushTri(topCenter, t1, t0)
                }
            }
        }

        /** Oriented 3D cylindrical log or beam between two arbitrary world points (with end caps). */
        fun addBeamCylinderW(
            mat: MatId,
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            radius: Float,
            segs: Int,
            sr: Float, sg: Float, sb: Float,
            endCapR: Float = sr * 1.24f, endCapG: Float = sg * 1.18f, endCapB: Float = sb * 1.02f,
            custom: CustomWorldMat = CustomWorldMat.NONE
        ) {
            val dx = x1 - x0; val dy = y1 - y0; val dz = z1 - z0
            val len = sqrt(dx * dx + dy * dy + dz * dz)
            if (len < 1e-4f) return
            val ax = dx / len; val ay = dy / len; val az = dz / len
            // Build orthonormal basis (U, V) perpendicular to axis A
            var ux = if (abs(ay) < 0.9f) 0f else 1f
            var uy = if (abs(ay) < 0.9f) 1f else 0f
            var uz = 0f
            // u = normalize(cross(up, A))
            val cx0 = uy * az - uz * ay
            val cy0 = uz * ax - ux * az
            val cz0 = ux * ay - uy * ax
            val cLen = sqrt(cx0 * cx0 + cy0 * cy0 + cz0 * cz0).coerceAtLeast(1e-5f)
            ux = cx0 / cLen; uy = cy0 / cLen; uz = cz0 / cLen
            val vx = ay * uz - az * uy
            val vy = az * ux - ax * uz
            val vz = ax * uy - ay * ux

            val b = bucketFor(mat, custom, segs * 6 + 4)
            val lr = lin(sr); val lg = lin(sg); val lb = lin(sb)
            val cr = lin(endCapR); val cg = lin(endCapG); val cb = lin(endCapB)
            val cBot = b.pushVert(x0, y0, z0, -ax, -ay, -az, 0.5f, 0.5f, cr, cg, cb)
            val cTop = b.pushVert(x1, y1, z1, ax, ay, az, 0.5f, 0.5f, cr, cg, cb)

            for (s in 0 until segs) {
                val a0 = (s.toFloat() / segs) * TWO_PI
                val a1 = ((s + 1).toFloat() / segs) * TWO_PI
                val c0 = cos(a0); val s0 = sin(a0)
                val c1 = cos(a1); val s1 = sin(a1)
                val nx0 = ux * c0 + vx * s0; val ny0 = uy * c0 + vy * s0; val nz0 = uz * c0 + vz * s0
                val nx1 = ux * c1 + vx * s1; val ny1 = uy * c1 + vy * s1; val nz1 = uz * c1 + vz * s1
                val u0 = s.toFloat() / segs; val u1 = (s + 1).toFloat() / segs
                val i0 = b.pushVert(x0 + nx0 * radius, y0 + ny0 * radius, z0 + nz0 * radius, nx0, ny0, nz0, u0, 0f, lr, lg, lb)
                val i1 = b.pushVert(x0 + nx1 * radius, y0 + ny1 * radius, z0 + nz1 * radius, nx1, ny1, nz1, u1, 0f, lr, lg, lb)
                val i2 = b.pushVert(x1 + nx1 * radius, y1 + ny1 * radius, z1 + nz1 * radius, nx1, ny1, nz1, u1, len * 0.5f, lr, lg, lb)
                val i3 = b.pushVert(x1 + nx0 * radius, y1 + ny0 * radius, z1 + nz0 * radius, nx0, ny0, nz0, u0, len * 0.5f, lr, lg, lb)
                b.pushTri(i0, i1, i2); b.pushTri(i0, i2, i3)

                // End caps showing warm sawn oak heartwood grain
                val b0 = b.pushVert(x0 + nx0 * radius, y0 + ny0 * radius, z0 + nz0 * radius, -ax, -ay, -az, 0.5f + c0 * 0.4f, 0.5f + s0 * 0.4f, cr, cg, cb)
                val b1 = b.pushVert(x0 + nx1 * radius, y0 + ny1 * radius, z0 + nz1 * radius, -ax, -ay, -az, 0.5f + c1 * 0.4f, 0.5f + s1 * 0.4f, cr, cg, cb)
                b.pushTri(cBot, b0, b1)
                val t0 = b.pushVert(x1 + nx0 * radius, y1 + ny0 * radius, z1 + nz0 * radius, ax, ay, az, 0.5f + c0 * 0.4f, 0.5f + s0 * 0.4f, cr, cg, cb)
                val t1 = b.pushVert(x1 + nx1 * radius, y1 + ny1 * radius, z1 + nz1 * radius, ax, ay, az, 0.5f + c1 * 0.4f, 0.5f + s1 * 0.4f, cr, cg, cb)
                b.pushTri(cTop, t1, t0)
            }
        }

        fun addEllipsoidW(
            mat: MatId,
            cx: Float, cy: Float, cz: Float,
            rx: Float, ry: Float, rz: Float,
            rings: Int, segs: Int,
            sr: Float, sg: Float, sb: Float,
            custom: CustomWorldMat = CustomWorldMat.NONE
        ) {
            val b = bucketFor(mat, custom, (rings + 1) * (segs + 1))
            val base = b.vertCount
            for (r in 0..rings) {
                val phi = (r.toFloat() / rings) * PI.toFloat()
                val sp = sin(phi); val cp = cos(phi)
                val shade = (0.86f + 0.16f * cp).coerceIn(0.74f, 1.06f)
                val lr = lin(sr * shade); val lg = lin(sg * shade); val lb = lin(sb * shade)
                for (s in 0..segs) {
                    val th = (s.toFloat() / segs) * TWO_PI
                    val nx = sp * cos(th); val ny = cp; val nz = sp * sin(th)
                    b.pushVert(cx + nx * rx, cy + ny * ry, cz + nz * rz, nx, ny, nz, s.toFloat() / segs, r.toFloat() / rings, lr, lg, lb)
                }
            }
            val row = segs + 1
            for (r in 0 until rings) {
                for (s in 0 until segs) {
                    val i0 = base + r * row + s
                    val i1 = i0 + 1
                    val i2 = i0 + row + 1
                    val i3 = i0 + row
                    b.pushTri(i0, i2, i1); b.pushTri(i0, i3, i2)
                }
            }
        }

        /**
         * Sculpted 3D Edible Mushroom (tapered cream stalk + underside gill ring + curved umbrella dome cap).
         * Used across oak Shiitake logs, cultivation house compost beds, wicker baskets, drying racks & gate finials!
         */
        fun addSculptedMushroomW(
            cx: Float, yBase: Float, cz: Float,
            stemR: Float, stemH: Float,
            capR: Float, capH: Float,
            capRCol: Float, capGCol: Float, capBCol: Float,
            stemRCol: Float = 0.94f, stemGCol: Float = 0.90f, stemBCol: Float = 0.82f,
            segs: Int = 7
        ) {
            // Plump tapered stalk
            addCylinderW(
                MatId.CANVAS_COLOR, cx, yBase, cz,
                stemR * 1.18f, stemR * 0.78f, stemH, segs,
                stemRCol, stemGCol, stemBCol, capTop = false
            )
            // Underside pale cream gill disc
            val gillY = yBase + stemH * 0.92f
            addCylinderW(
                MatId.CANVAS_COLOR, cx, gillY, cz,
                capR * 0.92f, capR * 0.98f, capH * 0.18f, segs,
                stemRCol * 0.92f, stemGCol * 0.88f, stemBCol * 0.78f, capTop = false
            )
            // Curved dome umbrella cap (upper hemisphere)
            val b = bucketFor(MatId.CANVAS_COLOR, CustomWorldMat.NONE, 3 * (segs + 1) + 4)
            val rings = 3
            val base = b.vertCount
            val capY0 = gillY + capH * 0.14f
            for (r in 0..rings) {
                val phi = (r.toFloat() / rings) * (PI.toFloat() * 0.5f)
                val sinP = sin(phi)
                val cosP = cos(phi)
                val shade = 0.86f + 0.18f * cosP
                val lr = lin(capRCol * shade); val lg = lin(capGCol * shade); val lb = lin(capBCol * shade)
                for (s in 0..segs) {
                    val th = (s.toFloat() / segs) * TWO_PI
                    val nx = sinP * cos(th); val ny = cosP; val nz = sinP * sin(th)
                    b.pushVert(
                        cx + nx * capR, capY0 + ny * capH, cz + nz * capR,
                        nx, ny, nz, s.toFloat() / segs, r.toFloat() / rings,
                        lr, lg, lb
                    )
                }
            }
            val row = segs + 1
            for (r in 0 until rings) {
                for (s in 0 until segs) {
                    val i0 = base + r * row + s
                    val i1 = i0 + 1
                    val i2 = i0 + row + 1
                    val i3 = i0 + row
                    b.pushTri(i0, i2, i1); b.pushTri(i0, i3, i2)
                }
            }
        }

        /** Woven Wicker Harvest Basket brimming with sculpted freshly picked mushrooms! */
        fun addMushroomBasketW(cx: Float, y0: Float, cz: Float, radius: Float, variety: Int) {
            // Woven willow wicker basket body
            addCylinderW(MatId.ROOF_THATCH, cx, y0, cz, radius * 0.82f, radius, radius * 0.82f, 9, 0.78f, 0.62f, 0.38f, capTop = true)
            // Rim hoop
            addCylinderW(MatId.TIMBER_DARK, cx, y0 + radius * 0.74f, cz, radius * 1.03f, radius * 1.03f, radius * 0.12f, 9, 0.64f, 0.48f, 0.28f, capTop = false)
            val topY = y0 + radius * 0.76f
            val (cr, cg, cb) = when (variety % 4) {
                0 -> Triple(0.54f, 0.34f, 0.18f) // Rich russet Porcini
                1 -> Triple(0.95f, 0.92f, 0.86f) // Plump Ivory Button
                2 -> Triple(0.88f, 0.64f, 0.20f) // Golden Chanterelle
                else -> Triple(0.42f, 0.27f, 0.16f) // Deep Chestnut Shiitake
            }
            // Cluster of 5 mushrooms piled in the basket
            addSculptedMushroomW(cx, topY, cz, radius * 0.15f, radius * 0.26f, radius * 0.32f, radius * 0.24f, cr, cg, cb, segs = 6)
            for (k in 0 until 4) {
                val ang = k * (PI.toFloat() * 0.5f) + variety * 0.6f
                val mx = cx + cos(ang) * radius * 0.42f
                val mz = cz + sin(ang) * radius * 0.42f
                addSculptedMushroomW(mx, topY - 0.04f, mz, radius * 0.12f, radius * 0.20f, radius * 0.26f, radius * 0.19f, cr * 0.95f, cg * 0.95f, cb * 0.95f, segs = 5)
            }
        }

        /** Terrain-draped paving slab grid (zero clipping or floating on gentle hills). */
        fun addTerrainSlab(
            mat: MatId,
            lx0: Float, lz0: Float, lx1: Float, lz1: Float,
            yOff: Float,
            nx: Int, nz: Int,
            sr: Float, sg: Float, sb: Float,
            uvScale: Float = 0.22f,
            custom: CustomWorldMat = CustomWorldMat.NONE
        ) {
            val b = bucketFor(mat, custom, (nx + 1) * (nz + 1))
            val base = b.vertCount
            val lr = lin(sr); val lg = lin(sg); val lb = lin(sb)
            for (iz in 0..nz) {
                val lz = lz0 + (lz1 - lz0) * (iz.toFloat() / nz)
                for (ix in 0..nx) {
                    val lx = lx0 + (lx1 - lx0) * (ix.toFloat() / nx)
                    val wx = ox + lx; val wz = oz + lz
                    val wy = renderedTerrainY(wx, wz) + yOff
                    b.pushVert(wx, wy, wz, 0f, 1f, 0f, lx * uvScale, lz * uvScale, lr, lg, lb)
                }
            }
            val row = nx + 1
            for (iz in 0 until nz) {
                for (ix in 0 until nx) {
                    val i0 = base + iz * row + ix
                    val i1 = i0 + 1
                    val i2 = i0 + row + 1
                    val i3 = i0 + row
                    b.pushTri(i0, i3, i2); b.pushTri(i0, i2, i1)
                }
            }
        }

        /** Pitched Gable Roof with overhanging eaves & ridge beam. */
        fun addGableRoofW(
            mat: MatId,
            cx: Float, yEave: Float, cz: Float,
            spanX: Float, spanZ: Float, ridgeH: Float,
            ridgeAlongX: Boolean,
            sr: Float, sg: Float, sb: Float,
            gableWallMat: MatId = MatId.WALL_CREAM,
            gableR: Float = 0.86f, gableG: Float = 0.81f, gableB: Float = 0.71f,
            drawGables: Boolean = true
        ) {
            val hx = spanX * 0.5f; val hz = spanZ * 0.5f
            val yTop = yEave + ridgeH
            if (ridgeAlongX) {
                addQuadW(mat, cx - hx, yEave, cz + hz, cx + hx, yEave, cz + hz, cx + hx, yTop, cz, cx - hx, yTop, cz, 0f, 0f, spanX * 0.35f, spanZ * 0.25f, sr, sg, sb)
                addQuadW(mat, cx + hx, yEave, cz - hz, cx - hx, yEave, cz - hz, cx - hx, yTop, cz, cx + hx, yTop, cz, 0f, 0f, spanX * 0.35f, spanZ * 0.25f, sr * 0.90f, sg * 0.90f, sb * 0.90f)
                if (drawGables) {
                    addTriW(gableWallMat, cx - hx + 0.22f, yEave, cz - hz + 0.28f, cx - hx + 0.22f, yEave, cz + hz - 0.28f, cx - hx + 0.22f, yTop, cz, gableR, gableG, gableB)
                    addTriW(gableWallMat, cx + hx - 0.22f, yEave, cz + hz - 0.28f, cx + hx - 0.22f, yEave, cz - hz + 0.28f, cx + hx - 0.22f, yTop, cz, gableR * 0.94f, gableG * 0.94f, gableB * 0.94f)
                }
                addBoxW(MatId.TIMBER_DARK, cx, yTop - 0.14f, cz, spanX + 0.3f, 0.24f, 0.26f, 0.42f, 0.30f, 0.20f)
            } else {
                addQuadW(mat, cx - hx, yEave, cz - hz, cx - hx, yEave, cz + hz, cx, yTop, cz + hz, cx, yTop, cz - hz, 0f, 0f, spanZ * 0.35f, spanX * 0.25f, sr, sg, sb)
                addQuadW(mat, cx + hx, yEave, cz + hz, cx + hx, yEave, cz - hz, cx, yTop, cz - hz, cx, yTop, cz + hz, 0f, 0f, spanZ * 0.35f, spanX * 0.25f, sr * 0.90f, sg * 0.90f, sb * 0.90f)
                if (drawGables) {
                    addTriW(gableWallMat, cx - hx + 0.28f, yEave, cz + hz - 0.22f, cx + hx - 0.28f, yEave, cz + hz - 0.22f, cx, yTop, cz + hz - 0.22f, gableR, gableG, gableB)
                    addTriW(gableWallMat, cx + hx - 0.28f, yEave, cz - hz + 0.22f, cx - hx + 0.28f, yEave, cz - hz + 0.22f, cx, yTop, cz - hz + 0.22f, gableR * 0.94f, gableG * 0.94f, gableB * 0.94f)
                }
                addBoxW(MatId.TIMBER_DARK, cx, yTop - 0.14f, cz, 0.26f, 0.24f, spanZ + 0.3f, 0.42f, 0.30f, 0.20f)
            }
        }

        /**
         * Semi-Open Shaded Timber & Reed-Thatch Mushroom Cultivation House ("그늘 버섯 재배사")
         * Reveals 3-tier dark humus compost shelves packed with dozens of sculpted white button & oyster mushrooms!
         */
        fun addCultivationShed(cx: Float, cz: Float, lenX: Float, spanZ: Float, seed: Int) {
            val baseY = groundY(cx, cz)
            val wx = ox + cx; val wz = oz + cz
            addShadowQuad(cx, cz, lenX * 0.62f, spanZ * 0.68f)

            // Low fieldstone moisture-retaining plinth
            addBoxW(MatId.STONE_LIGHT, wx, baseY - 0.25f, wz, lenX + 0.4f, 0.62f, spanZ + 0.4f, 0.64f, 0.63f, 0.58f)
            // Damp timber floorboard deck
            addBoxW(MatId.TIMBER_DARK, wx, baseY + 0.34f, wz, lenX, 0.14f, spanZ, 0.46f, 0.34f, 0.23f)

            // Sturdy oak corner & bay support posts along front and back
            val cols = 5
            for (i in 0 until cols) {
                val px = wx - lenX * 0.47f + lenX * 0.94f * (i.toFloat() / (cols - 1))
                addBoxW(MatId.TIMBER_DARK, px, baseY + 0.42f, wz - spanZ * 0.46f, 0.24f, 2.75f, 0.24f, 0.40f, 0.28f, 0.18f)
                addBoxW(MatId.TIMBER_DARK, px, baseY + 0.42f, wz + spanZ * 0.46f, 0.24f, 2.75f, 0.24f, 0.40f, 0.28f, 0.18f)
            }
            // Longitudinal top & knee rails + louvered timber shade boards on north wall
            addBoxW(MatId.TIMBER_DARK, wx, baseY + 3.05f, wz - spanZ * 0.46f, lenX + 0.2f, 0.20f, 0.22f, 0.42f, 0.30f, 0.20f)
            addBoxW(MatId.TIMBER_DARK, wx, baseY + 3.05f, wz + spanZ * 0.46f, lenX + 0.2f, 0.20f, 0.22f, 0.42f, 0.30f, 0.20f)
            // Back louvered wall slats (keeps north wind out while letting cool shade air circulate)
            for (sl in 0 until 5) {
                addBoxW(MatId.TIMBER_DARK, wx, baseY + 0.65f + sl * 0.46f, wz - spanZ * 0.47f, lenX - 0.1f, 0.24f, 0.10f, 0.48f, 0.35f, 0.23f)
            }
            // Low knee-wall on south face so the multi-tier mushroom shelves inside are clearly visible!
            addBoxW(MatId.TIMBER_DARK, wx, baseY + 0.46f, wz + spanZ * 0.47f, lenX - 0.1f, 0.56f, 0.12f, 0.46f, 0.33f, 0.22f)
            // End gable plank screens (west & east ends with doorway on west end)
            addBoxW(MatId.TIMBER_DARK, wx + lenX * 0.47f, baseY + 0.46f, wz, 0.14f, 2.60f, spanZ - 0.1f, 0.46f, 0.34f, 0.22f)

            // 2 Long Rows of 3-Tier Wooden Compost Beds packed with sculpted mushrooms!
            val bedLen = lenX - 1.3f
            val rowZs = floatArrayOf(-spanZ * 0.20f, spanZ * 0.18f)
            for ((rIdx, rDz) in rowZs.withIndex()) {
                val rz = wz + rDz
                // Vertical shelf uprights
                for (u in 0 until 4) {
                    val ux = wx - bedLen * 0.48f + bedLen * 0.96f * (u.toFloat() / 3f)
                    addBoxW(MatId.TIMBER_DARK, ux, baseY + 0.46f, rz - 0.62f, 0.10f, 2.25f, 0.10f, 0.44f, 0.32f, 0.21f)
                    addBoxW(MatId.TIMBER_DARK, ux, baseY + 0.46f, rz + 0.62f, 0.10f, 2.25f, 0.10f, 0.44f, 0.32f, 0.21f)
                }
                for (tier in 0 until 3) {
                    val ty = baseY + 0.68f + tier * 0.72f
                    // Timber tray frame
                    addBoxW(MatId.TIMBER_DARK, wx, ty, rz, bedLen, 0.16f, 1.32f, 0.54f, 0.40f, 0.26f)
                    // Dark moist humus mushroom compost substrate
                    addBoxW(MatId.STONE_LIGHT, wx, ty + 0.12f, rz, bedLen - 0.18f, 0.12f, 1.16f, 0.26f, 0.21f, 0.16f)

                    // Sculpted mushroom clusters growing right out of the dark compost beds!
                    val mushCols = 8
                    val isOyster = (seed + rIdx + tier) % 3 == 0
                    val isChestnut = (seed + tier) % 3 == 2
                    val (mr, mg, mb) = when {
                        isOyster -> Triple(0.84f, 0.80f, 0.76f)   // Pale pearl oyster mushrooms
                        isChestnut -> Triple(0.68f, 0.48f, 0.30f) // Warm chestnut cremini/king oyster
                        else -> Triple(0.96f, 0.94f, 0.89f)       // Snow-white button mushrooms
                    }
                    for (m in 0 until mushCols) {
                        val mx = wx - bedLen * 0.43f + bedLen * 0.86f * (m.toFloat() / (mushCols - 1))
                        val mzOff = if ((m + tier) % 2 == 0) 0.22f else -0.22f
                        val capR = 0.20f + ((m * 13 + tier * 7 + seed) % 4) * 0.032f
                        addSculptedMushroomW(
                            mx, ty + 0.22f, rz + mzOff,
                            stemR = capR * 0.38f, stemH = 0.16f,
                            capR = capR, capH = capR * 0.72f,
                            capRCol = mr, capGCol = mg, capBCol = mb,
                            segs = 5
                        )
                        // Companion smaller bud beside it
                        addSculptedMushroomW(
                            mx + 0.24f, ty + 0.22f, rz - mzOff * 0.7f,
                            stemR = capR * 0.28f, stemH = 0.12f,
                            capR = capR * 0.72f, capH = capR * 0.56f,
                            capRCol = mr * 0.96f, capGCol = mg * 0.96f, capBCol = mb * 0.96f,
                            segs = 5
                        )
                    }
                }
            }

            // Overhanging Thick Mossy Reed-Thatch Shade Roof + Roof Ridge Vent Cap!
            addGableRoofW(
                MatId.ROOF_THATCH, wx, baseY + 3.12f, wz,
                lenX + 1.5f, spanZ + 1.5f, 2.05f, ridgeAlongX = true,
                sr = 0.62f, sg = 0.56f, sb = 0.40f,
                gableWallMat = MatId.TIMBER_DARK, gableR = 0.44f, gableG = 0.32f, gableB = 0.21f
            )
            // Small raised wooden humidity-vent lantern along roof ridge
            addBoxW(MatId.TIMBER_DARK, wx, baseY + 5.05f, wz, lenX * 0.38f, 0.48f, 0.72f, 0.42f, 0.30f, 0.20f)
            addGableRoofW(
                MatId.ROOF_SLATE, wx, baseY + 5.48f, wz,
                lenX * 0.44f, 1.02f, 0.38f, ridgeAlongX = true,
                sr = 0.36f, sg = 0.42f, sb = 0.44f, drawGables = false
            )
            // Copper misting water barrel + harvest basket outside west entrance
            addCylinderW(MatId.TIMBER_DARK, wx - lenX * 0.54f, baseY + 0.02f, wz + spanZ * 0.32f, 0.40f, 0.42f, 0.88f, 8, 0.52f, 0.36f, 0.22f)
            addCylinderW(MatId.ROOF_COPPER, wx - lenX * 0.54f, baseY + 0.84f, wz + spanZ * 0.32f, 0.34f, 0.34f, 0.06f, 8, 0.24f, 0.56f, 0.52f)
            addMushroomBasketW(wx - lenX * 0.55f, baseY + 0.02f, wz - spanZ * 0.28f, 0.42f, seed + 1)
        }

        /**
         * Open-Air Shaded Oak-Log Shiitake Cultivation Row (A-frame timber rack with 8 inoculated oak logs
         * leaning at an authentic angle, each studded with sprouting 3D brown-capped Shiitake clusters!).
         */
        fun addOakLogShiitakeRow(cx: Float, cz: Float, lenX: Float, rowSeed: Int) {
            val baseY = groundY(cx, cz)
            val wx = ox + cx; val wz = oz + cz
            addShadowQuad(cx, cz, lenX * 0.56f, 1.15f)

            // Support A-frame end trestles + horizontal oak crossbar
            val halfL = lenX * 0.46f
            for (endX in floatArrayOf(-halfL, halfL)) {
                addBeamCylinderW(MatId.TIMBER_DARK, wx + endX, baseY, wz - 0.65f, wx + endX, baseY + 1.18f, wz, 0.08f, 5, 0.42f, 0.30f, 0.20f)
                addBeamCylinderW(MatId.TIMBER_DARK, wx + endX, baseY, wz + 0.65f, wx + endX, baseY + 1.18f, wz, 0.08f, 5, 0.42f, 0.30f, 0.20f)
            }
            addBeamCylinderW(MatId.TIMBER_DARK, wx - halfL - 0.25f, baseY + 1.12f, wz, wx + halfL + 0.25f, baseY + 1.12f, wz, 0.09f, 6, 0.46f, 0.33f, 0.22f)

            // 8 Leaning Inoculated Oak Logs alternating left/right along the rack
            val logCount = 8
            for (k in 0 until logCount) {
                val lxPos = wx - halfL + 0.36f + (lenX - 1.1f) * (k.toFloat() / (logCount - 1))
                val side = if (k % 2 == 0) 1f else -1f
                val botZ = wz + side * 0.88f
                val topZ = wz - side * 0.14f
                val logR = 0.135f + ((k + rowSeed) % 3) * 0.014f
                addBeamCylinderW(
                    MatId.TIMBER_DARK,
                    lxPos, baseY + 0.06f, botZ,
                    lxPos + ((k % 3) - 1) * 0.06f, baseY + 1.48f, topZ,
                    radius = logR, segs = 6,
                    sr = 0.46f, sg = 0.34f, sb = 0.23f,
                    endCapR = 0.78f, endCapG = 0.64f, endCapB = 0.44f
                )
                // 2–3 Shiitake mushroom clusters sprouting out of the oak bark!
                for (m in 0 until 2) {
                    val t = 0.34f + m * 0.34f + ((k + rowSeed) % 2) * 0.06f
                    val mx = lxPos + (if (m == 0) 0.07f else -0.07f)
                    val my = baseY + 0.06f + 1.42f * t + logR * 0.72f
                    val mz = botZ + (topZ - botZ) * t + side * logR * 0.58f
                    val capR = 0.16f + ((k * 7 + m * 5 + rowSeed) % 3) * 0.028f
                    addSculptedMushroomW(
                        mx, my, mz,
                        stemR = capR * 0.30f, stemH = 0.11f,
                        capR = capR, capH = capR * 0.58f,
                        capRCol = 0.48f, capGCol = 0.31f, capBCol = 0.18f,
                        segs = 5
                    )
                }
            }
        }

        /** Multi-Tier Wooden Mushroom Sun-Drying Rack loaded with rows of sliced golden & brown drying caps! */
        fun addSunDryingFrame(cx: Float, cz: Float, lenX: Float, seed: Int) {
            val baseY = groundY(cx, cz)
            val wx = ox + cx; val wz = oz + cz
            addShadowQuad(cx, cz, lenX * 0.56f, 1.05f)
            val halfL = lenX * 0.48f
            for (px in floatArrayOf(-halfL, halfL)) {
                addBoxW(MatId.TIMBER_DARK, wx + px, baseY, wz - 0.72f, 0.14f, 1.35f, 0.14f, 0.48f, 0.35f, 0.22f)
                addBoxW(MatId.TIMBER_DARK, wx + px, baseY, wz + 0.72f, 0.14f, 1.35f, 0.14f, 0.48f, 0.35f, 0.22f)
            }
            for (tier in 0 until 2) {
                val ty = baseY + 0.62f + tier * 0.58f
                // Woven reed drying screen tray
                addBoxW(MatId.ROOF_THATCH, wx, ty, wz, lenX, 0.09f, 1.50f, 0.76f, 0.64f, 0.42f)
                addBoxW(MatId.TIMBER_DARK, wx, ty - 0.02f, wz - 0.74f, lenX + 0.1f, 0.13f, 0.08f, 0.48f, 0.35f, 0.22f)
                addBoxW(MatId.TIMBER_DARK, wx, ty - 0.02f, wz + 0.74f, lenX + 0.1f, 0.13f, 0.08f, 0.48f, 0.35f, 0.22f)
                // Rows of drying mushroom caps laid out across the reed screen
                val cols = 7
                for (c in 0 until cols) {
                    val mx = wx - lenX * 0.42f + lenX * 0.84f * (c.toFloat() / (cols - 1))
                    for (r in -1..1) {
                        val mz = wz + r * 0.42f
                        val isGold = (c + r + tier + seed) % 3 == 0
                        val capR = if (isGold) 0.13f else 0.16f
                        addCylinderW(
                            MatId.CANVAS_COLOR, mx, ty + 0.08f, mz,
                            capR, capR * 0.72f, 0.09f, 5,
                            if (isGold) 0.86f else 0.56f,
                            if (isGold) 0.64f else 0.38f,
                            if (isGold) 0.24f else 0.22f
                        )
                    }
                }
            }
        }

        /** Lush Mossy Woodland Oak Tree framing the humid mushroom farm corners! */
        fun addWoodlandOakTree(cx: Float, cz: Float, scale: Float, seed: Int) {
            val baseY = groundY(cx, cz)
            val wx = ox + cx; val wz = oz + cz
            addShadowQuad(cx, cz, 2.8f * scale, 2.8f * scale)
            // Gnarled mossy oak trunk + flare roots
            addCylinderW(MatId.TIMBER_DARK, wx, baseY - 0.15f, wz, 0.44f * scale, 0.24f * scale, 3.2f * scale, 7, 0.42f, 0.33f, 0.22f, capTop = false)
            // Rich layered emerald-forest canopy lobes
            val cr = 0.24f + (seed % 3) * 0.04f
            val cg = 0.50f + (seed % 2) * 0.06f
            val cb = 0.20f + (seed % 3) * 0.03f
            addEllipsoidW(MatId.TREE_LEAVES, wx, baseY + 4.3f * scale, wz, 2.2f * scale, 1.55f * scale, 2.1f * scale, 4, 7, cr, cg, cb)
            addEllipsoidW(MatId.TREE_LEAVES, wx + 1.15f * scale, baseY + 3.65f * scale, wz + 0.75f * scale, 1.45f * scale, 1.10f * scale, 1.40f * scale, 4, 6, cr * 1.08f, cg * 1.05f, cb)
            addEllipsoidW(MatId.TREE_LEAVES, wx - 1.10f * scale, baseY + 3.75f * scale, wz - 0.70f * scale, 1.50f * scale, 1.15f * scale, 1.45f * scale, 4, 6, cr * 0.92f, cg * 0.96f, cb)
            // Wild forest mushrooms sprouting around the shady oak tree roots!
            for (k in 0 until 3) {
                val ang = k * 2.1f + seed
                val mx = wx + cos(ang) * 0.78f * scale
                val mz = wz + sin(ang) * 0.78f * scale
                addSculptedMushroomW(mx, baseY, mz, 0.08f, 0.18f, 0.20f, 0.15f, 0.72f, 0.40f, 0.22f, segs = 5)
            }
        }

        /** Arched Timber & Fieldstone Woodland Entrance Gate topped with Giant Sculpted Porcini Finials! */
        fun addMushroomGatePortal(cx: Float, cz: Float, alongX: Boolean) {
            val baseY = groundY(cx, cz)
            val wx = ox + cx; val wz = oz + cz
            val halfGap = 2.05f
            for (side in floatArrayOf(-1f, 1f)) {
                val px = if (alongX) wx + side * halfGap else wx
                val pz = if (alongX) wz else wz + side * halfGap
                // Fieldstone gate pillar + mossy stone cap
                addBoxW(MatId.STONE_LIGHT, px, baseY - 0.2f, pz, 0.96f, 2.65f, 0.96f, 0.66f, 0.65f, 0.58f)
                addBoxW(MatId.TIMBER_DARK, px, baseY + 2.42f, pz, 1.10f, 0.22f, 1.10f, 0.46f, 0.34f, 0.22f)
                // Giant Ornamental Carved Porcini Mushroom Finial on each pillar!
                addSculptedMushroomW(
                    px, baseY + 2.62f, pz,
                    stemR = 0.22f, stemH = 0.48f,
                    capR = 0.54f, capH = 0.40f,
                    capRCol = 0.64f, capGCol = 0.36f, capBCol = 0.18f,
                    segs = 8
                )
            }
            // Heavy timber lintel beam + small shingled gate awning + warm copper hanging lantern
            if (alongX) {
                addBoxW(MatId.TIMBER_DARK, wx, baseY + 2.68f, wz, halfGap * 2f + 0.8f, 0.34f, 0.38f, 0.42f, 0.30f, 0.19f)
                addGableRoofW(MatId.ROOF_SLATE, wx, baseY + 3.00f, wz, halfGap * 2f + 1.5f, 1.48f, 0.68f, ridgeAlongX = true, sr = 0.38f, sg = 0.44f, sb = 0.42f, drawGables = false)
            } else {
                addBoxW(MatId.TIMBER_DARK, wx, baseY + 2.68f, wz, 0.38f, 0.34f, halfGap * 2f + 0.8f, 0.42f, 0.30f, 0.19f)
                addGableRoofW(MatId.ROOF_SLATE, wx, baseY + 3.00f, wz, 1.48f, halfGap * 2f + 1.5f, 0.68f, ridgeAlongX = false, sr = 0.38f, sg = 0.44f, sb = 0.42f, drawGables = false)
            }
            addBoxW(MatId.CANVAS_COLOR, wx, baseY + 2.28f, wz, 0.32f, 0.36f, 0.32f, 1.0f, 0.84f, 0.48f)
        }

        fun build(): WorldMushroomFarmData {
            for (b in buckets.values) flushBucket(b)
            return WorldMushroomFarmData(completed, shadowBuf.copyOf(shadowSize), waterBuf.copyOf(waterSize))
        }
    }

    fun buildMushroomFarm(): WorldMushroomFarmData {
        val ox = WorldGeography.MUSHROOM_FARM_X
        val oz = WorldGeography.MUSHROOM_FARM_Z
        val mb = MushroomMeshBuilder(ox, oz)

        // =========================================================================
        // 1. 40m x 32m MOSSY WOODLAND COURTYARD, STONE PATHS & PERIMETER WALL
        // =========================================================================
        // Rich dark woodland humus-gravel base apron
        mb.addTerrainSlab(MatId.STONE_LIGHT, -19.8f, -15.8f, 19.8f, 15.8f, 0.045f, 10, 8, 0.56f, 0.54f, 0.46f, uvScale = 0.24f)
        // Mossy cobblestone main walkways connecting South Gate, West Gate, Barn, Log Yard & Sheds
        mb.addTerrainSlab(MatId.STONE_LIGHT, -2.5f, -3.0f, 2.5f, 16.0f, 0.085f, 3, 6, 0.72f, 0.70f, 0.62f, uvScale = 0.30f)
        mb.addTerrainSlab(MatId.STONE_LIGHT, -20.0f, -2.2f, 15.5f, 2.2f, 0.085f, 8, 2, 0.72f, 0.70f, 0.62f, uvScale = 0.30f)

        // Low mossy fieldstone & oak-rail compound perimeter fence (with South & West gate openings)
        val wallH = 1.05f
        mb.addBoxL(MatId.STONE_LIGHT, 0f, -0.15f, -15.8f, 39.6f, wallH, 0.52f, 0.60f, 0.61f, 0.54f) // North
        mb.addBoxL(MatId.STONE_LIGHT, 19.8f, -0.15f, 0f, 0.52f, wallH, 31.6f, 0.60f, 0.61f, 0.54f) // East
        mb.addBoxL(MatId.STONE_LIGHT, -11.0f, -0.15f, 15.8f, 17.6f, wallH, 0.52f, 0.60f, 0.61f, 0.54f) // South-W
        mb.addBoxL(MatId.STONE_LIGHT, 11.0f, -0.15f, 15.8f, 17.6f, wallH, 0.52f, 0.60f, 0.61f, 0.54f) // South-E
        mb.addBoxL(MatId.STONE_LIGHT, -19.8f, -0.15f, -9.2f, 0.52f, wallH, 13.2f, 0.60f, 0.61f, 0.54f) // West-N
        mb.addBoxL(MatId.STONE_LIGHT, -19.8f, -0.15f, 9.2f, 0.52f, wallH, 13.2f, 0.60f, 0.61f, 0.54f) // West-S
        // Timber top rails & corner lantern posts
        for ((cx, cz) in listOf(-19.8f to -15.8f, 19.8f to -15.8f, -19.8f to 15.8f, 19.8f to 15.8f)) {
            val pby = renderedTerrainY(ox + cx, oz + cz)
            mb.addBoxW(MatId.TIMBER_DARK, ox + cx, pby - 0.1f, oz + cz, 0.72f, 2.15f, 0.72f, 0.44f, 0.32f, 0.21f)
            mb.addBoxW(MatId.CANVAS_COLOR, ox + cx, pby + 2.02f, oz + cz, 0.36f, 0.40f, 0.36f, 1.0f, 0.84f, 0.48f)
            mb.addBoxW(MatId.ROOF_COPPER, ox + cx, pby + 2.40f, oz + cz, 0.52f, 0.18f, 0.52f, 0.26f, 0.54f, 0.46f)
        }
        mb.addMushroomGatePortal(0f, 15.8f, alongX = true)
        mb.addMushroomGatePortal(-19.8f, 0f, alongX = false)

        // =========================================================================
        // 2. NORTH-CENTER: 2-STORY HALF-TIMBERED SPORE-INOCULATION & DRYING BARN
        // =========================================================================
        val barnCx = -1.2f; val barnCz = -9.4f
        val barnW = 12.2f; val barnD = 7.8f
        val barnY = renderedTerrainY(ox + barnCx, oz + barnCz)
        val bWx = ox + barnCx; val bWz = oz + barnCz
        mb.addShadowQuad(barnCx, barnCz + 0.5f, barnW * 0.64f, barnD * 0.72f)

        // Stone cellar foundation (cool subterranean spore-culturing basement!)
        mb.addBoxW(MatId.STONE_LIGHT, bWx, barnY - 0.35f, bWz, barnW + 0.5f, 1.15f, barnD + 0.5f, 0.64f, 0.63f, 0.57f)
        // Ground-floor half-timbered plaster walls
        mb.addBoxW(MatId.WALL_CREAM, bWx, barnY + 0.78f, bWz, barnW, 3.15f, barnD, 0.88f, 0.83f, 0.72f)
        // Slightly overhanging 2nd-floor timbered drying loft
        mb.addBoxW(MatId.WALL_CREAM, bWx, barnY + 3.90f, bWz, barnW + 0.55f, 2.65f, barnD + 0.55f, 0.90f, 0.85f, 0.74f)
        // Half-timbered dark oak framing posts, horizontal belt courses & diagonal braces
        for (ix in 0..4) {
            val px = bWx - barnW * 0.49f + barnW * 0.98f * (ix.toFloat() / 4f)
            mb.addBoxW(MatId.TIMBER_DARK, px, barnY + 0.78f, bWz + barnD * 0.50f, 0.24f, 5.78f, 0.16f, 0.40f, 0.28f, 0.18f)
            mb.addBoxW(MatId.TIMBER_DARK, px, barnY + 0.78f, bWz - barnD * 0.50f, 0.24f, 5.78f, 0.16f, 0.40f, 0.28f, 0.18f)
        }
        mb.addBoxW(MatId.TIMBER_DARK, bWx, barnY + 3.82f, bWz, barnW + 0.72f, 0.28f, barnD + 0.72f, 0.40f, 0.28f, 0.18f)
        mb.addBoxW(MatId.TIMBER_DARK, bWx, barnY + 6.45f, bWz, barnW + 0.72f, 0.24f, barnD + 0.72f, 0.40f, 0.28f, 0.18f)

        // Warm arched doorway & glowing upper drying-loft windows
        mb.addBoxW(MatId.TIMBER_DARK, bWx, barnY + 0.82f, bWz + barnD * 0.51f, 1.85f, 2.35f, 0.18f, 0.38f, 0.25f, 0.15f)
        for (wxOff in floatArrayOf(-4.1f, -1.5f, 1.5f, 4.1f)) {
            mb.addBoxW(MatId.CANVAS_COLOR, bWx + wxOff, barnY + 4.65f, bWz + barnD * 0.54f, 1.05f, 1.25f, 0.14f, 1.0f, 0.86f, 0.55f)
            mb.addBoxW(MatId.TIMBER_DARK, bWx + wxOff, barnY + 4.55f, bWz + barnD * 0.56f, 1.22f, 0.12f, 0.18f, 0.38f, 0.26f, 0.17f)
        }
        // Iconic Carved Mushroom Guild Signboard above the main barn entrance!
        mb.addBoxW(MatId.TIMBER_DARK, bWx, barnY + 3.92f, bWz + barnD * 0.56f, 2.15f, 0.92f, 0.16f, 0.48f, 0.34f, 0.20f)
        mb.addSculptedMushroomW(bWx, barnY + 4.02f, bWz + barnD * 0.66f, 0.15f, 0.30f, 0.42f, 0.28f, 0.78f, 0.42f, 0.18f, segs = 7)

        // Steep Mossy Slate Gable Roof + Louvered Ridge Humidity-Ventilation Cupola + Brick Drying Chimney
        mb.addGableRoofW(
            MatId.ROOF_SLATE, bWx, barnY + 6.55f, bWz,
            barnW + 1.65f, barnD + 1.55f, 3.25f, ridgeAlongX = true,
            sr = 0.34f, sg = 0.42f, sb = 0.40f
        )
        // Central louvered cupola lantern with verdigris copper pyramid roof
        mb.addBoxW(MatId.TIMBER_DARK, bWx, barnY + 9.55f, bWz, 2.15f, 1.35f, 1.95f, 0.44f, 0.32f, 0.20f)
        mb.addBoxW(MatId.CANVAS_COLOR, bWx, barnY + 9.85f, bWz, 1.85f, 0.72f, 2.02f, 0.96f, 0.82f, 0.50f)
        mb.addCylinderW(MatId.ROOF_COPPER, bWx, barnY + 10.90f, bWz, 1.52f, 0.08f, 1.25f, 4, 0.26f, 0.56f, 0.48f, capTop = false)
        // Warm brick drying-stove chimney on east slope
        mb.addBoxW(MatId.CHIMNEY_BRICK, bWx + 4.3f, barnY + 7.2f, bWz - 1.6f, 1.15f, 3.65f, 1.15f, 0.74f, 0.42f, 0.32f)
        mb.addBoxW(MatId.STONE_LIGHT, bWx + 4.3f, barnY + 10.82f, bWz - 1.6f, 1.38f, 0.22f, 1.38f, 0.66f, 0.65f, 0.60f)

        // Shaded South Sorting Veranda with timber posts, lean-to roof & harvest sorting tables!
        val verZ0 = barnCz + barnD * 0.5f
        val verZ1 = verZ0 + 3.2f
        for (px in floatArrayOf(-5.6f, -2.0f, 2.0f, 5.6f)) {
            mb.addBoxW(MatId.TIMBER_DARK, bWx + px, barnY + 0.12f, oz + verZ1, 0.22f, 2.95f, 0.22f, 0.42f, 0.30f, 0.19f)
        }
        mb.addQuadW(
            MatId.ROOF_THATCH,
            bWx - 6.3f, barnY + 3.85f, oz + verZ0,
            bWx - 6.3f, barnY + 2.95f, oz + verZ1 + 0.45f,
            bWx + 6.3f, barnY + 2.95f, oz + verZ1 + 0.45f,
            bWx + 6.3f, barnY + 3.85f, oz + verZ0,
            0f, 0f, 4.2f, 1.4f, 0.66f, 0.58f, 0.42f
        )
        // Sorting benches + 6 heaped mushroom baskets along the veranda!
        mb.addBoxW(MatId.TIMBER_DARK, bWx - 3.6f, barnY + 0.72f, oz + verZ0 + 1.4f, 3.2f, 0.14f, 1.05f, 0.56f, 0.42f, 0.26f)
        mb.addBoxW(MatId.TIMBER_DARK, bWx + 3.6f, barnY + 0.72f, oz + verZ0 + 1.4f, 3.2f, 0.14f, 1.05f, 0.56f, 0.42f, 0.26f)
        for (k in 0 until 3) {
            mb.addMushroomBasketW(bWx - 4.5f + k * 0.92f, barnY + 0.86f, oz + verZ0 + 1.4f, 0.34f, k)
            mb.addMushroomBasketW(bWx + 2.7f + k * 0.92f, barnY + 0.86f, oz + verZ0 + 1.4f, 0.34f, k + 1)
        }

        // =========================================================================
        // 3. EAST WING: TWIN SHADED TIMBER & REED-THATCH MUSHROOM CULTIVATION HOUSES
        // =========================================================================
        mb.addCultivationShed(cx = 11.4f, cz = -7.6f, lenX = 11.6f, spanZ = 6.2f, seed = 0)
        mb.addCultivationShed(cx = 11.4f, cz = 4.6f, lenX = 11.6f, spanZ = 6.2f, seed = 2)

        // =========================================================================
        // 4. WEST WING: SHADED OAK-LOG SHIITAKE CULTIVATION YARD + LOG-SOAKING TROUGH
        // =========================================================================
        // Slatted timber overhead pergola providing dappled forest shade over the Shiitake oak logs!
        val pergX0 = -17.8f; val pergX1 = -8.2f
        val pergZ0 = -13.6f; val pergZ1 = -2.4f
        val pergY = renderedTerrainY(ox - 13.0f, oz - 8.0f)
        for (px in floatArrayOf(pergX0, -13.0f, pergX1)) {
            for (pz in floatArrayOf(pergZ0, -8.0f, pergZ1)) {
                val py = renderedTerrainY(ox + px, oz + pz)
                mb.addBoxW(MatId.TIMBER_DARK, ox + px, py - 0.1f, oz + pz, 0.24f, 3.25f, 0.24f, 0.42f, 0.30f, 0.20f)
            }
        }
        // Main longitudinal & slatted shade rafters
        for (pz in floatArrayOf(pergZ0, -8.0f, pergZ1)) {
            mb.addBoxW(MatId.TIMBER_DARK, ox - 13.0f, pergY + 3.08f, oz + pz, pergX1 - pergX0 + 0.5f, 0.18f, 0.20f, 0.44f, 0.32f, 0.20f)
        }
        for (s in 0..10) {
            val sx = pergX0 + (pergX1 - pergX0) * (s.toFloat() / 10f)
            mb.addBoxW(MatId.TIMBER_DARK, ox + sx, pergY + 3.24f, oz - 8.0f, 0.16f, 0.10f, pergZ1 - pergZ0 + 0.6f, 0.50f, 0.38f, 0.24f)
        }
        // 4 Authentic A-Frame Leaning Oak-Log Shiitake Rows under the shade pergola!
        mb.addOakLogShiitakeRow(cx = -13.0f, cz = -12.0f, lenX = 8.4f, rowSeed = 0)
        mb.addOakLogShiitakeRow(cx = -13.0f, cz = -9.3f, lenX = 8.4f, rowSeed = 1)
        mb.addOakLogShiitakeRow(cx = -13.0f, cz = -6.6f, lenX = 8.4f, rowSeed = 2)
        mb.addOakLogShiitakeRow(cx = -13.0f, cz = -3.9f, lenX = 8.4f, rowSeed = 3)

        // Sunken Stone-Rimmed Springwater Oak-Log Soaking Trough ("원목 침수 수조") with Live Animated Water!
        val poolX0 = -16.8f; val poolX1 = -10.2f
        val poolZ0 = 4.4f; val poolZ1 = 8.0f
        val poolCx = (poolX0 + poolX1) * 0.5f; val poolCz = (poolZ0 + poolZ1) * 0.5f
        val poolY = renderedTerrainY(ox + poolCx, oz + poolCz)
        val pW = poolX1 - poolX0; val pD = poolZ1 - poolZ0
        mb.addShadowQuad(poolCx, poolCz, pW * 0.56f, pD * 0.58f)
        // Mossy cut-stone trough floor & 4 thick stone walls
        mb.addBoxW(MatId.STONE_LIGHT, ox + poolCx, poolY - 0.10f, oz + poolCz, pW + 0.4f, 0.22f, pD + 0.4f, 0.42f, 0.44f, 0.40f)
        mb.addBoxW(MatId.STONE_LIGHT, ox + poolCx, poolY + 0.08f, oz + poolZ0, pW + 0.5f, 0.72f, 0.42f, 0.62f, 0.63f, 0.58f)
        mb.addBoxW(MatId.STONE_LIGHT, ox + poolCx, poolY + 0.08f, oz + poolZ1, pW + 0.5f, 0.72f, 0.42f, 0.62f, 0.63f, 0.58f)
        mb.addBoxW(MatId.STONE_LIGHT, ox + poolX0, poolY + 0.08f, oz + poolCz, 0.42f, 0.72f, pD + 0.1f, 0.62f, 0.63f, 0.58f)
        mb.addBoxW(MatId.STONE_LIGHT, ox + poolX1, poolY + 0.08f, oz + poolCz, 0.42f, 0.72f, pD + 0.1f, 0.62f, 0.63f, 0.58f)
        // Live animated crystal springwater (exact 5-float/vertex OCEAN_FS format!)
        mb.addWaterQuad(poolX0 + 0.22f, poolZ0 + 0.22f, poolX1 - 0.22f, poolZ1 - 0.22f, yOff = 0.62f, depth = 0.42f)
        // 3 Half-submerged oak logs soaking inside the water trough to stimulate Shiitake fruiting!
        for (sl in 0 until 3) {
            val lzOff = poolZ0 + 0.95f + sl * 0.85f
            mb.addBeamCylinderW(
                MatId.TIMBER_DARK,
                ox + poolX0 + 0.65f, poolY + 0.56f, oz + lzOff,
                ox + poolX1 - 0.75f, poolY + 0.58f, oz + lzOff + 0.12f,
                radius = 0.15f, segs = 6,
                sr = 0.36f, sg = 0.26f, sb = 0.18f
            )
        }
        // Wooden Hand-Pump Stand feeding fresh cold water into the soaking trough
        mb.addBoxW(MatId.TIMBER_DARK, ox + poolX0 - 0.42f, poolY, oz + poolCz, 0.38f, 1.55f, 0.38f, 0.46f, 0.34f, 0.22f)
        mb.addBoxW(MatId.ROOF_SLATE, ox + poolX0 - 0.12f, poolY + 1.05f, oz + poolCz, 0.68f, 0.12f, 0.12f, 0.32f, 0.34f, 0.36f)

        // =========================================================================
        // 5. SOUTH-WEST COMPOST & SAWDUST BAYS + SOUTH-EAST DRYING & MARKET YARD
        // =========================================================================
        // 2 Timber-walled Compost & Golden Oak-Sawdust Substrate Bays (supplied by the Sawmill!)
        val bayY = renderedTerrainY(ox - 13.4f, oz + 12.2f)
        mb.addBoxW(MatId.TIMBER_DARK, ox - 13.4f, bayY, oz + 10.6f, 6.4f, 0.95f, 0.24f, 0.48f, 0.36f, 0.23f)
        mb.addBoxW(MatId.TIMBER_DARK, ox - 16.5f, bayY, oz + 12.2f, 0.24f, 0.95f, 3.2f, 0.48f, 0.36f, 0.23f)
        mb.addBoxW(MatId.TIMBER_DARK, ox - 13.4f, bayY, oz + 12.2f, 0.22f, 0.95f, 3.2f, 0.48f, 0.36f, 0.23f)
        mb.addBoxW(MatId.TIMBER_DARK, ox - 10.3f, bayY, oz + 12.2f, 0.24f, 0.95f, 3.2f, 0.48f, 0.36f, 0.23f)
        // Bay 1: Dark moist mushroom compost mound; Bay 2: Fresh golden oak sawdust mound!
        mb.addEllipsoidW(MatId.STONE_LIGHT, ox - 15.0f, bayY + 0.25f, oz + 12.2f, 1.32f, 0.82f, 1.25f, 4, 7, 0.28f, 0.22f, 0.16f)
        mb.addEllipsoidW(MatId.ROOF_THATCH, ox - 11.8f, bayY + 0.28f, oz + 12.2f, 1.32f, 0.88f, 1.25f, 4, 7, 0.84f, 0.68f, 0.40f)

        // South-East Multi-Tier Sun-Drying Frames & Harvest Display Baskets
        mb.addSunDryingFrame(cx = 9.6f, cz = 11.8f, lenX = 6.2f, seed = 0)
        mb.addSunDryingFrame(cx = 15.6f, cz = 11.8f, lenX = 4.2f, seed = 2)

        // Central Courtyard Harvest Weighing Table & Overflowing Mushroom Baskets
        val tblX = -4.8f; val tblZ = 9.2f
        val tblY = renderedTerrainY(ox + tblX, oz + tblZ)
        mb.addShadowQuad(tblX, tblZ, 2.2f, 1.6f)
        mb.addBoxW(MatId.TIMBER_DARK, ox + tblX, tblY + 0.78f, oz + tblZ, 2.8f, 0.14f, 1.25f, 0.56f, 0.42f, 0.26f)
        for (px in floatArrayOf(-1.2f, 1.2f)) {
            for (pz in floatArrayOf(-0.48f, 0.48f)) {
                mb.addBoxW(MatId.TIMBER_DARK, ox + tblX + px, tblY, oz + tblZ + pz, 0.14f, 0.78f, 0.14f, 0.44f, 0.32f, 0.20f)
            }
        }
        mb.addMushroomBasketW(ox + tblX - 0.82f, tblY + 0.92f, oz + tblZ, 0.38f, 0)
        mb.addMushroomBasketW(ox + tblX + 0.05f, tblY + 0.92f, oz + tblZ, 0.38f, 1)
        mb.addMushroomBasketW(ox + tblX + 0.88f, tblY + 0.92f, oz + tblZ, 0.38f, 2)
        // Extra floor baskets beside table
        mb.addMushroomBasketW(ox + tblX - 1.65f, tblY, oz + tblZ + 0.55f, 0.44f, 3)
        mb.addMushroomBasketW(ox + tblX + 1.68f, tblY, oz + tblZ - 0.35f, 0.42f, 0)

        // 2-Wheeled Wooden Mushroom Harvest Handcart near the South Gate ready for market delivery!
        val cartX = 4.2f; val cartZ = 11.4f
        val cartY = renderedTerrainY(ox + cartX, oz + cartZ)
        mb.addShadowQuad(cartX, cartZ, 1.65f, 1.25f)
        mb.addBoxW(MatId.TIMBER_DARK, ox + cartX, cartY + 0.62f, oz + cartZ, 2.15f, 0.66f, 1.28f, 0.54f, 0.38f, 0.24f)
        for (sideZ in floatArrayOf(-0.74f, 0.74f)) {
            mb.addCylinderW(MatId.TIMBER_DARK, ox + cartX, cartY + 0.55f, oz + cartZ + sideZ, 0.55f, 0.55f, 0.14f, 10, 0.36f, 0.26f, 0.17f)
        }
        // Pull shafts facing South Gate
        mb.addBoxW(MatId.TIMBER_DARK, ox + cartX - 1.45f, cartY + 0.72f, oz + cartZ - 0.36f, 1.15f, 0.10f, 0.10f, 0.48f, 0.34f, 0.22f)
        mb.addBoxW(MatId.TIMBER_DARK, ox + cartX - 1.45f, cartY + 0.72f, oz + cartZ + 0.36f, 1.15f, 0.10f, 0.10f, 0.48f, 0.34f, 0.22f)
        // 3 Baskets of assorted forest mushrooms loaded in the handcart!
        mb.addMushroomBasketW(ox + cartX - 0.58f, cartY + 1.15f, oz + cartZ, 0.38f, 0)
        mb.addMushroomBasketW(ox + cartX + 0.12f, cartY + 1.15f, oz + cartZ + 0.15f, 0.38f, 2)
        mb.addMushroomBasketW(ox + cartX + 0.68f, cartY + 1.15f, oz + cartZ - 0.14f, 0.36f, 3)

        // =========================================================================
        // 6. LUSH SHADY WOODLAND OAK TREES FRAMING THE MUSHROOM CULTIVATION ESTATE
        // =========================================================================
        mb.addWoodlandOakTree(cx = -17.6f, cz = -13.8f, scale = 1.18f, seed = 0)
        mb.addWoodlandOakTree(cx = 17.6f, cz = -13.6f, scale = 1.12f, seed = 1)
        mb.addWoodlandOakTree(cx = -17.8f, cz = 13.8f, scale = 1.05f, seed = 2)
        mb.addWoodlandOakTree(cx = 17.8f, cz = 14.0f, scale = 1.10f, seed = 3)
        mb.addWoodlandOakTree(cx = -7.6f, cz = -13.9f, scale = 0.96f, seed = 4)

        return mb.build()
    }

    // =========================================================================
    // ARTICULATED MUSHROOM FARM WORKERS (1.74m Log Tenders, Harvesters & Porters)
    // =========================================================================
    private class WorkerVertBuf(private val defaultBone: Int = -1) {
        var data = FloatArray(2048 * VERTEX_FLOATS)
        var size = 0
        fun ensure(addFloats: Int) {
            val need = size + addFloats
            if (need > data.size) data = data.copyOf(max(data.size * 2, need))
        }
        fun pushTri(
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            x2: Float, y2: Float, z2: Float,
            sr: Float, sg: Float, sb: Float,
            bone: Int = -1
        ) {
            val ux = x1 - x0; val uy = y1 - y0; val uz = z1 - z0
            val vx = x2 - x0; val vy = y2 - y0; val vz = z2 - z0
            var nx = uy * vz - uz * vy
            var ny = uz * vx - ux * vz
            var nz = ux * vy - uy * vx
            val len = sqrt(nx * nx + ny * ny + nz * nz)
            if (len > 1e-6f) { nx /= len; ny /= len; nz /= len } else { nx = 0f; ny = 1f; nz = 0f }
            val lr = lin(sr); val lg = lin(sg); val lb = lin(sb)
            val b = if (bone >= 0) bone else if (defaultBone >= 0) defaultBone else 1
            val bv = 0.5f + b * 10f
            ensure(3 * VERTEX_FLOATS)
            fun v(px: Float, py: Float, pz: Float, u: Float) {
                data[size++] = px; data[size++] = py; data[size++] = pz
                data[size++] = nx; data[size++] = ny; data[size++] = nz
                data[size++] = u; data[size++] = bv
                data[size++] = lr; data[size++] = lg; data[size++] = lb
            }
            v(x0, y0, z0, 0f); v(x1, y1, z1, 1f); v(x2, y2, z2, 0.5f)
        }
        fun addBox(cx: Float, y0: Float, cz: Float, w: Float, h: Float, d: Float, sr: Float, sg: Float, sb: Float, bone: Int = -1) {
            val x0 = cx - w * 0.5f; val x1 = cx + w * 0.5f
            val y1 = y0 + h
            val z0 = cz - d * 0.5f; val z1 = cz + d * 0.5f
            val b = when {
                bone >= 0 -> bone
                defaultBone >= 0 -> defaultBone
                y1 <= 0.86f && kotlin.math.abs(cx) in 0.055f..0.16f && (x0 * x1 > 0f) && kotlin.math.abs(cz) <= 0.12f -> 0
                cx >= 0.17f && y0 >= 0.80f && y1 <= 1.46f && kotlin.math.abs(cz) <= 0.22f -> 2
                cx <= -0.17f && y0 >= 0.80f && y1 <= 1.46f && kotlin.math.abs(cz) <= 0.22f -> 3
                else -> 1
            }
            fun q(ax: Float, ay: Float, az: Float, bx: Float, by: Float, bz: Float, dx: Float, dy: Float, dz: Float, ex: Float, ey: Float, ez: Float, m: Float) {
                pushTri(ax, ay, az, bx, by, bz, dx, dy, dz, sr * m, sg * m, sb * m, b)
                pushTri(ax, ay, az, dx, dy, dz, ex, ey, ez, sr * m, sg * m, sb * m, b)
            }
            q(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 1.00f)
            q(x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 0.90f)
            q(x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, 0.95f)
            q(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, 0.88f)
            q(x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, 1.05f)
        }
        fun toArray(): FloatArray = data.copyOf(size)
    }

    fun buildMushroomWorkerUnitMesh(): MushroomWorkerUnitMesh {
        val body = WorkerVertBuf()
        val coat = WorkerVertBuf()
        val metal = WorkerVertBuf(defaultBone = 4)

        // Muddy leather boots & forest trousers
        body.addBox(-0.11f, 0.00f, 0.0f, 0.13f, 0.22f, 0.21f, 0.28f, 0.20f, 0.14f)
        body.addBox(0.11f, 0.00f, 0.0f, 0.13f, 0.22f, 0.21f, 0.28f, 0.20f, 0.14f)
        body.addBox(-0.11f, 0.22f, 0.0f, 0.14f, 0.56f, 0.16f, 0.34f, 0.30f, 0.22f)
        body.addBox(0.11f, 0.22f, 0.0f, 0.14f, 0.56f, 0.16f, 0.34f, 0.30f, 0.22f)
        // Warm skin neck, head & hands
        body.addBox(0.0f, 1.36f, 0.0f, 0.11f, 0.09f, 0.11f, 0.92f, 0.74f, 0.60f)
        body.addBox(0.0f, 1.44f, 0.0f, 0.23f, 0.25f, 0.23f, 0.94f, 0.76f, 0.62f)
        // Wide-brimmed woven woodland sun/forager straw hat!
        body.addBox(0.0f, 1.65f, 0.0f, 0.46f, 0.05f, 0.46f, 0.80f, 0.66f, 0.38f)
        body.addBox(0.0f, 1.70f, 0.0f, 0.26f, 0.12f, 0.26f, 0.74f, 0.58f, 0.32f)
        // Forearms & hands holding a woven wicker mushroom harvest basket in front!
        body.addBox(-0.22f, 0.88f, 0.14f, 0.10f, 0.10f, 0.26f, 0.92f, 0.74f, 0.60f)
        body.addBox(0.22f, 0.88f, 0.14f, 0.10f, 0.10f, 0.26f, 0.92f, 0.74f, 0.60f)

        // Neutral white coat/tunic tinted dynamically per worker (forest green, ochre, russet, linen)
        coat.addBox(0.0f, 0.76f, 0.0f, 0.40f, 0.60f, 0.26f, 1.0f, 1.0f, 1.0f)
        coat.addBox(-0.25f, 0.94f, 0.02f, 0.12f, 0.38f, 0.14f, 0.94f, 0.94f, 0.94f)
        coat.addBox(0.25f, 0.94f, 0.02f, 0.12f, 0.38f, 0.14f, 0.94f, 0.94f, 0.94f)

        // Woven harvest basket held by farmer + heaped porcini/button mushrooms inside!
        metal.addBox(0.0f, 0.84f, 0.34f, 0.38f, 0.24f, 0.28f, 0.76f, 0.58f, 0.34f)
        metal.addBox(-0.08f, 1.06f, 0.34f, 0.14f, 0.11f, 0.14f, 0.62f, 0.36f, 0.18f)
        metal.addBox(0.08f, 1.06f, 0.36f, 0.13f, 0.10f, 0.13f, 0.94f, 0.90f, 0.82f)

        return MushroomWorkerUnitMesh(body.toArray(), coat.toArray(), metal.toArray())
    }

    fun buildMushroomWorkerActors(): List<MushroomWorkerActor> = listOf(
        // 3 Oak-Log Shiitake Tenders & Soaking-Trough Attendants (West Wing)
        MushroomWorkerActor(MushroomWorkerRole.LOG_TENDER, -13.6f, -10.6f, 0.0f, 0.34f, 0.54f, 0.30f, 0.2f, 0),
        MushroomWorkerActor(MushroomWorkerRole.LOG_TENDER, -11.4f, -5.2f, PI.toFloat(), 0.58f, 0.44f, 0.26f, 1.5f, 0),
        MushroomWorkerActor(MushroomWorkerRole.LOG_TENDER, -13.4f, 3.3f, 0.0f, 0.30f, 0.48f, 0.50f, 2.7f, 0),
        // 3 Shaded Cultivation Shed Harvesters & Barn Veranda Sorters (East & North)
        MushroomWorkerActor(MushroomWorkerRole.SHED_HARVESTER, 4.4f, -7.6f, (PI * 0.5).toFloat(), 0.72f, 0.48f, 0.28f, 0.8f, 0),
        MushroomWorkerActor(MushroomWorkerRole.SHED_HARVESTER, 4.4f, 4.6f, (PI * 0.5).toFloat(), 0.40f, 0.58f, 0.36f, 2.1f, 0),
        MushroomWorkerActor(MushroomWorkerRole.SHED_HARVESTER, -1.2f, -3.1f, PI.toFloat(), 0.78f, 0.64f, 0.34f, 3.4f, 0),
        // 2 Basket Porters carrying fresh mushrooms between Log Yard, Sheds, Drying Frames & Handcart!
        MushroomWorkerActor(MushroomWorkerRole.BASKET_PORTER, 0.0f, 2.0f, 0f, 0.64f, 0.38f, 0.26f, 0.0f, 0),
        MushroomWorkerActor(MushroomWorkerRole.BASKET_PORTER, -5.0f, 8.0f, 0f, 0.44f, 0.54f, 0.32f, 2.6f, 1)
    )
}
