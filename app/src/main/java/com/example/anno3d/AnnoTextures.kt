package com.example.anno3d

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * High-resolution procedural PBR textures crafted for photorealistic MEDIEVAL Europe
 * (Manor Lords / Anno 1404 realism — warm golden-hour sunlight, zero cartoon flatness):
 * - Weathered straw thatch roofs, rustic medieval clay tiles & dark oak wood shingles
 * - Authentic Fachwerk half-timbered wattle-and-daub plaster walls with X-braces & leaded glass
 * - Mossy dressed medieval castle stonework, cobblestone lanes, packed dirt roads & timber planks
 * - Craggy granite cliffs, golden wheat fields, plowed dark loam furrows & deep European foliage
 */
object AnnoTextures {

    private const val ATLAS_SIZE = 1024
    private const val TILE_SIZE = 256
    private const val UV_PAD = 0.008f

    enum class Tile(val col: Int, val row: Int) {
        ROCK_CLIFF(0, 0),
        MEADOW_GRASS(1, 0),
        DIRT_ROAD(2, 0),
        CITY_STREET(3, 0),

        FARMER_ROOF(0, 1),        // Medieval weathered straw thatch roof (초가 짚지붕)
        WORKER_SLATE_ROOF(1, 1),  // Medieval dark oak wood shingle / weathered slate roof
        TERRACOTTA_ROOF(2, 1),    // Aged medieval clay tile roof (적갈색 중세 기와)
        DARK_TIMBER(3, 1),        // Rough-hewn medieval oak planks & palisade wood

        FARMER_WALL(0, 2),        // Peasant wattle-and-daub cream plaster & rustic oak timber
        WORKER_WALL(1, 2),        // Burgher Fachwerk half-timbering with stone base & leaded windows
        CIVIC_BRICK(2, 2),        // Medieval fortified castle rough ashlar stonework + banners
        CHURCH_STONE(3, 2),       // Weathered medieval cathedral limestone + gothic stained glass

        WHEAT_GOLD(0, 3),
        PLOWED_POTATO(1, 3),
        PASTURE_TURF(2, 3),
        FOLIAGE_CANOPY(3, 3);

        val uMin: Float get() = col * 0.25f + UV_PAD
        val uMax: Float get() = (col + 1) * 0.25f - UV_PAD
        val vMin: Float get() = row * 0.25f + UV_PAD
        val vMax: Float get() = (row + 1) * 0.25f - UV_PAD
    }

    fun createDiffuseAtlas(): Bitmap {
        val bmp = Bitmap.createBitmap(ATLAS_SIZE, ATLAS_SIZE, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = Random(1404)

        Tile.entries.forEach { tile ->
            val x0 = tile.col * TILE_SIZE.toFloat()
            val y0 = tile.row * TILE_SIZE.toFloat()
            c.save()
            c.clipRect(x0, y0, x0 + TILE_SIZE, y0 + TILE_SIZE)
            when (tile) {
                Tile.ROCK_CLIFF -> drawRockCliff(c, p, x0, y0, rng)
                Tile.MEADOW_GRASS -> drawMeadowGrass(c, p, x0, y0, rng)
                Tile.DIRT_ROAD -> drawDirtRoad(c, p, x0, y0, rng)
                Tile.CITY_STREET -> drawMedievalCobble(c, p, x0, y0, rng)
                Tile.FARMER_ROOF -> drawMedievalThatch(c, p, x0, y0, rng)
                Tile.WORKER_SLATE_ROOF -> drawMedievalWoodShingle(c, p, x0, y0, rng)
                Tile.TERRACOTTA_ROOF -> drawMedievalClayTiles(c, p, x0, y0, rng)
                Tile.DARK_TIMBER -> drawDarkTimber(c, p, x0, y0, rng)
                Tile.FARMER_WALL -> drawPeasantDaubWall(c, p, x0, y0, rng)
                Tile.WORKER_WALL -> drawFachwerkHalfTimberWall(c, p, x0, y0, rng)
                Tile.CIVIC_BRICK -> drawCastleStonework(c, p, x0, y0, rng)
                Tile.CHURCH_STONE -> drawAbbeyLimestone(c, p, x0, y0, rng)
                Tile.WHEAT_GOLD -> drawWheatGold(c, p, x0, y0, rng)
                Tile.PLOWED_POTATO -> drawPlowedLoam(c, p, x0, y0, rng)
                Tile.PASTURE_TURF -> drawPastureTurf(c, p, x0, y0, rng)
                Tile.FOLIAGE_CANOPY -> drawFoliageCanopy(c, p, x0, y0, rng)
            }
            c.restore()
        }
        return bmp
    }

    fun createNormalAtlas(diffuse: Bitmap): Bitmap {
        val w = diffuse.width
        val h = diffuse.height
        val src = IntArray(w * h)
        diffuse.getPixels(src, 0, w, 0, 0, w, h)

        val lum = FloatArray(w * h)
        for (i in src.indices) {
            val px = src[i]
            val r = (px ushr 16) and 0xFF
            val g = (px ushr 8) and 0xFF
            val b = px and 0xFF
            lum[i] = (0.299f * r + 0.587f * g + 0.114f * b) / 255f
        }

        val dst = IntArray(w * h)
        val strength = 3.4f
        for (y in 0 until h) {
            val ym = (y - 1).coerceAtLeast(0)
            val yp = (y + 1).coerceAtMost(h - 1)
            for (x in 0 until w) {
                val xm = (x - 1).coerceAtLeast(0)
                val xp = (x + 1).coerceAtMost(w - 1)
                val tl = lum[ym * w + xm]; val t = lum[ym * w + x]; val tr = lum[ym * w + xp]
                val l = lum[y * w + xm];                             val r = lum[y * w + xp]
                val bl = lum[yp * w + xm]; val b = lum[yp * w + x]; val br = lum[yp * w + xp]
                val dx = (tr + 2f * r + br) - (tl + 2f * l + bl)
                val dy = (bl + 2f * b + br) - (tl + 2f * t + tr)
                val nx = -dx * strength
                val ny = -dy * strength
                val nz = 1f
                val inv = 1f / sqrt(nx * nx + ny * ny + nz * nz)
                val cr = ((nx * inv * 0.5f + 0.5f) * 255f).toInt().coerceIn(0, 255)
                val cg = ((ny * inv * 0.5f + 0.5f) * 255f).toInt().coerceIn(0, 255)
                val cb = ((nz * inv * 0.5f + 0.5f) * 255f).toInt().coerceIn(0, 255)
                dst[y * w + x] = (0xFF shl 24) or (cr shl 16) or (cg shl 8) or cb
            }
        }
        return Bitmap.createBitmap(dst, w, h, Bitmap.Config.ARGB_8888)
    }

    fun createTerrainDetailMap(): Bitmap {
        val s = 512
        val px = IntArray(s * s)
        val twoPi = 2f * PI.toFloat()
        for (y in 0 until s) {
            val v = y.toFloat() / s * twoPi
            for (x in 0 until s) {
                val u = x.toFloat() / s * twoPi
                val w1 = sin(u * 2f + cos(v * 3f)) * cos(v * 2f - sin(u * 3f))
                val w2 = sin(u * 5f - v * 4f + w1 * 1.4f) * 0.5f + cos(u * 7f + v * 6f) * 0.5f
                val w3 = sin(u * 13f + v * 11f) * cos(u * 17f - v * 15f)
                val w4 = sin(u * 29f - v * 23f + cos(u * 19f + v * 31f))
                // R = crisp micro grain + organic ground variation
                val fine = ((0.5f + w2 * 0.18f + w3 * 0.18f + w4 * 0.14f) * 255f).toInt().coerceIn(0, 255)
                // G = medium rolling cloud / earth blotches
                val coarse = ((0.5f + w1 * 0.30f + w2 * 0.18f + w3 * 0.08f) * 255f).toInt().coerceIn(0, 255)
                // B = directional geological rock fissure & cliff strata veins
                val rock = ((0.5f + sin(u * 6f + w1 * 2.6f + w2 * 1.1f) * 0.32f + w3 * 0.12f + w4 * 0.06f) * 255f).toInt().coerceIn(0, 255)
                px[y * s + x] = (0xFF shl 24) or (fine shl 16) or (coarse shl 8) or rock
            }
        }
        return Bitmap.createBitmap(px, s, s, Bitmap.Config.ARGB_8888)
    }

    private fun drawRockCliff(c: Canvas, p: Paint, x0: Float, y0: Float, rng: Random) {
        p.color = Color.rgb(106, 109, 105)
        c.drawRect(x0, y0, x0 + TILE_SIZE, y0 + TILE_SIZE, p)
        for (i in 0 until 130) {
            val rx = x0 + rng.nextFloat() * TILE_SIZE
            val ry = y0 + rng.nextFloat() * TILE_SIZE
            val rw = 6f + rng.nextFloat() * 24f
            val rh = 24f + rng.nextFloat() * 72f
            val v = 70 + rng.nextInt(72)
            p.color = Color.rgb(v, v + 2, v - 2)
            c.drawRect(rx, ry, rx + rw, ry + rh, p)
        }
        p.strokeWidth = 2.5f
        for (i in 0 until 65) {
            val sx = x0 + rng.nextFloat() * TILE_SIZE
            val sy = y0 + rng.nextFloat() * TILE_SIZE
            p.color = Color.argb(128, 40, 44, 42)
            c.drawLine(sx, sy, sx + (rng.nextFloat() - 0.5f) * 22f, sy + 28f + rng.nextFloat() * 55f, p)
        }
    }

    private fun drawMeadowGrass(c: Canvas, p: Paint, x0: Float, y0: Float, rng: Random) {
        p.color = Color.rgb(98, 110, 58)
        c.drawRect(x0, y0, x0 + TILE_SIZE, y0 + TILE_SIZE, p)
        for (i in 0 until 420) {
            val gx = x0 + rng.nextFloat() * TILE_SIZE
            val gy = y0 + rng.nextFloat() * TILE_SIZE
            val rad = 4f + rng.nextFloat() * 14f
            val d = rng.nextInt(34) - 17
            p.color = Color.argb(120, (94 + d).coerceIn(48, 145), (108 + d).coerceIn(58, 156), (54 + d / 2).coerceIn(28, 90))
            c.drawCircle(gx, gy, rad, p)
        }
    }

    private fun drawDirtRoad(c: Canvas, p: Paint, x0: Float, y0: Float, rng: Random) {
        // Rustic medieval muddy/sandy cart track with deep wooden wheel ruts & stones
        p.color = Color.rgb(154, 134, 102)
        c.drawRect(x0, y0, x0 + TILE_SIZE, y0 + TILE_SIZE, p)
        p.color = Color.argb(72, 98, 80, 56)
        c.drawRect(x0 + 48f, y0, x0 + 84f, y0 + TILE_SIZE, p)
        c.drawRect(x0 + 172f, y0, x0 + 208f, y0 + TILE_SIZE, p)
        for (i in 0 until 380) {
            val px = x0 + rng.nextFloat() * TILE_SIZE
            val py = y0 + rng.nextFloat() * TILE_SIZE
            val tone = 112 + rng.nextInt(64)
            p.color = Color.argb(115, tone, (tone * 0.86f).toInt(), (tone * 0.64f).toInt())
            c.drawCircle(px, py, 1.5f + rng.nextFloat() * 3.8f, p)
        }
    }

    private fun drawMedievalCobble(c: Canvas, p: Paint, x0: Float, y0: Float, rng: Random) {
        // Warm irregular medieval river-cobble lane with earthy mortar & mossy edges (NOT modern grey concrete!)
        p.color = Color.rgb(112, 102, 84)
        c.drawRect(x0, y0, x0 + TILE_SIZE, y0 + TILE_SIZE, p)
        val step = 18
        for (ry in 0 until TILE_SIZE step step) {
            val offset = if ((ry / step) % 2 == 0) 0 else step / 2
            for (rx in 0 until TILE_SIZE step step) {
                val shade = 128 + rng.nextInt(38)
                p.color = Color.rgb(shade, (shade * 0.94f).toInt(), (shade * 0.82f).toInt())
                c.drawRoundRect(
                    x0 + rx + offset + 2f, y0 + ry + 2f,
                    x0 + rx + offset + step - 2f, y0 + ry + step - 2f,
                    4f, 4f, p
                )
            }
        }
        // Subtle mossy grass tufts along medieval street edges
        for (i in 0 until 36) {
            val mx = x0 + if (rng.nextBoolean()) rng.nextFloat() * 20f else TILE_SIZE - rng.nextFloat() * 20f
            val my = y0 + rng.nextFloat() * TILE_SIZE
            p.color = Color.argb(120, 82, 98, 48)
            c.drawCircle(mx, my, 4f + rng.nextFloat() * 5f, p)
        }
    }

    private fun drawMedievalThatch(c: Canvas, p: Paint, x0: Float, y0: Float, rng: Random) {
        // Authentic thick weathered golden-brown medieval straw thatch roof (초가 짚지붕)!
        p.color = Color.rgb(168, 138, 86)
        c.drawRect(x0, y0, x0 + TILE_SIZE, y0 + TILE_SIZE, p)
        // Layered horizontal thatch courses
        for (tier in 0 until 8) {
            val ty = y0 + tier * 32f
            p.color = Color.argb(85, 96, 74, 42)
            c.drawRect(x0, ty, x0 + TILE_SIZE, ty + 4f, p)
        }
        // Dense vertical straw reed fibers + tiny moss flecks
        p.strokeWidth = 2.2f
        for (i in 0 until 540) {
            val sx = x0 + rng.nextFloat() * TILE_SIZE
            val sy = y0 + rng.nextFloat() * TILE_SIZE
            val d = rng.nextInt(44) - 22
            p.color = Color.rgb((166 + d).coerceIn(106, 212), (136 + d).coerceIn(84, 180), (82 + d / 2).coerceIn(48, 122))
            c.drawLine(sx, sy, sx + (rng.nextFloat() - 0.5f) * 3f, sy + 14f + rng.nextFloat() * 18f, p)
        }
        for (i in 0 until 24) {
            p.color = Color.argb(82, 86, 102, 50)
            c.drawCircle(x0 + rng.nextFloat() * TILE_SIZE, y0 + rng.nextFloat() * TILE_SIZE, 5f + rng.nextFloat() * 7f, p)
        }
    }

    private fun drawMedievalWoodShingle(c: Canvas, p: Paint, x0: Float, y0: Float, rng: Random) {
        // Dark weathered oak wood shingles & medieval slate tiles (흑갈색 중세 목재/석판 지붕)
        p.color = Color.rgb(84, 72, 62)
        c.drawRect(x0, y0, x0 + TILE_SIZE, y0 + TILE_SIZE, p)
        for (row in 0 until 18) {
            val y = y0 + row * 14.2f
            p.color = Color.rgb(48, 40, 34)
            c.drawRect(x0, y, x0 + TILE_SIZE, y + 2.2f, p)
            for (col in 0 until 14) {
                val x = x0 + col * 19f + if (row % 2 == 0) 0f else 9.5f
                val d = rng.nextInt(28) - 14
                p.color = Color.rgb((86 + d).coerceIn(52, 124), (74 + d).coerceIn(46, 110), (64 + d).coerceIn(40, 98))
                c.drawRect(x + 1f, y + 2.2f, x + 18f, y + 13.8f, p)
            }
        }
    }

    private fun drawMedievalClayTiles(c: Canvas, p: Paint, x0: Float, y0: Float, rng: Random) {
        // Warm aged medieval barrel terracotta roof tiles (적갈색 중세 점토 기와)
        p.color = Color.rgb(148, 76, 50)
        c.drawRect(x0, y0, x0 + TILE_SIZE, y0 + TILE_SIZE, p)
        for (row in 0 until 16) {
            val y = y0 + row * 16f
            p.color = Color.rgb(98, 48, 32)
            c.drawRect(x0, y, x0 + TILE_SIZE, y + 2.6f, p)
            for (col in 0 until 14) {
                val x = x0 + col * 19f + if (row % 2 == 0) 0f else 9f
                val d = rng.nextInt(32) - 16
                p.color = Color.rgb((150 + d).coerceIn(104, 192), (76 + d / 2).coerceIn(48, 108), (50 + d / 2).coerceIn(32, 78))
                c.drawRect(x + 1f, y + 2.6f, x + 18f, y + 15.4f, p)
            }
        }
    }

    private fun drawDarkTimber(c: Canvas, p: Paint, x0: Float, y0: Float, rng: Random) {
        p.color = Color.rgb(98, 74, 50)
        c.drawRect(x0, y0, x0 + TILE_SIZE, y0 + TILE_SIZE, p)
        for (i in 0 until 16) {
            val y = y0 + i * 16f
            val d = rng.nextInt(24) - 12
            p.color = Color.rgb(96 + d, 72 + d, 48 + d / 2)
            c.drawRect(x0, y + 1f, x0 + TILE_SIZE, y + 15f, p)
            p.color = Color.rgb(58, 42, 28)
            c.drawRect(x0, y, x0 + TILE_SIZE, y + 1.8f, p)
        }
    }

    private fun drawPeasantDaubWall(c: Canvas, p: Paint, x0: Float, y0: Float, rng: Random) {
        // Rough medieval wattle-and-daub cream clay plaster with heavy dark oak posts & shutters
        p.color = Color.rgb(198, 184, 154)
        c.drawRect(x0, y0, x0 + TILE_SIZE, y0 + TILE_SIZE, p)
        for (i in 0 until 160) {
            p.color = Color.argb(42, 134, 114, 82)
            c.drawCircle(x0 + rng.nextFloat() * TILE_SIZE, y0 + rng.nextFloat() * TILE_SIZE, 6f + rng.nextFloat() * 14f, p)
        }
        // Dark rustic oak half-timber frame + diagonal knee braces
        p.color = Color.rgb(74, 54, 34)
        p.strokeWidth = 12f
        c.drawRect(x0, y0, x0 + 16f, y0 + TILE_SIZE, p)
        c.drawRect(x0 + TILE_SIZE - 16f, y0, x0 + TILE_SIZE, y0 + TILE_SIZE, p)
        c.drawRect(x0, y0 + 118f, x0 + TILE_SIZE, y0 + 136f, p)
        c.drawRect(x0 + 120f, y0, x0 + 136f, y0 + TILE_SIZE, p)
        c.drawLine(x0 + 14f, y0 + 122f, x0 + 68f, y0 + 14f, p)
        c.drawLine(x0 + TILE_SIZE - 14f, y0 + 122f, x0 + TILE_SIZE - 68f, y0 + 14f, p)
        // Small wooden-shuttered peasant windows
        for (wx in floatArrayOf(46f, 166f)) {
            p.color = Color.rgb(66, 48, 30)
            c.drawRect(x0 + wx - 4f, y0 + 154f, x0 + wx + 46f, y0 + 210f, p)
            p.color = Color.rgb(42, 38, 34)
            c.drawRect(x0 + wx, y0 + 158f, x0 + wx + 42f, y0 + 206f, p)
            p.color = Color.rgb(168, 136, 78) // subtle warm candlelight glow inside!
            c.drawRect(x0 + wx + 6f, y0 + 166f, x0 + wx + 18f, y0 + 196f, p)
        }
    }

    private fun drawFachwerkHalfTimberWall(c: Canvas, p: Paint, x0: Float, y0: Float, rng: Random) {
        // Authentic Medieval Burgher Fachwerk: mossy stone ground floor + heavy oak X-braced timber upper floor!
        p.color = Color.rgb(204, 192, 166)
        c.drawRect(x0, y0, x0 + TILE_SIZE, y0 + 144f, p)
        // Stone masonry ground floor
        p.color = Color.rgb(132, 124, 110)
        c.drawRect(x0, y0 + 144f, x0 + TILE_SIZE, y0 + TILE_SIZE, p)
        for (row in 0 until 7) {
            val by = y0 + 146f + row * 15.5f
            for (col in 0 until 8) {
                val bx = x0 + col * 32f + if (row % 2 == 0) 0f else 16f
                val d = rng.nextInt(26) - 13
                p.color = Color.rgb(134 + d, 126 + d, 112 + d)
                c.drawRect(bx + 1.5f, by + 1.5f, bx + 30f, by + 14f, p)
            }
        }
        // Rich dark oak Fachwerk beams + medieval X-braces across upper story!
        p.color = Color.rgb(68, 48, 30)
        p.strokeWidth = 10f
        c.drawRect(x0, y0, x0 + TILE_SIZE, y0 + 14f, p)
        c.drawRect(x0, y0 + 132f, x0 + TILE_SIZE, y0 + 148f, p)
        for (vx in floatArrayOf(0f, 82f, 168f, 244f)) {
            c.drawRect(x0 + vx, y0, x0 + vx + 12f, y0 + 144f, p)
        }
        c.drawLine(x0 + 12f, y0 + 12f, x0 + 82f, y0 + 132f, p)
        c.drawLine(x0 + 82f, y0 + 12f, x0 + 12f, y0 + 132f, p)
        c.drawLine(x0 + 180f, y0 + 12f, x0 + 244f, y0 + 132f, p)
        c.drawLine(x0 + 244f, y0 + 12f, x0 + 180f, y0 + 132f, p)

        // Leaded diamond-pane medieval windows with timber frames
        for (wx in floatArrayOf(102f, 102f)) {
            val wy = if (wx == 102f) 34f else 168f
            p.color = Color.rgb(62, 44, 28)
            c.drawRect(x0 + wx - 4f, y0 + wy - 4f, x0 + wx + 54f, y0 + wy + 64f, p)
            p.color = Color.rgb(52, 62, 72)
            c.drawRect(x0 + wx, y0 + wy, x0 + wx + 50f, y0 + wy + 60f, p)
            p.color = Color.rgb(176, 152, 98)
            c.drawRect(x0 + wx + 6f, y0 + wy + 6f, x0 + wx + 22f, y0 + wy + 28f, p)
            p.color = Color.rgb(198, 190, 174)
            c.drawRect(x0 + wx + 23f, y0 + wy, x0 + wx + 27f, y0 + wy + 60f, p)
            c.drawRect(x0 + wx, y0 + wy + 28f, x0 + wx + 50f, y0 + wy + 32f, p)
        }
        // Arched oak entrance door on stone ground floor
        p.color = Color.rgb(72, 50, 30)
        c.drawRoundRect(x0 + 98f, y0 + 168f, x0 + 156f, y0 + 256f, 24f, 24f, p)
    }

    private fun drawCastleStonework(c: Canvas, p: Paint, x0: Float, y0: Float, rng: Random) {
        // Heavy weathered medieval fortress stone blocks with arrow slits & moss streaks
        p.color = Color.rgb(122, 119, 112)
        c.drawRect(x0, y0, x0 + TILE_SIZE, y0 + TILE_SIZE, p)
        for (row in 0 until 12) {
            val by = y0 + row * 21.3f
            for (col in 0 until 7) {
                val bx = x0 + col * 38f + if (row % 2 == 0) 0f else 19f
                val d = rng.nextInt(30) - 15
                p.color = Color.rgb(124 + d, 120 + d, 112 + d)
                c.drawRect(bx + 1.5f, by + 1.5f, bx + 36f, by + 19.5f, p)
            }
        }
        // Narrow medieval defensive arrow-slit embrasures
        for (ax in floatArrayOf(58f, 184f)) {
            p.color = Color.rgb(34, 34, 32)
            c.drawRect(x0 + ax, y0 + 52f, x0 + ax + 10f, y0 + 114f, p)
            c.drawRect(x0 + ax - 8f, y0 + 76f, x0 + ax + 18f, y0 + 84f, p)
        }
        // Subtle moss dampness near bottom base
        for (i in 0 until 26) {
            p.color = Color.argb(72, 74, 92, 48)
            c.drawCircle(x0 + rng.nextFloat() * TILE_SIZE, y0 + 215f + rng.nextFloat() * 40f, 8f + rng.nextFloat() * 12f, p)
        }
    }

    private fun drawAbbeyLimestone(c: Canvas, p: Paint, x0: Float, y0: Float, rng: Random) {
        // Weathered medieval cathedral ashlar stone with gothic pointed lancet stained-glass windows
        p.color = Color.rgb(154, 146, 132)
        c.drawRect(x0, y0, x0 + TILE_SIZE, y0 + TILE_SIZE, p)
        for (row in 0 until 14) {
            val y = y0 + row * 18.2f
            for (col in 0 until 8) {
                val x = x0 + col * 32f + if (row % 2 == 0) 0f else 16f
                val d = rng.nextInt(24) - 12
                p.color = Color.rgb(156 + d, 148 + d, 134 + d)
                c.drawRect(x + 1f, y + 1f, x + 30.5f, y + 17f, p)
            }
        }
        for (wx in floatArrayOf(44f, 114f, 184f)) {
            p.color = Color.rgb(44, 46, 52)
            c.drawRoundRect(x0 + wx, y0 + 44f, x0 + wx + 30f, y0 + 174f, 14f, 14f, p)
            p.color = Color.rgb(176, 142, 76)
            c.drawRect(x0 + wx + 7f, y0 + 64f, x0 + wx + 23f, y0 + 154f, p)
        }
    }

    private fun drawWheatGold(c: Canvas, p: Paint, x0: Float, y0: Float, rng: Random) {
        p.color = Color.rgb(196, 158, 66)
        c.drawRect(x0, y0, x0 + TILE_SIZE, y0 + TILE_SIZE, p)
        for (i in 0 until 620) {
            val wx = x0 + rng.nextFloat() * TILE_SIZE
            val wy = y0 + rng.nextFloat() * TILE_SIZE
            p.color = if (rng.nextBoolean()) {
                Color.rgb(218 + rng.nextInt(24), 180 + rng.nextInt(24), 74 + rng.nextInt(26))
            } else {
                Color.rgb(152 + rng.nextInt(26), 116 + rng.nextInt(22), 42 + rng.nextInt(18))
            }
            p.strokeWidth = 2.0f + rng.nextFloat() * 2.2f
            c.drawLine(wx, wy, wx + 4f + rng.nextFloat() * 6f, wy - 8f - rng.nextFloat() * 10f, p)
        }
    }

    private fun drawPlowedLoam(c: Canvas, p: Paint, x0: Float, y0: Float, rng: Random) {
        p.color = Color.rgb(84, 68, 48)
        c.drawRect(x0, y0, x0 + TILE_SIZE, y0 + TILE_SIZE, p)
        val colW = 16f
        for (i in 0 until 16) {
            val x = x0 + i * colW
            p.color = Color.rgb(56, 44, 30)
            c.drawRect(x, y0, x + 5f, y0 + TILE_SIZE, p)
            p.color = Color.rgb(102, 84, 60)
            c.drawRect(x + 5f, y0, x + 15f, y0 + TILE_SIZE, p)
            for (k in 0 until 18) {
                val cy = y0 + k * 14.2f + rng.nextFloat() * 4f
                val d = rng.nextInt(22) - 11
                p.color = Color.rgb(88 + d, 100 + d, 50 + d / 2)
                c.drawCircle(x + 10f + (rng.nextFloat() - 0.5f) * 3f, cy, 4.2f + rng.nextFloat() * 2.0f, p)
            }
        }
    }

    private fun drawPastureTurf(c: Canvas, p: Paint, x0: Float, y0: Float, rng: Random) {
        p.color = Color.rgb(90, 108, 54)
        c.drawRect(x0, y0, x0 + TILE_SIZE, y0 + TILE_SIZE, p)
        for (i in 0 until 320) {
            val gx = x0 + rng.nextFloat() * TILE_SIZE
            val gy = y0 + rng.nextFloat() * TILE_SIZE
            val d = rng.nextInt(26) - 13
            p.color = Color.argb(120, 86 + d, 106 + d, 50 + d / 2)
            c.drawCircle(gx, gy, 4f + rng.nextFloat() * 10f, p)
        }
    }

    private fun drawFoliageCanopy(c: Canvas, p: Paint, x0: Float, y0: Float, rng: Random) {
        p.color = Color.rgb(52, 70, 34)
        c.drawRect(x0, y0, x0 + TILE_SIZE, y0 + TILE_SIZE, p)
        for (i in 0 until 450) {
            val lx = x0 + rng.nextFloat() * TILE_SIZE
            val ly = y0 + rng.nextFloat() * TILE_SIZE
            val d = rng.nextInt(38) - 18
            p.color = Color.rgb((54 + d).coerceIn(26, 98), (74 + d).coerceIn(40, 124), (34 + d / 2).coerceIn(18, 62))
            c.drawCircle(lx, ly, 4f + rng.nextFloat() * 8f, p)
        }
    }
}
