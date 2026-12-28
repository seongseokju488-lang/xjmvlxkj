package com.example.anno3d

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * Museum-grade Anno 1800 Tuscan Vineyard Estate ("아노 포도 재배지") architectural & botanical
 * sub-builders:
 * - Sunlit Tuscan flagstone courtyard, furrowed plowed-soil field, terracotta-capped limestone
 *   terrace walls & twin arched Tuscan stone estate gateways with living climbing vines
 * - 2-story Tuscan-Anno Vintner's Villa & Wine Cellar Hall with realistic sky-reflective 6-pane
 *   recessed casement windows (interior depth, parted linen curtains, slatted olive shutters &
 *   living-leaf geranium flower boxes), arched cellar portal, drying balcony & terracotta roof
 * - Vine-blanketed timber sorting pergola, oak treading tub, banded wine barrels & sorting tables
 * - 8 sunlit trellised grapevine rows with braced oak posts, taut iron trellis wires, gnarled
 *   woody vine cordons, living alpha-cutout leaf sprays, multi-berry hanging grape clusters &
 *   classic vineyard row-end sentinel rose bushes
 * - Carved hollow stone grape-rinse fountain trough (live water + bronze spout), realistic
 *   4-wheeled European spoked cargo harvest wagon (matching village carriage craftsmanship!) &
 *   living-leaf Italian cypress and Mediterranean olive estate groves
 */
internal object WorldVineyardDetails {

    /** 1. Sunlit Tuscan courtyard, furrowed soil apron, terracotta-capped perimeter walls & twin stone archways. */
    fun buildEstateCourtyardAndPerimeter(m: VineyardMeshBuilder) {
        val halfW = 21.0f
        val halfD = 17.0f

        // Warm Tuscan cobblestone courtyard across entire estate floor
        m.addTerrainPatch(
            MatId.STONE_LIGHT, CustomWorldMat.MARKET_COBBLESTONE,
            -halfW, -halfD, halfW, halfD,
            nx = 10, nz = 8, yLift = 0.055f, uvScale = 0.26f,
            r = 1.00f, g = 0.96f, b = 0.88f
        )
        // Dressed limestone harvest avenue connecting North Suburb Gate (0, -17) to South Winery Gate (0, +17)
        m.addTerrainPatch(
            MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE,
            -3.0f, -halfD, 2.5f, halfD,
            nx = 3, nz = 10, yLift = 0.072f, uvScale = 0.28f,
            r = 0.98f, g = 0.94f, b = 0.85f
        )
        // Rich dark furrowed plowed vineyard loam terrace under the 6 eastern & 2 north-central trellis rows
        m.addTerrainPatch(
            MatId.CROP_SOIL, CustomWorldMat.PLOWED_SOIL,
            2.4f, -15.0f, 19.8f, 15.0f,
            nx = 7, nz = 10, yLift = 0.082f, uvScale = 0.34f,
            r = 0.92f, g = 0.88f, b = 0.78f
        )
        m.addTerrainPatch(
            MatId.CROP_SOIL, CustomWorldMat.PLOWED_SOIL,
            -3.8f, -14.8f, 2.0f, -2.6f,
            nx = 3, nz = 5, yLift = 0.082f, uvScale = 0.34f,
            r = 0.92f, g = 0.88f, b = 0.78f
        )
        // Low dressed Tuscan stone terrace edging curb separating courtyard pavement from eastern vineyard soil
        for (i in 0 until 8) {
            val z0 = -15.0f + i * 3.75f
            val zm = z0 + 1.875f
            val y = m.gy(2.4f, zm)
            m.addBox(MatId.STONE_LIGHT, 2.38f, y - 0.04f, zm, 0.32f, 0.28f, 3.80f, 0.96f, 0.93f, 0.86f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        }

        // Rusticated Tuscan limestone perimeter walls topped with pitched curved terracotta pantile coping!
        val wallH = 1.22f
        val gateHalf = 2.85f
        fun wallSpanX(xA: Float, xB: Float, lz: Float) {
            val segs = max(1, ((xB - xA) / 4.8f).toInt())
            val step = (xB - xA) / segs
            for (i in 0 until segs) {
                val cx = xA + (i + 0.5f) * step
                val y = m.gy(cx, lz)
                m.addBox(MatId.STONE_LIGHT, cx, y - 0.14f, lz, step + 0.08f, 0.28f, 0.58f, 0.86f, 0.82f, 0.74f, 0.45f, CustomWorldMat.FORTRESS_PLINTH)
                m.addBox(MatId.STONE_LIGHT, cx, y + 0.12f, lz, step + 0.06f, wallH - 0.12f, 0.46f, 0.98f, 0.95f, 0.88f, 0.46f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
                m.addTaperedBox(MatId.ROOF_TERRACOTTA, cx, y + wallH, lz, step + 0.12f, 0.62f, step + 0.08f, 0.18f, 0.22f, 0.98f, 0.94f, 0.88f, 0.55f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE)
            }
        }
        fun wallSpanZ(zA: Float, zB: Float, lx: Float) {
            val segs = max(1, ((zB - zA) / 4.8f).toInt())
            val step = (zB - zA) / segs
            for (i in 0 until segs) {
                val cz = zA + (i + 0.5f) * step
                val y = m.gy(lx, cz)
                m.addBox(MatId.STONE_LIGHT, lx, y - 0.14f, cz, 0.58f, 0.28f, step + 0.08f, 0.86f, 0.82f, 0.74f, 0.45f, CustomWorldMat.FORTRESS_PLINTH)
                m.addBox(MatId.STONE_LIGHT, lx, y + 0.12f, cz, 0.46f, wallH - 0.12f, step + 0.06f, 0.98f, 0.95f, 0.88f, 0.46f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
                m.addTaperedBox(MatId.ROOF_TERRACOTTA, lx, y + wallH, cz, 0.62f, step + 0.12f, 0.18f, step + 0.08f, 0.22f, 0.98f, 0.94f, 0.88f, 0.55f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE)
            }
        }
        wallSpanX(-halfW, -gateHalf, -halfD); wallSpanX(gateHalf, halfW, -halfD)
        wallSpanX(-halfW, -gateHalf, halfD); wallSpanX(gateHalf, halfW, halfD)
        wallSpanZ(-halfD, halfD, -halfW); wallSpanZ(-halfD, halfD, halfW)

        // Corner lanterns & mid-wall terracotta urn planters with living alpha-cutout trailing foliage & lavender!
        val pierSpots = arrayOf(
            floatArrayOf(-halfW, -halfD), floatArrayOf(halfW, -halfD),
            floatArrayOf(-halfW, halfD), floatArrayOf(halfW, halfD),
            floatArrayOf(-11.5f, -halfD), floatArrayOf(11.5f, -halfD),
            floatArrayOf(-11.5f, halfD), floatArrayOf(11.5f, halfD),
            floatArrayOf(-halfW, 0f), floatArrayOf(halfW, 0f)
        )
        for (idx in pierSpots.indices) {
            val px = pierSpots[idx][0]; val pz = pierSpots[idx][1]
            val py = m.gy(px, pz)
            val isCorner = idx < 4
            val pH = if (isCorner) 2.05f else 1.65f
            m.addBox(MatId.STONE_LIGHT, px, py - 0.16f, pz, 1.02f, 0.34f, 1.02f, 0.88f, 0.84f, 0.76f, 0.5f, CustomWorldMat.FORTRESS_PLINTH)
            m.addBox(MatId.STONE_LIGHT, px, py + 0.16f, pz, 0.84f, pH - 0.16f, 0.84f, 0.98f, 0.95f, 0.88f, 0.5f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
            m.addTaperedBox(MatId.STONE_LIGHT, px, py + pH, pz, 0.98f, 0.98f, 0.88f, 0.88f, 0.18f, 0.98f, 0.96f, 0.90f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            if (isCorner) {
                m.addWroughtIronLantern(px, py + pH + 0.18f, pz, scale = 1.25f)
            } else {
                m.addCylinder(MatId.ROOF_TERRACOTTA, px, py + pH + 0.18f, pz, 0.18f, 0.28f, 0.22f, 8, 0.86f, 0.46f, 0.26f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE, capTop = false)
                m.addCylinder(MatId.ROOF_TERRACOTTA, px, py + pH + 0.40f, pz, 0.28f, 0.33f, 0.24f, 8, 0.92f, 0.50f, 0.28f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE)
                // Radiating living alpha-cutout foliage sprigs + lavender flower spikes
                for (k in 0 until 5) {
                    val a = k * (PI.toFloat() * 2f / 5f) + idx * 0.4f
                    m.addLeafBoughCard(
                        px, py + pH + 0.62f, pz,
                        cos(a), 0.36f, sin(a),
                        0.46f, 0.36f, sin(a) * 0.3f,
                        px, py + pH + 0.68f, pz,
                        isConifer = false, tileIdx = idx + k,
                        sr = 0.62f, sg = 0.88f, sb = 0.48f, innerAo = 0.72f, tipAo = 1.06f
                    )
                }
                for (lv in 0 until 3) {
                    val a = lv * (PI.toFloat() * 2f / 3f) + idx
                    m.addCylinder(MatId.CANVAS_COLOR, px + cos(a) * 0.10f, py + pH + 0.66f, pz + sin(a) * 0.10f, 0.045f, 0.015f, 0.30f, 5, 0.58f, 0.32f, 0.76f)
                }
            }
        }

        // Twin Grand Tuscan Stone Estate Gateways: North (linking West Suburb) & South (linking Grand Winery)
        buildTuscanGateArch(m, 0f, -halfD)
        buildTuscanGateArch(m, 0f, halfD)
    }

    /** Grand Tuscan stone voussoir archway with terracotta roof canopy, living climbing vines & sculpted grape medallion crest! */
    private fun buildTuscanGateArch(m: VineyardMeshBuilder, lx: Float, lz: Float) {
        val y = m.gy(lx, lz)
        val span = 2.85f
        val springY = y + 3.05f
        m.addShadowQuad(lx, lz, 4.1f, 1.55f)

        for (sx in floatArrayOf(-1f, 1f)) {
            val px = lx + sx * span
            m.addBox(MatId.STONE_LIGHT, px, y - 0.18f, lz, 1.38f, 0.48f, 1.38f, 0.86f, 0.82f, 0.74f, 0.45f, CustomWorldMat.FORTRESS_PLINTH)
            m.addBox(MatId.STONE_LIGHT, px, y + 0.30f, lz, 1.14f, 2.82f, 1.14f, 0.98f, 0.95f, 0.88f, 0.48f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
            m.addTaperedBox(MatId.STONE_LIGHT, px, y + 3.12f, lz, 1.36f, 1.36f, 1.24f, 1.24f, 0.24f, 0.98f, 0.96f, 0.90f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            val bZ = lz + (if (lz > 0f) 0.76f else -0.76f)
            m.addBeam(MatId.CANVAS_COLOR, px, y + 2.54f, lz, px, y + 2.60f, bZ, 0.032f, 0.026f, 5, 0.28f, 0.30f, 0.34f, CustomWorldMat.SMELTER_IRON)
            m.addWroughtIronLantern(px, y + 2.12f, bZ, scale = 0.95f)
            // Living climbing grapevine curling up each gate pier with alpha-cutout leaf sprays & hanging purple grapes!
            m.addBeam(MatId.TREE_BARK, px + sx * 0.45f, y + 0.1f, lz, px + sx * 0.52f, y + 3.25f, lz + 0.35f, 0.06f, 0.035f, 5, 0.54f, 0.40f, 0.26f)
            for (k in 0 until 4) {
                val a = k * 1.4f + sx
                m.addLeafBoughCard(
                    px + sx * 0.46f, y + 2.35f + k * 0.26f, lz + 0.32f,
                    sx * 0.5f + cos(a) * 0.4f, 0.35f, 0.72f,
                    0.68f, 0.56f, sin(a) * 0.4f,
                    px + sx * 0.40f, y + 2.75f, lz + 0.32f,
                    isConifer = false, tileIdx = k,
                    sr = 0.62f, sg = 0.88f, sb = 0.44f, innerAo = 0.68f, tipAo = 1.06f
                )
            }
            m.addHangingGrapeBunch(px + sx * 0.28f, y + 2.36f, lz + 0.48f, variety = if (sx > 0f) 0 else 1, scale = 0.95f)
        }

        val archInnerR = 2.28f
        val archOuterR = 2.86f
        val spandrelTopY = springY + archOuterR + 0.16f
        m.addTuscanStoneArch(lx, springY, lz, archInnerR, archOuterR, depth = 1.02f, segments = 12, spandrelTopY = spandrelTopY)

        val eaveY = spandrelTopY
        val ridgeY = eaveY + 1.18f
        val roofHW = 3.95f
        val roofHD = 1.05f
        m.addBox(MatId.STONE_LIGHT, lx, eaveY - 0.14f, lz, roofHW * 1.92f, 0.20f, 1.24f, 0.98f, 0.96f, 0.90f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        for (ri in -5..5) {
            m.addBox(MatId.TIMBER_DARK, lx + ri * 0.72f, eaveY - 0.02f, lz, 0.10f, 0.12f, roofHD * 1.92f, 0.48f, 0.34f, 0.20f)
        }
        m.addQuad(MatId.ROOF_TERRACOTTA, lx - roofHW, eaveY, lz + roofHD, lx + roofHW, eaveY, lz + roofHD, lx + roofHW, ridgeY, lz, lx - roofHW, ridgeY, lz, 0f, 0f, 4.4f, 1.4f, 1.00f, 0.96f, 0.90f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE)
        m.addQuad(MatId.ROOF_TERRACOTTA, lx + roofHW, eaveY, lz - roofHD, lx - roofHW, eaveY, lz - roofHD, lx - roofHW, ridgeY, lz, lx + roofHW, ridgeY, lz, 0f, 0f, 4.4f, 1.4f, 0.92f, 0.88f, 0.82f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE)
        m.addTri(MatId.WALL_CREAM, lx + roofHW - 0.14f, eaveY, lz + roofHD - 0.14f, lx + roofHW - 0.14f, eaveY, lz - roofHD + 0.14f, lx + roofHW - 0.14f, ridgeY, lz, 0f, 0f, 1f, 0f, 0.5f, 1f, 0.96f, 0.92f, 0.84f)
        m.addTri(MatId.WALL_CREAM, lx - roofHW + 0.14f, eaveY, lz - roofHD + 0.14f, lx - roofHW + 0.14f, eaveY, lz + roofHD - 0.14f, lx - roofHW + 0.14f, ridgeY, lz, 0f, 0f, 1f, 0f, 0.5f, 1f, 0.90f, 0.86f, 0.78f)
        m.addBeam(MatId.ROOF_TERRACOTTA, lx - roofHW - 0.08f, ridgeY + 0.04f, lz, lx + roofHW + 0.08f, ridgeY + 0.04f, lz, 0.12f, 0.12f, 7, 0.96f, 0.54f, 0.30f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE, capEnds = true)

        val signY = springY + archInnerR - 0.32f
        m.addBeam(MatId.CANVAS_COLOR, lx - 0.62f, springY + archInnerR, lz, lx - 0.62f, signY + 0.24f, lz, 0.024f, 0.024f, 4, 0.30f, 0.32f, 0.36f, CustomWorldMat.SMELTER_IRON)
        m.addBeam(MatId.CANVAS_COLOR, lx + 0.62f, springY + archInnerR, lz, lx + 0.62f, signY + 0.24f, lz, 0.024f, 0.024f, 4, 0.30f, 0.32f, 0.36f, CustomWorldMat.SMELTER_IRON)
        m.addBox(MatId.CANVAS_COLOR, lx, signY - 0.16f, lz, 1.54f, 0.44f, 0.12f, 1.02f, 0.88f, 0.38f, 0.8f, CustomWorldMat.RALLY_BRONZE_RELIEF)
        m.addHangingGrapeBunch(lx, signY + 0.14f, lz + 0.14f, variety = 0, scale = 0.85f)
        m.addHangingGrapeBunch(lx, signY + 0.14f, lz - 0.14f, variety = 0, scale = 0.85f)
    }

    /** 2. 2-Story Sunlit Tuscan-Anno Vintner's Villa & Wine Cellar Hall (NW) with photorealistic casement windows! */
    fun buildVintnersVilla(m: VineyardMeshBuilder) {
        val bx = -12.6f; val bz = -8.6f
        val by = m.gy(bx, bz)
        val w1 = 12.2f; val d1 = 9.2f
        val hw1 = w1 * 0.5f; val hd1 = d1 * 0.5f
        m.addShadowQuad(bx, bz, 7.6f, 6.2f)

        // Battered stone foundation plinth + rusticated Tuscan stone 1st-floor wine cellar hall
        m.addTaperedBox(MatId.STONE_LIGHT, bx, by - 0.22f, bz, w1 + 0.68f, d1 + 0.68f, w1 + 0.24f, d1 + 0.24f, 0.96f, 0.88f, 0.84f, 0.76f, 0.46f, CustomWorldMat.FORTRESS_PLINTH)
        m.addBox(MatId.STONE_LIGHT, bx, by + 0.72f, bz, w1, 3.06f, d1, 0.99f, 0.96f, 0.89f, 0.42f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
        for (sx in floatArrayOf(-1f, 1f)) {
            for (sz in floatArrayOf(-1f, 1f)) {
                for (q in 0 until 6) {
                    val qy = by + 0.82f + q * 0.48f
                    val qw = if (q % 2 == 0) 0.58f else 0.36f
                    val qd = if (q % 2 == 0) 0.36f else 0.58f
                    m.addBox(MatId.STONE_LIGHT, bx + sx * (hw1 - qw * 0.38f), qy, bz + sz * (hd1 - qd * 0.38f), qw, 0.40f, qd, 0.98f, 0.95f, 0.88f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
                }
            }
        }
        m.addBox(MatId.STONE_LIGHT, bx, by + 3.66f, bz, w1 + 0.44f, 0.24f, d1 + 0.44f, 0.98f, 0.95f, 0.88f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)

        // Recessed Arched Tuscan Voussoir Wine-Cellar Portal facing South Courtyard + Double Iron-Strapped Oak Doors!
        val doorX = bx - 1.65f; val doorZ = bz + hd1
        m.addBox(MatId.STONE_LIGHT, doorX, by + 0.04f, doorZ + 0.44f, 2.95f, 0.34f, 0.92f, 0.92f, 0.89f, 0.82f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.STONE_LIGHT, doorX, by + 0.38f, doorZ + 0.24f, 2.65f, 0.34f, 0.52f, 0.96f, 0.93f, 0.86f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.TIMBER_DARK, doorX, by + 0.72f, doorZ + 0.02f, 2.16f, 2.38f, 0.22f, 0.44f, 0.28f, 0.16f, 0.65f)
        m.addBox(MatId.TIMBER_DARK, doorX, by + 0.72f, doorZ + 0.14f, 0.10f, 2.38f, 0.08f, 0.26f, 0.16f, 0.09f)
        for (hy in floatArrayOf(1.18f, 2.34f)) {
            m.addBox(MatId.CANVAS_COLOR, doorX - 0.62f, by + hy, doorZ + 0.15f, 0.78f, 0.09f, 0.06f, 0.30f, 0.32f, 0.36f, 0.8f, CustomWorldMat.SMELTER_IRON)
            m.addBox(MatId.CANVAS_COLOR, doorX + 0.62f, by + hy, doorZ + 0.15f, 0.78f, 0.09f, 0.06f, 0.30f, 0.32f, 0.36f, 0.8f, CustomWorldMat.SMELTER_IRON)
        }
        m.addSphere(MatId.CANVAS_COLOR, doorX - 0.22f, by + 1.72f, doorZ + 0.18f, 0.08f, 0.08f, 0.06f, 4, 6, 1.02f, 0.86f, 0.36f, CustomWorldMat.RALLY_BRONZE_RELIEF)
        m.addSphere(MatId.CANVAS_COLOR, doorX + 0.22f, by + 1.72f, doorZ + 0.18f, 0.08f, 0.08f, 0.06f, 4, 6, 1.02f, 0.86f, 0.36f, CustomWorldMat.RALLY_BRONZE_RELIEF)
        m.addTuscanStoneArch(doorX, by + 2.08f, doorZ + 0.06f, innerR = 1.06f, outerR = 1.44f, depth = 0.42f, segments = 10)
        // Ground-floor realistic recessed stone-framed casement windows (South-East & East)
        for (wxOff in floatArrayOf(2.2f, 4.4f)) {
            addRealisticCasementWindowZ(m, bx + wxOff, by + 1.66f, doorZ + 0.02f, facingZ = 1f, hasFlowerBox = false, w = 1.06f, h = 1.24f)
        }

        // Overhanging 2nd Floor: Warm Sunlit Cream Stucco + Carved Oak Corbels + Classic Anno Half-Timbering!
        val w2 = 12.7f; val d2 = 9.7f
        val hw2 = w2 * 0.5f; val hd2 = d2 * 0.5f
        val y2 = by + 3.88f; val h2 = 2.98f
        m.addBox(MatId.WALL_CREAM, bx, y2, bz, w2, h2, d2, 0.98f, 0.94f, 0.84f, 0.40f)
        for (cxOff in floatArrayOf(-5.6f, -2.8f, 0f, 2.8f, 5.6f)) {
            m.addBeam(MatId.TIMBER_DARK, bx + cxOff, by + 3.32f, bz + hd1, bx + cxOff, y2 + 0.04f, bz + hd2, 0.11f, 0.11f, 5, 0.46f, 0.32f, 0.18f)
            m.addBeam(MatId.TIMBER_DARK, bx + cxOff, by + 3.32f, bz - hd1, bx + cxOff, y2 + 0.04f, bz - hd2, 0.11f, 0.11f, 5, 0.46f, 0.32f, 0.18f)
        }
        for (sz in floatArrayOf(-hd2 - 0.05f, hd2 + 0.05f)) {
            m.addBox(MatId.TIMBER_DARK, bx, y2 - 0.04f, bz + sz, w2 + 0.16f, 0.22f, 0.18f, 0.44f, 0.30f, 0.18f)
            m.addBox(MatId.TIMBER_DARK, bx, y2 + h2 - 0.18f, bz + sz, w2 + 0.16f, 0.22f, 0.18f, 0.44f, 0.30f, 0.18f)
            for (tx in floatArrayOf(-hw2, -3.15f, 0f, 3.15f, hw2)) {
                m.addBox(MatId.TIMBER_DARK, bx + tx, y2, bz + sz, 0.22f, h2, 0.16f, 0.44f, 0.30f, 0.18f)
            }
            m.addBeam(MatId.TIMBER_DARK, bx - hw2 + 0.1f, y2 + 0.15f, bz + sz, bx - hw2 + 1.15f, y2 + h2 - 0.15f, bz + sz, 0.08f, 0.08f, 5, 0.46f, 0.32f, 0.18f)
            m.addBeam(MatId.TIMBER_DARK, bx + hw2 - 0.1f, y2 + 0.15f, bz + sz, bx + hw2 - 1.15f, y2 + h2 - 0.15f, bz + sz, 0.08f, 0.08f, 5, 0.46f, 0.32f, 0.18f)
        }
        for (sx in floatArrayOf(-hw2 - 0.05f, hw2 + 0.05f)) {
            m.addBox(MatId.TIMBER_DARK, bx + sx, y2 - 0.04f, bz, 0.18f, 0.22f, d2 + 0.16f, 0.44f, 0.30f, 0.18f)
            m.addBox(MatId.TIMBER_DARK, bx + sx, y2 + h2 - 0.18f, bz, 0.18f, 0.22f, d2 + 0.16f, 0.44f, 0.30f, 0.18f)
            for (tz in floatArrayOf(-hd2, -1.65f, 1.65f, hd2)) {
                m.addBox(MatId.TIMBER_DARK, bx + sx, y2, bz + tz, 0.16f, h2, 0.22f, 0.44f, 0.30f, 0.18f)
            }
        }

        // Photorealistic 6-pane sky-reflective recessed European casement windows with louvered shutters & living geranium boxes!
        for (wxOff in floatArrayOf(-4.5f, -1.55f, 1.55f, 4.5f)) {
            addRealisticCasementWindowZ(m, bx + wxOff, y2 + 0.84f, bz + hd2 + 0.02f, facingZ = 1f, hasFlowerBox = true)
            addRealisticCasementWindowZ(m, bx + wxOff, y2 + 0.84f, bz - hd2 - 0.02f, facingZ = -1f, hasFlowerBox = false)
        }
        // Matching realistic recessed French-style casement windows on East & West facades!
        addRealisticCasementWindowX(m, bx + hw2 + 0.02f, y2 + 0.84f, bz, facingX = 1f, w = 1.32f, h = 1.62f)
        addRealisticCasementWindowX(m, bx - hw2 - 0.02f, y2 + 0.84f, bz, facingX = -1f, w = 1.18f, h = 1.44f)

        // Charming East Timber Grape-Drying Balcony overlooking the 8 sunlit vineyard rows!
        val balX = bx + hw2 + 0.72f
        m.addBox(MatId.TIMBER_BARN, balX, y2 - 0.04f, bz, 1.48f, 0.16f, 5.2f, 0.66f, 0.48f, 0.28f)
        for (tz in floatArrayOf(-2.2f, 0f, 2.2f)) {
            m.addBeam(MatId.TIMBER_DARK, bx + hw1, by + 2.82f, bz + tz, balX + 0.62f, y2 - 0.02f, bz + tz, 0.09f, 0.09f, 5, 0.46f, 0.32f, 0.18f)
        }
        m.addBox(MatId.TIMBER_DARK, balX + 0.66f, y2 + 0.96f, bz, 0.12f, 0.12f, 5.24f, 0.46f, 0.32f, 0.18f)
        for (bi in -5..5) {
            m.addBox(MatId.TIMBER_BARN, balX + 0.66f, y2 + 0.10f, bz + bi * 0.48f, 0.08f, 0.88f, 0.08f, 0.64f, 0.46f, 0.28f)
        }
        for (gi in -2..2) {
            m.addHangingGrapeBunch(balX + 0.74f, y2 + 0.90f, bz + gi * 0.92f, variety = if (gi % 2 == 0) 2 else 0, scale = 0.82f)
        }

        // Steep Mediterranean Curved Terracotta Barrel-Tile Gable Roof (VINEYARD_TERRACOTTA_TILE PBR!) + Exposed Eave Rafters!
        val roofY = y2 + h2 - 0.04f
        val roofW = 13.8f; val roofD = 11.2f; val ridgeH = 3.85f
        val rHW = roofW * 0.5f; val rHD = roofD * 0.5f; val topY = roofY + ridgeH
        for (ri in -7..7) {
            val rx = bx + ri * 0.92f
            m.addBeam(MatId.TIMBER_DARK, rx, roofY - 0.16f, bz + rHD - 0.08f, rx, roofY + 0.45f, bz + hd2 - 0.2f, 0.075f, 0.075f, 5, 0.44f, 0.30f, 0.18f)
            m.addBeam(MatId.TIMBER_DARK, rx, roofY - 0.16f, bz - rHD + 0.08f, rx, roofY + 0.45f, bz - hd2 + 0.2f, 0.075f, 0.075f, 5, 0.44f, 0.30f, 0.18f)
        }
        m.addQuad(MatId.ROOF_TERRACOTTA, bx - rHW, roofY, bz + rHD, bx + rHW, roofY, bz + rHD, bx + rHW, topY, bz, bx - rHW, topY, bz, 0f, 0f, 6.4f, 3.2f, 1.00f, 0.96f, 0.90f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE)
        m.addQuad(MatId.ROOF_TERRACOTTA, bx + rHW, roofY, bz - rHD, bx - rHW, roofY, bz - rHD, bx - rHW, topY, bz, bx + rHW, topY, bz, 0f, 0f, 6.4f, 3.2f, 0.92f, 0.88f, 0.82f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE)
        m.addTri(MatId.WALL_CREAM, bx + hw2, roofY, bz + hd2, bx + hw2, roofY, bz - hd2, bx + hw2, topY, bz, 0f, 0f, 1f, 0f, 0.5f, 1f, 0.97f, 0.93f, 0.84f)
        m.addTri(MatId.WALL_CREAM, bx - hw2, roofY, bz - hd2, bx - hw2, roofY, bz + hd2, bx - hw2, topY, bz, 0f, 0f, 1f, 0f, 0.5f, 1f, 0.91f, 0.87f, 0.78f)
        // Attic gable casement windows on East & West gable peaks
        addRealisticCasementWindowX(m, bx + hw2 + 0.02f, roofY + 0.85f, bz, facingX = 1f, w = 0.96f, h = 1.06f)
        addRealisticCasementWindowX(m, bx - hw2 - 0.02f, roofY + 0.85f, bz, facingX = -1f, w = 0.96f, h = 1.06f)
        for (sx in floatArrayOf(-rHW, rHW)) {
            m.addBeam(MatId.TIMBER_DARK, bx + sx, roofY, bz + rHD, bx + sx, topY + 0.06f, bz, 0.11f, 0.11f, 5, 0.42f, 0.28f, 0.16f)
            m.addBeam(MatId.TIMBER_DARK, bx + sx, roofY, bz - rHD, bx + sx, topY + 0.06f, bz, 0.11f, 0.11f, 5, 0.42f, 0.28f, 0.16f)
        }
        m.addBeam(MatId.ROOF_TERRACOTTA, bx - rHW - 0.10f, topY + 0.06f, bz, bx + rHW + 0.10f, topY + 0.06f, bz, 0.16f, 0.16f, 7, 0.96f, 0.54f, 0.30f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE, capEnds = true)

        // Charming Terracotta-Roofed Attic Hoist Dormer (South Slope) with Wooden Pulley Beam & Hanging Grape Basket!
        val dmX = bx + 0.2f; val dmZ = bz + 3.15f; val dmY = roofY + 1.05f
        m.addBox(MatId.WALL_CREAM, dmX, dmY, dmZ, 2.35f, 1.85f, 2.25f, 0.97f, 0.93f, 0.84f)
        m.addBox(MatId.TIMBER_DARK, dmX, dmY + 0.12f, dmZ + 1.16f, 1.25f, 1.48f, 0.16f, 0.40f, 0.26f, 0.15f)
        val dTop = dmY + 2.68f
        m.addQuad(MatId.ROOF_TERRACOTTA, dmX - 1.48f, dmY + 1.78f, dmZ - 1.25f, dmX - 1.48f, dmY + 1.78f, dmZ + 1.48f, dmX, dTop, dmZ + 1.48f, dmX, dTop, dmZ - 1.25f, 0f, 0f, 1.8f, 1.3f, 0.96f, 0.92f, 0.86f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE)
        m.addQuad(MatId.ROOF_TERRACOTTA, dmX + 1.48f, dmY + 1.78f, dmZ + 1.48f, dmX + 1.48f, dmY + 1.78f, dmZ - 1.25f, dmX, dTop, dmZ - 1.25f, dmX, dTop, dmZ + 1.48f, 0f, 0f, 1.8f, 1.3f, 1.00f, 0.96f, 0.90f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE)
        m.addTri(MatId.WALL_CREAM, dmX - 1.22f, dmY + 1.82f, dmZ + 1.14f, dmX + 1.22f, dmY + 1.82f, dmZ + 1.14f, dmX, dTop, dmZ + 1.14f, 0f, 0f, 1f, 0f, 0.5f, 1f, 0.98f, 0.94f, 0.85f)
        m.addBeam(MatId.TIMBER_DARK, dmX, dTop - 0.22f, dmZ + 0.6f, dmX, dTop - 0.22f, dmZ + 2.28f, 0.085f, 0.072f, 6, 0.44f, 0.30f, 0.18f, capEnds = true)
        m.addBeam(MatId.CANVAS_COLOR, dmX, dTop - 0.28f, dmZ + 2.12f, dmX, by + 5.25f, dmZ + 2.12f, 0.022f, 0.022f, 4, 0.82f, 0.72f, 0.52f)
        m.addWickerGrapeBasket(dmX, by + 4.72f, dmZ + 2.12f, scale = 0.78f, variety = 0)

        // Tall Tapered Tuscan Stone Chimney with Limestone Molded Cap & Twin Terracotta Chimney Pots!
        val chX = bx + 3.85f; val chZ = bz - 2.15f
        m.addTaperedBox(MatId.STONE_LIGHT, chX, by + 7.2f, chZ, 1.42f, 1.42f, 1.14f, 1.14f, 4.25f, 0.96f, 0.93f, 0.86f, 0.50f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
        m.addBox(MatId.STONE_LIGHT, chX, by + 11.42f, chZ, 1.46f, 0.26f, 1.46f, 0.98f, 0.95f, 0.88f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        m.addCylinder(MatId.ROOF_TERRACOTTA, chX - 0.28f, by + 11.68f, chZ, 0.18f, 0.14f, 0.58f, 8, 0.90f, 0.48f, 0.28f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE)
        m.addCylinder(MatId.ROOF_TERRACOTTA, chX + 0.28f, by + 11.68f, chZ, 0.18f, 0.14f, 0.58f, 8, 0.88f, 0.46f, 0.26f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE)

        // Wrought-iron hanging Vintner's Estate Sign on SE corner with gilded grape-and-goblet medallion!
        val sX = bx + hw1 + 0.06f; val sZ = bz + hd1 - 0.35f; val sY = by + 3.28f
        m.addBeam(MatId.CANVAS_COLOR, sX, sY, sZ, sX + 1.25f, sY, sZ, 0.032f, 0.026f, 5, 0.30f, 0.32f, 0.36f, CustomWorldMat.SMELTER_IRON)
        m.addBeam(MatId.CANVAS_COLOR, sX, sY - 0.48f, sZ, sX + 0.92f, sY, sZ, 0.022f, 0.022f, 4, 0.30f, 0.32f, 0.36f, CustomWorldMat.SMELTER_IRON)
        m.addBox(MatId.CANVAS_COLOR, sX + 0.72f, sY - 0.72f, sZ, 0.82f, 0.64f, 0.08f, 1.02f, 0.88f, 0.38f, 0.9f, CustomWorldMat.RALLY_BRONZE_RELIEF)
        m.addHangingGrapeBunch(sX + 0.72f, sY - 0.26f, sZ + 0.09f, variety = 0, scale = 0.62f)
    }

    /**
     * Photorealistic 6-pane European casement window facing +Z or -Z:
     * Carved limestone sill & keystone lintel, recessed dark timber jambs, sky-reflective gradient
     * glass with crisp sunlit diagonal reflection, parted cream interior curtains, white-painted
     * 6-pane sash muntins, louvered olive-green wooden shutters with iron hinges & living geranium box!
     */
    private fun addRealisticCasementWindowZ(
        m: VineyardMeshBuilder,
        wx: Float, wy: Float, wz: Float,
        facingZ: Float,
        hasFlowerBox: Boolean,
        w: Float = 1.18f, h: Float = 1.44f
    ) {
        val s = facingZ
        val hw = w * 0.5f
        // 1. Carved Tuscan limestone projecting sill + twin stone sill brackets + stepped lintel & keystone!
        m.addBox(MatId.STONE_LIGHT, wx, wy - 0.14f, wz + s * 0.12f, w + 0.38f, 0.14f, 0.28f, 0.98f, 0.95f, 0.88f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.STONE_LIGHT, wx - hw + 0.06f, wy - 0.26f, wz + s * 0.11f, 0.16f, 0.14f, 0.22f, 0.92f, 0.89f, 0.82f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.STONE_LIGHT, wx + hw - 0.06f, wy - 0.26f, wz + s * 0.11f, 0.16f, 0.14f, 0.22f, 0.92f, 0.89f, 0.82f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.STONE_LIGHT, wx, wy + h + 0.04f, wz + s * 0.10f, w + 0.42f, 0.18f, 0.24f, 0.98f, 0.95f, 0.88f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
        m.addTaperedBox(MatId.STONE_LIGHT, wx, wy + h + 0.02f, wz + s * 0.14f, 0.24f, 0.26f, 0.34f, 0.28f, 0.24f, 1.00f, 0.97f, 0.90f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)

        // 2. Deep recessed dark-oak outer window box frame (4 sides enclosing recessed glass plane)
        val frameD = 0.14f
        m.addBox(MatId.TIMBER_DARK, wx - hw - 0.04f, wy, wz + s * 0.06f, 0.10f, h + 0.04f, frameD, 0.38f, 0.26f, 0.16f)
        m.addBox(MatId.TIMBER_DARK, wx + hw + 0.04f, wy, wz + s * 0.06f, 0.10f, h + 0.04f, frameD, 0.38f, 0.26f, 0.16f)
        m.addBox(MatId.TIMBER_DARK, wx, wy + h - 0.04f, wz + s * 0.06f, w + 0.16f, 0.10f, frameD, 0.38f, 0.26f, 0.16f)
        m.addBox(MatId.TIMBER_DARK, wx, wy, wz + s * 0.06f, w + 0.16f, 0.08f, frameD, 0.38f, 0.26f, 0.16f)

        // 3. Recessed Sky-Reflective Architectural Glass Pane (clean MatId.CANVAS_COLOR, CustomWorldMat.NONE — zero lava!)
        val gZ = wz + s * 0.045f
        val gHw = hw - 0.03f; val gY0 = wy + 0.06f; val gY1 = wy + h - 0.05f
        if (s > 0f) {
            m.addGradientQuad(
                MatId.CANVAS_COLOR,
                wx - gHw, gY0, gZ, wx + gHw, gY0, gZ, wx + gHw, gY1, gZ, wx - gHw, gY1, gZ,
                0.18f, 0.26f, 0.35f, 0.54f, 0.67f, 0.78f
            )
            // Soft parted warm cream interior curtains peeking inside top corners behind glass
            m.addTri(MatId.CANVAS_COLOR, wx - gHw, gY1, gZ + 0.012f, wx - gHw + w * 0.30f, gY1, gZ + 0.012f, wx - gHw, gY0 + h * 0.34f, gZ + 0.012f, 0f, 0f, 1f, 0f, 0f, 1f, 0.86f, 0.82f, 0.72f)
            m.addTri(MatId.CANVAS_COLOR, wx + gHw - w * 0.30f, gY1, gZ + 0.012f, wx + gHw, gY1, gZ + 0.012f, wx + gHw, gY0 + h * 0.34f, gZ + 0.012f, 0f, 0f, 1f, 0f, 1f, 1f, 0.86f, 0.82f, 0.72f)
            // Crisp diagonal sunlit sky reflection glint across upper glass panes
            m.addQuad(
                MatId.CANVAS_COLOR,
                wx - gHw * 0.55f, gY0 + h * 0.35f, gZ + 0.016f,
                wx - gHw * 0.20f, gY0 + h * 0.35f, gZ + 0.016f,
                wx + gHw * 0.45f, gY1 - 0.08f, gZ + 0.016f,
                wx + gHw * 0.12f, gY1 - 0.08f, gZ + 0.016f,
                0f, 0f, 1f, 1f, 0.82f, 0.90f, 0.96f
            )
        } else {
            m.addGradientQuad(
                MatId.CANVAS_COLOR,
                wx + gHw, gY0, gZ, wx - gHw, gY0, gZ, wx - gHw, gY1, gZ, wx + gHw, gY1, gZ,
                0.18f, 0.26f, 0.35f, 0.50f, 0.63f, 0.74f
            )
        }

        // 4. Crisp Warm-Ivory Painted 6-Pane European Window Sash & Muntin Bars (2 cols x 3 rows)
        val mZ = wz + s * 0.085f
        m.addBox(MatId.CANVAS_COLOR, wx, wy + 0.05f, mZ, 0.065f, h - 0.08f, 0.045f, 0.94f, 0.91f, 0.84f)
        m.addBox(MatId.CANVAS_COLOR, wx, wy + h * 0.36f, mZ, w - 0.04f, 0.055f, 0.045f, 0.94f, 0.91f, 0.84f)
        m.addBox(MatId.CANVAS_COLOR, wx, wy + h * 0.68f, mZ, w - 0.04f, 0.055f, 0.045f, 0.94f, 0.91f, 0.84f)

        // 5. Real Framed Olive-Green Louvered Wooden Shutters with Individual Louver Slats & Forged-Iron Hinges!
        val shW = w * 0.45f
        for (side in floatArrayOf(-1f, 1f)) {
            val shX = wx + side * (hw + 0.08f + shW * 0.5f)
            val shZ = wz + s * 0.09f
            // Outer dark olive shutter frame backing + raised rails
            m.addBox(MatId.TIMBER_BARN, shX, wy + 0.02f, shZ, shW, h, 0.06f, 0.24f, 0.40f, 0.25f)
            // 5 Horizontal louvered wooden slats creating crisp shutter shadow rhythm
            for (sl in 0 until 5) {
                val slY = wy + 0.14f + sl * ((h - 0.26f) / 4.2f)
                m.addBox(MatId.TIMBER_BARN, shX, slY, shZ + s * 0.032f, shW - 0.12f, 0.09f, 0.035f, 0.36f, 0.56f, 0.34f)
            }
            // Twin forged-iron shutter hinges attaching shutter to window jamb
            for (hy in floatArrayOf(0.24f, h - 0.28f)) {
                m.addBox(MatId.CANVAS_COLOR, wx + side * (hw + 0.10f), wy + hy, shZ + s * 0.042f, 0.20f, 0.055f, 0.03f, 0.26f, 0.28f, 0.32f, 0.8f, CustomWorldMat.SMELTER_IRON)
            }
        }

        // 6. Terracotta Windowsill Flower Box with Living Alpha-Cutout Foliage Sprigs & Crimson Geraniums!
        if (hasFlowerBox) {
            val fbZ = wz + s * 0.20f
            m.addTaperedBox(MatId.ROOF_TERRACOTTA, wx, wy - 0.22f, fbZ, w * 0.86f, 0.24f, w * 0.96f, 0.30f, 0.24f, 0.90f, 0.48f, 0.28f, 0.6f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE)
            for (fi in -2..2) {
                val fx = wx + fi * (w * 0.19f)
                m.addLeafBoughCard(
                    fx, wy + 0.02f, fbZ,
                    fi * 0.15f, 0.48f, s * 0.75f,
                    0.34f, 0.28f, fi * 0.25f,
                    fx, wy + 0.08f, fbZ,
                    isConifer = false, tileIdx = fi + 4,
                    sr = 0.62f, sg = 0.90f, sb = 0.46f, innerAo = 0.76f, tipAo = 1.06f
                )
                m.addSphere(MatId.CANVAS_COLOR, fx + 0.02f, wy + 0.14f, fbZ + s * 0.06f, 0.072f, 0.068f, 0.072f, 3, 5, 0.92f, 0.17f, 0.22f)
            }
        }
    }

    /** Photorealistic 6-pane European casement window facing +X or -X (for Villa East/West walls & attic gables). */
    private fun addRealisticCasementWindowX(
        m: VineyardMeshBuilder,
        wx: Float, wy: Float, wz: Float,
        facingX: Float,
        w: Float = 1.18f, h: Float = 1.44f
    ) {
        val s = facingX
        val hw = w * 0.5f
        m.addBox(MatId.STONE_LIGHT, wx + s * 0.11f, wy - 0.13f, wz, 0.26f, 0.13f, w + 0.36f, 0.98f, 0.95f, 0.88f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.STONE_LIGHT, wx + s * 0.09f, wy + h + 0.04f, wz, 0.22f, 0.16f, w + 0.38f, 0.98f, 0.95f, 0.88f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.TIMBER_DARK, wx + s * 0.05f, wy, wz - hw - 0.04f, 0.13f, h + 0.04f, 0.10f, 0.38f, 0.26f, 0.16f)
        m.addBox(MatId.TIMBER_DARK, wx + s * 0.05f, wy, wz + hw + 0.04f, 0.13f, h + 0.04f, 0.10f, 0.38f, 0.26f, 0.16f)
        m.addBox(MatId.TIMBER_DARK, wx + s * 0.05f, wy + h - 0.04f, wz, 0.13f, 0.10f, w + 0.16f, 0.38f, 0.26f, 0.16f)
        m.addBox(MatId.TIMBER_DARK, wx + s * 0.05f, wy, wz, 0.13f, 0.08f, w + 0.16f, 0.38f, 0.26f, 0.16f)
        val gX = wx + s * 0.045f; val gHw = hw - 0.03f; val gY0 = wy + 0.06f; val gY1 = wy + h - 0.05f
        if (s > 0f) {
            m.addGradientQuad(MatId.CANVAS_COLOR, gX, gY0, wz + gHw, gX, gY0, wz - gHw, gX, gY1, wz - gHw, gX, gY1, wz + gHw, 0.18f, 0.26f, 0.35f, 0.54f, 0.67f, 0.78f)
        } else {
            m.addGradientQuad(MatId.CANVAS_COLOR, gX, gY0, wz - gHw, gX, gY0, wz + gHw, gX, gY1, wz + gHw, gX, gY1, wz - gHw, 0.18f, 0.26f, 0.35f, 0.52f, 0.65f, 0.76f)
        }
        val mX = wx + s * 0.082f
        m.addBox(MatId.CANVAS_COLOR, mX, wy + 0.05f, wz, 0.045f, h - 0.08f, 0.065f, 0.94f, 0.91f, 0.84f)
        m.addBox(MatId.CANVAS_COLOR, mX, wy + h * 0.50f, wz, 0.045f, 0.055f, w - 0.04f, 0.94f, 0.91f, 0.84f)
        val shW = w * 0.42f
        for (side in floatArrayOf(-1f, 1f)) {
            m.addBox(MatId.TIMBER_BARN, wx + s * 0.085f, wy + 0.02f, wz + side * (hw + 0.08f + shW * 0.5f), 0.06f, h, shW, 0.28f, 0.46f, 0.28f)
        }
    }

    /** 3. Shaded Living-Leaf Climbing Grapevine Pergola Veranda, Sorting Tables, Treading Tub & Oak Barrels. */
    fun buildVinePergolaAndSortingStation(m: VineyardMeshBuilder) {
        val pCx = -12.6f; val pCz = -0.8f
        val py = m.gy(pCx, pCz)
        m.addShadowQuad(pCx, pCz, 6.5f, 3.0f)

        val postXs = floatArrayOf(-5.6f, -1.8f, 2.0f, 5.6f)
        for (pxOff in postXs) {
            val px = pCx + pxOff; val pz = pCz + 2.45f
            val y = m.gy(px, pz)
            m.addTaperedBox(MatId.STONE_LIGHT, px, y - 0.08f, pz, 0.56f, 0.56f, 0.42f, 0.42f, 0.56f, 0.96f, 0.93f, 0.86f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            m.addBox(MatId.TIMBER_DARK, px, y + 0.46f, pz, 0.26f, 2.68f, 0.26f, 0.48f, 0.34f, 0.20f)
            m.addBeam(MatId.TIMBER_DARK, px, y + 2.38f, pz, px - 0.65f, y + 3.02f, pz, 0.068f, 0.068f, 5, 0.46f, 0.32f, 0.18f)
            m.addBeam(MatId.TIMBER_DARK, px, y + 2.38f, pz, px + 0.65f, y + 3.02f, pz, 0.068f, 0.068f, 5, 0.46f, 0.32f, 0.18f)
            m.addBeam(MatId.TIMBER_DARK, px, y + 2.38f, pz, px, y + 3.02f, pz - 0.72f, 0.068f, 0.068f, 5, 0.46f, 0.32f, 0.18f)
            m.addBeam(MatId.TREE_BARK, px + 0.18f, y + 0.45f, pz + 0.10f, px - 0.14f, y + 1.85f, pz - 0.14f, 0.06f, 0.045f, 5, 0.52f, 0.38f, 0.24f)
            m.addBeam(MatId.TREE_BARK, px - 0.14f, y + 1.85f, pz - 0.14f, px + 0.12f, y + 3.15f, pz + 0.08f, 0.045f, 0.032f, 5, 0.52f, 0.38f, 0.24f)
        }
        m.addBox(MatId.TIMBER_DARK, pCx, py + 3.02f, pCz + 2.45f, 12.1f, 0.26f, 0.28f, 0.46f, 0.32f, 0.18f)
        for (lxOff in floatArrayOf(-3.7f, 0.1f, 3.8f)) {
            val lpx = pCx + lxOff; val lpz = pCz + 2.45f
            m.addBeam(MatId.CANVAS_COLOR, lpx, py + 3.00f, lpz, lpx, py + 2.66f, lpz, 0.018f, 0.018f, 4, 0.28f, 0.30f, 0.34f, CustomWorldMat.SMELTER_IRON)
            m.addWroughtIronLantern(lpx, py + 2.22f, lpz, scale = 0.88f)
        }

        // 13 Slatted oak rafters blanketed in living alpha-cutout grapevine bough sprays + hanging multi-berry grape clusters!
        for (ri in -6..6) {
            val rx = pCx + ri * 0.94f
            m.addBox(MatId.TIMBER_BARN, rx, py + 3.24f, pCz + 0.12f, 0.12f, 0.15f, 5.45f, 0.58f, 0.42f, 0.24f)
            if (ri % 2 == 0) {
                // Compact leafy shade layer + airy radiating living alpha-cutout vine sprays (zero bulbous clay clouds!)
                m.addSphere(MatId.TREE_LEAVES, rx, py + 3.44f, pCz + 0.72f, 0.68f, 0.18f, 1.15f, 3, 6, 0.88f, 0.98f, 0.82f, CustomWorldMat.VINEYARD_GRAPE_FOLIAGE, uvRepeat = 2.4f)
                for (k in 0 until 4) {
                    val a = k * (PI.toFloat() * 0.5f) + ri * 0.55f
                    m.addLeafBoughCard(
                        rx, py + 3.44f, pCz + 0.55f + (k % 2 - 0.5f) * 1.4f,
                        cos(a) * 0.85f, 0.22f, sin(a) * 0.95f,
                        1.18f, 0.92f, sin(a * 1.7f) * 0.35f,
                        rx, py + 3.42f, pCz + 0.5f,
                        isConifer = false, tileIdx = ri + k + 8,
                        sr = 0.64f, sg = 0.90f, sb = 0.44f, innerAo = 0.68f, tipAo = 1.08f
                    )
                }
                m.addHangingGrapeBunch(rx + 0.16f, py + 3.18f, pCz + 1.52f, variety = (ri + 6) / 2, scale = 1.05f)
                m.addHangingGrapeBunch(rx - 0.22f, py + 3.18f, pCz - 0.18f, variety = ((ri + 6) / 2 + 1), scale = 0.92f)
            }
        }

        // Two heavy oak harvest sorting trestle tables laden with overflowing grape baskets
        for (txOff in floatArrayOf(-3.4f, 2.4f)) {
            val tx = pCx + txOff; val tz = pCz + 0.28f
            val ty = m.gy(tx, tz)
            m.addBox(MatId.TIMBER_BARN, tx, ty + 0.84f, tz, 3.28f, 0.14f, 1.38f, 0.74f, 0.56f, 0.36f, 0.55f)
            m.addBox(MatId.TIMBER_DARK, tx, ty + 0.74f, tz, 2.95f, 0.10f, 1.12f, 0.54f, 0.38f, 0.22f)
            for (lxOff in floatArrayOf(-1.34f, 1.34f)) {
                m.addBox(MatId.TIMBER_DARK, tx + lxOff, ty, tz - 0.48f, 0.14f, 0.84f, 0.14f, 0.48f, 0.34f, 0.20f)
                m.addBox(MatId.TIMBER_DARK, tx + lxOff, ty, tz + 0.48f, 0.14f, 0.84f, 0.14f, 0.48f, 0.34f, 0.20f)
                m.addBox(MatId.TIMBER_DARK, tx + lxOff, ty + 0.24f, tz, 0.12f, 0.10f, 1.06f, 0.50f, 0.36f, 0.20f)
            }
            m.addBox(MatId.TIMBER_DARK, tx, ty + 0.26f, tz, 2.75f, 0.10f, 0.12f, 0.50f, 0.36f, 0.20f)
            m.addWickerGrapeBasket(tx - 0.92f, ty + 0.98f, tz - 0.04f, scale = 0.86f, variety = 0)
            m.addWickerGrapeBasket(tx + 0.05f, ty + 0.98f, tz + 0.08f, scale = 0.94f, variety = 1)
            m.addWickerGrapeBasket(tx + 0.98f, ty + 0.98f, tz - 0.08f, scale = 0.84f, variety = 2)
        }

        // Traditional Staved Oak Grape-Treading Tub & 3 Banded Oak Wine Barrels flanking the pergola
        val tubX = pCx - 6.65f; val tubZ = pCz + 0.45f
        val tubY = m.gy(tubX, tubZ)
        m.addCylinder(MatId.TIMBER_DARK, tubX, tubY, tubZ, 0.78f, 0.88f, 0.72f, 12, 0.74f, 0.54f, 0.34f, capTop = false)
        m.addCylinder(MatId.CANVAS_COLOR, tubX, tubY + 0.16f, tubZ, 0.83f, 0.84f, 0.06f, 12, 0.32f, 0.34f, 0.38f, CustomWorldMat.SMELTER_IRON, capTop = false)
        m.addCylinder(MatId.CANVAS_COLOR, tubX, tubY + 0.56f, tubZ, 0.88f, 0.89f, 0.06f, 12, 0.32f, 0.34f, 0.38f, CustomWorldMat.SMELTER_IRON, capTop = false)
        m.addCylinder(MatId.CANVAS_COLOR, tubX, tubY + 0.56f, tubZ, 0.76f, 0.78f, 0.08f, 12, 0.42f, 0.12f, 0.44f)
        for (bSpot in arrayOf(floatArrayOf(pCx + 5.65f, pCz - 1.35f), floatArrayOf(pCx + 6.45f, pCz - 1.25f), floatArrayOf(pCx + 6.05f, pCz - 0.52f))) {
            m.addOakWineBarrel(bSpot[0], m.gy(bSpot[0], bSpot[1]), bSpot[1], radius = 0.36f, height = 0.92f)
        }
    }

    /** 4. Eight Ultra-Precision Sunlit Trellised Grapevine Rows with Living Alpha-Cutout Vine Foliage & Sentinel Roses! */
    fun buildTrellisedGrapevineRows(m: VineyardMeshBuilder) {
        val eastRowXs = floatArrayOf(3.8f, 6.7f, 9.6f, 12.5f, 15.4f, 18.3f)
        for (i in eastRowXs.indices) {
            addGrapeTrellisRow(m, lcx = eastRowXs[i], lzStart = -13.6f, lzEnd = 13.4f, rowIndex = i, vineCount = 9, postCount = 6)
        }
        addGrapeTrellisRow(m, lcx = -2.4f, lzStart = -13.4f, lzEnd = -3.8f, rowIndex = 6, vineCount = 4, postCount = 3)
        addGrapeTrellisRow(m, lcx = 0.6f, lzStart = -13.4f, lzEnd = -3.8f, rowIndex = 7, vineCount = 4, postCount = 3)
    }

    private fun addGrapeTrellisRow(
        m: VineyardMeshBuilder,
        lcx: Float, lzStart: Float, lzEnd: Float,
        rowIndex: Int, vineCount: Int, postCount: Int
    ) {
        val lenZ = lzEnd - lzStart
        val midZ = (lzStart + lzEnd) * 0.5f

        val bedSegs = max(3, (lenZ / 4.8f).toInt())
        val dz = lenZ / bedSegs
        for (i in 0 until bedSegs) {
            val zm = lzStart + (i + 0.5f) * dz
            val y = m.gy(lcx, zm)
            m.addTaperedBox(MatId.CROP_SOIL, lcx, y - 0.04f, zm, 1.24f, dz + 0.10f, 0.92f, dz + 0.04f, 0.24f, 0.92f, 0.86f, 0.74f, 0.45f, CustomWorldMat.PLOWED_SOIL)
        }
        m.addShadowQuad(lcx, midZ, 0.98f, lenZ * 0.52f)

        for (p in 0 until postCount) {
            val t = p.toFloat() / (postCount - 1)
            val lz = lzStart + t * lenZ
            val y = m.gy(lcx, lz)
            val isEnd = (p == 0 || p == postCount - 1)
            val rPost = if (isEnd) 0.105f else 0.082f
            m.addCylinder(MatId.TIMBER_DARK, lcx, y - 0.08f, lz, rPost, rPost * 0.84f, 2.16f, 7, 0.52f, 0.36f, 0.22f)
            m.addBox(MatId.TIMBER_BARN, lcx, y + 1.84f, lz, 0.86f, 0.09f, 0.11f, 0.62f, 0.44f, 0.26f)
            if (isEnd) {
                val dir = if (p == 0) 1f else -1f
                val bz = lz + dir * 1.15f
                m.addBeam(MatId.TIMBER_DARK, lcx, y + 1.65f, lz, lcx, m.gy(lcx, bz) + 0.12f, bz, 0.055f, 0.055f, 5, 0.50f, 0.34f, 0.20f)
            }
        }
        val yA = m.gy(lcx, lzStart); val yB = m.gy(lcx, lzEnd)
        m.addBeam(MatId.CANVAS_COLOR, lcx, yA + 1.06f, lzStart, lcx, yB + 1.06f, lzEnd, 0.022f, 0.022f, 4, 0.34f, 0.36f, 0.40f, CustomWorldMat.SMELTER_IRON)
        for (sx in floatArrayOf(-0.36f, 0.36f)) {
            m.addBeam(MatId.CANVAS_COLOR, lcx + sx, yA + 1.86f, lzStart, lcx + sx, yB + 1.86f, lzEnd, 0.020f, 0.020f, 4, 0.34f, 0.36f, 0.40f, CustomWorldMat.SMELTER_IRON)
        }

        // Living-leaf vineyard sentinel rose bushes at row ends
        m.addSentinelRoseBush(lcx, lzEnd + 0.72f, pinkTone = (rowIndex % 2 == 1), seed = rowIndex * 5 + 1)
        if (lenZ > 15f) {
            m.addSentinelRoseBush(lcx, lzStart - 0.72f, pinkTone = (rowIndex % 2 == 0), seed = rowIndex * 5 + 3)
        }

        for (v in 0 until vineCount) {
            val t = (v + 0.5f) / vineCount
            val lz = lzStart + t * lenZ
            val y = m.gy(lcx, lz)
            val lean = if ((rowIndex + v) % 2 == 0) 0.12f else -0.12f
            // Gnarled woody trunk & twin horizontal fruiting cordons
            m.addBeam(MatId.TREE_BARK, lcx, y + 0.14f, lz, lcx + lean, y + 1.10f, lz + 0.06f, 0.088f, 0.056f, 6, 0.54f, 0.38f, 0.24f)
            m.addBeam(MatId.TREE_BARK, lcx + lean, y + 1.08f, lz + 0.06f, lcx, y + 1.12f, lz - 0.72f, 0.048f, 0.026f, 5, 0.52f, 0.36f, 0.22f)
            m.addBeam(MatId.TREE_BARK, lcx + lean, y + 1.08f, lz + 0.06f, lcx, y + 1.12f, lz + 0.72f, 0.048f, 0.026f, 5, 0.52f, 0.36f, 0.22f)

            // Compact shaded inner vine heart (VINEYARD_GRAPE_FOLIAGE) wrapped in 6 airy alpha-cutout living leaf bough sprays!
            val sunLift = 0.88f + ((rowIndex + v) % 3) * 0.07f
            m.addSphere(MatId.TREE_LEAVES, lcx, y + 1.78f, lz, 0.36f, 0.28f, 0.66f, 3, 6, sunLift * 0.86f, sunLift * 0.94f, sunLift * 0.76f, CustomWorldMat.VINEYARD_GRAPE_FOLIAGE, uvRepeat = 2.0f)
            // 6 radiating living alpha-cutout vine leaf shoots fluttering gently in the wind!
            val crownY = y + 1.76f
            for (k in 0 until 6) {
                val side = if (k % 2 == 0) -1f else 1f
                val zOff = ((k / 2) - 1) * 0.38f
                val pitch = if (k >= 4) 0.68f else 0.18f + (k % 2) * 0.14f
                m.addLeafBoughCard(
                    lcx + side * 0.08f, y + 1.56f + (k / 2) * 0.14f, lz + zOff,
                    side * 0.78f, pitch, zOff * 0.55f,
                    0.82f, 0.68f, side * 0.38f + (v % 3 - 1) * 0.22f,
                    lcx, crownY, lz,
                    isConifer = false, tileIdx = rowIndex * 7 + v + k,
                    sr = 0.62f * sunLift, sg = 0.90f * sunLift, sb = 0.42f * sunLift,
                    innerAo = 0.66f, tipAo = 1.08f
                )
            }

            // Multi-berry sculpted 3D hanging grape clusters clearly visible beneath the airy leaf canopy!
            val rowVariety = when {
                rowIndex == 5 -> 2
                rowIndex % 3 == 1 -> 1
                else -> 0
            }
            for (side in floatArrayOf(-1f, 1f)) {
                val variety = if ((v + (if (side > 0f) 1 else 0)) % 4 == 0 && rowVariety == 0) 1 else rowVariety
                m.addHangingGrapeBunch(
                    lx = lcx + side * 0.44f,
                    topY = y + 1.32f,
                    lz = lz + side * 0.18f,
                    variety = variety,
                    scale = 1.02f
                )
            }
        }
    }

    /** 5. SW Carved Hollow Stone Fountain Trough, Real 4-Wheeled Cargo Harvest Wagon & Living-Leaf Cypress/Olive Groves! */
    fun buildHarvestYardAndGroves(m: VineyardMeshBuilder) {
        // A. Hollow 4-Walled Carved Tuscan Stone Grape-Rinse Fountain Trough (live animated water + bronze spout!)
        val trX = -15.2f; val trZ = 7.4f
        val trY = m.gy(trX, trZ)
        m.addShadowQuad(trX, trZ, 3.1f, 1.55f)
        m.addBox(MatId.STONE_LIGHT, trX, trY - 0.06f, trZ, 5.10f, 0.24f, 2.10f, 0.56f, 0.54f, 0.50f, 0.5f, CustomWorldMat.FORTRESS_PLINTH)
        m.addBox(MatId.STONE_LIGHT, trX, trY + 0.16f, trZ - 0.92f, 5.18f, 0.66f, 0.30f, 0.98f, 0.95f, 0.88f, 0.5f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
        m.addBox(MatId.STONE_LIGHT, trX, trY + 0.16f, trZ + 0.92f, 5.18f, 0.66f, 0.30f, 0.98f, 0.95f, 0.88f, 0.5f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
        m.addBox(MatId.STONE_LIGHT, trX - 2.44f, trY + 0.16f, trZ, 0.30f, 0.66f, 1.62f, 0.96f, 0.93f, 0.86f, 0.5f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
        m.addBox(MatId.STONE_LIGHT, trX + 2.44f, trY + 0.16f, trZ, 0.30f, 0.66f, 1.62f, 0.96f, 0.93f, 0.86f, 0.5f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
        m.addBox(MatId.STONE_LIGHT, trX, trY + 0.80f, trZ - 0.92f, 5.34f, 0.12f, 0.40f, 0.98f, 0.96f, 0.90f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.STONE_LIGHT, trX, trY + 0.80f, trZ + 0.92f, 5.34f, 0.12f, 0.40f, 0.98f, 0.96f, 0.90f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.STONE_LIGHT, trX - 2.44f, trY + 0.80f, trZ, 0.40f, 0.12f, 1.60f, 0.98f, 0.96f, 0.90f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.STONE_LIGHT, trX + 2.44f, trY + 0.80f, trZ, 0.40f, 0.12f, 1.60f, 0.98f, 0.96f, 0.90f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
        m.addWaterQuad(trX - 2.28f, trZ - 0.76f, trX + 2.28f, trZ + 0.76f, wy = trY + 0.68f, depth = 0.48f, flow = 0.35f)
        val fpX = trX - 2.66f
        m.addBox(MatId.STONE_LIGHT, fpX, trY - 0.06f, trZ, 0.92f, 2.02f, 0.92f, 0.98f, 0.95f, 0.88f, 0.5f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
        m.addTaperedBox(MatId.STONE_LIGHT, fpX, trY + 1.96f, trZ, 1.06f, 1.06f, 0.78f, 0.78f, 0.24f, 0.98f, 0.96f, 0.90f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        m.addSphere(MatId.CANVAS_COLOR, fpX, trY + 2.34f, trZ, 0.24f, 0.28f, 0.24f, 5, 8, 1.02f, 0.86f, 0.36f, CustomWorldMat.RALLY_BRONZE_RELIEF)
        m.addSphere(MatId.CANVAS_COLOR, fpX + 0.48f, trY + 1.44f, trZ, 0.14f, 0.18f, 0.18f, 4, 7, 1.00f, 0.84f, 0.34f, CustomWorldMat.RALLY_BRONZE_RELIEF)
        m.addBeam(MatId.CANVAS_COLOR, fpX + 0.48f, trY + 1.44f, trZ, fpX + 0.86f, trY + 1.40f, trZ, 0.055f, 0.042f, 7, 1.02f, 0.86f, 0.36f, CustomWorldMat.RALLY_BRONZE_RELIEF)
        m.addBeam(MatId.CANVAS_COLOR, fpX + 0.86f, trY + 1.38f, trZ, fpX + 1.12f, trY + 0.68f, trZ, 0.036f, 0.058f, 6, 0.78f, 0.94f, 1.04f)
        val bnX = trX + 0.2f; val bnZ = trZ + 1.85f; val bnY = m.gy(bnX, bnZ)
        m.addBox(MatId.TIMBER_BARN, bnX, bnY + 0.46f, bnZ, 3.2f, 0.10f, 0.78f, 0.72f, 0.54f, 0.34f)
        for (lxOff in floatArrayOf(-1.25f, 1.25f)) {
            m.addBox(MatId.TIMBER_DARK, bnX + lxOff, bnY, bnZ, 0.16f, 0.46f, 0.66f, 0.50f, 0.36f, 0.20f)
        }
        m.addWickerGrapeBasket(bnX - 0.85f, bnY + 0.56f, bnZ, scale = 0.88f, variety = 0)
        m.addWickerGrapeBasket(bnX + 0.15f, bnY + 0.56f, bnZ, scale = 0.90f, variety = 1)
        m.addWickerGrapeBasket(bnX + 1.02f, bnY + 0.56f, bnZ, scale = 0.82f, variety = 2)

        // B. Realistic 4-Wheeled European Wooden Grape Harvest Cargo Wagon (matching CarriageMeshBuilder craftsmanship!)
        buildRealGrapeHarvestWagon(m, -6.5f, 10.6f)

        // C. Overflowing woven harvest baskets staged along the central harvest lane & South Winery Gate
        val basketSpots = arrayOf(
            floatArrayOf(-8.8f, 6.0f, 0f), floatArrayOf(-7.6f, 6.6f, 1f), floatArrayOf(-8.5f, 7.6f, 2f),
            floatArrayOf(-4.8f, 13.0f, 0f), floatArrayOf(-3.6f, 13.4f, 1f), floatArrayOf(4.2f, 14.4f, 0f),
            floatArrayOf(9.8f, 14.8f, 1f), floatArrayOf(15.4f, 14.8f, 2f)
        )
        for (bs in basketSpots) {
            m.addWickerGrapeBasket(bs[0], m.gy(bs[0], bs[1]), bs[1], scale = 1.02f, variety = bs[2].toInt())
        }

        // D. Warm Tuscan Stone-Base Wrought-Iron Courtyard Lantern Posts lining the harvest avenue
        for (lp in arrayOf(floatArrayOf(-3.6f, -1.2f), floatArrayOf(-3.6f, 6.4f), floatArrayOf(-3.6f, 14.0f), floatArrayOf(2.8f, 14.0f))) {
            val lx = lp[0]; val lz = lp[1]; val ly = m.gy(lx, lz)
            m.addCylinder(MatId.STONE_LIGHT, lx, ly - 0.06f, lz, 0.28f, 0.22f, 0.56f, 8, 0.96f, 0.93f, 0.86f, CustomWorldMat.PALACE_LIMESTONE)
            m.addCylinder(MatId.CANVAS_COLOR, lx, ly + 0.50f, lz, 0.065f, 0.045f, 2.18f, 7, 0.28f, 0.30f, 0.34f, CustomWorldMat.SMELTER_IRON)
            m.addWroughtIronLantern(lx, ly + 2.66f, lz, scale = 1.05f)
        }

        // E. Living-Leaf Photorealistic Italian Cypress & Gnarled Mediterranean Olive Estate Groves!
        m.addItalianCypressTree(-18.6f, 13.8f, scale = 1.08f, seed = 11)
        m.addItalianCypressTree(-16.2f, 14.4f, scale = 0.94f, seed = 17)
        m.addItalianCypressTree(-18.8f, 2.6f, scale = 0.98f, seed = 23)
        m.addItalianCypressTree(-18.6f, -14.2f, scale = 1.04f, seed = 29)
        m.addItalianCypressTree(19.2f, -14.8f, scale = 0.98f, seed = 31)
        m.addItalianCypressTree(19.2f, 14.8f, scale = 0.96f, seed = 37)
        m.addMediterraneanOliveTree(-12.2f, 13.6f, scale = 0.98f, seed = 41)
        m.addMediterraneanOliveTree(-5.4f, -14.2f, scale = 0.88f, seed = 47)
    }

    /**
     * Authentic 4-Wheeled European Wooden Grape Harvest Freight Wagon modeled directly on the
     * village Cargo Wagon (`CarriageMeshBuilder.buildCargoWagonWoodMesh`):
     * - Front smaller steering spoked wheels (r=0.46m) + rear larger spoked load wheels (r=0.58m)
     * - Heavy oak axles, turning bolster, central reach beam, C-scroll iron rear helper springs
     * - Planked oak flatbed, outward-flared slatted side-rails, 5 iron-strapped oak stake posts
     *   per side, slatted rear tailgate with iron chains, elevated driver's seat & brass lantern
     * - Loaded with iron-hooped wine casks, cross-braced slatted grape crates filled with real
     *   multi-berry grape clusters & living green leaves, woven baskets & criss-cross lash ropes!
     */
    private fun buildRealGrapeHarvestWagon(m: VineyardMeshBuilder, cx: Float, cz: Float) {
        val y0 = m.gy(cx, cz)
        val frontX = cx + 1.22f
        val rearX = cx - 1.12f
        val frontR = 0.46f
        val rearR = 0.58f
        val trackHalfZ = 0.94f
        val deckY = y0 + 0.88f
        m.addShadowQuad(cx + 0.1f, cz, 2.55f, 1.48f)

        // 1. Four authentic 12-spoke cambered oak wheels (smaller front steering wheels, larger rear load wheels)
        for (sz in floatArrayOf(-trackHalfZ, trackHalfZ)) {
            m.addSpokedWagonWheel(frontX, y0 + frontR, cz + sz, radius = frontR, rimWidth = 0.095f, spokes = 10)
            m.addSpokedWagonWheel(rearX, y0 + rearR, cz + sz, radius = rearR, rimWidth = 0.11f, spokes = 12)
        }

        // 2. Heavy reinforced oak axles, turning front bolster, reach beam, hitch crossbar & curved iron C-springs!
        m.addBox(MatId.TIMBER_DARK, frontX, y0 + frontR - 0.06f, cz, 0.14f, 0.13f, trackHalfZ * 2f + 0.06f, 0.48f, 0.34f, 0.20f)
        m.addBox(MatId.TIMBER_DARK, rearX, y0 + rearR - 0.07f, cz, 0.16f, 0.15f, trackHalfZ * 2f + 0.06f, 0.48f, 0.34f, 0.20f)
        // Front turning fifth-wheel bolster & central longitudinal reach beam
        m.addBox(MatId.TIMBER_DARK, frontX, y0 + frontR + 0.08f, cz, 0.26f, 0.22f, 1.42f, 0.54f, 0.38f, 0.22f)
        m.addBox(MatId.TIMBER_DARK, cx + 0.05f, y0 + 0.64f, cz, 2.38f, 0.14f, 0.24f, 0.50f, 0.36f, 0.20f)
        // Underside longitudinal oak cross-bearers & forged-iron rear C-scroll leaf springs
        for (sz in floatArrayOf(-0.62f, 0.62f)) {
            m.addBox(MatId.TIMBER_DARK, cx, deckY - 0.14f, cz + sz, 3.16f, 0.13f, 0.13f, 0.54f, 0.38f, 0.22f)
            m.addBeam(MatId.CANVAS_COLOR, rearX - 0.44f, deckY - 0.08f, cz + sz, rearX, y0 + rearR + 0.06f, cz + sz, 0.036f, 0.036f, 5, 0.28f, 0.30f, 0.34f, CustomWorldMat.SMELTER_IRON)
            m.addBeam(MatId.CANVAS_COLOR, rearX, y0 + rearR + 0.06f, cz + sz, rearX + 0.44f, deckY - 0.08f, cz + sz, 0.036f, 0.036f, 5, 0.28f, 0.30f, 0.34f, CustomWorldMat.SMELTER_IRON)
        }
        // Front forked hound struts + hitch singletree bar + twin curved ash draft shafts resting on wooden support!
        val hitchX = frontX + 0.72f
        m.addBox(MatId.TIMBER_DARK, hitchX, y0 + 0.68f, cz, 0.12f, 0.11f, 1.06f, 0.50f, 0.36f, 0.20f)
        m.addBeam(MatId.TIMBER_DARK, frontX, y0 + 0.64f, cz - 0.56f, hitchX, y0 + 0.72f, cz - 0.42f, 0.044f, 0.040f, 5, 0.52f, 0.36f, 0.22f)
        m.addBeam(MatId.TIMBER_DARK, frontX, y0 + 0.64f, cz + 0.56f, hitchX, y0 + 0.72f, cz + 0.42f, 0.044f, 0.040f, 5, 0.52f, 0.36f, 0.22f)
        for (sz in floatArrayOf(-0.46f, 0.46f)) {
            m.addBeam(MatId.TIMBER_BARN, hitchX, y0 + 0.72f, cz + sz, hitchX + 1.65f, y0 + 0.56f, cz + sz * 0.84f, 0.052f, 0.038f, 6, 0.68f, 0.50f, 0.30f, capEnds = true)
        }
        m.addBeam(MatId.TIMBER_DARK, hitchX + 1.18f, y0 + 0.58f, cz, hitchX + 1.28f, y0 + 0.04f, cz, 0.036f, 0.032f, 5, 0.48f, 0.34f, 0.20f)

        // 3. Broad planked oak cargo flatbed + outward-flared open-stake slatted side-rails (Cargo Wagon signature!)
        m.addBox(MatId.TIMBER_BARN, cx, deckY, cz, 3.32f, 0.16f, 1.68f, 0.78f, 0.60f, 0.38f, 0.55f)
        val cargoMinX = cx - 1.56f; val cargoMaxX = cx + 1.10f
        val cargoMidX = (cargoMinX + cargoMaxX) * 0.5f; val cargoLenX = cargoMaxX - cargoMinX
        for (side in floatArrayOf(-1f, 1f)) {
            // Solid lower oak kick-board + 2 outward-flared slatted containment rails
            m.addBox(MatId.TIMBER_BARN, cargoMidX, deckY + 0.16f, cz + side * 0.81f, cargoLenX, 0.20f, 0.085f, 0.76f, 0.58f, 0.36f)
            m.addBox(MatId.TIMBER_BARN, cargoMidX, deckY + 0.44f, cz + side * 0.84f, cargoLenX, 0.14f, 0.075f, 0.82f, 0.64f, 0.42f)
            m.addBox(MatId.TIMBER_BARN, cargoMidX, deckY + 0.68f, cz + side * 0.87f, cargoLenX, 0.14f, 0.075f, 0.84f, 0.66f, 0.44f)
            // 5 Tall iron-strapped outward-canted oak cargo stake posts with forged-iron strap brackets & cleats!
            for (px in floatArrayOf(cargoMinX + 0.06f, cargoMinX + 0.70f, cargoMidX, cargoMaxX - 0.64f, cargoMaxX - 0.04f)) {
                m.addBeam(MatId.TIMBER_DARK, px, deckY + 0.04f, cz + side * 0.80f, px, deckY + 0.96f, cz + side * 0.90f, 0.048f, 0.044f, 6, 0.56f, 0.40f, 0.24f, capEnds = true)
                m.addBox(MatId.CANVAS_COLOR, px, deckY + 0.18f, cz + side * 0.86f, 0.09f, 0.10f, 0.06f, 0.28f, 0.30f, 0.34f, 0.8f, CustomWorldMat.SMELTER_IRON)
                m.addBox(MatId.CANVAS_COLOR, px, deckY + 0.80f, cz + side * 0.91f, 0.09f, 0.08f, 0.06f, 0.28f, 0.30f, 0.34f, 0.8f, CustomWorldMat.SMELTER_IRON)
            }
        }
        // Slatted rear drop tailgate + twin forged-iron retaining chains
        m.addBox(MatId.TIMBER_BARN, cargoMinX, deckY + 0.18f, cz, 0.085f, 0.20f, 1.64f, 0.72f, 0.54f, 0.34f)
        m.addBox(MatId.TIMBER_BARN, cargoMinX - 0.02f, deckY + 0.48f, cz, 0.085f, 0.18f, 1.68f, 0.76f, 0.58f, 0.36f)
        for (side in floatArrayOf(-1f, 1f)) {
            m.addBeam(MatId.CANVAS_COLOR, cargoMinX + 0.14f, deckY + 0.82f, cz + side * 0.88f, cargoMinX - 0.02f, deckY + 0.56f, cz + side * 0.82f, 0.020f, 0.020f, 4, 0.28f, 0.30f, 0.34f, CustomWorldMat.SMELTER_IRON)
        }
        // Elevated front cargo bulkhead, raised wooden driver's bench seat with woven burgundy blanket, footboard & hanging brass lantern!
        m.addBox(MatId.TIMBER_BARN, cargoMaxX, deckY + 0.16f, cz, 0.10f, 0.72f, 1.64f, 0.70f, 0.52f, 0.32f)
        m.addBox(MatId.TIMBER_BARN, cargoMaxX + 0.36f, deckY + 0.56f, cz, 0.52f, 0.12f, 1.62f, 0.78f, 0.60f, 0.38f)
        m.addBox(MatId.CANVAS_COLOR, cargoMaxX + 0.36f, deckY + 0.68f, cz, 0.44f, 0.08f, 1.24f, 0.58f, 0.22f, 0.28f, 0.7f, CustomWorldMat.RALLY_VELVET_DAMASK)
        m.addBox(MatId.TIMBER_DARK, cargoMaxX + 0.66f, deckY + 0.24f, cz, 0.32f, 0.09f, 1.44f, 0.56f, 0.40f, 0.24f)
        // Curved iron lantern hook & hanging brass carriage lantern on front right stake
        m.addBeam(MatId.CANVAS_COLOR, cargoMaxX - 0.04f, deckY + 0.88f, cz + 0.88f, cargoMaxX + 0.06f, deckY + 1.38f, cz + 0.96f, 0.022f, 0.020f, 4, 0.28f, 0.30f, 0.34f, CustomWorldMat.SMELTER_IRON)
        m.addWroughtIronLantern(cargoMaxX + 0.06f, deckY + 0.94f, cz + 0.96f, scale = 0.76f)

        // 4. Authentic Vineyard Freight Cargo inside the wagon (NO giant purple balls!):
        val floorTop = deckY + 0.16f
        // Rear Freight Tier: 1 upright iron-hooped oak wine cask + 1 cradled horizontal oak wine barrel with brass tap!
        m.addOakWineBarrel(cargoMinX + 0.46f, floorTop, cz - 0.38f, radius = 0.31f, height = 0.82f)
        m.addHorizontalWineCask(cargoMinX + 0.50f, floorTop + 0.34f, cz + 0.36f, radius = 0.28f, length = 0.76f)

        // Helper: Cross-braced wooden vineyard harvest crate overflowing with individual sculpted multi-berry grape bunches & living leaves!
        fun addGrapeHarvestCrate(kx: Float, ky: Float, kz: Float, cw: Float, ch: Float, cd: Float, variety: Int) {
            m.addBox(MatId.TIMBER_BARN, kx, ky, kz, cw * 0.92f, ch * 0.90f, cd * 0.92f, 0.82f, 0.66f, 0.44f, 0.65f)
            m.addBox(MatId.TIMBER_DARK, kx, ky, kz, cw, 0.09f, cd, 0.62f, 0.46f, 0.28f)
            m.addBox(MatId.TIMBER_DARK, kx, ky + ch - 0.09f, kz, cw, 0.09f, cd, 0.66f, 0.50f, 0.32f)
            // Diagonal wooden cross-braces on outer sides
            m.addBeam(MatId.TIMBER_DARK, kx - cw * 0.47f, ky + 0.05f, kz + cd * 0.48f, kx + cw * 0.47f, ky + ch - 0.05f, kz + cd * 0.48f, 0.026f, 0.026f, 4, 0.60f, 0.44f, 0.26f)
            m.addBeam(MatId.TIMBER_DARK, kx - cw * 0.47f, ky + 0.05f, kz - cd * 0.48f, kx + cw * 0.47f, ky + ch - 0.05f, kz - cd * 0.48f, 0.026f, 0.026f, 4, 0.60f, 0.44f, 0.26f)
            // Clusters of small glossy wine grape berries packed inside top of crate + living alpha-cutout vine leaf!
            val (gr, gg, gb) = when (variety % 3) {
                1 -> Triple(0.58f, 0.13f, 0.34f)
                2 -> Triple(0.80f, 0.84f, 0.30f)
                else -> Triple(0.40f, 0.12f, 0.56f)
            }
            for (bi in 0 until 6) {
                val a = bi * (PI.toFloat() * 2f / 6f) + variety
                val rx = cos(a) * (cw * 0.24f); val rz = sin(a) * (cd * 0.24f)
                m.addSphere(MatId.CANVAS_COLOR, kx + rx, ky + ch + 0.04f + (bi % 2) * 0.04f, kz + rz, 0.095f, 0.088f, 0.095f, 3, 6, gr * (0.94f + (bi % 2) * 0.10f), gg, gb)
            }
            m.addLeafBoughCard(
                kx + cw * 0.18f, ky + ch + 0.02f, kz + cd * 0.16f,
                0.65f, 0.48f, 0.60f,
                0.42f, 0.32f, 0.25f,
                kx, ky + ch + 0.08f, kz,
                isConifer = false, tileIdx = variety + 2,
                sr = 0.66f, sg = 0.92f, sb = 0.46f, innerAo = 0.76f, tipAo = 1.06f
            )
        }

        // Mid-Bed Stacked Cross-Braced Grape Harvest Crates (2 clean tiers!)
        addGrapeHarvestCrate(cargoMidX - 0.02f, floorTop, cz - 0.32f, 0.74f, 0.56f, 0.70f, variety = 0)
        addGrapeHarvestCrate(cargoMidX + 0.04f, floorTop, cz + 0.36f, 0.68f, 0.54f, 0.66f, variety = 1)
        addGrapeHarvestCrate(cargoMidX - 0.04f, floorTop + 0.54f, cz - 0.10f, 0.64f, 0.48f, 0.62f, variety = 2)

        // Forward Bed: 2 Overflowing Woven Wicker Harvest Baskets + Rolled Linen Tarp strapped along left rail
        m.addWickerGrapeBasket(cargoMaxX - 0.44f, floorTop, cz - 0.36f, scale = 0.84f, variety = 0)
        m.addWickerGrapeBasket(cargoMaxX - 0.44f, floorTop, cz + 0.36f, scale = 0.82f, variety = 1)
        m.addBeam(MatId.CANVAS_COLOR, cargoMinX + 0.25f, deckY + 0.88f, cz - 0.78f, cargoMaxX - 0.20f, deckY + 0.88f, cz - 0.78f, 0.105f, 0.105f, 8, 0.92f, 0.88f, 0.78f, capEnds = true)

        // Criss-Crossing Taut Hemp Cargo Lash-Ropes tying the casks & crates cleanly down to the side cleats!
        val lashXs = floatArrayOf(cargoMinX + 0.12f, cargoMinX + 0.70f, cargoMidX, cargoMaxX - 0.64f)
        for (i in 0 until lashXs.size - 1) {
            val xa = lashXs[i]; val xb = lashXs[i + 1]; val xm = (xa + xb) * 0.5f
            val peakY = if (i == 1) floorTop + 1.14f else floorTop + 0.92f
            m.addBeam(MatId.CANVAS_COLOR, xa, deckY + 0.82f, cz - 0.88f, xm, peakY, cz, 0.018f, 0.018f, 4, 0.84f, 0.72f, 0.48f)
            m.addBeam(MatId.CANVAS_COLOR, xm, peakY, cz, xb, deckY + 0.82f, cz + 0.88f, 0.018f, 0.018f, 4, 0.84f, 0.72f, 0.48f)
            m.addBeam(MatId.CANVAS_COLOR, xa, deckY + 0.82f, cz + 0.88f, xm, peakY, cz, 0.018f, 0.018f, 4, 0.84f, 0.72f, 0.48f)
            m.addBeam(MatId.CANVAS_COLOR, xm, peakY, cz, xb, deckY + 0.82f, cz - 0.88f, 0.018f, 0.018f, 4, 0.84f, 0.72f, 0.48f)
        }
    }
}
