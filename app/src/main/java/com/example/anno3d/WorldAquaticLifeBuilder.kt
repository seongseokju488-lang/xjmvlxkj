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
    SLEEK_SWIMMER, // Streamlined trout, salmon, bass, dace, bluefin tuna, mahi-mahi (S-wave mode 29.0)
    DEEP_BODIED,   // Deep-bodied golden crucian, mandarin perch, snapper, tropical reef fish (S-wave mode 29.0)
    KOI,           // Ornamental Nishikigoi Carp with sensory barbels & flowing silk fins (S-wave mode 29.0)
    STURGEON,      // Armored freshwater Sturgeon with bony scutes, rostrum & chin barbels (S-wave mode 29.0)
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
    KOI_CARP(WaterHabitat.FRESHWATER, FishBodyShape.KOI, "비단잉어", 1.00f, 0.44f, 0.14f, 1.42f, 0.42f, false),
    GOLDEN_CRUCIAN(WaterHabitat.FRESHWATER, FishBodyShape.DEEP_BODIED, "황금 붕어", 1.00f, 0.78f, 0.24f, 1.18f, 0.48f, false),
    MANDARIN_PERCH(WaterHabitat.FRESHWATER, FishBodyShape.DEEP_BODIED, "황금 쏘가리", 0.84f, 0.86f, 0.34f, 1.34f, 0.52f, false),
    RAINBOW_TROUT(WaterHabitat.FRESHWATER, FishBodyShape.SLEEK_SWIMMER, "무지개 송어", 0.78f, 0.90f, 0.96f, 1.32f, 0.62f, true),
    RIVER_SALMON(WaterHabitat.FRESHWATER, FishBodyShape.SLEEK_SWIMMER, "강 연어", 0.96f, 0.60f, 0.54f, 1.50f, 0.68f, true),
    RIVER_BASS(WaterHabitat.FRESHWATER, FishBodyShape.SLEEK_SWIMMER, "쏘가리", 0.64f, 0.82f, 0.46f, 1.28f, 0.50f, false),
    SILVER_DACE(WaterHabitat.FRESHWATER, FishBodyShape.SLEEK_SWIMMER, "은빛 피라미", 0.86f, 0.95f, 1.00f, 0.98f, 0.78f, true),
    RIVER_STURGEON(WaterHabitat.FRESHWATER, FishBodyShape.STURGEON, "민물 철갑상어", 0.70f, 0.75f, 0.80f, 1.96f, 0.38f, false),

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
    val koiVerts: FloatArray,
    val sturgeonVerts: FloatArray,
    val rayVerts: FloatArray,
    val whaleVerts: FloatArray,
    val sharkVerts: FloatArray
)

/**
 * Builds ultra-precision sculpted 3D Freshwater & Saltwater Fish meshes and populates synchronized
 * swimming fish schools across ALL freshwater rivers, lakes, coral reefs, coastal seas & open oceans!
 *
 * - **Freshwater (민물고기)**: Emerald Lake, all Expanded Lakes across every continent, and
 *   all Expanded Rivers — featuring photorealistic iridescent scales, multi-ray pleated fins,
 *   3D domed glossy eyes with specular catchlights, sculpted operculum gill plates, Koi barbels,
 *   and armored Sturgeon bony scutes!
 * - **Saltwater (바닷물고기)**: 360° Aurelia coastal waters, Coral Reefs, Fjords, Bays & Open Oceans!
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
    // 1. ULTRA-PRECISION 3D FISH MESH BUILDER (11-FLOAT FORMAT FOR GPU SWIM SHADERS)
    // =========================================================================
    private class FishVertBuf {
        var data = FloatArray(3072 * VERTEX_FLOATS)
        var size = 0

        private fun ensure(addFloats: Int) {
            val need = size + addFloats
            if (need > data.size) data = data.copyOf(max(data.size * 2, need))
        }

        fun pushVert(
            px: Float, py: Float, pz: Float,
            nx: Float, ny: Float, nz: Float,
            u: Float, v: Float,
            sr: Float, sg: Float, sb: Float
        ) {
            val len = sqrt(nx * nx + ny * ny + nz * nz)
            val ux = if (len > 1e-6f) nx / len else 0f
            val uy = if (len > 1e-6f) ny / len else 1f
            val uz = if (len > 1e-6f) nz / len else 0f
            ensure(VERTEX_FLOATS)
            data[size++] = px; data[size++] = py; data[size++] = pz
            data[size++] = ux; data[size++] = uy; data[size++] = uz
            data[size++] = u; data[size++] = v
            data[size++] = lin(sr); data[size++] = lin(sg); data[size++] = lin(sb)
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

        /** Smooth-shaded ellipsoid for 3D glossy eyeballs, iris rings, specular catchlights, bony scutes & lips. */
        fun addSmoothEllipsoid(
            cx: Float, cy: Float, cz: Float,
            rx: Float, ry: Float, rz: Float,
            sr: Float, sg: Float, sb: Float,
            stacks: Int = 5,
            slices: Int = 8,
            uBase: Float = 0.12f,
            vBase: Float = 0.12f,
            uvSpan: Float = 0.76f
        ) {
            for (st in 0 until stacks) {
                val phi0 = -PI.toFloat() * 0.5f + PI.toFloat() * st / stacks
                val phi1 = -PI.toFloat() * 0.5f + PI.toFloat() * (st + 1) / stacks
                val v0 = vBase + (st.toFloat() / stacks) * uvSpan
                val v1 = vBase + ((st + 1).toFloat() / stacks) * uvSpan
                val c0 = cos(phi0); val s0 = sin(phi0)
                val c1 = cos(phi1); val s1 = sin(phi1)
                for (sl in 0 until slices) {
                    val th0 = TWO_PI * sl / slices
                    val th1 = TWO_PI * (sl + 1) / slices
                    val u0 = uBase + (sl.toFloat() / slices) * uvSpan
                    val u1 = uBase + ((sl + 1).toFloat() / slices) * uvSpan
                    val ct0 = cos(th0); val st0 = sin(th0)
                    val ct1 = cos(th1); val st1 = sin(th1)

                    fun emitPt(cp: Float, sp: Float, ct: Float, stSin: Float, u: Float, v: Float) {
                        val vx = cx + rx * cp * ct
                        val vy = cy + ry * sp
                        val vz = cz + rz * cp * stSin
                        val nx = (cp * ct) / max(1e-4f, rx)
                        val ny = sp / max(1e-4f, ry)
                        val nz = (cp * stSin) / max(1e-4f, rz)
                        val shade = (0.86f + 0.14f * sp).coerceIn(0.72f, 1.04f)
                        pushVert(vx, vy, vz, nx, ny, nz, u, v, sr * shade, sg * shade, sb * shade)
                    }

                    if (st > 0) {
                        emitPt(c0, s0, ct0, st0, u0, v0)
                        emitPt(c0, s0, ct1, st1, u1, v0)
                        emitPt(c1, s1, ct1, st1, u1, v1)
                    }
                    if (st < stacks - 1) {
                        emitPt(c0, s0, ct0, st0, u0, v0)
                        emitPt(c1, s1, ct1, st1, u1, v1)
                        emitPt(c1, s1, ct0, st0, u0, v1)
                    }
                }
            }
        }

        /**
         * Ultra-precision smooth-shaded 16-slice hydrodynamically lofted fish torso with analytical
         * outward normals, overlapping scale UV mapping, operculum crease shading & lateral iridescence.
         */
        fun addSmoothLoftedFishBody(
            zStations: FloatArray,
            halfW: FloatArray,
            topY: FloatArray,
            botY: FloatArray,
            dorsalR: Float, dorsalG: Float, dorsalB: Float,
            lateralR: Float, lateralG: Float, lateralB: Float,
            bellyR: Float, bellyG: Float, bellyB: Float,
            gillZ: Float,
            slices: Int = 16,
            scaleURepeat: Float = 2.2f,
            scaleVRepeat: Float = 3.2f,
            pentagonalFlatten: Float = 0.0f,
            koiSaddleGlow: Boolean = false
        ) {
            val n = zStations.size
            val zFront = zStations.first()
            val zBack = zStations.last()
            val zSpan = max(1e-4f, zFront - zBack)

            // Precompute all station-ring positions & analytical smooth normals
            val pxArr = Array(n) { FloatArray(slices) }
            val pyArr = Array(n) { FloatArray(slices) }
            val pzArr = Array(n) { FloatArray(slices) }
            val nxArr = Array(n) { FloatArray(slices) }
            val nyArr = Array(n) { FloatArray(slices) }
            val nzArr = Array(n) { FloatArray(slices) }

            for (s in 0 until n) {
                val z = zStations[s]
                val hw = halfW[s]
                val ty = topY[s]
                val by = botY[s]
                val midY = (ty + by) * 0.5f
                val hh = (ty - by) * 0.5f
                for (k in 0 until slices) {
                    val theta = TWO_PI * k / slices
                    val sinT = sin(theta)
                    val cosT = cos(theta)
                    // Subtle natural fish cross-section: fuller upper-mid flank, narrower ventral keel
                    val keelPinch = if (cosT < 0f) 1.0f - 0.14f * (-cosT) * (-cosT) else 1.0f - 0.05f * cosT * cosT
                    // Optional sturgeon flattened ventral belly
                    val flatBellyY = if (pentagonalFlatten > 0f && cosT < -0.35f) {
                        val f = ((-cosT - 0.35f) / 0.65f).coerceIn(0f, 1f)
                        cosT + f * f * 0.28f * pentagonalFlatten
                    } else {
                        cosT
                    }
                    pxArr[s][k] = sinT * hw * keelPinch
                    pyArr[s][k] = midY + flatBellyY * hh
                    pzArr[s][k] = z
                }
            }

            // Analytical outward smooth normals: T_theta x T_s
            for (s in 0 until n) {
                val sPrev = max(0, s - 1)
                val sNext = minOf(n - 1, s + 1)
                for (k in 0 until slices) {
                    val kPrev = (k - 1 + slices) % slices
                    val kNext = (k + 1) % slices
                    val ttx = pxArr[s][kNext] - pxArr[s][kPrev]
                    val tty = pyArr[s][kNext] - pyArr[s][kPrev]
                    val ttz = pzArr[s][kNext] - pzArr[s][kPrev]

                    val tsx = pxArr[sNext][k] - pxArr[sPrev][k]
                    val tsy = pyArr[sNext][k] - pyArr[sPrev][k]
                    val tsz = pzArr[sNext][k] - pzArr[sPrev][k]

                    var nx = tty * tsz - ttz * tsy
                    var ny = ttz * tsx - ttx * tsz
                    var nz = ttx * tsy - tty * tsx
                    val len = sqrt(nx * nx + ny * ny + nz * nz)
                    if (len > 1e-6f) {
                        nx /= len; ny /= len; nz /= len
                    } else {
                        nx = sin(TWO_PI * k / slices)
                        ny = cos(TWO_PI * k / slices)
                        nz = if (s == 0) 0.85f else -0.85f
                    }
                    if (s == 0) {
                        // Gently round the snout tip normal forward (+Z)
                        nx = nx * 0.55f
                        ny = ny * 0.55f
                        nz = nz * 0.55f + 0.82f
                        val l2 = sqrt(nx * nx + ny * ny + nz * nz)
                        if (l2 > 1e-6f) { nx /= l2; ny /= l2; nz /= l2 }
                    }
                    nxArr[s][k] = nx
                    nyArr[s][k] = ny
                    nzArr[s][k] = nz
                }
            }

            fun vertexColor(s: Int, k: Int): FloatArray {
                val theta = TWO_PI * k / slices
                val cosT = cos(theta) // +1 dorsal top, 0 lateral line, -1 ventral belly
                val z = zStations[s]
                val uSpine = ((zFront - z) / zSpan).coerceIn(0f, 1f)
                var r: Float
                var g: Float
                var b: Float
                if (cosT >= 0f) {
                    val t = cosT.pow(0.85f)
                    r = lateralR * (1f - t) + dorsalR * t
                    g = lateralG * (1f - t) + dorsalG * t
                    b = lateralB * (1f - t) + dorsalB * t
                } else {
                    val t = (-cosT).pow(0.82f)
                    r = lateralR * (1f - t) + bellyR * t
                    g = lateralG * (1f - t) + bellyG * t
                    b = lateralB * (1f - t) + bellyB * t
                }
                // Subtle lateral-line pearlescent iridescent sheen band right around mid-flank
                val latBand = (1f - (abs(cosT - 0.08f) / 0.28f).coerceIn(0f, 1f)).let { it * it }
                r = (r + latBand * 0.07f).coerceAtMost(1f)
                g = (g + latBand * 0.08f).coerceAtMost(1f)
                b = (b + latBand * 0.09f).coerceAtMost(1f)

                // Subtle organic Koi dorsal Kohaku/crown luster (richer warm crest & pale nose/tail transition)
                if (koiSaddleGlow && cosT > 0.12f) {
                    val crown = (1f - abs(uSpine - 0.14f) * 6.0f).coerceIn(0f, 1f)
                    val saddle = (1f - abs(uSpine - 0.46f) * 3.8f).coerceIn(0f, 1f)
                    val tailSpot = (1f - abs(uSpine - 0.76f) * 5.2f).coerceIn(0f, 1f)
                    val pattern = max(crown, max(saddle, tailSpot)) * cosT.coerceIn(0f, 1f)
                    // Deepen dorsal pattern richness slightly while brightening creamy inter-patch scale gleam
                    val boost = 1.04f - 0.10f * pattern
                    r = (r * (1.0f + 0.08f * pattern)).coerceAtMost(1f)
                    g = (g * boost).coerceIn(0f, 1f)
                    b = (b * (1.0f - 0.12f * pattern)).coerceIn(0f, 1f)
                }

                // Subtle operculum (gill-cover) shadow crease immediately behind the head
                val gillDist = abs(z - gillZ)
                if (gillDist < 0.042f && abs(cosT) < 0.82f) {
                    val gShadow = (1f - gillDist / 0.042f) * (1f - abs(cosT) / 0.82f) * 0.26f
                    r *= (1f - gShadow)
                    g *= (1f - gShadow)
                    b *= (1f - gShadow)
                }
                return floatArrayOf(r.coerceIn(0f, 1f), g.coerceIn(0f, 1f), b.coerceIn(0f, 1f))
            }

            // Emit smooth-shaded quads with overlapping scale UVs (u around girth, v along head->tail)
            for (s in 0 until n - 1) {
                val v0 = ((zFront - zStations[s]) / zSpan) * scaleVRepeat
                val v1 = ((zFront - zStations[s + 1]) / zSpan) * scaleVRepeat
                for (k in 0 until slices) {
                    val kn = (k + 1) % slices
                    val u0 = (k.toFloat() / slices) * scaleURepeat
                    val u1 = ((k + 1).toFloat() / slices) * scaleURepeat

                    val cA = vertexColor(s, k)
                    val cB = vertexColor(s, kn)
                    val cC = vertexColor(s + 1, kn)
                    val cD = vertexColor(s + 1, k)

                    // Tri 1: A -> B -> C (outward CCW)
                    pushVert(pxArr[s][k], pyArr[s][k], pzArr[s][k], nxArr[s][k], nyArr[s][k], nzArr[s][k], u0, v0, cA[0], cA[1], cA[2])
                    pushVert(pxArr[s][kn], pyArr[s][kn], pzArr[s][kn], nxArr[s][kn], nyArr[s][kn], nzArr[s][kn], u1, v0, cB[0], cB[1], cB[2])
                    pushVert(pxArr[s + 1][kn], pyArr[s + 1][kn], pzArr[s + 1][kn], nxArr[s + 1][kn], nyArr[s + 1][kn], nzArr[s + 1][kn], u1, v1, cC[0], cC[1], cC[2])

                    // Tri 2: A -> C -> D (outward CCW)
                    pushVert(pxArr[s][k], pyArr[s][k], pzArr[s][k], nxArr[s][k], nyArr[s][k], nzArr[s][k], u0, v0, cA[0], cA[1], cA[2])
                    pushVert(pxArr[s + 1][kn], pyArr[s + 1][kn], pzArr[s + 1][kn], nxArr[s + 1][kn], nyArr[s + 1][kn], nzArr[s + 1][kn], u1, v1, cC[0], cC[1], cC[2])
                    pushVert(pxArr[s + 1][k], pyArr[s + 1][k], pzArr[s + 1][k], nxArr[s + 1][k], nyArr[s + 1][k], nzArr[s + 1][k], u0, v1, cD[0], cD[1], cD[2])
                }
            }

            // Close snout tip cleanly so there is zero front gap
            val tipY = (topY[0] + botY[0]) * 0.5f
            val tipZ = zStations[0] + 0.012f
            for (k in 0 until slices) {
                val kn = (k + 1) % slices
                val cA = vertexColor(0, k)
                val cB = vertexColor(0, kn)
                pushVert(0f, tipY, tipZ, 0f, 0f, 1f, 0.5f, 0f, cA[0] * 0.92f, cA[1] * 0.92f, cA[2] * 0.92f)
                pushVert(pxArr[0][kn], pyArr[0][kn], pzArr[0][kn], nxArr[0][kn], nyArr[0][kn], nzArr[0][kn], 0.5f, 0.05f, cB[0], cB[1], cB[2])
                pushVert(pxArr[0][k], pyArr[0][k], pzArr[0][k], nxArr[0][k], nyArr[0][k], nzArr[0][k], 0.5f, 0.05f, cA[0], cA[1], cA[2])
            }
        }

        /**
         * Emits a realistic multi-ray pleated translucent-look fin sheet (double-sided) from a root
         * spline (rootX, rootY, rootZ) to a sculpted scalloped outer tip spline (tipX, tipY, tipZ)
         * with a gentle mid-chord camber so GPU swim waves bend fins like real silk membranes!
         */
        fun addPleatedFin(
            rootX: FloatArray, rootY: FloatArray, rootZ: FloatArray,
            tipX: FloatArray, tipY: FloatArray, tipZ: FloatArray,
            baseR: Float, baseG: Float, baseB: Float,
            tipR: Float, tipG: Float, tipB: Float,
            pleatDepth: Float = 0.008f
        ) {
            val m = rootX.size
            if (m < 2) return
            // Mid-chord row (52% span) for smooth hydrodynamic curvature & GPU S-wave flexibility
            val midX = FloatArray(m)
            val midY = FloatArray(m)
            val midZ = FloatArray(m)
            for (i in 0 until m) {
                val pleat = if ((i and 1) == 0) pleatDepth else -pleatDepth * 0.65f
                val dx = tipX[i] - rootX[i]
                val dy = tipY[i] - rootY[i]
                val isHorizontal = abs(dx) > abs(dy) * 1.15f
                midX[i] = rootX[i] * 0.46f + tipX[i] * 0.54f + if (isHorizontal) 0f else pleat
                midY[i] = rootY[i] * 0.46f + tipY[i] * 0.54f + if (isHorizontal) pleat else 0f
                midZ[i] = rootZ[i] * 0.48f + tipZ[i] * 0.52f
            }

            fun emitFinQuad(
                ax: Float, ay: Float, az: Float, au: Float, av: Float, ar: Float, ag: Float, ab: Float,
                bx: Float, by: Float, bz: Float, bu: Float, bv: Float, br: Float, bg: Float, bb: Float,
                cx: Float, cy: Float, cz: Float, cu: Float, cv: Float, cr: Float, cg: Float, cb: Float,
                dx: Float, dy: Float, dz: Float, du: Float, dv: Float, dr: Float, dg: Float, db: Float
            ) {
                val ux = bx - ax; val uy = by - ay; val uz = bz - az
                val vx = cx - ax; val vy = cy - ay; val vz = cz - az
                var nx = uy * vz - uz * vy
                var ny = uz * vx - ux * vz
                var nz = ux * vy - uy * vx
                val len = sqrt(nx * nx + ny * ny + nz * nz)
                if (len > 1e-6f) { nx /= len; ny /= len; nz /= len } else { nx = 1f; ny = 0f; nz = 0f }

                // Side A
                pushVert(ax, ay, az, nx, ny, nz, au, av, ar, ag, ab)
                pushVert(bx, by, bz, nx, ny, nz, bu, bv, br, bg, bb)
                pushVert(cx, cy, cz, nx, ny, nz, cu, cv, cr, cg, cb)
                pushVert(ax, ay, az, nx, ny, nz, au, av, ar, ag, ab)
                pushVert(cx, cy, cz, nx, ny, nz, cu, cv, cr, cg, cb)
                pushVert(dx, dy, dz, nx, ny, nz, du, dv, dr, dg, db)

                // Side B (subtle warm-translucent backlight factor 0.94)
                val bM = 0.94f
                pushVert(ax, ay, az, -nx, -ny, -nz, au, av, ar * bM, ag * bM, ab * bM)
                pushVert(cx, cy, cz, -nx, -ny, -nz, cu, cv, cr * bM, cg * bM, cb * bM)
                pushVert(bx, by, bz, -nx, -ny, -nz, bu, bv, br * bM, bg * bM, bb * bM)
                pushVert(ax, ay, az, -nx, -ny, -nz, au, av, ar * bM, ag * bM, ab * bM)
                pushVert(dx, dy, dz, -nx, -ny, -nz, du, dv, dr * bM, dg * bM, db * bM)
                pushVert(cx, cy, cz, -nx, -ny, -nz, cu, cv, cr * bM, cg * bM, cb * bM)
            }

            val mR = (baseR + tipR) * 0.5f
            val mG = (baseG + tipG) * 0.5f
            val mB = (baseB + tipB) * 0.5f
            for (i in 0 until m - 1) {
                // Alternate fin-ray ridge highlight vs slightly deeper soft fin membrane
                val ray0 = if ((i and 1) == 0) 1.05f else 0.91f
                val ray1 = if (((i + 1) and 1) == 0) 1.05f else 0.91f
                val u0 = (i.toFloat() / (m - 1)) * 0.95f
                val u1 = ((i + 1).toFloat() / (m - 1)) * 0.95f

                // Inner chord band: root -> mid
                emitFinQuad(
                    rootX[i], rootY[i], rootZ[i], u0, 0.05f, (baseR * ray0).coerceAtMost(1f), (baseG * ray0).coerceAtMost(1f), (baseB * ray0).coerceAtMost(1f),
                    rootX[i + 1], rootY[i + 1], rootZ[i + 1], u1, 0.05f, (baseR * ray1).coerceAtMost(1f), (baseG * ray1).coerceAtMost(1f), (baseB * ray1).coerceAtMost(1f),
                    midX[i + 1], midY[i + 1], midZ[i + 1], u1, 0.24f, (mR * ray1).coerceAtMost(1f), (mG * ray1).coerceAtMost(1f), (mB * ray1).coerceAtMost(1f),
                    midX[i], midY[i], midZ[i], u0, 0.24f, (mR * ray0).coerceAtMost(1f), (mG * ray0).coerceAtMost(1f), (mB * ray0).coerceAtMost(1f)
                )
                // Outer chord band: mid -> sculpted tip
                emitFinQuad(
                    midX[i], midY[i], midZ[i], u0, 0.24f, (mR * ray0).coerceAtMost(1f), (mG * ray0).coerceAtMost(1f), (mB * ray0).coerceAtMost(1f),
                    midX[i + 1], midY[i + 1], midZ[i + 1], u1, 0.24f, (mR * ray1).coerceAtMost(1f), (mG * ray1).coerceAtMost(1f), (mB * ray1).coerceAtMost(1f),
                    tipX[i + 1], tipY[i + 1], tipZ[i + 1], u1, 0.42f, (tipR * ray1).coerceAtMost(1f), (tipG * ray1).coerceAtMost(1f), (tipB * ray1).coerceAtMost(1f),
                    tipX[i], tipY[i], tipZ[i], u0, 0.42f, (tipR * ray0).coerceAtMost(1f), (tipG * ray0).coerceAtMost(1f), (tipB * ray0).coerceAtMost(1f)
                )
            }
        }

        /** Adds a lifelike 3D multi-layered fish eye (golden/silver iris + glossy pupil + specular catchlight). */
        fun addFishEye(
            side: Float,
            x: Float, y: Float, z: Float,
            radius: Float,
            irisR: Float, irisG: Float, irisB: Float
        ) {
            // Outer metallic iris dome
            addSmoothEllipsoid(
                side * x, y, z,
                radius * 0.56f, radius, radius * 1.04f,
                irisR, irisG, irisB,
                stacks = 5, slices = 8
            )
            // Glossy jet-black pupil dome
            addSmoothEllipsoid(
                side * (x + radius * 0.26f), y, z + radius * 0.08f,
                radius * 0.42f, radius * 0.62f, radius * 0.64f,
                0.04f, 0.05f, 0.07f,
                stacks = 4, slices = 7
            )
            // Pinpoint white wet specular catchlight
            addSmoothEllipsoid(
                side * (x + radius * 0.52f), y + radius * 0.26f, z + radius * 0.22f,
                radius * 0.17f, radius * 0.20f, radius * 0.20f,
                0.98f, 0.99f, 1.00f,
                stacks = 3, slices = 5
            )
        }

        /** Adds a delicate curved cylindrical sensory barbel ("수염") for Koi Carp or Sturgeon. */
        fun addSensoryBarbel(
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            x2: Float, y2: Float, z2: Float,
            r0: Float, r1: Float,
            sr: Float, sg: Float, sb: Float
        ) {
            val segs = 4
            val pts = arrayOf(
                floatArrayOf(x0, y0, z0, r0),
                floatArrayOf(x1, y1, z1, (r0 + r1) * 0.55f),
                floatArrayOf(x2, y2, z2, r1)
            )
            for (s in 0 until 2) {
                val a = pts[s]; val b = pts[s + 1]
                for (k in 0 until segs) {
                    val th0 = TWO_PI * k / segs
                    val th1 = TWO_PI * (k + 1) / segs
                    val c0 = cos(th0); val s0 = sin(th0)
                    val c1 = cos(th1); val s1 = sin(th1)
                    val ax0 = a[0] + c0 * a[3]; val ay0 = a[1] + s0 * a[3]; val az0 = a[2]
                    val ax1 = a[0] + c1 * a[3]; val ay1 = a[1] + s1 * a[3]; val az1 = a[2]
                    val bx0 = b[0] + c0 * b[3]; val by0 = b[1] + s0 * b[3]; val bz0 = b[2]
                    val bx1 = b[0] + c1 * b[3]; val by1 = b[1] + s1 * b[3]; val bz1 = b[2]
                    pushVert(ax0, ay0, az0, c0, s0, 0f, 0.5f, 0.1f, sr, sg, sb)
                    pushVert(ax1, ay1, az1, c1, s1, 0f, 0.5f, 0.1f, sr, sg, sb)
                    pushVert(bx1, by1, bz1, c1, s1, 0f, 0.5f, 0.2f, sr * 0.94f, sg * 0.94f, sb * 0.94f)
                    pushVert(ax0, ay0, az0, c0, s0, 0f, 0.5f, 0.1f, sr, sg, sb)
                    pushVert(bx1, by1, bz1, c1, s1, 0f, 0.5f, 0.2f, sr * 0.94f, sg * 0.94f, sb * 0.94f)
                    pushVert(bx0, by0, bz0, c0, s0, 0f, 0.5f, 0.2f, sr * 0.94f, sg * 0.94f, sb * 0.94f)
                }
            }
        }

        /** Adds a sculpted 3D curved operculum (gill-cover) flare on the head flank. */
        fun addOperculumPlate(
            side: Float,
            xBase: Float, yMid: Float, halfH: Float, zFront: Float, zRear: Float,
            sr: Float, sg: Float, sb: Float
        ) {
            val steps = 5
            val rx = FloatArray(steps); val ry = FloatArray(steps); val rz = FloatArray(steps)
            val tx = FloatArray(steps); val ty = FloatArray(steps); val tz = FloatArray(steps)
            for (i in 0 until steps) {
                val t = i.toFloat() / (steps - 1) // 0 top -> 1 bottom
                val a = (t - 0.5f) * PI.toFloat() * 0.88f
                val bulge = cos(a)
                rx[i] = side * (xBase * (0.72f + 0.28f * bulge))
                ry[i] = yMid + sin(a) * halfH
                rz[i] = zFront - (1f - bulge) * 0.025f
                tx[i] = side * (xBase * (0.76f + 0.30f * bulge) + 0.009f)
                ty[i] = yMid + sin(a) * halfH * 0.92f
                tz[i] = zRear - bulge * 0.022f
            }
            addPleatedFin(rx, ry, rz, tx, ty, tz, sr, sg, sb, sr * 0.84f, sg * 0.84f, sb * 0.86f, pleatDepth = 0.002f)
        }

        /** Legacy low-poly loft retained for Ocean Manta Ray, Whale & Shark. */
        fun addLoftedFishBody(
            zStations: FloatArray,
            halfW: FloatArray,
            topY: FloatArray,
            botY: FloatArray,
            dorsalR: Float, dorsalG: Float, dorsalB: Float,
            bellyR: Float, bellyG: Float, bellyB: Float
        ) {
            val n = zStations.size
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
                floatArrayOf(dorsalR * 0.84f, dorsalG * 0.84f, dorsalB * 0.84f),
                floatArrayOf(dorsalR, dorsalG, dorsalB),
                floatArrayOf(bellyR, bellyG, bellyB),
                floatArrayOf(bellyR * 0.92f, bellyG * 0.92f, bellyB * 0.92f),
                floatArrayOf(bellyR, bellyG, bellyB),
                floatArrayOf(dorsalR, dorsalG, dorsalB)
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
     * Builds all 7 sculpted 3D aquatic meshes:
     * 1. Ultra-Precision Sleek Fusiform Swimmer (Rainbow Trout, River Salmon, Bass, Silver Dace, Tuna, Mahi-Mahi)
     * 2. Ultra-Precision Deep-Bodied Swimmer (Golden Crucian, Mandarin Perch, Red Snapper, Tropical Reef Fish)
     * 3. Ultra-Precision Ornamental Koi Carp ("비단잉어": Kohaku luster, 4 sensory barbels, flowing silk fan fins)
     * 4. Ultra-Precision Freshwater Sturgeon ("민물 철갑상어": 5 bony scute rows, rostrum snout, 4 chin barbels, heterocercal tail)
     * 5. Graceful Diamond-Winged Ocean Manta Ray
     * 6. Majestic Ocean Whale
     * 7. Predatory Ocean Shark
     */
    fun buildAquaticUnitMeshes(): AquaticUnitMeshes {
        // =====================================================================
        // 1. ULTRA-PRECISION SLEEK FUSIFORM SWIMMER (Trout, Salmon, Bass, Dace)
        //    Facing +Z: snout at +0.62, forked crescent caudal tail tip at -0.84
        // =====================================================================
        val sleek = FishVertBuf()
        sleek.addSmoothLoftedFishBody(
            zStations = floatArrayOf(0.62f, 0.56f, 0.48f, 0.38f, 0.27f, 0.16f, 0.04f, -0.08f, -0.20f, -0.31f, -0.40f, -0.47f, -0.52f, -0.55f),
            halfW     = floatArrayOf(0.014f, 0.046f, 0.076f, 0.102f, 0.118f, 0.124f, 0.118f, 0.104f, 0.084f, 0.060f, 0.040f, 0.026f, 0.020f, 0.016f),
            topY      = floatArrayOf(0.014f, 0.056f, 0.098f, 0.136f, 0.162f, 0.172f, 0.164f, 0.144f, 0.114f, 0.082f, 0.054f, 0.038f, 0.032f, 0.028f),
            botY      = floatArrayOf(-0.014f, -0.048f, -0.080f, -0.108f, -0.130f, -0.140f, -0.134f, -0.118f, -0.094f, -0.068f, -0.046f, -0.034f, -0.028f, -0.024f),
            dorsalR = 0.66f, dorsalG = 0.78f, dorsalB = 0.84f,
            lateralR = 0.90f, lateralG = 0.93f, lateralB = 0.96f,
            bellyR = 1.00f, bellyG = 0.99f, bellyB = 0.97f,
            gillZ = 0.34f,
            slices = 16,
            scaleURepeat = 2.2f,
            scaleVRepeat = 3.4f
        )
        // Sculpted parted trout/salmon mouth & dark oral lip recess
        sleek.addSmoothEllipsoid(0f, -0.008f, 0.618f, 0.024f, 0.011f, 0.018f, 0.14f, 0.12f, 0.14f, stacks = 3, slices = 6)
        sleek.addSmoothEllipsoid(0f, -0.020f, 0.602f, 0.026f, 0.011f, 0.024f, 0.86f, 0.88f, 0.90f, stacks = 3, slices = 6)

        // Multi-ray Pleated Swept Dorsal Fin (9 rays)
        run {
            val m = 9
            val rx = FloatArray(m); val ry = FloatArray(m); val rz = FloatArray(m)
            val tx = FloatArray(m); val ty = FloatArray(m); val tz = FloatArray(m)
            for (i in 0 until m) {
                val t = i.toFloat() / (m - 1)
                rx[i] = 0f; ry[i] = 0.164f - t * 0.046f; rz[i] = 0.16f - t * 0.32f
                val crest = sin((1f - t * 0.78f) * PI.toFloat() * 0.62f)
                tx[i] = 0f; ty[i] = ry[i] + 0.048f + crest * 0.135f; tz[i] = rz[i] - 0.08f - t * 0.06f
            }
            sleek.addPleatedFin(rx, ry, rz, tx, ty, tz, 0.74f, 0.82f, 0.86f, 0.92f, 0.95f, 0.98f, pleatDepth = 0.006f)
        }
        // Signature Salmonid Fleshy Adipose Finlet near tail peduncle
        sleek.addPleatedFin(
            floatArrayOf(0f, 0f, 0f, 0f),
            floatArrayOf(0.082f, 0.072f, 0.060f, 0.048f),
            floatArrayOf(-0.29f, -0.33f, -0.37f, -0.41f),
            floatArrayOf(0f, 0f, 0f, 0f),
            floatArrayOf(0.118f, 0.145f, 0.136f, 0.095f),
            floatArrayOf(-0.33f, -0.38f, -0.43f, -0.45f),
            0.78f, 0.84f, 0.88f, 0.92f, 0.94f, 0.96f, pleatDepth = 0.003f
        )
        // Sculpted 6-Ray Anal Fin
        run {
            val m = 6
            val rx = FloatArray(m); val ry = FloatArray(m); val rz = FloatArray(m)
            val tx = FloatArray(m); val ty = FloatArray(m); val tz = FloatArray(m)
            for (i in 0 until m) {
                val t = i.toFloat() / (m - 1)
                rx[i] = 0f; ry[i] = -0.094f + t * 0.042f; rz[i] = -0.18f - t * 0.20f
                val drop = sin((1f - t * 0.65f) * PI.toFloat() * 0.58f)
                tx[i] = 0f; ty[i] = ry[i] - 0.032f - drop * 0.098f; tz[i] = rz[i] - 0.06f - t * 0.04f
            }
            sleek.addPleatedFin(rx, ry, rz, tx, ty, tz, 0.86f, 0.90f, 0.92f, 0.98f, 0.98f, 0.98f, pleatDepth = 0.004f)
        }
        // Paired Operculum Gill Plates, Glossy 3D Eyes, 7-Ray Hydrofoil Pectoral Fins & 5-Ray Pelvic Fins
        for (side in floatArrayOf(-1f, 1f)) {
            sleek.addOperculumPlate(side, 0.105f, 0.012f, 0.095f, 0.39f, 0.32f, 0.94f, 0.96f, 0.98f)
            sleek.addFishEye(side, 0.072f, 0.046f, 0.47f, 0.031f, 0.96f, 0.88f, 0.56f)

            // 7-Ray Hydrofoil Pectoral Fin
            val mp = 7
            val prx = FloatArray(mp); val pry = FloatArray(mp); val prz = FloatArray(mp)
            val ptx = FloatArray(mp); val pty = FloatArray(mp); val ptz = FloatArray(mp)
            for (i in 0 until mp) {
                val t = i.toFloat() / (mp - 1)
                val fan = sin(t * PI.toFloat() * 0.82f + 0.28f)
                prx[i] = side * (0.106f - t * 0.016f)
                pry[i] = -0.048f - t * 0.032f
                prz[i] = 0.28f - t * 0.10f
                ptx[i] = side * (0.125f + fan * 0.215f)
                pty[i] = -0.078f - t * 0.052f - fan * 0.025f
                ptz[i] = 0.14f - t * 0.18f - fan * 0.04f
            }
            sleek.addPleatedFin(prx, pry, prz, ptx, pty, ptz, 0.90f, 0.93f, 0.95f, 0.98f, 0.99f, 1.00f, pleatDepth = 0.004f)

            // 5-Ray Paired Pelvic Fin
            val mv = 5
            val vrx = FloatArray(mv); val vry = FloatArray(mv); val vrz = FloatArray(mv)
            val vtx = FloatArray(mv); val vty = FloatArray(mv); val vtz = FloatArray(mv)
            for (i in 0 until mv) {
                val t = i.toFloat() / (mv - 1)
                vrx[i] = side * (0.048f - t * 0.012f)
                vry[i] = -0.122f + t * 0.016f
                vrz[i] = 0.02f - t * 0.10f
                vtx[i] = side * (0.118f - t * 0.028f)
                vty[i] = -0.195f + t * 0.025f
                vtz[i] = -0.08f - t * 0.10f
            }
            sleek.addPleatedFin(vrx, vry, vrz, vtx, vty, vtz, 0.92f, 0.94f, 0.96f, 0.99f, 0.99f, 1.00f, pleatDepth = 0.003f)
        }
        // 11-Ray Deeply Forked Lunar Caudal Tail Fin (whips silkily in GPU mode 29.0!)
        run {
            val mc = 11
            val rx = FloatArray(mc); val ry = FloatArray(mc); val rz = FloatArray(mc)
            val tx = FloatArray(mc); val ty = FloatArray(mc); val tz = FloatArray(mc)
            for (i in 0 until mc) {
                val s = -1f + 2f * i / (mc - 1) // -1 bottom lobe -> +1 top lobe
                val absS = abs(s)
                rx[i] = 0f; ry[i] = s * 0.032f; rz[i] = -0.52f
                tx[i] = 0f
                ty[i] = s * (0.245f + 0.028f * absS)
                // Deep authentic salmonid/tuna fork notch at center s = 0
                tz[i] = -0.64f - (absS.pow(1.25f)) * 0.22f
            }
            sleek.addPleatedFin(rx, ry, rz, tx, ty, tz, 0.76f, 0.84f, 0.89f, 0.94f, 0.96f, 0.99f, pleatDepth = 0.007f)
        }

        // =====================================================================
        // 2. ULTRA-PRECISION DEEP-BODIED SWIMMER (Golden Crucian, Mandarin Perch,
        //    Red Snapper, Clownfish, Butterflyfish, Blue Tang)
        // =====================================================================
        val deep = FishVertBuf()
        deep.addSmoothLoftedFishBody(
            zStations = floatArrayOf(0.50f, 0.44f, 0.36f, 0.26f, 0.15f, 0.04f, -0.08f, -0.19f, -0.29f, -0.37f, -0.43f, -0.47f, -0.50f),
            halfW     = floatArrayOf(0.016f, 0.056f, 0.094f, 0.124f, 0.142f, 0.146f, 0.132f, 0.106f, 0.076f, 0.048f, 0.030f, 0.022f, 0.018f),
            topY      = floatArrayOf(0.018f, 0.084f, 0.152f, 0.208f, 0.248f, 0.258f, 0.236f, 0.194f, 0.140f, 0.088f, 0.054f, 0.042f, 0.036f),
            botY      = floatArrayOf(-0.018f, -0.070f, -0.122f, -0.168f, -0.204f, -0.214f, -0.196f, -0.160f, -0.114f, -0.072f, -0.046f, -0.036f, -0.030f),
            dorsalR = 0.88f, dorsalG = 0.86f, dorsalB = 0.80f,
            lateralR = 0.98f, lateralG = 0.96f, lateralB = 0.92f,
            bellyR = 1.00f, bellyG = 0.99f, bellyB = 0.96f,
            gillZ = 0.26f,
            slices = 16,
            scaleURepeat = 2.4f,
            scaleVRepeat = 3.0f
        )
        // Sculpted deep-bodied perch/crucian lips & dark oral cavity
        deep.addSmoothEllipsoid(0f, -0.008f, 0.498f, 0.026f, 0.013f, 0.018f, 0.15f, 0.12f, 0.12f, stacks = 3, slices = 6)
        deep.addSmoothEllipsoid(0f, -0.022f, 0.484f, 0.030f, 0.012f, 0.022f, 0.94f, 0.90f, 0.84f, stacks = 3, slices = 6)

        // Tall 11-Ray Spiny-to-Soft Crest Dorsal Fin
        run {
            val m = 11
            val rx = FloatArray(m); val ry = FloatArray(m); val rz = FloatArray(m)
            val tx = FloatArray(m); val ty = FloatArray(m); val tz = FloatArray(m)
            for (i in 0 until m) {
                val t = i.toFloat() / (m - 1)
                rx[i] = 0f; ry[i] = 0.244f - t * 0.105f; rz[i] = 0.20f - t * 0.48f
                val arch = sin(t * PI.toFloat() * 0.85f + 0.24f)
                tx[i] = 0f; ty[i] = ry[i] + 0.068f + arch * 0.138f; tz[i] = rz[i] - 0.05f - t * 0.06f
            }
            deep.addPleatedFin(rx, ry, rz, tx, ty, tz, 0.92f, 0.90f, 0.84f, 1.00f, 0.98f, 0.92f, pleatDepth = 0.007f)
        }
        // Sculpted 7-Ray Anal Fin
        run {
            val m = 7
            val rx = FloatArray(m); val ry = FloatArray(m); val rz = FloatArray(m)
            val tx = FloatArray(m); val ty = FloatArray(m); val tz = FloatArray(m)
            for (i in 0 until m) {
                val t = i.toFloat() / (m - 1)
                rx[i] = 0f; ry[i] = -0.194f + t * 0.088f; rz[i] = -0.04f - t * 0.28f
                val arch = sin(t * PI.toFloat() * 0.82f + 0.25f)
                tx[i] = 0f; ty[i] = ry[i] - 0.046f - arch * 0.105f; tz[i] = rz[i] - 0.05f - t * 0.05f
            }
            deep.addPleatedFin(rx, ry, rz, tx, ty, tz, 0.94f, 0.92f, 0.86f, 1.00f, 0.99f, 0.94f, pleatDepth = 0.006f)
        }
        // Operculum Gill Covers, Glossy 3D Gold-Iris Eyes, Wide 7-Ray Pectoral & 5-Ray Pelvic Fins
        for (side in floatArrayOf(-1f, 1f)) {
            deep.addOperculumPlate(side, 0.128f, 0.014f, 0.132f, 0.31f, 0.23f, 0.98f, 0.96f, 0.92f)
            deep.addFishEye(side, 0.088f, 0.064f, 0.36f, 0.036f, 0.98f, 0.84f, 0.42f)

            val mp = 7
            val prx = FloatArray(mp); val pry = FloatArray(mp); val prz = FloatArray(mp)
            val ptx = FloatArray(mp); val pty = FloatArray(mp); val ptz = FloatArray(mp)
            for (i in 0 until mp) {
                val t = i.toFloat() / (mp - 1)
                val fan = sin(t * PI.toFloat() * 0.86f + 0.22f)
                prx[i] = side * (0.126f - t * 0.018f)
                pry[i] = -0.048f - t * 0.042f
                prz[i] = 0.20f - t * 0.11f
                ptx[i] = side * (0.145f + fan * 0.235f)
                pty[i] = -0.082f - t * 0.062f - fan * 0.022f
                ptz[i] = 0.06f - t * 0.18f - fan * 0.04f
            }
            deep.addPleatedFin(prx, pry, prz, ptx, pty, ptz, 0.95f, 0.93f, 0.88f, 1.00f, 0.99f, 0.95f, pleatDepth = 0.005f)

            val mv = 5
            val vrx = FloatArray(mv); val vry = FloatArray(mv); val vrz = FloatArray(mv)
            val vtx = FloatArray(mv); val vty = FloatArray(mv); val vtz = FloatArray(mv)
            for (i in 0 until mv) {
                val t = i.toFloat() / (mv - 1)
                vrx[i] = side * (0.056f - t * 0.016f)
                vry[i] = -0.190f + t * 0.014f
                vrz[i] = 0.10f - t * 0.10f
                vtx[i] = side * (0.128f - t * 0.032f)
                vty[i] = -0.285f + t * 0.026f
                vtz[i] = -0.02f - t * 0.12f
            }
            deep.addPleatedFin(vrx, vry, vrz, vtx, vty, vtz, 0.95f, 0.93f, 0.88f, 1.00f, 0.99f, 0.95f, pleatDepth = 0.004f)
        }
        // Broad 11-Ray Flowing Fan Caudal Tail Fin
        run {
            val mc = 11
            val rx = FloatArray(mc); val ry = FloatArray(mc); val rz = FloatArray(mc)
            val tx = FloatArray(mc); val ty = FloatArray(mc); val tz = FloatArray(mc)
            for (i in 0 until mc) {
                val s = -1f + 2f * i / (mc - 1)
                val absS = abs(s)
                rx[i] = 0f; ry[i] = s * 0.038f; rz[i] = -0.47f
                tx[i] = 0f
                ty[i] = s * (0.280f + 0.024f * absS)
                tz[i] = -0.68f - absS * absS * 0.14f
            }
            deep.addPleatedFin(rx, ry, rz, tx, ty, tz, 0.94f, 0.92f, 0.86f, 1.00f, 0.99f, 0.94f, pleatDepth = 0.008f)
        }

        // =====================================================================
        // 3. ULTRA-PRECISION ORNAMENTAL KOI CARP ("비단잉어" — Dedicated Lake Hero!)
        //    Plump graceful Nishikigoi torso, 2 pairs of curved sensory barbels,
        //    sculpted carp lips, raised operculum, golden eyes, flowing silk-fan fins!
        // =====================================================================
        val koi = FishVertBuf()
        koi.addSmoothLoftedFishBody(
            zStations = floatArrayOf(0.56f, 0.50f, 0.42f, 0.32f, 0.21f, 0.09f, -0.04f, -0.16f, -0.27f, -0.37f, -0.45f, -0.51f, -0.56f, -0.59f),
            halfW     = floatArrayOf(0.024f, 0.068f, 0.106f, 0.136f, 0.156f, 0.162f, 0.152f, 0.128f, 0.096f, 0.066f, 0.044f, 0.030f, 0.024f, 0.020f),
            topY      = floatArrayOf(0.014f, 0.072f, 0.128f, 0.174f, 0.208f, 0.220f, 0.206f, 0.176f, 0.136f, 0.096f, 0.066f, 0.048f, 0.040f, 0.036f),
            botY      = floatArrayOf(-0.026f, -0.068f, -0.112f, -0.148f, -0.176f, -0.186f, -0.174f, -0.148f, -0.112f, -0.078f, -0.054f, -0.040f, -0.034f, -0.030f),
            dorsalR = 0.96f, dorsalG = 0.92f, dorsalB = 0.86f,
            lateralR = 0.99f, lateralG = 0.97f, lateralB = 0.93f,
            bellyR = 1.00f, bellyG = 0.99f, bellyB = 0.97f,
            gillZ = 0.30f,
            slices = 16,
            scaleURepeat = 2.1f,
            scaleVRepeat = 2.8f,
            koiSaddleGlow = true
        )
        // Iconic plump slightly downturned Koi carp mouth + fleshy upper/lower lips
        koi.addSmoothEllipsoid(0f, -0.004f, 0.562f, 0.034f, 0.016f, 0.024f, 0.98f, 0.92f, 0.86f, stacks = 3, slices = 7)
        koi.addSmoothEllipsoid(0f, -0.018f, 0.556f, 0.028f, 0.011f, 0.018f, 0.18f, 0.12f, 0.12f, stacks = 3, slices = 6)
        koi.addSmoothEllipsoid(0f, -0.028f, 0.544f, 0.032f, 0.012f, 0.022f, 0.96f, 0.92f, 0.88f, stacks = 3, slices = 7)

        // Flowing 11-Ray Nishikigoi Silk Dorsal Fin Crest
        run {
            val m = 11
            val rx = FloatArray(m); val ry = FloatArray(m); val rz = FloatArray(m)
            val tx = FloatArray(m); val ty = FloatArray(m); val tz = FloatArray(m)
            for (i in 0 until m) {
                val t = i.toFloat() / (m - 1)
                rx[i] = 0f; ry[i] = 0.214f - t * 0.092f; rz[i] = 0.18f - t * 0.48f
                val silkWave = sin(t * PI.toFloat() * 0.82f + 0.26f)
                tx[i] = 0f; ty[i] = ry[i] + 0.072f + silkWave * 0.132f; tz[i] = rz[i] - 0.07f - t * 0.08f
            }
            koi.addPleatedFin(rx, ry, rz, tx, ty, tz, 0.96f, 0.94f, 0.88f, 1.00f, 0.99f, 0.96f, pleatDepth = 0.008f)
        }
        // Flowing 6-Ray Koi Anal Fin
        run {
            val m = 6
            val rx = FloatArray(m); val ry = FloatArray(m); val rz = FloatArray(m)
            val tx = FloatArray(m); val ty = FloatArray(m); val tz = FloatArray(m)
            for (i in 0 until m) {
                val t = i.toFloat() / (m - 1)
                rx[i] = 0f; ry[i] = -0.140f + t * 0.068f; rz[i] = -0.16f - t * 0.24f
                val wave = sin(t * PI.toFloat() * 0.78f + 0.30f)
                tx[i] = 0f; ty[i] = ry[i] - 0.042f - wave * 0.095f; tz[i] = rz[i] - 0.06f - t * 0.05f
            }
            koi.addPleatedFin(rx, ry, rz, tx, ty, tz, 0.96f, 0.95f, 0.90f, 1.00f, 0.99f, 0.96f, pleatDepth = 0.005f)
        }
        // Paired Operculum, Glossy Amber-Gold Koi Eyes, 2 Pairs of Carp Barbels ("수염") & Broad Silk Fan Pectorals!
        for (side in floatArrayOf(-1f, 1f)) {
            koi.addOperculumPlate(side, 0.138f, 0.006f, 0.118f, 0.36f, 0.27f, 0.99f, 0.97f, 0.94f)
            koi.addFishEye(side, 0.096f, 0.052f, 0.42f, 0.036f, 0.99f, 0.86f, 0.44f)

            // Primary rear Koi sensory barbel (longer, sweeping gracefully back)
            koi.addSensoryBarbel(
                side * 0.036f, -0.024f, 0.538f,
                side * 0.082f, -0.054f, 0.486f,
                side * 0.106f, -0.086f, 0.428f,
                0.0085f, 0.0028f,
                0.98f, 0.88f, 0.76f
            )
            // Secondary front Koi sensory barbel (shorter upper whisker)
            koi.addSensoryBarbel(
                side * 0.028f, -0.016f, 0.554f,
                side * 0.058f, -0.036f, 0.522f,
                side * 0.072f, -0.056f, 0.488f,
                0.0065f, 0.0022f,
                0.98f, 0.90f, 0.80f
            )

            // Iconic Wide Rounded Silk-Fan Koi Pectoral Fins (9 rays!) — unmistakable from above a lake!
            val mp = 9
            val prx = FloatArray(mp); val pry = FloatArray(mp); val prz = FloatArray(mp)
            val ptx = FloatArray(mp); val pty = FloatArray(mp); val ptz = FloatArray(mp)
            for (i in 0 until mp) {
                val t = i.toFloat() / (mp - 1)
                val fan = sin(t * PI.toFloat() * 0.88f + 0.18f)
                prx[i] = side * (0.138f - t * 0.022f)
                pry[i] = -0.044f - t * 0.036f
                prz[i] = 0.25f - t * 0.14f
                ptx[i] = side * (0.165f + fan * 0.275f)
                pty[i] = -0.068f - t * 0.048f - fan * 0.018f
                ptz[i] = 0.14f - t * 0.24f - fan * 0.04f
            }
            koi.addPleatedFin(prx, pry, prz, ptx, pty, ptz, 0.96f, 0.94f, 0.90f, 1.00f, 0.99f, 0.97f, pleatDepth = 0.006f)

            // Paired 5-Ray Silk Pelvic Fins
            val mv = 5
            val vrx = FloatArray(mv); val vry = FloatArray(mv); val vrz = FloatArray(mv)
            val vtx = FloatArray(mv); val vty = FloatArray(mv); val vtz = FloatArray(mv)
            for (i in 0 until mv) {
                val t = i.toFloat() / (mv - 1)
                vrx[i] = side * (0.068f - t * 0.018f)
                vry[i] = -0.166f + t * 0.016f
                vrz[i] = 0.04f - t * 0.12f
                vtx[i] = side * (0.162f - t * 0.040f)
                vty[i] = -0.238f + t * 0.024f
                vtz[i] = -0.08f - t * 0.14f
            }
            koi.addPleatedFin(vrx, vry, vrz, vtx, vty, vtz, 0.96f, 0.95f, 0.91f, 1.00f, 0.99f, 0.97f, pleatDepth = 0.004f)
        }
        // Flowing 13-Ray Veil-Silk Koi Caudal Tail Fin (graceful broad bilobed fan!)
        run {
            val mc = 13
            val rx = FloatArray(mc); val ry = FloatArray(mc); val rz = FloatArray(mc)
            val tx = FloatArray(mc); val ty = FloatArray(mc); val tz = FloatArray(mc)
            for (i in 0 until mc) {
                val s = -1f + 2f * i / (mc - 1)
                val absS = abs(s)
                rx[i] = 0f; ry[i] = s * 0.042f; rz[i] = -0.56f
                tx[i] = 0f
                ty[i] = s * (0.315f + 0.030f * absS)
                // Gentle graceful silk V-notch at center
                tz[i] = -0.78f - absS.pow(1.15f) * 0.18f
            }
            koi.addPleatedFin(rx, ry, rz, tx, ty, tz, 0.95f, 0.93f, 0.88f, 1.00f, 0.99f, 0.97f, pleatDepth = 0.010f)
        }

        // =====================================================================
        // 4. ULTRA-PRECISION ARMORED FRESHWATER STURGEON ("민물 철갑상어")
        //    Elongated rostrum snout, 5 rows of bony armored scutes, 4 ventral
        //    chin barbels, rear-set dorsal fin & sweeping heterocercal tail!
        // =====================================================================
        val sturgeon = FishVertBuf()
        val stZ  = floatArrayOf(0.84f, 0.74f, 0.62f, 0.48f, 0.34f, 0.18f, 0.02f, -0.14f, -0.28f, -0.42f, -0.54f, -0.64f, -0.72f, -0.78f)
        val stW  = floatArrayOf(0.012f, 0.038f, 0.068f, 0.098f, 0.118f, 0.128f, 0.124f, 0.110f, 0.090f, 0.068f, 0.048f, 0.034f, 0.024f, 0.018f)
        val stTY = floatArrayOf(0.012f, 0.032f, 0.060f, 0.098f, 0.126f, 0.142f, 0.138f, 0.124f, 0.104f, 0.080f, 0.056f, 0.040f, 0.032f, 0.026f)
        val stBY = floatArrayOf(-0.008f, -0.024f, -0.044f, -0.072f, -0.092f, -0.102f, -0.098f, -0.086f, -0.072f, -0.056f, -0.040f, -0.030f, -0.024f, -0.020f)
        sturgeon.addSmoothLoftedFishBody(
            zStations = stZ,
            halfW = stW,
            topY = stTY,
            botY = stBY,
            dorsalR = 0.56f, dorsalG = 0.62f, dorsalB = 0.68f,
            lateralR = 0.78f, lateralG = 0.82f, lateralB = 0.86f,
            bellyR = 0.98f, bellyG = 0.98f, bellyB = 0.96f,
            gillZ = 0.36f,
            slices = 16,
            scaleURepeat = 2.0f,
            scaleVRepeat = 3.8f,
            pentagonalFlatten = 0.85f
        )
        // Bony Dorsal Ridge Scutes (10 armored ivory-bone plates along the spine!)
        for (i in 0 until 10) {
            val t = i / 9f
            val sz = 0.34f - t * 0.74f
            val sy = 0.128f - t * 0.068f + sin(t * PI.toFloat()) * 0.026f
            sturgeon.addSmoothEllipsoid(0f, sy + 0.014f, sz, 0.018f, 0.022f, 0.036f, 0.94f, 0.92f, 0.86f, stacks = 3, slices = 6)
        }
        // Lateral Armored Scutes, 4 Ventral Chin Barbels, Eyes, Operculum & Broad Wing-Like Pectorals
        for (side in floatArrayOf(-1f, 1f)) {
            for (i in 0 until 9) {
                val t = i / 8f
                val sz = 0.28f - t * 0.78f
                val sw = 0.126f - t * 0.088f + sin(t * PI.toFloat()) * 0.016f
                sturgeon.addSmoothEllipsoid(side * sw, 0.012f, sz, 0.014f, 0.016f, 0.030f, 0.92f, 0.90f, 0.84f, stacks = 3, slices = 5)
            }
            sturgeon.addOperculumPlate(side, 0.114f, 0.008f, 0.082f, 0.44f, 0.34f, 0.82f, 0.85f, 0.88f)
            sturgeon.addFishEye(side, 0.072f, 0.036f, 0.56f, 0.024f, 0.94f, 0.82f, 0.48f)

            // 2 pairs = 4 Hanging Ventral Chin Barbels beneath the shovel rostrum
            sturgeon.addSensoryBarbel(
                side * 0.020f, -0.026f, 0.68f,
                side * 0.026f, -0.068f, 0.66f,
                side * 0.030f, -0.106f, 0.63f,
                0.007f, 0.0025f, 0.92f, 0.88f, 0.82f
            )
            sturgeon.addSensoryBarbel(
                side * 0.044f, -0.032f, 0.64f,
                side * 0.056f, -0.072f, 0.61f,
                side * 0.064f, -0.108f, 0.58f,
                0.007f, 0.0025f, 0.92f, 0.88f, 0.82f
            )

            // Broad Wing-like Hydrofoil Pectoral Fins (8 rays)
            val mp = 8
            val prx = FloatArray(mp); val pry = FloatArray(mp); val prz = FloatArray(mp)
            val ptx = FloatArray(mp); val pty = FloatArray(mp); val ptz = FloatArray(mp)
            for (i in 0 until mp) {
                val t = i.toFloat() / (mp - 1)
                val fan = sin(t * PI.toFloat() * 0.84f + 0.24f)
                prx[i] = side * (0.114f - t * 0.020f)
                pry[i] = -0.064f - t * 0.020f
                prz[i] = 0.30f - t * 0.16f
                ptx[i] = side * (0.145f + fan * 0.285f)
                pty[i] = -0.092f - t * 0.028f
                ptz[i] = 0.16f - t * 0.24f - fan * 0.05f
            }
            sturgeon.addPleatedFin(prx, pry, prz, ptx, pty, ptz, 0.72f, 0.76f, 0.82f, 0.92f, 0.94f, 0.96f, pleatDepth = 0.005f)

            // Pelvic Fin (5 rays)
            val mv = 5
            val vrx = FloatArray(mv); val vry = FloatArray(mv); val vrz = FloatArray(mv)
            val vtx = FloatArray(mv); val vty = FloatArray(mv); val vtz = FloatArray(mv)
            for (i in 0 until mv) {
                val t = i.toFloat() / (mv - 1)
                vrx[i] = side * (0.056f - t * 0.014f)
                vry[i] = -0.072f + t * 0.012f
                vrz[i] = -0.22f - t * 0.12f
                vtx[i] = side * (0.142f - t * 0.036f)
                vty[i] = -0.145f + t * 0.022f
                vtz[i] = -0.32f - t * 0.12f
            }
            sturgeon.addPleatedFin(vrx, vry, vrz, vtx, vty, vtz, 0.76f, 0.80f, 0.85f, 0.94f, 0.95f, 0.97f, pleatDepth = 0.004f)
        }
        // Signature Rear-Set Swept Sturgeon Dorsal Fin (7 rays)
        run {
            val m = 7
            val rx = FloatArray(m); val ry = FloatArray(m); val rz = FloatArray(m)
            val tx = FloatArray(m); val ty = FloatArray(m); val tz = FloatArray(m)
            for (i in 0 until m) {
                val t = i.toFloat() / (m - 1)
                rx[i] = 0f; ry[i] = 0.076f - t * 0.034f; rz[i] = -0.40f - t * 0.24f
                val peak = sin((1f - t * 0.72f) * PI.toFloat() * 0.56f)
                tx[i] = 0f; ty[i] = ry[i] + 0.042f + peak * 0.138f; tz[i] = rz[i] - 0.08f - t * 0.05f
            }
            sturgeon.addPleatedFin(rx, ry, rz, tx, ty, tz, 0.64f, 0.70f, 0.76f, 0.88f, 0.91f, 0.95f, pleatDepth = 0.005f)
        }
        // Rear Anal Fin (5 rays)
        run {
            val m = 5
            val rx = FloatArray(m); val ry = FloatArray(m); val rz = FloatArray(m)
            val tx = FloatArray(m); val ty = FloatArray(m); val tz = FloatArray(m)
            for (i in 0 until m) {
                val t = i.toFloat() / (m - 1)
                rx[i] = 0f; ry[i] = -0.050f + t * 0.022f; rz[i] = -0.44f - t * 0.18f
                tx[i] = 0f; ty[i] = ry[i] - 0.035f - (1f - t * 0.65f) * 0.078f; tz[i] = rz[i] - 0.06f - t * 0.04f
            }
            sturgeon.addPleatedFin(rx, ry, rz, tx, ty, tz, 0.74f, 0.78f, 0.84f, 0.92f, 0.94f, 0.96f, pleatDepth = 0.004f)
        }
        // Iconic Asymmetrical Heterocercal Sturgeon Caudal Tail Fin (11 rays, sweeping tall upper lobe!)
        run {
            val mc = 11
            val rx = FloatArray(mc); val ry = FloatArray(mc); val rz = FloatArray(mc)
            val tx = FloatArray(mc); val ty = FloatArray(mc); val tz = FloatArray(mc)
            for (i in 0 until mc) {
                val s = -1f + 2f * i / (mc - 1) // -1 lower lobe -> +1 tall upper lobe
                rx[i] = 0f; ry[i] = s * 0.028f; rz[i] = -0.75f
                tx[i] = 0f
                ty[i] = if (s >= 0f) s * 0.345f else s * 0.195f
                tz[i] = if (s >= 0f) -0.92f - s * 0.28f else -0.88f - (-s) * 0.14f
            }
            sturgeon.addPleatedFin(rx, ry, rz, tx, ty, tz, 0.66f, 0.72f, 0.78f, 0.90f, 0.92f, 0.96f, pleatDepth = 0.007f)
        }

        // --- 5. GRACEFUL OCEAN MANTA / STINGRAY (strictly Saltwater — GPU Wing-Glide mode 30.0!) ---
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

        // --- 6. MAJESTIC OCEAN WHALE (Humpback / Blue Whale / Orca — GPU Vertical Fluke Mode 31.0!) ---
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

        // --- 7. PREDATORY OCEAN SHARK (Great White & Reef Shark — Slicing Dorsal Fin + S-Wave Mode 29.0!) ---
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

        return AquaticUnitMeshes(
            sleekVerts = sleek.toArray(),
            deepVerts = deep.toArray(),
            koiVerts = koi.toArray(),
            sturgeonVerts = sturgeon.toArray(),
            rayVerts = ray.toArray(),
            whaleVerts = whale.toArray(),
            sharkVerts = shark.toArray()
        )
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
