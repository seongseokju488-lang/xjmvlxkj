package com.example.anno3d

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class UniversityScholarRole { PROFESSOR, LIBRARIAN, STUDENT_STROLLER }

data class UniversityScholarActor(
    val role: UniversityScholarRole,
    val homeLx: Float,
    val homeLz: Float,
    val faceYaw: Float,
    val robeR: Float,
    val robeG: Float,
    val robeB: Float,
    val phaseOffset: Float,
    val loopIndex: Int
)

data class UniversityScholarUnitMesh(
    val bodyVerts: FloatArray,
    val coatVerts: FloatArray,
    val propVerts: FloatArray
)

/**
 * Anno 1800 Imperial Royal University ("아노 대학교")
 * Sited on the NE Royal Academic Boulevard (x = 154, z = -204), strictly inside the Royal Citadel Wall.
 *
 * Completely distinct U-Shaped Oxbridge / Beaux-Arts Collegiate Quadrangle:
 * - Central North Neoclassical Lecture Hall with 6 fluted Corinthian limestone columns, sculpted triangular
 *   pediment with gilded sunburst emblem, and soaring octagonal emerald-copper patina dome & golden armillary spire.
 * - Twin symmetrical flanking wings (West Law & Philosophy Wing + East Grand Royal Library Wing) with royal-navy
 *   mansard roofs, inner cloistered reading arcades, recessed 6-pane windows, and colorful leather-bound bookstalls.
 * - Lush formal emerald Collegiate Lawn Quadrangle centered on a tiered marble Scholar Fountain with live water.
 * - SE Open-Air Semicircular Marble Philosophy Amphitheater with 3 curved seating tiers & professor's oak lectern.
 * - SW Ceremonial University Book-Delivery Coach, South Wrought-Iron Entrance Archway, 6 living wind-swaying
 *   alpha-cutout Oak & Yew trees, and 8 animated mortarboard-wearing scholars & professors.
 */
object WorldUniversityBuilder {

    fun buildUniversity(): WorldArsenalMeshData {
        val m = ArsenalMeshBuilder(WorldGeography.UNIVERSITY_X, WorldGeography.UNIVERSITY_Z)
        buildQuadrangleGroundAndBalustrade(m)
        buildCentralLectureHallAndCopperDome(m)
        buildFlankingAcademicWingsAndCloisters(m)
        buildFormalQuadLawnAndMarbleFountain(m)
        buildMarblePhilosophyAmphitheater(m)
        buildUniversityCoachGatewayAndLivingTrees(m)
        return m.build()
    }

    private fun buildQuadrangleGroundAndBalustrade(m: ArsenalMeshBuilder) {
        val hw = 22.0f
        val hd = 17.5f
        // Warm travertine & pale cobblestone collegiate campus courtyard
        m.addTerrainPavingQuad(
            MatId.STONE_LIGHT,
            -hw, -hd, hw, hd,
            yOffset = 0.05f, uvScale = 0.24f,
            r = 0.90f, g = 0.87f, b = 0.81f,
            custom = CustomWorldMat.MARKET_COBBLESTONE,
            subX = 8, subZ = 6
        )
        // Grand ceremonial travertine cross-promenade walkways linking South, West, and East gates to the portico
        m.addTerrainPavingQuad(
            MatId.STONE_LIGHT,
            -2.4f, -6.0f, 2.4f, hd - 0.3f,
            yOffset = 0.09f, uvScale = 0.30f,
            r = 0.96f, g = 0.94f, b = 0.89f,
            custom = CustomWorldMat.PALACE_LIMESTONE,
            subX = 2, subZ = 5
        )
        m.addTerrainPavingQuad(
            MatId.STONE_LIGHT,
            -hw + 0.3f, 7.6f, hw - 0.3f, 11.0f,
            yOffset = 0.085f, uvScale = 0.30f,
            r = 0.95f, g = 0.93f, b = 0.88f,
            custom = CustomWorldMat.PALACE_LIMESTONE,
            subX = 7, subZ = 2
        )

        // Carved limestone perimeter balustrade wall with wrought-iron railings & glowing lanterns (open at S, W, E gates)
        fun addWallSegment(x0: Float, z0: Float, x1: Float, z1: Float) {
            val midX = (x0 + x1) * 0.5f
            val midZ = (z0 + z1) * 0.5f
            val y = m.gy(midX, midZ)
            val dx = x1 - x0; val dz = z1 - z0
            val len = kotlin.math.sqrt(dx * dx + dz * dz)
            if (len < 0.2f) return
            val isHoriz = kotlin.math.abs(dx) >= kotlin.math.abs(dz)
            val w = if (isHoriz) len else 0.48f
            val d = if (isHoriz) 0.48f else len
            // Low limestone plinth + iron spear fence + top coping rail
            m.addBox(MatId.STONE_LIGHT, midX, y - 0.10f, midZ, w, 0.78f, d, 0.93f, 0.91f, 0.86f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            m.addBox(MatId.STONE_LIGHT, midX, y + 0.68f, midZ, w + 0.08f, 0.14f, d + 0.08f, 0.97f, 0.95f, 0.90f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            val posts = (len / 0.85f).toInt().coerceIn(2, 24)
            for (k in 0..posts) {
                val t = k.toFloat() / posts
                val px = x0 + dx * t; val pz = z0 + dz * t
                val py = m.gy(px, pz)
                m.addCylinder(MatId.CANVAS_COLOR, px, py + 0.80f, pz, 0.022f, 0.018f, 0.92f, 5, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON)
            }
            m.addBeam(MatId.CANVAS_COLOR, x0, m.gy(x0, z0) + 1.62f, z0, x1, m.gy(x1, z1) + 1.62f, z1, 0.032f, 0.032f, 5, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON)
        }

        // North full balustrade
        addWallSegment(-hw + 0.5f, -hd + 0.5f, hw - 0.5f, -hd + 0.5f)
        // South balustrade flanking the grand center portal (x = -3.8..+3.8)
        addWallSegment(-hw + 0.5f, hd - 0.5f, -3.8f, hd - 0.5f)
        addWallSegment(3.8f, hd - 0.5f, hw - 0.5f, hd - 0.5f)
        // West balustrade flanking West Academic Gate (z = 6.8..11.8)
        addWallSegment(-hw + 0.5f, -hd + 0.5f, -hw + 0.5f, 6.8f)
        addWallSegment(-hw + 0.5f, 11.8f, -hw + 0.5f, hd - 0.5f)
        // East balustrade flanking East Research Promenade Gate (z = 6.8..11.8)
        addWallSegment(hw - 0.5f, -hd + 0.5f, hw - 0.5f, 6.8f)
        addWallSegment(hw - 0.5f, 11.8f, hw - 0.5f, hd - 0.5f)

        // Corner & gate limestone piers crowned with gilded finials & lanterns
        val piers = arrayOf(
            floatArrayOf(-hw + 0.5f, -hd + 0.5f, 0f), floatArrayOf(hw - 0.5f, -hd + 0.5f, 0f),
            floatArrayOf(-hw + 0.5f, hd - 0.5f, 1f), floatArrayOf(hw - 0.5f, hd - 0.5f, 1f),
            floatArrayOf(-hw + 0.5f, 6.8f, 1f), floatArrayOf(-hw + 0.5f, 11.8f, 1f),
            floatArrayOf(hw - 0.5f, 6.8f, 1f), floatArrayOf(hw - 0.5f, 11.8f, 1f)
        )
        for (p in piers) {
            val px = p[0]; val pz = p[1]; val py = m.gy(px, pz)
            m.addBox(MatId.STONE_LIGHT, px, py - 0.10f, pz, 0.96f, 2.25f, 0.96f, 0.95f, 0.93f, 0.88f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            m.addBox(MatId.STONE_LIGHT, px, py + 2.12f, pz, 1.14f, 0.22f, 1.14f, 0.98f, 0.96f, 0.91f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            if (p[2] > 0.5f) {
                m.addWroughtIronLantern(px, py + 2.38f, pz, scale = 0.86f, warmTint = true)
            } else {
                m.addSphere(MatId.CANVAS_COLOR, px, py + 2.54f, pz, 0.22f, 0.24f, 0.22f, 4, 8, 0.95f, 0.80f, 0.30f, CustomWorldMat.PALACE_GOLD)
            }
        }
    }

    /**
     * NORTH CENTERPIECE: Neoclassical Pedimented Grand Lecture Hall + 6 Fluted Corinthian Portico Columns
     * + Soaring Octagonal Emerald-Copper Patina Dome & Golden Armillary Belfry!
     */
    private fun buildCentralLectureHallAndCopperDome(m: ArsenalMeshBuilder) {
        val cx = 0.0f
        val cz = -10.2f
        val y0 = m.gy(cx, cz)
        val hallW = 24.4f
        val hallD = 8.4f
        val plinthH = 0.95f
        val hallH = 7.45f
        val roofBaseY = y0 + plinthH + hallH

        // Cut-stone rusticated basement plinth & broad marble portico stairs descending to the quad
        m.addBox(MatId.STONE_LIGHT, cx, y0 - 0.20f, cz, hallW + 0.8f, plinthH + 0.20f, hallD + 0.8f, 0.84f, 0.82f, 0.78f, 0.45f, CustomWorldMat.FORTRESS_ASHLAR)
        for (st in 0..3) {
            val sy = y0 + st * 0.24f
            val sz = cz + hallD * 0.5f + 2.45f - st * 0.46f
            m.addBox(MatId.STONE_LIGHT, cx, sy, sz, 11.4f - st * 0.35f, 0.25f, 0.55f, 0.96f, 0.94f, 0.89f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        }

        // Main 2-story pale Beaux-Arts cream limestone academic hall
        m.addBox(MatId.STONE_LIGHT, cx, y0 + plinthH, cz, hallW, hallH, hallD, 0.97f, 0.94f, 0.88f, 0.36f, CustomWorldMat.PALACE_LIMESTONE)
        // Carved mid-story belt cornice & ornate crowning entablature frieze + classical balustrade parapet
        m.addBox(MatId.STONE_LIGHT, cx, y0 + plinthH + 3.55f, cz, hallW + 0.42f, 0.28f, hallD + 0.42f, 0.99f, 0.96f, 0.90f, 0.45f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.STONE_LIGHT, cx, roofBaseY - 0.32f, cz, hallW + 0.68f, 0.42f, hallD + 0.68f, 0.99f, 0.97f, 0.91f, 0.45f, CustomWorldMat.PALACE_LIMESTONE)
        // Gilded royal academic frieze ribbon under the main cornice
        m.addBox(MatId.CANVAS_COLOR, cx, roofBaseY - 0.46f, cz + hallD * 0.5f + 0.08f, hallW - 0.6f, 0.16f, 0.14f, 0.92f, 0.77f, 0.30f, 0.6f, CustomWorldMat.PALACE_GOLD)

        // Corner classical limestone pilasters across facade
        for (px in floatArrayOf(-11.8f, -8.2f, -5.0f, 5.0f, 8.2f, 11.8f)) {
            m.addBox(MatId.STONE_LIGHT, px, y0 + plinthH, cz + hallD * 0.5f + 0.12f, 0.56f, hallH, 0.26f, 0.99f, 0.97f, 0.91f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            m.addBox(MatId.STONE_LIGHT, px, y0 + plinthH, cz - hallD * 0.5f - 0.12f, 0.56f, hallH, 0.26f, 0.96f, 0.94f, 0.89f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        }

        // Tall symmetrical 2-story recessed 6-pane European casement windows on South & North facades (clean glass!)
        val frontZ = cz + hallD * 0.5f
        val backZ = cz - hallD * 0.5f
        for (wx in floatArrayOf(-10.0f, -6.6f, 6.6f, 10.0f)) {
            m.addCasementWindowZ(wx, y0 + plinthH + 1.85f, frontZ, 1.55f, 2.25f, facingSouth = true, withShutters = false)
            m.addCasementWindowZ(wx, y0 + plinthH + 5.40f, frontZ, 1.55f, 2.20f, facingSouth = true, withShutters = false)
            m.addCasementWindowZ(wx, y0 + plinthH + 1.85f, backZ, 1.55f, 2.15f, facingSouth = false, withShutters = false)
            m.addCasementWindowZ(wx, y0 + plinthH + 5.40f, backZ, 1.55f, 2.15f, facingSouth = false, withShutters = false)
        }
        // Grand arched double oak academic entrance doors centered behind the portico
        m.addBox(MatId.TIMBER_DARK, cx, y0 + plinthH, frontZ + 0.06f, 3.20f, 3.45f, 0.22f, 0.36f, 0.23f, 0.14f, 0.65f)
        m.addBox(MatId.STONE_LIGHT, cx, y0 + plinthH + 3.45f, frontZ + 0.14f, 3.60f, 0.34f, 0.32f, 0.98f, 0.96f, 0.90f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        m.addCasementWindowZ(cx, y0 + plinthH + 5.40f, frontZ, 2.25f, 2.20f, facingSouth = true, withShutters = false)

        // ICONIC 6-COLUMN NEOCLASSICAL CORINTHIAN PORTICO & TRIANGULAR PEDIMENT (projecting south!)
        val porticoZ = frontZ + 1.95f
        m.addBox(MatId.STONE_LIGHT, cx, y0 - 0.15f, frontZ + 1.15f, 10.6f, plinthH + 0.15f, 2.55f, 0.94f, 0.92f, 0.87f, 0.45f, CustomWorldMat.PALACE_LIMESTONE)
        val colXs = floatArrayOf(-4.4f, -2.64f, -0.88f, 0.88f, 2.64f, 4.4f)
        for (x in colXs) {
            // Square plinth + moulded Attic base + fluted limestone shaft + gilded Corinthian capital!
            m.addBox(MatId.STONE_LIGHT, x, y0 + plinthH, porticoZ, 0.78f, 0.34f, 0.78f, 0.96f, 0.94f, 0.88f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            m.addCylinder(MatId.STONE_LIGHT, x, y0 + plinthH + 0.32f, porticoZ, 0.30f, 0.26f, 6.45f, 12, 0.98f, 0.96f, 0.91f, CustomWorldMat.PALACE_LIMESTONE)
            m.addCylinder(MatId.CANVAS_COLOR, x, y0 + plinthH + 6.72f, porticoZ, 0.27f, 0.40f, 0.42f, 10, 0.94f, 0.79f, 0.32f, CustomWorldMat.PALACE_GOLD)
            m.addBox(MatId.STONE_LIGHT, x, y0 + plinthH + 7.12f, porticoZ, 0.82f, 0.22f, 0.82f, 0.98f, 0.96f, 0.91f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        }
        // Portico architrave + stepped triangular Classical Pediment + Gilded Academic Sunburst Crest!
        m.addBox(MatId.STONE_LIGHT, cx, roofBaseY - 0.12f, frontZ + 1.15f, 10.9f, 0.72f, 2.65f, 0.98f, 0.96f, 0.90f, 0.45f, CustomWorldMat.PALACE_LIMESTONE)
        for (tier in 0..8) {
            val t = tier / 8f
            val pw = 11.2f * (1f - t * 0.94f)
            val py = roofBaseY + 0.58f + tier * 0.34f
            m.addBox(MatId.STONE_LIGHT, cx, py, frontZ + 1.10f, pw, 0.38f, 2.45f, 0.97f, 0.95f, 0.89f, 0.45f, CustomWorldMat.PALACE_LIMESTONE)
        }
        // Pediment deep sapphire tympanum & gilded sunburst medallion on the front triangle
        m.addBox(MatId.CANVAS_COLOR, cx, roofBaseY + 0.82f, porticoZ + 0.14f, 7.6f, 0.85f, 0.14f, 0.14f, 0.24f, 0.46f, 0.6f, CustomWorldMat.RALLY_VELVET_DAMASK)
        m.addBox(MatId.CANVAS_COLOR, cx, roofBaseY + 1.62f, porticoZ + 0.14f, 4.4f, 0.78f, 0.14f, 0.14f, 0.24f, 0.46f, 0.6f, CustomWorldMat.RALLY_VELVET_DAMASK)
        m.addDisk(MatId.CANVAS_COLOR, cx, roofBaseY + 1.68f, porticoZ + 0.26f, 0.82f, 14, 0f, 0f, 1f, 0.96f, 0.82f, 0.30f, CustomWorldMat.PALACE_GOLD)
        // Portico roof tiles behind pediment
        m.addTaperedBox(MatId.ROOF_SLATE, cx, roofBaseY + 0.10f, cz, hallW + 0.5f, hallD + 0.5f, hallW - 2.6f, hallD - 2.8f, 2.35f, 0.24f, 0.30f, 0.42f, 0.45f, CustomWorldMat.PALACE_MANSARD)

        // SOARING OCTAGONAL EMERALD-COPPER PATINA UNIVERSITY DOME & GOLDEN ARMILLARY SPIRE (peak ~19.5m raw -> ~15.2u scaled, cleanly below Town Hall 23.3u!)
        val domeBaseY = roofBaseY + 2.00f
        // Square transition podium + 12-sided colonnaded limestone lantern drum
        m.addBox(MatId.STONE_LIGHT, cx, domeBaseY, cz, 7.6f, 0.95f, 7.6f, 0.96f, 0.94f, 0.89f, 0.45f, CustomWorldMat.PALACE_LIMESTONE)
        m.addCylinder(MatId.STONE_LIGHT, cx, domeBaseY + 0.88f, cz, 3.45f, 3.38f, 2.15f, 12, 0.97f, 0.95f, 0.90f, CustomWorldMat.PALACE_LIMESTONE)
        // 12 slender engaged drum columns & sky-glass clerestory windows ringing the drum
        for (i in 0 until 12) {
            val a = i * (2f * PI.toFloat() / 12f)
            val dx = cos(a) * 3.50f; val dz = sin(a) * 3.50f
            m.addCylinder(MatId.STONE_LIGHT, cx + dx, domeBaseY + 0.88f, cz + dz, 0.16f, 0.14f, 2.12f, 6, 0.99f, 0.97f, 0.92f, CustomWorldMat.PALACE_LIMESTONE)
            val aMid = a + PI.toFloat() / 12f
            m.addCylinder(MatId.CANVAS_COLOR, cx + cos(aMid) * 3.36f, domeBaseY + 1.24f, cz + sin(aMid) * 3.36f, 0.34f, 0.34f, 1.32f, 6, 0.36f, 0.56f, 0.74f, CustomWorldMat.NONE)
        }
        // Cornice ring + ICONIC VERDIGRIS EMERALD-COPPER RIBBED HEMISPHERICAL DOME!
        val cupBaseY = domeBaseY + 3.00f
        m.addCylinder(MatId.STONE_LIGHT, cx, cupBaseY - 0.15f, cz, 3.72f, 3.62f, 0.34f, 14, 0.98f, 0.96f, 0.90f, CustomWorldMat.PALACE_LIMESTONE)
        m.addSphere(MatId.CANVAS_COLOR, cx, cupBaseY + 0.05f, cz, 3.42f, 3.15f, 3.42f, 8, 16, 0.24f, 0.64f, 0.56f, CustomWorldMat.PALACE_MANSARD)
        // 8 gilded golden ribs sweeping over the emerald-copper dome
        for (i in 0 until 8) {
            val a = i * (2f * PI.toFloat() / 8f)
            val cs = cos(a); val sn = sin(a)
            for (s in 0 until 5) {
                val p0 = s * (PI.toFloat() * 0.5f / 5f)
                val p1 = (s + 1) * (PI.toFloat() * 0.5f / 5f)
                m.addBeam(
                    MatId.CANVAS_COLOR,
                    cx + cs * cos(p0) * 3.48f, cupBaseY + 0.05f + sin(p0) * 3.20f, cz + sn * cos(p0) * 3.48f,
                    cx + cs * cos(p1) * 3.48f, cupBaseY + 0.05f + sin(p1) * 3.20f, cz + sn * cos(p1) * 3.48f,
                    0.075f, 0.065f, 5, 0.95f, 0.80f, 0.32f, CustomWorldMat.PALACE_GOLD
                )
            }
        }
        // Crowning open-columned lantern cupola + golden finial orb & academic spire
        val lanternY = cupBaseY + 3.12f
        m.addCylinder(MatId.STONE_LIGHT, cx, lanternY - 0.12f, cz, 1.05f, 0.96f, 0.30f, 10, 0.97f, 0.95f, 0.90f, CustomWorldMat.PALACE_LIMESTONE)
        for (i in 0 until 6) {
            val a = i * (2f * PI.toFloat() / 6f)
            m.addCylinder(MatId.STONE_LIGHT, cx + cos(a) * 0.78f, lanternY + 0.16f, cz + sin(a) * 0.78f, 0.10f, 0.09f, 1.18f, 6, 0.98f, 0.96f, 0.91f, CustomWorldMat.PALACE_LIMESTONE)
        }
        m.addCone(MatId.CANVAS_COLOR, cx, lanternY + 1.32f, cz, 1.02f, 1.18f, 10, 0.24f, 0.64f, 0.56f, CustomWorldMat.PALACE_MANSARD)
        m.addSphere(MatId.CANVAS_COLOR, cx, lanternY + 2.60f, cz, 0.24f, 0.24f, 0.24f, 4, 8, 0.98f, 0.84f, 0.32f, CustomWorldMat.PALACE_GOLD)
        m.addBeam(MatId.CANVAS_COLOR, cx, lanternY + 2.78f, cz, cx, lanternY + 3.45f, cz, 0.042f, 0.012f, 5, 0.98f, 0.84f, 0.32f, CustomWorldMat.PALACE_GOLD, capEnds = true)

        m.addShadowQuad(cx, cz + 0.6f, hallW * 0.54f, hallD * 0.68f, 0.56f)
    }

    /**
     * TWIN SYMMETRICAL FLANKING ACADEMIC WINGS (West Law & Philosophy Wing + East Grand Royal Library Wing)
     * forming the iconic U-shaped Collegiate Quadrangle with cloistered ground arcades & colorful bookstalls!
     */
    private fun buildFlankingAcademicWingsAndCloisters(m: ArsenalMeshBuilder) {
        val wingSpecs = arrayOf(
            // side = -1 (West Faculty Wing), side = +1 (East Royal Library Wing)
            floatArrayOf(-15.2f, -1f),
            floatArrayOf(15.2f, 1f)
        )
        for (spec in wingSpecs) {
            val wx = spec[0]
            val side = spec[1]
            val wz = 0.6f
            val y0 = m.gy(wx, wz)
            val wW = 7.4f
            val wD = 12.6f
            val plinthH = 0.65f
            val wallH = 6.20f

            // Rusticated limestone base & 2-story pale Beaux-Arts academic wing
            m.addBox(MatId.STONE_LIGHT, wx, y0 - 0.18f, wz, wW + 0.5f, plinthH + 0.18f, wD + 0.5f, 0.85f, 0.83f, 0.79f, 0.45f, CustomWorldMat.FORTRESS_ASHLAR)
            m.addBox(MatId.STONE_LIGHT, wx, y0 + plinthH, wz, wW, wallH, wD, 0.96f, 0.93f, 0.87f, 0.38f, CustomWorldMat.PALACE_LIMESTONE)
            // Mid-story cornice + eaves cornice
            m.addBox(MatId.STONE_LIGHT, wx, y0 + plinthH + 3.05f, wz, wW + 0.36f, 0.24f, wD + 0.36f, 0.98f, 0.96f, 0.90f, 0.45f, CustomWorldMat.PALACE_LIMESTONE)
            m.addBox(MatId.STONE_LIGHT, wx, y0 + plinthH + wallH - 0.26f, wz, wW + 0.52f, 0.34f, wD + 0.52f, 0.98f, 0.96f, 0.90f, 0.45f, CustomWorldMat.PALACE_LIMESTONE)

            // Steep Royal-Navy Slate Mansard Roof with gilded crest rail & chimney stacks!
            val rY = y0 + plinthH + wallH
            m.addTaperedBox(MatId.ROOF_SLATE, wx, rY, wz, wW + 0.65f, wD + 0.65f, wW - 2.1f, wD - 2.4f, 2.55f, 0.22f, 0.28f, 0.40f, 0.45f, CustomWorldMat.PALACE_MANSARD)
            m.addBox(MatId.CANVAS_COLOR, wx, rY + 2.52f, wz, 0.24f, 0.26f, wD - 2.6f, 0.94f, 0.79f, 0.30f, 0.7f, CustomWorldMat.PALACE_GOLD)
            // Decorative emerald-copper dormer turret accent on the south gable end of each wing
            m.addTaperedBox(MatId.STONE_LIGHT, wx, rY + 0.15f, wz + wD * 0.5f - 0.6f, 2.9f, 1.5f, 1.4f, 1.2f, 1.75f, 0.97f, 0.95f, 0.89f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            m.addCone(MatId.CANVAS_COLOR, wx, rY + 1.88f, wz + wD * 0.5f - 0.6f, 1.05f, 1.45f, 8, 0.24f, 0.64f, 0.56f, CustomWorldMat.PALACE_MANSARD)
            m.addSphere(MatId.CANVAS_COLOR, wx, rY + 3.40f, wz + wD * 0.5f - 0.6f, 0.16f, 0.16f, 0.16f, 3, 6, 0.96f, 0.82f, 0.30f, CustomWorldMat.PALACE_GOLD)

            // Recessed 6-pane European windows on inner quad wall, outer flank & south gable
            val innerX = wx - side * (wW * 0.5f)
            val outerX = wx + side * (wW * 0.5f)
            val innerFacesEast = side < 0f
            for (zOff in floatArrayOf(-3.8f, 0.0f, 3.8f)) {
                m.addCasementWindowX(innerX, y0 + plinthH + 1.55f, wz + zOff, 1.45f, 1.95f, facingEast = innerFacesEast)
                m.addCasementWindowX(innerX, y0 + plinthH + 4.60f, wz + zOff, 1.45f, 1.95f, facingEast = innerFacesEast)
                m.addCasementWindowX(outerX, y0 + plinthH + 1.55f, wz + zOff, 1.45f, 1.95f, facingEast = !innerFacesEast)
                m.addCasementWindowX(outerX, y0 + plinthH + 4.60f, wz + zOff, 1.45f, 1.95f, facingEast = !innerFacesEast)
            }
            m.addCasementWindowZ(wx, y0 + plinthH + 1.60f, wz + wD * 0.5f, 1.85f, 2.05f, facingSouth = true, withShutters = false, withFlowerBox = true)
            m.addCasementWindowZ(wx, y0 + plinthH + 4.65f, wz + wD * 0.5f, 1.85f, 1.95f, facingSouth = true, withShutters = false)

            // INNER CLOISTERED READING ARCADE along the quad-facing edge of each wing!
            val colX = innerX - side * 1.95f
            m.addBox(MatId.STONE_LIGHT, (innerX + colX) * 0.5f, y0 - 0.12f, wz, 2.25f, 0.36f, wD - 0.4f, 0.94f, 0.92f, 0.87f, 0.45f, CustomWorldMat.PALACE_LIMESTONE)
            m.addBox(MatId.STONE_LIGHT, (innerX + colX) * 0.5f, y0 + 3.22f, wz, 2.35f, 0.38f, wD - 0.2f, 0.97f, 0.95f, 0.90f, 0.45f, CustomWorldMat.PALACE_LIMESTONE)
            // Sloped copper-patina cloister lean-to roof
            m.addTaperedBox(MatId.CANVAS_COLOR, (innerX + colX) * 0.5f, y0 + 3.58f, wz, 2.45f, wD, 1.65f, wD - 0.4f, 0.58f, 0.26f, 0.62f, 0.54f, 0.5f, CustomWorldMat.PALACE_MANSARD)
            for (k in 0..4) {
                val czCol = wz - 5.2f + k * 2.6f
                m.addCylinder(MatId.STONE_LIGHT, colX, y0 + 0.22f, czCol, 0.20f, 0.17f, 3.00f, 8, 0.98f, 0.96f, 0.91f, CustomWorldMat.PALACE_LIMESTONE)
                if (k == 0 || k == 4) {
                    m.addWroughtIronLantern(colX - side * 0.28f, y0 + 2.45f, czCol, scale = 0.64f, warmTint = true)
                }
            }

            // West Cloister: Scholar's Outdoor Bookstall stacked with colorful leather-bound tomes & reading benches!
            // East Cloister: Royal Library Illuminated Manuscript Lecterns & Oak Study Benches!
            val benchX = (innerX + colX) * 0.5f
            for (bz in floatArrayOf(-3.2f, 2.8f)) {
                m.addBox(MatId.TIMBER_BARN, benchX, y0 + 0.72f, wz + bz, 0.62f, 0.10f, 2.10f, 0.56f, 0.37f, 0.22f, 0.65f)
                m.addBox(MatId.TIMBER_DARK, benchX, y0 + 0.24f, wz + bz - 0.80f, 0.52f, 0.48f, 0.14f, 0.38f, 0.24f, 0.14f, 0.65f)
                m.addBox(MatId.TIMBER_DARK, benchX, y0 + 0.24f, wz + bz + 0.80f, 0.52f, 0.48f, 0.14f, 0.38f, 0.24f, 0.14f, 0.65f)
            }
            if (side < 0f) {
                // Colorful stacked crimson, sapphire, emerald & gold leather-bound volumes on the West Cloister book table
                val tx = benchX; val tz = wz
                m.addBox(MatId.TIMBER_BARN, tx, y0 + 0.96f, tz, 0.82f, 0.10f, 1.95f, 0.58f, 0.40f, 0.24f, 0.65f)
                m.addBox(MatId.TIMBER_DARK, tx, y0 + 0.24f, tz - 0.76f, 0.68f, 0.72f, 0.14f, 0.40f, 0.26f, 0.15f, 0.65f)
                m.addBox(MatId.TIMBER_DARK, tx, y0 + 0.24f, tz + 0.76f, 0.68f, 0.72f, 0.14f, 0.40f, 0.26f, 0.15f, 0.65f)
                val bookColors = arrayOf(
                    floatArrayOf(0.76f, 0.16f, 0.18f),
                    floatArrayOf(0.16f, 0.34f, 0.68f),
                    floatArrayOf(0.18f, 0.54f, 0.32f),
                    floatArrayOf(0.86f, 0.66f, 0.22f)
                )
                for (bi in 0 until 8) {
                    val col = bookColors[bi % bookColors.size]
                    val bz = tz - 0.72f + bi * 0.20f
                    m.addBox(MatId.CANVAS_COLOR, tx, y0 + 1.06f, bz, 0.34f, 0.26f + (bi % 3) * 0.05f, 0.14f, col[0], col[1], col[2], 0.8f, CustomWorldMat.RALLY_VELVET_DAMASK)
                }
            } else {
                // Carved Royal Library bronze reading globe & twin folio lecterns in the East Cloister
                m.addCylinder(MatId.TIMBER_DARK, benchX, y0 + 0.24f, wz, 0.22f, 0.14f, 0.88f, 8, 0.40f, 0.26f, 0.15f)
                m.addSphere(MatId.CANVAS_COLOR, benchX, y0 + 1.42f, wz, 0.34f, 0.34f, 0.34f, 5, 10, 0.32f, 0.58f, 0.76f, CustomWorldMat.NONE)
                m.addCylinder(MatId.CANVAS_COLOR, benchX, y0 + 1.38f, wz, 0.39f, 0.39f, 0.05f, 12, 0.94f, 0.79f, 0.30f, CustomWorldMat.PALACE_GOLD, capTop = false)
            }

            m.addShadowQuad(wx, wz, wW * 0.62f, wD * 0.54f, 0.50f)
        }
    }

    /**
     * FORMAL EMERALD COLLEGIATE QUADRANGLE LAWN & MONUMENTAL MARBLE SCHOLAR FOUNTAIN (center x = 0, z = +1.4)
     */
    private fun buildFormalQuadLawnAndMarbleFountain(m: ArsenalMeshBuilder) {
        val fx = 0.0f
        val fz = 1.4f
        val fy = m.gy(fx, fz)

        // 4 manicured emerald grass quadrants framed by low limestone curbs & clipped boxwood hedges
        val quadBoxes = arrayOf(
            floatArrayOf(-7.8f, -2.8f, -3.0f, 0.2f),
            floatArrayOf(3.0f, -2.8f, 7.8f, 0.2f),
            floatArrayOf(-7.8f, 2.8f, -3.0f, 5.8f),
            floatArrayOf(3.0f, 2.8f, 7.8f, 5.8f)
        )
        for ((qi, q) in quadBoxes.withIndex()) {
            m.addTerrainPavingQuad(
                MatId.PASTURE_GROUND,
                q[0], q[1], q[2], q[3],
                yOffset = 0.11f, uvScale = 0.35f,
                r = 0.38f, g = 0.72f, b = 0.30f,
                subX = 2, subZ = 2
            )
            // Corner clipped boxwood topiary shrubs (real alpha-cutout MatId.TREE_LEAVES!) + crimson rose accents
            val qcx = (q[0] + q[2]) * 0.5f; val qcz = (q[1] + q[3]) * 0.5f
            val qy = m.gy(qcx, qcz)
            m.addSphere(MatId.FOLIAGE, qcx, qy + 0.45f, qcz, 0.62f, 0.48f, 0.62f, 4, 7, 0.22f, 0.48f, 0.18f)
            for (k in 0 until 6) {
                val a = k * (2f * PI.toFloat() / 6f) + qi * 0.5f
                m.addLeafBoughCard(qcx + cos(a) * 0.48f, qy + 0.54f, qcz + sin(a) * 0.48f, 0.66f, 0.56f, a + 1.57f, 0.22f, 0.28f, 0.58f, 0.22f, row = 0, col = k % 3, crownCx = qcx, crownCy = qy + 0.45f, crownCz = qcz)
            }
            for (bl in 0 until 4) {
                val a = bl * 1.57f + 0.4f
                m.addSphere(MatId.CANVAS_COLOR, qcx + cos(a) * 0.95f, qy + 0.24f, qcz + sin(a) * 0.95f, 0.14f, 0.12f, 0.14f, 3, 5, 0.92f, 0.22f, 0.28f)
            }
        }

        // Monumental Octagonal Marble Scholar Fountain dead-center of the Collegiate Quadrangle!
        m.addCylinder(MatId.STONE_LIGHT, fx, fy - 0.08f, fz, 2.75f, 2.65f, 0.26f, 12, 0.92f, 0.90f, 0.85f, CustomWorldMat.PALACE_LIMESTONE)
        m.addCylinder(MatId.STONE_LIGHT, fx, fy + 0.16f, fz, 2.38f, 2.48f, 0.68f, 12, 0.97f, 0.95f, 0.90f, CustomWorldMat.PALACE_LIMESTONE, capTop = false)
        // Live shimmering courtyard fountain water surface
        m.addWaterQuad(fx, fy + 0.72f, fz, 1.88f, 1.88f)
        // Central carved marble pedestal + upper tiered water bowl + gilded Open Book & Laurel Monument!
        m.addCylinder(MatId.STONE_LIGHT, fx, fy + 0.16f, fz, 0.68f, 0.50f, 1.55f, 10, 0.96f, 0.94f, 0.89f, CustomWorldMat.PALACE_LIMESTONE)
        m.addCylinder(MatId.STONE_LIGHT, fx, fy + 1.65f, fz, 0.35f, 1.18f, 0.36f, 12, 0.98f, 0.96f, 0.91f, CustomWorldMat.PALACE_LIMESTONE)
        m.addCylinder(MatId.STONE_LIGHT, fx, fy + 2.00f, fz, 0.34f, 0.24f, 1.05f, 10, 0.97f, 0.95f, 0.90f, CustomWorldMat.PALACE_LIMESTONE)
        // Gilded Scholar's Open Tome & Golden Knowledge Orb atop the fountain!
        m.addRotatedBox(MatId.CANVAS_COLOR, fx - 0.22f, fy + 3.04f, fz, 0.44f, 0.10f, 0.56f, 0.26f, 0.96f, 0.82f, 0.32f, 0.7f, CustomWorldMat.PALACE_GOLD)
        m.addRotatedBox(MatId.CANVAS_COLOR, fx + 0.22f, fy + 3.04f, fz, 0.44f, 0.10f, 0.56f, -0.26f, 0.96f, 0.82f, 0.32f, 0.7f, CustomWorldMat.PALACE_GOLD)
        m.addSphere(MatId.CANVAS_COLOR, fx, fy + 3.55f, fz, 0.26f, 0.26f, 0.26f, 4, 8, 0.98f, 0.84f, 0.34f, CustomWorldMat.PALACE_GOLD)
        m.addShadowQuad(fx, fz, 2.95f, 2.95f, 0.42f)
    }

    /**
     * SE SECTOR (+12.4, +12.4): Open-Air Semicircular Classical Marble Philosophy Amphitheater
     * with 3 concentric stepped marble seating tiers, flanking Ionic columns, and Professor's Oak Lectern!
     */
    private fun buildMarblePhilosophyAmphitheater(m: ArsenalMeshBuilder) {
        val ax = 12.6f
        val az = 12.6f
        val ay = m.gy(ax, az)

        // Semicircular marble speaker's stage pavement
        m.addCylinder(MatId.STONE_LIGHT, ax, ay - 0.08f, az, 2.55f, 2.50f, 0.22f, 14, 0.96f, 0.94f, 0.89f, CustomWorldMat.PALACE_LIMESTONE)

        // 3 Concentric stepped semicircular marble seating tiers curving around the East & South arc
        val segs = 7
        val startDeg = -55f
        val endDeg = 135f
        for (tier in 0..2) {
            val rad = 3.05f + tier * 0.95f
            val h = 0.46f + tier * 0.44f
            for (i in 0 until segs) {
                val a0 = (startDeg + (endDeg - startDeg) * (i.toFloat() / segs)) * PI.toFloat() / 180f
                val a1 = (startDeg + (endDeg - startDeg) * ((i + 1).toFloat() / segs)) * PI.toFloat() / 180f
                val am = (a0 + a1) * 0.5f
                val sx = ax + cos(am) * rad
                val sz = az + sin(am) * rad
                val segLen = 2f * rad * sin((a1 - a0) * 0.5f) + 0.14f
                m.addRotatedBox(MatId.STONE_LIGHT, sx, ay, sz, 0.86f, h, segLen, -am, 0.95f - tier * 0.02f, 0.93f - tier * 0.02f, 0.88f - tier * 0.02f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            }
        }
        // Decorative end Ionic limestone columns crowning the amphitheater rim
        for (deg in floatArrayOf(startDeg, (startDeg + endDeg) * 0.5f, endDeg)) {
            val a = deg * PI.toFloat() / 180f
            val cx = ax + cos(a) * 5.25f
            val cz = az + sin(a) * 5.25f
            m.addCylinder(MatId.STONE_LIGHT, cx, ay + 1.25f, cz, 0.22f, 0.19f, 2.45f, 8, 0.98f, 0.96f, 0.91f, CustomWorldMat.PALACE_LIMESTONE)
            m.addSphere(MatId.CANVAS_COLOR, cx, ay + 3.88f, cz, 0.18f, 0.18f, 0.18f, 3, 6, 0.96f, 0.82f, 0.30f, CustomWorldMat.PALACE_GOLD)
        }

        // Professor's Carved Oak Lectern Podium + Open Parchment Manuscript right at the focal point
        m.addBox(MatId.TIMBER_DARK, ax - 0.55f, ay + 0.14f, az - 0.35f, 0.82f, 1.15f, 0.68f, 0.42f, 0.27f, 0.16f, 0.65f)
        m.addBox(MatId.TIMBER_BARN, ax - 0.55f, ay + 1.28f, az - 0.35f, 0.96f, 0.12f, 0.78f, 0.58f, 0.40f, 0.24f, 0.65f)
        m.addBox(MatId.CANVAS_COLOR, ax - 0.55f, ay + 1.40f, az - 0.35f, 0.58f, 0.08f, 0.44f, 0.96f, 0.93f, 0.84f, 0.8f)
        m.addShadowQuad(ax + 0.8f, az + 0.6f, 5.4f, 4.8f, 0.40f)
    }

    /**
     * SOUTH ENTRANCE CEREMONIAL ARCHWAY, SW UNIVERSITY BOOK-DELIVERY COACH & 6 LIVING CAMPUS TREES!
     */
    private fun buildUniversityCoachGatewayAndLivingTrees(m: ArsenalMeshBuilder) {
        // 1. Grand South Limestone & Wrought-Iron Entrance Archway (x = 0, z = +17.0)
        val gz = 17.0f
        val gy = m.gy(0f, gz)
        for (side in floatArrayOf(-3.8f, 3.8f)) {
            m.addBox(MatId.STONE_LIGHT, side, gy - 0.15f, gz, 1.35f, 4.65f, 1.35f, 0.96f, 0.94f, 0.89f, 0.45f, CustomWorldMat.PALACE_LIMESTONE)
            m.addBox(MatId.STONE_LIGHT, side, gy + 4.48f, gz, 1.62f, 0.28f, 1.62f, 0.99f, 0.97f, 0.91f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            m.addWroughtIronLantern(side, gy + 4.82f, gz, scale = 0.92f, warmTint = true)
            // Hanging Royal Sapphire & Gold University Banner on each gate pier!
            m.addBox(MatId.CANVAS_COLOR, side, gy + 1.65f, gz + 0.74f, 0.76f, 2.15f, 0.08f, 0.14f, 0.30f, 0.64f, 0.7f, CustomWorldMat.RALLY_VELVET_DAMASK)
            m.addBox(MatId.CANVAS_COLOR, side, gy + 2.55f, gz + 0.79f, 0.36f, 0.36f, 0.06f, 0.96f, 0.82f, 0.30f, 0.7f, CustomWorldMat.PALACE_GOLD)
        }
        // Overhead wrought-iron arched academic crest spanning across the 7.6m South Gate
        for (k in 0 until 8) {
            val t0 = k / 8f; val t1 = (k + 1) / 8f
            val x0 = -3.6f + t0 * 7.2f; val x1 = -3.6f + t1 * 7.2f
            val ay0 = gy + 4.35f + sin(t0 * PI.toFloat()) * 1.45f
            val ay1 = gy + 4.35f + sin(t1 * PI.toFloat()) * 1.45f
            m.addBeam(MatId.CANVAS_COLOR, x0, ay0, gz, x1, ay1, gz, 0.085f, 0.085f, 6, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON)
            m.addBeam(MatId.CANVAS_COLOR, x0, ay0 - 0.34f, gz, x1, ay1 - 0.34f, gz, 0.048f, 0.048f, 5, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON)
        }
        m.addDisk(MatId.CANVAS_COLOR, 0f, gy + 5.75f, gz, 0.56f, 12, 0f, 0f, 1f, 0.96f, 0.82f, 0.30f, CustomWorldMat.PALACE_GOLD)

        // 2. SW Sector (-12.4, +12.6): University Book & Manuscript Delivery Coach
        val wx = -12.4f
        val wz = 12.6f
        val deckY = m.addEuropeanCargoWagonChassis(wx, wz, blanketR = 0.14f, blanketG = 0.30f, blanketB = 0.66f)
        // Packed wooden library crates & stacked colorful leather volumes & parchment scroll tubes
        m.addBox(MatId.TIMBER_BARN, wx - 0.95f, deckY, wz - 0.24f, 1.15f, 0.68f, 0.92f, 0.62f, 0.44f, 0.26f, 0.65f)
        m.addBox(MatId.TIMBER_BARN, wx + 0.18f, deckY, wz + 0.18f, 0.95f, 0.58f, 0.88f, 0.58f, 0.40f, 0.24f, 0.65f)
        m.addBox(MatId.CANVAS_COLOR, wx - 0.95f, deckY + 0.68f, wz - 0.24f, 0.68f, 0.26f, 0.54f, 0.78f, 0.18f, 0.20f, 0.8f, CustomWorldMat.RALLY_VELVET_DAMASK)
        m.addBox(MatId.CANVAS_COLOR, wx + 0.18f, deckY + 0.58f, wz + 0.18f, 0.58f, 0.24f, 0.48f, 0.18f, 0.48f, 0.30f, 0.8f, CustomWorldMat.RALLY_VELVET_DAMASK)
        for (sc in 0..2) {
            m.addBeam(MatId.CANVAS_COLOR, wx - 0.45f, deckY + 0.24f + sc * 0.12f, wz + 0.52f, wx + 0.65f, deckY + 0.24f + sc * 0.12f, wz + 0.52f, 0.065f, 0.065f, 6, 0.95f, 0.91f, 0.80f, capEnds = true)
        }

        // 3. 6 Living Alpha-Cutout Campus Oak & Yew Trees (MatId.TREE_LEAVES + CustomWorldMat.NONE — live wind sway!)
        m.addLivingOakTree(-19.2f, -14.2f, scale = 0.96f, seed = 7101)
        m.addLivingOakTree(19.2f, -14.2f, scale = 0.96f, seed = 7102)
        m.addLivingOakTree(-19.4f, 14.4f, scale = 0.90f, seed = 7103)
        m.addLivingOakTree(19.4f, 14.4f, scale = 0.90f, seed = 7104)
        m.addLivingYewTree(-9.6f, -14.8f, height = 5.6f, seed = 7105)
        m.addLivingYewTree(9.6f, -14.8f, height = 5.6f, seed = 7106)
    }

    /**
     * 60fps Animated University Scholar / Professor with explicit skeletal bone IDs:
     * - Bone 0: Separated left & right boots and trousers (zero stretch!)
     * - Bone 1: Academic scholar's robe torso, white cravat collar, head & BLACK SQUARE MORTARBOARD CAP with golden tassel!
     * - Bone 2 / 3: Left & right gowned sleeves and hands
     * - Bone 4: Rigid carried crimson leather-bound textbook & rolled ivory diploma scroll!
     */
    fun buildUniversityScholarUnitMesh(): UniversityScholarUnitMesh {
        val body = WorldTextileCommon.WorkerVertBuf()
        val coat = WorldTextileCommon.WorkerVertBuf()
        val prop = WorldTextileCommon.WorkerVertBuf(defaultBone = 4)

        // Bone 0: Polished leather shoes & dark academic trousers (strictly left/right separated around x = 0)
        body.addBox(-0.11f, 0.00f, 0.02f, 0.13f, 0.22f, 0.22f, 0.18f, 0.15f, 0.13f, bone = 0)
        body.addBox(0.11f, 0.00f, 0.02f, 0.13f, 0.22f, 0.22f, 0.18f, 0.15f, 0.13f, bone = 0)
        body.addBox(-0.11f, 0.22f, 0.0f, 0.14f, 0.56f, 0.16f, 0.20f, 0.22f, 0.27f, bone = 0)
        body.addBox(0.11f, 0.22f, 0.0f, 0.14f, 0.56f, 0.16f, 0.20f, 0.22f, 0.27f, bone = 0)

        // Bone 1: White academic waistcoat/collar, belt sash, neck, head & ICONIC SQUARE MORTARBOARD GRADUATION CAP!
        body.addBox(0.0f, 0.74f, 0.02f, 0.34f, 0.60f, 0.22f, 0.94f, 0.92f, 0.87f, bone = 1)
        body.addBox(0.0f, 0.74f, 0.0f, 0.44f, 0.08f, 0.30f, 0.88f, 0.72f, 0.26f, bone = 1)
        body.addBox(0.0f, 1.38f, 0.0f, 0.13f, 0.09f, 0.13f, 0.91f, 0.74f, 0.60f, bone = 1)
        body.addBox(0.0f, 1.46f, 0.0f, 0.22f, 0.23f, 0.22f, 0.93f, 0.75f, 0.61f, bone = 1)
        // Mortarboard skullcap + flat wide square academic cap board + hanging golden tassel!
        body.addBox(0.0f, 1.66f, 0.0f, 0.23f, 0.08f, 0.23f, 0.14f, 0.15f, 0.19f, bone = 1)
        body.addBox(0.0f, 1.73f, 0.0f, 0.36f, 0.045f, 0.36f, 0.12f, 0.13f, 0.17f, bone = 1)
        body.addBox(0.16f, 1.62f, 0.06f, 0.045f, 0.13f, 0.045f, 0.96f, 0.80f, 0.28f, bone = 1)

        // Bone 2 (Left forearm/hand) & Bone 3 (Right forearm/hand)
        body.addBox(0.24f, 0.92f, 0.15f, 0.10f, 0.10f, 0.26f, 0.91f, 0.74f, 0.60f, bone = 2)
        body.addBox(-0.24f, 0.90f, 0.15f, 0.10f, 0.10f, 0.26f, 0.91f, 0.74f, 0.60f, bone = 3)

        // Dynamically tinted faculty academic gown (bone 1) & flowing sleeves (bone 2/3)
        coat.addBox(0.0f, 0.76f, -0.01f, 0.44f, 0.62f, 0.29f, 1.0f, 1.0f, 1.0f, bone = 1)
        coat.addBox(0.26f, 0.94f, 0.02f, 0.14f, 0.38f, 0.16f, 0.94f, 0.94f, 0.94f, bone = 2)
        coat.addBox(-0.26f, 0.94f, 0.02f, 0.14f, 0.38f, 0.16f, 0.94f, 0.94f, 0.94f, bone = 3)

        // Bone 4 (Rigid Carried Props): Crimson gold-edged hardcover textbook + rolled parchment diploma scroll!
        prop.addBox(0.25f, 0.86f, 0.26f, 0.14f, 0.28f, 0.22f, 0.74f, 0.16f, 0.18f, bone = 4)
        prop.addBox(0.25f, 0.88f, 0.28f, 0.15f, 0.24f, 0.04f, 0.95f, 0.88f, 0.62f, bone = 4)
        prop.addBox(-0.26f, 0.88f, 0.25f, 0.07f, 0.07f, 0.34f, 0.96f, 0.92f, 0.80f, bone = 4)
        prop.addBox(-0.26f, 0.88f, 0.25f, 0.08f, 0.08f, 0.06f, 0.86f, 0.18f, 0.20f, bone = 4)

        return UniversityScholarUnitMesh(body.toArray(), coat.toArray(), prop.toArray())
    }

    fun buildUniversityScholarActors(): List<UniversityScholarActor> = listOf(
        // 2 Professors lecturing at the SE Marble Philosophy Amphitheater & North Portico Steps
        UniversityScholarActor(UniversityScholarRole.PROFESSOR, 11.4f, 11.8f, 0.65f, 0.66f, 0.16f, 0.20f, 0.2f, 0),
        UniversityScholarActor(UniversityScholarRole.PROFESSOR, -1.8f, -3.2f, 0.05f, 0.18f, 0.30f, 0.60f, 1.5f, 0),
        // 2 Librarians & Deans at the East Royal Library Cloister & West Bookstall
        UniversityScholarActor(UniversityScholarRole.LIBRARIAN, 9.6f, 0.6f, 4.71f, 0.16f, 0.44f, 0.34f, 2.3f, 0),
        UniversityScholarActor(UniversityScholarRole.LIBRARIAN, -9.4f, 0.8f, 1.57f, 0.48f, 0.22f, 0.56f, 3.1f, 0),
        // 2 Scholars conversing beside the Marble Fountain & Amphitheater seats
        UniversityScholarActor(UniversityScholarRole.PROFESSOR, 3.2f, 1.6f, 4.65f, 0.20f, 0.36f, 0.64f, 4.0f, 0),
        UniversityScholarActor(UniversityScholarRole.LIBRARIAN, 13.8f, 13.6f, 3.85f, 0.72f, 0.54f, 0.20f, 5.1f, 0),
        // 2 Walking Students / Scholars strolling around the Collegiate Quadrangle Promenade!
        UniversityScholarActor(UniversityScholarRole.STUDENT_STROLLER, 0f, 0f, 0f, 0.18f, 0.32f, 0.62f, 0.0f, 0),
        UniversityScholarActor(UniversityScholarRole.STUDENT_STROLLER, 0f, 0f, 0f, 0.62f, 0.18f, 0.22f, 2.7f, 1)
    )
}
