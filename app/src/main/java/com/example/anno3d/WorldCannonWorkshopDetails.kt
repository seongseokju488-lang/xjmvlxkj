package com.example.anno3d

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Ultra-Precision 18th-Century Royal Bronze Artillery, Vertical Boring Derrick Mill,
 * Reverberatory Melting Furnace, Fortress Proving Gun-Bastion & Munitions Yard
 * for the Anno Cannon Foundry ("아노 대포 제작소").
 */
internal object WorldCannonWorkshopDetails {

    /** Neat 3D Pyramid of Matte-Black Cast-Iron Cannonballs on an oak curb frame (3x3 -> 2x2 -> 1 = 14 balls!). */
    fun addCannonballPyramid(m: ArsenalMeshBuilder, cx: Float, y0: Float, cz: Float, ballR: Float = 0.155f) {
        val spacing = ballR * 2.04f
        val frameW = spacing * 3.18f
        // Chamfered oak base frame with corner iron brackets
        m.addBox(MatId.TIMBER_DARK, cx, y0, cz, frameW, 0.12f, frameW, 0.38f, 0.25f, 0.15f, 0.7f)
        for (sx in floatArrayOf(-1f, 1f)) {
            for (sz in floatArrayOf(-1f, 1f)) {
                m.addBox(
                    MatId.CANVAS_COLOR,
                    cx + sx * (frameW * 0.48f), y0 + 0.01f, cz + sz * (frameW * 0.48f),
                    0.10f, 0.13f, 0.10f, 0.22f, 0.24f, 0.28f, 0.85f, CustomWorldMat.SMELTER_IRON
                )
            }
        }
        val yL0 = y0 + 0.12f + ballR * 0.85f
        for (ix in -1..1) {
            for (iz in -1..1) {
                m.addSphere(MatId.CANVAS_COLOR, cx + ix * spacing, yL0, cz + iz * spacing, ballR, ballR, ballR, 4, 8, 0.18f, 0.20f, 0.25f, CustomWorldMat.SMELTER_IRON)
            }
        }
        val yL1 = yL0 + ballR * 1.44f
        for (ix in floatArrayOf(-0.5f, 0.5f)) {
            for (iz in floatArrayOf(-0.5f, 0.5f)) {
                m.addSphere(MatId.CANVAS_COLOR, cx + ix * spacing, yL1, cz + iz * spacing, ballR, ballR, ballR, 4, 8, 0.20f, 0.22f, 0.27f, CustomWorldMat.SMELTER_IRON)
            }
        }
        val yL2 = yL1 + ballR * 1.44f
        m.addSphere(MatId.CANVAS_COLOR, cx, yL2, cz, ballR, ballR, ballR, 4, 8, 0.23f, 0.25f, 0.30f, CustomWorldMat.SMELTER_IRON)
    }

    /**
     * Museum-Precision 18th-Century Royal Cast-Bronze Cannon Barrel along any 3D axis:
     *  - Sculpted cascabel pommel button, neck & breech ogee fillet
     *  - Vent field, 1st & 2nd reinforce, chased taper & tulip-flared muzzle swell
     *  - 6 crisp raised bronze astragal & fillet moulding bands
     *  - Twin sculpted arched Dolphin Lifting Handles along the upper 2nd reinforce
     *  - Recessed deep-black muzzle bore cavity & brass front foresight bead
     */
    fun addBronzeCannonBarrel(
        m: ArsenalMeshBuilder,
        breechX: Float, breechY: Float, breechZ: Float,
        dirX: Float, dirY: Float, dirZ: Float,
        length: Float = 2.68f,
        breechR: Float = 0.255f,
        muzzleR: Float = 0.162f,
        withDolphins: Boolean = true
    ) {
        val dLen = sqrt(dirX * dirX + dirY * dirY + dirZ * dirZ).coerceAtLeast(1e-5f)
        val dx = dirX / dLen; val dy = dirY / dLen; val dz = dirZ / dLen
        fun px(t: Float) = breechX + dx * length * t
        fun py(t: Float) = breechY + dy * length * t
        fun pz(t: Float) = breechZ + dz * length * t

        // Orthogonal frame (up, side) for sculpted dolphin handles & foresight bead
        var ux = 0f; var uy = 1f; var uz = 0f
        if (kotlin.math.abs(dy) > 0.92f) {
            ux = 0f; uy = 0f; uz = 1f
        }
        var sx = dy * uz - dz * uy
        var sy = dz * ux - dx * uz
        var sz = dx * uy - dy * ux
        val sLen = sqrt(sx * sx + sy * sy + sz * sz).coerceAtLeast(1e-5f)
        sx /= sLen; sy /= sLen; sz /= sLen
        ux = sy * dz - sz * dy
        uy = sz * dx - sx * dz
        uz = sx * dy - sy * dx

        // 1. Cascabel pommel button + tapered neck + breech ogee plate
        m.addSphere(MatId.CANVAS_COLOR, px(-0.088f), py(-0.088f), pz(-0.088f), breechR * 0.42f, breechR * 0.42f, breechR * 0.42f, 5, 10, 0.88f, 0.70f, 0.28f, CustomWorldMat.PALACE_GOLD)
        m.addBeam(MatId.CANVAS_COLOR, px(-0.068f), py(-0.068f), pz(-0.068f), px(-0.025f), py(-0.025f), pz(-0.025f), breechR * 0.26f, breechR * 0.56f, 12, 0.80f, 0.62f, 0.24f, CustomWorldMat.PALACE_GOLD)
        m.addBeam(MatId.CANVAS_COLOR, px(-0.025f), py(-0.025f), pz(-0.025f), px(0.015f), py(0.015f), pz(0.015f), breechR * 0.76f, breechR * 1.04f, 14, 0.86f, 0.68f, 0.27f, CustomWorldMat.PALACE_GOLD, capEnds = true)

        // 2. Vent field -> 1st Reinforce -> 2nd Reinforce -> Chase Taper -> Tulip Muzzle Swell!
        m.addBeam(MatId.CANVAS_COLOR, px(0.01f), py(0.01f), pz(0.01f), px(0.35f), py(0.35f), pz(0.35f), breechR, breechR * 0.91f, 16, 0.80f, 0.62f, 0.24f, CustomWorldMat.PALACE_GOLD, capEnds = true)
        m.addBeam(MatId.CANVAS_COLOR, px(0.35f), py(0.35f), pz(0.35f), px(0.66f), py(0.66f), pz(0.66f), breechR * 0.88f, breechR * 0.75f, 16, 0.83f, 0.65f, 0.26f, CustomWorldMat.PALACE_GOLD)
        m.addBeam(MatId.CANVAS_COLOR, px(0.66f), py(0.66f), pz(0.66f), px(0.90f), py(0.90f), pz(0.90f), breechR * 0.73f, muzzleR * 0.96f, 16, 0.85f, 0.68f, 0.28f, CustomWorldMat.PALACE_GOLD)
        // Tulip muzzle swell flare + beveled muzzle face + deep dark iron bore
        m.addBeam(MatId.CANVAS_COLOR, px(0.895f), py(0.895f), pz(0.895f), px(0.965f), py(0.965f), pz(0.965f), muzzleR * 0.98f, muzzleR * 1.24f, 16, 0.90f, 0.73f, 0.31f, CustomWorldMat.PALACE_GOLD)
        m.addBeam(MatId.CANVAS_COLOR, px(0.965f), py(0.965f), pz(0.965f), px(1.005f), py(1.005f), pz(1.005f), muzzleR * 1.24f, muzzleR * 1.06f, 16, 0.92f, 0.75f, 0.32f, CustomWorldMat.PALACE_GOLD, capEnds = true)
        m.addDisk(MatId.CANVAS_COLOR, px(1.010f), py(1.010f), pz(1.010f), muzzleR * 0.64f, 14, dx, dy, dz, 0.06f, 0.06f, 0.08f)

        // 3. Six crisp raised cast-bronze astragal & fillet mouldings along the barrel
        for (rt in floatArrayOf(0.03f, 0.14f, 0.35f, 0.66f, 0.86f, 0.965f)) {
            val rr = if (rt > 0.92f) muzzleR * 1.28f else breechR * (1.07f - rt * 0.34f)
            m.addBeam(
                MatId.CANVAS_COLOR,
                px(rt - 0.016f), py(rt - 0.016f), pz(rt - 0.016f),
                px(rt + 0.016f), py(rt + 0.016f), pz(rt + 0.016f),
                rr, rr, 16, 0.95f, 0.78f, 0.34f, CustomWorldMat.PALACE_GOLD
            )
        }

        // 4. Sculpted Brass Front Foresight Bead & Vent Touchhole Pan
        val sightH = muzzleR * 1.28f
        m.addSphere(MatId.CANVAS_COLOR, px(0.96f) + ux * sightH, py(0.96f) + uy * sightH, pz(0.96f) + uz * sightH, 0.032f, 0.032f, 0.032f, 3, 6, 0.98f, 0.84f, 0.36f, CustomWorldMat.PALACE_GOLD)
        val ventH = breechR * 1.02f
        m.addSphere(MatId.CANVAS_COLOR, px(0.09f) + ux * ventH, py(0.09f) + uy * ventH, pz(0.09f) + uz * ventH, 0.045f, 0.025f, 0.045f, 3, 6, 0.22f, 0.20f, 0.18f, CustomWorldMat.SMELTER_IRON)

        // 5. Twin Sculpted Arched Bronze Dolphin Lifting Handles on top of the 2nd Reinforce!
        if (withDolphins) {
            val rMid = breechR * 0.80f
            for (side in floatArrayOf(-1f, 1f)) {
                val offS = side * rMid * 0.44f
                val hBase = rMid * 0.88f
                val hArch = rMid * 1.56f
                val xA = px(0.42f) + sx * offS + ux * hBase; val yA = py(0.42f) + sy * offS + uy * hBase; val zA = pz(0.42f) + sz * offS + uz * hBase
                val xM = px(0.51f) + sx * offS + ux * hArch; val yM = py(0.51f) + sy * offS + uy * hArch; val zM = pz(0.51f) + sz * offS + uz * hArch
                val xB = px(0.60f) + sx * offS + ux * hBase; val yB = py(0.60f) + sy * offS + uy * hBase; val zB = pz(0.60f) + sz * offS + uz * hBase
                m.addBeam(MatId.CANVAS_COLOR, xA, yA, zA, xM, yM, zM, 0.032f, 0.036f, 6, 0.94f, 0.76f, 0.30f, CustomWorldMat.PALACE_GOLD)
                m.addBeam(MatId.CANVAS_COLOR, xM, yM, zM, xB, yB, zB, 0.036f, 0.032f, 6, 0.94f, 0.76f, 0.30f, CustomWorldMat.PALACE_GOLD)
            }
        }
    }

    /**
     * Ultra-Detailed Anno 1800 Royal Naval/Siege Bronze Cannon mounted on a 4-Stepped Oak-and-Iron
     * Artillery Carriage with 12-spoke cambered wheels, iron cap-squares, elevating quoin wedge,
     * axle linchpins, transom bolts, and coiled hemp recoil breeching rope!
     */
    fun addDetailedBronzeCannonOnCarriage(
        m: ArsenalMeshBuilder,
        cx: Float, y0: Float, cz: Float,
        facingSouth: Boolean = true
    ) {
        val fz = if (facingSouth) 1f else -1f
        val wheelR = 0.45f
        val axleY = y0 + wheelR + 0.02f
        val cheekHalfSep = 0.34f

        // Twin heavy hardwood axle-trees + 4 twelve-spoke iron-tired artillery wheels + iron linchpins
        for (azOff in floatArrayOf(-0.62f, 0.56f)) {
            val az = cz + azOff * fz
            m.addBeam(MatId.TIMBER_DARK, cx - 0.74f, axleY, az, cx + 0.74f, axleY, az, 0.078f, 0.078f, 8, 0.38f, 0.24f, 0.14f, capEnds = true)
            m.addSpokedWheel(cx - 0.57f, axleY, az, radius = wheelR, alongZAxis = false, spokes = 12)
            m.addSpokedWheel(cx + 0.57f, axleY, az, radius = wheelR, alongZAxis = false, spokes = 12)
            // Forged iron axle-end linchpins
            for (sx in floatArrayOf(-0.70f, 0.70f)) {
                m.addBeam(MatId.CANVAS_COLOR, cx + sx, axleY - 0.10f, az, cx + sx, axleY + 0.12f, az, 0.018f, 0.018f, 4, 0.24f, 0.26f, 0.30f, CustomWorldMat.SMELTER_IRON)
            }
        }

        // Oak bed-frame + front bolster + rear transom + stepped cheeks + forged iron side-straps & eye-bolts!
        m.addBox(MatId.TIMBER_DARK, cx, axleY + 0.04f, cz, cheekHalfSep * 2f + 0.16f, 0.16f, 1.62f, 0.42f, 0.27f, 0.16f, 0.65f)
        m.addBox(MatId.TIMBER_DARK, cx, axleY + 0.18f, cz + 0.56f * fz, cheekHalfSep * 2f - 0.12f, 0.38f, 0.30f, 0.36f, 0.23f, 0.14f, 0.7f)
        for (side in floatArrayOf(-1f, 1f)) {
            val sx = cx + side * cheekHalfSep
            // 4 crisp naval/siege carriage bracket steps
            m.addBox(MatId.TIMBER_BARN, sx, axleY + 0.16f, cz - 0.06f * fz, 0.17f, 0.28f, 1.68f, 0.50f, 0.33f, 0.19f, 0.65f)
            m.addBox(MatId.TIMBER_BARN, sx, axleY + 0.44f, cz + 0.06f * fz, 0.17f, 0.22f, 1.40f, 0.49f, 0.32f, 0.18f, 0.65f)
            m.addBox(MatId.TIMBER_BARN, sx, axleY + 0.66f, cz + 0.22f * fz, 0.17f, 0.18f, 1.04f, 0.48f, 0.31f, 0.18f, 0.65f)
            m.addBox(MatId.TIMBER_BARN, sx, axleY + 0.84f, cz + 0.36f * fz, 0.17f, 0.14f, 0.68f, 0.46f, 0.30f, 0.17f, 0.65f)
            // Forged iron trunnion cap-square + twin vertical strap-bolts + side breeching ring-bolt
            m.addBox(MatId.CANVAS_COLOR, sx, axleY + 0.96f, cz + 0.34f * fz, 0.20f, 0.11f, 0.38f, 0.22f, 0.25f, 0.30f, 0.85f, CustomWorldMat.SMELTER_IRON)
            m.addBox(MatId.CANVAS_COLOR, sx + side * 0.095f, axleY + 0.36f, cz + 0.34f * fz, 0.04f, 0.64f, 0.11f, 0.22f, 0.25f, 0.30f, 0.85f, CustomWorldMat.SMELTER_IRON)
            m.addBox(MatId.CANVAS_COLOR, sx + side * 0.095f, axleY + 0.26f, cz - 0.56f * fz, 0.04f, 0.34f, 0.09f, 0.22f, 0.25f, 0.30f, 0.85f, CustomWorldMat.SMELTER_IRON)
            m.addSphere(MatId.CANVAS_COLOR, sx + side * 0.12f, axleY + 0.56f, cz - 0.18f * fz, 0.055f, 0.055f, 0.055f, 3, 6, 0.24f, 0.27f, 0.32f, CustomWorldMat.SMELTER_IRON)
        }
        // Stool bed + tapered hardwood elevating quoin wedge supporting the breech + brass handle!
        m.addBox(MatId.TIMBER_DARK, cx, axleY + 0.20f, cz - 0.44f * fz, 0.44f, 0.28f, 0.58f, 0.34f, 0.22f, 0.13f, 0.7f)
        m.addTaperedBox(MatId.TIMBER_BARN, cx, axleY + 0.48f, cz - 0.50f * fz, 0.34f, 0.42f, 0.28f, 0.20f, 0.22f, 0.62f, 0.44f, 0.26f, 0.7f)
        // Heavy coiled hemp recoil breeching hawser looping around the cascabel
        m.addBeam(MatId.WHEAT_GOLD, cx - 0.44f, axleY + 0.56f, cz - 0.18f * fz, cx - 0.18f, axleY + 0.82f, cz - 0.94f * fz, 0.042f, 0.042f, 6, 0.74f, 0.62f, 0.42f)
        m.addBeam(MatId.WHEAT_GOLD, cx + 0.44f, axleY + 0.56f, cz - 0.18f * fz, cx + 0.18f, axleY + 0.82f, cz - 0.94f * fz, 0.042f, 0.042f, 6, 0.74f, 0.62f, 0.42f)

        // Cast-bronze cylindrical trunnions + square rimbases seated in the iron cap-squares
        val trunnionY = axleY + 0.98f
        val trunnionZ = cz + 0.34f * fz
        m.addBeam(MatId.CANVAS_COLOR, cx - 0.50f, trunnionY, trunnionZ, cx + 0.50f, trunnionY, trunnionZ, 0.088f, 0.088f, 10, 0.84f, 0.66f, 0.26f, CustomWorldMat.PALACE_GOLD, capEnds = true)
        m.addBeam(MatId.CANVAS_COLOR, cx - 0.31f, trunnionY, trunnionZ, cx + 0.31f, trunnionY, trunnionZ, 0.115f, 0.115f, 10, 0.88f, 0.70f, 0.28f, CustomWorldMat.PALACE_GOLD)

        val elev = 0.112f
        val dirZ = fz * cos(elev)
        val dirY = sin(elev)
        addBronzeCannonBarrel(
            m,
            breechX = cx,
            breechY = trunnionY - dirY * 1.06f + 0.04f,
            breechZ = trunnionZ - dirZ * 1.06f,
            dirX = 0f, dirY = dirY, dirZ = dirZ,
            length = 2.68f, breechR = 0.252f, muzzleR = 0.162f,
            withDolphins = true
        )
        m.addShadowQuad(cx, cz + 0.15f * fz, 1.12f, 1.62f, 0.50f)
    }

    /**
     * SW SECTOR (-10.8, +8.4): Ultra-Precision Exposed 8.8-Meter 2-Tier Heavy Oak Vertical
     * Cannon-Boring Mill Derrick Tower with Interlocking Bull-Gear & Steel Boring Spindle,
     * Brick Reverberatory Melting Furnace (Live 3D Fire!), Molten-Bronze Pouring Launder,
     * Circular Sunken Molten-Bronze Casting Pit (Live 3D Fire!), Sand-Mould Flasks,
     * Stacked Bronze Ingots & Live Ashlar Quenching Water Basin!
     */
    fun buildVerticalBoringTowerAndCastingPit(m: ArsenalMeshBuilder) {
        val bx = -10.8f
        val bz = 8.4f
        val by = m.gy(bx, bz)

        // Heavy stepped fortress-ashlar industrial casting & boring apron
        m.addBox(MatId.STONE_LIGHT, bx, by - 0.16f, bz, 12.8f, 0.32f, 10.6f, 0.78f, 0.76f, 0.73f, 0.45f, CustomWorldMat.FORTRESS_ASHLAR)
        val floorY = by + 0.16f

        // 1. CIRCULAR SUNKEN MOLTEN-BRONZE CASTING PIT (centered at CASTING_PIT_X = -11.4, CASTING_PIT_Z = 8.2)
        val tx = WorldCannonWorkshopBuilder.CASTING_PIT_X
        val tz = WorldCannonWorkshopBuilder.CASTING_PIT_Z
        m.addCylinder(MatId.STONE_LIGHT, tx, floorY, tz, 2.42f, 2.34f, 0.44f, 20, 0.80f, 0.78f, 0.74f, CustomWorldMat.FORTRESS_ASHLAR, capTop = false)
        m.addCylinder(MatId.WALL_BRICK, tx, floorY + 0.40f, tz, 2.36f, 2.26f, 0.14f, 20, 0.74f, 0.38f, 0.28f, CustomWorldMat.SMELTER_BRICK, capTop = false)
        // Outer iron safety curb ring & incandescent molten bronze surface inside the casting pit!
        m.addCylinder(MatId.CANVAS_COLOR, tx, floorY + 0.52f, tz, 2.30f, 2.30f, 0.06f, 20, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON, capTop = false)
        m.addCylinder(MatId.CANVAS_COLOR, tx, floorY + 0.18f, tz, 1.88f, 1.88f, 0.24f, 16, 1.0f, 0.56f, 0.14f, CustomWorldMat.SMELTER_MOLTEN)

        // 2. EXPOSED 8.8m-TALL 2-TIER HEAVY OAK VERTICAL CANNON-BORING DERRICK TOWER directly straddling the pit!
        val colOff = 2.52f
        val tier1Y = floorY + 4.15f
        val tier2Y = floorY + 7.75f
        for (sx in floatArrayOf(-colOff, colOff)) {
            for (sz in floatArrayOf(-colOff, colOff)) {
                // Stone base shoe + battered heavy oak derrick leg + wrought-iron corner gusset straps
                m.addBox(MatId.STONE_LIGHT, tx + sx, floorY, tz + sz, 0.68f, 0.42f, 0.68f, 0.82f, 0.80f, 0.76f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
                m.addBeam(MatId.TIMBER_DARK, tx + sx, floorY + 0.38f, tz + sz, tx + sx * 0.74f, tier2Y, tz + sz * 0.74f, 0.22f, 0.18f, 8, 0.38f, 0.24f, 0.14f, capEnds = true)
                m.addBox(MatId.CANVAS_COLOR, tx + sx * 0.86f, tier1Y - 0.10f, tz + sz * 0.86f, 0.48f, 0.36f, 0.48f, 0.22f, 0.24f, 0.28f, 0.8f, CustomWorldMat.SMELTER_IRON)
            }
        }
        // Mid-tier operator catwalk deck + timber safety guardrails on 3 sides + vertical access ladder!
        val catHalf = colOff * 0.88f
        m.addBox(MatId.TIMBER_BARN, tx, tier1Y, tz - catHalf, catHalf * 2.25f, 0.24f, 0.56f, 0.56f, 0.38f, 0.22f, 0.65f)
        m.addBox(MatId.TIMBER_BARN, tx, tier1Y, tz + catHalf, catHalf * 2.25f, 0.24f, 0.56f, 0.56f, 0.38f, 0.22f, 0.65f)
        m.addBox(MatId.TIMBER_BARN, tx - catHalf, tier1Y, tz, 0.56f, 0.24f, catHalf * 2.25f, 0.56f, 0.38f, 0.22f, 0.65f)
        m.addBox(MatId.TIMBER_BARN, tx + catHalf, tier1Y, tz, 0.56f, 0.24f, catHalf * 2.25f, 0.56f, 0.38f, 0.22f, 0.65f)
        // Timber catwalk handrails + balusters
        for (railY in floatArrayOf(tier1Y + 0.62f, tier1Y + 1.06f)) {
            m.addBeam(MatId.TIMBER_DARK, tx - catHalf, railY, tz - catHalf, tx + catHalf, railY, tz - catHalf, 0.045f, 0.045f, 5, 0.44f, 0.29f, 0.17f)
            m.addBeam(MatId.TIMBER_DARK, tx - catHalf, railY, tz + catHalf, tx + catHalf, railY, tz + catHalf, 0.045f, 0.045f, 5, 0.44f, 0.29f, 0.17f)
            m.addBeam(MatId.TIMBER_DARK, tx - catHalf, railY, tz - catHalf, tx - catHalf, railY, tz + catHalf, 0.045f, 0.045f, 5, 0.44f, 0.29f, 0.17f)
        }
        // Vertical iron-rung access ladder climbing the East face of the derrick to the boring gallery
        val ladX = tx + catHalf + 0.26f
        m.addBeam(MatId.TIMBER_DARK, ladX, floorY, tz - 0.34f, ladX, tier1Y + 0.9f, tz - 0.34f, 0.042f, 0.042f, 5, 0.40f, 0.26f, 0.16f)
        m.addBeam(MatId.TIMBER_DARK, ladX, floorY, tz + 0.34f, ladX, tier1Y + 0.9f, tz + 0.34f, 0.042f, 0.042f, 5, 0.40f, 0.26f, 0.16f)
        for (rIdx in 0..10) {
            val ry = floorY + 0.38f + rIdx * 0.42f
            m.addBeam(MatId.CANVAS_COLOR, ladX, ry, tz - 0.34f, ladX, ry, tz + 0.34f, 0.020f, 0.020f, 4, 0.24f, 0.26f, 0.30f, CustomWorldMat.SMELTER_IRON)
        }
        // Full 2-tier diagonal timber X-bracing on North, West & South faces
        m.addBeam(MatId.TIMBER_BARN, tx - colOff, floorY + 0.35f, tz - colOff, tx + catHalf, tier1Y, tz - catHalf, 0.10f, 0.10f, 5, 0.48f, 0.32f, 0.18f)
        m.addBeam(MatId.TIMBER_BARN, tx + colOff, floorY + 0.35f, tz - colOff, tx - catHalf, tier1Y, tz - catHalf, 0.10f, 0.10f, 5, 0.48f, 0.32f, 0.18f)
        m.addBeam(MatId.TIMBER_BARN, tx - colOff, floorY + 0.35f, tz - colOff, tx - catHalf, tier1Y, tz + catHalf, 0.10f, 0.10f, 5, 0.48f, 0.32f, 0.18f)
        m.addBeam(MatId.TIMBER_BARN, tx - colOff, floorY + 0.35f, tz + colOff, tx - catHalf, tier1Y, tz - catHalf, 0.10f, 0.10f, 5, 0.48f, 0.32f, 0.18f)
        val topHalf = colOff * 0.74f
        m.addBeam(MatId.TIMBER_BARN, tx - catHalf, tier1Y + 0.2f, tz - catHalf, tx + topHalf, tier2Y - 0.1f, tz - topHalf, 0.085f, 0.085f, 5, 0.48f, 0.32f, 0.18f)
        m.addBeam(MatId.TIMBER_BARN, tx + catHalf, tier1Y + 0.2f, tz - catHalf, tx - topHalf, tier2Y - 0.1f, tz - topHalf, 0.085f, 0.085f, 5, 0.48f, 0.32f, 0.18f)

        // Upper Hoist Head Frame + Beveled Verdigris-Copper Hipped Cupola Roof + Golden Finial!
        m.addBox(MatId.TIMBER_DARK, tx, tier2Y - 0.16f, tz, colOff * 1.72f, 0.38f, colOff * 1.72f, 0.36f, 0.23f, 0.14f, 0.7f)
        m.addCone(MatId.ROOF_SLATE, tx, tier2Y + 0.20f, tz, 3.05f, 1.55f, 4, 0.30f, 0.64f, 0.56f, CustomWorldMat.PALACE_MANSARD)
        m.addSphere(MatId.CANVAS_COLOR, tx, tier2Y + 1.82f, tz, 0.18f, 0.18f, 0.18f, 4, 8, 0.94f, 0.76f, 0.28f, CustomWorldMat.PALACE_GOLD)

        // EXPOSED MECHANICAL GEARWORK: Giant Spoked Wooden Bull-Gear Cogwheel + Steel Vertical Boring Spindle!
        val gearY = tier1Y + 2.05f
        m.addCylinder(MatId.TIMBER_BARN, tx, gearY, tz, 1.38f, 1.38f, 0.22f, 16, 0.58f, 0.40f, 0.22f)
        m.addCylinder(MatId.CANVAS_COLOR, tx, gearY + 0.04f, tz, 0.44f, 0.44f, 0.28f, 12, 0.24f, 0.27f, 0.32f, CustomWorldMat.SMELTER_IRON)
        for (c in 0 until 12) {
            val a = c * (2f * PI.toFloat() / 12f)
            m.addBox(MatId.TIMBER_DARK, tx + cos(a) * 1.44f, gearY + 0.04f, tz + sin(a) * 1.44f, 0.14f, 0.16f, 0.14f, 0.38f, 0.24f, 0.14f, 0.8f)
        }
        // Overhead spoked hoist pulley wheel + twin vertical chains + heavy steel boring spindle entering the muzzle!
        m.addSpokedWheel(tx, tier2Y - 0.55f, tz, radius = 0.68f, alongZAxis = true, spokes = 8)
        m.addBeam(MatId.CANVAS_COLOR, tx, tier2Y - 0.55f, tz, tx, floorY + 4.88f, tz, 0.072f, 0.072f, 8, 0.32f, 0.35f, 0.40f, CustomWorldMat.SMELTER_IRON)
        // Twin forged-iron boring-rig clamp guide rings framing the vertically suspended cannon barrel
        for (clampY in floatArrayOf(floorY + 2.25f, floorY + 4.15f)) {
            m.addCylinder(MatId.CANVAS_COLOR, tx, clampY, tz, 0.52f, 0.52f, 0.14f, 12, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON, capTop = false)
            m.addBeam(MatId.CANVAS_COLOR, tx - catHalf, clampY + 0.07f, tz, tx + catHalf, clampY + 0.07f, tz, 0.055f, 0.055f, 5, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON)
        }
        // Vertically suspended gleaming 3.3m Royal Bronze Cannon Barrel (muzzle pointing straight into boring spindle!)
        addBronzeCannonBarrel(
            m,
            breechX = tx, breechY = floorY + 1.55f, breechZ = tz,
            dirX = 0f, dirY = 1f, dirZ = 0f,
            length = 3.25f, breechR = 0.34f, muzzleR = 0.225f,
            withDolphins = true
        )

        // 3. ARCHED BRICK REVERBERATORY MELTING FURNACE + MOLTEN-BRONZE POURING LAUNDER + COAL BUNKER!
        val hx = WorldCannonWorkshopBuilder.FURNACE_X
        val hz = WorldCannonWorkshopBuilder.FURNACE_Z
        // Stepped stone foundation + soot-brick reverberatory hearth chamber reinforced with iron buckstays
        m.addBox(MatId.STONE_LIGHT, hx, floorY, hz, 2.75f, 0.42f, 2.55f, 0.78f, 0.76f, 0.72f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
        m.addBox(MatId.WALL_BRICK, hx, floorY + 0.42f, hz, 2.52f, 1.48f, 2.32f, 0.74f, 0.36f, 0.28f, 0.5f, CustomWorldMat.SMELTER_BRICK)
        // Corner vertical forged-iron buckstay columns + tie-bars
        for (ox in floatArrayOf(-1.28f, 1.28f)) {
            for (oz in floatArrayOf(-1.18f, 1.18f)) {
                m.addBox(MatId.CANVAS_COLOR, hx + ox, floorY + 0.40f, hz + oz, 0.14f, 1.62f, 0.14f, 0.20f, 0.22f, 0.26f, 0.8f, CustomWorldMat.SMELTER_IRON)
            }
        }
        // Vaulted furnace mouth arch facing the Casting Pit (Northeast) + glowing molten bronze core (live 3D fire sits here!)
        m.addBox(MatId.CANVAS_COLOR, hx + 0.96f, floorY + 0.56f, hz - 0.15f, 0.72f, 0.92f, 1.18f, 1.0f, 0.54f, 0.14f, 0.9f, CustomWorldMat.SMELTER_MOLTEN)
        m.addBox(MatId.CANVAS_COLOR, hx + 1.32f, floorY + 1.52f, hz - 0.15f, 0.14f, 0.28f, 1.28f, 0.22f, 0.24f, 0.28f, 0.85f, CustomWorldMat.SMELTER_IRON)
        // Tapered brick furnace hood & 6.8m auxiliary foundry chimney stack (with billowing smoke!)
        m.addTaperedBox(MatId.WALL_BRICK, hx - 0.18f, floorY + 1.90f, hz, 2.30f, 2.15f, 1.02f, 1.02f, 2.35f, 0.72f, 0.36f, 0.28f, 0.5f, CustomWorldMat.SMELTER_BRICK)
        m.addBox(MatId.WALL_BRICK, hx - 0.18f, floorY + 4.25f, hz, 0.98f, 2.55f, 0.98f, 0.70f, 0.35f, 0.27f, 0.5f, CustomWorldMat.SMELTER_BRICK)
        m.addBox(MatId.STONE_LIGHT, hx - 0.18f, floorY + 6.75f, hz, 1.20f, 0.28f, 1.20f, 0.80f, 0.78f, 0.74f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)

        // Glowing Brick-Lined Molten-Bronze Launder Trough pouring from Furnace Mouth directly into the Sunken Casting Pit!
        m.addBeam(MatId.STONE_LIGHT, hx + 1.15f, floorY + 0.62f, hz - 0.35f, tx - 1.55f, floorY + 0.44f, tz + 1.40f, 0.30f, 0.28f, 6, 0.74f, 0.72f, 0.68f, CustomWorldMat.FORTRESS_ASHLAR)
        m.addBeam(MatId.CANVAS_COLOR, hx + 1.15f, floorY + 0.78f, hz - 0.35f, tx - 1.45f, floorY + 0.58f, tz + 1.32f, 0.15f, 0.14f, 6, 1.0f, 0.62f, 0.16f, CustomWorldMat.SMELTER_MOLTEN)

        // Timber coal-bunker crib piled with glossy black foundry coal (West of furnace)
        m.addBox(MatId.TIMBER_DARK, hx - 0.4f, floorY, hz - 3.05f, 1.90f, 0.72f, 1.55f, 0.38f, 0.25f, 0.15f, 0.7f)
        m.addSphere(MatId.CANVAS_COLOR, hx - 0.4f, floorY + 0.74f, hz - 3.05f, 0.82f, 0.42f, 0.68f, 4, 8, 0.13f, 0.14f, 0.16f, CustomWorldMat.SMELTER_IRON)

        // 4. STANDING IRON-BANDED CLAY CANNON MOULD FLASKS + ASHLAR QUENCHING WATER BASIN + BRONZE INGOTS!
        for (mx in floatArrayOf(-14.6f, -13.4f)) {
            m.addCylinder(MatId.WALL_CREAM, mx, floorY, 5.2f, 0.42f, 0.32f, 2.25f, 10, 0.76f, 0.66f, 0.54f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
            for (bh in floatArrayOf(0.35f, 1.05f, 1.75f)) {
                m.addCylinder(MatId.CANVAS_COLOR, mx, floorY + bh, 5.2f, 0.44f - bh * 0.04f, 0.44f - bh * 0.04f, 0.09f, 10, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON, capTop = false)
            }
        }
        // Ashlar-coped live stone cooling/quenching water trough (East side of SW apron x = -6.5, z = 8.4)
        val qx = -6.5f; val qz = 8.4f
        m.addBox(MatId.STONE_LIGHT, qx, floorY, qz - 1.72f, 1.58f, 0.82f, 0.24f, 0.82f, 0.80f, 0.76f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
        m.addBox(MatId.STONE_LIGHT, qx, floorY, qz + 1.72f, 1.58f, 0.82f, 0.24f, 0.82f, 0.80f, 0.76f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
        m.addBox(MatId.STONE_LIGHT, qx - 0.67f, floorY, qz, 0.24f, 0.82f, 3.68f, 0.82f, 0.80f, 0.76f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
        m.addBox(MatId.STONE_LIGHT, qx + 0.67f, floorY, qz, 0.24f, 0.82f, 3.68f, 0.82f, 0.80f, 0.76f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
        m.addWaterQuad(qx, floorY + 0.68f, qz, 0.54f, 1.58f)

        // Gleaming Pyramid of Cast-Bronze Ingot Bars ready for the reverberatory furnace!
        for (row in 0..2) {
            val cols = 3 - row
            val startX = -7.35f + row * 0.26f
            for (col in 0 until cols) {
                m.addTaperedBox(
                    MatId.CANVAS_COLOR,
                    startX + col * 0.52f, floorY + row * 0.20f, 11.8f,
                    0.44f, 0.94f, 0.35f, 0.84f, 0.20f,
                    0.88f, 0.68f, 0.26f, 0.85f, CustomWorldMat.PALACE_GOLD
                )
            }
        }
    }

    /**
     * NE SECTOR (+10.8, -8.2): OPEN-AIR RAISED TRAPEZOIDAL FORTRESS-STONE PROVING GUN-BASTION RAMPART!
     * Features corner ashlar quoins, beveled limestone cordon molding, cobbled artillery ramp,
     * embrasured brick parapet, 3 curved iron traverse arc rails, 3 ultra-detailed Royal Bronze
     * Cannons on 4-stepped 12-spoke carriages, cannonball pyramids, powder kegs, ready ammo chests,
     * upright brass-bound rammer/sponge/linstock racks & a soaring guy-wired Imperial Flagstaff!
     */
    fun buildFortressProvingGunBastion(m: ArsenalMeshBuilder) {
        val px = 10.8f
        val pz = -8.2f
        val hw = 6.8f
        val hd = 4.9f
        val py = m.gy(px, pz)
        val deckH = 1.52f
        val deckY = py + deckH

        // Sloped Battered Fortress-Stone Bastion Platform + Beveled Limestone Cordon Stringcourse!
        m.addTaperedBox(
            MatId.STONE_LIGHT, px, py - 0.18f, pz,
            hw * 2f + 1.28f, hd * 2f + 1.28f,
            hw * 2f, hd * 2f,
            deckH + 0.18f,
            0.80f, 0.78f, 0.74f, 0.45f, CustomWorldMat.FORTRESS_ASHLAR
        )
        m.addBox(MatId.STONE_LIGHT, px, deckY - 0.22f, pz, hw * 2f + 0.30f, 0.20f, hd * 2f + 0.30f, 0.92f, 0.90f, 0.85f, 0.45f, CustomWorldMat.PALACE_LIMESTONE)
        // Corner heavy dressed stone quoin piers anchoring the 4 escarpment corners
        for (sx in floatArrayOf(-1f, 1f)) {
            for (sz in floatArrayOf(-1f, 1f)) {
                m.addTaperedBox(
                    MatId.STONE_LIGHT,
                    px + sx * (hw + 0.14f), py - 0.18f, pz + sz * (hd + 0.14f),
                    1.05f, 1.05f, 0.82f, 0.82f, deckH + 0.18f,
                    0.88f, 0.86f, 0.81f, 0.45f, CustomWorldMat.PALACE_LIMESTONE
                )
            }
        }
        // Top paved stone gun-deck mosaic surface
        m.addBox(MatId.STONE_LIGHT, px, deckY - 0.04f, pz, hw * 2f - 0.12f, 0.08f, hd * 2f - 0.12f, 0.90f, 0.88f, 0.84f, 0.35f, CustomWorldMat.RALLY_PARADE_MOSAIC)

        // Wide Sloped Cobbled Artillery Access Ramp descending on the West side + side curb parapets
        m.addQuad(
            MatId.STONE_LIGHT,
            px - hw - 2.75f, py + 0.06f, pz - 1.88f,
            px - hw, deckY + 0.04f, pz - 1.88f,
            px - hw, deckY + 0.04f, pz + 1.88f,
            px - hw - 2.75f, py + 0.06f, pz + 1.88f,
            0f, 0f, 2.2f, 2.2f, 0.88f, 0.86f, 0.82f, CustomWorldMat.FORTRESS_ASHLAR
        )
        for (rzOff in floatArrayOf(-1.98f, 1.98f)) {
            m.addBeam(MatId.STONE_LIGHT, px - hw - 2.75f, py + 0.28f, pz + rzOff, px - hw, deckY + 0.28f, pz + rzOff, 0.24f, 0.24f, 6, 0.84f, 0.82f, 0.78f, CustomWorldMat.PALACE_LIMESTONE)
        }

        // Embrasured Brick-and-Limestone Artillery Parapet Merlons along North, East & South edges!
        m.addBox(MatId.WALL_BRICK, px, deckY, pz - hd + 0.38f, hw * 2f, 1.22f, 0.78f, 0.74f, 0.38f, 0.28f, 0.5f, CustomWorldMat.SMELTER_BRICK)
        m.addBox(MatId.STONE_LIGHT, px, deckY + 1.22f, pz - hd + 0.38f, hw * 2f + 0.16f, 0.18f, 0.92f, 0.92f, 0.90f, 0.86f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.WALL_BRICK, px + hw - 0.38f, deckY, pz, 0.78f, 1.22f, hd * 2f - 0.8f, 0.74f, 0.38f, 0.28f, 0.5f, CustomWorldMat.SMELTER_BRICK)
        m.addBox(MatId.STONE_LIGHT, px + hw - 0.38f, deckY + 1.22f, pz, 0.92f, 0.18f, hd * 2f - 0.6f, 0.92f, 0.90f, 0.86f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)

        // South Front Gun-Embrasure Merlons (4 chamfered merlons framing 3 wide cannon embrasures!)
        val merlonX = floatArrayOf(px - 6.05f, px - 2.05f, px + 2.05f, px + 6.05f)
        for (mx in merlonX) {
            m.addTaperedBox(MatId.WALL_BRICK, mx, deckY, pz + hd - 0.42f, 1.66f, 0.90f, 1.48f, 0.82f, 1.26f, 0.74f, 0.38f, 0.28f, 0.5f, CustomWorldMat.SMELTER_BRICK)
            m.addBox(MatId.STONE_LIGHT, mx, deckY + 1.26f, pz + hd - 0.42f, 1.66f, 0.18f, 0.96f, 0.92f, 0.90f, 0.86f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        }
        // Low sill aprons inside each embrasure + corner lanterns + 3 heraldic shields
        for (cx in floatArrayOf(px - 4.05f, px, px + 4.05f)) {
            m.addBox(MatId.STONE_LIGHT, cx, deckY, pz + hd - 0.42f, 2.40f, 0.42f, 0.84f, 0.82f, 0.80f, 0.76f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
            m.addHeraldicShield(cx, deckY + 0.62f, pz - hd + 0.84f, 0f, 0.78f, 0.15f, 0.17f)
            // Curved cast-iron traverse rail inlaid into the mosaic gun deck behind each cannon!
            for (seg in 0 until 6) {
                val a0 = -0.58f + seg * (1.16f / 6f)
                val a1 = -0.58f + (seg + 1) * (1.16f / 6f)
                val rArc = 1.65f
                m.addBeam(
                    MatId.CANVAS_COLOR,
                    cx + sin(a0) * rArc, deckY + 0.055f, pz + 2.20f - cos(a0) * rArc,
                    cx + sin(a1) * rArc, deckY + 0.055f, pz + 2.20f - cos(a1) * rArc,
                    0.042f, 0.042f, 4, 0.24f, 0.26f, 0.30f, CustomWorldMat.SMELTER_IRON
                )
            }
            // Ultra-detailed finished Royal Bronze Cannon aimed south through its embrasure!
            addDetailedBronzeCannonOnCarriage(m, cx, deckY + 0.04f, pz + 1.22f, facingSouth = true)
        }
        m.addWroughtIronLantern(px - 6.05f, deckY + 1.46f, pz + hd - 0.42f, scale = 0.84f, warmTint = true)
        m.addWroughtIronLantern(px + 6.05f, deckY + 1.46f, pz + hd - 0.42f, scale = 0.84f, warmTint = true)

        // Soaring 8.2m Rigging-Braced Imperial Artillery Flagstaff on the NE corner!
        val fx = px + hw - 0.75f
        val fz = pz - hd + 0.75f
        m.addCylinder(MatId.TIMBER_DARK, fx, deckY + 1.24f, fz, 0.12f, 0.068f, 6.80f, 10, 0.36f, 0.23f, 0.14f)
        m.addSphere(MatId.CANVAS_COLOR, fx, deckY + 8.10f, fz, 0.20f, 0.20f, 0.20f, 5, 10, 0.96f, 0.80f, 0.28f, CustomWorldMat.PALACE_GOLD)
        // Yardarm + guy-stays + multi-panel billowing crimson & gold swallows-tail Imperial Artillery Pennant
        m.addBeam(MatId.TIMBER_DARK, fx - 1.35f, deckY + 7.55f, fz, fx + 0.35f, deckY + 7.55f, fz, 0.040f, 0.036f, 6, 0.40f, 0.26f, 0.16f)
        m.addBox(MatId.CANVAS_COLOR, fx - 0.78f, deckY + 6.26f, fz, 1.46f, 1.22f, 0.06f, 0.80f, 0.15f, 0.17f, 0.85f, CustomWorldMat.RALLY_VELVET_DAMASK)
        m.addRotatedBox(MatId.CANVAS_COLOR, fx - 2.08f, deckY + 6.22f, fz + 0.10f, 1.28f, 1.16f, 0.06f, 0.14f, 0.76f, 0.14f, 0.16f, 0.85f, CustomWorldMat.RALLY_VELVET_DAMASK)
        m.addBox(MatId.CANVAS_COLOR, fx - 0.78f, deckY + 6.78f, fz, 1.46f, 0.22f, 0.08f, 0.96f, 0.80f, 0.30f, 0.85f, CustomWorldMat.PALACE_GOLD)
        m.addRotatedBox(MatId.CANVAS_COLOR, fx - 2.08f, deckY + 6.74f, fz + 0.10f, 1.28f, 0.22f, 0.08f, 0.14f, 0.94f, 0.78f, 0.28f, 0.85f, CustomWorldMat.PALACE_GOLD)

        // Stacked Cannonball Pyramids, Ready Ammunition Chests, Banded Gunpowder Kegs & Sponge/Rammer Racks!
        addCannonballPyramid(m, px - 2.05f, deckY + 0.04f, pz + 2.38f, ballR = 0.155f)
        addCannonballPyramid(m, px + 2.05f, deckY + 0.04f, pz + 2.38f, ballR = 0.155f)
        // Iron-strapped ready-ammunition chests tucked along the North parapet
        for (chestX in floatArrayOf(px - 2.05f, px + 2.05f)) {
            m.addBox(MatId.TIMBER_DARK, chestX, deckY + 0.04f, pz - 3.35f, 1.38f, 0.68f, 0.76f, 0.42f, 0.28f, 0.16f, 0.7f)
            m.addTaperedBox(MatId.TIMBER_BARN, chestX, deckY + 0.72f, pz - 3.35f, 1.46f, 0.84f, 1.28f, 0.64f, 0.16f, 0.50f, 0.34f, 0.20f, 0.7f)
            for (sx in floatArrayOf(-0.46f, 0.46f)) {
                m.addBox(MatId.CANVAS_COLOR, chestX + sx, deckY + 0.04f, pz - 3.35f, 0.08f, 0.86f, 0.86f, 0.22f, 0.24f, 0.28f, 0.85f, CustomWorldMat.SMELTER_IRON)
            }
        }
        // Gunpowder kegs + upright artillery sponge, rammer & worm staffs
        for (kx in floatArrayOf(px - 5.45f, px + 5.45f)) {
            m.addCylinder(MatId.TIMBER_DARK, kx, deckY + 0.04f, pz - 2.35f, 0.33f, 0.33f, 0.88f, 12, 0.38f, 0.25f, 0.15f)
            m.addCylinder(MatId.CANVAS_COLOR, kx, deckY + 0.20f, pz - 2.35f, 0.345f, 0.345f, 0.065f, 12, 0.78f, 0.16f, 0.16f, CustomWorldMat.RALLY_VELVET_DAMASK, capTop = false)
            m.addCylinder(MatId.CANVAS_COLOR, kx, deckY + 0.72f, pz - 2.35f, 0.345f, 0.345f, 0.065f, 12, 0.24f, 0.26f, 0.30f, CustomWorldMat.SMELTER_IRON, capTop = false)
            // Sponge staff + bronze-tipped rammer leaning on parapet
            m.addBeam(MatId.TIMBER_BARN, kx - 0.16f, deckY + 0.04f, pz - 3.35f, kx - 0.16f, deckY + 2.42f, pz - 3.58f, 0.030f, 0.028f, 6, 0.78f, 0.60f, 0.36f)
            m.addCylinder(MatId.CANVAS_COLOR, kx - 0.16f, deckY + 2.24f, pz - 3.57f, 0.115f, 0.115f, 0.30f, 8, 0.92f, 0.88f, 0.78f)
            m.addBeam(MatId.TIMBER_BARN, kx + 0.18f, deckY + 0.04f, pz - 3.35f, kx + 0.18f, deckY + 2.28f, pz - 3.56f, 0.028f, 0.026f, 6, 0.74f, 0.56f, 0.32f)
            m.addCylinder(MatId.CANVAS_COLOR, kx + 0.18f, deckY + 2.18f, pz - 3.56f, 0.095f, 0.095f, 0.18f, 8, 0.88f, 0.70f, 0.28f, CustomWorldMat.PALACE_GOLD)
        }
        m.addShadowQuad(px, pz, hw + 1.45f, hd + 1.45f, 0.50f)
    }

    /**
     * SE SECTOR (+10.4, +8.6): Heavy Artillery Munitions Wagon carrying a chained spare Bronze Cannon
     * Barrel, Ordnance Caliper & Mortar Inspection Bench, Hanging Cast-Bronze Foundry Shift Bell,
     * Spare 12-Spoke Artillery Wheel Rack, Cannonball Depot, Gunpowder Casks & 4 Living Oak Trees!
     */
    fun buildArtilleryMunitionsYardAndTrees(m: ArsenalMeshBuilder) {
        val wx = 10.0f; val wz = 8.4f
        val wy = m.gy(wx, wz)
        val deckY = m.addEuropeanCargoWagonChassis(wx, wz, blanketR = 0.78f, blanketG = 0.16f, blanketB = 0.18f)
        // Notched oak cannon transport cradles + wrought-iron lashing chains + spare Royal Bronze Barrel!
        for (cxOff in floatArrayOf(-0.68f, 0.38f)) {
            m.addBox(MatId.TIMBER_DARK, wx + cxOff, deckY + 0.02f, wz, 0.26f, 0.30f, 1.18f, 0.42f, 0.28f, 0.16f, 0.7f)
            m.addCylinder(MatId.CANVAS_COLOR, wx + cxOff, deckY + 0.22f, wz, 0.28f, 0.28f, 0.48f, 8, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON, capTop = false)
        }
        addBronzeCannonBarrel(m, wx - 1.58f, deckY + 0.44f, wz, 1f, 0f, 0f, length = 2.58f, breechR = 0.238f, muzzleR = 0.156f, withDolphins = true)

        // Yard Cannonball Supply Depot Pyramids + Banded Gunpowder Casks
        addCannonballPyramid(m, wx - 3.6f, wy + 0.04f, wz + 3.0f, ballR = 0.165f)
        addCannonballPyramid(m, wx - 1.95f, wy + 0.04f, wz + 3.0f, ballR = 0.165f)
        for (bx in floatArrayOf(wx + 0.2f, wx + 1.05f, wx + 1.9f)) {
            m.addCylinder(MatId.TIMBER_DARK, bx, wy + 0.04f, wz + 3.1f, 0.35f, 0.35f, 0.94f, 12, 0.40f, 0.26f, 0.16f)
            m.addCylinder(MatId.CANVAS_COLOR, bx, wy + 0.24f, wz + 3.1f, 0.365f, 0.365f, 0.065f, 12, 0.24f, 0.26f, 0.30f, CustomWorldMat.SMELTER_IRON, capTop = false)
            m.addCylinder(MatId.CANVAS_COLOR, bx, wy + 0.78f, wz + 3.1f, 0.365f, 0.365f, 0.065f, 12, 0.78f, 0.16f, 0.16f, CustomWorldMat.RALLY_VELVET_DAMASK, capTop = false)
        }

        // Ordnance Inspection Bench & Freshly Cast Siege Bronze Mortar (x = 14.8, z = 5.6)
        val benchX = 14.8f; val benchZ = 5.6f
        val benchY = m.gy(benchX, benchZ)
        m.addBox(MatId.TIMBER_BARN, benchX, benchY + 0.78f, benchZ, 2.75f, 0.14f, 1.12f, 0.62f, 0.44f, 0.26f, 0.65f)
        for (lx in floatArrayOf(-1.15f, 1.15f)) {
            for (lz in floatArrayOf(-0.42f, 0.42f)) {
                m.addBox(MatId.TIMBER_DARK, benchX + lx, benchY, benchZ + lz, 0.14f, 0.78f, 0.14f, 0.40f, 0.26f, 0.16f, 0.7f)
            }
        }
        // Short wide-bore Bronze Siege Mortar angled at 45 degrees on its oak bed!
        m.addBox(MatId.TIMBER_DARK, benchX - 0.55f, benchY + 0.92f, benchZ, 0.95f, 0.24f, 0.68f, 0.38f, 0.24f, 0.14f, 0.7f)
        addBronzeCannonBarrel(m, benchX - 0.75f, benchY + 1.18f, benchZ, 0.707f, 0.707f, 0f, length = 0.88f, breechR = 0.24f, muzzleR = 0.22f, withDolphins = false)
        // Horned Blacksmith Anvil beside bench for forging carriage straps & trunnion cap-squares!
        m.addHornedAnvilOnStump(benchX + 0.92f, benchY, benchZ + 1.45f, glowingWorkpiece = false)

        // Hanging Cast-Bronze Foundry Shift Bell in a Timber Gallows Frame (x = 5.4, z = 4.6)
        val bellX = 5.4f; val bellZ = 4.6f
        val bellY = m.gy(bellX, bellZ)
        m.addBeam(MatId.TIMBER_DARK, bellX - 0.68f, bellY, bellZ, bellX - 0.68f, bellY + 2.48f, bellZ, 0.09f, 0.08f, 6, 0.40f, 0.26f, 0.16f)
        m.addBeam(MatId.TIMBER_DARK, bellX + 0.68f, bellY, bellZ, bellX + 0.68f, bellY + 2.48f, bellZ, 0.09f, 0.08f, 6, 0.40f, 0.26f, 0.16f)
        m.addBox(MatId.TIMBER_DARK, bellX, bellY + 2.38f, bellZ, 1.72f, 0.16f, 0.22f, 0.42f, 0.28f, 0.16f, 0.7f)
        m.addCone(MatId.ROOF_SLATE, bellX, bellY + 2.54f, bellZ, 1.05f, 0.46f, 4, 0.30f, 0.64f, 0.56f, CustomWorldMat.PALACE_MANSARD)
        m.addCylinder(MatId.CANVAS_COLOR, bellX, bellY + 1.78f, bellZ, 0.30f, 0.15f, 0.48f, 12, 0.92f, 0.74f, 0.28f, CustomWorldMat.PALACE_GOLD)
        m.addSphere(MatId.CANVAS_COLOR, bellX, bellY + 1.74f, bellZ, 0.07f, 0.07f, 0.07f, 4, 8, 0.24f, 0.26f, 0.30f, CustomWorldMat.SMELTER_IRON)

        // Spare 12-Spoke Iron-Tired Artillery Carriage Wheel Rack (x = 15.2, z = 11.8)
        val wrX = 15.2f; val wrZ = 11.8f
        val wrY = m.gy(wrX, wrZ)
        m.addBeam(MatId.TIMBER_DARK, wrX - 1.65f, wrY, wrZ, wrX - 1.65f, wrY + 0.74f, wrZ, 0.09f, 0.08f, 6, 0.40f, 0.26f, 0.16f)
        m.addBeam(MatId.TIMBER_DARK, wrX + 1.65f, wrY, wrZ, wrX + 1.65f, wrY + 0.74f, wrZ, 0.09f, 0.08f, 6, 0.40f, 0.26f, 0.16f)
        m.addBeam(MatId.TIMBER_DARK, wrX - 1.75f, wrY + 0.66f, wrZ, wrX + 1.75f, wrY + 0.66f, wrZ, 0.085f, 0.085f, 6, 0.40f, 0.26f, 0.16f, capEnds = true)
        for (offX in floatArrayOf(-1.0f, 0f, 1.0f)) {
            m.addSpokedWheel(wrX + offX, wrY + 0.56f, wrZ + 0.18f, radius = 0.54f, alongZAxis = true, spokes = 12)
        }

        // 4 Living Alpha-Cutout Oak Trees (MatId.TREE_LEAVES + CustomWorldMat.NONE — ZERO clay spheres!)
        m.addLivingOakTree(-17.8f, -13.8f, scale = 0.90f, seed = 6201)
        m.addLivingOakTree(18.0f, -13.8f, scale = 0.92f, seed = 6202)
        m.addLivingOakTree(17.6f, 13.4f, scale = 0.98f, seed = 6203)
        m.addLivingOakTree(-17.8f, 13.8f, scale = 0.90f, seed = 6204)
    }
}
