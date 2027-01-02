package com.example.anno3d

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Ultra-Precision Architectural Wings, Waterwheel Trip-Hammer Forge, Royal Fitting Gallery,
 * Armor Proving Ground, Guild Wellhead, Delivery Wagon & Living Botanicals for the redesigned
 * Anno 1800 Nuremberg & Milanese Master Armorer's Guildhall ("아노 갑옷 제작소").
 */
internal object WorldArmorWorkshopDetails {

    private const val TWO_PI = (PI * 2.0).toFloat()

    /** True radial stone/brick voussoir arch spanning along X, facing ±Z. */
    fun addRadialArchZ(
        m: ArsenalMeshBuilder,
        cx: Float, springY: Float, cz: Float,
        innerR: Float, outerR: Float, depth: Float, segs: Int = 10,
        mat: MatId = MatId.STONE_LIGHT,
        custom: CustomWorldMat = CustomWorldMat.VINEYARD_TUSCAN_STONE,
        r: Float = 0.90f, g: Float = 0.83f, b: Float = 0.72f
    ) {
        val hd = depth * 0.5f
        for (i in 0 until segs) {
            val a0 = PI.toFloat() * i / segs
            val a1 = PI.toFloat() * (i + 1) / segs
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            val ix0 = cx + c0 * innerR; val iy0 = springY + s0 * innerR
            val ox0 = cx + c0 * outerR; val oy0 = springY + s0 * outerR
            val ix1 = cx + c1 * innerR; val iy1 = springY + s1 * innerR
            val ox1 = cx + c1 * outerR; val oy1 = springY + s1 * outerR
            val sh = if (i % 2 == 0) 1.0f else 0.92f
            m.addQuad(mat, ix1, iy1, cz + hd, ix0, iy0, cz + hd, ox0, oy0, cz + hd, ox1, oy1, cz + hd, 0f, 0f, 1f, 1f, r * sh, g * sh, b * sh, custom)
            m.addQuad(mat, ix0, iy0, cz - hd, ix1, iy1, cz - hd, ox1, oy1, cz - hd, ox0, oy0, cz - hd, 0f, 0f, 1f, 1f, r * sh * 0.90f, g * sh * 0.90f, b * sh * 0.92f, custom)
            m.addQuad(mat, ix0, iy0, cz + hd, ix1, iy1, cz + hd, ix1, iy1, cz - hd, ix0, iy0, cz - hd, 0f, 0f, 1f, 1f, r * 0.82f, g * 0.82f, b * 0.85f, custom)
            m.addQuad(mat, ox1, oy1, cz + hd, ox0, oy0, cz + hd, ox0, oy0, cz - hd, ox1, oy1, cz - hd, 0f, 0f, 1f, 1f, r * 1.03f, g * 1.03f, b * 1.02f, custom)
        }
    }

    /** True radial stone/brick voussoir arch spanning along Z, facing ±X. */
    fun addRadialArchX(
        m: ArsenalMeshBuilder,
        cx: Float, springY: Float, cz: Float,
        innerR: Float, outerR: Float, depth: Float, segs: Int = 10,
        mat: MatId = MatId.STONE_LIGHT,
        custom: CustomWorldMat = CustomWorldMat.VINEYARD_TUSCAN_STONE,
        r: Float = 0.90f, g: Float = 0.83f, b: Float = 0.72f
    ) {
        val hd = depth * 0.5f
        for (i in 0 until segs) {
            val a0 = PI.toFloat() * i / segs
            val a1 = PI.toFloat() * (i + 1) / segs
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            val iz0 = cz + c0 * innerR; val iy0 = springY + s0 * innerR
            val oz0 = cz + c0 * outerR; val oy0 = springY + s0 * outerR
            val iz1 = cz + c1 * innerR; val iy1 = springY + s1 * innerR
            val oz1 = cz + c1 * outerR; val oy1 = springY + s1 * outerR
            val sh = if (i % 2 == 0) 1.0f else 0.92f
            m.addQuad(mat, cx + hd, iy0, iz0, cx + hd, iy1, iz1, cx + hd, oy1, oz1, cx + hd, oy0, oz0, 0f, 0f, 1f, 1f, r * sh, g * sh, b * sh, custom)
            m.addQuad(mat, cx - hd, iy1, iz1, cx - hd, iy0, iz0, cx - hd, oy0, oz0, cx - hd, oy1, oz1, 0f, 0f, 1f, 1f, r * sh * 0.90f, g * sh * 0.90f, b * sh * 0.92f, custom)
            m.addQuad(mat, cx + hd, iy1, iz1, cx + hd, iy0, iz0, cx - hd, iy0, iz0, cx - hd, iy1, iz1, 0f, 0f, 1f, 1f, r * 0.82f, g * 0.82f, b * 0.85f, custom)
            m.addQuad(mat, cx + hd, oy0, oz0, cx + hd, oy1, oz1, cx - hd, oy1, oz1, cx - hd, oy0, oz0, 0f, 0f, 1f, 1f, r * 1.03f, g * 1.03f, b * 1.02f, custom)
        }
    }

    /** Crisp pitched terracotta barrel-tile gable roof with overhanging timber rafters & ridge tiles. */
    fun addTerracottaGableRoof(
        m: ArsenalMeshBuilder,
        cx: Float, cz: Float,
        w: Float, d: Float,
        yEave: Float, ridgeH: Float,
        ridgeAlongX: Boolean,
        overhang: Float = 0.55f,
        includeGables: Boolean = true
    ) {
        val hw = w * 0.5f; val hd = d * 0.5f
        val ohW = hw + overhang; val ohD = hd + overhang
        val yRidge = yEave + ridgeH
        val slopeDrop = if (ridgeAlongX) (overhang / hd) * ridgeH else (overhang / hw) * ridgeH
        val yOh = yEave - slopeDrop
        if (ridgeAlongX) {
            val uSpan = (ohW * 2f) * 0.36f
            val vSpan = kotlin.math.sqrt(ohD * ohD + (ridgeH + slopeDrop) * (ridgeH + slopeDrop)) * 0.36f
            // South slope (+Z)
            m.addQuad(MatId.ROOF_TERRACOTTA, cx - ohW, yOh, cz + ohD, cx + ohW, yOh, cz + ohD, cx + ohW, yRidge, cz, cx - ohW, yRidge, cz, 0f, 0f, uSpan, vSpan, 0.96f, 0.78f, 0.62f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE)
            // North slope (-Z)
            m.addQuad(MatId.ROOF_TERRACOTTA, cx + ohW, yOh, cz - ohD, cx - ohW, yOh, cz - ohD, cx - ohW, yRidge, cz, cx + ohW, yRidge, cz, 0f, 0f, uSpan, vSpan, 0.88f, 0.72f, 0.58f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE)
            // Terracotta ridge cap beam
            m.addBox(MatId.ROOF_TERRACOTTA, cx, yRidge - 0.08f, cz, ohW * 2f + 0.10f, 0.24f, 0.28f, 0.92f, 0.64f, 0.44f, 0.6f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE)
            if (includeGables) {
                for (side in floatArrayOf(-1f, 1f)) {
                    val gx = cx + side * hw
                    // Triangular plastered gable wall via 2 halves (quad degenerate trick with clean normal)
                    val gL = cz + hd; val gR = cz - hd
                    if (side > 0f) {
                        m.addQuad(MatId.WALL_CREAM, gx, yEave, gL, gx, yEave, gR, gx, yRidge, cz, gx, yRidge, cz, 0f, 0f, 2f, 2f, 0.94f, 0.88f, 0.76f)
                    } else {
                        m.addQuad(MatId.WALL_CREAM, gx, yEave, gR, gx, yEave, gL, gx, yRidge, cz, gx, yRidge, cz, 0f, 0f, 2f, 2f, 0.90f, 0.84f, 0.72f)
                    }
                    // Heavy exposed oak bargeboards framing gable triangle
                    m.addBeam(MatId.TIMBER_DARK, gx + side * 0.08f, yOh, cz + ohD, gx + side * 0.08f, yRidge + 0.04f, cz, 0.12f, 0.12f, 5, 0.36f, 0.23f, 0.14f)
                    m.addBeam(MatId.TIMBER_DARK, gx + side * 0.08f, yOh, cz - ohD, gx + side * 0.08f, yRidge + 0.04f, cz, 0.12f, 0.12f, 5, 0.36f, 0.23f, 0.14f)
                }
            }
        } else {
            val uSpan = (ohD * 2f) * 0.36f
            val vSpan = kotlin.math.sqrt(ohW * ohW + (ridgeH + slopeDrop) * (ridgeH + slopeDrop)) * 0.36f
            // East slope (+X)
            m.addQuad(MatId.ROOF_TERRACOTTA, cx + ohW, yOh, cz + ohD, cx + ohW, yOh, cz - ohD, cx, yRidge, cz - ohD, cx, yRidge, cz + ohD, 0f, 0f, uSpan, vSpan, 0.96f, 0.78f, 0.62f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE)
            // West slope (-X)
            m.addQuad(MatId.ROOF_TERRACOTTA, cx - ohW, yOh, cz - ohD, cx - ohW, yOh, cz + ohD, cx, yRidge, cz + ohD, cx, yRidge, cz - ohD, 0f, 0f, uSpan, vSpan, 0.88f, 0.72f, 0.58f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE)
            m.addBox(MatId.ROOF_TERRACOTTA, cx, yRidge - 0.08f, cz, 0.28f, 0.24f, ohD * 2f + 0.10f, 0.92f, 0.64f, 0.44f, 0.6f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE)
            if (includeGables) {
                for (side in floatArrayOf(-1f, 1f)) {
                    val gz = cz + side * hd
                    if (side > 0f) {
                        m.addQuad(MatId.WALL_CREAM, cx - hw, yEave, gz, cx + hw, yEave, gz, cx, yRidge, gz, cx, yRidge, gz, 0f, 0f, 2f, 2f, 0.94f, 0.88f, 0.76f)
                    } else {
                        m.addQuad(MatId.WALL_CREAM, cx + hw, yEave, gz, cx - hw, yEave, gz, cx, yRidge, gz, cx, yRidge, gz, 0f, 0f, 2f, 2f, 0.90f, 0.84f, 0.72f)
                    }
                    m.addBeam(MatId.TIMBER_DARK, cx - ohW, yOh, gz + side * 0.08f, cx, yRidge + 0.04f, gz + side * 0.08f, 0.12f, 0.12f, 5, 0.36f, 0.23f, 0.14f)
                    m.addBeam(MatId.TIMBER_DARK, cx + ohW, yOh, gz + side * 0.08f, cx, yRidge + 0.04f, gz + side * 0.08f, 0.12f, 0.12f, 5, 0.36f, 0.23f, 0.14f)
                }
            }
        }
    }

    // =========================================================================
    // 1. WEST WATER-POWERED TRIP-HAMMER PLATE FORGE & GIANT 4.8m WATERWHEEL
    // =========================================================================
    fun buildWestWaterwheelTripHammerForge(m: ArsenalMeshBuilder) {
        val shedCx = -11.4f; val shedCz = 6.8f
        val shedW = 5.8f; val shedD = 9.4f
        val by = m.gy(shedCx, shedCz)
        val deckY = by + 0.28f

        m.addShadowQuad(shedCx - 1.2f, shedCz, 5.2f, 5.6f, 0.48f)

        // --- A. STONE-LINED MILLRACE CANAL (x = -17.6..-14.8, z = -12.8..+12.8) + WATERFLUME ---
        val canalCx = -16.2f
        val cy = m.gy(canalCx, 0f)
        var canalMaxGy = cy
        for (iz in 0..8) {
            val sz = -12.8f + iz * (25.6f / 8f)
            val g = m.gy(canalCx, sz)
            if (g > canalMaxGy) canalMaxGy = g
        }
        val canalFloorY = canalMaxGy + 0.08f
        val canalWaterY = kotlin.math.max(cy + 0.46f, canalFloorY + 0.28f)
        m.addBox(MatId.STONE_LIGHT, canalCx, canalFloorY - 0.26f, 0.0f, 2.72f, 0.26f, 26.0f, 0.24f, 0.34f, 0.38f, 0.44f, CustomWorldMat.FORTRESS_PLINTH)
        m.addBox(MatId.STONE_LIGHT, canalCx - 1.48f, cy - 0.18f, 0.0f, 0.48f, (canalWaterY + 0.26f) - (cy - 0.18f), 26.2f, 0.86f, 0.80f, 0.70f, 0.46f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
        m.addBox(MatId.STONE_LIGHT, canalCx + 1.48f, cy - 0.18f, 0.0f, 0.48f, (canalWaterY + 0.26f) - (cy - 0.18f), 26.2f, 0.86f, 0.80f, 0.70f, 0.46f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
        // Subdivide the 25.8m canal into 8 segments so terrain never pokes through mid-span
        val segs = 8
        val segHalfD = 12.9f / segs
        for (s in 0 until segs) {
            val sz = -12.9f + (s + 0.5f) * (25.8f / segs)
            m.addWaterQuad(canalCx, canalWaterY, sz, 1.26f, segHalfD + 0.02f)
        }
        // Small arched timber footbridge crossing millrace near north end (-16.2, -3.2)
        m.addBox(MatId.TIMBER_BARN, canalCx, cy + 0.72f, -3.2f, 3.45f, 0.16f, 1.65f, 0.64f, 0.45f, 0.26f, 0.65f)
        for (rz in floatArrayOf(-3.95f, -2.45f)) {
            m.addBeam(MatId.TIMBER_DARK, canalCx - 1.6f, cy + 1.42f, rz, canalCx + 1.6f, cy + 1.42f, rz, 0.055f, 0.055f, 5, 0.38f, 0.24f, 0.14f)
        }

        // --- B. GIANT 4.8m OVERSHOT OAK & IRON WATERWHEEL (-15.55, +5.4) + ELEVATED WOODEN FLUME ---
        val wx = -15.35f; val wz = 5.4f
        val wyCenter = cy + 2.55f
        val wRad = 2.38f
        val wThick = 0.82f
        // Heavy timber A-frame bearing trestle + iron axle shaft extending straight into the forge trip-hammer!
        m.addBeam(MatId.TIMBER_DARK, wx - 1.05f, cy, wz - 0.85f, wx - 0.62f, wyCenter + 0.18f, wz, 0.14f, 0.12f, 6, 0.38f, 0.24f, 0.14f)
        m.addBeam(MatId.TIMBER_DARK, wx - 1.05f, cy, wz + 0.85f, wx - 0.62f, wyCenter + 0.18f, wz, 0.14f, 0.12f, 6, 0.38f, 0.24f, 0.14f)
        m.addBeam(MatId.TIMBER_DARK, wx - 0.75f, wyCenter, wz, shedCx - 1.65f, wyCenter, wz, 0.22f, 0.22f, 10, 0.36f, 0.23f, 0.14f, capEnds = true)
        // Twin spoked timber wheel rims + 16 angled wooden water buckets + riveted iron tire bands!
        val buckets = 16
        for (i in 0 until buckets) {
            val a0 = i * (TWO_PI / buckets); val a1 = (i + 1) * (TWO_PI / buckets)
            val y0 = wyCenter + sin(a0) * wRad; val z0 = wz + cos(a0) * wRad
            val y1 = wyCenter + sin(a1) * wRad; val z1 = wz + cos(a1) * wRad
            for (sx in floatArrayOf(-wThick * 0.5f, wThick * 0.5f)) {
                m.addBeam(MatId.TIMBER_BARN, wx + sx, y0, z0, wx + sx, y1, z1, 0.085f, 0.085f, 5, 0.56f, 0.38f, 0.22f)
                m.addBeam(MatId.CANVAS_COLOR, wx + sx, wyCenter + sin(a0) * (wRad + 0.08f), wz + cos(a0) * (wRad + 0.08f), wx + sx, wyCenter + sin(a1) * (wRad + 0.08f), wz + cos(a1) * (wRad + 0.08f), 0.032f, 0.032f, 4, 0.24f, 0.26f, 0.30f, CustomWorldMat.SMELTER_IRON)
                if (i % 2 == 0) {
                    m.addBeam(MatId.TIMBER_DARK, wx + sx, wyCenter, wz, wx + sx, y0, z0, 0.068f, 0.055f, 5, 0.42f, 0.28f, 0.17f)
                }
            }
            // Transverse wooden water paddle bucket spanning wheel width
            m.addBeam(MatId.TIMBER_BARN, wx - wThick * 0.5f, y0, z0, wx + wThick * 0.5f, y0, z0, 0.11f, 0.11f, 4, 0.64f, 0.44f, 0.24f, capEnds = true)
        }
        // Elevated Timber Water-Flume Trestle feeding the top of the overshot waterwheel from the North!
        val flumeY = wyCenter + wRad + 0.38f
        m.addBox(MatId.TIMBER_DARK, wx, flumeY, wz - 3.65f, 0.92f, 0.14f, 7.2f, 0.44f, 0.30f, 0.18f, 0.6f)
        m.addBox(MatId.TIMBER_DARK, wx - 0.40f, flumeY + 0.12f, wz - 3.65f, 0.12f, 0.36f, 7.2f, 0.44f, 0.30f, 0.18f, 0.6f)
        m.addBox(MatId.TIMBER_DARK, wx + 0.40f, flumeY + 0.12f, wz - 3.65f, 0.12f, 0.36f, 7.2f, 0.44f, 0.30f, 0.18f, 0.6f)
        m.addWaterQuad(wx, flumeY + 0.34f, wz - 3.65f, 0.34f, 3.45f)
        for (fz in floatArrayOf(wz - 6.6f, wz - 4.2f, wz - 1.8f)) {
            m.addBeam(MatId.TIMBER_DARK, wx - 0.58f, cy, fz, wx - 0.42f, flumeY, fz, 0.11f, 0.09f, 5, 0.38f, 0.25f, 0.15f)
            m.addBeam(MatId.TIMBER_DARK, wx + 0.58f, cy, fz, wx + 0.42f, flumeY, fz, 0.11f, 0.09f, 5, 0.38f, 0.25f, 0.15f)
            m.addBeam(MatId.TIMBER_BARN, wx - 0.55f, flumeY - 0.12f, fz, wx + 0.55f, flumeY - 0.12f, fz, 0.09f, 0.09f, 5, 0.54f, 0.36f, 0.21f)
        }

        // --- C. OPEN HEAVY-TIMBER & TUSCAN-STONE TERRACOTTA FOUNDRY SHED (x = -14.3..-8.5, z = 2.1..11.5) ---
        m.addBox(MatId.STONE_LIGHT, shedCx, by - 0.22f, shedCz, shedW + 0.36f, 0.50f, shedD + 0.36f, 0.84f, 0.78f, 0.68f, 0.45f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
        // Rear low Tuscan stone dwarf wall along west side + 10 heavy braced oak foundry posts!
        m.addBox(MatId.STONE_LIGHT, shedCx - shedW * 0.5f + 0.24f, deckY, shedCz, 0.48f, 1.85f, shedD, 0.88f, 0.81f, 0.70f, 0.46f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
        val eaveY = deckY + 3.65f
        for (px in floatArrayOf(shedCx - shedW * 0.5f + 0.24f, shedCx + shedW * 0.5f - 0.24f)) {
            for (pz in floatArrayOf(shedCz - 4.4f, shedCz - 1.5f, shedCz + 1.5f, shedCz + 4.4f)) {
                m.addBox(MatId.STONE_LIGHT, px, deckY, pz, 0.50f, 0.42f, 0.50f, 0.90f, 0.84f, 0.74f, 0.55f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
                m.addBox(MatId.TIMBER_DARK, px, deckY + 0.42f, pz, 0.32f, 3.25f, 0.32f, 0.38f, 0.24f, 0.14f, 0.65f)
                m.addBeam(MatId.TIMBER_DARK, px, eaveY - 0.88f, pz, px, eaveY - 0.06f, pz + (if (pz < shedCz) 0.75f else -0.75f), 0.085f, 0.085f, 4, 0.40f, 0.26f, 0.15f)
            }
            m.addBox(MatId.TIMBER_DARK, px, eaveY - 0.16f, shedCz, 0.36f, 0.30f, shedD + 0.24f, 0.38f, 0.24f, 0.14f, 0.65f)
        }
        // Hanging warm lanterns under east forge eaves facing courtyard
        m.addWroughtIronLantern(shedCx + shedW * 0.5f + 0.22f, eaveY - 0.75f, shedCz - 1.5f, scale = 0.84f, warmTint = true)
        m.addWroughtIronLantern(shedCx + shedW * 0.5f + 0.22f, eaveY - 0.75f, shedCz + 1.5f, scale = 0.84f, warmTint = true)

        // Sweeping Terracotta Barrel-Tile Gable Roof + Raised Timber Smoke Louver Ridge!
        addTerracottaGableRoof(m, shedCx, shedCz, shedW, shedD, eaveY + 0.08f, ridgeH = 2.65f, ridgeAlongX = false, overhang = 0.62f, includeGables = true)

        // --- D. HORIZONTAL WATER-DRIVEN HELVE TRIP-HAMMER POUNDING GLOWING BREASTPLATE (-12.0, +5.4) ---
        val hx = -11.9f; val hz = 5.4f
        // Heavy iron-studded cam barrel on waterwheel shaft + timber pivot yoke + massive horizontal oak helve beam & steel hammer head!
        m.addCylinder(MatId.TIMBER_DARK, -13.45f, wyCenter - 0.55f, hz, 0.55f, 0.55f, 1.10f, 8, 0.38f, 0.24f, 0.14f)
        m.addBox(MatId.TIMBER_DARK, -12.65f, deckY, hz, 0.62f, 1.85f, 1.35f, 0.40f, 0.26f, 0.16f, 0.65f)
        m.addBeam(MatId.TIMBER_BARN, -13.35f, deckY + 1.35f, hz, -10.55f, deckY + 1.62f, hz, 0.18f, 0.16f, 6, 0.58f, 0.39f, 0.22f, capEnds = true)
        // Massive forged-iron hammer head poised over glowing steel cuirass on oak anvil block!
        m.addBox(MatId.CANVAS_COLOR, -10.72f, deckY + 1.18f, hz, 0.56f, 0.68f, 0.48f, 0.30f, 0.33f, 0.38f, 0.8f, CustomWorldMat.SMELTER_IRON)
        m.addCylinder(MatId.TREE_BARK, -10.72f, deckY, hz, 0.54f, 0.48f, 0.78f, 10, 0.44f, 0.32f, 0.20f)
        m.addBox(MatId.CANVAS_COLOR, -10.72f, deckY + 0.78f, hz, 0.62f, 0.24f, 0.54f, 0.34f, 0.37f, 0.42f, 0.8f, CustomWorldMat.SMELTER_IRON)
        m.addBox(MatId.CANVAS_COLOR, -10.72f, deckY + 1.02f, hz, 0.44f, 0.08f, 0.36f, 1.0f, 0.60f, 0.16f, 0.8f, CustomWorldMat.SMELTER_MOLTEN)

        // --- E. DOMED BEEHIVE ANNEALING FURNACE, CONCERTINA BELLOWS & 14.2m BRICK FORGE CHIMNEY (-12.4, +9.4) ---
        val fx = -12.4f; val fz = 9.4f
        m.addBox(MatId.WALL_BRICK, fx, deckY, fz, 2.55f, 1.25f, 2.85f, 0.88f, 0.56f, 0.38f, 0.46f, CustomWorldMat.SMELTER_BRICK)
        m.addBox(MatId.STONE_LIGHT, fx, deckY + 1.25f, fz, 2.72f, 0.18f, 3.02f, 0.90f, 0.84f, 0.74f, 0.5f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
        // Recessed glowing molten forge hearth + iron arch mouth + domed brick beehive hood
        m.addBox(MatId.CANVAS_COLOR, fx + 0.45f, deckY + 1.42f, fz, 1.25f, 0.28f, 1.42f, 1.0f, 0.56f, 0.16f, 0.8f, CustomWorldMat.SMELTER_MOLTEN)
        addRadialArchX(m, fx + 1.18f, deckY + 1.46f, fz, innerR = 0.58f, outerR = 0.76f, depth = 0.28f, segs = 8, mat = MatId.CANVAS_COLOR, custom = CustomWorldMat.SMELTER_IRON, r = 0.24f, g = 0.26f, b = 0.30f)
        m.addSphere(MatId.WALL_BRICK, fx - 0.15f, deckY + 2.25f, fz, 1.25f, 1.15f, 1.32f, 5, 10, 0.86f, 0.54f, 0.36f, CustomWorldMat.SMELTER_BRICK)
        // Towering 14.2m Tapered Square Brick Forge Chimney strapped with black iron bands!
        m.addTaperedBox(MatId.CHIMNEY_BRICK, fx - 0.35f, deckY + 2.85f, fz, 1.48f, 1.48f, 0.92f, 0.92f, 10.6f, 0.84f, 0.52f, 0.36f, 0.44f, CustomWorldMat.SMELTER_BRICK)
        for (bh in floatArrayOf(5.8f, 8.6f, 11.4f)) {
            val bw = 1.46f - (bh - 2.85f) * 0.050f
            m.addBox(MatId.CANVAS_COLOR, fx - 0.35f, deckY + bh, fz, bw + 0.08f, 0.16f, bw + 0.08f, 0.22f, 0.24f, 0.28f, 0.8f, CustomWorldMat.SMELTER_IRON)
        }
        m.addBox(MatId.STONE_LIGHT, fx - 0.35f, deckY + 13.42f, fz, 1.26f, 0.32f, 1.26f, 0.92f, 0.86f, 0.76f, 0.55f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
        m.addCylinder(MatId.ROOF_TERRACOTTA, fx - 0.35f, deckY + 13.74f, fz, 0.34f, 0.28f, 0.46f, 8, 0.86f, 0.48f, 0.30f)

        // Sculpted Concertina Leather-and-Oak Blacksmith Bellows beside the Furnace (-12.5, +7.3)
        m.addBox(MatId.TIMBER_DARK, -12.5f, deckY, 7.35f, 1.35f, 0.65f, 0.95f, 0.40f, 0.26f, 0.16f, 0.7f)
        m.addTaperedBox(MatId.TIMBER_BARN, -12.5f, deckY + 0.65f, 7.35f, 1.25f, 0.86f, 1.15f, 0.74f, 0.46f, 0.48f, 0.30f, 0.18f, 0.7f)
        m.addBeam(MatId.TIMBER_BARN, -12.2f, deckY + 1.12f, 7.35f, -10.85f, deckY + 1.72f, 7.35f, 0.045f, 0.040f, 5, 0.62f, 0.44f, 0.24f, capEnds = true)

        // Twin Horned Shaping Anvils + Stone Live Quenching Trough along East Courtyard Edge of Forge!
        m.addHornedAnvilOnStump(-9.85f, deckY, 3.65f, glowingWorkpiece = true)
        m.addHornedAnvilOnStump(-9.85f, deckY, 9.65f, glowingWorkpiece = true)
        val qx = -9.95f; val qz = 7.45f
        m.addBox(MatId.STONE_LIGHT, qx, deckY, qz, 1.05f, 0.28f, 2.25f, 0.72f, 0.68f, 0.60f, 0.5f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
        m.addBox(MatId.STONE_LIGHT, qx - 0.44f, deckY + 0.26f, qz, 0.18f, 0.46f, 2.25f, 0.88f, 0.82f, 0.72f, 0.5f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
        m.addBox(MatId.STONE_LIGHT, qx + 0.44f, deckY + 0.26f, qz, 0.18f, 0.46f, 2.25f, 0.88f, 0.82f, 0.72f, 0.5f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
        m.addBox(MatId.STONE_LIGHT, qx, deckY + 0.26f, qz - 1.03f, 1.05f, 0.46f, 0.20f, 0.88f, 0.82f, 0.72f, 0.5f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
        m.addBox(MatId.STONE_LIGHT, qx, deckY + 0.26f, qz + 1.03f, 1.05f, 0.46f, 0.20f, 0.88f, 0.82f, 0.72f, 0.5f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
        m.addWaterQuad(qx, deckY + 0.60f, qz, 0.36f, 0.94f)
    }

    // =========================================================================
    // 2. NE 2-STORY TIMBER-TRUSS ROYAL FITTING HALL & ARMOR SHOWCASE GALLERY
    // =========================================================================
    fun buildNorthEastFittingAndShowcaseHall(m: ArsenalMeshBuilder) {
        val cx = 10.6f; val cz = -8.8f
        val w = 11.8f; val d = 7.8f
        val by = m.gy(cx, cz)
        val deckY = by + 0.32f
        val y2 = deckY + 3.45f
        val eaveY = y2 + 3.15f

        m.addShadowQuad(cx + 0.3f, cz + 0.4f, w * 0.56f, d * 0.60f, 0.50f)

        // Dressed Tuscan-stone foundation + rear North & East masonry walls (open front South showcase arcade!)
        m.addBox(MatId.STONE_LIGHT, cx, by - 0.24f, cz, w + 0.42f, 0.56f, d + 0.42f, 0.86f, 0.80f, 0.70f, 0.45f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
        m.addBox(MatId.STONE_LIGHT, cx, deckY, cz - d * 0.5f + 0.26f, w, 3.45f, 0.52f, 0.90f, 0.84f, 0.74f, 0.45f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
        m.addBox(MatId.STONE_LIGHT, cx + w * 0.5f - 0.26f, deckY, cz, 0.52f, 3.45f, d, 0.90f, 0.84f, 0.74f, 0.45f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
        m.addBox(MatId.STONE_LIGHT, cx - w * 0.5f + 0.26f, deckY, cz, 0.52f, 3.45f, d, 0.90f, 0.84f, 0.74f, 0.45f, CustomWorldMat.VINEYARD_TUSCAN_STONE)

        // 4-Bay Heavy Oak & Cobalt-Velvet Open South Showcase Colonnade (z = -4.9)
        val frontZ = cz + d * 0.5f - 0.26f
        val posts = floatArrayOf(cx - 5.4f, cx - 2.7f, cx, cx + 2.7f, cx + 5.4f)
        for ((i, px) in posts.withIndex()) {
            m.addBox(MatId.STONE_LIGHT, px, deckY, frontZ, 0.56f, 0.48f, 0.56f, 0.92f, 0.86f, 0.76f, 0.55f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
            m.addBox(MatId.TIMBER_DARK, px, deckY + 0.48f, frontZ, 0.34f, 2.98f, 0.34f, 0.36f, 0.23f, 0.14f, 0.65f)
            if (i < posts.size - 1) {
                val mx = (px + posts[i + 1]) * 0.5f
                m.addBeam(MatId.TIMBER_DARK, px, y2 - 0.75f, frontZ, px + 0.68f, y2 - 0.08f, frontZ, 0.08f, 0.08f, 4, 0.38f, 0.24f, 0.15f)
                m.addBeam(MatId.TIMBER_DARK, posts[i + 1], y2 - 0.75f, frontZ, posts[i + 1] - 0.68f, y2 - 0.08f, frontZ, 0.08f, 0.08f, 4, 0.38f, 0.24f, 0.15f)
                // Royal Sapphire-Blue & Gold Milanese guild valance drape under beam
                m.addBox(MatId.CANVAS_COLOR, mx, y2 - 0.46f, frontZ + 0.18f, 2.18f, 0.36f, 0.06f, 0.16f, 0.32f, 0.66f, 0.8f, CustomWorldMat.RALLY_VELVET_DAMASK)
                m.addBox(MatId.CANVAS_COLOR, mx, y2 - 0.52f, frontZ + 0.20f, 2.20f, 0.07f, 0.05f, 0.95f, 0.79f, 0.28f, 0.8f, CustomWorldMat.PALACE_GOLD)
            }
            if (i == 1 || i == 3) {
                m.addWroughtIronLantern(px, deckY + 2.45f, frontZ + 0.42f, scale = 0.80f, warmTint = true)
            }
        }

        // --- 2ND STORY: Jettied Cream-Plaster & Dark-Oak Half-Timbered Engraving Loft + Cantilevered Balcony ---
        m.addBox(MatId.TIMBER_DARK, cx, y2 - 0.10f, cz + 0.25f, w + 0.55f, 0.32f, d + 0.85f, 0.36f, 0.23f, 0.14f, 0.65f)
        m.addBox(MatId.WALL_CREAM, cx, y2 + 0.20f, cz, w + 0.20f, 2.95f, d + 0.20f, 0.95f, 0.90f, 0.78f, 0.45f)
        // Exposed half-timber posts & X-braces across upper facade
        for (px in posts) {
            m.addBox(MatId.TIMBER_DARK, px, y2 + 0.18f, cz + d * 0.5f + 0.12f, 0.24f, 2.98f, 0.14f, 0.36f, 0.23f, 0.14f, 0.7f)
        }
        m.addBox(MatId.TIMBER_DARK, cx, eaveY - 0.18f, cz, w + 0.40f, 0.26f, d + 0.40f, 0.36f, 0.23f, 0.14f, 0.65f)
        // Cantilevered south wooden gallery walkway + railing overlooking the courtyard!
        val balZ = cz + d * 0.5f + 0.95f
        m.addBox(MatId.TIMBER_BARN, cx, y2 + 0.18f, cz + d * 0.5f + 0.55f, w + 0.24f, 0.16f, 1.05f, 0.62f, 0.43f, 0.25f, 0.65f)
        m.addBeam(MatId.TIMBER_DARK, cx - w * 0.5f, y2 + 1.12f, balZ, cx + w * 0.5f, y2 + 1.12f, balZ, 0.06f, 0.06f, 5, 0.38f, 0.24f, 0.15f)
        for (bi in 0..14) {
            val bx = cx - w * 0.48f + bi * (w * 0.96f / 14f)
            m.addCylinder(MatId.TIMBER_DARK, bx, y2 + 0.32f, balZ, 0.032f, 0.030f, 0.80f, 4, 0.40f, 0.26f, 0.15f)
        }
        // 3 Realistic 6-Pane Casement Windows on Upper Floor (South & North)
        for (wx in floatArrayOf(cx - 3.6f, cx, cx + 3.6f)) {
            m.addCasementWindowZ(wx, y2 + 1.68f, cz + d * 0.5f + 0.12f, 1.48f, 1.58f, facingSouth = true, ironGrille = false, withShutters = true, withFlowerBox = true)
            m.addCasementWindowZ(wx, y2 + 1.68f, cz - d * 0.5f - 0.12f, 1.48f, 1.58f, facingSouth = false, ironGrille = false, withShutters = true, withFlowerBox = false)
        }
        // Sweeping Terracotta Barrel-Tile Gable Roof + Center Dormer!
        addTerracottaGableRoof(m, cx, cz, w + 0.25f, d + 0.35f, eaveY + 0.06f, ridgeH = 3.25f, ridgeAlongX = true, overhang = 0.68f, includeGables = true)

        // --- GROUND-FLOOR ROYAL SAPPHIRE-VELVET ARMORY SHOWCASE: 5 FULL-PLATE KNIGHT SUITS & TROPHIES! ---
        m.addBox(MatId.STONE_LIGHT, cx - 0.6f, deckY, cz - 1.35f, 8.6f, 0.26f, 2.55f, 0.92f, 0.87f, 0.78f, 0.5f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
        m.addBox(MatId.CANVAS_COLOR, cx - 0.6f, deckY + 0.25f, cz - 1.35f, 8.35f, 0.06f, 2.35f, 0.16f, 0.32f, 0.66f, 0.75f, CustomWorldMat.RALLY_VELVET_DAMASK)
        val plumes = arrayOf(
            floatArrayOf(0.16f, 0.36f, 0.78f),
            floatArrayOf(0.95f, 0.78f, 0.26f),
            floatArrayOf(0.84f, 0.16f, 0.18f),
            floatArrayOf(0.18f, 0.56f, 0.30f),
            floatArrayOf(0.16f, 0.36f, 0.78f)
        )
        for (k in 0 until 5) {
            val sx = cx - 4.0f + k * 1.72f
            val pl = plumes[k]
            m.addFullPlateArmorStand(sx, deckY + 0.30f, cz - 1.35f, facingYaw = 0f, plumeR = pl[0], plumeG = pl[1], plumeB = pl[2], gildedTrim = true)
            // Mounted heraldic heater shield & crossed poleaxes on rear Tuscan stone wall behind each knight!
            m.addHeraldicShield(sx, deckY + 1.85f, cz - d * 0.5f + 0.62f, 0f, 0.16f, 0.32f, 0.66f)
        }
        // Master Engraving & Fitting Bench on East side of gallery
        val bx = cx + 4.35f; val bz = cz + 0.25f
        m.addBox(MatId.TIMBER_BARN, bx, deckY + 0.84f, bz, 1.45f, 0.12f, 2.35f, 0.64f, 0.45f, 0.26f, 0.65f)
        for (lx in floatArrayOf(-0.55f, 0.55f)) {
            for (lz in floatArrayOf(-0.98f, 0.98f)) {
                m.addBox(MatId.TIMBER_DARK, bx + lx, deckY, bz + lz, 0.12f, 0.84f, 0.12f, 0.38f, 0.24f, 0.14f, 0.7f)
            }
        }
        m.addSphere(MatId.CANVAS_COLOR, bx, deckY + 1.14f, bz - 0.55f, 0.17f, 0.19f, 0.18f, 4, 8, 0.88f, 0.91f, 0.96f, CustomWorldMat.SMELTER_IRON)
        m.addSphere(MatId.CANVAS_COLOR, bx, deckY + 1.14f, bz + 0.55f, 0.17f, 0.19f, 0.18f, 4, 8, 0.96f, 0.80f, 0.28f, CustomWorldMat.PALACE_GOLD)
    }

    // =========================================================================
    // 3. SE ARMOR PROVING GROUND, GUILD WELLHEAD, DELIVERY WAGON & LIVING TREES
    // =========================================================================
    fun buildProvingGroundWellheadWagonAndTrees(m: ArsenalMeshBuilder) {
        // --- A. SOUTH-CENTER ROOFED COPPER-DOME GUILD FORGING WELLHEAD (0.6, +10.2) ---
        val wx = 0.6f; val wz = 10.2f
        val wy = m.gy(wx, wz)
        m.addShadowQuad(wx, wz, 2.65f, 2.65f, 0.42f)
        // Stepped octagonal Tuscan-stone curb + shimmering live well water!
        m.addCylinder(MatId.STONE_LIGHT, wx, wy - 0.10f, wz, 2.28f, 2.22f, 0.22f, 8, 0.88f, 0.82f, 0.72f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
        m.addCylinder(MatId.STONE_LIGHT, wx, wy + 0.12f, wz, 1.56f, 1.52f, 0.86f, 8, 0.92f, 0.86f, 0.76f, CustomWorldMat.VINEYARD_TUSCAN_STONE, capTop = false)
        m.addCylinder(MatId.STONE_LIGHT, wx, wy + 0.96f, wz, 1.66f, 1.64f, 0.12f, 8, 0.96f, 0.92f, 0.84f, CustomWorldMat.PALACE_LIMESTONE, capTop = false)
        m.addWaterQuad(wx, wy + 0.68f, wz, 1.18f, 1.18f)
        // 4 heavy braced oak well-house posts + iron windlass roller + hanging wooden bucket!
        for (px in floatArrayOf(-1.25f, 1.25f)) {
            for (pz in floatArrayOf(-1.25f, 1.25f)) {
                m.addBox(MatId.TIMBER_DARK, wx + px, wy + 0.12f, wz + pz, 0.22f, 2.95f, 0.22f, 0.36f, 0.23f, 0.14f, 0.7f)
            }
        }
        m.addBeam(MatId.TIMBER_BARN, wx - 1.32f, wy + 1.85f, wz, wx + 1.52f, wy + 1.85f, wz, 0.10f, 0.10f, 8, 0.60f, 0.41f, 0.23f, capEnds = true)
        m.addBeam(MatId.CANVAS_COLOR, wx, wy + 1.85f, wz, wx, wy + 1.22f, wz, 0.020f, 0.020f, 4, 0.24f, 0.26f, 0.30f, CustomWorldMat.SMELTER_IRON)
        m.addCylinder(MatId.TIMBER_BARN, wx, wy + 0.94f, wz, 0.20f, 0.24f, 0.34f, 8, 0.66f, 0.46f, 0.26f)
        // Ribbed Verdigris-Copper Octagonal Wellhead Cupola + Gilded Crossed-Hammers Finial!
        m.addCylinder(MatId.ROOF_COPPER, wx, wy + 3.04f, wz, 2.15f, 1.25f, 0.98f, 8, 0.32f, 0.64f, 0.56f)
        m.addCone(MatId.ROOF_COPPER, wx, wy + 4.00f, wz, 1.28f, 1.48f, 8, 0.36f, 0.68f, 0.60f)
        m.addSphere(MatId.CANVAS_COLOR, wx, wy + 5.56f, wz, 0.20f, 0.20f, 0.20f, 4, 8, 0.96f, 0.80f, 0.28f, CustomWorldMat.PALACE_GOLD)

        // --- B. SE ARMOR PROVING & IMPACT-TESTING YARD (+10.8, +5.8): QUINTAIN DUMMY, GRINDSTONE & CRANE! ---
        val py = m.gy(11.4f, 5.8f)
        // 1. Rotating Wooden Knight's Quintain & Steel-Breastplate Impact Proving Dummy (+10.2, +5.2)
        val qx = 10.2f; val qz = 5.2f
        m.addBox(MatId.TIMBER_DARK, qx, py, qz, 1.45f, 0.16f, 0.32f, 0.38f, 0.24f, 0.14f, 0.7f)
        m.addBox(MatId.TIMBER_DARK, qx, py, qz, 0.32f, 0.16f, 1.45f, 0.38f, 0.24f, 0.14f, 0.7f)
        m.addCylinder(MatId.TIMBER_BARN, qx, py + 0.14f, qz, 0.12f, 0.10f, 2.18f, 8, 0.58f, 0.40f, 0.22f)
        m.addBeam(MatId.TIMBER_BARN, qx - 1.15f, py + 1.65f, qz, qx + 1.15f, py + 1.65f, qz, 0.065f, 0.065f, 6, 0.60f, 0.42f, 0.24f, capEnds = true)
        // Gleaming steel breastplate target mounted on left arm + swinging sandbag counterweight on right arm!
        m.addHeraldicShield(qx - 0.92f, py + 1.25f, qz + 0.12f, 0f, 0.16f, 0.32f, 0.66f)
        m.addBeam(MatId.CANVAS_COLOR, qx + 0.98f, py + 1.65f, qz, qx + 0.98f, py + 1.10f, qz, 0.018f, 0.018f, 4, 0.26f, 0.28f, 0.32f, CustomWorldMat.SMELTER_IRON)
        m.addSphere(MatId.WALL_CREAM, qx + 0.98f, py + 0.92f, qz, 0.22f, 0.28f, 0.22f, 4, 7, 0.76f, 0.68f, 0.52f)
        // 2. Open Timber Weapon & Shield Testing Rack (+14.8, +5.4) with 3 halberds & 2 cobalt shields
        val rx = 14.8f; val rz = 5.4f
        m.addBox(MatId.TIMBER_DARK, rx, py, rz - 1.15f, 0.28f, 2.05f, 0.24f, 0.38f, 0.24f, 0.14f, 0.7f)
        m.addBox(MatId.TIMBER_DARK, rx, py, rz + 1.15f, 0.28f, 2.05f, 0.24f, 0.38f, 0.24f, 0.14f, 0.7f)
        m.addBox(MatId.TIMBER_BARN, rx, py + 1.55f, rz, 0.18f, 0.14f, 2.48f, 0.60f, 0.41f, 0.23f, 0.7f)
        for (hz in floatArrayOf(rz - 0.72f, rz, rz + 0.72f)) {
            m.addCylinder(MatId.TIMBER_BARN, rx - 0.12f, py + 0.06f, hz, 0.028f, 0.026f, 2.48f, 5, 0.64f, 0.44f, 0.24f)
            m.addBox(MatId.CANVAS_COLOR, rx - 0.12f, py + 2.18f, hz, 0.04f, 0.42f, 0.24f, 0.84f, 0.88f, 0.94f, 0.8f, CustomWorldMat.SMELTER_IRON)
        }
        // 3. Pedal-Driven Water-Trough Sandstone Polishing Grindstone (+11.8, +8.4)
        val gx = 11.8f; val gz = 8.4f
        m.addBox(MatId.TIMBER_DARK, gx, py, gz, 0.96f, 0.44f, 0.56f, 0.38f, 0.25f, 0.15f, 0.7f)
        m.addBox(MatId.TIMBER_DARK, gx, py + 0.42f, gz - 0.23f, 0.96f, 0.26f, 0.10f, 0.38f, 0.25f, 0.15f, 0.7f)
        m.addBox(MatId.TIMBER_DARK, gx, py + 0.42f, gz + 0.23f, 0.96f, 0.26f, 0.10f, 0.38f, 0.25f, 0.15f, 0.7f)
        m.addBox(MatId.TIMBER_DARK, gx - 0.43f, py + 0.42f, gz, 0.10f, 0.26f, 0.56f, 0.38f, 0.25f, 0.15f, 0.7f)
        m.addBox(MatId.TIMBER_DARK, gx + 0.43f, py + 0.42f, gz, 0.10f, 0.26f, 0.56f, 0.38f, 0.25f, 0.15f, 0.7f)
        m.addWaterQuad(gx, py + 0.60f, gz, 0.38f, 0.20f)
        m.addBeam(MatId.STONE_LIGHT, gx, py + 0.78f, gz - 0.15f, gx, py + 0.78f, gz + 0.15f, 0.48f, 0.48f, 14, 0.86f, 0.80f, 0.66f, CustomWorldMat.VINEYARD_TUSCAN_STONE, capEnds = true)
        m.addBeam(MatId.CANVAS_COLOR, gx, py + 0.78f, gz - 0.34f, gx, py + 0.78f, gz + 0.40f, 0.04f, 0.04f, 6, 0.24f, 0.26f, 0.30f, CustomWorldMat.SMELTER_IRON, capEnds = true)
        // 4. Timber Swinging Crate-Loading Jib Crane (+15.4, +9.4) overlooking the delivery wagon!
        val crx = 15.4f; val crz = 9.4f
        m.addBox(MatId.STONE_LIGHT, crx, py - 0.10f, crz, 1.05f, 0.55f, 1.05f, 0.88f, 0.82f, 0.72f, 0.5f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
        m.addCylinder(MatId.TIMBER_DARK, crx, py + 0.42f, crz, 0.16f, 0.14f, 3.85f, 8, 0.38f, 0.25f, 0.15f)
        m.addBeam(MatId.TIMBER_DARK, crx, py + 4.10f, crz, crx - 2.45f, py + 4.65f, crz + 1.35f, 0.11f, 0.09f, 6, 0.42f, 0.28f, 0.17f, capEnds = true)
        m.addBeam(MatId.TIMBER_BARN, crx, py + 2.65f, crz, crx - 1.35f, py + 4.35f, crz + 0.75f, 0.09f, 0.08f, 5, 0.56f, 0.38f, 0.22f)
        m.addBeam(MatId.CANVAS_COLOR, crx - 2.18f, py + 4.58f, crz + 1.20f, crx - 2.18f, py + 2.35f, crz + 1.20f, 0.022f, 0.022f, 4, 0.24f, 0.26f, 0.30f, CustomWorldMat.SMELTER_IRON)
        m.addBox(MatId.TIMBER_BARN, crx - 2.18f, py + 1.75f, crz + 1.20f, 0.85f, 0.62f, 0.85f, 0.64f, 0.45f, 0.26f, 0.65f)

        // --- C. AUTHENTIC 4-WHEELED COBALT-AND-GOLD ARMOR DELIVERY WAGON (+10.8, +12.4) ---
        val deckW = m.addEuropeanCargoWagonChassis(10.8f, 12.4f, blanketR = 0.16f, blanketG = 0.32f, blanketB = 0.66f)
        m.addBox(MatId.TIMBER_BARN, 9.85f, deckW, 12.4f, 1.15f, 0.66f, 1.22f, 0.64f, 0.45f, 0.26f, 0.65f)
        m.addBox(MatId.CANVAS_COLOR, 9.85f, deckW + 0.32f, 12.4f, 1.19f, 0.08f, 1.26f, 0.24f, 0.26f, 0.30f, 0.8f, CustomWorldMat.SMELTER_IRON)
        m.addCylinder(MatId.CANVAS_COLOR, 11.05f, deckW, 12.12f, 0.22f, 0.26f, 0.56f, 8, 0.84f, 0.88f, 0.94f, CustomWorldMat.SMELTER_IRON)
        m.addCylinder(MatId.CANVAS_COLOR, 11.05f, deckW, 12.68f, 0.22f, 0.26f, 0.56f, 8, 0.95f, 0.79f, 0.28f, CustomWorldMat.PALACE_GOLD)
        m.addSphere(MatId.CANVAS_COLOR, 9.85f, deckW + 0.84f, 12.15f, 0.17f, 0.19f, 0.17f, 4, 7, 0.88f, 0.91f, 0.96f, CustomWorldMat.SMELTER_IRON)
        m.addSphere(MatId.CANVAS_COLOR, 9.85f, deckW + 0.84f, 12.65f, 0.17f, 0.19f, 0.17f, 4, 7, 0.96f, 0.80f, 0.28f, CustomWorldMat.PALACE_GOLD)

        // --- D. 4 LIVING ALPHA-CUTOUT EUROPEAN OAK & ENGLISH YEW TREES ---
        m.addLivingOakTree(-18.2f, -14.2f, scale = 0.96f, seed = 13)
        m.addLivingOakTree(18.0f, -14.0f, scale = 0.98f, seed = 27)
        m.addLivingYewTree(-18.2f, 14.2f, height = 6.2f, seed = 41)
        m.addLivingYewTree(18.1f, 14.0f, height = 6.0f, seed = 53)
    }
}
