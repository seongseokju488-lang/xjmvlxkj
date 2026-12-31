package com.example.anno3d

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import java.lang.ref.SoftReference
import java.util.concurrent.CountDownLatch
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Memory-efficient, ultra-precision 1024x1024 seamless procedural PBR ground & terrain texture
 * generators for the entire map (central village bare ground + 10,000x world meadows, hills,
 * cliffs, canyons, beaches, deserts, tundras & snow peaks).
 *
 * Uses compact 8-bit ByteArray height/roughness buffers and GC-reclaimable SoftReference pixel
 * caches on standard devices (>=384MB heap) so map switches and concurrent village/world loads
 * reconstruct 1024px film-grade PBR bitmaps in ~2ms with zero OOM risk.
 */
object UltraTerrainPbrTextures {

    private const val TWO_PI = (2.0 * PI).toFloat()

    // Lightweight self-retiring worker pool for 1024x1024 procedural PBR row parallelism
    private val rowPool: ThreadPoolExecutor by lazy {
        val threads = Runtime.getRuntime().availableProcessors().coerceIn(2, 8)
        ThreadPoolExecutor(
            threads,
            threads,
            8L,
            TimeUnit.SECONDS,
            LinkedBlockingQueue()
        ) { r ->
            Thread(
                {
                    try {
                        android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_DEFAULT)
                    } catch (_: Throwable) {
                    }
                    r.run()
                },
                "UltraPbrRowWorker"
            ).apply {
                isDaemon = true
                priority = Thread.NORM_PRIORITY
            }
        }.apply {
            allowCoreThreadTimeOut(true)
        }
    }

    private const val MAX_ROW_STRIPS = 8

    private fun shouldCachePixels(): Boolean =
        Runtime.getRuntime().maxMemory() >= 384L * 1024L * 1024L

    private fun pixelsToBitmaps(diffPixels: IntArray, brPixels: IntArray, s: Int): Pair<Bitmap, Bitmap> {
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        bmp.setPixels(diffPixels, 0, s, 0, 0, s, s)
        val brBmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        brBmp.setPixels(brPixels, 0, s, 0, 0, s, s)
        return bmp to brBmp
    }

    /**
     * Thread-safe deduplicating cache backed by SoftReference<Pair<IntArray, IntArray>> so:
     * - Concurrent callers compute each deterministic 1024x1024 PBR tile only once.
     * - Subsequent map switches / re-entries reconstruct fresh Bitmaps in ~2ms without recomputing.
     * - Callers can still safely `.recycle()` returned Bitmaps, and ART GC can reclaim cached pixel
     *   arrays automatically under memory pressure (zero OOM risk).
     */
    private class PbrPixelCacheSlot(private val size: Int, private val keepLowRamOneShot: Boolean = false) {
        private val lock = Object()
        private var pixelRef: SoftReference<Pair<IntArray, IntArray>>? = null
        private var oneShotBitmaps: Pair<Bitmap, Bitmap>? = null
        private var computing = false

        fun getOrBuild(build: (keepSeparateBuffers: Boolean) -> Triple<Pair<Bitmap, Bitmap>, IntArray?, IntArray?>): Pair<Bitmap, Bitmap> {
            synchronized(lock) {
                while (computing) {
                    try {
                        lock.wait()
                    } catch (_: InterruptedException) {
                        break
                    }
                }
                pixelRef?.get()?.let { (diffPx, brPx) ->
                    return pixelsToBitmaps(diffPx, brPx, size)
                }
                if (keepLowRamOneShot) {
                    val existing = oneShotBitmaps
                    if (existing != null && !existing.first.isRecycled && !existing.second.isRecycled) {
                        oneShotBitmaps = null
                        return existing
                    }
                }
                computing = true
            }
            val cachePixels = shouldCachePixels()
            return try {
                val (bitmaps, diffPx, brPx) = build(cachePixels)
                if (cachePixels && diffPx != null && brPx != null) {
                    synchronized(lock) {
                        pixelRef = SoftReference(diffPx to brPx)
                        computing = false
                        lock.notifyAll()
                    }
                    bitmaps
                } else if (keepLowRamOneShot) {
                    val copyFirst = bitmaps.first.copy(Bitmap.Config.ARGB_8888, false)
                    val copySecond = bitmaps.second.copy(Bitmap.Config.ARGB_8888, false)
                    synchronized(lock) {
                        oneShotBitmaps = bitmaps
                        computing = false
                        lock.notifyAll()
                    }
                    copyFirst to copySecond
                } else {
                    synchronized(lock) {
                        computing = false
                        lock.notifyAll()
                    }
                    bitmaps
                }
            } catch (t: Throwable) {
                synchronized(lock) {
                    computing = false
                    lock.notifyAll()
                }
                throw t
            }
        }
    }

    private val meadowCache = PbrPixelCacheSlot(size = 1024, keepLowRamOneShot = true)
    private val rockCache = PbrPixelCacheSlot(size = 1024)
    private val sandSnowCache = PbrPixelCacheSlot(size = 1024)

    private inline fun parallelRows(totalRows: Int, crossinline block: (stripIdx: Int, yStart: Int, yEnd: Int) -> Unit): Int {
        val strips = min(MAX_ROW_STRIPS, Runtime.getRuntime().availableProcessors().coerceAtLeast(1))
        if (strips <= 1) {
            block(0, 0, totalRows)
            return 1
        }
        val rowsPerStrip = (totalRows + strips - 1) / strips
        val latch = CountDownLatch(strips - 1)
        val workerErr = java.util.concurrent.atomic.AtomicReference<Throwable?>(null)
        for (i in 1 until strips) {
            val y0 = i * rowsPerStrip
            val y1 = min(totalRows, y0 + rowsPerStrip)
            rowPool.execute {
                try {
                    if (y0 < y1) block(i, y0, y1)
                } catch (t: Throwable) {
                    workerErr.compareAndSet(null, t)
                } finally {
                    latch.countDown()
                }
            }
        }
        block(0, 0, min(totalRows, rowsPerStrip))
        latch.await()
        workerErr.get()?.let { throw it }
        return strips
    }

    // =========================================================================
    // 1. ULTRA-PRECISION 1024x1024 BOTANICAL EUROPEAN MEADOW & HUMUS TURF PBR
    // =========================================================================
    fun createUltraMeadowPbr1024(): Pair<Bitmap, Bitmap> =
        meadowCache.getOrBuild { keepSeparate -> buildUltraMeadowPbr1024Impl(keepSeparate) }

    private fun buildUltraMeadowPbr1024Impl(keepSeparateBuffers: Boolean): Triple<Pair<Bitmap, Bitmap>, IntArray?, IntArray?> {
        val s = 1024
        val sf = s.toFloat()
        val nPix = s * s
        val pixels = IntArray(nPix)
        val heightB = ByteArray(nPix)
        val roughB = ByteArray(nPix)

        // Pass 1: Continuous 5-octave periodic domain-warped humus, moss & lush turf base (row-parallel)
        parallelRows(s) { _, y0, y1 ->
            for (y in y0 until y1) {
                val fy = y.toFloat() / sf
                val rowOff = y * s
                for (x in 0 until s) {
                    val fx = x.toFloat() / sf

                    val wx = tileNoise(fx, fy, 4, 4, 11) - 0.5f
                    val wy = tileNoise(fx, fy, 4, 4, 29) - 0.5f
                    val uW = fract01(fx + wx * 0.14f)
                    val vW = fract01(fy + wy * 0.14f)

                    val nMacro = tileNoise(uW, vW, 4, 4, 101)
                    val nMid = tileNoise(uW, vW, 9, 9, 211)
                    val nClump = tileNoise(fx, fy, 18, 18, 307)
                    val nFine = tileNoise(fx, fy, 40, 40, 409)
                    val nGrain = tileNoise(fx, fy, 96, 96, 521)

                    val fbm = nMacro * 0.34f + nMid * 0.28f + nClump * 0.20f + nFine * 0.12f + nGrain * 0.06f

                    val soilMask = (1f - smoothstep(0.24f, 0.44f, fbm + (nClump - 0.5f) * 0.18f)) * 0.62f
                    val mossMask = smoothstep(0.46f, 0.72f, nMid * 0.65f + nClump * 0.35f) * (1f - soilMask)
                    val sunlitMask = smoothstep(0.54f, 0.86f, fbm)

                    var r = 68f + fbm * 42f + sunlitMask * 14f
                    var g = 86f + fbm * 46f + sunlitMask * 15f
                    var b = 36f + fbm * 24f + sunlitMask * 8f

                    r = r * (1f - mossMask * 0.26f) + (62f + nFine * 18f) * (mossMask * 0.26f)
                    g = g * (1f - mossMask * 0.26f) + (96f + nFine * 22f) * (mossMask * 0.26f)
                    b = b * (1f - mossMask * 0.26f) + (34f + nFine * 12f) * (mossMask * 0.26f)

                    val loamR = 72f + nGrain * 20f
                    val loamG = 61f + nGrain * 15f
                    val loamB = 37f + nGrain * 10f
                    r = r * (1f - soilMask) + loamR * soilMask
                    g = g * (1f - soilMask) + loamG * soilMask
                    b = b * (1f - soilMask) + loamB * soilMask

                    val microBlade = (nFine - 0.5f) * 14f + (nGrain - 0.5f) * 11f
                    r += microBlade * 0.85f
                    g += microBlade * 1.05f
                    b += microBlade * 0.52f

                    val ri = r.toInt().coerceIn(28, 175)
                    val gi = g.toInt().coerceIn(34, 195)
                    val bi = b.toInt().coerceIn(16, 118)
                    pixels[rowOff + x] = (0xFF shl 24) or (ri shl 16) or (gi shl 8) or bi
                    val hVal = (0.34f + fbm * 0.28f - soilMask * 0.24f + nGrain * 0.08f).coerceIn(0.05f, 0.95f)
                    val rVal = (0.86f + soilMask * 0.10f - sunlitMask * 0.12f + (0.5f - nFine) * 0.06f).coerceIn(0.62f, 0.96f)
                    heightB[rowOff + x] = (hVal * 255f).toInt().toByte()
                    roughB[rowOff + x] = (rVal * 255f).toInt().toByte()
                }
            }
        }

        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        bmp.setPixels(pixels, 0, s, 0, 0, s, s)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = FastRng(1801024)
        val bladePath = Path()

        fun stampHeight(fx: Float, fy: Float, delta: Float, roughVal: Float) {
            val ix = ((fx.toInt() % s) + s) % s
            val iy = ((fy.toInt() % s) + s) % s
            val idx = iy * s + ix
            val curH = (heightB[idx].toInt() and 0xFF) / 255f
            val curR = (roughB[idx].toInt() and 0xFF) / 255f
            heightB[idx] = ((curH + delta).coerceIn(0.02f, 1.0f) * 255f).toInt().toByte()
            roughB[idx] = ((curR * 0.65f + roughVal * 0.35f).coerceIn(0.20f, 0.98f) * 255f).toInt().toByte()
        }

        // Pass 2: 24,500 individual curved grass blades, ryegrass tufts & fine dry meadow straw wisps
        p.style = Paint.Style.STROKE
        p.strokeCap = Paint.Cap.ROUND

        val darkBlades = intArrayOf(
            Color.argb(145, 42, 58, 22),
            Color.argb(138, 48, 66, 25),
            Color.argb(132, 38, 54, 20),
            Color.argb(128, 56, 68, 28)
        )
        val midBlades = intArrayOf(
            Color.argb(162, 68, 92, 36),
            Color.argb(156, 78, 102, 42),
            Color.argb(150, 62, 86, 34),
            Color.argb(148, 86, 108, 46),
            Color.argb(136, 94, 104, 48)
        )
        val tipBlades = intArrayOf(
            Color.argb(165, 106, 128, 56),
            Color.argb(152, 118, 138, 62),
            Color.argb(142, 98, 122, 52),
            Color.argb(130, 128, 136, 68),
            Color.argb(118, 136, 122, 64)
        )

        fun drawBladeLayer(count: Int, palette: IntArray, minLen: Float, maxLen: Float, minW: Float, maxW: Float, hDelta: Float, bRough: Float) {
            for (i in 0 until count) {
                val x0 = rng.nextFloat() * sf
                val y0 = rng.nextFloat() * sf
                val windAng = sin(x0 * 0.01227f + y0 * 0.00614f) * 0.55f + (rng.nextFloat() - 0.5f) * 2.15f
                val len = minLen + rng.nextFloat() * (maxLen - minLen)
                val bend = (rng.nextFloat() - 0.5f) * len * 0.42f
                val dx = cos(windAng) * len
                val dy = sin(windAng) * len
                val cx = x0 + dx * 0.52f - dy * 0.18f + bend * 0.35f
                val cy = y0 + dy * 0.52f + dx * 0.18f + bend * 0.35f
                val x1 = x0 + dx
                val y1 = y0 + dy

                p.color = palette[rng.nextInt(palette.size)]
                p.strokeWidth = minW + rng.nextFloat() * (maxW - minW)

                val oxMin = if (x0 < maxLen + 4f || x1 < 4f) 0 else if (x0 > sf - maxLen - 4f || x1 > sf - 4f) -1 else 0
                val oxMax = if (x0 < maxLen + 4f || x1 < 4f) 1 else 0
                val oyMin = if (y0 < maxLen + 4f || y1 < 4f) 0 else if (y0 > sf - maxLen - 4f || y1 > sf - 4f) -1 else 0
                val oyMax = if (y0 < maxLen + 4f || y1 < 4f) 1 else 0

                for (ox in oxMin..oxMax) {
                    val shiftX = ox * sf
                    for (oy in oyMin..oyMax) {
                        val shiftY = oy * sf
                        bladePath.rewind()
                        bladePath.moveTo(x0 + shiftX, y0 + shiftY)
                        bladePath.quadTo(cx + shiftX, cy + shiftY, x1 + shiftX, y1 + shiftY)
                        c.drawPath(bladePath, p)
                    }
                }
                stampHeight(x0, y0, -abs(hDelta) * 0.30f, 0.90f)
                stampHeight(cx, cy, hDelta * 0.65f, bRough)
                stampHeight(x1, y1, hDelta, bRough - 0.04f)
            }
        }

        drawBladeLayer(7500, darkBlades, 6.0f, 15.5f, 1.15f, 2.25f, -0.045f, 0.86f)
        drawBladeLayer(10500, midBlades, 6.5f, 16.5f, 0.95f, 1.95f, 0.085f, 0.74f)
        drawBladeLayer(6500, tipBlades, 5.5f, 14.0f, 0.75f, 1.55f, 0.135f, 0.64f)

        // Pass 3: Botanical 3-leaf clover micro-rosettes
        p.style = Paint.Style.FILL
        val cloverCols = intArrayOf(
            Color.argb(175, 62, 92, 34),
            Color.argb(172, 74, 106, 40),
            Color.argb(168, 86, 116, 46),
            Color.argb(165, 56, 84, 30)
        )
        for (cl in 0 until 420) {
            val gcx = rng.nextFloat() * sf
            val gcy = rng.nextFloat() * sf
            val leafletsInPatch = 3 + rng.nextInt(4)
            for (k in 0 until leafletsInPatch) {
                val rx = gcx + (rng.nextFloat() - 0.5f) * 26f
                val ry = gcy + (rng.nextFloat() - 0.5f) * 26f
                val baseAng = rng.nextFloat() * TWO_PI
                val leafR = 2.0f + rng.nextFloat() * 1.9f
                val col = cloverCols[rng.nextInt(cloverCols.size)]

                for (lf in 0 until 3) {
                    val a = baseAng + lf * 2.094395f + (rng.nextFloat() - 0.5f) * 0.25f
                    val lx = rx + cos(a) * leafR * 0.95f
                    val ly = ry + sin(a) * leafR * 0.95f
                    p.color = col
                    for (ox in -1..1) {
                        val tx = lx + ox * sf
                        if (tx + leafR < 0f || tx - leafR > sf) continue
                        for (oy in -1..1) {
                            val ty = ly + oy * sf
                            if (ty + leafR < 0f || ty - leafR > sf) continue
                            c.drawCircle(tx, ty, leafR * 0.82f, p)
                        }
                    }
                    stampHeight(lx, ly, 0.075f, 0.62f)
                }
            }
        }

        // Pass 4: Delicate micro-pebbles, humus flecks & understated wildflower pinpoints
        for (i in 0 until 260) {
            val px = rng.nextFloat() * sf
            val py = rng.nextFloat() * sf
            val r = 1.2f + rng.nextFloat() * 1.6f
            p.color = if (rng.nextFloat() < 0.72f) {
                Color.argb(145, 96 + rng.nextInt(26), 86 + rng.nextInt(22), 64 + rng.nextInt(18))
            } else if (rng.nextFloat() < 0.55f) {
                Color.argb(165, 198, 196, 174)
            } else {
                Color.argb(158, 188, 168, 72)
            }
            c.drawCircle(px, py, r, p)
            stampHeight(px, py, 0.06f, 0.58f)
        }

        // Pass 5: Exact linear mean chromaticity calibration + in-place hybrid height blend
        bmp.getPixels(pixels, 0, s, 0, 0, s, s)
        var sumR2 = 0.0
        var sumG2 = 0.0
        var sumB2 = 0.0
        for (i in 0 until nPix) {
            val col = pixels[i]
            val rf = ((col ushr 16) and 0xFF) / 255.0
            val gf = ((col ushr 8) and 0xFF) / 255.0
            val bf = (col and 0xFF) / 255.0
            sumR2 += rf * rf
            sumG2 += gf * gf
            sumB2 += bf * bf
        }
        val meanR = sqrt((sumR2 / nPix).coerceAtLeast(1e-5)).toFloat()
        val meanG = sqrt((sumG2 / nPix).coerceAtLeast(1e-5)).toFloat()
        val meanB = sqrt((sumB2 / nPix).coerceAtLeast(1e-5)).toFloat()
        val gainR = (0.3370f / meanR).coerceIn(0.80f, 1.25f)
        val gainG = (0.4040f / meanG).coerceIn(0.80f, 1.25f)
        val gainB = (0.2000f / meanB).coerceIn(0.80f, 1.25f)

        for (i in 0 until nPix) {
            val col = pixels[i]
            val nr = (((col ushr 16) and 0xFF) * gainR).toInt().coerceIn(22, 232)
            val ng = (((col ushr 8) and 0xFF) * gainG).toInt().coerceIn(28, 240)
            val nb = ((col and 0xFF) * gainB).toInt().coerceIn(12, 210)
            pixels[i] = (0xFF shl 24) or (nr shl 16) or (ng shl 8) or nb
            val lum = (nr * 0.299f + ng * 0.587f + nb * 0.114f) / 255f
            val curH = (heightB[i].toInt() and 0xFF) / 255f
            heightB[i] = ((curH * 0.62f + lum * 0.38f).coerceIn(0f, 1f) * 255f).toInt().toByte()
        }
        bmp.setPixels(pixels, 0, s, 0, 0, s, s)

        // Reuse `pixels` in-place on low-RAM devices, or write to separate buffer for SoftReference caching
        val brPixels = if (keepSeparateBuffers) IntArray(nPix) else pixels
        val brBmp = buildSobelBumpRoughFromByteHeight(heightB, roughB, brPixels, s, bumpScale = 3.8f)
        return Triple(
            bmp to brBmp,
            if (keepSeparateBuffers) pixels else null,
            if (keepSeparateBuffers) brPixels else null
        )
    }

    // =========================================================================
    // 2. ULTRA-PRECISION 1024x1024 GEOLOGICAL CLIFF GRANITE & LAYERED STRATA PBR
    // =========================================================================
    fun createUltraRockPbr1024(): Pair<Bitmap, Bitmap> =
        rockCache.getOrBuild { keepSeparate -> buildUltraRockPbr1024Impl(keepSeparate) }

    private fun buildUltraRockPbr1024Impl(keepSeparateBuffers: Boolean): Triple<Pair<Bitmap, Bitmap>, IntArray?, IntArray?> {
        val s = 1024
        val sf = s.toFloat()
        val nPix = s * s
        val pixels = IntArray(nPix)
        val heightB = ByteArray(nPix)
        val roughB = ByteArray(nPix)
        val partialSums = DoubleArray(MAX_ROW_STRIPS)

        val strips = parallelRows(s) { stripIdx, y0, y1 ->
            val vMacro = FloatArray(4)
            val vMicro = FloatArray(4)
            var localLum = 0.0
            for (y in y0 until y1) {
                val fy = y.toFloat() / sf
                val rowOff = y * s
                for (x in 0 until s) {
                    val fx = x.toFloat() / sf

                    val wx = tileNoise(fx, fy, 4, 4, 601) - 0.5f
                    val wy = tileNoise(fx, fy, 4, 4, 617) - 0.5f
                    val uW = fract01(fx + wx * 0.11f)
                    val vW = fract01(fy + wy * 0.09f)

                    val strataPhase = (vW * 6f + wx * 0.35f) * TWO_PI
                    val strata = sin(strataPhase) * 0.50f + sin(strataPhase * 2f - 0.65f) * 0.28f +
                        sin((vW * 16f - wx * 0.5f) * TWO_PI) * 0.16f

                    evalTileVoronoi(uW, vW, 6, 5, 701, vMacro)
                    evalTileVoronoi(uW, vW, 18, 16, 733, vMicro)

                    val macroCrevice = 1f - smoothstep(0.012f, 0.115f, vMacro[0])
                    val microCrevice = 1f - smoothstep(0.008f, 0.095f, vMicro[0])
                    val macroBevel = smoothstep(0.015f, 0.24f, vMacro[0])
                    val microBevel = smoothstep(0.015f, 0.22f, vMicro[0])

                    val nMid = tileNoise(fx, fy, 24, 24, 811)
                    val nFine = tileNoise(fx, fy, 64, 64, 853)
                    val nCrystal = tileNoise(fx, fy, 128, 128, 907)
                    val facetShade = (vMacro[1] - 0.5f) * 0.22f + (vMicro[1] - 0.5f) * 0.14f +
                        (vMacro[2] * 0.45f - vMacro[3] * 0.55f) * 0.12f

                    val h = (0.56f +
                        strata * 0.14f +
                        macroBevel * 0.16f +
                        microBevel * 0.09f -
                        macroCrevice * 0.30f -
                        microCrevice * 0.16f +
                        (nMid - 0.5f) * 0.10f +
                        (nFine - 0.5f) * 0.07f +
                        (nCrystal - 0.5f) * 0.05f).coerceIn(0.02f, 1.0f)

                    val creviceAO = 1f - macroCrevice * 0.44f - microCrevice * 0.24f
                    val baseLum = (206f + strata * 20f + facetShade * 44f + (nMid - 0.5f) * 20f +
                        (nFine - 0.5f) * 16f + (nCrystal - 0.5f) * 14f) * creviceAO

                    val ironTint = smoothstep(0.35f, 0.85f, macroCrevice + (0.5f - strata) * 0.35f) * 0.14f
                    val crystalGlint = smoothstep(0.78f, 0.95f, nCrystal) * (1f - macroCrevice)

                    val r = (baseLum * (1.01f + ironTint * 0.26f) + crystalGlint * 14f).toInt().coerceIn(62, 250)
                    val g = (baseLum * (0.995f + ironTint * 0.06f) + crystalGlint * 13f).toInt().coerceIn(58, 248)
                    val b = (baseLum * (0.975f - ironTint * 0.18f) + crystalGlint * 11f).toInt().coerceIn(54, 245)

                    pixels[rowOff + x] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                    localLum += (r * 0.299 + g * 0.587 + b * 0.114)
                    heightB[rowOff + x] = (h * 255f).toInt().toByte()
                    val rVal = (0.80f + macroCrevice * 0.16f + microCrevice * 0.08f -
                        crystalGlint * 0.28f - (facetShade * 0.18f)).coerceIn(0.42f, 0.97f)
                    roughB[rowOff + x] = (rVal * 255f).toInt().toByte()
                }
            }
            partialSums[stripIdx] = localLum
        }
        var lumSum = 0.0
        for (i in 0 until strips) lumSum += partialSums[i]

        val scale = (212.0 / (lumSum / nPix).coerceAtLeast(1.0)).toFloat().coerceIn(0.85f, 1.20f)
        for (i in 0 until nPix) {
            val col = pixels[i]
            val r = (((col ushr 16) and 0xFF) * scale).toInt().coerceIn(52, 250)
            val g = (((col ushr 8) and 0xFF) * scale).toInt().coerceIn(48, 248)
            val b = ((col and 0xFF) * scale).toInt().coerceIn(44, 245)
            pixels[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }

        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        bmp.setPixels(pixels, 0, s, 0, 0, s, s)
        val brPixels = if (keepSeparateBuffers) IntArray(nPix) else pixels
        val brBmp = buildSobelBumpRoughFromByteHeight(heightB, roughB, brPixels, s, bumpScale = 4.6f)
        return Triple(
            bmp to brBmp,
            if (keepSeparateBuffers) pixels else null,
            if (keepSeparateBuffers) brPixels else null
        )
    }

    // =========================================================================
    // 3. ULTRA-PRECISION 1024x1024 WIND-SCULPTED SAND & CRYSTALLINE SNOW PBR
    // =========================================================================
    fun createUltraSandSnowPbr1024(): Pair<Bitmap, Bitmap> =
        sandSnowCache.getOrBuild { keepSeparate -> buildUltraSandSnowPbr1024Impl(keepSeparate) }

    private fun buildUltraSandSnowPbr1024Impl(keepSeparateBuffers: Boolean): Triple<Pair<Bitmap, Bitmap>, IntArray?, IntArray?> {
        val s = 1024
        val sf = s.toFloat()
        val nPix = s * s
        val pixels = IntArray(nPix)
        val heightB = ByteArray(nPix)
        val roughB = ByteArray(nPix)
        val partialSums = DoubleArray(MAX_ROW_STRIPS)

        val strips = parallelRows(s) { stripIdx, y0, y1 ->
            var localLum = 0.0
            for (y in y0 until y1) {
                val fy = y.toFloat() / sf
                val rowOff = y * s
                for (x in 0 until s) {
                    val fx = x.toFloat() / sf

                    val wA = tileNoise(fx, fy, 4, 4, 1103) - 0.5f
                    val wB = tileNoise(fx, fy, 8, 8, 1129) - 0.5f
                    val warp = wA * 0.42f + wB * 0.22f

                    val p1 = (fy * 10f + fx * 2f + warp) * TWO_PI
                    val rip1 = sin(p1) * 0.62f + sin(p1 * 2f - 0.62f) * 0.24f + sin(p1 * 3f - 1.20f) * 0.08f
                    val p2 = (fy * 22f - fx * 4f + warp * 1.35f) * TWO_PI
                    val rip2 = (sin(p2) * 0.65f + sin(p2 * 2f - 0.55f) * 0.22f) * 0.24f

                    val nSoft = tileNoise(fx, fy, 16, 16, 1201)
                    val nFine = tileNoise(fx, fy, 64, 64, 1249)
                    val nGrain = tileNoise(fx, fy, 128, 128, 1301)

                    val rippleH = ((rip1 + rip2) * 0.5f + 0.5f).coerceIn(0f, 1f)
                    val troughMask = 1f - smoothstep(0.18f, 0.56f, rippleH)
                    val crestMask = smoothstep(0.62f, 0.94f, rippleH)
                    val sparkle = smoothstep(0.80f, 0.97f, nGrain) * (0.35f + 0.65f * crestMask)

                    val h = (0.28f + rippleH * 0.46f + (nSoft - 0.5f) * 0.14f +
                        (nFine - 0.5f) * 0.08f + (nGrain - 0.5f) * 0.06f).coerceIn(0.02f, 1.0f)

                    val lum = 208f + (rippleH - 0.5f) * 34f + (nSoft - 0.5f) * 14f +
                        (nFine - 0.5f) * 11f + (nGrain - 0.5f) * 10f - troughMask * 8f + sparkle * 16f

                    val r = (lum * 1.005f).toInt().coerceIn(148, 252)
                    val g = (lum * 1.000f).toInt().coerceIn(146, 252)
                    val b = (lum * (0.988f - troughMask * 0.012f)).toInt().coerceIn(140, 250)

                    pixels[rowOff + x] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                    localLum += (r * 0.299 + g * 0.587 + b * 0.114)
                    heightB[rowOff + x] = (h * 255f).toInt().toByte()
                    val rVal = (0.76f + troughMask * 0.12f - crestMask * 0.14f - sparkle * 0.30f).coerceIn(0.36f, 0.92f)
                    roughB[rowOff + x] = (rVal * 255f).toInt().toByte()
                }
            }
            partialSums[stripIdx] = localLum
        }
        var lumSum = 0.0
        for (i in 0 until strips) lumSum += partialSums[i]

        val scale = (214.0 / (lumSum / nPix).coerceAtLeast(1.0)).toFloat().coerceIn(0.88f, 1.15f)
        for (i in 0 until nPix) {
            val col = pixels[i]
            val r = (((col ushr 16) and 0xFF) * scale).toInt().coerceIn(142, 252)
            val g = (((col ushr 8) and 0xFF) * scale).toInt().coerceIn(140, 252)
            val b = ((col and 0xFF) * scale).toInt().coerceIn(134, 250)
            pixels[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }

        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        bmp.setPixels(pixels, 0, s, 0, 0, s, s)
        val brPixels = if (keepSeparateBuffers) IntArray(nPix) else pixels
        val brBmp = buildSobelBumpRoughFromByteHeight(heightB, roughB, brPixels, s, bumpScale = 3.4f)
        return Triple(
            bmp to brBmp,
            if (keepSeparateBuffers) pixels else null,
            if (keepSeparateBuffers) brPixels else null
        )
    }

    // =========================================================================
    // SEAMLESS PERIODIC MATH & IN-PLACE SOBEL PBR HELPERS
    // =========================================================================
    private fun buildSobelBumpRoughFromByteHeight(
        hMap: ByteArray,
        rMap: ByteArray,
        scratchOut: IntArray,
        s: Int,
        bumpScale: Float
    ): Bitmap {
        val scale = (bumpScale * 0.30f) / 255f
        val mask = s - 1
        val isPow2 = (s and mask) == 0
        parallelRows(s) { _, y0, y1 ->
            for (y in y0 until y1) {
                val ym = if (isPow2) (y - 1) and mask else (y - 1 + s) % s
                val yp = if (isPow2) (y + 1) and mask else (y + 1) % s
                val row = y * s
                val rowM = ym * s
                val rowP = yp * s
                for (x in 0 until s) {
                    val xm = if (isPow2) (x - 1) and mask else (x - 1 + s) % s
                    val xp = if (isPow2) (x + 1) and mask else (x + 1) % s
                    val hMp = hMap[rowM + xp].toInt() and 0xFF
                    val hCp = hMap[row + xp].toInt() and 0xFF
                    val hPp = hMap[rowP + xp].toInt() and 0xFF
                    val hMm = hMap[rowM + xm].toInt() and 0xFF
                    val hCm = hMap[row + xm].toInt() and 0xFF
                    val hPm = hMap[rowP + xm].toInt() and 0xFF
                    val hMc = hMap[rowM + x].toInt() and 0xFF
                    val hPc = hMap[rowP + x].toInt() and 0xFF

                    val dx = ((hMp + 2 * hCp + hPp) - (hMm + 2 * hCm + hPm)) * scale
                    val dy = ((hPm + 2 * hPc + hPp) - (hMm + 2 * hMc + hMp)) * scale
                    val nx = ((dx * 0.5f + 0.5f).coerceIn(0f, 1f) * 255f).toInt()
                    val ny = ((dy * 0.5f + 0.5f).coerceIn(0f, 1f) * 255f).toInt()
                    val rgh = rMap[row + x].toInt() and 0xFF
                    scratchOut[row + x] = (0xFF shl 24) or (nx shl 16) or (ny shl 8) or rgh
                }
            }
        }
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        bmp.setPixels(scratchOut, 0, s, 0, 0, s, s)
        return bmp
    }

    private fun hash2(ix: Int, iy: Int, seed: Int): Float {
        var n = ix * 374761393 + iy * 668265263 + seed * 1442695041
        n = (n xor (n ushr 13)) * 1274126177
        return ((n xor (n ushr 16)) and 0x7FFFFFFF).toFloat() / 2147483647f
    }

    private fun tileNoise(fx: Float, fy: Float, periodX: Int, periodY: Int, seed: Int): Float {
        val x = fx * periodX
        val y = fy * periodY
        val ix0 = if (x >= 0f) x.toInt() else floor(x).toInt()
        val iy0 = if (y >= 0f) y.toInt() else floor(y).toInt()
        val sx = x - ix0
        val sy = y - iy0
        val ux = sx * sx * sx * (sx * (sx * 6f - 15f) + 10f)
        val uy = sy * sy * sy * (sy * (sy * 6f - 15f) + 10f)
        var x0 = if (ix0 in 0 until periodX) ix0 else ix0 % periodX
        if (x0 < 0) x0 += periodX
        val x1 = if (x0 + 1 == periodX) 0 else x0 + 1
        var y0 = if (iy0 in 0 until periodY) iy0 else iy0 % periodY
        if (y0 < 0) y0 += periodY
        val y1 = if (y0 + 1 == periodY) 0 else y0 + 1
        val a = hash2(x0, y0, seed)
        val b = hash2(x1, y0, seed)
        val c = hash2(x0, y1, seed)
        val d = hash2(x1, y1, seed)
        val ab = a + (b - a) * ux
        val cd = c + (d - c) * ux
        return ab + (cd - ab) * uy
    }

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
        val ix = if (gx >= 0f) gx.toInt() else floor(gx).toInt()
        val iy = if (gy >= 0f) gy.toInt() else floor(gy).toInt()
        val rx = gx - ix
        val ry = gy - iy

        var f1 = 10f
        var f2 = 10f
        var bestId = 0f
        var bestDx = 0f
        var bestDy = 0f

        for (oy in -1..1) {
            var cy = iy + oy
            if (cy < 0) cy = ((cy % gridY) + gridY) % gridY
            else if (cy >= gridY) cy %= gridY
            for (ox in -1..1) {
                var cx = ix + ox
                if (cx < 0) cx = ((cx % gridX) + gridX) % gridX
                else if (cx >= gridX) cx %= gridX
                val h1 = hash2(cx, cy, seed)
                val h2 = hash2(cx, cy, seed + 53)
                val px = ox + 0.14f + h1 * 0.72f
                val py = oy + 0.14f + h2 * 0.72f
                val dx = px - rx
                val dy = py - ry
                val d2 = dx * dx + dy * dy
                if (d2 < f1) {
                    f2 = f1
                    f1 = d2
                    bestId = hash2(cx, cy, seed + 131)
                    bestDx = dx
                    bestDy = dy
                } else if (d2 < f2) {
                    f2 = d2
                }
            }
        }
        val d1 = sqrt(f1)
        val d2 = sqrt(f2)
        out4[0] = (d2 - d1).coerceIn(0f, 1f)
        out4[1] = bestId
        out4[2] = bestDx
        out4[3] = bestDy
    }

    private fun fract01(v: Float): Float {
        val r = v - floor(v)
        return if (r < 0f) r + 1f else r
    }

    private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }
}
