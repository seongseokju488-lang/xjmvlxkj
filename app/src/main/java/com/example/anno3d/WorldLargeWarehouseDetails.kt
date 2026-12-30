package com.example.anno3d

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Architectural & Mechanical Detail Modules for the Ultra-Precision Large Imperial Warehouse
 * (`WorldLargeWarehouseBuilder`):
 *  - Twin Projecting 2-Story Side Wing Halls (West Rail Cargo Wing + East Customs Tally Wing)
 *  - Twin Riveted Lattice-Boom Steam-Winch Jib Cranes
 *  - 2 Detailed 10-Spoke Freight Drays, Platform Weighbridge & Tiered Imperial Cargo Pyramids
 *  - Monumental Imperial Brick & Wrought-Iron Perimeter Walls, Grand Arched Gatehouses,
 *    Courtyard Gas Lamps & 4 Sculpted Corner Oaks in Limestone Tree-Wells
 */
internal object WorldLargeWarehouseDetails {

    private const val TWO_PI = (PI * 2.0).toFloat()

    // =========================================================================
    // 3. TWIN PROJECTING 2-STORY SIDE WING HALLS (U-SHAPED FREIGHT COURTYARD)
    // =========================================================================
    fun buildTwinSideWingHalls(mb: WorldLargeWarehouseBuilder.LargeWarehouseMeshBuilder) {
        val wingHalfW = 3.50f
        val wingHalfD = 4.90f
        val wCz = 1.50f // Spans z = -3.40 .. +6.40 (aligns rail portal cleanly at z = 4.80!)

        for (side in floatArrayOf(-1f, 1f)) {
            val wCx = side * 14.90f // Spans x = ±(11.40 .. 18.40)
            val wy = mb.gy(wCx, wCz)
            val xMin = wCx - wingHalfW; val xMax = wCx + wingHalfW
            val zMin = wCz - wingHalfD; val zMax = wCz + wingHalfD
            val innerX = if (side < 0f) xMax else xMin
            val outerX = if (side < 0f) xMin else xMax
            val inwardSign = -side // West wing faces +X, East wing faces -X

            mb.addShadowBlob(wCx, wCz, wingHalfW + 1.4f, wingHalfD + 1.3f)

            // Rusticated ashlar foundation plinth & molded limestone water-table cap
            val plinthTop = wy + 1.08f
            val floor2Y = wy + 4.35f
            val wallTop = wy + 7.55f
            mb.addBox(MatId.STONE_LIGHT, xMin - 0.32f, wy - 0.55f, zMin - 0.32f, xMax + 0.32f, plinthTop, zMax + 0.32f, 0.90f, 0.88f, 0.83f, 0.45f, CustomWorldMat.FORTRESS_ASHLAR)
            mb.addBox(MatId.STONE_LIGHT, xMin - 0.38f, plinthTop - 0.14f, zMin - 0.38f, xMax + 0.38f, plinthTop + 0.06f, zMax + 0.38f, 0.95f, 0.93f, 0.87f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)

            // 2-Story Flemish-Bond Red Brick Wing Body (`MARKET_BRICK`) + Limestone Quoins & Cornice
            mb.addBox(MatId.WALL_BRICK, xMin, plinthTop, zMin, xMax, wallTop, zMax, 0.95f, 0.85f, 0.79f, 0.40f, CustomWorldMat.MARKET_BRICK)
            mb.addCornerQuoins(xMin, zMax, plinthTop, wallTop, 1f, -1f, 0.80f)
            mb.addCornerQuoins(xMax, zMax, plinthTop, wallTop, -1f, -1f, 0.80f)
            mb.addCornerQuoins(xMin, zMin, plinthTop, wallTop, 1f, 1f, 0.80f)
            mb.addCornerQuoins(xMax, zMin, plinthTop, wallTop, -1f, 1f, 0.80f)
            // Mid-story limestone stringcourse & grand upper cornice
            mb.addBox(MatId.STONE_LIGHT, xMin - 0.22f, floor2Y - 0.14f, zMin - 0.22f, xMax + 0.22f, floor2Y + 0.18f, zMax + 0.22f, 0.95f, 0.93f, 0.87f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            mb.addBox(MatId.STONE_LIGHT, xMin - 0.34f, wallTop - 0.22f, zMin - 0.34f, xMax + 0.34f, wallTop + 0.28f, zMax + 0.34f, 0.97f, 0.95f, 0.90f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)

            // INWARD-FACING ARCHED RAIL-TUNNEL PORTAL AT z = 4.80 (receiving the narrow-gauge rails cleanly!)
            val railZ = 4.80f
            val rPortalHalf = 1.28f
            val rSpringY = wy + 2.55f
            val pXMin = minOf(innerX, innerX + inwardSign * 0.28f)
            val pXMax = maxOf(innerX, innerX + inwardSign * 0.28f)
            mb.addBox(MatId.STONE_LIGHT, pXMin, wy + 0.05f, railZ - rPortalHalf - 0.32f, pXMax, rSpringY, railZ - rPortalHalf, 0.94f, 0.92f, 0.86f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            mb.addBox(MatId.STONE_LIGHT, pXMin, wy + 0.05f, railZ + rPortalHalf, pXMax, rSpringY, railZ + rPortalHalf + 0.32f, 0.94f, 0.92f, 0.86f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            mb.addRadialArchX(innerX + inwardSign * 0.14f, rSpringY, railZ, rPortalHalf, rPortalHalf + 0.36f, 0.32f, segs = 10)
            // Deep shadowed rail tunnel interior backing
            val bgXMin = minOf(innerX, innerX + inwardSign * 0.08f)
            val bgXMax = maxOf(innerX, innerX + inwardSign * 0.08f)
            mb.addBox(MatId.CANVAS_COLOR, bgXMin, wy + 0.08f, railZ - rPortalHalf + 0.02f, bgXMax, rSpringY + 0.02f, railZ + rPortalHalf - 0.02f, 0.11f, 0.10f, 0.09f)
            for (i in 0 until 8) {
                val a0 = PI.toFloat() * i / 8f
                val a1 = PI.toFloat() * (i + 1) / 8f
                val xFace = innerX + inwardSign * 0.08f
                val z0 = railZ + cos(a0) * (rPortalHalf - 0.02f); val y0 = rSpringY + sin(a0) * (rPortalHalf - 0.02f)
                val z1 = railZ + cos(a1) * (rPortalHalf - 0.02f); val y1 = rSpringY + sin(a1) * (rPortalHalf - 0.02f)
                if (inwardSign > 0f) {
                    mb.addTri(MatId.CANVAS_COLOR, xFace, rSpringY, railZ, xFace, y1, z1, xFace, y0, z0, 0.5f, 0.5f, 1f, 0.5f, 0.5f, 1f, 0.11f, 0.10f, 0.09f)
                } else {
                    mb.addTri(MatId.CANVAS_COLOR, xFace, rSpringY, railZ, xFace, y0, z0, xFace, y1, z1, 0.5f, 0.5f, 1f, 0.5f, 0.5f, 1f, 0.11f, 0.10f, 0.09f)
                }
            }

            // Second inward ground bay (z = -0.35): Arched industrial window / office bay
            mb.addArchedWindowX(innerX, plinthTop + 0.55f, -0.35f, inwardSign, width = 1.95f, height = 2.35f)
            // Upper-story inward arched sash windows (at z = -0.35 & z = 4.20)
            mb.addArchedWindowX(innerX, floor2Y + 0.52f, -0.35f, inwardSign, width = 1.80f, height = 2.25f)
            mb.addArchedWindowX(innerX, floor2Y + 0.52f, 4.20f, inwardSign, width = 1.80f, height = 2.25f)
            // Outer-wall & South-end arched windows for complete 360-degree richness!
            for (wz in floatArrayOf(-0.4f, 3.8f)) {
                mb.addArchedWindowX(outerX, plinthTop + 0.58f, wz, side, width = 1.75f, height = 2.20f)
                mb.addArchedWindowX(outerX, floor2Y + 0.52f, wz, side, width = 1.75f, height = 2.20f)
            }
            mb.addArchedWindowZ(wCx, plinthTop + 0.58f, zMax, +1f, width = 1.85f, height = 2.25f)
            mb.addArchedWindowZ(wCx, floor2Y + 0.52f, zMax, +1f, width = 1.85f, height = 2.25f)

            // 2-Tier Imperial Slate Mansard Roof (`PALACE_MANSARD`) with Copper Ridge Cresting!
            mb.addMansardRoof(
                MatId.ROOF_SLATE,
                xMin - 0.48f, xMax + 0.48f, zMin - 0.48f, zMax + 0.48f,
                wallTop + 0.22f, wallTop + 2.05f, wallTop + 3.15f,
                curbInsetX = 0.88f, curbInsetZ = 0.95f,
                topInsetX = 1.15f, topInsetZ = 1.25f,
                r = 0.79f, g = 0.83f, b = 0.91f,
                custom = CustomWorldMat.PALACE_MANSARD
            )
            // Copper ridge crest rail & twin brass orb finials along each wing roof ridge
            mb.addBox(MatId.ROOF_COPPER, wCx - 0.10f, wallTop + 3.12f, wCz - 2.4f, wCx + 0.10f, wallTop + 3.44f, wCz + 2.4f, 0.34f, 0.64f, 0.54f)
            for (fz in floatArrayOf(wCz - 2.35f, wCz + 2.35f)) {
                mb.addCylinder(MatId.CANVAS_COLOR, wCx, wallTop + 3.18f, fz, 0.08f, 0.03f, 0.82f, 6, 0.94f, 0.78f, 0.28f, CustomWorldMat.PALACE_GOLD)
                mb.addSphere(MatId.CANVAS_COLOR, wCx, wallTop + 3.68f, fz, 0.16f, 0.16f, 0.16f, 4, 6, 0.96f, 0.80f, 0.30f, CustomWorldMat.PALACE_GOLD)
            }

            if (side < 0f) {
                // WEST WING SPECIALTY: Inward Attic Hoist Dormer Loft + Projecting Steel Hoist & Suspended Barrel + Brick Chimney!
                val dZ = 1.85f
                mb.addBox(MatId.STONE_LIGHT, innerX - 1.45f, wallTop + 0.28f, dZ - 1.15f, innerX + 0.18f, wallTop + 2.22f, dZ + 1.15f, 0.94f, 0.92f, 0.86f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
                mb.addBox(MatId.TIMBER_DARK, innerX + 0.14f, wallTop + 0.45f, dZ - 0.72f, innerX + 0.26f, wallTop + 1.92f, dZ + 0.72f, 0.44f, 0.30f, 0.18f)
                mb.addHippedRoof(MatId.ROOF_COPPER, innerX - 1.58f, innerX + 0.45f, dZ - 1.32f, dZ + 1.32f, wallTop + 2.20f, wallTop + 2.98f, 0.55f, 0.55f, 0.34f, 0.64f, 0.56f)
                // Steel cat-head hoist beam & hanging oak hogshead barrel
                mb.addBeam(MatId.CANVAS_COLOR, innerX - 0.2f, wallTop + 2.08f, dZ, innerX + 1.75f, wallTop + 2.08f, dZ, 0.09f, 0.08f, 5, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON)
                mb.addBeam(MatId.CANVAS_COLOR, innerX + 1.52f, wallTop + 2.04f, dZ, innerX + 1.52f, floor2Y + 1.68f, dZ, 0.028f, 0.028f, 4, 0.74f, 0.64f, 0.46f)
                mb.addBarrel(innerX + 1.52f, floor2Y + 0.70f, dZ, 0.38f, 0.96f)
                // Tall brick office chimney with stone crown on West Wing outer edge
                mb.addBox(MatId.WALL_BRICK, outerX + 0.55f, wallTop + 0.20f, wCz - 2.65f, outerX + 1.75f, wallTop + 4.45f, wCz - 1.45f, 0.92f, 0.80f, 0.74f, 0.45f, CustomWorldMat.MARKET_BRICK)
                mb.addBox(MatId.STONE_LIGHT, outerX + 0.42f, wallTop + 4.42f, wCz - 2.78f, outerX + 1.88f, wallTop + 4.72f, wCz - 1.32f, 0.95f, 0.93f, 0.87f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            } else {
                // EAST WING SPECIALTY: Covered Customs Tally Veranda (`MARKET_AWNING`), Brass Balance Scale & Copper Dormers!
                for (dz in floatArrayOf(-0.2f, 3.6f)) {
                    mb.addBox(MatId.STONE_LIGHT, innerX - 0.18f, wallTop + 0.28f, dz - 0.92f, innerX + 1.25f, wallTop + 1.98f, dz + 0.92f, 0.94f, 0.92f, 0.86f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
                    mb.addBox(MatId.CANVAS_COLOR, innerX - 0.22f, wallTop + 0.52f, dz - 0.58f, innerX - 0.14f, wallTop + 1.72f, dz + 0.58f, 0.96f, 0.88f, 0.62f)
                    mb.addHippedRoof(MatId.ROOF_COPPER, innerX - 0.42f, innerX + 1.40f, dz - 1.08f, dz + 1.08f, wallTop + 1.96f, wallTop + 2.68f, 0.48f, 0.48f, 0.34f, 0.64f, 0.56f)
                }
                // Covered Striped-Awning Customs Tally Porch along East Wing South End (z = +6.40 .. +8.45)
                val porchY = mb.gy(wCx, zMax + 1.0f)
                mb.addBox(MatId.STONE_LIGHT, xMin + 0.2f, porchY - 0.15f, zMax, xMax - 0.2f, porchY + 0.32f, zMax + 2.05f, 0.92f, 0.90f, 0.85f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
                for (px in floatArrayOf(xMin + 0.45f, wCx, xMax - 0.45f)) {
                    mb.addCylinder(MatId.CANVAS_COLOR, px, porchY + 0.32f, zMax + 1.88f, 0.09f, 0.08f, 2.52f, 8, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON)
                }
                // Sloped woven striped awning (`MARKET_AWNING`)
                mb.addQuad(
                    MatId.CANVAS_COLOR,
                    xMin + 0.22f, porchY + 2.72f, zMax + 2.15f,
                    xMax - 0.22f, porchY + 2.72f, zMax + 2.15f,
                    xMax - 0.22f, porchY + 3.45f, zMax + 0.02f,
                    xMin + 0.22f, porchY + 3.45f, zMax + 0.02f,
                    0f, 0f, 3.0f, 1.4f, 0.96f, 0.92f, 0.84f,
                    CustomWorldMat.MARKET_AWNING
                )
                // Customs Clerk's Oak Tally Counter + Gilded Brass Balance Scale + Sealed Imperial Chests!
                mb.addBox(MatId.TIMBER_DARK, wCx - 1.55f, porchY + 0.32f, zMax + 0.85f, wCx + 0.45f, porchY + 1.24f, zMax + 1.45f, 0.48f, 0.34f, 0.20f)
                mb.addCylinder(MatId.CANVAS_COLOR, wCx - 0.55f, porchY + 1.24f, zMax + 1.15f, 0.06f, 0.04f, 0.62f, 6, 0.94f, 0.78f, 0.28f, CustomWorldMat.PALACE_GOLD)
                mb.addBeam(MatId.CANVAS_COLOR, wCx - 0.95f, porchY + 1.82f, zMax + 1.15f, wCx - 0.15f, porchY + 1.82f, zMax + 1.15f, 0.025f, 0.025f, 4, 0.94f, 0.78f, 0.28f, CustomWorldMat.PALACE_GOLD)
                mb.addCrate(wCx + 1.55f, porchY + 0.32f, zMax + 1.05f, 1.05f, 0.92f, 0.98f, 0.90f, 0.74f, 0.48f)
            }
        }
    }

    // =========================================================================
    // 4. TWIN RIVETED LATTICE STEAM-WINCH JIB CRANES, 10-SPOKE DRAYS & CARGO YARD
    // =========================================================================
    fun buildSteamCranesDraysAndCargoYard(mb: WorldLargeWarehouseBuilder.LargeWarehouseMeshBuilder) {
        // A. TWIN RIVETED CAST-IRON LATTICE STEAM-WINCH JIB CRANES (at x = ±9.8, z = 11.4 — clear of worker loops!)
        fun buildSteamLatticeCrane(cx: Float, cz: Float, yawRad: Float, hoistBarrel: Boolean) {
            val cy = mb.gy(cx, cz)
            mb.addShadowBlob(cx, cz, 2.35f, 2.35f)
            val dx = cos(yawRad); val dz = sin(yawRad)
            val rx = -dz; val rz = dx // perpendicular right vector

            // Octagonal dressed-ashlar masonry pedestal + molded limestone cap + iron slewing gear ring
            mb.addCylinder(MatId.STONE_LIGHT, cx, cy - 0.24f, cz, 1.48f, 1.38f, 1.08f, 8, 0.86f, 0.84f, 0.80f, CustomWorldMat.FORTRESS_ASHLAR)
            mb.addCylinder(MatId.STONE_LIGHT, cx, cy + 0.84f, cz, 1.50f, 1.46f, 0.18f, 8, 0.95f, 0.93f, 0.88f, CustomWorldMat.PALACE_LIMESTONE)
            mb.addCylinder(MatId.CANVAS_COLOR, cx, cy + 1.02f, cz, 1.24f, 1.24f, 0.18f, 12, 0.24f, 0.26f, 0.30f, CustomWorldMat.SMELTER_IRON)

            // Rotating Iron Turntable Platform & A-Frame Winch Gantry
            val deckY = cy + 1.20f
            mb.addCylinder(MatId.CANVAS_COLOR, cx, deckY, cz, 1.22f, 1.22f, 0.16f, 12, 0.20f, 0.22f, 0.26f, CustomWorldMat.SMELTER_IRON)
            // Twin heavy cast-iron A-frame cheeks + overhead gear axle
            val aFrameTopY = deckY + 3.25f
            for (s in floatArrayOf(-0.56f, 0.56f)) {
                val bx = cx + rx * s; val bz = cz + rz * s
                mb.addBeam(MatId.CANVAS_COLOR, bx + dx * 0.65f, deckY + 0.12f, bz + dz * 0.65f, bx, aFrameTopY, bz, 0.10f, 0.08f, 6, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON)
                mb.addBeam(MatId.CANVAS_COLOR, bx - dx * 0.85f, deckY + 0.12f, bz - dz * 0.85f, bx, aFrameTopY, bz, 0.10f, 0.08f, 6, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON)
            }
            mb.addBeam(MatId.CANVAS_COLOR, cx - rx * 0.66f, aFrameTopY, cz - rz * 0.66f, cx + rx * 0.66f, aFrameTopY, cz + rz * 0.66f, 0.09f, 0.09f, 6, 0.26f, 0.28f, 0.32f, CustomWorldMat.SMELTER_IRON, capEnds = true)

            // Counterweight Vertical Steam Winch Boiler (behind pivot along -dx, -dz) with Brass Bands & Stack!
            val boilX = cx - dx * 0.82f; val boilZ = cz - dz * 0.82f
            mb.addCylinder(MatId.CANVAS_COLOR, boilX, deckY + 0.14f, boilZ, 0.52f, 0.50f, 2.05f, 10, 0.20f, 0.22f, 0.26f, CustomWorldMat.SMELTER_IRON)
            mb.addCylinder(MatId.CANVAS_COLOR, boilX, deckY + 0.65f, boilZ, 0.54f, 0.54f, 0.08f, 10, 0.92f, 0.76f, 0.28f, CustomWorldMat.PALACE_GOLD, capTop = false)
            mb.addCylinder(MatId.CANVAS_COLOR, boilX, deckY + 1.55f, boilZ, 0.54f, 0.54f, 0.08f, 10, 0.92f, 0.76f, 0.28f, CustomWorldMat.PALACE_GOLD, capTop = false)
            mb.addSphere(MatId.CANVAS_COLOR, boilX, deckY + 2.18f, boilZ, 0.48f, 0.28f, 0.48f, 4, 8, 0.86f, 0.68f, 0.26f, CustomWorldMat.PALACE_GOLD)
            mb.addCylinder(MatId.CANVAS_COLOR, boilX, deckY + 2.38f, boilZ, 0.15f, 0.13f, 1.85f, 8, 0.18f, 0.20f, 0.24f, CustomWorldMat.SMELTER_IRON)
            // Horizontal winding cable drum & spoked cast-iron flywheel
            mb.addBeam(MatId.TIMBER_BARN, cx - rx * 0.48f, deckY + 1.15f, cz - rz * 0.48f, cx + rx * 0.48f, deckY + 1.15f, cz + rz * 0.48f, 0.28f, 0.28f, 8, 0.68f, 0.56f, 0.38f, capEnds = true)

            // TRUE OPEN-TRUSS TRIANGULATED STEEL LATTICE JIB BOOM!
            val reach = 5.45f
            val tipY = deckY + 6.85f
            val baseY = deckY + 0.45f
            val baseHalfSep = 0.44f
            val tipHalfSep = 0.18f
            val tipX = cx + dx * reach
            val tipZ = cz + dz * reach
            val baseX = cx + dx * 0.55f
            val baseZ = cz + dz * 0.55f
            // Twin converging main lattice side chords
            for (s in floatArrayOf(-1f, 1f)) {
                mb.addBeam(
                    MatId.CANVAS_COLOR,
                    baseX + rx * (s * baseHalfSep), baseY, baseZ + rz * (s * baseHalfSep),
                    tipX + rx * (s * tipHalfSep), tipY, tipZ + rz * (s * tipHalfSep),
                    0.085f, 0.068f, 6, 0.24f, 0.27f, 0.32f, CustomWorldMat.SMELTER_IRON
                )
            }
            // 6 bays of diagonal steel zigzag cross-bracing struts along the lattice jib!
            val bays = 6
            for (b in 0 until bays) {
                val t0 = b.toFloat() / bays
                val t1 = (b + 1f) / bays
                val xA = baseX + (tipX - baseX) * t0; val yA = baseY + (tipY - baseY) * t0; val zA = baseZ + (tipZ - baseZ) * t0
                val xB = baseX + (tipX - baseX) * t1; val yB = baseY + (tipY - baseY) * t1; val zB = baseZ + (tipZ - baseZ) * t1
                val sepA = baseHalfSep + (tipHalfSep - baseHalfSep) * t0
                val sepB = baseHalfSep + (tipHalfSep - baseHalfSep) * t1
                val sDiag = if (b % 2 == 0) 1f else -1f
                // Cross tie bar
                mb.addBeam(MatId.CANVAS_COLOR, xB - rx * sepB, yB, zB - rz * sepB, xB + rx * sepB, yB, zB + rz * sepB, 0.040f, 0.040f, 4, 0.24f, 0.27f, 0.32f, CustomWorldMat.SMELTER_IRON)
                // Zigzag diagonal web strut
                mb.addBeam(MatId.CANVAS_COLOR, xA - rx * (sDiag * sepA), yA, zA - rz * (sDiag * sepA), xB + rx * (sDiag * sepB), yB, zB + rz * (sDiag * sepB), 0.036f, 0.036f, 4, 0.26f, 0.29f, 0.34f, CustomWorldMat.SMELTER_IRON)
            }
            // Twin steel tension backstays from A-frame apex to jib tip + top grooved pulley sheave
            for (s in floatArrayOf(-1f, 1f)) {
                mb.addBeam(MatId.CANVAS_COLOR, cx + rx * (s * 0.45f), aFrameTopY, cz + rz * (s * 0.45f), tipX + rx * (s * tipHalfSep), tipY, tipZ + rz * (s * tipHalfSep), 0.034f, 0.034f, 4, 0.20f, 0.22f, 0.26f, CustomWorldMat.SMELTER_IRON)
            }
            mb.addSphere(MatId.CANVAS_COLOR, tipX, tipY, tipZ, 0.28f, 0.28f, 0.28f, 4, 7, 0.28f, 0.30f, 0.34f, CustomWorldMat.SMELTER_IRON)

            // Braided Hoist Cable + Forged Iron Spreader Hook Block + Suspended Cargo!
            val loadY = cy + 3.25f
            mb.addBeam(MatId.CANVAS_COLOR, tipX, tipY - 0.12f, tipZ, tipX, loadY + 1.38f, tipZ, 0.030f, 0.030f, 5, 0.24f, 0.24f, 0.26f, CustomWorldMat.SMELTER_IRON)
            // Hook pulley block
            mb.addBox(MatId.CANVAS_COLOR, tipX - 0.18f, loadY + 1.18f, tipZ - 0.12f, tipX + 0.18f, loadY + 1.48f, tipZ + 0.12f, 0.26f, 0.28f, 0.32f, 0.5f, CustomWorldMat.SMELTER_IRON)
            if (hoistBarrel) {
                // Dual rope sling cradling a horizontal coopered oak hogshead barrel
                mb.addBeam(MatId.TIMBER_DARK, tipX, loadY + 1.22f, tipZ, tipX - 0.42f, loadY + 0.55f, tipZ, 0.025f, 0.025f, 4, 0.76f, 0.66f, 0.48f)
                mb.addBeam(MatId.TIMBER_DARK, tipX, loadY + 1.22f, tipZ, tipX + 0.42f, loadY + 0.55f, tipZ, 0.025f, 0.025f, 4, 0.76f, 0.66f, 0.48f)
                mb.addBarrel(tipX, loadY + 0.05f, tipZ, 0.44f, 1.05f)
            } else {
                // 4-point sling hoisting a strapped imperial trade crate
                for (sx in floatArrayOf(-0.55f, 0.55f)) {
                    for (sz in floatArrayOf(-0.52f, 0.52f)) {
                        mb.addBeam(MatId.TIMBER_DARK, tipX, loadY + 1.22f, tipZ, tipX + sx, loadY + 1.05f, tipZ + sz, 0.022f, 0.022f, 4, 0.76f, 0.66f, 0.48f)
                    }
                }
                mb.addCrate(tipX, loadY, tipZ, 1.28f, 1.08f, 1.18f, 0.92f, 0.76f, 0.48f)
            }
        }
        buildSteamLatticeCrane(-9.8f, 11.4f, -0.78f, hoistBarrel = false)
        buildSteamLatticeCrane(9.8f, 11.4f, -2.36f, hoistBarrel = true)

        // B. TWO MUSEUM-GRADE 10-SPOKE 4-WHEELED FREIGHT DRAYS (West Covered & East Open Cargo)
        fun buildDetailedFreightDray(wx: Float, wz: Float, covered: Boolean) {
            val wy = mb.gy(wx, wz)
            mb.addShadowBlob(wx, wz, 2.55f, 2.15f)
            // 4 Large 10-spoke iron-rimmed wagon wheels + forged steel axles
            for (sx in floatArrayOf(wx - 1.14f, wx + 1.14f)) {
                mb.addSpokedWheel(sx, wy + 0.64f, wz - 1.28f, 0.64f, 0.14f, spokes = 8, axisAlongX = true)
                mb.addSpokedWheel(sx, wy + 0.52f, wz + 1.28f, 0.52f, 0.14f, spokes = 8, axisAlongX = true)
            }
            mb.addBeam(MatId.CANVAS_COLOR, wx - 1.22f, wy + 0.64f, wz - 1.28f, wx + 1.22f, wy + 0.64f, wz - 1.28f, 0.06f, 0.06f, 6, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON)
            mb.addBeam(MatId.CANVAS_COLOR, wx - 1.22f, wy + 0.52f, wz + 1.28f, wx + 1.22f, wy + 0.52f, wz + 1.28f, 0.06f, 0.06f, 6, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON)
            // Heavy timber bolster frame, plank cargo bed, side rails & raised driver's seat with brass side lamps!
            mb.addBox(MatId.TIMBER_DARK, wx - 1.06f, wy + 0.78f, wz - 2.18f, wx + 1.06f, wy + 1.06f, wz + 2.12f, 0.56f, 0.42f, 0.28f)
            mb.addBox(MatId.TIMBER_BARN, wx - 1.02f, wy + 1.06f, wz - 2.14f, wx + 1.02f, wy + 1.72f, wz + 1.28f, 0.80f, 0.64f, 0.44f)
            // Driver's bench & footboard at front (+Z) + twin glowing brass carriage lanterns
            mb.addBox(MatId.TIMBER_DARK, wx - 0.96f, wy + 1.06f, wz + 1.32f, wx + 0.96f, wy + 1.62f, wz + 1.88f, 0.46f, 0.32f, 0.20f)
            for (lx in floatArrayOf(wx - 1.02f, wx + 1.02f)) {
                mb.addCylinder(MatId.CANVAS_COLOR, lx, wy + 1.64f, wz + 1.78f, 0.09f, 0.12f, 0.28f, 6, 1.00f, 0.88f, 0.48f)
            }
            if (covered) {
                // Ribbed arched merchant canvas canopy (`MARKET_AWNING` with royal-blue/cream stripes!)
                val yBase = wy + 1.72f
                val yMid = wy + 2.48f
                val yTop = wy + 2.86f
                mb.addQuad(MatId.CANVAS_COLOR, wx - 1.06f, yBase, wz + 1.34f, wx - 1.06f, yBase, wz - 2.18f, wx - 0.68f, yMid, wz - 2.18f, wx - 0.68f, yMid, wz + 1.34f, 0f, 0f, 2f, 1f, 0.22f, 0.38f, 0.68f, CustomWorldMat.MARKET_AWNING)
                mb.addQuad(MatId.CANVAS_COLOR, wx + 1.06f, yBase, wz - 2.18f, wx + 1.06f, yBase, wz + 1.34f, wx + 0.68f, yMid, wz + 1.34f, wx + 0.68f, yMid, wz - 2.18f, 0f, 0f, 2f, 1f, 0.22f, 0.38f, 0.68f, CustomWorldMat.MARKET_AWNING)
                mb.addQuad(MatId.CANVAS_COLOR, wx - 0.68f, yMid, wz + 1.34f, wx - 0.68f, yMid, wz - 2.18f, wx, yTop, wz - 2.18f, wx, yTop, wz + 1.34f, 0f, 0f, 2f, 1f, 0.24f, 0.42f, 0.72f, CustomWorldMat.MARKET_AWNING)
                mb.addQuad(MatId.CANVAS_COLOR, wx + 0.68f, yMid, wz - 2.18f, wx + 0.68f, yMid, wz + 1.34f, wx, yTop, wz + 1.34f, wx, yTop, wz - 2.18f, 0f, 0f, 2f, 1f, 0.24f, 0.42f, 0.72f, CustomWorldMat.MARKET_AWNING)
                // Dark recessed canvas interior ends
                mb.addBox(MatId.CANVAS_COLOR, wx - 0.85f, yBase, wz + 1.24f, wx + 0.85f, yMid, wz + 1.32f, 0.16f, 0.14f, 0.14f)
            } else {
                // Open cargo dray brimming with oak hogsheads, strapped crates & burlap coffee sacks!
                mb.addBarrel(wx - 0.46f, wy + 1.10f, wz - 1.35f, 0.40f, 1.00f)
                mb.addBarrel(wx + 0.46f, wy + 1.10f, wz - 1.35f, 0.40f, 1.00f)
                mb.addCrate(wx, wy + 1.10f, wz + 0.05f, 1.42f, 1.08f, 1.18f, 0.90f, 0.74f, 0.48f)
                mb.addGrainSack(wx - 0.36f, wy + 2.18f, wz - 0.05f, 0.34f, 0.66f)
                mb.addGrainSack(wx + 0.34f, wy + 2.18f, wz + 0.12f, 0.34f, 0.66f)
            }
            // Twin wooden harness shafts extending forward (+Z)
            for (sx in floatArrayOf(wx - 0.56f, wx + 0.56f)) {
                mb.addBeam(MatId.TIMBER_DARK, sx, wy + 0.92f, wz + 2.08f, sx, wy + 0.86f, wz + 3.52f, 0.052f, 0.042f, 5, 0.54f, 0.40f, 0.26f)
            }
        }
        buildDetailedFreightDray(-15.6f, 12.2f, covered = true)
        buildDetailedFreightDray(15.6f, 12.2f, covered = false)

        // C. CENTRAL-SOUTH TIERED IMPERIAL CARGO PYRAMIDS, BULLION INGOTS & PLATFORM WEIGHBRIDGE (z = 14.4)
        val pyY = mb.gy(0f, 14.4f)
        // Raised timber dunnage skids keeping cargo off the cobblestones!
        mb.addBox(MatId.TIMBER_DARK, -4.15f, pyY + 0.02f, 13.45f, 4.15f, pyY + 0.16f, 15.35f, 0.44f, 0.30f, 0.18f)
        for (xi in -2..2) {
            mb.addCrate(xi * 1.52f, pyY + 0.16f, 14.4f, 1.38f, 1.18f, 1.34f)
        }
        for (xi in -1..1) {
            mb.addCrate(xi * 1.48f, pyY + 1.36f, 14.4f, 1.34f, 1.12f, 1.28f, 0.90f, 0.74f, 0.48f)
        }
        mb.addCrate(0f, pyY + 2.50f, 14.4f, 1.24f, 1.00f, 1.18f, 0.94f, 0.78f, 0.50f)

        // Flanking West Barrel Rack & Coffee Sacks (-5.6, 14.5)
        val brY = mb.gy(-5.6f, 14.5f)
        for (bi in 0..2) {
            mb.addBarrel(-6.45f + bi * 0.90f, brY + 0.05f, 14.5f, 0.41f, 1.04f)
        }
        mb.addGrainSack(-6.1f, brY + 0.05f, 15.6f)
        mb.addGrainSack(-5.2f, brY + 0.05f, 15.65f)

        // Flanking East Yard Platform Weighbridge Scale + Stacked Bronze/Copper Ingots (+5.6, 14.5)!
        val wbY = mb.gy(5.6f, 14.5f)
        mb.addBox(MatId.CANVAS_COLOR, 4.35f, wbY + 0.04f, 13.55f, 6.85f, wbY + 0.22f, 15.45f, 0.24f, 0.26f, 0.30f, 0.5f, CustomWorldMat.SMELTER_IRON)
        // Cast-iron weighbridge lever pillar & gilded brass balance arm
        mb.addBox(MatId.CANVAS_COLOR, 6.65f, wbY + 0.22f, 14.25f, 7.05f, wbY + 2.15f, 14.75f, 0.22f, 0.24f, 0.28f, 0.5f, CustomWorldMat.SMELTER_IRON)
        mb.addBeam(MatId.CANVAS_COLOR, 6.25f, wbY + 1.98f, 14.50f, 7.45f, wbY + 1.98f, 14.50f, 0.04f, 0.04f, 4, 0.94f, 0.78f, 0.28f, CustomWorldMat.PALACE_GOLD)
        // Stacked glistening copper/brass trade ingots resting on the weighbridge platform!
        for (row in 0..2) {
            for (col in 0..2) {
                mb.addBox(
                    MatId.CANVAS_COLOR,
                    4.75f + col * 0.52f, wbY + 0.22f + row * 0.22f, 13.95f,
                    5.18f + col * 0.52f, wbY + 0.42f + row * 0.22f, 14.95f,
                    0.90f, 0.66f, 0.28f, 0.6f, CustomWorldMat.PALACE_GOLD
                )
            }
        }
    }

    // =========================================================================
    // 5. MONUMENTAL BRICK & WROUGHT-IRON WALLS, GRAND GATEHOUSES, LAMPS & OAKS
    // =========================================================================
    fun buildImperialWallsGatehousesAndTrees(mb: WorldLargeWarehouseBuilder.LargeWarehouseMeshBuilder) {
        val px = 22.0f
        val pz = 18.0f

        // Monumental Imperial Brick & Wrought-Iron Picket Perimeter Wall Helper
        fun imperialFenceRun(x0: Float, z0: Float, x1: Float, z1: Float, bays: Int) {
            val isHoriz = abs(x1 - x0) > abs(z1 - z0)
            for (i in 0..bays) {
                val t = i.toFloat() / bays
                val cx = x0 + (x1 - x0) * t; val cz = z0 + (z1 - z0) * t
                val cy = mb.gy(cx, cz)
                // Rusticated ashlar base, Flemish brick pier, molded limestone cap & sphere finial
                mb.addBox(MatId.STONE_LIGHT, cx - 0.54f, cy - 0.24f, cz - 0.54f, cx + 0.54f, cy + 0.52f, cz + 0.54f, 0.88f, 0.86f, 0.82f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
                mb.addBox(MatId.WALL_BRICK, cx - 0.46f, cy + 0.52f, cz - 0.46f, cx + 0.46f, cy + 2.55f, cz + 0.46f, 0.94f, 0.84f, 0.78f, 0.45f, CustomWorldMat.MARKET_BRICK)
                mb.addBox(MatId.STONE_LIGHT, cx - 0.58f, cy + 2.55f, cz - 0.58f, cx + 0.58f, cy + 2.84f, cz + 0.58f, 0.96f, 0.94f, 0.88f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
                mb.addCylinder(MatId.STONE_LIGHT, cx, cy + 2.84f, cz, 0.28f, 0.06f, 0.38f, 6, 0.95f, 0.93f, 0.87f, CustomWorldMat.PALACE_LIMESTONE)
                if (i < bays) {
                    val nx = x0 + (x1 - x0) * ((i + 1f) / bays); val nz = z0 + (z1 - z0) * ((i + 1f) / bays)
                    val my = mb.gy((cx + nx) * 0.5f, (cz + nz) * 0.5f)
                    val xa = minOf(cx, nx); val xb = maxOf(cx, nx)
                    val za = minOf(cz, nz); val zb = maxOf(cz, nz)
                    // Ashlar plinth + brick dwarf wall + limestone coping + wrought-iron spear-tip picket fence!
                    mb.addBox(MatId.STONE_LIGHT, xa - 0.24f, my - 0.20f, za - 0.24f, xb + 0.24f, my + 0.42f, zb + 0.24f, 0.86f, 0.84f, 0.80f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
                    mb.addBox(MatId.WALL_BRICK, xa - 0.20f, my + 0.42f, za - 0.20f, xb + 0.20f, my + 1.28f, zb + 0.20f, 0.92f, 0.82f, 0.76f, 0.45f, CustomWorldMat.MARKET_BRICK)
                    mb.addBox(MatId.STONE_LIGHT, xa - 0.26f, my + 1.28f, za - 0.26f, xb + 0.26f, my + 1.44f, zb + 0.26f, 0.95f, 0.93f, 0.87f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
                    // Upper & lower horizontal wrought-iron fence rails
                    mb.addBeam(MatId.CANVAS_COLOR, cx, my + 1.62f, cz, nx, my + 1.62f, nz, 0.036f, 0.036f, 4, 0.20f, 0.22f, 0.26f, CustomWorldMat.SMELTER_IRON)
                    mb.addBeam(MatId.CANVAS_COLOR, cx, my + 2.38f, cz, nx, my + 2.38f, nz, 0.036f, 0.036f, 4, 0.20f, 0.22f, 0.26f, CustomWorldMat.SMELTER_IRON)
                    // Vertical iron spear-tip pickets (6 per bay, lean 4-sided shaft + gilded spearhead)
                    val pickets = 6
                    for (p in 1 until pickets) {
                        val pt = p.toFloat() / pickets
                        val pxp = cx + (nx - cx) * pt; val pzp = cz + (nz - cz) * pt
                        val py = mb.gy(pxp, pzp)
                        mb.addCylinder(MatId.CANVAS_COLOR, pxp, py + 1.42f, pzp, 0.028f, 0.024f, 1.12f, 4, 0.20f, 0.22f, 0.26f, CustomWorldMat.SMELTER_IRON, capTop = false)
                        mb.addCylinder(MatId.CANVAS_COLOR, pxp, py + 2.52f, pzp, 0.048f, 0.004f, 0.16f, 4, 0.90f, 0.74f, 0.26f, CustomWorldMat.PALACE_GOLD, capTop = false)
                    }
                }
            }
            // Suppress unused warning on isHoriz if needed
            if (isHoriz && bays < 0) return
        }

        imperialFenceRun(-px, -pz, -4.2f, -pz, 3)   // North-West
        imperialFenceRun(4.2f, -pz, px, -pz, 3)     // North-East
        imperialFenceRun(px, -pz, px, pz, 5)        // East
        imperialFenceRun(-px, pz, px, pz, 6)        // South
        imperialFenceRun(-px, -pz, -px, -4.0f, 2)   // West-North
        imperialFenceRun(-px, 4.2f, -px, pz, 2)     // West-South

        // GRAND WEST IMPERIAL TRIUMPHAL ARCHWAY GATEHOUSE (x = -22.0, z = 0.1, span -4.0..+4.2)
        val wgy = mb.gy(-px, 0.1f)
        val gCz = 0.1f
        for (gz in floatArrayOf(-4.0f, 4.2f)) {
            // Rusticated brick-and-quoin gatehouse towers with verdigris copper pyramidal caps & lanterns!
            mb.addBox(MatId.STONE_LIGHT, -px - 1.15f, wgy - 0.30f, gz - 1.15f, -px + 1.15f, wgy + 0.95f, gz + 1.15f, 0.90f, 0.88f, 0.83f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
            mb.addBox(MatId.WALL_BRICK, -px - 1.02f, wgy + 0.95f, gz - 1.02f, -px + 1.02f, wgy + 5.35f, gz + 1.02f, 0.95f, 0.85f, 0.79f, 0.42f, CustomWorldMat.MARKET_BRICK)
            mb.addCornerQuoins(-px - 1.02f, gz + 1.02f, wgy + 0.95f, wgy + 5.35f, 1f, -1f, 0.80f)
            mb.addCornerQuoins(-px + 1.02f, gz + 1.02f, wgy + 0.95f, wgy + 5.35f, -1f, -1f, 0.80f)
            mb.addCornerQuoins(-px - 1.02f, gz - 1.02f, wgy + 0.95f, wgy + 5.35f, 1f, 1f, 0.80f)
            mb.addCornerQuoins(-px + 1.02f, gz - 1.02f, wgy + 0.95f, wgy + 5.35f, -1f, 1f, 0.80f)
            mb.addBox(MatId.STONE_LIGHT, -px - 1.22f, wgy + 5.32f, gz - 1.22f, -px + 1.22f, wgy + 5.68f, gz + 1.22f, 0.97f, 0.95f, 0.90f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            mb.addHippedRoof(MatId.ROOF_COPPER, -px - 1.18f, -px + 1.18f, gz - 1.18f, gz + 1.18f, wgy + 5.66f, wgy + 7.15f, 1.10f, 1.10f, 0.34f, 0.64f, 0.56f)
            mb.addSphere(MatId.CANVAS_COLOR, -px, wgy + 7.30f, gz, 0.22f, 0.24f, 0.22f, 4, 7, 0.96f, 0.80f, 0.30f, CustomWorldMat.PALACE_GOLD)
            // Glowing wrought-iron bracket lantern on the outward (-X) face of each gatehouse tower
            mb.addBeam(MatId.CANVAS_COLOR, -px - 1.02f, wgy + 3.65f, gz, -px - 1.72f, wgy + 3.85f, gz, 0.04f, 0.04f, 4, 0.20f, 0.22f, 0.26f, CustomWorldMat.SMELTER_IRON)
            mb.addCylinder(MatId.CANVAS_COLOR, -px - 1.65f, wgy + 3.30f, gz, 0.16f, 0.22f, 0.44f, 6, 1.00f, 0.90f, 0.52f)
        }
        // True 12-voussoir semicircular triumphal archway spanning the West Logistics Entrance!
        mb.addRadialArchX(-px, wgy + 2.65f, gCz, innerR = 3.05f, outerR = 3.72f, depth = 1.48f, segs = 12)
        mb.addBox(MatId.STONE_LIGHT, -px - 0.82f, wgy + 5.45f, gCz - 3.35f, -px + 0.82f, wgy + 6.45f, gCz + 3.35f, 0.96f, 0.94f, 0.88f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        mb.addBox(MatId.CANVAS_COLOR, -px - 0.92f, wgy + 5.65f, gCz - 2.15f, -px + 0.92f, wgy + 6.24f, gCz + 2.15f, 0.94f, 0.78f, 0.28f, 0.5f, CustomWorldMat.PALACE_GOLD)
        // Swung-open wrought-iron double gates folded cleanly inward (+X)
        for (gs in floatArrayOf(-1f, 1f)) {
            val gateZ = gCz + gs * 3.02f
            mb.addBox(MatId.CANVAS_COLOR, -px + 0.15f, wgy + 0.35f, gateZ - 0.06f, -px + 2.75f, wgy + 0.48f, gateZ + 0.06f, 0.20f, 0.22f, 0.26f, 0.5f, CustomWorldMat.SMELTER_IRON)
            mb.addBox(MatId.CANVAS_COLOR, -px + 0.15f, wgy + 2.55f, gateZ - 0.06f, -px + 2.75f, wgy + 2.68f, gateZ + 0.06f, 0.20f, 0.22f, 0.26f, 0.5f, CustomWorldMat.SMELTER_IRON)
            for (k in 1..6) {
                val bx = -px + 0.15f + k * 0.40f
                mb.addCylinder(MatId.CANVAS_COLOR, bx, wgy + 0.35f, gateZ, 0.028f, 0.024f, 2.48f, 4, 0.20f, 0.22f, 0.26f, CustomWorldMat.SMELTER_IRON)
            }
        }

        // NORTH HIGHWAY LOGISTICS GATEHOUSE (x = 0, z = -18.0, span -4.2..+4.2)
        val ngy = mb.gy(0f, -pz)
        for (gx in floatArrayOf(-4.2f, 4.2f)) {
            mb.addBox(MatId.STONE_LIGHT, gx - 0.96f, ngy - 0.28f, -pz - 0.96f, gx + 0.96f, ngy + 0.85f, -pz + 0.96f, 0.90f, 0.88f, 0.83f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
            mb.addBox(MatId.WALL_BRICK, gx - 0.86f, ngy + 0.85f, -pz - 0.86f, gx + 0.86f, ngy + 4.75f, -pz + 0.86f, 0.95f, 0.85f, 0.79f, 0.42f, CustomWorldMat.MARKET_BRICK)
            mb.addBox(MatId.STONE_LIGHT, gx - 1.02f, ngy + 4.72f, -pz - 1.02f, gx + 1.02f, ngy + 5.05f, -pz + 1.02f, 0.97f, 0.95f, 0.90f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            mb.addCylinder(MatId.CANVAS_COLOR, gx, ngy + 5.05f, -pz, 0.20f, 0.28f, 0.58f, 6, 1.00f, 0.90f, 0.54f)
            mb.addCylinder(MatId.ROOF_COPPER, gx, ngy + 5.62f, -pz, 0.34f, 0.04f, 0.28f, 6, 0.34f, 0.64f, 0.56f)
        }
        // Overhead wrought-iron arched scroll sign spanning the North Gate + gilded central emblem
        mb.addRadialArchZ(0f, ngy + 3.25f, -pz, innerR = 3.25f, outerR = 3.55f, depth = 0.22f, segs = 10, mat = MatId.CANVAS_COLOR, custom = CustomWorldMat.SMELTER_IRON, r = 0.22f, g = 0.24f, b = 0.28f)
        mb.addSphere(MatId.CANVAS_COLOR, 0f, ngy + 6.72f, -pz, 0.42f, 0.42f, 0.16f, 5, 8, 0.96f, 0.80f, 0.30f, CustomWorldMat.PALACE_GOLD)

        // 6 VICTORIAN WROUGHT-IRON COURTYARD GAS-LAMP STANDARDS
        mb.addGasLamp(-10.8f, 2.2f)
        mb.addGasLamp(10.8f, 2.2f)
        mb.addGasLamp(-10.8f, 8.2f)
        mb.addGasLamp(10.8f, 8.2f)
        mb.addGasLamp(-7.8f, 16.4f)
        mb.addGasLamp(7.8f, 16.4f)

        // 4 LUSH SCULPTED ORNAMENTAL COURTYARD OAKS IN OCTAGONAL LIMESTONE TREE-WELLS (corners!)
        fun buildLimestonePlanterOak(tx: Float, tz: Float, scale: Float, seed: Int) {
            val ty = mb.gy(tx, tz)
            mb.addShadowBlob(tx, tz, 2.45f * scale, 2.45f * scale)
            // Octagonal dressed limestone planter ring + rich dark soil bed (PIG_MUD_GROUND, zero DIRT_ROAD!)
            mb.addCylinder(MatId.STONE_LIGHT, tx, ty - 0.08f, tz, 1.18f * scale, 1.15f * scale, 0.56f, 8, 0.94f, 0.92f, 0.86f, CustomWorldMat.PALACE_LIMESTONE)
            mb.addCylinder(MatId.DIRT_ROAD, tx, ty + 0.40f, tz, 0.96f * scale, 0.94f * scale, 0.18f, 8, 0.48f, 0.38f, 0.28f, CustomWorldMat.PIG_MUD_GROUND)
            // Tapered furrowed oak trunk & forked main limbs
            mb.addCylinder(MatId.TREE_BARK, tx, ty + 0.48f, tz, 0.34f * scale, 0.22f * scale, 2.65f * scale, 8, 0.72f, 0.60f, 0.48f, capTop = false)
            for (b in 0 until 3) {
                val ba = seed * 0.7f + b * (TWO_PI / 3f)
                val bx = tx + cos(ba) * 1.05f * scale
                val bz = tz + sin(ba) * 1.05f * scale
                mb.addBeam(MatId.TREE_BARK, tx, ty + 2.45f * scale, tz, bx, ty + 3.65f * scale, bz, 0.14f * scale, 0.07f * scale, 5, 0.70f, 0.58f, 0.46f)
            }
            // Layered multi-cluster sunlit emerald/olive foliage crown!
            val crownY = ty + 4.15f * scale
            mb.addSphere(MatId.TREE_LEAVES, tx, crownY + 0.35f * scale, tz, 1.92f * scale, 1.48f * scale, 1.88f * scale, 5, 10, 0.58f, 0.82f, 0.42f)
            for (c in 0 until 4) {
                val ca = seed * 1.1f + c * (TWO_PI / 4f)
                val cx = tx + cos(ca) * 1.15f * scale
                val cz = tz + sin(ca) * 1.15f * scale
                val sh = if (c % 2 == 0) 1.06f else 0.92f
                mb.addSphere(MatId.TREE_LEAVES, cx, crownY - 0.18f * scale, cz, 1.28f * scale, 1.05f * scale, 1.26f * scale, 4, 8, 0.54f * sh, 0.78f * sh, 0.40f * sh)
            }
        }
        buildLimestonePlanterOak(-19.2f, -14.8f, 1.05f, 1)
        buildLimestonePlanterOak(19.2f, -14.8f, 1.00f, 2)
        buildLimestonePlanterOak(-19.4f, 15.2f, 0.98f, 3)
        buildLimestonePlanterOak(19.4f, 15.2f, 1.04f, 4)
    }
}
