package com.example.anno3d

import android.content.Context
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.os.Process
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

class AnnoGlRenderer(private val appContext: Context) : GLSurfaceView.Renderer {

    private data class VboBatch(
        val mat: MatId,
        val vboId: Int,
        val vertexCount: Int,
        val cx: Float,
        val cy: Float,
        val cz: Float,
        val radius: Float,
        val windAmt: Float,
        val isGround: Boolean,
        val isRoad: Boolean,
        val isJunction: Boolean,
        val isCutout: Boolean,
        val isTreeLeaves: Boolean
    )
    private data class SmokePuff(val origin: SmokeOrigin, var age: Float, val speed: Float)
    internal class PreparedVillage(
        val village: VillageMeshData,
        val bitmaps: List<MaterialBitmapData>
    )

    val worldExpansion = WorldExpansionRenderer()
    val weatherSim = WeatherSimulation()
    private val weatherRenderer = WeatherPrecipitationRenderer()

    @Volatile private var pendingVillage: PreparedVillage? = null
    @Volatile private var pendingWorld: WorldExpansionData? = null
    @Volatile private var isBuildingVillage = false
    @Volatile private var isBuildingWorld = false
    private var stagingVillage: PreparedVillage? = null
    private var stagingMatIdx = 0
    private var stagingMaxAniso = 1f
    private val stagedMaterials = LinkedHashMap<MatId, MaterialGl>(26)
    private var uploadScratch: ByteBuffer? = null
    private var villageUploaded = false
    private var expansionUploaded = false
    private var firstFramePresented = false
    private var villageShadersReady = false
    private var expansionShadersReady = false

    // Anno 1800 elevated 3/4 isometric camera matching original diorama framing
    @Volatile var desiredTargetX = 2.5f
    @Volatile var desiredTargetZ = 8.5f
    @Volatile var desiredDistance = 102f
    @Volatile var desiredYaw = 0f

    @Volatile var currentTargetX = 2.5f
        private set
    @Volatile var currentTargetZ = 8.5f
        private set
    @Volatile var currentDistance = 102f
        private set

    private var targetX = 2.5f
    private var targetY = 0f
    private var targetZ = 8.5f
    private var distance = 102f
    private var yaw = 0f
    private val pitch = 0.84f
    private val cosPitch = cos(pitch)
    private val sinPitch = sin(pitch)

    @Volatile private var viewWidth = 1280
    @Volatile private var viewHeight = 720
    private val shadowSize = 2048

    private var skyProgram = 0
    private var mainProgram = 0
    private var smokeProgram = 0
    private var shadowProgram = 0
    private var shadowFbo = 0
    private var shadowColorTex = 0
    private var shadowDepthRb = 0
    private var shadowRendered = false

    // Sky handles
    private var aSkyPos = -1
    private var uSkyForward = -1
    private var uSkyRight = -1
    private var uSkyUp = -1
    private var uSkyAspect = -1
    private var uSkyTanHalfFov = -1
    private var uSkyTime = -1
    private var uSkyWeatherA = -1
    private var uSkyWeatherB = -1
    private var skyQuadVbo = 0

    // Main PBR handles
    private var uVp = -1
    private var uLightVp = -1
    private var uCamPos = -1
    private var uActorPos = -1
    private var uActorRot = -1
    private var uActorTint = -1
    private var uActorAnim = -1
    private var uActorLook = -1
    private var uWindTime = -1
    private var uWindStrength = -1
    private var uWeatherTime = -1
    private var uWeatherA = -1
    private var uWeatherB = -1
    private var uBump = -1
    private var uMetal = -1
    private var uTranslucency = -1
    private var uIsGround = -1
    private var uDiff = -1
    private var uBr = -1
    private var uShad = -1
    private var uDetailDiff = -1
    private var uDetailBr = -1
    private var aPos = -1
    private var aNorm = -1
    private var aUv = -1
    private var aCol = -1

    // Smoke handles
    private var uSmokeVp = -1
    private var uSmokePos = -1
    private var uSmokeScale = -1
    private var uSmokeAlpha = -1
    private var uSmokeWeatherA = -1
    private var aSmokePos = -1
    private var aSmokeNorm = -1

    // Shadow handles
    private var uShadowLightVp = -1
    private var aShadowPos = -1

    private var materials: Map<MatId, MaterialGl> = emptyMap()
    private val staticBatches = ArrayList<VboBatch>()

    // Sculpted static unit VBOs for smoke, grazing sheep, and strolling villagers
    private var smokeUnitVbo = 0
    private var smokeUnitVertCount = 0
    private var sheepUnitVbo = 0
    private var sheepUnitVertCount = 0
    private var villagerTunicVbo = 0
    private var villagerTunicVertCount = 0
    private var villagerHeadVbo = 0
    private var villagerHeadVertCount = 0
    private var villagerShadowVbo = 0
    private var sheepShadowVbo = 0

    // Moving Anno 1800 horse-drawn carriage VBOs (stagecoach, covered merchant wagon, spoked wheels & draft horse)
    private var carriageWheelsVbo = 0
    private var carriageWheelsVertCount = 0
    private var coachWoodVbo = 0
    private var coachWoodVertCount = 0
    private var coachLiveryVbo = 0
    private var coachLiveryVertCount = 0
    private var coachTrimVbo = 0
    private var coachTrimVertCount = 0
    private var wagonWoodVbo = 0
    private var wagonWoodVertCount = 0
    private var wagonCanvasVbo = 0
    private var wagonCanvasVertCount = 0
    private var wagonTrimVbo = 0
    private var wagonTrimVertCount = 0
    private var horseCoatVbo = 0
    private var horseCoatVertCount = 0
    private var horseTackVbo = 0
    private var horseTackVertCount = 0
    private var carriageShadowVbo = 0
    private var horseShadowVbo = 0

    // Living animated 3D pigs inside the Anno 1800 Muddy Pig Farm (5 breed unit VBO pairs + gliding shadow)
    private var pigSkinVbos = IntArray(0)
    private var pigSkinVertCounts = IntArray(0)
    private var pigDetailVbos = IntArray(0)
    private var pigDetailVertCounts = IntArray(0)
    private var pigShadowVbo = 0
    private var pigMeshesUploaded = false

    // Hyper-detailed living animated 3D cattle inside the Anno 1800 Cattle Ranch (5 breed unit VBO pairs + shadow)
    private var cowHideVbos = IntArray(0)
    private var cowHideVertCounts = IntArray(0)
    private var cowDetailVbos = IntArray(0)
    private var cowDetailVertCounts = IntArray(0)
    private var cowShadowVbo = 0
    private var cowMeshesUploaded = false

    // Wind-tracking & spinning Cattle Ranch Windpump (rotates into actual world wind + 18-blade rotor!)
    private var windpumpMetalVbo = 0
    private var windpumpMetalVertCount = 0
    private var windpumpVaneVbo = 0
    private var windpumpVaneVertCount = 0
    private var windpumpPivot = floatArrayOf(0f, 0f, 0f)
    private var windpumpUploaded = false
    private var windpumpYaw = 0f
    private var windpumpYawVel = 0f
    private var windpumpRotorAngle = 0f
    private var windpumpRotorSpeed = 2.0f

    // Hyper-detailed living animated 3D poultry inside the Anno 1800 Poultry Farm (5 breed unit VBO pairs + shadow)
    private var chickenFeatherVbos = IntArray(0)
    private var chickenFeatherVertCounts = IntArray(0)
    private var chickenDetailVbos = IntArray(0)
    private var chickenDetailVertCounts = IntArray(0)
    private var chickenShadowVbo = 0
    private var chickenMeshesUploaded = false

    // Dynamic living village actors & zero-allocation organic locomotion simulators
    private var sheepActors: List<SheepActor> = emptyList()
    private var villagerActors: List<VillagerActor> = emptyList()
    private val creatureSim = LivingCreatureSim()
    private val carriageSim = CarriageSim()
    private val pigSim = LivingPigSim()
    private val cowSim = LivingCowSim()
    private val chickenSim = LivingChickenSim()
    private val smokePuffs = ArrayList<SmokePuff>()

    // Reused callback for worldExpansion.drawSettlements (eliminates per-frame lambda allocation)
    private val settlementMaterialBinder: (MaterialGl, Float, Float) -> Unit = { mat, windAmt, mode ->
        GLES20.glUniform1f(uIsGround, mode)
        GLES20.glUniform1f(uWindStrength, windAmt)
        bindMaterial(mat)
    }

    private val projMat = FloatArray(16)
    private val viewMat = FloatArray(16)
    private val vpMat = FloatArray(16)
    private val lightVpMat = FloatArray(16)

    private var startTimeNs = System.nanoTime()
    private var lastFrameNs = startTimeNs
    private var smoothedDt = 1f / 60f
    private var simTime = 0f

    init {
        // Kick off or attach to the parallel village + world prewarm immediately upon renderer creation
        prewarm(appContext)
    }

    private fun startAsyncBuild() {
        if (pendingVillage == null && stagingVillage == null && !villageUploaded) {
            val pre = claimPrewarmedVillage()
            if (pre != null) {
                pendingVillage = pre
                return
            }
            if (!isBuildingVillage) {
                prewarmVillage(appContext)
            }
        }
    }

    private fun startWorldExpansionBuild() {
        if (pendingWorld == null && !expansionUploaded) {
            val pre = claimPrewarmedWorld()
            if (pre != null) {
                pendingWorld = pre
                return
            }
            if (!isBuildingWorld) {
                prewarmWorld(appContext)
            }
        }
    }

    fun panBy(dxPx: Float, dyPx: Float) {
        val speed = desiredDistance * 0.00155f
        val c = cos(desiredYaw)
        val s = sin(desiredYaw)
        desiredTargetX = (desiredTargetX - (dxPx * c + dyPx * s) * speed).coerceIn(-21800f, 21800f)
        desiredTargetZ = (desiredTargetZ - (-dxPx * s + dyPx * c) * speed).coerceIn(-17600f, 17600f)
    }

    private fun terrainSurfaceY(x: Float, z: Float): Float {
        // Preserve the locked flat central village plateau at y = 0
        if (abs(x) <= 72f && abs(z) <= 62f) return 0f
        if (expansionUploaded) {
            return max(0f, WorldGeography.renderedTerrainY(x, z))
        }
        val meshY = WorldGeography.renderedTerrainY(x, z)
        val exactY = WorldGeography.sampleTerrain(x, z).height
        return max(0f, max(meshY, exactY))
    }

    private fun nearClipForDistance(d: Float): Float = max(1.0f, d * 0.025f)

    /**
     * Returns > 0f if the camera eye, its near-clip plane corners, or the immediate
     * sightline in front of the camera would penetrate or clip too close to terrain.
     * Returns <= 0f when the camera has clean ground clearance.
     */
    private fun cameraTerrainDeficit(
        tx: Float,
        ty: Float,
        tz: Float,
        yawRad: Float,
        d: Float
    ): Float {
        val camY = ty + sinPitch * d
        // Strictly above every mountain peak on the entire world map: zero terrain queries needed
        if (camY > 650f) return -1f
        val sinY = sin(yawRad)
        val cosY = cos(yawRad)
        val horiz = cosPitch * d
        val camX = tx + sinY * horiz
        val camZ = tz + cosY * horiz

        val nearClip = nearClipForDistance(d)
        val aspect = (viewWidth.toFloat() / max(1, viewHeight).toFloat()).coerceIn(0.4f, 2.6f)
        val nearHalfH = nearClip * TAN_HALF_FOV
        val nearHalfW = nearHalfH * aspect
        // Lowest Y of the near-clip frustum plane relative to camY
        val nearBottomY = camY - nearClip * (sinPitch + cosPitch * TAN_HALF_FOV)

        val inFlatVillage = abs(tx) <= 72f && abs(tz) <= 62f && abs(camX) <= 72f && abs(camZ) <= 62f
        val clearance = if (inFlatVillage) 3.5f else max(8.5f, nearClip * 0.75f + 6.0f)

        // Horizontal camera right & forward unit vectors
        val rx = cosY
        val rz = -sinY
        val fx = -sinY
        val fz = -cosY

        val spreadSide = max(5.5f, nearHalfW + 4.0f)
        val spreadFwd = nearClip * cosPitch + 4.0f
        val spreadBack = max(4.5f, nearClip * 0.65f + 3.0f)

        var maxGround = terrainSurfaceY(camX, camZ)
        maxGround = max(maxGround, terrainSurfaceY(camX + fx * spreadFwd, camZ + fz * spreadFwd))
        maxGround = max(maxGround, terrainSurfaceY(camX + fx * spreadFwd + rx * spreadSide, camZ + fz * spreadFwd + rz * spreadSide))
        maxGround = max(maxGround, terrainSurfaceY(camX + fx * spreadFwd - rx * spreadSide, camZ + fz * spreadFwd - rz * spreadSide))
        maxGround = max(maxGround, terrainSurfaceY(camX + rx * spreadSide, camZ + rz * spreadSide))
        maxGround = max(maxGround, terrainSurfaceY(camX - rx * spreadSide, camZ - rz * spreadSide))
        maxGround = max(maxGround, terrainSurfaceY(camX - fx * spreadBack, camZ - fz * spreadBack))

        var maxDeficit = (maxGround + clearance) - nearBottomY

        // Also guard the sightline immediately in front of the camera so steep ridges
        // between camera and target cannot slice into the near-clip frustum.
        if (!inFlatVillage) {
            val t1 = 0.12f
            val p1x = camX + (tx - camX) * t1
            val p1z = camZ + (tz - camZ) * t1
            val ray1Y = camY + (ty - camY) * t1
            val d1 = (terrainSurfaceY(p1x, p1z) + clearance * 0.85f) - ray1Y
            if (d1 > maxDeficit) maxDeficit = d1

            val t2 = 0.24f
            val p2x = camX + (tx - camX) * t2
            val p2z = camZ + (tz - camZ) * t2
            val ray2Y = camY + (ty - camY) * t2
            val d2 = (terrainSurfaceY(p2x, p2z) + clearance * 0.68f) - ray2Y
            if (d2 > maxDeficit) maxDeficit = d2
        }

        return maxDeficit
    }

    /**
     * Computes the smallest distance >= minCandidate where the camera and its near-clip
     * plane stay cleanly above all terrain geometry without clipping through the ground.
     */
    private fun computeMinSafeDistance(
        tx: Float,
        ty: Float,
        tz: Float,
        yawRad: Float,
        minCandidate: Float
    ): Float {
        val baseDist = minCandidate.coerceIn(MIN_DISTANCE, MAX_DISTANCE)
        val initialDeficit = cameraTerrainDeficit(tx, ty, tz, yawRad, baseDist)
        if (initialDeficit <= 0f) return baseDist

        var lo = baseDist
        var hi = (baseDist + initialDeficit / sinPitch * 1.15f + 6.0f).coerceIn(baseDist + 4.0f, MAX_DISTANCE)
        var guard = 0
        while (hi < MAX_DISTANCE && guard < 14) {
            val def = cameraTerrainDeficit(tx, ty, tz, yawRad, hi)
            if (def <= 0f) break
            lo = hi
            hi = min(MAX_DISTANCE, hi + max(18.0f, def / sinPitch * 1.25f) + hi * 0.22f)
            guard++
        }
        if (cameraTerrainDeficit(tx, ty, tz, yawRad, hi) > 0f) return hi

        repeat(8) {
            val mid = (lo + hi) * 0.5f
            if (cameraTerrainDeficit(tx, ty, tz, yawRad, mid) <= 0f) {
                hi = mid
            } else {
                lo = mid
            }
        }
        return hi
    }

    fun zoomBy(factor: Float) {
        val candidate = (desiredDistance * factor).coerceIn(MIN_DISTANCE, MAX_DISTANCE)
        val tx = desiredTargetX
        val tz = desiredTargetZ
        val ty = terrainSurfaceY(tx, tz)
        val minSafe = computeMinSafeDistance(tx, ty, tz, desiredYaw, candidate)
        desiredDistance = max(candidate, minSafe).coerceIn(MIN_DISTANCE, MAX_DISTANCE)
    }

    fun rotateBy(deltaRad: Float) {
        desiredYaw += deltaRad
    }

    fun flyTo(x: Float, z: Float, dist: Float) {
        val nx = x.coerceIn(-21800f, 21800f)
        val nz = z.coerceIn(-17600f, 17600f)
        desiredTargetX = nx
        desiredTargetZ = nz
        val candidate = dist.coerceIn(MIN_DISTANCE, MAX_DISTANCE)
        val minSafe = computeMinSafeDistance(nx, terrainSurfaceY(nx, nz), nz, desiredYaw, candidate)
        desiredDistance = max(candidate, minSafe).coerceIn(MIN_DISTANCE, MAX_DISTANCE)
    }

    fun resetView() {
        desiredTargetX = 2.5f
        desiredTargetZ = 8.5f
        desiredDistance = 102f
        desiredYaw = 0f
    }

    fun setWeather(type: WeatherType) {
        weatherSim.setWeather(type, disableAuto = true)
    }

    fun setAutoWeather(enabled: Boolean) {
        weatherSim.setAutoWeather(enabled)
    }

    val currentWeatherType: WeatherType
        get() = weatherSim.targetWeather

    val isAutoWeatherEnabled: Boolean
        get() = weatherSim.autoCycle

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.79f, 0.83f, 0.86f, 1f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glCullFace(GLES20.GL_BACK)
        GLES20.glFrontFace(GLES20.GL_CCW)

        // Compile only the lightweight sky shader first so Frame #1 swaps in <30ms
        // and satisfies Android's 1000ms SurfaceSyncGroup transaction window cleanly.
        skyProgram = linkProgram(SKY_VS, SKY_FS)
        aSkyPos = GLES20.glGetAttribLocation(skyProgram, "aPos2")
        uSkyForward = GLES20.glGetUniformLocation(skyProgram, "uCamForward")
        uSkyRight = GLES20.glGetUniformLocation(skyProgram, "uCamRight")
        uSkyUp = GLES20.glGetUniformLocation(skyProgram, "uCamUp")
        uSkyAspect = GLES20.glGetUniformLocation(skyProgram, "uAspect")
        uSkyTanHalfFov = GLES20.glGetUniformLocation(skyProgram, "uTanHalfFov")
        uSkyTime = GLES20.glGetUniformLocation(skyProgram, "uSkyTime")
        uSkyWeatherA = GLES20.glGetUniformLocation(skyProgram, "uWeatherA")
        uSkyWeatherB = GLES20.glGetUniformLocation(skyProgram, "uWeatherB")
        skyQuadVbo = uploadFloatBuffer(floatArrayOf(-1f, -1f, 1f, -1f, 1f, 1f, -1f, -1f, 1f, 1f, -1f, 1f))
        weatherRenderer.onSurfaceCreated()

        mainProgram = 0
        smokeProgram = 0
        shadowProgram = 0
        shadowFbo = 0
        shadowColorTex = 0
        shadowDepthRb = 0
        materials = emptyMap()
        stagedMaterials.clear()
        stagingVillage = null
        stagingMatIdx = 0
        uploadScratch = null
        staticBatches.clear()
        smokeUnitVbo = 0; smokeUnitVertCount = 0
        sheepUnitVbo = 0; sheepUnitVertCount = 0
        villagerTunicVbo = 0; villagerTunicVertCount = 0
        villagerHeadVbo = 0; villagerHeadVertCount = 0
        villagerShadowVbo = 0
        sheepShadowVbo = 0
        carriageWheelsVbo = 0; carriageWheelsVertCount = 0
        coachWoodVbo = 0; coachWoodVertCount = 0
        coachLiveryVbo = 0; coachLiveryVertCount = 0
        coachTrimVbo = 0; coachTrimVertCount = 0
        wagonWoodVbo = 0; wagonWoodVertCount = 0
        wagonCanvasVbo = 0; wagonCanvasVertCount = 0
        wagonTrimVbo = 0; wagonTrimVertCount = 0
        horseCoatVbo = 0; horseCoatVertCount = 0
        horseTackVbo = 0; horseTackVertCount = 0
        carriageShadowVbo = 0
        horseShadowVbo = 0
        pigSkinVbos = IntArray(0)
        pigSkinVertCounts = IntArray(0)
        pigDetailVbos = IntArray(0)
        pigDetailVertCounts = IntArray(0)
        pigShadowVbo = 0
        pigMeshesUploaded = false
        cowHideVbos = IntArray(0)
        cowHideVertCounts = IntArray(0)
        cowDetailVbos = IntArray(0)
        cowDetailVertCounts = IntArray(0)
        cowShadowVbo = 0
        cowMeshesUploaded = false
        windpumpMetalVbo = 0
        windpumpMetalVertCount = 0
        windpumpVaneVbo = 0
        windpumpVaneVertCount = 0
        windpumpUploaded = false
        chickenFeatherVbos = IntArray(0)
        chickenFeatherVertCounts = IntArray(0)
        chickenDetailVbos = IntArray(0)
        chickenDetailVertCounts = IntArray(0)
        chickenShadowVbo = 0
        chickenMeshesUploaded = false
        firstFramePresented = false
        villageShadersReady = false
        expansionShadersReady = false
        villageUploaded = false
        expansionUploaded = false
        shadowRendered = false

        startTimeNs = System.nanoTime()
        lastFrameNs = startTimeNs
        smoothedDt = 1f / 60f
        simTime = 0f
    }

    private fun initVillageShaders() {
        mainProgram = linkProgram(MAIN_VS, MAIN_FS)
        smokeProgram = linkProgram(SMOKE_VS, SMOKE_FS)
        shadowProgram = linkProgram(SHADOW_VS, SHADOW_FS)

        uVp = GLES20.glGetUniformLocation(mainProgram, "uVP")
        uLightVp = GLES20.glGetUniformLocation(mainProgram, "uLightVP")
        uCamPos = GLES20.glGetUniformLocation(mainProgram, "uCamPos")
        uActorPos = GLES20.glGetUniformLocation(mainProgram, "uActorPos")
        uActorRot = GLES20.glGetUniformLocation(mainProgram, "uActorRot")
        uActorTint = GLES20.glGetUniformLocation(mainProgram, "uActorTint")
        uActorAnim = GLES20.glGetUniformLocation(mainProgram, "uActorAnim")
        uActorLook = GLES20.glGetUniformLocation(mainProgram, "uActorLook")
        uWindTime = GLES20.glGetUniformLocation(mainProgram, "uWindTime")
        uWindStrength = GLES20.glGetUniformLocation(mainProgram, "uWindStrength")
        uWeatherTime = GLES20.glGetUniformLocation(mainProgram, "uWeatherTime")
        uWeatherA = GLES20.glGetUniformLocation(mainProgram, "uWeatherA")
        uWeatherB = GLES20.glGetUniformLocation(mainProgram, "uWeatherB")
        uBump = GLES20.glGetUniformLocation(mainProgram, "uBumpStrength")
        uMetal = GLES20.glGetUniformLocation(mainProgram, "uMetalness")
        uTranslucency = GLES20.glGetUniformLocation(mainProgram, "uTranslucency")
        uIsGround = GLES20.glGetUniformLocation(mainProgram, "uIsGround")
        uDiff = GLES20.glGetUniformLocation(mainProgram, "uDiffuseTex")
        uBr = GLES20.glGetUniformLocation(mainProgram, "uBumpRoughTex")
        uShad = GLES20.glGetUniformLocation(mainProgram, "uShadowTex")
        uDetailDiff = GLES20.glGetUniformLocation(mainProgram, "uDetailDiffTex")
        uDetailBr = GLES20.glGetUniformLocation(mainProgram, "uDetailBrTex")
        aPos = GLES20.glGetAttribLocation(mainProgram, "aPos")
        aNorm = GLES20.glGetAttribLocation(mainProgram, "aNormal")
        aUv = GLES20.glGetAttribLocation(mainProgram, "aUv")
        aCol = GLES20.glGetAttribLocation(mainProgram, "aColor")

        uSmokeVp = GLES20.glGetUniformLocation(smokeProgram, "uVP")
        uSmokePos = GLES20.glGetUniformLocation(smokeProgram, "uSmokePos")
        uSmokeScale = GLES20.glGetUniformLocation(smokeProgram, "uSmokeScale")
        uSmokeAlpha = GLES20.glGetUniformLocation(smokeProgram, "uSmokeAlpha")
        uSmokeWeatherA = GLES20.glGetUniformLocation(smokeProgram, "uWeatherA")
        aSmokePos = GLES20.glGetAttribLocation(smokeProgram, "aPos")
        aSmokeNorm = GLES20.glGetAttribLocation(smokeProgram, "aNormal")

        uShadowLightVp = GLES20.glGetUniformLocation(shadowProgram, "uLightVP")
        aShadowPos = GLES20.glGetAttribLocation(shadowProgram, "aPos")

        // Bind static texture-unit sampler uniforms ONCE instead of every frame
        GLES20.glUseProgram(mainProgram)
        GLES20.glUniform1i(uDiff, 0)
        GLES20.glUniform1i(uBr, 1)
        GLES20.glUniform1i(uShad, 2)
        GLES20.glUniform1i(uDetailDiff, 3)
        GLES20.glUniform1i(uDetailBr, 4)
        GLES20.glUseProgram(0)

        initShadowFbo()
        computeLightMatrix()
        weatherRenderer.ensureInitialized()
        villageShadersReady = true
    }

    // Time-budgeted GPU upload (~28ms per frame) uploads all materials in 1-2 frames on fast GPUs while staying hitch-free
    private fun stepUploadPreparedVillage() {
        val assets = stagingVillage ?: return
        val bmps = assets.bitmaps
        if (stagingMatIdx == 0) {
            stagingMaxAniso = AnnoVillageTextures.queryMaxAnisotropy()
            stagedMaterials.clear()
        }
        val uploadStartNs = System.nanoTime()
        val budgetNs = 28_000_000L
        var uploadedInFrame = 0
        while (stagingMatIdx < bmps.size) {
            val item = bmps[stagingMatIdx]
            stagedMaterials[item.mat] = AnnoVillageTextures.uploadSingleMaterial(item, stagingMaxAniso)
            item.diffuseBmp.recycle()
            item.bumpRoughBmp.recycle()
            stagingMatIdx++
            uploadedInFrame++
            if (uploadedInFrame >= 8 && (System.nanoTime() - uploadStartNs) >= budgetNs) {
                break
            }
        }
        if (stagingMatIdx < bmps.size) return

        materials = HashMap(stagedMaterials)
        stagedMaterials.clear()

        val v = assets.village
        staticBatches.clear()
        for ((mat, verts) in v.staticBatches) {
            val sphere = computeBatchBounds(verts, pad = if (mat == MatId.FOLIAGE || mat == MatId.TREE_LEAVES || mat == MatId.WHEAT_BLADES || mat == MatId.PASTURE_GRASS) 1.4f else 0.5f)
            val windAmt = when (mat) {
                MatId.WHEAT_BLADES -> -0.145f
                MatId.CROP_PLANTS -> -0.055f
                MatId.PASTURE_GRASS -> -0.048f
                MatId.WHEAT_GOLD -> 0.032f
                MatId.FOLIAGE -> 0.048f
                MatId.TREE_LEAVES -> 0.068f
                else -> 0f
            }
            staticBatches.add(
                VboBatch(
                    mat = mat,
                    vboId = uploadFloatBuffer(verts),
                    vertexCount = verts.size / 11,
                    cx = sphere[0],
                    cy = sphere[1],
                    cz = sphere[2],
                    radius = sphere[3],
                    windAmt = windAmt,
                    isGround = mat == MatId.GROUND,
                    isRoad = mat == MatId.DIRT_ROAD,
                    isJunction = mat == MatId.DIRT_JUNCTION,
                    isCutout = mat == MatId.WHEAT_BLADES || mat == MatId.CROP_PLANTS || mat == MatId.PASTURE_GRASS,
                    isTreeLeaves = mat == MatId.TREE_LEAVES
                )
            )
        }

        smokeUnitVbo = uploadFloatBuffer(v.smokeUnitMesh)
        smokeUnitVertCount = v.smokeUnitMesh.size / 11

        sheepUnitVbo = uploadFloatBuffer(v.sheepUnitMesh)
        sheepUnitVertCount = v.sheepUnitMesh.size / 11

        villagerTunicVbo = uploadFloatBuffer(v.villagerTunicUnitMesh)
        villagerTunicVertCount = v.villagerTunicUnitMesh.size / 11

        villagerHeadVbo = uploadFloatBuffer(v.villagerHeadUnitMesh)
        villagerHeadVertCount = v.villagerHeadUnitMesh.size / 11

        // Soft feathered ground contact-shadow disc quad anchoring each strolling villager's boots onto the road
        val sr = 0.27f
        val sy = 0.018f
        villagerShadowVbo = uploadFloatBuffer(
            floatArrayOf(
                -sr, sy, -sr, 0f, 1f, 0f, 0f, 0f, 1f, 1f, 1f,
                -sr, sy,  sr, 0f, 1f, 0f, 0f, 1f, 1f, 1f, 1f,
                 sr, sy,  sr, 0f, 1f, 0f, 1f, 1f, 1f, 1f, 1f,
                -sr, sy, -sr, 0f, 1f, 0f, 0f, 0f, 1f, 1f, 1f,
                 sr, sy,  sr, 0f, 1f, 0f, 1f, 1f, 1f, 1f, 1f,
                 sr, sy, -sr, 0f, 1f, 0f, 1f, 0f, 1f, 1f, 1f
            )
        )

        // Soft feathered ground contact-shadow disc quad anchoring each grazing sheep onto the 1024px pasture turf
        val shr = 0.37f
        val shy = 0.036f
        sheepShadowVbo = uploadFloatBuffer(
            floatArrayOf(
                -shr, shy, -shr, 0f, 1f, 0f, 0f, 0f, 1f, 1f, 1f,
                -shr, shy,  shr, 0f, 1f, 0f, 0f, 1f, 1f, 1f, 1f,
                 shr, shy,  shr, 0f, 1f, 0f, 1f, 1f, 1f, 1f, 1f,
                -shr, shy, -shr, 0f, 1f, 0f, 0f, 0f, 1f, 1f, 1f,
                 shr, shy,  shr, 0f, 1f, 0f, 1f, 1f, 1f, 1f, 1f,
                 shr, shy, -shr, 0f, 1f, 0f, 1f, 0f, 1f, 1f, 1f
            )
        )

        // Upload moving horse-drawn carriage unit VBOs & elongated ground contact shadow discs
        val cm = v.carriageMeshes
        carriageWheelsVbo = uploadFloatBuffer(cm.wheelsMesh); carriageWheelsVertCount = cm.wheelsMesh.size / 11
        coachWoodVbo = uploadFloatBuffer(cm.coachWoodMesh); coachWoodVertCount = cm.coachWoodMesh.size / 11
        coachLiveryVbo = uploadFloatBuffer(cm.coachLiveryMesh); coachLiveryVertCount = cm.coachLiveryMesh.size / 11
        coachTrimVbo = uploadFloatBuffer(cm.coachTrimMesh); coachTrimVertCount = cm.coachTrimMesh.size / 11
        wagonWoodVbo = uploadFloatBuffer(cm.wagonWoodMesh); wagonWoodVertCount = cm.wagonWoodMesh.size / 11
        wagonCanvasVbo = uploadFloatBuffer(cm.wagonCanvasMesh); wagonCanvasVertCount = cm.wagonCanvasMesh.size / 11
        wagonTrimVbo = uploadFloatBuffer(cm.wagonTrimMesh); wagonTrimVertCount = cm.wagonTrimMesh.size / 11
        horseCoatVbo = uploadFloatBuffer(cm.horseCoatMesh); horseCoatVertCount = cm.horseCoatMesh.size / 11
        horseTackVbo = uploadFloatBuffer(cm.horseTackMesh); horseTackVertCount = cm.horseTackMesh.size / 11

        val csx = 0.78f; val csz = 1.24f; val csy = 0.022f
        carriageShadowVbo = uploadFloatBuffer(
            floatArrayOf(
                -csx, csy, -csz, 0f, 1f, 0f, 0f, 0f, 1f, 1f, 1f,
                -csx, csy,  csz, 0f, 1f, 0f, 0f, 1f, 1f, 1f, 1f,
                 csx, csy,  csz, 0f, 1f, 0f, 1f, 1f, 1f, 1f, 1f,
                -csx, csy, -csz, 0f, 1f, 0f, 0f, 0f, 1f, 1f, 1f,
                 csx, csy,  csz, 0f, 1f, 0f, 1f, 1f, 1f, 1f, 1f,
                 csx, csy, -csz, 0f, 1f, 0f, 1f, 0f, 1f, 1f, 1f
            )
        )
        val hsx = 0.44f; val hsz = 0.84f; val hsy = 0.022f
        horseShadowVbo = uploadFloatBuffer(
            floatArrayOf(
                -hsx, hsy, -hsz, 0f, 1f, 0f, 0f, 0f, 1f, 1f, 1f,
                -hsx, hsy,  hsz, 0f, 1f, 0f, 0f, 1f, 1f, 1f, 1f,
                 hsx, hsy,  hsz, 0f, 1f, 0f, 1f, 1f, 1f, 1f, 1f,
                -hsx, hsy, -hsz, 0f, 1f, 0f, 0f, 0f, 1f, 1f, 1f,
                 hsx, hsy,  hsz, 0f, 1f, 0f, 1f, 1f, 1f, 1f, 1f,
                 hsx, hsy, -hsz, 0f, 1f, 0f, 1f, 0f, 1f, 1f, 1f
            )
        )

        sheepActors = v.sheepActors
        villagerActors = v.villagerActors
        creatureSim.init(sheepActors, villagerActors)
        carriageSim.init()

        smokePuffs.clear()
        v.smokeOrigins.forEachIndexed { idx, origin ->
            for (k in 0 until 3) {
                smokePuffs.add(SmokePuff(origin, (k / 3f + idx * 0.17f) % 1f, 0.16f + (idx % 4) * 0.025f))
            }
        }

        uploadScratch = null
        stagingVillage = null
        stagingMatIdx = 0
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        villageUploaded = true
        shadowRendered = false
    }

    private fun computeBatchBounds(verts: FloatArray, pad: Float): FloatArray {
        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var minZ = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        var maxZ = Float.NEGATIVE_INFINITY
        var i = 0
        while (i + 2 < verts.size) {
            val x = verts[i]; val y = verts[i + 1]; val z = verts[i + 2]
            if (x < minX) minX = x; if (x > maxX) maxX = x
            if (y < minY) minY = y; if (y > maxY) maxY = y
            if (z < minZ) minZ = z; if (z > maxZ) maxZ = z
            i += 11
        }
        val cx = (minX + maxX) * 0.5f
        val cy = (minY + maxY) * 0.5f
        val cz = (minZ + maxZ) * 0.5f
        val dx = (maxX - minX) * 0.5f
        val dy = (maxY - minY) * 0.5f
        val dz = (maxZ - minZ) * 0.5f
        return floatArrayOf(cx, cy, cz, sqrt(dx * dx + dy * dy + dz * dz) + pad)
    }

    private fun acquireUploadScratch(byteLen: Int): ByteBuffer {
        var buf = uploadScratch
        if (buf == null || buf.capacity() < byteLen) {
            buf = ByteBuffer.allocateDirect(byteLen).order(ByteOrder.nativeOrder())
            uploadScratch = buf
        }
        buf.clear()
        return buf
    }

    private fun uploadFloatBuffer(data: FloatArray): Int {
        val ids = IntArray(1)
        GLES20.glGenBuffers(1, ids, 0)
        val byteLen = data.size * 4
        val fb = acquireUploadScratch(byteLen).asFloatBuffer()
        fb.put(data).position(0)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, ids[0])
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, byteLen, fb, GLES20.GL_STATIC_DRAW)
        return ids[0]
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        viewWidth = max(1, width)
        viewHeight = max(1, height)
        GLES20.glViewport(0, 0, viewWidth, viewHeight)
        Matrix.perspectiveM(projMat, 0, FOV_DEG, viewWidth.toFloat() / viewHeight.toFloat(), 1.0f, 440f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val nowNs = System.nanoTime()
        val rawDt = ((nowNs - lastFrameNs) * 1e-9f).coerceIn(0.001f, 0.045f)
        lastFrameNs = nowNs
        // Smooth adaptive delta-time eliminates frame-delivery micro-stutter and prevents hiccup teleports
        smoothedDt += (rawDt - smoothedDt) * 0.24f
        val dt = smoothedDt.coerceIn(0.004f, 0.045f)
        simTime += dt
        val elapsed = simTime
        weatherSim.step(dt)
        val weather = weatherSim.state

        val camLerp = 1f - exp(-11.5f * dt)
        val yawLerp = 1f - exp(-12.5f * dt)
        targetX += (desiredTargetX - targetX) * camLerp
        targetZ += (desiredTargetZ - targetZ) * camLerp
        val desiredTargetY = terrainSurfaceY(targetX, targetZ)
        val targetYLerp = if (desiredTargetY > targetY) min(1f, camLerp * 1.5f) else camLerp
        targetY += (desiredTargetY - targetY) * targetYLerp
        distance += (desiredDistance - distance) * camLerp
        yaw += (desiredYaw - yaw) * yawLerp

        // Stop zoom cleanly before the camera or its near-clip plane can pass through terrain
        val minSafeDist = computeMinSafeDistance(targetX, targetY, targetZ, yaw, distance)
        if (distance < minSafeDist) {
            distance = minSafeDist
            if (desiredDistance < minSafeDist) {
                desiredDistance = minSafeDist
            }
        }

        currentTargetX = targetX
        currentTargetZ = targetZ
        currentDistance = distance

        // Altitude-adaptive perspective clip planes ensure razor-sharp depth from village street level to 10,000x orbit
        val nearClip = nearClipForDistance(distance)
        val farClip = max(7200f, distance * 4.0f + 14000f)
        Matrix.perspectiveM(projMat, 0, FOV_DEG, viewWidth.toFloat() / viewHeight.toFloat(), nearClip, farClip)

        val horiz = cosPitch * distance
        val camY = targetY + sinPitch * distance
        val camX = targetX + sin(yaw) * horiz
        val camZ = targetZ + cos(yaw) * horiz
        Matrix.setLookAtM(viewMat, 0, camX, camY, camZ, targetX, targetY, targetZ, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMat, 0, projMat, 0, viewMat, 0)

        // Present Frame #1 immediately with only the sky dome so SurfaceSyncGroup completes in <30ms,
        // while prewarmed village + world builders are already running at full multi-core speed.
        if (!firstFramePresented) {
            firstFramePresented = true
            startAsyncBuild()
            startWorldExpansionBuild()
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
            GLES20.glViewport(0, 0, viewWidth, viewHeight)
            GLES20.glClear(GLES20.GL_DEPTH_BUFFER_BIT)
            renderSkyDome(camX, camY, camZ, depthTest = false, elapsed = elapsed, weather = weather)
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
            return
        }

        // Claim any prewarmed builds that finished on background threads
        if (!villageUploaded && stagingVillage == null && pendingVillage == null) {
            claimPrewarmedVillage()?.let { pendingVillage = it }
        }
        if (!expansionUploaded && pendingWorld == null) {
            claimPrewarmedWorld()?.let { pendingWorld = it }
        }

        // Compile all shaders together on Frame #2, then upload village + shadow pass and world immediately as ready
        if (!villageShadersReady || !expansionShadersReady) {
            if (!villageShadersReady) initVillageShaders()
            if (!expansionShadersReady) {
                worldExpansion.onSurfaceCreated()
                expansionShadersReady = true
            }
        } else if (!villageUploaded && (stagingVillage != null || pendingVillage != null)) {
            if (stagingVillage == null) {
                stagingVillage = pendingVillage
                pendingVillage = null
                stagingMatIdx = 0
            }
            stepUploadPreparedVillage()
            if (villageUploaded && !shadowRendered && shadowFbo != 0) {
                renderShadowPass()
                shadowRendered = true
            }
        } else if (villageUploaded && !shadowRendered && shadowFbo != 0) {
            renderShadowPass()
            shadowRendered = true
        } else if (!expansionUploaded && pendingWorld != null) {
            val readyWorld = pendingWorld
            if (readyWorld != null) {
                pendingWorld = null
                worldExpansion.upload(readyWorld)
                uploadLivingPigMeshes(readyWorld.pigUnitMeshes)
                uploadLivingCowMeshes(readyWorld.cowUnitMeshes)
                uploadWindpumpMesh(readyWorld.windpumpUnitMesh)
                uploadLivingChickenMeshes(readyWorld.chickenUnitMeshes)
                expansionUploaded = true
            }
        } else if (!expansionUploaded && !prewarmWorldBuilding) {
            startWorldExpansionBuild()
        }

        // Extract 6-plane view frustum ONCE per frame for terrain, props, settlements, village & actors
        worldExpansion.updateFrustum(vpMat)

        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        GLES20.glViewport(0, 0, viewWidth, viewHeight)
        GLES20.glClear(GLES20.GL_DEPTH_BUFFER_BIT)

        // 0. 10,000x Expanded Multi-Continent Opaque PBR Terrain, Landforms & Tree Shadows
        if (expansionUploaded) {
            worldExpansion.drawOpaqueAndShadows(vpMat, camX, camY, camZ, elapsed, weather)
        }

        val villageReady = villageUploaded && (shadowFbo == 0 || shadowRendered)
        val nearVillage = villageReady && distance < 460f && abs(targetX) < 520f && abs(targetZ) < 520f

        if (villageReady) {
            // 1. Opaque Anno 1800 village static batches (frustum-culled per batch + minimized GL state switches)
            GLES20.glEnable(GLES20.GL_DEPTH_TEST)
            GLES20.glDepthMask(true)
            GLES20.glDisable(GLES20.GL_BLEND)
            GLES20.glDisable(GLES20.GL_CULL_FACE)

            GLES20.glUseProgram(mainProgram)
            GLES20.glUniformMatrix4fv(uVp, 1, false, vpMat, 0)
            GLES20.glUniformMatrix4fv(uLightVp, 1, false, lightVpMat, 0)
            GLES20.glUniform3f(uCamPos, camX, camY, camZ)
            GLES20.glUniform1f(uWindTime, elapsed)
            GLES20.glUniform1f(uWeatherTime, elapsed)
            GLES20.glUniform4f(uWeatherA, weather.overcast, weather.wetness, weather.snowAccum, weather.fogBoost)
            GLES20.glUniform4f(uWeatherB, weather.lightningFlash, weather.windMult, weather.rainIntensity, weather.snowIntensity)
            GLES20.glUniform3f(uActorPos, 0f, 0f, 0f)
            GLES20.glUniform2f(uActorRot, 1f, 0f)
            GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
            GLES20.glUniform4f(uActorAnim, 0f, 0f, 0f, 0f)
            GLES20.glUniform4f(uActorLook, 0f, 0f, 0f, 0f)

            GLES20.glActiveTexture(GLES20.GL_TEXTURE2)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, shadowColorTex)

            val detailMat = materials[MatId.GROUND_DETAIL]
            if (detailMat != null) {
                GLES20.glActiveTexture(GLES20.GL_TEXTURE3)
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, detailMat.diffuseTex)
                GLES20.glActiveTexture(GLES20.GL_TEXTURE4)
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, detailMat.bumpRoughTex)
            }

            enableMainAttribs()

            // Skip all 25 central village batches instantly when camera is exploring other continents!
            if (worldExpansion.isSphereVisible(0f, 4f, 4f, 98f)) {
                var stateMode = 0 // 0=opaque, 1=road/junction blend, 2=feathered ground blend
                for (i in staticBatches.indices) {
                    val batch = staticBatches[i]
                    if (!worldExpansion.isSphereVisible(batch.cx, batch.cy, batch.cz, batch.radius)) continue
                    val mat = materials[batch.mat] ?: continue
                    GLES20.glUniform1f(uWindStrength, batch.windAmt)
                    val groundMode = when {
                        batch.isGround && expansionUploaded -> 2f
                        batch.isGround -> 1f
                        batch.isRoad -> -1f
                        batch.isJunction -> -2f
                        batch.isCutout -> -3f
                        batch.isTreeLeaves -> -7f
                        else -> 0f
                    }
                    GLES20.glUniform1f(uIsGround, groundMode)
                    val targetMode = when {
                        batch.isRoad || batch.isJunction -> 1
                        batch.isGround && expansionUploaded -> 2
                        else -> 0
                    }
                    if (targetMode != stateMode) {
                        when (targetMode) {
                            1 -> {
                                GLES20.glEnable(GLES20.GL_BLEND)
                                GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
                                GLES20.glDepthMask(false)
                                GLES20.glDepthFunc(GLES20.GL_LEQUAL)
                                GLES20.glEnable(GLES20.GL_POLYGON_OFFSET_FILL)
                                GLES20.glPolygonOffset(-2.0f, -4.0f)
                            }
                            2 -> {
                                if (stateMode == 1) {
                                    GLES20.glDisable(GLES20.GL_POLYGON_OFFSET_FILL)
                                    GLES20.glDepthFunc(GLES20.GL_LESS)
                                }
                                GLES20.glEnable(GLES20.GL_BLEND)
                                GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
                                GLES20.glDepthMask(true)
                            }
                            else -> {
                                if (stateMode == 1) {
                                    GLES20.glDisable(GLES20.GL_POLYGON_OFFSET_FILL)
                                    GLES20.glDepthFunc(GLES20.GL_LESS)
                                }
                                GLES20.glDisable(GLES20.GL_BLEND)
                                GLES20.glDepthMask(true)
                            }
                        }
                        stateMode = targetMode
                    }
                    bindMaterial(mat)
                    bindMainVboPointers(batch.vboId)
                    GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, batch.vertexCount)
                }
                if (stateMode != 0) {
                    if (stateMode == 1) {
                        GLES20.glDisable(GLES20.GL_POLYGON_OFFSET_FILL)
                        GLES20.glDepthFunc(GLES20.GL_LESS)
                    }
                    GLES20.glDepthMask(true)
                    GLES20.glDisable(GLES20.GL_BLEND)
                }
            }

            // 1b. Render 10,000x world-wide Anno 1800 settlements using the EXACT locked village MatId PBR textures & shader!
            if (expansionUploaded) {
                GLES20.glUniform1f(uIsGround, 0f)
                worldExpansion.drawSettlements(
                    materials = materials,
                    bindMaterialAndWind = settlementMaterialBinder,
                    aPos = aPos,
                    aNorm = aNorm,
                    aUv = aUv,
                    aCol = aCol,
                    camX = camX,
                    camY = camY,
                    camZ = camZ
                )
                GLES20.glUniform1f(uIsGround, 0f)
            }

            // 2. Sculpted living village actors (fluffy grazing sheep + strolling European villagers)
            // Skip sub-pixel (<0.5px) actor draw calls when zoomed far out across other continents
            if (nearVillage) {
                GLES20.glUniform1f(uWindStrength, 0f)
                GLES20.glUniform1f(uIsGround, 0f)
                renderSculptedActors(dt, elapsed)
            }
            // 2b. Real-time wind-tracking Cattle Ranch Windpump (faces into live wind & spins 18-blade rotor!)
            if (expansionUploaded && windpumpUploaded) {
                GLES20.glUniform1f(uWindStrength, 0f)
                renderCattleRanchWindpump(dt, elapsed, weather)
            }
            disableMainAttribs()
        }

        // 3. Deferred Early-Z European afternoon Rayleigh/Mie sky dome + procedural volumetric weather clouds
        renderSkyDome(camX, camY, camZ, depthTest = expansionUploaded || villageReady, elapsed = elapsed, weather = weather)

        // 4. Sunlit animated ocean & turquoise lagoons blended cleanly over seafloor and sky horizon
        if (expansionUploaded) {
            worldExpansion.drawOcean(vpMat, camX, camY, camZ, elapsed, weather)
        }

        // 5. Rising soft chimney smoke puffs (frustum-culled, visible at village & valley altitudes)
        if (nearVillage) {
            renderChimneySmoke(dt, weather)
        }

        // 6. 3D GPU-accelerated rain streaks, ground splash ripples, falling snowflakes & storm lightning bolts
        weatherRenderer.draw(vpMat, camX, camY, camZ, targetX, targetZ, distance, elapsed, weather)

        GLES20.glDisable(GLES20.GL_BLEND)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
    }

    private fun renderSculptedActors(dt: Float, elapsed: Float) {
        val canvasMat = materials[MatId.CANVAS_COLOR] ?: return

        val sheepVisibleZone = sheepUnitVertCount > 0 && sheepActors.isNotEmpty() &&
            worldExpansion.isSphereVisible(37f, 0.5f, 33f, 24f)
        creatureSim.stepAndCull(
            dt = dt,
            simTime = elapsed,
            worldExpansion = worldExpansion,
            sheepActors = sheepActors,
            villagerActors = villagerActors,
            checkSheepVisibility = sheepVisibleZone
        )

        // Grazing photorealistic curly-wool sheep with fluid 4-leg quadruped gait, head-down grazing, chewing & ear flicks
        val visSheepCount = creatureSim.visSheepCount
        if (visSheepCount > 0 && sheepUnitVertCount > 0) {
            val sIdx = creatureSim.visSheepIdx
            val sX = creatureSim.visSheepX
            val sZ = creatureSim.visSheepZ
            val sCos = creatureSim.visSheepCos
            val sSin = creatureSim.visSheepSin
            val sGait = creatureSim.visSheepGait
            val sWalk = creatureSim.visSheepWalk
            val sGraze = creatureSim.visSheepGraze
            val sHeadYaw = creatureSim.visSheepHeadYaw
            val sChew = creatureSim.visSheepChew
            val sBreath = creatureSim.visSheepBreath
            val sEar = creatureSim.visSheepEar

            // Pass 0: Soft feathered ground contact shadow disc anchoring every grazing sheep on pasture turf
            if (sheepShadowVbo != 0 && distance < 220f) {
                GLES20.glEnable(GLES20.GL_BLEND)
                GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
                GLES20.glDepthMask(false)
                GLES20.glUniform1f(uIsGround, -6f)
                GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
                GLES20.glUniform2f(uActorRot, 1f, 0f)
                GLES20.glUniform4f(uActorAnim, 0f, 0f, 0f, 0f)
                GLES20.glUniform4f(uActorLook, 0f, 0f, 0f, 0f)
                bindMainVboPointers(sheepShadowVbo)
                for (k in 0 until visSheepCount) {
                    val grazeShift = sGraze[k] * 0.042f
                    GLES20.glUniform3f(
                        uActorPos,
                        sX[k] + 0.055f + sSin[k] * grazeShift,
                        0f,
                        sZ[k] + 0.044f + sCos[k] * grazeShift
                    )
                    GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)
                }
                GLES20.glDepthMask(true)
                GLES20.glDisable(GLES20.GL_BLEND)
            }

            // Pass 1: Curly-fleece Suffolk sheep with full GPU quadruped limb/neck/ear/flank articulation
            GLES20.glUniform1f(uIsGround, -8f)
            bindMaterial(materials[MatId.SHEEP_WOOL] ?: canvasMat)
            bindMainVboPointers(sheepUnitVbo)
            for (k in 0 until visSheepCount) {
                val idx = sIdx[k]
                val vTone = 0.94f + (idx % 5) * 0.022f
                val vG = vTone * (0.992f + (idx % 3) * 0.005f)
                val vB = vTone * (0.972f + (idx % 2) * 0.016f)
                GLES20.glUniform3f(uActorTint, vTone, vG, vB)
                GLES20.glUniform3f(uActorPos, sX[k], 0f, sZ[k])
                GLES20.glUniform2f(uActorRot, sCos[k], sSin[k])
                GLES20.glUniform4f(uActorAnim, sGait[k], sWalk[k], sGraze[k], 3.0f)
                GLES20.glUniform4f(uActorLook, sHeadYaw[k], sChew[k], sBreath[k], sEar[k])
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, sheepUnitVertCount)
            }
            GLES20.glUniform1f(uIsGround, 0f)
        }

        // Strolling European villagers with natural leg stride, torso counter-twist, coat sway, breathing & head glances
        val visCount = creatureSim.visVillagerCount
        if (visCount > 0 && villagerTunicVertCount > 0 && villagerHeadVertCount > 0) {
            val vIdx = creatureSim.visVillagerIdx
            val vX = creatureSim.visVillagerX
            val vZ = creatureSim.visVillagerZ
            val vCos = creatureSim.visVillagerCos
            val vSin = creatureSim.visVillagerSin
            val vGait = creatureSim.visVillagerGait
            val vWalk = creatureSim.visVillagerWalk
            val vBreath = creatureSim.visVillagerBreath
            val vHeadYaw = creatureSim.visVillagerHeadYaw
            val vHeadPitch = creatureSim.visVillagerHeadPitch
            val vBank = creatureSim.visVillagerBank

            // Pass 0: Soft feathered ground contact shadow disc anchoring every visible strolling villager
            if (villagerShadowVbo != 0 && distance < 240f) {
                GLES20.glEnable(GLES20.GL_BLEND)
                GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
                GLES20.glDepthMask(false)
                GLES20.glUniform1f(uIsGround, -6f)
                GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
                GLES20.glUniform2f(uActorRot, 1f, 0f)
                GLES20.glUniform4f(uActorAnim, 0f, 0f, 0f, 0f)
                GLES20.glUniform4f(uActorLook, 0f, 0f, 0f, 0f)
                bindMainVboPointers(villagerShadowVbo)
                for (k in 0 until visCount) {
                    GLES20.glUniform3f(uActorPos, vX[k] + 0.045f, 0f, vZ[k] + 0.036f)
                    GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)
                }
                GLES20.glDepthMask(true)
                GLES20.glDisable(GLES20.GL_BLEND)
            }

            // Pass A: Tailored wool coat with organic shoulder counter-twist, forward lean, hem sway & breathing
            GLES20.glUniform1f(uIsGround, -4f)
            bindMaterial(materials[MatId.VILLAGER_GARMENT] ?: canvasMat)
            bindMainVboPointers(villagerTunicVbo)
            for (k in 0 until visCount) {
                val v = villagerActors[vIdx[k]]
                GLES20.glUniform3f(uActorPos, vX[k], 0f, vZ[k])
                GLES20.glUniform2f(uActorRot, vCos[k], vSin[k])
                GLES20.glUniform3f(uActorTint, v.r, v.g, v.b)
                GLES20.glUniform4f(uActorAnim, vGait[k], vWalk[k], vBreath[k], 1.0f)
                GLES20.glUniform4f(uActorLook, vHeadYaw[k], vHeadPitch[k], vBank[k], 0f)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, villagerTunicVertCount)
            }

            // Pass B: Human face, sculpted hair, hat & alternating striding leather boots
            GLES20.glUniform1f(uIsGround, -5f)
            bindMaterial(materials[MatId.VILLAGER_HEAD] ?: canvasMat)
            bindMainVboPointers(villagerHeadVbo)
            for (k in 0 until visCount) {
                val idx = vIdx[k]
                val skinTone = 0.94f + (idx % 5) * 0.026f
                val skinG = skinTone * (0.985f + (idx % 3) * 0.008f)
                val skinB = skinTone * (0.968f + (idx % 2) * 0.016f)
                GLES20.glUniform3f(uActorPos, vX[k], 0f, vZ[k])
                GLES20.glUniform2f(uActorRot, vCos[k], vSin[k])
                GLES20.glUniform3f(uActorTint, skinTone, skinG, skinB)
                GLES20.glUniform4f(uActorAnim, vGait[k], vWalk[k], vBreath[k], 2.0f)
                GLES20.glUniform4f(uActorLook, vHeadYaw[k], vHeadPitch[k], vBank[k], 0f)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, villagerHeadVertCount)
            }
        }

        renderMovingCarriages(dt, canvasMat)
        if (expansionUploaded && pigMeshesUploaded) {
            renderLivingPigs(dt, canvasMat)
        }
        if (expansionUploaded && cowMeshesUploaded) {
            renderLivingCows(dt, canvasMat)
        }
        if (expansionUploaded && chickenMeshesUploaded) {
            renderLivingChickens(dt, canvasMat)
        }

        GLES20.glUniform1f(uIsGround, 0f)
        GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
        GLES20.glUniform4f(uActorAnim, 0f, 0f, 0f, 0f)
        GLES20.glUniform4f(uActorLook, 0f, 0f, 0f, 0f)
    }

    private fun uploadLivingPigMeshes(unitMeshes: Array<WorldPigFarmBuilder.PigUnitMesh>) {
        val n = unitMeshes.size
        pigSkinVbos = IntArray(n)
        pigSkinVertCounts = IntArray(n)
        pigDetailVbos = IntArray(n)
        pigDetailVertCounts = IntArray(n)
        for (i in 0 until n) {
            val um = unitMeshes[i]
            if (um.skinVerts.isNotEmpty()) {
                pigSkinVbos[i] = uploadFloatBuffer(um.skinVerts)
                pigSkinVertCounts[i] = um.skinVerts.size / 11
            }
            if (um.detailVerts.isNotEmpty()) {
                pigDetailVbos[i] = uploadFloatBuffer(um.detailVerts)
                pigDetailVertCounts[i] = um.detailVerts.size / 11
            }
        }
        val psx = 0.56f; val psz = 0.72f; val psy = 0.032f
        pigShadowVbo = uploadFloatBuffer(
            floatArrayOf(
                -psx, psy, -psz, 0f, 1f, 0f, 0f, 0f, 1f, 1f, 1f,
                -psx, psy,  psz, 0f, 1f, 0f, 0f, 1f, 1f, 1f, 1f,
                 psx, psy,  psz, 0f, 1f, 0f, 1f, 1f, 1f, 1f, 1f,
                -psx, psy, -psz, 0f, 1f, 0f, 0f, 0f, 1f, 1f, 1f,
                 psx, psy,  psz, 0f, 1f, 0f, 1f, 1f, 1f, 1f, 1f,
                 psx, psy, -psz, 0f, 1f, 0f, 1f, 0f, 1f, 1f, 1f
            )
        )
        pigMeshesUploaded = true
    }

    private fun renderLivingPigs(dt: Float, canvasMat: MaterialGl) {
        val pigSkinMat = worldExpansion.getPigSkinMat() ?: canvasMat
        pigSim.stepAndCull(dt, worldExpansion)
        val count = pigSim.visCount
        if (count <= 0) return

        val breeds = pigSim.visBreedOrd
        val pX = pigSim.visX; val pY = pigSim.visY; val pZ = pigSim.visZ
        val pCos = pigSim.visCos; val pSin = pigSim.visSin
        val pSc = pigSim.visScale
        val pGait = pigSim.visGait; val pWalk = pigSim.visWalk; val pRoot = pigSim.visRoot
        val pYaw = pigSim.visHeadYaw; val pWal = pigSim.visWallow
        val pBreath = pigSim.visBreath; val pWag = pigSim.visEarTail
        val tR = pigSim.visTintR; val tG = pigSim.visTintG; val tB = pigSim.visTintB

        // Pass 0: Soft gliding ground contact shadows beneath every moving pig on the mud floor
        if (pigShadowVbo != 0 && distance < 260f) {
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            GLES20.glDepthMask(false)
            GLES20.glUniform1f(uIsGround, -6f)
            GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
            GLES20.glUniform4f(uActorAnim, 0f, 0f, 0f, 0f)
            GLES20.glUniform4f(uActorLook, 0f, 0f, 0f, 0f)
            bindMainVboPointers(pigShadowVbo)
            for (k in 0 until count) {
                val sc = pSc[k]
                GLES20.glUniform3f(uActorPos, pX[k] + 0.08f * sc, pY[k], pZ[k] + 0.06f * sc)
                GLES20.glUniform2f(uActorRot, pCos[k] * sc, pSin[k] * sc)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)
            }
            GLES20.glDepthMask(true)
            GLES20.glDisable(GLES20.GL_BLEND)
        }

        // Pass 1: Ultra-precision pig bodies, wedge heads, rhinarium snouts, floppy ears & curly tails (PIG_SKIN PBR!)
        GLES20.glUniform1f(uIsGround, 0f)
        bindMaterial(pigSkinMat)
        var lastSkinBreed = -1
        for (k in 0 until count) {
            val bIdx = breeds[k]
            val vCount = pigSkinVertCounts[bIdx]
            if (vCount <= 0) continue
            if (bIdx != lastSkinBreed) {
                bindMainVboPointers(pigSkinVbos[bIdx])
                lastSkinBreed = bIdx
            }
            GLES20.glUniform3f(uActorTint, tR[k], tG[k], tB[k])
            GLES20.glUniform3f(uActorPos, pX[k], pY[k], pZ[k])
            GLES20.glUniform2f(uActorRot, pCos[k], pSin[k])
            GLES20.glUniform4f(uActorAnim, pGait[k], pWalk[k], pRoot[k], 7.0f + pSc[k])
            GLES20.glUniform4f(uActorLook, pYaw[k], pWal[k], pBreath[k], pWag[k])
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vCount)
        }

        // Pass 2: Split cloven hooves, dewclaws, glossy dark eyes + catchlights, recessed nostrils & boar ivory tusks!
        bindMaterial(canvasMat)
        var lastDetBreed = -1
        for (k in 0 until count) {
            val bIdx = breeds[k]
            val vCount = pigDetailVertCounts[bIdx]
            if (vCount <= 0) continue
            if (bIdx != lastDetBreed) {
                bindMainVboPointers(pigDetailVbos[bIdx])
                lastDetBreed = bIdx
            }
            GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
            GLES20.glUniform3f(uActorPos, pX[k], pY[k], pZ[k])
            GLES20.glUniform2f(uActorRot, pCos[k], pSin[k])
            GLES20.glUniform4f(uActorAnim, pGait[k], pWalk[k], pRoot[k], 7.0f + pSc[k])
            GLES20.glUniform4f(uActorLook, pYaw[k], pWal[k], pBreath[k], pWag[k])
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vCount)
        }
    }

    private fun uploadLivingCowMeshes(unitMeshes: Array<CowUnitMesh>) {
        val n = unitMeshes.size
        cowHideVbos = IntArray(n)
        cowHideVertCounts = IntArray(n)
        cowDetailVbos = IntArray(n)
        cowDetailVertCounts = IntArray(n)
        for (i in 0 until n) {
            val um = unitMeshes[i]
            if (um.hideVerts.isNotEmpty()) {
                cowHideVbos[i] = uploadFloatBuffer(um.hideVerts)
                cowHideVertCounts[i] = um.hideVerts.size / 11
            }
            if (um.detailVerts.isNotEmpty()) {
                cowDetailVbos[i] = uploadFloatBuffer(um.detailVerts)
                cowDetailVertCounts[i] = um.detailVerts.size / 11
            }
        }
        // Elongated feathered ground shadow quad calibrated to bovine stance & resting body length
        val csx = 0.86f; val csz = 1.24f; val csy = 0.036f
        cowShadowVbo = uploadFloatBuffer(
            floatArrayOf(
                -csx, csy, -csz, 0f, 1f, 0f, 0f, 0f, 1f, 1f, 1f,
                -csx, csy,  csz, 0f, 1f, 0f, 0f, 1f, 1f, 1f, 1f,
                 csx, csy,  csz, 0f, 1f, 0f, 1f, 1f, 1f, 1f, 1f,
                -csx, csy, -csz, 0f, 1f, 0f, 0f, 0f, 1f, 1f, 1f,
                 csx, csy,  csz, 0f, 1f, 0f, 1f, 1f, 1f, 1f, 1f,
                 csx, csy, -csz, 0f, 1f, 0f, 1f, 0f, 1f, 1f, 1f
            )
        )
        cowMeshesUploaded = true
    }

    private fun uploadWindpumpMesh(mesh: WorldCattleRanchBuilder.WindpumpUnitMesh) {
        windpumpPivot = WorldCattleRanchBuilder.windpumpWorldPivot()
        if (mesh.metalVerts.isNotEmpty()) {
            windpumpMetalVbo = uploadFloatBuffer(mesh.metalVerts)
            windpumpMetalVertCount = mesh.metalVerts.size / 11
        }
        if (mesh.vaneVerts.isNotEmpty()) {
            windpumpVaneVbo = uploadFloatBuffer(mesh.vaneVerts)
            windpumpVaneVertCount = mesh.vaneVerts.size / 11
        }
        val w = weatherSim.state
        windpumpYaw = kotlin.math.atan2(-w.windDirX, -w.windDirZ)
        windpumpYawVel = 0f
        windpumpRotorSpeed = 2.0f
        windpumpUploaded = true
    }

    private fun renderCattleRanchWindpump(dt: Float, elapsed: Float, weather: WeatherState) {
        // Step aerodynamic weathercocking & rotor inertia continuously so windpump always tracks live wind
        val targetYaw = kotlin.math.atan2(-weather.windDirX, -weather.windDirZ)
        var err = targetYaw - windpumpYaw
        val twoPi = (PI * 2.0).toFloat()
        while (err > PI.toFloat()) err -= twoPi
        while (err < -PI.toFloat()) err += twoPi

        val windPressure = (weather.windMult * weather.windMult).coerceIn(0.45f, 9.5f)
        val stiffness = 3.2f * (0.65f + 0.35f * windPressure)
        val damping = 2.6f * (0.75f + 0.25f * weather.windMult)
        windpumpYawVel += (sin(err) * stiffness - windpumpYawVel * damping) * dt
        windpumpYaw += windpumpYawVel * dt

        val align = cos(err).coerceIn(0.18f, 1.0f)
        val gustPulse = 1.0f + sin(elapsed * 1.45f) * 0.08f + sin(elapsed * 3.10f + 0.9f) * 0.04f
        val targetSpeed = (2.15f * weather.windMult * align * gustPulse).coerceIn(0.55f, 8.2f)
        windpumpRotorSpeed += (targetSpeed - windpumpRotorSpeed) * (1f - exp(-2.4f * dt))
        windpumpRotorAngle = (windpumpRotorAngle + windpumpRotorSpeed * dt) % (twoPi * 64f)

        val px = windpumpPivot[0]
        val py = windpumpPivot[1]
        val pz = windpumpPivot[2]
        if (distance > 1100f || !worldExpansion.isSphereVisible(px, py - 1.5f, pz, 8.0f)) return

        val canvasMat = materials[MatId.CANVAS_COLOR] ?: return
        val vaneMat = materials[MatId.TIMBER_BARN] ?: canvasMat
        val wCos = cos(windpumpYaw)
        val wSin = sin(windpumpYaw)
        val pumpStroke = sin(windpumpRotorAngle * 0.35f)
        val vaneFlutter = (sin(elapsed * 5.8f) * 0.018f + sin(elapsed * 9.3f + 1.2f) * 0.010f) *
            weather.windMult.coerceIn(0.5f, 2.8f) + (-windpumpYawVel * 0.08f).coerceIn(-0.12f, 0.12f)

        GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
        GLES20.glUniform3f(uActorPos, px, py, pz)
        GLES20.glUniform2f(uActorRot, wCos, wSin)
        GLES20.glUniform4f(uActorAnim, windpumpRotorAngle, pumpStroke, vaneFlutter, 14.0f)
        GLES20.glUniform4f(uActorLook, 0f, 0f, 0f, 0f)

        // Pass 1: Cast-iron swivel head, bevel gearbox, 18-blade galvanized rotor wheel, brass spinner & pump rod
        if (windpumpMetalVbo != 0 && windpumpMetalVertCount > 0) {
            GLES20.glUniform1f(uIsGround, -9f)
            bindMaterial(canvasMat)
            bindMainVboPointers(windpumpMetalVbo)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, windpumpMetalVertCount)
        }
        // Pass 2: Painted weathered barn-red timber tail rudder vane pointing downwind
        if (windpumpVaneVbo != 0 && windpumpVaneVertCount > 0) {
            GLES20.glUniform1f(uIsGround, 0f)
            bindMaterial(vaneMat)
            bindMainVboPointers(windpumpVaneVbo)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, windpumpVaneVertCount)
        }

        // Restore neutral actor uniforms for subsequent passes
        GLES20.glUniform1f(uIsGround, 0f)
        GLES20.glUniform3f(uActorPos, 0f, 0f, 0f)
        GLES20.glUniform2f(uActorRot, 1f, 0f)
        GLES20.glUniform4f(uActorAnim, 0f, 0f, 0f, 0f)
    }

    private fun renderLivingCows(dt: Float, canvasMat: MaterialGl) {
        val cowHideMat = worldExpansion.getCowHideMat() ?: canvasMat
        cowSim.stepAndCull(dt, worldExpansion)
        val count = cowSim.visCount
        if (count <= 0) return

        val breeds = cowSim.visBreedOrd
        val cX = cowSim.visX; val cY = cowSim.visY; val cZ = cowSim.visZ
        val cCos = cowSim.visCos; val cSin = cowSim.visSin
        val cSc = cowSim.visScale
        val cGait = cowSim.visGait; val cWalk = cowSim.visWalk; val cDip = cowSim.visNeckDip
        val cYaw = cowSim.visHeadYaw; val cLie = cowSim.visLie
        val cBreath = cowSim.visBreath; val cTail = cowSim.visTailEar
        val tR = cowSim.visTintR; val tG = cowSim.visTintG; val tB = cowSim.visTintB

        // Pass 0: Soft gliding afternoon contact shadows beneath every walking, grazing & resting cow
        if (cowShadowVbo != 0 && distance < 320f) {
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            GLES20.glDepthMask(false)
            GLES20.glUniform1f(uIsGround, -6f)
            GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
            GLES20.glUniform4f(uActorAnim, 0f, 0f, 0f, 0f)
            GLES20.glUniform4f(uActorLook, 0f, 0f, 0f, 0f)
            bindMainVboPointers(cowShadowVbo)
            for (k in 0 until count) {
                val sc = cSc[k]
                GLES20.glUniform3f(uActorPos, cX[k] + 0.14f * sc, cY[k], cZ[k] + 0.11f * sc)
                GLES20.glUniform2f(uActorRot, cCos[k] * sc, cSin[k] * sc)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)
            }
            GLES20.glDepthMask(true)
            GLES20.glDisable(GLES20.GL_BLEND)
        }

        // Pass 1: Short-haired velvety bovine hide (uIsGround = -10.0) with Sobel hair-grain PBR & sunlit sheen!
        GLES20.glUniform1f(uIsGround, -10f)
        bindMaterial(cowHideMat)
        var lastHideBreed = -1
        for (k in 0 until count) {
            val bIdx = breeds[k]
            val vCount = cowHideVertCounts[bIdx]
            if (vCount <= 0) continue
            if (bIdx != lastHideBreed) {
                bindMainVboPointers(cowHideVbos[bIdx])
                lastHideBreed = bIdx
            }
            GLES20.glUniform3f(uActorTint, tR[k], tG[k], tB[k])
            GLES20.glUniform3f(uActorPos, cX[k], cY[k], cZ[k])
            GLES20.glUniform2f(uActorRot, cCos[k], cSin[k])
            GLES20.glUniform4f(uActorAnim, cGait[k], cWalk[k], cDip[k], 10.0f + cSc[k])
            GLES20.glUniform4f(uActorLook, cYaw[k], cLie[k], cBreath[k], cTail[k])
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vCount)
        }

        // Pass 2: Wet glossy rhinarium muzzle, liquid dark eyes + catchlights, curved keratin horns, split hooves & teats!
        GLES20.glUniform1f(uIsGround, -9f)
        bindMaterial(canvasMat)
        var lastDetBreed = -1
        for (k in 0 until count) {
            val bIdx = breeds[k]
            val vCount = cowDetailVertCounts[bIdx]
            if (vCount <= 0) continue
            if (bIdx != lastDetBreed) {
                bindMainVboPointers(cowDetailVbos[bIdx])
                lastDetBreed = bIdx
            }
            GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
            GLES20.glUniform3f(uActorPos, cX[k], cY[k], cZ[k])
            GLES20.glUniform2f(uActorRot, cCos[k], cSin[k])
            GLES20.glUniform4f(uActorAnim, cGait[k], cWalk[k], cDip[k], 10.0f + cSc[k])
            GLES20.glUniform4f(uActorLook, cYaw[k], cLie[k], cBreath[k], cTail[k])
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vCount)
        }
        GLES20.glUniform1f(uIsGround, 0f)
    }

    private fun uploadLivingChickenMeshes(unitMeshes: Array<ChickenUnitMesh>) {
        val n = unitMeshes.size
        chickenFeatherVbos = IntArray(n)
        chickenFeatherVertCounts = IntArray(n)
        chickenDetailVbos = IntArray(n)
        chickenDetailVertCounts = IntArray(n)
        for (i in 0 until n) {
            val um = unitMeshes[i]
            if (um.featherVerts.isNotEmpty()) {
                chickenFeatherVbos[i] = uploadFloatBuffer(um.featherVerts)
                chickenFeatherVertCounts[i] = um.featherVerts.size / 11
            }
            if (um.detailVerts.isNotEmpty()) {
                chickenDetailVbos[i] = uploadFloatBuffer(um.detailVerts)
                chickenDetailVertCounts[i] = um.detailVerts.size / 11
            }
        }
        // Soft round feathered ground shadow quad calibrated to poultry stance
        val sx = 0.28f; val sz = 0.34f; val sy = 0.032f
        chickenShadowVbo = uploadFloatBuffer(
            floatArrayOf(
                -sx, sy, -sz, 0f, 1f, 0f, 0f, 0f, 1f, 1f, 1f,
                -sx, sy,  sz, 0f, 1f, 0f, 0f, 1f, 1f, 1f, 1f,
                 sx, sy,  sz, 0f, 1f, 0f, 1f, 1f, 1f, 1f, 1f,
                -sx, sy, -sz, 0f, 1f, 0f, 0f, 0f, 1f, 1f, 1f,
                 sx, sy,  sz, 0f, 1f, 0f, 1f, 1f, 1f, 1f, 1f,
                 sx, sy, -sz, 0f, 1f, 0f, 1f, 0f, 1f, 1f, 1f
            )
        )
        chickenMeshesUploaded = true
    }

    private fun renderLivingChickens(dt: Float, canvasMat: MaterialGl) {
        chickenSim.stepAndCull(dt, worldExpansion)
        val count = chickenSim.visCount
        if (count <= 0) return

        val breeds = chickenSim.visBreedOrd
        val cX = chickenSim.visX; val cY = chickenSim.visY; val cZ = chickenSim.visZ
        val cCos = chickenSim.visCos; val cSin = chickenSim.visSin
        val cSc = chickenSim.visScale
        val cGait = chickenSim.visGait; val cWalk = chickenSim.visWalk; val cPeck = chickenSim.visPeck
        val cYaw = chickenSim.visHeadYaw; val cFlap = chickenSim.visWingFlap
        val cSit = chickenSim.visSit; val cTail = chickenSim.visTailPhase
        val tR = chickenSim.visTintR; val tG = chickenSim.visTintG; val tB = chickenSim.visTintB

        // Pass 0: Soft gliding contact shadows beneath every walking, pecking & nesting bird
        if (chickenShadowVbo != 0 && distance < 260f) {
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            GLES20.glDepthMask(false)
            GLES20.glUniform1f(uIsGround, -6f)
            GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
            GLES20.glUniform4f(uActorAnim, 0f, 0f, 0f, 0f)
            GLES20.glUniform4f(uActorLook, 0f, 0f, 0f, 0f)
            bindMainVboPointers(chickenShadowVbo)
            for (k in 0 until count) {
                val sc = cSc[k]
                GLES20.glUniform3f(uActorPos, cX[k] + 0.06f * sc, cY[k], cZ[k] + 0.05f * sc)
                GLES20.glUniform2f(uActorRot, cCos[k] * sc, cSin[k] * sc)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)
            }
            GLES20.glDepthMask(true)
            GLES20.glDisable(GLES20.GL_BLEND)
        }

        // Pass 1: Soft sunlit avian plumage (torso, wings, fanned tail / sickle plumes, feathered neck & head)
        GLES20.glUniform1f(uIsGround, -9f)
        bindMaterial(canvasMat)
        var lastFeatherBreed = -1
        for (k in 0 until count) {
            val bIdx = breeds[k]
            val vCount = chickenFeatherVertCounts[bIdx]
            if (vCount <= 0) continue
            if (bIdx != lastFeatherBreed) {
                bindMainVboPointers(chickenFeatherVbos[bIdx])
                lastFeatherBreed = bIdx
            }
            GLES20.glUniform3f(uActorTint, tR[k], tG[k], tB[k])
            GLES20.glUniform3f(uActorPos, cX[k], cY[k], cZ[k])
            GLES20.glUniform2f(uActorRot, cCos[k], cSin[k])
            GLES20.glUniform4f(uActorAnim, cGait[k], cWalk[k], cPeck[k], 16.0f + cSc[k])
            GLES20.glUniform4f(uActorLook, cYaw[k], cFlap[k], cSit[k], cTail[k])
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vCount)
        }

        // Pass 2: Bright scarlet serrated combs & wattles, curved golden beaks, glossy dark eyes & scaled 3-toed legs
        var lastDetBreed = -1
        for (k in 0 until count) {
            val bIdx = breeds[k]
            val vCount = chickenDetailVertCounts[bIdx]
            if (vCount <= 0) continue
            if (bIdx != lastDetBreed) {
                bindMainVboPointers(chickenDetailVbos[bIdx])
                lastDetBreed = bIdx
            }
            GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
            GLES20.glUniform3f(uActorPos, cX[k], cY[k], cZ[k])
            GLES20.glUniform2f(uActorRot, cCos[k], cSin[k])
            GLES20.glUniform4f(uActorAnim, cGait[k], cWalk[k], cPeck[k], 16.0f + cSc[k])
            GLES20.glUniform4f(uActorLook, cYaw[k], cFlap[k], cSit[k], cTail[k])
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vCount)
        }
        GLES20.glUniform1f(uIsGround, 0f)
    }

    private fun renderMovingCarriages(dt: Float, canvasMat: MaterialGl) {
        if (carriageWheelsVertCount <= 0 || horseCoatVertCount <= 0) return
        carriageSim.stepAndCull(dt, worldExpansion)
        val count = carriageSim.visCount
        if (count <= 0) return

        val timberDark = materials[MatId.TIMBER_DARK] ?: canvasMat
        val timberBarn = materials[MatId.TIMBER_BARN] ?: canvasMat

        val isCoach = carriageSim.visStagecoach
        val livR = carriageSim.visLiveryR; val livG = carriageSim.visLiveryG; val livB = carriageSim.visLiveryB
        val horR = carriageSim.visHorseR; val horG = carriageSim.visHorseG; val horB = carriageSim.visHorseB

        val cX = carriageSim.visCarriageX; val cZ = carriageSim.visCarriageZ
        val cCos = carriageSim.visCarriageCos; val cSin = carriageSim.visCarriageSin
        val fwAng = carriageSim.visFrontWheelAng; val rwAng = carriageSim.visRearWheelAng
        val fSteer = carriageSim.visFrontSteer
        val sHeave = carriageSim.visSuspHeave; val sPitch = carriageSim.visSuspPitch; val sRoll = carriageSim.visSuspRoll
        val cHead = carriageSim.visCoachHeadYaw

        val hX = carriageSim.visHorseX; val hZ = carriageSim.visHorseZ
        val hCos = carriageSim.visHorseCos; val hSin = carriageSim.visHorseSin
        val hGait = carriageSim.visHorseGait; val hTrot = carriageSim.visHorseTrot
        val hBreath = carriageSim.visHorseBreath; val hYaw = carriageSim.visHorseHeadYaw
        val hTail = carriageSim.visHorseTail; val hNod = carriageSim.visHorseNod; val hWait = carriageSim.visHorseWait

        // Pass 0: Feathered directional ground contact shadows anchoring every carriage & horse on the dirt road
        if (carriageShadowVbo != 0 && horseShadowVbo != 0 && distance < 320f) {
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            GLES20.glDepthMask(false)
            GLES20.glUniform1f(uIsGround, -6f)
            GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
            GLES20.glUniform4f(uActorAnim, 0f, 0f, 0f, 0f)
            GLES20.glUniform4f(uActorLook, 0f, 0f, 0f, 0f)

            bindMainVboPointers(carriageShadowVbo)
            for (k in 0 until count) {
                GLES20.glUniform3f(uActorPos, cX[k] + 0.14f, 0f, cZ[k] + 0.11f)
                GLES20.glUniform2f(uActorRot, cCos[k], cSin[k])
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)
            }
            bindMainVboPointers(horseShadowVbo)
            for (k in 0 until count) {
                GLES20.glUniform3f(uActorPos, hX[k] + 0.10f, 0f, hZ[k] + 0.08f)
                GLES20.glUniform2f(uActorRot, hCos[k], hSin[k])
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)
            }
            GLES20.glDepthMask(true)
            GLES20.glDisable(GLES20.GL_BLEND)
        }

        GLES20.glUniform1f(uIsGround, 0f)

        // Pass 1: Rotating spoked carriage wheels with front Ackerman steering (mode 4.0)
        bindMaterial(timberDark)
        GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
        GLES20.glUniform4f(uActorLook, 0f, 0f, 0f, 0f)
        bindMainVboPointers(carriageWheelsVbo)
        for (k in 0 until count) {
            GLES20.glUniform3f(uActorPos, cX[k], 0f, cZ[k])
            GLES20.glUniform2f(uActorRot, cCos[k], cSin[k])
            GLES20.glUniform4f(uActorAnim, fwAng[k], rwAng[k], fSteer[k], 4.0f)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, carriageWheelsVertCount)
        }

        // Pass 2: Stagecoach dark-timber chassis, springs, gallery & coachman coat (mode 5.0)
        bindMainVboPointers(coachWoodVbo)
        for (k in 0 until count) {
            if (!isCoach[k]) continue
            GLES20.glUniform3f(uActorPos, cX[k], 0f, cZ[k])
            GLES20.glUniform2f(uActorRot, cCos[k], cSin[k])
            GLES20.glUniform4f(uActorAnim, sHeave[k], sPitch[k], sRoll[k], 5.0f)
            GLES20.glUniform4f(uActorLook, cHead[k], 0f, 0f, 0f)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, coachWoodVertCount)
        }

        // Pass 3: Covered merchant wagon oak bed, cargo barrels/crates & wagoner coat (mode 5.0)
        bindMaterial(timberBarn)
        bindMainVboPointers(wagonWoodVbo)
        for (k in 0 until count) {
            if (isCoach[k]) continue
            GLES20.glUniform3f(uActorPos, cX[k], 0f, cZ[k])
            GLES20.glUniform2f(uActorRot, cCos[k], cSin[k])
            GLES20.glUniform4f(uActorAnim, sHeave[k], sPitch[k], sRoll[k], 5.0f)
            GLES20.glUniform4f(uActorLook, cHead[k], 0f, 0f, 0f)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, wagonWoodVertCount)
        }

        // Pass 4: Tinted stagecoach painted liveries & covered wagon arched canvas hoods (mode 5.0)
        bindMaterial(canvasMat)
        GLES20.glUniform4f(uActorLook, 0f, 0f, 0f, 0f)
        bindMainVboPointers(coachLiveryVbo)
        for (k in 0 until count) {
            if (!isCoach[k]) continue
            GLES20.glUniform3f(uActorTint, livR[k], livG[k], livB[k])
            GLES20.glUniform3f(uActorPos, cX[k], 0f, cZ[k])
            GLES20.glUniform2f(uActorRot, cCos[k], cSin[k])
            GLES20.glUniform4f(uActorAnim, sHeave[k], sPitch[k], sRoll[k], 5.0f)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, coachLiveryVertCount)
        }
        bindMainVboPointers(wagonCanvasVbo)
        for (k in 0 until count) {
            if (isCoach[k]) continue
            GLES20.glUniform3f(uActorTint, livR[k], livG[k], livB[k])
            GLES20.glUniform3f(uActorPos, cX[k], 0f, cZ[k])
            GLES20.glUniform2f(uActorRot, cCos[k], cSin[k])
            GLES20.glUniform4f(uActorAnim, sHeave[k], sPitch[k], sRoll[k], 5.0f)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, wagonCanvasVertCount)
        }

        // Pass 5: Untinted brass trim, glowing amber lanterns, glass windows, trunks & coachman faces/reins (mode 5.0)
        GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
        bindMainVboPointers(coachTrimVbo)
        for (k in 0 until count) {
            if (!isCoach[k]) continue
            GLES20.glUniform3f(uActorPos, cX[k], 0f, cZ[k])
            GLES20.glUniform2f(uActorRot, cCos[k], cSin[k])
            GLES20.glUniform4f(uActorAnim, sHeave[k], sPitch[k], sRoll[k], 5.0f)
            GLES20.glUniform4f(uActorLook, cHead[k], 0f, 0f, 0f)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, coachTrimVertCount)
        }
        bindMainVboPointers(wagonTrimVbo)
        for (k in 0 until count) {
            if (isCoach[k]) continue
            GLES20.glUniform3f(uActorPos, cX[k], 0f, cZ[k])
            GLES20.glUniform2f(uActorRot, cCos[k], cSin[k])
            GLES20.glUniform4f(uActorAnim, sHeave[k], sPitch[k], sRoll[k], 5.0f)
            GLES20.glUniform4f(uActorLook, cHead[k], 0f, 0f, 0f)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, wagonTrimVertCount)
        }

        // Pass 6: Articulated anatomical carriage horses with glossy satin coat shading (uIsGround = -9.0, mode 6.0)
        GLES20.glUniform1f(uIsGround, -9f)
        bindMainVboPointers(horseCoatVbo)
        for (k in 0 until count) {
            GLES20.glUniform3f(uActorTint, horR[k], horG[k], horB[k])
            GLES20.glUniform3f(uActorPos, hX[k], 0f, hZ[k])
            GLES20.glUniform2f(uActorRot, hCos[k], hSin[k])
            GLES20.glUniform4f(uActorAnim, hGait[k], hTrot[k], hBreath[k], 6.0f)
            GLES20.glUniform4f(uActorLook, hYaw[k], hTail[k], hNod[k], hWait[k])
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, horseCoatVertCount)
        }
        GLES20.glUniform1f(uIsGround, 0f)

        // Pass 7: Horse mane, sweeping tail, shod hooves, brass-fitted harness & curved shafts (mode 6.0)
        bindMaterial(timberDark)
        GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
        bindMainVboPointers(horseTackVbo)
        for (k in 0 until count) {
            GLES20.glUniform3f(uActorPos, hX[k], 0f, hZ[k])
            GLES20.glUniform2f(uActorRot, hCos[k], hSin[k])
            GLES20.glUniform4f(uActorAnim, hGait[k], hTrot[k], hBreath[k], 6.0f)
            GLES20.glUniform4f(uActorLook, hYaw[k], hTail[k], hNod[k], hWait[k])
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, horseTackVertCount)
        }
    }

    private fun renderChimneySmoke(dt: Float, weather: WeatherState) {
        if (smokeUnitVertCount <= 0 || smokePuffs.isEmpty()) return
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glDepthMask(false)

        GLES20.glUseProgram(smokeProgram)
        GLES20.glUniformMatrix4fv(uSmokeVp, 1, false, vpMat, 0)
        GLES20.glUniform4f(uSmokeWeatherA, weather.overcast, weather.wetness, weather.snowAccum, weather.fogBoost)

        val stride = 11 * 4
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, smokeUnitVbo)
        GLES20.glEnableVertexAttribArray(aSmokePos)
        GLES20.glVertexAttribPointer(aSmokePos, 3, GLES20.GL_FLOAT, false, stride, 0)
        GLES20.glEnableVertexAttribArray(aSmokeNorm)
        GLES20.glVertexAttribPointer(aSmokeNorm, 3, GLES20.GL_FLOAT, false, stride, 3 * 4)

        val driftMult = weather.windMult.coerceIn(0.7f, 2.6f)
        val windDrift = 2.60f * driftMult
        for (i in smokePuffs.indices) {
            val p = smokePuffs[i]
            p.age = (p.age + dt * p.speed * (1f + (driftMult - 1f) * 0.35f)) % 1.0f
            val sx = p.origin.x + p.age * weather.windDirX * windDrift
            val sy = p.origin.y + p.age * (4.5f / (1f + (driftMult - 1f) * 0.25f))
            val sz = p.origin.z + p.age * weather.windDirZ * windDrift
            val sc = 0.55f + p.age * 2.15f
            if (!worldExpansion.isSphereVisible(sx, sy, sz, sc * 1.35f)) continue
            val fade = sin(p.age * PI.toFloat()).coerceIn(0f, 1f) * 0.30f * (1f - weather.rainIntensity * 0.35f)
            GLES20.glUniform3f(uSmokePos, sx, sy, sz)
            GLES20.glUniform3f(uSmokeScale, sc, sc * 0.82f, sc)
            GLES20.glUniform1f(uSmokeAlpha, fade)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, smokeUnitVertCount)
        }

        GLES20.glDisableVertexAttribArray(aSmokePos)
        GLES20.glDisableVertexAttribArray(aSmokeNorm)
        GLES20.glDepthMask(true)
    }

    private fun renderSkyDome(
        camX: Float, camY: Float, camZ: Float,
        depthTest: Boolean,
        elapsed: Float,
        weather: WeatherState
    ) {
        var fx = targetX - camX; var fy = targetY - camY; var fz = targetZ - camZ
        val fl = max(1e-5f, sqrt(fx * fx + fy * fy + fz * fz))
        fx /= fl; fy /= fl; fz /= fl

        var rx = -fz; var rz = fx
        val rl = max(1e-5f, sqrt(rx * rx + rz * rz))
        rx /= rl; rz /= rl

        val ux = -rz * fy
        val uy = rz * fx - rx * fz
        val uz = rx * fy

        if (depthTest) {
            GLES20.glEnable(GLES20.GL_DEPTH_TEST)
            GLES20.glDepthFunc(GLES20.GL_LEQUAL)
        } else {
            GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        }
        GLES20.glDepthMask(false)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        GLES20.glDisable(GLES20.GL_BLEND)

        GLES20.glUseProgram(skyProgram)
        GLES20.glUniform3f(uSkyForward, fx, fy, fz)
        GLES20.glUniform3f(uSkyRight, rx, 0f, rz)
        GLES20.glUniform3f(uSkyUp, ux, uy, uz)
        GLES20.glUniform1f(uSkyAspect, viewWidth.toFloat() / viewHeight.toFloat())
        GLES20.glUniform1f(uSkyTanHalfFov, TAN_HALF_FOV)
        GLES20.glUniform1f(uSkyTime, elapsed)
        GLES20.glUniform4f(uSkyWeatherA, weather.overcast, weather.wetness, weather.snowAccum, weather.fogBoost)
        GLES20.glUniform4f(uSkyWeatherB, weather.lightningFlash, weather.windMult, weather.rainIntensity, weather.snowIntensity)

        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, skyQuadVbo)
        GLES20.glEnableVertexAttribArray(aSkyPos)
        GLES20.glVertexAttribPointer(aSkyPos, 2, GLES20.GL_FLOAT, false, 2 * 4, 0)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)
        GLES20.glDisableVertexAttribArray(aSkyPos)
        if (depthTest) {
            GLES20.glDepthFunc(GLES20.GL_LESS)
        }
        GLES20.glDepthMask(true)
    }

    private fun bindMaterial(mat: MaterialGl) {
        GLES20.glUniform1f(uBump, mat.bumpStrength)
        GLES20.glUniform1f(uMetal, mat.metalness)
        GLES20.glUniform1f(uTranslucency, mat.translucency)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, mat.diffuseTex)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, mat.bumpRoughTex)
    }

    private fun enableMainAttribs() {
        GLES20.glEnableVertexAttribArray(aPos)
        GLES20.glEnableVertexAttribArray(aNorm)
        GLES20.glEnableVertexAttribArray(aUv)
        GLES20.glEnableVertexAttribArray(aCol)
    }

    private fun bindMainVboPointers(vboId: Int) {
        val stride = 11 * 4
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vboId)
        GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, stride, 0)
        GLES20.glVertexAttribPointer(aNorm, 3, GLES20.GL_FLOAT, false, stride, 3 * 4)
        GLES20.glVertexAttribPointer(aUv, 2, GLES20.GL_FLOAT, false, stride, 6 * 4)
        GLES20.glVertexAttribPointer(aCol, 3, GLES20.GL_FLOAT, false, stride, 8 * 4)
    }

    private fun disableMainAttribs() {
        GLES20.glDisableVertexAttribArray(aPos)
        GLES20.glDisableVertexAttribArray(aNorm)
        GLES20.glDisableVertexAttribArray(aUv)
        GLES20.glDisableVertexAttribArray(aCol)
    }

    private fun renderShadowPass() {
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, shadowFbo)
        GLES20.glViewport(0, 0, shadowSize, shadowSize)
        GLES20.glClearColor(1f, 1f, 1f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_CULL_FACE)

        GLES20.glUseProgram(shadowProgram)
        GLES20.glUniformMatrix4fv(uShadowLightVp, 1, false, lightVpMat, 0)
        GLES20.glEnableVertexAttribArray(aShadowPos)

        for (i in staticBatches.indices) {
            val batch = staticBatches[i]
            if (
                batch.mat == MatId.GROUND ||
                batch.mat == MatId.GROUND_DETAIL ||
                batch.mat == MatId.DIRT_ROAD ||
                batch.mat == MatId.DIRT_JUNCTION ||
                batch.mat == MatId.WHEAT_BED ||
                batch.mat == MatId.WHEAT_BLADES ||
                batch.mat == MatId.CROP_SOIL ||
                batch.mat == MatId.CROP_PLANTS ||
                batch.mat == MatId.PASTURE_GROUND ||
                batch.mat == MatId.PASTURE_GRASS ||
                batch.mat == MatId.TREE_LEAVES
            ) continue
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, batch.vboId)
            GLES20.glVertexAttribPointer(aShadowPos, 3, GLES20.GL_FLOAT, false, 11 * 4, 0)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, batch.vertexCount)
        }
        GLES20.glDisableVertexAttribArray(aShadowPos)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        GLES20.glClearColor(0.79f, 0.83f, 0.86f, 1f)

        // Static shadow map is baked once into shadowColorTex: free the 8MB depth renderbuffer & FBO immediately!
        if (shadowDepthRb != 0) {
            val rbs = intArrayOf(shadowDepthRb)
            GLES20.glDeleteRenderbuffers(1, rbs, 0)
            shadowDepthRb = 0
        }
        if (shadowFbo != 0) {
            val fbos = intArrayOf(shadowFbo)
            GLES20.glDeleteFramebuffers(1, fbos, 0)
            shadowFbo = 0
        }
    }

    private fun computeLightMatrix() {
        val lightView = FloatArray(16)
        val lightProj = FloatArray(16)
        // Warm golden afternoon sunlight from upper-left (-78, 86, -66)
        Matrix.setLookAtM(lightView, 0, -78f, 86f, -66f, 0f, 0f, 0f, 0f, 1f, 0f)
        Matrix.orthoM(lightProj, 0, -78f, 78f, -78f, 78f, 20f, 260f)
        Matrix.multiplyMM(lightVpMat, 0, lightProj, 0, lightView, 0)
    }

    private fun initShadowFbo() {
        val fbos = IntArray(1); GLES20.glGenFramebuffers(1, fbos, 0); shadowFbo = fbos[0]
        val texs = IntArray(1); GLES20.glGenTextures(1, texs, 0); shadowColorTex = texs[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, shadowColorTex)
        GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, shadowSize, shadowSize, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_NEAREST)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_NEAREST)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)

        val rbs = IntArray(1); GLES20.glGenRenderbuffers(1, rbs, 0); shadowDepthRb = rbs[0]
        GLES20.glBindRenderbuffer(GLES20.GL_RENDERBUFFER, shadowDepthRb)
        GLES20.glRenderbufferStorage(GLES20.GL_RENDERBUFFER, GLES20.GL_DEPTH_COMPONENT16, shadowSize, shadowSize)

        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, shadowFbo)
        GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, shadowColorTex, 0)
        GLES20.glFramebufferRenderbuffer(GLES20.GL_FRAMEBUFFER, GLES20.GL_DEPTH_ATTACHMENT, GLES20.GL_RENDERBUFFER, shadowDepthRb)
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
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

    companion object {
        private const val MIN_DISTANCE = 20f
        private const val MAX_DISTANCE = 42000f
        private const val FOV_DEG = 36f
        private val TAN_HALF_FOV = tan((FOV_DEG * 0.5 * PI / 180.0)).toFloat()

        // Early app-launch parallel prewarmer: starts BOTH village & 10,000x world builds in MainActivity.onCreate()
        // at full foreground priority (no THREAD_PRIORITY_BACKGROUND throttling!) before Compose/EGL finish.
        private val prewarmLock = Any()
        @Volatile private var prewarmVillageData: PreparedVillage? = null
        @Volatile private var prewarmWorldData: WorldExpansionData? = null
        @Volatile private var prewarmVillageBuilding = false
        @Volatile private var prewarmWorldBuilding = false

        fun prewarm(context: Context) {
            val appCtx = context.applicationContext
            prewarmVillage(appCtx)
            prewarmWorld(appCtx)
        }

        private fun prewarmVillage(appCtx: Context) {
            synchronized(prewarmLock) {
                if (prewarmVillageData != null || prewarmVillageBuilding) return
                prewarmVillageBuilding = true
            }
            Thread({
                Process.setThreadPriority(Process.THREAD_PRIORITY_MORE_FAVORABLE)
                try {
                    var builtVillage: VillageMeshData? = null
                    var meshErr: Throwable? = null
                    val meshThread = Thread({
                        Process.setThreadPriority(Process.THREAD_PRIORITY_MORE_FAVORABLE)
                        try {
                            builtVillage = AnnoVillageBuilder().buildVillage()
                        } catch (t: Throwable) {
                            meshErr = t
                        }
                    }, "AnnoVillageMeshWorker").apply {
                        isDaemon = true
                        start()
                    }
                    val bitmaps = AnnoVillageTextures.generateAllBitmaps(appCtx.resources)
                    meshThread.join()
                    val err = meshErr
                    if (err != null) throw err
                    val village = builtVillage ?: AnnoVillageBuilder().buildVillage()
                    synchronized(prewarmLock) {
                        prewarmVillageData = PreparedVillage(village, bitmaps)
                    }
                } catch (t: Throwable) {
                    android.util.Log.e("AnnoGlRenderer", "Village build failed", t)
                } finally {
                    synchronized(prewarmLock) {
                        prewarmVillageBuilding = false
                    }
                }
            }, "AnnoVillageBuilder").apply {
                isDaemon = true
                start()
            }
        }

        private fun prewarmWorld(appCtx: Context) {
            synchronized(prewarmLock) {
                if (prewarmWorldData != null || prewarmWorldBuilding) return
                prewarmWorldBuilding = true
            }
            Thread({
                Process.setThreadPriority(Process.THREAD_PRIORITY_DEFAULT)
                try {
                    val data = WorldExpansionRenderer.buildWorldData(appCtx.resources)
                    synchronized(prewarmLock) {
                        prewarmWorldData = data
                    }
                } catch (t: Throwable) {
                    android.util.Log.e("AnnoGlRenderer", "World expansion build failed", t)
                } finally {
                    synchronized(prewarmLock) {
                        prewarmWorldBuilding = false
                    }
                }
            }, "WorldExpansionBuilder").apply {
                isDaemon = true
                start()
            }
        }

        private fun claimPrewarmedVillage(): PreparedVillage? = synchronized(prewarmLock) {
            val v = prewarmVillageData
            prewarmVillageData = null
            v
        }

        private fun claimPrewarmedWorld(): WorldExpansionData? = synchronized(prewarmLock) {
            val w = prewarmWorldData
            prewarmWorldData = null
            w
        }

        private const val SKY_VS = """
            attribute vec2 aPos2;
            varying vec2 vNdc;
            void main() {
                vNdc = aPos2;
                gl_Position = vec4(aPos2, 0.999999, 1.0);
            }
        """

        private const val SKY_FS = """
            precision highp float;
            uniform vec3 uCamForward;
            uniform vec3 uCamRight;
            uniform vec3 uCamUp;
            uniform float uAspect;
            uniform float uTanHalfFov;
            uniform float uSkyTime;
            uniform vec4 uWeatherA;
            uniform vec4 uWeatherB;
            varying vec2 vNdc;

            vec3 acesFilm(vec3 x) {
                return clamp((x * (2.51 * x + 0.03)) / (x * (2.43 * x + 0.59) + 0.14), 0.0, 1.0);
            }

            float cloudHash(vec2 p) {
                return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453);
            }

            float cloudNoise(vec2 p) {
                vec2 i = floor(p);
                vec2 f = fract(p);
                vec2 u = f * f * (3.0 - 2.0 * f);
                float a = cloudHash(i);
                float b = cloudHash(i + vec2(1.0, 0.0));
                float c = cloudHash(i + vec2(0.0, 1.0));
                float d = cloudHash(i + vec2(1.0, 1.0));
                return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);
            }

            float cloudFbm(vec2 p) {
                float v = 0.0;
                float a = 0.52;
                mat2 m = mat2(0.80, -0.60, 0.60, 0.80);
                v += a * cloudNoise(p); p = m * p * 2.04; a *= 0.50;
                v += a * cloudNoise(p); p = m * p * 2.06; a *= 0.50;
                v += a * cloudNoise(p);
                return v;
            }

            void main() {
                vec3 dir = normalize(
                    uCamForward +
                    uCamRight * (vNdc.x * uAspect * uTanHalfFov) +
                    uCamUp * (vNdc.y * uTanHalfFov)
                );
                float h = clamp(dir.y, 0.0, 1.0);
                float wOvercast = uWeatherA.x;
                float wFogBoost = uWeatherA.w;
                float wFlash = uWeatherB.x;
                float wWind = uWeatherB.y;
                float wRain = uWeatherB.z;
                float wSnowFall = uWeatherB.w;

                vec3 zenith = vec3(0.16, 0.29, 0.49);
                vec3 midSky = vec3(0.38, 0.48, 0.58);
                vec3 horizon = vec3(0.62, 0.60, 0.52);

                if (max(wOvercast, max(wFogBoost, wFlash)) > 0.001) {
                    vec3 weatherHorizon = mix(vec3(0.64, 0.68, 0.72), vec3(0.34, 0.39, 0.46), clamp(wRain * 1.15, 0.0, 1.0));
                    weatherHorizon = mix(weatherHorizon, vec3(0.70, 0.75, 0.82), clamp(wSnowFall * 1.15, 0.0, 1.0));
                    vec3 weatherZenith = mix(vec3(0.36, 0.42, 0.50), vec3(0.14, 0.17, 0.22), clamp(wRain * 1.15, 0.0, 1.0));
                    weatherZenith = mix(weatherZenith, vec3(0.42, 0.48, 0.58), clamp(wSnowFall * 1.15, 0.0, 1.0));
                    vec3 weatherMid = mix(weatherHorizon, weatherZenith, 0.48);

                    float skyT = clamp(max(wOvercast, wFogBoost * 0.85), 0.0, 1.0);
                    zenith = mix(zenith, weatherZenith, skyT);
                    midSky = mix(midSky, weatherMid, skyT);
                    horizon = mix(horizon, weatherHorizon, clamp(max(wOvercast, wFogBoost), 0.0, 1.0));
                }

                vec3 sky = mix(horizon, midSky, smoothstep(0.0, 0.22, h));
                sky = mix(sky, zenith, smoothstep(0.18, 0.72, h));

                // Warm afternoon Mie solar scattering aligned to key sun (-78, 86, -66)
                vec3 sunDir = vec3(-0.5831, 0.6429, -0.4934);
                float sunAmt = max(dot(dir, sunDir), 0.0);
                float s2 = sunAmt * sunAmt;
                float s4 = s2 * s2;
                float s6 = s4 * s2;
                float s8 = s4 * s4;
                float s16 = s8 * s8;
                float s32 = s16 * s16;
                float s96 = s32 * s32 * s32;
                float sunVis = 1.0 - wOvercast * 0.88;
                sky += vec3(0.42, 0.34, 0.20) * s6 * sunVis;
                sky += vec3(0.95, 0.85, 0.62) * s96 * (sunVis * sunVis);

                // Volumetric scrolling cloud canopy & storm lightning underbelly glow
                if (wOvercast > 0.01 && dir.y > 0.01) {
                    vec2 domeUv = dir.xz / (dir.y + 0.26);
                    vec2 drift = vec2(uSkyTime * 0.022 * wWind, uSkyTime * 0.011 * wWind);
                    float c1 = cloudFbm(domeUv * 1.35 + drift);
                    float c2 = cloudFbm(domeUv * 2.85 - drift * 1.35 + vec2(4.2, 1.7));
                    float cloudDensity = smoothstep(0.28, 0.78, c1 * 0.68 + c2 * 0.32);
                    float domeFade = smoothstep(0.01, 0.22, dir.y);
                    vec3 cloudBase = mix(vec3(0.58, 0.62, 0.68), vec3(0.18, 0.21, 0.26), clamp(wRain * 1.1, 0.0, 1.0));
                    cloudBase = mix(cloudBase, vec3(0.68, 0.73, 0.80), clamp(wSnowFall * 1.1, 0.0, 1.0));
                    vec3 cloudTop = mix(vec3(0.76, 0.80, 0.84), vec3(0.36, 0.40, 0.48), clamp(wRain * 1.1, 0.0, 1.0));
                    cloudTop = mix(cloudTop, vec3(0.84, 0.88, 0.94), clamp(wSnowFall * 1.1, 0.0, 1.0));
                    vec3 cloudCol = mix(cloudBase, cloudTop, smoothstep(0.25, 0.85, c2));
                    // Electric storm cloud underbelly flash
                    cloudCol += vec3(0.62, 0.74, 1.05) * wFlash * (0.45 + 0.55 * cloudDensity);
                    sky = mix(sky, cloudCol, cloudDensity * wOvercast * domeFade * 0.88);
                }

                if (wFlash > 0.001) {
                    sky += vec3(0.36, 0.44, 0.64) * wFlash * (0.35 + 0.65 * h);
                }

                if (dir.y < 0.0) {
                    vec3 belowCol = mix(vec3(0.16, 0.19, 0.11), horizon * 0.65, clamp(max(wOvercast, wFogBoost), 0.0, 1.0));
                    sky = mix(horizon, belowCol, clamp(-dir.y * 2.4, 0.0, 1.0));
                }
                vec3 mapped = acesFilm(sky * 0.96);
                gl_FragColor = vec4(pow(clamp(mapped, 0.0, 1.0), vec3(0.4545)), 1.0);
            }
        """

        private const val SHADOW_VS = """
            attribute vec3 aPos;
            uniform mat4 uLightVP;
            varying float vDepth;
            void main() {
                vec4 clip = uLightVP * vec4(aPos, 1.0);
                gl_Position = clip;
                vDepth = clip.z / clip.w * 0.5 + 0.5;
            }
        """

        private const val SHADOW_FS = """
            precision highp float;
            varying float vDepth;
            vec4 packDepth(float d) {
                vec4 bitShift = vec4(1.0, 256.0, 65536.0, 16777216.0);
                vec4 bitMask = vec4(1.0/256.0, 1.0/256.0, 1.0/256.0, 0.0);
                vec4 comp = fract(d * bitShift);
                comp -= comp.gbaa * bitMask;
                return comp;
            }
            void main() {
                gl_FragColor = packDepth(clamp(vDepth, 0.0, 1.0));
            }
        """

        private const val MAIN_VS = """
            attribute vec3 aPos;
            attribute vec3 aNormal;
            attribute vec2 aUv;
            attribute vec3 aColor;
            uniform mat4 uVP;
            uniform mat4 uLightVP;
            uniform vec3 uActorPos;
            uniform vec2 uActorRot;
            uniform vec3 uActorTint;
            uniform vec4 uActorAnim;
            uniform vec4 uActorLook;
            uniform float uWindTime;
            uniform float uWindStrength;
            uniform vec4 uWeatherB;
            varying vec3 vWorldPos;
            varying vec3 vNormal;
            varying vec2 vUv;
            varying vec3 vColor;
            varying vec4 vLightPos;

            vec3 rotX(vec3 v, float a) {
                float ca = cos(a);
                float sa = sin(a);
                return vec3(v.x, v.y * ca - v.z * sa, v.y * sa + v.z * ca);
            }
            vec3 rotY(vec3 v, float a) {
                float ca = cos(a);
                float sa = sin(a);
                return vec3(v.x * ca + v.z * sa, v.y, -v.x * sa + v.z * ca);
            }
            vec3 rotZ(vec3 v, float a) {
                float ca = cos(a);
                float sa = sin(a);
                return vec3(v.x * ca - v.y * sa, v.x * sa + v.y * ca, v.z);
            }

            void main() {
                vec3 lp = aPos;
                vec3 ln = aNormal;

                // Real-time GPU procedural skeletal articulation for living villagers (1.0=coat, 2.0=head/boots)
                // and grazing sheep (3.0=quadruped legs, neck grazing, chewing, ear flicks & breathing).
                // Preserves exact resting silhouettes while eliminating choppy statue hopping!
                if (uActorAnim.w > 0.5) {
                    if (uActorAnim.w < 2.5) {
                        float phi = uActorAnim.x;
                        float walk = uActorAnim.y;
                        float breathW = sin(uActorAnim.z);
                        float sway = sin(phi);
                        float strideC = cos(phi);
                        float bank = uActorLook.z;
                        // Authentic inverted-pendulum human gait: peak height at mid-stance, gentle dip at stride extension
                        float gaitBounce = (0.5 + 0.5 * cos(phi * 2.0)) * 0.020 * walk;
                        // Natural lateral weight transfer onto the stance foot
                        float hipShiftX = -strideC * 0.011 * walk;
                        vec3 hip = vec3(0.0, 0.32, 0.0);

                        if (uActorAnim.w < 1.5) {
                            // Villager tailored wool coat + articulated left/right swinging sleeves
                            float armMask = (aUv.y < 0.33)
                                ? (smoothstep(0.576, 0.525, lp.y) * smoothstep(0.084, 0.104, abs(lp.x)))
                                : 0.0;

                            if (armMask > 0.001) {
                                float armSide = (lp.x >= 0.0) ? 1.0 : -1.0;
                                // Exact counter-phase arm swing (left arm forward when right leg swings forward)
                                float armPhi = phi + ((armSide > 0.0) ? 3.14159265 : 0.0);
                                vec3 elbowPiv = vec3(armSide * 0.142, 0.415, 0.002);
                                float ebW = smoothstep(0.418, 0.392, lp.y);
                                // Natural forward elbow bend (negative rotX swings forearm forward toward +Z)
                                float elbowFlex = -(0.06 + (0.14 + max(0.0, sin(armPhi)) * 0.44 + max(0.0, cos(armPhi)) * 0.08) * walk);
                                if (ebW > 0.001) {
                                    vec3 eRel = rotX(lp - elbowPiv, elbowFlex * ebW * armMask);
                                    ln = rotX(ln, elbowFlex * ebW * armMask);
                                    lp = elbowPiv + eRel;
                                }
                                vec3 shPiv = vec3(armSide * 0.132, 0.548, 0.0);
                                float shSwing = -sin(armPhi) * 0.46 * walk * armMask;
                                float shOut = armSide * (0.042 * walk + 0.018) * armMask;
                                vec3 sRel = lp - shPiv;
                                sRel = rotZ(sRel, shOut); ln = rotZ(ln, shOut);
                                sRel = rotX(sRel, shSwing); ln = rotX(ln, shSwing);
                                lp = shPiv + sRel;
                            } else {
                                // Coat skirt stride billowing & subtle chest breathing
                                float hemMask = clamp((0.36 - lp.y) / 0.16, 0.0, 1.0);
                                float sideBias = clamp(lp.x / 0.14, -1.0, 1.0);
                                lp.z += sideBias * sway * 0.036 * walk * hemMask;
                                lp.x += sideBias * abs(sway) * 0.009 * walk * hemMask;

                                float chDy = (lp.y - 0.49) / 0.10;
                                float chestMask = exp(-chDy * chDy);
                                lp.xz *= (1.0 + breathW * 0.017 * chestMask);
                            }

                            float hT = mix(clamp((lp.y - 0.21) / 0.37, 0.0, 1.0), 0.92, armMask);
                            // True counter-rotation: shoulders twist opposite to hips/pelvis!
                            float torsoYaw = sway * 0.15 * walk * smoothstep(0.10, 0.88, hT);
                            float torsoPitch = (0.062 * walk + breathW * 0.010) * hT;
                            float torsoRoll = (strideC * 0.036 * walk + bank * 0.15) * hT;

                            vec3 rel = lp - hip;
                            rel = rotZ(rel, torsoRoll); ln = rotZ(ln, torsoRoll);
                            rel = rotX(rel, torsoPitch); ln = rotX(ln, torsoPitch);
                            rel = rotY(rel, torsoYaw); ln = rotY(ln, torsoYaw);
                            lp = hip + rel + vec3(hipShiftX, gaitBounce + breathW * 0.004 * hT, 0.0);
                        } else if (lp.y < 0.50 && abs(lp.x) > 0.108) {
                            // Sculpted 3D human left & right hands (100% rigid-locked to swinging coat cuffs!)
                            float armSide = (lp.x >= 0.0) ? 1.0 : -1.0;
                            float armPhi = phi + ((armSide > 0.0) ? 3.14159265 : 0.0);
                            vec3 elbowPiv = vec3(armSide * 0.142, 0.415, 0.002);
                            float elbowFlex = -(0.06 + (0.14 + max(0.0, sin(armPhi)) * 0.44 + max(0.0, cos(armPhi)) * 0.08) * walk);
                            lp = elbowPiv + rotX(lp - elbowPiv, elbowFlex);
                            ln = rotX(ln, elbowFlex);

                            vec3 shPiv = vec3(armSide * 0.132, 0.548, 0.0);
                            float shSwing = -sin(armPhi) * 0.46 * walk;
                            float shOut = armSide * (0.042 * walk + 0.018);
                            vec3 sRel = lp - shPiv;
                            sRel = rotZ(sRel, shOut); ln = rotZ(ln, shOut);
                            sRel = rotX(sRel, shSwing); ln = rotX(ln, shSwing);
                            lp = shPiv + sRel;

                            float hT = 0.92;
                            float torsoYaw = sway * 0.15 * walk;
                            float torsoPitch = (0.062 * walk + breathW * 0.010) * hT;
                            float torsoRoll = (strideC * 0.036 * walk + bank * 0.15) * hT;

                            vec3 rel = lp - hip;
                            rel = rotZ(rel, torsoRoll); ln = rotZ(ln, torsoRoll);
                            rel = rotX(rel, torsoPitch); ln = rotX(ln, torsoPitch);
                            rel = rotY(rel, torsoYaw); ln = rotY(ln, torsoYaw);
                            lp = hip + rel + vec3(hipShiftX, gaitBounce + breathW * 0.004 * hT, 0.0);
                        } else if (lp.y < 0.50) {
                            // True 2-joint anatomical human legs (hip + knee bend + heel-strike/toe-off ankle pitch!)
                            float legSide = (lp.x >= 0.0) ? 1.0 : -1.0;
                            float legPhi = phi + ((legSide > 0.0) ? 0.0 : 3.14159265);
                            vec3 hipPiv = vec3(legSide * 0.056, 0.335, 0.0);
                            vec3 kneePiv = vec3(legSide * 0.056, 0.195, 0.003);
                            vec3 anklePiv = vec3(legSide * 0.056, 0.056, 0.004);

                            float swingPhase = max(0.0, cos(legPhi));
                            float trailPhase = max(0.0, -sin(legPhi));
                            // Forward hip swing & slight extra reach on swing-through
                            float hipPitch = -sin(legPhi) * 0.50 * walk;
                            // Smooth backward knee bend during swing-through & gentle push-off flex
                            float kneeBend = (swingPhase * swingPhase * 0.68 + trailPhase * 0.22) * walk;
                            // Realistic heel-strike toe-up (negative rotX) and push-off toe-down (positive rotX)
                            float anklePitch = -sin(legPhi) * 0.22 * walk;

                            float ankleW = smoothstep(0.068, 0.042, lp.y);
                            if (ankleW > 0.001) {
                                lp = anklePiv + rotX(lp - anklePiv, anklePitch * ankleW);
                                ln = rotX(ln, anklePitch * ankleW);
                            }
                            float kneeW = smoothstep(0.215, 0.172, lp.y);
                            if (kneeW > 0.001) {
                                lp = kneePiv + rotX(lp - kneePiv, kneeBend * kneeW);
                                ln = rotX(ln, kneeBend * kneeW);
                            }

                            float tTop = clamp(lp.y / 0.335, 0.0, 1.0);
                            float footClear = swingPhase * swingPhase * 0.032 * walk * (1.0 - tTop);
                            vec3 rel = rotX(lp - hipPiv, hipPitch);
                            ln = rotX(ln, hipPitch);
                            lp = hipPiv + rel + vec3(hipShiftX * (0.32 + 0.68 * tTop), gaitBounce * tTop + footClear, 0.0);
                            lp.y = max(lp.y, 0.0);
                        } else {
                            // Villager human neck, sculpted face, ears & curved wool hat: natural gaze + seamless collar join
                            vec3 neck = vec3(0.0, 0.59, -0.002);
                            float neckW = smoothstep(0.568, 0.635, lp.y);
                            float hPitchEff = (uActorLook.y - 0.032 * walk + cos(phi * 2.0) * 0.015 * walk) * neckW;
                            float hYawEff = (uActorLook.x - sway * 0.065 * walk) * neckW;
                            float hRollEff = (-uActorLook.x * 0.10) * neckW;

                            vec3 hRel = lp - neck;
                            hRel = rotZ(hRel, hRollEff); ln = rotZ(ln, hRollEff);
                            hRel = rotX(hRel, hPitchEff); ln = rotX(ln, hPitchEff);
                            hRel = rotY(hRel, hYawEff); ln = rotY(ln, hYawEff);
                            lp = neck + hRel;

                            float torsoYaw = sway * 0.15 * walk;
                            float torsoPitch = 0.062 * walk + breathW * 0.010;
                            float torsoRoll = strideC * 0.036 * walk + bank * 0.15;

                            vec3 rel = lp - hip;
                            rel = rotZ(rel, torsoRoll); ln = rotZ(ln, torsoRoll);
                            rel = rotX(rel, torsoPitch); ln = rotX(ln, torsoPitch);
                            rel = rotY(rel, torsoYaw); ln = rotY(ln, torsoYaw);
                            lp = hip + rel + vec3(hipShiftX, gaitBounce + breathW * 0.004, 0.0);
                        }
                    } else if (uActorAnim.w < 3.5) {
                        // Living grazing Suffolk sheep: 4-beat quadruped walk, head-down grazing/chewing, ear flicks & breathing
                        float phi = uActorAnim.x;
                        float walk = uActorAnim.y;
                        float graze = uActorAnim.z;
                        float hYaw = uActorLook.x;
                        float chew = uActorLook.y;
                        float breathW = sin(uActorLook.z);
                        float earTw = uActorLook.w;

                        float bodyBounce = (0.5 - 0.5 * cos(phi * 2.0)) * 0.016 * walk;
                        float bodySwayX = sin(phi) * 0.012 * walk;
                        float bodyRoll = cos(phi) * 0.036 * walk;
                        vec3 bodyPivot = vec3(0.0, 0.28, 0.0);

                        if (aUv.y < 0.60) {
                            // Curly-wool body: gentle spine flex, grazing shoulder dip & rhythmic flank breathing
                            float frontMask = clamp((lp.z + 0.12) / 0.34, 0.0, 1.0);
                            lp.y -= 0.036 * graze * frontMask;
                            lp.x += sin(phi + lp.z * 3.8) * 0.011 * walk;
                            float ribZ = lp.z / 0.22;
                            float ribMask = exp(-ribZ * ribZ);
                            lp.x *= (1.0 + breathW * 0.024 * ribMask);
                            lp.y += breathW * 0.0055 * ribMask;

                            lp = bodyPivot + rotZ(lp - bodyPivot, bodyRoll) + vec3(bodySwayX, bodyBounce, 0.0);
                            ln = rotZ(ln, bodyRoll);
                        } else if (lp.y < 0.235) {
                            // 4 slender legs & keratin hooves in diagonal ruminant 4-beat stride
                            float legSide = (lp.x >= 0.0) ? 1.0 : -1.0;
                            float legFront = (lp.z >= 0.0) ? 1.0 : -1.0;
                            vec3 legPivot = vec3(legSide * 0.11, 0.22, (legFront > 0.0) ? 0.14 : -0.16);
                            float diagOff = ((legSide * legFront) > 0.0) ? 0.0 : 3.14159265;
                            float rearLag = (legFront < 0.0) ? 0.42 : 0.0;
                            float legPhi = phi + diagOff + rearLag;

                            float legPitch = -sin(legPhi) * 0.44 * walk;
                            float liftT = max(0.0, cos(legPhi));
                            float tBot = clamp(1.0 - lp.y / 0.22, 0.0, 1.0);
                            float tTop = 1.0 - tBot;
                            float hoofLift = liftT * liftT * 0.034 * walk * tBot;

                            vec3 rel = rotX(lp - legPivot, legPitch);
                            ln = rotX(ln, legPitch);
                            lp = legPivot + rel + vec3(bodySwayX * tTop, bodyBounce * tTop + hoofLift, 0.0);
                            lp.y = max(lp.y, 0.0);
                        } else {
                            // Suffolk head & velvety ears: ear flicks, smooth neck dip to grass, chewing & alert scanning
                            if (aUv.x > 0.555) {
                                float earSide = (lp.x >= 0.0) ? 1.0 : -1.0;
                                vec3 earPivot = vec3(earSide * 0.068, 0.385, 0.31);
                                float earAng = earSide * (earTw * 0.26 - graze * 0.14);
                                lp = earPivot + rotZ(lp - earPivot, earAng);
                                ln = rotZ(ln, earAng);
                            }
                            vec3 neck = vec3(0.0, 0.34, 0.20);
                            float headPitch = graze * 0.62 + chew * (0.032 + 0.068 * graze) + sin(phi * 2.0 + 0.65) * 0.042 * walk;
                            vec3 hRel = lp - neck;
                            hRel = rotX(hRel, headPitch); ln = rotX(ln, headPitch);
                            hRel = rotY(hRel, hYaw); ln = rotY(ln, hYaw);
                            lp = neck + hRel;

                            lp = bodyPivot + rotZ(lp - bodyPivot, bodyRoll) + vec3(bodySwayX, bodyBounce - 0.036 * graze, 0.0);
                            ln = rotZ(ln, bodyRoll);
                            lp.y = max(lp.y, 0.03);
                        }
                    } else if (uActorAnim.w < 4.5) {
                        // Moving carriage spoked wheels (4.0): exact no-slip rolling + front Ackerman corner steering
                        float frontAng = uActorAnim.x;
                        float rearAng = uActorAnim.y;
                        float steerYaw = uActorAnim.z;
                        float sideX = (lp.x >= 0.0) ? 0.54 : -0.54;
                        if (lp.z > 0.0) {
                            vec3 piv = vec3(sideX, 0.26, 0.58);
                            vec3 rel = rotX(lp - piv, frontAng);
                            ln = rotX(ln, frontAng);
                            rel = rotY(rel, steerYaw);
                            ln = rotY(ln, steerYaw);
                            lp = piv + rel;
                        } else {
                            vec3 piv = vec3(sideX, 0.35, -0.58);
                            vec3 rel = rotX(lp - piv, rearAng);
                            ln = rotX(ln, rearAng);
                            lp = piv + rel;
                        }
                    } else if (uActorAnim.w < 5.5) {
                        // Moving carriage sprung body, canvas canopy, lanterns & seated coachman (5.0): leaf-spring heave/pitch/roll
                        float heave = uActorAnim.x;
                        float pitch = uActorAnim.y;
                        float roll = uActorAnim.z;
                        float coachHeadYaw = uActorLook.x;
                        if (abs(coachHeadYaw) > 0.001 && lp.z > 0.64 && lp.z < 0.96 && lp.y > 1.20 && abs(lp.x) < 0.16) {
                            vec3 neck = vec3(0.0, 1.21, 0.78);
                            float nw = smoothstep(1.20, 1.26, lp.y);
                            vec3 hRel = rotY(lp - neck, coachHeadYaw * nw);
                            ln = rotY(ln, coachHeadYaw * nw);
                            lp = neck + hRel;
                        }
                        float springMask = smoothstep(0.36, 0.48, lp.y);
                        vec3 spPiv = vec3(0.0, 0.44, 0.0);
                        vec3 sRel = lp - spPiv;
                        sRel = rotZ(sRel, roll * springMask); ln = rotZ(ln, roll * springMask);
                        sRel = rotX(sRel, pitch * springMask); ln = rotX(ln, pitch * springMask);
                        lp = spPiv + sRel + vec3(0.0, heave * springMask, 0.0);
                    } else if (uActorAnim.w < 6.5) {
                        // Articulated anatomical European carriage horse & curved wooden shafts (6.0): diagonal trot, knee/hock bend, head nod & tail swish
                        float phi = uActorAnim.x;
                        float trot = uActorAnim.y;
                        float breathW = sin(uActorAnim.z);
                        float hYaw = uActorLook.x;
                        float tailPh = uActorLook.y;
                        float headNod = uActorLook.z;

                        float bodyBounce = (0.5 - 0.5 * cos(phi * 2.0)) * 0.024 * trot;
                        float bodyRoll = sin(phi) * 0.030 * trot;
                        vec3 torsoPiv = vec3(0.0, 0.70, 0.0);

                        if (abs(lp.x) > 0.195 || lp.z < -0.62 || (lp.z < -0.48 && abs(lp.x) > 0.145)) {
                            // Twin curved ash shafts & singletree: rear hitch tip (z=-0.88) stays 100% locked onto carriage bolster
                            float tFront = clamp((lp.z + 0.88) / 1.18, 0.0, 1.0);
                            lp.y += bodyBounce * tFront * 0.75;
                        } else if (lp.z < -0.46 && abs(lp.x) < 0.090) {
                            // Cascading multi-lock horsetail with traveling wave & lively trot lift
                            vec3 tailDock = vec3(0.0, 0.79, -0.47);
                            float dropT = clamp((0.79 - lp.y) / 0.50, 0.0, 1.0);
                            float tailSwish = (sin(tailPh - dropT * 1.45) * 0.22 + sin(tailPh * 1.73 - dropT * 2.1) * 0.09) * (0.45 + 0.55 * trot);
                            float tailLift = 0.22 * trot + 0.06 * sin(phi * 2.0) * trot;
                            vec3 tRel = lp - tailDock;
                            tRel = rotX(tRel, -tailLift); ln = rotX(ln, -tailLift);
                            tRel = rotZ(tRel, tailSwish * (0.35 + 0.65 * dropT)); ln = rotZ(ln, tailSwish * (0.35 + 0.65 * dropT));
                            lp = tailDock + tRel + vec3(0.0, bodyBounce, 0.0);
                        } else if (lp.y < 0.57 && lp.z > -0.47 && lp.z < 0.46) {
                            // 4 anatomical equine legs (sloped shoulder/hock + knee/hock flex + shod hooves)
                            float legSide = (lp.x >= 0.0) ? 1.0 : -1.0;
                            float legFront = (lp.z >= 0.0) ? 1.0 : -1.0;
                            vec3 hipPiv = vec3(legSide * 0.105, (legFront > 0.0) ? 0.56 : 0.58, (legFront > 0.0) ? 0.29 : -0.31);
                            float diagOff = ((legSide * legFront) > 0.0) ? 0.0 : 3.14159265;
                            float rearLag = (legFront < 0.0) ? 0.22 * (1.0 - trot * 0.65) : 0.0;
                            float legPhi = phi + diagOff + rearLag;

                            float swingAng = -sin(legPhi) * 0.48 * trot;
                            float liftPhase = max(0.0, cos(legPhi));
                            float jointY = (legFront > 0.0) ? 0.285 : 0.310;
                            float jointW = smoothstep(jointY + 0.025, jointY - 0.025, lp.y);
                            if (jointW > 0.001) {
                                vec3 kneePiv = vec3(legSide * 0.105, jointY, (legFront > 0.0) ? 0.312 : -0.390);
                                float kneeBend = liftPhase * liftPhase * 0.70 * trot * ((legFront > 0.0) ? 1.0 : 0.64) * jointW;
                                vec3 kRel = rotX(lp - kneePiv, kneeBend);
                                ln = rotX(ln, kneeBend);
                                lp = kneePiv + kRel;
                            }
                            float tTop = clamp(lp.y / 0.56, 0.0, 1.0);
                            float hoofClear = liftPhase * liftPhase * 0.056 * trot * (1.0 - tTop);
                            vec3 lRel = rotX(lp - hipPiv, swingAng);
                            ln = rotX(ln, swingAng);
                            lp = hipPiv + lRel + vec3(0.0, bodyBounce * tTop + hoofClear, 0.0);
                            lp.y = max(lp.y, 0.0);
                        } else if (lp.z > 0.33 && lp.y >= 0.57) {
                            // S-curved equine neck, flowing mane, sculpted head, ears & bridle: stride-synced head nod & turn gaze
                            vec3 neckBase = vec3(0.0, 0.74, 0.33);
                            float neckW = smoothstep(0.33, 0.50, lp.z);
                            vec3 nRel = lp - neckBase;
                            nRel = rotX(nRel, headNod * neckW); ln = rotX(ln, headNod * neckW);
                            nRel = rotY(nRel, hYaw * neckW); ln = rotY(ln, hYaw * neckW);
                            lp = neckBase + nRel;
                            lp = torsoPiv + rotZ(lp - torsoPiv, bodyRoll) + vec3(0.0, bodyBounce, 0.0);
                            ln = rotZ(ln, bodyRoll);
                        } else {
                            // Sculpted horse barrel, leather draft collar, breeching & saddle girth with subtle breathing
                            float ribZ = lp.z / 0.28;
                            float ribMask = exp(-ribZ * ribZ);
                            lp.x *= (1.0 + breathW * 0.018 * ribMask);
                            lp = torsoPiv + rotZ(lp - torsoPiv, bodyRoll) + vec3(0.0, bodyBounce + breathW * 0.005 * ribMask, 0.0);
                            ln = rotZ(ln, bodyRoll);
                        }
                    } else if (uActorAnim.w < 9.5) {
                        // Ultra-precision living 3D Pigs (7.0 + pigScale): exact UV bone-band skeletal articulation
                        // Band 0 (0..8): Torso; 1..4 (10..48): 4 Jointed Legs + Split Cloven Hooves;
                        // 5 (50..58): Wedge Head + Snout + Eyes + Tusks; 6 (60..68): Floppy Leaf Ears; 7 (70..78): Curly Tail!
                        float pigScale = clamp(uActorAnim.w - 7.0, 0.35, 1.80);
                        float phi = uActorAnim.x;
                        float walk = uActorAnim.y;
                        float rootP = uActorAnim.z;
                        float hYaw = uActorLook.x;
                        float wallow = uActorLook.y;
                        float breathPh = uActorLook.z;
                        float earTail = uActorLook.w;

                        float bone = floor(aUv.y * 0.1 + 0.05);
                        float breathW = sin(breathPh);
                        float bodyBounce = (0.5 - 0.5 * cos(phi * 2.0)) * 0.024 * walk;
                        float bodySwayX = sin(phi) * 0.015 * walk;
                        float bodyRoll = sin(phi) * 0.060 * walk + sin(breathPh * 1.45) * 0.32 * wallow;
                        float wallowDrop = -0.22 * wallow;
                        vec3 bodyPiv = vec3(0.0, 0.46, 0.0);

                        if (bone > 0.5 && bone < 4.5) {
                            float legSide = (bone < 1.5 || (bone > 2.5 && bone < 3.5)) ? -1.0 : 1.0;
                            float legFront = (bone < 2.5) ? 1.0 : -1.0;
                            vec3 hipPiv = vec3(legSide * 0.155, 0.42, (legFront > 0.0) ? 0.29 : -0.31);
                            float diagOff = ((legSide * legFront) > 0.0) ? 0.0 : 3.14159265;
                            float rearLag = (legFront < 0.0) ? 0.30 : 0.0;
                            float legPhi = phi + diagOff + rearLag;

                            float legPitch = -sin(legPhi) * 0.48 * walk;
                            float liftPhase = max(0.0, cos(legPhi));
                            float kneeW = smoothstep(0.26, 0.20, lp.y);
                            if (kneeW > 0.001 && walk > 0.01) {
                                vec3 kneePiv = vec3(legSide * 0.155, 0.23, (legFront > 0.0) ? 0.31 : -0.36);
                                float kneeFlex = liftPhase * liftPhase * 0.62 * walk * kneeW;
                                lp = kneePiv + rotX(lp - kneePiv, kneeFlex);
                                ln = rotX(ln, kneeFlex);
                            }
                            float tTop = clamp(lp.y / 0.42, 0.0, 1.0);
                            float hoofLift = liftPhase * liftPhase * 0.048 * walk * (1.0 - tTop);
                            vec3 rel = rotX(lp - hipPiv, legPitch);
                            ln = rotX(ln, legPitch);
                            if (wallow > 0.005) {
                                float tuckX = legFront * 0.95 * wallow;
                                float tuckZ = -legSide * 0.42 * wallow;
                                rel = rotX(rel, tuckX); ln = rotX(ln, tuckX);
                                rel = rotZ(rel, tuckZ); ln = rotZ(ln, tuckZ);
                            }
                            lp = hipPiv + rel + vec3(bodySwayX * tTop, bodyBounce * tTop + hoofLift + wallowDrop, 0.0);
                            if (wallow > 0.005) {
                                vec3 wPiv = bodyPiv + vec3(0.0, wallowDrop, 0.0);
                                lp = wPiv + rotZ(lp - wPiv, bodyRoll * wallow);
                                ln = rotZ(ln, bodyRoll * wallow);
                            }
                            lp.y = max(lp.y, -0.02);
                        } else if (bone > 4.5 && bone < 6.5) {
                            if (bone > 5.5) {
                                float earSide = (lp.x >= 0.0) ? 1.0 : -1.0;
                                vec3 earPiv = vec3(earSide * 0.118, 0.658, 0.505);
                                float earFlop = earSide * (cos(phi * 2.0) * 0.15 * walk + earTail * 0.14 - rootP * 0.10);
                                float earNod = sin(phi * 2.0) * 0.12 * walk;
                                vec3 eRel = lp - earPiv;
                                eRel = rotZ(eRel, earFlop); ln = rotZ(ln, earFlop);
                                eRel = rotX(eRel, earNod); ln = rotX(ln, earNod);
                                lp = earPiv + eRel;
                            }
                            vec3 neckPiv = vec3(0.0, 0.50, 0.43);
                            float snuffleBob = sin(breathPh * 3.4) * 0.075 * rootP;
                            float headPitch = rootP * 0.62 + snuffleBob + sin(phi * 2.0 + 0.5) * 0.055 * walk + wallow * 0.10;
                            vec3 hRel = lp - neckPiv;
                            hRel = rotX(hRel, headPitch); ln = rotX(ln, headPitch);
                            hRel = rotY(hRel, hYaw); ln = rotY(ln, hYaw);
                            lp = neckPiv + hRel;
                            lp = bodyPiv + rotZ(lp - bodyPiv, bodyRoll) + vec3(bodySwayX, bodyBounce + wallowDrop, 0.0);
                            ln = rotZ(ln, bodyRoll);
                            lp.y = max(lp.y, 0.02);
                        } else if (bone > 6.5) {
                            vec3 tailPiv = vec3(0.0, 0.585, -0.545);
                            float wagY = earTail * (0.28 + 0.24 * walk);
                            float wagZ = earTail * (0.18 + 0.16 * walk);
                            vec3 tRel = lp - tailPiv;
                            tRel = rotY(tRel, wagY); ln = rotY(ln, wagY);
                            tRel = rotZ(tRel, wagZ); ln = rotZ(ln, wagZ);
                            lp = tailPiv + tRel;
                            lp = bodyPiv + rotZ(lp - bodyPiv, bodyRoll) + vec3(bodySwayX, bodyBounce + wallowDrop, 0.0);
                            ln = rotZ(ln, bodyRoll);
                        } else {
                            float frontMask = clamp((lp.z + 0.15) / 0.60, 0.0, 1.0);
                            lp.y -= 0.042 * rootP * frontMask;
                            lp.x += sin(phi + lp.z * 3.4) * 0.014 * walk;
                            float ribZ = lp.z / 0.28;
                            float ribMask = exp(-ribZ * ribZ);
                            lp.x *= (1.0 + breathW * 0.022 * ribMask);
                            lp.y += breathW * 0.006 * ribMask;
                            lp = bodyPiv + rotZ(lp - bodyPiv, bodyRoll) + vec3(bodySwayX, bodyBounce + wallowDrop, 0.0);
                            ln = rotZ(ln, bodyRoll);
                        }
                        lp *= pigScale;
                    } else if (uActorAnim.w < 13.5) {
                        // Hyper-detailed living 3D Cattle (10.0 + cowScale): authentic 4-beat lateral-sequence gait,
                        // anatomical front-knee vs rear-hock flex, grazing/drinking neck pitch, lateral cud-chewing jaw,
                        // cupped ear flicks, pendulum fly-swat tail wave, ribcage breathing & smooth lying-down fold!
                        float cowScale = clamp(uActorAnim.w - 10.0, 0.45, 1.65);
                        float phi = uActorAnim.x;
                        float walk = uActorAnim.y;
                        float neckDip = uActorAnim.z;
                        float hYaw = uActorLook.x;
                        float lie = uActorLook.y;
                        float breathPh = uActorLook.z;
                        float tailSwish = uActorLook.w;

                        float bone = floor(aUv.y * 0.1 + 0.05);
                        float breathW = sin(breathPh);
                        float bodyBounce = (0.5 - 0.5 * cos(phi * 2.0)) * 0.026 * walk;
                        float bodySwayX = sin(phi) * 0.024 * walk;
                        float bodyRoll = sin(phi) * 0.046 * walk + 0.14 * lie;
                        float lieDrop = -0.52 * lie;
                        vec3 bodyPiv = vec3(0.0, 0.90, 0.0);

                        if (bone > 0.5 && bone < 4.5) {
                            // 4 Anatomically Jointed Bovine Legs in authentic 4-beat lateral sequence (RL->FL->RR->FR)
                            float legSide = (bone < 1.5 || (bone > 2.5 && bone < 3.5)) ? -1.0 : 1.0;
                            float legFront = (bone < 2.5) ? 1.0 : -1.0;
                            vec3 hipPiv = vec3(legSide * 0.21, (legFront > 0.0) ? 0.80 : 0.84, (legFront > 0.0) ? 0.40 : -0.48);
                            float beatOff = (bone < 1.5) ? 1.5707963 : ((bone < 2.5) ? 4.712389 : ((bone < 3.5) ? 0.0 : 3.14159265));
                            float legPhi = phi + beatOff;

                            float legPitch = -sin(legPhi) * 0.36 * walk;
                            float liftPhase = max(0.0, cos(legPhi));

                            // True 2-joint articulation: front carpal knee flexes BACKWARD (+rotX); rear hock flexes FORWARD (-rotX)!
                            float jointY = (legFront > 0.0) ? 0.40 : 0.45;
                            float jointW = smoothstep(jointY + 0.055, jointY - 0.045, lp.y);
                            if (jointW > 0.001 && (walk > 0.01 || lie > 0.005)) {
                                vec3 jointPiv = vec3(legSide * 0.21, jointY, (legFront > 0.0) ? 0.41 : -0.59);
                                float walkBend = liftPhase * liftPhase * walk * ((legFront > 0.0) ? 0.58 : -0.44);
                                float lieBend = lie * ((legFront > 0.0) ? 1.58 : 0.88);
                                float bendAng = (walkBend + lieBend) * jointW;
                                lp = jointPiv + rotX(lp - jointPiv, bendAng);
                                ln = rotX(ln, bendAng);
                            }

                            float tTop = clamp(lp.y / 0.82, 0.0, 1.0);
                            float hoofLift = liftPhase * liftPhase * 0.068 * walk * (1.0 - tTop);
                            vec3 rel = rotX(lp - hipPiv, legPitch);
                            ln = rotX(ln, legPitch);

                            if (lie > 0.005) {
                                float tuckX = ((legFront > 0.0) ? -0.38 : -0.86) * lie;
                                float tuckZ = -legSide * ((legFront > 0.0) ? 0.26 : 0.38) * lie;
                                rel = rotX(rel, tuckX); ln = rotX(ln, tuckX);
                                rel = rotZ(rel, tuckZ); ln = rotZ(ln, tuckZ);
                            }

                            lp = hipPiv + rel + vec3(bodySwayX * tTop, bodyBounce * tTop + hoofLift + lieDrop, 0.0);
                            if (lie > 0.005) {
                                vec3 lPiv = bodyPiv + vec3(0.0, lieDrop, 0.0);
                                lp = lPiv + rotZ(lp - lPiv, 0.14 * lie);
                                ln = rotZ(ln, 0.14 * lie);
                            }
                            lp.y = max(lp.y, -0.02);
                        } else if (bone > 4.5 && (bone < 6.5 || bone > 7.5)) {
                            // Unified Head Hierarchy: Band 5 (Neck/Skull/Horns/Eyes/Muzzle), Band 6 (Cupped Ears), Band 8 (Rumination Jaw)
                            if (bone > 7.5) {
                                // Band 8: Authentic bovine figure-8 lateral & vertical cud-chewing jaw motion!
                                float grazeOrIdle = (1.0 - walk * 0.78);
                                float chewPh = breathPh * 2.35;
                                float jawOpen = (0.5 + 0.5 * sin(chewPh)) * 0.095 * grazeOrIdle;
                                float jawGrind = cos(chewPh) * 0.017 * grazeOrIdle;
                                vec3 jawPiv = vec3(0.0, 1.07, 1.06);
                                vec3 jRel = rotX(lp - jawPiv, jawOpen);
                                ln = rotX(ln, jawOpen);
                                lp = jawPiv + jRel + vec3(jawGrind, 0.0, 0.0);
                            } else if (bone > 5.5) {
                                // Band 6: Independent cupped bovine ear flicks & calm resting/grazing swivel
                                float earSide = (lp.x >= 0.0) ? 1.0 : -1.0;
                                vec3 earPiv = vec3(earSide * 0.138, 1.248, 0.982);
                                float flick = pow(max(0.0, sin(breathPh * 2.7 + earSide * 1.1)), 6.0) * 0.34;
                                float earRoll = earSide * (flick + tailSwish * 0.14 - neckDip * 0.12 - lie * 0.08);
                                float earYaw = -earSide * (flick * 0.65 + sin(breathPh * 0.9 + earSide) * 0.10);
                                vec3 eRel = lp - earPiv;
                                eRel = rotZ(eRel, earRoll); ln = rotZ(ln, earRoll);
                                eRel = rotY(eRel, earYaw); ln = rotY(ln, earYaw);
                                lp = earPiv + eRel;
                            }

                            vec3 neckPiv = vec3(0.0, 0.96, 0.50);
                            float neckW = smoothstep(0.42, 0.62, lp.z);
                            float grazeNibble = sin(breathPh * 2.8) * 0.042 * smoothstep(0.65, 1.0, neckDip);
                            float walkHeadBob = sin(phi * 2.0 + 0.55) * 0.068 * walk;
                            float headPitch = (neckDip * 0.86 + grazeNibble + walkHeadBob) * neckW;
                            float headYawEff = hYaw * neckW;
                            float headRollEff = -hYaw * 0.14 * neckW;

                            vec3 hRel = lp - neckPiv;
                            hRel = rotZ(hRel, headRollEff); ln = rotZ(ln, headRollEff);
                            hRel = rotX(hRel, headPitch); ln = rotX(ln, headPitch);
                            hRel = rotY(hRel, headYawEff); ln = rotY(ln, headYawEff);
                            lp = neckPiv + hRel;

                            float shoulderDip = -0.065 * neckDip;
                            lp = bodyPiv + rotZ(lp - bodyPiv, bodyRoll) + vec3(bodySwayX, bodyBounce + shoulderDip + lieDrop, 0.0);
                            ln = rotZ(ln, bodyRoll);
                            lp.y = max(lp.y, 0.04);
                        } else if (bone > 6.5 && bone < 7.5) {
                            // Band 7: Long rope bovine tail + lush switch with progressive traveling fly-swat pendulum wave!
                            vec3 tailPiv = vec3(0.0, 1.13, -0.73);
                            float dropT = clamp((1.13 - lp.y) / 0.84, 0.0, 1.0);
                            float swishAng = tailSwish * (0.28 + 0.82 * dropT * dropT) * (1.0 - lie * 0.65);
                            float liftOut = (abs(tailSwish) * 0.24 + 0.08 * walk) * dropT + 0.42 * lie * dropT;
                            vec3 tRel = lp - tailPiv;
                            tRel = rotX(tRel, -liftOut); ln = rotX(ln, -liftOut);
                            tRel = rotZ(tRel, swishAng); ln = rotZ(ln, swishAng);
                            lp = tailPiv + tRel;
                            lp = bodyPiv + rotZ(lp - bodyPiv, bodyRoll) + vec3(bodySwayX, bodyBounce + lieDrop, 0.0);
                            ln = rotZ(ln, bodyRoll);
                            lp.y = max(lp.y, 0.03);
                        } else {
                            // Band 0: Anatomical torso with slow deep bovine flank breathing, spinal stride flex & grazing shoulder dip
                            float frontMask = smoothstep(-0.10, 0.56, lp.z);
                            lp.y -= 0.065 * neckDip * frontMask;
                            lp.x += sin(phi + lp.z * 2.4) * 0.018 * walk;
                            float ribZ = (lp.z + 0.14) / 0.36;
                            float ribMask = exp(-ribZ * ribZ);
                            lp.x *= (1.0 + breathW * 0.024 * ribMask);
                            lp.y += breathW * 0.008 * ribMask;
                            lp = bodyPiv + rotZ(lp - bodyPiv, bodyRoll) + vec3(bodySwayX, bodyBounce + lieDrop, 0.0);
                            ln = rotZ(ln, bodyRoll);
                        }
                        lp *= cowScale;
                    } else if (uActorAnim.w < 15.5) {
                        // Wind-tracking Cattle Ranch Windpump (14.0):
                        // Band 0: swivel collar, gearbox, shaft & tail boom (yaws smoothly into wind via uActorRot)
                        // Band 1: 18-blade pitched galvanized-steel rotor wheel spinning smoothly around local Z
                        // Band 2: barn-red tail rudder vane with aerodynamic gust flutter around boom hinge
                        // Band 3: vertical reciprocating pump piston rod stroking up & down with gearbox crank
                        float bone = floor(aUv.y * 0.1 + 0.05);
                        float rotorAng = uActorAnim.x;
                        float pumpStroke = uActorAnim.y;
                        float vaneFlutter = uActorAnim.z;
                        if (bone > 0.5 && bone < 1.5) {
                            lp = rotZ(lp, rotorAng);
                            ln = rotZ(ln, rotorAng);
                        } else if (bone > 1.5 && bone < 2.5) {
                            vec3 vanePiv = vec3(0.0, 0.0, -0.96);
                            lp = vanePiv + rotY(lp - vanePiv, vaneFlutter);
                            ln = rotY(ln, vaneFlutter);
                        } else if (bone > 2.5) {
                            lp.y += pumpStroke * 0.15;
                        }
                    } else {
                        // Living 3D Poultry Flock (16.0 + birdScale): brisk 2-legged avian strut, signature
                        // walking head-bob, rapid grain pecking, shoulder-hinged wing-flapping & cozy sitting!
                        float birdScale = clamp(uActorAnim.w - 16.0, 0.35, 1.85);
                        float phi = uActorAnim.x;
                        float walk = uActorAnim.y;
                        float peck = uActorAnim.z;
                        float hYaw = uActorLook.x;
                        float wFlap = uActorLook.y;
                        float sit = uActorLook.z;
                        float tailPh = uActorLook.w;

                        float bone = floor(aUv.y * 0.1 + 0.05);
                        float bodyBounce = abs(sin(phi)) * 0.022 * walk + abs(sin(tailPh * 5.2)) * 0.020 * wFlap;
                        float bodyWaddle = sin(phi) * 0.065 * walk;
                        float bodyPitch = peck * 0.46 - wFlap * 0.18;
                        float sitDrop = -0.175 * sit;
                        vec3 bodyPiv = vec3(0.0, 0.34, 0.0);

                        if (bone > 0.5 && bone < 2.5) {
                            // Bands 1 & 2: Alternating 2-legged avian stride with ankle flex & crisp foot lift!
                            float legSide = (bone < 1.5) ? -1.0 : 1.0;
                            float legPhi = phi + ((bone < 1.5) ? 0.0 : 3.14159265);
                            vec3 hipPiv = vec3(legSide * 0.082, 0.27, -0.01);
                            float swing = -sin(legPhi) * 0.48 * walk;
                            float lift = max(0.0, cos(legPhi));
                            float ankleW = smoothstep(0.16, 0.11, lp.y);
                            if (ankleW > 0.001 && (walk > 0.01 || sit > 0.01)) {
                                vec3 anklePiv = vec3(legSide * 0.08, 0.145, -0.042);
                                float bend = (lift * lift * 0.52 * walk + sit * 0.85) * ankleW;
                                lp = anklePiv + rotX(lp - anklePiv, -bend);
                                ln = rotX(ln, -bend);
                            }
                            vec3 rel = rotX(lp - hipPiv, swing - sit * 0.65);
                            ln = rotX(ln, swing - sit * 0.65);
                            float tTop = clamp(lp.y / 0.27, 0.0, 1.0);
                            float footLift = lift * lift * 0.052 * walk * (1.0 - tTop);
                            lp = hipPiv + rel + vec3(0.0, bodyBounce * tTop + footLift + sitDrop * tTop, 0.0);
                            lp.y = max(lp.y, 0.0);
                        } else if (bone > 2.5 && bone < 4.5) {
                            // Bands 3 & 4: Left & Right shoulder-hinged flapping wings!
                            float wSide = (bone < 3.5) ? -1.0 : 1.0;
                            vec3 shPiv = vec3(wSide * 0.135, 0.40, 0.04);
                            float beat = (0.45 + 0.55 * sin(tailPh * 5.8)) * wFlap + sin(phi * 2.0) * 0.05 * walk;
                            float spreadAng = wSide * (beat * 1.15);
                            vec3 wRel = rotZ(lp - shPiv, -spreadAng);
                            ln = rotZ(ln, -spreadAng);
                            lp = shPiv + wRel;
                            vec3 bRel = rotX(lp - bodyPiv, bodyPitch); ln = rotX(ln, bodyPitch);
                            bRel = rotZ(bRel, bodyWaddle); ln = rotZ(ln, bodyWaddle);
                            lp = bodyPiv + bRel + vec3(0.0, bodyBounce + sitDrop, 0.0);
                        } else if (bone > 4.5 && bone < 5.5) {
                            // Band 5: Fanned tail / sweeping rooster sickle plumes bobbing with stride & pecking!
                            vec3 tPiv = vec3(0.0, 0.39, -0.21);
                            float tailBob = sin(tailPh) * 0.065 + sin(phi * 2.0) * 0.09 * walk - peck * 0.22;
                            vec3 tRel = rotX(lp - tPiv, tailBob);
                            ln = rotX(ln, tailBob);
                            lp = tPiv + tRel;
                            vec3 bRel = rotX(lp - bodyPiv, bodyPitch); ln = rotX(ln, bodyPitch);
                            bRel = rotZ(bRel, bodyWaddle); ln = rotZ(ln, bodyWaddle);
                            lp = bodyPiv + bRel + vec3(0.0, bodyBounce + sitDrop, 0.0);
                        } else if (bone > 5.5) {
                            // Band 6: Neck, head, beak, comb & wattles — signature walking head-bob & rapid grain pecking!
                            vec3 nPiv = vec3(0.0, 0.42, 0.14);
                            float walkBobZ = sin(phi * 2.0) * 0.042 * walk;
                            float walkBobPitch = sin(phi * 2.0 - 0.6) * 0.14 * walk;
                            float headPitch = peck * 0.88 + walkBobPitch;
                            vec3 hRel = lp - nPiv;
                            hRel = rotX(hRel, headPitch); ln = rotX(ln, headPitch);
                            hRel = rotY(hRel, hYaw); ln = rotY(ln, hYaw);
                            lp = nPiv + hRel + vec3(0.0, 0.0, walkBobZ);
                            vec3 bRel = rotX(lp - bodyPiv, bodyPitch); ln = rotX(ln, bodyPitch);
                            bRel = rotZ(bRel, bodyWaddle); ln = rotZ(ln, bodyWaddle);
                            lp = bodyPiv + bRel + vec3(0.0, bodyBounce + sitDrop, 0.0);
                            lp.y = max(lp.y, 0.012);
                        } else {
                            // Band 0: Plump avian torso with brisk waddle, pecking tilt & subtle breathing
                            float breath = sin(tailPh * 1.4) * 0.015;
                            lp.x *= (1.0 + breath);
                            vec3 bRel = rotX(lp - bodyPiv, bodyPitch); ln = rotX(ln, bodyPitch);
                            bRel = rotZ(bRel, bodyWaddle); ln = rotZ(ln, bodyWaddle);
                            lp = bodyPiv + bRel + vec3(0.0, bodyBounce + sitDrop, 0.0);
                        }
                        lp *= birdScale;
                    }
                }

                // Rotate & translate sculpted actors (identity for static batches)
                float c = uActorRot.x;
                float s = uActorRot.y;
                vec3 wp = vec3(
                    uActorPos.x + lp.x * c + lp.z * s,
                    uActorPos.y + lp.y,
                    uActorPos.z - lp.x * s + lp.z * c
                );
                vec3 wn = normalize(vec3(
                    ln.x * c + ln.z * s,
                    ln.y,
                    -ln.x * s + ln.z * c
                ));

                // Root-locked traveling wind waves on alpha-cutout golden rice/wheat stalks (negative uWindStrength)
                // and gentle breeze on haystack wisps & tree crowns (positive uWindStrength), amplified naturally in storms
                float wBoost = uWeatherB.y;
                float wSpeed = 1.0 + max(wBoost - 1.0, 0.0) * 0.30;
                float wAmp = clamp(wBoost, 0.72, 2.25);
                if (uWindStrength < -0.001) {
                    float strength = -uWindStrength * wAmp;
                    float tipMask = clamp(1.0 - aUv.y, 0.0, 1.0);
                    float swayMask = tipMask * tipMask;
                    float wt = uWindTime * wSpeed;
                    float waveA = sin(wp.x * 0.22 + wp.z * 0.16 + wt * 1.90);
                    float waveB = sin(wp.x * 0.58 - wp.z * 0.44 + wt * 3.15) * 0.36;
                    float gust = waveA + waveB;
                    wp.x += gust * strength * swayMask;
                    wp.z += cos(wp.x * 0.18 + wp.z * 0.24 + wt * 1.55) * strength * 0.62 * swayMask;
                    wp.y -= abs(gust) * strength * 0.16 * swayMask;
                } else if (uWindStrength > 0.001) {
                    float swayMask = clamp(wp.y * 0.35, 0.0, 1.4);
                    float wt = uWindTime * wSpeed;
                    float phase = wp.x * 0.24 + wp.z * 0.19 + wt * 1.95;
                    float flutter = sin(wp.x * 2.1 + wp.y * 1.7 + wp.z * 1.9 + wt * 4.1) * 0.22;
                    wp.x += (sin(phase) + flutter) * (uWindStrength * wAmp) * swayMask;
                    wp.z += (cos(phase * 0.83) - flutter * 0.7) * (uWindStrength * wAmp) * 0.65 * swayMask;
                }

                vWorldPos = wp;
                vNormal = wn;
                vUv = (uActorAnim.w >= 6.5) ? vec2(aUv.x, mod(aUv.y, 10.0)) : aUv;
                vColor = aColor * uActorTint;
                vLightPos = uLightVP * vec4(wp, 1.0);
                gl_Position = uVP * vec4(wp, 1.0);
            }
        """

        private const val MAIN_FS = """
            precision highp float;
            uniform sampler2D uDiffuseTex;
            uniform sampler2D uBumpRoughTex;
            uniform sampler2D uShadowTex;
            uniform sampler2D uDetailDiffTex;
            uniform sampler2D uDetailBrTex;
            uniform vec3 uCamPos;
            uniform vec3 uActorTint;
            uniform float uWeatherTime;
            uniform vec4 uWeatherA;
            uniform vec4 uWeatherB;
            uniform float uBumpStrength;
            uniform float uMetalness;
            uniform float uTranslucency;
            uniform float uIsGround;
            varying vec3 vWorldPos;
            varying vec3 vNormal;
            varying vec2 vUv;
            varying vec3 vColor;
            varying vec4 vLightPos;

            float unpackDepth(vec4 rgba) {
                return dot(rgba, vec4(1.0, 1.0/256.0, 1.0/65536.0, 1.0/16777216.0));
            }

            // Distance-adaptive rotated Poisson disk soft shadow PCF (16-tap velvet close-up, 8/4-tap distant)
            float sampleShadowPCF(vec4 lp, float ndotl, float dist) {
                vec3 proj = lp.xyz / lp.w * 0.5 + 0.5;
                if (proj.x <= 0.002 || proj.x >= 0.998 || proj.y <= 0.002 || proj.y >= 0.998 || proj.z >= 1.0) {
                    return 1.0;
                }
                float bias = max(0.0014 * (1.0 - ndotl), 0.00055);
                float r = 1.65 / 2048.0;

                float ign = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
                float ang = ign * 6.2831853;
                float cs = cos(ang);
                float sn = sin(ang);
                mat2 rot = mat2(cs, -sn, sn, cs);

                float refZ = proj.z - bias;
                float lit = 0.0;
                lit += (refZ <= unpackDepth(texture2D(uShadowTex, proj.xy + rot * vec2(-0.9420, -0.3990) * r))) ? 1.0 : 0.0;
                lit += (refZ <= unpackDepth(texture2D(uShadowTex, proj.xy + rot * vec2( 0.9456, -0.7689) * r))) ? 1.0 : 0.0;
                lit += (refZ <= unpackDepth(texture2D(uShadowTex, proj.xy + rot * vec2(-0.2419,  0.9971) * r))) ? 1.0 : 0.0;
                lit += (refZ <= unpackDepth(texture2D(uShadowTex, proj.xy + rot * vec2( 0.3450,  0.2939) * r))) ? 1.0 : 0.0;
                if (dist >= 340.0) {
                    return lit * 0.25;
                }
                lit += (refZ <= unpackDepth(texture2D(uShadowTex, proj.xy + rot * vec2(-0.9159,  0.4577) * r))) ? 1.0 : 0.0;
                lit += (refZ <= unpackDepth(texture2D(uShadowTex, proj.xy + rot * vec2(-0.0942, -0.9294) * r))) ? 1.0 : 0.0;
                lit += (refZ <= unpackDepth(texture2D(uShadowTex, proj.xy + rot * vec2( 0.9748,  0.7565) * r))) ? 1.0 : 0.0;
                lit += (refZ <= unpackDepth(texture2D(uShadowTex, proj.xy + rot * vec2(-0.3828,  0.2768) * r))) ? 1.0 : 0.0;
                if (dist >= 165.0) {
                    return lit * 0.125;
                }
                lit += (refZ <= unpackDepth(texture2D(uShadowTex, proj.xy + rot * vec2(-0.8154, -0.8791) * r))) ? 1.0 : 0.0;
                lit += (refZ <= unpackDepth(texture2D(uShadowTex, proj.xy + rot * vec2( 0.4432, -0.9751) * r))) ? 1.0 : 0.0;
                lit += (refZ <= unpackDepth(texture2D(uShadowTex, proj.xy + rot * vec2( 0.5374, -0.4737) * r))) ? 1.0 : 0.0;
                lit += (refZ <= unpackDepth(texture2D(uShadowTex, proj.xy + rot * vec2(-0.2650, -0.4189) * r))) ? 1.0 : 0.0;
                lit += (refZ <= unpackDepth(texture2D(uShadowTex, proj.xy + rot * vec2( 0.7920,  0.1909) * r))) ? 1.0 : 0.0;
                lit += (refZ <= unpackDepth(texture2D(uShadowTex, proj.xy + rot * vec2(-0.8141,  0.9144) * r))) ? 1.0 : 0.0;
                lit += (refZ <= unpackDepth(texture2D(uShadowTex, proj.xy + rot * vec2( 0.1998,  0.7864) * r))) ? 1.0 : 0.0;
                lit += (refZ <= unpackDepth(texture2D(uShadowTex, proj.xy + rot * vec2( 0.1438, -0.1410) * r))) ? 1.0 : 0.0;
                return lit * 0.0625;
            }

            vec3 acesFilm(vec3 x) {
                return clamp((x * (2.51 * x + 0.03)) / (x * (2.43 * x + 0.59) + 0.14), 0.0, 1.0);
            }

            void main() {
                // Soft feathered boot contact AO + directional sun-cast ground shadow anchoring strolling villagers (-6.0)
                if (uIsGround < -5.5 && uIsGround > -6.5) {
                    vec2 p = (vUv - 0.5) * 2.0;
                    float bootAo = (1.0 - smoothstep(0.06, 0.62, length(p + vec2(0.14, 0.11)))) * 0.42;
                    vec2 sp = p - vec2(0.12, 0.10);
                    float along = dot(sp, vec2(0.763, 0.646)) * 0.80;
                    float across = dot(sp, vec2(-0.646, 0.763)) * 1.38;
                    float castShad = (1.0 - smoothstep(0.12, 0.94, length(vec2(along, across)))) * 0.28;
                    float sa = clamp(bootAo + castShad * (1.0 - bootAo), 0.0, 0.50) * (1.0 - uWeatherA.x * 0.55);
                    if (sa < 0.005) discard;
                    gl_FragColor = vec4(0.055, 0.045, 0.036, sa);
                    return;
                }

                vec3 toCam = uCamPos - vWorldPos;
                float dist = length(toCam);
                vec3 V = toCam / max(dist, 0.001);

                vec3 albedo = vec3(1.0);
                vec2 bumpXY = vec2(0.0);
                float roughness = 0.84;
                float metalness = uMetalness;
                vec3 sssTint = vec3(1.25, 1.12, 0.58);
                float fogScale = 0.0021;
                float roadAlpha = 1.0;
                float skinWrapMask = 0.0;
                float woolSheenMask = 0.0;
                float grassSheenMask = 0.0;

                // Short-haired bovine hide (-10.0), satin equine coat (-9.0), curly-fleece sheep (-8.0), 3D alpha-cutout tree leaf boughs (-7.0),
                // human head (-5.0), human garment (-4.0), alpha-cutout crop/wheat/pasture grass curtains (-3.0), dirt road aprons (-2.0),
                // dirt roads (-1.0), opaque standard materials (0.0), and village ground (> 0.5).
                if (uIsGround < -9.5) {
                    // Ultra-detailed short-haired velvety bovine hide: directional hair-grain Sobel bump + warm sunlit hide sheen
                    vec3 tex = texture2D(uDiffuseTex, vUv).rgb;
                    vec3 br = texture2D(uBumpRoughTex, vUv).rgb;
                    albedo = (tex * tex) * vColor;
                    float cDistT = smoothstep(18.0, 110.0, dist);
                    bumpXY = (br.rg * 2.0 - 1.0) * uBumpStrength * mix(1.18, 0.34, cDistT);
                    roughness = clamp(br.b * 0.88, 0.34, 0.72);
                    metalness = 0.02;
                    woolSheenMask = 0.72;
                    sssTint = vec3(1.14, 0.96, 0.78);
                    fogScale = 0.0021 / (1.0 + max(uCamPos.y - 90.0, 0.0) * 0.0045);
                } else if (uIsGround < -8.5) {
                    // Glossy short-haired European carriage horse coat: sleek satin specular highlight + warm muscular rim sheen
                    vec3 tex = texture2D(uDiffuseTex, vUv).rgb;
                    vec3 br = texture2D(uBumpRoughTex, vUv).rgb;
                    albedo = (tex * tex) * vColor;
                    bumpXY = (br.rg * 2.0 - 1.0) * uBumpStrength * 0.26;
                    roughness = 0.34;
                    metalness = 0.04;
                    woolSheenMask = 0.58;
                    sssTint = vec3(1.16, 0.86, 0.62);
                    fogScale = 0.0021 / (1.0 + max(uCamPos.y - 90.0, 0.0) * 0.0045);
                } else if (uIsGround < -7.5) {
                    vec3 tex = texture2D(uDiffuseTex, vUv).rgb;
                    vec3 br = texture2D(uBumpRoughTex, vUv).rgb;
                    albedo = (tex * tex) * vColor;
                    // Preserve high-relief curly wool texture even at mid village zoom distances!
                    float sDistT = smoothstep(26.0, 120.0, dist);
                    bumpXY = (br.rg * 2.0 - 1.0) * uBumpStrength * mix(1.48, 0.56, sDistT);
                    roughness = clamp(br.b, 0.12, 0.98);
                    if (vUv.y < 0.61) {
                        // Curly lanolin sheep fleece: pronounced velvety wool rim fuzz & warm sunlit crimp scatter!
                        woolSheenMask = 1.75;
                        sssTint = vec3(1.26, 1.18, 0.96);
                    } else {
                        // Dark Suffolk face/ears/hooves: preserve glossy eye catchlights & satin keratin hooves
                        sssTint = vec3(0.90, 0.68, 0.54);
                    }
                    fogScale = 0.0021 / (1.0 + max(uCamPos.y - 90.0, 0.0) * 0.0045);
                } else if (uIsGround < -6.5) {
                    // Discard transparent leaf-margin fragments BEFORE sampling uBumpRoughTex!
                    vec4 tex4 = texture2D(uDiffuseTex, vUv);
                    float cutThresh = mix(0.42, 0.20, smoothstep(65.0, 290.0, dist));
                    if (tex4.a < cutThresh) discard;
                    vec3 br = texture2D(uBumpRoughTex, vUv).rgb;
                    albedo = (tex4.rgb * tex4.rgb) * vColor;
                    float leafFar = smoothstep(75.0, 320.0, dist);
                    bumpXY = (br.rg * 2.0 - 1.0) * uBumpStrength * mix(1.0, 0.26, leafFar);
                    roughness = clamp(br.b + leafFar * 0.16, 0.34, 0.94);
                    sssTint = vec3(1.18, 1.34, 0.42);
                    fogScale = 0.0021 / (1.0 + max(uCamPos.y - 90.0, 0.0) * 0.0045);
                } else if (uIsGround < -4.5) {
                    vec3 tex = texture2D(uDiffuseTex, vUv).rgb;
                    albedo = (tex * tex) * vColor;
                    vec3 br = texture2D(uBumpRoughTex, vUv).rgb;
                    bumpXY = (br.rg * 2.0 - 1.0) * uBumpStrength;
                    roughness = clamp(br.b, 0.14, 0.98);
                    sssTint = vec3(1.55, 0.72, 0.48);
                    float vDistT = smoothstep(14.0, 56.0, dist);
                    bumpXY *= mix(0.85, 0.22, vDistT);
                    if (roughness < 0.22 && vUv.y > 0.80) {
                        metalness = 0.82;
                    } else {
                        roughness = max(roughness, mix(0.26, 0.58, vDistT));
                    }
                    if (vUv.y < 0.54) {
                        skinWrapMask = 1.0;
                    }
                    fogScale = 0.0021 / (1.0 + max(uCamPos.y - 90.0, 0.0) * 0.0045);
                } else if (uIsGround < -3.5) {
                    vec4 tex4 = texture2D(uDiffuseTex, vUv);
                    vec3 br = texture2D(uBumpRoughTex, vUv).rgb;
                    bumpXY = (br.rg * 2.0 - 1.0) * uBumpStrength;
                    roughness = clamp(br.b, 0.14, 0.98);
                    vec3 baseAo = vColor / max(uActorTint, vec3(0.004));
                    vec3 clothTint = clamp(uActorTint * 1.18, vec3(0.0), vec3(1.0));
                    vec3 effTint = mix(vec3(1.0), clothTint, tex4.a);
                    albedo = (tex4.rgb * tex4.rgb) * baseAo * effTint;
                    float vDistT = smoothstep(14.0, 56.0, dist);
                    bumpXY *= mix(0.82, 0.24, vDistT);
                    if (roughness < 0.24) {
                        metalness = 0.88;
                    } else {
                        roughness = max(roughness, mix(0.32, 0.64, vDistT));
                    }
                    woolSheenMask = tex4.a;
                    fogScale = 0.0021 / (1.0 + max(uCamPos.y - 90.0, 0.0) * 0.0045);
                } else if (uIsGround < -2.5) {
                    // Discard transparent alpha-cutout crop fragments BEFORE sampling uBumpRoughTex (~50% fewer fetches!)
                    vec4 tex4 = texture2D(uDiffuseTex, vUv);
                    float cutThresh = mix(0.36, 0.19, smoothstep(75.0, 320.0, dist));
                    if (tex4.a < cutThresh) discard;
                    vec3 br = texture2D(uBumpRoughTex, vUv).rgb;
                    bumpXY = (br.rg * 2.0 - 1.0) * uBumpStrength;
                    float tipT = clamp(1.0 - vUv.y, 0.0, 1.0);
                    float stalkAo = mix(0.76, 1.12, smoothstep(0.0, 0.78, tipT));
                    albedo = (tex4.rgb * tex4.rgb) * vColor * stalkAo;
                    roughness = mix(0.84, 0.48, tipT);
                    fogScale = 0.0021 / (1.0 + max(uCamPos.y - 90.0, 0.0) * 0.0045);
                } else if (uIsGround < -1.5) {
                    // Discard outer junction apron BEFORE sampling textures (zero wasted fetches!)
                    vec2 dCenter = (vUv - 0.5) * 2.0;
                    float rad = length(dCenter);
                    float jWobble = sin(vWorldPos.x * 1.3 + vWorldPos.z * 0.9) * 0.045 +
                        cos(vWorldPos.x * 2.7 - vWorldPos.z * 2.1) * 0.025;
                    roadAlpha = 1.0 - smoothstep(0.60, 0.96, rad + jWobble);
                    if (roadAlpha < 0.004) discard;

                    vec2 jUv = vWorldPos.xz * 0.24;
                    vec3 jTex = texture2D(uDiffuseTex, jUv).rgb;
                    vec3 jBr = texture2D(uBumpRoughTex, jUv).rgb;
                    float roadFar = smoothstep(280.0, 2800.0, dist);
                    float closeFade = clamp(1.0 - smoothstep(26.0, 120.0, dist), 0.16, 0.88);
                    float lockedCloseLift = mix(1.0, 1.693, closeFade * 0.42);
                    float roadWorldLift = mix(1.05, lockedCloseLift, 1.0 - roadFar * 0.55);
                    albedo = (jTex * jTex) * roadWorldLift;

                    bumpXY = (jBr.rg * 2.0 - 1.0) * uBumpStrength * mix(1.0, 0.32, roadFar);
                    roughness = clamp(jBr.b + roadFar * 0.08, 0.30, 0.98);
                    fogScale = 0.0021 / (1.0 + max(uCamPos.y - 90.0, 0.0) * 0.0045);
                } else if (uIsGround < -0.5) {
                    float absV = abs(vUv.y - 0.5) * 2.0;
                    float edgeWobble = sin(vUv.x * 6.2831853 * 2.0 + 0.5) * 0.048 +
                        cos(vUv.x * 6.2831853 * 5.0 - 1.1) * 0.026;
                    float vergeAlpha = 1.0 - smoothstep(0.68, 0.98, absV + edgeWobble);
                    float endFade = smoothstep(0.0, 1.0, clamp(vColor.r, 0.0, 1.0));
                    roadAlpha = vergeAlpha * endFade;
                    if (roadAlpha < 0.004) discard;

                    vec3 tex = texture2D(uDiffuseTex, vUv).rgb;
                    vec3 br = texture2D(uBumpRoughTex, vUv).rgb;
                    float roadFar = smoothstep(280.0, 2800.0, dist);
                    float closeFade = clamp(1.0 - smoothstep(26.0, 120.0, dist), 0.16, 0.88);
                    float lockedCloseLift = mix(1.0, 1.693, closeFade * 0.42);
                    float roadWorldLift = mix(1.05, lockedCloseLift, 1.0 - roadFar * 0.55);
                    albedo = (tex * tex) * roadWorldLift;

                    bumpXY = (br.rg * 2.0 - 1.0) * uBumpStrength * mix(1.0, 0.32, roadFar);
                    roughness = clamp(br.b + roadFar * 0.08, 0.30, 0.98);
                    fogScale = 0.0021 / (1.0 + max(uCamPos.y - 90.0, 0.0) * 0.0045);
                } else if (uIsGround > 0.5) {
                    // Match village bare ground 1:1 with outside world terrain (TERRAIN_FS) tri-scale 1024px PBR
                    // while preserving all locked village roads, plazas, fields, pastures & contact AO overlays untouched!
                    vec4 tex4 = texture2D(uDiffuseTex, vUv);
                    vec2 uvMicro = vWorldPos.xz * 0.145;
                    vec2 rotMid  = vec2(vWorldPos.x * 0.80 - vWorldPos.z * 0.60, vWorldPos.x * 0.60 + vWorldPos.z * 0.80);
                    vec2 uvMidG  = rotMid * 0.036;
                    vec2 rotFar  = vec2(vWorldPos.x * 0.60 + vWorldPos.z * 0.80, -vWorldPos.x * 0.80 + vWorldPos.z * 0.60);
                    vec2 uvFar   = rotFar * 0.0062;
                    float microBlend = 1.0 - smoothstep(48.0, 210.0, dist);
                    float farBlend   = smoothstep(260.0, 2600.0, dist);
                    float closeFade  = clamp(1.0 - smoothstep(26.0, 120.0, dist), 0.16, 0.88);

                    vec3 mTex;
                    vec3 gBr;
                    if (microBlend > 0.01) {
                        vec3 mMicro = texture2D(uDetailDiffTex, uvMicro).rgb;
                        vec3 bMicro = texture2D(uDetailBrTex, uvMicro).rgb;
                        vec3 mMid   = texture2D(uDetailDiffTex, uvMidG).rgb;
                        vec3 bMid   = texture2D(uDetailBrTex, uvMidG).rgb;
                        vec3 midTone = clamp(mMid / vec3(0.337, 0.404, 0.200), vec3(0.76), vec3(1.28));
                        vec3 closeComp = clamp(mMicro * mix(vec3(1.0), midTone, 0.55), vec3(0.0), vec3(1.0));
                        mTex = mix(mMid, closeComp, microBlend * 0.82);
                        gBr  = mix(bMid, vec3(mix(bMid.rg, bMicro.rg, 0.74), mix(bMid.b, bMicro.b, 0.78)), microBlend);
                    } else if (farBlend <= 0.02) {
                        mTex = texture2D(uDetailDiffTex, uvMidG).rgb;
                        gBr  = texture2D(uDetailBrTex, uvMidG).rgb;
                    } else if (farBlend >= 0.98) {
                        mTex = texture2D(uDetailDiffTex, uvFar).rgb;
                        gBr  = texture2D(uDetailBrTex, uvFar).rgb;
                    } else {
                        mTex = mix(texture2D(uDetailDiffTex, uvMidG).rgb, texture2D(uDetailDiffTex, uvFar).rgb, farBlend * 0.72);
                        gBr  = mix(texture2D(uDetailBrTex, uvMidG).rgb,   texture2D(uDetailBrTex, uvFar).rgb,   farBlend * 0.70);
                    }

                    vec3 meadowLin = (mTex * mTex) / vec3(0.1136, 0.1632, 0.0400);
                    vec3 meadowNorm = clamp(meadowLin, vec3(0.56), vec3(1.58));
                    float lockedCloseLift = mix(1.0, 1.693, closeFade * 0.42);
                    float worldLift = mix(1.05, lockedCloseLift, 1.0 - farBlend * 0.55);

                    float ovA = clamp(tex4.a, 0.0, 1.0);
                    vec3 baseMeadowSrgb = sqrt(max(vec3(0.1136, 0.1632, 0.0400) * meadowNorm, vec3(0.0001)));
                    vec3 compSrgb = baseMeadowSrgb * (1.0 - ovA) + tex4.rgb;
                    albedo = (compSrgb * compSrgb) * worldLift * vColor;

                    float worldBumpGain = mix(0.52, 0.16, farBlend) * mix(0.80, 1.08, microBlend);
                    vec2 worldBump = (gBr.rg * 2.0 - 1.0) * worldBumpGain;
                    float worldRough = clamp(mix(0.88, gBr.b, mix(0.42, 0.62, microBlend)) + farBlend * 0.14, 0.22, 0.98);
                    grassSheenMask = (1.0 - ovA) * (1.0 - farBlend * 0.75);
                    if (ovA > 0.005) {
                        vec3 br = texture2D(uBumpRoughTex, vUv).rgb;
                        vec2 ovBump = (br.rg * 2.0 - 1.0) * uBumpStrength;
                        bumpXY = mix(worldBump, ovBump * mix(1.0, 0.45, farBlend), ovA);
                        roughness = mix(worldRough, clamp(br.b + farBlend * 0.10, 0.24, 0.98), ovA);
                    } else {
                        bumpXY = worldBump;
                        roughness = worldRough;
                    }
                    fogScale = 0.0021 / (1.0 + max(uCamPos.y - 90.0, 0.0) * 0.0045);
                } else {
                    vec3 tex = texture2D(uDiffuseTex, vUv).rgb;
                    albedo = (tex * tex) * vColor;
                    vec3 br = texture2D(uBumpRoughTex, vUv).rgb;
                    bumpXY = (br.rg * 2.0 - 1.0) * uBumpStrength;
                    roughness = clamp(br.b, 0.14, 0.98);
                    fogScale = 0.0021 / (1.0 + max(uCamPos.y - 90.0, 0.0) * 0.0045);
                }

                vec3 geomN = normalize(vNormal);
                if (uIsGround < -2.5 && uIsGround > -3.5) {
                    if (!gl_FrontFacing) geomN = -geomN;
                    geomN = normalize(mix(geomN, vec3(0.0, 1.0, 0.0), 0.74));
                }

                float wOvercast = uWeatherA.x;
                float wWet = uWeatherA.y;
                float wSnow = uWeatherA.z;
                float wFogBoost = uWeatherA.w;
                float wFlash = uWeatherB.x;
                float wRain = uWeatherB.z;
                float wSnowFall = uWeatherB.w;
                float isLivingActor = ((uIsGround < -3.5 && uIsGround > -5.5) || uIsGround < -7.5) ? 1.0 : 0.0;

                // Dynamic rain surface wetting (soaked darkened timber/stone/roads + glossy puddle sheen & ripples)
                if (wWet > 0.001) {
                    float upWet = smoothstep(0.15, 0.85, geomN.y);
                    float wetMask = wWet * (0.48 + 0.52 * upWet) * (1.0 - isLivingActor * 0.55);
                    albedo *= mix(1.0, 0.72, wetMask * 0.85);
                    roughness = mix(roughness, 0.14, wetMask * 0.82 * (1.0 - metalness));
                    if (wRain > 0.05 && geomN.y > 0.78 && isLivingActor < 0.5 && dist < 185.0) {
                        float rFade = (1.0 - smoothstep(75.0, 185.0, dist)) * wRain;
                        float rip = sin(vWorldPos.x * 5.6 + uWeatherTime * 7.8) * cos(vWorldPos.z * 5.6 - uWeatherTime * 7.1);
                        bumpXY += vec2(rip, -rip) * (0.048 * rFade);
                    }
                }

                // Dynamic winter snow blanket on roofs, streets, meadows, fences & tree crowns
                if (wSnow > 0.001) {
                    float snowDrift = 0.5 + 0.5 * (
                        sin(vWorldPos.x * 0.16 + cos(vWorldPos.z * 0.13) * 1.4) * 0.55 +
                        cos(vWorldPos.x * 0.42 - vWorldPos.z * 0.37) * 0.45
                    );
                    float upSnow = smoothstep(0.38, 0.82, geomN.y + (snowDrift - 0.5) * 0.22);
                    float maxCov = (isLivingActor > 0.5) ? 0.16 : 0.90;
                    float snowCov = clamp(upSnow * wSnow * maxCov, 0.0, maxCov);
                    albedo = mix(albedo, vec3(0.76, 0.81, 0.88), snowCov);
                    roughness = mix(roughness, 0.42, snowCov);
                    grassSheenMask *= (1.0 - snowCov);
                }

                vec3 upRef = abs(geomN.y) < 0.92 ? vec3(0.0, 1.0, 0.0) : vec3(1.0, 0.0, 0.0);
                vec3 T = normalize(cross(upRef, geomN));
                vec3 B = cross(geomN, T);
                vec3 N = normalize(geomN + T * bumpXY.x + B * bumpXY.y);

                // Warm golden afternoon sunlight from upper-left (-78, 86, -66), dimmed smoothly under clouds
                vec3 L = vec3(-0.5831, 0.6429, -0.4934);
                vec3 H = normalize(L + V);

                float rawNdotl = dot(N, L);
                float ndotl = max(rawNdotl, 0.0);
                float ndotv = max(dot(N, V), 0.001);
                float ndoth = max(dot(N, H), 0.0);
                float vdoth = clamp(dot(V, H), 0.0, 1.0);
                float shadow = (ndotl > 0.002 || skinWrapMask > 0.5) ? sampleShadowPCF(vLightPos, max(ndotl, 0.02), dist) : 0.0;
                shadow = mix(shadow, 1.0, wOvercast * 0.78);

                vec3 sunCol = mix(vec3(1.88, 1.68, 1.36), vec3(0.38, 0.43, 0.52), wOvercast * 0.82);
                vec3 diffLight = vec3(ndotl);
                if (skinWrapMask > 0.5) {
                    // Pre-integrated RGB human skin wrap diffuse (soft warm capillary red wrap across shadow terminator)
                    vec3 skinWrap = vec3(
                        pow(clamp(rawNdotl * 0.65 + 0.35, 0.0, 1.0), 1.42),
                        pow(clamp(rawNdotl * 0.78 + 0.22, 0.0, 1.0), 1.70),
                        pow(clamp(rawNdotl * 0.88 + 0.12, 0.0, 1.0), 2.02)
                    );
                    diffLight = mix(vec3(ndotl), skinWrap, 0.72);
                }
                vec3 diffuse = albedo * (1.0 - metalness * 0.65) * sunCol * (diffLight * shadow);

                // Physically-inspired GGX-style specular + Schlick Fresnel sheen
                float a = roughness * roughness;
                float a2 = max(a * a, 0.004);
                float denom = ndoth * ndoth * (a2 - 1.0) + 1.0;
                float ndf = a2 / (3.14159 * denom * denom + 0.0001);
                float fv = clamp(1.0 - vdoth, 0.0, 1.0);
                float fv2 = fv * fv;
                vec3 F0 = mix(vec3(0.04), albedo, metalness);
                vec3 F = F0 + (1.0 - F0) * (fv2 * fv2 * fv);
                float specVis = 0.25 / max(ndotl * ndotv + 0.22, 0.22);
                vec3 specular = min(ndf * specVis * F, vec3(2.2)) * sunCol * (ndotl * shadow);

                // Subsurface back-lighting on foliage, golden wheat sheaves & warm human skin
                vec3 sss = vec3(0.0);
                if (uTranslucency > 0.01) {
                    vec3 backDir = normalize(-L + N * 0.38);
                    float backGlow = pow(clamp(dot(V, backDir), 0.0, 1.0), 2.8);
                    float sunSide = 0.35 + 0.65 * shadow;
                    sss = albedo * sssTint * (backGlow * uTranslucency * sunSide * 0.72 * (1.0 - wOvercast * 0.72));
                }

                // Cool skylight fill + warm olive ground bounce + Fresnel sky glaze + subtle horizon rim
                float hemiT = N.y * 0.5 + 0.5;
                vec3 overcastSkyFill = mix(vec3(0.30, 0.35, 0.42), vec3(0.46, 0.52, 0.60), wSnowFall * 0.75 + wFogBoost * 0.35);
                vec3 skyFill = mix(vec3(0.25, 0.33, 0.45), overcastSkyFill, wOvercast);
                vec3 overcastGroundB = mix(vec3(0.11, 0.12, 0.14), vec3(0.26, 0.30, 0.36), wSnow * 0.85);
                vec3 groundBounce = mix(vec3(0.11, 0.12, 0.06), overcastGroundB, max(wOvercast, wSnow));
                vec3 hemiAmbient = mix(groundBounce, skyFill, hemiT) * albedo;
                float nv1 = clamp(1.0 - ndotv, 0.0, 1.0);
                float nv2 = nv1 * nv1;
                float skyFresnel = (nv2 * nv2) * (1.0 - roughness) * 0.28 * (1.0 + wWet * 1.15);
                vec3 envCol = mix(vec3(0.32, 0.40, 0.52), vec3(0.42, 0.48, 0.56), wOvercast);
                vec3 envGlaze = mix(envCol, albedo, metalness) * skyFresnel * (0.45 + 0.55 * hemiT);
                vec3 rim = albedo * vec3(0.11, 0.13, 0.17) * max(dot(N, vec3(0.648, 0.432, 0.627)), 0.0);
                vec3 clothSheen = albedo * vec3(0.42, 0.39, 0.35) * (nv2 * nv1) * woolSheenMask * (0.35 + 0.65 * hemiT);
                vec3 grassSheen = albedo * vec3(0.26, 0.32, 0.14) * (nv2 * nv1) * grassSheenMask * (0.30 + 0.70 * ndotl * shadow);
                vec3 lightningLight = vec3(0.85, 0.94, 1.25) * wFlash * (0.42 + 0.58 * hemiT) * albedo;

                vec3 hdr = hemiAmbient + envGlaze + diffuse + specular + sss + rim + clothSheen + grassSheen + lightningLight;

                // Warm sunlit European aerial perspective haze matching sky horizon (+ unified dynamic weather fog)
                float effFogScale = fogScale * (1.0 + wFogBoost * 2.55);
                float fogDist = dist * effFogScale;
                float maxFog = mix(0.36, 0.86, wFogBoost);
                float fogAmt = clamp(1.0 - exp(-(fogDist * fogDist)), 0.0, maxFog);
                vec3 weatherFog = mix(vec3(0.64, 0.68, 0.72), vec3(0.34, 0.39, 0.46), clamp(wRain * 1.15, 0.0, 1.0));
                weatherFog = mix(weatherFog, vec3(0.70, 0.75, 0.82), clamp(wSnowFall * 1.15, 0.0, 1.0));
                weatherFog += vec3(0.34, 0.40, 0.54) * wFlash;
                vec3 fogCol = mix(vec3(0.60, 0.58, 0.50), weatherFog, clamp(max(wOvercast, wFogBoost), 0.0, 1.0));
                hdr = mix(hdr, fogCol, fogAmt);

                vec3 mapped = acesFilm(hdr * 0.96);
                float luma = dot(mapped, vec3(0.299, 0.587, 0.114));
                mapped = clamp(mix(vec3(luma), mapped, 1.08), 0.0, 1.0);
                float outAlpha = 1.0;
                if (uIsGround > 1.5) {
                    float fadeX = 1.0 - smoothstep(64.0, 72.0, abs(vWorldPos.x));
                    float fadeZ = 1.0 - smoothstep(55.0, 62.0, abs(vWorldPos.z));
                    outAlpha = fadeX * fadeZ;
                    if (outAlpha < 0.008) discard;
                } else if (uIsGround < -0.5 && uIsGround > -2.5) {
                    outAlpha = roadAlpha;
                }
                gl_FragColor = vec4(pow(mapped, vec3(0.4545)), outAlpha);
            }
        """

        private const val SMOKE_VS = """
            attribute vec3 aPos;
            attribute vec3 aNormal;
            uniform mat4 uVP;
            uniform vec3 uSmokePos;
            uniform vec3 uSmokeScale;
            varying vec3 vNormal;
            void main() {
                vNormal = normalize(aNormal);
                vec3 wp = uSmokePos + aPos * uSmokeScale;
                gl_Position = uVP * vec4(wp, 1.0);
            }
        """

        private const val SMOKE_FS = """
            precision highp float;
            uniform float uSmokeAlpha;
            uniform vec4 uWeatherA;
            varying vec3 vNormal;
            void main() {
                float sunRim = max(dot(normalize(vNormal), vec3(-0.5831, 0.6429, -0.4934)), 0.0) * (1.0 - uWeatherA.x * 0.75);
                float shade = 0.72 + 0.18 * clamp(vNormal.y * 0.5 + 0.5, 0.0, 1.0) + 0.14 * sunRim;
                vec3 smokeCol = mix(vec3(0.92, 0.90, 0.86), vec3(0.68, 0.72, 0.77), uWeatherA.x * 0.75);
                gl_FragColor = vec4(smokeCol * shade, uSmokeAlpha);
            }
        """
    }
}
