package com.example.anno3d

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * Museum-grade Anno 1800 Grand Estate Winery & Copper Distillery ("아노 양조장")
 * architectural, cooperage, distillation & botanical sub-builders.
 *
 * Powered by 3 bespoke 512px seamless photorealistic PBR materials:
 * - WINERY_OAK_STAVE (hand-coopered French oak barrel & vat staves with wine-cellar patina)
 * - WINERY_COPPER_STILL (hand-hammered riveted alembic copper & brewing kettles)
 * - WINERY_CHATEAU_STONE (sunlit Bordeaux & Burgundy dressed ashlar limestone masonry)
 * combined with VINEYARD_TERRACOTTA_TILE, PALACE_LIMESTONE, FORTRESS_PLINTH,
 * MARKET_COBBLESTONE, SMELTER_BRICK, SMELTER_IRON, RALLY_BRONZE_RELIEF,
 * RALLY_VELVET_DAMASK, and living wind-swaying alpha-cutout foliage (`MatId.TREE_LEAVES`).
 */
internal object WorldWineryDetails {

    private const val TWO_PI = (PI * 2.0).toFloat()

    /** 1. Sunlit cobblestone courtyard, limestone dispatch avenues, château walls & twin grand archways. */
    fun buildEstateCourtyardAndGates(m: VineyardMeshBuilder) {
        val halfW = 20.5f
        val halfD = 17.0f

        // Warm European cobblestone estate courtyard
        m.addTerrainPatch(
            MatId.STONE_LIGHT, CustomWorldMat.MARKET_COBBLESTONE,
            -halfW, -halfD, halfW, halfD,
            nx = 10, nz = 8, yLift = 0.055f, uvScale = 0.26f,
            r = 0.99f, g = 0.95f, b = 0.88f
        )
        // Dressed Bordeaux limestone main harvest avenue (North Gate -> Central Fountain)
        m.addTerrainPatch(
            MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE,
            -2.6f, -halfD, 2.6f, 2.6f,
            nx = 3, nz = 7, yLift = 0.072f, uvScale = 0.28f,
            r = 0.98f, g = 0.94f, b = 0.86f
        )
        // Dressed limestone East wine-dispatch avenue (Central Fountain -> East Gate)
        m.addTerrainPatch(
            MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE,
            0.0f, -2.2f, halfW, 4.8f,
            nx = 7, nz = 3, yLift = 0.072f, uvScale = 0.28f,
            r = 0.98f, g = 0.94f, b = 0.86f
        )
        // Dressed limestone cellar promenade in front of Château Hall & South Barrel Arcade
        m.addTerrainPatch(
            MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE,
            -17.8f, -2.4f, 0.2f, 2.2f,
            nx = 6, nz = 2, yLift = 0.070f, uvScale = 0.28f,
            r = 0.97f, g = 0.93f, b = 0.84f
        )
        m.addTerrainPatch(
            MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE,
            -16.5f, 6.0f, 3.0f, 8.8f,
            nx = 6, nz = 2, yLift = 0.070f, uvScale = 0.28f,
            r = 0.97f, g = 0.93f, b = 0.84f
        )

        // Rusticated Château ashlar perimeter walls capped with pitched terracotta pantiles!
        val wallH = 1.28f
        val gateHalf = 2.85f
        fun wallSpanX(xA: Float, xB: Float, lz: Float) {
            val segs = max(1, ((xB - xA) / 4.6f).toInt())
            val step = (xB - xA) / segs
            for (i in 0 until segs) {
                val cx = xA + (i + 0.5f) * step
                val y = m.gy(cx, lz)
                m.addBox(MatId.STONE_LIGHT, cx, y - 0.16f, lz, step + 0.08f, 0.30f, 0.62f, 0.86f, 0.82f, 0.74f, 0.45f, CustomWorldMat.FORTRESS_PLINTH)
                m.addBox(MatId.STONE_LIGHT, cx, y + 0.14f, lz, step + 0.06f, wallH - 0.14f, 0.48f, 0.98f, 0.95f, 0.88f, 0.44f, CustomWorldMat.WINERY_CHATEAU_STONE)
                m.addTaperedBox(MatId.ROOF_TERRACOTTA, cx, y + wallH, lz, step + 0.12f, 0.64f, step + 0.08f, 0.20f, 0.24f, 0.98f, 0.94f, 0.88f, 0.55f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE)
            }
        }
        fun wallSpanZ(zA: Float, zB: Float, lx: Float) {
            val segs = max(1, ((zB - zA) / 4.6f).toInt())
            val step = (zB - zA) / segs
            for (i in 0 until segs) {
                val cz = zA + (i + 0.5f) * step
                val y = m.gy(lx, cz)
                m.addBox(MatId.STONE_LIGHT, lx, y - 0.16f, cz, 0.62f, 0.30f, step + 0.08f, 0.86f, 0.82f, 0.74f, 0.45f, CustomWorldMat.FORTRESS_PLINTH)
                m.addBox(MatId.STONE_LIGHT, lx, y + 0.14f, cz, 0.48f, wallH - 0.14f, step + 0.06f, 0.98f, 0.95f, 0.88f, 0.44f, CustomWorldMat.WINERY_CHATEAU_STONE)
                m.addTaperedBox(MatId.ROOF_TERRACOTTA, lx, y + wallH, cz, 0.64f, step + 0.12f, 0.20f, step + 0.08f, 0.24f, 0.98f, 0.94f, 0.88f, 0.55f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE)
            }
        }
        wallSpanX(-halfW, -gateHalf, -halfD); wallSpanX(gateHalf, halfW, -halfD)
        wallSpanX(-halfW, halfW, halfD)
        wallSpanZ(-halfD, halfD, -halfW)
        wallSpanZ(-halfD, -gateHalf, halfW); wallSpanZ(gateHalf, halfD, halfW)

        // Corner lantern piers & mid-wall terracotta urn planters with living alpha-cutout vines & lavender!
        val pierSpots = arrayOf(
            floatArrayOf(-halfW, -halfD), floatArrayOf(halfW, -halfD),
            floatArrayOf(-halfW, halfD), floatArrayOf(halfW, halfD),
            floatArrayOf(-11.0f, -halfD), floatArrayOf(11.0f, -halfD),
            floatArrayOf(-10.5f, halfD), floatArrayOf(0.0f, halfD), floatArrayOf(10.5f, halfD),
            floatArrayOf(-halfW, -6.0f), floatArrayOf(-halfW, 6.0f),
            floatArrayOf(halfW, -9.2f), floatArrayOf(halfW, 9.2f)
        )
        for (idx in pierSpots.indices) {
            val px = pierSpots[idx][0]; val pz = pierSpots[idx][1]
            val py = m.gy(px, pz)
            val isCorner = idx < 4
            val pH = if (isCorner) 2.15f else 1.72f
            m.addBox(MatId.STONE_LIGHT, px, py - 0.16f, pz, 1.06f, 0.36f, 1.06f, 0.88f, 0.84f, 0.76f, 0.48f, CustomWorldMat.FORTRESS_PLINTH)
            m.addBox(MatId.STONE_LIGHT, px, py + 0.18f, pz, 0.88f, pH - 0.18f, 0.88f, 0.98f, 0.95f, 0.88f, 0.48f, CustomWorldMat.WINERY_CHATEAU_STONE)
            m.addTaperedBox(MatId.STONE_LIGHT, px, py + pH, pz, 1.02f, 1.02f, 0.90f, 0.90f, 0.20f, 0.98f, 0.96f, 0.90f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            if (isCorner) {
                m.addWroughtIronLantern(px, py + pH + 0.20f, pz, scale = 1.28f)
            } else {
                // Carved stone & terracotta urn topped with living foliage & ruby wine-berries
                m.addCylinder(MatId.ROOF_TERRACOTTA, px, py + pH + 0.20f, pz, 0.18f, 0.28f, 0.22f, 8, 0.88f, 0.46f, 0.26f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE, capTop = false)
                m.addCylinder(MatId.ROOF_TERRACOTTA, px, py + pH + 0.42f, pz, 0.28f, 0.34f, 0.24f, 8, 0.94f, 0.50f, 0.28f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE)
                for (k in 0 until 5) {
                    val a = k * (TWO_PI / 5f) + idx * 0.45f
                    m.addLeafBoughCard(
                        px, py + pH + 0.64f, pz,
                        cos(a), 0.38f, sin(a),
                        0.48f, 0.38f, sin(a) * 0.3f,
                        px, py + pH + 0.70f, pz,
                        isConifer = false, tileIdx = idx + k,
                        sr = 0.62f, sg = 0.88f, sb = 0.48f, innerAo = 0.72f, tipAo = 1.06f
                    )
                }
                for (lv in 0 until 3) {
                    val a = lv * (TWO_PI / 3f) + idx
                    m.addCylinder(MatId.CANVAS_COLOR, px + cos(a) * 0.10f, py + pH + 0.68f, pz + sin(a) * 0.10f, 0.045f, 0.015f, 0.30f, 5, 0.62f, 0.16f, 0.30f)
                }
            }
        }

        // Grand North Grape-Delivery Gate Arch (facing Vineyard!) & Grand East Wine-Dispatch Gate Arch
        buildChateauGateArchZ(m, 0f, -halfD)
        buildChateauGateArchX(m, halfW, 0f)
    }

    /** Grand Bordeaux Château voussoir stone gate archway aligned along X (passage along Z). */
    private fun buildChateauGateArchZ(m: VineyardMeshBuilder, lx: Float, lz: Float) {
        val y = m.gy(lx, lz)
        val span = 2.85f
        val springY = y + 3.12f
        m.addShadowQuad(lx, lz, 4.2f, 1.65f)

        for (sx in floatArrayOf(-1f, 1f)) {
            val px = lx + sx * span
            m.addBox(MatId.STONE_LIGHT, px, y - 0.18f, lz, 1.44f, 0.50f, 1.44f, 0.86f, 0.82f, 0.74f, 0.45f, CustomWorldMat.FORTRESS_PLINTH)
            m.addBox(MatId.STONE_LIGHT, px, y + 0.32f, lz, 1.18f, 2.86f, 1.18f, 0.98f, 0.95f, 0.88f, 0.46f, CustomWorldMat.WINERY_CHATEAU_STONE)
            m.addTaperedBox(MatId.STONE_LIGHT, px, y + 3.18f, lz, 1.42f, 1.42f, 1.28f, 1.28f, 0.24f, 0.98f, 0.96f, 0.90f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            val bZ = lz - 0.78f
            m.addBeam(MatId.CANVAS_COLOR, px, y + 2.58f, lz, px, y + 2.64f, bZ, 0.032f, 0.026f, 5, 0.28f, 0.30f, 0.34f, CustomWorldMat.SMELTER_IRON)
            m.addWroughtIronLantern(px, y + 2.16f, bZ, scale = 0.98f)
            // Burgundy estate pennant banner & climbing grapevine on each gate pier
            m.addBox(MatId.CANVAS_COLOR, px, y + 1.45f, lz - 0.62f, 0.56f, 1.25f, 0.04f, 0.78f, 0.16f, 0.26f, 0.8f, CustomWorldMat.RALLY_VELVET_DAMASK)
            m.addBeam(MatId.TREE_BARK, px + sx * 0.48f, y + 0.1f, lz, px + sx * 0.54f, y + 3.30f, lz + 0.34f, 0.058f, 0.034f, 5, 0.54f, 0.40f, 0.26f)
            for (k in 0 until 4) {
                val a = k * 1.4f + sx
                m.addLeafBoughCard(
                    px + sx * 0.48f, y + 2.40f + k * 0.25f, lz + 0.32f,
                    sx * 0.5f + cos(a) * 0.4f, 0.35f, 0.72f,
                    0.66f, 0.54f, sin(a) * 0.4f,
                    px + sx * 0.42f, y + 2.80f, lz + 0.32f,
                    isConifer = false, tileIdx = k,
                    sr = 0.62f, sg = 0.88f, sb = 0.44f, innerAo = 0.68f, tipAo = 1.06f
                )
            }
            m.addHangingGrapeBunch(px + sx * 0.28f, y + 2.42f, lz + 0.48f, variety = if (sx > 0f) 0 else 1, scale = 0.92f)
        }

        val archInnerR = 2.28f
        val archOuterR = 2.88f
        val spandrelTopY = springY + archOuterR + 0.18f
        addChateauArchZ(m, lx, springY, lz, archInnerR, archOuterR, depth = 1.06f, segments = 12, spandrelTopY = spandrelTopY)

        val eaveY = spandrelTopY
        val ridgeY = eaveY + 1.24f
        val roofHW = 4.05f
        val roofHD = 1.10f
        m.addBox(MatId.STONE_LIGHT, lx, eaveY - 0.14f, lz, roofHW * 1.92f, 0.20f, 1.28f, 0.98f, 0.96f, 0.90f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        for (ri in -5..5) {
            m.addBox(MatId.TIMBER_DARK, lx + ri * 0.74f, eaveY - 0.02f, lz, 0.10f, 0.12f, roofHD * 1.92f, 0.46f, 0.32f, 0.18f)
        }
        m.addQuad(MatId.ROOF_TERRACOTTA, lx - roofHW, eaveY, lz + roofHD, lx + roofHW, eaveY, lz + roofHD, lx + roofHW, ridgeY, lz, lx - roofHW, ridgeY, lz, 0f, 0f, 4.4f, 1.4f, 1.00f, 0.96f, 0.90f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE)
        m.addQuad(MatId.ROOF_TERRACOTTA, lx + roofHW, eaveY, lz - roofHD, lx - roofHW, eaveY, lz - roofHD, lx - roofHW, ridgeY, lz, lx + roofHW, ridgeY, lz, 0f, 0f, 4.4f, 1.4f, 0.92f, 0.88f, 0.82f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE)
        m.addTri(MatId.WALL_CREAM, lx + roofHW - 0.14f, eaveY, lz + roofHD - 0.14f, lx + roofHW - 0.14f, eaveY, lz - roofHD + 0.14f, lx + roofHW - 0.14f, ridgeY, lz, 0f, 0f, 1f, 0f, 0.5f, 1f, 0.96f, 0.92f, 0.84f)
        m.addTri(MatId.WALL_CREAM, lx - roofHW + 0.14f, eaveY, lz - roofHD + 0.14f, lx - roofHW + 0.14f, eaveY, lz + roofHD - 0.14f, lx - roofHW + 0.14f, ridgeY, lz, 0f, 0f, 1f, 0f, 0.5f, 1f, 0.90f, 0.86f, 0.78f)
        m.addBeam(MatId.ROOF_TERRACOTTA, lx - roofHW - 0.08f, ridgeY + 0.05f, lz, lx + roofHW + 0.08f, ridgeY + 0.05f, lz, 0.13f, 0.13f, 7, 0.96f, 0.54f, 0.30f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE, capEnds = true)
        // Copper cask-and-grape finial crowning the gate roof peak!
        m.addCylinder(MatId.ROOF_COPPER, lx, ridgeY + 0.14f, lz, 0.18f, 0.24f, 0.22f, 8, 1.00f, 0.96f, 0.90f, CustomWorldMat.WINERY_COPPER_STILL)
        m.addCylinder(MatId.ROOF_COPPER, lx, ridgeY + 0.36f, lz, 0.24f, 0.16f, 0.24f, 8, 1.00f, 0.96f, 0.90f, CustomWorldMat.WINERY_COPPER_STILL)
        m.addSphere(MatId.CANVAS_COLOR, lx, ridgeY + 0.72f, lz, 0.15f, 0.18f, 0.15f, 4, 7, 1.02f, 0.88f, 0.38f, CustomWorldMat.RALLY_BRONZE_RELIEF)

        // Hanging chased-bronze guild signboard suspended inside archway
        val signY = springY + archInnerR - 0.34f
        m.addBeam(MatId.CANVAS_COLOR, lx - 0.68f, springY + archInnerR, lz, lx - 0.68f, signY + 0.24f, lz, 0.024f, 0.024f, 4, 0.30f, 0.32f, 0.36f, CustomWorldMat.SMELTER_IRON)
        m.addBeam(MatId.CANVAS_COLOR, lx + 0.68f, springY + archInnerR, lz, lx + 0.68f, signY + 0.24f, lz, 0.024f, 0.024f, 4, 0.30f, 0.32f, 0.36f, CustomWorldMat.SMELTER_IRON)
        m.addBox(MatId.CANVAS_COLOR, lx, signY - 0.18f, lz, 1.66f, 0.48f, 0.12f, 1.02f, 0.88f, 0.38f, 0.8f, CustomWorldMat.RALLY_BRONZE_RELIEF)
        m.addHangingGrapeBunch(lx, signY + 0.14f, lz + 0.14f, variety = 0, scale = 0.84f)
        m.addHangingGrapeBunch(lx, signY + 0.14f, lz - 0.14f, variety = 1, scale = 0.84f)
    }

    /** Grand Bordeaux Château voussoir stone gate archway aligned along Z (East dispatch passage along X). */
    private fun buildChateauGateArchX(m: VineyardMeshBuilder, lx: Float, lz: Float) {
        val y = m.gy(lx, lz)
        val span = 2.85f
        val springY = y + 3.12f
        m.addShadowQuad(lx, lz, 1.65f, 4.2f)

        for (sz in floatArrayOf(-1f, 1f)) {
            val pz = lz + sz * span
            m.addBox(MatId.STONE_LIGHT, lx, y - 0.18f, pz, 1.44f, 0.50f, 1.44f, 0.86f, 0.82f, 0.74f, 0.45f, CustomWorldMat.FORTRESS_PLINTH)
            m.addBox(MatId.STONE_LIGHT, lx, y + 0.32f, pz, 1.18f, 2.86f, 1.18f, 0.98f, 0.95f, 0.88f, 0.46f, CustomWorldMat.WINERY_CHATEAU_STONE)
            m.addTaperedBox(MatId.STONE_LIGHT, lx, y + 3.18f, pz, 1.42f, 1.42f, 1.28f, 1.28f, 0.24f, 0.98f, 0.96f, 0.90f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            val bX = lx + 0.78f
            m.addBeam(MatId.CANVAS_COLOR, lx, y + 2.58f, pz, bX, y + 2.64f, pz, 0.032f, 0.026f, 5, 0.28f, 0.30f, 0.34f, CustomWorldMat.SMELTER_IRON)
            m.addWroughtIronLantern(bX, y + 2.16f, pz, scale = 0.98f)
            m.addBox(MatId.CANVAS_COLOR, lx + 0.62f, y + 1.45f, pz, 0.04f, 1.25f, 0.56f, 0.78f, 0.16f, 0.26f, 0.8f, CustomWorldMat.RALLY_VELVET_DAMASK)
        }

        val archInnerR = 2.28f
        val archOuterR = 2.88f
        val spandrelTopY = springY + archOuterR + 0.18f
        addChateauArchX(m, lx, springY, lz, archInnerR, archOuterR, depth = 1.06f, segments = 12, spandrelTopY = spandrelTopY)

        val eaveY = spandrelTopY
        val ridgeY = eaveY + 1.24f
        val roofHD = 4.05f
        val roofHW = 1.10f
        m.addBox(MatId.STONE_LIGHT, lx, eaveY - 0.14f, lz, 1.28f, 0.20f, roofHD * 1.92f, 0.98f, 0.96f, 0.90f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        for (ri in -5..5) {
            m.addBox(MatId.TIMBER_DARK, lx, eaveY - 0.02f, lz + ri * 0.74f, roofHW * 1.92f, 0.12f, 0.10f, 0.46f, 0.32f, 0.18f)
        }
        m.addQuad(MatId.ROOF_TERRACOTTA, lx + roofHW, eaveY, lz + roofHD, lx + roofHW, eaveY, lz - roofHD, lx, ridgeY, lz - roofHD, lx, ridgeY, lz + roofHD, 0f, 0f, 4.4f, 1.4f, 1.00f, 0.96f, 0.90f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE)
        m.addQuad(MatId.ROOF_TERRACOTTA, lx - roofHW, eaveY, lz - roofHD, lx - roofHW, eaveY, lz + roofHD, lx, ridgeY, lz + roofHD, lx, ridgeY, lz - roofHD, 0f, 0f, 4.4f, 1.4f, 0.92f, 0.88f, 0.82f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE)
        m.addTri(MatId.WALL_CREAM, lx - roofHW + 0.14f, eaveY, lz + roofHD - 0.14f, lx + roofHW - 0.14f, eaveY, lz + roofHD - 0.14f, lx, ridgeY, lz + roofHD - 0.14f, 0f, 0f, 1f, 0f, 0.5f, 1f, 0.96f, 0.92f, 0.84f)
        m.addTri(MatId.WALL_CREAM, lx + roofHW - 0.14f, eaveY, lz - roofHD + 0.14f, lx - roofHW + 0.14f, eaveY, lz - roofHD + 0.14f, lx, ridgeY, lz - roofHD + 0.14f, 0f, 0f, 1f, 0f, 0.5f, 1f, 0.90f, 0.86f, 0.78f)
        m.addBeam(MatId.ROOF_TERRACOTTA, lx, ridgeY + 0.05f, lz - roofHD - 0.08f, lx, ridgeY + 0.05f, lz + roofHD + 0.08f, 0.13f, 0.13f, 7, 0.96f, 0.54f, 0.30f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE, capEnds = true)
        m.addCylinder(MatId.ROOF_COPPER, lx, ridgeY + 0.14f, lz, 0.18f, 0.24f, 0.22f, 8, 1.00f, 0.96f, 0.90f, CustomWorldMat.WINERY_COPPER_STILL)
        m.addCylinder(MatId.ROOF_COPPER, lx, ridgeY + 0.36f, lz, 0.24f, 0.16f, 0.24f, 8, 1.00f, 0.96f, 0.90f, CustomWorldMat.WINERY_COPPER_STILL)
        m.addSphere(MatId.CANVAS_COLOR, lx, ridgeY + 0.72f, lz, 0.15f, 0.18f, 0.15f, 4, 7, 1.02f, 0.88f, 0.38f, CustomWorldMat.RALLY_BRONZE_RELIEF)
    }

    /** 2. Grand 2-Story Bordeaux Château Winery Hall, Copper Alembic Still Gallery, Belfry Cupola & Brick Chimney (NW). */
    fun buildGrandChateauWineryHall(m: VineyardMeshBuilder) {
        val bx = -11.4f; val bz = -8.6f
        val by = m.gy(bx, bz)
        val w1 = 14.2f; val d1 = 9.8f
        val hw1 = w1 * 0.5f; val hd1 = d1 * 0.5f
        m.addShadowQuad(bx, bz, 8.8f, 6.6f)

        // Heavy battered stone foundation plinth + dressed Bordeaux limestone 1st-floor vaulted cellar hall
        m.addTaperedBox(MatId.STONE_LIGHT, bx, by - 0.24f, bz, w1 + 0.74f, d1 + 0.74f, w1 + 0.26f, d1 + 0.26f, 0.98f, 0.86f, 0.82f, 0.74f, 0.44f, CustomWorldMat.FORTRESS_PLINTH)
        m.addBox(MatId.STONE_LIGHT, bx, by + 0.72f, bz, w1, 3.38f, d1, 0.99f, 0.96f, 0.89f, 0.40f, CustomWorldMat.WINERY_CHATEAU_STONE)

        // Carved alternating ivory-limestone corner quoins on all 4 corners!
        for (sx in floatArrayOf(-1f, 1f)) {
            for (sz in floatArrayOf(-1f, 1f)) {
                for (q in 0 until 7) {
                    val qy = by + 0.82f + q * 0.46f
                    val qw = if (q % 2 == 0) 0.62f else 0.38f
                    val qd = if (q % 2 == 0) 0.38f else 0.62f
                    m.addBox(MatId.STONE_LIGHT, bx + sx * (hw1 - qw * 0.36f), qy, bz + sz * (hd1 - qd * 0.36f), qw, 0.38f, qd, 0.98f, 0.95f, 0.88f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
                }
            }
        }
        // Molded limestone belt course separating cellar base from overhanging 2nd story
        m.addBox(MatId.STONE_LIGHT, bx, by + 3.96f, bz, w1 + 0.50f, 0.26f, d1 + 0.50f, 0.98f, 0.95f, 0.88f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)

        // Twin Deep-Recessed Vaulted Wine-Cellar Portals facing South Courtyard (+Z) with Coopered Oak Doors & Iron Straps!
        val southZ = bz + hd1
        for (dxOff in floatArrayOf(-3.45f, 3.45f)) {
            val dX = bx + dxOff
            m.addBox(MatId.STONE_LIGHT, dX, by + 0.04f, southZ + 0.46f, 3.15f, 0.34f, 0.96f, 0.92f, 0.89f, 0.82f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            m.addBox(MatId.STONE_LIGHT, dX, by + 0.38f, southZ + 0.24f, 2.82f, 0.34f, 0.54f, 0.96f, 0.93f, 0.86f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            // Coopered French oak double cellar doors (WINERY_OAK_STAVE!)
            m.addBox(MatId.TIMBER_BARN, dX, by + 0.72f, southZ + 0.02f, 2.32f, 2.48f, 0.24f, 0.90f, 0.84f, 0.76f, 0.55f, CustomWorldMat.WINERY_OAK_STAVE)
            m.addBox(MatId.TIMBER_DARK, dX, by + 0.72f, southZ + 0.15f, 0.10f, 2.48f, 0.08f, 0.28f, 0.18f, 0.10f)
            // Forged-iron cellar strap hinges & bronze door-pull rings
            for (hy in floatArrayOf(1.22f, 2.40f)) {
                m.addBox(MatId.CANVAS_COLOR, dX - 0.66f, by + hy, southZ + 0.16f, 0.84f, 0.095f, 0.06f, 0.30f, 0.32f, 0.36f, 0.8f, CustomWorldMat.SMELTER_IRON)
                m.addBox(MatId.CANVAS_COLOR, dX + 0.66f, by + hy, southZ + 0.16f, 0.84f, 0.095f, 0.06f, 0.30f, 0.32f, 0.36f, 0.8f, CustomWorldMat.SMELTER_IRON)
            }
            m.addSphere(MatId.CANVAS_COLOR, dX - 0.22f, by + 1.80f, southZ + 0.20f, 0.085f, 0.085f, 0.06f, 4, 6, 1.02f, 0.86f, 0.36f, CustomWorldMat.RALLY_BRONZE_RELIEF)
            m.addSphere(MatId.CANVAS_COLOR, dX + 0.22f, by + 1.80f, southZ + 0.20f, 0.085f, 0.085f, 0.06f, 4, 6, 1.02f, 0.86f, 0.36f, CustomWorldMat.RALLY_BRONZE_RELIEF)
            // True curved Bordeaux voussoir stone arch framing each cellar portal!
            addChateauArchZ(m, dX, by + 2.18f, southZ + 0.08f, innerR = 1.14f, outerR = 1.54f, depth = 0.46f, segments = 10)
        }
        // Central Grand Chased-Bronze Vintner's Guild Medallion, Burgundy Velvet Crest & Twin Wrought-Iron Sconces!
        m.addBox(MatId.STONE_LIGHT, bx, by + 1.12f, southZ + 0.10f, 1.65f, 2.35f, 0.20f, 0.96f, 0.93f, 0.86f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.CANVAS_COLOR, bx, by + 1.24f, southZ + 0.22f, 1.24f, 1.92f, 0.06f, 0.78f, 0.16f, 0.26f, 0.8f, CustomWorldMat.RALLY_VELVET_DAMASK)
        m.addSphere(MatId.CANVAS_COLOR, bx, by + 2.32f, southZ + 0.28f, 0.56f, 0.56f, 0.14f, 5, 10, 1.04f, 0.88f, 0.38f, CustomWorldMat.RALLY_BRONZE_RELIEF)
        m.addHangingGrapeBunch(bx, by + 2.52f, southZ + 0.42f, variety = 0, scale = 0.78f)
        for (sx in floatArrayOf(-1.25f, 1.25f)) {
            m.addBeam(MatId.CANVAS_COLOR, bx + sx, by + 2.68f, southZ, bx + sx, by + 2.74f, southZ + 0.52f, 0.028f, 0.024f, 5, 0.28f, 0.30f, 0.34f, CustomWorldMat.SMELTER_IRON)
            m.addWroughtIronLantern(bx + sx, by + 2.32f, southZ + 0.52f, scale = 0.86f)
        }
        // Ground-floor arched stone cellar windows on North & West walls
        for (wxOff in floatArrayOf(-4.2f, 0f, 4.2f)) {
            addRealisticWineryWindowZ(m, bx + wxOff, by + 1.72f, bz - hd1 - 0.02f, facingZ = -1f, hasFlowerBox = false, w = 1.12f, h = 1.32f)
        }
        addRealisticWineryWindowX(m, bx - hw1 - 0.02f, by + 1.72f, bz - 2.1f, facingX = -1f, w = 1.12f, h = 1.32f)
        addRealisticWineryWindowX(m, bx - hw1 - 0.02f, by + 1.72f, bz + 2.1f, facingX = -1f, w = 1.12f, h = 1.32f)

        // Cantilevered 2nd Floor: Sunlit Cream Stucco + Carved Oak Corbels + Rich Anno Half-Timbering!
        val w2 = 14.8f; val d2 = 10.4f
        val hw2 = w2 * 0.5f; val hd2 = d2 * 0.5f
        val y2 = by + 4.20f; val h2 = 3.24f
        m.addBox(MatId.WALL_CREAM, bx, y2, bz, w2, h2, d2, 0.98f, 0.94f, 0.84f, 0.40f)
        for (cxOff in floatArrayOf(-6.4f, -3.2f, 0f, 3.2f, 6.4f)) {
            m.addBeam(MatId.TIMBER_DARK, bx + cxOff, by + 3.55f, bz + hd1, bx + cxOff, y2 + 0.04f, bz + hd2, 0.115f, 0.115f, 5, 0.44f, 0.30f, 0.16f)
            m.addBeam(MatId.TIMBER_DARK, bx + cxOff, by + 3.55f, bz - hd1, bx + cxOff, y2 + 0.04f, bz - hd2, 0.115f, 0.115f, 5, 0.44f, 0.30f, 0.16f)
        }
        // Classic Anno half-timbering posts, horizontal girts & diagonal corner braces
        for (sz in floatArrayOf(-hd2 - 0.05f, hd2 + 0.05f)) {
            m.addBox(MatId.TIMBER_DARK, bx, y2 - 0.04f, bz + sz, w2 + 0.18f, 0.24f, 0.18f, 0.42f, 0.28f, 0.16f)
            m.addBox(MatId.TIMBER_DARK, bx, y2 + h2 - 0.20f, bz + sz, w2 + 0.18f, 0.24f, 0.18f, 0.42f, 0.28f, 0.16f)
            for (tx in floatArrayOf(-hw2, -3.70f, 0f, 3.70f, hw2)) {
                m.addBox(MatId.TIMBER_DARK, bx + tx, y2, bz + sz, 0.24f, h2, 0.16f, 0.42f, 0.28f, 0.16f)
            }
            m.addBeam(MatId.TIMBER_DARK, bx - hw2 + 0.1f, y2 + 0.16f, bz + sz, bx - hw2 + 1.28f, y2 + h2 - 0.16f, bz + sz, 0.085f, 0.085f, 5, 0.44f, 0.30f, 0.16f)
            m.addBeam(MatId.TIMBER_DARK, bx + hw2 - 0.1f, y2 + 0.16f, bz + sz, bx + hw2 - 1.28f, y2 + h2 - 0.16f, bz + sz, 0.085f, 0.085f, 5, 0.44f, 0.30f, 0.16f)
        }
        for (sx in floatArrayOf(-hw2 - 0.05f, hw2 + 0.05f)) {
            m.addBox(MatId.TIMBER_DARK, bx + sx, y2 - 0.04f, bz, 0.18f, 0.24f, d2 + 0.18f, 0.42f, 0.28f, 0.16f)
            m.addBox(MatId.TIMBER_DARK, bx + sx, y2 + h2 - 0.20f, bz, 0.18f, 0.24f, d2 + 0.18f, 0.42f, 0.28f, 0.16f)
            for (tz in floatArrayOf(-hd2, -1.75f, 1.75f, hd2)) {
                m.addBox(MatId.TIMBER_DARK, bx + sx, y2, bz + tz, 0.16f, h2, 0.24f, 0.42f, 0.28f, 0.16f)
            }
        }

        // 8 Photorealistic 6-Pane Sky-Reflective Recessed Casement Windows with Louvered Claret Shutters & Geranium Boxes!
        for (wxOff in floatArrayOf(-5.45f, -1.85f, 1.85f, 5.45f)) {
            addRealisticWineryWindowZ(m, bx + wxOff, y2 + 0.88f, bz + hd2 + 0.02f, facingZ = 1f, hasFlowerBox = true)
            addRealisticWineryWindowZ(m, bx + wxOff, y2 + 0.88f, bz - hd2 - 0.02f, facingZ = -1f, hasFlowerBox = false)
        }
        addRealisticWineryWindowX(m, bx + hw2 + 0.02f, y2 + 0.88f, bz, facingX = 1f, w = 1.38f, h = 1.66f)
        addRealisticWineryWindowX(m, bx - hw2 - 0.02f, y2 + 0.88f, bz, facingX = -1f, w = 1.24f, h = 1.50f)

        // Charming South Wine-Tasting Juliet Balcony overlooking the Fountain Courtyard!
        val balZ = bz + hd2 + 0.62f
        m.addBox(MatId.TIMBER_BARN, bx, y2 - 0.04f, balZ, 5.4f, 0.16f, 1.28f, 0.84f, 0.78f, 0.68f, 0.5f, CustomWorldMat.WINERY_OAK_STAVE)
        for (tx in floatArrayOf(-2.25f, 0f, 2.25f)) {
            m.addBeam(MatId.TIMBER_DARK, bx + tx, by + 3.12f, bz + hd1, bx + tx, y2 - 0.02f, balZ + 0.52f, 0.09f, 0.09f, 5, 0.44f, 0.30f, 0.16f)
        }
        m.addBox(MatId.TIMBER_DARK, bx, y2 + 0.96f, balZ + 0.56f, 5.44f, 0.12f, 0.12f, 0.44f, 0.30f, 0.16f)
        for (bi in -5..5) {
            m.addBox(MatId.TIMBER_BARN, bx + bi * 0.48f, y2 + 0.10f, balZ + 0.56f, 0.08f, 0.88f, 0.08f, 0.66f, 0.48f, 0.28f)
        }
        // Draped Burgundy Velvet Festival Tapestry Banner centered on the tasting balcony!
        m.addBox(MatId.CANVAS_COLOR, bx, y2 - 0.08f, balZ + 0.65f, 1.55f, 1.06f, 0.05f, 0.82f, 0.16f, 0.26f, 0.8f, CustomWorldMat.RALLY_VELVET_DAMASK)
        m.addBox(MatId.CANVAS_COLOR, bx, y2 - 0.12f, balZ + 0.66f, 1.60f, 0.09f, 0.06f, 1.02f, 0.86f, 0.36f, 0.9f, CustomWorldMat.RALLY_BRONZE_RELIEF)

        // Steep Mediterranean Curved Terracotta Barrel-Tile Gable Roof (VINEYARD_TERRACOTTA_TILE) + Exposed Rafters!
        val roofY = y2 + h2 - 0.04f
        val roofW = 16.0f; val roofD = 12.0f; val ridgeH = 4.35f
        val rHW = roofW * 0.5f; val rHD = roofD * 0.5f; val topY = roofY + ridgeH
        for (ri in -8..8) {
            val rx = bx + ri * 0.92f
            m.addBeam(MatId.TIMBER_DARK, rx, roofY - 0.16f, bz + rHD - 0.08f, rx, roofY + 0.48f, bz + hd2 - 0.2f, 0.078f, 0.078f, 5, 0.42f, 0.28f, 0.16f)
            m.addBeam(MatId.TIMBER_DARK, rx, roofY - 0.16f, bz - rHD + 0.08f, rx, roofY + 0.48f, bz - hd2 + 0.2f, 0.078f, 0.078f, 5, 0.42f, 0.28f, 0.16f)
        }
        m.addQuad(MatId.ROOF_TERRACOTTA, bx - rHW, roofY, bz + rHD, bx + rHW, roofY, bz + rHD, bx + rHW, topY, bz, bx - rHW, topY, bz, 0f, 0f, 7.2f, 3.6f, 1.00f, 0.96f, 0.90f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE)
        m.addQuad(MatId.ROOF_TERRACOTTA, bx + rHW, roofY, bz - rHD, bx - rHW, roofY, bz - rHD, bx - rHW, topY, bz, bx + rHW, topY, bz, 0f, 0f, 7.2f, 3.6f, 0.92f, 0.88f, 0.82f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE)
        m.addTri(MatId.WALL_CREAM, bx + hw2, roofY, bz + hd2, bx + hw2, roofY, bz - hd2, bx + hw2, topY, bz, 0f, 0f, 1f, 0f, 0.5f, 1f, 0.97f, 0.93f, 0.84f)
        m.addTri(MatId.WALL_CREAM, bx - hw2, roofY, bz - hd2, bx - hw2, roofY, bz + hd2, bx - hw2, topY, bz, 0f, 0f, 1f, 0f, 0.5f, 1f, 0.91f, 0.87f, 0.78f)
        addRealisticWineryWindowX(m, bx + hw2 + 0.02f, roofY + 0.92f, bz, facingX = 1f, w = 1.02f, h = 1.12f)
        addRealisticWineryWindowX(m, bx - hw2 - 0.02f, roofY + 0.92f, bz, facingX = -1f, w = 1.02f, h = 1.12f)
        for (sx in floatArrayOf(-rHW, rHW)) {
            m.addBeam(MatId.TIMBER_DARK, bx + sx, roofY, bz + rHD, bx + sx, topY + 0.08f, bz, 0.12f, 0.12f, 5, 0.40f, 0.26f, 0.15f)
            m.addBeam(MatId.TIMBER_DARK, bx + sx, roofY, bz - rHD, bx + sx, topY + 0.08f, bz, 0.12f, 0.12f, 5, 0.40f, 0.26f, 0.15f)
        }
        m.addBeam(MatId.ROOF_TERRACOTTA, bx - rHW - 0.12f, topY + 0.06f, bz, bx + rHW + 0.12f, topY + 0.06f, bz, 0.17f, 0.17f, 7, 0.96f, 0.54f, 0.30f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE, capEnds = true)

        // Twin Terracotta-Roofed Attic Dormers on the South Roof Slope (East Dormer with Pulley Hoist & Suspended Oak Keg!)
        for ((idx, dmOff) in floatArrayOf(-4.2f, 4.2f).withIndex()) {
            val dmX = bx + dmOff; val dmZ = bz + 3.40f; val dmY = roofY + 1.15f
            m.addBox(MatId.WALL_CREAM, dmX, dmY, dmZ, 2.30f, 1.85f, 2.30f, 0.97f, 0.93f, 0.84f)
            if (idx == 0) {
                addRealisticWineryWindowZ(m, dmX, dmY + 0.22f, dmZ + 1.16f, facingZ = 1f, hasFlowerBox = false, w = 1.02f, h = 1.18f)
            } else {
                m.addBox(MatId.TIMBER_DARK, dmX, dmY + 0.14f, dmZ + 1.16f, 1.24f, 1.48f, 0.16f, 0.38f, 0.24f, 0.14f)
            }
            val dTop = dmY + 2.68f
            m.addQuad(MatId.ROOF_TERRACOTTA, dmX - 1.46f, dmY + 1.78f, dmZ - 1.26f, dmX - 1.46f, dmY + 1.78f, dmZ + 1.48f, dmX, dTop, dmZ + 1.48f, dmX, dTop, dmZ - 1.26f, 0f, 0f, 1.8f, 1.3f, 0.96f, 0.92f, 0.86f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE)
            m.addQuad(MatId.ROOF_TERRACOTTA, dmX + 1.46f, dmY + 1.78f, dmZ + 1.48f, dmX + 1.46f, dmY + 1.78f, dmZ - 1.26f, dmX, dTop, dmZ - 1.26f, dmX, dTop, dmZ + 1.48f, 0f, 0f, 1.8f, 1.3f, 1.00f, 0.96f, 0.90f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE)
            m.addTri(MatId.WALL_CREAM, dmX - 1.20f, dmY + 1.82f, dmZ + 1.15f, dmX + 1.20f, dmY + 1.82f, dmZ + 1.15f, dmX, dTop, dmZ + 1.15f, 0f, 0f, 1f, 0f, 0.5f, 1f, 0.98f, 0.94f, 0.85f)
            if (idx == 1) {
                m.addBeam(MatId.TIMBER_DARK, dmX, dTop - 0.22f, dmZ + 0.6f, dmX, dTop - 0.22f, dmZ + 2.32f, 0.088f, 0.075f, 6, 0.44f, 0.30f, 0.18f, capEnds = true)
                m.addBeam(MatId.CANVAS_COLOR, dmX, dTop - 0.28f, dmZ + 2.15f, dmX, by + 5.75f, dmZ + 2.15f, 0.024f, 0.024f, 4, 0.82f, 0.72f, 0.52f)
                addUltraOakWineBarrel(m, dmX, by + 5.15f, dmZ + 2.15f, radius = 0.28f, height = 0.66f)
            }
        }

        // GRAND OCTAGONAL BELFRY CUPOLA WITH OPEN COLUMNS, REAL BRONZE ESTATE BELL & VERDIGRIS-COPPER ONION DOME!
        val cupBaseY = topY - 0.45f
        m.addCylinder(MatId.STONE_LIGHT, bx, cupBaseY, bz, 1.56f, 1.46f, 0.92f, 8, 0.98f, 0.95f, 0.88f, CustomWorldMat.PALACE_LIMESTONE)
        val belfryY = cupBaseY + 0.92f
        val belfryH = 1.72f
        for (i in 0 until 8) {
            val a = i * (TWO_PI / 8f)
            m.addCylinder(MatId.STONE_LIGHT, bx + cos(a) * 1.18f, belfryY, bz + sin(a) * 1.18f, 0.11f, 0.095f, belfryH, 6, 0.98f, 0.96f, 0.90f, CustomWorldMat.PALACE_LIMESTONE)
        }
        // Suspended Chased-Bronze Estate Harvest Bell inside the open cupola belfry!
        m.addBeam(MatId.TIMBER_DARK, bx - 0.9f, belfryY + belfryH - 0.18f, bz, bx + 0.9f, belfryY + belfryH - 0.18f, bz, 0.07f, 0.07f, 6, 0.40f, 0.26f, 0.16f)
        m.addCylinder(MatId.CANVAS_COLOR, bx, belfryY + 0.52f, bz, 0.44f, 0.24f, 0.56f, 10, 1.02f, 0.86f, 0.36f, CustomWorldMat.RALLY_BRONZE_RELIEF)
        m.addCylinder(MatId.CANVAS_COLOR, bx, belfryY + 1.08f, bz, 0.24f, 0.12f, 0.28f, 10, 1.02f, 0.86f, 0.36f, CustomWorldMat.RALLY_BRONZE_RELIEF)
        // Molded copper cornice + gleaming hammered-copper collar + ribbed verdigris dome + gilded weathervane!
        val domeBaseY = belfryY + belfryH
        m.addCylinder(MatId.STONE_LIGHT, bx, domeBaseY, bz, 1.48f, 1.62f, 0.26f, 8, 0.98f, 0.96f, 0.90f, CustomWorldMat.PALACE_LIMESTONE)
        m.addCylinder(MatId.ROOF_COPPER, bx, domeBaseY + 0.26f, bz, 1.48f, 1.56f, 0.46f, 8, 1.00f, 0.96f, 0.90f, CustomWorldMat.WINERY_COPPER_STILL)
        m.addCylinder(MatId.ROOF_COPPER, bx, domeBaseY + 0.72f, bz, 1.54f, 1.06f, 1.10f, 8, 0.28f, 0.62f, 0.52f, capTop = false)
        m.addCylinder(MatId.ROOF_COPPER, bx, domeBaseY + 1.82f, bz, 1.06f, 0.12f, 1.45f, 8, 0.30f, 0.66f, 0.56f, capTop = false)
        m.addSphere(MatId.CANVAS_COLOR, bx, domeBaseY + 3.35f, bz, 0.22f, 0.22f, 0.22f, 4, 8, 1.04f, 0.90f, 0.38f, CustomWorldMat.PALACE_GOLD)
        m.addCylinder(MatId.CANVAS_COLOR, bx, domeBaseY + 3.55f, bz, 0.045f, 0.03f, 1.15f, 6, 1.04f, 0.90f, 0.38f, CustomWorldMat.PALACE_GOLD)
        m.addBox(MatId.CANVAS_COLOR, bx + 0.28f, domeBaseY + 4.18f, bz, 0.78f, 0.22f, 0.03f, 1.04f, 0.90f, 0.38f, 0.9f, CustomWorldMat.PALACE_GOLD)

        // TALL TAPERED BRICK & LIMESTONE DISTILLATION CHIMNEY (NW corner of Château Hall)
        val chX = bx - 5.45f; val chZ = bz - 3.25f
        m.addTaperedBox(MatId.CHIMNEY_BRICK, chX, by + 6.9f, chZ, 1.72f, 1.72f, 1.32f, 1.32f, 6.45f, 0.98f, 0.92f, 0.86f, 0.45f, CustomWorldMat.SMELTER_BRICK)
        // Banded limestone masonry courses & corbeled chimney crown + twin terracotta flues
        m.addBox(MatId.STONE_LIGHT, chX, by + 10.6f, chZ, 1.62f, 0.24f, 1.62f, 0.98f, 0.95f, 0.88f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        m.addTaperedBox(MatId.STONE_LIGHT, chX, by + 13.30f, chZ, 1.44f, 1.44f, 1.92f, 1.92f, 0.44f, 0.98f, 0.95f, 0.88f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        m.addCylinder(MatId.ROOF_TERRACOTTA, chX - 0.32f, by + 13.74f, chZ, 0.22f, 0.17f, 0.68f, 8, 0.90f, 0.48f, 0.28f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE)
        m.addCylinder(MatId.ROOF_TERRACOTTA, chX + 0.32f, by + 13.74f, chZ, 0.22f, 0.17f, 0.68f, 8, 0.88f, 0.46f, 0.26f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE)

        // EAST-SIDE HAMMERED-COPPER ALEMBIC POT STILLS GALLERY (Tucked cleanly between Hall & Press Pavilion, lx ≈ -2.6, lz ≈ -10.2..-6.4)
        buildCopperAlembicStill(m, -2.55f, -10.2f, scale = 1.05f)
        buildCopperAlembicStill(m, -2.55f, -6.7f, scale = 0.96f)
        // Overhead riveted copper steam-transfer pipe bridging from the Château Hall into both Alembic Stills!
        m.addBeam(MatId.ROOF_COPPER, bx + hw1 - 0.2f, by + 3.42f, -10.2f, -2.55f, by + 3.42f, -10.2f, 0.14f, 0.14f, 8, 1.00f, 0.96f, 0.90f, CustomWorldMat.WINERY_COPPER_STILL)
        m.addBeam(MatId.ROOF_COPPER, bx + hw1 - 0.2f, by + 3.42f, -6.7f, -2.55f, by + 3.42f, -6.7f, 0.14f, 0.14f, 8, 1.00f, 0.96f, 0.90f, CustomWorldMat.WINERY_COPPER_STILL)
    }

    /** Ultra-detailed hammered-copper Alembic Pot Still with brick firebox, bulbous copper boiler, swan-neck condenser & oak cooling tub! */
    private fun buildCopperAlembicStill(m: VineyardMeshBuilder, lx: Float, lz: Float, scale: Float = 1.0f) {
        val y = m.gy(lx, lz)
        val s = scale
        m.addShadowQuad(lx, lz, 1.55f * s, 1.35f * s)

        // Brick furnace hearth base + cast-iron firebox door
        m.addCylinder(MatId.CHIMNEY_BRICK, lx, y - 0.06f, lz, 1.08f * s, 1.02f * s, 0.98f * s, 12, 0.96f, 0.90f, 0.84f, CustomWorldMat.SMELTER_BRICK)
        m.addBox(MatId.CANVAS_COLOR, lx + 0.96f * s, y + 0.14f * s, lz, 0.16f * s, 0.56f * s, 0.52f * s, 0.28f, 0.30f, 0.34f, 0.8f, CustomWorldMat.SMELTER_IRON)
        m.addCylinder(MatId.STONE_LIGHT, lx, y + 0.92f * s, lz, 1.08f * s, 1.06f * s, 0.14f * s, 12, 0.96f, 0.93f, 0.86f, CustomWorldMat.PALACE_LIMESTONE)

        // Gleaming Hand-Hammered Riveted Copper Pot Boiler & Onion Helmet (WINERY_COPPER_STILL!)
        m.addCylinder(MatId.ROOF_COPPER, lx, y + 1.04f * s, lz, 0.94f * s, 0.98f * s, 0.72f * s, 14, 1.02f, 0.96f, 0.90f, CustomWorldMat.WINERY_COPPER_STILL, capTop = false, uvRepeats = 2.5f)
        m.addCylinder(MatId.ROOF_COPPER, lx, y + 1.76f * s, lz, 0.98f * s, 0.54f * s, 0.62f * s, 14, 1.04f, 0.98f, 0.92f, CustomWorldMat.WINERY_COPPER_STILL, capTop = false, uvRepeats = 2.5f)
        // Riveted brass collar flange & tapered onion head
        m.addCylinder(MatId.CANVAS_COLOR, lx, y + 2.34f * s, lz, 0.60f * s, 0.60f * s, 0.12f * s, 12, 1.04f, 0.88f, 0.38f, CustomWorldMat.RALLY_BRONZE_RELIEF)
        m.addSphere(MatId.ROOF_COPPER, lx, y + 2.84f * s, lz, 0.62f * s, 0.56f * s, 0.62f * s, 6, 12, 1.04f, 0.98f, 0.92f, CustomWorldMat.WINERY_COPPER_STILL, uvRepeat = 2.0f)
        m.addCylinder(MatId.ROOF_COPPER, lx, y + 3.24f * s, lz, 0.34f * s, 0.16f * s, 0.62f * s, 10, 1.04f, 0.98f, 0.92f, CustomWorldMat.WINERY_COPPER_STILL)

        // Brass manway inspection hatch & pressure dial on the boiler belly
        m.addBeam(MatId.CANVAS_COLOR, lx + 0.88f * s, y + 1.56f * s, lz, lx + 1.06f * s, y + 1.56f * s, lz, 0.22f * s, 0.20f * s, 8, 1.02f, 0.86f, 0.36f, CustomWorldMat.RALLY_BRONZE_RELIEF, capEnds = true)

        // Curved copper swan-neck vapor pipe arching across to an adjacent hooped oak condenser tub!
        val tubX = lx + 1.85f * s; val tubZ = lz
        m.addBeam(MatId.ROOF_COPPER, lx, y + 3.82f * s, lz, lx + 0.55f * s, y + 4.18f * s, lz, 0.14f * s, 0.12f * s, 8, 1.02f, 0.96f, 0.90f, CustomWorldMat.WINERY_COPPER_STILL, capEnds = true)
        m.addBeam(MatId.ROOF_COPPER, lx + 0.55f * s, y + 4.18f * s, lz, tubX, y + 2.42f * s, tubZ, 0.12f * s, 0.095f * s, 8, 1.02f, 0.96f, 0.90f, CustomWorldMat.WINERY_COPPER_STILL, capEnds = true)
        // Hooped oak worm-tub condenser filled with cool water + visible spiraled copper cooling coil top
        m.addCylinder(MatId.TIMBER_BARN, tubX, y - 0.04f, tubZ, 0.62f * s, 0.66f * s, 1.55f * s, 12, 0.92f, 0.86f, 0.78f, CustomWorldMat.WINERY_OAK_STAVE, capTop = false, uvRepeats = 2.5f)
        for (hf in floatArrayOf(0.22f, 0.54f, 0.86f)) {
            m.addCylinder(MatId.CANVAS_COLOR, tubX, y + 1.55f * s * hf, tubZ, 0.68f * s, 0.68f * s, 0.065f * s, 12, 0.28f, 0.30f, 0.34f, CustomWorldMat.SMELTER_IRON, capTop = false)
        }
        m.addCylinder(MatId.ROOF_COPPER, tubX, y + 1.48f * s, tubZ, 0.38f * s, 0.34f * s, 0.14f * s, 10, 1.02f, 0.96f, 0.90f, CustomWorldMat.WINERY_COPPER_STILL)
        m.addBeam(MatId.ROOF_COPPER, tubX, y + 1.55f * s, tubZ, tubX, y + 2.46f * s, tubZ, 0.09f * s, 0.09f * s, 8, 1.02f, 0.96f, 0.90f, CustomWorldMat.WINERY_COPPER_STILL)
    }

    /** 3. NE Open-Air Timber Grape Press Pavilion, Giant Screw-Beam Press & 3 Coopered Fermentation Vats + Catwalk. */
    fun buildGrapePressAndFermentationPavilion(m: VineyardMeshBuilder) {
        val px = 11.4f; val pz = -8.4f
        val py = m.gy(px, pz)
        m.addShadowQuad(px, pz, 8.2f, 6.0f)

        // Raised dressed-stone pavilion floor deck (clear of all 3 NE press operators!)
        m.addBox(MatId.STONE_LIGHT, px, py - 0.12f, pz, 14.6f, 0.26f, 10.4f, 0.94f, 0.91f, 0.84f, 0.42f, CustomWorldMat.WINERY_CHATEAU_STONE)

        // 6 Stone-footed Heavy Oak Pavilion Columns + Diagonal Knee-Braces + Hanging Wrought-Iron Lanterns
        val eaveY = py + 4.82f
        val colXs = floatArrayOf(-6.6f, 0f, 6.6f)
        val colZs = floatArrayOf(-4.5f, 4.5f)
        for (cxOff in colXs) {
            for (czOff in colZs) {
                val cX = px + cxOff; val cZ = pz + czOff
                val cY = m.gy(cX, cZ)
                m.addTaperedBox(MatId.STONE_LIGHT, cX, cY - 0.06f, cZ, 0.82f, 0.82f, 0.64f, 0.64f, 0.72f, 0.90f, 0.86f, 0.78f, 0.5f, CustomWorldMat.FORTRESS_PLINTH)
                m.addBox(MatId.STONE_LIGHT, cX, cY + 0.66f, cZ, 0.68f, 0.12f, 0.68f, 0.98f, 0.95f, 0.88f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
                m.addBox(MatId.TIMBER_DARK, cX, cY + 0.76f, cZ, 0.36f, eaveY - (cY + 0.76f), 0.36f, 0.44f, 0.30f, 0.18f)
                // Diagonal oak knee-braces supporting eaves & tie-beams
                val dirX = if (cxOff < 0f) 1f else if (cxOff > 0f) -1f else 0f
                val dirZ = if (czOff < 0f) 1f else -1f
                if (dirX != 0f) {
                    m.addBeam(MatId.TIMBER_DARK, cX, eaveY - 1.05f, cZ, cX + dirX * 1.15f, eaveY - 0.06f, cZ, 0.085f, 0.085f, 5, 0.46f, 0.32f, 0.18f)
                } else {
                    m.addBeam(MatId.TIMBER_DARK, cX, eaveY - 1.05f, cZ, cX - 1.10f, eaveY - 0.06f, cZ, 0.085f, 0.085f, 5, 0.46f, 0.32f, 0.18f)
                    m.addBeam(MatId.TIMBER_DARK, cX, eaveY - 1.05f, cZ, cX + 1.10f, eaveY - 0.06f, cZ, 0.085f, 0.085f, 5, 0.46f, 0.32f, 0.18f)
                }
                m.addBeam(MatId.TIMBER_DARK, cX, eaveY - 1.05f, cZ, cX, eaveY - 0.06f, cZ + dirZ * 1.15f, 0.085f, 0.085f, 5, 0.46f, 0.32f, 0.18f)
            }
        }
        // Heavy eave wall-plates, cross tie-beams & king-post trusses
        for (czOff in colZs) {
            m.addBox(MatId.TIMBER_DARK, px, eaveY - 0.16f, pz + czOff, 14.2f, 0.28f, 0.30f, 0.44f, 0.30f, 0.18f)
        }
        val ridgeY = eaveY + 2.95f
        for (cxOff in colXs) {
            m.addBox(MatId.TIMBER_DARK, px + cxOff, eaveY - 0.16f, pz, 0.28f, 0.28f, 9.4f, 0.44f, 0.30f, 0.18f)
            m.addBox(MatId.TIMBER_DARK, px + cxOff, eaveY + 0.10f, pz, 0.22f, 2.75f, 0.22f, 0.46f, 0.32f, 0.18f)
        }
        // Hanging wrought-iron pavilion lanterns illuminating the wine press & fermentation vats
        for (lxOff in floatArrayOf(-3.3f, 3.3f)) {
            m.addBeam(MatId.CANVAS_COLOR, px + lxOff, eaveY - 0.04f, pz + 4.5f, px + lxOff, eaveY - 0.72f, pz + 4.5f, 0.022f, 0.022f, 4, 0.28f, 0.30f, 0.34f, CustomWorldMat.SMELTER_IRON)
            m.addWroughtIronLantern(px + lxOff, eaveY - 1.14f, pz + 4.5f, scale = 0.94f)
        }

        // Sweeping Mediterranean Curved Terracotta Pantile Roof (VINEYARD_TERRACOTTA_TILE) + Exposed Rafters
        val rHW = 7.65f; val rHD = 5.45f
        for (ri in -8..8) {
            val rx = px + ri * 0.92f
            m.addBeam(MatId.TIMBER_DARK, rx, eaveY - 0.14f, pz + rHD - 0.06f, rx, eaveY + 0.42f, pz + 4.2f, 0.07f, 0.07f, 5, 0.44f, 0.30f, 0.18f)
            m.addBeam(MatId.TIMBER_DARK, rx, eaveY - 0.14f, pz - rHD + 0.06f, rx, eaveY + 0.42f, pz - 4.2f, 0.07f, 0.07f, 5, 0.44f, 0.30f, 0.18f)
        }
        m.addQuad(MatId.ROOF_TERRACOTTA, px - rHW, eaveY, pz + rHD, px + rHW, eaveY, pz + rHD, px + rHW, ridgeY, pz, px - rHW, ridgeY, pz, 0f, 0f, 7.0f, 3.0f, 1.00f, 0.96f, 0.90f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE)
        m.addQuad(MatId.ROOF_TERRACOTTA, px + rHW, eaveY, pz - rHD, px - rHW, eaveY, pz - rHD, px - rHW, ridgeY, pz, px + rHW, ridgeY, pz, 0f, 0f, 7.0f, 3.0f, 0.92f, 0.88f, 0.82f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE)
        m.addTri(MatId.TIMBER_BARN, px + 6.6f, eaveY, pz + 4.5f, px + 6.6f, eaveY, pz - 4.5f, px + 6.6f, ridgeY, pz, 0f, 0f, 2f, 0f, 1f, 1.4f, 0.86f, 0.80f, 0.72f, CustomWorldMat.WINERY_OAK_STAVE)
        m.addTri(MatId.TIMBER_BARN, px - 6.6f, eaveY, pz - 4.5f, px - 6.6f, eaveY, pz + 4.5f, px - 6.6f, ridgeY, pz, 0f, 0f, 2f, 0f, 1f, 1.4f, 0.82f, 0.76f, 0.68f, CustomWorldMat.WINERY_OAK_STAVE)
        m.addBeam(MatId.ROOF_TERRACOTTA, px - rHW - 0.10f, ridgeY + 0.06f, pz, px + rHW + 0.10f, ridgeY + 0.06f, pz, 0.15f, 0.15f, 7, 0.96f, 0.54f, 0.30f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE, capEnds = true)
        // Copper ridge ventilator louver cupola on the press pavilion roof!
        m.addBox(MatId.TIMBER_DARK, px, ridgeY - 0.10f, pz, 2.2f, 0.72f, 1.15f, 0.46f, 0.32f, 0.18f)
        m.addTaperedBox(MatId.ROOF_COPPER, px, ridgeY + 0.60f, pz, 2.55f, 1.45f, 2.10f, 0.14f, 0.68f, 1.00f, 0.96f, 0.90f, 0.5f, CustomWorldMat.WINERY_COPPER_STILL)

        // A. MONUMENTAL TRADITIONAL OAK SCREW-BEAM WINE PRESS (lx = 7.4, lz = -8.4)
        val prX = 7.4f; val prZ = -8.4f
        val prY = m.gy(prX, prZ) + 0.12f
        // Carved stone must-collecting basin with beveled coping + deep ruby-burgundy pressed juice
        m.addBox(MatId.STONE_LIGHT, prX, prY, prZ, 4.35f, 0.72f, 4.35f, 0.96f, 0.93f, 0.86f, 0.45f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.CANVAS_COLOR, prX, prY + 0.68f, prZ, 3.68f, 0.12f, 3.68f, 0.52f, 0.08f, 0.22f)
        // Chased-bronze juice spout draining into a waiting oak receiving tub on the south lip!
        m.addBeam(MatId.CANVAS_COLOR, prX, prY + 0.62f, prZ + 2.05f, prX, prY + 0.54f, prZ + 2.52f, 0.07f, 0.055f, 6, 1.02f, 0.86f, 0.36f, CustomWorldMat.RALLY_BRONZE_RELIEF, capEnds = true)
        m.addBeam(MatId.CANVAS_COLOR, prX, prY + 0.54f, prZ + 2.48f, prX, prY + 0.20f, prZ + 2.54f, 0.032f, 0.028f, 5, 0.58f, 0.10f, 0.24f)
        // Slatted Coopered Oak Grape-Press Cage (WINERY_OAK_STAVE) + 3 Forged-Iron Tension Hoops + Crushed Grapes!
        m.addCylinder(MatId.TIMBER_BARN, prX, prY + 0.76f, prZ, 1.24f, 1.20f, 1.62f, 14, 0.94f, 0.88f, 0.80f, CustomWorldMat.WINERY_OAK_STAVE, uvRepeats = 3.0f)
        for (hOff in floatArrayOf(0.98f, 1.54f, 2.12f)) {
            m.addCylinder(MatId.CANVAS_COLOR, prX, prY + hOff, prZ, 1.26f, 1.26f, 0.10f, 14, 0.28f, 0.30f, 0.34f, CustomWorldMat.SMELTER_IRON, capTop = false)
        }
        // Heaped crushed burgundy grapes peeking above the press basket slats
        for (k in 0 until 8) {
            val a = k * (TWO_PI / 8f)
            m.addSphere(MatId.CANVAS_COLOR, prX + cos(a) * 0.65f, prY + 2.38f, prZ + sin(a) * 0.65f, 0.28f, 0.16f, 0.28f, 3, 6, 0.44f, 0.10f, 0.34f)
        }
        // Heavy oak press platen disk + Twin Oak Gantry Uprights + Overhead Beam + Giant Carved Screw + Capstan Levers!
        m.addCylinder(MatId.TIMBER_DARK, prX, prY + 2.40f, prZ, 1.14f, 1.14f, 0.22f, 12, 0.54f, 0.36f, 0.20f)
        m.addBox(MatId.TIMBER_DARK, prX - 1.84f, prY + 0.68f, prZ, 0.42f, 3.72f, 0.42f, 0.42f, 0.28f, 0.16f)
        m.addBox(MatId.TIMBER_DARK, prX + 1.84f, prY + 0.68f, prZ, 0.42f, 3.72f, 0.42f, 0.42f, 0.28f, 0.16f)
        m.addBox(MatId.TIMBER_DARK, prX, prY + 3.92f, prZ, 4.40f, 0.52f, 0.58f, 0.44f, 0.30f, 0.18f)
        // Giant threaded oak screw spindle + cast-iron ratchet capstan collar + twin turning levers!
        m.addCylinder(MatId.TIMBER_BARN, prX, prY + 2.54f, prZ, 0.25f, 0.25f, 2.25f, 12, 0.88f, 0.78f, 0.62f, CustomWorldMat.WINERY_OAK_STAVE)
        m.addCylinder(MatId.CANVAS_COLOR, prX, prY + 2.74f, prZ, 0.42f, 0.42f, 0.36f, 10, 0.30f, 0.32f, 0.36f, CustomWorldMat.SMELTER_IRON)
        m.addBeam(MatId.TIMBER_BARN, prX - 1.82f, prY + 2.92f, prZ, prX + 1.82f, prY + 2.92f, prZ, 0.085f, 0.085f, 6, 0.76f, 0.58f, 0.36f, capEnds = true)
        m.addBeam(MatId.TIMBER_BARN, prX, prY + 2.92f, prZ - 1.68f, prX, prY + 2.92f, prZ + 1.68f, 0.085f, 0.085f, 6, 0.76f, 0.58f, 0.36f, capEnds = true)

        // B. 3 GIANT HAND-COOPERED FRENCH OAK FERMENTATION VATS (WINERY_OAK_STAVE) + TIMBER INSPECTION CATWALK!
        addUltraFermentationVat(m, 13.8f, -10.5f, rad = 1.48f, height = 2.72f)
        addUltraFermentationVat(m, 13.8f, -6.2f, rad = 1.48f, height = 2.72f)
        addUltraFermentationVat(m, 16.8f, -8.4f, rad = 1.36f, height = 2.52f)
        // Elevated timber catwalk bridge & ladder along the fermentation vats for the Master Vintner
        val catY = py + 2.38f
        m.addBox(MatId.TIMBER_BARN, 15.2f, catY, -8.4f, 1.15f, 0.14f, 4.8f, 0.84f, 0.76f, 0.66f, 0.5f, CustomWorldMat.WINERY_OAK_STAVE)
        // Slanted oak access ladder on south side of vat #2
        for (sx in floatArrayOf(-0.26f, 0.26f)) {
            m.addBeam(MatId.TIMBER_DARK, 15.35f + sx, py + 0.12f, -4.95f, 15.35f + sx, catY + 0.10f, -6.05f, 0.045f, 0.045f, 5, 0.46f, 0.32f, 0.18f)
        }
        for (r in 1..6) {
            val t = r / 7f
            m.addBeam(MatId.TIMBER_BARN, 15.08f, py + 0.12f + (catY - py) * t, -4.95f - 1.10f * t, 15.62f, py + 0.12f + (catY - py) * t, -4.95f - 1.10f * t, 0.028f, 0.028f, 4, 0.72f, 0.54f, 0.32f)
        }
        // Overhead copper juice-transfer pipe running from the Grape Press into the 3 Fermentation Vats!
        m.addBeam(MatId.ROOF_COPPER, prX + 1.1f, py + 3.45f, prZ, 13.8f, py + 3.45f, -10.5f, 0.10f, 0.10f, 8, 1.02f, 0.96f, 0.90f, CustomWorldMat.WINERY_COPPER_STILL)
        m.addBeam(MatId.ROOF_COPPER, prX + 1.1f, py + 3.45f, prZ, 13.8f, py + 3.45f, -6.2f, 0.10f, 0.10f, 8, 1.02f, 0.96f, 0.90f, CustomWorldMat.WINERY_COPPER_STILL)
        m.addBeam(MatId.ROOF_COPPER, 13.8f, py + 3.45f, -10.5f, 13.8f, py + 2.86f, -10.5f, 0.09f, 0.09f, 8, 1.02f, 0.96f, 0.90f, CustomWorldMat.WINERY_COPPER_STILL)
        m.addBeam(MatId.ROOF_COPPER, 13.8f, py + 3.45f, -6.2f, 13.8f, py + 2.86f, -6.2f, 0.09f, 0.09f, 8, 1.02f, 0.96f, 0.90f, CustomWorldMat.WINERY_COPPER_STILL)

        // Freshly delivered wicker baskets overflowing with purple & golden grapes staged beside the press!
        m.addWickerGrapeBasket(4.7f, m.gy(4.7f, -6.2f) + 0.08f, -6.2f, scale = 1.08f, variety = 0)
        m.addWickerGrapeBasket(4.9f, m.gy(4.9f, -7.6f) + 0.08f, -7.6f, scale = 1.02f, variety = 1)
        m.addWickerGrapeBasket(5.8f, m.gy(5.8f, -5.4f) + 0.08f, -5.4f, scale = 0.96f, variety = 2)
    }

    /** Massive open-top French oak fermentation vat with stone plinth, 4 forged-iron hoops, ruby must & brass sampling tap. */
    private fun addUltraFermentationVat(m: VineyardMeshBuilder, lcx: Float, lcz: Float, rad: Float, height: Float) {
        val y = m.gy(lcx, lcz) + 0.12f
        m.addShadowQuad(lcx, lcz, rad * 1.28f, rad * 1.28f)
        m.addCylinder(MatId.STONE_LIGHT, lcx, y - 0.06f, lcz, rad * 1.10f, rad * 1.05f, 0.30f, 14, 0.90f, 0.86f, 0.78f, CustomWorldMat.FORTRESS_PLINTH)
        m.addCylinder(MatId.TIMBER_BARN, lcx, y + 0.22f, lcz, rad, rad * 0.95f, height, 14, 0.94f, 0.88f, 0.80f, CustomWorldMat.WINERY_OAK_STAVE, capTop = false, uvRepeats = 3.5f)
        // 4 forged-iron barrel hoops
        for (hf in floatArrayOf(0.16f, 0.42f, 0.68f, 0.90f)) {
            val rHoop = rad * (1.025f - hf * 0.045f)
            m.addCylinder(MatId.CANVAS_COLOR, lcx, y + 0.22f + height * hf, lcz, rHoop, rHoop, 0.10f, 14, 0.28f, 0.30f, 0.34f, CustomWorldMat.SMELTER_IRON, capTop = false)
        }
        // Rich deep burgundy-ruby fermenting grape must brimming inside + floating foam highlight
        m.addCylinder(MatId.CANVAS_COLOR, lcx, y + 0.22f + height - 0.20f, lcz, rad * 0.91f, rad * 0.91f, 0.08f, 14, 0.48f, 0.08f, 0.22f)
        m.addCylinder(MatId.CANVAS_COLOR, lcx, y + 0.22f + height - 0.11f, lcz, rad * 0.56f, rad * 0.52f, 0.04f, 10, 0.74f, 0.32f, 0.44f)
        // Brass drainage & sampling spigot on front face
        m.addBeam(MatId.CANVAS_COLOR, lcx, y + 0.72f, lcz + rad * 0.96f, lcx, y + 0.72f, lcz + rad * 1.18f, 0.052f, 0.042f, 6, 1.02f, 0.86f, 0.36f, CustomWorldMat.RALLY_BRONZE_RELIEF, capEnds = true)
    }

    /** 4. Carved Octagonal Limestone Courtyard Fountain (Live Animated Water & Bronze Amphora Finial) + Estate Signpost. */
    fun buildCourtyardFountainAndSignpost(m: VineyardMeshBuilder) {
        val fx = 0f; val fz = 1.5f
        val fy = m.gy(fx, fz)
        m.addShadowQuad(fx, fz, 2.85f, 2.85f)

        // Two-step octagonal dressed-limestone podium & molded stone fountain rim
        m.addCylinder(MatId.STONE_LIGHT, fx, fy - 0.04f, fz, 2.65f, 2.58f, 0.22f, 8, 0.94f, 0.90f, 0.82f, CustomWorldMat.FORTRESS_PLINTH)
        m.addCylinder(MatId.STONE_LIGHT, fx, fy + 0.18f, fz, 2.28f, 2.24f, 0.68f, 8, 0.98f, 0.95f, 0.88f, CustomWorldMat.WINERY_CHATEAU_STONE, capTop = false)
        // Carved stone coping ring around basin rim (8 segments)
        for (i in 0 until 8) {
            val a0 = i * (TWO_PI / 8f); val a1 = (i + 1) * (TWO_PI / 8f)
            val am = (a0 + a1) * 0.5f
            val rMid = 2.12f
            m.addBox(MatId.STONE_LIGHT, fx + cos(am) * rMid, fy + 0.82f, fz + sin(am) * rMid, 1.72f, 0.16f, 0.34f, 0.98f, 0.96f, 0.90f, 0.5f, CustomWorldMat.PALACE_LIMESTONE, rotY = -am + PI.toFloat() * 0.5f)
        }
        // Live animated shimmering water basin (OCEAN_FS negative-U water quads covering the basin interior!)
        m.addWaterQuad(fx - 1.58f, fz - 1.58f, fx + 1.58f, fz + 1.58f, fy + 0.72f, depth = 0.52f, flow = 0.15f)

        // Fluted central stone fountain pedestal, 4 chased-bronze spouts, upper tazza bowl & gilded wine-amphora finial!
        m.addCylinder(MatId.STONE_LIGHT, fx, fy + 0.55f, fz, 0.52f, 0.36f, 1.38f, 8, 0.98f, 0.95f, 0.88f, CustomWorldMat.PALACE_LIMESTONE)
        m.addCylinder(MatId.STONE_LIGHT, fx, fy + 1.88f, fz, 0.98f, 0.84f, 0.28f, 10, 0.98f, 0.96f, 0.90f, CustomWorldMat.PALACE_LIMESTONE)
        m.addWaterQuad(fx - 0.56f, fz - 0.56f, fx + 0.56f, fz + 0.56f, fy + 2.12f, depth = 0.30f, flow = 0.22f)
        // 4 Chased-bronze water spouts around the central column
        for (i in 0 until 4) {
            val a = i * (TWO_PI / 4f) + PI.toFloat() * 0.25f
            val ca = cos(a); val sa = sin(a)
            m.addBeam(MatId.CANVAS_COLOR, fx + ca * 0.38f, fy + 1.62f, fz + sa * 0.38f, fx + ca * 0.74f, fy + 1.54f, fz + sa * 0.74f, 0.055f, 0.042f, 6, 1.02f, 0.86f, 0.36f, CustomWorldMat.RALLY_BRONZE_RELIEF, capEnds = true)
        }
        // Sculpted bronze wine-amphora & burgundy grape finial crowning the fountain
        m.addCylinder(MatId.CANVAS_COLOR, fx, fy + 2.14f, fz, 0.16f, 0.32f, 0.36f, 10, 1.02f, 0.86f, 0.36f, CustomWorldMat.RALLY_BRONZE_RELIEF)
        m.addCylinder(MatId.CANVAS_COLOR, fx, fy + 2.50f, fz, 0.32f, 0.14f, 0.28f, 10, 1.02f, 0.86f, 0.36f, CustomWorldMat.RALLY_BRONZE_RELIEF)
        m.addSphere(MatId.CANVAS_COLOR, fx, fy + 2.90f, fz, 0.18f, 0.22f, 0.18f, 4, 8, 0.66f, 0.14f, 0.28f)

        // Classic Anno Wrought-Iron & Oak Estate Guild Signpost flanking the North Harvest Lane (lx = -3.4, lz = -13.6)
        val spX = -3.4f; val spZ = -13.6f
        val spY = m.gy(spX, spZ)
        m.addBox(MatId.STONE_LIGHT, spX, spY - 0.06f, spZ, 0.68f, 0.56f, 0.68f, 0.92f, 0.88f, 0.80f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.TIMBER_DARK, spX, spY + 0.50f, spZ, 0.22f, 3.35f, 0.22f, 0.42f, 0.28f, 0.16f)
        m.addBeam(MatId.CANVAS_COLOR, spX, spY + 3.45f, spZ, spX + 1.38f, spY + 3.45f, spZ, 0.036f, 0.030f, 5, 0.28f, 0.30f, 0.34f, CustomWorldMat.SMELTER_IRON)
        m.addBeam(MatId.CANVAS_COLOR, spX, spY + 2.86f, spZ, spX + 0.92f, spY + 3.45f, spZ, 0.024f, 0.024f, 4, 0.28f, 0.30f, 0.34f, CustomWorldMat.SMELTER_IRON)
        m.addBox(MatId.CANVAS_COLOR, spX + 0.80f, spY + 2.66f, spZ, 0.94f, 0.68f, 0.08f, 1.02f, 0.88f, 0.38f, 0.8f, CustomWorldMat.RALLY_BRONZE_RELIEF)
        m.addWroughtIronLantern(spX + 1.38f, spY + 2.98f, spZ, scale = 0.82f)
    }

    /** 5. South Shaded Vaulted Oak-Barrel Aging Arcade ("오크통 숙성고", 16 Bilged Hand-Coopered French Oak Barrels!). */
    fun buildSouthBarrelAgingArcade(m: VineyardMeshBuilder) {
        val agx = -6.8f; val agz = 11.4f
        val agy = m.gy(agx, agz)
        m.addShadowQuad(agx, agz, 11.2f, 4.0f)

        // Raised stone cellar floor plinth
        m.addBox(MatId.STONE_LIGHT, agx, agy - 0.14f, agz, 20.6f, 0.32f, 6.4f, 0.88f, 0.84f, 0.76f, 0.45f, CustomWorldMat.FORTRESS_PLINTH)

        // Dressed Bordeaux limestone rear cellar wall + end walls + exterior stone buttresses
        val wallH = 3.78f
        m.addBox(MatId.STONE_LIGHT, agx, agy + 0.16f, agz + 2.76f, 20.0f, wallH, 0.56f, 0.98f, 0.95f, 0.88f, 0.44f, CustomWorldMat.WINERY_CHATEAU_STONE)
        for (sx in floatArrayOf(-9.72f, 9.72f)) {
            m.addBox(MatId.STONE_LIGHT, agx + sx, agy + 0.16f, agz, 0.56f, wallH, 6.08f, 0.98f, 0.95f, 0.88f, 0.44f, CustomWorldMat.WINERY_CHATEAU_STONE)
        }
        // 5 Heavy stone-footed front arcade piers + curved oak knee-braces + hanging lanterns!
        val colOffsets = floatArrayOf(-9.6f, -4.8f, 0f, 4.8f, 9.6f)
        for (pxOff in colOffsets) {
            val cX = agx + pxOff; val cZ = agz - 2.76f
            val cY = m.gy(cX, cZ)
            m.addTaperedBox(MatId.STONE_LIGHT, cX, cY - 0.04f, cZ, 0.80f, 0.80f, 0.64f, 0.64f, 0.78f, 0.92f, 0.88f, 0.80f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            m.addBox(MatId.TIMBER_DARK, cX, cY + 0.74f, cZ, 0.36f, (agy + wallH + 0.16f) - (cY + 0.74f), 0.36f, 0.42f, 0.28f, 0.16f)
            if (pxOff > -9.0f) {
                m.addBeam(MatId.TIMBER_DARK, cX, agy + wallH - 0.85f, cZ, cX - 1.15f, agy + wallH + 0.06f, cZ, 0.085f, 0.085f, 5, 0.44f, 0.30f, 0.16f)
            }
            if (pxOff < 9.0f) {
                m.addBeam(MatId.TIMBER_DARK, cX, agy + wallH - 0.85f, cZ, cX + 1.15f, agy + wallH + 0.06f, cZ, 0.085f, 0.085f, 5, 0.44f, 0.30f, 0.16f)
            }
        }
        m.addBox(MatId.TIMBER_DARK, agx, agy + wallH - 0.04f, agz - 2.76f, 20.0f, 0.28f, 0.34f, 0.42f, 0.28f, 0.16f)
        for (lxOff in floatArrayOf(-7.2f, -2.4f, 2.4f, 7.2f)) {
            m.addBeam(MatId.CANVAS_COLOR, agx + lxOff, agy + wallH, agz - 2.76f, agx + lxOff, agy + wallH - 0.54f, agz - 2.76f, 0.022f, 0.022f, 4, 0.28f, 0.30f, 0.34f, CustomWorldMat.SMELTER_IRON)
            m.addWroughtIronLantern(agx + lxOff, agy + wallH - 0.92f, agz - 2.76f, scale = 0.84f)
        }

        // Curved Terracotta Barrel-Tile Gable Roof protecting the aging oak casks + Exposed Eave Rafters!
        val eaveY = agy + wallH + 0.16f
        val ridgeY = eaveY + 2.38f
        val rHW = 10.65f; val rHD = 3.55f
        for (ri in -10..10) {
            m.addBeam(MatId.TIMBER_DARK, agx + ri * 0.98f, eaveY - 0.12f, agz - rHD + 0.06f, agx + ri * 0.98f, eaveY + 0.36f, agz - 2.5f, 0.07f, 0.07f, 5, 0.44f, 0.30f, 0.18f)
        }
        m.addQuad(MatId.ROOF_TERRACOTTA, agx - rHW, eaveY, agz + rHD, agx + rHW, eaveY, agz + rHD, agx + rHW, ridgeY, agz, agx - rHW, ridgeY, agz, 0f, 0f, 9.2f, 2.2f, 0.94f, 0.90f, 0.84f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE)
        m.addQuad(MatId.ROOF_TERRACOTTA, agx + rHW, eaveY, agz - rHD, agx - rHW, eaveY, agz - rHD, agx - rHW, ridgeY, agz, agx + rHW, ridgeY, agz, 0f, 0f, 9.2f, 2.2f, 1.00f, 0.96f, 0.90f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE)
        m.addTri(MatId.STONE_LIGHT, agx + 9.72f, eaveY, agz + 3.0f, agx + 9.72f, eaveY, agz - 3.0f, agx + 9.72f, ridgeY, agz, 0f, 0f, 2f, 0f, 1f, 1.2f, 0.96f, 0.93f, 0.86f, CustomWorldMat.WINERY_CHATEAU_STONE)
        m.addTri(MatId.STONE_LIGHT, agx - 9.72f, eaveY, agz - 3.0f, agx - 9.72f, eaveY, agz + 3.0f, agx - 9.72f, ridgeY, agz, 0f, 0f, 2f, 0f, 1f, 1.2f, 0.92f, 0.89f, 0.82f, CustomWorldMat.WINERY_CHATEAU_STONE)
        m.addBeam(MatId.ROOF_TERRACOTTA, agx - rHW - 0.10f, ridgeY + 0.05f, agz, agx + rHW + 0.10f, ridgeY + 0.05f, agz, 0.14f, 0.14f, 7, 0.96f, 0.54f, 0.30f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE, capEnds = true)

        // Heavy notched oak sleeper rails + 16 ULTRA-DETAILED BILGED FRENCH OAK WINE CASKS (WINERY_OAK_STAVE + Iron Hoops + Bronze Spigots!)
        m.addBox(MatId.TIMBER_DARK, agx, agy + 0.18f, agz + 0.45f, 18.8f, 0.24f, 1.28f, 0.40f, 0.26f, 0.15f)
        // Bottom tier: 10 sculpted bilged horizontal oak wine casks facing the courtyard (-Z) with gleaming bronze taps!
        for (bi in 0 until 10) {
            val bxL = agx - 8.32f + bi * 1.85f
            val byL = m.gy(bxL, agz + 0.45f) + 0.40f
            addUltraHorizontalWineCaskZ(m, bxL, byL + 0.58f, agz + 0.45f, radius = 0.56f, length = 1.66f)
        }
        // Upper tier: 6 sculpted bilged oak wine casks cradled cleanly between bottom barrels!
        for (bi in 0 until 6) {
            val bxL = agx - 6.48f + bi * 2.60f
            val byL = m.gy(bxL, agz + 0.45f) + 0.40f
            addUltraHorizontalWineCaskZ(m, bxL, byL + 1.62f, agz + 0.45f, radius = 0.52f, length = 1.54f)
        }
    }

    /** 6. SE Vine-Draped Wine Bottling & Tasting Pergola + 4-Wheeled Spoked European Wine-Cask Delivery Wagon! */
    fun buildBottlingPergolaAndDeliveryWagon(m: VineyardMeshBuilder) {
        val botX = 12.6f; val botZ = 11.2f
        val botY = m.gy(botX, botZ)
        m.addShadowQuad(botX, botZ, 4.4f, 3.0f)

        // Vine-draped timber tasting & bottling pergola sheltering the SE bottling bench!
        val pHW = 3.65f; val pHD = 2.25f; val pH = 3.28f
        for (sx in floatArrayOf(-pHW, pHW)) {
            for (sz in floatArrayOf(-pHD, pHD)) {
                val py = m.gy(botX + sx, botZ + sz)
                m.addBox(MatId.STONE_LIGHT, botX + sx, py - 0.06f, botZ + sz, 0.52f, 0.42f, 0.52f, 0.92f, 0.88f, 0.80f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
                m.addBox(MatId.TIMBER_DARK, botX + sx, py + 0.34f, botZ + sz, 0.24f, pH - 0.34f, 0.24f, 0.44f, 0.30f, 0.18f)
            }
        }
        // Overhead trellis beams + living alpha-cutout climbing grapevine canopy + hanging wine grapes!
        m.addBox(MatId.TIMBER_DARK, botX, botY + pH, botZ - pHD, pHW * 2f + 0.7f, 0.20f, 0.22f, 0.44f, 0.30f, 0.18f)
        m.addBox(MatId.TIMBER_DARK, botX, botY + pH, botZ + pHD, pHW * 2f + 0.7f, 0.20f, 0.22f, 0.44f, 0.30f, 0.18f)
        for (ri in -4..4) {
            val rx = botX + ri * 0.88f
            m.addBox(MatId.TIMBER_BARN, rx, botY + pH + 0.18f, botZ, 0.10f, 0.12f, pHD * 2f + 0.8f, 0.64f, 0.46f, 0.26f)
            if (ri % 2 == 0) {
                m.addSphere(MatId.TREE_LEAVES, rx, botY + pH + 0.38f, botZ, 0.74f, 0.18f, 1.35f, 3, 6, 0.86f, 0.96f, 0.80f, CustomWorldMat.VINEYARD_GRAPE_FOLIAGE, uvRepeat = 2.2f)
                for (k in 0 until 3) {
                    val a = k * 2.1f + ri
                    m.addLeafBoughCard(
                        rx, botY + pH + 0.36f, botZ + (k - 1) * 0.85f,
                        cos(a) * 0.6f, 0.25f, sin(a) * 0.8f,
                        0.85f, 0.66f, sin(a) * 0.4f,
                        rx, botY + pH + 0.45f, botZ,
                        isConifer = false, tileIdx = ri + k + 5,
                        sr = 0.64f, sg = 0.90f, sb = 0.46f, innerAo = 0.72f, tipAo = 1.08f
                    )
                }
                m.addHangingGrapeBunch(rx + 0.14f, botY + pH - 0.04f, botZ - 0.65f, variety = (ri + 4) % 3, scale = 0.86f)
                m.addHangingGrapeBunch(rx - 0.14f, botY + pH - 0.04f, botZ + 0.65f, variety = (ri + 5) % 3, scale = 0.86f)
            }
        }
        m.addWroughtIronLantern(botX, botY + pH - 0.56f, botZ, scale = 0.86f)

        // Heavy Oak Bottling & Corking Bench stocked with Wooden Export Crates & Emerald/Ruby Wine Bottles!
        m.addBox(MatId.TIMBER_BARN, botX, botY + 0.86f, botZ, 5.2f, 0.16f, 1.65f, 0.90f, 0.84f, 0.74f, 0.5f, CustomWorldMat.WINERY_OAK_STAVE)
        for (lxOff in floatArrayOf(-2.25f, 0f, 2.25f)) {
            for (lzOff in floatArrayOf(-0.62f, 0.62f)) {
                m.addBox(MatId.TIMBER_DARK, botX + lxOff, botY, botZ + lzOff, 0.15f, 0.88f, 0.15f, 0.42f, 0.28f, 0.16f)
            }
        }
        // 3 Slatted Wine-Bottle Export Crates filled with glistening dark-emerald glass bottles & gold foil caps!
        for (ci in -1..1) {
            val cxL = botX + ci * 1.48f
            m.addBox(MatId.TIMBER_BARN, cxL, botY + 1.02f, botZ + 0.08f, 1.16f, 0.42f, 0.92f, 0.84f, 0.72f, 0.54f, 0.6f, CustomWorldMat.WINERY_OAK_STAVE)
            for (bx in floatArrayOf(-0.30f, 0f, 0.30f)) {
                for (bz in floatArrayOf(-0.20f, 0.20f)) {
                    // Emerald glass wine bottle body + tapered neck + gold wax seal cap!
                    m.addCylinder(MatId.ROOF_COPPER, cxL + bx, botY + 1.24f, botZ + 0.08f + bz, 0.072f, 0.068f, 0.28f, 7, 0.12f, 0.42f, 0.22f)
                    m.addCylinder(MatId.ROOF_COPPER, cxL + bx, botY + 1.52f, botZ + 0.08f + bz, 0.066f, 0.028f, 0.14f, 7, 0.14f, 0.46f, 0.24f)
                    m.addCylinder(MatId.CANVAS_COLOR, cxL + bx, botY + 1.66f, botZ + 0.08f + bz, 0.030f, 0.030f, 0.055f, 6, 0.98f, 0.82f, 0.32f, CustomWorldMat.PALACE_GOLD)
                }
            }
        }
        // Gravity bottling mini-cask & upright reserve barrels flanking the pergola
        addUltraOakWineBarrel(m, botX - 4.35f, m.gy(botX - 4.35f, botZ + 0.4f), botZ + 0.4f, radius = 0.44f, height = 1.08f)
        addUltraOakWineBarrel(m, botX - 4.35f, m.gy(botX - 4.35f, botZ - 0.75f), botZ - 0.75f, radius = 0.42f, height = 1.04f)
        addUltraOakWineBarrel(m, botX + 4.35f, m.gy(botX + 4.35f, botZ + 0.2f), botZ + 0.2f, radius = 0.44f, height = 1.08f)

        // AUTHENTIC 4-WHEELED SPOKED EUROPEAN WINE-CASK DELIVERY WAGON parked near East Dispatch Gate (lx = 11.4, lz = 3.2)!
        val wX = 11.4f; val wZ = 3.2f
        val wY = m.gy(wX, wZ)
        m.addShadowQuad(wX, wZ, 2.75f, 1.65f)
        // Rear tall 12-spoke wheels + front steerable 12-spoke wheels (matching locked village carriage quality!)
        val rearX = wX - 1.08f; val frontX = wX + 1.08f
        val trackZ = 0.96f
        m.addSpokedWagonWheel(rearX, wY + 0.64f, wZ - trackZ, radius = 0.64f, rimWidth = 0.11f, spokes = 12)
        m.addSpokedWagonWheel(rearX, wY + 0.64f, wZ + trackZ, radius = 0.64f, rimWidth = 0.11f, spokes = 12)
        m.addSpokedWagonWheel(frontX, wY + 0.50f, wZ - trackZ, radius = 0.50f, rimWidth = 0.10f, spokes = 10)
        m.addSpokedWagonWheel(frontX, wY + 0.50f, wZ + trackZ, radius = 0.50f, rimWidth = 0.10f, spokes = 10)
        // Axles, undercarriage bolster & mortised oak wagon bed with slatted cargo rails
        m.addBeam(MatId.TIMBER_DARK, rearX, wY + 0.64f, wZ - trackZ, rearX, wY + 0.64f, wZ + trackZ, 0.075f, 0.075f, 6, 0.42f, 0.28f, 0.16f)
        m.addBeam(MatId.TIMBER_DARK, frontX, wY + 0.50f, wZ - trackZ, frontX, wY + 0.50f, wZ + trackZ, 0.070f, 0.070f, 6, 0.42f, 0.28f, 0.16f)
        m.addBox(MatId.TIMBER_DARK, wX, wY + 0.86f, wZ, 3.45f, 0.16f, 1.72f, 0.48f, 0.32f, 0.18f)
        for (sz in floatArrayOf(-0.82f, 0.82f)) {
            m.addBox(MatId.TIMBER_BARN, wX - 0.18f, wY + 1.02f, wZ + sz, 2.75f, 0.42f, 0.09f, 0.86f, 0.78f, 0.68f, 0.5f, CustomWorldMat.WINERY_OAK_STAVE)
            for (pi in -2..2) {
                m.addBox(MatId.TIMBER_DARK, wX - 0.18f + pi * 0.62f, wY + 1.00f, wZ + sz * 1.04f, 0.09f, 0.52f, 0.08f, 0.38f, 0.24f, 0.14f)
            }
        }
        // Driver's bench seat + front footboard + brass coach lantern + twin forward draught shafts
        m.addBox(MatId.TIMBER_DARK, wX + 1.38f, wY + 1.34f, wZ, 0.46f, 0.14f, 1.62f, 0.46f, 0.30f, 0.18f)
        m.addBox(MatId.TIMBER_DARK, wX + 1.22f, wY + 1.48f, wZ, 0.10f, 0.36f, 1.62f, 0.42f, 0.28f, 0.16f)
        m.addWroughtIronLantern(wX + 1.56f, wY + 1.44f, wZ + 0.82f, scale = 0.68f)
        for (sz in floatArrayOf(-0.48f, 0.48f)) {
            m.addBeam(MatId.TIMBER_BARN, wX + 1.62f, wY + 0.88f, wZ + sz, wX + 3.45f, wY + 0.96f, wZ + sz * 0.88f, 0.055f, 0.045f, 5, 0.64f, 0.46f, 0.26f, capEnds = true)
        }
        // 3 Bilged Iron-Hooped French Oak Wine Barrels loaded securely on the dispatch wagon!
        addUltraHorizontalWineCaskZ(m, wX - 0.86f, wY + 1.48f, wZ, radius = 0.46f, length = 1.38f)
        addUltraHorizontalWineCaskZ(m, wX + 0.18f, wY + 1.48f, wZ, radius = 0.46f, length = 1.38f)
        addUltraHorizontalWineCaskZ(m, wX - 0.34f, wY + 2.28f, wZ, radius = 0.42f, length = 1.30f)
    }

    /** 7. Living-Leaf Italian Cypress Sentinels, Mediterranean Olive Trees & Estate Sentinel Roses! */
    fun buildEstateBotanicalGroves(m: VineyardMeshBuilder) {
        // Flanking Italian Cypress sentinels outside the North & East Gates + West Château flank
        m.addItalianCypressTree(-5.2f, -18.5f, scale = 1.12f, seed = 11)
        m.addItalianCypressTree(5.2f, -18.5f, scale = 1.08f, seed = 17)
        m.addItalianCypressTree(22.1f, -5.2f, scale = 1.10f, seed = 23)
        m.addItalianCypressTree(22.1f, 5.2f, scale = 1.06f, seed = 29)
        m.addItalianCypressTree(-22.2f, -11.5f, scale = 1.18f, seed = 31)
        m.addItalianCypressTree(-22.2f, 2.5f, scale = 1.12f, seed = 37)

        // Gnarled living-leaf Mediterranean Olive trees gracing courtyard corners & south exterior
        m.addMediterraneanOliveTree(-17.8f, 3.8f, scale = 0.92f, seed = 41)
        m.addMediterraneanOliveTree(18.6f, 14.2f, scale = 0.96f, seed = 47)
        m.addMediterraneanOliveTree(-18.5f, 18.8f, scale = 1.04f, seed = 53)
        m.addMediterraneanOliveTree(8.5f, 18.8f, scale = 0.98f, seed = 59)

        // Classic European crimson & blush Sentinel Rose bushes framing the Fountain, Gates & Château Portal
        m.addSentinelRoseBush(-3.6f, 1.5f, pinkTone = false, seed = 3)
        m.addSentinelRoseBush(3.6f, 1.5f, pinkTone = true, seed = 7)
        m.addSentinelRoseBush(-4.4f, -15.4f, pinkTone = false, seed = 13)
        m.addSentinelRoseBush(4.4f, -15.4f, pinkTone = true, seed = 19)
        m.addSentinelRoseBush(-17.4f, -2.6f, pinkTone = false, seed = 23)
    }

    // =========================================================================
    // Bespoke Winery Architectural & Cooperage Helpers
    // =========================================================================

    /** True curved Bordeaux limestone voussoir arch aligned along X (spanning passage along Z). */
    private fun addChateauArchZ(
        m: VineyardMeshBuilder,
        cx: Float, springY: Float, cz: Float,
        innerR: Float, outerR: Float, depth: Float,
        segments: Int = 12,
        spandrelTopY: Float = Float.NaN
    ) {
        val halfD = depth * 0.5f
        val dStep = PI.toFloat() / segments
        for (i in 0 until segments) {
            val a0 = i * dStep; val a1 = (i + 1) * dStep
            val isKey = (i == segments / 2 || (segments % 2 == 0 && i == segments / 2 - 1))
            val isRaised = (i % 2 == 0) || isKey
            val rIn = if (isKey) innerR - 0.05f else innerR
            val rOut = if (isKey) outerR + 0.16f else if (isRaised) outerR + 0.05f else outerR
            val zOff = if (isKey) halfD + 0.10f else if (isRaised) halfD + 0.04f else halfD
            val c0 = cos(a0); val s0 = sin(a0); val c1 = cos(a1); val s1 = sin(a1)
            val xIn0 = cx + c0 * rIn; val yIn0 = springY + s0 * rIn
            val xIn1 = cx + c1 * rIn; val yIn1 = springY + s1 * rIn
            val xOut0 = cx + c0 * rOut; val yOut0 = springY + s0 * rOut
            val xOut1 = cx + c1 * rOut; val yOut1 = springY + s1 * rOut
            val cMat = if (isKey) CustomWorldMat.PALACE_LIMESTONE else CustomWorldMat.WINERY_CHATEAU_STONE
            val t = if (isKey) 0.99f else if (isRaised) 0.96f else 0.90f
            m.addQuad(MatId.STONE_LIGHT, xIn0, yIn0, cz - zOff, xOut0, yOut0, cz - zOff, xOut1, yOut1, cz - zOff, xIn1, yIn1, cz - zOff, 0f, 0f, 0.7f, 0.7f, t, t * 0.97f, t * 0.92f, cMat)
            m.addQuad(MatId.STONE_LIGHT, xOut0, yOut0, cz + zOff, xIn0, yIn0, cz + zOff, xIn1, yIn1, cz + zOff, xOut1, yOut1, cz + zOff, 0f, 0f, 0.7f, 0.7f, t * 0.95f, t * 0.92f, t * 0.87f, cMat)
            m.addQuad(MatId.STONE_LIGHT, xIn0, yIn0, cz + zOff, xIn0, yIn0, cz - zOff, xIn1, yIn1, cz - zOff, xIn1, yIn1, cz + zOff, 0f, 0f, 0.8f, 0.5f, 0.74f, 0.71f, 0.64f, CustomWorldMat.WINERY_CHATEAU_STONE)
            m.addQuad(MatId.STONE_LIGHT, xOut0, yOut0, cz - zOff, xOut0, yOut0, cz + zOff, xOut1, yOut1, cz + zOff, xOut1, yOut1, cz - zOff, 0f, 0f, 0.8f, 0.5f, t * 1.02f, t * 0.99f, t * 0.94f, cMat)
            if (!spandrelTopY.isNaN()) {
                val sx0 = cx + c0 * outerR; val sy0 = springY + s0 * outerR
                val sx1 = cx + c1 * outerR; val sy1 = springY + s1 * outerR
                if (spandrelTopY > sy0 + 0.02f || spandrelTopY > sy1 + 0.02f) {
                    val top0 = max(spandrelTopY, sy0); val top1 = max(spandrelTopY, sy1)
                    val spZ = halfD - 0.03f
                    m.addQuad(MatId.STONE_LIGHT, sx0, sy0, cz - spZ, sx0, top0, cz - spZ, sx1, top1, cz - spZ, sx1, sy1, cz - spZ, 0f, 0f, 0.5f, 0.6f, 0.96f, 0.93f, 0.87f, CustomWorldMat.WINERY_CHATEAU_STONE)
                    m.addQuad(MatId.STONE_LIGHT, sx1, sy1, cz + spZ, sx1, top1, cz + spZ, sx0, top0, cz + spZ, sx0, sy0, cz + spZ, 0f, 0f, 0.5f, 0.6f, 0.92f, 0.89f, 0.83f, CustomWorldMat.WINERY_CHATEAU_STONE)
                }
            }
        }
    }

    /** True curved Bordeaux limestone voussoir arch aligned along Z (spanning East passage along X). */
    private fun addChateauArchX(
        m: VineyardMeshBuilder,
        cx: Float, springY: Float, cz: Float,
        innerR: Float, outerR: Float, depth: Float,
        segments: Int = 12,
        spandrelTopY: Float = Float.NaN
    ) {
        val halfD = depth * 0.5f
        val dStep = PI.toFloat() / segments
        for (i in 0 until segments) {
            val a0 = i * dStep; val a1 = (i + 1) * dStep
            val isKey = (i == segments / 2 || (segments % 2 == 0 && i == segments / 2 - 1))
            val isRaised = (i % 2 == 0) || isKey
            val rIn = if (isKey) innerR - 0.05f else innerR
            val rOut = if (isKey) outerR + 0.16f else if (isRaised) outerR + 0.05f else outerR
            val xOff = if (isKey) halfD + 0.10f else if (isRaised) halfD + 0.04f else halfD
            val c0 = cos(a0); val s0 = sin(a0); val c1 = cos(a1); val s1 = sin(a1)
            val zIn0 = cz + c0 * rIn; val yIn0 = springY + s0 * rIn
            val zIn1 = cz + c1 * rIn; val yIn1 = springY + s1 * rIn
            val zOut0 = cz + c0 * rOut; val yOut0 = springY + s0 * rOut
            val zOut1 = cz + c1 * rOut; val yOut1 = springY + s1 * rOut
            val cMat = if (isKey) CustomWorldMat.PALACE_LIMESTONE else CustomWorldMat.WINERY_CHATEAU_STONE
            val t = if (isKey) 0.99f else if (isRaised) 0.96f else 0.90f
            m.addQuad(MatId.STONE_LIGHT, cx + xOff, yIn0, zIn0, cx + xOff, yOut0, zOut0, cx + xOff, yOut1, zOut1, cx + xOff, yIn1, zIn1, 0f, 0f, 0.7f, 0.7f, t, t * 0.97f, t * 0.92f, cMat)
            m.addQuad(MatId.STONE_LIGHT, cx - xOff, yOut0, zOut0, cx - xOff, yIn0, zIn0, cx - xOff, yIn1, zIn1, cx - xOff, yOut1, zOut1, 0f, 0f, 0.7f, 0.7f, t * 0.95f, t * 0.92f, t * 0.87f, cMat)
            m.addQuad(MatId.STONE_LIGHT, cx - xOff, yIn0, zIn0, cx + xOff, yIn0, zIn0, cx + xOff, yIn1, zIn1, cx - xOff, yIn1, zIn1, 0f, 0f, 0.8f, 0.5f, 0.74f, 0.71f, 0.64f, CustomWorldMat.WINERY_CHATEAU_STONE)
            m.addQuad(MatId.STONE_LIGHT, cx + xOff, yOut0, zOut0, cx - xOff, yOut0, zOut0, cx - xOff, yOut1, zOut1, cx + xOff, yOut1, zOut1, 0f, 0f, 0.8f, 0.5f, t * 1.02f, t * 0.99f, t * 0.94f, cMat)
            if (!spandrelTopY.isNaN()) {
                val sz0 = cz + c0 * outerR; val sy0 = springY + s0 * outerR
                val sz1 = cz + c1 * outerR; val sy1 = springY + s1 * outerR
                if (spandrelTopY > sy0 + 0.02f || spandrelTopY > sy1 + 0.02f) {
                    val top0 = max(spandrelTopY, sy0); val top1 = max(spandrelTopY, sy1)
                    val spX = halfD - 0.03f
                    m.addQuad(MatId.STONE_LIGHT, cx + spX, sy0, sz0, cx + spX, top0, sz0, cx + spX, top1, sz1, cx + spX, sy1, sz1, 0f, 0f, 0.5f, 0.6f, 0.96f, 0.93f, 0.87f, CustomWorldMat.WINERY_CHATEAU_STONE)
                    m.addQuad(MatId.STONE_LIGHT, cx - spX, sy1, sz1, cx - spX, top1, sz1, cx - spX, top0, sz0, cx - spX, sy0, sz0, 0f, 0f, 0.5f, 0.6f, 0.92f, 0.89f, 0.83f, CustomWorldMat.WINERY_CHATEAU_STONE)
                }
            }
        }
    }

    /** Ultra-detailed upright bilged French oak wine barrel using WINERY_OAK_STAVE + 4 forged-iron hoops! */
    private fun addUltraOakWineBarrel(
        m: VineyardMeshBuilder,
        lx: Float, yBase: Float, lz: Float,
        radius: Float = 0.42f, height: Float = 1.02f
    ) {
        val bellyR = radius * 1.16f
        val endR = radius * 0.88f
        val h1 = height * 0.28f; val h2 = height * 0.44f; val h3 = height * 0.28f
        m.addCylinder(MatId.TIMBER_BARN, lx, yBase, lz, endR, bellyR, h1, 12, 0.92f, 0.86f, 0.78f, CustomWorldMat.WINERY_OAK_STAVE, capTop = false, aoBot = 0.80f, uvRepeats = 2.5f)
        m.addCylinder(MatId.TIMBER_BARN, lx, yBase + h1, lz, bellyR, bellyR, h2, 12, 0.96f, 0.90f, 0.82f, CustomWorldMat.WINERY_OAK_STAVE, capTop = false, aoBot = 0.95f, uvRepeats = 2.5f)
        m.addCylinder(MatId.TIMBER_BARN, lx, yBase + h1 + h2, lz, bellyR, endR, h3, 12, 0.92f, 0.86f, 0.78f, CustomWorldMat.WINERY_OAK_STAVE, capTop = true, aoBot = 0.98f, uvRepeats = 2.5f)
        for (pair in arrayOf(0.10f to endR * 1.045f, 0.34f to bellyR * 1.025f, 0.66f to bellyR * 1.025f, 0.88f to endR * 1.045f)) {
            m.addCylinder(MatId.CANVAS_COLOR, lx, yBase + height * pair.first, lz, pair.second, pair.second, 0.056f, 12, 0.28f, 0.30f, 0.34f, CustomWorldMat.SMELTER_IRON, capTop = false)
        }
    }

    /** Ultra-detailed bilged horizontal French oak wine cask along Z (spigot facing -Z courtyard) with WINERY_OAK_STAVE & forged-iron hoops! */
    private fun addUltraHorizontalWineCaskZ(
        m: VineyardMeshBuilder,
        cx: Float, cy: Float, cz: Float,
        radius: Float = 0.54f, length: Float = 1.60f
    ) {
        val hl = length * 0.5f
        val bellyR = radius * 1.13f
        val endR = radius * 0.89f
        // Timber chock wedges underneath
        m.addBox(MatId.TIMBER_DARK, cx, cy - radius - 0.07f, cz - hl * 0.46f, radius * 1.72f, 0.15f, 0.14f, 0.48f, 0.32f, 0.18f)
        m.addBox(MatId.TIMBER_DARK, cx, cy - radius - 0.07f, cz + hl * 0.46f, radius * 1.72f, 0.15f, 0.14f, 0.48f, 0.32f, 0.18f)
        // 3-section bilged horizontal French oak stave drum along Z
        m.addBeam(MatId.TIMBER_BARN, cx, cy, cz - hl, cx, cy, cz - hl * 0.42f, endR, bellyR, 12, 0.92f, 0.86f, 0.78f, CustomWorldMat.WINERY_OAK_STAVE, capEnds = true)
        m.addBeam(MatId.TIMBER_BARN, cx, cy, cz - hl * 0.42f, cx, cy, cz + hl * 0.42f, bellyR, bellyR, 12, 0.98f, 0.92f, 0.84f, CustomWorldMat.WINERY_OAK_STAVE)
        m.addBeam(MatId.TIMBER_BARN, cx, cy, cz + hl * 0.42f, cx, cy, cz + hl, bellyR, endR, 12, 0.92f, 0.86f, 0.78f, CustomWorldMat.WINERY_OAK_STAVE, capEnds = true)
        // 4 forged-iron hoops + gleaming bronze tap spigot facing -Z courtyard!
        for (hp in arrayOf(-0.84f to endR * 1.04f, -0.34f to bellyR * 1.03f, 0.34f to bellyR * 1.03f, 0.84f to endR * 1.04f)) {
            m.addBeam(MatId.CANVAS_COLOR, cx, cy, cz + hl * hp.first - 0.03f, cx, cy, cz + hl * hp.first + 0.03f, hp.second, hp.second, 12, 0.28f, 0.30f, 0.34f, CustomWorldMat.SMELTER_IRON)
        }
        m.addBeam(MatId.CANVAS_COLOR, cx, cy - radius * 0.26f, cz - hl, cx, cy - radius * 0.26f, cz - hl - 0.16f, 0.036f, 0.028f, 6, 1.02f, 0.86f, 0.36f, CustomWorldMat.RALLY_BRONZE_RELIEF, capEnds = true)
    }

    /** Photorealistic 6-pane Bordeaux château casement window facing +Z or -Z with claret-burgundy louvered shutters & geranium box! */
    private fun addRealisticWineryWindowZ(
        m: VineyardMeshBuilder,
        wx: Float, wy: Float, wz: Float,
        facingZ: Float,
        hasFlowerBox: Boolean,
        w: Float = 1.24f, h: Float = 1.50f
    ) {
        val s = facingZ
        val hw = w * 0.5f
        // 1. Carved limestone sill, brackets, stepped lintel & keystone
        m.addBox(MatId.STONE_LIGHT, wx, wy - 0.14f, wz + s * 0.12f, w + 0.38f, 0.14f, 0.28f, 0.98f, 0.95f, 0.88f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.STONE_LIGHT, wx - hw + 0.06f, wy - 0.26f, wz + s * 0.11f, 0.16f, 0.14f, 0.22f, 0.92f, 0.89f, 0.82f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.STONE_LIGHT, wx + hw - 0.06f, wy - 0.26f, wz + s * 0.11f, 0.16f, 0.14f, 0.22f, 0.92f, 0.89f, 0.82f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.STONE_LIGHT, wx, wy + h + 0.04f, wz + s * 0.10f, w + 0.42f, 0.18f, 0.24f, 0.98f, 0.95f, 0.88f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
        m.addTaperedBox(MatId.STONE_LIGHT, wx, wy + h + 0.02f, wz + s * 0.14f, 0.24f, 0.26f, 0.34f, 0.28f, 0.24f, 1.00f, 0.97f, 0.90f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)

        // 2. Deep recessed dark-oak outer box frame
        val frameD = 0.14f
        m.addBox(MatId.TIMBER_DARK, wx - hw - 0.04f, wy, wz + s * 0.06f, 0.10f, h + 0.04f, frameD, 0.36f, 0.24f, 0.14f)
        m.addBox(MatId.TIMBER_DARK, wx + hw + 0.04f, wy, wz + s * 0.06f, 0.10f, h + 0.04f, frameD, 0.36f, 0.24f, 0.14f)
        m.addBox(MatId.TIMBER_DARK, wx, wy + h - 0.04f, wz + s * 0.06f, w + 0.16f, 0.10f, frameD, 0.36f, 0.24f, 0.14f)
        m.addBox(MatId.TIMBER_DARK, wx, wy, wz + s * 0.06f, w + 0.16f, 0.08f, frameD, 0.36f, 0.24f, 0.14f)

        // 3. Recessed sky-reflective architectural glass pane (clean MatId.CANVAS_COLOR — zero molten lava!)
        val gZ = wz + s * 0.045f
        val gHw = hw - 0.03f; val gY0 = wy + 0.06f; val gY1 = wy + h - 0.05f
        if (s > 0f) {
            m.addGradientQuad(
                MatId.CANVAS_COLOR,
                wx - gHw, gY0, gZ, wx + gHw, gY0, gZ, wx + gHw, gY1, gZ, wx - gHw, gY1, gZ,
                0.18f, 0.25f, 0.34f, 0.56f, 0.68f, 0.79f
            )
            // Parted cream & burgundy interior drapery behind the glass
            m.addTri(MatId.CANVAS_COLOR, wx - gHw, gY1, gZ + 0.012f, wx - gHw + w * 0.30f, gY1, gZ + 0.012f, wx - gHw, gY0 + h * 0.34f, gZ + 0.012f, 0f, 0f, 1f, 0f, 0f, 1f, 0.88f, 0.82f, 0.72f)
            m.addTri(MatId.CANVAS_COLOR, wx + gHw - w * 0.30f, gY1, gZ + 0.012f, wx + gHw, gY1, gZ + 0.012f, wx + gHw, gY0 + h * 0.34f, gZ + 0.012f, 0f, 0f, 1f, 0f, 1f, 1f, 0.88f, 0.82f, 0.72f)
            m.addQuad(
                MatId.CANVAS_COLOR,
                wx - gHw * 0.55f, gY0 + h * 0.35f, gZ + 0.016f,
                wx - gHw * 0.20f, gY0 + h * 0.35f, gZ + 0.016f,
                wx + gHw * 0.45f, gY1 - 0.08f, gZ + 0.016f,
                wx + gHw * 0.12f, gY1 - 0.08f, gZ + 0.016f,
                0f, 0f, 1f, 1f, 0.84f, 0.91f, 0.96f
            )
        } else {
            m.addGradientQuad(
                MatId.CANVAS_COLOR,
                wx + gHw, gY0, gZ, wx - gHw, gY0, gZ, wx - gHw, gY1, gZ, wx + gHw, gY1, gZ,
                0.18f, 0.25f, 0.34f, 0.52f, 0.64f, 0.75f
            )
        }

        // 4. Ivory 6-pane European window sash muntins
        val mZ = wz + s * 0.085f
        m.addBox(MatId.CANVAS_COLOR, wx, wy + 0.05f, mZ, 0.065f, h - 0.08f, 0.045f, 0.95f, 0.92f, 0.85f)
        m.addBox(MatId.CANVAS_COLOR, wx, wy + h * 0.36f, mZ, w - 0.04f, 0.055f, 0.045f, 0.95f, 0.92f, 0.85f)
        m.addBox(MatId.CANVAS_COLOR, wx, wy + h * 0.68f, mZ, w - 0.04f, 0.055f, 0.045f, 0.95f, 0.92f, 0.85f)

        // 5. Claret-Burgundy Louvered Wooden Shutters with Individual Slats & Forged-Iron Hinges!
        val shW = w * 0.44f
        for (side in floatArrayOf(-1f, 1f)) {
            val shX = wx + side * (hw + 0.08f + shW * 0.5f)
            val shZ = wz + s * 0.09f
            m.addBox(MatId.TIMBER_BARN, shX, wy + 0.02f, shZ, shW, h, 0.06f, 0.46f, 0.14f, 0.20f)
            for (sl in 0 until 5) {
                val slY = wy + 0.14f + sl * ((h - 0.26f) / 4.2f)
                m.addBox(MatId.TIMBER_BARN, shX, slY, shZ + s * 0.032f, shW - 0.12f, 0.09f, 0.035f, 0.64f, 0.20f, 0.28f)
            }
            for (hy in floatArrayOf(0.24f, h - 0.28f)) {
                m.addBox(MatId.CANVAS_COLOR, wx + side * (hw + 0.10f), wy + hy, shZ + s * 0.042f, 0.20f, 0.055f, 0.03f, 0.26f, 0.28f, 0.32f, 0.8f, CustomWorldMat.SMELTER_IRON)
            }
        }

        // 6. Terracotta Sill Flower Box with Living Alpha-Cutout Foliage & Ruby Geraniums!
        if (hasFlowerBox) {
            val fbZ = wz + s * 0.22f
            m.addBox(MatId.ROOF_TERRACOTTA, wx, wy - 0.14f, fbZ, w * 0.96f, 0.24f, 0.24f, 0.90f, 0.46f, 0.26f, 0.6f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE)
            for (fi in -2..2) {
                val fx = wx + fi * (w * 0.18f)
                m.addLeafBoughCard(
                    fx, wy + 0.08f, fbZ,
                    fi * 0.22f, 0.55f, s * 0.78f,
                    0.34f, 0.28f, fi * 0.2f,
                    wx, wy + 0.14f, fbZ,
                    isConifer = false, tileIdx = fi + 3,
                    sr = 0.54f, sg = 0.84f, sb = 0.42f, innerAo = 0.72f, tipAo = 1.05f
                )
                m.addSphere(MatId.CANVAS_COLOR, fx, wy + 0.18f, fbZ + s * 0.06f, 0.075f, 0.07f, 0.075f, 3, 6, 0.92f, 0.16f, 0.26f)
            }
        }
    }

    /** Photorealistic 6-pane Bordeaux château casement window facing +X or -X with louvered burgundy shutters! */
    private fun addRealisticWineryWindowX(
        m: VineyardMeshBuilder,
        wx: Float, wy: Float, wz: Float,
        facingX: Float,
        w: Float = 1.24f, h: Float = 1.50f
    ) {
        val s = facingX
        val hw = w * 0.5f
        m.addBox(MatId.STONE_LIGHT, wx + s * 0.12f, wy - 0.14f, wz, 0.28f, 0.14f, w + 0.36f, 0.98f, 0.95f, 0.88f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.STONE_LIGHT, wx + s * 0.10f, wy + h + 0.04f, wz, 0.24f, 0.18f, w + 0.40f, 0.98f, 0.95f, 0.88f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
        val frameD = 0.14f
        m.addBox(MatId.TIMBER_DARK, wx + s * 0.06f, wy, wz - hw - 0.04f, frameD, h + 0.04f, 0.10f, 0.36f, 0.24f, 0.14f)
        m.addBox(MatId.TIMBER_DARK, wx + s * 0.06f, wy, wz + hw + 0.04f, frameD, h + 0.04f, 0.10f, 0.36f, 0.24f, 0.14f)
        m.addBox(MatId.TIMBER_DARK, wx + s * 0.06f, wy + h - 0.04f, wz, frameD, 0.10f, w + 0.16f, 0.36f, 0.24f, 0.14f)
        m.addBox(MatId.TIMBER_DARK, wx + s * 0.06f, wy, wz, frameD, 0.08f, w + 0.16f, 0.36f, 0.24f, 0.14f)

        val gX = wx + s * 0.045f
        val gHw = hw - 0.03f; val gY0 = wy + 0.06f; val gY1 = wy + h - 0.05f
        if (s > 0f) {
            m.addGradientQuad(
                MatId.CANVAS_COLOR,
                gX, gY0, wz + gHw, gX, gY0, wz - gHw, gX, gY1, wz - gHw, gX, gY1, wz + gHw,
                0.18f, 0.25f, 0.34f, 0.55f, 0.68f, 0.79f
            )
        } else {
            m.addGradientQuad(
                MatId.CANVAS_COLOR,
                gX, gY0, wz - gHw, gX, gY0, wz + gHw, gX, gY1, wz + gHw, gX, gY1, wz - gHw,
                0.18f, 0.25f, 0.34f, 0.52f, 0.64f, 0.75f
            )
        }

        val mX = wx + s * 0.085f
        m.addBox(MatId.CANVAS_COLOR, mX, wy + 0.05f, wz, 0.045f, h - 0.08f, 0.065f, 0.95f, 0.92f, 0.85f)
        m.addBox(MatId.CANVAS_COLOR, mX, wy + h * 0.36f, wz, 0.045f, 0.055f, w - 0.04f, 0.95f, 0.92f, 0.85f)
        m.addBox(MatId.CANVAS_COLOR, mX, wy + h * 0.68f, wz, 0.045f, 0.055f, w - 0.04f, 0.95f, 0.92f, 0.85f)

        val shW = w * 0.44f
        for (side in floatArrayOf(-1f, 1f)) {
            val shZ = wz + side * (hw + 0.08f + shW * 0.5f)
            val shX = wx + s * 0.09f
            m.addBox(MatId.TIMBER_BARN, shX, wy + 0.02f, shZ, 0.06f, h, shW, 0.46f, 0.14f, 0.20f)
            for (sl in 0 until 5) {
                val slY = wy + 0.14f + sl * ((h - 0.26f) / 4.2f)
                m.addBox(MatId.TIMBER_BARN, shX + s * 0.032f, slY, shZ, 0.035f, 0.09f, shW - 0.12f, 0.64f, 0.20f, 0.28f)
            }
        }
    }
}
