package com.example.anno3d

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Courtyard Facilities & Archaeological Field-Training Props for the Royal Archaeologist Academy
 * ("아노 고고학자 양성소"):
 *  1. East Open-Sided Timber Fossil & Relic Restoration Pavilion (cataloging tables, ammonite
 *     fossil slabs, terracotta amphorae jars, rolled survey maps, brass lamps)
 *  2. SW Sunken Practical Excavation Training Pit ("야외 발굴 실습장") with timber shoring,
 *     white linen archaeological survey grid, half-uncovered dinosaur ribcage & broken classical
 *     marble column drum, wooden A-frame tripod hoist, soil sifting sieve & khaki field tent
 *  3. SE Surveying & Restoration Yard with Brass Theodolite on tripod, Practice Miniature Ruined
 *     Stone Archway, Live-Water Specimen Washing Basin (`addWaterQuad`), and 4-Wheeled Expedition
 *     Supply Wagon loaded with relic crates & rolled canvas tents.
 */
internal object WorldArchaeologyAcademyDetails {

    private const val TWO_PI = (PI * 2.0).toFloat()

    // =========================================================================
    // 1. EAST OPEN-SIDED TIMBER FOSSIL & RELIC RESTORATION PAVILION
    // =========================================================================
    fun buildRestorationPavilion(m: ArsenalMeshBuilder) {
        val x0 = 6.8f; val x1 = 16.4f
        val z0 = -11.8f; val z1 = -2.4f
        val cx = (x0 + x1) * 0.5f // 11.6f
        val cz = (z0 + z1) * 0.5f // -7.1f
        val w = x1 - x0           // 9.6f
        val d = z1 - z0           // 9.4f
        val y0 = m.gy(cx, cz)

        m.addShadowQuad(cx + 0.3f, cz + 0.4f, w * 0.56f, d * 0.56f, 0.46f)
        // Raised Flagstone Work Floor
        m.addBox(MatId.STONE_LIGHT, cx, y0 - 0.12f, cz, w + 0.4f, 0.32f, d + 0.4f, 0.90f, 0.85f, 0.74f, 0.48f, CustomWorldMat.FORTRESS_ASHLAR)

        // 8 Sturdy Timber Posts supporting an open-sided pitched terracotta shed roof
        val postXs = floatArrayOf(x0 + 0.4f, cx, x1 - 0.4f)
        val postZs = floatArrayOf(z0 + 0.4f, z1 - 0.4f)
        val eaveY = y0 + 3.65f
        for (px in postXs) {
            for (pz in postZs) {
                m.addBox(MatId.STONE_LIGHT, px, y0 + 0.18f, pz, 0.46f, 0.38f, 0.46f, 0.92f, 0.87f, 0.77f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
                m.addBox(MatId.TIMBER_DARK, px, y0 + 0.54f, pz, 0.28f, 3.12f, 0.28f, 0.44f, 0.29f, 0.18f, 0.7f)
            }
        }
        // Timber tie beams & pitched terracotta roof
        m.addBox(MatId.TIMBER_DARK, cx, eaveY, z0 + 0.4f, w, 0.26f, 0.28f, 0.42f, 0.27f, 0.16f, 0.7f)
        m.addBox(MatId.TIMBER_DARK, cx, eaveY, z1 - 0.4f, w, 0.26f, 0.28f, 0.42f, 0.27f, 0.16f, 0.7f)
        m.addTaperedBox(
            MatId.ROOF_TERRACOTTA, cx, eaveY + 0.24f, cz,
            w + 0.95f, d + 0.95f, w * 0.65f, 0.36f, 2.35f,
            0.84f, 0.46f, 0.28f, 0.44f
        )

        // Two Long Oak Artifact Cataloging & Fossil Cleaning Tables inside the open pavilion
        for (tz in floatArrayOf(cz - 1.95f, cz + 1.65f)) {
            val ty = m.gy(cx, tz) + 0.20f
            m.addBox(MatId.TIMBER_BARN, cx, ty + 0.86f, tz, 6.8f, 0.14f, 1.48f, 0.66f, 0.46f, 0.26f, 0.7f)
            for (lx in floatArrayOf(cx - 2.95f, cx, cx + 2.95f)) {
                for (lz in floatArrayOf(tz - 0.56f, tz + 0.56f)) {
                    m.addBox(MatId.TIMBER_DARK, lx, ty, lz, 0.12f, 0.86f, 0.12f, 0.44f, 0.29f, 0.17f, 0.7f)
                }
            }
        }
        // Props on North Table: Spiral Ammonite Fossil Slab, Rolled Survey Map & Brass Reading Lamp
        val ntY = m.gy(cx, cz - 1.95f) + 1.20f
        m.addBox(MatId.STONE_LIGHT, cx - 1.8f, ntY, cz - 1.95f, 1.35f, 0.18f, 0.95f, 0.78f, 0.74f, 0.64f, 0.6f)
        m.addCylinder(MatId.STONE_LIGHT, cx - 1.8f, ntY + 0.16f, cz - 1.95f, 0.36f, 0.32f, 0.16f, 10, 0.94f, 0.88f, 0.72f)
        m.addBox(MatId.CANVAS_COLOR, cx + 0.2f, ntY, cz - 1.95f, 1.65f, 0.04f, 1.05f, 0.95f, 0.90f, 0.76f, 0.8f)
        m.addCylinder(MatId.CANVAS_COLOR, cx + 2.2f, ntY, cz - 1.95f, 0.14f, 0.08f, 0.44f, 8, 0.94f, 0.78f, 0.26f, CustomWorldMat.PALACE_GOLD)
        // Props on South Table: 4 Restored Terracotta Amphorae & Miniature Classical Stone Bust
        val stY = m.gy(cx, cz + 1.65f) + 1.20f
        for (ai in 0 until 4) {
            val ax = cx - 2.2f + ai * 1.15f
            m.addSphere(MatId.ROOF_TERRACOTTA, ax, stY + 0.28f, cz + 1.65f, 0.20f, 0.30f, 0.20f, 4, 8, 0.84f, 0.48f, 0.30f)
            m.addCylinder(MatId.ROOF_TERRACOTTA, ax, stY + 0.50f, cz + 1.65f, 0.10f, 0.13f, 0.22f, 8, 0.82f, 0.45f, 0.28f)
        }
        // Restored White Marble Statue Bust on wooden plinth
        m.addBox(MatId.TIMBER_DARK, cx + 2.3f, stY, cz + 1.65f, 0.56f, 0.30f, 0.56f, 0.42f, 0.28f, 0.17f, 0.7f)
        m.addSphere(MatId.STONE_LIGHT, cx + 2.3f, stY + 0.54f, cz + 1.65f, 0.22f, 0.28f, 0.20f, 5, 8, 0.97f, 0.95f, 0.90f, CustomWorldMat.PALACE_LIMESTONE)
    }

    // =========================================================================
    // 2. SW PRACTICAL EXCAVATION TRAINING PIT ("야외 발굴 실습장") & FIELD TENT
    // =========================================================================
    fun buildPracticeExcavationPitAndTent(m: ArsenalMeshBuilder) {
        val pitCx = -9.6f; val pitCz = 8.0f
        val pitW = 8.8f; val pitD = 6.8f
        val y0 = m.gy(pitCx, pitCz)

        // Stratified Ochre-Sandstone & Earth Excavation Floor inside the training pit
        m.addTerrainPavingQuad(
            MatId.DIRT_ROAD, pitCx - pitW * 0.5f, pitCz - pitD * 0.5f, pitCx + pitW * 0.5f, pitCz + pitD * 0.5f,
            yOffset = 0.085f, uvScale = 0.32f,
            r = 0.78f, g = 0.58f, b = 0.38f,
            custom = CustomWorldMat.NONE, subX = 4, subZ = 4
        )
        // Timber Shoring Retaining Frame bordering the training pit
        val hx = pitW * 0.5f; val hz = pitD * 0.5f
        m.addBox(MatId.TIMBER_BARN, pitCx, y0 + 0.06f, pitCz - hz, pitW + 0.36f, 0.36f, 0.28f, 0.62f, 0.44f, 0.26f, 0.7f)
        m.addBox(MatId.TIMBER_BARN, pitCx, y0 + 0.06f, pitCz + hz, pitW + 0.36f, 0.36f, 0.28f, 0.62f, 0.44f, 0.26f, 0.7f)
        m.addBox(MatId.TIMBER_BARN, pitCx - hx, y0 + 0.06f, pitCz, 0.28f, 0.36f, pitD, 0.62f, 0.44f, 0.26f, 0.7f)
        m.addBox(MatId.TIMBER_BARN, pitCx + hx, y0 + 0.06f, pitCz, 0.28f, 0.36f, pitD, 0.62f, 0.44f, 0.26f, 0.7f)

        // Archaeological White-Linen Survey String Grid (3x2 grid stakes!)
        val gridXs = floatArrayOf(pitCx - hx, pitCx - hx * 0.33f, pitCx + hx * 0.33f, pitCx + hx)
        val gridZs = floatArrayOf(pitCz - hz, pitCz, pitCz + hz)
        for (gx in gridXs) {
            for (gz in gridZs) {
                val gyS = m.gy(gx, gz)
                m.addCylinder(MatId.TIMBER_DARK, gx, gyS + 0.10f, gz, 0.06f, 0.05f, 0.78f, 5, 0.48f, 0.32f, 0.18f)
            }
        }
        for (gz in gridZs) {
            val gyL = m.gy(pitCx, gz) + 0.72f
            m.addBeam(MatId.CANVAS_COLOR, pitCx - hx, gyL, gz, pitCx + hx, gyL, gz, 0.022f, 0.022f, 4, 0.96f, 0.94f, 0.86f)
        }
        for (gx in gridXs) {
            val gyL = m.gy(gx, pitCz) + 0.72f
            m.addBeam(MatId.CANVAS_COLOR, gx, gyL, pitCz - hz, gx, gyL, pitCz + hz, 0.022f, 0.022f, 4, 0.96f, 0.94f, 0.86f)
        }

        // Half-Uncovered Practice Prehistoric Dinosaur Ribcage & Spine inside the Pit!
        val boneY = y0 + 0.26f
        for (vi in 0 until 7) {
            val vx = pitCx - 2.6f + vi * 0.72f
            val vz = pitCz - 0.65f + sin(vi * 0.55f) * 0.35f
            m.addSphere(MatId.STONE_LIGHT, vx, boneY + 0.18f, vz, 0.24f, 0.22f, 0.22f, 4, 7, 0.96f, 0.93f, 0.84f)
            if (vi in 1..5) {
                for (side in floatArrayOf(-1f, 1f)) {
                    m.addBeam(MatId.STONE_LIGHT, vx, boneY + 0.18f, vz, vx, boneY + 0.92f, vz + side * 0.82f, 0.085f, 0.055f, 5, 0.96f, 0.93f, 0.84f)
                    m.addBeam(MatId.STONE_LIGHT, vx, boneY + 0.92f, vz + side * 0.82f, vx, boneY + 0.45f, vz + side * 1.28f, 0.055f, 0.032f, 5, 0.94f, 0.90f, 0.80f)
                }
            }
        }
        // Half-Buried Practice Classical Marble Column Drum & Spiral Ammonite Slab inside the Pit
        m.addRotatedBox(MatId.STONE_LIGHT, pitCx + 2.2f, boneY + 0.14f, pitCz + 1.35f, 1.45f, 0.78f, 0.78f, 0.38f, 0.92f, 0.89f, 0.82f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
        m.addCylinder(MatId.STONE_LIGHT, pitCx - 2.4f, boneY + 0.08f, pitCz + 1.65f, 0.58f, 0.52f, 0.24f, 10, 0.86f, 0.78f, 0.62f)

        // Wooden A-Frame Tripod Hoist straddling the pit + hanging specimen basket
        val hoX = pitCx + 1.4f; val hoZ = pitCz - 0.8f
        val hoTopY = y0 + 4.35f
        for (leg in arrayOf(floatArrayOf(-1.6f, -1.2f), floatArrayOf(1.6f, -1.2f), floatArrayOf(0f, 1.7f))) {
            m.addBeam(MatId.TIMBER_BARN, hoX + leg[0], y0 + 0.10f, hoZ + leg[1], hoX, hoTopY, hoZ, 0.11f, 0.085f, 5, 0.58f, 0.40f, 0.22f)
        }
        m.addBeam(MatId.TIMBER_DARK, hoX, hoTopY, hoZ, hoX, y0 + 1.55f, hoZ, 0.032f, 0.032f, 4, 0.78f, 0.70f, 0.52f)
        m.addBox(MatId.TIMBER_BARN, hoX, y0 + 1.15f, hoZ, 0.88f, 0.42f, 0.72f, 0.72f, 0.52f, 0.30f, 0.7f)

        // Khaki Canvas Field Expedition Tent directly west of the dig pit!
        val tentX = -16.6f; val tentZ = 7.4f
        val ty = m.gy(tentX, tentZ)
        m.addShadowQuad(tentX + 0.2f, tentZ + 0.2f, 2.4f, 2.8f, 0.42f)
        m.addBox(MatId.CANVAS_COLOR, tentX, ty, tentZ, 3.3f, 1.75f, 4.4f, 0.86f, 0.78f, 0.58f, 0.7f)
        m.addTaperedBox(MatId.CANVAS_COLOR, tentX, ty + 1.75f, tentZ, 3.65f, 4.65f, 0.22f, 4.65f, 1.45f, 0.90f, 0.82f, 0.64f, 0.7f)
        // Dark shaded tent entrance flap
        m.addBox(MatId.TIMBER_DARK, tentX + 1.66f, ty, tentZ, 0.08f, 1.55f, 1.35f, 0.22f, 0.16f, 0.11f, 0.8f)
    }

    // =========================================================================
    // 3. SE SURVEYING YARD, WASHING BASIN (LIVE WATER) & EXPEDITION SUPPLY WAGON
    // =========================================================================
    fun buildSurveyingYardBasinAndWagon(m: ArsenalMeshBuilder) {
        // 1. Stone Specimen Washing Basin with Live Shimmering Water (`addWaterQuad`)!
        val bx = 9.8f; val bz = 6.4f
        val by = m.gy(bx, bz)
        m.addBox(MatId.STONE_LIGHT, bx, by - 0.10f, bz - 1.55f, 4.2f, 0.78f, 0.42f, 0.92f, 0.87f, 0.76f, 0.52f, CustomWorldMat.FORTRESS_ASHLAR)
        m.addBox(MatId.STONE_LIGHT, bx, by - 0.10f, bz + 1.55f, 4.2f, 0.78f, 0.42f, 0.92f, 0.87f, 0.76f, 0.52f, CustomWorldMat.FORTRESS_ASHLAR)
        m.addBox(MatId.STONE_LIGHT, bx - 1.90f, by - 0.10f, bz, 0.42f, 0.78f, 2.75f, 0.92f, 0.87f, 0.76f, 0.52f, CustomWorldMat.FORTRESS_ASHLAR)
        m.addBox(MatId.STONE_LIGHT, bx + 1.90f, by - 0.10f, bz, 0.42f, 0.78f, 2.75f, 0.92f, 0.87f, 0.76f, 0.52f, CustomWorldMat.FORTRESS_ASHLAR)
        m.addBox(MatId.STONE_LIGHT, bx, by + 0.02f, bz, 3.45f, 0.16f, 2.65f, 0.30f, 0.38f, 0.36f, 0.6f)
        m.addWaterQuad(bx, by + 0.56f, bz, 1.72f, 1.35f)

        // 2. Practice Ruined Classical Archway Model for Restoration Drills (SE corner)
        val ax = 12.6f; val az = 11.4f
        val ay = m.gy(ax, az)
        m.addShadowQuad(ax, az, 2.8f, 1.4f, 0.42f)
        for (sx in floatArrayOf(-1.65f, 1.65f)) {
            m.addBox(MatId.STONE_LIGHT, ax + sx, ay, az, 0.82f, 2.75f, 0.88f, 0.94f, 0.89f, 0.78f, 0.52f, CustomWorldMat.PALACE_LIMESTONE)
        }
        val segs = 7
        for (i in 0 until segs) {
            val a0 = PI.toFloat() * (i.toFloat() / segs); val a1 = PI.toFloat() * ((i + 1f) / segs)
            val x0a = ax + cos(a0) * 1.65f; val y0a = ay + 2.75f + sin(a0) * 1.35f
            val x1a = ax + cos(a1) * 1.65f; val y1a = ay + 2.75f + sin(a1) * 1.35f
            m.addBeam(MatId.STONE_LIGHT, x0a, y0a, az, x1a, y1a, az, 0.32f, 0.32f, 6, 0.95f, 0.90f, 0.80f, CustomWorldMat.PALACE_LIMESTONE)
        }

        // 3. Brass Theodolite Surveying Instrument on Tripod aimed at the Practice Archway!
        val tx = 7.4f; val tz = 11.2f
        val ty = m.gy(tx, tz)
        for (li in 0 until 3) {
            val ang = li * (TWO_PI / 3f)
            m.addBeam(MatId.TIMBER_DARK, tx + cos(ang) * 0.52f, ty, tz + sin(ang) * 0.52f, tx, ty + 1.48f, tz, 0.036f, 0.028f, 4, 0.48f, 0.32f, 0.18f)
        }
        m.addCylinder(MatId.CANVAS_COLOR, tx, ty + 1.46f, tz, 0.16f, 0.14f, 0.22f, 8, 0.95f, 0.79f, 0.26f, CustomWorldMat.PALACE_GOLD)
        m.addBeam(MatId.CANVAS_COLOR, tx - 0.24f, ty + 1.72f, tz, tx + 0.42f, ty + 1.78f, tz, 0.07f, 0.09f, 8, 0.95f, 0.79f, 0.26f, CustomWorldMat.PALACE_GOLD)

        // 4. Authentic 4-Wheeled Expedition Supply Wagon loaded with Artifact Crates & Rolled Tents
        val wx = 15.8f; val wz = 6.2f
        val deckY = m.addEuropeanCargoWagonChassis(wx, wz, 0.20f, 0.44f, 0.46f)
        m.addBox(MatId.TIMBER_BARN, wx - 0.55f, deckY, wz, 1.05f, 0.78f, 1.18f, 0.68f, 0.48f, 0.28f, 0.7f)
        m.addBox(MatId.TIMBER_BARN, wx + 0.55f, deckY, wz - 0.22f, 0.88f, 0.64f, 0.78f, 0.72f, 0.52f, 0.32f, 0.7f)
        m.addCylinder(MatId.CANVAS_COLOR, wx + 0.35f, deckY + 0.68f, wz + 0.32f, 0.22f, 0.22f, 0.95f, 8, 0.88f, 0.80f, 0.62f)
    }
}
