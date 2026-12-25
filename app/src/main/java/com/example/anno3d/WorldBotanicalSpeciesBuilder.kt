package com.example.anno3d

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Ultra-Detailed 12-Species 3D Botanical Flower Sculptor.
 *
 * Builds lifelike, multi-layered 3D flowers with:
 * - Curved multi-segment stems & arched pointed leaves
 * - Green sepal calyx cups beneath flower heads
 * - Two-segment sculpted curved/cupped/recurved petals with base-to-tip tonal shading
 * - Sculpted stamens, pollen anthers, seed disks, fluted corona trumpets, and unopened buds
 *
 * Uses a 2-tier geometric detail toggle (`ultraDetail`) so inner/hero meadows and foreground
 * blooms showcase museum-grade botanical precision while massive 90m outer-continent carpets
 * maintain brisk build times and locked 60fps rendering.
 */
internal object WorldBotanicalSpeciesBuilder {

    private const val TWO_PI = (PI * 2.0).toFloat()
    private const val HALF_PI = (PI * 0.5).toFloat()

    enum class FlowerSpecies {
        ROSE_PEONY,
        TULIP,
        SUNFLOWER,
        LAVENDER_LUPINE,
        HYDRANGEA,
        LILY,
        DAISY_COSMOS,
        POPPY_ANEMONE,
        DAFFODIL,
        ORCHID_IRIS,
        HIBISCUS,
        BELLFLOWER_PARADISE
    }

    private fun hash01(seed: Int, salt: Int): Float {
        var x = seed * 374761393 + salt * 668265263
        x = (x xor (x ushr 13)) * 1274126177
        x = x xor (x ushr 16)
        return (x and 0x7FFFFFFF).toFloat() / 0x7FFFFFFF.toFloat()
    }

    private fun groundY(px: Float, pz: Float): Float = WorldGeography.renderedTerrainY(px, pz)

    private fun clamp01(v: Float): Float = v.coerceIn(0f, 1f)

    /**
     * Emits a sculpted 2-segment curved organic petal (base quad + tapered pointed tip triangle/quad)
     * anchored at (cx, cy, cz), oriented along `yaw` around a blossom axis tilted by `headTilt` toward `headYaw`.
     * Base color is slightly richer/deeper while the outer tip glows warmly in sunlight.
     */
    private fun addSculptedPetal(
        mb: WorldTextileCommon.TextileMeshBuilder,
        cx: Float, cy: Float, cz: Float,
        petalAz: Float,
        baseElev: Float,
        tipElev: Float,
        len: Float,
        halfWBase: Float,
        halfWMid: Float,
        baseR: Float, baseG: Float, baseB: Float,
        tipR: Float, tipG: Float, tipB: Float,
        headYaw: Float = 0f,
        headTilt: Float = 0f,
        pointedTip: Boolean = true
    ) {
        val ca = cos(petalAz); val sa = sin(petalAz)
        val cB = cos(baseElev); val sB = sin(baseElev)
        val cT = cos(tipElev); val sT = sin(tipElev)

        // Petal local frame before optional head tilt:
        // Forward radial dir = (ca, 0, sa), side dir = (-sa, 0, ca), up = (0, 1, 0)
        val midLen = len * 0.56f
        val tipLen = len * 0.44f

        val mx = ca * (midLen * cB)
        val my = midLen * sB
        val mz = sa * (midLen * cB)

        val tx = mx + ca * (tipLen * cT)
        val ty = my + tipLen * sT
        val tz = mz + sa * (tipLen * cT)

        val sx = -sa; val sz = ca
        // Slight V-cup concavity across petal width so light catches real 3D curvature
        val cupLift = halfWMid * 0.22f

        // Optional blossom head tilt (e.g., sun-tracking sunflower, outward-facing lily/daffodil/bellflower)
        val chY = cos(headYaw); val shY = sin(headYaw)
        val cTilt = cos(headTilt); val sTilt = sin(headTilt)
        fun xformX(lx: Float, ly: Float, lz: Float): Float {
            if (headTilt == 0f) return cx + lx
            // Rotate into headYaw plane, tilt around local Z (pitch forward along +X of headYaw), rotate back
            val rx = lx * chY + lz * shY
            val rz = -lx * shY + lz * chY
            val rx2 = rx * cTilt + ly * sTilt
            return cx + (rx2 * chY - rz * shY)
        }
        fun xformY(lx: Float, ly: Float, lz: Float): Float {
            if (headTilt == 0f) return cy + ly
            val rx = lx * chY + lz * shY
            return cy + (-rx * sTilt + ly * cTilt)
        }
        fun xformZ(lx: Float, ly: Float, lz: Float): Float {
            if (headTilt == 0f) return cz + lz
            val rx = lx * chY + lz * shY
            val rz = -lx * shY + lz * chY
            val rx2 = rx * cTilt + ly * sTilt
            return cz + (rx2 * shY + rz * chY)
        }

        val b0x = xformX(-sx * halfWBase, 0f, -sz * halfWBase)
        val b0y = xformY(-sx * halfWBase, 0f, -sz * halfWBase)
        val b0z = xformZ(-sx * halfWBase, 0f, -sz * halfWBase)

        val b1x = xformX(sx * halfWBase, 0f, sz * halfWBase)
        val b1y = xformY(sx * halfWBase, 0f, sz * halfWBase)
        val b1z = xformZ(sx * halfWBase, 0f, sz * halfWBase)

        val m0x = xformX(mx - sx * halfWMid, my + cupLift, mz - sz * halfWMid)
        val m0y = xformY(mx - sx * halfWMid, my + cupLift, mz - sz * halfWMid)
        val m0z = xformZ(mx - sx * halfWMid, my + cupLift, mz - sz * halfWMid)

        val m1x = xformX(mx + sx * halfWMid, my + cupLift, mz + sz * halfWMid)
        val m1y = xformY(mx + sx * halfWMid, my + cupLift, mz + sz * halfWMid)
        val m1z = xformZ(mx + sx * halfWMid, my + cupLift, mz + sz * halfWMid)

        mb.addQuadW(
            MatId.CANVAS_COLOR,
            b0x, b0y, b0z,
            b1x, b1y, b1z,
            m1x, m1y, m1z,
            m0x, m0y, m0z,
            sr = baseR, sg = baseG, sb = baseB,
            doubleSided = true
        )

        if (pointedTip) {
            val tpx = xformX(tx, ty, tz)
            val tpy = xformY(tx, ty, tz)
            val tpz = xformZ(tx, ty, tz)
            mb.addTriW(MatId.CANVAS_COLOR, m0x, m0y, m0z, m1x, m1y, m1z, tpx, tpy, tpz, tipR, tipG, tipB)
            mb.addTriW(MatId.CANVAS_COLOR, m0x, m0y, m0z, tpx, tpy, tpz, m1x, m1y, m1z, tipR * 0.90f, tipG * 0.90f, tipB * 0.90f)
        } else {
            val tipHW = halfWMid * 0.54f
            val t0x = xformX(tx - sx * tipHW, ty + cupLift * 0.45f, tz - sz * tipHW)
            val t0y = xformY(tx - sx * tipHW, ty + cupLift * 0.45f, tz - sz * tipHW)
            val t0z = xformZ(tx - sx * tipHW, ty + cupLift * 0.45f, tz - sz * tipHW)

            val t1x = xformX(tx + sx * tipHW, ty + cupLift * 0.45f, tz + sz * tipHW)
            val t1y = xformY(tx + sx * tipHW, ty + cupLift * 0.45f, tz + sz * tipHW)
            val t1z = xformZ(tx + sx * tipHW, ty + cupLift * 0.45f, tz + sz * tipHW)
            mb.addQuadW(
                MatId.CANVAS_COLOR,
                m0x, m0y, m0z,
                m1x, m1y, m1z,
                t1x, t1y, t1z,
                t0x, t0y, t0z,
                sr = tipR, sg = tipG, sb = tipB,
                doubleSided = true
            )
        }
    }

    /** Gently arching 2-segment pointed botanical leaf blade. */
    private fun addArchedLeaf(
        mb: WorldTextileCommon.TextileMeshBuilder,
        bx: Float, by: Float, bz: Float,
        yaw: Float,
        len: Float,
        halfW: Float,
        riseH: Float,
        droopH: Float,
        sr: Float = 0.22f, sg: Float = 0.56f, sb: Float = 0.20f
    ) {
        val ca = cos(yaw); val sa = sin(yaw)
        val sx = -sa; val sz = ca
        val mLen = len * 0.54f
        val mx = bx + ca * mLen; val my = by + riseH; val mz = bz + sa * mLen
        val tx = bx + ca * len;  val ty = by + droopH; val tz = bz + sa * len
        val bhw = halfW * 0.34f
        mb.addQuadW(
            MatId.TREE_LEAVES,
            bx - sx * bhw, by, bz - sz * bhw,
            bx + sx * bhw, by, bz + sz * bhw,
            mx + sx * halfW, my, mz + sz * halfW,
            mx - sx * halfW, my, mz - sz * halfW,
            sr = sr * 0.88f, sg = sg * 0.90f, sb = sb * 0.88f,
            doubleSided = true
        )
        mb.addTriW(
            MatId.TREE_LEAVES,
            mx - sx * halfW, my, mz - sz * halfW,
            mx + sx * halfW, my, mz + sz * halfW,
            tx, ty, tz,
            sr = clamp01(sr * 1.08f), sg = clamp01(sg * 1.08f), sb = clamp01(sb * 1.04f)
        )
        mb.addTriW(
            MatId.TREE_LEAVES,
            mx - sx * halfW, my, mz - sz * halfW,
            tx, ty, tz,
            mx + sx * halfW, my, mz + sz * halfW,
            sr = sr * 0.92f, sg = sg * 0.92f, sb = sb * 0.90f
        )
    }

    /** Green pointed calyx sepal cup hugging the underside of a blossom. */
    private fun addCalyxCup(
        mb: WorldTextileCommon.TextileMeshBuilder,
        cx: Float, cy: Float, cz: Float,
        rad: Float,
        sepals: Int = 4,
        rotOffset: Float = 0f
    ) {
        for (i in 0 until sepals) {
            val a = rotOffset + (i.toFloat() / sepals) * TWO_PI
            val ca = cos(a); val sa = sin(a)
            val sx = -sa * rad * 0.34f; val sz = ca * rad * 0.34f
            val tx = cx + ca * rad; val tz = cz + sa * rad
            mb.addTriW(
                MatId.TREE_LEAVES,
                cx - sx, cy - rad * 0.42f, cz - sz,
                cx + sx, cy - rad * 0.42f, cz + sz,
                tx, cy + rad * 0.14f, tz,
                0.20f, 0.54f, 0.18f
            )
            mb.addTriW(
                MatId.TREE_LEAVES,
                cx - sx, cy - rad * 0.42f, cz - sz,
                tx, cy + rad * 0.14f, tz,
                cx + sx, cy - rad * 0.42f, cz + sz,
                0.18f, 0.48f, 0.16f
            )
        }
    }

    /** Gently curving 2-segment cylindrical plant stem returning its top blossom anchor (tx, ty, tz). */
    private fun addCurvedStem(
        mb: WorldTextileCommon.TextileMeshBuilder,
        bx: Float, by: Float, bz: Float,
        leanYaw: Float,
        leanDist: Float,
        stemH: Float,
        radBot: Float,
        radTop: Float,
        sr: Float = 0.22f, sg: Float = 0.56f, sb: Float = 0.19f
    ): FloatArray {
        val ca = cos(leanYaw); val sa = sin(leanYaw)
        val mx = bx + ca * (leanDist * 0.38f)
        val my = by + stemH * 0.52f
        val mz = bz + sa * (leanDist * 0.38f)
        val tx = bx + ca * leanDist
        val ty = by + stemH
        val tz = bz + sa * leanDist

        // Lower stem segment
        addSegmentStem(mb, bx, by, bz, mx, my, mz, radBot, (radBot + radTop) * 0.5f, sr * 0.88f, sg * 0.90f, sb * 0.88f)
        // Upper curved segment
        addSegmentStem(mb, mx, my, mz, tx, ty, tz, (radBot + radTop) * 0.5f, radTop, sr, sg, sb)
        return floatArrayOf(tx, ty, tz)
    }

    private fun addSegmentStem(
        mb: WorldTextileCommon.TextileMeshBuilder,
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        r0: Float, r1: Float,
        sr: Float, sg: Float, sb: Float
    ) {
        val dx = x1 - x0; val dy = y1 - y0; val dz = z1 - z0
        val len = max(1e-4f, sqrt(dx * dx + dy * dy + dz * dz))
        val ux = dx / len; val uy = dy / len; val uz = dz / len
        var rx = -uz; var ry = 0f; var rz = ux
        val rLen = sqrt(rx * rx + rz * rz)
        if (rLen < 1e-4f) { rx = 1f; ry = 0f; rz = 0f } else { rx /= rLen; rz /= rLen }
        val fx = uy * rz - uz * ry
        val fy = uz * rx - ux * rz
        val fz = ux * ry - uy * rx

        // 4-sided tapered prism stem (clean crisp silhouette, super fast)
        val dirs = arrayOf(
            floatArrayOf(rx, ry, rz),
            floatArrayOf(fx, fy, fz),
            floatArrayOf(-rx, -ry, -rz),
            floatArrayOf(-fx, -fy, -fz)
        )
        for (i in 0 until 4) {
            val d0 = dirs[i]; val d1 = dirs[(i + 1) and 3]
            val shade = if (i < 2) 1.0f else 0.86f
            mb.addQuadW(
                MatId.TREE_LEAVES,
                x0 + d0[0] * r0, y0 + d0[1] * r0, z0 + d0[2] * r0,
                x0 + d1[0] * r0, y0 + d1[1] * r0, z0 + d1[2] * r0,
                x1 + d1[0] * r1, y1 + d1[1] * r1, z1 + d1[2] * r1,
                x1 + d0[0] * r1, y1 + d0[1] * r1, z1 + d0[2] * r1,
                sr = sr * shade, sg = sg * shade, sb = sb * shade
            )
        }
    }

    // =========================================================================
    // MASTER DISPATCHER FOR ALL 12 ULTRA-DETAILED BOTANICAL SPECIES
    // =========================================================================
    fun addSpeciesCluster(
        mb: WorldTextileCommon.TextileMeshBuilder,
        species: FlowerSpecies,
        wx: Float, wz: Float,
        cr: Float, cg: Float, cb: Float,
        fSc: Float,
        seed: Int,
        ultraDetail: Boolean,
        isTropical: Boolean = false
    ) {
        val by = groundY(wx, wz)
        if (by < 0.55f) return
        when (species) {
            FlowerSpecies.ROSE_PEONY -> addRosePeonyCluster(mb, wx, by, wz, cr, cg, cb, fSc, seed, ultraDetail)
            FlowerSpecies.TULIP -> addTulipCluster(mb, wx, by, wz, cr, cg, cb, fSc, seed, ultraDetail)
            FlowerSpecies.SUNFLOWER -> addSunflowerClump(mb, wx, by, wz, cr, cg, cb, fSc, seed, ultraDetail)
            FlowerSpecies.LAVENDER_LUPINE -> addLavenderLupineSpire(mb, wx, by, wz, cr, cg, cb, fSc, seed, ultraDetail)
            FlowerSpecies.HYDRANGEA -> addHydrangeaBush(mb, wx, by, wz, cr, cg, cb, fSc, seed, ultraDetail)
            FlowerSpecies.LILY -> addTrumpetLilyCluster(mb, wx, by, wz, cr, cg, cb, fSc, seed, ultraDetail)
            FlowerSpecies.DAISY_COSMOS -> addDaisyCosmosCluster(mb, wx, by, wz, cr, cg, cb, fSc, seed, ultraDetail)
            FlowerSpecies.POPPY_ANEMONE -> addPoppyAnemoneCluster(mb, wx, by, wz, cr, cg, cb, fSc, seed, ultraDetail)
            FlowerSpecies.DAFFODIL -> addDaffodilCluster(mb, wx, by, wz, cr, cg, cb, fSc, seed, ultraDetail)
            FlowerSpecies.ORCHID_IRIS -> addOrchidIrisCluster(mb, wx, by, wz, cr, cg, cb, fSc, seed, ultraDetail)
            FlowerSpecies.HIBISCUS -> addHibiscusCluster(mb, wx, by, wz, cr, cg, cb, fSc, seed, ultraDetail)
            FlowerSpecies.BELLFLOWER_PARADISE -> {
                if (isTropical) addBirdOfParadiseCluster(mb, wx, by, wz, cr, cg, cb, fSc, seed, ultraDetail)
                else addBellflowerArchCluster(mb, wx, by, wz, cr, cg, cb, fSc, seed, ultraDetail)
            }
        }
    }

    // 1. MULTI-LAYERED GARDEN ROSE & PEONY (3 concentric petal whorls + rosebud + serrated leaves)
    private fun addRosePeonyCluster(
        mb: WorldTextileCommon.TextileMeshBuilder,
        wx: Float, by: Float, wz: Float,
        cr: Float, cg: Float, cb: Float, fSc: Float, seed: Int, ultra: Boolean
    ) {
        val leafCnt = if (ultra) 5 else 3
        for (li in 0 until leafCnt) {
            val la = (li.toFloat() / leafCnt) * TWO_PI + hash01(seed, 10 + li) * 0.55f
            addArchedLeaf(mb, wx, by + 0.06f * fSc, wz, la, 0.56f * fSc, 0.19f * fSc, 0.24f * fSc, 0.12f * fSc, 0.18f, 0.48f, 0.16f)
        }
        val blooms = if (ultra) 3 else 2
        val deepR = cr * 0.68f; val deepG = cg * 0.58f; val deepB = cb * 0.68f
        val tipR = clamp01(cr * 1.12f + 0.08f); val tipG = clamp01(cg * 1.10f + 0.08f); val tipB = clamp01(cb * 1.10f + 0.08f)
        for (bi in 0 until blooms) {
            val ba = (bi.toFloat() / blooms) * TWO_PI + hash01(seed, 20 + bi) * 0.8f
            val br = (0.14f + hash01(seed, 30 + bi) * 0.24f) * fSc
            val sx = wx + cos(ba) * br; val sz = wz + sin(ba) * br
            val h = (0.58f + hash01(seed, 40 + bi) * 0.34f) * fSc
            val top = addCurvedStem(mb, sx, by, sz, ba, 0.14f * fSc, h, 0.036f * fSc, 0.024f * fSc, 0.20f, 0.48f, 0.17f)
            val tx = top[0]; val ty = top[1]; val tz = top[2]
            addCalyxCup(mb, tx, ty, tz, 0.16f * fSc, 4, ba)
            // Outer recurved petals
            val outerN = if (ultra) 6 else 5
            for (pi in 0 until outerN) {
                val pa = ba + (pi.toFloat() / outerN) * TWO_PI
                addSculptedPetal(mb, tx, ty, tz, pa, 0.38f, -0.06f, 0.32f * fSc, 0.08f * fSc, 0.16f * fSc, cr * 0.88f, cg * 0.84f, cb * 0.88f, tipR, tipG, tipB, pointedTip = false)
            }
            // Middle cupped petals
            val midN = if (ultra) 5 else 4
            for (pi in 0 until midN) {
                val pa = ba + 0.35f + (pi.toFloat() / midN) * TWO_PI
                addSculptedPetal(mb, tx, ty + 0.02f * fSc, tz, pa, 0.72f, 0.36f, 0.24f * fSc, 0.06f * fSc, 0.13f * fSc, deepR, deepG, deepB, cr, cg, cb, pointedTip = false)
            }
            // Tight inner rosebud spiral heart
            for (pi in 0 until 3) {
                val pa = ba + 0.85f + (pi.toFloat() / 3f) * TWO_PI
                addSculptedPetal(mb, tx, ty + 0.04f * fSc, tz, pa, 1.12f, 0.88f, 0.15f * fSc, 0.04f * fSc, 0.08f * fSc, deepR * 0.85f, deepG * 0.82f, deepB * 0.85f, cr * 0.94f, cg * 0.90f, cb * 0.92f, pointedTip = false)
            }
        }
        // Unopened side rosebud on slender branching twig
        if (ultra) {
            val budA = hash01(seed, 55) * TWO_PI
            val top = addCurvedStem(mb, wx, by + 0.12f * fSc, wz, budA, 0.34f * fSc, 0.44f * fSc, 0.024f * fSc, 0.018f * fSc)
            mb.addEllipsoidW(MatId.CANVAS_COLOR, top[0], top[1] + 0.06f * fSc, top[2], 0.075f * fSc, 0.11f * fSc, 0.075f * fSc, 3, 5, deepR, deepG, deepB)
        }
    }

    // 2. SCULPTED SATIN GOBLET TULIP (6 staggered curved chalice petals + broad clasping leaves + dark stamens)
    private fun addTulipCluster(
        mb: WorldTextileCommon.TextileMeshBuilder,
        wx: Float, by: Float, wz: Float,
        cr: Float, cg: Float, cb: Float, fSc: Float, seed: Int, ultra: Boolean
    ) {
        val count = if (ultra) 4 else 3
        val throatR = cr * 0.56f; val throatG = cg * 0.50f; val throatB = cb * 0.56f
        val rimR = clamp01(cr * 1.14f + 0.06f); val rimG = clamp01(cg * 1.12f + 0.05f); val rimB = clamp01(cb * 1.08f + 0.04f)
        for (bi in 0 until count) {
            val ba = (bi.toFloat() / count) * TWO_PI + hash01(seed, 10 + bi) * 0.7f
            val br = (0.12f + hash01(seed, 20 + bi) * 0.24f) * fSc
            val sx = wx + cos(ba) * br; val sz = wz + sin(ba) * br
            // Broad tulip sword leaves clasping base
            addArchedLeaf(mb, sx, by + 0.02f, sz, ba + 0.4f, 0.48f * fSc, 0.14f * fSc, 0.34f * fSc, 0.24f * fSc, 0.24f, 0.58f, 0.28f)
            if (ultra) {
                addArchedLeaf(mb, sx, by + 0.02f, sz, ba + 3.2f, 0.44f * fSc, 0.12f * fSc, 0.30f * fSc, 0.20f * fSc, 0.22f, 0.54f, 0.26f)
            }
            val h = (0.54f + hash01(seed, 30 + bi) * 0.28f) * fSc
            val top = addCurvedStem(mb, sx, by, sz, ba, 0.09f * fSc, h, 0.032f * fSc, 0.024f * fSc, 0.24f, 0.60f, 0.26f)
            val tx = top[0]; val ty = top[1]; val tz = top[2]
            // 3 inner + 3 outer staggered overlapping cupped spoon petals forming true goblet!
            for (pi in 0 until 3) {
                val pa = ba + (pi / 3f) * TWO_PI
                addSculptedPetal(mb, tx, ty, tz, pa, 0.88f, 1.24f, 0.32f * fSc, 0.06f * fSc, 0.14f * fSc, throatR, throatG, throatB, rimR, rimG, rimB, pointedTip = false)
            }
            for (pi in 0 until 3) {
                val pa = ba + (PI / 3.0).toFloat() + (pi / 3f) * TWO_PI
                addSculptedPetal(mb, tx, ty - 0.01f * fSc, tz, pa, 0.72f, 1.10f, 0.33f * fSc, 0.065f * fSc, 0.145f * fSc, cr * 0.86f, cg * 0.82f, cb * 0.84f, rimR, rimG, rimB, pointedTip = false)
            }
            // Delicate dark-anthered golden pistil heart inside chalice
            mb.addCylinderW(MatId.CANVAS_COLOR, tx, ty + 0.03f * fSc, tz, 0.048f * fSc, 0.028f * fSc, 0.14f * fSc, 5, 0.96f, 0.84f, 0.18f)
        }
    }

    // 3. GIANT RADIANT SUN-TRACKING SUNFLOWER (tilted spiral seed dome + 14 double-ring pointed rays!)
    private fun addSunflowerClump(
        mb: WorldTextileCommon.TextileMeshBuilder,
        wx: Float, by: Float, wz: Float,
        cr: Float, cg: Float, cb: Float, fSc: Float, seed: Int, ultra: Boolean
    ) {
        val stalks = if (ultra) 3 else 2
        val baseRayR = clamp01(cr * 0.96f); val baseRayG = clamp01(cg * 0.76f); val baseRayB = cb * 0.42f
        val tipRayR = clamp01(cr * 1.06f + 0.06f); val tipRayG = clamp01(cg * 1.06f + 0.04f); val tipRayB = clamp01(cb * 1.04f)
        for (k in 0 until stalks) {
            val a = (k.toFloat() / stalks) * TWO_PI + hash01(seed, 10 + k) * 0.9f
            val sx = wx + cos(a) * 0.28f * fSc
            val sz = wz + sin(a) * 0.28f * fSc
            val h = (1.18f + hash01(seed, 20 + k) * 0.56f) * fSc
            val sunYaw = 0.65f + hash01(seed, 30 + k) * 0.55f
            val top = addCurvedStem(mb, sx, by, sz, sunYaw, 0.22f * fSc, h, 0.062f * fSc, 0.042f * fSc, 0.24f, 0.56f, 0.18f)
            // Broad heart-shaped angled leaves along the sturdy stalk
            addArchedLeaf(mb, sx + cos(sunYaw) * 0.08f * fSc, by + h * 0.36f, sz + sin(sunYaw) * 0.08f * fSc, a + 0.8f, 0.62f * fSc, 0.28f * fSc, 0.14f * fSc, -0.08f * fSc, 0.22f, 0.54f, 0.18f)
            addArchedLeaf(mb, sx + cos(sunYaw) * 0.14f * fSc, by + h * 0.64f, sz + sin(sunYaw) * 0.14f * fSc, a + 3.6f, 0.54f * fSc, 0.24f * fSc, 0.12f * fSc, -0.06f * fSc, 0.24f, 0.58f, 0.19f)

            val hx = top[0]; val hy = top[1]; val hz = top[2]
            val tilt = 0.58f + hash01(seed, 40 + k) * 0.24f
            // Green bract cup behind sunflower head
            mb.addEllipsoidW(MatId.TREE_LEAVES, hx - cos(sunYaw) * 0.06f * fSc, hy - 0.04f * fSc, hz - sin(sunYaw) * 0.06f * fSc, 0.20f * fSc, 0.14f * fSc, 0.20f * fSc, 3, 6, 0.22f, 0.52f, 0.18f)
            // Domed espresso-brown spiral seed disk + warm amber pollen ring
            mb.addEllipsoidW(MatId.TIMBER_DARK, hx + cos(sunYaw) * 0.04f * fSc, hy + 0.02f * fSc, hz + sin(sunYaw) * 0.04f * fSc, 0.21f * fSc, 0.16f * fSc, 0.21f * fSc, 3, 7, 0.24f, 0.14f, 0.07f)
            mb.addEllipsoidW(MatId.CANVAS_COLOR, hx + cos(sunYaw) * 0.06f * fSc, hy + 0.03f * fSc, hz + sin(sunYaw) * 0.06f * fSc, 0.13f * fSc, 0.11f * fSc, 0.13f * fSc, 2, 6, 0.42f, 0.25f, 0.09f)

            // Double-layered pointed golden ray petals tilted toward the sun!
            val outerN = if (ultra) 9 else 7
            val innerN = if (ultra) 7 else 5
            for (pi in 0 until outerN) {
                val pa = (pi.toFloat() / outerN) * TWO_PI + a
                addSculptedPetal(mb, hx, hy, hz, pa, 0.12f, -0.08f, 0.48f * fSc, 0.065f * fSc, 0.105f * fSc, baseRayR, baseRayG, baseRayB, tipRayR, tipRayG, tipRayB, sunYaw, tilt, pointedTip = true)
            }
            for (pi in 0 until innerN) {
                val pa = (pi.toFloat() / innerN) * TWO_PI + a + 0.26f
                addSculptedPetal(mb, hx, hy + 0.02f * fSc, hz, pa, 0.24f, 0.04f, 0.40f * fSc, 0.055f * fSc, 0.088f * fSc, baseRayR, baseRayG, baseRayB, tipRayR, tipRayG, tipRayB, sunYaw, tilt, pointedTip = true)
            }
        }
    }

    // 4. BOTANICAL LAVENDER & LUPINE SPIRES (tiered whorls of 3D micro-florets + silvery-sage tuft)
    private fun addLavenderLupineSpire(
        mb: WorldTextileCommon.TextileMeshBuilder,
        wx: Float, by: Float, wz: Float,
        cr: Float, cg: Float, cb: Float, fSc: Float, seed: Int, ultra: Boolean
    ) {
        // Silvery-sage basal radiating needle leaves
        val lCnt = if (ultra) 6 else 4
        for (li in 0 until lCnt) {
            val la = (li.toFloat() / lCnt) * TWO_PI + hash01(seed, 5 + li) * 0.4f
            addArchedLeaf(mb, wx, by + 0.04f, wz, la, 0.48f * fSc, 0.075f * fSc, 0.26f * fSc, 0.14f * fSc, 0.34f, 0.56f, 0.36f)
        }
        val spires = if (ultra) 5 else 4
        val tiers = if (ultra) 5 else 4
        for (si in 0 until spires) {
            val a = (si.toFloat() / spires) * TWO_PI + hash01(seed, 20 + si) * 0.65f
            val r = (0.10f + hash01(seed, 30 + si) * 0.22f) * fSc
            val sx = wx + cos(a) * r; val sz = wz + sin(a) * r
            val stemH = (0.48f + hash01(seed, 40 + si) * 0.22f) * fSc
            val top = addCurvedStem(mb, sx, by, sz, a, 0.16f * fSc, stemH, 0.022f * fSc, 0.016f * fSc, 0.32f, 0.54f, 0.34f)
            val spireH = (0.46f + hash01(seed, 50 + si) * 0.24f) * fSc
            // Stacked tapering whorls of sculpted 3D micro-florets!
            for (ti in 0 until tiers) {
                val tFrac = ti.toFloat() / (tiers - 1).coerceAtLeast(1)
                val fy = top[1] + tFrac * spireH
                val fx = top[0] + cos(a) * (tFrac * 0.08f * fSc)
                val fz = top[2] + sin(a) * (tFrac * 0.08f * fSc)
                val wRad = (0.115f * (1f - tFrac * 0.58f)) * fSc
                val shade = 0.84f + tFrac * 0.28f
                val fr = clamp01(cr * shade); val fg = clamp01(cg * shade); val fb = clamp01(cb * shade)
                // Central floret bud core + 3 radiating micro-floret petals per tier
                mb.addEllipsoidW(MatId.CANVAS_COLOR, fx, fy, fz, wRad * 0.72f, 0.068f * fSc, wRad * 0.72f, 2, 5, fr * 0.88f, fg * 0.88f, fb * 0.88f)
                for (fi in 0 until 3) {
                    val fa = a + ti * 1.05f + (fi / 3f) * TWO_PI
                    val px = fx + cos(fa) * wRad * 0.75f
                    val pz = fz + sin(fa) * wRad * 0.75f
                    mb.addEllipsoidW(MatId.CANVAS_COLOR, px, fy, pz, wRad * 0.58f, 0.052f * fSc, wRad * 0.58f, 2, 4, fr, fg, fb)
                }
            }
        }
    }

    // 5. LUSH HYDRANGEA BLOSSOM DOME (12-16 individual sculpted 4-petal mini-blossoms with pastel gradient!)
    private fun addHydrangeaBush(
        mb: WorldTextileCommon.TextileMeshBuilder,
        wx: Float, by: Float, wz: Float,
        cr: Float, cg: Float, cb: Float, fSc: Float, seed: Int, ultra: Boolean
    ) {
        // Broad toothed deep-emerald shrub foliage base
        val lCnt = if (ultra) 6 else 4
        for (li in 0 until lCnt) {
            val la = (li.toFloat() / lCnt) * TWO_PI + hash01(seed, 7 + li) * 0.45f
            addArchedLeaf(mb, wx, by + 0.14f * fSc, wz, la, 0.72f * fSc, 0.30f * fSc, 0.22f * fSc, 0.04f * fSc, 0.17f, 0.46f, 0.18f)
        }
        val domes = if (ultra) 2 else 1
        for (di in 0 until domes) {
            val da = hash01(seed, 18 + di) * TWO_PI
            val dr = if (di == 0) 0.08f * fSc else 0.36f * fSc
            val dx = wx + cos(da) * dr; val dz = wz + sin(da) * dr
            val domeY = by + (if (di == 0) 0.56f else 0.44f) * fSc
            val domeR = (if (di == 0) 0.34f else 0.27f) * fSc
            // Stem & inner shadow core
            mb.addCylinderW(MatId.TREE_LEAVES, dx, by, dz, 0.055f * fSc, 0.040f * fSc, domeY - by, 5, 0.20f, 0.46f, 0.18f)
            mb.addEllipsoidW(MatId.TREE_LEAVES, dx, domeY - 0.02f * fSc, dz, domeR * 0.78f, domeR * 0.65f, domeR * 0.78f, 2, 5, cr * 0.45f, cg * 0.50f, cb * 0.52f)

            // Individual 4-petal mini-florets clustered over the hemisphere with natural pH hue gradient!
            val floretN = if (ultra) 13 else 9
            val golden = 2.3999632f
            for (fi in 0 until floretN) {
                val u = (fi + 0.5f) / floretN
                val phi = sqrt(u) * 1.25f
                val theta = fi * golden + hash01(seed, 40 + fi) * 0.4f
                val fx = dx + sin(phi) * cos(theta) * domeR
                val fy = domeY + cos(phi) * domeR * 0.84f
                val fz = dz + sin(phi) * sin(theta) * domeR
                // Subtle real hydrangea color variation across the umbel
                val shift = (hash01(seed, 80 + fi) - 0.5f) * 0.18f
                val fr = clamp01(cr + shift * 0.9f + (1f - u) * 0.10f)
                val fg = clamp01(cg + shift * 0.4f + (1f - u) * 0.10f)
                val fb = clamp01(cb - shift * 0.7f + (1f - u) * 0.08f)
                val pSz = 0.115f * fSc
                for (pi in 0 until 4) {
                    val pa = theta + pi * HALF_PI
                    val pca = cos(pa); val psa = sin(pa)
                    val psx = -psa * pSz * 0.55f; val psz = pca * pSz * 0.55f
                    mb.addQuadW(
                        MatId.CANVAS_COLOR,
                        fx - psx * 0.35f, fy, fz - psz * 0.35f,
                        fx + psx * 0.35f, fy, fz + psz * 0.35f,
                        fx + pca * pSz + psx, fy + 0.025f * fSc, fz + psa * pSz + psz,
                        fx + pca * pSz - psx, fy + 0.025f * fSc, fz + psa * pSz - psz,
                        sr = fr, sg = fg, sb = fb, doubleSided = true
                    )
                }
            }
        }
    }

    // 6. GRACEFUL TRUMPET LILY (6 recurved pointed star petals + long protruding tangerine-anther stamens!)
    private fun addTrumpetLilyCluster(
        mb: WorldTextileCommon.TextileMeshBuilder,
        wx: Float, by: Float, wz: Float,
        cr: Float, cg: Float, cb: Float, fSc: Float, seed: Int, ultra: Boolean
    ) {
        val stalks = if (ultra) 3 else 2
        val throatR = clamp01(cr * 0.82f + 0.14f); val throatG = clamp01(cg * 0.92f + 0.08f); val throatB = clamp01(cb * 0.65f)
        for (bi in 0 until stalks) {
            val ba = (bi.toFloat() / stalks) * TWO_PI + hash01(seed, 10 + bi) * 0.8f
            val sx = wx + cos(ba) * 0.18f * fSc; val sz = wz + sin(ba) * 0.18f * fSc
            val h = (0.76f + hash01(seed, 20 + bi) * 0.36f) * fSc
            val top = addCurvedStem(mb, sx, by, sz, ba, 0.18f * fSc, h, 0.036f * fSc, 0.024f * fSc, 0.22f, 0.56f, 0.20f)
            // Whorled narrow lily leaves midway up stalk
            for (li in 0 until 3) {
                addArchedLeaf(mb, sx + cos(ba) * 0.06f * fSc, by + h * (0.28f + li * 0.16f), sz + sin(ba) * 0.06f * fSc, ba + li * 2.1f, 0.44f * fSc, 0.085f * fSc, 0.12f * fSc, -0.04f * fSc, 0.20f, 0.54f, 0.18f)
            }
            val tx = top[0]; val ty = top[1]; val tz = top[2]
            val tilt = 0.52f
            // 6 dramatic recurved pointed star-trumpet petals
            for (pi in 0 until 6) {
                val pa = ba + (pi / 6f) * TWO_PI
                addSculptedPetal(mb, tx, ty, tz, pa, 0.78f, -0.14f, 0.42f * fSc, 0.055f * fSc, 0.125f * fSc, throatR, throatG, throatB, cr, cg, cb, ba, tilt, pointedTip = true)
            }
            // Protruding curved stamens with bright rust-orange pollen anthers!
            val stN = if (ultra) 4 else 3
            val dirX = cos(ba) * sin(tilt); val dirY = cos(tilt); val dirZ = sin(ba) * sin(tilt)
            for (si in 0 until stN) {
                val sa = (si.toFloat() / stN) * TWO_PI + ba
                val ax = tx + dirX * 0.26f * fSc + cos(sa) * 0.07f * fSc
                val ay = ty + dirY * 0.26f * fSc + 0.04f * fSc
                val az = tz + dirZ * 0.26f * fSc + sin(sa) * 0.07f * fSc
                mb.addBoxW(MatId.CANVAS_COLOR, ax, ay, az, 0.042f * fSc, 0.042f * fSc, 0.062f * fSc, 0.96f, 0.42f, 0.08f)
            }
        }
    }

    // 7. DELICATE COSMOS & MEADOW DAISY (8 sculpted radiating ray petals + raised textured golden button dome)
    private fun addDaisyCosmosCluster(
        mb: WorldTextileCommon.TextileMeshBuilder,
        wx: Float, by: Float, wz: Float,
        cr: Float, cg: Float, cb: Float, fSc: Float, seed: Int, ultra: Boolean
    ) {
        val lCnt = if (ultra) 4 else 3
        for (li in 0 until lCnt) {
            addArchedLeaf(mb, wx, by + 0.04f, wz, (li.toFloat() / lCnt) * TWO_PI + 0.3f, 0.46f * fSc, 0.09f * fSc, 0.20f * fSc, 0.08f * fSc, 0.24f, 0.60f, 0.22f)
        }
        val blooms = if (ultra) 5 else 3
        for (bi in 0 until blooms) {
            val ba = (bi.toFloat() / blooms) * TWO_PI + hash01(seed, 10 + bi) * 0.8f
            val br = (0.10f + hash01(seed, 20 + bi) * 0.30f) * fSc
            val sx = wx + cos(ba) * br; val sz = wz + sin(ba) * br
            val h = (0.50f + hash01(seed, 30 + bi) * 0.38f) * fSc
            val top = addCurvedStem(mb, sx, by, sz, ba, 0.15f * fSc, h, 0.022f * fSc, 0.015f * fSc, 0.25f, 0.62f, 0.22f)
            val tx = top[0]; val ty = top[1]; val tz = top[2]
            val tilt = 0.22f
            val pCnt = if (ultra) 8 else 6
            for (pi in 0 until pCnt) {
                val pa = ba + (pi.toFloat() / pCnt) * TWO_PI
                addSculptedPetal(mb, tx, ty, tz, pa, 0.16f, 0.04f, 0.28f * fSc, 0.036f * fSc, 0.072f * fSc, cr * 0.90f, cg * 0.90f, cb * 0.92f, clamp01(cr * 1.06f), clamp01(cg * 1.06f), clamp01(cb * 1.06f), ba, tilt, pointedTip = false)
            }
            // Raised golden button disk
            mb.addEllipsoidW(MatId.CANVAS_COLOR, tx, ty + 0.035f * fSc, tz, 0.095f * fSc, 0.062f * fSc, 0.095f * fSc, 2, 6, 1.00f, 0.78f, 0.12f)
        }
    }

    // 8. SILKY BOWL POPPY & ANEMONE (5 ruffled silk petals with dark velvet blotches + jade seed pod + nodding bud!)
    private fun addPoppyAnemoneCluster(
        mb: WorldTextileCommon.TextileMeshBuilder,
        wx: Float, by: Float, wz: Float,
        cr: Float, cg: Float, cb: Float, fSc: Float, seed: Int, ultra: Boolean
    ) {
        for (li in 0 until 3) {
            addArchedLeaf(mb, wx, by + 0.03f, wz, (li / 3f) * TWO_PI + 0.5f, 0.50f * fSc, 0.15f * fSc, 0.22f * fSc, 0.10f * fSc, 0.22f, 0.52f, 0.20f)
        }
        val blooms = if (ultra) 4 else 3
        for (bi in 0 until blooms) {
            val ba = (bi.toFloat() / blooms) * TWO_PI + hash01(seed, 10 + bi) * 0.9f
            val br = (0.12f + hash01(seed, 20 + bi) * 0.26f) * fSc
            val sx = wx + cos(ba) * br; val sz = wz + sin(ba) * br
            val h = (0.56f + hash01(seed, 30 + bi) * 0.34f) * fSc
            val top = addCurvedStem(mb, sx, by, sz, ba, 0.16f * fSc, h, 0.025f * fSc, 0.016f * fSc, 0.24f, 0.54f, 0.20f)
            val tx = top[0]; val ty = top[1]; val tz = top[2]
            // 5 wide silky ruffled bowl petals with dramatic velvety dark throat shading
            for (pi in 0 until 5) {
                val pa = ba + (pi / 5f) * TWO_PI
                val ruffle = if (pi % 2 == 0) 0.10f else -0.05f
                addSculptedPetal(mb, tx, ty, tz, pa, 0.62f + ruffle, 0.22f - ruffle, 0.32f * fSc, 0.08f * fSc, 0.18f * fSc, cr * 0.32f, cg * 0.16f, cb * 0.18f, clamp01(cr * 1.08f), clamp01(cg * 1.04f), clamp01(cb * 1.04f), ba, 0.16f, pointedTip = false)
            }
            // Sculpted dark purple-black stamen halo + jade-green central seed pod
            mb.addCylinderW(MatId.TIMBER_DARK, tx, ty + 0.02f * fSc, tz, 0.095f * fSc, 0.082f * fSc, 0.06f * fSc, 6, 0.14f, 0.11f, 0.15f)
            mb.addEllipsoidW(MatId.TREE_LEAVES, tx, ty + 0.065f * fSc, tz, 0.058f * fSc, 0.062f * fSc, 0.058f * fSc, 2, 5, 0.36f, 0.64f, 0.26f)
        }
        // Signature nodding unopened hairy green poppy bud
        if (ultra) {
            val budA = hash01(seed, 71) * TWO_PI
            val top = addCurvedStem(mb, wx, by, wz, budA, 0.28f * fSc, 0.48f * fSc, 0.022f * fSc, 0.015f * fSc)
            mb.addEllipsoidW(MatId.TREE_LEAVES, top[0] + cos(budA) * 0.05f * fSc, top[1] - 0.04f * fSc, top[2] + sin(budA) * 0.05f * fSc, 0.065f * fSc, 0.095f * fSc, 0.065f * fSc, 2, 5, 0.28f, 0.56f, 0.22f)
        }
    }

    // 9. TRUMPET CORONA DAFFODIL / NARCISSUS (6 crisp star petals + projecting fluted saffron-gold trumpet!)
    private fun addDaffodilCluster(
        mb: WorldTextileCommon.TextileMeshBuilder,
        wx: Float, by: Float, wz: Float,
        cr: Float, cg: Float, cb: Float, fSc: Float, seed: Int, ultra: Boolean
    ) {
        // Upright slender strap sword leaves
        val lCnt = if (ultra) 5 else 3
        for (li in 0 until lCnt) {
            val la = (li.toFloat() / lCnt) * TWO_PI + 0.25f
            addArchedLeaf(mb, wx, by + 0.02f, wz, la, 0.56f * fSc, 0.068f * fSc, 0.44f * fSc, 0.36f * fSc, 0.20f, 0.56f, 0.24f)
        }
        val blooms = if (ultra) 4 else 3
        // Outer star petals are luminous pale lemon/ivory; central corona trumpet glows deep gold/saffron!
        val starR = clamp01(cr * 0.45f + 0.55f); val starG = clamp01(cg * 0.45f + 0.53f); val starB = clamp01(cb * 0.35f + 0.46f)
        val cupR = 1.00f; val cupG = clamp01(cg * 0.72f + 0.14f); val cupB = 0.08f
        for (bi in 0 until blooms) {
            val ba = (bi.toFloat() / blooms) * TWO_PI + hash01(seed, 10 + bi) * 0.8f
            val br = (0.10f + hash01(seed, 20 + bi) * 0.24f) * fSc
            val sx = wx + cos(ba) * br; val sz = wz + sin(ba) * br
            val h = (0.54f + hash01(seed, 30 + bi) * 0.28f) * fSc
            val top = addCurvedStem(mb, sx, by, sz, ba, 0.10f * fSc, h, 0.028f * fSc, 0.020f * fSc, 0.22f, 0.58f, 0.22f)
            val tx = top[0]; val ty = top[1]; val tz = top[2]
            val tilt = 0.68f
            // 6 crisp star-shaped perianth petals
            for (pi in 0 until 6) {
                val pa = ba + (pi / 6f) * TWO_PI
                addSculptedPetal(mb, tx, ty, tz, pa, 0.14f, 0.02f, 0.28f * fSc, 0.045f * fSc, 0.095f * fSc, starR * 0.94f, starG * 0.94f, starB * 0.90f, starR, starG, starB, ba, tilt, pointedTip = true)
            }
            // Projecting fluted 5-petal corona trumpet cup!
            for (pi in 0 until 5) {
                val pa = ba + (pi / 5f) * TWO_PI
                addSculptedPetal(mb, tx, ty + 0.02f * fSc, tz, pa, 1.18f, 0.92f, 0.22f * fSc, 0.048f * fSc, 0.072f * fSc, cupR * 0.88f, cupG * 0.78f, cupB, cupR, cupG, cupB, ba, tilt, pointedTip = false)
            }
        }
    }

    // 10. EXOTIC ORCHID & BEARDED IRIS (asymmetric 3 arched standards + 2 lateral wings + contrasting ruffled lip!)
    private fun addOrchidIrisCluster(
        mb: WorldTextileCommon.TextileMeshBuilder,
        wx: Float, by: Float, wz: Float,
        cr: Float, cg: Float, cb: Float, fSc: Float, seed: Int, ultra: Boolean
    ) {
        // Fan of upright arching iris/orchid sword leaves
        for (li in 0 until 4) {
            val la = (li / 4f) * TWO_PI + hash01(seed, 5 + li) * 0.4f
            addArchedLeaf(mb, wx, by + 0.02f, wz, la, 0.60f * fSc, 0.11f * fSc, 0.46f * fSc, 0.34f * fSc, 0.22f, 0.56f, 0.26f)
        }
        val blooms = if (ultra) 3 else 2
        val lipR = clamp01(cr * 0.75f + 0.25f); val lipG = clamp01(0.76f - cg * 0.20f); val lipB = clamp01(cb * 0.40f + 0.12f)
        for (bi in 0 until blooms) {
            val ba = (bi.toFloat() / blooms) * TWO_PI + hash01(seed, 10 + bi) * 0.8f
            val sx = wx + cos(ba) * 0.18f * fSc; val sz = wz + sin(ba) * 0.18f * fSc
            val h = (0.72f + hash01(seed, 20 + bi) * 0.34f) * fSc
            val top = addCurvedStem(mb, sx, by, sz, ba, 0.18f * fSc, h, 0.032f * fSc, 0.020f * fSc, 0.22f, 0.56f, 0.24f)
            val tx = top[0]; val ty = top[1]; val tz = top[2]
            val tilt = 0.56f
            // 3 upright arched dorsal standards
            for (si in -1..1) {
                val pa = ba + PI.toFloat() + si * 0.85f
                addSculptedPetal(mb, tx, ty, tz, pa, 0.92f, 0.54f, 0.32f * fSc, 0.055f * fSc, 0.125f * fSc, cr * 0.82f, cg * 0.82f, cb * 0.86f, clamp01(cr * 1.12f), clamp01(cg * 1.10f), clamp01(cb * 1.12f), ba, tilt, pointedTip = true)
            }
            // 2 broad flaring lateral wings
            for (side in floatArrayOf(-1f, 1f)) {
                val pa = ba + side * 1.32f
                addSculptedPetal(mb, tx, ty, tz, pa, 0.30f, 0.05f, 0.30f * fSc, 0.06f * fSc, 0.145f * fSc, cr, cg, cb, clamp01(cr + 0.12f), clamp01(cg + 0.10f), clamp01(cb + 0.12f), ba, tilt, pointedTip = false)
            }
            // Signature contrasting lower orchid/iris labellum lip with golden beard
            addSculptedPetal(mb, tx, ty - 0.02f * fSc, tz, ba, 0.08f, -0.45f, 0.34f * fSc, 0.075f * fSc, 0.16f * fSc, 0.98f, 0.78f, 0.14f, lipR, lipG, lipB, ba, tilt, pointedTip = false)
        }
    }

    // 11. TROPICAL HIBISCUS (5 wide overlapping flaring scalloped petals + crimson throat + long pollen stamen column!)
    private fun addHibiscusCluster(
        mb: WorldTextileCommon.TextileMeshBuilder,
        wx: Float, by: Float, wz: Float,
        cr: Float, cg: Float, cb: Float, fSc: Float, seed: Int, ultra: Boolean
    ) {
        val lCnt = if (ultra) 5 else 3
        for (li in 0 until lCnt) {
            addArchedLeaf(mb, wx, by + 0.10f * fSc, wz, (li.toFloat() / lCnt) * TWO_PI + 0.4f, 0.64f * fSc, 0.25f * fSc, 0.24f * fSc, 0.06f * fSc, 0.16f, 0.50f, 0.16f)
        }
        val blooms = if (ultra) 3 else 2
        val throatR = clamp01(cr * 0.55f + 0.18f); val throatG = cg * 0.20f; val throatB = cb * 0.25f
        for (bi in 0 until blooms) {
            val ba = (bi.toFloat() / blooms) * TWO_PI + hash01(seed, 10 + bi) * 0.8f
            val sx = wx + cos(ba) * 0.20f * fSc; val sz = wz + sin(ba) * 0.20f * fSc
            val h = (0.66f + hash01(seed, 20 + bi) * 0.34f) * fSc
            val top = addCurvedStem(mb, sx, by, sz, ba, 0.20f * fSc, h, 0.038f * fSc, 0.026f * fSc, 0.20f, 0.50f, 0.17f)
            val tx = top[0]; val ty = top[1]; val tz = top[2]
            val tilt = 0.46f
            addCalyxCup(mb, tx, ty, tz, 0.15f * fSc, 4, ba)
            for (pi in 0 until 5) {
                val pa = ba + (pi / 5f) * TWO_PI
                addSculptedPetal(mb, tx, ty, tz, pa, 0.48f, 0.06f, 0.38f * fSc, 0.075f * fSc, 0.185f * fSc, throatR, throatG, throatB, clamp01(cr * 1.08f), clamp01(cg * 1.05f), clamp01(cb * 1.05f), ba, tilt, pointedTip = false)
            }
            // Signature elongated projecting hibiscus stamen column tipped with golden pollen puffs!
            val dirX = cos(ba) * sin(tilt); val dirY = cos(tilt); val dirZ = sin(ba) * sin(tilt)
            val colEndX = tx + dirX * 0.36f * fSc
            val colEndY = ty + dirY * 0.36f * fSc
            val colEndZ = tz + dirZ * 0.36f * fSc
            addSegmentStem(mb, tx, ty, tz, colEndX, colEndY, colEndZ, 0.024f * fSc, 0.014f * fSc, 0.94f, 0.22f, 0.28f)
            mb.addEllipsoidW(MatId.CANVAS_COLOR, colEndX, colEndY, colEndZ, 0.068f * fSc, 0.068f * fSc, 0.068f * fSc, 2, 5, 1.00f, 0.88f, 0.14f)
        }
    }

    // 12A. HANGING BELLFLOWER / FOXGLOVE ARCH (graceful arching stem with dangling 3D sculpted flared bells!)
    private fun addBellflowerArchCluster(
        mb: WorldTextileCommon.TextileMeshBuilder,
        wx: Float, by: Float, wz: Float,
        cr: Float, cg: Float, cb: Float, fSc: Float, seed: Int, ultra: Boolean
    ) {
        for (li in 0 until 4) {
            addArchedLeaf(mb, wx, by + 0.03f, wz, (li / 4f) * TWO_PI + 0.2f, 0.52f * fSc, 0.14f * fSc, 0.28f * fSc, 0.16f * fSc, 0.20f, 0.56f, 0.20f)
        }
        val arches = if (ultra) 3 else 2
        val bellCnt = if (ultra) 4 else 3
        for (ai in 0 until arches) {
            val ba = (ai.toFloat() / arches) * TWO_PI + hash01(seed, 10 + ai) * 0.7f
            val sx = wx + cos(ba) * 0.14f * fSc; val sz = wz + sin(ba) * 0.14f * fSc
            val h = (0.86f + hash01(seed, 20 + ai) * 0.34f) * fSc
            val archDist = 0.42f * fSc
            val top = addCurvedStem(mb, sx, by, sz, ba, archDist, h, 0.028f * fSc, 0.016f * fSc, 0.22f, 0.56f, 0.20f)
            // Hang sculpted flared 3D bell blossoms along the upper arch!
            for (bi in 0 until bellCnt) {
                val frac = 0.48f + (bi.toFloat() / bellCnt) * 0.50f
                val bx = sx + (top[0] - sx) * frac + cos(ba) * 0.08f * fSc
                val byPos = by + (top[1] - by) * frac - 0.03f * fSc
                val bz = sz + (top[2] - sz) * frac + sin(ba) * 0.08f * fSc
                val bScale = (1.05f - bi * 0.12f) * fSc
                // Inverted flared bell cone + scalloped rim + peeking golden pistil
                mb.addCylinderW(MatId.CANVAS_COLOR, bx, byPos - 0.19f * bScale, bz, 0.11f * bScale, 0.032f * bScale, 0.19f * bScale, 5, cr, cg, cb, capTop = true)
                mb.addBoxW(MatId.CANVAS_COLOR, bx, byPos - 0.22f * bScale, bz, 0.036f * bScale, 0.048f * bScale, 0.036f * bScale, 1.00f, 0.88f, 0.20f)
            }
        }
    }

    // 12B. EXOTIC BIRD OF PARADISE (tropical banana-like paddle leaves + horizontal bract + fiery orange & cobalt crest!)
    private fun addBirdOfParadiseCluster(
        mb: WorldTextileCommon.TextileMeshBuilder,
        wx: Float, by: Float, wz: Float,
        cr: Float, cg: Float, cb: Float, fSc: Float, seed: Int, ultra: Boolean
    ) {
        val lCnt = if (ultra) 5 else 3
        for (li in 0 until lCnt) {
            addArchedLeaf(mb, wx, by + 0.05f, wz, (li.toFloat() / lCnt) * TWO_PI + 0.3f, 0.78f * fSc, 0.22f * fSc, 0.62f * fSc, 0.44f * fSc, 0.16f, 0.48f, 0.22f)
        }
        val stalks = if (ultra) 3 else 2
        for (si in 0 until stalks) {
            val ba = (si.toFloat() / stalks) * TWO_PI + hash01(seed, 10 + si) * 0.8f
            val sx = wx + cos(ba) * 0.18f * fSc; val sz = wz + sin(ba) * 0.18f * fSc
            val h = (0.96f + hash01(seed, 20 + si) * 0.36f) * fSc
            val top = addCurvedStem(mb, sx, by, sz, ba, 0.18f * fSc, h, 0.038f * fSc, 0.028f * fSc, 0.18f, 0.52f, 0.24f)
            val tx = top[0]; val ty = top[1]; val tz = top[2]
            val ca = cos(ba); val sa = sin(ba)
            // Horizontal boat-shaped crimson-edged green spathe bract
            mb.addRotBoxW(MatId.TREE_LEAVES, tx + ca * 0.14f * fSc, ty - 0.04f * fSc, tz + sa * 0.14f * fSc, 0.36f * fSc, 0.09f * fSc, 0.09f * fSc, -ba, 0.22f, 0.52f, 0.24f)
            // 3 fiery tangerine-gold upright crest petals
            for (ci in 0 until 3) {
                val ox = tx + ca * (0.04f + ci * 0.08f) * fSc
                val oz = tz + sa * (0.04f + ci * 0.08f) * fSc
                addSculptedPetal(mb, ox, ty + 0.04f * fSc, oz, ba + (ci - 1) * 0.28f, 1.05f, 1.32f, 0.32f * fSc, 0.042f * fSc, 0.072f * fSc, 0.98f, 0.38f, 0.06f, 1.00f, 0.62f, 0.08f, pointedTip = true)
            }
            // Electric cobalt-blue arrow tongue
            addSculptedPetal(mb, tx + ca * 0.14f * fSc, ty + 0.03f * fSc, tz + sa * 0.14f * fSc, ba, 0.52f, 0.34f, 0.26f * fSc, 0.038f * fSc, 0.062f * fSc, 0.12f, 0.32f, 0.96f, 0.24f, 0.58f, 1.00f, pointedTip = true)
        }
    }
}
