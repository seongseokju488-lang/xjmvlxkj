package com.example.anno3d

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class WorldMushroomFarmData(
    val matChunks: List<WorldMatChunk>,
    val shadowVerts: FloatArray,
    val waterVerts: FloatArray
)

data class MushroomWorkerUnitMesh(
    val bodyVerts: FloatArray,
    val coatVerts: FloatArray,
    val metalVerts: FloatArray
)

enum class MushroomWorkerRole {
    LOG_TENDER,
    SHED_HARVESTER,
    BASKET_PORTER
}

data class MushroomWorkerActor(
    val role: MushroomWorkerRole,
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
 * Ultra-Precision Anno 1800 Woodland Mushroom Cultivation Farm ("아노 버섯 재배장")
 * Sited on the shady NW Forest Edge at (MUSHROOM_FARM_X = -98, MUSHROOM_FARM_Z = -138),
 * strictly outside the locked ±72 x ±62 village, connected to the Sawmill & NW Corridor.
 *
 * Upgraded Architectural & Botanical Detail:
 * - 40m x 32m cobblestone & Tuscan-stone woodland compound with dressed ashlar fieldstone walls,
 *   beveled limestone coping, mortised oak split rails, corner wrought-iron lanterns, and twin arched
 *   woodland gatehouses topped with carved giant bulbous Porcini finials (ZERO green border strips!)
 * - North-Center: 2-Story Half-Timbered (Fachwerk) Spore-Inoculation & Drying Barn with ashlar stone
 *   cellar plinth, west cellar bulkhead hatch, diagonal oak St. Andrew's cross-bracing, corbeled
 *   jettied upper loft, recessed 6-pane casement windows with shutters & flower boxes, pitched roof
 *   dormers, octagonal louvered copper-spire humidity cupola, corbeled brick drying-kiln chimney &
 *   firebox, projecting 3D Porcini guild sign, attic hoist pulley, and garland-draped sorting veranda
 * - East Wing: Twin mist-cooled timber-truss & thick-thatch Mushroom Cultivation Pavilions with
 *   overhead copper misting pipes, hanging sawdust-spawn bags & 3-tier compost mushroom racks
 * - West Wing: Vine-draped Oak-Log Shiitake Pergola (4 A-frame bark-log rows with beeswax spawn plugs)
 *   + Artisanal Ashlar-Stone Springwater Log-Soaking Basin, Oak Cistern Pump & Inoculation Bench
 * - South Courtyard: Iron-strapped Compost & Sawdust Bays, Sun-Drying Trestles with mushroom garlands,
 *   Brass-Scale Weighing Table, and a True 10-Spoked Vertical-Wheel Mushroom Market Handcart
 * - 6 Living Alpha-Cutout Woodland Oaks & Yews (exact locked-village wind-sway foliage) ringed by wild mushrooms
 * - 8 Animated Articulated Mushroom Farmers (Log Tenders, Shed Harvesters & Basket Porters)
 */
object WorldMushroomFarmBuilder {

    private const val VERTEX_FLOATS = 11
    private const val TWO_PI = (PI * 2.0).toFloat()

    private fun lin(c: Float): Float = c.coerceIn(0f, 1f).pow(2.2f)

    internal fun renderedTerrainY(px: Float, pz: Float): Float =
        WorldMilitaryBarracksBuilder.renderedTerrainY(px, pz)

    fun buildMushroomFarm(): WorldMushroomFarmData {
        val m = ArsenalMeshBuilder(WorldGeography.MUSHROOM_FARM_X, WorldGeography.MUSHROOM_FARM_Z)

        buildCourtyardWallsAndMushroomGatehouses(m)
        buildHalfTimberedSporeAndDryingBarn(m)
        WorldMushroomFarmDetails.addCultivationPavilion(m, cx = 11.4f, cz = -7.6f, lenX = 11.6f, spanZ = 6.2f, seed = 0)
        WorldMushroomFarmDetails.addCultivationPavilion(m, cx = 11.4f, cz = 4.6f, lenX = 11.6f, spanZ = 6.2f, seed = 2)
        WorldMushroomFarmDetails.addOakLogShiitakeYardAndSoakingTrough(m)
        WorldMushroomFarmDetails.addSouthCourtyardPropsAndMarketCart(m)
        buildLivingWoodlandTreesAndWildMushroomRings(m)

        val built = m.build()
        return WorldMushroomFarmData(
            matChunks = built.matChunks,
            shadowVerts = built.shadowVerts,
            waterVerts = built.waterVerts
        )
    }

    // =========================================================================
    // 1. COURTYARD PAVING, ASHLAR FIELDSTONE WALLS & ARCHED MUSHROOM GATEHOUSES
    // =========================================================================

    private fun buildCourtyardWallsAndMushroomGatehouses(m: ArsenalMeshBuilder) {
        // Warm woodland cobblestone compound apron + Tuscan-stone dressed walkways (NO green borders!)
        m.addTerrainPavingQuad(
            MatId.STONE_LIGHT, -19.8f, -15.8f, 19.8f, 15.8f,
            0.048f, 0.25f, 0.72f, 0.70f, 0.62f, CustomWorldMat.MARKET_COBBLESTONE, subX = 8, subZ = 6
        )
        m.addTerrainPavingQuad(
            MatId.STONE_LIGHT, -2.6f, -3.2f, 2.6f, 16.0f,
            0.078f, 0.28f, 0.86f, 0.82f, 0.72f, CustomWorldMat.VINEYARD_TUSCAN_STONE, subX = 2, subZ = 6
        )
        m.addTerrainPavingQuad(
            MatId.STONE_LIGHT, -20.0f, -2.3f, 15.6f, 2.3f,
            0.078f, 0.28f, 0.86f, 0.82f, 0.72f, CustomWorldMat.VINEYARD_TUSCAN_STONE, subX = 7, subZ = 2
        )
        // Subtle flush central stone compass paving ring at main path crossroads (0.0, 0.0) — 100% flat & walkable
        val cY = m.gy(0f, 0f)
        m.addCylinder(MatId.STONE_LIGHT, 0f, cY + 0.052f, 0f, 2.15f, 2.10f, 0.042f, 12, 0.88f, 0.83f, 0.74f, CustomWorldMat.RALLY_PARADE_MOSAIC)

        // Low Dressed Fieldstone Perimeter Walls with beveled limestone coping & oak split-rail top fence
        fun wallRun(lcx: Float, lcz: Float, w: Float, d: Float, alongX: Boolean) {
            val wy = m.gy(lcx, lcz)
            m.addBox(MatId.STONE_LIGHT, lcx, wy - 0.22f, lcz, w, 1.02f, d, 0.74f, 0.72f, 0.65f, 0.42f, CustomWorldMat.FORTRESS_ASHLAR)
            m.addBox(MatId.STONE_LIGHT, lcx, wy + 0.78f, lcz, w + (if (alongX) 0.10f else 0.16f), 0.14f, d + (if (alongX) 0.16f else 0.10f), 0.86f, 0.83f, 0.76f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            // Mortised oak top fence rail running cleanly above the stone wall
            val railW = if (alongX) w - 0.4f else 0.12f
            val railD = if (alongX) 0.12f else d - 0.4f
            m.addBox(MatId.TIMBER_DARK, lcx, wy + 1.24f, lcz, railW, 0.11f, railD, 0.44f, 0.31f, 0.20f, 0.7f)
            val span = if (alongX) w else d
            val posts = (span / 3.8f).toInt().coerceAtLeast(2)
            for (p in 0..posts) {
                val frac = -0.46f + 0.92f * (p.toFloat() / posts)
                val px = if (alongX) lcx + frac * w else lcx
                val pz = if (alongX) lcz else lcz + frac * d
                val py = m.gy(px, pz)
                m.addBox(MatId.TIMBER_DARK, px, py + 0.88f, pz, 0.16f, 0.56f, 0.16f, 0.42f, 0.29f, 0.18f, 0.8f)
            }
        }
        wallRun(0f, -15.8f, 39.6f, 0.56f, alongX = true)      // North
        wallRun(19.8f, 0f, 0.56f, 31.6f, alongX = false)      // East
        wallRun(-11.1f, 15.8f, 17.4f, 0.56f, alongX = true)   // South-West
        wallRun(11.1f, 15.8f, 17.4f, 0.56f, alongX = true)    // South-East
        wallRun(-19.8f, -9.2f, 0.56f, 13.0f, alongX = false)  // West-North
        wallRun(-19.8f, 9.2f, 0.56f, 13.0f, alongX = false)   // West-South

        // Dressed Ashlar Corner Piers with oak lantern posts & wrought-iron frosted-glass lanterns!
        for ((cx, cz) in listOf(-19.8f to -15.8f, 19.8f to -15.8f, -19.8f to 15.8f, 19.8f to 15.8f)) {
            val py = m.gy(cx, cz)
            m.addBox(MatId.STONE_LIGHT, cx, py - 0.18f, cz, 1.05f, 1.62f, 1.05f, 0.78f, 0.76f, 0.69f, 0.48f, CustomWorldMat.FORTRESS_ASHLAR)
            m.addBox(MatId.STONE_LIGHT, cx, py + 1.42f, cz, 1.22f, 0.18f, 1.22f, 0.90f, 0.87f, 0.80f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            m.addBox(MatId.TIMBER_DARK, cx, py + 1.58f, cz, 0.24f, 0.68f, 0.24f, 0.42f, 0.29f, 0.19f, 0.75f)
            m.addWroughtIronLantern(cx, py + 2.26f, cz, scale = 1.05f, warmTint = true)
        }

        // Twin Arched Woodland Gatehouses crowned with Monumental Sculpted Porcini Finials!
        addWoodlandMushroomGatehouse(m, 0f, 15.8f, alongX = true)
        addWoodlandMushroomGatehouse(m, -19.8f, 0f, alongX = false)
    }

    private fun addWoodlandMushroomGatehouse(m: ArsenalMeshBuilder, cx: Float, cz: Float, alongX: Boolean) {
        val baseY = m.gy(cx, cz)
        val halfGap = 2.15f
        m.addShadowQuad(cx, cz, if (alongX) 3.4f else 1.8f, if (alongX) 1.8f else 3.4f, 0.46f)

        for (side in floatArrayOf(-1f, 1f)) {
            val px = if (alongX) cx + side * halfGap else cx
            val pz = if (alongX) cz else cz + side * halfGap
            // Stepped ashlar fieldstone gate pier + limestone plinth & abacus cap
            m.addBox(MatId.STONE_LIGHT, px, baseY - 0.22f, pz, 1.18f, 0.56f, 1.18f, 0.74f, 0.72f, 0.66f, 0.45f, CustomWorldMat.FORTRESS_PLINTH)
            m.addBox(MatId.STONE_LIGHT, px, baseY + 0.34f, pz, 0.98f, 2.26f, 0.98f, 0.80f, 0.78f, 0.71f, 0.46f, CustomWorldMat.FORTRESS_ASHLAR)
            m.addBox(MatId.STONE_LIGHT, px, baseY + 2.58f, pz, 1.20f, 0.22f, 1.20f, 0.92f, 0.89f, 0.82f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            // Monumental Carved Giant Porcini Finial on each gate pier!
            WorldMushroomFarmDetails.addBotanicalMushroom(
                m, px, baseY + 2.78f, pz,
                scale = 1.28f, species = MushroomSpecies.PORCINI, detailSegs = 10
            )
            // Heavy oak inner gatepost + curved knee braces supporting lintel arch
            val ix = if (alongX) px - side * 0.42f else px
            val iz = if (alongX) pz else pz - side * 0.42f
            m.addBox(MatId.TIMBER_DARK, ix, baseY + 0.12f, iz, 0.26f, 2.95f, 0.26f, 0.42f, 0.29f, 0.19f, 0.7f)
            if (alongX) {
                m.addBeam(MatId.TIMBER_DARK, ix, baseY + 2.15f, iz, ix - side * 0.82f, baseY + 3.00f, iz, 0.085f, 0.085f, 5, 0.44f, 0.31f, 0.19f)
            } else {
                m.addBeam(MatId.TIMBER_DARK, ix, baseY + 2.15f, iz, ix, baseY + 3.00f, iz - side * 0.82f, 0.085f, 0.085f, 5, 0.44f, 0.31f, 0.19f)
            }
        }

        // Heavy oak timber lintel + overhanging mossy-slate gatehouse gable roof + hanging iron lantern
        if (alongX) {
            m.addBox(MatId.TIMBER_DARK, cx, baseY + 2.96f, cz, halfGap * 2f + 0.65f, 0.34f, 0.44f, 0.42f, 0.29f, 0.19f, 0.65f)
            // Gilded farm plaque centered on gate lintel
            m.addBox(MatId.CANVAS_COLOR, cx, baseY + 3.02f, cz + 0.24f, 1.48f, 0.24f, 0.06f, 0.90f, 0.75f, 0.30f, 0.8f, CustomWorldMat.PALACE_GOLD)
            WorldMushroomFarmDetails.addThickGableRoof(
                m, MatId.ROOF_SLATE, cx, baseY + 3.26f, cz,
                halfGap * 2f + 1.65f, 1.72f, 0.86f, ridgeAlongX = true,
                r = 0.36f, g = 0.44f, b = 0.42f,
                drawGables = true, gableMat = MatId.TIMBER_DARK, gableR = 0.44f, gableG = 0.31f, gableB = 0.20f,
                drawRafterTails = true, drawCrossedWindBoards = true, roofThickness = 0.16f
            )
        } else {
            m.addBox(MatId.TIMBER_DARK, cx, baseY + 2.96f, cz, 0.44f, 0.34f, halfGap * 2f + 0.65f, 0.42f, 0.29f, 0.19f, 0.65f)
            m.addBox(MatId.CANVAS_COLOR, cx - 0.24f, baseY + 3.02f, cz, 0.06f, 0.24f, 1.48f, 0.90f, 0.75f, 0.30f, 0.8f, CustomWorldMat.PALACE_GOLD)
            WorldMushroomFarmDetails.addThickGableRoof(
                m, MatId.ROOF_SLATE, cx, baseY + 3.26f, cz,
                1.72f, halfGap * 2f + 1.65f, 0.86f, ridgeAlongX = false,
                r = 0.36f, g = 0.44f, b = 0.42f,
                drawGables = true, gableMat = MatId.TIMBER_DARK, gableR = 0.44f, gableG = 0.31f, gableB = 0.20f,
                drawRafterTails = false, roofThickness = 0.16f
            )
        }
        // Wrought-iron lantern suspended by iron rod beneath gate lintel
        m.addBeam(MatId.CANVAS_COLOR, cx, baseY + 2.96f, cz, cx, baseY + 2.66f, cz, 0.022f, 0.022f, 4, 0.24f, 0.26f, 0.30f, CustomWorldMat.SMELTER_IRON)
        m.addWroughtIronLantern(cx, baseY + 2.26f, cz, scale = 0.90f, warmTint = true)
    }

    // =========================================================================
    // 2. NORTH-CENTER: 2-STORY HALF-TIMBERED SPORE-INOCULATION & DRYING BARN
    // =========================================================================

    private fun buildHalfTimberedSporeAndDryingBarn(m: ArsenalMeshBuilder) {
        val bx = -1.2f; val bz = -9.4f
        val bw = 12.2f; val bd = 7.8f
        val hw = bw * 0.5f; val hd = bd * 0.5f
        val by = m.gy(bx, bz)
        m.addShadowQuad(bx, bz + 0.6f, bw * 0.65f, bd * 0.74f, 0.54f)

        // A. Cool Subterranean Ashlar Stone Cellar Plinth + Corner Quoins + West Cellar Bulkhead Hatch!
        m.addBox(MatId.STONE_LIGHT, bx, by - 0.38f, bz, bw + 0.64f, 1.24f, bd + 0.64f, 0.75f, 0.73f, 0.66f, 0.42f, CustomWorldMat.FORTRESS_ASHLAR)
        m.addBox(MatId.STONE_LIGHT, bx, by + 0.84f, bz, bw + 0.80f, 0.16f, bd + 0.80f, 0.88f, 0.85f, 0.78f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        // Dressed limestone corner quoins on the ground floor
        for (sx in floatArrayOf(-1f, 1f)) {
            for (sz in floatArrayOf(-1f, 1f)) {
                for (q in 0..4) {
                    val qw = if (q % 2 == 0) 0.56f else 0.38f
                    val qd = if (q % 2 == 0) 0.38f else 0.56f
                    m.addBox(MatId.STONE_LIGHT, bx + sx * (hw - 0.04f), by + 1.00f + q * 0.56f, bz + sz * (hd - 0.04f), qw, 0.48f, qd, 0.88f, 0.85f, 0.77f, 0.6f, CustomWorldMat.PALACE_LIMESTONE)
                }
            }
        }
        // West Cellar Bulkhead Hatch (angled oak double-doors leading down into cool mushroom-spawn cellar!)
        val celX = bx - hw - 0.72f
        m.addBox(MatId.STONE_LIGHT, celX, by - 0.10f, bz + 1.25f, 1.24f, 0.72f, 1.92f, 0.74f, 0.72f, 0.65f, 0.5f, CustomWorldMat.FORTRESS_ASHLAR)
        m.addQuad(MatId.TIMBER_DARK, celX - 0.64f, by + 0.44f, bz + 2.15f, celX + 0.56f, by + 1.04f, bz + 2.15f, celX + 0.56f, by + 1.04f, bz + 0.35f, celX - 0.64f, by + 0.44f, bz + 0.35f, 0f, 0f, 2f, 2f, 0.46f, 0.32f, 0.20f)
        m.addBeam(MatId.CANVAS_COLOR, celX - 0.58f, by + 0.49f, bz + 1.25f, celX + 0.52f, by + 1.06f, bz + 1.25f, 0.024f, 0.024f, 4, 0.26f, 0.28f, 0.32f, CustomWorldMat.SMELTER_IRON)

        // B. Ground-Floor Lime Plaster & Jettied Overhanging 2nd-Floor Half-Timbered (Fachwerk) Drying Loft!
        m.addBox(MatId.WALL_CREAM, bx, by + 0.98f, bz, bw, 3.06f, bd, 0.92f, 0.87f, 0.76f, 0.42f)
        val upW = bw + 0.76f; val upD = bd + 0.76f
        val upHW = upW * 0.5f; val upHD = upD * 0.5f
        m.addBox(MatId.WALL_CREAM, bx, by + 4.02f, bz, upW, 2.74f, upD, 0.94f, 0.89f, 0.78f, 0.42f)

        // Heavy Oak Belt Beams, Eaves Plate, Carved Jetty Corbels & Full Fachwerk Post-and-Diagonal Cross-Bracing!
        m.addBox(MatId.TIMBER_DARK, bx, by + 3.92f, bz, upW + 0.16f, 0.26f, upD + 0.16f, 0.40f, 0.28f, 0.17f, 0.6f)
        m.addBox(MatId.TIMBER_DARK, bx, by + 6.66f, bz, upW + 0.20f, 0.24f, upD + 0.20f, 0.40f, 0.28f, 0.17f, 0.6f)
        // Mid-story horizontal timber rail on 2nd floor
        m.addBox(MatId.TIMBER_DARK, bx, by + 5.10f, bz, upW + 0.08f, 0.14f, upD + 0.08f, 0.42f, 0.29f, 0.18f, 0.65f)

        val bays = 4
        for (ix in 0..bays) {
            val px = bx - hw + bw * (ix.toFloat() / bays)
            val upPx = bx - upHW + upW * (ix.toFloat() / bays)
            for (sz in floatArrayOf(-1f, 1f)) {
                // Ground-floor & upper-floor vertical Fachwerk posts
                m.addBox(MatId.TIMBER_DARK, px, by + 0.98f, bz + sz * (hd + 0.04f), 0.24f, 3.04f, 0.16f, 0.40f, 0.28f, 0.18f, 0.7f)
                m.addBox(MatId.TIMBER_DARK, upPx, by + 4.02f, bz + sz * (upHD + 0.04f), 0.24f, 2.74f, 0.16f, 0.40f, 0.28f, 0.18f, 0.7f)
                // Carved oak jetty corbel bracket supporting the overhanging 2nd floor!
                m.addBeam(MatId.TIMBER_DARK, px, by + 3.44f, bz + sz * hd, upPx, by + 4.02f, bz + sz * (upHD + 0.02f), 0.085f, 0.085f, 5, 0.44f, 0.30f, 0.19f)
                // Authentic 45-degree Fachwerk diagonal braces on outer bays (left & right corners!)
                if (ix == 0) {
                    m.addBeam(MatId.TIMBER_DARK, upPx + 0.08f, by + 4.14f, bz + sz * (upHD + 0.06f), upPx + 1.15f, by + 5.14f, bz + sz * (upHD + 0.06f), 0.065f, 0.065f, 5, 0.42f, 0.29f, 0.18f)
                    m.addBeam(MatId.TIMBER_DARK, upPx + 0.08f, by + 5.18f, bz + sz * (upHD + 0.06f), upPx + 1.15f, by + 6.62f, bz + sz * (upHD + 0.06f), 0.065f, 0.065f, 5, 0.42f, 0.29f, 0.18f)
                } else if (ix == bays) {
                    m.addBeam(MatId.TIMBER_DARK, upPx - 0.08f, by + 4.14f, bz + sz * (upHD + 0.06f), upPx - 1.15f, by + 5.14f, bz + sz * (upHD + 0.06f), 0.065f, 0.065f, 5, 0.42f, 0.29f, 0.18f)
                    m.addBeam(MatId.TIMBER_DARK, upPx - 0.08f, by + 5.18f, bz + sz * (upHD + 0.06f), upPx - 1.15f, by + 6.62f, bz + sz * (upHD + 0.06f), 0.065f, 0.065f, 5, 0.42f, 0.29f, 0.18f)
                }
            }
        }
        // End-wall Fachwerk vertical posts & gable-end timber king-post trusses (West & East)
        for (sx in floatArrayOf(-1f, 1f)) {
            for (iz in -1..1) {
                val pz = bz + iz * (upHD * 0.54f)
                m.addBox(MatId.TIMBER_DARK, bx + sx * (upHW + 0.04f), by + 4.02f, pz, 0.16f, 2.74f, 0.22f, 0.40f, 0.28f, 0.18f, 0.7f)
            }
            // Gable triangle decorative half-timber king-post + angled struts
            val gx = bx + sx * (upHW + 0.04f)
            m.addBox(MatId.TIMBER_DARK, gx, by + 6.76f, bz, 0.16f, 3.25f, 0.20f, 0.40f, 0.28f, 0.18f, 0.7f)
            m.addBox(MatId.TIMBER_DARK, gx, by + 8.15f, bz, 0.16f, 0.16f, upD * 0.58f, 0.40f, 0.28f, 0.18f, 0.7f)
            m.addBeam(MatId.TIMBER_DARK, gx, by + 6.86f, bz, gx, by + 8.22f, bz + 1.55f, 0.065f, 0.065f, 5, 0.42f, 0.29f, 0.18f)
            m.addBeam(MatId.TIMBER_DARK, gx, by + 6.86f, bz, gx, by + 8.22f, bz - 1.55f, 0.065f, 0.065f, 5, 0.42f, 0.29f, 0.18f)
        }

        // C. Recessed Arched Double Oak Main Doorway + Stone Steps + Flanking Wrought-Iron Lanterns!
        val doorZ = bz + hd
        m.addBox(MatId.STONE_LIGHT, bx, by + 0.04f, doorZ + 0.62f, 2.85f, 0.46f, 0.92f, 0.84f, 0.81f, 0.74f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.STONE_LIGHT, bx, by + 0.48f, doorZ + 0.42f, 2.48f, 0.48f, 0.58f, 0.88f, 0.85f, 0.78f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        // Carved stone door surround + keystone
        m.addBox(MatId.STONE_LIGHT, bx - 1.05f, by + 0.96f, doorZ + 0.10f, 0.26f, 2.46f, 0.26f, 0.88f, 0.85f, 0.78f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.STONE_LIGHT, bx + 1.05f, by + 0.96f, doorZ + 0.10f, 0.26f, 2.46f, 0.26f, 0.88f, 0.85f, 0.78f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.STONE_LIGHT, bx, by + 3.36f, doorZ + 0.12f, 2.48f, 0.28f, 0.30f, 0.90f, 0.87f, 0.80f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
        m.addTaperedBox(MatId.STONE_LIGHT, bx, by + 3.32f, doorZ + 0.16f, 0.28f, 0.28f, 0.38f, 0.30f, 0.36f, 0.94f, 0.91f, 0.84f, 0.6f, CustomWorldMat.PALACE_LIMESTONE)
        // Recessed heavy double-leaf oak plank doors + iron strap hinges & ring pulls
        m.addBox(MatId.TIMBER_DARK, bx, by + 0.98f, doorZ + 0.04f, 1.88f, 2.40f, 0.12f, 0.38f, 0.25f, 0.15f, 0.7f)
        m.addBox(MatId.TIMBER_DARK, bx, by + 0.98f, doorZ + 0.11f, 0.07f, 2.38f, 0.05f, 0.28f, 0.18f, 0.11f, 0.8f)
        for (side in floatArrayOf(-1f, 1f)) {
            for (hy in floatArrayOf(1.52f, 2.86f)) {
                m.addBox(MatId.CANVAS_COLOR, bx + side * 0.62f, by + hy, doorZ + 0.12f, 0.64f, 0.07f, 0.04f, 0.24f, 0.26f, 0.30f, 0.8f, CustomWorldMat.SMELTER_IRON)
            }
            m.addSphere(MatId.CANVAS_COLOR, bx + side * 0.18f, by + 2.08f, doorZ + 0.15f, 0.065f, 0.065f, 0.05f, 3, 5, 0.92f, 0.76f, 0.30f, CustomWorldMat.PALACE_GOLD)
            m.addWroughtIronLantern(bx + side * 1.48f, by + 2.66f, doorZ + 0.30f, scale = 0.86f, warmTint = true)
        }

        // D. Authentic Recessed 6-Pane European Casement Windows (Shutters, Curtains & Flower Boxes!)
        // Ground-floor flanking south windows (with iron cellar/workshop grilles)
        for (wxOff in floatArrayOf(-4.2f, 4.2f)) {
            m.addCasementWindowZ(bx + wxOff, by + 2.34f, bz + hd, 1.32f, 1.38f, facingSouth = true, ironGrille = true, withShutters = true, withFlowerBox = false)
        }
        // 2nd-Floor drying loft south windows (4 lush shuttered windows with red-geranium flower boxes!)
        for (wxOff in floatArrayOf(-4.5f, -1.6f, 1.6f, 4.5f)) {
            m.addCasementWindowZ(bx + wxOff, by + 5.42f, bz + upHD, 1.24f, 1.38f, facingSouth = true, ironGrille = false, withShutters = true, withFlowerBox = true)
        }
        // North facade windows (ground & 2nd floor)
        for (wxOff in floatArrayOf(-3.8f, 0.0f, 3.8f)) {
            m.addCasementWindowZ(bx + wxOff, by + 2.38f, bz - hd, 1.24f, 1.32f, facingSouth = false, ironGrille = true, withShutters = true)
            m.addCasementWindowZ(bx + wxOff, by + 5.42f, bz - upHD, 1.24f, 1.34f, facingSouth = false, ironGrille = false, withShutters = true)
        }
        // West & East gable-end windows
        m.addCasementWindowX(bx - upHW, by + 5.42f, bz - 1.4f, 1.18f, 1.32f, facingEast = false)
        m.addCasementWindowX(bx - upHW, by + 5.42f, bz + 1.4f, 1.18f, 1.32f, facingEast = false)
        m.addCasementWindowX(bx + upHW, by + 5.42f, bz, 1.26f, 1.36f, facingEast = true)

        // E. Projecting Wrought-Iron & Gilded 3D Giant Porcini Guild Signboard + West Attic Hoist Pulley!
        val signZ = bz + upHD + 0.14f
        m.addBox(MatId.TIMBER_DARK, bx, by + 4.18f, signZ, 2.36f, 0.96f, 0.16f, 0.44f, 0.30f, 0.19f, 0.65f)
        m.addBox(MatId.CANVAS_COLOR, bx, by + 4.24f, signZ + 0.08f, 2.16f, 0.84f, 0.04f, 0.22f, 0.38f, 0.22f, 0.7f, CustomWorldMat.RALLY_VELVET_DAMASK)
        m.addBox(MatId.CANVAS_COLOR, bx, by + 4.20f, signZ + 0.07f, 2.26f, 0.06f, 0.06f, 0.92f, 0.76f, 0.30f, 0.8f, CustomWorldMat.PALACE_GOLD)
        m.addBox(MatId.CANVAS_COLOR, bx, by + 5.06f, signZ + 0.07f, 2.26f, 0.06f, 0.06f, 0.92f, 0.76f, 0.30f, 0.8f, CustomWorldMat.PALACE_GOLD)
        WorldMushroomFarmDetails.addBotanicalMushroom(m, bx, by + 4.26f, signZ + 0.24f, scale = 0.88f, species = MushroomSpecies.PORCINI, detailSegs = 8)
        WorldMushroomFarmDetails.addBotanicalMushroom(m, bx - 0.66f, by + 4.30f, signZ + 0.18f, scale = 0.54f, species = MushroomSpecies.CHANTERELLE, detailSegs = 6)
        WorldMushroomFarmDetails.addBotanicalMushroom(m, bx + 0.66f, by + 4.30f, signZ + 0.18f, scale = 0.54f, species = MushroomSpecies.CHANTERELLE, detailSegs = 6)

        // West Gable Attic Hoist Beam with Iron Pulley & Suspended Mushroom Harvest Basket!
        val hoistX0 = bx - upHW - 0.10f; val hoistX1 = bx - upHW - 1.38f
        val hoistY = by + 8.65f
        m.addBeam(MatId.TIMBER_DARK, hoistX0, hoistY, bz, hoistX1, hoistY, bz, 0.10f, 0.085f, 6, 0.42f, 0.29f, 0.18f, capEnds = true)
        m.addBeam(MatId.TIMBER_DARK, hoistX0, hoistY - 0.88f, bz, hoistX1 + 0.28f, hoistY - 0.04f, bz, 0.065f, 0.065f, 5, 0.42f, 0.29f, 0.18f)
        m.addCylinder(MatId.CANVAS_COLOR, hoistX1 + 0.16f, hoistY - 0.26f, bz, 0.14f, 0.14f, 0.08f, 8, 0.28f, 0.30f, 0.34f, CustomWorldMat.SMELTER_IRON)
        m.addBeam(MatId.TIMBER_BARN, hoistX1 + 0.16f, hoistY - 0.26f, bz, hoistX1 + 0.16f, by + 5.60f, bz, 0.018f, 0.018f, 4, 0.74f, 0.62f, 0.40f)
        WorldMushroomFarmDetails.addWovenMushroomBasket(m, hoistX1 + 0.16f, by + 5.00f, bz, 0.42f, MushroomSpecies.PORCINI, handleYaw = 0f)

        // F. Steep Mossy-Slate Gable Roof + 2 South Dormers + Octagonal Copper Cupola + Brick Drying-Kiln Chimney!
        WorldMushroomFarmDetails.addThickGableRoof(
            m, MatId.ROOF_SLATE, bx, by + 6.72f, bz,
            upW + 1.48f, upD + 1.48f, 3.55f, ridgeAlongX = true,
            r = 0.34f, g = 0.44f, b = 0.41f,
            gableMat = MatId.WALL_CREAM, gableR = 0.92f, gableG = 0.87f, gableB = 0.76f,
            drawGables = true, drawRafterTails = true, drawCrossedWindBoards = true, roofThickness = 0.22f
        )
        // Two charming pitched south roof dormers illuminating the drying attic!
        for (dx in floatArrayOf(-3.4f, 3.4f)) {
            val dCx = bx + dx; val dCz = bz + upHD * 0.66f; val dY = by + 7.56f
            m.addBox(MatId.WALL_CREAM, dCx, dY, dCz, 1.56f, 1.38f, 1.45f, 0.92f, 0.87f, 0.76f, 0.55f)
            m.addCasementWindowZ(dCx, dY + 0.72f, dCz + 0.72f, 0.88f, 0.96f, facingSouth = true, withShutters = false)
            WorldMushroomFarmDetails.addThickGableRoof(
                m, MatId.ROOF_SLATE, dCx, dY + 1.34f, dCz + 0.10f,
                1.92f, 1.88f, 0.76f, ridgeAlongX = false,
                r = 0.36f, g = 0.46f, b = 0.43f,
                drawGables = true, drawRafterTails = false, roofThickness = 0.12f
            )
        }

        // Octagonal Louvered Humidity-Ventilation Cupola with Ribbed Verdigris-Copper Spire & Gilded Finial!
        val cupY = by + 10.02f
        m.addBox(MatId.TIMBER_DARK, bx, cupY - 0.18f, bz, 2.38f, 0.68f, 2.38f, 0.42f, 0.29f, 0.18f, 0.6f)
        m.addCylinder(MatId.TIMBER_DARK, bx, cupY + 0.48f, bz, 1.18f, 1.18f, 0.18f, 8, 0.44f, 0.31f, 0.20f)
        // 8 cupola columns + warm glowing frosted-glass & slatted louver core
        m.addCylinder(MatId.CANVAS_COLOR, bx, cupY + 0.64f, bz, 0.92f, 0.92f, 1.34f, 8, 0.96f, 0.84f, 0.56f, capTop = false)
        for (k in 0 until 8) {
            val a = k * (TWO_PI / 8f) + 0.39f
            m.addBox(MatId.TIMBER_DARK, bx + cos(a) * 1.04f, cupY + 0.64f, bz + sin(a) * 1.04f, 0.15f, 1.40f, 0.15f, 0.42f, 0.29f, 0.18f, 0.8f)
        }
        // Horizontal louver rings around cupola lantern
        for (ly in floatArrayOf(0.92f, 1.24f, 1.56f)) {
            m.addCylinder(MatId.TIMBER_BARN, bx, cupY + ly, bz, 1.02f, 0.98f, 0.08f, 8, 0.56f, 0.40f, 0.24f, capTop = false)
        }
        m.addCylinder(MatId.TIMBER_DARK, bx, cupY + 2.02f, bz, 1.26f, 1.22f, 0.16f, 8, 0.40f, 0.28f, 0.18f)
        // Two-stage curved Verdigris-Copper Octagonal Spire + Gilded Orb & Mushroom Weathervane!
        m.addCylinder(MatId.ROOF_COPPER, bx, cupY + 2.16f, bz, 1.24f, 0.62f, 0.92f, 8, 0.24f, 0.58f, 0.50f, capTop = false)
        m.addCone(MatId.ROOF_COPPER, bx, cupY + 3.06f, bz, 0.64f, 1.18f, 8, 0.28f, 0.64f, 0.55f)
        m.addSphere(MatId.CANVAS_COLOR, bx, cupY + 4.30f, bz, 0.15f, 0.15f, 0.15f, 3, 6, 0.96f, 0.80f, 0.30f, CustomWorldMat.PALACE_GOLD)
        m.addCylinder(MatId.CANVAS_COLOR, bx, cupY + 4.42f, bz, 0.025f, 0.020f, 0.66f, 5, 0.96f, 0.80f, 0.30f, CustomWorldMat.PALACE_GOLD)
        m.addBeam(MatId.CANVAS_COLOR, bx - 0.38f, cupY + 4.86f, bz, bx + 0.42f, cupY + 4.86f, bz, 0.022f, 0.018f, 4, 0.96f, 0.80f, 0.30f, CustomWorldMat.PALACE_GOLD)

        // Corbeled Red-Brick Drying-Kiln Chimney + Exterior Drying-Stove Firebox on East Wall!
        val chX = bx + 4.55f; val chZ = bz - 1.65f
        // Exterior brick firebox stove buttressing the east wall (feeds warm dry air into the drying loft!)
        val fbX = bx + hw + 0.64f; val fbZ = bz - 1.65f
        m.addBox(MatId.CHIMNEY_BRICK, fbX, by - 0.10f, fbZ, 1.38f, 2.55f, 2.05f, 0.84f, 0.46f, 0.34f, 0.55f, CustomWorldMat.SMELTER_BRICK)
        m.addTaperedBox(MatId.CHIMNEY_BRICK, fbX, by + 2.45f, fbZ, 1.38f, 2.05f, 0.65f, 1.32f, 1.15f, 0.82f, 0.44f, 0.32f, 0.55f, CustomWorldMat.SMELTER_BRICK)
        m.addBox(MatId.CANVAS_COLOR, fbX + 0.70f, by + 0.42f, fbZ, 0.08f, 0.86f, 0.88f, 0.24f, 0.26f, 0.30f, 0.8f, CustomWorldMat.SMELTER_IRON)
        m.addBox(MatId.CANVAS_COLOR, fbX + 0.74f, by + 0.54f, fbZ, 0.04f, 0.36f, 0.52f, 0.98f, 0.52f, 0.16f, 0.8f, CustomWorldMat.SMELTER_MOLTEN)
        // Tall iron-banded corbeled brick chimney rising through roof
        m.addBox(MatId.CHIMNEY_BRICK, chX, by + 7.20f, chZ, 1.24f, 4.15f, 1.24f, 0.84f, 0.46f, 0.34f, 0.52f, CustomWorldMat.SMELTER_BRICK)
        for (iy in floatArrayOf(8.6f, 10.2f)) {
            m.addBox(MatId.CANVAS_COLOR, chX, by + iy, chZ, 1.32f, 0.09f, 1.32f, 0.26f, 0.28f, 0.32f, 0.8f, CustomWorldMat.SMELTER_IRON)
        }
        m.addBox(MatId.STONE_LIGHT, chX, by + 11.32f, chZ, 1.54f, 0.26f, 1.54f, 0.88f, 0.85f, 0.78f, 0.55f, CustomWorldMat.PALACE_LIMESTONE)
        // Twin terracotta flue chimney pots!
        for (pzOff in floatArrayOf(-0.30f, 0.30f)) {
            m.addCylinder(MatId.ROOF_TERRACOTTA, chX, by + 11.56f, chZ + pzOff, 0.22f, 0.18f, 0.58f, 8, 0.86f, 0.48f, 0.28f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE, capTop = false)
            m.addCylinder(MatId.ROOF_TERRACOTTA, chX, by + 12.10f, chZ + pzOff, 0.21f, 0.22f, 0.09f, 8, 0.88f, 0.50f, 0.30f, CustomWorldMat.VINEYARD_TERRACOTTA_TILE, capTop = false)
        }

        // G. Full-Width Shaded Timber Sorting Veranda + Hanging Mushroom Garlands + Overflowing Sorting Benches!
        val verZ0 = bz + hd
        val verZ1 = verZ0 + 3.25f
        val verPosts = floatArrayOf(-5.7f, -2.0f, 2.0f, 5.7f)
        // Dressed flagstone veranda deck
        m.addBox(MatId.STONE_LIGHT, bx, by - 0.10f, (verZ0 + verZ1) * 0.5f, bw + 0.5f, 0.26f, 3.45f, 0.82f, 0.79f, 0.71f, 0.4f, CustomWorldMat.VINEYARD_TUSCAN_STONE)
        for ((idx, pxOff) in verPosts.withIndex()) {
            val px = bx + pxOff
            m.addBox(MatId.STONE_LIGHT, px, by + 0.14f, verZ1, 0.38f, 0.28f, 0.38f, 0.86f, 0.83f, 0.76f, 0.6f, CustomWorldMat.PALACE_LIMESTONE)
            m.addBox(MatId.TIMBER_DARK, px, by + 0.40f, verZ1, 0.24f, 2.72f, 0.24f, 0.42f, 0.29f, 0.18f, 0.65f)
            // Knee braces at veranda eaves
            if (idx < verPosts.lastIndex) {
                m.addBeam(MatId.TIMBER_DARK, px + 0.08f, by + 2.50f, verZ1, px + 0.68f, by + 3.08f, verZ1, 0.062f, 0.062f, 5, 0.44f, 0.30f, 0.19f)
            }
            if (idx > 0) {
                m.addBeam(MatId.TIMBER_DARK, px - 0.08f, by + 2.50f, verZ1, px - 0.68f, by + 3.08f, verZ1, 0.062f, 0.062f, 5, 0.44f, 0.30f, 0.19f)
            }
        }
        // Veranda eaves beam + exposed lean-to rafters + thick layered reed-thatch roof
        m.addBox(MatId.TIMBER_DARK, bx, by + 3.04f, verZ1, bw + 0.50f, 0.20f, 0.24f, 0.42f, 0.29f, 0.18f, 0.65f)
        for (r in 0..8) {
            val rx = bx - hw + bw * (r / 8f)
            m.addBeam(MatId.TIMBER_DARK, rx, by + 3.88f, verZ0, rx, by + 3.00f, verZ1 + 0.48f, 0.062f, 0.062f, 5, 0.44f, 0.31f, 0.19f)
        }
        m.addQuad(
            MatId.ROOF_THATCH,
            bx - hw - 0.45f, by + 3.98f, verZ0,
            bx - hw - 0.45f, by + 3.08f, verZ1 + 0.56f,
            bx + hw + 0.45f, by + 3.08f, verZ1 + 0.56f,
            bx + hw + 0.45f, by + 3.98f, verZ0,
            0f, 0f, 4.4f, 1.5f, 0.70f, 0.62f, 0.44f
        )
        m.addBox(MatId.TIMBER_DARK, bx, by + 2.98f, verZ1 + 0.54f, bw + 0.96f, 0.14f, 0.12f, 0.44f, 0.30f, 0.19f, 0.7f)
        // Festive hanging garlands of drying forest mushrooms draped between the veranda bays!
        WorldMushroomFarmDetails.addDryingMushroomGarland(m, bx - 5.55f, by + 2.98f, verZ1 + 0.08f, bx - 2.15f, by + 2.98f, verZ1 + 0.08f, sag = 0.34f, count = 8, seed = 1)
        WorldMushroomFarmDetails.addDryingMushroomGarland(m, bx + 2.15f, by + 2.98f, verZ1 + 0.08f, bx + 5.55f, by + 2.98f, verZ1 + 0.08f, sag = 0.34f, count = 8, seed = 3)

        // Twin Veranda Sorting Benches + 6 Heaped Woven Mushroom Baskets + Stenciled Wooden Crates!
        for (side in floatArrayOf(-1f, 1f)) {
            val sCx = bx + side * 3.85f
            val sCz = verZ0 + 1.48f
            m.addBox(MatId.TIMBER_BARN, sCx, by + 0.86f, sCz, 3.25f, 0.13f, 1.08f, 0.60f, 0.44f, 0.26f, 0.55f)
            for (lxOff in floatArrayOf(-1.42f, 1.42f)) {
                m.addBox(MatId.TIMBER_DARK, sCx + lxOff, by + 0.16f, sCz - 0.42f, 0.12f, 0.70f, 0.12f, 0.42f, 0.29f, 0.18f, 0.8f)
                m.addBox(MatId.TIMBER_DARK, sCx + lxOff, by + 0.16f, sCz + 0.42f, 0.12f, 0.70f, 0.12f, 0.42f, 0.29f, 0.18f, 0.8f)
            }
            val spp = arrayOf(MushroomSpecies.PORCINI, MushroomSpecies.BUTTON, MushroomSpecies.CHANTERELLE, MushroomSpecies.SHIITAKE, MushroomSpecies.OYSTER, MushroomSpecies.CREMINI)
            for (k in 0..2) {
                val sp = spp[(if (side < 0f) k else k + 3) % spp.size]
                WorldMushroomFarmDetails.addWovenMushroomBasket(m, sCx - 1.02f + k * 1.02f, by + 0.99f, sCz, 0.36f, sp, handleYaw = k * 0.5f)
            }
        }
    }

    // =========================================================================
    // 3. LIVING ALPHA-CUTOUT WOODLAND OAKS, YEWS & WILD FOREST MUSHROOM RINGS
    // =========================================================================

    private fun buildLivingWoodlandTreesAndWildMushroomRings(m: ArsenalMeshBuilder) {
        // Real alpha-cutout living oaks & yews (exact locked-village wind-sway foliage — ZERO blobby spheres!)
        val oakSpots = listOf(
            Triple(-17.6f, -13.8f, 1.15f),
            Triple(17.6f, -13.6f, 1.10f),
            Triple(-17.8f, 13.8f, 1.04f),
            Triple(17.8f, 14.0f, 1.08f)
        )
        for ((idx, spot) in oakSpots.withIndex()) {
            val (tx, tz, sc) = spot
            m.addLivingOakTree(tx, tz, scale = sc, seed = idx + 3)
            addWildMushroomRootRing(m, tx, tz, sc, idx)
        }
        // Shady English Yew framing the north side between pergola and barn + SE hedge accent
        m.addLivingYewTree(-7.8f, -14.2f, height = 6.4f, seed = 5)
        addWildMushroomRootRing(m, -7.8f, -14.2f, 0.90f, 5)
        m.addLivingYewTree(6.2f, -14.2f, height = 5.8f, seed = 7)
        addWildMushroomRootRing(m, 6.2f, -14.2f, 0.85f, 7)
    }

    /** Wild woodland fern sprays & sculpted fairy-ring mushrooms sprouting around oak/yew tree roots! */
    private fun addWildMushroomRootRing(m: ArsenalMeshBuilder, tx: Float, tz: Float, scale: Float, seed: Int) {
        val baseY = m.gy(tx, tz)
        // Low woodland fern sprays hugging the gnarled roots
        for (f in 0..3) {
            val a = f * 1.57f + seed * 0.42f
            m.addLeafBoughCard(tx + cos(a) * 0.95f * scale, baseY + 0.32f, tz + sin(a) * 0.95f * scale, 0.85f * scale, 0.56f * scale, a + 1.57f, 0.55f, 0.24f, 0.52f, 0.19f, row = 1, col = f % 3)
        }
        // Cluster of 4 sculpted wild Porcini & Chanterelles sprouting in the mossy shade
        for (k in 0..3) {
            val ang = k * 1.62f + seed * 0.7f
            val mx = tx + cos(ang) * (0.86f + (k % 2) * 0.26f) * scale
            val mz = tz + sin(ang) * (0.86f + (k % 2) * 0.26f) * scale
            val sp = if ((k + seed) % 2 == 0) MushroomSpecies.PORCINI else MushroomSpecies.CHANTERELLE
            WorldMushroomFarmDetails.addBotanicalMushroom(m, mx, m.gy(mx, mz), mz, 0.48f + (k % 3) * 0.08f, sp, detailSegs = 6)
        }
    }

    // =========================================================================
    // 4. ARTICULATED MUSHROOM FARM WORKERS (1.74m Log Tenders, Harvesters & Porters)
    // =========================================================================
    private class WorkerVertBuf(private val defaultBone: Int = -1) {
        var data = FloatArray(2048 * VERTEX_FLOATS)
        var size = 0
        fun ensure(addFloats: Int) {
            val need = size + addFloats
            if (need > data.size) data = data.copyOf(max(data.size * 2, need))
        }
        fun pushTri(
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            x2: Float, y2: Float, z2: Float,
            sr: Float, sg: Float, sb: Float,
            bone: Int = -1
        ) {
            val ux = x1 - x0; val uy = y1 - y0; val uz = z1 - z0
            val vx = x2 - x0; val vy = y2 - y0; val vz = z2 - z0
            var nx = uy * vz - uz * vy
            var ny = uz * vx - ux * vz
            var nz = ux * vy - uy * vx
            val len = sqrt(nx * nx + ny * ny + nz * nz)
            if (len > 1e-6f) { nx /= len; ny /= len; nz /= len } else { nx = 0f; ny = 1f; nz = 0f }
            val lr = lin(sr); val lg = lin(sg); val lb = lin(sb)
            val b = if (bone >= 0) bone else if (defaultBone >= 0) defaultBone else 1
            val bv = 0.5f + b * 10f
            ensure(3 * VERTEX_FLOATS)
            fun v(px: Float, py: Float, pz: Float, u: Float) {
                data[size++] = px; data[size++] = py; data[size++] = pz
                data[size++] = nx; data[size++] = ny; data[size++] = nz
                data[size++] = u; data[size++] = bv
                data[size++] = lr; data[size++] = lg; data[size++] = lb
            }
            v(x0, y0, z0, 0f); v(x1, y1, z1, 1f); v(x2, y2, z2, 0.5f)
        }
        fun addBox(cx: Float, y0: Float, cz: Float, w: Float, h: Float, d: Float, sr: Float, sg: Float, sb: Float, bone: Int = -1) {
            val x0 = cx - w * 0.5f; val x1 = cx + w * 0.5f
            val y1 = y0 + h
            val z0 = cz - d * 0.5f; val z1 = cz + d * 0.5f
            val b = when {
                bone >= 0 -> bone
                defaultBone >= 0 -> defaultBone
                y1 <= 0.86f && abs(cx) in 0.055f..0.16f && (x0 * x1 > 0f) && abs(cz) <= 0.12f -> 0
                cx >= 0.17f && y0 >= 0.80f && y1 <= 1.46f && abs(cz) <= 0.22f -> 2
                cx <= -0.17f && y0 >= 0.80f && y1 <= 1.46f && abs(cz) <= 0.22f -> 3
                else -> 1
            }
            fun q(ax: Float, ay: Float, az: Float, bx: Float, by: Float, bz: Float, dx: Float, dy: Float, dz: Float, ex: Float, ey: Float, ez: Float, m: Float) {
                pushTri(ax, ay, az, bx, by, bz, dx, dy, dz, sr * m, sg * m, sb * m, b)
                pushTri(ax, ay, az, dx, dy, dz, ex, ey, ez, sr * m, sg * m, sb * m, b)
            }
            q(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 1.00f)
            q(x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 0.90f)
            q(x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, 0.95f)
            q(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, 0.88f)
            q(x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, 1.05f)
        }
        fun toArray(): FloatArray = data.copyOf(size)
    }

    fun buildMushroomWorkerUnitMesh(): MushroomWorkerUnitMesh {
        val body = WorkerVertBuf()
        val coat = WorkerVertBuf()
        val metal = WorkerVertBuf(defaultBone = 4)

        // Sturdy leather woodland boots with cuffed tops & earthy canvas trousers
        body.addBox(-0.11f, 0.00f, 0.01f, 0.13f, 0.24f, 0.22f, 0.28f, 0.19f, 0.13f)
        body.addBox(0.11f, 0.00f, 0.01f, 0.13f, 0.24f, 0.22f, 0.28f, 0.19f, 0.13f)
        body.addBox(-0.11f, 0.24f, 0.0f, 0.14f, 0.54f, 0.16f, 0.34f, 0.30f, 0.22f)
        body.addBox(0.11f, 0.24f, 0.0f, 0.14f, 0.54f, 0.16f, 0.34f, 0.30f, 0.22f)
        // Leather foraging waist-belt & brown canvas front harvest apron
        body.addBox(0.0f, 0.74f, 0.0f, 0.43f, 0.07f, 0.29f, 0.32f, 0.21f, 0.13f, bone = 1)
        body.addBox(0.0f, 0.50f, 0.14f, 0.34f, 0.50f, 0.04f, 0.48f, 0.36f, 0.22f, bone = 1)
        // Warm skin neck, sculpted head & hair
        body.addBox(0.0f, 1.36f, 0.0f, 0.11f, 0.09f, 0.11f, 0.92f, 0.74f, 0.60f, bone = 1)
        body.addBox(0.0f, 1.44f, 0.0f, 0.23f, 0.24f, 0.23f, 0.94f, 0.76f, 0.62f, bone = 1)
        // Wide-brimmed woven woodland forager straw hat with forest-green ribbon band & conical crown!
        body.addBox(0.0f, 1.65f, 0.0f, 0.50f, 0.045f, 0.50f, 0.84f, 0.70f, 0.40f, bone = 1)
        body.addBox(0.0f, 1.69f, 0.0f, 0.30f, 0.055f, 0.30f, 0.24f, 0.46f, 0.22f, bone = 1)
        body.addBox(0.0f, 1.74f, 0.0f, 0.24f, 0.10f, 0.24f, 0.78f, 0.63f, 0.35f, bone = 1)
        // Forearms & hands holding woven mushroom harvest basket in front
        body.addBox(-0.22f, 0.88f, 0.14f, 0.10f, 0.10f, 0.26f, 0.92f, 0.74f, 0.60f)
        body.addBox(0.22f, 0.88f, 0.14f, 0.10f, 0.10f, 0.26f, 0.92f, 0.74f, 0.60f)

        // Neutral white tunic tinted dynamically per worker (forest green, ochre, russet, linen)
        coat.addBox(0.0f, 0.78f, 0.0f, 0.40f, 0.58f, 0.26f, 1.0f, 1.0f, 1.0f, bone = 1)
        coat.addBox(-0.25f, 0.94f, 0.02f, 0.12f, 0.38f, 0.14f, 0.94f, 0.94f, 0.94f)
        coat.addBox(0.25f, 0.94f, 0.02f, 0.12f, 0.38f, 0.14f, 0.94f, 0.94f, 0.94f)

        // Detailed woven wicker harvest basket with braided rim, arched handle & 4 distinct mushrooms!
        metal.addBox(0.0f, 0.82f, 0.34f, 0.38f, 0.24f, 0.28f, 0.80f, 0.62f, 0.35f)
        metal.addBox(0.0f, 1.03f, 0.34f, 0.42f, 0.05f, 0.32f, 0.64f, 0.46f, 0.24f)
        metal.addBox(0.0f, 1.24f, 0.34f, 0.38f, 0.04f, 0.04f, 0.64f, 0.46f, 0.24f)
        metal.addBox(-0.19f, 1.06f, 0.34f, 0.04f, 0.20f, 0.04f, 0.64f, 0.46f, 0.24f)
        metal.addBox(0.19f, 1.06f, 0.34f, 0.04f, 0.20f, 0.04f, 0.64f, 0.46f, 0.24f)
        // Assorted freshly picked porcini, snow-white button & golden chanterelle caps!
        metal.addBox(-0.09f, 1.08f, 0.33f, 0.13f, 0.11f, 0.13f, 0.60f, 0.34f, 0.16f)
        metal.addBox(0.09f, 1.08f, 0.36f, 0.12f, 0.10f, 0.12f, 0.96f, 0.94f, 0.88f)
        metal.addBox(0.00f, 1.09f, 0.29f, 0.11f, 0.09f, 0.11f, 0.92f, 0.68f, 0.20f)

        return MushroomWorkerUnitMesh(body.toArray(), coat.toArray(), metal.toArray())
    }

    fun buildMushroomWorkerActors(): List<MushroomWorkerActor> = listOf(
        // 3 Oak-Log Shiitake Tenders & Soaking-Trough Attendants (West Wing)
        MushroomWorkerActor(MushroomWorkerRole.LOG_TENDER, -13.6f, -10.6f, 0.0f, 0.34f, 0.54f, 0.30f, 0.2f, 0),
        MushroomWorkerActor(MushroomWorkerRole.LOG_TENDER, -11.4f, -5.2f, PI.toFloat(), 0.58f, 0.44f, 0.26f, 1.5f, 0),
        MushroomWorkerActor(MushroomWorkerRole.LOG_TENDER, -13.4f, 3.2f, 0.0f, 0.30f, 0.48f, 0.50f, 2.7f, 0),
        // 3 Shaded Cultivation Pavilion Harvesters & Barn Veranda Sorters (East & North)
        MushroomWorkerActor(MushroomWorkerRole.SHED_HARVESTER, 4.4f, -7.6f, (PI * 0.5).toFloat(), 0.72f, 0.48f, 0.28f, 0.8f, 0),
        MushroomWorkerActor(MushroomWorkerRole.SHED_HARVESTER, 4.4f, 4.6f, (PI * 0.5).toFloat(), 0.40f, 0.58f, 0.36f, 2.1f, 0),
        MushroomWorkerActor(MushroomWorkerRole.SHED_HARVESTER, -1.2f, -3.0f, PI.toFloat(), 0.78f, 0.64f, 0.34f, 3.4f, 0),
        // 2 Basket Porters carrying fresh mushrooms between Log Yard, Pavilions, Drying Frames & Handcart!
        MushroomWorkerActor(MushroomWorkerRole.BASKET_PORTER, 0.0f, 2.0f, 0f, 0.64f, 0.38f, 0.26f, 0.0f, 0),
        MushroomWorkerActor(MushroomWorkerRole.BASKET_PORTER, -5.0f, 8.0f, 0f, 0.44f, 0.54f, 0.32f, 2.6f, 1)
    )
}
