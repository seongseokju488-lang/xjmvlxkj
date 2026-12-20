package com.example.anno3d

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.opengl.GLES20
import android.opengl.GLUtils
import com.example.R
import java.util.concurrent.Callable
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
    val palaceMansardBr: Bitmap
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
    val plowedSoilMat: MaterialGl,
    val palaceLimestoneMat: MaterialGl,
    val palaceFacadeMat: MaterialGl,
    val palaceGoldMat: MaterialGl,
    val palaceMansardMat: MaterialGl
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

    fun generateBitmaps(resources: Resources? = null): WorldPbrBitmaps {
        val workers = min(2, Runtime.getRuntime().availableProcessors().coerceAtLeast(1))
        val pool = Executors.newFixedThreadPool(workers) { r ->
            Thread(r, "WorldPbrWorker").apply {
                isDaemon = true
                priority = Thread.NORM_PRIORITY - 1
            }
        }
        return try {
            val grassF = pool.submit(Callable { createAnnoMeadowBitmaps() })
            val rockF = pool.submit(Callable { UltraTerrainPbrTextures.createUltraRockPbr1024() })
            val sandF = pool.submit(Callable { UltraTerrainPbrTextures.createUltraSandSnowPbr1024() })
            val folF = pool.submit(Callable {
                val d = drawBotanicalFoliageTile512(resources)
                d to deriveSobelBumpRough(d, baseRough = 0.68f, bumpScale = 3.4f)
            })
            val soilF = pool.submit(Callable {
                val d = drawPlowedCropSoilTile512()
                d to deriveSobelBumpRough(d, baseRough = 0.90f, bumpScale = 3.2f)
            })
            val pLimeF = pool.submit(Callable {
                val d = drawPalaceLimestoneTile512()
                d to deriveSobelBumpRough(d, baseRough = 0.62f, bumpScale = 2.8f)
            })
            val pFacF = pool.submit(Callable {
                val d = drawPalaceFacadeTile512()
                d to deriveSobelBumpRough(d, baseRough = 0.56f, bumpScale = 3.6f)
            })
            val pGoldF = pool.submit(Callable {
                val d = drawPalaceGoldTile512()
                d to deriveSobelBumpRough(d, baseRough = 0.24f, bumpScale = 2.4f)
            })
            val pMansF = pool.submit(Callable {
                val d = drawPalaceMansardTile512()
                d to deriveSobelBumpRough(d, baseRough = 0.46f, bumpScale = 3.5f)
            })
            val (grassDiff, grassBr) = grassF.get()
            val (rockDiff, rockBr) = rockF.get()
            val (sandSnowDiff, sandSnowBr) = sandF.get()
            val (foliageDiff, foliageBr) = folF.get()
            val (plowedSoilDiff, plowedSoilBr) = soilF.get()
            val (pLimeDiff, pLimeBr) = pLimeF.get()
            val (pFacDiff, pFacBr) = pFacF.get()
            val (pGoldDiff, pGoldBr) = pGoldF.get()
            val (pMansDiff, pMansBr) = pMansF.get()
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
                palaceMansardBr = pMansBr
            )
        } finally {
            pool.shutdownNow()
        }
    }

    fun uploadAndRecycle(bmps: WorldPbrBitmaps): WorldPbrGl {
        val maxAniso = queryMaxAnisotropy()
        val plowedDiffTex = uploadSeamlessTexture(bmps.plowedSoilDiff, maxAniso)
        val plowedBrTex = uploadSeamlessTexture(bmps.plowedSoilBr, maxAniso)
        val gl = WorldPbrGl(
            grassDiffTex = uploadSeamlessTexture(bmps.grassDiff, maxAniso),
            grassBrTex = uploadSeamlessTexture(bmps.grassBr, maxAniso),
            rockDiffTex = uploadSeamlessTexture(bmps.rockDiff, maxAniso),
            rockBrTex = uploadSeamlessTexture(bmps.rockBr, maxAniso),
            sandSnowDiffTex = uploadSeamlessTexture(bmps.sandSnowDiff, maxAniso),
            sandSnowBrTex = uploadSeamlessTexture(bmps.sandSnowBr, maxAniso),
            foliageDiffTex = uploadSeamlessTexture(bmps.foliageDiff, maxAniso),
            foliageBrTex = uploadSeamlessTexture(bmps.foliageBr, maxAniso),
            plowedSoilMat = MaterialGl(
                diffuseTex = plowedDiffTex,
                bumpRoughTex = plowedBrTex,
                roughnessBase = 0.90f,
                bumpStrength = 0.48f,
                metalness = 0.01f,
                translucency = 0f
            ),
            palaceLimestoneMat = MaterialGl(
                diffuseTex = uploadSeamlessTexture(bmps.palaceLimestoneDiff, maxAniso),
                bumpRoughTex = uploadSeamlessTexture(bmps.palaceLimestoneBr, maxAniso),
                roughnessBase = 0.62f,
                bumpStrength = 0.40f,
                metalness = 0.03f,
                translucency = 0f
            ),
            palaceFacadeMat = MaterialGl(
                diffuseTex = uploadSeamlessTexture(bmps.palaceFacadeDiff, maxAniso),
                bumpRoughTex = uploadSeamlessTexture(bmps.palaceFacadeBr, maxAniso),
                roughnessBase = 0.54f,
                bumpStrength = 0.48f,
                metalness = 0.10f,
                translucency = 0f
            ),
            palaceGoldMat = MaterialGl(
                diffuseTex = uploadSeamlessTexture(bmps.palaceGoldDiff, maxAniso),
                bumpRoughTex = uploadSeamlessTexture(bmps.palaceGoldBr, maxAniso),
                roughnessBase = 0.24f,
                bumpStrength = 0.34f,
                metalness = 0.88f,
                translucency = 0f
            ),
            palaceMansardMat = MaterialGl(
                diffuseTex = uploadSeamlessTexture(bmps.palaceMansardDiff, maxAniso),
                bumpRoughTex = uploadSeamlessTexture(bmps.palaceMansardBr, maxAniso),
                roughnessBase = 0.46f,
                bumpStrength = 0.46f,
                metalness = 0.14f,
                translucency = 0f
            )
        )
        bmps.grassDiff.recycle()
        bmps.grassBr.recycle()
        bmps.rockDiff.recycle()
        bmps.rockBr.recycle()
        bmps.sandSnowDiff.recycle()
        bmps.sandSnowBr.recycle()
        bmps.foliageDiff.recycle()
        bmps.foliageBr.recycle()
        bmps.plowedSoilDiff.recycle()
        bmps.plowedSoilBr.recycle()
        bmps.palaceLimestoneDiff.recycle()
        bmps.palaceLimestoneBr.recycle()
        bmps.palaceFacadeDiff.recycle()
        bmps.palaceFacadeBr.recycle()
        bmps.palaceGoldDiff.recycle()
        bmps.palaceGoldBr.recycle()
        bmps.palaceMansardDiff.recycle()
        bmps.palaceMansardBr.recycle()
        return gl
    }

    private fun queryMaxAnisotropy(): Float {
        val exts = GLES20.glGetString(GLES20.GL_EXTENSIONS) ?: return 1f
        if (!exts.contains("GL_EXT_texture_filter_anisotropic")) return 1f
        val buf = FloatArray(1)
        GLES20.glGetFloatv(GL_MAX_TEXTURE_MAX_ANISOTROPY_EXT, buf, 0)
        return min(8f, buf[0].coerceAtLeast(1f))
    }

    private fun uploadSeamlessTexture(bmp: Bitmap, maxAniso: Float, clampV: Boolean = false): Int {
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        val id = ids[0]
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
    private fun drawBotanicalFoliageTile512(resources: Resources?): Bitmap {
        val s = 512
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val photo = if (resources != null) {
            try {
                val opts = BitmapFactory.Options().apply {
                    inScaled = false
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                BitmapFactory.decodeResource(resources, R.drawable.img_tree_canopy_albedo_1797693490939, opts)
            } catch (_: Throwable) {
                null
            }
        } else {
            null
        }
        if (photo != null) {
            val c = Canvas(bmp)
            c.drawBitmap(photo, null, Rect(0, 0, s, s), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            photo.recycle()
            val px = IntArray(s * s)
            bmp.getPixels(px, 0, s, 0, 0, s, s)
            for (i in px.indices) {
                val col = px[i]
                val r = (col shr 16) and 0xFF
                val g = (col shr 8) and 0xFF
                val b = col and 0xFF
                // Preserve crisp individual leaf contrast, veins & dark inner crevices while lifting to high-key albedo
                val lum = (0.299f * r + 0.587f * g + 0.114f * b) / 255f
                val nr = (lum * 0.52f + (r / 255f) * 0.48f) * 1.48f + 0.24f
                val ng = (lum * 0.44f + (g / 255f) * 0.56f) * 1.42f + 0.27f
                val nb = (lum * 0.58f + (b / 255f) * 0.42f) * 1.44f + 0.21f
                px[i] = Color.argb(
                    255,
                    (nr * 255f).toInt().coerceIn(48, 248),
                    (ng * 255f).toInt().coerceIn(58, 252),
                    (nb * 255f).toInt().coerceIn(40, 238)
                )
            }
            bmp.setPixels(px, 0, s, 0, 0, s, s)
            return bmp
        }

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

    // Smooth 3x3 Sobel normal/bump (R,G) + micro-roughness (B)
    private fun deriveSobelBumpRough(src: Bitmap, baseRough: Float, bumpScale: Float): Bitmap {
        val w = src.width
        val h = src.height
        val px = IntArray(w * h)
        src.getPixels(px, 0, w, 0, 0, w, h)
        val lum = FloatArray(w * h)
        for (i in px.indices) {
            val c = px[i]
            lum[i] = (((c ushr 16) and 255) * 0.299f + ((c ushr 8) and 255) * 0.587f + (c and 255) * 0.114f) / 255f
        }
        val out = IntArray(w * h)
        val scale = bumpScale * 0.28f
        for (y in 0 until h) {
            val ym = (y - 1 + h) % h
            val yp = (y + 1) % h
            val row = y * w; val rowM = ym * w; val rowP = yp * w
            for (x in 0 until w) {
                val xm = (x - 1 + w) % w
                val xp = (x + 1) % w
                val dx = (
                    (lum[rowM + xp] + 2f * lum[row + xp] + lum[rowP + xp]) -
                    (lum[rowM + xm] + 2f * lum[row + xm] + lum[rowP + xm])
                ) * scale
                val dy = (
                    (lum[rowP + xm] + 2f * lum[rowP + x] + lum[rowP + xp]) -
                    (lum[rowM + xm] + 2f * lum[rowM + x] + lum[rowM + xp])
                ) * scale
                val nx = ((dx * 0.5f + 0.5f).coerceIn(0f, 1f) * 255f).toInt()
                val ny = ((dy * 0.5f + 0.5f).coerceIn(0f, 1f) * 255f).toInt()
                val rgh = ((baseRough + (1f - lum[row + x]) * 0.20f).coerceIn(0.22f, 0.98f) * 255f).toInt()
                out[row + x] = (0xFF shl 24) or (nx shl 16) or (ny shl 8) or rgh
            }
        }
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        bmp.setPixels(out, 0, w, 0, 0, w, h)
        return bmp
    }

    // =========================================================================
    // ROYAL PALACE ULTRA-PRECISION 512x512 BAROQUE PBR TEXTURES
    // =========================================================================

    /** Warm honey-ivory French Baroque ashlar limestone with subtle travertine veining & bevels. */
    private fun drawPalaceLimestoneTile512(): Bitmap {
        val sz = 512
        val bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        canvas.drawColor(Color.rgb(228, 218, 196))

        val rng = FastRng(71019)
        val rows = 8
        val cols = 4
        val rowH = sz.toFloat() / rows
        val colW = sz.toFloat() / cols

        for (r in 0 until rows) {
            val y0 = r * rowH
            val xShift = if (r % 2 == 1) colW * 0.5f else 0f
            for (c in -1..cols) {
                val x0 = c * colW + xShift
                val tone = (rng.nextFloat() - 0.5f) * 16f
                val warm = (rng.nextFloat() - 0.5f) * 8f
                val cr = (229 + tone + warm).toInt().coerceIn(202, 246)
                val cg = (219 + tone + warm * 0.5f).toInt().coerceIn(192, 238)
                val cb = (195 + tone - warm * 0.3f).toInt().coerceIn(168, 218)

                paint.style = Paint.Style.FILL
                paint.color = Color.rgb(cr, cg, cb)
                canvas.drawRect(x0 + 2f, y0 + 2f, x0 + colW - 2f, y0 + rowH - 2f, paint)

                // Subtle horizontal travertine sedimentary mineral striations inside each ashlar block
                paint.strokeWidth = 1.6f
                for (s in 0 until 3) {
                    val sy = y0 + 8f + rng.nextFloat() * (rowH - 16f)
                    paint.color = Color.argb(24, 174, 158, 130)
                    canvas.drawLine(x0 + 4f, sy, x0 + colW - 4f, sy + (rng.nextFloat() - 0.5f) * 3f, paint)
                }

                // Crisp top/left chiselled sunlit bevel highlight
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 2.0f
                paint.color = Color.argb(120, 248, 242, 228)
                canvas.drawLine(x0 + 2.5f, y0 + 2.5f, x0 + colW - 2.5f, y0 + 2.5f, paint)
                canvas.drawLine(x0 + 2.5f, y0 + 2.5f, x0 + 2.5f, y0 + rowH - 2.5f, paint)

                // Soft recessed mortar joint shadow
                paint.strokeWidth = 2.4f
                paint.color = Color.rgb(168, 156, 135)
                canvas.drawLine(x0, y0 + rowH - 1f, x0 + colW, y0 + rowH - 1f, paint)
                canvas.drawLine(x0 + colW - 1f, y0, x0 + colW - 1f, y0 + rowH, paint)
            }
        }
        return bmp
    }

    /**
     * Baroque Palace Elevation Facade (2 tall arched French windows per 512x512 tile):
     * ivory limestone piers, carved entablature frieze, sculpted archivolts & keystones,
     * dark-iron mullioned glass with warm palace chandelier glow & gilded balustrade aprons.
     */
    private fun drawPalaceFacadeTile512(): Bitmap {
        val sz = 512
        val bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        canvas.drawColor(Color.rgb(232, 222, 198))

        // Fine rusticated ashlar horizontal stone courses across the piers
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f
        for (i in 1 until 10) {
            val y = i * (sz / 10f)
            paint.color = Color.argb(72, 174, 162, 140)
            canvas.drawLine(0f, y, sz.toFloat(), y, paint)
            paint.color = Color.argb(65, 250, 244, 232)
            canvas.drawLine(0f, y + 2f, sz.toFloat(), y + 2f, paint)
        }

        // Top classical entablature cornice & carved gilded frieze band
        paint.style = Paint.Style.FILL
        paint.color = Color.rgb(242, 234, 214)
        canvas.drawRect(0f, 0f, sz.toFloat(), 32f, paint)
        paint.color = Color.rgb(186, 172, 146)
        canvas.drawRect(0f, 32f, sz.toFloat(), 44f, paint)
        paint.color = Color.rgb(218, 182, 86)
        canvas.drawRect(0f, 44f, sz.toFloat(), 54f, paint)
        paint.color = Color.rgb(164, 150, 126)
        canvas.drawRect(0f, 54f, sz.toFloat(), 60f, paint)

        // Bottom classical string-course & rusticated plinth band
        paint.color = Color.rgb(206, 194, 170)
        canvas.drawRect(0f, 466f, sz.toFloat(), 512f, paint)
        paint.color = Color.rgb(244, 236, 218)
        canvas.drawRect(0f, 456f, sz.toFloat(), 468f, paint)
        paint.color = Color.rgb(162, 148, 125)
        canvas.drawRect(0f, 468f, sz.toFloat(), 474f, paint)

        // Vertical fluted pilaster strips separating the 2 bays
        for (px in floatArrayOf(0f, 240f, 496f)) {
            val pw = if (px == 240f) 32f else 16f
            paint.style = Paint.Style.FILL
            paint.color = Color.rgb(239, 230, 210)
            canvas.drawRect(px, 60f, px + pw, 456f, paint)
            paint.color = Color.rgb(184, 170, 146)
            canvas.drawRect(px, 60f, px + 3f, 456f, paint)
            canvas.drawRect(px + pw - 3f, 60f, px + pw, 456f, paint)
        }

        // Draw 2 grand arched Baroque French palace windows
        for (bay in 0 until 2) {
            val cx = if (bay == 0) 128f else 384f
            val winW = 136f
            val left = cx - winW * 0.5f
            val right = cx + winW * 0.5f
            val archTop = 86f
            val springY = 154f
            val sillY = 398f

            // Outer sculpted limestone surround & arch molding
            paint.style = Paint.Style.FILL
            paint.color = Color.rgb(244, 237, 220)
            canvas.drawRect(left - 14f, springY, right + 14f, sillY + 14f, paint)
            canvas.drawOval(RectF(left - 14f, archTop - 14f, right + 14f, springY + (springY - archTop) + 14f), paint)

            // Recessed shadow reveal around window frame
            paint.color = Color.rgb(122, 112, 98)
            canvas.drawRect(left - 5f, springY, right + 5f, sillY + 4f, paint)
            canvas.drawOval(RectF(left - 5f, archTop - 5f, right + 5f, springY + (springY - archTop) + 5f), paint)

            // Sunlit royal glass pane with deep slate-blue upper reflection & warm golden interior glow below
            val glassGrad = android.graphics.LinearGradient(
                cx, archTop, cx, sillY,
                intArrayOf(
                    Color.rgb(52, 74, 102),
                    Color.rgb(74, 104, 134),
                    Color.rgb(148, 128, 86),
                    Color.rgb(198, 152, 76)
                ),
                floatArrayOf(0f, 0.42f, 0.76f, 1f),
                android.graphics.Shader.TileMode.CLAMP
            )
            paint.shader = glassGrad
            canvas.drawRect(left + 4f, springY, right - 4f, sillY - 4f, paint)
            canvas.drawOval(RectF(left + 4f, archTop + 4f, right - 4f, springY + (springY - archTop) - 4f), paint)
            paint.shader = null

            // Crisp ivory-cream & dark-iron French window mullions + fanlight radial bars
            paint.style = Paint.Style.STROKE
            paint.color = Color.rgb(232, 224, 206)
            paint.strokeWidth = 5.5f
            canvas.drawLine(cx, springY, cx, sillY - 4f, paint)
            canvas.drawLine(left + 4f, springY, right - 4f, springY, paint)
            paint.strokeWidth = 3.2f
            for (hy in floatArrayOf(214f, 274f, 334f)) {
                canvas.drawLine(left + 4f, hy, right - 4f, hy, paint)
            }
            for (vx in floatArrayOf(left + winW * 0.25f, right - winW * 0.25f)) {
                canvas.drawLine(vx, springY, vx, sillY - 4f, paint)
            }
            // Fanlight sunburst bars in arched transom
            for (k in 1..5) {
                val ang = PI.toFloat() * (k / 6f)
                val rx = cos(ang) * (winW * 0.47f)
                val ry = sin(ang) * (springY - archTop - 4f)
                canvas.drawLine(cx, springY, cx - rx, springY - ry, paint)
            }

            // Carved stone keystone with gilded royal crest accent at apex of arch
            paint.style = Paint.Style.FILL
            paint.color = Color.rgb(246, 240, 224)
            canvas.drawRect(cx - 12f, archTop - 22f, cx + 12f, archTop + 8f, paint)
            paint.color = Color.rgb(218, 180, 78)
            canvas.drawCircle(cx, archTop - 7f, 6.5f, paint)

            // Carved stone sill & ornate gilded apron medallion below window
            paint.color = Color.rgb(246, 239, 222)
            canvas.drawRect(left - 18f, sillY + 2f, right + 18f, sillY + 18f, paint)
            paint.color = Color.rgb(174, 160, 136)
            canvas.drawRect(left - 14f, sillY + 18f, right + 14f, sillY + 25f, paint)
            paint.color = Color.rgb(214, 178, 82)
            canvas.drawOval(RectF(cx - 26f, sillY + 29f, cx + 26f, sillY + 49f), paint)
            paint.color = Color.rgb(240, 212, 126)
            canvas.drawOval(RectF(cx - 14f, sillY + 34f, cx + 14f, sillY + 44f), paint)
        }
        return bmp
    }

    /** Brushed 24k imperial gold leaf with delicate embossed Baroque filigree beading. */
    private fun drawPalaceGoldTile512(): Bitmap {
        val sz = 512
        val bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        canvas.drawColor(Color.rgb(228, 186, 74))

        // Warm metallic brushed sheen bands
        val grad = android.graphics.LinearGradient(
            0f, 0f, sz.toFloat(), sz.toFloat(),
            intArrayOf(
                Color.rgb(212, 168, 58),
                Color.rgb(246, 216, 114),
                Color.rgb(222, 178, 66),
                Color.rgb(248, 220, 122),
                Color.rgb(210, 166, 56)
            ),
            null,
            android.graphics.Shader.TileMode.CLAMP
        )
        paint.shader = grad
        canvas.drawRect(0f, 0f, sz.toFloat(), sz.toFloat(), paint)
        paint.shader = null

        // Embossed gold leaf beading & fluted ornamental grooves
        for (y in 0 until sz step 64) {
            paint.style = Paint.Style.FILL
            paint.color = Color.argb(65, 146, 104, 24)
            canvas.drawRect(0f, y.toFloat(), sz.toFloat(), y + 4f, paint)
            paint.color = Color.argb(85, 255, 240, 176)
            canvas.drawRect(0f, y + 4f, sz.toFloat(), y + 8f, paint)
            for (x in 16 until sz step 32) {
                paint.color = Color.argb(70, 255, 238, 168)
                canvas.drawCircle(x.toFloat(), y + 34f, 6.5f, paint)
                paint.color = Color.argb(45, 152, 108, 26)
                canvas.drawCircle(x.toFloat() + 1.5f, y + 35.5f, 5.5f, paint)
            }
        }
        return bmp
    }

    /** Imperial French royal blue-slate fish-scale & chamfered mansard roof tiles with lead seams. */
    private fun drawPalaceMansardTile512(): Bitmap {
        val sz = 512
        val bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        canvas.drawColor(Color.rgb(46, 60, 78))

        val rng = FastRng(88421)
        val rows = 16
        val cols = 12
        val rowH = sz.toFloat() / rows
        val colW = sz.toFloat() / cols

        for (r in 0 until rows) {
            val y0 = r * rowH
            val shift = if (r % 2 == 1) colW * 0.5f else 0f
            for (c in -1..cols) {
                val x0 = c * colW + shift
                val v = (rng.nextFloat() - 0.5f) * 18f
                val cr = (52 + v * 0.8f).toInt().coerceIn(34, 78)
                val cg = (68 + v * 0.9f).toInt().coerceIn(48, 98)
                val cb = (92 + v * 1.1f).toInt().coerceIn(66, 126)

                paint.style = Paint.Style.FILL
                paint.color = Color.rgb(cr, cg, cb)
                canvas.drawRoundRect(RectF(x0 + 1.5f, y0 + 1f, x0 + colW - 1.5f, y0 + rowH + 3f), 5f, 5f, paint)

                // Sunlit mineral slate top-edge glint
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 1.5f
                paint.color = Color.argb(65, 142, 168, 198)
                canvas.drawLine(x0 + 4f, y0 + 2.5f, x0 + colW - 4f, y0 + 2.5f, paint)

                // Crisp overlapping tile bottom shadow
                paint.strokeWidth = 2.0f
                paint.color = Color.rgb(26, 34, 46)
                canvas.drawLine(x0 + 1f, y0 + rowH - 1f, x0 + colW - 1f, y0 + rowH - 1f, paint)
            }
        }
        // Subtle vertical lead standing-seam ribs every 128px
        paint.style = Paint.Style.FILL
        for (rx in 0 until sz step 128) {
            paint.color = Color.argb(120, 92, 108, 128)
            canvas.drawRect(rx.toFloat(), 0f, rx + 5f, sz.toFloat(), paint)
            paint.color = Color.argb(110, 24, 30, 42)
            canvas.drawRect(rx + 5f, 0f, rx + 8f, sz.toFloat(), paint)
        }
        return bmp
    }
}
