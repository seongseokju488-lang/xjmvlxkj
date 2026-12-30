package com.example.anno3d

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Photorealistic, Ultra-Detailed 19th-Century Victorian Brick Factory ("아노 벽돌 공장")
 * situated on the East-Southeast industrial terrace inside the Aurelia Citadel Wall
 * (`BRICK_FACTORY_X = 272, BRICK_FACTORY_Z = 108`), right beside the clay-rich Hero Mudflat
 * while resting 100% on dry, level ground.
 *
 * Architectural & Industrial Highlights:
 *  - Victorian Hoffmann Continuous Ring Kiln with 3 deeply recessed vaulted firing arches,
 *    animated incandescent ember beds (`SMELTER_MOLTEN`), live 3D flickering kiln fire & rising
 *    embers (via `SmelterFireRenderer`), iron buckstays & star tie-rods, elevated slate-roofed
 *    coal-charging deck with 12 cast-iron pot lids, and exterior timber stairs
 *  - Towering 15.2m Tapered Circular Victorian Brick Smokestack with octagonal limestone base,
 *    riveted iron tension hoops, steeplejack ladder, corbeled crown, arched masonry flue duct,
 *    and real-time billowing chimney smoke
 *  - West Brick Molding Hall (red brick, limestone quoins, arched multi-pane factory windows,
 *    terracotta tile roof & skylight monitor) with open molding benches & wooden brick molds
 *  - Geared Vertical Clay Pug-Mill Press, timber-cribbed Wet Clay Pit, raw clay & tempering sand
 *    bunkers, and stone-rimmed Clay Tempering Water Basin with live animated reflective water
 *  - Two open-air Terracotta-Roofed Green-Brick Hack Drying Sheds packed with 4 tiers of sun-drying
 *    raw clay bricks, narrow-gauge steel kiln rail tramway with 2 loaded brick railcars, 7 banded
 *    red/clinker/buff brick pallets, coal bunker, 2 wheelbarrows, and a heavy 4-wheeled Brick Dray Wagon
 *  - Brick & limestone perimeter compound wall with wrought-iron fencing, North Freight Gatehouse
 *    Arch (to East Citadel Highway), West Dispatch Gatehouse Arch (to SE Citadel Highway), and
 *    8 animated Brick Factory Workers (Kiln Stokers, Brick Molders, Brick Haulers).
 */
data class WorldBrickFactoryData(
    val matChunks: List<WorldMatChunk>,
    val shadowVerts: FloatArray,
    val waterVerts: FloatArray
)

enum class BrickFactoryWorkerRole {
    KILN_STOKER,
    BRICK_MOLDER,
    BRICK_HAULER
}

data class BrickFactoryWorkerActor(
    val role: BrickFactoryWorkerRole,
    val homeLx: Float,
    val homeLz: Float,
    val faceYaw: Float,
    val phaseOffset: Float,
    val loopIndex: Int,
    val shirtR: Float,
    val shirtG: Float,
    val shirtB: Float
)

data class BrickFactoryWorkerUnitMesh(
    val bodyVerts: FloatArray,
    val coatVerts: FloatArray,
    val propVerts: FloatArray
)

object WorldBrickFactoryBuilder {

    private const val TWO_PI = (PI * 2.0).toFloat()

    // Exact local coordinates of the 3 Hoffmann Kiln arched firing chambers (shared with SmelterFireRenderer!)
    val KILN_ARCH_X = floatArrayOf(-0.6f, 5.0f, 10.6f)
    const val KILN_FRONT_Z = -4.4f

    fun renderedTerrainY(wx: Float, wz: Float): Float =
        WorldMilitaryBarracksBuilder.renderedTerrainY(wx, wz)

    fun buildBrickFactory(): WorldBrickFactoryData {
        val b = BrickFactoryMeshBuilder(WorldGeography.BRICK_FACTORY_X, WorldGeography.BRICK_FACTORY_Z)
        buildCourtyardAndPerimeter(b)
        buildHoffmannKilnAndSmokestack(b)
        buildMoldingHallPugMillAndClayPit(b)
        buildDryingYardRailAndDispatch(b)
        return b.build()
    }

    // =========================================================================
    // 1. COURTYARD PAVING, PERIMETER WALL & TWIN VICTORIAN GATEHOUSE ARCHES
    // =========================================================================
    private fun buildCourtyardAndPerimeter(b: BrickFactoryMeshBuilder) {
        // Main cobblestone industrial yard with subtle terracotta clay-dust warm tint
        b.addTerrainPatch(
            MatId.STONE_LIGHT, -20.2f, -16.2f, 20.2f, 16.2f,
            lift = 0.042f, nx = 10, nz = 8, uvScale = 0.22f,
            r = 0.90f, g = 0.85f, b = 0.80f,
            custom = CustomWorldMat.MARKET_COBBLESTONE
        )
        // Warm clay-dusted dispatch & drying apron
        b.addTerrainPatch(
            MatId.DIRT_ROAD, -9.8f, -3.4f, 18.4f, 13.8f,
            lift = 0.052f, nx = 8, nz = 6, uvScale = 0.26f,
            r = 0.90f, g = 0.82f, b = 0.72f,
            custom = CustomWorldMat.STABLE_SAND
        )
        // Soot-darkened firing apron directly in front of the Hoffmann Kiln arches
        b.addTerrainPatch(
            MatId.STONE_LIGHT, -4.6f, -4.8f, 15.2f, -1.6f,
            lift = 0.058f, nx = 6, nz = 2, uvScale = 0.30f,
            r = 0.68f, g = 0.64f, b = 0.62f,
            custom = CustomWorldMat.FORTRESS_ASHLAR
        )

        // Helper for brick-and-iron compound wall segments along X or Z
        fun wallBayX(x0: Float, x1: Float, z: Float) {
            val len = x1 - x0
            if (len < 0.8f) return
            val segs = maxOf(1, (len / 4.2f).toInt())
            val dx = len / segs
            for (i in 0 until segs) {
                val xa = x0 + i * dx; val xb = xa + dx
                val ym = b.gy((xa + xb) * 0.5f, z)
                // Limestone foundation + red brick dwarf wall + coping
                b.addBox(MatId.STONE_LIGHT, xa, ym - 0.14f, z - 0.28f, xb, ym + 0.36f, z + 0.28f, 0.88f, 0.86f, 0.82f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
                b.addBox(MatId.WALL_BRICK, xa, ym + 0.34f, z - 0.24f, xb, ym + 1.38f, z + 0.24f, 0.94f, 0.70f, 0.58f, 0.52f, CustomWorldMat.MARKET_BRICK)
                b.addBox(MatId.WALL_CREAM, xa - 0.02f, ym + 1.38f, z - 0.29f, xb + 0.02f, ym + 1.52f, z + 0.29f, 0.94f, 0.91f, 0.86f, 0.6f, CustomWorldMat.PALACE_LIMESTONE)
                // Wrought-iron top fence rail & vertical spears
                b.addBox(MatId.ROOF_SLATE, xa, ym + 2.18f, z - 0.04f, xb, ym + 2.26f, z + 0.04f, 0.22f, 0.24f, 0.27f, 0.7f, CustomWorldMat.SMELTER_IRON)
                val pickets = maxOf(4, (dx / 0.42f).toInt())
                for (p in 1 until pickets) {
                    val px = xa + dx * p / pickets
                    b.addBox(MatId.ROOF_SLATE, px - 0.025f, ym + 1.50f, z - 0.025f, px + 0.025f, ym + 2.34f, z + 0.025f, 0.22f, 0.24f, 0.27f, 0.8f, CustomWorldMat.SMELTER_IRON)
                }
                // Brick pier with limestone cap at bay ends
                for (px in floatArrayOf(xa, xb)) {
                    val py = b.gy(px, z)
                    b.addBox(MatId.WALL_BRICK, px - 0.34f, py - 0.14f, z - 0.36f, px + 0.34f, py + 2.36f, z + 0.36f, 0.96f, 0.72f, 0.58f, 0.55f, CustomWorldMat.MARKET_BRICK)
                    b.addBox(MatId.WALL_CREAM, px - 0.40f, py + 2.36f, z - 0.42f, px + 0.40f, py + 2.56f, z + 0.42f, 0.96f, 0.93f, 0.88f, 0.6f, CustomWorldMat.PALACE_LIMESTONE)
                }
            }
        }

        fun wallBayZ(x: Float, z0: Float, z1: Float) {
            val len = z1 - z0
            if (len < 0.8f) return
            val segs = maxOf(1, (len / 4.2f).toInt())
            val dz = len / segs
            for (i in 0 until segs) {
                val za = z0 + i * dz; val zb = za + dz
                val ym = b.gy(x, (za + zb) * 0.5f)
                b.addBox(MatId.STONE_LIGHT, x - 0.28f, ym - 0.14f, za, x + 0.28f, ym + 0.36f, zb, 0.88f, 0.86f, 0.82f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
                b.addBox(MatId.WALL_BRICK, x - 0.24f, ym + 0.34f, za, x + 0.24f, ym + 1.38f, zb, 0.94f, 0.70f, 0.58f, 0.52f, CustomWorldMat.MARKET_BRICK)
                b.addBox(MatId.WALL_CREAM, x - 0.29f, ym + 1.38f, za - 0.02f, x + 0.29f, ym + 1.52f, zb + 0.02f, 0.94f, 0.91f, 0.86f, 0.6f, CustomWorldMat.PALACE_LIMESTONE)
                b.addBox(MatId.ROOF_SLATE, x - 0.04f, ym + 2.18f, za, x + 0.04f, ym + 2.26f, zb, 0.22f, 0.24f, 0.27f, 0.7f, CustomWorldMat.SMELTER_IRON)
                val pickets = maxOf(4, (dz / 0.42f).toInt())
                for (p in 1 until pickets) {
                    val pz = za + dz * p / pickets
                    b.addBox(MatId.ROOF_SLATE, x - 0.025f, ym + 1.50f, pz - 0.025f, x + 0.025f, ym + 2.34f, pz + 0.025f, 0.22f, 0.24f, 0.27f, 0.8f, CustomWorldMat.SMELTER_IRON)
                }
                for (pz in floatArrayOf(za, zb)) {
                    val py = b.gy(x, pz)
                    b.addBox(MatId.WALL_BRICK, x - 0.36f, py - 0.14f, pz - 0.34f, x + 0.36f, py + 2.36f, pz + 0.34f, 0.96f, 0.72f, 0.58f, 0.55f, CustomWorldMat.MARKET_BRICK)
                    b.addBox(MatId.WALL_CREAM, x - 0.42f, py + 2.36f, pz - 0.40f, x + 0.42f, py + 2.56f, pz + 0.40f, 0.96f, 0.93f, 0.88f, 0.6f, CustomWorldMat.PALACE_LIMESTONE)
                }
            }
        }

        // North wall (opening at x = -2.8..2.8 for North Freight Gatehouse)
        wallBayX(-20.4f, -2.8f, -16.4f)
        wallBayX(2.8f, 20.4f, -16.4f)
        // South wall (continuous brick & iron frontage)
        wallBayX(-20.4f, 20.4f, 16.4f)
        // East wall (continuous)
        wallBayZ(20.4f, -16.4f, 16.4f)
        // West wall (opening at z = -2.8..2.8 for West Dispatch Gatehouse)
        wallBayZ(-20.4f, -16.4f, -2.8f)
        wallBayZ(-20.4f, 2.8f, 16.4f)

        // North Freight Gatehouse Arch (lx = 0, lz = -16.4)
        val ny = b.gy(0f, -16.4f)
        for (gx in floatArrayOf(-2.95f, 2.95f)) {
            b.addBox(MatId.STONE_LIGHT, gx - 0.62f, ny - 0.16f, -17.02f, gx + 0.62f, ny + 0.55f, -15.78f, 0.92f, 0.89f, 0.84f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            b.addBox(MatId.WALL_BRICK, gx - 0.52f, ny + 0.54f, -16.92f, gx + 0.52f, ny + 4.05f, -15.88f, 0.98f, 0.72f, 0.58f, 0.5f, CustomWorldMat.MARKET_BRICK)
            b.addBox(MatId.WALL_CREAM, gx - 0.62f, ny + 4.05f, -17.02f, gx + 0.62f, ny + 4.35f, -15.78f, 0.96f, 0.93f, 0.88f, 0.6f, CustomWorldMat.PALACE_LIMESTONE)
            // Warm glowing brass gatehouse lantern atop each pier
            b.addCylinder(MatId.ROOF_SLATE, gx, ny + 4.34f, -16.4f, 0.16f, 0.10f, 0.24f, 8, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON)
            b.addBox(MatId.WALL_CREAM, gx - 0.18f, ny + 4.56f, -16.58f, gx + 0.18f, ny + 4.96f, -16.22f, 1.0f, 0.88f, 0.45f, 0.8f, CustomWorldMat.PALACE_GOLD)
            b.addCylinder(MatId.ROOF_SLATE, gx, ny + 4.96f, -16.4f, 0.26f, 0.04f, 0.24f, 8, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON)
        }
        // Riveted iron overhead sign arch + golden Victorian crest plaque
        b.addBox(MatId.ROOF_SLATE, -2.95f, ny + 3.85f, -16.56f, 2.95f, ny + 4.32f, -16.24f, 0.24f, 0.26f, 0.30f, 0.6f, CustomWorldMat.SMELTER_IRON)
        b.addBox(MatId.WALL_CREAM, -1.65f, ny + 3.74f, -16.64f, 1.65f, ny + 4.44f, -16.16f, 0.98f, 0.82f, 0.36f, 0.7f, CustomWorldMat.PALACE_GOLD)

        // West Dispatch Gatehouse Arch (lx = -20.4, lz = 0.0)
        val wy = b.gy(-20.4f, 0f)
        for (gz in floatArrayOf(-2.95f, 2.95f)) {
            b.addBox(MatId.STONE_LIGHT, -21.02f, wy - 0.16f, gz - 0.62f, -19.78f, wy + 0.55f, gz + 0.62f, 0.92f, 0.89f, 0.84f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            b.addBox(MatId.WALL_BRICK, -20.92f, wy + 0.54f, gz - 0.52f, -19.88f, wy + 3.95f, gz + 0.52f, 0.98f, 0.72f, 0.58f, 0.5f, CustomWorldMat.MARKET_BRICK)
            b.addBox(MatId.WALL_CREAM, -21.02f, wy + 3.95f, gz - 0.62f, -19.78f, wy + 4.25f, gz + 0.62f, 0.96f, 0.93f, 0.88f, 0.6f, CustomWorldMat.PALACE_LIMESTONE)
            b.addBox(MatId.WALL_CREAM, -20.58f, wy + 4.25f, gz - 0.18f, -20.22f, wy + 4.65f, gz + 0.18f, 1.0f, 0.88f, 0.45f, 0.8f, CustomWorldMat.PALACE_GOLD)
        }
        b.addBox(MatId.ROOF_SLATE, -20.56f, wy + 3.76f, -2.95f, -20.24f, wy + 4.22f, 2.95f, 0.24f, 0.26f, 0.30f, 0.6f, CustomWorldMat.SMELTER_IRON)
        b.addBox(MatId.WALL_CREAM, -20.64f, wy + 3.68f, -1.55f, -20.16f, wy + 4.32f, 1.55f, 0.98f, 0.82f, 0.36f, 0.7f, CustomWorldMat.PALACE_GOLD)
    }

    // =========================================================================
    // 2. HOFFMANN CONTINUOUS RING KILN & TOWERING TAPERED BRICK SMOKESTACK
    // =========================================================================
    private fun buildHoffmannKilnAndSmokestack(b: BrickFactoryMeshBuilder) {
        val x0 = -3.8f; val x1 = 14.6f
        val z0 = -13.6f; val z1 = KILN_FRONT_Z // -4.4f
        val y0 = b.gy(5.4f, -9.0f) - 0.12f
        b.addShadowBlob(5.4f, -9.0f, 11.4f, 6.2f, 0.48f, 14)

        // Heavy Ashlar Limestone Plinth supporting the massive Hoffmann Ring Kiln
        b.addBox(MatId.STONE_LIGHT, x0 - 0.35f, y0 - 0.16f, z0 - 0.35f, x1 + 0.35f, y0 + 0.62f, z1 + 0.20f, 0.82f, 0.79f, 0.74f, 0.38f, CustomWorldMat.FORTRESS_ASHLAR)

        // Main Massive Kiln Brick Body (split into rear core + piers between the 3 recessed firing arches!)
        val kilnH = 4.35f
        // Rear solid masonry chamber core (z0 .. z1 - 1.32) — leaves full recessed space for the 3 firing chambers!
        b.addBox(MatId.WALL_BRICK, x0, y0 + 0.58f, z0, x1, y0 + kilnH, z1 - 1.30f, 0.96f, 0.72f, 0.58f, 0.38f, CustomWorldMat.MARKET_BRICK)
        // Upper lintel frieze running continuously across the front above all 3 firing arches (y = 2.65..kilnH)
        b.addBox(MatId.WALL_BRICK, x0, y0 + 2.52f, z1 - 1.32f, x1, y0 + kilnH, z1, 0.94f, 0.70f, 0.56f, 0.38f, CustomWorldMat.MARKET_BRICK)

        // Thick battered masonry piers flanking & separating the 3 firing arches (`-0.6, 5.0, 10.6`, each halfW = 1.05)
        val pierRanges = arrayOf(
            floatArrayOf(x0, KILN_ARCH_X[0] - 1.05f),
            floatArrayOf(KILN_ARCH_X[0] + 1.05f, KILN_ARCH_X[1] - 1.05f),
            floatArrayOf(KILN_ARCH_X[1] + 1.05f, KILN_ARCH_X[2] - 1.05f),
            floatArrayOf(KILN_ARCH_X[2] + 1.05f, x1)
        )
        for (pr in pierRanges) {
            b.addBox(MatId.WALL_BRICK, pr[0], y0 + 0.58f, z1 - 1.32f, pr[1], y0 + 2.62f, z1, 0.96f, 0.72f, 0.58f, 0.40f, CustomWorldMat.MARKET_BRICK)
        }

        // 3 Deeply Recessed Vaulted Hoffmann Firing Chambers with live incandescent ember beds!
        for (ax in KILN_ARCH_X) {
            b.addKilnArchFirebox(ax, y0 + 0.14f, z1, halfW = 1.05f, archH = 2.18f)
        }

        // Corbeled limestone cornice & battered corner quoins around the Hoffmann Kiln
        b.addBox(MatId.WALL_CREAM, x0 - 0.22f, y0 + kilnH - 0.18f, z0 - 0.22f, x1 + 0.22f, y0 + kilnH + 0.16f, z1 + 0.22f, 0.92f, 0.89f, 0.84f, 0.45f, CustomWorldMat.PALACE_LIMESTONE)
        for (qx in floatArrayOf(x0 - 0.10f, x1 - 0.42f)) {
            for (qz in floatArrayOf(z0 - 0.10f, z1 - 0.42f)) {
                for (q in 0 until 6) {
                    val qy = y0 + 0.64f + q * 0.60f
                    b.addBox(MatId.WALL_CREAM, qx, qy, qz, qx + 0.52f, qy + 0.34f, qz + 0.52f, 0.94f, 0.90f, 0.84f, 0.7f, CustomWorldMat.PALACE_LIMESTONE)
                }
            }
        }

        // Vertical steel buckstays & cast-iron star tie-rod anchors bracing the kiln against thermal expansion!
        val buckX = floatArrayOf(-3.2f, 2.2f, 7.8f, 13.8f)
        for (bx in buckX) {
            b.addBox(MatId.ROOF_SLATE, bx - 0.10f, y0 + 0.20f, z1 - 0.04f, bx + 0.10f, y0 + kilnH + 0.32f, z1 + 0.18f, 0.22f, 0.23f, 0.26f, 0.6f, CustomWorldMat.SMELTER_IRON)
            b.addBox(MatId.ROOF_SLATE, bx - 0.10f, y0 + 0.20f, z0 - 0.18f, bx + 0.10f, y0 + kilnH + 0.32f, z0 + 0.04f, 0.22f, 0.23f, 0.26f, 0.6f, CustomWorldMat.SMELTER_IRON)
            // Cast-iron S-anchor star plates
            b.addBox(MatId.ROOF_SLATE, bx - 0.26f, y0 + 3.10f, z1 + 0.08f, bx + 0.26f, y0 + 3.44f, z1 + 0.22f, 0.26f, 0.27f, 0.30f, 0.8f, CustomWorldMat.SMELTER_IRON)
        }

        // Elevated Coal-Charging Deck atop the Hoffmann Kiln (12 cast-iron coal-feed pot lids!)
        val deckY = y0 + kilnH + 0.16f
        b.addBox(MatId.STONE_LIGHT, x0 - 0.10f, deckY - 0.08f, z0 - 0.10f, x1 + 0.10f, deckY + 0.08f, z1 + 0.10f, 0.66f, 0.62f, 0.58f, 0.4f, CustomWorldMat.FORTRESS_ASHLAR)
        for (row in 0 until 2) {
            val pz = z0 + 2.4f + row * 4.2f
            for (col in 0 until 6) {
                val px = x0 + 1.6f + col * 3.0f
                b.addCylinder(MatId.ROOF_SLATE, px, deckY + 0.06f, pz, 0.34f, 0.28f, 0.22f, 10, 0.24f, 0.25f, 0.28f, CustomWorldMat.SMELTER_IRON)
            }
        }

        // Open-sided Timber-Framed Upper Firing House & Slate Roof shielding the coal-charging deck
        val roofEaveY = deckY + 2.55f
        val roofRidgeY = deckY + 4.25f
        for (i in 0..5) {
            val px = x0 + 0.28f + i * ((x1 - x0 - 0.56f) / 5f)
            for (pz in floatArrayOf(z0 + 0.28f, z1 - 0.28f)) {
                b.addBox(MatId.TIMBER_DARK, px - 0.13f, deckY, pz - 0.13f, px + 0.13f, roofEaveY, pz + 0.13f, 0.72f, 0.58f, 0.46f, 0.6f)
            }
            // Timber roof tie-beams
            b.addBox(MatId.TIMBER_DARK, px - 0.10f, roofEaveY - 0.12f, z0 + 0.20f, px + 0.10f, roofEaveY + 0.06f, z1 - 0.20f, 0.72f, 0.58f, 0.46f, 0.6f)
        }
        // Timber safety railings around the elevated coal-charging deck
        for (rz in floatArrayOf(z0 + 0.24f, z1 - 0.24f)) {
            b.addBox(MatId.TIMBER_BARN, x0 + 0.20f, deckY + 0.88f, rz - 0.06f, x1 - 0.20f, deckY + 1.00f, rz + 0.06f, 0.82f, 0.70f, 0.56f, 0.6f)
            b.addBox(MatId.TIMBER_BARN, x0 + 0.20f, deckY + 0.46f, rz - 0.05f, x1 - 0.20f, deckY + 0.56f, rz + 0.05f, 0.80f, 0.68f, 0.54f, 0.6f)
        }
        // Steep Victorian Mansard Slate Roof + Louvered Ridge Heat-Vent Monitor
        b.addPitchedRoof(
            MatId.ROOF_SLATE,
            x0 - 0.10f, x1 + 0.10f, z0 - 0.10f, z1 + 0.10f,
            yEave = roofEaveY, yRidge = roofRidgeY,
            ridgeAlongX = true, overhang = 0.55f,
            r = 0.92f, g = 0.93f, b = 0.96f,
            custom = CustomWorldMat.PALACE_MANSARD,
            gableMat = CustomWorldMat.MARKET_BRICK,
            includeGables = false
        )
        // Clerestory ridge heat-vent monitor with warm internal kiln glow strip
        b.addBox(MatId.ROOF_SLATE, x0 + 2.4f, roofRidgeY - 0.10f, -9.65f, x1 - 2.4f, roofRidgeY + 0.65f, -8.35f, 0.30f, 0.30f, 0.34f, 0.6f, CustomWorldMat.SMELTER_IRON)
        b.addBox(MatId.WALL_BRICK, x0 + 2.7f, roofRidgeY + 0.05f, -9.68f, x1 - 2.7f, roofRidgeY + 0.42f, -8.32f, 1.0f, 0.72f, 0.38f, 0.8f, CustomWorldMat.SMELTER_MOLTEN)
        b.addPitchedRoof(
            MatId.ROOF_SLATE,
            x0 + 2.2f, x1 - 2.2f, -9.75f, -8.25f,
            yEave = roofRidgeY + 0.62f, yRidge = roofRidgeY + 1.18f,
            ridgeAlongX = true, overhang = 0.28f,
            r = 0.88f, g = 0.90f, b = 0.94f,
            custom = CustomWorldMat.PALACE_MANSARD,
            includeGables = false
        )

        // Exterior Timber Coal-Charging Staircase on the West side of the Kiln (`x = -5.1..-3.8`)
        val steps = 11
        for (st in 0 until steps) {
            val frac = st.toFloat() / steps
            val sy = y0 + 0.25f + frac * (deckY - y0 - 0.15f)
            val sz = z1 - 0.6f - frac * 5.8f
            b.addBox(MatId.TIMBER_BARN, x0 - 1.25f, sy, sz - 0.30f, x0 - 0.04f, sy + 0.12f, sz + 0.30f, 0.84f, 0.72f, 0.58f, 0.7f)
        }
        b.addBeam(MatId.TIMBER_DARK, x0 - 1.20f, y0 + 0.20f, z1 - 0.3f, x0 - 1.20f, deckY + 0.05f, z1 - 6.4f, 0.09f, 0.72f, 0.58f, 0.46f)
        b.addBeam(MatId.TIMBER_DARK, x0 - 1.20f, y0 + 1.10f, z1 - 0.3f, x0 - 1.20f, deckY + 0.95f, z1 - 6.4f, 0.055f, 0.76f, 0.64f, 0.50f)

        // =====================================================================
        // TOWERING TAPERED VICTORIAN BRICK SMOKESTACK (lx = 16.4, lz = -10.8)
        // Height = 15.2m local (x 0.78 = 11.85m world -> majestic yet below Town Hall!)
        // =====================================================================
        val sx = 16.4f; val sz = -10.8f
        val sy0 = b.gy(sx, sz) - 0.15f
        b.addShadowBlob(sx, sz, 2.8f, 2.8f, 0.46f, 12)

        // Arched brick underground-to-stack exhaust flue duct linking Hoffmann Kiln -> Smokestack
        b.addBox(MatId.WALL_BRICK, x1 - 0.15f, sy0, sz - 1.05f, sx - 0.90f, sy0 + 2.45f, sz + 1.05f, 0.90f, 0.66f, 0.54f, 0.45f, CustomWorldMat.SMELTER_BRICK)
        b.addBox(MatId.WALL_CREAM, x1 - 0.15f, sy0 + 2.44f, sz - 1.12f, sx - 0.85f, sy0 + 2.66f, sz + 1.12f, 0.90f, 0.87f, 0.82f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)

        // Massive octagonal limestone & red-brick pedestal base (h = 3.2m)
        b.addCylinder(MatId.STONE_LIGHT, sx, sy0, sz, 1.98f, 1.84f, 1.15f, 8, 0.88f, 0.85f, 0.80f, CustomWorldMat.FORTRESS_ASHLAR)
        b.addCylinder(MatId.WALL_BRICK, sx, sy0 + 1.12f, sz, 1.78f, 1.62f, 2.05f, 8, 0.94f, 0.70f, 0.56f, CustomWorldMat.MARKET_BRICK)
        b.addCylinder(MatId.WALL_CREAM, sx, sy0 + 3.14f, sz, 1.72f, 1.66f, 0.34f, 8, 0.94f, 0.91f, 0.86f, CustomWorldMat.PALACE_LIMESTONE)

        // Tapered circular Victorian red-brick chimney shaft (3.45m -> 14.35m)
        b.addCylinder(MatId.WALL_BRICK, sx, sy0 + 3.44f, sz, 1.46f, 0.82f, 10.95f, 14, 0.96f, 0.70f, 0.56f, CustomWorldMat.MARKET_BRICK, capTop = false)
        // 5 Riveted Cast-Iron Tension Bands hugging the tapered shaft
        for (band in 0 until 5) {
            val f = (band + 1f) / 6f
            val by = sy0 + 3.44f + f * 10.95f
            val br = 1.46f + (0.82f - 1.46f) * f + 0.045f
            b.addCylinder(MatId.ROOF_SLATE, sx, by, sz, br, br, 0.22f, 14, 0.22f, 0.24f, 0.27f, CustomWorldMat.SMELTER_IRON, capTop = false)
        }
        // Corbeled brick-and-limestone decorative crown + soot-darkened cast-iron flue rim
        b.addCylinder(MatId.WALL_BRICK, sx, sy0 + 14.35f, sz, 0.84f, 1.08f, 0.56f, 14, 0.88f, 0.62f, 0.48f, CustomWorldMat.SMELTER_BRICK, capTop = false)
        b.addCylinder(MatId.WALL_CREAM, sx, sy0 + 14.90f, sz, 1.12f, 1.04f, 0.32f, 14, 0.92f, 0.89f, 0.84f, CustomWorldMat.PALACE_LIMESTONE, capTop = true)
        b.addCylinder(MatId.ROOF_SLATE, sx, sy0 + 15.18f, sz, 0.86f, 0.86f, 0.14f, 14, 0.14f, 0.14f, 0.16f, CustomWorldMat.SMELTER_IRON, capTop = true)
        // Bolted iron steeplejack ladder climbing the South face of the smokestack
        for (lxOff in floatArrayOf(-0.22f, 0.22f)) {
            b.addBeam(MatId.ROOF_SLATE, sx + lxOff, sy0 + 1.20f, sz + 1.72f, sx + lxOff, sy0 + 14.40f, sz + 0.92f, 0.032f, 0.24f, 0.25f, 0.28f, CustomWorldMat.SMELTER_IRON)
        }
        for (rung in 0 until 18) {
            val rf = rung / 17f
            val ry = sy0 + 1.50f + rf * 12.60f
            val rz = sz + 1.70f + rf * (0.94f - 1.70f)
            b.addBeam(MatId.ROOF_SLATE, sx - 0.22f, ry, rz, sx + 0.22f, ry, rz, 0.022f, 0.26f, 0.27f, 0.30f, CustomWorldMat.SMELTER_IRON)
        }
    }

    // =========================================================================
    // 3. WEST BRICK MOLDING HALL, GEARED CLAY PUG-MILL & WET CLAY PIT
    // =========================================================================
    private fun buildMoldingHallPugMillAndClayPit(b: BrickFactoryMeshBuilder) {
        // --- A. BRICK MOLDING HALL (x = -17.4..-9.6, z = -12.8..-6.6) ---
        val mx0 = -17.4f; val mx1 = -9.6f
        val mz0 = -12.8f; val mz1 = -6.6f
        val my0 = b.gy(-13.5f, -9.7f) - 0.10f
        b.addShadowBlob(-13.5f, -9.7f, 5.2f, 4.4f, 0.44f, 12)

        val wallH = 4.25f
        b.addBox(MatId.STONE_LIGHT, mx0 - 0.18f, my0 - 0.14f, mz0 - 0.18f, mx1 + 0.18f, my0 + 0.56f, mz1 + 0.18f, 0.88f, 0.85f, 0.80f, 0.45f, CustomWorldMat.PALACE_LIMESTONE)
        b.addBox(MatId.WALL_BRICK, mx0, my0 + 0.54f, mz0, mx1, my0 + wallH, mz1, 0.98f, 0.74f, 0.60f, 0.42f, CustomWorldMat.MARKET_BRICK)
        // Limestone cornice band & arched industrial windows
        b.addBox(MatId.WALL_CREAM, mx0 - 0.14f, my0 + wallH - 0.16f, mz0 - 0.14f, mx1 + 0.14f, my0 + wallH + 0.10f, mz1 + 0.14f, 0.94f, 0.91f, 0.86f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
        for (wx in floatArrayOf(-15.5f, -11.5f)) {
            b.addArchedFactoryWindowZ(wx, my0 + 1.15f, mz1, 0.78f, 2.25f, +1f)
            b.addArchedFactoryWindowZ(wx, my0 + 1.15f, mz0, 0.78f, 2.25f, -1f)
        }
        b.addArchedFactoryWindowX(mx0, my0 + 1.15f, -9.7f, 0.84f, 2.25f, -1f)
        // Wide arched timber workshop doorway facing East toward the Pug-Mill!
        b.addBox(MatId.TIMBER_DARK, mx1 - 0.06f, my0 + 0.42f, -10.8f, mx1 + 0.16f, my0 + 3.05f, -8.6f, 0.58f, 0.42f, 0.30f, 0.6f)
        b.addBox(MatId.WALL_CREAM, mx1 - 0.04f, my0 + 3.05f, -10.95f, mx1 + 0.22f, my0 + 3.30f, -8.45f, 0.94f, 0.90f, 0.84f, 0.7f, CustomWorldMat.PALACE_LIMESTONE)

        // Terracotta Tile Roof + Clerestory Skylight Monitor
        b.addPitchedRoof(
            MatId.ROOF_TERRACOTTA, mx0, mx1, mz0, mz1,
            yEave = my0 + wallH + 0.04f, yRidge = my0 + wallH + 2.35f,
            ridgeAlongX = true, overhang = 0.46f,
            r = 1.0f, g = 0.94f, b = 0.90f,
            custom = CustomWorldMat.VINEYARD_TERRACOTTA_TILE,
            gableMat = CustomWorldMat.MARKET_BRICK
        )
        // Open South Molding Porch Awning + 2 Wooden Brick-Molding Benches with Fresh Wet Clay Bricks!
        val porchZ = mz1 + 2.05f
        for (px in floatArrayOf(mx0 + 0.4f, -13.5f, mx1 - 0.4f)) {
            b.addBox(MatId.TIMBER_DARK, px - 0.10f, my0, porchZ - 0.10f, px + 0.10f, my0 + 2.55f, porchZ + 0.10f, 0.74f, 0.62f, 0.50f, 0.6f)
        }
        b.addQuad(
            MatId.ROOF_TERRACOTTA,
            mx0 - 0.2f, my0 + 2.50f, porchZ + 0.35f,
            mx1 + 0.2f, my0 + 2.50f, porchZ + 0.35f,
            mx1 + 0.2f, my0 + 3.25f, mz1,
            mx0 - 0.2f, my0 + 3.25f, mz1,
            0f, 0f, 3.8f, 1.4f,
            0.98f, 0.92f, 0.88f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE, doubleSided = true
        )
        for (bx in floatArrayOf(-15.2f, -11.8f)) {
            val by = b.gy(bx, mz1 + 1.15f)
            // Heavy oak brick-molding table
            b.addBox(MatId.TIMBER_BARN, bx - 1.15f, by + 0.82f, mz1 + 0.68f, bx + 1.15f, by + 0.94f, mz1 + 1.56f, 0.86f, 0.76f, 0.62f, 0.7f)
            for (lx in floatArrayOf(-1.02f, 1.02f)) {
                for (lz in floatArrayOf(0.76f, 1.48f)) {
                    b.addBox(MatId.TIMBER_DARK, bx + lx - 0.07f, by, mz1 + lz - 0.07f, bx + lx + 0.07f, by + 0.84f, mz1 + lz + 0.07f, 0.72f, 0.60f, 0.48f, 0.7f)
                }
            }
            // Fresh raw clay loaf + wooden 4-cavity brick mold box on tabletop
            b.addBox(MatId.DIRT_ROAD, bx - 0.88f, by + 0.94f, mz1 + 0.86f, bx - 0.14f, by + 1.24f, mz1 + 1.38f, 0.56f, 0.42f, 0.30f, 0.8f, CustomWorldMat.PIG_MUD_GROUND)
            b.addBox(MatId.TIMBER_DARK, bx + 0.08f, by + 0.94f, mz1 + 0.84f, bx + 0.92f, by + 1.12f, mz1 + 1.40f, 0.84f, 0.68f, 0.50f, 0.8f)
            b.addBox(MatId.WALL_BRICK, bx + 0.16f, by + 0.98f, mz1 + 0.92f, bx + 0.84f, by + 1.15f, mz1 + 1.32f, 0.78f, 0.60f, 0.44f, 1.1f, CustomWorldMat.STABLE_SAND)
        }

        // --- B. VERTICAL GEAR-DRIVEN CLAY PUG-MILL PRESS (lx = -7.3, lz = -8.4) ---
        val px = -7.3f; val pz = -8.4f
        val py0 = b.gy(px, pz)
        b.addShadowBlob(px, pz, 2.0f, 2.0f, 0.38f, 10)
        // Heavy oak timber portal frame + iron-hooped vertical mixing barrel
        b.addBox(MatId.STONE_LIGHT, px - 1.35f, py0 - 0.06f, pz - 1.35f, px + 1.35f, py0 + 0.24f, pz + 1.35f, 0.80f, 0.77f, 0.72f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
        b.addCylinder(MatId.TIMBER_DARK, px, py0 + 0.24f, pz, 0.96f, 0.86f, 2.15f, 12, 0.74f, 0.60f, 0.46f)
        for (hY in floatArrayOf(0.55f, 1.25f, 1.95f)) {
            b.addCylinder(MatId.ROOF_SLATE, px, py0 + hY, pz, 0.97f - hY * 0.04f, 0.97f - hY * 0.04f, 0.12f, 12, 0.24f, 0.25f, 0.28f, CustomWorldMat.SMELTER_IRON, capTop = false)
        }
        // Wet clay filling the top hopper + vertical iron mixing spindle + bevel gear crown
        b.addCylinder(MatId.DIRT_ROAD, px, py0 + 2.30f, pz, 0.78f, 0.72f, 0.18f, 10, 0.52f, 0.38f, 0.28f, CustomWorldMat.PIG_MUD_GROUND)
        b.addCylinder(MatId.ROOF_SLATE, px, py0 + 2.38f, pz, 0.12f, 0.12f, 1.65f, 8, 0.26f, 0.28f, 0.32f, CustomWorldMat.SMELTER_IRON)
        b.addCylinder(MatId.ROOF_SLATE, px, py0 + 3.45f, pz, 0.68f, 0.68f, 0.20f, 12, 0.32f, 0.34f, 0.38f, CustomWorldMat.SMELTER_IRON)
        // Overhead timber gallows frame + sweep lever beam + clay extrusion chute on +Z face
        for (fxOff in floatArrayOf(-1.28f, 1.28f)) {
            b.addBox(MatId.TIMBER_DARK, px + fxOff - 0.12f, py0 + 0.20f, pz - 0.12f, px + fxOff + 0.12f, py0 + 3.85f, pz + 0.12f, 0.72f, 0.58f, 0.46f, 0.6f)
        }
        b.addBox(MatId.TIMBER_DARK, px - 1.45f, py0 + 3.72f, pz - 0.14f, px + 1.45f, py0 + 3.96f, pz + 0.14f, 0.74f, 0.60f, 0.48f, 0.6f)
        b.addBox(MatId.TIMBER_BARN, px - 0.42f, py0 + 0.48f, pz + 0.75f, px + 0.42f, py0 + 0.88f, pz + 1.62f, 0.82f, 0.70f, 0.56f, 0.7f)
        b.addBox(MatId.DIRT_ROAD, px - 0.30f, py0 + 0.58f, pz + 0.85f, px + 0.30f, py0 + 0.92f, pz + 1.72f, 0.56f, 0.42f, 0.30f, 0.8f, CustomWorldMat.PIG_MUD_GROUND)

        // --- C. SUNKEN WET CLAY EXCAVATION PIT, BUNKERS & WATER TEMPERING BASIN (SW Quarter) ---
        // Glistening wet raw clay working apron (x = -18.2..-9.6, z = 4.2..13.8)
        b.addTerrainPatch(
            MatId.DIRT_ROAD, -18.2f, 4.4f, -9.8f, 13.6f,
            lift = 0.056f, nx = 6, nz = 6, uvScale = 0.30f,
            r = 0.68f, g = 0.54f, b = 0.42f,
            custom = CustomWorldMat.PIG_MUD_GROUND
        )
        // Raw Wet Clay Bunker & Fine Tempering Sand Bunker
        b.addRawMaterialBunker(-15.6f, 6.4f, 2.2f, 1.7f, 1.25f, CustomWorldMat.PIG_MUD_GROUND, 0.58f, 0.44f, 0.32f)
        b.addRawMaterialBunker(-11.2f, 6.4f, 1.7f, 1.5f, 1.10f, CustomWorldMat.STABLE_SAND, 0.94f, 0.86f, 0.68f)

        // Stone-Rimmed Clay Tempering Water Basin with Live Shimmering Reflective Water!
        val wx0 = -17.4f; val wx1 = -11.4f
        val wz0 = 9.8f; val wz1 = 13.0f
        val wy0 = b.gy(-14.4f, 11.4f)
        b.addShadowBlob(-14.4f, 11.4f, 3.6f, 2.1f, 0.34f, 10)
        // Dressed stone rim walls around the tempering trough
        b.addBox(MatId.STONE_LIGHT, wx0, wy0 - 0.08f, wz0, wx1, wy0 + 0.68f, wz0 + 0.34f, 0.86f, 0.83f, 0.78f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
        b.addBox(MatId.STONE_LIGHT, wx0, wy0 - 0.08f, wz1 - 0.34f, wx1, wy0 + 0.68f, wz1, 0.86f, 0.83f, 0.78f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
        b.addBox(MatId.STONE_LIGHT, wx0, wy0 - 0.08f, wz0, wx0 + 0.34f, wy0 + 0.68f, wz1, 0.86f, 0.83f, 0.78f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
        b.addBox(MatId.STONE_LIGHT, wx1 - 0.34f, wy0 - 0.08f, wz0, wx1, wy0 + 0.68f, wz1, 0.86f, 0.83f, 0.78f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
        // Dark clay-lined trough bottom + real live animated water plane!
        b.addBox(MatId.DIRT_ROAD, wx0 + 0.30f, wy0 + 0.04f, wz0 + 0.30f, wx1 - 0.30f, wy0 + 0.16f, wz1 - 0.30f, 0.38f, 0.30f, 0.24f, 0.6f, CustomWorldMat.PIG_MUD_GROUND)
        b.addWaterRect(wx0 + 0.32f, wz0 + 0.32f, wx1 - 0.32f, wz1 - 0.32f, wy0 + 0.52f, flowDir = 0.20f)
        // Cast-iron hand water pump & wooden soaking bucket on the East rim
        b.addCylinder(MatId.ROOF_SLATE, wx1 + 0.28f, wy0, 11.4f, 0.15f, 0.12f, 1.32f, 8, 0.24f, 0.26f, 0.30f, CustomWorldMat.SMELTER_IRON)
        b.addBeam(MatId.ROOF_SLATE, wx1 + 0.24f, wy0 + 1.05f, 11.4f, wx1 - 0.28f, wy0 + 0.92f, 11.4f, 0.045f, 0.26f, 0.28f, 0.32f, CustomWorldMat.SMELTER_IRON)
        b.addBeam(MatId.TIMBER_DARK, wx1 + 0.36f, wy0 + 1.18f, 11.4f, wx1 + 0.88f, wy0 + 0.86f, 11.4f, 0.036f, 0.78f, 0.64f, 0.50f)
    }

    // =========================================================================
    // 4. KILN TRAMWAY RAIL, HACK DRYING SHEDS, BRICK PALLETS & DRAY WAGON
    // =========================================================================
    private fun buildDryingYardRailAndDispatch(b: BrickFactoryMeshBuilder) {
        // --- A. NARROW-GAUGE STEEL KILN TRAMWAY (lz = -1.0, x = -10.8..14.8) ---
        val railZ = -1.0f
        val rx0 = -10.8f; val rx1 = 14.8f
        val sleepers = 32
        for (i in 0..sleepers) {
            val sx = rx0 + (rx1 - rx0) * i / sleepers
            val sy = b.gy(sx, railZ) + 0.06f
            b.addBox(MatId.TIMBER_DARK, sx - 0.08f, sy, railZ - 0.78f, sx + 0.08f, sy + 0.09f, railZ + 0.78f, 0.66f, 0.54f, 0.42f, 0.7f)
        }
        // Twin steel rails (segmented to follow terrain smoothly!)
        val railSegs = 12
        for (i in 0 until railSegs) {
            val xa = rx0 + (rx1 - rx0) * i / railSegs
            val xb = rx0 + (rx1 - rx0) * (i + 1) / railSegs
            val ya = b.gy(xa, railZ) + 0.16f
            val yb = b.gy(xb, railZ) + 0.16f
            for (rzOff in floatArrayOf(-0.54f, 0.54f)) {
                b.addBeam(MatId.ROOF_SLATE, xa, ya, railZ + rzOff, xb, yb, railZ + rzOff, 0.042f, 0.40f, 0.44f, 0.48f, CustomWorldMat.SMELTER_IRON)
            }
        }
        // 2 Loaded Kiln Tramway Flatcars (raw green bricks heading in, bright red fired bricks rolling out!)
        b.addKilnRailcar(-3.4f, railZ, fired = false)
        b.addKilnRailcar(8.4f, railZ, fired = true)

        // --- B. TWO OPEN-AIR TERRACOTTA-ROOFED GREEN-BRICK HACK DRYING SHEDS ---
        b.addBrickDryingShed(cx = 0.6f, cz = 5.4f, lengthX = 8.2f, widthZ = 3.2f)
        b.addBrickDryingShed(cx = 11.4f, cz = 5.4f, lengthX = 8.2f, widthZ = 3.2f)

        // --- C. ANTHRACITE KILN COAL FUEL BUNKER (beside Smokestack & East Kiln Arch) ---
        b.addRawMaterialBunker(17.0f, -3.4f, 1.8f, 1.8f, 1.25f, CustomWorldMat.SMELTER_IRON, 0.18f, 0.18f, 0.21f)

        // --- D. FINISHED FIRED BRICK PALLETS (RED TERRACOTTA, DARK CLINKER & BUFF) ---
        // South Dispatch Stacking Row
        b.addBrickStack(-5.2f, 11.6f, 1.85f, 1.35f, courses = 6, rawClay = false)
        b.addBrickStack(-2.2f, 11.6f, 1.85f, 1.35f, courses = 5, rawClay = false)
        b.addBrickStack(0.8f, 11.6f, 1.85f, 1.35f, courses = 6, clinker = true)
        b.addBrickStack(3.8f, 11.6f, 1.85f, 1.35f, courses = 5, rawClay = false)
        // East Finishing & Grading Row
        b.addBrickStack(10.2f, 11.6f, 1.90f, 1.35f, courses = 6, rawClay = false)
        b.addBrickStack(13.4f, 11.6f, 1.90f, 1.35f, courses = 5, clinker = true)
        b.addBrickStack(16.8f, 1.8f, 1.75f, 1.35f, courses = 5, rawClay = true)

        // 2 Loaded Victorian Brick-Crowding Wheelbarrows
        b.addBrickWheelbarrow(-7.4f, -3.4f, yawRad = 0.45f, rawClay = true)
        b.addBrickWheelbarrow(6.8f, 11.4f, yawRad = -0.60f, rawClay = false)

        // Heavy 4-Wheeled Brick Dray Wagon loaded with banded red bricks ready at West Dispatch Gate!
        b.addHeavyBrickCart(-12.6f, 0.8f)
    }

    // =========================================================================
    // 5. REAL-TIME CHIMNEY & KILN VENT SMOKE ORIGINS
    // =========================================================================
    fun buildBrickFactorySmokeOrigins(): List<SmokeOrigin> {
        val ox = WorldGeography.BRICK_FACTORY_X
        val oz = WorldGeography.BRICK_FACTORY_Z
        val ls = WorldGeography.OUTER_LANDMARK_SCALE
        fun p(lx: Float, lz: Float, hLocal: Float): SmokeOrigin {
            val wx = ox + lx * ls
            val wz = oz + lz * ls
            val y = renderedTerrainY(wx, wz)
            return SmokeOrigin(wx, y + hLocal * ls, wz)
        }
        return listOf(
            p(16.4f, -10.8f, 15.55f), // Towering Tapered Brick Smokestack Crown
            p(5.0f, -9.0f, 9.75f)     // Hoffmann Kiln Roof Heat-Vent Clerestory
        )
    }

    // =========================================================================
    // 6. ANIMATED BRICK FACTORY WORKER UNIT MESH & 8 ACTORS
    // =========================================================================
    private class WorkerPartBuf {
        var verts = FloatArray(8192)
        var size = 0

        private fun lin(c: Float): Float = (c.coerceIn(0f, 1f)).let { it * it }

        private fun ensure(addFloats: Int) {
            if (size + addFloats > verts.size) {
                var next = verts.size * 2
                while (next < size + addFloats) next *= 2
                verts = verts.copyOf(next)
            }
        }

        fun tri(
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            x2: Float, y2: Float, z2: Float,
            bone: Int, r: Float, g: Float, b: Float
        ) {
            val ux = x1 - x0; val uy = y1 - y0; val uz = z1 - z0
            val vx = x2 - x0; val vy = y2 - y0; val vz = z2 - z0
            var nx = uy * vz - uz * vy
            var ny = uz * vx - ux * vz
            var nz = ux * vy - uy * vx
            val len = sqrt(nx * nx + ny * ny + nz * nz)
            if (len < 1e-6f) return
            nx /= len; ny /= len; nz /= len
            val lr = lin(r); val lg = lin(g); val lb = lin(b)
            val bf = bone.toFloat()
            ensure(33)
            var o = size
            verts[o] = x0; verts[o + 1] = y0; verts[o + 2] = z0; verts[o + 3] = nx; verts[o + 4] = ny; verts[o + 5] = nz; verts[o + 6] = bf; verts[o + 7] = 0f; verts[o + 8] = lr; verts[o + 9] = lg; verts[o + 10] = lb; o += 11
            verts[o] = x1; verts[o + 1] = y1; verts[o + 2] = z1; verts[o + 3] = nx; verts[o + 4] = ny; verts[o + 5] = nz; verts[o + 6] = bf; verts[o + 7] = 0f; verts[o + 8] = lr; verts[o + 9] = lg; verts[o + 10] = lb; o += 11
            verts[o] = x2; verts[o + 1] = y2; verts[o + 2] = z2; verts[o + 3] = nx; verts[o + 4] = ny; verts[o + 5] = nz; verts[o + 6] = bf; verts[o + 7] = 0f; verts[o + 8] = lr; verts[o + 9] = lg; verts[o + 10] = lb
            size = o + 11
        }

        fun quad(
            x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float,
            x2: Float, y2: Float, z2: Float, x3: Float, y3: Float, z3: Float,
            bone: Int, r: Float, g: Float, b: Float
        ) {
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

    fun buildBrickFactoryWorkerUnitMesh(): BrickFactoryWorkerUnitMesh {
        val body = WorkerPartBuf()
        val coat = WorkerPartBuf()
        val prop = WorkerPartBuf()

        val skinR = 0.88f; val skinG = 0.70f; val skinB = 0.56f
        val bootR = 0.28f; val bootG = 0.20f; val bootB = 0.15f
        val trouserR = 0.34f; val trouserG = 0.30f; val trouserB = 0.27f
        val apronR = 0.72f; val apronG = 0.56f; val apronB = 0.42f // Clay-dusted canvas work apron
        val capR = 0.36f; val capG = 0.26f; val capB = 0.20f

        // Bone 0: Clay-dusted Work Boots & Heavy Corduroy Trousers
        for (side in floatArrayOf(1f, -1f)) {
            val lx = side * 0.106f
            body.sphere(lx, 0.048f, 0.045f, 0.060f, 0.048f, 0.116f, 4, 7, 0, bootR, bootG, bootB)
            body.loft(arrayOf(floatArrayOf(lx, 0.05f, 0f, 0.058f, 0.062f), floatArrayOf(lx, 0.36f, -0.004f, 0.068f, 0.072f)), 8, 0, bootR * 1.06f, bootG * 1.06f, bootB * 1.06f)
            body.loft(arrayOf(floatArrayOf(lx, 0.35f, -0.004f, 0.074f, 0.078f), floatArrayOf(lx, 0.58f, 0.006f, 0.080f, 0.084f), floatArrayOf(lx * 0.85f, 0.90f, 0f, 0.096f, 0.098f)), 9, 0, trouserR, trouserG, trouserB)
        }

        // Bone 1: Tinted Work Shirt (coat), Canvas Brickmaker's Apron, Head & Cloth Flat Cap
        coat.loft(
            arrayOf(
                floatArrayOf(0f, 0.78f, 0f, 0.192f, 0.138f),
                floatArrayOf(0f, 1.04f, 0.005f, 0.186f, 0.136f),
                floatArrayOf(0f, 1.26f, 0.012f, 0.220f, 0.150f),
                floatArrayOf(0f, 1.41f, 0.008f, 0.232f, 0.140f),
                floatArrayOf(0f, 1.46f, 0.002f, 0.146f, 0.110f)
            ),
            12, 1, 0.94f, 0.94f, 0.94f
        )
        body.loft(arrayOf(floatArrayOf(0f, 0.58f, 0.108f, 0.162f, 0.044f), floatArrayOf(0f, 0.92f, 0.118f, 0.150f, 0.040f), floatArrayOf(0f, 1.26f, 0.124f, 0.124f, 0.034f)), 8, 1, apronR, apronG, apronB)
        body.loft(arrayOf(floatArrayOf(0f, 0.84f, 0f, 0.204f, 0.154f), floatArrayOf(0f, 0.92f, 0f, 0.204f, 0.154f)), 10, 1, 0.24f, 0.16f, 0.11f)
        body.loft(arrayOf(floatArrayOf(0f, 1.45f, 0.006f, 0.058f, 0.060f), floatArrayOf(0f, 1.53f, 0.008f, 0.055f, 0.057f)), 8, 1, skinR * 0.95f, skinG * 0.94f, skinB * 0.93f)
        body.sphere(0f, 1.62f, 0.010f, 0.098f, 0.114f, 0.106f, 6, 10, 1, skinR, skinG, skinB)
        // Victorian cloth flat cap + brim
        body.loft(arrayOf(floatArrayOf(0f, 1.68f, 0.010f, 0.124f, 0.132f), floatArrayOf(0f, 1.75f, 0.004f, 0.114f, 0.120f), floatArrayOf(0f, 1.79f, 0f, 0.014f, 0.014f)), 10, 1, capR, capG, capB)
        body.box(-0.085f, 1.67f, 0.095f, 0.085f, 1.70f, 0.175f, 1, capR * 0.85f, capG * 0.85f, capB * 0.85f)

        // Bone 2 (Left Arm) & Bone 3 (Right Arm carrying 2 fresh red terracotta bricks in iron brick-tongs!)
        for (idx in 0 until 2) {
            val isLeft = (idx == 0)
            val bone = if (isLeft) 2 else 3
            val ax = if (isLeft) 0.228f else -0.228f
            coat.sphere(ax, 1.37f, 0.004f, 0.070f, 0.070f, 0.070f, 4, 7, bone, 0.94f, 0.94f, 0.94f)
            coat.loft(arrayOf(floatArrayOf(ax, 1.36f, 0.004f, 0.062f, 0.064f), floatArrayOf(ax * 1.05f, 1.18f, 0.016f, 0.056f, 0.058f)), 8, bone, 0.92f, 0.92f, 0.92f)
            body.loft(arrayOf(floatArrayOf(ax * 1.05f, 1.18f, 0.016f, 0.050f, 0.052f), floatArrayOf(ax * 1.09f, 0.96f, 0.042f, 0.046f, 0.048f)), 7, bone, skinR, skinG, skinB)
            body.sphere(ax * 1.10f, 0.90f, 0.054f, 0.042f, 0.058f, 0.048f, 4, 6, bone, skinR * 0.92f, skinG * 0.92f, skinB * 0.92f)
        }
        // Pair of bright fired red terracotta bricks + forged mason's trowel held in right hand (Bone 3)
        prop.box(-0.34f, 0.78f, 0.04f, -0.17f, 0.90f, 0.34f, 3, 0.86f, 0.36f, 0.22f)
        prop.box(-0.34f, 0.91f, 0.04f, -0.17f, 1.02f, 0.34f, 3, 0.80f, 0.32f, 0.20f)

        return BrickFactoryWorkerUnitMesh(body.toArray(), coat.toArray(), prop.toArray())
    }

    fun buildBrickFactoryWorkerActors(): List<BrickFactoryWorkerActor> {
        fun yawTo(x0: Float, z0: Float, x1: Float, z1: Float) = atan2(x1 - x0, z1 - z0)
        return listOf(
            // 3 Kiln Stokers tending the 3 blazing Hoffmann Ring Kiln firing arches
            BrickFactoryWorkerActor(BrickFactoryWorkerRole.KILN_STOKER, -0.6f, -2.55f, yawTo(-0.6f, -2.55f, -0.6f, -4.4f), 0.3f, 0, 0.84f, 0.42f, 0.26f),
            BrickFactoryWorkerActor(BrickFactoryWorkerRole.KILN_STOKER, 5.0f, -2.55f, yawTo(5.0f, -2.55f, 5.0f, -4.4f), 1.9f, 0, 0.88f, 0.74f, 0.56f),
            BrickFactoryWorkerActor(BrickFactoryWorkerRole.KILN_STOKER, 10.6f, -2.55f, yawTo(10.6f, -2.55f, 10.6f, -4.4f), 3.7f, 0, 0.48f, 0.56f, 0.66f),
            // 2 Brick Molders working the Molding Porch Bench & Vertical Clay Pug-Mill
            BrickFactoryWorkerActor(BrickFactoryWorkerRole.BRICK_MOLDER, -13.5f, -4.2f, yawTo(-13.5f, -4.2f, -13.5f, -5.6f), 0.8f, 0, 0.90f, 0.84f, 0.74f),
            BrickFactoryWorkerActor(BrickFactoryWorkerRole.BRICK_MOLDER, -7.2f, -5.8f, yawTo(-7.2f, -5.8f, -7.3f, -8.4f), 2.5f, 0, 0.68f, 0.52f, 0.38f),
            // 3 Brick Haulers patrolling Loop 0 (Kiln <-> Drying Sheds) & Loop 1 (Drying Sheds <-> Dispatch Wagon)
            BrickFactoryWorkerActor(BrickFactoryWorkerRole.BRICK_HAULER, -6.2f, 1.8f, 0.5f, 0.0f, 0, 0.78f, 0.48f, 0.30f),
            BrickFactoryWorkerActor(BrickFactoryWorkerRole.BRICK_HAULER, 6.0f, 1.8f, 1.4f, 2.2f, 0, 0.42f, 0.52f, 0.60f),
            BrickFactoryWorkerActor(BrickFactoryWorkerRole.BRICK_HAULER, -6.5f, 8.8f, 0.9f, 1.1f, 1, 0.84f, 0.70f, 0.44f)
        )
    }
}
