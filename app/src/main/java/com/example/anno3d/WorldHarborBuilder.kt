package com.example.anno3d

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class WorldHarborData(
    val matChunks: List<WorldMatChunk>,
    val shadowVerts: FloatArray
)

data class HarborWorkerUnitMesh(
    val bodyVerts: FloatArray,
    val coatVerts: FloatArray,
    val metalVerts: FloatArray
)

enum class HarborWorkerRole {
    HARBOR_MASTER,
    DOCK_LOADER,
    CARGO_PORTER
}

data class HarborWorkerActor(
    val role: HarborWorkerRole,
    val localX: Float,
    val localZ: Float,
    val onPier: Boolean,
    val faceLocalYaw: Float,
    val shirtR: Float,
    val shirtG: Float,
    val shirtB: Float,
    val phaseOffset: Float,
    val loopIndex: Int
)

/**
 * Ultra-Detailed Anno 1800 Grand Riverfront Harbor & Trading Port ("아노 항구")
 * Anchored seamlessly along the western riverbank of the southbound eastern river (river_south_sea),
 * immediately east of the locked village & East Regional Town, right alongside the Imperial Shipyard.
 *
 * Features:
 * - Massive cut-granite seawall & cobblestone quay apron with moorings, gas lanterns, iron bollards,
 *   stone steps to pier level, and a smooth landward cobblestone approach ramp into the East Highway
 * - Iconic 2-Story Harbor Master's Customs House with arched stone arcade, verdigris copper hipped roof,
 *   gilded copper clock & harbor-bell cupola, and maritime banners
 * - Red-Brick Waterside Bonded Warehouse with upper hoist gable, suspended cargo crate & piled goods
 * - Tall Red-and-White Striped Stone Harbor Lighthouse on a projecting river bastion with glowing beacon
 * - 3 Heavy Timber River Piers / Jetties on cross-braced oak pilings extending deep into the river water
 * - 2 Pivoting Timber Harbor Cargo Cranes with A-frame booms, taut hoist cables & suspended cargo slings
 * - 2 Photorealistic Anno 1800 Sailing Merchant Ships (3-Masted Clipper & 2-Masted Cargo Brig) floating
 *   at exact river waterY alongside the piers with curved hulls, captain's cabins, masts, yards & billowing sails
 * - 8 Animated Harbor Crew (Harbor Master, Dock Loaders & Cargo Porters walking the quay & piers)
 */
object WorldHarborBuilder {

    private const val VERTEX_FLOATS = 11
    private const val TWO_PI = (PI * 2.0).toFloat()
    private const val MAX_VERTS_PER_CHUNK = 24000

    private fun lin(c: Float): Float = c.coerceIn(0f, 1f).pow(2.2f)

    internal fun localToWorldX(pose: WorldGeography.RiverfrontSitePose, lx: Float, lz: Float): Float {
        val ls = WorldGeography.OUTER_LANDMARK_SCALE
        return pose.centerX + (lx * pose.toWaterX + lz * pose.alongX) * ls
    }

    internal fun localToWorldZ(pose: WorldGeography.RiverfrontSitePose, lx: Float, lz: Float): Float {
        val ls = WorldGeography.OUTER_LANDMARK_SCALE
        return pose.centerZ + (lx * pose.toWaterZ + lz * pose.alongZ) * ls
    }

    internal fun localYawToWorldYaw(pose: WorldGeography.RiverfrontSitePose, localYaw: Float): Float {
        // World vector for local (sin(y), cos(y)) = sin(y) * toWater + cos(y) * along
        val dirX = sin(localYaw) * pose.toWaterX + cos(localYaw) * pose.alongX
        val dirZ = sin(localYaw) * pose.toWaterZ + cos(localYaw) * pose.alongZ
        return atan2(dirX.toDouble(), dirZ.toDouble()).toFloat()
    }

    private class HarborMeshBuilder(
        private val pose: WorldGeography.RiverfrontSitePose
    ) {
        private val ls = WorldGeography.OUTER_LANDMARK_SCALE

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

            fun pushV(px: Float, py: Float, pz: Float, nx: Float, ny: Float, nz: Float, u: Float, v: Float, lr: Float, lg: Float, lb: Float): Int {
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
        }

        private val buckets = LinkedHashMap<Long, Bucket>()
        private val completed = ArrayList<WorldMatChunk>()
        private var shadowVerts = FloatArray(2048)
        private var shadowSize = 0

        private fun wx(lx: Float, lz: Float): Float = pose.centerX + (lx * pose.toWaterX + lz * pose.alongX) * ls
        private fun wz(lx: Float, lz: Float): Float = pose.centerZ + (lx * pose.toWaterZ + lz * pose.alongZ) * ls

        private fun bucket(mat: MatId, custom: CustomWorldMat = CustomWorldMat.NONE): Bucket {
            val key = (mat.ordinal.toLong() shl 8) or custom.ordinal.toLong()
            val b = buckets.getOrPut(key) { Bucket(mat, custom) }
            if (b.vertCount > MAX_VERTS_PER_CHUNK) flush(b)
            return b
        }

        private fun flush(b: Bucket) {
            if (b.idxCount <= 0) return
            val cx = (b.minX + b.maxX) * 0.5f
            val cy = (b.minY + b.maxY) * 0.5f
            val cz = (b.minZ + b.maxZ) * 0.5f
            val hx = (b.maxX - b.minX) * 0.5f
            val hy = (b.maxY - b.minY) * 0.5f
            val hz = (b.maxZ - b.minZ) * 0.5f
            val rad = sqrt(hx * hx + hy * hy + hz * hz) + 1.5f
            completed.add(WorldMatChunk(b.mat, b.verts.copyOf(b.vertCount * VERTEX_FLOATS), b.indices.copyOf(b.idxCount), cx, cy, cz, rad, b.custom))
            b.vertCount = 0; b.idxCount = 0
            b.minX = Float.POSITIVE_INFINITY; b.maxX = Float.NEGATIVE_INFINITY
            b.minY = Float.POSITIVE_INFINITY; b.maxY = Float.NEGATIVE_INFINITY
            b.minZ = Float.POSITIVE_INFINITY; b.maxZ = Float.NEGATIVE_INFINITY
        }

        fun addQuad(
            mat: MatId,
            ax: Float, ay: Float, az: Float,
            bx: Float, by: Float, bz: Float,
            cx: Float, cy: Float, cz: Float,
            dx: Float, dy: Float, dz: Float,
            u0: Float, v0: Float, u1: Float, v1: Float,
            sr: Float = 1f, sg: Float = 1f, sb: Float = 1f,
            custom: CustomWorldMat = CustomWorldMat.NONE
        ) {
            val wax = wx(ax, az); val waz = wz(ax, az)
            val wbx = wx(bx, bz); val wbz = wz(bx, bz)
            val wcx = wx(cx, cz); val wcz = wz(cx, cz)
            val wdx = wx(dx, dz); val wdz = wz(dx, dz)
            val e1x = wbx - wax; val e1y = by - ay; val e1z = wbz - waz
            val e2x = wcx - wax; val e2y = cy - ay; val e2z = wcz - waz
            var nx = e1y * e2z - e1z * e2y
            var ny = e1z * e2x - e1x * e2z
            var nz = e1x * e2y - e1y * e2x
            val len = max(1e-5f, sqrt(nx * nx + ny * ny + nz * nz))
            nx /= len; ny /= len; nz /= len
            val lr = lin(sr); val lg = lin(sg); val lb = lin(sb)
            val b = bucket(mat, custom)
            b.ensure(4, 6)
            val i0 = b.pushV(wax, ay, waz, nx, ny, nz, u0, v0, lr, lg, lb)
            val i1 = b.pushV(wbx, by, wbz, nx, ny, nz, u1, v0, lr, lg, lb)
            val i2 = b.pushV(wcx, cy, wcz, nx, ny, nz, u1, v1, lr, lg, lb)
            val i3 = b.pushV(wdx, dy, wdz, nx, ny, nz, u0, v1, lr, lg, lb)
            b.pushTri(i0, i1, i2); b.pushTri(i0, i2, i3)
        }

        fun addTri(
            mat: MatId,
            ax: Float, ay: Float, az: Float,
            bx: Float, by: Float, bz: Float,
            cx: Float, cy: Float, cz: Float,
            au: Float, av: Float, bu: Float, bv: Float, cu: Float, cv: Float,
            sr: Float = 1f, sg: Float = 1f, sb: Float = 1f,
            custom: CustomWorldMat = CustomWorldMat.NONE
        ) {
            val wax = wx(ax, az); val waz = wz(ax, az)
            val wbx = wx(bx, bz); val wbz = wz(bx, bz)
            val wcx = wx(cx, cz); val wcz = wz(cx, cz)
            val e1x = wbx - wax; val e1y = by - ay; val e1z = wbz - waz
            val e2x = wcx - wax; val e2y = cy - ay; val e2z = wcz - waz
            var nx = e1y * e2z - e1z * e2y
            var ny = e1z * e2x - e1x * e2z
            var nz = e1x * e2y - e1y * e2x
            val len = max(1e-5f, sqrt(nx * nx + ny * ny + nz * nz))
            nx /= len; ny /= len; nz /= len
            val lr = lin(sr); val lg = lin(sg); val lb = lin(sb)
            val b = bucket(mat, custom)
            b.ensure(3, 3)
            val i0 = b.pushV(wax, ay, waz, nx, ny, nz, au, av, lr, lg, lb)
            val i1 = b.pushV(wbx, by, wbz, nx, ny, nz, bu, bv, lr, lg, lb)
            val i2 = b.pushV(wcx, cy, wcz, nx, ny, nz, cu, cv, lr, lg, lb)
            b.pushTri(i0, i1, i2)
        }

        /** Axis-aligned box in local (lx, worldY, lz) coordinates. */
        fun addBox(
            mat: MatId,
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            sr: Float = 1f, sg: Float = 1f, sb: Float = 1f,
            uTile: Float = 0.25f,
            custom: CustomWorldMat = CustomWorldMat.NONE
        ) {
            val dx = abs(x1 - x0) * ls; val dy = abs(y1 - y0); val dz = abs(z1 - z0) * ls
            val ux = max(0.35f, dx * uTile); val uy = max(0.35f, dy * uTile); val uz = max(0.35f, dz * uTile)
            addQuad(mat, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, 0f, 0f, ux, uz, sr, sg, sb, custom)
            addQuad(mat, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 0f, 0f, ux, uy, sr * 0.94f, sg * 0.94f, sb * 0.94f, custom)
            addQuad(mat, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 0f, 0f, ux, uy, sr * 0.88f, sg * 0.88f, sb * 0.88f, custom)
            addQuad(mat, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, 0f, 0f, uz, uy, sr * 0.91f, sg * 0.91f, sb * 0.91f, custom)
            addQuad(mat, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, 0f, 0f, uz, uy, sr * 0.86f, sg * 0.86f, sb * 0.86f, custom)
        }

        /** Rotated box around local center (cx, lz) by local angle rotY (in local X-Z plane). */
        fun addRotBox(
            mat: MatId,
            cx: Float, y0: Float, cz: Float,
            halfX: Float, y1: Float, halfZ: Float,
            rotY: Float,
            sr: Float = 1f, sg: Float = 1f, sb: Float = 1f,
            uTile: Float = 0.28f,
            custom: CustomWorldMat = CustomWorldMat.NONE
        ) {
            val c = cos(rotY); val s = sin(rotY)
            fun px(x: Float, z: Float) = cx + x * c + z * s
            fun pz(x: Float, z: Float) = cz - x * s + z * c
            val x00 = px(-halfX, -halfZ); val z00 = pz(-halfX, -halfZ)
            val x10 = px(halfX, -halfZ);  val z10 = pz(halfX, -halfZ)
            val x11 = px(halfX, halfZ);   val z11 = pz(halfX, halfZ)
            val x01 = px(-halfX, halfZ);  val z01 = pz(-halfX, halfZ)
            val ux = max(0.3f, halfX * 2f * ls * uTile)
            val uy = max(0.3f, abs(y1 - y0) * uTile)
            val uz = max(0.3f, halfZ * 2f * ls * uTile)
            addQuad(mat, x00, y1, z00, x01, y1, z01, x11, y1, z11, x10, y1, z10, 0f, 0f, ux, uz, sr, sg, sb, custom)
            addQuad(mat, x01, y0, z01, x11, y0, z11, x11, y1, z11, x01, y1, z01, 0f, 0f, ux, uy, sr * 0.94f, sg * 0.94f, sb * 0.94f, custom)
            addQuad(mat, x10, y0, z10, x00, y0, z00, x00, y1, z00, x10, y1, z10, 0f, 0f, ux, uy, sr * 0.88f, sg * 0.88f, sb * 0.88f, custom)
            addQuad(mat, x11, y0, z11, x10, y0, z10, x10, y1, z10, x11, y1, z11, 0f, 0f, uz, uy, sr * 0.91f, sg * 0.91f, sb * 0.91f, custom)
            addQuad(mat, x00, y0, z00, x01, y0, z01, x01, y1, z01, x00, y1, z00, 0f, 0f, uz, uy, sr * 0.86f, sg * 0.86f, sb * 0.86f, custom)
        }

        /** Vertical tapered cylinder in local (lx, worldY, lz). */
        fun addCylinder(
            mat: MatId,
            cx: Float, y0: Float, cz: Float,
            rBot: Float, rTop: Float, y1: Float,
            segs: Int = 10,
            sr: Float = 1f, sg: Float = 1f, sb: Float = 1f,
            capTop: Boolean = true,
            custom: CustomWorldMat = CustomWorldMat.NONE
        ) {
            for (i in 0 until segs) {
                val a0 = (i.toFloat() / segs) * TWO_PI
                val a1 = ((i + 1).toFloat() / segs) * TWO_PI
                val c0 = cos(a0); val s0 = sin(a0)
                val c1 = cos(a1); val s1 = sin(a1)
                val bx0 = cx + c0 * rBot; val bz0 = cz + s0 * rBot
                val bx1 = cx + c1 * rBot; val bz1 = cz + s1 * rBot
                val tx0 = cx + c0 * rTop; val tz0 = cz + s0 * rTop
                val tx1 = cx + c1 * rTop; val tz1 = cz + s1 * rTop
                val shade = 0.86f + 0.14f * (0.5f + 0.5f * c0)
                addQuad(mat, bx0, y0, bz0, bx1, y0, bz1, tx1, y1, tz1, tx0, y1, tz0, i.toFloat() / segs, 0f, (i + 1f) / segs, 1f, sr * shade, sg * shade, sb * shade, custom)
                if (capTop && rTop > 0.01f) {
                    addTri(mat, cx, y1, cz, tx0, y1, tz0, tx1, y1, tz1, 0.5f, 0.5f, 0f, 1f, 1f, 1f, sr, sg, sb, custom)
                }
            }
        }

        /** Thick 3D timber beam / spar / rope segment between two local-X/Z, world-Y endpoints. */
        fun addBeam(
            mat: MatId,
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            halfThick: Float,
            sr: Float = 1f, sg: Float = 1f, sb: Float = 1f
        ) {
            val dx = x1 - x0; val dy = y1 - y0; val dz = z1 - z0
            val len = max(1e-4f, sqrt(dx * dx + dy * dy + dz * dz))
            val ux = dx / len; val uy = dy / len; val uz = dz / len
            // Build two perpendicular basis vectors in local space
            var sx = -uz; var sy = 0f; var sz = ux
            val sLen = sqrt(sx * sx + sz * sz)
            if (sLen < 1e-3f) { sx = 1f; sy = 0f; sz = 0f } else { sx /= sLen; sz /= sLen }
            val tx = uy * sz - uz * sy
            val ty = uz * sx - ux * sz
            val tz = ux * sy - uy * sx
            val r = halfThick
            val ry = halfThick * ls
            fun v(px: Float, py: Float, pz: Float, a: Float, b: Float) = floatArrayOf(
                px + (sx * a + tx * b) * r,
                py + (sy * a + ty * b) * ry,
                pz + (sz * a + tz * b) * r
            )
            val a0 = v(x0, y0, z0, -1f, -1f); val a1 = v(x0, y0, z0, 1f, -1f)
            val a2 = v(x0, y0, z0, 1f, 1f);  val a3 = v(x0, y0, z0, -1f, 1f)
            val b0 = v(x1, y1, z1, -1f, -1f); val b1 = v(x1, y1, z1, 1f, -1f)
            val b2 = v(x1, y1, z1, 1f, 1f);  val b3 = v(x1, y1, z1, -1f, 1f)
            addQuad(mat, a0[0], a0[1], a0[2], a1[0], a1[1], a1[2], b1[0], b1[1], b1[2], b0[0], b0[1], b0[2], 0f, 0f, 1f, 1f, sr, sg, sb)
            addQuad(mat, a1[0], a1[1], a1[2], a2[0], a2[1], a2[2], b2[0], b2[1], b2[2], b1[0], b1[1], b1[2], 0f, 0f, 1f, 1f, sr * 0.92f, sg * 0.92f, sb * 0.92f)
            addQuad(mat, a2[0], a2[1], a2[2], a3[0], a3[1], a3[2], b3[0], b3[1], b3[2], b2[0], b2[1], b2[2], 0f, 0f, 1f, 1f, sr * 0.86f, sg * 0.86f, sb * 0.86f)
            addQuad(mat, a3[0], a3[1], a3[2], a0[0], a0[1], a0[2], b0[0], b0[1], b0[2], b3[0], b3[1], b3[2], 0f, 0f, 1f, 1f, sr * 0.90f, sg * 0.90f, sb * 0.90f)
        }

        fun addShadowQuad(cx: Float, y: Float, cz: Float, halfX: Float, halfZ: Float) {
            if (shadowSize + 30 > shadowVerts.size) {
                shadowVerts = shadowVerts.copyOf(shadowVerts.size * 2)
            }
            val x0 = wx(cx - halfX, cz - halfZ); val z0 = wz(cx - halfX, cz - halfZ)
            val x1 = wx(cx + halfX, cz - halfZ); val z1 = wz(cx + halfX, cz - halfZ)
            val x2 = wx(cx + halfX, cz + halfZ); val z2 = wz(cx + halfX, cz + halfZ)
            val x3 = wx(cx - halfX, cz + halfZ); val z3 = wz(cx - halfX, cz + halfZ)
            fun p(x: Float, z: Float, u: Float, v: Float) {
                shadowVerts[shadowSize++] = x; shadowVerts[shadowSize++] = y; shadowVerts[shadowSize++] = z
                shadowVerts[shadowSize++] = u; shadowVerts[shadowSize++] = v
            }
            p(x0, z0, -1f, -1f); p(x1, z1, 1f, -1f); p(x2, z2, 1f, 1f)
            p(x0, z0, -1f, -1f); p(x2, z2, 1f, 1f); p(x3, z3, -1f, 1f)
        }

        fun addCargoCrate(cx: Float, y0: Float, cz: Float, size: Float, rotY: Float = 0f, r: Float = 0.86f, g: Float = 0.72f, b: Float = 0.50f) {
            val h = size * ls
            addRotBox(MatId.TIMBER_BARN, cx, y0, cz, size * 0.5f, y0 + h, size * 0.5f, rotY, r, g, b, uTile = 0.55f)
            addRotBox(MatId.TIMBER_DARK, cx, y0 + h * 0.88f, cz, size * 0.52f, y0 + h * 1.02f, size * 0.52f, rotY, 0.56f, 0.42f, 0.28f)
        }

        fun addBarrel(cx: Float, y0: Float, cz: Float, rad: Float = 0.52f, height: Float = 1.25f) {
            val h = height * ls
            addCylinder(MatId.TIMBER_BARN, cx, y0, cz, rad * 0.90f, rad * 1.04f, y0 + h * 0.5f, 8, 0.74f, 0.54f, 0.34f, capTop = false)
            addCylinder(MatId.TIMBER_BARN, cx, y0 + h * 0.5f, cz, rad * 1.04f, rad * 0.90f, y0 + h, 8, 0.76f, 0.56f, 0.36f, capTop = true)
            // Iron barrel hoops
            addCylinder(MatId.TIMBER_DARK, cx, y0 + h * 0.22f, cz, rad * 1.02f, rad * 1.04f, y0 + h * 0.30f, 8, 0.24f, 0.24f, 0.26f, capTop = false)
            addCylinder(MatId.TIMBER_DARK, cx, y0 + h * 0.72f, cz, rad * 1.04f, rad * 1.02f, y0 + h * 0.80f, 8, 0.24f, 0.24f, 0.26f, capTop = false)
        }

        fun addHarborLanternPost(cx: Float, y0: Float, cz: Float) {
            val h = 4.6f * ls
            addCylinder(MatId.TIMBER_DARK, cx, y0, cz, 0.26f, 0.14f, y0 + h, 6, 0.22f, 0.24f, 0.26f)
            addBox(MatId.CANVAS_COLOR, cx - 0.28f, y0 + h, cz - 0.28f, cx + 0.28f, y0 + h + 0.72f * ls, cz + 0.28f, 1.0f, 0.90f, 0.56f)
            addCylinder(MatId.ROOF_COPPER, cx, y0 + h + 0.72f * ls, cz, 0.38f, 0.04f, y0 + h + 1.18f * ls, 6, 0.30f, 0.58f, 0.50f)
        }

        fun addMooringBollard(cx: Float, y0: Float, cz: Float) {
            addCylinder(MatId.TIMBER_DARK, cx, y0, cz, 0.38f, 0.34f, y0 + 0.95f * ls, 8, 0.24f, 0.24f, 0.26f)
            addCylinder(MatId.TIMBER_DARK, cx, y0 + 0.85f * ls, cz, 0.48f, 0.45f, y0 + 1.10f * ls, 8, 0.28f, 0.28f, 0.30f)
            // Coiled hemp hawser rope at bollard base
            addCylinder(MatId.CANVAS_COLOR, cx + 0.65f, y0, cz + 0.35f, 0.58f, 0.46f, y0 + 0.28f * ls, 8, 0.78f, 0.68f, 0.48f)
        }

        /** Classic 19th-century pivoting wooden Harbor Cargo Crane with A-frame housing, boom & hanging crate. */
        fun addHarborCargoCrane(cx: Float, y0: Float, cz: Float, boomAngle: Float) {
            val c = cos(boomAngle); val s = sin(boomAngle)
            // Octagonal stone turntable plinth + wooden treadwheel housing
            addCylinder(MatId.STONE_LIGHT, cx, y0, cz, 2.2f, 2.0f, y0 + 0.95f * ls, 8, 0.82f, 0.80f, 0.75f)
            addRotBox(MatId.TIMBER_BARN, cx, y0 + 0.95f * ls, cz, 1.75f, y0 + 4.4f * ls, 1.65f, boomAngle, 0.76f, 0.58f, 0.38f)
            addRotBox(MatId.ROOF_SLATE, cx, y0 + 4.35f * ls, cz, 2.05f, y0 + 5.2f * ls, 1.95f, boomAngle, 0.34f, 0.38f, 0.44f)
            // Towering projecting jib boom extending out toward the river
            val tipX = cx + c * 9.8f
            val tipZ = cz - s * 9.8f
            val tipY = y0 + 10.6f * ls
            val midX = cx + c * 4.8f
            val midZ = cz - s * 4.8f
            addBeam(MatId.TIMBER_DARK, cx, y0 + 2.2f * ls, cz, tipX, tipY, tipZ, 0.30f, 0.44f, 0.30f, 0.18f)
            addBeam(MatId.TIMBER_DARK, cx - c * 0.6f, y0 + 5.1f * ls, cz + s * 0.6f, tipX, tipY, tipZ, 0.18f, 0.36f, 0.26f, 0.16f)
            addBeam(MatId.TIMBER_DARK, cx + c * 1.1f, y0 + 1.2f * ls, cz - s * 1.1f, midX, y0 + 6.4f * ls, midZ, 0.22f, 0.42f, 0.28f, 0.16f)
            // Hanging hoist rope, iron hook & suspended wooden cargo crate
            val crateTopY = y0 + 4.5f * ls
            addBeam(MatId.CANVAS_COLOR, tipX, tipY, tipZ, tipX, crateTopY, tipZ, 0.08f, 0.82f, 0.74f, 0.54f)
            addCargoCrate(tipX, crateTopY - 1.55f * ls, tipZ, 1.55f, boomAngle + 0.3f, 0.88f, 0.72f, 0.46f)
            addShadowQuad(cx, y0 + 0.05f, cz, 2.6f, 2.6f)
        }

        /**
         * Photorealistic Anno 1800 Multi-Masted Sailing Merchant Ship floating at exact river waterY!
         * Ship local axis runs along [facingZ]: +1f = bow points downstream (+Z), -1f = bow points upstream (-Z).
         */
        fun addSailingMerchantShip(
            cx: Float, waterY: Float, cz: Float,
            length: Float, beam: Float,
            mastCount: Int,
            facingZ: Float,
            hullR: Float, hullG: Float, hullB: Float,
            bannerR: Float, bannerG: Float, bannerB: Float
        ) {
            val halfL = length * 0.5f
            val halfB = beam * 0.5f
            val keelY = waterY - 1.35f * ls
            val waterLineY = waterY + 0.15f * ls
            val deckY = waterY + 2.25f * ls
            val railY = deckY + 0.88f * ls

            // 1. Sculpted Tapered Multi-Station Curved Oak Hull (7 longitudinal stations from stern to sharp bow)
            val stations = floatArrayOf(-1.0f, -0.78f, -0.45f, 0.0f, 0.45f, 0.78f, 1.0f)
            val wFrac = floatArrayOf(0.56f, 0.86f, 1.00f, 1.00f, 0.94f, 0.62f, 0.06f)
            val sheerY = floatArrayOf(0.85f, 0.42f, 0.08f, 0.0f, 0.12f, 0.45f, 0.95f)

            for (i in 0 until stations.size - 1) {
                val z0 = cz + stations[i] * halfL * facingZ
                val z1 = cz + stations[i + 1] * halfL * facingZ
                val b0 = halfB * wFrac[i]
                val b1 = halfB * wFrac[i + 1]
                val k0 = b0 * 0.46f
                val k1 = b1 * 0.46f
                val dy0 = deckY + sheerY[i] * ls
                val dy1 = deckY + sheerY[i + 1] * ls
                val ry0 = dy0 + 0.85f * ls
                val ry1 = dy1 + 0.85f * ls

                // Lower copper-sheathed hull (keel to waterline)
                addQuad(MatId.TIMBER_DARK, cx - k0, keelY, z0, cx - k1, keelY, z1, cx - b1, waterLineY, z1, cx - b0, waterLineY, z0, 0f, 0f, 1f, 1f, 0.44f, 0.30f, 0.20f)
                addQuad(MatId.TIMBER_DARK, cx + k1, keelY, z1, cx + k0, keelY, z0, cx + b0, waterLineY, z0, cx + b1, waterLineY, z1, 0f, 0f, 1f, 1f, 0.44f, 0.30f, 0.20f)
                // Upper planked oak freeboard (waterline to gunwale)
                addQuad(MatId.TIMBER_BARN, cx - b0, waterLineY, z0, cx - b1, waterLineY, z1, cx - b1 * 1.04f, dy1, z1, cx - b0 * 1.04f, dy0, z0, 0f, 0f, 1.5f, 1f, hullR, hullG, hullB)
                addQuad(MatId.TIMBER_BARN, cx + b1, waterLineY, z1, cx + b0, waterLineY, z0, cx + b0 * 1.04f, dy0, z0, cx + b1 * 1.04f, dy1, z1, 0f, 0f, 1.5f, 1f, hullR, hullG, hullB)
                // White / Ochre gunwale trim stripe & bulwark rail
                addQuad(MatId.WALL_CREAM, cx - b0 * 1.04f, dy0, z0, cx - b1 * 1.04f, dy1, z1, cx - b1 * 1.02f, ry1, z1, cx - b0 * 1.02f, ry0, z0, 0f, 0f, 1f, 0.4f, 0.92f, 0.86f, 0.72f)
                addQuad(MatId.WALL_CREAM, cx + b1 * 1.04f, dy1, z1, cx + b0 * 1.04f, dy0, z0, cx + b0 * 1.02f, ry0, z0, cx + b1 * 1.02f, ry1, z1, 0f, 0f, 1f, 0.4f, 0.92f, 0.86f, 0.72f)
                // Planked wooden main deck
                addQuad(MatId.TIMBER_BARN, cx - b0, dy0, z0, cx - b1, dy1, z1, cx + b1, dy1, z1, cx + b0, dy0, z0, 0f, 0f, 1.5f, 1.5f, 0.82f, 0.68f, 0.48f)
            }
            // Transom stern wall + gilded stern windows
            val sternZ = cz - halfL * facingZ
            val sternB = halfB * 0.56f
            addBox(MatId.TIMBER_DARK, cx - sternB, waterLineY, sternZ - 0.35f, cx + sternB, deckY + 2.3f * ls, sternZ + 0.35f, 0.38f, 0.26f, 0.16f)
            // Elevated Quarterdeck Captain's Cabin at stern
            val cabZ0 = cz - halfL * 0.95f * facingZ
            val cabZ1 = cz - halfL * 0.56f * facingZ
            val cabMinZ = minOf(cabZ0, cabZ1); val cabMaxZ = maxOf(cabZ0, cabZ1)
            addBox(MatId.TIMBER_BARN, cx - halfB * 0.72f, deckY + 0.3f * ls, cabMinZ, cx + halfB * 0.72f, deckY + 2.45f * ls, cabMaxZ, 0.62f, 0.44f, 0.28f)
            addBox(MatId.CANVAS_COLOR, cx - halfB * 0.48f, deckY + 1.0f * ls, sternZ - 0.42f * facingZ, cx + halfB * 0.48f, deckY + 1.85f * ls, sternZ - 0.26f * facingZ, 1.0f, 0.88f, 0.54f)

            // 2. Projecting Wooden Bowsprit & Jib Boom
            val bowZ = cz + halfL * facingZ
            addBeam(MatId.TIMBER_DARK, cx, deckY + 0.75f * ls, bowZ - 1.2f * facingZ, cx, deckY + 3.1f * ls, bowZ + 4.8f * facingZ, 0.24f, 0.54f, 0.38f, 0.22f)

            // 3. Deck Cargo Hatches, Barrels & Crates
            addCargoCrate(cx - 0.8f, deckY + 0.08f, cz + 0.5f * facingZ, 1.25f, 0.15f)
            addCargoCrate(cx + 0.9f, deckY + 0.08f, cz - 0.8f * facingZ, 1.15f, -0.2f, 0.82f, 0.62f, 0.38f)
            addBarrel(cx + 0.85f, deckY + 0.08f, cz + 2.1f * facingZ, 0.46f, 1.1f)

            // 4. Tall Pine Masts, Crow's Nests, Cross-Yards, Billowing Cream Linen Sails & Masthead Pennants!
            val mastFracs = if (mastCount >= 3) floatArrayOf(-0.42f, 0.04f, 0.48f) else floatArrayOf(-0.22f, 0.36f)
            val mastHeights = if (mastCount >= 3) floatArrayOf(12.2f, 15.8f, 13.4f) else floatArrayOf(13.8f, 12.2f)
            for (m in mastFracs.indices) {
                val mz = cz + mastFracs[m] * halfL * facingZ
                val mH = mastHeights[m] * ls
                val mTopY = deckY + mH
                addCylinder(MatId.TIMBER_BARN, cx, deckY, mz, 0.34f, 0.16f, mTopY, 8, 0.76f, 0.58f, 0.36f)
                // Crow's Nest platform
                val nestY = deckY + mH * 0.66f
                addCylinder(MatId.TIMBER_DARK, cx, nestY, mz, 0.88f, 0.96f, nestY + 0.42f * ls, 8, 0.44f, 0.30f, 0.18f)
                // Standing rope stays to bow & stern
                addBeam(MatId.TIMBER_DARK, cx, mTopY - 0.4f * ls, mz, cx, deckY + 0.9f * ls, bowZ + 2.8f * facingZ, 0.06f, 0.34f, 0.28f, 0.20f)
                // Two tiers of wooden cross-yards + billowing furled/half-set cream canvas sails!
                val yardSpan1 = beam * 1.12f
                val yardSpan2 = beam * 0.82f
                val yLow = deckY + mH * 0.48f
                val yHigh = deckY + mH * 0.78f
                addBeam(MatId.TIMBER_DARK, cx - yardSpan1, yLow, mz, cx + yardSpan1, yLow, mz, 0.15f, 0.48f, 0.34f, 0.20f)
                addBeam(MatId.TIMBER_DARK, cx - yardSpan2, yHigh, mz, cx + yardSpan2, yHigh, mz, 0.12f, 0.48f, 0.34f, 0.20f)
                // Sculpted curved billowing main square sail (2 curved vertical bands bulging forward)
                val sailBot = deckY + mH * 0.24f
                val sailMidY = (yLow + sailBot) * 0.5f
                val bulge = 1.15f * facingZ
                addQuad(MatId.CANVAS_COLOR, cx - yardSpan1 * 0.92f, yLow, mz, cx + yardSpan1 * 0.92f, yLow, mz, cx + yardSpan1 * 0.88f, sailMidY, mz + bulge, cx - yardSpan1 * 0.88f, sailMidY, mz + bulge, 0f, 0f, 1f, 0.5f, 0.97f, 0.94f, 0.86f)
                addQuad(MatId.CANVAS_COLOR, cx - yardSpan1 * 0.88f, sailMidY, mz + bulge, cx + yardSpan1 * 0.88f, sailMidY, mz + bulge, cx + yardSpan1 * 0.82f, sailBot, mz + bulge * 0.35f, cx - yardSpan1 * 0.82f, sailBot, mz + bulge * 0.35f, 0f, 0.5f, 1f, 1f, 0.94f, 0.90f, 0.82f)
                // Upper topsail
                val topBot = yLow + 0.65f * ls
                val topMidY = (yHigh + topBot) * 0.5f
                addQuad(MatId.CANVAS_COLOR, cx - yardSpan2 * 0.92f, yHigh, mz, cx + yardSpan2 * 0.92f, yHigh, mz, cx + yardSpan2 * 0.96f, topMidY, mz + bulge * 0.78f, cx - yardSpan2 * 0.96f, topMidY, mz + bulge * 0.78f, 0f, 0f, 1f, 0.5f, 0.98f, 0.95f, 0.88f)
                addQuad(MatId.CANVAS_COLOR, cx - yardSpan2 * 0.96f, topMidY, mz + bulge * 0.78f, cx + yardSpan2 * 0.96f, topMidY, mz + bulge * 0.78f, cx + yardSpan1 * 0.74f, topBot, mz + bulge * 0.25f, cx - yardSpan1 * 0.74f, topBot, mz + bulge * 0.25f, 0f, 0.5f, 1f, 1f, 0.95f, 0.91f, 0.83f)
                // Masthead heraldic pennant flying downstream
                addTri(MatId.CANVAS_COLOR, cx, mTopY, mz, cx, mTopY - 0.65f * ls, mz, cx, mTopY - 0.28f * ls, mz + 2.8f, 0f, 0f, 0f, 1f, 1f, 0.5f, bannerR, bannerG, bannerB)
            }
            // Fore triangular jib sail from foremast to bowsprit
            val foreZ = cz + mastFracs.last() * halfL * facingZ
            addTri(MatId.CANVAS_COLOR, cx, deckY + mastHeights.last() * 0.72f * ls, foreZ, cx, deckY + 2.6f * ls, bowZ + 4.4f * facingZ, cx, deckY + 2.3f * ls, foreZ + 1.2f * facingZ, 0f, 0f, 1f, 1f, 0f, 1f, 0.97f, 0.93f, 0.85f)
            // Keep railing height ref used cleanly
            addBox(MatId.TIMBER_DARK, cx - 0.12f, railY - 0.2f * ls, bowZ - 0.3f, cx + 0.12f, railY + 0.45f * ls, bowZ + 0.3f, 0.42f, 0.28f, 0.16f)
        }

        fun build(): WorldHarborData {
            for (b in buckets.values) flush(b)
            return WorldHarborData(completed, shadowVerts.copyOf(shadowSize))
        }
    }

    fun buildHarbor(): WorldHarborData {
        val pose = WorldGeography.harborSite
        val ls = WorldGeography.OUTER_LANDMARK_SCALE
        val mb = HarborMeshBuilder(pose)

        val wy = pose.waterY
        val qy = pose.quayY
        val pierY = wy + 1.38f
        val bedFloorY = wy - 12.5f

        // =========================================================================
        // 1. GRAND CUT-GRANITE SEAWALL & COBBLESTONE HARBOR QUAY APRON (x: -36..0, z: -31..31)
        // =========================================================================
        mb.addBox(MatId.STONE_LIGHT, -36.5f, bedFloorY, -31.5f, 0.4f, qy, 31.5f, 0.78f, 0.76f, 0.71f, uTile = 0.14f)
        // Dressed pale sandstone coping ledge running along the entire waterfront seawall
        mb.addBox(MatId.STONE_LIGHT, -1.6f, qy - 0.08f, -31.8f, 0.85f, qy + 0.22f * ls, 31.8f, 0.92f, 0.89f, 0.83f, uTile = 0.22f)
        // Central cobblestone trading square highlight
        mb.addBox(MatId.STONE_LIGHT, -34.0f, qy - 0.04f, -29.0f, -2.0f, qy + 0.05f, 29.0f, 0.86f, 0.83f, 0.76f, uTile = 0.18f)

        // Smooth sloped landward cobblestone approach ramp blending quayY directly into dry terrain highway!
        val rEdgeX = -36.5f
        val rOuterX = -45.5f
        val rampSegs = 4
        for (k in 0 until rampSegs) {
            val zA = -9.5f + k * (19.0f / rampSegs)
            val zB = zA + (19.0f / rampSegs)
            val outYA = WorldGeography.renderedTerrainY(localToWorldX(pose, rOuterX, zA), localToWorldZ(pose, rOuterX, zA)) + 0.12f
            val outYB = WorldGeography.renderedTerrainY(localToWorldX(pose, rOuterX, zB), localToWorldZ(pose, rOuterX, zB)) + 0.12f
            mb.addQuad(MatId.STONE_LIGHT, rOuterX, outYA, zA, rOuterX, outYB, zB, rEdgeX, qy, zB, rEdgeX, qy, zA, 0f, 0f, 1.8f, 1.0f, 0.82f, 0.78f, 0.70f)
            // Side retaining curb wedges
            if (k == 0) mb.addQuad(MatId.STONE_LIGHT, rOuterX, outYA - 3.0f, zA, rEdgeX, qy - 3.0f, zA, rEdgeX, qy, zA, rOuterX, outYA, zA, 0f, 0f, 1.2f, 1f, 0.70f, 0.68f, 0.63f)
            if (k == rampSegs - 1) mb.addQuad(MatId.STONE_LIGHT, rEdgeX, qy - 3.0f, zB, rOuterX, outYB - 3.0f, zB, rOuterX, outYB, zB, rEdgeX, qy, zB, 0f, 0f, 1.2f, 1f, 0.70f, 0.68f, 0.63f)
        }
        // Grand Harbor Entry Stone Gate Piers framing the landward highway entrance
        for (sz in floatArrayOf(-9.8f, 9.8f)) {
            mb.addBox(MatId.STONE_LIGHT, -37.8f, qy - 2.0f, sz - 1.15f, -35.2f, qy + 4.4f * ls, sz + 1.15f, 0.90f, 0.87f, 0.80f)
            mb.addBox(MatId.ROOF_COPPER, -38.1f, qy + 4.4f * ls, sz - 1.35f, -34.9f, qy + 5.1f * ls, sz + 1.35f, 0.34f, 0.64f, 0.55f)
            mb.addHarborLanternPost(-36.5f, qy + 5.1f * ls, sz)
        }

        // Low stone quay balustrade along northern & southern dry edges + mooring bollards & gas lanterns along waterfront
        mb.addBox(MatId.STONE_LIGHT, -36.5f, qy, -31.6f, -35.2f, qy + 1.15f * ls, -10.8f, 0.84f, 0.81f, 0.75f)
        mb.addBox(MatId.STONE_LIGHT, -36.5f, qy, 10.8f, -35.2f, qy + 1.15f * ls, 31.6f, 0.84f, 0.81f, 0.75f)
        for (bz in floatArrayOf(-26f, -13f, -5f, 5f, 13f, 26f)) {
            mb.addMooringBollard(-1.2f, qy + 0.16f * ls, bz)
        }
        for (lz in floatArrayOf(-24f, -8f, 8f, 24f)) {
            mb.addHarborLanternPost(-3.2f, qy + 0.05f, lz)
        }

        // =========================================================================
        // 2. ICONIC 2-STORY HARBOR MASTER'S CUSTOMS HOUSE & COPPER CLOCK CUPOLA (x: -29..-14, z: -9..9)
        // =========================================================================
        val chX0 = -29.0f; val chX1 = -14.5f
        val chZ0 = -9.2f; val chZ1 = 9.2f
        val chH1 = 4.6f * ls; val chH2 = 8.8f * ls; val chRoofTop = 13.0f * ls
        // Rusticated stone plinth & 1st-floor customs arcade
        mb.addBox(MatId.STONE_LIGHT, chX0 - 0.5f, qy, chZ0 - 0.5f, chX1 + 0.5f, qy + 1.1f * ls, chZ1 + 0.5f, 0.88f, 0.86f, 0.80f)
        mb.addBox(MatId.STONE_LIGHT, chX0, qy + 1.1f * ls, chZ0, chX1, qy + chH1, chZ1, 0.92f, 0.90f, 0.84f)
        // 3 Arched waterfront shipping portals facing the river (+X)
        for (pz in floatArrayOf(-5.2f, 0f, 5.2f)) {
            mb.addBox(MatId.TIMBER_DARK, chX1 - 0.15f, qy + 1.1f * ls, pz - 1.45f, chX1 + 0.35f, qy + 3.9f * ls, pz + 1.45f, 0.30f, 0.22f, 0.16f)
            mb.addBox(MatId.STONE_LIGHT, chX1 - 0.05f, qy + 3.85f * ls, pz - 1.65f, chX1 + 0.45f, qy + 4.35f * ls, pz + 1.65f, 0.96f, 0.94f, 0.88f)
        }
        // 2nd Floor warm cream stucco & brick pilasters with warm golden paned windows
        mb.addBox(MatId.WALL_CREAM, chX0 + 0.15f, qy + chH1, chZ0 + 0.15f, chX1 - 0.15f, qy + chH2, chZ1 - 0.15f, 0.97f, 0.93f, 0.85f)
        mb.addBox(MatId.STONE_LIGHT, chX0 - 0.35f, qy + chH2 - 0.45f * ls, chZ0 - 0.35f, chX1 + 0.35f, qy + chH2 + 0.35f * ls, chZ1 + 0.35f, 0.94f, 0.92f, 0.86f)
        for (wz in floatArrayOf(-6.2f, -2.2f, 2.2f, 6.2f)) {
            mb.addBox(MatId.CANVAS_COLOR, chX1 - 0.22f, qy + chH1 + 1.15f * ls, wz - 0.78f, chX1 + 0.12f, qy + chH1 + 2.95f * ls, wz + 0.78f, 0.98f, 0.86f, 0.56f)
            mb.addBox(MatId.CANVAS_COLOR, chX0 - 0.12f, qy + chH1 + 1.15f * ls, wz - 0.78f, chX0 + 0.22f, qy + chH1 + 2.95f * ls, wz + 0.78f, 0.98f, 0.86f, 0.56f)
        }
        // Verdigris Copper Hipped Mansard Roof
        val rIn = 3.2f
        val rY0 = qy + chH2 + 0.25f * ls
        val rY1 = qy + chRoofTop
        mb.addQuad(MatId.ROOF_COPPER, chX0 - 0.6f, rY0, chZ0 - 0.6f, chX0 - 0.6f, rY0, chZ1 + 0.6f, chX0 + rIn, rY1, chZ1 - rIn, chX0 + rIn, rY1, chZ0 + rIn, 0f, 0f, 3f, 2f, 0.36f, 0.68f, 0.60f)
        mb.addQuad(MatId.ROOF_COPPER, chX1 + 0.6f, rY0, chZ1 + 0.6f, chX1 + 0.6f, rY0, chZ0 - 0.6f, chX1 - rIn, rY1, chZ0 + rIn, chX1 - rIn, rY1, chZ1 - rIn, 0f, 0f, 3f, 2f, 0.40f, 0.72f, 0.64f)
        mb.addQuad(MatId.ROOF_COPPER, chX0 - 0.6f, rY0, chZ1 + 0.6f, chX1 + 0.6f, rY0, chZ1 + 0.6f, chX1 - rIn, rY1, chZ1 - rIn, chX0 + rIn, rY1, chZ1 - rIn, 0f, 0f, 3f, 2f, 0.38f, 0.70f, 0.62f)
        mb.addQuad(MatId.ROOF_COPPER, chX1 + 0.6f, rY0, chZ0 - 0.6f, chX0 - 0.6f, rY0, chZ0 - 0.6f, chX0 + rIn, rY1, chZ0 + rIn, chX1 - rIn, rY1, chZ0 + rIn, 0f, 0f, 3f, 2f, 0.34f, 0.64f, 0.56f)
        mb.addQuad(MatId.ROOF_COPPER, chX0 + rIn, rY1, chZ0 + rIn, chX0 + rIn, rY1, chZ1 - rIn, chX1 - rIn, rY1, chZ1 - rIn, chX1 - rIn, rY1, chZ0 + rIn, 0f, 0f, 2f, 2f, 0.38f, 0.70f, 0.62f)
        // Central Harbor Bell & Clock Cupola Tower
        val cupX = (chX0 + chX1) * 0.5f
        mb.addBox(MatId.WALL_CREAM, cupX - 2.4f, rY1 - 0.3f * ls, -2.4f, cupX + 2.4f, rY1 + 3.4f * ls, 2.4f, 0.96f, 0.94f, 0.88f)
        // Glowing clock dials on East (river) and West (land) faces
        mb.addBox(MatId.CANVAS_COLOR, cupX + 2.38f, rY1 + 0.8f * ls, -1.15f, cupX + 2.55f, rY1 + 2.75f * ls, 1.15f, 0.98f, 0.95f, 0.84f)
        mb.addBox(MatId.CANVAS_COLOR, cupX - 2.55f, rY1 + 0.8f * ls, -1.15f, cupX - 2.38f, rY1 + 2.75f * ls, 1.15f, 0.98f, 0.95f, 0.84f)
        mb.addCylinder(MatId.ROOF_COPPER, cupX, rY1 + 3.4f * ls, 0f, 2.6f, 0.25f, rY1 + 6.8f * ls, 8, 0.36f, 0.68f, 0.60f)
        mb.addCylinder(MatId.CANVAS_COLOR, cupX, rY1 + 6.7f * ls, 0f, 0.14f, 0.05f, rY1 + 8.6f * ls, 6, 0.96f, 0.82f, 0.34f)
        // Navy & Gold Maritime Heraldic Banners hanging on front facade
        for (bz in floatArrayOf(-3.2f, 3.2f)) {
            mb.addBox(MatId.CANVAS_COLOR, chX1 + 0.08f, qy + chH1 + 0.35f * ls, bz - 0.55f, chX1 + 0.24f, qy + chH2 - 0.6f * ls, bz + 0.55f, 0.16f, 0.36f, 0.72f)
        }
        mb.addShadowQuad(cupX, qy + 0.06f, 0f, 8.6f, 10.6f)

        // =========================================================================
        // 3. WATERSIDE RED-BRICK BONDED WAREHOUSE (x: -29..-14, z: 14..28)
        // =========================================================================
        val whX0 = -29.0f; val whX1 = -14.5f
        val whZ0 = 14.5f; val whZ1 = 27.5f
        val whH = 7.4f * ls; val whPeak = 11.4f * ls
        val whMidZ = (whZ0 + whZ1) * 0.5f
        mb.addBox(MatId.WALL_BRICK, whX0, qy, whZ0, whX1, qy + whH, whZ1, 0.84f, 0.44f, 0.34f)
        mb.addBox(MatId.TIMBER_DARK, whX1 - 0.15f, qy, whMidZ - 2.3f, whX1 + 0.32f, qy + 3.8f * ls, whMidZ + 2.3f, 0.36f, 0.24f, 0.16f)
        // Pitched slate gable roof running parallel to X (gable facing river +X!)
        mb.addQuad(MatId.ROOF_SLATE, whX0 - 0.6f, qy + whH - 0.2f * ls, whZ0 - 0.6f, whX1 + 0.7f, qy + whH - 0.2f * ls, whZ0 - 0.6f, whX1 + 0.7f, qy + whPeak, whMidZ, whX0 - 0.6f, qy + whPeak, whMidZ, 0f, 0f, 3f, 2f, 0.36f, 0.40f, 0.46f)
        mb.addQuad(MatId.ROOF_SLATE, whX1 + 0.7f, qy + whH - 0.2f * ls, whZ1 + 0.6f, whX0 - 0.6f, qy + whH - 0.2f * ls, whZ1 + 0.6f, whX0 - 0.6f, qy + whPeak, whMidZ, whX1 + 0.7f, qy + whPeak, whMidZ, 0f, 0f, 3f, 2f, 0.32f, 0.36f, 0.42f)
        mb.addTri(MatId.WALL_BRICK, whX1, qy + whH, whZ0, whX1, qy + whH, whZ1, whX1, qy + whPeak, whMidZ, 0f, 0f, 2f, 0f, 1f, 1f, 0.84f, 0.44f, 0.34f)
        mb.addTri(MatId.WALL_BRICK, whX0, qy + whH, whZ1, whX0, qy + whH, whZ0, whX0, qy + whPeak, whMidZ, 0f, 0f, 2f, 0f, 1f, 1f, 0.78f, 0.40f, 0.30f)
        // Projecting river-facing hoist beam & suspended cargo crate
        mb.addBeam(MatId.TIMBER_DARK, whX1 - 0.5f, qy + whPeak - 1.1f * ls, whMidZ, whX1 + 3.2f, qy + whPeak - 1.1f * ls, whMidZ, 0.24f, 0.36f, 0.24f, 0.14f)
        mb.addBeam(MatId.CANVAS_COLOR, whX1 + 2.8f, qy + whPeak - 1.1f * ls, whMidZ, whX1 + 2.8f, qy + 4.4f * ls, whMidZ, 0.07f, 0.80f, 0.72f, 0.52f)
        mb.addCargoCrate(whX1 + 2.8f, qy + 3.0f * ls, whMidZ, 1.45f, 0.25f)
        mb.addShadowQuad((whX0 + whX1) * 0.5f, qy + 0.06f, whMidZ, 8.2f, 7.6f)

        // =========================================================================
        // 4. TALL RED-AND-WHITE STRIPED STONE HARBOR LIGHTHOUSE ON NORTHERN BASTION (x: +2.5, z: -24.5)
        // =========================================================================
        val lhX = 2.2f; val lhZ = -24.5f
        // Projecting octagonal stone breakwater bastion rising cleanly from deep riverbed
        mb.addCylinder(MatId.STONE_LIGHT, lhX, bedFloorY, lhZ, 6.8f, 6.2f, qy + 0.5f * ls, 8, 0.80f, 0.78f, 0.73f)
        mb.addCylinder(MatId.STONE_LIGHT, lhX, qy + 0.5f * ls, lhZ, 4.4f, 4.0f, qy + 2.8f * ls, 10, 0.88f, 0.86f, 0.80f)
        // 5 Alternating White & Crimson-Red Maritime Bands tapering gracefully upward
        val bandH = 3.2f * ls
        val bandColors = arrayOf(
            floatArrayOf(0.96f, 0.95f, 0.92f),
            floatArrayOf(0.84f, 0.18f, 0.18f),
            floatArrayOf(0.96f, 0.95f, 0.92f),
            floatArrayOf(0.84f, 0.18f, 0.18f),
            floatArrayOf(0.96f, 0.95f, 0.92f)
        )
        var curY = qy + 2.8f * ls
        for (bi in bandColors.indices) {
            val r0 = 3.7f - bi * 0.26f
            val r1 = 3.7f - (bi + 1) * 0.26f
            val col = bandColors[bi]
            mb.addCylinder(MatId.CANVAS_COLOR, lhX, curY, lhZ, r0, r1, curY + bandH, 10, col[0], col[1], col[2], capTop = (bi == bandColors.lastIndex))
            curY += bandH
        }
        // Stone observation gallery deck + glowing amber Fresnel beacon lantern room + copper dome!
        mb.addCylinder(MatId.STONE_LIGHT, lhX, curY - 0.1f * ls, lhZ, 2.95f, 3.15f, curY + 0.65f * ls, 10, 0.86f, 0.84f, 0.78f)
        mb.addCylinder(MatId.TIMBER_DARK, lhX, curY + 0.65f * ls, lhZ, 3.05f, 3.05f, curY + 1.45f * ls, 10, 0.22f, 0.24f, 0.28f, capTop = false)
        mb.addCylinder(MatId.CANVAS_COLOR, lhX, curY + 0.65f * ls, lhZ, 2.15f, 2.15f, curY + 3.45f * ls, 10, 1.0f, 0.92f, 0.55f)
        mb.addCylinder(MatId.ROOF_COPPER, lhX, curY + 3.45f * ls, lhZ, 2.55f, 0.20f, curY + 6.4f * ls, 10, 0.34f, 0.66f, 0.58f)
        mb.addCylinder(MatId.CANVAS_COLOR, lhX, curY + 6.3f * ls, lhZ, 0.12f, 0.04f, curY + 8.0f * ls, 6, 0.98f, 0.84f, 0.34f)
        // Lighthouse Keeper's Cottage right behind the lighthouse
        mb.addBox(MatId.WALL_CREAM, -18.5f, qy, -28.0f, -10.5f, qy + 4.4f * ls, -20.5f, 0.96f, 0.93f, 0.86f)
        mb.addQuad(MatId.ROOF_TERRACOTTA, -19.0f, qy + 4.3f * ls, -28.5f, -10.0f, qy + 4.3f * ls, -28.5f, -10.0f, qy + 7.2f * ls, -24.25f, -19.0f, qy + 7.2f * ls, -24.25f, 0f, 0f, 2f, 1.5f, 0.82f, 0.42f, 0.28f)
        mb.addQuad(MatId.ROOF_TERRACOTTA, -10.0f, qy + 4.3f * ls, -20.0f, -19.0f, qy + 4.3f * ls, -20.0f, -19.0f, qy + 7.2f * ls, -24.25f, -10.0f, qy + 7.2f * ls, -24.25f, 0f, 0f, 2f, 1.5f, 0.78f, 0.38f, 0.24f)

        // =========================================================================
        // 5. THREE HEAVY TIMBER RIVER PIERS / JETTIES PROJECTING DEEP OVER THE RIVER WATER!
        // =========================================================================
        val pierZs = floatArrayOf(-16.5f, 0.0f, 17.5f)
        val pierLengths = floatArrayOf(33.0f, 38.0f, 33.0f)
        val pierHalfWs = floatArrayOf(3.4f, 4.2f, 3.4f)
        for (pi in pierZs.indices) {
            val pz = pierZs[pi]
            val pLen = pierLengths[pi]
            val pHW = pierHalfWs[pi]
            // Stone stairway landing connecting high quayY down to pier deck level (pierY)
            val steps = 5
            for (st in 0 until steps) {
                val frac = (st + 1).toFloat() / steps
                val sy = qy - (qy - pierY) * frac
                val sx0 = -0.2f + st * 0.85f
                mb.addBox(MatId.STONE_LIGHT, sx0, bedFloorY, pz - pHW * 0.82f, sx0 + 0.95f, sy, pz + pHW * 0.82f, 0.84f, 0.81f, 0.76f)
            }
            // Heavy Planked Oak Pier Deck floating smoothly over the turquoise river
            mb.addBox(MatId.TIMBER_BARN, 3.6f, pierY - 0.55f * ls, pz - pHW, pLen, pierY, pz + pHW, 0.70f, 0.54f, 0.36f, uTile = 0.24f)
            // Side timber safety curbing rails
            mb.addBox(MatId.TIMBER_DARK, 3.6f, pierY, pz - pHW, pLen, pierY + 0.28f * ls, pz - pHW + 0.35f, 0.44f, 0.32f, 0.20f)
            mb.addBox(MatId.TIMBER_DARK, 3.6f, pierY, pz + pHW - 0.35f, pLen, pierY + 0.28f * ls, pz + pHW, 0.44f, 0.32f, 0.20f)
            // Oak timber pilings planted deep into the riverbed every 5.8m + cross braces
            var px = 5.5f
            while (px <= pLen - 0.8f) {
                for (side in floatArrayOf(-1f, 1f)) {
                    mb.addCylinder(MatId.TIMBER_DARK, px, bedFloorY, pz + side * (pHW - 0.45f), 0.46f, 0.42f, pierY + 0.85f * ls, 7, 0.38f, 0.28f, 0.18f)
                }
                mb.addBeam(MatId.TIMBER_DARK, px, pierY - 0.7f * ls, pz - pHW + 0.45f, px, wy - 0.3f * ls, pz + pHW - 0.45f, 0.18f, 0.40f, 0.30f, 0.20f)
                px += 5.8f
            }
            // Pier-head lantern & mooring bollard at the river tip
            mb.addHarborLanternPost(pLen - 1.2f, pierY, pz - pHW + 0.75f)
            mb.addMooringBollard(pLen - 2.2f, pierY, pz + pHW - 0.9f)
            // Cargo crates & barrels staged on the wooden pier ready for loading
            mb.addCargoCrate(11.5f, pierY, pz - pHW + 1.25f, 1.35f, 0.2f)
            mb.addBarrel(13.8f, pierY, pz - pHW + 1.15f, 0.48f, 1.15f)
            mb.addBarrel(14.9f, pierY, pz - pHW + 1.25f, 0.46f, 1.12f)
        }

        // =========================================================================
        // 6. TWO PIVOTING HARBOR CARGO CRANES & QUAYSIDE CARGO STACKS
        // =========================================================================
        mb.addHarborCargoCrane(-5.2f, qy + 0.05f, -9.8f, 0.18f)
        mb.addHarborCargoCrane(-5.2f, qy + 0.05f, 10.6f, -0.22f)

        // Rich cargo stacks of crates, wine barrels & white cotton bales along the harbor apron
        mb.addCargoCrate(-10.8f, qy + 0.05f, 16.5f, 1.85f, 0.12f, 0.88f, 0.70f, 0.44f)
        mb.addCargoCrate(-8.6f, qy + 0.05f, 18.2f, 1.65f, -0.28f, 0.80f, 0.62f, 0.40f)
        mb.addCargoCrate(-10.4f, qy + 0.05f + 1.85f * ls, 17.0f, 1.45f, 0.45f, 0.92f, 0.76f, 0.48f)
        mb.addBarrel(-8.2f, qy + 0.05f, 21.5f)
        mb.addBarrel(-9.4f, qy + 0.05f, 22.4f)
        mb.addBarrel(-7.2f, qy + 0.05f, 22.8f)
        // Canvas-covered spice & cotton cargo stacks north of Customs House
        mb.addBox(MatId.CANVAS_COLOR, -12.5f, qy + 0.05f, -17.5f, -8.2f, qy + 2.1f * ls, -13.5f, 0.94f, 0.90f, 0.80f)
        mb.addCargoCrate(-10.5f, qy + 0.05f, -12.2f, 1.55f, 0.35f)
        mb.addBarrel(-8.4f, qy + 0.05f, -12.4f)

        // =========================================================================
        // 7. TWO PHOTOREALISTIC ANNO 1800 SAILING MERCHANT SHIPS MOORED AT THE PIERS!
        // =========================================================================
        // Ship 1: Grand 3-Masted East Indiaman Clipper moored in the northern basin (between Pier 1 & Pier 2)
        mb.addSailingMerchantShip(
            cx = 20.5f, waterY = wy, cz = -8.4f,
            length = 26.0f, beam = 6.2f,
            mastCount = 3, facingZ = 1f,
            hullR = 0.48f, hullG = 0.31f, hullB = 0.19f,
            bannerR = 0.86f, bannerG = 0.18f, bannerB = 0.18f
        )
        // Ship 2: 2-Masted Royal Trading Brigantine moored in the southern basin (between Pier 2 & Pier 3)
        mb.addSailingMerchantShip(
            cx = 22.0f, waterY = wy, cz = 9.0f,
            length = 21.5f, beam = 5.5f,
            mastCount = 2, facingZ = -1f,
            hullR = 0.36f, hullG = 0.25f, hullB = 0.18f,
            bannerR = 0.18f, bannerG = 0.42f, bannerB = 0.78f
        )

        return mb.build()
    }

    // =========================================================================
    // ANIMATED HARBOR CREW (SAILORS, DOCKWORKERS & HARBOR MASTER)
    // =========================================================================
    private class AnimMesh {
        var verts = FloatArray(1024 * VERTEX_FLOATS)
        var size = 0

        private fun ensure(add: Int) {
            if (size + add > verts.size) {
                var n = verts.size * 2
                while (n < size + add) n *= 2
                verts = verts.copyOf(n)
            }
        }

        private fun pushV(x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float, bone: Int, lr: Float, lg: Float, lb: Float) {
            ensure(VERTEX_FLOATS)
            verts[size++] = x; verts[size++] = y; verts[size++] = z
            verts[size++] = nx; verts[size++] = ny; verts[size++] = nz
            verts[size++] = 0.5f; verts[size++] = 0.5f + bone * 10f
            verts[size++] = lr; verts[size++] = lg; verts[size++] = lb
        }

        fun quad(ax: Float, ay: Float, az: Float, bx: Float, by: Float, bz: Float, cx: Float, cy: Float, cz: Float, dx: Float, dy: Float, dz: Float, bone: Int, sr: Float, sg: Float, sb: Float) {
            val e1x = bx - ax; val e1y = by - ay; val e1z = bz - az
            val e2x = cx - ax; val e2y = cy - ay; val e2z = cz - az
            var nx = e1y * e2z - e1z * e2y; var ny = e1z * e2x - e1x * e2z; var nz = e1x * e2y - e1y * e2x
            val len = max(1e-5f, sqrt(nx * nx + ny * ny + nz * nz))
            nx /= len; ny /= len; nz /= len
            val lr = lin(sr); val lg = lin(sg); val lb = lin(sb)
            pushV(ax, ay, az, nx, ny, nz, bone, lr, lg, lb)
            pushV(bx, by, bz, nx, ny, nz, bone, lr, lg, lb)
            pushV(cx, cy, cz, nx, ny, nz, bone, lr, lg, lb)
            pushV(ax, ay, az, nx, ny, nz, bone, lr, lg, lb)
            pushV(cx, cy, cz, nx, ny, nz, bone, lr, lg, lb)
            pushV(dx, dy, dz, nx, ny, nz, bone, lr, lg, lb)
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

    fun buildHarborWorkerUnitMesh(): HarborWorkerUnitMesh {
        val body = AnimMesh()
        val coat = AnimMesh()
        val metal = AnimMesh()
        val skinR = 0.91f; val skinG = 0.74f; val skinB = 0.62f

        // Legs & heavy leather sea boots (Bone 0)
        for (side in floatArrayOf(-0.11f, 0.11f)) {
            body.box(side - 0.08f, 0.0f, -0.09f, side + 0.08f, 0.34f, 0.13f, 0, 0.18f, 0.14f, 0.12f)
            body.box(side - 0.085f, 0.32f, -0.085f, side + 0.085f, 0.88f, 0.085f, 0, 0.20f, 0.24f, 0.34f)
        }
        // Sailor Pea Coat / Dockworker Tunic (coatVerts — tinted per actor)
        coat.box(-0.22f, 0.84f, -0.14f, 0.22f, 1.44f, 0.15f, 1, 0.95f, 0.95f, 0.95f)
        // Brass belt buckle & leather sash
        body.box(-0.23f, 0.86f, -0.15f, 0.23f, 0.96f, 0.16f, 1, 0.24f, 0.16f, 0.11f)
        metal.box(-0.05f, 0.87f, 0.15f, 0.05f, 0.95f, 0.18f, 1, 0.92f, 0.78f, 0.32f)
        // Head & Classic Sailor / Captain Cap
        body.sphere(0f, 1.60f, 0.01f, 0.095f, 0.112f, 0.104f, 5, 8, 1, skinR, skinG, skinB)
        body.sphere(0f, 1.70f, 0.0f, 0.115f, 0.055f, 0.122f, 4, 8, 1, 0.14f, 0.20f, 0.34f)
        body.box(-0.09f, 1.67f, 0.06f, 0.09f, 1.695f, 0.16f, 1, 0.10f, 0.12f, 0.16f)
        // Left & Right Arms (Bones 2 & 3)
        coat.box(0.21f, 0.94f, -0.06f, 0.33f, 1.42f, 0.08f, 2, 0.94f, 0.94f, 0.94f)
        body.sphere(0.27f, 0.89f, 0.02f, 0.045f, 0.055f, 0.045f, 4, 6, 2, skinR, skinG, skinB)
        coat.box(-0.33f, 0.94f, -0.06f, -0.21f, 1.42f, 0.08f, 3, 0.94f, 0.94f, 0.94f)
        body.sphere(-0.27f, 0.89f, 0.02f, 0.045f, 0.055f, 0.045f, 4, 6, 3, skinR, skinG, skinB)
        // Coiled docking rope / iron cargo hook in right hand (Bone 3)
        metal.box(-0.30f, 0.72f, 0.02f, -0.24f, 0.88f, 0.14f, 3, 0.72f, 0.74f, 0.78f)

        return HarborWorkerUnitMesh(body.toArray(), coat.toArray(), metal.toArray())
    }

    fun buildHarborWorkerActors(): List<HarborWorkerActor> = listOf(
        // Harbor Master inspecting manifests right in front of the Customs House arcade
        HarborWorkerActor(HarborWorkerRole.HARBOR_MASTER, -11.8f, 0.0f, false, (PI * 0.5).toFloat(), 0.14f, 0.26f, 0.52f, 0.2f, 0),
        // Dock Loaders heaving crates near cranes, bonded warehouse & piers
        HarborWorkerActor(HarborWorkerRole.DOCK_LOADER, -8.5f, 15.8f, false, 0.6f, 0.78f, 0.44f, 0.24f, 0.9f, 0),
        HarborWorkerActor(HarborWorkerRole.DOCK_LOADER, -7.2f, -10.8f, false, 1.2f, 0.34f, 0.52f, 0.42f, 2.1f, 0),
        HarborWorkerActor(HarborWorkerRole.DOCK_LOADER, 13.0f, -16.2f, true, 0.1f, 0.82f, 0.68f, 0.36f, 1.4f, 0),
        HarborWorkerActor(HarborWorkerRole.DOCK_LOADER, 14.5f, 17.2f, true, -0.3f, 0.68f, 0.28f, 0.24f, 2.7f, 0),
        // Cargo Porters walking along the stone waterfront quay & out onto the central wooden pier!
        HarborWorkerActor(HarborWorkerRole.CARGO_PORTER, -6.5f, -4.0f, false, 0f, 0.26f, 0.44f, 0.68f, 0.0f, 0),
        HarborWorkerActor(HarborWorkerRole.CARGO_PORTER, -6.5f, 8.0f, false, 0f, 0.62f, 0.48f, 0.32f, 2.4f, 1),
        HarborWorkerActor(HarborWorkerRole.CARGO_PORTER, 16.0f, 0.0f, true, 0f, 0.86f, 0.84f, 0.78f, 1.1f, 2)
    )
}
