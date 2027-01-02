package com.example.anno3d

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/**
 * Ultra-Precision Trading Post Piers, Pivoting Pier Cargo Crane & Sculpted Royal Merchant
 * Trading Schooner for the Anno 1800 Grand Maritime Trading Post ("아노 무역소").
 *
 * Uses photorealistic PBR materials:
 * - SHIPYARD_OAK_HULL: seasoned oak ship planking, pier decking & crane timbers
 * - SHIPYARD_GRANITE_QUAY: dressed maritime granite stairs & octagonal crane pedestal
 * - SHIPYARD_SAILCLOTH: hand-woven double-stitched linen sails with gentle coastal breeze sway
 * - HARBOR_VERDIGRIS_COPPER: oxidized standing-seam copper lantern hoods & crane cap
 * - WINERY_COPPER_STILL: hammered copper lower hull sheathing & brass fittings
 * - PALACE_GOLD: gilded merchant sheer stripes, figurehead, stern gallery trim & finials
 * - SMELTER_IRON: forged iron piling collars, slew ring, mast bands, rudder pintles & anchor
 * - WINERY_OAK_STAVE: hooped oak wine & spice trade casks
 * - RALLY_VELVET_DAMASK: crimson guild masthead pennants & sail heraldry bands
 */

/**
 * Heavy Oak-Planked Timber Merchant Trading Pier extending into the river on iron-banded
 * cross-braced oak pilings, with dressed granite quay stairs, pierhead verdigris lantern,
 * cast-iron twin-horn bollards with coiled hawsers, and edge-staged cargo (keeping center
 * lanes and worker anchor points unobstructed).
 */
internal fun KontorMeshBuilder.addTradingTimberPier(
    xStart: Float,
    xEnd: Float,
    zCenter: Float,
    halfW: Float,
    qy: Float,
    pierY: Float,
    wy: Float,
    bedY: Float,
    isNorthPier: Boolean
) {
    // Dressed granite stairway landing descending cleanly from quayY down to pierY
    val steps = 5
    for (st in 0 until steps) {
        val frac = (st + 1).toFloat() / steps
        val sy = qy - (qy - pierY) * frac
        val sx0 = -1.6f + st * 0.72f
        addBox(
            MatId.STONE_LIGHT,
            sx0, bedY, zCenter - halfW * 0.84f,
            sx0 + 0.82f, sy, zCenter + halfW * 0.84f,
            0.90f, 0.88f, 0.84f,
            uTile = 0.24f,
            custom = CustomWorldMat.SHIPYARD_GRANITE_QUAY
        )
    }
    // Granite stair cheek parapets
    for (side in floatArrayOf(-1f, 1f)) {
        val wz = zCenter + side * (halfW * 0.88f)
        addBox(
            MatId.STONE_LIGHT,
            -1.65f, pierY, wz - 0.24f,
            2.15f, qy + 0.42f * ls, wz + 0.24f,
            0.92f, 0.90f, 0.86f,
            custom = CustomWorldMat.SHIPYARD_GRANITE_QUAY
        )
    }

    // Heavy Seasoned-Oak Planked Pier Deck (SHIPYARD_OAK_HULL) + outer timber curbs + end bumper
    val deckStart = xStart + 1.85f
    val deckH = 0.56f * ls
    addBox(
        MatId.TIMBER_BARN,
        deckStart, pierY - deckH, zCenter - halfW,
        xEnd, pierY, zCenter + halfW,
        0.90f, 0.80f, 0.68f,
        uTile = 0.22f,
        custom = CustomWorldMat.SHIPYARD_OAK_HULL
    )
    addBox(MatId.TIMBER_DARK, deckStart, pierY, zCenter - halfW, xEnd, pierY + 0.28f * ls, zCenter - halfW + 0.34f, 0.52f, 0.40f, 0.28f)
    addBox(MatId.TIMBER_DARK, deckStart, pierY, zCenter + halfW - 0.34f, xEnd, pierY + 0.28f * ls, zCenter + halfW, 0.52f, 0.40f, 0.28f)
    addBox(MatId.TIMBER_DARK, xEnd - 0.40f, pierY - deckH, zCenter - halfW - 0.08f, xEnd + 0.12f, pierY + 0.32f * ls, zCenter + halfW + 0.08f, 0.46f, 0.34f, 0.22f)

    // Cross-braced oak pilings with forged iron collars & caps planted deep into riverbed
    val cols = 6
    var prevPx = -1f
    for (i in 0 until cols) {
        val px = deckStart + 1.4f + (i.toFloat() / (cols - 1)) * (xEnd - deckStart - 2.6f)
        for (side in floatArrayOf(-1f, 1f)) {
            val pileZ = zCenter + side * (halfW - 0.42f)
            addCylinder(
                MatId.TIMBER_DARK, px, bedY, pileZ,
                0.42f, 0.36f, (pierY - bedY) + 0.92f * ls, 8,
                0.56f, 0.46f, 0.36f,
                custom = CustomWorldMat.SHIPYARD_OAK_HULL
            )
            // Forged iron piling hoop below deck + iron post cap above deck
            addCylinder(
                MatId.TIMBER_DARK, px, pierY - 0.72f * ls, pileZ,
                0.44f, 0.44f, 0.20f * ls, 8,
                0.58f, 0.60f, 0.64f,
                capTop = false,
                custom = CustomWorldMat.SMELTER_IRON
            )
            addCylinder(
                MatId.TIMBER_DARK, px, pierY + 0.88f * ls, pileZ,
                0.38f, 0.35f, 0.12f * ls, 8,
                0.60f, 0.62f, 0.66f,
                custom = CustomWorldMat.SMELTER_IRON
            )
        }
        // Transverse cross-beam & diagonal X-braces under deck
        addBeam(
            MatId.TIMBER_DARK,
            px, pierY - 0.85f * ls, zCenter - halfW + 0.42f,
            px, pierY - 0.85f * ls, zCenter + halfW - 0.42f,
            0.22f, 0.48f, 0.36f, 0.26f,
            custom = CustomWorldMat.SHIPYARD_OAK_HULL
        )
        addBeam(
            MatId.TIMBER_DARK,
            px, wy + 0.12f, zCenter - halfW + 0.42f,
            px, pierY - 0.65f * ls, zCenter + halfW - 0.42f,
            0.14f, 0.44f, 0.32f, 0.22f
        )
        addBeam(
            MatId.TIMBER_DARK,
            px, wy + 0.12f, zCenter + halfW - 0.42f,
            px, pierY - 0.65f * ls, zCenter - halfW + 0.42f,
            0.14f, 0.44f, 0.32f, 0.22f
        )
        if (prevPx > 0f) {
            for (side in floatArrayOf(-1f, 1f)) {
                val bz = zCenter + side * (halfW - 0.42f)
                addBeam(MatId.TIMBER_DARK, prevPx, wy + 0.18f, bz, px, pierY - 0.72f * ls, bz, 0.14f, 0.44f, 0.32f, 0.22f)
            }
        }
        prevPx = px
    }

    // Pierhead verdigris-copper lantern post + twin-horn iron bollards with coiled hawsers
    val lanternZ = if (isNorthPier) zCenter - halfW + 0.68f else zCenter + halfW - 0.68f
    val bollardZ = if (isNorthPier) zCenter + halfW - 0.68f else zCenter - halfW + 0.68f
    addLanternPost(xEnd - 1.1f, pierY, lanternZ)
    addMooringBollard(xEnd - 1.1f, pierY, bollardZ)
    addMooringBollard(xEnd - 8.5f, pierY, bollardZ)
    addMooringBollard(deckStart + 3.2f, pierY, bollardZ)

    // Neatly staged trade cargo along the outer pier edge (keeps central porter lane & clerk at (15.5, -12.0) clear!)
    val cargoZ = if (isNorthPier) zCenter - halfW + 1.05f else zCenter + halfW - 1.05f
    addCargoCrate(xEnd - 4.8f, pierY, cargoZ, 1.12f, if (isNorthPier) 0.14f else -0.18f)
    addBarrel(xEnd - 3.3f, pierY, cargoZ, 0.44f, 1.02f * ls)
    if (!isNorthPier) {
        addCargoCrate(11.5f, pierY, cargoZ, 1.18f, 0.22f)
        addBarrel(13.1f, pierY, cargoZ, 0.45f, 1.05f * ls)
        addBarrel(14.0f, pierY, cargoZ - 0.22f, 0.42f, 0.98f * ls)
    }
}

/**
 * Compact Pivoting Timber & Granite Pier Cargo Crane seated cleanly along the outer edge of the
 * North Trading Pier (leaving the central porter lane and clerk at (15.5, -12.0) unobstructed!),
 * with an octagonal granite base, iron slew ring, oak crane house, copper cap, spoked hoist wheel,
 * trussed twin-beam jib boom reaching over the Merchant Schooner, and suspended trade crate.
 */
internal fun KontorMeshBuilder.addTradingPierCrane(
    crX: Float,
    pierY: Float,
    crZ: Float,
    boomAngle: Float
) {
    val c = cos(boomAngle)
    val s = sin(boomAngle)

    // Octagonal dressed granite pedestal + forged iron slew ring
    addCylinder(
        MatId.STONE_LIGHT, crX, pierY, crZ,
        1.55f, 1.38f, 1.05f * ls, 8,
        0.90f, 0.88f, 0.84f,
        custom = CustomWorldMat.SHIPYARD_GRANITE_QUAY
    )
    addCylinder(
        MatId.TIMBER_DARK, crX, pierY + 1.02f * ls, crZ,
        1.28f, 1.28f, 0.24f * ls, 10,
        0.56f, 0.58f, 0.62f,
        custom = CustomWorldMat.SMELTER_IRON
    )

    // Rotating seasoned-oak crane operator house + glowing amber window + copper cap & gold finial
    addRotBox(
        MatId.TIMBER_BARN, crX, pierY + 1.22f * ls, crZ,
        1.22f, pierY + 3.95f * ls, 1.16f, boomAngle,
        0.88f, 0.78f, 0.66f, uTile = 0.30f,
        custom = CustomWorldMat.SHIPYARD_OAK_HULL
    )
    val winX = crX + c * 1.24f
    val winZ = crZ - s * 1.24f
    addRotBox(MatId.CANVAS_COLOR, winX, pierY + 2.25f * ls, winZ, 0.08f, pierY + 3.20f * ls, 0.48f, boomAngle, 1.0f, 0.88f, 0.52f)
    addRotBox(
        MatId.ROOF_COPPER, crX, pierY + 3.90f * ls, crZ,
        1.48f, pierY + 4.45f * ls, 1.42f, boomAngle,
        0.84f, 0.96f, 0.90f,
        custom = CustomWorldMat.HARBOR_VERDIGRIS_COPPER
    )
    addRotBox(
        MatId.ROOF_COPPER, crX, pierY + 4.42f * ls, crZ,
        0.96f, pierY + 4.92f * ls, 0.90f, boomAngle,
        0.80f, 0.92f, 0.86f,
        custom = CustomWorldMat.HARBOR_VERDIGRIS_COPPER
    )
    addCylinder(
        MatId.TIMBER_BARN, crX, pierY + 4.90f * ls, crZ,
        0.10f, 0.04f, 1.05f * ls, 6,
        0.98f, 0.84f, 0.38f,
        custom = CustomWorldMat.PALACE_GOLD
    )

    // External spoked wooden hoist drum wheel mounted on side of crane house
    val whX = crX + s * 1.32f
    val whZ = crZ + c * 1.32f
    addSpokedWheel(whX, pierY + 2.45f * ls, whZ, radius = 0.85f, rotY = boomAngle, spokes = 8)

    // Trussed Twin-Beam Oak Jib Boom reaching out over the docked Merchant Trading Schooner!
    val reach = 7.4f
    val tipX = crX + c * reach
    val tipZ = crZ - s * reach
    val tipY = pierY + 9.4f * ls
    val midX = crX + c * (reach * 0.5f)
    val midZ = crZ - s * (reach * 0.5f)
    val sideX = s * 0.34f
    val sideZ = c * 0.34f
    for (dir in floatArrayOf(-1f, 1f)) {
        addBeam(
            MatId.TIMBER_DARK,
            crX + sideX * dir, pierY + 2.0f * ls, crZ + sideZ * dir,
            tipX + sideX * dir * 0.32f, tipY, tipZ + sideZ * dir * 0.32f,
            0.18f, 0.64f, 0.52f, 0.38f,
            custom = CustomWorldMat.SHIPYARD_OAK_HULL
        )
    }
    // Iron tension tie-rod, lower oak compression strut, and forged iron pulley block at jib tip
    addBeam(
        MatId.TIMBER_DARK,
        crX - c * 0.55f, pierY + 4.75f * ls, crZ + s * 0.55f,
        tipX, tipY + 0.12f * ls, tipZ,
        0.10f, 0.56f, 0.58f, 0.62f,
        custom = CustomWorldMat.SMELTER_IRON
    )
    addBeam(
        MatId.TIMBER_DARK,
        crX + c * 0.95f, pierY + 1.25f * ls, crZ - s * 0.95f,
        midX, pierY + 5.75f * ls, midZ,
        0.16f, 0.62f, 0.50f, 0.36f,
        custom = CustomWorldMat.SHIPYARD_OAK_HULL
    )
    addBox(
        MatId.TIMBER_DARK,
        tipX - 0.30f, tipY - 0.55f * ls, tipZ - 0.30f,
        tipX + 0.30f, tipY + 0.18f * ls, tipZ + 0.30f,
        0.58f, 0.60f, 0.64f,
        custom = CustomWorldMat.SMELTER_IRON
    )

    // Twin taut hemp hoist cables + iron cargo hook + suspended iron-bound merchant trade crate
    val crateTopY = pierY + 4.85f * ls
    addBeam(MatId.CANVAS_COLOR, tipX - sideX * 0.22f, tipY - 0.48f * ls, tipZ - sideZ * 0.22f, tipX, crateTopY + 0.38f * ls, tipZ, 0.05f, 0.82f, 0.74f, 0.54f)
    addBeam(MatId.CANVAS_COLOR, tipX + sideX * 0.22f, tipY - 0.48f * ls, tipZ + sideZ * 0.22f, tipX, crateTopY + 0.38f * ls, tipZ, 0.05f, 0.82f, 0.74f, 0.54f)
    addBox(
        MatId.TIMBER_DARK,
        tipX - 0.20f, crateTopY + 0.08f * ls, tipZ - 0.20f,
        tipX + 0.20f, crateTopY + 0.48f * ls, tipZ + 0.20f,
        0.56f, 0.58f, 0.62f,
        custom = CustomWorldMat.SMELTER_IRON
    )
    addCargoCrate(tipX, crateTopY - 1.38f * ls, tipZ, 1.42f, boomAngle + 0.28f)
    addShadow(crX, pierY + 0.05f, crZ, 2.0f, 2.0f)
}

/**
 * Museum-Grade 9-Station Sculpted Royal Merchant Trading Schooner berthed cleanly between
 * the North and South Trading Piers at exact waterY!
 *
 * Features hammered copper lower hull sheathing, seasoned oak freeboard planking, gleaming
 * gilded merchant sheer stripe, raised planked deck with slatted cargo hatch & stacked barrels,
 * ornate stern captain's cabin with 4 glowing mullioned transom windows, spoked helm wheel,
 * hinged oak rudder with iron pintles, sweeping bowsprit with carved gilded figurehead & bow
 * anchor, twin pine masts with iron hoops, Crow's Nests, 3D curved billowing hand-woven linen
 * sails with royal gold & crimson guild heraldry bands, triangular fore-jib sail, standing rigging
 * shrouds, fluttering crimson masthead pennants, and twin mooring hawsers tied to both piers.
 */
internal fun KontorMeshBuilder.addMerchantTradingSchooner(
    cx: Float,
    cz: Float,
    waterY: Float,
    pierY: Float
) {
    val halfLen = 11.4f
    val halfBeam = 3.25f
    val keelY = waterY - 1.65f * ls
    val chineY = waterY + 0.35f * ls
    val deckBaseY = waterY + 2.15f * ls

    // 9 longitudinal hull stations (stern at -halfLen, bow at +halfLen)
    val zFrac = floatArrayOf(-1.00f, -0.82f, -0.56f, -0.26f, 0.04f, 0.34f, 0.62f, 0.84f, 1.00f)
    val beamFrac = floatArrayOf(0.54f, 0.82f, 0.96f, 1.00f, 1.00f, 0.94f, 0.78f, 0.44f, 0.06f)
    val sheerAdd = floatArrayOf(1.10f, 0.74f, 0.34f, 0.06f, 0.00f, 0.10f, 0.36f, 0.76f, 1.18f)

    for (i in 0 until zFrac.size - 1) {
        val z0 = cz + zFrac[i] * halfLen
        val z1 = cz + zFrac[i + 1] * halfLen
        val b0 = beamFrac[i] * halfBeam
        val b1 = beamFrac[i + 1] * halfBeam
        val c0 = b0 * 0.74f
        val c1 = b1 * 0.74f
        val k0 = (b0 * 0.14f).coerceAtLeast(0.12f)
        val k1 = (b1 * 0.14f).coerceAtLeast(0.12f)
        val d0 = deckBaseY + sheerAdd[i] * ls
        val d1 = deckBaseY + sheerAdd[i + 1] * ls
        val bul0 = d0 + 0.62f * ls
        val bul1 = d1 + 0.62f * ls
        val uLen = kotlin.math.abs(z1 - z0) * 0.34f

        // Lower hull: hammered copper sheathing (WINERY_COPPER_STILL) from keel to chine
        addQuad(MatId.TIMBER_BARN, cx + c0, chineY, z0, cx + k0, keelY, z0, cx + k1, keelY, z1, cx + c1, chineY, z1, 0f, 0f, uLen, 1.1f, 0.88f, 0.66f, 0.50f, custom = CustomWorldMat.WINERY_COPPER_STILL)
        addQuad(MatId.TIMBER_BARN, cx - c1, chineY, z1, cx - k1, keelY, z1, cx - k0, keelY, z0, cx - c0, chineY, z0, 0f, 0f, uLen, 1.1f, 0.84f, 0.62f, 0.46f, custom = CustomWorldMat.WINERY_COPPER_STILL)

        // Upper hull freeboard: pitch-caulked seasoned oak strakes (SHIPYARD_OAK_HULL)
        addQuad(MatId.TIMBER_BARN, cx + b0, d0, z0, cx + c0, chineY, z0, cx + c1, chineY, z1, cx + b1, d1, z1, 0f, 0f, uLen, 1.2f, 0.78f, 0.62f, 0.46f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
        addQuad(MatId.TIMBER_BARN, cx - b1, d1, z1, cx - c1, chineY, z1, cx - c0, chineY, z0, cx - b0, d0, z0, 0f, 0f, uLen, 1.2f, 0.72f, 0.56f, 0.42f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)

        // Gleaming Gilded Gold Royal Merchant Sheer Stripe (PALACE_GOLD)
        addQuad(MatId.TIMBER_BARN, cx + b0 + 0.04f, d0 + 0.14f * ls, z0, cx + b0 + 0.04f, d0 - 0.24f * ls, z0, cx + b1 + 0.04f, d1 - 0.24f * ls, z1, cx + b1 + 0.04f, d1 + 0.14f * ls, z1, 0f, 0f, uLen, 0.4f, 0.98f, 0.84f, 0.36f, custom = CustomWorldMat.PALACE_GOLD)
        addQuad(MatId.TIMBER_BARN, cx - b1 - 0.04f, d1 + 0.14f * ls, z1, cx - b1 - 0.04f, d1 - 0.24f * ls, z1, cx - b0 - 0.04f, d0 - 0.24f * ls, z0, cx - b0 - 0.04f, d0 + 0.14f * ls, z0, 0f, 0f, uLen, 0.4f, 0.94f, 0.80f, 0.32f, custom = CustomWorldMat.PALACE_GOLD)

        // Raised dark-oak bulwark + warm cream inner gunwale wall
        addQuad(MatId.TIMBER_DARK, cx + b0 * 0.96f, bul0, z0, cx + b0, d0, z0, cx + b1, d1, z1, cx + b1 * 0.96f, bul1, z1, 0f, 0f, uLen, 0.6f, 0.44f, 0.30f, 0.18f, doubleSided = true)
        addQuad(MatId.TIMBER_DARK, cx - b1 * 0.96f, bul1, z1, cx - b1, d1, z1, cx - b0, d0, z0, cx - b0 * 0.96f, bul0, z0, 0f, 0f, uLen, 0.6f, 0.42f, 0.28f, 0.16f, doubleSided = true)

        // Seasoned oak planked weather deck
        addQuad(MatId.TIMBER_BARN, cx - b0 * 0.95f, d0, z0, cx - b1 * 0.95f, d1, z1, cx + b1 * 0.95f, d1, z1, cx + b0 * 0.95f, d0, z0, 0f, 0f, 1.8f, uLen, 0.92f, 0.82f, 0.68f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
    }

    // Flat Stern Transom Closure + Hinged Oak Rudder with Forged Iron Pintles
    val zStern = cz - halfLen
    val bStern = beamFrac[0] * halfBeam
    val dStern = deckBaseY + sheerAdd[0] * ls
    addQuad(MatId.TIMBER_BARN, cx - bStern, dStern + 0.62f * ls, zStern, cx - bStern * 0.74f, chineY, zStern, cx + bStern * 0.74f, chineY, zStern, cx + bStern, dStern + 0.62f * ls, zStern, 0f, 0f, 1.4f, 1.2f, 0.72f, 0.56f, 0.40f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
    addQuad(MatId.TIMBER_BARN, cx - bStern * 0.74f, chineY, zStern, cx - 0.14f, keelY, zStern, cx + 0.14f, keelY, zStern, cx + bStern * 0.74f, chineY, zStern, 0f, 0f, 1.0f, 1.0f, 0.86f, 0.64f, 0.48f, custom = CustomWorldMat.WINERY_COPPER_STILL)
    // Hinged rudder blade + 2 iron pintle straps
    addBox(MatId.TIMBER_DARK, cx - 0.14f, keelY + 0.15f * ls, zStern - 1.15f, cx + 0.14f, chineY + 0.75f * ls, zStern + 0.05f, 0.52f, 0.36f, 0.22f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
    addBox(MatId.TIMBER_DARK, cx - 0.18f, chineY - 0.15f * ls, zStern - 0.65f, cx + 0.18f, chineY + 0.04f * ls, zStern + 0.10f, 0.56f, 0.58f, 0.62f, custom = CustomWorldMat.SMELTER_IRON)
    addBox(MatId.TIMBER_DARK, cx - 0.18f, chineY + 0.36f * ls, zStern - 0.65f, cx + 0.18f, chineY + 0.55f * ls, zStern + 0.10f, 0.56f, 0.58f, 0.62f, custom = CustomWorldMat.SMELTER_IRON)

    // Ornate Raised Stern Captain's Cabin, 4 Glowing Mullioned Transom Windows, Gilded Pilasters, Helm Wheel & Poop Lantern
    val cabY0 = deckBaseY + 0.45f * ls
    val cabY1 = cabY0 + 2.35f * ls
    val cabZ0 = cz - halfLen * 0.94f
    val cabZ1 = cz - halfLen * 0.38f
    addBox(MatId.TIMBER_BARN, cx - 2.35f, cabY0, cabZ0, cx + 2.35f, cabY1, cabZ1, 0.78f, 0.62f, 0.46f, uTile = 0.32f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
    // Gilded cabin cornice & corner pilasters (PALACE_GOLD)
    addBox(MatId.TIMBER_BARN, cx - 2.48f, cabY1 - 0.22f * ls, cabZ0 - 0.08f, cx + 2.48f, cabY1 + 0.14f * ls, cabZ1 + 0.08f, 0.98f, 0.84f, 0.36f, custom = CustomWorldMat.PALACE_GOLD)
    for (px in floatArrayOf(-2.36f, 2.36f)) {
        addBox(MatId.TIMBER_BARN, cx + px - 0.12f, cabY0, cabZ0 - 0.08f, cx + px + 0.12f, cabY1, cabZ0 + 0.12f, 0.98f, 0.84f, 0.36f, custom = CustomWorldMat.PALACE_GOLD)
    }
    // 4 warm glowing mullioned stern transom windows
    for (wxOff in floatArrayOf(-1.45f, -0.48f, 0.48f, 1.45f)) {
        addMullionedWindowZ(cx + wxOff, cabY0 + 1.15f * ls, cabZ0 - 0.04f, 0.74f, 1.05f * ls, facePlusZ = false)
    }
    // Captain's poop deck balustrade, spoked ship's helm wheel & gilded stern lantern
    for (bx in floatArrayOf(-2.2f, -1.1f, 0f, 1.1f, 2.2f)) {
        addCylinder(MatId.TIMBER_BARN, cx + bx, cabY1, cabZ1 - 0.15f, 0.08f, 0.07f, 0.82f * ls, 6, 0.96f, 0.82f, 0.34f, custom = CustomWorldMat.PALACE_GOLD)
    }
    addBox(MatId.TIMBER_BARN, cx - 2.3f, cabY1 + 0.74f * ls, cabZ1 - 0.24f, cx + 2.3f, cabY1 + 0.88f * ls, cabZ1 - 0.06f, 0.74f, 0.56f, 0.38f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
    addSpokedWheel(cx, cabY1 + 0.92f * ls, cabZ1 - 1.15f, radius = 0.62f, rotY = (PI * 0.5).toFloat(), spokes = 8)
    // Ornate gilded poop lantern at stern peak
    addCylinder(MatId.TIMBER_BARN, cx, cabY1, cabZ0 + 0.15f, 0.10f, 0.08f, 1.45f * ls, 6, 0.98f, 0.84f, 0.36f, custom = CustomWorldMat.PALACE_GOLD)
    addBox(MatId.CANVAS_COLOR, cx - 0.26f, cabY1 + 1.38f * ls, cabZ0 - 0.12f, cx + 0.26f, cabY1 + 2.02f * ls, cabZ0 + 0.40f, 1.0f, 0.90f, 0.54f)
    addCylinder(MatId.TIMBER_BARN, cx, cabY1 + 2.02f * ls, cabZ0 + 0.14f, 0.38f, 0.05f, 0.45f * ls, 6, 0.98f, 0.84f, 0.36f, capTop = false, custom = CustomWorldMat.PALACE_GOLD)

    // Raised Central Cargo Hatch Grating + Deck Trade Crates & Hooped Wine Barrels
    addBox(MatId.TIMBER_DARK, cx - 1.45f, deckBaseY, cz + 0.35f, cx + 1.45f, deckBaseY + 0.48f * ls, cz + 3.15f, 0.50f, 0.36f, 0.24f)
    addBox(MatId.TIMBER_DARK, cx - 1.25f, deckBaseY + 0.44f * ls, cz + 0.55f, cx + 1.25f, deckBaseY + 0.54f * ls, cz + 2.95f, 0.30f, 0.24f, 0.18f)
    addCargoCrate(cx - 0.72f, deckBaseY + 0.52f * ls, cz + 1.65f, 1.08f, 0.12f)
    addBarrel(cx + 0.65f, deckBaseY + 0.52f * ls, cz + 1.35f, 0.40f, 0.94f * ls)
    addBarrel(cx + 0.72f, deckBaseY + 0.52f * ls, cz + 2.25f, 0.38f, 0.90f * ls)

    // Sweeping Oak Bowsprit, Carved Gilded Figurehead (PALACE_GOLD) & Hanging Iron Bow Anchor (SMELTER_IRON)
    val bowZ = cz + halfLen
    val bowY = deckBaseY + sheerAdd.last() * ls
    val spritTipZ = bowZ + 5.8f
    val spritTipY = bowY + 2.65f * ls
    addBeam(MatId.TIMBER_BARN, cx, bowY - 0.15f * ls, bowZ - 1.6f, cx, spritTipY, spritTipZ, 0.22f, 0.76f, 0.60f, 0.42f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
    addBeam(MatId.TIMBER_DARK, cx, chineY + 0.6f * ls, bowZ - 0.35f, cx, spritTipY - 0.45f * ls, spritTipZ - 1.1f, 0.06f, 0.56f, 0.58f, 0.62f, custom = CustomWorldMat.SMELTER_IRON)
    // Carved Gilded Figurehead beneath bowsprit
    addBox(MatId.TIMBER_BARN, cx - 0.28f, bowY - 1.05f * ls, bowZ - 0.10f, cx + 0.28f, bowY - 0.05f * ls, bowZ + 1.15f, 0.98f, 0.84f, 0.36f, custom = CustomWorldMat.PALACE_GOLD)
    addCylinder(MatId.TIMBER_BARN, cx, bowY - 0.35f * ls, bowZ + 1.10f, 0.26f, 0.18f, 0.55f * ls, 8, 1.0f, 0.88f, 0.40f, custom = CustomWorldMat.PALACE_GOLD)
    // Forged Iron Bow Anchor hanging on port bow (-X side facing quay)
    val anchX = cx - 1.48f
    val anchZ = cz + halfLen * 0.78f
    val anchY = deckBaseY + 0.45f * ls
    addBeam(MatId.TIMBER_DARK, anchX, anchY + 0.15f * ls, anchZ, anchX - 0.06f, anchY - 1.35f * ls, anchZ, 0.09f, 0.52f, 0.54f, 0.58f, custom = CustomWorldMat.SMELTER_IRON)
    addBeam(MatId.TIMBER_DARK, anchX - 0.06f, anchY - 1.35f * ls, anchZ, anchX - 0.06f, anchY - 0.92f * ls, anchZ - 0.55f, 0.08f, 0.52f, 0.54f, 0.58f, custom = CustomWorldMat.SMELTER_IRON)
    addBeam(MatId.TIMBER_DARK, anchX - 0.06f, anchY - 1.35f * ls, anchZ, anchX - 0.06f, anchY - 0.92f * ls, anchZ + 0.55f, 0.08f, 0.52f, 0.54f, 0.58f, custom = CustomWorldMat.SMELTER_IRON)
    addBox(MatId.TIMBER_DARK, anchX - 0.10f, anchY - 0.12f * ls, anchZ - 0.48f, anchX + 0.10f, anchY + 0.06f * ls, anchZ + 0.48f, 0.48f, 0.34f, 0.22f)

    // Twin Tall Tapered Pine Masts, Iron Mast Bands, Crow's Nests, 3D Curved Billowing Sails & Shrouds!
    val mastSpecs = arrayOf(
        Triple(-1.2f, 15.6f * ls, 4.6f), // Mainmast
        Triple(4.8f, 13.0f * ls, 3.8f)   // Foremast
    )
    for ((mzOff, mastH, sailW) in mastSpecs) {
        val mz = cz + mzOff
        val mBaseY = deckBaseY + 0.05f * ls
        addCylinder(MatId.TIMBER_BARN, cx, mBaseY, mz, 0.30f, 0.13f, mastH, 8, 0.80f, 0.66f, 0.46f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
        // Forged iron mast bands + gilded masthead truck
        for (bandFrac in floatArrayOf(0.18f, 0.44f, 0.72f)) {
            val rBand = 0.30f - (0.17f * bandFrac) + 0.03f
            addCylinder(MatId.TIMBER_DARK, cx, mBaseY + mastH * bandFrac, mz, rBand, rBand, 0.16f * ls, 8, 0.56f, 0.58f, 0.62f, capTop = false, custom = CustomWorldMat.SMELTER_IRON)
        }
        addCylinder(MatId.TIMBER_BARN, cx, mBaseY + mastH - 0.08f * ls, mz, 0.20f, 0.06f, 0.52f * ls, 8, 0.98f, 0.84f, 0.36f, custom = CustomWorldMat.PALACE_GOLD)

        // Slatted Wooden Crow's Nest fighting top
        val nestY = mBaseY + mastH * 0.56f
        addBox(MatId.TIMBER_DARK, cx - 0.82f, nestY, mz - 0.76f, cx + 0.82f, nestY + 0.18f * ls, mz + 0.76f, 0.58f, 0.44f, 0.30f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
        addBox(MatId.TIMBER_DARK, cx - 0.86f, nestY + 0.18f * ls, mz - 0.80f, cx + 0.86f, nestY + 0.58f * ls, mz - 0.70f, 0.52f, 0.38f, 0.24f)
        addBox(MatId.TIMBER_DARK, cx - 0.86f, nestY + 0.18f * ls, mz + 0.70f, cx + 0.86f, nestY + 0.58f * ls, mz + 0.80f, 0.52f, 0.38f, 0.24f)

        // Horizontal tapering yardarms (lower course yard + upper topsail yard)
        val yLow = mBaseY + mastH * 0.48f
        val yTop = mBaseY + mastH * 0.80f
        addBeam(MatId.TIMBER_DARK, cx - sailW, yLow, mz + 0.12f, cx + sailW, yLow, mz + 0.12f, 0.15f, 0.54f, 0.40f, 0.26f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
        addBeam(MatId.TIMBER_DARK, cx - sailW * 0.76f, yTop, mz + 0.10f, cx + sailW * 0.76f, yTop, mz + 0.10f, 0.12f, 0.54f, 0.40f, 0.26f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)

        // 3D Curved Multi-Segment Billowing Hand-Woven Linen Course Sail (SHIPYARD_SAILCLOTH) + Royal Gold & Crimson Heraldry Bands!
        val cY0 = mBaseY + mastH * 0.21f
        val cY1 = yLow - 0.08f * ls
        addCurvedSailZ(cx, mz + 0.18f, cY0, cY1, sailW * 0.92f, sailW * 0.86f, bellyZ = 1.25f, r = 0.98f, g = 0.95f, b = 0.88f, custom = CustomWorldMat.SHIPYARD_SAILCLOTH)
        // Royal Crimson & Gold Merchant Guild Sash across middle of main sail!
        val bandY0 = cY0 + (cY1 - cY0) * 0.36f
        val bandY1 = cY0 + (cY1 - cY0) * 0.56f
        addCurvedSailZ(cx, mz + 0.23f, bandY0, bandY1, sailW * 0.89f, sailW * 0.87f, bellyZ = 1.28f, r = 0.92f, g = 0.24f, b = 0.24f, custom = CustomWorldMat.RALLY_VELVET_DAMASK)
        val goldY0 = cY0 + (cY1 - cY0) * 0.42f
        val goldY1 = cY0 + (cY1 - cY0) * 0.50f
        addCurvedSailZ(cx, mz + 0.26f, goldY0, goldY1, sailW * 0.88f, sailW * 0.87f, bellyZ = 1.30f, r = 0.98f, g = 0.84f, b = 0.34f, custom = CustomWorldMat.PALACE_GOLD)

        // Upper Billowing Topsail (SHIPYARD_SAILCLOTH)
        val tY0 = mBaseY + mastH * 0.55f
        val tY1 = yTop - 0.06f * ls
        addCurvedSailZ(cx, mz + 0.15f, tY0, tY1, sailW * 0.72f, sailW * 0.66f, bellyZ = 0.92f, r = 0.98f, g = 0.95f, b = 0.88f, custom = CustomWorldMat.SHIPYARD_SAILCLOTH)

        // Standing Rigging Shrouds anchoring mast tops to port & starboard gunwales
        for (side in floatArrayOf(-1f, 1f)) {
            for (dzShr in floatArrayOf(-0.65f, 0f, 0.65f)) {
                addBeam(MatId.TIMBER_DARK, cx + side * 0.22f, nestY, mz, cx + side * (halfBeam * 0.88f), deckBaseY + 0.55f * ls, mz + dzShr, 0.04f, 0.32f, 0.26f, 0.20f)
            }
        }

        // Fluttering Royal Crimson Merchant Guild Masthead Pennant (RALLY_VELVET_DAMASK)
        val pTop = mBaseY + mastH - 0.15f * ls
        addTri(MatId.CANVAS_COLOR, cx, pTop, mz, cx, pTop - 0.88f * ls, mz, cx + 2.85f, pTop - 0.34f * ls, mz + 0.75f, 0.88f, 0.20f, 0.22f, doubleSided = true, custom = CustomWorldMat.RALLY_VELVET_DAMASK)
    }

    // Forestay, Backstay & Triangular Curved Fore-Jib Sail stretching from Foremast to Bowsprit!
    val foreMastZ = cz + 4.8f
    val mainMastZ = cz - 1.2f
    val foreTopY = deckBaseY + 13.0f * ls * 0.84f
    val mainTopY = deckBaseY + 15.6f * ls * 0.84f
    addBeam(MatId.TIMBER_DARK, cx, mainTopY, mainMastZ, cx, foreTopY, foreMastZ, 0.045f, 0.34f, 0.28f, 0.22f)
    addBeam(MatId.TIMBER_DARK, cx, foreTopY, foreMastZ, cx, spritTipY, spritTipZ, 0.045f, 0.34f, 0.28f, 0.22f)
    // Triangular billowing fore-jib linen sail
    val jibMidY = (foreTopY + spritTipY) * 0.5f - 1.4f * ls
    val jibMidZ = (foreMastZ + spritTipZ) * 0.5f
    addTri(MatId.CANVAS_COLOR, cx, foreTopY - 0.35f * ls, foreMastZ + 0.15f, cx + 0.65f, jibMidY, jibMidZ, cx, spritTipY - 0.15f * ls, spritTipZ - 0.2f, 0.98f, 0.94f, 0.86f, doubleSided = true, custom = CustomWorldMat.SHIPYARD_SAILCLOTH)
    addTri(MatId.CANVAS_COLOR, cx, foreTopY - 0.35f * ls, foreMastZ + 0.15f, cx, deckBaseY + 2.2f * ls, foreMastZ + 0.6f, cx + 0.65f, jibMidY, jibMidZ, 0.95f, 0.91f, 0.82f, doubleSided = true, custom = CustomWorldMat.SHIPYARD_SAILCLOTH)

    // Twin Taut Hemp Mooring Hawsers securing the Merchant Schooner to BOTH North (z=-12) and South (z=+12) Trading Piers!
    addBeam(MatId.CANVAS_COLOR, cx - 1.4f, deckBaseY + 0.72f * ls, cz - halfLen * 0.82f, 20.0f, pierY + 0.65f * ls, -12.0f + 2.52f, 0.055f, 0.82f, 0.74f, 0.54f)
    addBeam(MatId.CANVAS_COLOR, cx - 1.2f, deckBaseY + 0.75f * ls, cz + halfLen * 0.78f, 20.0f, pierY + 0.65f * ls, 12.0f - 2.52f, 0.055f, 0.82f, 0.74f, 0.54f)
}
