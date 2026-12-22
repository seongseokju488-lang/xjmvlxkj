package com.example.anno3d

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class ChickenUnitMesh(
    val featherVerts: FloatArray,
    val detailVerts: FloatArray
)

/**
 * Hyper-Detailed Anatomical 3D Poultry Unit Mesh Sculptor for 60fps GPU Skeletal Animation.
 *
 * Produces 5 canonical unit-scale (feet planted at y = 0, facing +Z) bone-tagged avian breed meshes:
 *   - ROOSTER: Proud multi-colored farmyard rooster with burnished gold-copper hackles,
 *     sweeping arched iridescent emerald-teal sickle tail plumes, tall 5-point crimson comb,
 *     twin hanging wattles & golden spurred legs
 *   - WHITE_HEN: Classic snowy-ivory Leghorn laying hen with plump keel breast, layered wing
 *     coverts, fanned upright tail & bright scarlet comb
 *   - RED_HEN: Rich russet-chestnut Rhode Island Red hen with deep mahogany primaries & tail
 *   - SPECKLED_HEN: Heritage Barred Plymouth Rock hen with crisp charcoal & cream plumage barring
 *   - CHICK: Fluffy golden-yellow downy baby chick with plump round cheeks, stubby wings,
 *     upturned tail tuft, large glossy dark eyes & petite orange beak
 *
 * UV Bone Band Layout (vOffset = band * 10f; decoded in MAIN_VS via `floor(aUv.y * 0.1 + 0.05)`):
 *   Band 0 ( 0.. 8): 12-station x 16-segment sculpted avian torso (plump keel breast, saddle back & vent)
 *   Band 1 (10..18): Left articulated avian leg (feathered drumstick -> backward ankle -> scaled tarsus -> 3 forward toes + rear hallux)
 *   Band 2 (20..28): Right articulated avian leg
 *   Band 3 (30..38): Left layered folded wing (coverts + overlapping primary feathers pivoting at shoulder)
 *   Band 4 (40..48): Right layered folded wing
 *   Band 5 (50..58): Fanned upright tail feathers / cascading arched rooster sickle plumes
 *   Band 6 (60..68): Curved feathered neck, avian skull, curved beak, glossy eyes + catchlights, serrated scarlet comb & wattles
 */
object LivingChickenMeshBuilder {

    private const val VERTEX_FLOATS = 11
    private const val TWO_PI = (PI * 2.0).toFloat()

    private fun lin(c: Float): Float = c.coerceIn(0f, 1f).pow(2.2f)

    fun buildLivingChickenUnitMeshes(): Array<ChickenUnitMesh> {
        val breeds = WorldPoultryFarmBuilder.ChickenBreed.values()
        return Array(breeds.size) { i ->
            val b = UnitBuilder()
            b.sculptCanonicalChicken(breeds[i])
            b.build()
        }
    }

    private class UnitBuilder {
        private var featherArr = FloatArray(8192 * VERTEX_FLOATS)
        private var featherVerts = 0
        private var detailArr = FloatArray(4096 * VERTEX_FLOATS)
        private var detailVerts = 0
        private var uvBoneOffsetV = 0f

        private fun ensureFeather(addV: Int) {
            val need = (featherVerts + addV) * VERTEX_FLOATS
            if (need > featherArr.size) {
                var next = featherArr.size * 2
                while (next < need) next *= 2
                featherArr = featherArr.copyOf(next)
            }
        }

        private fun ensureDetail(addV: Int) {
            val need = (detailVerts + addV) * VERTEX_FLOATS
            if (need > detailArr.size) {
                var next = detailArr.size * 2
                while (next < need) next *= 2
                detailArr = detailArr.copyOf(next)
            }
        }

        private fun emitVert(
            isFeather: Boolean,
            px: Float, py: Float, pz: Float,
            nx: Float, ny: Float, nz: Float,
            u: Float, v: Float,
            lr: Float, lg: Float, lb: Float
        ) {
            if (isFeather) {
                ensureFeather(1)
                var o = featherVerts * VERTEX_FLOATS
                featherArr[o++] = px; featherArr[o++] = py; featherArr[o++] = pz
                featherArr[o++] = nx; featherArr[o++] = ny; featherArr[o++] = nz
                featherArr[o++] = u; featherArr[o++] = v
                featherArr[o++] = lr; featherArr[o++] = lg; featherArr[o] = lb
                featherVerts++
            } else {
                ensureDetail(1)
                var o = detailVerts * VERTEX_FLOATS
                detailArr[o++] = px; detailArr[o++] = py; detailArr[o++] = pz
                detailArr[o++] = nx; detailArr[o++] = ny; detailArr[o++] = nz
                detailArr[o++] = u; detailArr[o++] = v
                detailArr[o++] = lr; detailArr[o++] = lg; detailArr[o] = lb
                detailVerts++
            }
        }

        private fun addTriRaw(isFeather: Boolean, v0: FloatArray, v1: FloatArray, v2: FloatArray) {
            emitVert(isFeather, v0[0], v0[1], v0[2], v0[3], v0[4], v0[5], v0[6], v0[7], v0[8], v0[9], v0[10])
            emitVert(isFeather, v1[0], v1[1], v1[2], v1[3], v1[4], v1[5], v1[6], v1[7], v1[8], v1[9], v1[10])
            emitVert(isFeather, v2[0], v2[1], v2[2], v2[3], v2[4], v2[5], v2[6], v2[7], v2[8], v2[9], v2[10])
        }

        private fun addDoubleSidedQuad(
            isFeather: Boolean,
            ax: Float, ay: Float, az: Float,
            bx: Float, by: Float, bz: Float,
            cx: Float, cy: Float, cz: Float,
            dx: Float, dy: Float, dz: Float,
            r0: Float, g0: Float, b0: Float,
            r1: Float = r0, g1: Float = g0, b1: Float = b0
        ) {
            val ux = bx - ax; val uy = by - ay; val uz = bz - az
            val vx = cx - ax; val vy = cy - ay; val vz = cz - az
            var nx = uy * vz - uz * vy
            var ny = uz * vx - ux * vz
            var nz = ux * vy - uy * vx
            val len = sqrt(nx * nx + ny * ny + nz * nz)
            if (len > 1e-6f) { nx /= len; ny /= len; nz /= len } else { ny = 1f }
            val lr0 = lin(r0); val lg0 = lin(g0); val lb0 = lin(b0)
            val lr1 = lin(r1); val lg1 = lin(g1); val lb1 = lin(b1)
            val vo = uvBoneOffsetV
            // Front face
            emitVert(isFeather, ax, ay, az, nx, ny, nz, 0f, 0f + vo, lr0, lg0, lb0)
            emitVert(isFeather, bx, by, bz, nx, ny, nz, 1f, 0f + vo, lr0, lg0, lb0)
            emitVert(isFeather, cx, cy, cz, nx, ny, nz, 1f, 1f + vo, lr1, lg1, lb1)
            emitVert(isFeather, ax, ay, az, nx, ny, nz, 0f, 0f + vo, lr0, lg0, lb0)
            emitVert(isFeather, cx, cy, cz, nx, ny, nz, 1f, 1f + vo, lr1, lg1, lb1)
            emitVert(isFeather, dx, dy, dz, nx, ny, nz, 0f, 1f + vo, lr1, lg1, lb1)
            // Back face (reversed winding & normal so thin feather blades look crisp from 360 deg!)
            emitVert(isFeather, ax, ay, az, -nx, -ny, -nz, 0f, 0f + vo, lr0 * 0.90f, lg0 * 0.90f, lb0 * 0.90f)
            emitVert(isFeather, cx, cy, cz, -nx, -ny, -nz, 1f, 1f + vo, lr1 * 0.90f, lg1 * 0.90f, lb1 * 0.90f)
            emitVert(isFeather, bx, by, bz, -nx, -ny, -nz, 1f, 0f + vo, lr0 * 0.90f, lg0 * 0.90f, lb0 * 0.90f)
            emitVert(isFeather, ax, ay, az, -nx, -ny, -nz, 0f, 0f + vo, lr0 * 0.90f, lg0 * 0.90f, lb0 * 0.90f)
            emitVert(isFeather, dx, dy, dz, -nx, -ny, -nz, 0f, 1f + vo, lr1 * 0.90f, lg1 * 0.90f, lb1 * 0.90f)
            emitVert(isFeather, cx, cy, cz, -nx, -ny, -nz, 1f, 1f + vo, lr1 * 0.90f, lg1 * 0.90f, lb1 * 0.90f)
        }

        private fun addEllipsoid(
            isFeather: Boolean,
            cx: Float, cy: Float, cz: Float,
            rx: Float, ry: Float, rz: Float,
            rings: Int, segs: Int,
            r: Float, g: Float, b: Float,
            aoMin: Float = 0.74f
        ) {
            val lr = lin(r); val lg = lin(g); val lb = lin(b)
            val vo = uvBoneOffsetV
            val grid = Array((rings + 1) * (segs + 1)) { FloatArray(11) }
            val stride = segs + 1
            for (ir in 0..rings) {
                val v = ir.toFloat() / rings
                val phi = (v - 0.5f) * PI.toFloat()
                val cp = cos(phi); val sp = sin(phi)
                val ao = aoMin + (sp * 0.5f + 0.5f) * (1.03f - aoMin)
                for (iseg in 0..segs) {
                    val u = iseg.toFloat() / segs
                    val theta = u * TWO_PI
                    val ct = cos(theta); val st = sin(theta)
                    val lnx = cp * ct; val lny = sp; val lnz = cp * st
                    val out = grid[ir * stride + iseg]
                    out[0] = cx + lnx * rx; out[1] = cy + lny * ry; out[2] = cz + lnz * rz
                    out[3] = lnx; out[4] = lny; out[5] = lnz
                    out[6] = u * 1.4f; out[7] = v * 1.4f + vo
                    out[8] = lr * ao; out[9] = lg * ao; out[10] = lb * ao
                }
            }
            for (ir in 0 until rings) {
                for (iseg in 0 until segs) {
                    val v0 = grid[ir * stride + iseg]
                    val v1 = grid[ir * stride + iseg + 1]
                    val v2 = grid[(ir + 1) * stride + iseg]
                    val v3 = grid[(ir + 1) * stride + iseg + 1]
                    addTriRaw(isFeather, v0, v2, v1)
                    addTriRaw(isFeather, v1, v2, v3)
                }
            }
        }

        private fun addRod(
            isFeather: Boolean,
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            r0: Float, r1: Float,
            segs: Int,
            r0Col: Float, g0Col: Float, b0Col: Float,
            r1Col: Float = r0Col, g1Col: Float = g0Col, b1Col: Float = b0Col,
            cap0: Boolean = false, cap1: Boolean = false
        ) {
            val dx = x1 - x0; val dy = y1 - y0; val dz = z1 - z0
            val len = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(1e-4f)
            val tx = dx / len; val ty = dy / len; val tz = dz / len
            val refX = if (abs(ty) < 0.9f) 0f else 1f
            val refY = if (abs(ty) < 0.9f) 1f else 0f
            var ux = -tz * refY
            var uy = tz * refX
            var uz = tx * refY - ty * refX
            val uLen = sqrt(ux * ux + uy * uy + uz * uz).coerceAtLeast(1e-4f)
            ux /= uLen; uy /= uLen; uz /= uLen
            val vx = ty * uz - tz * uy
            val vy = tz * ux - tx * uz
            val vz = tx * uy - ty * ux

            val lr0 = lin(r0Col); val lg0 = lin(g0Col); val lb0 = lin(b0Col)
            val lr1 = lin(r1Col); val lg1 = lin(g1Col); val lb1 = lin(b1Col)
            val vo = uvBoneOffsetV
            val ring0 = Array(segs + 1) { FloatArray(11) }
            val ring1 = Array(segs + 1) { FloatArray(11) }
            for (i in 0..segs) {
                val frac = i.toFloat() / segs
                val a = frac * TWO_PI
                val ca = cos(a); val sa = sin(a)
                val nx = ux * ca + vx * sa
                val ny = uy * ca + vy * sa
                val nz = uz * ca + vz * sa
                val ao = 0.78f + (ny * 0.5f + 0.5f) * 0.24f
                val v0 = ring0[i]
                v0[0] = x0 + nx * r0; v0[1] = y0 + ny * r0; v0[2] = z0 + nz * r0
                v0[3] = nx; v0[4] = ny; v0[5] = nz
                v0[6] = frac; v0[7] = vo
                v0[8] = lr0 * ao; v0[9] = lg0 * ao; v0[10] = lb0 * ao

                val v1 = ring1[i]
                v1[0] = x1 + nx * r1; v1[1] = y1 + ny * r1; v1[2] = z1 + nz * r1
                v1[3] = nx; v1[4] = ny; v1[5] = nz
                v1[6] = frac; v1[7] = 1.0f + vo
                v1[8] = lr1 * ao; v1[9] = lg1 * ao; v1[10] = lb1 * ao
            }
            for (i in 0 until segs) {
                addTriRaw(isFeather, ring0[i], ring0[i + 1], ring1[i + 1])
                addTriRaw(isFeather, ring0[i], ring1[i + 1], ring1[i])
            }
            if (cap0 && r0 > 0.002f) {
                val c0 = floatArrayOf(x0, y0, z0, -tx, -ty, -tz, 0.5f, 0.5f + vo, lr0 * 0.85f, lg0 * 0.85f, lb0 * 0.85f)
                for (i in 0 until segs) addTriRaw(isFeather, c0, ring0[i + 1], ring0[i])
            }
            if (cap1 && r1 > 0.002f) {
                val c1 = floatArrayOf(x1, y1, z1, tx, ty, tz, 0.5f, 0.5f + vo, lr1 * 0.92f, lg1 * 0.92f, lb1 * 0.92f)
                for (i in 0 until segs) addTriRaw(isFeather, c1, ring1[i], ring1[i + 1])
            }
        }

        private fun plumageColor(
            breed: WorldPoultryFarmBuilder.ChickenBreed,
            zNorm: Float, // 0 = rear vent, 1 = front breast
            ang: Float,   // radial angle (PI/2 = top back, -PI/2 = bottom keel)
            px: Float, py: Float, pz: Float
        ): FloatArray {
            val isTop = sin(ang)
            return when (breed) {
                WorldPoultryFarmBuilder.ChickenBreed.ROOSTER -> {
                    // Proud multi-colored Old World rooster: deep slate-green breast, burnished chestnut saddle, golden-copper cape
                    when {
                        zNorm > 0.72f -> floatArrayOf(0.86f, 0.44f, 0.14f) // fiery copper-gold front hackle transition
                        isTop > 0.25f -> floatArrayOf(0.76f, 0.26f, 0.10f) // rich mahogany-russet saddle back
                        isTop < -0.15f -> floatArrayOf(0.14f, 0.20f, 0.19f) // glossy dark emerald-charcoal breast/belly
                        else -> floatArrayOf(0.46f, 0.19f, 0.12f) // deep chestnut flank
                    }
                }
                WorldPoultryFarmBuilder.ChickenBreed.WHITE_HEN -> {
                    // Sunlit snowy-ivory Leghorn with delicate warm cream breast glow
                    val cream = (0.5f - isTop * 0.5f) * 0.06f
                    floatArrayOf(0.98f - cream * 0.2f, 0.96f - cream * 0.4f, 0.90f - cream)
                }
                WorldPoultryFarmBuilder.ChickenBreed.RED_HEN -> {
                    // Warm Rhode Island Red: rich russet-chestnut back, lighter warm cinnamon breast, dark mahogany rear
                    val rearDark = (1f - zNorm).coerceIn(0f, 1f) * 0.26f
                    val bellyWarm = (-isTop).coerceIn(0f, 1f) * 0.12f
                    floatArrayOf(
                        (0.76f - rearDark + bellyWarm).coerceIn(0.32f, 0.92f),
                        (0.36f - rearDark * 0.65f + bellyWarm * 0.75f).coerceIn(0.14f, 0.58f),
                        (0.16f - rearDark * 0.40f + bellyWarm * 0.45f).coerceIn(0.08f, 0.30f)
                    )
                }
                WorldPoultryFarmBuilder.ChickenBreed.SPECKLED_HEN -> {
                    // Heritage Barred Plymouth Rock: crisp alternating charcoal-slate & creamy-white feather barring!
                    val stripeWave = sin(pz * 52f + abs(px) * 18f + py * 24f)
                    if (stripeWave > 0.08f) {
                        floatArrayOf(0.90f, 0.89f, 0.85f)
                    } else {
                        floatArrayOf(0.24f, 0.25f, 0.28f)
                    }
                }
                WorldPoultryFarmBuilder.ChickenBreed.CHICK -> {
                    // Fluffy golden-yellow downy chick with sunlit buttercup crown & warm amber belly
                    val warm = (-isTop).coerceIn(0f, 1f) * 0.08f
                    floatArrayOf(1.00f, 0.87f - warm * 0.5f, 0.26f - warm * 0.3f)
                }
            }
        }

        fun sculptCanonicalChicken(breed: WorldPoultryFarmBuilder.ChickenBreed) {
            val isRooster = breed == WorldPoultryFarmBuilder.ChickenBreed.ROOSTER
            val isChick = breed == WorldPoultryFarmBuilder.ChickenBreed.CHICK

            // =================================================================
            // BAND 0: 12-STATION x 16-SEGMENT SCULPTED ANATOMICAL AVIAN TORSO
            // =================================================================
            uvBoneOffsetV = 0f
            // Stations from rear vent (z=-0.24) to prominent plump keel breast (z=+0.24)
            // [z, yCenter, rxWidth, ryTop, ryBot]
            val stations = if (isChick) {
                arrayOf(
                    floatArrayOf(-0.19f, 0.34f, 0.025f, 0.025f, 0.025f),
                    floatArrayOf(-0.16f, 0.33f, 0.095f, 0.088f, 0.082f),
                    floatArrayOf(-0.10f, 0.32f, 0.142f, 0.125f, 0.122f),
                    floatArrayOf(-0.02f, 0.31f, 0.162f, 0.135f, 0.138f),
                    floatArrayOf( 0.06f, 0.32f, 0.155f, 0.132f, 0.134f),
                    floatArrayOf( 0.13f, 0.33f, 0.122f, 0.108f, 0.105f),
                    floatArrayOf( 0.18f, 0.34f, 0.055f, 0.050f, 0.048f),
                    floatArrayOf( 0.20f, 0.34f, 0.015f, 0.015f, 0.015f)
                )
            } else {
                val breastBoost = if (isRooster) 1.12f else 1.04f
                arrayOf(
                    floatArrayOf(-0.25f, 0.39f, 0.022f, 0.024f, 0.022f),
                    floatArrayOf(-0.21f, 0.38f, 0.085f, 0.078f, 0.076f),
                    floatArrayOf(-0.15f, 0.36f, 0.132f, 0.108f, 0.118f),
                    floatArrayOf(-0.08f, 0.35f, 0.160f, 0.118f, 0.145f),
                    floatArrayOf( 0.00f, 0.35f, 0.172f, 0.122f, 0.156f),
                    floatArrayOf( 0.08f, 0.36f, 0.168f * breastBoost, 0.126f, 0.152f * breastBoost),
                    floatArrayOf( 0.15f, 0.38f, 0.146f * breastBoost, 0.122f, 0.134f * breastBoost),
                    floatArrayOf( 0.21f, 0.40f, 0.104f * breastBoost, 0.095f, 0.096f * breastBoost),
                    floatArrayOf( 0.25f, 0.41f, 0.052f, 0.048f, 0.046f),
                    floatArrayOf( 0.27f, 0.41f, 0.016f, 0.016f, 0.016f)
                )
            }
            val nSt = stations.size
            val rSegs = 16
            val ringStride = rSegs + 1
            val grid = Array(nSt * ringStride) { FloatArray(11) }
            for (si in 0 until nSt) {
                val st = stations[si]
                val z = st[0]; val yc = st[1]; val rx = st[2]; val ryT = st[3]; val ryB = st[4]
                val zNorm = si.toFloat() / (nSt - 1)
                for (ri in 0..rSegs) {
                    val u = ri.toFloat() / rSegs
                    val ang = u * TWO_PI
                    val ca = cos(ang); val sa = sin(ang)
                    val ry = if (sa >= 0f) ryT else ryB
                    val px = ca * rx
                    val py = yc + sa * ry
                    var nx = ca / rx.coerceAtLeast(0.01f)
                    var ny = sa / ry.coerceAtLeast(0.01f)
                    var nz = (zNorm - 0.5f) * 0.45f
                    val nl = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-4f)
                    nx /= nl; ny /= nl; nz /= nl
                    val col = plumageColor(breed, zNorm, ang, px, py, z)
                    val ao = 0.72f + (ny * 0.5f + 0.5f) * 0.31f
                    val v = grid[si * ringStride + ri]
                    v[0] = px; v[1] = py; v[2] = z
                    v[3] = nx; v[4] = ny; v[5] = nz
                    v[6] = u * 1.8f; v[7] = zNorm * 1.8f
                    v[8] = lin(col[0]) * ao; v[9] = lin(col[1]) * ao; v[10] = lin(col[2]) * ao
                }
            }
            for (si in 0 until nSt - 1) {
                for (ri in 0 until rSegs) {
                    val v0 = grid[si * ringStride + ri]
                    val v1 = grid[si * ringStride + ri + 1]
                    val v2 = grid[(si + 1) * ringStride + ri]
                    val v3 = grid[(si + 1) * ringStride + ri + 1]
                    addTriRaw(true, v0, v1, v2)
                    addTriRaw(true, v1, v3, v2)
                }
            }

            // =================================================================
            // BANDS 1 & 2: LEFT & RIGHT ARTICULATED AVIAN LEGS + 3-TOED FEET
            // =================================================================
            val legCol = when (breed) {
                WorldPoultryFarmBuilder.ChickenBreed.ROOSTER -> floatArrayOf(0.92f, 0.72f, 0.22f)
                WorldPoultryFarmBuilder.ChickenBreed.SPECKLED_HEN -> floatArrayOf(0.84f, 0.74f, 0.52f)
                WorldPoultryFarmBuilder.ChickenBreed.CHICK -> floatArrayOf(0.98f, 0.64f, 0.18f)
                else -> floatArrayOf(0.94f, 0.76f, 0.26f)
            }
            val thighCol = plumageColor(breed, 0.45f, -0.6f, 0.1f, 0.24f, 0f)
            for (li in 0 until 2) {
                uvBoneOffsetV = if (li == 0) 10f else 20f
                val side = if (li == 0) -1f else 1f
                val hipX = side * (if (isChick) 0.065f else 0.082f)
                val hipY = if (isChick) 0.23f else 0.27f
                val hockY = if (isChick) 0.12f else 0.145f
                val hockZ = -0.042f
                val footZ = 0.015f

                // Feathered upper drumstick thigh tapering cleanly to the backward intertarsal ankle joint
                addRod(
                    true,
                    hipX, hipY, -0.008f,
                    hipX * 0.96f, hockY + 0.01f, hockZ,
                    if (isChick) 0.036f else 0.052f, if (isChick) 0.016f else 0.022f, 7,
                    thighCol[0], thighCol[1], thighCol[2],
                    thighCol[0] * 0.92f, thighCol[1] * 0.92f, thighCol[2] * 0.92f,
                    cap0 = true, cap1 = true
                )
                // Slender golden-scaled avian tarsus (shin) descending forward to the foot!
                val shinR = if (isChick) 0.012f else if (isRooster) 0.018f else 0.015f
                addRod(
                    false,
                    hipX * 0.96f, hockY + 0.01f, hockZ,
                    hipX * 0.94f, 0.018f, footZ,
                    shinR, shinR * 0.92f, 6,
                    legCol[0], legCol[1], legCol[2], cap0 = true, cap1 = true
                )
                // Rooster backward heel spur!
                if (isRooster) {
                    addRod(
                        false,
                        hipX * 0.95f, 0.065f, -0.005f,
                        hipX * 0.90f, 0.052f, -0.055f,
                        0.011f, 0.003f, 5,
                        0.92f, 0.86f, 0.72f, cap1 = true
                    )
                }
                // 3 Splayed Forward Toes + Rear Hallux Toe planted solidly at y = 0.008!
                val fx = hipX * 0.94f
                val toeLen = if (isChick) 0.052f else if (isRooster) 0.095f else 0.082f
                val toeR = shinR * 0.62f
                for (tAng in floatArrayOf(-0.46f, 0.0f, 0.46f)) {
                    val tx = fx + sin(tAng) * toeLen
                    val tz = footZ + cos(tAng) * toeLen
                    addRod(false, fx, 0.014f, footZ, tx, 0.007f, tz, toeR, toeR * 0.45f, 5, legCol[0], legCol[1], legCol[2], cap1 = true)
                }
                // Rear stabilizing hallux toe
                addRod(false, fx, 0.015f, footZ, fx, 0.008f, footZ - toeLen * 0.56f, toeR * 0.9f, toeR * 0.4f, 5, legCol[0], legCol[1], legCol[2], cap1 = true)
            }

            // =================================================================
            // BANDS 3 & 4: LEFT & RIGHT LAYERED FOLDED WINGS (FLAPPABLE!)
            // =================================================================
            val wingColTop = when (breed) {
                WorldPoultryFarmBuilder.ChickenBreed.ROOSTER -> floatArrayOf(0.84f, 0.34f, 0.12f)
                WorldPoultryFarmBuilder.ChickenBreed.WHITE_HEN -> floatArrayOf(0.99f, 0.97f, 0.91f)
                WorldPoultryFarmBuilder.ChickenBreed.RED_HEN -> floatArrayOf(0.68f, 0.28f, 0.12f)
                WorldPoultryFarmBuilder.ChickenBreed.SPECKLED_HEN -> floatArrayOf(0.42f, 0.43f, 0.46f)
                WorldPoultryFarmBuilder.ChickenBreed.CHICK -> floatArrayOf(0.98f, 0.84f, 0.22f)
            }
            val wingColTip = when (breed) {
                WorldPoultryFarmBuilder.ChickenBreed.ROOSTER -> floatArrayOf(0.10f, 0.24f, 0.22f) // iridescent green-black wingbar!
                WorldPoultryFarmBuilder.ChickenBreed.WHITE_HEN -> floatArrayOf(0.92f, 0.90f, 0.84f)
                WorldPoultryFarmBuilder.ChickenBreed.RED_HEN -> floatArrayOf(0.28f, 0.12f, 0.08f) // dark mahogany primaries
                WorldPoultryFarmBuilder.ChickenBreed.SPECKLED_HEN -> floatArrayOf(0.86f, 0.85f, 0.82f)
                WorldPoultryFarmBuilder.ChickenBreed.CHICK -> floatArrayOf(0.96f, 0.80f, 0.20f)
            }
            for (wi in 0 until 2) {
                uvBoneOffsetV = if (wi == 0) 30f else 40f
                val side = if (wi == 0) -1f else 1f
                if (isChick) {
                    // Cute stubby fluffy downy chick wings
                    addEllipsoid(true, side * 0.145f, 0.33f, -0.01f, 0.036f, 0.056f, 0.092f, 4, 6, wingColTop[0], wingColTop[1], wingColTop[2])
                } else {
                    // Rounded upper wing covert shell hugging the flank
                    addEllipsoid(true, side * 0.165f, 0.38f, 0.01f, 0.044f, 0.088f, 0.165f, 5, 8, wingColTop[0], wingColTop[1], wingColTop[2])
                    // 4 layered overlapping primary wing-feather blades extending toward the rump!
                    for (fi in 0 until 4) {
                        val frac = fi / 3f
                        val xOut = side * (0.186f - frac * 0.022f)
                        val yTop = 0.405f - frac * 0.026f
                        val yBot = 0.315f - frac * 0.022f
                        val zFront = 0.06f - frac * 0.045f
                        val zBack = -0.15f - frac * 0.052f
                        val c0 = if (fi % 2 == 0) wingColTop else wingColTip
                        addDoubleSidedQuad(
                            true,
                            xOut, yTop, zFront,
                            xOut, yBot, zFront - 0.02f,
                            xOut * 0.86f, yBot + 0.025f, zBack,
                            xOut * 0.88f, yTop - 0.015f, zBack + 0.02f,
                            c0[0], c0[1], c0[2],
                            wingColTip[0], wingColTip[1], wingColTip[2]
                        )
                    }
                }
            }

            // =================================================================
            // BAND 5: FANNED UPRIGHT TAIL FEATHERS / ROOSTER ARCHED SICKLE PLUMES
            // =================================================================
            uvBoneOffsetV = 50f
            if (isChick) {
                // Cute fluffy upturned golden chick tail tuft
                addRod(true, 0f, 0.34f, -0.16f, 0f, 0.42f, -0.24f, 0.045f, 0.016f, 6, 1.00f, 0.88f, 0.28f, cap1 = true)
            } else if (isRooster) {
                // Majestic cascading fountain of 9 arched iridescent emerald-teal & midnight-blue sickle tail plumes!
                val plumeSpecs = arrayOf(
                    // [xSpread, archHeight, backReach, dropTipY, width, r, g, b]
                    floatArrayOf( 0.00f, 0.74f, -0.44f, 0.48f, 0.042f, 0.08f, 0.32f, 0.28f),
                    floatArrayOf(-0.04f, 0.70f, -0.42f, 0.44f, 0.038f, 0.10f, 0.24f, 0.34f),
                    floatArrayOf( 0.04f, 0.70f, -0.42f, 0.44f, 0.038f, 0.10f, 0.24f, 0.34f),
                    floatArrayOf(-0.08f, 0.64f, -0.39f, 0.40f, 0.036f, 0.12f, 0.28f, 0.24f),
                    floatArrayOf( 0.08f, 0.64f, -0.39f, 0.40f, 0.036f, 0.12f, 0.28f, 0.24f),
                    floatArrayOf(-0.11f, 0.56f, -0.35f, 0.36f, 0.034f, 0.14f, 0.22f, 0.26f),
                    floatArrayOf( 0.11f, 0.56f, -0.35f, 0.36f, 0.034f, 0.14f, 0.22f, 0.26f)
                )
                for (p in plumeSpecs) {
                    val xs = p[0]; val ah = p[1]; val br = p[2]; val ty = p[3]; val hw = p[4]
                    val cr = p[5]; val cg = p[6]; val cb = p[7]
                    val p0x = xs * 0.25f; val p0y = 0.39f; val p0z = -0.21f
                    val p1x = xs * 0.65f; val p1y = ah;    val p1z = -0.31f
                    val p2x = xs;         val p2y = ty;    val p2z = br
                    // 3-segment curved plume blade
                    val segs = 4
                    for (si in 0 until segs) {
                        val t0 = si.toFloat() / segs
                        val t1 = (si + 1).toFloat() / segs
                        fun qx(t: Float) = (1 - t) * (1 - t) * p0x + 2 * (1 - t) * t * p1x + t * t * p2x
                        fun qy(t: Float) = (1 - t) * (1 - t) * p0y + 2 * (1 - t) * t * p1y + t * t * p2y
                        fun qz(t: Float) = (1 - t) * (1 - t) * p0z + 2 * (1 - t) * t * p1z + t * t * p2z
                        val w0 = hw * (1f - t0 * 0.55f)
                        val w1 = hw * (1f - t1 * 0.68f)
                        val ax = qx(t0); val ay = qy(t0); val az = qz(t0)
                        val bx = qx(t1); val by = qy(t1); val bz = qz(t1)
                        addDoubleSidedQuad(
                            true,
                            ax, ay - w0, az,
                            ax, ay + w0, az,
                            bx, by + w1, bz,
                            bx, by - w1, bz,
                            cr * (0.9f + t0 * 0.4f), cg * (0.9f + t0 * 0.4f), cb * (0.9f + t0 * 0.4f),
                            cr * (1.0f + t1 * 0.3f), cg * (1.1f + t1 * 0.3f), cb * (1.0f + t1 * 0.3f)
                        )
                    }
                }
            } else {
                // Classic fanned upright hen tail (7 layered overlapping feather blades!)
                val tailBaseCol = when (breed) {
                    WorldPoultryFarmBuilder.ChickenBreed.WHITE_HEN -> floatArrayOf(0.97f, 0.95f, 0.89f)
                    WorldPoultryFarmBuilder.ChickenBreed.RED_HEN -> floatArrayOf(0.32f, 0.14f, 0.09f)
                    else -> floatArrayOf(0.30f, 0.31f, 0.34f)
                }
                val tailTipCol = when (breed) {
                    WorldPoultryFarmBuilder.ChickenBreed.WHITE_HEN -> floatArrayOf(0.92f, 0.90f, 0.84f)
                    WorldPoultryFarmBuilder.ChickenBreed.RED_HEN -> floatArrayOf(0.20f, 0.09f, 0.07f)
                    else -> floatArrayOf(0.86f, 0.85f, 0.82f)
                }
                for (ti in -3..3) {
                    val spread = ti * 0.028f
                    val rise = 0.57f - abs(ti) * 0.022f
                    val reach = -0.35f + abs(ti) * 0.015f
                    val c0 = if ((ti and 1) == 0) tailBaseCol else tailTipCol
                    addDoubleSidedQuad(
                        true,
                        spread * 0.35f - 0.018f, 0.38f, -0.21f,
                        spread * 0.35f + 0.018f, 0.38f, -0.21f,
                        spread + 0.026f, rise, reach,
                        spread - 0.026f, rise, reach,
                        c0[0], c0[1], c0[2],
                        tailTipCol[0], tailTipCol[1], tailTipCol[2]
                    )
                }
            }

            // =================================================================
            // BAND 6: NECK, HEAD, CURVED BEAK, GLOSSY EYES, SCARLET COMB & WATTLES
            // =================================================================
            uvBoneOffsetV = 60f
            val neckCol = when (breed) {
                WorldPoultryFarmBuilder.ChickenBreed.ROOSTER -> floatArrayOf(0.94f, 0.52f, 0.14f) // glowing burnished gold-orange hackles!
                WorldPoultryFarmBuilder.ChickenBreed.WHITE_HEN -> floatArrayOf(0.99f, 0.97f, 0.92f)
                WorldPoultryFarmBuilder.ChickenBreed.RED_HEN -> floatArrayOf(0.82f, 0.39f, 0.16f)
                WorldPoultryFarmBuilder.ChickenBreed.SPECKLED_HEN -> floatArrayOf(0.76f, 0.76f, 0.74f)
                WorldPoultryFarmBuilder.ChickenBreed.CHICK -> floatArrayOf(1.00f, 0.88f, 0.28f)
            }
            if (isChick) {
                // Adorable large round fluffy golden chick head perched right on the plump body!
                val hx = 0f; val hy = 0.45f; val hz = 0.13f
                addEllipsoid(true, hx, hy, hz, 0.108f, 0.102f, 0.112f, 6, 10, 1.00f, 0.89f, 0.29f, aoMin = 0.80f)
                // Petite warm orange chick beak (upper + lower cone)
                addRod(false, 0f, hy - 0.008f, hz + 0.095f, 0f, hy - 0.016f, hz + 0.155f, 0.022f, 0.003f, 6, 0.98f, 0.58f, 0.14f, cap1 = true)
                // Oversized expressive glossy black chick eyes with bright white specular catchlights!
                for (sx in floatArrayOf(-1f, 1f)) {
                    addEllipsoid(false, sx * 0.086f, hy + 0.016f, hz + 0.056f, 0.022f, 0.022f, 0.022f, 4, 6, 0.04f, 0.04f, 0.05f, aoMin = 0.95f)
                    addEllipsoid(false, sx * 0.098f, hy + 0.024f, hz + 0.068f, 0.008f, 0.008f, 0.008f, 3, 5, 1.00f, 1.00f, 1.00f, aoMin = 1.0f)
                }
            } else {
                // Graceful S-curved feathered avian neck rising from breast (0, 0.41, 0.15) to head!
                val neckTopY = if (isRooster) 0.65f else 0.59f
                val neckTopZ = if (isRooster) 0.24f else 0.23f
                addRod(
                    true,
                    0f, 0.41f, 0.14f,
                    0f, (0.41f + neckTopY) * 0.52f, 0.21f,
                    if (isRooster) 0.105f else 0.088f, if (isRooster) 0.078f else 0.068f, 9,
                    neckCol[0] * 0.94f, neckCol[1] * 0.92f, neckCol[2] * 0.90f,
                    neckCol[0], neckCol[1], neckCol[2], cap0 = true
                )
                addRod(
                    true,
                    0f, (0.41f + neckTopY) * 0.52f, 0.21f,
                    0f, neckTopY, neckTopZ,
                    if (isRooster) 0.078f else 0.068f, 0.054f, 9,
                    neckCol[0], neckCol[1], neckCol[2], cap1 = true
                )
                // Sculpted avian cranium & rounded cheeks
                val hy = neckTopY + 0.02f; val hz = neckTopZ + 0.02f
                val headR = if (isRooster) 0.072f else 0.064f
                addEllipsoid(true, 0f, hy, hz, headR * 0.88f, headR * 0.96f, headR * 1.12f, 6, 10, neckCol[0], neckCol[1], neckCol[2], aoMin = 0.78f)

                // Sharp Curved Golden-Ochre Upper & Lower Beak (detail pass!)
                val bkBaseZ = hz + headR * 0.92f
                addRod(false, 0f, hy + 0.004f, bkBaseZ, 0f, hy - 0.018f, bkBaseZ + 0.088f, 0.022f, 0.003f, 6, 0.94f, 0.72f, 0.20f, 0.84f, 0.60f, 0.14f, cap1 = true)
                addRod(false, 0f, hy - 0.012f, bkBaseZ - 0.004f, 0f, hy - 0.024f, bkBaseZ + 0.066f, 0.017f, 0.003f, 5, 0.86f, 0.64f, 0.18f, cap1 = true)

                // Expressive Glossy Dark Eyes + Amber Iris Ring + Crisp White Specular Catchlight
                for (sx in floatArrayOf(-1f, 1f)) {
                    addEllipsoid(false, sx * headR * 0.74f, hy + 0.014f, hz + 0.028f, 0.017f, 0.017f, 0.017f, 4, 6, 0.78f, 0.44f, 0.12f, aoMin = 0.90f)
                    addEllipsoid(false, sx * headR * 0.82f, hy + 0.015f, hz + 0.032f, 0.012f, 0.012f, 0.012f, 4, 6, 0.03f, 0.03f, 0.04f, aoMin = 0.95f)
                    addEllipsoid(false, sx * headR * 0.90f, hy + 0.020f, hz + 0.038f, 0.005f, 0.005f, 0.005f, 3, 4, 1.00f, 1.00f, 1.00f, aoMin = 1.0f)
                }

                // Bright Scarlet Serrated Multi-Point Comb atop the crown (dramatic 5-point crest on Rooster!)
                val combR = 0.92f; val combG = 0.12f; val combB = 0.10f
                val points = if (isRooster) 5 else 4
                val combH = if (isRooster) 0.088f else 0.048f
                val flopX = if (breed == WorldPoultryFarmBuilder.ChickenBreed.WHITE_HEN) 0.018f else 0f
                // Base fleshy ridge of comb
                addEllipsoid(false, flopX * 0.4f, hy + headR * 0.85f, hz + 0.005f, 0.015f, combH * 0.38f, 0.068f, 4, 6, combR, combG, combB, aoMin = 0.82f)
                for (pi in 0 until points) {
                    val t = pi.toFloat() / (points - 1) - 0.5f
                    val cz = hz + 0.052f - (pi.toFloat() / (points - 1)) * 0.115f
                    val arch = 1.0f - abs(t) * 0.48f
                    val hPt = combH * arch
                    addRod(
                        false,
                        flopX * 0.4f, hy + headR * 0.78f, cz,
                        flopX, hy + headR * 0.78f + hPt, cz - 0.008f,
                        if (isRooster) 0.016f else 0.012f, 0.006f, 5,
                        combR, combG, combB, 0.98f, 0.18f, 0.14f, cap1 = true
                    )
                }

                // Twin Hanging Scarlet Wattles beneath the lower beak & throat!
                val wattleLen = if (isRooster) 0.072f else 0.038f
                for (sx in floatArrayOf(-1f, 1f)) {
                    addEllipsoid(
                        false,
                        sx * 0.022f, hy - headR * 0.58f - wattleLen * 0.35f, hz + 0.052f,
                        if (isRooster) 0.018f else 0.012f, wattleLen * 0.62f, if (isRooster) 0.022f else 0.015f,
                        4, 6, 0.90f, 0.11f, 0.10f, aoMin = 0.80f
                    )
                }
            }

            uvBoneOffsetV = 0f
        }

        fun build(): ChickenUnitMesh = ChickenUnitMesh(
            featherVerts = featherArr.copyOf(featherVerts * VERTEX_FLOATS),
            detailVerts = detailArr.copyOf(detailVerts * VERTEX_FLOATS)
        )
    }
}
