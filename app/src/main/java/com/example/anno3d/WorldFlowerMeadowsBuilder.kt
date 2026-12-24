package com.example.anno3d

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
    val tintB: Float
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
 * Builds rich multi-species 3D Flower Meadows ("꽃지대") across ALL 5 Continents (20 zones total)
 * PLUS sculpted 3D Butterfly & Honeybee unit meshes and 470+ real-time animated flying pollinators
 * fluttering and buzzing over every flower meadow across the entire world!
 *
 * Each Flower Meadow features:
 * - Biome-curated multi-color sculpted 3D flowers (tulips, sunflowers, lavender spires, peonies,
 *   cornflowers, poppies, marigolds, alpine gentians, bougainvillea, tropical orchids & hibiscus)
 * - Harmonious botanical color drifts with verdant foliage tufts
 * - Blossom-draped wooden garden pergola/archway & curved stepping-stone path
 * - 2-4 Wooden Beehives ("양봉 벌통") acting as home bases for buzzing honeybees
 */
object WorldFlowerMeadowsBuilder {

    private const val VERTEX_FLOATS = 11
    private const val TWO_PI = (PI * 2.0).toFloat()

    private fun lin(c: Float): Float = c.coerceIn(0f, 1f).pow(2.2f)

    private fun groundY(px: Float, pz: Float): Float = WorldGeography.renderedTerrainY(px, pz)

    private fun hash01(seed: Int, salt: Int): Float {
        var x = seed * 374761393 + salt * 668265263
        x = (x xor (x ushr 13)) * 1274126177
        x = x xor (x ushr 16)
        return (x and 0x7FFFFFFF).toFloat() / 0x7FFFFFFF.toFloat()
    }

    /** 6 vivid species RGB colors per biome style for authentic botanical color drifts. */
    private fun paletteFor(style: WorldGeography.FlowerMeadowStyle): Array<FloatArray> = when (style) {
        WorldGeography.FlowerMeadowStyle.TEMPERATE_GARDEN -> arrayOf(
            floatArrayOf(0.95f, 0.22f, 0.30f), // Crimson Tulip
            floatArrayOf(1.00f, 0.80f, 0.14f), // Golden Sunflower
            floatArrayOf(0.60f, 0.34f, 0.92f), // Royal Lavender
            floatArrayOf(0.98f, 0.56f, 0.72f), // Blush Peony
            floatArrayOf(0.28f, 0.58f, 0.98f), // Sky Cornflower
            floatArrayOf(1.00f, 0.96f, 0.88f)  // Meadow Daisy
        )
        WorldGeography.FlowerMeadowStyle.ALPINE_BLOOM -> arrayOf(
            floatArrayOf(0.24f, 0.46f, 0.98f), // Alpine Gentian Blue
            floatArrayOf(0.74f, 0.42f, 0.88f), // Nordic Heather Violet
            floatArrayOf(0.98f, 0.98f, 0.96f), // Edelweiss Ivory
            floatArrayOf(0.98f, 0.76f, 0.18f), // Mountain Marigold
            floatArrayOf(0.94f, 0.42f, 0.62f), // Rose Campion
            floatArrayOf(0.56f, 0.78f, 0.98f)  // Forget-Me-Not
        )
        WorldGeography.FlowerMeadowStyle.MESA_MARIGOLD -> arrayOf(
            floatArrayOf(0.96f, 0.24f, 0.16f), // Scarlet Canyon Poppy
            floatArrayOf(1.00f, 0.58f, 0.10f), // Sunset Marigold
            floatArrayOf(1.00f, 0.84f, 0.16f), // Sunlit Sunflower
            floatArrayOf(0.74f, 0.30f, 0.82f), // Desert Verbena
            floatArrayOf(0.98f, 0.92f, 0.78f), // Cream Yucca Bloom
            floatArrayOf(0.96f, 0.38f, 0.48f)  // Desert Rose
        )
        WorldGeography.FlowerMeadowStyle.OASIS_BOUGAINVILLEA -> arrayOf(
            floatArrayOf(0.94f, 0.18f, 0.58f), // Vivid Bougainvillea Magenta
            floatArrayOf(1.00f, 0.44f, 0.32f), // Coral Hibiscus
            floatArrayOf(1.00f, 0.86f, 0.24f), // Golden Jasmine
            floatArrayOf(0.99f, 0.97f, 0.92f), // White Desert Lily
            floatArrayOf(0.54f, 0.38f, 0.94f), // Oasis Iris
            floatArrayOf(0.98f, 0.62f, 0.78f)  // Pink Oleander
        )
        WorldGeography.FlowerMeadowStyle.TROPICAL_ORCHID -> arrayOf(
            floatArrayOf(0.92f, 0.20f, 0.72f), // Exotic Tropical Orchid
            floatArrayOf(1.00f, 0.48f, 0.12f), // Bird of Paradise Orange
            floatArrayOf(0.96f, 0.18f, 0.28f), // Scarlet Hibiscus
            floatArrayOf(0.24f, 0.70f, 0.98f), // Plumbago Azure
            floatArrayOf(1.00f, 0.88f, 0.18f), // Golden Frangipani
            floatArrayOf(0.68f, 0.32f, 0.96f)  // Passionflower Violet
        )
    }

    // =========================================================================
    // 1. MULTI-CONTINENT 3D FLOWER MEADOWS BUILDER
    // =========================================================================
    fun buildFlowerMeadows(includeAurelia: Boolean, includeOuter: Boolean): WorldFlowerMeadowsData {
        val allChunks = ArrayList<WorldMatChunk>(96)
        val shadowList = ArrayList<FloatArray>(20)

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

    private fun buildSingleMeadow(fm: WorldGeography.FlowerMeadowSpec): Pair<List<WorldMatChunk>, FloatArray> {
        val ox = fm.x
        val oz = fm.z
        val mb = WorldTextileCommon.TextileMeshBuilder(ox, oz)
        val pal = paletteFor(fm.style)
        val isInner = abs(ox) < 600f && abs(oz) < 600f
        val sc = when {
            isInner -> 1.0f
            fm.isAurelia -> 1.48f
            else -> 1.72f
        }
        val rad = fm.radius
        val seedBase = fm.seed * 97

        // Helper: 3D cupped blossom cluster (tulip / peony / rose / orchid / hibiscus)
        fun addCuppedFlowerCluster(wx: Float, wz: Float, cr: Float, cg: Float, cb: Float, fSc: Float, sSeed: Int) {
            val by = groundY(wx, wz)
            if (by < 0.6f) return
            // Basal green leaf rosette (3 crossed foliage blades)
            val leafR = 0.44f * fSc
            val leafH = 0.24f * fSc
            for (li in 0 until 3) {
                val la = (li / 3f) * TWO_PI + hash01(sSeed, 11 + li) * 0.6f
                val dx = cos(la) * leafR; val dz = sin(la) * leafR
                val px = -sin(la) * 0.14f * fSc; val pz = cos(la) * 0.14f * fSc
                mb.addQuadW(
                    MatId.TREE_LEAVES,
                    wx - px, by + 0.04f, wz - pz,
                    wx + px, by + 0.04f, wz + pz,
                    wx + dx + px * 0.4f, by + leafH, wz + dz + pz * 0.4f,
                    wx + dx - px * 0.4f, by + leafH, wz + dz - pz * 0.4f,
                    sr = 0.24f, sg = 0.62f, sb = 0.22f, doubleSided = true
                )
            }
            // 3-4 blooming flower stalks with sculpted 3D cupped 4-petal blossoms + golden heart
            val blooms = if (isInner) 4 else 3
            for (bi in 0 until blooms) {
                val ba = (bi.toFloat() / blooms) * TWO_PI + hash01(sSeed, 30 + bi) * 0.9f
                val br = (0.12f + hash01(sSeed, 40 + bi) * 0.26f) * fSc
                val bx = wx + cos(ba) * br
                val bz = wz + sin(ba) * br
                val stemH = (0.46f + hash01(sSeed, 50 + bi) * 0.34f) * fSc
                // Green stem
                mb.addBoxW(MatId.TREE_LEAVES, bx, by, bz, 0.055f * fSc, stemH, 0.055f * fSc, 0.26f, 0.64f, 0.22f)
                // Cupped 3D blossom petals (4 angled outer petals forming a vivid flower cup!)
                val topY = by + stemH
                val pW = 0.18f * fSc
                val pH = 0.22f * fSc
                val pOut = 0.24f * fSc
                for (pi in 0 until 4) {
                    val pa = ba + pi * (PI * 0.5).toFloat()
                    val cx = cos(pa); val cz = sin(pa)
                    val sx = -cz * pW; val sz = cx * pW
                    mb.addQuadW(
                        MatId.CANVAS_COLOR,
                        bx - sx * 0.42f, topY - 0.02f * fSc, bz - sz * 0.42f,
                        bx + sx * 0.42f, topY - 0.02f * fSc, bz + sz * 0.42f,
                        bx + cx * pOut + sx, topY + pH, bz + cz * pOut + sz,
                        bx + cx * pOut - sx, topY + pH, bz + cz * pOut - sz,
                        sr = cr, sg = cg, sb = cb, doubleSided = true
                    )
                }
                // Bright golden pollen center
                mb.addBoxW(MatId.CANVAS_COLOR, bx, topY + 0.03f * fSc, bz, 0.13f * fSc, 0.11f * fSc, 0.13f * fSc, 1.00f, 0.88f, 0.20f)
            }
        }

        // Helper: Tall Sunflowers / Giant Radiant Blooms (dark seed disk + 6 golden petals)
        fun addSunflowerClump(wx: Float, wz: Float, cr: Float, cg: Float, cb: Float, fSc: Float, sSeed: Int) {
            val by = groundY(wx, wz)
            if (by < 0.6f) return
            val stalks = 2
            for (k in 0 until stalks) {
                val a = hash01(sSeed, 60 + k) * TWO_PI
                val sx = wx + cos(a) * 0.26f * fSc
                val sz = wz + sin(a) * 0.26f * fSc
                val h = (1.15f + hash01(sSeed, 70 + k) * 0.52f) * fSc
                mb.addCylinderW(MatId.TREE_LEAVES, sx, by, sz, 0.065f * fSc, 0.045f * fSc, h, 5, 0.28f, 0.62f, 0.22f)
                // Broad leaves halfway up
                mb.addRotBoxW(MatId.TREE_LEAVES, sx + 0.18f * fSc, by + h * 0.48f, sz, 0.34f * fSc, 0.05f * fSc, 0.22f * fSc, a, 0.24f, 0.60f, 0.20f)
                // Sunlit flower crown tilted gently upward
                val hy = by + h + 0.04f * fSc
                mb.addCylinderW(MatId.TIMBER_DARK, sx, hy - 0.06f * fSc, sz, 0.18f * fSc, 0.18f * fSc, 0.12f * fSc, 7, 0.30f, 0.19f, 0.10f)
                for (pi in 0 until 6) {
                    val pa = (pi / 6f) * TWO_PI + a
                    val dx = cos(pa); val dz = sin(pa)
                    val px = -dz * 0.12f * fSc; val pz = dx * 0.12f * fSc
                    mb.addQuadW(
                        MatId.CANVAS_COLOR,
                        sx + dx * 0.14f * fSc - px, hy, sz + dz * 0.14f * fSc - pz,
                        sx + dx * 0.14f * fSc + px, hy, sz + dz * 0.14f * fSc + pz,
                        sx + dx * 0.42f * fSc + px * 0.45f, hy + 0.08f * fSc, sz + dz * 0.42f * fSc + pz * 0.45f,
                        sx + dx * 0.42f * fSc - px * 0.45f, hy + 0.08f * fSc, sz + dz * 0.42f * fSc - pz * 0.45f,
                        sr = cr, sg = cg, sb = cb, doubleSided = true
                    )
                }
            }
        }

        // Helper: Vertical Lavender / Lupine / Alpine Flower Spires
        fun addFlowerSpireTuft(wx: Float, wz: Float, cr: Float, cg: Float, cb: Float, fSc: Float, sSeed: Int) {
            val by = groundY(wx, wz)
            if (by < 0.6f) return
            // Rounded verdant foliage cushion
            mb.addEllipsoidW(MatId.TREE_LEAVES, wx, by + 0.18f * fSc, wz, 0.42f * fSc, 0.22f * fSc, 0.42f * fSc, 3, 6, 0.28f, 0.56f, 0.28f)
            // 4 tapering upright colorful floral spires
            for (si in 0 until 4) {
                val a = (si / 4f) * TWO_PI + hash01(sSeed, 80 + si) * 0.8f
                val r = 0.22f * fSc
                val sx = wx + cos(a) * r
                val sz = wz + sin(a) * r
                val sh = (0.64f + hash01(sSeed, 90 + si) * 0.32f) * fSc
                mb.addCylinderW(MatId.CANVAS_COLOR, sx, by + 0.22f * fSc, sz, 0.11f * fSc, 0.025f * fSc, sh, 5, cr, cg, cb, capTop = false)
            }
        }

        // 1. CURVED STEPPING-STONE GARDEN PATH & BLOSSOM-DRAPED WOODEN PERGOLA ARCHWAY
        for (si in -4..4) {
            val stLx = si * 2.15f * sc
            val stLz = sin(si * 0.45f) * 2.2f * sc
            val sx = ox + stLx; val sz = oz + stLz
            val sy = groundY(sx, sz)
            if (sy >= 0.8f) {
                mb.addCylinderW(MatId.STONE_LIGHT, sx, sy + 0.02f, sz, 0.68f * sc, 0.62f * sc, 0.10f * sc, 7, 0.84f, 0.81f, 0.75f)
            }
        }
        // Central Blossom-Covered Wooden Garden Archway ("꽃 정원 아치")
        run {
            val ay = groundY(ox, oz)
            if (ay >= 0.8f) {
                val span = 2.05f * sc
                val archH = 3.25f * sc
                mb.addShadowQuad(0f, 0f, span * 1.35f, 1.45f * sc)
                for (side in floatArrayOf(-1f, 1f)) {
                    for (dz in floatArrayOf(-0.62f * sc, 0.62f * sc)) {
                        mb.addBoxW(MatId.TIMBER_BARN, ox + side * span, ay - 0.12f, oz + dz, 0.22f * sc, archH, 0.22f * sc, 0.62f, 0.44f, 0.26f)
                    }
                    // Trellis crossbars
                    for (ri in 1..4) {
                        mb.addBoxW(MatId.TIMBER_BARN, ox + side * span, ay + ri * 0.68f * sc, oz, 0.14f * sc, 0.10f * sc, 1.35f * sc, 0.64f, 0.46f, 0.28f)
                    }
                }
                // Arched overhead pergola rafters
                for (dz in floatArrayOf(-0.68f * sc, 0f, 0.68f * sc)) {
                    mb.addBoxW(MatId.TIMBER_BARN, ox, ay + archH - 0.08f * sc, oz + dz, span * 2.25f, 0.20f * sc, 0.20f * sc, 0.58f, 0.40f, 0.24f)
                }
                // Lush climbing vine canopy & multi-color blossoms draping the arch!
                val c0 = pal[0]; val c1 = pal[3]; val c2 = pal[1]
                for (vi in -3..3) {
                    val vx = ox + vi * 0.68f * sc
                    val vy = ay + archH + 0.18f * sc - abs(vi) * 0.06f * sc
                    mb.addEllipsoidW(MatId.TREE_LEAVES, vx, vy, oz, 0.55f * sc, 0.34f * sc, 0.92f * sc, 3, 6, 0.24f, 0.58f, 0.22f)
                    val bc = when ((vi + 9) % 3) { 0 -> c0; 1 -> c1; else -> c2 }
                    mb.addEllipsoidW(MatId.CANVAS_COLOR, vx + 0.18f * sc, vy + 0.18f * sc, oz + 0.45f * sc, 0.24f * sc, 0.20f * sc, 0.24f * sc, 3, 5, bc[0], bc[1], bc[2])
                    mb.addEllipsoidW(MatId.CANVAS_COLOR, vx - 0.18f * sc, vy + 0.14f * sc, oz - 0.45f * sc, 0.22f * sc, 0.18f * sc, 0.22f * sc, 3, 5, c1[0], c1[1], c1[2])
                }
            }
        }

        // 2. WOODEN APIARY BEEHIVES ("양봉 벌통", 3 in hero/outer meadows, 2 in NW meadow)
        val hiveCount = if (fm.id == "flower_hero") 4 else 2
        for (hi in 0 until hiveCount) {
            val ha = 0.62f + hi * 0.52f
            val hLx = cos(ha) * rad * 0.58f
            val hLz = sin(ha) * rad * 0.58f
            val hx = ox + hLx; val hz = oz + hLz
            val hy = groundY(hx, hz)
            if (hy < 0.8f) continue
            mb.addShadowQuad(hLx, hLz, 0.95f * sc, 0.95f * sc)
            // Raised timber hive stand
            mb.addBoxW(MatId.TIMBER_DARK, hx, hy - 0.05f, hz, 0.92f * sc, 0.38f * sc, 0.88f * sc, 0.46f, 0.32f, 0.20f)
            // Warm painted pastel-cream & honey-yellow Langstroth hive boxes
            mb.addBoxW(MatId.WALL_WARM, hx, hy + 0.33f * sc, hz, 0.84f * sc, 0.62f * sc, 0.80f * sc, 0.96f, 0.88f, 0.62f)
            mb.addBoxW(MatId.WALL_CREAM, hx, hy + 0.95f * sc, hz, 0.82f * sc, 0.42f * sc, 0.78f * sc, 0.98f, 0.94f, 0.78f)
            // Dark bee-entry slit on front
            mb.addBoxW(MatId.TIMBER_DARK, hx, hy + 0.42f * sc, hz + 0.41f * sc, 0.34f * sc, 0.08f * sc, 0.06f * sc, 0.16f, 0.12f, 0.08f)
            // Pitched verdigris copper hive roof
            mb.addGableRoofW(
                roofMat = MatId.ROOF_COPPER,
                gableMat = MatId.TIMBER_BARN,
                cx = hx, y0 = hy + 1.36f * sc, cz = hz,
                w = 1.06f * sc, d = 1.02f * sc, ridgeH = 0.36f * sc,
                ridgeAlongX = true,
                sr = 0.32f, sg = 0.64f, sb = 0.52f
            )
        }

        // 3. DENSE MULTI-SPECIES BOTANICAL FLOWER DRIFTS (76 clusters in Hero meadow, 54 in other meadows!)
        val clusterCount = when {
            fm.id == "flower_hero" -> 78
            isInner -> 60
            else -> 54
        }
        val goldenAngle = 2.3999632f
        for (i in 0 until clusterCount) {
            val u = (i + 0.5f) / clusterCount
            val r = sqrt(u) * (rad * 0.94f)
            val ang = i * goldenAngle + hash01(seedBase + i, 3) * 0.45f
            val lx = cos(ang) * r
            val lz = sin(ang) * r
            // Keep clear of central pergola archway & stepping stones
            if (abs(lz - sin((lx / (2.15f * sc)) * 0.45f) * 2.2f * sc) < 1.85f * sc && abs(lx) < 9.2f * sc) continue
            if (r < 2.9f * sc) continue

            val wx = ox + lx
            val wz = oz + lz
            // Smooth spatial color drift selector so flowers form natural blooming carpets!
            val sector = (((ang / TWO_PI) * 6f + sin(r * 0.16f) * 0.85f + 12f).toInt()) % pal.size
            val col = pal[sector]
            val fSc = sc * (0.86f + hash01(seedBase + i, 7) * 0.44f)
            val speciesKind = (sector + (i % 3)) % 3
            when (speciesKind) {
                0 -> addCuppedFlowerCluster(wx, wz, col[0], col[1], col[2], fSc, seedBase + i)
                1 -> addSunflowerClump(wx, wz, col[0], col[1], col[2], fSc, seedBase + i)
                else -> addFlowerSpireTuft(wx, wz, col[0], col[1], col[2], fSc, seedBase + i)
            }
        }

        val (chunks, shadows, _) = mb.build()
        return chunks to shadows
    }

    // =========================================================================
    // 2. SCULPTED 3D BUTTERFLY & HONEYBEE UNIT MESHES (FOR GPU SHADER MODES 27 & 28)
    // =========================================================================
    private class PollinatorVertBuf {
        var data = FloatArray(512 * VERTEX_FLOATS)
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

        fun toArray(): FloatArray = data.copyOf(size)
    }

    /**
     * Sculpted 3D Butterfly facing +Z.
     * Body stays inside |x| <= 0.024 (stationary), while double-sided Forewings & Hindwings extend
     * from |x| = 0.028..0.38 so GPU vertex shader mode 27.0 flaps both wings smoothly around Z!
     */
    fun buildButterflyUnitMesh(): FloatArray {
        val vb = PollinatorVertBuf()
        // Slender dark thorax, head & abdomen (|x| <= 0.022 -> stationary body)
        vb.addBox(0f, 0.00f, 0.02f, 0.036f, 0.040f, 0.14f, 0.14f, 0.12f, 0.11f, uvV = 0.15f)
        vb.addBox(0f, 0.005f, 0.11f, 0.032f, 0.032f, 0.042f, 0.12f, 0.10f, 0.10f, uvV = 0.15f)
        vb.addBox(0f, -0.006f, -0.10f, 0.028f, 0.028f, 0.15f, 0.16f, 0.13f, 0.11f, uvV = 0.15f)

        // Pair of delicate curved Forewings + Hindwings (white/tinted base with bold dark outer border accent)
        for (side in floatArrayOf(-1f, 1f)) {
            val rootX = side * 0.028f
            // Forewing inner bright panel (tinted by uActorTint per butterfly species!)
            val fA_x = rootX;            val fA_y = 0.01f;  val fA_z = 0.07f
            val fB_x = side * 0.24f;     val fB_y = 0.04f;  val fB_z = 0.24f
            val fC_x = side * 0.36f;     val fC_y = 0.05f;  val fC_z = 0.12f
            val fD_x = side * 0.29f;     val fD_y = 0.02f;  val fD_z = -0.02f
            val fE_x = rootX;            val fE_y = 0.00f;  val fE_z = -0.03f
            if (side > 0f) {
                vb.pushTri(fA_x, fA_y, fA_z, fB_x, fB_y, fB_z, fC_x, fC_y, fC_z, 1.00f, 1.00f, 1.00f, uvV = 0.85f, doubleSided = true)
                vb.pushTri(fA_x, fA_y, fA_z, fC_x, fC_y, fC_z, fD_x, fD_y, fD_z, 0.94f, 0.94f, 0.94f, uvV = 0.85f, doubleSided = true)
                vb.pushTri(fA_x, fA_y, fA_z, fD_x, fD_y, fD_z, fE_x, fE_y, fE_z, 0.88f, 0.88f, 0.88f, uvV = 0.85f, doubleSided = true)
                // Dark sculpted wingtip accent
                vb.pushTri(fB_x, fB_y, fB_z, side * 0.39f, 0.06f, 0.20f, fC_x, fC_y, fC_z, 0.24f, 0.22f, 0.22f, uvV = 0.85f, doubleSided = true)
            } else {
                vb.pushTri(fA_x, fA_y, fA_z, fC_x, fC_y, fC_z, fB_x, fB_y, fB_z, 1.00f, 1.00f, 1.00f, uvV = 0.85f, doubleSided = true)
                vb.pushTri(fA_x, fA_y, fA_z, fD_x, fD_y, fD_z, fC_x, fC_y, fC_z, 0.94f, 0.94f, 0.94f, uvV = 0.85f, doubleSided = true)
                vb.pushTri(fA_x, fA_y, fA_z, fE_x, fE_y, fE_z, fD_x, fD_y, fD_z, 0.88f, 0.88f, 0.88f, uvV = 0.85f, doubleSided = true)
                vb.pushTri(fB_x, fB_y, fB_z, fC_x, fC_y, fC_z, side * 0.39f, 0.06f, 0.20f, 0.24f, 0.22f, 0.22f, uvV = 0.85f, doubleSided = true)
            }

            // Rounded Hindwing with subtle swallowtail curve
            val hA_x = rootX;            val hA_y = 0.00f;  val hA_z = -0.02f
            val hB_x = side * 0.25f;     val hB_y = 0.01f;  val hB_z = -0.04f
            val hC_x = side * 0.22f;     val hC_y = 0.00f;  val hC_z = -0.22f
            val hD_x = side * 0.08f;     val hD_y = -0.01f; val hD_z = -0.25f
            val hE_x = rootX;            val hE_y = -0.01f; val hE_z = -0.15f
            if (side > 0f) {
                vb.pushTri(hA_x, hA_y, hA_z, hB_x, hB_y, hB_z, hC_x, hC_y, hC_z, 0.92f, 0.92f, 0.92f, uvV = 0.85f, doubleSided = true)
                vb.pushTri(hA_x, hA_y, hA_z, hC_x, hC_y, hC_z, hD_x, hD_y, hD_z, 0.86f, 0.86f, 0.86f, uvV = 0.85f, doubleSided = true)
                vb.pushTri(hA_x, hA_y, hA_z, hD_x, hD_y, hD_z, hE_x, hE_y, hE_z, 0.82f, 0.82f, 0.82f, uvV = 0.85f, doubleSided = true)
            } else {
                vb.pushTri(hA_x, hA_y, hA_z, hC_x, hC_y, hC_z, hB_x, hB_y, hB_z, 0.92f, 0.92f, 0.92f, uvV = 0.85f, doubleSided = true)
                vb.pushTri(hA_x, hA_y, hA_z, hD_x, hD_y, hD_z, hC_x, hC_y, hC_z, 0.86f, 0.86f, 0.86f, uvV = 0.85f, doubleSided = true)
                vb.pushTri(hA_x, hA_y, hA_z, hE_x, hE_y, hE_z, hD_x, hD_y, hD_z, 0.82f, 0.82f, 0.82f, uvV = 0.85f, doubleSided = true)
            }
        }
        return vb.toArray()
    }

    /**
     * Sculpted 3D Plump Golden-and-Black Striped Honeybee facing +Z.
     * Body uses uvV = 0.15f (solid plump body), while translucent shimmering wings use uvV = 0.85f
     * (> 0.5) so GPU vertex shader mode 28.0 rapidly buzzes ONLY the wings!
     */
    fun buildBeeUnitMesh(): FloatArray {
        val vb = PollinatorVertBuf()
        // Dark bee head
        vb.addBox(0f, 0.01f, 0.125f, 0.082f, 0.082f, 0.068f, 0.14f, 0.11f, 0.09f, uvV = 0.15f)
        // Fuzzy golden-amber thorax
        vb.addBox(0f, 0.015f, 0.045f, 0.115f, 0.110f, 0.105f, 0.96f, 0.72f, 0.12f, uvV = 0.15f)
        // Iconic alternating black & bright-gold honeybee abdomen stripes!
        vb.addBox(0f, 0.008f, -0.032f, 0.120f, 0.112f, 0.052f, 0.12f, 0.10f, 0.08f, uvV = 0.15f)
        vb.addBox(0f, 0.004f, -0.082f, 0.122f, 0.110f, 0.052f, 1.00f, 0.82f, 0.10f, uvV = 0.15f)
        vb.addBox(0f, -0.002f, -0.130f, 0.108f, 0.098f, 0.048f, 0.12f, 0.10f, 0.08f, uvV = 0.15f)
        vb.addBox(0f, -0.008f, -0.172f, 0.084f, 0.078f, 0.042f, 0.98f, 0.78f, 0.12f, uvV = 0.15f)
        vb.addBox(0f, -0.014f, -0.205f, 0.048f, 0.048f, 0.032f, 0.12f, 0.10f, 0.08f, uvV = 0.15f)

        // Shimmering silvery-ivory honeybee wing pair (uvV = 0.85f -> rapid buzz in GPU shader mode 28.0!)
        for (side in floatArrayOf(-1f, 1f)) {
            val rx = side * 0.038f
            val ry = 0.075f
            val wA_x = rx;           val wA_y = ry;          val wA_z = 0.06f
            val wB_x = side * 0.24f; val wB_y = ry + 0.09f;  val wB_z = 0.02f
            val wC_x = side * 0.26f; val wC_y = ry + 0.07f;  val wC_z = -0.10f
            val wD_x = side * 0.12f; val wD_y = ry + 0.03f;  val wD_z = -0.12f
            if (side > 0f) {
                vb.pushTri(wA_x, wA_y, wA_z, wB_x, wB_y, wB_z, wC_x, wC_y, wC_z, 0.94f, 0.97f, 1.00f, uvV = 0.85f, doubleSided = true)
                vb.pushTri(wA_x, wA_y, wA_z, wC_x, wC_y, wC_z, wD_x, wD_y, wD_z, 0.90f, 0.95f, 1.00f, uvV = 0.85f, doubleSided = true)
            } else {
                vb.pushTri(wA_x, wA_y, wA_z, wC_x, wC_y, wC_z, wB_x, wB_y, wB_z, 0.94f, 0.97f, 1.00f, uvV = 0.85f, doubleSided = true)
                vb.pushTri(wA_x, wA_y, wA_z, wD_x, wD_y, wD_z, wC_x, wC_y, wC_z, 0.90f, 0.95f, 1.00f, uvV = 0.85f, doubleSided = true)
            }
        }
        return vb.toArray()
    }

    // =========================================================================
    // 3. POLLINATOR SWARMS OVER ALL 20 FLOWER MEADOWS + WILDFLOWER MEADOW
    // =========================================================================
    private val BUTTERFLY_SPECIES_TINTS = arrayOf(
        floatArrayOf(1.00f, 0.56f, 0.12f), // Monarch Tangerine
        floatArrayOf(0.24f, 0.72f, 1.00f), // Blue Morpho Azure
        floatArrayOf(1.00f, 0.92f, 0.24f), // Swallowtail Lemon
        floatArrayOf(1.00f, 0.44f, 0.78f), // Rose Pink Butterfly
        floatArrayOf(0.98f, 0.98f, 0.92f), // Pearl Cabbage White
        floatArrayOf(0.76f, 0.46f, 1.00f)  // Amethyst Violet
    )

    fun buildPollinatorSwarms(): List<PollinatorSwarm> {
        val swarms = ArrayList<PollinatorSwarm>(WorldGeography.flowerMeadowSites.size + 1)

        fun createSwarm(cx: Float, cz: Float, radius: Float, bCount: Int, beeCount: Int, seed: Int, isOuter: Boolean): PollinatorSwarm {
            val scaleMul = if (isOuter) 1.55f else 1.0f
            val butterflies = ArrayList<PollinatorActor>(bCount)
            for (i in 0 until bCount) {
                val a = hash01(seed, 100 + i) * TWO_PI
                val r = sqrt(hash01(seed, 200 + i)) * radius * 0.74f
                val tint = BUTTERFLY_SPECIES_TINTS[(seed + i) % BUTTERFLY_SPECIES_TINTS.size]
                butterflies.add(
                    PollinatorActor(
                        isBee = false,
                        localCx = cos(a) * r,
                        localCz = sin(a) * r,
                        orbitRx = (2.6f + hash01(seed, 300 + i) * 4.8f) * scaleMul,
                        orbitRz = (2.4f + hash01(seed, 400 + i) * 4.6f) * scaleMul,
                        orbitFreq = 0.22f + hash01(seed, 500 + i) * 0.24f,
                        phase = hash01(seed, 600 + i) * TWO_PI,
                        baseAlt = (1.35f + hash01(seed, 700 + i) * 1.65f) * scaleMul,
                        scale = (1.25f + hash01(seed, 800 + i) * 0.55f) * scaleMul,
                        tintR = tint[0], tintG = tint[1], tintB = tint[2]
                    )
                )
            }
            val bees = ArrayList<PollinatorActor>(beeCount)
            for (i in 0 until beeCount) {
                val a = hash01(seed + 17, 100 + i) * TWO_PI
                val r = sqrt(hash01(seed + 17, 200 + i)) * radius * 0.68f
                bees.add(
                    PollinatorActor(
                        isBee = true,
                        localCx = cos(a) * r,
                        localCz = sin(a) * r,
                        orbitRx = (1.8f + hash01(seed + 17, 300 + i) * 3.4f) * scaleMul,
                        orbitRz = (1.8f + hash01(seed + 17, 400 + i) * 3.4f) * scaleMul,
                        orbitFreq = 0.42f + hash01(seed + 17, 500 + i) * 0.36f,
                        phase = hash01(seed + 17, 600 + i) * TWO_PI,
                        baseAlt = (1.05f + hash01(seed + 17, 700 + i) * 1.25f) * scaleMul,
                        scale = (1.05f + hash01(seed + 17, 800 + i) * 0.38f) * scaleMul,
                        tintR = 1f, tintG = 1f, tintB = 1f
                    )
                )
            }
            return PollinatorSwarm(cx, cz, radius, isOuter, butterflies, bees)
        }

        // All 20 multi-continent Flower Meadows
        for (fm in WorldGeography.flowerMeadowSites) {
            val isInner = abs(fm.x) < 600f && abs(fm.z) < 600f
            val bCnt = if (fm.id == "flower_hero") 18 else 12
            val beeCnt = if (fm.id == "flower_hero") 16 else 10
            swarms.add(createSwarm(fm.x, fm.z, fm.radius, bCnt, beeCnt, fm.seed, isOuter = !isInner))
        }
        // Bonus: also let butterflies & bees flutter over the existing inner Wildflower Meadow!
        swarms.add(createSwarm(WorldGeography.MEADOW_X, WorldGeography.MEADOW_Z, 26f, 10, 8, 999, isOuter = false))

        return swarms
    }
}
