package com.example.anno3d

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class SanctuaryClergyRole { HIGH_PRIEST, ACOLYTE, PILGRIM_STROLLER }

data class SanctuaryClergyActor(
    val role: SanctuaryClergyRole,
    val homeLx: Float,
    val homeLz: Float,
    val faceYaw: Float,
    val vestmentR: Float,
    val vestmentG: Float,
    val vestmentB: Float,
    val phaseOffset: Float,
    val loopIndex: Int
)

data class SanctuaryClergyUnitMesh(
    val bodyVerts: FloatArray,
    val coatVerts: FloatArray,
    val propVerts: FloatArray
)

/**
 * Anno 1800 Grand Imperial Sanctuary ("아노 성소")
 * Sited on the serene East-Northeast Sacred Plateau (x = 270, z = -144), strictly inside the Royal Citadel Wall
 * between the NE Lavender Meadow, East Botanical Flower Garden, and shimmering Emerald Lake.
 *
 * 100% Distinct Cruciform Gothic-Byzantine White-Marble Sanctuary Basilica:
 * - Cruciform Nave + West/East Transepts + Semicircular Northern Apse with 8 arched Gothic flying buttresses
 *   and marble pinnacles (completely unique silhouette from Town Hall, University & Research Institute!).
 * - Monumental South Facade featuring a 12-petal jewel-toned Stained-Glass Rose Window, stepped Gothic arch portal,
 *   and Twin Slender Azure-Spired Bell Towers with hanging cast-bronze Sanctuary Bells (~18.4m raw -> ~14.35u scaled,
 *   harmoniously below Town Hall's 23.3u!).
 * - Central Octagonal Crossing Lantern Cupola with gilded radiant sunburst crest.
 * - West Marble Cloister Meditation Garden with live-water Blessing Pool & gilded chalice spout.
 * - East 8-Columned Circular Marble Reliquary Monopteros Pavilion & 3-Bell Stone Chime Wall.
 * - Forecourt 12-Ray Golden Sunburst Mosaic Medallion, Triple-Arched South Pilgrim Gate, 6 living alpha-cutout
 *   Sacred Cypress & Sanctuary Oak trees, and 8 animated clergy & pilgrims with zero-stretch skeletal animation.
 */
object WorldSanctuaryBuilder {

    fun buildSanctuary(): WorldArsenalMeshData {
        val m = ArsenalMeshBuilder(WorldGeography.SANCTUARY_X, WorldGeography.SANCTUARY_Z)
        buildSacredCourtyardAndSunburstPlaza(m)
        buildCruciformMarbleBasilicaAndRoseWindow(m)
        buildWestCloisterAndBlessingPool(m)
        buildEastReliquaryPavilionAndChimeWall(m)
        buildPilgrimGatewayVotivesAndSacredTrees(m)
        return m.build()
    }

    private fun buildSacredCourtyardAndSunburstPlaza(m: ArsenalMeshBuilder) {
        val hw = 22.5f
        val hd = 18.0f

        // Luminous pale alabaster-marble sacred terrace paving
        m.addTerrainPavingQuad(
            MatId.STONE_LIGHT,
            -hw, -hd, hw, hd,
            yOffset = 0.05f, uvScale = 0.24f,
            r = 0.94f, g = 0.93f, b = 0.90f,
            custom = CustomWorldMat.MARKET_COBBLESTONE,
            subX = 8, subZ = 6
        )
        // Broad central royal-blue & ivory ceremonial pilgrimage runner leading from South Gate to Basilica steps
        m.addTerrainPavingQuad(
            MatId.STONE_LIGHT,
            -3.4f, 0.2f, 3.4f, hd - 0.5f,
            yOffset = 0.085f, uvScale = 0.28f,
            r = 0.98f, g = 0.96f, b = 0.92f,
            custom = CustomWorldMat.PALACE_LIMESTONE,
            subX = 2, subZ = 5
        )
        // East-West Sacred Cloister Cross-Walkway connecting West Cloister to East Reliquary Pavilion
        m.addTerrainPavingQuad(
            MatId.STONE_LIGHT,
            -hw + 0.8f, 6.2f, hw - 0.8f, 9.6f,
            yOffset = 0.08f, uvScale = 0.26f,
            r = 0.96f, g = 0.94f, b = 0.89f,
            custom = CustomWorldMat.PALACE_LIMESTONE,
            subX = 8, subZ = 2
        )

        // Forecourt 12-Ray Golden Sunburst Mosaic Medallion centered at (0, +8.0)
        val mx = 0.0f
        val mz = 8.0f
        val my = m.gy(mx, mz) + 0.11f
        m.addDisk(MatId.STONE_LIGHT, mx, my, mz, 3.55f, 20, 0f, 1f, 0f, 0.98f, 0.97f, 0.93f, CustomWorldMat.PALACE_LIMESTONE)
        m.addDisk(MatId.CANVAS_COLOR, mx, my + 0.02f, mz, 3.05f, 20, 0f, 1f, 0f, 0.16f, 0.30f, 0.56f, CustomWorldMat.PALACE_MANSARD)
        m.addDisk(MatId.CANVAS_COLOR, mx, my + 0.04f, mz, 1.32f, 16, 0f, 1f, 0f, 0.95f, 0.80f, 0.30f, CustomWorldMat.PALACE_GOLD)
        for (i in 0 until 12) {
            val a = i * (2f * PI.toFloat() / 12f)
            val rIn = 1.25f
            val rOut = if (i % 2 == 0) 2.95f else 2.35f
            m.addBeam(
                MatId.CANVAS_COLOR,
                mx + cos(a) * rIn, my + 0.045f, mz + sin(a) * rIn,
                mx + cos(a) * rOut, my + 0.045f, mz + sin(a) * rOut,
                0.085f, 0.035f, 4, 0.96f, 0.82f, 0.32f, CustomWorldMat.PALACE_GOLD
            )
        }

        // White marble perimeter balustrade walls with wide West, East & South Pilgrim Gate openings
        fun marbleBalustradeX(x0: Float, x1: Float, zPos: Float) {
            val cx = (x0 + x1) * 0.5f
            val w = kotlin.math.abs(x1 - x0)
            val y = m.gy(cx, zPos)
            m.addBox(MatId.STONE_LIGHT, cx, y - 0.10f, zPos, w, 0.58f, 0.52f, 0.95f, 0.94f, 0.90f, 0.45f, CustomWorldMat.PALACE_LIMESTONE)
            m.addBox(MatId.STONE_LIGHT, cx, y + 0.96f, zPos, w + 0.10f, 0.22f, 0.60f, 0.98f, 0.97f, 0.93f, 0.45f, CustomWorldMat.PALACE_LIMESTONE)
            val count = (w / 1.35f).toInt().coerceAtLeast(2)
            for (k in 0..count) {
                val bx = x0 + (x1 - x0) * (k.toFloat() / count)
                val by = m.gy(bx, zPos)
                m.addCylinder(MatId.STONE_LIGHT, bx, by + 0.46f, zPos, 0.11f, 0.09f, 0.52f, 6, 0.97f, 0.96f, 0.92f, CustomWorldMat.PALACE_LIMESTONE)
            }
        }
        fun marbleBalustradeZ(z0: Float, z1: Float, xPos: Float) {
            val cz = (z0 + z1) * 0.5f
            val d = kotlin.math.abs(z1 - z0)
            val y = m.gy(xPos, cz)
            m.addBox(MatId.STONE_LIGHT, xPos, y - 0.10f, cz, 0.52f, 0.58f, d, 0.95f, 0.94f, 0.90f, 0.45f, CustomWorldMat.PALACE_LIMESTONE)
            m.addBox(MatId.STONE_LIGHT, xPos, y + 0.96f, cz, 0.60f, 0.22f, d + 0.10f, 0.98f, 0.97f, 0.93f, 0.45f, CustomWorldMat.PALACE_LIMESTONE)
            val count = (d / 1.35f).toInt().coerceAtLeast(2)
            for (k in 0..count) {
                val bz = z0 + (z1 - z0) * (k.toFloat() / count)
                val by = m.gy(xPos, bz)
                m.addCylinder(MatId.STONE_LIGHT, xPos, by + 0.46f, bz, 0.11f, 0.09f, 0.52f, 6, 0.97f, 0.96f, 0.92f, CustomWorldMat.PALACE_LIMESTONE)
            }
        }
        // North wall (continuous)
        marbleBalustradeX(-hw + 0.8f, hw - 0.8f, -hd + 0.35f)
        // South wall (wide central ceremonial gate gap [-4.6, +4.6])
        marbleBalustradeX(-hw + 0.8f, -4.6f, hd - 0.35f)
        marbleBalustradeX(4.6f, hw - 0.8f, hd - 0.35f)
        // West & East walls (pilgrim road gaps at z ∈ [5.4, 10.4])
        marbleBalustradeZ(-hd + 0.8f, 5.4f, -hw + 0.35f)
        marbleBalustradeZ(10.4f, hd - 0.8f, -hw + 0.35f)
        marbleBalustradeZ(-hd + 0.8f, 5.4f, hw - 0.35f)
        marbleBalustradeZ(10.4f, hd - 0.8f, hw - 0.35f)

        // 4 Corner Sculpted White-Marble Sanctuary Obelisks crowned with gilded spheres
        for (sx in floatArrayOf(-hw + 0.55f, hw - 0.55f)) {
            for (sz in floatArrayOf(-hd + 0.55f, hd - 0.55f)) {
                val py = m.gy(sx, sz)
                m.addBox(MatId.STONE_LIGHT, sx, py - 0.10f, sz, 1.25f, 1.35f, 1.25f, 0.97f, 0.96f, 0.92f, 0.45f, CustomWorldMat.PALACE_LIMESTONE)
                m.addTaperedBox(MatId.STONE_LIGHT, sx, py + 1.25f, sz, 0.72f, 0.72f, 0.36f, 0.36f, 2.35f, 0.99f, 0.98f, 0.94f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
                m.addCone(MatId.CANVAS_COLOR, sx, py + 3.60f, sz, 0.28f, 0.55f, 4, 0.96f, 0.82f, 0.32f, CustomWorldMat.PALACE_GOLD)
                m.addSphere(MatId.CANVAS_COLOR, sx, py + 4.24f, sz, 0.16f, 0.16f, 0.16f, 4, 6, 0.98f, 0.85f, 0.34f, CustomWorldMat.PALACE_GOLD)
            }
        }
    }

    /**
     * CENTERPIECE: Cruciform White-Marble Gothic-Byzantine Sanctuary Basilica!
     * - Latin-Cross Nave + West/East Transepts + Semicircular Northern Apse
     * - 8 Arched Gothic Flying Buttresses with slender pinnacles
     * - 12-Petal Jewel-Toned Stained-Glass Rose Window on the South Gable
     * - Twin Azure-Spired Bell Towers with visible hanging bronze Sanctuary Bells (~18.4m raw -> ~14.35u scaled!)
     * - Central Crossing Octagonal Lantern Cupola with gilded sunburst halo
     */
    private fun buildCruciformMarbleBasilicaAndRoseWindow(m: ArsenalMeshBuilder) {
        val cx = 0.0f
        val cz = -6.0f
        val y0 = m.gy(cx, cz)
        val plinthH = 1.05f
        val naveW = 9.4f
        val naveD = 14.8f
        val naveH = 8.4f
        val roofY = y0 + plinthH + naveH

        // Broad stepped alabaster foundation plinth & grand ceremonial front stairs
        m.addBox(MatId.STONE_LIGHT, cx, y0 - 0.25f, cz, naveW + 2.2f, plinthH + 0.25f, naveD + 1.4f, 0.92f, 0.91f, 0.87f, 0.45f, CustomWorldMat.PALACE_LIMESTONE)
        for (st in 0..4) {
            val sy = y0 + st * 0.21f
            val sz = cz + naveD * 0.5f + 2.60f - st * 0.46f
            m.addBox(MatId.STONE_LIGHT, cx, sy, sz, 8.8f - st * 0.28f, 0.23f, 0.54f, 0.98f, 0.97f, 0.93f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        }

        // 1. MAIN NAVE (North-South axis) + steeply pitched royal-azure gothic slate roof + gilded ridge crest
        m.addBox(MatId.STONE_LIGHT, cx, y0 + plinthH, cz, naveW, naveH, naveD, 0.98f, 0.97f, 0.93f, 0.36f, CustomWorldMat.PALACE_LIMESTONE)
        // Carved marble belt course & crowning gothic cornice
        m.addBox(MatId.STONE_LIGHT, cx, y0 + plinthH + 4.10f, cz, naveW + 0.38f, 0.26f, naveD + 0.38f, 0.99f, 0.98f, 0.94f, 0.45f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.STONE_LIGHT, cx, roofY - 0.28f, cz, naveW + 0.56f, 0.36f, naveD + 0.56f, 0.99f, 0.98f, 0.95f, 0.45f, CustomWorldMat.PALACE_LIMESTONE)
        m.addTaperedBox(MatId.ROOF_SLATE, cx, roofY, cz, naveW + 0.7f, naveD + 0.4f, 0.32f, naveD + 0.2f, 3.65f, 0.16f, 0.30f, 0.54f, 0.45f, CustomWorldMat.PALACE_MANSARD)
        m.addBox(MatId.CANVAS_COLOR, cx, roofY + 3.62f, cz, 0.26f, 0.32f, naveD + 0.2f, 0.96f, 0.82f, 0.30f, 0.6f, CustomWorldMat.PALACE_GOLD)

        // 2. WEST & EAST CRUCIFORM TRANSEPTS (at z = cz - 1.4) giving unmistakable Latin-Cross cathedral footprint!
        val transZ = cz - 1.4f
        val transW = 19.6f
        val transD = 6.4f
        val transH = 7.65f
        val transRoofY = y0 + plinthH + transH
        m.addBox(MatId.STONE_LIGHT, cx, y0 - 0.25f, transZ, transW + 1.2f, plinthH + 0.25f, transD + 1.2f, 0.92f, 0.91f, 0.87f, 0.45f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.STONE_LIGHT, cx, y0 + plinthH, transZ, transW, transH, transD, 0.98f, 0.97f, 0.93f, 0.36f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.STONE_LIGHT, cx, transRoofY - 0.26f, transZ, transW + 0.50f, 0.32f, transD + 0.50f, 0.99f, 0.98f, 0.95f, 0.45f, CustomWorldMat.PALACE_LIMESTONE)
        m.addTaperedBox(MatId.ROOF_SLATE, cx, transRoofY, transZ, transW + 0.6f, transD + 0.6f, transW + 0.2f, 0.32f, 3.15f, 0.16f, 0.30f, 0.54f, 0.45f, CustomWorldMat.PALACE_MANSARD)
        m.addBox(MatId.CANVAS_COLOR, cx, transRoofY + 3.12f, transZ, transW + 0.2f, 0.28f, 0.24f, 0.96f, 0.82f, 0.30f, 0.6f, CustomWorldMat.PALACE_GOLD)
        // Transept end stained-glass lancet triplets & golden finials on West & East gable walls
        for (side in floatArrayOf(-1f, 1f)) {
            val endX = side * (transW * 0.5f + 0.08f)
            for (dz in floatArrayOf(-1.65f, 0.0f, 1.65f)) {
                val lh = if (dz == 0f) 4.10f else 3.25f
                m.addBox(MatId.STONE_LIGHT, endX, y0 + plinthH + 1.50f, transZ + dz, 0.20f, lh + 0.36f, 1.05f, 0.99f, 0.98f, 0.94f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
                m.addBox(MatId.CANVAS_COLOR, endX + side * 0.06f, y0 + plinthH + 1.66f, transZ + dz, 0.14f, lh, 0.72f, 0.22f, 0.48f, 0.86f, 0.6f, CustomWorldMat.NONE)
                m.addBox(MatId.CANVAS_COLOR, endX + side * 0.08f, y0 + plinthH + 1.66f + lh * 0.62f, transZ + dz, 0.12f, lh * 0.30f, 0.54f, 0.92f, 0.72f, 0.24f, 0.6f, CustomWorldMat.NONE)
            }
            // Gilded gable cross at top of each transept peak
            m.addBeam(MatId.CANVAS_COLOR, side * (transW * 0.5f), transRoofY + 3.15f, transZ, side * (transW * 0.5f), transRoofY + 4.45f, transZ, 0.055f, 0.045f, 5, 0.98f, 0.84f, 0.32f, CustomWorldMat.PALACE_GOLD)
            m.addBeam(MatId.CANVAS_COLOR, side * (transW * 0.5f), transRoofY + 3.92f, transZ - 0.38f, side * (transW * 0.5f), transRoofY + 3.92f, transZ + 0.38f, 0.045f, 0.045f, 4, 0.98f, 0.84f, 0.32f, CustomWorldMat.PALACE_GOLD)
        }

        // 3. SEMICIRCULAR NORTHERN APSE CHAPEL & HALF-CONICAL AZURE APSE ROOF
        val apseZ = cz - naveD * 0.5f
        m.addCylinder(MatId.STONE_LIGHT, cx, y0 - 0.20f, apseZ, 4.10f, 4.10f, plinthH + 0.20f, 12, 0.92f, 0.91f, 0.87f, CustomWorldMat.PALACE_LIMESTONE)
        m.addCylinder(MatId.STONE_LIGHT, cx, y0 + plinthH, apseZ, 3.80f, 3.76f, 6.85f, 12, 0.98f, 0.97f, 0.93f, CustomWorldMat.PALACE_LIMESTONE)
        m.addCone(MatId.ROOF_SLATE, cx, y0 + plinthH + 6.80f, apseZ, 4.10f, 3.10f, 12, 0.16f, 0.30f, 0.54f, CustomWorldMat.PALACE_MANSARD)
        m.addSphere(MatId.CANVAS_COLOR, cx, y0 + plinthH + 9.95f, apseZ, 0.24f, 0.24f, 0.24f, 4, 6, 0.98f, 0.84f, 0.32f, CustomWorldMat.PALACE_GOLD)

        // 4. EIGHT ARCHED GOTHIC FLYING BUTTRESSES WITH SLENDER MARBLE PINNACLES (4 West + 4 East!)
        for (side in floatArrayOf(-1f, 1f)) {
            for (bz in floatArrayOf(cz + 4.4f, cz + 1.8f, cz - 5.2f, cz - 6.8f)) {
                val outerX = side * (naveW * 0.5f + 2.25f)
                val innerX = side * (naveW * 0.5f - 0.10f)
                val by = m.gy(outerX, bz)
                // Outer vertical buttress pier
                m.addBox(MatId.STONE_LIGHT, outerX, by - 0.15f, bz, 0.88f, 6.35f, 0.92f, 0.96f, 0.95f, 0.91f, 0.45f, CustomWorldMat.PALACE_LIMESTONE)
                // Slender Gothic needle pinnacle crowning the pier
                m.addTaperedBox(MatId.STONE_LIGHT, outerX, by + 6.20f, bz, 0.62f, 0.62f, 0.18f, 0.18f, 2.20f, 0.99f, 0.98f, 0.95f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
                m.addSphere(MatId.CANVAS_COLOR, outerX, by + 8.48f, bz, 0.13f, 0.13f, 0.13f, 4, 5, 0.96f, 0.82f, 0.32f, CustomWorldMat.PALACE_GOLD)
                // Two sweeping stone flyer-arch struts leaping from the pier up into the nave clerestory wall!
                m.addBeam(MatId.STONE_LIGHT, outerX, by + 4.25f, bz, innerX, y0 + plinthH + 6.45f, bz, 0.24f, 0.22f, 5, 0.97f, 0.96f, 0.92f, CustomWorldMat.PALACE_LIMESTONE)
                m.addBeam(MatId.STONE_LIGHT, outerX, by + 5.75f, bz, innerX, y0 + plinthH + 7.95f, bz, 0.22f, 0.20f, 5, 0.98f, 0.97f, 0.93f, CustomWorldMat.PALACE_LIMESTONE)
            }
            // Stained-glass lancet windows along the nave side walls between buttresses
            for (wz in floatArrayOf(cz + 3.1f, cz - 6.0f)) {
                val wx = side * (naveW * 0.5f + 0.08f)
                m.addBox(MatId.STONE_LIGHT, wx, y0 + plinthH + 2.15f, wz, 0.20f, 4.30f, 1.35f, 0.99f, 0.98f, 0.94f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
                m.addBox(MatId.CANVAS_COLOR, wx + side * 0.05f, y0 + plinthH + 2.35f, wz, 0.14f, 3.85f, 0.95f, 0.20f, 0.44f, 0.84f, 0.6f, CustomWorldMat.NONE)
            }
        }

        // 5. ICONIC SOUTH GOTHIC FACADE: STEPPED ARCH PORTAL + 12-PETAL JEWEL STAINED-GLASS ROSE WINDOW!
        val frontZ = cz + naveD * 0.5f
        // Recessed pointed-arch triple marble portal frame + gleaming gilded bronze Sanctuary Doors
        m.addBox(MatId.STONE_LIGHT, cx, y0 + plinthH, frontZ + 0.30f, 4.90f, 4.35f, 0.62f, 0.98f, 0.97f, 0.93f, 0.45f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.STONE_LIGHT, cx, y0 + plinthH + 4.32f, frontZ + 0.36f, 5.20f, 0.38f, 0.72f, 0.99f, 0.98f, 0.94f, 0.45f, CustomWorldMat.PALACE_LIMESTONE)
        // Triangular Gothic wimperg gable crowning the entrance portal
        for (tier in 0..4) {
            val t = tier / 4f
            m.addBox(MatId.STONE_LIGHT, cx, y0 + plinthH + 4.65f + tier * 0.30f, frontZ + 0.36f, 4.4f * (1f - t * 0.82f), 0.34f, 0.56f, 0.99f, 0.98f, 0.94f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        }
        // Double carved bronze-and-gold Sanctuary entrance doors
        m.addBox(MatId.TIMBER_DARK, cx, y0 + plinthH, frontZ + 0.60f, 2.85f, 3.65f, 0.16f, 0.36f, 0.24f, 0.14f, 0.65f)
        m.addBox(MatId.CANVAS_COLOR, cx, y0 + plinthH + 0.10f, frontZ + 0.69f, 0.14f, 3.45f, 0.08f, 0.94f, 0.79f, 0.30f, 0.6f, CustomWorldMat.PALACE_GOLD)
        for (dx in floatArrayOf(-0.68f, 0.68f)) {
            m.addBox(MatId.CANVAS_COLOR, cx + dx, y0 + plinthH + 1.80f, frontZ + 0.69f, 0.92f, 2.55f, 0.06f, 0.84f, 0.68f, 0.26f, 0.6f, CustomWorldMat.PALACE_GOLD)
        }

        // MONUMENTAL 12-PETAL JEWEL-TONED STAINED-GLASS ROSE WINDOW (centered high above portal at y = roofY - 1.15)
        val roseY = y0 + plinthH + 7.25f
        val roseZ = frontZ + 0.20f
        // Outer sculpted marble stone wheel frame
        m.addDisk(MatId.STONE_LIGHT, cx, roseY, roseZ, 2.38f, 18, 0f, 0f, 1f, 0.99f, 0.98f, 0.94f, CustomWorldMat.PALACE_LIMESTONE)
        // Deep sapphire stained-glass backing disc (clean glass — NEVER SMELTER_MOLTEN!)
        m.addDisk(MatId.CANVAS_COLOR, cx, roseY, roseZ + 0.05f, 2.02f, 18, 0f, 0f, 1f, 0.16f, 0.34f, 0.78f, CustomWorldMat.NONE)
        // 12 Radiant Jewel-Toned Stained-Glass Petals (alternating Ruby, Gold, Emerald, Amethyst) + Marble Tracery Spokes!
        val petalColors = arrayOf(
            floatArrayOf(0.86f, 0.18f, 0.26f), // Ruby
            floatArrayOf(0.96f, 0.78f, 0.22f), // Sun Gold
            floatArrayOf(0.18f, 0.66f, 0.56f), // Emerald
            floatArrayOf(0.56f, 0.28f, 0.78f)  // Amethyst
        )
        for (i in 0 until 12) {
            val a = i * (2f * PI.toFloat() / 12f)
            val col = petalColors[i % petalColors.size]
            val px = cx + cos(a) * 1.24f
            val py = roseY + sin(a) * 1.24f
            m.addDisk(MatId.CANVAS_COLOR, px, py, roseZ + 0.09f, 0.42f, 8, 0f, 0f, 1f, col[0], col[1], col[2], CustomWorldMat.NONE)
            // Delicate marble tracery spoke
            val aSpoke = a + PI.toFloat() / 12f
            m.addBeam(
                MatId.STONE_LIGHT,
                cx, roseY, roseZ + 0.11f,
                cx + cos(aSpoke) * 2.05f, roseY + sin(aSpoke) * 2.05f, roseZ + 0.11f,
                0.055f, 0.045f, 4, 0.99f, 0.98f, 0.94f, CustomWorldMat.PALACE_LIMESTONE
            )
        }
        // Central golden sunburst glass heart
        m.addDisk(MatId.CANVAS_COLOR, cx, roseY, roseZ + 0.13f, 0.56f, 12, 0f, 0f, 1f, 0.98f, 0.84f, 0.30f, CustomWorldMat.PALACE_GOLD)

        // 6. TWIN SLENDER GOTHIC BELL-SPIRE TOWERS FLANKING THE SOUTH FACADE (Peak ~18.4m raw -> ~14.35u scaled!)
        val towerZ = frontZ - 1.55f
        for (side in floatArrayOf(-1f, 1f)) {
            val tx = side * (naveW * 0.5f + 1.55f)
            val ty = m.gy(tx, towerZ)
            val tw = 3.55f
            // Lower square marble tower shaft (0 -> 9.6m)
            m.addBox(MatId.STONE_LIGHT, tx, ty - 0.20f, towerZ, tw + 0.4f, plinthH + 0.20f, tw + 0.4f, 0.92f, 0.91f, 0.87f, 0.45f, CustomWorldMat.PALACE_LIMESTONE)
            m.addBox(MatId.STONE_LIGHT, tx, ty + plinthH, towerZ, tw, 8.60f, tw, 0.98f, 0.97f, 0.93f, 0.38f, CustomWorldMat.PALACE_LIMESTONE)
            // Corner stepped buttress pilasters on each tower
            for (bx in floatArrayOf(-tw * 0.48f, tw * 0.48f)) {
                for (bz in floatArrayOf(-tw * 0.48f, tw * 0.48f)) {
                    m.addBox(MatId.STONE_LIGHT, tx + bx, ty + plinthH, towerZ + bz, 0.52f, 8.95f, 0.52f, 0.99f, 0.98f, 0.94f, 0.45f, CustomWorldMat.PALACE_LIMESTONE)
                }
            }
            // Tall vertical sapphire stained-glass slit on front of each tower
            m.addBox(MatId.CANVAS_COLOR, tx, ty + plinthH + 3.20f, towerZ + tw * 0.5f + 0.06f, 0.84f, 3.60f, 0.12f, 0.20f, 0.44f, 0.86f, 0.6f, CustomWorldMat.NONE)

            // OPEN COLUMNED BELFRY CHAMBER (9.65m -> 12.65m) with VISIBLE HANGING BRONZE SANCTUARY BELL!
            val belfryY = ty + plinthH + 8.60f
            m.addBox(MatId.STONE_LIGHT, tx, belfryY - 0.15f, towerZ, tw + 0.45f, 0.36f, tw + 0.45f, 0.99f, 0.98f, 0.94f, 0.45f, CustomWorldMat.PALACE_LIMESTONE)
            // 4 corner belfry stone piers leaving open sightlines to the bell!
            for (px in floatArrayOf(-1.28f, 1.28f)) {
                for (pz in floatArrayOf(-1.28f, 1.28f)) {
                    m.addBox(MatId.STONE_LIGHT, tx + px, belfryY + 0.18f, towerZ + pz, 0.62f, 2.75f, 0.62f, 0.99f, 0.98f, 0.95f, 0.45f, CustomWorldMat.PALACE_LIMESTONE)
                }
            }
            // Hanging cast-bronze Sanctuary Bell suspended from a dark oak bell-yoke!
            m.addBeam(MatId.TIMBER_DARK, tx - 1.15f, belfryY + 2.40f, towerZ, tx + 1.15f, belfryY + 2.40f, towerZ, 0.12f, 0.12f, 5, 0.34f, 0.22f, 0.13f)
            m.addCylinder(MatId.CANVAS_COLOR, tx, belfryY + 1.12f, towerZ, 0.68f, 0.34f, 1.18f, 12, 0.86f, 0.68f, 0.26f, CustomWorldMat.PALACE_GOLD)
            m.addSphere(MatId.CANVAS_COLOR, tx, belfryY + 1.05f, towerZ, 0.18f, 0.18f, 0.18f, 4, 6, 0.72f, 0.54f, 0.18f, CustomWorldMat.PALACE_GOLD)

            // Crowning cornice + 4 corner miniature pinnacles + SOARING ROYAL-AZURE OCTAGONAL GOTHIC SPIRE!
            val spireY = belfryY + 2.92f
            m.addBox(MatId.STONE_LIGHT, tx, spireY - 0.12f, towerZ, tw + 0.48f, 0.36f, tw + 0.48f, 0.99f, 0.98f, 0.94f, 0.45f, CustomWorldMat.PALACE_LIMESTONE)
            for (px in floatArrayOf(-1.55f, 1.55f)) {
                for (pz in floatArrayOf(-1.55f, 1.55f)) {
                    m.addCone(MatId.STONE_LIGHT, tx + px, spireY + 0.22f, towerZ + pz, 0.28f, 1.35f, 4, 0.99f, 0.98f, 0.94f, CustomWorldMat.PALACE_LIMESTONE)
                }
            }
            // Steep slender azure-slate octagonal needle spire + golden cross finial (total ~18.4m raw!)
            m.addCone(MatId.ROOF_SLATE, tx, spireY + 0.20f, towerZ, 1.65f, 4.75f, 8, 0.16f, 0.30f, 0.54f, CustomWorldMat.PALACE_MANSARD)
            m.addSphere(MatId.CANVAS_COLOR, tx, spireY + 5.02f, towerZ, 0.22f, 0.22f, 0.22f, 4, 8, 0.98f, 0.85f, 0.32f, CustomWorldMat.PALACE_GOLD)
            m.addBeam(MatId.CANVAS_COLOR, tx, spireY + 5.18f, towerZ, tx, spireY + 6.15f, towerZ, 0.045f, 0.032f, 5, 0.98f, 0.85f, 0.32f, CustomWorldMat.PALACE_GOLD, capEnds = true)
            m.addBeam(MatId.CANVAS_COLOR, tx - 0.36f, spireY + 5.72f, towerZ, tx + 0.36f, spireY + 5.72f, towerZ, 0.038f, 0.038f, 4, 0.98f, 0.85f, 0.32f, CustomWorldMat.PALACE_GOLD, capEnds = true)
        }

        // 7. CENTRAL CROSSING OCTAGONAL LUMINOUS LANTERN DOME (over the Nave-Transept intersection!)
        val crossBaseY = roofY + 2.35f
        m.addCylinder(MatId.STONE_LIGHT, cx, crossBaseY, transZ, 2.48f, 2.42f, 2.35f, 8, 0.98f, 0.97f, 0.93f, CustomWorldMat.PALACE_LIMESTONE)
        for (i in 0 until 8) {
            val a = i * (2f * PI.toFloat() / 8f) + PI.toFloat() / 8f
            m.addCylinder(MatId.CANVAS_COLOR, cx + cos(a) * 2.38f, crossBaseY + 0.42f, transZ + sin(a) * 2.38f, 0.32f, 0.32f, 1.48f, 6, 0.24f, 0.50f, 0.86f, CustomWorldMat.NONE)
        }
        m.addSphere(MatId.CANVAS_COLOR, cx, crossBaseY + 2.30f, transZ, 2.45f, 2.10f, 2.45f, 7, 14, 0.18f, 0.34f, 0.58f, CustomWorldMat.PALACE_MANSARD)
        m.addSphere(MatId.CANVAS_COLOR, cx, crossBaseY + 4.48f, transZ, 0.26f, 0.26f, 0.26f, 4, 8, 0.98f, 0.84f, 0.32f, CustomWorldMat.PALACE_GOLD)
        m.addBeam(MatId.CANVAS_COLOR, cx, crossBaseY + 4.65f, transZ, cx, crossBaseY + 5.75f, transZ, 0.045f, 0.025f, 5, 0.98f, 0.84f, 0.32f, CustomWorldMat.PALACE_GOLD, capEnds = true)

        m.addShadowQuad(cx, cz - 0.3f, transW * 0.54f, naveD * 0.58f, 0.56f)
    }

    /**
     * WEST WING: White-Marble Cloister Meditation Garden & Live-Water Sacred Blessing Pool!
     */
    private fun buildWestCloisterAndBlessingPool(m: ArsenalMeshBuilder) {
        val cx = -14.8f
        val cz = 1.2f
        val y0 = m.gy(cx, cz)

        // Lush manicured emerald meditation lawn framed by a colonnaded marble cloister arcade on West & North
        m.addTerrainPavingQuad(
            MatId.PASTURE_GROUND,
            cx - 4.4f, cz - 4.4f, cx + 4.4f, cz + 4.4f,
            yOffset = 0.09f, uvScale = 0.35f,
            r = 0.38f, g = 0.72f, b = 0.30f,
            subX = 2, subZ = 2
        )

        // West Colonnaded Marble Cloister Gallery (roofed arcade walkway!)
        val arcX = cx - 5.4f
        val ay = m.gy(arcX, cz)
        m.addBox(MatId.STONE_LIGHT, arcX - 1.15f, ay - 0.10f, cz, 0.42f, 3.65f, 10.6f, 0.97f, 0.96f, 0.92f, 0.45f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.STONE_LIGHT, arcX, ay + 3.45f, cz, 2.75f, 0.34f, 10.8f, 0.99f, 0.98f, 0.94f, 0.45f, CustomWorldMat.PALACE_LIMESTONE)
        m.addTaperedBox(MatId.ROOF_SLATE, arcX, ay + 3.76f, cz, 2.90f, 10.9f, 1.50f, 9.6f, 1.25f, 0.16f, 0.30f, 0.54f, 0.45f, CustomWorldMat.PALACE_MANSARD)
        for (k in 0..4) {
            val pz = cz - 4.6f + k * 2.3f
            val py = m.gy(arcX + 1.05f, pz)
            m.addCylinder(MatId.STONE_LIGHT, arcX + 1.05f, py, pz, 0.17f, 0.15f, 3.48f, 8, 0.99f, 0.98f, 0.94f, CustomWorldMat.PALACE_LIMESTONE)
        }
        m.addShadowQuad(arcX, cz, 1.8f, 5.6f, 0.42f)

        // Central Octagonal White-Marble Blessing / Baptismal Pool with LIVE SHIMMERING WATER & Golden Chalice Spout!
        m.addCylinder(MatId.STONE_LIGHT, cx, y0 - 0.08f, cz, 2.55f, 2.55f, 0.46f, 12, 0.98f, 0.97f, 0.93f, CustomWorldMat.PALACE_LIMESTONE)
        m.addCylinder(MatId.STONE_LIGHT, cx, y0 + 0.34f, cz, 2.32f, 2.42f, 0.28f, 12, 0.99f, 0.98f, 0.94f, CustomWorldMat.PALACE_LIMESTONE)
        // Real animated open water surface quad
        m.addWaterQuad(cx - 1.98f, cz - 1.98f, cx + 1.98f, cz + 1.98f, y0 + 0.46f)
        // Sculpted marble & gilded golden lotus-chalice centerpiece rising from the clear water
        m.addCylinder(MatId.STONE_LIGHT, cx, y0 + 0.25f, cz, 0.52f, 0.38f, 1.35f, 10, 0.98f, 0.97f, 0.93f, CustomWorldMat.PALACE_LIMESTONE)
        m.addCylinder(MatId.CANVAS_COLOR, cx, y0 + 1.56f, cz, 0.24f, 0.86f, 0.52f, 10, 0.96f, 0.82f, 0.32f, CustomWorldMat.PALACE_GOLD)
        m.addSphere(MatId.CANVAS_COLOR, cx, y0 + 2.26f, cz, 0.22f, 0.22f, 0.22f, 4, 8, 0.98f, 0.86f, 0.34f, CustomWorldMat.PALACE_GOLD)

        // 4 Corner white lily blossom clusters & carved stone meditation benches
        for (sx in floatArrayOf(-3.3f, 3.3f)) {
            for (sz in floatArrayOf(-3.3f, 3.3f)) {
                val ly = m.gy(cx + sx, cz + sz)
                m.addSphere(MatId.FOLIAGE, cx + sx, ly + 0.30f, cz + sz, 0.56f, 0.42f, 0.56f, 4, 6, 0.24f, 0.52f, 0.22f)
                for (b in 0 until 4) {
                    val a = b * 1.57f + 0.3f
                    m.addSphere(MatId.CANVAS_COLOR, cx + sx + cos(a) * 0.38f, ly + 0.52f, cz + sz + sin(a) * 0.38f, 0.13f, 0.11f, 0.13f, 3, 5, 0.98f, 0.97f, 0.94f)
                }
            }
        }
        // Two carved marble meditation benches on South & East sides of the pool
        val bsy = m.gy(cx, cz + 3.45f)
        m.addBox(MatId.STONE_LIGHT, cx, bsy + 0.44f, cz + 3.45f, 2.25f, 0.16f, 0.58f, 0.98f, 0.97f, 0.93f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.STONE_LIGHT, cx - 0.82f, bsy, cz + 3.45f, 0.24f, 0.46f, 0.48f, 0.94f, 0.93f, 0.89f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.STONE_LIGHT, cx + 0.82f, bsy, cz + 3.45f, 0.24f, 0.46f, 0.48f, 0.94f, 0.93f, 0.89f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
    }

    /**
     * EAST WING: 8-Columned Circular Marble Reliquary Monopteros Pavilion & 3-Bell Sacred Chime Wall (Espadaña)!
     */
    private fun buildEastReliquaryPavilionAndChimeWall(m: ArsenalMeshBuilder) {
        val cx = 14.4f
        val cz = 1.0f
        val y0 = m.gy(cx, cz)

        // 3-step circular white-marble sacred rotunda podium
        m.addCylinder(MatId.STONE_LIGHT, cx, y0 - 0.12f, cz, 4.45f, 4.45f, 0.34f, 16, 0.95f, 0.94f, 0.90f, CustomWorldMat.PALACE_LIMESTONE)
        m.addCylinder(MatId.STONE_LIGHT, cx, y0 + 0.20f, cz, 3.95f, 3.95f, 0.30f, 16, 0.97f, 0.96f, 0.92f, CustomWorldMat.PALACE_LIMESTONE)
        m.addCylinder(MatId.STONE_LIGHT, cx, y0 + 0.48f, cz, 3.45f, 3.45f, 0.26f, 16, 0.99f, 0.98f, 0.94f, CustomWorldMat.PALACE_LIMESTONE)

        // 8 Fluted white-marble Corinthian columns ringing the open-air pavilion
        val colR = 3.05f
        for (i in 0 until 8) {
            val a = i * (2f * PI.toFloat() / 8f) + PI.toFloat() / 8f
            val px = cx + cos(a) * colR
            val pz = cz + sin(a) * colR
            m.addCylinder(MatId.STONE_LIGHT, px, y0 + 0.72f, pz, 0.20f, 0.17f, 3.65f, 8, 0.99f, 0.98f, 0.94f, CustomWorldMat.PALACE_LIMESTONE)
            m.addCylinder(MatId.CANVAS_COLOR, px, y0 + 4.32f, pz, 0.19f, 0.28f, 0.28f, 8, 0.95f, 0.80f, 0.30f, CustomWorldMat.PALACE_GOLD)
        }
        // Circular marble architrave entablature + Royal-Azure Ribbed Domed Cupola & Gilded Halo Finial!
        m.addCylinder(MatId.STONE_LIGHT, cx, y0 + 4.56f, cz, 3.48f, 3.48f, 0.44f, 16, 0.99f, 0.98f, 0.94f, CustomWorldMat.PALACE_LIMESTONE)
        m.addSphere(MatId.CANVAS_COLOR, cx, y0 + 4.98f, cz, 3.22f, 2.55f, 3.22f, 7, 16, 0.18f, 0.34f, 0.58f, CustomWorldMat.PALACE_MANSARD)
        m.addSphere(MatId.CANVAS_COLOR, cx, y0 + 7.62f, cz, 0.24f, 0.24f, 0.24f, 4, 8, 0.98f, 0.84f, 0.32f, CustomWorldMat.PALACE_GOLD)
        m.addBeam(MatId.CANVAS_COLOR, cx, y0 + 7.80f, cz, cx, y0 + 8.65f, cz, 0.045f, 0.025f, 5, 0.98f, 0.84f, 0.32f, CustomWorldMat.PALACE_GOLD, capEnds = true)

        // Central Crimson-Velvet Draped Marble Reliquary Altar & Golden Candelabra inside the pavilion!
        m.addBox(MatId.STONE_LIGHT, cx, y0 + 0.72f, cz, 1.85f, 1.12f, 1.15f, 0.99f, 0.98f, 0.94f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.CANVAS_COLOR, cx, y0 + 1.38f, cz, 1.92f, 0.52f, 1.22f, 0.76f, 0.14f, 0.18f, 0.6f, CustomWorldMat.RALLY_VELVET_DAMASK)
        // Gilded Sunburst Reliquary Shrine Box + twin brass altar candlesticks
        m.addBox(MatId.CANVAS_COLOR, cx, y0 + 1.90f, cz, 0.74f, 0.68f, 0.48f, 0.96f, 0.82f, 0.30f, 0.6f, CustomWorldMat.PALACE_GOLD)
        m.addSphere(MatId.CANVAS_COLOR, cx, y0 + 2.74f, cz, 0.20f, 0.20f, 0.20f, 4, 8, 0.98f, 0.86f, 0.34f, CustomWorldMat.PALACE_GOLD)
        for (dx in floatArrayOf(-0.68f, 0.68f)) {
            m.addCylinder(MatId.CANVAS_COLOR, cx + dx, y0 + 1.90f, cz + 0.24f, 0.07f, 0.05f, 0.55f, 6, 0.94f, 0.79f, 0.30f, CustomWorldMat.PALACE_GOLD)
            m.addCylinder(MatId.CANVAS_COLOR, cx + dx, y0 + 2.44f, cz + 0.24f, 0.045f, 0.045f, 0.28f, 6, 0.99f, 0.97f, 0.88f, CustomWorldMat.NONE)
        }
        m.addShadowQuad(cx, cz, 4.2f, 4.2f, 0.46f)

        // SACRED 3-BELL CHIME WALL (ESPADAÑA) just south-east of the pavilion (x = 18.8, z = 12.6)
        val bwx = 18.4f
        val bwz = 12.8f
        val bwy = m.gy(bwx, bwz)
        m.addBox(MatId.STONE_LIGHT, bwx, bwy - 0.10f, bwz, 0.68f, 4.25f, 4.80f, 0.97f, 0.96f, 0.92f, 0.45f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.STONE_LIGHT, bwx, bwy + 4.15f, bwz, 0.82f, 0.34f, 5.15f, 0.99f, 0.98f, 0.94f, 0.45f, CustomWorldMat.PALACE_LIMESTONE)
        // Stepped triangular crest & 3 hanging bronze Sanctuary chimes!
        m.addBox(MatId.STONE_LIGHT, bwx, bwy + 4.48f, bwz, 0.64f, 1.35f, 2.50f, 0.98f, 0.97f, 0.93f, 0.45f, CustomWorldMat.PALACE_LIMESTONE)
        for ((idx, dz) in floatArrayOf(-1.45f, 0.0f, 1.45f).withIndex()) {
            val bellR = if (idx == 1) 0.34f else 0.26f
            val bellY = if (idx == 1) bwy + 4.75f else bwy + 3.05f
            m.addCylinder(MatId.CANVAS_COLOR, bwx - 0.46f, bellY, bwz + dz, bellR, bellR * 0.52f, bellR * 1.85f, 10, 0.88f, 0.70f, 0.26f, CustomWorldMat.PALACE_GOLD)
        }
        m.addShadowQuad(bwx, bwz, 1.2f, 2.8f, 0.36f)
    }

    /**
     * SOUTH TRIPLE-ARCHED PILGRIM GATEWAY, SANCTUARY BANNERS, VOTIVE CANDLE STANDS & 6 LIVING ALPHA-CUTOUT SACRED TREES!
     */
    private fun buildPilgrimGatewayVotivesAndSacredTrees(m: ArsenalMeshBuilder) {
        val gz = 17.55f
        val gy = m.gy(0.0f, gz)

        // Grand White-Marble Twin-Pier Ceremonial Sanctuary Archway spanning the South Pilgrimage Portal
        for (sx in floatArrayOf(-4.2f, 4.2f)) {
            val py = m.gy(sx, gz)
            m.addBox(MatId.STONE_LIGHT, sx, py - 0.15f, gz, 1.45f, 5.15f, 1.45f, 0.98f, 0.97f, 0.93f, 0.45f, CustomWorldMat.PALACE_LIMESTONE)
            m.addBox(MatId.STONE_LIGHT, sx, py + 4.95f, gz, 1.75f, 0.38f, 1.75f, 0.99f, 0.98f, 0.94f, 0.45f, CustomWorldMat.PALACE_LIMESTONE)
            // Crowning sculpted gilded brazier-urn finial (pure gold brass, zero molten shader)
            m.addCylinder(MatId.CANVAS_COLOR, sx, py + 5.32f, gz, 0.26f, 0.46f, 0.62f, 8, 0.95f, 0.80f, 0.30f, CustomWorldMat.PALACE_GOLD)
            m.addSphere(MatId.CANVAS_COLOR, sx, py + 6.08f, gz, 0.22f, 0.22f, 0.22f, 4, 8, 0.98f, 0.86f, 0.34f, CustomWorldMat.PALACE_GOLD)
        }
        // Overhead sculpted marble arch lintel + gilded imperial sunburst crest over the gateway!
        m.addBox(MatId.STONE_LIGHT, 0.0f, gy + 4.75f, gz, 9.6f, 0.82f, 1.25f, 0.99f, 0.98f, 0.94f, 0.45f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.CANVAS_COLOR, 0.0f, gy + 5.02f, gz + 0.65f, 5.4f, 0.26f, 0.10f, 0.96f, 0.82f, 0.30f, 0.6f, CustomWorldMat.PALACE_GOLD)
        m.addDisk(MatId.CANVAS_COLOR, 0.0f, gy + 6.18f, gz, 0.72f, 14, 0f, 0f, 1f, 0.98f, 0.84f, 0.30f, CustomWorldMat.PALACE_GOLD)
        m.addShadowQuad(0.0f, gz, 5.2f, 1.4f, 0.42f)

        // 4 Tall Ceremonial Sanctuary Standards with Royal-Azure & Gold Embroidered Pennants lining the main approach
        for (sx in floatArrayOf(-4.5f, 4.5f)) {
            for (sz in floatArrayOf(4.2f, 12.2f)) {
                val py = m.gy(sx, sz)
                m.addCylinder(MatId.STONE_LIGHT, sx, py, sz, 0.34f, 0.26f, 0.52f, 8, 0.97f, 0.96f, 0.92f, CustomWorldMat.PALACE_LIMESTONE)
                m.addCylinder(MatId.CANVAS_COLOR, sx, py + 0.48f, sz, 0.065f, 0.055f, 4.55f, 6, 0.94f, 0.79f, 0.30f, CustomWorldMat.PALACE_GOLD)
                m.addBeam(MatId.CANVAS_COLOR, sx - 0.55f, py + 4.82f, sz, sx + 0.55f, py + 4.82f, sz, 0.045f, 0.045f, 4, 0.96f, 0.82f, 0.30f, CustomWorldMat.PALACE_GOLD)
                // Royal-azure & gold velvet sanctuary banner
                m.addBox(MatId.CANVAS_COLOR, sx, py + 2.75f, sz + 0.06f, 0.92f, 2.02f, 0.06f, 0.16f, 0.32f, 0.64f, 0.6f, CustomWorldMat.RALLY_VELVET_DAMASK)
                m.addBox(MatId.CANVAS_COLOR, sx, py + 3.62f, sz + 0.10f, 0.44f, 0.44f, 0.05f, 0.96f, 0.82f, 0.30f, 0.6f, CustomWorldMat.PALACE_GOLD)
            }
        }

        // SW Brass Votive Candle & Pilgrim Scripture Offering Stand (x = -13.6, z = 12.8)
        val vx = -13.6f
        val vz = 12.8f
        val vy = m.gy(vx, vz)
        m.addBox(MatId.STONE_LIGHT, vx, vy, vz, 3.10f, 0.92f, 1.35f, 0.97f, 0.96f, 0.92f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.CANVAS_COLOR, vx, vy + 0.92f, vz, 2.85f, 0.14f, 1.15f, 0.86f, 0.70f, 0.28f, 0.6f, CustomWorldMat.PALACE_GOLD)
        // Two neat rows of ivory votive candles
        for (c in -3..3) {
            for (r in floatArrayOf(-0.26f, 0.26f)) {
                m.addCylinder(MatId.CANVAS_COLOR, vx + c * 0.36f, vy + 1.05f, vz + r, 0.055f, 0.050f, 0.36f + (c and 1) * 0.10f, 6, 0.99f, 0.96f, 0.86f, CustomWorldMat.NONE)
                m.addSphere(MatId.CANVAS_COLOR, vx + c * 0.36f, vy + 1.46f + (c and 1) * 0.10f, vz + r, 0.045f, 0.075f, 0.045f, 3, 5, 0.99f, 0.82f, 0.26f, CustomWorldMat.NONE)
            }
        }

        // 6 LIVING ALPHA-CUTOUT SACRED TREES (4 Tall Mediterranean Cypresses + 2 Ancient Sanctuary Oaks using real MatId.TREE_LEAVES!)
        // 4 Tall Slender Sacred Cypress Trees flanking the Sanctuary Basilica & Forecourt
        val cypressCoords = arrayOf(
            floatArrayOf(-18.2f, -12.8f, 1.18f),
            floatArrayOf(18.2f, -12.8f, 1.18f),
            floatArrayOf(-8.6f, 14.4f, 1.04f),
            floatArrayOf(8.6f, 14.4f, 1.04f)
        )
        for ((ti, tc) in cypressCoords.withIndex()) {
            val tx = tc[0]; val tz = tc[1]; val sc = tc[2]
            val ty = m.gy(tx, tz)
            // Slender bark trunk
            m.addCylinder(MatId.TREE_BARK, tx, ty - 0.10f, tz, 0.24f * sc, 0.12f * sc, 4.4f * sc, 7, 0.44f, 0.32f, 0.22f)
            // Tapered columnar cypress canopy built from 3 tiers of dense alpha-cutout MatId.TREE_LEAVES bough cards!
            for (tier in 0..2) {
                val tierY = ty + (2.35f + tier * 1.45f) * sc
                val tierR = (1.15f - tier * 0.28f) * sc
                val cardW = (1.55f - tier * 0.26f) * sc
                val cardH = (1.95f - tier * 0.22f) * sc
                for (k in 0 until 6) {
                    val a = k * (2f * PI.toFloat() / 6f) + tier * 0.52f + ti * 0.4f
                    m.addLeafBoughCard(
                        tx + cos(a) * tierR * 0.55f, tierY, tz + sin(a) * tierR * 0.55f,
                        cardW, cardH, a + 1.57f, 0.14f,
                        0.16f, 0.44f, 0.24f,
                        row = 0, col = (k + tier) % 3,
                        crownCx = tx, crownCy = ty + 3.8f * sc, crownCz = tz
                    )
                }
            }
            m.addShadowQuad(tx, tz, 1.8f * sc, 1.8f * sc, 0.36f)
        }
        // 2 Ancient Spreading Sanctuary Oak/Olive Trees in the SW & SE forecourt corners
        m.addLivingOakTree(-18.6f, 13.8f, scale = 1.05f, seed = 921)
        m.addLivingOakTree(12.2f, 13.6f, scale = 0.98f, seed = 937)
    }

    /**
     * Articulated 1.72m Sanctuary Clergy & Pilgrim Unit Mesh!
     * Strictly obeys anti-stretch skeletal bone invariants:
     * - bone 0: left & right separated boots/legs strictly y <= 0.90, |x| >= 0.01 (never stretches torso/vestment!)
     * - bone 1: ivory/gold-stole liturgical vestment torso, shoulders, neck, face, solemn ceremonial mitre/circlet
     * - bone 2: left arm holding gilded radiant Sanctuary Crosier Staff (bone 4 prop)
     * - bone 3: right arm holding crimson-and-gold Illuminated Scripture Codex (bone 4 prop)
     */
    fun buildSanctuaryClergyUnitMesh(): SanctuaryClergyUnitMesh {
        val body = ArrayList<Float>(1024)
        val coat = ArrayList<Float>(768)
        val prop = ArrayList<Float>(512)

        fun addRigBox(
            dst: ArrayList<Float>,
            cx: Float, y0: Float, cz: Float,
            w: Float, h: Float, d: Float,
            r: Float, g: Float, b: Float,
            boneId: Int
        ) {
            val u0 = 0.1f; val u1 = 0.9f
            val v0 = boneId * 10f + 0.1f; val v1 = boneId * 10f + 0.9f
            val hx = w * 0.5f; val hz = d * 0.5f; val y1 = y0 + h
            fun q(
                ax: Float, ay: Float, az: Float,
                bx: Float, by: Float, bz: Float,
                dx: Float, dy: Float, dz: Float,
                ex: Float, ey: Float, ez: Float,
                nx: Float, ny: Float, nz: Float
            ) {
                fun emit(x: Float, y: Float, z: Float, u: Float, v: Float) {
                    dst.add(x); dst.add(y); dst.add(z)
                    dst.add(nx); dst.add(ny); dst.add(nz)
                    dst.add(u); dst.add(v)
                    dst.add(r); dst.add(g); dst.add(b)
                }
                emit(ax, ay, az, u0, v0); emit(bx, by, bz, u1, v0); emit(dx, dy, dz, u1, v1)
                emit(ax, ay, az, u0, v0); emit(dx, dy, dz, u1, v1); emit(ex, ey, ez, u0, v1)
            }
            q(cx - hx, y0, cz + hz, cx + hx, y0, cz + hz, cx + hx, y1, cz + hz, cx - hx, y1, cz + hz, 0f, 0f, 1f)
            q(cx + hx, y0, cz - hz, cx - hx, y0, cz - hz, cx - hx, y1, cz - hz, cx + hx, y1, cz - hz, 0f, 0f, -1f)
            q(cx - hx, y0, cz - hz, cx - hx, y0, cz + hz, cx - hx, y1, cz + hz, cx - hx, y1, cz - hz, -1f, 0f, 0f)
            q(cx + hx, y0, cz + hz, cx + hx, y0, cz - hz, cx + hx, y1, cz - hz, cx + hx, y1, cz + hz, 1f, 0f, 0f)
            q(cx - hx, y1, cz + hz, cx + hx, y1, cz + hz, cx + hx, y1, cz - hz, cx - hx, y1, cz - hz, 0f, 1f, 0f)
            q(cx - hx, y0, cz - hz, cx + hx, y0, cz - hz, cx + hx, y0, cz + hz, cx - hx, y0, cz + hz, 0f, -1f, 0f)
        }

        // BONE 0 (Legs/Boots): strictly separated |x| >= 0.01 and y <= 0.88!
        for (side in floatArrayOf(-1f, 1f)) {
            val lx = side * 0.115f
            addRigBox(body, lx, 0.00f, 0.02f, 0.13f, 0.15f, 0.24f, 0.22f, 0.16f, 0.12f, boneId = 0)
            addRigBox(body, lx, 0.15f, 0.00f, 0.12f, 0.68f, 0.14f, 0.26f, 0.25f, 0.28f, boneId = 0)
        }
        // BONE 1 (Torso, Neck, Head & Ceremonial White-and-Gold Sanctuary Mitre!)
        addRigBox(body, 0.0f, 0.84f, 0.00f, 0.34f, 0.42f, 0.22f, 0.94f, 0.92f, 0.88f, boneId = 1)
        addRigBox(body, 0.0f, 1.26f, 0.00f, 0.12f, 0.08f, 0.12f, 0.92f, 0.77f, 0.65f, boneId = 1)
        addRigBox(body, 0.0f, 1.34f, 0.00f, 0.23f, 0.24f, 0.23f, 0.94f, 0.79f, 0.67f, boneId = 1)
        // Gilded Sanctuary Mitre / Crown Circlet on head (distinct from University mortarboard & Scientist goggles!)
        addRigBox(body, 0.0f, 1.56f, 0.00f, 0.25f, 0.07f, 0.25f, 0.96f, 0.82f, 0.30f, boneId = 1)
        addRigBox(body, 0.0f, 1.63f, 0.00f, 0.21f, 0.15f, 0.20f, 0.98f, 0.97f, 0.93f, boneId = 1)
        addRigBox(body, 0.0f, 1.78f, 0.00f, 0.11f, 0.08f, 0.11f, 0.96f, 0.82f, 0.30f, boneId = 1)

        // COAT BUFFER (tinted per actor vestmentR/G/B): Ceremonial Alb & Embroidered Mantle (strictly bone 1..3!)
        addRigBox(coat, 0.0f, 0.74f, 0.00f, 0.42f, 0.56f, 0.28f, 1.0f, 1.0f, 1.0f, boneId = 1)
        addRigBox(coat, 0.0f, 1.22f, -0.02f, 0.46f, 0.12f, 0.28f, 0.95f, 0.94f, 0.92f, boneId = 1)
        // Left & Right Vestment Sleeves (bones 2 & 3)
        addRigBox(coat, -0.27f, 0.92f, 0.02f, 0.12f, 0.36f, 0.13f, 0.96f, 0.96f, 0.96f, boneId = 2)
        addRigBox(coat, 0.27f, 0.92f, 0.02f, 0.12f, 0.36f, 0.13f, 0.96f, 0.96f, 0.96f, boneId = 3)
        // Hands (bones 2 & 3)
        addRigBox(body, -0.27f, 0.82f, 0.06f, 0.10f, 0.11f, 0.11f, 0.92f, 0.77f, 0.65f, boneId = 2)
        addRigBox(body, 0.27f, 0.82f, 0.06f, 0.10f, 0.11f, 0.11f, 0.92f, 0.77f, 0.65f, boneId = 3)

        // PROP BUFFER (bone 4 rigid carried props):
        // Left hand: Tall Gilded Radiant Sanctuary Crosier Staff!
        addRigBox(prop, -0.31f, 0.12f, 0.14f, 0.045f, 1.62f, 0.045f, 0.95f, 0.80f, 0.28f, boneId = 4)
        addRigBox(prop, -0.31f, 1.72f, 0.14f, 0.22f, 0.22f, 0.06f, 0.98f, 0.86f, 0.32f, boneId = 4)
        // Right hand: Crimson-and-Gold Illuminated Sanctuary Scripture Codex!
        addRigBox(prop, 0.28f, 0.84f, 0.18f, 0.18f, 0.24f, 0.09f, 0.78f, 0.16f, 0.20f, boneId = 4)
        addRigBox(prop, 0.28f, 0.92f, 0.23f, 0.10f, 0.10f, 0.02f, 0.96f, 0.82f, 0.30f, boneId = 4)

        return SanctuaryClergyUnitMesh(body.toFloatArray(), coat.toFloatArray(), prop.toFloatArray())
    }

    fun buildSanctuaryClergyActors(): List<SanctuaryClergyActor> = listOf(
        // 2 High Priests officiating at the South Basilica Portal & East Reliquary Altar (ivory-gold & royal-azure vestments)
        SanctuaryClergyActor(SanctuaryClergyRole.HIGH_PRIEST, 0.0f, 3.6f, 0.0f, 0.96f, 0.94f, 0.86f, 0.2f, 0),
        SanctuaryClergyActor(SanctuaryClergyRole.HIGH_PRIEST, 11.4f, 2.2f, 1.45f, 0.22f, 0.42f, 0.78f, 1.3f, 0),
        // 2 Acolytes tending the West Blessing Pool & SW Votive Candle Stand (ceremonial crimson & cream vestments)
        SanctuaryClergyActor(SanctuaryClergyRole.ACOLYTE, -11.4f, 2.6f, -1.50f, 0.78f, 0.22f, 0.26f, 2.1f, 0),
        SanctuaryClergyActor(SanctuaryClergyRole.ACOLYTE, -13.6f, 11.2f, 0.10f, 0.92f, 0.88f, 0.78f, 3.0f, 0),
        // 4 Strolling Pilgrims & Clergy walking serenely around the Forecourt Sunburst & East-West Promenade!
        SanctuaryClergyActor(SanctuaryClergyRole.PILGRIM_STROLLER, -6.4f, 7.8f, 0.0f, 0.26f, 0.44f, 0.68f, 0.5f, 0),
        SanctuaryClergyActor(SanctuaryClergyRole.PILGRIM_STROLLER, 6.4f, 7.8f, 3.14f, 0.84f, 0.78f, 0.68f, 2.7f, 0),
        SanctuaryClergyActor(SanctuaryClergyRole.PILGRIM_STROLLER, -10.5f, 7.8f, 1.57f, 0.46f, 0.34f, 0.62f, 1.6f, 1),
        SanctuaryClergyActor(SanctuaryClergyRole.PILGRIM_STROLLER, 10.5f, 7.8f, -1.57f, 0.74f, 0.30f, 0.34f, 4.1f, 1)
    )
}
