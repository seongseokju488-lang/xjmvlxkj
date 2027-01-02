package com.example.anno3d

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/**
 * Ultra-Precision Harbor Cargo Cranes, Timber River Piers & Multi-Masted Sailing Merchant Ships
 * for the Anno 1800 Grand Riverfront Harbor ("아노 항구").
 *
 * Uses photorealistic PBR materials:
 * - SHIPYARD_OAK_HULL: seasoned oak ship planking & pier decking
 * - SHIPYARD_GRANITE_QUAY: dressed maritime granite stairs & crane pedestals
 * - SHIPYARD_SAILCLOTH: hand-woven double-stitched linen sails (with gentle coastal breeze sway!)
 * - HARBOR_VERDIGRIS_COPPER: oxidized standing-seam copper lantern hoods & cupola accents
 * - WINERY_COPPER_STILL: hammered copper lower ship hull sheathing & brass deck cannons
 * - PALACE_GOLD: gilded figureheads, stern captain's gallery trim, poop lanterns & crane finials
 * - SMELTER_IRON: forged iron bollards, piling collars, crane slew rings, mast bands & anchors
 * - WINERY_OAK_STAVE: hooped oak rum/wine trade casks
 * - RALLY_VELVET_DAMASK: crimson & royal navy heraldic pennants and hinged gunport lids
 */

/**
 * Pivoting 18th-Century Imperial Harbor Treadwheel Cargo Crane with octagonal granite pedestal,
 * forged iron slew ring, timber-framed crane house, pitched slate roof, external spoked hoist wheel,
 * trussed jib boom & suspended wooden cargo pallet!
 */
internal fun HarborMeshBuilder.addHarborCargoCrane(cx: Float, y0: Float, cz: Float, boomAngle: Float) {
    val c = cos(boomAngle)
    val s = sin(boomAngle)

    // Octagonal dressed granite turntable pedestal + forged iron slew-ring
    addCylinder(MatId.STONE_LIGHT, cx, y0, cz, 2.35f, 2.08f, y0 + 1.05f * ls, 8, 0.90f, 0.88f, 0.84f, custom = CustomWorldMat.SHIPYARD_GRANITE_QUAY)
    addCylinder(MatId.TIMBER_DARK, cx, y0 + 1.00f * ls, cz, 1.92f, 1.92f, y0 + 1.24f * ls, 10, 0.56f, 0.58f, 0.62f, custom = CustomWorldMat.SMELTER_IRON)

    // Rotating timber-framed crane operator house with oak siding, corner posts & warm lookout window
    addRotBox(MatId.TIMBER_BARN, cx, y0 + 1.20f * ls, cz, 1.78f, y0 + 4.55f * ls, 1.68f, boomAngle, 0.88f, 0.78f, 0.66f, uTile = 0.28f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
    // Glowing amber operator window on crane front face
    val winX = cx + c * 1.80f; val winZ = cz - s * 1.80f
    addRotBox(MatId.CANVAS_COLOR, winX, y0 + 2.55f * ls, winZ, 0.10f, y0 + 3.65f * ls, 0.62f, boomAngle, 1.0f, 0.88f, 0.50f)
    // Stepped architectural slate mansard crane roof + gilded weathervane finial!
    addRotBox(MatId.ROOF_SLATE, cx, y0 + 4.50f * ls, cz, 2.15f, y0 + 5.15f * ls, 2.05f, boomAngle, 0.82f, 0.86f, 0.92f, custom = CustomWorldMat.PALACE_MANSARD)
    addRotBox(MatId.ROOF_SLATE, cx, y0 + 5.10f * ls, cz, 1.55f, y0 + 5.75f * ls, 1.45f, boomAngle, 0.78f, 0.82f, 0.88f, custom = CustomWorldMat.PALACE_MANSARD)
    addCylinder(MatId.TIMBER_BARN, cx, y0 + 5.70f * ls, cz, 0.12f, 0.04f, y0 + 6.95f * ls, 6, 0.98f, 0.84f, 0.38f, custom = CustomWorldMat.PALACE_GOLD)

    // External Spoked Wooden Treadwheel / Hoist Drum mounted on crane house side!
    val whX = cx + s * 1.88f; val whZ = cz + c * 1.88f
    addSpokedWheel(whX, y0 + 2.75f * ls, whZ, radius = 1.05f, rotY = boomAngle, spokes = 8)

    // Towering Trussed Twin-Beam Jib Boom extending out over the river basin!
    val tipX = cx + c * 10.2f
    val tipZ = cz - s * 10.2f
    val tipY = y0 + 11.2f * ls
    val midX = cx + c * 5.0f
    val midZ = cz - s * 5.0f
    val sideX = s * 0.42f; val sideZ = c * 0.42f
    for (dir in floatArrayOf(-1f, 1f)) {
        addBeam(MatId.TIMBER_DARK, cx + sideX * dir, y0 + 2.3f * ls, cz + sideZ * dir, tipX + sideX * dir * 0.35f, tipY, tipZ + sideZ * dir * 0.35f, 0.22f, 0.64f, 0.52f, 0.38f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
    }
    // Upper tension tie-rod + lower A-frame compression strut + forged iron pulley block at jib tip
    addBeam(MatId.TIMBER_DARK, cx - c * 0.7f, y0 + 5.45f * ls, cz + s * 0.7f, tipX, tipY + 0.15f * ls, tipZ, 0.12f, 0.56f, 0.58f, 0.62f, custom = CustomWorldMat.SMELTER_IRON)
    addBeam(MatId.TIMBER_DARK, cx + c * 1.25f, y0 + 1.35f * ls, cz - s * 1.25f, midX, y0 + 6.7f * ls, midZ, 0.20f, 0.62f, 0.50f, 0.36f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
    addBox(MatId.TIMBER_DARK, tipX - 0.36f, tipY - 0.65f * ls, tipZ - 0.36f, tipX + 0.36f, tipY + 0.20f * ls, tipZ + 0.36f, 0.58f, 0.60f, 0.64f, custom = CustomWorldMat.SMELTER_IRON)

    // Twin taut hemp hoist cables + iron cargo hook + rope-slung wooden trade crate!
    val crateTopY = y0 + 4.75f * ls
    addBeam(MatId.CANVAS_COLOR, tipX - sideX * 0.25f, tipY - 0.55f * ls, tipZ - sideZ * 0.25f, tipX, crateTopY + 0.45f * ls, tipZ, 0.06f, 0.80f, 0.72f, 0.52f)
    addBeam(MatId.CANVAS_COLOR, tipX + sideX * 0.25f, tipY - 0.55f * ls, tipZ + sideZ * 0.25f, tipX, crateTopY + 0.45f * ls, tipZ, 0.06f, 0.80f, 0.72f, 0.52f)
    addBox(MatId.TIMBER_DARK, tipX - 0.24f, crateTopY + 0.10f * ls, tipZ - 0.24f, tipX + 0.24f, crateTopY + 0.58f * ls, tipZ + 0.24f, 0.56f, 0.58f, 0.62f, custom = CustomWorldMat.SMELTER_IRON)
    addCargoCrate(tipX, crateTopY - 1.55f * ls, tipZ, 1.58f, boomAngle + 0.25f)
    addShadowQuad(cx, y0 + 0.06f, cz, 2.8f, 2.8f)
}

/**
 * Heavy Oak-Planked Timber River Pier / Jetty extending deep over the turquoise river water!
 * Includes dressed granite quay stairs, iron-banded cross-braced oak pilings, timber safety curbs,
 * pierhead verdigris-copper gas lantern, cast-iron mooring bollards with coiled hemp hawsers,
 * and staged maritime cargo crates & hooped wine casks (leaving center walkways clear for crew!).
 */
internal fun HarborMeshBuilder.addHarborPier(
    pz: Float,
    pLen: Float,
    pHW: Float,
    qy: Float,
    pierY: Float,
    wy: Float,
    bedFloorY: Float
) {
    // Dressed granite stairway landing connecting high quayY down to pier deck level (pierY)
    val steps = 5
    for (st in 0 until steps) {
        val frac = (st + 1).toFloat() / steps
        val sy = qy - (qy - pierY) * frac
        val sx0 = -0.25f + st * 0.84f
        addBox(MatId.STONE_LIGHT, sx0, bedFloorY, pz - pHW * 0.86f, sx0 + 0.94f, sy, pz + pHW * 0.86f, 0.90f, 0.88f, 0.84f, custom = CustomWorldMat.SHIPYARD_GRANITE_QUAY)
    }
    // Side granite stair parapet walls
    for (side in floatArrayOf(-1f, 1f)) {
        val wz = pz + side * (pHW * 0.90f)
        addBox(MatId.STONE_LIGHT, -0.35f, pierY, wz - 0.26f, 3.85f, qy + 0.45f * ls, wz + 0.26f, 0.92f, 0.90f, 0.86f, custom = CustomWorldMat.SHIPYARD_GRANITE_QUAY)
    }

    // Heavy Seasoned-Oak Planked Pier Deck (SHIPYARD_OAK_HULL) + outer timber curbs
    addBox(MatId.TIMBER_BARN, 3.55f, pierY - 0.58f * ls, pz - pHW, pLen, pierY, pz + pHW, 0.90f, 0.80f, 0.68f, uTile = 0.22f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
    addBox(MatId.TIMBER_DARK, 3.55f, pierY, pz - pHW, pLen, pierY + 0.30f * ls, pz - pHW + 0.36f, 0.52f, 0.40f, 0.28f)
    addBox(MatId.TIMBER_DARK, 3.55f, pierY, pz + pHW - 0.36f, pLen, pierY + 0.30f * ls, pz + pHW, 0.52f, 0.40f, 0.28f)
    // Heavy transverse pier-head end bumper timber
    addBox(MatId.TIMBER_DARK, pLen - 0.42f, pierY - 0.60f * ls, pz - pHW - 0.08f, pLen + 0.12f, pierY + 0.34f * ls, pz + pHW + 0.08f, 0.46f, 0.34f, 0.22f)

    // Cross-braced oak pilings with iron collar bands planted deep into the riverbed every 5.4m
    var px = 5.5f
    var prevPx = -1f
    while (px <= pLen - 0.8f) {
        for (side in floatArrayOf(-1f, 1f)) {
            val pileZ = pz + side * (pHW - 0.44f)
            addCylinder(MatId.TIMBER_DARK, px, bedFloorY, pileZ, 0.46f, 0.40f, pierY + 0.92f * ls, 8, 0.56f, 0.46f, 0.36f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
            // Forged iron piling hoop band
            addCylinder(MatId.TIMBER_DARK, px, pierY - 0.72f * ls, pileZ, 0.47f, 0.47f, pierY - 0.52f * ls, 8, 0.58f, 0.60f, 0.64f, capTop = false, custom = CustomWorldMat.SMELTER_IRON)
            // Iron top cap on mooring dolphin post
            addCylinder(MatId.TIMBER_DARK, px, pierY + 0.88f * ls, pileZ, 0.42f, 0.34f, pierY + 1.00f * ls, 8, 0.54f, 0.56f, 0.60f, custom = CustomWorldMat.SMELTER_IRON)
            // Longitudinal sway-brace between adjacent pilings
            if (prevPx > 0f) {
                addBeam(MatId.TIMBER_DARK, prevPx, pierY - 0.65f * ls, pileZ, px, wy + 0.10f, pileZ, 0.10f, 0.46f, 0.34f, 0.22f)
            }
        }
        // Transverse X-bracing beneath deck
        addBeam(MatId.TIMBER_DARK, px, pierY - 0.68f * ls, pz - pHW + 0.44f, px, wy - 0.25f * ls, pz + pHW - 0.44f, 0.14f, 0.46f, 0.34f, 0.22f)
        addBeam(MatId.TIMBER_DARK, px, pierY - 0.68f * ls, pz + pHW - 0.44f, px, wy - 0.25f * ls, pz - pHW + 0.44f, 0.14f, 0.46f, 0.34f, 0.22f)
        prevPx = px
        px += 5.4f
    }

    // Mid-pier & Pier-head Ornate Verdigris-Copper Lanterns + Cast-Iron Mooring Bollards!
    addHarborLanternPost(pLen - 1.25f, pierY, pz - pHW + 0.82f)
    addHarborLanternPost(pLen * 0.54f, pierY, pz + pHW - 0.82f)
    addMooringBollard(pLen - 2.35f, pierY, pz + pHW - 0.92f)
    addMooringBollard(pLen * 0.45f, pierY, pz - pHW + 0.92f)

    // Staged Trade Crates & Hooped Wine Barrels neatly along outer north edge (center walkway clear!)
    addCargoCrate(10.6f, pierY, pz - pHW + 1.20f, 1.38f, 0.18f)
    addBarrel(12.6f, pierY, pz - pHW + 1.12f, 0.46f, 1.12f)
    addBarrel(13.7f, pierY, pz - pHW + 1.22f, 0.46f, 1.12f)
    addCargoCrate(pLen - 7.8f, pierY, pz + pHW - 1.25f, 1.28f, -0.24f)
}

/**
 * Museum-Grade 9-Station Anno 1800 Multi-Masted Sailing Merchant Ship floating at exact river waterY!
 * Ship local axis runs along [facingZ]: +1f = bow points downstream (+Z), -1f = bow points upstream (-Z).
 *
 * Features:
 * - 9-station compound curved hull with graceful sheer sweep & tumblehome
 * - Hammered copper-sheathed lower hull (WINERY_COPPER_STILL) + pitch-caulked oak freeboard (SHIPYARD_OAK_HULL)
 * - Cream gun-deck strake with recessed dark gunports, crimson hinged port lids & projecting brass defense cannons
 * - Ornate stern captain's cabin & poop gallery with 4 glowing mullioned transom windows, gilded pilasters,
 *   brass stern lantern, spoked helm wheel & hinged oak rudder with iron pintles!
 * - Carved golden bowsprit figurehead, cathead davits, hanging cast-iron bow anchor & lashed deck dinghy
 * - Tall tapered pine masts with iron hoops, slatted crow's nests, twin cross-yards, 3D multi-segment curved
 *   billowing stitched linen square sails & fore-jib (SHIPYARD_SAILCLOTH with river breeze sway!),
 *   standing rope shrouds/stays, heraldic masthead pennants & mooring hawsers tied to adjacent pier bollards!
 */
internal fun HarborMeshBuilder.addSailingMerchantShip(
    cx: Float, waterY: Float, cz: Float,
    length: Float, beam: Float,
    mastCount: Int,
    facingZ: Float,
    hullR: Float, hullG: Float, hullB: Float,
    bannerR: Float, bannerG: Float, bannerB: Float,
    moorPierZ: Float,
    pierY: Float
) {
    val halfL = length * 0.5f
    val halfB = beam * 0.5f
    val keelY = waterY - 1.38f * ls
    val waterLineY = waterY + 0.32f * ls
    val deckY = waterY + 2.38f * ls

    // 1. Sculpted 9-Station Compound Curved Hull (graceful sheer & tumblehome!)
    val stations = floatArrayOf(-1.00f, -0.84f, -0.60f, -0.30f, 0.00f, 0.32f, 0.62f, 0.85f, 1.00f)
    val wFrac    = floatArrayOf(0.54f, 0.78f, 0.94f, 1.00f, 1.00f, 0.96f, 0.82f, 0.50f, 0.06f)
    val sheerY   = floatArrayOf(0.95f, 0.62f, 0.28f, 0.06f, 0.00f, 0.08f, 0.32f, 0.68f, 1.08f)

    for (i in 0 until stations.size - 1) {
        val z0 = cz + stations[i] * halfL * facingZ
        val z1 = cz + stations[i + 1] * halfL * facingZ
        val b0 = halfB * wFrac[i]
        val b1 = halfB * wFrac[i + 1]
        val k0 = b0 * 0.38f
        val k1 = b1 * 0.38f
        val dy0 = deckY + sheerY[i] * ls
        val dy1 = deckY + sheerY[i + 1] * ls
        val ry0 = dy0 + 0.90f * ls
        val ry1 = dy1 + 0.90f * ls

        // Lower Gleaming Hammered Copper-Sheathed Hull (keel to waterline)
        addQuad(MatId.TIMBER_DARK, cx - k0, keelY, z0, cx - k1, keelY, z1, cx - b1 * 0.96f, waterLineY, z1, cx - b0 * 0.96f, waterLineY, z0, 0f, 0f, 1.2f, 0.9f, 0.96f, 0.74f, 0.56f, custom = CustomWorldMat.WINERY_COPPER_STILL)
        addQuad(MatId.TIMBER_DARK, cx + k1, keelY, z1, cx + k0, keelY, z0, cx + b0 * 0.96f, waterLineY, z0, cx + b1 * 0.96f, waterLineY, z1, 0f, 0f, 1.2f, 0.9f, 0.96f, 0.74f, 0.56f, custom = CustomWorldMat.WINERY_COPPER_STILL)

        // Upper Pitch-Caulked Seasoned Oak Freeboard Planking (SHIPYARD_OAK_HULL)
        addQuad(MatId.TIMBER_BARN, cx - b0 * 0.96f, waterLineY, z0, cx - b1 * 0.96f, waterLineY, z1, cx - b1 * 1.03f, dy1, z1, cx - b0 * 1.03f, dy0, z0, 0f, 0f, 1.5f, 1.0f, hullR, hullG, hullB, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
        addQuad(MatId.TIMBER_BARN, cx + b1 * 0.96f, waterLineY, z1, cx + b0 * 0.96f, waterLineY, z0, cx + b0 * 1.03f, dy0, z0, cx + b1 * 1.03f, dy1, z1, 0f, 0f, 1.5f, 1.0f, hullR, hullG, hullB, custom = CustomWorldMat.SHIPYARD_OAK_HULL)

        // Ochre-Cream Gun-Deck Bulwark Strake + Projecting Dark Oak Wale & Cap-Rails
        addQuad(MatId.WALL_CREAM, cx - b0 * 1.03f, dy0, z0, cx - b1 * 1.03f, dy1, z1, cx - b1 * 0.95f, ry1, z1, cx - b0 * 0.95f, ry0, z0, 0f, 0f, 1.0f, 0.4f, 0.95f, 0.87f, 0.68f)
        addQuad(MatId.WALL_CREAM, cx + b1 * 1.03f, dy1, z1, cx + b0 * 1.03f, dy0, z0, cx + b0 * 0.95f, ry0, z0, cx + b1 * 0.95f, ry1, z1, 0f, 0f, 1.0f, 0.4f, 0.95f, 0.87f, 0.68f)
        for (side in floatArrayOf(-1f, 1f)) {
            addBeam(MatId.TIMBER_DARK, cx + side * b0 * 1.01f, waterLineY + 0.45f * ls, z0, cx + side * b1 * 1.01f, waterLineY + 0.45f * ls, z1, 0.13f, 0.36f, 0.26f, 0.18f)
            addBeam(MatId.TIMBER_DARK, cx + side * b0 * 0.95f, ry0, z0, cx + side * b1 * 0.95f, ry1, z1, 0.12f, 0.44f, 0.30f, 0.18f)
        }

        // Planked Seasoned Oak Main Deck (SHIPYARD_OAK_HULL)
        addQuad(MatId.TIMBER_BARN, cx - b0 * 0.96f, dy0, z0, cx - b1 * 0.96f, dy1, z1, cx + b1 * 0.96f, dy1, z1, cx + b0 * 0.96f, dy0, z0, 0f, 0f, 1.6f, 1.6f, 0.94f, 0.84f, 0.70f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)

        // Recessed Broadside Gunports, Crimson Hinged Lids & Projecting Brass Defense Cannons!
        if (i in 1..5) {
            val zm = (z0 + z1) * 0.5f
            val bm = (b0 + b1) * 0.5f
            val ym = (dy0 + dy1) * 0.5f + 0.26f * ls
            for (side in floatArrayOf(-1f, 1f)) {
                val gx = cx + side * (bm * 1.00f)
                addBox(MatId.TIMBER_DARK, gx - 0.12f, ym - 0.28f * ls, zm - 0.40f, gx + 0.12f, ym + 0.34f * ls, zm + 0.40f, 0.12f, 0.10f, 0.09f)
                addBox(MatId.CANVAS_COLOR, gx + side * 0.04f, ym + 0.34f * ls, zm - 0.42f, gx + side * 0.54f, ym + 0.46f * ls, zm + 0.42f, 0.88f, 0.22f, 0.20f, custom = CustomWorldMat.RALLY_VELVET_DAMASK)
                addBeam(MatId.TIMBER_DARK, gx - side * 0.20f, ym + 0.04f * ls, zm, gx + side * 0.78f, ym + 0.07f * ls, zm, 0.11f, 0.96f, 0.76f, 0.42f, custom = CustomWorldMat.WINERY_COPPER_STILL)
            }
        }
    }

    // 2. Ornate Stern Captain's Cabin, Glowing Mullioned Gallery Windows, Gilded Trim, Brass Poop Lantern & Rudder!
    val sternZ = cz - halfL * facingZ
    val sternB = halfB * 0.58f
    val sternDeckY = deckY + sheerY[0] * ls
    val cabZ0 = cz - halfL * 0.98f * facingZ
    val cabZ1 = cz - halfL * 0.56f * facingZ
    val cabMinZ = minOf(cabZ0, cabZ1)
    val cabMaxZ = maxOf(cabZ0, cabZ1)
    // Stern transom wall + raised oak quarterdeck cabin
    addBox(MatId.TIMBER_BARN, cx - sternB * 1.18f, sternDeckY - 0.25f * ls, cabMinZ, cx + sternB * 1.18f, sternDeckY + 2.15f * ls, cabMaxZ, 0.84f, 0.70f, 0.54f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
    // Gilded gold stern cornice & railing trim
    addBox(MatId.TIMBER_BARN, cx - sternB * 1.24f, sternDeckY + 2.08f * ls, cabMinZ - 0.14f, cx + sternB * 1.24f, sternDeckY + 2.34f * ls, cabMaxZ + 0.14f, 0.98f, 0.84f, 0.38f, custom = CustomWorldMat.PALACE_GOLD)
    // 4 Warm Glowing Mullioned Captain's Cabin Stern Windows with gilded pilasters
    val transZ = if (facingZ > 0f) cabMinZ - 0.06f else cabMaxZ + 0.06f
    for (wi in -1..2) {
        val wxOff = (wi - 0.5f) * (sternB * 0.50f)
        addBox(MatId.CANVAS_COLOR, cx + wxOff - 0.26f, sternDeckY + 0.58f * ls, transZ - 0.08f, cx + wxOff + 0.26f, sternDeckY + 1.68f * ls, transZ + 0.08f, 1.0f, 0.88f, 0.48f)
        addBox(MatId.TIMBER_BARN, cx + wxOff - 0.33f, sternDeckY + 0.52f * ls, transZ - 0.12f, cx + wxOff - 0.24f, sternDeckY + 1.74f * ls, transZ + 0.12f, 0.98f, 0.84f, 0.38f, custom = CustomWorldMat.PALACE_GOLD)
    }
    // Ornate Gilded Brass Poop-Deck Stern Lantern
    val lanZ = sternZ - 0.12f * facingZ
    addCylinder(MatId.TIMBER_DARK, cx, sternDeckY + 2.30f * ls, lanZ, 0.10f, 0.08f, sternDeckY + 3.15f * ls, 6, 0.98f, 0.84f, 0.38f, custom = CustomWorldMat.PALACE_GOLD)
    addCylinder(MatId.CANVAS_COLOR, cx, sternDeckY + 3.12f * ls, lanZ, 0.24f, 0.32f, sternDeckY + 3.85f * ls, 6, 1.0f, 0.92f, 0.56f)
    addCylinder(MatId.TIMBER_BARN, cx, sternDeckY + 3.85f * ls, lanZ, 0.36f, 0.05f, sternDeckY + 4.30f * ls, 6, 0.98f, 0.84f, 0.38f, custom = CustomWorldMat.PALACE_GOLD)
    // Ship's Spoked Helm Wheel on the Quarterdeck
    val helmZ = cabZ1 - 0.65f * facingZ
    addSpokedWheel(cx, sternDeckY + 2.95f * ls, helmZ, radius = 0.62f, rotY = (PI * 0.5).toFloat(), spokes = 8)
    // Hinged Oak Rudder dipping into the river + forged iron pintle straps
    val rudZ0 = minOf(sternZ, sternZ - 1.10f * facingZ)
    val rudZ1 = maxOf(sternZ, sternZ - 1.10f * facingZ)
    addBox(MatId.TIMBER_DARK, cx - 0.15f, waterY - 0.95f * ls, rudZ0, cx + 0.15f, sternDeckY + 0.15f * ls, rudZ1, 0.68f, 0.56f, 0.42f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
    addBox(MatId.TIMBER_DARK, cx - 0.19f, waterY + 0.45f * ls, rudZ0 + 0.10f, cx + 0.19f, waterY + 0.62f * ls, rudZ1 - 0.05f, 0.58f, 0.60f, 0.64f, custom = CustomWorldMat.SMELTER_IRON)

    // 3. Sweeping Bowsprit, Jibboom, Carved Golden Figurehead & Hanging Cast-Iron Bow Anchor!
    val bowZ = cz + halfL * facingZ
    val bowY = deckY + sheerY[8] * ls
    addBeam(MatId.TIMBER_BARN, cx, bowY - 0.10f * ls, bowZ - 2.0f * facingZ, cx, bowY + 2.85f * ls, bowZ + 5.4f * facingZ, 0.24f, 0.88f, 0.76f, 0.58f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
    addBeam(MatId.TIMBER_BARN, cx, bowY + 2.00f * ls, bowZ + 3.4f * facingZ, cx, bowY + 3.65f * ls, bowZ + 7.2f * facingZ, 0.13f, 0.84f, 0.70f, 0.50f)
    // Carved Gilded Figurehead Statue beneath the Bowsprit
    addBeam(MatId.TIMBER_BARN, cx, bowY - 1.35f * ls, bowZ - 0.45f * facingZ, cx, bowY + 0.18f * ls, bowZ + 1.15f * facingZ, 0.26f, 0.98f, 0.84f, 0.38f, custom = CustomWorldMat.PALACE_GOLD)
    addCylinder(MatId.TIMBER_BARN, cx, bowY - 0.18f * ls, bowZ + 1.25f * facingZ, 0.26f, 0.18f, bowY + 0.88f * ls, 8, 1.0f, 0.88f, 0.42f, custom = CustomWorldMat.PALACE_GOLD)
    // Hanging Cast-Iron Bow Anchor dangling from starboard cathead
    val ancX = cx + halfB * 0.62f; val ancZ = bowZ - 2.3f * facingZ
    addBeam(MatId.TIMBER_DARK, ancX, bowY - 0.35f * ls, ancZ, ancX, bowY - 1.85f * ls, ancZ, 0.10f, 0.54f, 0.56f, 0.60f, custom = CustomWorldMat.SMELTER_IRON)
    addBeam(MatId.TIMBER_DARK, ancX, bowY - 1.80f * ls, ancZ - 0.55f, ancX, bowY - 1.55f * ls, ancZ + 0.55f, 0.10f, 0.54f, 0.56f, 0.60f, custom = CustomWorldMat.SMELTER_IRON)

    // 4. Deck Cargo Hatch Grating, Lashed Wooden Lifeboat Dinghy, Trade Crates & Barrels!
    addBox(MatId.TIMBER_DARK, cx - 1.25f, deckY - 0.04f, cz - 1.45f, cx + 1.25f, deckY + 0.40f * ls, cz + 1.45f, 0.50f, 0.36f, 0.24f)
    addCargoCrate(cx - 1.15f, deckY + 0.08f, cz + 2.4f * facingZ, 1.22f, 0.18f)
    addBarrel(cx + 1.15f, deckY + 0.08f, cz + 2.1f * facingZ, 0.44f, 1.08f)
    addBarrel(cx + 1.22f, deckY + 0.08f, cz + 3.1f * facingZ, 0.44f, 1.08f)

    // 5. Tall Tapered Pine Masts, Iron Hoops, Slatted Crow's Nests, 3D Curved Billowing Sails & Standing Rigging!
    val mastFracs = if (mastCount >= 3) floatArrayOf(-0.42f, 0.04f, 0.48f) else floatArrayOf(-0.22f, 0.38f)
    val mastHeights = if (mastCount >= 3) floatArrayOf(12.8f, 16.4f, 14.0f) else floatArrayOf(14.4f, 12.8f)
    val mastTops = ArrayList<FloatArray>()

    for (m in mastFracs.indices) {
        val mz = cz + mastFracs[m] * halfL * facingZ
        val mH = mastHeights[m] * ls
        val mTopY = deckY + mH
        addCylinder(MatId.TIMBER_BARN, cx, deckY, mz, 0.34f, 0.14f, mTopY, 9, 0.90f, 0.78f, 0.60f, custom = CustomWorldMat.SHIPYARD_OAK_HULL)
        mastTops.add(floatArrayOf(mz, mTopY))

        // Forged iron mast bands
        for (bf in floatArrayOf(0.20f, 0.40f, 0.60f)) {
            addCylinder(MatId.TIMBER_DARK, cx, deckY + mH * bf, mz, 0.30f - bf * 0.12f, 0.30f - bf * 0.12f, deckY + mH * bf + 0.18f * ls, 8, 0.56f, 0.58f, 0.62f, capTop = false, custom = CustomWorldMat.SMELTER_IRON)
        }
        // Slatted Wooden Crow's Nest Fighting Top
        val nestY = deckY + mH * 0.62f
        addBox(MatId.TIMBER_DARK, cx - 1.15f, nestY - 0.14f * ls, mz - 0.88f, cx + 1.15f, nestY + 0.08f * ls, mz + 0.88f, 0.52f, 0.38f, 0.24f)
        addBox(MatId.TIMBER_BARN, cx - 1.20f, nestY + 0.06f * ls, mz - 0.92f, cx + 1.20f, nestY + 0.52f * ls, mz - 0.82f, 0.78f, 0.62f, 0.44f)
        addBox(MatId.TIMBER_BARN, cx - 1.20f, nestY + 0.06f * ls, mz + 0.82f, cx + 1.20f, nestY + 0.52f * ls, mz + 0.92f, 0.78f, 0.62f, 0.44f)
        addBox(MatId.TIMBER_BARN, cx - 1.20f, nestY + 0.06f * ls, mz - 0.82f, cx - 1.10f, nestY + 0.52f * ls, mz + 0.82f, 0.78f, 0.62f, 0.44f)
        addBox(MatId.TIMBER_BARN, cx + 1.10f, nestY + 0.06f * ls, mz - 0.82f, cx + 1.20f, nestY + 0.52f * ls, mz + 0.82f, 0.78f, 0.62f, 0.44f)

        // Two Tiers of Wooden Cross-Yards + 3D Curved Multi-Segment Billowing Stitched Linen Sails!
        val yardSpan1 = beam * 1.08f
        val yardSpan2 = beam * 0.78f
        val yLow = deckY + mH * 0.50f
        val yHigh = deckY + mH * 0.80f
        addBeam(MatId.TIMBER_DARK, cx - yardSpan1, yLow, mz, cx + yardSpan1, yLow, mz, 0.14f, 0.50f, 0.36f, 0.22f)
        addBeam(MatId.TIMBER_DARK, cx - yardSpan2, yHigh, mz, cx + yardSpan2, yHigh, mz, 0.11f, 0.50f, 0.36f, 0.22f)

        // Curved 3D Billowing Main Square Sail & Upper Topsail (double-sided stitched linen with breeze sway!)
        addCurvedSailZ(
            x0 = cx - yardSpan1 * 0.90f,
            x1 = cx + yardSpan1 * 0.90f,
            yTop = yLow - 0.06f * ls,
            yBot = deckY + mH * 0.24f,
            zTop = mz + 0.12f * facingZ,
            bellyZ = 1.48f * facingZ,
            dropForwardZ = 0.42f * facingZ,
            segsX = 6,
            segsY = 5
        )
        addCurvedSailZ(
            x0 = cx - yardSpan2 * 0.90f,
            x1 = cx + yardSpan2 * 0.90f,
            yTop = yHigh - 0.06f * ls,
            yBot = yLow + 0.55f * ls,
            zTop = mz + 0.10f * facingZ,
            bellyZ = 1.08f * facingZ,
            dropForwardZ = 0.30f * facingZ,
            segsX = 5,
            segsY = 4
        )

        // Standing Rope Shrouds fanning down from Crow's Nest to Port & Starboard Chainplates!
        for (side in floatArrayOf(-1f, 1f)) {
            for (shOff in floatArrayOf(-0.90f, 0.0f, 0.90f)) {
                addBeam(MatId.CANVAS_COLOR, cx + side * 0.42f, nestY, mz, cx + side * (halfB * 0.96f), deckY + 0.75f * ls, mz + shOff, 0.042f, 0.48f, 0.40f, 0.30f)
            }
        }
        // Fluttering Heraldic Masthead Pennant (RALLY_VELVET_DAMASK)
        addQuad(
            MatId.CANVAS_COLOR,
            cx, mTopY, mz,
            cx, mTopY - 0.65f * ls, mz,
            cx + 0.22f, mTopY - 0.24f * ls, mz - 3.4f * facingZ,
            cx + 0.22f, mTopY - 0.05f * ls, mz - 3.4f * facingZ,
            0f, 0f, 1f, 1f,
            bannerR, bannerG, bannerB,
            custom = CustomWorldMat.RALLY_VELVET_DAMASK
        )
    }

    // Standing Fore-and-Aft Stays connecting bowsprit -> masts -> stern + Double-Sided Triangular Fore-Jib Sail!
    val foreMz = mastTops.last()[0]; val foreTopY = mastTops.last()[1]
    addBeam(MatId.CANVAS_COLOR, cx, foreTopY - 0.5f * ls, foreMz, cx, bowY + 2.75f * ls, bowZ + 5.1f * facingZ, 0.055f, 0.52f, 0.44f, 0.32f)
    for (k in 0 until mastTops.size - 1) {
        addBeam(MatId.CANVAS_COLOR, cx, mastTops[k][1] - 0.7f * ls, mastTops[k][0], cx, mastTops[k + 1][1] - 0.7f * ls, mastTops[k + 1][0], 0.055f, 0.52f, 0.44f, 0.32f)
    }
    addBeam(MatId.CANVAS_COLOR, cx, mastTops.first()[1] - 0.7f * ls, mastTops.first()[0], cx, sternDeckY + 2.15f * ls, sternZ + 0.5f * facingZ, 0.050f, 0.52f, 0.44f, 0.32f)

    // Double-Sided Stitched Linen Triangular Fore-Jib Sail (SHIPYARD_SAILCLOTH)
    val jibTopY = deckY + mastHeights.last() * 0.74f * ls
    val jibTipZ = bowZ + 4.8f * facingZ; val jibTipY = bowY + 2.45f * ls
    val jibClewZ = foreMz + 1.2f * facingZ; val jibClewY = deckY + 2.45f * ls
    addTri(MatId.CANVAS_COLOR, cx, jibTopY, foreMz, cx + 0.35f, jibTipY, jibTipZ, cx + 0.45f, jibClewY, jibClewZ, 0f, 0f, 1f, 1f, 0f, 1f, 0.98f, 0.95f, 0.88f, custom = CustomWorldMat.SHIPYARD_SAILCLOTH)
    addTri(MatId.CANVAS_COLOR, cx, jibTopY, foreMz, cx + 0.45f, jibClewY, jibClewZ, cx + 0.35f, jibTipY, jibTipZ, 0f, 0f, 0f, 1f, 1f, 1f, 0.92f, 0.89f, 0.82f, custom = CustomWorldMat.SHIPYARD_SAILCLOTH)

    // Mooring Hawsers tying the ship's bow & stern cleats up to the adjacent Pier bollards!
    val pierSideSign = if (moorPierZ > cz) 1f else -1f
    val pierEdgeZ = moorPierZ - pierSideSign * 3.4f
    addBeam(MatId.CANVAS_COLOR, cx - halfB * 0.75f, deckY + 0.85f * ls, cz + halfL * 0.52f * pierSideSign, cx - 2.5f, pierY + 0.45f * ls, pierEdgeZ, 0.065f, 0.78f, 0.68f, 0.50f)
    addBeam(MatId.CANVAS_COLOR, cx + halfB * 0.75f, deckY + 0.85f * ls, cz + halfL * 0.52f * pierSideSign, cx + 2.5f, pierY + 0.45f * ls, pierEdgeZ, 0.065f, 0.78f, 0.68f, 0.50f)
}

/** Helper for 3D curved billowing stitched linen square sail oriented along ship Z-axis (safe clamped sin pow!). */
internal fun HarborMeshBuilder.addCurvedSailZ(
    x0: Float, x1: Float,
    yTop: Float, yBot: Float,
    zTop: Float,
    bellyZ: Float,
    dropForwardZ: Float,
    segsX: Int = 6,
    segsY: Int = 5,
    sr: Float = 0.99f, sg: Float = 0.96f, sb: Float = 0.90f
) {
    fun pt(fx: Float, fy: Float): FloatArray {
        val x = x0 + (x1 - x0) * fx
        val y = yTop + (yBot - yTop) * fy
        val archX = sin(fx * PI.toFloat()).coerceAtLeast(0f).pow(0.75f)
        val archY = sin(fy * PI.toFloat()).coerceAtLeast(0f).pow(0.85f)
        val z = zTop + dropForwardZ * fy + bellyZ * archX * archY
        return floatArrayOf(x, y, z)
    }
    for (ix in 0 until segsX) {
        val fx0 = ix.toFloat() / segsX
        val fx1 = (ix + 1f) / segsX
        for (iy in 0 until segsY) {
            val fy0 = iy.toFloat() / segsY
            val fy1 = (iy + 1f) / segsY
            val p00 = pt(fx0, fy0); val p10 = pt(fx1, fy0)
            val p11 = pt(fx1, fy1); val p01 = pt(fx0, fy1)
            val shade = 0.93f + 0.07f * (1f - fy0)
            // Front face
            addQuad(
                MatId.CANVAS_COLOR,
                p00[0], p00[1], p00[2],
                p10[0], p10[1], p10[2],
                p11[0], p11[1], p11[2],
                p01[0], p01[1], p01[2],
                fx0 * 1.4f, fy0 * 1.2f, fx1 * 1.4f, fy1 * 1.2f,
                sr * shade, sg * shade, sb * shade,
                custom = CustomWorldMat.SHIPYARD_SAILCLOTH
            )
            // Back face for full 360-degree visibility
            addQuad(
                MatId.CANVAS_COLOR,
                p10[0], p10[1], p10[2],
                p00[0], p00[1], p00[2],
                p01[0], p01[1], p01[2],
                p11[0], p11[1], p11[2],
                fx1 * 1.4f, fy0 * 1.2f, fx0 * 1.4f, fy1 * 1.2f,
                sr * shade * 0.92f, sg * shade * 0.92f, sb * shade * 0.92f,
                custom = CustomWorldMat.SHIPYARD_SAILCLOTH
            )
        }
    }
}
