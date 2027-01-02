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

/** 3D sculpted mesh archetype mapped to dedicated GPU swimming kinematics (modes 29.0, 30.0 & 31.0). */
enum class FishBodyShape {
    SLEEK_SWIMMER, // Streamlined trout, salmon, bass, bluefin tuna, mahi-mahi (S-wave mode 29.0)
    DEEP_BODIED,   // Plump koi carp, golden crucian, red snapper, tropical clownfish/tang (S-wave mode 29.0)
    MANTA_RAY,     // Wide diamond-winged ocean ray (undulating wing-glide mode 30.0)
    WHALE,         // Majestic Humpback/Blue/Orca whale with horizontal fluke (vertical beat mode 31.0)
    SHARK          // Predatory Great White & Reef shark with tall dorsal fin (S-wave mode 29.0)
}

/**
 * Classified Aquatic Species strictly partitioned by Freshwater (민물고기) vs. Saltwater (바닷물고기·고래·상어).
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
    MANDARIN_PERCH(WaterHabitat.FRESHWATER, FishBodyShape.DEEP_BODIED, "황금 쏘가리", 0.84f, 0.86f, 0.34f, 1.32f, 0.52f, false),
    RAINBOW_TROUT(WaterHabitat.FRESHWATER, FishBodyShape.SLEEK_SWIMMER, "무지개 송어", 0.78f, 0.90f, 0.96f, 1.28f, 0.62f, true),
    RIVER_SALMON(WaterHabitat.FRESHWATER, FishBodyShape.SLEEK_SWIMMER, "강 연어", 0.96f, 0.60f, 0.54f, 1.48f, 0.68f, true),
    RIVER_BASS(WaterHabitat.FRESHWATER, FishBodyShape.SLEEK_SWIMMER, "쏘가리", 0.64f, 0.82f, 0.46f, 1.25f, 0.50f, false),
    SILVER_DACE(WaterHabitat.FRESHWATER, FishBodyShape.SLEEK_SWIMMER, "은빛 피라미", 0.86f, 0.95f, 1.00f, 0.96f, 0.78f, true),
    RIVER_STURGEON(WaterHabitat.FRESHWATER, FishBodyShape.SLEEK_SWIMMER, "민물 철갑상어", 0.68f, 0.72f, 0.76f, 1.92f, 0.38f, false),

    // --- SALTWATER SPECIES (바닷물고기: Coastal Seas, Coral Reefs, Fjords & Open Ocean ONLY) ---
    BLUEFIN_TUNA(WaterHabitat.SALTWATER, FishBodyShape.SLEEK_SWIMMER, "참다랑어", 0.36f, 0.66f, 1.00f, 2.35f, 0.76f, true),
    MAHI_MAHI(WaterHabitat.SALTWATER, FishBodyShape.SLEEK_SWIMMER, "만새기", 0.34f, 0.96f, 0.64f, 2.05f, 0.80f, true),
    SILVER_SARDINE(WaterHabitat.SALTWATER, FishBodyShape.SLEEK_SWIMMER, "은빛 정어리", 0.80f, 0.94f, 1.00f, 1.28f, 0.88f, true),
    RED_SNAPPER(WaterHabitat.SALTWATER, FishBodyShape.DEEP_BODIED, "참돔", 1.00f, 0.38f, 0.34f, 1.75f, 0.54f, false),
    TROPICAL_REEF(WaterHabitat.SALTWATER, FishBodyShape.DEEP_BODIED, "열대 산호어", 1.00f, 0.66f, 0.12f, 1.52f, 0.60f, false),
    CLOWNFISH(WaterHabitat.SALTWATER, FishBodyShape.DEEP_BODIED, "흰동가리", 1.00f, 0.44f, 0.08f, 1.38f, 0.66f, false),
    GOLD_BUTTERFLYFISH(WaterHabitat.SALTWATER, FishBodyShape.DEEP_BODIED, "황금 나비고기", 1.00f, 0.90f, 0.14f, 1.46f, 0.62f, false),
    EMERALD_PARROTFISH(WaterHabitat.SALTWATER, FishBodyShape.DEEP_BODIED, "청록 비늘돔", 0.16f, 0.94f, 0.78f, 1.72f, 0.56f, false),
    REGAL_ANGELFISH(WaterHabitat.SALTWATER, FishBodyShape.DEEP_BODIED, "황제 천사어", 0.84f, 0.28f, 0.96f, 1.56f, 0.54f, false),
    BLUE_TANG(WaterHabitat.SALTWATER, FishBodyShape.DEEP_BODIED, "블루탱", 0.22f, 0.62f, 1.00f, 1.50f, 0.58f, false),
    MANTA_RAY(WaterHabitat.SALTWATER, FishBodyShape.MANTA_RAY, "바다 가오리", 0.42f, 0.58f, 0.84f, 3.10f, 0.36f, false),

    // --- OCEAN MEGAFAUNA (바다 고래 & 상어: Deep Coastal Seas, Coral Reefs, Fjords & Open Ocean ONLY) ---
    HUMPBACK_WHALE(WaterHabitat.SALTWATER, FishBodyShape.WHALE, "혹등고래", 0.62f, 0.74f, 0.92f, 8.6f, 0.20f, true),
    BLUE_WHALE(WaterHabitat.SALTWATER, FishBodyShape.WHALE, "대왕고래", 0.48f, 0.72f, 0.98f, 11.2f, 0.16f, false),
    ORCA_WHALE(WaterHabitat.SALTWATER, FishBodyShape.WHALE, "범고래", 0.46f, 0.50f, 0.56f, 6.4f, 0.30f, true),
    GREAT_WHITE_SHARK(WaterHabitat.SALTWATER, FishBodyShape.SHARK, "백상아리", 0.78f, 0.84f, 0.90f, 4.9f, 0.42f, false),
    REEF_SHARK(WaterHabitat.SALTWATER, FishBodyShape.SHARK, "산호 상어", 0.76f, 0.74f, 0.68f, 3.7f, 0.52f, false)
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
    val fish: List<FishActor>,
    val hotspotType: OceanHotspotType? = null,
    val freshwaterHotspotType: FreshwaterHotspotType? = null
)

data class AquaticUnitMeshes(
    val sleekVerts: FloatArray,
    val deepVerts: FloatArray,
    val rayVerts: FloatArray,
    val whaleVerts: FloatArray,
    val sharkVerts: FloatArray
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

        // --- 4. MAJESTIC OCEAN WHALE (Humpback / Blue Whale / Orca — GPU Vertical Fluke Mode 31.0!) ---
        val whale = FishVertBuf()
        // Sculpted 8-station robust whale body (broad rounded head at +1.05 -> tapered tail stock at -0.92)
        whale.addLoftedFishBody(
            zStations = floatArrayOf(1.06f, 0.82f, 0.46f, 0.10f, -0.26f, -0.58f, -0.82f, -0.96f),
            halfW     = floatArrayOf(0.08f, 0.23f, 0.29f, 0.27f, 0.21f, 0.13f, 0.075f, 0.055f),
            topY      = floatArrayOf(0.06f, 0.22f, 0.30f, 0.29f, 0.24f, 0.16f, 0.085f, 0.045f),
            botY      = floatArrayOf(-0.05f, -0.18f, -0.26f, -0.24f, -0.17f, -0.11f, -0.065f, -0.040f),
            dorsalR = 0.28f, dorsalG = 0.36f, dorsalB = 0.46f,
            bellyR  = 0.94f, bellyG  = 0.96f, bellyB  = 0.98f
        )
        // Curved Rear Dorsal Fin Ridge (authentic humpback / orca silhouette)
        whale.pushTri(0f, 0.23f, -0.16f, 0f, 0.42f, -0.36f, 0f, 0.16f, -0.46f, 0.26f, 0.34f, 0.44f, doubleSided = true)
        // Long Sweeping Pectoral Flippers (iconic humpback whale wing-like flippers!)
        for (side in floatArrayOf(-1f, 1f)) {
            val f0x = side * 0.24f; val f0y = -0.08f; val f0z = 0.42f
            val f1x = side * 0.78f; val f1y = -0.17f; val f1z = 0.06f
            val f2x = side * 0.68f; val f2y = -0.15f; val f2z = -0.08f
            val f3x = side * 0.22f; val f3y = -0.10f; val f3z = 0.12f
            if (side > 0f) {
                whale.pushTri(f0x, f0y, f0z, f1x, f1y, f1z, f2x, f2y, f2z, 0.72f, 0.78f, 0.84f, doubleSided = true)
                whale.pushTri(f0x, f0y, f0z, f2x, f2y, f2z, f3x, f3y, f3z, 0.78f, 0.84f, 0.90f, doubleSided = true)
            } else {
                whale.pushTri(f0x, f0y, f0z, f2x, f2y, f2z, f1x, f1y, f1z, 0.72f, 0.78f, 0.84f, doubleSided = true)
                whale.pushTri(f0x, f0y, f0z, f3x, f3y, f3z, f2x, f2y, f2z, 0.78f, 0.84f, 0.90f, doubleSided = true)
            }
            // Broad HORIZONTAL Whale Tail Fluke (Left & Right lobes with authentic central tail notch!)
            val t0x = 0f;           val t0y = 0.00f;  val t0z = -0.90f
            val t1x = side * 0.58f; val t1y = 0.02f;  val t1z = -1.26f
            val t2x = side * 0.34f; val t2y = 0.01f;  val t2z = -1.32f
            val t3x = side * 0.05f; val t3y = 0.00f;  val t3z = -1.16f
            if (side > 0f) {
                whale.pushTri(t0x, t0y, t0z, t1x, t1y, t1z, t2x, t2y, t2z, 0.24f, 0.32f, 0.42f, doubleSided = true)
                whale.pushTri(t0x, t0y, t0z, t2x, t2y, t2z, t3x, t3y, t3z, 0.28f, 0.36f, 0.46f, doubleSided = true)
            } else {
                whale.pushTri(t0x, t0y, t0z, t2x, t2y, t2z, t1x, t1y, t1z, 0.24f, 0.32f, 0.42f, doubleSided = true)
                whale.pushTri(t0x, t0y, t0z, t3x, t3y, t3z, t2x, t2y, t2z, 0.28f, 0.36f, 0.46f, doubleSided = true)
            }
        }

        // --- 5. PREDATORY OCEAN SHARK (Great White & Reef Shark — Slicing Dorsal Fin + S-Wave Mode 29.0!) ---
        val shark = FishVertBuf()
        // Muscular torpedo-shaped shark body with pointed overhanging snout (+0.96 -> -0.78)
        shark.addLoftedFishBody(
            zStations = floatArrayOf(0.96f, 0.72f, 0.38f, 0.02f, -0.32f, -0.60f, -0.78f),
            halfW     = floatArrayOf(0.025f, 0.135f, 0.185f, 0.165f, 0.115f, 0.062f, 0.028f),
            topY      = floatArrayOf(0.035f, 0.145f, 0.205f, 0.195f, 0.142f, 0.082f, 0.040f),
            botY      = floatArrayOf(-0.015f, -0.105f, -0.155f, -0.145f, -0.102f, -0.058f, -0.032f),
            dorsalR = 0.42f, dorsalG = 0.48f, dorsalB = 0.54f,
            bellyR  = 0.96f, bellyG  = 0.97f, bellyB  = 0.99f
        )
        // Iconic TALL Triangular Shark Dorsal Fin (cleanly slices ABOVE the ocean waves!)
        shark.pushTri(0f, 0.195f, 0.26f, 0f, 0.595f, -0.06f, 0f, 0.165f, -0.14f, 0.34f, 0.40f, 0.46f, doubleSided = true)
        // Secondary Rear Dorsal Fin
        shark.pushTri(0f, 0.105f, -0.38f, 0f, 0.225f, -0.50f, 0f, 0.075f, -0.56f, 0.38f, 0.44f, 0.50f, doubleSided = true)
        // Stiff Swept Shark Pectoral Fins, Pelvic Fins & Dark Eyes
        for (side in floatArrayOf(-1f, 1f)) {
            shark.pushTri(
                side * 0.15f, -0.065f, 0.38f,
                side * 0.56f, -0.155f, 0.04f,
                side * 0.15f, -0.085f, 0.08f,
                0.44f, 0.50f, 0.56f, doubleSided = true
            )
            // Pelvic fin
            shark.pushTri(
                side * 0.09f, -0.105f, -0.18f,
                side * 0.26f, -0.155f, -0.34f,
                side * 0.08f, -0.095f, -0.36f,
                0.56f, 0.60f, 0.64f, doubleSided = true
            )
            // Dark predatory shark eye
            shark.pushTri(
                side * 0.115f, 0.045f, 0.72f,
                side * 0.125f, 0.068f, 0.69f,
                side * 0.120f, 0.025f, 0.67f,
                0.06f, 0.06f, 0.08f, doubleSided = true
            )
        }
        // Authentic Asymmetrical Heterocercal Shark Caudal Tail Fin (taller upper lobe!)
        shark.pushTri(0f, 0.035f, -0.74f, 0f, 0.465f, -1.24f, 0f, 0.00f, -0.96f, 0.36f, 0.42f, 0.48f, doubleSided = true)
        shark.pushTri(0f, -0.030f, -0.74f, 0f, 0.00f, -0.96f, 0f, -0.285f, -1.08f, 0.42f, 0.48f, 0.54f, doubleSided = true)

        return AquaticUnitMeshes(sleek.toArray(), deep.toArray(), ray.toArray(), whale.toArray(), shark.toArray())
    }

    // =========================================================================
    // 2. WORLD-WIDE FRESHWATER & SALTWATER FISH SCHOOLS GENERATOR (MASSIVE DENSITY!)
    // =========================================================================
    private const val OCEAN_WATER_Y = -0.85f

    fun buildFishSchools(): List<FishSchool> {
        val schools = ArrayList<FishSchool>(320)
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
            scaleBoost: Float = 1.0f,
            shallowReef: Boolean = false,
            hotspotType: OceanHotspotType? = null,
            freshwaterHotspotType: FreshwaterHotspotType? = null
        ) {
            val fishList = ArrayList<FishActor>(count)
            val sBase = seedAcc++ * 67
            for (i in 0 until count) {
                val sp = speciesPool[(sBase + i) % speciesPool.size]
                val a = hash01(sBase, 10 + i) * TWO_PI
                val r = sqrt(hash01(sBase, 30 + i)) * radius * 0.58f
                val ox = cos(a) * r
                val oz = sin(a) * r
                val orbitRx = (radius * 0.22f + hash01(sBase, 50 + i) * radius * 0.28f).coerceIn(3.0f, 52.0f)
                val orbitRz = (radius * 0.20f + hash01(sBase, 70 + i) * radius * 0.26f).coerceIn(3.0f, 48.0f)
                val sc = sp.baseScale * scaleBoost * (0.84f + hash01(sBase, 90 + i) * 0.36f)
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
                val depth = when {
                    shallowReef -> 0.30f + hash01(sBase, 130 + i) * 0.72f
                    hotspotType == OceanHotspotType.MANTA_RAY_LAGOON -> 0.42f + hash01(sBase, 130 + i) * 0.95f
                    hotspotType == OceanHotspotType.GOLDEN_TUNA_FISHING_GROUND -> 0.38f + hash01(sBase, 130 + i) * 0.82f
                    hotspotType == OceanHotspotType.BLUEFIN_TUNA_ZONE -> 0.36f + hash01(sBase, 130 + i) * 0.48f
                    freshwaterHotspotType == FreshwaterHotspotType.KOI_SANCTUARY -> 0.18f + hash01(sBase, 130 + i) * 0.30f
                    freshwaterHotspotType == FreshwaterHotspotType.SALMON_RUN -> 0.24f + hash01(sBase, 130 + i) * 0.44f
                    freshwaterHotspotType == FreshwaterHotspotType.STURGEON_DEEP -> 0.48f + hash01(sBase, 130 + i) * 0.56f
                    freshwaterHotspotType == FreshwaterHotspotType.TROUT_RAPIDS -> 0.22f + hash01(sBase, 130 + i) * 0.40f
                    freshwaterHotspotType == FreshwaterHotspotType.MANDARIN_PERCH_HAVEN -> 0.28f + hash01(sBase, 130 + i) * 0.46f
                    isOcean -> 0.48f + hash01(sBase, 130 + i) * 1.15f
                    else -> 0.32f + hash01(sBase, 130 + i) * 0.64f
                }
                val cw = when {
                    hotspotType == OceanHotspotType.MANTA_RAY_LAGOON -> if (i % 5 == 0) -1f else 1f
                    hotspotType == OceanHotspotType.BLUEFIN_TUNA_ZONE -> if (i % 6 == 0) -1f else 1f
                    freshwaterHotspotType == FreshwaterHotspotType.SALMON_RUN -> if (i % 7 == 0) -1f else 1f
                    hash01(sBase, 150 + i) > 0.5f -> 1f
                    else -> -1f
                }
                val leapP = if (sp.canLeap) {
                    when {
                        hotspotType == OceanHotspotType.BLUEFIN_TUNA_ZONE -> 3.6f + hash01(sBase, 170 + i) * 3.2f
                        hotspotType == OceanHotspotType.GOLDEN_TUNA_FISHING_GROUND -> 4.2f + hash01(sBase, 170 + i) * 5.2f
                        freshwaterHotspotType == FreshwaterHotspotType.SALMON_RUN -> 3.4f + hash01(sBase, 170 + i) * 3.4f
                        freshwaterHotspotType == FreshwaterHotspotType.TROUT_RAPIDS -> 4.0f + hash01(sBase, 170 + i) * 3.4f
                        else -> 6.5f + hash01(sBase, 170 + i) * 8.5f
                    }
                } else 0f
                fishList.add(
                    FishActor(
                        species = sp,
                        localCx = ox,
                        localCz = oz,
                        orbitRx = orbitRx,
                        orbitRz = orbitRz,
                        orbitFreq = sp.swimSpeed * (0.70f + hash01(sBase, 190 + i) * 0.56f) / max(1f, sqrt(orbitRx * 0.12f)),
                        phase = hash01(sBase, 210 + i) * TWO_PI,
                        depthBelowWater = depth,
                        scale = sc,
                        tintR = tr, tintG = tg, tintB = tb,
                        clockwise = cw,
                        leapPeriod = leapP
                    )
                )
            }
            // Sort once by GPU mesh shape so AnnoGlRenderer switches VBOs at most 3x per school!
            fishList.sortBy { it.species.shape.ordinal }
            schools.add(FishSchool(id, habitat, cx, cz, waterY, radius, isOcean, fishList, hotspotType, freshwaterHotspotType))
        }

        // =====================================================================
        // A. FRESHWATER SCHOOLS ("민물고기") — MASSIVE DENSITY IN ALL LAKES & RIVERS!
        // =====================================================================
        val freshLakeAll = arrayOf(
            FishSpecies.KOI_CARP, FishSpecies.GOLDEN_CRUCIAN, FishSpecies.MANDARIN_PERCH,
            FishSpecies.RAINBOW_TROUT, FishSpecies.RIVER_BASS, FishSpecies.SILVER_DACE
        )
        val freshKoiShoal = arrayOf(
            FishSpecies.KOI_CARP, FishSpecies.GOLDEN_CRUCIAN, FishSpecies.SILVER_DACE, FishSpecies.MANDARIN_PERCH
        )
        val freshColdPool = arrayOf(
            FishSpecies.RAINBOW_TROUT, FishSpecies.RIVER_SALMON, FishSpecies.SILVER_DACE,
            FishSpecies.RIVER_BASS, FishSpecies.RIVER_STURGEON
        )
        val freshRiverAll = arrayOf(
            FishSpecies.RAINBOW_TROUT, FishSpecies.RIVER_SALMON, FishSpecies.SILVER_DACE,
            FishSpecies.KOI_CARP, FishSpecies.RIVER_BASS, FishSpecies.MANDARIN_PERCH, FishSpecies.RIVER_STURGEON
        )

        // 1. Inner Aurelia Emerald Lake (ambient shoals alongside its dedicated Koi Sanctuary hotspot!)
        if (WorldGeography.hasLockedCentralVillage) {
            addSchool(
                id = "fresh_emerald_lake_pier",
                habitat = WaterHabitat.FRESHWATER,
                cx = WorldGeography.LAKE_X - 42f,
                cz = WorldGeography.LAKE_Z + 22f,
                waterY = WorldGeography.lakeWaterY,
                radius = 20f,
                isOcean = false,
                speciesPool = freshKoiShoal,
                count = 16,
                scaleBoost = 0.96f
            )
            addSchool(
                id = "fresh_emerald_lake_north",
                habitat = WaterHabitat.FRESHWATER,
                cx = WorldGeography.LAKE_X + 14f,
                cz = WorldGeography.LAKE_Z - 26f,
                waterY = WorldGeography.lakeWaterY,
                radius = 24f,
                isOcean = false,
                speciesPool = arrayOf(FishSpecies.RAINBOW_TROUT, FishSpecies.RIVER_SALMON, FishSpecies.SILVER_DACE),
                count = 14,
                scaleBoost = 1.00f
            )
            addSchool(
                id = "fresh_emerald_lake_east",
                habitat = WaterHabitat.FRESHWATER,
                cx = WorldGeography.LAKE_X + 32f,
                cz = WorldGeography.LAKE_Z + 18f,
                waterY = WorldGeography.lakeWaterY,
                radius = 22f,
                isOcean = false,
                speciesPool = freshLakeAll,
                count = 14,
                scaleBoost = 0.98f
            )
        }

        // 2. ALL Expanded Lakes (moderate ambient fish so Freshwater Concentration Zones stand out sharply!)
        for (lake in WorldGeography.expandedLakes) {
            val isCold = lake.id.contains("nordheim")
            val isWarm = lake.id.contains("verdantia") || lake.id.contains("saharania")
            val mainPool = when {
                isCold -> freshColdPool
                isWarm -> arrayOf(FishSpecies.KOI_CARP, FishSpecies.GOLDEN_CRUCIAN, FishSpecies.MANDARIN_PERCH, FishSpecies.SILVER_DACE, FishSpecies.RIVER_BASS)
                else -> freshLakeAll
            }
            val subPool = if (isCold) arrayOf(FishSpecies.SILVER_DACE, FishSpecies.RAINBOW_TROUT, FishSpecies.RIVER_SALMON) else freshKoiShoal
            val baseR = minOf(lake.rx, lake.rz)
            addSchool(
                id = "fresh_${lake.id}_core",
                habitat = WaterHabitat.FRESHWATER,
                cx = lake.x,
                cz = lake.z,
                waterY = lake.waterY,
                radius = baseR * 0.56f,
                isOcean = false,
                speciesPool = mainPool,
                count = 14,
                scaleBoost = 1.42f
            )
            addSchool(
                id = "fresh_${lake.id}_shoal",
                habitat = WaterHabitat.FRESHWATER,
                cx = lake.x + lake.rx * 0.24f,
                cz = lake.z - lake.rz * 0.22f,
                waterY = lake.waterY,
                radius = baseR * 0.36f,
                isOcean = false,
                speciesPool = subPool,
                count = 10,
                scaleBoost = 1.32f
            )
        }

        // 3. ALL Expanded Rivers (moderate ambient shoals so river concentration zones pop dramatically!)
        for (river in WorldGeography.expandedRivers) {
            val isSouthHarborRiver = river.id == "river_south_sea"
            val sampleTs = if (isSouthHarborRiver) {
                floatArrayOf(0.05f, 0.09f, 0.13f, 0.17f, 0.21f, 0.26f, 0.33f, 0.42f, 0.52f, 0.62f, 0.72f, 0.82f)
            } else {
                floatArrayOf(0.14f, 0.28f, 0.42f, 0.56f, 0.70f, 0.84f)
            }
            val riverPool = when {
                river.id.contains("nordheim") -> freshColdPool
                river.id.contains("verdantia") -> arrayOf(FishSpecies.KOI_CARP, FishSpecies.MANDARIN_PERCH, FishSpecies.RIVER_BASS, FishSpecies.GOLDEN_CRUCIAN, FishSpecies.SILVER_DACE)
                else -> freshRiverAll
            }
            for ((ti, t) in sampleTs.withIndex()) {
                val rx = river.pointXAt(t)
                val rz = river.pointZAt(t)
                val wy = river.waterYAtT(t)
                val hw = river.effectiveHalfWidthAt(t)
                val nearVillage = abs(rx) < 750f && abs(rz) < 750f
                addSchool(
                    id = "fresh_${river.id}_$ti",
                    habitat = WaterHabitat.FRESHWATER,
                    cx = rx,
                    cz = rz,
                    waterY = wy,
                    radius = (hw * 0.52f).coerceIn(14f, 46f),
                    isOcean = false,
                    speciesPool = riverPool,
                    count = if (nearVillage) 16 else 12,
                    scaleBoost = if (nearVillage) 1.12f else 1.38f
                )
            }
        }

        // =====================================================================
        // B. SALTWATER / OCEAN SCHOOLS ("바닷물고기") — CORAL REEFS, COASTS & OCEANS!
        // =====================================================================
        fun findOceanSpot(startX: Float, startZ: Float, dirX: Float, dirZ: Float): FloatArray? {
            for (step in 0..34) {
                val px = startX + dirX * (step * 42f)
                val pz = startZ + dirZ * (step * 42f)
                val m = WorldGeography.continentMask(px, pz)
                if (m < -0.065f && m > -0.60f) return floatArrayOf(px, pz)
            }
            return null
        }

        val reefTropicalPool = arrayOf(
            FishSpecies.CLOWNFISH, FishSpecies.BLUE_TANG, FishSpecies.GOLD_BUTTERFLYFISH,
            FishSpecies.TROPICAL_REEF, FishSpecies.EMERALD_PARROTFISH, FishSpecies.REGAL_ANGELFISH
        )
        val reefOuterPool = arrayOf(
            FishSpecies.RED_SNAPPER, FishSpecies.MANTA_RAY, FishSpecies.MAHI_MAHI,
            FishSpecies.SILVER_SARDINE, FishSpecies.EMERALD_PARROTFISH, FishSpecies.BLUE_TANG
        )
        val pelagicPool = arrayOf(
            FishSpecies.BLUEFIN_TUNA, FishSpecies.MAHI_MAHI, FishSpecies.SILVER_SARDINE,
            FishSpecies.RED_SNAPPER, FishSpecies.MANTA_RAY
        )

        // 1. ALL 14 OCEAN CORAL REEF ZONES ("산호초 지대") — Teeming with vibrant Tropical Reef Fish & Manta Rays!
        for (reef in WorldGeography.coralReefSites) {
            val isHero = reef.id == "coral_hero"
            // Inner reef crown shoal swimming right above the colorful staghorn/table/brain corals!
            addSchool(
                id = "salt_reef_inner_${reef.id}",
                habitat = WaterHabitat.SALTWATER,
                cx = reef.x,
                cz = reef.z,
                waterY = OCEAN_WATER_Y,
                radius = reef.radius * 0.72f,
                isOcean = true,
                speciesPool = reefTropicalPool,
                count = if (isHero) 68 else 48,
                scaleBoost = if (reef.isAurelia) 1.32f else 1.48f,
                shallowReef = true
            )
            // Outer reef halo shoal of Manta Rays, Red Snappers, Sardine baitballs & Parrotfish!
            addSchool(
                id = "salt_reef_halo_${reef.id}",
                habitat = WaterHabitat.SALTWATER,
                cx = reef.x + reef.radius * 0.25f,
                cz = reef.z - reef.radius * 0.20f,
                waterY = OCEAN_WATER_Y,
                radius = reef.radius * 1.05f,
                isOcean = true,
                speciesPool = reefOuterPool,
                count = if (isHero) 48 else 36,
                scaleBoost = if (reef.isAurelia) 1.38f else 1.52f,
                shallowReef = true
            )
        }

        // 2. Right off the SE Salt Pan & Sugarcane Coastline (3 dense coastal shoals immediately visible!)
        run {
            val sp = WorldGeography.saltPanSite
            val off1 = findOceanSpot(sp.centerX, sp.centerZ, sp.toSeaX, sp.toSeaZ)
            if (off1 != null) {
                addSchool(
                    id = "salt_aurelia_saltpan_shore",
                    habitat = WaterHabitat.SALTWATER,
                    cx = off1[0], cz = off1[1], waterY = OCEAN_WATER_Y,
                    radius = 54f, isOcean = true,
                    speciesPool = pelagicPool,
                    count = 44, scaleBoost = 1.28f
                )
            }
            val sc = WorldGeography.sugarcaneSite
            val off2 = findOceanSpot(sc.centerX, sc.centerZ, sc.toSeaX, sc.toSeaZ)
            if (off2 != null) {
                addSchool(
                    id = "salt_aurelia_sugarcane_shore",
                    habitat = WaterHabitat.SALTWATER,
                    cx = off2[0], cz = off2[1], waterY = OCEAN_WATER_Y,
                    radius = 52f, isOcean = true,
                    speciesPool = arrayOf(FishSpecies.SILVER_SARDINE, FishSpecies.RED_SNAPPER, FishSpecies.CLOWNFISH, FishSpecies.BLUE_TANG, FishSpecies.MANTA_RAY),
                    count = 40, scaleBoost = 1.26f
                )
            }
        }

        // 3. 24 Coastal Sea Schools encircling the main landmass's ENTIRE 360° Ocean Coastline!
        val coastSearchStart = if (WorldGeography.isSupercontinentMode) 28000f else 2400f
        val coastSearchMax = if (WorldGeography.isSupercontinentMode) 82000f else 7200f
        val coastSearchStep = if (WorldGeography.isSupercontinentMode) 240f else 48f
        for (k in 0 until 24) {
            val ang = (k.toFloat() / 24f) * TWO_PI + 0.09f
            val dx = cos(ang); val dz = sin(ang)
            var r = coastSearchStart
            var hitX = 0f; var hitZ = 0f; var found = false
            while (r < coastSearchMax) {
                val px = dx * r; val pz = dz * r
                if (WorldGeography.continentMask(px, pz) < -0.075f) {
                    hitX = px + dx * 125f
                    hitZ = pz + dz * 125f
                    found = true
                    break
                }
                r += coastSearchStep
            }
            if (found) {
                val pool = when (k % 4) {
                    0 -> arrayOf(FishSpecies.BLUEFIN_TUNA, FishSpecies.SILVER_SARDINE, FishSpecies.RED_SNAPPER, FishSpecies.MANTA_RAY)
                    1 -> arrayOf(FishSpecies.MAHI_MAHI, FishSpecies.BLUE_TANG, FishSpecies.CLOWNFISH, FishSpecies.GOLD_BUTTERFLYFISH)
                    2 -> arrayOf(FishSpecies.SILVER_SARDINE, FishSpecies.BLUEFIN_TUNA, FishSpecies.MAHI_MAHI, FishSpecies.RED_SNAPPER)
                    else -> arrayOf(FishSpecies.EMERALD_PARROTFISH, FishSpecies.TROPICAL_REEF, FishSpecies.REGAL_ANGELFISH, FishSpecies.MANTA_RAY)
                }
                addSchool(
                    id = "salt_aurelia_coast_$k",
                    habitat = WaterHabitat.SALTWATER,
                    cx = hitX, cz = hitZ, waterY = OCEAN_WATER_Y,
                    radius = 60f, isOcean = true,
                    speciesPool = pool,
                    count = 36, scaleBoost = 1.38f
                )
            }
        }

        // 4. Pelagia Coral Reef Atoll + All 8 Outer-Continent Coastal Seas, Bays, Fjords & Ocean Straits!
        val oceanRegions = arrayOf(
            // Pelagia Emerald Atoll Outer Ring
            Triple("salt_pelagia_ring_1", floatArrayOf(WorldGeography.PELAGIA_X + 1000f, WorldGeography.PELAGIA_Z - 550f), reefTropicalPool),
            Triple("salt_pelagia_ring_2", floatArrayOf(WorldGeography.PELAGIA_X - 600f, WorldGeography.PELAGIA_Z + 750f), reefOuterPool),
            // Nordheim Central Fjord Sea
            Triple("salt_nordheim_fjord_1", floatArrayOf(-13200f + WorldGeography.NORDHEIM_DX, -10600f + WorldGeography.NORDHEIM_DZ), arrayOf(FishSpecies.BLUEFIN_TUNA, FishSpecies.SILVER_SARDINE, FishSpecies.RED_SNAPPER)),
            Triple("salt_nordheim_fjord_2", floatArrayOf(-11600f + WorldGeography.NORDHEIM_DX, -11200f + WorldGeography.NORDHEIM_DZ), pelagicPool),
            Triple("salt_nordheim_west", floatArrayOf(-18200f + WorldGeography.NORDHEIM_DX, -10200f + WorldGeography.NORDHEIM_DZ), arrayOf(FishSpecies.BLUEFIN_TUNA, FishSpecies.SILVER_SARDINE, FishSpecies.MANTA_RAY)),
            // Solaris Coastal Bays
            Triple("salt_solaris_bay_1", floatArrayOf(13200f + WorldGeography.SOLARIS_DX, -8400f + WorldGeography.SOLARIS_DZ), pelagicPool),
            Triple("salt_solaris_bay_2", floatArrayOf(16600f + WorldGeography.SOLARIS_DX, -15800f + WorldGeography.SOLARIS_DZ), arrayOf(FishSpecies.BLUEFIN_TUNA, FishSpecies.MANTA_RAY, FishSpecies.SILVER_SARDINE)),
            Triple("salt_solaris_south", floatArrayOf(14400f + WorldGeography.SOLARIS_DX, -6600f + WorldGeography.SOLARIS_DZ), reefOuterPool),
            // Saharania Warm Coastal Coves
            Triple("salt_saharania_cove_1", floatArrayOf(-10800f + WorldGeography.SAHARANIA_DX, 12800f + WorldGeography.SAHARANIA_DZ), pelagicPool),
            Triple("salt_saharania_cove_2", floatArrayOf(-17800f + WorldGeography.SAHARANIA_DX, 6400f + WorldGeography.SAHARANIA_DZ), reefOuterPool),
            Triple("salt_saharania_east", floatArrayOf(-9800f + WorldGeography.SAHARANIA_DX, 9600f + WorldGeography.SAHARANIA_DZ), reefTropicalPool),
            // Verdantia Turquoise Tropical Starfish Bays
            Triple("salt_verdantia_bay_1", floatArrayOf(14800f + WorldGeography.VERDANTIA_DX, 8200f + WorldGeography.VERDANTIA_DZ), reefTropicalPool),
            Triple("salt_verdantia_bay_2", floatArrayOf(11000f + WorldGeography.VERDANTIA_DX, 11400f + WorldGeography.VERDANTIA_DZ), reefOuterPool),
            Triple("salt_verdantia_bay_3", floatArrayOf(16600f + WorldGeography.VERDANTIA_DX, 12400f + WorldGeography.VERDANTIA_DZ), reefTropicalPool),
            // Sister Continents' Bays, Gulfs & Inland Sea (Valeria, Sylvania, Avalon, Eldoria)
            Triple("salt_valeria_bay_1", floatArrayOf(-1400f + WorldGeography.VALERIA_DX, -9400f + WorldGeography.VALERIA_DZ), pelagicPool),
            Triple("salt_valeria_bay_2", floatArrayOf(1800f + WorldGeography.VALERIA_DX, -9200f + WorldGeography.VALERIA_DZ), arrayOf(FishSpecies.SILVER_SARDINE, FishSpecies.BLUEFIN_TUNA, FishSpecies.RED_SNAPPER, FishSpecies.MAHI_MAHI)),
            Triple("salt_sylvania_gulf_1", floatArrayOf(-1800f + WorldGeography.SYLVANIA_DX, 8800f + WorldGeography.SYLVANIA_DZ), reefOuterPool),
            Triple("salt_sylvania_gulf_2", floatArrayOf(2200f + WorldGeography.SYLVANIA_DX, 9200f + WorldGeography.SYLVANIA_DZ), pelagicPool),
            Triple("salt_avalon_gulf_1", floatArrayOf(-16800f + WorldGeography.AVALON_DX, 2800f + WorldGeography.AVALON_DZ), pelagicPool),
            Triple("salt_avalon_gulf_2", floatArrayOf(-17600f + WorldGeography.AVALON_DX, -2600f + WorldGeography.AVALON_DZ), reefOuterPool),
            Triple("salt_eldoria_lagoon_1", floatArrayOf(21600f + WorldGeography.ELDORIA_DX, 400f + WorldGeography.ELDORIA_DZ), reefTropicalPool),
            Triple("salt_eldoria_lagoon_2", floatArrayOf(22800f + WorldGeography.ELDORIA_DX, -600f + WorldGeography.ELDORIA_DZ), reefOuterPool),
            // Open Inter-Continental Ocean Straits & Uninhabited Coral Atoll Reefs!
            Triple("salt_strait_nw", floatArrayOf(-7600f, -5800f), pelagicPool),
            Triple("salt_strait_ne", floatArrayOf(7600f, -5800f), pelagicPool),
            Triple("salt_strait_sw", floatArrayOf(-7600f, 5800f), pelagicPool),
            Triple("salt_strait_se", floatArrayOf(7600f, 5800f), reefOuterPool),
            Triple("salt_strait_n", floatArrayOf(0f, -7200f), pelagicPool),
            Triple("salt_strait_s", floatArrayOf(0f, 7200f), pelagicPool),
            Triple("salt_strait_w", floatArrayOf(-10400f, 0f), pelagicPool),
            Triple("salt_strait_e", floatArrayOf(9800f, -1200f), reefOuterPool),
            Triple("salt_uninhabited_atoll_e", floatArrayOf(15400f, -1600f), reefTropicalPool),
            Triple("salt_uninhabited_atoll_far_e", floatArrayOf(28400f, 6200f), reefTropicalPool),
            Triple("salt_uninhabited_lagoon_sw", floatArrayOf(-22200f, 18200f), reefOuterPool)
        )
        if (WorldGeography.currentMapMode == WorldMapMode.NINE_CONTINENTS) {
            for ((oid, pos, pool) in oceanRegions) {
                var cx = pos[0]; var cz = pos[1]
                if (WorldGeography.continentMask(cx, cz) > -0.05f) {
                    val moved = findOceanSpot(cx, cz, if (cx >= 0f) -0.7f else 0.7f, if (cz >= 0f) -0.7f else 0.7f)
                    if (moved != null) { cx = moved[0]; cz = moved[1] } else continue
                }
                addSchool(
                    id = oid,
                    habitat = WaterHabitat.SALTWATER,
                    cx = cx, cz = cz, waterY = OCEAN_WATER_Y,
                    radius = 68f, isOcean = true,
                    speciesPool = pool,
                    count = 28, scaleBoost = 1.44f
                )
            }
        }

        // 5. OCEAN CONCENTRATION ZONES ("바다 집중 구역") — ULTRA-DENSE SIGNATURE SCHOOLS!
        val mantaOnlyPool = arrayOf(FishSpecies.MANTA_RAY)
        val goldenTunaCorePool = arrayOf(
            FishSpecies.BLUEFIN_TUNA, FishSpecies.BLUEFIN_TUNA, FishSpecies.MAHI_MAHI,
            FishSpecies.SILVER_SARDINE, FishSpecies.SILVER_SARDINE, FishSpecies.RED_SNAPPER
        )
        val baitballPool = arrayOf(FishSpecies.SILVER_SARDINE, FishSpecies.SILVER_SARDINE, FishSpecies.RED_SNAPPER)
        val orcaPreyPool = arrayOf(FishSpecies.BLUEFIN_TUNA, FishSpecies.SILVER_SARDINE, FishSpecies.MAHI_MAHI)

        for (hz in WorldGeography.oceanHotspotZones) {
            when (hz.type) {
                OceanHotspotType.MANTA_RAY_LAGOON -> {
                    // Inner hypnotic Manta Ray spiral + outer wide-wingspan gliding halo (44 rays total!)
                    addSchool(
                        id = "hotspot_manta_inner_${hz.id}",
                        habitat = WaterHabitat.SALTWATER,
                        cx = hz.x, cz = hz.z, waterY = OCEAN_WATER_Y,
                        radius = hz.radius * 0.62f, isOcean = true,
                        speciesPool = mantaOnlyPool,
                        count = 24, scaleBoost = 1.24f,
                        hotspotType = hz.type
                    )
                    addSchool(
                        id = "hotspot_manta_outer_${hz.id}",
                        habitat = WaterHabitat.SALTWATER,
                        cx = hz.x, cz = hz.z, waterY = OCEAN_WATER_Y,
                        radius = hz.radius * 1.05f, isOcean = true,
                        speciesPool = mantaOnlyPool,
                        count = 20, scaleBoost = 1.38f,
                        hotspotType = hz.type
                    )
                }
                OceanHotspotType.GOLDEN_TUNA_FISHING_GROUND -> {
                    // Massive leaping Bluefin Tuna, Mahi-Mahi & Silver Sardine golden fishing ground (130 fish!)
                    addSchool(
                        id = "hotspot_tuna_core_${hz.id}",
                        habitat = WaterHabitat.SALTWATER,
                        cx = hz.x, cz = hz.z, waterY = OCEAN_WATER_Y,
                        radius = hz.radius * 0.72f, isOcean = true,
                        speciesPool = goldenTunaCorePool,
                        count = 76, scaleBoost = 1.54f,
                        hotspotType = hz.type
                    )
                    addSchool(
                        id = "hotspot_tuna_ring_${hz.id}",
                        habitat = WaterHabitat.SALTWATER,
                        cx = hz.x + hz.radius * 0.20f, cz = hz.z - hz.radius * 0.16f, waterY = OCEAN_WATER_Y,
                        radius = hz.radius * 1.04f, isOcean = true,
                        speciesPool = arrayOf(FishSpecies.BLUEFIN_TUNA, FishSpecies.MAHI_MAHI, FishSpecies.SILVER_SARDINE),
                        count = 54, scaleBoost = 1.48f,
                        hotspotType = hz.type
                    )
                }
                OceanHotspotType.TROPICAL_REEF_SWARM -> {
                    // Kaleidoscope swarm of 122 tropical reef fish!
                    addSchool(
                        id = "hotspot_tropical_core_${hz.id}",
                        habitat = WaterHabitat.SALTWATER,
                        cx = hz.x, cz = hz.z, waterY = OCEAN_WATER_Y,
                        radius = hz.radius * 0.68f, isOcean = true,
                        speciesPool = reefTropicalPool,
                        count = 74, scaleBoost = 1.52f,
                        shallowReef = true,
                        hotspotType = hz.type
                    )
                    addSchool(
                        id = "hotspot_tropical_outer_${hz.id}",
                        habitat = WaterHabitat.SALTWATER,
                        cx = hz.x - hz.radius * 0.18f, cz = hz.z + hz.radius * 0.18f, waterY = OCEAN_WATER_Y,
                        radius = hz.radius * 1.02f, isOcean = true,
                        speciesPool = reefOuterPool,
                        count = 48, scaleBoost = 1.46f,
                        shallowReef = true,
                        hotspotType = hz.type
                    )
                }
                OceanHotspotType.SHARK_TERRITORY -> {
                    // Dense swirling sardine/snapper baitball right inside the shark patrol circle!
                    addSchool(
                        id = "hotspot_shark_baitball_${hz.id}",
                        habitat = WaterHabitat.SALTWATER,
                        cx = hz.x, cz = hz.z, waterY = OCEAN_WATER_Y,
                        radius = hz.radius * 0.42f, isOcean = true,
                        speciesPool = baitballPool,
                        count = 52, scaleBoost = 1.32f,
                        hotspotType = hz.type
                    )
                }
                OceanHotspotType.ORCA_HUNTING_GROUNDS -> {
                    // Fast tuna & sardine prey school chased by the Orca hunting pack!
                    addSchool(
                        id = "hotspot_orca_prey_${hz.id}",
                        habitat = WaterHabitat.SALTWATER,
                        cx = hz.x, cz = hz.z, waterY = OCEAN_WATER_Y,
                        radius = hz.radius * 0.46f, isOcean = true,
                        speciesPool = orcaPreyPool,
                        count = 46, scaleBoost = 1.36f,
                        hotspotType = hz.type
                    )
                }
                OceanHotspotType.BLUEFIN_TUNA_ZONE -> {
                    // Pure dedicated Bluefin Tuna torpedo vortex + outer racing ring (104 pure Bluefin Tuna!)
                    val bluefinOnlyPool = arrayOf(FishSpecies.BLUEFIN_TUNA)
                    addSchool(
                        id = "hotspot_bluefin_core_${hz.id}",
                        habitat = WaterHabitat.SALTWATER,
                        cx = hz.x, cz = hz.z, waterY = OCEAN_WATER_Y,
                        radius = hz.radius * 0.68f, isOcean = true,
                        speciesPool = bluefinOnlyPool,
                        count = 60, scaleBoost = 1.62f,
                        hotspotType = hz.type
                    )
                    addSchool(
                        id = "hotspot_bluefin_ring_${hz.id}",
                        habitat = WaterHabitat.SALTWATER,
                        cx = hz.x + hz.radius * 0.14f, cz = hz.z - hz.radius * 0.14f, waterY = OCEAN_WATER_Y,
                        radius = hz.radius * 1.04f, isOcean = true,
                        speciesPool = bluefinOnlyPool,
                        count = 44, scaleBoost = 1.54f,
                        hotspotType = hz.type
                    )
                }
                OceanHotspotType.WHALE_SANCTUARY -> {
                    // Shimmering silver krill/sardine feeding cloud beneath the concentrated whale pod!
                    addSchool(
                        id = "hotspot_whale_krill_${hz.id}",
                        habitat = WaterHabitat.SALTWATER,
                        cx = hz.x, cz = hz.z, waterY = OCEAN_WATER_Y,
                        radius = hz.radius * 0.45f, isOcean = true,
                        speciesPool = arrayOf(FishSpecies.SILVER_SARDINE),
                        count = 34, scaleBoost = 1.18f,
                        hotspotType = hz.type
                    )
                }
            }
        }

        // 6. FRESHWATER CONCENTRATION ZONES ("민물 집중 구역") — ULTRA-DENSE SIGNATURE FRESHWATER SCHOOLS!
        val koiOnlyPool = arrayOf(FishSpecies.KOI_CARP)
        val koiCrucianPool = arrayOf(FishSpecies.KOI_CARP, FishSpecies.KOI_CARP, FishSpecies.GOLDEN_CRUCIAN)
        val salmonOnlyPool = arrayOf(FishSpecies.RIVER_SALMON)
        val sturgeonOnlyPool = arrayOf(FishSpecies.RIVER_STURGEON)
        val troutOnlyPool = arrayOf(FishSpecies.RAINBOW_TROUT)
        val troutDacePool = arrayOf(FishSpecies.RAINBOW_TROUT, FishSpecies.RAINBOW_TROUT, FishSpecies.SILVER_DACE)
        val perchOnlyPool = arrayOf(FishSpecies.MANDARIN_PERCH)
        val perchBassPool = arrayOf(FishSpecies.MANDARIN_PERCH, FishSpecies.MANDARIN_PERCH, FishSpecies.RIVER_BASS)

        for (fz in WorldGeography.freshwaterHotspotZones) {
            when (fz.type) {
                FreshwaterHotspotType.KOI_SANCTUARY -> {
                    addSchool(
                        id = "fresh_hotspot_koi_core_${fz.id}",
                        habitat = WaterHabitat.FRESHWATER,
                        cx = fz.x, cz = fz.z, waterY = fz.waterY,
                        radius = fz.radius * 0.70f, isOcean = false,
                        speciesPool = koiOnlyPool,
                        count = 54, scaleBoost = 1.38f,
                        freshwaterHotspotType = fz.type
                    )
                    addSchool(
                        id = "fresh_hotspot_koi_ring_${fz.id}",
                        habitat = WaterHabitat.FRESHWATER,
                        cx = fz.x + fz.radius * 0.16f, cz = fz.z - fz.radius * 0.14f, waterY = fz.waterY,
                        radius = fz.radius * 1.02f, isOcean = false,
                        speciesPool = koiCrucianPool,
                        count = 30, scaleBoost = 1.30f,
                        freshwaterHotspotType = fz.type
                    )
                }
                FreshwaterHotspotType.SALMON_RUN -> {
                    addSchool(
                        id = "fresh_hotspot_salmon_core_${fz.id}",
                        habitat = WaterHabitat.FRESHWATER,
                        cx = fz.x, cz = fz.z, waterY = fz.waterY,
                        radius = fz.radius * 0.72f, isOcean = false,
                        speciesPool = salmonOnlyPool,
                        count = 52, scaleBoost = 1.48f,
                        freshwaterHotspotType = fz.type
                    )
                    addSchool(
                        id = "fresh_hotspot_salmon_run_${fz.id}",
                        habitat = WaterHabitat.FRESHWATER,
                        cx = fz.x - fz.radius * 0.15f, cz = fz.z + fz.radius * 0.15f, waterY = fz.waterY,
                        radius = fz.radius * 1.04f, isOcean = false,
                        speciesPool = salmonOnlyPool,
                        count = 36, scaleBoost = 1.42f,
                        freshwaterHotspotType = fz.type
                    )
                }
                FreshwaterHotspotType.STURGEON_DEEP -> {
                    addSchool(
                        id = "fresh_hotspot_sturgeon_deep_${fz.id}",
                        habitat = WaterHabitat.FRESHWATER,
                        cx = fz.x, cz = fz.z, waterY = fz.waterY,
                        radius = fz.radius * 0.88f, isOcean = false,
                        speciesPool = sturgeonOnlyPool,
                        count = 28, scaleBoost = 1.68f,
                        freshwaterHotspotType = fz.type
                    )
                }
                FreshwaterHotspotType.TROUT_RAPIDS -> {
                    addSchool(
                        id = "fresh_hotspot_trout_core_${fz.id}",
                        habitat = WaterHabitat.FRESHWATER,
                        cx = fz.x, cz = fz.z, waterY = fz.waterY,
                        radius = fz.radius * 0.70f, isOcean = false,
                        speciesPool = troutOnlyPool,
                        count = 56, scaleBoost = 1.40f,
                        freshwaterHotspotType = fz.type
                    )
                    addSchool(
                        id = "fresh_hotspot_trout_shoal_${fz.id}",
                        habitat = WaterHabitat.FRESHWATER,
                        cx = fz.x + fz.radius * 0.14f, cz = fz.z + fz.radius * 0.14f, waterY = fz.waterY,
                        radius = fz.radius * 1.00f, isOcean = false,
                        speciesPool = troutDacePool,
                        count = 28, scaleBoost = 1.34f,
                        freshwaterHotspotType = fz.type
                    )
                }
                FreshwaterHotspotType.MANDARIN_PERCH_HAVEN -> {
                    addSchool(
                        id = "fresh_hotspot_perch_core_${fz.id}",
                        habitat = WaterHabitat.FRESHWATER,
                        cx = fz.x, cz = fz.z, waterY = fz.waterY,
                        radius = fz.radius * 0.72f, isOcean = false,
                        speciesPool = perchOnlyPool,
                        count = 50, scaleBoost = 1.38f,
                        freshwaterHotspotType = fz.type
                    )
                    addSchool(
                        id = "fresh_hotspot_perch_ring_${fz.id}",
                        habitat = WaterHabitat.FRESHWATER,
                        cx = fz.x - fz.radius * 0.16f, cz = fz.z - fz.radius * 0.14f, waterY = fz.waterY,
                        radius = fz.radius * 1.00f, isOcean = false,
                        speciesPool = perchBassPool,
                        count = 28, scaleBoost = 1.32f,
                        freshwaterHotspotType = fz.type
                    )
                }
            }
        }

        return schools
    }

    // =========================================================================
    // 3. OCEAN MEGAFAUNA: CONCENTRATED HOTSPOT PODS ("고래/상어/범고래 출몰 구역")
    //    + SPARSE AMBIENT ROAMERS — Strictly Saltwater / Deep Ocean ONLY!
    // =========================================================================
    fun buildOceanMegafaunaSchools(): List<FishSchool> {
        val pods = ArrayList<FishSchool>(48)
        var seedAcc = 9200

        fun findDeepOceanSpot(startX: Float, startZ: Float, dirX: Float, dirZ: Float): FloatArray? {
            for (step in 0..36) {
                val px = startX + dirX * (step * 58f)
                val pz = startZ + dirZ * (step * 58f)
                if (WorldGeography.continentMask(px, pz) < -0.18f) return floatArrayOf(px, pz)
            }
            return null
        }

        fun addMegafaunaPod(
            id: String,
            cx: Float,
            cz: Float,
            radius: Float,
            speciesList: Array<FishSpecies>,
            hotspotType: OceanHotspotType? = null,
            seedOverride: Int? = null
        ) {
            val sBase = seedOverride ?: (seedAcc++ * 79)
            val list = ArrayList<FishActor>(speciesList.size)
            val n = max(1, speciesList.size)
            for (i in speciesList.indices) {
                val sp = speciesList[i]
                val isWhale = sp.shape == FishBodyShape.WHALE
                val isConcentrated = hotspotType != null
                val a = (i.toFloat() / n) * TWO_PI + hash01(sBase, 10 + i) * (if (isConcentrated) 0.42f else 0.8f)
                val tier = if (isConcentrated && n >= 12) {
                    // Distribute concentrated pods across inner + mid + outer concentric bands so the whole zone teems with life!
                    when (i % 3) {
                        0 -> 0.16f + hash01(sBase, 30 + i) * 0.24f
                        1 -> 0.38f + hash01(sBase, 30 + i) * 0.26f
                        else -> 0.58f + hash01(sBase, 30 + i) * 0.24f
                    }
                } else {
                    0.25f + hash01(sBase, 30 + i) * 0.45f
                }
                val r = tier * radius
                val orbitRx = if (isWhale) {
                    if (isConcentrated) {
                        (radius * 0.30f + hash01(sBase, 50 + i) * radius * 0.42f).coerceIn(38f, 155f)
                    } else {
                        (radius * 0.55f + hash01(sBase, 50 + i) * radius * 0.35f).coerceIn(48f, 145f)
                    }
                } else {
                    if (isConcentrated) {
                        (radius * 0.24f + hash01(sBase, 50 + i) * radius * 0.40f).coerceIn(24f, 96f)
                    } else {
                        (radius * 0.36f + hash01(sBase, 50 + i) * radius * 0.32f).coerceIn(28f, 88f)
                    }
                }
                val orbitRz = orbitRx * (0.72f + hash01(sBase, 70 + i) * 0.45f)
                val sc = sp.baseScale * (0.86f + hash01(sBase, 90 + i) * 0.30f)
                // Whales cruise majestically near/breaking the surface; sharks cruise with tall dorsal fin slicing waves!
                val depth = when {
                    isWhale && hotspotType == OceanHotspotType.WHALE_SANCTUARY -> 0.95f + hash01(sBase, 110 + i) * 1.05f
                    isWhale && hotspotType == OceanHotspotType.ORCA_HUNTING_GROUNDS -> 0.85f + hash01(sBase, 110 + i) * 0.85f
                    isWhale -> 1.25f + hash01(sBase, 110 + i) * 1.15f
                    hotspotType == OceanHotspotType.SHARK_TERRITORY -> 0.38f + hash01(sBase, 110 + i) * 0.38f
                    else -> 0.58f + hash01(sBase, 110 + i) * 0.48f
                }
                val cw = when (hotspotType) {
                    OceanHotspotType.SHARK_TERRITORY -> if (i % 4 == 0) -1f else 1f
                    OceanHotspotType.ORCA_HUNTING_GROUNDS -> if (i % 2 == 0) 1f else -1f
                    else -> if (hash01(sBase, 130 + i) > 0.5f) 1f else -1f
                }
                val leapP = if (sp.canLeap) {
                    when (hotspotType) {
                        OceanHotspotType.WHALE_SANCTUARY -> 10.5f + hash01(sBase, 150 + i) * 8.5f
                        OceanHotspotType.ORCA_HUNTING_GROUNDS -> 9.0f + hash01(sBase, 150 + i) * 7.5f
                        else -> 14.5f + hash01(sBase, 150 + i) * 12.0f
                    }
                } else 0f
                val freq = sp.swimSpeed * (0.78f + hash01(sBase, 170 + i) * 0.38f) / max(1f, sqrt(orbitRx * 0.055f))
                val phase = if (isConcentrated) {
                    // Evenly stagger initial phases across [0, 2π] so breaches & surfacing are continuously active!
                    (i.toFloat() / n) * TWO_PI + hash01(sBase, 190 + i) * 0.55f
                } else {
                    hash01(sBase, 190 + i) * TWO_PI
                }
                list.add(
                    FishActor(
                        species = sp,
                        localCx = cos(a) * r * (if (isConcentrated) 0.52f else 0.38f),
                        localCz = sin(a) * r * (if (isConcentrated) 0.52f else 0.38f),
                        orbitRx = orbitRx,
                        orbitRz = orbitRz,
                        orbitFreq = freq,
                        phase = phase,
                        depthBelowWater = depth,
                        scale = sc,
                        tintR = sp.tintR, tintG = sp.tintG, tintB = sp.tintB,
                        clockwise = cw,
                        leapPeriod = leapP
                    )
                )
            }
            list.sortBy { it.species.shape.ordinal }
            pods.add(FishSchool(id, WaterHabitat.SALTWATER, cx, cz, OCEAN_WATER_Y, radius, isOcean = true, fish = list, hotspotType = hotspotType))
        }

        // 1. CONCENTRATED OCEAN HOTSPOT PODS ("바다 집중 구역") — SIGNATURE SPECIES CONCENTRATION!
        for (hz in WorldGeography.oceanHotspotZones) {
            val isHero = hz.id.endsWith("_hero")
            when (hz.type) {
                OceanHotspotType.WHALE_SANCTUARY -> {
                    val total = if (isHero) 24 else 20
                    val whalePod = Array(total) { idx ->
                        when {
                            idx % 3 == 0 -> FishSpecies.BLUE_WHALE
                            else -> FishSpecies.HUMPBACK_WHALE
                        }
                    }
                    addMegafaunaPod(
                        id = "mega_hotspot_${hz.id}",
                        cx = hz.x, cz = hz.z, radius = hz.radius,
                        speciesList = whalePod,
                        hotspotType = hz.type,
                        seedOverride = hz.seed * 83
                    )
                }
                OceanHotspotType.SHARK_TERRITORY -> {
                    val total = if (isHero) 24 else 22
                    val sharkPack = Array(total) { idx ->
                        if (idx % 3 == 0) FishSpecies.REEF_SHARK else FishSpecies.GREAT_WHITE_SHARK
                    }
                    addMegafaunaPod(
                        id = "mega_hotspot_${hz.id}",
                        cx = hz.x, cz = hz.z, radius = hz.radius,
                        speciesList = sharkPack,
                        hotspotType = hz.type,
                        seedOverride = hz.seed * 83
                    )
                }
                OceanHotspotType.ORCA_HUNTING_GROUNDS -> {
                    val total = 20
                    val orcaPack = Array(total) { FishSpecies.ORCA_WHALE }
                    addMegafaunaPod(
                        id = "mega_hotspot_${hz.id}",
                        cx = hz.x, cz = hz.z, radius = hz.radius,
                        speciesList = orcaPack,
                        hotspotType = hz.type,
                        seedOverride = hz.seed * 83
                    )
                }
                OceanHotspotType.TROPICAL_REEF_SWARM -> {
                    addMegafaunaPod(
                        id = "mega_hotspot_${hz.id}_perimeter",
                        cx = hz.x, cz = hz.z, radius = hz.radius * 1.18f,
                        speciesList = arrayOf(FishSpecies.REEF_SHARK, FishSpecies.REEF_SHARK, FishSpecies.REEF_SHARK),
                        hotspotType = hz.type,
                        seedOverride = hz.seed * 83
                    )
                }
                OceanHotspotType.MANTA_RAY_LAGOON,
                OceanHotspotType.GOLDEN_TUNA_FISHING_GROUND,
                OceanHotspotType.BLUEFIN_TUNA_ZONE -> {
                    // Pure Manta Ray / Golden Tuna / Bluefin Tuna showcase zones — no competing megafauna crowding them out!
                }
            }
        }

        // Patrolling Reef Sharks circling the outer perimeter of the Hero Coral Reef Sanctuary
        val heroReef = WorldGeography.coralReefSites[0]
        addMegafaunaPod(
            id = "mega_hero_coral_reef_sharks",
            cx = heroReef.x, cz = heroReef.z, radius = heroReef.radius * 1.15f,
            speciesList = arrayOf(FishSpecies.REEF_SHARK, FishSpecies.REEF_SHARK, FishSpecies.REEF_SHARK)
        )

        // 2. Sparse Ambient Offshore Roamers (only 1-2 solitary roamers per sector so Concentration Zones stand out!)
        if (WorldGeography.hasLockedCentralVillage) {
            val megaSearchStart = if (WorldGeography.isSupercontinentMode) 30000f else 2800f
            val megaSearchMax = if (WorldGeography.isSupercontinentMode) 84000f else 7600f
            val megaSearchStep = if (WorldGeography.isSupercontinentMode) 280f else 64f
            for (k in 0 until 6) {
                val ang = (k.toFloat() / 6f) * TWO_PI + 0.58f
                val dx = cos(ang); val dz = sin(ang)
                var r = megaSearchStart
                var hitX = 0f; var hitZ = 0f; var found = false
                while (r < megaSearchMax) {
                    val px = dx * r; val pz = dz * r
                    if (WorldGeography.continentMask(px, pz) < -0.22f) {
                        hitX = px + dx * 240f
                        hitZ = pz + dz * 240f
                        found = true
                        break
                    }
                    r += megaSearchStep
                }
                if (found && WorldGeography.findOceanHotspotAt(hitX, hitZ, extraRadius = 260f) == null) {
                    val spPool = when (k % 3) {
                        0 -> arrayOf(FishSpecies.HUMPBACK_WHALE, FishSpecies.REEF_SHARK)
                        1 -> arrayOf(FishSpecies.ORCA_WHALE, FishSpecies.GREAT_WHITE_SHARK)
                        else -> arrayOf(FishSpecies.GREAT_WHITE_SHARK, FishSpecies.REEF_SHARK)
                    }
                    addMegafaunaPod("mega_ambient_ring_$k", hitX, hitZ, 115f, spPool)
                }
            }
        }

        // 3. Sparse Inter-Continental Ambient Roamers (NINE_CONTINENTS straits only, avoiding hotspots)
        if (WorldGeography.currentMapMode == WorldMapMode.NINE_CONTINENTS) {
            val ambientStraits = arrayOf(
                Triple("mega_strait_nw", floatArrayOf(-7600f, -5600f), arrayOf(FishSpecies.BLUE_WHALE, FishSpecies.ORCA_WHALE)),
                Triple("mega_strait_ne", floatArrayOf(7600f, -5600f), arrayOf(FishSpecies.HUMPBACK_WHALE, FishSpecies.GREAT_WHITE_SHARK)),
                Triple("mega_strait_sw", floatArrayOf(-7600f, 5600f), arrayOf(FishSpecies.HUMPBACK_WHALE, FishSpecies.REEF_SHARK)),
                Triple("mega_strait_se", floatArrayOf(7600f, 5600f), arrayOf(FishSpecies.ORCA_WHALE, FishSpecies.GREAT_WHITE_SHARK)),
                Triple("mega_uninhabited_east_sea", floatArrayOf(27200f, 3400f), arrayOf(FishSpecies.BLUE_WHALE, FishSpecies.REEF_SHARK)),
                Triple("mega_uninhabited_west_sea", floatArrayOf(-18200f, -2400f), arrayOf(FishSpecies.ORCA_WHALE, FishSpecies.GREAT_WHITE_SHARK))
            )
            for ((pid, pos, pool) in ambientStraits) {
                var cx = pos[0]; var cz = pos[1]
                if (WorldGeography.continentMask(cx, cz) > -0.15f) {
                    val moved = findDeepOceanSpot(cx, cz, if (cx >= 0f) -0.7f else 0.7f, if (cz >= 0f) -0.7f else 0.7f)
                    if (moved != null) { cx = moved[0]; cz = moved[1] } else continue
                }
                if (WorldGeography.findOceanHotspotAt(cx, cz, extraRadius = 260f) != null) continue
                addMegafaunaPod(pid, cx, cz, 125f, pool)
            }
        }

        return pods
    }
}
