package com.example.anno3d

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * Ultra-precision hydraulic & woodland detail module for the Anno 1800 Water-Powered Sawmill ("아노 제재소"):
 * - Clean, opaque dark aquatic slate riverbed strictly above terrain + subdivided real animated freshwater
 *   surface (eliminating all terrain/map bleed-through in the millrace canal & timber log pond)
 * - Ashlar masonry canal walls, stone intake & outfall arched culverts, geared sluice-gate tower,
 *   elevated timber-trestle aqueduct pouring water directly onto the spinning 20-bucket oak waterwheel
 * - Multi-ribbon waterfall cascade & whitewater splash plumes, arched timber footbridge, pike-pole pier,
 *   floating debarked pine logs & living alpha-cutout woodland oaks/yews + felled timber stumps
 */
internal object WorldSawmillDetails {

    private const val TWO_PI = (PI * 2.0).toFloat()

    /**
     * Builds the Ashlar-Dressed Stone Millrace Flume, Timber-Soaking Log Pond, Twin Arched Culverts,
     * Elevated Timber-Trestle Aqueduct with Geared Sluice Gate, Waterfall Cascade, Arched Footbridge,
     * Pike-Pole Pier & Floating Pine Logs.
     */
    fun buildMillraceAndLogPond(m: WorldSawmillYardBuilder.SawmillMeshBuilder) {
        // Sample the highest terrain elevation across the entire millrace & log-pond footprint so our
        // opaque dark aquatic masonry riverbed sits strictly ABOVE the ground — ZERO map/terrain bleed-through!
        var pondMaxGy = Float.NEGATIVE_INFINITY
        var pondMinGy = Float.POSITIVE_INFINITY
        for (ix in 0..6) {
            val sx = 8.2f + ix * (10.0f / 6f)
            for (iz in 0..10) {
                val sz = -15.8f + iz * (15.0f / 10f)
                val g = m.gy(sx, sz)
                if (g > pondMaxGy) pondMaxGy = g
                if (g < pondMinGy) pondMinGy = g
            }
        }
        val floorTopY = pondMaxGy + 0.16f
        val wy = floorTopY + 0.44f
        val yWallBot = pondMinGy - 0.36f

        // 1. OPAQUE DARK AQUATIC SLATE/STONE RIVERBED BASIN FLOOR (strictly above terrain so NO map image shows!)
        m.addBox(
            MatId.STONE_LIGHT,
            8.52f, yWallBot, -15.48f,
            17.72f, floorTopY, -1.08f,
            0.30f, 0.48f, 0.54f,
            0.42f, CustomWorldMat.FORTRESS_PLINTH
        )
        // Deeper blue-teal submerged water-bed center channel slab directly beneath the flume & log pond
        m.addBox(
            MatId.STONE_LIGHT,
            8.88f, floorTopY - 0.02f, -15.20f,
            17.36f, floorTopY + 0.045f, -1.42f,
            0.22f, 0.42f, 0.50f,
            0.38f, CustomWorldMat.FORTRESS_PLINTH
        )
        // Terrain-hugging 5x8 opaque dark aquatic riverbed membrane guaranteeing 0% map/terrain poke-through
        m.addTerrainPatch(
            MatId.STONE_LIGHT, CustomWorldMat.FORTRESS_PLINTH,
            8.76f, -15.24f, 17.46f, -1.34f,
            5, 8, 0.14f, 0.35f, 0.20f, 0.40f, 0.48f
        )
        // Smooth dark wet submerged river cobbles nestled along the pond floor & edges for natural aquatic depth
        val cobbles = arrayOf(
            floatArrayOf(11.6f, -14.1f, 0.42f, 0.14f, 0.34f),
            floatArrayOf(13.8f, -13.6f, 0.36f, 0.12f, 0.30f),
            floatArrayOf(16.4f, -12.4f, 0.44f, 0.15f, 0.36f),
            floatArrayOf(12.2f, -10.8f, 0.38f, 0.12f, 0.32f),
            floatArrayOf(15.2f, -9.2f, 0.46f, 0.14f, 0.38f),
            floatArrayOf(16.7f, -7.2f, 0.40f, 0.13f, 0.34f),
            floatArrayOf(12.4f, -5.8f, 0.42f, 0.13f, 0.32f),
            floatArrayOf(14.8f, -3.6f, 0.48f, 0.15f, 0.36f),
            floatArrayOf(16.5f, -2.5f, 0.38f, 0.12f, 0.30f),
            floatArrayOf(11.8f, -2.1f, 0.36f, 0.12f, 0.32f)
        )
        for ((idx, cb) in cobbles.withIndex()) {
            val shade = 0.24f + (idx % 3) * 0.04f
            m.addSphere(MatId.STONE_LIGHT, cb[0], floorTopY + 0.03f, cb[1], cb[2], cb[3], cb[4], 3, 6, shade, shade + 0.14f, shade + 0.18f, CustomWorldMat.FORTRESS_PLINTH)
        }

        // 2. Heavy Ashlar Canal Retaining Walls, Damp Mossy Waterline Course, Beveled Limestone Coping & Iron Cramps!
        fun cappedStoneWall(x0: Float, z0: Float, x1: Float, z1: Float, topY: Float) {
            // Submerged/damp mossy lower masonry course
            m.addBox(MatId.STONE_LIGHT, x0, yWallBot, z0, x1, wy + 0.06f, z1, 0.56f, 0.62f, 0.54f, 0.48f, CustomWorldMat.FORTRESS_ASHLAR)
            // Upper sunlit dressed ashlar masonry course
            m.addBox(MatId.STONE_LIGHT, x0, wy + 0.06f, z0, x1, topY - 0.10f, z1, 0.80f, 0.78f, 0.72f, 0.48f, CustomWorldMat.FORTRESS_ASHLAR)
            // Overhanging beveled pale-limestone coping slabs
            m.addBox(MatId.STONE_LIGHT, x0 - 0.07f, topY - 0.10f, z0 - 0.07f, x1 + 0.07f, topY + 0.05f, z1 + 0.07f, 0.88f, 0.86f, 0.80f, 0.52f, CustomWorldMat.PALACE_LIMESTONE)
        }
        cappedStoneWall(8.38f, -15.65f, 8.88f, -0.95f, wy + 0.48f)   // West wheel-pit wall
        cappedStoneWall(10.60f, -15.65f, 11.16f, -10.85f, wy + 0.38f) // North flume divider pier
        cappedStoneWall(10.60f, -4.35f, 11.16f, -0.95f, wy + 0.38f)  // South flume divider pier
        cappedStoneWall(10.78f, -15.65f, 17.90f, -15.08f, wy + 0.36f) // North log-pond wall
        cappedStoneWall(17.36f, -15.65f, 17.92f, -0.95f, wy + 0.36f) // East log-pond wall
        cappedStoneWall(8.38f, -1.48f, 17.92f, -0.92f, wy + 0.36f)   // South log-pond wall
        // Outer dressed stone buttresses + wrought-iron corner masonry cramps
        for (bz in floatArrayOf(-13.4f, -10.0f, -6.6f, -3.2f)) {
            m.addBox(MatId.STONE_LIGHT, 17.88f, yWallBot, bz - 0.36f, 18.34f, wy + 0.24f, bz + 0.36f, 0.78f, 0.76f, 0.70f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
            m.addBox(MatId.STONE_LIGHT, 17.86f, wy + 0.24f, bz - 0.40f, 18.38f, wy + 0.34f, bz + 0.40f, 0.88f, 0.86f, 0.80f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
        }
        for (cxC in floatArrayOf(8.62f, 17.64f)) {
            for (czC in floatArrayOf(-15.36f, -1.20f)) {
                m.addBox(MatId.CANVAS_COLOR, cxC - 0.14f, wy + 0.38f, czC - 0.14f, cxC + 0.14f, wy + 0.43f, czC + 0.14f, 0.26f, 0.28f, 0.32f, 0.8f, CustomWorldMat.SMELTER_IRON)
            }
        }

        // 3. Twin Stone Arched Culvert Portals (North Intake Arch w/ Iron Trash-Rack + South Outfall Arch!)
        fun buildCulvertArch(cz: Float, isNorth: Boolean) {
            val zOff = if (isNorth) -0.18f else 0.18f
            val archTop = wy + 1.32f
            m.addBox(MatId.STONE_LIGHT, 8.36f, yWallBot, cz - 0.34f, 9.02f, archTop, cz + 0.34f, 0.80f, 0.78f, 0.72f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
            m.addBox(MatId.STONE_LIGHT, 10.46f, yWallBot, cz - 0.34f, 11.18f, archTop, cz + 0.34f, 0.80f, 0.78f, 0.72f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
            m.addBox(MatId.STONE_LIGHT, 8.32f, archTop - 0.28f, cz - 0.38f, 11.22f, archTop + 0.14f, cz + 0.38f, 0.88f, 0.86f, 0.80f, 0.52f, CustomWorldMat.PALACE_LIMESTONE)
            // Carved stone keystone at center of culvert lintel
            m.addBox(MatId.STONE_LIGHT, 9.52f, archTop - 0.34f, cz - 0.44f, 9.96f, archTop + 0.22f, cz + 0.44f, 0.92f, 0.90f, 0.84f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
            // Dark recessed culvert throat interior
            m.addBox(MatId.STONE_LIGHT, 9.02f, floorTopY, cz + zOff - 0.14f, 10.46f, archTop - 0.28f, cz + zOff + 0.14f, 0.14f, 0.20f, 0.24f, 0.5f, CustomWorldMat.FORTRESS_PLINTH)
            // Forged iron vertical trash-rack grate bars across the water culvert opening
            for (bi in 0..4) {
                val bx = 9.18f + bi * 0.28f
                m.addCylinder(MatId.CANVAS_COLOR, bx, floorTopY, cz, 0.026f, 0.026f, archTop - 0.28f - floorTopY, 5, 0.24f, 0.27f, 0.32f, CustomWorldMat.SMELTER_IRON)
            }
        }
        buildCulvertArch(-15.35f, isNorth = true)
        buildCulvertArch(-1.20f, isNorth = false)

        // 4. REAL ANIMATED SHIMMERING FRESHWATER SURFACE (subdivided 5x8 grid, deep freshwater UV -> ZERO map image!)
        m.addWaterRect(
            8.84f, -15.16f, 17.42f, -1.42f, wy,
            depth = 0.90f, flow = 0.48f, subX = 5, subZ = 8
        )

        // 5. Elevated Timber-Trestle Millrace Aqueduct Flume pouring water directly onto the 20-bucket Waterwheel!
        // Aligned to WHEEL_HUB_Y_OFFSET = 2.88f (rOut = 2.82m -> wheel upper-north scoops at y ≈ wy + 3.15f, z ≈ -10.22f!)
        val chuteY = wy + 2.70f
        for (tz in floatArrayOf(-14.7f, -13.1f, -11.5f, -10.45f)) {
            for (tx in floatArrayOf(9.02f, 10.18f)) {
                // Stone underwater footing pad + heavy chamfered oak trestle post
                m.addBox(MatId.STONE_LIGHT, tx - 0.16f, floorTopY, tz - 0.16f, tx + 0.16f, wy + 0.18f, tz + 0.16f, 0.72f, 0.70f, 0.64f, 0.55f, CustomWorldMat.FORTRESS_ASHLAR)
                m.addCylinder(MatId.TIMBER_DARK, tx, wy + 0.14f, tz, 0.115f, 0.10f, chuteY - wy - 0.08f, 7, 0.74f, 0.62f, 0.48f)
            }
            // Cross cap-beam + X-braced timber trestle sway struts!
            m.addBeam(MatId.TIMBER_DARK, 8.90f, chuteY - 0.04f, tz, 10.30f, chuteY - 0.04f, tz, 0.105f, 0.105f, 5, 0.76f, 0.64f, 0.50f)
            m.addBeam(MatId.TIMBER_DARK, 9.04f, wy + 0.36f, tz, 10.16f, chuteY - 0.14f, tz, 0.062f, 0.062f, 4, 0.72f, 0.60f, 0.46f)
            m.addBeam(MatId.TIMBER_DARK, 10.16f, wy + 0.36f, tz, 9.04f, chuteY - 0.14f, tz, 0.062f, 0.062f, 4, 0.72f, 0.60f, 0.46f)
        }
        // Longitudinal stringers bracing the trestle bays
        for (tx in floatArrayOf(9.02f, 10.18f)) {
            m.addBeam(MatId.TIMBER_DARK, tx, wy + 1.45f, -14.7f, tx, wy + 1.45f, -10.45f, 0.075f, 0.075f, 5, 0.72f, 0.60f, 0.46f)
        }
        // Plank-sided wooden aqueduct trough with dark wet liner + wrought-iron tie-yokes + projecting spout lip!
        m.addBox(MatId.TIMBER_DARK, 9.00f, chuteY, -15.55f, 10.20f, chuteY + 0.14f, -10.18f, 0.76f, 0.64f, 0.48f)
        m.addBox(MatId.STONE_LIGHT, 9.14f, chuteY + 0.14f, -15.48f, 10.06f, chuteY + 0.22f, -10.20f, 0.22f, 0.42f, 0.50f, 0.5f, CustomWorldMat.FORTRESS_PLINTH)
        m.addBox(MatId.TIMBER_DARK, 9.00f, chuteY + 0.12f, -15.55f, 9.16f, chuteY + 0.68f, -10.18f, 0.80f, 0.68f, 0.52f)
        m.addBox(MatId.TIMBER_DARK, 10.04f, chuteY + 0.12f, -15.55f, 10.20f, chuteY + 0.68f, -10.18f, 0.80f, 0.68f, 0.52f)
        // Rear aqueduct headwall box sealing North intake
        m.addBox(MatId.TIMBER_DARK, 9.00f, chuteY + 0.12f, -15.62f, 10.20f, chuteY + 0.72f, -15.44f, 0.74f, 0.62f, 0.48f)
        for (sz in floatArrayOf(-14.7f, -13.1f, -11.5f, -10.45f)) {
            m.addBox(MatId.CANVAS_COLOR, 8.96f, chuteY - 0.04f, sz - 0.055f, 10.24f, chuteY + 0.72f, sz + 0.055f, 0.24f, 0.26f, 0.30f, 1f, CustomWorldMat.SMELTER_IRON)
        }

        // Adjustable Geared Sluice Gate Tower with Forged Iron Rack-and-Pinion Handwheel & Operator Catwalk!
        val sgZ = -11.5f
        for (sx in floatArrayOf(9.06f, 10.14f)) {
            m.addBox(MatId.TIMBER_DARK, sx - 0.085f, chuteY, sgZ - 0.085f, sx + 0.085f, chuteY + 1.82f, sgZ + 0.085f, 0.72f, 0.60f, 0.46f)
        }
        m.addBox(MatId.TIMBER_DARK, 8.94f, chuteY + 1.66f, sgZ - 0.10f, 10.26f, chuteY + 1.86f, sgZ + 0.10f, 0.74f, 0.62f, 0.48f)
        m.addBox(MatId.TIMBER_BARN, 9.16f, chuteY + 0.24f, sgZ - 0.045f, 10.04f, chuteY + 1.12f, sgZ + 0.045f, 0.84f, 0.70f, 0.52f)
        // Iron toothed lifting rack + pinion gear shaft + spoked cast-iron operator wheel
        m.addCylinder(MatId.CANVAS_COLOR, 9.60f, chuteY + 1.08f, sgZ, 0.046f, 0.046f, 0.98f, 6, 0.30f, 0.34f, 0.40f, CustomWorldMat.SMELTER_IRON)
        m.addBeam(MatId.CANVAS_COLOR, 9.48f, chuteY + 1.56f, sgZ, 10.38f, chuteY + 1.56f, sgZ, 0.036f, 0.036f, 6, 0.28f, 0.31f, 0.36f, CustomWorldMat.SMELTER_IRON)
        m.addSpokedWheel(10.36f, chuteY + 1.56f, sgZ, 0.36f, 0.055f, 6, withCogTeeth = true)
        // Small wooden sluice-operator walkway platform & handrail on East side of chute
        m.addBox(MatId.TIMBER_BARN, 10.20f, chuteY + 0.10f, sgZ - 0.75f, 10.88f, chuteY + 0.22f, sgZ + 0.75f, 0.86f, 0.74f, 0.56f)
        m.addBeam(MatId.TIMBER_DARK, 10.82f, chuteY + 0.22f, sgZ - 0.72f, 10.82f, chuteY + 1.12f, sgZ - 0.72f, 0.042f, 0.042f, 5, 0.74f, 0.62f, 0.48f)
        m.addBeam(MatId.TIMBER_DARK, 10.82f, chuteY + 0.22f, sgZ + 0.72f, 10.82f, chuteY + 1.12f, sgZ + 0.72f, 0.042f, 0.042f, 5, 0.74f, 0.62f, 0.48f)
        m.addBeam(MatId.TIMBER_DARK, 10.82f, chuteY + 1.08f, sgZ - 0.72f, 10.82f, chuteY + 1.08f, sgZ + 0.72f, 0.040f, 0.040f, 5, 0.74f, 0.62f, 0.48f)

        // Flowing real animated freshwater inside the elevated aqueduct trough!
        m.addWaterRect(
            9.16f, -15.44f, 10.04f, -10.20f, chuteY + 0.54f,
            depth = 0.82f, flow = 0.76f, subX = 2, subZ = 5
        )
        // Curved multi-segment translucent aqua-and-foam waterfall stream pouring directly onto the wheel buckets!
        val wfSegs = 6
        for (i in 0 until wfSegs) {
            val t0 = i.toFloat() / wfSegs
            val t1 = (i + 1).toFloat() / wfSegs
            val yA = (chuteY + 0.52f) - t0 * t0 * (chuteY + 0.50f - wy)
            val yB = (chuteY + 0.52f) - t1 * t1 * (chuteY + 0.50f - wy)
            val zA = -10.20f + t0 * 0.68f
            val zB = -10.20f + t1 * 0.68f
            // Rich translucent aqua water core ribbon
            m.addGradientQuad(
                MatId.CANVAS_COLOR,
                9.22f, yB, zB, 9.98f, yB, zB, 9.98f, yA, zA, 9.22f, yA, zA,
                0.76f, 0.94f, 0.98f, 0.46f, 0.82f, 0.90f
            )
            // Sparkling white aerated foam streak down the front crest
            m.addGradientQuad(
                MatId.CANVAS_COLOR,
                9.36f, yB, zB + 0.08f, 9.84f, yB, zB + 0.08f, 9.84f, yA, zA + 0.08f, 9.36f, yA, zA + 0.08f,
                0.96f, 0.99f, 1.00f, 0.86f, 0.96f, 1.00f
            )
        }
        // Churning whitewater splash plumes & foam rings beneath the spinning waterwheel buckets!
        for ((idx, fz) in floatArrayOf(-9.65f, -8.55f, -7.25f, -6.10f, -5.20f).withIndex()) {
            val rxF = 0.58f - idx * 0.04f
            m.addSphere(MatId.CANVAS_COLOR, 9.58f, wy + 0.03f, fz, rxF, 0.13f, 0.46f, 3, 8, 0.95f, 0.99f, 1.00f)
        }

        // 6. Cambered Arched Timber Footbridge spanning the south tailrace flume (x: 8.35..11.25, z: -2.95..-1.75)!
        val brZ0 = -2.92f; val brZ1 = -1.78f
        for (seg in 0 until 6) {
            val t0 = seg / 6f; val t1 = (seg + 1) / 6f
            val bx0 = 8.38f + t0 * 2.84f; val bx1 = 8.38f + t1 * 2.84f
            val by0 = wy + 0.50f + sin(t0 * PI.toFloat()) * 0.36f
            val by1 = wy + 0.50f + sin(t1 * PI.toFloat()) * 0.36f
            // Thick oak deck plank + supporting curved side stringers
            m.addQuad(MatId.TIMBER_BARN, bx0, by0, brZ1, bx1, by1, brZ1, bx1, by1, brZ0, bx0, by0, brZ0, 0f, 0f, 1f, 1f, 0.88f, 0.76f, 0.58f)
            for (rz in floatArrayOf(brZ0 + 0.05f, brZ1 - 0.05f)) {
                m.addBeam(MatId.TIMBER_DARK, bx0, by0 - 0.07f, rz, bx1, by1 - 0.07f, rz, 0.065f, 0.065f, 5, 0.70f, 0.58f, 0.44f)
                m.addBeam(MatId.TIMBER_DARK, bx0, by0 + 0.82f, rz, bx1, by1 + 0.82f, rz, 0.044f, 0.044f, 5, 0.74f, 0.62f, 0.48f)
                m.addBeam(MatId.TIMBER_BARN, bx0, by0 + 0.42f, rz, bx1, by1 + 0.42f, rz, 0.030f, 0.030f, 4, 0.82f, 0.70f, 0.54f)
                if (seg % 2 == 0) {
                    m.addCylinder(MatId.TIMBER_DARK, bx0, by0, rz, 0.048f, 0.044f, 0.86f, 6, 0.74f, 0.62f, 0.48f)
                }
            }
        }
        // Bridge end newel posts on east side
        for (rz in floatArrayOf(brZ0 + 0.05f, brZ1 - 0.05f)) {
            m.addCylinder(MatId.TIMBER_DARK, 11.22f, wy + 0.50f, rz, 0.058f, 0.054f, 0.96f, 6, 0.72f, 0.60f, 0.46f)
        }

        // 7. Wooden Log-Pond Pike-Pole Pier, Mooring Bollards, Coiled Rope & 3 Leaning Log-Driving Pike Poles!
        m.addBox(MatId.TIMBER_BARN, 11.30f, wy + 0.28f, -1.66f, 17.34f, wy + 0.42f, -0.62f, 0.88f, 0.76f, 0.58f)
        for (px in floatArrayOf(11.62f, 13.44f, 15.26f, 17.08f)) {
            m.addCylinder(MatId.TIMBER_DARK, px, floorTopY, -1.56f, 0.115f, 0.105f, wy - floorTopY + 1.02f, 7, 0.72f, 0.60f, 0.46f)
            m.addCylinder(MatId.CANVAS_COLOR, px, wy + 0.86f, -1.56f, 0.12f, 0.12f, 0.09f, 7, 0.26f, 0.28f, 0.32f, CustomWorldMat.SMELTER_IRON)
        }
        // Coiled hemp mooring rope beside bollard + warm pier lantern
        m.addCylinder(MatId.CANVAS_COLOR, 13.88f, wy + 0.42f, -1.16f, 0.28f, 0.24f, 0.16f, 9, 0.80f, 0.70f, 0.48f)
        m.addLantern(17.08f, wy + 1.04f, -1.56f, 0.86f)
        // 3 Long Iron-Hooked Log-Driving Pike Poles resting in a rack along the pier!
        for (pi in 0..2) {
            val px = 14.35f + pi * 0.48f
            m.addBeam(MatId.TIMBER_BARN, px, wy + 0.44f, -0.82f, px + 0.16f, wy + 2.38f, -1.48f, 0.026f, 0.022f, 5, 0.88f, 0.76f, 0.56f, capEnds = true)
            m.addCylinder(MatId.CANVAS_COLOR, px + 0.16f, wy + 2.32f, -1.48f, 0.032f, 0.012f, 0.26f, 5, 0.74f, 0.78f, 0.84f, CustomWorldMat.SMELTER_IRON)
        }
        // Timber guide-boom floating across the flume opening with iron link chains!
        m.addBeam(MatId.TREE_BARK, 11.10f, wy + 0.05f, -10.4f, 11.20f, wy + 0.05f, -4.8f, 0.18f, 0.18f, 8, 0.76f, 0.64f, 0.48f, capEnds = true)

        // 8. 7 Varied Floating Debarked Pine Logs soaking in the Crystal Freshwater Log Pond!
        val floatLogs = arrayOf(
            floatArrayOf(12.2f, -13.9f, 16.5f, -13.1f, 0.26f),
            floatArrayOf(12.6f, -12.0f, 16.6f, -11.3f, 0.24f),
            floatArrayOf(12.0f, -10.1f, 16.4f, -9.4f, 0.28f),
            floatArrayOf(12.7f, -8.2f, 16.7f, -7.6f, 0.25f),
            floatArrayOf(12.1f, -6.3f, 16.3f, -5.7f, 0.27f),
            floatArrayOf(12.5f, -4.5f, 16.6f, -3.9f, 0.24f),
            floatArrayOf(11.9f, -2.7f, 15.9f, -2.4f, 0.25f)
        )
        for ((idx, fl) in floatLogs.withIndex()) {
            val tone = 0.74f + (idx % 3) * 0.06f
            m.addBeam(MatId.TREE_BARK, fl[0], wy + 0.05f, fl[1], fl[2], wy + 0.05f, fl[3], fl[4], fl[4] * 0.92f, 8, tone, tone * 0.82f, tone * 0.64f, capEnds = true)
        }
    }

    /**
     * Adds 5 Living Alpha-Cutout Woodland Oaks & Alpine Yews plus freshly felled timber stumps
     * framing the Sawmill perimeter (strictly clear of all gates, pond, crane, drying shed & hauler lanes!).
     */
    fun buildPerimeterTimberGroveAndDecor(m: WorldSawmillYardBuilder.SawmillMeshBuilder) {
        // 3 Sunlit Living Broadleaf Oaks anchoring the NW, SW & SE corners inside the timber fence
        m.addLivingOakTree(-18.6f, -13.6f, scale = 1.06f, seed = 2)
        m.addLivingOakTree(-18.6f, 13.8f, scale = 1.02f, seed = 5)
        m.addLivingOakTree(18.6f, 13.8f, scale = 0.98f, seed = 8)
        // 2 Tall Woodland Conifer Yews framing the NE log-pond corner & West logging yard
        m.addLivingYewTree(19.2f, -13.8f, height = 6.8f, seed = 3)
        m.addLivingYewTree(-18.8f, -1.6f, height = 6.2f, seed = 6)

        // Freshly Felled Timber Stumps with bright heartwood cut faces & scattered firewood wedges!
        val stumps = arrayOf(
            floatArrayOf(-17.2f, -9.8f, 0.42f, 0.56f),
            floatArrayOf(-17.4f, 6.4f, 0.38f, 0.48f),
            floatArrayOf(-11.2f, -14.2f, 0.44f, 0.52f),
            floatArrayOf(2.8f, -14.4f, 0.36f, 0.44f)
        )
        for ((idx, st) in stumps.withIndex()) {
            val sy = m.gy(st[0], st[1])
            m.addCylinder(
                MatId.TREE_BARK, st[0], sy - 0.06f, st[1], st[2] * 1.15f, st[2], st[3], 9,
                0.74f, 0.62f, 0.48f, capR = 0.96f, capG = 0.85f, capB = 0.60f
            )
            // Bright heartwood inner ring disk
            m.addCylinder(
                MatId.TIMBER_BARN, st[0], sy + st[3] - 0.05f, st[1], st[2] * 0.72f, st[2] * 0.72f, 0.02f, 8,
                0.92f, 0.78f, 0.52f
            )
            // Scattered split wedge & golden woodchips around stump base
            val ang = idx * 1.35f + 0.5f
            m.addBeam(
                MatId.TIMBER_BARN,
                st[0] + cos(ang) * 0.52f, sy + 0.09f, st[1] + sin(ang) * 0.52f,
                st[0] + cos(ang) * 0.98f, sy + 0.09f, st[1] + sin(ang) * 0.98f,
                0.08f, 0.075f, 5, 0.96f, 0.84f, 0.58f, capEnds = true
            )
        }

        // Stacked Cordwood Firewood Rick along the North fence behind the Sawyer Office (x: -7.8..-3.0, z: -15.2)
        val fwX0 = -7.6f; val fwX1 = -3.2f; val fwZ = -15.1f
        val fwY = m.gy(-5.4f, fwZ) + 0.04f
        for (px in floatArrayOf(fwX0 - 0.12f, fwX1 + 0.12f)) {
            m.addCylinder(MatId.TIMBER_DARK, px, fwY - 0.04f, fwZ - 0.28f, 0.07f, 0.065f, 1.35f, 6, 0.72f, 0.60f, 0.46f)
            m.addCylinder(MatId.TIMBER_DARK, px, fwY - 0.04f, fwZ + 0.28f, 0.07f, 0.065f, 1.35f, 6, 0.72f, 0.60f, 0.46f)
        }
        for (row in 0 until 4) {
            val ly = fwY + 0.12f + row * 0.22f
            for (c in 0 until 9) {
                val cx = fwX0 + 0.24f + c * 0.48f
                val shade = 0.86f + ((row + c) % 3) * 0.05f
                m.addBeam(MatId.TREE_BARK, cx, ly, fwZ - 0.34f, cx, ly, fwZ + 0.34f, 0.11f, 0.105f, 6, shade, shade * 0.84f, shade * 0.64f, capEnds = true)
            }
        }
        // Slanted bark-plank cap sheltering the firewood rick
        m.addQuad(MatId.TIMBER_DARK, fwX0 - 0.22f, fwY + 1.06f, fwZ + 0.48f, fwX1 + 0.22f, fwY + 1.06f, fwZ + 0.48f, fwX1 + 0.22f, fwY + 1.22f, fwZ - 0.48f, fwX0 - 0.22f, fwY + 1.22f, fwZ - 0.48f, 0f, 0f, 3f, 1f, 0.74f, 0.62f, 0.48f)

        // Sawyer's Foot-Treadle Wet Grindstone & Saw-Filing Bench at (-4.8, 5.6) — safely clear of Hauler Loop A!
        val gx = -4.8f; val gz = 5.6f
        val gy = m.gy(gx, gz) + 0.05f
        m.addShadowBlob(gx, gz, 1.15f, 0.95f)
        // Heavy oak grindstone frame + water-drip trough + spinning sandstone grinding wheel!
        for (sx in floatArrayOf(-0.42f, 0.42f)) {
            for (sz in floatArrayOf(-0.34f, 0.34f)) {
                m.addBeam(MatId.TIMBER_DARK, gx + sx, gy, gz + sz, gx + sx * 0.85f, gy + 0.78f, gz + sz * 0.82f, 0.048f, 0.044f, 5, 0.74f, 0.62f, 0.48f)
            }
        }
        m.addBox(MatId.TIMBER_DARK, gx - 0.46f, gy + 0.56f, gz - 0.34f, gx + 0.46f, gy + 0.82f, gz + 0.34f, 0.74f, 0.62f, 0.48f)
        // Thick dressed sandstone grinding wheel mounted on iron crank axle
        m.addBeam(MatId.STONE_LIGHT, gx - 0.09f, gy + 0.98f, gz, gx + 0.09f, gy + 0.98f, gz, 0.42f, 0.42f, 12, 0.82f, 0.79f, 0.72f, CustomWorldMat.FORTRESS_ASHLAR, capEnds = true)
        m.addBeam(MatId.CANVAS_COLOR, gx - 0.58f, gy + 0.98f, gz, gx + 0.58f, gy + 0.98f, gz, 0.030f, 0.030f, 6, 0.28f, 0.31f, 0.36f, CustomWorldMat.SMELTER_IRON)
        // Hanging wooden water drip-can over the grindstone + oak pine-tar barrel beside it!
        m.addCylinder(MatId.TIMBER_BARN, gx + 0.98f, gy, gz - 0.12f, 0.28f, 0.26f, 0.76f, 10, 0.76f, 0.60f, 0.42f)
        for (hy in floatArrayOf(0.16f, 0.60f)) {
            m.addCylinder(MatId.CANVAS_COLOR, gx + 0.98f, gy + hy, gz - 0.12f, 0.288f, 0.288f, 0.055f, 10, 0.24f, 0.26f, 0.30f, CustomWorldMat.SMELTER_IRON, capTop = false)
        }
    }

    /**
     * Sculpted 3D Wrought-Iron Guild Sign featuring a gleaming serrated Steel Circular Sawblade
     * & Crossed Felling Axes suspended from a scrolled iron bracket!
     */
    fun addCircularSawGuildSign(
        m: WorldSawmillYardBuilder.SawmillMeshBuilder,
        anchorX: Float, anchorY: Float, anchorZ: Float,
        extendDirZ: Float = 1f
    ) {
        val signZ = anchorZ + extendDirZ * 1.15f
        // Horizontal scrolled iron wall arm + diagonal support brace + hanging rings
        m.addBeam(MatId.CANVAS_COLOR, anchorX, anchorY + 0.48f, anchorZ, anchorX, anchorY + 0.48f, signZ + extendDirZ * 0.48f, 0.038f, 0.034f, 6, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON, capEnds = true)
        m.addBeam(MatId.CANVAS_COLOR, anchorX, anchorY - 0.28f, anchorZ, anchorX, anchorY + 0.48f, anchorZ + extendDirZ * 0.85f, 0.030f, 0.028f, 5, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON)
        for (hz in floatArrayOf(signZ - 0.32f, signZ + 0.32f)) {
            m.addCylinder(MatId.CANVAS_COLOR, anchorX, anchorY + 0.22f, hz, 0.022f, 0.022f, 0.26f, 5, 0.24f, 0.27f, 0.32f, CustomWorldMat.SMELTER_IRON)
        }
        // Gleaming serrated 3D Steel Circular Sawblade medallion with brass hub arbor!
        val bladeY = anchorY - 0.12f
        val rDisc = 0.46f
        val teeth = 14
        for (i in 0 until teeth) {
            val a0 = i.toFloat() / teeth * TWO_PI
            val a1 = (i + 1).toFloat() / teeth * TWO_PI
            val am = (a0 + a1) * 0.5f
            val y0 = bladeY + sin(a0) * rDisc; val z0 = signZ + cos(a0) * rDisc
            val y1 = bladeY + sin(a1) * rDisc; val z1 = signZ + cos(a1) * rDisc
            val yt = bladeY + sin(am) * (rDisc + 0.10f); val zt = signZ + cos(am) * (rDisc + 0.10f)
            for (sx in floatArrayOf(-0.024f, 0.024f)) {
                m.addTri(MatId.CANVAS_COLOR, anchorX + sx, bladeY, signZ, anchorX + sx, y0, z0, anchorX + sx, y1, z1, 0.5f, 0.5f, 1f, 0f, 1f, 1f, 0.84f, 0.88f, 0.94f, CustomWorldMat.SMELTER_IRON)
                m.addTri(MatId.CANVAS_COLOR, anchorX + sx, bladeY, signZ, anchorX + sx, y1, z1, anchorX + sx, y0, z0, 0.5f, 0.5f, 1f, 1f, 1f, 0f, 0.78f, 0.82f, 0.88f, CustomWorldMat.SMELTER_IRON)
                // Serrated saw tooth triangle
                m.addTri(MatId.CANVAS_COLOR, anchorX + sx, y0, z0, anchorX + sx, yt, zt, anchorX + sx, y1, z1, 0f, 0f, 0.5f, 1f, 1f, 0f, 0.90f, 0.93f, 0.98f, CustomWorldMat.SMELTER_IRON)
                m.addTri(MatId.CANVAS_COLOR, anchorX + sx, y1, z1, anchorX + sx, yt, zt, anchorX + sx, y0, z0, 1f, 0f, 0.5f, 1f, 0f, 0f, 0.82f, 0.86f, 0.92f, CustomWorldMat.SMELTER_IRON)
            }
        }
        // Gilded brass center arbor boss + twin crossed oak axe handles behind the sawblade!
        m.addBeam(MatId.CANVAS_COLOR, anchorX - 0.06f, bladeY, signZ, anchorX + 0.06f, bladeY, signZ, 0.11f, 0.11f, 8, 0.94f, 0.78f, 0.30f, CustomWorldMat.PALACE_GOLD, capEnds = true)
        m.addBeam(MatId.TIMBER_BARN, anchorX, bladeY - 0.56f, signZ - 0.42f, anchorX, bladeY + 0.56f, signZ + 0.42f, 0.036f, 0.036f, 5, 0.84f, 0.66f, 0.44f, capEnds = true)
        m.addBeam(MatId.TIMBER_BARN, anchorX, bladeY - 0.56f, signZ + 0.42f, anchorX, bladeY + 0.56f, signZ - 0.42f, 0.036f, 0.036f, 5, 0.84f, 0.66f, 0.44f, capEnds = true)
    }
}
