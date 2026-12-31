package com.example.anno3d

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

internal enum class MushroomSpecies {
    PORCINI,
    SHIITAKE,
    BUTTON,
    CREMINI,
    CHANTERELLE,
    OYSTER
}

/**
 * Ultra-Precision Botanical, Timber-Truss & Artisanal Props Builder for the
 * Anno 1800 Woodland Mushroom Cultivation Farm ("아노 버섯 재배장").
 *
 * Modular companion to [WorldMushroomFarmBuilder] using [ArsenalMeshBuilder] PBR shaders:
 * - Species-distinct 3D sculpted edible mushrooms (bulbous Porcini, inclined Shiitake,
 *   fan-tiered Pearl Oyster shelves, golden trumpet Chanterelles, plump Button & Cremini)
 * - Woven willow harvest baskets with braided rims, arched carry handles & linen liners
 * - East Wing: Twin mist-cooled timber-truss & thick-thatch Mushroom Cultivation Pavilions
 *   with knee braces, overhead copper misting pipes, hanging spawn bags, 3-tier compost racks & louvers
 * - West Wing: Vine-draped Oak-Log Shiitake Pergola (4 A-frame bark-log rows with beeswax spawn plugs)
 *   + Artisanal Ashlar-Stone Springwater Log-Soaking Basin, Oak Cistern Pump & Inoculation Bench
 * - South Yard: Iron-strapped Compost & Golden Sawdust Bays, Wheelbarrow & Tools, Multi-Tier
 *   Sun-Drying Trestles with hanging mushroom garlands, Brass-Scale Weighing Table, and
 *   a True 10-Spoked Vertical-Wheel Artisan Mushroom Market Handcart!
 */
internal object WorldMushroomFarmDetails {

    private const val TWO_PI = (PI * 2.0).toFloat()

    // =========================================================================
    // 1. ARCHITECTURAL ROOFING & BOTANICAL MUSHROOM PRIMITIVES
    // =========================================================================

    /** Outward-normal CCW triangle helper on ArsenalMeshBuilder via degenerate-free 3-pt quad or direct slope. */
    private fun addGableTriangleZ(
        m: ArsenalMeshBuilder,
        mat: MatId,
        lx0: Float, lx1: Float, lcx: Float,
        yBase: Float, yPeak: Float, lz: Float,
        facingSouth: Boolean,
        r: Float, g: Float, b: Float,
        custom: CustomWorldMat = CustomWorldMat.NONE
    ) {
        val midX = lcx
        if (facingSouth) {
            m.addQuad(mat, lx0, yBase, lz, lx1, yBase, lz, midX + 0.01f, yPeak, lz, midX - 0.01f, yPeak, lz, 0f, 0f, 2f, 1.4f, r, g, b, custom)
        } else {
            m.addQuad(mat, lx1, yBase, lz, lx0, yBase, lz, midX - 0.01f, yPeak, lz, midX + 0.01f, yPeak, lz, 0f, 0f, 2f, 1.4f, r, g, b, custom)
        }
    }

    private fun addGableTriangleX(
        m: ArsenalMeshBuilder,
        mat: MatId,
        lz0: Float, lz1: Float, lcz: Float,
        yBase: Float, yPeak: Float, lx: Float,
        facingEast: Boolean,
        r: Float, g: Float, b: Float,
        custom: CustomWorldMat = CustomWorldMat.NONE
    ) {
        val midZ = lcz
        if (facingEast) {
            m.addQuad(mat, lx, yBase, lz1, lx, yBase, lz0, lx, yPeak, midZ - 0.01f, lx, yPeak, midZ + 0.01f, 0f, 0f, 2f, 1.4f, r, g, b, custom)
        } else {
            m.addQuad(mat, lx, yBase, lz0, lx, yBase, lz1, lx, yPeak, midZ + 0.01f, lx, yPeak, midZ - 0.01f, 0f, 0f, 2f, 1.4f, r, g, b, custom)
        }
    }

    /**
     * Thick Sculpted Pitched Gable Roof with visible fascia thickness, overhanging eaves,
     * exposed rafter tails, timber bargeboards, and crossed ridge-saddle wind-boards.
     */
    fun addThickGableRoof(
        m: ArsenalMeshBuilder,
        mat: MatId,
        lcx: Float, yEave: Float, lcz: Float,
        spanX: Float, spanZ: Float, ridgeH: Float,
        ridgeAlongX: Boolean,
        r: Float, g: Float, b: Float,
        custom: CustomWorldMat = CustomWorldMat.NONE,
        gableMat: MatId = MatId.WALL_CREAM,
        gableR: Float = 0.88f, gableG: Float = 0.83f, gableB: Float = 0.72f,
        drawGables: Boolean = true,
        drawRafterTails: Boolean = true,
        drawCrossedWindBoards: Boolean = false,
        roofThickness: Float = 0.22f
    ) {
        val hx = spanX * 0.5f; val hz = spanZ * 0.5f
        val yTop = yEave + ridgeH
        val rt = roofThickness

        if (ridgeAlongX) {
            // South & North upper roof slopes (CCW outward normals)
            m.addQuad(mat, lcx - hx, yEave + rt, lcz + hz, lcx + hx, yEave + rt, lcz + hz, lcx + hx, yTop + rt, lcz, lcx - hx, yTop + rt, lcz, 0f, 0f, spanX * 0.38f, spanZ * 0.28f, r, g, b, custom)
            m.addQuad(mat, lcx + hx, yEave + rt, lcz - hz, lcx - hx, yEave + rt, lcz - hz, lcx - hx, yTop + rt, lcz, lcx + hx, yTop + rt, lcz, 0f, 0f, spanX * 0.38f, spanZ * 0.28f, r * 0.90f, g * 0.90f, b * 0.92f, custom)
            // Underside soffits so looking upward from courtyard shows solid timber/thatch eaves
            m.addQuad(MatId.TIMBER_DARK, lcx + hx, yEave, lcz + hz, lcx - hx, yEave, lcz + hz, lcx - hx, yTop, lcz, lcx + hx, yTop, lcz, 0f, 0f, spanX * 0.35f, spanZ * 0.22f, 0.38f, 0.27f, 0.18f)
            m.addQuad(MatId.TIMBER_DARK, lcx - hx, yEave, lcz - hz, lcx + hx, yEave, lcz - hz, lcx + hx, yTop, lcz, lcx - hx, yTop, lcz, 0f, 0f, spanX * 0.35f, spanZ * 0.22f, 0.36f, 0.25f, 0.17f)
            // Eave fascia lips (South & North)
            m.addBox(MatId.TIMBER_DARK, lcx, yEave - 0.02f, lcz + hz, spanX + 0.08f, rt + 0.06f, 0.12f, 0.42f, 0.29f, 0.18f, 0.7f)
            m.addBox(MatId.TIMBER_DARK, lcx, yEave - 0.02f, lcz - hz, spanX + 0.08f, rt + 0.06f, 0.12f, 0.38f, 0.26f, 0.17f, 0.7f)
            // Sculpted sloped bargeboards at West & East gable verges
            for (endSign in floatArrayOf(-1f, 1f)) {
                val ex = lcx + endSign * (hx - 0.04f)
                m.addBeam(MatId.TIMBER_DARK, ex, yEave + rt * 0.5f, lcz + hz + 0.06f, ex, yTop + rt + 0.04f, lcz, 0.11f, 0.11f, 5, 0.44f, 0.30f, 0.19f, capEnds = true)
                m.addBeam(MatId.TIMBER_DARK, ex, yEave + rt * 0.5f, lcz - hz - 0.06f, ex, yTop + rt + 0.04f, lcz, 0.11f, 0.11f, 5, 0.44f, 0.30f, 0.19f, capEnds = true)
                if (drawCrossedWindBoards) {
                    // Authentic medieval European crossed oak ridge wind-boards ("Giebelkreuz")
                    m.addBeam(MatId.TIMBER_BARN, ex, yTop + rt - 0.15f, lcz + 0.26f, ex, yTop + rt + 0.58f, lcz - 0.34f, 0.055f, 0.045f, 5, 0.56f, 0.39f, 0.24f, capEnds = true)
                    m.addBeam(MatId.TIMBER_BARN, ex, yTop + rt - 0.15f, lcz - 0.26f, ex, yTop + rt + 0.58f, lcz + 0.34f, 0.055f, 0.045f, 5, 0.56f, 0.39f, 0.24f, capEnds = true)
                }
            }
            if (drawGables) {
                addGableTriangleX(m, gableMat, lcz - hz + 0.35f, lcz + hz - 0.35f, lcz, yEave, yTop + 0.04f, lcx - hx + 0.38f, facingEast = false, gableR, gableG, gableB)
                addGableTriangleX(m, gableMat, lcz - hz + 0.35f, lcz + hz - 0.35f, lcz, yEave, yTop + 0.04f, lcx + hx - 0.38f, facingEast = true, gableR * 0.94f, gableG * 0.94f, gableB * 0.94f)
            }
            if (drawRafterTails) {
                val nR = (spanX * 0.9f).toInt().coerceIn(5, 13)
                for (i in 0 until nR) {
                    val rx = lcx - hx + 0.45f + (spanX - 0.90f) * (i.toFloat() / (nR - 1))
                    m.addBox(MatId.TIMBER_DARK, rx, yEave - 0.10f, lcz + hz - 0.14f, 0.11f, 0.13f, 0.42f, 0.40f, 0.28f, 0.18f, 0.8f)
                    m.addBox(MatId.TIMBER_DARK, rx, yEave - 0.10f, lcz - hz + 0.14f, 0.11f, 0.13f, 0.42f, 0.38f, 0.26f, 0.17f, 0.8f)
                }
            }
            // Heavy oak ridge beam + cap
            m.addBox(MatId.TIMBER_DARK, lcx, yTop + rt - 0.04f, lcz, spanX + 0.28f, 0.22f, 0.26f, 0.40f, 0.28f, 0.18f, 0.7f)
        } else {
            // West & East upper slopes
            m.addQuad(mat, lcx - hx, yEave + rt, lcz - hz, lcx - hx, yEave + rt, lcz + hz, lcx, yTop + rt, lcz + hz, lcx, yTop + rt, lcz - hz, 0f, 0f, spanZ * 0.38f, spanX * 0.28f, r, g, b, custom)
            m.addQuad(mat, lcx + hx, yEave + rt, lcz + hz, lcx + hx, yEave + rt, lcz - hz, lcx, yTop + rt, lcz - hz, lcx, yTop + rt, lcz + hz, 0f, 0f, spanZ * 0.38f, spanX * 0.28f, r * 0.90f, g * 0.90f, b * 0.92f, custom)
            m.addBox(MatId.TIMBER_DARK, lcx - hx, yEave - 0.02f, lcz, 0.12f, rt + 0.06f, spanZ + 0.08f, 0.42f, 0.29f, 0.18f, 0.7f)
            m.addBox(MatId.TIMBER_DARK, lcx + hx, yEave - 0.02f, lcz, 0.12f, rt + 0.06f, spanZ + 0.08f, 0.38f, 0.26f, 0.17f, 0.7f)
            for (endSign in floatArrayOf(-1f, 1f)) {
                val ez = lcz + endSign * (hz - 0.04f)
                m.addBeam(MatId.TIMBER_DARK, lcx - hx - 0.06f, yEave + rt * 0.5f, ez, lcx, yTop + rt + 0.04f, ez, 0.10f, 0.10f, 5, 0.44f, 0.30f, 0.19f, capEnds = true)
                m.addBeam(MatId.TIMBER_DARK, lcx + hx + 0.06f, yEave + rt * 0.5f, ez, lcx, yTop + rt + 0.04f, ez, 0.10f, 0.10f, 5, 0.44f, 0.30f, 0.19f, capEnds = true)
            }
            if (drawGables) {
                addGableTriangleZ(m, gableMat, lcx - hx + 0.32f, lcx + hx - 0.32f, lcx, yEave, yTop + 0.04f, lcz + hz - 0.32f, facingSouth = true, gableR, gableG, gableB)
                addGableTriangleZ(m, gableMat, lcx - hx + 0.32f, lcx + hx - 0.32f, lcx, yEave, yTop + 0.04f, lcz - hz + 0.32f, facingSouth = false, gableR * 0.94f, gableG * 0.94f, gableB * 0.94f)
            }
            m.addBox(MatId.TIMBER_DARK, lcx, yTop + rt - 0.04f, lcz, 0.24f, 0.20f, spanZ + 0.24f, 0.40f, 0.28f, 0.18f, 0.7f)
        }
    }

    /**
     * Species-Distinct Sculpted 3D Botanical Mushroom.
     * Supports bulbous Porcini, umbrella Shiitake (with optional directional lean),
     * trumpet Chanterelles, tiered Pearl Oyster fan shelves, snowy Button & chestnut Cremini.
     */
    fun addBotanicalMushroom(
        m: ArsenalMeshBuilder,
        lx: Float, yBase: Float, lz: Float,
        scale: Float,
        species: MushroomSpecies,
        leanX: Float = 0f, leanZ: Float = 0f,
        detailSegs: Int = 7
    ) {
        when (species) {
            MushroomSpecies.PORCINI -> {
                // Iconic swollen barrel stalk + spongy yellow-olive pore cushion + rich glossy chestnut dome cap
                val stH = 0.42f * scale
                val capR = 0.42f * scale
                val capH = 0.30f * scale
                val topX = lx + leanX * stH
                val topZ = lz + leanZ * stH
                // Bulbous lower belly of porcini stalk
                m.addSphere(MatId.CANVAS_COLOR, lx + leanX * stH * 0.30f, yBase + stH * 0.34f, lz + leanZ * stH * 0.30f, 0.18f * scale, 0.22f * scale, 0.18f * scale, 3, detailSegs, 0.94f, 0.89f, 0.78f)
                // Narrowing reticulated neck
                m.addBeam(MatId.CANVAS_COLOR, lx, yBase + stH * 0.22f, lz, topX, yBase + stH, topZ, 0.145f * scale, 0.115f * scale, detailSegs, 0.90f, 0.84f, 0.72f)
                // Yellow-olive spongy tubular pore ring beneath cap
                m.addCylinder(MatId.CANVAS_COLOR, topX, yBase + stH - 0.04f * scale, topZ, capR * 0.86f, capR * 0.96f, 0.09f * scale, detailSegs, 0.82f, 0.78f, 0.54f, capTop = false)
                // Plump dome chestnut-mahogany bun cap
                m.addSphere(MatId.CANVAS_COLOR, topX, yBase + stH + 0.02f * scale, topZ, capR, capH, capR, 4, detailSegs, 0.62f, 0.34f, 0.16f)
                // Subtle paler rim margin around cap skirt
                m.addCylinder(MatId.CANVAS_COLOR, topX, yBase + stH + 0.01f * scale, topZ, capR * 1.01f, capR * 0.98f, 0.045f * scale, detailSegs, 0.74f, 0.48f, 0.26f, capTop = false)
            }
            MushroomSpecies.SHIITAKE -> {
                // Curved fibrous stalk + crisp pale radial gills + wide umber umbrella cap with cream scales
                val stH = 0.22f * scale
                val capR = 0.32f * scale
                val capH = 0.16f * scale
                val topX = lx + leanX * stH
                val topZ = lz + leanZ * stH
                m.addBeam(MatId.CANVAS_COLOR, lx, yBase, lz, topX, yBase + stH, topZ, 0.068f * scale, 0.054f * scale, detailSegs.coerceAtLeast(5), 0.84f, 0.77f, 0.65f)
                m.addCylinder(MatId.CANVAS_COLOR, topX, yBase + stH - 0.02f * scale, topZ, capR * 0.88f, capR * 0.98f, 0.055f * scale, detailSegs, 0.95f, 0.91f, 0.82f, capTop = false)
                m.addSphere(MatId.CANVAS_COLOR, topX, yBase + stH + 0.03f * scale, topZ, capR, capH, capR, 3, detailSegs, 0.45f, 0.27f, 0.15f)
                // Characteristic pale cracked-crown fleck on top of premium Donko Shiitake!
                m.addSphere(MatId.CANVAS_COLOR, topX, yBase + stH + capH * 0.74f, topZ, capR * 0.46f, capH * 0.28f, capR * 0.46f, 2, 5, 0.78f, 0.65f, 0.48f)
            }
            MushroomSpecies.CHANTERELLE -> {
                // Flared golden-apricot funnel trumpet cap!
                val stH = 0.24f * scale
                val capR = 0.28f * scale
                m.addCylinder(MatId.CANVAS_COLOR, lx, yBase, lz, 0.055f * scale, 0.12f * scale, stH * 0.65f, detailSegs, 0.92f, 0.72f, 0.22f, capTop = false)
                m.addCylinder(MatId.CANVAS_COLOR, lx, yBase + stH * 0.60f, lz, 0.11f * scale, capR, stH * 0.55f, detailSegs, 0.96f, 0.70f, 0.16f, capTop = true)
                m.addCylinder(MatId.CANVAS_COLOR, lx, yBase + stH * 1.12f, lz, capR * 0.72f, capR * 0.52f, 0.04f * scale, detailSegs, 0.84f, 0.54f, 0.12f, capTop = true)
            }
            MushroomSpecies.OYSTER -> {
                // Overlapping tiered fan-shaped pearl-grey & ivory bracket cluster (3 sculpted shelves!)
                for (tier in 0..2) {
                    val ang = leanX + tier * 1.15f
                    val ox = lx + cos(ang) * 0.12f * scale
                    val oz = lz + sin(ang) * 0.12f * scale
                    val ty = yBase + (0.06f + tier * 0.09f) * scale
                    val rx = (0.24f - tier * 0.03f) * scale
                    val rz = (0.19f - tier * 0.02f) * scale
                    val shade = 0.86f + tier * 0.05f
                    m.addBeam(MatId.CANVAS_COLOR, lx, yBase, lz, ox, ty, oz, 0.048f * scale, 0.038f * scale, 5, 0.92f, 0.90f, 0.84f)
                    m.addSphere(MatId.CANVAS_COLOR, ox, ty + 0.03f * scale, oz, rx, 0.055f * scale, rz, 2, 6, 0.82f * shade, 0.79f * shade, 0.74f * shade)
                }
            }
            MushroomSpecies.BUTTON, MushroomSpecies.CREMINI -> {
                val isCremini = species == MushroomSpecies.CREMINI
                val cr = if (isCremini) 0.68f else 0.97f
                val cg = if (isCremini) 0.48f else 0.95f
                val cb = if (isCremini) 0.30f else 0.90f
                val stH = 0.18f * scale
                val capR = 0.22f * scale
                m.addCylinder(MatId.CANVAS_COLOR, lx, yBase, lz, 0.088f * scale, 0.072f * scale, stH, detailSegs, 0.95f, 0.93f, 0.87f, capTop = false)
                m.addCylinder(MatId.CANVAS_COLOR, lx, yBase + stH - 0.02f * scale, lz, capR * 0.86f, capR * 0.95f, 0.045f * scale, detailSegs, 0.88f, 0.82f, 0.74f, capTop = false)
                m.addSphere(MatId.CANVAS_COLOR, lx, yBase + stH + 0.04f * scale, lz, capR, capR * 0.76f, capR, 3, detailSegs, cr, cg, cb)
            }
        }
    }

    /**
     * Ultra-Detailed Woven Willow Harvest Basket with ribbed basket weave bands, braided rim,
     * arched willow carrying handle, linen liner & 6 heaped sculpted mushrooms!
     */
    fun addWovenMushroomBasket(
        m: ArsenalMeshBuilder,
        lx: Float, y0: Float, lz: Float,
        radius: Float,
        species: MushroomSpecies,
        handleYaw: Float = 0.3f,
        withHandle: Boolean = true
    ) {
        val h = radius * 0.84f
        // Tapered willow basket body + 2 woven horizontal reinforcement hoops + thick braided rim
        m.addCylinder(MatId.ROOF_THATCH, lx, y0, lz, radius * 0.78f, radius * 0.98f, h, 10, 0.82f, 0.65f, 0.38f, capTop = true)
        m.addCylinder(MatId.TIMBER_BARN, lx, y0 + h * 0.34f, lz, radius * 0.88f, radius * 0.90f, h * 0.09f, 10, 0.66f, 0.48f, 0.25f, capTop = false)
        m.addCylinder(MatId.TIMBER_BARN, lx, y0 + h * 0.88f, lz, radius * 1.03f, radius * 1.04f, h * 0.14f, 10, 0.62f, 0.44f, 0.23f, capTop = false)
        // Pale linen basket cloth lining peeking at the rim
        m.addCylinder(MatId.CANVAS_COLOR, lx, y0 + h * 0.84f, lz, radius * 0.93f, radius * 0.95f, h * 0.10f, 10, 0.93f, 0.89f, 0.78f, capTop = true)

        // Arched braided willow handle spanning over the mushrooms
        if (withHandle) {
            val cs = cos(handleYaw); val sn = sin(handleYaw)
            val segs = 6
            val archH = radius * 0.92f
            var px = lx - cs * radius * 0.96f
            var py = y0 + h * 0.94f
            var pz = lz - sn * radius * 0.96f
            for (i in 1..segs) {
                val t = i.toFloat() / segs
                val ang = PI.toFloat() * (1f - t)
                val nx = lx + cs * cos(ang) * radius * 0.96f
                val ny = y0 + h * 0.94f + sin(ang) * archH
                val nz = lz + sn * cos(ang) * radius * 0.96f
                m.addBeam(MatId.TIMBER_BARN, px, py, pz, nx, ny, nz, radius * 0.075f, radius * 0.075f, 5, 0.64f, 0.46f, 0.24f)
                px = nx; py = ny; pz = nz
            }
        }

        // Heaped mound of 6 freshly harvested mushrooms
        val topY = y0 + h * 0.88f
        val sc = radius * 1.75f
        addBotanicalMushroom(m, lx, topY + 0.04f * radius, lz, sc * 0.68f, species, 0.05f, 0.04f, detailSegs = 6)
        for (k in 0 until 5) {
            val a = k * (TWO_PI / 5f) + handleYaw + 0.5f
            val rOff = radius * 0.46f
            addBotanicalMushroom(
                m,
                lx + cos(a) * rOff, topY - 0.02f * radius, lz + sin(a) * rOff,
                sc * (0.48f + (k % 2) * 0.08f), species,
                leanX = cos(a) * 0.22f, leanZ = sin(a) * 0.22f,
                detailSegs = 5
            )
        }
    }

    /** Hanging horizontal string/garland of drying mushrooms draped between two local points! */
    fun addDryingMushroomGarland(
        m: ArsenalMeshBuilder,
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        sag: Float,
        count: Int,
        seed: Int
    ) {
        var px = x0; var py = y0; var pz = z0
        for (i in 1..count) {
            val t = i.toFloat() / count
            val nx = x0 + (x1 - x0) * t
            val ny = y0 + (y1 - y0) * t - sin(t * PI.toFloat()) * sag
            val nz = z0 + (z1 - z0) * t
            m.addBeam(MatId.TIMBER_BARN, px, py, pz, nx, ny, nz, 0.014f, 0.014f, 4, 0.72f, 0.60f, 0.40f)
            if (i < count) {
                val isGold = (i + seed) % 3 == 0
                val isCream = (i + seed) % 4 == 0
                val cr = if (isGold) 0.90f else if (isCream) 0.92f else 0.58f
                val cg = if (isGold) 0.66f else if (isCream) 0.86f else 0.34f
                val cb = if (isGold) 0.22f else if (isCream) 0.74f else 0.18f
                // Tiny hanging mushroom cap bead suspended on twine
                m.addBeam(MatId.TIMBER_BARN, nx, ny, nz, nx, ny - 0.14f, nz, 0.009f, 0.009f, 3, 0.72f, 0.60f, 0.40f)
                m.addSphere(MatId.CANVAS_COLOR, nx, ny - 0.18f, nz, 0.085f, 0.060f, 0.085f, 2, 5, cr, cg, cb)
            }
            px = nx; py = ny; pz = nz
        }
    }

    // =========================================================================
    // 2. EAST WING: TWIN MIST-COOLED TIMBER-TRUSS CULTIVATION PAVILIONS
    // =========================================================================

    fun addCultivationPavilion(
        m: ArsenalMeshBuilder,
        cx: Float, cz: Float,
        lenX: Float, spanZ: Float,
        seed: Int
    ) {
        val baseY = m.gy(cx, cz)
        val hx = lenX * 0.5f; val hz = spanZ * 0.5f
        m.addShadowQuad(cx, cz, lenX * 0.60f, spanZ * 0.65f, 0.50f)

        // Stepped dressed fieldstone plinth with moisture-drainage lip & planked oak floor
        m.addBox(MatId.STONE_LIGHT, cx, baseY - 0.32f, cz, lenX + 0.64f, 0.54f, spanZ + 0.64f, 0.76f, 0.74f, 0.68f, 0.42f, CustomWorldMat.FORTRESS_ASHLAR)
        m.addBox(MatId.STONE_LIGHT, cx, baseY + 0.20f, cz, lenX + 0.42f, 0.22f, spanZ + 0.42f, 0.84f, 0.81f, 0.74f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.TIMBER_DARK, cx, baseY + 0.40f, cz, lenX - 0.08f, 0.10f, spanZ - 0.08f, 0.48f, 0.35f, 0.23f, 0.55f)

        // 5 Bays of heavy oak posts with chamfered stone bases & 45-degree timber knee braces
        val cols = 5
        val postH = 2.86f
        for (i in 0 until cols) {
            val px = cx - hx + 0.36f + (lenX - 0.72f) * (i.toFloat() / (cols - 1))
            for (side in floatArrayOf(-1f, 1f)) {
                val pz = cz + side * (hz - 0.24f)
                m.addBox(MatId.STONE_LIGHT, px, baseY + 0.40f, pz, 0.36f, 0.24f, 0.36f, 0.84f, 0.81f, 0.75f, 0.6f, CustomWorldMat.PALACE_LIMESTONE)
                m.addBox(MatId.TIMBER_DARK, px, baseY + 0.62f, pz, 0.24f, postH, 0.24f, 0.42f, 0.29f, 0.18f, 0.65f)
                // Longitudinal knee braces at upper eaves
                if (i < cols - 1) {
                    m.addBeam(MatId.TIMBER_DARK, px + 0.08f, baseY + 2.74f, pz, px + 0.68f, baseY + 3.34f, pz, 0.068f, 0.068f, 5, 0.44f, 0.31f, 0.19f)
                }
                if (i > 0) {
                    m.addBeam(MatId.TIMBER_DARK, px - 0.08f, baseY + 2.74f, pz, px - 0.68f, baseY + 3.34f, pz, 0.068f, 0.068f, 5, 0.44f, 0.31f, 0.19f)
                }
            }
            // Transverse tie-beam & king-post truss visible under eaves
            m.addBox(MatId.TIMBER_DARK, px, baseY + 3.24f, cz, 0.20f, 0.22f, spanZ - 0.24f, 0.42f, 0.29f, 0.18f, 0.65f)
            m.addBeam(MatId.TIMBER_DARK, px, baseY + 2.66f, cz - hz + 0.30f, px, baseY + 3.28f, cz - hz + 0.96f, 0.065f, 0.065f, 5, 0.44f, 0.31f, 0.19f)
            m.addBeam(MatId.TIMBER_DARK, px, baseY + 2.66f, cz + hz - 0.30f, px, baseY + 3.28f, cz + hz - 0.96f, 0.065f, 0.065f, 5, 0.44f, 0.31f, 0.19f)
        }
        // Top eaves wall-plates
        m.addBox(MatId.TIMBER_DARK, cx, baseY + 3.34f, cz - hz + 0.24f, lenX + 0.24f, 0.20f, 0.24f, 0.42f, 0.29f, 0.18f, 0.65f)
        m.addBox(MatId.TIMBER_DARK, cx, baseY + 3.34f, cz + hz - 0.24f, lenX + 0.24f, 0.20f, 0.24f, 0.42f, 0.29f, 0.18f, 0.65f)

        // North wall: Slatted angled timber ventilation louvers (keeps cool humid forest airflow)
        for (sl in 0 until 7) {
            m.addBox(MatId.TIMBER_BARN, cx, baseY + 0.66f + sl * 0.38f, cz - hz + 0.20f, lenX - 0.44f, 0.18f, 0.11f, 0.52f, 0.38f, 0.24f, 0.65f)
        }
        // South viewing face: Molded timber wainscot knee-wall with cap rail so interior shelves shine clearly!
        m.addBox(MatId.TIMBER_BARN, cx, baseY + 0.50f, cz + hz - 0.22f, lenX - 0.48f, 0.58f, 0.12f, 0.54f, 0.39f, 0.25f, 0.65f)
        m.addBox(MatId.TIMBER_DARK, cx, baseY + 1.06f, cz + hz - 0.22f, lenX - 0.36f, 0.10f, 0.22f, 0.42f, 0.29f, 0.18f, 0.7f)
        // East closed plank end-wall with 6-pane ventilation casement window
        m.addBox(MatId.TIMBER_BARN, cx + hx - 0.22f, baseY + 0.50f, cz, 0.16f, 2.86f, spanZ - 0.36f, 0.52f, 0.38f, 0.24f, 0.6f)
        m.addCasementWindowX(cx + hx - 0.14f, baseY + 2.08f, cz, 1.32f, 1.15f, facingEast = true, ironGrille = true)

        // Overhead Copper Misting Irrigation Pipe + Brass Nozzles suspended from trusses!
        m.addBeam(MatId.ROOF_COPPER, cx - hx + 0.5f, baseY + 3.16f, cz, cx + hx - 0.5f, baseY + 3.16f, cz, 0.045f, 0.045f, 6, 0.30f, 0.62f, 0.54f)
        for (nz in 0..4) {
            val nx = cx - hx + 1.3f + (lenX - 2.6f) * (nz / 4f)
            m.addCylinder(MatId.CANVAS_COLOR, nx, baseY + 2.98f, cz, 0.045f, 0.025f, 0.18f, 6, 0.90f, 0.76f, 0.30f, CustomWorldMat.PALACE_GOLD)
        }

        // 2 Full-Length Rows of 3-Tier Iron-Bracketed Oak Compost Racks packed with lush mushrooms!
        val bedLen = lenX - 1.55f
        val rowZs = floatArrayOf(-spanZ * 0.21f, spanZ * 0.19f)
        for ((rIdx, rDz) in rowZs.withIndex()) {
            val rz = cz + rDz
            for (u in 0..4) {
                val ux = cx - bedLen * 0.48f + bedLen * 0.96f * (u / 4f)
                m.addBox(MatId.TIMBER_DARK, ux, baseY + 0.48f, rz - 0.62f, 0.10f, 2.38f, 0.10f, 0.42f, 0.29f, 0.18f, 0.8f)
                m.addBox(MatId.TIMBER_DARK, ux, baseY + 0.48f, rz + 0.62f, 0.10f, 2.38f, 0.10f, 0.42f, 0.29f, 0.18f, 0.8f)
                // Iron shelf brackets
                for (tier in 0..2) {
                    val ty = baseY + 0.72f + tier * 0.72f
                    m.addBox(MatId.CANVAS_COLOR, ux, ty - 0.06f, rz, 0.06f, 0.06f, 1.34f, 0.26f, 0.28f, 0.32f, 0.8f, CustomWorldMat.SMELTER_IRON)
                }
            }
            for (tier in 0..2) {
                val ty = baseY + 0.72f + tier * 0.72f
                // Timber compost bed box + dark humid plowed-humus substrate
                m.addBox(MatId.TIMBER_BARN, cx, ty, rz, bedLen, 0.17f, 1.32f, 0.56f, 0.41f, 0.26f, 0.6f)
                m.addBox(MatId.STONE_LIGHT, cx, ty + 0.13f, rz, bedLen - 0.18f, 0.11f, 1.14f, 0.30f, 0.23f, 0.17f, 0.55f, CustomWorldMat.PLOWED_SOIL)

                val species = when ((seed + rIdx + tier) % 3) {
                    0 -> MushroomSpecies.OYSTER
                    1 -> MushroomSpecies.BUTTON
                    else -> MushroomSpecies.CREMINI
                }
                val mushCols = 8
                for (k in 0 until mushCols) {
                    val mx = cx - bedLen * 0.44f + bedLen * 0.88f * (k.toFloat() / (mushCols - 1))
                    val mzOff = if ((k + tier) % 2 == 0) 0.23f else -0.23f
                    val sc = 0.82f + ((k * 11 + tier * 7 + seed) % 4) * 0.10f
                    addBotanicalMushroom(m, mx, ty + 0.23f, rz + mzOff, sc, species, leanX = (k * 0.7f), detailSegs = 5)
                    addBotanicalMushroom(m, mx + 0.25f, ty + 0.23f, rz - mzOff * 0.68f, sc * 0.68f, species, leanX = (k * 1.3f), detailSegs = 5)
                }
            }
        }

        // Hanging Vertical Inoculated Sawdust-Spawn Bags sprouting Oyster Mushroom fans along the center aisle!
        for (bg in 0..2) {
            val bx = cx - 2.6f + bg * 2.6f
            m.addBeam(MatId.TIMBER_BARN, bx, baseY + 3.16f, cz, bx, baseY + 2.48f, cz, 0.016f, 0.016f, 4, 0.72f, 0.60f, 0.42f)
            m.addCylinder(MatId.CANVAS_COLOR, bx, baseY + 1.56f, cz, 0.21f, 0.19f, 0.92f, 8, 0.84f, 0.76f, 0.62f, capTop = true)
            // Sprouting oyster mushroom clusters bursting from slits in the hanging bag!
            addBotanicalMushroom(m, bx + 0.16f, baseY + 1.88f, cz + 0.12f, 0.72f, MushroomSpecies.OYSTER, leanX = 0.3f, detailSegs = 5)
            addBotanicalMushroom(m, bx - 0.16f, baseY + 2.12f, cz - 0.12f, 0.66f, MushroomSpecies.OYSTER, leanX = 2.4f, detailSegs = 5)
        }

        // Thick Overhanging Reed-Thatch Gable Roof with crossed wind-boards + louvered copper ridge vent monitor!
        addThickGableRoof(
            m, MatId.ROOF_THATCH, cx, baseY + 3.42f, cz,
            lenX + 1.65f, spanZ + 1.68f, 2.20f, ridgeAlongX = true,
            r = 0.68f, g = 0.60f, b = 0.42f,
            gableMat = MatId.TIMBER_DARK, gableR = 0.46f, gableG = 0.33f, gableB = 0.21f,
            drawGables = true, drawRafterTails = true, drawCrossedWindBoards = true, roofThickness = 0.26f
        )
        // Raised louvered humidity-vent ridge cupola with verdigris copper hip roof
        val ventY = baseY + 5.56f
        m.addBox(MatId.TIMBER_DARK, cx, ventY, cz, lenX * 0.40f, 0.62f, 0.86f, 0.44f, 0.31f, 0.19f, 0.7f)
        for (sl in 0..2) {
            m.addBox(MatId.TIMBER_BARN, cx, ventY + 0.12f + sl * 0.16f, cz + 0.45f, lenX * 0.36f, 0.08f, 0.06f, 0.58f, 0.42f, 0.26f, 0.8f)
            m.addBox(MatId.TIMBER_BARN, cx, ventY + 0.12f + sl * 0.16f, cz - 0.45f, lenX * 0.36f, 0.08f, 0.06f, 0.58f, 0.42f, 0.26f, 0.8f)
        }
        addThickGableRoof(
            m, MatId.ROOF_COPPER, cx, ventY + 0.58f, cz,
            lenX * 0.46f, 1.24f, 0.46f, ridgeAlongX = true,
            r = 0.26f, g = 0.58f, b = 0.50f,
            drawGables = false, drawRafterTails = false, roofThickness = 0.10f
        )

        // West Entrance Props: Iron wall lantern, hanging chalk tally slate, iron-banded misting barrel & harvest basket!
        m.addWroughtIronLantern(cx - hx - 0.24f, baseY + 2.48f, cz + hz - 0.32f, scale = 0.85f, warmTint = true)
        m.addBox(MatId.ROOF_SLATE, cx - hx - 0.04f, baseY + 1.56f, cz - hz + 0.48f, 0.06f, 0.78f, 0.56f, 0.24f, 0.27f, 0.30f, 0.8f)
        // Copper-lidded oak misting water barrel + brass spigot + copper watering can
        val brX = cx - hx - 0.54f; val brZ = cz + hz - 0.75f
        val brY = m.gy(brX, brZ)
        m.addCylinder(MatId.TIMBER_BARN, brX, brY, brZ, 0.38f, 0.42f, 0.92f, 10, 0.56f, 0.39f, 0.23f)
        for (hy in floatArrayOf(0.22f, 0.72f)) {
            m.addCylinder(MatId.CANVAS_COLOR, brX, brY + hy, brZ, 0.425f, 0.425f, 0.055f, 10, 0.26f, 0.28f, 0.32f, CustomWorldMat.SMELTER_IRON, capTop = false)
        }
        m.addCylinder(MatId.ROOF_COPPER, brX, brY + 0.90f, brZ, 0.37f, 0.37f, 0.06f, 10, 0.24f, 0.56f, 0.50f)
        m.addBeam(MatId.CANVAS_COLOR, brX - 0.38f, brY + 0.28f, brZ, brX - 0.56f, brY + 0.26f, brZ, 0.028f, 0.024f, 5, 0.92f, 0.76f, 0.30f, CustomWorldMat.PALACE_GOLD)
        // Brimming mushroom harvest basket on the opposite entrance corner
        val bskX = cx - hx - 0.56f; val bskZ = cz - hz + 0.82f
        addWovenMushroomBasket(m, bskX, m.gy(bskX, bskZ), bskZ, 0.44f, if (seed == 0) MushroomSpecies.BUTTON else MushroomSpecies.OYSTER, handleYaw = 0.6f)
    }

    // =========================================================================
    // 3. WEST WING: OAK-LOG SHIITAKE PERGOLA + SPRINGWATER LOG-SOAKING BASIN
    // =========================================================================

    fun addOakLogShiitakeYardAndSoakingTrough(m: ArsenalMeshBuilder) {
        // A. Shaded Timber-Trellis Pergola with stone post plinths, knee braces, reed shade mats & climbing foliage!
        val pergX0 = -17.8f; val pergX1 = -8.2f
        val pergZ0 = -13.6f; val pergZ1 = -2.4f
        val pergCx = (pergX0 + pergX1) * 0.5f; val pergCz = (pergZ0 + pergZ1) * 0.5f
        val pergY = m.gy(pergCx, pergCz)

        // Damp leaf-mulch cultivation bed underfoot
        m.addTerrainPavingQuad(MatId.STONE_LIGHT, pergX0 - 0.2f, pergZ0 - 0.2f, pergX1 + 0.2f, pergZ1 + 0.2f, 0.068f, 0.30f, 0.36f, 0.28f, 0.20f, CustomWorldMat.PLOWED_SOIL, subX = 4, subZ = 4)

        val postXs = floatArrayOf(pergX0, pergCx, pergX1)
        val postZs = floatArrayOf(pergZ0, pergCz, pergZ1)
        for (px in postXs) {
            for (pz in postZs) {
                val py = m.gy(px, pz)
                m.addBox(MatId.STONE_LIGHT, px, py - 0.08f, pz, 0.44f, 0.36f, 0.44f, 0.78f, 0.76f, 0.69f, 0.55f, CustomWorldMat.FORTRESS_ASHLAR)
                m.addBox(MatId.TIMBER_DARK, px, py + 0.26f, pz, 0.24f, 3.06f, 0.24f, 0.42f, 0.29f, 0.19f, 0.65f)
                // Diagonal pergola knee braces
                val dx = if (px < pergCx) 0.58f else -0.58f
                val dz = if (pz < pergCz) 0.58f else -0.58f
                m.addBeam(MatId.TIMBER_DARK, px, pergY + 2.66f, pz, px + dx, pergY + 3.24f, pz, 0.06f, 0.06f, 5, 0.44f, 0.31f, 0.19f)
                m.addBeam(MatId.TIMBER_DARK, px, pergY + 2.66f, pz, px, pergY + 3.24f, pz + dz, 0.06f, 0.06f, 5, 0.44f, 0.31f, 0.19f)
            }
        }
        // Main longitudinal & cross beams + 15 slatted shade rafters + rolled woven reed shade screens
        for (pz in postZs) {
            m.addBox(MatId.TIMBER_DARK, pergCx, pergY + 3.16f, pz, pergX1 - pergX0 + 0.75f, 0.20f, 0.22f, 0.42f, 0.29f, 0.19f, 0.6f)
        }
        for (px in postXs) {
            m.addBox(MatId.TIMBER_DARK, px, pergY + 3.28f, pergCz, 0.18f, 0.16f, pergZ1 - pergZ0 + 0.75f, 0.45f, 0.32f, 0.20f, 0.6f)
        }
        for (s in 0..14) {
            val sx = pergX0 - 0.15f + (pergX1 - pergX0 + 0.30f) * (s / 14f)
            m.addBox(MatId.TIMBER_BARN, sx, pergY + 3.38f, pergCz, 0.12f, 0.09f, pergZ1 - pergZ0 + 0.85f, 0.56f, 0.41f, 0.25f, 0.65f)
        }
        // Woven reed shade mats draped across alternating pergola bays
        m.addBox(MatId.ROOF_THATCH, pergCx, pergY + 3.46f, -10.8f, pergX1 - pergX0 + 0.2f, 0.06f, 4.4f, 0.72f, 0.62f, 0.40f, 0.35f)
        m.addBox(MatId.ROOF_THATCH, pergCx, pergY + 3.46f, -5.2f, pergX1 - pergX0 + 0.2f, 0.06f, 4.4f, 0.70f, 0.60f, 0.38f, 0.35f)
        // Climbing woodland vine-leaf bough sprays draping down the west & south pergola edges!
        for (v in 0..4) {
            val vz = pergZ0 + 0.8f + v * 2.4f
            m.addLeafBoughCard(pergX0 - 0.18f, pergY + 3.25f, vz, 1.35f, 1.10f, 1.57f, 0.35f, 0.26f, 0.56f, 0.20f, row = 0, col = v % 3)
        }
        for (v in 0..3) {
            val vx = pergX0 + 1.2f + v * 2.3f
            m.addLeafBoughCard(vx, pergY + 3.28f, pergZ1 + 0.24f, 1.30f, 0.98f, 0.0f, 0.38f, 0.28f, 0.58f, 0.22f, row = 0, col = (v + 1) % 3)
        }
        // Wrought-iron lantern hanging at the SE pergola entrance post
        m.addWroughtIronLantern(pergX1 + 0.22f, pergY + 2.52f, pergZ1 + 0.16f, scale = 0.82f, warmTint = true)

        // 4 Authentic A-Frame Inoculated Oak-Log Shiitake Rows under the shade pergola!
        val rowZs = floatArrayOf(-12.0f, -9.3f, -6.6f, -3.9f)
        for ((rowIdx, rCz) in rowZs.withIndex()) {
            addOakLogShiitakeRow(m, pergCx, rCz, 8.4f, rowIdx)
        }

        // B. Artisanal Ashlar-Stone Springwater Oak-Log Soaking Basin & Oak Cistern Pump!
        val poolX0 = -16.8f; val poolX1 = -10.2f
        val poolZ0 = 4.4f; val poolZ1 = 8.0f
        val poolCx = (poolX0 + poolX1) * 0.5f; val poolCz = (poolZ0 + poolZ1) * 0.5f
        val poolY = m.gy(poolCx, poolCz)
        val pW = poolX1 - poolX0; val pD = poolZ1 - poolZ0
        m.addShadowQuad(poolCx, poolCz, pW * 0.58f, pD * 0.60f, 0.48f)

        // Stepped stone flagstone apron around soaking basin
        m.addBox(MatId.STONE_LIGHT, poolCx, poolY - 0.14f, poolCz, pW + 1.25f, 0.22f, pD + 1.25f, 0.72f, 0.70f, 0.64f, 0.38f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
        // Dark submerged stone basin floor + 4 thick ashlar masonry walls + molded limestone coping cap!
        m.addBox(MatId.STONE_LIGHT, poolCx, poolY + 0.04f, poolCz, pW - 0.1f, 0.16f, pD - 0.1f, 0.34f, 0.38f, 0.36f, 0.45f, CustomWorldMat.FORTRESS_PLINTH)
        val wallH = 0.78f
        m.addBox(MatId.STONE_LIGHT, poolCx, poolY + 0.06f, poolZ0, pW + 0.44f, wallH, 0.44f, 0.78f, 0.76f, 0.70f, 0.45f, CustomWorldMat.FORTRESS_ASHLAR)
        m.addBox(MatId.STONE_LIGHT, poolCx, poolY + 0.06f, poolZ1, pW + 0.44f, wallH, 0.44f, 0.78f, 0.76f, 0.70f, 0.45f, CustomWorldMat.FORTRESS_ASHLAR)
        m.addBox(MatId.STONE_LIGHT, poolX0, poolY + 0.06f, poolCz, 0.44f, wallH, pD + 0.10f, 0.78f, 0.76f, 0.70f, 0.45f, CustomWorldMat.FORTRESS_ASHLAR)
        m.addBox(MatId.STONE_LIGHT, poolX1, poolY + 0.06f, poolCz, 0.44f, wallH, pD + 0.10f, 0.78f, 0.76f, 0.70f, 0.45f, CustomWorldMat.FORTRESS_ASHLAR)
        // Overhanging beveled pale-limestone coping slabs + forged-iron masonry corner cramps
        m.addBox(MatId.STONE_LIGHT, poolCx, poolY + 0.82f, poolZ0, pW + 0.60f, 0.12f, 0.56f, 0.90f, 0.87f, 0.80f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.STONE_LIGHT, poolCx, poolY + 0.82f, poolZ1, pW + 0.60f, 0.12f, 0.56f, 0.90f, 0.87f, 0.80f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.STONE_LIGHT, poolX0, poolY + 0.82f, poolCz, 0.56f, 0.12f, pD + 0.20f, 0.90f, 0.87f, 0.80f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.STONE_LIGHT, poolX1, poolY + 0.82f, poolCz, 0.56f, 0.12f, pD + 0.20f, 0.90f, 0.87f, 0.80f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        for (cxC in floatArrayOf(poolX0, poolX1)) {
            for (czC in floatArrayOf(poolZ0, poolZ1)) {
                m.addBox(MatId.CANVAS_COLOR, cxC, poolY + 0.92f, czC, 0.24f, 0.04f, 0.24f, 0.26f, 0.28f, 0.32f, 0.8f, CustomWorldMat.SMELTER_IRON)
            }
        }
        // Live animated clear springwater surface!
        m.addWaterQuad(poolCx, poolY + 0.68f, poolCz, pW * 0.5f - 0.22f, pD * 0.5f - 0.22f)

        // 4 Half-Submerged Bark Oak Logs soaking in the crystal springwater + timber hold-down cross-bar!
        for (sl in 0..3) {
            val lzOff = poolZ0 + 0.72f + sl * 0.72f
            m.addBeam(
                MatId.TREE_BARK,
                poolX0 + 0.68f, poolY + 0.61f, lzOff,
                poolX1 - 0.72f, poolY + 0.63f, lzOff + (if (sl % 2 == 0) 0.09f else -0.08f),
                0.145f, 0.138f, 7, 0.36f, 0.26f, 0.18f, capEnds = true
            )
        }
        // Weighted oak hold-down beam & stone weight keeping the logs submerged
        m.addBox(MatId.TIMBER_DARK, poolCx, poolY + 0.74f, poolCz, 0.22f, 0.14f, pD + 0.32f, 0.44f, 0.30f, 0.19f, 0.7f)
        m.addBox(MatId.STONE_LIGHT, poolCx, poolY + 0.88f, poolCz, 0.46f, 0.26f, 0.46f, 0.74f, 0.72f, 0.66f, 0.6f, CustomWorldMat.FORTRESS_ASHLAR)

        // Artisanal Oak-and-Iron Hand Cistern Pump feeding fresh springwater into the trough!
        val pumpX = poolX0 - 0.58f
        m.addBox(MatId.STONE_LIGHT, pumpX, poolY - 0.04f, poolCz, 0.72f, 0.28f, 0.72f, 0.82f, 0.80f, 0.74f, 0.55f, CustomWorldMat.FORTRESS_ASHLAR)
        m.addBox(MatId.TIMBER_DARK, pumpX, poolY + 0.22f, poolCz, 0.38f, 1.56f, 0.38f, 0.46f, 0.32f, 0.20f, 0.65f)
        // Iron hoops around pump barrel + pyramidal copper cap + cast-iron spout & lever handle
        m.addBox(MatId.CANVAS_COLOR, pumpX, poolY + 0.68f, poolCz, 0.42f, 0.07f, 0.42f, 0.26f, 0.28f, 0.32f, 0.8f, CustomWorldMat.SMELTER_IRON)
        m.addBox(MatId.CANVAS_COLOR, pumpX, poolY + 1.44f, poolCz, 0.42f, 0.07f, 0.42f, 0.26f, 0.28f, 0.32f, 0.8f, CustomWorldMat.SMELTER_IRON)
        m.addCone(MatId.ROOF_COPPER, pumpX, poolY + 1.78f, poolCz, 0.34f, 0.32f, 4, 0.26f, 0.58f, 0.50f)
        // Angled spout pouring into the soaking basin
        m.addBeam(MatId.CANVAS_COLOR, pumpX + 0.16f, poolY + 1.24f, poolCz, poolX0 + 0.32f, poolY + 1.06f, poolCz, 0.062f, 0.052f, 6, 0.28f, 0.30f, 0.34f, CustomWorldMat.SMELTER_IRON, capEnds = true)
        // Cast-iron arched pump lever arm on west side
        m.addBeam(MatId.CANVAS_COLOR, pumpX - 0.16f, poolY + 1.46f, poolCz, pumpX - 0.84f, poolY + 1.08f, poolCz, 0.036f, 0.032f, 5, 0.26f, 0.28f, 0.32f, CustomWorldMat.SMELTER_IRON, capEnds = true)
        m.addSphere(MatId.CANVAS_COLOR, pumpX - 0.86f, poolY + 1.06f, poolCz, 0.068f, 0.068f, 0.068f, 3, 5, 0.28f, 0.30f, 0.34f, CustomWorldMat.SMELTER_IRON)

        // Spore-Inoculation Timber Workbench beside the soaking trough (at -9.0, 6.2 — clear of porter loop at -7.6!)
        val wbX = -8.95f; val wbZ = 6.2f
        val wbY = m.gy(wbX, wbZ)
        m.addBox(MatId.TIMBER_BARN, wbX, wbY + 0.78f, wbZ, 1.15f, 0.12f, 2.35f, 0.62f, 0.45f, 0.27f, 0.6f)
        for (dx in floatArrayOf(-0.46f, 0.46f)) {
            for (dz in floatArrayOf(-0.98f, 0.98f)) {
                m.addBox(MatId.TIMBER_DARK, wbX + dx, wbY, wbZ + dz, 0.11f, 0.78f, 0.11f, 0.44f, 0.30f, 0.19f, 0.8f)
            }
        }
        // Oak log billet being inoculated + copper beeswax sealing pot + wooden mallet + spore jar!
        m.addBeam(MatId.TREE_BARK, wbX, wbY + 1.01f, wbZ - 0.72f, wbX, wbY + 1.01f, wbZ + 0.48f, 0.115f, 0.115f, 7, 0.46f, 0.33f, 0.22f, capEnds = true)
        m.addCylinder(MatId.ROOF_COPPER, wbX + 0.22f, wbY + 0.90f, wbZ + 0.80f, 0.14f, 0.16f, 0.22f, 8, 0.78f, 0.48f, 0.24f)
        m.addCylinder(MatId.CANVAS_COLOR, wbX - 0.24f, wbY + 0.90f, wbZ + 0.84f, 0.10f, 0.10f, 0.26f, 7, 0.94f, 0.90f, 0.76f)
    }

    /** Single A-Frame Leaning Oak-Log Shiitake Cultivation Row with bark logs, beeswax plugs & angled Shiitake clusters! */
    private fun addOakLogShiitakeRow(
        m: ArsenalMeshBuilder,
        cx: Float, cz: Float, lenX: Float, rowSeed: Int
    ) {
        val baseY = m.gy(cx, cz)
        val halfL = lenX * 0.46f
        m.addShadowQuad(cx, cz, lenX * 0.56f, 1.18f, 0.42f)

        // End & center A-frame trestles + lashed horizontal ridge bar
        for (ex in floatArrayOf(-halfL, 0f, halfL)) {
            m.addBeam(MatId.TIMBER_DARK, cx + ex, baseY, cz - 0.66f, cx + ex, baseY + 1.24f, cz, 0.072f, 0.062f, 6, 0.42f, 0.29f, 0.19f)
            m.addBeam(MatId.TIMBER_DARK, cx + ex, baseY, cz + 0.66f, cx + ex, baseY + 1.24f, cz, 0.072f, 0.062f, 6, 0.42f, 0.29f, 0.19f)
        }
        m.addBeam(MatId.TIMBER_BARN, cx - halfL - 0.30f, baseY + 1.16f, cz, cx + halfL + 0.30f, baseY + 1.16f, cz, 0.082f, 0.082f, 7, 0.48f, 0.34f, 0.21f, capEnds = true)

        // 9 Leaning Inoculated Bark Oak Logs with beeswax spawn-plug dots & lush angled Shiitake clusters!
        val logCount = 9
        for (k in 0 until logCount) {
            val lxPos = cx - halfL + 0.26f + (lenX - 0.90f) * (k.toFloat() / (logCount - 1))
            val side = if (k % 2 == 0) 1f else -1f
            val botZ = cz + side * 0.92f
            val topZ = cz - side * 0.16f
            val logR = 0.132f + ((k + rowSeed) % 3) * 0.014f
            val topX = lxPos + ((k % 3) - 1) * 0.05f
            m.addBeam(
                MatId.TREE_BARK,
                lxPos, baseY + 0.05f, botZ,
                topX, baseY + 1.50f, topZ,
                logR, logR * 0.94f, 7, 0.45f, 0.33f, 0.22f, capEnds = true
            )
            // Pale sawn heartwood end-ring visible on top cut of oak log
            m.addDisk(MatId.TIMBER_BARN, topX, baseY + 1.51f, topZ, logR * 0.78f, 7, 0f, 0.92f, -side * 0.38f, 0.84f, 0.70f, 0.48f)

            // 2–3 sprouting Shiitake clusters + beeswax plug dots per oak log!
            for (c in 0..2) {
                val t = 0.26f + c * 0.28f + ((k + rowSeed) % 2) * 0.05f
                val mx = lxPos + (topX - lxPos) * t + (if (c % 2 == 0) 0.06f else -0.06f)
                val my = baseY + 0.05f + 1.45f * t + logR * 0.68f
                val mz = botZ + (topZ - botZ) * t + side * logR * 0.56f
                if (c == 1 && (k + rowSeed) % 3 == 0) {
                    // Pale cream beeswax-sealed mycelial inoculation plug dot
                    m.addSphere(MatId.CANVAS_COLOR, mx, my, mz, 0.042f, 0.032f, 0.042f, 2, 5, 0.94f, 0.88f, 0.68f)
                } else {
                    val sc = 0.56f + ((k * 5 + c * 3 + rowSeed) % 3) * 0.11f
                    addBotanicalMushroom(
                        m, mx, my, mz, sc, MushroomSpecies.SHIITAKE,
                        leanX = (if (c == 0) 0.18f else -0.15f), leanZ = side * 0.35f,
                        detailSegs = 5
                    )
                }
            }
        }
    }

    // =========================================================================
    // 4. SOUTH COURTYARD: COMPOST BAYS, DRYING FRAMES, SCALE TABLE & SPOKED CART
    // =========================================================================

    fun addSouthCourtyardPropsAndMarketCart(m: ArsenalMeshBuilder) {
        // A. SW Iron-Strapped Timber Compost & Golden Oak-Sawdust Substrate Bays + Wheelbarrow & Tools!
        val bayCx = -13.4f; val bayCz = 12.2f
        val bayY = m.gy(bayCx, bayCz)
        m.addShadowQuad(bayCx, bayCz, 3.6f, 2.0f, 0.44f)
        // Heavy oak plank retaining walls + corner posts + forged-iron corner straps
        m.addBox(MatId.TIMBER_BARN, bayCx, bayY, 10.6f, 6.45f, 1.04f, 0.24f, 0.52f, 0.38f, 0.24f, 0.6f)
        for (bx in floatArrayOf(-16.5f, -13.4f, -10.3f)) {
            m.addBox(MatId.TIMBER_BARN, bx, bayY, bayCz, 0.24f, 1.04f, 3.25f, 0.52f, 0.38f, 0.24f, 0.6f)
            m.addBox(MatId.TIMBER_DARK, bx, bayY, 10.6f, 0.32f, 1.24f, 0.32f, 0.40f, 0.28f, 0.18f, 0.7f)
            m.addBox(MatId.TIMBER_DARK, bx, bayY, 13.8f, 0.32f, 1.18f, 0.32f, 0.40f, 0.28f, 0.18f, 0.7f)
            m.addBox(MatId.CANVAS_COLOR, bx, bayY + 0.88f, 10.6f, 0.36f, 0.08f, 0.36f, 0.26f, 0.28f, 0.32f, 0.8f, CustomWorldMat.SMELTER_IRON)
        }
        // Bay 1: Rich dark composted humus mound; Bay 2: Bright golden oak sawdust mound!
        m.addSphere(MatId.STONE_LIGHT, -15.0f, bayY + 0.26f, 12.1f, 1.38f, 0.86f, 1.32f, 4, 8, 0.30f, 0.23f, 0.17f, CustomWorldMat.PLOWED_SOIL)
        m.addSphere(MatId.WHEAT_GOLD, -11.8f, bayY + 0.28f, 12.1f, 1.38f, 0.92f, 1.32f, 4, 8, 0.90f, 0.74f, 0.42f)
        // Leaning wooden spade & iron-tined compost pitchfork against center divider
        m.addBeam(MatId.TIMBER_BARN, -13.1f, bayY + 0.05f, 14.1f, -13.28f, bayY + 1.56f, 13.65f, 0.028f, 0.026f, 5, 0.68f, 0.50f, 0.30f)
        m.addBox(MatId.CANVAS_COLOR, -13.1f, bayY + 0.04f, 14.12f, 0.24f, 0.30f, 0.04f, 0.34f, 0.36f, 0.40f, 0.8f, CustomWorldMat.SMELTER_IRON)
        // Stacked burlap spore-spawn grain sacks beside sawdust bay
        val skX = -9.1f; val skZ = 12.8f; val skY = m.gy(skX, skZ)
        for (i in 0..2) {
            m.addSphere(MatId.CANVAS_COLOR, skX + (i % 2) * 0.44f, skY + 0.28f + (i / 2) * 0.40f, skZ - (i % 2) * 0.28f, 0.32f, 0.26f, 0.44f, 3, 6, 0.82f, 0.72f, 0.52f)
        }

        // B. SE Multi-Tier Sun-Drying Trestle Frames + Overhead Drying Garlands!
        addSunDryingTrestle(m, cx = 9.6f, cz = 11.8f, lenX = 6.2f, seed = 0)
        addSunDryingTrestle(m, cx = 15.6f, cz = 11.8f, lenX = 4.2f, seed = 2)

        // C. Central Courtyard Grading & Brass-Scale Weighing Workbench (-4.8, 9.2)
        val tblX = -4.8f; val tblZ = 9.2f
        val tblY = m.gy(tblX, tblZ)
        m.addShadowQuad(tblX, tblZ, 2.35f, 1.65f, 0.46f)
        // Planked oak workbench + underside storage shelf + braced legs
        m.addBox(MatId.TIMBER_BARN, tblX, tblY + 0.82f, tblZ, 3.05f, 0.13f, 1.32f, 0.60f, 0.44f, 0.26f, 0.55f)
        m.addBox(MatId.TIMBER_DARK, tblX, tblY + 0.28f, tblZ, 2.72f, 0.08f, 1.04f, 0.48f, 0.34f, 0.21f, 0.6f)
        for (px in floatArrayOf(-1.32f, 1.32f)) {
            for (pz in floatArrayOf(-0.52f, 0.52f)) {
                m.addBox(MatId.TIMBER_DARK, tblX + px, tblY, tblZ + pz, 0.14f, 0.82f, 0.14f, 0.42f, 0.29f, 0.18f, 0.75f)
            }
        }
        // Sculpted Brass Dual-Pan Hanging Balance Scale right on the grading table!
        val scX = tblX + 0.06f; val scZ = tblZ - 0.18f; val scY = tblY + 0.95f
        m.addCylinder(MatId.CANVAS_COLOR, scX, scY, scZ, 0.14f, 0.09f, 0.08f, 8, 0.92f, 0.76f, 0.30f, CustomWorldMat.PALACE_GOLD)
        m.addCylinder(MatId.CANVAS_COLOR, scX, scY + 0.08f, scZ, 0.028f, 0.022f, 0.56f, 6, 0.94f, 0.78f, 0.32f, CustomWorldMat.PALACE_GOLD)
        m.addBeam(MatId.CANVAS_COLOR, scX - 0.34f, scY + 0.58f, scZ, scX + 0.34f, scY + 0.62f, scZ, 0.018f, 0.018f, 5, 0.94f, 0.78f, 0.32f, CustomWorldMat.PALACE_GOLD)
        for (side in floatArrayOf(-1f, 1f)) {
            val panX = scX + side * 0.32f
            val panY = scY + if (side < 0f) 0.26f else 0.30f
            m.addBeam(MatId.CANVAS_COLOR, panX, scY + 0.60f, scZ, panX - 0.09f, panY + 0.03f, scZ, 0.009f, 0.009f, 3, 0.88f, 0.72f, 0.28f, CustomWorldMat.PALACE_GOLD)
            m.addBeam(MatId.CANVAS_COLOR, panX, scY + 0.60f, scZ, panX + 0.09f, panY + 0.03f, scZ, 0.009f, 0.009f, 3, 0.88f, 0.72f, 0.28f, CustomWorldMat.PALACE_GOLD)
            m.addCylinder(MatId.CANVAS_COLOR, panX, panY, scZ, 0.12f, 0.14f, 0.045f, 8, 0.94f, 0.78f, 0.32f, CustomWorldMat.PALACE_GOLD)
        }
        // Mushrooms on left scale pan + glazed terracotta pickled-mushroom crocks + overflowing harvest baskets!
        addBotanicalMushroom(m, scX - 0.32f, scY + 0.30f, scZ, 0.36f, MushroomSpecies.PORCINI, detailSegs = 5)
        addWovenMushroomBasket(m, tblX - 0.94f, tblY + 0.95f, tblZ + 0.08f, 0.38f, MushroomSpecies.PORCINI, handleYaw = 0.2f)
        addWovenMushroomBasket(m, tblX + 0.96f, tblY + 0.95f, tblZ + 0.06f, 0.38f, MushroomSpecies.CHANTERELLE, handleYaw = -0.4f)
        // Glazed terracotta ceramic mushroom-brine crocks under & beside table
        for (crIdx in 0..1) {
            val cxK = tblX - 0.45f + crIdx * 0.42f
            m.addCylinder(MatId.ROOF_TERRACOTTA, cxK, tblY + 0.36f, tblZ + 0.15f, 0.14f, 0.17f, 0.34f, 8, 0.76f, 0.40f, 0.24f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE)
            m.addCylinder(MatId.TIMBER_DARK, cxK, tblY + 0.69f, tblZ + 0.15f, 0.15f, 0.15f, 0.05f, 8, 0.46f, 0.32f, 0.20f)
        }
        // Ground baskets & wooden shipping crate beside grading table
        addWovenMushroomBasket(m, tblX - 1.82f, m.gy(tblX - 1.82f, tblZ + 0.52f), tblZ + 0.52f, 0.45f, MushroomSpecies.SHIITAKE, handleYaw = 0.8f)
        addWovenMushroomBasket(m, tblX + 1.82f, m.gy(tblX + 1.82f, tblZ - 0.26f), tblZ - 0.26f, 0.43f, MushroomSpecies.BUTTON, handleYaw = 1.2f)

        // D. True 10-Spoked Vertical-Wheel Artisan Mushroom Market Handcart (4.2, 11.4)!
        val cartX = 4.2f; val cartZ = 11.4f
        val cartY = m.gy(cartX, cartZ)
        val wheelR = 0.60f
        val trackHalfZ = 0.82f
        val deckY = cartY + 0.70f
        m.addShadowQuad(cartX - 0.25f, cartZ, 1.95f, 1.25f, 0.48f)

        // Two TRUE vertical 10-spoked iron-rimmed wooden wheels (fixes old flat pancake wheels!)
        m.addSpokedWheel(cartX + 0.12f, cartY + wheelR, cartZ - trackHalfZ, wheelR, alongZAxis = true, spokes = 10)
        m.addSpokedWheel(cartX + 0.12f, cartY + wheelR, cartZ + trackHalfZ, wheelR, alongZAxis = true, spokes = 10)
        // Solid oak axle + bolster block
        m.addBeam(MatId.TIMBER_DARK, cartX + 0.12f, cartY + wheelR, cartZ - trackHalfZ - 0.12f, cartX + 0.12f, cartY + wheelR, cartZ + trackHalfZ + 0.12f, 0.068f, 0.068f, 6, 0.40f, 0.27f, 0.17f, capEnds = true)
        m.addBox(MatId.TIMBER_DARK, cartX + 0.12f, cartY + wheelR + 0.04f, cartZ, 0.26f, 0.14f, 1.46f, 0.42f, 0.28f, 0.18f, 0.7f)
        // Planked oak cart bed + flared slatted cargo rails + forged-iron corner straps
        m.addBox(MatId.TIMBER_BARN, cartX, deckY, cartZ, 2.38f, 0.10f, 1.42f, 0.64f, 0.46f, 0.28f, 0.55f)
        for (side in floatArrayOf(-1f, 1f)) {
            m.addBox(MatId.TIMBER_BARN, cartX, deckY + 0.10f, cartZ + side * 0.68f, 2.36f, 0.26f, 0.07f, 0.66f, 0.48f, 0.30f, 0.65f)
            m.addBox(MatId.TIMBER_BARN, cartX, deckY + 0.46f, cartZ + side * 0.74f, 2.42f, 0.12f, 0.07f, 0.62f, 0.44f, 0.27f, 0.65f)
            for (k in 0..3) {
                val px = cartX - 1.06f + k * 0.71f
                m.addBeam(MatId.TIMBER_DARK, px, deckY + 0.06f, cartZ + side * 0.68f, px, deckY + 0.62f, cartZ + side * 0.76f, 0.036f, 0.032f, 5, 0.44f, 0.30f, 0.19f)
                m.addBox(MatId.CANVAS_COLOR, px, deckY + 0.16f, cartZ + side * 0.73f, 0.07f, 0.09f, 0.04f, 0.26f, 0.28f, 0.32f, 0.8f, CustomWorldMat.SMELTER_IRON)
            }
        }
        m.addBox(MatId.TIMBER_BARN, cartX - 1.15f, deckY + 0.10f, cartZ, 0.08f, 0.46f, 1.40f, 0.62f, 0.44f, 0.27f, 0.65f)
        m.addBox(MatId.TIMBER_BARN, cartX + 1.15f, deckY + 0.10f, cartZ, 0.08f, 0.46f, 1.40f, 0.62f, 0.44f, 0.27f, 0.65f)
        // Curved oak pull shafts facing South-West gate + crossbar handle + front timber rest prop
        m.addBeam(MatId.TIMBER_DARK, cartX - 1.15f, deckY + 0.02f, cartZ - 0.42f, cartX - 2.38f, cartY + 0.64f, cartZ - 0.34f, 0.042f, 0.034f, 5, 0.46f, 0.32f, 0.20f, capEnds = true)
        m.addBeam(MatId.TIMBER_DARK, cartX - 1.15f, deckY + 0.02f, cartZ + 0.42f, cartX - 2.38f, cartY + 0.64f, cartZ + 0.34f, 0.042f, 0.034f, 5, 0.46f, 0.32f, 0.20f, capEnds = true)
        m.addBeam(MatId.TIMBER_BARN, cartX - 2.34f, cartY + 0.64f, cartZ - 0.38f, cartX - 2.34f, cartY + 0.64f, cartZ + 0.38f, 0.034f, 0.034f, 5, 0.60f, 0.42f, 0.25f, capEnds = true)
        m.addBeam(MatId.TIMBER_DARK, cartX - 1.56f, cartY, cartZ - 0.38f, cartX - 1.56f, deckY - 0.02f, cartZ - 0.38f, 0.032f, 0.032f, 5, 0.42f, 0.29f, 0.18f)
        m.addBeam(MatId.TIMBER_DARK, cartX - 1.56f, cartY, cartZ + 0.38f, cartX - 1.56f, deckY - 0.02f, cartZ + 0.38f, 0.032f, 0.032f, 5, 0.42f, 0.29f, 0.18f)
        // Wrought-iron hanging lantern on front corner post
        m.addBeam(MatId.CANVAS_COLOR, cartX - 1.12f, deckY + 0.56f, cartZ + 0.76f, cartX - 1.18f, deckY + 1.06f, cartZ + 0.82f, 0.018f, 0.016f, 4, 0.26f, 0.28f, 0.32f, CustomWorldMat.SMELTER_IRON)
        m.addWroughtIronLantern(cartX - 1.18f, deckY + 0.74f, cartZ + 0.82f, scale = 0.60f, warmTint = true)
        // 4 Brimming woven mushroom baskets packed in the handcart for market delivery!
        addWovenMushroomBasket(m, cartX - 0.68f, deckY + 0.10f, cartZ - 0.24f, 0.38f, MushroomSpecies.PORCINI, handleYaw = 0.4f)
        addWovenMushroomBasket(m, cartX + 0.08f, deckY + 0.10f, cartZ + 0.22f, 0.38f, MushroomSpecies.CHANTERELLE, handleYaw = 1.1f)
        addWovenMushroomBasket(m, cartX + 0.66f, deckY + 0.10f, cartZ - 0.20f, 0.37f, MushroomSpecies.SHIITAKE, handleYaw = -0.3f)
        addWovenMushroomBasket(m, cartX - 0.12f, deckY + 0.44f, cartZ - 0.12f, 0.33f, MushroomSpecies.BUTTON, handleYaw = 0.7f)
    }

    /** Multi-Tier Wooden Sun-Drying Trestle Frame with woven reed screens, golden/russet drying caps & hanging garlands! */
    private fun addSunDryingTrestle(
        m: ArsenalMeshBuilder,
        cx: Float, cz: Float, lenX: Float, seed: Int
    ) {
        val baseY = m.gy(cx, cz)
        val halfL = lenX * 0.48f
        m.addShadowQuad(cx, cz, lenX * 0.56f, 1.10f, 0.42f)

        // Sturdy timber trestle uprights extending up to carry an overhead garland drying pole!
        for (px in floatArrayOf(-halfL, halfL)) {
            m.addBox(MatId.TIMBER_DARK, cx + px, baseY, cz - 0.72f, 0.14f, 1.44f, 0.14f, 0.46f, 0.32f, 0.20f, 0.75f)
            m.addBox(MatId.TIMBER_DARK, cx + px, baseY, cz + 0.72f, 0.14f, 1.44f, 0.14f, 0.46f, 0.32f, 0.20f, 0.75f)
            m.addBeam(MatId.TIMBER_DARK, cx + px, baseY + 0.35f, cz - 0.72f, cx + px, baseY + 1.35f, cz + 0.72f, 0.042f, 0.042f, 4, 0.46f, 0.32f, 0.20f)
            // Tall center pole rising to support overhead drying garlands
            m.addBox(MatId.TIMBER_DARK, cx + px, baseY + 1.28f, cz, 0.12f, 1.22f, 0.12f, 0.44f, 0.30f, 0.19f, 0.8f)
        }
        // Overhead garland ridge pole + draped strings of sun-drying mushroom caps!
        m.addBeam(MatId.TIMBER_BARN, cx - halfL - 0.18f, baseY + 2.44f, cz, cx + halfL + 0.18f, baseY + 2.44f, cz, 0.045f, 0.045f, 5, 0.56f, 0.40f, 0.24f, capEnds = true)
        addDryingMushroomGarland(m, cx - halfL + 0.1f, baseY + 2.40f, cz + 0.06f, cx + halfL - 0.1f, baseY + 2.40f, cz + 0.06f, sag = 0.28f, count = 10, seed = seed)

        // 2 Woven Reed Drying Screen Trays packed with sliced golden Chanterelles & russet Porcini!
        for (tier in 0..1) {
            val ty = baseY + 0.64f + tier * 0.60f
            m.addBox(MatId.ROOF_THATCH, cx, ty, cz, lenX - 0.08f, 0.08f, 1.46f, 0.80f, 0.68f, 0.44f, 0.45f)
            m.addBox(MatId.TIMBER_DARK, cx, ty - 0.02f, cz - 0.74f, lenX + 0.12f, 0.13f, 0.08f, 0.46f, 0.33f, 0.20f, 0.75f)
            m.addBox(MatId.TIMBER_DARK, cx, ty - 0.02f, cz + 0.74f, lenX + 0.12f, 0.13f, 0.08f, 0.46f, 0.33f, 0.20f, 0.75f)

            val cols = (lenX * 1.4f).toInt().coerceIn(5, 9)
            for (c in 0 until cols) {
                val mx = cx - lenX * 0.42f + lenX * 0.84f * (c.toFloat() / (cols - 1))
                for (r in -1..1) {
                    val mz = cz + r * 0.42f
                    val kind = (c + r + tier + seed) % 3
                    val capR = if (kind == 0) 0.14f else 0.17f
                    val cr = when (kind) { 0 -> 0.92f; 1 -> 0.62f; else -> 0.88f }
                    val cg = when (kind) { 0 -> 0.68f; 1 -> 0.36f; else -> 0.82f }
                    val cb = when (kind) { 0 -> 0.22f; 1 -> 0.18f; else -> 0.70f }
                    m.addSphere(MatId.CANVAS_COLOR, mx, ty + 0.09f, mz, capR, 0.068f, capR, 2, 5, cr, cg, cb)
                }
            }
        }
    }
}
