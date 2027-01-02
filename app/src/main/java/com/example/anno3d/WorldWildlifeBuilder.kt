package com.example.anno3d

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

enum class WildlifeSpecies(
    val shape: WildlifeBodyShape,
    val labelKo: String,
    val baseScale: Float,
    val moveSpeed: Float,
    val tintR: Float,
    val tintG: Float,
    val tintB: Float
) {
    GRIZZLY_BEAR(WildlifeBodyShape.BEAR, "갈색 불곰", 2.08f, 0.36f, 0.72f, 0.47f, 0.28f),
    CINNAMON_BEAR(WildlifeBodyShape.BEAR, "숲 불곰", 1.92f, 0.40f, 0.86f, 0.58f, 0.35f),
    ASIATIC_BLACK_BEAR(WildlifeBodyShape.BEAR, "반달가슴곰", 1.84f, 0.42f, 0.28f, 0.28f, 0.32f),
    POLAR_BEAR(WildlifeBodyShape.BEAR, "북극곰", 2.24f, 0.34f, 0.98f, 0.97f, 0.94f),
    WILD_COTTONTAIL(WildlifeBodyShape.RABBIT, "야생 산토끼", 1.30f, 0.84f, 0.84f, 0.67f, 0.49f),
    SNOW_RABBIT(WildlifeBodyShape.RABBIT, "하얀 눈토끼", 1.34f, 0.88f, 1.00f, 0.99f, 0.96f),
    CREAM_RABBIT(WildlifeBodyShape.RABBIT, "크림 토끼", 1.24f, 0.86f, 0.96f, 0.82f, 0.62f),
    SILVER_RABBIT(WildlifeBodyShape.RABBIT, "은빛 산토끼", 1.22f, 0.88f, 0.80f, 0.81f, 0.86f)
}

enum class WildlifeBodyShape {
    BEAR,
    RABBIT
}

data class WildlifeActor(
    val species: WildlifeSpecies,
    val localCx: Float,
    val localCz: Float,
    val orbitRx: Float,
    val orbitRz: Float,
    val orbitFreq: Float,
    val phase: Float,
    val scale: Float,
    val tintR: Float,
    val tintG: Float,
    val tintB: Float,
    val clockwise: Float,
    val hopPeriod: Float
)

data class WildlifeGroup(
    val id: String,
    val type: WildlifeHotspotType,
    val cx: Float,
    val cz: Float,
    val radius: Float,
    val animals: List<WildlifeActor>
)

data class WildlifeUnitMeshes(
    val bearVerts: FloatArray,
    val rabbitVerts: FloatArray
)

/**
 * Builds sculpted 3D Bear & Rabbit meshes (11-float PBR vertex layout for GPU quadruped & hop
 * shaders) and populates concentrated terrestrial wildlife herds across all Bear Territories
 * and Rabbit Warrens on every map mode.
 */
object WorldWildlifeBuilder {

    private const val VERTEX_FLOATS = 11
    private const val TWO_PI = (PI * 2.0).toFloat()

    private fun lin(c: Float): Float = c.coerceIn(0f, 1f).pow(2.2f)

    private fun hash01(seed: Int, salt: Int): Float {
        var x = seed * 374761393 + salt * 668265263
        x = (x xor (x ushr 13)) * 1274126177
        x = x xor (x ushr 16)
        return (x and 0x7FFFFFFF).toFloat() / 0x7FFFFFFF.toFloat()
    }

    private class MeshBuf {
        var data = FloatArray(1024 * VERTEX_FLOATS)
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
            fun emit(px: Float, py: Float, pz: Float, cnx: Float, cny: Float, cnz: Float, m: Float) {
                data[size++] = px; data[size++] = py; data[size++] = pz
                data[size++] = cnx; data[size++] = cny; data[size++] = cnz
                data[size++] = 0.5f; data[size++] = 0.5f
                data[size++] = lr * m; data[size++] = lg * m; data[size++] = lb * m
            }
            emit(x0, y0, z0, nx, ny, nz, 1.0f)
            emit(x1, y1, z1, nx, ny, nz, 1.0f)
            emit(x2, y2, z2, nx, ny, nz, 1.0f)
            if (doubleSided) {
                emit(x0, y0, z0, -nx, -ny, -nz, 0.92f)
                emit(x2, y2, z2, -nx, -ny, -nz, 0.92f)
                emit(x1, y1, z1, -nx, -ny, -nz, 0.92f)
            }
        }

        /** Adds a sculpted organic ellipsoid (used for heads, snouts, ears, haunches, cottontails). */
        fun addEllipsoid(
            cx: Float, cy: Float, cz: Float,
            rx: Float, ry: Float, rz: Float,
            sr: Float, sg: Float, sb: Float,
            stacks: Int = 5,
            slices: Int = 8
        ) {
            for (i in 0 until stacks) {
                val p0 = -PI.toFloat() * 0.5f + PI.toFloat() * i / stacks
                val p1 = -PI.toFloat() * 0.5f + PI.toFloat() * (i + 1) / stacks
                val cp0 = cos(p0); val sp0 = sin(p0)
                val cp1 = cos(p1); val sp1 = sin(p1)
                val shade = 0.86f + 0.16f * ((sp0 + sp1) * 0.5f + 0.5f).coerceIn(0f, 1f)
                val cr = (sr * shade).coerceAtMost(1f)
                val cg = (sg * shade).coerceAtMost(1f)
                val cb = (sb * shade).coerceAtMost(1f)
                for (j in 0 until slices) {
                    val t0 = TWO_PI * j / slices
                    val t1 = TWO_PI * (j + 1) / slices
                    val ct0 = cos(t0); val st0 = sin(t0)
                    val ct1 = cos(t1); val st1 = sin(t1)
                    val x00 = cx + rx * cp0 * ct0; val y00 = cy + ry * sp0; val z00 = cz + rz * cp0 * st0
                    val x01 = cx + rx * cp0 * ct1; val y01 = cy + ry * sp0; val z01 = cz + rz * cp0 * st1
                    val x11 = cx + rx * cp1 * ct1; val y11 = cy + ry * sp1; val z11 = cz + rz * cp1 * st1
                    val x10 = cx + rx * cp1 * ct0; val y10 = cy + ry * sp1; val z10 = cz + rz * cp1 * st0
                    if (i > 0) pushTri(x00, y00, z00, x01, y01, z01, x11, y11, z11, cr, cg, cb)
                    if (i < stacks - 1) pushTri(x00, y00, z00, x11, y11, z11, x10, y10, z10, cr, cg, cb)
                }
            }
        }

        /** Adds a tapered 6-sided limb cylinder from (x0,y0,z0) to (x1,y1,z1) with bottom/top radii. */
        fun addLimb(
            x0: Float, y0: Float, z0: Float, r0: Float,
            x1: Float, y1: Float, z1: Float, r1: Float,
            sr: Float, sg: Float, sb: Float,
            sides: Int = 6
        ) {
            for (k in 0 until sides) {
                val a0 = TWO_PI * k / sides
                val a1 = TWO_PI * (k + 1) / sides
                val c0 = cos(a0); val s0 = sin(a0)
                val c1 = cos(a1); val s1 = sin(a1)
                val bx0 = x0 + c0 * r0; val bz0 = z0 + s0 * r0
                val bx1 = x0 + c1 * r0; val bz1 = z0 + s1 * r0
                val tx0 = x1 + c0 * r1; val tz0 = z1 + s0 * r1
                val tx1 = x1 + c1 * r1; val tz1 = z1 + s1 * r1
                pushTri(bx0, y0, bz0, bx1, y0, bz1, tx1, y1, tz1, sr, sg, sb)
                pushTri(bx0, y0, bz0, tx1, y1, tz1, tx0, y1, tz0, sr, sg, sb)
            }
        }

        /** Lofts an organic 8-sided spine-aligned body along Z from snout/front to rump/back. */
        fun addLoftedTorso(
            zStations: FloatArray,
            halfW: FloatArray,
            topY: FloatArray,
            botY: FloatArray,
            backR: Float, backG: Float, backB: Float,
            bellyR: Float, bellyG: Float, bellyB: Float
        ) {
            val n = zStations.size
            val ringSides = 8
            fun pt(st: Int, idx: Int): FloatArray {
                val ang = TWO_PI * idx / ringSides
                val z = zStations[st]
                val hw = halfW[st]
                val midY = (topY[st] + botY[st]) * 0.5f
                val hy = (topY[st] - botY[st]) * 0.5f
                return floatArrayOf(sin(ang) * hw, midY + cos(ang) * hy, z)
            }
            for (s in 0 until n - 1) {
                for (k in 0 until ringSides) {
                    val kn = (k + 1) % ringSides
                    val a = pt(s, k)
                    val b = pt(s, kn)
                    val c = pt(s + 1, kn)
                    val d = pt(s + 1, k)
                    val upperBlend = (cos(TWO_PI * k / ringSides) * 0.5f + 0.5f).coerceIn(0f, 1f)
                    val cr = bellyR + (backR - bellyR) * upperBlend
                    val cg = bellyG + (backG - bellyG) * upperBlend
                    val cb = bellyB + (backB - bellyB) * upperBlend
                    pushTri(a[0], a[1], a[2], b[0], b[1], b[2], c[0], c[1], c[2], cr, cg, cb)
                    pushTri(a[0], a[1], a[2], c[0], c[1], c[2], d[0], d[1], d[2], cr, cg, cb)
                }
            }
            // Front & Rear end caps
            val fMidY = (topY[0] + botY[0]) * 0.5f
            val rMidY = (topY[n - 1] + botY[n - 1]) * 0.5f
            for (k in 0 until ringSides) {
                val kn = (k + 1) % ringSides
                val fa = pt(0, k); val fb = pt(0, kn)
                pushTri(0f, fMidY, zStations[0], fb[0], fb[1], fb[2], fa[0], fa[1], fa[2], backR, backG, backB)
                val ra = pt(n - 1, k); val rb = pt(n - 1, kn)
                pushTri(0f, rMidY, zStations[n - 1], ra[0], ra[1], ra[2], rb[0], rb[1], rb[2], backR * 0.92f, backG * 0.92f, backB * 0.92f)
            }
        }

        fun toArray(): FloatArray = data.copyOf(size)
    }

    /**
     * Builds both sculpted 3D wildlife unit meshes:
     * 1. Massive Broad-Shouldered Bear (paws at y=0, facing +Z, GPU mode 32.0 quadruped walk)
     * 2. Plump Long-Eared Rabbit with Snow-White Cottontail (paws at y=0, facing +Z, GPU mode 33.0 hop)
     */
    fun buildWildlifeUnitMeshes(): WildlifeUnitMeshes {
        // --- 1. SCULPTED 3D BEAR (facing +Z, paws at y = 0.0) ---
        val bear = MeshBuf()
        // Heavy muscular torso with distinctive grizzly shoulder hump at z = +0.34
        bear.addLoftedTorso(
            zStations = floatArrayOf(0.82f, 0.58f, 0.34f, 0.02f, -0.34f, -0.68f, -0.92f),
            halfW     = floatArrayOf(0.32f, 0.48f, 0.54f, 0.52f, 0.50f, 0.42f, 0.22f),
            topY      = floatArrayOf(1.36f, 1.48f, 1.56f, 1.46f, 1.44f, 1.36f, 1.12f),
            botY      = floatArrayOf(0.76f, 0.58f, 0.54f, 0.56f, 0.58f, 0.66f, 0.84f),
            backR = 0.92f, backG = 0.88f, backB = 0.84f,
            bellyR = 0.82f, bellyG = 0.78f, bellyB = 0.74f
        )
        // Broad sculpted bear skull & thick neck
        bear.addEllipsoid(0f, 1.16f, 0.96f, 0.34f, 0.30f, 0.34f, 0.94f, 0.90f, 0.86f, stacks = 5, slices = 8)
        // Prominent tapering bear muzzle / snout (slightly paler bridge fur)
        bear.addEllipsoid(0f, 1.07f, 1.28f, 0.17f, 0.14f, 0.22f, 0.98f, 0.92f, 0.84f, stacks = 4, slices = 8)
        // Glossy dark bear nose pad
        bear.addEllipsoid(0f, 1.11f, 1.48f, 0.075f, 0.060f, 0.055f, 0.10f, 0.09f, 0.09f, stacks = 3, slices = 6)
        // Twin rounded furry bear ears + glossy eyes
        for (side in floatArrayOf(-1f, 1f)) {
            bear.addEllipsoid(side * 0.24f, 1.44f, 0.92f, 0.105f, 0.110f, 0.075f, 0.86f, 0.82f, 0.78f, stacks = 4, slices = 6)
            bear.addEllipsoid(side * 0.23f, 1.43f, 0.96f, 0.055f, 0.060f, 0.035f, 0.42f, 0.34f, 0.30f, stacks = 3, slices = 6)
            // Glossy dark eyes
            bear.addEllipsoid(side * 0.17f, 1.22f, 1.20f, 0.042f, 0.042f, 0.042f, 0.08f, 0.07f, 0.07f, stacks = 3, slices = 6)
        }
        // Four heavy muscular bear legs + broad planted paws (y < 0.62 animates smoothly in GPU mode 32.0!)
        val legPositions = arrayOf(
            floatArrayOf(-0.32f, 0.44f), // Front-Left
            floatArrayOf(0.32f, 0.44f),  // Front-Right
            floatArrayOf(-0.34f, -0.56f), // Back-Left
            floatArrayOf(0.34f, -0.56f)   // Back-Right
        )
        for ((lx, lz) in legPositions) {
            bear.addLimb(lx, 0.08f, lz, 0.155f, lx * 1.04f, 0.68f, lz, 0.21f, 0.82f, 0.78f, 0.74f, sides = 6)
            // Broad bear paw pad resting at y = 0.0
            bear.addEllipsoid(lx, 0.075f, lz + 0.07f, 0.165f, 0.075f, 0.21f, 0.62f, 0.56f, 0.52f, stacks = 3, slices = 6)
        }
        // Stubby rounded bear tail
        bear.addEllipsoid(0f, 1.04f, -0.94f, 0.11f, 0.11f, 0.12f, 0.84f, 0.80f, 0.76f, stacks = 3, slices = 6)

        // --- 2. SCULPTED 3D RABBIT (facing +Z, paws at y = 0.0) ---
        val rabbit = MeshBuf()
        // Plump arched rabbit torso (fuller muscular haunches in back, slender chest in front)
        rabbit.addLoftedTorso(
            zStations = floatArrayOf(0.38f, 0.20f, -0.02f, -0.26f, -0.46f),
            halfW     = floatArrayOf(0.18f, 0.25f, 0.30f, 0.33f, 0.20f),
            topY      = floatArrayOf(0.56f, 0.68f, 0.76f, 0.74f, 0.52f),
            botY      = floatArrayOf(0.24f, 0.16f, 0.14f, 0.14f, 0.22f),
            backR = 0.96f, backG = 0.94f, backB = 0.92f,
            bellyR = 1.00f, bellyG = 0.99f, bellyB = 0.97f
        )
        // Cute rounded rabbit head & plump cheeks
        rabbit.addEllipsoid(0f, 0.68f, 0.44f, 0.21f, 0.20f, 0.23f, 0.98f, 0.96f, 0.94f, stacks = 5, slices = 8)
        // Soft muzzle & cute pink rabbit nose
        rabbit.addEllipsoid(0f, 0.63f, 0.64f, 0.105f, 0.085f, 0.090f, 1.00f, 0.99f, 0.97f, stacks = 3, slices = 6)
        rabbit.addEllipsoid(0f, 0.65f, 0.72f, 0.042f, 0.034f, 0.030f, 0.98f, 0.62f, 0.68f, stacks = 3, slices = 6)
        // Iconic LONG UPRIGHT TWIN RABBIT EARS (outer fur + rosy pink inner ear!) + bright dark eyes
        for (side in floatArrayOf(-1f, 1f)) {
            // Ear base & upper blade slightly swept back so silhouette pops from every angle
            rabbit.addLimb(
                side * 0.10f, 0.80f, 0.36f, 0.068f,
                side * 0.15f, 1.38f, 0.20f, 0.046f,
                0.96f, 0.94f, 0.92f, sides = 6
            )
            // Rounded ear tip
            rabbit.addEllipsoid(side * 0.155f, 1.40f, 0.19f, 0.050f, 0.070f, 0.042f, 0.96f, 0.94f, 0.92f, stacks = 3, slices = 6)
            // Soft rosy-pink inner ear strip facing forward-outward
            rabbit.pushTri(
                side * 0.09f, 0.86f, 0.40f,
                side * 0.145f, 1.34f, 0.25f,
                side * 0.145f, 0.88f, 0.37f,
                1.00f, 0.74f, 0.78f, doubleSided = true
            )
            // Bright glossy dark rabbit eyes
            rabbit.addEllipsoid(side * 0.16f, 0.73f, 0.54f, 0.040f, 0.044f, 0.038f, 0.08f, 0.06f, 0.06f, stacks = 3, slices = 6)

            // Muscular folded hind haunches & long bounding hind feet
            rabbit.addEllipsoid(side * 0.24f, 0.26f, -0.26f, 0.13f, 0.19f, 0.20f, 0.94f, 0.92f, 0.90f, stacks = 4, slices = 6)
            rabbit.addEllipsoid(side * 0.22f, 0.065f, -0.10f, 0.082f, 0.065f, 0.22f, 0.98f, 0.97f, 0.95f, stacks = 3, slices = 6)
            // Cute front paws
            rabbit.addLimb(side * 0.12f, 0.06f, 0.28f, 0.055f, side * 0.13f, 0.34f, 0.25f, 0.068f, 0.94f, 0.92f, 0.90f, sides = 5)
            rabbit.addEllipsoid(side * 0.12f, 0.055f, 0.33f, 0.062f, 0.052f, 0.085f, 0.98f, 0.97f, 0.95f, stacks = 3, slices = 6)
        }
        // Signature FLUFFY SNOW-WHITE COTTONTAIL POM-POM at rump (-Z)!
        rabbit.addEllipsoid(0f, 0.35f, -0.52f, 0.135f, 0.135f, 0.135f, 1.00f, 1.00f, 0.99f, stacks = 4, slices = 8)

        return WildlifeUnitMeshes(bear.toArray(), rabbit.toArray())
    }

    /**
     * Populates concentrated 3D Bear Territories (24 bears each) & Rabbit Warrens (58 rabbits each)
     * for all active [WorldGeography.wildlifeHotspotZones].
     */
    fun buildWildlifeGroups(): List<WildlifeGroup> {
        val groups = ArrayList<WildlifeGroup>(12)
        for (wz in WorldGeography.wildlifeHotspotZones) {
            val sBase = wz.seed * 73
            when (wz.type) {
                WildlifeHotspotType.BEAR_TERRITORY -> {
                    val total = 24
                    val bearPool = if (wz.isColdBiome) {
                        arrayOf(
                            WildlifeSpecies.POLAR_BEAR,
                            WildlifeSpecies.POLAR_BEAR,
                            WildlifeSpecies.GRIZZLY_BEAR,
                            WildlifeSpecies.POLAR_BEAR
                        )
                    } else {
                        arrayOf(
                            WildlifeSpecies.GRIZZLY_BEAR,
                            WildlifeSpecies.GRIZZLY_BEAR,
                            WildlifeSpecies.CINNAMON_BEAR,
                            WildlifeSpecies.ASIATIC_BLACK_BEAR
                        )
                    }
                    val actors = ArrayList<WildlifeActor>(total)
                    for (i in 0 until total) {
                        val sp = bearPool[(sBase + i) % bearPool.size]
                        val isCub = (i % 5 == 4)
                        val a = (i.toFloat() / total) * TWO_PI + hash01(sBase, 10 + i) * 0.48f
                        val r = (0.14f + sqrt(hash01(sBase, 30 + i)) * 0.68f) * wz.radius
                        val ox = cos(a) * r
                        val oz = sin(a) * r
                        val orbitRx = (wz.radius * 0.16f + hash01(sBase, 50 + i) * wz.radius * 0.24f).coerceIn(5.5f, 24f)
                        val orbitRz = (wz.radius * 0.15f + hash01(sBase, 70 + i) * wz.radius * 0.22f).coerceIn(5.0f, 22f)
                        val sc = sp.baseScale * (if (isCub) 0.56f + hash01(sBase, 90 + i) * 0.16f else 0.88f + hash01(sBase, 90 + i) * 0.28f)
                        val v = 0.90f + hash01(sBase, 110 + i) * 0.18f
                        actors.add(
                            WildlifeActor(
                                species = sp,
                                localCx = ox,
                                localCz = oz,
                                orbitRx = orbitRx,
                                orbitRz = orbitRz,
                                orbitFreq = sp.moveSpeed * (0.72f + hash01(sBase, 130 + i) * 0.52f) / max(1f, sqrt(orbitRx * 0.22f)),
                                phase = hash01(sBase, 150 + i) * TWO_PI,
                                scale = sc,
                                tintR = (sp.tintR * v).coerceAtMost(1f),
                                tintG = (sp.tintG * v).coerceAtMost(1f),
                                tintB = (sp.tintB * v).coerceAtMost(1f),
                                clockwise = if (hash01(sBase, 170 + i) > 0.5f) 1f else -1f,
                                hopPeriod = 0f
                            )
                        )
                    }
                    groups.add(WildlifeGroup("wildlife_group_${wz.id}", wz.type, wz.x, wz.z, wz.radius, actors))
                }
                WildlifeHotspotType.RABBIT_WARREN -> {
                    val total = 58
                    val rabbitPool = if (wz.isColdBiome) {
                        arrayOf(
                            WildlifeSpecies.SNOW_RABBIT,
                            WildlifeSpecies.SNOW_RABBIT,
                            WildlifeSpecies.SILVER_RABBIT,
                            WildlifeSpecies.CREAM_RABBIT
                        )
                    } else {
                        arrayOf(
                            WildlifeSpecies.WILD_COTTONTAIL,
                            WildlifeSpecies.SNOW_RABBIT,
                            WildlifeSpecies.CREAM_RABBIT,
                            WildlifeSpecies.SILVER_RABBIT,
                            WildlifeSpecies.WILD_COTTONTAIL
                        )
                    }
                    val actors = ArrayList<WildlifeActor>(total)
                    for (i in 0 until total) {
                        val sp = rabbitPool[(sBase + i) % rabbitPool.size]
                        val isBaby = (i % 4 == 3)
                        val a = (i.toFloat() / total) * TWO_PI + hash01(sBase, 10 + i) * 0.65f
                        val r = (0.08f + sqrt(hash01(sBase, 30 + i)) * 0.74f) * wz.radius
                        val ox = cos(a) * r
                        val oz = sin(a) * r
                        val orbitRx = (wz.radius * 0.14f + hash01(sBase, 50 + i) * wz.radius * 0.24f).coerceIn(3.5f, 18f)
                        val orbitRz = (wz.radius * 0.13f + hash01(sBase, 70 + i) * wz.radius * 0.22f).coerceIn(3.2f, 17f)
                        val sc = sp.baseScale * (if (isBaby) 0.62f + hash01(sBase, 90 + i) * 0.18f else 0.88f + hash01(sBase, 90 + i) * 0.26f)
                        val v = 0.90f + hash01(sBase, 110 + i) * 0.18f
                        actors.add(
                            WildlifeActor(
                                species = sp,
                                localCx = ox,
                                localCz = oz,
                                orbitRx = orbitRx,
                                orbitRz = orbitRz,
                                orbitFreq = sp.moveSpeed * (0.76f + hash01(sBase, 130 + i) * 0.56f) / max(1f, sqrt(orbitRx * 0.18f)),
                                phase = hash01(sBase, 150 + i) * TWO_PI,
                                scale = sc,
                                tintR = (sp.tintR * v).coerceAtMost(1f),
                                tintG = (sp.tintG * v).coerceAtMost(1f),
                                tintB = (sp.tintB * v).coerceAtMost(1f),
                                clockwise = if (hash01(sBase, 170 + i) > 0.5f) 1f else -1f,
                                hopPeriod = 0.72f + hash01(sBase, 190 + i) * 0.44f
                            )
                        )
                    }
                    groups.add(WildlifeGroup("wildlife_group_${wz.id}", wz.type, wz.x, wz.z, wz.radius, actors))
                }
            }
        }
        return groups
    }
}
