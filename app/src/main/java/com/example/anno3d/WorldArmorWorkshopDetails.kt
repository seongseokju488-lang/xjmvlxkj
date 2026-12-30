package com.example.anno3d

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Ultra-Precision Sub-Structures for the Redesigned Royal Imperial Armor Workshop ("아노 갑옷 제작소"):
 *  1. SW Waterwheel-Driven Helve-Hammer Mill & Domed Brick Tempering Forge (with live millrace flume & quenching trough)
 *  2. NE Crystal-Vaulted Iron-and-Limestone Imperial Armory Pavilion with Sculpted Armored Warhorse & Jousting Knight
 *  3. SE Pedal Polishing Grindstone, Armor Bench, Royal Supply Wagon & 4 Living Alpha-Cutout Oak Trees
 */
internal object WorldArmorWorkshopDetails {

    private const val TWO_PI = (PI * 2.0).toFloat()

    /** True Radial Semicircular Voussoir Stone Arch facing ±Z (in XY plane at cz). */
    fun addRadialArchZ(
        m: ArsenalMeshBuilder,
        cx: Float, ySpring: Float, cz: Float,
        innerR: Float, outerR: Float, depth: Float,
        segs: Int = 10,
        mat: MatId = MatId.STONE_LIGHT,
        custom: CustomWorldMat = CustomWorldMat.PALACE_LIMESTONE,
        r: Float = 0.95f, g: Float = 0.93f, b: Float = 0.88f
    ) {
        val hd = depth * 0.5f
        for (i in 0 until segs) {
            val a0 = PI.toFloat() * i / segs
            val a1 = PI.toFloat() * (i + 1) / segs
            val isKey = (i == segs / 2 || i == segs / 2 - 1) && (segs % 2 == 0) || (i == segs / 2)
            val rOut = if (isKey) outerR + 0.12f else outerR
            val hdUse = if (isKey) hd + 0.05f else hd
            val shade = if (isKey) 1.04f else if (i % 2 == 0) 0.98f else 0.91f
            val cr = (r * shade).coerceAtMost(1f); val cg = (g * shade).coerceAtMost(1f); val cb = (b * shade).coerceAtMost(1f)
            val x0i = cx + cos(a0) * innerR; val y0i = ySpring + sin(a0) * innerR
            val x1i = cx + cos(a1) * innerR; val y1i = ySpring + sin(a1) * innerR
            val x0o = cx + cos(a0) * rOut; val y0o = ySpring + sin(a0) * rOut
            val x1o = cx + cos(a1) * rOut; val y1o = ySpring + sin(a1) * rOut
            m.addQuad(mat, x0i, y0i, cz + hdUse, x0o, y0o, cz + hdUse, x1o, y1o, cz + hdUse, x1i, y1i, cz + hdUse, 0f, 0f, 0.5f, 0.5f, cr, cg, cb, custom)
            m.addQuad(mat, x1i, y1i, cz - hdUse, x1o, y1o, cz - hdUse, x0o, y0o, cz - hdUse, x0i, y0i, cz - hdUse, 0f, 0f, 0.5f, 0.5f, cr * 0.90f, cg * 0.90f, cb * 0.90f, custom)
            m.addQuad(mat, x0i, y0i, cz - hdUse, x0i, y0i, cz + hdUse, x1i, y1i, cz + hdUse, x1i, y1i, cz - hdUse, 0f, 0f, 0.5f, 0.4f, cr * 0.78f, cg * 0.78f, cb * 0.78f, custom)
            m.addQuad(mat, x1o, y1o, cz - hdUse, x1o, y1o, cz + hdUse, x0o, y0o, cz + hdUse, x0o, y0o, cz - hdUse, 0f, 0f, 0.5f, 0.4f, cr * 1.02f, cg * 1.02f, cb * 1.02f, custom)
        }
    }

    /** True Radial Semicircular Voussoir Stone Arch facing ±X (in ZY plane at cx). */
    fun addRadialArchX(
        m: ArsenalMeshBuilder,
        cx: Float, ySpring: Float, cz: Float,
        innerR: Float, outerR: Float, depth: Float,
        segs: Int = 10,
        mat: MatId = MatId.STONE_LIGHT,
        custom: CustomWorldMat = CustomWorldMat.PALACE_LIMESTONE,
        r: Float = 0.95f, g: Float = 0.93f, b: Float = 0.88f
    ) {
        val hd = depth * 0.5f
        for (i in 0 until segs) {
            val a0 = PI.toFloat() * i / segs
            val a1 = PI.toFloat() * (i + 1) / segs
            val isKey = (i == segs / 2 || i == segs / 2 - 1) && (segs % 2 == 0) || (i == segs / 2)
            val rOut = if (isKey) outerR + 0.12f else outerR
            val hdUse = if (isKey) hd + 0.05f else hd
            val shade = if (isKey) 1.04f else if (i % 2 == 0) 0.98f else 0.91f
            val cr = (r * shade).coerceAtMost(1f); val cg = (g * shade).coerceAtMost(1f); val cb = (b * shade).coerceAtMost(1f)
            val z0i = cz + cos(a0) * innerR; val y0i = ySpring + sin(a0) * innerR
            val z1i = cz + cos(a1) * innerR; val y1i = ySpring + sin(a1) * innerR
            val z0o = cz + cos(a0) * rOut; val y0o = ySpring + sin(a0) * rOut
            val z1o = cz + cos(a1) * rOut; val y1o = ySpring + sin(a1) * rOut
            m.addQuad(mat, cx + hdUse, y0i, z0i, cx + hdUse, y1i, z1i, cx + hdUse, y1o, z1o, cx + hdUse, y0o, z0o, 0f, 0f, 0.5f, 0.5f, cr, cg, cb, custom)
            m.addQuad(mat, cx - hdUse, y1i, z1i, cx - hdUse, y0i, z0i, cx - hdUse, y0o, z0o, cx - hdUse, y1o, z1o, 0f, 0f, 0.5f, 0.5f, cr * 0.90f, cg * 0.90f, cb * 0.90f, custom)
            m.addQuad(mat, cx - hdUse, y0i, z0i, cx - hdUse, y1i, z1i, cx + hdUse, y1i, z1i, cx + hdUse, y0i, z0i, 0f, 0f, 0.5f, 0.4f, cr * 0.78f, cg * 0.78f, cb * 0.78f, custom)
            m.addQuad(mat, cx - hdUse, y1o, z1o, cx - hdUse, y0o, z0o, cx + hdUse, y0o, z0o, cx + hdUse, y1o, z1o, 0f, 0f, 0.5f, 0.4f, cr * 1.02f, cg * 1.02f, cb * 1.02f, custom)
        }
    }

    // =========================================================================
    // 1. SW SECTOR: WATERWHEEL HELVE-HAMMER MILL & DOMED TEMPERING FORGE
    // =========================================================================
    fun buildWaterwheelHammerMillAndForge(m: ArsenalMeshBuilder) {
        val sx = -10.8f; val sz = 8.4f
        val hw = 6.2f; val hd = 4.4f
        val sy = m.gy(sx, sz)
        val deckY = sy + 0.28f

        // Heavy rusticated stone foundry platform + open-timbered arched hammer-mill pavilion
        m.addBox(MatId.STONE_LIGHT, sx, sy - 0.16f, sz, hw * 2f + 0.5f, 0.44f, hd * 2f + 0.5f, 0.88f, 0.86f, 0.82f, 0.45f, CustomWorldMat.FORTRESS_ASHLAR)
        // Massive stone millrace pier wall along West flank supporting the overshot waterwheel!
        val westWallX = sx - hw + 0.45f
        m.addBox(MatId.STONE_LIGHT, westWallX, deckY, sz, 0.82f, 4.15f, hd * 1.85f, 0.88f, 0.86f, 0.81f, 0.45f, CustomWorldMat.FORTRESS_ASHLAR)
        m.addBox(MatId.STONE_LIGHT, westWallX, deckY + 4.12f, sz, 0.96f, 0.22f, hd * 1.92f, 0.95f, 0.93f, 0.88f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)

        // Heavy oak timber-framed hammer-mill posts with angled diagonal knee braces
        val postH = 3.95f
        for (px in floatArrayOf(sx - 0.6f, sx + hw - 0.45f)) {
            for (pz in floatArrayOf(sz - hd + 0.45f, sz + hd - 0.45f)) {
                m.addBox(MatId.STONE_LIGHT, px, deckY, pz, 0.66f, 0.62f, 0.66f, 0.92f, 0.90f, 0.85f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
                m.addBox(MatId.TIMBER_DARK, px, deckY + 0.62f, pz, 0.36f, postH - 0.62f, 0.36f, 0.38f, 0.25f, 0.16f, 0.65f)
                // Diagonal oak knee braces tying posts to eaves
                val inDirX = if (px > sx) -1f else 1f
                m.addBeam(MatId.TIMBER_DARK, px, deckY + postH - 1.15f, pz, px + inDirX * 1.05f, deckY + postH - 0.08f, pz, 0.09f, 0.09f, 4, 0.38f, 0.25f, 0.16f)
            }
        }
        // Timber eave plate beams + Verdigris-Copper Steep Gabled Mill Roof with Raised Clerestory Smoke Monitor!
        val rY = deckY + postH
        m.addBox(MatId.TIMBER_DARK, sx, rY - 0.18f, sz - hd + 0.45f, hw * 2f - 0.2f, 0.28f, 0.34f, 0.36f, 0.24f, 0.15f, 0.65f)
        m.addBox(MatId.TIMBER_DARK, sx, rY - 0.18f, sz + hd - 0.45f, hw * 2f - 0.2f, 0.28f, 0.34f, 0.36f, 0.24f, 0.15f, 0.65f)
        val peakY = rY + 2.85f
        val roofX0 = sx - hw - 0.45f; val roofX1 = sx + hw + 0.45f
        val roofZ0 = sz - hd - 0.45f; val roofZ1 = sz + hd + 0.45f
        // Two crisp copper roof slopes + half-timbered gable pediments
        m.addQuad(MatId.ROOF_COPPER, roofX0, rY, roofZ1, roofX1, rY, roofZ1, roofX1, peakY, sz, roofX0, peakY, sz, 0f, 0f, 4.2f, 2.2f, 0.34f, 0.62f, 0.56f)
        m.addQuad(MatId.ROOF_COPPER, roofX1, rY, roofZ0, roofX0, rY, roofZ0, roofX0, peakY, sz, roofX1, peakY, sz, 0f, 0f, 4.2f, 2.2f, 0.30f, 0.56f, 0.51f)
        // Gilded copper ridge rail & vented timber smoke monitor cupola
        m.addBox(MatId.CANVAS_COLOR, sx, peakY - 0.08f, sz, (roofX1 - roofX0) + 0.1f, 0.22f, 0.22f, 0.92f, 0.76f, 0.30f, 0.5f, CustomWorldMat.PALACE_GOLD)
        m.addBox(MatId.TIMBER_DARK, sx + 0.6f, peakY - 0.35f, sz, 5.2f, 1.05f, 1.65f, 0.32f, 0.22f, 0.14f, 0.65f)
        m.addTaperedBox(MatId.ROOF_COPPER, sx + 0.6f, peakY + 0.70f, sz, 5.75f, 2.15f, 5.05f, 0.22f, 0.85f, 0.36f, 0.65f, 0.58f, 0.55f)
        // Half-timbered East & West gable triangles
        for (gx in floatArrayOf(sx - hw + 0.35f, sx + hw - 0.35f)) {
            m.addTaperedBox(MatId.WALL_CREAM, gx, rY, sz, 0.26f, hd * 1.92f, 0.26f, 0.35f, peakY - rY, 0.96f, 0.93f, 0.86f, 0.5f, CustomWorldMat.PALACE_FACADE)
            m.addBeam(MatId.TIMBER_DARK, gx, rY, sz - hd + 0.25f, gx, peakY, sz, 0.10f, 0.10f, 4, 0.34f, 0.22f, 0.14f)
            m.addBeam(MatId.TIMBER_DARK, gx, rY, sz + hd - 0.25f, gx, peakY, sz, 0.10f, 0.10f, 4, 0.34f, 0.22f, 0.14f)
        }

        // --- OVERSHOT WOODEN & IRON WATERWHEEL + STONE MILLRACE FLUME (West exterior of mill!) ---
        val wheelX = westWallX - 0.88f
        val wheelZ = sz - 0.6f
        val wheelR = 2.08f
        val wheelCy = deckY + 2.02f
        // Stone-lined live water millrace basin beneath the waterwheel + elevated wooden headrace chute!
        m.addBox(MatId.STONE_LIGHT, wheelX - 0.18f, sy - 0.10f, wheelZ, 1.85f, 0.62f, 5.85f, 0.84f, 0.82f, 0.78f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
        m.addWaterQuad(wheelX - 0.18f, sy + 0.56f, wheelZ, 0.62f, 2.55f)
        // Overhead timber water-flume aqueduct trough feeding top of the wheel from the north
        m.addBox(MatId.TIMBER_DARK, wheelX, deckY + 4.18f, wheelZ - 2.35f, 0.78f, 0.42f, 3.85f, 0.40f, 0.28f, 0.18f, 0.65f)
        m.addWaterQuad(wheelX, deckY + 4.54f, wheelZ - 2.35f, 0.26f, 1.75f)
        // Support trestle posts for the aqueduct flume
        for (fz in floatArrayOf(wheelZ - 2.4f, wheelZ - 4.0f)) {
            m.addBox(MatId.TIMBER_DARK, wheelX - 0.28f, deckY, fz, 0.20f, 4.20f, 0.20f, 0.38f, 0.25f, 0.16f, 0.65f)
            m.addBox(MatId.TIMBER_DARK, wheelX + 0.28f, deckY, fz, 0.20f, 4.20f, 0.20f, 0.38f, 0.25f, 0.16f, 0.65f)
        }
        // Sculpted 12-Bucket Overshot Waterwheel (twin timber rims, iron tie-ring, 8 spokes, 12 wooden water paddles!)
        val wHalf = 0.42f
        val wheelSegs = 12
        for (i in 0 until wheelSegs) {
            val a0 = i.toFloat() / wheelSegs * TWO_PI
            val a1 = (i + 1).toFloat() / wheelSegs * TWO_PI
            val y0 = wheelCy + sin(a0) * wheelR; val z0 = wheelZ + cos(a0) * wheelR
            val y1 = wheelCy + sin(a1) * wheelR; val z1 = wheelZ + cos(a1) * wheelR
            // Outer twin oak rims & forged iron shrouds
            for (s in floatArrayOf(-wHalf, wHalf)) {
                m.addBeam(MatId.TIMBER_BARN, wheelX + s, y0, z0, wheelX + s, y1, z1, 0.11f, 0.11f, 4, 0.56f, 0.38f, 0.22f)
            }
            // Transverse wooden water bucket blade spanning between the two rims!
            val ym = wheelCy + sin(a0) * (wheelR - 0.14f); val zm = wheelZ + cos(a0) * (wheelR - 0.14f)
            m.addBeam(MatId.TIMBER_DARK, wheelX - wHalf, ym, zm, wheelX + wHalf, ym, zm, 0.08f, 0.08f, 4, 0.42f, 0.28f, 0.17f, capEnds = true)
            if (i % 2 == 0) {
                // Heavy oak radial spokes
                m.addBeam(MatId.TIMBER_BARN, wheelX, wheelCy, wheelZ, wheelX, y0, z0, 0.075f, 0.065f, 4, 0.58f, 0.40f, 0.24f)
            }
        }
        // Horizontal Iron-Banded Oak Camshaft Axle running through the west stone wall directly to the Helve Trip-Hammer!
        m.addBeam(MatId.TIMBER_DARK, wheelX - 0.65f, wheelCy, wheelZ, sx - 2.35f, wheelCy, wheelZ, 0.24f, 0.24f, 8, 0.40f, 0.26f, 0.16f, capEnds = true)
        // Iron cam-lobe drum inside the forge bay that lifts the trip-hammer tail!
        m.addBeam(MatId.CANVAS_COLOR, sx - 3.65f, wheelCy, wheelZ, sx - 2.75f, wheelCy, wheelZ, 0.38f, 0.38f, 8, 0.26f, 0.28f, 0.32f, CustomWorldMat.SMELTER_IRON, capEnds = true)

        // --- MECHANICAL HELVE TRIP-HAMMER & FORGING ANVILS ---
        val thx = sx - 1.0f; val thz = sz - 0.6f
        m.addBox(MatId.TIMBER_DARK, thx - 1.15f, deckY, thz, 0.56f, 2.25f, 1.32f, 0.36f, 0.24f, 0.15f, 0.7f)
        m.addBeam(MatId.TIMBER_BARN, thx - 2.15f, deckY + 1.98f, thz, thx + 1.38f, deckY + 1.44f, thz, 0.19f, 0.16f, 6, 0.54f, 0.36f, 0.21f, capEnds = true)
        m.addBox(MatId.CANVAS_COLOR, thx + 1.24f, deckY + 1.08f, thz, 0.48f, 0.66f, 0.44f, 0.28f, 0.30f, 0.36f, 0.8f, CustomWorldMat.SMELTER_IRON)
        m.addHornedAnvilOnStump(thx + 1.24f, deckY, thz, glowingWorkpiece = true)
        // Second Hand-Shaping Armor Anvil & Stake Bickiron in front of the furnace
        m.addHornedAnvilOnStump(sx + 1.55f, deckY, sz + 1.95f, glowingWorkpiece = true)

        // --- SCULPTED DOMED BRICK PLATE-TEMPERING BEEHIVE FURNACE & TWIN ACCORDION BELLOWS ---
        val fx = sx - 2.85f; val fz = sz + 2.15f
        m.addCylinder(MatId.CHIMNEY_BRICK, fx, deckY, fz, 1.65f, 1.52f, 1.95f, 10, 0.90f, 0.82f, 0.76f, CustomWorldMat.SMELTER_BRICK)
        m.addCylinder(MatId.CHIMNEY_BRICK, fx, deckY + 1.95f, fz, 1.52f, 0.68f, 1.25f, 10, 0.88f, 0.80f, 0.74f, CustomWorldMat.SMELTER_BRICK)
        // Glowing molten firebox aperture recessed low on the furnace front (+X face)
        m.addBox(MatId.CANVAS_COLOR, fx + 1.48f, deckY + 0.68f, fz, 0.18f, 0.86f, 1.05f, 1.0f, 0.62f, 0.18f, 0.9f, CustomWorldMat.SMELTER_MOLTEN)
        // Iron tension straps & tall copper-capped furnace chimney stack rising above the mill roof!
        m.addCylinder(MatId.CANVAS_COLOR, fx, deckY + 1.20f, fz, 1.60f, 1.60f, 0.10f, 10, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON, capTop = false)
        m.addCylinder(MatId.CHIMNEY_BRICK, fx, deckY + 3.15f, fz, 0.66f, 0.54f, 5.45f, 10, 0.88f, 0.80f, 0.74f, CustomWorldMat.SMELTER_BRICK)
        m.addCylinder(MatId.STONE_LIGHT, fx, deckY + 8.58f, fz, 0.72f, 0.68f, 0.26f, 10, 0.95f, 0.93f, 0.88f, CustomWorldMat.PALACE_LIMESTONE)
        // Hinged Oak & Leather Accordion Forge Bellows pumping air into the furnace!
        m.addTaperedBox(MatId.TIMBER_BARN, fx + 0.15f, deckY + 0.88f, fz - 1.95f, 1.12f, 0.92f, 0.58f, 0.62f, 0.52f, 0.46f, 0.28f, 0.18f, 0.7f)
        m.addBeam(MatId.CANVAS_COLOR, fx + 0.15f, deckY + 1.05f, fz - 1.48f, fx + 0.15f, deckY + 1.05f, fz - 1.18f, 0.08f, 0.06f, 6, 0.24f, 0.26f, 0.30f, CustomWorldMat.SMELTER_IRON)

        // --- DRESSED-STONE LIVE WATER QUENCHING TROUGH & ARMOR COOLING RACK (East end of mill) ---
        val qx = sx + 4.45f; val qz = sz + 0.25f
        m.addBox(MatId.STONE_LIGHT, qx, deckY, qz, 1.85f, 0.82f, 3.05f, 0.92f, 0.90f, 0.86f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        m.addWaterQuad(qx, deckY + 0.74f, qz, 0.68f, 1.24f)
        m.addShadowQuad(sx, sz, hw + 1.6f, hd + 1.2f, 0.48f)
    }

    // =========================================================================
    // 2. NE SECTOR: CRYSTAL-VAULTED IMPERIAL ARMORY PAVILION & WARHORSE STATUE
    // =========================================================================
    fun buildCrystalArmoryPavilion(m: ArsenalMeshBuilder) {
        val cx = 10.6f; val cz = -7.6f
        val py = m.gy(cx, cz)
        val pHalfW = 5.95f
        val pHalfD = 4.65f
        val floorY = py + 0.56f

        // Stepped Dressed-Limestone Plinth + Inlaid Royal Mosaic Floor + Royal-Blue & Gold Carpet Runner!
        m.addBox(MatId.STONE_LIGHT, cx, py - 0.16f, cz, pHalfW * 2f + 0.75f, 0.44f, pHalfD * 2f + 0.75f, 0.92f, 0.90f, 0.86f, 0.45f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.STONE_LIGHT, cx, py + 0.28f, cz, pHalfW * 2f, 0.28f, pHalfD * 2f, 0.95f, 0.93f, 0.89f, 0.45f, CustomWorldMat.RALLY_PARADE_MOSAIC)
        // Royal sapphire-blue velvet exhibition runner with gold edge stripes
        m.addBox(MatId.CANVAS_COLOR, cx, floorY, cz, pHalfW * 1.56f, 0.05f, pHalfD * 1.38f, 0.16f, 0.30f, 0.66f, 0.6f, CustomWorldMat.RALLY_VELVET_DAMASK)
        m.addBox(MatId.CANVAS_COLOR, cx, floorY + 0.01f, cz - pHalfD * 0.64f, pHalfW * 1.56f, 0.045f, 0.14f, 0.94f, 0.78f, 0.28f, 0.6f, CustomWorldMat.PALACE_GOLD)
        m.addBox(MatId.CANVAS_COLOR, cx, floorY + 0.01f, cz + pHalfD * 0.64f, pHalfW * 1.56f, 0.045f, 0.14f, 0.94f, 0.78f, 0.28f, 0.6f, CustomWorldMat.PALACE_GOLD)
        // Broad stone ceremonial steps facing South toward the central plaza
        m.addBox(MatId.STONE_LIGHT, cx, py - 0.08f, cz + pHalfD + 0.62f, 4.4f, 0.28f, 0.72f, 0.94f, 0.92f, 0.88f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)

        // 8 Slender Cast-Iron Classical Columns on Limestone Plinths supporting an Arched Glass-Vaulted Roof!
        val colH = 4.35f
        val colXs = floatArrayOf(cx - pHalfW + 0.55f, cx - pHalfW * 0.34f, cx + pHalfW * 0.34f, cx + pHalfW - 0.55f)
        val colZs = floatArrayOf(cz - pHalfD + 0.55f, cz + pHalfD - 0.55f)
        for (px in colXs) {
            for (pz in colZs) {
                m.addBox(MatId.STONE_LIGHT, px, floorY, pz, 0.68f, 0.64f, 0.68f, 0.95f, 0.93f, 0.88f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
                m.addCylinder(MatId.CANVAS_COLOR, px, floorY + 0.64f, pz, 0.18f, 0.15f, colH - 0.64f, 8, 0.22f, 0.26f, 0.32f, CustomWorldMat.SMELTER_IRON)
                m.addCylinder(MatId.CANVAS_COLOR, px, floorY + colH - 0.20f, pz, 0.16f, 0.28f, 0.22f, 8, 0.94f, 0.78f, 0.28f, CustomWorldMat.PALACE_GOLD)
            }
        }
        // Ornate Verdigris-Copper Cornice Frame + Translucent Sky-Blue Barrel-Vaulted Glass Skylight Roof!
        val eaveY = floorY + colH
        val vaultH = 2.65f
        m.addBox(MatId.ROOF_COPPER, cx, eaveY, cz - pHalfD + 0.55f, pHalfW * 2f - 0.4f, 0.34f, 0.46f, 0.34f, 0.64f, 0.56f)
        m.addBox(MatId.ROOF_COPPER, cx, eaveY, cz + pHalfD - 0.55f, pHalfW * 2f - 0.4f, 0.34f, 0.46f, 0.34f, 0.64f, 0.56f)
        // Curved 6-facet barrel-vaulted glass skylight spanning from North to South eaves!
        val spanZ = pHalfD - 0.55f
        val glassX0 = cx - pHalfW + 0.55f; val glassX1 = cx + pHalfW - 0.55f
        val vaultSegs = 6
        for (i in 0 until vaultSegs) {
            val a0 = PI.toFloat() * i / vaultSegs
            val a1 = PI.toFloat() * (i + 1) / vaultSegs
            val z0 = cz + cos(a0) * spanZ; val y0 = eaveY + 0.32f + sin(a0) * vaultH
            val z1 = cz + cos(a1) * spanZ; val y1 = eaveY + 0.32f + sin(a1) * vaultH
            val tint = 0.86f + 0.12f * sin((a0 + a1) * 0.5f)
            m.addQuad(
                MatId.CANVAS_COLOR,
                glassX0, y0, z0, glassX1, y0, z0, glassX1, y1, z1, glassX0, y1, z1,
                0f, 0f, 3f, 1f, 0.68f * tint, 0.84f * tint, 0.94f * tint, CustomWorldMat.NONE
            )
            // Cast-iron arched structural ribs above every column pair!
            for (rx in colXs) {
                m.addBeam(MatId.CANVAS_COLOR, rx, y0, z0, rx, y1, z1, 0.068f, 0.068f, 4, 0.22f, 0.25f, 0.30f, CustomWorldMat.SMELTER_IRON)
            }
        }
        // Gilded Copper Ridge Cresting + 3 Heraldic Spire Finials crowning the Crystal Pavilion!
        val ridgeY = eaveY + 0.32f + vaultH
        m.addBox(MatId.CANVAS_COLOR, cx, ridgeY - 0.06f, cz, (glassX1 - glassX0) + 0.2f, 0.24f, 0.20f, 0.94f, 0.78f, 0.28f, 0.5f, CustomWorldMat.PALACE_GOLD)
        for (fx in floatArrayOf(glassX0 + 0.15f, cx, glassX1 - 0.15f)) {
            m.addCylinder(MatId.CANVAS_COLOR, fx, ridgeY + 0.15f, cz, 0.09f, 0.025f, 1.35f, 6, 0.95f, 0.78f, 0.30f, CustomWorldMat.PALACE_GOLD)
            m.addSphere(MatId.CANVAS_COLOR, fx, ridgeY + 0.88f, cz, 0.18f, 0.18f, 0.18f, 4, 6, 0.96f, 0.82f, 0.32f, CustomWorldMat.PALACE_GOLD)
        }
        // Hanging wrought-iron lanterns at the South Pavilion Entrance columns
        m.addWroughtIronLantern(cx - pHalfW * 0.34f, eaveY - 0.65f, cz + pHalfD - 0.25f, scale = 0.82f, warmTint = true)
        m.addWroughtIronLantern(cx + pHalfW * 0.34f, eaveY - 0.65f, cz + pHalfD - 0.25f, scale = 0.82f, warmTint = true)

        // --- CENTERPIECE SCULPTURE: FULL-PLATE BARDED WARHORSE & ARMORED JOUSTING KNIGHT STATUE! ---
        val hx = cx; val hz = cz - 0.25f
        val pedTopY = floorY + 0.68f
        m.addBox(MatId.STONE_LIGHT, hx, floorY + 0.04f, hz, 3.15f, 0.64f, 1.65f, 0.96f, 0.94f, 0.90f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.CANVAS_COLOR, hx, floorY + 0.26f, hz + 0.84f, 1.45f, 0.28f, 0.06f, 0.94f, 0.78f, 0.28f, 0.5f, CustomWorldMat.PALACE_GOLD)
        // Armored Warhorse Legs (4 steel-armored limbs)
        for (lx in floatArrayOf(hx - 0.82f, hx + 0.82f)) {
            for (lz in floatArrayOf(hz - 0.34f, hz + 0.34f)) {
                m.addCylinder(MatId.CANVAS_COLOR, lx, pedTopY, lz, 0.11f, 0.13f, 1.15f, 6, 0.72f, 0.76f, 0.82f, CustomWorldMat.SMELTER_IRON)
            }
        }
        // Sculpted Warhorse Barrel + Royal-Blue Gold-Trimmed Caparison Cloth + Steel Peytral Chest Armor
        m.addBeam(MatId.CANVAS_COLOR, hx - 0.95f, pedTopY + 1.28f, hz, hx + 0.95f, pedTopY + 1.32f, hz, 0.48f, 0.50f, 10, 0.80f, 0.84f, 0.90f, CustomWorldMat.SMELTER_IRON, capEnds = true)
        m.addBox(MatId.CANVAS_COLOR, hx, pedTopY + 0.72f, hz, 1.88f, 0.74f, 1.02f, 0.16f, 0.32f, 0.68f, 0.7f, CustomWorldMat.RALLY_VELVET_DAMASK)
        // Armored Arched Horse Neck (Crinet) & Steel Chamfron Head facing East (+X)!
        m.addBeam(MatId.CANVAS_COLOR, hx + 0.78f, pedTopY + 1.42f, hz, hx + 1.32f, pedTopY + 2.28f, hz, 0.34f, 0.22f, 8, 0.84f, 0.88f, 0.94f, CustomWorldMat.SMELTER_IRON, capEnds = true)
        m.addBeam(MatId.CANVAS_COLOR, hx + 1.28f, pedTopY + 2.24f, hz, hx + 1.78f, pedTopY + 1.98f, hz, 0.20f, 0.11f, 7, 0.86f, 0.90f, 0.95f, CustomWorldMat.SMELTER_IRON, capEnds = true)
        // Gilded Horse Crest Plume & Sweeping Armored Tail
        m.addBeam(MatId.CANVAS_COLOR, hx + 1.28f, pedTopY + 2.38f, hz, hx + 1.05f, pedTopY + 2.75f, hz, 0.06f, 0.09f, 5, 0.96f, 0.80f, 0.24f, CustomWorldMat.PALACE_GOLD, capEnds = true)
        m.addBeam(MatId.CANVAS_COLOR, hx - 0.98f, pedTopY + 1.35f, hz, hx - 1.42f, pedTopY + 0.58f, hz, 0.12f, 0.05f, 5, 0.28f, 0.24f, 0.22f)
        // Mounted Gilded Full-Plate Jousting Knight in the Saddle + Couched Royal Tournament Lance!
        m.addCylinder(MatId.CANVAS_COLOR, hx - 0.05f, pedTopY + 1.65f, hz, 0.26f, 0.32f, 0.74f, 8, 0.86f, 0.90f, 0.95f, CustomWorldMat.SMELTER_IRON)
        m.addCylinder(MatId.CANVAS_COLOR, hx - 0.05f, pedTopY + 2.35f, hz, 0.24f, 0.18f, 0.10f, 8, 0.95f, 0.78f, 0.28f, CustomWorldMat.PALACE_GOLD)
        m.addSphere(MatId.CANVAS_COLOR, hx - 0.05f, pedTopY + 2.66f, hz, 0.19f, 0.22f, 0.19f, 4, 8, 0.88f, 0.91f, 0.96f, CustomWorldMat.SMELTER_IRON)
        m.addBeam(MatId.CANVAS_COLOR, hx - 0.05f, pedTopY + 2.86f, hz, hx - 0.48f, pedTopY + 3.06f, hz, 0.055f, 0.025f, 5, 0.84f, 0.16f, 0.18f, CustomWorldMat.RALLY_VELVET_DAMASK, capEnds = true)
        // Diagonal Gilded & Royal-Blue Jousting Lance + Heater Shield!
        m.addBeam(MatId.CANVAS_COLOR, hx - 0.65f, pedTopY + 1.72f, hz + 0.44f, hx + 2.55f, pedTopY + 3.35f, hz + 0.44f, 0.075f, 0.018f, 6, 0.94f, 0.78f, 0.28f, CustomWorldMat.PALACE_GOLD, capEnds = true)
        m.addHeraldicShield(hx + 0.12f, pedTopY + 1.68f, hz - 0.48f, PI.toFloat(), 0.16f, 0.34f, 0.72f)

        // --- 4 FLANKING MUSEUM-GRADE ARTICULATED FULL-PLATE KNIGHT ARMOR STANDS ---
        val standPlumes = arrayOf(
            floatArrayOf(0.18f, 0.40f, 0.84f),
            floatArrayOf(0.96f, 0.78f, 0.22f),
            floatArrayOf(0.84f, 0.16f, 0.18f),
            floatArrayOf(0.95f, 0.94f, 0.92f)
        )
        val standPos = arrayOf(
            floatArrayOf(cx - 3.95f, cz - 2.35f, 0.35f),
            floatArrayOf(cx + 3.95f, cz - 2.35f, -0.35f),
            floatArrayOf(cx - 3.95f, cz + 1.85f, 0.25f),
            floatArrayOf(cx + 3.95f, cz + 1.85f, -0.25f)
        )
        for (i in standPos.indices) {
            val sp = standPos[i]; val pl = standPlumes[i]
            m.addCylinder(MatId.STONE_LIGHT, sp[0], floorY + 0.04f, sp[1], 0.64f, 0.58f, 0.24f, 8, 0.96f, 0.94f, 0.89f, CustomWorldMat.PALACE_LIMESTONE)
            m.addFullPlateArmorStand(sp[0], floorY + 0.28f, sp[1], facingYaw = sp[2], plumeR = pl[0], plumeG = pl[1], plumeB = pl[2], gildedTrim = true)
        }
        m.addShadowQuad(cx, cz, pHalfW + 1.1f, pHalfD + 1.1f, 0.46f)
    }

    // =========================================================================
    // 3. SE SECTOR: POLISHING GRINDSTONE, ROYAL ARMOR WAGON & 4 LIVING OAKS
    // =========================================================================
    fun buildPolishingBenchWagonAndLivingOaks(m: ArsenalMeshBuilder) {
        // A. Pedal-Driven Sandstone Plate-Polishing Grindstone & Master Armorer's Bench (at +6.8, +8.4)
        val gx = 6.6f; val gz = 8.4f
        val gy = m.gy(gx, gz)
        // Heavy oak trestle frame + sandstone wheel + wooden splash trough
        m.addBox(MatId.TIMBER_DARK, gx, gy, gz, 1.45f, 0.84f, 0.78f, 0.44f, 0.30f, 0.19f, 0.65f)
        m.addBeam(MatId.STONE_LIGHT, gx, gy + 0.96f, gz - 0.18f, gx, gy + 0.96f, gz + 0.18f, 0.54f, 0.54f, 12, 0.86f, 0.83f, 0.74f, CustomWorldMat.PALACE_LIMESTONE, capEnds = true)
        m.addBeam(MatId.CANVAS_COLOR, gx, gy + 0.96f, gz - 0.48f, gx, gy + 0.96f, gz + 0.48f, 0.045f, 0.045f, 6, 0.24f, 0.26f, 0.30f, CustomWorldMat.SMELTER_IRON, capEnds = true)
        // Armor-smithing oak workbench with gleaming breastplates & visored helmets lined up for inspection!
        val bx = 6.6f; val bz = 11.4f; val by = m.gy(bx, bz)
        m.addBox(MatId.TIMBER_BARN, bx, by + 0.78f, bz, 3.05f, 0.14f, 1.05f, 0.66f, 0.48f, 0.30f, 0.65f)
        for (lx in floatArrayOf(bx - 1.32f, bx + 1.32f)) {
            for (lz in floatArrayOf(bz - 0.38f, bz + 0.38f)) {
                m.addBox(MatId.TIMBER_DARK, lx, by, lz, 0.14f, 0.78f, 0.14f, 0.40f, 0.27f, 0.17f, 0.65f)
            }
        }
        // 3 Polished steel helmets & 2 gilded pauldrons resting on the armorer's finishing bench!
        for (k in -1..1) {
            m.addSphere(MatId.CANVAS_COLOR, bx + k * 0.88f, by + 1.12f, bz - 0.12f, 0.18f, 0.21f, 0.19f, 4, 8, 0.88f, 0.91f, 0.96f, CustomWorldMat.SMELTER_IRON)
            m.addCylinder(MatId.CANVAS_COLOR, bx + k * 0.88f, by + 0.92f, bz - 0.12f, 0.16f, 0.14f, 0.08f, 8, 0.94f, 0.78f, 0.28f, CustomWorldMat.PALACE_GOLD)
        }
        m.addHeraldicShield(bx + 1.65f, by + 0.04f, bz, 0.35f, 0.16f, 0.34f, 0.72f)
        m.addShadowQuad(bx, bz, 1.85f, 0.85f, 0.40f)

        // B. Authentic 4-Wheeled Spoked Royal Armor Supply Wagon (at +12.6, +8.4, royal blue blanket!)
        val wx = 12.6f; val wz = 8.4f
        val deckY = m.addEuropeanCargoWagonChassis(wx, wz, blanketR = 0.16f, blanketG = 0.32f, blanketB = 0.68f)
        m.addBox(MatId.TIMBER_BARN, wx - 1.15f, deckY, wz - 0.32f, 1.05f, 0.64f, 0.74f, 0.68f, 0.49f, 0.30f, 0.7f)
        m.addBox(MatId.CANVAS_COLOR, wx - 1.15f, deckY + 0.28f, wz - 0.32f, 1.08f, 0.09f, 0.77f, 0.24f, 0.26f, 0.30f, 0.8f, CustomWorldMat.SMELTER_IRON)
        m.addFullPlateArmorStand(wx + 0.15f, deckY, wz, facingYaw = 0.25f, plumeR = 0.18f, plumeG = 0.40f, plumeB = 0.84f, gildedTrim = true)
        m.addHeraldicShield(wx - 0.55f, deckY + 0.04f, wz + 0.58f, 0.15f, 0.16f, 0.34f, 0.72f)
        m.addHeraldicShield(wx - 1.25f, deckY + 0.04f, wz + 0.58f, -0.10f, 0.82f, 0.18f, 0.18f)

        // C. 4 Living Alpha-Cutout Broadleaf European Oak Trees framing the guild courtyard corners!
        m.addLivingOakTree(-17.6f, -13.4f, scale = 0.88f, seed = 107)
        m.addLivingOakTree(17.5f, -13.4f, scale = 0.90f, seed = 213)
        m.addLivingOakTree(17.4f, 13.4f, scale = 0.92f, seed = 319)
        m.addLivingOakTree(-17.4f, 13.6f, scale = 0.86f, seed = 421)
    }
}
