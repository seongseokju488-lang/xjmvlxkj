package com.example.anno3d

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class WorldWineryData(
    val matChunks: List<WorldMatChunk>,
    val shadowVerts: FloatArray,
    val waterVerts: FloatArray
)

data class WineryWorkerUnitMesh(
    val bodyVerts: FloatArray,
    val coatVerts: FloatArray,
    val propVerts: FloatArray
)

enum class WineryWorkerRole {
    PRESS_OPERATOR,
    MASTER_VINTNER,
    BARREL_PORTER
}

data class WineryWorkerActor(
    val role: WineryWorkerRole,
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
 * Ultra-Precision Anno 1800 Grand Estate Winery & Copper Distillery ("아노 양조장")
 * Sited directly south of the Vineyard Estate at (WINERY_X = -158, WINERY_Z = 144),
 * strictly outside the locked ±72 x ±62 village, receiving fresh purple grapes from the north
 * and dispatching aged French oak wine barrels east to the Orchard & Grand Marketplace.
 *
 * Uses 3 bespoke 512px seamless photorealistic PBR materials:
 * - WINERY_OAK_STAVE (hand-coopered French oak wine-barrel & fermentation-vat staves)
 * - WINERY_COPPER_STILL (hand-hammered riveted alembic copper & distillation boilers)
 * - WINERY_CHATEAU_STONE (sunlit Bordeaux & Burgundy dressed ashlar limestone masonry)
 */
object WorldWineryBuilder {

    internal fun renderedTerrainY(px: Float, pz: Float): Float = WorldTextileCommon.terrainY(px, pz)

    fun buildWinery(): WorldWineryData {
        val ox = WorldGeography.WINERY_X
        val oz = WorldGeography.WINERY_Z
        val mb = VineyardMeshBuilder(ox, oz)

        WorldWineryDetails.buildEstateCourtyardAndGates(mb)
        WorldWineryDetails.buildGrandChateauWineryHall(mb)
        WorldWineryDetails.buildGrapePressAndFermentationPavilion(mb)
        WorldWineryDetails.buildCourtyardFountainAndSignpost(mb)
        WorldWineryDetails.buildSouthBarrelAgingArcade(mb)
        WorldWineryDetails.buildBottlingPergolaAndDeliveryWagon(mb)
        WorldWineryDetails.buildEstateBotanicalGroves(mb)

        val built = mb.build()
        return WorldWineryData(
            matChunks = built.matChunks,
            shadowVerts = built.shadowVerts,
            waterVerts = built.waterVerts
        )
    }

    /** Helper emitting a smooth-faceted octagonal cylinder into WorkerVertBuf for sculpted vintner berets & hooped wine kegs. */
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

    fun buildWineryWorkerUnitMesh(): WineryWorkerUnitMesh {
        val body = WorldTextileCommon.WorkerVertBuf()
        val coat = WorldTextileCommon.WorkerVertBuf()
        val prop = WorldTextileCommon.WorkerVertBuf(defaultBone = 4)

        // Heavy cellar leather boots & tapered vintner trousers
        body.addBox(-0.11f, 0.00f, 0.02f, 0.13f, 0.24f, 0.22f, 0.28f, 0.20f, 0.14f)
        body.addBox(0.11f, 0.00f, 0.02f, 0.13f, 0.24f, 0.22f, 0.28f, 0.20f, 0.14f)
        body.addBox(-0.11f, 0.24f, 0.0f, 0.14f, 0.54f, 0.16f, 0.34f, 0.30f, 0.28f)
        body.addBox(0.11f, 0.24f, 0.0f, 0.14f, 0.54f, 0.16f, 0.34f, 0.30f, 0.28f)
        // Heavy cellar-master leather waist belt & knee-length cooper's apron
        body.addBox(0.0f, 0.74f, 0.0f, 0.42f, 0.08f, 0.28f, 0.32f, 0.20f, 0.12f)
        body.addBox(0.0f, 0.44f, 0.145f, 0.30f, 0.34f, 0.05f, 0.46f, 0.28f, 0.16f)
        // Sculpted neck, octagonal head & classic French vintner's burgundy wool beret!
        body.addOctCyl(0.0f, 1.36f, 0.0f, 0.06f, 0.06f, 0.10f, 0.93f, 0.75f, 0.61f, segs = 6, capTop = false)
        body.addOctCyl(0.0f, 1.44f, 0.0f, 0.115f, 0.110f, 0.22f, 0.95f, 0.77f, 0.63f, segs = 8)
        body.addOctCyl(0.0f, 1.64f, 0.0f, 0.155f, 0.180f, 0.075f, 0.54f, 0.12f, 0.22f, segs = 10)
        body.addOctCyl(0.0f, 1.715f, 0.0f, 0.175f, 0.085f, 0.055f, 0.60f, 0.15f, 0.25f, segs = 10)
        // Forearms & hands carrying the iron-hooped oak wine keg
        body.addBox(-0.22f, 0.88f, 0.15f, 0.095f, 0.095f, 0.26f, 0.93f, 0.75f, 0.61f)
        body.addBox(0.22f, 0.88f, 0.15f, 0.095f, 0.095f, 0.26f, 0.93f, 0.75f, 0.61f)

        // Dynamically tinted vintner tunic & rolled linen sleeves
        coat.addBox(0.0f, 0.80f, 0.0f, 0.40f, 0.56f, 0.26f, 1.0f, 1.0f, 1.0f)
        coat.addBox(-0.24f, 0.96f, 0.02f, 0.12f, 0.36f, 0.14f, 0.94f, 0.94f, 0.94f)
        coat.addBox(0.24f, 0.96f, 0.02f, 0.12f, 0.36f, 0.14f, 0.94f, 0.94f, 0.94f)

        // Sculpted bilged French oak wine keg with twin forged-iron hoops & emerald glass bottle!
        prop.addOctCyl(0.0f, 0.80f, 0.35f, 0.14f, 0.18f, 0.14f, 0.68f, 0.46f, 0.24f, segs = 10, capTop = false)
        prop.addOctCyl(0.0f, 0.94f, 0.35f, 0.18f, 0.14f, 0.14f, 0.64f, 0.42f, 0.22f, segs = 10, capTop = true)
        prop.addOctCyl(0.0f, 0.85f, 0.35f, 0.175f, 0.175f, 0.032f, 0.24f, 0.26f, 0.30f, segs = 10, capTop = false)
        prop.addOctCyl(0.0f, 0.99f, 0.35f, 0.175f, 0.175f, 0.032f, 0.24f, 0.26f, 0.30f, segs = 10, capTop = false)
        // Emerald glass wine bottle resting atop the oak keg
        prop.addOctCyl(0.06f, 1.08f, 0.35f, 0.038f, 0.035f, 0.14f, 0.14f, 0.46f, 0.24f, segs = 6)
        prop.addOctCyl(0.06f, 1.22f, 0.35f, 0.022f, 0.018f, 0.07f, 0.96f, 0.82f, 0.34f, segs = 6)

        return WineryWorkerUnitMesh(body.toArray(), coat.toArray(), prop.toArray())
    }

    fun buildWineryWorkerActors(): List<WineryWorkerActor> = listOf(
        // 3 Press & Fermentation Operators inside the NE Press Pavilion
        WineryWorkerActor(WineryWorkerRole.PRESS_OPERATOR, 7.4f, -5.2f, PI.toFloat(), 0.64f, 0.18f, 0.26f, 0.2f, 0),
        WineryWorkerActor(WineryWorkerRole.PRESS_OPERATOR, 11.4f, -7.8f, 1.4f, 0.86f, 0.82f, 0.72f, 1.5f, 0),
        WineryWorkerActor(WineryWorkerRole.PRESS_OPERATOR, 14.2f, -3.8f, PI.toFloat(), 0.56f, 0.24f, 0.30f, 2.9f, 0),
        // 3 Master Vintners inspecting the Barrel Aging Arcade, Cellar Doors & Bottling Pergola
        WineryWorkerActor(WineryWorkerRole.MASTER_VINTNER, -11.4f, -1.6f, PI.toFloat(), 0.52f, 0.14f, 0.22f, 0.7f, 0),
        WineryWorkerActor(WineryWorkerRole.MASTER_VINTNER, -6.8f, 7.2f, 0.0f, 0.72f, 0.58f, 0.38f, 2.0f, 0),
        WineryWorkerActor(WineryWorkerRole.MASTER_VINTNER, 12.6f, 8.6f, 0.0f, 0.42f, 0.54f, 0.44f, 3.4f, 0),
        // 2 Barrel Porters rolling & carrying wine kegs across the flagstone courtyard
        WineryWorkerActor(WineryWorkerRole.BARREL_PORTER, 0f, 0f, 0f, 0.74f, 0.38f, 0.24f, 0.0f, 0),
        WineryWorkerActor(WineryWorkerRole.BARREL_PORTER, 0f, 0f, 0f, 0.58f, 0.22f, 0.32f, 2.6f, 1)
    )
}
