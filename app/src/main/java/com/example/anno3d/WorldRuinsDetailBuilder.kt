package com.example.anno3d

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * Ultra-Detailed Ancient Ruins ("유적 지역") Architectural & Environmental Builder.
 *
 * Crafts museum-grade multi-material PBR ruins across all 4 monumental archetypes
 * (Classical Temple, Sunken Citadel, Megalith Sanctuary, Two-Tier Roman Aqueduct) using
 * true 20-segment fluted columns with Attic torus bases & Ionic volute capitals, radial
 * wedge voussoir arches with carved keystones, triglyph-metope friezes, recessed pediments,
 * inlaid mosaic sanctuary floors, gilded inscribed obelisks, patinated verdigris bronze
 * statues/braziers/amphorae, sunken stepped reflecting pools, sculpted natural boulders,
 * gnarled buttressed temple trees, and draping ivy vines.
 */
internal object WorldRuinsDetailBuilder {

    private const val TWO_PI = (PI * 2.0).toFloat()

    private fun hash01(seed: Int, salt: Int): Float = WorldFossilRuinsBuilder.hash01(seed, salt)
    private fun organicWobble(ang: Float, seed: Int): Float = WorldFossilRuinsBuilder.organicWobble(ang, seed)

    private data class RuinsPalette(
        val wallMat: CustomWorldMat,
        val trimMat: CustomWorldMat,
        val plinthMat: CustomWorldMat,
        val mosaicMat: CustomWorldMat,
        val outerSoilMat: CustomWorldMat,
        val stoneR: Float, val stoneG: Float, val stoneB: Float,
        val trimR: Float, val trimG: Float, val trimB: Float,
        val plinthR: Float, val plinthG: Float, val plinthB: Float,
        val floorInnerR: Float, val floorInnerG: Float, val floorInnerB: Float,
        val floorOuterR: Float, val floorOuterG: Float, val floorOuterB: Float,
        val mossR: Float, val mossG: Float, val mossB: Float
    )

    private fun ruinsPalette(style: WorldGeography.RuinsStyle): RuinsPalette = when (style) {
        WorldGeography.RuinsStyle.CLASSICAL_TEMPLE -> RuinsPalette(
            wallMat = CustomWorldMat.PALACE_LIMESTONE,
            trimMat = CustomWorldMat.KONTOR_GUILD_STONE,
            plinthMat = CustomWorldMat.FORTRESS_PLINTH,
            mosaicMat = CustomWorldMat.KONTOR_MOSAIC_PLAZA,
            outerSoilMat = CustomWorldMat.PIG_MUD_GROUND,
            stoneR = 0.94f, stoneG = 0.91f, stoneB = 0.84f,
            trimR = 0.86f, trimG = 0.82f, trimB = 0.74f,
            plinthR = 0.72f, plinthG = 0.70f, plinthB = 0.64f,
            floorInnerR = 0.86f, floorInnerG = 0.83f, floorInnerB = 0.75f,
            floorOuterR = 0.56f, floorOuterG = 0.58f, floorOuterB = 0.44f,
            mossR = 0.30f, mossG = 0.50f, mossB = 0.24f
        )
        WorldGeography.RuinsStyle.SUNKEN_CITADEL -> RuinsPalette(
            wallMat = CustomWorldMat.FORTRESS_ASHLAR,
            trimMat = CustomWorldMat.SHIPYARD_GRANITE_QUAY,
            plinthMat = CustomWorldMat.FORTRESS_PLINTH,
            mosaicMat = CustomWorldMat.RALLY_PARADE_MOSAIC,
            outerSoilMat = CustomWorldMat.PIG_MUD_GROUND,
            stoneR = 0.80f, stoneG = 0.79f, stoneB = 0.74f,
            trimR = 0.70f, trimG = 0.69f, trimB = 0.64f,
            plinthR = 0.58f, plinthG = 0.58f, plinthB = 0.54f,
            floorInnerR = 0.74f, floorInnerG = 0.74f, floorInnerB = 0.68f,
            floorOuterR = 0.48f, floorOuterG = 0.54f, floorOuterB = 0.40f,
            mossR = 0.25f, mossG = 0.48f, mossB = 0.22f
        )
        WorldGeography.RuinsStyle.MEGALITH_SANCTUARY -> RuinsPalette(
            wallMat = CustomWorldMat.NATURAL_ROCK,
            trimMat = CustomWorldMat.WINERY_CHATEAU_STONE,
            plinthMat = CustomWorldMat.FORTRESS_PLINTH,
            mosaicMat = CustomWorldMat.RALLY_PARADE_MOSAIC,
            outerSoilMat = CustomWorldMat.PIG_MUD_GROUND,
            stoneR = 0.76f, stoneG = 0.77f, stoneB = 0.72f,
            trimR = 0.68f, trimG = 0.69f, trimB = 0.64f,
            plinthR = 0.56f, plinthG = 0.58f, plinthB = 0.52f,
            floorInnerR = 0.72f, floorInnerG = 0.74f, floorInnerB = 0.64f,
            floorOuterR = 0.46f, floorOuterG = 0.56f, floorOuterB = 0.36f,
            mossR = 0.28f, mossG = 0.52f, mossB = 0.24f
        )
        WorldGeography.RuinsStyle.ANCIENT_AQUEDUCT -> RuinsPalette(
            wallMat = CustomWorldMat.VINEYARD_TUSCAN_STONE,
            trimMat = CustomWorldMat.FORTRESS_ASHLAR,
            plinthMat = CustomWorldMat.FORTRESS_PLINTH,
            mosaicMat = CustomWorldMat.KONTOR_MOSAIC_PLAZA,
            outerSoilMat = CustomWorldMat.STABLE_SAND,
            stoneR = 0.90f, stoneG = 0.82f, stoneB = 0.69f,
            trimR = 0.80f, trimG = 0.72f, trimB = 0.60f,
            plinthR = 0.66f, plinthG = 0.60f, plinthB = 0.50f,
            floorInnerR = 0.82f, floorInnerG = 0.75f, floorInnerB = 0.63f,
            floorOuterR = 0.62f, floorOuterG = 0.58f, floorOuterB = 0.44f,
            mossR = 0.31f, mossG = 0.49f, mossB = 0.25f
        )
    }

    fun buildSingleRuinsSite(
        m: WorldFossilRuinsBuilder.ArchMeshBuilder,
        spec: WorldGeography.RuinsSiteSpec
    ) {
        val pal = ruinsPalette(spec.style)
        val cR = cos(spec.rot); val sR = sin(spec.rot)
        fun wx(lx: Float, lz: Float) = spec.x + lx * cR - lz * sR
        fun wz(lx: Float, lz: Float) = spec.z + lx * sR + lz * cR

        // 1. Two-Layer Organic Grounding:
        //    (a) Outer earthy/mossy archaeological rim blending smoothly into surrounding biome
        WorldFossilRuinsBuilder.addOrganicGroundPad(
            m, MatId.STONE_LIGHT, spec.x, spec.z, spec.rx * 1.06f, spec.rz * 1.06f, spec.rot, spec.seed,
            pal.floorOuterR * 1.08f, pal.floorOuterG * 1.08f, pal.floorOuterB * 1.04f,
            pal.floorOuterR * 0.88f, pal.floorOuterG * 0.92f, pal.floorOuterB * 0.84f,
            centerLift = 0.16f, rimLift = 0.08f,
            custom = pal.outerSoilMat, rings = 8, segs = 36, uvScale = 0.048f, edgeSkirtDrop = -0.24f
        )
        //    (b) Inner weathered ancient cobblestone/flagstone sanctuary terrace
        WorldFossilRuinsBuilder.addOrganicGroundPad(
            m, MatId.STONE_LIGHT, spec.x, spec.z, spec.rx * 0.78f, spec.rz * 0.78f, spec.rot, spec.seed + 17,
            pal.floorInnerR, pal.floorInnerG, pal.floorInnerB,
            pal.floorInnerR * 0.76f, pal.floorInnerG * 0.78f, pal.floorInnerB * 0.70f,
            centerLift = 0.28f, rimLift = 0.16f,
            custom = CustomWorldMat.MARKET_COBBLESTONE, rings = 8, segs = 36, uvScale = 0.068f, edgeSkirtDrop = -0.06f
        )

        //    (c) Scattered weathered individual paving flagstones leading toward the monument
        val slabCount = if (spec.isAurelia) 22 else 14
        for (i in 0 until slabCount) {
            val ang = hash01(spec.seed, 100 + i * 5) * TWO_PI
            val rF = 0.26f + hash01(spec.seed, 101 + i * 5) * 0.56f
            val sx = wx(cos(ang) * spec.rx * rF, sin(ang) * spec.rz * rF)
            val sz = wz(cos(ang) * spec.rx * rF, sin(ang) * spec.rz * rF)
            val sgy = WorldGeography.renderedTerrainY(sx, sz) + 0.27f
            val sw = 0.95f + hash01(spec.seed, 102 + i * 5) * 1.10f
            val sd = 0.75f + hash01(spec.seed, 103 + i * 5) * 0.85f
            val tilt = (hash01(spec.seed, 104 + i * 5) - 0.5f) * 0.11f
            val shade = 0.86f + hash01(spec.seed, 105 + i * 5) * 0.18f
            m.addTiltedBoxWorld(
                MatId.STONE_LIGHT, if (i % 3 == 0) pal.trimMat else pal.wallMat,
                sx, sgy + 0.09f, sz, sw, 0.12f, sd,
                spec.rot + (i % 4) * 0.18f, tilt,
                pal.stoneR * shade, pal.stoneG * shade, pal.stoneB * shade
            )
        }

        // 2. Monumental Style-Specific Ruin Centerpiece
        when (spec.style) {
            WorldGeography.RuinsStyle.CLASSICAL_TEMPLE -> buildClassicalTempleRuins(m, spec, pal, cR, sR)
            WorldGeography.RuinsStyle.SUNKEN_CITADEL -> buildSunkenCitadelRuins(m, spec, pal, cR, sR)
            WorldGeography.RuinsStyle.MEGALITH_SANCTUARY -> buildMegalithSanctuaryRuins(m, spec, pal, cR, sR)
            WorldGeography.RuinsStyle.ANCIENT_AQUEDUCT -> buildAncientAqueductRuins(m, spec, pal, cR, sR)
        }

        // 3. Secondary Monumental Relics:
        //    (a) Inscribed Gilded-Capstone Carved Obelisk
        val obX = wx(spec.rx * 0.43f, -spec.rz * 0.25f)
        val obZ = wz(spec.rx * 0.43f, -spec.rz * 0.25f)
        buildCarvedObelisk(m, obX, obZ, spec.rot + 0.24f, pal, height = if (spec.isAurelia) 14.8f else 12.8f, seed = spec.seed + 71)

        //    (b) Weathered Patinated Bronze Statue Monument on Carved Pedestal
        val stX = wx(-spec.rx * 0.34f, -spec.rz * 0.32f)
        val stZ = wz(-spec.rx * 0.34f, -spec.rz * 0.32f)
        addAncientStatueMonument(m, stX, stZ, spec.rot - 0.32f, pal, scale = if (spec.isAurelia) 1.15f else 1.0f)

        //    (c) Ancient Amphora / Urn Pottery Clusters nestled by stones
        val urnSpots = arrayOf(
            floatArrayOf(spec.rx * 0.26f, spec.rz * 0.28f),
            floatArrayOf(-spec.rx * 0.22f, -spec.rz * 0.30f)
        )
        for ((ui, us) in urnSpots.withIndex()) {
            val ux = wx(us[0], us[1]); val uz = wz(us[0], us[1])
            addAncientAmphoraCluster(m, ux, uz, spec.rot + ui * 1.1f, spec.seed + 240 + ui * 19)
        }

        //    (d) Fallen Fluted Column Drums, Carved Cornice Fragments & Weathered Ashlar Rubble
        val rubbleCount = if (spec.isAurelia) 18 else 13
        for (i in 0 until rubbleCount) {
            val ang = hash01(spec.seed, 310 + i * 5) * TWO_PI
            val rF = 0.36f + hash01(spec.seed, 311 + i * 5) * 0.46f
            val rxp = wx(cos(ang) * spec.rx * rF, sin(ang) * spec.rz * rF)
            val rzp = wz(cos(ang) * spec.rx * rF, sin(ang) * spec.rz * rF)
            val rgy = WorldGeography.renderedTerrainY(rxp, rzp) + 0.26f
            val yaw = hash01(spec.seed, 312 + i * 5) * TWO_PI
            when (i % 4) {
                0 -> {
                    // Fallen TRUE fluted column drum lying on its side with broken end
                    val len = 2.5f + hash01(spec.seed, 313 + i * 5) * 2.1f
                    val rad = 0.72f + hash01(spec.seed, 314 + i * 5) * 0.20f
                    m.addFlutedShaftWorld(
                        MatId.STONE_LIGHT, pal.wallMat,
                        rxp - cos(yaw) * len * 0.5f, rgy + rad * 0.76f, rzp - sin(yaw) * len * 0.5f,
                        rxp + cos(yaw) * len * 0.5f, rgy + rad * 0.76f, rzp + sin(yaw) * len * 0.5f,
                        rad, rad * 0.96f, fluteCount = 8, fluteDepth = 0.08f, entasis = 0f,
                        brokenTop = true, seed = spec.seed + i * 13,
                        r = pal.stoneR * 0.94f, g = pal.stoneG * 0.94f, b = pal.stoneB * 0.92f
                    )
                    m.addShadowQuad(rxp, rgy + 0.05f, rzp, len * 0.65f, rad * 1.5f)
                }
                1 -> {
                    // Tilted carved cornice / relief fragment with bronze inlay trace
                    val bw = 1.15f + hash01(spec.seed, 315 + i * 5) * 1.05f
                    val bh = 0.52f + hash01(spec.seed, 316 + i * 5) * 0.45f
                    val bd = 0.85f + hash01(spec.seed, 317 + i * 5) * 0.80f
                    val tilt = (hash01(spec.seed, 318 + i * 5) - 0.5f) * 0.34f
                    m.addTiltedBoxWorld(
                        MatId.STONE_LIGHT, pal.trimMat,
                        rxp, rgy + bh * 0.45f, rzp, bw, bh, bd, yaw, tilt,
                        pal.trimR * 0.96f, pal.trimG * 0.96f, pal.trimB * 0.94f
                    )
                }
                2 -> {
                    // Mossy sculpted natural bedrock boulder among the ruins
                    val br = 1.05f + hash01(spec.seed, 319 + i * 5) * 1.15f
                    m.addSculptedBoulderWorld(
                        rxp, rgy + br * 0.34f, rzp, br * 1.15f, br * 0.62f, br * 0.98f,
                        yaw, spec.seed + 700 + i * 17,
                        pal.plinthR * 0.92f, pal.plinthG * 0.95f, pal.plinthB * 0.88f,
                        rings = 4, segs = 8
                    )
                }
                else -> {
                    // Dressed ashlar stone block with smaller tumbled stone beside it
                    val bw = 0.95f + hash01(spec.seed, 320 + i * 5) * 0.95f
                    val bh = 0.52f + hash01(spec.seed, 321 + i * 5) * 0.58f
                    val bd = 0.78f + hash01(spec.seed, 322 + i * 5) * 0.82f
                    m.addBoxWorld(MatId.STONE_LIGHT, pal.plinthMat, rxp, rgy + bh * 0.48f, rzp, bw, bh, bd, yaw, pal.trimR, pal.trimG, pal.trimB)
                    m.addBoxWorld(MatId.STONE_LIGHT, pal.wallMat, rxp + cos(yaw) * bw * 1.1f, rgy + bh * 0.32f, rzp + sin(yaw) * bw * 1.1f, bw * 0.52f, bh * 0.62f, bd * 0.58f, yaw + 0.5f, pal.stoneR * 0.90f, pal.stoneG * 0.90f, pal.stoneB * 0.88f)
                }
            }
        }

        //    (e) Perimeter Sculpted Natural Rock Outcrops Framing the Ruin Sanctuary
        val rimBoulderCount = if (spec.isAurelia) 14 else 10
        for (i in 0 until rimBoulderCount) {
            val ang = (i.toFloat() / rimBoulderCount) * TWO_PI + hash01(spec.seed, 600 + i * 3) * 0.28f
            val wob = organicWobble(ang, spec.seed)
            val rF = 0.80f + hash01(spec.seed, 601 + i * 3) * 0.16f
            val bx = wx(cos(ang) * spec.rx * wob * rF, sin(ang) * spec.rz * wob * rF)
            val bz = wz(cos(ang) * spec.rx * wob * rF, sin(ang) * spec.rz * wob * rF)
            val bgy = WorldGeography.renderedTerrainY(bx, bz) + 0.14f
            val rad = 1.45f + hash01(spec.seed, 602 + i * 3) * 1.65f
            m.addSculptedBoulderWorld(
                bx, bgy + rad * 0.38f, bz,
                rad * 1.25f, rad * 0.68f, rad * 1.05f,
                ang + i * 0.7f, spec.seed + 900 + i * 23,
                pal.plinthR * 0.88f, pal.plinthG * 0.92f, pal.plinthB * 0.84f,
                rings = 4, segs = 9
            )
        }

        // 4. Ornate Sunken Reflective Courtyard Rainwater Pool (live animated waterVerts!)
        if (spec.hasWaterPool) {
            val poolX = wx(-spec.rx * 0.36f, spec.rz * 0.27f)
            val poolZ = wz(-spec.rx * 0.36f, spec.rz * 0.27f)
            buildSunkenReflectingPool(m, poolX, poolZ, 9.8f, 6.4f, spec.rot, pal, spec.seed + 88)
        }

        // 5. Overgrown Ancient Temple Oaks, Mediterranean Cypresses & Lush Creeping Ivy (MatId.TREE_LEAVES)
        val treeCount = if (spec.isAurelia) 9 else 7
        for (i in 0 until treeCount) {
            val ang = (i.toFloat() / treeCount) * TWO_PI + hash01(spec.seed, 410 + i * 3) * 0.36f
            val wob = organicWobble(ang, spec.seed)
            val rF = 0.79f + hash01(spec.seed, 411 + i * 3) * 0.17f
            val tx = wx(cos(ang) * spec.rx * wob * rF, sin(ang) * spec.rz * wob * rF)
            val tz = wz(cos(ang) * spec.rx * wob * rF, sin(ang) * spec.rz * wob * rF)
            val tScale = 1.08f + hash01(spec.seed, 412 + i * 3) * 0.48f
            addAncientRuinsTree(m, tx, tz, tScale, isCypress = (i % 2 == 0), spec.seed + i * 61)
        }

        // Lush layered mossy fern & creeping ivy clusters hugging the courtyard stonework
        val ivyCount = if (spec.isAurelia) 22 else 14
        for (i in 0 until ivyCount) {
            val ang = hash01(spec.seed, 510 + i * 3) * TWO_PI
            val rF = 0.20f + hash01(spec.seed, 511 + i * 3) * 0.58f
            val ix = wx(cos(ang) * spec.rx * rF, sin(ang) * spec.rz * rF)
            val iz = wz(cos(ang) * spec.rx * rF, sin(ang) * spec.rz * rF)
            val igy = WorldGeography.renderedTerrainY(ix, iz) + 0.25f
            val ir = 0.90f + hash01(spec.seed, 512 + i * 3) * 0.85f
            val leafCustom = if (i % 2 == 0) CustomWorldMat.VINEYARD_GRAPE_FOLIAGE else CustomWorldMat.NONE
            val tint = 0.88f + hash01(spec.seed, 513 + i) * 0.26f
            m.addEllipsoidWorld(
                MatId.TREE_LEAVES, leafCustom,
                ix, igy + ir * 0.40f, iz,
                ir * 1.28f, ir * 0.52f, ir * 1.12f, 4, 7,
                pal.mossR * tint, pal.mossG * tint, pal.mossB * 0.95f
            )
            // Secondary overlapping moss tuft for organic silhouette
            m.addEllipsoidWorld(
                MatId.TREE_LEAVES, CustomWorldMat.NONE,
                ix + cos(ang) * ir * 0.55f, igy + ir * 0.28f, iz + sin(ang) * ir * 0.55f,
                ir * 0.78f, ir * 0.36f, ir * 0.72f, 3, 6,
                pal.mossR * 0.84f, pal.mossG * 1.06f, pal.mossB * 0.90f
            )
        }

        m.flushZone()
    }

    // =========================================================================
    // PRECISION ARCHITECTURAL PRIMITIVES
    // =========================================================================

    private fun addUltraFlutedColumn(
        m: WorldFossilRuinsBuilder.ArchMeshBuilder,
        cx: Float, baseY: Float, cz: Float,
        height: Float, radius: Float,
        intactCapital: Boolean,
        yaw: Float,
        pal: RuinsPalette,
        seed: Int
    ) {
        // 1. Stepped Attic Column Base: square plinth + lower torus + concave scotia + upper torus
        m.addTaperedBoxWorld(
            MatId.STONE_LIGHT, pal.plinthMat,
            cx, baseY, cz,
            radius * 1.48f, radius * 1.48f, radius * 1.40f, radius * 1.40f, 0.50f,
            yaw, pal.plinthR, pal.plinthG, pal.plinthB
        )
        m.addTorusRingWorld(
            MatId.STONE_LIGHT, pal.trimMat,
            cx, baseY + 0.64f, cz,
            majorR = radius * 1.08f, minorR = radius * 0.20f,
            majorSegs = 12, minorSegs = 5,
            r = pal.trimR * 1.02f, g = pal.trimG * 1.02f, b = pal.trimB * 1.02f
        )
        m.addCylinderWorld(
            MatId.STONE_LIGHT, pal.trimMat,
            cx, baseY + 0.72f, cz, cx, baseY + 0.98f, cz,
            radius * 1.02f, radius * 0.98f, 12,
            pal.trimR * 0.94f, pal.trimG * 0.94f, pal.trimB * 0.92f, capEnds = false
        )
        m.addTorusRingWorld(
            MatId.STONE_LIGHT, pal.wallMat,
            cx, baseY + 1.05f, cz,
            majorR = radius * 1.00f, minorR = radius * 0.13f,
            majorSegs = 12, minorSegs = 5,
            r = pal.stoneR, g = pal.stoneG, b = pal.stoneB
        )

        // 2. Sculpted 20-Segment Fluted Entasis Shaft (with jagged diagonal fracture top if broken!)
        val shaftBaseY = baseY + 1.08f
        val shaftTopY = baseY + height
        val topR = radius * (0.94f - 0.10f * (height / 10f).coerceIn(0f, 1f))
        m.addFlutedShaftWorld(
            MatId.STONE_LIGHT, pal.wallMat,
            cx, shaftBaseY, cz, cx, shaftTopY, cz,
            radius, topR,
            fluteCount = 10, fluteDepth = 0.088f, entasis = 0.045f,
            brokenTop = !intactCapital, seed = seed,
            r = pal.stoneR, g = pal.stoneG, b = pal.stoneB
        )

        // 3. Ornate Ionic/Corinthian Capital on Intact Columns
        if (intactCapital) {
            // Astragal necking collar (warm bronze-patinated ring highlight)
            m.addTorusRingWorld(
                MatId.STONE_LIGHT, CustomWorldMat.RALLY_BRONZE_RELIEF,
                cx, shaftTopY - 0.06f, cz,
                majorR = topR * 1.01f, minorR = topR * 0.11f,
                majorSegs = 12, minorSegs = 5,
                r = 0.78f, g = 0.66f, b = 0.42f
            )
            // Flared echinus bell
            m.addCylinderWorld(
                MatId.STONE_LIGHT, pal.trimMat,
                cx, shaftTopY, cz, cx, shaftTopY + 0.62f, cz,
                topR * 0.96f, topR * 1.38f, 12,
                pal.stoneR * 1.03f, pal.stoneG * 1.02f, pal.stoneB * 1.00f
            )
            // Twin Ionic Volute Scrolls projecting left & right of capital cushion
            val cY = cos(yaw); val sY = sin(yaw)
            for (side in -1..1 step 2) {
                val vx = cx + side * topR * 1.18f * cY
                val vz = cz + side * topR * 1.18f * sY
                val dX = -sY * topR * 0.96f
                val dZ = cY * topR * 0.96f
                m.addCylinderWorld(
                    MatId.STONE_LIGHT, pal.wallMat,
                    vx - dX, shaftTopY + 0.56f, vz - dZ,
                    vx + dX, shaftTopY + 0.56f, vz + dZ,
                    topR * 0.34f, topR * 0.34f, 8,
                    pal.stoneR * 1.04f, pal.stoneG * 1.03f, pal.stoneB * 1.00f
                )
            }
            // Beveled Abacus Slab
            m.addTaperedBoxWorld(
                MatId.STONE_LIGHT, pal.trimMat,
                cx, shaftTopY + 0.68f, cz,
                radius * 1.28f, radius * 1.28f, radius * 1.46f, radius * 1.46f, 0.36f,
                yaw, pal.stoneR * 1.02f, pal.stoneG * 1.02f, pal.stoneB * 1.00f
            )
        }
        m.addShadowQuad(cx, baseY + 0.06f, cz, radius * 2.5f, radius * 2.5f)
    }

    /**
     * Monumental Classical/Roman Stone Archway featuring battered pier plinths, engaged pilasters,
     * molded impost cornices, 11 radial oriented wedge voussoir blocks, projecting carved keystone
     * with bronze medallion, spandrel infill courses, dentil frieze, cornice, and draping ivy.
     */
    private fun addMonumentalVoussoirArch(
        m: WorldFossilRuinsBuilder.ArchMeshBuilder,
        cx: Float, cz: Float,
        spanHalf: Float, pierHeight: Float, archThickness: Float, depthHalf: Float,
        yaw: Float,
        pal: RuinsPalette,
        seed: Int,
        includeAtticCrown: Boolean = true,
        includePortcullis: Boolean = false
    ): Float {
        val c = cos(yaw); val s = sin(yaw)
        fun wx(lx: Float, lz: Float) = cx + lx * c - lz * s
        fun wz(lx: Float, lz: Float) = cz + lx * s + lz * c
        val gy = WorldGeography.renderedTerrainY(cx, cz) + 0.24f

        val pierHalfW = archThickness * 0.72f
        val pierCenterOff = spanHalf + pierHalfW
        val springY = gy + pierHeight

        // 1. Left & Right Rusticated Stone Piers with Stepped Plinths, Engaged Pilasters & Impost Cornices
        for (side in -1..1 step 2) {
            val lx = side * pierCenterOff
            val px = wx(lx, 0f); val pz = wz(lx, 0f)
            // Stepped plinth base
            m.addTaperedBoxWorld(
                MatId.STONE_LIGHT, pal.plinthMat,
                px, gy, pz,
                pierHalfW * 1.24f, depthHalf * 1.22f, pierHalfW * 1.12f, depthHalf * 1.10f, 1.05f,
                yaw, pal.plinthR, pal.plinthG, pal.plinthB
            )
            // Main pier shaft
            m.addBoxWorld(
                MatId.STONE_LIGHT, pal.wallMat,
                px, gy + 1.05f + (pierHeight - 1.05f) * 0.5f, pz,
                pierHalfW, (pierHeight - 1.05f) * 0.5f, depthHalf,
                yaw, pal.stoneR, pal.stoneG, pal.stoneB
            )
            // Engaged decorative pilasters on front & back pier faces
            for (face in -1..1 step 2) {
                val pilX = wx(lx, face * (depthHalf + 0.20f))
                val pilZ = wz(lx, face * (depthHalf + 0.20f))
                m.addBoxWorld(
                    MatId.STONE_LIGHT, pal.trimMat,
                    pilX, gy + pierHeight * 0.52f, pilZ,
                    pierHalfW * 0.56f, pierHeight * 0.44f, 0.24f,
                    yaw, pal.trimR * 1.04f, pal.trimG * 1.04f, pal.trimB * 1.02f
                )
            }
            // Molded projecting impost capital at arch springing line
            m.addTaperedBoxWorld(
                MatId.STONE_LIGHT, pal.trimMat,
                px, springY - 0.16f, pz,
                pierHalfW * 1.04f, depthHalf * 1.06f, pierHalfW * 1.26f, depthHalf * 1.24f, 0.52f,
                yaw, pal.trimR * 1.06f, pal.trimG * 1.06f, pal.trimB * 1.04f
            )
            m.addShadowQuad(px, gy + 0.05f, pz, pierHalfW * 2.1f, depthHalf * 2.0f)
        }

        // 2. 11 Radial Oriented Wedge Stone Voussoirs + Oversized Carved Keystone + Medallion
        val archSegs = 11
        val rMid = spanHalf + archThickness * 0.34f
        val rVertScale = 0.88f
        val archSpringY = springY + 0.34f
        val blockRadialHalf = archThickness * 0.42f
        val arcChordHalf = (PI.toFloat() * rMid / archSegs) * 0.56f
        val keyIdx = archSegs / 2

        for (i in 0 until archSegs) {
            val aMid = PI.toFloat() * ((i + 0.5f) / archSegs)
            val isKey = (i == keyIdx)
            val vx = cos(aMid) * rMid
            val vy = archSpringY + sin(aMid) * rMid * rVertScale
            val tilt = aMid - PI.toFloat() * 0.5f
            val proud = if (isKey) 1.26f else if (i % 2 == 0) 1.06f else 0.98f
            val shade = if (isKey) 1.08f else if (i % 2 == 0) 1.02f else 0.91f
            val vMat = if (isKey || i % 2 == 0) pal.trimMat else pal.wallMat
            val bRad = blockRadialHalf * (if (isKey) 1.38f else 1.0f)
            val bArc = arcChordHalf * (if (isKey) 1.18f else 1.0f)
            m.addTiltedBoxWorld(
                MatId.STONE_LIGHT, vMat,
                wx(vx, 0f), vy + (if (isKey) 0.14f else 0f), wz(vx, 0f),
                bArc, bRad, depthHalf * proud,
                yaw, tilt,
                pal.stoneR * shade, pal.stoneG * shade, pal.stoneB * shade
            )
            // Carved bronze relief medallion on front & back of the keystone
            if (isKey) {
                for (face in -1..1 step 2) {
                    val mx = wx(vx, face * (depthHalf * proud + 0.10f))
                    val mz = wz(vx, face * (depthHalf * proud + 0.10f))
                    m.addBoxWorld(
                        MatId.CANVAS_COLOR, CustomWorldMat.RALLY_BRONZE_RELIEF,
                        mx, vy + 0.16f, mz,
                        bArc * 0.62f, bRad * 0.58f, 0.12f,
                        yaw, 0.84f, 0.72f, 0.44f
                    )
                }
            }
        }

        // 3. Spandrel Infill Masonry Haunches filling corners above arch curve
        val archCrownY = archSpringY + rMid * rVertScale + blockRadialHalf * 0.92f
        val totalHalfSpan = spanHalf + pierHalfW * 2f
        for (side in -1..1 step 2) {
            val spX = side * (spanHalf * 0.72f + pierHalfW * 0.95f)
            val spH = (archCrownY - (springY + 0.36f)) * 0.50f
            val spW = (totalHalfSpan - spanHalf * 0.55f) * 0.50f
            m.addBoxWorld(
                MatId.STONE_LIGHT, pal.wallMat,
                wx(spX, 0f), springY + 0.36f + spH, wz(spX, 0f),
                spW, spH, depthHalf * 0.94f,
                yaw, pal.stoneR * 0.94f, pal.stoneG * 0.94f, pal.stoneB * 0.92f
            )
        }

        // 4. Optional Rusted Iron Portcullis Teeth inside the Citadel Gate Arch
        if (includePortcullis) {
            val barCount = 7
            for (bi in 0 until barCount) {
                val frac = (bi.toFloat() / (barCount - 1)) * 2f - 1f
                val bx = frac * (spanHalf * 0.82f)
                val barTopY = archSpringY + sin(kotlin.math.acos((bx / rMid).coerceIn(-0.98f, 0.98f))) * rMid * rVertScale - 0.1f
                val dropLen = 1.65f + (bi % 3) * 0.45f
                m.addCylinderWorld(
                    MatId.STONE_LIGHT, CustomWorldMat.SMELTER_IRON,
                    wx(bx, 0f), barTopY, wz(bx, 0f),
                    wx(bx, 0f), barTopY - dropLen, wz(bx, 0f),
                    0.12f, 0.06f, 6, 0.34f, 0.32f, 0.30f
                )
            }
            // Horizontal rusted cross-bar
            m.addBoxWorld(
                MatId.STONE_LIGHT, CustomWorldMat.SMELTER_IRON,
                cx, archSpringY + rMid * rVertScale * 0.62f, cz,
                spanHalf * 0.88f, 0.14f, 0.14f,
                yaw, 0.36f, 0.33f, 0.30f
            )
        }

        // 5. Stepped Entablature, Dentil Molding & Jagged Ruined Attic Crest
        var topY = archCrownY + 0.15f
        if (includeAtticCrown) {
            // Architrave + projecting cornice
            m.addBoxWorld(
                MatId.STONE_LIGHT, pal.trimMat,
                cx, topY + 0.36f, cz,
                totalHalfSpan * 1.02f, 0.38f, depthHalf * 1.06f,
                yaw, pal.trimR * 1.04f, pal.trimG * 1.04f, pal.trimB * 1.02f
            )
            m.addTaperedBoxWorld(
                MatId.STONE_LIGHT, pal.wallMat,
                cx, topY + 0.72f, cz,
                totalHalfSpan * 1.02f, depthHalf * 1.06f,
                totalHalfSpan * 1.08f, depthHalf * 1.24f, 0.44f,
                yaw, pal.stoneR * 1.04f, pal.stoneG * 1.04f, pal.stoneB * 1.02f
            )
            // Carved imperial inscription plaque centered in attic
            for (face in -1..1 step 2) {
                m.addBoxWorld(
                    MatId.CANVAS_COLOR, CustomWorldMat.RALLY_BRONZE_RELIEF,
                    wx(0f, face * (depthHalf * 1.07f)), topY + 0.38f, wz(0f, face * (depthHalf * 1.07f)),
                    spanHalf * 0.62f, 0.28f, 0.10f,
                    yaw, 0.80f, 0.68f, 0.42f
                )
            }
            // Ruined jagged broken attic masonry blocks on top
            val atticY = topY + 1.16f
            val toothOffsets = floatArrayOf(-totalHalfSpan * 0.72f, -totalHalfSpan * 0.26f, totalHalfSpan * 0.38f, totalHalfSpan * 0.78f)
            for ((ti, tx) in toothOffsets.withIndex()) {
                val th = 0.55f + hash01(seed, 40 + ti) * 0.95f
                val tw = 0.85f + hash01(seed, 50 + ti) * 0.85f
                m.addBoxWorld(
                    MatId.STONE_LIGHT, if (ti % 2 == 0) pal.wallMat else pal.plinthMat,
                    wx(tx, 0f), atticY + th * 0.5f, wz(tx, 0f),
                    tw, th * 0.5f, depthHalf * 0.86f,
                    yaw, pal.stoneR * 0.94f, pal.stoneG * 0.94f, pal.stoneB * 0.92f
                )
            }
            topY = atticY + 0.65f
            // Hanging ivy draping gracefully over one corner of the arch crown
            addHangingIvyDrape(
                m, wx(-spanHalf * 0.65f, depthHalf * 1.08f), atticY, wz(-spanHalf * 0.65f, depthHalf * 1.08f),
                dropLen = 3.2f, spread = 1.4f, yaw = yaw, pal = pal, seed = seed + 91
            )
        }
        return topY
    }

    private fun addHangingIvyDrape(
        m: WorldFossilRuinsBuilder.ArchMeshBuilder,
        topX: Float, topY: Float, topZ: Float,
        dropLen: Float, spread: Float,
        yaw: Float,
        pal: RuinsPalette,
        seed: Int
    ) {
        val c = cos(yaw); val s = sin(yaw)
        val strands = 3
        for (si in 0 until strands) {
            val lat = (si - 1) * spread * 0.58f
            val strandDrop = dropLen * (0.68f + hash01(seed, si * 7) * 0.42f)
            val lobes = 4
            for (li in 0 until lobes) {
                val t = li.toFloat() / (lobes - 1)
                val sway = sin(t * 3.8f + si) * 0.28f
                val lx = lat + sway
                val px = topX + lx * c
                val pz = topZ + lx * s
                val py = topY - t * strandDrop
                val r = (0.72f - t * 0.26f) * (0.85f + hash01(seed, si * 11 + li) * 0.30f)
                val shade = 0.86f + (1f - t) * 0.22f
                m.addEllipsoidWorld(
                    MatId.TREE_LEAVES, CustomWorldMat.VINEYARD_GRAPE_FOLIAGE,
                    px, py, pz,
                    r * 1.05f, r * 0.78f, r * 0.82f, 3, 6,
                    pal.mossR * shade, pal.mossG * shade, pal.mossB * shade
                )
            }
        }
    }

    private fun addCeremonialBrazier(
        m: WorldFossilRuinsBuilder.ArchMeshBuilder,
        cx: Float, baseY: Float, cz: Float,
        yaw: Float,
        pal: RuinsPalette,
        scale: Float = 1.0f
    ) {
        // Carved stone stepped tripod pedestal
        m.addTaperedBoxWorld(
            MatId.STONE_LIGHT, pal.plinthMat,
            cx, baseY, cz,
            0.88f * scale, 0.88f * scale, 0.68f * scale, 0.68f * scale, 0.42f * scale,
            yaw, pal.plinthR, pal.plinthG, pal.plinthB
        )
        m.addFlutedShaftWorld(
            MatId.STONE_LIGHT, pal.trimMat,
            cx, baseY + 0.40f * scale, cz, cx, baseY + 1.55f * scale, cz,
            0.46f * scale, 0.38f * scale, fluteCount = 6, fluteDepth = 0.08f, entasis = 0f,
            brokenTop = false, seed = 11,
            r = pal.trimR, g = pal.trimG, b = pal.trimB
        )
        // Patinated bronze bowl + torus lip + 3 bronze tripod legs
        val bowlY = baseY + 1.55f * scale
        m.addCylinderWorld(
            MatId.CANVAS_COLOR, CustomWorldMat.HARBOR_VERDIGRIS_COPPER,
            cx, bowlY, cz, cx, bowlY + 0.62f * scale, cz,
            0.42f * scale, 0.92f * scale, 10,
            0.56f, 0.78f, 0.68f
        )
        m.addTorusRingWorld(
            MatId.CANVAS_COLOR, CustomWorldMat.RALLY_BRONZE_RELIEF,
            cx, bowlY + 0.64f * scale, cz,
            majorR = 0.90f * scale, minorR = 0.11f * scale,
            majorSegs = 10, minorSegs = 5,
            r = 0.82f, g = 0.68f, b = 0.40f
        )
        // Weathered charcoal/ash stone mound inside bowl (authentic non-molten ancient ruins)
        m.addEllipsoidWorld(
            MatId.STONE_LIGHT, CustomWorldMat.NATURAL_ROCK,
            cx, bowlY + 0.56f * scale, cz,
            0.66f * scale, 0.24f * scale, 0.66f * scale, 3, 7,
            0.34f, 0.33f, 0.30f
        )
        m.addShadowQuad(cx, baseY + 0.05f, cz, 1.3f * scale, 1.3f * scale)
    }

    private fun addAncientStatueMonument(
        m: WorldFossilRuinsBuilder.ArchMeshBuilder,
        cx: Float, cz: Float,
        yaw: Float,
        pal: RuinsPalette,
        scale: Float = 1.0f
    ) {
        val gy = WorldGeography.renderedTerrainY(cx, cz) + 0.25f
        val c = cos(yaw); val s = sin(yaw)
        // 2-tier carved marble plinth + inscribed bronze tablet
        m.addTaperedBoxWorld(
            MatId.STONE_LIGHT, pal.plinthMat,
            cx, gy, cz,
            1.75f * scale, 1.75f * scale, 1.48f * scale, 1.48f * scale, 0.68f * scale,
            yaw, pal.plinthR, pal.plinthG, pal.plinthB
        )
        m.addBoxWorld(
            MatId.STONE_LIGHT, pal.wallMat,
            cx, gy + 1.55f * scale, cz,
            1.18f * scale, 0.88f * scale, 1.18f * scale,
            yaw, pal.stoneR, pal.stoneG, pal.stoneB
        )
        m.addTaperedBoxWorld(
            MatId.STONE_LIGHT, pal.trimMat,
            cx, gy + 2.40f * scale, cz,
            1.18f * scale, 1.18f * scale, 1.34f * scale, 1.34f * scale, 0.30f * scale,
            yaw, pal.trimR * 1.04f, pal.trimG * 1.04f, pal.trimB * 1.02f
        )
        // Bronze dedication plaque on front face
        m.addBoxWorld(
            MatId.CANVAS_COLOR, CustomWorldMat.RALLY_BRONZE_RELIEF,
            cx - s * 1.22f * scale, gy + 1.55f * scale, cz + c * 1.22f * scale,
            0.74f * scale, 0.46f * scale, 0.09f * scale,
            yaw, 0.84f, 0.70f, 0.42f
        )
        // Weathered patinated verdigris-bronze classical draped sentinel figure (headless ancient relic)
        val figY = gy + 2.70f * scale
        // Draped tunic lower column
        m.addFlutedShaftWorld(
            MatId.CANVAS_COLOR, CustomWorldMat.HARBOR_VERDIGRIS_COPPER,
            cx, figY, cz, cx, figY + 2.35f * scale, cz,
            0.74f * scale, 0.56f * scale, fluteCount = 8, fluteDepth = 0.075f, entasis = 0.05f,
            brokenTop = false, seed = 23,
            r = 0.52f, g = 0.76f, b = 0.66f
        )
        // Sculpted cuirass / draped torso
        m.addEllipsoidWorld(
            MatId.CANVAS_COLOR, CustomWorldMat.HARBOR_VERDIGRIS_COPPER,
            cx, figY + 2.95f * scale, cz,
            0.66f * scale, 0.78f * scale, 0.46f * scale, 4, 8,
            0.54f, 0.78f, 0.68f
        )
        // Broad heroic shoulders + broken left arm stump + bronze cloak sash
        m.addEllipsoidWorld(
            MatId.CANVAS_COLOR, CustomWorldMat.HARBOR_VERDIGRIS_COPPER,
            cx, figY + 3.48f * scale, cz,
            0.86f * scale, 0.34f * scale, 0.44f * scale, 3, 7,
            0.56f, 0.80f, 0.70f
        )
        m.addCylinderWorld(
            MatId.CANVAS_COLOR, CustomWorldMat.RALLY_BRONZE_RELIEF,
            cx + c * 0.68f * scale, figY + 3.45f * scale, cz + s * 0.68f * scale,
            cx + c * 0.96f * scale, figY + 2.45f * scale, cz + s * 0.96f * scale,
            0.22f * scale, 0.16f * scale, 7,
            0.74f, 0.64f, 0.42f
        )
        // Weathered bronze spear/staff resting beside the figure
        m.addCylinderWorld(
            MatId.CANVAS_COLOR, CustomWorldMat.RALLY_BRONZE_RELIEF,
            cx + c * 0.98f * scale, figY, cz + s * 0.98f * scale,
            cx + c * 0.98f * scale, figY + 4.25f * scale, cz + s * 0.98f * scale,
            0.08f * scale, 0.06f * scale, 6,
            0.78f, 0.66f, 0.40f
        )
        m.addShadowQuad(cx, gy + 0.06f, cz, 2.5f * scale, 2.5f * scale)
    }

    private fun addAncientAmphoraCluster(
        m: WorldFossilRuinsBuilder.ArchMeshBuilder,
        cx: Float, cz: Float,
        yaw: Float,
        seed: Int
    ) {
        val c = cos(yaw); val s = sin(yaw)
        val offsets = arrayOf(
            floatArrayOf(0f, 0f, 1.0f, 0f),
            floatArrayOf(1.05f, 0.45f, 0.82f, 0f),
            floatArrayOf(-0.85f, 0.68f, 0.92f, 1f) // fallen amphora on its side!
        )
        for ((i, o) in offsets.withIndex()) {
            val px = cx + o[0] * c - o[1] * s
            val pz = cz + o[0] * s + o[1] * c
            val gy = WorldGeography.renderedTerrainY(px, pz) + 0.26f
            val sc = o[2]
            val useTerracotta = (i + seed) % 2 == 0
            val mat = if (useTerracotta) CustomWorldMat.VINEYARD_TERRACOTTA_TILE else CustomWorldMat.HARBOR_VERDIGRIS_COPPER
            val r = if (useTerracotta) 0.82f else 0.56f
            val g = if (useTerracotta) 0.52f else 0.78f
            val b = if (useTerracotta) 0.36f else 0.68f
            if (o[3] < 0.5f) {
                // Upright amphora: foot + ovoid body + neck + lip ring
                m.addCylinderWorld(MatId.STONE_LIGHT, mat, px, gy, pz, px, gy + 0.28f * sc, pz, 0.22f * sc, 0.16f * sc, 8, r * 0.86f, g * 0.86f, b * 0.86f)
                m.addEllipsoidWorld(MatId.STONE_LIGHT, mat, px, gy + 0.86f * sc, pz, 0.46f * sc, 0.62f * sc, 0.46f * sc, 4, 8, r, g, b)
                m.addCylinderWorld(MatId.STONE_LIGHT, mat, px, gy + 1.32f * sc, pz, px, gy + 1.78f * sc, pz, 0.22f * sc, 0.18f * sc, 8, r * 0.94f, g * 0.94f, b * 0.94f)
                m.addTorusRingWorld(MatId.STONE_LIGHT, mat, px, gy + 1.80f * sc, pz, 0.22f * sc, 0.06f * sc, 8, 4, r * 1.04f, g * 1.04f, b * 1.04f)
            } else {
                // Fallen amphora lying half-buried
                val ang = yaw + 0.65f
                m.addCylinderWorld(
                    MatId.STONE_LIGHT, mat,
                    px - cos(ang) * 0.65f * sc, gy + 0.34f * sc, pz - sin(ang) * 0.65f * sc,
                    px + cos(ang) * 0.65f * sc, gy + 0.34f * sc, pz + sin(ang) * 0.65f * sc,
                    0.42f * sc, 0.22f * sc, 8, r * 0.92f, g * 0.92f, b * 0.92f
                )
            }
        }
    }

    // =========================================================================
    // STYLE 1: CLASSICAL MARBLE/LIMESTONE TEMPLE RUINS
    // =========================================================================

    private fun buildClassicalTempleRuins(
        m: WorldFossilRuinsBuilder.ArchMeshBuilder,
        spec: WorldGeography.RuinsSiteSpec,
        pal: RuinsPalette,
        cR: Float, sR: Float
    ) {
        fun wx(lx: Float, lz: Float) = spec.x + lx * cR - lz * sR
        fun wz(lx: Float, lz: Float) = spec.z + lx * sR + lz * cR

        val baseGy = WorldGeography.renderedTerrainY(spec.x, spec.z) + 0.24f
        val podW = 17.2f; val podD = 11.8f

        // 1. 3-Tier Classical Crepidoma Stylobate Podium + Inlaid Mosaic Cella Floor
        m.addTaperedBoxWorld(MatId.STONE_LIGHT, pal.plinthMat, spec.x, baseGy, spec.z, podW + 2.4f, podD + 2.4f, podW + 2.1f, podD + 2.1f, 0.85f, spec.rot, pal.plinthR, pal.plinthG, pal.plinthB)
        m.addTaperedBoxWorld(MatId.STONE_LIGHT, pal.trimMat, spec.x, baseGy + 0.85f, spec.z, podW + 1.2f, podD + 1.2f, podW + 1.0f, podD + 1.0f, 0.80f, spec.rot, pal.trimR, pal.trimG, pal.trimB)
        m.addBoxWorld(MatId.STONE_LIGHT, pal.wallMat, spec.x, baseGy + 2.05f, spec.z, podW, 0.42f, podD, spec.rot, pal.stoneR, pal.stoneG, pal.stoneB)
        val deckY = baseGy + 2.47f

        // Inlaid Ceremonial Geometric Mosaic Sanctuary Floor (KONTOR_MOSAIC_PLAZA)
        m.addBoxWorld(MatId.STONE_LIGHT, pal.mosaicMat, spec.x, deckY + 0.04f, spec.z, podW - 2.4f, 0.05f, podD - 2.2f, spec.rot, 0.94f, 0.92f, 0.86f)

        // Grand Ceremonial Western Entrance Staircase (6 steps + cheek walls + twin bronze braziers!)
        val stairBaseX = -podW - 2.2f
        for (st in 0 until 6) {
            val stepX = stairBaseX - (5 - st) * 0.72f
            val stepH = (st + 1) * (2.46f / 6f)
            m.addBoxWorld(
                MatId.STONE_LIGHT, if (st % 2 == 0) pal.wallMat else pal.trimMat,
                wx(stepX, 0f), baseGy + stepH * 0.5f, wz(stepX, 0f),
                0.42f, stepH * 0.5f, 5.2f, spec.rot,
                pal.stoneR * (0.92f + st * 0.016f), pal.stoneG * (0.92f + st * 0.016f), pal.stoneB * (0.90f + st * 0.016f)
            )
        }
        for (side in -1..1 step 2) {
            val cxW = wx(stairBaseX - 1.8f, side * 5.7f); val czW = wz(stairBaseX - 1.8f, side * 5.7f)
            m.addTaperedBoxWorld(MatId.STONE_LIGHT, pal.trimMat, cxW, baseGy, czW, 2.5f, 0.62f, 2.3f, 0.54f, 1.55f, spec.rot, pal.trimR, pal.trimG, pal.trimB)
            addCeremonialBrazier(m, wx(stairBaseX - 3.6f, side * 5.7f), baseGy + 1.55f, wz(stairBaseX - 3.6f, side * 5.7f), spec.rot, pal, scale = 0.95f)
        }

        // 2. Inner Ruined Cella Sanctuary Wall, Carved Offering Altar & Golden Sun-Disc Relic
        val cellaX = wx(2.8f, 0f); val cellaZ = wz(2.8f, 0f)
        // Broken U-shaped cella back wall
        m.addBoxWorld(MatId.STONE_LIGHT, pal.wallMat, wx(8.2f, -2.6f), deckY + 2.2f, wz(8.2f, -2.6f), 0.72f, 2.2f, 3.2f, spec.rot, pal.stoneR * 0.92f, pal.stoneG * 0.92f, pal.stoneB * 0.90f)
        m.addBoxWorld(MatId.STONE_LIGHT, pal.wallMat, wx(8.2f, 3.2f), deckY + 1.35f, wz(8.2f, 3.2f), 0.72f, 1.35f, 2.2f, spec.rot, pal.stoneR * 0.90f, pal.stoneG * 0.90f, pal.stoneB * 0.88f)
        // Stepped marble altar table with bronze relief side & gilded sun-bowl
        m.addTaperedBoxWorld(MatId.STONE_LIGHT, pal.trimMat, cellaX, deckY, cellaZ, 2.3f, 1.6f, 2.0f, 1.35f, 0.48f, spec.rot, pal.trimR, pal.trimG, pal.trimB)
        m.addBoxWorld(MatId.STONE_LIGHT, pal.wallMat, cellaX, deckY + 1.05f, cellaZ, 1.65f, 0.58f, 1.05f, spec.rot, pal.stoneR * 1.04f, pal.stoneG * 1.03f, pal.stoneB * 1.00f)
        m.addBoxWorld(MatId.CANVAS_COLOR, CustomWorldMat.RALLY_BRONZE_RELIEF, wx(1.10f, 0f), deckY + 1.05f, wz(1.10f, 0f), 0.08f, 0.42f, 0.86f, spec.rot, 0.84f, 0.70f, 0.42f)
        m.addCylinderWorld(MatId.CANVAS_COLOR, CustomWorldMat.PALACE_GOLD, cellaX, deckY + 1.62f, cellaZ, cellaX, deckY + 2.02f, cellaZ, 0.36f, 0.62f, 10, 0.92f, 0.78f, 0.36f)

        // 3. Perimeter 5x2 Ultra-Fluted Colonnade + 2 Front Portico Inner Columns
        val colHFull = 9.8f
        val xSlots = floatArrayOf(-13.8f, -6.9f, 0f, 6.9f, 13.8f)
        val zSlots = floatArrayOf(-8.6f, 8.6f)
        for ((xi, lx) in xSlots.withIndex()) {
            for ((zi, lz) in zSlots.withIndex()) {
                val px = wx(lx, lz); val pz = wz(lx, lz)
                val isIntactPortico = xi <= 2 && (zi == 0 || xi <= 1)
                val h = when {
                    isIntactPortico -> colHFull
                    xi == 3 && zi == 0 -> colHFull * 0.68f
                    xi == 4 && zi == 0 -> colHFull * 0.32f
                    xi == 2 && zi == 1 -> colHFull * 0.74f
                    xi == 3 && zi == 1 -> colHFull * 0.44f
                    else -> colHFull * 0.22f
                }
                addUltraFlutedColumn(m, px, deckY, pz, h, 0.98f, intactCapital = isIntactPortico, yaw = spec.rot, pal = pal, seed = spec.seed + xi * 13 + zi * 7)
            }
        }
        // Two front inner hexastyle portico columns framing the staircase axis
        for (innerZ in floatArrayOf(-3.1f, 3.1f)) {
            addUltraFlutedColumn(m, wx(-13.8f, innerZ), deckY, wz(-13.8f, innerZ), colHFull, 0.96f, intactCapital = true, yaw = spec.rot, pal = pal, seed = spec.seed + 55)
        }

        // 4. Multi-Layer Classical Entablature: Architrave + Triglyph/Metope Relief Frieze + Cornice + Recessed Pediment
        val entY = deckY + colHFull + 1.10f
        // North & South intact architrave beams
        m.addBoxWorld(MatId.STONE_LIGHT, pal.wallMat, wx(-6.9f, -8.6f), entY + 0.55f, wz(-6.9f, -8.6f), 8.2f, 0.55f, 1.32f, spec.rot, pal.stoneR, pal.stoneG, pal.stoneB)
        m.addBoxWorld(MatId.STONE_LIGHT, pal.trimMat, wx(-6.9f, -8.6f), entY + 1.52f, wz(-6.9f, -8.6f), 8.1f, 0.42f, 1.24f, spec.rot, pal.trimR, pal.trimG, pal.trimB)
        m.addTaperedBoxWorld(MatId.STONE_LIGHT, pal.wallMat, wx(-6.9f, -8.6f), entY + 1.94f, wz(-6.9f, -8.6f), 8.1f, 1.26f, 8.5f, 1.58f, 0.42f, spec.rot, pal.stoneR * 1.03f, pal.stoneG * 1.03f, pal.stoneB * 1.01f)
        // Triglyphs & Bronze Metopes along North frieze
        for (ti in -5..5) {
            val tx = -6.9f + ti * 1.45f
            val isTriglyph = (ti and 1) == 0
            if (isTriglyph) {
                m.addBoxWorld(MatId.STONE_LIGHT, pal.wallMat, wx(tx, -9.88f), entY + 1.52f, wz(tx, -9.88f), 0.28f, 0.40f, 0.14f, spec.rot, pal.stoneR * 1.04f, pal.stoneG * 1.04f, pal.stoneB * 1.02f)
            } else {
                m.addBoxWorld(MatId.CANVAS_COLOR, CustomWorldMat.RALLY_BRONZE_RELIEF, wx(tx, -9.84f), entY + 1.52f, wz(tx, -9.84f), 0.42f, 0.34f, 0.08f, spec.rot, 0.78f, 0.66f, 0.44f)
            }
        }
        // Shorter broken South entablature
        m.addBoxWorld(MatId.STONE_LIGHT, pal.wallMat, wx(-10.2f, 8.6f), entY + 0.55f, wz(-10.2f, 8.6f), 4.9f, 0.55f, 1.32f, spec.rot, pal.stoneR, pal.stoneG, pal.stoneB)
        m.addTaperedBoxWorld(MatId.STONE_LIGHT, pal.trimMat, wx(-10.2f, 8.6f), entY + 1.10f, wz(-10.2f, 8.6f), 4.8f, 1.24f, 5.1f, 1.48f, 0.55f, spec.rot, pal.trimR, pal.trimG, pal.trimB)

        // West Portico Cross Entablature + Dramatic Recessed Triangular Pediment with Golden Sun Tympanum Emblem!
        val gableX = wx(-13.8f, 0f); val gableZ = wz(-13.8f, 0f)
        m.addBoxWorld(MatId.STONE_LIGHT, pal.wallMat, gableX, entY + 0.55f, gableZ, 1.36f, 0.55f, 10.1f, spec.rot, pal.stoneR, pal.stoneG, pal.stoneB)
        m.addBoxWorld(MatId.STONE_LIGHT, pal.trimMat, gableX, entY + 1.50f, gableZ, 1.28f, 0.42f, 10.0f, spec.rot, pal.trimR, pal.trimG, pal.trimB)
        m.addTaperedBoxWorld(MatId.STONE_LIGHT, pal.wallMat, gableX, entY + 1.92f, gableZ, 1.30f, 10.0f, 1.68f, 10.45f, 0.44f, spec.rot, pal.stoneR * 1.03f, pal.stoneG * 1.03f, pal.stoneB * 1.01f)
        // Recessed tympanum triangle + outer raking cornice frame
        val pedBaseY = entY + 2.36f
        m.addWedgePedimentWorld(MatId.STONE_LIGHT, pal.trimMat, gableX, pedBaseY, gableZ, 9.6f, 3.65f, 1.18f, spec.rot + PI.toFloat() * 0.5f, pal.trimR * 0.96f, pal.trimG * 0.96f, pal.trimB * 0.94f)
        m.addWedgePedimentWorld(MatId.STONE_LIGHT, pal.wallMat, gableX, pedBaseY + 0.55f, gableZ, 10.55f, 3.85f, 1.66f, spec.rot + PI.toFloat() * 0.5f, pal.stoneR * 1.04f, pal.stoneG * 1.04f, pal.stoneB * 1.02f)
        // Sculpted Bronze & Gold Sun-Disc Emblem centered on West Pediment Tympanum
        val embX = wx(-15.05f, 0f); val embZ = wz(-15.05f, 0f)
        m.addCylinderWorld(
            MatId.CANVAS_COLOR, CustomWorldMat.PALACE_GOLD,
            embX, pedBaseY + 1.55f, embZ, embX - cR * 0.24f, pedBaseY + 1.55f, embZ - sR * 0.24f,
            1.15f, 0.95f, 12, 0.90f, 0.76f, 0.36f
        )
        // Oxidized Verdigris Acroterion Apex Ornament at Pediment Peak
        m.addEllipsoidWorld(
            MatId.CANVAS_COLOR, CustomWorldMat.HARBOR_VERDIGRIS_COPPER,
            gableX, pedBaseY + 4.78f, gableZ, 0.55f, 0.78f, 0.55f, 4, 7, 0.52f, 0.78f, 0.68f
        )
        // Hanging ivy draping from the broken South entablature end
        addHangingIvyDrape(m, wx(-5.5f, 9.6f), entY + 1.2f, wz(-5.5f, 9.6f), dropLen = 4.2f, spread = 1.6f, yaw = spec.rot, pal = pal, seed = spec.seed + 33)

        // 5. Earthquake-Toppled Domino Row of 4 Fallen Fluted Column Drums beside the Rear-Right Stump
        for (di in 0 until 4) {
            val dLx = 16.5f + di * 2.35f
            val dLz = 8.4f + di * 0.65f
            val dxp = wx(dLx, dLz); val dzp = wz(dLx, dLz)
            val dgy = WorldGeography.renderedTerrainY(dxp, dzp) + 0.26f
            val dir = spec.rot + 0.22f + (di - 1.5f) * 0.14f
            m.addFlutedShaftWorld(
                MatId.STONE_LIGHT, pal.wallMat,
                dxp - cos(dir) * 0.85f, dgy + 0.74f, dzp - sin(dir) * 0.85f,
                dxp + cos(dir) * 0.85f, dgy + 0.74f, dzp + sin(dir) * 0.85f,
                0.92f, 0.90f, fluteCount = 10, fluteDepth = 0.085f, entasis = 0f,
                brokenTop = (di == 3), seed = spec.seed + di * 19,
                r = pal.stoneR * (0.96f - di * 0.03f), g = pal.stoneG * (0.96f - di * 0.03f), b = pal.stoneB * (0.94f - di * 0.03f)
            )
            m.addShadowQuad(dxp, dgy + 0.05f, dzp, 1.45f, 1.45f)
        }

        // 6. Monumental Propylaea Entrance Voussoir Archway framing the East approach
        addMonumentalVoussoirArch(
            m, wx(spec.rx * 0.37f, spec.rz * 0.15f), wz(spec.rx * 0.37f, spec.rz * 0.15f),
            spanHalf = 3.4f, pierHeight = 5.6f, archThickness = 1.65f, depthHalf = 1.52f,
            yaw = spec.rot + PI.toFloat() * 0.5f, pal = pal, seed = spec.seed + 141
        )
        m.addShadowQuad(spec.x, baseGy + 0.08f, spec.z, podW + 3f, podD + 3f)
    }

    // =========================================================================
    // STYLE 2: SUNKEN IMPERIAL CITADEL RUINS
    // =========================================================================

    private fun buildSunkenCitadelRuins(
        m: WorldFossilRuinsBuilder.ArchMeshBuilder,
        spec: WorldGeography.RuinsSiteSpec,
        pal: RuinsPalette,
        cR: Float, sR: Float
    ) {
        fun wx(lx: Float, lz: Float) = spec.x + lx * cR - lz * sR
        fun wz(lx: Float, lz: Float) = spec.z + lx * sR + lz * cR

        // 1. Sunken Ceremonial Citadel Courtyard Mosaic Medallion
        val cGy = WorldGeography.renderedTerrainY(spec.x, spec.z) + 0.27f
        m.addCylinderWorld(
            MatId.STONE_LIGHT, pal.plinthMat,
            wx(0f, 5.5f), cGy, wz(0f, 5.5f), wx(0f, 5.5f), cGy + 0.24f, wz(0f, 5.5f),
            9.2f, 8.9f, 18, pal.plinthR, pal.plinthG, pal.plinthB
        )
        m.addCylinderWorld(
            MatId.STONE_LIGHT, pal.mosaicMat,
            wx(0f, 5.5f), cGy + 0.24f, wz(0f, 5.5f), wx(0f, 5.5f), cGy + 0.32f, wz(0f, 5.5f),
            8.2f, 8.2f, 18, 0.90f, 0.88f, 0.82f
        )

        // 2. Monumental Triumphal Citadel Gate Arch with Rusted Iron Portcullis & Flanking Bastions
        val gateX = wx(0f, -6.2f); val gateZ = wz(0f, -6.2f)
        addMonumentalVoussoirArch(
            m, gateX, gateZ,
            spanHalf = 4.5f, pierHeight = 7.4f, archThickness = 2.25f, depthHalf = 2.20f,
            yaw = spec.rot, pal = pal, seed = spec.seed + 201,
            includeAtticCrown = true, includePortcullis = true
        )
        // Twin flanking citadel gatehouse braziers
        for (side in -1..1 step 2) {
            val bx = wx(side * 6.8f, -2.5f); val bz = wz(side * 6.8f, -2.5f)
            val bgy = WorldGeography.renderedTerrainY(bx, bz) + 0.26f
            addCeremonialBrazier(m, bx, bgy, bz, spec.rot, pal, scale = 1.10f)
        }

        // 3. Buttressed Ruined Curtain Wall Wings with Parapet Corbels, Merlons & Breach Rubble
        val wallSegs = arrayOf(
            floatArrayOf(-12.6f, -6.2f, 6.2f, 5.4f, 1.65f, 0f),
            floatArrayOf(12.4f, -6.2f, 5.8f, 4.1f, 1.65f, 0f),
            floatArrayOf(-18.2f, 4.8f, 1.65f, 4.5f, 9.2f, 0f),
            floatArrayOf(17.2f, 3.4f, 1.65f, 3.3f, 7.6f, 0f)
        )
        for ((wi, ws) in wallSegs.withIndex()) {
            val px = wx(ws[0], ws[1]); val pz = wz(ws[0], ws[1])
            val gy = WorldGeography.renderedTerrainY(px, pz) + 0.24f
            // Battered stone wall foundation plinth
            m.addTaperedBoxWorld(
                MatId.STONE_LIGHT, pal.plinthMat,
                px, gy, pz,
                ws[2] * 1.03f, ws[4] * 1.24f, ws[2] * 1.01f, ws[4] * 1.05f, 1.15f,
                spec.rot, pal.plinthR, pal.plinthG, pal.plinthB
            )
            // Main ashlar curtain wall body
            m.addBoxWorld(
                MatId.STONE_LIGHT, pal.wallMat,
                px, gy + 1.15f + (ws[3] - 1.15f) * 0.5f, pz,
                ws[2], (ws[3] - 1.15f) * 0.5f, ws[4],
                spec.rot, pal.stoneR * 0.95f, pal.stoneG * 0.95f, pal.stoneB * 0.93f
            )
            // Corbelled stone parapet ledge + staggered crenellation merlons
            val topY = gy + ws[3]
            if (ws[2] > 3f) {
                m.addTaperedBoxWorld(
                    MatId.STONE_LIGHT, pal.trimMat,
                    px, topY - 0.12f, pz,
                    ws[2], ws[4], ws[2] * 1.02f, ws[4] * 1.16f, 0.36f,
                    spec.rot, pal.trimR, pal.trimG, pal.trimB
                )
                for (ci in -2..2) {
                    if (wi == 1 && ci == 2) continue // broken gap!
                    val mx = wx(ws[0] + ci * 2.5f, ws[1]); val mz = wz(ws[0] + ci * 2.5f, ws[1])
                    val mh = if ((ci + wi) % 3 == 0) 0.55f else 1.05f
                    m.addTaperedBoxWorld(
                        MatId.STONE_LIGHT, pal.trimMat,
                        mx, topY + 0.22f, mz,
                        0.72f, ws[4] * 0.88f, 0.62f, ws[4] * 0.78f, mh,
                        spec.rot, pal.trimR * 1.03f, pal.trimG * 1.03f, pal.trimB * 1.01f
                    )
                }
                // Heavy exterior masonry buttresses
                for (bi in -1..1 step 2) {
                    val bx = wx(ws[0] + bi * ws[2] * 0.55f, ws[1] - ws[4] - 0.65f)
                    val bz = wz(ws[0] + bi * ws[2] * 0.55f, ws[1] - ws[4] - 0.65f)
                    m.addTaperedBoxWorld(
                        MatId.STONE_LIGHT, pal.plinthMat,
                        bx, gy, bz, 0.92f, 0.88f, 0.76f, 0.42f, ws[3] * 0.78f,
                        spec.rot, pal.plinthR * 1.04f, pal.plinthG * 1.04f, pal.plinthB * 1.02f
                    )
                }
            } else {
                // Side wings: jagged ruined parapet stepping down + hanging ivy
                for (ci in -2..2) {
                    val lzOff = ws[1] + ci * (ws[4] * 0.38f)
                    val mx = wx(ws[0], lzOff); val mz = wz(ws[0], lzOff)
                    val mh = (0.4f + ((ci + 3) % 3) * 0.45f)
                    m.addBoxWorld(MatId.STONE_LIGHT, pal.trimMat, mx, topY + mh * 0.5f, mz, ws[2] * 0.88f, mh * 0.5f, 0.95f, spec.rot, pal.trimR, pal.trimG, pal.trimB)
                }
                addHangingIvyDrape(m, wx(ws[0] + (if (ws[0] < 0) 1.7f else -1.7f), ws[1]), topY, wz(ws[0] + (if (ws[0] < 0) 1.7f else -1.7f), ws[1]), 2.8f, 1.3f, spec.rot + PI.toFloat() * 0.5f, pal, spec.seed + wi * 31)
            }
        }

        // 4. Hollowed Fractured Round Citadel Keep / Watchtower with Battered Plinth, Stringcourses & Jagged Crown
        val twX = wx(-18.6f, -6.2f); val twZ = wz(-18.6f, -6.2f)
        val twGy = WorldGeography.renderedTerrainY(twX, twZ) + 0.24f
        // Heavy battered stone plinth
        m.addCylinderWorld(MatId.STONE_LIGHT, pal.plinthMat, twX, twGy, twZ, twX, twGy + 2.2f, twZ, 5.1f, 4.35f, 16, pal.plinthR, pal.plinthG, pal.plinthB)
        // Lower intact round tower drum
        m.addCylinderWorld(MatId.STONE_LIGHT, pal.wallMat, twX, twGy + 2.2f, twZ, twX, twGy + 6.8f, twZ, 4.35f, 4.05f, 16, pal.stoneR * 0.94f, pal.stoneG * 0.94f, pal.stoneB * 0.92f)
        // Molded stone stringcourse torus band
        m.addTorusRingWorld(MatId.STONE_LIGHT, pal.trimMat, twX, twGy + 6.85f, twZ, 4.18f, 0.26f, 16, 5, pal.trimR * 1.05f, pal.trimG * 1.05f, pal.trimB * 1.03f)
        // Upper diagonally fractured tower drum (high jagged west side, crumbled east wall!)
        m.addFlutedShaftWorld(
            MatId.STONE_LIGHT, pal.wallMat,
            twX, twGy + 6.95f, twZ, twX, twGy + 10.6f, twZ,
            4.05f, 3.92f, fluteCount = 8, fluteDepth = 0.025f, entasis = 0f,
            brokenTop = true, seed = spec.seed + 77,
            r = pal.stoneR * 0.96f, g = pal.stoneG * 0.96f, b = pal.stoneB * 0.94f
        )
        // Arrow-slit dark embrasures around the watchtower
        for (ai in 0 until 4) {
            val a = spec.rot + ai * (PI.toFloat() * 0.5f) + 0.35f
            val sx = twX + cos(a) * 4.15f; val sz = twZ + sin(a) * 4.15f
            m.addBoxWorld(MatId.STONE_LIGHT, CustomWorldMat.SMELTER_IRON, sx, twGy + 5.1f, sz, 0.22f, 0.95f, 0.22f, a, 0.16f, 0.16f, 0.18f)
        }
        addHangingIvyDrape(m, twX + cR * 4.1f, twGy + 8.6f, twZ + sR * 4.1f, 4.4f, 1.5f, spec.rot, pal, spec.seed + 111)
        m.addShadowQuad(twX, twGy + 0.06f, twZ, 6.2f, 6.2f)
    }

    // =========================================================================
    // STYLE 3: MEGALITH ASTRONOMICAL SANCTUARY RUINS
    // =========================================================================

    private fun buildMegalithSanctuaryRuins(
        m: WorldFossilRuinsBuilder.ArchMeshBuilder,
        spec: WorldGeography.RuinsSiteSpec,
        pal: RuinsPalette,
        cR: Float, sR: Float
    ) {
        fun wx(lx: Float, lz: Float) = spec.x + lx * cR - lz * sR
        fun wz(lx: Float, lz: Float) = spec.z + lx * sR + lz * cR

        val cGy = WorldGeography.renderedTerrainY(spec.x, spec.z) + 0.24f

        // 1. 3-Tier Circular Stepped Sun-Altar Dais with Inlaid Celestial Mosaic & Bronze/Gold Armillary Sundial
        m.addCylinderWorld(MatId.STONE_LIGHT, pal.plinthMat, spec.x, cGy, spec.z, spec.x, cGy + 0.85f, spec.z, 8.6f, 8.1f, 20, pal.plinthR, pal.plinthG, pal.plinthB)
        m.addCylinderWorld(MatId.STONE_LIGHT, pal.trimMat, spec.x, cGy + 0.85f, spec.z, spec.x, cGy + 1.62f, spec.z, 6.5f, 6.1f, 18, pal.trimR, pal.trimG, pal.trimB)
        m.addCylinderWorld(MatId.STONE_LIGHT, pal.mosaicMat, spec.x, cGy + 1.62f, spec.z, spec.x, cGy + 1.82f, spec.z, 5.75f, 5.75f, 18, 0.92f, 0.90f, 0.82f)
        // Carved stone sun-altar pedestal + Bronze & Gold Celestial Armillary Rings!
        val altY = cGy + 1.82f
        m.addTaperedBoxWorld(MatId.STONE_LIGHT, pal.trimMat, spec.x, altY, spec.z, 2.4f, 1.6f, 2.1f, 1.35f, 0.98f, spec.rot, pal.stoneR * 1.04f, pal.stoneG * 1.04f, pal.stoneB * 1.00f)
        m.addTorusRingWorld(MatId.CANVAS_COLOR, CustomWorldMat.RALLY_BRONZE_RELIEF, spec.x, altY + 2.35f, spec.z, 1.55f, 0.14f, 14, 5, 0.84f, 0.70f, 0.40f)
        // Tilted ecliptic golden ring & bronze gnomon spear piercing the sun-disc
        m.addTiltedBoxWorld(MatId.CANVAS_COLOR, CustomWorldMat.PALACE_GOLD, spec.x, altY + 2.35f, spec.z, 1.62f, 0.12f, 0.16f, spec.rot + 0.4f, 0.52f, 0.94f, 0.80f, 0.36f)
        m.addCylinderWorld(
            MatId.CANVAS_COLOR, CustomWorldMat.PALACE_GOLD,
            spec.x - cR * 0.95f, altY + 1.15f, spec.z - sR * 0.95f,
            spec.x + cR * 1.15f, altY + 3.65f, spec.z + sR * 1.15f,
            0.09f, 0.04f, 8, 0.94f, 0.80f, 0.38f
        )
        m.addEllipsoidWorld(MatId.CANVAS_COLOR, CustomWorldMat.PALACE_GOLD, spec.x, altY + 2.35f, spec.z, 0.44f, 0.44f, 0.44f, 4, 8, 0.95f, 0.82f, 0.38f)

        // 4 Cardinal Orientation Rune Stelae flanking the central dais
        for (ci in 0 until 4) {
            val a = spec.rot + ci * (PI.toFloat() * 0.5f)
            val sx = spec.x + cos(a) * 9.8f; val sz = spec.z + sin(a) * 9.8f
            val sgy = WorldGeography.renderedTerrainY(sx, sz) + 0.24f
            m.addSculptedMegalithWorld(
                MatId.STONE_LIGHT, pal.trimMat, sx, sgy, sz,
                0.78f, 3.6f, 0.48f, a + PI.toFloat() * 0.5f, (ci - 1.5f) * 0.03f, spec.seed + ci * 17,
                pal.trimR * 1.02f, pal.trimG * 1.02f, pal.trimB * 1.00f
            )
            // Carved bronze astronomical tablet inset on inner face
            m.addBoxWorld(
                MatId.CANVAS_COLOR, CustomWorldMat.RALLY_BRONZE_RELIEF,
                sx - cos(a) * 0.46f, sgy + 1.9f, sz - sin(a) * 0.46f,
                0.48f, 0.72f, 0.09f, a + PI.toFloat() * 0.5f, 0.82f, 0.68f, 0.42f
            )
        }

        // 2. Inner 8-Stone Bluestone Horseshoe Ring
        val innerR = 12.2f
        for (i in 0 until 8) {
            val a = spec.rot + 0.32f + (i.toFloat() / 8f) * (TWO_PI * 0.82f)
            val bx = spec.x + cos(a) * innerR; val bz = spec.z + sin(a) * innerR
            val bgy = WorldGeography.renderedTerrainY(bx, bz) + 0.22f
            val bh = 3.2f + (i % 3) * 0.85f
            val lean = (hash01(spec.seed, 250 + i) - 0.5f) * 0.14f
            m.addSculptedMegalithWorld(
                MatId.STONE_LIGHT, CustomWorldMat.FORTRESS_PLINTH, bx, bgy, bz,
                0.85f, bh, 0.68f, a + PI.toFloat() * 0.5f, lean, spec.seed + 260 + i * 11,
                pal.plinthR * 0.94f, pal.plinthG * 0.98f, pal.plinthB * 1.06f
            )
        }

        // 3. Grand Stonehenge-Style Outer Ring of 6 Colossal Sculpted Megalith Trilithon Pairs
        val ringR = 17.8f
        val pairCount = 6
        for (i in 0 until pairCount) {
            val aCenter = spec.rot + (i.toFloat() / pairCount) * TWO_PI
            val tang = aCenter + PI.toFloat() * 0.5f
            val h1 = 7.6f + (i % 3) * 1.35f
            val intactLintel = (i % 2 == 0)
            val h2 = if (intactLintel) h1 else h1 * 0.58f
            val p1x = spec.x + cos(aCenter - 0.135f) * ringR
            val p1z = spec.z + sin(aCenter - 0.135f) * ringR
            val p2x = spec.x + cos(aCenter + 0.135f) * ringR
            val p2z = spec.z + sin(aCenter + 0.135f) * ringR
            val gy1 = WorldGeography.renderedTerrainY(p1x, p1z) + 0.22f
            val gy2 = WorldGeography.renderedTerrainY(p2x, p2z) + 0.22f
            val lean1 = if (intactLintel) 0.02f else 0.08f
            val lean2 = if (intactLintel) -0.02f else -0.10f

            m.addSculptedMegalithWorld(
                MatId.STONE_LIGHT, pal.wallMat, p1x, gy1, p1z,
                1.38f, h1, 1.04f, tang, lean1, spec.seed + i * 31,
                pal.stoneR, pal.stoneG, pal.stoneB
            )
            m.addSculptedMegalithWorld(
                MatId.STONE_LIGHT, pal.wallMat, p2x, gy2, p2z,
                1.38f, h2, 1.04f, tang, lean2, spec.seed + i * 37 + 5,
                pal.stoneR * 0.94f, pal.stoneG * 0.94f, pal.stoneB * 0.92f
            )

            if (intactLintel) {
                // Carved mortise-and-tenon lintel cap + hanging ivy
                val mx = (p1x + p2x) * 0.5f; val mz = (p1z + p2z) * 0.5f
                val topY = max(gy1, gy2) + h1 - 0.12f
                m.addTaperedBoxWorld(
                    MatId.STONE_LIGHT, pal.trimMat, mx, topY, mz,
                    4.15f, 1.24f, 3.88f, 1.12f, 1.52f, tang,
                    pal.trimR * 1.06f, pal.trimG * 1.06f, pal.trimB * 1.04f
                )
                addHangingIvyDrape(m, mx, topY + 0.5f, mz, dropLen = 3.1f, spread = 1.6f, yaw = tang, pal = pal, seed = spec.seed + i * 47)
            } else {
                // Exposed carved tenon boss on intact upright + Fallen broken lintel resting on the turf!
                m.addCylinderWorld(MatId.STONE_LIGHT, pal.trimMat, p1x, gy1 + h1 - 0.1f, p1z, p1x, gy1 + h1 + 0.52f, p1z, 0.42f, 0.34f, 8, pal.trimR, pal.trimG, pal.trimB)
                val fx = spec.x + cos(aCenter) * (ringR + 3.8f)
                val fz = spec.z + sin(aCenter) * (ringR + 3.8f)
                val fgy = WorldGeography.renderedTerrainY(fx, fz) + 0.24f
                m.addTiltedBoxWorld(
                    MatId.STONE_LIGHT, pal.trimMat, fx, fgy + 0.65f, fz,
                    3.25f, 0.68f, 1.08f, tang + 0.28f, 0.12f,
                    pal.trimR * 0.92f, pal.trimG * 0.92f, pal.trimB * 0.90f
                )
            }
            m.addShadowQuad(p1x, gy1 + 0.06f, p1z, 2.7f, 2.7f)
            m.addShadowQuad(p2x, gy2 + 0.06f, p2z, 2.7f, 2.7f)
        }

        // 4. Twin Entrance Avenue Heel-Stone Sentinel Menhirs
        for (side in -1..1 step 2) {
            val mx = wx(spec.rx * 0.38f, side * 5.2f); val mz = wz(spec.rx * 0.38f, side * 5.2f)
            val mgy = WorldGeography.renderedTerrainY(mx, mz) + 0.22f
            m.addSculptedMegalithWorld(
                MatId.STONE_LIGHT, pal.wallMat, mx, mgy, mz,
                1.45f, 6.4f, 1.08f, spec.rot + side * 0.2f, side * 0.09f, spec.seed + 501 + side,
                pal.stoneR * 0.96f, pal.stoneG * 0.96f, pal.stoneB * 0.94f
            )
            addCeremonialBrazier(m, wx(spec.rx * 0.32f, side * 4.4f), mgy, wz(spec.rx * 0.32f, side * 4.4f), spec.rot, pal, scale = 0.9f)
        }
    }

    // =========================================================================
    // STYLE 4: TWO-TIER ROMAN AQUEDUCT ARCADE & NYMPHAEUM CISTERN RUINS
    // =========================================================================

    private fun buildAncientAqueductRuins(
        m: WorldFossilRuinsBuilder.ArchMeshBuilder,
        spec: WorldGeography.RuinsSiteSpec,
        pal: RuinsPalette,
        cR: Float, sR: Float
    ) {
        fun wx(lx: Float, lz: Float) = spec.x + lx * cR - lz * sR
        fun wz(lx: Float, lz: Float) = spec.z + lx * sR + lz * cR

        val spanStep = 10.8f
        val aqZ = -4.6f
        val baseYCenter = WorldGeography.renderedTerrainY(wx(0f, aqZ), wz(0f, aqZ)) + 0.24f

        // 1. Lower Tier: 3 Grand Monumental Voussoir Arches with Cutwater Buttresses
        for (i in -1..1) {
            val lx = i * spanStep
            addMonumentalVoussoirArch(
                m, wx(lx, aqZ), wz(lx, aqZ),
                spanHalf = 3.9f, pierHeight = 7.4f, archThickness = 1.62f, depthHalf = 1.92f,
                yaw = spec.rot, pal = pal, seed = spec.seed + 300 + i * 17,
                includeAtticCrown = false
            )
        }
        // Heavy triangular cutwater buttresses on the lower aqueduct piers
        for (pi in -2..1) {
            val lx = (pi + 0.5f) * spanStep
            for (side in -1..1 step 2) {
                val bx = wx(lx, aqZ + side * 2.55f); val bz = wz(lx, aqZ + side * 2.55f)
                val bgy = WorldGeography.renderedTerrainY(bx, bz) + 0.24f
                m.addTaperedBoxWorld(
                    MatId.STONE_LIGHT, pal.plinthMat, bx, bgy, bz,
                    1.15f, 0.92f, 0.88f, 0.36f, 4.4f,
                    spec.rot, pal.plinthR, pal.plinthG, pal.plinthB
                )
            }
        }

        // Continuous intermediate cornice stringcourse separating Lower & Upper Arcade Tiers
        val midCorniceY = baseYCenter + 11.85f
        m.addTaperedBoxWorld(
            MatId.STONE_LIGHT, pal.trimMat, wx(0f, aqZ), midCorniceY, wz(0f, aqZ),
            spanStep * 1.56f, 2.02f, spanStep * 1.60f, 2.24f, 0.62f,
            spec.rot, pal.trimR * 1.05f, pal.trimG * 1.05f, pal.trimB * 1.03f
        )

        // 2. Upper Tier: 6 Slender Roman Upper-Arcade Arches carrying the Elevated Water Specus!
        val upperBaseY = midCorniceY + 0.62f
        val upperSpan = spanStep * 0.5f
        for (ui in -2..3) {
            val lx = (ui - 0.5f) * upperSpan
            val ux = wx(lx, aqZ); val uz = wz(lx, aqZ)
            // Left & right slender upper piers
            for (sSide in -1..1 step 2) {
                val px = wx(lx + sSide * (upperSpan * 0.41f), aqZ)
                val pz = wz(lx + sSide * (upperSpan * 0.41f), aqZ)
                m.addBoxWorld(MatId.STONE_LIGHT, pal.wallMat, px, upperBaseY + 1.55f, pz, 0.58f, 1.55f, 1.56f, spec.rot, pal.stoneR, pal.stoneG, pal.stoneB)
            }
            // 7-voussoir upper semicircular arch
            val rU = upperSpan * 0.34f
            for (vi in 0 until 7) {
                val a = PI.toFloat() * ((vi + 0.5f) / 7f)
                val vx = lx + cos(a) * rU
                val vy = upperBaseY + 3.05f + sin(a) * rU * 0.85f
                m.addTiltedBoxWorld(
                    MatId.STONE_LIGHT, if (vi == 3) pal.trimMat else pal.wallMat,
                    wx(vx, aqZ), vy, wz(vx, aqZ),
                    0.48f, 0.42f, 1.62f, spec.rot, a - PI.toFloat() * 0.5f,
                    pal.stoneR * (if (vi == 3) 1.06f else 0.96f), pal.stoneG * (if (vi == 3) 1.06f else 0.96f), pal.stoneB * 0.94f
                )
            }
            if (ui == 0) {
                addHangingIvyDrape(m, ux, upperBaseY + 4.4f, uz + cR * 1.65f, 4.6f, 1.5f, spec.rot, pal, spec.seed + 351)
            }
        }

        // 3. Elevated Stone Water-Channel Specus with Live Animated Water Gleaming Along the Crest!
        val specusFloorY = upperBaseY + 4.85f
        val specusHalfLen = spanStep * 1.56f
        m.addBoxWorld(MatId.STONE_LIGHT, pal.plinthMat, wx(0f, aqZ), specusFloorY, wz(0f, aqZ), specusHalfLen, 0.34f, 1.68f, spec.rot, pal.plinthR, pal.plinthG, pal.plinthB)
        for (side in -1..1 step 2) {
            m.addBoxWorld(
                MatId.STONE_LIGHT, pal.trimMat,
                wx(0f, aqZ + side * 1.38f), specusFloorY + 0.86f, wz(0f, aqZ + side * 1.38f),
                specusHalfLen, 0.62f, 0.34f, spec.rot, pal.trimR * 1.04f, pal.trimG * 1.04f, pal.trimB * 1.02f
            )
        }
        // Live reflective water flowing inside the elevated stone aqueduct trough
        val aqWaterY = specusFloorY + 1.02f
        val ax0 = wx(-specusHalfLen + 0.3f, aqZ - 1.02f); val az0 = wz(-specusHalfLen + 0.3f, aqZ - 1.02f)
        val ax1 = wx(-specusHalfLen + 0.3f, aqZ + 1.02f); val az1 = wz(-specusHalfLen + 0.3f, aqZ + 1.02f)
        val ax2 = wx(specusHalfLen - 0.3f, aqZ + 1.02f); val az2 = wz(specusHalfLen - 0.3f, aqZ + 1.02f)
        val ax3 = wx(specusHalfLen - 0.3f, aqZ - 1.02f); val az3 = wz(specusHalfLen - 0.3f, aqZ - 1.02f)
        m.addWaterQuad(ax0, az0, ax1, az1, ax2, az2, ax3, az3, aqWaterY, depthNeg = -0.75f)

        // 4. Dramatic Collapsed Span Gap: Cantilevered Broken Arch Stub + Standalone Shattered End Pier
        val endX = wx(2.22f * spanStep, aqZ); val endZ = wz(2.22f * spanStep, aqZ)
        val eGy = WorldGeography.renderedTerrainY(endX, endZ) + 0.24f
        m.addTaperedBoxWorld(MatId.STONE_LIGHT, pal.plinthMat, endX, eGy, endZ, 1.85f, 2.25f, 1.62f, 2.02f, 1.4f, spec.rot, pal.plinthR, pal.plinthG, pal.plinthB)
        m.addBoxWorld(MatId.STONE_LIGHT, pal.wallMat, endX, eGy + 4.2f, endZ, 1.52f, 2.8f, 1.92f, spec.rot, pal.stoneR, pal.stoneG, pal.stoneB)
        // Broken diagonal masonry stump on top of end pier
        m.addTiltedBoxWorld(MatId.STONE_LIGHT, pal.trimMat, wx(2.14f * spanStep, aqZ), eGy + 7.4f, wz(2.14f * spanStep, aqZ), 1.45f, 0.72f, 1.75f, spec.rot, 0.32f, pal.trimR, pal.trimG, pal.trimB)
        // Tumbled fallen voussoir stones in the collapsed span gap
        for (gi in 0 until 4) {
            val gx = wx(1.62f * spanStep + (gi - 1.5f) * 1.9f, aqZ + (gi % 2 - 0.5f) * 2.2f)
            val gz = wz(1.62f * spanStep + (gi - 1.5f) * 1.9f, aqZ + (gi % 2 - 0.5f) * 2.2f)
            val ggy = WorldGeography.renderedTerrainY(gx, gz) + 0.26f
            m.addTiltedBoxWorld(MatId.STONE_LIGHT, pal.wallMat, gx, ggy + 0.52f, gz, 0.92f, 0.58f, 1.05f, spec.rot + gi * 0.6f, 0.24f, pal.stoneR * 0.90f, pal.stoneG * 0.90f, pal.stoneB * 0.88f)
        }

        // 5. Roman Nymphaeum Cistern Shrine at Base with Verdigris Bronze Waterspouts & Mosaic Basin
        val nymX = wx(0f, 5.8f); val nymZ = wz(0f, 5.8f)
        val nGy = WorldGeography.renderedTerrainY(nymX, nymZ) + 0.24f
        // Semicircular / 3-sided nymphaeum back shrine wall with bronze dedication plaque
        m.addBoxWorld(MatId.STONE_LIGHT, pal.wallMat, wx(0f, 2.5f), nGy + 2.35f, wz(0f, 2.5f), 5.6f, 2.35f, 0.85f, spec.rot, pal.stoneR, pal.stoneG, pal.stoneB)
        m.addTaperedBoxWorld(MatId.STONE_LIGHT, pal.trimMat, wx(0f, 2.5f), nGy + 4.70f, wz(0f, 2.5f), 5.65f, 0.90f, 6.05f, 1.18f, 0.45f, spec.rot, pal.trimR * 1.04f, pal.trimG * 1.04f, pal.trimB * 1.02f)
        m.addBoxWorld(MatId.CANVAS_COLOR, CustomWorldMat.RALLY_BRONZE_RELIEF, wx(0f, 3.40f), nGy + 3.25f, wz(0f, 3.40f), 2.4f, 0.68f, 0.10f, spec.rot, 0.84f, 0.70f, 0.42f)
        // Twin patinated bronze waterspout pipes projecting over the settling basin
        for (spSide in -1..1 step 2) {
            m.addCylinderWorld(
                MatId.CANVAS_COLOR, CustomWorldMat.HARBOR_VERDIGRIS_COPPER,
                wx(spSide * 2.4f, 3.1f), nGy + 1.85f, wz(spSide * 2.4f, 3.1f),
                wx(spSide * 2.4f, 4.35f), nGy + 1.65f, wz(spSide * 2.4f, 4.35f),
                0.22f, 0.16f, 8, 0.54f, 0.78f, 0.68f
            )
        }
        // Carved stone nymphaeum settling basin + mosaic bottom + live animated water
        buildSunkenReflectingPool(m, nymX, nymZ, 5.2f, 2.6f, spec.rot, pal, spec.seed + 390, compact = true)
    }

    // =========================================================================
    // SHARED MONUMENTS: INSCRIBED OBELISK, STEPPED REFLECTING POOL, ANCIENT FLORA
    // =========================================================================

    private fun buildCarvedObelisk(
        m: WorldFossilRuinsBuilder.ArchMeshBuilder,
        cx: Float, cz: Float,
        yaw: Float,
        pal: RuinsPalette,
        height: Float,
        seed: Int
    ) {
        val gy = WorldGeography.renderedTerrainY(cx, cz) + 0.24f
        val c = cos(yaw); val s = sin(yaw)
        // 3-Tier Stepped Plinth Pedestal
        m.addTaperedBoxWorld(MatId.STONE_LIGHT, pal.plinthMat, cx, gy, cz, 2.75f, 2.75f, 2.52f, 2.52f, 0.68f, yaw, pal.plinthR, pal.plinthG, pal.plinthB)
        m.addTaperedBoxWorld(MatId.STONE_LIGHT, pal.trimMat, cx, gy + 0.68f, cz, 2.05f, 2.05f, 1.82f, 1.82f, 0.96f, yaw, pal.trimR, pal.trimG, pal.trimB)
        m.addTaperedBoxWorld(MatId.STONE_LIGHT, pal.wallMat, cx, gy + 1.64f, cz, 1.82f, 1.82f, 1.98f, 1.98f, 0.34f, yaw, pal.stoneR, pal.stoneG, pal.stoneB)

        // 4 Patinated Bronze Corner Lion-Paw / Scroll Brackets supporting the Obelisk Base
        val obBaseY = gy + 1.98f
        for (sx in -1..1 step 2) {
            for (sz in -1..1 step 2) {
                val bx = cx + (sx * 1.18f) * c - (sz * 1.18f) * s
                val bz = cz + (sx * 1.18f) * s + (sz * 1.18f) * c
                m.addEllipsoidWorld(
                    MatId.CANVAS_COLOR, CustomWorldMat.RALLY_BRONZE_RELIEF,
                    bx, obBaseY + 0.22f, bz, 0.34f, 0.24f, 0.34f, 3, 6, 0.78f, 0.66f, 0.40f
                )
            }
        }

        // Crisp Tapered 4-Sided Carved Obelisk Shaft (KONTOR_GUILD_STONE)
        val shaftH = height - 4.1f
        val botHalf = 1.12f; val topHalf = 0.68f
        m.addTaperedBoxWorld(
            MatId.STONE_LIGHT, CustomWorldMat.KONTOR_GUILD_STONE,
            cx, obBaseY + 0.28f, cz,
            botHalf, botHalf, topHalf, topHalf, shaftH,
            yaw, pal.stoneR * 1.03f, pal.stoneG * 1.02f, pal.stoneB * 0.99f
        )

        // 4-Face Vertical Bronze Relief Hieroglyphic Inscription Cartouches
        val cartY = obBaseY + 0.28f + shaftH * 0.48f
        val midHalf = (botHalf + topHalf) * 0.5f + 0.04f
        val cartH = shaftH * 0.36f
        for (fi in 0 until 4) {
            val fa = yaw + fi * (PI.toFloat() * 0.5f)
            val fx = cx + cos(fa) * midHalf
            val fz = cz + sin(fa) * midHalf
            m.addBoxWorld(
                MatId.CANVAS_COLOR, CustomWorldMat.RALLY_BRONZE_RELIEF,
                fx, cartY, fz, 0.06f, cartH, 0.32f, fa, 0.80f, 0.68f, 0.42f
            )
        }

        // Gilded Pyramidion Capstone (PALACE_GOLD) catching sunlight atop the Obelisk!
        val capBaseY = obBaseY + 0.28f + shaftH
        m.addTaperedBoxWorld(
            MatId.CANVAS_COLOR, CustomWorldMat.PALACE_GOLD,
            cx, capBaseY, cz,
            topHalf * 1.02f, topHalf * 1.02f, 0.04f, 0.04f, 1.95f,
            yaw, 0.94f, 0.80f, 0.38f, topTint = 1.08f, botTint = 0.88f
        )
        addHangingIvyDrape(m, cx + c * 1.55f, gy + 3.4f, cz + s * 1.55f, dropLen = 2.6f, spread = 0.9f, yaw = yaw, pal = pal, seed = seed + 17)
        m.addShadowQuad(cx, gy + 0.06f, cz, 3.8f, 3.8f)
    }

    private fun buildSunkenReflectingPool(
        m: WorldFossilRuinsBuilder.ArchMeshBuilder,
        cx: Float, cz: Float,
        halfW: Float, halfD: Float,
        yaw: Float,
        pal: RuinsPalette,
        seed: Int,
        compact: Boolean = false
    ) {
        val c = cos(yaw); val s = sin(yaw)
        fun wx(lx: Float, lz: Float) = cx + lx * c - lz * s
        fun wz(lx: Float, lz: Float) = cz + lx * s + lz * c
        val gy = WorldGeography.renderedTerrainY(cx, cz) + 0.24f

        // 1. Molded Double-Tier Marble/Stone Pool Coping Curbs
        val curbW = if (compact) 0.65f else 0.82f
        val curbH = if (compact) 0.44f else 0.54f
        m.addBoxWorld(MatId.STONE_LIGHT, pal.plinthMat, wx(0f, -halfD), gy + curbH * 0.45f, wz(0f, -halfD), halfW + curbW, curbH * 0.45f, curbW, yaw, pal.plinthR, pal.plinthG, pal.plinthB)
        m.addBoxWorld(MatId.STONE_LIGHT, pal.plinthMat, wx(0f, halfD), gy + curbH * 0.45f, wz(0f, halfD), halfW + curbW, curbH * 0.45f, curbW, yaw, pal.plinthR, pal.plinthG, pal.plinthB)
        m.addBoxWorld(MatId.STONE_LIGHT, pal.plinthMat, wx(-halfW, 0f), gy + curbH * 0.45f, wz(-halfW, 0f), curbW, curbH * 0.45f, halfD, yaw, pal.plinthR, pal.plinthG, pal.plinthB)
        m.addBoxWorld(MatId.STONE_LIGHT, pal.plinthMat, wx(halfW, 0f), gy + curbH * 0.45f, wz(halfW, 0f), curbW, curbH * 0.45f, halfD, yaw, pal.plinthR, pal.plinthG, pal.plinthB)
        // Bright beveled cap molding on top of coping
        m.addBoxWorld(MatId.STONE_LIGHT, pal.wallMat, wx(0f, -halfD), gy + curbH, wz(0f, -halfD), halfW + curbW * 1.12f, 0.14f, curbW * 1.12f, yaw, pal.stoneR, pal.stoneG, pal.stoneB)
        m.addBoxWorld(MatId.STONE_LIGHT, pal.wallMat, wx(0f, halfD), gy + curbH, wz(0f, halfD), halfW + curbW * 1.12f, 0.14f, curbW * 1.12f, yaw, pal.stoneR, pal.stoneG, pal.stoneB)
        m.addBoxWorld(MatId.STONE_LIGHT, pal.wallMat, wx(-halfW, 0f), gy + curbH, wz(-halfW, 0f), curbW * 1.12f, 0.14f, halfD, yaw, pal.stoneR, pal.stoneG, pal.stoneB)
        m.addBoxWorld(MatId.STONE_LIGHT, pal.wallMat, wx(halfW, 0f), gy + curbH, wz(halfW, 0f), curbW * 1.12f, 0.14f, halfD, yaw, pal.stoneR, pal.stoneG, pal.stoneB)

        // 2. 4 Corner Carved Stone Plinths Crowned with Patinated Verdigris Bronze Urns
        val urnScale = if (compact) 0.55f else 0.72f
        for (sx in -1..1 step 2) {
            for (sz in -1..1 step 2) {
                val px = wx(sx * halfW, sz * halfD); val pz = wz(sx * halfW, sz * halfD)
                m.addTaperedBoxWorld(MatId.STONE_LIGHT, pal.trimMat, px, gy, pz, 0.95f * urnScale + 0.3f, 0.95f * urnScale + 0.3f, 0.85f * urnScale + 0.25f, 0.85f * urnScale + 0.25f, 0.95f, yaw, pal.trimR, pal.trimG, pal.trimB)
                // Patinated bronze corner urn
                m.addCylinderWorld(MatId.CANVAS_COLOR, CustomWorldMat.HARBOR_VERDIGRIS_COPPER, px, gy + 0.95f, pz, px, gy + 0.95f + 0.65f * urnScale, pz, 0.32f * urnScale, 0.66f * urnScale, 9, 0.52f, 0.78f, 0.68f)
                m.addTorusRingWorld(MatId.CANVAS_COLOR, CustomWorldMat.RALLY_BRONZE_RELIEF, px, gy + 0.95f + 0.66f * urnScale, pz, 0.64f * urnScale, 0.08f * urnScale, 9, 4, 0.84f, 0.70f, 0.42f)
            }
        }

        // 3. Dark Sunken Inlaid Mosaic Basin Floor + Underwater Stone Step
        m.addBoxWorld(MatId.STONE_LIGHT, pal.mosaicMat, cx, gy + 0.14f, cz, halfW - curbW * 0.75f, 0.14f, halfD - curbW * 0.75f, yaw, 0.30f, 0.38f, 0.34f)
        if (!compact) {
            // Descending stone step on near edge + partially submerged fallen fluted column drum in corner!
            m.addBoxWorld(MatId.STONE_LIGHT, pal.trimMat, wx(0f, halfD - curbW - 0.55f), gy + 0.32f, wz(0f, halfD - curbW - 0.55f), halfW * 0.52f, 0.18f, 0.52f, yaw, pal.trimR * 0.72f, pal.trimG * 0.78f, pal.trimB * 0.72f)
            val subX = wx(halfW * 0.52f, -halfD * 0.42f); val subZ = wz(halfW * 0.52f, -halfD * 0.42f)
            m.addFlutedShaftWorld(
                MatId.STONE_LIGHT, pal.wallMat,
                subX - c * 1.6f, gy + 0.35f, subZ - s * 1.6f,
                subX + c * 1.6f, gy + 0.82f, subZ + s * 1.6f,
                0.76f, 0.74f, fluteCount = 8, fluteDepth = 0.08f, entasis = 0f,
                brokenTop = true, seed = seed + 5,
                r = pal.stoneR * 0.80f, g = pal.stoneG * 0.84f, b = pal.stoneB * 0.78f
            )
            // Floating emerald lily-pad moss tufts resting on water edge
            for (li in 0 until 4) {
                val lx = -halfW * 0.58f + hash01(seed, 20 + li) * halfW * 0.85f
                val lz = -halfD * 0.45f + hash01(seed, 30 + li) * halfD * 0.90f
                val lr = 0.55f + hash01(seed, 40 + li) * 0.42f
                m.addEllipsoidWorld(
                    MatId.TREE_LEAVES, CustomWorldMat.NONE,
                    wx(lx, lz), gy + curbH + 0.06f, wz(lx, lz),
                    lr, 0.10f, lr * 0.88f, 3, 6,
                    pal.mossR * 0.92f, pal.mossG * 1.15f, pal.mossB * 0.90f
                )
            }
        }

        // 4. Live Reflective Animated Rainwater Surface (5-float/vertex waterVerts!)
        val wY = gy + curbH + 0.02f
        val inW = halfW - curbW * 0.72f; val inD = halfD - curbW * 0.72f
        val x0 = wx(-inW, -inD); val z0 = wz(-inW, -inD)
        val x1 = wx(-inW, inD); val z1 = wz(-inW, inD)
        val x2 = wx(inW, inD); val z2 = wz(inW, inD)
        val x3 = wx(inW, -inD); val z3 = wz(inW, -inD)
        m.addWaterQuad(x0, z0, x1, z1, x2, z2, x3, z3, wY, depthNeg = -1.55f)
    }

    private fun addAncientRuinsTree(
        m: WorldFossilRuinsBuilder.ArchMeshBuilder,
        cx: Float, cz: Float,
        scale: Float,
        isCypress: Boolean,
        seed: Int
    ) {
        val gy = WorldGeography.renderedTerrainY(cx, cz) + 0.16f
        if (isCypress) {
            // Tall slender sculpted Mediterranean temple cypress with 5 tapered layered foliage spires
            val h = 12.2f * scale
            m.addCylinderWorld(MatId.TREE_BARK, CustomWorldMat.AMAZON_MOSSY_BARK, cx, gy, cz, cx, gy + h * 0.36f, cz, 0.44f * scale, 0.24f * scale, 7, 0.44f, 0.36f, 0.26f)
            for (tier in 0 until 5) {
                val t = tier / 4f
                val ty = gy + (2.4f + tier * 2.15f) * scale
                val tr = (1.72f - t * 1.12f) * scale
                val th = (2.35f - t * 0.45f) * scale
                val shade = 0.84f + t * 0.22f
                m.addEllipsoidWorld(
                    MatId.TREE_LEAVES, CustomWorldMat.NONE,
                    cx, ty, cz, tr, th, tr, 4, 7,
                    0.19f * shade, 0.41f * shade, 0.21f * shade
                )
            }
            m.addShadowQuad(cx, gy + 0.08f, cz, 2.5f * scale, 2.5f * scale)
        } else {
            // Gnarled ancient temple oak with flaring mossy buttress roots, forked limbs & lush canopy
            val h = 5.6f * scale
            val leanX = (hash01(seed, 1) - 0.5f) * 1.5f * scale
            val leanZ = (hash01(seed, 2) - 0.5f) * 1.5f * scale
            m.addCylinderWorld(
                MatId.TREE_BARK, CustomWorldMat.AMAZON_MOSSY_BARK,
                cx, gy, cz, cx + leanX, gy + h, cz + leanZ,
                0.76f * scale, 0.44f * scale, 8, 0.48f, 0.42f, 0.30f
            )
            // 4 flaring gnarled surface roots gripping the ancient ground
            for (ri in 0 until 4) {
                val ra = ri * (PI.toFloat() * 0.5f) + hash01(seed, 30 + ri) * 0.45f
                m.addCylinderWorld(
                    MatId.TREE_BARK, CustomWorldMat.AMAZON_MOSSY_BARK,
                    cx + cos(ra) * 0.35f * scale, gy + 1.35f * scale, cz + sin(ra) * 0.35f * scale,
                    cx + cos(ra) * 2.15f * scale, gy + 0.05f, cz + sin(ra) * 2.15f * scale,
                    0.34f * scale, 0.14f * scale, 6, 0.44f, 0.40f, 0.28f
                )
            }
            // 3 forked major boughs + 5 multi-lobe living foliage crowns
            val topX = cx + leanX; val topZ = cz + leanZ; val topY = gy + h
            for (ci in 0 until 5) {
                val ang = ci * (TWO_PI * 0.22f) + hash01(seed, 10 + ci) * 0.55f
                val dist = (if (ci == 0) 0f else 2.35f) * scale
                val bx = topX + cos(ang) * dist
                val bz = topZ + sin(ang) * dist
                val by = topY + (if (ci == 0) 2.0f else 0.9f) * scale
                if (ci > 0 && ci <= 3) {
                    m.addCylinderWorld(
                        MatId.TREE_BARK, CustomWorldMat.AMAZON_MOSSY_BARK,
                        topX, topY - 0.5f * scale, topZ, bx, by - 0.4f * scale, bz,
                        0.32f * scale, 0.18f * scale, 6, 0.46f, 0.40f, 0.28f
                    )
                }
                val cr = (if (ci == 0) 3.55f else 2.45f) * scale
                val gTint = 0.88f + hash01(seed, 20 + ci) * 0.22f
                val leafMat = if (ci % 2 == 1) CustomWorldMat.VINEYARD_GRAPE_FOLIAGE else CustomWorldMat.NONE
                m.addEllipsoidWorld(
                    MatId.TREE_LEAVES, leafMat,
                    bx, by, bz, cr, cr * 0.66f, cr, 4, 8,
                    0.26f * gTint, 0.49f * gTint, 0.20f * gTint
                )
            }
            m.addShadowQuad(cx + leanX * 0.5f, gy + 0.08f, cz + leanZ * 0.5f, 4.8f * scale, 4.8f * scale)
        }
    }
}
