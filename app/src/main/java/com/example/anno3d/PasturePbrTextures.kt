package com.example.anno3d

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import java.nio.ByteBuffer
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Ultra-precision procedural PBR texture generators exclusively for the Anno 1800 Sheep Pastures:
 *  - PASTURE_GROUND (1024x1024): Seamless lush grazing turf, clover rosettes, wildflowers, humus & hay wisps
 *  - PASTURE_GRASS  (1024x1024): Straight-RGBA 3D alpha-cutout swaying meadow grass, clover & daisy tufts
 *  - PASTURE_TIMBER (512x512):   Weathered split-oak pasture barn & fence planks with knots, grain & moss
 *  - SHEEP_WOOL     (1024x1024): Curly lanolin sheep fleece + Suffolk dark-velvet face, glossy eyes, ears & hooves
 */
internal object PasturePbrTextures {

    /**
     * 1024x1024 seamless ultra-precision pasture meadow turf bed.
     * Tiles cleanly across every pasture (~3,276 x 2,867 effective px per pasture!) with rich short-grazed
     * grass blades, 3-leaf white clover clusters, tiny English daisies/buttercups, subtle loam soil & hay wisps.
     */
    fun createPastureGround1024(seed: Int): Bitmap {
        val s = 1024
        val sf = s.toFloat()
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = FastRng(seed)

        // Rich damp meadow humus & grazed sward base
        c.drawColor(Color.rgb(74, 92, 40))

        fun drawWrappedOval(cx: Float, cy: Float, rx: Float, ry: Float) {
            for (ox in floatArrayOf(-sf, 0f, sf)) {
                for (oy in floatArrayOf(-sf, 0f, sf)) {
                    val x = cx + ox; val y = cy + oy
                    if (x + rx >= 0f && x - rx <= sf && y + ry >= 0f && y - ry <= sf) {
                        c.drawOval(RectF(x - rx, y - ry, x + rx, y + ry), p)
                    }
                }
            }
        }

        fun drawWrappedLine(x0: Float, y0: Float, x1: Float, y1: Float) {
            for (ox in floatArrayOf(-sf, 0f, sf)) {
                for (oy in floatArrayOf(-sf, 0f, sf)) {
                    val ax = x0 + ox; val ay = y0 + oy; val bx = x1 + ox; val by = y1 + oy
                    if ((ax >= -24f && ax <= sf + 24f && ay >= -24f && ay <= sf + 24f) ||
                        (bx >= -24f && bx <= sf + 24f && by >= -24f && by <= sf + 24f)
                    ) {
                        c.drawLine(ax, ay, bx, by, p)
                    }
                }
            }
        }

        // Layer 1: Soft organic pasture sward mottling (sunlit clover growth, deep damp moss, subtle trodden loam)
        p.style = Paint.Style.FILL
        for (i in 0 until 420) {
            val cx = rng.nextFloat() * sf
            val cy = rng.nextFloat() * sf
            val rx = 18f + rng.nextFloat() * 58f
            val ry = 14f + rng.nextFloat() * 48f
            p.color = when (rng.nextInt(5)) {
                0 -> Color.argb(46, 56, 74, 28)   // deep cool meadow shade
                1 -> Color.argb(42, 102, 126, 50) // sunlit fresh ryegrass
                2 -> Color.argb(38, 86, 108, 42)  // lush mid-green sward
                3 -> Color.argb(34, 94, 82, 52)   // subtle warm pasture earth peeking through
                else -> Color.argb(38, 118, 134, 58) // golden-olive clover patch
            }
            drawWrappedOval(cx, cy, rx, ry)
        }

        // Layer 2: Micro-textured dark humus soil crumbs & fine pebble grain beneath the grass roots
        for (i in 0 until 2400) {
            val x = rng.nextFloat() * sf
            val y = rng.nextFloat() * sf
            val rx = 1.6f + rng.nextFloat() * 4.2f
            val ry = 1.2f + rng.nextFloat() * 3.4f
            p.color = when (rng.nextInt(4)) {
                0 -> Color.argb(72, 46, 56, 22)
                1 -> Color.argb(62, 72, 60, 38)
                2 -> Color.argb(56, 98, 88, 56)
                else -> Color.argb(60, 52, 68, 26)
            }
            drawWrappedOval(x, y, rx, ry)
        }

        // Layer 3: 15,000+ crisp short-grazed pasture grass blades in 3 depth/lighting passes
        p.style = Paint.Style.STROKE
        p.strokeCap = Paint.Cap.ROUND

        // 3a. Deep root-shadow blades
        val darkGrass = intArrayOf(
            Color.rgb(46, 66, 24), Color.rgb(54, 74, 28), Color.rgb(60, 82, 32), Color.rgb(42, 58, 22)
        )
        for (i in 0 until 5200) {
            val x = rng.nextFloat() * sf
            val y = rng.nextFloat() * sf
            val ang = rng.nextFloat() * 6.2831853f
            val len = 7f + rng.nextFloat() * 14f
            p.color = darkGrass[rng.nextInt(darkGrass.size)]
            p.strokeWidth = 1.15f + rng.nextFloat() * 1.15f
            drawWrappedLine(x, y, x + cos(ang) * len, y + sin(ang) * len)
        }

        // 3b. Lush mid-canopy grazed fescue & ryegrass blades
        val midGrass = intArrayOf(
            Color.rgb(74, 102, 38), Color.rgb(86, 114, 44), Color.rgb(68, 94, 34),
            Color.rgb(94, 122, 48), Color.rgb(78, 106, 40)
        )
        for (i in 0 until 6600) {
            val x = rng.nextFloat() * sf
            val y = rng.nextFloat() * sf
            val ang = rng.nextFloat() * 6.2831853f
            val len = 6f + rng.nextFloat() * 13f
            val dx = cos(ang) * len
            val dy = sin(ang) * len
            val bend = (rng.nextFloat() - 0.5f) * 3.5f
            p.color = midGrass[rng.nextInt(midGrass.size)]
            p.strokeWidth = 0.90f + rng.nextFloat() * 0.95f
            drawWrappedLine(x, y, x + dx * 0.55f - dy * 0.12f * bend, y + dy * 0.55f + dx * 0.12f * bend)
            drawWrappedLine(x + dx * 0.55f - dy * 0.12f * bend, y + dy * 0.55f + dx * 0.12f * bend, x + dx, y + dy)
        }

        // 3c. Sunlit chartreuse-olive blade tips catching golden afternoon sunlight
        val tipGrass = intArrayOf(
            Color.rgb(114, 142, 58), Color.rgb(126, 152, 66), Color.rgb(104, 134, 52), Color.rgb(138, 158, 72)
        )
        for (i in 0 until 3800) {
            val x = rng.nextFloat() * sf
            val y = rng.nextFloat() * sf
            val ang = rng.nextFloat() * 6.2831853f
            val len = 5f + rng.nextFloat() * 10f
            p.color = tipGrass[rng.nextInt(tipGrass.size)]
            p.strokeWidth = 0.72f + rng.nextFloat() * 0.72f
            drawWrappedLine(x, y, x + cos(ang) * len, y + sin(ang) * len)
        }

        // Layer 4: Botanical 3-leaf white clover rosettes with pale leaf chevrons (420 clusters)
        p.style = Paint.Style.FILL
        val cloverGreens = intArrayOf(
            Color.rgb(64, 96, 36), Color.rgb(74, 108, 42), Color.rgb(58, 88, 32)
        )
        for (i in 0 until 420) {
            val cx = rng.nextFloat() * sf
            val cy = rng.nextFloat() * sf
            val baseAng = rng.nextFloat() * 6.2831853f
            val r = 2.6f + rng.nextFloat() * 2.4f
            val leafCol = cloverGreens[rng.nextInt(cloverGreens.size)]
            for (k in 0 until 3) {
                val a = baseAng + k * 2.094395f
                val lx = cx + cos(a) * r * 1.15f
                val ly = cy + sin(a) * r * 1.15f
                p.color = leafCol
                drawWrappedOval(lx, ly, r, r * 0.88f)
                // Delicate pale clover chevron highlight
                p.color = Color.argb(125, 164, 192, 118)
                drawWrappedOval(lx - cos(a) * r * 0.22f, ly - sin(a) * r * 0.22f, r * 0.42f, r * 0.34f)
            }
        }

        // Layer 5: Scattered dry fallen golden hay wisps (harmonizing with hay troughs)
        p.style = Paint.Style.STROKE
        val hayTones = intArrayOf(
            Color.argb(175, 198, 168, 86), Color.argb(165, 174, 144, 68), Color.argb(150, 214, 186, 104)
        )
        for (i in 0 until 260) {
            val x = rng.nextFloat() * sf
            val y = rng.nextFloat() * sf
            val ang = rng.nextFloat() * 6.2831853f
            val len = 8f + rng.nextFloat() * 18f
            p.color = hayTones[rng.nextInt(hayTones.size)]
            p.strokeWidth = 0.85f + rng.nextFloat() * 0.75f
            drawWrappedLine(x, y, x + cos(ang) * len, y + sin(ang) * len)
        }

        // Layer 6: Tiny crisp English meadow daisies & golden buttercups (180 delicate florets)
        p.style = Paint.Style.FILL
        for (i in 0 until 180) {
            val fx = rng.nextFloat() * sf
            val fy = rng.nextFloat() * sf
            val isDaisy = rng.nextFloat() < 0.68f
            val fr = 1.9f + rng.nextFloat() * 1.8f
            if (isDaisy) {
                p.color = Color.argb(225, 244, 242, 232)
                for (k in 0 until 6) {
                    val a = k * 1.0472f + rng.nextFloat() * 0.2f
                    drawWrappedOval(fx + cos(a) * fr * 1.05f, fy + sin(a) * fr * 1.05f, fr * 0.62f, fr * 0.48f)
                }
                p.color = Color.rgb(234, 196, 54)
                drawWrappedOval(fx, fy, fr * 0.58f, fr * 0.58f)
            } else {
                p.color = Color.argb(230, 242, 206, 58)
                for (k in 0 until 5) {
                    val a = k * 1.2566f
                    drawWrappedOval(fx + cos(a) * fr * 0.85f, fy + sin(a) * fr * 0.85f, fr * 0.62f, fr * 0.56f)
                }
                p.color = Color.rgb(198, 148, 28)
                drawWrappedOval(fx, fy, fr * 0.40f, fr * 0.40f)
            }
        }

        return bmp
    }

    /**
     * 1024x1024 straight-RGBA 3D alpha-cutout pasture meadow grass, clover & wildflower tuft curtain.
     * Pre-bleeds RGB background + 4-pass edge dilation so mipmaps stay razor-crisp with zero dark halos!
     */
    fun createPastureGrassAlpha1024(seed: Int): Pair<Bitmap, ByteBuffer> {
        val s = 1024
        val sf = s.toFloat()
        val rgbBmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val maskBmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val rc = Canvas(rgbBmp)
        val mc = Canvas(maskBmp)
        val rp = Paint(Paint.ANTI_ALIAS_FLAG)
        val mp = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = FastRng(seed)

        // Pre-bleed transparent pixels with lush botanical meadow green
        rc.drawColor(Color.rgb(74, 102, 38))
        mc.drawColor(Color.BLACK)
        rp.strokeCap = Paint.Cap.ROUND
        mp.strokeCap = Paint.Cap.ROUND
        mp.color = Color.WHITE

        fun drawTaperedBlade(
            rootX: Float, height: Float, leanX: Float, baseW: Float,
            baseCol: Int, tipCol: Int, hasMidrib: Boolean
        ) {
            val ctrlX = rootX + leanX * 0.36f
            val ctrlY = sf - height * 0.58f
            val tipX = rootX + leanX
            val tipY = sf - height

            for (ox in floatArrayOf(-sf, 0f, sf)) {
                val rx = rootX + ox
                val cx = ctrlX + ox
                val tx = tipX + ox
                if (rx < -140f && tx < -140f) continue
                if (rx > sf + 140f && tx > sf + 140f) continue

                val bladePath = Path().apply {
                    moveTo(rx - baseW, sf + 10f)
                    quadTo(cx - baseW * 0.52f, ctrlY, tx, tipY)
                    quadTo(cx + baseW * 0.52f, ctrlY, rx + baseW, sf + 10f)
                    close()
                }
                rp.style = Paint.Style.FILL
                rp.shader = LinearGradient(
                    rx, sf, tx, tipY,
                    baseCol, tipCol, Shader.TileMode.CLAMP
                )
                rc.drawPath(bladePath, rp)
                rp.shader = null

                if (hasMidrib) {
                    val veinPath = Path().apply {
                        moveTo(rx, sf + 4f)
                        quadTo(cx, ctrlY, tx, tipY)
                    }
                    rp.style = Paint.Style.STROKE
                    rp.color = Color.argb(95, 162, 192, 92)
                    rp.strokeWidth = max(1.1f, baseW * 0.22f)
                    rc.drawPath(veinPath, rp)
                }

                mp.style = Paint.Style.FILL
                mc.drawPath(bladePath, mp)
            }
        }

        fun drawWrappedClover(stemX: Float, stemH: Float, leanX: Float, leafR: Float, leafCol: Int) {
            val tipX = stemX + leanX
            val tipY = sf - stemH
            val ctrlX = stemX + leanX * 0.42f
            val ctrlY = sf - stemH * 0.55f
            for (ox in floatArrayOf(-sf, 0f, sf)) {
                val sx = stemX + ox; val tx = tipX + ox; val cx = ctrlX + ox
                if (tx < -80f || tx > sf + 80f) continue
                val stemPath = Path().apply {
                    moveTo(sx, sf + 8f)
                    quadTo(cx, ctrlY, tx, tipY)
                }
                rp.style = Paint.Style.STROKE; rp.color = Color.rgb(62, 90, 34); rp.strokeWidth = 3.8f
                mp.style = Paint.Style.STROKE; mp.strokeWidth = 4.0f
                rc.drawPath(stemPath, rp); mc.drawPath(stemPath, mp)

                rp.style = Paint.Style.FILL; mp.style = Paint.Style.FILL
                val baseAng = -1.57f + (rng.nextFloat() - 0.5f) * 0.6f
                for (k in 0 until 3) {
                    val a = baseAng + (k - 1) * 1.15f
                    val lx = tx + cos(a) * leafR * 1.05f
                    val ly = tipY + sin(a) * leafR * 0.85f
                    rp.color = leafCol
                    rc.drawOval(RectF(lx - leafR, ly - leafR * 0.78f, lx + leafR, ly + leafR * 0.78f), rp)
                    mc.drawOval(RectF(lx - leafR, ly - leafR * 0.78f, lx + leafR, ly + leafR * 0.78f), mp)
                    rp.color = Color.argb(120, 178, 206, 128)
                    rc.drawOval(RectF(lx - leafR * 0.42f, ly - leafR * 0.30f, lx + leafR * 0.42f, ly + leafR * 0.30f), rp)
                }
            }
        }

        fun drawWrappedWildflower(stemX: Float, stemH: Float, leanX: Float, radius: Float, isDaisy: Boolean) {
            val tipX = stemX + leanX
            val tipY = sf - stemH
            val ctrlX = stemX + leanX * 0.40f
            val ctrlY = sf - stemH * 0.55f
            for (ox in floatArrayOf(-sf, 0f, sf)) {
                val sx = stemX + ox; val tx = tipX + ox; val cx = ctrlX + ox
                if (tx < -60f || tx > sf + 60f) continue
                val stemPath = Path().apply {
                    moveTo(sx, sf + 8f)
                    quadTo(cx, ctrlY, tx, tipY)
                }
                rp.style = Paint.Style.STROKE; rp.color = Color.rgb(66, 94, 34); rp.strokeWidth = 3.2f
                mp.style = Paint.Style.STROKE; mp.strokeWidth = 3.4f
                rc.drawPath(stemPath, rp); mc.drawPath(stemPath, mp)

                rp.style = Paint.Style.FILL; mp.style = Paint.Style.FILL
                val petals = if (isDaisy) 7 else 5
                rp.color = if (isDaisy) Color.rgb(248, 246, 236) else Color.rgb(246, 208, 52)
                for (k in 0 until petals) {
                    val a = (k.toFloat() / petals) * 6.2831853f
                    val px = tx + cos(a) * radius * 0.72f
                    val py = tipY + sin(a) * radius * 0.58f
                    rc.drawCircle(px, py, radius * 0.44f, rp)
                    mc.drawCircle(px, py, radius * 0.44f, mp)
                }
                rp.color = if (isDaisy) Color.rgb(236, 194, 48) else Color.rgb(208, 154, 24)
                rc.drawCircle(tx, tipY, radius * 0.36f, rp)
                mc.drawCircle(tx, tipY, radius * 0.36f, mp)
            }
        }

        val darkRoots = intArrayOf(
            Color.rgb(54, 80, 28), Color.rgb(62, 88, 32), Color.rgb(68, 96, 36)
        )
        val midBlades = intArrayOf(
            Color.rgb(74, 106, 40), Color.rgb(86, 118, 46), Color.rgb(96, 126, 50)
        )
        val sunlitTips = intArrayOf(
            Color.rgb(116, 148, 58), Color.rgb(130, 160, 66), Color.rgb(142, 168, 74), Color.rgb(106, 138, 52)
        )

        // 1. Organic separated meadow grass tufts (4 distinct natural clump zones so short X-cards never clip edges or draw base bars!)
        val clumpCenters = floatArrayOf(132f, 384f, 640f, 892f)
        for (cIdx in clumpCenters.indices) {
            val cx = clumpCenters[cIdx]
            // Airy short basal blades centered strictly inside the clump (zero solid horizontal foot bar!)
            for (b in 0 until 14) {
                val fan = (b.toFloat() / 13f) * 2f - 1f
                val rx = cx + fan * (34f + rng.nextFloat() * 22f)
                val h = 180f + (1f - abs(fan) * 0.45f) * (160f + rng.nextFloat() * 140f)
                val lean = fan * (44f + rng.nextFloat() * 48f)
                drawTaperedBlade(
                    rx, h, lean, 4.6f + rng.nextFloat() * 3.4f,
                    darkRoots[rng.nextInt(darkRoots.size)],
                    midBlades[rng.nextInt(midBlades.size)],
                    hasMidrib = false
                )
            }
            // Hero arching fescue & ryegrass blades fanning organically from each clump
            val blades = 22
            for (b in 0 until blades) {
                val fan = (b.toFloat() / (blades - 1)) * 2f - 1f
                val rx = cx + fan * (38f + rng.nextFloat() * 26f)
                val h = 340f + (1f - abs(fan) * 0.42f) * (260f + rng.nextFloat() * 240f)
                val lean = fan * (62f + rng.nextFloat() * 72f) + (rng.nextFloat() - 0.5f) * 24f
                drawTaperedBlade(
                    rx, h, lean, 4.4f + rng.nextFloat() * 3.4f,
                    darkRoots[rng.nextInt(darkRoots.size)],
                    sunlitTips[rng.nextInt(sunlitTips.size)],
                    hasMidrib = (b % 2 == 0)
                )
            }
            // Crisp 3-leaf white clover sprigs nestled inside each clump
            val cloverLeafCols = intArrayOf(
                Color.rgb(68, 102, 38), Color.rgb(80, 114, 46), Color.rgb(62, 94, 34)
            )
            for (k in 0 until 5) {
                val stemX = cx + (rng.nextFloat() - 0.5f) * 110f
                val h = 210f + rng.nextFloat() * 230f
                val lean = (rng.nextFloat() - 0.5f) * 70f
                drawWrappedClover(stemX, h, lean, 12f + rng.nextFloat() * 6f, cloverLeafCols[rng.nextInt(cloverLeafCols.size)])
            }
            // Delicate meadow daisies & yellow buttercups peeking gracefully above the clump
            for (f in 0 until 3) {
                val fx = cx + (rng.nextFloat() - 0.5f) * 105f
                val h = 360f + rng.nextFloat() * 310f
                val lean = (rng.nextFloat() - 0.5f) * 80f
                drawWrappedWildflower(fx, h, lean, 11f + rng.nextFloat() * 5f, isDaisy = ((cIdx + f) % 3 != 0))
            }
        }

        // Pack pure straight-RGBA with 4-pass RGB dilation so alpha-cutout edges never bleed dark fringes
        val rgbPx = IntArray(s * s)
        val maskPx = IntArray(s * s)
        rgbBmp.getPixels(rgbPx, 0, s, 0, 0, s, s)
        maskBmp.getPixels(maskPx, 0, s, 0, 0, s, s)
        maskBmp.recycle()

        val alphaArr = IntArray(s * s) { (maskPx[it] shr 16) and 0xFF }
        val valid = BooleanArray(s * s) { alphaArr[it] > 28 }
        var curRgb = rgbPx.copyOf()
        var curValid = valid.copyOf()
        val nextRgb = curRgb.copyOf()
        val nextValid = curValid.copyOf()
        val dxN = intArrayOf(-1, 1, 0, 0, -1, 1, -1, 1)
        val dyN = intArrayOf(0, 0, -1, 1, -1, -1, 1, 1)

        for (pass in 0 until 4) {
            for (y in 0 until s) {
                val row = y * s
                for (x in 0 until s) {
                    val idx = row + x
                    if (curValid[idx]) continue
                    var sr = 0; var sg = 0; var sb = 0; var cnt = 0
                    for (k in 0 until 8) {
                        val nx = (x + dxN[k] + s) % s
                        val ny = (y + dyN[k]).coerceIn(0, s - 1)
                        val nIdx = ny * s + nx
                        if (curValid[nIdx]) {
                            val col = curRgb[nIdx]
                            sr += (col shr 16) and 0xFF
                            sg += (col shr 8) and 0xFF
                            sb += col and 0xFF
                            cnt++
                        }
                    }
                    if (cnt > 0) {
                        nextRgb[idx] = Color.rgb(sr / cnt, sg / cnt, sb / cnt)
                        nextValid[idx] = true
                    }
                }
            }
            System.arraycopy(nextRgb, 0, curRgb, 0, curRgb.size)
            System.arraycopy(nextValid, 0, curValid, 0, curValid.size)
        }

        val buf = ByteBuffer.allocateDirect(s * s * 4)
        for (i in curRgb.indices) {
            val col = curRgb[i]
            buf.put(((col shr 16) and 0xFF).toByte())
            buf.put(((col shr 8) and 0xFF).toByte())
            buf.put((col and 0xFF).toByte())
            buf.put(alphaArr[i].toByte())
        }
        buf.position(0)
        rgbBmp.setPixels(curRgb, 0, s, 0, 0, s, s)
        return Pair(rgbBmp, buf)
    }

    /**
     * 512x512 ultra-detailed weathered split-oak pasture barn & fence timber PBR.
     * Dedicated strictly to pastures so village house TIMBER_DARK / TIMBER_BARN stay 100% locked!
     */
    fun createPastureTimber512(seed: Int): Bitmap {
        val s = 512
        val sf = s.toFloat()
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = FastRng(seed)

        c.drawColor(Color.rgb(108, 82, 56))

        val planks = 10
        val ph = sf / planks
        for (i in 0 until planks) {
            val y0 = i * ph
            val y1 = y0 + ph
            val tone = ((rng.nextFloat() - 0.5f) * 28f).toInt()
            val rBase = (116 + tone).coerceIn(68, 158)
            val gBase = (88 + (tone * 0.82f).toInt()).coerceIn(50, 126)
            val bBase = (60 + (tone * 0.65f).toInt()).coerceIn(34, 92)

            // Plank face with subtle sunlit upper bevel & weathered lower shadow
            p.style = Paint.Style.FILL
            p.shader = LinearGradient(
                0f, y0, 0f, y1,
                intArrayOf(
                    Color.rgb(min(255, rBase + 16), min(255, gBase + 13), min(255, bBase + 10)),
                    Color.rgb(rBase, gBase, bBase),
                    Color.rgb(max(0, rBase - 14), max(0, gBase - 12), max(0, bBase - 10))
                ),
                floatArrayOf(0.06f, 0.52f, 0.94f),
                Shader.TileMode.CLAMP
            )
            c.drawRect(0f, y0 + 2.2f, sf, y1 - 1.2f, p)
            p.shader = null

            // Rich swirling oak grain fibers along the plank (horizontally seamless)
            p.style = Paint.Style.STROKE
            val knotX = rng.nextFloat() * sf
            val knotY = y0 + ph * (0.28f + rng.nextFloat() * 0.44f)
            val hasKnot = rng.nextFloat() < 0.72f
            val grainCount = 18
            for (g in 0 until grainCount) {
                val baseGy = y0 + 4f + (g.toFloat() / grainCount) * (ph - 7f)
                val darkGrain = (g % 3 != 0)
                p.color = if (darkGrain) {
                    Color.argb(55 + rng.nextInt(45), max(12, rBase - 46), max(10, gBase - 38), max(8, bBase - 28))
                } else {
                    Color.argb(42 + rng.nextInt(32), min(220, rBase + 28), min(195, gBase + 22), min(160, bBase + 16))
                }
                p.strokeWidth = 0.85f + rng.nextFloat() * 1.1f
                val path = Path()
                val steps = 32
                for (st in 0..steps) {
                    val gx = (st.toFloat() / steps) * sf
                    var wave = sin((gx / sf) * 6.2831853f * 2f + i * 1.3f + g * 0.4f) * 1.6f
                    if (hasKnot) {
                        var dkx = gx - knotX
                        if (dkx > sf * 0.5f) dkx -= sf
                        if (dkx < -sf * 0.5f) dkx += sf
                        val dky = baseGy - knotY
                        val dist = hypot(dkx * 0.45f, dky)
                        if (dist < 24f) {
                            val push = (1f - dist / 24f) * 6.5f
                            wave += if (dky >= 0f) push else -push
                        }
                    }
                    val gy = (baseGy + wave).coerceIn(y0 + 2.5f, y1 - 2.0f)
                    if (st == 0) path.moveTo(gx, gy) else path.lineTo(gx, gy)
                }
                c.drawPath(path, p)
            }

            // Realistic concentric dark wood knot
            if (hasKnot) {
                val krx = 7.5f + rng.nextFloat() * 5.5f
                val kry = 3.2f + rng.nextFloat() * 2.2f
                p.style = Paint.Style.FILL
                p.color = Color.argb(145, 44, 30, 18)
                c.drawOval(RectF(knotX - krx, knotY - kry, knotX + krx, knotY + kry), p)
                p.color = Color.argb(185, 28, 18, 11)
                c.drawOval(RectF(knotX - krx * 0.52f, knotY - kry * 0.52f, knotX + krx * 0.52f, knotY + kry * 0.52f), p)
            }

            // Wrought-iron hand-forged nail heads & faint vertical rust streaks
            for (nxFrac in floatArrayOf(0.18f + (i % 3) * 0.04f, 0.72f + ((i + 1) % 3) * 0.04f)) {
                val nx = nxFrac * sf
                val ny = y0 + ph * 0.52f
                p.style = Paint.Style.FILL
                p.color = Color.argb(60, 56, 36, 22)
                c.drawOval(RectF(nx - 2.8f, ny, nx + 2.8f, min(y1 - 1f, ny + 14f)), p)
                p.color = Color.rgb(38, 34, 32)
                c.drawCircle(nx, ny, 2.3f, p)
                p.color = Color.argb(120, 128, 118, 108)
                c.drawCircle(nx - 0.6f, ny - 0.6f, 0.9f, p)
            }

            // Deep chamfered board seam shadow
            p.style = Paint.Style.FILL
            p.color = Color.argb(210, 22, 14, 8)
            c.drawRect(0f, y0, sf, y0 + 2.4f, p)
        }

        // Subtle weathering: tiny olive-green pasture lichen & moss flecks along crevices
        for (i in 0 until 75) {
            val mx = rng.nextFloat() * sf
            val my = (rng.nextInt(planks) * ph) + (rng.nextFloat() - 0.3f) * 9f
            val rx = 3.5f + rng.nextFloat() * 9.5f
            val ry = 1.6f + rng.nextFloat() * 3.8f
            p.color = Color.argb(42 + rng.nextInt(38), 76, 94, 46)
            c.drawOval(RectF(mx - rx, my - ry, mx + rx, my + ry), p)
        }

        return bmp
    }

    /**
     * 1024x1024 ultra-precision sheep fleece + Suffolk face + inner ear + keratin hoof PBR atlas.
     *
     * UV Layout:
     *  - v = 0.00..0.60 (y = 0..614):     Seamless curly lanolin sheep fleece (wraps horizontally in U!)
     *  - u = 0.00..0.55, v = 0.61..1.00:  Suffolk sheep head/face (centered at u = 0.273 snout, v = 0.63 crown -> 0.98 chin)
     *  - u = 0.56..1.00, v = 0.61..0.80:  Velvety outer ear + warm rose-taupe inner ear fold
     *  - u = 0.56..1.00, v = 0.81..1.00:  Dark velvety sheep leg shading into glossy cloven keratin hooves
     */
    fun createSheepWoolPbr1024(seed: Int): Pair<Bitmap, Bitmap> {
        val s = 1024
        val sf = s.toFloat()
        val diffBmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(diffBmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = FastRng(seed)

        // Compact 1MB height & roughness fields (saves 6MB peak heap vs FloatArrays)
        val heightB = ByteArray(s * s) { 78 }
        val roughB = ByteArray(s * s) { 224.toByte() }

        // =====================================================================
        // REGION 1: ULTRA-TACTILE CURLY LANOLIN SHEEP FLEECE (y = 0 .. 616, seamless in X!)
        // =====================================================================
        val woolH = 616
        c.save()
        c.clipRect(0f, 0f, sf, woolH.toFloat())
        // Deep warm lanolin-umber under-fleece shadow crevices so every wool lock pops in 3D relief
        c.drawColor(Color.rgb(122, 110, 90))

        // Soft macro fleece warmth variation (sun-bleached ivory back vs warm oat lanolin flanks)
        p.style = Paint.Style.FILL
        for (i in 0 until 95) {
            val cx = rng.nextFloat() * sf
            val cy = rng.nextFloat() * woolH
            val rx = 38f + rng.nextFloat() * 72f
            val ry = 28f + rng.nextFloat() * 54f
            p.color = if (rng.nextFloat() > 0.45f) Color.argb(56, 240, 232, 214) else Color.argb(52, 152, 138, 114)
            for (ox in floatArrayOf(-sf, 0f, sf)) {
                if (cx + ox + rx >= 0f && cx + ox - rx <= sf) {
                    c.drawOval(RectF(cx + ox - rx, cy - ry, cx + ox + rx, cy + ry), p)
                }
            }
        }

        // Helper: stamp a plump sculpted 3D curly wool lock into both Diffuse and HeightField (seamless in X)
        fun stampWoolCurl(cx: Float, cy: Float, rad: Float, rot: Float, brightShift: Int) {
            val rx = rad * (0.92f + rng.nextFloat() * 0.24f)
            val ry = rad * (0.80f + rng.nextFloat() * 0.22f)
            val rCream = (248 + brightShift).coerceIn(220, 255)
            val gCream = (242 + brightShift).coerceIn(212, 252)
            val bCream = (224 + brightShift).coerceIn(192, 238)
            val rMid = (210 + brightShift).coerceIn(176, 234)
            val gMid = (199 + brightShift).coerceIn(164, 224)
            val bMid = (176 + brightShift).coerceIn(142, 204)
            val rShad = (102 + brightShift / 2).coerceIn(76, 134)
            val gShad = (91 + brightShift / 2).coerceIn(66, 122)
            val bShad = (74 + brightShift / 2).coerceIn(52, 102)

            for (ox in floatArrayOf(-sf, 0f, sf)) {
                val x = cx + ox
                if (x + rx + 10f < 0f || x - rx - 10f > sf) continue

                // 1. Deep woolly parting crevice shadow underneath the tuft
                p.style = Paint.Style.FILL
                p.shader = null
                p.color = Color.argb(185, rShad, gShad, bShad)
                c.drawOval(RectF(x - rx * 1.12f, cy - ry * 0.80f + 3.4f, x + rx * 1.12f, cy + ry * 1.18f + 3.4f), p)

                // 2. Plump cloud-like curly wool dome with bright ivory crest & warm lanolin base
                p.shader = RadialGradient(
                    x - rx * 0.24f, cy - ry * 0.26f, max(6f, rx * 1.16f),
                    intArrayOf(
                        Color.rgb(rCream, gCream, bCream),
                        Color.rgb(rMid, gMid, bMid),
                        Color.rgb(rShad + 16, gShad + 14, bShad + 10)
                    ),
                    floatArrayOf(0.0f, 0.58f, 1.0f),
                    Shader.TileMode.CLAMP
                )
                c.drawOval(RectF(x - rx, cy - ry, x + rx, cy + ry), p)
                p.shader = null

                // 3. Tactile spiral crimp-lock ridges & fuzzy curled staple loops inside every tuft
                p.style = Paint.Style.STROKE
                p.strokeCap = Paint.Cap.ROUND
                for (w in 0 until 5) {
                    val a0 = rot + w * 1.28f
                    val a1 = a0 + 2.05f
                    val wr = rx * (0.28f + w * 0.145f)
                    val wy = ry * (0.28f + w * 0.145f)
                    p.color = if (w % 2 == 0) {
                        Color.argb(185, min(255, rCream + 6), min(255, gCream + 6), min(255, bCream + 8))
                    } else {
                        Color.argb(132, rShad + 6, gShad + 4, bShad + 2)
                    }
                    p.strokeWidth = 1.45f + (w % 2) * 0.85f
                    val arcPath = Path().apply {
                        val sx = x + cos(a0) * wr
                        val sy = cy + sin(a0) * wy
                        val mx = x + cos((a0 + a1) * 0.5f) * wr * 1.22f
                        val my = cy + sin((a0 + a1) * 0.5f) * wy * 1.22f
                        val ex = x + cos(a1) * wr * 0.82f
                        val ey = cy + sin(a1) * wy * 0.82f
                        moveTo(sx, sy)
                        quadTo(mx, my, ex, ey)
                    }
                    c.drawPath(arcPath, p)
                }
            }

            // Sculpt deep tactile dome, spiral crimp & dark parting moat directly into heightB (seamless in X)
            val ix0 = (cx - rx - 3f).toInt()
            val ix1 = (cx + rx + 3f).toInt()
            val iy0 = max(0, (cy - ry - 3f).toInt())
            val iy1 = min(woolH - 1, (cy + ry + 3f).toInt())
            val invRx = 1f / max(1f, rx)
            val invRy = 1f / max(1f, ry)
            for (py in iy0..iy1) {
                val dy = (py - cy) * invRy
                val dy2 = dy * dy
                val row = py * s
                for (pxRaw in ix0..ix1) {
                    val dx = (pxRaw - cx) * invRx
                    val r2 = dx * dx + dy2
                    if (r2 >= 1.16f) continue
                    val px = ((pxRaw % s) + s) % s
                    val idx = row + px
                    val prevH = heightB[idx].toInt() and 0xFF
                    if (r2 < 1.0f) {
                        val dome = sqrt(max(0f, 1f - r2))
                        val ang = atan2(dy, dx) + rot
                        val spiral = sin(ang * 2.0f + sqrt(r2) * 9.5f) * 0.11f
                        val hInt = ((0.24f + dome * 0.68f + spiral).coerceIn(0.05f, 0.99f) * 255f).toInt()
                        if (hInt > prevH) {
                            heightB[idx] = hInt.toByte()
                            roughB[idx] = ((0.94f - dome * 0.12f).coerceIn(0.80f, 0.96f) * 255f).toInt().toByte()
                        }
                    } else {
                        val moat = 34
                        if (moat < prevH) heightB[idx] = moat.toByte()
                    }
                }
            }
        }

        // Dense multi-scale curly fleece locks: base billows + mid ringlets + fine fuzzy crown curls!
        val cols = 22; val rows = 13
        val cw = sf / cols; val ch = woolH.toFloat() / rows
        for (ry in 0 until rows) {
            for (rx in 0 until cols) {
                val cx = (rx + 0.14f + rng.nextFloat() * 0.72f) * cw
                val cy = (ry + 0.14f + rng.nextFloat() * 0.72f) * ch
                val rad = 22f + rng.nextFloat() * 13f
                stampWoolCurl(cx, cy, rad, rng.nextFloat() * 6.283f, ((rng.nextFloat() - 0.45f) * 22f).toInt())
            }
        }
        for (i in 0 until 320) {
            val cx = rng.nextFloat() * sf
            val cy = rng.nextFloat() * woolH
            val rad = 12f + rng.nextFloat() * 10f
            stampWoolCurl(cx, cy, rad, rng.nextFloat() * 6.283f, ((rng.nextFloat() - 0.30f) * 26f).toInt())
        }

        // Thousands of crisp curled wool micro-fibers & fluffy lint wisps across every tuft
        p.style = Paint.Style.STROKE
        p.strokeCap = Paint.Cap.ROUND
        for (i in 0 until 3800) {
            val x = rng.nextFloat() * sf
            val y = rng.nextFloat() * woolH
            val ang = rng.nextFloat() * 6.2831853f
            val len = 5f + rng.nextFloat() * 11f
            p.color = if (rng.nextFloat() > 0.34f) Color.argb(92, 252, 248, 236) else Color.argb(72, 128, 114, 92)
            p.strokeWidth = 0.85f + rng.nextFloat() * 0.75f
            c.drawLine(x, y, x + cos(ang) * len, y + sin(ang) * len, p)
        }
        c.restore()

        // =====================================================================
        // REGION 2: SUFFOLK SHEEP HEAD / FACE (x = 0..560, y = 620..1024)
        //   uCenter = 0.273 (x = 280) is dead-center snout (+Z)
        //   y = 636 (v = 0.621) is wool crown (+Y); y = 1008 (v = 0.984) is chin (-Y)
        // =====================================================================
        c.save()
        c.clipRect(0f, 616f, 566f, sf)
        // Velvety dark charcoal-espresso Suffolk coat base
        p.style = Paint.Style.FILL
        p.shader = LinearGradient(
            0f, 620f, 0f, sf,
            intArrayOf(
                Color.rgb(54, 46, 41),
                Color.rgb(44, 38, 34),
                Color.rgb(58, 50, 45),
                Color.rgb(38, 32, 29)
            ),
            floatArrayOf(0f, 0.38f, 0.72f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 616f, 566f, sf, p)
        p.shader = null

        val faceCx = 280f
        // Subtle warm charcoal-taupe highlight along bridge of nose & muzzle
        p.shader = RadialGradient(
            faceCx, 852f, 96f,
            intArrayOf(Color.argb(145, 86, 74, 65), Color.argb(55, 62, 53, 47), Color.TRANSPARENT),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawOval(RectF(faceCx - 86f, 752f, faceCx + 86f, 956f), p)
        p.shader = null

        // Fine directional velvety face hair strokes (brow -> cheeks -> muzzle)
        p.style = Paint.Style.STROKE
        p.strokeCap = Paint.Cap.ROUND
        for (i in 0 until 2400) {
            val hx = rng.nextFloat() * 562f
            val hy = 656f + rng.nextFloat() * 364f
            val dx = (hx - faceCx) * 0.012f
            val dy = 7f + rng.nextFloat() * 8f
            p.color = if (rng.nextFloat() > 0.45f) Color.argb(66, 78, 67, 58) else Color.argb(64, 28, 23, 20)
            p.strokeWidth = 0.85f + rng.nextFloat() * 0.75f
            c.drawLine(hx, hy, hx + dx, hy + dy, p)
        }

        // Soft scalloped curly cream wool forehead cap (top crown y = 616..712)
        p.style = Paint.Style.FILL
        for (i in 0 until 28) {
            val wx = (i / 27f) * 560f
            val wy = 652f + sin(i * 0.85f) * 18f + (if (abs(wx - faceCx) < 110f) 18f else 0f)
            val wr = 26f + rng.nextFloat() * 14f
            p.shader = RadialGradient(
                wx, wy - 6f, wr,
                Color.rgb(240, 234, 218), Color.rgb(186, 174, 150), Shader.TileMode.CLAMP
            )
            c.drawCircle(wx, wy, wr, p)
        }
        p.shader = null

        // Expressive glossy dark eyes symmetrically positioned on upper-side cheeks
        // (At head azimuth ±58 deg -> u = 0.273 ± 0.084 -> x = 280 ± 86, y = 788)
        for (side in floatArrayOf(-1f, 1f)) {
            val ex = faceCx + side * 86f
            val ey = 786f
            // Soft velvety brow ridge shadow & lower eyelid rim
            p.style = Paint.Style.FILL
            p.color = Color.argb(150, 22, 18, 16)
            c.drawOval(RectF(ex - 26f, ey - 20f, ex + 26f, ey + 20f), p)
            p.color = Color.argb(95, 92, 80, 70)
            c.drawOval(RectF(ex - 23f, ey - 17f, ex + 23f, ey + 17f), p)
            // Glossy dark amber-brown sheep iris + horizontal dark pupil
            p.shader = RadialGradient(
                ex, ey, 17f,
                intArrayOf(Color.rgb(16, 12, 10), Color.rgb(66, 46, 28), Color.rgb(20, 16, 14)),
                floatArrayOf(0f, 0.72f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawOval(RectF(ex - 17f, ey - 14f, ex + 17f, ey + 14f), p)
            p.shader = null
            // Authentic sheep rectangular-oval pupil
            p.color = Color.rgb(8, 8, 10)
            c.drawOval(RectF(ex - 11f, ey - 5.2f, ex + 11f, ey + 5.2f), p)
            // Crisp sunlit sky specular catchlight!
            p.color = Color.argb(240, 250, 248, 240)
            c.drawCircle(ex - side * 5.2f, ey - 5.0f, 3.8f, p)
            p.color = Color.argb(160, 220, 228, 236)
            c.drawCircle(ex + side * 4.5f, ey + 3.8f, 1.8f, p)

            // Make eyes genuinely glossy & convex in the PBR bumpRough map!
            for (py in (ey - 18).toInt()..(ey + 18).toInt()) {
                if (py !in 0 until s) continue
                val dy = (py - ey) / 15f
                val row = py * s
                for (px in (ex - 20).toInt()..(ex + 20).toInt()) {
                    if (px !in 0 until s) continue
                    val dx = (px - ex) / 18f
                    val r2 = dx * dx + dy * dy
                    if (r2 < 1f) {
                        val dome = sqrt(1f - r2)
                        heightB[row + px] = ((0.56f + dome * 0.36f) * 255f).toInt().coerceIn(0, 255).toByte()
                        roughB[row + px] = 31.toByte()
                    }
                }
            }
        }

        // Velvety dark nose pad, curved nostrils, philtrum cleft & gentle sheep mouth (centered at x = 280, y = 858..918)
        p.style = Paint.Style.FILL
        p.color = Color.argb(165, 34, 29, 27)
        c.drawOval(RectF(faceCx - 34f, 842f, faceCx + 34f, 892f), p)
        // Curved nostrils
        p.style = Paint.Style.STROKE
        p.strokeWidth = 5.5f
        p.color = Color.rgb(16, 13, 12)
        c.drawArc(RectF(faceCx - 26f, 852f, faceCx - 4f, 874f), 200f, 135f, false, p)
        c.drawArc(RectF(faceCx + 4f, 852f, faceCx + 26f, 874f), 205f, 135f, false, p)
        // Philtrum & gentle upturned sheep muzzle smile
        p.strokeWidth = 3.4f
        c.drawLine(faceCx, 874f, faceCx, 898f, p)
        val mouthPath = Path().apply {
            moveTo(faceCx - 22f, 904f)
            quadTo(faceCx - 10f, 912f, faceCx, 898f)
            quadTo(faceCx + 10f, 912f, faceCx + 22f, 904f)
        }
        c.drawPath(mouthPath, p)
        // Soft silky face roughness across head zone
        for (py in 620 until s) {
            val row = py * s
            for (px in 0 until 566) {
                if ((roughB[row + px].toInt() and 0xFF) > 76) {
                    roughB[row + px] = (if (py < 700) 224 else 168).toByte()
                }
            }
        }
        c.restore()

        // =====================================================================
        // REGION 3: VELVETY EARS (x = 572..1024, y = 620..820)
        // =====================================================================
        c.save()
        c.clipRect(572f, 616f, sf, 822f)
        p.style = Paint.Style.FILL
        p.color = Color.rgb(46, 40, 36)
        c.drawRect(572f, 616f, sf, 822f, p)
        // Warm rose-taupe velvety inner ear trough in lower band (y = 720..816)
        p.shader = LinearGradient(
            572f, 718f, 572f, 820f,
            intArrayOf(Color.rgb(52, 44, 40), Color.rgb(122, 92, 82), Color.rgb(96, 72, 66)),
            floatArrayOf(0f, 0.52f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawRect(572f, 718f, sf, 822f, p)
        p.shader = null
        // Fine ear hairs
        p.style = Paint.Style.STROKE
        for (i in 0 until 550) {
            val ex = 574f + rng.nextFloat() * 448f
            val ey = 622f + rng.nextFloat() * 194f
            p.color = if (ey > 725f) Color.argb(72, 146, 114, 102) else Color.argb(65, 68, 58, 52)
            p.strokeWidth = 1.0f
            c.drawLine(ex, ey, ex + 9f, ey + (rng.nextFloat() - 0.5f) * 3f, p)
        }
        for (py in 620 until 822) {
            val row = py * s
            for (px in 572 until s) roughB[row + px] = 184.toByte()
        }
        c.restore()

        // =====================================================================
        // REGION 4: SLENDER LEGS & SATIN CLOVEN KERATIN HOOVES (x = 572..1024, y = 824..1024)
        // =====================================================================
        c.save()
        c.clipRect(572f, 824f, sf, sf)
        p.style = Paint.Style.FILL
        // Upper 70% dark velvety leg hair -> lower 30% dark satin-glossy keratin hooves
        p.shader = LinearGradient(
            0f, 824f, 0f, sf,
            intArrayOf(
                Color.rgb(54, 46, 40),
                Color.rgb(44, 38, 34),
                Color.rgb(34, 30, 28),
                Color.rgb(24, 22, 22)
            ),
            floatArrayOf(0f, 0.62f, 0.74f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawRect(572f, 824f, sf, sf, p)
        p.shader = null

        // Downward fine leg hairs above fetlock (y = 826..962)
        p.style = Paint.Style.STROKE
        for (i in 0 until 620) {
            val lx = 574f + rng.nextFloat() * 448f
            val ly = 826f + rng.nextFloat() * 134f
            p.color = if (rng.nextFloat() > 0.5f) Color.argb(68, 72, 62, 54) else Color.argb(62, 26, 22, 19)
            p.strokeWidth = 0.9f
            c.drawLine(lx, ly, lx + (rng.nextFloat() - 0.5f) * 2f, ly + 8f, p)
        }
        // Subtle horizontal hoof keratin growth ridges & central cloven hoof cleft (y = 964..1024)
        for (hy in 968..1020 step 9) {
            p.color = Color.argb(72, 68, 64, 60)
            p.strokeWidth = 1.2f
            c.drawLine(572f, hy.toFloat(), sf, hy.toFloat(), p)
        }
        p.color = Color.rgb(12, 11, 10)
        p.strokeWidth = 4.5f
        c.drawLine(798f, 964f, 798f, sf, p)

        for (py in 824 until s) {
            val row = py * s
            val isHoof = py >= 962
            val rByte = (if (isHoof) 86 else 184).toByte()
            val hByte = ((0.52f + sin(py * 0.7f) * 0.06f) * 255f).toInt().coerceIn(0, 255).toByte()
            for (px in 572 until s) {
                roughB[row + px] = rByte
                if (isHoof) heightB[row + px] = hByte
            }
        }
        c.restore()

        // Build crisp high-relief Sobel PBR Bump+Roughness Bitmap (RG = tangent normal XY, B = roughness)
        val brPixels = IntArray(s * s)
        val inv255 = 1f / 255f
        for (y in 0 until s) {
            val ym = max(0, y - 1)
            val yp = min(s - 1, y + 1)
            val rowM = ym * s
            val row0 = y * s
            val rowP = yp * s
            val wrapX = y < woolH
            val bumpScale = (if (wrapX) 7.8f else 5.2f) * inv255
            for (x in 0 until s) {
                val xm = if (wrapX) (x - 1 + s) % s else max(0, x - 1)
                val xp = if (wrapX) (x + 1) % s else min(s - 1, x + 1)
                val gx = (
                    ((heightB[rowM + xp].toInt() and 0xFF) + 2 * (heightB[row0 + xp].toInt() and 0xFF) + (heightB[rowP + xp].toInt() and 0xFF)) -
                        ((heightB[rowM + xm].toInt() and 0xFF) + 2 * (heightB[row0 + xm].toInt() and 0xFF) + (heightB[rowP + xm].toInt() and 0xFF))
                    ) * bumpScale
                val gy = (
                    ((heightB[rowP + xm].toInt() and 0xFF) + 2 * (heightB[rowP + x].toInt() and 0xFF) + (heightB[rowP + xp].toInt() and 0xFF)) -
                        ((heightB[rowM + xm].toInt() and 0xFF) + 2 * (heightB[rowM + x].toInt() and 0xFF) + (heightB[rowM + xp].toInt() and 0xFF))
                    ) * bumpScale
                val nx = (-gx).coerceIn(-1f, 1f)
                val ny = (-gy).coerceIn(-1f, 1f)
                val r = ((nx * 0.5f + 0.5f) * 255f).toInt().coerceIn(0, 255)
                val g = ((ny * 0.5f + 0.5f) * 255f).toInt().coerceIn(0, 255)
                val b = (roughB[row0 + x].toInt() and 0xFF).coerceIn(20, 248)
                brPixels[row0 + x] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
        val brBmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        brBmp.setPixels(brPixels, 0, s, 0, 0, s, s)
        return Pair(diffBmp, brBmp)
    }
}
