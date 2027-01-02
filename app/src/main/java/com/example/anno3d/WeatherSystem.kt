package com.example.anno3d

import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

/**
 * Supported dynamic European atmosphere presets for the Anno 1800 3D world.
 * CLEAR maps strictly to zero weather offsets so the locked baseline scene stays 100% identical.
 */
enum class WeatherType(
    val id: String,
    val labelKo: String,
    val subtitleKo: String
) {
    CLEAR("clear", "맑음", "따스한 오후 햇살"),
    FOG("fog", "안개", "자욱한 아침 물안개"),
    RAIN("rain", "비", "촉촉한 비와 젖은 대지"),
    STORM("storm", "폭풍", "천둥 번개와 거센 폭우"),
    SNOW("snow", "눈", "흩날리는 함박눈과 설경")
}

/**
 * Mutable per-frame interpolated weather uniforms (zero allocations during rendering).
 *
 * Packed into two vec4 uniforms shared across Sky, Village, Settlements, Terrain, Shadows & Ocean:
 * - uWeatherA = (overcast, wetness, snowAccum, fogBoost)
 * - uWeatherB = (lightningFlash, windMult, rainIntensity, snowIntensity)
 */
class WeatherState {
    var overcast: Float = 0f
    var wetness: Float = 0f
    var snowAccum: Float = 0f
    var fogBoost: Float = 0f
    var lightningFlash: Float = 0f
    var windMult: Float = 1f
    var rainIntensity: Float = 0f
    var snowIntensity: Float = 0f

    // Storm sky lightning bolt transient state
    var boltAlpha: Float = 0f
    var boltAzimuth: Float = 0.4f
    var boltSeed: Float = 0f

    // Live world wind direction (unit vector pointing in the direction the wind blows TOWARD)
    var windAngle: Float = 0.50f
    var windDirX: Float = cos(0.50f)
    var windDirZ: Float = sin(0.50f)

    val isCompletelyClear: Boolean
        get() = overcast < 0.0005f &&
            wetness < 0.0005f &&
            snowAccum < 0.0005f &&
            fogBoost < 0.0005f &&
            lightningFlash < 0.0005f &&
            rainIntensity < 0.0005f &&
            snowIntensity < 0.0005f
}

/**
 * Smooth physically-inspired weather simulator with exponential atmosphere blending,
 * realistic drying/snow-melt hysteresis, gust modulation, multi-pulse storm lightning,
 * and optional automatic weather progression.
 */
class WeatherSimulation {

    @Volatile
    var targetWeather: WeatherType = WeatherType.CLEAR

    @Volatile
    var autoCycle: Boolean = false

    val state = WeatherState()

    private var cycleTimer = 0f
    private var cycleIndex = 0
    private var gustClock = 0f
    private var windDirClock = 0f

    // Multi-pulse thunderstorm lightning state
    private var nextLightningIn = 3.2f
    private var lightningAge = 99f
    private var hasDoublePulse = true
    private val rng = Random(180077)

    fun setWeather(type: WeatherType, disableAuto: Boolean = true) {
        targetWeather = type
        if (disableAuto) {
            autoCycle = false
        }
        if (type == WeatherType.STORM) {
            // Trigger an exciting initial storm flash soon after switching to Storm
            nextLightningIn = nextLightningIn.coerceAtMost(1.8f)
        }
    }

    fun setAutoWeather(enabled: Boolean) {
        autoCycle = enabled
        if (enabled) {
            cycleTimer = 0f
            val idx = AUTO_SEQUENCE.indexOf(targetWeather)
            cycleIndex = if (idx >= 0) idx else 0
        }
    }

    fun step(dt: Float) {
        if (autoCycle) {
            cycleTimer += dt
            if (cycleTimer >= AUTO_PHASE_DURATION_SEC) {
                cycleTimer = 0f
                cycleIndex = (cycleIndex + 1) % AUTO_SEQUENCE.size
                targetWeather = AUTO_SEQUENCE[cycleIndex]
                if (targetWeather == WeatherType.STORM) {
                    nextLightningIn = 2.0f
                }
            }
        }

        val target = targetWeather
        val tOvercast: Float
        val tWetness: Float
        val tSnowAccum: Float
        val tFogBoost: Float
        val tWindBase: Float
        val tRain: Float
        val tSnow: Float

        when (target) {
            WeatherType.CLEAR -> {
                tOvercast = 0f; tWetness = 0f; tSnowAccum = 0f; tFogBoost = 0f
                tWindBase = 1.0f; tRain = 0f; tSnow = 0f
            }
            WeatherType.FOG -> {
                tOvercast = 0.52f; tWetness = 0.24f; tSnowAccum = 0f; tFogBoost = 0.92f
                tWindBase = 0.72f; tRain = 0f; tSnow = 0f
            }
            WeatherType.RAIN -> {
                tOvercast = 0.80f; tWetness = 0.88f; tSnowAccum = 0f; tFogBoost = 0.42f
                tWindBase = 1.85f; tRain = 0.72f; tSnow = 0f
            }
            WeatherType.STORM -> {
                tOvercast = 1.0f; tWetness = 1.0f; tSnowAccum = 0f; tFogBoost = 0.66f
                tWindBase = 3.05f; tRain = 1.0f; tSnow = 0f
            }
            WeatherType.SNOW -> {
                tOvercast = 0.68f; tWetness = 0.0f; tSnowAccum = 0.92f; tFogBoost = 0.50f
                tWindBase = 1.38f; tRain = 0f; tSnow = 0.95f
            }
        }

        val fastBlend = 1f - exp(-1.25f * dt)
        val precipBlend = 1f - exp(-1.65f * dt)
        val wetRate = if (tWetness > state.wetness) 0.95f else 0.44f
        val wetBlend = 1f - exp(-wetRate * dt)
        val snowRate = when {
            tSnowAccum > state.snowAccum -> 0.42f
            tRain > 0.2f -> 1.05f
            else -> 0.58f
        }
        val snowBlend = 1f - exp(-snowRate * dt)

        state.overcast += (tOvercast - state.overcast) * fastBlend
        state.fogBoost += (tFogBoost - state.fogBoost) * fastBlend
        state.rainIntensity += (tRain - state.rainIntensity) * precipBlend
        state.snowIntensity += (tSnow - state.snowIntensity) * precipBlend
        state.wetness += (tWetness - state.wetness) * wetBlend
        state.snowAccum += (tSnowAccum - state.snowAccum) * snowBlend

        // Subtle live gust breathing when windy (zero fluctuation in Clear so baseline stays exact)
        gustClock += dt
        val gustWave = if (tWindBase > 1.15f) {
            val strength = (tWindBase - 1.0f) * 0.16f
            (sin(gustClock * 0.85f) * 0.6f + sin(gustClock * 2.15f + 1.3f) * 0.4f) * strength
        } else {
            0f
        }
        val desiredWind = (tWindBase + gustWave).coerceAtLeast(0.55f)
        state.windMult += (desiredWind - state.windMult) * fastBlend

        // Live organic world wind direction (smooth synoptic shifts + gust veering)
        windDirClock += dt
        val extraWind = (state.windMult - 1.0f).coerceAtLeast(0f)
        val shiftAmp = 0.44f + extraWind * 0.24f
        val slowShift = sin(windDirClock * 0.13f) * shiftAmp +
            sin(windDirClock * 0.052f + 1.4f) * (shiftAmp * 0.52f)
        val gustVeer = sin(windDirClock * 0.58f + 0.7f) * (0.07f + extraWind * 0.08f)
        val targetAngle = 0.50f + slowShift + gustVeer
        val dirBlend = 1f - exp(-0.90f * dt)
        state.windAngle += (targetAngle - state.windAngle) * dirBlend
        state.windDirX = cos(state.windAngle)
        state.windDirZ = sin(state.windAngle)

        // Snap tiny tail values cleanly to exact 0 / 1 when returning to CLEAR
        if (target == WeatherType.CLEAR) {
            if (state.overcast < 0.001f) state.overcast = 0f
            if (state.wetness < 0.001f) state.wetness = 0f
            if (state.snowAccum < 0.001f) state.snowAccum = 0f
            if (state.fogBoost < 0.001f) state.fogBoost = 0f
            if (state.rainIntensity < 0.001f) state.rainIntensity = 0f
            if (state.snowIntensity < 0.001f) state.snowIntensity = 0f
            if (kotlin.math.abs(state.windMult - 1.0f) < 0.001f) state.windMult = 1.0f
        }

        // Sporadic double-pulse thunderstorm lightning generator
        val stormActive = state.overcast > 0.78f && state.rainIntensity > 0.72f && state.windMult > 2.25f
        if (stormActive) {
            nextLightningIn -= dt
            if (nextLightningIn <= 0f) {
                lightningAge = 0f
                hasDoublePulse = rng.nextFloat() < 0.72f
                state.boltAzimuth = (rng.nextFloat() - 0.5f) * 1.15f
                state.boltSeed = rng.nextFloat() * 100f
                nextLightningIn = 3.4f + rng.nextFloat() * 4.4f
            }
        } else {
            nextLightningIn = nextLightningIn.coerceAtLeast(1.8f)
        }

        if (lightningAge < 1.2f) {
            lightningAge += dt
            val t = lightningAge
            // Sharp main discharge pulse + realistic secondary re-strike flicker
            val pulse1 = exp(-((t - 0.035f) * (t - 0.035f)) / 0.0012f)
            val pulse2 = if (hasDoublePulse) {
                exp(-((t - 0.165f) * (t - 0.165f)) / 0.0022f) * 0.78f
            } else {
                0f
            }
            val afterGlow = exp(-max(0f, t - 0.04f) * 5.8f) * 0.36f
            state.lightningFlash = max(max(pulse1, pulse2), afterGlow).coerceIn(0f, 1f)
            state.boltAlpha = max(pulse1, pulse2 * 0.9f).coerceIn(0f, 1f)
        } else {
            state.lightningFlash = 0f
            state.boltAlpha = 0f
        }
    }

    companion object {
        private const val AUTO_PHASE_DURATION_SEC = 24f
        private val AUTO_SEQUENCE = arrayOf(
            WeatherType.CLEAR,
            WeatherType.FOG,
            WeatherType.RAIN,
            WeatherType.STORM,
            WeatherType.RAIN,
            WeatherType.CLEAR,
            WeatherType.SNOW
        )
    }
}

/**
 * GPU-accelerated OpenGL ES 2.0 3D weather precipitation & storm-bolt renderer.
 *
 * Uses compact static VBOs (~170 KB total) wrapped toroidally around the camera/target in the
 * vertex shader for silky 60fps performance with ZERO per-frame CPU vertex updates or allocations.
 */
class WeatherPrecipitationRenderer {

    private var rainProgram = 0
    private var snowProgram = 0
    private var splashProgram = 0
    private var boltProgram = 0

    private var rainVbo = 0
    private var rainVertCount = 0
    private var snowVbo = 0
    private var snowVertCount = 0
    private var splashVbo = 0
    private var splashVertCount = 0
    private var boltVbo = 0
    private var boltVertCount = 0

    // Rain uniforms/attribs
    private var rUVp = -1; private var rUCamPos = -1; private var rUBoxCenter = -1
    private var rUBoxSize = -1; private var rUTime = -1; private var rUWind = -1; private var rUWindDir = -1
    private var rUIntensity = -1; private var rUFlash = -1
    private var rASeed = -1; private var rACorner = -1; private var rAExtra = -1

    // Snow uniforms/attribs
    private var sUVp = -1; private var sUCamRight = -1; private var sUCamUp = -1
    private var sUBoxCenter = -1; private var sUBoxSize = -1; private var sUTime = -1
    private var sUWind = -1; private var sUWindDir = -1; private var sUIntensity = -1
    private var sASeed = -1; private var sACorner = -1; private var sAExtra = -1

    // Ground splash uniforms/attribs
    private var pUVp = -1; private var pUBoxCenter = -1; private var pUBoxRadius = -1
    private var pUTime = -1; private var pUIntensity = -1; private var pUFlash = -1
    private var pASeed = -1; private var pACorner = -1; private var pAExtra = -1

    // Lightning bolt uniforms/attribs
    private var bUVp = -1; private var bUOrigin = -1; private var bURight = -1
    private var bUScale = -1; private var bUAlpha = -1; private var bUSeed = -1
    private var bAPos = -1

    private var initialized = false

    fun onSurfaceCreated() {
        initialized = false
        rainProgram = 0; snowProgram = 0; splashProgram = 0; boltProgram = 0
        rainVbo = 0; snowVbo = 0; splashVbo = 0; boltVbo = 0
        rainVertCount = 0; snowVertCount = 0; splashVertCount = 0; boltVertCount = 0
    }

    fun ensureInitialized() {
        if (initialized) return

        rainProgram = linkProgram(RAIN_VS, RAIN_FS)
        rUVp = GLES20.glGetUniformLocation(rainProgram, "uVP")
        rUCamPos = GLES20.glGetUniformLocation(rainProgram, "uCamPos")
        rUBoxCenter = GLES20.glGetUniformLocation(rainProgram, "uBoxCenter")
        rUBoxSize = GLES20.glGetUniformLocation(rainProgram, "uBoxSize")
        rUTime = GLES20.glGetUniformLocation(rainProgram, "uTime")
        rUWind = GLES20.glGetUniformLocation(rainProgram, "uWind")
        rUWindDir = GLES20.glGetUniformLocation(rainProgram, "uWindDir")
        rUIntensity = GLES20.glGetUniformLocation(rainProgram, "uIntensity")
        rUFlash = GLES20.glGetUniformLocation(rainProgram, "uFlash")
        rASeed = GLES20.glGetAttribLocation(rainProgram, "aSeed")
        rACorner = GLES20.glGetAttribLocation(rainProgram, "aCorner")
        rAExtra = GLES20.glGetAttribLocation(rainProgram, "aExtra")

        snowProgram = linkProgram(SNOW_VS, SNOW_FS)
        sUVp = GLES20.glGetUniformLocation(snowProgram, "uVP")
        sUCamRight = GLES20.glGetUniformLocation(snowProgram, "uCamRight")
        sUCamUp = GLES20.glGetUniformLocation(snowProgram, "uCamUp")
        sUBoxCenter = GLES20.glGetUniformLocation(snowProgram, "uBoxCenter")
        sUBoxSize = GLES20.glGetUniformLocation(snowProgram, "uBoxSize")
        sUTime = GLES20.glGetUniformLocation(snowProgram, "uTime")
        sUWind = GLES20.glGetUniformLocation(snowProgram, "uWind")
        sUWindDir = GLES20.glGetUniformLocation(snowProgram, "uWindDir")
        sUIntensity = GLES20.glGetUniformLocation(snowProgram, "uIntensity")
        sASeed = GLES20.glGetAttribLocation(snowProgram, "aSeed")
        sACorner = GLES20.glGetAttribLocation(snowProgram, "aCorner")
        sAExtra = GLES20.glGetAttribLocation(snowProgram, "aExtra")

        splashProgram = linkProgram(SPLASH_VS, SPLASH_FS)
        pUVp = GLES20.glGetUniformLocation(splashProgram, "uVP")
        pUBoxCenter = GLES20.glGetUniformLocation(splashProgram, "uBoxCenter")
        pUBoxRadius = GLES20.glGetUniformLocation(splashProgram, "uBoxRadius")
        pUTime = GLES20.glGetUniformLocation(splashProgram, "uTime")
        pUIntensity = GLES20.glGetUniformLocation(splashProgram, "uIntensity")
        pUFlash = GLES20.glGetUniformLocation(splashProgram, "uFlash")
        pASeed = GLES20.glGetAttribLocation(splashProgram, "aSeed")
        pACorner = GLES20.glGetAttribLocation(splashProgram, "aCorner")
        pAExtra = GLES20.glGetAttribLocation(splashProgram, "aExtra")

        boltProgram = linkProgram(BOLT_VS, BOLT_FS)
        bUVp = GLES20.glGetUniformLocation(boltProgram, "uVP")
        bUOrigin = GLES20.glGetUniformLocation(boltProgram, "uOrigin")
        bURight = GLES20.glGetUniformLocation(boltProgram, "uRight")
        bUScale = GLES20.glGetUniformLocation(boltProgram, "uScale")
        bUAlpha = GLES20.glGetUniformLocation(boltProgram, "uAlpha")
        bUSeed = GLES20.glGetUniformLocation(boltProgram, "uSeed")
        bAPos = GLES20.glGetAttribLocation(boltProgram, "aPos")

        val rainData = buildParticleQuads(count = RAIN_COUNT, seedOffset = 101)
        rainVbo = uploadStaticFloatVbo(rainData)
        rainVertCount = RAIN_COUNT * 6

        val snowData = buildParticleQuads(count = SNOW_COUNT, seedOffset = 307)
        snowVbo = uploadStaticFloatVbo(snowData)
        snowVertCount = SNOW_COUNT * 6

        val splashData = buildParticleQuads(count = SPLASH_COUNT, seedOffset = 613)
        splashVbo = uploadStaticFloatVbo(splashData)
        splashVertCount = SPLASH_COUNT * 6

        val boltData = buildLightningBoltMesh()
        boltVbo = uploadStaticFloatVbo(boltData)
        boltVertCount = boltData.size / 4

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
        extraSnowIntensity: Float = 0f,
        targetY: Float = 0f
    ) {
        if (!initialized) return
        val effectiveSnow = max(weather.snowIntensity, extraSnowIntensity)
        val hasRain = weather.rainIntensity > 0.01f
        val hasSnow = effectiveSnow > 0.01f
        val hasBolt = weather.boltAlpha > 0.03f
        if (!hasRain && !hasSnow && !hasBolt) return

        // Camera basis vectors for screen-aligned snowflakes & lightning ribbon
        var fx = targetX - camX
        var fy = targetY - camY
        var fz = targetZ - camZ
        val fl = max(1e-5f, kotlin.math.sqrt(fx * fx + fy * fy + fz * fz))
        fx /= fl; fy /= fl; fz /= fl
        var rx = -fz; var rz = fx
        val rl = max(1e-5f, kotlin.math.sqrt(rx * rx + rz * rz))
        rx /= rl; rz /= rl
        val ux = -rz * fy
        val uy = rz * fx - rx * fz
        val uz = rx * fy

        // Focus precipitation volume midway between camera & target, anchored above current terrain elevation (targetY)
        val altFade = 1f - smoothstep(210f, 440f, distance)
        val boxW = (distance * 0.85f).coerceIn(28f, 150f)
        val boxH = (distance * 0.58f).coerceIn(20f, 92f)
        val focusX = targetX + (camX - targetX) * 0.32f
        val focusY = targetY + max(boxH * 0.45f, (camY - targetY) * 0.46f)
        val focusZ = targetZ + (camZ - targetZ) * 0.32f

        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthMask(false)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        GLES20.glEnable(GLES20.GL_BLEND)

        // 1. 3D Slanted Rain Streaks
        if (hasRain && altFade > 0.01f && rainVertCount > 0) {
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            GLES20.glUseProgram(rainProgram)
            GLES20.glUniformMatrix4fv(rUVp, 1, false, vpMat, 0)
            GLES20.glUniform3f(rUCamPos, camX, camY, camZ)
            GLES20.glUniform3f(rUBoxCenter, focusX, focusY, focusZ)
            GLES20.glUniform3f(rUBoxSize, boxW, boxH, boxW)
            GLES20.glUniform1f(rUTime, elapsed)
            GLES20.glUniform1f(rUWind, weather.windMult)
            GLES20.glUniform2f(rUWindDir, weather.windDirX, weather.windDirZ)
            GLES20.glUniform1f(rUIntensity, weather.rainIntensity * altFade)
            GLES20.glUniform1f(rUFlash, weather.lightningFlash)

            val stride = 7 * 4
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, rainVbo)
            GLES20.glEnableVertexAttribArray(rASeed)
            GLES20.glVertexAttribPointer(rASeed, 3, GLES20.GL_FLOAT, false, stride, 0)
            GLES20.glEnableVertexAttribArray(rACorner)
            GLES20.glVertexAttribPointer(rACorner, 2, GLES20.GL_FLOAT, false, stride, 3 * 4)
            GLES20.glEnableVertexAttribArray(rAExtra)
            GLES20.glVertexAttribPointer(rAExtra, 2, GLES20.GL_FLOAT, false, stride, 5 * 4)

            val drawVerts = ((RAIN_COUNT * (0.45f + 0.55f * weather.rainIntensity)).toInt().coerceIn(200, RAIN_COUNT)) * 6
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, drawVerts)

            GLES20.glDisableVertexAttribArray(rASeed)
            GLES20.glDisableVertexAttribArray(rACorner)
            GLES20.glDisableVertexAttribArray(rAExtra)
        }

        // 2. Ground Rain Splash Ripples (visible on village streets & meadows when zoomed in)
        val splashFade = 1f - smoothstep(115f, 225f, distance)
        if (hasRain && splashFade > 0.01f && splashVertCount > 0 &&
            kotlin.math.abs(targetX) < 160f && kotlin.math.abs(targetZ) < 160f
        ) {
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            GLES20.glUseProgram(splashProgram)
            GLES20.glUniformMatrix4fv(pUVp, 1, false, vpMat, 0)
            GLES20.glUniform3f(pUBoxCenter, targetX, 0.045f, targetZ)
            GLES20.glUniform1f(pUBoxRadius, (distance * 0.44f).coerceIn(18f, 62f))
            GLES20.glUniform1f(pUTime, elapsed)
            GLES20.glUniform1f(pUIntensity, weather.rainIntensity * splashFade)
            GLES20.glUniform1f(pUFlash, weather.lightningFlash)

            val stride = 7 * 4
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, splashVbo)
            GLES20.glEnableVertexAttribArray(pASeed)
            GLES20.glVertexAttribPointer(pASeed, 3, GLES20.GL_FLOAT, false, stride, 0)
            GLES20.glEnableVertexAttribArray(pACorner)
            GLES20.glVertexAttribPointer(pACorner, 2, GLES20.GL_FLOAT, false, stride, 3 * 4)
            GLES20.glEnableVertexAttribArray(pAExtra)
            GLES20.glVertexAttribPointer(pAExtra, 2, GLES20.GL_FLOAT, false, stride, 5 * 4)

            val drawVerts = ((SPLASH_COUNT * (0.45f + 0.55f * weather.rainIntensity)).toInt().coerceIn(80, SPLASH_COUNT)) * 6
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, drawVerts)

            GLES20.glDisableVertexAttribArray(pASeed)
            GLES20.glDisableVertexAttribArray(pACorner)
            GLES20.glDisableVertexAttribArray(pAExtra)
        }

        // 3. 3D Drifting Soft Snowflakes
        if (hasSnow && altFade > 0.01f && snowVertCount > 0) {
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            GLES20.glUseProgram(snowProgram)
            GLES20.glUniformMatrix4fv(sUVp, 1, false, vpMat, 0)
            GLES20.glUniform3f(sUCamRight, rx, 0f, rz)
            GLES20.glUniform3f(sUCamUp, ux, uy, uz)
            GLES20.glUniform3f(sUBoxCenter, focusX, focusY, focusZ)
            GLES20.glUniform3f(sUBoxSize, boxW, boxH, boxW)
            GLES20.glUniform1f(sUTime, elapsed)
            GLES20.glUniform1f(sUWind, weather.windMult)
            GLES20.glUniform2f(sUWindDir, weather.windDirX, weather.windDirZ)
            GLES20.glUniform1f(sUIntensity, effectiveSnow * altFade)

            val stride = 7 * 4
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, snowVbo)
            GLES20.glEnableVertexAttribArray(sASeed)
            GLES20.glVertexAttribPointer(sASeed, 3, GLES20.GL_FLOAT, false, stride, 0)
            GLES20.glEnableVertexAttribArray(sACorner)
            GLES20.glVertexAttribPointer(sACorner, 2, GLES20.GL_FLOAT, false, stride, 3 * 4)
            GLES20.glEnableVertexAttribArray(sAExtra)
            GLES20.glVertexAttribPointer(sAExtra, 2, GLES20.GL_FLOAT, false, stride, 5 * 4)

            val drawVerts = ((SNOW_COUNT * (0.40f + 0.60f * effectiveSnow)).toInt().coerceIn(220, SNOW_COUNT)) * 6
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, drawVerts)

            GLES20.glDisableVertexAttribArray(sASeed)
            GLES20.glDisableVertexAttribArray(sACorner)
            GLES20.glDisableVertexAttribArray(sAExtra)
        }

        // 4. Jagged Sky-to-Ground Storm Lightning Bolt (additive electric glow during peak strike)
        if (hasBolt && boltVertCount > 0) {
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
            GLES20.glUseProgram(boltProgram)
            GLES20.glUniformMatrix4fv(bUVp, 1, false, vpMat, 0)
            // Position bolt along the upper-forward storm sky relative to camera look direction
            val hFx = -rz; val hFz = rx // Horizontal forward vector perpendicular to camera right
            val boltDist = (distance * 2.15f).coerceIn(135f, 4200f)
            val az = weather.boltAzimuth
            val cA = cos(az); val sA = sin(az)
            val dirX = hFx * cA + rx * sA
            val dirZ = hFz * cA + rz * sA
            val ox = targetX + dirX * boltDist
            val oz = targetZ + dirZ * boltDist
            val boltH = (distance * 1.45f).coerceIn(85f, 2400f)
            val boltW = (boltH * 0.011f).coerceIn(0.65f, 18f)

            GLES20.glUniform3f(bUOrigin, ox, 0f, oz)
            GLES20.glUniform3f(bURight, rx, 0f, rz)
            GLES20.glUniform2f(bUScale, boltW, boltH)
            GLES20.glUniform1f(bUAlpha, weather.boltAlpha)
            GLES20.glUniform1f(bUSeed, weather.boltSeed)

            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, boltVbo)
            GLES20.glEnableVertexAttribArray(bAPos)
            GLES20.glVertexAttribPointer(bAPos, 4, GLES20.GL_FLOAT, false, 4 * 4, 0)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, boltVertCount)
            GLES20.glDisableVertexAttribArray(bAPos)
        }

        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_BLEND)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
    }

    private fun buildParticleQuads(count: Int, seedOffset: Int): FloatArray {
        val rng = Random(seedOffset * 7919 + 42)
        val out = FloatArray(count * 6 * 7)
        var o = 0
        val corners = arrayOf(
            floatArrayOf(-1f, -1f),
            floatArrayOf(1f, -1f),
            floatArrayOf(1f, 1f),
            floatArrayOf(-1f, -1f),
            floatArrayOf(1f, 1f),
            floatArrayOf(-1f, 1f)
        )
        for (i in 0 until count) {
            val sx = rng.nextFloat()
            val sy = rng.nextFloat()
            val sz = rng.nextFloat()
            val speedVar = 0.78f + rng.nextFloat() * 0.48f
            val sizeVar = 0.72f + rng.nextFloat() * 0.56f
            for (c in corners) {
                out[o++] = sx
                out[o++] = sy
                out[o++] = sz
                out[o++] = c[0]
                out[o++] = c[1]
                out[o++] = speedVar
                out[o++] = sizeVar
            }
        }
        return out
    }

    /**
     * Builds a jagged forked lightning bolt ribbon in normalized coordinates:
     * x = jagged lateral offset, y = height [0..1], z = across-ribbon side [-1..+1], w = core width scale.
     */
    private fun buildLightningBoltMesh(): FloatArray {
        val verts = ArrayList<Float>(1600)
        fun addSegment(
            x0: Float, y0: Float, w0: Float,
            x1: Float, y1: Float, w1: Float
        ) {
            fun push(x: Float, y: Float, side: Float, w: Float) {
                verts.add(x); verts.add(y); verts.add(side); verts.add(w)
            }
            push(x0, y0, -1f, w0); push(x0, y0, 1f, w0); push(x1, y1, 1f, w1)
            push(x0, y0, -1f, w0); push(x1, y1, 1f, w1); push(x1, y1, -1f, w1)
        }

        val rng = Random(91800)
        val segs = 18
        var cx = 0f
        var cy = 1.0f
        for (i in 0 until segs) {
            val tNext = 1f - (i + 1).toFloat() / segs
            val nx = cx + (rng.nextFloat() - 0.5f) * 0.14f - cx * 0.18f
            val w0 = 1.15f - (i.toFloat() / segs) * 0.45f
            val w1 = 1.15f - ((i + 1).toFloat() / segs) * 0.45f
            addSegment(cx, cy, w0, nx, tNext, w1)

            // Secondary forks sprouting off upper-mid trunk
            if (i == 4 || i == 9) {
                val sideDir = if (i == 4) 1f else -1f
                var bx = nx
                var by = tNext
                for (b in 0 until 5) {
                    val bnx = bx + sideDir * (0.045f + rng.nextFloat() * 0.055f)
                    val bny = by - 0.055f
                    val bw0 = 0.52f * (1f - b * 0.16f)
                    val bw1 = 0.52f * (1f - (b + 1) * 0.16f)
                    addSegment(bx, by, bw0, bnx, bny, bw1)
                    bx = bnx
                    by = bny
                }
            }
            cx = nx
            cy = tNext
        }

        val arr = FloatArray(verts.size)
        for (i in verts.indices) arr[i] = verts[i]
        return arr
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

    private fun compileShader(type: Int, src: String): Int {
        val id = GLES20.glCreateShader(type)
        GLES20.glShaderSource(id, src)
        GLES20.glCompileShader(id)
        return id
    }

    private fun linkProgram(vs: String, fs: String): Int {
        val vsId = compileShader(GLES20.GL_VERTEX_SHADER, vs)
        val fsId = compileShader(GLES20.GL_FRAGMENT_SHADER, fs)
        val p = GLES20.glCreateProgram()
        GLES20.glAttachShader(p, vsId)
        GLES20.glAttachShader(p, fsId)
        GLES20.glLinkProgram(p)
        GLES20.glDeleteShader(vsId)
        GLES20.glDeleteShader(fsId)
        return p
    }

    private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    companion object {
        private const val RAIN_COUNT = 1650
        private const val SNOW_COUNT = 1350
        private const val SPLASH_COUNT = 280

        private const val RAIN_VS = """
            attribute vec3 aSeed;
            attribute vec2 aCorner;
            attribute vec2 aExtra;
            uniform mat4 uVP;
            uniform vec3 uCamPos;
            uniform vec3 uBoxCenter;
            uniform vec3 uBoxSize;
            uniform float uTime;
            uniform float uWind;
            uniform vec2 uWindDir;
            uniform float uIntensity;
            varying vec2 vCorner;
            varying float vAlpha;

            void main() {
                float speed = (28.0 + uWind * 7.5) * aExtra.x;
                vec3 drift = vec3(uWindDir.x * uWind * 4.9, -speed, uWindDir.y * uWind * 4.9);
                vec3 normOrigin = uBoxCenter / uBoxSize;
                vec3 normPos = fract(aSeed + (drift * uTime) / uBoxSize - normOrigin) - 0.5;
                vec3 worldPos = uBoxCenter + normPos * uBoxSize;

                // Softly fade streaks near toroidal volume edges & near ground
                float edgeX = 1.0 - smoothstep(0.36, 0.50, abs(normPos.x));
                float edgeY = 1.0 - smoothstep(0.34, 0.50, abs(normPos.y));
                float edgeZ = 1.0 - smoothstep(0.36, 0.50, abs(normPos.z));
                float groundMask = smoothstep(-0.2, 1.4, worldPos.y);

                vec3 streakDir = normalize(drift);
                vec3 toCam = normalize(uCamPos - worldPos);
                vec3 side = normalize(cross(toCam, streakDir) + vec3(0.0001, 0.0, 0.0001));

                float distScale = clamp(uBoxSize.x * 0.011, 0.48, 1.45);
                float halfWidth = 0.030 * aExtra.y * distScale;
                float halfLen = (0.72 + uWind * 0.16) * aExtra.y * distScale;
                vec3 pos = worldPos + side * (aCorner.x * halfWidth) + streakDir * (aCorner.y * halfLen);

                vCorner = aCorner;
                vAlpha = edgeX * edgeY * edgeZ * groundMask * uIntensity;
                gl_Position = uVP * vec4(pos, 1.0);
            }
        """

        private const val RAIN_FS = """
            precision mediump float;
            uniform float uFlash;
            varying vec2 vCorner;
            varying float vAlpha;

            void main() {
                float across = 1.0 - abs(vCorner.x);
                float along = 1.0 - abs(vCorner.y);
                float shape = across * across * smoothstep(0.0, 0.65, along);
                float a = shape * vAlpha * 0.44;
                if (a < 0.01) discard;
                vec3 rainCol = mix(vec3(0.76, 0.84, 0.94), vec3(0.96, 0.98, 1.0), uFlash * 0.75);
                gl_FragColor = vec4(rainCol, a);
            }
        """

        private const val SNOW_VS = """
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
            uniform float uIntensity;
            varying vec2 vCorner;
            varying float vAlpha;
            varying float vSeed;

            void main() {
                float fallSpeed = (2.8 + uWind * 0.55) * aExtra.x;
                vec3 drift = vec3(uWindDir.x * uWind * 1.65, -fallSpeed, uWindDir.y * uWind * 1.65);
                vec3 normOrigin = uBoxCenter / uBoxSize;
                vec3 normPos = fract(aSeed + (drift * uTime) / uBoxSize - normOrigin) - 0.5;
                vec3 worldPos = uBoxCenter + normPos * uBoxSize;

                // Organic helical 3D snowflake flutter
                float ph = aSeed.x * 62.83 + aSeed.z * 41.2 + uTime * (1.35 + aExtra.x * 0.7);
                worldPos.x += sin(ph) * (0.45 + uWind * 0.18);
                worldPos.z += cos(ph * 0.87 + aSeed.y * 19.0) * (0.42 + uWind * 0.16);

                float edgeX = 1.0 - smoothstep(0.36, 0.50, abs(normPos.x));
                float edgeY = 1.0 - smoothstep(0.34, 0.50, abs(normPos.y));
                float edgeZ = 1.0 - smoothstep(0.36, 0.50, abs(normPos.z));
                float groundMask = smoothstep(-0.1, 0.7, worldPos.y);

                float distScale = clamp(uBoxSize.x * 0.010, 0.45, 1.45);
                float radius = 0.145 * aExtra.y * distScale;
                vec3 pos = worldPos + (uCamRight * aCorner.x + uCamUp * aCorner.y) * radius;

                vCorner = aCorner;
                vAlpha = edgeX * edgeY * edgeZ * groundMask * uIntensity;
                vSeed = aSeed.x * 6.28318;
                gl_Position = uVP * vec4(pos, 1.0);
            }
        """

        private const val SNOW_FS = """
            precision mediump float;
            varying vec2 vCorner;
            varying float vAlpha;
            varying float vSeed;

            void main() {
                float r = length(vCorner);
                if (r > 1.0) discard;
                float ang = atan(vCorner.y, vCorner.x) + vSeed;
                float crystal = 0.82 + 0.18 * cos(ang * 6.0);
                float soft = smoothstep(1.0, 0.12, r / crystal);
                float core = smoothstep(0.55, 0.0, r) * 0.35;
                float a = clamp((soft * 0.72 + core) * vAlpha, 0.0, 0.92);
                if (a < 0.01) discard;
                gl_FragColor = vec4(0.95, 0.97, 1.0, a);
            }
        """

        private const val SPLASH_VS = """
            attribute vec3 aSeed;
            attribute vec2 aCorner;
            attribute vec2 aExtra;
            uniform mat4 uVP;
            uniform vec3 uBoxCenter;
            uniform float uBoxRadius;
            uniform float uTime;
            uniform float uIntensity;
            varying vec2 vCorner;
            varying float vPhase;
            varying float vAlpha;

            void main() {
                float span = uBoxRadius * 2.0;
                vec2 normOrigin = uBoxCenter.xz / span;
                // Jump each ripple to a new random spot every cycle
                float cycleRate = 1.95 * aExtra.x;
                float phase = fract(uTime * cycleRate + aSeed.y * 13.7);
                float cycleId = floor(uTime * cycleRate + aSeed.y * 13.7);
                vec2 jitter = vec2(
                    fract(sin(cycleId * 12.9898 + aSeed.x * 78.233) * 43758.5453),
                    fract(sin(cycleId * 39.346 + aSeed.z * 93.131) * 24634.6345)
                );
                vec2 normPos = fract(aSeed.xz + jitter - normOrigin) - 0.5;
                vec3 center = vec3(
                    uBoxCenter.x + normPos.x * span,
                    uBoxCenter.y,
                    uBoxCenter.z + normPos.y * span
                );

                float edgeFade = (1.0 - smoothstep(0.36, 0.50, abs(normPos.x))) *
                                 (1.0 - smoothstep(0.36, 0.50, abs(normPos.y)));
                float maxR = (0.28 + 0.16 * aExtra.y) * (0.35 + 0.65 * phase);
                vec3 pos = center + vec3(aCorner.x * maxR, 0.0, aCorner.y * maxR);

                vCorner = aCorner;
                vPhase = phase;
                vAlpha = edgeFade * (1.0 - phase) * uIntensity;
                gl_Position = uVP * vec4(pos, 1.0);
            }
        """

        private const val SPLASH_FS = """
            precision mediump float;
            uniform float uFlash;
            varying vec2 vCorner;
            varying float vPhase;
            varying float vAlpha;

            void main() {
                float r = length(vCorner);
                if (r > 1.0) discard;
                float ringPos = 0.25 + vPhase * 0.68;
                float ring = exp(-pow((r - ringPos) * 7.5, 2.0));
                float dotDrop = (1.0 - smoothstep(0.0, 0.35, r)) * (1.0 - smoothstep(0.0, 0.28, vPhase));
                float a = (ring * 0.55 + dotDrop * 0.70) * vAlpha * 0.62;
                if (a < 0.01) discard;
                vec3 col = mix(vec3(0.78, 0.86, 0.94), vec3(0.96, 0.98, 1.0), uFlash * 0.65);
                gl_FragColor = vec4(col, a);
            }
        """

        private const val BOLT_VS = """
            attribute vec4 aPos;
            uniform mat4 uVP;
            uniform vec3 uOrigin;
            uniform vec3 uRight;
            uniform vec2 uScale;
            uniform float uSeed;
            varying float vSide;
            varying float vHeight;

            void main() {
                float jitter = sin(aPos.y * 19.0 + uSeed) * 0.06 + cos(aPos.y * 37.0 - uSeed * 1.7) * 0.03;
                float lat = (aPos.x + jitter) * uScale.y * 0.38;
                float halfW = aPos.z * aPos.w * uScale.x * 2.2;
                vec3 wp = uOrigin + uRight * (lat + halfW) + vec3(0.0, aPos.y * uScale.y, 0.0);
                vSide = aPos.z;
                vHeight = aPos.y;
                gl_Position = uVP * vec4(wp, 1.0);
            }
        """

        private const val BOLT_FS = """
            precision mediump float;
            uniform float uAlpha;
            varying float vSide;
            varying float vHeight;

            void main() {
                float core = exp(-vSide * vSide * 10.0);
                float halo = exp(-vSide * vSide * 2.2) * 0.55;
                float topFade = smoothstep(1.0, 0.82, vHeight);
                float intensity = (core + halo) * uAlpha * topFade;
                vec3 col = mix(vec3(0.55, 0.74, 1.0), vec3(1.0, 1.0, 1.0), core);
                gl_FragColor = vec4(col, clamp(intensity, 0.0, 1.0));
            }
        """
    }
}
