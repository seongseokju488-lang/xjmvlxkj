package com.example.anno3d

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.opengl.GLES20
import android.opengl.GLUtils
import com.example.R
import java.util.concurrent.Callable
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

data class WorldPbrBitmaps(
    val grassDiff: Bitmap,
    val grassBr: Bitmap,
    val rockDiff: Bitmap,
    val rockBr: Bitmap,
    val sandSnowDiff: Bitmap,
    val sandSnowBr: Bitmap,
    val foliageDiff: Bitmap,
    val foliageBr: Bitmap,
    val plowedSoilDiff: Bitmap,
    val plowedSoilBr: Bitmap,
    val palaceLimestoneDiff: Bitmap,
    val palaceLimestoneBr: Bitmap,
    val palaceFacadeDiff: Bitmap,
    val palaceFacadeBr: Bitmap,
    val palaceGoldDiff: Bitmap,
    val palaceGoldBr: Bitmap,
    val palaceMansardDiff: Bitmap,
    val palaceMansardBr: Bitmap,
    val pigMudGroundDiff: Bitmap,
    val pigMudGroundBr: Bitmap,
    val pigSkinDiff: Bitmap,
    val pigSkinBr: Bitmap,
    val cowHideDiff: Bitmap,
    val cowHideBr: Bitmap,
    val marketCobbleDiff: Bitmap,
    val marketCobbleBr: Bitmap,
    val marketBrickDiff: Bitmap,
    val marketBrickBr: Bitmap,
    val marketAwningDiff: Bitmap,
    val marketAwningBr: Bitmap,
    val smelterBrickDiff: Bitmap,
    val smelterBrickBr: Bitmap,
    val smelterIronDiff: Bitmap,
    val smelterIronBr: Bitmap,
    val smelterMoltenDiff: Bitmap,
    val smelterMoltenBr: Bitmap,
    val fortressAshlarDiff: Bitmap,
    val fortressAshlarBr: Bitmap,
    val fortressPlinthDiff: Bitmap,
    val fortressPlinthBr: Bitmap,
    val rallyParadeMosaicDiff: Bitmap,
    val rallyParadeMosaicBr: Bitmap,
    val rallyVelvetDamaskDiff: Bitmap,
    val rallyVelvetDamaskBr: Bitmap,
    val rallyBronzeReliefDiff: Bitmap,
    val rallyBronzeReliefBr: Bitmap,
    val vineyardTuscanStoneDiff: Bitmap,
    val vineyardTuscanStoneBr: Bitmap,
    val vineyardTerracottaTileDiff: Bitmap,
    val vineyardTerracottaTileBr: Bitmap,
    val vineyardGrapeFoliageDiff: Bitmap,
    val vineyardGrapeFoliageBr: Bitmap,
    val wineryOakStaveDiff: Bitmap,
    val wineryOakStaveBr: Bitmap,
    val wineryCopperStillDiff: Bitmap,
    val wineryCopperStillBr: Bitmap,
    val wineryChateauStoneDiff: Bitmap,
    val wineryChateauStoneBr: Bitmap,
    val rabbitFurDiff: Bitmap,
    val rabbitFurBr: Bitmap,
    val bearFurDiff: Bitmap,
    val bearFurBr: Bitmap,
    val fishScalesDiff: Bitmap,
    val fishScalesBr: Bitmap,
    val amazonCanopyDiff: Bitmap,
    val amazonCanopyBr: Bitmap,
    val amazonBarkDiff: Bitmap,
    val amazonBarkBr: Bitmap,
    val shipyardOakHullDiff: Bitmap,
    val shipyardOakHullBr: Bitmap,
    val shipyardGraniteQuayDiff: Bitmap,
    val shipyardGraniteQuayBr: Bitmap,
    val shipyardSailclothDiff: Bitmap,
    val shipyardSailclothBr: Bitmap,
    val harborVerdigrisCopperDiff: Bitmap,
    val harborVerdigrisCopperBr: Bitmap,
    val harborLighthouseStoneDiff: Bitmap,
    val harborLighthouseStoneBr: Bitmap,
    val kontorGuildStoneDiff: Bitmap,
    val kontorGuildStoneBr: Bitmap,
    val kontorMosaicPlazaDiff: Bitmap,
    val kontorMosaicPlazaBr: Bitmap,
    val waterNormal: Bitmap,
    val waterOptics: Bitmap
)

data class WorldPbrGl(
    val grassDiffTex: Int,
    val grassBrTex: Int,
    val rockDiffTex: Int,
    val rockBrTex: Int,
    val sandSnowDiffTex: Int,
    val sandSnowBrTex: Int,
    val foliageDiffTex: Int,
    val foliageBrTex: Int,
    val waterNormalTex: Int,
    val waterOpticsTex: Int,
    val plowedSoilMat: MaterialGl,
    val palaceLimestoneMat: MaterialGl,
    val palaceFacadeMat: MaterialGl,
    val palaceGoldMat: MaterialGl,
    val palaceMansardMat: MaterialGl,
    val pigMudGroundMat: MaterialGl,
    val pigSkinMat: MaterialGl,
    val cowHideMat: MaterialGl,
    val stableSandMat: MaterialGl,
    val marketCobbleMat: MaterialGl,
    val marketBrickMat: MaterialGl,
    val marketAwningMat: MaterialGl,
    val smelterBrickMat: MaterialGl,
    val smelterIronMat: MaterialGl,
    val smelterMoltenMat: MaterialGl,
    val fortressAshlarMat: MaterialGl,
    val fortressPlinthMat: MaterialGl,
    val rallyParadeMosaicMat: MaterialGl,
    val rallyVelvetDamaskMat: MaterialGl,
    val rallyBronzeReliefMat: MaterialGl,
    val vineyardTuscanStoneMat: MaterialGl,
    val vineyardTerracottaTileMat: MaterialGl,
    val vineyardGrapeFoliageMat: MaterialGl,
    val wineryOakStaveMat: MaterialGl,
    val wineryCopperStillMat: MaterialGl,
    val wineryChateauStoneMat: MaterialGl,
    val rabbitFurMat: MaterialGl,
    val bearFurMat: MaterialGl,
    val fishScalesMat: MaterialGl,
    val amazonCanopyMat: MaterialGl,
    val amazonBarkMat: MaterialGl,
    val shipyardOakHullMat: MaterialGl,
    val shipyardGraniteQuayMat: MaterialGl,
    val shipyardSailclothMat: MaterialGl,
    val harborVerdigrisCopperMat: MaterialGl,
    val harborLighthouseStoneMat: MaterialGl,
    val kontorGuildStoneMat: MaterialGl,
    val kontorMosaicPlazaMat: MaterialGl,
    val naturalRockMat: MaterialGl
)

/**
 * Shimmer-Free Painterly Anno 1800 PBR Texture & Sobel Normal Generator for the 10,000x Expanded World.
 * Uses smooth anti-aliased brushwork (zero 1px random static), hardware mipmaps, and up to 8x
 * anisotropic filtering (GL_EXT_texture_filter_anisotropic) so grazing isometric views remain
 * crisp, velvety, and completely free of texture swimming or aliasing shimmer.
 */
object WorldPbrTextures {

    private const val GL_TEXTURE_MAX_ANISOTROPY_EXT = 0x84FE
    private const val GL_MAX_TEXTURE_MAX_ANISOTROPY_EXT = 0x84FF

    fun createAnnoMeadowBitmaps(): Pair<Bitmap, Bitmap> {
        return UltraTerrainPbrTextures.createUltraMeadowPbr1024()
    }

    private class PbrScratch512 {
        val px = IntArray(512 * 512)
        val lum = ByteArray(512 * 512)
    }

    private inline fun <T> withScratch(
        pool: ConcurrentLinkedQueue<PbrScratch512>,
        block: (PbrScratch512) -> T
    ): T {
        val scratch = pool.poll() ?: PbrScratch512()
        return try {
            block(scratch)
        } finally {
            pool.offer(scratch)
        }
    }

    fun submitBitmaps(
        resources: Resources? = null,
        pool: java.util.concurrent.ExecutorService
    ): () -> WorldPbrBitmaps {
        // Local per-load scratch pool reuses at most N worker buffers (~1.25 MB each) across all 37 512x512 PBR pairs
        // instead of allocating ~80+ MB of transient IntArray/ByteArray garbage, and is GC'd immediately once loading finishes.
        val scratchPool = ConcurrentLinkedQueue<PbrScratch512>()

        val grassF = pool.submit(Callable { createAnnoMeadowBitmaps() })
        val rockF = pool.submit(Callable { UltraTerrainPbrTextures.createUltraRockPbr1024() })
        val sandF = pool.submit(Callable { UltraTerrainPbrTextures.createUltraSandSnowPbr1024() })
        val folF = pool.submit(Callable {
            withScratch(scratchPool) { sc -> buildBotanicalFoliagePbrPair512(resources, sc) }
        })
        val soilF = pool.submit(Callable {
            withScratch(scratchPool) { sc ->
                val d = drawPlowedCropSoilTile512()
                d to deriveSobelBumpRough(d, baseRough = 0.90f, bumpScale = 3.2f, scratch = sc)
            }
        })
        val pLimeF = pool.submit(Callable {
            withScratch(scratchPool) { sc ->
                val d = drawPalaceLimestoneTile512()
                d to deriveSobelBumpRough(d, baseRough = 0.78f, bumpScale = 3.2f, scratch = sc)
            }
        })
        val pFacF = pool.submit(Callable {
            withScratch(scratchPool) { sc ->
                val d = drawPalaceFacadeTile512()
                d to deriveSobelBumpRough(d, baseRough = 0.74f, bumpScale = 3.5f, scratch = sc)
            }
        })
        val pGoldF = pool.submit(Callable {
            withScratch(scratchPool) { sc ->
                val d = drawPalaceGoldTile512()
                d to deriveSobelBumpRough(d, baseRough = 0.30f, bumpScale = 2.4f, scratch = sc)
            }
        })
        val pMansF = pool.submit(Callable {
            withScratch(scratchPool) { sc ->
                val d = drawPalaceMansardTile512()
                d to deriveSobelBumpRough(d, baseRough = 0.66f, bumpScale = 3.6f, scratch = sc)
            }
        })
        val pigMudF = pool.submit(Callable {
            withScratch(scratchPool) { sc ->
                val d = drawPigMudGroundTile512()
                d to deriveSobelBumpRough(d, baseRough = 0.44f, bumpScale = 4.4f, scratch = sc)
            }
        })
        val pigSkinF = pool.submit(Callable {
            withScratch(scratchPool) { sc ->
                val d = drawPigSkinTile512()
                d to deriveSobelBumpRough(d, baseRough = 0.60f, bumpScale = 2.2f, scratch = sc)
            }
        })
        val cowHideF = pool.submit(Callable {
            withScratch(scratchPool) { sc ->
                val d = drawCowHideTile512()
                d to deriveSobelBumpRough(d, baseRough = 0.50f, bumpScale = 2.8f, scratch = sc)
            }
        })
        val mktCobbleF = pool.submit(Callable {
            withScratch(scratchPool) { sc ->
                buildPhotoLutPbrPair512(
                    resources, R.drawable.img_market_cobble_albedo_1798196778916,
                    1.06f, 8f, 32, 248, 1.05f, 7f, 32, 246, 1.03f, 5f, 28, 242,
                    baseRough = 0.64f, bumpScale = 4.2f, scratch = sc
                ) { drawMarketCobbleFallback512() }
            }
        })
        val mktBrickF = pool.submit(Callable {
            withScratch(scratchPool) { sc ->
                buildPhotoLutPbrPair512(
                    resources, R.drawable.img_market_brick_albedo_1798196780480,
                    1.08f, 10f, 36, 250, 1.05f, 7f, 28, 244, 1.03f, 5f, 24, 238,
                    baseRough = 0.78f, bumpScale = 4.0f, scratch = sc
                ) { drawMarketBrickFallback512() }
            }
        })
        val mktAwningF = pool.submit(Callable {
            withScratch(scratchPool) { sc -> buildMarketAwningPbrPair512(resources, sc) }
        })
        val smBrickF = pool.submit(Callable {
            withScratch(scratchPool) { sc ->
                buildPhotoLutPbrPair512(
                    resources, R.drawable.img_smelter_brick_albedo_1798198810563,
                    1.28f, 16f, 22, 245, 1.24f, 12f, 18, 232, 1.22f, 10f, 16, 224,
                    baseRough = 0.82f, bumpScale = 4.6f, scratch = sc
                ) { drawSmelterBrickFallback512() }
            }
        })
        val smIronF = pool.submit(Callable {
            withScratch(scratchPool) { sc ->
                buildPhotoLutPbrPair512(
                    resources, R.drawable.img_smelter_iron_albedo_1798198811520,
                    1.32f, 18f, 24, 242, 1.34f, 20f, 26, 244, 1.38f, 22f, 30, 248,
                    baseRough = 0.36f, bumpScale = 4.4f, scratch = sc
                ) { drawSmelterIronFallback512() }
            }
        })
        val smMoltenF = pool.submit(Callable {
            withScratch(scratchPool) { sc ->
                buildPhotoLutPbrPair512(
                    resources, R.drawable.img_smelter_molten_albedo_1798198814255,
                    1.18f, 16f, 28, 255, 1.10f, 6f, 14, 248, 0.96f, 0f, 6, 180,
                    baseRough = 0.22f, bumpScale = 3.8f, scratch = sc
                ) { drawSolidFallback512(Color.rgb(255, 132, 22)) }
            }
        })
        val fortAshlarF = pool.submit(Callable {
            withScratch(scratchPool) { sc ->
                buildPhotoLutPbrPair512(
                    resources, R.drawable.img_fortress_ashlar_albedo_1798371753533,
                    1.10f, 8f, 28, 246, 1.09f, 7f, 26, 242, 1.06f, 5f, 22, 234,
                    baseRough = 0.78f, bumpScale = 4.6f, scratch = sc
                ) { drawFortressAshlarFallback512() }
            }
        })
        val fortPlinthF = pool.submit(Callable {
            withScratch(scratchPool) { sc ->
                buildPhotoLutPbrPair512(
                    resources, R.drawable.img_fortress_plinth_albedo_1798371754917,
                    1.18f, 16f, 22, 228, 1.18f, 16f, 22, 226, 1.16f, 14f, 20, 220,
                    baseRough = 0.74f, bumpScale = 5.0f, scratch = sc
                ) { drawFortressPlinthFallback512() }
            }
        })
        val rallyMosaicF = pool.submit(Callable {
            withScratch(scratchPool) { sc ->
                buildPhotoLutPbrPair512(
                    resources, R.drawable.img_rally_parade_mosaic_albedo_1798448360635,
                    1.07f, 5f, 28, 248, 1.06f, 5f, 28, 244, 1.04f, 4f, 26, 238,
                    baseRough = 0.56f, bumpScale = 4.6f, scratch = sc
                ) { drawRallyParadeMosaicFallback512() }
            }
        })
        val rallyVelvetF = pool.submit(Callable {
            withScratch(scratchPool) { sc ->
                buildPhotoLutPbrPair512(
                    resources, R.drawable.img_rally_velvet_damask_albedo_1798448362412,
                    1.05f, 6f, 96, 252, 1.05f, 6f, 94, 250, 1.04f, 5f, 88, 246,
                    baseRough = 0.78f, bumpScale = 3.6f, scratch = sc
                ) { drawRallyVelvetDamaskFallback512() }
            }
        })
        val rallyBronzeF = pool.submit(Callable {
            withScratch(scratchPool) { sc ->
                buildPhotoLutPbrPair512(
                    resources, R.drawable.img_rally_bronze_relief_albedo_1798448361883,
                    1.18f, 14f, 36, 250, 1.14f, 10f, 28, 232, 1.06f, 4f, 16, 178,
                    baseRough = 0.28f, bumpScale = 4.8f, scratch = sc
                ) { drawRallyBronzeReliefFallback512() }
            }
        })
        val vineStoneF = pool.submit(Callable {
            withScratch(scratchPool) { sc ->
                buildPhotoLutPbrPair512(
                    resources, R.drawable.img_vineyard_tuscan_stone_albedo_1798465037504,
                    1.04f, 4f, 36, 250, 1.03f, 3f, 32, 242, 1.01f, 2f, 26, 224,
                    baseRough = 0.78f, bumpScale = 4.8f, scratch = sc
                ) { drawVineyardTuscanStoneFallback512() }
            }
        })
        val vineTileF = pool.submit(Callable {
            withScratch(scratchPool) { sc ->
                buildPhotoLutPbrPair512(
                    resources, R.drawable.img_vineyard_terracotta_tile_albedo_1798465035703,
                    1.07f, 6f, 30, 248, 1.03f, 3f, 22, 206, 0.99f, 2f, 16, 164,
                    baseRough = 0.68f, bumpScale = 5.2f, scratch = sc
                ) { drawVineyardTerracottaFallback512() }
            }
        })
        val vineFoliageF = pool.submit(Callable {
            withScratch(scratchPool) { sc ->
                buildPhotoLutPbrPair512(
                    resources, R.drawable.img_vineyard_grape_foliage_albedo_1798465038085,
                    1.10f, 6f, 22, 224, 1.12f, 10f, 44, 244, 1.04f, 4f, 16, 176,
                    baseRough = 0.64f, bumpScale = 4.2f, scratch = sc
                ) { drawVineyardGrapeFoliageFallback512() }
            }
        })
        val wineryOakF = pool.submit(Callable {
            withScratch(scratchPool) { sc ->
                buildPhotoLutPbrPair512(
                    resources, R.drawable.img_winery_oak_barrel_albedo_1798881788411,
                    1.09f, 6f, 28, 246, 1.05f, 4f, 18, 212, 1.01f, 2f, 12, 168,
                    baseRough = 0.72f, bumpScale = 5.0f, scratch = sc
                ) { drawWineryOakStaveFallback512() }
            }
        })
        val wineryCopperF = pool.submit(Callable {
            withScratch(scratchPool) { sc ->
                buildPhotoLutPbrPair512(
                    resources, R.drawable.img_winery_copper_still_albedo_1798881786662,
                    1.08f, 8f, 32, 252, 1.03f, 4f, 22, 220, 1.00f, 2f, 16, 188,
                    baseRough = 0.26f, bumpScale = 4.8f, scratch = sc
                ) { drawWineryCopperStillFallback512() }
            }
        })
        val wineryStoneF = pool.submit(Callable {
            withScratch(scratchPool) { sc ->
                buildPhotoLutPbrPair512(
                    resources, R.drawable.img_winery_chateau_stone_albedo_1798881789439,
                    1.03f, 4f, 38, 250, 1.02f, 3f, 34, 244, 1.01f, 2f, 28, 230,
                    baseRough = 0.76f, bumpScale = 4.8f, scratch = sc
                ) { drawWineryChateauStoneFallback512() }
            }
        })
        val rabbitFurF = pool.submit(Callable {
            withScratch(scratchPool) { sc ->
                buildPhotoLutPbrPair512(
                    resources, R.drawable.img_rabbit_fur_albedo_1798882725648,
                    1.10f, 22f, 92, 254, 1.11f, 22f, 90, 254, 1.13f, 24f, 88, 254,
                    baseRough = 0.84f, bumpScale = 3.2f, scratch = sc
                ) { drawRabbitFurFallback512() }
            }
        })
        val bearFurF = pool.submit(Callable {
            withScratch(scratchPool) { sc ->
                buildPhotoLutPbrPair512(
                    resources, R.drawable.img_bear_fur_albedo_1798888011075,
                    1.12f, 22f, 72, 254, 1.13f, 22f, 70, 254, 1.16f, 24f, 68, 254,
                    baseRough = 0.86f, bumpScale = 4.6f, scratch = sc
                ) { drawBearFurFallback512() }
            }
        })
        val fishScalesF = pool.submit(Callable {
            withScratch(scratchPool) { sc ->
                buildPhotoLutPbrPair512(
                    resources, R.drawable.img_fish_scales_albedo_1798888916159,
                    1.08f, 16f, 78, 255, 1.09f, 16f, 78, 255, 1.10f, 18f, 80, 255,
                    baseRough = 0.24f, bumpScale = 4.2f, scratch = sc
                ) { drawFishScalesFallback512() }
            }
        })
        val amazonCanopyF = pool.submit(Callable {
            withScratch(scratchPool) { sc ->
                buildPhotoLutPbrPair512(
                    resources, R.drawable.img_amazon_canopy_foliage_albedo_1798891308094,
                    1.12f, 10f, 22, 248, 1.15f, 14f, 48, 254, 1.08f, 8f, 18, 232,
                    baseRough = 0.56f, bumpScale = 4.8f, scratch = sc
                ) { drawAmazonCanopyFallback512() }
            }
        })
        val amazonBarkF = pool.submit(Callable {
            withScratch(scratchPool) { sc ->
                buildPhotoLutPbrPair512(
                    resources, R.drawable.img_amazon_kapok_bark_albedo_1798891308162,
                    1.06f, 8f, 28, 245, 1.08f, 10f, 32, 248, 1.04f, 6f, 24, 236,
                    baseRough = 0.86f, bumpScale = 5.4f, scratch = sc
                ) { drawAmazonBarkFallback512() }
            }
        })
        val shipyardOakF = pool.submit(Callable {
            withScratch(scratchPool) { sc ->
                buildPhotoLutPbrPair512(
                    resources, R.drawable.img_shipyard_oak_hull_albedo_1798893081735,
                    1.08f, 10f, 26, 248, 1.06f, 8f, 20, 242, 1.04f, 6f, 14, 232,
                    baseRough = 0.66f, bumpScale = 5.2f, scratch = sc
                ) { drawShipyardOakHullFallback512() }
            }
        })
        val shipyardGraniteF = pool.submit(Callable {
            withScratch(scratchPool) { sc ->
                buildPhotoLutPbrPair512(
                    resources, R.drawable.img_shipyard_granite_quay_albedo_1798893084308,
                    1.07f, 10f, 32, 248, 1.07f, 10f, 32, 248, 1.06f, 10f, 30, 246,
                    baseRough = 0.78f, bumpScale = 5.4f, scratch = sc
                ) { drawSolidFallback512(Color.rgb(154, 152, 144)) }
            }
        })
        val shipyardSailF = pool.submit(Callable {
            withScratch(scratchPool) { sc ->
                buildPhotoLutPbrPair512(
                    resources, R.drawable.img_shipyard_sailcloth_albedo_1798893083964,
                    1.06f, 12f, 48, 254, 1.06f, 12f, 46, 252, 1.05f, 10f, 40, 248,
                    baseRough = 0.82f, bumpScale = 3.8f, scratch = sc
                ) { drawSolidFallback512(Color.rgb(228, 218, 194)) }
            }
        })
        val harborCopperF = pool.submit(Callable {
            withScratch(scratchPool) { sc ->
                buildPhotoLutPbrPair512(
                    resources, R.drawable.img_harbor_verdigris_copper_albedo_1798894799256,
                    1.04f, 6f, 24, 245, 1.08f, 10f, 36, 250, 1.07f, 8f, 34, 248,
                    baseRough = 0.42f, bumpScale = 4.8f, scratch = sc
                ) { drawSolidFallback512(Color.rgb(78, 156, 138)) }
            }
        })
        val harborLighthouseF = pool.submit(Callable {
            withScratch(scratchPool) { sc ->
                buildPhotoLutPbrPair512(
                    resources, R.drawable.img_harbor_lighthouse_masonry_albedo_1798894799808,
                    1.06f, 10f, 40, 252, 1.06f, 10f, 38, 250, 1.05f, 9f, 34, 246,
                    baseRough = 0.76f, bumpScale = 5.0f, scratch = sc
                ) { drawSolidFallback512(Color.rgb(220, 214, 202)) }
            }
        })
        val kontorGuildStoneF = pool.submit(Callable {
            withScratch(scratchPool) { sc ->
                buildPhotoLutPbrPair512(
                    resources, R.drawable.img_kontor_guild_facade_albedo_1798895487722,
                    1.07f, 10f, 38, 252, 1.06f, 9f, 34, 248, 1.04f, 8f, 28, 240,
                    baseRough = 0.74f, bumpScale = 5.2f, scratch = sc
                ) { drawSolidFallback512(Color.rgb(218, 192, 148)) }
            }
        })
        val kontorMosaicPlazaF = pool.submit(Callable {
            withScratch(scratchPool) { sc ->
                buildPhotoLutPbrPair512(
                    resources, R.drawable.img_kontor_mosaic_plaza_albedo_1798895486951,
                    1.06f, 10f, 36, 250, 1.06f, 10f, 34, 248, 1.05f, 9f, 30, 244,
                    baseRough = 0.72f, bumpScale = 4.8f, scratch = sc
                ) { drawSolidFallback512(Color.rgb(198, 182, 152)) }
            }
        })
        val waterF = pool.submit(Callable {
            UltraWaterTextures.createUltraWaterPbr512()
        })
        return {
            val (grassDiff, grassBr) = grassF.get()
            val (rockDiff, rockBr) = rockF.get()
            val (sandSnowDiff, sandSnowBr) = sandF.get()
            val (foliageDiff, foliageBr) = folF.get()
            val (plowedSoilDiff, plowedSoilBr) = soilF.get()
            val (pLimeDiff, pLimeBr) = pLimeF.get()
            val (pFacDiff, pFacBr) = pFacF.get()
            val (pGoldDiff, pGoldBr) = pGoldF.get()
            val (pMansDiff, pMansBr) = pMansF.get()
            val (pigMudDiff, pigMudBr) = pigMudF.get()
            val (pigSkinDiff, pigSkinBr) = pigSkinF.get()
            val (cowHideDiff, cowHideBr) = cowHideF.get()
            val (mktCobbleDiff, mktCobbleBr) = mktCobbleF.get()
            val (mktBrickDiff, mktBrickBr) = mktBrickF.get()
            val (mktAwningDiff, mktAwningBr) = mktAwningF.get()
            val (smBrickDiff, smBrickBr) = smBrickF.get()
            val (smIronDiff, smIronBr) = smIronF.get()
            val (smMoltenDiff, smMoltenBr) = smMoltenF.get()
            val (fortAshlarDiff, fortAshlarBr) = fortAshlarF.get()
            val (fortPlinthDiff, fortPlinthBr) = fortPlinthF.get()
            val (rallyMosaicDiff, rallyMosaicBr) = rallyMosaicF.get()
            val (rallyVelvetDiff, rallyVelvetBr) = rallyVelvetF.get()
            val (rallyBronzeDiff, rallyBronzeBr) = rallyBronzeF.get()
            val (vineStoneDiff, vineStoneBr) = vineStoneF.get()
            val (vineTileDiff, vineTileBr) = vineTileF.get()
            val (vineFoliageDiff, vineFoliageBr) = vineFoliageF.get()
            val (wineryOakDiff, wineryOakBr) = wineryOakF.get()
            val (wineryCopperDiff, wineryCopperBr) = wineryCopperF.get()
            val (wineryStoneDiff, wineryStoneBr) = wineryStoneF.get()
            val (rabbitFurDiff, rabbitFurBr) = rabbitFurF.get()
            val (bearFurDiff, bearFurBr) = bearFurF.get()
            val (fishScalesDiff, fishScalesBr) = fishScalesF.get()
            val (amazonCanopyDiff, amazonCanopyBr) = amazonCanopyF.get()
            val (amazonBarkDiff, amazonBarkBr) = amazonBarkF.get()
            val (shipyardOakHullDiff, shipyardOakHullBr) = shipyardOakF.get()
            val (shipyardGraniteQuayDiff, shipyardGraniteQuayBr) = shipyardGraniteF.get()
            val (shipyardSailclothDiff, shipyardSailclothBr) = shipyardSailF.get()
            val (harborVerdigrisCopperDiff, harborVerdigrisCopperBr) = harborCopperF.get()
            val (harborLighthouseStoneDiff, harborLighthouseStoneBr) = harborLighthouseF.get()
            val (kontorGuildStoneDiff, kontorGuildStoneBr) = kontorGuildStoneF.get()
            val (kontorMosaicPlazaDiff, kontorMosaicPlazaBr) = kontorMosaicPlazaF.get()
            val (waterNormal, waterOptics) = waterF.get()
            WorldPbrBitmaps(
                grassDiff = grassDiff,
                grassBr = grassBr,
                rockDiff = rockDiff,
                rockBr = rockBr,
                sandSnowDiff = sandSnowDiff,
                sandSnowBr = sandSnowBr,
                foliageDiff = foliageDiff,
                foliageBr = foliageBr,
                plowedSoilDiff = plowedSoilDiff,
                plowedSoilBr = plowedSoilBr,
                palaceLimestoneDiff = pLimeDiff,
                palaceLimestoneBr = pLimeBr,
                palaceFacadeDiff = pFacDiff,
                palaceFacadeBr = pFacBr,
                palaceGoldDiff = pGoldDiff,
                palaceGoldBr = pGoldBr,
                palaceMansardDiff = pMansDiff,
                palaceMansardBr = pMansBr,
                pigMudGroundDiff = pigMudDiff,
                pigMudGroundBr = pigMudBr,
                pigSkinDiff = pigSkinDiff,
                pigSkinBr = pigSkinBr,
                cowHideDiff = cowHideDiff,
                cowHideBr = cowHideBr,
                marketCobbleDiff = mktCobbleDiff,
                marketCobbleBr = mktCobbleBr,
                marketBrickDiff = mktBrickDiff,
                marketBrickBr = mktBrickBr,
                marketAwningDiff = mktAwningDiff,
                marketAwningBr = mktAwningBr,
                smelterBrickDiff = smBrickDiff,
                smelterBrickBr = smBrickBr,
                smelterIronDiff = smIronDiff,
                smelterIronBr = smIronBr,
                smelterMoltenDiff = smMoltenDiff,
                smelterMoltenBr = smMoltenBr,
                fortressAshlarDiff = fortAshlarDiff,
                fortressAshlarBr = fortAshlarBr,
                fortressPlinthDiff = fortPlinthDiff,
                fortressPlinthBr = fortPlinthBr,
                rallyParadeMosaicDiff = rallyMosaicDiff,
                rallyParadeMosaicBr = rallyMosaicBr,
                rallyVelvetDamaskDiff = rallyVelvetDiff,
                rallyVelvetDamaskBr = rallyVelvetBr,
                rallyBronzeReliefDiff = rallyBronzeDiff,
                rallyBronzeReliefBr = rallyBronzeBr,
                vineyardTuscanStoneDiff = vineStoneDiff,
                vineyardTuscanStoneBr = vineStoneBr,
                vineyardTerracottaTileDiff = vineTileDiff,
                vineyardTerracottaTileBr = vineTileBr,
                vineyardGrapeFoliageDiff = vineFoliageDiff,
                vineyardGrapeFoliageBr = vineFoliageBr,
                wineryOakStaveDiff = wineryOakDiff,
                wineryOakStaveBr = wineryOakBr,
                wineryCopperStillDiff = wineryCopperDiff,
                wineryCopperStillBr = wineryCopperBr,
                wineryChateauStoneDiff = wineryStoneDiff,
                wineryChateauStoneBr = wineryStoneBr,
                rabbitFurDiff = rabbitFurDiff,
                rabbitFurBr = rabbitFurBr,
                bearFurDiff = bearFurDiff,
                bearFurBr = bearFurBr,
                fishScalesDiff = fishScalesDiff,
                fishScalesBr = fishScalesBr,
                amazonCanopyDiff = amazonCanopyDiff,
                amazonCanopyBr = amazonCanopyBr,
                amazonBarkDiff = amazonBarkDiff,
                amazonBarkBr = amazonBarkBr,
                shipyardOakHullDiff = shipyardOakHullDiff,
                shipyardOakHullBr = shipyardOakHullBr,
                shipyardGraniteQuayDiff = shipyardGraniteQuayDiff,
                shipyardGraniteQuayBr = shipyardGraniteQuayBr,
                shipyardSailclothDiff = shipyardSailclothDiff,
                shipyardSailclothBr = shipyardSailclothBr,
                harborVerdigrisCopperDiff = harborVerdigrisCopperDiff,
                harborVerdigrisCopperBr = harborVerdigrisCopperBr,
                harborLighthouseStoneDiff = harborLighthouseStoneDiff,
                harborLighthouseStoneBr = harborLighthouseStoneBr,
                kontorGuildStoneDiff = kontorGuildStoneDiff,
                kontorGuildStoneBr = kontorGuildStoneBr,
                kontorMosaicPlazaDiff = kontorMosaicPlazaDiff,
                kontorMosaicPlazaBr = kontorMosaicPlazaBr,
                waterNormal = waterNormal,
                waterOptics = waterOptics
            )
        }
    }

    fun generateBitmaps(
        resources: Resources? = null,
        sharedPool: java.util.concurrent.ExecutorService? = null,
        lowMemoryMode: Boolean = false
    ): WorldPbrBitmaps {
        val ownPool = sharedPool == null
        val pool = sharedPool ?: run {
            val workers = if (lowMemoryMode) {
                1
            } else {
                Runtime.getRuntime().availableProcessors().coerceIn(2, 8)
            }
            Executors.newFixedThreadPool(workers) { r ->
                Thread(r, "WorldPbrWorker").apply {
                    isDaemon = true
                    priority = Thread.NORM_PRIORITY
                }
            }
        }
        return try {
            submitBitmaps(resources, pool)()
        } finally {
            if (ownPool) pool.shutdownNow()
        }
    }

    class PbrUploadSession(private val bmps: WorldPbrBitmaps) {
        private val maxAniso = queryMaxAnisotropy()
        private var step = 0
        private var grassDiffTex = 0; private var grassBrTex = 0
        private var rockDiffTex = 0; private var rockBrTex = 0
        private var sandSnowDiffTex = 0; private var sandSnowBrTex = 0
        private var foliageDiffTex = 0; private var foliageBrTex = 0
        private var waterNormalTex = 0; private var waterOpticsTex = 0
        private var plowedSoilMat: MaterialGl? = null
        private var palaceLimestoneMat: MaterialGl? = null
        private var palaceFacadeMat: MaterialGl? = null
        private var palaceGoldMat: MaterialGl? = null
        private var palaceMansardMat: MaterialGl? = null
        private var pigMudGroundMat: MaterialGl? = null
        private var pigSkinMat: MaterialGl? = null
        private var cowHideMat: MaterialGl? = null
        private var marketCobbleMat: MaterialGl? = null
        private var marketBrickMat: MaterialGl? = null
        private var marketAwningMat: MaterialGl? = null
        private var smelterBrickMat: MaterialGl? = null
        private var smelterIronMat: MaterialGl? = null
        private var smelterMoltenMat: MaterialGl? = null
        private var fortressAshlarMat: MaterialGl? = null
        private var fortressPlinthMat: MaterialGl? = null
        private var rallyParadeMosaicMat: MaterialGl? = null
        private var rallyVelvetDamaskMat: MaterialGl? = null
        private var rallyBronzeReliefMat: MaterialGl? = null
        private var vineyardTuscanStoneMat: MaterialGl? = null
        private var vineyardTerracottaTileMat: MaterialGl? = null
        private var vineyardGrapeFoliageMat: MaterialGl? = null
        private var wineryOakStaveMat: MaterialGl? = null
        private var wineryCopperStillMat: MaterialGl? = null
        private var wineryChateauStoneMat: MaterialGl? = null
        private var rabbitFurMat: MaterialGl? = null
        private var bearFurMat: MaterialGl? = null
        private var fishScalesMat: MaterialGl? = null
        private var amazonCanopyMat: MaterialGl? = null
        private var amazonBarkMat: MaterialGl? = null
        private var shipyardOakHullMat: MaterialGl? = null
        private var shipyardGraniteQuayMat: MaterialGl? = null
        private var shipyardSailclothMat: MaterialGl? = null
        private var harborVerdigrisCopperMat: MaterialGl? = null
        private var harborLighthouseStoneMat: MaterialGl? = null
        private var kontorGuildStoneMat: MaterialGl? = null
        private var kontorMosaicPlazaMat: MaterialGl? = null

        private val texIdScratch = IntArray(1)

        var result: WorldPbrGl? = null
            private set

        private fun uploadAndFree(bmp: Bitmap): Int {
            val id = uploadSeamlessTexture(bmp, maxAniso, idScratch = texIdScratch)
            if (!bmp.isRecycled) bmp.recycle()
            return id
        }

        /** Uploads one PBR material pair and immediately recycles its bitmaps. Returns true when all 12 pairs are done. */
        fun stepNext(): Boolean {
            if (result != null) return true
            when (step++) {
                0 -> {
                    grassDiffTex = uploadAndFree(bmps.grassDiff)
                    grassBrTex = uploadAndFree(bmps.grassBr)
                }
                1 -> {
                    rockDiffTex = uploadAndFree(bmps.rockDiff)
                    rockBrTex = uploadAndFree(bmps.rockBr)
                }
                2 -> {
                    sandSnowDiffTex = uploadAndFree(bmps.sandSnowDiff)
                    sandSnowBrTex = uploadAndFree(bmps.sandSnowBr)
                }
                3 -> {
                    foliageDiffTex = uploadAndFree(bmps.foliageDiff)
                    foliageBrTex = uploadAndFree(bmps.foliageBr)
                }
                4 -> {
                    plowedSoilMat = MaterialGl(
                        diffuseTex = uploadAndFree(bmps.plowedSoilDiff),
                        bumpRoughTex = uploadAndFree(bmps.plowedSoilBr),
                        roughnessBase = 0.90f, bumpStrength = 0.48f, metalness = 0.01f, translucency = 0f
                    )
                }
                5 -> {
                    palaceLimestoneMat = MaterialGl(
                        diffuseTex = uploadAndFree(bmps.palaceLimestoneDiff),
                        bumpRoughTex = uploadAndFree(bmps.palaceLimestoneBr),
                        roughnessBase = 0.62f, bumpStrength = 0.40f, metalness = 0.03f, translucency = 0f
                    )
                }
                6 -> {
                    palaceFacadeMat = MaterialGl(
                        diffuseTex = uploadAndFree(bmps.palaceFacadeDiff),
                        bumpRoughTex = uploadAndFree(bmps.palaceFacadeBr),
                        roughnessBase = 0.54f, bumpStrength = 0.48f, metalness = 0.10f, translucency = 0f
                    )
                }
                7 -> {
                    palaceGoldMat = MaterialGl(
                        diffuseTex = uploadAndFree(bmps.palaceGoldDiff),
                        bumpRoughTex = uploadAndFree(bmps.palaceGoldBr),
                        roughnessBase = 0.24f, bumpStrength = 0.34f, metalness = 0.88f, translucency = 0f
                    )
                }
                8 -> {
                    palaceMansardMat = MaterialGl(
                        diffuseTex = uploadAndFree(bmps.palaceMansardDiff),
                        bumpRoughTex = uploadAndFree(bmps.palaceMansardBr),
                        roughnessBase = 0.46f, bumpStrength = 0.46f, metalness = 0.14f, translucency = 0f
                    )
                }
                9 -> {
                    pigMudGroundMat = MaterialGl(
                        diffuseTex = uploadAndFree(bmps.pigMudGroundDiff),
                        bumpRoughTex = uploadAndFree(bmps.pigMudGroundBr),
                        roughnessBase = 0.42f, bumpStrength = 0.56f, metalness = 0.04f, translucency = 0f
                    )
                }
                10 -> {
                    pigSkinMat = MaterialGl(
                        diffuseTex = uploadAndFree(bmps.pigSkinDiff),
                        bumpRoughTex = uploadAndFree(bmps.pigSkinBr),
                        roughnessBase = 0.58f, bumpStrength = 0.24f, metalness = 0.01f, translucency = 0.12f
                    )
                }
                11 -> {
                    cowHideMat = MaterialGl(
                        diffuseTex = uploadAndFree(bmps.cowHideDiff),
                        bumpRoughTex = uploadAndFree(bmps.cowHideBr),
                        roughnessBase = 0.48f, bumpStrength = 0.34f, metalness = 0.02f, translucency = 0.08f
                    )
                }
                12 -> {
                    marketCobbleMat = MaterialGl(
                        diffuseTex = uploadAndFree(bmps.marketCobbleDiff),
                        bumpRoughTex = uploadAndFree(bmps.marketCobbleBr),
                        roughnessBase = 0.62f, bumpStrength = 0.56f, metalness = 0.04f, translucency = 0f
                    )
                }
                13 -> {
                    marketBrickMat = MaterialGl(
                        diffuseTex = uploadAndFree(bmps.marketBrickDiff),
                        bumpRoughTex = uploadAndFree(bmps.marketBrickBr),
                        roughnessBase = 0.78f, bumpStrength = 0.54f, metalness = 0.02f, translucency = 0f
                    )
                }
                14 -> {
                    marketAwningMat = MaterialGl(
                        diffuseTex = uploadAndFree(bmps.marketAwningDiff),
                        bumpRoughTex = uploadAndFree(bmps.marketAwningBr),
                        roughnessBase = 0.84f, bumpStrength = 0.34f, metalness = 0.01f, translucency = 0.06f
                    )
                }
                15 -> {
                    smelterBrickMat = MaterialGl(
                        diffuseTex = uploadAndFree(bmps.smelterBrickDiff),
                        bumpRoughTex = uploadAndFree(bmps.smelterBrickBr),
                        roughnessBase = 0.82f, bumpStrength = 0.62f, metalness = 0.04f, translucency = 0f
                    )
                }
                16 -> {
                    smelterIronMat = MaterialGl(
                        diffuseTex = uploadAndFree(bmps.smelterIronDiff),
                        bumpRoughTex = uploadAndFree(bmps.smelterIronBr),
                        roughnessBase = 0.36f, bumpStrength = 0.60f, metalness = 0.78f, translucency = 0f
                    )
                }
                17 -> {
                    smelterMoltenMat = MaterialGl(
                        diffuseTex = uploadAndFree(bmps.smelterMoltenDiff),
                        bumpRoughTex = uploadAndFree(bmps.smelterMoltenBr),
                        roughnessBase = 0.22f, bumpStrength = 0.42f, metalness = 0.14f, translucency = 0.78f
                    )
                }
                18 -> {
                    fortressAshlarMat = MaterialGl(
                        diffuseTex = uploadAndFree(bmps.fortressAshlarDiff),
                        bumpRoughTex = uploadAndFree(bmps.fortressAshlarBr),
                        roughnessBase = 0.78f, bumpStrength = 0.64f, metalness = 0.03f, translucency = 0f
                    )
                }
                19 -> {
                    fortressPlinthMat = MaterialGl(
                        diffuseTex = uploadAndFree(bmps.fortressPlinthDiff),
                        bumpRoughTex = uploadAndFree(bmps.fortressPlinthBr),
                        roughnessBase = 0.74f, bumpStrength = 0.68f, metalness = 0.04f, translucency = 0f
                    )
                }
                20 -> {
                    rallyParadeMosaicMat = MaterialGl(
                        diffuseTex = uploadAndFree(bmps.rallyParadeMosaicDiff),
                        bumpRoughTex = uploadAndFree(bmps.rallyParadeMosaicBr),
                        roughnessBase = 0.56f, bumpStrength = 0.64f, metalness = 0.08f, translucency = 0f
                    )
                }
                21 -> {
                    rallyVelvetDamaskMat = MaterialGl(
                        diffuseTex = uploadAndFree(bmps.rallyVelvetDamaskDiff),
                        bumpRoughTex = uploadAndFree(bmps.rallyVelvetDamaskBr),
                        roughnessBase = 0.78f, bumpStrength = 0.44f, metalness = 0.04f, translucency = 0.08f
                    )
                }
                22 -> {
                    rallyBronzeReliefMat = MaterialGl(
                        diffuseTex = uploadAndFree(bmps.rallyBronzeReliefDiff),
                        bumpRoughTex = uploadAndFree(bmps.rallyBronzeReliefBr),
                        roughnessBase = 0.28f, bumpStrength = 0.66f, metalness = 0.86f, translucency = 0f
                    )
                }
                23 -> {
                    vineyardTuscanStoneMat = MaterialGl(
                        diffuseTex = uploadAndFree(bmps.vineyardTuscanStoneDiff),
                        bumpRoughTex = uploadAndFree(bmps.vineyardTuscanStoneBr),
                        roughnessBase = 0.78f, bumpStrength = 0.64f, metalness = 0.02f, translucency = 0f
                    )
                }
                24 -> {
                    vineyardTerracottaTileMat = MaterialGl(
                        diffuseTex = uploadAndFree(bmps.vineyardTerracottaTileDiff),
                        bumpRoughTex = uploadAndFree(bmps.vineyardTerracottaTileBr),
                        roughnessBase = 0.68f, bumpStrength = 0.68f, metalness = 0.03f, translucency = 0f
                    )
                }
                25 -> {
                    vineyardGrapeFoliageMat = MaterialGl(
                        diffuseTex = uploadAndFree(bmps.vineyardGrapeFoliageDiff),
                        bumpRoughTex = uploadAndFree(bmps.vineyardGrapeFoliageBr),
                        roughnessBase = 0.64f, bumpStrength = 0.56f, metalness = 0.01f, translucency = 0.24f
                    )
                }
                26 -> {
                    wineryOakStaveMat = MaterialGl(
                        diffuseTex = uploadAndFree(bmps.wineryOakStaveDiff),
                        bumpRoughTex = uploadAndFree(bmps.wineryOakStaveBr),
                        roughnessBase = 0.72f, bumpStrength = 0.68f, metalness = 0.04f, translucency = 0f
                    )
                }
                27 -> {
                    wineryCopperStillMat = MaterialGl(
                        diffuseTex = uploadAndFree(bmps.wineryCopperStillDiff),
                        bumpRoughTex = uploadAndFree(bmps.wineryCopperStillBr),
                        roughnessBase = 0.26f, bumpStrength = 0.62f, metalness = 0.88f, translucency = 0f
                    )
                }
                28 -> {
                    wineryChateauStoneMat = MaterialGl(
                        diffuseTex = uploadAndFree(bmps.wineryChateauStoneDiff),
                        bumpRoughTex = uploadAndFree(bmps.wineryChateauStoneBr),
                        roughnessBase = 0.76f, bumpStrength = 0.66f, metalness = 0.02f, translucency = 0f
                    )
                }
                29 -> {
                    rabbitFurMat = MaterialGl(
                        diffuseTex = uploadAndFree(bmps.rabbitFurDiff),
                        bumpRoughTex = uploadAndFree(bmps.rabbitFurBr),
                        roughnessBase = 0.84f, bumpStrength = 0.42f, metalness = 0.0f, translucency = 0.22f
                    )
                }
                30 -> {
                    bearFurMat = MaterialGl(
                        diffuseTex = uploadAndFree(bmps.bearFurDiff),
                        bumpRoughTex = uploadAndFree(bmps.bearFurBr),
                        roughnessBase = 0.86f, bumpStrength = 0.56f, metalness = 0.0f, translucency = 0.08f
                    )
                }
                31 -> {
                    fishScalesMat = MaterialGl(
                        diffuseTex = uploadAndFree(bmps.fishScalesDiff),
                        bumpRoughTex = uploadAndFree(bmps.fishScalesBr),
                        roughnessBase = 0.24f, bumpStrength = 0.48f, metalness = 0.16f, translucency = 0.16f
                    )
                }
                32 -> {
                    amazonCanopyMat = MaterialGl(
                        diffuseTex = uploadAndFree(bmps.amazonCanopyDiff),
                        bumpRoughTex = uploadAndFree(bmps.amazonCanopyBr),
                        roughnessBase = 0.56f, bumpStrength = 0.58f, metalness = 0.0f, translucency = 0.28f
                    )
                }
                33 -> {
                    amazonBarkMat = MaterialGl(
                        diffuseTex = uploadAndFree(bmps.amazonBarkDiff),
                        bumpRoughTex = uploadAndFree(bmps.amazonBarkBr),
                        roughnessBase = 0.86f, bumpStrength = 0.68f, metalness = 0.0f, translucency = 0.0f
                    )
                }
                34 -> {
                    shipyardOakHullMat = MaterialGl(
                        diffuseTex = uploadAndFree(bmps.shipyardOakHullDiff),
                        bumpRoughTex = uploadAndFree(bmps.shipyardOakHullBr),
                        roughnessBase = 0.64f, bumpStrength = 0.66f, metalness = 0.06f, translucency = 0.0f
                    )
                }
                35 -> {
                    shipyardGraniteQuayMat = MaterialGl(
                        diffuseTex = uploadAndFree(bmps.shipyardGraniteQuayDiff),
                        bumpRoughTex = uploadAndFree(bmps.shipyardGraniteQuayBr),
                        roughnessBase = 0.78f, bumpStrength = 0.70f, metalness = 0.0f, translucency = 0.0f
                    )
                }
                36 -> {
                    shipyardSailclothMat = MaterialGl(
                        diffuseTex = uploadAndFree(bmps.shipyardSailclothDiff),
                        bumpRoughTex = uploadAndFree(bmps.shipyardSailclothBr),
                        roughnessBase = 0.82f, bumpStrength = 0.46f, metalness = 0.0f, translucency = 0.22f
                    )
                }
                37 -> {
                    harborVerdigrisCopperMat = MaterialGl(
                        diffuseTex = uploadAndFree(bmps.harborVerdigrisCopperDiff),
                        bumpRoughTex = uploadAndFree(bmps.harborVerdigrisCopperBr),
                        roughnessBase = 0.42f, bumpStrength = 0.62f, metalness = 0.58f, translucency = 0.0f
                    )
                }
                38 -> {
                    harborLighthouseStoneMat = MaterialGl(
                        diffuseTex = uploadAndFree(bmps.harborLighthouseStoneDiff),
                        bumpRoughTex = uploadAndFree(bmps.harborLighthouseStoneBr),
                        roughnessBase = 0.76f, bumpStrength = 0.64f, metalness = 0.0f, translucency = 0.0f
                    )
                }
                39 -> {
                    kontorGuildStoneMat = MaterialGl(
                        diffuseTex = uploadAndFree(bmps.kontorGuildStoneDiff),
                        bumpRoughTex = uploadAndFree(bmps.kontorGuildStoneBr),
                        roughnessBase = 0.74f, bumpStrength = 0.66f, metalness = 0.0f, translucency = 0.0f
                    )
                }
                40 -> {
                    kontorMosaicPlazaMat = MaterialGl(
                        diffuseTex = uploadAndFree(bmps.kontorMosaicPlazaDiff),
                        bumpRoughTex = uploadAndFree(bmps.kontorMosaicPlazaBr),
                        roughnessBase = 0.72f, bumpStrength = 0.62f, metalness = 0.0f, translucency = 0.0f
                    )
                }
                else -> {
                    waterNormalTex = uploadAndFree(bmps.waterNormal)
                    waterOpticsTex = uploadAndFree(bmps.waterOptics)
                    val stableSandMat = MaterialGl(
                        diffuseTex = sandSnowDiffTex,
                        bumpRoughTex = sandSnowBrTex,
                        roughnessBase = 0.80f, bumpStrength = 0.52f, metalness = 0.0f, translucency = 0f
                    )
                    val naturalRockMat = MaterialGl(
                        diffuseTex = rockDiffTex,
                        bumpRoughTex = rockBrTex,
                        roughnessBase = 0.84f, bumpStrength = 0.70f, metalness = 0.02f, translucency = 0f
                    )
                    result = WorldPbrGl(
                        grassDiffTex = grassDiffTex,
                        grassBrTex = grassBrTex,
                        rockDiffTex = rockDiffTex,
                        rockBrTex = rockBrTex,
                        sandSnowDiffTex = sandSnowDiffTex,
                        sandSnowBrTex = sandSnowBrTex,
                        foliageDiffTex = foliageDiffTex,
                        foliageBrTex = foliageBrTex,
                        waterNormalTex = waterNormalTex,
                        waterOpticsTex = waterOpticsTex,
                        plowedSoilMat = plowedSoilMat!!,
                        palaceLimestoneMat = palaceLimestoneMat!!,
                        palaceFacadeMat = palaceFacadeMat!!,
                        palaceGoldMat = palaceGoldMat!!,
                        palaceMansardMat = palaceMansardMat!!,
                        pigMudGroundMat = pigMudGroundMat!!,
                        pigSkinMat = pigSkinMat!!,
                        cowHideMat = cowHideMat!!,
                        stableSandMat = stableSandMat,
                        marketCobbleMat = marketCobbleMat!!,
                        marketBrickMat = marketBrickMat!!,
                        marketAwningMat = marketAwningMat!!,
                        smelterBrickMat = smelterBrickMat!!,
                        smelterIronMat = smelterIronMat!!,
                        smelterMoltenMat = smelterMoltenMat!!,
                        fortressAshlarMat = fortressAshlarMat!!,
                        fortressPlinthMat = fortressPlinthMat!!,
                        rallyParadeMosaicMat = rallyParadeMosaicMat!!,
                        rallyVelvetDamaskMat = rallyVelvetDamaskMat!!,
                        rallyBronzeReliefMat = rallyBronzeReliefMat!!,
                        vineyardTuscanStoneMat = vineyardTuscanStoneMat!!,
                        vineyardTerracottaTileMat = vineyardTerracottaTileMat!!,
                        vineyardGrapeFoliageMat = vineyardGrapeFoliageMat!!,
                        wineryOakStaveMat = wineryOakStaveMat!!,
                        wineryCopperStillMat = wineryCopperStillMat!!,
                        wineryChateauStoneMat = wineryChateauStoneMat!!,
                        rabbitFurMat = rabbitFurMat!!,
                        bearFurMat = bearFurMat!!,
                        fishScalesMat = fishScalesMat!!,
                        amazonCanopyMat = amazonCanopyMat!!,
                        amazonBarkMat = amazonBarkMat!!,
                        shipyardOakHullMat = shipyardOakHullMat!!,
                        shipyardGraniteQuayMat = shipyardGraniteQuayMat!!,
                        shipyardSailclothMat = shipyardSailclothMat!!,
                        harborVerdigrisCopperMat = harborVerdigrisCopperMat!!,
                        harborLighthouseStoneMat = harborLighthouseStoneMat!!,
                        kontorGuildStoneMat = kontorGuildStoneMat!!,
                        kontorMosaicPlazaMat = kontorMosaicPlazaMat!!,
                        naturalRockMat = naturalRockMat
                    )
                    return true
                }
            }
            return false
        }

        fun recycleRemaining() {
            recycleBitmaps(bmps)
        }
    }

    fun recycleBitmaps(bmps: WorldPbrBitmaps) {
        val all = arrayOf(
            bmps.grassDiff, bmps.grassBr, bmps.rockDiff, bmps.rockBr,
            bmps.sandSnowDiff, bmps.sandSnowBr, bmps.foliageDiff, bmps.foliageBr,
            bmps.plowedSoilDiff, bmps.plowedSoilBr, bmps.palaceLimestoneDiff, bmps.palaceLimestoneBr,
            bmps.palaceFacadeDiff, bmps.palaceFacadeBr, bmps.palaceGoldDiff, bmps.palaceGoldBr,
            bmps.palaceMansardDiff, bmps.palaceMansardBr, bmps.pigMudGroundDiff, bmps.pigMudGroundBr,
            bmps.pigSkinDiff, bmps.pigSkinBr, bmps.cowHideDiff, bmps.cowHideBr,
            bmps.marketCobbleDiff, bmps.marketCobbleBr, bmps.marketBrickDiff, bmps.marketBrickBr,
            bmps.marketAwningDiff, bmps.marketAwningBr,
            bmps.smelterBrickDiff, bmps.smelterBrickBr, bmps.smelterIronDiff, bmps.smelterIronBr,
            bmps.smelterMoltenDiff, bmps.smelterMoltenBr,
            bmps.fortressAshlarDiff, bmps.fortressAshlarBr,
            bmps.fortressPlinthDiff, bmps.fortressPlinthBr,
            bmps.rallyParadeMosaicDiff, bmps.rallyParadeMosaicBr,
            bmps.rallyVelvetDamaskDiff, bmps.rallyVelvetDamaskBr,
            bmps.rallyBronzeReliefDiff, bmps.rallyBronzeReliefBr,
            bmps.vineyardTuscanStoneDiff, bmps.vineyardTuscanStoneBr,
            bmps.vineyardTerracottaTileDiff, bmps.vineyardTerracottaTileBr,
            bmps.vineyardGrapeFoliageDiff, bmps.vineyardGrapeFoliageBr,
            bmps.wineryOakStaveDiff, bmps.wineryOakStaveBr,
            bmps.wineryCopperStillDiff, bmps.wineryCopperStillBr,
            bmps.wineryChateauStoneDiff, bmps.wineryChateauStoneBr,
            bmps.rabbitFurDiff, bmps.rabbitFurBr,
            bmps.bearFurDiff, bmps.bearFurBr,
            bmps.fishScalesDiff, bmps.fishScalesBr,
            bmps.amazonCanopyDiff, bmps.amazonCanopyBr,
            bmps.amazonBarkDiff, bmps.amazonBarkBr,
            bmps.shipyardOakHullDiff, bmps.shipyardOakHullBr,
            bmps.shipyardGraniteQuayDiff, bmps.shipyardGraniteQuayBr,
            bmps.shipyardSailclothDiff, bmps.shipyardSailclothBr,
            bmps.harborVerdigrisCopperDiff, bmps.harborVerdigrisCopperBr,
            bmps.harborLighthouseStoneDiff, bmps.harborLighthouseStoneBr,
            bmps.kontorGuildStoneDiff, bmps.kontorGuildStoneBr,
            bmps.kontorMosaicPlazaDiff, bmps.kontorMosaicPlazaBr,
            bmps.waterNormal, bmps.waterOptics
        )
        for (b in all) {
            if (!b.isRecycled) b.recycle()
        }
    }

    fun beginUpload(bmps: WorldPbrBitmaps): PbrUploadSession = PbrUploadSession(bmps)

    fun uploadAndRecycle(bmps: WorldPbrBitmaps): WorldPbrGl {
        val session = beginUpload(bmps)
        while (!session.stepNext()) {
            // Upload all pairs synchronously
        }
        return session.result!!
    }

    private fun queryMaxAnisotropy(): Float {
        val exts = GLES20.glGetString(GLES20.GL_EXTENSIONS) ?: return 1f
        if (!exts.contains("GL_EXT_texture_filter_anisotropic")) return 1f
        val buf = FloatArray(1)
        GLES20.glGetFloatv(GL_MAX_TEXTURE_MAX_ANISOTROPY_EXT, buf, 0)
        return min(8f, buf[0].coerceAtLeast(1f))
    }

    private fun uploadSeamlessTexture(
        bmp: Bitmap,
        maxAniso: Float,
        clampV: Boolean = false,
        idScratch: IntArray = IntArray(1)
    ): Int {
        GLES20.glGenTextures(1, idScratch, 0)
        val id = idScratch[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, id)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_REPEAT)
        GLES20.glTexParameteri(
            GLES20.GL_TEXTURE_2D,
            GLES20.GL_TEXTURE_WRAP_T,
            if (clampV) GLES20.GL_CLAMP_TO_EDGE else GLES20.GL_REPEAT
        )
        if (maxAniso > 1.0f) {
            GLES20.glTexParameterf(GLES20.GL_TEXTURE_2D, GL_TEXTURE_MAX_ANISOTROPY_EXT, maxAniso)
        }
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
        GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
        return id
    }

    /**
     * Exact 512x512 seamless replica of the locked Anno 1800 village square's mottled European meadow
     * with soft anti-aliased clover ovals (zero high-frequency 1px aliasing noise!).
     */
    private fun drawAnnoMeadowTile512(): Bitmap {
        val s = 512
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = FastRng(1800)

        c.drawColor(Color.rgb(84, 101, 50))
        val grassColors = intArrayOf(
            Color.rgb(70, 85, 40),
            Color.rgb(85, 102, 51),
            Color.rgb(104, 121, 63),
            Color.rgb(64, 78, 36),
            Color.rgb(112, 128, 68)
        )
        // Broad velvety painterly ovals matching locked village meadow brushwork
        for (i in 0 until 820) {
            p.color = grassColors[rng.nextInt(grassColors.size)]
            p.alpha = 52 + rng.nextInt(48)
            val cx = rng.nextFloat() * s
            val cy = rng.nextFloat() * s
            val rx = 10f + rng.nextFloat() * 34f
            val ry = 8f + rng.nextFloat() * 24f
            for (ox in -1..1) {
                for (oy in -1..1) {
                    val px = cx + ox * s
                    val py = cy + oy * s
                    if (px + rx >= 0 && px - rx <= s && py + ry >= 0 && py - ry <= s) {
                        c.drawOval(RectF(px - rx, py - ry, px + rx, py + ry), p)
                    }
                }
            }
        }
        // Soft anti-aliased medium clover tufts (replaces aliased 2px pixel flecks that shimmer on motion)
        for (i in 0 until 1500) {
            p.color = if (rng.nextFloat() > 0.5f) Color.argb(56, 108, 125, 63) else Color.argb(52, 60, 74, 34)
            val cx = rng.nextFloat() * s
            val cy = rng.nextFloat() * s
            val r = 2.6f + rng.nextFloat() * 3.8f
            c.drawCircle(cx, cy, r, p)
        }
        return bmp
    }

    // Photorealistic 512x512 seamless oak leaf cluster albedo (luminance-balanced around high-key botanical
    // target so biome vertex tinting preserves exact Anno oak, boreal conifer, jungle, savanna & palm palettes!)
    private fun buildBotanicalFoliagePbrPair512(resources: Resources?, scratch: PbrScratch512): Pair<Bitmap, Bitmap> {
        val s = 512
        val photo = decodeSeamlessDrawable512(resources, R.drawable.img_tree_canopy_albedo_1797693490939)
        if (photo != null) {
            val px = scratch.px
            val lumArr = scratch.lum
            photo.getPixels(px, 0, s, 0, 0, s, s)
            for (i in 0 until s * s) {
                val col = px[i]
                val r = (col ushr 16) and 0xFF
                val g = (col ushr 8) and 0xFF
                val b = col and 0xFF
                // Preserve crisp individual leaf contrast, veins & dark inner crevices while lifting to high-key albedo
                val lum = (0.299f * r + 0.587f * g + 0.114f * b) * (1f / 255f)
                val nr = (lum * 0.52f + (r * (1f / 255f)) * 0.48f) * 1.48f + 0.24f
                val ng = (lum * 0.44f + (g * (1f / 255f)) * 0.56f) * 1.42f + 0.27f
                val nb = (lum * 0.58f + (b * (1f / 255f)) * 0.42f) * 1.44f + 0.21f
                val or = (nr * 255f).toInt().coerceIn(48, 248)
                val og = (ng * 255f).toInt().coerceIn(58, 252)
                val ob = (nb * 255f).toInt().coerceIn(40, 238)
                px[i] = (0xFF shl 24) or (or shl 16) or (og shl 8) or ob
                lumArr[i] = ((or * 77 + og * 150 + ob * 29) ushr 8).toByte()
            }
            photo.setPixels(px, 0, s, 0, 0, s, s)
            return photo to deriveSobelFromLum(s, s, lumArr, px, baseRough = 0.68f, bumpScale = 3.4f)
        }
        val fb = drawBotanicalFoliageFallback512()
        return fb to deriveSobelBumpRough(fb, baseRough = 0.68f, bumpScale = 3.4f, scratch = scratch)
    }

    private fun drawBotanicalFoliageFallback512(): Bitmap {
        val s = 512
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = FastRng(1212)
        c.drawColor(Color.rgb(168, 190, 144))
        for (i in 0 until 2200) {
            val v = 128 + rng.nextInt(112)
            p.color = Color.argb(156, (v * 0.88f).toInt(), v, (v * 0.76f).toInt())
            val cx = rng.nextFloat() * s
            val cy = rng.nextFloat() * s
            val rx = 5.0f + rng.nextFloat() * 9.0f
            val ry = 3.8f + rng.nextFloat() * 7.0f
            for (ox in -1..1) {
                for (oy in -1..1) {
                    val px = cx + ox * s
                    val py = cy + oy * s
                    if (px + rx >= 0 && px - rx <= s && py + ry >= 0 && py - ry <= s) {
                        c.drawOval(RectF(px - rx, py - ry, px + rx, py + ry), p)
                    }
                }
            }
        }
        return bmp
    }

    // Smooth continuous painterly cliff rock & canyon strata (zero raw 1px hash static!)
    private fun drawPainterlyRockTile512(): Bitmap {
        val s = 512
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val px = IntArray(s * s)
        val twoPi = (2.0 * PI).toFloat()

        for (y in 0 until s) {
            val fy = y.toFloat() / s
            val strataBase = sin(fy * twoPi * 4f) * 0.50f + sin(fy * twoPi * 10f + 1.2f) * 0.32f + sin(fy * twoPi * 18f) * 0.18f
            for (x in 0 until s) {
                val fx = x.toFloat() / s
                val warp = sin(fx * twoPi * 3f + cos(fy * twoPi * 4f) * 1.3f) * 0.34f +
                    cos(fx * twoPi * 6f - fy * twoPi * 5f) * 0.22f
                val band = sin((fy + warp * 0.045f) * twoPi * 8f) * 0.48f + strataBase * 0.52f
                // Soft smoothstepped geological fractures (anti-aliased instead of binary 1px threshold!)
                val crackA = abs(sin((fx * 3f + fy * 2f + warp * 0.35f) * PI.toFloat()))
                val crackB = abs(sin((fx * 5f - fy * 4f - warp * 0.25f) * PI.toFloat()))
                val cSmoothA = ((0.09f - crackA) / 0.09f).coerceIn(0f, 1f)
                val cSmoothB = ((0.07f - crackB) / 0.07f).coerceIn(0f, 1f)
                val crack = -(cSmoothA * cSmoothA * 24f + cSmoothB * cSmoothB * 18f)
                val microWave = sin(fx * twoPi * 24f + fy * twoPi * 19f) * 4.5f
                val lum = (212f + band * 24f + crack + microWave).toInt().coerceIn(112, 246)
                px[y * s + x] = Color.argb(255, lum, (lum - 2).coerceAtLeast(106), (lum - 5).coerceAtLeast(100))
            }
        }
        bmp.setPixels(px, 0, s, 0, 0, s, s)
        return bmp
    }

    // Smooth continuous wind-rippled sand dunes & sunlit snowdrifts (zero raw 1px static!)
    private fun drawPainterlySandSnowTile512(): Bitmap {
        val s = 512
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val px = IntArray(s * s)
        val twoPi = (2.0 * PI).toFloat()

        for (y in 0 until s) {
            val fy = y.toFloat() / s
            for (x in 0 until s) {
                val fx = x.toFloat() / s
                val undulate = sin(fx * twoPi * 2f + cos(fy * twoPi * 2f) * 0.8f) * 0.25f
                val ripple1 = sin((fy * 8f + fx * 2f + undulate) * twoPi)
                val ripple2 = sin((fy * 16f - fx * 3f + undulate * 1.3f) * twoPi) * 0.28f
                val crest = ((ripple1 + ripple2) * 0.5f + 0.5f).coerceIn(0f, 1f)
                val softGrain = sin(fx * twoPi * 22f - fy * twoPi * 17f) * 3.5f
                val lum = (214f + (crest - 0.5f) * 32f + softGrain).toInt().coerceIn(168, 250)
                px[y * s + x] = Color.argb(255, lum, lum, (lum - 2).coerceAtLeast(164))
            }
        }
        bmp.setPixels(px, 0, s, 0, 0, s, s)
        return bmp
    }

    /**
     * Exact seamless 512x512 replica of the locked Anno 1800 village's plowed potato/crop field
     * (dark soil troughs rgb(44,34,24), warm tilled ridges rgb(86,68,52), and lush leaf-base
     * dappled foliage spots along every ridge).
     */
    private fun drawPlowedCropSoilTile512(): Bitmap {
        val s = 512
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = FastRng(9091)

        c.drawColor(Color.rgb(64, 51, 38))
        val numRows = 16
        val step = s.toFloat() / numRows
        for (r in 0 until numRows) {
            val rx = r * step
            // Deep shaded furrow trough
            p.color = Color.rgb(44, 34, 24)
            c.drawRect(rx, 0f, rx + step * 0.34f, s.toFloat(), p)
            // Warm sunlit tilled soil ridge
            p.color = Color.rgb(86, 68, 52)
            c.drawRect(rx + step * 0.34f, 0f, rx + step * 0.78f, s.toFloat(), p)
            // Subtle organic soil clods along the ridge
            var cy = 6f
            while (cy < s.toFloat()) {
                p.color = if (rng.nextFloat() > 0.45f) Color.argb(120, 74, 58, 42) else Color.argb(110, 96, 77, 58)
                c.drawOval(
                    RectF(
                        rx + step * 0.36f, cy - 3.5f,
                        rx + step * 0.74f, cy + 3.5f
                    ),
                    p
                )
                // Lush green leafy base hints matching locked village potato rows
                p.color = if (rng.nextFloat() > 0.35f) Color.rgb(75, 95, 44) else Color.rgb(92, 114, 54)
                val lx = rx + step * 0.56f + (rng.nextFloat() - 0.5f) * 3.0f
                val ly = cy + (rng.nextFloat() - 0.5f) * 3.0f
                val rad = 4.2f + rng.nextFloat() * 2.4f
                c.drawCircle(lx, ly, rad, p)
                cy += 16f
            }
        }
        return bmp
    }

    // Smooth 2D value noise (zero 1px aliasing static!) for continuous realistic packed-earth soil
    private fun roadHash2(ix: Int, iy: Int): Float {
        var n = ix * 374761393 + iy * 668265263
        n = (n xor (n ushr 13)) * 1274126177
        return ((n xor (n ushr 16)) and 0x7FFFFFFF).toFloat() / 2147483647f
    }

    private fun roadValueNoise(x: Float, y: Float): Float {
        val ix = kotlin.math.floor(x).toInt()
        val iy = kotlin.math.floor(y).toInt()
        val fx = x - ix
        val fy = y - iy
        val ux = fx * fx * (3f - 2f * fx)
        val uy = fy * fy * (3f - 2f * fy)
        val a = roadHash2(ix, iy)
        val b = roadHash2(ix + 1, iy)
        val c = roadHash2(ix, iy + 1)
        val d = roadHash2(ix + 1, iy + 1)
        return (a + (b - a) * ux) + ((c + (d - c) * ux) - (a + (b - a) * ux)) * uy
    }

    private fun roadTileNoise(fx: Float, fy: Float, periodX: Int, periodY: Int): Float {
        val x = fx * periodX
        val y = fy * periodY
        val ix0 = kotlin.math.floor(x).toInt()
        val iy0 = kotlin.math.floor(y).toInt()
        val sx = x - ix0
        val sy = y - iy0
        val ux = sx * sx * (3f - 2f * sx)
        val uy = sy * sy * (3f - 2f * sy)
        val x0 = ((ix0 % periodX) + periodX) % periodX
        val x1 = (x0 + 1) % periodX
        val y0 = ((iy0 % periodY) + periodY) % periodY
        val y1 = (y0 + 1) % periodY
        val a = roadHash2(x0 + periodX * 17, y0 + periodY * 31)
        val b = roadHash2(x1 + periodX * 17, y0 + periodY * 31)
        val c = roadHash2(x0 + periodX * 17, y1 + periodY * 31)
        val d = roadHash2(x1 + periodX * 17, y1 + periodY * 31)
        return (a + (b - a) * ux) + ((c + (d - c) * ux) - (a + (b - a) * ux)) * uy
    }

    private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    private fun smin(a: Float, b: Float, k: Float): Float {
        val h = kotlin.math.max(k - abs(a - b), 0f) / k
        return min(a, b) - h * h * k * 0.25f
    }

    /**
     * Fast tileable 2D Worley/Voronoi cellular gravel evaluator:
     * returns packed (edgeDist = F2 - F1, cellHash01, tiltX, tiltY) into out4 for authentic
     * angular multi-faceted crushed stones with crisp crevice AO & 3D stone-facet normals.
     */
    private fun evalTileVoronoi(
        fx: Float,
        fy: Float,
        gridX: Int,
        gridY: Int,
        seed: Int,
        out4: FloatArray
    ) {
        val gx = fx * gridX
        val gy = fy * gridY
        val ix = kotlin.math.floor(gx).toInt()
        val iy = kotlin.math.floor(gy).toInt()
        val rx = gx - ix
        val ry = gy - iy

        var f1 = 10f
        var f2 = 10f
        var bestId = 0f
        var bestDx = 0f
        var bestDy = 0f

        for (oy in -1..1) {
            val cy = (((iy + oy) % gridY) + gridY) % gridY
            for (ox in -1..1) {
                val cx = (((ix + ox) % gridX) + gridX) % gridX
                val h1 = roadHash2(cx + seed * 37, cy + seed * 91)
                val h2 = roadHash2(cx + seed * 73 + 19, cy + seed * 41 + 53)
                val px = ox + 0.14f + h1 * 0.72f
                val py = oy + 0.14f + h2 * 0.72f
                val dx = px - rx
                val dy = py - ry
                val d2 = dx * dx + dy * dy
                if (d2 < f1) {
                    f2 = f1
                    f1 = d2
                    bestId = roadHash2(cx + seed * 13 + 7, cy + seed * 59 + 11)
                    bestDx = dx
                    bestDy = dy
                } else if (d2 < f2) {
                    f2 = d2
                }
            }
        }
        val d1 = kotlin.math.sqrt(f1)
        val d2 = kotlin.math.sqrt(f2)
        out4[0] = (d2 - d1).coerceIn(0f, 1f)
        out4[1] = bestId
        out4[2] = bestDx
        out4[3] = bestDy
    }

    /**
     * Paints layered botanical grass clumps (radiating curved blades + soft contact shadow)
     * seamlessly wrapped across X onto both the road bitmap and elevation heightfield.
     */
    private fun paintBotanicalGrassClump(
        c: Canvas,
        p: Paint,
        heightField: FloatArray,
        s: Int,
        cx: Float,
        cy: Float,
        radius: Float,
        rng: FastRng
    ) {
        // 1. Soft dark-green contact shadow beneath grass tuft
        p.style = Paint.Style.FILL
        p.color = Color.argb(92, 34, 54, 18)
        for (ox in -1..1) {
            val tx = cx + ox * s
            if (tx + radius * 1.4f >= 0f && tx - radius * 1.4f <= s) {
                c.drawOval(RectF(tx - radius * 0.95f, cy - radius * 0.65f, tx + radius * 0.95f, cy + radius * 0.65f), p)
            }
        }

        // 2. Dense leafy clover & grass base cluster
        val leafCount = (radius * 1.15f).toInt().coerceIn(7, 22)
        for (k in 0 until leafCount) {
            val ang = rng.nextFloat() * (2.0 * PI).toFloat()
            val dist = rng.nextFloat() * radius * 0.72f
            val lx = cx + cos(ang) * dist
            val ly = cy + sin(ang) * dist * 0.62f
            val lr = (2.6f + rng.nextFloat() * 4.2f) * (radius / 18f).coerceIn(0.65f, 1.45f)
            p.color = when (rng.nextInt(4)) {
                0 -> Color.argb(215, 58, 102, 28)
                1 -> Color.argb(225, 78, 128, 38)
                2 -> Color.argb(210, 96, 146, 46)
                else -> Color.argb(195, 48, 86, 24)
            }
            for (ox in -1..1) {
                val tx = lx + ox * s
                if (tx + lr >= 0f && tx - lr <= s) {
                    c.drawOval(RectF(tx - lr * 1.15f, ly - lr * 0.75f, tx + lr * 1.15f, ly + lr * 0.75f), p)
                }
            }
        }

        // 3. Crisp radiating sunlit grass blades arching outward over the gravel
        p.style = Paint.Style.STROKE
        p.strokeCap = Paint.Cap.ROUND
        val bladeCount = (radius * 1.35f).toInt().coerceIn(9, 28)
        for (k in 0 until bladeCount) {
            val ang = rng.nextFloat() * (2.0 * PI).toFloat()
            val startR = rng.nextFloat() * radius * 0.35f
            val len = radius * (0.48f + rng.nextFloat() * 0.75f)
            val bx0 = cx + cos(ang) * startR
            val by0 = cy + sin(ang) * startR * 0.65f
            val bx1 = cx + cos(ang) * len
            val by1 = cy + sin(ang) * len * 0.72f
            p.strokeWidth = 1.6f + rng.nextFloat() * 1.8f
            p.color = when (rng.nextInt(4)) {
                0 -> Color.argb(225, 114, 162, 52)
                1 -> Color.argb(215, 86, 138, 40)
                2 -> Color.argb(200, 62, 110, 30)
                else -> Color.argb(190, 126, 170, 60)
            }
            for (ox in -1..1) {
                val tx0 = bx0 + ox * s
                val tx1 = bx1 + ox * s
                if ((tx0 >= -4f && tx0 <= s + 4f) || (tx1 >= -4f && tx1 <= s + 4f)) {
                    c.drawLine(tx0, by0, tx1, by1, p)
                }
            }
        }
        p.style = Paint.Style.FILL

        // 4. Gently elevate heightfield under grass clump so sunlight catches lush tuft relief
        val rInt = (radius * 0.95f).toInt().coerceAtLeast(3)
        val icx = cx.toInt()
        val icy = cy.toInt()
        val invR2 = 1f / (radius * radius)
        for (dy in -rInt..rInt) {
            val yy = icy + dy
            if (yy < 0 || yy >= s) continue
            val row = yy * s
            val dy2 = (dy * dy).toFloat()
            for (dx in -rInt..rInt) {
                val d2 = dx * dx + dy2
                val falloff = (1f - d2 * invR2).coerceIn(0f, 1f)
                if (falloff <= 0f) continue
                val xx = ((icx + dx) % s + s) % s
                heightField[row + xx] = (heightField[row + xx] + falloff * falloff * 0.14f).coerceAtMost(0.99f)
            }
        }
    }

    /**
     * Photo-Grade 1024x1024 Country Gravel & Packed-Earth Dirt Road PBR Texture (100% OPAQUE RGB,
     * seamless in U, clamped in V):
     * - Two smooth, sun-bleached rosy-taupe/sandy-clay compacted wheel tracks (`v ≈ 0.33 & 0.67`)
     * - Dense multi-scale Voronoi angular crushed gravel along center ridge & outer shoulders with
     *   realistic mineral stone colors (quartz, rosy granite, taupe sandstone, slate, umber) & crevice AO
     * - Organic patchy lush green grass median clumps down the center ridge & overhanging grass verges
     * - True geometric stone-bevel + rut-concavity + grass-tuft 1024x1024 Sobel normal & roughness map!
     */
    fun createPhotoDirtRoadBitmaps(): Pair<Bitmap, Bitmap> {
        val s = 1024
        val diff = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val px = IntArray(s * s)
        val heightField = FloatArray(s * s)
        val extraTiltX = FloatArray(s * s)
        val extraTiltY = FloatArray(s * s)
        val twoPi = (2.0 * PI).toFloat()
        val vCoarse = FloatArray(4)
        val vFine = FloatArray(4)

        for (y in 0 until s) {
            val fy = (y + 0.5f) / s // 0..1 across width, 0.5 = center ridge
            val absV = abs(fy - 0.5f) * 2.0f // 0 at center, 1 at outer verge
            for (x in 0 until s) {
                val fx = (x + 0.5f) / s // 0..1 seamless along road length

                // Continuous smooth earth variation (zero 1px noise!)
                val nLo = roadTileNoise(fx, fy, 4, 6) - 0.5f
                val nMid = roadTileNoise(fx, fy, 12, 16) - 0.5f
                val nFine = roadTileNoise(fx, fy, 28, 32) - 0.5f
                val soilVar = nLo * 0.52f + nMid * 0.30f + nFine * 0.18f

                // Gently meandering smooth sun-bleached sandy-clay wheel tracks around fy = 0.335 & 0.665
                val sway = sin(fx * twoPi * 1f + 0.35f) * 0.011f + sin(fx * twoPi * 2f - 0.7f) * 0.005f
                val dTrackL = abs((fy + sway) - 0.335f)
                val dTrackR = abs((fy - sway * 0.8f) - 0.665f)
                val dTrack = min(dTrackL, dTrackR)
                val trackMask = 1f - smoothstep(0.052f, 0.128f, dTrack) // 1 inside smooth wheel track, 0 on gravel

                // Raised center gravel ridge (fy ≈ 0.5) & outer crushed-gravel shoulders (absV > 0.56)
                val centerRidge = 1f - smoothstep(0.035f, 0.145f, abs(fy - 0.5f))
                val outerShoulder = smoothstep(0.56f, 0.90f, absV)
                val outerVerge = smoothstep(0.76f, 0.98f, absV + nMid * 0.08f)

                // Dual-scale Voronoi angular crushed-gravel packing (dense on center ridge & outer shoulders, sparse in smooth tracks!)
                val gravelDensity = ((1f - trackMask * 0.86f) * (0.68f + 0.32f * kotlin.math.max(centerRidge, outerShoulder))).coerceIn(0.12f, 1.0f)
                evalTileVoronoi(fx, fy, 64, 64, seed = 11, out4 = vCoarse)
                evalTileVoronoi(fx + 0.07f, fy + 0.13f, 116, 116, seed = 29, out4 = vFine)

                val cEdge = vCoarse[0]
                val cId = vCoarse[1]
                val fEdge = vFine[0]
                val fId = vFine[1]

                // Stone bevel height & deep crevice AO between angular crushed stones
                val cBevel = smoothstep(0.02f, 0.22f, cEdge)
                val fBevel = smoothstep(0.02f, 0.24f, fEdge)
                val stoneRelief = (cBevel * 0.68f + fBevel * 0.32f)
                val creviceAO = 1f - (1f - smoothstep(0.0f, 0.16f, cEdge)) * 0.42f * gravelDensity -
                    (1f - smoothstep(0.0f, 0.14f, fEdge)) * 0.22f * gravelDensity

                // Rich earthy muddy yellow-brown ("똥색") gravel & earth-clod stone palette
                val mineralMix = cId * 0.72f + fId * 0.28f
                val stR: Float; val stG: Float; val stB: Float
                when {
                    mineralMix < 0.20f -> { stR = 150f; stG = 112f; stB = 52f } // warm ochre-brown clay pebble
                    mineralMix < 0.44f -> { stR = 126f; stG = 88f;  stB = 36f } // rich muddy yellow-brown clod
                    mineralMix < 0.68f -> { stR = 104f; stG = 72f;  stB = 28f } // deep earthy dung-brown stone
                    mineralMix < 0.86f -> { stR = 86f;  stG = 60f;  stB = 24f } // damp dark muddy gravel
                    mineralMix < 0.96f -> { stR = 68f;  stG = 46f;  stB = 18f } // wet dark-umber crevice stone
                    else -> { stR = 158f; stG = 120f; stB = 52f }               // dry ochre earth/straw fleck
                }
                // Subtle sunlit facet highlight on individual stones
                val facetLit = (0.90f + 0.22f * (cBevel - 0.5f) + (vCoarse[2] * 0.14f + vCoarse[3] * 0.14f)).coerceIn(0.76f, 1.16f)

                // Smooth compacted muddy yellow-brown ("똥색") wheel-track soil bed
                val drag = (roadTileNoise(fx, fy, 8, 36) - 0.5f) * 0.65f
                val baseR = 132f + soilVar * 20f + drag * 8f - (1f - trackMask) * 20f
                val baseG = 94f + soilVar * 15f + drag * 6f - (1f - trackMask) * 16f
                val baseB = 40f + soilVar * 9f + drag * 4f - (1f - trackMask) * 10f

                // Blend coarse faceted brown gravel & earth clods over packed mud bed according to gravelDensity
                val gBlend = (gravelDensity * (0.45f + 0.55f * stoneRelief)).coerceIn(0f, 0.94f)
                var r = (baseR * (1f - gBlend) + stR * facetLit * gBlend) * creviceAO
                var g = (baseG * (1f - gBlend) + stG * facetLit * gBlend) * creviceAO
                var b = (baseB * (1f - gBlend) + stB * facetLit * gBlend) * creviceAO

                // Under-turf organic moss/grass ground tint in patchy center median & lush outer verges
                val centerClumpN = roadTileNoise(fx + 0.21f, fy, 5, 8) * 0.65f + roadTileNoise(fx, fy + 0.37f, 13, 18) * 0.35f
                val centerMoss = centerRidge * smoothstep(0.40f, 0.72f, centerClumpN) * 0.78f
                val vergeMoss = outerVerge * (0.68f + 0.32f * smoothstep(0.28f, 0.75f, nMid + 0.5f))
                val grassTint = kotlin.math.max(centerMoss, vergeMoss).coerceIn(0f, 0.92f)
                val grR = 72f + soilVar * 22f + nFine * 18f
                val grG = 114f + soilVar * 28f + nFine * 22f
                val grB = 38f + soilVar * 14f + nFine * 10f
                r = r * (1f - grassTint) + grR * grassTint
                g = g * (1f - grassTint) + grG * grassTint
                b = b * (1f - grassTint) + grB * grassTint

                val idx = y * s + x
                px[idx] = (0xFF shl 24) or
                    (r.toInt().coerceIn(28, 232) shl 16) or
                    (g.toInt().coerceIn(24, 220) shl 8) or
                    b.toInt().coerceIn(18, 204)

                // Physical heightfield: gently recessed smooth wheel tracks + raised bevelled gravel + grass mounds
                val hVal = 0.48f - trackMask * 0.14f + centerRidge * 0.08f +
                    (stoneRelief - 0.45f) * 0.24f * gravelDensity +
                    soilVar * 0.08f + grassTint * 0.10f
                heightField[idx] = hVal.coerceIn(0.04f, 0.96f)
                extraTiltX[idx] = vCoarse[2] * 0.18f * gravelDensity * (1f - grassTint)
                extraTiltY[idx] = vCoarse[3] * 0.18f * gravelDensity * (1f - grassTint)
            }
        }
        diff.setPixels(px, 0, s, 0, 0, s, s)

        // Paint lush, organic multi-blade green grass clumps along the center gravel median & outer verges!
        val c = Canvas(diff)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = FastRng(212146)

        // 1. Center median patchy grass clumps (signature feature of the user's photo!)
        for (i in 0 until 78) {
            val fx = rng.nextFloat()
            // Cluster grass into natural lush patches with exposed gravel gaps between them
            val patchBias = roadTileNoise(fx + 0.21f, 0.5f, 5, 8)
            if (patchBias < 0.34f && rng.nextFloat() < 0.72f) continue
            val cx = fx * s
            val cy = s * (0.455f + rng.nextFloat() * 0.09f)
            val rad = (11f + rng.nextFloat() * 20f) * (0.65f + patchBias * 0.65f)
            paintBotanicalGrassClump(c, p, heightField, s, cx, cy, rad, rng)
        }
        // Small stray green clover & grass sprouts scattered along the center gravel ridge
        for (i in 0 until 95) {
            val cx = rng.nextFloat() * s
            val cy = s * (0.42f + rng.nextFloat() * 0.16f)
            val rad = 4.5f + rng.nextFloat() * 7.5f
            paintBotanicalGrassClump(c, p, heightField, s, cx, cy, rad, rng)
        }
        // 2. Lush overhanging meadow grass tufts along both outer gravel verges
        for (i in 0 until 135) {
            val cx = rng.nextFloat() * s
            val isTop = rng.nextFloat() < 0.5f
            val cy = if (isTop) s * (0.02f + rng.nextFloat() * 0.125f) else s * (0.855f + rng.nextFloat() * 0.125f)
            val rad = 12f + rng.nextFloat() * 22f
            paintBotanicalGrassClump(c, p, heightField, s, cx, cy, rad, rng)
        }
        // Sparse small weeds creeping onto outer gravel shoulder edges
        for (i in 0 until 54) {
            val cx = rng.nextFloat() * s
            val isTop = rng.nextFloat() < 0.5f
            val cy = if (isTop) s * (0.14f + rng.nextFloat() * 0.055f) else s * (0.805f + rng.nextFloat() * 0.055f)
            val rad = 4.5f + rng.nextFloat() * 6.5f
            paintBotanicalGrassClump(c, p, heightField, s, cx, cy, rad, rng)
        }

        // Derive crisp, shimmer-free 1024x1024 clamped-Y Sobel normal + roughness map
        val brOut = IntArray(s * s)
        val scale = 2.6f * 0.30f
        for (y in 0 until s) {
            val ym = (y - 1).coerceAtLeast(0)
            val yp = (y + 1).coerceAtMost(s - 1)
            val row = y * s; val rowM = ym * s; val rowP = yp * s
            for (x in 0 until s) {
                val xm = (x - 1 + s) % s
                val xp = (x + 1) % s
                val dx = (
                    (heightField[rowM + xp] + 2f * heightField[row + xp] + heightField[rowP + xp]) -
                    (heightField[rowM + xm] + 2f * heightField[row + xm] + heightField[rowP + xm])
                ) * scale + extraTiltX[row + x]
                val dy = (
                    (heightField[rowP + xm] + 2f * heightField[rowP + x] + heightField[rowP + xp]) -
                    (heightField[rowM + xm] + 2f * heightField[rowM + x] + heightField[rowM + xp])
                ) * scale + extraTiltY[row + x]
                val nx = ((dx * 0.5f + 0.5f).coerceIn(0f, 1f) * 255f).toInt()
                val ny = ((dy * 0.5f + 0.5f).coerceIn(0f, 1f) * 255f).toInt()
                val rgh = ((0.84f + (0.58f - heightField[row + x]) * 0.20f).coerceIn(0.72f, 0.97f) * 255f).toInt()
                brOut[row + x] = (0xFF shl 24) or (nx shl 16) or (ny shl 8) or rgh
            }
        }
        val br = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        br.setPixels(brOut, 0, s, 0, 0, s, s)
        return diff to br
    }

    /**
     * Seamless 512x512 Crushed-Gravel & Sun-Bleached Packed-Earth Intersection Apron PBR Texture
     * matching `createPhotoDirtRoadBitmaps()` 1:1 so all central village '+' and 'T' junctions
     * merge smoothly without grass lines cutting across traffic!
     */
    fun createPhotoDirtJunctionBitmaps(): Pair<Bitmap, Bitmap> {
        val s = 512
        val diff = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val px = IntArray(s * s)
        val heightField = FloatArray(s * s)
        val vCoarse = FloatArray(4)
        val vFine = FloatArray(4)

        for (y in 0 until s) {
            val fy = (y + 0.5f) / s
            for (x in 0 until s) {
                val fx = (x + 0.5f) / s
                val nLo = roadTileNoise(fx, fy, 4, 4) - 0.5f
                val nMid = roadTileNoise(fx, fy, 12, 12) - 0.5f
                val nFine = roadTileNoise(fx, fy, 28, 28) - 0.5f
                val soilVar = nLo * 0.52f + nMid * 0.30f + nFine * 0.18f

                evalTileVoronoi(fx, fy, 40, 40, seed = 43, out4 = vCoarse)
                evalTileVoronoi(fx + 0.11f, fy + 0.05f, 76, 76, seed = 67, out4 = vFine)

                val cBevel = smoothstep(0.02f, 0.22f, vCoarse[0])
                val fBevel = smoothstep(0.02f, 0.24f, vFine[0])
                val stoneRelief = cBevel * 0.65f + fBevel * 0.35f
                val gravelDensity = (0.36f + 0.28f * (nMid + 0.5f)).coerceIn(0.24f, 0.68f)
                val creviceAO = 1f - (1f - smoothstep(0.0f, 0.16f, vCoarse[0])) * 0.32f * gravelDensity -
                    (1f - smoothstep(0.0f, 0.14f, vFine[0])) * 0.16f * gravelDensity

                val mineralMix = vCoarse[1] * 0.72f + vFine[1] * 0.28f
                val stR: Float; val stG: Float; val stB: Float
                when {
                    mineralMix < 0.22f -> { stR = 148f; stG = 110f; stB = 50f }
                    mineralMix < 0.46f -> { stR = 126f; stG = 88f;  stB = 36f }
                    mineralMix < 0.68f -> { stR = 104f; stG = 72f;  stB = 28f }
                    mineralMix < 0.86f -> { stR = 86f;  stG = 60f;  stB = 24f }
                    else -> { stR = 70f; stG = 48f; stB = 20f }
                }
                val facetLit = (0.92f + 0.20f * (cBevel - 0.5f)).coerceIn(0.80f, 1.14f)

                val baseR = 126f + soilVar * 18f
                val baseG = 89f + soilVar * 14f
                val baseB = 38f + soilVar * 8f
                val gBlend = (gravelDensity * (0.45f + 0.55f * stoneRelief)).coerceIn(0f, 0.78f)
                val r = (baseR * (1f - gBlend) + stR * facetLit * gBlend) * creviceAO
                val g = (baseG * (1f - gBlend) + stG * facetLit * gBlend) * creviceAO
                val b = (baseB * (1f - gBlend) + stB * facetLit * gBlend) * creviceAO

                val idx = y * s + x
                px[idx] = (0xFF shl 24) or
                    (r.toInt().coerceIn(32, 230) shl 16) or
                    (g.toInt().coerceIn(28, 218) shl 8) or
                    b.toInt().coerceIn(22, 202)
                heightField[idx] = (0.50f + (stoneRelief - 0.45f) * 0.20f * gravelDensity + soilVar * 0.08f).coerceIn(0.06f, 0.94f)
            }
        }
        diff.setPixels(px, 0, s, 0, 0, s, s)

        val brOut = IntArray(s * s)
        val scale = 2.4f * 0.30f
        for (y in 0 until s) {
            val ym = (y - 1 + s) % s; val yp = (y + 1) % s
            val row = y * s; val rowM = ym * s; val rowP = yp * s
            for (x in 0 until s) {
                val xm = (x - 1 + s) % s; val xp = (x + 1) % s
                val dx = (
                    (heightField[rowM + xp] + 2f * heightField[row + xp] + heightField[rowP + xp]) -
                    (heightField[rowM + xm] + 2f * heightField[row + xm] + heightField[rowP + xm])
                ) * scale
                val dy = (
                    (heightField[rowP + xm] + 2f * heightField[rowP + x] + heightField[rowP + xp]) -
                    (heightField[rowM + xm] + 2f * heightField[rowM + x] + heightField[rowM + xp])
                ) * scale
                val nx = ((dx * 0.5f + 0.5f).coerceIn(0f, 1f) * 255f).toInt()
                val ny = ((dy * 0.5f + 0.5f).coerceIn(0f, 1f) * 255f).toInt()
                val rgh = ((0.86f + (0.55f - heightField[row + x]) * 0.16f).coerceIn(0.75f, 0.97f) * 255f).toInt()
                brOut[row + x] = (0xFF shl 24) or (nx shl 16) or (ny shl 8) or rgh
            }
        }
        val br = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        br.setPixels(brOut, 0, s, 0, 0, s, s)
        return diff to br
    }

    /**
     * Smooth-Union SDF Photo-Matched Dirt Road Underlay for the Central Village 2048x2048 Ground Map.
     * Calibrated 1:1 with `createPhotoDirtRoadBitmaps()` (bright sun-bleached rosy-taupe twin tracks,
     * cooler crushed-gravel shoulders & subtle lush green median strip) so far orbital views and
     * close-up 1024x1024 road meshes match seamlessly with zero pop or color shift!
     */
    internal fun paintVillageDirtRoads2048(
        target: Canvas,
        w: Int,
        h: Int,
        roads: List<RoadSeg>,
        marketPlaza: RectZone
    ) {
        val count = roads.size
        if (count == 0) return

        val rx1 = FloatArray(count); val rz1 = FloatArray(count)
        val rx2 = FloatArray(count); val rz2 = FloatArray(count)
        val rHalfW = FloatArray(count); val rIsVert = BooleanArray(count)
        var minWX = Float.POSITIVE_INFINITY; var maxWX = Float.NEGATIVE_INFINITY
        var minWZ = Float.POSITIVE_INFINITY; var maxWZ = Float.NEGATIVE_INFINITY
        for (i in 0 until count) {
            val rd = roads[i]
            val xA = min(rd.x1, rd.x2); val xB = kotlin.math.max(rd.x1, rd.x2)
            val zA = min(rd.z1, rd.z2); val zB = kotlin.math.max(rd.z1, rd.z2)
            rx1[i] = xA; rx2[i] = xB; rz1[i] = zA; rz2[i] = zB
            rHalfW[i] = rd.w * 0.5f
            rIsVert[i] = (xB - xA) < (zB - zA)
            val pad = rd.w * 0.80f
            if (xA - pad < minWX) minWX = xA - pad
            if (xB + pad > maxWX) maxWX = xB + pad
            if (zA - pad < minWZ) minWZ = zA - pad
            if (zB + pad > maxWZ) maxWZ = zB + pad
        }

        val worldW = AnnoLayout.WORLD_W
        val worldD = AnnoLayout.WORLD_D
        val halfWorldW = worldW * 0.5f
        val halfWorldD = worldD * 0.5f

        val pxMin = (((minWX + halfWorldW) / worldW) * w).toInt().coerceIn(0, w - 1)
        val pxMax = (((maxWX + halfWorldW) / worldW) * w).toInt().coerceIn(0, w - 1)
        val pyMin = (((minWZ + halfWorldD) / worldD) * h).toInt().coerceIn(0, h - 1)
        val pyMax = (((maxWZ + halfWorldD) / worldD) * h).toInt().coerceIn(0, h - 1)
        val bw = pxMax - pxMin + 1
        val bh = pyMax - pyMin + 1
        if (bw <= 0 || bh <= 0) return

        val mMinX = marketPlaza.x - marketPlaza.w * 0.5f
        val mMaxX = marketPlaza.x + marketPlaza.w * 0.5f
        val mMinZ = marketPlaza.z - marketPlaza.d * 0.5f
        val mMaxZ = marketPlaza.z + marketPlaza.d * 0.5f

        val pixels = IntArray(bw * bh)
        val invW = worldW / w
        val invH = worldD / h

        for (py in 0 until bh) {
            val wz = (pyMin + py + 0.5f) * invH - halfWorldD
            val rowOff = py * bw
            for (px in 0 until bw) {
                val wx = (pxMin + px + 0.5f) * invW - halfWorldW

                var dUnion = 10f
                var dBest1 = 10f
                var dBest2 = 10f
                var bestCoordAlong = 0f
                var bestSignedCross = 0f

                for (i in 0 until count) {
                    val cx = wx.coerceIn(rx1[i], rx2[i])
                    val cz = wz.coerceIn(rz1[i], rz2[i])
                    val dx = wx - cx
                    val dz = wz - cz
                    val hw = rHalfW[i]
                    val maxReach = hw * 1.42f
                    if (abs(dx) > maxReach || abs(dz) > maxReach) continue
                    val dist = kotlin.math.sqrt(dx * dx + dz * dz)
                    val nd = dist / hw
                    if (nd < dBest1) {
                        dBest2 = dBest1
                        dBest1 = nd
                        if (rIsVert[i]) {
                            bestCoordAlong = wz
                            bestSignedCross = dx / hw
                        } else {
                            bestCoordAlong = wx
                            bestSignedCross = dz / hw
                        }
                    } else if (nd < dBest2) {
                        dBest2 = nd
                    }
                    dUnion = smin(dUnion, nd, 0.34f)
                }

                if (dUnion > 1.24f) continue

                val dxM = kotlin.math.max(kotlin.math.max(mMinX - wx, 0f), wx - mMaxX)
                val dzM = kotlin.math.max(kotlin.math.max(mMinZ - wz, 0f), wz - mMaxZ)
                val distMarket = kotlin.math.sqrt(dxM * dxM + dzM * dzM)
                val marketMask = smoothstep(0.02f, 0.36f, distMarket)
                if (marketMask <= 0.004f) continue

                val nLo = roadValueNoise(wx * 0.42f + 13.7f, wz * 0.42f - 7.3f) - 0.5f
                val nMid = roadValueNoise(wx * 1.4f - 4.1f, wz * 1.4f + 19.2f) - 0.5f
                val soilVar = nLo * 0.60f + nMid * 0.40f

                val dEdge = dUnion + nLo * 0.10f + nMid * 0.05f
                val alpha = (1f - smoothstep(0.76f, 1.14f, dEdge)) * marketMask
                if (alpha <= 0.004f) continue

                val junctionMask = smoothstep(0.62f, 1.24f, dBest2)
                val dTrack = min(abs(bestSignedCross - 0.38f), abs(bestSignedCross + 0.38f))
                val trackMask = (1f - smoothstep(0.10f, 0.28f, dTrack)) * junctionMask
                val centerStrip = (1f - smoothstep(0.06f, 0.26f, abs(bestSignedCross))) * junctionMask
                val shoulder = smoothstep(0.62f, 1.08f, dEdge)

                // Rich muddy yellow-brown ("똥색") dirt tracks + darker earthy shoulders + green center grass median
                var r = 112f + soilVar * 18f + trackMask * 20f - shoulder * 16f
                var g = 79f + soilVar * 14f + trackMask * 15f - shoulder * 13f
                var b = 33f + soilVar * 8f + trackMask * 7f - shoulder * 8f

                val clumpN = roadValueNoise(wx * 0.85f + 7.1f, wz * 0.85f - 3.4f)
                val grassAmt = kotlin.math.max(
                    centerStrip * smoothstep(0.32f, 0.68f, clumpN) * 0.65f,
                    shoulder * 0.52f
                ).coerceIn(0f, 0.82f)
                r = r * (1f - grassAmt) + 74f * grassAmt
                g = g * (1f - grassAmt) + 116f * grassAmt
                b = b * (1f - grassAmt) + 38f * grassAmt

                pixels[rowOff + px] = Color.argb(
                    (alpha * 255f).toInt().coerceIn(0, 255),
                    r.toInt().coerceIn(32, 224),
                    g.toInt().coerceIn(28, 212),
                    b.toInt().coerceIn(22, 198)
                )
            }
        }

        val roadBmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
        roadBmp.setPixels(pixels, 0, bw, 0, 0, bw, bh)
        target.drawBitmap(roadBmp, pxMin.toFloat(), pyMin.toFloat(), null)
        roadBmp.recycle()
    }

    // Smooth 3x3 Sobel normal/bump (R,G) + micro-roughness (B) — in-place pooled buffer reuse & bitmask wrap
    private fun deriveSobelBumpRough(
        src: Bitmap,
        baseRough: Float,
        bumpScale: Float,
        scratch: PbrScratch512? = null
    ): Bitmap {
        val w = src.width
        val h = src.height
        val count = w * h
        val useScratch = scratch != null && count == 512 * 512
        val px = if (useScratch) scratch!!.px else IntArray(count)
        val lum = if (useScratch) scratch!!.lum else ByteArray(count)
        src.getPixels(px, 0, w, 0, 0, w, h)
        for (i in 0 until count) {
            val c = px[i]
            val r = (c ushr 16) and 255
            val g = (c ushr 8) and 255
            val b = c and 255
            lum[i] = ((r * 77 + g * 150 + b * 29) ushr 8).toByte()
        }
        return deriveSobelFromLum(w, h, lum, px, baseRough, bumpScale)
    }

    private fun deriveSobelFromLum(
        w: Int,
        h: Int,
        lum: ByteArray,
        px: IntArray,
        baseRough: Float,
        bumpScale: Float
    ): Bitmap {
        val rghLut = IntArray(256) { v ->
            ((baseRough + (1f - v * (1f / 255f)) * 0.20f).coerceIn(0.22f, 0.98f) * 255f).toInt()
        }
        val halfScale = bumpScale * 0.14f
        val pot = (w and (w - 1)) == 0 && (h and (h - 1)) == 0
        val wMask = w - 1
        val hMask = h - 1
        for (y in 0 until h) {
            val ym = if (pot) (y - 1) and hMask else (y - 1 + h) % h
            val yp = if (pot) (y + 1) and hMask else (y + 1) % h
            val row = y * w
            val rowM = ym * w
            val rowP = yp * w
            for (x in 0 until w) {
                val xm = if (pot) (x - 1) and wMask else (x - 1 + w) % w
                val xp = if (pot) (x + 1) and wMask else (x + 1) % w
                val tl = lum[rowM + xm].toInt() and 255
                val t = lum[rowM + x].toInt() and 255
                val tr = lum[rowM + xp].toInt() and 255
                val l = lum[row + xm].toInt() and 255
                val c = lum[row + x].toInt() and 255
                val r = lum[row + xp].toInt() and 255
                val bl = lum[rowP + xm].toInt() and 255
                val b = lum[rowP + x].toInt() and 255
                val br = lum[rowP + xp].toInt() and 255
                val dx = (tr + (r shl 1) + br) - (tl + (l shl 1) + bl)
                val dy = (bl + (b shl 1) + br) - (tl + (t shl 1) + tr)
                val nx = (127.5f + dx * halfScale).toInt().coerceIn(0, 255)
                val ny = (127.5f + dy * halfScale).toInt().coerceIn(0, 255)
                px[row + x] = (0xFF shl 24) or (nx shl 16) or (ny shl 8) or rghLut[c]
            }
        }
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        bmp.setPixels(px, 0, w, 0, 0, w, h)
        return bmp
    }

    // =========================================================================
    // ANNO 1800 OLD WORLD IMPERIAL PALACE 512x512 ULTRA-PRECISION PBR TEXTURES
    // Calibrated 1:1 to the locked Anno 1800 village palette (STONE_LIGHT, WALL_CREAM, ROOF_SLATE, ROOF_COPPER)
    // =========================================================================

    /** Weathered Northern European dressed ashlar limestone matching the locked Anno 1800 village stonework. */
    private fun drawPalaceLimestoneTile512(): Bitmap {
        val sz = 512
        val bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        canvas.drawColor(Color.rgb(176, 168, 152))

        val rng = FastRng(18043)
        val rows = 8
        val cols = 4
        val rowH = sz.toFloat() / rows
        val colW = sz.toFloat() / cols

        for (r in 0 until rows) {
            val y0 = r * rowH
            val xShift = if (r % 2 == 1) colW * 0.5f else 0f
            for (c in -1..cols) {
                val x0 = c * colW + xShift
                val tone = (rng.nextFloat() - 0.5f) * 26f
                val warm = (rng.nextFloat() - 0.5f) * 10f
                val cr = (182 + tone + warm * 0.4f).toInt().coerceIn(142, 212)
                val cg = (174 + tone).toInt().coerceIn(136, 204)
                val cb = (158 + tone - warm * 0.4f).toInt().coerceIn(122, 188)

                paint.style = Paint.Style.FILL
                paint.color = Color.rgb(cr, cg, cb)
                canvas.drawRect(x0 + 2f, y0 + 2f, x0 + colW - 2f, y0 + rowH - 2f, paint)

                // Aged limestone mineral mottling & subtle Northern European rain patina
                for (m in 0 until 6) {
                    val mx = x0 + 8f + rng.nextFloat() * (colW - 16f)
                    val my = y0 + 8f + rng.nextFloat() * (rowH - 16f)
                    val rad = 5f + rng.nextFloat() * 14f
                    paint.color = if (m % 2 == 0) Color.argb(26, 118, 112, 98) else Color.argb(28, 224, 218, 204)
                    canvas.drawCircle(mx, my, rad, paint)
                }

                // Subtle chisel-dressed top/left bevel highlight
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 1.8f
                paint.color = Color.argb(72, 232, 226, 212)
                canvas.drawLine(x0 + 2.5f, y0 + 2.5f, x0 + colW - 2.5f, y0 + 2.5f, paint)
                canvas.drawLine(x0 + 2.5f, y0 + 2.5f, x0 + 2.5f, y0 + rowH - 2.5f, paint)

                // Crisp weathered mortar joints matching AnnoVillageTextures STONE_LIGHT
                paint.strokeWidth = 2.4f
                paint.color = Color.rgb(104, 98, 88)
                canvas.drawLine(x0, y0 + rowH - 1f, x0 + colW, y0 + rowH - 1f, paint)
                canvas.drawLine(x0 + colW - 1f, y0, x0 + colW - 1f, y0 + rowH, paint)
            }
        }
        return bmp
    }

    /**
     * Authentic Anno 1800 Old World Imperial Palace Facade:
     * - Matches locked village WALL_CREAM weathered lime-stucco & dressed ashlar corner quoins/plinth
     * - Molded stone cornice, mid-story stringcourse & vertical fluted pilasters
     * - Tall 19th-century arched & pedimented Victorian multi-pane sash windows (matching village glass
     *   & cream muntin bars, elevated with stone keystones, dark iron Juliet balconies & subtle chandelier warmth)
     */
    private fun drawPalaceFacadeTile512(): Bitmap {
        val sz = 512
        val bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = FastRng(18077)

        // Exact warm weathered cream plaster base matching AnnoVillageTextures WALL_CREAM rgb(186, 176, 158)
        canvas.drawColor(Color.rgb(190, 180, 162))

        // Aged lime-stucco mottling & soft rain patina (identical painterly feel to locked village walls)
        for (i in 0 until 480) {
            val d = ((rng.nextFloat() - 0.5f) * 26f).toInt()
            paint.color = Color.argb(42, (190 + d).coerceIn(0, 255), (180 + d).coerceIn(0, 255), (162 + d).coerceIn(0, 255))
            canvas.drawCircle(rng.nextFloat() * sz, rng.nextFloat() * sz, 5f + rng.nextFloat() * 22f, paint)
        }

        // 1. DRESSED ASHLAR STONE FOUNDATION DADO (bottom 19%, matching village plinths)
        paint.style = Paint.Style.FILL
        paint.color = Color.rgb(102, 96, 86)
        canvas.drawRect(0f, 416f, sz.toFloat(), 512f, paint)
        for (row in 0 until 4) {
            val y = 418f + row * 23.5f
            val off = (row % 2) * 34f
            for (col in -1 until 9) {
                val x = col * 68f + off
                val v = 132 + rng.nextInt(26)
                paint.color = Color.rgb(v, (v * 0.96f).toInt(), (v * 0.89f).toInt())
                canvas.drawRect(x + 2f, y + 2f, x + 66f, y + 21.5f, paint)
                paint.color = Color.argb(38, 236, 230, 218)
                canvas.drawRect(x + 2f, y + 2f, x + 66f, y + 4.5f, paint)
            }
        }
        // Dressed stone plinth cap & drop shadow
        paint.color = Color.rgb(164, 156, 142)
        canvas.drawRect(0f, 408f, sz.toFloat(), 418f, paint)
        paint.color = Color.argb(80, 24, 20, 16)
        canvas.drawRect(0f, 418f, sz.toFloat(), 425f, paint)

        // 2. TOP DRESSED-STONE CORNICE WITH DENTIL BLOCKS & MID-STORY STRINGCOURSE
        paint.color = Color.rgb(156, 148, 134)
        canvas.drawRect(0f, 0f, sz.toFloat(), 24f, paint)
        paint.color = Color.rgb(206, 198, 182)
        canvas.drawRect(0f, 2f, sz.toFloat(), 10f, paint)
        // Carved stone dentil molding blocks under upper cornice
        for (dx in 6 until sz step 22) {
            paint.color = Color.rgb(198, 190, 174)
            canvas.drawRect(dx.toFloat(), 24f, dx + 12f, 36f, paint)
            paint.color = Color.argb(72, 28, 24, 18)
            canvas.drawRect(dx.toFloat(), 36f, dx + 12f, 42f, paint)
        }
        paint.color = Color.argb(66, 22, 18, 14)
        canvas.drawRect(0f, 24f, sz.toFloat(), 32f, paint)

        // Mid-story stone stringcourse belt (separating piano nobile & upper floor)
        paint.color = Color.rgb(164, 156, 140)
        canvas.drawRect(0f, 212f, sz.toFloat(), 226f, paint)
        paint.color = Color.rgb(206, 198, 182)
        canvas.drawRect(0f, 212f, sz.toFloat(), 216f, paint)
        paint.color = Color.argb(72, 24, 20, 16)
        canvas.drawRect(0f, 226f, sz.toFloat(), 234f, paint)

        // 3. CLASSICAL DRESSED STONE PILASTERS / ALTERNATING CORNER QUOINS
        val pilXs = floatArrayOf(0f, 170f, 342f, 512f)
        for (px in pilXs) {
            val isEdge = (px < 10f || px > 500f)
            val pw = if (isEdge) 22f else 15f
            paint.color = Color.rgb(168, 160, 145)
            canvas.drawRect(px - pw, 36f, px + pw, 408f, paint)
            paint.color = Color.rgb(202, 194, 178)
            canvas.drawRect(px - pw * 0.6f, 42f, px + pw * 0.6f, 404f, paint)
            // Subtle stone quoin bevels
            paint.color = Color.argb(60, 86, 80, 70)
            for (qy in 54 until 404 step 34) {
                canvas.drawRect(px - pw, qy.toFloat(), px + pw, qy + 2f, paint)
            }
        }

        // 4. 19TH-CENTURY ANNO 1800 GRAND PALACE SASH WINDOWS (3 bays x 2 stories)
        // Top row: stately rectangular pedimented sash windows; Bottom piano-nobile row: tall arched French windows
        val bayXs = floatArrayOf(85f, 256f, 427f)
        for (bx in bayXs) {
            // --- Upper-story pedimented sash window ---
            val uW = 68f; val uH = 104f
            val uX = bx - uW * 0.5f; val uY = 74f
            // Dressed stone triangular pediment cap & projecting sill
            val pedPath = Path().apply {
                moveTo(uX - 14f, uY - 8f)
                lineTo(bx, uY - 26f)
                lineTo(uX + uW + 14f, uY - 8f)
                close()
            }
            paint.color = Color.rgb(172, 164, 148)
            canvas.drawPath(pedPath, paint)
            paint.color = Color.rgb(212, 204, 188)
            canvas.drawRect(uX - 12f, uY - 10f, uX + uW + 12f, uY - 3f, paint)
            canvas.drawRect(uX - 10f, uY + uH + 2f, uX + uW + 10f, uY + uH + 12f, paint)
            paint.color = Color.argb(85, 22, 18, 14)
            canvas.drawRect(uX - 8f, uY + uH + 12f, uX + uW + 8f, uY + uH + 19f, paint)

            // Recessed dark oak casing + cream sash outer frame (exact village match!)
            paint.color = Color.rgb(52, 42, 34)
            canvas.drawRect(uX - 3f, uY - 3f, uX + uW + 3f, uY + uH + 3f, paint)
            paint.color = Color.rgb(220, 214, 200)
            canvas.drawRect(uX, uY, uX + uW, uY + uH, paint)

            // Reflective Victorian cool-slate glass + gentle warm chandelier glow at base
            paint.shader = LinearGradient(
                uX, uY + 5f, uX, uY + uH - 5f,
                intArrayOf(Color.rgb(52, 66, 78), Color.rgb(26, 32, 38), Color.rgb(74, 58, 36)),
                floatArrayOf(0f, 0.64f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(uX + 5f, uY + 5f, uX + uW - 5f, uY + uH - 5f, paint)
            paint.shader = null
            // Glass sky reflection gleam
            paint.color = Color.argb(42, 202, 218, 228)
            canvas.drawRect(uX + 7f, uY + 7f, uX + 26f, uY + 36f, paint)
            // 6-pane cream sash muntin bars
            paint.color = Color.rgb(216, 210, 196)
            canvas.drawRect(bx - 2.2f, uY + 3f, bx + 2.2f, uY + uH - 3f, paint)
            canvas.drawRect(uX + 3f, uY + uH * 0.34f - 2f, uX + uW - 3f, uY + uH * 0.34f + 2f, paint)
            canvas.drawRect(uX + 3f, uY + uH * 0.67f - 2f, uX + uW - 3f, uY + uH * 0.67f + 2f, paint)

            // --- Piano-nobile arched state window with keystone & wrought-iron Juliet balcony ---
            val lW = 72f; val lHalf = lW * 0.5f
            val archCy = 286f; val lBot = 386f
            // Dressed stone semicircular arch frame & keystone
            paint.color = Color.rgb(174, 166, 150)
            canvas.drawCircle(bx, archCy, lHalf + 9f, paint)
            canvas.drawRect(bx - lHalf - 9f, archCy, bx + lHalf + 9f, lBot + 10f, paint)
            paint.color = Color.rgb(212, 204, 188)
            canvas.drawRect(bx - 7f, archCy - lHalf - 13f, bx + 7f, archCy - lHalf + 2f, paint)

            // Dark oak outer reveal + cream arched sash
            paint.color = Color.rgb(50, 40, 32)
            canvas.drawCircle(bx, archCy, lHalf + 3f, paint)
            canvas.drawRect(bx - lHalf - 3f, archCy, bx + lHalf + 3f, lBot + 3f, paint)
            paint.color = Color.rgb(220, 214, 200)
            canvas.drawCircle(bx, archCy, lHalf, paint)
            canvas.drawRect(bx - lHalf, archCy, bx + lHalf, lBot, paint)

            // Reflective glass with warm golden ballroom chandelier hint
            paint.shader = LinearGradient(
                bx, archCy - lHalf, bx, lBot,
                intArrayOf(Color.rgb(50, 64, 76), Color.rgb(30, 36, 42), Color.rgb(112, 84, 44)),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(bx, archCy, lHalf - 4.5f, paint)
            canvas.drawRect(bx - lHalf + 4.5f, archCy, bx + lHalf - 4.5f, lBot - 4.5f, paint)
            paint.shader = null

            // Arched fanlight & French-window muntins
            paint.color = Color.rgb(216, 210, 196)
            canvas.drawRect(bx - 2.2f, archCy - lHalf + 4f, bx + 2.2f, lBot - 3f, paint)
            canvas.drawRect(bx - lHalf + 3f, archCy - 2f, bx + lHalf - 3f, archCy + 2f, paint)
            canvas.drawRect(bx - lHalf + 3f, archCy + 34f, bx + lHalf - 3f, archCy + 38f, paint)
            canvas.drawRect(bx - lHalf + 3f, archCy + 68f, bx + lHalf - 3f, archCy + 72f, paint)

            // Dark wrought-iron Juliet balcony balustrade with antique brass rail across lower sill
            paint.color = Color.rgb(42, 44, 48)
            canvas.drawRect(bx - lHalf - 6f, lBot - 24f, bx + lHalf + 6f, lBot - 20f, paint)
            for (rx in -3..3) {
                val barX = bx + rx * 11f
                canvas.drawRect(barX - 1.8f, lBot - 22f, barX + 1.8f, lBot + 2f, paint)
            }
            paint.color = Color.rgb(196, 162, 78)
            canvas.drawRect(bx - lHalf - 6f, lBot - 26f, bx + lHalf + 6f, lBot - 23f, paint)
            // Dressed stone balcony sill
            paint.color = Color.rgb(186, 178, 162)
            canvas.drawRect(bx - lHalf - 12f, lBot + 1f, bx + lHalf + 12f, lBot + 11f, paint)
        }

        // Under-eave occlusion & bottom splash weathering (matches village walls!)
        paint.shader = LinearGradient(0f, 0f, 0f, 46f, Color.argb(64, 22, 18, 14), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, sz.toFloat(), 46f, paint)
        paint.shader = LinearGradient(0f, 362f, 0f, 412f, Color.TRANSPARENT, Color.argb(54, 48, 42, 34), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 362f, sz.toFloat(), 412f, paint)
        paint.shader = null
        return bmp
    }

    /** Tasteful Aged Antique Imperial Brass / Gilded Bronze for clock trims, dome ribs & royal finials. */
    private fun drawPalaceGoldTile512(): Bitmap {
        val sz = 512
        val bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        canvas.drawColor(Color.rgb(198, 162, 74))

        val grad = LinearGradient(
            0f, 0f, sz.toFloat(), sz.toFloat(),
            intArrayOf(
                Color.rgb(168, 134, 56),
                Color.rgb(222, 188, 96),
                Color.rgb(188, 152, 68),
                Color.rgb(228, 196, 106),
                Color.rgb(162, 128, 52)
            ),
            null,
            Shader.TileMode.CLAMP
        )
        paint.shader = grad
        canvas.drawRect(0f, 0f, sz.toFloat(), sz.toFloat(), paint)
        paint.shader = null

        // Subtle brushed antique bronze ribs & classical beading
        for (y in 0 until sz step 64) {
            paint.style = Paint.Style.FILL
            paint.color = Color.argb(60, 92, 68, 24)
            canvas.drawRect(0f, y.toFloat(), sz.toFloat(), y + 4f, paint)
            paint.color = Color.argb(72, 246, 226, 154)
            canvas.drawRect(0f, y + 4f, sz.toFloat(), y + 8f, paint)
            for (x in 24 until sz step 48) {
                paint.color = Color.argb(54, 108, 78, 28)
                canvas.drawCircle(x.toFloat(), y + 36f, 8f, paint)
                paint.color = Color.argb(74, 246, 228, 160)
                canvas.drawCircle(x.toFloat(), y + 36f, 5f, paint)
            }
        }
        return bmp
    }

    /**
     * Authentic Anno 1800 Weathered Dark Charcoal-Slate Scalloped Mansard Roof Shingles:
     * Calibrated 1:1 to locked village ROOF_SLATE rgb(68, 72, 78) with standing lead seams & diamond/scalloped tiles!
     */
    private fun drawPalaceMansardTile512(): Bitmap {
        val sz = 512
        val bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        canvas.drawColor(Color.rgb(52, 56, 62))

        val rng = FastRng(18459)
        val rows = 16
        val cols = 12
        val rowH = sz.toFloat() / rows
        val colW = sz.toFloat() / cols

        for (r in 0 until rows) {
            val y0 = r * rowH
            val xShift = if (r % 2 == 1) colW * 0.5f else 0f
            for (c in -1..cols) {
                val x0 = c * colW + xShift
                val v = (rng.nextFloat() - 0.5f) * 22f
                val blueShift = (rng.nextFloat() - 0.5f) * 8f
                val sr = (66 + v).toInt().coerceIn(42, 94)
                val sg = (71 + v).toInt().coerceIn(46, 98)
                val sb = (79 + v + blueShift).toInt().coerceIn(52, 108)

                paint.style = Paint.Style.FILL
                paint.color = Color.rgb(sr, sg, sb)
                val rect = RectF(x0 + 1.5f, y0 + 1f, x0 + colW - 1.5f, y0 + rowH + 4f)
                canvas.drawRoundRect(rect, 6f, 6f, paint)

                // Sun-grazed slate top bevel edge
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 1.4f
                paint.color = Color.argb(56, 138, 146, 158)
                canvas.drawLine(x0 + 3f, y0 + 2.5f, x0 + colW - 3f, y0 + 2.5f, paint)

                // Deep slate shingle overlap shadow
                paint.strokeWidth = 2.0f
                paint.color = Color.rgb(28, 31, 36)
                canvas.drawLine(x0 + 1f, y0 + rowH, x0 + colW - 1f, y0 + rowH, paint)
                canvas.drawLine(x0 + colW - 1f, y0, x0 + colW - 1f, y0 + rowH, paint)
            }
        }

        // Subtle vertical standing-seam zinc/lead ribs every 128px (classic European palace mansard craft)
        paint.style = Paint.Style.FILL
        for (sx in 0 until sz step 128) {
            paint.color = Color.argb(90, 26, 29, 34)
            canvas.drawRect(sx.toFloat(), 0f, sx + 5f, sz.toFloat(), paint)
            paint.color = Color.argb(66, 118, 126, 136)
            canvas.drawRect(sx + 5f, 0f, sx + 8f, sz.toFloat(), paint)
        }
        return bmp
    }

    /**
     * Seamless 512x512 Wet Pigpen Mud Ground Texture:
     * Rich damp chocolate-umber clay & churned mud clods, dark wet silt depressions,
     * pressed paired cloven pig hoof tracks, glossy moisture glints & trampled golden straw wisps!
     */
    private fun drawPigMudGroundTile512(): Bitmap {
        val sz = 512
        val bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = FastRng(88421)

        // Rich damp chocolate-umber pigpen mud base
        canvas.drawColor(Color.rgb(78, 56, 40))

        fun drawWrapped(drawOp: (Float, Float) -> Unit) {
            for (ox in -1..1) {
                for (oy in -1..1) {
                    drawOp(ox * sz.toFloat(), oy * sz.toFloat())
                }
            }
        }

        // 1. Broad churned wet-mud swells and dark silt hollows
        for (i in 0 until 88) {
            val cx = rng.nextFloat() * sz
            val cy = rng.nextFloat() * sz
            val rx = 24f + rng.nextFloat() * 54f
            val ry = 18f + rng.nextFloat() * 44f
            val ang = rng.nextFloat() * 180f
            val dark = rng.nextFloat() < 0.54f
            val col = if (dark) {
                Color.argb(72, 42 + rng.nextInt(14), 30 + rng.nextInt(10), 21 + rng.nextInt(8))
            } else {
                Color.argb(64, 102 + rng.nextInt(18), 75 + rng.nextInt(14), 52 + rng.nextInt(10))
            }
            paint.style = Paint.Style.FILL
            paint.color = col
            drawWrapped { ox, oy ->
                canvas.save()
                canvas.translate(cx + ox, cy + oy)
                canvas.rotate(ang)
                canvas.drawOval(RectF(-rx, -ry, rx, ry), paint)
                canvas.restore()
            }
        }

        // 2. Glossy damp moisture sheen patches (low roughness wet mud slicks)
        for (i in 0 until 34) {
            val cx = rng.nextFloat() * sz
            val cy = rng.nextFloat() * sz
            val rx = 16f + rng.nextFloat() * 34f
            val ry = 12f + rng.nextFloat() * 24f
            val ang = rng.nextFloat() * 180f
            drawWrapped { ox, oy ->
                canvas.save()
                canvas.translate(cx + ox, cy + oy)
                canvas.rotate(ang)
                paint.style = Paint.Style.FILL
                paint.color = Color.argb(88, 46, 34, 25)
                canvas.drawOval(RectF(-rx, -ry, rx, ry), paint)
                paint.color = Color.argb(38, 146, 132, 118)
                canvas.drawOval(RectF(-rx * 0.65f, -ry * 0.58f, rx * 0.35f, ry * 0.25f), paint)
                canvas.restore()
            }
        }

        // 3. Sculpted 3D-feeling mud clods & churned hoof-ridge mounds (drives crisp Sobel bump!)
        for (i in 0 until 210) {
            val cx = rng.nextFloat() * sz
            val cy = rng.nextFloat() * sz
            val rx = 4.5f + rng.nextFloat() * 11.5f
            val ry = 3.5f + rng.nextFloat() * 9.0f
            val ang = rng.nextFloat() * 180f
            val shade = rng.nextInt(26)
            drawWrapped { ox, oy ->
                canvas.save()
                canvas.translate(cx + ox, cy + oy)
                canvas.rotate(ang)
                paint.style = Paint.Style.FILL
                // Contact shadow beneath mud clod
                paint.color = Color.argb(86, 30, 21, 14)
                canvas.drawOval(RectF(-rx + 1.8f, -ry + 2.0f, rx + 2.0f, ry + 2.2f), paint)
                // Clod body
                paint.color = Color.argb(170, 82 + shade, 59 + (shade * 0.78f).toInt(), 41 + (shade * 0.6f).toInt())
                canvas.drawOval(RectF(-rx, -ry, rx, ry), paint)
                // Wet specular highlight on upper crest
                paint.color = Color.argb(66, 136 + shade / 2, 106 + shade / 2, 82 + shade / 3)
                canvas.drawOval(RectF(-rx * 0.62f, -ry * 0.65f, rx * 0.28f, ry * 0.10f), paint)
                canvas.restore()
            }
        }

        // 4. Authentic pressed paired cloven pig hoof tracks in soft mud
        for (i in 0 until 46) {
            val cx = rng.nextFloat() * sz
            val cy = rng.nextFloat() * sz
            val ang = rng.nextFloat() * 360f
            val s = 0.85f + rng.nextFloat() * 0.45f
            drawWrapped { ox, oy ->
                canvas.save()
                canvas.translate(cx + ox, cy + oy)
                canvas.rotate(ang)
                // Raised squished mud rim
                paint.style = Paint.Style.FILL
                paint.color = Color.argb(84, 108, 79, 55)
                canvas.drawOval(RectF(-9.5f * s, -10.5f * s, 9.5f * s, 10.5f * s), paint)
                // Left & right cloven toe impressions
                paint.color = Color.argb(156, 32, 22, 15)
                canvas.drawOval(RectF(-6.2f * s, -7.2f * s, -0.8f * s, 6.2f * s), paint)
                canvas.drawOval(RectF(0.8f * s, -7.2f * s, 6.2f * s, 6.2f * s), paint)
                // Tiny rear dewclaw dimples
                paint.color = Color.argb(110, 36, 25, 17)
                canvas.drawCircle(-4.2f * s, 7.8f * s, 1.8f * s, paint)
                canvas.drawCircle(4.2f * s, 7.8f * s, 1.8f * s, paint)
                canvas.restore()
            }
        }

        // 5. Scattered trampled golden farm straw wisps & tiny mud-coated pebbles
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        for (i in 0 until 135) {
            val cx = rng.nextFloat() * sz
            val cy = rng.nextFloat() * sz
            val len = 8f + rng.nextFloat() * 19f
            val ang = rng.nextFloat() * TWO_PI_F
            val dx = cos(ang) * len
            val dy = sin(ang) * len
            val bright = rng.nextFloat() < 0.45f
            paint.strokeWidth = 1.3f + rng.nextFloat() * 1.4f
            drawWrapped { ox, oy ->
                paint.color = Color.argb(82, 34, 24, 16)
                canvas.drawLine(cx + ox + 1f, cy + oy + 1.2f, cx + ox + dx + 1f, cy + oy + dy + 1.2f, paint)
                paint.color = if (bright) Color.argb(175, 184, 148, 72) else Color.argb(148, 146, 114, 54)
                canvas.drawLine(cx + ox, cy + oy, cx + ox + dx, cy + oy + dy, paint)
            }
        }
        paint.style = Paint.Style.FILL
        for (i in 0 until 75) {
            val cx = rng.nextFloat() * sz
            val cy = rng.nextFloat() * sz
            val r = 1.4f + rng.nextFloat() * 2.8f
            val g = 74 + rng.nextInt(38)
            paint.color = Color.argb(150, g + 8, g + 2, g - 8)
            drawWrapped { ox, oy -> canvas.drawCircle(cx + ox, cy + oy, r, paint) }
        }
        return bmp
    }

    /**
     * Seamless 512x512 Ultra-Detailed Pigskin & Fine Bristle PBR Texture:
     * Neutral warm ivory-peach dermal base so per-vertex Yorkshire pink, Saddleback charcoal,
     * Berkshire spots & mud splashes multiply naturally with realistic dermal pores, subtle
     * skin folds, warm vascular mottling & directional fine pale pig bristles!
     */
    private fun drawPigSkinTile512(): Bitmap {
        val sz = 512
        val bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = FastRng(77153)

        // Clean warm peach-ivory neutral skin base
        canvas.drawColor(Color.rgb(238, 227, 221))

        fun drawWrapped(drawOp: (Float, Float) -> Unit) {
            for (ox in -1..1) {
                for (oy in -1..1) {
                    drawOp(ox * sz.toFloat(), oy * sz.toFloat())
                }
            }
        }

        // 1. Soft organic vascular dermal mottling (warm rosy & creamy skin tone variation)
        for (i in 0 until 95) {
            val cx = rng.nextFloat() * sz
            val cy = rng.nextFloat() * sz
            val rx = 20f + rng.nextFloat() * 52f
            val ry = 16f + rng.nextFloat() * 42f
            val ang = rng.nextFloat() * 180f
            paint.style = Paint.Style.FILL
            paint.color = if (rng.nextFloat() < 0.55f) {
                Color.argb(24, 218, 178, 172)
            } else {
                Color.argb(26, 250, 242, 234)
            }
            drawWrapped { ox, oy ->
                canvas.save()
                canvas.translate(cx + ox, cy + oy)
                canvas.rotate(ang)
                canvas.drawOval(RectF(-rx, -ry, rx, ry), paint)
                canvas.restore()
            }
        }

        // 2. Subtle organic dermal crease lines (soft shoulder/flank skin texture)
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        for (i in 0 until 54) {
            val x0 = rng.nextFloat() * sz
            val y0 = rng.nextFloat() * sz
            val len = 26f + rng.nextFloat() * 68f
            val tilt = (rng.nextFloat() - 0.5f) * 0.45f
            val dx = sin(tilt) * len
            val dy = cos(tilt) * len
            paint.strokeWidth = 2.0f + rng.nextFloat() * 2.2f
            drawWrapped { ox, oy ->
                paint.color = Color.argb(18, 172, 140, 134)
                canvas.drawLine(x0 + ox, y0 + oy, x0 + ox + dx, y0 + oy + dy, paint)
                paint.color = Color.argb(16, 252, 246, 242)
                canvas.drawLine(x0 + ox + 1.5f, y0 + oy, x0 + ox + dx + 1.5f, y0 + oy + dy, paint)
            }
        }

        // 3. Micro dermal pores & follicle dimples
        paint.style = Paint.Style.FILL
        for (i in 0 until 620) {
            val cx = rng.nextFloat() * sz
            val cy = rng.nextFloat() * sz
            val r = 1.0f + rng.nextFloat() * 1.5f
            paint.color = Color.argb(26 + rng.nextInt(18), 184, 152, 144)
            drawWrapped { ox, oy -> canvas.drawCircle(cx + ox, cy + oy, r, paint) }
        }

        // 4. Fine directional pig bristles flowing smoothly along the body coat
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        for (i in 0 until 920) {
            val cx = rng.nextFloat() * sz
            val cy = rng.nextFloat() * sz
            val len = 5.5f + rng.nextFloat() * 9.5f
            val jitter = (rng.nextFloat() - 0.5f) * 0.28f
            val dx = cos(jitter) * len
            val dy = sin(jitter) * len
            paint.strokeWidth = 0.9f + rng.nextFloat() * 0.8f
            val pale = rng.nextFloat() < 0.62f
            paint.color = if (pale) {
                Color.argb(44, 254, 248, 242)
            } else {
                Color.argb(28, 174, 148, 138)
            }
            drawWrapped { ox, oy ->
                canvas.drawLine(cx + ox, cy + oy, cx + ox + dx, cy + oy + dy, paint)
            }
        }
        return bmp
    }

    /**
     * Seamless 512x512 Ultra-Detailed Short-Haired Bovine Hide & Hair-Grain PBR Texture:
     * Neutral warm alabaster coat base so Holstein jet-black/dairy-white patches, Brown Swiss
     * Alpine silver-fawn & dark dorsal stripes, and Hereford mahogany-red coats multiply with
     * crisp micro-directional hair streams, subtle leather-hide folds, and natural coat sheen!
     */
    private fun drawCowHideTile512(): Bitmap {
        val sz = 512
        val bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = FastRng(89431)

        // Neutral warm creamy-white hide base (preserves pure black & rich chestnut vertex tinting)
        canvas.drawColor(Color.rgb(242, 239, 234))

        fun drawWrapped(drawOp: (Float, Float) -> Unit) {
            for (ox in -1..1) {
                for (oy in -1..1) {
                    drawOp(ox * sz.toFloat(), oy * sz.toFloat())
                }
            }
        }

        // 1. Broad soft sub-coat muscular sheen & subtle organic tonal undulation
        paint.style = Paint.Style.FILL
        for (i in 0 until 88) {
            val cx = rng.nextFloat() * sz
            val cy = rng.nextFloat() * sz
            val rx = 24f + rng.nextFloat() * 58f
            val ry = 16f + rng.nextFloat() * 38f
            val ang = (rng.nextFloat() - 0.5f) * 32f
            paint.color = if (rng.nextFloat() < 0.52f) {
                Color.argb(18, 206, 198, 188)
            } else {
                Color.argb(22, 255, 253, 249)
            }
            drawWrapped { ox, oy ->
                canvas.save()
                canvas.translate(cx + ox, cy + oy)
                canvas.rotate(ang)
                canvas.drawOval(RectF(-rx, -ry, rx, ry), paint)
                canvas.restore()
            }
        }

        // 2. Subtle anatomical hide-fold & rib-fascia shading streaks
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        for (i in 0 until 64) {
            val x0 = rng.nextFloat() * sz
            val y0 = rng.nextFloat() * sz
            val len = 34f + rng.nextFloat() * 76f
            val ang = (rng.nextFloat() - 0.5f) * 0.24f
            val dx = sin(ang) * len
            val dy = cos(ang) * len
            paint.strokeWidth = 2.4f + rng.nextFloat() * 2.6f
            drawWrapped { ox, oy ->
                paint.color = Color.argb(15, 168, 160, 150)
                canvas.drawLine(x0 + ox, y0 + oy, x0 + ox + dx, y0 + oy + dy, paint)
                paint.color = Color.argb(14, 255, 254, 251)
                canvas.drawLine(x0 + ox + 1.8f, y0 + oy, x0 + ox + dx + 1.8f, y0 + oy + dy, paint)
            }
        }

        // 3. Dense sleek short bovine hair strands flowing smoothly along V (head -> tail coat flow)
        //    with gentle organic flow-field waves and subtle cowlick alignment!
        for (i in 0 until 2200) {
            val cx = rng.nextFloat() * sz
            val cy = rng.nextFloat() * sz
            val nx = (cx / sz) * TWO_PI_F
            val ny = (cy / sz) * TWO_PI_F
            // Smooth periodic flow-field direction so strands tile 100% seamlessly
            val flowAngle = 0.16f * sin(nx * 2f + ny) + 0.12f * cos(ny * 2f - nx) + (rng.nextFloat() - 0.5f) * 0.18f
            val len = 7.5f + rng.nextFloat() * 11.5f
            val dx = sin(flowAngle) * len
            val dy = cos(flowAngle) * len
            val rPick = rng.nextFloat()
            paint.strokeWidth = if (rPick < 0.35f) 1.35f else 0.95f + rng.nextFloat() * 0.65f
            paint.color = when {
                rPick < 0.36f -> Color.argb(34, 174, 166, 156) // Shadowed undercoat strand
                rPick < 0.78f -> Color.argb(46, 254, 252, 248) // Silky bright guard-hair sheen
                else -> Color.argb(26, 198, 190, 180)          // Mid-tone fine hair grain
            }
            drawWrapped { ox, oy ->
                canvas.drawLine(cx + ox, cy + oy, cx + ox + dx, cy + oy + dy, paint)
            }
        }

        // 4. Crisp fine high-frequency hair-tip sheen highlights for realistic Sobel micro-normal grain
        for (i in 0 until 720) {
            val cx = rng.nextFloat() * sz
            val cy = rng.nextFloat() * sz
            val len = 4.2f + rng.nextFloat() * 5.8f
            val jitter = (rng.nextFloat() - 0.5f) * 0.16f
            paint.strokeWidth = 0.8f
            paint.color = if (rng.nextFloat() < 0.58f) {
                Color.argb(54, 255, 254, 252)
            } else {
                Color.argb(30, 152, 144, 136)
            }
            drawWrapped { ox, oy ->
                canvas.drawLine(cx + ox, cy + oy, cx + ox + sin(jitter) * len, cy + oy + cos(jitter) * len, paint)
            }
        }

        return bmp
    }

    private fun decodeSeamlessDrawable512(resources: Resources?, resId: Int): Bitmap? {
        if (resources == null) return null
        return try {
            val bounds = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
                inScaled = false
            }
            BitmapFactory.decodeResource(resources, resId, bounds)
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= 512 && bounds.outHeight / (sample * 2) >= 512) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inScaled = false
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
                inMutable = true
            }
            val src = BitmapFactory.decodeResource(resources, resId, opts) ?: return null
            if (src.width == 512 && src.height == 512 && src.isMutable && src.config == Bitmap.Config.ARGB_8888) {
                return src
            }
            val out = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
            val c = Canvas(out)
            c.drawBitmap(src, null, Rect(0, 0, 512, 512), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            src.recycle()
            out
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * Fused 512x512 photo-backed PBR pair generator:
     * Precomputes 256-entry RGB tone-curve LUTs, color-grades pixels + extracts Sobel luminance in a single pass
     * using pooled scratch buffers (eliminating ~80 MB of startup GC churn and halving JNI getPixels copies).
     */
    private inline fun buildPhotoLutPbrPair512(
        resources: Resources?,
        resId: Int,
        rScale: Float, rBias: Float, rMin: Int, rMax: Int,
        gScale: Float, gBias: Float, gMin: Int, gMax: Int,
        bScale: Float, bBias: Float, bMin: Int, bMax: Int,
        baseRough: Float,
        bumpScale: Float,
        scratch: PbrScratch512,
        fallback: () -> Bitmap
    ): Pair<Bitmap, Bitmap> {
        decodeSeamlessDrawable512(resources, resId)?.let { bmp ->
            val rLut = IntArray(256) { (it * rScale + rBias).toInt().coerceIn(rMin, rMax) }
            val gLut = IntArray(256) { (it * gScale + gBias).toInt().coerceIn(gMin, gMax) }
            val bLut = IntArray(256) { (it * bScale + bBias).toInt().coerceIn(bMin, bMax) }
            val px = scratch.px
            val lum = scratch.lum
            bmp.getPixels(px, 0, 512, 0, 0, 512, 512)
            for (i in 0 until 512 * 512) {
                val col = px[i]
                val r = rLut[(col ushr 16) and 0xFF]
                val g = gLut[(col ushr 8) and 0xFF]
                val b = bLut[col and 0xFF]
                px[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                lum[i] = ((r * 77 + g * 150 + b * 29) ushr 8).toByte()
            }
            bmp.setPixels(px, 0, 512, 0, 0, 512, 512)
            return bmp to deriveSobelFromLum(512, 512, lum, px, baseRough, bumpScale)
        }
        val fb = fallback()
        return fb to deriveSobelBumpRough(fb, baseRough = baseRough, bumpScale = bumpScale, scratch = scratch)
    }

    private fun drawSolidFallback512(color: Int): Bitmap {
        val bmp = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
        Canvas(bmp).drawColor(color)
        return bmp
    }

    private fun drawMarketCobbleFallback512(): Bitmap {
        val bmp = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(168, 160, 146))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        for (row in 0 until 16) {
            for (col in 0 until 16) {
                val x = col * 32f + if (row % 2 == 1) 16f else 0f
                val y = row * 32f
                val shade = 178 + ((row * 37 + col * 53) % 44) - 22
                p.color = Color.rgb(shade, (shade * 0.96f).toInt(), (shade * 0.90f).toInt())
                c.drawRoundRect(RectF(x % 512f + 2f, y + 2f, (x % 512f) + 29f, y + 29f), 5f, 5f, p)
            }
        }
        return bmp
    }

    private fun drawMarketBrickFallback512(): Bitmap {
        val bmp = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(218, 206, 184))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        for (row in 0 until 20) {
            val y = row * 25.6f
            val off = if (row % 2 == 1) 32f else 0f
            for (col in 0 until 8) {
                val x = (col * 64f + off) % 512f
                val v = ((row * 29 + col * 41) % 30) - 15
                p.color = Color.rgb((186 + v).coerceIn(130, 224), (94 + v / 2).coerceIn(66, 132), (66 + v / 3).coerceIn(48, 100))
                c.drawRoundRect(RectF(x + 2.5f, y + 2.5f, x + 60.5f, y + 22.5f), 2.5f, 2.5f, p)
            }
        }
        return bmp
    }

    // Photorealistic 512x512 heavy woven ivory linen canvas albedo (high-key neutral for vibrant stall stripe tinting!)
    private fun buildMarketAwningPbrPair512(resources: Resources?, scratch: PbrScratch512): Pair<Bitmap, Bitmap> {
        decodeSeamlessDrawable512(resources, R.drawable.img_market_awning_albedo_1798196780210)?.let { bmp ->
            val px = scratch.px
            val lumArr = scratch.lum
            bmp.getPixels(px, 0, 512, 0, 0, 512, 512)
            for (i in 0 until 512 * 512) {
                val col = px[i]
                val r = (col ushr 16) and 0xFF
                val g = (col ushr 8) and 0xFF
                val b = col and 0xFF
                val lum = (0.299f * r + 0.587f * g + 0.114f * b) * (1f / 255f)
                val hi = ((lum - 0.80f) * 1.35f + 0.92f).coerceIn(0.62f, 1.0f)
                val v = (hi * 255f).toInt()
                val vb = (v * 0.985f).toInt()
                px[i] = (0xFF shl 24) or (v shl 16) or (v shl 8) or vb
                lumArr[i] = ((v * 227 + vb * 29) ushr 8).toByte()
            }
            bmp.setPixels(px, 0, 512, 0, 0, 512, 512)
            return bmp to deriveSobelFromLum(512, 512, lumArr, px, baseRough = 0.84f, bumpScale = 3.0f)
        }
        val bmp = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(242, 240, 234))
        val p = Paint()
        for (i in 0 until 512 step 4) {
            p.color = Color.argb(26, 150, 144, 132)
            c.drawLine(i.toFloat(), 0f, i.toFloat(), 512f, p)
            c.drawLine(0f, i.toFloat(), 512f, i.toFloat(), p)
        }
        return bmp to deriveSobelBumpRough(bmp, baseRough = 0.84f, bumpScale = 3.0f, scratch = scratch)
    }

    private fun drawSmelterBrickFallback512(): Bitmap {
        val bmp = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(52, 46, 42))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        for (row in 0 until 20) {
            val y = row * 25.6f
            val off = if (row % 2 == 1) 32f else 0f
            for (col in 0 until 8) {
                val x = (col * 64f + off) % 512f
                val v = ((row * 31 + col * 47) % 36) - 18
                p.color = Color.rgb((132 + v).coerceIn(72, 180), (62 + v / 2).coerceIn(36, 98), (48 + v / 3).coerceIn(28, 78))
                c.drawRoundRect(RectF(x + 2.5f, y + 2.5f, x + 60.5f, y + 22.5f), 2f, 2f, p)
            }
        }
        return bmp
    }

    private fun drawSmelterIronFallback512(): Bitmap {
        val bmp = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(74, 78, 84))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        for (row in 0 until 4) {
            for (col in 0 until 4) {
                val x0 = col * 128f; val y0 = row * 128f
                p.style = Paint.Style.STROKE; p.strokeWidth = 3f; p.color = Color.rgb(42, 46, 52)
                c.drawRect(x0 + 2f, y0 + 2f, x0 + 126f, y0 + 126f, p)
                p.style = Paint.Style.FILL; p.color = Color.rgb(112, 118, 126)
                for (ri in 0 until 5) {
                    val o = 14f + ri * 25f
                    c.drawCircle(x0 + o, y0 + 10f, 3.5f, p)
                    c.drawCircle(x0 + o, y0 + 118f, 3.5f, p)
                }
            }
        }
        return bmp
    }

    private fun drawFortressAshlarFallback512(): Bitmap {
        val bmp = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(122, 117, 108))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        for (row in 0 until 12) {
            val y = row * (512f / 12f)
            val h = 512f / 12f
            val off = if (row % 2 == 1) 42.6f else 0f
            for (col in 0 until 6) {
                val x = (col * (512f / 6f) + off) % 512f
                val v = ((row * 37 + col * 59) % 30) - 15
                p.color = Color.rgb(
                    (196 + v).coerceIn(145, 228),
                    (189 + v).coerceIn(138, 222),
                    (174 + v).coerceIn(124, 208)
                )
                c.drawRoundRect(RectF(x + 2.5f, y + 2.5f, x + 82.5f, y + h - 2.5f), 3f, 3f, p)
            }
        }
        return bmp
    }

    private fun drawFortressPlinthFallback512(): Bitmap {
        val bmp = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(66, 65, 60))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        for (row in 0 until 8) {
            val y = row * 64f
            val off = if (row % 2 == 1) 48f else 0f
            for (col in 0 until 5) {
                val x = (col * 102.4f + off) % 512f
                val v = ((row * 43 + col * 71) % 28) - 14
                p.color = Color.rgb(
                    (116 + v).coerceIn(76, 152),
                    (114 + v).coerceIn(76, 150),
                    (106 + v).coerceIn(70, 142)
                )
                c.drawRoundRect(RectF(x + 3.5f, y + 3.5f, x + 98f, y + 60f), 5f, 5f, p)
            }
        }
        return bmp
    }

    private fun drawRallyParadeMosaicFallback512(): Bitmap {
        val bmp = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(92, 98, 106))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        for (row in 0 until 4) {
            for (col in 0 until 4) {
                val x = col * 128f; val y = row * 128f
                p.color = Color.rgb(176, 152, 92)
                c.drawRect(x + 6f, y + 6f, x + 122f, y + 122f, p)
                p.color = Color.rgb(218, 204, 178)
                c.drawRect(x + 12f, y + 12f, x + 116f, y + 116f, p)
                if ((row + col) % 2 == 0) {
                    p.color = Color.rgb(84, 92, 102)
                    c.drawRect(x + 32f, y + 32f, x + 96f, y + 96f, p)
                }
            }
        }
        return bmp
    }

    private fun drawRallyVelvetDamaskFallback512(): Bitmap {
        val bmp = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(228, 224, 214))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.rgb(246, 242, 232)
        for (row in 0 until 4) {
            for (col in 0 until 4) {
                val cx = col * 128f + 64f
                val cy = row * 128f + 64f
                c.drawCircle(cx, cy, 34f, p)
            }
        }
        return bmp
    }

    private fun drawRallyBronzeReliefFallback512(): Bitmap {
        val bmp = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(172, 134, 58))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.rgb(218, 178, 86)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 6f
        for (i in 0 until 4) {
            for (j in 0 until 4) {
                c.drawCircle(i * 128f + 64f, j * 128f + 64f, 42f, p)
            }
        }
        return bmp
    }

    private fun drawVineyardTuscanStoneFallback512(): Bitmap {
        val bmp = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(184, 166, 132))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        for (row in 0 until 8) {
            val y = row * 64f
            val off = if (row % 2 == 1) 44f else 0f
            for (col in 0 until 6) {
                val x = (col * 86f + off) % 512f
                val v = ((row * 37 + col * 53) % 26) - 13
                p.color = Color.rgb(
                    (214 + v).coerceIn(170, 242),
                    (186 + v).coerceIn(146, 218),
                    (134 + v).coerceIn(96, 168)
                )
                c.drawRoundRect(RectF(x + 3f, y + 3f, x + 82f, y + 60f), 5f, 5f, p)
            }
        }
        return bmp
    }

    private fun drawVineyardTerracottaFallback512(): Bitmap {
        val bmp = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(92, 42, 24))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        for (col in 0 until 12) {
            val x = col * (512f / 12f)
            for (row in 0 until 8) {
                val y = row * 64f
                val v = ((row * 29 + col * 41) % 24) - 12
                p.color = Color.rgb(
                    (202 + v).coerceIn(160, 236),
                    (106 + v / 2).coerceIn(76, 138),
                    (58 + v / 3).coerceIn(38, 86)
                )
                c.drawRoundRect(RectF(x + 3f, y + 2f, x + 39f, y + 61f), 8f, 6f, p)
            }
        }
        return bmp
    }

    private fun drawVineyardGrapeFoliageFallback512(): Bitmap {
        val bmp = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(34, 72, 26))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0 until 64) {
            val cx = ((i * 83) % 512).toFloat()
            val cy = ((i * 137) % 512).toFloat()
            val v = (i * 19) % 44
            p.color = Color.rgb(66 + v, 118 + v, 38 + v / 2)
            c.drawCircle(cx, cy, 34f, p)
        }
        return bmp
    }

    private fun drawWineryOakStaveFallback512(): Bitmap {
        val bmp = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(74, 44, 22))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        for (col in 0 until 12) {
            val x = col * (512f / 12f)
            val v = ((col * 29) % 24) - 12
            p.color = Color.rgb((152 + v).coerceIn(120, 186), (98 + v / 2).coerceIn(74, 126), (52 + v / 3).coerceIn(34, 74))
            c.drawRect(x + 2f, 0f, x + (512f / 12f) - 2f, 512f, p)
        }
        return bmp
    }

    private fun drawWineryCopperStillFallback512(): Bitmap {
        val bmp = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(184, 102, 64))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.rgb(112, 56, 36)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 4f
        for (i in 0 until 4) {
            c.drawLine(0f, i * 128f, 512f, i * 128f, p)
            c.drawLine(i * 128f, 0f, i * 128f, 512f, p)
        }
        return bmp
    }

    private fun drawWineryChateauStoneFallback512(): Bitmap {
        val bmp = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(198, 184, 152))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        for (row in 0 until 8) {
            val y = row * 64f
            val off = if (row % 2 == 1) 48f else 0f
            for (col in 0 until 6) {
                val x = (col * 96f + off) % 512f
                val v = ((row * 31 + col * 47) % 20) - 10
                p.color = Color.rgb((222 + v).coerceIn(186, 244), (206 + v).coerceIn(170, 230), (168 + v).coerceIn(136, 198))
                c.drawRoundRect(RectF(x + 2f, y + 2f, x + 92f, y + 61f), 4f, 4f, p)
            }
        }
        return bmp
    }

    private fun drawRabbitFurFallback512(): Bitmap {
        val bmp = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(228, 224, 218))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.style = Paint.Style.STROKE
        p.strokeCap = Paint.Cap.ROUND
        val rng = FastRng(7711)
        for (i in 0 until 2400) {
            val x = rng.nextFloat() * 512f
            val y = rng.nextFloat() * 512f
            val len = 18f + rng.nextFloat() * 26f
            val drift = (rng.nextFloat() - 0.5f) * 6f
            val v = 196 + rng.nextInt(54)
            p.strokeWidth = 1.1f + rng.nextFloat() * 1.4f
            p.color = Color.argb(150, v, (v - 2).coerceAtLeast(0), (v - 6).coerceAtLeast(0))
            c.drawLine(x, y, x + drift, y + len, p)
        }
        return bmp
    }

    private fun drawBearFurFallback512(): Bitmap {
        val bmp = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(214, 208, 198))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.style = Paint.Style.STROKE
        p.strokeCap = Paint.Cap.ROUND
        val rng = FastRng(8821)
        for (i in 0 until 2800) {
            val x = rng.nextFloat() * 512f
            val y = rng.nextFloat() * 512f
            val len = 20f + rng.nextFloat() * 32f
            val drift = (rng.nextFloat() - 0.5f) * 11f
            val v = 165 + rng.nextInt(80)
            p.strokeWidth = 1.6f + rng.nextFloat() * 2.1f
            p.color = Color.argb(165, v, (v - 4).coerceAtLeast(0), (v - 10).coerceAtLeast(0))
            c.drawLine(x, y, x + drift, y + len, p)
        }
        return bmp
    }

    private fun drawFishScalesFallback512(): Bitmap {
        val bmp = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(218, 222, 226))
        val fillP = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val rimP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.2f
            color = Color.argb(135, 118, 122, 128)
        }
        val stepX = 32f
        val stepY = 24f
        var row = 0
        var y = -stepY
        while (y < 512f + stepY) {
            val offsetX = if (row % 2 == 0) 0f else stepX * 0.5f
            var x = -stepX + offsetX
            while (x < 512f + stepX) {
                fillP.color = Color.rgb(232 + (row and 1) * 8, 234 + (row and 1) * 8, 238)
                c.drawCircle(x, y, 16.5f, fillP)
                c.drawCircle(x, y, 16.5f, rimP)
                x += stepX
            }
            y += stepY
            row++
        }
        return bmp
    }

    private fun drawAmazonCanopyFallback512(): Bitmap {
        val bmp = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(28, 86, 36))
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val rng = FastRng(9411)
        for (i in 0 until 420) {
            val x = rng.nextFloat() * 512f
            val y = rng.nextFloat() * 512f
            val rx = 18f + rng.nextFloat() * 28f
            val ry = 10f + rng.nextFloat() * 18f
            p.color = Color.rgb(34 + rng.nextInt(44), 104 + rng.nextInt(64), 32 + rng.nextInt(32))
            c.save()
            c.rotate(rng.nextFloat() * 360f, x, y)
            c.drawOval(RectF(x - rx, y - ry, x + rx, y + ry), p)
            c.restore()
        }
        return bmp
    }

    private fun drawAmazonBarkFallback512(): Bitmap {
        val bmp = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(92, 84, 68))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = FastRng(9412)
        for (i in 0 until 600) {
            val x = rng.nextFloat() * 512f
            val y = rng.nextFloat() * 512f
            p.color = if (i % 3 == 0) Color.argb(145, 58, 118, 46) else Color.argb(150, 74, 64, 52)
            c.drawRect(x, y, x + 5f + rng.nextFloat() * 8f, y + 36f + rng.nextFloat() * 64f, p)
        }
        return bmp
    }

    private fun drawShipyardOakHullFallback512(): Bitmap {
        val bmp = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(138, 92, 52))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        for (row in 0 until 10) {
            val y = row * 51.2f
            p.color = Color.rgb(34, 24, 18)
            c.drawRect(0f, y, 512f, y + 4f, p)
        }
        return bmp
    }

    private const val TWO_PI_F = (PI * 2.0).toFloat()
}
