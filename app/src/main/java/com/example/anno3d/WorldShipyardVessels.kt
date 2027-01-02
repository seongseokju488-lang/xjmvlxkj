package com.example.anno3d

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin

/**
 * Ultra-Precision Naval Slipways, Vessels, Scaffolding, Gantry Crane & Floating Caravel builders
 * for the Anno 1800 Imperial Sailing Shipyard ("아노 조선소").
 *
 * Uses custom photorealistic PBR materials:
 * - SHIPYARD_OAK_HULL: pitch-caulked oak planking with wrought-iron bolts & treenails
 * - SHIPYARD_GRANITE_QUAY: dressed naval dry-dock granite seawall masonry
 * - SHIPYARD_SAILCLOTH: hand-woven double-stitched linen sailcloth (with gentle breeze sway)
 * - WINERY_COPPER_STILL: gleaming hammered copper hull bottom sheathing & bronze naval cannons
 * - PALACE_GOLD: gilded figureheads, stern captain's gallery trim & poop-deck brass lanterns
 * - SMELTER_IRON: forged iron trolley rails, pulley blocks, mast hoops & rudder pintles
 * - RALLY_VELVET_DAMASK: crimson-and-gold royal naval pennants & gunport lids
 */

/**
 * Inclined Naval Launch Slipway (선대) sloping smoothly from dry quay (x0, yStart)
 * into the turquoise river water (x1, yEnd), with granite seawall aprons, bevelled oak keel blocks,
 * twin greased launch ways, elevated railed shipwright catwalks, and a head capstan windlass.
 */
internal fun ShipyardMeshBuilder.addInclinedSlipway(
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

    val segs = 12
    for (i in 0 until segs) {
        val xa = x0 + (i.toFloat() / segs) * rampSpan
        val xb = x0 + ((i + 1).toFloat() / segs) * rampSpan
        val ya = rampY(xa)
        val yb = rampY(xb)

        // Sloped oak-planked slipway ramp bed
        addQuad(
            MatId.TIMBER_BARN,
            xa, ya, zCenter - halfW,
            xa, ya, zCenter + halfW,
            xb, yb, zCenter + halfW,
            xb, yb, zCenter - halfW,
            0f, 0f, 1.8f, 1.4f,
            0.82f, 0.72f, 0.60f,
            custom = CustomWorldMat.SHIPYARD_OAK_HULL
        )
        // Dressed naval granite side seawall aprons down to riverbed
        addQuad(
            MatId.STONE_LIGHT,
            xa, bedFloorY, zCenter - halfW,
            xb, bedFloorY, zCenter - halfW,
            xb, yb, zCenter - halfW,
            xa, ya, zCenter - halfW,
            0f, 0f, 1.2f, 2.4f,
            0.86f, 0.84f, 0.80f,
            custom = CustomWorldMat.SHIPYARD_GRANITE_QUAY
        )
        addQuad(
            MatId.STONE_LIGHT,
            xb, bedFloorY, zCenter + halfW,
            xa, bedFloorY, zCenter + halfW,
            xa, ya, zCenter + halfW,
            xb, yb, zCenter + halfW,
            0f, 0f, 1.2f, 2.4f,
            0.86f, 0.84f, 0.80f,
            custom = CustomWorldMat.SHIPYARD_GRANITE_QUAY
        )
        // Stepped bevelled granite side curbs along outer slipway edges
        for (side in floatArrayOf(-1f, 1f)) {
            val zCurb0 = if (side < 0f) zCenter - halfW - 0.15f else zCenter + halfW - 0.48f
            val zCurb1 = if (side < 0f) zCenter - halfW + 0.48f else zCenter + halfW + 0.15f
            addQuad(
                MatId.STONE_LIGHT,
                xa, ya + 0.22f * ls, zCurb0,
                xa, ya + 0.22f * ls, zCurb1,
                xb, yb + 0.22f * ls, zCurb1,
                xb, yb + 0.22f * ls, zCurb0,
                0f, 0f, 1.0f, 0.4f,
                0.94f, 0.92f, 0.88f,
                custom = CustomWorldMat.SHIPYARD_GRANITE_QUAY
            )
        }
        // Stacked bevelled oak keel cribbing blocks + wooden wedges along center
        val xm = (xa + xb) * 0.5f
        val ym = rampY(xm)
        addBox(
            MatId.TIMBER_DARK,
            xm - 0.62f, ym - 0.08f, zCenter - 1.38f,
            xm + 0.62f, ym + 0.34f * ls, zCenter + 1.38f,
            0.72f, 0.64f, 0.54f,
            custom = CustomWorldMat.SHIPYARD_OAK_HULL
        )
        addBox(
            MatId.TIMBER_BARN,
            xm - 0.46f, ym + 0.32f * ls, zCenter - 0.96f,
            xm + 0.46f, ym + 0.70f * ls, zCenter + 0.96f,
            0.84f, 0.72f, 0.56f,
            custom = CustomWorldMat.SHIPYARD_OAK_HULL
        )
    }

    // Twin greased heavy oak launchways + iron strap guide rails
    for (side in floatArrayOf(-1f, 1f)) {
        val rz = zCenter + side * (halfW * 0.46f)
        addBeam(
            MatId.TIMBER_DARK,
            x0, yStart + 0.26f * ls, rz,
            x1, yEnd + 0.26f * ls, rz,
            0.30f, 0.54f, 0.44f, 0.34f,
            custom = CustomWorldMat.SHIPYARD_OAK_HULL
        )
        addBeam(
            MatId.TIMBER_DARK,
            x0, yStart + 0.44f * ls, rz + side * 0.24f,
            x1, yEnd + 0.44f * ls, rz + side * 0.24f,
            0.09f, 0.72f, 0.74f, 0.78f,
            custom = CustomWorldMat.SMELTER_IRON
        )
    }

    // Elevated oak shipwright catwalks flanking both sides (exact clearance for hammering crew!)
    for (side in floatArrayOf(-1f, 1f)) {
        val czWalk = zCenter + side * (halfW + 1.85f)
        val catY = max(yStart - 0.25f, pose.waterY + 1.45f)
        val catEnd = x1 - 3.6f
        addBox(
            MatId.TIMBER_BARN,
            x0, catY - 0.44f * ls, czWalk - 1.55f,
            catEnd, catY, czWalk + 1.55f,
            0.90f, 0.80f, 0.68f,
            uTile = 0.22f,
            custom = CustomWorldMat.SHIPYARD_OAK_HULL
        )
        // Outer stringer beam + cross-braced pilings + outer safety handrail (inner edge open for shipwrights!)
        val outerZ = czWalk + side * 1.42f
        val innerZ = czWalk - side * 1.18f
        addBeam(
            MatId.TIMBER_DARK,
            x0, catY - 0.42f * ls, outerZ,
            catEnd, catY - 0.42f * ls, outerZ,
            0.18f, 0.62f, 0.52f, 0.42f,
            custom = CustomWorldMat.SHIPYARD_OAK_HULL
        )
        addBeam(
            MatId.TIMBER_DARK,
            x0, catY + 0.96f * ls, outerZ,
            catEnd, catY + 0.96f * ls, outerZ,
            0.08f, 0.66f, 0.54f, 0.42f,
            custom = CustomWorldMat.SHIPYARD_OAK_HULL
        )
        addBeam(
            MatId.TIMBER_DARK,
            x0, catY + 0.50f * ls, outerZ,
            catEnd, catY + 0.50f * ls, outerZ,
            0.06f, 0.60f, 0.48f, 0.36f
        )

        var px = x0 + 2.2f
        var prevPx = -1f
        while (px <= catEnd - 0.6f) {
            addCylinder(
                MatId.TIMBER_DARK,
                px, bedFloorY, outerZ - side * 0.22f,
                0.40f, 0.34f, catY + 1.08f * ls,
                7, 0.56f, 0.46f, 0.36f,
                custom = CustomWorldMat.SHIPYARD_OAK_HULL
            )
            // Iron piling collar ring just below deck
            addCylinder(
                MatId.TIMBER_DARK,
                px, catY - 0.72f * ls, outerZ - side * 0.22f,
                0.41f, 0.41f, catY - 0.52f * ls,
                7, 0.62f, 0.64f, 0.68f,
                capTop = false,
                custom = CustomWorldMat.SMELTER_IRON
            )
            addCylinder(
                MatId.TIMBER_DARK,
                px, bedFloorY, innerZ,
                0.34f, 0.30f, catY - 0.35f * ls,
                6, 0.48f, 0.38f, 0.28f
            )
            // X-brace diagonals between adjacent pilings
            if (prevPx > x0) {
                addBeam(MatId.TIMBER_DARK, prevPx, catY - 0.6f * ls, outerZ - side * 0.22f, px, pose.waterY + 0.15f, outerZ - side * 0.22f, 0.09f, 0.48f, 0.36f, 0.24f)
                addBeam(MatId.TIMBER_DARK, px, catY - 0.6f * ls, outerZ - side * 0.22f, prevPx, pose.waterY + 0.15f, outerZ - side * 0.22f, 0.09f, 0.48f, 0.36f, 0.24f)
            }
            prevPx = px
            px += 5.4f
        }
        // Mooring bollard + coiled hemp hawser at the river tip of each catwalk
        addCylinder(MatId.STONE_LIGHT, catEnd - 1.1f, catY, czWalk, 0.34f, 0.28f, catY + 0.85f * ls, 8, 0.86f, 0.84f, 0.80f, custom = CustomWorldMat.SHIPYARD_GRANITE_QUAY)
        addRopeCoil(catEnd - 2.3f, catY + 0.03f, outerZ - side * 0.65f, outerR = 0.48f, turns = 3)
    }

    // Heavy Oak Capstan Windlass at the dry head of the slipway + twin hauling hawsers down to the ship!
    val capX = x0 - 1.35f
    addCapstanWindlass(capX, yStart - 0.10f, zCenter, scale = 1.05f)
    for (side in floatArrayOf(-1f, 1f)) {
        addBeam(
            MatId.CANVAS_COLOR,
            capX + 0.4f, yStart + 0.45f * ls, zCenter + side * 0.45f,
            x0 + 3.2f, rampY(x0 + 3.2f) + 0.85f * ls, zCenter + side * 0.95f,
            0.07f, 0.78f, 0.68f, 0.50f
        )
    }
}

/**
 * SLIPWAY 1 HERO: Ultra-Precision Under-Construction 3-Masted Royal Galleon / Frigate Skeleton!
 * - Sweeping bevelled oak keel & keelson, multi-segment bow stempost with gilded figurehead scroll
 * - Ornate open-frame stern transom & captain's gallery window lattice
 * - 18 closely spaced compound-curved oak hull ribs + inner hanging knees & gun-deck framing
 * - Progressive copper-sheathed lower bilge + pitch-caulked oak strakes tapering organically toward bow
 * - Multi-tier X-braced shipwright scaffolding with wooden access ladders & stacked planking
 * - Monumental Overhead Timber Gantry Derrick Crane with iron rails, spoked winch & hoisted oak rib!
 */
internal fun ShipyardMeshBuilder.addUnderConstructionShipSkeleton(
    xStart: Float, xEnd: Float,
    yStart: Float, yEnd: Float,
    zCenter: Float
) {
    val span = xEnd - xStart
    fun keelY(u: Float): Float = (yStart + (yEnd - yStart) * u) + 0.74f * ls

    // 1. Massive Bevelled Oak Backbone Keel + Inner Keelson Rider
    val k0x = xStart + span * 0.06f
    val k1x = xStart + span * 0.86f
    val k0y = keelY(0.06f)
    val k1y = keelY(0.86f)
    addBeam(MatId.TIMBER_DARK, k0x, k0y, zCenter, k1x, k1y, zCenter, 0.46f, 0.68f, 0.56f, 0.44f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
    addBeam(MatId.TIMBER_BARN, k0x + 0.6f, k0y + 0.48f * ls, zCenter, k1x - 0.5f, k1y + 0.48f * ls, zCenter, 0.28f, 0.84f, 0.72f, 0.56f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)

    // Raked Sternpost & Ornate Open-Frame Stern Transom + Captain's Gallery Frame (-X)
    val stTopX = xStart + span * 0.00f
    val stTopY = k0y + 6.3f * ls
    addBeam(MatId.TIMBER_DARK, k0x, k0y, zCenter, stTopX, stTopY, zCenter, 0.40f, 0.68f, 0.56f, 0.44f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
    // Stern transom wing transoms & gilded arched gallery headers
    for (ti in 0..3) {
        val frac = ti / 3f
        val ty = k0y + (2.0f + frac * 4.2f) * ls
        val tx = k0x + (stTopX - k0x) * (0.32f + frac * 0.68f)
        val halfTw = 1.65f + frac * 1.15f - if (ti == 3) 0.20f else 0f
        addBeam(MatId.TIMBER_BARN, tx, ty, zCenter - halfTw, tx, ty, zCenter + halfTw, if (ti == 3) 0.22f else 0.16f, 0.84f, 0.70f, 0.52f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
    }
    // Stern gallery vertical mullions + gilded crest rail
    for (mi in -2..2) {
        val mz = zCenter + mi * 0.95f
        addBeam(MatId.TIMBER_DARK, stTopX + 0.5f, k0y + 3.4f * ls, mz, stTopX + 0.05f, stTopY - 0.1f * ls, mz * 0.98f + zCenter * 0.02f, 0.10f, 0.88f, 0.76f, 0.42f, custom = CustomWorldMat.PALACE_GOLD)
    }
    addBeam(MatId.TIMBER_BARN, stTopX - 0.05f, stTopY + 0.25f * ls, zCenter - 2.35f, stTopX - 0.05f, stTopY + 0.25f * ls, zCenter + 2.35f, 0.14f, 0.96f, 0.82f, 0.36f, custom = CustomWorldMat.PALACE_GOLD)

    // Sweeping 3-Segment Curved Bow Stempost, Cutwater Knee & Gilded Scroll Figurehead (+X facing river!)
    val b1x = xStart + span * 0.92f; val b1y = k1y + 2.2f * ls
    val b2x = xStart + span * 0.98f; val b2y = k1y + 4.9f * ls
    val b3x = xStart + span * 1.03f; val b3y = k1y + 6.9f * ls
    addBeam(MatId.TIMBER_DARK, k1x, k1y, zCenter, b1x, b1y, zCenter, 0.40f, 0.68f, 0.56f, 0.44f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
    addBeam(MatId.TIMBER_DARK, b1x, b1y, zCenter, b2x, b2y, zCenter, 0.36f, 0.72f, 0.60f, 0.46f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
    addBeam(MatId.TIMBER_DARK, b2x, b2y, zCenter, b3x, b3y, zCenter, 0.30f, 0.76f, 0.64f, 0.48f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
    // Carved gilded naval beakhead scrollwork on cutwater
    addBeam(MatId.TIMBER_BARN, b2x + 0.25f, b2y + 0.1f * ls, zCenter, b3x + 0.55f, b3y + 0.35f * ls, zCenter, 0.22f, 0.98f, 0.84f, 0.38f, custom = CustomWorldMat.PALACE_GOLD)
    addCylinder(MatId.TIMBER_BARN, b3x + 0.55f, b3y - 0.15f * ls, zCenter, 0.24f, 0.16f, b3y + 0.75f * ls, 8, 1.0f, 0.86f, 0.40f, custom = CustomWorldMat.PALACE_GOLD)

    // 2. 18 Closely Spaced Compound-Curved Oak Hull Ribs + Progressive Copper & Oak Hull Strakes!
    val ribCount = 18
    val maxHalfBeam = 4.05f
    var prevX = 0f; var prevY = 0f; var prevB = 0f; var prevH = 0f
    for (r in 0 until ribCount) {
        val frac = r.toFloat() / (ribCount - 1)
        val u = 0.10f + frac * 0.78f
        val rx = xStart + u * span
        val ky = keelY(u)
        val beamProfile = sin(frac * PI.toFloat()).coerceAtLeast(0f).pow(0.52f).coerceIn(0.30f, 1.0f)
        val hb = maxHalfBeam * beamProfile
        val sheerLift = (if (frac < 0.30f) (0.30f - frac) * 3.4f else if (frac > 0.72f) (frac - 0.72f) * 3.0f else 0f)
        val ribH = (4.85f + sheerLift) * ls

        for (side in floatArrayOf(-1f, 1f)) {
            // 4-segment compound hull curvature: flat floor -> bilge turn -> full topside -> inward tumblehome!
            val z1 = zCenter + side * hb * 0.42f; val y1 = ky + ribH * 0.14f
            val z2 = zCenter + side * hb * 0.86f; val y2 = ky + ribH * 0.42f
            val z3 = zCenter + side * hb * 1.00f; val y3 = ky + ribH * 0.74f
            val z4 = zCenter + side * hb * 0.90f; val y4 = ky + ribH
            addBeam(MatId.TIMBER_BARN, rx, ky, zCenter, rx, y1, z1, 0.18f, 0.86f, 0.74f, 0.56f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
            addBeam(MatId.TIMBER_BARN, rx, y1, z1, rx, y2, z2, 0.18f, 0.88f, 0.76f, 0.58f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
            addBeam(MatId.TIMBER_BARN, rx, y2, z2, rx, y3, z3, 0.17f, 0.90f, 0.78f, 0.60f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
            addBeam(MatId.TIMBER_BARN, rx, y3, z3, rx, y4, z4, 0.15f, 0.92f, 0.80f, 0.62f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
        }

        // Cross-deck oak beam + diagonal hanging knees every 2nd frame
        if (r % 2 == 0) {
            val deckY = ky + ribH * 0.70f
            val deckW = hb * 0.96f
            addBeam(MatId.TIMBER_BARN, rx, deckY, zCenter - deckW, rx, deckY, zCenter + deckW, 0.16f, 0.84f, 0.70f, 0.52f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
            for (side in floatArrayOf(-1f, 1f)) {
                addBeam(MatId.TIMBER_DARK, rx, deckY - 0.85f * ls, zCenter + side * (deckW * 0.92f), rx, deckY, zCenter + side * (deckW * 0.62f), 0.11f, 0.68f, 0.54f, 0.40f)
            }
        }

        // Progressive Lower Hull Planking + Copper Bilge Sheathing (dramatically leaving upper ribs open!)
        if (r > 0) {
            for (side in floatArrayOf(-1f, 1f)) {
                val pz1 = zCenter + side * prevB * 0.42f; val py1 = prevY + prevH * 0.14f
                val cz1 = zCenter + side * hb * 0.42f;    val cy1 = ky + ribH * 0.14f
                val pz2 = zCenter + side * prevB * 0.86f; val py2 = prevY + prevH * 0.42f
                val cz2 = zCenter + side * hb * 0.86f;    val cy2 = ky + ribH * 0.42f
                val pz3 = zCenter + side * prevB * 0.99f; val py3 = prevY + prevH * 0.64f
                val cz3 = zCenter + side * hb * 0.99f;    val cy3 = ky + ribH * 0.64f

                // Bottom bilge strake: copper sheathing on stern/midship (r <= 11), fresh oak planking toward bow
                val useCopper = r <= 11
                val bilgeMat = if (useCopper) CustomWorldMat.WINERY_COPPER_STILL else CustomWorldMat.SHIPYARD_OAK_HULL
                val br = if (useCopper) 0.94f else 0.84f
                val bg = if (useCopper) 0.72f else 0.70f
                val bb = if (useCopper) 0.56f else 0.54f
                if (side > 0f) {
                    addQuad(MatId.TIMBER_BARN, prevX, py1, pz1, rx, cy1, cz1, rx, cy2, cz2, prevX, py2, pz2, 0f, 0f, 1.2f, 1.0f, br, bg, bb, custom = bilgeMat)
                } else {
                    addQuad(MatId.TIMBER_BARN, rx, cy1, cz1, prevX, py1, pz1, prevX, py2, pz2, rx, cy2, cz2, 0f, 0f, 1.2f, 1.0f, br, bg, bb, custom = bilgeMat)
                }
                // Mid-hull pitch-caulked oak strakes (staggered progress: stern & midship planked, bow open skeleton!)
                if (r <= 13) {
                    if (side > 0f) {
                        addQuad(MatId.TIMBER_BARN, prevX, py2, pz2, rx, cy2, cz2, rx, cy3, cz3, prevX, py3, pz3, 0f, 0f, 1.2f, 1.0f, 0.88f, 0.78f, 0.66f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
                    } else {
                        addQuad(MatId.TIMBER_BARN, rx, cy2, cz2, prevX, py2, pz2, prevX, py3, pz3, rx, cy3, cz3, 0f, 0f, 1.2f, 1.0f, 0.88f, 0.78f, 0.66f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
                    }
                }
                // Longitudinal upper wale clamp + gunport sill stringer connecting ribs
                val pyTop = prevY + prevH * 0.94f; val cyTop = ky + ribH * 0.94f
                val pzTop = zCenter + side * prevB * 0.91f; val czTop = zCenter + side * hb * 0.91f
                addBeam(MatId.TIMBER_DARK, prevX, pyTop, pzTop, rx, cyTop, czTop, 0.14f, 0.68f, 0.56f, 0.42f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
            }
            // Central longitudinal deck walkway plank strip inside the ribcage
            if (r in 2..14) {
                addQuad(
                    MatId.TIMBER_BARN,
                    prevX, prevY + prevH * 0.71f, zCenter - 1.15f,
                    prevX, prevY + prevH * 0.71f, zCenter + 1.15f,
                    rx, ky + ribH * 0.71f, zCenter + 1.15f,
                    rx, ky + ribH * 0.71f, zCenter - 1.15f,
                    0f, 0f, 1.0f, 1.0f,
                    0.92f, 0.82f, 0.68f,
                    custom = CustomWorldMat.SHIPYARD_OAK_HULL
                )
            }
        }
        prevX = rx; prevY = ky; prevB = hb; prevH = ribH
    }

    // 3. Multi-Tier X-Braced Shipwright Scaffolding with Wooden Ladders & Stacked Planks!
    val scafX0 = xStart + span * 0.12f
    val scafX1 = xStart + span * 0.82f
    val scafBaseY = keelY(0.35f) - 0.55f * ls
    for (side in floatArrayOf(-1f, 1f)) {
        val szIn = zCenter + side * (maxHalfBeam + 0.72f)
        val szOut = zCenter + side * (maxHalfBeam + 2.42f)
        val zMin = minOf(szIn, szOut)
        val zMax = maxOf(szIn, szOut)
        val bays = 5
        for (pi in 0..bays) {
            val px = scafX0 + (pi.toFloat() / bays) * (scafX1 - scafX0)
            val topY = scafBaseY + 6.9f * ls
            addCylinder(MatId.TIMBER_DARK, px, scafBaseY - 1.6f * ls, szIn, 0.15f, 0.13f, topY, 6, 0.58f, 0.44f, 0.30f)
            addCylinder(MatId.TIMBER_DARK, px, scafBaseY - 1.6f * ls, szOut, 0.15f, 0.13f, topY, 6, 0.58f, 0.44f, 0.30f)
            // Cross-putlogs supporting each plank tier
            addBeam(MatId.TIMBER_DARK, px, scafBaseY + 2.05f * ls, szIn - side * 0.2f, px, scafBaseY + 2.05f * ls, szOut + side * 0.2f, 0.09f, 0.56f, 0.42f, 0.28f)
            addBeam(MatId.TIMBER_DARK, px, scafBaseY + 4.45f * ls, szIn - side * 0.2f, px, scafBaseY + 4.45f * ls, szOut + side * 0.2f, 0.09f, 0.56f, 0.42f, 0.28f)
            // Full X-bracing diagonals on every bay
            if (pi < bays) {
                val nextPx = scafX0 + ((pi + 1f) / bays) * (scafX1 - scafX0)
                addBeam(MatId.TIMBER_BARN, px, scafBaseY + 1.1f * ls, szOut, nextPx, scafBaseY + 4.4f * ls, szOut, 0.08f, 0.68f, 0.52f, 0.34f)
                addBeam(MatId.TIMBER_BARN, nextPx, scafBaseY + 1.1f * ls, szOut, px, scafBaseY + 4.4f * ls, szOut, 0.08f, 0.68f, 0.52f, 0.34f)
            }
        }
        // Two planked walkway decks + outer safety handrails
        for (tierY in floatArrayOf(scafBaseY + 2.15f * ls, scafBaseY + 4.55f * ls)) {
            addBox(MatId.TIMBER_BARN, scafX0 - 0.5f, tierY, zMin, scafX1 + 0.5f, tierY + 0.26f * ls, zMax, 0.90f, 0.78f, 0.62f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
            addBeam(MatId.TIMBER_DARK, scafX0 - 0.4f, tierY + 1.05f * ls, szOut, scafX1 + 0.4f, tierY + 1.05f * ls, szOut, 0.07f, 0.62f, 0.48f, 0.32f)
        }
        // Angled wooden access ladder climbing between tier 1 & tier 2
        val ladX0 = scafX0 + 2.2f; val ladX1 = scafX0 + 3.6f
        val ladZ = (zMin + zMax) * 0.5f
        val ly0 = scafBaseY + 2.3f * ls; val ly1 = scafBaseY + 5.1f * ls
        for (railOff in floatArrayOf(-0.28f, 0.28f)) {
            addBeam(MatId.TIMBER_BARN, ladX0, ly0, ladZ + railOff, ladX1, ly1, ladZ + railOff, 0.06f, 0.80f, 0.62f, 0.38f)
        }
        for (rung in 0..5) {
            val f = (rung + 0.5f) / 6f
            val rxL = ladX0 + (ladX1 - ladX0) * f
            val ryL = ly0 + (ly1 - ly0) * f
            addBeam(MatId.TIMBER_BARN, rxL, ryL, ladZ - 0.28f, rxL, ryL, ladZ + 0.28f, 0.045f, 0.86f, 0.68f, 0.42f)
        }
        // Freshly stacked oak hull planks waiting on the upper scaffold platform
        addBox(MatId.TIMBER_BARN, scafX1 - 5.2f, scafBaseY + 4.82f * ls, ladZ - 0.38f, scafX1 - 0.8f, scafBaseY + 5.22f * ls, ladZ + 0.38f, 0.94f, 0.82f, 0.62f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
    }

    // 4. Monumental Overhead Timber Shipyard Gantry Derrick Crane straddling Slipway 1!
    val gx = xStart + span * 0.48f
    val gBaseY = keelY(0.48f) - 0.45f * ls
    val gTopY = gBaseY + 14.4f * ls
    val gHalfZ = maxHalfBeam + 3.45f
    for (side in floatArrayOf(-1f, 1f)) {
        val gz = zCenter + side * gHalfZ
        // Granite pier footings
        addBox(MatId.STONE_LIGHT, gx - 2.9f, gBaseY - 1.8f * ls, gz - 0.95f, gx + 2.9f, gBaseY + 0.55f * ls, gz + 0.95f, 0.88f, 0.86f, 0.82f, custom = CustomWorldMat.SHIPYARD_GRANITE_QUAY)
        // Massive A-frame timber crane legs
        addBeam(MatId.TIMBER_DARK, gx - 2.35f, gBaseY + 0.3f * ls, gz, gx - 0.82f, gTopY, gz, 0.36f, 0.62f, 0.50f, 0.38f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
        addBeam(MatId.TIMBER_DARK, gx + 2.35f, gBaseY + 0.3f * ls, gz, gx + 0.82f, gTopY, gz, 0.36f, 0.62f, 0.50f, 0.38f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
        // Horizontal A-frame tie beams + diagonal X-braces
        for (hFrac in floatArrayOf(0.35f, 0.68f)) {
            val ty = gBaseY + (gTopY - gBaseY) * hFrac
            val hw = 2.35f * (1f - hFrac) + 0.82f * hFrac
            addBeam(MatId.TIMBER_DARK, gx - hw, ty, gz, gx + hw, ty, gz, 0.22f, 0.58f, 0.46f, 0.34f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
        }
        // Heavy diagonal knee-braces supporting the overhead gantry bridge
        addBeam(MatId.TIMBER_DARK, gx, gTopY - 3.6f * ls, gz, gx, gTopY - 0.2f * ls, gz - side * 2.8f, 0.26f, 0.60f, 0.48f, 0.36f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
    }

    // Twin overhead timber gantry bridge girders + iron trolley rails + planked operator catwalk
    addBeam(MatId.TIMBER_DARK, gx - 0.82f, gTopY, zCenter - gHalfZ - 1.2f, gx - 0.82f, gTopY, zCenter + gHalfZ + 1.2f, 0.40f, 0.66f, 0.54f, 0.40f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
    addBeam(MatId.TIMBER_DARK, gx + 0.82f, gTopY, zCenter - gHalfZ - 1.2f, gx + 0.82f, gTopY, zCenter + gHalfZ + 1.2f, 0.40f, 0.66f, 0.54f, 0.40f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
    addBeam(MatId.TIMBER_DARK, gx - 0.82f, gTopY + 0.45f * ls, zCenter - gHalfZ - 1.0f, gx - 0.82f, gTopY + 0.45f * ls, zCenter + gHalfZ + 1.0f, 0.11f, 0.72f, 0.74f, 0.78f, custom = CustomWorldMat.SMELTER_IRON)
    addBeam(MatId.TIMBER_DARK, gx + 0.82f, gTopY + 0.45f * ls, zCenter - gHalfZ - 1.0f, gx + 0.82f, gTopY + 0.45f * ls, zCenter + gHalfZ + 1.0f, 0.11f, 0.72f, 0.74f, 0.78f, custom = CustomWorldMat.SMELTER_IRON)
    // Small pitched slate roof housing over the winch trolley!
    addBox(MatId.TIMBER_DARK, gx - 1.35f, gTopY - 0.35f * ls, zCenter - 1.55f, gx + 1.35f, gTopY + 1.05f * ls, zCenter + 1.55f, 0.56f, 0.58f, 0.62f, custom = CustomWorldMat.SMELTER_IRON)
    addQuad(MatId.ROOF_SLATE, gx - 1.75f, gTopY + 1.02f * ls, zCenter - 1.85f, gx + 1.75f, gTopY + 1.02f * ls, zCenter - 1.85f, gx + 1.75f, gTopY + 2.05f * ls, zCenter, gx - 1.75f, gTopY + 2.05f * ls, zCenter, 0f, 0f, 1.5f, 1f, 0.78f, 0.82f, 0.88f, custom = CustomWorldMat.PALACE_MANSARD)
    addQuad(MatId.ROOF_SLATE, gx + 1.75f, gTopY + 1.02f * ls, zCenter + 1.85f, gx - 1.75f, gTopY + 1.02f * ls, zCenter + 1.85f, gx - 1.75f, gTopY + 2.05f * ls, zCenter, gx + 1.75f, gTopY + 2.05f * ls, zCenter, 0f, 0f, 1.5f, 1f, 0.72f, 0.76f, 0.82f, custom = CustomWorldMat.PALACE_MANSARD)
    // Spoked wooden hoist winch wheel on side of gantry trolley
    addSpokedWheel(gx + 1.48f, gTopY + 0.35f * ls, zCenter, radius = 0.85f, alongX = false, spokes = 6)

    // Multi-strand hemp hoist cables + forged iron pulley block lifting a curved oak rib mid-air!
    val hoistY = gBaseY + 8.9f * ls
    addBox(MatId.TIMBER_DARK, gx - 0.32f, hoistY + 0.8f * ls, zCenter - 0.42f, gx + 0.32f, hoistY + 1.45f * ls, zCenter + 0.42f, 0.58f, 0.60f, 0.64f, custom = CustomWorldMat.SMELTER_IRON)
    for (rzOff in floatArrayOf(-0.32f, 0.32f)) {
        addBeam(MatId.CANVAS_COLOR, gx, gTopY - 0.35f * ls, zCenter + rzOff, gx, hoistY + 1.4f * ls, zCenter + rzOff * 0.75f, 0.065f, 0.78f, 0.70f, 0.54f)
    }
    addBeam(MatId.CANVAS_COLOR, gx, hoistY + 0.85f * ls, zCenter, gx, hoistY - 0.10f * ls, zCenter - 1.55f, 0.065f, 0.78f, 0.70f, 0.54f)
    addBeam(MatId.CANVAS_COLOR, gx, hoistY + 0.85f * ls, zCenter, gx, hoistY - 0.10f * ls, zCenter + 1.55f, 0.065f, 0.78f, 0.70f, 0.54f)
    // Suspended curved oak hull rib timber with iron sling straps
    addBeam(MatId.TIMBER_BARN, gx, hoistY + 0.25f * ls, zCenter - 3.1f, gx, hoistY - 0.45f * ls, zCenter - 1.3f, 0.24f, 0.92f, 0.80f, 0.62f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
    addBeam(MatId.TIMBER_BARN, gx, hoistY - 0.45f * ls, zCenter - 1.3f, gx, hoistY - 0.65f * ls, zCenter, 0.25f, 0.92f, 0.80f, 0.62f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
    addBeam(MatId.TIMBER_BARN, gx, hoistY - 0.65f * ls, zCenter, gx, hoistY - 0.45f * ls, zCenter + 1.3f, 0.25f, 0.92f, 0.80f, 0.62f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
    addBeam(MatId.TIMBER_BARN, gx, hoistY - 0.45f * ls, zCenter + 1.3f, gx, hoistY + 0.25f * ls, zCenter + 3.1f, 0.24f, 0.92f, 0.80f, 0.62f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
}

/**
 * SLIPWAY 2 HERO: Ultra-Precision Near-Complete 2-Masted Royal Brigantine / Frigate Ready for Launch!
 * - Smooth 9-station compound curved hull with graceful sheer curve & tumblehome
 * - Hammered copper-sheathed lower hull (WINERY_COPPER_STILL) + pitch-caulked oak upper hull (SHIPYARD_OAK_HULL)
 * - Cream gun-deck strake with 5 recessed gunports per side, crimson port lids & projecting brass cannon muzzles!
 * - Ornate stern captain's gallery with warm glowing mullioned windows, gilded pilasters & brass poop lantern
 * - Carved golden bowsprit figurehead, twin tapered pine masts with slatted crow's nests, furled linen sails,
 *   standing rope shrouds & royal crimson masthead pennant!
 */
internal fun ShipyardMeshBuilder.addReadyToLaunchHull(
    xStart: Float, xEnd: Float,
    yStart: Float, yEnd: Float,
    zCenter: Float
) {
    val span = xEnd - xStart
    fun keelY(u: Float): Float = (yStart + (yEnd - yStart) * u) + 0.74f * ls

    val stations = floatArrayOf(0.09f, 0.19f, 0.31f, 0.45f, 0.59f, 0.72f, 0.83f, 0.92f, 0.98f)
    val widths   = floatArrayOf(1.85f, 2.75f, 3.30f, 3.45f, 3.40f, 3.10f, 2.35f, 1.20f, 0.18f)
    val sheer    = floatArrayOf(0.85f, 0.48f, 0.16f, 0.00f, 0.00f, 0.12f, 0.36f, 0.68f, 1.00f)
    val hullH = 3.35f * ls

    for (i in 0 until stations.size - 1) {
        val u0 = stations[i]; val u1 = stations[i + 1]
        val x0 = xStart + u0 * span; val x1 = xStart + u1 * span
        val ky0 = keelY(u0); val ky1 = keelY(u1)
        val w0 = widths[i]; val w1 = widths[i + 1]
        val kw0 = w0 * 0.36f; val kw1 = w1 * 0.36f
        val sh0 = sheer[i] * ls; val sh1 = sheer[i + 1] * ls
        val copperY0 = ky0 + hullH * 0.44f + sh0 * 0.25f
        val copperY1 = ky1 + hullH * 0.44f + sh1 * 0.25f
        val d0 = ky0 + hullH + sh0
        val d1 = ky1 + hullH + sh1
        val r0 = d0 + 0.88f * ls
        val r1 = d1 + 0.88f * ls

        // 1. Gleaming Hammered Copper-Sheathed Lower Hull below waterline
        addQuad(MatId.TIMBER_DARK, x0, ky0, zCenter - kw0, x1, ky1, zCenter - kw1, x1, copperY1, zCenter - w1 * 0.96f, x0, copperY0, zCenter - w0 * 0.96f, 0f, 0f, 1.4f, 1.0f, 0.96f, 0.74f, 0.56f, custom = CustomWorldMat.WINERY_COPPER_STILL)
        addQuad(MatId.TIMBER_DARK, x1, ky1, zCenter + kw1, x0, ky0, zCenter + kw0, x0, copperY0, zCenter + w0 * 0.96f, x1, copperY1, zCenter + w1 * 0.96f, 0f, 0f, 1.4f, 1.0f, 0.96f, 0.74f, 0.56f, custom = CustomWorldMat.WINERY_COPPER_STILL)

        // 2. Pitch-Caulked Seasoned Oak Main Hull Planking
        addQuad(MatId.TIMBER_BARN, x0, copperY0, zCenter - w0 * 0.96f, x1, copperY1, zCenter - w1 * 0.96f, x1, d1, zCenter - w1 * 1.02f, x0, d0, zCenter - w0 * 1.02f, 0f, 0f, 1.4f, 1.0f, 0.92f, 0.82f, 0.70f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
        addQuad(MatId.TIMBER_BARN, x1, copperY1, zCenter + w1 * 0.96f, x0, copperY0, zCenter + w0 * 0.96f, x0, d0, zCenter + w0 * 1.02f, x1, d1, zCenter + w1 * 1.02f, 0f, 0f, 1.4f, 1.0f, 0.92f, 0.82f, 0.70f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)

        // 3. Cream-Ochre Gun-Deck Bulwark Strake + Dark Oak Cap-Rail & Wale Rub-Rail
        addQuad(MatId.WALL_CREAM, x0, d0, zCenter - w0 * 1.02f, x1, d1, zCenter - w1 * 1.02f, x1, r1, zCenter - w1 * 0.94f, x0, r0, zCenter - w0 * 0.94f, 0f, 0f, 1.0f, 0.4f, 0.95f, 0.86f, 0.66f)
        addQuad(MatId.WALL_CREAM, x1, d1, zCenter + w1 * 1.02f, x0, d0, zCenter + w0 * 1.02f, x0, r0, zCenter + w0 * 0.94f, x1, r1, zCenter + w1 * 0.94f, 0f, 0f, 1.0f, 0.4f, 0.95f, 0.86f, 0.66f)
        for (side in floatArrayOf(-1f, 1f)) {
            addBeam(MatId.TIMBER_DARK, x0, copperY0 + 0.25f * ls, zCenter + side * w0 * 1.00f, x1, copperY1 + 0.25f * ls, zCenter + side * w1 * 1.00f, 0.13f, 0.36f, 0.26f, 0.18f)
            addBeam(MatId.TIMBER_DARK, x0, r0, zCenter + side * w0 * 0.94f, x1, r1, zCenter + side * w1 * 0.94f, 0.13f, 0.44f, 0.30f, 0.20f)
        }

        // 4. Planked Seasoned Oak Main Deck
        addQuad(MatId.TIMBER_BARN, x0, d0, zCenter - w0 * 0.96f, x0, d0, zCenter + w0 * 0.96f, x1, d1, zCenter + w1 * 0.96f, x1, d1, zCenter - w1 * 0.96f, 0f, 0f, 1.6f, 1.6f, 0.94f, 0.84f, 0.70f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)

        // 5. Recessed Gunports, Open Crimson Port Lids & Projecting Brass Naval Cannon Muzzles!
        if (i in 1..5) {
            val xm = (x0 + x1) * 0.5f
            val wm = (w0 + w1) * 0.5f
            val ym = (d0 + d1) * 0.5f - 0.18f * ls
            for (side in floatArrayOf(-1f, 1f)) {
                val gz = zCenter + side * (wm * 1.01f)
                // Dark recessed gunport opening
                addBox(MatId.TIMBER_DARK, xm - 0.42f, ym - 0.32f * ls, gz - 0.12f, xm + 0.42f, ym + 0.36f * ls, gz + 0.12f, 0.12f, 0.10f, 0.09f)
                // Raised crimson-painted hinged gunport lid above port
                addBox(MatId.CANVAS_COLOR, xm - 0.44f, ym + 0.36f * ls, gz + side * 0.05f, xm + 0.44f, ym + 0.50f * ls, gz + side * 0.58f, 0.88f, 0.24f, 0.22f, custom = CustomWorldMat.RALLY_VELVET_DAMASK)
                // Projecting gleaming brass cannon barrel!
                addBeam(MatId.TIMBER_DARK, xm, ym + 0.02f * ls, gz - side * 0.25f, xm, ym + 0.05f * ls, gz + side * 0.82f, 0.12f, 0.96f, 0.76f, 0.42f, custom = CustomWorldMat.WINERY_COPPER_STILL)
            }
        }
    }

    // 6. Ornate Raised Stern Quarterdeck, Captain's Cabin, Glowing Gallery Windows & Brass Stern Lantern!
    val stX = xStart + 0.09f * span
    val stY = keelY(0.09f) + hullH + sheer[0] * ls
    addBox(MatId.TIMBER_BARN, stX - 0.3f, stY - 0.2f * ls, zCenter - 2.15f, stX + 5.2f, stY + 2.05f * ls, zCenter + 2.15f, 0.84f, 0.70f, 0.54f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
    // Poop deck cornice + gilded stern molding
    addBox(MatId.TIMBER_DARK, stX - 0.45f, stY + 1.98f * ls, zCenter - 2.28f, stX + 5.35f, stY + 2.24f * ls, zCenter + 2.28f, 0.98f, 0.84f, 0.38f, custom = CustomWorldMat.PALACE_GOLD)
    // 4 Warm Glowing Mullioned Stern Gallery Windows on transom (-X face)
    for (wi in -1..2) {
        val wz = zCenter + (wi - 0.5f) * 0.98f
        addBox(MatId.CANVAS_COLOR, stX - 0.38f, stY + 0.55f * ls, wz - 0.32f, stX - 0.26f, stY + 1.62f * ls, wz + 0.32f, 1.0f, 0.86f, 0.48f)
        addBox(MatId.TIMBER_DARK, stX - 0.42f, stY + 0.50f * ls, wz - 0.38f, stX - 0.34f, stY + 1.68f * ls, wz - 0.30f, 0.96f, 0.82f, 0.36f, custom = CustomWorldMat.PALACE_GOLD)
        addBox(MatId.TIMBER_DARK, stX - 0.42f, stY + 0.50f * ls, wz + 0.30f, stX - 0.34f, stY + 1.68f * ls, wz + 0.38f, 0.96f, 0.82f, 0.36f, custom = CustomWorldMat.PALACE_GOLD)
    }
    // Ornate Gilded Brass Poop-Deck Stern Lantern
    addCylinder(MatId.TIMBER_DARK, stX - 0.25f, stY + 2.20f * ls, zCenter, 0.10f, 0.08f, stY + 3.05f * ls, 6, 0.96f, 0.82f, 0.36f, custom = CustomWorldMat.PALACE_GOLD)
    addCylinder(MatId.CANVAS_COLOR, stX - 0.25f, stY + 3.02f * ls, zCenter, 0.24f, 0.30f, stY + 3.68f * ls, 6, 1.0f, 0.90f, 0.54f)
    addCylinder(MatId.TIMBER_DARK, stX - 0.25f, stY + 3.68f * ls, zCenter, 0.34f, 0.06f, stY + 4.10f * ls, 6, 0.98f, 0.84f, 0.38f, custom = CustomWorldMat.PALACE_GOLD)
    // Ship's Helm Wheel on Quarterdeck + Central Deck Cargo Hatch Grating
    addSpokedWheel(stX + 4.4f, stY + 2.90f * ls, zCenter, radius = 0.62f, alongX = false, spokes = 8)
    val midDeckX = xStart + 0.56f * span
    val midDeckY = keelY(0.56f) + hullH
    addBox(MatId.TIMBER_DARK, midDeckX - 1.45f, midDeckY - 0.05f, zCenter - 1.10f, midDeckX + 1.45f, midDeckY + 0.38f * ls, zCenter + 1.10f, 0.52f, 0.38f, 0.24f)

    // 7. Sweeping Bowsprit, Jibboom, Catheads & Carved Golden Figurehead (+X facing river!)
    val bowX = xStart + 0.97f * span
    val bowY = keelY(0.97f) + hullH + sheer[8] * ls
    addBeam(MatId.TIMBER_BARN, bowX - 2.2f, bowY - 0.15f * ls, zCenter, bowX + 5.6f, bowY + 2.85f * ls, zCenter, 0.24f, 0.88f, 0.76f, 0.58f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
    addBeam(MatId.TIMBER_BARN, bowX + 3.6f, bowY + 2.05f * ls, zCenter, bowX + 7.4f, bowY + 3.65f * ls, zCenter, 0.13f, 0.86f, 0.72f, 0.52f)
    // Golden figurehead statue + scrollwork under bowsprit
    addBeam(MatId.TIMBER_BARN, bowX - 0.6f, bowY - 1.35f * ls, zCenter, bowX + 1.25f, bowY + 0.15f * ls, zCenter, 0.26f, 0.98f, 0.84f, 0.38f, custom = CustomWorldMat.PALACE_GOLD)
    addCylinder(MatId.TIMBER_BARN, bowX + 1.35f, bowY - 0.20f * ls, zCenter, 0.26f, 0.18f, bowY + 0.85f * ls, 8, 1.0f, 0.88f, 0.42f, custom = CustomWorldMat.PALACE_GOLD)

    // 8. Twin Tapered Pine Masts with Iron Hoops, Slatted Crow's Nests, Furled Linen Sails & Standing Rigging!
    val mastUs = floatArrayOf(0.44f, 0.74f)
    val mastTops = ArrayList<FloatArray>()
    for (mi in mastUs.indices) {
        val mu = mastUs[mi]
        val mx = xStart + mu * span
        val my = keelY(mu) + hullH + 0.10f * ls
        val mh = (if (mi == 0) 13.4f else 11.6f) * ls
        addCylinder(MatId.TIMBER_BARN, mx, my, zCenter, 0.34f, 0.14f, my + mh, 9, 0.90f, 0.78f, 0.60f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
        mastTops.add(floatArrayOf(mx, my + mh))

        // Forged iron mast reinforcement bands
        for (bf in floatArrayOf(0.22f, 0.42f, 0.62f)) {
            addCylinder(MatId.TIMBER_DARK, mx, my + mh * bf, zCenter, 0.30f - bf * 0.12f, 0.30f - bf * 0.12f, my + mh * bf + 0.18f * ls, 8, 0.56f, 0.58f, 0.62f, capTop = false, custom = CustomWorldMat.SMELTER_IRON)
        }
        // Slatted Wooden Crow's Nest Fighting Top!
        val cnY = my + mh * 0.58f
        addBox(MatId.TIMBER_DARK, mx - 0.95f, cnY - 0.18f * ls, zCenter - 1.25f, mx + 0.95f, cnY + 0.08f * ls, zCenter + 1.25f, 0.52f, 0.38f, 0.24f)
        addBox(MatId.TIMBER_BARN, mx - 1.00f, cnY + 0.06f * ls, zCenter - 1.30f, mx + 1.00f, cnY + 0.58f * ls, zCenter - 1.18f, 0.76f, 0.60f, 0.42f)
        addBox(MatId.TIMBER_BARN, mx - 1.00f, cnY + 0.06f * ls, zCenter + 1.18f, mx + 1.00f, cnY + 0.58f * ls, zCenter + 1.30f, 0.76f, 0.60f, 0.42f)
        addBox(MatId.TIMBER_BARN, mx - 1.00f, cnY + 0.06f * ls, zCenter - 1.18f, mx - 0.88f, cnY + 0.58f * ls, zCenter + 1.18f, 0.76f, 0.60f, 0.42f)
        addBox(MatId.TIMBER_BARN, mx + 0.88f, cnY + 0.06f * ls, zCenter - 1.18f, mx + 1.00f, cnY + 0.58f * ls, zCenter + 1.18f, 0.76f, 0.60f, 0.42f)

        // Lower & Topsail Cross-Yards + Furled Cylindrical Stitched Linen Sails lashed beneath!
        val yardLevels = floatArrayOf(0.50f, 0.78f)
        val yardHalfLens = floatArrayOf(if (mi == 0) 4.4f else 3.8f, if (mi == 0) 3.1f else 2.6f)
        for (yi in yardLevels.indices) {
            val yy = my + mh * yardLevels[yi]
            val yhl = yardHalfLens[yi]
            addBeam(MatId.TIMBER_DARK, mx, yy, zCenter - yhl, mx, yy, zCenter + yhl, 0.12f, 0.50f, 0.36f, 0.22f)
            // Furled cream linen sail bundle lashed along the yard!
            addBeam(MatId.CANVAS_COLOR, mx + 0.18f, yy - 0.20f * ls, zCenter - yhl * 0.90f, mx + 0.18f, yy - 0.20f * ls, zCenter + yhl * 0.90f, 0.24f, 0.97f, 0.94f, 0.86f, custom = CustomWorldMat.SHIPYARD_SAILCLOTH)
        }

        // Standing Rope Shrouds fanning down from Crow's Nest to Port & Starboard Chainplates!
        for (side in floatArrayOf(-1f, 1f)) {
            for (shOff in floatArrayOf(-0.95f, 0.0f, 0.95f)) {
                addBeam(MatId.CANVAS_COLOR, mx, cnY, zCenter + side * 0.45f, mx + shOff, my + 0.80f * ls, zCenter + side * 3.15f, 0.042f, 0.48f, 0.40f, 0.30f)
            }
        }
        // Fluttering Royal Naval Pennant at Masthead
        addQuad(
            MatId.CANVAS_COLOR,
            mx, my + mh, zCenter,
            mx, my + mh - 0.65f * ls, zCenter,
            mx - 3.6f, my + mh - 0.22f * ls, zCenter + 0.25f,
            mx - 3.6f, my + mh - 0.05f * ls, zCenter + 0.25f,
            0f, 0f, 1f, 1f,
            0.94f, 0.22f, 0.22f,
            custom = CustomWorldMat.RALLY_VELVET_DAMASK
        )
    }
    // Fore-and-aft standing stays connecting bowsprit -> foremast -> mainmast -> stern!
    val mainTop = mastTops[0]; val foreTop = mastTops[1]
    addBeam(MatId.CANVAS_COLOR, bowX + 5.2f, bowY + 2.65f * ls, zCenter, foreTop[0], foreTop[1] - 0.6f * ls, zCenter, 0.055f, 0.52f, 0.44f, 0.32f)
    addBeam(MatId.CANVAS_COLOR, foreTop[0], foreTop[1] - 0.8f * ls, zCenter, mainTop[0], mainTop[1] - 0.8f * ls, zCenter, 0.055f, 0.52f, 0.44f, 0.32f)
    addBeam(MatId.CANVAS_COLOR, mainTop[0], mainTop[1] - 0.8f * ls, zCenter, stX + 0.5f, stY + 2.1f * ls, zCenter, 0.050f, 0.52f, 0.44f, 0.32f)

    // 9. Greased Launch Cradle Beams & Angled Oak Shoring Props along Slipway 2
    for (pu in floatArrayOf(0.24f, 0.44f, 0.64f, 0.80f)) {
        val px = xStart + pu * span
        val ky = keelY(pu)
        for (side in floatArrayOf(-1f, 1f)) {
            addBeam(MatId.TIMBER_DARK, px, ky - 0.28f * ls, zCenter + side * 4.45f, px, ky + 2.45f * ls, zCenter + side * 2.95f, 0.16f, 0.60f, 0.48f, 0.36f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
            // Wooden launch wedge block under bilge
            addBox(MatId.TIMBER_BARN, px - 0.45f, ky - 0.18f * ls, zCenter + side * 2.1f - 0.45f, px + 0.45f, ky + 0.62f * ls, zCenter + side * 2.1f + 0.45f, 0.78f, 0.62f, 0.42f)
        }
    }
}

/**
 * FITTING-OUT RIVER HERO: Ultra-Precision 7-Station Floating Royal Caravel / Sloop!
 * - Sculpted copper-bottomed & oak-planked hull floating beside the Fitting-Out Pier
 * - Raised stern cabin with glowing transom windows, gilded trim, brass lantern & hinged oak rudder
 * - Tall mainmast + crow's nest + angled bowsprit + standing shrouds
 * - Multi-segment 3D CURVED BILLOWING STITCHED LINEN SAILS (SHIPYARD_SAILCLOTH with river breeze sway!)
 * - Mooring hawsers tied to the Fitting-Out Pier + lashed shipwright work-raft with oars & pitch barrel!
 */
internal fun ShipyardMeshBuilder.addOutfittingSloop(
    cx: Float,
    waterY: Float,
    cz: Float,
    pierZ: Float,
    pierY: Float
) {
    val keelY = waterY - 1.05f * ls
    val waterLineY = waterY + 0.38f * ls
    val deckY = waterY + 2.05f * ls
    val halfL = 9.0f
    val halfB = 2.75f

    val xs = floatArrayOf(-1.00f, -0.74f, -0.40f, 0.00f, 0.42f, 0.76f, 1.00f)
    val ws = floatArrayOf(0.52f, 0.84f, 0.98f, 1.00f, 0.88f, 0.56f, 0.08f)
    val sh = floatArrayOf(0.65f, 0.36f, 0.12f, 0.00f, 0.10f, 0.38f, 0.76f)

    for (i in 0 until xs.size - 1) {
        val x0 = cx + xs[i] * halfL; val x1 = cx + xs[i + 1] * halfL
        val w0 = halfB * ws[i]; val w1 = halfB * ws[i + 1]
        val d0 = deckY + sh[i] * ls; val d1 = deckY + sh[i + 1] * ls
        val r0 = d0 + 0.62f * ls; val r1 = d1 + 0.62f * ls

        // Copper-sheathed lower waterline strake
        addQuad(MatId.TIMBER_DARK, x0, keelY, cz - w0 * 0.44f, x1, keelY, cz - w1 * 0.44f, x1, waterLineY, cz - w1 * 0.95f, x0, waterLineY, cz - w0 * 0.95f, 0f, 0f, 1.2f, 0.8f, 0.95f, 0.72f, 0.54f, custom = CustomWorldMat.WINERY_COPPER_STILL)
        addQuad(MatId.TIMBER_DARK, x1, keelY, cz + w1 * 0.44f, x0, keelY, cz + w0 * 0.44f, x0, waterLineY, cz + w0 * 0.95f, x1, waterLineY, cz + w1 * 0.95f, 0f, 0f, 1.2f, 0.8f, 0.95f, 0.72f, 0.54f, custom = CustomWorldMat.WINERY_COPPER_STILL)
        // Pitch-caulked oak topside planking
        addQuad(MatId.TIMBER_BARN, x0, waterLineY, cz - w0 * 0.95f, x1, waterLineY, cz - w1 * 0.95f, x1, d1, cz - w1 * 1.02f, x0, d0, cz - w0 * 1.02f, 0f, 0f, 1.2f, 1.0f, 0.90f, 0.80f, 0.68f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
        addQuad(MatId.TIMBER_BARN, x1, waterLineY, cz + w1 * 0.95f, x0, waterLineY, cz + w0 * 0.95f, x0, d0, cz + w0 * 1.02f, x1, d1, cz + w1 * 1.02f, 0f, 0f, 1.2f, 1.0f, 0.90f, 0.80f, 0.68f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
        // Cream bulwark rail + dark oak cap-rail
        addQuad(MatId.WALL_CREAM, x0, d0, cz - w0 * 1.02f, x1, d1, cz - w1 * 1.02f, x1, r1, cz - w1 * 0.94f, x0, r0, cz - w0 * 0.94f, 0f, 0f, 1f, 0.4f, 0.96f, 0.88f, 0.70f)
        addQuad(MatId.WALL_CREAM, x1, d1, cz + w1 * 1.02f, x0, d0, cz + w0 * 1.02f, x0, r0, cz + w0 * 0.94f, x1, r1, cz + w1 * 0.94f, 0f, 0f, 1f, 0.4f, 0.96f, 0.88f, 0.70f)
        for (side in floatArrayOf(-1f, 1f)) {
            addBeam(MatId.TIMBER_DARK, x0, r0, cz + side * w0 * 0.94f, x1, r1, cz + side * w1 * 0.94f, 0.10f, 0.44f, 0.30f, 0.18f)
        }
        // Oak planked main deck
        addQuad(MatId.TIMBER_BARN, x0, d0, cz - w0 * 0.96f, x0, d0, cz + w0 * 0.96f, x1, d1, cz + w1 * 0.96f, x1, d1, cz - w1 * 0.96f, 0f, 0f, 1.4f, 1.4f, 0.94f, 0.84f, 0.70f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
    }

    // Raised Stern Cabin, Glowing Transom Windows, Brass Poop Lantern & Hinged Oak Rudder!
    val sternX = cx - halfL
    val sternY = deckY + sh[0] * ls
    addBox(MatId.TIMBER_BARN, sternX - 0.15f, sternY - 0.1f * ls, cz - 1.55f, sternX + 3.8f, sternY + 1.55f * ls, cz + 1.55f, 0.84f, 0.70f, 0.54f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
    addBox(MatId.TIMBER_DARK, sternX - 0.25f, sternY + 1.50f * ls, cz - 1.65f, sternX + 3.9f, sternY + 1.72f * ls, cz + 1.65f, 0.98f, 0.84f, 0.38f, custom = CustomWorldMat.PALACE_GOLD)
    for (wzOff in floatArrayOf(-0.68f, 0.0f, 0.68f)) {
        addBox(MatId.CANVAS_COLOR, sternX - 0.22f, sternY + 0.42f * ls, cz + wzOff - 0.22f, sternX - 0.12f, sternY + 1.22f * ls, cz + wzOff + 0.22f, 1.0f, 0.86f, 0.48f)
    }
    // Brass Stern Lantern
    addCylinder(MatId.CANVAS_COLOR, sternX - 0.15f, sternY + 1.95f * ls, cz, 0.18f, 0.24f, sternY + 2.52f * ls, 6, 1.0f, 0.90f, 0.54f)
    addCylinder(MatId.TIMBER_DARK, sternX - 0.15f, sternY + 2.52f * ls, cz, 0.28f, 0.05f, sternY + 2.86f * ls, 6, 0.98f, 0.84f, 0.38f, custom = CustomWorldMat.PALACE_GOLD)
    // Hinged Oak Rudder dipping into the river + iron pintles
    addBox(MatId.TIMBER_DARK, sternX - 1.05f, waterY - 0.85f * ls, cz - 0.14f, sternX + 0.05f, sternY + 0.15f * ls, cz + 0.14f, 0.68f, 0.56f, 0.42f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
    addBox(MatId.TIMBER_DARK, sternX - 0.85f, waterY + 0.45f * ls, cz - 0.18f, sternX + 0.12f, waterY + 0.62f * ls, cz + 0.18f, 0.62f, 0.64f, 0.68f, custom = CustomWorldMat.SMELTER_IRON)

    // Angled Bowsprit + Gilded Scrollwork (+X)
    val bowX = cx + halfL
    val bowY = deckY + sh[6] * ls
    addBeam(MatId.TIMBER_BARN, bowX - 1.6f, bowY, cz, bowX + 4.4f, bowY + 2.15f * ls, cz, 0.18f, 0.88f, 0.76f, 0.58f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
    addCylinder(MatId.TIMBER_BARN, bowX + 0.55f, bowY - 0.45f * ls, cz, 0.20f, 0.14f, bowY + 0.35f * ls, 7, 1.0f, 0.86f, 0.40f, custom = CustomWorldMat.PALACE_GOLD)

    // Mainmast, Slatted Crow's Nest, Cross-Yards & 3D BILLOWING STITCHED LINEN SAILS!
    val mastX = cx + 0.8f
    val mastH = 12.2f * ls
    addCylinder(MatId.TIMBER_BARN, mastX, deckY, cz, 0.28f, 0.12f, deckY + mastH, 9, 0.90f, 0.78f, 0.60f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
    // Crow's Nest
    val cnY = deckY + mastH * 0.62f
    addBox(MatId.TIMBER_DARK, mastX - 0.75f, cnY - 0.12f * ls, cz - 0.95f, mastX + 0.75f, cnY + 0.36f * ls, cz + 0.95f, 0.56f, 0.42f, 0.26f)
    // Main Course Yard + Topsail Yard
    val mainYardY = deckY + mastH * 0.54f
    val topYardY = deckY + mastH * 0.84f
    addBeam(MatId.TIMBER_DARK, mastX, mainYardY, cz - 4.1f, mastX, mainYardY, cz + 4.1f, 0.12f, 0.50f, 0.36f, 0.22f)
    addBeam(MatId.TIMBER_DARK, mastX, topYardY, cz - 2.9f, mastX, topYardY, cz + 2.9f, 0.09f, 0.50f, 0.36f, 0.22f)

    // Curved 3D Billowing Main Course Sail & Topsail (double-sided stitched linen sailcloth!)
    addCurvedSail(
        xTop = mastX + 0.15f,
        yTop = mainYardY - 0.08f * ls,
        z0 = cz - 3.85f,
        z1 = cz + 3.85f,
        yBot = deckY + 2.35f * ls,
        bellyX = 1.45f,
        dropForwardX = 0.55f,
        segsZ = 6,
        segsY = 5
    )
    addCurvedSail(
        xTop = mastX + 0.12f,
        yTop = topYardY - 0.06f * ls,
        z0 = cz - 2.65f,
        z1 = cz + 2.65f,
        yBot = mainYardY + 0.55f * ls,
        bellyX = 1.05f,
        dropForwardX = 0.38f,
        segsZ = 5,
        segsY = 4
    )
    // Standing Shrouds, Forestay & Royal Naval Pennant
    for (side in floatArrayOf(-1f, 1f)) {
        for (offX in floatArrayOf(-0.65f, 0.0f, 0.65f)) {
            addBeam(MatId.CANVAS_COLOR, mastX, cnY, cz + side * 0.35f, mastX + offX, deckY + 0.60f * ls, cz + side * (halfB * 0.96f), 0.04f, 0.48f, 0.40f, 0.30f)
        }
    }
    addBeam(MatId.CANVAS_COLOR, mastX, deckY + mastH - 0.5f * ls, cz, bowX + 4.1f, bowY + 2.0f * ls, cz, 0.05f, 0.52f, 0.44f, 0.32f)
    addBeam(MatId.CANVAS_COLOR, mastX, deckY + mastH - 0.5f * ls, cz, sternX + 0.6f, sternY + 1.65f * ls, cz, 0.045f, 0.52f, 0.44f, 0.32f)
    addQuad(
        MatId.CANVAS_COLOR,
        mastX, deckY + mastH, cz,
        mastX, deckY + mastH - 0.55f * ls, cz,
        mastX - 3.0f, deckY + mastH - 0.18f * ls, cz + 0.22f,
        mastX - 3.0f, deckY + mastH - 0.04f * ls, cz + 0.22f,
        0f, 0f, 1f, 1f,
        0.94f, 0.22f, 0.22f,
        custom = CustomWorldMat.RALLY_VELVET_DAMASK
    )

    // Twin Mooring Hawsers tying the Sloop to the Fitting-Out Pier bollards!
    addBeam(MatId.CANVAS_COLOR, cx - 4.8f, deckY + 0.65f * ls, cz + halfB * 0.85f, cx - 5.8f, pierY + 0.42f * ls, pierZ - 2.35f, 0.065f, 0.78f, 0.68f, 0.50f)
    addBeam(MatId.CANVAS_COLOR, cx + 5.2f, deckY + 0.70f * ls, cz + halfB * 0.72f, cx + 6.4f, pierY + 0.42f * ls, pierZ - 2.35f, 0.065f, 0.78f, 0.68f, 0.50f)

    // Lashed Shipwright Work-Raft moored alongside with wooden oars & oak pitch barrel!
    val raftZ = cz - 4.35f
    addBox(MatId.TIMBER_BARN, cx - 2.7f, waterY - 0.14f, raftZ - 1.15f, cx + 2.7f, waterY + 0.30f * ls, raftZ + 1.15f, 0.86f, 0.76f, 0.62f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
    for (lx in floatArrayOf(cx - 2.1f, cx + 2.1f)) {
        addBeam(MatId.TIMBER_DARK, lx, waterY + 0.32f * ls, raftZ - 1.12f, lx, waterY + 0.32f * ls, raftZ + 1.12f, 0.10f, 0.50f, 0.36f, 0.22f)
    }
    addOakBarrel(cx - 1.25f, waterY + 0.30f * ls, raftZ - 0.25f, r = 0.38f, h = 0.92f)
    addBeam(MatId.TIMBER_BARN, cx - 0.2f, waterY + 0.38f * ls, raftZ + 0.35f, cx + 2.35f, waterY + 0.38f * ls, raftZ - 0.15f, 0.06f, 0.84f, 0.68f, 0.44f)
    addBeam(MatId.TIMBER_BARN, cx - 0.1f, waterY + 0.38f * ls, raftZ + 0.65f, cx + 2.25f, waterY + 0.38f * ls, raftZ + 0.30f, 0.06f, 0.84f, 0.68f, 0.44f)
}
