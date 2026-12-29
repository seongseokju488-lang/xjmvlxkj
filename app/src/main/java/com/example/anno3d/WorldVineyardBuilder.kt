package com.example.anno3d

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class WorldVineyardData(
    val matChunks: List<WorldMatChunk>,
    val shadowVerts: FloatArray,
    val waterVerts: FloatArray
)

data class VineyardWorkerUnitMesh(
    val bodyVerts: FloatArray,
    val coatVerts: FloatArray,
    val propVerts: FloatArray
)

enum class VineyardWorkerRole {
    VINE_TENDER,
    GRAPE_HARVESTER,
    GRAPE_PORTER
}

data class VineyardWorkerActor(
    val role: VineyardWorkerRole,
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
 * Ultra-Precision Anno 1800 Sunlit Tuscan Vineyard Estate ("아노 포도 재배지")
 * Sited on the sunlit SW Agricultural Terrace at (VINEYARD_X = -158, VINEYARD_Z = 92),
 * strictly outside the locked ±72 x ±62 village, directly north of the Grand Estate Winery.
 *
 * Uses 3 bespoke 512px seamless photorealistic PBR materials:
 * - VINEYARD_TUSCAN_STONE (warm honey-ochre Tuscan limestone & rubble-ashlar masonry)
 * - VINEYARD_TERRACOTTA_TILE (sunlit Mediterranean curved clay barrel pantile roofs)
 * - VINEYARD_GRAPE_FOLIAGE (dense deeply lobed sunlit European Vitis vinifera grape leaves)
 */
object WorldVineyardBuilder {

    internal fun renderedTerrainY(px: Float, pz: Float): Float = WorldTextileCommon.terrainY(px, pz)

    fun buildVineyard(): WorldVineyardData {
        val ox = WorldGeography.VINEYARD_X
        val oz = WorldGeography.VINEYARD_Z
        val mb = VineyardMeshBuilder(ox, oz)

        WorldVineyardDetails.buildEstateCourtyardAndPerimeter(mb)
        WorldVineyardDetails.buildVintnersVilla(mb)
        WorldVineyardDetails.buildVinePergolaAndSortingStation(mb)
        WorldVineyardDetails.buildTrellisedGrapevineRows(mb)
        WorldVineyardDetails.buildHarvestYardAndGroves(mb)

        return mb.build()
    }

    /** Helper emitting a smooth-faceted octagonal cylinder into WorkerVertBuf for crisp sun-hats & round grape baskets. */
    private fun WorldTextileCommon.WorkerVertBuf.addOctCyl(
        cx: Float, y0: Float, cz: Float,
        rBot: Float, rTop: Float, h: Float,
        sr: Float, sg: Float, sb: Float,
        segs: Int = 8, capTop: Boolean = true
    ) {
        val y1 = y0 + h
        val twoPi = (PI * 2.0).toFloat()
        for (i in 0 until segs) {
            val a0 = i.toFloat() / segs * twoPi
            val a1 = (i + 1).toFloat() / segs * twoPi
            val c0 = cos(a0); val s0 = sin(a0); val c1 = cos(a1); val s1 = sin(a1)
            val sh = 0.88f + 0.12f * c0
            val x00 = cx + c0 * rBot; val z00 = cz + s0 * rBot
            val x10 = cx + c1 * rBot; val z10 = cz + s1 * rBot
            val x11 = cx + c1 * rTop; val z11 = cz + s1 * rTop
            val x01 = cx + c0 * rTop; val z01 = cz + s0 * rTop
            pushTri(x00, y0, z00, x10, y0, z10, x11, y1, z11, sr * sh, sg * sh, sb * sh)
            pushTri(x00, y0, z00, x11, y1, z11, x01, y1, z01, sr * sh, sg * sh, sb * sh)
            if (capTop && rTop > 0.005f) {
                pushTri(cx, y1, cz, x11, y1, z11, x01, y1, z01, sr * 1.04f, sg * 1.04f, sb * 1.04f)
            }
        }
    }

    fun buildVineyardWorkerUnitMesh(): VineyardWorkerUnitMesh {
        val body = WorldTextileCommon.WorkerVertBuf()
        val coat = WorldTextileCommon.WorkerVertBuf()
        val prop = WorldTextileCommon.WorkerVertBuf(defaultBone = 4)

        // Sculpted leather work boots & tapered vineyard trousers
        body.addBox(-0.11f, 0.00f, 0.02f, 0.13f, 0.22f, 0.22f, 0.34f, 0.23f, 0.15f)
        body.addBox(0.11f, 0.00f, 0.02f, 0.13f, 0.22f, 0.22f, 0.34f, 0.23f, 0.15f)
        body.addBox(-0.11f, 0.22f, 0.0f, 0.14f, 0.56f, 0.16f, 0.42f, 0.37f, 0.30f)
        body.addBox(0.11f, 0.22f, 0.0f, 0.14f, 0.56f, 0.16f, 0.42f, 0.37f, 0.30f)
        // Leather vintner waist belt & front apron panel
        body.addBox(0.0f, 0.74f, 0.0f, 0.42f, 0.08f, 0.28f, 0.34f, 0.22f, 0.13f)
        body.addBox(0.0f, 0.46f, 0.14f, 0.28f, 0.32f, 0.05f, 0.56f, 0.42f, 0.28f)
        // Neck, head & rounded woven Tuscan straw sun-hat with burgundy ribbon band!
        body.addOctCyl(0.0f, 1.36f, 0.0f, 0.06f, 0.06f, 0.10f, 0.93f, 0.75f, 0.61f, segs = 6, capTop = false)
        body.addOctCyl(0.0f, 1.44f, 0.0f, 0.115f, 0.110f, 0.22f, 0.95f, 0.77f, 0.63f, segs = 8)
        // Wide round woven straw sun-hat brim + burgundy hatband + dome crown
        body.addOctCyl(0.0f, 1.63f, 0.0f, 0.31f, 0.29f, 0.045f, 0.92f, 0.80f, 0.46f, segs = 10)
        body.addOctCyl(0.0f, 1.675f, 0.0f, 0.152f, 0.148f, 0.045f, 0.54f, 0.14f, 0.32f, segs = 10, capTop = false)
        body.addOctCyl(0.0f, 1.72f, 0.0f, 0.146f, 0.112f, 0.11f, 0.86f, 0.72f, 0.38f, segs = 10)
        // Forearms & hands gripping the wicker harvest basket
        body.addBox(-0.22f, 0.88f, 0.15f, 0.095f, 0.095f, 0.26f, 0.93f, 0.75f, 0.61f)
        body.addBox(0.22f, 0.88f, 0.15f, 0.095f, 0.095f, 0.26f, 0.93f, 0.75f, 0.61f)

        // Dynamically tinted peasant vintner tunic & rolled sleeves
        coat.addBox(0.0f, 0.80f, 0.0f, 0.40f, 0.56f, 0.26f, 1.0f, 1.0f, 1.0f)
        coat.addBox(-0.24f, 0.96f, 0.02f, 0.12f, 0.36f, 0.14f, 0.94f, 0.94f, 0.94f)
        coat.addBox(0.24f, 0.96f, 0.02f, 0.12f, 0.36f, 0.14f, 0.94f, 0.94f, 0.94f)

        // Round flared woven wicker grape harvest basket brimming with multi-cluster purple & ruby grapes!
        prop.addOctCyl(0.0f, 0.82f, 0.35f, 0.16f, 0.22f, 0.24f, 0.84f, 0.68f, 0.38f, segs = 10)
        prop.addOctCyl(0.0f, 1.04f, 0.35f, 0.225f, 0.23f, 0.04f, 0.90f, 0.74f, 0.44f, segs = 10)
        prop.addOctCyl(0.0f, 1.08f, 0.35f, 0.19f, 0.12f, 0.10f, 0.46f, 0.14f, 0.54f, segs = 8)
        prop.addOctCyl(-0.08f, 1.12f, 0.31f, 0.08f, 0.05f, 0.07f, 0.58f, 0.14f, 0.36f, segs = 6)
        prop.addOctCyl(0.08f, 1.12f, 0.39f, 0.08f, 0.05f, 0.07f, 0.40f, 0.12f, 0.56f, segs = 6)

        return VineyardWorkerUnitMesh(body.toArray(), coat.toArray(), prop.toArray())
    }

    fun buildVineyardWorkerActors(): List<VineyardWorkerActor> = listOf(
        // 3 Vine Tenders pruning & inspecting the sunlit grape trellis aisles
        VineyardWorkerActor(VineyardWorkerRole.VINE_TENDER, 5.2f, -6.5f, 1.4f, 0.38f, 0.58f, 0.34f, 0.3f, 0),
        VineyardWorkerActor(VineyardWorkerRole.VINE_TENDER, 11.0f, 2.2f, -1.5f, 0.78f, 0.66f, 0.38f, 1.7f, 0),
        VineyardWorkerActor(VineyardWorkerRole.VINE_TENDER, 16.8f, -3.4f, -1.3f, 0.48f, 0.64f, 0.40f, 3.1f, 0),
        // 3 Grape Harvesters picking & sorting ripe purple clusters at the pergola & rows
        VineyardWorkerActor(VineyardWorkerRole.GRAPE_HARVESTER, 8.2f, 7.6f, 1.6f, 0.62f, 0.26f, 0.48f, 0.8f, 0),
        VineyardWorkerActor(VineyardWorkerRole.GRAPE_HARVESTER, -15.4f, 1.6f, 0.0f, 0.86f, 0.78f, 0.66f, 2.2f, 0),
        VineyardWorkerActor(VineyardWorkerRole.GRAPE_HARVESTER, -10.2f, 1.6f, 0.0f, 0.54f, 0.34f, 0.58f, 3.8f, 0),
        // 2 Grape Porters hauling overflowing baskets from trellis rows to sorting barn & harvest cart
        VineyardWorkerActor(VineyardWorkerRole.GRAPE_PORTER, 0f, 0f, 0f, 0.76f, 0.44f, 0.28f, 0.0f, 0),
        VineyardWorkerActor(VineyardWorkerRole.GRAPE_PORTER, 0f, 0f, 0f, 0.44f, 0.52f, 0.66f, 2.5f, 1)
    )
}
