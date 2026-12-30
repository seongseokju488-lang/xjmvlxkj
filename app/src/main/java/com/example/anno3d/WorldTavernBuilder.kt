package com.example.anno3d

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Photorealistic, Ultra-Detailed 19th-Century Old World Anno 1800 Grand Tavern & Beer Garden
 * ("아노 주점") sited on the sunlit Northern Royal Civic Boulevard inside the Aurelia Citadel Wall
 * (`TAVERN_X = 52, TAVERN_Z = -172`), linking the North Royal Avenue, Cannon Foundry, Garment
 * Workshop, Grand Town Hall, and North Suburb.
 *
 * Distinct Storybook Half-Timbered Coaching Inn & Beer Garden Architecture:
 *  - 3-Story Jettied Half-Timbered Main Tavern Hall with rusticated ashlar cellar plinth,
 *    overhanging dark-oak corbelled upper stories, flower-boxed golden glowing mullioned windows,
 *    steep terracotta cross-gable roof with attic dormers, and twin brick hearth chimneys
 *  - Corner Chamfered Octagonal Bay Turret crowned with a ribbed verdigris-copper onion cupola
 *    and a projecting wrought-iron bracket holding a sculpted 3D Golden Foaming Tankard inn sign
 *  - East Cellar & Open-Air Beer-Dispensing Bar Counter lined with stacked iron-hooped oak
 *    ale barrels, brass taps, and rows of foaming mugs
 *  - Sunlit Vine-Draped Timber Beer-Garden Pergola shading 4 long Bavarian oak tables & benches
 *    loaded with golden tankards and wine pitchers, glowing festoon lanterns, an outdoor stone
 *    Roasting-Spit Firepit (live 3D flames + sparks via SmelterFireRenderer!), stone horse-trough
 *    water basin (`addWaterRect`), ale-barrel delivery dray wagon, and 10 animated Innkeepers,
 *    Serving Maids & Merry Patrons.
 */
data class WorldTavernData(
    val matChunks: List<WorldMatChunk>,
    val shadowVerts: FloatArray,
    val waterVerts: FloatArray
)

enum class TavernActorRole {
    INNKEEPER_SERVER,
    BEER_GARDEN_PATRON,
    COURTYARD_STROLLER
}

data class TavernActor(
    val role: TavernActorRole,
    val homeLx: Float,
    val homeLz: Float,
    val faceYaw: Float,
    val phaseOffset: Float,
    val loopIndex: Int,
    val coatR: Float,
    val coatG: Float,
    val coatB: Float
)

data class TavernUnitMesh(
    val bodyVerts: FloatArray,
    val coatVerts: FloatArray,
    val propVerts: FloatArray
)

object WorldTavernBuilder {

    private const val TWO_PI = (PI * 2.0).toFloat()

    // Exact 1:1 local coordinates shared with SmelterFireRenderer & chimney smoke!
    const val FIREPIT_X = 4.2f
    const val FIREPIT_Z = 6.6f
    const val CHIMNEY_W_X = -10.2f
    const val CHIMNEY_W_Z = -8.6f
    const val CHIMNEY_E_X = 1.6f
    const val CHIMNEY_E_Z = -9.4f

    fun renderedTerrainY(wx: Float, wz: Float): Float =
        WorldMilitaryBarracksBuilder.renderedTerrainY(wx, wz)

    fun buildTavern(): WorldTavernData {
        val b = BrickFactoryMeshBuilder(WorldGeography.TAVERN_X, WorldGeography.TAVERN_Z)
        buildCourtyardAndGardenWalls(b)
        buildHalfTimberedTavernHallAndTurret(b)
        buildCellarAnnexBarAndBarrelDeck(b)
        buildBeerGardenPergolaFirepitAndWagon(b)
        val (chunks, shadows, water) = b.buildRaw()
        return WorldTavernData(chunks, shadows, water)
    }

    // =========================================================================
    // 1. COBBLESTONE BEER-GARDEN COURTYARD, FLOWER-BOX WALLS & TIMBER GATES
    // =========================================================================
    private fun buildCourtyardAndGardenWalls(b: BrickFactoryMeshBuilder) {
        // Warm European cobblestone tavern courtyard
        b.addTerrainPatch(
            MatId.STONE_LIGHT, -18.2f, -14.2f, 18.2f, 14.2f,
            lift = 0.044f, nx = 9, nz = 7, uvScale = 0.26f,
            r = 0.90f, g = 0.86f, b = 0.78f,
            custom = CustomWorldMat.MARKET_COBBLESTONE
        )
        // Lush lawn borders framing the West Pergola & East Trough corners
        b.addTerrainPatch(
            MatId.PASTURE_GROUND, -17.6f, 2.0f, -13.8f, 13.4f,
            lift = 0.050f, nx = 3, nz = 4, uvScale = 0.28f,
            r = 0.56f, g = 0.76f, b = 0.42f
        )
        b.addTerrainPatch(
            MatId.PASTURE_GROUND, 13.6f, 2.0f, 17.6f, 13.4f,
            lift = 0.050f, nx = 3, nz = 4, uvScale = 0.28f,
            r = 0.56f, g = 0.76f, b = 0.42f
        )

        // Low dressed-stone garden wall topped with timber coping & blooming crimson flower beds
        fun lowWallX(x0: Float, x1: Float, z: Float) {
            val segs = maxOf(1, ((x1 - x0) / 4.2f).toInt())
            val dx = (x1 - x0) / segs
            for (i in 0 until segs) {
                val xa = x0 + i * dx; val xb = xa + dx
                val ym = b.gy((xa + xb) * 0.5f, z)
                b.addBox(MatId.STONE_LIGHT, xa, ym - 0.14f, z - 0.34f, xb, ym + 1.05f, z + 0.34f, 0.88f, 0.84f, 0.76f, 0.48f, CustomWorldMat.FORTRESS_ASHLAR)
                b.addBox(MatId.WALL_CREAM, xa - 0.02f, ym + 1.04f, z - 0.40f, xb + 0.02f, ym + 1.18f, z + 0.40f, 0.94f, 0.90f, 0.82f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
                // Decorative wooden wall-top flower planter every other segment
                if (i % 2 == 0) {
                    val mx = (xa + xb) * 0.5f
                    b.addBox(MatId.TIMBER_BARN, mx - 0.75f, ym + 1.18f, z - 0.24f, mx + 0.75f, ym + 1.44f, z + 0.24f, 0.76f, 0.56f, 0.38f)
                    b.addSphere(MatId.PASTURE_GROUND, mx - 0.35f, ym + 1.54f, z, 0.36f, 0.22f, 0.28f, stacks = 3, slices = 6, r = 0.24f, g = 0.54f, b = 0.22f)
                    b.addSphere(MatId.PASTURE_GROUND, mx + 0.35f, ym + 1.54f, z, 0.36f, 0.22f, 0.28f, stacks = 3, slices = 6, r = 0.24f, g = 0.54f, b = 0.22f)
                    b.addSphere(MatId.WALL_CREAM, mx, ym + 1.62f, z, 0.30f, 0.18f, 0.22f, stacks = 3, slices = 6, r = 0.88f, g = 0.20f, b = 0.22f)
                }
            }
        }

        fun lowWallZ(x: Float, z0: Float, z1: Float) {
            val segs = maxOf(1, ((z1 - z0) / 4.2f).toInt())
            val dz = (z1 - z0) / segs
            for (i in 0 until segs) {
                val za = z0 + i * dz; val zb = za + dz
                val ym = b.gy(x, (za + zb) * 0.5f)
                b.addBox(MatId.STONE_LIGHT, x - 0.34f, ym - 0.14f, za, x + 0.34f, ym + 1.05f, zb, 0.88f, 0.84f, 0.76f, 0.48f, CustomWorldMat.FORTRESS_ASHLAR)
                b.addBox(MatId.WALL_CREAM, x - 0.40f, ym + 1.04f, za - 0.02f, x + 0.40f, ym + 1.18f, zb + 0.02f, 0.94f, 0.90f, 0.82f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            }
        }

        // West & East perimeter walls
        lowWallZ(-18.4f, -14.4f, 14.4f)
        lowWallZ(18.4f, -14.4f, 14.4f)
        // North wall split for North Coaching Gate (x = -3.4..+3.4)
        lowWallX(-18.4f, -3.4f, -14.4f)
        lowWallX(3.4f, 18.4f, -14.4f)
        // South wall split for South Beer-Garden Gate (x = -3.4..+3.4)
        lowWallX(-18.4f, -3.4f, 14.4f)
        lowWallX(3.4f, 18.4f, 14.4f)

        // 4 Corner Stone Lantern Piers glowing with warm amber tavern lamps!
        val corners = arrayOf(
            floatArrayOf(-18.4f, -14.4f), floatArrayOf(18.4f, -14.4f),
            floatArrayOf(-18.4f, 14.4f), floatArrayOf(18.4f, 14.4f)
        )
        for (c in corners) {
            val cy = b.gy(c[0], c[1])
            b.addBox(MatId.STONE_LIGHT, c[0] - 0.56f, cy - 0.14f, c[1] - 0.56f, c[0] + 0.56f, cy + 1.85f, c[1] + 0.56f, 0.88f, 0.84f, 0.78f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
            b.addBox(MatId.ROOF_SLATE, c[0] - 0.24f, cy + 1.85f, c[1] - 0.24f, c[0] + 0.24f, cy + 2.48f, c[1] + 0.24f, 0.22f, 0.22f, 0.24f)
            b.addBox(MatId.WALL_CREAM, c[0] - 0.18f, cy + 1.96f, c[1] - 0.18f, c[0] + 0.18f, cy + 2.38f, c[1] + 0.18f, 1.0f, 0.84f, 0.42f, 1.0f, CustomWorldMat.SMELTER_MOLTEN)
            b.addCylinder(MatId.ROOF_COPPER, c[0], cy + 2.46f, c[1], 0.36f, 0.03f, 0.38f, segs = 6, r = 0.42f, g = 0.70f, b = 0.62f)
        }

        // Helper for cozy timber-arch & terracotta-hooded Tavern Gates (North & South)
        fun tavernGate(zPos: Float, bannerSignZ: Float) {
            val gyG = b.gy(0f, zPos)
            for (sx in floatArrayOf(-3.4f, 3.4f)) {
                b.addBox(MatId.STONE_LIGHT, sx - 0.62f, gyG - 0.16f, zPos - 0.62f, sx + 0.62f, gyG + 1.75f, zPos + 0.62f, 0.88f, 0.84f, 0.76f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
                b.addBox(MatId.TIMBER_DARK, sx - 0.32f, gyG + 1.72f, zPos - 0.32f, sx + 0.32f, gyG + 4.35f, zPos + 0.32f, 0.54f, 0.38f, 0.26f)
                b.addBeam(MatId.TIMBER_DARK, sx, gyG + 3.15f, zPos, sx * 0.52f, gyG + 4.18f, zPos, 0.14f, 0.52f, 0.38f, 0.26f)
            }
            b.addBox(MatId.TIMBER_DARK, -3.95f, gyG + 4.12f, zPos - 0.46f, 3.95f, gyG + 4.55f, zPos + 0.46f, 0.54f, 0.38f, 0.26f)
            // Warm terracotta tiled gate roof + hanging amber inn lantern right in center!
            b.addPitchedRoof(
                MatId.ROOF_TERRACOTTA, -4.15f, 4.15f, zPos - 1.05f, zPos + 1.05f,
                yEave = gyG + 4.50f, yRidge = gyG + 5.75f,
                ridgeAlongX = true, overhang = 0.35f,
                r = 0.96f, g = 0.82f, b = 0.68f,
                custom = CustomWorldMat.VINEYARD_TERRACOTTA_TILE,
                includeGables = false
            )
            // Hanging center golden lantern + festive amber/crimson tavern garlands
            b.addBeam(MatId.ROOF_SLATE, 0f, gyG + 4.15f, zPos, 0f, gyG + 3.42f, zPos, 0.04f, 0.20f, 0.20f, 0.22f)
            b.addBox(MatId.WALL_CREAM, -0.24f, gyG + 2.98f, zPos - 0.24f, 0.24f, gyG + 3.44f, zPos + 0.24f, 1.0f, 0.86f, 0.44f, 1.0f, CustomWorldMat.SMELTER_MOLTEN)
            b.addQuad(
                MatId.WALL_CREAM,
                -3.65f, gyG + 2.85f, bannerSignZ, -3.65f, gyG + 4.05f, bannerSignZ,
                -4.35f, gyG + 3.85f, bannerSignZ, -4.25f, gyG + 3.05f, bannerSignZ,
                0f, 0f, 1f, 1f, 0.82f, 0.24f, 0.16f, doubleSided = true
            )
            b.addQuad(
                MatId.WALL_CREAM,
                3.65f, gyG + 2.85f, bannerSignZ, 3.65f, gyG + 4.05f, bannerSignZ,
                4.35f, gyG + 3.85f, bannerSignZ, 4.25f, gyG + 3.05f, bannerSignZ,
                0f, 0f, 1f, 1f, 0.86f, 0.64f, 0.16f, doubleSided = true
            )
        }
        tavernGate(-14.4f, -14.85f)
        tavernGate(14.4f, 14.85f)
    }

    // =========================================================================
    // 2. 3-STORY JETTIED HALF-TIMBERED GRAND TAVERN HALL & COPPER-DOME TURRET
    // =========================================================================
    private fun buildHalfTimberedTavernHallAndTurret(b: BrickFactoryMeshBuilder) {
        val x0 = -13.4f; val x1 = 5.4f
        val z0 = -11.4f; val z1 = -2.0f
        val cx = (x0 + x1) * 0.5f; val cz = (z0 + z1) * 0.5f
        val y0 = b.gy(cx, cz)

        b.addShadowBlob(cx + 0.5f, cz + 0.5f, 11.2f, 6.4f, 0.50f)

        // --- GROUND FLOOR: Warm Rusticated Stone Plinth & Tavern Taproom (y = y0..y0+3.55) ---
        val y1 = y0 + 3.55f
        b.addBox(MatId.STONE_LIGHT, x0, y0 - 0.18f, z0, x1, y1, z1, 0.88f, 0.82f, 0.72f, 0.44f, CustomWorldMat.FORTRESS_ASHLAR)

        // Wide Arched Grand Tavern Entrance on South Courtyard Facade (x = -5.8..-2.2, z = z1)
        b.addBox(MatId.TIMBER_DARK, -6.05f, y0, z1 - 0.06f, -1.95f, y0 + 2.95f, z1 + 0.22f, 0.48f, 0.34f, 0.22f)
        // Warm glowing tavern hearth light spilling from the open tavern doorway!
        b.addBox(MatId.WALL_CREAM, -5.55f, y0 + 0.06f, z1 + 0.06f, -2.45f, y0 + 2.68f, z1 + 0.24f, 1.0f, 0.76f, 0.34f, 1.0f, CustomWorldMat.SMELTER_MOLTEN)
        // Half-open heavy oak door leaves flanking the glowing entrance
        b.addBox(MatId.TIMBER_BARN, -6.15f, y0 + 0.04f, z1 + 0.16f, -5.35f, y0 + 2.68f, z1 + 0.88f, 0.62f, 0.44f, 0.28f)
        b.addBox(MatId.TIMBER_BARN, -2.65f, y0 + 0.04f, z1 + 0.16f, -1.85f, y0 + 2.68f, z1 + 0.88f, 0.62f, 0.44f, 0.28f)
        // Projecting Covered Timber Entrance Porch Canopy + Steps
        b.addBox(MatId.STONE_LIGHT, -6.4f, y0 - 0.08f, z1, -1.6f, y0 + 0.24f, z1 + 1.85f, 0.86f, 0.82f, 0.76f)
        for (px in floatArrayOf(-6.2f, -1.8f)) {
            b.addCylinder(MatId.TIMBER_DARK, px, y0 + 0.20f, z1 + 1.65f, 0.16f, 0.14f, 2.85f, segs = 7, r = 0.52f, g = 0.38f, b = 0.26f)
        }
        b.addPitchedRoof(
            MatId.ROOF_TERRACOTTA, -6.55f, -1.45f, z1 - 0.15f, z1 + 2.05f,
            yEave = y0 + 2.98f, yRidge = y0 + 4.10f,
            ridgeAlongX = false, overhang = 0.28f,
            r = 0.96f, g = 0.80f, b = 0.66f,
            custom = CustomWorldMat.VINEYARD_TERRACOTTA_TILE, includeGables = true
        )

        // Glowing Warm-Amber Multi-Pane Tavern Windows on Ground Floor (South & North)
        fun glowingWindow(wx: Float, wy0: Float, wz: Float, w: Float, h: Float, faceSouth: Boolean, hasFlowerBox: Boolean) {
            val zOff = if (faceSouth) 0.14f else -0.14f
            b.addBox(MatId.TIMBER_DARK, wx - w * 0.5f - 0.14f, wy0 - 0.12f, wz - 0.08f, wx + w * 0.5f + 0.14f, wy0 + h + 0.12f, wz + zOff, 0.48f, 0.34f, 0.22f)
            b.addBox(MatId.WALL_CREAM, wx - w * 0.5f, wy0, wz + (if (faceSouth) 0.02f else -0.16f), wx + w * 0.5f, wy0 + h, wz + (if (faceSouth) 0.16f else -0.02f), 1.0f, 0.84f, 0.42f, 1.0f, CustomWorldMat.SMELTER_MOLTEN)
            // Center dark-oak window cross muntins
            b.addBox(MatId.TIMBER_DARK, wx - 0.05f, wy0, wz - 0.02f, wx + 0.05f, wy0 + h, wz + (if (faceSouth) 0.18f else -0.18f), 0.42f, 0.30f, 0.20f)
            b.addBox(MatId.TIMBER_DARK, wx - w * 0.5f, wy0 + h * 0.5f - 0.04f, wz - 0.02f, wx + w * 0.5f, wy0 + h * 0.5f + 0.04f, wz + (if (faceSouth) 0.18f else -0.18f), 0.42f, 0.30f, 0.20f)
            if (hasFlowerBox) {
                val fz = wz + (if (faceSouth) 0.26f else -0.26f)
                b.addBox(MatId.TIMBER_BARN, wx - w * 0.55f, wy0 - 0.34f, fz - 0.16f, wx + w * 0.55f, wy0 - 0.06f, fz + 0.16f, 0.72f, 0.52f, 0.34f)
                b.addSphere(MatId.PASTURE_GROUND, wx - 0.35f, wy0 + 0.02f, fz, 0.32f, 0.18f, 0.20f, stacks = 3, slices = 5, r = 0.24f, g = 0.54f, b = 0.22f)
                b.addSphere(MatId.WALL_CREAM, wx + 0.25f, wy0 + 0.06f, fz, 0.28f, 0.16f, 0.18f, stacks = 3, slices = 5, r = 0.90f, g = 0.20f, b = 0.22f)
            }
        }
        for (wx in floatArrayOf(-11.2f, -8.4f, 0.4f, 3.0f)) {
            glowingWindow(wx, y0 + 1.15f, z1, 1.55f, 1.48f, faceSouth = true, hasFlowerBox = true)
            glowingWindow(wx, y0 + 1.15f, z0, 1.55f, 1.48f, faceSouth = false, hasFlowerBox = false)
        }

        // --- JETTIED 2ND STORY: Overhanging Half-Timbered Guest & Banquet Hall (y1..y2) ---
        val jx0 = x0 - 0.52f; val jx1 = x1 + 0.52f
        val jz0 = z0 - 0.52f; val jz1 = z1 + 0.52f
        val y2 = y1 + 3.45f

        // Heavy carved diagonal oak jetty corbel brackets under overhang!
        for (kx in floatArrayOf(-12.6f, -9.8f, -6.8f, -1.2f, 1.8f, 4.6f)) {
            b.addBeam(MatId.TIMBER_DARK, kx, y1 - 0.72f, z1, kx, y1 + 0.06f, jz1, 0.13f, 0.48f, 0.34f, 0.22f)
            b.addBeam(MatId.TIMBER_DARK, kx, y1 - 0.72f, z0, kx, y1 + 0.06f, jz0, 0.13f, 0.48f, 0.34f, 0.22f)
        }
        // Main 2nd-story warm cream plaster body
        b.addBox(MatId.WALL_CREAM, jx0, y1, jz0, jx1, y2, jz1, 0.96f, 0.91f, 0.80f, 0.40f, skipBottom = false)
        // Exposed dark-oak horizontal bressummer & eaves beams + vertical & diagonal Fachwerk timbers!
        b.addBox(MatId.TIMBER_DARK, jx0 - 0.08f, y1 - 0.08f, jz0 - 0.08f, jx1 + 0.08f, y1 + 0.24f, jz1 + 0.08f, 0.48f, 0.34f, 0.22f)
        b.addBox(MatId.TIMBER_DARK, jx0 - 0.08f, y2 - 0.24f, jz0 - 0.08f, jx1 + 0.08f, y2 + 0.06f, jz1 + 0.08f, 0.48f, 0.34f, 0.22f)
        val postsX = floatArrayOf(jx0, -10.4f, -7.2f, -4.0f, -0.8f, 2.4f, jx1)
        for (px in postsX) {
            b.addBox(MatId.TIMBER_DARK, px - 0.14f, y1, jz1 - 0.06f, px + 0.14f, y2, jz1 + 0.12f, 0.48f, 0.34f, 0.22f)
            b.addBox(MatId.TIMBER_DARK, px - 0.14f, y1, jz0 - 0.12f, px + 0.14f, y2, jz0 + 0.06f, 0.48f, 0.34f, 0.22f)
        }
        // Classic Bavarian X-cross timber braces in outer bays
        b.addBeam(MatId.TIMBER_DARK, jx0 + 0.12f, y1 + 0.20f, jz1 + 0.06f, -10.5f, y2 - 0.20f, jz1 + 0.06f, 0.09f, 0.46f, 0.32f, 0.20f)
        b.addBeam(MatId.TIMBER_DARK, -10.5f, y1 + 0.20f, jz1 + 0.06f, jx0 + 0.12f, y2 - 0.20f, jz1 + 0.06f, 0.09f, 0.46f, 0.32f, 0.20f)
        b.addBeam(MatId.TIMBER_DARK, 2.5f, y1 + 0.20f, jz1 + 0.06f, jx1 - 0.12f, y2 - 0.20f, jz1 + 0.06f, 0.09f, 0.46f, 0.32f, 0.20f)
        b.addBeam(MatId.TIMBER_DARK, jx1 - 0.12f, y1 + 0.20f, jz1 + 0.06f, 2.5f, y2 - 0.20f, jz1 + 0.06f, 0.09f, 0.46f, 0.32f, 0.20f)

        // Glowing 2nd-story mullioned guestroom windows with flower boxes!
        for (wx in floatArrayOf(-8.8f, -5.6f, -2.4f, 0.8f)) {
            glowingWindow(wx, y1 + 1.05f, jz1, 1.48f, 1.45f, faceSouth = true, hasFlowerBox = true)
            glowingWindow(wx, y1 + 1.05f, jz0, 1.48f, 1.45f, faceSouth = false, hasFlowerBox = false)
        }

        // --- STEEP TERRACOTTA ROOF + PROJECTING CENTRAL CROSS-GABLE + ATTIC DORMERS ---
        val ridgeY = y2 + 4.85f
        b.addPitchedRoof(
            MatId.ROOF_TERRACOTTA, jx0, jx1, jz0, jz1,
            yEave = y2 - 0.08f, yRidge = ridgeY,
            ridgeAlongX = true, overhang = 0.68f,
            r = 0.96f, g = 0.82f, b = 0.68f,
            custom = CustomWorldMat.VINEYARD_TERRACOTTA_TILE,
            gableMat = CustomWorldMat.NONE, includeGables = true
        )
        // Dramatic Front Cross-Gable Wing rising right above the Tavern Entrance (x = -7.4..-0.6)!
        b.addBox(MatId.WALL_CREAM, -7.25f, y2 - 0.05f, jz1 - 2.6f, -0.75f, y2 + 2.35f, jz1 + 0.32f, 0.96f, 0.91f, 0.80f)
        b.addBox(MatId.TIMBER_DARK, -7.32f, y2 - 0.05f, jz1 + 0.22f, -7.08f, y2 + 2.35f, jz1 + 0.38f, 0.48f, 0.34f, 0.22f)
        b.addBox(MatId.TIMBER_DARK, -0.92f, y2 - 0.05f, jz1 + 0.22f, -0.68f, y2 + 2.35f, jz1 + 0.38f, 0.48f, 0.34f, 0.22f)
        b.addBox(MatId.TIMBER_DARK, -7.32f, y2 + 2.25f, jz1 + 0.22f, -0.68f, y2 + 2.45f, jz1 + 0.38f, 0.48f, 0.34f, 0.22f)
        glowingWindow(-4.0f, y2 + 0.55f, jz1 + 0.32f, 1.85f, 1.45f, faceSouth = true, hasFlowerBox = true)
        b.addPitchedRoof(
            MatId.ROOF_TERRACOTTA, -7.35f, -0.65f, jz1 - 4.2f, jz1 + 0.45f,
            yEave = y2 + 2.25f, yRidge = ridgeY + 0.35f,
            ridgeAlongX = false, overhang = 0.55f,
            r = 0.98f, g = 0.84f, b = 0.70f,
            custom = CustomWorldMat.VINEYARD_TERRACOTTA_TILE, includeGables = true
        )
        // Twin Cozy Attic Dormer Windows flanking the cross-gable
        for (dx in floatArrayOf(-10.8f, 2.4f)) {
            b.addBox(MatId.WALL_CREAM, dx - 0.95f, y2 + 0.95f, jz1 - 1.8f, dx + 0.95f, y2 + 2.35f, jz1 - 0.35f, 0.95f, 0.90f, 0.80f)
            glowingWindow(dx, y2 + 1.15f, jz1 - 0.35f, 1.10f, 0.98f, faceSouth = true, hasFlowerBox = false)
            b.addPitchedRoof(
                MatId.ROOF_TERRACOTTA, dx - 1.05f, dx + 1.05f, jz1 - 2.2f, jz1 - 0.25f,
                yEave = y2 + 2.30f, yRidge = y2 + 3.25f,
                ridgeAlongX = false, overhang = 0.28f,
                r = 0.96f, g = 0.80f, b = 0.66f,
                custom = CustomWorldMat.VINEYARD_TERRACOTTA_TILE, includeGables = false
            )
        }

        // --- SIGNATURE CORNER OCTAGONAL BAY TURRET + COPPER ONION CUPOLA + GOLDEN TANKARD SIGN ---
        run {
            val tx = x1 + 0.45f; val tz = z1 + 0.35f
            val ty = b.gy(tx, tz)
            // Stone cylindrical plinth + jettied half-timber octagonal turret + glowing panoramic bay windows
            b.addCylinder(MatId.STONE_LIGHT, tx, ty - 0.16f, tz, 2.05f, 1.98f, 3.65f, segs = 8, r = 0.88f, g = 0.82f, b = 0.72f, custom = CustomWorldMat.FORTRESS_ASHLAR)
            b.addCylinder(MatId.TIMBER_DARK, tx, ty + 3.48f, tz, 2.22f, 2.22f, 0.26f, segs = 8, r = 0.48f, g = 0.34f, b = 0.22f)
            b.addCylinder(MatId.WALL_CREAM, tx, ty + 3.72f, tz, 2.15f, 2.15f, 3.95f, segs = 8, r = 0.96f, g = 0.91f, b = 0.80f)
            // Glowing amber turret windows facing courtyard!
            for (a in floatArrayOf(0.35f, 1.25f, 2.15f)) {
                val wx = tx + cos(a) * 2.05f; val wz = tz + sin(a) * 2.05f
                b.addBox(MatId.WALL_CREAM, wx - 0.34f, ty + 4.85f, wz - 0.34f, wx + 0.34f, ty + 6.25f, wz + 0.34f, 1.0f, 0.84f, 0.42f, 1.0f, CustomWorldMat.SMELTER_MOLTEN)
            }
            // Ribbed Verdigris-Copper Onion Cupola & Gilded Spire Finial!
            val domeBaseY = ty + 7.65f
            b.addCylinder(MatId.ROOF_COPPER, tx, domeBaseY, tz, 2.55f, 2.05f, 1.15f, segs = 8, r = 0.42f, g = 0.74f, b = 0.64f)
            b.addSphere(MatId.ROOF_COPPER, tx, domeBaseY + 1.75f, tz, 1.88f, 1.45f, 1.88f, stacks = 5, slices = 8, r = 0.40f, g = 0.72f, b = 0.62f)
            b.addCylinder(MatId.ROOF_COPPER, tx, domeBaseY + 2.85f, tz, 1.05f, 0.06f, 2.35f, segs = 8, r = 0.44f, g = 0.76f, b = 0.66f)
            b.addSphere(MatId.WALL_CREAM, tx, domeBaseY + 5.25f, tz, 0.24f, 0.24f, 0.24f, stacks = 4, slices = 6, r = 0.96f, g = 0.80f, b = 0.26f)

            // SIGNATURE PROJECTING WROUGHT-IRON INN SIGN BRACKET + 3D GOLDEN FOAMING BEER TANKARD!!
            val signY = ty + 4.45f
            val signX = tx + 1.85f
            val signZ = tz + 2.45f
            b.addBeam(MatId.ROOF_SLATE, tx + 1.2f, signY + 0.55f, tz + 1.1f, signX + 0.5f, signY + 0.55f, signZ + 0.4f, 0.07f, 0.18f, 0.18f, 0.20f)
            b.addBeam(MatId.ROOF_SLATE, tx + 1.2f, signY - 0.35f, tz + 1.1f, signX + 0.1f, signY + 0.55f, signZ + 0.1f, 0.06f, 0.18f, 0.18f, 0.20f)
            // Sculpted Golden Tankard Mug hanging from bracket + snowy white foam crown!
            b.addCylinder(MatId.WALL_CREAM, signX, signY - 0.75f, signZ, 0.46f, 0.42f, 1.05f, segs = 9, r = 0.96f, g = 0.74f, b = 0.18f)
            b.addSphere(MatId.WALL_CREAM, signX, signY + 0.32f, signZ, 0.50f, 0.26f, 0.50f, stacks = 4, slices = 8, r = 1.0f, g = 0.98f, b = 0.92f)
            b.addBox(MatId.WALL_CREAM, signX + 0.40f, signY - 0.55f, signZ - 0.08f, signX + 0.76f, signY + 0.08f, signZ + 0.08f, 0.94f, 0.72f, 0.18f)
        }

        // --- TWIN TALL COZY BRICK HEARTH CHIMNEYS (Smoke Origins!) ---
        for (ch in arrayOf(floatArrayOf(CHIMNEY_W_X, CHIMNEY_W_Z), floatArrayOf(CHIMNEY_E_X, CHIMNEY_E_Z))) {
            val chY = b.gy(ch[0], ch[1])
            b.addBox(MatId.CHIMNEY_BRICK, ch[0] - 0.62f, chY + 6.5f, ch[1] - 0.62f, ch[0] + 0.62f, chY + 13.4f, ch[1] + 0.62f, 0.88f, 0.52f, 0.40f)
            b.addBox(MatId.WALL_CREAM, ch[0] - 0.76f, chY + 13.35f, ch[1] - 0.76f, ch[0] + 0.76f, chY + 13.68f, ch[1] + 0.76f, 0.92f, 0.88f, 0.82f)
            b.addCylinder(MatId.ROOF_TERRACOTTA, ch[0] - 0.24f, chY + 13.65f, ch[1], 0.16f, 0.14f, 0.55f, segs = 7, r = 0.88f, g = 0.46f, b = 0.30f)
            b.addCylinder(MatId.ROOF_TERRACOTTA, ch[0] + 0.24f, chY + 13.65f, ch[1], 0.16f, 0.14f, 0.55f, segs = 7, r = 0.88f, g = 0.46f, b = 0.30f)
        }
    }

    // =========================================================================
    // 3. EAST BREW-CELLAR ANNEX, OPEN-AIR TAP BAR & STACKED OAK ALE BARRELS
    // =========================================================================
    private fun buildCellarAnnexBarAndBarrelDeck(b: BrickFactoryMeshBuilder) {
        val x0 = 6.2f; val x1 = 15.2f; val z0 = -10.8f; val z1 = -3.0f
        val y0 = b.gy((x0 + x1) * 0.5f, (z0 + z1) * 0.5f)
        b.addShadowBlob(10.7f, -6.5f, 5.4f, 4.6f, 0.42f)

        // Stone & Red-Brick Brew-Cellar Annex with stepped gable terracotta roof
        b.addBox(MatId.WALL_BRICK, x0, y0 - 0.16f, z0, x1, y0 + 4.15f, z1, 0.86f, 0.52f, 0.40f, 0.44f, CustomWorldMat.MARKET_BRICK)
        b.addBox(MatId.STONE_LIGHT, x0 - 0.08f, y0 - 0.16f, z0 - 0.08f, x1 + 0.08f, y0 + 1.15f, z1 + 0.08f, 0.84f, 0.80f, 0.74f, 0.48f, CustomWorldMat.FORTRESS_ASHLAR)
        b.addPitchedRoof(
            MatId.ROOF_TERRACOTTA, x0, x1, z0, z1,
            yEave = y0 + 4.10f, yRidge = y0 + 7.20f,
            ridgeAlongX = true, overhang = 0.52f,
            r = 0.94f, g = 0.78f, b = 0.64f,
            custom = CustomWorldMat.VINEYARD_TERRACOTTA_TILE,
            gableMat = CustomWorldMat.MARKET_BRICK, includeGables = true
        )
        // Wide timber cellar doors on East gable
        b.addBox(MatId.TIMBER_DARK, x1 - 0.06f, y0, -8.2f, x1 + 0.16f, y0 + 2.55f, -5.6f, 0.52f, 0.36f, 0.24f)

        // Open-Air Covered Beer-Dispensing Bar Counter along South front of Annex (x = 7.4..14.6, z = -3.0..-0.4)
        val by = b.gy(11.0f, -1.6f)
        for (px in floatArrayOf(7.6f, 11.0f, 14.4f)) {
            b.addCylinder(MatId.TIMBER_DARK, px, by - 0.06f, -0.5f, 0.14f, 0.12f, 2.75f, segs = 6, r = 0.54f, g = 0.38f, b = 0.26f)
        }
        // Lean-to striped awning canopy over outdoor tap bar!
        b.addQuad(
            MatId.ROOF_TERRACOTTA,
            7.2f, by + 2.68f, -0.15f, 14.8f, by + 2.68f, -0.15f,
            14.8f, by + 3.65f, -3.05f, 7.2f, by + 3.65f, -3.05f,
            0f, 0f, 3.0f, 1.2f, 0.94f, 0.78f, 0.62f,
            custom = CustomWorldMat.VINEYARD_TERRACOTTA_TILE, doubleSided = true
        )
        // Heavy oak bar counter topped with polished brass beer taps & golden foaming mugs!
        b.addBox(MatId.TIMBER_BARN, 7.8f, by - 0.04f, -1.55f, 14.2f, by + 1.08f, -0.82f, 0.76f, 0.56f, 0.36f)
        b.addBox(MatId.TIMBER_DARK, 7.65f, by + 1.06f, -1.68f, 14.35f, by + 1.18f, -0.68f, 0.52f, 0.36f, 0.24f)
        for (mx in floatArrayOf(8.5f, 9.4f, 10.6f, 11.8f, 12.9f, 13.7f)) {
            b.addCylinder(MatId.WALL_CREAM, mx, by + 1.18f, -1.18f, 0.11f, 0.10f, 0.24f, segs = 6, r = 0.96f, g = 0.76f, b = 0.20f)
            b.addSphere(MatId.WALL_CREAM, mx, by + 1.44f, -1.18f, 0.12f, 0.07f, 0.12f, stacks = 3, slices = 5, r = 1.0f, g = 0.98f, b = 0.92f)
        }
        // Pyramid of iron-hooped Oak Ale Barrels stacked along the bar back & annex wall!
        fun addOakBarrel(cx: Float, yBot: Float, cz: Float, rad: Float = 0.48f, h: Float = 1.12f) {
            b.addCylinder(MatId.TIMBER_BARN, cx, yBot, cz, rad * 0.90f, rad, h * 0.5f, segs = 9, r = 0.76f, g = 0.54f, b = 0.34f, capTop = false)
            b.addCylinder(MatId.TIMBER_BARN, cx, yBot + h * 0.5f, cz, rad, rad * 0.90f, h * 0.5f, segs = 9, r = 0.78f, g = 0.56f, b = 0.36f)
            // Twin black iron barrel hoops
            b.addCylinder(MatId.ROOF_SLATE, cx, yBot + h * 0.22f, cz, rad * 0.98f, rad * 0.99f, 0.08f, segs = 9, r = 0.20f, g = 0.20f, b = 0.22f, capTop = false)
            b.addCylinder(MatId.ROOF_SLATE, cx, yBot + h * 0.74f, cz, rad * 0.99f, rad * 0.98f, 0.08f, segs = 9, r = 0.20f, g = 0.20f, b = 0.22f, capTop = false)
        }
        for (i in 0..4) {
            addOakBarrel(8.2f + i * 1.25f, by, -2.35f)
        }
        for (i in 0..2) {
            addOakBarrel(9.45f + i * 1.25f, by + 1.10f, -2.35f, rad = 0.44f, h = 1.02f)
        }
    }

    // =========================================================================
    // 4. VINE-DRAPED BEER-GARDEN PERGOLA, ROASTING FIREPIT, TROUGH & ALE WAGON
    // =========================================================================
    private fun buildBeerGardenPergolaFirepitAndWagon(b: BrickFactoryMeshBuilder) {
        // A. Sunlit Oak Vine-Pergola Beer Garden (SW Courtyard x = -13.6..-2.6, z = 2.6..11.4)
        run {
            val px0 = -13.4f; val px1 = -2.8f; val pz0 = 2.8f; val pz1 = 11.2f
            val py = b.gy(-8.1f, 7.0f)
            b.addShadowBlob(-8.1f, 7.0f, 6.2f, 5.0f, 0.34f)

            val postXs = floatArrayOf(px0, -8.1f, px1)
            val postZs = floatArrayOf(pz0, 7.0f, pz1)
            for (px in postXs) {
                for (pz in postZs) {
                    val gyp = b.gy(px, pz)
                    b.addCylinder(MatId.TIMBER_DARK, px, gyp - 0.08f, pz, 0.16f, 0.14f, 3.05f, segs = 6, r = 0.56f, g = 0.40f, b = 0.26f)
                }
            }
            // Overhead pergola purlins & cross-trellis rafters
            val topY = py + 2.98f
            for (pz in postZs) {
                b.addBeam(MatId.TIMBER_DARK, px0 - 0.35f, topY, pz, px1 + 0.35f, topY, pz, 0.11f, 0.54f, 0.38f, 0.26f)
            }
            for (i in 0..8) {
                val rx = px0 + i * ((px1 - px0) / 8f)
                b.addBeam(MatId.TIMBER_BARN, rx, topY + 0.14f, pz0 - 0.35f, rx, topY + 0.14f, pz1 + 0.35f, 0.07f, 0.68f, 0.50f, 0.34f)
            }
            // Lush climbing grapevine & golden hops canopy clusters draped over the pergola!
            for (vx in floatArrayOf(-12.2f, -9.6f, -6.6f, -4.0f)) {
                for (vz in floatArrayOf(3.8f, 7.0f, 10.2f)) {
                    b.addSphere(MatId.PASTURE_GROUND, vx, topY + 0.34f, vz, 1.35f, 0.32f, 1.25f, stacks = 3, slices = 7, r = 0.24f, g = 0.54f, b = 0.22f)
                }
            }
            // Hanging glowing amber festoon lanterns suspended beneath the pergola!
            for (lx in floatArrayOf(-10.8f, -5.4f)) {
                for (lz in floatArrayOf(4.8f, 9.2f)) {
                    b.addBeam(MatId.ROOF_SLATE, lx, topY, lz, lx, topY - 0.52f, lz, 0.025f, 0.20f, 0.20f, 0.22f)
                    b.addSphere(MatId.WALL_CREAM, lx, topY - 0.64f, lz, 0.18f, 0.22f, 0.18f, stacks = 4, slices = 6, r = 1.0f, g = 0.86f, b = 0.42f, custom = CustomWorldMat.SMELTER_MOLTEN)
                }
            }

            // 4 Long Bavarian Oak Beer-Garden Tables & Twin Benches laden with foaming tankards!
            val tables = arrayOf(
                floatArrayOf(-10.8f, 4.9f), floatArrayOf(-5.4f, 4.9f),
                floatArrayOf(-10.8f, 9.1f), floatArrayOf(-5.4f, 9.1f)
            )
            for (tb in tables) {
                val tx = tb[0]; val tz = tb[1]; val ty = b.gy(tx, tz)
                // Tabletop + trestle legs
                b.addBox(MatId.TIMBER_BARN, tx - 1.55f, ty + 0.78f, tz - 0.52f, tx + 1.55f, ty + 0.90f, tz + 0.52f, 0.82f, 0.62f, 0.40f)
                b.addBox(MatId.TIMBER_DARK, tx - 1.25f, ty - 0.02f, tz - 0.42f, tx - 1.08f, ty + 0.78f, tz + 0.42f, 0.52f, 0.36f, 0.24f)
                b.addBox(MatId.TIMBER_DARK, tx + 1.08f, ty - 0.02f, tz - 0.42f, tx + 1.25f, ty + 0.78f, tz + 0.42f, 0.52f, 0.36f, 0.24f)
                // Twin wooden benches
                for (bz in floatArrayOf(tz - 0.92f, tz + 0.92f)) {
                    b.addBox(MatId.TIMBER_BARN, tx - 1.50f, ty + 0.44f, bz - 0.18f, tx + 1.50f, ty + 0.54f, bz + 0.18f, 0.78f, 0.58f, 0.38f)
                    b.addBox(MatId.TIMBER_DARK, tx - 1.18f, ty - 0.02f, bz - 0.12f, tx - 1.06f, ty + 0.44f, bz + 0.12f, 0.50f, 0.34f, 0.22f)
                    b.addBox(MatId.TIMBER_DARK, tx + 1.06f, ty - 0.02f, bz - 0.12f, tx + 1.18f, ty + 0.44f, bz + 0.12f, 0.50f, 0.34f, 0.22f)
                }
                // Foaming golden beer tankards & dark-green wine pitcher on each table!
                for (mx in floatArrayOf(tx - 0.92f, tx - 0.15f, tx + 0.72f)) {
                    b.addCylinder(MatId.WALL_CREAM, mx, ty + 0.90f, tz + (if (mx < tx) -0.18f else 0.16f), 0.10f, 0.09f, 0.22f, segs = 6, r = 0.96f, g = 0.76f, b = 0.20f)
                }
                b.addCylinder(MatId.ROOF_COPPER, tx + 0.25f, ty + 0.90f, tz - 0.14f, 0.11f, 0.05f, 0.36f, segs = 6, r = 0.20f, g = 0.46f, b = 0.22f)
            }
        }

        // B. Stone-Ringed Outdoor Roasting-Spit Firepit (FIREPIT_X = 4.2, FIREPIT_Z = 6.6 — Live 3D Fire!)
        run {
            val fx = FIREPIT_X; val fz = FIREPIT_Z; val fy = b.gy(fx, fz)
            b.addShadowBlob(fx, fz, 2.2f, 2.2f, 0.30f)
            // Dressed circular stone firepit ring
            b.addCylinder(MatId.STONE_LIGHT, fx, fy - 0.08f, fz, 1.48f, 1.38f, 0.52f, segs = 10, r = 0.80f, g = 0.76f, b = 0.70f, custom = CustomWorldMat.FORTRESS_ASHLAR, capTop = false)
            // Glowing incandescent coal bed (`SMELTER_MOLTEN`) + crossed charred oak logs
            b.addCylinder(MatId.WALL_BRICK, fx, fy + 0.18f, fz, 1.15f, 1.02f, 0.22f, segs = 10, r = 1.0f, g = 0.94f, b = 0.82f, custom = CustomWorldMat.SMELTER_MOLTEN)
            // Wrought-iron roasting spit Y-uprights & turning crossbar!
            b.addBeam(MatId.ROOF_SLATE, fx - 1.55f, fy - 0.04f, fz, fx - 1.55f, fy + 1.48f, fz, 0.06f, 0.20f, 0.20f, 0.22f)
            b.addBeam(MatId.ROOF_SLATE, fx + 1.55f, fy - 0.04f, fz, fx + 1.55f, fy + 1.48f, fz, 0.06f, 0.20f, 0.20f, 0.22f)
            b.addBeam(MatId.ROOF_SLATE, fx - 1.75f, fy + 1.42f, fz, fx + 1.85f, fy + 1.42f, fz, 0.045f, 0.26f, 0.26f, 0.28f)
            // 3 Upended Oak Barrel Standing Tables around the warm roasting pit
            for (bt in arrayOf(floatArrayOf(fx - 2.65f, fz - 1.65f), floatArrayOf(fx + 2.75f, fz - 1.35f), floatArrayOf(fx + 0.45f, fz + 2.85f))) {
                val byT = b.gy(bt[0], bt[1])
                b.addCylinder(MatId.TIMBER_BARN, bt[0], byT, bt[1], 0.46f, 0.46f, 1.06f, segs = 8, r = 0.76f, g = 0.56f, b = 0.36f)
                b.addCylinder(MatId.WALL_CREAM, bt[0] + 0.14f, byT + 1.06f, bt[1] - 0.10f, 0.10f, 0.09f, 0.22f, segs = 6, r = 0.96f, g = 0.76f, b = 0.20f)
            }
        }

        // C. Stone Horse-Watering Trough (`addWaterRect`) & Hitching Post (SE Courtyard)
        run {
            val tx0 = 10.6f; val tx1 = 14.2f; val tz0 = 5.4f; val tz1 = 7.4f
            val ty = b.gy(12.4f, 6.4f)
            b.addBox(MatId.STONE_LIGHT, tx0, ty - 0.10f, tz0, tx1, ty + 0.84f, tz0 + 0.28f, 0.84f, 0.80f, 0.74f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
            b.addBox(MatId.STONE_LIGHT, tx0, ty - 0.10f, tz1 - 0.28f, tx1, ty + 0.84f, tz1, 0.84f, 0.80f, 0.74f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
            b.addBox(MatId.STONE_LIGHT, tx0, ty - 0.10f, tz0, tx0 + 0.28f, ty + 0.84f, tz1, 0.84f, 0.80f, 0.74f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
            b.addBox(MatId.STONE_LIGHT, tx1 - 0.28f, ty - 0.10f, tz0, tx1, ty + 0.84f, tz1, 0.84f, 0.80f, 0.74f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
            b.addWaterRect(tx0 + 0.24f, tz0 + 0.24f, tx1 - 0.24f, tz1 - 0.24f, ty + 0.68f, flowDir = 0.12f)
            // Timber horse hitching rail beside trough
            b.addCylinder(MatId.TIMBER_DARK, 10.4f, ty - 0.06f, 9.4f, 0.09f, 0.08f, 1.24f, segs = 6, r = 0.56f, g = 0.40f, b = 0.26f)
            b.addCylinder(MatId.TIMBER_DARK, 14.4f, ty - 0.06f, 9.4f, 0.09f, 0.08f, 1.24f, segs = 6, r = 0.56f, g = 0.40f, b = 0.26f)
            b.addBeam(MatId.TIMBER_BARN, 10.25f, ty + 1.10f, 9.4f, 14.55f, ty + 1.10f, 9.4f, 0.08f, 0.76f, 0.58f, 0.38f)
        }

        // D. Heavy 4-Wheeled Ale-Barrel Delivery Dray Wagon parked inside North Coaching Gate!
        run {
            val wx = -9.6f; val wz = -12.6f; val wy = b.gy(wx, wz)
            b.addShadowBlob(wx, wz, 2.6f, 1.6f, 0.34f)
            b.addBox(MatId.TIMBER_BARN, wx - 2.15f, wy + 0.78f, wz - 0.95f, wx + 2.15f, wy + 1.18f, wz + 0.95f, 0.78f, 0.58f, 0.38f)
            // 3 strapped oak ale casks riding horizontally on the dray bed
            for (bx in floatArrayOf(wx - 1.25f, wx, wx + 1.25f)) {
                b.addCylinder(MatId.TIMBER_BARN, bx, wy + 1.16f, wz, 0.52f, 0.52f, 1.05f, segs = 8, r = 0.74f, g = 0.52f, b = 0.32f)
                b.addCylinder(MatId.ROOF_SLATE, bx, wy + 1.56f, wz, 0.54f, 0.54f, 0.08f, segs = 8, r = 0.20f, g = 0.20f, b = 0.22f, capTop = false)
            }
            for (ax in floatArrayOf(wx - 1.35f, wx + 1.35f)) {
                for (az in floatArrayOf(wz - 1.05f, wz + 1.05f)) {
                    b.addCylinder(MatId.TIMBER_DARK, ax, wy + 0.62f, az, 0.62f, 0.62f, 0.14f, segs = 10, r = 0.42f, g = 0.30f, b = 0.20f)
                }
            }
        }
    }

    // =========================================================================
    // 5. COZY TAVERN HEARTH CHIMNEY & ROASTING-PIT SMOKE ORIGINS
    // =========================================================================
    fun buildTavernSmokeOrigins(): List<SmokeOrigin> {
        val ls = WorldGeography.OUTER_LANDMARK_SCALE
        val cx = WorldGeography.TAVERN_X
        val cz = WorldGeography.TAVERN_Z
        fun pt(lx: Float, lz: Float, hLocal: Float): SmokeOrigin {
            val wx = cx + lx * ls
            val wz = cz + lz * ls
            val wy = renderedTerrainY(wx, wz) + hLocal * ls
            return SmokeOrigin(wx, wy, wz)
        }
        return listOf(
            pt(CHIMNEY_W_X, CHIMNEY_W_Z, 14.3f),
            pt(CHIMNEY_E_X, CHIMNEY_E_Z, 14.3f),
            pt(FIREPIT_X, FIREPIT_Z, 2.05f)
        )
    }

    // =========================================================================
    // 6. TAVERN INNKEEPER / PATRON UNIT MESH & 10 ANIMATED ACTORS
    // =========================================================================
    private class TavernPartBuf {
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

    fun buildTavernUnitMesh(): TavernUnitMesh {
        val body = TavernPartBuf()
        val coat = TavernPartBuf()
        val prop = TavernPartBuf()

        val skinR = 0.90f; val skinG = 0.72f; val skinB = 0.58f
        val bootR = 0.28f; val bootG = 0.18f; val bootB = 0.12f
        val trouserR = 0.30f; val trouserG = 0.26f; val trouserB = 0.22f

        for (side in floatArrayOf(1f, -1f)) {
            val lx = side * 0.114f
            body.sphere(lx, 0.046f, 0.045f, 0.058f, 0.046f, 0.112f, 4, 7, 0, bootR, bootG, bootB)
            body.loft(arrayOf(floatArrayOf(lx, 0.05f, 0f, 0.056f, 0.060f), floatArrayOf(lx, 0.36f, -0.004f, 0.066f, 0.070f)), 8, 0, bootR * 1.06f, bootG * 1.06f, bootB * 1.06f)
            body.loft(arrayOf(floatArrayOf(lx, 0.35f, -0.004f, 0.072f, 0.078f), floatArrayOf(lx, 0.58f, 0.006f, 0.078f, 0.084f), floatArrayOf(lx, 0.86f, 0f, 0.082f, 0.090f)), 9, 0, trouserR, trouserG, trouserB)
        }
        // Festive 19th-century waistcoat/dirndl (coat) + crisp cream tavern apron!
        coat.loft(arrayOf(floatArrayOf(0f, 0.72f, 0f, 0.204f, 0.146f), floatArrayOf(0f, 1.04f, 0.006f, 0.190f, 0.138f), floatArrayOf(0f, 1.28f, 0.012f, 0.220f, 0.148f), floatArrayOf(0f, 1.44f, 0.008f, 0.230f, 0.138f), floatArrayOf(0f, 1.48f, 0f, 0.144f, 0.108f)), 12, 1, 0.94f, 0.94f, 0.94f)
        body.box(-0.15f, 0.56f, 0.13f, 0.15f, 1.18f, 0.175f, 1, 0.95f, 0.92f, 0.84f) // Crisp cream apron
        body.loft(arrayOf(floatArrayOf(0f, 1.45f, 0.006f, 0.056f, 0.058f), floatArrayOf(0f, 1.53f, 0.008f, 0.054f, 0.056f)), 8, 1, skinR * 0.95f, skinG * 0.94f, skinB * 0.93f)
        body.sphere(0f, 1.62f, 0.012f, 0.096f, 0.112f, 0.104f, 6, 10, 1, skinR, skinG, skinB)
        // Jaunty European feathered tavern cap
        body.loft(arrayOf(floatArrayOf(0f, 1.67f, 0.004f, 0.138f, 0.142f), floatArrayOf(0f, 1.76f, 0f, 0.105f, 0.110f)), 9, 1, 0.34f, 0.24f, 0.16f)

        for (idx in 0 until 2) {
            val isLeft = (idx == 0); val bone = if (isLeft) 2 else 3
            val ax = if (isLeft) 0.228f else -0.228f
            coat.sphere(ax, 1.37f, 0.004f, 0.068f, 0.068f, 0.068f, 4, 7, bone, 0.94f, 0.94f, 0.94f)
            coat.loft(arrayOf(floatArrayOf(ax, 1.36f, 0.004f, 0.060f, 0.062f), floatArrayOf(ax * 1.05f, 1.18f, 0.016f, 0.054f, 0.056f)), 8, bone, 0.92f, 0.92f, 0.92f)
            body.loft(arrayOf(floatArrayOf(ax * 1.05f, 1.18f, 0.016f, 0.048f, 0.050f), floatArrayOf(ax * 1.09f, 0.96f, 0.042f, 0.044f, 0.046f)), 7, bone, skinR, skinG, skinB)
            body.sphere(ax * 1.10f, 0.90f, 0.054f, 0.040f, 0.054f, 0.046f, 4, 6, bone, skinR, skinG, skinB)
        }
        // Golden foaming beer tankard raised cheerily in right hand (Bone 3)!
        prop.box(-0.31f, 0.90f, 0.06f, -0.17f, 1.14f, 0.20f, 3, 0.96f, 0.74f, 0.18f)
        prop.box(-0.32f, 1.14f, 0.05f, -0.16f, 1.21f, 0.21f, 3, 1.0f, 0.98f, 0.92f)

        return TavernUnitMesh(body.toArray(), coat.toArray(), prop.toArray())
    }

    fun buildTavernActors(): List<TavernActor> {
        fun yawTo(x0: Float, z0: Float, x1: Float, z1: Float) = atan2(x1 - x0, z1 - z0)
        return listOf(
            // 3 Innkeepers & Bar Servers tending the Outdoor Tap Bar, Entrance & Roasting Pit
            TavernActor(TavernActorRole.INNKEEPER_SERVER, 10.8f, -0.1f, yawTo(10.8f, -0.1f, 10.8f, 4.0f), 0.2f, -1, 0.78f, 0.22f, 0.18f),
            TavernActor(TavernActorRole.INNKEEPER_SERVER, -3.8f, 0.4f, yawTo(-3.8f, 0.4f, -3.8f, 6.0f), 1.4f, -1, 0.24f, 0.50f, 0.28f),
            TavernActor(TavernActorRole.INNKEEPER_SERVER, 4.2f, 4.4f, yawTo(4.2f, 4.4f, 4.2f, 6.6f), 2.6f, -1, 0.76f, 0.48f, 0.18f),
            // 4 Merry Beer-Garden Patrons toasting around the Pergola Tables & Roasting Pit Barrel Tables
            TavernActor(TavernActorRole.BEER_GARDEN_PATRON, -8.2f, 4.8f, yawTo(-8.2f, 4.8f, -5.4f, 4.9f), 0.7f, -1, 0.26f, 0.40f, 0.64f),
            TavernActor(TavernActorRole.BEER_GARDEN_PATRON, -8.2f, 9.2f, yawTo(-8.2f, 9.2f, -10.8f, 9.1f), 1.9f, -1, 0.62f, 0.30f, 0.42f),
            TavernActor(TavernActorRole.BEER_GARDEN_PATRON, 1.5f, 5.4f, yawTo(1.5f, 5.4f, 4.2f, 6.6f), 3.2f, -1, 0.34f, 0.48f, 0.24f),
            TavernActor(TavernActorRole.BEER_GARDEN_PATRON, 7.2f, 5.4f, yawTo(7.2f, 5.4f, 4.2f, 6.6f), 4.5f, -1, 0.72f, 0.32f, 0.22f),
            // 3 Courtyard Strollers & Servers carrying trays between Bar, Pergola & Gates
            TavernActor(TavernActorRole.COURTYARD_STROLLER, 0.0f, 1.4f, 0.0f, 0.5f, 0, 0.80f, 0.56f, 0.20f),
            TavernActor(TavernActorRole.COURTYARD_STROLLER, 8.8f, 1.6f, 0.0f, 2.4f, 0, 0.22f, 0.46f, 0.56f),
            TavernActor(TavernActorRole.COURTYARD_STROLLER, -1.6f, 11.8f, 0.0f, 4.2f, 1, 0.68f, 0.24f, 0.28f)
        )
    }
}
