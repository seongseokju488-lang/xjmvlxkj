package com.example.anno3d

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

data class SmokeSource(val x: Float, val y: Float, val z: Float, val scale: Float = 1f)

data class SpinnerAnchor(
    val x: Float, val y: Float, val z: Float,
    val isWaterwheel: Boolean
)

data class CitizenWalker(
    val startX: Float, val startZ: Float,
    val endX: Float, val endZ: Float,
    val speed: Float,
    val phase: Float,
    val r: Float, val g: Float, val b: Float
)

data class BuiltAnnoWorld(
    val regionBundles: List<RegionMeshBundle>,
    val swayingWheatMesh: MeshData,
    val smokeSources: List<SmokeSource>,
    val spinners: List<SpinnerAnchor>,
    val citizens: List<CitizenWalker>,
    val ships: List<ShipRoute>
)

/**
 * Constructs a photorealistic HIGH-MEDIEVAL European Kingdom diorama preserving the exact
 * composition, golden-hour lighting, craggy cliff/waterfall, river, dense town silhouette,
 * wheat field, sheep pastures & plowed furrows of the reference screenshot:
 * - Medieval Stone Castle Keep & Crenellated Curtain Walls with Royal Banners at NW mountain foot
 * - Medieval Stone Town Wall, Timber Watchtowers & Arched North Gate facing the river
 * - Stone-Arch River Bridge leading to a Medieval Watermill, Sawmill & Blacksmith Forge Hamlet
 * - Peasant Thatched Cottages (초가집) & Burgher Fachwerk Half-Timbered Townhouses (하프팀버 가옥)
 * - Grand Gothic Medieval Stone Abbey & Bell Spire + Covered Medieval Market Square & Pavilion Tents
 * - Golden Wheat Sea with Straw Ricks & Spinning Medieval Windmill + Rustic Timber-Fenced Sheep Pastures
 */
object AnnoCityBuilder {

    private val ROCK = AnnoTextures.Tile.ROCK_CLIFF
    private val COBBLE = AnnoTextures.Tile.CITY_STREET
    private val THATCH = AnnoTextures.Tile.FARMER_ROOF
    private val SHINGLE = AnnoTextures.Tile.WORKER_SLATE_ROOF
    private val CLAY_TILE = AnnoTextures.Tile.TERRACOTTA_ROOF
    private val TIMBER = AnnoTextures.Tile.DARK_TIMBER
    private val DAUB_WALL = AnnoTextures.Tile.FARMER_WALL
    private val FACHWERK = AnnoTextures.Tile.WORKER_WALL
    private val CASTLE_STONE = AnnoTextures.Tile.CIVIC_BRICK
    private val ABBEY_STONE = AnnoTextures.Tile.CHURCH_STONE
    private val WHEAT = AnnoTextures.Tile.WHEAT_GOLD
    private val FOLIAGE = AnnoTextures.Tile.FOLIAGE_CANOPY

    private fun hash01(seed: Int): Float {
        var x = seed * 747796405 + 289133645
        x = ((x ushr ((x ushr 28) + 4)) xor x) * 277803737
        x = (x ushr 22) xor x
        return (x and 0x7FFFFFFF).toFloat() / 0x7FFFFFFF.toFloat()
    }

    fun buildWorld(): BuiltAnnoWorld {
        val mb = AnnoMeshBuilder(131072)
        val wheatMb = AnnoMeshBuilder(32768)
        val shadowMb = AnnoMeshBuilder(16384)
        val smokeSources = ArrayList<SmokeSource>(28)
        val spinners = ArrayList<SpinnerAnchor>(4)
        val citizens = ArrayList<CitizenWalker>(40)

        // 1. Craggy Granite Boulders at base of top-left mountain
        buildMountainBoulders(mb, shadowMb)

        // 2. Medieval Stone-Arch River Bridge + Across-River Watermill, Sawmill & Blacksmith Forge Hamlet
        buildRiverBridgeAndMedievalMillHamlet(mb, shadowMb, smokeSources, spinners)

        // 3. Northwest Foothill: Medieval Stone Castle Keep, Corner Watchtowers & Royal Banners!
        buildMedievalCastleFortress(mb, shadowMb, smokeSources)

        // 4. Defensive Medieval Stone Town Wall, Timber Watchtowers & Arched North Town Gate
        buildMedievalTownWalls(mb, shadowMb)

        // 5. Dense Medieval Town & Peasant Villages:
        //    - Outer/Left & North Blocks: Weathered Straw-Thatched Peasant Cottages
        //    - Central & Lower-Right Blocks: Fachwerk Half-Timbered Burgher Townhouses (Clay Tile & Oak Shingle)
        buildMedievalTownBlocks(mb, shadowMb, smokeSources)

        // 6. Right-Center Grand Medieval Stone Abbey & Towering Gothic Bell Spire
        buildMedievalAbbey(mb, shadowMb, 32.8f, -1.5f)

        // 7. Lower-Right Medieval Market Square (Timber Guild Hall, Canvas Pavilion Tents, Village Well & Carts)
        buildMedievalMarketSquare(mb, shadowMb, 25.6f, 12.2f)

        // 8. Bottom-Center Golden Wheat Field (3D swaying stalks, 18 conical straw ricks & Spinning Wooden Windmill!)
        buildGoldenWheatFieldAndWindmill(mb, wheatMb, shadowMb, spinners)

        // 9. Bottom-Left Two Stacked Rustic Timber-Rail Sheep Pastures + Thatched Sheepfolds + Grazing Sheep
        buildMedievalSheepPastures(mb, shadowMb, smokeSources)

        // 10. Bottom-Right Straight Dark-Brown Medieval Plowed Barley/Turnip Furrows
        buildPlowedCropField(mb)

        // 11. Dense Mountain Conifer Groves, Riverbank Broadleaf Forest & Western Woodlands
        buildWoodlandsAndPines(mb, shadowMb)

        // 12. Strolling medieval townsfolk along the cobbled lanes & dirt tracks
        buildCitizens(citizens)

        // 13. Build Capital Region Bundle + all 5 outer continent & archipelago bundles
        val capitalBundle = RegionMeshBundle(
            name = "HeartlandCapital",
            centerX = 6f,
            centerZ = 2f,
            radius = 84f,
            staticMesh = mb.build(),
            softShadowsMesh = shadowMb.build()
        )
        val allRegions = ArrayList<RegionMeshBundle>(8)
        allRegions.add(capitalBundle)
        allRegions.addAll(AnnoContinentBuilder.buildOuterContinents(smokeSources))

        return BuiltAnnoWorld(
            regionBundles = allRegions,
            swayingWheatMesh = wheatMb.build(),
            smokeSources = smokeSources,
            spinners = spinners,
            citizens = citizens,
            ships = AnnoContinentBuilder.buildShipRoutes()
        )
    }

    private fun buildMountainBoulders(mb: AnnoMeshBuilder, shadowMb: AnnoMeshBuilder) {
        val boulders = arrayOf(
            floatArrayOf(-21.5f, -17.5f, 2.3f, 1.4f),
            floatArrayOf(-18.2f, -16.8f, 1.9f, 1.2f),
            floatArrayOf(-13.8f, -17.2f, 2.6f, 1.6f),
            floatArrayOf(-11.2f, -18.8f, 1.7f, 1.0f),
            floatArrayOf(-24.8f, -16.2f, 2.1f, 1.3f),
            floatArrayOf(-15.5f, -20.5f, 2.2f, 1.4f),
            floatArrayOf(-8.5f, -19.2f, 1.4f, 0.8f),
            floatArrayOf(-27.0f, -14.8f, 1.8f, 1.1f)
        )
        boulders.forEachIndexed { i, b ->
            val y = AnnoTerrain.heightAt(b[0], b[1]) - 0.15f
            val shade = 0.72f + (i % 3) * 0.06f
            mb.addDome(b[0], y, b[1], b[2], b[3], 3, 7, shade, shade * 1.01f, shade, ROCK)
            mb.addDome(b[0] + b[2] * 0.45f, y, b[1] + 0.35f, b[2] * 0.65f, b[3] * 0.72f, 2, 6, shade * 0.92f, shade * 0.93f, shade * 0.92f, ROCK)
            shadowMb.addSoftShadowDisc(b[0] - 0.5f, y + 0.18f, b[1] + 0.25f, b[2] * 1.15f)
        }
    }

    /** Stone-arch medieval river bridge leading north to a Watermill, Sawmill & Blacksmith Forge Hamlet! */
    private fun buildRiverBridgeAndMedievalMillHamlet(
        mb: AnnoMeshBuilder,
        shadowMb: AnnoMeshBuilder,
        smoke: MutableList<SmokeSource>,
        spinners: MutableList<SpinnerAnchor>
    ) {
        val bx = 11.8f
        val bz = AnnoTerrain.riverCenterZ(bx)
        val deckY = AnnoTerrain.CITY_BASE_Y + 0.24f
        // Weathered medieval arched stone bridge with crenellated low stone parapets
        mb.addBox(bx, deckY - 0.34f, bz, 2.55f, 0.36f, 7.8f, 0.84f, 0.80f, 0.72f, COBBLE)
        mb.addBox(bx - 1.18f, deckY, bz, 0.26f, 0.56f, 7.8f, 0.78f, 0.75f, 0.68f, CASTLE_STONE)
        mb.addBox(bx + 1.18f, deckY, bz, 0.26f, 0.56f, 7.8f, 0.78f, 0.75f, 0.68f, CASTLE_STONE)
        for (pz in floatArrayOf(-2.8f, 0f, 2.8f)) {
            mb.addBox(bx, AnnoTerrain.WATER_LEVEL - 1.1f, bz + pz, 2.35f, deckY - AnnoTerrain.WATER_LEVEL + 0.95f, 0.72f, 0.64f, 0.62f, 0.56f, CASTLE_STONE)
        }

        // 1. Medieval Riverbank Watermill (물레방아 제분소) right on the north bank west of bridge!
        val mx = 7.4f; val mz = -26.5f
        val my = AnnoTerrain.heightAt(mx, mz)
        mb.addBox(mx, my - 0.4f, mz, 3.2f, 1.55f, 2.4f, 0.84f, 0.80f, 0.72f, CASTLE_STONE)
        mb.addBox(mx, my + 1.12f, mz, 3.35f, 1.25f, 2.55f, 0.92f, 0.88f, 0.80f, FACHWERK)
        mb.addGableRoofX(mx, my + 2.35f, mz, 3.7f, 1.35f, 2.85f, 0.88f, 0.84f, 0.76f, SHINGLE, DAUB_WALL)
        // Spinning wooden waterwheel overhanging the river!
        spinners.add(SpinnerAnchor(mx, my + 0.35f, mz + 1.35f, isWaterwheel = true))
        shadowMb.addSoftShadowDisc(mx - 0.5f, my, mz + 0.2f, 2.2f)

        // 2. Medieval Blacksmith Forge & Charcoal Kiln Hut (대장간 & 숯가마) across the river
        val fx = 3.2f; val fz = -29.8f
        val fy = AnnoTerrain.heightAt(fx, fz)
        mb.addBox(fx, fy, fz, 3.4f, 1.45f, 2.6f, 0.86f, 0.82f, 0.76f, CASTLE_STONE)
        mb.addGableRoofX(fx, fy + 1.44f, fz, 3.75f, 1.25f, 2.95f, 0.86f, 0.72f, 0.62f, CLAY_TILE, CASTLE_STONE)
        // Tall tapered stone smithy chimney + warm forge hearth glow
        mb.addCylinder(fx - 1.1f, fy + 1.4f, fz - 0.5f, 0.55f, 0.32f, 2.25f, 8, 0.76f, 0.72f, 0.66f, CASTLE_STONE)
        mb.addBox(fx + 1.85f, fy + 0.04f, fz + 0.4f, 0.72f, 0.56f, 0.62f, 0.96f, 0.48f, 0.16f, CLAY_TILE) // glowing forge coal box
        smoke.add(SmokeSource(fx - 1.1f, fy + 3.75f, fz - 0.5f, 0.95f))
        shadowMb.addSoftShadowDisc(fx - 0.5f, fy, fz + 0.25f, 2.3f)

        // 3. Lumber Sawmill Shed + Stacked Pine Timber Logs + Charcoal Mound
        val lx = -1.2f; val lz = -29.4f
        val ly = AnnoTerrain.heightAt(lx, lz)
        mb.addBox(lx, ly, lz, 3.2f, 1.25f, 2.2f, 0.82f, 0.72f, 0.58f, TIMBER)
        mb.addGableRoofX(lx, ly + 1.24f, lz, 3.6f, 1.15f, 2.55f, 0.92f, 0.86f, 0.76f, THATCH, TIMBER)
        // Stacked felled oak logs beside sawmill
        for (row in 0..1) {
            for (k in 0 until (3 - row)) {
                mb.addCylinder(lx + 2.15f, ly + 0.16f + row * 0.28f, lz - 0.5f + k * 0.32f + row * 0.16f, 0.14f, 0.14f, 1.55f, 6, 0.64f, 0.48f, 0.32f, TIMBER)
            }
        }
        // Traditional medieval earth-covered charcoal mound (숯가마) emitting thin grey smoke
        val cx = 8.4f; val cz = -30.6f
        val cy = AnnoTerrain.heightAt(cx, cz)
        mb.addDome(cx, cy, cz, 1.35f, 1.15f, 3, 8, 0.38f, 0.34f, 0.28f, TIMBER)
        smoke.add(SmokeSource(cx, cy + 1.25f, cz, 0.80f))
        shadowMb.addSoftShadowDisc(lx - 0.45f, ly, lz + 0.2f, 2.1f)
    }

    /**
     * Northwest Foothill Landmark: Authentic Medieval Stone Castle Keep & Crenellated Curtain Walls
     * with 4 Corner Turrets, Arched Portcullis Gatehouse & Royal Crimson-and-Gold Banners!
     */
    private fun buildMedievalCastleFortress(
        mb: AnnoMeshBuilder,
        shadowMb: AnnoMeshBuilder,
        smoke: MutableList<SmokeSource>
    ) {
        val cx = -14.2f; val cz = -10.8f
        val cy = AnnoTerrain.heightAt(cx, cz)

        // Stone Castle Curtain Wall Enclosure (11.2u x 6.4u) with crenellated merlons!
        val hw = 5.4f; val hd = 3.1f
        val wallH = 2.05f
        mb.addBox(cx, cy, cz - hd, hw * 2f, wallH, 0.68f, 0.86f, 0.83f, 0.77f, CASTLE_STONE)
        mb.addBox(cx - hw, cy, cz, 0.68f, wallH, hd * 2f, 0.84f, 0.81f, 0.75f, CASTLE_STONE)
        mb.addBox(cx + hw, cy, cz, 0.68f, wallH, hd * 2f, 0.86f, 0.83f, 0.77f, CASTLE_STONE)
        // Front south wall split by fortified Gatehouse arch
        mb.addBox(cx - 3.3f, cy, cz + hd, 4.2f, wallH, 0.68f, 0.86f, 0.83f, 0.77f, CASTLE_STONE)
        mb.addBox(cx + 3.3f, cy, cz + hd, 4.2f, wallH, 0.68f, 0.86f, 0.83f, 0.77f, CASTLE_STONE)

        // Battlement merlons along front & back walls
        var mx = cx - hw + 0.6f
        while (mx <= cx + hw - 0.6f) {
            mb.addBox(mx, cy + wallH, cz - hd, 0.48f, 0.34f, 0.72f, 0.84f, 0.81f, 0.75f, CASTLE_STONE)
            if (abs(mx - cx) > 1.2f) {
                mb.addBox(mx, cy + wallH, cz + hd, 0.48f, 0.34f, 0.72f, 0.84f, 0.81f, 0.75f, CASTLE_STONE)
            }
            mx += 1.05f
        }

        // 4 Round Corner Stone Watchtowers with Pointed Conical Medieval Roofs & Banners!
        val corners = arrayOf(
            cx - hw to cz - hd,
            cx + hw to cz - hd,
            cx - hw to cz + hd,
            cx + hw to cz + hd
        )
        corners.forEachIndexed { idx, (tx, tz) ->
            val ty = AnnoTerrain.heightAt(tx, tz)
            val tH = if (idx < 2) 3.45f else 3.05f
            mb.addCylinder(tx, ty, tz, 0.96f, 0.88f, tH, 9, 0.86f, 0.83f, 0.77f, CASTLE_STONE)
            mb.addCylinder(tx, ty + tH - 0.2f, tz, 1.04f, 1.04f, 0.36f, 9, 0.78f, 0.74f, 0.68f, CASTLE_STONE)
            mb.addCone(tx, ty + tH + 0.14f, tz, 1.12f, 1.55f, 9, 0.74f, 0.70f, 0.68f, SHINGLE)
            // Royal crimson pennant on flagpole
            mb.addCylinder(tx, ty + tH + 1.55f, tz, 0.03f, 0.03f, 0.85f, 4, 0.62f, 0.56f, 0.44f, TIMBER)
            mb.addBox(tx + 0.28f, ty + tH + 2.02f, tz, 0.56f, 0.30f, 0.05f, 0.78f, 0.18f, 0.16f, CLAY_TILE)
            shadowMb.addSoftShadowDisc(tx - 0.55f, ty, tz + 0.3f, 1.5f)
        }

        // Fortified South Gatehouse Towers + Dark Oak Portcullis Arch
        mb.addBox(cx - 1.15f, cy, cz + hd, 1.05f, 2.95f, 1.25f, 0.88f, 0.85f, 0.79f, CASTLE_STONE)
        mb.addBox(cx + 1.15f, cy, cz + hd, 1.05f, 2.95f, 1.25f, 0.88f, 0.85f, 0.79f, CASTLE_STONE)
        mb.addBox(cx, cy + 1.45f, cz + hd, 1.45f, 1.35f, 1.15f, 0.88f, 0.85f, 0.79f, CASTLE_STONE)
        mb.addBox(cx, cy, cz + hd + 0.06f, 1.25f, 1.48f, 0.14f, 0.30f, 0.22f, 0.16f, TIMBER) // dark portcullis arch

        // Towering Central Royal Stone Keep (왕궁 대돈대) inside the bailey!
        mb.addBox(cx, cy, cz - 0.35f, 4.65f, 3.85f, 3.35f, 0.90f, 0.87f, 0.81f, CASTLE_STONE)
        // Upper stone parapet & royal terracotta pitched roof + tall keep donjon spire!
        mb.addBox(cx, cy + 3.80f, cz - 0.35f, 4.88f, 0.40f, 3.58f, 0.82f, 0.79f, 0.73f, CASTLE_STONE)
        mb.addHipRoof(cx, cy + 4.18f, cz - 0.35f, 4.95f, 1.68f, 3.65f, 0.86f, 0.62f, 0.48f, CLAY_TILE)
        // Tall Keep Belfry Turret + Royal Gold-Trimmed Crimson Banner
        mb.addBox(cx - 1.35f, cy + 3.85f, cz - 0.65f, 1.55f, 1.95f, 1.55f, 0.88f, 0.85f, 0.79f, CASTLE_STONE)
        mb.addCone(cx - 1.35f, cy + 5.78f, cz - 0.65f, 1.15f, 1.85f, 6, 0.82f, 0.56f, 0.42f, CLAY_TILE)
        mb.addCylinder(cx - 1.35f, cy + 7.55f, cz - 0.65f, 0.04f, 0.04f, 1.05f, 4, 0.84f, 0.72f, 0.32f, WHEAT)
        mb.addBox(cx - 0.95f, cy + 8.15f, cz - 0.65f, 0.78f, 0.42f, 0.06f, 0.80f, 0.16f, 0.14f, CLAY_TILE)

        shadowMb.addSoftShadowDisc(cx - 1.2f, cy, cz + 0.5f, 5.2f)
        smoke.add(SmokeSource(cx + 1.4f, cy + 5.85f, cz - 0.5f, 0.75f))
    }

    /** Defensive Medieval Stone Town Wall & Timber Watchtowers lining the northern riverbank edge! */
    private fun buildMedievalTownWalls(mb: AnnoMeshBuilder, shadowMb: AnnoMeshBuilder) {
        val zWall = -15.6f
        val y = AnnoTerrain.CITY_BASE_Y
        // Wall spans from castle east edge (-8.4) to river bridge gate (10.3), and from (13.3) to (46.0)
        val segments = arrayOf(-8.4f to 10.2f, 13.4f to 46.5f)
        for ((xStart, xEnd) in segments) {
            val mid = (xStart + xEnd) * 0.5f
            val len = xEnd - xStart
            mb.addBox(mid, y, zWall, len, 1.45f, 0.52f, 0.84f, 0.81f, 0.74f, CASTLE_STONE)
            // Crenellations along wall top
            var cx = xStart + 0.5f
            while (cx < xEnd - 0.4f) {
                mb.addBox(cx, y + 1.44f, zWall, 0.42f, 0.28f, 0.56f, 0.80f, 0.77f, 0.70f, CASTLE_STONE)
                cx += 1.05f
            }
        }
        // Arched Stone North Town Gate flanking the river bridge road (x = 11.8)!
        for (gx in floatArrayOf(10.3f, 13.3f)) {
            mb.addBox(gx, y, zWall, 1.35f, 2.55f, 1.35f, 0.86f, 0.83f, 0.76f, CASTLE_STONE)
            mb.addHipRoof(gx, y + 2.54f, zWall, 1.62f, 0.95f, 1.62f, 0.76f, 0.70f, 0.64f, SHINGLE)
            shadowMb.addSoftShadowDisc(gx - 0.4f, y, zWall + 0.25f, 1.25f)
        }
        mb.addBox(11.8f, y + 1.48f, zWall, 2.2f, 0.85f, 1.12f, 0.84f, 0.81f, 0.74f, CASTLE_STONE)

        // Periodic Medieval Stone-and-Timber Watchtowers along the north wall
        for (tx in floatArrayOf(-2.0f, 22.5f, 34.5f, 46.0f)) {
            mb.addBox(tx, y, zWall, 1.45f, 2.15f, 1.45f, 0.84f, 0.81f, 0.74f, CASTLE_STONE)
            mb.addBox(tx, y + 2.12f, zWall, 1.68f, 0.78f, 1.68f, 0.82f, 0.72f, 0.58f, TIMBER) // overhanging timber hoarding!
            mb.addCone(tx, y + 2.88f, zWall, 1.25f, 1.15f, 4, 0.80f, 0.64f, 0.52f, CLAY_TILE)
            shadowMb.addSoftShadowDisc(tx - 0.45f, y, zWall + 0.25f, 1.35f)
        }
    }

    /**
     * Populates the medieval settlement matching the screenshot's rich high-density silhouette:
     * - Outer/Left & North Blocks -> Weathered Golden-Brown Straw-Thatched Peasant Cottages (초가집)
     * - Central & Lower-Right Blocks -> Medieval Fachwerk Half-Timbered Burgher Houses (적갈색 기와 & 흑갈색 널지붕)
     */
    private fun buildMedievalTownBlocks(
        mb: AnnoMeshBuilder,
        shadowMb: AnnoMeshBuilder,
        smoke: MutableList<SmokeSource>
    ) {
        data class BlockDef(val xMin: Float, val xMax: Float, val zMin: Float, val zMax: Float, val isBurgher: Boolean, val seed: Int)

        val blocks = listOf(
            // === TOP NORTH ROW (z: -13.5..-7.4): Medieval Peasant Thatched Cottages inside North Wall ===
            BlockDef(-1.0f, 7.8f, -13.5f, -7.4f, isBurgher = false, seed = 101),
            BlockDef(9.8f, 18.6f, -13.5f, -7.4f, isBurgher = false, seed = 102),
            BlockDef(20.6f, 29.4f, -13.5f, -7.4f, isBurgher = false, seed = 103),
            BlockDef(31.4f, 40.2f, -13.5f, -7.4f, isBurgher = false, seed = 104),
            BlockDef(42.2f, 49.5f, -13.5f, -7.4f, isBurgher = false, seed = 105),

            // === MIDDLE-UPPER ROW (z: -5.4..+0.4) ===
            BlockDef(-22.6f, -13.8f, -5.4f, 0.4f, isBurgher = false, seed = 201),
            BlockDef(-11.8f, -3.0f, -5.4f, 0.4f, isBurgher = false, seed = 202),
            BlockDef(-1.0f, 7.8f, -5.4f, 0.4f, isBurgher = true, seed = 203),
            BlockDef(9.8f, 18.6f, -5.4f, 0.4f, isBurgher = true, seed = 204),
            BlockDef(20.6f, 29.4f, -5.4f, 0.4f, isBurgher = true, seed = 205),
            BlockDef(37.0f, 48.0f, -5.4f, 0.4f, isBurgher = false, seed = 206),

            // === MIDDLE-LOWER ROW (z: +2.4..+8.0) ===
            BlockDef(-22.6f, -13.8f, 2.4f, 8.0f, isBurgher = false, seed = 301),
            BlockDef(-11.8f, -3.0f, 2.4f, 8.0f, isBurgher = true, seed = 302),
            BlockDef(-1.0f, 7.8f, 2.4f, 8.0f, isBurgher = true, seed = 303),
            BlockDef(9.8f, 18.6f, 2.4f, 8.0f, isBurgher = true, seed = 304),
            BlockDef(20.6f, 29.4f, 2.4f, 8.0f, isBurgher = true, seed = 305),
            BlockDef(31.4f, 40.2f, 2.4f, 8.0f, isBurgher = true, seed = 306),
            BlockDef(42.2f, 49.5f, 2.4f, 8.0f, isBurgher = true, seed = 307),

            // === LOWER-RIGHT BURGHER BLOCKS flanking the Medieval Market Square (z: +10.0..+16.0) ===
            BlockDef(16.6f, 20.0f, 10.0f, 16.0f, isBurgher = true, seed = 401),
            BlockDef(31.4f, 40.2f, 10.0f, 16.0f, isBurgher = true, seed = 402),
            BlockDef(42.2f, 49.5f, 10.0f, 16.0f, isBurgher = true, seed = 403)
        )

        var houseCounter = 0
        for (blk in blocks) {
            val cols = ((blk.xMax - blk.xMin) / 2.25f).toInt().coerceIn(2, 5)
            val rows = 2
            val cellW = (blk.xMax - blk.xMin) / cols
            val cellD = (blk.zMax - blk.zMin) / rows

            for (rIdx in 0 until rows) {
                for (cIdx in 0 until cols) {
                    val h1 = hash01(blk.seed * 73 + houseCounter * 31)
                    val h2 = hash01(blk.seed * 97 + houseCounter * 53)
                    // Subtle organic medieval setback jitter so cottages feel hand-built, never factory-stamped!
                    val jx = (h1 - 0.5f) * 0.24f
                    val jz = (h2 - 0.5f) * 0.20f
                    val hx = blk.xMin + (cIdx + 0.5f) * cellW + jx
                    val hz = blk.zMin + (rIdx + 0.5f) * cellD + jz
                    val hy = AnnoTerrain.heightAt(hx, hz)

                    if (h1 > 0.90f && cIdx > 0 && cIdx < cols - 1) {
                        addBroadleafTree(mb, shadowMb, hx, hy, hz, 0.62f + h2 * 0.24f, isAutumn = (houseCounter % 11 == 0))
                        houseCounter++
                        continue
                    }

                    val roofStyle = (houseCounter + cIdx + rIdx) % 3
                    if (blk.isBurgher) {
                        addMedievalBurgherHouse(mb, shadowMb, hx, hy, hz, cellW * 0.78f, cellD * 0.76f, houseCounter, roofStyle)
                        if (houseCounter % 10 == 0 && smoke.size < 22) {
                            smoke.add(SmokeSource(hx + 0.3f, hy + 3.25f, hz - 0.2f, 0.45f))
                        }
                    } else {
                        addMedievalPeasantCottage(mb, shadowMb, hx, hy, hz, cellW * 0.74f, cellD * 0.70f, houseCounter, roofStyle)
                    }
                    houseCounter++
                }
            }
        }
    }

    /** Authentic Medieval Peasant Cottage: thick golden-brown straw thatch roof, wattle-and-daub oak walls, wood stack! */
    private fun addMedievalPeasantCottage(
        mb: AnnoMeshBuilder,
        shadowMb: AnnoMeshBuilder,
        x: Float, y: Float, z: Float,
        w: Float, d: Float,
        variant: Int,
        roofStyle: Int
    ) {
        val h1 = hash01(variant * 41 + 7)
        val wallH = 0.80f + h1 * 0.22f
        val roofH = 0.92f + (variant % 3) * 0.12f // steeper medieval pitched thatch!
        val rw = if (roofStyle == 1) d * 0.94f else w
        val rd = if (roofStyle == 1) w * 0.94f else d

        mb.addBox(x, y, z, rw + 0.06f, 0.14f, rd + 0.06f, 0.74f, 0.70f, 0.64f, CASTLE_STONE)
        mb.addBox(x, y + 0.14f, z, rw, wallH, rd, 0.94f, 0.90f, 0.82f, DAUB_WALL)

        // Thick overhanging golden-brown straw thatch roof
        val tint = 0.90f + (variant % 4) * 0.04f
        when (roofStyle % 3) {
            0 -> mb.addGableRoofX(x, y + 0.14f + wallH, z, rw + 0.30f, roofH, rd + 0.30f, tint, tint * 0.96f, tint * 0.88f, THATCH, DAUB_WALL)
            1 -> mb.addGableRoofZ(x, y + 0.14f + wallH, z, rw + 0.30f, roofH, rd + 0.30f, tint, tint * 0.96f, tint * 0.88f, THATCH, DAUB_WALL)
            else -> mb.addHipRoof(x, y + 0.14f + wallH, z, rw + 0.30f, roofH, rd + 0.30f, tint, tint * 0.96f, tint * 0.88f, THATCH)
        }
        // Rough stone chimney & rustic backyard woodpile/wattle fence
        mb.addBox(x + rw * 0.25f, y + wallH + 0.35f, z - rd * 0.14f, 0.22f, roofH * 0.88f, 0.22f, 0.76f, 0.72f, 0.66f, CASTLE_STONE)
        if (variant % 3 == 0) {
            mb.addBox(x - rw * 0.56f, y + 0.02f, z + rd * 0.15f, 0.44f, 0.42f, 0.46f, 0.72f, 0.56f, 0.38f, TIMBER)
        }
        shadowMb.addSoftShadowDisc(x - 0.32f, y, z + 0.16f, max(rw, rd) * 0.72f)
    }

    /** Authentic Medieval Half-Timbered Burgher House: stone base + overhanging Fachwerk upper floor + steep wood-shingle/clay-tile roof! */
    private fun addMedievalBurgherHouse(
        mb: AnnoMeshBuilder,
        shadowMb: AnnoMeshBuilder,
        x: Float, y: Float, z: Float,
        w: Float, d: Float,
        variant: Int,
        roofStyle: Int
    ) {
        val h1 = hash01(variant * 67 + 13)
        val isTall = h1 > 0.36f
        val groundH = 0.78f
        val upperH = if (isTall) 0.92f else 0.66f
        val roofH = if (isTall) 1.18f else 0.98f // steep Gothic medieval roofline!
        val rw = if (roofStyle == 1) d * 0.96f else w
        val rd = if (roofStyle == 1) w * 0.96f else d

        // Medieval stone ground floor + jettiyed overhanging Fachwerk timber upper story!
        mb.addBox(x, y, z, rw, groundH, rd, 0.84f, 0.81f, 0.75f, CASTLE_STONE)
        val wallTint = 0.92f + (variant % 4) * 0.03f
        mb.addBox(x, y + groundH, z, rw + 0.14f, upperH, rd + 0.14f, wallTint, wallTint * 0.96f, wallTint * 0.90f, FACHWERK)

        // Authentic Medieval Roof Mix: dark weathered oak wood shingles, charcoal slate, and aged terracotta clay tiles!
        val (rr, rg, rb, rTile) = when (variant % 5) {
            0 -> RoofStyle(0.84f, 0.80f, 0.76f, SHINGLE)   // dark weathered oak shingle
            1 -> RoofStyle(0.76f, 0.74f, 0.74f, SHINGLE)   // charcoal medieval wood/slate
            2 -> RoofStyle(0.88f, 0.72f, 0.62f, CLAY_TILE) // warm aged medieval clay tile
            3 -> RoofStyle(0.78f, 0.68f, 0.60f, SHINGLE)   // chestnut dark shingle
            else -> RoofStyle(0.82f, 0.64f, 0.54f, CLAY_TILE) // deep russet clay tile
        }
        val wallTop = y + groundH + upperH
        when (roofStyle % 3) {
            0 -> mb.addGableRoofX(x, wallTop, z, rw + 0.34f, roofH, rd + 0.34f, rr, rg, rb, rTile, FACHWERK)
            1 -> mb.addGableRoofZ(x, wallTop, z, rw + 0.34f, roofH, rd + 0.34f, rr, rg, rb, rTile, FACHWERK)
            else -> mb.addHipRoof(x, wallTop, z, rw + 0.34f, roofH, rd + 0.34f, rr, rg, rb, rTile)
        }
        // Steep medieval dormer & stone hearth chimney
        mb.addBox(x, wallTop + 0.18f, z + rd * 0.34f, rw * 0.30f, 0.44f, 0.40f, 0.92f, 0.88f, 0.80f, DAUB_WALL)
        mb.addGableRoofZ(x, wallTop + 0.60f, z + rd * 0.34f, rw * 0.36f, 0.28f, 0.48f, rr, rg, rb, rTile, DAUB_WALL)
        mb.addBox(x + rw * 0.28f, wallTop + 0.18f, z - rd * 0.16f, 0.24f, roofH + 0.34f, 0.24f, 0.80f, 0.76f, 0.70f, CASTLE_STONE)

        shadowMb.addSoftShadowDisc(x - 0.38f, y, z + 0.20f, max(rw, rd) * 0.76f)
    }

    private data class RoofStyle(val r: Float, val g: Float, val b: Float, val tile: AnnoTextures.Tile)

    /** Right-center Grand Medieval Stone Abbey & Towering Gothic Bell Spire! */
    private fun buildMedievalAbbey(mb: AnnoMeshBuilder, shadowMb: AnnoMeshBuilder, cx: Float, cz: Float) {
        val y = AnnoTerrain.heightAt(cx, cz)
        mb.addBox(cx, y - 0.04f, cz, 7.6f, 0.12f, 6.2f, 0.86f, 0.82f, 0.74f, COBBLE)
        // Buttressed Romanesque-Gothic Stone Nave
        mb.addBox(cx + 0.6f, y + 0.08f, cz, 5.0f, 3.0f, 3.0f, 0.92f, 0.89f, 0.83f, ABBEY_STONE)
        for (bx in floatArrayOf(-1.2f, 0.6f, 2.4f)) {
            mb.addBox(cx + bx, y + 0.08f, cz + 1.62f, 0.36f, 2.35f, 0.36f, 0.84f, 0.80f, 0.74f, CASTLE_STONE)
            mb.addBox(cx + bx, y + 0.08f, cz - 1.62f, 0.36f, 2.35f, 0.36f, 0.84f, 0.80f, 0.74f, CASTLE_STONE)
        }
        mb.addGableRoofX(cx + 0.6f, y + 3.06f, cz, 5.3f, 2.0f, 3.35f, 0.72f, 0.70f, 0.72f, SHINGLE, ABBEY_STONE)
        // Cross Transept
        mb.addBox(cx + 0.8f, y + 0.08f, cz, 2.2f, 2.85f, 4.8f, 0.90f, 0.87f, 0.81f, ABBEY_STONE)
        mb.addGableRoofZ(cx + 0.8f, y + 2.92f, cz, 2.5f, 1.75f, 5.1f, 0.72f, 0.70f, 0.72f, SHINGLE, ABBEY_STONE)
        // Square Stone Belfry Tower + Steep Medieval Timber-and-Slate Spire!
        val tx = cx - 2.05f
        mb.addBox(tx, y + 0.08f, cz, 2.05f, 5.65f, 2.05f, 0.90f, 0.87f, 0.81f, ABBEY_STONE)
        mb.addBox(tx, y + 5.70f, cz, 2.25f, 0.36f, 2.25f, 0.82f, 0.79f, 0.73f, CASTLE_STONE)
        mb.addCone(tx, y + 6.04f, cz, 1.15f, 4.85f, 6, 0.64f, 0.64f, 0.68f, SHINGLE)
        // Golden abbey spire cross
        mb.addBox(tx, y + 10.85f, cz, 0.10f, 0.65f, 0.10f, 0.90f, 0.76f, 0.32f, WHEAT)
        mb.addBox(tx, y + 11.20f, cz, 0.42f, 0.10f, 0.10f, 0.90f, 0.76f, 0.32f, WHEAT)
        shadowMb.addSoftShadowDisc(cx - 1.1f, y + 0.06f, cz + 0.4f, 4.4f)
    }

    /** Lower-right Medieval Market Square: Timber Guild Hall, Stone Well, Colorful Medieval Canvas Tents & Carts! */
    private fun buildMedievalMarketSquare(mb: AnnoMeshBuilder, shadowMb: AnnoMeshBuilder, cx: Float, cz: Float) {
        val y = AnnoTerrain.heightAt(cx, cz)
        // Timber-Framed Medieval Merchant Guild Hall (상인 길드회관)
        mb.addBox(cx, y + 0.04f, cz - 1.3f, 5.2f, 0.24f, 2.8f, 0.80f, 0.76f, 0.70f, CASTLE_STONE)
        for (px in floatArrayOf(-2.25f, -0.75f, 0.75f, 2.25f)) {
            for (pz in floatArrayOf(-2.35f, -0.25f)) {
                mb.addBox(cx + px, y + 0.26f, cz + pz, 0.20f, 1.45f, 0.20f, 0.56f, 0.40f, 0.26f, TIMBER)
            }
        }
        mb.addBox(cx, y + 1.65f, cz - 1.3f, 5.35f, 0.95f, 2.95f, 0.94f, 0.90f, 0.82f, FACHWERK)
        mb.addHipRoof(cx, y + 2.58f, cz - 1.3f, 5.85f, 1.42f, 3.35f, 0.86f, 0.64f, 0.50f, CLAY_TILE)
        shadowMb.addSoftShadowDisc(cx - 0.6f, y, cz - 1.1f, 3.4f)

        // Stone Medieval Village Well with Wooden Bucket Roof in center of square
        mb.addCylinder(cx, y + 0.04f, cz + 1.35f, 0.62f, 0.58f, 0.55f, 9, 0.82f, 0.79f, 0.73f, CASTLE_STONE)
        mb.addBox(cx - 0.52f, y + 0.55f, cz + 1.35f, 0.10f, 0.95f, 0.10f, 0.54f, 0.38f, 0.24f, TIMBER)
        mb.addBox(cx + 0.52f, y + 0.55f, cz + 1.35f, 0.10f, 0.95f, 0.10f, 0.54f, 0.38f, 0.24f, TIMBER)
        mb.addGableRoofX(cx, y + 1.48f, cz + 1.35f, 1.38f, 0.52f, 1.05f, 0.82f, 0.72f, 0.60f, SHINGLE, TIMBER)

        // Medieval Heraldic Canvas Market Tents & Wooden Barrels (crimson, cobalt, saffron, raw linen)
        val tentColors = arrayOf(
            floatArrayOf(0.76f, 0.24f, 0.22f),
            floatArrayOf(0.26f, 0.42f, 0.64f),
            floatArrayOf(0.84f, 0.68f, 0.30f),
            floatArrayOf(0.88f, 0.84f, 0.74f)
        )
        val tentPositions = arrayOf(
            cx - 3.3f to cz + 1.4f, cx - 1.55f to cz + 1.6f, cx + 1.55f to cz + 1.6f, cx + 3.3f to cz + 1.4f,
            cx - 2.4f to cz + 3.2f, cx + 0.0f to cz + 3.3f, cx + 2.4f to cz + 3.2f
        )
        tentPositions.forEachIndexed { idx, (sx, sz) ->
            val sy = AnnoTerrain.heightAt(sx, sz)
            val col = tentColors[idx % tentColors.size]
            mb.addBox(sx, sy + 0.04f, sz, 1.25f, 0.46f, 0.76f, 0.64f, 0.48f, 0.32f, TIMBER)
            mb.addCone(sx, sy + 0.92f, sz, 0.92f, 0.68f, 4, col[0], col[1], col[2], DAUB_WALL)
            // Wooden oak wine barrel beside stall
            mb.addCylinder(sx + 0.72f, sy + 0.04f, sz + 0.2f, 0.18f, 0.16f, 0.38f, 6, 0.62f, 0.44f, 0.28f, TIMBER)
            shadowMb.addSoftShadowDisc(sx - 0.2f, sy, sz + 0.1f, 0.88f)
        }
    }

    /** Bottom-center Radiant Golden Wheat Sea + Conical Straw Ricks + Spinning Medieval Windmill! */
    private fun buildGoldenWheatFieldAndWindmill(
        mb: AnnoMeshBuilder,
        wheatMb: AnnoMeshBuilder,
        shadowMb: AnnoMeshBuilder,
        spinners: MutableList<SpinnerAnchor>
    ) {
        // Classic Medieval Stone-and-Timber Post Windmill (중세 풍차) anchored cleanly at the NE edge of the wheat field!
        val wx0 = 13.0f; val wz0 = 11.8f
        val wy0 = AnnoTerrain.heightAt(wx0, wz0)
        mb.addCylinder(wx0, wy0, wz0, 1.32f, 0.96f, 3.65f, 10, 0.86f, 0.82f, 0.75f, CASTLE_STONE)
        mb.addCylinder(wx0, wy0 + 3.60f, wz0, 1.06f, 0.88f, 0.72f, 10, 0.74f, 0.58f, 0.42f, TIMBER)
        mb.addCone(wx0, wy0 + 4.30f, wz0, 1.18f, 1.48f, 10, 0.82f, 0.74f, 0.64f, THATCH)
        mb.addBox(wx0, wy0, wz0 + 1.22f, 0.62f, 1.08f, 0.22f, 0.56f, 0.40f, 0.26f, TIMBER)
        shadowMb.addSoftShadowDisc(wx0 - 0.65f, wy0, wz0 + 0.35f, 2.2f)
        spinners.add(SpinnerAnchor(wx0, wy0 + 3.92f, wz0 + 1.15f, isWaterwheel = false))

        // 17 Traditional Medieval Conical Straw Ricks (볏가리) dotted across the golden wheat!
        val haystacks = arrayOf(
            -4.2f to 12.2f, 0.5f to 12.0f, 5.2f to 12.4f, 9.4f to 12.2f,
            -2.4f to 15.6f, 3.0f to 15.2f, 8.2f to 15.8f, 12.8f to 15.6f,
            -4.6f to 19.0f, 1.2f to 18.6f, 6.6f to 19.2f, 11.4f to 18.8f,
            -1.8f to 22.4f, 3.8f to 22.8f, 9.2f to 22.2f, 13.0f to 23.0f,
            -4.5f to 24.0f
        )
        haystacks.forEachIndexed { i, (hx, hz) ->
            val hy = AnnoTerrain.heightAt(hx, hz)
            val sc = 0.85f + (i % 4) * 0.10f
            mb.addCylinder(hx, hy, hz, 0.52f * sc, 0.44f * sc, 0.45f * sc, 7, 0.94f, 0.84f, 0.56f, WHEAT)
            mb.addCone(hx, hy + 0.44f * sc, hz, 0.56f * sc, 0.64f * sc, 7, 0.98f, 0.88f, 0.62f, WHEAT)
            shadowMb.addSoftShadowDisc(hx - 0.36f * sc, hy, hz + 0.18f * sc, 0.72f * sc)
        }

        // Dense 3D swaying golden wheat stalks
        var wx = -5.8f
        var idx = 0
        while (wx <= 14.3f) {
            var wz = 10.5f
            while (wz <= 25.1f) {
                if (hypot((wx - wx0).toDouble(), (wz - wz0).toDouble()) < 2.2) {
                    wz += 1.45f
                    idx++
                    continue
                }
                val h = hash01(idx * 47 + 19)
                val wy = AnnoTerrain.heightAt(wx, wz)
                val jx = wx + (h - 0.5f) * 0.45f
                val jz = wz + (hash01(idx * 83 + 5) - 0.5f) * 0.45f
                val stalkH = 0.56f + h * 0.24f
                val r = 0.96f - (idx % 3) * 0.04f
                val g = 0.88f - (idx % 3) * 0.05f
                val b = 0.52f + (idx % 2) * 0.06f
                wheatMb.addQuad(
                    jx - 0.56f, wy + 0.02f, jz,
                    jx + 0.56f, wy + 0.02f, jz,
                    jx + 0.50f, wy + stalkH, jz + 0.10f,
                    jx - 0.50f, wy + stalkH, jz + 0.10f,
                    r, g, b, WHEAT
                )
                wheatMb.addQuad(
                    jx, wy + 0.02f, jz - 0.56f,
                    jx, wy + 0.02f, jz + 0.56f,
                    jx + 0.10f, wy + stalkH, jz + 0.50f,
                    jx + 0.10f, wy + stalkH, jz - 0.50f,
                    r * 0.92f, g * 0.92f, b * 0.92f, WHEAT
                )
                wz += 1.45f
                idx++
            }
            wx += 1.45f
        }
    }

    /** Bottom-left Two Stacked Rustic Medieval Split-Rail Timber Sheep Pastures + Thatched Sheepfolds + Grazing Sheep! */
    private fun buildMedievalSheepPastures(
        mb: AnnoMeshBuilder,
        shadowMb: AnnoMeshBuilder,
        smoke: MutableList<SmokeSource>
    ) {
        val paddocks = arrayOf(
            floatArrayOf(-17.2f, -8.3f, 10.3f, 16.8f),
            floatArrayOf(-17.2f, -8.3f, 17.5f, 24.0f)
        )
        paddocks.forEachIndexed { pIdx, p ->
            val x0 = p[0]; val x1 = p[1]; val z0 = p[2]; val z1 = p[3]
            val y = AnnoTerrain.heightAt((x0 + x1) * 0.5f, (z0 + z1) * 0.5f)

            // Rustic Medieval Weathered Split-Rail Oak Timber Paddock Fences (warm bleached timber!)
            addMedievalTimberFence(mb, x0, z0, x1, z0)
            addMedievalTimberFence(mb, x1, z0, x1, z1)
            addMedievalTimberFence(mb, x1, z1, x0, z1)
            addMedievalTimberFence(mb, x0, z1, x0, z0)

            // Medieval Thatched Timber Sheepfold Barn anchored along the right side of each paddock
            val bx = x1 - 1.55f
            val bz = (z0 + z1) * 0.5f - 0.4f
            val by = AnnoTerrain.heightAt(bx, bz)
            mb.addBox(bx, by, bz, 2.35f, 0.24f, 1.95f, 0.78f, 0.74f, 0.68f, CASTLE_STONE)
            mb.addBox(bx, by + 0.22f, bz, 2.25f, 1.12f, 1.85f, 0.78f, 0.64f, 0.48f, TIMBER)
            mb.addGableRoofX(bx, by + 1.32f, bz, 2.68f, 1.15f, 2.22f, 0.90f, 0.84f, 0.72f, THATCH, TIMBER)
            shadowMb.addSoftShadowDisc(bx - 0.48f, by, bz + 0.24f, 1.75f)
            if (pIdx == 0) smoke.add(SmokeSource(bx + 0.4f, by + 2.45f, bz - 0.2f, 0.40f))

            // Stone watering trough
            val tx = x1 - 3.6f; val tz = z0 + 1.6f
            mb.addCylinder(tx, y, tz, 0.52f, 0.48f, 0.26f, 8, 0.78f, 0.75f, 0.69f, CASTLE_STONE)

            // Plump grazing white sheep flocks
            for (s in 0 until 10) {
                val h1 = hash01(pIdx * 131 + s * 37 + 9)
                val h2 = hash01(pIdx * 197 + s * 59 + 17)
                val sx = x0 + 0.85f + h1 * ((x1 - x0) - 3.8f)
                val sz = z0 + 0.85f + h2 * ((z1 - z0) - 1.7f)
                val sy = AnnoTerrain.heightAt(sx, sz)
                mb.addDome(sx, sy + 0.14f, sz, 0.28f, 0.26f, 2, 6, 0.94f, 0.92f, 0.86f, DAUB_WALL)
                mb.addBox(sx + 0.24f, sy + 0.18f, sz, 0.14f, 0.14f, 0.14f, 0.24f, 0.22f, 0.20f, SHINGLE)
                shadowMb.addSoftShadowDisc(sx - 0.10f, sy, sz + 0.06f, 0.30f)
            }
        }
    }

    private fun addMedievalTimberFence(mb: AnnoMeshBuilder, ax: Float, az: Float, bx: Float, bz: Float) {
        val len = hypot((bx - ax).toDouble(), (bz - az).toDouble()).toFloat()
        val steps = max(2, (len / 1.45f).toInt())
        for (i in 0 until steps) {
            val t0 = i.toFloat() / steps
            val t1 = (i + 1).toFloat() / steps
            val mx = ax + (bx - ax) * (t0 + t1) * 0.5f
            val mz = az + (bz - az) * (t0 + t1) * 0.5f
            val my = AnnoTerrain.heightAt(mx, mz)
            val px = ax + (bx - ax) * t0
            val pz = az + (bz - az) * t0
            val py = AnnoTerrain.heightAt(px, pz)
            mb.addBox(px, py, pz, 0.12f, 0.58f, 0.12f, 0.72f, 0.58f, 0.42f, TIMBER)
            val segW = if (abs(bx - ax) > abs(bz - az)) (len / steps) else 0.09f
            val segD = if (abs(bz - az) > abs(bx - ax)) (len / steps) else 0.09f
            mb.addBox(mx, my + 0.24f, mz, segW, 0.08f, segD, 0.80f, 0.68f, 0.50f, TIMBER)
            mb.addBox(mx, my + 0.44f, mz, segW, 0.08f, segD, 0.82f, 0.70f, 0.52f, TIMBER)
        }
    }

    private fun buildPlowedCropField(mb: AnnoMeshBuilder) {
        var px = 26.0f
        var idx = 0
        while (px <= 45.2f) {
            var pz = 19.6f
            while (pz <= 34.4f) {
                val py = AnnoTerrain.heightAt(px, pz)
                mb.addBox(px, py, pz, 0.46f, 0.12f, 1.55f, 0.44f, 0.35f, 0.24f, TIMBER)
                val gr = 0.30f + (idx % 3) * 0.04f
                val gg = 0.44f + (idx % 4) * 0.03f
                val gb = 0.20f
                mb.addDome(px, py + 0.10f, pz - 0.42f, 0.22f, 0.22f, 2, 5, gr, gg, gb, FOLIAGE)
                mb.addDome(px, py + 0.10f, pz + 0.42f, 0.22f, 0.20f, 2, 5, gr * 0.96f, gg * 1.04f, gb, FOLIAGE)
                pz += 1.75f
                idx++
            }
            px += 1.38f
        }
    }

    private fun buildWoodlandsAndPines(mb: AnnoMeshBuilder, shadowMb: AnnoMeshBuilder) {
        val mountainPines = arrayOf(
            -38.5f to -14.2f, -35.8f to -15.4f, -33.2f to -13.6f, -30.5f to -16.8f, -27.8f to -15.2f,
            -25.6f to -18.4f, -23.0f to -19.2f, -20.8f to -20.6f, -18.5f to -21.8f, -15.6f to -22.2f,
            -34.4f to -8.4f, -31.8f to -9.6f, -36.2f to -6.8f, -29.4f to -7.2f, -32.6f to -4.8f,
            -35.0f to -3.6f, -28.0f to -10.4f, -26.2f to -12.6f, -29.8f to -13.0f, -39.5f to -11.0f,
            -42.0f to -8.5f, -37.8f to -4.2f, -33.8f to -1.8f, -31.2f to -2.6f, -27.4f to -6.2f
        )
        mountainPines.forEachIndexed { i, (px, pz) ->
            val py = AnnoTerrain.heightAt(px, pz)
            val sc = 0.88f + hash01(i * 53 + 11) * 0.56f
            addConiferPine(mb, shadowMb, px, py, pz, sc)
        }

        for (i in 0 until 78) {
            val h1 = hash01(i * 79 + 31)
            val h2 = hash01(i * 113 + 47)
            val tx = 14.5f + h1 * 42.0f
            val tz = -42.0f + h2 * 25.5f
            val rz = AnnoTerrain.riverCenterZ(tx)
            if (abs(tz - rz) < AnnoTerrain.riverHalfWidth(tx) + 1.2f) continue
            if (tz > -16.5f) continue
            val ty = AnnoTerrain.heightAt(tx, tz)
            if (ty < AnnoTerrain.WATER_LEVEL + 0.35f) continue
            val sc = 0.85f + hash01(i * 37) * 0.58f
            if (i % 4 == 0) addConiferPine(mb, shadowMb, tx, ty, tz, sc)
            else addBroadleafTree(mb, shadowMb, tx, ty, tz, sc, isAutumn = (i % 13 == 0))
        }

        for (i in 0 until 62) {
            val h1 = hash01(i * 101 + 7)
            val h2 = hash01(i * 149 + 23)
            val tx = -48.0f + h1 * 28.0f
            val tz = 11.2f + h2 * 23.0f
            val ty = AnnoTerrain.heightAt(tx, tz)
            val sc = 0.92f + hash01(i * 61) * 0.58f
            if (i % 3 == 0) addConiferPine(mb, shadowMb, tx, ty, tz, sc)
            else addBroadleafTree(mb, shadowMb, tx, ty, tz, sc, isAutumn = (i % 11 == 0))
        }

        val millTrees = arrayOf(-5.5f to -30.5f, -3.2f to -27.5f, -8.0f to -28.2f, 13.8f to -29.8f, 16.5f to -33.2f)
        millTrees.forEachIndexed { i, (tx, tz) ->
            addBroadleafTree(mb, shadowMb, tx, AnnoTerrain.heightAt(tx, tz), tz, 0.95f + (i % 3) * 0.15f, false)
        }
    }

    private fun addConiferPine(mb: AnnoMeshBuilder, shadowMb: AnnoMeshBuilder, x: Float, y: Float, z: Float, s: Float) {
        mb.addCylinder(x, y, z, 0.16f * s, 0.10f * s, 1.05f * s, 5, 0.42f, 0.30f, 0.20f, TIMBER)
        mb.addCone(x, y + 0.72f * s, z, 0.96f * s, 1.65f * s, 7, 0.26f, 0.42f, 0.22f, FOLIAGE)
        mb.addCone(x, y + 1.68f * s, z, 0.78f * s, 1.48f * s, 7, 0.30f, 0.46f, 0.24f, FOLIAGE)
        mb.addCone(x, y + 2.58f * s, z, 0.54f * s, 1.18f * s, 6, 0.34f, 0.50f, 0.26f, FOLIAGE)
        shadowMb.addSoftShadowDisc(x - 0.55f * s, y, z + 0.28f * s, 1.15f * s)
    }

    private fun addBroadleafTree(
        mb: AnnoMeshBuilder,
        shadowMb: AnnoMeshBuilder,
        x: Float, y: Float, z: Float,
        s: Float,
        isAutumn: Boolean
    ) {
        mb.addCylinder(x, y, z, 0.18f * s, 0.12f * s, 1.15f * s, 5, 0.44f, 0.33f, 0.22f, TIMBER)
        val r = if (isAutumn) 0.74f else 0.44f
        val g = if (isAutumn) 0.56f else 0.58f
        val b = if (isAutumn) 0.24f else 0.26f
        mb.addDome(x, y + 1.25f * s, z, 0.92f * s, 0.88f * s, 3, 7, r * 1.10f, g * 1.10f, b * 1.05f, FOLIAGE)
        mb.addDome(x - 0.50f * s, y + 0.96f * s, z + 0.30f * s, 0.70f * s, 0.66f * s, 2, 6, r * 0.88f, g * 0.90f, b * 0.88f, FOLIAGE)
        mb.addDome(x + 0.52f * s, y + 1.02f * s, z - 0.26f * s, 0.72f * s, 0.68f * s, 2, 6, r * 1.05f, g * 1.06f, b, FOLIAGE)
        mb.addDome(x + 0.18f * s, y + 0.92f * s, z + 0.50f * s, 0.64f * s, 0.60f * s, 2, 6, r * 0.92f, g * 0.94f, b * 0.92f, FOLIAGE)
        shadowMb.addSoftShadowDisc(x - 0.50f * s, y, z + 0.24f * s, 1.22f * s)
    }

    private fun buildCitizens(out: MutableList<CitizenWalker>) {
        val hStreets = floatArrayOf(-14.6f, -6.4f, 1.4f, 9.0f)
        val colors = arrayOf(
            floatArrayOf(0.76f, 0.28f, 0.24f),
            floatArrayOf(0.28f, 0.44f, 0.64f),
            floatArrayOf(0.84f, 0.72f, 0.40f),
            floatArrayOf(0.42f, 0.54f, 0.34f),
            floatArrayOf(0.74f, 0.68f, 0.58f)
        )
        var idx = 0
        for (hz in hStreets) {
            for (k in 0 until 5) {
                val c = colors[idx % colors.size]
                val xA = -22f + k * 10f
                out.add(CitizenWalker(xA, hz + (k % 2 - 0.5f) * 0.55f, xA + 18f, hz + (k % 2 - 0.5f) * 0.55f, 1.15f + (idx % 3) * 0.22f, idx * 0.73f, c[0], c[1], c[2]))
                idx++
            }
        }
        val vStreets = floatArrayOf(-12.8f, -2.0f, 8.8f, 11.8f, 19.6f, 30.4f)
        for (vx in vStreets) {
            for (k in 0 until 3) {
                val c = colors[idx % colors.size]
                val zA = if (vx == 11.8f) -30f else -13f
                val zB = if (vx == 11.8f) -14f else 11f
                out.add(CitizenWalker(vx + (k % 2 - 0.5f) * 0.45f, zA, vx + (k % 2 - 0.5f) * 0.45f, zB, 1.2f + (idx % 4) * 0.2f, idx * 1.15f, c[0], c[1], c[2]))
                idx++
            }
        }
    }

    /** Spinning wooden & cream-canvas sails for the medieval post windmill. */
    fun buildWindmillSailsMesh(): MeshData {
        val mb = AnnoMeshBuilder(256)
        // Central wooden hub
        mb.addBox(0f, -0.18f, -0.18f, 0.38f, 0.38f, 0.38f, 0.56f, 0.40f, 0.24f, TIMBER)
        // 4 radiating timber arms + linen cloth sails
        val len = 2.65f
        // Vertical spar + sails
        mb.addBox(0f, -len, -0.05f, 0.14f, len * 2f, 0.10f, 0.56f, 0.40f, 0.24f, TIMBER)
        mb.addBox(0.32f, 0.42f, -0.02f, 0.58f, len - 0.52f, 0.04f, 0.94f, 0.89f, 0.78f, DAUB_WALL)
        mb.addBox(-0.32f, -len + 0.10f, -0.02f, 0.58f, len - 0.52f, 0.04f, 0.94f, 0.89f, 0.78f, DAUB_WALL)
        // Horizontal spar + sails
        mb.addBox(0f, -0.07f, -0.05f, len * 2f, 0.14f, 0.10f, 0.56f, 0.40f, 0.24f, TIMBER)
        mb.addBox(len * 0.5f + 0.15f, -0.60f, -0.02f, len - 0.52f, 0.58f, 0.04f, 0.94f, 0.89f, 0.78f, DAUB_WALL)
        mb.addBox(-len * 0.5f - 0.15f, 0.02f, -0.02f, len - 0.52f, 0.58f, 0.04f, 0.94f, 0.89f, 0.78f, DAUB_WALL)
        return mb.build()
    }

    /** Spinning medieval timber waterwheel paddles for the riverbank grain mill. */
    fun buildWaterwheelMesh(): MeshData {
        val mb = AnnoMeshBuilder(256)
        mb.addBox(0f, -0.14f, -0.22f, 0.28f, 0.28f, 0.44f, 0.50f, 0.36f, 0.22f, TIMBER)
        for (i in 0 until 8) {
            val a = i * (PI.toFloat() * 0.25f)
            val px = cos(a) * 0.95f
            val py = sin(a) * 0.95f
            mb.addBox(px, py - 0.12f, -0.20f, 0.30f, 0.24f, 0.42f, 0.58f, 0.42f, 0.26f, TIMBER)
        }
        return mb.build()
    }
}
