package com.example.anno3d

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class ArmorWorkerUnitMesh(
    val bodyVerts: FloatArray,
    val coatVerts: FloatArray,
    val propVerts: FloatArray
)

enum class ArmorWorkerRole {
    ARMOR_SMITH,
    PLATE_POLISHER,
    ARMOR_PORTER
}

data class ArmorWorkerActor(
    val role: ArmorWorkerRole,
    val homeLx: Float,
    val homeLz: Float,
    val faceYaw: Float,
    val shirtR: Float,
    val shirtG: Float,
    val shirtB: Float,
    val phaseOffset: Float,
    val loopIndex: Int
)

/**
 * Ultra-Precision Redesign of the Anno 1800 Royal Imperial Armor Workshop ("아노 갑옷 제작소")
 * — "Imperial Gothic-Renaissance Armorer's Stepped-Gable Guildhall, Waterwheel Hammer-Mill & Crystal Armory Pavilion" —
 *
 * Completely distinct silhouette & color palette (warm ivory stucco, dark oak half-timbering,
 * dressed limestone, verdigris copper roofs, royal sapphire-blue & gilded heraldry):
 *  - Open Brick-and-Limestone Courtyard Wall with Wrought-Iron Lance-Tip Railings, Sculpted
 *    Knight-Helm Corner Piers, Grand East 12-Voussoir Triumphal Guild Archway & North/South Gates
 *  - NW Hero Landmark (-10.2, -7.8): 2.5-Story Stepped-Gable Imperial Armorer's Guildhall with
 *    triple arched limestone ground-floor loggia, overhanging half-timbered upper workshop with
 *    recessed 6-pane casement windows, Flemish crow-stepped gables, steep Verdigris-Copper Roof
 *    with hoist dormers, twin-flue stone hearth chimney & soaring 15.6m Open-Lantern Armory Spire
 *  - SW Forge Mill (-10.8, +8.4): Overshot 12-Bucket Wooden Waterwheel & Live Millrace Flume
 *    driving an Oak-and-Iron Helve Trip-Hammer, Domed Brick Plate-Tempering Furnace with Accordion
 *    Bellows, Horned Anvils & Dressed-Stone Live Quenching Trough (in `WorldArmorWorkshopDetails`)
 *  - NE Showcase (+10.6, -7.6): Barrel-Vaulted Glazed Iron-and-Limestone Crystal Armory Pavilion
 *    housing a Heroic Sculpted Armored Warhorse & Mounted Jousting Knight Statue + 4 Full-Plate Stands
 *  - SE Yard (+6.6..+12.6, +8.4): Pedal Polishing Grindstone, Armorer's Helmet Finishing Bench,
 *    Royal-Blue 4-Wheeled Armor Supply Wagon & 4 Living Alpha-Cutout European Oak Trees
 */
object WorldArmorWorkshopBuilder {

    fun buildArmorWorkshop(): WorldArsenalMeshData {
        val m = ArsenalMeshBuilder(WorldGeography.ARMOR_WORKSHOP_X, WorldGeography.ARMOR_WORKSHOP_Z)
        buildGuildCourtyardAndTriumphalGates(m)
        buildSteppedGableArmoryGuildhall(m)
        WorldArmorWorkshopDetails.buildWaterwheelHammerMillAndForge(m)
        WorldArmorWorkshopDetails.buildCrystalArmoryPavilion(m)
        WorldArmorWorkshopDetails.buildPolishingBenchWagonAndLivingOaks(m)
        return m.build()
    }

    // =========================================================================
    // 1. COURTYARD PLAZA, ROYAL MOSAIC MEDALLION, IRON-PICKET WALLS & GATES
    // =========================================================================
    private fun buildGuildCourtyardAndTriumphalGates(m: ArsenalMeshBuilder) {
        // Fan-laid European cobblestone courtyard + dressed limestone axial promenades (zero DIRT_ROAD!)
        m.addTerrainPavingQuad(MatId.STONE_LIGHT, -20.4f, -16.4f, 20.4f, 16.4f, 0.055f, 0.24f, 0.88f, 0.86f, 0.82f, CustomWorldMat.MARKET_COBBLESTONE, subX = 8, subZ = 7)
        m.addTerrainPavingQuad(MatId.STONE_LIGHT, -3.2f, -16.2f, 3.2f, 16.2f, 0.082f, 0.26f, 0.94f, 0.92f, 0.87f, CustomWorldMat.PALACE_LIMESTONE, subX = 3, subZ = 7)
        m.addTerrainPavingQuad(MatId.STONE_LIGHT, -3.2f, -3.0f, 20.4f, 3.0f, 0.082f, 0.26f, 0.94f, 0.92f, 0.87f, CustomWorldMat.PALACE_LIMESTONE, subX = 6, subZ = 2)

        // Central Compass-Star Imperial Armorers' Guild Medallion at (0.8, 1.2) — flush so porters walk cleanly!
        val cy0 = m.gy(0.8f, 1.2f)
        m.addCylinder(MatId.STONE_LIGHT, 0.8f, cy0 + 0.05f, 1.2f, 2.75f, 2.68f, 0.07f, 16, 0.94f, 0.92f, 0.88f, CustomWorldMat.PALACE_LIMESTONE)
        m.addCylinder(MatId.STONE_LIGHT, 0.8f, cy0 + 0.11f, 1.2f, 2.28f, 2.28f, 0.04f, 16, 0.92f, 0.90f, 0.86f, CustomWorldMat.RALLY_PARADE_MOSAIC)
        m.addCylinder(MatId.CANVAS_COLOR, 0.8f, cy0 + 0.14f, 1.2f, 1.15f, 1.12f, 0.035f, 12, 0.16f, 0.32f, 0.68f, CustomWorldMat.RALLY_VELVET_DAMASK)
        m.addCylinder(MatId.CANVAS_COLOR, 0.8f, cy0 + 0.17f, 1.2f, 0.52f, 0.48f, 0.035f, 10, 0.94f, 0.78f, 0.28f, CustomWorldMat.PALACE_GOLD)

        // Open Imperial Brick-and-Limestone Dwarf Wall with Wrought-Iron Lance-Tip Railings!
        fun addGuildFenceRun(x0: Float, z0: Float, x1: Float, z1: Float, bays: Int) {
            for (i in 0..bays) {
                val t = i.toFloat() / bays
                val cx = x0 + (x1 - x0) * t; val cz = z0 + (z1 - z0) * t
                val cy = m.gy(cx, cz)
                // Limestone & red-brick pier crowned with sculpted steel helmet-orb finial
                m.addBox(MatId.STONE_LIGHT, cx, cy - 0.16f, cz, 0.86f, 0.54f, 0.86f, 0.90f, 0.88f, 0.84f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
                m.addBox(MatId.WALL_BRICK, cx, cy + 0.38f, cz, 0.74f, 1.85f, 0.74f, 0.94f, 0.84f, 0.78f, 0.45f, CustomWorldMat.MARKET_BRICK)
                m.addBox(MatId.STONE_LIGHT, cx, cy + 2.23f, cz, 0.94f, 0.24f, 0.94f, 0.96f, 0.94f, 0.89f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
                m.addSphere(MatId.CANVAS_COLOR, cx, cy + 2.66f, cz, 0.22f, 0.25f, 0.22f, 4, 7, 0.84f, 0.88f, 0.94f, CustomWorldMat.SMELTER_IRON)
                if (i < bays) {
                    val nx = x0 + (x1 - x0) * ((i + 1f) / bays); val nz = z0 + (z1 - z0) * ((i + 1f) / bays)
                    val mx = (cx + nx) * 0.5f; val mz = (cz + nz) * 0.5f
                    val my = m.gy(mx, mz)
                    val spanX = kotlin.math.abs(nx - cx); val spanZ = kotlin.math.abs(nz - cz)
                    val wW = if (spanX > spanZ) spanX else 0.44f
                    val wD = if (spanZ > spanX) spanZ else 0.44f
                    m.addBox(MatId.STONE_LIGHT, mx, my - 0.14f, mz, wW, 0.44f, wD, 0.88f, 0.86f, 0.82f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
                    m.addBox(MatId.WALL_BRICK, mx, my + 0.30f, mz, if (spanX > spanZ) spanX else 0.38f, 0.78f, if (spanZ > spanX) spanZ else 0.38f, 0.92f, 0.82f, 0.76f, 0.45f, CustomWorldMat.MARKET_BRICK)
                    m.addBox(MatId.STONE_LIGHT, mx, my + 1.08f, mz, if (spanX > spanZ) spanX else 0.48f, 0.16f, if (spanZ > spanX) spanZ else 0.48f, 0.95f, 0.93f, 0.88f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
                    // Upper & lower wrought-iron fence rails + 5 gilded lance-tip pickets per bay
                    m.addBeam(MatId.CANVAS_COLOR, cx, my + 1.42f, cz, nx, my + 1.42f, nz, 0.032f, 0.032f, 4, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON)
                    m.addBeam(MatId.CANVAS_COLOR, cx, my + 2.15f, cz, nx, my + 2.15f, nz, 0.032f, 0.032f, 4, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON)
                    val pickets = 5
                    for (p in 1 until pickets) {
                        val pt = p.toFloat() / pickets
                        val pxp = cx + (nx - cx) * pt; val pzp = cz + (nz - cz) * pt
                        val py = m.gy(pxp, pzp)
                        m.addCylinder(MatId.CANVAS_COLOR, pxp, py + 1.24f, pzp, 0.024f, 0.022f, 1.05f, 4, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON, capTop = false)
                        m.addCylinder(MatId.CANVAS_COLOR, pxp, py + 2.28f, pzp, 0.044f, 0.005f, 0.16f, 4, 0.94f, 0.78f, 0.28f, CustomWorldMat.PALACE_GOLD, capTop = false)
                    }
                }
            }
        }

        // Perimeter fencing with clean openings at East (+20.4, 0), North (0, -16.4), South (0, +16.4)
        addGuildFenceRun(-20.4f, -16.4f, -3.4f, -16.4f, 3)
        addGuildFenceRun(3.4f, -16.4f, 20.4f, -16.4f, 3)
        addGuildFenceRun(-20.4f, -16.4f, -20.4f, 16.4f, 5)
        addGuildFenceRun(-20.4f, 16.4f, -3.4f, 16.4f, 3)
        addGuildFenceRun(3.4f, 16.4f, 20.4f, 16.4f, 3)
        addGuildFenceRun(20.4f, -16.4f, 20.4f, -3.4f, 2)
        addGuildFenceRun(20.4f, 3.4f, 20.4f, 16.4f, 2)

        // 4 Sculpted Corner Limestone-and-Copper Guild Pillars with Hanging Royal-Blue Banners!
        for (px in floatArrayOf(-20.4f, 20.4f)) {
            for (pz in floatArrayOf(-16.4f, 16.4f)) {
                val y = m.gy(px, pz)
                m.addBox(MatId.STONE_LIGHT, px, y - 0.16f, pz, 1.48f, 0.78f, 1.48f, 0.90f, 0.88f, 0.84f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
                m.addBox(MatId.STONE_LIGHT, px, y + 0.62f, pz, 1.24f, 3.15f, 1.24f, 0.95f, 0.93f, 0.88f, 0.45f, CustomWorldMat.PALACE_LIMESTONE)
                m.addBox(MatId.STONE_LIGHT, px, y + 3.77f, pz, 1.52f, 0.28f, 1.52f, 0.97f, 0.95f, 0.90f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
                m.addTaperedBox(MatId.ROOF_COPPER, px, y + 4.05f, pz, 1.48f, 1.48f, 0.12f, 0.12f, 1.65f, 0.34f, 0.64f, 0.56f, 0.55f)
                m.addSphere(MatId.CANVAS_COLOR, px, y + 5.82f, pz, 0.18f, 0.20f, 0.18f, 4, 6, 0.95f, 0.80f, 0.30f, CustomWorldMat.PALACE_GOLD)
            }
        }

        // GRAND EAST 12-VOUSSOIR TRIUMPHAL IMPERIAL ARMORY ARCHWAY GATEHOUSE (x = +20.4, z = 0)
        val gyE = m.gy(20.4f, 0f)
        for (side in floatArrayOf(-3.4f, 3.4f)) {
            val py = m.gy(20.4f, side)
            m.addBox(MatId.STONE_LIGHT, 20.4f, py - 0.16f, side, 1.72f, 0.88f, 1.72f, 0.90f, 0.88f, 0.84f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
            m.addBox(MatId.STONE_LIGHT, 20.4f, py + 0.72f, side, 1.48f, 4.15f, 1.48f, 0.95f, 0.93f, 0.88f, 0.45f, CustomWorldMat.PALACE_LIMESTONE)
            m.addBox(MatId.STONE_LIGHT, 20.4f, py + 4.86f, side, 1.78f, 0.30f, 1.78f, 0.97f, 0.95f, 0.90f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            m.addTaperedBox(MatId.ROOF_COPPER, 20.4f, py + 5.16f, side, 1.72f, 1.72f, 0.16f, 0.16f, 1.68f, 0.34f, 0.64f, 0.56f, 0.55f)
            m.addWroughtIronLantern(21.45f, py + 3.15f, side, scale = 0.92f, warmTint = true)
            // Royal sapphire-blue guild banner + heraldic shield on outward East face
            m.addBox(MatId.CANVAS_COLOR, 21.22f, py + 1.55f, side, 0.06f, 2.35f, 0.72f, 0.16f, 0.32f, 0.68f, 0.8f, CustomWorldMat.RALLY_VELVET_DAMASK)
            m.addHeraldicShield(21.30f, py + 2.35f, side, (PI * 0.5).toFloat(), 0.16f, 0.34f, 0.72f)
        }
        // True 12-voussoir triumphal limestone arch spanning East Royal Gate + Copper Gatehouse Crown + Gilded Helm & Halberds!
        WorldArmorWorkshopDetails.addRadialArchX(m, 20.4f, gyE + 2.25f, 0f, innerR = 2.65f, outerR = 3.30f, depth = 1.24f, segs = 12)
        m.addBox(MatId.STONE_LIGHT, 20.4f, gyE + 4.85f, 0f, 1.38f, 0.96f, 6.45f, 0.96f, 0.94f, 0.89f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        m.addTaperedBox(MatId.ROOF_COPPER, 20.4f, gyE + 5.80f, 0f, 1.85f, 6.85f, 0.35f, 5.25f, 1.25f, 0.34f, 0.64f, 0.56f, 0.55f)
        // Gilded Knight's Plumed Armet Helm & Crossed Poleaxes cresting the East Triumphal Gate!
        m.addSphere(MatId.CANVAS_COLOR, 20.4f, gyE + 7.45f, 0f, 0.46f, 0.54f, 0.48f, 5, 10, 0.95f, 0.80f, 0.30f, CustomWorldMat.PALACE_GOLD)
        m.addBeam(MatId.CANVAS_COLOR, 20.4f, gyE + 6.95f, -1.55f, 20.4f, gyE + 8.15f, 1.55f, 0.052f, 0.030f, 5, 0.88f, 0.91f, 0.96f, CustomWorldMat.SMELTER_IRON, capEnds = true)
        m.addBeam(MatId.CANVAS_COLOR, 20.4f, gyE + 6.95f, 1.55f, 20.4f, gyE + 8.15f, -1.55f, 0.052f, 0.030f, 5, 0.88f, 0.91f, 0.96f, CustomWorldMat.SMELTER_IRON, capEnds = true)

        // NORTH & SOUTH ARCHED WROUGHT-IRON GUILD GATES (z = -16.4 & +16.4)
        for (gz in floatArrayOf(-16.4f, 16.4f)) {
            val gyG = m.gy(0f, gz)
            for (side in floatArrayOf(-3.4f, 3.4f)) {
                val py = m.gy(side, gz)
                m.addBox(MatId.STONE_LIGHT, side, py - 0.14f, gz, 1.38f, 3.85f, 1.38f, 0.95f, 0.93f, 0.88f, 0.45f, CustomWorldMat.PALACE_LIMESTONE)
                m.addBox(MatId.STONE_LIGHT, side, py + 3.70f, gz, 1.58f, 0.24f, 1.58f, 0.97f, 0.95f, 0.90f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
                m.addWroughtIronLantern(side, py + 3.96f, gz, scale = 0.88f, warmTint = true)
            }
            WorldArmorWorkshopDetails.addRadialArchZ(m, 0f, gyG + 2.85f, gz, innerR = 2.68f, outerR = 3.04f, depth = 0.28f, segs = 10, mat = MatId.CANVAS_COLOR, custom = CustomWorldMat.SMELTER_IRON, r = 0.24f, g = 0.26f, b = 0.30f)
            m.addHeraldicShield(0f, gyG + 5.45f, gz + (if (gz > 0f) 0.14f else -0.14f), if (gz > 0f) 0f else PI.toFloat(), 0.16f, 0.34f, 0.72f)
        }
    }

    // =========================================================================
    // 2. NW HERO LANDMARK: 2.5-STORY STEPPED-GABLE IMPERIAL ARMORER'S GUILDHALL
    // =========================================================================
    private fun buildSteppedGableArmoryGuildhall(m: ArsenalMeshBuilder) {
        val cx = -10.2f; val cz = -7.8f
        val by = m.gy(cx, cz)
        val halfW = 6.85f; val halfD = 4.65f
        val plinthH = 0.88f
        val floor1H = 3.65f
        val floor2Y = by + plinthH + floor1H
        val floor2H = 3.45f
        val eaveY = floor2Y + floor2H
        val ridgeY = eaveY + 4.35f

        // Heavy rusticated plinth + Dressed Limestone Ground Floor (Story 1)
        m.addBox(MatId.STONE_LIGHT, cx, by - 0.28f, cz, halfW * 2f + 0.64f, plinthH + 0.28f, halfD * 2f + 0.64f, 0.84f, 0.82f, 0.78f, 0.45f, CustomWorldMat.FORTRESS_PLINTH)
        m.addBox(MatId.STONE_LIGHT, cx, by + plinthH, cz, halfW * 2f, floor1H, halfD * 2f, 0.94f, 0.92f, 0.87f, 0.42f, CustomWorldMat.PALACE_LIMESTONE)

        // TRIPLE 10-VOUSSOIR ARCHED LIMESTONE GROUND-FLOOR LOGGIA ALONG SOUTH FRONT (+Z)!
        val frontZ = cz + halfD
        for (ax in floatArrayOf(cx - 4.1f, cx, cx + 4.1f)) {
            val springY = by + plinthH + 1.52f
            WorldArmorWorkshopDetails.addRadialArchZ(m, ax, springY, frontZ + 0.14f, innerR = 1.26f, outerR = 1.62f, depth = 0.34f, segs = 10)
            // Flanking stone jambs
            m.addBox(MatId.STONE_LIGHT, ax - 1.44f, by + plinthH, frontZ + 0.12f, 0.36f, 1.56f, 0.34f, 0.95f, 0.93f, 0.88f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            m.addBox(MatId.STONE_LIGHT, ax + 1.44f, by + plinthH, frontZ + 0.12f, 0.36f, 1.56f, 0.34f, 0.95f, 0.93f, 0.88f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            if (ax == cx) {
                // Grand Center Iron-Studded Double Oak Armory Doors + Stone Steps + Twin Guild Banners!
                m.addBox(MatId.TIMBER_DARK, ax, by + plinthH, frontZ + 0.05f, 2.48f, 2.65f, 0.16f, 0.34f, 0.22f, 0.14f, 0.7f)
                m.addBox(MatId.CANVAS_COLOR, ax, by + plinthH + 0.75f, frontZ + 0.14f, 2.42f, 0.10f, 0.05f, 0.22f, 0.24f, 0.28f, 0.8f, CustomWorldMat.SMELTER_IRON)
                m.addBox(MatId.CANVAS_COLOR, ax, by + plinthH + 1.85f, frontZ + 0.14f, 2.42f, 0.10f, 0.05f, 0.22f, 0.24f, 0.28f, 0.8f, CustomWorldMat.SMELTER_IRON)
                m.addBox(MatId.STONE_LIGHT, ax, by - 0.06f, frontZ + 0.88f, 3.65f, plinthH * 0.55f, 0.95f, 0.94f, 0.92f, 0.87f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
                m.addBox(MatId.STONE_LIGHT, ax, by - 0.06f, frontZ + 0.44f, 3.35f, plinthH, 0.65f, 0.95f, 0.93f, 0.88f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
                // Twin hanging Royal-Blue Velvet Guild Banners flanking the central portal
                for (bs in floatArrayOf(-2.05f, 2.05f)) {
                    m.addBox(MatId.CANVAS_COLOR, ax + bs, by + plinthH + 0.85f, frontZ + 0.24f, 0.68f, 2.15f, 0.06f, 0.16f, 0.32f, 0.68f, 0.8f, CustomWorldMat.RALLY_VELVET_DAMASK)
                    m.addHeraldicShield(ax + bs, by + plinthH + 1.65f, frontZ + 0.30f, 0f, 0.16f, 0.34f, 0.72f)
                }
            } else {
                // Recessed arched workshop window bays inside the flanking stone arches
                m.addCasementWindowZ(ax, by + plinthH + 1.52f, frontZ + 0.04f, 1.52f, 1.65f, facingSouth = true, ironGrille = true, withShutters = false)
            }
        }
        // Projecting Wrought-Iron Guild Sign Bracket holding a Sculpted Gilded Cuirass & Helm Sign!
        m.addBeam(MatId.CANVAS_COLOR, cx + 2.25f, floor2Y - 0.35f, frontZ + 0.08f, cx + 2.25f, floor2Y - 0.35f, frontZ + 1.65f, 0.055f, 0.045f, 5, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON)
        m.addBeam(MatId.CANVAS_COLOR, cx + 2.25f, floor2Y - 1.25f, frontZ + 0.08f, cx + 2.25f, floor2Y - 0.38f, frontZ + 1.35f, 0.040f, 0.040f, 4, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON)
        m.addCylinder(MatId.CANVAS_COLOR, cx + 2.25f, floor2Y - 1.18f, frontZ + 1.32f, 0.22f, 0.28f, 0.56f, 8, 0.95f, 0.78f, 0.28f, CustomWorldMat.PALACE_GOLD)
        m.addSphere(MatId.CANVAS_COLOR, cx + 2.25f, floor2Y - 0.52f, frontZ + 1.32f, 0.16f, 0.18f, 0.16f, 4, 7, 0.96f, 0.82f, 0.32f, CustomWorldMat.PALACE_GOLD)
        m.addWroughtIronLantern(cx - 2.25f, floor2Y - 0.95f, frontZ + 0.85f, scale = 0.88f, warmTint = true)

        // STORY 2: CORBELED HALF-TIMBERED WARM IVORY STUCCO UPPER GUILDHALL (Authentic Augsburg / Nuremberg Look!)
        val jetW = halfW + 0.38f
        val jetD = halfD + 0.38f
        // Carved oak jetty corbel brackets & timber belt beam under the overhanging 2nd story
        m.addBox(MatId.TIMBER_DARK, cx, floor2Y - 0.22f, cz, jetW * 2f + 0.12f, 0.28f, jetD * 2f + 0.12f, 0.38f, 0.25f, 0.16f, 0.65f)
        for (kx in -3..3) {
            val corbX = cx + kx * 2.05f
            m.addBox(MatId.TIMBER_DARK, corbX, floor2Y - 0.56f, frontZ + 0.12f, 0.22f, 0.38f, 0.42f, 0.36f, 0.24f, 0.15f, 0.7f)
        }
        // Warm cream-ivory stucco upper guildhall body (`PALACE_FACADE`)
        m.addBox(MatId.WALL_CREAM, cx, floor2Y + 0.06f, cz, jetW * 2f, floor2H, jetD * 2f, 0.96f, 0.93f, 0.85f, 0.42f, CustomWorldMat.PALACE_FACADE)
        // Exposed Dark Oak Half-Timbering Grid + Diagonal St. Andrew's X-Braces on Front & Back Facades!
        val midTimberY = floor2Y + floor2H * 0.50f
        m.addBox(MatId.TIMBER_DARK, cx, eaveY - 0.18f, cz, jetW * 2f + 0.16f, 0.26f, jetD * 2f + 0.16f, 0.38f, 0.25f, 0.16f, 0.65f)
        m.addBox(MatId.TIMBER_DARK, cx, midTimberY - 0.08f, cz, jetW * 2f + 0.08f, 0.16f, jetD * 2f + 0.08f, 0.40f, 0.27f, 0.17f, 0.65f)
        val postXs = floatArrayOf(cx - jetW, cx - jetW * 0.56f, cx - jetW * 0.18f, cx + jetW * 0.18f, cx + jetW * 0.56f, cx + jetW)
        for (px in postXs) {
            for (pz in floatArrayOf(cz - jetD, cz + jetD)) {
                m.addBox(MatId.TIMBER_DARK, px, floor2Y + 0.04f, pz, 0.22f, floor2H, 0.16f, 0.38f, 0.25f, 0.16f, 0.7f)
            }
        }
        // Iconic diagonal half-timber braces flanking the outer 2nd-story bays on South face!
        for (side in floatArrayOf(-1f, 1f)) {
            val xA = cx + side * jetW * 0.96f
            val xB = cx + side * jetW * 0.58f
            val fzT = cz + jetD + 0.05f
            m.addBeam(MatId.TIMBER_DARK, xA, floor2Y + 0.12f, fzT, xB, midTimberY, fzT, 0.075f, 0.075f, 4, 0.38f, 0.25f, 0.16f)
            m.addBeam(MatId.TIMBER_DARK, xB, floor2Y + 0.12f, fzT, xA, midTimberY, fzT, 0.075f, 0.075f, 4, 0.38f, 0.25f, 0.16f)
        }
        // Photorealistic 6-Pane European Casement Windows on ALL 4 Faces of the Upper Guildhall!
        for (wx in floatArrayOf(cx - 4.1f, cx, cx + 4.1f)) {
            m.addCasementWindowZ(wx, floor2Y + 1.88f, cz + jetD, 1.56f, 1.62f, facingSouth = true, ironGrille = false, withShutters = true)
            m.addCasementWindowZ(wx, floor2Y + 1.88f, cz - jetD, 1.56f, 1.62f, facingSouth = false, ironGrille = false, withShutters = true)
        }
        for (wz in floatArrayOf(cz - 2.0f, cz + 2.0f)) {
            m.addCasementWindowX(cx + jetW, floor2Y + 1.88f, wz, 1.48f, 1.58f, facingEast = true, ironGrille = false)
            m.addCasementWindowX(cx - jetW, floor2Y + 1.88f, wz, 1.48f, 1.58f, facingEast = false, ironGrille = false)
        }

        // STEEP VERDIGRIS-COPPER ROOF + ICONIC FLEMISH STEPPED CROW-STEP LIMESTONE GABLES ON EAST & WEST ENDS!
        val rX0 = cx - jetW - 0.18f; val rX1 = cx + jetW + 0.18f
        val rZ0 = cz - jetD - 0.58f; val rZ1 = cz + jetD + 0.58f
        m.addQuad(MatId.ROOF_COPPER, rX0, eaveY, rZ1, rX1, eaveY, rZ1, rX1, ridgeY, cz, rX0, ridgeY, cz, 0f, 0f, 4.8f, 2.8f, 0.34f, 0.64f, 0.56f)
        m.addQuad(MatId.ROOF_COPPER, rX1, eaveY, rZ0, rX0, eaveY, rZ0, rX0, ridgeY, cz, rX1, ridgeY, cz, 0f, 0f, 4.8f, 2.8f, 0.30f, 0.58f, 0.51f)
        m.addBox(MatId.CANVAS_COLOR, cx, ridgeY - 0.06f, cz, (rX1 - rX0) + 0.15f, 0.24f, 0.24f, 0.94f, 0.78f, 0.28f, 0.5f, CustomWorldMat.PALACE_GOLD)

        // Authentic 5-Tier Flemish Crow-Stepped Stone Gables crowning East & West roof ends!
        for (gx in floatArrayOf(cx - jetW - 0.06f, cx + jetW + 0.06f)) {
            val steps = 5
            for (st in 0 until steps) {
                val t0 = st.toFloat() / steps
                val yStep = eaveY + t0 * (ridgeY - eaveY)
                val stepH = (ridgeY - eaveY) / steps + 0.38f
                val stepD = (jetD * 2f + 0.36f) * (1f - t0 * 0.84f)
                m.addBox(MatId.WALL_BRICK, gx, yStep, cz, 0.54f, stepH, stepD, 0.94f, 0.84f, 0.78f, 0.45f, CustomWorldMat.MARKET_BRICK)
                m.addBox(MatId.STONE_LIGHT, gx, yStep + stepH - 0.04f, cz, 0.68f, 0.18f, stepD + 0.14f, 0.97f, 0.95f, 0.90f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            }
            // Gilded obelisk pinnacle crowning each stepped gable apex!
            m.addCylinder(MatId.CANVAS_COLOR, gx, ridgeY + 0.42f, cz, 0.14f, 0.03f, 1.35f, 6, 0.95f, 0.78f, 0.28f, CustomWorldMat.PALACE_GOLD)
        }

        // Twin Copper-Roofed Attic Hoist Dormers on the South Roof Slope + Projecting Iron Cat-Head Pulley!
        for (dx in floatArrayOf(cx - 3.65f, cx + 3.65f)) {
            val dz = cz + jetD * 0.58f
            m.addBox(MatId.WALL_CREAM, dx, eaveY + 0.45f, dz, 1.85f, 2.05f, 2.15f, 0.96f, 0.93f, 0.86f, 0.5f, CustomWorldMat.PALACE_FACADE)
            m.addBox(MatId.TIMBER_DARK, dx, eaveY + 0.68f, dz + 1.06f, 1.08f, 1.48f, 0.12f, 0.36f, 0.24f, 0.15f, 0.7f)
            m.addTaperedBox(MatId.ROOF_COPPER, dx, eaveY + 2.48f, dz + 0.12f, 2.25f, 2.55f, 0.20f, 1.85f, 1.05f, 0.34f, 0.64f, 0.56f, 0.55f)
            m.addBeam(MatId.CANVAS_COLOR, dx, eaveY + 2.38f, dz + 0.45f, dx, eaveY + 2.38f, dz + 2.05f, 0.065f, 0.055f, 5, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON)
        }

        // SOARING 15.6m OCTAGONAL OPEN-LANTERN ROYAL ARMORY BELL-SPIRE & GILDED BANNER WEATHERVANE!
        val spY = ridgeY - 0.35f
        m.addCylinder(MatId.STONE_LIGHT, cx, spY, cz, 1.68f, 1.56f, 1.25f, 8, 0.95f, 0.93f, 0.88f, CustomWorldMat.PALACE_LIMESTONE)
        // 8 slender gilded columns forming an open belfry cupola housing a bronze guild shift bell!
        val bellBaseY = spY + 1.25f
        for (k in 0 until 8) {
            val a = k * (PI * 0.25).toFloat()
            m.addCylinder(MatId.STONE_LIGHT, cx + cos(a) * 1.22f, bellBaseY, cz + sin(a) * 1.22f, 0.11f, 0.10f, 1.75f, 6, 0.96f, 0.94f, 0.89f, CustomWorldMat.PALACE_LIMESTONE)
        }
        m.addCylinder(MatId.CANVAS_COLOR, cx, bellBaseY + 0.52f, cz, 0.52f, 0.22f, 0.68f, 8, 0.88f, 0.68f, 0.24f, CustomWorldMat.PALACE_GOLD)
        // Sculpted 2-Tier Verdigris-Copper Onion Spire + Gilded Knight-Banner Finial!
        val capY = bellBaseY + 1.75f
        m.addCylinder(MatId.ROOF_COPPER, cx, capY, cz, 1.56f, 0.85f, 0.92f, 8, 0.34f, 0.64f, 0.56f)
        m.addCone(MatId.ROOF_COPPER, cx, capY + 0.90f, cz, 0.86f, 2.05f, 8, 0.38f, 0.68f, 0.60f)
        m.addCylinder(MatId.CANVAS_COLOR, cx, capY + 2.85f, cz, 0.08f, 0.025f, 1.95f, 6, 0.96f, 0.80f, 0.30f, CustomWorldMat.PALACE_GOLD)
        m.addBox(MatId.CANVAS_COLOR, cx + 0.48f, capY + 3.95f, cz, 0.92f, 0.42f, 0.04f, 0.16f, 0.34f, 0.72f, 0.8f, CustomWorldMat.RALLY_VELVET_DAMASK)

        // Integrated Stepped Brick-and-Stone Twin-Flue Guild Hearth Chimney hugging the North-West Flank!
        val chX = cx - halfW - 1.05f; val chZ = cz - 1.8f; val chY = m.gy(chX, chZ)
        m.addTaperedBox(MatId.CHIMNEY_BRICK, chX, chY - 0.18f, chZ, 2.05f, 2.15f, 1.24f, 1.32f, 11.4f, 0.90f, 0.82f, 0.76f, 0.45f, CustomWorldMat.SMELTER_BRICK)
        for (bh in floatArrayOf(4.6f, 8.0f, 10.6f)) {
            val bw = 2.02f - bh * 0.068f
            m.addBox(MatId.CANVAS_COLOR, chX, chY + bh, chZ, bw, 0.16f, bw + 0.06f, 0.22f, 0.24f, 0.28f, 0.85f, CustomWorldMat.SMELTER_IRON)
        }
        m.addBox(MatId.STONE_LIGHT, chX, chY + 11.25f, chZ, 1.56f, 0.28f, 1.64f, 0.96f, 0.94f, 0.89f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)

        m.addShadowQuad(cx, cz, halfW + 2.1f, halfD + 2.0f, 0.52f)
    }

    /** 60fps Animated Master Plate Armorer (bone-encoded WorkerVertBuf — ZERO walking stretching!). */
    fun buildArmorWorkerUnitMesh(): ArmorWorkerUnitMesh {
        val body = WorldTextileCommon.WorkerVertBuf()
        val coat = WorldTextileCommon.WorkerVertBuf()
        val prop = WorldTextileCommon.WorkerVertBuf(defaultBone = 4)

        // Bone 0: Heavy iron-shod blacksmith boots & charcoal work trousers (strictly left/right of x=0)
        body.addBox(-0.11f, 0.00f, 0.02f, 0.14f, 0.24f, 0.22f, 0.22f, 0.18f, 0.15f, bone = 0)
        body.addBox(0.11f, 0.00f, 0.02f, 0.14f, 0.24f, 0.22f, 0.22f, 0.18f, 0.15f, bone = 0)
        body.addBox(-0.11f, 0.24f, 0.0f, 0.15f, 0.54f, 0.17f, 0.26f, 0.25f, 0.28f, bone = 0)
        body.addBox(0.11f, 0.24f, 0.0f, 0.15f, 0.54f, 0.17f, 0.26f, 0.25f, 0.28f, bone = 0)
        // Bone 1: Heavy leather smithing apron, belt, neck, head & armorer's open steel cap
        body.addBox(0.0f, 0.42f, 0.145f, 0.34f, 0.78f, 0.05f, 0.42f, 0.26f, 0.15f, bone = 1)
        body.addBox(0.0f, 0.74f, 0.0f, 0.44f, 0.09f, 0.30f, 0.26f, 0.17f, 0.11f, bone = 1)
        body.addBox(0.0f, 1.38f, 0.0f, 0.13f, 0.09f, 0.13f, 0.90f, 0.72f, 0.58f, bone = 1)
        body.addBox(0.0f, 1.46f, 0.0f, 0.22f, 0.23f, 0.22f, 0.92f, 0.74f, 0.60f, bone = 1)
        body.addBox(0.0f, 1.66f, 0.0f, 0.27f, 0.10f, 0.27f, 0.68f, 0.72f, 0.78f, bone = 1)
        // Bones 2 & 3: Muscular forearms
        body.addBox(0.24f, 0.92f, 0.16f, 0.10f, 0.10f, 0.28f, 0.90f, 0.72f, 0.58f, bone = 2)
        body.addBox(-0.24f, 0.88f, 0.14f, 0.10f, 0.10f, 0.26f, 0.90f, 0.72f, 0.58f, bone = 3)

        // Dynamically tinted armory guild tunic (Bone 1) & rolled sleeves (Bones 2 & 3)
        coat.addBox(0.0f, 0.80f, 0.0f, 0.42f, 0.58f, 0.28f, 1.0f, 1.0f, 1.0f, bone = 1)
        coat.addBox(0.26f, 0.96f, 0.02f, 0.13f, 0.36f, 0.15f, 0.94f, 0.94f, 0.94f, bone = 2)
        coat.addBox(-0.26f, 0.96f, 0.02f, 0.13f, 0.36f, 0.15f, 0.94f, 0.94f, 0.94f, bone = 3)

        // Bone 4: Rigid carried blacksmith hammer + gleaming steel breastplate!
        prop.addBox(0.26f, 0.86f, 0.29f, 0.05f, 0.38f, 0.05f, 0.56f, 0.38f, 0.20f)
        prop.addBox(0.26f, 1.22f, 0.29f, 0.10f, 0.12f, 0.22f, 0.34f, 0.37f, 0.42f)
        prop.addBox(-0.22f, 0.82f, 0.32f, 0.30f, 0.36f, 0.12f, 0.80f, 0.84f, 0.90f)

        return ArmorWorkerUnitMesh(body.toArray(), coat.toArray(), prop.toArray())
    }

    fun buildArmorWorkerActors(): List<ArmorWorkerActor> = listOf(
        // 3 Master Plate Smiths working at the SW Waterwheel Helve-Hammer, Tempering Furnace & Quenching Trough
        ArmorWorkerActor(ArmorWorkerRole.ARMOR_SMITH, -9.2f, 6.2f, 0.30f, 0.18f, 0.36f, 0.70f, 0.2f, 0),
        ArmorWorkerActor(ArmorWorkerRole.ARMOR_SMITH, -9.4f, 11.4f, 3.14f, 0.32f, 0.36f, 0.46f, 1.4f, 0),
        ArmorWorkerActor(ArmorWorkerRole.ARMOR_SMITH, -5.2f, 9.2f, -1.57f, 0.62f, 0.34f, 0.24f, 2.7f, 0),
        // 3 Plate Polishers tending the NE Crystal Armory Pavilion, SE Polishing Grindstone & Guildhall Portal
        ArmorWorkerActor(ArmorWorkerRole.PLATE_POLISHER, 7.6f, -2.2f, 2.85f, 0.18f, 0.38f, 0.74f, 0.6f, 0),
        ArmorWorkerActor(ArmorWorkerRole.PLATE_POLISHER, 6.6f, 9.8f, 3.14f, 0.80f, 0.66f, 0.26f, 2.1f, 0),
        ArmorWorkerActor(ArmorWorkerRole.PLATE_POLISHER, -8.2f, -1.8f, 3.14f, 0.78f, 0.20f, 0.22f, 3.4f, 0),
        // 2 Armor Porters patrolling cleanly across the open central cobblestone & mosaic plaza
        ArmorWorkerActor(ArmorWorkerRole.ARMOR_PORTER, 0f, 0f, 0f, 0.18f, 0.36f, 0.70f, 0.0f, 0),
        ArmorWorkerActor(ArmorWorkerRole.ARMOR_PORTER, 0f, 0f, 0f, 0.36f, 0.46f, 0.58f, 2.4f, 1)
    )
}
