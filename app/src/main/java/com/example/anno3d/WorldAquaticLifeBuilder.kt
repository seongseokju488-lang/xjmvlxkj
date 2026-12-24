package com.example.anno3d

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** Strict biological habitat classification separating Freshwater vs. Saltwater marine life. */
enum class WaterHabitat {
    FRESHWATER,
    SALTWATER
}

/** 3D sculpted mesh archetype mapped to dedicated GPU swimming kinematics (modes 29.0 & 30.0). */
enum class FishBodyShape {
    SLEEK_SWIMMER, // Streamlined trout, salmon, bass, bluefin tuna, mahi-mahi (S-wave mode 29.0)
    DEEP_BODIED,   // Plump koi carp, golden crucian, red snapper, tropical clownfish/tang (S-wave mode 29.0)
    MANTA_RAY      // Wide diamond-winged ocean ray (undulating wing-glide mode 30.0)
}

/**
 * Classified Fish Species strictly partitioned by Freshwater (민물고기) vs. Saltwater (바닷물고기).
 */
enum class FishSpecies(
    val habitat: WaterHabitat,
    val shape: FishBodyShape,
    val nameKo: String,
    val tintR: Float,
    val tintG: Float,
    val tintB: Float,
    val baseScale: Float,
    val swimSpeed: Float,
    val canLeap: Boolean
) {
    // --- FRESHWATER SPECIES (민물고기: Rivers & Lakes ONLY) ---
    KOI_CARP(WaterHabitat.FRESHWATER, FishBodyShape.DEEP_BODIED, "비단잉어", 1.00f, 0.44f, 0.14f, 1.38f, 0.42f, false),
    GOLDEN_CRUCIAN(WaterHabitat.FRESHWATER, FishBodyShape.DEEP_BODIED, "황금 붕어", 1.00f, 0.78f, 0.24f, 1.15f, 0.48f, false),
    RAINBOW_TROUT(WaterHabitat.FRESHWATER, FishBodyShape.SLEEK_SWIMMER, "무지개 송어", 0.78f, 0.90f, 0.96f, 1.28f, 0.62f, true),
    RIVER_SALMON(WaterHabitat.FRESHWATER, FishBodyShape.SLEEK_SWIMMER, "강 연어", 0.96f, 0.60f, 0.54f, 1.48f, 0.68f, true),
    RIVER_BASS(WaterHabitat.FRESHWATER, FishBodyShape.SLEEK_SWIMMER, "쏘가리", 0.64f, 0.82f, 0.46f, 1.25f, 0.50f, false),

    // --- SALTWATER SPECIES (바닷물고기: Coastal Seas, Coral Reefs, Fjords & Open Ocean ONLY) ---
    BLUEFIN_TUNA(WaterHabitat.SALTWATER, FishBodyShape.SLEEK_SWIMMER, "참다랑어", 0.36f, 0.66f, 1.00f, 2.35f, 0.76f, true),
    MAHI_MAHI(WaterHabitat.SALTWATER, FishBodyShape.SLEEK_SWIMMER, "만새기", 0.34f, 0.96f, 0.64f, 2.05f, 0.80f, true),
    RED_SNAPPER(WaterHabitat.SALTWATER, FishBodyShape.DEEP_BODIED, "참돔", 1.00f, 0.38f, 0.34f, 1.75f, 0.54f, false),
    TROPICAL_REEF(WaterHabitat.SALTWATER, FishBodyShape.DEEP_BODIED, "열대 산호어", 1.00f, 0.66f, 0.12f, 1.52f, 0.60f, false),
    BLUE_TANG(WaterHabitat.SALTWATER, FishBodyShape.DEEP_BODIED, "블루탱", 0.22f, 0.62f, 1.00f, 1.50f, 0.58f, false),
    MANTA_RAY(WaterHabitat.SALTWATER, FishBodyShape.MANTA_RAY, "바다 가오리", 0.42f, 0.58f, 0.84f, 3.10f, 0.36f, false)
}

data class FishActor(
    val species: FishSpecies,
    val localCx: Float,
    val localCz: Float,
    val orbitRx: Float,
    val orbitRz: Float,
    val orbitFreq: Float,
    val phase: Float,
    val depthBelowWater: Float,
    val scale: Float,
    val tintR: Float,
    val tintG: Float,
    val tintB: Float,
    val clockwise: Float,
    val leapPeriod: Float
)

data class FishSchool(
    val id: String,
    val habitat: WaterHabitat,
    val cx: Float,
    val cz: Float,
    val waterY: Float,
    val radius: Float,
    val isOcean: Boolean,
    val fish: List<FishActor>
)

data class AquaticUnitMeshes(
    val sleekVerts: FloatArray,
    val deepVerts: FloatArray,
    val rayVerts: FloatArray
)

/**
 * Builds sculpted 3D Freshwater & Saltwater Fish meshes and populates synchronized swimming
 * fish schools across ALL freshwater rivers, lakes, coral reefs, coastal seas & open oceans!
 *
 * - **Freshwater (민물고기)**: Emerald Lake, all 14 Expanded Lakes across 5 continents, and
 *   all 12 Expanded Rivers (including the Harbor/Shipyard river right next to the locked village!)
 * - **Saltwater (바닷물고기)**: 360° Aurelia coastal waters (including Salt Pan & Sugarcane
 *   seashore and Harbor estuary), Pelagia Coral Reef Atoll, Nordheim Fjord Sea, Solaris bays,
 *   Saharania coastal coves, Verdantia tropical bays & open ocean straits!
 */
object WorldAquaticLifeBuilder {

    private const val VERTEX_FLOATS = 11
    private const val TWO_PI = (PI * 2.0).toFloat()

    private fun lin(c: Float): Float = c.coerceIn(0f, 1f).pow(2.2f)

    private fun hash01(seed: Int, salt: Int): Float {
        var x = seed * 374761393 + salt * 668265263
        x = (x xor (x ushr 13)) * 1274126177
        x = x xor (x ushr 16)
        return (x and 0x7FFFFFFF).toFloat() / 0x7FFFFFFF.toFloat()
    }

    // =========================================================================
    // 1. SCULPTED 3D FISH MESH BUILDER (11-FLOAT FORMAT FOR GPU SWIM SHADERS)
    // =========================================================================
    private class FishVertBuf {
        var data = FloatArray(768 * VERTEX_FLOATS)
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

        /** Lofts a sculpted organic 3D fusiform fish torso from snout (+Z) to tail peduncle (-Z). */
        fun addLoftedFishBody(
            zStations: FloatArray,
            halfW: FloatArray,
            topY: FloatArray,
            botY: FloatArray,
            dorsalR: Float, dorsalG: Float, dorsalB: Float,
            bellyR: Float, bellyG: Float, bellyB: Float
        ) {
            val n = zStations.size
            // 6 cross-section ring vertices per station (top, upper-R, lower-R, bot, lower-L, upper-L)
            fun ringPt(st: Int, idx: Int): FloatArray {
                val z = zStations[st]
                val hw = halfW[st]
                val ty = topY[st]
                val by = botY[st]
                val midY = (ty + by) * 0.5f
                val hy = (ty - by) * 0.5f
                return when (idx) {
                    0 -> floatArrayOf(0f, ty, z)
                    1 -> floatArrayOf(hw * 0.88f, midY + hy * 0.48f, z)
                    2 -> floatArrayOf(hw * 0.88f, midY - hy * 0.48f, z)
                    3 -> floatArrayOf(0f, by, z)
                    4 -> floatArrayOf(-hw * 0.88f, midY - hy * 0.48f, z)
                    else -> floatArrayOf(-hw * 0.88f, midY + hy * 0.48f, z)
                }
            }
            val secColors = arrayOf(
                floatArrayOf(dorsalR * 0.84f, dorsalG * 0.84f, dorsalB * 0.84f), // 0 top ridge
                floatArrayOf(dorsalR, dorsalG, dorsalB),                         // 1 upper-R flank
                floatArrayOf(bellyR, bellyG, bellyB),                            // 2 lower-R flank
                floatArrayOf(bellyR * 0.92f, bellyG * 0.92f, bellyB * 0.92f),    // 3 belly
                floatArrayOf(bellyR, bellyG, bellyB),                            // 4 lower-L flank
                floatArrayOf(dorsalR, dorsalG, dorsalB)                          // 5 upper-L flank
            )
            for (s in 0 until n - 1) {
                for (k in 0 until 6) {
                    val kn = (k + 1) % 6
                    val a = ringPt(s, k)
                    val b = ringPt(s, kn)
                    val c = ringPt(s + 1, kn)
                    val d = ringPt(s + 1, k)
                    val col = secColors[k]
                    pushTri(a[0], a[1], a[2], b[0], b[1], b[2], c[0], c[1], c[2], col[0], col[1], col[2])
                    pushTri(a[0], a[1], a[2], c[0], c[1], c[2], d[0], d[1], d[2], col[0], col[1], col[2])
                }
            }
        }

        fun toArray(): FloatArray = data.copyOf(size)
    }

    /**
     * Builds all 3 sculpted 3D aquatic meshes:
     * 1. Sleek Fusiform Swimmer (Trout, Salmon, Bass, Bluefin Tuna, Mahi-Mahi)
     * 2. Deep-Bodied Swimmer (Koi Carp, Golden Crucian, Red Snapper, Clownfish, Blue Tang)
     * 3. Graceful Diamond-Winged Ocean Manta Ray
     */
    fun buildAquaticUnitMeshes(): AquaticUnitMeshes {
        // --- 1. SLEEK FUSIFORM SWIMMER (facing +Z: snout at +0.58, tail tip at -0.78) ---
        val sleek = FishVertBuf()
        sleek.addLoftedFishBody(
            zStations = floatArrayOf(0.58f, 0.42f, 0.20f, -0.04f, -0.26f, -0.44f),
            halfW     = floatArrayOf(0.012f, 0.085f, 0.118f, 0.105f, 0.062f, 0.022f),
            topY      = floatArrayOf(0.015f, 0.115f, 0.165f, 0.148f, 0.092f, 0.036f),
            botY      = floatArrayOf(-0.015f, -0.092f, -0.135f, -0.122f, -0.075f, -0.032f),
            dorsalR = 0.86f, dorsalG = 0.90f, dorsalB = 0.96f,
            bellyR  = 1.00f, bellyG  = 0.99f, bellyB  = 0.97f
        )
        // Swept Dorsal Fin
        sleek.pushTri(0f, 0.155f, 0.16f, 0f, 0.305f, -0.08f, 0f, 0.125f, -0.18f, 0.84f, 0.88f, 0.92f, doubleSided = true)
        // Small Adipose / Rear Dorsal Finlet
        sleek.pushTri(0f, 0.085f, -0.24f, 0f, 0.155f, -0.34f, 0f, 0.052f, -0.38f, 0.84f, 0.88f, 0.92f, doubleSided = true)
        // Paired Pectoral Fins
        for (side in floatArrayOf(-1f, 1f)) {
            sleek.pushTri(
                side * 0.095f, -0.035f, 0.24f,
                side * 0.285f, -0.085f, 0.02f,
                side * 0.090f, -0.055f, 0.06f,
                0.92f, 0.94f, 0.96f, doubleSided = true
            )
            // Tiny dark glossy eyes on head flanks
            sleek.pushTri(
                side * 0.068f, 0.038f, 0.44f,
                side * 0.078f, 0.058f, 0.41f,
                side * 0.074f, 0.020f, 0.39f,
                0.08f, 0.08f, 0.10f, doubleSided = true
            )
        }
        // Forked Lunar Caudal Tail Fin (whips side-to-side in GPU mode 29.0!)
        sleek.pushTri(0f, 0.025f, -0.42f, 0f, 0.255f, -0.78f, 0f, 0.00f, -0.58f, 0.82f, 0.86f, 0.92f, doubleSided = true)
        sleek.pushTri(0f, -0.025f, -0.42f, 0f, 0.00f, -0.58f, 0f, -0.245f, -0.78f, 0.82f, 0.86f, 0.92f, doubleSided = true)

        // --- 2. DEEP-BODIED SWIMMER (Koi Carp, Crucian, Red Snapper, Clownfish, Blue Tang) ---
        val deep = FishVertBuf()
        deep.addLoftedFishBody(
            zStations = floatArrayOf(0.46f, 0.30f, 0.10f, -0.10f, -0.28f, -0.40f),
            halfW     = floatArrayOf(0.016f, 0.105f, 0.145f, 0.125f, 0.068f, 0.024f),
            topY      = floatArrayOf(0.020f, 0.165f, 0.245f, 0.215f, 0.122f, 0.044f),
            botY      = floatArrayOf(-0.020f, -0.135f, -0.205f, -0.180f, -0.098f, -0.038f),
            dorsalR = 0.98f, dorsalG = 0.95f, dorsalB = 0.90f,
            bellyR  = 1.00f, bellyG  = 0.99f, bellyB  = 0.96f
        )
        // Tall flowing crest Dorsal Fin
        deep.pushTri(0f, 0.225f, 0.18f, 0f, 0.375f, 0.04f, 0f, 0.345f, -0.22f, 0.98f, 0.96f, 0.90f, doubleSided = true)
        deep.pushTri(0f, 0.225f, 0.18f, 0f, 0.345f, -0.22f, 0f, 0.145f, -0.25f, 0.96f, 0.94f, 0.88f, doubleSided = true)
        // Ventral Fin
        deep.pushTri(0f, -0.165f, -0.02f, 0f, -0.285f, -0.18f, 0f, -0.105f, -0.26f, 0.96f, 0.94f, 0.88f, doubleSided = true)
        // Wide graceful Pectoral Fins + Eyes
        for (side in floatArrayOf(-1f, 1f)) {
            deep.pushTri(
                side * 0.115f, -0.045f, 0.18f,
                side * 0.325f, -0.095f, -0.02f,
                side * 0.105f, -0.085f, -0.04f,
                1.00f, 0.98f, 0.92f, doubleSided = true
            )
            deep.pushTri(
                side * 0.082f, 0.052f, 0.33f,
                side * 0.092f, 0.075f, 0.30f,
                side * 0.086f, 0.030f, 0.28f,
                0.08f, 0.08f, 0.10f, doubleSided = true
            )
        }
        // Broad Fan-Shaped Flowing Tail Fin (classic Koi / Snapper / Reef Fish silhouette!)
        deep.pushTri(0f, 0.035f, -0.38f, 0f, 0.275f, -0.74f, 0f, 0.0f, -0.66f, 0.98f, 0.96f, 0.90f, doubleSided = true)
        deep.pushTri(0f, 0.035f, -0.38f, 0f, 0.0f, -0.66f, 0f, -0.035f, -0.38f, 0.98f, 0.96f, 0.90f, doubleSided = true)
        deep.pushTri(0f, -0.035f, -0.38f, 0f, 0.0f, -0.66f, 0f, -0.265f, -0.74f, 0.98f, 0.96f, 0.90f, doubleSided = true)

        // --- 3. GRACEFUL OCEAN MANTA / STINGRAY (strictly Saltwater — GPU Wing-Glide mode 30.0!) ---
        val ray = FishVertBuf()
        // Central streamlined diamond torso (head at +0.52, base of whip tail at -0.44)
        ray.addLoftedFishBody(
            zStations = floatArrayOf(0.52f, 0.28f, 0.00f, -0.24f, -0.44f),
            halfW     = floatArrayOf(0.10f, 0.24f, 0.26f, 0.18f, 0.06f),
            topY      = floatArrayOf(0.035f, 0.085f, 0.095f, 0.070f, 0.030f),
            botY      = floatArrayOf(-0.025f, -0.055f, -0.060f, -0.045f, -0.020f),
            dorsalR = 0.72f, dorsalG = 0.80f, dorsalB = 0.92f,
            bellyR  = 0.96f, bellyG  = 0.98f, bellyB  = 1.00f
        )
        // Multi-segment Sweeping Triangular Pectoral Wings (3 chordwise strips so GPU wave bends smoothly!)
        for (side in floatArrayOf(-1f, 1f)) {
            val xs = floatArrayOf(0.20f, 0.52f, 0.82f, 1.08f)
            val zLead = floatArrayOf(0.32f, 0.18f, 0.04f, -0.10f)
            val zTrail = floatArrayOf(-0.34f, -0.28f, -0.20f, -0.14f)
            val yTop = floatArrayOf(0.065f, 0.042f, 0.022f, 0.008f)
            for (s in 0 until 3) {
                val x0 = side * xs[s]; val x1 = side * xs[s + 1]
                val zl0 = zLead[s]; val zl1 = zLead[s + 1]
                val zt0 = zTrail[s]; val zt1 = zTrail[s + 1]
                val yt0 = yTop[s]; val yt1 = yTop[s + 1]
                val shade = 0.76f + s * 0.07f
                if (side > 0f) {
                    ray.pushTri(x0, yt0, zl0, x1, yt1, zl1, x1, yt1, zt1, shade * 0.82f, shade * 0.90f, shade, doubleSided = true)
                    ray.pushTri(x0, yt0, zl0, x1, yt1, zt1, x0, yt0, zt0, shade * 0.86f, shade * 0.92f, shade, doubleSided = true)
                } else {
                    ray.pushTri(x0, yt0, zl0, x1, yt1, zt1, x1, yt1, zl1, shade * 0.82f, shade * 0.90f, shade, doubleSided = true)
                    ray.pushTri(x0, yt0, zl0, x0, yt0, zt0, x1, yt1, zt1, shade * 0.86f, shade * 0.92f, shade, doubleSided = true)
                }
            }
            // Cephalic horn lobes at front of Manta head
            ray.pushTri(side * 0.08f, 0.02f, 0.50f, side * 0.16f, 0.01f, 0.64f, side * 0.18f, 0.02f, 0.44f, 0.68f, 0.76f, 0.88f, doubleSided = true)
        }
        // Long graceful trailing Manta whip tail
        ray.pushTri(-0.025f, 0.01f, -0.42f, 0.025f, 0.01f, -0.42f, 0.0f, 0.00f, -1.25f, 0.58f, 0.68f, 0.80f, doubleSided = true)

        return AquaticUnitMeshes(sleek.toArray(), deep.toArray(), ray.toArray())
    }

    // =========================================================================
    // 2. WORLD-WIDE FRESHWATER & SALTWATER FISH SCHOOLS GENERATOR
    // =========================================================================
    fun buildFishSchools(): List<FishSchool> {
        val schools = ArrayList<FishSchool>(96)
        var seedAcc = 7100

        fun addSchool(
            id: String,
            habitat: WaterHabitat,
            cx: Float,
            cz: Float,
            waterY: Float,
            radius: Float,
            isOcean: Boolean,
            speciesPool: Array<FishSpecies>,
            count: Int,
            scaleBoost: Float = 1.0f
        ) {
            val fishList = ArrayList<FishActor>(count)
            val sBase = seedAcc++ * 67
            for (i in 0 until count) {
                val sp = speciesPool[(sBase + i) % speciesPool.size]
                val a = hash01(sBase, 10 + i) * TWO_PI
                val r = sqrt(hash01(sBase, 30 + i)) * radius * 0.56f
                val ox = cos(a) * r
                val oz = sin(a) * r
                val orbitRx = (radius * 0.24f + hash01(sBase, 50 + i) * radius * 0.28f).coerceIn(3.0f, 38.0f)
                val orbitRz = (radius * 0.22f + hash01(sBase, 70 + i) * radius * 0.26f).coerceIn(3.0f, 36.0f)
                val sc = sp.baseScale * scaleBoost * (0.85f + hash01(sBase, 90 + i) * 0.34f)
                // Slight natural color variation per individual fish (e.g., white/gold/orange koi, silver/teal trout)
                val v = 0.88f + hash01(sBase, 110 + i) * 0.22f
                val (tr, tg, tb) = if (sp == FishSpecies.KOI_CARP && i % 3 == 1) {
                    Triple(0.98f, 0.96f, 0.92f) // Pearl-white Tancho Koi
                } else if (sp == FishSpecies.KOI_CARP && i % 3 == 2) {
                    Triple(1.00f, 0.78f, 0.16f) // Yamabuki Golden Koi
                } else if (sp == FishSpecies.TROPICAL_REEF && i % 3 == 1) {
                    Triple(1.00f, 0.92f, 0.18f) // Yellow Butterflyfish
                } else if (sp == FishSpecies.TROPICAL_REEF && i % 3 == 2) {
                    Triple(0.96f, 0.32f, 0.68f) // Coral Magenta Anthias
                } else {
                    Triple((sp.tintR * v).coerceAtMost(1f), (sp.tintG * v).coerceAtMost(1f), (sp.tintB * v).coerceAtMost(1f))
                }
                val depth = if (isOcean) {
                    0.55f + hash01(sBase, 130 + i) * 1.15f
                } else {
                    0.36f + hash01(sBase, 130 + i) * 0.68f
                }
                val cw = if (hash01(sBase, 150 + i) > 0.5f) 1f else -1f
                val leapP = if (sp.canLeap) 7.5f + hash01(sBase, 170 + i) * 9.5f else 0f
                fishList.add(
                    FishActor(
                        species = sp,
                        localCx = ox,
                        localCz = oz,
                        orbitRx = orbitRx,
                        orbitRz = orbitRz,
                        orbitFreq = sp.swimSpeed * (0.68f + hash01(sBase, 190 + i) * 0.55f) / max(1f, sqrt(orbitRx * 0.12f)),
                        phase = hash01(sBase, 210 + i) * TWO_PI,
                        depthBelowWater = depth,
                        scale = sc,
                        tintR = tr, tintG = tg, tintB = tb,
                        clockwise = cw,
                        leapPeriod = leapP
                    )
                )
            }
            schools.add(FishSchool(id, habitat, cx, cz, waterY, radius, isOcean, fishList))
        }

        // =====================================================================
        // A. FRESHWATER SCHOOLS ("민물고기") — LAKES & RIVERS ONLY
        // =====================================================================
        // 1. Inner Aurelia Emerald Lake (right near the locked village — lush Koi, Trout, Crucian & Bass!)
        addSchool(
            id = "fresh_emerald_lake_main",
            habitat = WaterHabitat.FRESHWATER,
            cx = WorldGeography.LAKE_X - 8f,
            cz = WorldGeography.LAKE_Z + 4f,
            waterY = WorldGeography.lakeWaterY,
            radius = 38f,
            isOcean = false,
            speciesPool = arrayOf(FishSpecies.KOI_CARP, FishSpecies.GOLDEN_CRUCIAN, FishSpecies.RAINBOW_TROUT, FishSpecies.RIVER_BASS),
            count = 22,
            scaleBoost = 1.0f
        )
        // Secondary school near the Emerald Lake wooden fishing pier!
        addSchool(
            id = "fresh_emerald_lake_pier",
            habitat = WaterHabitat.FRESHWATER,
            cx = WorldGeography.LAKE_X - 42f,
            cz = WorldGeography.LAKE_Z + 22f,
            waterY = WorldGeography.lakeWaterY,
            radius = 18f,
            isOcean = false,
            speciesPool = arrayOf(FishSpecies.KOI_CARP, FishSpecies.GOLDEN_CRUCIAN),
            count = 12,
            scaleBoost = 0.95f
        )

        // 2. All 14 Expanded Lakes across Aurelia & ALL 4 Outer Continents
        for (lake in WorldGeography.expandedLakes) {
            val pool = when {
                lake.id.contains("nordheim") -> arrayOf(FishSpecies.RAINBOW_TROUT, FishSpecies.RIVER_SALMON, FishSpecies.RIVER_BASS)
                lake.id.contains("verdantia") || lake.id.contains("saharania") -> arrayOf(FishSpecies.KOI_CARP, FishSpecies.GOLDEN_CRUCIAN, FishSpecies.RIVER_BASS)
                else -> arrayOf(FishSpecies.KOI_CARP, FishSpecies.RAINBOW_TROUT, FishSpecies.GOLDEN_CRUCIAN, FishSpecies.RIVER_BASS)
            }
            addSchool(
                id = "fresh_${lake.id}",
                habitat = WaterHabitat.FRESHWATER,
                cx = lake.x,
                cz = lake.z,
                waterY = lake.waterY,
                radius = minOf(lake.rx, lake.rz) * 0.56f,
                isOcean = false,
                speciesPool = pool,
                count = 16,
                scaleBoost = 1.45f
            )
        }

        // 3. All 12 Expanded Rivers across ALL 5 Continents (including the Harbor/Shipyard South River!)
        for (river in WorldGeography.expandedRivers) {
            val isSouthHarborRiver = river.id == "river_south_sea"
            val sampleTs = if (isSouthHarborRiver) {
                // Extra dense freshwater fish right next to the Village, Harbor & Shipyard!
                floatArrayOf(0.08f, 0.14f, 0.22f, 0.34f, 0.52f, 0.72f)
            } else {
                floatArrayOf(0.24f, 0.50f, 0.74f)
            }
            val riverPool = when {
                river.id.contains("nordheim") -> arrayOf(FishSpecies.RIVER_SALMON, FishSpecies.RAINBOW_TROUT)
                river.id.contains("verdantia") -> arrayOf(FishSpecies.KOI_CARP, FishSpecies.RIVER_BASS, FishSpecies.GOLDEN_CRUCIAN)
                else -> arrayOf(FishSpecies.RAINBOW_TROUT, FishSpecies.RIVER_SALMON, FishSpecies.KOI_CARP, FishSpecies.RIVER_BASS)
            }
            for ((ti, t) in sampleTs.withIndex()) {
                val rx = river.pointXAt(t)
                val rz = river.pointZAt(t)
                val wy = river.waterYAtT(t)
                val hw = river.effectiveHalfWidthAt(t)
                val nearVillage = abs(rx) < 600f && abs(rz) < 600f
                addSchool(
                    id = "fresh_${river.id}_$ti",
                    habitat = WaterHabitat.FRESHWATER,
                    cx = rx,
                    cz = rz,
                    waterY = wy,
                    radius = (hw * 0.48f).coerceIn(14f, 44f),
                    isOcean = false,
                    speciesPool = riverPool,
                    count = if (nearVillage) 16 else 12,
                    scaleBoost = if (nearVillage) 1.08f else 1.42f
                )
            }
        }

        // =====================================================================
        // B. SALTWATER / OCEAN SCHOOLS ("바닷물고기") — SEAS, REEFS, BAYS & FJORDS
        // =====================================================================
        // Helper to push a coastal point smoothly offshore into guaranteed ocean water (mask < -0.06)
        fun findOceanSpot(startX: Float, startZ: Float, dirX: Float, dirZ: Float): FloatArray? {
            for (step in 0..30) {
                val px = startX + dirX * (step * 42f)
                val pz = startZ + dirZ * (step * 42f)
                val m = WorldGeography.continentMask(px, pz)
                if (m < -0.065f && m > -0.60f) return floatArrayOf(px, pz)
            }
            return null
        }

        // 1. Right off the SE Salt Pan & Sugarcane Coastline (immediately visible when visiting Salt Pan!)
        run {
            val sp = WorldGeography.saltPanSite
            val off1 = findOceanSpot(sp.centerX, sp.centerZ, sp.toSeaX, sp.toSeaZ)
            if (off1 != null) {
                addSchool(
                    id = "salt_aurelia_saltpan_shore",
                    habitat = WaterHabitat.SALTWATER,
                    cx = off1[0], cz = off1[1], waterY = 0.0f,
                    radius = 48f, isOcean = true,
                    speciesPool = arrayOf(FishSpecies.RED_SNAPPER, FishSpecies.BLUEFIN_TUNA, FishSpecies.MANTA_RAY, FishSpecies.MAHI_MAHI),
                    count = 20, scaleBoost = 1.25f
                )
            }
        }

        // 2. 12 Coastal Sea Schools encircling Aurelia's entire ocean coastline (360°!)
        for (k in 0 until 12) {
            val ang = (k.toFloat() / 12f) * TWO_PI + 0.18f
            val dx = cos(ang); val dz = sin(ang)
            // Walk outward from Aurelia center until crossing into coastal ocean
            var r = 2400f
            var hitX = 0f; var hitZ = 0f; var found = false
            while (r < 7200f) {
                val px = dx * r; val pz = dz * r
                if (WorldGeography.continentMask(px, pz) < -0.075f) {
                    hitX = px + dx * 120f
                    hitZ = pz + dz * 120f
                    found = true
                    break
                }
                r += 48f
            }
            if (found) {
                val pool = when (k % 3) {
                    0 -> arrayOf(FishSpecies.BLUEFIN_TUNA, FishSpecies.RED_SNAPPER, FishSpecies.MANTA_RAY)
                    1 -> arrayOf(FishSpecies.MAHI_MAHI, FishSpecies.BLUE_TANG, FishSpecies.TROPICAL_REEF)
                    else -> arrayOf(FishSpecies.BLUEFIN_TUNA, FishSpecies.MAHI_MAHI, FishSpecies.RED_SNAPPER)
                }
                addSchool(
                    id = "salt_aurelia_coast_$k",
                    habitat = WaterHabitat.SALTWATER,
                    cx = hitX, cz = hitZ, waterY = 0.0f,
                    radius = 56f, isOcean = true,
                    speciesPool = pool,
                    count = 16, scaleBoost = 1.35f
                )
            }
        }

        // 3. Pelagia Coral Reef Atoll (East Strait — bursting with Tropical Clownfish, Blue Tang & Manta Rays!)
        val reefSpots = arrayOf(
            floatArrayOf(11600f, 1200f, 1.0f, 0.3f),
            floatArrayOf(12400f, 650f, 0.5f, -0.8f),
            floatArrayOf(10800f, 1950f, -0.7f, 0.6f)
        )
        for ((ri, rs) in reefSpots.withIndex()) {
            val spot = findOceanSpot(rs[0], rs[1], rs[2], rs[3]) ?: floatArrayOf(rs[0] + rs[2] * 900f, rs[1] + rs[3] * 900f)
            addSchool(
                id = "salt_pelagia_reef_$ri",
                habitat = WaterHabitat.SALTWATER,
                cx = spot[0], cz = spot[1], waterY = 0.0f,
                radius = 58f, isOcean = true,
                speciesPool = arrayOf(FishSpecies.TROPICAL_REEF, FishSpecies.BLUE_TANG, FishSpecies.MANTA_RAY, FishSpecies.MAHI_MAHI),
                count = 20, scaleBoost = 1.40f
            )
        }

        // 4. Outer-Continent Coastal Seas, Bays & Fjords (Nordheim, Solaris, Saharania, Verdantia) + Open Straits
        val oceanRegions = arrayOf(
            // Nordheim Central Fjord Sea (cold pelagic Bluefin Tuna & Red Snapper)
            Triple("salt_nordheim_fjord_1", floatArrayOf(-13200f, -10600f), arrayOf(FishSpecies.BLUEFIN_TUNA, FishSpecies.RED_SNAPPER)),
            Triple("salt_nordheim_fjord_2", floatArrayOf(-11600f, -11200f), arrayOf(FishSpecies.BLUEFIN_TUNA, FishSpecies.RED_SNAPPER, FishSpecies.MANTA_RAY)),
            // Solaris Coastal Bays
            Triple("salt_solaris_bay_1", floatArrayOf(13200f, -8400f), arrayOf(FishSpecies.RED_SNAPPER, FishSpecies.MAHI_MAHI, FishSpecies.BLUEFIN_TUNA)),
            Triple("salt_solaris_bay_2", floatArrayOf(16600f, -15800f), arrayOf(FishSpecies.BLUEFIN_TUNA, FishSpecies.MANTA_RAY)),
            // Saharania Warm Coastal Coves
            Triple("salt_saharania_cove_1", floatArrayOf(-10800f, 12800f), arrayOf(FishSpecies.MAHI_MAHI, FishSpecies.RED_SNAPPER, FishSpecies.MANTA_RAY)),
            Triple("salt_saharania_cove_2", floatArrayOf(-17800f, 6400f), arrayOf(FishSpecies.BLUEFIN_TUNA, FishSpecies.TROPICAL_REEF, FishSpecies.MANTA_RAY)),
            // Verdantia Turquoise Tropical Starfish Bays (rich coral reef fish & manta rays!)
            Triple("salt_verdantia_bay_1", floatArrayOf(14800f, 8200f), arrayOf(FishSpecies.TROPICAL_REEF, FishSpecies.BLUE_TANG, FishSpecies.MANTA_RAY)),
            Triple("salt_verdantia_bay_2", floatArrayOf(11000f, 11400f), arrayOf(FishSpecies.TROPICAL_REEF, FishSpecies.MAHI_MAHI, FishSpecies.BLUE_TANG)),
            Triple("salt_verdantia_bay_3", floatArrayOf(16600f, 12400f), arrayOf(FishSpecies.MANTA_RAY, FishSpecies.TROPICAL_REEF, FishSpecies.RED_SNAPPER)),
            // Open Inter-Continental Ocean Straits (pelagic tuna & manta rays)
            Triple("salt_strait_nw", floatArrayOf(-7600f, -5800f), arrayOf(FishSpecies.BLUEFIN_TUNA, FishSpecies.MANTA_RAY, FishSpecies.MAHI_MAHI)),
            Triple("salt_strait_ne", floatArrayOf(7600f, -5800f), arrayOf(FishSpecies.BLUEFIN_TUNA, FishSpecies.MAHI_MAHI, FishSpecies.RED_SNAPPER)),
            Triple("salt_strait_sw", floatArrayOf(-7600f, 5800f), arrayOf(FishSpecies.BLUEFIN_TUNA, FishSpecies.MANTA_RAY, FishSpecies.RED_SNAPPER)),
            Triple("salt_strait_se", floatArrayOf(7600f, 5800f), arrayOf(FishSpecies.TROPICAL_REEF, FishSpecies.BLUE_TANG, FishSpecies.MANTA_RAY))
        )
        for ((oid, pos, pool) in oceanRegions) {
            var cx = pos[0]; var cz = pos[1]
            if (WorldGeography.continentMask(cx, cz) > -0.05f) {
                val moved = findOceanSpot(cx, cz, if (cx >= 0f) -0.7f else 0.7f, if (cz >= 0f) -0.7f else 0.7f)
                if (moved != null) { cx = moved[0]; cz = moved[1] } else continue
            }
            addSchool(
                id = oid,
                habitat = WaterHabitat.SALTWATER,
                cx = cx, cz = cz, waterY = 0.0f,
                radius = 64f, isOcean = true,
                speciesPool = pool,
                count = 18, scaleBoost = 1.45f
            )
        }

        return schools
    }
}
