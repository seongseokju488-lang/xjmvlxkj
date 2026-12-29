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
 * Ultra-Precision Anno 1800 Royal Armor Workshop ("아노 갑옷 제작소")
 * — "Fortified Knightly Plate-Armor Bastion & Octagonal Domed Armory Rotunda" —
 *
 * Completely distinct heavy-masonry fortress-smithy silhouette:
 *  - Crenellated fortress-ashlar perimeter wall with 4 cylindrical stone corner bartizan turrets
 *    topped by pointed charcoal-slate cones & crimson heraldic pennants
 *  - NW Hero Landmark: Octagonal Rusticated Stone Plate-Armor Keep crowned with a ribbed slate
 *    lantern dome, gilded Knight's Helm & Crossed-Broadsword spire finial, plus twin blast chimneys
 *    linked by an iron gantry bridge
 *  - NE Showcase: Curved Semicircular Classical Limestone Colonnade ("Hall of Knights") displaying
 *    5 gleaming Full-Plate Knight Armor Stands on a raised crimson-carpeted circular dais
 *  - SW Forge Bay: Arched Masonry Hydraulic Trip-Hammer & Twin-Bellows Plate Forge with a massive
 *    tapered stone forge hood, glowing steel cuirass on a horned anvil & sunken octagonal live quenching pool
 *  - SE Yard: Spoked European Armor Cargo Wagon + 4 living alpha-cutout Oak trees (zero clay spheres)
 */
object WorldArmorWorkshopBuilder {

    fun buildArmorWorkshop(): WorldArsenalMeshData {
        val m = ArsenalMeshBuilder(WorldGeography.ARMOR_WORKSHOP_X, WorldGeography.ARMOR_WORKSHOP_Z)
        buildBastionPerimeterAndPlaza(m)
        buildOctagonalArmorKeep(m)
        buildTripHammerForgeBay(m)
        buildCurvedHallOfKnights(m)
        buildArmorWagonAndLivingOaks(m)
        return m.build()
    }

    private fun buildBastionPerimeterAndPlaza(m: ArsenalMeshBuilder) {
        // Dark fortress cobblestone yard + radial limestone knightly plaza & ceremonial gate axes
        m.addTerrainPavingQuad(MatId.STONE_LIGHT, -20.4f, -16.4f, 20.4f, 16.4f, 0.055f, 0.24f, 0.80f, 0.80f, 0.82f, CustomWorldMat.MARKET_COBBLESTONE, subX = 8, subZ = 7)
        m.addTerrainPavingQuad(MatId.STONE_LIGHT, -3.2f, -15.8f, 3.2f, 16.4f, 0.085f, 0.25f, 0.88f, 0.87f, 0.85f, CustomWorldMat.FORTRESS_ASHLAR, subX = 3, subZ = 7)
        m.addTerrainPavingQuad(MatId.STONE_LIGHT, -3.2f, -3.0f, 20.4f, 3.0f, 0.085f, 0.25f, 0.88f, 0.87f, 0.85f, CustomWorldMat.FORTRESS_ASHLAR, subX = 6, subZ = 2)

        // Central octagonal Knightly Emblem Medallion at (0.8, 1.2)
        val cy0 = m.gy(0.8f, 1.2f)
        m.addCylinder(MatId.STONE_LIGHT, 0.8f, cy0 + 0.05f, 1.2f, 2.55f, 2.48f, 0.09f, 8, 0.86f, 0.85f, 0.83f, CustomWorldMat.PALACE_LIMESTONE)
        m.addCylinder(MatId.CANVAS_COLOR, 0.8f, cy0 + 0.13f, 1.2f, 1.80f, 1.80f, 0.04f, 8, 0.72f, 0.15f, 0.17f, CustomWorldMat.RALLY_VELVET_DAMASK)
        m.addCylinder(MatId.CANVAS_COLOR, 0.8f, cy0 + 0.16f, 1.2f, 0.82f, 0.76f, 0.05f, 8, 0.78f, 0.82f, 0.88f, CustomWorldMat.SMELTER_IRON)

        // Castellated fortress ashlar dwarf wall with crenellated merlons!
        fun addCastellatedWallZ(x0: Float, x1: Float, lz: Float) {
            val len = x1 - x0
            if (len < 1.0f) return
            val cx = (x0 + x1) * 0.5f
            val y = m.gy(cx, lz)
            m.addBox(MatId.STONE_LIGHT, cx, y - 0.14f, lz, len, 1.28f, 0.68f, 0.84f, 0.83f, 0.80f, 0.45f, CustomWorldMat.FORTRESS_ASHLAR)
            m.addBox(MatId.STONE_LIGHT, cx, y + 1.14f, lz, len + 0.08f, 0.14f, 0.78f, 0.92f, 0.90f, 0.87f, 0.50f, CustomWorldMat.PALACE_LIMESTONE)
            val merlons = (len / 2.2f).toInt().coerceAtLeast(1)
            for (i in 0 until merlons) {
                val mx = x0 + (i + 0.5f) * (len / merlons)
                val my = m.gy(mx, lz)
                m.addBox(MatId.STONE_LIGHT, mx, my + 1.28f, lz, 1.12f, 0.52f, 0.64f, 0.86f, 0.85f, 0.82f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
                m.addBox(MatId.STONE_LIGHT, mx, my + 1.80f, lz, 1.22f, 0.10f, 0.72f, 0.94f, 0.92f, 0.88f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            }
        }

        fun addCastellatedWallX(lx: Float, z0: Float, z1: Float) {
            val len = z1 - z0
            if (len < 1.0f) return
            val cz = (z0 + z1) * 0.5f
            val y = m.gy(lx, cz)
            m.addBox(MatId.STONE_LIGHT, lx, y - 0.14f, cz, 0.68f, 1.28f, len, 0.84f, 0.83f, 0.80f, 0.45f, CustomWorldMat.FORTRESS_ASHLAR)
            m.addBox(MatId.STONE_LIGHT, lx, y + 1.14f, cz, 0.78f, 0.14f, len + 0.08f, 0.92f, 0.90f, 0.87f, 0.50f, CustomWorldMat.PALACE_LIMESTONE)
            val merlons = (len / 2.2f).toInt().coerceAtLeast(1)
            for (i in 0 until merlons) {
                val mz = z0 + (i + 0.5f) * (len / merlons)
                val my = m.gy(lx, mz)
                m.addBox(MatId.STONE_LIGHT, lx, my + 1.28f, mz, 0.64f, 0.52f, 1.12f, 0.86f, 0.85f, 0.82f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
                m.addBox(MatId.STONE_LIGHT, lx, my + 1.80f, mz, 0.72f, 0.10f, 1.22f, 0.94f, 0.92f, 0.88f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            }
        }

        // North, West, South (with North/South Arsenal Gates), East (with East Royal Highway Gate)
        addCastellatedWallZ(-19.2f, -3.2f, -16.4f); addCastellatedWallZ(3.2f, 19.2f, -16.4f)
        addCastellatedWallX(-20.4f, -15.2f, 15.2f)
        addCastellatedWallZ(-19.2f, -3.2f, 16.4f); addCastellatedWallZ(3.2f, 19.2f, 16.4f)
        addCastellatedWallX(20.4f, -15.2f, -3.2f); addCastellatedWallX(20.4f, 3.2f, 15.2f)

        // 4 Cylindrical Corner Stone Bartizan Watch-Turrets with Conical Slate Roofs & Crimson Pennants!
        for (px in floatArrayOf(-20.4f, 20.4f)) {
            for (pz in floatArrayOf(-16.4f, 16.4f)) {
                val y = m.gy(px, pz)
                m.addCylinder(MatId.STONE_LIGHT, px, y - 0.16f, pz, 1.26f, 1.16f, 3.35f, 10, 0.84f, 0.83f, 0.80f, CustomWorldMat.FORTRESS_ASHLAR)
                m.addCylinder(MatId.STONE_LIGHT, px, y + 3.18f, pz, 1.18f, 1.38f, 0.42f, 10, 0.90f, 0.89f, 0.85f, CustomWorldMat.PALACE_LIMESTONE)
                m.addCone(MatId.ROOF_SLATE, px, y + 3.58f, pz, 1.54f, 2.35f, 10, 0.44f, 0.48f, 0.56f, CustomWorldMat.PALACE_MANSARD)
                m.addBeam(MatId.CANVAS_COLOR, px, y + 5.88f, pz, px, y + 6.95f, pz, 0.032f, 0.022f, 5, 0.88f, 0.74f, 0.30f, CustomWorldMat.PALACE_GOLD)
                m.addBox(MatId.CANVAS_COLOR, px + 0.42f, y + 6.38f, pz, 0.82f, 0.36f, 0.04f, 0.78f, 0.16f, 0.18f, 0.8f, CustomWorldMat.RALLY_VELVET_DAMASK)
            }
        }

        // Heavy Portcullis-Style Bastion Gatehouses (East Main Royal Gate + South/North Gates)
        val gyE = m.gy(20.4f, 0f)
        for (side in floatArrayOf(-3.2f, 3.2f)) {
            val py = m.gy(20.4f, side)
            m.addBox(MatId.STONE_LIGHT, 20.4f, py - 0.16f, side, 1.55f, 4.35f, 1.55f, 0.86f, 0.85f, 0.82f, 0.45f, CustomWorldMat.FORTRESS_ASHLAR)
            m.addBox(MatId.STONE_LIGHT, 20.4f, py + 4.18f, side, 1.72f, 0.24f, 1.72f, 0.94f, 0.92f, 0.88f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            m.addWroughtIronLantern(20.4f, py + 4.46f, side, scale = 0.95f, warmTint = true)
            m.addHeraldicShield(21.22f, py + 2.35f, side, (PI * 0.5).toFloat(), 0.78f, 0.15f, 0.17f)
        }
        m.addBox(MatId.STONE_LIGHT, 20.4f, gyE + 3.65f, 0f, 1.15f, 1.05f, 6.6f, 0.84f, 0.83f, 0.80f, 0.45f, CustomWorldMat.FORTRESS_ASHLAR)
        // Overhead sculpted Iron Knight Helmet & Crossed Broadswords crest over East Bastion Gate!
        m.addSphere(MatId.CANVAS_COLOR, 20.4f, gyE + 5.10f, 0f, 0.44f, 0.50f, 0.46f, 5, 10, 0.84f, 0.88f, 0.94f, CustomWorldMat.SMELTER_IRON)
        m.addBeam(MatId.CANVAS_COLOR, 20.4f, gyE + 4.55f, -1.35f, 20.4f, gyE + 5.75f, 1.35f, 0.055f, 0.032f, 5, 0.88f, 0.91f, 0.96f, CustomWorldMat.SMELTER_IRON, capEnds = true)
        m.addBeam(MatId.CANVAS_COLOR, 20.4f, gyE + 4.55f, 1.35f, 20.4f, gyE + 5.75f, -1.35f, 0.055f, 0.032f, 5, 0.88f, 0.91f, 0.96f, CustomWorldMat.SMELTER_IRON, capEnds = true)

        for (gz in floatArrayOf(-16.4f, 16.4f)) {
            val gyG = m.gy(0f, gz)
            for (side in floatArrayOf(-3.2f, 3.2f)) {
                val py = m.gy(side, gz)
                m.addBox(MatId.STONE_LIGHT, side, py - 0.14f, gz, 1.35f, 3.65f, 1.35f, 0.86f, 0.85f, 0.82f, 0.45f, CustomWorldMat.FORTRESS_ASHLAR)
                m.addBox(MatId.STONE_LIGHT, side, py + 3.51f, gz, 1.50f, 0.22f, 1.50f, 0.94f, 0.92f, 0.88f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
                m.addWroughtIronLantern(side, py + 3.76f, gz, scale = 0.86f, warmTint = true)
            }
            m.addBeam(MatId.CANVAS_COLOR, -2.9f, gyG + 3.55f, gz, 0f, gyG + 4.35f, gz, 0.075f, 0.075f, 6, 0.24f, 0.26f, 0.30f, CustomWorldMat.SMELTER_IRON)
            m.addBeam(MatId.CANVAS_COLOR, 0f, gyG + 4.35f, gz, 2.9f, gyG + 3.55f, gz, 0.075f, 0.075f, 6, 0.24f, 0.26f, 0.30f, CustomWorldMat.SMELTER_IRON)
            m.addHeraldicShield(0f, gyG + 3.85f, gz + (if (gz > 0f) 0.16f else -0.16f), if (gz > 0f) 0f else PI.toFloat(), 0.78f, 0.15f, 0.17f)
        }
    }

    /** NW Hero Landmark: Octagonal Fortress-Stone Plate-Armor Keep + Ribbed Slate Dome + Twin Linked Blast Chimneys! */
    private fun buildOctagonalArmorKeep(m: ArsenalMeshBuilder) {
        val bx = -10.4f; val bz = -7.6f
        val by = m.gy(bx, bz)
        val drumR = 5.45f
        val drumH = 7.40f

        // Heavy battered octagonal fortress plinth + towering ashlar octagonal keep drum
        m.addCylinder(MatId.STONE_LIGHT, bx, by - 0.32f, bz, drumR + 0.72f, drumR + 0.18f, 1.35f, 8, 0.78f, 0.77f, 0.74f, CustomWorldMat.FORTRESS_PLINTH)
        m.addCylinder(MatId.STONE_LIGHT, bx, by + 1.02f, bz, drumR, drumR - 0.12f, drumH - 1.02f, 8, 0.86f, 0.85f, 0.82f, CustomWorldMat.FORTRESS_ASHLAR)
        // Mid-height carved limestone belt course & upper machicolated parapet cornice
        m.addCylinder(MatId.STONE_LIGHT, bx, by + 4.15f, bz, drumR + 0.22f, drumR + 0.22f, 0.28f, 8, 0.94f, 0.92f, 0.88f, CustomWorldMat.PALACE_LIMESTONE)
        m.addCylinder(MatId.STONE_LIGHT, bx, by + drumH - 0.20f, bz, drumR - 0.05f, drumR + 0.38f, 0.56f, 8, 0.92f, 0.90f, 0.86f, CustomWorldMat.PALACE_LIMESTONE)

        // 8 Crenellated Stone Battlement Merlons around the octagonal parapet crown + 4 Corner Stone Buttresses!
        for (i in 0 until 8) {
            val a = i * (PI / 4.0).toFloat() + (PI / 8.0).toFloat()
            val cs = cos(a); val sn = sin(a)
            val mx = bx + cs * (drumR + 0.10f); val mz = bz + sn * (drumR + 0.10f)
            m.addRotatedBox(MatId.STONE_LIGHT, mx, by + drumH + 0.34f, mz, 1.48f, 0.88f, 0.54f, -a + (PI * 0.5).toFloat(), 0.88f, 0.87f, 0.84f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
            if (i % 2 == 0) {
                // Heavy stepped Gothic stone buttress piers hugging the keep flanks
                val bpx = bx + cs * (drumR + 0.34f); val bpz = bz + sn * (drumR + 0.34f)
                m.addRotatedBox(MatId.STONE_LIGHT, bpx, by - 0.15f, bpz, 0.92f, 5.20f, 1.15f, -a, 0.82f, 0.81f, 0.78f, 0.45f, CustomWorldMat.FORTRESS_ASHLAR)
                m.addRotatedBox(MatId.STONE_LIGHT, bpx, by + 5.05f, bpz, 0.74f, 1.95f, 0.78f, -a, 0.90f, 0.89f, 0.85f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            }
        }

        // Ribbed Charcoal-Slate Octagonal Dome + Illuminated Clerestory Lantern + Gilded Knight Helm Finial!
        val domeY = by + drumH + 0.36f
        m.addCylinder(MatId.ROOF_SLATE, bx, domeY, bz, drumR - 0.15f, drumR * 0.62f, 2.35f, 8, 0.46f, 0.50f, 0.58f, CustomWorldMat.PALACE_MANSARD)
        m.addCylinder(MatId.ROOF_SLATE, bx, domeY + 2.35f, bz, drumR * 0.62f, 1.55f, 1.55f, 8, 0.42f, 0.46f, 0.54f, CustomWorldMat.PALACE_MANSARD)
        // Gilded iron ribs emphasizing the 8 octagonal dome ridges!
        for (i in 0 until 8) {
            val a = i * (PI / 4.0).toFloat()
            val cs = cos(a); val sn = sin(a)
            m.addBeam(MatId.CANVAS_COLOR, bx + cs * (drumR - 0.12f), domeY, bz + sn * (drumR - 0.12f), bx + cs * (drumR * 0.62f), domeY + 2.36f, bz + sn * (drumR * 0.62f), 0.075f, 0.065f, 5, 0.86f, 0.72f, 0.30f, CustomWorldMat.PALACE_GOLD)
            m.addBeam(MatId.CANVAS_COLOR, bx + cs * (drumR * 0.62f), domeY + 2.36f, bz + sn * (drumR * 0.62f), bx + cs * 1.55f, domeY + 3.90f, bz + sn * 1.55f, 0.065f, 0.055f, 5, 0.86f, 0.72f, 0.30f, CustomWorldMat.PALACE_GOLD)
        }
        // Octagonal Steel-and-Limestone Cupola Lantern + Giant Sculpted Gilded Knight's Armet Helm Spire!
        val lanY = domeY + 3.88f
        m.addCylinder(MatId.STONE_LIGHT, bx, lanY, bz, 1.52f, 1.52f, 1.35f, 8, 0.94f, 0.92f, 0.88f, CustomWorldMat.PALACE_LIMESTONE)
        m.addCone(MatId.ROOF_SLATE, bx, lanY + 1.34f, bz, 1.72f, 1.65f, 8, 0.44f, 0.48f, 0.56f, CustomWorldMat.PALACE_MANSARD)
        m.addSphere(MatId.CANVAS_COLOR, bx, lanY + 3.25f, bz, 0.54f, 0.62f, 0.56f, 5, 10, 0.92f, 0.76f, 0.28f, CustomWorldMat.PALACE_GOLD)
        m.addBeam(MatId.CANVAS_COLOR, bx, lanY + 3.80f, bz, bx, lanY + 5.10f, bz, 0.045f, 0.018f, 6, 0.96f, 0.80f, 0.32f, CustomWorldMat.PALACE_GOLD, capEnds = true)

        // Protruding South Portico Portal with Iron-Bound Oak Doors, Flanking Crimson Velvet Banners & Heraldic Shields!
        val pZ = bz + drumR + 0.35f
        m.addBox(MatId.STONE_LIGHT, bx, by - 0.10f, pZ, 3.65f, 3.85f, 1.65f, 0.90f, 0.88f, 0.84f, 0.45f, CustomWorldMat.FORTRESS_ASHLAR)
        m.addTaperedBox(MatId.ROOF_SLATE, bx, by + 3.74f, pZ, 4.10f, 1.95f, 2.85f, 0.45f, 1.15f, 0.44f, 0.48f, 0.56f, 0.6f, CustomWorldMat.PALACE_MANSARD)
        m.addBox(MatId.TIMBER_DARK, bx, by + 0.10f, pZ + 0.80f, 2.20f, 2.95f, 0.18f, 0.30f, 0.20f, 0.13f, 0.7f)
        for (side in floatArrayOf(-1f, 1f)) {
            m.addWroughtIronLantern(bx + side * 1.48f, by + 2.65f, pZ + 1.02f, scale = 0.78f, warmTint = true)
            m.addBox(MatId.CANVAS_COLOR, bx + side * 2.45f, by + 4.35f, bz + drumR + 0.08f, 0.74f, 2.20f, 0.06f, 0.78f, 0.15f, 0.17f, 0.8f, CustomWorldMat.RALLY_VELVET_DAMASK)
            m.addHeraldicShield(bx + side * 2.45f, by + 5.10f, bz + drumR + 0.14f, 0f, 0.78f, 0.15f, 0.17f)
        }

        // Photorealistic 6-Pane European Casement Windows with Wrought-Iron Forge Grilles on Cardinal Keep Faces!
        m.addCasementWindowZ(bx, by + 5.55f, bz + drumR - 0.08f, 1.44f, 1.56f, facingSouth = true, ironGrille = true, withShutters = false)
        m.addCasementWindowZ(bx, by + 5.55f, bz - drumR + 0.08f, 1.44f, 1.56f, facingSouth = false, ironGrille = true, withShutters = false)
        m.addCasementWindowX(bx + drumR - 0.08f, by + 2.50f, bz, 1.38f, 1.52f, facingEast = true, ironGrille = true)
        m.addCasementWindowX(bx + drumR - 0.08f, by + 5.55f, bz, 1.38f, 1.52f, facingEast = true, ironGrille = true)
        m.addCasementWindowX(bx - drumR + 0.08f, by + 5.55f, bz, 1.38f, 1.52f, facingEast = false, ironGrille = true)

        // Twin Industrial Brick Blast-Furnace Chimneys behind Keep West-North linked by an Overhead Riveted Iron Tie-Bridge!
        val c1X = bx - 5.9f; val c1Z = bz - 3.6f
        val c2X = bx - 3.0f; val c2Z = bz - 5.8f
        val cy1 = m.gy(c1X, c1Z); val cy2 = m.gy(c2X, c2Z)
        for (pair in arrayOf(floatArrayOf(c1X, cy1, c1Z), floatArrayOf(c2X, cy2, c2Z))) {
            m.addTaperedBox(MatId.CHIMNEY_BRICK, pair[0], pair[1] - 0.15f, pair[2], 2.05f, 2.05f, 1.24f, 1.24f, 10.6f, 0.88f, 0.80f, 0.74f, 0.45f, CustomWorldMat.SMELTER_BRICK)
            for (bh in floatArrayOf(4.2f, 7.2f, 9.8f)) {
                val bw = 2.02f - bh * 0.07f
                m.addBox(MatId.CANVAS_COLOR, pair[0], pair[1] + bh, pair[2], bw, 0.18f, bw, 0.22f, 0.24f, 0.28f, 0.85f, CustomWorldMat.SMELTER_IRON)
            }
            m.addBox(MatId.STONE_LIGHT, pair[0], pair[1] + 10.45f, pair[2], 1.56f, 0.28f, 1.56f, 0.94f, 0.92f, 0.88f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        }
        m.addBeam(MatId.CANVAS_COLOR, c1X, cy1 + 8.6f, c1Z, c2X, cy2 + 8.6f, c2Z, 0.14f, 0.14f, 6, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON)
        m.addShadowQuad(bx, bz, drumR + 2.2f, drumR + 2.2f, 0.56f)
    }

    /** SW Sector: Open-Arched Stone Hydraulic Trip-Hammer & Twin-Bellows Plate-Forging Bay + Sunken Octagonal Quenching Pool! */
    private fun buildTripHammerForgeBay(m: ArsenalMeshBuilder) {
        val sx = -10.8f; val sz = 7.8f
        val hw = 6.6f; val hd = 4.6f
        val sy = m.gy(sx, sz)
        val postH = 4.0f

        // Heavy rusticated stone foundry floor + 6 thick ashlar stone arcade pillars (NOT thin wooden shed posts!)
        m.addBox(MatId.STONE_LIGHT, sx, sy - 0.14f, sz, hw * 2f + 0.5f, 0.36f, hd * 2f + 0.5f, 0.82f, 0.81f, 0.78f, 0.45f, CustomWorldMat.FORTRESS_ASHLAR)
        for (px in floatArrayOf(sx - hw + 0.45f, sx, sx + hw - 0.45f)) {
            for (pz in floatArrayOf(sz - hd + 0.45f, sz + hd - 0.45f)) {
                m.addBox(MatId.STONE_LIGHT, px, sy + 0.22f, pz, 0.74f, postH, 0.74f, 0.86f, 0.85f, 0.82f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
                m.addBox(MatId.STONE_LIGHT, px, sy + postH + 0.10f, pz, 0.92f, 0.22f, 0.92f, 0.94f, 0.92f, 0.88f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            }
        }
        // Heavy crenellated stone lintel frieze + steep hipped charcoal-slate forge roof with vented smoke louver!
        val rY = sy + postH + 0.30f
        m.addBox(MatId.STONE_LIGHT, sx, rY - 0.34f, sz - hd + 0.45f, hw * 2f, 0.42f, 0.56f, 0.86f, 0.85f, 0.82f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
        m.addBox(MatId.STONE_LIGHT, sx, rY - 0.34f, sz + hd - 0.45f, hw * 2f, 0.42f, 0.56f, 0.86f, 0.85f, 0.82f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
        m.addTaperedBox(MatId.ROOF_SLATE, sx, rY, sz, hw * 2f + 1.2f, hd * 2f + 1.2f, hw * 1.15f, 2.2f, 2.75f, 0.44f, 0.48f, 0.56f, 0.55f, CustomWorldMat.PALACE_MANSARD)
        m.addBox(MatId.TIMBER_DARK, sx, rY + 2.60f, sz, hw * 1.05f, 0.88f, 1.85f, 0.26f, 0.24f, 0.24f, 0.7f)
        m.addTaperedBox(MatId.ROOF_SLATE, sx, rY + 3.45f, sz, hw * 1.18f, 2.35f, hw * 0.96f, 0.25f, 0.82f, 0.46f, 0.50f, 0.58f, 0.6f, CustomWorldMat.PALACE_MANSARD)

        // Massive Brick-and-Iron Double Plate-Heating Furnace Hearth (West End — molten glow strictly recessed in firebox!)
        val dy = sy + 0.22f
        val fx = sx - 4.4f; val fz = sz
        m.addBox(MatId.CHIMNEY_BRICK, fx, dy, fz, 2.65f, 2.35f, 3.65f, 0.90f, 0.82f, 0.76f, 0.5f, CustomWorldMat.SMELTER_BRICK)
        m.addBox(MatId.CANVAS_COLOR, fx + 1.32f, dy + 0.78f, fz - 0.65f, 0.14f, 0.96f, 1.05f, 1.0f, 0.60f, 0.16f, 0.9f, CustomWorldMat.SMELTER_MOLTEN)
        m.addBox(MatId.CANVAS_COLOR, fx + 1.32f, dy + 0.78f, fz + 0.65f, 0.14f, 0.96f, 1.05f, 1.0f, 0.62f, 0.18f, 0.9f, CustomWorldMat.SMELTER_MOLTEN)
        m.addTaperedBox(MatId.CHIMNEY_BRICK, fx - 0.15f, dy + 2.35f, fz, 2.25f, 3.15f, 1.15f, 1.15f, 2.40f, 0.88f, 0.80f, 0.74f, 0.5f, CustomWorldMat.SMELTER_BRICK)
        m.addBox(MatId.CHIMNEY_BRICK, fx - 0.15f, dy + 4.75f, fz, 1.14f, 4.45f, 1.14f, 0.88f, 0.80f, 0.74f, 0.5f, CustomWorldMat.SMELTER_BRICK)
        m.addBox(MatId.STONE_LIGHT, fx - 0.15f, dy + 9.20f, fz, 1.38f, 0.24f, 1.38f, 0.94f, 0.92f, 0.88f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)

        // Iconic Mechanical Helve Trip-Hammer Rig (massive oak lever beam + forged iron hammerhead poised over glowing anvil!)
        val thx = sx - 0.4f; val thz = sz - 1.35f
        m.addBox(MatId.TIMBER_DARK, thx - 1.35f, dy, thz, 0.52f, 2.05f, 1.25f, 0.36f, 0.23f, 0.14f, 0.7f)
        m.addBeam(MatId.TIMBER_BARN, thx - 1.75f, dy + 1.80f, thz, thx + 1.45f, dy + 1.36f, thz, 0.18f, 0.15f, 6, 0.52f, 0.35f, 0.20f, capEnds = true)
        m.addBox(MatId.CANVAS_COLOR, thx + 1.28f, dy + 1.05f, thz, 0.46f, 0.62f, 0.40f, 0.28f, 0.30f, 0.35f, 0.85f, CustomWorldMat.SMELTER_IRON)
        m.addHornedAnvilOnStump(thx + 1.28f, dy, thz, glowingWorkpiece = true)
        // Second Hand-Forging Horned Anvil + Armor Shaping Stake in front
        m.addHornedAnvilOnStump(sx + 0.65f, dy, sz + 1.75f, glowingWorkpiece = true)

        // Sunken Octagonal Stone Quenching Basin (live animated water!) on East end of forge bay
        val qx = sx + 4.35f; val qz = sz + 0.2f
        m.addCylinder(MatId.STONE_LIGHT, qx, dy, qz, 1.62f, 1.56f, 0.76f, 8, 0.86f, 0.85f, 0.82f, CustomWorldMat.FORTRESS_ASHLAR)
        m.addWaterQuad(qx, dy + 0.68f, qz, 1.08f, 1.08f)
        m.addShadowQuad(sx, sz, hw + 1.2f, hd + 1.2f, 0.50f)
    }

    /** NE Sector: Curved Semicircular Classical Limestone Colonnade ("Hall of Knights") + 5 Gleaming Plate Armor Stands! */
    private fun buildCurvedHallOfKnights(m: ArsenalMeshBuilder) {
        val cx = 10.6f; val cz = -7.6f
        val py = m.gy(cx, cz)

        // Stepped Circular Limestone Exhibition Dais + Royal Crimson Velvet Carpet!
        m.addCylinder(MatId.STONE_LIGHT, cx, py - 0.14f, cz, 6.25f, 6.05f, 0.44f, 16, 0.90f, 0.88f, 0.84f, CustomWorldMat.PALACE_LIMESTONE)
        m.addCylinder(MatId.STONE_LIGHT, cx, py + 0.30f, cz, 5.55f, 5.45f, 0.22f, 16, 0.95f, 0.93f, 0.89f, CustomWorldMat.PALACE_LIMESTONE)
        m.addCylinder(MatId.CANVAS_COLOR, cx, py + 0.52f, cz, 4.65f, 4.65f, 0.05f, 16, 0.76f, 0.15f, 0.18f, CustomWorldMat.RALLY_VELVET_DAMASK)

        // Curved Back Semicircular Colonnade Arc (7 fluted limestone columns + curved dark-slate half-ring cornice!)
        val colR = 5.15f
        val colH = 4.25f
        val colBaseY = py + 0.52f
        for (i in 0..6) {
            // Semicircle from West-South (-15 deg) around North (-90 deg) to East-South (-165 deg)
            val ang = (-PI * 0.92 + i * (PI * 0.84 / 6.0)).toFloat()
            val px = cx + cos(ang) * colR
            val pz = cz + sin(ang) * colR
            m.addCylinder(MatId.STONE_LIGHT, px, colBaseY, pz, 0.34f, 0.28f, colH, 10, 0.95f, 0.93f, 0.89f, CustomWorldMat.PALACE_LIMESTONE)
            m.addBox(MatId.STONE_LIGHT, px, colBaseY + colH, pz, 0.78f, 0.22f, 0.78f, 0.96f, 0.94f, 0.90f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            // Link adjacent column capitals with curved stone entablature beam + slate parapet roof!
            if (i > 0) {
                val prevA = (-PI * 0.92 + (i - 1) * (PI * 0.84 / 6.0)).toFloat()
                val p0x = cx + cos(prevA) * colR; val p0z = cz + sin(prevA) * colR
                val midX = (p0x + px) * 0.5f; val midZ = (p0z + pz) * 0.5f
                m.addBeam(MatId.STONE_LIGHT, p0x, colBaseY + colH + 0.28f, p0z, px, colBaseY + colH + 0.28f, pz, 0.34f, 0.34f, 6, 0.92f, 0.90f, 0.86f, CustomWorldMat.PALACE_LIMESTONE, capEnds = true)
                m.addBeam(MatId.ROOF_SLATE, p0x, colBaseY + colH + 0.78f, p0z, px, colBaseY + colH + 0.78f, pz, 0.48f, 0.48f, 6, 0.44f, 0.48f, 0.56f, CustomWorldMat.PALACE_MANSARD, capEnds = true)
                // Heraldic Knight Shield mounted between every column bay!
                m.addHeraldicShield(midX, colBaseY + 2.45f, midZ, -((prevA + ang) * 0.5f) - (PI * 0.5).toFloat(), if (i % 2 == 0) 0.78f else 0.16f, if (i % 2 == 0) 0.15f else 0.30f, if (i % 2 == 0) 0.17f else 0.66f)
            }
        }
        // Central Scalloped Charcoal-Slate Half-Dome Canopy rising above the Hall of Knights!
        m.addCylinder(MatId.ROOF_SLATE, cx, colBaseY + colH + 0.55f, cz - 1.25f, 3.65f, 1.35f, 2.25f, 10, 0.46f, 0.50f, 0.58f, CustomWorldMat.PALACE_MANSARD)
        m.addCone(MatId.CANVAS_COLOR, cx, colBaseY + colH + 2.78f, cz - 1.25f, 0.52f, 1.15f, 8, 0.94f, 0.78f, 0.30f, CustomWorldMat.PALACE_GOLD)

        // 5 Gleaming Full-Plate Knight Armor Stands arranged in a heroic fan facing the central courtyard!
        val plumes = arrayOf(
            floatArrayOf(0.84f, 0.16f, 0.18f),
            floatArrayOf(0.18f, 0.36f, 0.78f),
            floatArrayOf(0.96f, 0.78f, 0.22f),
            floatArrayOf(0.18f, 0.56f, 0.30f),
            floatArrayOf(0.95f, 0.94f, 0.92f)
        )
        for (k in 0..4) {
            val a = (-PI * 0.80 + k * (PI * 0.60 / 4.0)).toFloat()
            val sx = cx + cos(a) * 3.15f
            val sz = cz + sin(a) * 3.15f
            val p = plumes[k]
            m.addFullPlateArmorStand(sx, colBaseY + 0.04f, sz, facingYaw = 0f, plumeR = p[0], plumeG = p[1], plumeB = p[2], gildedTrim = true)
        }
        // Hero Master-Crafted Gilded Royal Captain Armor Stand elevated on center marble plinth!
        m.addCylinder(MatId.STONE_LIGHT, cx, colBaseY + 0.04f, cz + 0.45f, 0.88f, 0.78f, 0.52f, 8, 0.96f, 0.94f, 0.90f, CustomWorldMat.PALACE_LIMESTONE)
        m.addFullPlateArmorStand(cx, colBaseY + 0.56f, cz + 0.45f, facingYaw = 0f, plumeR = 0.86f, plumeG = 0.14f, plumeB = 0.16f, gildedTrim = true)
        m.addShadowQuad(cx, cz, 6.8f, 6.8f, 0.48f)
    }

    private fun buildArmorWagonAndLivingOaks(m: ArsenalMeshBuilder) {
        // Authentic 4-Wheeled Spoked European Armor Transport Wagon (SE Yard)
        val wx = 10.6f; val wz = 8.4f
        val deckY = m.addEuropeanCargoWagonChassis(wx, wz, blanketR = 0.76f, blanketG = 0.15f, blanketB = 0.18f)
        m.addBox(MatId.TIMBER_BARN, wx - 1.15f, deckY, wz - 0.32f, 1.05f, 0.62f, 0.72f, 0.68f, 0.49f, 0.30f, 0.7f)
        m.addBox(MatId.CANVAS_COLOR, wx - 1.15f, deckY + 0.26f, wz - 0.32f, 1.08f, 0.09f, 0.75f, 0.24f, 0.26f, 0.30f, 0.8f, CustomWorldMat.SMELTER_IRON)
        m.addFullPlateArmorStand(wx + 0.12f, deckY, wz, facingYaw = 0.25f, plumeR = 0.84f, plumeG = 0.16f, plumeB = 0.18f, gildedTrim = true)
        m.addHeraldicShield(wx - 0.55f, deckY + 0.04f, wz + 0.58f, 0.15f, 0.78f, 0.16f, 0.18f)
        m.addHeraldicShield(wx - 1.25f, deckY + 0.04f, wz + 0.58f, -0.10f, 0.18f, 0.32f, 0.66f)

        // 4 Living Alpha-Cutout Oak Trees framing the fortress corners (ZERO clay spheres!)
        m.addLivingOakTree(-17.4f, -13.6f, scale = 0.88f, seed = 101)
        m.addLivingOakTree(17.4f, -13.4f, scale = 0.90f, seed = 202)
        m.addLivingOakTree(17.2f, 13.4f, scale = 0.92f, seed = 303)
        m.addLivingOakTree(-17.2f, 13.6f, scale = 0.86f, seed = 404)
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
        // 3 Master Plate Smiths hammering steel at the SW Trip-Hammer Bay & Quenching Pool
        ArmorWorkerActor(ArmorWorkerRole.ARMOR_SMITH, -11.4f, 6.2f, 0.20f, 0.74f, 0.22f, 0.20f, 0.2f, 0),
        ArmorWorkerActor(ArmorWorkerRole.ARMOR_SMITH, -10.2f, 10.6f, 3.14f, 0.32f, 0.36f, 0.46f, 1.4f, 0),
        ArmorWorkerActor(ArmorWorkerRole.ARMOR_SMITH, -6.4f, 9.6f, 3.14f, 0.62f, 0.34f, 0.24f, 2.7f, 0),
        // 3 Plate Polishers inspecting the 6 Knight Armor Stands in the Curved Hall of Knights & Keep Portal
        ArmorWorkerActor(ArmorWorkerRole.PLATE_POLISHER, 8.2f, -3.4f, 2.70f, 0.78f, 0.18f, 0.20f, 0.6f, 0),
        ArmorWorkerActor(ArmorWorkerRole.PLATE_POLISHER, 13.0f, -3.4f, -2.70f, 0.24f, 0.36f, 0.62f, 2.1f, 0),
        ArmorWorkerActor(ArmorWorkerRole.PLATE_POLISHER, -7.8f, -0.4f, 3.14f, 0.82f, 0.74f, 0.58f, 3.4f, 0),
        // 2 Armor Porters patrolling cleanly across the open central cobblestone plaza
        ArmorWorkerActor(ArmorWorkerRole.ARMOR_PORTER, 0f, 0f, 0f, 0.72f, 0.20f, 0.22f, 0.0f, 0),
        ArmorWorkerActor(ArmorWorkerRole.ARMOR_PORTER, 0f, 0f, 0f, 0.36f, 0.46f, 0.58f, 2.4f, 1)
    )
}
