package com.example.anno3d

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Ultra-Precision Sculptural & Architectural Detail Builders for the Anno 1800 Grand Troop Rally Point.
 *
 * Modularized helper object providing museum-grade Renaissance/Baroque 3D focal elements:
 * - Fluted Corinthian columns with Attic bases & chased bronze capitals
 * - 3D sculpted Gilded Imperial Eagle crest with multi-tier spread wings
 * - Sculpted Recumbent Baroque Stone Guardian Lions with bronze orbs
 * - Classical Bronze-Inlaid Obelisk Parade Lamp Standards & Wrought-Iron Avenue Lanterns
 * - Polished Bronze Field Cannon on a 12-spoke gun carriage with rammer & sponge
 * - Full Renaissance Plate-Armor Inspection Mannequin, Regimental Drum/Bugle & Yew Longbow Stands
 * - Grand Marshal's Command Pavilion Interior (topographic 3D war-map table, brass candelabra,
 *   lion-claw velvet throne, 3-panel heraldic tapestry, draped kettledrums & brass field spyglass)
 * - Formal Trimmed European Boxwood Border Hedges
 */
internal object WorldRallyPointDetails {

    /** Classical fluted column with square plinth, torus Attic base, 8 vertical flutes & chased bronze Corinthian capital. */
    fun addFlutedCorinthianColumn(
        m: RallyMeshBuilder,
        cx: Float, baseY: Float, cz: Float,
        radius: Float, totalH: Float,
        isTimberShaft: Boolean = false
    ) {
        val plinthH = (totalH * 0.075f).coerceIn(0.14f, 0.30f)
        val torusH = (totalH * 0.045f).coerceIn(0.08f, 0.16f)
        val capH = (totalH * 0.11f).coerceIn(0.24f, 0.44f)
        val shaftH = (totalH - plinthH - torusH - capH).coerceAtLeast(0.4f)
        val shaftY0 = baseY + plinthH + torusH

        // Square molded limestone plinth & double-torus Attic base
        m.addBox(MatId.STONE_LIGHT, cx, baseY, cz, radius * 2.75f, plinthH, radius * 2.75f, 0.92f, 0.90f, 0.85f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
        m.addCylinder(MatId.STONE_LIGHT, cx, baseY + plinthH, cz, radius * 1.38f, radius * 1.18f, torusH * 0.55f, 12, 0.96f, 0.94f, 0.89f, CustomWorldMat.PALACE_LIMESTONE)
        m.addCylinder(MatId.CANVAS_COLOR, cx, baseY + plinthH + torusH * 0.55f, cz, radius * 1.22f, radius * 1.08f, torusH * 0.45f, 12, 0.98f, 0.84f, 0.34f, CustomWorldMat.RALLY_BRONZE_RELIEF)

        // Core entasis shaft + 8 protruding classical flute ribs catching crisp raking sunlight
        val rTop = radius * 0.88f
        if (isTimberShaft) {
            m.addCylinder(MatId.TIMBER_DARK, cx, shaftY0, cz, radius, rTop, shaftH, 12, 0.84f, 0.72f, 0.58f)
        } else {
            m.addCylinder(MatId.STONE_LIGHT, cx, shaftY0, cz, radius, rTop, shaftH, 12, 0.95f, 0.93f, 0.88f, CustomWorldMat.PALACE_LIMESTONE)
        }
        val flutes = 8
        for (k in 0 until flutes) {
            val a = k * (PI.toFloat() * 2f / flutes)
            val ca = cos(a); val sa = sin(a)
            val ribR = radius * 0.17f
            if (isTimberShaft) {
                m.addBeam(
                    MatId.TIMBER_BARN,
                    cx + ca * (radius * 0.92f), shaftY0 + 0.04f, cz + sa * (radius * 0.92f),
                    cx + ca * (rTop * 0.92f), shaftY0 + shaftH - 0.04f, cz + sa * (rTop * 0.92f),
                    ribR, ribR * 0.88f, 5, 0.76f, 0.64f, 0.48f
                )
            } else {
                m.addBeam(
                    MatId.STONE_LIGHT,
                    cx + ca * (radius * 0.92f), shaftY0 + 0.04f, cz + sa * (radius * 0.92f),
                    cx + ca * (rTop * 0.92f), shaftY0 + shaftH - 0.04f, cz + sa * (rTop * 0.92f),
                    ribR, ribR * 0.88f, 5, 0.98f, 0.96f, 0.91f, CustomWorldMat.PALACE_LIMESTONE
                )
            }
        }

        // Chased bronze astragal collar, flared Corinthian acanthus bell & molded limestone abacus
        val capY = shaftY0 + shaftH
        m.addCylinder(MatId.CANVAS_COLOR, cx, capY - 0.04f, cz, rTop * 1.15f, rTop * 1.15f, 0.07f, 12, 1.00f, 0.86f, 0.36f, CustomWorldMat.RALLY_BRONZE_RELIEF)
        m.addCylinder(MatId.CANVAS_COLOR, cx, capY + 0.03f, cz, rTop * 1.06f, rTop * 1.56f, capH * 0.68f, 12, 1.00f, 0.86f, 0.36f, CustomWorldMat.RALLY_BRONZE_RELIEF)
        // 4 corner volute scrolls on the Corinthian capital
        for (vc in 0 until 4) {
            val va = (PI.toFloat() * 0.25f) + vc * (PI.toFloat() * 0.5f)
            m.addSphere(
                MatId.CANVAS_COLOR,
                cx + cos(va) * (rTop * 1.48f), capY + capH * 0.62f, cz + sin(va) * (rTop * 1.48f),
                radius * 0.28f, radius * 0.24f, radius * 0.28f, 4, 6,
                1.02f, 0.88f, 0.38f, CustomWorldMat.RALLY_BRONZE_RELIEF
            )
        }
        m.addBox(MatId.STONE_LIGHT, cx, capY + capH * 0.70f, cz, radius * 2.85f, capH * 0.30f, radius * 2.85f, 0.97f, 0.95f, 0.90f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
    }

    /** 3D Sculpted Baroque Gilded Imperial Eagle perched atop a laurel-wreathed orb with spread layered wings. */
    fun addImperialEagleCrest(m: RallyMeshBuilder, cx: Float, baseY: Float, cz: Float, scale: Float = 1.0f) {
        val s = scale
        // Molded stone & chased bronze pedestal + imperial orb + laurel wreath ring
        m.addTaperedBox(MatId.STONE_LIGHT, cx, baseY, cz, 1.42f * s, 0.92f * s, 1.04f * s, 0.68f * s, 0.42f * s, 0.96f, 0.94f, 0.89f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
        m.addCylinder(MatId.CANVAS_COLOR, cx, baseY + 0.42f * s, cz, 0.46f * s, 0.34f * s, 0.16f * s, 12, 1.00f, 0.86f, 0.34f, CustomWorldMat.RALLY_BRONZE_RELIEF)
        m.addSphere(MatId.CANVAS_COLOR, cx, baseY + 0.82f * s, cz, 0.32f * s, 0.32f * s, 0.32f * s, 6, 10, 1.02f, 0.88f, 0.38f, CustomWorldMat.RALLY_BRONZE_RELIEF)

        // Sculpted Eagle torso, proud chest, talons, neck, crowned head & hooked beak facing North (-Z)
        val bodyY = baseY + 1.38f * s
        m.addSphere(MatId.CANVAS_COLOR, cx, bodyY, cz, 0.28f * s, 0.40f * s, 0.24f * s, 6, 10, 1.02f, 0.87f, 0.36f, CustomWorldMat.RALLY_BRONZE_RELIEF)
        // Clutched talons gripping the orb
        for (side in floatArrayOf(-1f, 1f)) {
            m.addBeam(MatId.CANVAS_COLOR, cx + side * 0.12f * s, bodyY - 0.30f * s, cz, cx + side * 0.18f * s, baseY + 0.98f * s, cz - 0.08f * s, 0.055f * s, 0.042f * s, 5, 1.00f, 0.84f, 0.32f, CustomWorldMat.RALLY_BRONZE_RELIEF)
        }
        // Proud neck & head + hooked beak + imperial mini-crown
        m.addCylinder(MatId.CANVAS_COLOR, cx, bodyY + 0.30f * s, cz - 0.04f * s, 0.14f * s, 0.11f * s, 0.26f * s, 8, 1.02f, 0.88f, 0.36f, CustomWorldMat.RALLY_BRONZE_RELIEF)
        m.addSphere(MatId.CANVAS_COLOR, cx, bodyY + 0.62f * s, cz - 0.06f * s, 0.14f * s, 0.14f * s, 0.16f * s, 5, 8, 1.04f, 0.90f, 0.38f, CustomWorldMat.RALLY_BRONZE_RELIEF)
        m.addBeam(MatId.CANVAS_COLOR, cx, bodyY + 0.62f * s, cz - 0.18f * s, cx, bodyY + 0.56f * s, cz - 0.38f * s, 0.065f * s, 0.014f * s, 5, 1.05f, 0.90f, 0.36f, CustomWorldMat.RALLY_BRONZE_RELIEF)
        m.addCylinder(MatId.CANVAS_COLOR, cx, bodyY + 0.74f * s, cz - 0.05f * s, 0.11f * s, 0.15f * s, 0.13f * s, 8, 1.06f, 0.92f, 0.40f, CustomWorldMat.RALLY_BRONZE_RELIEF)

        // Fanned sculpted tail feathers
        for (tf in -2..2) {
            val tx = cx + tf * 0.11f * s
            m.addBeam(MatId.CANVAS_COLOR, cx + tf * 0.04f * s, bodyY - 0.14f * s, cz + 0.12f * s, tx, bodyY - 0.56f * s, cz + 0.34f * s, 0.06f * s, 0.025f * s, 5, 0.98f, 0.82f, 0.30f, CustomWorldMat.RALLY_BRONZE_RELIEF)
        }

        // Majestic spread Baroque wings (upper arched wing-arm + 6 fanned sculpted feather blades per wing!)
        for (side in floatArrayOf(-1f, 1f)) {
            // Sweeping upper wing crest
            m.addBeam(
                MatId.CANVAS_COLOR,
                cx + side * 0.22f * s, bodyY + 0.24f * s, cz,
                cx + side * 0.88f * s, bodyY + 0.68f * s, cz + 0.06f * s,
                0.11f * s, 0.085f * s, 6, 1.04f, 0.89f, 0.38f, CustomWorldMat.RALLY_BRONZE_RELIEF, capEnds = true
            )
            m.addBeam(
                MatId.CANVAS_COLOR,
                cx + side * 0.88f * s, bodyY + 0.68f * s, cz + 0.06f * s,
                cx + side * 1.66f * s, bodyY + 0.56f * s, cz + 0.14f * s,
                0.085f * s, 0.036f * s, 6, 1.04f, 0.89f, 0.38f, CustomWorldMat.RALLY_BRONZE_RELIEF, capEnds = true
            )
            // 6 layered primary & secondary sculpted wing feathers fanning downwards
            for (f in 0 until 6) {
                val ft = f / 5f
                val rootX = cx + side * (0.34f + ft * 1.12f) * s
                val rootY = bodyY + (0.28f + sin(ft * PI.toFloat()) * 0.36f) * s
                val tipX = cx + side * (0.58f + ft * 1.24f) * s
                val tipY = bodyY + (-0.36f + ft * 0.72f) * s
                val zOff = (0.04f + ft * 0.10f) * s
                m.addBeam(
                    MatId.CANVAS_COLOR,
                    rootX, rootY, cz + zOff,
                    tipX, tipY, cz + zOff + 0.06f * s,
                    (0.095f - ft * 0.02f) * s, 0.022f * s, 5,
                    1.00f, 0.85f, 0.34f, CustomWorldMat.RALLY_BRONZE_RELIEF, capEnds = true
                )
            }
        }
    }

    /** Sculpted Recumbent Baroque Stone Guardian Lion resting on a carved ashlar plinth with a bronze imperial orb. */
    fun addSculptedHeraldicLion(
        m: RallyMeshBuilder,
        cx: Float, baseY: Float, cz: Float,
        facingRotY: Float,
        scale: Float = 1.0f
    ) {
        val s = scale
        val cs = cos(facingRotY); val sn = sin(facingRotY)
        fun pt(lx: Float, ly: Float, lz: Float) = floatArrayOf(cx + lx * cs - lz * sn, baseY + ly, cz + lx * sn + lz * cs)

        // Two-tier carved limestone pedestal with chased bronze frieze plaque
        m.addTaperedBox(MatId.STONE_LIGHT, cx, baseY, cz, 1.32f * s, 1.98f * s, 1.12f * s, 1.76f * s, 0.34f * s, 0.84f, 0.82f, 0.78f, 0.52f, CustomWorldMat.FORTRESS_PLINTH, facingRotY)
        m.addBox(MatId.STONE_LIGHT, cx, baseY + 0.34f * s, cz, 1.06f * s, 0.56f * s, 1.66f * s, 0.92f, 0.90f, 0.85f, 0.52f, CustomWorldMat.FORTRESS_ASHLAR, facingRotY)
        m.addBox(MatId.STONE_LIGHT, cx, baseY + 0.90f * s, cz, 1.18f * s, 0.14f * s, 1.80f * s, 0.96f, 0.94f, 0.89f, 0.55f, CustomWorldMat.PALACE_LIMESTONE, facingRotY)
        // Recessed front bronze crest plaque on plinth
        val plq = pt(0f, 0.44f * s, 0.84f * s)
        m.addBox(MatId.CANVAS_COLOR, plq[0], plq[1], plq[2], 0.52f * s, 0.34f * s, 0.06f * s, 0.98f, 0.84f, 0.34f, 0.6f, CustomWorldMat.RALLY_BRONZE_RELIEF, facingRotY)

        val lY = 1.04f * s
        // Muscular crouched hindquarters, barrel torso & proud raised chest
        val hip = pt(0f, lY + 0.28f * s, -0.36f * s)
        val chest = pt(0f, lY + 0.46f * s, 0.16f * s)
        m.addSphere(MatId.STONE_LIGHT, hip[0], hip[1], hip[2], 0.30f * s, 0.28f * s, 0.40f * s, 6, 10, 0.95f, 0.93f, 0.87f, CustomWorldMat.PALACE_LIMESTONE)
        m.addSphere(MatId.STONE_LIGHT, chest[0], chest[1], chest[2], 0.33f * s, 0.36f * s, 0.34f * s, 6, 10, 0.97f, 0.95f, 0.89f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBeam(MatId.STONE_LIGHT, hip[0], hip[1] + 0.04f * s, hip[2], chest[0], chest[1], chest[2], 0.26f * s, 0.30f * s, 8, 0.95f, 0.93f, 0.87f, CustomWorldMat.PALACE_LIMESTONE)

        // Flowing layered Baroque lion mane & proud sculpted head + muzzle
        val mane = pt(0f, lY + 0.72f * s, 0.30f * s)
        val head = pt(0f, lY + 0.78f * s, 0.46f * s)
        val snout = pt(0f, lY + 0.72f * s, 0.62f * s)
        m.addSphere(MatId.STONE_LIGHT, mane[0], mane[1], mane[2], 0.35f * s, 0.36f * s, 0.32f * s, 6, 10, 0.92f, 0.90f, 0.84f, CustomWorldMat.FORTRESS_ASHLAR)
        m.addSphere(MatId.STONE_LIGHT, head[0], head[1], head[2], 0.22f * s, 0.22f * s, 0.24f * s, 5, 8, 0.98f, 0.96f, 0.90f, CustomWorldMat.PALACE_LIMESTONE)
        m.addSphere(MatId.STONE_LIGHT, snout[0], snout[1], snout[2], 0.13f * s, 0.11f * s, 0.15f * s, 4, 8, 0.96f, 0.94f, 0.88f, CustomWorldMat.PALACE_LIMESTONE)
        // Small sculpted ears
        for (side in floatArrayOf(-1f, 1f)) {
            val ear = pt(side * 0.16f * s, lY + 0.94f * s, 0.40f * s)
            m.addSphere(MatId.STONE_LIGHT, ear[0], ear[1], ear[2], 0.06f * s, 0.08f * s, 0.06f * s, 4, 6, 0.95f, 0.93f, 0.87f, CustomWorldMat.PALACE_LIMESTONE)
        }

        // Extended forelegs & paws — left paw rests proudly atop a chased bronze imperial orb!
        val lSh = pt(-0.22f * s, lY + 0.42f * s, 0.28f * s)
        val lPaw = pt(-0.20f * s, lY + 0.28f * s, 0.68f * s)
        val rSh = pt(0.22f * s, lY + 0.42f * s, 0.28f * s)
        val rPaw = pt(0.22f * s, lY + 0.10f * s, 0.72f * s)
        val orb = pt(-0.20f * s, lY + 0.16f * s, 0.68f * s)
        m.addBeam(MatId.STONE_LIGHT, lSh[0], lSh[1], lSh[2], lPaw[0], lPaw[1], lPaw[2], 0.105f * s, 0.085f * s, 7, 0.96f, 0.94f, 0.88f, CustomWorldMat.PALACE_LIMESTONE, capEnds = true)
        m.addBeam(MatId.STONE_LIGHT, rSh[0], rSh[1], rSh[2], rPaw[0], rPaw[1], rPaw[2], 0.105f * s, 0.085f * s, 7, 0.96f, 0.94f, 0.88f, CustomWorldMat.PALACE_LIMESTONE, capEnds = true)
        m.addSphere(MatId.CANVAS_COLOR, orb[0], orb[1], orb[2], 0.16f * s, 0.16f * s, 0.16f * s, 5, 8, 1.02f, 0.88f, 0.36f, CustomWorldMat.RALLY_BRONZE_RELIEF)
        // Curled sculpted stone tail sweeping around right flank
        val t0 = pt(0f, lY + 0.26f * s, -0.72f * s)
        val t1 = pt(0.32f * s, lY + 0.14f * s, -0.58f * s)
        val t2 = pt(0.36f * s, lY + 0.12f * s, -0.18f * s)
        m.addBeam(MatId.STONE_LIGHT, t0[0], t0[1], t0[2], t1[0], t1[1], t1[2], 0.055f * s, 0.048f * s, 5, 0.92f, 0.90f, 0.85f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBeam(MatId.STONE_LIGHT, t1[0], t1[1], t1[2], t2[0], t2[1], t2[2], 0.048f * s, 0.052f * s, 5, 0.92f, 0.90f, 0.85f, CustomWorldMat.PALACE_LIMESTONE)
        m.addShadowBlob(cx + 0.25f * s, cz + 0.25f * s, 1.15f * s, 1.35f * s)
    }

    /** Classical Bronze-Inlaid Obelisk Parade Lamp Standard framing the central Compass Plaza. */
    fun addParadeObeliskLamp(m: RallyMeshBuilder, lx: Float, lz: Float) {
        val y0 = m.gy(lx, lz) - 0.06f
        // Stepped octagonal granite & limestone plinth
        m.addCylinder(MatId.STONE_LIGHT, lx, y0, lz, 0.64f, 0.56f, 0.28f, 8, 0.84f, 0.82f, 0.78f, CustomWorldMat.FORTRESS_PLINTH)
        m.addBox(MatId.STONE_LIGHT, lx, y0 + 0.28f, lz, 0.74f, 0.72f, 0.74f, 0.94f, 0.92f, 0.87f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
        // Chased bronze heraldic collar & tapered obelisk shaft
        m.addBox(MatId.CANVAS_COLOR, lx, y0 + 1.00f, lz, 0.82f, 0.14f, 0.82f, 1.00f, 0.86f, 0.36f, 0.6f, CustomWorldMat.RALLY_BRONZE_RELIEF)
        m.addTaperedBox(MatId.STONE_LIGHT, lx, y0 + 1.14f, lz, 0.52f, 0.52f, 0.28f, 0.28f, 1.78f, 0.92f, 0.90f, 0.85f, 0.52f, CustomWorldMat.FORTRESS_ASHLAR)
        // Bronze molding band & scrolled iron lantern cradle
        m.addBox(MatId.CANVAS_COLOR, lx, y0 + 2.92f, lz, 0.44f, 0.12f, 0.44f, 1.00f, 0.86f, 0.36f, 0.6f, CustomWorldMat.RALLY_BRONZE_RELIEF)
        // Glowing warm amber lantern glass core surrounded by 4 wrought-iron corner bars
        val lampY = y0 + 3.04f
        m.addCylinder(MatId.CANVAS_COLOR, lx, lampY, lz, 0.17f, 0.22f, 0.46f, 6, 1.20f, 0.88f, 0.34f, CustomWorldMat.SMELTER_MOLTEN)
        for (c in 0 until 4) {
            val a = (PI.toFloat() * 0.25f) + c * (PI.toFloat() * 0.5f)
            val ca = cos(a); val sa = sin(a)
            m.addBeam(MatId.CANVAS_COLOR, lx + ca * 0.21f, lampY, lz + sa * 0.21f, lx + ca * 0.27f, lampY + 0.48f, lz + sa * 0.27f, 0.022f, 0.020f, 4, 0.32f, 0.34f, 0.38f, CustomWorldMat.SMELTER_IRON)
        }
        // Pagoda bronze lantern hood & spire finial
        m.addCylinder(MatId.CANVAS_COLOR, lx, lampY + 0.46f, lz, 0.34f, 0.08f, 0.24f, 8, 1.00f, 0.86f, 0.34f, CustomWorldMat.RALLY_BRONZE_RELIEF)
        m.addCylinder(MatId.CANVAS_COLOR, lx, lampY + 0.70f, lz, 0.048f, 0.008f, 0.32f, 6, 1.04f, 0.90f, 0.38f, CustomWorldMat.RALLY_BRONZE_RELIEF)
        m.addShadowBlob(lx + 0.30f, lz + 0.30f, 0.82f, 0.82f)
    }

    /** Ornate Wrought-Iron & Bronze Street Lamp Post lining the cobblestone parade avenues. */
    fun addAvenueLanternPost(m: RallyMeshBuilder, lx: Float, lz: Float, armDirX: Float = 0f, armDirZ: Float = 0f) {
        val y0 = m.gy(lx, lz) - 0.05f
        m.addCylinder(MatId.STONE_LIGHT, lx, y0, lz, 0.32f, 0.25f, 0.32f, 8, 0.92f, 0.90f, 0.85f, CustomWorldMat.PALACE_LIMESTONE)
        m.addCylinder(MatId.CANVAS_COLOR, lx, y0 + 0.32f, lz, 0.14f, 0.08f, 0.55f, 8, 0.32f, 0.34f, 0.38f, CustomWorldMat.SMELTER_IRON)
        m.addCylinder(MatId.CANVAS_COLOR, lx, y0 + 0.87f, lz, 0.068f, 0.050f, 2.25f, 8, 0.34f, 0.36f, 0.40f, CustomWorldMat.SMELTER_IRON)
        m.addCylinder(MatId.CANVAS_COLOR, lx, y0 + 2.95f, lz, 0.10f, 0.10f, 0.10f, 8, 1.00f, 0.86f, 0.36f, CustomWorldMat.RALLY_BRONZE_RELIEF)
        // Curved bracket arm extending slightly toward avenue center (or centered crown lantern)
        val lanX = lx + armDirX * 0.42f
        val lanZ = lz + armDirZ * 0.42f
        if (armDirX != 0f || armDirZ != 0f) {
            m.addBeam(MatId.CANVAS_COLOR, lx, y0 + 3.05f, lz, lanX, y0 + 3.22f, lanZ, 0.030f, 0.024f, 5, 0.34f, 0.36f, 0.40f, CustomWorldMat.SMELTER_IRON)
            m.addBeam(MatId.CANVAS_COLOR, lx, y0 + 2.74f, lz, lx + armDirX * 0.26f, y0 + 3.12f, lz + armDirZ * 0.26f, 0.022f, 0.020f, 4, 1.00f, 0.86f, 0.36f, CustomWorldMat.RALLY_BRONZE_RELIEF)
            m.addCylinder(MatId.CANVAS_COLOR, lx, y0 + 3.12f, lz, 0.042f, 0.008f, 0.26f, 6, 1.02f, 0.88f, 0.36f, CustomWorldMat.RALLY_BRONZE_RELIEF)
        }
        val ly = y0 + 2.78f
        m.addCylinder(MatId.CANVAS_COLOR, lanX, ly, lanZ, 0.12f, 0.16f, 0.32f, 6, 1.22f, 0.90f, 0.34f, CustomWorldMat.SMELTER_MOLTEN)
        m.addCylinder(MatId.CANVAS_COLOR, lanX, ly + 0.32f, lanZ, 0.22f, 0.05f, 0.14f, 6, 1.00f, 0.86f, 0.36f, CustomWorldMat.RALLY_BRONZE_RELIEF)
        m.addCylinder(MatId.CANVAS_COLOR, lanX, ly - 0.05f, lanZ, 0.14f, 0.06f, 0.06f, 6, 0.34f, 0.36f, 0.40f, CustomWorldMat.SMELTER_IRON)
        m.addShadowBlob(lx + 0.22f, lz + 0.22f, 0.55f, 0.55f)
    }

    /** Museum-grade Polished Bronze Renaissance Field Cannon on a 12-Spoke Oak & Iron Gun Carriage. */
    fun addBronzeFieldCannon(m: RallyMeshBuilder, cx: Float, cz: Float, rotY: Float = 0f) {
        val baseY = m.gy(cx, cz) - 0.04f
        val cs = cos(rotY); val sn = sin(rotY)
        fun pt(lx: Float, ly: Float, lz: Float) = floatArrayOf(cx + lx * cs - lz * sn, baseY + ly, cz + lx * sn + lz * cs)

        // Heavy oak axle + twin 12-spoke iron-rimmed gun wheels!
        val axL = pt(-0.76f, 0.56f, 0.28f)
        val axR = pt( 0.76f, 0.56f, 0.28f)
        m.addBeam(MatId.CANVAS_COLOR, axL[0], axL[1], axL[2], axR[0], axR[1], axR[2], 0.068f, 0.068f, 8, 0.34f, 0.36f, 0.40f, CustomWorldMat.SMELTER_IRON, capEnds = true)
        val wL = pt(-0.68f, 0.56f, 0.28f)
        val wR = pt( 0.68f, 0.56f, 0.28f)
        // Custom rotated spoked wheels (aligned along carriage side!)
        for (wSide in arrayOf(wL, wR)) {
            val rimSegs = 14; val rad = 0.56f; val inR = rad * 0.82f; val ht = 0.07f
            // Hub
            val h0 = pt((if (wSide === wL) -0.68f else 0.68f) - 0.11f, 0.56f, 0.28f)
            val h1 = pt((if (wSide === wL) -0.68f else 0.68f) + 0.11f, 0.56f, 0.28f)
            m.addBeam(MatId.CANVAS_COLOR, h0[0], h0[1], h0[2], h1[0], h1[1], h1[2], 0.13f, 0.13f, 10, 1.00f, 0.86f, 0.34f, CustomWorldMat.RALLY_BRONZE_RELIEF, capEnds = true)
            val wxLocal = if (wSide === wL) -0.68f else 0.68f
            for (i in 0 until rimSegs) {
                val a0 = i * (PI.toFloat() * 2f / rimSegs)
                val a1 = (i + 1) * (PI.toFloat() * 2f / rimSegs)
                val p0 = pt(wxLocal, 0.56f + sin(a0) * rad, 0.28f + cos(a0) * rad)
                val p1 = pt(wxLocal, 0.56f + sin(a1) * rad, 0.28f + cos(a1) * rad)
                m.addBeam(MatId.CANVAS_COLOR, p0[0], p0[1], p0[2], p1[0], p1[1], p1[2], ht, ht, 6, 0.34f, 0.36f, 0.40f, CustomWorldMat.SMELTER_IRON)
                if (i % 2 == 0) {
                    val spEnd = pt(wxLocal, 0.56f + sin(a0) * inR, 0.28f + cos(a0) * inR)
                    m.addBeam(MatId.TIMBER_BARN, wSide[0], wSide[1], wSide[2], spEnd[0], spEnd[1], spEnd[2], 0.030f, 0.024f, 5, 0.86f, 0.74f, 0.58f)
                }
            }
        }

        // Twin angled heavy oak carriage trail cheeks with forged-iron transom bands & elevating wooden quoin wedge
        for (side in floatArrayOf(-1f, 1f)) {
            val cFront = pt(side * 0.26f, 0.80f, 0.44f)
            val cMid = pt(side * 0.28f, 0.64f, -0.32f)
            val cTrail = pt(side * 0.24f, 0.12f, -1.48f)
            m.addBeam(MatId.TIMBER_DARK, cFront[0], cFront[1], cFront[2], cMid[0], cMid[1], cMid[2], 0.11f, 0.105f, 6, 0.78f, 0.64f, 0.48f, capEnds = true)
            m.addBeam(MatId.TIMBER_DARK, cMid[0], cMid[1], cMid[2], cTrail[0], cTrail[1], cTrail[2], 0.105f, 0.088f, 6, 0.76f, 0.62f, 0.46f, capEnds = true)
        }
        // Iron trail transom plate & bronze-rimmed elevating wedge
        val trMid = pt(0f, 0.14f, -1.44f)
        m.addBox(MatId.CANVAS_COLOR, trMid[0], trMid[1] - 0.06f, trMid[2], 0.56f, 0.12f, 0.26f, 0.34f, 0.36f, 0.40f, 0.6f, CustomWorldMat.SMELTER_IRON, rotY)
        val wedge = pt(0f, 0.62f, -0.34f)
        m.addBox(MatId.TIMBER_BARN, wedge[0], wedge[1], wedge[2], 0.36f, 0.16f, 0.44f, 0.84f, 0.70f, 0.52f, 0.6f, rotY = rotY)

        // Tapered Chased Bronze Cannon Barrel (RALLY_BRONZE_RELIEF) with reinforce rings, trunnions, cascabel & dark bore!
        val breech = pt(0f, 0.88f, -0.56f)
        val midBarrel = pt(0f, 0.96f, 0.46f)
        val muzzle = pt(0f, 1.03f, 1.38f)
        m.addBeam(MatId.CANVAS_COLOR, breech[0], breech[1], breech[2], midBarrel[0], midBarrel[1], midBarrel[2], 0.21f, 0.165f, 12, 1.00f, 0.86f, 0.36f, CustomWorldMat.RALLY_BRONZE_RELIEF, capEnds = true)
        m.addBeam(MatId.CANVAS_COLOR, midBarrel[0], midBarrel[1], midBarrel[2], muzzle[0], muzzle[1], muzzle[2], 0.165f, 0.132f, 12, 1.02f, 0.88f, 0.38f, CustomWorldMat.RALLY_BRONZE_RELIEF, capEnds = true)
        // Cascabel pommel knob at breech & flared astragal muzzle ring + dark recessed bore
        val casc = pt(0f, 0.86f, -0.72f)
        m.addSphere(MatId.CANVAS_COLOR, casc[0], casc[1], casc[2], 0.105f, 0.105f, 0.105f, 5, 8, 1.04f, 0.90f, 0.40f, CustomWorldMat.RALLY_BRONZE_RELIEF)
        for (rz in floatArrayOf(-0.46f, 0.08f, 0.62f, 1.32f)) {
            val ry = 0.88f + (rz + 0.56f) / 1.94f * 0.15f
            val rRad = if (rz > 1.2f) 0.168f else (0.22f - (rz + 0.56f) * 0.036f)
            val r0 = pt(0f, ry, rz - 0.04f); val r1 = pt(0f, ry, rz + 0.04f)
            m.addBeam(MatId.CANVAS_COLOR, r0[0], r0[1], r0[2], r1[0], r1[1], r1[2], rRad, rRad, 12, 1.05f, 0.90f, 0.40f, CustomWorldMat.RALLY_BRONZE_RELIEF)
        }
        val bore0 = pt(0f, 1.03f, 1.36f); val bore1 = pt(0f, 1.035f, 1.42f)
        m.addBeam(MatId.CANVAS_COLOR, bore0[0], bore0[1], bore0[2], bore1[0], bore1[1], bore1[2], 0.082f, 0.082f, 10, 0.14f, 0.15f, 0.18f, CustomWorldMat.SMELTER_IRON, capEnds = true)
        // Side bronze trunnions resting in iron carriage cap-squares
        val trL = pt(-0.32f, 0.94f, 0.24f); val trR = pt(0.32f, 0.94f, 0.24f)
        m.addBeam(MatId.CANVAS_COLOR, trL[0], trL[1], trL[2], trR[0], trR[1], trR[2], 0.072f, 0.072f, 8, 1.00f, 0.86f, 0.36f, CustomWorldMat.RALLY_BRONZE_RELIEF, capEnds = true)

        // Oak rammer & wool-head sponge staff resting diagonally beside the gun trail
        val rm0 = pt(0.54f, 0.08f, -1.25f); val rm1 = pt(0.46f, 0.66f, 0.86f)
        m.addBeam(MatId.TIMBER_BARN, rm0[0], rm0[1], rm0[2], rm1[0], rm1[1], rm1[2], 0.026f, 0.024f, 5, 0.88f, 0.76f, 0.56f)
        m.addSphere(MatId.CANVAS_COLOR, rm1[0], rm1[1], rm1[2], 0.078f, 0.078f, 0.11f, 4, 6, 0.95f, 0.92f, 0.84f, CustomWorldMat.RALLY_VELVET_DAMASK)
        m.addShadowBlob(cx + 0.25f, cz + 0.20f, 1.25f, 1.65f)
    }

    /** Full Renaissance Plate-Armor Inspection Stand (steel cuirass, pauldrons, gorget, plumed burgonet & broadsword). */
    fun addArmorCuirassMannequin(
        m: RallyMeshBuilder,
        cx: Float, baseY: Float, cz: Float,
        rotY: Float = 0f,
        plumeR: Float = 0.80f, plumeG: Float = 0.16f, plumeB: Float = 0.16f
    ) {
        val cs = cos(rotY); val sn = sin(rotY)
        fun pt(lx: Float, ly: Float, lz: Float) = floatArrayOf(cx + lx * cs - lz * sn, baseY + ly, cz + lx * sn + lz * cs)

        // Molded oak cross-base & turned central post
        m.addBox(MatId.TIMBER_DARK, cx, baseY, cz, 0.66f, 0.09f, 0.22f, 0.78f, 0.66f, 0.50f, rotY = rotY)
        m.addBox(MatId.TIMBER_DARK, cx, baseY, cz, 0.22f, 0.09f, 0.66f, 0.78f, 0.66f, 0.50f, rotY = rotY)
        m.addCylinder(MatId.TIMBER_DARK, cx, baseY + 0.09f, cz, 0.065f, 0.055f, 1.56f, 8, 0.80f, 0.68f, 0.52f)
        // Crossbar supporting shoulder pauldrons
        val shL = pt(-0.36f, 1.38f, 0f); val shR = pt(0.36f, 1.38f, 0f)
        m.addBeam(MatId.TIMBER_DARK, shL[0], shL[1], shL[2], shR[0], shR[1], shR[2], 0.042f, 0.042f, 6)

        // Sculpted polished steel breastplate cuirass + gilded imperial chest trim + fauld waist lames
        m.addCylinder(MatId.CANVAS_COLOR, cx, baseY + 0.82f, cz, 0.25f, 0.20f, 0.16f, 10, 0.70f, 0.74f, 0.80f, CustomWorldMat.SMELTER_IRON)
        m.addSphere(MatId.CANVAS_COLOR, cx, baseY + 1.20f, cz, 0.25f, 0.30f, 0.19f, 6, 10, 0.78f, 0.82f, 0.88f, CustomWorldMat.SMELTER_IRON)
        // Chased bronze central chest ridge & gorget collar
        val crest = pt(0f, 1.22f, 0.17f)
        m.addBox(MatId.CANVAS_COLOR, crest[0], crest[1] - 0.16f, crest[2], 0.07f, 0.34f, 0.06f, 1.02f, 0.88f, 0.36f, 0.6f, CustomWorldMat.RALLY_BRONZE_RELIEF, rotY)
        m.addCylinder(MatId.CANVAS_COLOR, cx, baseY + 1.46f, cz, 0.18f, 0.13f, 0.11f, 10, 1.00f, 0.86f, 0.36f, CustomWorldMat.RALLY_BRONZE_RELIEF)

        // Articulated steel shoulder pauldrons with bronze trim rims
        for (side in floatArrayOf(-1f, 1f)) {
            val pd = pt(side * 0.29f, 1.38f, 0f)
            m.addSphere(MatId.CANVAS_COLOR, pd[0], pd[1], pd[2], 0.14f, 0.15f, 0.16f, 5, 8, 0.76f, 0.80f, 0.86f, CustomWorldMat.SMELTER_IRON)
        }
        // Crested polished steel burgonet helmet + sweeping velvet-crimson horsehair plume!
        m.addSphere(MatId.CANVAS_COLOR, cx, baseY + 1.72f, cz, 0.155f, 0.175f, 0.175f, 6, 10, 0.80f, 0.84f, 0.90f, CustomWorldMat.SMELTER_IRON)
        m.addBox(MatId.CANVAS_COLOR, cx, baseY + 1.84f, cz, 0.045f, 0.11f, 0.28f, 1.02f, 0.88f, 0.36f, 0.6f, CustomWorldMat.RALLY_BRONZE_RELIEF, rotY)
        val pl0 = pt(0f, 1.92f, -0.02f); val pl1 = pt(0f, 1.76f, -0.32f)
        m.addBeam(MatId.CANVAS_COLOR, pl0[0], pl0[1], pl0[2], pl1[0], pl1[1], pl1[2], 0.085f, 0.036f, 6, plumeR, plumeG, plumeB, CustomWorldMat.RALLY_VELVET_DAMASK, capEnds = true)
    }

    /** Ultra-precision Grand Marshal's Command Pavilion Interior: 3D Relief War-Map Table, Candelabra, Throne, Tapestry, Armor, Spyglass & Draped Kettledrums. */
    fun addMarshalCommandInterior(m: RallyMeshBuilder, deckY: Float, dZ: Float, pW: Float, pHD: Float, pH: Float) {
        val tZ = dZ - 0.35f

        // 1. GRAND CARVED OAK & BRASS TACTICAL WAR-MAP TABLE
        for (lx in floatArrayOf(-1.42f, 1.42f)) {
            for (lz in floatArrayOf(-0.74f, 0.74f)) {
                m.addCylinder(MatId.CANVAS_COLOR, lx, deckY, tZ + lz, 0.13f, 0.10f, 0.14f, 8, 1.00f, 0.86f, 0.36f, CustomWorldMat.RALLY_BRONZE_RELIEF)
                m.addCylinder(MatId.TIMBER_DARK, lx, deckY + 0.14f, tZ + lz, 0.11f, 0.09f, 0.76f, 8, 0.76f, 0.62f, 0.46f)
            }
            m.addBox(MatId.TIMBER_DARK, lx, deckY + 0.24f, tZ, 0.14f, 0.12f, 1.56f, 0.74f, 0.60f, 0.44f)
        }
        m.addBox(MatId.TIMBER_DARK, 0f, deckY + 0.24f, tZ, 2.90f, 0.12f, 0.14f, 0.74f, 0.60f, 0.44f)
        // Beveled oak tabletop with chased bronze perimeter molding
        m.addBox(MatId.TIMBER_BARN, 0f, deckY + 0.88f, tZ, 3.68f, 0.14f, 2.22f, 0.88f, 0.74f, 0.54f)
        m.addBox(MatId.CANVAS_COLOR, 0f, deckY + 0.90f, tZ, 3.74f, 0.06f, 2.28f, 1.00f, 0.86f, 0.36f, 0.6f, CustomWorldMat.RALLY_BRONZE_RELIEF)

        // Unrolled Parchment Campaign Map with 3D Topographic Relief Hills, Mini Citadel & 4 Color-Coded Division Miniatures!
        val mapY = deckY + 1.02f
        m.addBox(MatId.CANVAS_COLOR, 0f, mapY, tZ, 2.94f, 0.036f, 1.62f, 0.97f, 0.92f, 0.79f, 0.65f, CustomWorldMat.RALLY_VELVET_DAMASK)
        // Brass corner scroll weights + rolled parchment dispatch tubes on right flank
        for (wx in floatArrayOf(-1.38f, 1.38f)) {
            for (wz in floatArrayOf(-0.72f, 0.72f)) {
                m.addCylinder(MatId.CANVAS_COLOR, wx, mapY + 0.03f, tZ + wz, 0.065f, 0.052f, 0.08f, 8, 1.02f, 0.88f, 0.36f, CustomWorldMat.RALLY_BRONZE_RELIEF)
            }
        }
        // Miniature 3D sculpted terrain ridge & fort diorama in center of war table
        m.addSphere(MatId.STONE_LIGHT, 0.05f, mapY + 0.05f, tZ - 0.04f, 0.52f, 0.09f, 0.36f, 4, 8, 0.68f, 0.74f, 0.54f)
        m.addBox(MatId.STONE_LIGHT, 0.05f, mapY + 0.09f, tZ - 0.04f, 0.24f, 0.14f, 0.24f, 0.94f, 0.92f, 0.86f, 0.6f, CustomWorldMat.PALACE_LIMESTONE)
        // 4 Color-Coded Miniature Regiment Blocks with Tiny Gold Standard Pins!
        val regs = arrayOf(
            floatArrayOf(-0.78f, -0.26f, 0.82f, 0.17f, 0.16f),
            floatArrayOf( 0.64f, -0.32f, 0.18f, 0.42f, 0.82f),
            floatArrayOf(-0.62f,  0.34f, 0.18f, 0.60f, 0.28f),
            floatArrayOf( 0.76f,  0.26f, 0.74f, 0.18f, 0.32f)
        )
        for (rg in regs) {
            m.addBox(MatId.CANVAS_COLOR, rg[0], mapY + 0.036f, tZ + rg[1], 0.32f, 0.11f, 0.20f, rg[2], rg[3], rg[4], 0.6f, CustomWorldMat.RALLY_VELVET_DAMASK)
            m.addCylinder(MatId.CANVAS_COLOR, rg[0], mapY + 0.14f, tZ + rg[1], 0.016f, 0.012f, 0.22f, 5, 1.02f, 0.88f, 0.36f, CustomWorldMat.RALLY_BRONZE_RELIEF)
            m.addBox(MatId.CANVAS_COLOR, rg[0] + 0.06f, mapY + 0.26f, tZ + rg[1], 0.12f, 0.08f, 0.02f, rg[2], rg[3], rg[4], 0.6f, CustomWorldMat.RALLY_VELVET_DAMASK)
        }
        // Wax-sealed rolled parchment dispatch scroll + brass compass dividers
        m.addBeam(MatId.CANVAS_COLOR, 1.18f, mapY + 0.06f, tZ + 0.14f, 1.56f, mapY + 0.06f, tZ + 0.42f, 0.048f, 0.048f, 8, 0.96f, 0.91f, 0.76f, CustomWorldMat.RALLY_VELVET_DAMASK, capEnds = true)
        m.addSphere(MatId.CANVAS_COLOR, 1.37f, mapY + 0.09f, tZ + 0.28f, 0.042f, 0.026f, 0.042f, 4, 6, 0.84f, 0.14f, 0.14f)

        // 3-Branch Gilded Brass Candelabra on left side of war-map table with warm glowing wax candles!
        val cX = -1.48f; val cZ = tZ - 0.12f
        m.addCylinder(MatId.CANVAS_COLOR, cX, mapY, cZ, 0.14f, 0.045f, 0.10f, 8, 1.02f, 0.88f, 0.36f, CustomWorldMat.RALLY_BRONZE_RELIEF)
        m.addCylinder(MatId.CANVAS_COLOR, cX, mapY + 0.10f, cZ, 0.032f, 0.026f, 0.44f, 6, 1.02f, 0.88f, 0.36f, CustomWorldMat.RALLY_BRONZE_RELIEF)
        for (br in floatArrayOf(-0.18f, 0f, 0.18f)) {
            if (br != 0f) {
                m.addBeam(MatId.CANVAS_COLOR, cX, mapY + 0.40f, cZ, cX, mapY + 0.48f, cZ + br, 0.018f, 0.016f, 5, 1.02f, 0.88f, 0.36f, CustomWorldMat.RALLY_BRONZE_RELIEF)
            }
            val cyCandle = mapY + if (br == 0f) 0.52f else 0.48f
            m.addCylinder(MatId.CANVAS_COLOR, cX, cyCandle, cZ + br, 0.026f, 0.024f, 0.14f, 6, 0.98f, 0.96f, 0.88f)
            m.addSphere(MatId.CANVAS_COLOR, cX, cyCandle + 0.18f, cZ + br, 0.028f, 0.052f, 0.028f, 4, 6, 1.25f, 0.92f, 0.32f, CustomWorldMat.SMELTER_MOLTEN)
        }

        // 2. GRAND MARSHAL'S CARVED VELVET & GILDED BRONZE THRONE-CHAIR
        val thZ = dZ + 1.56f
        m.addBox(MatId.TIMBER_DARK, 0f, deckY, thZ, 1.06f, 0.56f, 0.90f, 0.78f, 0.64f, 0.48f)
        m.addBox(MatId.CANVAS_COLOR, 0f, deckY + 0.56f, thZ, 0.92f, 0.13f, 0.78f, 0.80f, 0.14f, 0.16f, 0.65f, CustomWorldMat.RALLY_VELVET_DAMASK)
        // Carved lion-claw armrests
        for (ax in floatArrayOf(-0.48f, 0.48f)) {
            m.addBox(MatId.TIMBER_DARK, ax, deckY + 0.56f, thZ, 0.12f, 0.32f, 0.86f, 0.78f, 0.64f, 0.48f)
            m.addSphere(MatId.CANVAS_COLOR, ax, deckY + 0.90f, thZ - 0.38f, 0.085f, 0.085f, 0.085f, 4, 7, 1.02f, 0.88f, 0.36f, CustomWorldMat.RALLY_BRONZE_RELIEF)
        }
        // High carved throne backrest with tufted crimson velvet & gilded crown crest
        m.addBox(MatId.TIMBER_DARK, 0f, deckY + 0.56f, thZ + 0.38f, 1.06f, 1.58f, 0.16f, 0.78f, 0.64f, 0.48f)
        m.addBox(MatId.CANVAS_COLOR, 0f, deckY + 0.72f, thZ + 0.30f, 0.80f, 1.22f, 0.08f, 0.78f, 0.14f, 0.16f, 0.70f, CustomWorldMat.RALLY_VELVET_DAMASK)
        m.addSphere(MatId.CANVAS_COLOR, 0f, deckY + 2.24f, thZ + 0.38f, 0.24f, 0.18f, 0.12f, 5, 8, 1.04f, 0.90f, 0.38f, CustomWorldMat.RALLY_BRONZE_RELIEF)
        for (cx in floatArrayOf(-0.50f, 0.50f)) {
            m.addSphere(MatId.CANVAS_COLOR, cx, deckY + 2.18f, thZ + 0.38f, 0.10f, 0.10f, 0.10f, 4, 7, 1.02f, 0.88f, 0.36f, CustomWorldMat.RALLY_BRONZE_RELIEF)
        }

        // 3. 3-PANEL GOLD-BROCADE HERALDIC WALL TAPESTRY HUNG ON PAVILION BACKDROP
        val tapZ = dZ + pHD - 0.18f
        val tapPanels = arrayOf(
            Triple(-2.85f, 1.45f, floatArrayOf(0.18f, 0.39f, 0.76f)),
            Triple( 0.00f, 2.05f, floatArrayOf(0.76f, 0.14f, 0.16f)),
            Triple( 2.85f, 1.45f, floatArrayOf(0.18f, 0.56f, 0.28f))
        )
        for ((tx, tw, col) in tapPanels) {
            m.addBox(MatId.CANVAS_COLOR, tx, deckY + 0.92f, tapZ, tw + 0.18f, pH - 1.38f, 0.05f, 1.00f, 0.86f, 0.36f, 0.6f, CustomWorldMat.RALLY_BRONZE_RELIEF)
            m.addBox(MatId.CANVAS_COLOR, tx, deckY + 1.02f, tapZ - 0.03f, tw, pH - 1.58f, 0.04f, col[0], col[1], col[2], 0.7f, CustomWorldMat.RALLY_VELVET_DAMASK)
            m.addSphere(MatId.CANVAS_COLOR, tx, deckY + 1.98f, tapZ - 0.06f, tw * 0.20f, tw * 0.24f, 0.05f, 5, 8, 1.04f, 0.90f, 0.38f, CustomWorldMat.RALLY_BRONZE_RELIEF)
        }

        // 4. CEREMONIAL RENAISSANCE PLATE-ARMOR STAND (Left Flank) & BRASS FIELD SPYGLASS TRIPOD (Right Flank)
        addArmorCuirassMannequin(m, -3.05f, deckY, dZ + 0.72f, rotY = 0.28f, plumeR = 0.82f, plumeG = 0.15f, plumeB = 0.16f)
        // Brass Field Telescope / Spyglass on Hardwood Tripod facing North across the Parade Ground
        val spX = 3.10f; val spZ = dZ - 0.35f
        for (lg in 0 until 3) {
            val a = lg * (PI.toFloat() * 2f / 3f) + 0.4f
            m.addBeam(MatId.TIMBER_DARK, spX + cos(a) * 0.36f, deckY, spZ + sin(a) * 0.36f, spX, deckY + 1.34f, spZ, 0.026f, 0.022f, 5)
        }
        m.addSphere(MatId.CANVAS_COLOR, spX, deckY + 1.36f, spZ, 0.065f, 0.065f, 0.065f, 4, 6, 1.02f, 0.88f, 0.36f, CustomWorldMat.RALLY_BRONZE_RELIEF)
        m.addBeam(MatId.CANVAS_COLOR, spX, deckY + 1.38f, spZ + 0.34f, spX - 0.06f, deckY + 1.48f, spZ - 0.44f, 0.036f, 0.062f, 8, 1.04f, 0.90f, 0.38f, CustomWorldMat.RALLY_BRONZE_RELIEF, capEnds = true)

        // 5. TWIN EMBOSSED COPPER-AND-CALFSKIN IMPERIAL KETTLEDRUMS WITH DRAPED VELVET APRONS!
        for (drX in floatArrayOf(-4.35f, 4.35f)) {
            val drZ = dZ - 1.08f
            m.addBeam(MatId.TIMBER_DARK, drX - 0.44f, deckY, drZ - 0.36f, drX + 0.44f, deckY + 1.02f, drZ + 0.36f, 0.044f)
            m.addBeam(MatId.TIMBER_DARK, drX + 0.44f, deckY, drZ - 0.36f, drX - 0.44f, deckY + 1.02f, drZ + 0.36f, 0.044f)
            // Hammered bronze kettledrum bowl
            m.addCylinder(MatId.CANVAS_COLOR, drX, deckY + 0.54f, drZ, 0.30f, 0.50f, 0.58f, 14, 0.96f, 0.68f, 0.28f, CustomWorldMat.RALLY_BRONZE_RELIEF)
            // Draped crimson-and-gold velvet damask drum apron skirt
            m.addCylinder(MatId.CANVAS_COLOR, drX, deckY + 0.72f, drZ, 0.53f, 0.52f, 0.38f, 14, 0.78f, 0.14f, 0.16f, CustomWorldMat.RALLY_VELVET_DAMASK, capTop = false)
            m.addCylinder(MatId.CANVAS_COLOR, drX, deckY + 0.68f, drZ, 0.54f, 0.54f, 0.06f, 14, 1.02f, 0.88f, 0.36f, CustomWorldMat.RALLY_BRONZE_RELIEF, capTop = false)
            // Taut ivory calfskin drumhead + crossed oak drumsticks
            m.addCylinder(MatId.CANVAS_COLOR, drX, deckY + 1.12f, drZ, 0.49f, 0.49f, 0.045f, 14, 0.97f, 0.92f, 0.80f)
            m.addBeam(MatId.TIMBER_BARN, drX - 0.28f, deckY + 1.20f, drZ - 0.20f, drX + 0.26f, deckY + 1.20f, drZ + 0.22f, 0.022f, 0.018f, 5)
            m.addBeam(MatId.TIMBER_BARN, drX + 0.28f, deckY + 1.20f, drZ - 0.20f, drX - 0.26f, deckY + 1.20f, drZ + 0.22f, 0.022f, 0.018f, 5)
        }
    }

    /** Ceremonial Regimental Snare Drum & Gleaming Brass Cavalry Bugle on an oak stand (Spearman Sector). */
    fun addRegimentalDrumAndBugleStand(m: RallyMeshBuilder, px: Float, py: Float, pz: Float) {
        // Crossed oak snare drum stand
        m.addBeam(MatId.TIMBER_DARK, px - 0.32f, py, pz - 0.30f, px + 0.30f, py + 0.86f, pz + 0.30f, 0.032f)
        m.addBeam(MatId.TIMBER_DARK, px + 0.32f, py, pz - 0.30f, px - 0.30f, py + 0.86f, pz + 0.30f, 0.032f)
        // Royal sapphire & gold tension-roped regimental drum
        m.addCylinder(MatId.CANVAS_COLOR, px, py + 0.56f, pz, 0.32f, 0.32f, 0.44f, 12, 0.18f, 0.40f, 0.80f, CustomWorldMat.RALLY_VELVET_DAMASK)
        m.addCylinder(MatId.CANVAS_COLOR, px, py + 0.54f, pz, 0.34f, 0.34f, 0.06f, 12, 1.02f, 0.88f, 0.36f, CustomWorldMat.RALLY_BRONZE_RELIEF, capTop = false)
        m.addCylinder(MatId.CANVAS_COLOR, px, py + 0.96f, pz, 0.34f, 0.34f, 0.06f, 12, 1.02f, 0.88f, 0.36f, CustomWorldMat.RALLY_BRONZE_RELIEF, capTop = false)
        m.addCylinder(MatId.CANVAS_COLOR, px, py + 1.00f, pz, 0.31f, 0.31f, 0.03f, 12, 0.97f, 0.93f, 0.82f)
        // Gleaming brass heraldic signal bugle resting diagonally on drumhead
        m.addBeam(MatId.CANVAS_COLOR, px - 0.18f, py + 1.06f, pz - 0.16f, px + 0.22f, py + 1.10f, pz + 0.20f, 0.022f, 0.088f, 8, 1.04f, 0.90f, 0.38f, CustomWorldMat.RALLY_BRONZE_RELIEF, capEnds = true)
    }

    /** Curved Yew Longbow Rack holding 4 strung longbows beside the Archer Company staging pad. */
    fun addArcherLongbowStand(m: RallyMeshBuilder, px: Float, py: Float, pz: Float) {
        m.addBox(MatId.TIMBER_DARK, px, py, pz, 0.62f, 0.12f, 1.68f, 0.78f, 0.66f, 0.50f)
        m.addBox(MatId.TIMBER_DARK, px, py + 0.12f, pz - 0.72f, 0.14f, 1.62f, 0.14f)
        m.addBox(MatId.TIMBER_DARK, px, py + 0.12f, pz + 0.72f, 0.14f, 1.62f, 0.14f)
        m.addBox(MatId.TIMBER_BARN, px, py + 1.38f, pz, 0.12f, 0.12f, 1.56f)
        for (k in 0 until 4) {
            val bz = pz - 0.48f + k * 0.32f
            // Gracefully curved 3-segment laminated yew bow stave + taut linen bowstring
            m.addBeam(MatId.TIMBER_BARN, px + 0.12f, py + 0.16f, bz, px + 0.28f, py + 0.90f, bz, 0.028f, 0.034f, 6, 0.76f, 0.50f, 0.28f)
            m.addBeam(MatId.TIMBER_BARN, px + 0.28f, py + 0.90f, bz, px + 0.12f, py + 1.66f, bz, 0.034f, 0.024f, 6, 0.76f, 0.50f, 0.28f)
            m.addBeam(MatId.CANVAS_COLOR, px + 0.12f, py + 0.16f, bz, px + 0.12f, py + 1.66f, bz, 0.009f, 0.009f, 4, 0.94f, 0.90f, 0.82f)
        }
    }

    /** Formal Trimmed European Boxwood Border Hedge framing the outer perimeter wall base. */
    fun addTrimmedBoxwoodHedge(m: RallyMeshBuilder, x0: Float, z0: Float, x1: Float, z1: Float, lobes: Int = 6) {
        val dx = (x1 - x0) / lobes; val dz = (z1 - z0) / lobes
        for (i in 0 until lobes) {
            val mx = x0 + (i + 0.5f) * dx
            val mz = z0 + (i + 0.5f) * dz
            val my = m.gy(mx, mz) - 0.06f
            val hVar = 0.72f + 0.10f * sin(i * 1.9f)
            m.addSphere(MatId.TREE_LEAVES, mx, my + hVar * 0.55f, mz, 0.68f, hVar * 0.62f, 0.68f, 5, 8, 0.34f, 0.56f, 0.23f)
            m.addSphere(MatId.TREE_LEAVES, mx, my + hVar * 0.82f, mz, 0.52f, hVar * 0.42f, 0.52f, 4, 7, 0.42f, 0.64f, 0.27f)
        }
    }
}
