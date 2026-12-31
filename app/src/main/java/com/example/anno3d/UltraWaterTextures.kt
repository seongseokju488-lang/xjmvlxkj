package com.example.anno3d

import android.graphics.Bitmap
import java.lang.ref.SoftReference
import java.util.concurrent.CountDownLatch
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Ultra-Precision 512x512 Seamless Physical Water Texture Synthesizer (OpenGL ES 2.0 safe, A=255).
 *
 * Generates two mathematically seamless, mipmap-ready RGBA8888 data maps in parallel (~35ms):
 * 1. `waterNormalBmp`:
 *    - R, G: Trochoidal multi-directional JONSWAP/Gerstner ocean wave spectrum normal slopes (dH/dx, dH/dz)
 *            derived via 3x3 periodic Scharr filter from a peaked 24-harmonic wave heightfield.
 *    - B:    Normalized wave crest elevation (0 = smooth trough, 1 = sharp peaked crest) for real-time
 *            backlit jade subsurface scattering (SSS) and windward storm whitecaps.
 * 2. `waterOpticsBmp`:
 *    - R:    Primary 2-octave toroidal Voronoi refracted underwater caustic filament network.
 *    - G:    Secondary independent toroidal Voronoi caustic network (counter-scrolled in shader for
 *            organic merging/splitting sunlight caustics with subtle chromatic dispersion).
 *    - B:    Organic lacy sea-foam & frothy bubble cellular web for breaking shoreline surf, river
 *            current rapids, and dissolving foam trails.
 */
object UltraWaterTextures {

    private const val SIZE = 512
    private const val MASK = SIZE - 1
    private const val TWO_PI = (2.0 * PI).toFloat()

    private val waterCacheLock = Object()
    private var cachedWaterPixelsRef: SoftReference<Pair<IntArray, IntArray>>? = null
    private var waterComputing = false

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
                "UltraWaterRowWorker"
            ).apply {
                isDaemon = true
                priority = Thread.NORM_PRIORITY
            }
        }.apply {
            allowCoreThreadTimeOut(true)
        }
    }

    private inline fun parallelRows(totalRows: Int, crossinline block: (yStart: Int, yEnd: Int) -> Unit) {
        val strips = min(8, Runtime.getRuntime().availableProcessors().coerceAtLeast(1))
        if (strips <= 1) {
            block(0, totalRows)
            return
        }
        val rowsPerStrip = (totalRows + strips - 1) / strips
        val latch = CountDownLatch(strips - 1)
        val workerErr = java.util.concurrent.atomic.AtomicReference<Throwable?>(null)
        for (i in 1 until strips) {
            val y0 = i * rowsPerStrip
            val y1 = min(totalRows, y0 + rowsPerStrip)
            rowPool.execute {
                try {
                    if (y0 < y1) block(y0, y1)
                } catch (t: Throwable) {
                    workerErr.compareAndSet(null, t)
                } finally {
                    latch.countDown()
                }
            }
        }
        block(0, min(totalRows, rowsPerStrip))
        latch.await()
        workerErr.get()?.let { throw it }
    }

    private fun hash2(ix: Int, iy: Int, seed: Int): Float {
        var n = ix * 374761393 + iy * 668265263 + seed * 1442695041
        n = (n xor (n ushr 13)) * 1274126177
        n = n xor (n ushr 16)
        return (n and 0x7FFFFFFF).toFloat() / 2147483647.0f
    }

    private fun smoothstep(e0: Float, e1: Float, x: Float): Float {
        val t = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    private fun periodicValueNoise(u: Float, v: Float, period: Int, seed: Int): Float {
        val fx = u * period
        val fy = v * period
        val x0 = floor(fx).toInt()
        val y0 = floor(fy).toInt()
        val tx = fx - x0
        val ty = fy - y0
        val sx = tx * tx * (3f - 2f * tx)
        val sy = ty * ty * (3f - 2f * ty)
        val ix0 = ((x0 % period) + period) % period
        val iy0 = ((y0 % period) + period) % period
        val ix1 = (ix0 + 1) % period
        val iy1 = (iy0 + 1) % period
        val a = hash2(ix0, iy0, seed)
        val b = hash2(ix1, iy0, seed)
        val c = hash2(ix0, iy1, seed)
        val d = hash2(ix1, iy1, seed)
        val ab = a + (b - a) * sx
        val cd = c + (d - c) * sx
        return ab + (cd - ab) * sy
    }

    /**
     * Fast toroidal Voronoi edge metric (d2 - d1) on a seamless [0, 1)^2 domain.
     * Returns small values (~0.0) right along bright cell filament boundaries and larger values (~0.5) inside cells.
     */
    private class ToroidalVoronoiGrid(val cells: Int, seed: Int, jitter: Float = 0.82f) {
        val px = FloatArray(cells * cells)
        val py = FloatArray(cells * cells)

        init {
            val offset = (1f - jitter) * 0.5f
            for (cy in 0 until cells) {
                for (cx in 0 until cells) {
                    val idx = cy * cells + cx
                    px[idx] = cx + offset + hash2(cx, cy, seed) * jitter
                    py[idx] = cy + offset + hash2(cx, cy, seed + 97) * jitter
                }
            }
        }

        fun edgeDist(u: Float, v: Float): Float {
            val gx = u * cells
            val gy = v * cells
            val ix = floor(gx).toInt()
            val iy = floor(gy).toInt()
            var d1 = 99f
            var d2 = 99f
            for (dy in -1..1) {
                val ny = iy + dy
                val wy = ((ny % cells) + cells) % cells
                val shiftY = (ny - wy).toFloat()
                val rowOff = wy * cells
                for (dx in -1..1) {
                    val nx = ix + dx
                    val wx = ((nx % cells) + cells) % cells
                    val shiftX = (nx - wx).toFloat()
                    val idx = rowOff + wx
                    val rx = (px[idx] + shiftX) - gx
                    val ry = (py[idx] + shiftY) - gy
                    val distSq = rx * rx + ry * ry
                    if (distSq < d1) {
                        d2 = d1
                        d1 = distSq
                    } else if (distSq < d2) {
                        d2 = distSq
                    }
                }
            }
            return sqrt(d2) - sqrt(d1)
        }
    }

    /**
     * Generates the paired 512x512 seamless physical water textures:
     * `first` = waterNormalBmp (RG = wave slopes, B = crest height, A = 255)
     * `second` = waterOpticsBmp (R = caustic web A, G = caustic web B, B = lacy bubble foam, A = 255)
     */
    private fun waterPixelsToBitmaps(normalPixels: IntArray, opticsPixels: IntArray): Pair<Bitmap, Bitmap> {
        val waterNormalBmp = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        waterNormalBmp.setPixels(normalPixels, 0, SIZE, 0, 0, SIZE, SIZE)
        val waterOpticsBmp = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        waterOpticsBmp.setPixels(opticsPixels, 0, SIZE, 0, 0, SIZE, SIZE)
        return waterNormalBmp to waterOpticsBmp
    }

    fun createUltraWaterPbr512(): Pair<Bitmap, Bitmap> {
        synchronized(waterCacheLock) {
            while (waterComputing) {
                try {
                    waterCacheLock.wait()
                } catch (_: InterruptedException) {
                    break
                }
            }
            cachedWaterPixelsRef?.get()?.let { (normalPx, opticsPx) ->
                return waterPixelsToBitmaps(normalPx, opticsPx)
            }
            waterComputing = true
        }
        return try {
            val (normalPx, opticsPx) = buildUltraWaterPixels512()
            synchronized(waterCacheLock) {
                if (Runtime.getRuntime().maxMemory() >= 384L * 1024L * 1024L) {
                    cachedWaterPixelsRef = SoftReference(normalPx to opticsPx)
                }
                waterComputing = false
                waterCacheLock.notifyAll()
            }
            waterPixelsToBitmaps(normalPx, opticsPx)
        } catch (t: Throwable) {
            synchronized(waterCacheLock) {
                waterComputing = false
                waterCacheLock.notifyAll()
            }
            throw t
        }
    }

    private fun buildUltraWaterPixels512(): Pair<IntArray, IntArray> {
        val n = SIZE
        val invN = 1f / n

        // ---------------------------------------------------------------------
        // 1. MULTI-DIRECTIONAL TROCHOIDAL WAVE SPECTRUM HEIGHTFIELD + NORMALS
        // ---------------------------------------------------------------------
        // 24 exact integer-periodic wave harmonics spanning macro swells, cross-chop & capillary wavelets
        val waveKx = intArrayOf(
            1, 2, -1, 2, 3, -2, 3, -3,
            4, -4, 5, -3, 6, -5, 7, -6,
            9, -8, 11, -10, 14, -13, 18, -17
        )
        val waveKz = intArrayOf(
            2, 1, 3, -2, 2, 4, -3, -2,
            5, 3, -4, 6, 3, -6, -5, 7,
            6, -9, -8, 11, 9, -12, -13, 15
        )
        val waveAmp = floatArrayOf(
            0.240f, 0.200f, 0.170f, 0.145f, 0.125f, 0.105f, 0.092f, 0.082f,
            0.068f, 0.060f, 0.052f, 0.046f, 0.039f, 0.034f, 0.029f, 0.025f,
            0.020f, 0.017f, 0.014f, 0.012f, 0.0095f, 0.0080f, 0.0062f, 0.0052f
        )
        val wavePhase = floatArrayOf(
            0.31f, 1.84f, 4.12f, 2.57f, 5.19f, 0.94f, 3.66f, 1.28f,
            4.83f, 2.11f, 5.74f, 0.49f, 3.22f, 1.65f, 4.41f, 2.93f,
            0.77f, 3.88f, 5.42f, 1.54f, 2.71f, 4.95f, 0.62f, 3.19f
        )
        val waveCount = waveKx.size

        // Precompute exact per-row & per-column trig tables to eliminate inner-loop sin/cos overhead
        val cosX = Array(waveCount) { w ->
            FloatArray(n) { x -> cos(TWO_PI * waveKx[w] * x * invN + wavePhase[w]) }
        }
        val sinX = Array(waveCount) { w ->
            FloatArray(n) { x -> sin(TWO_PI * waveKx[w] * x * invN + wavePhase[w]) }
        }
        val cosZ = Array(waveCount) { w ->
            FloatArray(n) { z -> cos(TWO_PI * waveKz[w] * z * invN) }
        }
        val sinZ = Array(waveCount) { w ->
            FloatArray(n) { z -> sin(TWO_PI * waveKz[w] * z * invN) }
        }

        val heightField = FloatArray(n * n)
        parallelRows(n) { y0, y1 ->
            for (y in y0 until y1) {
                val rowOff = y * n
                for (x in 0 until n) {
                    var h = 0f
                    var wIdx = 0
                    while (wIdx < waveCount) {
                        val c = cosX[wIdx][x] * cosZ[wIdx][y] - sinX[wIdx][x] * sinZ[wIdx][y]
                        val s = sinX[wIdx][x] * cosZ[wIdx][y] + cosX[wIdx][x] * sinZ[wIdx][y]
                        // Trochoidal crest sharpening: real water waves have sharper peaks and broader troughs!
                        // sin(theta + 0.28 * cos(theta)) ≈ s + 0.28 * c * c - 0.14
                        val troch = s + 0.26f * (c * c - 0.5f)
                        h += troch * waveAmp[wIdx]
                        wIdx++
                    }
                    // Add subtle organic cross-capillary turbulence so swells never look synthetic
                    val u = x * invN
                    val v = y * invN
                    val microCap = (periodicValueNoise(u, v, 32, 701) - 0.5f) * 0.048f +
                        (periodicValueNoise(u, v, 64, 919) - 0.5f) * 0.024f
                    heightField[rowOff + x] = h + microCap
                }
            }
        }

        // Normalize height range for B channel (wave crest mask) and compute periodic 3x3 Scharr normals
        var hMin = Float.POSITIVE_INFINITY
        var hMax = Float.NEGATIVE_INFINITY
        for (i in heightField.indices) {
            val v = heightField[i]
            if (v < hMin) hMin = v
            if (v > hMax) hMax = v
        }
        val hInvSpan = 1f / max(hMax - hMin, 1e-4f)

        val normalPixels = IntArray(n * n)
        val normalGain = 3.85f
        parallelRows(n) { y0, y1 ->
            for (y in y0 until y1) {
                val ym = (y - 1) and MASK
                val yp = (y + 1) and MASK
                val rowM = ym * n
                val rowC = y * n
                val rowP = yp * n
                for (x in 0 until n) {
                    val xm = (x - 1) and MASK
                    val xp = (x + 1) and MASK
                    // 3x3 Periodic Scharr derivative kernel (isotropically accurate slopes, zero grid bias!)
                    val dx = (
                        3f * heightField[rowM + xp] + 10f * heightField[rowC + xp] + 3f * heightField[rowP + xp] -
                        3f * heightField[rowM + xm] - 10f * heightField[rowC + xm] - 3f * heightField[rowP + xm]
                    ) * (1f / 32f)
                    val dz = (
                        3f * heightField[rowP + xm] + 10f * heightField[rowP + x] + 3f * heightField[rowP + xp] -
                        3f * heightField[rowM + xm] - 10f * heightField[rowM + x] - 3f * heightField[rowM + xp]
                    ) * (1f / 32f)

                    val nx = (-dx * normalGain).coerceIn(-1f, 1f)
                    val nz = (-dz * normalGain).coerceIn(-1f, 1f)
                    val crest = ((heightField[rowC + x] - hMin) * hInvSpan).coerceIn(0f, 1f)

                    val r = ((nx * 0.5f + 0.5f) * 255f).toInt().coerceIn(0, 255)
                    val g = ((nz * 0.5f + 0.5f) * 255f).toInt().coerceIn(0, 255)
                    val b = (crest * 255f).toInt().coerceIn(0, 255)
                    normalPixels[rowC + x] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                }
            }
        }

        // ---------------------------------------------------------------------
        // 2. DUAL-OCTAVE VORONOI CAUSTICS + ORGANIC LACY SEA-FOAM BUBBLE MASK
        // ---------------------------------------------------------------------
        val caustA1 = ToroidalVoronoiGrid(cells = 9, seed = 101, jitter = 0.84f)
        val caustA2 = ToroidalVoronoiGrid(cells = 17, seed = 211, jitter = 0.80f)
        val caustB1 = ToroidalVoronoiGrid(cells = 12, seed = 337, jitter = 0.84f)
        val caustB2 = ToroidalVoronoiGrid(cells = 22, seed = 463, jitter = 0.80f)
        val foamWeb1 = ToroidalVoronoiGrid(cells = 18, seed = 613, jitter = 0.86f)
        val foamWeb2 = ToroidalVoronoiGrid(cells = 36, seed = 827, jitter = 0.82f)

        val opticsPixels = IntArray(n * n)
        parallelRows(n) { y0, y1 ->
            for (y in y0 until y1) {
                val v = y * invN
                val rowOff = y * n
                for (x in 0 until n) {
                    val u = x * invN
                    // Subtle organic domain warp so caustic webs curve like refracted light on sand
                    val wx = (periodicValueNoise(u, v, 8, 1201) - 0.5f) * 0.042f
                    val wy = (periodicValueNoise(u, v, 8, 1307) - 0.5f) * 0.042f
                    val wu = (u + wx + 1f) % 1f
                    val wv = (v + wy + 1f) % 1f

                    // Primary optical caustic filament web (bright thin ribbons, dark calm interiors)
                    val eA1 = caustA1.edgeDist(wu, wv)
                    val eA2 = caustA2.edgeDist(wu, wv)
                    val cA1 = (1f - smoothstep(0.0f, 0.26f, eA1)).pow(2.35f)
                    val cA2 = (1f - smoothstep(0.0f, 0.28f, eA2)).pow(2.20f)
                    val causticA = (cA1 * 0.72f + cA2 * 0.45f + cA1 * cA2 * 0.55f).coerceIn(0f, 1f)

                    // Secondary independent caustic web for counter-propagating animated shimmer
                    val eB1 = caustB1.edgeDist(wu, wv)
                    val eB2 = caustB2.edgeDist(wu, wv)
                    val cB1 = (1f - smoothstep(0.0f, 0.26f, eB1)).pow(2.35f)
                    val cB2 = (1f - smoothstep(0.0f, 0.28f, eB2)).pow(2.20f)
                    val causticB = (cB1 * 0.72f + cB2 * 0.45f + cB1 * cB2 * 0.55f).coerceIn(0f, 1f)

                    // Lacy sea-foam & frothy bubble cellular web (interconnected bubble filaments + wispy clouds)
                    val f1 = 1f - smoothstep(0.0f, 0.22f, foamWeb1.edgeDist(wu, wv))
                    val f2 = 1f - smoothstep(0.0f, 0.26f, foamWeb2.edgeDist(u, v))
                    val wisp = periodicValueNoise(u, v, 10, 1543) * 0.55f +
                        periodicValueNoise(u, v, 24, 1777) * 0.30f +
                        periodicValueNoise(u, v, 48, 1993) * 0.15f
                    val foamLace = (
                        f1 * 0.46f +
                        f2 * 0.28f +
                        wisp * 0.42f +
                        (f1 * wisp) * 0.34f - 0.16f
                    ).coerceIn(0f, 1f)

                    val r = (causticA * 255f).toInt().coerceIn(0, 255)
                    val g = (causticB * 255f).toInt().coerceIn(0, 255)
                    val b = (foamLace * 255f).toInt().coerceIn(0, 255)
                    opticsPixels[rowOff + x] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                }
            }
        }

        return normalPixels to opticsPixels
    }
}
