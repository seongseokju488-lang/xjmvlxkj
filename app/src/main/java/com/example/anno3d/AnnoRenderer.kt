package com.example.anno3d

import android.graphics.Bitmap
import android.opengl.GLES20
import android.opengl.GLUtils
import android.opengl.Matrix
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Photorealistic OpenGL ES 2.0 renderer for the 100x multi-continent medieval world:
 * - Atmospheric Rayleigh/Mie Sky Dome + afternoon sun glow
 * - Dynamic follow-camera 1024x1024 3x3 PCF soft directional shadows across all 5 continents
 * - 64 zero-crack indexed terrain chunks with seamless 3-octave PBR splatting & distance culling
 * - Depth-refracted Ocean chunks with turquoise reefs, breaking coastal surf & sun path shimmer
 * - Per-continent medieval cities/castles/abbeys/citadels, spinning windmill/waterwheel,
 *   sailing cogs across ocean straits, cascading waterfalls, volcanic ash & drifting 3D clouds!
 */
class AnnoRenderer {

    private val sunDir: FloatArray = run {
        val sx = 0.72f; val sy = 0.56f; val sz = -0.40f
        val len = sqrt(sx * sx + sy * sy + sz * sz)
        floatArrayOf(sx / len, sy / len, sz / len)
    }

    // Start at a majestic multi-continent aerial vista showcasing the 100x world!
    @Volatile var targetFocusX = 0.0f
    @Volatile var targetFocusZ = 14.0f
    @Volatile var targetDistance = 420.0f
    @Volatile var targetPitch = 0.80f
    @Volatile var targetYaw = 0.0f

    private var curFocusX = 0.0f
    private var curFocusZ = 14.0f
    private var curDistance = 420.0f
    private var curPitch = 0.80f
    private var curYaw = 0.0f

    private var viewportW = 1
    private var viewportH = 1
    private var startNs = System.nanoTime()
    private var lastNs = System.nanoTime()

    // GL Programs
    private var skyProg = 0
    private var shadowProg = 0
    private var terrainProg = 0
    private var litProg = 0
    private var waterProg = 0
    private var softProg = 0

    // Textures & Dynamic Shadow FBO
    private var atlasTexId = 0
    private var normalTexId = 0
    private var detailTexId = 0
    private var shadowFbo = 0
    private var shadowDepthRb = 0
    private var shadowColorTexId = 0
    private val shadowSize = 1024

    // Dynamic shadow tracking
    private var shadowReady = false
    private var lastShadowX = Float.NaN
    private var lastShadowZ = Float.NaN
    private var lastShadowSpan = 0f

    // Background-built 100x world assets
    private val bgExec = Executors.newSingleThreadExecutor()
    @Volatile private var loadStarted = false
    @Volatile private var pendingDiffuse: Bitmap? = null
    @Volatile private var pendingNormal: Bitmap? = null
    @Volatile private var pendingDetail: Bitmap? = null
    @Volatile private var skyDomeMesh: MeshData? = null
    @Volatile private var terrainChunks: List<IndexedChunkMesh> = emptyList()
    @Volatile private var oceanChunks: List<IndexedChunkMesh> = emptyList()
    @Volatile private var waterfallsMesh: MeshData? = null
    @Volatile private var builtWorld: BuiltAnnoWorld? = null
    @Volatile private var windmillSailsMesh: MeshData? = null
    @Volatile private var waterwheelMesh: MeshData? = null
    @Volatile private var sailingShipMesh: MeshData? = null
    @Volatile private var citizenUnitMesh: MeshData? = null
    @Volatile private var smokeQuadMesh: MeshData? = null
    @Volatile private var assetsReady = false

    // Matrices
    private val projM = FloatArray(16)
    private val viewM = FloatArray(16)
    private val vpM = FloatArray(16)
    private val modelM = FloatArray(16)
    private val mvpM = FloatArray(16)
    private val lightViewM = FloatArray(16)
    private val lightProjM = FloatArray(16)
    private val lightVpM = FloatArray(16)
    private val lightMvpM = FloatArray(16)
    private val camPos = FloatArray(3)

    // Pre-seeded drifting 3D cloud clusters across the 100x sky
    private val cloudClusters: Array<FloatArray> = Array(26) { i ->
        val a = ((i * 73 + 19) % 360) * (PI.toFloat() / 180f)
        val r = 65f + ((i * 137) % 520)
        floatArrayOf(
            cos(a) * r,
            72f + (i % 5) * 4.5f,
            sin(a) * r * 0.80f,
            28f + (i % 4) * 11f,
            0.8f + (i % 3) * 0.35f
        )
    }

    fun flyToPreset(preset: WorldContinentPreset) {
        targetFocusX = preset.focusX
        targetFocusZ = preset.focusZ
        targetDistance = preset.distance
        targetPitch = preset.pitch
        targetYaw = preset.yaw
    }

    fun resetCameraToReferenceView() {
        flyToPreset(AnnoTerrain.CONTINENT_PRESETS[1]) // Heartland Capital close-up
    }

    fun flyToWorldOverview() {
        flyToPreset(AnnoTerrain.CONTINENT_PRESETS[0]) // Full 5-Continent World Overview
    }

    fun panByScreenDelta(dxPx: Float, dyPx: Float) {
        val scale = (curDistance / viewportH.coerceAtLeast(300).toFloat()) * 1.25f
        val c = cos(curYaw); val s = sin(curYaw)
        val wx = (-dxPx * c - dyPx * s) * scale
        val wz = (dxPx * s - dyPx * c) * scale
        targetFocusX = (targetFocusX + wx).coerceIn(-620f, 620f)
        targetFocusZ = (targetFocusZ + wz).coerceIn(-480f, 480f)
    }

    fun zoomByScale(scaleFactor: Float) {
        if (scaleFactor <= 0.01f) return
        targetDistance = (targetDistance / scaleFactor).coerceIn(18.0f, 620.0f)
    }

    fun rotateByDelta(deltaYawRad: Float, deltaPitchRad: Float = 0f) {
        targetYaw = (targetYaw + deltaYawRad).coerceIn(-3.14f, 3.14f)
        targetPitch = (targetPitch + deltaPitchRad).coerceIn(0.36f, 1.22f)
    }

    fun onSurfaceCreated() {
        GLES20.glClearColor(0.46f, 0.64f, 0.80f, 1f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthFunc(GLES20.GL_LEQUAL)
        GLES20.glDisable(GLES20.GL_CULL_FACE)

        atlasTexId = 0
        normalTexId = 0
        detailTexId = 0
        shadowFbo = 0
        shadowDepthRb = 0
        shadowColorTexId = 0
        shadowReady = false
        lastShadowX = Float.NaN

        skyProg = AnnoShaders.compileProgram(AnnoShaders.SKY_VERTEX, AnnoShaders.SKY_FRAGMENT)
        shadowProg = AnnoShaders.compileProgram(AnnoShaders.SHADOW_VERTEX, AnnoShaders.SHADOW_FRAGMENT)
        terrainProg = AnnoShaders.compileProgram(AnnoShaders.TERRAIN_VERTEX, AnnoShaders.TERRAIN_FRAGMENT)
        litProg = AnnoShaders.compileProgram(AnnoShaders.LIT_VERTEX, AnnoShaders.LIT_FRAGMENT)
        waterProg = AnnoShaders.compileProgram(AnnoShaders.WATER_VERTEX, AnnoShaders.WATER_FRAGMENT)
        softProg = AnnoShaders.compileProgram(AnnoShaders.SOFT_VERTEX, AnnoShaders.SOFT_FRAGMENT)

        setupShadowFbo()
        startBackgroundBuild()
    }

    fun onSurfaceChanged(width: Int, height: Int) {
        viewportW = width.coerceAtLeast(1)
        viewportH = height.coerceAtLeast(1)
        GLES20.glViewport(0, 0, viewportW, viewportH)
    }

    private fun startBackgroundBuild() {
        if (loadStarted && assetsReady) {
            bgExec.execute {
                val diff = AnnoTextures.createDiffuseAtlas()
                val norm = AnnoTextures.createNormalAtlas(diff)
                val det = AnnoTextures.createTerrainDetailMap()
                pendingDiffuse = diff
                pendingNormal = norm
                pendingDetail = det
            }
            return
        }
        if (loadStarted) return
        loadStarted = true
        bgExec.execute {
            val diff = AnnoTextures.createDiffuseAtlas()
            val norm = AnnoTextures.createNormalAtlas(diff)
            val det = AnnoTextures.createTerrainDetailMap()
            pendingDiffuse = diff
            pendingNormal = norm
            pendingDetail = det

            skyDomeMesh = buildSkyDomeMesh()
            terrainChunks = AnnoTerrain.buildTerrainChunks()
            oceanChunks = AnnoTerrain.buildOceanChunks()
            waterfallsMesh = AnnoTerrain.buildWaterfallsMesh()
            builtWorld = AnnoCityBuilder.buildWorld()
            windmillSailsMesh = AnnoCityBuilder.buildWindmillSailsMesh()
            waterwheelMesh = AnnoCityBuilder.buildWaterwheelMesh()
            sailingShipMesh = AnnoContinentBuilder.buildSailingShipMesh()
            citizenUnitMesh = buildCitizenUnitMesh()
            smokeQuadMesh = buildUnitDiscMesh()
            assetsReady = true
        }
    }

    private fun buildSkyDomeMesh(): MeshData {
        val mb = AnnoMeshBuilder(1024)
        val rings = 10
        val segs = 24
        val rad = 1400f
        for (r in 0 until rings) {
            // Span from slightly below horizon (-0.18 rad) up to zenith (+PI/2)
            val p0 = -0.18f + (r.toFloat() / rings) * (PI.toFloat() * 0.5f + 0.18f)
            val p1 = -0.18f + ((r + 1).toFloat() / rings) * (PI.toFloat() * 0.5f + 0.18f)
            val y0 = sin(p0) * rad; val hr0 = cos(p0) * rad
            val y1 = sin(p1) * rad; val hr1 = cos(p1) * rad
            for (s in 0 until segs) {
                val a0 = (s.toFloat() / segs) * (2f * PI.toFloat())
                val a1 = ((s + 1).toFloat() / segs) * (2f * PI.toFloat())
                val c0 = cos(a0); val s0 = sin(a0)
                val c1 = cos(a1); val s1 = sin(a1)
                mb.addVertex(c0 * hr0, y0, s0 * hr0, 0f, 1f, 0f, 1f, 1f, 1f, 0f, 0f)
                mb.addVertex(c1 * hr0, y0, s1 * hr0, 0f, 1f, 0f, 1f, 1f, 1f, 1f, 0f)
                mb.addVertex(c1 * hr1, y1, s1 * hr1, 0f, 1f, 0f, 1f, 1f, 1f, 1f, 1f)
                mb.addVertex(c0 * hr0, y0, s0 * hr0, 0f, 1f, 0f, 1f, 1f, 1f, 0f, 0f)
                mb.addVertex(c1 * hr1, y1, s1 * hr1, 0f, 1f, 0f, 1f, 1f, 1f, 1f, 1f)
                mb.addVertex(c0 * hr1, y1, s0 * hr1, 0f, 1f, 0f, 1f, 1f, 1f, 0f, 1f)
            }
        }
        return mb.build()
    }

    private fun buildCitizenUnitMesh(): MeshData {
        val mb = AnnoMeshBuilder(128)
        mb.addBox(0f, 0f, 0f, 0.16f, 0.24f, 0.14f, 0.26f, 0.24f, 0.22f, AnnoTextures.Tile.DARK_TIMBER)
        mb.addBox(0f, 0.24f, 0f, 0.20f, 0.28f, 0.16f, 0.88f, 0.84f, 0.78f, AnnoTextures.Tile.FARMER_WALL)
        mb.addDome(0f, 0.52f, 0f, 0.10f, 0.12f, 2, 5, 0.88f, 0.74f, 0.62f, AnnoTextures.Tile.FARMER_WALL)
        return mb.build()
    }

    private fun buildUnitDiscMesh(): MeshData {
        val mb = AnnoMeshBuilder(12)
        mb.addVertex(-0.5f, -0.5f, 0f, 0f, 0f, 1f, 0.94f, 0.95f, 0.96f, 0f, 1f)
        mb.addVertex(0.5f, -0.5f, 0f, 0f, 0f, 1f, 0.94f, 0.95f, 0.96f, 1f, 1f)
        mb.addVertex(0.5f, 0.5f, 0f, 0f, 0f, 1f, 0.94f, 0.95f, 0.96f, 1f, 0f)
        mb.addVertex(-0.5f, -0.5f, 0f, 0f, 0f, 1f, 0.94f, 0.95f, 0.96f, 0f, 1f)
        mb.addVertex(0.5f, 0.5f, 0f, 0f, 0f, 1f, 0.94f, 0.95f, 0.96f, 1f, 0f)
        mb.addVertex(-0.5f, 0.5f, 0f, 0f, 0f, 1f, 0.94f, 0.95f, 0.96f, 0f, 0f)
        return mb.build()
    }

    private fun setupShadowFbo() {
        val fbos = IntArray(1)
        val texs = IntArray(1)
        val rbs = IntArray(1)
        GLES20.glGenFramebuffers(1, fbos, 0)
        GLES20.glGenTextures(1, texs, 0)
        GLES20.glGenRenderbuffers(1, rbs, 0)
        shadowFbo = fbos[0]
        shadowColorTexId = texs[0]
        shadowDepthRb = rbs[0]

        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, shadowColorTexId)
        GLES20.glTexImage2D(
            GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, shadowSize, shadowSize, 0,
            GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null
        )
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_NEAREST)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_NEAREST)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)

        GLES20.glBindRenderbuffer(GLES20.GL_RENDERBUFFER, shadowDepthRb)
        GLES20.glRenderbufferStorage(GLES20.GL_RENDERBUFFER, GLES20.GL_DEPTH_COMPONENT16, shadowSize, shadowSize)

        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, shadowFbo)
        GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, shadowColorTexId, 0)
        GLES20.glFramebufferRenderbuffer(GLES20.GL_FRAMEBUFFER, GLES20.GL_DEPTH_ATTACHMENT, GLES20.GL_RENDERBUFFER, shadowDepthRb)
        if (GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER) != GLES20.GL_FRAMEBUFFER_COMPLETE) {
            shadowFbo = 0
        }
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
    }

    private fun uploadPendingTextures() {
        pendingDiffuse?.let { bmp ->
            atlasTexId = uploadTexture(bmp, repeat = false, mipmap = true)
            bmp.recycle()
            pendingDiffuse = null
        }
        pendingNormal?.let { bmp ->
            normalTexId = uploadTexture(bmp, repeat = false, mipmap = true)
            bmp.recycle()
            pendingNormal = null
        }
        pendingDetail?.let { bmp ->
            detailTexId = uploadTexture(bmp, repeat = true, mipmap = true)
            bmp.recycle()
            pendingDetail = null
        }
    }

    private fun uploadTexture(bmp: Bitmap, repeat: Boolean, mipmap: Boolean): Int {
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, ids[0])
        val wrap = if (repeat) GLES20.GL_REPEAT else GLES20.GL_CLAMP_TO_EDGE
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, wrap)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, wrap)
        GLES20.glTexParameteri(
            GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER,
            if (mipmap) GLES20.GL_LINEAR_MIPMAP_LINEAR else GLES20.GL_LINEAR
        )
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
        if (mipmap) GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
        return ids[0]
    }

    fun onDrawFrame() {
        val now = System.nanoTime()
        val dt = ((now - lastNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastNs = now
        val elapsed = ((now - startNs) / 1_000_000_000f) % 6283.0f

        uploadPendingTextures()

        if (!assetsReady || atlasTexId == 0 || normalTexId == 0 || detailTexId == 0) {
            GLES20.glClearColor(0.14f, 0.28f, 0.42f, 1f)
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
            return
        }

        // Silky smooth exponential camera flight damping
        val lerp = (dt * 6.5f).coerceAtMost(1f)
        curFocusX += (targetFocusX - curFocusX) * lerp
        curFocusZ += (targetFocusZ - curFocusZ) * lerp
        curDistance += (targetDistance - curDistance) * lerp
        curPitch += (targetPitch - curPitch) * lerp
        curYaw += (targetYaw - curYaw) * lerp

        // 1. Dynamic Follow-Camera Shadow Map Refresh (updates automatically across all 5 continents!)
        val desiredSpan = (curDistance * 1.05f).coerceIn(54f, 240f)
        val needShadowRefresh = !shadowReady ||
            lastShadowX.isNaN() ||
            hypot(curFocusX - lastShadowX, curFocusZ - lastShadowZ) > desiredSpan * 0.24f ||
            abs(desiredSpan - lastShadowSpan) > lastShadowSpan * 0.26f

        if (needShadowRefresh && shadowFbo != 0 && shadowProg != 0) {
            renderShadowPass(curFocusX, curFocusZ, desiredSpan)
            lastShadowX = curFocusX
            lastShadowZ = curFocusZ
            lastShadowSpan = desiredSpan
            shadowReady = true
        }

        // 2. Main Camera Pass
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        GLES20.glViewport(0, 0, viewportW, viewportH)
        GLES20.glClearColor(0.46f, 0.64f, 0.80f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        val aspect = viewportW.toFloat() / viewportH.coerceAtLeast(1).toFloat()
        val nearPlane = (curDistance * 0.012f).coerceIn(1.2f, 10.0f)
        val farPlane = (curDistance * 3.8f + 950f).coerceIn(900f, 3200f)
        Matrix.perspectiveM(projM, 0, 41f, aspect, nearPlane, farPlane)

        camPos[0] = curFocusX + sin(curYaw) * cos(curPitch) * curDistance
        camPos[1] = sin(curPitch) * curDistance + 2.0f
        camPos[2] = curFocusZ + cos(curYaw) * cos(curPitch) * curDistance
        Matrix.setLookAtM(viewM, 0, camPos[0], camPos[1], camPos[2], curFocusX, 1.5f, curFocusZ, 0f, 1f, 0f)
        Matrix.multiplyMM(vpM, 0, projM, 0, viewM, 0)

        // Altitude-adaptive aerial perspective haze (crystal-clear close-up & majestic orbital clarity!)
        val fogStart = curDistance * 1.45f + 75f
        val fogEnd = curDistance * 3.45f + 620f
        val maxCullDist = curDistance * 3.4f + 420f

        // A. Atmospheric Sky Dome (always centered on camera)
        drawSkyDome()

        // Bind shared textures cleanly to non-overlapping units 0, 1, 2, 3
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, atlasTexId)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, detailTexId)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE2)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, normalTexId)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE3)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, if (shadowReady) shadowColorTexId else 0)

        Matrix.setIdentityM(modelM, 0)
        Matrix.multiplyMM(mvpM, 0, vpM, 0, modelM, 0)

        // B. 64 Zero-Crack Indexed Multi-Continent Terrain Chunks (with distance culling)
        drawTerrainChunks(elapsed, fogStart, fogEnd, maxCullDist)

        // C. Per-Continent Ground Contact Shadows + Medieval Landmarks, Cities, Castles, Abbeys & Forests
        val world = builtWorld
        if (world != null) {
            if (curDistance < 260f) {
                for (reg in world.regionBundles) {
                    if (hypot(reg.centerX - curFocusX, reg.centerZ - curFocusZ) - reg.radius < maxCullDist * 0.72f) {
                        drawSoftMesh(reg.softShadowsMesh, 0.30f)
                    }
                }
            }
            for (reg in world.regionBundles) {
                if (hypot(reg.centerX - curFocusX, reg.centerZ - curFocusZ) - reg.radius < maxCullDist) {
                    drawLitMesh(reg.staticMesh, elapsed, swayAmp = 0f, alpha = 1f, fogStart = fogStart, fogEnd = fogEnd)
                }
            }

            // Spinning Windmill Sails & Riverbank Waterwheel
            if (hypot(curFocusX - 8f, curFocusZ) < 260f) {
                drawSpinners(elapsed, fogStart, fogEnd)
            }

            // Gentle Wind-Swaying Golden Wheat Stalks (Heartland)
            if (curDistance < 220f && hypot(curFocusX - 4f, curFocusZ - 18f) < 200f) {
                drawLitMesh(world.swayingWheatMesh, elapsed, swayAmp = 0.045f, alpha = 1f, fogStart = fogStart, fogEnd = fogEnd)
            }

            // Strolling medieval citizens along Capital streets when zoomed in
            if (curDistance < 145f && hypot(curFocusX - 5f, curFocusZ - 2f) < 130f) {
                drawCitizens(elapsed, fogStart, fogEnd)
            }

            // Animated Medieval Sailing Cogs cruising across the ocean straits between all 5 continents!
            drawSailingShips(elapsed, fogStart, fogEnd, maxCullDist)
        }

        // D. Full-World Depth-Refracted Ocean Chunks & 3 Cascading Mountain Waterfalls
        drawOceanAndWaterfalls(elapsed, fogStart, fogEnd, maxCullDist)

        // E. Chimney, Forge & Towering Mount Ignis Volcanic Smoke Plumes
        drawSmokePlumes(elapsed, maxCullDist)

        // F. High-Altitude Drifting Translucent 3D Clouds across the 100x world!
        drawCloudLayer(elapsed)
    }

    private fun renderShadowPass(focusX: Float, focusZ: Float, span: Float) {
        val world = builtWorld ?: return

        GLES20.glActiveTexture(GLES20.GL_TEXTURE3)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)

        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, shadowFbo)
        GLES20.glViewport(0, 0, shadowSize, shadowSize)
        GLES20.glClearColor(1f, 1f, 1f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        val lightDist = span * 2.2f
        Matrix.setLookAtM(
            lightViewM, 0,
            focusX + sunDir[0] * lightDist, sunDir[1] * lightDist, focusZ + sunDir[2] * lightDist,
            focusX, 4.0f, focusZ,
            0f, 1f, 0f
        )
        Matrix.orthoM(lightProjM, 0, -span, span, -span, span, 10f, lightDist * 2.4f)
        Matrix.multiplyMM(lightVpM, 0, lightProjM, 0, lightViewM, 0)

        GLES20.glUseProgram(shadowProg)
        val mvpLoc = GLES20.glGetUniformLocation(shadowProg, "uLightMVP")
        val posAttr = GLES20.glGetAttribLocation(shadowProg, "aPosition")
        Matrix.setIdentityM(modelM, 0)
        Matrix.multiplyMM(lightMvpM, 0, lightVpM, 0, modelM, 0)
        GLES20.glUniformMatrix4fv(mvpLoc, 1, false, lightMvpM, 0)

        // Only draw chunks & regions overlapping the shadow frustum!
        val shadowPad = span * 1.45f
        for (chunk in terrainChunks) {
            if (hypot(chunk.centerX - focusX, chunk.centerZ - focusZ) - chunk.radius < shadowPad) {
                drawIndexedPositionOnly(chunk, posAttr)
            }
        }
        for (reg in world.regionBundles) {
            if (hypot(reg.centerX - focusX, reg.centerZ - focusZ) - reg.radius < shadowPad) {
                drawPositionOnly(reg.staticMesh, posAttr)
            }
        }

        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
    }

    private fun drawSkyDome() {
        val dome = skyDomeMesh ?: return
        if (skyProg == 0 || dome.vertexCount == 0) return
        GLES20.glDepthMask(false)
        GLES20.glUseProgram(skyProg)
        Matrix.setIdentityM(modelM, 0)
        Matrix.translateM(modelM, 0, camPos[0], camPos[1] - 40f, camPos[2])
        Matrix.multiplyMM(mvpM, 0, vpM, 0, modelM, 0)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(skyProg, "uMVPMatrix"), 1, false, mvpM, 0)
        GLES20.glUniform3fv(GLES20.glGetUniformLocation(skyProg, "uSunDir"), 1, sunDir, 0)

        val posAttr = GLES20.glGetAttribLocation(skyProg, "aPosition")
        dome.buffer.position(0)
        GLES20.glEnableVertexAttribArray(posAttr)
        GLES20.glVertexAttribPointer(posAttr, 3, GLES20.GL_FLOAT, false, MeshData.STRIDE_BYTES, dome.buffer)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, dome.vertexCount)
        GLES20.glDisableVertexAttribArray(posAttr)
        GLES20.glDepthMask(true)
    }

    private fun drawIndexedPositionOnly(chunk: IndexedChunkMesh, posAttr: Int) {
        if (chunk.indexCount == 0 || posAttr < 0) return
        chunk.vertices.position(0)
        chunk.indices.position(0)
        GLES20.glEnableVertexAttribArray(posAttr)
        GLES20.glVertexAttribPointer(posAttr, 3, GLES20.GL_FLOAT, false, MeshData.STRIDE_BYTES, chunk.vertices)
        GLES20.glDrawElements(GLES20.GL_TRIANGLES, chunk.indexCount, GLES20.GL_UNSIGNED_SHORT, chunk.indices)
        GLES20.glDisableVertexAttribArray(posAttr)
    }

    private fun drawPositionOnly(mesh: MeshData, posAttr: Int) {
        if (mesh.vertexCount == 0 || posAttr < 0) return
        mesh.buffer.position(0)
        GLES20.glEnableVertexAttribArray(posAttr)
        GLES20.glVertexAttribPointer(posAttr, 3, GLES20.GL_FLOAT, false, MeshData.STRIDE_BYTES, mesh.buffer)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)
        GLES20.glDisableVertexAttribArray(posAttr)
    }

    private fun drawTerrainChunks(time: Float, fogStart: Float, fogEnd: Float, maxCullDist: Float) {
        if (terrainProg == 0 || terrainChunks.isEmpty()) return
        GLES20.glUseProgram(terrainProg)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(terrainProg, "uMVPMatrix"), 1, false, mvpM, 0)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(terrainProg, "uModelMatrix"), 1, false, modelM, 0)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(terrainProg, "uLightVPMatrix"), 1, false, lightVpM, 0)
        GLES20.glUniform3fv(GLES20.glGetUniformLocation(terrainProg, "uSunDir"), 1, sunDir, 0)
        GLES20.glUniform3fv(GLES20.glGetUniformLocation(terrainProg, "uCameraPos"), 1, camPos, 0)
        GLES20.glUniform3f(GLES20.glGetUniformLocation(terrainProg, "uFogColor"), 0.72f, 0.78f, 0.84f)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(terrainProg, "uFogStart"), fogStart)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(terrainProg, "uFogEnd"), fogEnd)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(terrainProg, "uTime"), time)
        GLES20.glUniform1i(GLES20.glGetUniformLocation(terrainProg, "uDetailTex"), 1)
        GLES20.glUniform1i(GLES20.glGetUniformLocation(terrainProg, "uShadowMap"), 3)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(terrainProg, "uUseShadow"), if (shadowReady) 1f else 0f)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(terrainProg, "uShadowTexel"), 1f / shadowSize.toFloat())

        val posAttr = GLES20.glGetAttribLocation(terrainProg, "aPosition")
        val normAttr = GLES20.glGetAttribLocation(terrainProg, "aNormal")
        val colAttr = GLES20.glGetAttribLocation(terrainProg, "aColor")
        val uvAttr = GLES20.glGetAttribLocation(terrainProg, "aTexCoord")

        if (posAttr >= 0) GLES20.glEnableVertexAttribArray(posAttr)
        if (normAttr >= 0) GLES20.glEnableVertexAttribArray(normAttr)
        if (colAttr >= 0) GLES20.glEnableVertexAttribArray(colAttr)
        if (uvAttr >= 0) GLES20.glEnableVertexAttribArray(uvAttr)

        for (chunk in terrainChunks) {
            if (hypot(chunk.centerX - curFocusX, chunk.centerZ - curFocusZ) - chunk.radius > maxCullDist) continue
            if (posAttr >= 0) {
                chunk.vertices.position(0)
                GLES20.glVertexAttribPointer(posAttr, 3, GLES20.GL_FLOAT, false, MeshData.STRIDE_BYTES, chunk.vertices)
            }
            if (normAttr >= 0) {
                chunk.vertices.position(3)
                GLES20.glVertexAttribPointer(normAttr, 3, GLES20.GL_FLOAT, false, MeshData.STRIDE_BYTES, chunk.vertices)
            }
            if (colAttr >= 0) {
                chunk.vertices.position(6)
                GLES20.glVertexAttribPointer(colAttr, 3, GLES20.GL_FLOAT, false, MeshData.STRIDE_BYTES, chunk.vertices)
            }
            if (uvAttr >= 0) {
                chunk.vertices.position(9)
                GLES20.glVertexAttribPointer(uvAttr, 2, GLES20.GL_FLOAT, false, MeshData.STRIDE_BYTES, chunk.vertices)
            }
            chunk.indices.position(0)
            GLES20.glDrawElements(GLES20.GL_TRIANGLES, chunk.indexCount, GLES20.GL_UNSIGNED_SHORT, chunk.indices)
        }

        if (posAttr >= 0) GLES20.glDisableVertexAttribArray(posAttr)
        if (normAttr >= 0) GLES20.glDisableVertexAttribArray(normAttr)
        if (colAttr >= 0) GLES20.glDisableVertexAttribArray(colAttr)
        if (uvAttr >= 0) GLES20.glDisableVertexAttribArray(uvAttr)
    }

    private fun drawLitMesh(
        mesh: MeshData,
        time: Float,
        swayAmp: Float,
        alpha: Float,
        fogStart: Float,
        fogEnd: Float
    ) {
        if (litProg == 0 || mesh.vertexCount == 0) return
        GLES20.glUseProgram(litProg)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(litProg, "uMVPMatrix"), 1, false, mvpM, 0)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(litProg, "uModelMatrix"), 1, false, modelM, 0)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(litProg, "uLightVPMatrix"), 1, false, lightVpM, 0)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(litProg, "uTime"), time)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(litProg, "uSwayAmp"), swayAmp)
        GLES20.glUniform3fv(GLES20.glGetUniformLocation(litProg, "uSunDir"), 1, sunDir, 0)
        GLES20.glUniform3fv(GLES20.glGetUniformLocation(litProg, "uCameraPos"), 1, camPos, 0)
        GLES20.glUniform3f(GLES20.glGetUniformLocation(litProg, "uFogColor"), 0.72f, 0.78f, 0.84f)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(litProg, "uFogStart"), fogStart)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(litProg, "uFogEnd"), fogEnd)
        GLES20.glUniform1i(GLES20.glGetUniformLocation(litProg, "uAtlasTex"), 0)
        GLES20.glUniform1i(GLES20.glGetUniformLocation(litProg, "uNormalMap"), 2)
        GLES20.glUniform1i(GLES20.glGetUniformLocation(litProg, "uShadowMap"), 3)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(litProg, "uUseShadow"), if (shadowReady) 1f else 0f)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(litProg, "uShadowTexel"), 1f / shadowSize.toFloat())
        GLES20.glUniform1f(GLES20.glGetUniformLocation(litProg, "uAlpha"), alpha)
        bindAndDrawStandard(litProg, mesh)
    }

    private fun drawOceanAndWaterfalls(time: Float, fogStart: Float, fogEnd: Float, maxCullDist: Float) {
        if (waterProg == 0) return
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glDepthMask(false)
        GLES20.glUseProgram(waterProg)

        Matrix.setIdentityM(modelM, 0)
        Matrix.multiplyMM(mvpM, 0, vpM, 0, modelM, 0)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(waterProg, "uMVPMatrix"), 1, false, mvpM, 0)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(waterProg, "uModelMatrix"), 1, false, modelM, 0)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(waterProg, "uTime"), time)
        GLES20.glUniform3fv(GLES20.glGetUniformLocation(waterProg, "uSunDir"), 1, sunDir, 0)
        GLES20.glUniform3fv(GLES20.glGetUniformLocation(waterProg, "uCameraPos"), 1, camPos, 0)
        GLES20.glUniform3f(GLES20.glGetUniformLocation(waterProg, "uFogColor"), 0.72f, 0.78f, 0.84f)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(waterProg, "uFogStart"), fogStart)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(waterProg, "uFogEnd"), fogEnd)
        GLES20.glUniform1i(GLES20.glGetUniformLocation(waterProg, "uDetailTex"), 1)

        val posAttr = GLES20.glGetAttribLocation(waterProg, "aPosition")
        val normAttr = GLES20.glGetAttribLocation(waterProg, "aNormal")
        val colAttr = GLES20.glGetAttribLocation(waterProg, "aColor")
        val uvAttr = GLES20.glGetAttribLocation(waterProg, "aTexCoord")

        if (posAttr >= 0) GLES20.glEnableVertexAttribArray(posAttr)
        if (normAttr >= 0) GLES20.glEnableVertexAttribArray(normAttr)
        if (colAttr >= 0) GLES20.glEnableVertexAttribArray(colAttr)
        if (uvAttr >= 0) GLES20.glEnableVertexAttribArray(uvAttr)

        for (chunk in oceanChunks) {
            if (hypot(chunk.centerX - curFocusX, chunk.centerZ - curFocusZ) - chunk.radius > maxCullDist + 380f) continue
            if (posAttr >= 0) {
                chunk.vertices.position(0)
                GLES20.glVertexAttribPointer(posAttr, 3, GLES20.GL_FLOAT, false, MeshData.STRIDE_BYTES, chunk.vertices)
            }
            if (normAttr >= 0) {
                chunk.vertices.position(3)
                GLES20.glVertexAttribPointer(normAttr, 3, GLES20.GL_FLOAT, false, MeshData.STRIDE_BYTES, chunk.vertices)
            }
            if (colAttr >= 0) {
                chunk.vertices.position(6)
                GLES20.glVertexAttribPointer(colAttr, 3, GLES20.GL_FLOAT, false, MeshData.STRIDE_BYTES, chunk.vertices)
            }
            if (uvAttr >= 0) {
                chunk.vertices.position(9)
                GLES20.glVertexAttribPointer(uvAttr, 2, GLES20.GL_FLOAT, false, MeshData.STRIDE_BYTES, chunk.vertices)
            }
            chunk.indices.position(0)
            GLES20.glDrawElements(GLES20.GL_TRIANGLES, chunk.indexCount, GLES20.GL_UNSIGNED_SHORT, chunk.indices)
        }

        if (posAttr >= 0) GLES20.glDisableVertexAttribArray(posAttr)
        if (normAttr >= 0) GLES20.glDisableVertexAttribArray(normAttr)
        if (colAttr >= 0) GLES20.glDisableVertexAttribArray(colAttr)
        if (uvAttr >= 0) GLES20.glDisableVertexAttribArray(uvAttr)

        // Cascading mountain waterfalls across Heartland, Nordic & Sylvan continents
        waterfallsMesh?.let { bindAndDrawStandard(waterProg, it) }

        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_BLEND)
    }

    private fun drawSoftMesh(mesh: MeshData, alpha: Float) {
        if (softProg == 0 || mesh.vertexCount == 0) return
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glDepthMask(false)
        GLES20.glUseProgram(softProg)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(softProg, "uMVPMatrix"), 1, false, mvpM, 0)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(softProg, "uAlpha"), alpha)

        val posAttr = GLES20.glGetAttribLocation(softProg, "aPosition")
        val colAttr = GLES20.glGetAttribLocation(softProg, "aColor")
        val uvAttr = GLES20.glGetAttribLocation(softProg, "aTexCoord")
        mesh.buffer.position(0)
        GLES20.glEnableVertexAttribArray(posAttr)
        GLES20.glVertexAttribPointer(posAttr, 3, GLES20.GL_FLOAT, false, MeshData.STRIDE_BYTES, mesh.buffer)
        mesh.buffer.position(6)
        GLES20.glEnableVertexAttribArray(colAttr)
        GLES20.glVertexAttribPointer(colAttr, 3, GLES20.GL_FLOAT, false, MeshData.STRIDE_BYTES, mesh.buffer)
        mesh.buffer.position(9)
        GLES20.glEnableVertexAttribArray(uvAttr)
        GLES20.glVertexAttribPointer(uvAttr, 2, GLES20.GL_FLOAT, false, MeshData.STRIDE_BYTES, mesh.buffer)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)
        GLES20.glDisableVertexAttribArray(posAttr)
        GLES20.glDisableVertexAttribArray(colAttr)
        GLES20.glDisableVertexAttribArray(uvAttr)

        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_BLEND)
    }

    private fun drawSpinners(time: Float, fogStart: Float, fogEnd: Float) {
        val spinners = builtWorld?.spinners ?: return
        if (litProg == 0 || spinners.isEmpty()) return

        for (s in spinners) {
            val mesh = if (s.isWaterwheel) waterwheelMesh else windmillSailsMesh
            if (mesh == null) continue
            val angleDeg = if (s.isWaterwheel) -time * 55f else time * 42f
            Matrix.setIdentityM(modelM, 0)
            Matrix.translateM(modelM, 0, s.x, s.y, s.z)
            Matrix.rotateM(modelM, 0, angleDeg, 0f, 0f, 1f)
            Matrix.multiplyMM(mvpM, 0, vpM, 0, modelM, 0)
            drawLitMesh(mesh, time, swayAmp = 0f, alpha = 1f, fogStart = fogStart, fogEnd = fogEnd)
        }
        Matrix.setIdentityM(modelM, 0)
        Matrix.multiplyMM(mvpM, 0, vpM, 0, modelM, 0)
    }

    private fun drawSailingShips(time: Float, fogStart: Float, fogEnd: Float, maxCullDist: Float) {
        val shipMesh = sailingShipMesh ?: return
        val ships = builtWorld?.ships ?: return
        if (litProg == 0) return

        for (r in ships) {
            val cycle = (time * r.speed + r.phase) % 2f
            val forward = cycle <= 1f
            val t = if (forward) cycle else 2f - cycle
            val x = r.x0 + (r.x1 - r.x0) * t
            val z = r.z0 + (r.z1 - r.z0) * t
            if (hypot(x - curFocusX, z - curFocusZ) > maxCullDist) continue

            val dx = if (forward) (r.x1 - r.x0) else (r.x0 - r.x1)
            val dz = if (forward) (r.z1 - r.z0) else (r.z0 - r.z1)
            val yawDeg = atan2(dx.toDouble(), dz.toDouble()).toFloat() * (180f / PI.toFloat())
            val bobY = AnnoTerrain.WATER_LEVEL + sin(time * 1.9f + r.phase * 12f) * 0.14f
            val rollDeg = sin(time * 1.4f + r.phase * 9f) * 3.5f

            Matrix.setIdentityM(modelM, 0)
            Matrix.translateM(modelM, 0, x, bobY, z)
            Matrix.rotateM(modelM, 0, yawDeg, 0f, 1f, 0f)
            Matrix.rotateM(modelM, 0, rollDeg, 0f, 0f, 1f)
            Matrix.scaleM(modelM, 0, r.scale, r.scale, r.scale)
            Matrix.multiplyMM(mvpM, 0, vpM, 0, modelM, 0)
            drawLitMesh(shipMesh, time, swayAmp = 0f, alpha = 1f, fogStart = fogStart, fogEnd = fogEnd)
        }
        Matrix.setIdentityM(modelM, 0)
        Matrix.multiplyMM(mvpM, 0, vpM, 0, modelM, 0)
    }

    private fun drawCitizens(time: Float, fogStart: Float, fogEnd: Float) {
        val unit = citizenUnitMesh ?: return
        val citizens = builtWorld?.citizens ?: return
        if (litProg == 0) return

        for (c in citizens) {
            val cycle = ((time * c.speed * 0.055f + c.phase) % 2f)
            val t = if (cycle <= 1f) cycle else 2f - cycle
            val x = c.startX + (c.endX - c.startX) * t
            val z = c.startZ + (c.endZ - c.startZ) * t
            val y = AnnoTerrain.heightAt(x, z) + abs(sin(time * 7.5f + c.phase * 5f)) * 0.04f

            Matrix.setIdentityM(modelM, 0)
            Matrix.translateM(modelM, 0, x, y, z)
            Matrix.multiplyMM(mvpM, 0, vpM, 0, modelM, 0)
            drawLitMesh(unit, time, swayAmp = 0f, alpha = 1f, fogStart = fogStart, fogEnd = fogEnd)
        }
        Matrix.setIdentityM(modelM, 0)
        Matrix.multiplyMM(mvpM, 0, vpM, 0, modelM, 0)
    }

    private fun drawSmokePlumes(time: Float, maxCullDist: Float) {
        val quad = smokeQuadMesh ?: return
        val sources = builtWorld?.smokeSources ?: return
        if (softProg == 0) return

        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glDepthMask(false)
        GLES20.glUseProgram(softProg)

        val mvpLoc = GLES20.glGetUniformLocation(softProg, "uMVPMatrix")
        val alphaLoc = GLES20.glGetUniformLocation(softProg, "uAlpha")
        val posAttr = GLES20.glGetAttribLocation(softProg, "aPosition")
        val colAttr = GLES20.glGetAttribLocation(softProg, "aColor")
        val uvAttr = GLES20.glGetAttribLocation(softProg, "aTexCoord")

        quad.buffer.position(0)
        GLES20.glEnableVertexAttribArray(posAttr)
        GLES20.glVertexAttribPointer(posAttr, 3, GLES20.GL_FLOAT, false, MeshData.STRIDE_BYTES, quad.buffer)
        quad.buffer.position(6)
        GLES20.glEnableVertexAttribArray(colAttr)
        GLES20.glVertexAttribPointer(colAttr, 3, GLES20.GL_FLOAT, false, MeshData.STRIDE_BYTES, quad.buffer)
        quad.buffer.position(9)
        GLES20.glEnableVertexAttribArray(uvAttr)
        GLES20.glVertexAttribPointer(uvAttr, 2, GLES20.GL_FLOAT, false, MeshData.STRIDE_BYTES, quad.buffer)

        val yawDeg = (curYaw * 180f / PI.toFloat())
        val pitchDeg = -(curPitch * 180f / PI.toFloat())

        for ((idx, src) in sources.withIndex()) {
            if (hypot(src.x - curFocusX, src.z - curFocusZ) > maxCullDist) continue
            for (puff in 0 until 3) {
                val age = ((time * 0.24f + idx * 0.17f + puff * 0.333f) % 1.0f)
                val px = src.x - age * 1.9f * src.scale
                val py = src.y + age * 3.4f * src.scale
                val pz = src.z + age * 0.55f * src.scale
                val sz = (0.55f + age * 1.65f) * src.scale
                val a = (sin(age * PI.toFloat()) * 0.24f).coerceIn(0f, 0.26f)

                Matrix.setIdentityM(modelM, 0)
                Matrix.translateM(modelM, 0, px, py, pz)
                Matrix.rotateM(modelM, 0, yawDeg, 0f, 1f, 0f)
                Matrix.rotateM(modelM, 0, pitchDeg, 1f, 0f, 0f)
                Matrix.scaleM(modelM, 0, sz, sz, sz)
                Matrix.multiplyMM(mvpM, 0, vpM, 0, modelM, 0)
                GLES20.glUniformMatrix4fv(mvpLoc, 1, false, mvpM, 0)
                GLES20.glUniform1f(alphaLoc, a)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, quad.vertexCount)
            }
        }

        GLES20.glDisableVertexAttribArray(posAttr)
        GLES20.glDisableVertexAttribArray(colAttr)
        GLES20.glDisableVertexAttribArray(uvAttr)
        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_BLEND)
    }

    private fun drawCloudLayer(time: Float) {
        // Show soft drifting 3D cloud clusters gracefully when zoomed out above 140m!
        val cloudVisibility = ((curDistance - 135f) / 140f).coerceIn(0f, 1f)
        if (cloudVisibility < 0.02f || softProg == 0) return
        val quad = smokeQuadMesh ?: return

        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glDepthMask(false)
        GLES20.glUseProgram(softProg)

        val mvpLoc = GLES20.glGetUniformLocation(softProg, "uMVPMatrix")
        val alphaLoc = GLES20.glGetUniformLocation(softProg, "uAlpha")
        val posAttr = GLES20.glGetAttribLocation(softProg, "aPosition")
        val colAttr = GLES20.glGetAttribLocation(softProg, "aColor")
        val uvAttr = GLES20.glGetAttribLocation(softProg, "aTexCoord")

        quad.buffer.position(0)
        GLES20.glEnableVertexAttribArray(posAttr)
        GLES20.glVertexAttribPointer(posAttr, 3, GLES20.GL_FLOAT, false, MeshData.STRIDE_BYTES, quad.buffer)
        quad.buffer.position(6)
        GLES20.glEnableVertexAttribArray(colAttr)
        GLES20.glVertexAttribPointer(colAttr, 3, GLES20.GL_FLOAT, false, MeshData.STRIDE_BYTES, quad.buffer)
        quad.buffer.position(9)
        GLES20.glEnableVertexAttribArray(uvAttr)
        GLES20.glVertexAttribPointer(uvAttr, 2, GLES20.GL_FLOAT, false, MeshData.STRIDE_BYTES, quad.buffer)

        val baseAlpha = 0.24f * cloudVisibility
        for (c in cloudClusters) {
            val driftX = ((c[0] + time * c[4] * 2.2f + 680f) % 1360f) - 680f
            val cy = c[1]
            val cz = c[2]
            val sz = c[3]
            for (lobe in 0 until 3) {
                val ox = (lobe - 1) * sz * 0.42f
                val oz = ((lobe % 2) - 0.5f) * sz * 0.28f
                val lsz = sz * (if (lobe == 1) 1.15f else 0.82f)
                Matrix.setIdentityM(modelM, 0)
                Matrix.translateM(modelM, 0, driftX + ox, cy, cz + oz)
                Matrix.rotateM(modelM, 0, -90f, 1f, 0f, 0f)
                Matrix.scaleM(modelM, 0, lsz, lsz * 0.72f, 1f)
                Matrix.multiplyMM(mvpM, 0, vpM, 0, modelM, 0)
                GLES20.glUniformMatrix4fv(mvpLoc, 1, false, mvpM, 0)
                GLES20.glUniform1f(alphaLoc, baseAlpha)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, quad.vertexCount)
            }
        }

        GLES20.glDisableVertexAttribArray(posAttr)
        GLES20.glDisableVertexAttribArray(colAttr)
        GLES20.glDisableVertexAttribArray(uvAttr)
        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_BLEND)
    }

    private fun bindAndDrawStandard(program: Int, mesh: MeshData) {
        val posAttr = GLES20.glGetAttribLocation(program, "aPosition")
        val normAttr = GLES20.glGetAttribLocation(program, "aNormal")
        val colAttr = GLES20.glGetAttribLocation(program, "aColor")
        val uvAttr = GLES20.glGetAttribLocation(program, "aTexCoord")

        if (posAttr >= 0) {
            mesh.buffer.position(0)
            GLES20.glEnableVertexAttribArray(posAttr)
            GLES20.glVertexAttribPointer(posAttr, 3, GLES20.GL_FLOAT, false, MeshData.STRIDE_BYTES, mesh.buffer)
        }
        if (normAttr >= 0) {
            mesh.buffer.position(3)
            GLES20.glEnableVertexAttribArray(normAttr)
            GLES20.glVertexAttribPointer(normAttr, 3, GLES20.GL_FLOAT, false, MeshData.STRIDE_BYTES, mesh.buffer)
        }
        if (colAttr >= 0) {
            mesh.buffer.position(6)
            GLES20.glEnableVertexAttribArray(colAttr)
            GLES20.glVertexAttribPointer(colAttr, 3, GLES20.GL_FLOAT, false, MeshData.STRIDE_BYTES, mesh.buffer)
        }
        if (uvAttr >= 0) {
            mesh.buffer.position(9)
            GLES20.glEnableVertexAttribArray(uvAttr)
            GLES20.glVertexAttribPointer(uvAttr, 2, GLES20.GL_FLOAT, false, MeshData.STRIDE_BYTES, mesh.buffer)
        }

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)

        if (posAttr >= 0) GLES20.glDisableVertexAttribArray(posAttr)
        if (normAttr >= 0) GLES20.glDisableVertexAttribArray(normAttr)
        if (colAttr >= 0) GLES20.glDisableVertexAttribArray(colAttr)
        if (uvAttr >= 0) GLES20.glDisableVertexAttribArray(uvAttr)
    }
}
