package com.example.anno3d

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Ultra-Precision Architectural & Prop Details for the redesigned Anno 1800
 * Belle Epoque Grand Brewhouse & Clock-Tower Inn ("아노 주점"):
 *  - Copper-Domed Royal Craft Brewhouse, Malt-Kiln Pagoda Chimney & Open-Air Brass Draft Tap Pavilion
 *  - Victorian 8-Column Octagonal Bandstand Gazebo with musical instruments & festoon lanterns
 *  - Sunlit Burgundy-and-Cream Striped Umbrella Bistro Beer-Garden Terrace
 *  - Sculpted Octagonal Stone Rotisserie Hearth (1:1 aligned with SmelterFireRenderer live 3D fire!)
 *  - Tiered Limestone Wine-Cask Courtyard Fountain (with live water quad) & Authentic 4-Wheeled Spoked Brewer's Dray Wagon
 */
internal object WorldTavernDetails {

    private const val TWO_PI = (PI * 2.0).toFloat()

    // =========================================================================
    // 1. COPPER-DOMED ROYAL CRAFT BREWHOUSE & OPEN-AIR BRASS TAP PAVILION
    // =========================================================================
    fun buildCopperBrewhouseAndTapPavilion(m: ArsenalMeshBuilder) {
        val cx = 10.1f; val cz = -6.9f
        val w = 9.8f; val d = 9.0f
        val x0 = cx - w * 0.5f; val x1 = cx + w * 0.5f
        val z0 = cz - d * 0.5f; val z1 = cz + d * 0.5f
        val y0 = m.gy(cx, cz)

        m.addShadowQuad(cx + 0.3f, cz + 0.4f, w * 0.58f, d * 0.58f, 0.48f)

        // Rusticated limestone cellar plinth + rich claret-burgundy dressed brick brewing hall
        m.addBox(MatId.STONE_LIGHT, cx, y0 - 0.22f, cz, w + 0.34f, 1.42f, d + 0.34f, 0.90f, 0.87f, 0.81f, 0.46f, CustomWorldMat.FORTRESS_ASHLAR)
        m.addBox(MatId.STONE_LIGHT, cx, y0 + 1.20f, cz, w + 0.46f, 0.20f, d + 0.46f, 0.96f, 0.93f, 0.87f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.WALL_BRICK, cx, y0 + 1.40f, cz, w, 3.60f, d, 0.72f, 0.24f, 0.22f, 0.48f, CustomWorldMat.MARKET_BRICK)
        m.addBox(MatId.STONE_LIGHT, cx, y0 + 4.98f, cz, w + 0.44f, 0.26f, d + 0.44f, 0.96f, 0.93f, 0.87f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)

        // Carved ivory limestone corner quoins on all 4 corners of the brewhouse
        for (qx in floatArrayOf(x0, x1)) {
            for (qz in floatArrayOf(z0, z1)) {
                for (q in 0 until 5) {
                    val qw = if (q % 2 == 0) 0.52f else 0.38f
                    m.addBox(MatId.STONE_LIGHT, qx, y0 + 1.48f + q * 0.68f, qz, qw, 0.48f, qw, 0.95f, 0.92f, 0.86f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
                }
            }
        }

        // Tall arched brewhouse casement windows on North, South & East walls
        for (wx in floatArrayOf(cx - 2.6f, cx + 2.6f)) {
            m.addCasementWindowZ(wx, y0 + 3.25f, z0, 1.45f, 1.95f, facingSouth = false, ironGrille = false, withShutters = true, withFlowerBox = false)
            m.addCasementWindowZ(wx, y0 + 3.25f, z1, 1.45f, 1.75f, facingSouth = true, ironGrille = false, withShutters = false, withFlowerBox = false)
        }
        // Heavy arched oak cellar loading doors on East wall facing service lane
        m.addBox(MatId.STONE_LIGHT, x1 + 0.08f, y0 + 0.04f, cz, 0.34f, 3.10f, 3.05f, 0.94f, 0.91f, 0.85f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.TIMBER_DARK, x1 + 0.14f, y0 + 0.06f, cz, 0.18f, 2.72f, 2.48f, 0.36f, 0.22f, 0.14f, 0.65f)
        for (hy in floatArrayOf(0.82f, 2.05f)) {
            m.addBox(MatId.CANVAS_COLOR, x1 + 0.24f, y0 + hy, cz, 0.05f, 0.09f, 2.38f, 0.24f, 0.26f, 0.30f, 0.8f, CustomWorldMat.SMELTER_IRON)
        }

        // Steep Midnight-Slate Double-Tier Mansard / Gambrel Roof with Gilded Trim!
        val roofY = y0 + 5.20f
        m.addTaperedBox(
            MatId.ROOF_SLATE, cx, roofY, cz,
            w + 0.72f, d + 0.72f, w - 1.10f, d - 1.30f, 2.45f,
            0.26f, 0.31f, 0.40f, 0.42f, CustomWorldMat.PALACE_MANSARD
        )
        m.addTaperedBox(
            MatId.ROOF_SLATE, cx, roofY + 2.45f, cz,
            w - 0.96f, d - 1.16f, w - 3.6f, 0.36f, 1.35f,
            0.22f, 0.27f, 0.36f, 0.42f, CustomWorldMat.PALACE_MANSARD
        )
        // Gilded brass ridge rail along the brewhouse roof peak
        m.addBox(MatId.CANVAS_COLOR, cx, roofY + 3.78f, cz, w - 3.4f, 0.16f, 0.20f, 0.95f, 0.78f, 0.28f, 0.7f, CustomWorldMat.PALACE_GOLD)

        // SIGNATURE TWIN HAMMERED-COPPER BREWING KETTLE DOMES & SWAN-NECK VAPOR PIPES!
        for (kx in floatArrayOf(cx - 2.05f, cx + 1.35f)) {
            val ky = roofY + 2.48f
            // Octagonal stone clerestory base + gleaming hammered-copper mash tun kettle dome
            m.addCylinder(MatId.STONE_LIGHT, kx, ky - 0.18f, cz + 0.55f, 1.48f, 1.42f, 0.85f, 10, 0.94f, 0.91f, 0.85f, CustomWorldMat.PALACE_LIMESTONE)
            m.addCylinder(MatId.CANVAS_COLOR, kx, ky + 0.65f, cz + 0.55f, 1.38f, 1.34f, 0.72f, 12, 0.84f, 0.46f, 0.22f, CustomWorldMat.RALLY_BRONZE_RELIEF)
            m.addSphere(MatId.CANVAS_COLOR, kx, ky + 1.40f, cz + 0.55f, 1.36f, 1.08f, 1.36f, 6, 12, 0.88f, 0.50f, 0.24f, CustomWorldMat.RALLY_BRONZE_RELIEF)
            // Riveted gilded copper collar ring + tall tapered swan-neck steam stack!
            m.addCylinder(MatId.CANVAS_COLOR, kx, ky + 1.28f, cz + 0.55f, 1.42f, 1.42f, 0.12f, 12, 0.96f, 0.79f, 0.30f, CustomWorldMat.PALACE_GOLD, capTop = false)
            m.addCylinder(MatId.CANVAS_COLOR, kx, ky + 2.38f, cz + 0.55f, 0.34f, 0.22f, 1.35f, 10, 0.86f, 0.48f, 0.23f, CustomWorldMat.RALLY_BRONZE_RELIEF)
            m.addCone(MatId.CANVAS_COLOR, kx, ky + 3.70f, cz + 0.55f, 0.44f, 0.32f, 10, 0.95f, 0.78f, 0.28f, CustomWorldMat.PALACE_GOLD)
            // Curved copper vapor pipe linking kettle dome back toward the malt-kiln stack
            m.addBeam(MatId.CANVAS_COLOR, kx, ky + 2.95f, cz + 0.55f, kx + 0.85f, ky + 3.28f, cz - 1.45f, 0.10f, 0.09f, 7, 0.86f, 0.48f, 0.23f, CustomWorldMat.RALLY_BRONZE_RELIEF, capEnds = true)
        }

        // TALL OCTAGONAL MALT-KILN CHIMNEY WITH COPPER PAGODA VENTILATOR (Smoke Origin #2!)
        run {
            val chX = WorldTavernBuilder.CHIMNEY_E_X
            val chZ = WorldTavernBuilder.CHIMNEY_E_Z
            val chY = m.gy(chX, chZ)
            m.addBox(MatId.STONE_LIGHT, chX, chY - 0.18f, chZ, 2.05f, 2.85f, 2.05f, 0.90f, 0.87f, 0.81f, 0.46f, CustomWorldMat.FORTRESS_ASHLAR)
            m.addCylinder(MatId.WALL_BRICK, chX, chY + 2.65f, chZ, 0.96f, 0.70f, 9.25f, 8, 0.72f, 0.26f, 0.23f, CustomWorldMat.MARKET_BRICK)
            // Molded limestone neck cornice + arched louvered copper malt-kiln hood!
            m.addCylinder(MatId.STONE_LIGHT, chX, chY + 11.88f, chZ, 0.72f, 0.94f, 0.48f, 8, 0.96f, 0.93f, 0.87f, CustomWorldMat.PALACE_LIMESTONE)
            m.addCylinder(MatId.CANVAS_COLOR, chX, chY + 12.34f, chZ, 0.82f, 0.82f, 0.96f, 8, 0.84f, 0.46f, 0.22f, CustomWorldMat.RALLY_BRONZE_RELIEF)
            m.addCone(MatId.CANVAS_COLOR, chX, chY + 13.28f, chZ, 1.02f, 0.95f, 8, 0.36f, 0.68f, 0.58f, CustomWorldMat.NONE)
            m.addSphere(MatId.CANVAS_COLOR, chX, chY + 14.28f, chZ, 0.18f, 0.18f, 0.18f, 4, 6, 0.96f, 0.80f, 0.28f, CustomWorldMat.PALACE_GOLD)
        }

        // OPEN-AIR COVERED BRASS DRAFT-BEER TAP PAVILION (x = 5.6..14.8, z = -2.4..-0.2 — clear of tavernLoop0 at z=1.2..2.2!)
        run {
            val by = m.gy(10.2f, -1.2f)
            // 4 turned oak & brass awning columns
            val cols = floatArrayOf(5.8f, 8.7f, 11.7f, 14.6f)
            for (px in cols) {
                m.addBox(MatId.STONE_LIGHT, px, by - 0.08f, -0.35f, 0.42f, 0.48f, 0.42f, 0.94f, 0.91f, 0.85f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
                m.addCylinder(MatId.TIMBER_DARK, px, by + 0.40f, -0.35f, 0.12f, 0.10f, 2.48f, 8, 0.36f, 0.23f, 0.15f)
                m.addCylinder(MatId.CANVAS_COLOR, px, by + 2.74f, -0.35f, 0.15f, 0.13f, 0.14f, 8, 0.94f, 0.78f, 0.28f, CustomWorldMat.PALACE_GOLD)
            }
            // Crisp emerald-and-cream striped French bistro canopy with scalloped front valance!
            val awningStripes = 10
            val aX0 = 5.45f; val aX1 = 14.95f
            val stripeW = (aX1 - aX0) / awningStripes
            for (si in 0 until awningStripes) {
                val sx0 = aX0 + si * stripeW; val sx1 = sx0 + stripeW
                val isGreen = si % 2 == 0
                val sr = if (isGreen) 0.14f else 0.96f
                val sg = if (isGreen) 0.44f else 0.93f
                val sb = if (isGreen) 0.28f else 0.84f
                m.addQuad(
                    MatId.CANVAS_COLOR,
                    sx0, by + 2.86f, 0.08f, sx1, by + 2.86f, 0.08f,
                    sx1, by + 3.85f, -2.42f, sx0, by + 3.85f, -2.42f,
                    0f, 0f, 1f, 1f, sr, sg, sb, CustomWorldMat.RALLY_VELVET_DAMASK
                )
                // Scalloped hanging valance drop
                m.addQuad(
                    MatId.CANVAS_COLOR,
                    sx0, by + 2.54f, 0.09f, sx1, by + 2.54f, 0.09f,
                    sx1, by + 2.86f, 0.09f, sx0, by + 2.86f, 0.09f,
                    0f, 0f, 1f, 1f, sr * 0.94f, sg * 0.94f, sb * 0.94f, CustomWorldMat.RALLY_VELVET_DAMASK
                )
            }
            // Hanging warm frosted lanterns beneath canopy
            for (lx in floatArrayOf(7.25f, 10.2f, 13.15f)) {
                m.addWroughtIronLantern(lx, by + 2.24f, -0.35f, scale = 0.72f, warmTint = true)
            }

            // Polished Mahogany Bar Counter + Brass Footrail + 3 Hammered-Copper Draft Beer Tap Towers!
            m.addBox(MatId.TIMBER_DARK, 10.2f, by - 0.04f, -1.05f, 7.6f, 1.06f, 0.82f, 0.42f, 0.24f, 0.14f, 0.55f)
            m.addBox(MatId.TIMBER_BARN, 10.2f, by + 1.02f, -1.05f, 7.92f, 0.13f, 1.04f, 0.62f, 0.40f, 0.22f, 0.55f)
            // Gleaming brass footrail along front of bar
            m.addBeam(MatId.CANVAS_COLOR, 6.45f, by + 0.18f, -0.52f, 13.95f, by + 0.18f, -0.52f, 0.032f, 0.032f, 6, 0.95f, 0.79f, 0.28f, CustomWorldMat.PALACE_GOLD, capEnds = true)
            // 3 Tall Polished-Copper & Gold Draft Beer Tap Towers!
            for (tx in floatArrayOf(7.6f, 10.2f, 12.8f)) {
                m.addCylinder(MatId.CANVAS_COLOR, tx, by + 1.15f, -1.14f, 0.12f, 0.09f, 0.52f, 8, 0.88f, 0.52f, 0.24f, CustomWorldMat.RALLY_BRONZE_RELIEF)
                m.addSphere(MatId.CANVAS_COLOR, tx, by + 1.68f, -1.14f, 0.13f, 0.11f, 0.13f, 4, 7, 0.96f, 0.80f, 0.28f, CustomWorldMat.PALACE_GOLD)
                // Twin tap handles + pouring brass faucets
                for (dx in floatArrayOf(-0.09f, 0.09f)) {
                    m.addBeam(MatId.CANVAS_COLOR, tx + dx, by + 1.54f, -1.12f, tx + dx, by + 1.50f, -0.92f, 0.018f, 0.016f, 5, 0.95f, 0.79f, 0.28f, CustomWorldMat.PALACE_GOLD)
                    m.addBeam(MatId.TIMBER_DARK, tx + dx, by + 1.56f, -0.98f, tx + dx, by + 1.78f, -0.95f, 0.018f, 0.024f, 5, 0.24f, 0.14f, 0.10f)
                }
            }
            // Rows of golden foaming beer steins & wooden trays along bar top
            for (mx in floatArrayOf(6.85f, 8.45f, 9.35f, 11.05f, 11.95f, 13.55f)) {
                addBeerStein(m, mx, by + 1.15f, -0.82f, scale = 1.05f)
            }
            // Pyramid of sculpted iron-hooped Oak Casks with brass spigots stacked behind the bar!
            for (i in 0..4) {
                addOakAleCask(m, 7.2f + i * 1.48f, by, -1.96f, rad = 0.48f, h = 1.12f, withBrassTap = true)
            }
            for (i in 0..2) {
                addOakAleCask(m, 8.68f + i * 1.48f, by + 1.10f, -1.96f, rad = 0.43f, h = 1.00f, withBrassTap = false)
            }
        }
    }

    // =========================================================================
    // 2. VICTORIAN OCTAGONAL BANDSTAND GAZEBO & STRIPED-UMBRELLA BISTRO GARDEN
    // =========================================================================
    fun buildBandstandGazeboAndBistroGarden(m: ArsenalMeshBuilder) {
        // A. Iconic 8-Column Victorian Bandstand Gazebo (SW Beer Garden at -11.0, +7.2)
        run {
            val gx = -11.0f; val gz = 7.2f
            val gy = m.gy(gx, gz)
            val rad = 3.45f
            m.addShadowQuad(gx + 0.2f, gz + 0.3f, 4.15f, 4.15f, 0.44f)

            // Stepped octagonal dressed-limestone base + warm oak planked bandstand deck
            m.addCylinder(MatId.STONE_LIGHT, gx, gy - 0.16f, gz, rad + 0.36f, rad + 0.28f, 0.42f, 8, 0.92f, 0.89f, 0.83f, CustomWorldMat.FORTRESS_ASHLAR)
            m.addCylinder(MatId.TIMBER_BARN, gx, gy + 0.26f, gz, rad + 0.14f, rad + 0.14f, 0.22f, 8, 0.72f, 0.52f, 0.32f)
            // East stone entry stairs leading onto bandstand stage
            m.addBox(MatId.STONE_LIGHT, gx + rad + 0.42f, gy - 0.12f, gz, 0.78f, 0.24f, 1.85f, 0.94f, 0.91f, 0.85f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
            m.addBox(MatId.STONE_LIGHT, gx + rad + 0.12f, gy + 0.12f, gz, 0.52f, 0.24f, 1.85f, 0.96f, 0.93f, 0.87f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)

            val colTopY = gy + 3.48f
            val colR = rad - 0.22f
            for (k in 0 until 8) {
                val a0 = k * (TWO_PI / 8f) + (PI / 8.0).toFloat()
                val a1 = (k + 1) * (TWO_PI / 8f) + (PI / 8.0).toFloat()
                val px0 = gx + cos(a0) * colR; val pz0 = gz + sin(a0) * colR
                val px1 = gx + cos(a1) * colR; val pz1 = gz + sin(a1) * colR
                // Fluted cream-and-gold gazebo column + decorative stone pedestal & gilded capital
                m.addCylinder(MatId.STONE_LIGHT, px0, gy + 0.48f, pz0, 0.17f, 0.15f, 0.46f, 6, 0.94f, 0.91f, 0.86f, CustomWorldMat.PALACE_LIMESTONE)
                m.addCylinder(MatId.WALL_CREAM, px0, gy + 0.94f, pz0, 0.11f, 0.095f, 2.38f, 8, 0.96f, 0.94f, 0.88f)
                m.addCylinder(MatId.CANVAS_COLOR, px0, gy + 3.30f, pz0, 0.15f, 0.18f, 0.18f, 8, 0.95f, 0.79f, 0.28f, CustomWorldMat.PALACE_GOLD)
                // Ornate eaves frieze beam & wrought-iron decorative corner scroll brackets
                m.addBeam(MatId.WALL_CREAM, px0, colTopY, pz0, px1, colTopY, pz1, 0.10f, 0.10f, 6, 0.96f, 0.93f, 0.87f)
                m.addBeam(MatId.CANVAS_COLOR, px0, colTopY - 0.56f, pz0, (px0 + px1) * 0.5f, colTopY - 0.06f, (pz0 + pz1) * 0.5f, 0.025f, 0.025f, 4, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON)
                m.addBeam(MatId.CANVAS_COLOR, px1, colTopY - 0.56f, pz1, (px0 + px1) * 0.5f, colTopY - 0.06f, (pz0 + pz1) * 0.5f, 0.025f, 0.025f, 4, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON)
                // Low wrought-iron & cream balustrade on 7 sides (leaving East side k == 7 open for stairs!)
                if (k != 7) {
                    m.addBeam(MatId.WALL_CREAM, px0, gy + 1.28f, pz0, px1, gy + 1.28f, pz1, 0.055f, 0.055f, 5, 0.96f, 0.93f, 0.87f)
                    m.addBeam(MatId.CANVAS_COLOR, px0, gy + 0.66f, pz0, px1, gy + 0.66f, pz1, 0.028f, 0.028f, 4, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON)
                    for (bi in 1..4) {
                        val t = bi / 5f
                        val bx = px0 + (px1 - px0) * t; val bz = pz0 + (pz1 - pz0) * t
                        m.addCylinder(MatId.CANVAS_COLOR, bx, gy + 0.50f, bz, 0.020f, 0.020f, 0.78f, 4, 0.24f, 0.26f, 0.30f, CustomWorldMat.SMELTER_IRON, capTop = false)
                    }
                }
                // Warm frosted festoon lantern suspended from every other bay!
                if (k % 2 == 0) {
                    val lx = (px0 + px1) * 0.5f; val lz = (pz0 + pz1) * 0.5f
                    m.addWroughtIronLantern(lx, colTopY - 0.52f, lz, scale = 0.64f, warmTint = true)
                }
            }

            // Tiered Octagonal Midnight-Slate & Gilded-Rib Bell-Cast Cupola Roof!
            m.addCylinder(MatId.ROOF_SLATE, gx, colTopY + 0.04f, gz, rad + 0.62f, rad * 0.54f, 1.48f, 8, 0.26f, 0.31f, 0.40f, CustomWorldMat.PALACE_MANSARD)
            m.addCone(MatId.ROOF_SLATE, gx, colTopY + 1.50f, gz, rad * 0.56f, 1.95f, 8, 0.22f, 0.27f, 0.36f, CustomWorldMat.PALACE_MANSARD)
            // 8 gilded brass ribs sweeping up the gazebo cupola to a golden finial orb & spire!
            for (k in 0 until 8) {
                val a = k * (TWO_PI / 8f) + (PI / 8.0).toFloat()
                val cs = cos(a); val sn = sin(a)
                m.addBeam(MatId.CANVAS_COLOR, gx + cs * (rad + 0.56f), colTopY + 0.08f, gz + sn * (rad + 0.56f), gx + cs * (rad * 0.54f), colTopY + 1.52f, gz + sn * (rad * 0.54f), 0.040f, 0.036f, 5, 0.96f, 0.80f, 0.28f, CustomWorldMat.PALACE_GOLD)
                m.addBeam(MatId.CANVAS_COLOR, gx + cs * (rad * 0.54f), colTopY + 1.52f, gz + sn * (rad * 0.54f), gx, colTopY + 3.45f, gz, 0.034f, 0.022f, 5, 0.96f, 0.80f, 0.28f, CustomWorldMat.PALACE_GOLD)
            }
            m.addCylinder(MatId.CANVAS_COLOR, gx, colTopY + 3.38f, gz, 0.14f, 0.04f, 0.95f, 8, 0.96f, 0.80f, 0.28f, CustomWorldMat.PALACE_GOLD)
            m.addSphere(MatId.CANVAS_COLOR, gx, colTopY + 3.74f, gz, 0.24f, 0.24f, 0.24f, 4, 8, 0.98f, 0.82f, 0.30f, CustomWorldMat.PALACE_GOLD)

            // Musical Instruments on the Bandstand Stage: Carved Brass-Trimmed Bass Drum + Wooden Music Stands!
            val stageY = gy + 0.48f
            m.addBeam(MatId.CANVAS_COLOR, gx - 0.85f, stageY + 0.52f, gz - 0.25f, gx - 0.25f, stageY + 0.52f, gz - 0.25f, 0.46f, 0.46f, 12, 0.72f, 0.18f, 0.18f, CustomWorldMat.RALLY_VELVET_DAMASK, capEnds = true)
            m.addDisk(MatId.WALL_CREAM, gx - 0.23f, stageY + 0.52f, gz - 0.25f, 0.41f, 12, 1f, 0f, 0f, 0.96f, 0.93f, 0.84f)
            m.addDisk(MatId.WALL_CREAM, gx - 0.87f, stageY + 0.52f, gz - 0.25f, 0.41f, 12, -1f, 0f, 0f, 0.96f, 0.93f, 0.84f)
            for (ms in arrayOf(floatArrayOf(gx + 0.78f, gz - 0.85f), floatArrayOf(gx + 0.78f, gz + 0.85f))) {
                m.addCylinder(MatId.TIMBER_DARK, ms[0], stageY, ms[1], 0.22f, 0.04f, 0.18f, 6, 0.38f, 0.24f, 0.15f)
                m.addCylinder(MatId.TIMBER_DARK, ms[0], stageY + 0.16f, ms[1], 0.032f, 0.028f, 1.05f, 6, 0.38f, 0.24f, 0.15f)
                m.addRotatedBox(MatId.WALL_CREAM, ms[0], stageY + 1.12f, ms[1], 0.48f, 0.34f, 0.06f, 0.35f, 0.96f, 0.94f, 0.86f)
            }
        }

        // B. Sunlit Striped-Umbrella Bistro Beer-Garden Terrace (x = -5.2, z = 4.9 & 9.1 + cozy side bistro tables!)
        val umbrellaTables = arrayOf(
            floatArrayOf(-4.8f, 4.9f, 1f),
            floatArrayOf(-4.8f, 9.1f, 0f)
        )
        for (ut in umbrellaTables) {
            val tx = ut[0]; val tz = ut[1]
            val burgundyPrimary = ut[2] > 0.5f
            val ty = m.gy(tx, tz)
            m.addShadowQuad(tx, tz, 2.15f, 2.15f, 0.34f)
            // Round turned oak table with brass center pole
            m.addCylinder(MatId.TIMBER_DARK, tx, ty, tz, 0.52f, 0.14f, 0.22f, 8, 0.38f, 0.25f, 0.16f)
            m.addCylinder(MatId.TIMBER_DARK, tx, ty + 0.20f, tz, 0.11f, 0.11f, 0.62f, 8, 0.40f, 0.26f, 0.17f)
            m.addCylinder(MatId.TIMBER_BARN, tx, ty + 0.80f, tz, 1.18f, 1.18f, 0.10f, 12, 0.74f, 0.54f, 0.34f)
            // Crisp ivory table runner & golden foaming steins + emerald wine bottle!
            addBeerStein(m, tx - 0.52f, ty + 0.90f, tz - 0.30f, 1.0f)
            addBeerStein(m, tx + 0.48f, ty + 0.90f, tz + 0.26f, 1.0f)
            addBeerStein(m, tx - 0.20f, ty + 0.90f, tz + 0.54f, 0.95f)
            m.addCylinder(MatId.ROOF_COPPER, tx + 0.32f, ty + 0.90f, tz - 0.36f, 0.09f, 0.04f, 0.38f, 7, 0.16f, 0.44f, 0.22f)
            // 4 café chairs arranged neatly around the table
            for (ci in 0 until 4) {
                val a = ci * (PI * 0.5).toFloat() + 0.45f
                val chX = tx + cos(a) * 1.48f; val chZ = tz + sin(a) * 1.48f
                m.addCylinder(MatId.TIMBER_DARK, chX, ty, chZ, 0.24f, 0.22f, 0.48f, 6, 0.42f, 0.28f, 0.17f)
                m.addCylinder(MatId.TIMBER_BARN, chX, ty + 0.46f, chZ, 0.30f, 0.30f, 0.07f, 8, 0.70f, 0.50f, 0.30f)
                val bx = chX + cos(a) * 0.24f; val bz = chZ + sin(a) * 0.24f
                m.addRotatedBox(MatId.TIMBER_DARK, bx, ty + 0.52f, bz, 0.46f, 0.48f, 0.06f, -a + (PI * 0.5).toFloat(), 0.44f, 0.29f, 0.18f)
            }
            // Tall brass parasol pole + 12-panel Burgundy-and-Cream Striped Market Umbrella!
            m.addCylinder(MatId.CANVAS_COLOR, tx, ty + 0.90f, tz, 0.055f, 0.048f, 2.25f, 7, 0.94f, 0.78f, 0.28f, CustomWorldMat.PALACE_GOLD)
            val umbY = ty + 2.58f
            val umbR = 2.05f
            val segs = 12
            for (s in 0 until segs) {
                val a0 = s * (TWO_PI / segs); val a1 = (s + 1) * (TWO_PI / segs)
                val colored = (s % 2 == 0)
                val ur = if (colored) (if (burgundyPrimary) 0.74f else 0.14f) else 0.97f
                val ug = if (colored) (if (burgundyPrimary) 0.18f else 0.44f) else 0.94f
                val ub = if (colored) (if (burgundyPrimary) 0.20f else 0.28f) else 0.85f
                val rx0 = tx + cos(a0) * umbR; val rz0 = tz + sin(a0) * umbR
                val rx1 = tx + cos(a1) * umbR; val rz1 = tz + sin(a1) * umbR
                val mx0 = tx + cos(a0) * (umbR * 0.05f); val mz0 = tz + sin(a0) * (umbR * 0.05f)
                val mx1 = tx + cos(a1) * (umbR * 0.05f); val mz1 = tz + sin(a1) * (umbR * 0.05f)
                m.addQuad(
                    MatId.CANVAS_COLOR,
                    rx0, umbY, rz0, rx1, umbY, rz1,
                    mx1, umbY + 0.76f, mz1, mx0, umbY + 0.76f, mz0,
                    0f, 0f, 1f, 1f, ur, ug, ub, CustomWorldMat.RALLY_VELVET_DAMASK
                )
                // Scalloped hanging valance around umbrella edge
                m.addQuad(
                    MatId.CANVAS_COLOR,
                    rx0, umbY - 0.24f, rz0, rx1, umbY - 0.24f, rz1,
                    rx1, umbY, rz1, rx0, umbY, rz0,
                    0f, 0f, 1f, 1f, ur * 0.92f, ug * 0.92f, ub * 0.92f, CustomWorldMat.RALLY_VELVET_DAMASK
                )
            }
            m.addSphere(MatId.CANVAS_COLOR, tx, umbY + 0.82f, tz, 0.12f, 0.12f, 0.12f, 4, 6, 0.96f, 0.80f, 0.28f, CustomWorldMat.PALACE_GOLD)
        }
    }

    // =========================================================================
    // 3. SCULPTED OCTAGONAL STONE ROTISSERIE HEARTH, WINE-CASK FOUNTAIN & WAGON
    // =========================================================================
    fun buildRotisserieHearthFountainAndWagon(m: ArsenalMeshBuilder) {
        // A. Octagonal Dressed-Stone Rotisserie Firepit (FIREPIT_X = 4.2, FIREPIT_Z = 6.6 — 1:1 with SmelterFireRenderer!)
        run {
            val fx = WorldTavernBuilder.FIREPIT_X
            val fz = WorldTavernBuilder.FIREPIT_Z
            val fy = m.gy(fx, fz)
            m.addShadowQuad(fx, fz, 2.35f, 2.35f, 0.34f)
            // Stepped octagonal ashlar stone hearth + carved limestone coping rim
            m.addCylinder(MatId.STONE_LIGHT, fx, fy - 0.08f, fz, 1.72f, 1.62f, 0.24f, 8, 0.88f, 0.85f, 0.79f, CustomWorldMat.FORTRESS_ASHLAR)
            m.addCylinder(MatId.STONE_LIGHT, fx, fy + 0.14f, fz, 1.48f, 1.40f, 0.44f, 8, 0.84f, 0.80f, 0.74f, CustomWorldMat.FORTRESS_ASHLAR, capTop = false)
            m.addCylinder(MatId.STONE_LIGHT, fx, fy + 0.56f, fz, 1.50f, 1.46f, 0.10f, 8, 0.95f, 0.92f, 0.86f, CustomWorldMat.PALACE_LIMESTONE, capTop = false)
            // Glowing recessed ember & charcoal bed (`SMELTER_MOLTEN`)
            m.addCylinder(MatId.WALL_BRICK, fx, fy + 0.22f, fz, 1.18f, 1.06f, 0.22f, 10, 1.0f, 0.88f, 0.66f, CustomWorldMat.SMELTER_MOLTEN)
            // Twin ornate forged-iron spit stanchions + hand-crank wheel + turning skewer
            for (sx in floatArrayOf(fx - 1.62f, fx + 1.62f)) {
                m.addCylinder(MatId.CANVAS_COLOR, sx, fy - 0.04f, fz, 0.07f, 0.055f, 1.62f, 6, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON)
                m.addSphere(MatId.CANVAS_COLOR, sx, fy + 1.62f, fz, 0.09f, 0.09f, 0.09f, 3, 6, 0.94f, 0.78f, 0.28f, CustomWorldMat.PALACE_GOLD)
            }
            m.addBeam(MatId.CANVAS_COLOR, fx - 1.88f, fy + 1.44f, fz, fx + 1.98f, fy + 1.44f, fz, 0.040f, 0.040f, 6, 0.28f, 0.30f, 0.34f, CustomWorldMat.SMELTER_IRON, capEnds = true)
            // Sculpted golden-brown roast suspended over the hearth coals
            m.addSphere(MatId.TIMBER_BARN, fx, fy + 1.44f, fz, 0.56f, 0.32f, 0.34f, 4, 8, 0.68f, 0.38f, 0.16f)
            // 3 Upended Iron-Hooped Oak Cask Standing-Tables around the warm hearth
            for (bt in arrayOf(floatArrayOf(fx - 2.65f, fz - 1.75f), floatArrayOf(fx + 2.85f, fz - 1.45f), floatArrayOf(fx + 0.55f, fz + 2.85f))) {
                val byT = m.gy(bt[0], bt[1])
                addOakAleCask(m, bt[0], byT, bt[1], rad = 0.46f, h = 1.06f, withBrassTap = false)
                addBeerStein(m, bt[0] + 0.14f, byT + 1.06f, bt[1] - 0.10f, 0.95f)
            }
        }

        // B. Tiered Carved Limestone Wine-Cask Courtyard Fountain (East Courtyard at +12.2, +6.2)
        run {
            val fx = 12.2f; val fz = 6.2f
            val fy = m.gy(fx, fz)
            m.addShadowQuad(fx, fz, 2.75f, 2.75f, 0.36f)
            // Octagonal carved limestone stepped apron & outer basin wall
            m.addCylinder(MatId.STONE_LIGHT, fx, fy - 0.10f, fz, 2.55f, 2.48f, 0.22f, 8, 0.92f, 0.89f, 0.84f, CustomWorldMat.FORTRESS_ASHLAR)
            for (k in 0 until 8) {
                val a0 = k * (TWO_PI / 8f); val a1 = (k + 1) * (TWO_PI / 8f)
                val am = (a0 + a1) * 0.5f
                val rWall = 2.08f
                val wx = fx + cos(am) * rWall; val wz = fz + sin(am) * rWall
                m.addRotatedBox(MatId.STONE_LIGHT, wx, fy + 0.10f, wz, 1.72f, 0.78f, 0.34f, -am + (PI * 0.5).toFloat(), 0.94f, 0.91f, 0.86f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
                m.addRotatedBox(MatId.STONE_LIGHT, wx, fy + 0.88f, wz, 1.80f, 0.12f, 0.44f, -am + (PI * 0.5).toFloat(), 0.97f, 0.94f, 0.89f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            }
            // Real rippling fountain water surface (`addWaterQuad`)!
            m.addWaterQuad(fx, fy + 0.72f, fz, 1.82f, 1.82f)
            // Central fluted limestone pedestal + sculpted Bronze Wine Cask & Gilded Chalice Finial!
            m.addCylinder(MatId.STONE_LIGHT, fx, fy + 0.10f, fz, 0.72f, 0.54f, 1.48f, 8, 0.95f, 0.92f, 0.87f, CustomWorldMat.PALACE_LIMESTONE)
            m.addCylinder(MatId.STONE_LIGHT, fx, fy + 1.56f, fz, 0.96f, 1.12f, 0.26f, 10, 0.96f, 0.93f, 0.88f, CustomWorldMat.PALACE_LIMESTONE)
            m.addCylinder(MatId.CANVAS_COLOR, fx, fy + 1.82f, fz, 0.44f, 0.48f, 0.46f, 10, 0.82f, 0.52f, 0.24f, CustomWorldMat.RALLY_BRONZE_RELIEF, capTop = false)
            m.addCylinder(MatId.CANVAS_COLOR, fx, fy + 2.28f, fz, 0.48f, 0.42f, 0.46f, 10, 0.86f, 0.56f, 0.26f, CustomWorldMat.RALLY_BRONZE_RELIEF)
            m.addCylinder(MatId.CANVAS_COLOR, fx, fy + 2.74f, fz, 0.12f, 0.34f, 0.48f, 10, 0.96f, 0.80f, 0.28f, CustomWorldMat.PALACE_GOLD)
            // Timber horse hitching rail east of fountain
            val hy = m.gy(15.8f, 6.2f)
            m.addCylinder(MatId.TIMBER_DARK, 15.8f, hy - 0.06f, 4.4f, 0.09f, 0.08f, 1.24f, 6, 0.40f, 0.26f, 0.17f)
            m.addCylinder(MatId.TIMBER_DARK, 15.8f, hy - 0.06f, 8.0f, 0.09f, 0.08f, 1.24f, 6, 0.40f, 0.26f, 0.17f)
            m.addBeam(MatId.TIMBER_BARN, 15.8f, hy + 1.12f, 4.25f, 15.8f, hy + 1.12f, 8.15f, 0.075f, 0.075f, 6, 0.68f, 0.48f, 0.28f, capEnds = true)
        }

        // C. Authentic 4-Wheeled Spoked Brewer's Dray Wagon parked in SE Delivery Bay (+11.2, +11.4)!
        run {
            val wx = 11.2f; val wz = 11.4f
            val deckY = m.addEuropeanCargoWagonChassis(wx, wz, blanketR = 0.72f, blanketG = 0.16f, blanketB = 0.18f)
            // 6 iron-hooped Oak Beer Casks strapped neatly onto the staked dray bed!
            for (bx in floatArrayOf(wx - 1.22f, wx - 0.38f, wx + 0.46f)) {
                for (bz in floatArrayOf(wz - 0.38f, wz + 0.38f)) {
                    addOakAleCask(m, bx, deckY, bz, rad = 0.36f, h = 0.84f, withBrassTap = false)
                }
            }
        }
    }

    /** Sculpted 3D iron-hooped oak ale cask with optional brass spigot tap. */
    fun addOakAleCask(
        m: ArsenalMeshBuilder,
        cx: Float, yBot: Float, cz: Float,
        rad: Float = 0.48f, h: Float = 1.12f,
        withBrassTap: Boolean = false
    ) {
        m.addCylinder(MatId.TIMBER_BARN, cx, yBot, cz, rad * 0.88f, rad, h * 0.5f, 10, 0.72f, 0.49f, 0.28f, capTop = false)
        m.addCylinder(MatId.TIMBER_BARN, cx, yBot + h * 0.5f, cz, rad, rad * 0.88f, h * 0.5f, 10, 0.75f, 0.52f, 0.30f)
        m.addCylinder(MatId.CANVAS_COLOR, cx, yBot + h * 0.20f, cz, rad * 0.97f, rad * 0.99f, 0.07f, 10, 0.24f, 0.26f, 0.30f, CustomWorldMat.SMELTER_IRON, capTop = false)
        m.addCylinder(MatId.CANVAS_COLOR, cx, yBot + h * 0.74f, cz, rad * 0.99f, rad * 0.97f, 0.07f, 10, 0.24f, 0.26f, 0.30f, CustomWorldMat.SMELTER_IRON, capTop = false)
        if (withBrassTap) {
            m.addBeam(MatId.CANVAS_COLOR, cx, yBot + h * 0.30f, cz + rad * 0.92f, cx, yBot + h * 0.28f, cz + rad * 1.24f, 0.025f, 0.022f, 5, 0.95f, 0.79f, 0.28f, CustomWorldMat.PALACE_GOLD, capEnds = true)
        }
    }

    /** Golden foaming beer stein with snowy foam crown & handle. */
    fun addBeerStein(m: ArsenalMeshBuilder, cx: Float, yBot: Float, cz: Float, scale: Float = 1.0f) {
        m.addCylinder(MatId.CANVAS_COLOR, cx, yBot, cz, 0.095f * scale, 0.088f * scale, 0.22f * scale, 7, 0.94f, 0.74f, 0.22f, CustomWorldMat.PALACE_GOLD)
        m.addSphere(MatId.WALL_CREAM, cx, yBot + 0.23f * scale, cz, 0.105f * scale, 0.06f * scale, 0.105f * scale, 3, 6, 0.99f, 0.98f, 0.93f)
    }
}
