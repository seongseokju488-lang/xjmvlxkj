package com.example.anno3d

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class CowUnitMesh(
    val hideVerts: FloatArray,
    val detailVerts: FloatArray
)

/**
 * Hyper-Detailed Anatomical 3D Bovine Unit Mesh Sculptor for 60fps GPU Skeletal Animation.
 *
 * Produces 5 canonical unit-scale (standing shoulder height ~1.34m) bone-tagged breed meshes:
 *   - HOLSTEIN (Black-and-white dairy cow with organic island patches, white blaze, sculpted 4-teat udder & curved horns)
 *   - BROWN_SWISS (Alpine fawn-taupe dairy cow with dark dorsal stripe, pale mealy muzzle ring & 4-teat udder)
 *   - HEREFORD_BULL (Massive broad-shouldered mahogany-red horned bull with arched neck crest, white face, white dewlap & stockings)
 *   - HOLSTEIN_CALF & BROWN_CALF (Long-legged youthful proportions, larger curious eyes & soft ears, no horns)
 *
 * UV Bone Band Layout (vOffset = band * 10f; decoded in MAIN_VS via `floor(aUv.y * 0.1 + 0.05)`):
 *   Band 0 ( 0.. 8): 16-station x 22-segment anatomical torso, withers, angular hooks/pins, brisket dewlap & udder
 *   Band 1 (10..18): Front-Left jointed leg (shoulder -> carpal knee -> cannon -> fetlock -> split cloven hoof & dewclaws)
 *   Band 2 (20..28): Front-Right jointed leg
 *   Band 3 (30..38): Rear-Left jointed leg (muscular thigh -> angled hock -> cannon -> fetlock -> split cloven hoof & dewclaws)
 *   Band 4 (40..48): Rear-Right jointed leg
 *   Band 5 (50..58): Sculpted muscular neck + dewlap, bovine skull, moist rhinarium muzzle, nostrils, eyes & 4-seg curved horns
 *   Band 6 (60..68): Multi-panel cupped bovine ears (furry outer pinna + concave rosy inner ear)
 *   Band 7 (70..78): Long 8-segment rope tail + lush multi-lock sculpted tail switch (fly-whisk)
 *   Band 8 (80..88): Articulated lower mandible / chin for authentic rumination (cud-chewing)
 */
object LivingCowMeshBuilder {

    private const val VERTEX_FLOATS = 11
    private const val TWO_PI = (PI * 2.0).toFloat()

    private fun lin(c: Float): Float = c.coerceIn(0f, 1f).pow(2.2f)

    private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    fun buildLivingCowUnitMeshes(): Array<CowUnitMesh> {
        val breeds = WorldCattleRanchBuilder.CowBreed.values()
        return Array(breeds.size) { i ->
            val b = UnitBuilder()
            b.sculptCanonicalCow(breeds[i])
            b.build()
        }
    }

    private class UnitBuilder {
        private var hideArr = FloatArray(16384 * VERTEX_FLOATS)
        private var hideVerts = 0
        private var detailArr = FloatArray(8192 * VERTEX_FLOATS)
        private var detailVerts = 0
        private var uvBoneOffsetV = 0f

        private fun ensureHide(addV: Int) {
            val need = (hideVerts + addV) * VERTEX_FLOATS
            if (need > hideArr.size) {
                var next = hideArr.size * 2
                while (next < need) next *= 2
                hideArr = hideArr.copyOf(next)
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
            isHide: Boolean,
            px: Float, py: Float, pz: Float,
            nx: Float, ny: Float, nz: Float,
            u: Float, v: Float,
            lr: Float, lg: Float, lb: Float
        ) {
            if (isHide) {
                ensureHide(1)
                var o = hideVerts * VERTEX_FLOATS
                hideArr[o++] = px; hideArr[o++] = py; hideArr[o++] = pz
                hideArr[o++] = nx; hideArr[o++] = ny; hideArr[o++] = nz
                hideArr[o++] = u; hideArr[o++] = v
                hideArr[o++] = lr; hideArr[o++] = lg; hideArr[o] = lb
                hideVerts++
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

        private fun addTriRaw(
            isHide: Boolean,
            v0: FloatArray, v1: FloatArray, v2: FloatArray
        ) {
            emitVert(isHide, v0[0], v0[1], v0[2], v0[3], v0[4], v0[5], v0[6], v0[7], v0[8], v0[9], v0[10])
            emitVert(isHide, v1[0], v1[1], v1[2], v1[3], v1[4], v1[5], v1[6], v1[7], v1[8], v1[9], v1[10])
            emitVert(isHide, v2[0], v2[1], v2[2], v2[3], v2[4], v2[5], v2[6], v2[7], v2[8], v2[9], v2[10])
        }

        private fun addQuad(
            isHide: Boolean,
            ax: Float, ay: Float, az: Float, au: Float, av: Float,
            bx: Float, by: Float, bz: Float, bu: Float, bv: Float,
            cx: Float, cy: Float, cz: Float, cu: Float, cv: Float,
            dx: Float, dy: Float, dz: Float, du: Float, dv: Float,
            r: Float, g: Float, b: Float,
            aoA: Float = 1f, aoB: Float = 1f, aoC: Float = 1f, aoD: Float = 1f
        ) {
            val ux = bx - ax; val uy = by - ay; val uz = bz - az
            val vx = cx - ax; val vy = cy - ay; val vz = cz - az
            var nx = uy * vz - uz * vy
            var ny = uz * vx - ux * vz
            var nz = ux * vy - uy * vx
            val len = sqrt(nx * nx + ny * ny + nz * nz)
            if (len > 1e-6f) { nx /= len; ny /= len; nz /= len } else { ny = 1f }
            val lr = lin(r); val lg = lin(g); val lb = lin(b)
            val vo = uvBoneOffsetV
            emitVert(isHide, ax, ay, az, nx, ny, nz, au, av + vo, lr * aoA, lg * aoA, lb * aoA)
            emitVert(isHide, bx, by, bz, nx, ny, nz, bu, bv + vo, lr * aoB, lg * aoB, lb * aoB)
            emitVert(isHide, cx, cy, cz, nx, ny, nz, cu, cv + vo, lr * aoC, lg * aoC, lb * aoC)
            emitVert(isHide, ax, ay, az, nx, ny, nz, au, av + vo, lr * aoA, lg * aoA, lb * aoA)
            emitVert(isHide, cx, cy, cz, nx, ny, nz, cu, cv + vo, lr * aoC, lg * aoC, lb * aoC)
            emitVert(isHide, dx, dy, dz, nx, ny, nz, du, dv + vo, lr * aoD, lg * aoD, lb * aoD)
        }

        private fun addEllipsoid(
            isHide: Boolean,
            cx: Float, cy: Float, cz: Float,
            rx: Float, ry: Float, rz: Float,
            rings: Int, segs: Int,
            r: Float, g: Float, b: Float,
            aoMin: Float = 0.72f
        ) {
            val lr = lin(r); val lg = lin(g); val lb = lin(b)
            val vo = uvBoneOffsetV
            val grid = Array((rings + 1) * (segs + 1)) { FloatArray(11) }
            val stride = segs + 1
            for (ir in 0..rings) {
                val v = ir.toFloat() / rings
                val phi = (v - 0.5f) * PI.toFloat()
                val cp = cos(phi); val sp = sin(phi)
                val ao = aoMin + (sp * 0.5f + 0.5f) * (1.02f - aoMin)
                for (iseg in 0..segs) {
                    val u = iseg.toFloat() / segs
                    val theta = u * TWO_PI
                    val ct = cos(theta); val st = sin(theta)
                    val lnx = cp * ct; val lny = sp; val lnz = cp * st
                    val out = grid[ir * stride + iseg]
                    out[0] = cx + lnx * rx; out[1] = cy + lny * ry; out[2] = cz + lnz * rz
                    out[3] = lnx; out[4] = lny; out[5] = lnz
                    out[6] = u * 1.6f; out[7] = v * 1.6f + vo
                    out[8] = lr * ao; out[9] = lg * ao; out[10] = lb * ao
                }
            }
            for (ir in 0 until rings) {
                for (iseg in 0 until segs) {
                    val v0 = grid[ir * stride + iseg]
                    val v1 = grid[ir * stride + iseg + 1]
                    val v2 = grid[(ir + 1) * stride + iseg]
                    val v3 = grid[(ir + 1) * stride + iseg + 1]
                    addTriRaw(isHide, v0, v2, v1)
                    addTriRaw(isHide, v1, v2, v3)
                }
            }
        }

        private fun addRod(
            isHide: Boolean,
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
                val ao = 0.74f + (ny * 0.5f + 0.5f) * 0.28f
                val vA = ring0[i]
                vA[0] = x0 + nx * r0; vA[1] = y0 + ny * r0; vA[2] = z0 + nz * r0
                vA[3] = nx; vA[4] = ny; vA[5] = nz
                vA[6] = frac * 1.2f; vA[7] = 1.2f + vo
                vA[8] = lr0 * ao; vA[9] = lg0 * ao; vA[10] = lb0 * ao

                val vB = ring1[i]
                vB[0] = x1 + nx * r1; vB[1] = y1 + ny * r1; vB[2] = z1 + nz * r1
                vB[3] = nx; vB[4] = ny; vB[5] = nz
                vB[6] = frac * 1.2f; vB[7] = 0.0f + vo
                vB[8] = lr1 * ao; vB[9] = lg1 * ao; vB[10] = lb1 * ao
            }
            for (i in 0 until segs) {
                addTriRaw(isHide, ring0[i], ring0[i + 1], ring1[i])
                addTriRaw(isHide, ring1[i], ring0[i + 1], ring1[i + 1])
            }
            if (cap0 && r0 > 0.002f) {
                val c0 = floatArrayOf(x0, y0, z0, -tx, -ty, -tz, 0.5f, 0.5f + vo, lr0 * 0.85f, lg0 * 0.85f, lb0 * 0.85f)
                for (i in 0 until segs) addTriRaw(isHide, c0, ring0[i + 1], ring0[i])
            }
            if (cap1 && r1 > 0.002f) {
                val c1 = floatArrayOf(x1, y1, z1, tx, ty, tz, 0.5f, 0.5f + vo, lr1 * 0.90f, lg1 * 0.90f, lb1 * 0.90f)
                for (i in 0 until segs) addTriRaw(isHide, c1, ring1[i], ring1[i + 1])
            }
        }

        /**
         * Evaluates hyper-realistic per-vertex bovine coat pigmentation directly on the smooth
         * anatomical mesh (ZERO protruding sphere spots!).
         */
        private fun evalCowCoatRgb(
            breed: WorldCattleRanchBuilder.CowBreed,
            zNorm: Float, // -1 = tailhead, 0 = mid-ribcage, +1 = shoulder/neck, +1.5 = head/muzzle
            xSide: Float, // -1 = left, +1 = right
            yUp: Float    // -1 = belly/underside, +1 = spine/dorsal
        ): FloatArray {
            // Subtle organic edge warp so Holstein & Hereford markings have authentic hair-line curves
            val warpA = sin(zNorm * 5.2f + yUp * 3.8f + xSide * 2.7f) * 0.11f
            val warpB = cos(zNorm * 9.4f - xSide * 5.1f + yUp * 4.3f) * 0.055f
            val w = warpA + warpB

            return when (breed) {
                WorldCattleRanchBuilder.CowBreed.HOLSTEIN,
                WorldCattleRanchBuilder.CowBreed.HOLSTEIN_CALF -> {
                    val isCalf = (breed == WorldCattleRanchBuilder.CowBreed.HOLSTEIN_CALF)
                    val whiteR = 0.96f; val whiteG = 0.95f; val whiteB = 0.92f
                    val blackR = 0.115f; val blackG = 0.118f; val blackB = 0.132f
                    // Iconic Holstein-Friesian map-like irregular black islands:
                    // 1) Broad asymmetric saddle/ribcage island
                    val dSaddle = hypot((zNorm - 0.04f) * 1.05f, (xSide - 0.36f) * 0.72f) +
                        (yUp - 0.32f) * (yUp - 0.32f) * 0.34f + w
                    val pSaddle = 1f - smoothstep(0.38f, 0.48f, dSaddle)
                    // 2) Left flank & hip island
                    val dHip = hypot((zNorm + 0.56f) * 1.12f, (xSide + 0.42f) * 0.78f) +
                        (yUp - 0.25f) * (yUp - 0.25f) * 0.38f - w * 0.85f
                    val pHip = 1f - smoothstep(0.32f, 0.42f, dHip)
                    // 3) Right rump & tailhead patch
                    val dRump = hypot((zNorm + 0.78f) * 1.25f, (xSide - 0.38f) * 0.90f) +
                        (yUp - 0.38f) * (yUp - 0.38f) * 0.42f + w * 0.7f
                    val pRump = 1f - smoothstep(0.24f, 0.34f, dRump)
                    // 4) Shoulder & upper neck collar patch
                    val dNeck = hypot((zNorm - 0.78f) * 1.15f, (xSide + 0.24f) * 0.80f) +
                        (yUp - 0.22f) * (yUp - 0.22f) * 0.34f + w * 0.9f
                    val pNeck = 1f - smoothstep(0.34f, 0.44f, dNeck)
                    // 5) Calf extra cute shoulder spot
                    val pCalf = if (isCalf) {
                        1f - smoothstep(0.22f, 0.30f, hypot(zNorm - 0.35f, xSide + 0.55f) + w * 0.5f)
                    } else 0f

                    var blackMask = max(max(pSaddle, pHip), max(max(pRump, pNeck), pCalf))
                    // Classic Holstein clean white underline belly!
                    val bellyClean = smoothstep(-0.38f, -0.78f, yUp)
                    blackMask *= (1f - bellyClean * 0.88f)
                    blackMask = blackMask.coerceIn(0f, 1f)

                    // Subtle warm cream-ivory sheen along sunlit dorsal coat & warm grey-tint in shadow
                    val r = whiteR + (blackR - whiteR) * blackMask
                    val g = whiteG + (blackG - whiteG) * blackMask
                    val b = whiteB + (blackB - whiteB) * blackMask
                    floatArrayOf(r, g, b)
                }

                WorldCattleRanchBuilder.CowBreed.BROWN_SWISS,
                WorldCattleRanchBuilder.CowBreed.BROWN_CALF -> {
                    val isCalf = (breed == WorldCattleRanchBuilder.CowBreed.BROWN_CALF)
                    // Authentic Alpine Brown Swiss / Braunvieh: silky mouse-fawn body, darker chestnut
                    // shoulders/back/neck shading, lighter creamy-silver dorsal eel-stripe & pale belly!
                    val baseR = if (isCalf) 0.65f else 0.58f
                    val baseG = if (isCalf) 0.50f else 0.44f
                    val baseB = if (isCalf) 0.37f else 0.32f

                    val darkPoint = smoothstep(0.20f, 0.95f, zNorm) * 0.28f +
                        smoothstep(0.15f, 0.82f, yUp) * 0.16f
                    val eelStripe = (1f - smoothstep(0.05f, 0.26f, abs(xSide))) * smoothstep(0.70f, 0.96f, yUp) * 0.22f
                    val paleBelly = smoothstep(-0.35f, -0.88f, yUp) * 0.36f
                    val dapple = w * 0.18f

                    var r = baseR * (1f - darkPoint) + eelStripe * 0.24f + paleBelly * 0.24f + dapple
                    var g = baseG * (1f - darkPoint * 1.05f) + eelStripe * 0.21f + paleBelly * 0.22f + dapple * 0.85f
                    var b = baseB * (1f - darkPoint * 1.08f) + eelStripe * 0.17f + paleBelly * 0.19f + dapple * 0.70f
                    r = r.coerceIn(0.20f, 0.86f)
                    g = g.coerceIn(0.15f, 0.78f)
                    b = b.coerceIn(0.11f, 0.68f)
                    floatArrayOf(r, g, b)
                }

                WorldCattleRanchBuilder.CowBreed.HEREFORD_BULL -> {
                    // Iconic Hereford Bull: deep rich glossy mahogany-red body with crisp white neck crest,
                    // white brisket dewlap, white underline belly, and darker burnished muscular shoulders!
                    val redR = 0.51f; val redG = 0.205f; val redB = 0.115f
                    val darkShoulder = smoothstep(0.10f, 0.72f, zNorm) * smoothstep(-0.15f, 0.65f, yUp) * 0.22f
                    val mR = redR * (1f - darkShoulder) + w * 0.08f
                    val mG = redG * (1f - darkShoulder * 1.10f) + w * 0.04f
                    val mB = redB * (1f - darkShoulder * 1.10f) + w * 0.02f

                    val whiteR = 0.95f; val whiteG = 0.93f; val whiteB = 0.88f
                    // Crisp Hereford white underline belly & brisket dewlap
                    val whiteBelly = smoothstep(-0.46f + w * 0.4f, -0.64f + w * 0.4f, yUp)
                    // White dorsal crest strip running up the back of the neck
                    val whiteCrest = smoothstep(0.46f, 0.66f, zNorm) *
                        smoothstep(0.66f, 0.86f, yUp) *
                        (1f - smoothstep(0.18f, 0.36f, abs(xSide)))
                    // White throat/chest bib
                    val whiteBib = smoothstep(0.54f, 0.76f, zNorm) * smoothstep(0.05f, -0.22f, yUp)
                    val whiteMask = max(whiteBelly, max(whiteCrest, whiteBib)).coerceIn(0f, 1f)

                    floatArrayOf(
                        mR + (whiteR - mR) * whiteMask,
                        mG + (whiteG - mG) * whiteMask,
                        mB + (whiteB - mB) * whiteMask
                    )
                }
            }
        }

        private fun evalHeadCoatRgb(
            breed: WorldCattleRanchBuilder.CowBreed,
            fNorm: Float, // 0 = poll/back of skull, 1 = muzzle tip
            xSide: Float,
            yUp: Float
        ): FloatArray {
            return when (breed) {
                WorldCattleRanchBuilder.CowBreed.HOLSTEIN,
                WorldCattleRanchBuilder.CowBreed.HOLSTEIN_CALF -> {
                    // Authentic Holstein head: jet-black sides & cheeks with crisp white forehead blaze & white muzzle rim!
                    val whiteR = 0.96f; val whiteG = 0.95f; val whiteB = 0.92f
                    val blackR = 0.115f; val blackG = 0.118f; val blackB = 0.132f
                    val blazeW = if (fNorm < 0.55f) 0.34f else 0.24f
                    val blaze = (1f - smoothstep(blazeW * 0.55f, blazeW, abs(xSide))) *
                        smoothstep(0.10f, 0.42f, yUp) *
                        smoothstep(0.12f, 0.28f, fNorm)
                    val muzzleWhite = smoothstep(0.72f, 0.92f, fNorm)
                    val chinWhite = smoothstep(-0.45f, -0.78f, yUp) * smoothstep(0.45f, 0.75f, fNorm)
                    val wMask = max(max(blaze, muzzleWhite), chinWhite).coerceIn(0f, 1f)
                    floatArrayOf(
                        blackR + (whiteR - blackR) * wMask,
                        blackG + (whiteG - blackG) * wMask,
                        blackB + (whiteB - blackB) * wMask
                    )
                }

                WorldCattleRanchBuilder.CowBreed.BROWN_SWISS,
                WorldCattleRanchBuilder.CowBreed.BROWN_CALF -> {
                    // Warm Alpine taupe head with iconic pale silver-cream "mealy ring" around the dark muzzle!
                    val baseR = 0.50f; val baseG = 0.39f; val baseB = 0.29f
                    val silverR = 0.86f; val silverG = 0.82f; val silverB = 0.75f
                    val darkPoll = smoothstep(0.42f, 0.05f, fNorm) * smoothstep(0.2f, 0.85f, yUp) * 0.20f
                    // Pale silver mealy band just behind the wet black nose pad (fNorm in 0.68..0.92)
                    val mealyRing = smoothstep(0.62f, 0.78f, fNorm) * (1f - smoothstep(0.88f, 0.98f, fNorm))
                    val foreLight = (1f - smoothstep(0.18f, 0.42f, abs(xSide))) *
                        smoothstep(0.35f, 0.85f, yUp) * smoothstep(0.15f, 0.50f, fNorm) * 0.22f
                    val r = (baseR * (1f - darkPoll)) + (silverR - baseR) * max(mealyRing * 0.88f, foreLight)
                    val g = (baseG * (1f - darkPoll)) + (silverG - baseG) * max(mealyRing * 0.88f, foreLight)
                    val b = (baseB * (1f - darkPoll)) + (silverB - baseB) * max(mealyRing * 0.88f, foreLight)
                    floatArrayOf(r.coerceIn(0.16f, 0.92f), g.coerceIn(0.13f, 0.88f), b.coerceIn(0.10f, 0.82f))
                }

                WorldCattleRanchBuilder.CowBreed.HEREFORD_BULL -> {
                    // Iconic crisp white Hereford bull face with mahogany red ears/neck edges
                    val whiteR = 0.95f; val whiteG = 0.93f; val whiteB = 0.89f
                    val redR = 0.48f; val redG = 0.19f; val redB = 0.11f
                    val neckRed = (1f - smoothstep(0.05f, 0.24f, fNorm)) * smoothstep(0.45f, 0.78f, abs(xSide))
                    floatArrayOf(
                        whiteR + (redR - whiteR) * neckRed,
                        whiteG + (redG - whiteG) * neckRed,
                        whiteB + (redB - whiteB) * neckRed
                    )
                }
            }
        }

        private fun addCuppedBovineEar(
            side: Float, // -1f = left, +1f = right
            baseX: Float, baseY: Float, baseZ: Float,
            earLen: Float, maxW: Float,
            outerR: Float, outerG: Float, outerB: Float,
            innerR: Float, innerG: Float, innerB: Float
        ) {
            // 5 longitudinal stations along the broad, cupped horizontal cattle ear
            val ts = floatArrayOf(0.0f, 0.26f, 0.56f, 0.84f, 1.0f)
            val widths = floatArrayOf(0.46f, 0.96f, 1.00f, 0.66f, 0.14f)
            val thicks = floatArrayOf(0.018f, 0.015f, 0.011f, 0.008f, 0.004f)

            val oTop = Array(5) { FloatArray(3) }
            val oBot = Array(5) { FloatArray(3) }
            val iTop = Array(5) { FloatArray(3) }
            val iBot = Array(5) { FloatArray(3) }

            for (i in 0 until 5) {
                val t = ts[i]
                // Cattle ears sweep horizontally outward, slightly forward & gently lifted at mid-blade
                val outD = 0.012f + t * earLen
                val fwdD = t * earLen * 0.34f - t * t * earLen * 0.10f
                val upD = sin(t * 2.35f) * 0.036f - t * t * 0.022f
                val cx = baseX + side * outD
                val cy = baseY + upD
                val cz = baseZ + fwdD
                val hw = maxW * widths[i] * 0.5f
                val th = thicks[i]

                // Concave forward-facing pinna opening (cattle hear forward!)
                val cupZ = th * 0.95f
                oTop[i] = floatArrayOf(cx, cy + hw * 0.92f, cz - hw * 0.25f)
                oBot[i] = floatArrayOf(cx, cy - hw * 0.86f, cz + hw * 0.22f)
                iTop[i] = floatArrayOf(oTop[i][0] - side * th * 0.25f, oTop[i][1] - th * 0.25f, oTop[i][2] + cupZ)
                iBot[i] = floatArrayOf(oBot[i][0] - side * th * 0.25f, oBot[i][1] + th * 0.25f, oBot[i][2] + cupZ)
            }

            for (i in 0 until 4) {
                val u0 = i / 4f; val u1 = (i + 1) / 4f
                val a0 = oTop[i]; val b0 = oBot[i]; val b1 = oBot[i + 1]; val a1 = oTop[i + 1]
                val c0 = iTop[i]; val d0 = iBot[i]; val d1 = iBot[i + 1]; val c1 = iTop[i + 1]
                if (side > 0f) {
                    // Back furry pinna
                    addQuad(true, a0[0], a0[1], a0[2], u0, 0f, b0[0], b0[1], b0[2], u0, 1f, b1[0], b1[1], b1[2], u1, 1f, a1[0], a1[1], a1[2], u1, 0f, outerR, outerG, outerB, 0.94f, 0.84f, 0.86f, 0.96f)
                    // Concave warm rosy-tan inner ear
                    addQuad(true, c0[0], c0[1], c0[2], u0, 0f, c1[0], c1[1], c1[2], u1, 0f, d1[0], d1[1], d1[2], u1, 1f, d0[0], d0[1], d0[2], u0, 1f, innerR, innerG, innerB, 0.80f, 0.92f, 0.96f, 0.82f)
                    // Upper & lower rims
                    addQuad(true, a0[0], a0[1], a0[2], u0, 0f, a1[0], a1[1], a1[2], u1, 0f, c1[0], c1[1], c1[2], u1, 0.2f, c0[0], c0[1], c0[2], u0, 0.2f, outerR, outerG, outerB)
                    addQuad(true, b0[0], b0[1], b0[2], u0, 0f, d0[0], d0[1], d0[2], u0, 0.2f, d1[0], d1[1], d1[2], u1, 0.2f, b1[0], b1[1], b1[2], u1, 0f, outerR, outerG, outerB)
                } else {
                    addQuad(true, a0[0], a0[1], a0[2], u0, 0f, a1[0], a1[1], a1[2], u1, 0f, b1[0], b1[1], b1[2], u1, 1f, b0[0], b0[1], b0[2], u0, 1f, outerR, outerG, outerB, 0.94f, 0.96f, 0.86f, 0.84f)
                    addQuad(true, c0[0], c0[1], c0[2], u0, 0f, d0[0], d0[1], d0[2], u0, 1f, d1[0], d1[1], d1[2], u1, 1f, c1[0], c1[1], c1[2], u1, 0f, innerR, innerG, innerB, 0.80f, 0.82f, 0.96f, 0.92f)
                    addQuad(true, a0[0], a0[1], a0[2], u0, 0f, c0[0], c0[1], c0[2], u0, 0.2f, c1[0], c1[1], c1[2], u1, 0.2f, a1[0], a1[1], a1[2], u1, 0f, outerR, outerG, outerB)
                    addQuad(true, b0[0], b0[1], b0[2], u0, 0f, b1[0], b1[1], b1[2], u1, 0f, d1[0], d1[1], d1[2], u1, 0.2f, d0[0], d0[1], d0[2], u0, 0.2f, outerR, outerG, outerB)
                }
            }
        }

        /**
         * Anatomically Jointed Bovine Leg:
         *  - Front: Muscular upper arm/elbow -> forearm -> carpal knee -> slender cannon -> fetlock -> split cloven hoof & dewclaws
         *  - Rear: Powerful muscular thigh/stifle -> angled rear hock -> vertical hind cannon -> fetlock -> split cloven hoof & dewclaws
         */
        private fun addJointedBovineLeg(
            xHip: Float, yHip: Float, zHip: Float,
            isFront: Boolean,
            isBull: Boolean,
            isCalf: Boolean,
            upperR: Float, upperG: Float, upperB: Float,
            lowerR: Float, lowerG: Float, lowerB: Float
        ) {
            val thickM = if (isBull) 1.15f else if (isCalf) 0.90f else 1.00f

            if (isFront) {
                val elbowY = 0.62f; val elbowZ = zHip - 0.045f
                val kneeY = 0.40f; val kneeZ = zHip + 0.012f
                val fetY = 0.145f; val fetZ = zHip + 0.002f
                val pasY = 0.075f; val pasZ = zHip + 0.032f

                // Muscular upper shoulder/humerus -> elbow
                addRod(true, xHip, yHip + 0.06f, zHip, xHip, elbowY, elbowZ, 0.118f * thickM, 0.088f * thickM, 10, upperR, upperG, upperB)
                addEllipsoid(true, xHip, elbowY, elbowZ, 0.086f * thickM, 0.078f * thickM, 0.092f * thickM, 4, 8, upperR * 0.96f, upperG * 0.96f, upperB * 0.96f)
                // Tapered forearm -> carpal knee
                addRod(true, xHip, elbowY, elbowZ, xHip, kneeY, kneeZ, 0.084f * thickM, 0.056f * thickM, 9, upperR, upperG, upperB, lowerR, lowerG, lowerB)
                // Sculpted carpal knee joint
                addEllipsoid(true, xHip, kneeY, kneeZ, 0.057f * thickM, 0.052f * thickM, 0.060f * thickM, 4, 8, lowerR * 0.95f, lowerG * 0.95f, lowerB * 0.95f)
                // Slender front cannon bone -> fetlock
                addRod(true, xHip, kneeY, kneeZ, xHip, fetY, fetZ, 0.049f * thickM, 0.042f * thickM, 8, lowerR, lowerG, lowerB)
                // Fetlock ankle + sloped pastern
                addEllipsoid(true, xHip, fetY, fetZ, 0.045f * thickM, 0.040f * thickM, 0.048f * thickM, 4, 7, lowerR * 0.93f, lowerG * 0.93f, lowerB * 0.93f)
                addRod(true, xHip, fetY, fetZ, xHip, pasY, pasZ, 0.040f * thickM, 0.044f * thickM, 8, lowerR * 0.92f, lowerG * 0.92f, lowerB * 0.92f)
                // Split cloven keratin hoof + 2 rear dewclaws
                addClovenHoof(xHip, fetY, fetZ, pasY, pasZ, thickM)
            } else {
                val stifleY = 0.68f; val stifleZ = zHip + 0.045f
                val hockY = 0.45f; val hockZ = zHip - 0.115f
                val fetY = 0.145f; val fetZ = zHip - 0.045f
                val pasY = 0.075f; val pasZ = zHip - 0.010f

                // Broad muscular rear thigh (gaskin) -> stifle
                addRod(true, xHip, yHip + 0.08f, zHip, xHip, stifleY, stifleZ, 0.138f * thickM, 0.104f * thickM, 10, upperR, upperG, upperB)
                addEllipsoid(true, xHip, stifleY, stifleZ, 0.102f * thickM, 0.092f * thickM, 0.112f * thickM, 4, 8, upperR * 0.97f, upperG * 0.97f, upperB * 0.97f)
                // Tapered lower gaskin sweeping backward to the prominent bovine hock
                addRod(true, xHip, stifleY, stifleZ, xHip, hockY, hockZ, 0.098f * thickM, 0.060f * thickM, 9, upperR, upperG, upperB, lowerR, lowerG, lowerB)
                // Prominent calcaneus hock point
                addEllipsoid(true, xHip, hockY, hockZ - 0.012f, 0.056f * thickM, 0.064f * thickM, 0.072f * thickM, 4, 8, lowerR * 0.94f, lowerG * 0.94f, lowerB * 0.94f)
                // Vertical slender hind cannon bone -> fetlock
                addRod(true, xHip, hockY, hockZ, xHip, fetY, fetZ, 0.051f * thickM, 0.043f * thickM, 8, lowerR, lowerG, lowerB)
                // Fetlock ankle + sloped pastern
                addEllipsoid(true, xHip, fetY, fetZ, 0.046f * thickM, 0.041f * thickM, 0.049f * thickM, 4, 7, lowerR * 0.93f, lowerG * 0.93f, lowerB * 0.93f)
                addRod(true, xHip, fetY, fetZ, xHip, pasY, pasZ, 0.041f * thickM, 0.045f * thickM, 8, lowerR * 0.92f, lowerG * 0.92f, lowerB * 0.92f)
                // Split cloven keratin hoof + 2 rear dewclaws
                addClovenHoof(xHip, fetY, fetZ, pasY, pasZ, thickM)
            }
        }

        private fun addClovenHoof(xHip: Float, fetY: Float, fetZ: Float, pasY: Float, pasZ: Float, thickM: Float) {
            val hR = 0.18f; val hG = 0.17f; val hB = 0.165f
            for (toeSide in floatArrayOf(-1f, 1f)) {
                val tx0 = xHip + toeSide * 0.022f * thickM
                val tx1 = xHip + toeSide * 0.027f * thickM
                // Distinct medial & lateral dark keratin hoof claws with visible central cleft
                addRod(
                    isHide = false,
                    x0 = tx0, y0 = pasY + 0.010f, z0 = pasZ - 0.005f,
                    x1 = tx1, y1 = -0.022f, z1 = pasZ + 0.036f,
                    r0 = 0.027f * thickM, r1 = 0.031f * thickM,
                    segs = 7,
                    r0Col = hR * 1.15f, g0Col = hG * 1.12f, b0Col = hB * 1.08f,
                    r1Col = hR, g1Col = hG, b1Col = hB,
                    cap0 = false, cap1 = true
                )
                // Rear dewclaw perched cleanly behind the fetlock
                addRod(
                    isHide = false,
                    x0 = xHip + toeSide * 0.025f * thickM, y0 = fetY + 0.005f, z0 = fetZ - 0.018f,
                    x1 = xHip + toeSide * 0.028f * thickM, y1 = fetY - 0.035f, z1 = fetZ - 0.052f,
                    r0 = 0.014f * thickM, r1 = 0.009f * thickM,
                    segs = 5,
                    r0Col = hR * 1.12f, g0Col = hG * 1.12f, b0Col = hB * 1.10f,
                    cap1 = true
                )
            }
        }

        fun sculptCanonicalCow(breed: WorldCattleRanchBuilder.CowBreed) {
            val isBull = (breed == WorldCattleRanchBuilder.CowBreed.HEREFORD_BULL)
            val isCalf = (breed == WorldCattleRanchBuilder.CowBreed.HOLSTEIN_CALF ||
                breed == WorldCattleRanchBuilder.CowBreed.BROWN_CALF)
            val isHolstein = (breed == WorldCattleRanchBuilder.CowBreed.HOLSTEIN ||
                breed == WorldCattleRanchBuilder.CowBreed.HOLSTEIN_CALF)
            val isBrownSwiss = (breed == WorldCattleRanchBuilder.CowBreed.BROWN_SWISS ||
                breed == WorldCattleRanchBuilder.CowBreed.BROWN_CALF)

            val wMult = if (isBull) 1.12f else if (isCalf) 0.90f else 1.00f
            val crestBoost = if (isBull) 0.095f else 0.0f
            val bellyY = 0.92f

            // =====================================================================
            // BAND 0 (vOff = 0): 16-STATION x 22-SEGMENT ANATOMICAL BOVINE TORSO
            //   Includes prominent withers crest, angular dairy hooks/pins, sunken
            //   flank hollow, deep paunch belly, projecting brisket & 4-teat udder!
            // =====================================================================
            uvBoneOffsetV = 0f
            // (z, yCenter, halfWidth, topRise, botDrop, zNorm)
            val torsoSt = arrayOf(
                floatArrayOf(-0.78f, bellyY + 0.14f, 0.030f * wMult, 0.030f, 0.030f, -1.00f), // Tailhead seal
                floatArrayOf(-0.74f, bellyY + 0.12f, 0.165f * wMult, 0.160f, 0.155f, -0.94f), // Pin bones / rump drop
                floatArrayOf(-0.66f, bellyY + 0.09f, 0.275f * wMult, 0.255f, 0.235f, -0.82f), // Upper buttocks
                floatArrayOf(-0.56f, bellyY + 0.06f, 0.335f * wMult, 0.305f, 0.280f, -0.66f), // Pelvic hip hooks
                floatArrayOf(-0.44f, bellyY + 0.04f, 0.332f * wMult, 0.312f, 0.325f, -0.48f), // Sunken dairy flank / loin
                floatArrayOf(-0.30f, bellyY + 0.02f, 0.358f * wMult, 0.318f, 0.385f, -0.26f), // Deep rounded rumen/paunch
                floatArrayOf(-0.15f, bellyY + 0.01f, 0.376f * wMult, 0.322f, 0.415f, -0.04f), // Peak paunch barrel
                floatArrayOf(0.00f,  bellyY + 0.01f, 0.368f * wMult, 0.325f, 0.405f,  0.18f), // Mid ribcage
                floatArrayOf(0.14f,  bellyY + 0.02f, 0.352f * wMult, 0.342f + crestBoost * 0.45f, 0.382f, 0.38f), // Heart girth
                floatArrayOf(0.28f,  bellyY + 0.03f, 0.362f * wMult, 0.375f + crestBoost * 0.90f, 0.388f, 0.58f), // Withers & muscular shoulder
                floatArrayOf(0.40f,  bellyY + 0.03f, 0.342f * wMult, 0.365f + crestBoost,       0.395f, 0.74f), // Peak shoulder & deep brisket
                floatArrayOf(0.50f,  bellyY + 0.01f, 0.285f * wMult, 0.315f + crestBoost * 0.7f, 0.375f, 0.88f), // Brisket / front chest
                floatArrayOf(0.58f,  bellyY + 0.01f, 0.215f * wMult, 0.245f + crestBoost * 0.4f, 0.285f, 0.96f), // Neck socket collar
                floatArrayOf(0.64f,  bellyY + 0.02f, 0.040f * wMult, 0.040f, 0.040f, 1.00f)   // Interior seal inside neck root
            )
            val tSegs = 22
            val tGrid = Array(torsoSt.size * (tSegs + 1)) { FloatArray(11) }
            val tStride = tSegs + 1
            for (si in torsoSt.indices) {
                val st = torsoSt[si]
                val sz = st[0]; val cy = st[1]; val rx = st[2]; val rTop = st[3]; val rBot = st[4]; val zN = st[5]
                val vCoord = (si.toFloat() / (torsoSt.size - 1)) * 2.8f
                for (i in 0..tSegs) {
                    val frac = i.toFloat() / tSegs
                    val ang = frac * TWO_PI
                    val ca = cos(ang)
                    val sa = sin(ang)
                    val ry = if (sa >= 0f) rTop else rBot

                    // Authentic bovine cross-section contours:
                    // 1. Narrowed bony dorsal spine ridge
                    val spineTaper = if (sa > 0.50f) 1f - 0.16f * ((sa - 0.50f) / 0.50f) else 1f
                    // 2. Angular dairy hip hooks around z = -0.56
                    val hookZone = (1f - smoothstep(0.05f, 0.22f, abs(sz + 0.56f))) *
                        smoothstep(0.30f, 0.65f, sa) * smoothstep(0.95f, 0.68f, sa)
                    val hookBulge = if (isBull) 0.02f else 0.068f
                    // 3. Slight hollow paralymbar flank right ahead of hips (z in -0.48..-0.34) on dairy cows
                    val flankZone = (1f - smoothstep(0.04f, 0.16f, abs(sz + 0.42f))) *
                        smoothstep(0.05f, 0.45f, sa) * smoothstep(0.75f, 0.42f, sa)
                    val flankPinch = if (isBull) 0f else -0.065f
                    // 4. Keel-shaped hanging chest brisket & dewlap under front chest (z > 0.15)
                    val brisketKeel = smoothstep(0.12f, 0.46f, sz) * smoothstep(-0.55f, -0.96f, sa)
                    val keelNarrow = if (brisketKeel > 0.01f) 1f - 0.34f * brisketKeel else 1f
                    val keelDrop = brisketKeel * (if (isBull) 0.105f else 0.058f)

                    val lxP = ca * rx * spineTaper * keelNarrow * (1f + hookZone * hookBulge + flankZone * flankPinch)
                    val lyP = cy + sa * ry - keelDrop

                    var nx = ca / rx.coerceAtLeast(0.02f)
                    var ny = sa / ry.coerceAtLeast(0.02f)
                    var nz = if (si == 0) -1.5f else if (si == torsoSt.lastIndex) 1.5f else {
                        val prev = torsoSt[si - 1]
                        val next = torsoSt[si + 1]
                        val dRad = ((next[2] - prev[2]) * 0.5f) / (next[0] - prev[0]).coerceAtLeast(0.02f)
                        -dRad * 0.75f
                    }
                    val nLen = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-4f)
                    nx /= nLen; ny /= nLen; nz /= nLen

                    val rgb = evalCowCoatRgb(breed, zN, ca, sa)
                    val ao = 0.72f + (sa * 0.5f + 0.5f) * 0.30f
                    val out = tGrid[si * tStride + i]
                    out[0] = lxP; out[1] = lyP; out[2] = sz
                    out[3] = nx; out[4] = ny; out[5] = nz
                    out[6] = frac * 2.4f; out[7] = vCoord
                    out[8] = lin(rgb[0]) * ao; out[9] = lin(rgb[1]) * ao; out[10] = lin(rgb[2]) * ao
                }
            }
            for (si in 0 until torsoSt.lastIndex) {
                for (i in 0 until tSegs) {
                    val v0 = tGrid[si * tStride + i]
                    val v1 = tGrid[si * tStride + i + 1]
                    val v2 = tGrid[(si + 1) * tStride + i]
                    val v3 = tGrid[(si + 1) * tStride + i + 1]
                    addTriRaw(true, v0, v1, v2)
                    addTriRaw(true, v1, v3, v2)
                }
            }

            // Sculpted 4-Quarter Rosy-Cream Dairy Udder + 4 Distinct Pink Teats (adult female dairy cows!)
            if (!isBull && !isCalf) {
                val udR = if (isHolstein) 0.96f else 0.88f
                val udG = if (isHolstein) 0.77f else 0.72f
                val udB = if (isHolstein) 0.76f else 0.68f
                // Left & right full udder halves tucked smoothly between rear thighs
                for (us in floatArrayOf(-1f, 1f)) {
                    addEllipsoid(true, us * 0.068f, 0.545f, -0.34f, 0.112f, 0.118f, 0.168f, 5, 8, udR, udG, udB, aoMin = 0.66f)
                }
                // Fore-udder smooth attachment transition into belly
                addEllipsoid(true, 0f, 0.565f, -0.22f, 0.135f, 0.088f, 0.125f, 4, 8, udR * 0.98f, udG * 0.97f, udB * 0.97f, aoMin = 0.68f)
                // 4 distinct sculpted tapered dairy teats (fore & rear pairs)
                for (tx in floatArrayOf(-0.072f, 0.072f)) {
                    for (tz in floatArrayOf(-0.27f, -0.39f)) {
                        addRod(false, tx, 0.455f, tz, tx * 1.06f, 0.375f, tz, 0.019f, 0.011f, 6, 0.95f, 0.66f, 0.67f, cap1 = true)
                    }
                }
            }

            // =====================================================================
            // BANDS 1..4 (vOff = 10, 20, 30, 40): 4 JOINTED BOVINE LEGS + HOOVES
            // =====================================================================
            val flUpper = evalCowCoatRgb(breed, 0.62f, -0.7f, -0.45f)
            val frUpper = evalCowCoatRgb(breed, 0.62f,  0.7f, -0.45f)
            val rlUpper = evalCowCoatRgb(breed, -0.68f, -0.7f, -0.45f)
            val rrUpper = evalCowCoatRgb(breed, -0.68f,  0.7f, -0.45f)
            // Lower stockings: pure white on Holstein & Hereford, sleek dark-brown on Brown Swiss
            val lowR = if (isBrownSwiss) 0.34f else 0.94f
            val lowG = if (isBrownSwiss) 0.25f else 0.93f
            val lowB = if (isBrownSwiss) 0.19f else 0.89f

            uvBoneOffsetV = 10f // Front-Left
            addJointedBovineLeg(-0.205f * wMult, 0.80f, 0.40f, isFront = true, isBull = isBull, isCalf = isCalf, flUpper[0], flUpper[1], flUpper[2], lowR, lowG, lowB)
            uvBoneOffsetV = 20f // Front-Right
            addJointedBovineLeg( 0.205f * wMult, 0.80f, 0.40f, isFront = true, isBull = isBull, isCalf = isCalf, frUpper[0], frUpper[1], frUpper[2], lowR, lowG, lowB)
            uvBoneOffsetV = 30f // Rear-Left
            addJointedBovineLeg(-0.215f * wMult, 0.84f, -0.48f, isFront = false, isBull = isBull, isCalf = isCalf, rlUpper[0], rlUpper[1], rlUpper[2], lowR, lowG, lowB)
            uvBoneOffsetV = 40f // Rear-Right
            addJointedBovineLeg( 0.215f * wMult, 0.84f, -0.48f, isFront = false, isBull = isBull, isCalf = isCalf, rrUpper[0], rrUpper[1], rrUpper[2], lowR, lowG, lowB)

            // =====================================================================
            // BAND 5 (vOff = 50): MUSCULAR NECK + DEWLAP + SCULPTED BOVINE HEAD,
            //   WET RHINARIUM MUZZLE, NOSTRILS, EYES & 4-SEG CURVED KERATIN HORNS
            // =====================================================================
            uvBoneOffsetV = 50f
            val neckW = if (isBull) 1.24f else if (isCalf) 0.88f else 1.00f
            val neckCrest = if (isBull) 0.115f else 0.0f
            val dewlapDepth = if (isBull) 0.135f else if (isCalf) 0.035f else 0.075f
            // 6-station sculpted curved neck overlapping deep into shoulders (z = 0.42..0.96)
            // (z, yCenter, halfWidth, topRise, botDrop, zNorm)
            val neckSt = arrayOf(
                floatArrayOf(0.42f, 0.96f, 0.245f * neckW, 0.265f + neckCrest * 0.55f, 0.285f, 0.72f),
                floatArrayOf(0.54f, 0.99f, 0.228f * neckW, 0.255f + neckCrest * 0.85f, 0.265f, 0.84f),
                floatArrayOf(0.66f, 1.03f, 0.205f * neckW, 0.235f + neckCrest * 0.95f, 0.235f, 0.94f),
                floatArrayOf(0.78f, 1.08f, 0.180f * neckW, 0.205f + neckCrest * 0.65f, 0.195f, 1.02f),
                floatArrayOf(0.89f, 1.13f, 0.158f * neckW, 0.172f + neckCrest * 0.25f, 0.155f, 1.08f),
                floatArrayOf(0.98f, 1.16f, 0.135f * neckW, 0.145f,                     0.125f, 1.12f)
            )
            val nSegs = 16
            val nGrid = Array(neckSt.size * (nSegs + 1)) { FloatArray(11) }
            val nStride = nSegs + 1
            for (si in neckSt.indices) {
                val st = neckSt[si]
                val sz = st[0]; val cy = st[1]; val rx = st[2]; val rTop = st[3]; val rBot = st[4]; val zN = st[5]
                val vCoord = (si.toFloat() / (neckSt.size - 1)) * 1.4f + 50f
                for (i in 0..nSegs) {
                    val frac = i.toFloat() / nSegs
                    val ang = frac * TWO_PI
                    val ca = cos(ang); val sa = sin(ang)
                    val ry = if (sa >= 0f) rTop else rBot
                    // Pronounced hanging throat dewlap skin fold under neck
                    val dew = smoothstep(-0.48f, -0.96f, sa) * sin((si.toFloat() / (neckSt.size - 1)) * PI.toFloat()).coerceAtLeast(0.15f)
                    val lxP = ca * rx * (1f - dew * 0.45f)
                    val lyP = cy + sa * ry - dew * dewlapDepth
                    var nx = ca / rx.coerceAtLeast(0.02f)
                    var ny = sa / ry.coerceAtLeast(0.02f)
                    val nz = 0.14f
                    val nLen = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-4f)
                    nx /= nLen; ny /= nLen
                    val rgb = evalCowCoatRgb(breed, zN, ca, sa)
                    val ao = 0.75f + (sa * 0.5f + 0.5f) * 0.27f
                    val out = nGrid[si * nStride + i]
                    out[0] = lxP; out[1] = lyP; out[2] = sz
                    out[3] = nx; out[4] = ny; out[5] = nz / nLen
                    out[6] = frac * 1.6f; out[7] = vCoord
                    out[8] = lin(rgb[0]) * ao; out[9] = lin(rgb[1]) * ao; out[10] = lin(rgb[2]) * ao
                }
            }
            for (si in 0 until neckSt.lastIndex) {
                for (i in 0 until nSegs) {
                    addTriRaw(true, nGrid[si * nStride + i], nGrid[si * nStride + i + 1], nGrid[(si + 1) * nStride + i])
                    addTriRaw(true, nGrid[si * nStride + i + 1], nGrid[(si + 1) * nStride + i + 1], nGrid[(si + 1) * nStride + i])
                }
            }

            // 10-station x 18-segment Sculpted Bovine Skull & Nasal Bridge
            // Slopes organically forward-and-downward from poll (z=0.92, y=1.18) to broad moist muzzle (z=1.41, y=0.90)
            val headSc = if (isBull) 1.08f else if (isCalf) 1.12f else 1.00f
            val hOriginY = 1.18f
            val hOriginZ = 0.94f
            // (dz, dy, halfWidth, topRise, botDrop, fNorm)
            val headSt = arrayOf(
                floatArrayOf(-0.04f * headSc,  0.00f * headSc, 0.035f * headSc, 0.035f * headSc, 0.035f * headSc, 0.00f), // Back skull seal
                floatArrayOf( 0.02f * headSc,  0.02f * headSc, 0.145f * headSc, 0.145f * headSc, 0.130f * headSc, 0.10f), // Poll / horn crown
                floatArrayOf( 0.09f * headSc,  0.00f * headSc, 0.168f * headSc, 0.142f * headSc, 0.152f * headSc, 0.24f), // Broad forehead & jaw cheeks
                floatArrayOf( 0.16f * headSc, -0.04f * headSc, 0.172f * headSc, 0.125f * headSc, 0.142f * headSc, 0.38f), // Supraorbital eye brow ridges
                floatArrayOf( 0.24f * headSc, -0.10f * headSc, 0.138f * headSc, 0.102f * headSc, 0.112f * headSc, 0.54f), // Tapered mid-nasal bridge
                floatArrayOf( 0.32f * headSc, -0.16f * headSc, 0.118f * headSc, 0.088f * headSc, 0.090f * headSc, 0.72f), // Lower nasal bridge
                floatArrayOf( 0.39f * headSc, -0.21f * headSc, 0.126f * headSc, 0.082f * headSc, 0.074f * headSc, 0.88f), // Broadening upper muzzle lip
                floatArrayOf( 0.44f * headSc, -0.24f * headSc, 0.118f * headSc, 0.072f * headSc, 0.062f * headSc, 0.96f), // Broad blunt muzzle front
                floatArrayOf( 0.46f * headSc, -0.25f * headSc, 0.030f * headSc, 0.025f * headSc, 0.022f * headSc, 1.00f)  // Muzzle tip cap
            )
            val hSegs = 18
            val hGrid = Array(headSt.size * (hSegs + 1)) { FloatArray(11) }
            val hStride = hSegs + 1
            for (si in headSt.indices) {
                val st = headSt[si]
                val hz = hOriginZ + st[0]
                val hy = hOriginY + st[1]
                val rx = st[2]; val rTop = st[3]; val rBot = st[4]; val fN = st[5]
                val vCoord = (si.toFloat() / (headSt.size - 1)) * 1.5f + 50f
                for (i in 0..hSegs) {
                    val frac = i.toFloat() / hSegs
                    val ang = frac * TWO_PI
                    val ca = cos(ang); val sa = sin(ang)
                    val ry = if (sa >= 0f) rTop else rBot
                    // Authentic flat-topped forehead & slightly squared rectangular bovine muzzle cross-section!
                    val flatBrow = if (si in 2..4 && sa > 0.55f) 1f - 0.12f * ((sa - 0.55f) / 0.45f) else 1f
                    val boxMuzzle = if (si >= 6) 1f + 0.12f * abs(ca * sa) else 1f
                    val lxP = ca * rx * boxMuzzle
                    val lyP = hy + sa * ry * flatBrow * boxMuzzle
                    var nx = ca
                    var ny = sa + (if (si in 2..6 && sa > 0.2f) 0.25f else 0f)
                    var nz = if (si >= headSt.lastIndex - 1) 1.5f else if (si == 0) -1.2f else 0.35f
                    val nLen = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-4f)
                    nx /= nLen; ny /= nLen; nz /= nLen
                    val rgb = evalHeadCoatRgb(breed, fN, ca, sa)
                    val ao = 0.78f + (sa * 0.5f + 0.5f) * 0.24f
                    val out = hGrid[si * hStride + i]
                    out[0] = lxP; out[1] = lyP; out[2] = hz
                    out[3] = nx; out[4] = ny; out[5] = nz
                    out[6] = frac * 1.5f; out[7] = vCoord
                    out[8] = lin(rgb[0]) * ao; out[9] = lin(rgb[1]) * ao; out[10] = lin(rgb[2]) * ao
                }
            }
            for (si in 0 until headSt.lastIndex) {
                for (i in 0 until hSegs) {
                    addTriRaw(true, hGrid[si * hStride + i], hGrid[si * hStride + i + 1], hGrid[(si + 1) * hStride + i])
                    addTriRaw(true, hGrid[si * hStride + i + 1], hGrid[(si + 1) * hStride + i + 1], hGrid[(si + 1) * hStride + i])
                }
            }

            // Glossy Moist Rhinarium Muzzle Pad (detailVerts -> wet specular sheen!) + 2 Wide-Set Flared Dark Nostrils!
            val muzR = when {
                isBrownSwiss -> 0.22f
                isHolstein -> 0.90f
                else -> 0.88f
            }
            val muzG = when {
                isBrownSwiss -> 0.20f
                isHolstein -> 0.67f
                else -> 0.66f
            }
            val muzB = when {
                isBrownSwiss -> 0.21f
                isHolstein -> 0.67f
                else -> 0.63f
            }
            val muzY = hOriginY - 0.235f * headSc
            val muzZ = hOriginZ + 0.430f * headSc
            addEllipsoid(false, 0f, muzY, muzZ, 0.122f * headSc, 0.068f * headSc, 0.054f * headSc, 5, 10, muzR, muzG, muzB, aoMin = 0.80f)
            // Flared dark comma-shaped bovine nostrils on left & right of muzzle
            for (ns in floatArrayOf(-1f, 1f)) {
                addEllipsoid(false, ns * 0.068f * headSc, muzY + 0.014f * headSc, muzZ + 0.036f * headSc, 0.025f * headSc, 0.021f * headSc, 0.020f * headSc, 4, 7, 0.09f, 0.06f, 0.065f)
            }
            // Subtle central vertical philtrum cleft line
            addEllipsoid(false, 0f, muzY - 0.022f * headSc, muzZ + 0.044f * headSc, 0.008f * headSc, 0.032f * headSc, 0.014f * headSc, 3, 6, muzR * 0.62f, muzG * 0.58f, muzB * 0.58f)

            // Expressive Large Liquid-Dark Bovine Eyes (upper/lower eyelids + glossy dark eye + crisp white catchlight!)
            val eyeSc = if (isCalf) headSc * 1.15f else headSc
            val eyeLidCol = evalHeadCoatRgb(breed, 0.38f, 0.88f, 0.32f)
            for (es in floatArrayOf(-1f, 1f)) {
                val ex = es * 0.148f * headSc
                val ey = hOriginY - 0.008f * headSc
                val ez = hOriginZ + 0.165f * headSc
                // Sculpted brow ridge & eyelid socket frame
                addEllipsoid(true, ex * 0.96f, ey + 0.016f * eyeSc, ez - 0.005f, 0.038f * eyeSc, 0.032f * eyeSc, 0.042f * eyeSc, 4, 8, eyeLidCol[0] * 0.88f, eyeLidCol[1] * 0.88f, eyeLidCol[2] * 0.88f)
                // Glossy deep dark-chestnut/black bovine eyeball
                addEllipsoid(false, ex + es * 0.015f * eyeSc, ey, ez + 0.010f * eyeSc, 0.024f * eyeSc, 0.025f * eyeSc, 0.026f * eyeSc, 5, 8, 0.055f, 0.042f, 0.040f, aoMin = 0.85f)
                // Crisp sunlit corneal white catchlight
                addEllipsoid(false, ex + es * 0.029f * eyeSc, ey + 0.009f * eyeSc, ez + 0.021f * eyeSc, 0.007f * eyeSc, 0.007f * eyeSc, 0.007f * eyeSc, 3, 6, 0.99f, 0.99f, 1.00f, aoMin = 0.95f)
            }

            // Sweeping 4-Segment Curved Keratin Horns (adult cows & bold heavy horns on Hereford Bull!)
            if (!isCalf) {
                val hornReach = if (isBull) 0.34f else 0.22f
                val hornRise = if (isBull) 0.24f else 0.18f
                val hornFwd = if (isBull) 0.18f else 0.13f
                val baseRad = if (isBull) 0.046f else 0.031f
                // Natural horn color gradient: warm ivory-cream root -> honey amber -> dark espresso keratin tip
                val hCols = arrayOf(
                    floatArrayOf(0.91f, 0.86f, 0.74f),
                    floatArrayOf(0.84f, 0.77f, 0.63f),
                    floatArrayOf(0.56f, 0.48f, 0.38f),
                    floatArrayOf(0.24f, 0.20f, 0.17f),
                    floatArrayOf(0.15f, 0.13f, 0.12f)
                )
                for (hs in floatArrayOf(-1f, 1f)) {
                    val pts = arrayOf(
                        floatArrayOf(hs * 0.095f * headSc, hOriginY + 0.115f * headSc, hOriginZ + 0.035f * headSc),
                        floatArrayOf(hs * (0.095f * headSc + hornReach * 0.42f), hOriginY + 0.130f * headSc + hornRise * 0.10f, hOriginZ + 0.045f * headSc + hornFwd * 0.15f),
                        floatArrayOf(hs * (0.095f * headSc + hornReach * 0.80f), hOriginY + 0.130f * headSc + hornRise * 0.45f, hOriginZ + 0.045f * headSc + hornFwd * 0.55f),
                        floatArrayOf(hs * (0.095f * headSc + hornReach * 0.98f), hOriginY + 0.130f * headSc + hornRise * 0.82f, hOriginZ + 0.045f * headSc + hornFwd * 0.88f),
                        floatArrayOf(hs * (0.095f * headSc + hornReach * 0.90f), hOriginY + 0.130f * headSc + hornRise * 1.06f, hOriginZ + 0.045f * headSc + hornFwd * 1.05f)
                    )
                    val rads = floatArrayOf(baseRad, baseRad * 0.78f, baseRad * 0.54f, baseRad * 0.30f, 0.006f)
                    for (seg in 0 until 4) {
                        addRod(
                            isHide = false,
                            x0 = pts[seg][0], y0 = pts[seg][1], z0 = pts[seg][2],
                            x1 = pts[seg + 1][0], y1 = pts[seg + 1][1], z1 = pts[seg + 1][2],
                            r0 = rads[seg], r1 = rads[seg + 1],
                            segs = 7,
                            r0Col = hCols[seg][0], g0Col = hCols[seg][1], b0Col = hCols[seg][2],
                            r1Col = hCols[seg + 1][0], g1Col = hCols[seg + 1][1], b1Col = hCols[seg + 1][2],
                            cap1 = (seg == 3)
                        )
                    }
                }
            }

            // =====================================================================
            // BAND 6 (vOff = 60): MULTI-PANEL CUPPED BOVINE EARS (INDEPENDENT FLICK!)
            // =====================================================================
            uvBoneOffsetV = 60f
            val earOuter = when {
                isHolstein -> floatArrayOf(0.12f, 0.12f, 0.135f)
                isBull -> floatArrayOf(0.49f, 0.20f, 0.12f)
                else -> floatArrayOf(0.44f, 0.33f, 0.24f)
            }
            val earInner = when {
                isBrownSwiss -> floatArrayOf(0.76f, 0.67f, 0.59f)
                else -> floatArrayOf(0.92f, 0.74f, 0.72f)
            }
            val earL = (if (isCalf) 0.24f else 0.22f) * headSc
            val earW = (if (isCalf) 0.115f else 0.105f) * headSc
            for (side in floatArrayOf(-1f, 1f)) {
                addCuppedBovineEar(
                    side = side,
                    baseX = side * 0.138f * headSc,
                    baseY = hOriginY + 0.068f * headSc,
                    baseZ = hOriginZ + 0.042f * headSc,
                    earLen = earL, maxW = earW,
                    outerR = earOuter[0], outerG = earOuter[1], outerB = earOuter[2],
                    innerR = earInner[0], innerG = earInner[1], innerB = earInner[2]
                )
            }

            // =====================================================================
            // BAND 7 (vOff = 70): LONG ROPE-LIKE BOVINE TAIL + LUSH TUFTED SWITCH
            // =====================================================================
            uvBoneOffsetV = 70f
            val tailCol = if (isHolstein) floatArrayOf(0.94f, 0.93f, 0.90f)
                else if (isBull) floatArrayOf(0.50f, 0.21f, 0.12f)
                else floatArrayOf(0.46f, 0.35f, 0.26f)
            val switchCol = when {
                isHolstein -> floatArrayOf(0.11f, 0.11f, 0.125f) // Black tufted dairy tail switch
                isBull -> floatArrayOf(0.95f, 0.93f, 0.88f)     // Iconic Hereford white tail switch!
                else -> floatArrayOf(0.18f, 0.14f, 0.12f)       // Dark espresso Brown Swiss tail switch
            }
            val tPts = arrayOf(
                floatArrayOf(0f, 1.13f, -0.73f),
                floatArrayOf(0f, 1.07f, -0.81f),
                floatArrayOf(0f, 0.96f, -0.85f),
                floatArrayOf(0f, 0.83f, -0.86f),
                floatArrayOf(0f, 0.70f, -0.86f),
                floatArrayOf(0f, 0.58f, -0.855f),
                floatArrayOf(0f, 0.47f, -0.85f)
            )
            val tRads = floatArrayOf(0.044f, 0.032f, 0.025f, 0.021f, 0.018f, 0.016f, 0.014f)
            for (ti in 0 until tPts.lastIndex) {
                addRod(
                    true,
                    tPts[ti][0], tPts[ti][1], tPts[ti][2],
                    tPts[ti + 1][0], tPts[ti + 1][1], tPts[ti + 1][2],
                    tRads[ti], tRads[ti + 1],
                    6,
                    tailCol[0], tailCol[1], tailCol[2]
                )
            }
            // Lush sculpted multi-lock fluffy bovine tail switch (fly-whisk)
            val swTopY = 0.47f; val swZ = -0.85f
            addEllipsoid(true, 0f, swTopY - 0.085f, swZ, 0.044f, 0.105f, 0.044f, 5, 8, switchCol[0], switchCol[1], switchCol[2], aoMin = 0.70f)
            for (li in 0 until 5) {
                val a = (li.toFloat() / 5f) * TWO_PI
                val lx = cos(a) * 0.028f
                val lz = swZ + sin(a) * 0.028f
                addRod(
                    true,
                    lx * 0.5f, swTopY - 0.02f, swZ + sin(a) * 0.014f,
                    lx * 1.15f, swTopY - 0.19f, lz,
                    0.022f, 0.008f,
                    5,
                    switchCol[0] * 0.96f, switchCol[1] * 0.96f, switchCol[2] * 0.96f,
                    cap1 = true
                )
            }

            // =====================================================================
            // BAND 8 (vOff = 80): ARTICULATED LOWER MANDIBLE / CHIN (CUD CHEWING!)
            // =====================================================================
            uvBoneOffsetV = 80f
            val jawCol = evalHeadCoatRgb(breed, 0.82f, 0f, -0.85f)
            // Tapered bovine lower jaw extending from cheek hinge down to soft chin under muzzle
            addRod(
                true,
                0f, hOriginY - 0.105f * headSc, hOriginZ + 0.125f * headSc,
                0f, hOriginY - 0.278f * headSc, hOriginZ + 0.390f * headSc,
                0.086f * headSc, 0.068f * headSc,
                8,
                jawCol[0], jawCol[1], jawCol[2],
                cap1 = true
            )
            // Soft rounded bovine lower lip & chin
            addEllipsoid(
                true,
                0f, hOriginY - 0.292f * headSc, hOriginZ + 0.405f * headSc,
                0.088f * headSc, 0.036f * headSc, 0.056f * headSc,
                4, 8,
                muzR * 0.95f + 0.05f, muzG * 0.95f + 0.05f, muzB * 0.95f + 0.05f
            )

            uvBoneOffsetV = 0f
        }

        fun build(): CowUnitMesh {
            return CowUnitMesh(
                hideVerts = hideArr.copyOf(hideVerts * VERTEX_FLOATS),
                detailVerts = detailArr.copyOf(detailVerts * VERTEX_FLOATS)
            )
        }
    }
}
