package com.example.anno3d

import com.example.anno3d.WorldBotanicalSpeciesBuilder.FlowerSpecies
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class WorldFlowerMeadowsData(
    val matChunks: List<WorldMatChunk>,
    val shadowVerts: FloatArray,
    val waterVerts: FloatArray
)

data class PollinatorActor(
    val isBee: Boolean,
    val localCx: Float,
    val localCz: Float,
    val orbitRx: Float,
    val orbitRz: Float,
    val orbitFreq: Float,
    val phase: Float,
    val baseAlt: Float,
    val scale: Float,
    val tintR: Float,
    val tintG: Float,
    val tintB: Float,
    val forageTargetDx: Float = 0f,
    val forageTargetDz: Float = 0f,
    val hoverFreq: Float = 1.4f
)

data class PollinatorSwarm(
    val cx: Float,
    val cz: Float,
    val radius: Float,
    val isOuterScale: Boolean,
    val butterflies: List<PollinatorActor>,
    val bees: List<PollinatorActor>
)

/**
 * Builds 74 sprawling multi-species ultra-detailed 3D Flower Meadows ("꽃지대") across ALL 9 Continents
 * & Pelagia Coral Islands PLUS ultra-detailed sculpted 3D Honeybee & Butterfly unit meshes and
 * 3,600+ real-time animated foraging honeybees and fluttering butterflies!
 */
object WorldFlowerMeadowsBuilder {

    private const val VERTEX_FLOATS = 11
    private const val TWO_PI = (PI * 2.0).toFloat()

    private data class CultivarEntry(
        val species: FlowerSpecies,
        val r: Float,
        val g: Float,
        val b: Float
    )

    private fun lin(c: Float): Float = c.coerceIn(0f, 1f).pow(2.2f)

    private fun groundY(px: Float, pz: Float): Float = WorldGeography.renderedTerrainY(px, pz)

    private fun hash01(seed: Int, salt: Int): Float {
        var x = seed * 374761393 + salt * 668265263
        x = (x xor (x ushr 13)) * 1274126177
        x = x xor (x ushr 16)
        return (x and 0x7FFFFFFF).toFloat() / 0x7FFFFFFF.toFloat()
    }

    /** 12 curated botanical species & cultivar pigments per biome style! */
    private fun cultivarsFor(style: WorldGeography.FlowerMeadowStyle): Array<CultivarEntry> = when (style) {
        WorldGeography.FlowerMeadowStyle.ROYAL_BOTANICAL -> arrayOf(
            CultivarEntry(FlowerSpecies.ROSE_PEONY, 0.94f, 0.18f, 0.34f),       // Crimson Royal Rose
            CultivarEntry(FlowerSpecies.ROSE_PEONY, 0.99f, 0.56f, 0.74f),       // Blush Garden Peony
            CultivarEntry(FlowerSpecies.TULIP, 0.98f, 0.24f, 0.28f),            // Velvet Red Tulip
            CultivarEntry(FlowerSpecies.TULIP, 1.00f, 0.72f, 0.16f),            // Golden Apricot Tulip
            CultivarEntry(FlowerSpecies.HYDRANGEA, 0.42f, 0.68f, 0.98f),        // Sky-Blue Hydrangea
            CultivarEntry(FlowerSpecies.HYDRANGEA, 0.92f, 0.54f, 0.82f),        // Rose-Lilac Hydrangea
            CultivarEntry(FlowerSpecies.SUNFLOWER, 1.00f, 0.80f, 0.12f),        // Giant Golden Sunflower
            CultivarEntry(FlowerSpecies.LAVENDER_LUPINE, 0.56f, 0.32f, 0.92f),  // Royal Provence Lavender
            CultivarEntry(FlowerSpecies.LILY, 0.99f, 0.96f, 0.92f),             // Pure Casablanca Lily
            CultivarEntry(FlowerSpecies.DAFFODIL, 1.00f, 0.88f, 0.22f),         // Trumpet Daffodil
            CultivarEntry(FlowerSpecies.POPPY_ANEMONE, 0.96f, 0.22f, 0.18f),    // Scarlet Silk Poppy
            CultivarEntry(FlowerSpecies.BELLFLOWER_PARADISE, 0.62f, 0.54f, 0.98f) // Hanging Fairy Bellflower
        )
        WorldGeography.FlowerMeadowStyle.TEMPERATE_GARDEN -> arrayOf(
            CultivarEntry(FlowerSpecies.TULIP, 0.96f, 0.22f, 0.36f),            // Ruby Tulip
            CultivarEntry(FlowerSpecies.SUNFLOWER, 1.00f, 0.82f, 0.14f),        // Sunlit Sunflower
            CultivarEntry(FlowerSpecies.LAVENDER_LUPINE, 0.58f, 0.34f, 0.94f),  // Meadow Lavender
            CultivarEntry(FlowerSpecies.ROSE_PEONY, 0.98f, 0.62f, 0.76f),       // Pastel Peony
            CultivarEntry(FlowerSpecies.DAISY_COSMOS, 0.99f, 0.97f, 0.92f),     // Crisp Meadow Daisy
            CultivarEntry(FlowerSpecies.DAISY_COSMOS, 0.98f, 0.44f, 0.74f),     // Autumn Pink Cosmos
            CultivarEntry(FlowerSpecies.HYDRANGEA, 0.46f, 0.72f, 0.98f),        // Azure Hydrangea
            CultivarEntry(FlowerSpecies.DAFFODIL, 1.00f, 0.90f, 0.28f),         // Spring Daffodil
            CultivarEntry(FlowerSpecies.POPPY_ANEMONE, 0.95f, 0.26f, 0.20f),    // Field Poppy
            CultivarEntry(FlowerSpecies.ORCHID_IRIS, 0.44f, 0.36f, 0.94f),      // Bearded Violet Iris
            CultivarEntry(FlowerSpecies.LILY, 1.00f, 0.68f, 0.38f),             // Apricot Daylily
            CultivarEntry(FlowerSpecies.BELLFLOWER_PARADISE, 0.96f, 0.94f, 0.98f) // Lily-of-the-Valley
        )
        WorldGeography.FlowerMeadowStyle.COASTAL_WILDFLOWER -> arrayOf(
            CultivarEntry(FlowerSpecies.DAISY_COSMOS, 1.00f, 0.98f, 0.90f),     // Sea Chamomile Daisy
            CultivarEntry(FlowerSpecies.POPPY_ANEMONE, 1.00f, 0.46f, 0.16f),    // Golden Coastal Poppy
            CultivarEntry(FlowerSpecies.LAVENDER_LUPINE, 0.42f, 0.52f, 0.96f),  // Sea Lupine Spire
            CultivarEntry(FlowerSpecies.HYDRANGEA, 0.34f, 0.66f, 0.96f),        // Coastal Blue Hydrangea
            CultivarEntry(FlowerSpecies.ROSE_PEONY, 0.96f, 0.48f, 0.64f),       // Wild Rugosa Rose
            CultivarEntry(FlowerSpecies.TULIP, 0.98f, 0.78f, 0.22f),            // Buttercup Tulip
            CultivarEntry(FlowerSpecies.DAISY_COSMOS, 0.32f, 0.62f, 0.98f),     // Sky Cornflower
            CultivarEntry(FlowerSpecies.LILY, 0.98f, 0.94f, 0.88f),             // Sea Daffodil Lily
            CultivarEntry(FlowerSpecies.SUNFLOWER, 1.00f, 0.84f, 0.16f),        // Beach Sunflower
            CultivarEntry(FlowerSpecies.ORCHID_IRIS, 0.56f, 0.44f, 0.96f),      // Seaside Blue Iris
            CultivarEntry(FlowerSpecies.DAFFODIL, 1.00f, 0.92f, 0.34f),         // Pale Sea Narcissus
            CultivarEntry(FlowerSpecies.BELLFLOWER_PARADISE, 0.52f, 0.74f, 0.98f) // Harebell
        )
        WorldGeography.FlowerMeadowStyle.ALPINE_BLOOM -> arrayOf(
            CultivarEntry(FlowerSpecies.BELLFLOWER_PARADISE, 0.22f, 0.46f, 0.98f), // Alpine Gentian Bell
            CultivarEntry(FlowerSpecies.LAVENDER_LUPINE, 0.72f, 0.40f, 0.90f),  // Nordic Heather Spire
            CultivarEntry(FlowerSpecies.DAISY_COSMOS, 0.98f, 0.98f, 0.96f),     // Edelweiss Star
            CultivarEntry(FlowerSpecies.DAFFODIL, 1.00f, 0.82f, 0.18f),         // Alpine Narcissus
            CultivarEntry(FlowerSpecies.POPPY_ANEMONE, 0.96f, 0.44f, 0.66f),    // Alpine Pasque Rose
            CultivarEntry(FlowerSpecies.HYDRANGEA, 0.50f, 0.74f, 0.98f),        // Glacier Forget-Me-Not Dome
            CultivarEntry(FlowerSpecies.TULIP, 0.92f, 0.32f, 0.54f),            // Mountain Wild Tulip
            CultivarEntry(FlowerSpecies.LILY, 0.98f, 0.95f, 0.96f),             // Snow Mountain Lily
            CultivarEntry(FlowerSpecies.ORCHID_IRIS, 0.36f, 0.48f, 0.96f),      // Arctic Blue Iris
            CultivarEntry(FlowerSpecies.ROSE_PEONY, 0.96f, 0.58f, 0.74f),       // Alpine Wild Rose
            CultivarEntry(FlowerSpecies.DAISY_COSMOS, 1.00f, 0.78f, 0.20f),     // Mountain Arnica
            CultivarEntry(FlowerSpecies.BELLFLOWER_PARADISE, 0.82f, 0.88f, 1.00f) // Snowdrop Arch
        )
        WorldGeography.FlowerMeadowStyle.MESA_MARIGOLD -> arrayOf(
            CultivarEntry(FlowerSpecies.POPPY_ANEMONE, 0.98f, 0.22f, 0.14f),    // Scarlet Canyon Poppy
            CultivarEntry(FlowerSpecies.ROSE_PEONY, 1.00f, 0.54f, 0.10f),       // Sunset Aztec Marigold
            CultivarEntry(FlowerSpecies.SUNFLOWER, 1.00f, 0.82f, 0.12f),        // Giant Canyon Sunflower
            CultivarEntry(FlowerSpecies.LAVENDER_LUPINE, 0.74f, 0.28f, 0.84f),  // Desert Sage Verbena
            CultivarEntry(FlowerSpecies.LILY, 0.99f, 0.93f, 0.78f),             // Cream Yucca Lily
            CultivarEntry(FlowerSpecies.HIBISCUS, 0.96f, 0.30f, 0.42f),         // Canyon Desert Rose
            CultivarEntry(FlowerSpecies.DAISY_COSMOS, 1.00f, 0.64f, 0.12f),     // Firewheel Blanketflower
            CultivarEntry(FlowerSpecies.TULIP, 0.98f, 0.40f, 0.16f),            // Terracotta Flame Tulip
            CultivarEntry(FlowerSpecies.DAFFODIL, 1.00f, 0.86f, 0.20f),         // Golden Sun Daffodil
            CultivarEntry(FlowerSpecies.ORCHID_IRIS, 0.88f, 0.34f, 0.72f),      // Mesa Violet Iris
            CultivarEntry(FlowerSpecies.DAISY_COSMOS, 1.00f, 0.92f, 0.34f),     // Desert Gold Coreopsis
            CultivarEntry(FlowerSpecies.BELLFLOWER_PARADISE, 0.96f, 0.46f, 0.28f) // Coral Penstemon Bell
        )
        WorldGeography.FlowerMeadowStyle.OASIS_BOUGAINVILLEA -> arrayOf(
            CultivarEntry(FlowerSpecies.HYDRANGEA, 0.94f, 0.18f, 0.58f),        // Vivid Bougainvillea Mound
            CultivarEntry(FlowerSpecies.HIBISCUS, 1.00f, 0.42f, 0.30f),         // Coral Oasis Hibiscus
            CultivarEntry(FlowerSpecies.DAISY_COSMOS, 1.00f, 0.88f, 0.26f),     // Golden Star Jasmine
            CultivarEntry(FlowerSpecies.LILY, 0.99f, 0.97f, 0.92f),             // White Desert Lily
            CultivarEntry(FlowerSpecies.ORCHID_IRIS, 0.56f, 0.36f, 0.94f),      // Royal Oasis Iris
            CultivarEntry(FlowerSpecies.ROSE_PEONY, 0.98f, 0.56f, 0.74f),       // Damascus Pink Rose
            CultivarEntry(FlowerSpecies.TULIP, 0.98f, 0.32f, 0.56f),            // Magenta Oasis Tulip
            CultivarEntry(FlowerSpecies.SUNFLOWER, 1.00f, 0.78f, 0.16f),        // Saharan Sun Bloom
            CultivarEntry(FlowerSpecies.LAVENDER_LUPINE, 0.68f, 0.38f, 0.92f),  // Oasis Rosemary Spire
            CultivarEntry(FlowerSpecies.POPPY_ANEMONE, 0.96f, 0.28f, 0.34f),    // Crimson Oasis Anemone
            CultivarEntry(FlowerSpecies.DAFFODIL, 1.00f, 0.94f, 0.42f),         // Fragrant Tazetta
            CultivarEntry(FlowerSpecies.BELLFLOWER_PARADISE, 0.98f, 0.74f, 0.84f) // Pink Oleander Bell
        )
        WorldGeography.FlowerMeadowStyle.TROPICAL_ORCHID -> arrayOf(
            CultivarEntry(FlowerSpecies.ORCHID_IRIS, 0.92f, 0.20f, 0.74f),      // Exotic Cattleya Orchid
            CultivarEntry(FlowerSpecies.BELLFLOWER_PARADISE, 1.00f, 0.46f, 0.10f), // Bird of Paradise!
            CultivarEntry(FlowerSpecies.HIBISCUS, 0.98f, 0.18f, 0.28f),         // Scarlet Jungle Hibiscus
            CultivarEntry(FlowerSpecies.HIBISCUS, 1.00f, 0.68f, 0.16f),         // Mango Gold Hibiscus
            CultivarEntry(FlowerSpecies.HYDRANGEA, 0.24f, 0.70f, 0.98f),        // Plumbago Azure Dome
            CultivarEntry(FlowerSpecies.LILY, 1.00f, 0.92f, 0.24f),             // Golden Frangipani Lily
            CultivarEntry(FlowerSpecies.ORCHID_IRIS, 0.66f, 0.30f, 0.96f),      // Passionflower Orchid
            CultivarEntry(FlowerSpecies.ROSE_PEONY, 0.98f, 0.34f, 0.58f),       // Tropical Camellia
            CultivarEntry(FlowerSpecies.TULIP, 0.98f, 0.52f, 0.14f),            // Flame Ginger Tulip
            CultivarEntry(FlowerSpecies.LAVENDER_LUPINE, 0.84f, 0.24f, 0.68f),  // Heliconia Spire
            CultivarEntry(FlowerSpecies.DAISY_COSMOS, 0.98f, 0.96f, 0.86f),     // White Tiare Blossom
            CultivarEntry(FlowerSpecies.SUNFLOWER, 1.00f, 0.82f, 0.14f)         // Tropical Helianthus
        )
    }

    // =========================================================================
    // 1. MULTI-CONTINENT 3D FLOWER MEADOWS BUILDER (74 SPRAWLING MEADOWS)
    // =========================================================================
    fun buildFlowerMeadows(includeAurelia: Boolean, includeOuter: Boolean): WorldFlowerMeadowsData {
        val allChunks = ArrayList<WorldMatChunk>(240)
        val shadowList = ArrayList<FloatArray>(76)

        for (fm in WorldGeography.flowerMeadowSites) {
            if (fm.isAurelia && !includeAurelia) continue
            if (!fm.isAurelia && !includeOuter) continue
            val (chunks, shadows) = buildSingleMeadow(fm)
            allChunks.addAll(chunks)
            if (shadows.isNotEmpty()) shadowList.add(shadows)
        }

        var totalS = 0
        for (s in shadowList) totalS += s.size
        val combinedShadows = FloatArray(totalS)
        var off = 0
        for (s in shadowList) {
            System.arraycopy(s, 0, combinedShadows, off, s.size)
            off += s.size
        }
        return WorldFlowerMeadowsData(allChunks, combinedShadows, FloatArray(0))
    }

    private fun isTooCloseToInnerStructure(wx: Float, wz: Float): Boolean {
        // Strictly keep flower stems & garden props outside Hero Rabbit/Bear Regions & all Wildlife Territories
        if (WorldGeography.hasLockedCentralVillage) {
            val rdx = wx - WorldGeography.HERO_RABBIT_X
            val rdz = wz - WorldGeography.HERO_RABBIT_Z
            val rLim = WorldGeography.HERO_RABBIT_R + 22f
            if (rdx * rdx + rdz * rdz < rLim * rLim) return true
            val bdx = wx - WorldGeography.HERO_BEAR_X
            val bdz = wz - WorldGeography.HERO_BEAR_Z
            val bLim = WorldGeography.HERO_BEAR_R + 22f
            if (bdx * bdx + bdz * bdz < bLim * bLim) return true
        }
        for (wzZone in WorldGeography.wildlifeHotspotZones) {
            val rdx = wx - wzZone.x
            val rdz = wz - wzZone.z
            val rLim = wzZone.radius + 22f
            if (rdx * rdx + rdz * rdz < rLim * rLim) return true
        }
        if (abs(wx) > 480f || abs(wz) > 480f) return false
        if (WorldGeography.isNearCitadelWall(wx, wz, 7.5f)) return true
        if (abs(wx) < WorldGeography.VILLAGE_HALF_W + 4f && abs(wz) < WorldGeography.VILLAGE_HALF_D + 4f) return true
        val s = WorldGeography.OUTER_LANDMARK_SCALE
        if (abs(wx - WorldGeography.ORCHARD_X) < WorldGeography.ORCHARD_HALF_W * s + 3f &&
            abs(wz - WorldGeography.ORCHARD_Z) < WorldGeography.ORCHARD_HALF_D * s + 3f
        ) return true
        if (abs(wx - WorldGeography.WINERY_X) < WorldGeography.WINERY_HALF_W * s + 3f &&
            abs(wz - WorldGeography.WINERY_Z) < WorldGeography.WINERY_HALF_D * s + 3f
        ) return true
        if (abs(wx - WorldGeography.VINEYARD_X) < WorldGeography.VINEYARD_HALF_W * s + 3f &&
            abs(wz - WorldGeography.VINEYARD_Z) < WorldGeography.VINEYARD_HALF_D * s + 3f
        ) return true
        if (abs(wx - WorldGeography.RALLY_POINT_X) < WorldGeography.RALLY_POINT_HALF_W * s + 3f &&
            abs(wz - WorldGeography.RALLY_POINT_Z) < WorldGeography.RALLY_POINT_HALF_D * s + 3f
        ) return true
        if (abs(wx - WorldGeography.MUSHROOM_FARM_X) < WorldGeography.MUSHROOM_FARM_HALF_W * s + 3f &&
            abs(wz - WorldGeography.MUSHROOM_FARM_Z) < WorldGeography.MUSHROOM_FARM_HALF_D * s + 3f
        ) return true
        if (abs(wx - WorldGeography.SAWMILL_X) < WorldGeography.SAWMILL_HALF_W * s + 3f &&
            abs(wz - WorldGeography.SAWMILL_Z) < WorldGeography.SAWMILL_HALF_D * s + 3f
        ) return true
        if (abs(wx - WorldGeography.GLASSWORKS_X) < WorldGeography.GLASSWORKS_HALF_W * s + 3f &&
            abs(wz - WorldGeography.GLASSWORKS_Z) < WorldGeography.GLASSWORKS_HALF_D * s + 3f
        ) return true
        if (abs(wx - WorldGeography.CARRIAGE_WORKSHOP_X) < WorldGeography.CARRIAGE_WORKSHOP_HALF_W * s + 3f &&
            abs(wz - WorldGeography.CARRIAGE_WORKSHOP_Z) < WorldGeography.CARRIAGE_WORKSHOP_HALF_D * s + 3f
        ) return true
        if (abs(wx - WorldGeography.ARMOR_WORKSHOP_X) < WorldGeography.ARMOR_WORKSHOP_HALF_W * s + 3f &&
            abs(wz - WorldGeography.ARMOR_WORKSHOP_Z) < WorldGeography.ARMOR_WORKSHOP_HALF_D * s + 3f
        ) return true
        if (abs(wx - WorldGeography.ARROW_WORKSHOP_X) < WorldGeography.ARROW_WORKSHOP_HALF_W * s + 3f &&
            abs(wz - WorldGeography.ARROW_WORKSHOP_Z) < WorldGeography.ARROW_WORKSHOP_HALF_D * s + 3f
        ) return true
        if (abs(wx - WorldGeography.PIKE_WORKSHOP_X) < WorldGeography.PIKE_WORKSHOP_HALF_W * s + 3f &&
            abs(wz - WorldGeography.PIKE_WORKSHOP_Z) < WorldGeography.PIKE_WORKSHOP_HALF_D * s + 3f
        ) return true
        if (abs(wx - WorldGeography.CANNON_WORKSHOP_X) < WorldGeography.CANNON_WORKSHOP_HALF_W * s + 3f &&
            abs(wz - WorldGeography.CANNON_WORKSHOP_Z) < WorldGeography.CANNON_WORKSHOP_HALF_D * s + 3f
        ) return true
        if (abs(wx - WorldGeography.UNIVERSITY_X) < WorldGeography.UNIVERSITY_HALF_W * s + 3f &&
            abs(wz - WorldGeography.UNIVERSITY_Z) < WorldGeography.UNIVERSITY_HALF_D * s + 3f
        ) return true
        if (abs(wx - WorldGeography.RESEARCH_INSTITUTE_X) < WorldGeography.RESEARCH_INSTITUTE_HALF_W * s + 3f &&
            abs(wz - WorldGeography.RESEARCH_INSTITUTE_Z) < WorldGeography.RESEARCH_INSTITUTE_HALF_D * s + 3f
        ) return true
        if (abs(wx - WorldGeography.SANCTUARY_X) < WorldGeography.SANCTUARY_HALF_W * s + 3f &&
            abs(wz - WorldGeography.SANCTUARY_Z) < WorldGeography.SANCTUARY_HALF_D * s + 3f
        ) return true
        return false
    }

    private fun buildSingleMeadow(fm: WorldGeography.FlowerMeadowSpec): Pair<List<WorldMatChunk>, FloatArray> {
        val ox = fm.x
        val oz = fm.z
        val mb = WorldTextileCommon.TextileMeshBuilder(ox, oz)
        val cultivars = cultivarsFor(fm.style)
        val isTropical = fm.style == WorldGeography.FlowerMeadowStyle.TROPICAL_ORCHID
        val isInner = abs(ox) < 600f && abs(oz) < 600f
        val sc = when {
            fm.id == "flower_hero" -> 1.06f
            isInner -> 1.18f
            fm.isAurelia -> 1.68f
            else -> 1.94f
        }
        val rad = fm.radius
        val seedBase = fm.seed * 131

        // 1. CURVED STEPPING-STONE GARDEN PROMENADE & BLOSSOM-DRAPED WOODEN PERGOLA ARCHWAY
        val stoneHalfSteps = if (rad > 52f) 6 else 4
        for (si in -stoneHalfSteps..stoneHalfSteps) {
            val stLx = si * 2.25f * sc
            val stLz = sin(si * 0.42f) * 2.4f * sc
            val sx = ox + stLx; val sz = oz + stLz
            if (isInner && WorldGeography.isNearCitadelWall(sx, sz, 7.0f)) continue
            val sy = groundY(sx, sz)
            if (sy >= 0.8f) {
                mb.addCylinderW(MatId.STONE_LIGHT, sx, sy + 0.02f, sz, 0.72f * sc, 0.65f * sc, 0.10f * sc, 7, 0.86f, 0.82f, 0.76f)
            }
        }
        // Central Blossom-Covered Wooden Garden Archway ("꽃 정원 아치")
        run {
            val ay = groundY(ox, oz)
            if (ay >= 0.8f && !(isInner && WorldGeography.isNearCitadelWall(ox, oz, 9.5f))) {
                val span = 2.15f * sc
                val archH = 3.35f * sc
                mb.addShadowQuad(0f, 0f, span * 1.40f, 1.50f * sc)
                for (side in floatArrayOf(-1f, 1f)) {
                    for (dz in floatArrayOf(-0.64f * sc, 0.64f * sc)) {
                        mb.addBoxW(MatId.TIMBER_BARN, ox + side * span, ay - 0.12f, oz + dz, 0.22f * sc, archH, 0.22f * sc, 0.62f, 0.44f, 0.26f)
                    }
                    for (ri in 1..4) {
                        mb.addBoxW(MatId.TIMBER_BARN, ox + side * span, ay + ri * 0.68f * sc, oz, 0.14f * sc, 0.10f * sc, 1.40f * sc, 0.64f, 0.46f, 0.28f)
                    }
                }
                for (dz in floatArrayOf(-0.70f * sc, 0f, 0.70f * sc)) {
                    mb.addBoxW(MatId.TIMBER_BARN, ox, ay + archH - 0.08f * sc, oz + dz, span * 2.30f, 0.20f * sc, 0.20f * sc, 0.58f, 0.40f, 0.24f)
                }
                val c0 = cultivars[0]; val c1 = cultivars[1]; val c2 = cultivars[4]
                for (vi in -3..3) {
                    val vx = ox + vi * 0.70f * sc
                    val vy = ay + archH + 0.18f * sc - abs(vi) * 0.06f * sc
                    mb.addEllipsoidW(MatId.TREE_LEAVES, vx, vy, oz, 0.58f * sc, 0.36f * sc, 0.96f * sc, 3, 6, 0.22f, 0.56f, 0.20f)
                    val bc = when ((vi + 9) % 3) { 0 -> c0; 1 -> c1; else -> c2 }
                    mb.addEllipsoidW(MatId.CANVAS_COLOR, vx + 0.18f * sc, vy + 0.20f * sc, oz + 0.46f * sc, 0.25f * sc, 0.21f * sc, 0.25f * sc, 3, 5, bc.r, bc.g, bc.b)
                    mb.addEllipsoidW(MatId.CANVAS_COLOR, vx - 0.18f * sc, vy + 0.16f * sc, oz - 0.46f * sc, 0.23f * sc, 0.19f * sc, 0.23f * sc, 3, 5, c1.r, c1.g, c1.b)
                }
            }
        }

        // 2. WOODEN APIARY BEEHIVES ("양봉 벌통", 4-6 per sprawling meadow, home bases for buzzing honeybees!)
        val hiveCount = when {
            fm.id == "flower_south_grand" -> 6
            fm.id == "flower_hero" -> 5
            isInner -> 4
            else -> 4
        }
        for (hi in 0 until hiveCount) {
            val ha = 0.55f + (hi.toFloat() / hiveCount) * TWO_PI * 0.65f
            val hLx = cos(ha) * rad * 0.54f
            val hLz = sin(ha) * rad * 0.54f
            val hx = ox + hLx; val hz = oz + hLz
            if (isTooCloseToInnerStructure(hx, hz)) continue
            val hy = groundY(hx, hz)
            if (hy < 0.8f) continue
            mb.addShadowQuad(hLx, hLz, 0.98f * sc, 0.98f * sc)
            // Raised timber hive stand
            mb.addBoxW(MatId.TIMBER_DARK, hx, hy - 0.05f, hz, 0.94f * sc, 0.38f * sc, 0.90f * sc, 0.46f, 0.32f, 0.20f)
            // Pastel painted Langstroth honeybee brood & super boxes
            val hiveTone = when (hi % 3) {
                0 -> floatArrayOf(0.98f, 0.89f, 0.58f) // Honey Butter
                1 -> floatArrayOf(0.86f, 0.94f, 0.96f) // Pale Sky Blue
                else -> floatArrayOf(0.98f, 0.92f, 0.84f) // Warm Cream
            }
            mb.addBoxW(MatId.WALL_WARM, hx, hy + 0.33f * sc, hz, 0.86f * sc, 0.64f * sc, 0.82f * sc, hiveTone[0], hiveTone[1], hiveTone[2])
            mb.addBoxW(MatId.WALL_CREAM, hx, hy + 0.97f * sc, hz, 0.84f * sc, 0.44f * sc, 0.80f * sc, 0.98f, 0.95f, 0.82f)
            // Dark bee landing board & entry slit on front
            mb.addBoxW(MatId.TIMBER_DARK, hx, hy + 0.40f * sc, hz + 0.44f * sc, 0.44f * sc, 0.06f * sc, 0.14f * sc, 0.42f, 0.28f, 0.16f)
            mb.addBoxW(MatId.TIMBER_DARK, hx, hy + 0.46f * sc, hz + 0.42f * sc, 0.34f * sc, 0.08f * sc, 0.06f * sc, 0.14f, 0.10f, 0.07f)
            // Pitched verdigris copper hive roof
            mb.addGableRoofW(
                roofMat = MatId.ROOF_COPPER,
                gableMat = MatId.TIMBER_BARN,
                cx = hx, y0 = hy + 1.40f * sc, cz = hz,
                w = 1.08f * sc, d = 1.04f * sc, ridgeH = 0.38f * sc,
                ridgeAlongX = true,
                sr = 0.32f, sg = 0.66f, sb = 0.54f
            )
        }

        // 3. SPRAWLING MULTI-SPECIES ULTRA-DETAILED BOTANICAL FLOWER DRIFTS (12 Species!)
        val clusterCount = when {
            fm.id == "flower_south_grand" -> 185
            fm.id == "flower_hero" -> 132
            isInner -> 118
            fm.isAurelia -> 108
            else -> 96
        }
        val goldenAngle = 2.3999632f
        for (i in 0 until clusterCount) {
            val u = (i + 0.45f) / clusterCount
            // Organic scalloped meadow edge so giant meadows dissolve naturally into grasslands!
            val ang = i * goldenAngle + hash01(seedBase + i, 3) * 0.42f
            val edgeOrganic = 0.88f + 0.14f * sin(ang * 3f + fm.seed * 0.7f) + 0.08f * cos(ang * 5f - fm.seed * 0.4f)
            val r = sqrt(u) * (rad * 0.95f * edgeOrganic)
            val lx = cos(ang) * r
            val lz = sin(ang) * r
            // Keep clear of central pergola archway & stepping stones
            val pathHalfLen = (stoneHalfSteps + 0.8f) * 2.25f * sc
            if (abs(lz - sin((lx / (2.25f * sc)) * 0.42f) * 2.4f * sc) < 1.95f * sc && abs(lx) < pathHalfLen) continue
            if (r < 3.0f * sc) continue

            val wx = ox + lx
            val wz = oz + lz
            if (isInner && isTooCloseToInnerStructure(wx, wz)) continue

            // Smooth swirling botanical color drifts so 12 distinct species form painterly real flower fields!
            val driftNoise = sin(lx * 0.09f + fm.seed * 0.3f) * 1.4f + cos(lz * 0.085f - fm.seed * 0.5f) * 1.2f
            val cultivarIdx = ((((ang / TWO_PI) * 12f + driftNoise + 24f).toInt()) % cultivars.size + cultivars.size) % cultivars.size
            val cult = cultivars[cultivarIdx]

            // Subtle organic cultivar tint variation per plant so no two blossoms look flatly identical
            val vJit = (hash01(seedBase + i, 19) - 0.5f) * 0.10f
            val cr = (cult.r + vJit).coerceIn(0.05f, 1.0f)
            val cg = (cult.g + vJit * 0.8f).coerceIn(0.05f, 1.0f)
            val cb = (cult.b + vJit * 0.8f).coerceIn(0.05f, 1.0f)

            val fSc = sc * (0.90f + hash01(seedBase + i, 7) * 0.48f)
            // Inner Aurelia hero meadows & central showcase ring of every outer meadow get FULL ultra botanical geometry!
            val useUltra = isInner || (u < 0.34f)
            WorldBotanicalSpeciesBuilder.addSpeciesCluster(
                mb = mb,
                species = cult.species,
                wx = wx,
                wz = wz,
                cr = cr, cg = cg, cb = cb,
                fSc = fSc,
                seed = seedBase + i,
                ultraDetail = useUltra,
                isTropical = isTropical
            )
        }

        val (chunks, shadows, _) = mb.build()
        return chunks to shadows
    }

    // =========================================================================
    // 2. ULTRA-DETAILED SCULPTED 3D BUTTERFLY & HONEYBEE UNIT MESHES (MODES 27 & 28)
    // =========================================================================
    private class PollinatorVertBuf {
        var data = FloatArray(1024 * VERTEX_FLOATS)
        var size = 0

        private fun ensure(addFloats: Int) {
            val need = size + addFloats
            if (need > data.size) data = data.copyOf(max(data.size * 2, need))
        }

        fun pushTri(
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            x2: Float, y2: Float, z2: Float,
            sr: Float, sg: Float, sb: Float,
            uvV: Float = 0.2f,
            doubleSided: Boolean = false
        ) {
            val ux = x1 - x0; val uy = y1 - y0; val uz = z1 - z0
            val vx = x2 - x0; val vy = y2 - y0; val vz = z2 - z0
            var nx = uy * vz - uz * vy
            var ny = uz * vx - ux * vz
            var nz = ux * vy - uy * vx
            val len = sqrt(nx * nx + ny * ny + nz * nz)
            if (len > 1e-6f) { nx /= len; ny /= len; nz /= len } else { nx = 0f; ny = 1f; nz = 0f }
            val lr = lin(sr); val lg = lin(sg); val lb = lin(sb)
            ensure(if (doubleSided) 6 * VERTEX_FLOATS else 3 * VERTEX_FLOATS)
            fun emit(px: Float, py: Float, pz: Float, cnx: Float, cny: Float, cnz: Float, u: Float, v: Float, m: Float) {
                data[size++] = px; data[size++] = py; data[size++] = pz
                data[size++] = cnx; data[size++] = cny; data[size++] = cnz
                data[size++] = u; data[size++] = v
                data[size++] = lr * m; data[size++] = lg * m; data[size++] = lb * m
            }
            emit(x0, y0, z0, nx, ny, nz, 0.2f, uvV, 1.0f)
            emit(x1, y1, z1, nx, ny, nz, 0.8f, uvV, 1.0f)
            emit(x2, y2, z2, nx, ny, nz, 0.5f, uvV, 1.0f)
            if (doubleSided) {
                emit(x0, y0, z0, -nx, -ny, -nz, 0.2f, uvV, 0.90f)
                emit(x2, y2, z2, -nx, -ny, -nz, 0.5f, uvV, 0.90f)
                emit(x1, y1, z1, -nx, -ny, -nz, 0.8f, uvV, 0.90f)
            }
        }

        fun addBox(
            cx: Float, cy: Float, cz: Float,
            w: Float, h: Float, d: Float,
            sr: Float, sg: Float, sb: Float,
            uvV: Float = 0.15f
        ) {
            val x0 = cx - w * 0.5f; val x1 = cx + w * 0.5f
            val y0 = cy - h * 0.5f; val y1 = cy + h * 0.5f
            val z0 = cz - d * 0.5f; val z1 = cz + d * 0.5f
            fun q(ax: Float, ay: Float, az: Float, bx: Float, by: Float, bz: Float, dx: Float, dy: Float, dz: Float, ex: Float, ey: Float, ez: Float, m: Float) {
                pushTri(ax, ay, az, bx, by, bz, dx, dy, dz, sr * m, sg * m, sb * m, uvV)
                pushTri(ax, ay, az, dx, dy, dz, ex, ey, ez, sr * m, sg * m, sb * m, uvV)
            }
            q(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 1.00f)
            q(x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 0.90f)
            q(x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, 0.95f)
            q(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, 0.90f)
            q(x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, 1.05f)
            q(x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1, 0.82f)
        }

        /** Smoothly sculpted faceted ellipsoid for organic bee head, eyes, thorax & pollen baskets. */
        fun addEllipsoid(
            cx: Float, cy: Float, cz: Float,
            rx: Float, ry: Float, rz: Float,
            rings: Int, segs: Int,
            sr: Float, sg: Float, sb: Float,
            uvV: Float = 0.15f
        ) {
            for (r in 0 until rings) {
                val t0 = -PI.toFloat() * 0.5f + (r.toFloat() / rings) * PI.toFloat()
                val t1 = -PI.toFloat() * 0.5f + ((r + 1).toFloat() / rings) * PI.toFloat()
                val c0 = cos(t0); val s0 = sin(t0)
                val c1 = cos(t1); val s1 = sin(t1)
                val shade = 0.84f + 0.20f * ((s0 + s1) * 0.25f + 0.5f)
                for (s in 0 until segs) {
                    val a0 = (s.toFloat() / segs) * TWO_PI
                    val a1 = ((s + 1).toFloat() / segs) * TWO_PI
                    val x00 = cx + cos(a0) * c0 * rx; val y00 = cy + s0 * ry; val z00 = cz + sin(a0) * c0 * rz
                    val x10 = cx + cos(a1) * c0 * rx; val y10 = cy + s0 * ry; val z10 = cz + sin(a1) * c0 * rz
                    val x11 = cx + cos(a1) * c1 * rx; val y11 = cy + s1 * ry; val z11 = cz + sin(a1) * c1 * rz
                    val x01 = cx + cos(a0) * c1 * rx; val y01 = cy + s1 * ry; val z01 = cz + sin(a0) * c1 * rz
                    if (r > 0) {
                        pushTri(x00, y00, z00, x10, y10, z10, x11, y11, z11, sr * shade, sg * shade, sb * shade, uvV)
                    }
                    if (r < rings - 1) {
                        pushTri(x00, y00, z00, x11, y11, z11, x01, y01, z01, sr * shade, sg * shade, sb * shade, uvV)
                    }
                }
            }
        }

        /** Tapered Z-aligned anatomical ring (for realistic striped honeybee abdomen segments!). */
        fun addZRing(
            cy0: Float, z0: Float, rx0: Float, ry0: Float,
            cy1: Float, z1: Float, rx1: Float, ry1: Float,
            segs: Int,
            sr: Float, sg: Float, sb: Float,
            uvV: Float = 0.15f
        ) {
            for (s in 0 until segs) {
                val a0 = (s.toFloat() / segs) * TWO_PI
                val a1 = ((s + 1).toFloat() / segs) * TWO_PI
                val shade = 0.82f + 0.22f * ((sin(a0) + sin(a1)) * 0.25f + 0.5f)
                val x00 = cos(a0) * rx0; val y00 = cy0 + sin(a0) * ry0
                val x10 = cos(a1) * rx0; val y10 = cy0 + sin(a1) * ry0
                val x11 = cos(a1) * rx1; val y11 = cy1 + sin(a1) * ry1
                val x01 = cos(a0) * rx1; val y01 = cy1 + sin(a0) * ry1
                pushTri(x00, y00, z0, x01, y01, z1, x11, y11, z1, sr * shade, sg * shade, sb * shade, uvV)
                pushTri(x00, y00, z0, x11, y11, z1, x10, y10, z0, sr * shade, sg * shade, sb * shade, uvV)
            }
        }

        fun toArray(): FloatArray = data.copyOf(size)
    }

    /**
     * Ultra-Detailed Sculpted 3D Butterfly facing +Z.
     * Body & antennae stay inside |x| <= 0.024 (stationary), while double-sided sculpted Forewings
     * & Hindwings with velvety dark borders extend from |x| = 0.028..0.42 so GPU shader mode 27.0
     * flaps both wings smoothly around Z!
     */
    fun buildButterflyUnitMesh(): FloatArray {
        val vb = PollinatorVertBuf()
        // Sculpted dark thorax, rounded head & slender tapering abdomen (|x| <= 0.022 -> stationary)
        vb.addEllipsoid(0f, 0.002f, 0.02f, 0.019f, 0.022f, 0.075f, 3, 6, 0.14f, 0.12f, 0.11f, uvV = 0.15f)
        vb.addEllipsoid(0f, 0.008f, 0.115f, 0.018f, 0.018f, 0.024f, 3, 6, 0.11f, 0.10f, 0.10f, uvV = 0.15f)
        vb.addZRing(0.00f, -0.04f, 0.016f, 0.016f, -0.012f, -0.20f, 0.008f, 0.009f, 6, 0.16f, 0.13f, 0.11f, uvV = 0.15f)
        // Twin delicate clubbed antennae (inside |x| <= 0.024 so they never flap with wings!)
        for (side in floatArrayOf(-1f, 1f)) {
            vb.addBox(side * 0.013f, 0.032f, 0.165f, 0.006f, 0.006f, 0.095f, 0.14f, 0.12f, 0.10f, uvV = 0.15f)
        }

        // Pair of delicate curved Forewings + Scalloped Hindwings with velvety outer tips
        for (side in floatArrayOf(-1f, 1f)) {
            val rootX = side * 0.028f
            val fA_x = rootX;            val fA_y = 0.012f; val fA_z = 0.075f
            val fB_x = side * 0.25f;     val fB_y = 0.045f; val fB_z = 0.26f
            val fC_x = side * 0.38f;     val fC_y = 0.055f; val fC_z = 0.13f
            val fD_x = side * 0.31f;     val fD_y = 0.022f; val fD_z = -0.02f
            val fE_x = rootX;            val fE_y = 0.000f; val fE_z = -0.03f
            if (side > 0f) {
                vb.pushTri(fA_x, fA_y, fA_z, fB_x, fB_y, fB_z, fC_x, fC_y, fC_z, 1.00f, 1.00f, 1.00f, uvV = 0.85f, doubleSided = true)
                vb.pushTri(fA_x, fA_y, fA_z, fC_x, fC_y, fC_z, fD_x, fD_y, fD_z, 0.94f, 0.94f, 0.94f, uvV = 0.85f, doubleSided = true)
                vb.pushTri(fA_x, fA_y, fA_z, fD_x, fD_y, fD_z, fE_x, fE_y, fE_z, 0.88f, 0.88f, 0.88f, uvV = 0.85f, doubleSided = true)
                vb.pushTri(fB_x, fB_y, fB_z, side * 0.42f, 0.068f, 0.22f, fC_x, fC_y, fC_z, 0.20f, 0.18f, 0.18f, uvV = 0.85f, doubleSided = true)
            } else {
                vb.pushTri(fA_x, fA_y, fA_z, fC_x, fC_y, fC_z, fB_x, fB_y, fB_z, 1.00f, 1.00f, 1.00f, uvV = 0.85f, doubleSided = true)
                vb.pushTri(fA_x, fA_y, fA_z, fD_x, fD_y, fD_z, fC_x, fC_y, fC_z, 0.94f, 0.94f, 0.94f, uvV = 0.85f, doubleSided = true)
                vb.pushTri(fA_x, fA_y, fA_z, fE_x, fE_y, fE_z, fD_x, fD_y, fD_z, 0.88f, 0.88f, 0.88f, uvV = 0.85f, doubleSided = true)
                vb.pushTri(fB_x, fB_y, fB_z, fC_x, fC_y, fC_z, side * 0.42f, 0.068f, 0.22f, 0.20f, 0.18f, 0.18f, uvV = 0.85f, doubleSided = true)
            }

            // Rounded scalloped Hindwing with swallowtail point
            val hA_x = rootX;            val hA_y = 0.002f; val hA_z = -0.02f
            val hB_x = side * 0.27f;     val hB_y = 0.012f; val hB_z = -0.04f
            val hC_x = side * 0.24f;     val hC_y = 0.000f; val hC_z = -0.23f
            val hD_x = side * 0.10f;     val hD_y = -0.010f; val hD_z = -0.27f
            val hE_x = rootX;            val hE_y = -0.010f; val hE_z = -0.15f
            if (side > 0f) {
                vb.pushTri(hA_x, hA_y, hA_z, hB_x, hB_y, hB_z, hC_x, hC_y, hC_z, 0.94f, 0.94f, 0.94f, uvV = 0.85f, doubleSided = true)
                vb.pushTri(hA_x, hA_y, hA_z, hC_x, hC_y, hC_z, hD_x, hD_y, hD_z, 0.86f, 0.86f, 0.86f, uvV = 0.85f, doubleSided = true)
                vb.pushTri(hA_x, hA_y, hA_z, hD_x, hD_y, hD_z, hE_x, hE_y, hE_z, 0.82f, 0.82f, 0.82f, uvV = 0.85f, doubleSided = true)
                vb.pushTri(hC_x, hC_y, hC_z, side * 0.19f, -0.014f, -0.32f, hD_x, hD_y, hD_z, 0.22f, 0.20f, 0.20f, uvV = 0.85f, doubleSided = true)
            } else {
                vb.pushTri(hA_x, hA_y, hA_z, hC_x, hC_y, hC_z, hB_x, hB_y, hB_z, 0.94f, 0.94f, 0.94f, uvV = 0.85f, doubleSided = true)
                vb.pushTri(hA_x, hA_y, hA_z, hD_x, hD_y, hD_z, hC_x, hC_y, hC_z, 0.86f, 0.86f, 0.86f, uvV = 0.85f, doubleSided = true)
                vb.pushTri(hA_x, hA_y, hA_z, hE_x, hE_y, hE_z, hD_x, hD_y, hD_z, 0.82f, 0.82f, 0.82f, uvV = 0.85f, doubleSided = true)
                vb.pushTri(hC_x, hC_y, hC_z, hD_x, hD_y, hD_z, side * 0.19f, -0.014f, -0.32f, 0.22f, 0.20f, 0.20f, uvV = 0.85f, doubleSided = true)
            }
        }
        return vb.toArray()
    }

    /**
     * Ultra-Detailed Sculpted 3D Golden-and-Black Striped Honeybee ("꿀벌") facing +Z!
     * Features:
     * - Rounded glossy black head with bulging compound eyes & twin curved antennae
     * - Plump fuzzy golden-amber sculpted thorax
     * - Smoothly contoured 6-ring tapering oval abdomen with crisp alternating jet-black & honey-gold stripes + stinger
     * - 6 slender tucked dark legs + bright golden-yellow pollen baskets on hind legs!
     * - 4 shimmering silvery-ivory translucent wings (larger forewings + smaller hindwings, uvV = 0.85f -> rapid GPU buzz!)
     */
    fun buildBeeUnitMesh(): FloatArray {
        val vb = PollinatorVertBuf()
        // 1. Rounded dark bee head + bulging compound eyes + forward-curved antennae
        vb.addEllipsoid(0f, 0.012f, 0.145f, 0.048f, 0.050f, 0.042f, 3, 7, 0.12f, 0.10f, 0.09f, uvV = 0.15f)
        for (side in floatArrayOf(-1f, 1f)) {
            // Glossy dark compound eye on side of head
            vb.addEllipsoid(side * 0.038f, 0.018f, 0.152f, 0.022f, 0.030f, 0.026f, 2, 6, 0.07f, 0.06f, 0.08f, uvV = 0.15f)
            // Forward-angled elbowed antenna
            vb.addBox(side * 0.024f, 0.042f, 0.195f, 0.009f, 0.009f, 0.052f, 0.11f, 0.09f, 0.08f, uvV = 0.15f)
            vb.addBox(side * 0.044f, 0.034f, 0.232f, 0.008f, 0.008f, 0.042f, 0.11f, 0.09f, 0.08f, uvV = 0.15f)
        }

        // 2. Plump fuzzy golden-amber sculpted thorax
        vb.addEllipsoid(0f, 0.020f, 0.052f, 0.068f, 0.066f, 0.072f, 4, 8, 0.96f, 0.72f, 0.12f, uvV = 0.15f)
        // Subtle dark dorsal scutellum saddle behind thorax
        vb.addEllipsoid(0f, 0.056f, 0.018f, 0.042f, 0.026f, 0.036f, 2, 6, 0.16f, 0.12f, 0.09f, uvV = 0.15f)

        // 3. Smoothly contoured 6-ring tapering honeybee abdomen (alternating jet-black & sunlit honey-gold!)
        vb.addZRing(0.012f, -0.005f, 0.046f, 0.044f, 0.012f, -0.045f, 0.072f, 0.068f, 8, 1.00f, 0.80f, 0.10f, uvV = 0.15f)
        vb.addZRing(0.012f, -0.045f, 0.072f, 0.068f, 0.008f, -0.088f, 0.076f, 0.072f, 8, 0.11f, 0.09f, 0.08f, uvV = 0.15f)
        vb.addZRing(0.008f, -0.088f, 0.076f, 0.072f, 0.002f, -0.132f, 0.070f, 0.065f, 8, 1.00f, 0.82f, 0.10f, uvV = 0.15f)
        vb.addZRing(0.002f, -0.132f, 0.070f, 0.065f, -0.006f, -0.172f, 0.056f, 0.052f, 8, 0.11f, 0.09f, 0.08f, uvV = 0.15f)
        vb.addZRing(-0.006f, -0.172f, 0.056f, 0.052f, -0.014f, -0.208f, 0.036f, 0.034f, 8, 0.98f, 0.76f, 0.10f, uvV = 0.15f)
        vb.addZRing(-0.014f, -0.208f, 0.036f, 0.034f, -0.022f, -0.242f, 0.008f, 0.008f, 8, 0.10f, 0.08f, 0.07f, uvV = 0.15f)

        // 4. Six tucked slender dark legs + bright golden-yellow pollen baskets (corbiculae) on hind legs!
        for (side in floatArrayOf(-1f, 1f)) {
            // Front, mid & hind legs
            vb.addBox(side * 0.048f, -0.045f, 0.082f, 0.011f, 0.052f, 0.012f, 0.14f, 0.11f, 0.09f, uvV = 0.15f)
            vb.addBox(side * 0.056f, -0.052f, 0.034f, 0.011f, 0.058f, 0.012f, 0.14f, 0.11f, 0.09f, uvV = 0.15f)
            vb.addBox(side * 0.054f, -0.058f, -0.024f, 0.012f, 0.066f, 0.016f, 0.14f, 0.11f, 0.09f, uvV = 0.15f)
            // Plump bright sunlit golden pollen basket on hind leg!
            vb.addEllipsoid(side * 0.058f, -0.066f, -0.026f, 0.022f, 0.024f, 0.022f, 2, 6, 1.00f, 0.86f, 0.14f, uvV = 0.15f)
        }

        // 5. FOUR shimmering translucent silvery-ivory veined wings (Forewing + Hindwing per side, uvV = 0.85f -> rapid GPU buzz!)
        for (side in floatArrayOf(-1f, 1f)) {
            val rx = side * 0.040f
            val ry = 0.076f
            // Larger swept Forewing
            val fA_x = rx;           val fA_y = ry;          val fA_z = 0.070f
            val fB_x = side * 0.26f; val fB_y = ry + 0.10f;  val fB_z = 0.040f
            val fC_x = side * 0.30f; val fC_y = ry + 0.08f;  val fC_z = -0.075f
            val fD_x = side * 0.15f; val fD_y = ry + 0.04f;  val fD_z = -0.095f
            // Smaller trailing Hindwing
            val hA_x = rx;           val hA_y = ry - 0.008f; val hA_z = 0.015f
            val hB_x = side * 0.19f; val hB_y = ry + 0.045f; val hB_z = -0.060f
            val hC_x = side * 0.17f; val hC_y = ry + 0.022f; val hC_z = -0.155f
            val hD_x = side * 0.07f; val hD_y = ry + 0.008f; val hD_z = -0.145f
            if (side > 0f) {
                vb.pushTri(fA_x, fA_y, fA_z, fB_x, fB_y, fB_z, fC_x, fC_y, fC_z, 0.95f, 0.98f, 1.00f, uvV = 0.85f, doubleSided = true)
                vb.pushTri(fA_x, fA_y, fA_z, fC_x, fC_y, fC_z, fD_x, fD_y, fD_z, 0.90f, 0.95f, 1.00f, uvV = 0.85f, doubleSided = true)
                vb.pushTri(hA_x, hA_y, hA_z, hB_x, hB_y, hB_z, hC_x, hC_y, hC_z, 0.92f, 0.96f, 1.00f, uvV = 0.85f, doubleSided = true)
                vb.pushTri(hA_x, hA_y, hA_z, hC_x, hC_y, hC_z, hD_x, hD_y, hD_z, 0.88f, 0.93f, 0.99f, uvV = 0.85f, doubleSided = true)
            } else {
                vb.pushTri(fA_x, fA_y, fA_z, fC_x, fC_y, fC_z, fB_x, fB_y, fB_z, 0.95f, 0.98f, 1.00f, uvV = 0.85f, doubleSided = true)
                vb.pushTri(fA_x, fA_y, fA_z, fD_x, fD_y, fD_z, fC_x, fC_y, fC_z, 0.90f, 0.95f, 1.00f, uvV = 0.85f, doubleSided = true)
                vb.pushTri(hA_x, hA_y, hA_z, hC_x, hC_y, hC_z, hB_x, hB_y, hB_z, 0.92f, 0.96f, 1.00f, uvV = 0.85f, doubleSided = true)
                vb.pushTri(hA_x, hA_y, hA_z, hD_x, hD_y, hD_z, hC_x, hC_y, hC_z, 0.88f, 0.93f, 0.99f, uvV = 0.85f, doubleSided = true)
            }
        }
        return vb.toArray()
    }

    // =========================================================================
    // 3. MASSIVE POLLINATOR SWARMS OVER ALL 74 FLOWER MEADOWS + ORCHARD & WILDFLOWER MEADOW
    // =========================================================================
    private val BUTTERFLY_SPECIES_TINTS = arrayOf(
        floatArrayOf(1.00f, 0.56f, 0.12f), // Monarch Tangerine
        floatArrayOf(0.22f, 0.72f, 1.00f), // Blue Morpho Azure
        floatArrayOf(1.00f, 0.92f, 0.24f), // Swallowtail Lemon
        floatArrayOf(1.00f, 0.44f, 0.78f), // Rose Pink Butterfly
        floatArrayOf(0.98f, 0.98f, 0.92f), // Pearl Cabbage White
        floatArrayOf(0.76f, 0.44f, 1.00f), // Amethyst Violet
        floatArrayOf(0.32f, 0.92f, 0.68f), // Emerald Birdwing
        floatArrayOf(1.00f, 0.34f, 0.38f)  // Scarlet Admiral
    )

    fun buildPollinatorSwarms(): List<PollinatorSwarm> {
        val swarms = ArrayList<PollinatorSwarm>(WorldGeography.flowerMeadowSites.size + 2)

        fun createSwarm(cx: Float, cz: Float, radius: Float, bCount: Int, beeCount: Int, seed: Int, isOuter: Boolean): PollinatorSwarm {
            val scaleMul = if (isOuter) 1.58f else 1.05f
            val butterflies = ArrayList<PollinatorActor>(bCount)
            for (i in 0 until bCount) {
                val a = hash01(seed, 100 + i) * TWO_PI
                val r = sqrt(hash01(seed, 200 + i)) * radius * 0.80f
                val tint = BUTTERFLY_SPECIES_TINTS[(seed + i) % BUTTERFLY_SPECIES_TINTS.size]
                butterflies.add(
                    PollinatorActor(
                        isBee = false,
                        localCx = cos(a) * r,
                        localCz = sin(a) * r,
                        orbitRx = (3.0f + hash01(seed, 300 + i) * 5.6f) * scaleMul,
                        orbitRz = (2.8f + hash01(seed, 400 + i) * 5.2f) * scaleMul,
                        orbitFreq = 0.22f + hash01(seed, 500 + i) * 0.24f,
                        phase = hash01(seed, 600 + i) * TWO_PI,
                        baseAlt = (1.35f + hash01(seed, 700 + i) * 1.75f) * scaleMul,
                        scale = (1.28f + hash01(seed, 800 + i) * 0.52f) * scaleMul,
                        tintR = tint[0], tintG = tint[1], tintB = tint[2]
                    )
                )
            }
            val bees = ArrayList<PollinatorActor>(beeCount)
            for (i in 0 until beeCount) {
                val a = hash01(seed + 17, 100 + i) * TWO_PI
                val r = sqrt(hash01(seed + 17, 200 + i)) * radius * 0.84f
                val targetAng = a + (hash01(seed + 17, 900 + i) - 0.5f) * 2.4f
                val hopDist = (2.8f + hash01(seed + 17, 950 + i) * 6.5f) * scaleMul
                bees.add(
                    PollinatorActor(
                        isBee = true,
                        localCx = cos(a) * r,
                        localCz = sin(a) * r,
                        orbitRx = (1.1f + hash01(seed + 17, 300 + i) * 2.2f) * scaleMul,
                        orbitRz = (1.1f + hash01(seed + 17, 400 + i) * 2.2f) * scaleMul,
                        orbitFreq = 0.48f + hash01(seed + 17, 500 + i) * 0.42f,
                        phase = hash01(seed + 17, 600 + i) * TWO_PI,
                        baseAlt = (0.78f + hash01(seed + 17, 700 + i) * 1.05f) * scaleMul,
                        scale = (1.22f + hash01(seed + 17, 800 + i) * 0.44f) * scaleMul,
                        tintR = 1f, tintG = 1f, tintB = 1f,
                        forageTargetDx = cos(targetAng) * hopDist,
                        forageTargetDz = sin(targetAng) * hopDist,
                        hoverFreq = 0.38f + hash01(seed + 17, 980 + i) * 0.30f
                    )
                )
            }
            return PollinatorSwarm(cx, cz, radius, isOuter, butterflies, bees)
        }

        // All 74 multi-continent Flower Meadows with thriving honeybee colonies & fluttering butterflies!
        for (fm in WorldGeography.flowerMeadowSites) {
            val isInner = abs(fm.x) < 600f && abs(fm.z) < 600f
            val bCnt = when {
                fm.id == "flower_south_grand" -> 30
                fm.id == "flower_hero" -> 24
                isInner -> 20
                else -> 16
            }
            val beeCnt = when {
                fm.id == "flower_south_grand" -> 54
                fm.id == "flower_hero" -> 44
                isInner -> 36
                else -> 28
            }
            swarms.add(createSwarm(fm.x, fm.z, fm.radius, bCnt, beeCnt, fm.seed, isOuter = !isInner))
        }
        // Bonus: thriving honeybees & butterflies over the Wildflower Meadow & Fruit Orchard!
        swarms.add(createSwarm(WorldGeography.MEADOW_X, WorldGeography.MEADOW_Z, 44f, 18, 28, 999, isOuter = false))
        swarms.add(createSwarm(WorldGeography.ORCHARD_X, WorldGeography.ORCHARD_Z, 24f, 8, 18, 1007, isOuter = false))

        return swarms
    }
}
