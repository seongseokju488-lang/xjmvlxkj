package com.example.anno3d

import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Real-time Four Seasons (4계절) Engine for the Anno 1800 3D World.
 *
 * Design principles:
 * - Default season is [SeasonType.SUMMER] (`spring=0, summer=1, autumn=0, winter=0`),
 *   producing zero shader/atmosphere offset so the locked Anno 1800 baseline stays 100% identical on launch.
 * - Zero-allocation per-frame [SeasonState] holds 4 normalized crossfade weights packed into
 *   a single `vec4 uSeason` uniform across sky, central village, continents, props, and ocean/river shaders.
 * - [SeasonParticleRenderer] renders GPU-driven toroidal 3D volumes of drifting spring cherry blossom
 *   petals (벚꽃잎) and tumbling autumn maple/ginkgo leaves (낙엽) around the camera frustum.
 */
enum class SeasonType(
    val id: String,
    val labelKo: String,
    val subtitleKo: String
) {
    SPRING("spring", "봄", "화사한 벚꽃과 연둣빛 새싹"),
    SUMMER("summer", "여름", "따스한 햇살과 푸른 녹음"),
    AUTUMN("autumn", "가을", "붉은 단풍과 황금빛 노을"),
    WINTER("winter", "겨울", "하얀 설원과 차가운 겨울빛")
}

/**
 * Mutable zero-allocation per-frame four-season weights.
 * Weights always sum to 1.0f and are uploaded as `vec4(spring, summer, autumn, winter)`.
 */
class SeasonState(
    var spring: Float = 0f,
    var summer: Float = 1f,
    var autumn: Float = 0f,
    var winter: Float = 0f
) {
    val isPureSummer: Boolean
        get() = summer >= 0.999f && spring <= 0.001f && autumn <= 0.001f && winter <= 0.001f

    fun setExact(type: SeasonType) {
        spring = if (type == SeasonType.SPRING) 1f else 0f
        summer = if (type == SeasonType.SUMMER) 1f else 0f
        autumn = if (type == SeasonType.AUTUMN) 1f else 0f
        winter = if (type == SeasonType.WINTER) 1f else 0f
    }

    companion object {
        val DEFAULT_SUMMER = SeasonState(spring = 0f, summer = 1f, autumn = 0f, winter = 0f)
    }
}

/**
 * Smooth continuous 4-season state controller with optional automatic cycle
 * (`SPRING -> SUMMER -> AUTUMN -> WINTER -> SPRING`).
 */
class SeasonSimulation {
    @Volatile
    var targetSeason: SeasonType = SeasonType.SUMMER
        private set

    @Volatile
    var autoCycle: Boolean = false
        private set

    val state: SeasonState = SeasonState()

    private var cycleTimer = 0f

    fun setSeason(type: SeasonType, disableAuto: Boolean = true) {
        if (disableAuto) {
            autoCycle = false
        }
        targetSeason = type
        cycleTimer = 0f
    }

    fun setAutoSeason(enabled: Boolean) {
        autoCycle = enabled
        cycleTimer = 0f
    }

    fun step(dtRaw: Float) {
        val dt = dtRaw.coerceIn(0f, 0.1f)
        if (dt <= 0f) return

        if (autoCycle) {
            cycleTimer += dt
            if (cycleTimer >= AUTO_PHASE_DURATION_SEC) {
                cycleTimer -= AUTO_PHASE_DURATION_SEC
                targetSeason = nextSeason(targetSeason)
            }
        }

        val tSpring = if (targetSeason == SeasonType.SPRING) 1f else 0f
        val tSummer = if (targetSeason == SeasonType.SUMMER) 1f else 0f
        val tAutumn = if (targetSeason == SeasonType.AUTUMN) 1f else 0f
        val tWinter = if (targetSeason == SeasonType.WINTER) 1f else 0f

        // Smooth exponential blend (~2.6s perceptual crossfade between seasons)
        val alpha = 1f - exp(-dt * TRANSITION_RATE)

        var sp = lerp(state.spring, tSpring, alpha)
        var su = lerp(state.summer, tSummer, alpha)
        var au = lerp(state.autumn, tAutumn, alpha)
        var wi = lerp(state.winter, tWinter, alpha)

        // Snap residual tails so pure Summer re-enables the shader fast-path cleanly
        if (kotlin.math.abs(sp - tSpring) < 0.0008f) sp = tSpring
        if (kotlin.math.abs(su - tSummer) < 0.0008f) su = tSummer
        if (kotlin.math.abs(au - tAutumn) < 0.0008f) au = tAutumn
        if (kotlin.math.abs(wi - tWinter) < 0.0008f) wi = tWinter

        val sum = sp + su + au + wi
        if (sum > 1e-5f) {
            val inv = 1f / sum
            state.spring = (sp * inv).coerceIn(0f, 1f)
            state.summer = (su * inv).coerceIn(0f, 1f)
            state.autumn = (au * inv).coerceIn(0f, 1f)
            state.winter = (wi * inv).coerceIn(0f, 1f)
        } else {
            state.setExact(targetSeason)
        }
    }

    private fun nextSeason(current: SeasonType): SeasonType = when (current) {
        SeasonType.SPRING -> SeasonType.SUMMER
        SeasonType.SUMMER -> SeasonType.AUTUMN
        SeasonType.AUTUMN -> SeasonType.WINTER
        SeasonType.WINTER -> SeasonType.SPRING
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    companion object {
        const val AUTO_PHASE_DURATION_SEC = 28.0f
        private const val TRANSITION_RATE = 1.65f
    }
}

/**
 * GPU-accelerated OpenGL ES 2.0 toroidal particle renderer for:
 *  - Spring: drifting sunlit cherry blossom petals (벚꽃잎)
 *  - Autumn: tumbling crimson, amber, and golden maple leaves (낙엽)
 *
 * Winter ambient snowfall is driven cleanly through [WeatherPrecipitationRenderer] so snow
 * blends seamlessly with Storm/Snow weather presets without double-drawing snow volumes.
 */
class SeasonParticleRenderer {
    private var initialized = false

    private var foliageProgram = 0
    private var fUVp = -1
    private var fUCamRight = -1
    private var fUCamUp = -1
    private var fUBoxCenter = -1
    private var fUBoxSize = -1
    private var fUTime = -1
    private var fUWind = -1
    private var fUWindDir = -1
    private var fUIntensity = -1
    private var fUMode = -1 // 0.0 = Spring cherry blossom petals, 1.0 = Autumn falling leaves
    private var fASeed = -1
    private var fACorner = -1
    private var fAExtra = -1

    private var petalVbo = 0
    private var petalVertCount = 0
    private var leafVbo = 0
    private var leafVertCount = 0

    fun onSurfaceCreated() {
        initialized = false
        foliageProgram = 0
        petalVbo = 0
        leafVbo = 0
    }

    fun ensureInitialized() {
        if (initialized) return

        foliageProgram = linkProgram(FOLIAGE_VS, FOLIAGE_FS)
        fUVp = GLES20.glGetUniformLocation(foliageProgram, "uVP")
        fUCamRight = GLES20.glGetUniformLocation(foliageProgram, "uCamRight")
        fUCamUp = GLES20.glGetUniformLocation(foliageProgram, "uCamUp")
        fUBoxCenter = GLES20.glGetUniformLocation(foliageProgram, "uBoxCenter")
        fUBoxSize = GLES20.glGetUniformLocation(foliageProgram, "uBoxSize")
        fUTime = GLES20.glGetUniformLocation(foliageProgram, "uTime")
        fUWind = GLES20.glGetUniformLocation(foliageProgram, "uWind")
        fUWindDir = GLES20.glGetUniformLocation(foliageProgram, "uWindDir")
        fUIntensity = GLES20.glGetUniformLocation(foliageProgram, "uIntensity")
        fUMode = GLES20.glGetUniformLocation(foliageProgram, "uMode")
        fASeed = GLES20.glGetAttribLocation(foliageProgram, "aSeed")
        fACorner = GLES20.glGetAttribLocation(foliageProgram, "aCorner")
        fAExtra = GLES20.glGetAttribLocation(foliageProgram, "aExtra")

        val petalData = buildParticleQuads(count = PETAL_COUNT, seedOffset = 919)
        petalVbo = uploadStaticFloatVbo(petalData)
        petalVertCount = PETAL_COUNT * 6

        val leafData = buildParticleQuads(count = LEAF_COUNT, seedOffset = 1427)
        leafVbo = uploadStaticFloatVbo(leafData)
        leafVertCount = LEAF_COUNT * 6

        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        initialized = true
    }

    fun draw(
        vpMat: FloatArray,
        camX: Float, camY: Float, camZ: Float,
        targetX: Float, targetZ: Float,
        distance: Float,
        elapsed: Float,
        weather: WeatherState,
        season: SeasonState,
        targetY: Float = 0f
    ) {
        if (!initialized || foliageProgram == 0) return

        // Suppress petals/leaves gently during heavy downpours so storms remain crisp
        val stormDamp = (1f - weather.rainIntensity * 0.55f).coerceIn(0.35f, 1f)
        val springWeight = season.spring * stormDamp
        val autumnWeight = season.autumn * stormDamp
        if (springWeight <= 0.015f && autumnWeight <= 0.015f) return

        val altFade = 1f - smoothstep(210f, 440f, distance)
        if (altFade <= 0.01f) return

        // Camera basis vectors for fluttering screen-oriented quads
        var fx = targetX - camX
        var fy = targetY - camY
        var fz = targetZ - camZ
        val fl = max(1e-5f, sqrt(fx * fx + fy * fy + fz * fz))
        fx /= fl; fy /= fl; fz /= fl
        var rx = -fz; var rz = fx
        val rl = max(1e-5f, sqrt(rx * rx + rz * rz))
        rx /= rl; rz /= rl
        val ux = -rz * fy
        val uy = rz * fx - rx * fz
        val uz = rx * fy

        val boxW = (distance * 0.88f).coerceIn(26f, 148f)
        val boxH = (distance * 0.55f).coerceIn(18f, 86f)
        val focusX = targetX + (camX - targetX) * 0.30f
        val focusY = targetY + max(boxH * 0.44f, (camY - targetY) * 0.42f)
        val focusZ = targetZ + (camZ - targetZ) * 0.30f

        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthMask(false)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)

        GLES20.glUseProgram(foliageProgram)
        GLES20.glUniformMatrix4fv(fUVp, 1, false, vpMat, 0)
        GLES20.glUniform3f(fUCamRight, rx, 0f, rz)
        GLES20.glUniform3f(fUCamUp, ux, uy, uz)
        GLES20.glUniform3f(fUBoxCenter, focusX, focusY, focusZ)
        GLES20.glUniform3f(fUBoxSize, boxW, boxH, boxW)
        GLES20.glUniform1f(fUTime, elapsed)
        GLES20.glUniform1f(fUWind, max(1.0f, weather.windMult))
        GLES20.glUniform2f(fUWindDir, weather.windDirX, weather.windDirZ)

        val stride = 7 * 4

        // Pass 1: Spring drifting cherry blossom petals (벚꽃잎)
        if (springWeight > 0.015f && petalVertCount > 0) {
            GLES20.glUniform1f(fUIntensity, springWeight * altFade)
            GLES20.glUniform1f(fUMode, 0f)
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, petalVbo)
            GLES20.glEnableVertexAttribArray(fASeed)
            GLES20.glVertexAttribPointer(fASeed, 3, GLES20.GL_FLOAT, false, stride, 0)
            GLES20.glEnableVertexAttribArray(fACorner)
            GLES20.glVertexAttribPointer(fACorner, 2, GLES20.GL_FLOAT, false, stride, 3 * 4)
            GLES20.glEnableVertexAttribArray(fAExtra)
            GLES20.glVertexAttribPointer(fAExtra, 2, GLES20.GL_FLOAT, false, stride, 5 * 4)

            val drawVerts = ((PETAL_COUNT * (0.35f + 0.65f * springWeight))
                .toInt().coerceIn(140, PETAL_COUNT)) * 6
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, drawVerts)

            GLES20.glDisableVertexAttribArray(fASeed)
            GLES20.glDisableVertexAttribArray(fACorner)
            GLES20.glDisableVertexAttribArray(fAExtra)
        }

        // Pass 2: Autumn tumbling crimson/amber/gold leaves (낙엽)
        if (autumnWeight > 0.015f && leafVertCount > 0) {
            GLES20.glUniform1f(fUIntensity, autumnWeight * altFade)
            GLES20.glUniform1f(fUMode, 1f)
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, leafVbo)
            GLES20.glEnableVertexAttribArray(fASeed)
            GLES20.glVertexAttribPointer(fASeed, 3, GLES20.GL_FLOAT, false, stride, 0)
            GLES20.glEnableVertexAttribArray(fACorner)
            GLES20.glVertexAttribPointer(fACorner, 2, GLES20.GL_FLOAT, false, stride, 3 * 4)
            GLES20.glEnableVertexAttribArray(fAExtra)
            GLES20.glVertexAttribPointer(fAExtra, 2, GLES20.GL_FLOAT, false, stride, 5 * 4)

            val drawVerts = ((LEAF_COUNT * (0.35f + 0.65f * autumnWeight))
                .toInt().coerceIn(120, LEAF_COUNT)) * 6
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, drawVerts)

            GLES20.glDisableVertexAttribArray(fASeed)
            GLES20.glDisableVertexAttribArray(fACorner)
            GLES20.glDisableVertexAttribArray(fAExtra)
        }

        GLES20.glDepthMask(true)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glDisable(GLES20.GL_BLEND)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
    }

    private fun buildParticleQuads(count: Int, seedOffset: Int): FloatArray {
        val out = FloatArray(count * 6 * 7)
        val corners = arrayOf(
            floatArrayOf(-1f, -1f), floatArrayOf(1f, -1f), floatArrayOf(1f, 1f),
            floatArrayOf(-1f, -1f), floatArrayOf(1f, 1f), floatArrayOf(-1f, 1f)
        )
        var ptr = 0
        for (i in 0 until count) {
            val s0 = hash01(i * 17 + seedOffset)
            val s1 = hash01(i * 31 + seedOffset + 19)
            val s2 = hash01(i * 47 + seedOffset + 53)
            val e0 = hash01(i * 61 + seedOffset + 97)
            val e1 = hash01(i * 83 + seedOffset + 131)
            for (c in 0 until 6) {
                out[ptr++] = s0
                out[ptr++] = s1
                out[ptr++] = s2
                out[ptr++] = corners[c][0]
                out[ptr++] = corners[c][1]
                out[ptr++] = e0
                out[ptr++] = e1
            }
        }
        return out
    }

    private fun hash01(n: Int): Float {
        var x = n xor (n shl 13)
        x = x xor (x ushr 17)
        x = x xor (x shl 5)
        return ((x and 0x7FFFFFFF).toFloat() / 0x7FFFFFFF.toFloat())
    }

    private fun smoothstep(e0: Float, e1: Float, x: Float): Float {
        val t = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    private fun uploadStaticFloatVbo(data: FloatArray): Int {
        val ids = IntArray(1)
        GLES20.glGenBuffers(1, ids, 0)
        val buf = ByteBuffer.allocateDirect(data.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        buf.put(data).position(0)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, ids[0])
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, data.size * 4, buf, GLES20.GL_STATIC_DRAW)
        return ids[0]
    }

    private fun linkProgram(vsSrc: String, fsSrc: String): Int {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vsSrc)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fsSrc)
        val prog = GLES20.glCreateProgram()
        GLES20.glAttachShader(prog, vs)
        GLES20.glAttachShader(prog, fs)
        GLES20.glLinkProgram(prog)
        GLES20.glDeleteShader(vs)
        GLES20.glDeleteShader(fs)
        return prog
    }

    private fun compileShader(type: Int, src: String): Int {
        val s = GLES20.glCreateShader(type)
        GLES20.glShaderSource(s, src)
        GLES20.glCompileShader(s)
        return s
    }

    companion object {
        private const val PETAL_COUNT = 640
        private const val LEAF_COUNT = 560

        private const val FOLIAGE_VS = """
            precision highp float;
            attribute vec3 aSeed;
            attribute vec2 aCorner;
            attribute vec2 aExtra;

            uniform mat4 uVP;
            uniform vec3 uCamRight;
            uniform vec3 uCamUp;
            uniform vec3 uBoxCenter;
            uniform vec3 uBoxSize;
            uniform float uTime;
            uniform float uWind;
            uniform vec2 uWindDir;
            uniform float uMode;

            varying vec2 vUv;
            varying float vEdgeFade;
            varying float vTint;
            varying float vFlip;

            void main() {
                // Spring petals float lightly & drift wide; Autumn leaves glide faster with lively spin
                float fallSpd = mix(2.3 + aExtra.x * 1.9, 3.6 + aExtra.x * 2.8, uMode);
                float driftSpd = mix(3.8, 5.2, uMode) * uWind;
                float swayPhase = uTime * mix(1.45, 2.15, uMode) + aSeed.x * 18.0 + aExtra.y * 9.0;
                float swayAmp = mix(1.65, 2.25, uMode);

                vec3 drift = vec3(
                    uWindDir.x * uTime * driftSpd + sin(swayPhase) * swayAmp + cos(swayPhase * 0.62) * 0.75,
                    -uTime * fallSpd + sin(swayPhase * 1.3) * 0.35,
                    uWindDir.y * uTime * driftSpd + cos(swayPhase * 0.88 + aSeed.z * 11.0) * swayAmp
                );

                // Seamless toroidal wrapping around camera volume
                vec3 p = aSeed * uBoxSize + drift;
                vec3 rel = mod(p - uBoxCenter + uBoxSize * 0.5, uBoxSize) - uBoxSize * 0.5;
                vec3 worldCenter = uBoxCenter + rel;

                // Fade softly near box boundaries and right above sea level
                vec3 normRel = abs(rel) / (uBoxSize * 0.5);
                float boxEdge = 1.0 - smoothstep(0.68, 1.0, max(normRel.x, max(normRel.y, normRel.z)));
                float groundFade = smoothstep(0.20, 2.2, worldCenter.y);
                vEdgeFade = boxEdge * groundFade;

                // 2D rotation + 3D flutter foreshortening so petals/leaves tumble naturally
                float rotAngle = uTime * mix(1.8, 2.9, uMode) * (0.6 + aExtra.y) + aSeed.y * 12.5;
                float cR = cos(rotAngle);
                float sR = sin(rotAngle);
                float flutter = 0.42 + 0.58 * abs(cos(uTime * mix(2.7, 3.8, uMode) + aSeed.z * 15.0));

                float baseSz = mix(0.15 + aExtra.y * 0.14, 0.21 + aExtra.y * 0.18, uMode);
                float sz = baseSz * (0.68 + uBoxSize.x * 0.0065);
                vec2 localC = vec2(aCorner.x * sz, aCorner.y * sz * flutter);
                vec2 rotC = vec2(localC.x * cR - localC.y * sR, localC.x * sR + localC.y * cR);

                vec3 worldPos = worldCenter + uCamRight * rotC.x + uCamUp * rotC.y;

                vUv = aCorner;
                vTint = aExtra.x;
                vFlip = flutter;
                gl_Position = uVP * vec4(worldPos, 1.0);
            }
        """

        private const val FOLIAGE_FS = """
            precision mediump float;
            uniform float uIntensity;
            uniform float uMode;
            varying vec2 vUv;
            varying float vEdgeFade;
            varying float vTint;
            varying float vFlip;

            void main() {
                vec2 p = vUv;
                float shapeAlpha = 0.0;
                vec3 col = vec3(1.0);

                if (uMode < 0.5) {
                    // Spring cherry blossom petal (teardrop/oval with subtle top notch)
                    vec2 q = vec2(p.x * 1.18, p.y * 0.92 + 0.06);
                    float d = length(q) + smoothstep(0.10, 0.95, p.y) * 0.18 * (1.0 - smoothstep(0.0, 0.35, abs(p.x)));
                    shapeAlpha = 1.0 - smoothstep(0.62, 0.96, d);
                    if (shapeAlpha < 0.04) discard;

                    // Luminous soft sakura pink -> blush white gradient
                    vec3 deepPink = vec3(0.98, 0.64, 0.77);
                    vec3 paleBlush = vec3(1.00, 0.91, 0.95);
                    col = mix(deepPink, paleBlush, clamp(vTint * 0.65 + (p.y * 0.5 + 0.5) * 0.45, 0.0, 1.0));
                    // Subtle sunlit translucency glint as petal turns face-on
                    col *= (0.86 + 0.22 * vFlip);
                } else {
                    // Autumn maple/ginkgo leaf silhouette (pointed oval + lobed edges)
                    float angle = atan(p.y, p.x);
                    float lobe = 1.0 - 0.16 * abs(sin(angle * 2.5));
                    vec2 q = vec2(p.x * 1.08, p.y * 0.96);
                    float d = length(q) / max(0.55, lobe);
                    shapeAlpha = 1.0 - smoothstep(0.64, 0.96, d);
                    if (shapeAlpha < 0.04) discard;

                    // Rich autumn palette: crimson maple -> burnt orange -> harvest gold
                    vec3 crimson = vec3(0.84, 0.17, 0.09);
                    vec3 burntOrange = vec3(0.94, 0.45, 0.10);
                    vec3 harvestGold = vec3(0.96, 0.73, 0.16);
                    vec3 midCol = mix(crimson, burntOrange, smoothstep(0.08, 0.52, vTint));
                    col = mix(midCol, harvestGold, smoothstep(0.52, 0.92, vTint));
                    // Central leaf vein & sunlit edge highlight
                    float vein = 1.0 - smoothstep(0.0, 0.12, abs(p.x));
                    col *= mix(1.0, 0.78, vein * 0.55) * (0.82 + 0.26 * vFlip);
                }

                float alpha = shapeAlpha * vEdgeFade * uIntensity * mix(0.84, 0.92, uMode);
                if (alpha < 0.015) discard;
                gl_FragColor = vec4(col, alpha);
            }
        """
    }
}
