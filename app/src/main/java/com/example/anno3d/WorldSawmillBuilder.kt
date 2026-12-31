package com.example.anno3d

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max

data class WorldSawmillData(
    val matChunks: List<WorldMatChunk>,
    val shadowVerts: FloatArray,
    val waterVerts: FloatArray
)

data class SawmillWheelMesh(
    val woodVerts: FloatArray,
    val metalVerts: FloatArray
)

data class SawmillWorkerUnitMesh(
    val bodyVerts: FloatArray,
    val coatVerts: FloatArray,
    val metalVerts: FloatArray
)

enum class SawmillWorkerRole {
    CROSSCUT_SAWYER,
    LOG_CHOPPER,
    LUMBER_HAULER
}

data class SawmillWorkerActor(
    val role: SawmillWorkerRole,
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
 * Ultra-Detailed Anno 1800 Water-Powered Timber Sawmill & Lumberyard ("아노 제재소")
 * Located at (SAWMILL_X = -152, SAWMILL_Z = -102) in the NW Timber Valley,
 * strictly outside the locked ±72 x ±62 village, connected to the Siege Workshop & Smelter.
 *
 * Architectural & Mechanical Highlights:
 * - Cobblestone-tracked, sawdust-dusted 41m x 33m lumberyard with iron-strapped log fencing,
 *   twin pitched-roof Timber Gatehouse Arches (East & South) & 5 living woodland oaks/yews
 * - Jettied Two-Story Fachwerk Half-Timbered Master-Sawyer Office (6-pane sky-reflective casement
 *   windows, shutters, geranium boxes, 3D circular-saw guild sign & iron-banded brick chimney)
 *   joined to an Open-Sided King-Post Truss Sawing Hall with glazed Clerestory Monitor Roof
 * - Reciprocating 4-Blade Steel Gang-Saw Frame, Pitman Crank, Flywheel, Cogwheel Gear-Train,
 *   overhead log-hoist monorail, sawdust chute hopper & 5-roller golden-plank outfeed conveyor
 * - Clean Ashlar Stone Millrace Canal & Log Pond with opaque dark aquatic slate riverbed strictly
 *   above ground + subdivided real animated freshwater, twin stone culverts, geared sluice gate,
 *   elevated aqueduct, multi-ribbon waterfall, arched footbridge, pike-pole pier & soaking pine logs
 * - Real-time spinning Giant 20-Bucket Overshot Oak Waterwheel, A-frame Derrick Log-Crane,
 *   Covered Plank Seasoning Shed, Wet Grindstone, 12-Spoke Lumber Dray Wagon & 6 animated Sawyers
 */
object WorldSawmillBuilder {

    // Exact local center of the real-time spinning Giant Oak Waterwheel inside the East Millrace Flume!
    const val WHEEL_LOCAL_X = 9.55f
    const val WHEEL_LOCAL_Z = -7.60f
    const val WHEEL_HUB_Y_OFFSET = 2.88f

    internal fun renderedTerrainY(px: Float, pz: Float): Float =
        WorldMilitaryBarracksBuilder.renderedTerrainY(px, pz)

    fun buildSawmill(): WorldSawmillData {
        val m = WorldSawmillYardBuilder.SawmillMeshBuilder(WorldGeography.SAWMILL_X, WorldGeography.SAWMILL_Z)

        // 1. Cobble-Tracked Sawdust Lumberyard (cleanly split around water pond!), Log Fences & Twin Gatehouses
        buildLumberyardAndGates(m)

        // 2. Jettied Fachwerk Sawyer Office + King-Post Truss Open Sawing Hall + Gang-Saw & Gear-Train
        buildWaterPoweredSawmillHall(m)

        // 3. Clean Freshwater Millrace Flume, Aqueduct, Geared Sluice Gate, Waterfall, Footbridge & Log Pond
        WorldSawmillDetails.buildMillraceAndLogPond(m)

        // 4. Articulated Derrick Crane, Covered Plank Drying Shed, Log Decks, Sawing Stations & Wagon
        WorldSawmillYardBuilder.buildCraneLogStacksAndWagon(m)

        // 5. Living Woodland Oaks/Yews, Felled Stumps, Firewood Rick & Wet Grindstone Bench
        WorldSawmillDetails.buildPerimeterTimberGroveAndDecor(m)

        return m.build()
    }

    private fun buildLumberyardAndGates(m: WorldSawmillYardBuilder.SawmillMeshBuilder) {
        // Packed logging earth yard split cleanly AROUND the millrace & log pond (x: 8.4..18.0, z: -15.6..-1.0)
        // so ZERO sand/dirt yard triangles EVER overlap or bleed through the Sawmill's water!
        m.addTerrainPatch(MatId.DIRT_ROAD, CustomWorldMat.STABLE_SAND, -21.2f, -17.0f, 8.45f, 17.0f, 9, 10, 0.036f, 0.26f, 0.76f, 0.66f, 0.52f)
        m.addTerrainPatch(MatId.DIRT_ROAD, CustomWorldMat.STABLE_SAND, 8.45f, -1.05f, 21.2f, 17.0f, 5, 6, 0.036f, 0.26f, 0.76f, 0.66f, 0.52f)
        m.addTerrainPatch(MatId.DIRT_ROAD, CustomWorldMat.STABLE_SAND, 17.85f, -17.0f, 21.2f, -1.05f, 2, 5, 0.036f, 0.26f, 0.76f, 0.66f, 0.52f)
        m.addTerrainPatch(MatId.DIRT_ROAD, CustomWorldMat.STABLE_SAND, 8.45f, -17.0f, 17.85f, -15.55f, 3, 1, 0.036f, 0.26f, 0.76f, 0.66f, 0.52f)

        // Heavy cobblestone wagon haulage lanes leading cleanly from South Gate & East Gate into the yard!
        m.addTerrainPatch(MatId.STONE_LIGHT, CustomWorldMat.MARKET_COBBLESTONE, -2.5f, 8.2f, 2.5f, 16.8f, 3, 5, 0.048f, 0.34f, 0.88f, 0.85f, 0.79f)
        m.addTerrainPatch(MatId.STONE_LIGHT, CustomWorldMat.MARKET_COBBLESTONE, 8.2f, -0.95f, 21.1f, 2.15f, 6, 3, 0.048f, 0.34f, 0.88f, 0.85f, 0.79f)
        // Fresh golden wood-shaving sawdust pads around the Sawmill Hall & Hand-Sawing Stations!
        m.addTerrainPatch(MatId.DIRT_ROAD, CustomWorldMat.STABLE_SAND, -9.8f, -11.6f, 8.2f, 2.0f, 6, 5, 0.056f, 0.36f, 0.96f, 0.84f, 0.54f)
        m.addTerrainPatch(MatId.DIRT_ROAD, CustomWorldMat.STABLE_SAND, -4.6f, 3.4f, 6.4f, 8.0f, 5, 3, 0.054f, 0.36f, 0.95f, 0.83f, 0.52f)

        // Heavy rustic oak post-and-rail log perimeter fencing with beveled caps & wrought-iron rail straps
        fun logFence(x0: Float, z0: Float, x1: Float, z1: Float) {
            val isHoriz = abs(x1 - x0) > abs(z1 - z0)
            val yMid = m.gy((x0 + x1) * 0.5f, (z0 + z1) * 0.5f)
            if (isHoriz) {
                val mz = (z0 + z1) * 0.5f
                m.addBeam(MatId.TIMBER_DARK, x0, yMid + 0.54f, mz, x1, yMid + 0.54f, mz, 0.078f, 0.078f, 6, 0.80f, 0.68f, 0.54f)
                m.addBeam(MatId.TIMBER_DARK, x0, yMid + 1.16f, mz, x1, yMid + 1.16f, mz, 0.082f, 0.082f, 6, 0.82f, 0.70f, 0.56f)
                val posts = max(2, (abs(x1 - x0) / 3.4f).toInt())
                for (p in 0..posts) {
                    val px = x0 + (x1 - x0) * (p.toFloat() / posts)
                    val py = m.gy(px, mz)
                    m.addCylinder(MatId.TREE_BARK, px, py - 0.08f, mz, 0.13f, 0.115f, 1.50f, 7, 0.76f, 0.65f, 0.52f)
                    m.addCylinder(MatId.TIMBER_DARK, px, py + 1.40f, mz, 0.15f, 0.06f, 0.12f, 6, 0.68f, 0.56f, 0.44f)
                    if (p == 0 || p == posts) {
                        m.addBox(MatId.STONE_LIGHT, px - 0.22f, py - 0.08f, mz - 0.22f, px + 0.22f, py + 0.28f, mz + 0.22f, 0.78f, 0.76f, 0.70f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
                    }
                }
            } else {
                val mx = (x0 + x1) * 0.5f
                m.addBeam(MatId.TIMBER_DARK, mx, yMid + 0.54f, z0, mx, yMid + 0.54f, z1, 0.078f, 0.078f, 6, 0.80f, 0.68f, 0.54f)
                m.addBeam(MatId.TIMBER_DARK, mx, yMid + 1.16f, z0, mx, yMid + 1.16f, z1, 0.082f, 0.082f, 6, 0.82f, 0.70f, 0.56f)
                val posts = max(2, (abs(z1 - z0) / 3.4f).toInt())
                for (p in 0..posts) {
                    val pz = z0 + (z1 - z0) * (p.toFloat() / posts)
                    val py = m.gy(mx, pz)
                    m.addCylinder(MatId.TREE_BARK, mx, py - 0.08f, pz, 0.13f, 0.115f, 1.50f, 7, 0.76f, 0.65f, 0.52f)
                    m.addCylinder(MatId.TIMBER_DARK, mx, py + 1.40f, pz, 0.15f, 0.06f, 0.12f, 6, 0.68f, 0.56f, 0.44f)
                    if (p == 0 || p == posts) {
                        m.addBox(MatId.STONE_LIGHT, mx - 0.22f, py - 0.08f, pz - 0.22f, mx + 0.22f, py + 0.28f, pz + 0.22f, 0.78f, 0.76f, 0.70f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
                    }
                }
            }
        }
        logFence(-20.8f, -16.4f, 20.8f, -16.4f) // North
        logFence(-20.8f, -16.4f, -20.8f, 16.4f) // West
        // South fence broken cleanly for South Haulage Gate (x: -3.1..+3.1)
        logFence(-20.8f, 16.4f, -3.1f, 16.4f)
        logFence(3.1f, 16.4f, 20.8f, 16.4f)
        // East fence broken cleanly for East Lumber Gate (z: -3.1..+3.1)
        logFence(20.8f, -16.4f, 20.8f, -3.1f)
        logFence(20.8f, 3.1f, 20.8f, 16.4f)

        // 1A. Monumental East Timber Gatehouse Arch at (lx = +20.8, lz = 0.0) with Lanterns, Bollards & Sawblade Sign!
        val gx = 20.8f; val gy = m.gy(gx, 0f)
        for (sign in floatArrayOf(-1f, 1f)) {
            val pz = sign * 3.05f
            val py = m.gy(gx, pz)
            m.addBox(MatId.STONE_LIGHT, gx - 0.48f, py - 0.12f, pz - 0.48f, gx + 0.48f, py + 0.66f, pz + 0.48f, 0.80f, 0.78f, 0.72f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
            m.addBox(MatId.STONE_LIGHT, gx - 0.54f, py + 0.64f, pz - 0.54f, gx + 0.54f, py + 0.78f, pz + 0.54f, 0.88f, 0.86f, 0.80f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
            // Dressed stone wheel-guard bollard protecting gatepost from wagon axles
            m.addCylinder(MatId.STONE_LIGHT, gx + 0.56f, py - 0.06f, pz - sign * 0.42f, 0.24f, 0.16f, 0.78f, 8, 0.84f, 0.82f, 0.76f, CustomWorldMat.PALACE_LIMESTONE)
            m.addCylinder(MatId.CANVAS_COLOR, gx, py + 0.76f, pz, 0.30f, 0.30f, 0.16f, 8, 0.26f, 0.28f, 0.32f, CustomWorldMat.SMELTER_IRON)
            m.addCylinder(MatId.TREE_BARK, gx, py + 0.76f, pz, 0.28f, 0.24f, 3.74f, 9, 0.78f, 0.66f, 0.52f)
            m.addBeam(MatId.TIMBER_DARK, gx, gy + 2.85f, pz, gx, gy + 4.22f, pz - sign * 1.28f, 0.14f, 0.12f, 6, 0.78f, 0.66f, 0.52f)
            m.addBeam(MatId.TIMBER_DARK, gx + 0.26f, gy + 2.42f, pz, gx + 0.74f, gy + 2.42f, pz, 0.042f, 0.036f, 5, 0.74f, 0.62f, 0.48f)
            m.addLantern(gx + 0.70f, gy + 2.04f, pz, 0.95f)
        }
        m.addBeam(MatId.TREE_BARK, gx, gy + 4.34f, -3.70f, gx, gy + 4.34f, 3.70f, 0.24f, 0.24f, 9, 0.80f, 0.68f, 0.54f, capEnds = true)
        m.addBeam(MatId.TIMBER_BARN, gx, gy + 4.66f, -3.55f, gx, gy + 4.66f, 3.55f, 0.12f, 0.12f, 6, 0.88f, 0.76f, 0.58f)
        // Pitched terracotta shingle gatehouse hood + carved bargeboards + copper ridge cap & finial!
        m.addQuad(MatId.ROOF_TERRACOTTA, gx + 0.96f, gy + 4.34f, -3.96f, gx + 0.96f, gy + 4.34f, 3.96f, gx, gy + 5.44f, 3.96f, gx, gy + 5.44f, -3.96f, 0f, 0f, 4f, 1.5f, 0.86f, 0.58f, 0.38f)
        m.addQuad(MatId.ROOF_TERRACOTTA, gx - 0.96f, gy + 4.34f, 3.96f, gx - 0.96f, gy + 4.34f, -3.96f, gx, gy + 5.44f, -3.96f, gx, gy + 5.44f, 3.96f, 0f, 0f, 4f, 1.5f, 0.78f, 0.52f, 0.34f)
        m.addBox(MatId.ROOF_COPPER, gx - 0.11f, gy + 5.40f, -4.00f, gx + 0.11f, gy + 5.56f, 4.00f, 0.54f, 0.74f, 0.68f)
        m.addCylinder(MatId.ROOF_COPPER, gx, gy + 5.54f, 0f, 0.045f, 0.02f, 0.76f, 6, 0.58f, 0.78f, 0.72f)
        // Hanging iron-strapped sawmill guild plaque with gleaming steel sawblade emblem!
        m.addBox(MatId.TIMBER_BARN, gx - 0.08f, gy + 3.46f, -1.32f, gx + 0.08f, gy + 4.06f, 1.32f, 0.88f, 0.74f, 0.52f)
        m.addBox(MatId.CANVAS_COLOR, gx - 0.12f, gy + 3.56f, -0.82f, gx + 0.12f, gy + 3.94f, 0.82f, 0.82f, 0.86f, 0.92f, 1f, CustomWorldMat.SMELTER_IRON)

        // 1B. Matching South Haulage Timber Gate Arch at (lx = 0.0, lz = +16.4)!
        val sgz = 16.4f; val sgy = m.gy(0f, sgz)
        for (sign in floatArrayOf(-1f, 1f)) {
            val px = sign * 3.05f
            val py = m.gy(px, sgz)
            m.addBox(MatId.STONE_LIGHT, px - 0.46f, py - 0.12f, sgz - 0.46f, px + 0.46f, py + 0.62f, sgz + 0.46f, 0.80f, 0.78f, 0.72f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
            m.addBox(MatId.STONE_LIGHT, px - 0.52f, py + 0.60f, sgz - 0.52f, px + 0.52f, py + 0.74f, sgz + 0.52f, 0.88f, 0.86f, 0.80f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
            m.addCylinder(MatId.STONE_LIGHT, px - sign * 0.42f, py - 0.06f, sgz + 0.56f, 0.23f, 0.15f, 0.74f, 8, 0.84f, 0.82f, 0.76f, CustomWorldMat.PALACE_LIMESTONE)
            m.addCylinder(MatId.TREE_BARK, px, py + 0.72f, sgz, 0.26f, 0.23f, 3.60f, 8, 0.78f, 0.66f, 0.52f)
            m.addBeam(MatId.TIMBER_DARK, px, sgy + 2.84f, sgz, px - sign * 1.22f, sgy + 4.12f, sgz, 0.13f, 0.115f, 6, 0.78f, 0.66f, 0.52f)
            m.addLantern(px, sgy + 2.15f, sgz + 0.58f, 0.90f)
        }
        m.addBeam(MatId.TREE_BARK, -3.60f, sgy + 4.22f, sgz, 3.60f, sgy + 4.22f, sgz, 0.23f, 0.23f, 8, 0.80f, 0.68f, 0.54f, capEnds = true)
        m.addQuad(MatId.ROOF_TERRACOTTA, -3.88f, sgy + 4.24f, sgz + 0.88f, 3.88f, sgy + 4.24f, sgz + 0.88f, 3.88f, sgy + 5.24f, sgz, -3.88f, sgy + 5.24f, sgz, 0f, 0f, 4f, 1.5f, 0.86f, 0.58f, 0.38f)
        m.addQuad(MatId.ROOF_TERRACOTTA, 3.88f, sgy + 4.24f, sgz - 0.88f, -3.88f, sgy + 4.24f, sgz - 0.88f, -3.88f, sgy + 5.24f, sgz, 3.88f, sgy + 5.24f, sgz, 0f, 0f, 4f, 1.5f, 0.78f, 0.52f, 0.34f)
        m.addBox(MatId.ROOF_COPPER, -3.92f, sgy + 5.20f, sgz - 0.10f, 3.92f, sgy + 5.36f, sgz + 0.10f, 0.54f, 0.74f, 0.68f)
        m.addCylinder(MatId.ROOF_COPPER, 0f, sgy + 5.34f, sgz, 0.045f, 0.02f, 0.72f, 6, 0.58f, 0.78f, 0.72f)
    }

    private fun buildWaterPoweredSawmillHall(m: WorldSawmillYardBuilder.SawmillMeshBuilder) {
        val x0 = -8.4f; val x1 = 8.4f
        val z0 = -12.0f; val z1 = -3.2f
        val zMid = (z0 + z1) * 0.5f
        val y0 = m.gy(0f, zMid) + 0.05f
        val yDeck = y0 + 0.86f
        val yMidFloor = yDeck + 2.48f
        val yEave = y0 + 5.50f
        val yRidge = y0 + 9.05f

        m.addShadowBlob(0f, zMid + 0.6f, 9.8f, 5.6f)

        // 1. Dressed Ashlar Stone Foundation, Corner Quoins, Water-Table Molding & Plank Sawing Deck + Timber Steps!
        m.addBox(MatId.STONE_LIGHT, x0 - 0.30f, y0 - 0.24f, z0 - 0.30f, x1 + 0.30f, yDeck - 0.16f, z1 + 0.30f, 0.82f, 0.80f, 0.74f, 0.45f, CustomWorldMat.FORTRESS_ASHLAR)
        m.addBox(MatId.STONE_LIGHT, x0 - 0.38f, yDeck - 0.24f, z0 - 0.38f, x1 + 0.38f, yDeck - 0.11f, z1 + 0.38f, 0.88f, 0.86f, 0.80f, 0.50f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.TIMBER_BARN, x0 - 0.12f, yDeck - 0.11f, z0 - 0.12f, x1 + 0.12f, yDeck, z1 + 0.12f, 0.92f, 0.80f, 0.60f, 0.45f)
        // Heavy timber plank access steps + oak handrails leading up to the sawing floor on the South front!
        for (st in 0 until 4) {
            val syTop = y0 + 0.20f + st * 0.19f
            val szFront = z1 + 1.12f - st * 0.25f
            m.addBox(MatId.TIMBER_BARN, -2.38f, syTop - 0.17f, szFront - 0.27f, -0.52f, syTop, szFront, 0.88f, 0.76f, 0.58f)
        }
        for (rx in floatArrayOf(-2.40f, -0.50f)) {
            m.addCylinder(MatId.TIMBER_DARK, rx, y0, z1 + 1.08f, 0.058f, 0.055f, 1.12f, 6, 0.74f, 0.62f, 0.48f)
            m.addBeam(MatId.TIMBER_DARK, rx, y0 + 1.08f, z1 + 1.08f, rx, yDeck + 0.94f, z1 - 0.14f, 0.050f, 0.050f, 5, 0.76f, 0.64f, 0.50f)
        }

        // 2. Jettied Two-Story Fachwerk Half-Timbered Master-Sawyer Office & Gear-House (x: -8.4..-2.8)!
        val ox1 = -2.8f
        // Ground-floor warm lime plaster + slightly jettied overhanging upper story
        m.addBox(MatId.WALL_CREAM, x0, yDeck, z0, ox1, yMidFloor, z1, 0.95f, 0.91f, 0.81f, 0.36f)
        val jx0 = x0 - 0.26f; val jz0 = z0 - 0.24f; val jz1 = z1 + 0.24f
        m.addBox(MatId.WALL_CREAM, jx0, yMidFloor, jz0, ox1, yEave, jz1, 0.97f, 0.93f, 0.83f, 0.36f)
        // Corner stone quoins anchoring ground-floor office masonry corners
        for (q in 0..3) {
            val qy = yDeck + 0.08f + q * 0.58f
            val qw = if (q % 2 == 0) 0.44f else 0.30f
            m.addBox(MatId.STONE_LIGHT, x0 - 0.06f, qy, z1 - 0.26f, x0 + qw, qy + 0.46f, z1 + 0.08f, 0.88f, 0.86f, 0.78f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
            m.addBox(MatId.STONE_LIGHT, x0 - 0.06f, qy, z0 - 0.08f, x0 + qw, qy + 0.46f, z0 + 0.26f, 0.86f, 0.84f, 0.76f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
        }
        // Authentic Half-Timbered Fachwerk Oak Framing + Carved Jetty Corbel Brackets + St. Andrew's Cross Braces!
        val postXs = floatArrayOf(x0 + 0.06f, -6.55f, -4.65f, ox1 - 0.06f)
        for (px in postXs) {
            m.addBox(MatId.TIMBER_DARK, px - 0.11f, yDeck, z1 - 0.02f, px + 0.11f, yMidFloor, z1 + 0.10f, 0.70f, 0.56f, 0.42f)
            m.addBox(MatId.TIMBER_DARK, px - 0.11f, yDeck, z0 - 0.10f, px + 0.11f, yMidFloor, z0 + 0.02f, 0.68f, 0.54f, 0.40f)
            // Upper jettied story vertical Fachwerk posts + carved oak jetty corbels
            val upX = if (px < -8.0f) jx0 + 0.08f else px
            m.addBox(MatId.TIMBER_DARK, upX - 0.11f, yMidFloor, jz1 - 0.02f, upX + 0.11f, yEave, jz1 + 0.10f, 0.70f, 0.56f, 0.42f)
            m.addBox(MatId.TIMBER_DARK, upX - 0.11f, yMidFloor, jz0 - 0.10f, upX + 0.11f, yEave, jz0 + 0.02f, 0.68f, 0.54f, 0.40f)
            m.addBeam(MatId.TIMBER_DARK, px, yMidFloor - 0.52f, z1, upX, yMidFloor + 0.02f, jz1 + 0.04f, 0.085f, 0.085f, 5, 0.74f, 0.60f, 0.46f)
            m.addBeam(MatId.TIMBER_DARK, px, yMidFloor - 0.52f, z0, upX, yMidFloor + 0.02f, jz0 - 0.04f, 0.085f, 0.085f, 5, 0.72f, 0.58f, 0.44f)
        }
        val postZs = floatArrayOf(z0 + 0.06f, -9.1f, -6.1f, z1 - 0.06f)
        for (pz in postZs) {
            m.addBox(MatId.TIMBER_DARK, x0 - 0.10f, yDeck, pz - 0.11f, x0 + 0.02f, yMidFloor, pz + 0.11f, 0.68f, 0.54f, 0.40f)
            m.addBox(MatId.TIMBER_DARK, jx0 - 0.10f, yMidFloor, pz - 0.11f, jx0 + 0.02f, yEave, pz + 0.11f, 0.68f, 0.54f, 0.40f)
            m.addBeam(MatId.TIMBER_DARK, x0, yMidFloor - 0.52f, pz, jx0 - 0.04f, yMidFloor + 0.02f, pz, 0.085f, 0.085f, 5, 0.72f, 0.58f, 0.44f)
        }
        // Horizontal bressummer floor-belt, mid-rail & wall-plate oak beams wrapping all exposed office walls
        m.addBox(MatId.TIMBER_DARK, x0 - 0.12f, yDeck - 0.02f, z0 - 0.12f, ox1 + 0.12f, yDeck + 0.16f, z1 + 0.12f, 0.70f, 0.56f, 0.42f)
        for (by in floatArrayOf(yMidFloor, yEave - 0.12f)) {
            m.addBox(MatId.TIMBER_DARK, jx0 - 0.12f, by - 0.12f, jz1 - 0.02f, ox1 + 0.12f, by + 0.12f, jz1 + 0.13f, 0.72f, 0.58f, 0.44f)
            m.addBox(MatId.TIMBER_DARK, jx0 - 0.12f, by - 0.12f, jz0 - 0.13f, ox1 + 0.12f, by + 0.12f, jz0 + 0.02f, 0.70f, 0.56f, 0.42f)
            m.addBox(MatId.TIMBER_DARK, jx0 - 0.13f, by - 0.12f, jz0 - 0.12f, jx0 + 0.02f, by + 0.12f, jz1 + 0.12f, 0.70f, 0.56f, 0.42f)
        }
        // St. Andrew's X-bracing & diagonal knee braces on upper jettied South & West Fachwerk bays!
        m.addBeam(MatId.TIMBER_DARK, jx0 + 0.14f, yMidFloor + 0.10f, jz1 + 0.06f, -6.62f, yEave - 0.18f, jz1 + 0.06f, 0.072f, 0.072f, 4, 0.72f, 0.58f, 0.44f)
        m.addBeam(MatId.TIMBER_DARK, -6.62f, yMidFloor + 0.10f, jz1 + 0.06f, jx0 + 0.14f, yEave - 0.18f, jz1 + 0.06f, 0.072f, 0.072f, 4, 0.72f, 0.58f, 0.44f)
        m.addBeam(MatId.TIMBER_DARK, ox1 - 0.12f, yMidFloor + 0.10f, jz1 + 0.06f, -4.58f, yEave - 0.18f, jz1 + 0.06f, 0.072f, 0.072f, 4, 0.72f, 0.58f, 0.44f)
        m.addBeam(MatId.TIMBER_DARK, -4.58f, yMidFloor + 0.10f, jz1 + 0.06f, ox1 - 0.12f, yEave - 0.18f, jz1 + 0.06f, 0.072f, 0.072f, 4, 0.72f, 0.58f, 0.44f)
        m.addBeam(MatId.TIMBER_DARK, jx0 - 0.06f, yMidFloor + 0.10f, jz0 + 0.16f, jx0 - 0.06f, yEave - 0.18f, -9.15f, 0.072f, 0.072f, 4, 0.70f, 0.56f, 0.42f)
        m.addBeam(MatId.TIMBER_DARK, jx0 - 0.06f, yMidFloor + 0.10f, jz1 - 0.16f, jx0 - 0.06f, yEave - 0.18f, -6.05f, 0.072f, 0.072f, 4, 0.70f, 0.56f, 0.42f)

        // Photorealistic 6-Pane European Casement Windows (Sky-Reflective Glass, Curtains, Shutters & Flower Boxes!)
        m.addCasementWindowZ(-7.15f, yDeck + 0.76f, z1, 1.24f, 1.24f, facingSouth = true, withShutters = true, withFlowerBox = false)
        m.addCasementWindowZ(-5.60f, yMidFloor + 0.52f, jz1, 1.44f, 1.32f, facingSouth = true, withShutters = true, withFlowerBox = true)
        m.addCasementWindowZ(-5.60f, yMidFloor + 0.52f, jz0, 1.36f, 1.26f, facingSouth = false, withShutters = true, withFlowerBox = false)
        m.addCasementWindowX(jx0, yMidFloor + 0.52f, zMid, 1.42f, 1.32f, facingEast = false, withShutters = true)
        m.addCasementWindowX(x0, yDeck + 0.76f, zMid, 1.28f, 1.22f, facingEast = false, withShutters = true)

        // Recessed Heavy Oak Panel Office Door on South Wall with Stone Surround, Iron Straps, Brass Ring & Canopy!
        val dx = -3.72f
        m.addBox(MatId.STONE_LIGHT, dx - 0.70f, yDeck, z1 - 0.02f, dx + 0.70f, yDeck + 2.26f, z1 + 0.14f, 0.88f, 0.86f, 0.80f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.TIMBER_DARK, dx - 0.56f, yDeck + 0.02f, z1 + 0.04f, dx + 0.56f, yDeck + 2.14f, z1 + 0.15f, 0.66f, 0.52f, 0.38f)
        m.addBox(MatId.TIMBER_BARN, dx - 0.48f, yDeck + 0.06f, z1 + 0.06f, dx + 0.48f, yDeck + 2.06f, z1 + 0.16f, 0.76f, 0.58f, 0.40f)
        for (hy in floatArrayOf(yDeck + 0.48f, yDeck + 1.62f)) {
            m.addBox(MatId.CANVAS_COLOR, dx - 0.46f, hy - 0.04f, z1 + 0.15f, dx + 0.20f, hy + 0.04f, z1 + 0.19f, 0.24f, 0.26f, 0.30f, 1f, CustomWorldMat.SMELTER_IRON)
        }
        m.addSphere(MatId.CANVAS_COLOR, dx + 0.32f, yDeck + 1.06f, z1 + 0.20f, 0.055f, 0.055f, 0.04f, 3, 6, 0.94f, 0.78f, 0.30f, CustomWorldMat.PALACE_GOLD)
        // Small pitched terracotta door rain awning + warm wrought-iron wall lantern!
        m.addQuad(MatId.ROOF_TERRACOTTA, dx - 0.88f, yDeck + 2.18f, z1 + 0.92f, dx + 0.88f, yDeck + 2.18f, z1 + 0.92f, dx + 0.88f, yDeck + 2.54f, z1, dx - 0.88f, yDeck + 2.54f, z1, 0f, 0f, 2f, 1f, 0.84f, 0.56f, 0.36f)
        m.addLantern(dx + 0.84f, yDeck + 1.70f, z1 + 0.26f, 0.84f)
        // SIGNATURE 3D WROUGHT-IRON SAWMILL GUILD SIGN (Serrated Circular Sawblade & Crossed Axes)!
        WorldSawmillDetails.addCircularSawGuildSign(m, ox1 - 0.12f, yMidFloor + 0.88f, jz1 + 0.08f, extendDirZ = 1f)

        // Corbeled Brick Heating Stove Chimney with Iron Tension Bands, Stone Collar & Twin Terracotta Pots!
        val chX = -7.25f; val chZ = -9.65f
        m.addBox(MatId.CHIMNEY_BRICK, chX - 0.64f, yEave - 0.4f, chZ - 0.64f, chX + 0.64f, yRidge + 1.85f, chZ + 0.64f, 0.88f, 0.54f, 0.42f, 0.55f, CustomWorldMat.SMELTER_BRICK)
        for (by in floatArrayOf(yRidge + 0.45f, yRidge + 1.25f)) {
            m.addBox(MatId.CANVAS_COLOR, chX - 0.68f, by, chZ - 0.68f, chX + 0.68f, by + 0.09f, chZ + 0.68f, 0.24f, 0.26f, 0.30f, 1f, CustomWorldMat.SMELTER_IRON)
        }
        m.addBox(MatId.STONE_LIGHT, chX - 0.76f, yRidge + 1.74f, chZ - 0.76f, chX + 0.76f, yRidge + 1.98f, chZ + 0.76f, 0.88f, 0.86f, 0.80f, 0.6f, CustomWorldMat.PALACE_LIMESTONE)
        m.addCylinder(MatId.ROOF_TERRACOTTA, chX - 0.24f, yRidge + 1.98f, chZ, 0.16f, 0.13f, 0.56f, 8, 0.86f, 0.54f, 0.38f)
        m.addCylinder(MatId.ROOF_TERRACOTTA, chX + 0.24f, yRidge + 1.98f, chZ, 0.16f, 0.13f, 0.56f, 8, 0.86f, 0.54f, 0.38f)

        // 3. Open-Sided King-Post Truss Sawing Hall (x: -2.8..+8.4) with Stone Plinths, Overhead Log Hoist & Lanterns!
        val colXs = floatArrayOf(-2.8f, 0.9f, 4.6f, 8.2f)
        for (cx in colXs) {
            for (cz in floatArrayOf(z0 + 0.26f, z1 - 0.26f)) {
                m.addBox(MatId.STONE_LIGHT, cx - 0.26f, yDeck, cz - 0.26f, cx + 0.26f, yDeck + 0.34f, cz + 0.26f, 0.84f, 0.82f, 0.76f, 0.6f, CustomWorldMat.PALACE_LIMESTONE)
                m.addCylinder(MatId.CANVAS_COLOR, cx, yDeck + 0.32f, cz, 0.21f, 0.21f, 0.14f, 8, 0.24f, 0.26f, 0.30f, CustomWorldMat.SMELTER_IRON)
                m.addCylinder(MatId.TIMBER_DARK, cx, yDeck + 0.34f, cz, 0.19f, 0.17f, yEave - yDeck - 0.34f, 8, 0.76f, 0.64f, 0.50f)
            }
            // Full Exposed King-Post Roof Truss: tie beam + central king post + twin diagonal struts + knee braces!
            m.addBeam(MatId.TIMBER_DARK, cx, yEave - 0.22f, z0, cx, yEave - 0.22f, z1, 0.16f, 0.16f, 6, 0.76f, 0.64f, 0.50f)
            m.addCylinder(MatId.TIMBER_DARK, cx, yEave - 0.22f, zMid, 0.13f, 0.12f, yRidge - yEave + 0.12f, 6, 0.78f, 0.66f, 0.52f)
            m.addBeam(MatId.TIMBER_BARN, cx, yEave + 0.12f, zMid, cx, yEave + 1.95f, zMid + 2.20f, 0.10f, 0.10f, 5, 0.84f, 0.72f, 0.56f)
            m.addBeam(MatId.TIMBER_BARN, cx, yEave + 0.12f, zMid, cx, yEave + 1.95f, zMid - 2.20f, 0.10f, 0.10f, 5, 0.84f, 0.72f, 0.56f)
            m.addBeam(MatId.TIMBER_DARK, cx, yEave - 1.48f, z1 - 0.26f, cx, yEave - 0.22f, z1 - 1.54f, 0.095f, 0.095f, 5, 0.78f, 0.66f, 0.52f)
            m.addBeam(MatId.TIMBER_DARK, cx, yEave - 1.48f, z0 + 0.26f, cx, yEave - 0.22f, z0 + 1.54f, 0.095f, 0.095f, 5, 0.78f, 0.66f, 0.52f)
        }
        // Overhead Iron Monorail Log-Hoist I-Beam & Trolley suspended beneath the sawing-hall trusses!
        m.addBox(MatId.CANVAS_COLOR, -2.6f, yEave - 0.44f, zMid - 0.08f, 8.2f, yEave - 0.26f, zMid + 0.08f, 0.26f, 0.29f, 0.34f, 1f, CustomWorldMat.SMELTER_IRON)
        m.addBox(MatId.CANVAS_COLOR, -0.45f, yEave - 0.62f, zMid - 0.20f, 0.15f, yEave - 0.36f, zMid + 0.20f, 0.32f, 0.35f, 0.40f, 1f, CustomWorldMat.SMELTER_IRON)
        m.addBeam(MatId.CANVAS_COLOR, -0.15f, yEave - 0.62f, zMid, -0.15f, yDeck + 1.65f, zMid, 0.022f, 0.022f, 4, 0.28f, 0.30f, 0.35f, CustomWorldMat.SMELTER_IRON)

        // Horizontal longitudinal top wall plates & overhanging carved rafter tails along both eaves!
        m.addBeam(MatId.TIMBER_DARK, -2.9f, yEave - 0.12f, z1 - 0.26f, 8.3f, yEave - 0.12f, z1 - 0.26f, 0.16f, 0.16f, 6, 0.76f, 0.64f, 0.50f)
        m.addBeam(MatId.TIMBER_DARK, -2.9f, yEave - 0.12f, z0 + 0.26f, 8.3f, yEave - 0.12f, z0 + 0.26f, 0.16f, 0.16f, 6, 0.76f, 0.64f, 0.50f)
        var rx = x0 - 0.35f
        while (rx <= x1 + 0.55f) {
            m.addBeam(MatId.TIMBER_DARK, rx, yEave + 0.10f, z1 - 0.20f, rx, yEave - 0.22f, z1 + 0.94f, 0.068f, 0.062f, 4, 0.72f, 0.60f, 0.46f)
            m.addBeam(MatId.TIMBER_DARK, rx, yEave + 0.10f, z0 + 0.20f, rx, yEave - 0.22f, z0 - 0.94f, 0.068f, 0.062f, 4, 0.70f, 0.58f, 0.44f)
            rx += 1.42f
        }
        // Warm hanging work lanterns illuminating the open sawing floor + Sawyer's Tally Workbench!
        m.addLantern(0.9f, yEave - 0.85f, z1 - 0.38f, 0.88f)
        m.addLantern(4.6f, yEave - 0.85f, z1 - 0.38f, 0.88f)
        // Carpenter's Measuring & Tally Workbench tucked on the North rear edge of the sawing deck
        m.addBox(MatId.TIMBER_DARK, -1.6f, yDeck, z0 + 0.45f, 1.2f, yDeck + 0.82f, z0 + 1.25f, 0.74f, 0.60f, 0.46f)
        m.addBox(MatId.TIMBER_BARN, -1.68f, yDeck + 0.82f, z0 + 0.40f, 1.28f, yDeck + 0.92f, z0 + 1.30f, 0.90f, 0.78f, 0.58f)
        m.addBox(MatId.CANVAS_COLOR, -0.4f, yDeck + 0.92f, z0 + 0.66f, 0.22f, yDeck + 0.97f, z0 + 1.04f, 0.95f, 0.92f, 0.82f)

        // 4. Steep Terracotta Shingle Gable Roof, Carved Bargeboards & Glazed Louvered Clerestory Monitor Roof!
        val rx0 = jx0 - 0.64f; val rx1 = x1 + 1.08f
        val rzF = jz1 + 0.82f; val rzB = jz0 - 0.82f
        m.addQuad(MatId.ROOF_TERRACOTTA, rx0, yEave - 0.16f, rzF, rx1, yEave - 0.16f, rzF, rx1, yRidge, zMid, rx0, yRidge, zMid, 0f, 0f, 8f, 3.5f, 0.86f, 0.58f, 0.38f)
        m.addQuad(MatId.ROOF_TERRACOTTA, rx1, yEave - 0.16f, rzB, rx0, yEave - 0.16f, rzB, rx0, yRidge, zMid, rx1, yRidge, zMid, 0f, 0f, 8f, 3.5f, 0.80f, 0.54f, 0.34f)
        // Timber gable infills with Fachwerk gable-truss bracing + thick carved oak gable bargeboards & crossed wind-boards!
        m.addTri(MatId.WALL_CREAM, jx0, yEave, jz0, jx0, yEave, jz1, jx0, yRidge, zMid, 0f, 0f, 3f, 0f, 1.5f, 2f, 0.95f, 0.90f, 0.80f)
        m.addCylinder(MatId.TIMBER_DARK, jx0 - 0.04f, yEave, zMid, 0.10f, 0.10f, yRidge - yEave, 5, 0.70f, 0.56f, 0.42f)
        m.addBeam(MatId.TIMBER_DARK, jx0 - 0.04f, yEave + 1.45f, zMid - 2.35f, jx0 - 0.04f, yEave + 1.45f, zMid + 2.35f, 0.085f, 0.085f, 5, 0.70f, 0.56f, 0.42f)
        m.addTri(MatId.TIMBER_BARN, x1, yEave, z1, x1, yEave, z0, x1, yRidge, zMid, 0f, 0f, 3f, 0f, 1.5f, 2f, 0.88f, 0.76f, 0.58f)
        for (gxB in floatArrayOf(rx0 + 0.04f, rx1 - 0.04f)) {
            m.addBeam(MatId.TIMBER_DARK, gxB, yEave - 0.18f, rzF, gxB, yRidge + 0.08f, zMid, 0.115f, 0.115f, 5, 0.70f, 0.56f, 0.42f)
            m.addBeam(MatId.TIMBER_DARK, gxB, yEave - 0.18f, rzB, gxB, yRidge + 0.08f, zMid, 0.115f, 0.115f, 5, 0.70f, 0.56f, 0.42f)
            // Sculpted Alpine crossed gable wind-boards rising above the apex!
            m.addBeam(MatId.TIMBER_DARK, gxB, yRidge - 0.16f, zMid - 0.28f, gxB, yRidge + 0.64f, zMid + 0.34f, 0.065f, 0.055f, 4, 0.72f, 0.58f, 0.44f)
            m.addBeam(MatId.TIMBER_DARK, gxB, yRidge - 0.16f, zMid + 0.28f, gxB, yRidge + 0.64f, zMid - 0.34f, 0.065f, 0.055f, 4, 0.72f, 0.58f, 0.44f)
        }
        // Projecting East Gable Hoist Beam + Iron Sheave Pulley over the wheelhouse!
        m.addBeam(MatId.TIMBER_DARK, x1 - 0.4f, yRidge - 0.68f, zMid, x1 + 2.40f, yRidge - 0.68f, zMid, 0.125f, 0.105f, 6, 0.74f, 0.62f, 0.48f, capEnds = true)
        m.addCylinder(MatId.CANVAS_COLOR, x1 + 2.10f, yRidge - 1.00f, zMid, 0.17f, 0.17f, 0.10f, 8, 0.28f, 0.30f, 0.35f, CustomWorldMat.SMELTER_IRON)

        // Raised Glazed & Louvered Sawdust-Ventilation Clerestory Monitor Roof running along the main ridge!
        val mx0 = -5.6f; val mx1 = 6.2f
        val mz0 = zMid - 1.18f; val mz1 = zMid + 1.18f
        val mBase = yRidge - 0.64f; val mEave = yRidge + 0.72f; val mTop = yRidge + 1.64f
        m.addBox(MatId.TIMBER_DARK, mx0, mBase, mz0, mx1, mEave, mz1, 0.72f, 0.60f, 0.46f)
        // Sky-reflective glazed clerestory panes with white mullions along South & North monitor walls!
        var lx = mx0 + 0.42f
        while (lx < mx1 - 0.62f) {
            m.addGradientQuad(MatId.CANVAS_COLOR, lx, mBase + 0.36f, mz1 + 0.03f, lx + 0.98f, mBase + 0.36f, mz1 + 0.03f, lx + 0.98f, mEave - 0.12f, mz1 + 0.03f, lx, mEave - 0.12f, mz1 + 0.03f, 0.24f, 0.34f, 0.46f, 0.64f, 0.80f, 0.94f)
            m.addGradientQuad(MatId.CANVAS_COLOR, lx + 0.98f, mBase + 0.36f, mz0 - 0.03f, lx, mBase + 0.36f, mz0 - 0.03f, lx, mEave - 0.12f, mz0 - 0.03f, lx + 0.98f, mEave - 0.12f, mz0 - 0.03f, 0.22f, 0.32f, 0.44f, 0.58f, 0.74f, 0.88f)
            m.addBox(MatId.WALL_CREAM, lx + 0.47f, mBase + 0.34f, mz1 + 0.01f, lx + 0.52f, mEave - 0.10f, mz1 + 0.06f, 0.96f, 0.94f, 0.88f)
            lx += 1.48f
        }
        m.addQuad(MatId.ROOF_TERRACOTTA, mx0 - 0.44f, mEave - 0.04f, mz1 + 0.46f, mx1 + 0.44f, mEave - 0.04f, mz1 + 0.46f, mx1 + 0.44f, mTop, zMid, mx0 - 0.44f, mTop, zMid, 0f, 0f, 5f, 1.5f, 0.86f, 0.58f, 0.38f)
        m.addQuad(MatId.ROOF_TERRACOTTA, mx1 + 0.44f, mEave - 0.04f, mz0 - 0.46f, mx0 - 0.44f, mEave - 0.04f, mz0 - 0.46f, mx0 - 0.44f, mTop, zMid, mx1 + 0.44f, mTop, zMid, 0f, 0f, 5f, 1.5f, 0.80f, 0.54f, 0.34f)
        m.addBox(MatId.ROOF_COPPER, mx0 - 0.48f, mTop - 0.02f, zMid - 0.12f, mx1 + 0.48f, mTop + 0.15f, zMid + 0.12f, 0.54f, 0.74f, 0.68f)
        // Copper ridge finial, gilded orb & wrought-iron weathervane arrow atop the clerestory monitor!
        m.addCylinder(MatId.ROOF_COPPER, 0.3f, mTop + 0.10f, zMid, 0.055f, 0.028f, 1.25f, 6, 0.58f, 0.78f, 0.72f)
        m.addSphere(MatId.CANVAS_COLOR, 0.3f, mTop + 0.58f, zMid, 0.17f, 0.17f, 0.17f, 4, 7, 0.96f, 0.80f, 0.28f, CustomWorldMat.PALACE_GOLD)
        m.addBeam(MatId.CANVAS_COLOR, -0.46f, mTop + 1.12f, zMid, 1.10f, mTop + 1.12f, zMid, 0.026f, 0.026f, 4, 0.24f, 0.26f, 0.30f, CustomWorldMat.SMELTER_IRON)

        // 5. Museum-Grade Mechanical 4-Blade Reciprocating Gang-Saw, Sawdust Hopper, Log Carriage & Cogwheel Gear-Train!
        val sawX = 3.2f
        var slX = -2.0f
        while (slX <= 7.6f) {
            m.addBox(MatId.TIMBER_DARK, slX - 0.09f, yDeck, zMid - 0.84f, slX + 0.09f, yDeck + 0.09f, zMid + 0.84f, 0.70f, 0.58f, 0.44f)
            slX += 0.92f
        }
        m.addBeam(MatId.CANVAS_COLOR, -2.1f, yDeck + 0.13f, zMid - 0.58f, 7.8f, yDeck + 0.13f, zMid - 0.58f, 0.048f, 0.048f, 5, 0.36f, 0.40f, 0.46f, CustomWorldMat.SMELTER_IRON)
        m.addBeam(MatId.CANVAS_COLOR, -2.1f, yDeck + 0.13f, zMid + 0.58f, 7.8f, yDeck + 0.13f, zMid + 0.58f, 0.048f, 0.048f, 5, 0.36f, 0.40f, 0.46f, CustomWorldMat.SMELTER_IRON)

        // Sawdust Funnel Chute & Overflowing Golden Sawdust Pile spilling right underneath the 4 blades!
        m.addBox(MatId.TIMBER_DARK, sawX - 0.65f, y0 + 0.06f, zMid - 0.75f, sawX + 0.65f, yDeck - 0.10f, zMid + 0.75f, 0.68f, 0.54f, 0.40f)
        m.addSphere(MatId.DIRT_ROAD, sawX, y0 + 0.14f, zMid + 0.92f, 0.78f, 0.42f, 0.65f, 4, 7, 0.98f, 0.86f, 0.50f, CustomWorldMat.STABLE_SAND)

        // Heavy Iron-Strapped Vertical Gang-Saw Frame with 4 gleaming serrated steel saw blades & tension buckles!
        for (side in floatArrayOf(-1f, 1f)) {
            val gz = zMid + side * 1.12f
            m.addBox(MatId.TIMBER_DARK, sawX - 0.22f, yDeck, gz - 0.15f, sawX + 0.22f, yEave - 0.20f, gz + 0.15f, 0.72f, 0.58f, 0.44f)
            m.addBox(MatId.CANVAS_COLOR, sawX - 0.10f, yDeck + 0.12f, gz - side * 0.17f, sawX + 0.10f, yDeck + 3.55f, gz - side * 0.12f, 0.30f, 0.34f, 0.40f, 1f, CustomWorldMat.SMELTER_IRON)
            m.addBeam(MatId.TIMBER_DARK, sawX - 1.55f, yDeck + 0.12f, gz, sawX - 0.12f, yDeck + 2.95f, gz, 0.11f, 0.10f, 5, 0.74f, 0.62f, 0.48f)
        }
        m.addBox(MatId.TIMBER_DARK, sawX - 0.24f, yDeck + 3.00f, zMid - 1.24f, sawX + 0.24f, yDeck + 3.34f, zMid + 1.24f, 0.78f, 0.66f, 0.50f)
        m.addBox(MatId.CANVAS_COLOR, sawX - 0.26f, yDeck + 3.03f, zMid - 1.26f, sawX + 0.26f, yDeck + 3.30f, zMid - 1.08f, 0.28f, 0.30f, 0.35f, 1f, CustomWorldMat.SMELTER_IRON)
        m.addBox(MatId.CANVAS_COLOR, sawX - 0.26f, yDeck + 3.03f, zMid + 1.08f, sawX + 0.26f, yDeck + 3.30f, zMid + 1.26f, 0.28f, 0.30f, 0.35f, 1f, CustomWorldMat.SMELTER_IRON)
        m.addBox(MatId.TIMBER_DARK, sawX - 0.16f, yDeck + 0.22f, zMid - 0.96f, sawX + 0.16f, yDeck + 0.36f, zMid + 0.96f, 0.74f, 0.62f, 0.48f)
        for (bi in 0 until 4) {
            val bz = zMid + (bi - 1.5f) * 0.185f
            m.addBox(MatId.CANVAS_COLOR, sawX - 0.05f, yDeck + 0.32f, bz - 0.015f, sawX + 0.09f, yDeck + 3.04f, bz + 0.015f, 0.82f, 0.87f, 0.94f, 1f, CustomWorldMat.SMELTER_IRON)
            m.addCylinder(MatId.CANVAS_COLOR, sawX + 0.02f, yDeck + 3.32f, bz, 0.048f, 0.048f, 0.22f, 6, 0.90f, 0.74f, 0.30f, CustomWorldMat.PALACE_GOLD)
        }

        // Wheeled Oak Log Carriage + Iron Dog-Clamps feeding a huge stripped pine trunk into the 4 blades!
        m.addBox(MatId.TIMBER_DARK, -1.75f, yDeck + 0.24f, zMid - 0.64f, 2.55f, yDeck + 0.40f, zMid + 0.64f, 0.76f, 0.64f, 0.48f)
        for (wxC in floatArrayOf(-1.40f, 0.35f, 2.15f)) {
            for (wzC in floatArrayOf(zMid - 0.58f, zMid + 0.58f)) {
                m.addCylinder(MatId.CANVAS_COLOR, wxC, yDeck + 0.13f, wzC, 0.15f, 0.15f, 0.08f, 8, 0.28f, 0.30f, 0.35f, CustomWorldMat.SMELTER_IRON)
            }
            m.addBox(MatId.CANVAS_COLOR, wxC - 0.06f, yDeck + 0.38f, zMid - 0.42f, wxC + 0.06f, yDeck + 0.82f, zMid - 0.34f, 0.28f, 0.30f, 0.35f, 1f, CustomWorldMat.SMELTER_IRON)
            m.addBox(MatId.CANVAS_COLOR, wxC - 0.06f, yDeck + 0.38f, zMid + 0.34f, wxC + 0.06f, yDeck + 0.82f, zMid + 0.42f, 0.28f, 0.30f, 0.35f, 1f, CustomWorldMat.SMELTER_IRON)
        }
        m.addBeam(MatId.TREE_BARK, -1.55f, yDeck + 0.74f, zMid, sawX + 0.08f, yDeck + 0.74f, zMid, 0.38f, 0.36f, 10, 0.82f, 0.70f, 0.54f, capEnds = true)
        for (rIdx in 0 until 5) {
            val rxRoll = sawX + 0.85f + rIdx * 0.82f
            m.addBeam(MatId.TIMBER_BARN, rxRoll, yDeck + 0.36f, zMid - 0.56f, rxRoll, yDeck + 0.36f, zMid + 0.56f, 0.085f, 0.085f, 8, 0.86f, 0.74f, 0.56f, capEnds = true)
        }
        for (pi in 0 until 4) {
            val pz = zMid + (pi - 1.5f) * 0.185f
            m.addBox(MatId.TIMBER_BARN, sawX + 0.06f, yDeck + 0.44f, pz - 0.068f, 7.55f, yDeck + 1.06f, pz + 0.068f, 0.99f - (pi % 2) * 0.03f, 0.88f, 0.62f)
        }

        // Horizontal Oak Driveshaft, Iron Crank, Massive Spoked Flywheel & Interlocking Wooden Cogwheel Gear-Train!
        val wheelHubY = m.gy(WHEEL_LOCAL_X, WHEEL_LOCAL_Z) + WHEEL_HUB_Y_OFFSET
        m.addBeam(MatId.TIMBER_DARK, sawX - 0.4f, wheelHubY, WHEEL_LOCAL_Z, WHEEL_LOCAL_X + 0.68f, wheelHubY, WHEEL_LOCAL_Z, 0.23f, 0.23f, 10, 0.74f, 0.62f, 0.48f, capEnds = true)
        // Massive toothed wooden spur-gear cogwheel + heavy iron-rimmed flywheel inside East gear bay!
        m.addSpokedWheel(6.85f, wheelHubY, WHEEL_LOCAL_Z, 1.32f, 0.24f, 8, withCogTeeth = true)
        m.addSpokedWheel(5.45f, wheelHubY, WHEEL_LOCAL_Z, 1.08f, 0.18f, 10, withCogTeeth = false)
        // Upper counter-shaft & meshing pinion gear + crank pitman rod linking gear train to gang-saw!
        val upShaftY = wheelHubY + 1.62f
        m.addSpokedWheel(6.85f, upShaftY, WHEEL_LOCAL_Z, 0.52f, 0.22f, 6, withCogTeeth = true)
        m.addBeam(MatId.TIMBER_DARK, sawX - 0.1f, upShaftY, WHEEL_LOCAL_Z, 7.35f, upShaftY, WHEEL_LOCAL_Z, 0.11f, 0.11f, 8, 0.76f, 0.64f, 0.50f, capEnds = true)
        m.addBeam(MatId.CANVAS_COLOR, sawX + 0.06f, upShaftY, WHEEL_LOCAL_Z + 0.28f, sawX + 0.02f, yDeck + 3.16f, zMid, 0.055f, 0.055f, 6, 0.30f, 0.34f, 0.40f, CustomWorldMat.SMELTER_IRON)
    }

    fun buildSawmillWheelMesh(): SawmillWheelMesh =
        WorldSawmillYardBuilder.buildSawmillWheelMesh()

    fun buildSawmillWorkerUnitMesh(): SawmillWorkerUnitMesh =
        WorldSawmillYardBuilder.buildSawmillWorkerUnitMesh()

    fun buildSawmillWorkerActors(): List<SawmillWorkerActor> = listOf(
        // 2 Crosscut Sawyers rhythmically sawing fresh pine logs at the two sawhorses!
        SawmillWorkerActor(SawmillWorkerRole.CROSSCUT_SAWYER, -1.8f, 6.75f, PI.toFloat(), 0.76f, 0.22f, 0.22f, 0.2f, 0),
        SawmillWorkerActor(SawmillWorkerRole.CROSSCUT_SAWYER, 3.8f, 6.75f, PI.toFloat(), 0.22f, 0.50f, 0.30f, 1.9f, 0),
        // 2 Log Choppers trimming bark & splitting timber right over the twin oak chopping blocks!
        SawmillWorkerActor(SawmillWorkerRole.LOG_CHOPPER, -11.4f, 10.6f, (-PI * 0.5).toFloat(), 0.84f, 0.58f, 0.20f, 0.8f, 0),
        SawmillWorkerActor(SawmillWorkerRole.LOG_CHOPPER, -11.4f, -5.2f, (-PI * 0.5).toFloat(), 0.26f, 0.42f, 0.68f, 2.7f, 0),
        // 2 Lumberyard Haulers walking cleanly between the Sawmill shed, covered drying shed & Lumber Wagon!
        SawmillWorkerActor(SawmillWorkerRole.LUMBER_HAULER, 1.0f, 1.5f, 0f, 0.68f, 0.32f, 0.24f, 0.0f, 0),
        SawmillWorkerActor(SawmillWorkerRole.LUMBER_HAULER, 11.0f, 8.0f, 0f, 0.34f, 0.52f, 0.38f, 2.8f, 1)
    )
}
