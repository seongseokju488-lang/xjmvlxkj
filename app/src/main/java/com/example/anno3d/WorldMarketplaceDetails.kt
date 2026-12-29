package com.example.anno3d

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Companion detail builder for WorldMarketplaceBuilder:
 * - 10 Ultra-Detailed Themed Market Stalls with woven 12-stripe canvas awnings (MARKET_AWNING),
 *   custom 3D wrought-iron hanging guild signs, glowing under-awning lanterns, and sculpted 3D goods
 * - Ornate West Market Entrance Gate with wrought-iron scrollwork lattice & gilded crest
 * - 4-Wheeled Covered Merchant Delivery Wagon with ribbed canvas canopy & 12-spoke wheels
 * - Roofed Guild Master Weighing Pavilion, festive pennant+lantern garlands & perimeter shade oaks
 */
internal object WorldMarketplaceDetails {

    private const val TWO_PI = WorldMarketplaceBuilder.TWO_PI

    private enum class StallTheme {
        FRUIT, BAKERY, CHEESE, FISH,
        TEXTILES, FLORIST, SPICES, POTTERY,
        BUTCHER, COPPERWARE
    }

    fun buildTenThemedMarketStalls(m: WorldMarketplaceBuilder.MarketMeshBuilder) {
        // West Row (4 stalls at lx = -13.6, facing +X into the square, yaw = +PI/2)
        buildMarketStall(m, -13.6f, -6.8f, (PI * 0.5).toFloat(), StallTheme.FRUIT, 0.86f, 0.18f, 0.20f, 0.99f, 0.96f, 0.88f)
        buildMarketStall(m, -13.6f, -2.0f, (PI * 0.5).toFloat(), StallTheme.BAKERY, 0.94f, 0.68f, 0.16f, 0.99f, 0.96f, 0.88f)
        buildMarketStall(m, -13.6f, 5.2f, (PI * 0.5).toFloat(), StallTheme.CHEESE, 0.18f, 0.58f, 0.34f, 0.99f, 0.96f, 0.88f)
        buildMarketStall(m, -13.6f, 10.0f, (PI * 0.5).toFloat(), StallTheme.FISH, 0.16f, 0.42f, 0.78f, 0.98f, 0.98f, 0.99f)

        // East Row (4 stalls at lx = +13.6, facing -X into the square, yaw = -PI/2)
        buildMarketStall(m, 13.6f, -6.8f, (-PI * 0.5).toFloat(), StallTheme.TEXTILES, 0.60f, 0.14f, 0.34f, 0.98f, 0.82f, 0.28f)
        buildMarketStall(m, 13.6f, -2.0f, (-PI * 0.5).toFloat(), StallTheme.FLORIST, 0.88f, 0.34f, 0.52f, 0.99f, 0.96f, 0.92f)
        buildMarketStall(m, 13.6f, 5.2f, (-PI * 0.5).toFloat(), StallTheme.SPICES, 0.88f, 0.40f, 0.14f, 0.99f, 0.94f, 0.82f)
        buildMarketStall(m, 13.6f, 10.0f, (-PI * 0.5).toFloat(), StallTheme.POTTERY, 0.16f, 0.56f, 0.60f, 0.99f, 0.96f, 0.88f)

        // South Promenade Pair (2 stalls at lz = +13.2, facing -Z toward the fountain, yaw = PI)
        buildMarketStall(m, -5.8f, 13.2f, PI.toFloat(), StallTheme.BUTCHER, 0.80f, 0.16f, 0.18f, 0.99f, 0.97f, 0.94f)
        buildMarketStall(m, 5.8f, 13.2f, PI.toFloat(), StallTheme.COPPERWARE, 0.20f, 0.30f, 0.50f, 0.98f, 0.82f, 0.28f)
    }

    private fun buildMarketStall(
        m: WorldMarketplaceBuilder.MarketMeshBuilder,
        cx: Float, cz: Float,
        yaw: Float,
        theme: StallTheme,
        c1r: Float, c1g: Float, c1b: Float,
        c2r: Float, c2g: Float, c2b: Float
    ) {
        val y0 = m.gy(cx, cz) + 0.05f
        val cs = cos(yaw); val sn = sin(yaw)
        fun wx(lu: Float, lw: Float): Float = cx + lu * cs + lw * sn
        fun wz(lu: Float, lw: Float): Float = cz - lu * sn + lw * cs

        fun localBox(
            mat: MatId,
            u0: Float, yA: Float, w0: Float,
            u1: Float, yB: Float, w1: Float,
            r: Float, g: Float, b: Float,
            custom: CustomWorldMat = CustomWorldMat.NONE
        ) {
            val x00 = wx(u0, w0); val z00 = wz(u0, w0)
            val x10 = wx(u1, w0); val z10 = wz(u1, w0)
            val x11 = wx(u1, w1); val z11 = wz(u1, w1)
            val x01 = wx(u0, w1); val z01 = wz(u0, w1)
            m.addQuad(mat, x01, yA, z01, x11, yA, z11, x11, yB, z11, x01, yB, z01, 0f, 0f, 1.5f, 1f, r, g, b, custom)
            m.addQuad(mat, x10, yA, z10, x00, yA, z00, x00, yB, z00, x10, yB, z10, 0f, 0f, 1.5f, 1f, r * 0.90f, g * 0.90f, b * 0.90f, custom)
            m.addQuad(mat, x11, yA, z11, x10, yA, z10, x10, yB, z10, x11, yB, z11, 0f, 0f, 1f, 1f, r * 0.94f, g * 0.94f, b * 0.94f, custom)
            m.addQuad(mat, x00, yA, z00, x01, yA, z01, x01, yB, z01, x00, yB, z00, 0f, 0f, 1f, 1f, r * 0.88f, g * 0.88f, b * 0.88f, custom)
            m.addQuad(mat, x01, yB, z01, x11, yB, z11, x10, yB, z10, x00, yB, z00, 0f, 0f, 1.5f, 1f, r * 1.04f, g * 1.04f, b * 1.04f, custom)
        }

        m.addShadowBlob(cx, cz, 2.45f, 1.75f)

        // 4 Turned Oak Timber Corner Posts + Diagonal Knee Braces + Finials + Rafters
        val postUs = floatArrayOf(-1.80f, 1.80f)
        for (pu in postUs) {
            // Stone post foot pad + timber post
            m.addBox(MatId.STONE_LIGHT, wx(pu, -1.05f) - 0.11f, y0 - 0.06f, wz(pu, -1.05f) - 0.11f, wx(pu, -1.05f) + 0.11f, y0 + 0.10f, wz(pu, -1.05f) + 0.11f, 0.90f, 0.88f, 0.82f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            m.addBox(MatId.STONE_LIGHT, wx(pu, 0.92f) - 0.11f, y0 - 0.06f, wz(pu, 0.92f) - 0.11f, wx(pu, 0.92f) + 0.11f, y0 + 0.10f, wz(pu, 0.92f) + 0.11f, 0.90f, 0.88f, 0.82f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            m.addCylinder(MatId.TIMBER_DARK, wx(pu, -1.05f), y0 + 0.04f, wz(pu, -1.05f), 0.085f, 0.075f, 2.94f, 7, 0.86f, 0.76f, 0.64f)
            m.addCylinder(MatId.TIMBER_DARK, wx(pu, 0.92f), y0 + 0.04f, wz(pu, 0.92f), 0.082f, 0.072f, 2.44f, 7, 0.86f, 0.76f, 0.64f)
            // Carved brass/wooden post finial balls
            m.addSphere(MatId.CANVAS_COLOR, wx(pu, 0.92f), y0 + 2.52f, wz(pu, 0.92f), 0.085f, 0.095f, 0.085f, 3, 6, 0.96f, 0.80f, 0.28f, CustomWorldMat.PALACE_GOLD)
            // Angled roof rafter + diagonal timber knee brace
            m.addBeam(MatId.TIMBER_DARK, wx(pu, -1.28f), y0 + 2.90f, wz(pu, -1.28f), wx(pu, 1.46f), y0 + 2.26f, wz(pu, 1.46f), 0.055f, 0.050f, 5, 0.84f, 0.74f, 0.62f)
            val uIn = if (pu < 0f) pu + 0.42f else pu - 0.42f
            m.addBeam(MatId.TIMBER_DARK, wx(pu, 0.92f), y0 + 1.98f, wz(pu, 0.92f), wx(uIn, 0.92f), y0 + 2.40f, wz(uIn, 0.92f), 0.042f, 0.042f, 4, 0.82f, 0.72f, 0.60f)
        }
        // Horizontal wooden lintels & center ridge support
        m.addBeam(MatId.TIMBER_DARK, wx(-1.94f, -1.05f), y0 + 2.86f, wz(-1.94f, -1.05f), wx(1.94f, -1.05f), y0 + 2.86f, wz(1.94f, -1.05f), 0.060f, 0.060f, 5, 0.84f, 0.74f, 0.62f)
        m.addBeam(MatId.TIMBER_DARK, wx(-1.94f, 0.92f), y0 + 2.40f, wz(-1.94f, 0.92f), wx(1.94f, 0.92f), y0 + 2.40f, wz(1.94f, 0.92f), 0.056f, 0.056f, 5, 0.84f, 0.74f, 0.62f)
        // Warm glowing hanging under-awning glass lantern on left post!
        m.addPendantLantern(wx(-1.52f, 0.92f), y0 + 2.38f, wz(-1.52f, 0.92f), drop = 0.22f, scale = 0.78f)

        // Crafted Paneled Oak Counter + Woven Draped Cloth Apron + Slate Chalkboard Price Sign + Rear Storage Shelf
        localBox(MatId.TIMBER_BARN, -1.76f, y0, 0.14f, 1.76f, y0 + 0.92f, 0.94f, 0.90f, 0.80f, 0.66f)
        // Overhanging beveled oak counter tabletop
        localBox(MatId.TIMBER_BARN, -1.86f, y0 + 0.92f, 0.06f, 1.86f, y0 + 1.00f, 1.05f, 0.98f, 0.88f, 0.74f)
        // Woven pleated front fabric apron matching awning primary color (MARKET_AWNING!)
        localBox(MatId.CANVAS_COLOR, -1.64f, y0 + 0.14f, 0.92f, 1.64f, y0 + 0.88f, 0.99f, c1r * 0.95f, c1g * 0.95f, c1b * 0.95f, CustomWorldMat.MARKET_AWNING)
        // Gold horizontal trim border on apron + dark wooden chalkboard price plaque
        localBox(MatId.CANVAS_COLOR, -1.65f, y0 + 0.14f, 0.98f, 1.65f, y0 + 0.21f, 1.01f, 0.98f, 0.82f, 0.28f, CustomWorldMat.PALACE_GOLD)
        localBox(MatId.TIMBER_DARK, -0.52f, y0 + 0.34f, 0.98f, 0.52f, y0 + 0.78f, 1.03f, 0.86f, 0.74f, 0.58f)
        localBox(MatId.CANVAS_COLOR, -0.45f, y0 + 0.40f, 1.02f, 0.45f, y0 + 0.72f, 1.05f, 0.18f, 0.20f, 0.22f)
        // Rear 2-tier storage shelf behind merchant
        localBox(MatId.TIMBER_BARN, -1.70f, y0, -1.04f, 1.70f, y0 + 0.84f, -0.60f, 0.86f, 0.76f, 0.62f)
        localBox(MatId.TIMBER_BARN, -1.70f, y0 + 1.48f, -1.04f, 1.70f, y0 + 1.56f, -0.68f, 0.90f, 0.80f, 0.66f)

        // Photorealistic Woven 12-Stripe Gently-Draped Canvas Awning (CustomWorldMat.MARKET_AWNING!) + Scalloped Valance + Gilded Trim!
        val stripes = 12
        val uSpan = 4.00f
        val uStart = -uSpan * 0.5f
        val du = uSpan / stripes
        val wBack = -1.30f; val yBack = y0 + 2.98f
        val wMid = 0.08f; val yMid = y0 + 2.58f // subtle natural woven fabric sag!
        val wFront = 1.48f; val yFront = y0 + 2.28f
        for (s in 0 until stripes) {
            val ua = uStart + s * du
            val ub = ua + du
            val isAlt = (s % 2 == 1)
            val sr = if (isAlt) c2r else c1r
            val sg = if (isAlt) c2g else c1g
            val sb = if (isAlt) c2b else c1b
            // Rear sloping half
            m.addQuad(
                MatId.CANVAS_COLOR,
                wx(ua, wMid), yMid, wz(ua, wMid),
                wx(ub, wMid), yMid, wz(ub, wMid),
                wx(ub, wBack), yBack, wz(ub, wBack),
                wx(ua, wBack), yBack, wz(ua, wBack),
                0f, 0f, 0.8f, 1.4f, sr, sg, sb, CustomWorldMat.MARKET_AWNING, doubleSided = true
            )
            // Front sloping half
            m.addQuad(
                MatId.CANVAS_COLOR,
                wx(ua, wFront), yFront, wz(ua, wFront),
                wx(ub, wFront), yFront, wz(ub, wFront),
                wx(ub, wMid), yMid, wz(ub, wMid),
                wx(ua, wMid), yMid, wz(ua, wMid),
                0f, 0f, 0.8f, 1.4f, sr * 1.02f, sg * 1.02f, sb * 1.02f, CustomWorldMat.MARKET_AWNING, doubleSided = true
            )
            // Hanging front valance flap + rounded/pointed scallop tab
            m.addQuad(
                MatId.CANVAS_COLOR,
                wx(ua, wFront), yFront - 0.28f, wz(ua, wFront),
                wx(ub, wFront), yFront - 0.28f, wz(ub, wFront),
                wx(ub, wFront), yFront, wz(ub, wFront),
                wx(ua, wFront), yFront, wz(ua, wFront),
                0f, 0f, 0.8f, 0.4f, sr * 0.96f, sg * 0.96f, sb * 0.96f, CustomWorldMat.MARKET_AWNING, doubleSided = true
            )
            val um = (ua + ub) * 0.5f
            m.addTri(MatId.CANVAS_COLOR, wx(ua, wFront), yFront - 0.28f, wz(ua, wFront), wx(ub, wFront), yFront - 0.28f, wz(ub, wFront), wx(um, wFront), yFront - 0.42f, wz(um, wFront), 0f, 0f, 1f, 0f, 0.5f, 1f, sr * 0.92f, sg * 0.92f, sb * 0.92f, CustomWorldMat.MARKET_AWNING)
            // Tiny golden tassel bead at bottom of every scallop point!
            m.addSphere(MatId.CANVAS_COLOR, wx(um, wFront), yFront - 0.43f, wz(um, wFront), 0.028f, 0.032f, 0.028f, 2, 4, 0.98f, 0.82f, 0.28f, CustomWorldMat.PALACE_GOLD)
        }

        // Hanging Wrought-Iron Guild Trade Sign projecting from right front post!
        val signU = 1.80f; val signW = 1.24f; val signY = y0 + 2.18f
        m.addBeam(MatId.CANVAS_COLOR, wx(signU, 0.92f), signY + 0.14f, wz(signU, 0.92f), wx(signU, signW + 0.34f), signY + 0.14f, wz(signU, signW + 0.34f), 0.022f, 0.020f, 4, 0.18f, 0.20f, 0.24f)
        m.addBeam(MatId.CANVAS_COLOR, wx(signU, 0.92f), signY - 0.08f, wz(signU, 0.92f), wx(signU, signW + 0.16f), signY + 0.14f, wz(signU, signW + 0.16f), 0.016f, 0.016f, 4, 0.18f, 0.20f, 0.24f)
        // Dark-oak framed swinging guild sign medallion with trade-colored emblem!
        localBox(MatId.TIMBER_DARK, signU - 0.03f, signY - 0.28f, signW - 0.18f, signU + 0.03f, signY + 0.08f, signW + 0.22f, 0.78f, 0.66f, 0.52f)
        m.addSphere(MatId.CANVAS_COLOR, wx(signU, signW + 0.02f), signY - 0.10f, wz(signU, signW + 0.02f), 0.055f, 0.12f, 0.12f, 3, 6, 0.98f, 0.82f, 0.28f, CustomWorldMat.PALACE_GOLD)

        // =========================================================================
        // ULTRA-DETAILED SCULPTED 3D MARKET WARES FOR ALL 10 TRADES
        // =========================================================================
        val yTop = y0 + 1.00f
        when (theme) {
            StallTheme.FRUIT -> {
                // 4 tilted slatted orchard crates packed with apples (with leaves!), oranges, pears, grapes & striped melons
                val fruitCols = arrayOf(
                    floatArrayOf(0.88f, 0.16f, 0.16f), // ruby apples
                    floatArrayOf(0.99f, 0.52f, 0.10f), // Valencia oranges
                    floatArrayOf(0.54f, 0.18f, 0.64f), // purple vineyard grapes
                    floatArrayOf(0.28f, 0.68f, 0.24f)  // striped melons & green pears
                )
                for (i in 0 until 4) {
                    val bu = -1.26f + i * 0.84f
                    localBox(MatId.TIMBER_BARN, bu - 0.36f, yTop, 0.20f, bu + 0.36f, yTop + 0.20f, 0.96f, 0.92f, 0.80f, 0.64f)
                    val fc = fruitCols[i]
                    for (fi in 0 until 9) {
                        val fu = bu + (fi % 3 - 1) * 0.19f
                        val fw = 0.34f + (fi / 3) * 0.24f
                        val rad = if (i == 3) 0.135f else if (i == 2) 0.085f else 0.105f
                        val fy = yTop + 0.22f + ((fi + i) % 2) * 0.045f
                        m.addSphere(MatId.CANVAS_COLOR, wx(fu, fw), fy, wz(fu, fw), rad, rad * 0.92f, rad, 3, 6, fc[0], fc[1], fc[2])
                        if (fi == 4) {
                            // Crisp living orchard leaf spray crowning the fruit crate pyramid!
                            m.addLeafBoughCard(wx(fu + 0.04f, fw), fy + rad + 0.03f, wz(fu + 0.04f, fw), 0.16f, 0.12f, i * 0.8f, 0.45f, 0.28f, 0.62f, 0.22f, row = 0, col = i % 3)
                        }
                    }
                    // Pyramid crest fruit
                    m.addSphere(MatId.CANVAS_COLOR, wx(bu, 0.56f), yTop + 0.36f, wz(bu, 0.56f), 0.12f, 0.11f, 0.12f, 3, 6, fc[0], fc[1], fc[2])
                }
                // Two overflowing cobblestone orchard baskets in front of stall
                for (bi in floatArrayOf(-1.28f, 1.28f)) {
                    m.addCylinder(MatId.TIMBER_BARN, wx(bi, 1.34f), y0, wz(bi, 1.34f), 0.28f, 0.35f, 0.44f, 9, 0.88f, 0.74f, 0.54f)
                    val isRed = bi < 0f
                    m.addSphere(MatId.CANVAS_COLOR, wx(bi, 1.34f), y0 + 0.48f, wz(bi, 1.34f), 0.28f, 0.16f, 0.28f, 3, 7, if (isRed) 0.88f else 0.98f, if (isRed) 0.18f else 0.58f, if (isRed) 0.18f else 0.12f)
                }
            }
            StallTheme.BAKERY -> {
                // Tiered wooden pastry display rack + golden sourdough boules + braided loaves + baguettes + hanging pretzels + berry pies!
                localBox(MatId.TIMBER_BARN, -1.55f, yTop, 0.16f, 0.48f, yTop + 0.16f, 0.56f, 0.90f, 0.78f, 0.62f)
                for (i in 0 until 4) {
                    val bu = -1.26f + i * 0.52f
                    // Lower row rustic sourdough boules
                    m.addSphere(MatId.CANVAS_COLOR, wx(bu, 0.74f), yTop + 0.11f, wz(bu, 0.74f), 0.20f, 0.13f, 0.18f, 4, 7, 0.86f, 0.60f, 0.28f)
                    // Upper rack golden glazed brioche loaves
                    m.addSphere(MatId.CANVAS_COLOR, wx(bu, 0.36f), yTop + 0.26f, wz(bu, 0.36f), 0.18f, 0.12f, 0.14f, 4, 7, 0.94f, 0.72f, 0.32f)
                }
                // Woven baguette basket packed with 5 crusty baguettes on the right
                m.addCylinder(MatId.TIMBER_BARN, wx(1.08f, 0.58f), yTop, wz(1.08f, 0.58f), 0.26f, 0.32f, 0.34f, 8, 0.88f, 0.74f, 0.54f)
                for (b in 0 until 5) {
                    val ba = b * TWO_PI / 5f
                    m.addBeam(MatId.CANVAS_COLOR, wx(1.08f + cos(ba) * 0.10f, 0.58f + sin(ba) * 0.10f), yTop + 0.14f, wz(1.08f + cos(ba) * 0.10f, 0.58f + sin(ba) * 0.10f), wx(1.08f + cos(ba) * 0.22f, 0.58f + sin(ba) * 0.22f), yTop + 0.68f, wz(1.08f + cos(ba) * 0.22f, 0.58f + sin(ba) * 0.22f), 0.062f, 0.056f, 6, 0.92f, 0.68f, 0.32f, capEnds = true)
                }
                // 3 Sculpted Golden Hanging Pretzels suspended from the front lintel!
                for (pi in -1..1) {
                    val pu = pi * 0.68f
                    m.addBeam(MatId.CANVAS_COLOR, wx(pu, 0.92f), y0 + 2.38f, wz(pu, 0.92f), wx(pu, 0.92f), y0 + 2.08f, wz(pu, 0.92f), 0.014f, 0.014f, 4, 0.42f, 0.36f, 0.28f)
                    m.addSphere(MatId.CANVAS_COLOR, wx(pu - 0.08f, 0.92f), y0 + 1.98f, wz(pu - 0.08f, 0.92f), 0.08f, 0.09f, 0.03f, 3, 6, 0.84f, 0.54f, 0.22f)
                    m.addSphere(MatId.CANVAS_COLOR, wx(pu + 0.08f, 0.92f), y0 + 1.98f, wz(pu + 0.08f, 0.92f), 0.08f, 0.09f, 0.03f, 3, 6, 0.84f, 0.54f, 0.22f)
                }
                // Crimson berry tart & dusted white flour sack on cobblestones
                m.addCylinder(MatId.CANVAS_COLOR, wx(0.54f, 0.84f), yTop, wz(0.54f, 0.84f), 0.22f, 0.23f, 0.08f, 9, 0.90f, 0.68f, 0.36f)
                m.addCylinder(MatId.CANVAS_COLOR, wx(0.54f, 0.84f), yTop + 0.07f, wz(0.54f, 0.84f), 0.18f, 0.18f, 0.03f, 9, 0.80f, 0.16f, 0.24f)
                m.addSphere(MatId.CANVAS_COLOR, wx(1.34f, 1.34f), y0 + 0.34f, wz(1.34f, 1.34f), 0.32f, 0.42f, 0.28f, 4, 7, 0.96f, 0.93f, 0.84f, CustomWorldMat.MARKET_AWNING)
            }
            StallTheme.CHEESE -> {
                // Stacked wax-coated Gouda & crimson-rind Edam wheels + sliced golden cheese wedge on oak cutting board + twin tin milk churns!
                m.addCylinder(MatId.CANVAS_COLOR, wx(-1.18f, 0.54f), yTop, wz(-1.18f, 0.54f), 0.32f, 0.32f, 0.19f, 12, 0.96f, 0.78f, 0.20f)
                m.addCylinder(MatId.CANVAS_COLOR, wx(-1.18f, 0.54f), yTop + 0.19f, wz(-1.18f, 0.54f), 0.27f, 0.27f, 0.17f, 12, 0.98f, 0.84f, 0.26f)
                m.addCylinder(MatId.CANVAS_COLOR, wx(-1.18f, 0.54f), yTop + 0.36f, wz(-1.18f, 0.54f), 0.20f, 0.20f, 0.14f, 12, 0.99f, 0.90f, 0.42f)
                // Red-wax spherical Edam cheeses
                for (ei in 0 until 2) {
                    m.addSphere(MatId.CANVAS_COLOR, wx(-0.46f + ei * 0.32f, 0.52f + (ei % 2) * 0.14f), yTop + 0.16f, wz(-0.46f + ei * 0.32f, 0.52f + (ei % 2) * 0.14f), 0.17f, 0.15f, 0.17f, 4, 8, 0.88f, 0.18f, 0.16f)
                }
                // Oak cutting board with pale creamy cut cheese wedge!
                localBox(MatId.TIMBER_BARN, 0.04f, yTop, 0.34f, 0.72f, yTop + 0.05f, 0.90f, 0.90f, 0.78f, 0.60f)
                m.addCylinder(MatId.CANVAS_COLOR, wx(0.32f, 0.56f), yTop + 0.05f, wz(0.32f, 0.56f), 0.24f, 0.24f, 0.16f, 10, 0.98f, 0.86f, 0.38f)
                // Separated triangular cut cheese wedge in front
                m.addTri(MatId.CANVAS_COLOR, wx(0.40f, 0.86f), yTop + 0.16f, wz(0.40f, 0.86f), wx(0.66f, 0.82f), yTop + 0.16f, wz(0.66f, 0.82f), wx(0.50f, 0.66f), yTop + 0.16f, wz(0.50f, 0.66f), 0f, 0f, 1f, 0f, 0.5f, 1f, 0.99f, 0.92f, 0.54f)
                // Gleaming polished tin milk churns with lids & side handles
                for (mi in 0 until 2) {
                    val mu = 1.06f + mi * 0.44f
                    m.addCylinder(MatId.CANVAS_COLOR, wx(mu, 0.52f), yTop, wz(mu, 0.52f), 0.17f, 0.15f, 0.44f, 10, 0.82f, 0.86f, 0.90f)
                    m.addCylinder(MatId.CANVAS_COLOR, wx(mu, 0.52f), yTop + 0.44f, wz(mu, 0.52f), 0.15f, 0.09f, 0.13f, 10, 0.86f, 0.90f, 0.94f)
                    m.addSphere(MatId.CANVAS_COLOR, wx(mu, 0.52f), yTop + 0.59f, wz(mu, 0.52f), 0.09f, 0.04f, 0.09f, 3, 6, 0.90f, 0.93f, 0.96f)
                }
            }
            StallTheme.FISH -> {
                // Wooden ice trough packed with sparkling crushed ice mounds + silver mackerel, coral salmon with tail fins & crimson lobsters!
                localBox(MatId.TIMBER_BARN, -1.54f, yTop, 0.20f, 1.54f, yTop + 0.18f, 0.96f, 0.86f, 0.78f, 0.68f)
                localBox(MatId.CANVAS_COLOR, -1.46f, yTop + 0.15f, 0.26f, 1.46f, yTop + 0.22f, 0.90f, 0.86f, 0.95f, 1.00f)
                for (fi in 0 until 8) {
                    val fu = -1.24f + fi * 0.35f
                    val isSalmon = (fi % 3 == 1)
                    val isLobster = (fi == 6 || fi == 7)
                    if (isLobster) {
                        m.addBeam(MatId.CANVAS_COLOR, wx(fu, 0.38f), yTop + 0.26f, wz(fu, 0.38f), wx(fu + 0.04f, 0.78f), yTop + 0.25f, wz(fu + 0.04f, 0.78f), 0.068f, 0.042f, 6, 0.88f, 0.20f, 0.14f, capEnds = true)
                        m.addSphere(MatId.CANVAS_COLOR, wx(fu - 0.06f, 0.34f), yTop + 0.27f, wz(fu - 0.06f, 0.34f), 0.045f, 0.032f, 0.06f, 2, 5, 0.90f, 0.22f, 0.14f)
                        m.addSphere(MatId.CANVAS_COLOR, wx(fu + 0.06f, 0.34f), yTop + 0.27f, wz(fu + 0.06f, 0.34f), 0.045f, 0.032f, 0.06f, 2, 5, 0.90f, 0.22f, 0.14f)
                    } else {
                        val fr = if (isSalmon) 0.90f else 0.56f
                        val fg = if (isSalmon) 0.50f else 0.70f
                        val fb = if (isSalmon) 0.44f else 0.86f
                        m.addBeam(MatId.CANVAS_COLOR, wx(fu, 0.32f), yTop + 0.26f, wz(fu, 0.32f), wx(fu + 0.05f, 0.82f), yTop + 0.24f, wz(fu + 0.05f, 0.82f), 0.068f, 0.028f, 6, fr, fg, fb, capEnds = true)
                        // Sculpted flared tail fin
                        m.addTri(MatId.CANVAS_COLOR, wx(fu + 0.05f, 0.80f), yTop + 0.25f, wz(fu + 0.05f, 0.80f), wx(fu - 0.03f, 0.92f), yTop + 0.27f, wz(fu - 0.03f, 0.92f), wx(fu + 0.12f, 0.92f), yTop + 0.27f, wz(fu + 0.12f, 0.92f), 0f, 0f, 1f, 0f, 0.5f, 1f, fr * 0.9f, fg * 0.9f, fb * 0.9f)
                    }
                }
                m.addBarrel(wx(-1.35f, 1.38f), y0, wz(-1.35f, 1.38f), 0.30f, 0.78f)
            }
            StallTheme.TEXTILES -> {
                // Upright & horizontal rolled silk bolts + cascading draped fabric swatches over counter + rear embroidered guild tapestry!
                val boltCols = arrayOf(
                    floatArrayOf(0.86f, 0.16f, 0.24f),
                    floatArrayOf(0.16f, 0.38f, 0.82f),
                    floatArrayOf(0.16f, 0.64f, 0.36f),
                    floatArrayOf(0.96f, 0.76f, 0.18f),
                    floatArrayOf(0.64f, 0.22f, 0.72f)
                )
                for (bi in boltCols.indices) {
                    val bu = -1.24f + bi * 0.62f
                    val bc = boltCols[bi]
                    // Upright tall woven silk bolt
                    m.addCylinder(MatId.CANVAS_COLOR, wx(bu, 0.46f), yTop, wz(bu, 0.46f), 0.14f, 0.14f, 0.78f, 9, bc[0], bc[1], bc[2], CustomWorldMat.MARKET_AWNING)
                    // Horizontal rolled bolt in front
                    m.addBeam(MatId.CANVAS_COLOR, wx(bu - 0.23f, 0.82f), yTop + 0.11f, wz(bu - 0.23f, 0.82f), wx(bu + 0.23f, 0.82f), yTop + 0.11f, wz(bu + 0.23f, 0.82f), 0.105f, 0.105f, 8, bc[0] * 0.96f, bc[1] * 0.96f, bc[2] * 0.96f, CustomWorldMat.MARKET_AWNING, capEnds = true)
                    // Cascading silk swatch draped over the front counter edge!
                    if (bi % 2 == 0) {
                        m.addQuad(
                            MatId.CANVAS_COLOR,
                            wx(bu - 0.18f, 1.07f), yTop - 0.48f, wz(bu - 0.18f, 1.07f),
                            wx(bu + 0.18f, 1.07f), yTop - 0.48f, wz(bu + 0.18f, 1.07f),
                            wx(bu + 0.18f, 1.05f), yTop + 0.01f, wz(bu + 0.18f, 1.05f),
                            wx(bu - 0.18f, 1.05f), yTop + 0.01f, wz(bu - 0.18f, 1.05f),
                            0f, 0f, 0.6f, 1f, bc[0], bc[1], bc[2], CustomWorldMat.MARKET_AWNING, doubleSided = true
                        )
                    }
                }
                // Rear hanging gold-bordered velvet tapestry banner!
                m.addQuad(MatId.CANVAS_COLOR, wx(-1.10f, -1.00f), y0 + 1.05f, wz(-1.10f, -1.00f), wx(1.10f, -1.00f), y0 + 1.05f, wz(1.10f, -1.00f), wx(1.10f, -1.00f), y0 + 2.65f, wz(1.10f, -1.00f), wx(-1.10f, -1.00f), y0 + 2.65f, wz(-1.10f, -1.00f), 0f, 0f, 2f, 2f, 0.54f, 0.14f, 0.30f, CustomWorldMat.MARKET_AWNING, doubleSided = true)
            }
            StallTheme.FLORIST -> {
                // Multi-tiered botanical display packed with layered 3D roses, dark-centered sunflowers, lavender spikes, lilies & peonies!
                localBox(MatId.TIMBER_BARN, -1.56f, yTop, 0.16f, 1.56f, yTop + 0.24f, 0.54f, 0.90f, 0.78f, 0.62f)
                val flCols = arrayOf(
                    floatArrayOf(0.94f, 0.16f, 0.24f), // crimson roses
                    floatArrayOf(0.99f, 0.80f, 0.12f), // golden sunflowers
                    floatArrayOf(0.60f, 0.34f, 0.90f), // purple lavender
                    floatArrayOf(0.99f, 0.97f, 0.93f), // ivory lilies
                    floatArrayOf(0.98f, 0.44f, 0.66f)  // pink peonies
                )
                for (i in flCols.indices) {
                    val fu = -1.28f + i * 0.64f
                    val fc = flCols[i]
                    // Upper & lower flower pots per species
                    for (tier in 0..1) {
                        val fw = if (tier == 0) 0.34f else 0.76f
                        val baseH = if (tier == 0) yTop + 0.24f else yTop
                        m.addCylinder(MatId.ROOF_TERRACOTTA, wx(fu, fw), baseH, wz(fu, fw), 0.15f, 0.21f, 0.28f, 8, 0.92f, 0.58f, 0.38f)
                        // Crossed living alpha-cutout leaf sprays cradling each flower bouquet (zero clay blobs!)
                        m.addLeafBoughCard(wx(fu, fw), baseH + 0.36f, wz(fu, fw), 0.38f, 0.28f, i * 0.7f, 0.26f, 0.28f, 0.62f, 0.24f, row = 0, col = (i + tier) % 3)
                        m.addLeafBoughCard(wx(fu, fw), baseH + 0.36f, wz(fu, fw), 0.38f, 0.28f, i * 0.7f + 1.57f, 0.26f, 0.26f, 0.58f, 0.22f, row = 0, col = (i + tier + 1) % 3)
                        // 5 distinct sculpted individual blossom buds per bouquet!
                        for (bi in 0 until 5) {
                            val ba = bi * TWO_PI / 5f
                            val rad = if (bi == 0) 0f else 0.13f
                            val by = if (bi == 0) baseH + 0.54f else baseH + 0.46f
                            m.addSphere(MatId.CANVAS_COLOR, wx(fu + cos(ba) * rad, fw + sin(ba) * rad), by, wz(fu + cos(ba) * rad, fw + sin(ba) * rad), 0.090f, 0.082f, 0.090f, 3, 5, fc[0], fc[1], fc[2])
                        }
                    }
                }
                // Twin front copper flower buckets on the cobblestones with living leaf cards & clustered blooms
                for (bi in floatArrayOf(-1.22f, 1.22f)) {
                    m.addCylinder(MatId.CANVAS_COLOR, wx(bi, 1.34f), y0, wz(bi, 1.34f), 0.22f, 0.28f, 0.46f, 9, 0.88f, 0.52f, 0.28f)
                    for (li in 0 until 3) {
                        val la = li * TWO_PI / 3f
                        m.addLeafBoughCard(wx(bi, 1.34f), y0 + 0.54f, wz(bi, 1.34f), 0.48f, 0.34f, la, 0.32f, 0.28f, 0.62f, 0.24f, row = 0, col = li % 3)
                    }
                    for (fi in 0 until 5) {
                        val fa = fi * TWO_PI / 5f
                        val fr = if (fi == 0) 0f else 0.15f
                        m.addSphere(MatId.CANVAS_COLOR, wx(bi + cos(fa) * fr, 1.34f + sin(fa) * fr), y0 + if (fi == 0) 0.72f else 0.64f, wz(bi + cos(fa) * fr, 1.34f + sin(fa) * fr), 0.105f, 0.095f, 0.105f, 3, 6, if (bi < 0f) 0.99f else 0.94f, if (bi < 0f) 0.78f else 0.18f, if (bi < 0f) 0.14f else 0.26f)
                    }
                }
            }
            StallTheme.SPICES -> {
                // Woven burlap sacks with rolled collars & tall conical spice pyramids + brass scoops + rear glass apothecary jars + brass hanging scale!
                val spiceCols = arrayOf(
                    floatArrayOf(0.99f, 0.78f, 0.10f), // saffron
                    floatArrayOf(0.88f, 0.20f, 0.12f), // paprika
                    floatArrayOf(0.94f, 0.52f, 0.12f), // turmeric
                    floatArrayOf(0.40f, 0.24f, 0.14f), // roasted coffee
                    floatArrayOf(0.30f, 0.60f, 0.22f)  // cardamom
                )
                for (i in spiceCols.indices) {
                    val su = -1.26f + i * 0.63f
                    val sc = spiceCols[i]
                    m.addCylinder(MatId.CANVAS_COLOR, wx(su, 0.58f), yTop, wz(su, 0.58f), 0.24f, 0.27f, 0.28f, 9, 0.84f, 0.74f, 0.54f, CustomWorldMat.MARKET_AWNING)
                    m.addHollowOctagonWall(MatId.CANVAS_COLOR, wx(su, 0.58f), yTop + 0.24f, wz(su, 0.58f), 0.29f, 0.22f, 0.07f, 9, 0.88f, 0.78f, 0.58f, CustomWorldMat.MARKET_AWNING)
                    m.addCylinder(MatId.CANVAS_COLOR, wx(su, 0.58f), yTop + 0.27f, wz(su, 0.58f), 0.23f, 0.03f, 0.28f, 9, sc[0], sc[1], sc[2])
                    // Gleaming brass spice scoop tucked into mound!
                    m.addBeam(MatId.CANVAS_COLOR, wx(su + 0.04f, 0.58f), yTop + 0.42f, wz(su + 0.04f, 0.58f), wx(su + 0.18f, 0.72f), yTop + 0.58f, wz(su + 0.18f, 0.72f), 0.018f, 0.014f, 4, 0.98f, 0.82f, 0.28f, CustomWorldMat.PALACE_GOLD)
                    // Colorful spice apothecary jar on rear shelf!
                    m.addCylinder(MatId.CANVAS_COLOR, wx(su, -0.84f), y0 + 1.56f, wz(su, -0.84f), 0.11f, 0.11f, 0.28f, 7, sc[0], sc[1], sc[2])
                    m.addCylinder(MatId.TIMBER_DARK, wx(su, -0.84f), y0 + 1.84f, wz(su, -0.84f), 0.08f, 0.08f, 0.06f, 6, 0.78f, 0.64f, 0.46f)
                }
                // Ornate hanging gilded brass balance scale from front awning lintel!
                m.addBeam(MatId.CANVAS_COLOR, wx(0f, 0.92f), y0 + 2.40f, wz(0f, 0.92f), wx(0f, 0.92f), y0 + 1.86f, wz(0f, 0.92f), 0.020f, 0.020f, 4, 0.98f, 0.82f, 0.28f, CustomWorldMat.PALACE_GOLD)
                m.addBeam(MatId.CANVAS_COLOR, wx(-0.36f, 0.92f), y0 + 1.86f, wz(-0.36f, 0.92f), wx(0.36f, 0.92f), y0 + 1.86f, wz(0.36f, 0.92f), 0.024f, 0.024f, 4, 0.98f, 0.82f, 0.28f, CustomWorldMat.PALACE_GOLD)
                for (ps in floatArrayOf(-0.34f, 0.34f)) {
                    m.addBeam(MatId.CANVAS_COLOR, wx(ps, 0.92f), y0 + 1.86f, wz(ps, 0.92f), wx(ps - 0.10f, 0.92f), y0 + 1.56f, wz(ps - 0.10f, 0.92f), 0.010f, 0.010f, 3, 0.96f, 0.80f, 0.28f, CustomWorldMat.PALACE_GOLD)
                    m.addBeam(MatId.CANVAS_COLOR, wx(ps, 0.92f), y0 + 1.86f, wz(ps, 0.92f), wx(ps + 0.10f, 0.92f), y0 + 1.56f, wz(ps + 0.10f, 0.92f), 0.010f, 0.010f, 3, 0.96f, 0.80f, 0.28f, CustomWorldMat.PALACE_GOLD)
                    m.addCylinder(MatId.CANVAS_COLOR, wx(ps, 0.92f), y0 + 1.52f, wz(ps, 0.92f), 0.14f, 0.17f, 0.05f, 8, 0.98f, 0.82f, 0.28f, CustomWorldMat.PALACE_GOLD)
                }
            }
            StallTheme.POTTERY -> {
                // Twin-handled cobalt amphorae, glazed terracotta pitchers, nested bowls & upright majolica plates on rear shelf!
                val potCols = arrayOf(
                    floatArrayOf(0.88f, 0.46f, 0.26f),
                    floatArrayOf(0.20f, 0.46f, 0.84f),
                    floatArrayOf(0.94f, 0.88f, 0.74f),
                    floatArrayOf(0.20f, 0.64f, 0.58f),
                    floatArrayOf(0.86f, 0.42f, 0.26f)
                )
                for (i in potCols.indices) {
                    val pu = -1.26f + i * 0.63f
                    val pc = potCols[i]
                    m.addCylinder(MatId.CANVAS_COLOR, wx(pu, 0.56f), yTop, wz(pu, 0.56f), 0.14f, 0.23f, 0.26f, 10, pc[0], pc[1], pc[2], capTop = false)
                    m.addCylinder(MatId.CANVAS_COLOR, wx(pu, 0.56f), yTop + 0.26f, wz(pu, 0.56f), 0.23f, 0.10f, 0.22f, 10, pc[0] * 1.05f, pc[1] * 1.05f, pc[2] * 1.05f, capTop = false)
                    m.addCylinder(MatId.CANVAS_COLOR, wx(pu, 0.56f), yTop + 0.48f, wz(pu, 0.56f), 0.10f, 0.15f, 0.12f, 10, pc[0], pc[1], pc[2], capTop = true)
                    // Curved amphora handles
                    for (hs in floatArrayOf(-1f, 1f)) {
                        m.addBeam(MatId.CANVAS_COLOR, wx(pu + hs * 0.12f, 0.56f), yTop + 0.48f, wz(pu + hs * 0.12f, 0.56f), wx(pu + hs * 0.25f, 0.56f), yTop + 0.34f, wz(pu + hs * 0.25f, 0.56f), 0.022f, 0.022f, 4, pc[0], pc[1], pc[2])
                    }
                    // Painted upright decorative majolica plate on rear shelf!
                    m.addSphere(MatId.CANVAS_COLOR, wx(pu, -0.82f), y0 + 1.78f, wz(pu, -0.82f), 0.22f, 0.22f, 0.04f, 3, 8, pc[0], pc[1], pc[2])
                }
                // Tall sculpted terracotta floor amphora on cobblestones
                m.addCylinder(MatId.ROOF_TERRACOTTA, wx(1.26f, 1.34f), y0, wz(1.26f, 1.34f), 0.20f, 0.32f, 0.50f, 10, 0.88f, 0.50f, 0.32f, capTop = false)
                m.addCylinder(MatId.ROOF_TERRACOTTA, wx(1.26f, 1.34f), y0 + 0.50f, wz(1.26f, 1.34f), 0.32f, 0.13f, 0.34f, 10, 0.90f, 0.52f, 0.34f, capTop = true)
            }
            StallTheme.BUTCHER -> {
                // Heavy oak butcher block + forged steel cleaver + 5 hanging smoked hams & linked sausages on wrought-iron crossbar!
                localBox(MatId.TIMBER_BARN, -1.42f, yTop, 0.28f, -0.44f, yTop + 0.24f, 0.90f, 0.96f, 0.88f, 0.74f)
                // Steel butcher cleaver blade & oak handle resting upright in block
                localBox(MatId.CANVAS_COLOR, -0.96f, yTop + 0.22f, 0.54f, -0.92f, yTop + 0.42f, 0.78f, 0.80f, 0.84f, 0.88f)
                m.addBeam(MatId.TIMBER_DARK, wx(-0.94f, 0.54f), yTop + 0.36f, wz(-0.94f, 0.54f), wx(-0.94f, 0.36f), yTop + 0.44f, wz(-0.94f, 0.36f), 0.032f, 0.030f, 5, 0.62f, 0.42f, 0.28f, capEnds = true)
                // Parchment-wrapped roasts on right side of counter
                for (ri in 0 until 2) {
                    val ru = 0.24f + ri * 0.74f
                    localBox(MatId.CANVAS_COLOR, ru - 0.30f, yTop, 0.34f, ru + 0.30f, yTop + 0.03f, 0.86f, 0.97f, 0.94f, 0.86f)
                    m.addSphere(MatId.CANVAS_COLOR, wx(ru, 0.60f), yTop + 0.12f, wz(ru, 0.60f), 0.22f, 0.11f, 0.16f, 4, 7, 0.74f, 0.28f, 0.22f)
                }
                // Hanging smoked hams & curved sausage links from overhead iron bar
                for (hi in 0 until 5) {
                    val hu = -1.16f + hi * 0.58f
                    m.addBeam(MatId.CANVAS_COLOR, wx(hu, 0.92f), y0 + 2.40f, wz(hu, 0.92f), wx(hu, 0.92f), y0 + 2.02f, wz(hu, 0.92f), 0.018f, 0.018f, 4, 0.22f, 0.24f, 0.28f)
                    if (hi % 2 == 0) {
                        m.addSphere(MatId.CANVAS_COLOR, wx(hu, 0.92f), y0 + 1.86f, wz(hu, 0.92f), 0.15f, 0.25f, 0.13f, 4, 7, 0.68f, 0.26f, 0.18f)
                    } else {
                        for (si in 0 until 3) {
                            m.addSphere(MatId.CANVAS_COLOR, wx(hu, 0.92f), y0 + 1.98f - si * 0.14f, wz(hu, 0.92f), 0.068f, 0.088f, 0.068f, 3, 6, 0.76f, 0.30f, 0.20f)
                        }
                    }
                }
                m.addBarrel(wx(1.36f, 1.38f), y0, wz(1.36f, 1.38f), 0.30f, 0.78f)
            }
            StallTheme.COPPERWARE -> {
                // Gleaming hammered copper kettles with spouts & handles, brass samovars & hanging nested copper frying pans!
                for (i in 0 until 4) {
                    val cu = -1.24f + i * 0.82f
                    val isBrass = (i % 2 == 1)
                    val cr = if (isBrass) 0.98f else 0.90f
                    val cg = if (isBrass) 0.82f else 0.48f
                    val cb = if (isBrass) 0.28f else 0.24f
                    val cust = if (isBrass) CustomWorldMat.PALACE_GOLD else CustomWorldMat.NONE
                    m.addSphere(MatId.CANVAS_COLOR, wx(cu, 0.56f), yTop + 0.22f, wz(cu, 0.56f), 0.24f, 0.21f, 0.24f, 4, 9, cr, cg, cb, cust)
                    m.addCylinder(MatId.CANVAS_COLOR, wx(cu, 0.56f), yTop + 0.38f, wz(cu, 0.56f), 0.14f, 0.17f, 0.13f, 8, cr, cg, cb, cust)
                    // Curved pouring spout & arched kettle handle
                    m.addBeam(MatId.CANVAS_COLOR, wx(cu + 0.20f, 0.56f), yTop + 0.22f, wz(cu + 0.20f, 0.56f), wx(cu + 0.34f, 0.56f), yTop + 0.38f, wz(cu + 0.34f, 0.56f), 0.038f, 0.024f, 5, cr, cg, cb, cust)
                    m.addBeam(MatId.CANVAS_COLOR, wx(cu - 0.16f, 0.56f), yTop + 0.44f, wz(cu - 0.16f, 0.56f), wx(cu + 0.16f, 0.56f), yTop + 0.58f, wz(cu + 0.16f, 0.56f), 0.020f, 0.020f, 4, 0.20f, 0.22f, 0.26f)
                }
                // 3 Gleaming copper frying pans hanging from the top lintel!
                for (pi in -1..1) {
                    val pu = pi * 0.72f
                    m.addBeam(MatId.CANVAS_COLOR, wx(pu, 0.92f), y0 + 2.40f, wz(pu, 0.92f), wx(pu, 0.92f), y0 + 2.02f, wz(pu, 0.92f), 0.020f, 0.020f, 4, 0.20f, 0.22f, 0.26f)
                    m.addSphere(MatId.CANVAS_COLOR, wx(pu, 0.92f), y0 + 1.88f, wz(pu, 0.92f), 0.18f, 0.18f, 0.045f, 3, 8, 0.90f, 0.48f, 0.24f)
                }
                // Central hanging glowing brass lantern under stall awning
                m.addPendantLantern(wx(0f, 0.92f), y0 + 2.38f, wz(0f, 0.92f), drop = 0.20f, scale = 0.95f)
            }
        }
    }

    fun buildMarketPropsAndAtmosphere(m: WorldMarketplaceBuilder.MarketMeshBuilder) {
        // 1. Ornate West Market Entrance Gate Archway at lx = -20.3, lz = 0.0!
        val gx = -20.3f
        val gy0 = m.gy(gx, 0f)
        for (sign in floatArrayOf(-1f, 1f)) {
            val pz = sign * 2.95f
            // Fluted limestone gate piers with Attic bases, moulded capitals & hexagonal pier lanterns
            m.addBox(MatId.STONE_LIGHT, gx - 0.58f, gy0 - 0.16f, pz - 0.58f, gx + 0.58f, gy0 + 0.56f, pz + 0.58f, 0.92f, 0.90f, 0.84f, 0.4f, CustomWorldMat.PALACE_LIMESTONE)
            m.addBox(MatId.STONE_LIGHT, gx - 0.46f, gy0 + 0.56f, pz - 0.46f, gx + 0.46f, gy0 + 3.72f, pz + 0.46f, 0.96f, 0.94f, 0.88f, 0.4f, CustomWorldMat.PALACE_LIMESTONE)
            m.addBox(MatId.STONE_LIGHT, gx - 0.60f, gy0 + 3.72f, pz - 0.60f, gx + 0.60f, gy0 + 4.00f, pz + 0.60f, 1.00f, 0.97f, 0.91f, 0.4f, CustomWorldMat.PALACE_LIMESTONE)
            // Glowing wrought-iron pier top lantern
            m.addCylinder(MatId.CANVAS_COLOR, gx, gy0 + 4.00f, pz, 0.16f, 0.22f, 0.42f, 6, 1.00f, 0.88f, 0.46f)
            m.addCylinder(MatId.CANVAS_COLOR, gx, gy0 + 4.42f, pz, 0.26f, 0.03f, 0.26f, 6, 0.18f, 0.20f, 0.24f)
            m.addSphere(MatId.CANVAS_COLOR, gx, gy0 + 4.70f, pz, 0.06f, 0.07f, 0.06f, 3, 6, 0.98f, 0.82f, 0.28f, CustomWorldMat.PALACE_GOLD)
            // Hanging crimson-and-gold welcome banner on pier inner face!
            val bz = pz - sign * 0.48f
            m.addQuad(MatId.CANVAS_COLOR, gx - 0.22f, gy0 + 1.85f, bz, gx + 0.22f, gy0 + 1.85f, bz, gx + 0.22f, gy0 + 3.25f, bz, gx - 0.22f, gy0 + 3.25f, bz, 0f, 0f, 1f, 2f, 0.78f, 0.18f, 0.22f, CustomWorldMat.MARKET_AWNING, doubleSided = true)
        }
        // Double-Arch Wrought-Iron Scrollwork Lattice spanning between West Gate piers!
        val archSegs = 14
        for (i in 0 until archSegs) {
            val a0 = PI.toFloat() * i / archSegs
            val a1 = PI.toFloat() * (i + 1) / archSegs
            val z0 = -cos(a0) * 2.95f; val yA0 = gy0 + 3.84f + sin(a0) * 1.50f
            val z1 = -cos(a1) * 2.95f; val yA1 = gy0 + 3.84f + sin(a1) * 1.50f
            m.addBeam(MatId.CANVAS_COLOR, gx, yA0, z0, gx, yA1, z1, 0.088f, 0.088f, 6, 0.18f, 0.20f, 0.24f)
            m.addBeam(MatId.CANVAS_COLOR, gx, yA0 + 0.42f, z0, gx, yA1 + 0.42f, z1, 0.056f, 0.056f, 5, 0.18f, 0.20f, 0.24f)
            // Radial wrought-iron scrollwork struts + gilded filigree beads between the twin arch ribs!
            m.addBeam(MatId.CANVAS_COLOR, gx, yA0, z0, gx, yA0 + 0.42f, z0, 0.028f, 0.028f, 4, 0.20f, 0.22f, 0.26f)
            if (i % 2 == 1) {
                val zm = (z0 + z1) * 0.5f; val ym = (yA0 + yA1) * 0.5f + 0.21f
                m.addSphere(MatId.CANVAS_COLOR, gx, ym, zm, 0.065f, 0.065f, 0.065f, 3, 5, 0.98f, 0.82f, 0.28f, CustomWorldMat.PALACE_GOLD)
            }
        }
        // Central Heraldic Market Guild Shield Crest + Gilded Crown at Arch Apex!
        m.addSphere(MatId.CANVAS_COLOR, gx, gy0 + 5.60f, 0f, 0.16f, 0.54f, 0.76f, 4, 10, 0.98f, 0.82f, 0.28f, CustomWorldMat.PALACE_GOLD)
        m.addSphere(MatId.CANVAS_COLOR, gx, gy0 + 5.60f, 0f, 0.20f, 0.36f, 0.52f, 4, 8, 0.16f, 0.26f, 0.46f)
        m.addPendantLantern(gx, gy0 + 5.34f, 0f, drop = 0.24f, scale = 1.10f)

        // 2. Ultra-Detailed 4-Wheeled Covered Merchant Delivery Wagon in the East Unloading Bay (lx = +14.8, lz = +1.7)
        val wx = 14.8f; val wz = 1.7f
        val wy0 = m.gy(wx, wz) + 0.05f
        m.addShadowBlob(wx, wz, 2.35f, 1.45f)
        // 4 12-Spoke Iron-Rimmed Oak Wheels
        m.addSpokedWheel(wx - 0.98f, wy0 + 0.64f, wz - 1.18f, 0.64f, 0.11f, 12)
        m.addSpokedWheel(wx + 0.98f, wy0 + 0.64f, wz - 1.18f, 0.64f, 0.11f, 12)
        m.addSpokedWheel(wx - 0.98f, wy0 + 0.56f, wz + 1.18f, 0.56f, 0.10f, 12)
        m.addSpokedWheel(wx + 0.98f, wy0 + 0.56f, wz + 1.18f, 0.56f, 0.10f, 12)
        // Axles, chassis bed, slatted timber sides & elevated driver bench with brass carriage lantern!
        m.addBeam(MatId.TIMBER_DARK, wx - 1.08f, wy0 + 0.64f, wz - 1.18f, wx + 1.08f, wy0 + 0.64f, wz - 1.18f, 0.078f, 0.078f, 6, 0.84f, 0.74f, 0.62f)
        m.addBeam(MatId.TIMBER_DARK, wx - 1.08f, wy0 + 0.56f, wz + 1.18f, wx + 1.08f, wy0 + 0.56f, wz + 1.18f, 0.072f, 0.072f, 6, 0.84f, 0.74f, 0.62f)
        m.addBox(MatId.TIMBER_BARN, wx - 0.88f, wy0 + 0.74f, wz - 1.70f, wx + 0.88f, wy0 + 0.88f, wz + 1.70f, 0.92f, 0.80f, 0.64f)
        m.addBox(MatId.TIMBER_BARN, wx - 0.90f, wy0 + 0.88f, wz - 1.70f, wx - 0.82f, wy0 + 1.54f, wz + 1.70f, 0.88f, 0.76f, 0.60f)
        m.addBox(MatId.TIMBER_BARN, wx + 0.82f, wy0 + 0.88f, wz - 1.70f, wx + 0.90f, wy0 + 1.54f, wz + 1.70f, 0.88f, 0.76f, 0.60f)
        m.addBox(MatId.TIMBER_BARN, wx - 0.88f, wy0 + 0.88f, wz - 1.70f, wx + 0.88f, wy0 + 1.54f, wz - 1.62f, 0.86f, 0.74f, 0.58f)
        // Driver bench + brass carriage lantern
        m.addBox(MatId.TIMBER_DARK, wx - 0.84f, wy0 + 1.44f, wz + 1.24f, wx + 0.84f, wy0 + 1.56f, wz + 1.66f, 0.76f, 0.62f, 0.48f)
        m.addCylinder(MatId.CANVAS_COLOR, wx - 0.96f, wy0 + 1.62f, wz + 1.52f, 0.07f, 0.09f, 0.20f, 6, 1.00f, 0.88f, 0.46f)
        // Curved Ribbed Woven-Canvas Canopy arching gracefully over rear half of the wagon!
        val hoopSegs = 8
        val zCan0 = wz - 1.66f; val zCan1 = wz + 0.24f
        for (hi in 0 until hoopSegs) {
            val a0 = PI.toFloat() * hi / hoopSegs
            val a1 = PI.toFloat() * (hi + 1) / hoopSegs
            val x0 = wx - cos(a0) * 0.90f; val y0c = wy0 + 1.52f + sin(a0) * 1.06f
            val x1 = wx - cos(a1) * 0.90f; val y1c = wy0 + 1.52f + sin(a1) * 1.06f
            m.addQuad(MatId.CANVAS_COLOR, x0, y0c, zCan1, x1, y1c, zCan1, x1, y1c, zCan0, x0, y0c, zCan0, 0f, 0f, 0.8f, 1.8f, 0.95f, 0.91f, 0.82f, CustomWorldMat.MARKET_AWNING, doubleSided = true)
            // Wooden canopy bow hoops at front & rear edges
            m.addBeam(MatId.TIMBER_DARK, x0, y0c, zCan1, x1, y1c, zCan1, 0.026f, 0.026f, 4, 0.78f, 0.66f, 0.54f)
            m.addBeam(MatId.TIMBER_DARK, x0, y0c, zCan0, x1, y1c, zCan0, 0.026f, 0.026f, 4, 0.78f, 0.66f, 0.54f)
        }
        // Cargo piled inside & forward of canopy: wine barrels, crates & grain sacks!
        m.addBarrel(wx - 0.36f, wy0 + 0.88f, wz - 0.96f, 0.32f, 0.82f)
        m.addBarrel(wx + 0.36f, wy0 + 0.88f, wz - 0.96f, 0.32f, 0.82f)
        m.addBox(MatId.TIMBER_BARN, wx - 0.64f, wy0 + 0.88f, wz - 0.25f, wx + 0.14f, wy0 + 1.62f, wz + 0.55f, 0.96f, 0.86f, 0.70f)
        m.addSphere(MatId.CANVAS_COLOR, wx + 0.38f, wy0 + 1.18f, wz + 0.42f, 0.34f, 0.38f, 0.42f, 4, 7, 0.88f, 0.80f, 0.62f, CustomWorldMat.MARKET_AWNING)
        m.addSphere(MatId.CANVAS_COLOR, wx - 0.22f, wy0 + 1.18f, wz + 0.96f, 0.38f, 0.32f, 0.36f, 4, 7, 0.86f, 0.78f, 0.60f, CustomWorldMat.MARKET_AWNING)
        // Handcrafted driver bench seat + wooden footboard + hanging brass wagon lantern + shafts!
        m.addBox(MatId.TIMBER_BARN, wx - 0.86f, wy0 + 1.26f, wz + 1.18f, wx + 0.86f, wy0 + 1.36f, wz + 1.56f, 0.88f, 0.74f, 0.56f)
        m.addBox(MatId.TIMBER_DARK, wx - 0.86f, wy0 + 1.36f, wz + 1.14f, wx + 0.86f, wy0 + 1.66f, wz + 1.22f, 0.76f, 0.62f, 0.48f)
        m.addBox(MatId.TIMBER_DARK, wx - 0.80f, wy0 + 0.86f, wz + 1.58f, wx + 0.80f, wy0 + 0.94f, wz + 1.88f, 0.74f, 0.62f, 0.48f)
        // Hanging brass lantern on front-right canopy hoop
        m.addBeam(MatId.CANVAS_COLOR, wx + 0.86f, wy0 + 1.86f, wz + 0.78f, wx + 1.06f, wy0 + 1.86f, wz + 0.94f, 0.014f, 0.014f, 4, 0.20f, 0.22f, 0.26f)
        m.addCylinder(MatId.CANVAS_COLOR, wx + 1.04f, wy0 + 1.60f, wz + 0.92f, 0.075f, 0.090f, 0.20f, 6, 0.98f, 0.90f, 0.64f)
        m.addCylinder(MatId.CANVAS_COLOR, wx + 1.04f, wy0 + 1.80f, wz + 0.92f, 0.105f, 0.02f, 0.10f, 6, 0.92f, 0.76f, 0.28f, CustomWorldMat.PALACE_GOLD)
        // Resting front shafts with forged iron tug-rings
        m.addBeam(MatId.TIMBER_DARK, wx - 0.52f, wy0 + 0.78f, wz + 1.70f, wx - 0.46f, wy0 + 0.14f, wz + 3.12f, 0.055f, 0.045f, 5, 0.86f, 0.76f, 0.64f)
        m.addBeam(MatId.TIMBER_DARK, wx + 0.52f, wy0 + 0.78f, wz + 1.70f, wx + 0.46f, wy0 + 0.14f, wz + 3.12f, 0.055f, 0.045f, 5, 0.86f, 0.76f, 0.64f)

        // 3. Roofed Guild Master Weighing Pavilion & Proclamation Notice Board at (lx = -8.2, lz = +1.7)
        val sx = -8.2f; val sz = 1.7f
        val sy0 = m.gy(sx, sz) + 0.05f
        m.addCylinder(MatId.STONE_LIGHT, sx, sy0 - 0.06f, sz, 0.48f, 0.38f, 0.38f, 8, 0.94f, 0.91f, 0.85f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.TIMBER_DARK, sx - 0.13f, sy0 + 0.32f, sz - 0.13f, sx + 0.13f, sy0 + 3.24f, sz + 0.13f, 0.84f, 0.74f, 0.62f)
        // Mini pitched fish-scale slate canopy roof protecting the guild notice board!
        m.addQuad(MatId.ROOF_SLATE, sx - 0.55f, sy0 + 2.52f, sz - 0.84f, sx - 0.55f, sy0 + 2.52f, sz + 0.84f, sx, sy0 + 3.04f, sz + 0.84f, sx, sy0 + 3.04f, sz - 0.84f, 0f, 0f, 1.5f, 1f, 0.90f, 0.94f, 0.98f, CustomWorldMat.PALACE_MANSARD, doubleSided = true)
        m.addQuad(MatId.ROOF_SLATE, sx + 0.55f, sy0 + 2.52f, sz + 0.84f, sx + 0.55f, sy0 + 2.52f, sz - 0.84f, sx, sy0 + 3.04f, sz - 0.84f, sx, sy0 + 3.04f, sz + 0.84f, 0f, 0f, 1.5f, 1f, 0.92f, 0.96f, 1.00f, CustomWorldMat.PALACE_MANSARD, doubleSided = true)
        // Framed notice board with wax-sealed parchment market price decrees
        m.addBox(MatId.TIMBER_BARN, sx - 0.06f, sy0 + 1.18f, sz - 0.68f, sx + 0.08f, sy0 + 2.26f, sz + 0.68f, 0.88f, 0.76f, 0.60f)
        m.addBox(MatId.CANVAS_COLOR, sx + 0.08f, sy0 + 1.38f, sz - 0.52f, sx + 0.11f, sy0 + 2.04f, sz - 0.06f, 0.98f, 0.94f, 0.84f)
        m.addBox(MatId.CANVAS_COLOR, sx + 0.08f, sy0 + 1.46f, sz + 0.06f, sx + 0.11f, sy0 + 2.08f, sz + 0.50f, 0.97f, 0.91f, 0.78f)
        m.addSphere(MatId.CANVAS_COLOR, sx + 0.12f, sy0 + 1.50f, sz - 0.28f, 0.025f, 0.045f, 0.045f, 2, 5, 0.86f, 0.16f, 0.18f) // red wax seal!
        // Overhead projecting guild brass weighing arm & twin chained pans + iron weight stack
        m.addBeam(MatId.CANVAS_COLOR, sx, sy0 + 3.12f, sz, sx + 0.92f, sy0 + 3.12f, sz, 0.045f, 0.036f, 5, 0.20f, 0.22f, 0.26f)
        m.addBeam(MatId.CANVAS_COLOR, sx + 0.84f, sy0 + 3.12f, sz - 0.44f, sx + 0.84f, sy0 + 3.12f, sz + 0.44f, 0.026f, 0.026f, 4, 0.98f, 0.82f, 0.28f, CustomWorldMat.PALACE_GOLD)
        for (pz in floatArrayOf(sz - 0.44f, sz + 0.44f)) {
            m.addBeam(MatId.CANVAS_COLOR, sx + 0.84f, sy0 + 3.12f, pz, sx + 0.84f, sy0 + 2.58f, pz, 0.012f, 0.012f, 4, 0.96f, 0.80f, 0.28f, CustomWorldMat.PALACE_GOLD)
            m.addCylinder(MatId.CANVAS_COLOR, sx + 0.84f, sy0 + 2.52f, pz, 0.19f, 0.22f, 0.06f, 9, 0.98f, 0.82f, 0.28f, CustomWorldMat.PALACE_GOLD)
        }
        // Cast-iron standard calibration weights beside base
        m.addCylinder(MatId.CANVAS_COLOR, sx + 0.56f, sy0, sz + 0.34f, 0.16f, 0.14f, 0.22f, 8, 0.22f, 0.24f, 0.28f)
        m.addCylinder(MatId.CANVAS_COLOR, sx + 0.56f, sy0 + 0.22f, sz + 0.34f, 0.11f, 0.09f, 0.16f, 8, 0.24f, 0.26f, 0.30f)

        // 4. 8 Ornate Wrought-Iron Old World Street Lanterns illuminating the plaza & avenues
        val lanterns = arrayOf(
            floatArrayOf(-7.6f, -5.8f), floatArrayOf(7.6f, -5.8f),
            floatArrayOf(-7.6f, 8.2f), floatArrayOf(7.6f, 8.2f),
            floatArrayOf(-2.8f, 15.6f), floatArrayOf(2.8f, 15.6f),
            floatArrayOf(-16.8f, -3.4f), floatArrayOf(-16.8f, 3.4f)
        )
        for (lp in lanterns) {
            m.addLanternPost(lp[0], lp[1], 3.60f)
        }

        // 5. Festive Overhead Woven Pennant & Glowing Fairy-Globe Garlands crisscrossing the sunny market plaza!
        fun lampTopY(lx: Float, lz: Float): Float = m.gy(lx, lz) + 3.50f
        m.addPennantGarland(-7.6f, lampTopY(-7.6f, -5.8f), -5.8f, 7.6f, lampTopY(7.6f, -5.8f), -5.8f, 0.82f, 15, true)
        m.addPennantGarland(-7.6f, lampTopY(-7.6f, 8.2f), 8.2f, 7.6f, lampTopY(7.6f, 8.2f), 8.2f, 0.82f, 15, true)
        m.addPennantGarland(-7.6f, lampTopY(-7.6f, -5.8f), -5.8f, -7.6f, lampTopY(-7.6f, 8.2f), 8.2f, 0.78f, 14, true)
        m.addPennantGarland(7.6f, lampTopY(7.6f, -5.8f), -5.8f, 7.6f, lampTopY(7.6f, 8.2f), 8.2f, 0.78f, 14, true)
        // Cross-diagonals connecting West & East stall rows to the lantern posts
        m.addPennantGarland(-12.2f, m.gy(-12.2f, -6.8f) + 2.55f, -6.8f, -7.6f, lampTopY(-7.6f, -5.8f), -5.8f, 0.42f, 7, true)
        m.addPennantGarland(12.2f, m.gy(12.2f, -6.8f) + 2.55f, -6.8f, 7.6f, lampTopY(7.6f, -5.8f), -5.8f, 0.42f, 7, true)
        m.addPennantGarland(-12.2f, m.gy(-12.2f, 10.0f) + 2.55f, 10.0f, -7.6f, lampTopY(-7.6f, 8.2f), 8.2f, 0.42f, 7, true)
        m.addPennantGarland(12.2f, m.gy(12.2f, 10.0f) + 2.55f, 10.0f, 7.6f, lampTopY(7.6f, 8.2f), 8.2f, 0.42f, 7, true)

        // 6. 6 Lush Living Alpha-Cutout Multi-Tiered Shade Oaks in stone tree-wells framing the Grand Marketplace!
        m.addShadeOak(-18.2f, -13.6f, 1.05f, seed = 1)
        m.addShadeOak(18.2f, -13.6f, 1.08f, seed = 2)
        m.addShadeOak(-18.2f, 14.0f, 1.02f, seed = 3)
        m.addShadeOak(18.2f, 14.0f, 1.05f, seed = 4)
        m.addShadeOak(-12.4f, -14.2f, 0.86f, seed = 5)
        m.addShadeOak(12.4f, -14.2f, 0.88f, seed = 6)
    }
}
