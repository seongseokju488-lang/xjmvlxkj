package com.example.anno3d

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class WorldShipyardData(
    val matChunks: List<WorldMatChunk>,
    val shadowVerts: FloatArray
)

data class ShipyardWorkerUnitMesh(
    val bodyVerts: FloatArray,
    val coatVerts: FloatArray,
    val metalVerts: FloatArray
)

enum class ShipyardWorkerRole {
    SHIPWRIGHT_HAMMER,
    PLANK_SAWYER,
    TIMBER_CARRIER
}

data class ShipyardWorkerActor(
    val role: ShipyardWorkerRole,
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
 * Ultra-Detailed Anno 1800 Imperial Sailing Shipyard & Slipway Dock ("아노 조선소")
 * Positioned immediately alongside the Grand Harbor along the western riverbank of the southbound
 * eastern river (river_south_sea), connected by a direct Waterfront Promenade and East Trade Highway.
 *
 * Features:
 * - Cut-granite shipyard seawall, dry timber-fabrication yard & smooth landward highway approach ramp
 * - Grand 2-Story Timber-Framed Shipbuilding Hall & Sail-Loft with soaring slate roof, skylight monitor,
 *   blacksmith anchor chimney, hanging drying sails & stacked masts
 * - Master Shipwright's Drafting Office & Rope-Walk Shed with taut hemp cable racks, iron anchors & tar cauldron
 * - 2 Massive Inclined Wooden Launch Slipways (선대) sloping smoothly from the dry stone quay right into
 *   the deep turquoise river water!
 * - Slipway 1 (Under-Construction 3-Masted Frigate Hull Skeleton): Curved oak keel, stempost, 14 exposed
 *   curved oak hull ribs (frames), half-completed lower hull planking, multi-tier wooden scaffolding on both
 *   sides, AND a towering overhead Timber Gantry Derrick Crane hoisting a curved hull rib mid-air!
 * - Slipway 2 (Near-Finished Merchant Brigantine Ready for Launch): Fully planked oak hull resting on launch
 *   cradle & wedges at the water's edge with freshly stepped raw-pine foremast & mainmast
 * - Fitting-Out Timber Pier + 3rd Floating Newly-Launched Caravel / Sloop & wooden work-raft in the river
 * - 9 Animated Master Shipwrights, Plank Sawyers & Timber Carriers actively building ships!
 */
object WorldShipyardBuilder {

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
        val dirX = sin(localYaw) * pose.toWaterX + cos(localYaw) * pose.alongX
        val dirZ = sin(localYaw) * pose.toWaterZ + cos(localYaw) * pose.alongZ
        return atan2(dirX.toDouble(), dirZ.toDouble()).toFloat()
    }

    private class ShipyardMeshBuilder(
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

        fun addCylinder(
            mat: MatId,
            cx: Float, y0: Float, cz: Float,
            rBot: Float, rTop: Float, y1: Float,
            segs: Int = 9,
            sr: Float = 1f, sg: Float = 1f, sb: Float = 1f,
            capTop: Boolean = true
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
                addQuad(mat, bx0, y0, bz0, bx1, y0, bz1, tx1, y1, tz1, tx0, y1, tz0, i.toFloat() / segs, 0f, (i + 1f) / segs, 1f, sr * shade, sg * shade, sb * shade)
                if (capTop && rTop > 0.01f) {
                    addTri(mat, cx, y1, cz, tx0, y1, tz0, tx1, y1, tz1, 0.5f, 0.5f, 0f, 1f, 1f, 1f, sr, sg, sb)
                }
            }
        }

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

        fun addTimberLogStack(cx: Float, y0: Float, cz: Float, len: Float, rows: Int) {
            val r = 0.42f
            for (row in 0 until rows) {
                val count = rows + 2 - row
                val ly = y0 + (r * 0.95f + row * r * 1.65f) * ls
                for (i in 0 until count) {
                    val lz = cz + (i - (count - 1) * 0.5f) * (r * 2.08f)
                    addBeam(MatId.TIMBER_BARN, cx - len * 0.5f, ly, lz, cx + len * 0.5f, ly, lz, r, 0.72f, 0.52f, 0.32f)
                }
            }
        }

        /** Massive cast-iron ship anchor resting on the shipyard quay. */
        fun addShipAnchor(cx: Float, y0: Float, cz: Float) {
            val y = y0 + 0.18f * ls
            addBeam(MatId.TIMBER_DARK, cx - 1.5f, y, cz, cx + 1.5f, y, cz, 0.16f, 0.22f, 0.24f, 0.27f)
            addBeam(MatId.TIMBER_DARK, cx - 1.3f, y, cz - 1.0f, cx - 1.3f, y, cz + 1.0f, 0.14f, 0.36f, 0.26f, 0.18f)
            addBeam(MatId.TIMBER_DARK, cx + 1.5f, y, cz, cx + 0.6f, y, cz - 1.25f, 0.16f, 0.22f, 0.24f, 0.27f)
            addBeam(MatId.TIMBER_DARK, cx + 1.5f, y, cz, cx + 0.6f, y, cz + 1.25f, 0.16f, 0.22f, 0.24f, 0.27f)
        }

        /**
         * Inclined Wooden Launch Slipway (선대) sloping smoothly from dry quay (x0, yStart)
         * straight down into the deep turquoise river water (x1, yEnd), supported on oak pilings!
         */
        fun addInclinedSlipway(
            x0: Float, yStart: Float,
            x1: Float, yEnd: Float,
            zCenter: Float, halfW: Float,
            bedFloorY: Float
        ) {
            val rampSpan = x1 - x0
            fun rampY(x: Float): Float {
                val u = ((x - x0) / rampSpan).coerceIn(0f, 1f)
                return yStart + (yEnd - yStart) * u
            }
            // Sloped twin greased oak launch ways + recessed center keel bed
            val segs = 10
            for (i in 0 until segs) {
                val xa = x0 + (i.toFloat() / segs) * rampSpan
                val xb = x0 + ((i + 1).toFloat() / segs) * rampSpan
                val ya = rampY(xa)
                val yb = rampY(xb)
                // Sloped timber slipway floor planks
                addQuad(MatId.TIMBER_BARN, xa, ya, zCenter - halfW, xa, ya, zCenter + halfW, xb, yb, zCenter + halfW, xb, yb, zCenter - halfW, 0f, 0f, 2f, 1.5f, 0.64f, 0.48f, 0.32f)
                // Side apron wall down to riverbed so slipway looks rock-solid from every angle
                addQuad(MatId.STONE_LIGHT, xa, bedFloorY, zCenter - halfW, xb, bedFloorY, zCenter - halfW, xb, yb, zCenter - halfW, xa, ya, zCenter - halfW, 0f, 0f, 1f, 2f, 0.70f, 0.68f, 0.64f)
                addQuad(MatId.STONE_LIGHT, xb, bedFloorY, zCenter + halfW, xa, bedFloorY, zCenter + halfW, xa, ya, zCenter + halfW, xb, yb, zCenter + halfW, 0f, 0f, 1f, 2f, 0.70f, 0.68f, 0.64f)
                // Raised timber keel blocks every segment along the center
                val xm = (xa + xb) * 0.5f
                val ym = rampY(xm)
                addBox(MatId.TIMBER_DARK, xm - 0.55f, ym - 0.1f, zCenter - 1.15f, xm + 0.55f, ym + 0.65f * ls, zCenter + 1.15f, 0.40f, 0.28f, 0.18f)
            }
            // Twin greased launch rails running the full length of the slipway
            for (side in floatArrayOf(-1f, 1f)) {
                val rz = zCenter + side * (halfW * 0.44f)
                addBeam(MatId.TIMBER_DARK, x0, yStart + 0.25f * ls, rz, x1, yEnd + 0.25f * ls, rz, 0.28f, 0.34f, 0.24f, 0.16f)
            }
            // Elevated timber shipwright catwalks flanking both sides of the slipway
            for (side in floatArrayOf(-1f, 1f)) {
                val czWalk = zCenter + side * (halfW + 1.85f)
                val catY = max(yStart - 0.25f, pose.waterY + 1.45f)
                addBox(MatId.TIMBER_BARN, x0, catY - 0.42f * ls, czWalk - 1.55f, x1 - 4.0f, catY, czWalk + 1.55f, 0.74f, 0.56f, 0.38f)
                var px = x0 + 2.5f
                while (px <= x1 - 4.5f) {
                    addCylinder(MatId.TIMBER_DARK, px, bedFloorY, czWalk + side * 1.1f, 0.38f, 0.34f, catY + 0.6f * ls, 6, 0.38f, 0.28f, 0.18f)
                    px += 6.0f
                }
            }
        }

        /**
         * SLIPWAY 1 HERO PIECE: Hyper-detailed Under-Construction 3-Masted Frigate / Galleon Hull Skeleton!
         * Shows curved oak keel, towering stempost & sternpost, 14 exposed curved oak hull ribs (frames),
         * half-completed lower dark-oak hull strakes, multi-level timber scaffolding on both sides, and an
         * overhead Timber Gantry Derrick Crane hoisting a curved hull rib into position!
         */
        fun addUnderConstructionShipSkeleton(
            xStart: Float, xEnd: Float,
            yStart: Float, yEnd: Float,
            zCenter: Float
        ) {
            val span = xEnd - xStart
            fun keelY(u: Float): Float = (yStart + (yEnd - yStart) * u) + 0.72f * ls

            // 1. Massive Oak Backbone Keel + Sweeping Curved Bow Stempost (toward river +X) & Sternpost (-X)
            val k0y = keelY(0.08f); val k1y = keelY(0.86f)
            addBeam(MatId.TIMBER_DARK, xStart + span * 0.08f, k0y, zCenter, xStart + span * 0.86f, k1y, zCenter, 0.42f, 0.42f, 0.28f, 0.16f)
            // Towering Sternpost (-X)
            addBeam(MatId.TIMBER_DARK, xStart + span * 0.08f, k0y, zCenter, xStart + span * 0.02f, k0y + 5.6f * ls, zCenter, 0.38f, 0.44f, 0.30f, 0.18f)
            // Sweeping Curved Bow Stempost (+X facing river!)
            addBeam(MatId.TIMBER_DARK, xStart + span * 0.86f, k1y, zCenter, xStart + span * 0.94f, k1y + 2.8f * ls, zCenter, 0.38f, 0.44f, 0.30f, 0.18f)
            addBeam(MatId.TIMBER_DARK, xStart + span * 0.94f, k1y + 2.8f * ls, zCenter, xStart + span * 0.99f, k1y + 6.2f * ls, zCenter, 0.34f, 0.44f, 0.30f, 0.18f)

            // 2. 14 Exposed Curved U-Shaped Oak Hull Ribs (Frames) + Lower Half-Planked Hull Strakes!
            val ribCount = 14
            val maxHalfBeam = 3.9f
            var prevX = 0f; var prevY = 0f; var prevB = 0f
            for (r in 0 until ribCount) {
                val frac = r.toFloat() / (ribCount - 1)
                val u = 0.12f + frac * 0.76f
                val rx = xStart + u * span
                val ky = keelY(u)
                val beamProfile = sin(frac * PI.toFloat()).pow(0.55f).coerceIn(0.32f, 1.0f)
                val hb = maxHalfBeam * beamProfile
                val ribH = (4.6f + 0.9f * (1f - beamProfile)) * ls

                // Curved rib on port (-Z) and starboard (+Z) sides (3 smooth timber arc segments each)
                for (side in floatArrayOf(-1f, 1f)) {
                    val z1 = zCenter + side * hb * 0.56f; val y1 = ky + ribH * 0.22f
                    val z2 = zCenter + side * hb * 0.98f; val y2 = ky + ribH * 0.62f
                    val z3 = zCenter + side * hb * 0.92f; val y3 = ky + ribH
                    addBeam(MatId.TIMBER_BARN, rx, ky, zCenter, rx, y1, z1, 0.20f, 0.78f, 0.58f, 0.36f)
                    addBeam(MatId.TIMBER_BARN, rx, y1, z1, rx, y2, z2, 0.20f, 0.82f, 0.62f, 0.38f)
                    addBeam(MatId.TIMBER_BARN, rx, y2, z2, rx, y3, z3, 0.18f, 0.84f, 0.64f, 0.40f)
                }
                // Cross-deck oak beam every second frame
                if (r % 2 == 0) {
                    addBeam(MatId.TIMBER_BARN, rx, ky + ribH * 0.74f, zCenter - hb * 0.92f, rx, ky + ribH * 0.74f, zCenter + hb * 0.92f, 0.17f, 0.74f, 0.54f, 0.34f)
                }
                // Half-completed lower hull planking strakes along the bilge (so upper ribs stay dramatically exposed!)
                if (r > 0) {
                    for (side in floatArrayOf(-1f, 1f)) {
                        val pz0 = zCenter + side * prevB * 0.56f; val py0 = prevY + 1.05f * ls
                        val pz1 = zCenter + side * hb * 0.56f;    val py1 = ky + 1.05f * ls
                        val uz0 = zCenter + side * prevB * 0.96f; val uy0 = prevY + 2.65f * ls
                        val uz1 = zCenter + side * hb * 0.96f;    val uy1 = ky + 2.65f * ls
                        if (side > 0f) {
                            addQuad(MatId.TIMBER_BARN, prevX, py0, pz0, rx, py1, pz1, rx, uy1, uz1, prevX, uy0, uz0, 0f, 0f, 1f, 1f, 0.66f, 0.46f, 0.28f)
                        } else {
                            addQuad(MatId.TIMBER_BARN, rx, py1, pz1, prevX, py0, pz0, prevX, uy0, uz0, rx, uy1, uz1, 0f, 0f, 1f, 1f, 0.66f, 0.46f, 0.28f)
                        }
                    }
                }
                prevX = rx; prevY = ky; prevB = hb
            }

            // 3. Multi-Tier Timber Shipbuilding Scaffolding hugging BOTH sides of the unfinished hull!
            val scafX0 = xStart + span * 0.14f
            val scafX1 = xStart + span * 0.80f
            val scafBaseY = keelY(0.35f) - 0.6f * ls
            for (side in floatArrayOf(-1f, 1f)) {
                val szIn = zCenter + side * (maxHalfBeam + 0.85f)
                val szOut = zCenter + side * (maxHalfBeam + 2.55f)
                // Vertical scaffold poles
                for (pi in 0..4) {
                    val px = scafX0 + (pi / 4f) * (scafX1 - scafX0)
                    val topY = scafBaseY + 6.4f * ls
                    addCylinder(MatId.TIMBER_DARK, px, scafBaseY - 1.5f * ls, szIn, 0.16f, 0.14f, topY, 6, 0.54f, 0.38f, 0.24f)
                    addCylinder(MatId.TIMBER_DARK, px, scafBaseY - 1.5f * ls, szOut, 0.16f, 0.14f, topY, 6, 0.54f, 0.38f, 0.24f)
                    if (pi < 4) {
                        val nextPx = scafX0 + ((pi + 1) / 4f) * (scafX1 - scafX0)
                        addBeam(MatId.TIMBER_BARN, px, scafBaseY + 1.8f * ls, szOut, nextPx, scafBaseY + 4.8f * ls, szOut, 0.10f, 0.64f, 0.48f, 0.30f)
                    }
                }
                // Two levels of wooden shipwright plank walkways
                val zMin = minOf(szIn, szOut); val zMax = maxOf(szIn, szOut)
                addBox(MatId.TIMBER_BARN, scafX0 - 0.4f, scafBaseY + 2.1f * ls, zMin, scafX1 + 0.4f, scafBaseY + 2.38f * ls, zMax, 0.82f, 0.66f, 0.44f)
                addBox(MatId.TIMBER_BARN, scafX0 - 0.4f, scafBaseY + 4.4f * ls, zMin, scafX1 + 0.4f, scafBaseY + 4.68f * ls, zMax, 0.82f, 0.66f, 0.44f)
            }

            // 4. Towering Overhead Timber Shipyard Gantry Derrick Crane straddling Slipway 1!
            val gx = xStart + span * 0.46f
            val gBaseY = keelY(0.46f) - 0.4f * ls
            val gTopY = gBaseY + 13.5f * ls
            val gHalfZ = maxHalfBeam + 3.4f
            for (side in floatArrayOf(-1f, 1f)) {
                val gz = zCenter + side * gHalfZ
                addBeam(MatId.TIMBER_DARK, gx - 2.2f, gBaseY - 1.5f * ls, gz, gx - 0.8f, gTopY, gz, 0.34f, 0.38f, 0.26f, 0.16f)
                addBeam(MatId.TIMBER_DARK, gx + 2.2f, gBaseY - 1.5f * ls, gz, gx + 0.8f, gTopY, gz, 0.34f, 0.38f, 0.26f, 0.16f)
            }
            // Twin overhead horizontal gantry bridge beams + iron trolley + hanging curved oak rib!
            addBeam(MatId.TIMBER_DARK, gx - 0.7f, gTopY, zCenter - gHalfZ - 0.8f, gx - 0.7f, gTopY, zCenter + gHalfZ + 0.8f, 0.38f, 0.40f, 0.28f, 0.18f)
            addBeam(MatId.TIMBER_DARK, gx + 0.7f, gTopY, zCenter - gHalfZ - 0.8f, gx + 0.7f, gTopY, zCenter + gHalfZ + 0.8f, 0.38f, 0.40f, 0.28f, 0.18f)
            addBox(MatId.TIMBER_DARK, gx - 1.1f, gTopY - 0.5f * ls, zCenter - 1.2f, gx + 1.1f, gTopY + 0.65f * ls, zCenter + 1.2f, 0.26f, 0.28f, 0.30f)
            // Hoist chains suspending a freshly cut oak rib timber mid-air above the hull!
            val hoistY = gBaseY + 8.6f * ls
            addBeam(MatId.CANVAS_COLOR, gx, gTopY - 0.4f * ls, zCenter - 0.5f, gx, hoistY, zCenter - 1.4f, 0.08f, 0.68f, 0.64f, 0.54f)
            addBeam(MatId.CANVAS_COLOR, gx, gTopY - 0.4f * ls, zCenter + 0.5f, gx, hoistY, zCenter + 1.4f, 0.08f, 0.68f, 0.64f, 0.54f)
            addBeam(MatId.TIMBER_BARN, gx, hoistY, zCenter - 2.6f, gx, hoistY - 0.5f * ls, zCenter, 0.24f, 0.86f, 0.66f, 0.40f)
            addBeam(MatId.TIMBER_BARN, gx, hoistY - 0.5f * ls, zCenter, gx, hoistY, zCenter + 2.6f, 0.24f, 0.86f, 0.66f, 0.40f)
        }

        /**
         * SLIPWAY 2 HERO PIECE: Near-Finished Planked Brigantine Hull resting on launch cradle & wedges
         * right near the water's edge, with freshly stepped raw-pine foremast & mainmast!
         */
        fun addReadyToLaunchHull(
            xStart: Float, xEnd: Float,
            yStart: Float, yEnd: Float,
            zCenter: Float
        ) {
            val span = xEnd - xStart
            fun keelY(u: Float): Float = (yStart + (yEnd - yStart) * u) + 0.72f * ls
            val stations = floatArrayOf(0.14f, 0.28f, 0.48f, 0.68f, 0.84f, 0.96f)
            val widths = floatArrayOf(1.9f, 3.0f, 3.3f, 3.1f, 2.0f, 0.2f)
            val hullH = 3.2f * ls

            for (i in 0 until stations.size - 1) {
                val u0 = stations[i]; val u1 = stations[i + 1]
                val x0 = xStart + u0 * span; val x1 = xStart + u1 * span
                val ky0 = keelY(u0); val ky1 = keelY(u1)
                val w0 = widths[i]; val w1 = widths[i + 1]
                val kw0 = w0 * 0.45f; val kw1 = w1 * 0.45f
                val d0 = ky0 + hullH; val d1 = ky1 + hullH
                val r0 = d0 + 0.72f * ls; val r1 = d1 + 0.72f * ls

                // Lower freshly-tarred copper-brown hull
                addQuad(MatId.TIMBER_DARK, x0, ky0, zCenter - kw0, x1, ky1, zCenter - kw1, x1, ky1 + hullH * 0.48f, zCenter - w1, x0, ky0 + hullH * 0.48f, zCenter - w0, 0f, 0f, 1.5f, 1f, 0.42f, 0.28f, 0.18f)
                addQuad(MatId.TIMBER_DARK, x1, ky1, zCenter + kw1, x0, ky0, zCenter + kw0, x0, ky0 + hullH * 0.48f, zCenter + w0, x1, ky1 + hullH * 0.48f, zCenter + w1, 0f, 0f, 1.5f, 1f, 0.42f, 0.28f, 0.18f)
                // Upper golden-oak hull planking & cream bulwark stripe
                addQuad(MatId.TIMBER_BARN, x0, ky0 + hullH * 0.48f, zCenter - w0, x1, ky1 + hullH * 0.48f, zCenter - w1, x1, d1, zCenter - w1 * 1.03f, x0, d0, zCenter - w0 * 1.03f, 0f, 0f, 1.5f, 1f, 0.72f, 0.50f, 0.30f)
                addQuad(MatId.TIMBER_BARN, x1, ky1 + hullH * 0.48f, zCenter + w1, x0, ky0 + hullH * 0.48f, zCenter + w0, x0, d0, zCenter + w0 * 1.03f, x1, d1, zCenter + w1 * 1.03f, 0f, 0f, 1.5f, 1f, 0.72f, 0.50f, 0.30f)
                addQuad(MatId.WALL_CREAM, x0, d0, zCenter - w0 * 1.03f, x1, d1, zCenter - w1 * 1.03f, x1, r1, zCenter - w1, x0, r0, zCenter - w0, 0f, 0f, 1f, 0.4f, 0.94f, 0.88f, 0.74f)
                addQuad(MatId.WALL_CREAM, x1, d1, zCenter + w1 * 1.03f, x0, d0, zCenter + w0 * 1.03f, x0, r0, zCenter + w0, x1, r1, zCenter + w1, 0f, 0f, 1f, 0.4f, 0.94f, 0.88f, 0.74f)
                // Planked wooden main deck
                addQuad(MatId.TIMBER_BARN, x0, d0, zCenter - w0, x0, d0, zCenter + w0, x1, d1, zCenter + w1, x1, d1, zCenter - w1, 0f, 0f, 1.5f, 1.5f, 0.84f, 0.70f, 0.48f)
            }
            // Quarterdeck stern cabin + projecting bowsprit + twin newly-stepped bare pine masts!
            val stX = xStart + 0.14f * span
            val stY = keelY(0.14f) + hullH
            addBox(MatId.TIMBER_BARN, stX, stY - 0.1f, zCenter - 1.95f, stX + 4.6f, stY + 1.85f * ls, zCenter + 1.95f, 0.58f, 0.40f, 0.24f)
            val bowX = xStart + 0.96f * span
            val bowY = keelY(0.96f) + hullH
            addBeam(MatId.TIMBER_BARN, bowX - 1.2f, bowY + 0.4f * ls, zCenter, bowX + 4.4f, bowY + 2.4f * ls, zCenter, 0.22f, 0.76f, 0.58f, 0.36f)
            // Freshly stepped mainmast & foremast with bare cross-yards (ready to rig after launch!)
            for (mu in floatArrayOf(0.46f, 0.74f)) {
                val mx = xStart + mu * span
                val my = keelY(mu) + hullH
                val mh = (if (mu < 0.6f) 11.8f else 10.2f) * ls
                addCylinder(MatId.TIMBER_BARN, mx, my, zCenter, 0.30f, 0.16f, my + mh, 8, 0.84f, 0.68f, 0.44f)
                addBeam(MatId.TIMBER_DARK, mx, my + mh * 0.62f, zCenter - 3.6f, mx, my + mh * 0.62f, zCenter + 3.6f, 0.12f, 0.54f, 0.38f, 0.22f)
            }
            // Angled timber shoring props bracing both sides of the hull on the slipway
            for (pu in floatArrayOf(0.32f, 0.56f, 0.76f)) {
                val px = xStart + pu * span
                val ky = keelY(pu)
                for (side in floatArrayOf(-1f, 1f)) {
                    addBeam(MatId.TIMBER_DARK, px, ky - 0.25f * ls, zCenter + side * 4.5f, px, ky + 2.2f * ls, zCenter + side * 2.9f, 0.16f, 0.52f, 0.36f, 0.22f)
                }
            }
        }

        /** Newly-launched compact Caravel / Sloop floating beside the Fitting-Out Pier + wooden work raft. */
        fun addOutfittingSloop(cx: Float, waterY: Float, cz: Float) {
            val keelY = waterY - 1.0f * ls
            val deckY = waterY + 1.85f * ls
            val halfL = 8.4f; val halfB = 2.5f
            val xs = floatArrayOf(-1f, -0.55f, 0f, 0.55f, 1f)
            val ws = floatArrayOf(0.55f, 0.98f, 1.0f, 0.82f, 0.08f)
            for (i in 0 until xs.size - 1) {
                val x0 = cx + xs[i] * halfL; val x1 = cx + xs[i + 1] * halfL
                val w0 = halfB * ws[i]; val w1 = halfB * ws[i + 1]
                addQuad(MatId.TIMBER_BARN, x0, keelY, cz - w0 * 0.5f, x1, keelY, cz - w1 * 0.5f, x1, deckY, cz - w1, x0, deckY, cz - w0, 0f, 0f, 1f, 1f, 0.62f, 0.42f, 0.26f)
                addQuad(MatId.TIMBER_BARN, x1, keelY, cz + w1 * 0.5f, x0, keelY, cz + w0 * 0.5f, x0, deckY, cz + w0, x1, deckY, cz + w1, 0f, 0f, 1f, 1f, 0.62f, 0.42f, 0.26f)
                addQuad(MatId.TIMBER_BARN, x0, deckY, cz - w0, x0, deckY, cz + w0, x1, deckY, cz + w1, x1, deckY, cz - w1, 0f, 0f, 1.2f, 1.2f, 0.82f, 0.68f, 0.46f)
            }
            addCylinder(MatId.TIMBER_BARN, cx + 0.6f, deckY, cz, 0.24f, 0.12f, deckY + 10.6f * ls, 8, 0.80f, 0.64f, 0.42f)
            addBeam(MatId.TIMBER_DARK, cx + 0.6f, deckY + 6.4f * ls, cz - 3.6f, cx + 0.6f, deckY + 6.4f * ls, cz + 3.6f, 0.12f, 0.48f, 0.34f, 0.20f)
            // Half-furled cream sail being rigged on the yard
            addQuad(MatId.CANVAS_COLOR, cx + 0.6f, deckY + 6.3f * ls, cz - 3.3f, cx + 0.6f, deckY + 6.3f * ls, cz + 3.3f, cx + 1.1f, deckY + 4.1f * ls, cz + 3.1f, cx + 1.1f, deckY + 4.1f * ls, cz - 3.1f, 0f, 0f, 1f, 0.5f, 0.96f, 0.92f, 0.84f)
            // Floating timber work-raft moored alongside the sloop
            addBox(MatId.TIMBER_BARN, cx - 2.4f, waterY - 0.15f, cz - 4.8f, cx + 2.4f, waterY + 0.28f * ls, cz - 3.0f, 0.74f, 0.56f, 0.36f)
        }

        fun build(): WorldShipyardData {
            for (b in buckets.values) flush(b)
            return WorldShipyardData(completed, shadowVerts.copyOf(shadowSize))
        }
    }

    fun buildShipyard(): WorldShipyardData {
        val pose = WorldGeography.shipyardSite
        val ls = WorldGeography.OUTER_LANDMARK_SCALE
        val mb = ShipyardMeshBuilder(pose)

        val wy = pose.waterY
        val qy = pose.quayY
        val pierY = wy + 1.38f
        val bedFloorY = wy - 12.5f

        // =========================================================================
        // 1. GRAND GRANITE SHIPYARD QUAY & TIMBER FABRICATION YARD (x: -38..0, z: -33..33)
        // =========================================================================
        mb.addBox(MatId.STONE_LIGHT, -38.5f, bedFloorY, -33.0f, 0.4f, qy, 33.0f, 0.75f, 0.73f, 0.68f, uTile = 0.14f)
        mb.addBox(MatId.STONE_LIGHT, -36.5f, qy - 0.04f, -31.0f, -1.2f, qy + 0.05f, 31.0f, 0.80f, 0.76f, 0.68f, uTile = 0.18f)
        mb.addBox(MatId.STONE_LIGHT, -1.6f, qy - 0.08f, -33.2f, 0.8f, qy + 0.20f * ls, 33.2f, 0.90f, 0.86f, 0.80f)

        // Smooth sloped landward highway approach ramp (x: -47..-38.5, z: -9.5..9.5)
        val rEdgeX = -38.5f
        val rOuterX = -47.0f
        val rampSegs = 4
        for (k in 0 until rampSegs) {
            val zA = -9.5f + k * (19.0f / rampSegs)
            val zB = zA + (19.0f / rampSegs)
            val outYA = WorldGeography.renderedTerrainY(localToWorldX(pose, rOuterX, zA), localToWorldZ(pose, rOuterX, zA)) + 0.12f
            val outYB = WorldGeography.renderedTerrainY(localToWorldX(pose, rOuterX, zB), localToWorldZ(pose, rOuterX, zB)) + 0.12f
            mb.addQuad(MatId.STONE_LIGHT, rOuterX, outYA, zA, rOuterX, outYB, zB, rEdgeX, qy, zB, rEdgeX, qy, zA, 0f, 0f, 1.8f, 1.0f, 0.80f, 0.76f, 0.68f)
        }
        // Timber Shipyard Entrance Arch Gate framing the landward gate
        for (sz in floatArrayOf(-9.8f, 9.8f)) {
            mb.addBox(MatId.WALL_BRICK, -39.5f, qy - 2.0f, sz - 1.15f, -37.2f, qy + 4.8f * ls, sz + 1.15f, 0.80f, 0.42f, 0.32f)
            mb.addBox(MatId.ROOF_SLATE, -39.8f, qy + 4.8f * ls, sz - 1.35f, -36.9f, qy + 5.5f * ls, sz + 1.35f, 0.34f, 0.38f, 0.44f)
        }
        mb.addBox(MatId.TIMBER_DARK, -39.0f, qy + 4.3f * ls, -9.8f, -37.7f, qy + 5.1f * ls, 9.8f, 0.42f, 0.28f, 0.18f)

        // =========================================================================
        // 2. GRAND 2-STORY TIMBER-FRAMED SHIPBUILDING HALL & SAIL-LOFT (x: -34..-17, z: -29..-10)
        // =========================================================================
        val shX0 = -34.0f; val shX1 = -17.0f
        val shZ0 = -29.0f; val shZ1 = -10.5f
        val shMidZ = (shZ0 + shZ1) * 0.5f
        val shH = 8.4f * ls; val shPeak = 13.4f * ls
        mb.addBox(MatId.WALL_BRICK, shX0, qy, shZ0, shX1, qy + 4.4f * ls, shZ1, 0.82f, 0.44f, 0.34f)
        mb.addBox(MatId.TIMBER_BARN, shX0 + 0.15f, qy + 4.4f * ls, shZ0 + 0.15f, shX1 - 0.15f, qy + shH, shZ1 - 0.15f, 0.72f, 0.54f, 0.36f)
        // Tall arched open timber-yard portals facing the slipways (+X)
        for (pz in floatArrayOf(-24.2f, -15.5f)) {
            mb.addBox(MatId.TIMBER_DARK, shX1 - 0.2f, qy, pz - 2.6f, shX1 + 0.35f, qy + 4.2f * ls, pz + 2.6f, 0.24f, 0.18f, 0.14f)
        }
        // Soaring slate gable roof + ridge skylight clerestory monitor
        mb.addQuad(MatId.ROOF_SLATE, shX0 - 0.8f, qy + shH - 0.2f * ls, shZ0 - 0.8f, shX1 + 0.8f, qy + shH - 0.2f * ls, shZ0 - 0.8f, shX1 + 0.8f, qy + shPeak, shMidZ, shX0 - 0.8f, qy + shPeak, shMidZ, 0f, 0f, 3.5f, 2.2f, 0.36f, 0.40f, 0.46f)
        mb.addQuad(MatId.ROOF_SLATE, shX1 + 0.8f, qy + shH - 0.2f * ls, shZ1 + 0.8f, shX0 - 0.8f, qy + shH - 0.2f * ls, shZ1 + 0.8f, shX0 - 0.8f, qy + shPeak, shMidZ, shX1 + 0.8f, qy + shPeak, shMidZ, 0f, 0f, 3.5f, 2.2f, 0.32f, 0.36f, 0.42f)
        mb.addTri(MatId.TIMBER_BARN, shX1, qy + shH, shZ0, shX1, qy + shH, shZ1, shX1, qy + shPeak, shMidZ, 0f, 0f, 2f, 0f, 1f, 1f, 0.74f, 0.56f, 0.38f)
        mb.addTri(MatId.TIMBER_BARN, shX0, qy + shH, shZ1, shX0, qy + shH, shZ0, shX0, qy + shPeak, shMidZ, 0f, 0f, 2f, 0f, 1f, 1f, 0.68f, 0.50f, 0.34f)
        // Ridge skylight monitor
        mb.addBox(MatId.CANVAS_COLOR, shX0 + 2.5f, qy + shPeak - 0.2f * ls, shMidZ - 1.4f, shX1 - 2.5f, qy + shPeak + 1.35f * ls, shMidZ + 1.4f, 0.94f, 0.88f, 0.66f)
        mb.addBox(MatId.ROOF_SLATE, shX0 + 2.1f, qy + shPeak + 1.35f * ls, shMidZ - 1.8f, shX1 - 2.1f, qy + shPeak + 2.1f * ls, shMidZ + 1.8f, 0.34f, 0.38f, 0.44f)
        // Tall Brick Anchor-Forge Chimney rising beside the Shipbuilding Hall
        mb.addBox(MatId.WALL_BRICK, shX0 - 1.8f, qy, shZ0 + 1.8f, shX0 + 0.6f, qy + 15.6f * ls, shZ0 + 4.2f, 0.72f, 0.38f, 0.30f)
        mb.addBox(MatId.STONE_LIGHT, shX0 - 2.0f, qy + 15.4f * ls, shZ0 + 1.6f, shX0 + 0.8f, qy + 16.2f * ls, shZ0 + 4.4f, 0.80f, 0.78f, 0.74f)
        // Fresh white linen sails hanging to dry on a timber frame outside the Sail-Loft!
        mb.addBeam(MatId.TIMBER_DARK, shX1 + 0.2f, qy + shH - 1.0f * ls, shMidZ - 3.6f, shX1 + 2.6f, qy + shH - 1.0f * ls, shMidZ - 3.6f, 0.16f, 0.42f, 0.30f, 0.18f)
        mb.addBeam(MatId.TIMBER_DARK, shX1 + 0.2f, qy + shH - 1.0f * ls, shMidZ + 3.6f, shX1 + 2.6f, qy + shH - 1.0f * ls, shMidZ + 3.6f, 0.16f, 0.42f, 0.30f, 0.18f)
        mb.addQuad(MatId.CANVAS_COLOR, shX1 + 2.2f, qy + shH - 1.1f * ls, shMidZ - 3.2f, shX1 + 2.2f, qy + shH - 1.1f * ls, shMidZ + 3.2f, shX1 + 2.6f, qy + 3.4f * ls, shMidZ + 3.0f, shX1 + 2.6f, qy + 3.4f * ls, shMidZ - 3.0f, 0f, 0f, 1f, 1f, 0.97f, 0.94f, 0.86f)
        mb.addShadowQuad((shX0 + shX1) * 0.5f, qy + 0.06f, shMidZ, 9.8f, 10.6f)

        // =========================================================================
        // 3. MASTER SHIPWRIGHT'S DRAFTING OFFICE & ROPE-WALK SHED (x: -34..-18, z: 12..29)
        // =========================================================================
        val ofX0 = -33.5f; val ofX1 = -20.0f
        val ofZ0 = 13.0f; val ofZ1 = 23.5f
        val ofMidZ = (ofZ0 + ofZ1) * 0.5f
        val ofH = 5.4f * ls; val ofPeak = 9.0f * ls
        mb.addBox(MatId.WALL_CREAM, ofX0, qy, ofZ0, ofX1, qy + ofH, ofZ1, 0.95f, 0.91f, 0.82f)
        mb.addBox(MatId.TIMBER_DARK, ofX1 - 0.15f, qy, ofMidZ - 1.25f, ofX1 + 0.25f, qy + 3.2f * ls, ofMidZ + 1.25f, 0.34f, 0.22f, 0.14f)
        mb.addQuad(MatId.ROOF_TERRACOTTA, ofX0 - 0.6f, qy + ofH - 0.15f * ls, ofZ0 - 0.6f, ofX1 + 0.6f, qy + ofH - 0.15f * ls, ofZ0 - 0.6f, ofX1 + 0.6f, qy + ofPeak, ofMidZ, ofX0 - 0.6f, qy + ofPeak, ofMidZ, 0f, 0f, 2.5f, 1.8f, 0.82f, 0.42f, 0.28f)
        mb.addQuad(MatId.ROOF_TERRACOTTA, ofX1 + 0.6f, qy + ofH - 0.15f * ls, ofZ1 + 0.6f, ofX0 - 0.6f, qy + ofH - 0.15f * ls, ofZ1 + 0.6f, ofX0 - 0.6f, qy + ofPeak, ofMidZ, ofX1 + 0.6f, qy + ofPeak, ofMidZ, 0f, 0f, 2.5f, 1.8f, 0.78f, 0.38f, 0.24f)
        mb.addTri(MatId.WALL_CREAM, ofX1, qy + ofH, ofZ0, ofX1, qy + ofH, ofZ1, ofX1, qy + ofPeak, ofMidZ, 0f, 0f, 2f, 0f, 1f, 1f, 0.95f, 0.91f, 0.82f)
        mb.addTri(MatId.WALL_CREAM, ofX0, qy + ofH, ofZ1, ofX0, qy + ofH, ofZ0, ofX0, qy + ofPeak, ofMidZ, 0f, 0f, 2f, 0f, 1f, 1f, 0.90f, 0.86f, 0.78f)
        mb.addShadowQuad((ofX0 + ofX1) * 0.5f, qy + 0.06f, ofMidZ, 7.6f, 6.2f)

        // Long Rope-Walk Shed & Tar Boiling Cauldron along southern edge (z: 25..30)
        mb.addBox(MatId.TIMBER_BARN, -34.0f, qy, 26.2f, -12.0f, qy + 3.2f * ls, 29.8f, 0.66f, 0.48f, 0.32f)
        mb.addBox(MatId.ROOF_TERRACOTTA, -34.6f, qy + 3.2f * ls, 25.8f, -11.4f, qy + 4.4f * ls, 30.2f, 0.78f, 0.40f, 0.26f)
        // Boiling Pitch & Tar Cauldron on brick hearth
        mb.addCylinder(MatId.WALL_BRICK, -15.5f, qy, 1.5f, 1.55f, 1.45f, qy + 1.0f * ls, 8, 0.76f, 0.38f, 0.28f)
        mb.addCylinder(MatId.TIMBER_DARK, -15.5f, qy + 0.85f * ls, 1.5f, 1.25f, 1.35f, qy + 1.95f * ls, 8, 0.16f, 0.16f, 0.18f)
        // Glowing embers underneath cauldron
        mb.addBox(MatId.CANVAS_COLOR, -16.1f, qy + 0.1f, 0.9f, -14.9f, qy + 0.55f * ls, 2.1f, 1.0f, 0.46f, 0.12f)

        // Seasoned Oak Timber Log Stacks, Sawhorses & Cast-Iron Ship Anchors in the Fabrication Yard!
        mb.addTimberLogStack(-26.0f, qy + 0.05f, -3.8f, 9.5f, 3)
        mb.addTimberLogStack(-26.0f, qy + 0.05f, 4.2f, 8.8f, 3)
        mb.addShipAnchor(-15.5f, qy + 0.05f, -5.8f)
        mb.addShipAnchor(-15.5f, qy + 0.05f, 6.2f)
        // Pair of wooden sawhorses with a long pine ship-plank resting across them
        for (sx in floatArrayOf(-18.5f, -13.5f)) {
            mb.addBeam(MatId.TIMBER_DARK, sx, qy, -0.6f, sx, qy + 1.15f * ls, -1.2f, 0.11f, 0.46f, 0.32f, 0.18f)
            mb.addBeam(MatId.TIMBER_DARK, sx, qy, -1.8f, sx, qy + 1.15f * ls, -1.2f, 0.11f, 0.46f, 0.32f, 0.18f)
        }
        mb.addBox(MatId.TIMBER_BARN, -19.8f, qy + 1.12f * ls, -1.55f, -12.2f, qy + 1.36f * ls, -0.85f, 0.88f, 0.72f, 0.46f)

        // =========================================================================
        // 4. TWO MASSIVE INCLINED WOODEN LAUNCH SLIPWAYS (선대) SLOPING INTO THE RIVER!
        // =========================================================================
        val slipX0 = -11.5f
        val slipX1 = 34.0f
        val slipY0 = qy + 0.15f
        val slipY1 = wy - 1.85f

        // Slipway 1 (North, z = -12.5): Under-Construction 3-Masted Frigate Hull Skeleton + Scaffolding + Overhead Gantry Crane!
        mb.addInclinedSlipway(slipX0, slipY0, slipX1, slipY1, zCenter = -12.5f, halfW = 5.2f, bedFloorY = bedFloorY)
        mb.addUnderConstructionShipSkeleton(slipX0 + 1.5f, slipX1 - 6.5f, slipY0 - 0.15f, slipY1 + 0.75f, zCenter = -12.5f)

        // Slipway 2 (South, z = +10.5): Near-Complete Planked Brigantine Hull Ready for Launch!
        mb.addInclinedSlipway(slipX0, slipY0, slipX1, slipY1, zCenter = 10.5f, halfW = 4.8f, bedFloorY = bedFloorY)
        mb.addReadyToLaunchHull(slipX0 + 4.5f, slipX1 - 3.5f, slipY0 - 0.55f, slipY1 + 0.40f, zCenter = 10.5f)

        // =========================================================================
        // 5. FITTING-OUT TIMBER PIER (z = +26.5) & FLOATING NEWLY-LAUNCHED SLOOP!
        // =========================================================================
        val fitZ = 26.5f
        val fitLen = 35.0f
        mb.addBox(MatId.TIMBER_BARN, 0.0f, pierY - 0.55f * ls, fitZ - 3.0f, fitLen, pierY, fitZ + 3.0f, 0.72f, 0.54f, 0.36f)
        var px = 3.5f
        while (px <= fitLen - 1.0f) {
            for (side in floatArrayOf(-1f, 1f)) {
                mb.addCylinder(MatId.TIMBER_DARK, px, bedFloorY, fitZ + side * 2.5f, 0.42f, 0.38f, pierY + 0.75f * ls, 6, 0.38f, 0.28f, 0.18f)
            }
            px += 5.8f
        }
        // Steps from quay down to Fitting-Out Pier
        for (st in 0 until 4) {
            val sy = qy - (qy - pierY) * ((st + 1) / 4f)
            mb.addBox(MatId.STONE_LIGHT, -0.5f + st * 0.8f, bedFloorY, fitZ - 2.3f, 0.35f + st * 0.8f, sy, fitZ + 2.3f, 0.82f, 0.79f, 0.74f)
        }
        // Newly-launched Sloop / Caravel floating gracefully in the river right alongside the Fitting-Out Pier!
        mb.addOutfittingSloop(cx = 22.5f, waterY = wy, cz = 20.5f)

        return mb.build()
    }

    // =========================================================================
    // ANIMATED SHIPYARD CREW (MASTER SHIPWRIGHTS, PLANK SAWYERS & TIMBER CARRIERS)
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

    fun buildShipyardWorkerUnitMesh(): ShipyardWorkerUnitMesh {
        val body = AnimMesh()
        val coat = AnimMesh()
        val metal = AnimMesh()
        val skinR = 0.90f; val skinG = 0.73f; val skinB = 0.60f

        // Work Boots & Rugged Canvas Trousers (Bone 0)
        for (side in floatArrayOf(-0.11f, 0.11f)) {
            body.box(side - 0.08f, 0.0f, -0.09f, side + 0.08f, 0.34f, 0.13f, 0, 0.24f, 0.17f, 0.12f)
            body.box(side - 0.085f, 0.32f, -0.085f, side + 0.085f, 0.88f, 0.085f, 0, 0.30f, 0.26f, 0.22f)
        }
        // Shipwright Shirt (coatVerts) + Heavy Leather Carpenter's Apron
        coat.box(-0.22f, 0.84f, -0.14f, 0.22f, 1.44f, 0.15f, 1, 0.94f, 0.94f, 0.94f)
        body.box(-0.16f, 0.56f, 0.14f, 0.16f, 1.26f, 0.18f, 1, 0.44f, 0.28f, 0.16f)
        // Head & Brown Work Cap
        body.sphere(0f, 1.60f, 0.01f, 0.095f, 0.112f, 0.104f, 5, 8, 1, skinR, skinG, skinB)
        body.sphere(0f, 1.70f, 0.0f, 0.112f, 0.055f, 0.118f, 4, 8, 1, 0.34f, 0.26f, 0.18f)
        // Rolled-sleeve Arms (Bones 2 & 3)
        coat.box(0.21f, 1.16f, -0.06f, 0.33f, 1.42f, 0.08f, 2, 0.92f, 0.92f, 0.92f)
        body.box(0.22f, 0.88f, -0.05f, 0.32f, 1.18f, 0.07f, 2, skinR, skinG, skinB)
        coat.box(-0.33f, 1.16f, -0.06f, -0.21f, 1.42f, 0.08f, 3, 0.92f, 0.92f, 0.92f)
        body.box(-0.32f, 0.88f, -0.05f, -0.22f, 1.18f, 0.07f, 3, skinR, skinG, skinB)
        // Shipwright's Heavy Iron-Headed Caulking Mallet / Hammer in Right Hand (Bone 3)
        body.box(-0.29f, 0.86f, 0.04f, -0.25f, 0.94f, 0.48f, 3, 0.62f, 0.44f, 0.26f)
        metal.box(-0.36f, 0.82f, 0.42f, -0.18f, 0.98f, 0.56f, 3, 0.58f, 0.60f, 0.66f)

        return ShipyardWorkerUnitMesh(body.toArray(), coat.toArray(), metal.toArray())
    }

    fun buildShipyardWorkerActors(): List<ShipyardWorkerActor> = listOf(
        // 4 Shipwrights hammering oak hull ribs & planking along the catwalks of Slipway 1 & Slipway 2
        ShipyardWorkerActor(ShipyardWorkerRole.SHIPWRIGHT_HAMMER, -4.0f, -5.6f, false, PI.toFloat(), 0.78f, 0.46f, 0.24f, 0.2f, 0),
        ShipyardWorkerActor(ShipyardWorkerRole.SHIPWRIGHT_HAMMER, 3.5f, -5.6f, false, PI.toFloat(), 0.28f, 0.44f, 0.66f, 1.5f, 0),
        ShipyardWorkerActor(ShipyardWorkerRole.SHIPWRIGHT_HAMMER, -3.5f, 3.8f, false, 0.0f, 0.72f, 0.30f, 0.24f, 2.3f, 0),
        ShipyardWorkerActor(ShipyardWorkerRole.SHIPWRIGHT_HAMMER, 5.5f, 17.2f, false, PI.toFloat(), 0.44f, 0.56f, 0.34f, 0.8f, 0),
        // 2 Plank Sawyers cutting ship hull planking at the sawhorses in the dry yard
        ShipyardWorkerActor(ShipyardWorkerRole.PLANK_SAWYER, -16.8f, -2.2f, false, 0.0f, 0.86f, 0.74f, 0.48f, 0.4f, 0),
        ShipyardWorkerActor(ShipyardWorkerRole.PLANK_SAWYER, -14.8f, -0.2f, false, PI.toFloat(), 0.58f, 0.42f, 0.30f, 1.9f, 0),
        // 3 Timber Carriers walking between the Shipbuilding Hall, Slipways & Fitting-Out Pier
        ShipyardWorkerActor(ShipyardWorkerRole.TIMBER_CARRIER, -14.0f, -12.0f, false, 0f, 0.34f, 0.50f, 0.42f, 0.0f, 0),
        ShipyardWorkerActor(ShipyardWorkerRole.TIMBER_CARRIER, -12.0f, 10.0f, false, 0f, 0.74f, 0.52f, 0.26f, 2.1f, 1),
        ShipyardWorkerActor(ShipyardWorkerRole.TIMBER_CARRIER, 12.0f, 26.5f, true, 0f, 0.30f, 0.38f, 0.60f, 1.2f, 2)
    )
}
