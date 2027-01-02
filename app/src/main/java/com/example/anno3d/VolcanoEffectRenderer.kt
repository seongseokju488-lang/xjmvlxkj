package com.example.anno3d

import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Real-Time 60 FPS GPU-Animated Volumetric Volcanic Eruption Plume, Magma-Underlit Ash Column,
 * Sulfur Fumarole Steam, Coastal Hydrothermal Vapor, Pulsing Crater Sky-Glow & Ballistic
 * Strombolian Lava Bombs / Tephra Embers for all active volcanic islands.
 *
 * Zero per-frame heap allocations; frustum-culled per volcano so 0 draw calls run off-screen.
 */
class VolcanoEffectRenderer {

    private data class VolcanoGpuRange(
        val anchor: VolcanoFxAnchor,
        val plumeStart: Int,
        val plumeCount: Int,
        val tephraStart: Int,
        val tephraCount: Int
    )

    private var plumeProgram = 0
    private var uPlumeVp = -1
    private var uPlumeTime = -1
    private var uPlumeRight = -1
    private var uPlumeUp = -1
    private var uPlumeWind = -1
    private var uPlumeWeather = -1
    private var aPlumeOrigin = -1
    private var aPlumeCorner = -1
    private var aPlumeSeed = -1
    private var aPlumeMeta = -1

    private var tephraProgram = 0
    private var uTephraVp = -1
    private var uTephraTime = -1
    private var uTephraRight = -1
    private var uTephraUp = -1
    private var uTephraWind = -1
    private var aTephraOrigin = -1
    private var aTephraCorner = -1
    private var aTephraSeed = -1
    private var aTephraMeta = -1

    private var plumeVbo = 0
    private var tephraVbo = 0
    private val glBufScratch = IntArray(1)
    private var ranges: List<VolcanoGpuRange> = emptyList()
    private var builtMapMode: WorldMapMode? = null
    private var builtAnchorCount = -1

    fun onSurfaceCreated() {
        plumeProgram = 0
        tephraProgram = 0
        plumeVbo = 0
        tephraVbo = 0
        ranges = emptyList()
        builtMapMode = null
        builtAnchorCount = -1
    }

    private fun ensureReady() {
        if (plumeProgram == 0) {
            plumeProgram = compileAndLink(PLUME_VS, PLUME_FS)
            uPlumeVp = GLES20.glGetUniformLocation(plumeProgram, "uVP")
            uPlumeTime = GLES20.glGetUniformLocation(plumeProgram, "uTime")
            uPlumeRight = GLES20.glGetUniformLocation(plumeProgram, "uCamRight")
            uPlumeUp = GLES20.glGetUniformLocation(plumeProgram, "uCamUp")
            uPlumeWind = GLES20.glGetUniformLocation(plumeProgram, "uWind")
            uPlumeWeather = GLES20.glGetUniformLocation(plumeProgram, "uWeather")
            aPlumeOrigin = GLES20.glGetAttribLocation(plumeProgram, "aOrigin")
            aPlumeCorner = GLES20.glGetAttribLocation(plumeProgram, "aCorner")
            aPlumeSeed = GLES20.glGetAttribLocation(plumeProgram, "aSeed")
            aPlumeMeta = GLES20.glGetAttribLocation(plumeProgram, "aMeta")
        }
        if (tephraProgram == 0) {
            tephraProgram = compileAndLink(TEPHRA_VS, TEPHRA_FS)
            uTephraVp = GLES20.glGetUniformLocation(tephraProgram, "uVP")
            uTephraTime = GLES20.glGetUniformLocation(tephraProgram, "uTime")
            uTephraRight = GLES20.glGetUniformLocation(tephraProgram, "uCamRight")
            uTephraUp = GLES20.glGetUniformLocation(tephraProgram, "uCamUp")
            uTephraWind = GLES20.glGetUniformLocation(tephraProgram, "uWind")
            aTephraOrigin = GLES20.glGetAttribLocation(tephraProgram, "aOrigin")
            aTephraCorner = GLES20.glGetAttribLocation(tephraProgram, "aCorner")
            aTephraSeed = GLES20.glGetAttribLocation(tephraProgram, "aSeed")
            aTephraMeta = GLES20.glGetAttribLocation(tephraProgram, "aMeta")
        }
        val mode = WorldGeography.currentMapMode
        val anchors = WorldVolcanoBuilder.getActiveVolcanoFxAnchors()
        if (builtMapMode != mode || builtAnchorCount != anchors.size || (anchors.isNotEmpty() && (plumeVbo == 0 || tephraVbo == 0))) {
            rebuildGeometry(mode, anchors)
        }
    }

    private fun rebuildGeometry(mode: WorldMapMode, anchors: List<VolcanoFxAnchor>) {
        if (plumeVbo != 0) {
            glBufScratch[0] = plumeVbo
            GLES20.glDeleteBuffers(1, glBufScratch, 0)
            plumeVbo = 0
        }
        if (tephraVbo != 0) {
            glBufScratch[0] = tephraVbo
            GLES20.glDeleteBuffers(1, glBufScratch, 0)
            tephraVbo = 0
        }
        builtMapMode = mode
        builtAnchorCount = anchors.size
        if (anchors.isEmpty()) {
            ranges = emptyList()
            return
        }

        // Stride = 12 floats/vert: origin(3), corner(2), seed(4: phase, riseH, speed, spread), meta(3: size0, size1, kind)
        val plumeBuf = FloatBuf(24576)
        val tephraBuf = FloatBuf(24576)
        val newRanges = ArrayList<VolcanoGpuRange>(anchors.size)

        fun pushQuad(
            buf: FloatBuf,
            ox: Float, oy: Float, oz: Float,
            phase: Float, riseH: Float, speed: Float, spread: Float,
            s0: Float, s1: Float, kind: Float
        ) {
            buf.push12(ox, oy, oz, -1f, -1f, phase, riseH, speed, spread, s0, s1, kind)
            buf.push12(ox, oy, oz,  1f, -1f, phase, riseH, speed, spread, s0, s1, kind)
            buf.push12(ox, oy, oz,  1f,  1f, phase, riseH, speed, spread, s0, s1, kind)
            buf.push12(ox, oy, oz, -1f, -1f, phase, riseH, speed, spread, s0, s1, kind)
            buf.push12(ox, oy, oz,  1f,  1f, phase, riseH, speed, spread, s0, s1, kind)
            buf.push12(ox, oy, oz, -1f,  1f, phase, riseH, speed, spread, s0, s1, kind)
        }

        for ((vIdx, a) in anchors.withIndex()) {
            val pStart = plumeBuf.vertCount()
            val tStart = tephraBuf.vertCount()
            val isPrimary = (a.id == "ignis")

            // 1. Towering Magma-Underlit Pyroclastic Ash & Gas Eruption Column (54 billowing puffs for Ignis, 38 for others)
            val ashCount = if (isPrimary) 54 else 38
            for (i in 0 until ashCount) {
                val frac = i.toFloat() / ashCount
                val ang = frac * (PI * 2.0 * 7.0).toFloat() + vIdx * 1.7f
                val radOff = a.calderaRadius * (0.12f + 0.38f * ((i * 29) % 100) / 100f)
                val ox = a.cx + cos(ang) * radOff
                val oz = a.cz + sin(ang) * radOff
                val oy = a.cy + 14f + ((i * 17) % 20)
                val riseH = a.plumeHeight * (0.80f + 0.36f * (((i * 37) % 100) / 100f))
                val speed = 0.040f + 0.024f * (((i * 53) % 100) / 100f)
                val spread = a.calderaRadius * (0.72f + 0.72f * (((i * 41) % 100) / 100f))
                val s0 = a.calderaRadius * (0.46f + 0.20f * (((i * 19) % 100) / 100f))
                val s1 = a.calderaRadius * (2.45f + 0.95f * (((i * 61) % 100) / 100f))
                pushQuad(plumeBuf, ox, oy, oz, frac, riseH, speed, spread, s0, s1, 0f)
            }

            // 2. Sulfur Fumarole Gas Plumes rising from each rim & flank hornito chimney
            for ((fi, f) in a.fumaroles.withIndex()) {
                for (k in 0 until 5) {
                    val phase = (k / 5f + fi * 0.19f) % 1f
                    pushQuad(
                        plumeBuf,
                        f[0], f[1], f[2],
                        phase = phase,
                        riseH = 105f * f[3],
                        speed = 0.095f + (k % 3) * 0.015f,
                        spread = 24f * f[3],
                        s0 = 10f * f[3],
                        s1 = 48f * f[3],
                        kind = 1f
                    )
                }
            }

            // 3. White Hydrothermal Steam Clouds where glowing lava rivers hiss into the ocean surf!
            for ((si, s) in a.coastalSteams.withIndex()) {
                for (k in 0 until 7) {
                    val phase = (k / 7f + si * 0.23f) % 1f
                    pushQuad(
                        plumeBuf,
                        s[0], s[1], s[2],
                        phase = phase,
                        riseH = 165f * s[3],
                        speed = 0.085f + (k % 3) * 0.014f,
                        spread = 42f * s[3],
                        s0 = 18f * s[3],
                        s1 = 76f * s[3],
                        kind = 2f
                    )
                }
            }

            // 4. Giant Pulsing Caldera Magma Sky-Glow Halo (additive atmospheric crater glow)
            for (g in 0 until 3) {
                val rG = a.calderaRadius * (1.42f + g * 0.48f)
                pushQuad(
                    tephraBuf,
                    a.cx, a.cy + 30f + g * 26f, a.cz,
                    phase = g * 0.33f,
                    riseH = 0f,
                    speed = 0.65f + g * 0.25f,
                    spread = 0f,
                    s0 = rG,
                    s1 = if (g == 0) 0.56f else 0.30f,
                    kind = 1f
                )
            }

            // 5. Blazing Continuous Strombolian Central Lava Fountain Jets shooting straight out of the spatter cone!
            val fountainCount = if (isPrimary) 56 else 38
            for (i in 0 until fountainCount) {
                val phase = (i.toFloat() / fountainCount + vIdx * 0.29f) % 1f
                val rSeed = ((i * 59 + vIdx * 31) % 100) / 100f
                val ang = phase * (PI * 2.0 * 13.0).toFloat()
                val baseR = a.calderaRadius * 0.08f * rSeed
                val ox = a.cx + cos(ang) * baseR
                val oz = a.cz + sin(ang) * baseR
                val oy = a.cy + 22f
                val jetH = (75f + 125f * rSeed) * (if (isPrimary) 1.20f else 0.95f)
                val jetSpread = -(a.calderaRadius * (0.16f + 0.34f * (((i * 37) % 100) / 100f)))
                val speed = 0.42f + 0.24f * (((i * 23) % 100) / 100f)
                val sz = 3.8f + 3.6f * rSeed
                pushQuad(tephraBuf, ox, oy, oz, phase, jetH, speed, jetSpread, sz, sz * 2.4f, 2f)
            }

            // 6. Soaring Ballistic Strombolian Lava Bombs & Swirling Convective Tephra Embers!
            val emberCount = if (isPrimary) 168 else 112
            for (i in 0 until emberCount) {
                val phase = (i.toFloat() / emberCount + vIdx * 0.13f) % 1f
                val isBallisticBomb = (i % 2 == 0)
                val rSeed = ((i * 73 + vIdx * 19) % 100) / 100f
                val ang = phase * (PI * 2.0 * 11.0).toFloat()
                val baseR = a.calderaRadius * (if (isBallisticBomb) 0.20f * rSeed else 0.15f + 0.58f * rSeed)
                val ox = a.cx + cos(ang) * baseR
                val oz = a.cz + sin(ang) * baseR
                val oy = a.cy + 16f + (if (isBallisticBomb) 14f else 4f)
                if (isBallisticBomb) {
                    val riseH = (110f + 155f * rSeed) * (if (isPrimary) 1.18f else 0.92f)
                    val radialSpread = -(a.calderaRadius * (0.72f + 1.05f * (((i * 43) % 100) / 100f)))
                    val speed = 0.24f + 0.16f * (((i * 29) % 100) / 100f)
                    val sz = 2.8f + 2.6f * rSeed
                    pushQuad(tephraBuf, ox, oy, oz, phase, riseH, speed, radialSpread, sz, sz * 1.45f, 0f)
                } else {
                    val riseH = a.plumeHeight * (0.55f + 0.44f * rSeed)
                    val swirlSpread = a.calderaRadius * (0.45f + 0.88f * rSeed)
                    val speed = 0.11f + 0.10f * (((i * 31) % 100) / 100f)
                    val sz = 1.9f + 2.1f * rSeed
                    pushQuad(tephraBuf, ox, oy, oz, phase, riseH, speed, swirlSpread, sz, sz * 1.30f, 0f)
                }
            }

            // 7. Secondary Parasitic Cinder Cone Glow & Erupting Lava Sparks!
            for ((svi, sv) in a.secondaryVents.withIndex()) {
                pushQuad(
                    tephraBuf,
                    sv[0], sv[1] + 10f, sv[2],
                    phase = svi * 0.41f,
                    riseH = 0f, speed = 0.85f, spread = 0f,
                    s0 = sv[3] * 1.85f, s1 = 0.42f, kind = 1f
                )
                for (k in 0 until 20) {
                    val phase = (k / 20f + svi * 0.37f) % 1f
                    val rSeed = ((k * 47 + svi * 17) % 100) / 100f
                    pushQuad(
                        tephraBuf,
                        sv[0], sv[1] + 4f, sv[2],
                        phase = phase,
                        riseH = 42f + 56f * rSeed,
                        speed = 0.34f + 0.22f * rSeed,
                        spread = -(sv[3] * (0.75f + 1.15f * rSeed)),
                        s0 = 2.0f + 1.6f * rSeed,
                        s1 = 3.2f + 2.2f * rSeed,
                        kind = 2f
                    )
                }
            }

            newRanges.add(
                VolcanoGpuRange(
                    anchor = a,
                    plumeStart = pStart,
                    plumeCount = plumeBuf.vertCount() - pStart,
                    tephraStart = tStart,
                    tephraCount = tephraBuf.vertCount() - tStart
                )
            )
        }

        plumeVbo = uploadVbo(plumeBuf.toArray())
        tephraVbo = uploadVbo(tephraBuf.toArray())
        ranges = newRanges
    }

    fun draw(
        vpMat: FloatArray,
        camX: Float, camY: Float, camZ: Float,
        targetX: Float, targetY: Float, targetZ: Float,
        elapsed: Float,
        weather: WeatherState,
        worldExpansion: WorldExpansionRenderer,
        clipMinX: Float = -1e9f,
        clipMaxX: Float = 1e9f
    ) {
        if (WorldGeography.activeVolcanoPatches.isEmpty()) return
        if (camY > 44000f) return
        ensureReady()
        if (ranges.isEmpty() || plumeVbo == 0 || tephraVbo == 0) return

        // Compute per-volcano frustum visibility bitmask ONCE per frame (avoids 3x redundant frustum tests)
        var visMask = 0
        for (i in ranges.indices) {
            val a = ranges[i].anchor
            if (a.cx < clipMinX || a.cx > clipMaxX) continue
            if (worldExpansion.isSphereVisible(a.cx, a.cy + a.plumeHeight * 0.45f, a.cz, a.plumeHeight * 1.25f)) {
                visMask = visMask or (1 shl i)
            }
        }
        if (visMask == 0) return

        // Compute camera right & up basis vectors for crisp billboard alignment
        var fx = targetX - camX; var fy = targetY - camY; var fz = targetZ - camZ
        val fl = max(1e-5f, sqrt(fx * fx + fy * fy + fz * fz))
        fx /= fl; fy /= fl; fz /= fl
        var rx = -fz; var rz = fx
        val rl = max(1e-5f, sqrt(rx * rx + rz * rz))
        rx /= rl; rz /= rl
        val ux = -rz * fy
        val uy = rz * fx - rx * fz
        val uz = rx * fy

        val windMul = weather.windMult.coerceIn(0.6f, 2.8f)
        val wx = weather.windDirX * windMul
        val wz = weather.windDirZ * windMul

        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthMask(false)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_ALPHA)

        val stride = 12 * 4

        // PASS 1: Towering Magma-Underlit Volcanic Ash Columns, Sulfur Fumaroles & Coastal Steam
        GLES20.glUseProgram(plumeProgram)
        GLES20.glUniformMatrix4fv(uPlumeVp, 1, false, vpMat, 0)
        GLES20.glUniform1f(uPlumeTime, elapsed)
        GLES20.glUniform3f(uPlumeRight, rx, 0f, rz)
        GLES20.glUniform3f(uPlumeUp, ux, uy, uz)
        GLES20.glUniform2f(uPlumeWind, wx, wz)
        GLES20.glUniform2f(uPlumeWeather, weather.overcast, weather.rainIntensity)

        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, plumeVbo)
        GLES20.glEnableVertexAttribArray(aPlumeOrigin)
        GLES20.glVertexAttribPointer(aPlumeOrigin, 3, GLES20.GL_FLOAT, false, stride, 0)
        GLES20.glEnableVertexAttribArray(aPlumeCorner)
        GLES20.glVertexAttribPointer(aPlumeCorner, 2, GLES20.GL_FLOAT, false, stride, 3 * 4)
        GLES20.glEnableVertexAttribArray(aPlumeSeed)
        GLES20.glVertexAttribPointer(aPlumeSeed, 4, GLES20.GL_FLOAT, false, stride, 5 * 4)
        GLES20.glEnableVertexAttribArray(aPlumeMeta)
        GLES20.glVertexAttribPointer(aPlumeMeta, 3, GLES20.GL_FLOAT, false, stride, 9 * 4)

        for (i in ranges.indices) {
            if ((visMask and (1 shl i)) == 0) continue
            val r = ranges[i]
            if (r.plumeCount > 0) {
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, r.plumeStart, r.plumeCount)
            }
        }
        GLES20.glDisableVertexAttribArray(aPlumeOrigin)
        GLES20.glDisableVertexAttribArray(aPlumeCorner)
        GLES20.glDisableVertexAttribArray(aPlumeSeed)
        GLES20.glDisableVertexAttribArray(aPlumeMeta)

        // PASS 2: Pulsing Caldera Magma Sky-Glow & Ballistic Strombolian Lava Bombs / Tephra Embers
        GLES20.glUseProgram(tephraProgram)
        GLES20.glUniformMatrix4fv(uTephraVp, 1, false, vpMat, 0)
        GLES20.glUniform1f(uTephraTime, elapsed)
        GLES20.glUniform3f(uTephraRight, rx, 0f, rz)
        GLES20.glUniform3f(uTephraUp, ux, uy, uz)
        GLES20.glUniform2f(uTephraWind, wx, wz)

        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, tephraVbo)
        GLES20.glEnableVertexAttribArray(aTephraOrigin)
        GLES20.glVertexAttribPointer(aTephraOrigin, 3, GLES20.GL_FLOAT, false, stride, 0)
        GLES20.glEnableVertexAttribArray(aTephraCorner)
        GLES20.glVertexAttribPointer(aTephraCorner, 2, GLES20.GL_FLOAT, false, stride, 3 * 4)
        GLES20.glEnableVertexAttribArray(aTephraSeed)
        GLES20.glVertexAttribPointer(aTephraSeed, 4, GLES20.GL_FLOAT, false, stride, 5 * 4)
        GLES20.glEnableVertexAttribArray(aTephraMeta)
        GLES20.glVertexAttribPointer(aTephraMeta, 3, GLES20.GL_FLOAT, false, stride, 9 * 4)

        for (i in ranges.indices) {
            if ((visMask and (1 shl i)) == 0) continue
            val r = ranges[i]
            if (r.tephraCount > 0) {
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, r.tephraStart, r.tephraCount)
            }
        }
        GLES20.glDisableVertexAttribArray(aTephraOrigin)
        GLES20.glDisableVertexAttribArray(aTephraCorner)
        GLES20.glDisableVertexAttribArray(aTephraSeed)
        GLES20.glDisableVertexAttribArray(aTephraMeta)

        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        GLES20.glDepthMask(true)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
    }

    private fun uploadVbo(data: FloatArray): Int {
        GLES20.glGenBuffers(1, glBufScratch, 0)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, glBufScratch[0])
        val bb = ByteBuffer.allocateDirect(data.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        bb.put(data).position(0)
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, data.size * 4, bb, GLES20.GL_STATIC_DRAW)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        return glBufScratch[0]
    }

    private fun compileAndLink(vsSrc: String, fsSrc: String): Int {
        val vs = GLES20.glCreateShader(GLES20.GL_VERTEX_SHADER)
        GLES20.glShaderSource(vs, vsSrc)
        GLES20.glCompileShader(vs)
        val fs = GLES20.glCreateShader(GLES20.GL_FRAGMENT_SHADER)
        GLES20.glShaderSource(fs, fsSrc)
        GLES20.glCompileShader(fs)
        val prog = GLES20.glCreateProgram()
        GLES20.glAttachShader(prog, vs)
        GLES20.glAttachShader(prog, fs)
        GLES20.glLinkProgram(prog)
        GLES20.glDeleteShader(vs)
        GLES20.glDeleteShader(fs)
        return prog
    }

    private class FloatBuf(cap: Int) {
        private var arr = FloatArray(cap)
        private var size = 0
        fun push12(
            a: Float, b: Float, c: Float,
            d: Float, e: Float,
            f: Float, g: Float, h: Float, i: Float,
            j: Float, k: Float, l: Float
        ) {
            if (size + 12 > arr.size) arr = arr.copyOf(arr.size * 2)
            arr[size] = a; arr[size + 1] = b; arr[size + 2] = c
            arr[size + 3] = d; arr[size + 4] = e
            arr[size + 5] = f; arr[size + 6] = g; arr[size + 7] = h; arr[size + 8] = i
            arr[size + 9] = j; arr[size + 10] = k; arr[size + 11] = l
            size += 12
        }
        fun vertCount(): Int = size / 12
        fun toArray(): FloatArray = arr.copyOf(size)
    }

    companion object {
        private const val PLUME_VS = """
            attribute vec3 aOrigin;
            attribute vec2 aCorner;
            attribute vec4 aSeed;
            attribute vec3 aMeta;
            uniform mat4 uVP;
            uniform float uTime;
            uniform vec3 uCamRight;
            uniform vec3 uCamUp;
            uniform vec2 uWind;
            varying vec2 vCorner;
            varying float vAge;
            varying float vSeed;
            varying float vKind;

            void main() {
                float phase = aSeed.x;
                float riseH = aSeed.y;
                float speed = aSeed.z;
                float spread = aSeed.w;
                float age = fract(uTime * speed + phase);

                vCorner = aCorner;
                vAge = age;
                vSeed = phase;
                vKind = aMeta.z;

                float swirl = phase * 6.283185 + age * 3.4;
                float drift = pow(age, 1.45) * riseH * 0.58;
                vec3 pos = aOrigin;
                pos.x += cos(swirl) * spread * age + uWind.x * drift;
                pos.z += sin(swirl) * spread * age + uWind.y * drift;
                // Buoyant mushroom-like acceleration then gentle flattening near the anvil cap
                pos.y += riseH * pow(age, 0.78);

                // Slowly rotate each billboard puff so billows roll organically
                float rot = (phase - 0.5) * 6.283185 + age * ((phase > 0.5) ? 0.65 : -0.65);
                float cr = cos(rot);
                float sr = sin(rot);
                vec2 rc = vec2(aCorner.x * cr - aCorner.y * sr, aCorner.x * sr + aCorner.y * cr);

                float radius = mix(aMeta.x, aMeta.y, pow(age, 0.85));
                vec3 wp = pos + uCamRight * (rc.x * radius) + uCamUp * (rc.y * radius * 0.90);
                gl_Position = uVP * vec4(wp, 1.0);
            }
        """

        private const val PLUME_FS = """
            precision mediump float;
            uniform float uTime;
            uniform vec2 uWeather;
            varying vec2 vCorner;
            varying float vAge;
            varying float vSeed;
            varying float vKind;

            float hash21(vec2 p) {
                p = fract(p * vec2(127.1, 311.7));
                p += dot(p, p + 34.5);
                return fract(p.x * p.y);
            }

            float vnoise(vec2 p) {
                vec2 i = floor(p);
                vec2 f = fract(p);
                f = f * f * (3.0 - 2.0 * f);
                return mix(
                    mix(hash21(i), hash21(i + vec2(1.0, 0.0)), f.x),
                    mix(hash21(i + vec2(0.0, 1.0)), hash21(i + vec2(1.0, 1.0)), f.x),
                    f.y
                );
            }

            void main() {
                float r2 = dot(vCorner, vCorner);
                if (r2 >= 1.0) discard;

                // 3-Octave Cauliflower Pyroclastic Turbulence on main ash column; crisp 2-octave on sulfur/steam wisps (-33% noise cost)
                vec2 np = vCorner * 2.5 + vec2(vSeed * 19.3, vAge * 2.4 - uTime * 0.12);
                float n1 = vnoise(np);
                float n2 = vnoise(np * 2.25 + vec2(4.3, -2.7));
                float billow;
                if (vKind < 0.5) {
                    float n3 = vnoise(np * 4.60 + vec2(-3.1, 6.4));
                    billow = n1 * 0.56 + n2 * 0.30 + n3 * 0.14;
                } else {
                    billow = n1 * 0.65 + n2 * 0.35;
                }

                float radial = sqrt(r2);
                float softEdge = 1.0 - smoothstep(0.28, 0.98, radial + (0.48 - billow) * 0.46);
                float life = smoothstep(0.0, 0.11, vAge) * (1.0 - smoothstep(0.56, 1.0, vAge));
                float alpha = softEdge * life;
                if (alpha < 0.015) discard;

                // Directional afternoon sunlight from upper-left (-0.58, 0.64) across each cauliflower smoke fold
                float sunRim = clamp(-vCorner.x * 0.48 + vCorner.y * 0.54 + (billow - 0.48) * 0.68, 0.0, 1.0);
                float overcast = uWeather.x;

                vec3 col;
                float dens;
                if (vKind < 0.5) {
                    // Main Volcanic Ash Column: deep obsidian-charcoal pyroclastic folds with sunlit ochre-silver rim
                    vec3 darkAsh = vec3(0.11, 0.10, 0.11);
                    vec3 litAsh  = mix(vec3(0.54, 0.49, 0.44), vec3(0.34, 0.36, 0.40), overcast * 0.75);
                    col = mix(darkAsh, litAsh, smoothstep(0.16, 0.86, sunRim) * (0.50 + 0.50 * vAge));

                    // Fiery crimson-orange magma underlighting on the lower ash belly directly over the boiling lava lake!
                    float magmaBell = (1.0 - smoothstep(0.03, 0.46, vAge)) * smoothstep(0.45, -0.78, vCorner.y);
                    float pulse = 0.80 + 0.20 * sin(uTime * 2.8 + vSeed * 15.0);
                    col += vec3(1.85, 0.42, 0.045) * (magmaBell * pulse * (0.52 + 0.48 * billow));

                    // Authentic Dirty-Thunderstorm Volcanic Plume Lightning flickers deep inside mid-column ash clouds!
                    float boltPhase = fract(uTime * 0.19 + vSeed * 7.31);
                    float boltGate = smoothstep(0.955, 0.975, boltPhase) * (1.0 - smoothstep(0.978, 0.996, boltPhase));
                    float boltBand = smoothstep(0.16, 0.34, vAge) * (1.0 - smoothstep(0.48, 0.72, vAge));
                    float boltCore = exp(-r2 * 4.5) * smoothstep(0.42, 0.82, billow);
                    col += vec3(0.72, 0.82, 1.45) * (boltGate * boltBand * boltCore * 2.8);
                    dens = alpha * 0.66;
                } else if (vKind < 1.5) {
                    // Sulfur Fumarole Gas Wisps: pale sulfurous yellow-ivory vapor
                    vec3 baseS = vec3(0.78, 0.76, 0.50);
                    vec3 litS  = vec3(0.96, 0.93, 0.72);
                    col = mix(baseS, litS, sunRim);
                    dens = alpha * 0.38;
                } else {
                    // Coastal Hydrothermal Lava-Meets-Sea Steam: bright sunlit white ocean vapor
                    vec3 baseW = vec3(0.74, 0.78, 0.82);
                    vec3 litW  = vec3(0.98, 0.97, 0.95);
                    col = mix(baseW, litW, sunRim);
                    dens = alpha * 0.48;
                }

                // Premultiplied alpha output
                gl_FragColor = vec4(col * dens, dens);
            }
        """

        private const val TEPHRA_VS = """
            attribute vec3 aOrigin;
            attribute vec2 aCorner;
            attribute vec4 aSeed;
            attribute vec3 aMeta;
            uniform mat4 uVP;
            uniform float uTime;
            uniform vec3 uCamRight;
            uniform vec3 uCamUp;
            uniform vec2 uWind;
            varying vec2 vCorner;
            varying float vAge;
            varying float vKind;
            varying float vTwinkle;

            void main() {
                vCorner = aCorner;
                float phase = aSeed.x;
                float riseH = aSeed.y;
                float speed = aSeed.z;
                float spread = aSeed.w;
                float kind = aMeta.z;
                vKind = kind;

                if (kind > 0.5 && kind < 1.5) {
                    // Pulsing caldera sky-glow halo anchored over the boiling magma lake
                    vAge = aMeta.y; // intensity
                    vTwinkle = 0.82 + 0.18 * sin(uTime * (2.2 + speed) + phase * 12.0);
                    float r = aMeta.x * (0.94 + 0.08 * sin(uTime * 1.7 + phase * 9.0));
                    vec3 wp = aOrigin + uCamRight * (aCorner.x * r) + uCamUp * (aCorner.y * r * 0.68);
                    gl_Position = uVP * vec4(wp, 1.0);
                    return;
                }

                float age = fract(uTime * speed + phase);
                vAge = age;
                vTwinkle = 0.74 + 0.26 * sin(uTime * 16.0 + phase * 41.0);

                vec3 pos = aOrigin;
                float ang = phase * 6.283185;
                if (spread < 0.0) {
                    // Strombolian ballistic lava bomb or central lava fountain jet parabola!
                    float sp = -spread;
                    pos.x += cos(ang) * sp * age;
                    pos.z += sin(ang) * sp * age;
                    pos.y += riseH * (age * 2.15 - age * age * 2.15);
                } else {
                    // Buoyant glowing ash spark spiraling up through the eruption column
                    float swirl = ang + age * 6.2;
                    float sr = spread * (0.25 + 0.85 * age);
                    pos.x += cos(swirl) * sr + uWind.x * age * riseH * 0.42;
                    pos.z += sin(swirl) * sr + uWind.y * age * riseH * 0.42;
                    pos.y += riseH * pow(age, 0.82);
                }

                float szX = mix(aMeta.x, aMeta.x * 0.40, age);
                float szY = mix(aMeta.y, aMeta.y * 0.46, age);
                vec3 wp = pos + uCamRight * (aCorner.x * szX) + uCamUp * (aCorner.y * szY);
                gl_Position = uVP * vec4(wp, 1.0);
            }
        """

        private const val TEPHRA_FS = """
            precision mediump float;
            varying vec2 vCorner;
            varying float vAge;
            varying float vKind;
            varying float vTwinkle;

            void main() {
                float r2 = dot(vCorner, vCorner);
                if (r2 >= 1.0) discard;

                if (vKind > 0.5 && vKind < 1.5) {
                    // Pure additive crimson-orange caldera atmospheric glow halo (alpha=0)
                    float fall = exp(-r2 * 3.4) * (1.0 - smoothstep(0.55, 1.0, r2));
                    vec3 gCol = mix(vec3(0.95, 0.20, 0.02), vec3(1.0, 0.68, 0.18), exp(-r2 * 4.2));
                    gl_FragColor = vec4(gCol * (fall * vAge * vTwinkle), 0.0);
                    return;
                }

                float core = exp(-r2 * (vKind > 1.5 ? 4.2 : 5.2)) * (1.0 - smoothstep(0.60, 1.0, r2));
                float life = smoothstep(0.0, 0.06, vAge) * (1.0 - smoothstep(0.64, 1.0, vAge));
                float alpha = core * life * vTwinkle;
                if (alpha < 0.02) discard;

                vec3 hotCol  = vec3(1.00, 0.97, 0.78);
                vec3 midCol  = vec3(1.00, 0.48, 0.04);
                vec3 coolCol = vec3(0.94, 0.12, 0.01);
                vec3 col = mix(hotCol, midCol, smoothstep(0.08, 0.46, vAge));
                col = mix(col, coolCol, smoothstep(0.46, 0.95, vAge));
                float boost = (vKind > 1.5) ? 1.85 : 1.48;
                gl_FragColor = vec4(col * (alpha * boost), alpha * 0.16);
            }
        """
    }
}
