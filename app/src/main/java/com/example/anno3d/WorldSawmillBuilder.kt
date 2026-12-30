package com.example.anno3d

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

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
 * - Cobblestone-tracked, sawdust-dusted 41m x 33m lumberyard with iron-strapped log fencing & twin
 *   pitched-roof Timber Gatehouse Arches (East & South) hung with warm iron lanterns & sawblade sign
 * - Two-story Fachwerk Half-Timbered Master-Sawyer Office (mullioned glowing casement windows, louvered
 *   shutters, recessed oak door canopy & corbeled brick chimney) joined to an Open-Sided King-Post Truss
 *   Sawing Hall topped with a louvered Clerestory Monitor Roof, copper ridge cresting & weathervane
 * - Reciprocating 4-Blade Steel Gang-Saw Frame, Pitman Crank, Spoked Flywheel & Interlocking Cogwheel
 *   Gear-Train driving a wheeled iron-track log carriage & 5-roller golden-plank outfeed conveyor
 * - Ashlar-capped Stone Millrace Flume Canal, Timber-Trestle Elevated Aqueduct with iron Sluice Gate &
 *   handwheel, cascading waterfall foam, arched footbridge, pike-pole pier & 7 soaking pine trunks
 * - Real-time spinning Giant 20-Bucket 3D Overshot Oak Waterwheel, articulated A-frame Derrick Log-Crane,
 *   Covered Plank Seasoning Shed, 12-spoke Lumber Dray Wagon & 6 animated 1.76m Sawyers/Lumberjacks
 */
object WorldSawmillBuilder {

    // Exact local center of the real-time spinning Giant Oak Waterwheel inside the East Millrace Flume!
    const val WHEEL_LOCAL_X = 9.55f
    const val WHEEL_LOCAL_Z = -7.60f
    const val WHEEL_HUB_Y_OFFSET = 2.05f

    internal fun renderedTerrainY(px: Float, pz: Float): Float =
        WorldMilitaryBarracksBuilder.renderedTerrainY(px, pz)

    fun buildSawmill(): WorldSawmillData {
        val m = WorldSawmillYardBuilder.SawmillMeshBuilder(WorldGeography.SAWMILL_X, WorldGeography.SAWMILL_Z)

        // 1. Cobble-Tracked Sawdust Lumberyard, Iron-Strapped Log Fences & Twin Timber Gatehouse Arches
        buildLumberyardAndGates(m)

        // 2. Half-Timbered Sawyer Office + King-Post Truss Open Sawing Hall + Gang-Saw & Gear-Train
        buildWaterPoweredSawmillHall(m)

        // 3. Ashlar Millrace Flume, Timber-Trestle Aqueduct with Sluice Gate, Footbridge & Log Pond
        buildMillraceAndLogPond(m)

        // 4. Articulated Derrick Crane, Covered Plank Drying Shed, Log Decks, Sawing Stations & Wagon
        WorldSawmillYardBuilder.buildCraneLogStacksAndWagon(m)

        return m.build()
    }

    private fun buildLumberyardAndGates(m: WorldSawmillYardBuilder.SawmillMeshBuilder) {
        // Packed logging earth yard across 41m x 33m
        m.addTerrainPatch(MatId.DIRT_ROAD, CustomWorldMat.STABLE_SAND, -21.2f, -17.0f, 21.2f, 17.0f, 12, 10, 0.036f, 0.26f, 0.76f, 0.66f, 0.52f)
        // Heavy cobblestone wagon haulage lanes leading cleanly from South Gate & East Gate into the yard!
        m.addTerrainPatch(MatId.STONE_LIGHT, CustomWorldMat.MARKET_COBBLESTONE, -2.5f, 8.2f, 2.5f, 16.8f, 3, 5, 0.048f, 0.34f, 0.88f, 0.85f, 0.79f)
        m.addTerrainPatch(MatId.STONE_LIGHT, CustomWorldMat.MARKET_COBBLESTONE, 8.2f, -2.1f, 21.1f, 2.1f, 6, 3, 0.048f, 0.34f, 0.88f, 0.85f, 0.79f)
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
                        m.addBox(MatId.STONE_LIGHT, px - 0.22f, py - 0.08f, mz - 0.22f, px + 0.22f, py + 0.26f, mz + 0.22f, 0.78f, 0.76f, 0.70f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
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
                        m.addBox(MatId.STONE_LIGHT, mx - 0.22f, py - 0.08f, pz - 0.22f, mx + 0.22f, py + 0.26f, pz + 0.22f, 0.78f, 0.76f, 0.70f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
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

        // 1A. Monumental East Timber Gatehouse Arch at (lx = +20.8, lz = 0.0) with Lanterns & Sawblade Sign!
        val gx = 20.8f; val gy = m.gy(gx, 0f)
        for (sign in floatArrayOf(-1f, 1f)) {
            val pz = sign * 3.05f
            val py = m.gy(gx, pz)
            m.addBox(MatId.STONE_LIGHT, gx - 0.46f, py - 0.12f, pz - 0.46f, gx + 0.46f, py + 0.62f, pz + 0.46f, 0.80f, 0.78f, 0.72f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
            m.addCylinder(MatId.CANVAS_COLOR, gx, py + 0.60f, pz, 0.30f, 0.30f, 0.16f, 8, 0.26f, 0.28f, 0.32f, CustomWorldMat.SMELTER_IRON)
            m.addCylinder(MatId.TREE_BARK, gx, py + 0.62f, pz, 0.28f, 0.24f, 3.85f, 9, 0.78f, 0.66f, 0.52f)
            m.addBeam(MatId.TIMBER_DARK, gx, gy + 2.85f, pz, gx, gy + 4.18f, pz - sign * 1.25f, 0.14f, 0.12f, 6, 0.78f, 0.66f, 0.52f)
            m.addBeam(MatId.TIMBER_DARK, gx + 0.26f, gy + 2.40f, pz, gx + 0.72f, gy + 2.40f, pz, 0.042f, 0.036f, 5, 0.74f, 0.62f, 0.48f)
            m.addLantern(gx + 0.68f, gy + 2.02f, pz, 0.95f)
        }
        m.addBeam(MatId.TREE_BARK, gx, gy + 4.30f, -3.65f, gx, gy + 4.30f, 3.65f, 0.24f, 0.24f, 9, 0.80f, 0.68f, 0.54f, capEnds = true)
        m.addBeam(MatId.TIMBER_BARN, gx, gy + 4.62f, -3.50f, gx, gy + 4.62f, 3.50f, 0.12f, 0.12f, 6, 0.88f, 0.76f, 0.58f)
        // Pitched terracotta shingle gatehouse hood + copper ridge cap + hanging guild timber sign!
        m.addQuad(MatId.ROOF_TERRACOTTA, gx + 0.92f, gy + 4.32f, -3.92f, gx + 0.92f, gy + 4.32f, 3.92f, gx, gy + 5.38f, 3.92f, gx, gy + 5.38f, -3.92f, 0f, 0f, 4f, 1.5f, 0.86f, 0.58f, 0.38f)
        m.addQuad(MatId.ROOF_TERRACOTTA, gx - 0.92f, gy + 4.32f, 3.92f, gx - 0.92f, gy + 4.32f, -3.92f, gx, gy + 5.38f, -3.92f, gx, gy + 5.38f, 3.92f, 0f, 0f, 4f, 1.5f, 0.78f, 0.52f, 0.34f)
        m.addBox(MatId.ROOF_COPPER, gx - 0.10f, gy + 5.34f, -3.96f, gx + 0.10f, gy + 5.50f, 3.96f, 0.54f, 0.74f, 0.68f)
        // Hanging wooden sawmill guild plaque with gleaming steel circular-saw emblem!
        m.addBox(MatId.TIMBER_BARN, gx - 0.08f, gy + 3.45f, -1.25f, gx + 0.08f, gy + 4.02f, 1.25f, 0.88f, 0.74f, 0.52f)
        m.addBox(MatId.CANVAS_COLOR, gx - 0.12f, gy + 3.55f, -0.78f, gx + 0.12f, gy + 3.90f, 0.78f, 0.78f, 0.82f, 0.88f, 1f, CustomWorldMat.SMELTER_IRON)

        // 1B. Matching South Haulage Timber Gate Arch at (lx = 0.0, lz = +16.4)!
        val sgz = 16.4f; val sgy = m.gy(0f, sgz)
        for (sign in floatArrayOf(-1f, 1f)) {
            val px = sign * 3.05f
            val py = m.gy(px, sgz)
            m.addBox(MatId.STONE_LIGHT, px - 0.44f, py - 0.12f, sgz - 0.44f, px + 0.44f, py + 0.58f, sgz + 0.44f, 0.80f, 0.78f, 0.72f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
            m.addCylinder(MatId.TREE_BARK, px, py + 0.56f, sgz, 0.26f, 0.23f, 3.72f, 8, 0.78f, 0.66f, 0.52f)
            m.addBeam(MatId.TIMBER_DARK, px, sgy + 2.82f, sgz, px - sign * 1.18f, sgy + 4.08f, sgz, 0.13f, 0.115f, 6, 0.78f, 0.66f, 0.52f)
            m.addLantern(px, sgy + 2.15f, sgz + 0.56f, 0.90f)
        }
        m.addBeam(MatId.TREE_BARK, -3.55f, sgy + 4.18f, sgz, 3.55f, sgy + 4.18f, sgz, 0.23f, 0.23f, 8, 0.80f, 0.68f, 0.54f, capEnds = true)
        m.addQuad(MatId.ROOF_TERRACOTTA, -3.85f, sgy + 4.20f, sgz + 0.85f, 3.85f, sgy + 4.20f, sgz + 0.85f, 3.85f, sgy + 5.18f, sgz, -3.85f, sgy + 5.18f, sgz, 0f, 0f, 4f, 1.5f, 0.86f, 0.58f, 0.38f)
        m.addQuad(MatId.ROOF_TERRACOTTA, 3.85f, sgy + 4.20f, sgz - 0.85f, -3.85f, sgy + 4.20f, sgz - 0.85f, -3.85f, sgy + 5.18f, sgz, 3.85f, sgy + 5.18f, sgz, 0f, 0f, 4f, 1.5f, 0.78f, 0.52f, 0.34f)
        m.addBox(MatId.ROOF_COPPER, -3.88f, sgy + 5.15f, sgz - 0.09f, 3.88f, sgy + 5.30f, sgz + 0.09f, 0.54f, 0.74f, 0.68f)
    }

    private fun buildWaterPoweredSawmillHall(m: WorldSawmillYardBuilder.SawmillMeshBuilder) {
        val x0 = -8.4f; val x1 = 8.4f
        val z0 = -12.0f; val z1 = -3.2f
        val zMid = (z0 + z1) * 0.5f
        val y0 = m.gy(0f, zMid) + 0.05f
        val yDeck = y0 + 0.82f
        val yMidFloor = yDeck + 2.45f
        val yEave = y0 + 5.35f
        val yRidge = y0 + 8.75f

        m.addShadowBlob(0f, zMid + 0.6f, 9.8f, 5.6f)

        // 1. Dressed Ashlar Stone Foundation, Water-Table Molding & Plank Sawing Deck + Timber Steps!
        m.addBox(MatId.STONE_LIGHT, x0 - 0.28f, y0 - 0.22f, z0 - 0.28f, x1 + 0.28f, yDeck - 0.16f, z1 + 0.28f, 0.82f, 0.80f, 0.74f, 0.45f, CustomWorldMat.FORTRESS_ASHLAR)
        m.addBox(MatId.STONE_LIGHT, x0 - 0.34f, yDeck - 0.24f, z0 - 0.34f, x1 + 0.34f, yDeck - 0.12f, z1 + 0.34f, 0.86f, 0.84f, 0.78f, 0.50f, CustomWorldMat.FORTRESS_PLINTH)
        m.addBox(MatId.TIMBER_BARN, x0 - 0.12f, yDeck - 0.12f, z0 - 0.12f, x1 + 0.12f, yDeck, z1 + 0.12f, 0.92f, 0.80f, 0.60f, 0.45f)
        // Heavy timber plank access steps + oak handrails leading up to the sawing floor on the South front!
        for (st in 0 until 4) {
            val syTop = y0 + 0.18f + st * 0.18f
            val szFront = z1 + 1.05f - st * 0.24f
            m.addBox(MatId.TIMBER_BARN, -2.35f, syTop - 0.16f, szFront - 0.26f, -0.55f, syTop, szFront, 0.88f, 0.76f, 0.58f)
        }
        for (rx in floatArrayOf(-2.38f, -0.52f)) {
            m.addCylinder(MatId.TIMBER_DARK, rx, y0, z1 + 1.02f, 0.055f, 0.055f, 1.08f, 6, 0.74f, 0.62f, 0.48f)
            m.addBeam(MatId.TIMBER_DARK, rx, y0 + 1.04f, z1 + 1.02f, rx, yDeck + 0.92f, z1 - 0.15f, 0.048f, 0.048f, 5, 0.76f, 0.64f, 0.50f)
        }

        // 2. Enclosed Two-Story Fachwerk Half-Timbered Master-Sawyer Office & Gear-House (x: -8.4..-2.8)!
        val ox1 = -2.8f
        m.addBox(MatId.WALL_CREAM, x0, yDeck, z0, ox1, yEave, z1, 0.96f, 0.92f, 0.82f, 0.36f)
        // Authentic Half-Timbered Fachwerk Oak Framing (corner posts, studs, bressummer belt & diagonal braces!)
        val postXs = floatArrayOf(x0 + 0.06f, -6.55f, -4.65f, ox1 - 0.06f)
        for (px in postXs) {
            m.addBox(MatId.TIMBER_DARK, px - 0.11f, yDeck, z1 - 0.02f, px + 0.11f, yEave, z1 + 0.10f, 0.72f, 0.58f, 0.44f)
            m.addBox(MatId.TIMBER_DARK, px - 0.11f, yDeck, z0 - 0.10f, px + 0.11f, yEave, z0 + 0.02f, 0.70f, 0.56f, 0.42f)
        }
        val postZs = floatArrayOf(z0 + 0.06f, -9.1f, -6.1f, z1 - 0.06f)
        for (pz in postZs) {
            m.addBox(MatId.TIMBER_DARK, x0 - 0.10f, yDeck, pz - 0.11f, x0 + 0.02f, yEave, pz + 0.11f, 0.70f, 0.56f, 0.42f)
        }
        // Horizontal bressummer floor-belt & wall-plate oak beams wrapping all exposed office walls
        for (by in floatArrayOf(yDeck + 0.06f, yMidFloor, yEave - 0.12f)) {
            m.addBox(MatId.TIMBER_DARK, x0 - 0.12f, by - 0.11f, z1 - 0.02f, ox1 + 0.12f, by + 0.11f, z1 + 0.12f, 0.72f, 0.58f, 0.44f)
            m.addBox(MatId.TIMBER_DARK, x0 - 0.12f, by - 0.11f, z0 - 0.12f, ox1 + 0.12f, by + 0.11f, z0 + 0.02f, 0.70f, 0.56f, 0.42f)
            m.addBox(MatId.TIMBER_DARK, x0 - 0.12f, by - 0.11f, z0 - 0.12f, x0 + 0.02f, by + 0.11f, z1 + 0.12f, 0.70f, 0.56f, 0.42f)
        }
        // Diagonal Fachwerk knee braces on upper story South & West facades
        m.addBeam(MatId.TIMBER_DARK, x0 + 0.12f, yMidFloor + 0.08f, z1 + 0.06f, -6.62f, yEave - 0.18f, z1 + 0.06f, 0.075f, 0.075f, 4, 0.72f, 0.58f, 0.44f)
        m.addBeam(MatId.TIMBER_DARK, ox1 - 0.12f, yMidFloor + 0.08f, z1 + 0.06f, -4.58f, yEave - 0.18f, z1 + 0.06f, 0.075f, 0.075f, 4, 0.72f, 0.58f, 0.44f)
        m.addBeam(MatId.TIMBER_DARK, x0 - 0.06f, yMidFloor + 0.08f, z0 + 0.15f, x0 - 0.06f, yEave - 0.18f, -9.15f, 0.075f, 0.075f, 4, 0.70f, 0.56f, 0.42f)
        m.addBeam(MatId.TIMBER_DARK, x0 - 0.06f, yMidFloor + 0.08f, z1 - 0.15f, x0 - 0.06f, yEave - 0.18f, -6.05f, 0.075f, 0.075f, 4, 0.70f, 0.56f, 0.42f)

        // Helper: Recessed Multi-Pane Casement Window with stone sill, mullions, warm glass & forest-green shutters!
        fun addSouthWindow(wx: Float, wy: Float, w: Float = 1.24f, h: Float = 1.26f) {
            val hw = w * 0.5f
            m.addBox(MatId.STONE_LIGHT, wx - hw - 0.12f, wy - 0.12f, z1, wx + hw + 0.12f, wy + 0.02f, z1 + 0.20f, 0.82f, 0.80f, 0.74f, 0.6f, CustomWorldMat.FORTRESS_PLINTH)
            m.addBox(MatId.TIMBER_DARK, wx - hw - 0.08f, wy, z1, wx + hw + 0.08f, wy + h + 0.08f, z1 + 0.12f, 0.68f, 0.54f, 0.40f)
            // Warm sunlit interior amber glass pane
            m.addBox(MatId.CANVAS_COLOR, wx - hw + 0.04f, wy + 0.06f, z1 + 0.04f, wx + hw - 0.04f, wy + h - 0.02f, z1 + 0.135f, 0.96f, 0.84f, 0.54f)
            // Cross mullions
            m.addBox(MatId.TIMBER_DARK, wx - 0.03f, wy + 0.04f, z1 + 0.08f, wx + 0.03f, wy + h, z1 + 0.155f, 0.64f, 0.50f, 0.38f)
            m.addBox(MatId.TIMBER_DARK, wx - hw + 0.02f, wy + h * 0.50f - 0.03f, z1 + 0.08f, wx + hw - 0.02f, wy + h * 0.50f + 0.03f, z1 + 0.155f, 0.64f, 0.50f, 0.38f)
            // Open louvered pine-green wooden shutters with iron hinge straps!
            for (s in floatArrayOf(-1f, 1f)) {
                val sx0 = if (s < 0f) wx - hw - 0.46f else wx + hw + 0.04f
                val sx1 = sx0 + 0.42f
                m.addBox(MatId.FOLIAGE, sx0, wy + 0.04f, z1 + 0.06f, sx1, wy + h - 0.02f, z1 + 0.14f, 0.30f, 0.48f, 0.32f)
                m.addBox(MatId.CANVAS_COLOR, sx0 + 0.04f, wy + 0.24f, z1 + 0.13f, sx1 - 0.04f, wy + 0.30f, z1 + 0.16f, 0.24f, 0.26f, 0.30f, 1f, CustomWorldMat.SMELTER_IRON)
                m.addBox(MatId.CANVAS_COLOR, sx0 + 0.04f, wy + h - 0.30f, z1 + 0.13f, sx1 - 0.04f, wy + h - 0.24f, z1 + 0.16f, 0.24f, 0.26f, 0.30f, 1f, CustomWorldMat.SMELTER_IRON)
            }
        }
        // Lower-floor office window (left) + upper-floor master-sawyer window (center) + West gable window!
        addSouthWindow(-7.45f, yDeck + 0.85f, 1.15f, 1.18f)
        addSouthWindow(-5.60f, yMidFloor + 0.58f, 1.32f, 1.24f)
        // West wall mullioned window at zMid
        m.addBox(MatId.STONE_LIGHT, x0 - 0.20f, yMidFloor + 0.46f, zMid - 0.78f, x0, yMidFloor + 0.60f, zMid + 0.78f, 0.82f, 0.80f, 0.74f, 0.6f, CustomWorldMat.FORTRESS_PLINTH)
        m.addBox(MatId.TIMBER_DARK, x0 - 0.13f, yMidFloor + 0.58f, zMid - 0.72f, x0, yMidFloor + 1.88f, zMid + 0.72f, 0.68f, 0.54f, 0.40f)
        m.addBox(MatId.CANVAS_COLOR, x0 - 0.145f, yMidFloor + 0.64f, zMid - 0.64f, x0 - 0.02f, yMidFloor + 1.80f, zMid + 0.64f, 0.96f, 0.84f, 0.54f)
        m.addBox(MatId.TIMBER_DARK, x0 - 0.16f, yMidFloor + 0.62f, zMid - 0.03f, x0 - 0.02f, yMidFloor + 1.82f, zMid + 0.03f, 0.64f, 0.50f, 0.38f)

        // Recessed Heavy Oak Panel Office Door on South Wall (x: -4.4..-3.2) with Iron Straps, Canopy & Warm Lantern!
        val dx = -3.72f
        m.addBox(MatId.TIMBER_DARK, dx - 0.62f, yDeck, z1, dx + 0.62f, yDeck + 2.18f, z1 + 0.12f, 0.66f, 0.52f, 0.38f)
        m.addBox(MatId.TIMBER_BARN, dx - 0.50f, yDeck + 0.04f, z1 + 0.04f, dx + 0.50f, yDeck + 2.08f, z1 + 0.13f, 0.76f, 0.58f, 0.40f)
        for (hy in floatArrayOf(yDeck + 0.48f, yDeck + 1.62f)) {
            m.addBox(MatId.CANVAS_COLOR, dx - 0.48f, hy - 0.04f, z1 + 0.12f, dx + 0.18f, hy + 0.04f, z1 + 0.16f, 0.24f, 0.26f, 0.30f, 1f, CustomWorldMat.SMELTER_IRON)
        }
        // Small slanted timber door rain awning + warm wall lantern!
        m.addQuad(MatId.ROOF_TERRACOTTA, dx - 0.85f, yDeck + 2.15f, z1 + 0.88f, dx + 0.85f, yDeck + 2.15f, z1 + 0.88f, dx + 0.85f, yDeck + 2.52f, z1, dx - 0.85f, yDeck + 2.52f, z1, 0f, 0f, 2f, 1f, 0.84f, 0.56f, 0.36f)
        m.addLantern(dx + 0.82f, yDeck + 1.68f, z1 + 0.24f, 0.82f)

        // Corbeled Brick Heating Stove Chimney rising through the West Office roof with stone collar & chimney pots!
        val chX = -7.25f; val chZ = -9.65f
        m.addBox(MatId.CHIMNEY_BRICK, chX - 0.62f, yEave - 0.4f, chZ - 0.62f, chX + 0.62f, yRidge + 1.75f, chZ + 0.62f, 0.88f, 0.54f, 0.42f, 0.55f, CustomWorldMat.SMELTER_BRICK)
        m.addBox(MatId.STONE_LIGHT, chX - 0.72f, yRidge + 1.65f, chZ - 0.72f, chX + 0.72f, yRidge + 1.88f, chZ + 0.72f, 0.84f, 0.82f, 0.76f, 0.6f, CustomWorldMat.FORTRESS_PLINTH)
        m.addCylinder(MatId.ROOF_TERRACOTTA, chX - 0.22f, yRidge + 1.88f, chZ, 0.16f, 0.13f, 0.52f, 8, 0.86f, 0.54f, 0.38f)
        m.addCylinder(MatId.ROOF_TERRACOTTA, chX + 0.22f, yRidge + 1.88f, chZ, 0.16f, 0.13f, 0.52f, 8, 0.86f, 0.54f, 0.38f)

        // 3. Open-Sided King-Post Truss Sawing Hall (x: -2.8..+8.4) with Stone Column Plinths & Exposed Trusses!
        val colXs = floatArrayOf(-2.8f, 0.9f, 4.6f, 8.2f)
        for (cx in colXs) {
            for (cz in floatArrayOf(z0 + 0.26f, z1 - 0.26f)) {
                // Dressed stone plinth shoe + wrought-iron anchor bracket
                m.addBox(MatId.STONE_LIGHT, cx - 0.26f, yDeck, cz - 0.26f, cx + 0.26f, yDeck + 0.32f, cz + 0.26f, 0.80f, 0.78f, 0.72f, 0.6f, CustomWorldMat.FORTRESS_PLINTH)
                m.addCylinder(MatId.CANVAS_COLOR, cx, yDeck + 0.30f, cz, 0.21f, 0.21f, 0.14f, 8, 0.24f, 0.26f, 0.30f, CustomWorldMat.SMELTER_IRON)
                m.addCylinder(MatId.TIMBER_DARK, cx, yDeck + 0.32f, cz, 0.19f, 0.17f, yEave - yDeck - 0.32f, 8, 0.76f, 0.64f, 0.50f)
            }
            // Full Exposed King-Post Roof Truss: tie beam + central king post + twin diagonal struts + knee braces!
            m.addBeam(MatId.TIMBER_DARK, cx, yEave - 0.22f, z0, cx, yEave - 0.22f, z1, 0.16f, 0.16f, 6, 0.76f, 0.64f, 0.50f)
            m.addCylinder(MatId.TIMBER_DARK, cx, yEave - 0.22f, zMid, 0.13f, 0.12f, yRidge - yEave + 0.12f, 6, 0.78f, 0.66f, 0.52f)
            m.addBeam(MatId.TIMBER_BARN, cx, yEave + 0.10f, zMid, cx, yEave + 1.85f, zMid + 2.15f, 0.10f, 0.10f, 5, 0.84f, 0.72f, 0.56f)
            m.addBeam(MatId.TIMBER_BARN, cx, yEave + 0.10f, zMid, cx, yEave + 1.85f, zMid - 2.15f, 0.10f, 0.10f, 5, 0.84f, 0.72f, 0.56f)
            // Curved diagonal knee braces on both front & rear columns
            m.addBeam(MatId.TIMBER_DARK, cx, yEave - 1.45f, z1 - 0.26f, cx, yEave - 0.22f, z1 - 1.50f, 0.095f, 0.095f, 5, 0.78f, 0.66f, 0.52f)
            m.addBeam(MatId.TIMBER_DARK, cx, yEave - 1.45f, z0 + 0.26f, cx, yEave - 0.22f, z0 + 1.50f, 0.095f, 0.095f, 5, 0.78f, 0.66f, 0.52f)
        }
        // Horizontal longitudinal top wall plates & overhanging carved rafter tails along both eaves!
        m.addBeam(MatId.TIMBER_DARK, -2.9f, yEave - 0.12f, z1 - 0.26f, 8.3f, yEave - 0.12f, z1 - 0.26f, 0.16f, 0.16f, 6, 0.76f, 0.64f, 0.50f)
        m.addBeam(MatId.TIMBER_DARK, -2.9f, yEave - 0.12f, z0 + 0.26f, 8.3f, yEave - 0.12f, z0 + 0.26f, 0.16f, 0.16f, 6, 0.76f, 0.64f, 0.50f)
        // Exposed rafter tails projecting beneath the front & rear eaves every 1.4m
        var rx = x0 - 0.35f
        while (rx <= x1 + 0.55f) {
            m.addBeam(MatId.TIMBER_DARK, rx, yEave + 0.10f, z1 - 0.20f, rx, yEave - 0.22f, z1 + 0.90f, 0.068f, 0.062f, 4, 0.72f, 0.60f, 0.46f)
            m.addBeam(MatId.TIMBER_DARK, rx, yEave + 0.10f, z0 + 0.20f, rx, yEave - 0.22f, z0 - 0.90f, 0.068f, 0.062f, 4, 0.70f, 0.58f, 0.44f)
            rx += 1.42f
        }
        // Warm hanging work lanterns illuminating the open sawing floor!
        m.addLantern(0.9f, yEave - 0.85f, z1 - 0.38f, 0.88f)
        m.addLantern(4.6f, yEave - 0.85f, z1 - 0.38f, 0.88f)

        // 4. Steep Terracotta Shingle Gable Roof, Carved Bargeboards & Raised Louvered Clerestory Monitor Roof!
        val rx0 = x0 - 0.82f; val rx1 = x1 + 1.05f
        val rzF = z1 + 0.98f; val rzB = z0 - 0.98f
        m.addQuad(MatId.ROOF_TERRACOTTA, rx0, yEave - 0.16f, rzF, rx1, yEave - 0.16f, rzF, rx1, yRidge, zMid, rx0, yRidge, zMid, 0f, 0f, 8f, 3.5f, 0.86f, 0.58f, 0.38f)
        m.addQuad(MatId.ROOF_TERRACOTTA, rx1, yEave - 0.16f, rzB, rx0, yEave - 0.16f, rzB, rx0, yRidge, zMid, rx1, yRidge, zMid, 0f, 0f, 8f, 3.5f, 0.80f, 0.54f, 0.34f)
        // Timber gable infills + thick carved oak gable bargeboards (vergeboards)
        m.addTri(MatId.TIMBER_BARN, x0, yEave, z0, x0, yEave, z1, x0, yRidge, zMid, 0f, 0f, 3f, 0f, 1.5f, 2f, 0.86f, 0.74f, 0.56f)
        m.addTri(MatId.TIMBER_BARN, x1, yEave, z1, x1, yEave, z0, x1, yRidge, zMid, 0f, 0f, 3f, 0f, 1.5f, 2f, 0.88f, 0.76f, 0.58f)
        for (gxB in floatArrayOf(rx0 + 0.04f, rx1 - 0.04f)) {
            m.addBeam(MatId.TIMBER_DARK, gxB, yEave - 0.18f, rzF, gxB, yRidge + 0.06f, zMid, 0.11f, 0.11f, 5, 0.70f, 0.56f, 0.42f)
            m.addBeam(MatId.TIMBER_DARK, gxB, yEave - 0.18f, rzB, gxB, yRidge + 0.06f, zMid, 0.11f, 0.11f, 5, 0.70f, 0.56f, 0.42f)
        }
        // Projecting East Gable Hoist Beam + Iron Sheave Pulley over the wheelhouse!
        m.addBeam(MatId.TIMBER_DARK, x1 - 0.4f, yRidge - 0.65f, zMid, x1 + 2.35f, yRidge - 0.65f, zMid, 0.12f, 0.10f, 6, 0.74f, 0.62f, 0.48f, capEnds = true)
        m.addCylinder(MatId.CANVAS_COLOR, x1 + 2.05f, yRidge - 0.96f, zMid, 0.16f, 0.16f, 0.10f, 8, 0.28f, 0.30f, 0.35f, CustomWorldMat.SMELTER_IRON)

        // Raised Louvered Sawdust-Ventilation Clerestory Monitor Roof running along the main ridge!
        val mx0 = -5.6f; val mx1 = 6.2f
        val mz0 = zMid - 1.15f; val mz1 = zMid + 1.15f
        val mBase = yRidge - 0.62f; val mEave = yRidge + 0.68f; val mTop = yRidge + 1.56f
        m.addBox(MatId.TIMBER_DARK, mx0, mBase, mz0, mx1, mEave, mz1, 0.74f, 0.62f, 0.48f)
        // Warm recessed clerestory louver/window openings along the South & North monitor sides
        var lx = mx0 + 0.45f
        while (lx < mx1 - 0.6f) {
            m.addBox(MatId.CANVAS_COLOR, lx, mBase + 0.38f, mz1 - 0.02f, lx + 0.95f, mEave - 0.12f, mz1 + 0.06f, 0.95f, 0.84f, 0.56f)
            m.addBox(MatId.CANVAS_COLOR, lx, mBase + 0.38f, mz0 - 0.06f, lx + 0.95f, mEave - 0.12f, mz0 + 0.02f, 0.88f, 0.76f, 0.50f)
            lx += 1.48f
        }
        m.addQuad(MatId.ROOF_TERRACOTTA, mx0 - 0.42f, mEave - 0.04f, mz1 + 0.44f, mx1 + 0.42f, mEave - 0.04f, mz1 + 0.44f, mx1 + 0.42f, mTop, zMid, mx0 - 0.42f, mTop, zMid, 0f, 0f, 5f, 1.5f, 0.86f, 0.58f, 0.38f)
        m.addQuad(MatId.ROOF_TERRACOTTA, mx1 + 0.42f, mEave - 0.04f, mz0 - 0.44f, mx0 - 0.42f, mEave - 0.04f, mz0 - 0.44f, mx0 - 0.42f, mTop, zMid, mx1 + 0.42f, mTop, zMid, 0f, 0f, 5f, 1.5f, 0.80f, 0.54f, 0.34f)
        m.addBox(MatId.ROOF_COPPER, mx0 - 0.45f, mTop - 0.02f, zMid - 0.11f, mx1 + 0.45f, mTop + 0.14f, zMid + 0.11f, 0.54f, 0.74f, 0.68f)
        // Copper ridge finial & wrought-iron weathervane arrow atop the clerestory monitor!
        m.addCylinder(MatId.ROOF_COPPER, 0.3f, mTop + 0.10f, zMid, 0.055f, 0.03f, 1.15f, 6, 0.58f, 0.78f, 0.72f)
        m.addSphere(MatId.ROOF_COPPER, 0.3f, mTop + 0.55f, zMid, 0.16f, 0.16f, 0.16f, 4, 7, 0.62f, 0.82f, 0.74f)
        m.addBeam(MatId.CANVAS_COLOR, -0.42f, mTop + 1.05f, zMid, 1.05f, mTop + 1.05f, zMid, 0.025f, 0.025f, 4, 0.24f, 0.26f, 0.30f, CustomWorldMat.SMELTER_IRON)

        // 5. Museum-Grade Mechanical 4-Blade Reciprocating Gang-Saw, Wheeled Log Carriage & Cogwheel Gear-Train!
        val sawX = 3.2f
        // Twin flanged iron log-carriage rails resting on heavy oak cross-sleepers!
        var slX = -2.0f
        while (slX <= 7.6f) {
            m.addBox(MatId.TIMBER_DARK, slX - 0.09f, yDeck, zMid - 0.84f, slX + 0.09f, yDeck + 0.09f, zMid + 0.84f, 0.70f, 0.58f, 0.44f)
            slX += 0.92f
        }
        m.addBeam(MatId.CANVAS_COLOR, -2.1f, yDeck + 0.13f, zMid - 0.58f, 7.8f, yDeck + 0.13f, zMid - 0.58f, 0.048f, 0.048f, 5, 0.36f, 0.40f, 0.46f, CustomWorldMat.SMELTER_IRON)
        m.addBeam(MatId.CANVAS_COLOR, -2.1f, yDeck + 0.13f, zMid + 0.58f, 7.8f, yDeck + 0.13f, zMid + 0.58f, 0.048f, 0.048f, 5, 0.36f, 0.40f, 0.46f, CustomWorldMat.SMELTER_IRON)

        // Heavy Iron-Strapped Vertical Gang-Saw Frame with 4 gleaming serrated steel saw blades & tension buckles!
        for (side in floatArrayOf(-1f, 1f)) {
            val gz = zMid + side * 1.12f
            m.addBox(MatId.TIMBER_DARK, sawX - 0.22f, yDeck, gz - 0.15f, sawX + 0.22f, yEave - 0.20f, gz + 0.15f, 0.72f, 0.58f, 0.44f)
            // Forged iron slide-guide tracks facing inward
            m.addBox(MatId.CANVAS_COLOR, sawX - 0.10f, yDeck + 0.12f, gz - side * 0.17f, sawX + 0.10f, yDeck + 3.45f, gz - side * 0.12f, 0.30f, 0.34f, 0.40f, 1f, CustomWorldMat.SMELTER_IRON)
            // Diagonal heavy strut anchoring gang-saw frame against cutting thrust
            m.addBeam(MatId.TIMBER_DARK, sawX - 1.55f, yDeck + 0.12f, gz, sawX - 0.12f, yDeck + 2.85f, gz, 0.11f, 0.10f, 5, 0.74f, 0.62f, 0.48f)
        }
        // Upper & lower reciprocating iron-bound sash bars holding 4 steel saw blades!
        m.addBox(MatId.TIMBER_DARK, sawX - 0.24f, yDeck + 2.95f, zMid - 1.24f, sawX + 0.24f, yDeck + 3.28f, zMid + 1.24f, 0.78f, 0.66f, 0.50f)
        m.addBox(MatId.CANVAS_COLOR, sawX - 0.26f, yDeck + 2.98f, zMid - 1.26f, sawX + 0.26f, yDeck + 3.24f, zMid - 1.08f, 0.28f, 0.30f, 0.35f, 1f, CustomWorldMat.SMELTER_IRON)
        m.addBox(MatId.CANVAS_COLOR, sawX - 0.26f, yDeck + 2.98f, zMid + 1.08f, sawX + 0.26f, yDeck + 3.24f, zMid + 1.26f, 0.28f, 0.30f, 0.35f, 1f, CustomWorldMat.SMELTER_IRON)
        m.addBox(MatId.TIMBER_DARK, sawX - 0.16f, yDeck + 0.22f, zMid - 0.96f, sawX + 0.16f, yDeck + 0.36f, zMid + 0.96f, 0.74f, 0.62f, 0.48f)
        for (bi in 0 until 4) {
            val bz = zMid + (bi - 1.5f) * 0.185f
            m.addBox(MatId.CANVAS_COLOR, sawX - 0.05f, yDeck + 0.32f, bz - 0.014f, sawX + 0.09f, yDeck + 2.98f, bz + 0.014f, 0.80f, 0.85f, 0.92f, 1f, CustomWorldMat.SMELTER_IRON)
            // Forged tension stirrup nut above each blade
            m.addCylinder(MatId.CANVAS_COLOR, sawX + 0.02f, yDeck + 3.26f, bz, 0.045f, 0.045f, 0.22f, 6, 0.30f, 0.32f, 0.38f, CustomWorldMat.SMELTER_IRON)
        }

        // Wheeled Oak Log Carriage + Iron Dog-Clamps feeding a huge stripped pine trunk into the 4 blades!
        m.addBox(MatId.TIMBER_DARK, -1.75f, yDeck + 0.24f, zMid - 0.64f, 2.55f, yDeck + 0.40f, zMid + 0.64f, 0.76f, 0.64f, 0.48f)
        for (wxC in floatArrayOf(-1.40f, 0.35f, 2.15f)) {
            for (wzC in floatArrayOf(zMid - 0.58f, zMid + 0.58f)) {
                m.addCylinder(MatId.CANVAS_COLOR, wxC, yDeck + 0.13f, wzC, 0.15f, 0.15f, 0.08f, 8, 0.28f, 0.30f, 0.35f, CustomWorldMat.SMELTER_IRON)
            }
            // Forged iron log dog-clamps gripping the pine trunk onto the carriage bolsters
            m.addBox(MatId.CANVAS_COLOR, wxC - 0.06f, yDeck + 0.38f, zMid - 0.42f, wxC + 0.06f, yDeck + 0.82f, zMid - 0.34f, 0.28f, 0.30f, 0.35f, 1f, CustomWorldMat.SMELTER_IRON)
            m.addBox(MatId.CANVAS_COLOR, wxC - 0.06f, yDeck + 0.38f, zMid + 0.34f, wxC + 0.06f, yDeck + 0.82f, zMid + 0.42f, 0.28f, 0.30f, 0.35f, 1f, CustomWorldMat.SMELTER_IRON)
        }
        // Massive stripped pine trunk on carriage -> 4 freshly split golden planks sliding onto 5-roller outfeed!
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
        val upShaftY = wheelHubY + 1.78f
        m.addSpokedWheel(6.85f, upShaftY, WHEEL_LOCAL_Z, 0.52f, 0.22f, 6, withCogTeeth = true)
        m.addBeam(MatId.TIMBER_DARK, sawX - 0.1f, upShaftY, WHEEL_LOCAL_Z, 7.35f, upShaftY, WHEEL_LOCAL_Z, 0.11f, 0.11f, 8, 0.76f, 0.64f, 0.50f, capEnds = true)
        m.addBeam(MatId.CANVAS_COLOR, sawX + 0.06f, upShaftY, WHEEL_LOCAL_Z + 0.28f, sawX + 0.02f, yDeck + 3.12f, zMid, 0.055f, 0.055f, 6, 0.30f, 0.34f, 0.40f, CustomWorldMat.SMELTER_IRON)
    }

    private fun buildMillraceAndLogPond(m: WorldSawmillYardBuilder.SawmillMeshBuilder) {
        // Ashlar-dressed Stone Millrace Waterwheel Flume Canal (x: 8.45..11.15, z: -15.6..-1.0)
        // widening into a Timber-Soaking Log Pond (x: 11.0..17.9, z: -15.6..-1.0)!
        val wy = m.gy(11.0f, -7.6f) + 0.38f
        val yBase = wy - 0.70f

        // Heavy dressed ashlar canal retaining walls + overhanging beveled stone coping slabs!
        fun cappedStoneWall(x0: Float, z0: Float, x1: Float, z1: Float, topY: Float) {
            m.addBox(MatId.STONE_LIGHT, x0, yBase, z0, x1, topY - 0.10f, z1, 0.78f, 0.76f, 0.70f, 0.50f, CustomWorldMat.FORTRESS_ASHLAR)
            m.addBox(MatId.STONE_LIGHT, x0 - 0.06f, topY - 0.10f, z0 - 0.06f, x1 + 0.06f, topY + 0.04f, z1 + 0.06f, 0.86f, 0.84f, 0.78f, 0.55f, CustomWorldMat.FORTRESS_PLINTH)
        }
        cappedStoneWall(8.42f, -15.6f, 8.90f, -1.0f, wy + 0.46f)
        cappedStoneWall(10.62f, -15.6f, 11.18f, -10.8f, wy + 0.36f)
        cappedStoneWall(10.62f, -4.4f, 11.18f, -1.0f, wy + 0.36f)
        cappedStoneWall(10.80f, -15.6f, 17.85f, -15.08f, wy + 0.32f)
        cappedStoneWall(17.36f, -15.6f, 17.90f, -1.0f, wy + 0.32f)
        cappedStoneWall(8.42f, -1.48f, 17.90f, -0.92f, wy + 0.32f)
        // Outer stone buttress piers bracing the East log-pond wall
        for (bz in floatArrayOf(-13.2f, -9.8f, -6.4f, -3.0f)) {
            m.addBox(MatId.STONE_LIGHT, 17.86f, yBase, bz - 0.34f, 18.26f, wy + 0.24f, bz + 0.34f, 0.76f, 0.74f, 0.68f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
        }
        // Deep dark wet riverbed floor beneath canal & log pond
        m.addBox(MatId.STONE_LIGHT, 8.8f, yBase, -15.2f, 17.5f, yBase + 0.24f, -1.4f, 0.34f, 0.44f, 0.48f)

        // Real animated shimmering turquoise/blue water surface flowing through the flume & log pond!
        m.addWaterRect(8.85f, -15.25f, 17.42f, -1.42f, wy)

        // Elevated Timber-Trestle Millrace Aqueduct Flume pouring water directly onto the 20-bucket Waterwheel!
        val chuteY = wy + 1.92f
        // 3 Braced A-frame timber trestle bents on stone footings supporting the elevated aqueduct trough
        for (tz in floatArrayOf(-14.6f, -12.6f, -10.7f)) {
            for (tx in floatArrayOf(9.06f, 10.14f)) {
                m.addCylinder(MatId.TIMBER_DARK, tx, wy - 0.20f, tz, 0.11f, 0.095f, chuteY - wy + 0.28f, 6, 0.74f, 0.62f, 0.48f)
            }
            m.addBeam(MatId.TIMBER_DARK, 8.95f, chuteY - 0.06f, tz, 10.25f, chuteY - 0.06f, tz, 0.10f, 0.10f, 5, 0.76f, 0.64f, 0.50f)
            m.addBeam(MatId.TIMBER_DARK, 9.08f, wy + 0.30f, tz, 10.12f, chuteY - 0.12f, tz, 0.065f, 0.065f, 4, 0.72f, 0.60f, 0.46f)
        }
        // Plank-sided wooden aqueduct trough (open top!) with wrought-iron tie-yokes
        m.addBox(MatId.TIMBER_DARK, 9.02f, chuteY, -15.55f, 10.18f, chuteY + 0.12f, -10.05f, 0.76f, 0.64f, 0.48f)
        m.addBox(MatId.TIMBER_DARK, 9.02f, chuteY + 0.10f, -15.55f, 9.16f, chuteY + 0.62f, -10.05f, 0.80f, 0.68f, 0.52f)
        m.addBox(MatId.TIMBER_DARK, 10.04f, chuteY + 0.10f, -15.55f, 10.18f, chuteY + 0.62f, -10.05f, 0.80f, 0.68f, 0.52f)
        for (sz in floatArrayOf(-14.6f, -12.6f, -10.6f)) {
            m.addBox(MatId.CANVAS_COLOR, 8.98f, chuteY - 0.04f, sz - 0.05f, 10.22f, chuteY + 0.66f, sz + 0.05f, 0.24f, 0.26f, 0.30f, 1f, CustomWorldMat.SMELTER_IRON)
        }
        // Adjustable Sluice Gate Frame with forged iron rack-and-pinion handwheel at z = -11.4!
        val sgZ = -11.4f
        for (sx in floatArrayOf(9.06f, 10.14f)) {
            m.addBox(MatId.TIMBER_DARK, sx - 0.08f, chuteY, sgZ - 0.08f, sx + 0.08f, chuteY + 1.68f, sgZ + 0.08f, 0.72f, 0.60f, 0.46f)
        }
        m.addBox(MatId.TIMBER_DARK, 8.98f, chuteY + 1.56f, sgZ - 0.09f, 10.22f, chuteY + 1.74f, sgZ + 0.09f, 0.74f, 0.62f, 0.48f)
        m.addBox(MatId.TIMBER_BARN, 9.16f, chuteY + 0.22f, sgZ - 0.04f, 10.04f, chuteY + 1.05f, sgZ + 0.04f, 0.84f, 0.70f, 0.52f)
        m.addCylinder(MatId.CANVAS_COLOR, 9.60f, chuteY + 1.02f, sgZ, 0.042f, 0.042f, 0.92f, 6, 0.30f, 0.34f, 0.40f, CustomWorldMat.SMELTER_IRON)
        m.addSpokedWheel(10.30f, chuteY + 1.48f, sgZ, 0.32f, 0.05f, 6)

        // Flowing water inside the aqueduct trough + multi-layer cascading waterfall sheet & tailrace splash foam!
        m.addWaterRect(9.16f, -15.42f, 10.04f, -10.12f, chuteY + 0.48f)
        m.addQuad(MatId.CANVAS_COLOR, 9.20f, wy + 0.02f, -9.85f, 10.00f, wy + 0.02f, -9.85f, 10.00f, chuteY + 0.46f, -10.15f, 9.20f, chuteY + 0.46f, -10.15f, 0f, 0f, 1f, 2f, 0.82f, 0.95f, 1.00f)
        m.addQuad(MatId.CANVAS_COLOR, 9.28f, wy + 0.06f, -9.72f, 9.92f, wy + 0.06f, -9.72f, 9.92f, chuteY + 0.38f, -10.06f, 9.28f, chuteY + 0.38f, -10.06f, 0f, 0f, 1f, 2f, 0.94f, 0.98f, 1.00f)
        // Frothy whitewater splash plumes beneath the spinning waterwheel buckets!
        for (fz in floatArrayOf(-9.6f, -8.3f, -6.9f, -5.8f)) {
            m.addSphere(MatId.CANVAS_COLOR, 9.58f, wy + 0.02f, fz, 0.56f, 0.14f, 0.48f, 3, 7, 0.94f, 0.98f, 1.00f)
        }

        // Arched Timber Footbridge spanning the south tailrace flume (x: 8.35..11.25, z: -2.9..-1.7) with handrails!
        val brZ0 = -2.85f; val brZ1 = -1.75f
        for (seg in 0 until 6) {
            val t0 = seg / 6f; val t1 = (seg + 1) / 6f
            val bx0 = 8.40f + t0 * 2.80f; val bx1 = 8.40f + t1 * 2.80f
            val by0 = wy + 0.48f + sin(t0 * PI.toFloat()) * 0.32f
            val by1 = wy + 0.48f + sin(t1 * PI.toFloat()) * 0.32f
            m.addQuad(MatId.TIMBER_BARN, bx0, by0, brZ1, bx1, by1, brZ1, bx1, by1, brZ0, bx0, by0, brZ0, 0f, 0f, 1f, 1f, 0.88f, 0.76f, 0.58f)
            for (rz in floatArrayOf(brZ0 + 0.05f, brZ1 - 0.05f)) {
                m.addBeam(MatId.TIMBER_DARK, bx0, by0 + 0.78f, rz, bx1, by1 + 0.78f, rz, 0.042f, 0.042f, 5, 0.74f, 0.62f, 0.48f)
                if (seg % 2 == 0) {
                    m.addCylinder(MatId.TIMBER_DARK, bx0, by0, rz, 0.045f, 0.042f, 0.82f, 5, 0.74f, 0.62f, 0.48f)
                }
            }
        }

        // Wooden Log-Pond Pike-Pole Pier & Mooring Bollards along the South Pond Edge (x: 11.4..17.3, z: -1.55..-0.55)
        m.addBox(MatId.TIMBER_BARN, 11.35f, wy + 0.24f, -1.62f, 17.30f, wy + 0.38f, -0.68f, 0.86f, 0.74f, 0.56f)
        for (px in floatArrayOf(11.65f, 13.45f, 15.25f, 17.05f)) {
            m.addCylinder(MatId.TIMBER_DARK, px, yBase, -1.52f, 0.11f, 0.10f, wy - yBase + 0.96f, 7, 0.72f, 0.60f, 0.46f)
            m.addCylinder(MatId.CANVAS_COLOR, px, wy + 0.82f, -1.52f, 0.115f, 0.115f, 0.09f, 7, 0.26f, 0.28f, 0.32f, CustomWorldMat.SMELTER_IRON)
        }
        m.addLantern(17.05f, wy + 0.98f, -1.52f, 0.82f)

        // 7 Varied Floating Debarked Pine Logs soaking in the Shimmering Log Pond!
        val floatLogs = arrayOf(
            floatArrayOf(12.2f, -13.9f, 16.5f, -13.1f, 0.26f),
            floatArrayOf(12.6f, -12.0f, 16.6f, -11.3f, 0.24f),
            floatArrayOf(12.0f, -10.1f, 16.4f, -9.4f, 0.28f),
            floatArrayOf(12.7f, -8.2f, 16.7f, -7.6f, 0.25f),
            floatArrayOf(12.1f, -6.3f, 16.3f, -5.7f, 0.27f),
            floatArrayOf(12.5f, -4.5f, 16.6f, -3.9f, 0.24f),
            floatArrayOf(11.9f, -2.7f, 15.9f, -2.4f, 0.25f)
        )
        for ((idx, fl) in floatLogs.withIndex()) {
            val tone = 0.74f + (idx % 3) * 0.06f
            m.addBeam(MatId.TREE_BARK, fl[0], wy + 0.04f, fl[1], fl[2], wy + 0.04f, fl[3], fl[4], fl[4] * 0.92f, 8, tone, tone * 0.82f, tone * 0.64f, capEnds = true)
        }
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
