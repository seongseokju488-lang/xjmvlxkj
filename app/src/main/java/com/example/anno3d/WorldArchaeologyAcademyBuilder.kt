package com.example.anno3d

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Ultra-Precision Anno 1800 Royal Archaeologist Academy & Excavation Training Institute
 * ("아노 고고학자 양성소") sited on the sunlit East Academic Terrace inside the Aurelia
 * Citadel Wall (`ARCHAEOLOGY_ACADEMY_X = 210, ARCHAEOLOGY_ACADEMY_Z = -44`).
 *
 * Distinct Victorian / Neoclassical Museum & Field-Expedition Academy architecture:
 *  - Warm Travertine & Cobblestone Courtyard with Inlaid Compass-Rose Medallion, Sandstone
 *    Parapet Walls with Obelisk Bollards & Wrought-Iron Railings, Twin Neoclassical Arched
 *    Gateways (North & South at z = ±16.5), and 4 Living Alpha-Cutout Courtyard Trees
 *  - 2.5-Story Golden-Sandstone & Terracotta Royal Archaeology Hall:
 *      * 6-Column Ionic Portico, Stepped Entrance Stairs, Sculpted Pediment & 3D Gilded
 *        Crossed Pickaxe-and-Ammonite Guild Emblem
 *      * Tall 6-Pane Museum Casement Windows (sky-reflective glass, never SMELTER_MOLTEN)
 *      * Central Octagonal Bronze-and-Glass Skylight Rotunda Dome (~17.2m tall) with
 *        Gilded Compass-Rose Finial Spire
 *  - East Open-Sided Timber Fossil & Relic Restoration Pavilion (cataloging tables, ammonite
 *    slabs, terracotta amphorae, rolled field maps, brass reading lamps)
 *  - SW Practical Excavation Training Pit ("야외 발굴 실습장") with sunken stratified dirt pit,
 *    string-grid stakes, half-uncovered practice dinosaur ribcage & broken classical column drum,
 *    A-frame tripod hoist, soil sifting sieve, and khaki expedition field tent
 *  - SE Surveying & Restoration Practice Yard with Brass Theodolite, Miniature Practice Stone
 *    Archway, Live-Water Specimen Washing Basin (`addWaterQuad`), 4-Wheeled Expedition Supply
 *    Wagon, and 10 Articulated Archaeologists & Trainees in pith helmets carrying pickaxes.
 */
data class WorldArchaeologyAcademyData(
    val matChunks: List<WorldMatChunk>,
    val shadowVerts: FloatArray,
    val waterVerts: FloatArray
)

enum class ArchaeologyActorRole {
    EXCAVATION_TRAINEE,
    RELIC_RESTORER,
    FIELD_SURVEYOR,
    EXPEDITION_SCHOLAR
}

data class ArchaeologyActor(
    val role: ArchaeologyActorRole,
    val homeLx: Float,
    val homeLz: Float,
    val faceYaw: Float,
    val phaseOffset: Float,
    val loopIndex: Int,
    val coatR: Float,
    val coatG: Float,
    val coatB: Float
)

data class ArchaeologyUnitMesh(
    val bodyVerts: FloatArray,
    val coatVerts: FloatArray,
    val propVerts: FloatArray
)

object WorldArchaeologyAcademyBuilder {

    private const val TWO_PI = (PI * 2.0).toFloat()

    fun buildArchaeologyAcademy(): WorldArchaeologyAcademyData {
        val m = ArsenalMeshBuilder(WorldGeography.ARCHAEOLOGY_ACADEMY_X, WorldGeography.ARCHAEOLOGY_ACADEMY_Z)
        buildCourtyardWallsGatesAndTrees(m)
        buildRoyalArchaeologyHallAndRotunda(m)
        WorldArchaeologyAcademyDetails.buildRestorationPavilion(m)
        WorldArchaeologyAcademyDetails.buildPracticeExcavationPitAndTent(m)
        WorldArchaeologyAcademyDetails.buildSurveyingYardBasinAndWagon(m)
        val built = m.build()
        return WorldArchaeologyAcademyData(built.matChunks, built.shadowVerts, built.waterVerts)
    }

    // =========================================================================
    // 1. TRAVERTINE COURTYARD, SANDSTONE OBELISK WALLS, ARCHED GATES & TREES
    // =========================================================================
    private fun buildCourtyardWallsGatesAndTrees(m: ArsenalMeshBuilder) {
        // Warm dressed sandstone & cobblestone academy courtyard
        m.addTerrainPavingQuad(
            MatId.STONE_LIGHT, -20.2f, -16.5f, 20.2f, 16.5f,
            yOffset = 0.048f, uvScale = 0.24f,
            r = 0.90f, g = 0.85f, b = 0.74f,
            custom = CustomWorldMat.MARKET_COBBLESTONE, subX = 8, subZ = 7
        )
        // Central North-South & Cross Ceremonial Travertine Promenades
        m.addTerrainPavingQuad(
            MatId.STONE_LIGHT, -2.7f, -16.4f, 2.7f, 16.4f,
            yOffset = 0.072f, uvScale = 0.28f,
            r = 0.96f, g = 0.92f, b = 0.83f,
            custom = CustomWorldMat.PALACE_LIMESTONE, subX = 2, subZ = 7
        )
        m.addTerrainPavingQuad(
            MatId.STONE_LIGHT, -16.2f, -0.4f, 16.8f, 2.6f,
            yOffset = 0.072f, uvScale = 0.28f,
            r = 0.96f, g = 0.92f, b = 0.83f,
            custom = CustomWorldMat.PALACE_LIMESTONE, subX = 7, subZ = 2
        )

        // Flush inlaid Archaeological Compass-Rose Medallion at courtyard crossroads (0.0, 1.1)
        val medY = m.gy(0.0f, 1.1f)
        m.addCylinder(MatId.STONE_LIGHT, 0.0f, medY + 0.06f, 1.1f, 2.35f, 2.30f, 0.036f, 16, 0.94f, 0.89f, 0.78f, CustomWorldMat.RALLY_PARADE_MOSAIC)
        m.addCylinder(MatId.CANVAS_COLOR, 0.0f, medY + 0.092f, 1.1f, 0.92f, 0.88f, 0.024f, 12, 0.20f, 0.44f, 0.46f, CustomWorldMat.NONE)
        m.addCylinder(MatId.CANVAS_COLOR, 0.0f, medY + 0.114f, 1.1f, 0.40f, 0.36f, 0.020f, 10, 0.94f, 0.78f, 0.28f, CustomWorldMat.PALACE_GOLD)

        // Sandstone Dwarf Parapet Wall + Wrought-Iron Railings + Miniature Obelisk Pier Caps
        fun addAcademyWallRun(x0: Float, z0: Float, x1: Float, z1: Float, bays: Int) {
            val horiz = kotlin.math.abs(x1 - x0) > kotlin.math.abs(z1 - z0)
            for (i in 0..bays) {
                val t = i.toFloat() / bays
                val cx = x0 + (x1 - x0) * t; val cz = z0 + (z1 - z0) * t
                val cy = m.gy(cx, cz)
                m.addBox(MatId.STONE_LIGHT, cx, cy - 0.18f, cz, 0.78f, 1.66f, 0.78f, 0.92f, 0.86f, 0.74f, 0.48f, CustomWorldMat.FORTRESS_ASHLAR)
                m.addBox(MatId.STONE_LIGHT, cx, cy + 1.48f, cz, 0.92f, 0.18f, 0.92f, 0.96f, 0.92f, 0.82f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
                if (i == 0 || i == bays) {
                    m.addWroughtIronLantern(cx, cy + 1.70f, cz, scale = 0.84f, warmTint = true)
                } else {
                    // Miniature sandstone obelisk finial capping every intermediate pier
                    m.addTaperedBox(MatId.STONE_LIGHT, cx, cy + 1.66f, cz, 0.40f, 0.40f, 0.18f, 0.18f, 0.62f, 0.92f, 0.86f, 0.72f, 0.6f, CustomWorldMat.PALACE_LIMESTONE)
                    m.addCone(MatId.CANVAS_COLOR, cx, cy + 2.28f, cz, 0.14f, 0.22f, 4, 0.94f, 0.78f, 0.28f, CustomWorldMat.PALACE_GOLD)
                }
                if (i < bays) {
                    val nx = x0 + (x1 - x0) * ((i + 1f) / bays); val nz = z0 + (z1 - z0) * ((i + 1f) / bays)
                    val mx = (cx + nx) * 0.5f; val mz = (cz + nz) * 0.5f
                    val my = m.gy(mx, mz)
                    val span = if (horiz) kotlin.math.abs(nx - cx) else kotlin.math.abs(nz - cz)
                    m.addBox(MatId.STONE_LIGHT, mx, my - 0.16f, mz, if (horiz) span else 0.42f, 0.84f, if (!horiz) span else 0.42f, 0.90f, 0.84f, 0.72f, 0.48f, CustomWorldMat.FORTRESS_ASHLAR)
                    m.addBox(MatId.STONE_LIGHT, mx, my + 0.68f, mz, if (horiz) span else 0.52f, 0.14f, if (!horiz) span else 0.52f, 0.96f, 0.91f, 0.82f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
                    m.addBeam(MatId.CANVAS_COLOR, cx, my + 1.54f, cz, nx, my + 1.54f, nz, 0.028f, 0.028f, 4, 0.24f, 0.28f, 0.26f, CustomWorldMat.SMELTER_IRON)
                    m.addBeam(MatId.CANVAS_COLOR, cx, my + 0.96f, cz, nx, my + 0.96f, nz, 0.024f, 0.024f, 4, 0.24f, 0.28f, 0.26f, CustomWorldMat.SMELTER_IRON)
                    for (pk in 1..5) {
                        val pt = pk / 6f
                        val pxp = cx + (nx - cx) * pt; val pzp = cz + (nz - cz) * pt
                        val pyp = m.gy(pxp, pzp)
                        m.addCylinder(MatId.CANVAS_COLOR, pxp, pyp + 0.82f, pzp, 0.018f, 0.018f, 0.74f, 4, 0.24f, 0.28f, 0.26f, CustomWorldMat.SMELTER_IRON, capTop = false)
                        m.addCone(MatId.CANVAS_COLOR, pxp, pyp + 1.56f, pzp, 0.036f, 0.12f, 4, 0.94f, 0.78f, 0.28f, CustomWorldMat.PALACE_GOLD)
                    }
                }
            }
        }

        addAcademyWallRun(-20.2f, -16.5f, -20.2f, 16.5f, 5)
        addAcademyWallRun(20.2f, -16.5f, 20.2f, 16.5f, 5)
        addAcademyWallRun(-20.2f, -16.5f, -3.7f, -16.5f, 3)
        addAcademyWallRun(3.7f, -16.5f, 20.2f, -16.5f, 3)
        addAcademyWallRun(-20.2f, 16.5f, -3.7f, 16.5f, 3)
        addAcademyWallRun(3.7f, 16.5f, 20.2f, 16.5f, 3)

        // Twin Neoclassical Sandstone & Bronze Expedition Gateways (North z = -16.5, South z = +16.5)
        fun addAcademyGate(zPos: Float, outwardSign: Float) {
            val gyG = m.gy(0f, zPos)
            for (sx in floatArrayOf(-3.75f, 3.75f)) {
                m.addBox(MatId.STONE_LIGHT, sx, gyG - 0.18f, zPos, 1.38f, 0.98f, 1.38f, 0.88f, 0.82f, 0.70f, 0.48f, CustomWorldMat.FORTRESS_ASHLAR)
                m.addBox(MatId.STONE_LIGHT, sx, gyG + 0.80f, zPos, 1.16f, 2.85f, 1.16f, 0.94f, 0.88f, 0.76f, 0.46f, CustomWorldMat.PALACE_LIMESTONE)
                m.addBox(MatId.STONE_LIGHT, sx, gyG + 3.65f, zPos, 1.42f, 0.30f, 1.42f, 0.97f, 0.93f, 0.84f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
                // Twin Carved Sandstone Obelisks crowning the gateway piers!
                m.addTaperedBox(MatId.STONE_LIGHT, sx, gyG + 3.95f, zPos, 0.82f, 0.82f, 0.32f, 0.32f, 1.35f, 0.92f, 0.86f, 0.72f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
                m.addCone(MatId.CANVAS_COLOR, sx, gyG + 5.30f, zPos, 0.24f, 0.42f, 4, 0.95f, 0.79f, 0.28f, CustomWorldMat.PALACE_GOLD)
                // Deep Teal & Gold Royal Archaeology Academy Banner
                val bz = zPos + outwardSign * 0.64f
                m.addBox(MatId.CANVAS_COLOR, sx, gyG + 1.55f, bz, 0.68f, 1.52f, 0.05f, 0.16f, 0.42f, 0.46f, 0.8f, CustomWorldMat.NONE)
                m.addBox(MatId.CANVAS_COLOR, sx, gyG + 2.98f, bz + outwardSign * 0.02f, 0.76f, 0.10f, 0.06f, 0.96f, 0.80f, 0.28f, 0.8f, CustomWorldMat.PALACE_GOLD)
                m.addDisk(MatId.CANVAS_COLOR, sx, gyG + 2.34f, bz + outwardSign * 0.04f, 0.20f, 10, 0f, 0f, outwardSign, 0.96f, 0.80f, 0.28f, CustomWorldMat.PALACE_GOLD)
            }
            // Curved Forged-Bronze Arch Overthrow spanning the 7.5m gateway + Gilded Ammonite Crest
            val archSegs = 12
            val halfSpan = 3.45f
            for (i in 0 until archSegs) {
                val t0 = i.toFloat() / archSegs; val t1 = (i + 1f) / archSegs
                val a0 = PI.toFloat() * (1f - t0); val a1 = PI.toFloat() * (1f - t1)
                val x0a = cos(a0) * halfSpan; val y0a = gyG + 3.82f + sin(a0) * 1.55f
                val x1a = cos(a1) * halfSpan; val y1a = gyG + 3.82f + sin(a1) * 1.55f
                m.addBeam(MatId.CANVAS_COLOR, x0a, y0a, zPos, x1a, y1a, zPos, 0.068f, 0.068f, 6, 0.26f, 0.34f, 0.30f, CustomWorldMat.SMELTER_IRON)
                m.addBeam(MatId.CANVAS_COLOR, x0a, y0a + 0.36f, zPos, x1a, y1a + 0.36f, zPos, 0.046f, 0.046f, 5, 0.26f, 0.34f, 0.30f, CustomWorldMat.SMELTER_IRON)
                if (i % 2 == 1) {
                    m.addBeam(MatId.CANVAS_COLOR, x0a, y0a, zPos, x0a, y0a + 0.36f, zPos, 0.026f, 0.026f, 4, 0.95f, 0.79f, 0.28f, CustomWorldMat.PALACE_GOLD)
                }
            }
            m.addDisk(MatId.CANVAS_COLOR, 0f, gyG + 5.88f, zPos + outwardSign * 0.03f, 0.48f, 12, 0f, 0f, outwardSign, 0.95f, 0.79f, 0.28f, CustomWorldMat.PALACE_GOLD)
            m.addDisk(MatId.CANVAS_COLOR, 0f, gyG + 5.88f, zPos - outwardSign * 0.03f, 0.48f, 12, 0f, 0f, -outwardSign, 0.95f, 0.79f, 0.28f, CustomWorldMat.PALACE_GOLD)
            m.addWroughtIronLantern(0f, gyG + 4.18f, zPos, scale = 0.90f, warmTint = true)
        }
        addAcademyGate(-16.5f, -1f)
        addAcademyGate(16.5f, 1f)

        // 4 Living Alpha-Cutout Courtyard Trees framing the corners
        m.addLivingOakTree(-17.8f, -13.8f, scale = 0.94f, seed = 41)
        m.addLivingYewTree(18.0f, -13.8f, height = 6.4f, seed = 47)
        m.addLivingYewTree(-17.8f, 14.0f, height = 6.0f, seed = 53)
        m.addLivingOakTree(17.9f, 14.0f, scale = 0.92f, seed = 59)
    }

    // =========================================================================
    // 2. ROYAL ARCHAEOLOGY HALL, 6-COLUMN PORTICO & GLASS-BRONZE SKYLIGHT DOME
    // =========================================================================
    private fun buildRoyalArchaeologyHallAndRotunda(m: ArsenalMeshBuilder) {
        val x0 = -14.4f; val x1 = 4.4f
        val z0 = -13.0f; val z1 = -2.6f
        val cx = (x0 + x1) * 0.5f // -5.0f
        val cz = (z0 + z1) * 0.5f // -7.8f
        val w = x1 - x0           // 18.8f
        val d = z1 - z0           // 10.4f
        val y0 = m.gy(cx, cz)

        m.addShadowQuad(cx + 0.5f, cz + 0.8f, w * 0.58f, d * 0.64f, 0.54f)

        // Stepped Travertine Stylobate Podium
        m.addBox(MatId.STONE_LIGHT, cx, y0 - 0.22f, cz, w + 0.90f, 0.95f, d + 0.90f, 0.88f, 0.82f, 0.70f, 0.48f, CustomWorldMat.FORTRESS_ASHLAR)
        m.addBox(MatId.STONE_LIGHT, cx, y0 + 0.73f, cz, w + 0.35f, 0.45f, d + 0.35f, 0.95f, 0.90f, 0.79f, 0.46f, CustomWorldMat.PALACE_LIMESTONE)

        // Ground & Second Story Golden-Ochre Sandstone Museum Hall (y0+1.18 .. y0+8.25)
        val bodyBase = y0 + 1.18f
        val corniceY = y0 + 8.25f
        m.addBox(MatId.STONE_LIGHT, cx, bodyBase, cz, w, 3.65f, d, 0.94f, 0.87f, 0.72f, 0.44f, CustomWorldMat.PALACE_LIMESTONE)
        // Carved Sandstone Belt Course
        m.addBox(MatId.STONE_LIGHT, cx, bodyBase + 3.55f, cz, w + 0.46f, 0.28f, d + 0.46f, 0.97f, 0.93f, 0.84f, 0.50f, CustomWorldMat.PALACE_LIMESTONE)
        // Upper Floor Warm Terracotta-Ochre Masonry + Sandstone Corner Pilasters
        m.addBox(MatId.WALL_WARM, cx, bodyBase + 3.83f, cz, w - 0.16f, 3.24f, d - 0.16f, 0.88f, 0.66f, 0.46f, 0.46f, CustomWorldMat.PALACE_LIMESTONE)
        // Corner Sandstone Quoins
        for (qx in floatArrayOf(x0 + 0.12f, x1 - 0.12f)) {
            for (qz in floatArrayOf(z0 + 0.12f, z1 - 0.12f)) {
                m.addBox(MatId.STONE_LIGHT, qx, bodyBase, qz, 0.88f, 7.12f, 0.88f, 0.96f, 0.91f, 0.80f, 0.50f, CustomWorldMat.PALACE_LIMESTONE)
            }
        }
        // Grand Classical Entablature Cornice & Roof Parapet
        m.addBox(MatId.STONE_LIGHT, cx, corniceY, cz, w + 0.86f, 0.48f, d + 0.86f, 0.97f, 0.93f, 0.84f, 0.52f, CustomWorldMat.PALACE_LIMESTONE)
        // Hipped Patinated Verdigris-Copper & Slate Museum Roof
        m.addTaperedBox(
            MatId.ROOF_COPPER, cx, corniceY + 0.48f, cz,
            w + 0.25f, d + 0.25f, w * 0.64f, d * 0.52f, 2.55f,
            0.34f, 0.62f, 0.56f, 0.44f, CustomWorldMat.NONE
        )
        m.addBox(MatId.CANVAS_COLOR, cx, corniceY + 3.03f, cz, w * 0.66f, 0.18f, 0.26f, 0.95f, 0.79f, 0.28f, 0.8f, CustomWorldMat.PALACE_GOLD)

        // Grand South 6-Column Ionic Portico + Stepped Entrance Stairs + Triangular Pediment!
        val porticoZ = z1 + 2.35f // -0.25f
        val porticoW = 10.6f
        // Wide ceremonial entry steps leading into the museum portico
        for (st in 0 until 3) {
            val stY = y0 + st * 0.38f
            m.addBox(MatId.STONE_LIGHT, cx, stY, z1 + 1.55f + (2 - st) * 0.42f, porticoW + 0.9f - st * 0.25f, 0.38f, 3.1f + (2 - st) * 0.42f, 0.94f, 0.90f, 0.81f, 0.46f, CustomWorldMat.PALACE_LIMESTONE)
        }
        val colXs = floatArrayOf(cx - 4.5f, cx - 2.7f, cx - 0.9f, cx + 0.9f, cx + 2.7f, cx + 4.5f)
        for (px in colXs) {
            m.addBox(MatId.STONE_LIGHT, px, bodyBase, porticoZ, 0.68f, 0.52f, 0.68f, 0.95f, 0.91f, 0.82f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
            m.addCylinder(MatId.STONE_LIGHT, px, bodyBase + 0.52f, porticoZ, 0.27f, 0.23f, 5.95f, 10, 0.97f, 0.94f, 0.86f, CustomWorldMat.PALACE_LIMESTONE)
            m.addBox(MatId.STONE_LIGHT, px, bodyBase + 6.45f, porticoZ, 0.72f, 0.30f, 0.72f, 0.98f, 0.95f, 0.88f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
        }
        // Portico Architrave & Sculpted Triangular Pediment Roof
        val pedY = bodyBase + 6.75f
        m.addBox(MatId.STONE_LIGHT, cx, pedY, z1 + 1.25f, porticoW + 0.55f, 0.55f, 2.85f, 0.97f, 0.93f, 0.84f, 0.50f, CustomWorldMat.PALACE_LIMESTONE)
        // Triangular Gable Pediment facing South (stepped travertine tympanum + copper slope eaves)
        val pedH = 2.65f
        val pedLayers = 6
        for (li in 0 until pedLayers) {
            val frac = li.toFloat() / pedLayers
            val lw = (porticoW + 0.2f) * (1f - frac * 0.88f)
            val ly = pedY + 0.55f + frac * pedH
            m.addBox(MatId.STONE_LIGHT, cx, ly, z1 + 1.25f, lw, pedH / pedLayers + 0.04f, 2.65f, 0.95f, 0.91f, 0.82f, 0.52f, CustomWorldMat.PALACE_LIMESTONE)
        }
        // Iconic 3D Gilded Crossed Pickaxe & Ammonite Guild Emblem on the Portico Pediment!
        val emY = pedY + 1.48f
        val emZ = porticoZ + 0.42f
        m.addDisk(MatId.CANVAS_COLOR, cx, emY, emZ, 0.76f, 14, 0f, 0f, 1f, 0.16f, 0.42f, 0.46f, CustomWorldMat.NONE)
        m.addDisk(MatId.CANVAS_COLOR, cx, emY, emZ + 0.04f, 0.62f, 14, 0f, 0f, 1f, 0.96f, 0.80f, 0.28f, CustomWorldMat.PALACE_GOLD)
        // Crossed gilded pickaxe handles & steel curved heads
        m.addBeam(MatId.CANVAS_COLOR, cx - 0.68f, emY - 0.62f, emZ + 0.09f, cx + 0.68f, emY + 0.62f, emZ + 0.09f, 0.055f, 0.055f, 5, 0.52f, 0.34f, 0.18f)
        m.addBeam(MatId.CANVAS_COLOR, cx + 0.68f, emY - 0.62f, emZ + 0.09f, cx - 0.68f, emY + 0.62f, emZ + 0.09f, 0.055f, 0.055f, 5, 0.52f, 0.34f, 0.18f)
        m.addBeam(MatId.CANVAS_COLOR, cx + 0.32f, emY + 0.74f, emZ + 0.12f, cx + 0.82f, emY + 0.24f, emZ + 0.12f, 0.07f, 0.04f, 5, 0.95f, 0.80f, 0.28f, CustomWorldMat.PALACE_GOLD)
        m.addBeam(MatId.CANVAS_COLOR, cx - 0.32f, emY + 0.74f, emZ + 0.12f, cx - 0.82f, emY + 0.24f, emZ + 0.12f, 0.07f, 0.04f, 5, 0.95f, 0.80f, 0.28f, CustomWorldMat.PALACE_GOLD)

        // Grand Mahogany Museum Double Entrance Doors & Flanking Tall Sky-Reflective Casement Windows
        m.addBox(MatId.TIMBER_DARK, cx, bodyBase, z1 + 0.06f, 2.65f, 3.05f, 0.16f, 0.38f, 0.23f, 0.14f, 0.7f)
        m.addBox(MatId.CANVAS_COLOR, cx, bodyBase + 1.50f, z1 + 0.16f, 0.12f, 0.28f, 0.10f, 0.95f, 0.79f, 0.28f, 0.8f, CustomWorldMat.PALACE_GOLD)
        for (wx in floatArrayOf(cx - 7.4f, cx - 5.6f, cx + 5.6f, cx + 7.4f)) {
            m.addCasementWindowZ(wx, bodyBase + 1.85f, z1, 1.25f, 2.05f, facingSouth = true, withShutters = false)
            m.addCasementWindowZ(wx, bodyBase + 5.45f, z1, 1.25f, 1.95f, facingSouth = true, withShutters = true)
            m.addCasementWindowZ(wx, bodyBase + 1.85f, z0, 1.25f, 2.05f, facingSouth = false, withShutters = false)
            m.addCasementWindowZ(wx, bodyBase + 5.45f, z0, 1.25f, 1.95f, facingSouth = false, withShutters = true)
        }
        // West & East Side Museum Windows
        for (wz in floatArrayOf(cz - 2.6f, cz + 2.6f)) {
            m.addCasementWindowX(x0, bodyBase + 1.85f, wz, 1.35f, 2.05f, facingEast = false)
            m.addCasementWindowX(x0, bodyBase + 5.45f, wz, 1.35f, 1.95f, facingEast = false)
            m.addCasementWindowX(x1, bodyBase + 5.45f, wz, 1.35f, 1.95f, facingEast = true)
        }

        // ICONIC CENTRAL OCTAGONAL BRONZE-AND-GLASS MUSEUM SKYLIGHT ROTUNDA DOME (~17.2m total!)
        val drumBaseY = corniceY + 2.75f
        // Sandstone & Bronze 8-Sided Drum with Clear Glass Clerestory Panels
        m.addCylinder(MatId.STONE_LIGHT, cx, drumBaseY, cz, 3.15f, 3.05f, 1.85f, 8, 0.96f, 0.92f, 0.82f, CustomWorldMat.PALACE_LIMESTONE)
        m.addCylinder(MatId.CANVAS_COLOR, cx, drumBaseY + 1.80f, cz, 2.92f, 2.92f, 1.45f, 8, 0.42f, 0.64f, 0.78f, CustomWorldMat.NONE)
        // 8 Bronze Vertical Mullion Ribs around the Rotunda Clerestory
        for (ri in 0 until 8) {
            val a = ri * (TWO_PI / 8f)
            val rx = cx + cos(a) * 2.96f; val rz = cz + sin(a) * 2.96f
            m.addCylinder(MatId.CANVAS_COLOR, rx, drumBaseY + 1.75f, rz, 0.10f, 0.09f, 1.58f, 5, 0.30f, 0.42f, 0.36f, CustomWorldMat.SMELTER_IRON)
        }
        // Patinated Verdigris-Copper Ribbed Museum Dome + Lantern Cupola + Gilded Compass Spire!
        val domeBaseY = drumBaseY + 3.25f
        m.addCylinder(MatId.STONE_LIGHT, cx, domeBaseY - 0.12f, cz, 3.28f, 3.16f, 0.30f, 8, 0.97f, 0.93f, 0.84f, CustomWorldMat.PALACE_LIMESTONE)
        m.addSphere(MatId.ROOF_COPPER, cx, domeBaseY + 0.10f, cz, 2.98f, 2.55f, 2.98f, 6, 12, 0.32f, 0.62f, 0.54f, CustomWorldMat.NONE)
        // 8 Gilded Dome Meridian Ribs
        for (ri in 0 until 8) {
            val a = ri * (TWO_PI / 8f)
            val p0x = cx + cos(a) * 2.95f; val p0z = cz + sin(a) * 2.95f
            val p1x = cx + cos(a) * 1.95f; val p1z = cz + sin(a) * 1.95f
            val p2x = cx + cos(a) * 0.65f; val p2z = cz + sin(a) * 0.65f
            m.addBeam(MatId.CANVAS_COLOR, p0x, domeBaseY + 0.25f, p0z, p1x, domeBaseY + 1.85f, p1z, 0.055f, 0.050f, 4, 0.95f, 0.79f, 0.28f, CustomWorldMat.PALACE_GOLD)
            m.addBeam(MatId.CANVAS_COLOR, p1x, domeBaseY + 1.85f, p1z, p2x, domeBaseY + 2.58f, p2z, 0.050f, 0.042f, 4, 0.95f, 0.79f, 0.28f, CustomWorldMat.PALACE_GOLD)
        }
        // Lantern Cupola + Tall Gilded Spire Finial
        val cupY = domeBaseY + 2.50f
        m.addCylinder(MatId.STONE_LIGHT, cx, cupY, cz, 0.78f, 0.72f, 0.95f, 8, 0.97f, 0.93f, 0.84f, CustomWorldMat.PALACE_LIMESTONE)
        m.addCone(MatId.CANVAS_COLOR, cx, cupY + 0.95f, cz, 0.84f, 1.55f, 8, 0.95f, 0.79f, 0.28f, CustomWorldMat.PALACE_GOLD)
        m.addSphere(MatId.CANVAS_COLOR, cx, cupY + 2.58f, cz, 0.20f, 0.20f, 0.20f, 4, 8, 0.98f, 0.84f, 0.32f, CustomWorldMat.PALACE_GOLD)
    }

    // =========================================================================
    // 3. ARTICULATED 1.72m ARCHAEOLOGIST UNIT MESH & 10 ANIMATED SCHOLARS
    // =========================================================================
    private class ArchPartBuf {
        private var verts = FloatArray(4096)
        private var size = 0
        private fun lin(c: Float): Float = (c.coerceIn(0f, 1f)).let { it * it }
        private fun ensure(addFloats: Int) {
            if (size + addFloats > verts.size) {
                var next = verts.size * 2
                while (next < size + addFloats) next *= 2
                verts = verts.copyOf(next)
            }
        }
        fun tri(x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float, x2: Float, y2: Float, z2: Float, bone: Int, r: Float, g: Float, b: Float) {
            val ux = x1 - x0; val uy = y1 - y0; val uz = z1 - z0
            val vx = x2 - x0; val vy = y2 - y0; val vz = z2 - z0
            var nx = uy * vz - uz * vy; var ny = uz * vx - ux * vz; var nz = ux * vy - uy * vx
            val len = sqrt(nx * nx + ny * ny + nz * nz)
            if (len < 1e-6f) return
            nx /= len; ny /= len; nz /= len
            val lr = lin(r); val lg = lin(g); val lb = lin(b); val bv = 0.5f + bone * 10f
            ensure(33)
            var o = size
            verts[o] = x0; verts[o + 1] = y0; verts[o + 2] = z0; verts[o + 3] = nx; verts[o + 4] = ny; verts[o + 5] = nz; verts[o + 6] = 0.5f; verts[o + 7] = bv; verts[o + 8] = lr; verts[o + 9] = lg; verts[o + 10] = lb; o += 11
            verts[o] = x1; verts[o + 1] = y1; verts[o + 2] = z1; verts[o + 3] = nx; verts[o + 4] = ny; verts[o + 5] = nz; verts[o + 6] = 0.5f; verts[o + 7] = bv; verts[o + 8] = lr; verts[o + 9] = lg; verts[o + 10] = lb; o += 11
            verts[o] = x2; verts[o + 1] = y2; verts[o + 2] = z2; verts[o + 3] = nx; verts[o + 4] = ny; verts[o + 5] = nz; verts[o + 6] = 0.5f; verts[o + 7] = bv; verts[o + 8] = lr; verts[o + 9] = lg; verts[o + 10] = lb
            size = o + 11
        }
        fun quad(x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float, x2: Float, y2: Float, z2: Float, x3: Float, y3: Float, z3: Float, bone: Int, r: Float, g: Float, b: Float) {
            tri(x0, y0, z0, x1, y1, z1, x2, y2, z2, bone, r, g, b)
            tri(x0, y0, z0, x2, y2, z2, x3, y3, z3, bone, r, g, b)
        }
        fun box(x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float, bone: Int, r: Float, g: Float, b: Float) {
            quad(x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, bone, r, g, b)
            quad(x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, bone, r * 0.72f, g * 0.72f, b * 0.72f)
            quad(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, bone, r * 0.96f, g * 0.96f, b * 0.96f)
            quad(x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, bone, r * 0.88f, g * 0.88f, b * 0.88f)
            quad(x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, bone, r * 0.92f, g * 0.92f, b * 0.92f)
            quad(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, bone, r * 0.86f, g * 0.86f, b * 0.86f)
        }
        fun loft(rings: Array<FloatArray>, segs: Int, bone: Int, r: Float, g: Float, b: Float) {
            for (k in 0 until rings.size - 1) {
                val r0 = rings[k]; val r1 = rings[k + 1]
                for (i in 0 until segs) {
                    val a0 = TWO_PI * i / segs; val a1 = TWO_PI * (i + 1) / segs
                    val c0 = cos(a0); val s0 = sin(a0); val c1 = cos(a1); val s1 = sin(a1)
                    val sh = 0.88f + 0.12f * (c0 * 0.5f + 0.5f)
                    quad(
                        r0[0] + c0 * r0[3], r0[1], r0[2] + s0 * r0[4],
                        r0[0] + c1 * r0[3], r0[1], r0[2] + s1 * r0[4],
                        r1[0] + c1 * r1[3], r1[1], r1[2] + s1 * r1[4],
                        r1[0] + c0 * r1[3], r1[1], r1[2] + s0 * r1[4],
                        bone, r * sh, g * sh, b * sh
                    )
                }
            }
        }
        fun sphere(cx: Float, cy: Float, cz: Float, rx: Float, ry: Float, rz: Float, stacks: Int, slices: Int, bone: Int, r: Float, g: Float, b: Float) {
            for (st in 0 until stacks) {
                val p0 = -PI.toFloat() * 0.5f + PI.toFloat() * st / stacks
                val p1 = -PI.toFloat() * 0.5f + PI.toFloat() * (st + 1) / stacks
                val cp0 = cos(p0); val sp0 = sin(p0); val cp1 = cos(p1); val sp1 = sin(p1)
                val sh = 0.86f + 0.14f * (sp0 * 0.5f + 0.5f)
                for (sl in 0 until slices) {
                    val t0 = TWO_PI * sl / slices; val t1 = TWO_PI * (sl + 1) / slices
                    val ct0 = cos(t0); val st0 = sin(t0); val ct1 = cos(t1); val st1 = sin(t1)
                    quad(
                        cx + rx * cp0 * ct0, cy + ry * sp0, cz + rz * cp0 * st0,
                        cx + rx * cp0 * ct1, cy + ry * sp0, cz + rz * cp0 * st1,
                        cx + rx * cp1 * ct1, cy + ry * sp1, cz + rz * cp1 * st1,
                        cx + rx * cp1 * ct0, cy + ry * sp1, cz + rz * cp1 * st0,
                        bone, r * sh, g * sh, b * sh
                    )
                }
            }
        }
        fun toArray(): FloatArray = verts.copyOf(size)
    }

    fun buildArchaeologistUnitMesh(): ArchaeologyUnitMesh {
        val body = ArchPartBuf()
        val coat = ArchPartBuf()
        val prop = ArchPartBuf()

        val skinR = 0.90f; val skinG = 0.72f; val skinB = 0.58f
        val bootR = 0.32f; val bootG = 0.21f; val bootB = 0.12f
        val trouserR = 0.56f; val trouserG = 0.49f; val trouserB = 0.36f

        // Legs (Bone 0 — strictly y <= 0.88f and |x| >= 0.02f to prevent walking stretch!)
        for (side in floatArrayOf(1f, -1f)) {
            val lx = side * 0.114f
            body.sphere(lx, 0.046f, 0.045f, 0.058f, 0.046f, 0.112f, 4, 7, 0, bootR, bootG, bootB)
            body.loft(arrayOf(floatArrayOf(lx, 0.05f, 0f, 0.056f, 0.060f), floatArrayOf(lx, 0.38f, -0.004f, 0.066f, 0.070f)), 8, 0, bootR * 1.06f, bootG * 1.06f, bootB * 1.06f)
            body.loft(arrayOf(floatArrayOf(lx, 0.37f, -0.004f, 0.072f, 0.078f), floatArrayOf(lx, 0.60f, 0.006f, 0.078f, 0.084f), floatArrayOf(lx, 0.86f, 0f, 0.080f, 0.088f)), 9, 0, trouserR, trouserG, trouserB)
        }

        // Victorian Field Expedition Safari Jacket (coat buffer, Bone 1) + Leather Belt & Satchel Strap
        coat.loft(arrayOf(floatArrayOf(0f, 0.74f, 0f, 0.205f, 0.148f), floatArrayOf(0f, 1.04f, 0.006f, 0.190f, 0.138f), floatArrayOf(0f, 1.28f, 0.012f, 0.222f, 0.150f), floatArrayOf(0f, 1.44f, 0.008f, 0.232f, 0.140f), floatArrayOf(0f, 1.48f, 0f, 0.144f, 0.108f)), 12, 1, 0.94f, 0.92f, 0.86f)
        body.box(-0.20f, 0.94f, -0.145f, 0.20f, 1.03f, 0.155f, 1, 0.34f, 0.21f, 0.12f) // leather expedition belt
        body.box(0.14f, 0.78f, -0.10f, 0.26f, 1.02f, 0.10f, 1, 0.44f, 0.28f, 0.15f)     // leather field satchel on hip
        body.loft(arrayOf(floatArrayOf(0f, 1.45f, 0.006f, 0.056f, 0.058f), floatArrayOf(0f, 1.53f, 0.008f, 0.054f, 0.056f)), 8, 1, skinR * 0.95f, skinG * 0.94f, skinB * 0.93f)
        body.sphere(0f, 1.62f, 0.012f, 0.096f, 0.112f, 0.104f, 6, 10, 1, skinR, skinG, skinB)
        // Iconic Explorer Khaki Pith Helmet (Bone 1)
        body.loft(
            arrayOf(
                floatArrayOf(0f, 1.66f, 0.006f, 0.185f, 0.195f),
                floatArrayOf(0f, 1.70f, 0.004f, 0.132f, 0.140f),
                floatArrayOf(0f, 1.81f, 0.002f, 0.088f, 0.094f),
                floatArrayOf(0f, 1.84f, 0.002f, 0.025f, 0.025f)
            ),
            12, 1, 0.84f, 0.76f, 0.56f
        )

        // Arms (Left = Bone 2, Right = Bone 3)
        for (idx in 0 until 2) {
            val isLeft = (idx == 0); val bone = if (isLeft) 2 else 3
            val ax = if (isLeft) 0.228f else -0.228f
            coat.sphere(ax, 1.37f, 0.004f, 0.068f, 0.068f, 0.068f, 4, 7, bone, 0.94f, 0.92f, 0.86f)
            coat.loft(arrayOf(floatArrayOf(ax, 1.36f, 0.004f, 0.060f, 0.062f), floatArrayOf(ax * 1.05f, 1.18f, 0.016f, 0.054f, 0.056f)), 8, bone, 0.92f, 0.90f, 0.84f)
            body.loft(arrayOf(floatArrayOf(ax * 1.05f, 1.18f, 0.016f, 0.048f, 0.050f), floatArrayOf(ax * 1.09f, 0.96f, 0.042f, 0.044f, 0.046f)), 7, bone, skinR, skinG, skinB)
            body.sphere(ax * 1.10f, 0.90f, 0.054f, 0.040f, 0.054f, 0.046f, 4, 6, bone, skinR, skinG, skinB)
        }

        // Right-hand Archaeological Pickaxe (Bone 3) + Left-hand Leather Field Notebook (Bone 2)
        prop.box(-0.27f, 0.86f, 0.03f, -0.22f, 1.44f, 0.08f, 3, 0.56f, 0.38f, 0.20f)
        prop.box(-0.28f, 1.38f, -0.18f, -0.21f, 1.45f, 0.28f, 3, 0.42f, 0.46f, 0.52f)
        prop.box(0.20f, 0.86f, 0.06f, 0.31f, 1.06f, 0.14f, 2, 0.68f, 0.52f, 0.30f)

        return ArchaeologyUnitMesh(body.toArray(), coat.toArray(), prop.toArray())
    }

    fun buildArchaeologyActors(): List<ArchaeologyActor> {
        fun yawTo(x0: Float, z0: Float, x1: Float, z1: Float) = atan2(x1 - x0, z1 - z0)
        return listOf(
            // 3 Excavation Trainees working around the SW Practical Dig Pit
            ArchaeologyActor(ArchaeologyActorRole.EXCAVATION_TRAINEE, -10.8f, 4.2f, yawTo(-10.8f, 4.2f, -9.6f, 8.0f), 0.3f, -1, 0.78f, 0.68f, 0.48f),
            ArchaeologyActor(ArchaeologyActorRole.EXCAVATION_TRAINEE, -5.0f, 7.8f, yawTo(-5.0f, 7.8f, -9.6f, 8.0f), 1.5f, -1, 0.62f, 0.56f, 0.38f),
            ArchaeologyActor(ArchaeologyActorRole.EXCAVATION_TRAINEE, -9.5f, 12.2f, yawTo(-9.5f, 12.2f, -9.6f, 8.0f), 2.7f, -1, 0.72f, 0.54f, 0.34f),
            // 2 Relic Restorers & Curators at the East Restoration Pavilion & Specimen Washing Basin
            ArchaeologyActor(ArchaeologyActorRole.RELIC_RESTORER, 11.4f, -3.4f, yawTo(11.4f, -3.4f, 11.4f, -7.0f), 0.8f, -1, 0.20f, 0.46f, 0.48f),
            ArchaeologyActor(ArchaeologyActorRole.RELIC_RESTORER, 7.8f, 5.2f, yawTo(7.8f, 5.2f, 9.8f, 6.4f), 2.1f, -1, 0.28f, 0.42f, 0.54f),
            // 2 Field Surveyors operating the Brass Theodolite & Measuring the Practice Archway
            ArchaeologyActor(ArchaeologyActorRole.FIELD_SURVEYOR, 6.8f, 10.6f, yawTo(6.8f, 10.6f, 12.4f, 10.6f), 1.2f, -1, 0.68f, 0.42f, 0.24f),
            ArchaeologyActor(ArchaeologyActorRole.FIELD_SURVEYOR, 11.2f, 11.8f, yawTo(11.2f, 11.8f, 12.4f, 9.4f), 3.6f, -1, 0.52f, 0.48f, 0.34f),
            // 3 Strolling Archaeology Professors & Expedition Scholars patrolling the courtyard promenades
            ArchaeologyActor(ArchaeologyActorRole.EXPEDITION_SCHOLAR, 0.0f, 1.2f, 0.0f, 0.4f, 0, 0.74f, 0.62f, 0.40f),
            ArchaeologyActor(ArchaeologyActorRole.EXPEDITION_SCHOLAR, 6.2f, 1.2f, 0.0f, 2.3f, 0, 0.22f, 0.44f, 0.46f),
            ArchaeologyActor(ArchaeologyActorRole.EXPEDITION_SCHOLAR, -1.8f, 13.0f, 0.0f, 4.1f, 1, 0.64f, 0.34f, 0.24f)
        )
    }
}
