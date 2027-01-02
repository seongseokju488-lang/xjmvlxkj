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

class AnnoGlRenderer(
    private val appContext: Context,
    private val targetMapMode: WorldMapMode = WorldGeography.currentMapMode
) : GLSurfaceView.Renderer {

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
    val seasonSim = SeasonSimulation()
    private val seasonParticles = SeasonParticleRenderer()
    private val smelterFireRenderer = SmelterFireRenderer()
    private val volcanoEffectRenderer = VolcanoEffectRenderer()

    @Volatile private var pendingVillage: PreparedVillage? = null
    @Volatile private var pendingCoreWorld: WorldCoreData? = null
    @Volatile private var pendingStage1Batch: WorldDetailBatch? = null
    @Volatile private var pendingStage2Batch: WorldDetailBatch? = null
    @Volatile private var pendingDetailBatch: WorldDetailBatch? = null
    @Volatile private var pendingWorldPbr: WorldPbrBitmaps? = null
    @Volatile private var isBuildingVillage = false
    @Volatile private var surfaceGen = 0
    @Volatile private var prebuildingGen = -1
    @Volatile private var pbrBuildingGen = -1
    @Volatile private var worldStageBuildingGen = -1
    private var stage2RequestedGen = -1
    @Volatile private var worldPbrFailed = false
    private var worldStageUploaded = 0
    private var worldStageUploadingIndex = -1
    private var worldPbrUploading = false
    @Volatile private var worldStageFailMask = 0
    private var stagingVillage: PreparedVillage? = null
    private var stagingMatIdx = 0
    private var stagingMaxAniso = 1f
    private val stagedMaterials = LinkedHashMap<MatId, MaterialGl>(26)
    private var uploadScratch: ByteBuffer? = null
    private var villageUploaded = false
    @Volatile private var expansionUploaded = false
    private var firstFramePresented = false
    private var skyShadersReady = false
    private var villageShadersReady = false
    private var expansionTerrainShadersReady = false
    private var expansionShadersReady = false

    @Volatile var isSceneReady: Boolean = false
        private set
    @Volatile var loadingProgress: Float = 0f
        private set
    @Volatile var loadingStageIndex: Int = 0
        private set

    private val isEmulatorDevice: Boolean = detectEmulator()

    // Anno 1800 elevated 3/4 isometric camera matching original diorama framing
    private fun defaultSpawnX(): Float = when (targetMapMode) {
        WorldMapMode.CENTRAL_SEA -> CentralSeaSpec.SPAWN_X
        WorldMapMode.FOUR_CONTINENTS -> FourContinentsSpec.SPAWN_X
        WorldMapMode.DONUT_CONTINENT -> DonutContinentSpec.SPAWN_X
        else -> 2.5f
    }
    private fun defaultSpawnZ(): Float = when (targetMapMode) {
        WorldMapMode.CENTRAL_SEA -> CentralSeaSpec.SPAWN_Z
        WorldMapMode.FOUR_CONTINENTS -> FourContinentsSpec.SPAWN_Z
        WorldMapMode.DONUT_CONTINENT -> DonutContinentSpec.SPAWN_Z
        else -> 8.5f
    }
    private fun defaultSpawnDistance(fallback: Float = 102f): Float = when (targetMapMode) {
        WorldMapMode.CENTRAL_SEA -> CentralSeaSpec.SPAWN_DISTANCE
        WorldMapMode.FOUR_CONTINENTS -> FourContinentsSpec.SPAWN_DISTANCE
        WorldMapMode.DONUT_CONTINENT -> DonutContinentSpec.SPAWN_DISTANCE
        else -> fallback
    }
    private val initialTargetX = defaultSpawnX()
    private val initialTargetZ = defaultSpawnZ()
    private val initialDistance = defaultSpawnDistance(102f)

    // 64-bit Double camera coordinates eliminate Float32 ULP quantization stalls at large world
    // coordinates (e.g., Central Sea +/-25,000..63,000 or Real Earth +/-504,000) during close-zoom panning.
    private val cameraLock = Any()
    @Volatile private var desiredTargetXVal = initialTargetX.toDouble()
    @Volatile private var desiredTargetZVal = initialTargetZ.toDouble()
    @Volatile private var desiredDistanceVal = initialDistance
    @Volatile private var desiredYawVal = 0f

    var desiredTargetX: Float
        get() = desiredTargetXVal.toFloat()
        set(value) {
            synchronized(cameraLock) { desiredTargetXVal = value.toDouble() }
        }
    var desiredTargetZ: Float
        get() = desiredTargetZVal.toFloat()
        set(value) {
            synchronized(cameraLock) { desiredTargetZVal = value.toDouble() }
        }
    var desiredDistance: Float
        get() = desiredDistanceVal
        set(value) {
            synchronized(cameraLock) { desiredDistanceVal = value }
        }
    var desiredYaw: Float
        get() = desiredYawVal
        set(value) {
            synchronized(cameraLock) { desiredYawVal = value }
        }

    internal val desiredTargetXDouble: Double
        get() = desiredTargetXVal
    internal val desiredTargetZDouble: Double
        get() = desiredTargetZVal

    @Volatile var currentTargetX = initialTargetX
        private set
    @Volatile var currentTargetZ = initialTargetZ
        private set
    @Volatile var currentDistance = initialDistance
        private set
    @Volatile internal var currentTargetXDouble = initialTargetX.toDouble()
        private set
    @Volatile internal var currentTargetZDouble = initialTargetZ.toDouble()
        private set

    private var targetXDouble = initialTargetX.toDouble()
    private var targetZDouble = initialTargetZ.toDouble()
    private var targetX = initialTargetX
    private var targetY = 0f
    private var targetZ = initialTargetZ
    private var distance = initialDistance
    private var yaw = 0f
    private val pitch = 0.84f
    private val cosPitch = cos(pitch)
    private val sinPitch = sin(pitch)

    @Volatile private var viewWidth = 1280
    @Volatile private var viewHeight = 720
    private val shadowSize = if (isEmulatorDevice) 1024 else 2048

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
    private var uSkySeason = -1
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
    private var uSeason = -1
    private var uMainWrapClipX = -1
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
    private var cargoWoodVbo = 0
    private var cargoWoodVertCount = 0
    private var cargoLoadVbo = 0
    private var cargoLoadVertCount = 0
    private var cargoTrimVbo = 0
    private var cargoTrimVertCount = 0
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

    // Real-time 60fps GPU-skinned Sword-Only Royal Infantrymen training inside the Anno Infantry Barracks
    private var infantryBodyVbo = 0
    private var infantryBodyVertCount = 0
    private var infantryCoatVbo = 0
    private var infantryCoatVertCount = 0
    private var infantryMetalVbo = 0
    private var infantryMetalVertCount = 0
    private var infantryUploaded = false
    private var barracksInfantry: List<BarracksInfantryActor> = emptyList()

    // Real-time 60fps GPU-skinned Archers (with flying arrows), Spearmen & Mounted Cavalry
    private var archerBodyVbo = 0; private var archerBodyCount = 0
    private var archerCoatVbo = 0; private var archerCoatCount = 0
    private var archerMetalVbo = 0; private var archerMetalCount = 0
    private var archerArrowVbo = 0; private var archerArrowCount = 0
    private var spearBodyVbo = 0; private var spearBodyCount = 0
    private var spearCoatVbo = 0; private var spearCoatCount = 0
    private var spearMetalVbo = 0; private var spearMetalCount = 0
    // Live swinging dark-brown double citadel gate doors, external spear guards & gate-passing traffic
    private val citadelGateSystem = CitadelGateSystem()
    private var citadelGateMapMode: WorldMapMode? = null
    private var citadelGateHeightsSynced = false
    private var gateDoorWoodVbo = 0; private var gateDoorWoodCount = 0
    private var gateDoorMetalVbo = 0; private var gateDoorMetalCount = 0
    private val gateRotScratch = FloatArray(2)
    private var cavHorseVbo = 0; private var cavHorseCount = 0
    private var cavDetailVbo = 0; private var cavDetailCount = 0
    private var cavCoatVbo = 0; private var cavCoatCount = 0
    private var cavMetalVbo = 0; private var cavMetalCount = 0
    private var stableHorseCoatVbo = 0; private var stableHorseCoatCount = 0
    private var stableHorseDetailVbo = 0; private var stableHorseDetailCount = 0
    private var stableHorseGlintVbo = 0; private var stableHorseGlintCount = 0
    private var trebuchetWoodVbo = 0; private var trebuchetWoodCount = 0
    private var trebuchetMetalVbo = 0; private var trebuchetMetalCount = 0
    private var trebuchetBoulderVbo = 0; private var trebuchetBoulderCount = 0
    private var siegeEngBodyVbo = 0; private var siegeEngBodyCount = 0
    private var siegeEngCoatVbo = 0; private var siegeEngCoatCount = 0
    private var siegeEngMetalVbo = 0; private var siegeEngMetalCount = 0
    private var marketCitBodyVbo = 0; private var marketCitBodyCount = 0
    private var marketCitCoatVbo = 0; private var marketCitCoatCount = 0
    private var marketCitMetalVbo = 0; private var marketCitMetalCount = 0
    private var smelterWorkBodyVbo = 0; private var smelterWorkBodyCount = 0
    private var smelterWorkCoatVbo = 0; private var smelterWorkCoatCount = 0
    private var smelterWorkMetalVbo = 0; private var smelterWorkMetalCount = 0
    private var orchardPickBodyVbo = 0; private var orchardPickBodyCount = 0
    private var orchardPickCoatVbo = 0; private var orchardPickCoatCount = 0
    private var orchardPickMetalVbo = 0; private var orchardPickMetalCount = 0
    private var sawmillWheelWoodVbo = 0; private var sawmillWheelWoodCount = 0
    private var sawmillWheelMetalVbo = 0; private var sawmillWheelMetalCount = 0
    private var sawmillWorkBodyVbo = 0; private var sawmillWorkBodyCount = 0
    private var sawmillWorkCoatVbo = 0; private var sawmillWorkCoatCount = 0
    private var sawmillWorkMetalVbo = 0; private var sawmillWorkMetalCount = 0
    private var clinicStaffBodyVbo = 0; private var clinicStaffBodyCount = 0
    private var clinicStaffCoatVbo = 0; private var clinicStaffCoatCount = 0
    private var clinicStaffMetalVbo = 0; private var clinicStaffMetalCount = 0
    private var warehouseWorkBodyVbo = 0; private var warehouseWorkBodyCount = 0
    private var warehouseWorkCoatVbo = 0; private var warehouseWorkCoatCount = 0
    private var warehouseWorkMetalVbo = 0; private var warehouseWorkMetalCount = 0
    private var harborWorkBodyVbo = 0; private var harborWorkBodyCount = 0
    private var harborWorkCoatVbo = 0; private var harborWorkCoatCount = 0
    private var harborWorkMetalVbo = 0; private var harborWorkMetalCount = 0
    private var shipyardWorkBodyVbo = 0; private var shipyardWorkBodyCount = 0
    private var shipyardWorkCoatVbo = 0; private var shipyardWorkCoatCount = 0
    private var shipyardWorkMetalVbo = 0; private var shipyardWorkMetalCount = 0
    private var potteryWorkBodyVbo = 0; private var potteryWorkBodyCount = 0
    private var potteryWorkCoatVbo = 0; private var potteryWorkCoatCount = 0
    private var potteryWorkMetalVbo = 0; private var potteryWorkMetalCount = 0
    private var mushroomWorkBodyVbo = 0; private var mushroomWorkBodyCount = 0
    private var mushroomWorkCoatVbo = 0; private var mushroomWorkCoatCount = 0
    private var mushroomWorkMetalVbo = 0; private var mushroomWorkMetalCount = 0
    private var silkwormWorkBodyVbo = 0; private var silkwormWorkBodyCount = 0
    private var silkwormWorkCoatVbo = 0; private var silkwormWorkCoatCount = 0
    private var silkwormWorkPropVbo = 0; private var silkwormWorkPropCount = 0
    private var weavingWorkBodyVbo = 0; private var weavingWorkBodyCount = 0
    private var weavingWorkCoatVbo = 0; private var weavingWorkCoatCount = 0
    private var weavingWorkPropVbo = 0; private var weavingWorkPropCount = 0
    private var garmentWorkBodyVbo = 0; private var garmentWorkBodyCount = 0
    private var garmentWorkCoatVbo = 0; private var garmentWorkCoatCount = 0
    private var garmentWorkPropVbo = 0; private var garmentWorkPropCount = 0
    private var saltWorkBodyVbo = 0; private var saltWorkBodyCount = 0
    private var saltWorkCoatVbo = 0; private var saltWorkCoatCount = 0
    private var saltWorkPropVbo = 0; private var saltWorkPropCount = 0
    private var caneWorkBodyVbo = 0; private var caneWorkBodyCount = 0
    private var caneWorkCoatVbo = 0; private var caneWorkCoatCount = 0
    private var caneWorkPropVbo = 0; private var caneWorkPropCount = 0
    private var vineyardWorkBodyVbo = 0; private var vineyardWorkBodyCount = 0
    private var vineyardWorkCoatVbo = 0; private var vineyardWorkCoatCount = 0
    private var vineyardWorkPropVbo = 0; private var vineyardWorkPropCount = 0
    private var wineryWorkBodyVbo = 0; private var wineryWorkBodyCount = 0
    private var wineryWorkCoatVbo = 0; private var wineryWorkCoatCount = 0
    private var wineryWorkPropVbo = 0; private var wineryWorkPropCount = 0
    private var armorWorkBodyVbo = 0; private var armorWorkBodyCount = 0
    private var armorWorkCoatVbo = 0; private var armorWorkCoatCount = 0
    private var armorWorkPropVbo = 0; private var armorWorkPropCount = 0
    private var arrowWorkBodyVbo = 0; private var arrowWorkBodyCount = 0
    private var arrowWorkCoatVbo = 0; private var arrowWorkCoatCount = 0
    private var arrowWorkPropVbo = 0; private var arrowWorkPropCount = 0
    private var pikeWorkBodyVbo = 0; private var pikeWorkBodyCount = 0
    private var pikeWorkCoatVbo = 0; private var pikeWorkCoatCount = 0
    private var pikeWorkPropVbo = 0; private var pikeWorkPropCount = 0
    private var cannonWorkBodyVbo = 0; private var cannonWorkBodyCount = 0
    private var cannonWorkCoatVbo = 0; private var cannonWorkCoatCount = 0
    private var cannonWorkPropVbo = 0; private var cannonWorkPropCount = 0
    private var universityWorkBodyVbo = 0; private var universityWorkBodyCount = 0
    private var universityWorkCoatVbo = 0; private var universityWorkCoatCount = 0
    private var universityWorkPropVbo = 0; private var universityWorkPropCount = 0
    private var researchWorkBodyVbo = 0; private var researchWorkBodyCount = 0
    private var researchWorkCoatVbo = 0; private var researchWorkCoatCount = 0
    private var researchWorkPropVbo = 0; private var researchWorkPropCount = 0
    private var sanctuaryWorkBodyVbo = 0; private var sanctuaryWorkBodyCount = 0
    private var sanctuaryWorkCoatVbo = 0; private var sanctuaryWorkCoatCount = 0
    private var sanctuaryWorkPropVbo = 0; private var sanctuaryWorkPropCount = 0
    private var brickFactoryWorkBodyVbo = 0; private var brickFactoryWorkBodyCount = 0
    private var brickFactoryWorkCoatVbo = 0; private var brickFactoryWorkCoatCount = 0
    private var brickFactoryWorkPropVbo = 0; private var brickFactoryWorkPropCount = 0
    private var engineerCampWorkBodyVbo = 0; private var engineerCampWorkBodyCount = 0
    private var engineerCampWorkCoatVbo = 0; private var engineerCampWorkCoatCount = 0
    private var engineerCampWorkPropVbo = 0; private var engineerCampWorkPropCount = 0
    private var scoutCampWorkBodyVbo = 0; private var scoutCampWorkBodyCount = 0
    private var scoutCampWorkCoatVbo = 0; private var scoutCampWorkCoatCount = 0
    private var scoutCampWorkPropVbo = 0; private var scoutCampWorkPropCount = 0
    private var tavernWorkBodyVbo = 0; private var tavernWorkBodyCount = 0
    private var tavernWorkCoatVbo = 0; private var tavernWorkCoatCount = 0
    private var tavernWorkPropVbo = 0; private var tavernWorkPropCount = 0
    private var archaeologyWorkBodyVbo = 0; private var archaeologyWorkBodyCount = 0
    private var archaeologyWorkCoatVbo = 0; private var archaeologyWorkCoatCount = 0
    private var archaeologyWorkPropVbo = 0; private var archaeologyWorkPropCount = 0
    private var tradingPostWorkBodyVbo = 0; private var tradingPostWorkBodyCount = 0
    private var tradingPostWorkCoatVbo = 0; private var tradingPostWorkCoatCount = 0
    private var tradingPostWorkMetalVbo = 0; private var tradingPostWorkMetalCount = 0
    private var butterflyVbo = 0; private var butterflyCount = 0
    private var beeVbo = 0; private var beeCount = 0
    private var fishSleekVbo = 0; private var fishSleekCount = 0
    private var fishDeepVbo = 0; private var fishDeepCount = 0
    private var fishKoiVbo = 0; private var fishKoiCount = 0
    private var fishSturgeonVbo = 0; private var fishSturgeonCount = 0
    private var fishRayVbo = 0; private var fishRayCount = 0
    private var fishWhaleVbo = 0; private var fishWhaleCount = 0
    private var fishSharkVbo = 0; private var fishSharkCount = 0
    private var wildlifeBearVbo = 0; private var wildlifeBearCount = 0
    private var wildlifeRabbitVbo = 0; private var wildlifeRabbitCount = 0
    private var militaryUnitsUploaded = false
    private var archeryActors: List<ArcheryActor> = emptyList()
    private var spearmanActors: List<SpearmanActor> = emptyList()
    private var cavalryActors: List<CavalryActor> = emptyList()
    private var stableHorseActors: List<StableHorseActor> = emptyList()
    private var trebuchetActors: List<TrebuchetActor> = emptyList()
    private var siegeEngineerActors: List<SiegeEngineerActor> = emptyList()
    private var marketCitizenActors: List<MarketCitizenActor> = emptyList()
    private val marketCitizenSim = MarketplaceCitizenSim()
    private var smelterWorkerActors: List<SmelterWorkerActor> = emptyList()
    private var orchardPickerActors: List<OrchardPickerActor> = emptyList()
    private var sawmillWorkerActors: List<SawmillWorkerActor> = emptyList()
    private var clinicStaffActors: List<ClinicStaffActor> = emptyList()
    private var warehouseWorkerActors: List<WarehouseWorkerActor> = emptyList()
    private var harborWorkerActors: List<HarborWorkerActor> = emptyList()
    private var shipyardWorkerActors: List<ShipyardWorkerActor> = emptyList()
    private var potteryWorkerActors: List<PotteryWorkerActor> = emptyList()
    private var mushroomWorkerActors: List<MushroomWorkerActor> = emptyList()
    private var silkwormWorkerActors: List<SilkwormWorkerActor> = emptyList()
    private var weavingWorkerActors: List<WeavingWorkerActor> = emptyList()
    private var garmentWorkerActors: List<GarmentWorkerActor> = emptyList()
    private var saltWorkerActors: List<SaltWorkerActor> = emptyList()
    private var caneWorkerActors: List<CaneWorkerActor> = emptyList()
    private var vineyardWorkerActors: List<VineyardWorkerActor> = emptyList()
    private var wineryWorkerActors: List<WineryWorkerActor> = emptyList()
    private var armorWorkerActors: List<ArmorWorkerActor> = emptyList()
    private var arrowWorkerActors: List<ArrowWorkerActor> = emptyList()
    private var pikeWorkerActors: List<PikeWorkerActor> = emptyList()
    private var cannonWorkerActors: List<CannonWorkerActor> = emptyList()
    private var universityScholarActors: List<UniversityScholarActor> = emptyList()
    private var researchScientistActors: List<ResearchScientistActor> = emptyList()
    private var sanctuaryClergyActors: List<SanctuaryClergyActor> = emptyList()
    private var brickFactoryWorkerActors: List<BrickFactoryWorkerActor> = emptyList()
    private var engineerCampWorkerActors: List<EngineerCampWorkerActor> = emptyList()
    private var scoutCampWorkerActors: List<ScoutCampWorkerActor> = emptyList()
    private var tavernActors: List<TavernActor> = emptyList()
    private var archaeologyActors: List<ArchaeologyActor> = emptyList()
    private var tradingPostWorkerActors: List<TradingPostWorkerActor> = emptyList()
    private var pollinatorSwarms: List<PollinatorSwarm> = emptyList()
    private var pollinatorSwarmBaseY: FloatArray = FloatArray(0)
    private var fishSchools: List<FishSchool> = emptyList()
    private var oceanMegafaunaSchools: List<FishSchool> = emptyList()
    private var oceanPodDeepEnough: BooleanArray = BooleanArray(0)
    private var wildlifeGroups: List<WildlifeGroup> = emptyList()
    private var wildlifeGroupBaseY: FloatArray = FloatArray(0)
    private var wildlifeVisGroupIdx: IntArray = IntArray(64)

    // Dynamic living village actors & zero-allocation organic locomotion simulators
    private var sheepActors: List<SheepActor> = emptyList()
    private var villagerActors: List<VillagerActor> = emptyList()
    private val creatureSim = LivingCreatureSim()
    private val carriageSim = CarriageSim()
    private val pigSim = LivingPigSim()
    private val cowSim = LivingCowSim()
    private val chickenSim = LivingChickenSim()
    private val smokePuffs = ArrayList<SmokePuff>()

    // Main-pass GL state cache (eliminates redundant texture/uniform/VBO JNI calls every frame)
    private var cachedDiffTex = -1
    private var cachedBumpTex = -1
    private var cachedBumpVal = Float.NaN
    private var cachedMetalVal = Float.NaN
    private var cachedTransVal = Float.NaN
    private var cachedMainVbo = -1
    private var cachedWindStrength = Float.NaN
    private var cachedIsGround = Float.NaN
    private val glIdScratch = IntArray(1)
    private val materialByOrdinal = arrayOfNulls<MaterialGl>(MatId.entries.size)

    // Current-frame camera eye position & stationary terrain-clearance cache (eliminates 10+ terrain queries/frame when idle)
    private var frameCamX = 0f
    private var frameCamY = 0f
    private var frameCamZ = 0f
    private var frameCamXD = 0.0
    private var frameCamYD = 0.0
    private var frameCamZD = 0.0
    private var frameFarClipD = 30000.0
    private val vpMatWrap = FloatArray(16)
    private var lastSurfX = Double.NaN
    private var lastSurfZ = Double.NaN
    private var lastSurfExpanded = false
    private var lastSurfMode: WorldMapMode? = null
    private var cachedSurfY = 0f
    private var lastSafeTx = Double.NaN
    private var lastSafeTy = Float.NaN
    private var lastSafeTz = Double.NaN
    private var lastSafeYaw = Float.NaN
    private var lastSafeDist = Float.NaN
    private var lastSafeExpanded = false
    private var lastSafeMode: WorldMapMode? = null
    private var cachedSafeDist = 0f

    private fun isSiteWithinRange(ox: Float, oz: Float, maxDist: Float): Boolean {
        val dx = ox - frameCamX
        val dz = oz - frameCamZ
        return dx * dx + dz * dz <= maxDist * maxDist
    }

    private fun resetMainGlStateCache() {
        cachedDiffTex = -1
        cachedBumpTex = -1
        cachedBumpVal = Float.NaN
        cachedMetalVal = Float.NaN
        cachedTransVal = Float.NaN
        cachedMainVbo = -1
        cachedWindStrength = Float.NaN
        cachedIsGround = Float.NaN
    }

    private fun setWindStrength(windAmt: Float) {
        if (windAmt != cachedWindStrength) {
            cachedWindStrength = windAmt
            GLES20.glUniform1f(uWindStrength, windAmt)
        }
    }

    private fun setIsGround(mode: Float) {
        if (mode != cachedIsGround) {
            cachedIsGround = mode
            GLES20.glUniform1f(uIsGround, mode)
        }
    }

    // Reusable per-frame actor scratch buffers (eliminates ~200+ FloatArray heap allocations per frame!)
    private var actScratchCap = 48
    private var actF0 = FloatArray(48); private var actF1 = FloatArray(48); private var actF2 = FloatArray(48)
    private var actF3 = FloatArray(48); private var actF4 = FloatArray(48); private var actF5 = FloatArray(48)
    private var actF6 = FloatArray(48); private var actF7 = FloatArray(48); private var actF8 = FloatArray(48)
    private var actF9 = FloatArray(48); private var actF10 = FloatArray(48); private var actF11 = FloatArray(48)
    private var actF12 = FloatArray(48); private var actF13 = FloatArray(48); private var actF14 = FloatArray(48)
    private var actF15 = FloatArray(48)
    private var actB0 = BooleanArray(48)

    private fun ensureActorScratch(n: Int) {
        if (n <= actScratchCap) return
        val cap = max(n, actScratchCap * 2)
        actScratchCap = cap
        actF0 = FloatArray(cap); actF1 = FloatArray(cap); actF2 = FloatArray(cap)
        actF3 = FloatArray(cap); actF4 = FloatArray(cap); actF5 = FloatArray(cap)
        actF6 = FloatArray(cap); actF7 = FloatArray(cap); actF8 = FloatArray(cap)
        actF9 = FloatArray(cap); actF10 = FloatArray(cap); actF11 = FloatArray(cap)
        actF12 = FloatArray(cap); actF13 = FloatArray(cap); actF14 = FloatArray(cap)
        actF15 = FloatArray(cap)
        actB0 = BooleanArray(cap)
    }

    // Hoisted immutable waypoint loops for all animated Aurelia crews (zero per-frame array allocations!)
    private val marketOuterLoop = arrayOf(
        floatArrayOf(-10.4f, -6.2f), floatArrayOf(-10.4f, 1.4f), floatArrayOf(-10.4f, 9.8f),
        floatArrayOf(-5.6f, 10.6f), floatArrayOf(5.6f, 10.6f), floatArrayOf(10.4f, 9.8f),
        floatArrayOf(10.4f, 1.4f), floatArrayOf(10.4f, -6.2f), floatArrayOf(0.0f, -6.4f)
    )
    private val marketInnerLoop = arrayOf(
        floatArrayOf(-6.4f, -4.4f), floatArrayOf(-6.4f, 6.8f), floatArrayOf(6.4f, 6.8f), floatArrayOf(6.4f, -4.4f)
    )
    private val smelterHaulerLoopA = arrayOf(
        floatArrayOf(-11.2f, 2.2f), floatArrayOf(-11.2f, 11.4f), floatArrayOf(2.4f, 11.4f), floatArrayOf(2.4f, 6.2f)
    )
    private val smelterHaulerLoopB = arrayOf(
        floatArrayOf(11.4f, 7.6f), floatArrayOf(11.8f, 12.8f), floatArrayOf(3.2f, 12.8f), floatArrayOf(3.2f, 7.6f)
    )
    private val orchardGroveLoopA = arrayOf(
        floatArrayOf(0.0f, -10.5f), floatArrayOf(0.0f, 0.0f), floatArrayOf(14.8f, 0.0f),
        floatArrayOf(0.0f, 0.0f), floatArrayOf(0.0f, 10.5f), floatArrayOf(0.0f, 0.0f)
    )
    private val orchardGroveLoopB = arrayOf(
        floatArrayOf(-6.8f, -1.2f), floatArrayOf(0.0f, -1.2f), floatArrayOf(0.0f, 11.2f),
        floatArrayOf(-4.5f, 11.2f), floatArrayOf(0.0f, 11.2f), floatArrayOf(0.0f, -1.2f)
    )
    private val sawmillHaulerLoopA = arrayOf(
        floatArrayOf(1.0f, 1.8f), floatArrayOf(-7.2f, 1.8f), floatArrayOf(-7.2f, 11.5f), floatArrayOf(1.0f, 11.5f)
    )
    private val sawmillHaulerLoopB = arrayOf(
        floatArrayOf(11.5f, 1.8f), floatArrayOf(15.5f, 1.8f), floatArrayOf(15.5f, 11.8f), floatArrayOf(8.2f, 11.8f)
    )
    private val clinicPatrolLoopA = arrayOf(
        floatArrayOf(0.8f, 3.8f), floatArrayOf(7.2f, 3.8f), floatArrayOf(7.2f, 11.4f), floatArrayOf(1.2f, 11.4f)
    )
    private val clinicPatrolLoopB = arrayOf(
        floatArrayOf(-1.2f, 3.8f), floatArrayOf(-7.2f, 3.8f), floatArrayOf(-7.2f, 11.4f), floatArrayOf(-1.2f, 11.4f)
    )
    private val whLoopSmall = arrayOf(
        floatArrayOf(3.2f, 3.8f), floatArrayOf(3.2f, 7.4f), floatArrayOf(-2.4f, 7.4f), floatArrayOf(-2.4f, 3.8f)
    )
    private val whLoopMedium = arrayOf(
        floatArrayOf(-3.6f, 5.2f), floatArrayOf(4.2f, 5.2f), floatArrayOf(4.2f, 10.0f), floatArrayOf(-3.6f, 10.0f)
    )
    private val whLoopLargeW = arrayOf(
        floatArrayOf(-6.8f, 3.2f), floatArrayOf(-1.4f, 3.2f), floatArrayOf(-1.4f, 11.2f), floatArrayOf(-6.8f, 11.2f)
    )
    private val whLoopLargeE = arrayOf(
        floatArrayOf(1.6f, 3.2f), floatArrayOf(8.2f, 3.2f), floatArrayOf(8.2f, 11.2f), floatArrayOf(1.6f, 11.2f)
    )
    private val tpLoopQuayNorth = arrayOf(
        floatArrayOf(-8.5f, -14.5f), floatArrayOf(-3.2f, -14.5f), floatArrayOf(-3.2f, -3.5f), floatArrayOf(-8.5f, -3.5f)
    )
    private val tpLoopQuaySouth = arrayOf(
        floatArrayOf(-8.5f, 3.5f), floatArrayOf(-3.2f, 3.5f), floatArrayOf(-3.2f, 14.5f), floatArrayOf(-8.5f, 14.5f)
    )
    private val tpLoopPierNorth = arrayOf(
        floatArrayOf(3.5f, -13.2f), floatArrayOf(26.5f, -13.2f), floatArrayOf(26.5f, -10.8f), floatArrayOf(3.5f, -10.8f)
    )
    private val tpLoopPierSouth = arrayOf(
        floatArrayOf(3.5f, 10.8f), floatArrayOf(26.5f, 10.8f), floatArrayOf(26.5f, 13.2f), floatArrayOf(3.5f, 13.2f)
    )
    private val harborLoopQuayNorth = arrayOf(
        floatArrayOf(-8.5f, -15.5f), floatArrayOf(-3.2f, -15.5f), floatArrayOf(-3.2f, -2.5f), floatArrayOf(-8.5f, -2.5f)
    )
    private val harborLoopQuaySouth = arrayOf(
        floatArrayOf(-8.5f, 3.5f), floatArrayOf(-3.2f, 3.5f), floatArrayOf(-3.2f, 16.5f), floatArrayOf(-8.5f, 16.5f)
    )
    private val harborLoopCenterPier = arrayOf(
        floatArrayOf(5.8f, -1.2f), floatArrayOf(28.5f, -1.2f), floatArrayOf(28.5f, 1.2f), floatArrayOf(5.8f, 1.2f)
    )
    private val shipLoopYardNorth = arrayOf(
        floatArrayOf(-15.5f, -15.5f), floatArrayOf(-10.5f, -15.5f), floatArrayOf(-10.5f, -4.5f), floatArrayOf(-15.5f, -4.5f)
    )
    private val shipLoopYardSouth = arrayOf(
        floatArrayOf(-15.5f, 4.5f), floatArrayOf(-10.2f, 4.5f), floatArrayOf(-10.2f, 17.5f), floatArrayOf(-15.5f, 17.5f)
    )
    private val shipLoopFitPier = arrayOf(
        floatArrayOf(3.8f, 25.4f), floatArrayOf(24.5f, 25.4f), floatArrayOf(24.5f, 27.6f), floatArrayOf(3.8f, 27.6f)
    )
    private val potteryLoopKilnCart = arrayOf(
        floatArrayOf(0.0f, 1.5f), floatArrayOf(7.8f, 1.5f), floatArrayOf(7.8f, 8.6f), floatArrayOf(0.0f, 8.6f)
    )
    private val potteryLoopDryingYard = arrayOf(
        floatArrayOf(-9.2f, 1.5f), floatArrayOf(-1.6f, 1.5f), floatArrayOf(-1.6f, 8.8f), floatArrayOf(-9.2f, 8.8f)
    )
    private val mushroomLoopShedCart = arrayOf(
        floatArrayOf(1.2f, -0.8f), floatArrayOf(4.2f, -0.8f), floatArrayOf(4.2f, 8.8f), floatArrayOf(1.2f, 8.8f)
    )
    private val mushroomLoopLogYard = arrayOf(
        floatArrayOf(-7.6f, -1.2f), floatArrayOf(-1.6f, -1.2f), floatArrayOf(-1.6f, 6.8f), floatArrayOf(-7.6f, 6.8f)
    )
    private val silkwormLoop0 = arrayOf(floatArrayOf(-8.2f, -2.5f), floatArrayOf(2.4f, -2.5f), floatArrayOf(2.4f, 9.8f), floatArrayOf(-8.2f, 9.8f))
    private val silkwormLoop1 = arrayOf(floatArrayOf(2.5f, -5.0f), floatArrayOf(5.0f, -5.0f), floatArrayOf(5.0f, 8.2f), floatArrayOf(2.5f, 8.2f))
    private val weavingLoop0 = arrayOf(floatArrayOf(-6.8f, -2.2f), floatArrayOf(3.2f, -2.2f), floatArrayOf(3.2f, 10.2f), floatArrayOf(-6.8f, 10.2f))
    private val weavingLoop1 = arrayOf(floatArrayOf(-8.2f, -3.5f), floatArrayOf(-2.0f, -3.5f), floatArrayOf(-2.0f, 9.2f), floatArrayOf(-8.2f, 9.2f))
    private val garmentLoop0 = arrayOf(floatArrayOf(-4.8f, -1.6f), floatArrayOf(4.8f, -1.6f), floatArrayOf(4.8f, 9.8f), floatArrayOf(-4.8f, 9.8f))
    private val garmentLoop1 = arrayOf(floatArrayOf(-5.6f, 0.2f), floatArrayOf(5.6f, 0.2f), floatArrayOf(5.6f, 8.6f), floatArrayOf(-5.6f, 8.6f))
    private val saltLoop0 = arrayOf(floatArrayOf(-16.0f, 13.8f), floatArrayOf(7.8f, 13.8f), floatArrayOf(7.8f, 6.2f), floatArrayOf(-16.0f, 6.2f))
    private val saltLoop1 = arrayOf(floatArrayOf(-8.8f, -13.4f), floatArrayOf(8.2f, -13.4f), floatArrayOf(8.2f, 4.2f), floatArrayOf(-8.8f, 4.2f))
    private val caneLoop0 = arrayOf(floatArrayOf(-4.2f, 1.2f), floatArrayOf(6.2f, 1.2f), floatArrayOf(6.2f, -3.4f), floatArrayOf(-4.2f, -3.4f))
    private val caneLoop1 = arrayOf(floatArrayOf(-6.8f, -1.0f), floatArrayOf(14.5f, -1.0f), floatArrayOf(14.5f, -5.0f), floatArrayOf(-6.8f, -5.0f))
    private val vineyardLoop0 = arrayOf(floatArrayOf(-5.2f, 2.5f), floatArrayOf(2.4f, 2.5f), floatArrayOf(2.4f, 13.5f), floatArrayOf(-5.2f, 13.5f))
    private val vineyardLoop1 = arrayOf(floatArrayOf(2.2f, -11.8f), floatArrayOf(2.2f, 12.6f), floatArrayOf(-3.4f, 12.6f), floatArrayOf(-3.4f, -11.8f))
    private val wineryLoop0 = arrayOf(floatArrayOf(-5.0f, -2.5f), floatArrayOf(5.0f, -2.5f), floatArrayOf(5.0f, 6.2f), floatArrayOf(-5.0f, 6.2f))
    private val wineryLoop1 = arrayOf(floatArrayOf(-8.2f, 0.2f), floatArrayOf(7.2f, 0.2f), floatArrayOf(7.2f, 5.2f), floatArrayOf(-8.2f, 5.2f))
    private val armorLoop0 = arrayOf(floatArrayOf(-3.2f, 3.0f), floatArrayOf(3.8f, 3.0f), floatArrayOf(3.8f, -1.6f), floatArrayOf(-3.2f, -1.6f))
    private val armorLoop1 = arrayOf(floatArrayOf(-2.4f, 6.0f), floatArrayOf(4.6f, 6.0f), floatArrayOf(4.6f, -0.6f), floatArrayOf(-2.4f, -0.6f))
    private val arrowLoop0 = arrayOf(floatArrayOf(-3.2f, 3.2f), floatArrayOf(4.2f, 3.2f), floatArrayOf(4.2f, -2.0f), floatArrayOf(-3.2f, -2.0f))
    private val arrowLoop1 = arrayOf(floatArrayOf(-2.2f, 6.2f), floatArrayOf(5.4f, 6.2f), floatArrayOf(5.4f, -2.2f), floatArrayOf(-2.2f, -2.2f))
    private val pikeLoop0 = arrayOf(floatArrayOf(-9.5f, 1.8f), floatArrayOf(9.5f, 1.8f), floatArrayOf(9.5f, -3.0f), floatArrayOf(-9.5f, -3.0f))
    private val pikeLoop1 = arrayOf(floatArrayOf(-3.2f, 5.2f), floatArrayOf(4.4f, 5.2f), floatArrayOf(4.4f, -2.2f), floatArrayOf(-3.2f, -2.2f))
    private val cannonLoop0 = arrayOf(floatArrayOf(-3.4f, 2.8f), floatArrayOf(3.6f, 2.8f), floatArrayOf(3.6f, -1.8f), floatArrayOf(-3.4f, -1.8f))
    private val cannonLoop1 = arrayOf(floatArrayOf(-2.6f, 5.8f), floatArrayOf(4.8f, 5.8f), floatArrayOf(4.8f, -1.2f), floatArrayOf(-2.6f, -1.2f))
    private val universityLoop0 = arrayOf(floatArrayOf(-8.2f, 8.8f), floatArrayOf(8.2f, 8.8f), floatArrayOf(8.2f, -4.0f), floatArrayOf(-8.2f, -4.0f))
    private val universityLoop1 = arrayOf(floatArrayOf(-10.2f, 9.4f), floatArrayOf(9.8f, 9.4f), floatArrayOf(9.8f, 6.8f), floatArrayOf(-10.2f, 6.8f))
    private val researchLoop0 = arrayOf(floatArrayOf(-6.8f, 8.4f), floatArrayOf(6.8f, 8.4f), floatArrayOf(6.8f, 4.8f), floatArrayOf(-6.8f, 4.8f))
    private val researchLoop1 = arrayOf(floatArrayOf(-16.5f, 8.8f), floatArrayOf(5.8f, 8.8f), floatArrayOf(5.8f, 6.2f), floatArrayOf(-16.5f, 6.2f))
    private val sanctuaryLoop0 = arrayOf(floatArrayOf(-6.4f, 10.6f), floatArrayOf(6.4f, 10.6f), floatArrayOf(6.4f, 5.2f), floatArrayOf(-6.4f, 5.2f))
    private val sanctuaryLoop1 = arrayOf(floatArrayOf(-12.2f, 8.8f), floatArrayOf(12.2f, 8.8f), floatArrayOf(12.2f, 6.8f), floatArrayOf(-12.2f, 6.8f))
    private val brickFactoryLoop0 = arrayOf(floatArrayOf(-6.4f, 1.8f), floatArrayOf(14.0f, 1.8f), floatArrayOf(14.0f, 2.8f), floatArrayOf(-6.4f, 2.8f))
    private val brickFactoryLoop1 = arrayOf(floatArrayOf(-7.2f, 8.6f), floatArrayOf(12.6f, 8.6f), floatArrayOf(12.6f, 9.4f), floatArrayOf(-7.2f, 9.4f))
    private val engineerCampLoop0 = arrayOf(floatArrayOf(-6.5f, -2.2f), floatArrayOf(13.2f, -2.2f), floatArrayOf(13.2f, -0.8f), floatArrayOf(-6.5f, -0.8f))
    private val engineerCampLoop1 = arrayOf(floatArrayOf(2.4f, 11.4f), floatArrayOf(14.2f, 11.4f), floatArrayOf(14.2f, 12.6f), floatArrayOf(2.4f, 12.6f))
    private val scoutCampLoop0 = arrayOf(floatArrayOf(-7.4f, -2.4f), floatArrayOf(8.8f, -2.4f), floatArrayOf(8.8f, -1.0f), floatArrayOf(-7.4f, -1.0f))
    private val scoutCampLoop1 = arrayOf(floatArrayOf(-6.4f, 11.2f), floatArrayOf(0.4f, 11.2f), floatArrayOf(0.4f, 12.8f), floatArrayOf(-6.4f, 12.8f))
    private val tavernLoop0 = arrayOf(floatArrayOf(-2.0f, 1.2f), floatArrayOf(11.6f, 1.2f), floatArrayOf(11.6f, 2.2f), floatArrayOf(-2.0f, 2.2f))
    private val tavernLoop1 = arrayOf(floatArrayOf(-2.4f, 11.4f), floatArrayOf(6.8f, 11.4f), floatArrayOf(6.8f, 12.4f), floatArrayOf(-2.4f, 12.4f))
    private val archaeologyLoop0 = arrayOf(floatArrayOf(-4.2f, 0.8f), floatArrayOf(12.2f, 0.8f), floatArrayOf(12.2f, 2.0f), floatArrayOf(-4.2f, 2.0f))
    private val archaeologyLoop1 = arrayOf(floatArrayOf(-2.4f, 13.0f), floatArrayOf(6.4f, 13.0f), floatArrayOf(6.4f, 14.2f), floatArrayOf(-2.4f, 14.2f))

    // Reused callback for worldExpansion.drawSettlements (eliminates per-frame lambda allocation)
    private val settlementMaterialBinder: (MaterialGl, Float, Float) -> Unit = { mat, windAmt, mode ->
        setIsGround(mode)
        setWindStrength(windAmt)
        bindMaterial(mat)
    }

    private val projMat = FloatArray(16)
    private val viewMat = FloatArray(16)
    private val vpMat = FloatArray(16)
    private val projMatD = DoubleArray(16)
    private val viewMatD = DoubleArray(16)
    private val vpMatD = DoubleArray(16)
    private val lightVpMat = FloatArray(16)

    private var startTimeNs = System.nanoTime()
    private var lastFrameNs = startTimeNs
    private var smoothedDt = 1f / 60f
    private var simTime = 0f

    /**
     * Cancels any in-flight background world loading threads immediately when navigating away
     * from the 3D World screen back to MapSelectionScreen or GameCoverScreen so they never
     * compete for CPU/GC with Compose UI animations.
     */
    fun shutdownForScreenExit() {
        surfaceGen++
        foregroundLoadingActive = false
    }

    // Defer background asset building until AFTER Frame #1 presents so SurfaceSyncGroup resolves in <50ms.

    private fun startAsyncBuild() {
        if (pendingVillage == null && stagingVillage == null && !villageUploaded && !prewarmVillageFailed) {
            val pre = claimPrewarmedVillage()
            if (pre != null) {
                pendingVillage = pre
                return
            }
            if (!isBuildingVillage && !prewarmVillageBuilding) {
                prewarmVillage(appContext, foreground = true)
            }
        }
    }

    /**
     * Builds surrounding 5-continent terrain/ocean/atlas geometry (Stage 0) and borderland woods/farms/24 towns
     * (Stage 1) IN PARALLEL with the locked central village build so both are ready at the same speed.
     * Deliberately skips allocating the 24 World PBR bitmaps until village bitmaps finish uploading & recycling.
     */
    private fun startConcurrentWorldPrebuild() {
        val gen = surfaceGen
        if (prebuildingGen == gen) return
        val buildMode = targetMapMode
        // Claim any prewarmed stages finished since MainActivity.onCreate()
        if (worldStageUploaded == 0 && pendingCoreWorld == null) {
            claimPrewarmedCoreWorld(buildMode)?.let { pendingCoreWorld = it }
        }
        if (worldStageUploaded <= 1 && pendingStage1Batch == null) {
            claimPrewarmedStage1(buildMode)?.let { pendingStage1Batch = it }
        }
        if (worldStageUploaded <= 2 && pendingStage2Batch == null) {
            claimPrewarmedStage2(buildMode)?.let { pendingStage2Batch = it }
        }
        // Only wait for background prewarm if Stage 0 Core is actively building the SAME map mode!
        if (prewarmCoreBuilding && prewarmMapMode == buildMode && prewarmCoreThread != null &&
            worldStageUploaded == 0 && pendingCoreWorld == null
        ) return
        if (worldStageUploaded >= 3 || (pendingCoreWorld != null && pendingStage1Batch != null && pendingStage2Batch != null)) return
        prebuildingGen = gen
        Thread({
            Process.setThreadPriority(Process.THREAD_PRIORITY_DEFAULT)
            try {
                if (worldStageUploaded == 0 && pendingCoreWorld == null && (worldStageFailMask and 1) == 0) {
                    var coreBuilt: WorldCoreData? = null
                    var lastErr: Throwable? = null
                    for (attempt in 0 until 2) {
                        if (gen != surfaceGen) break
                        try {
                            coreBuilt = WorldGeography.runInMapMode(buildMode) {
                                WorldExpansionRenderer.buildCoreGeometryOnly()
                            }
                            lastErr = null
                            break
                        } catch (t: Throwable) {
                            lastErr = t
                            android.util.Log.e("AnnoGlRenderer", "Concurrent world Stage 0 geometry build failed (attempt ${attempt + 1})", t)
                            if (attempt == 0) {
                                System.gc()
                                try {
                                    Thread.sleep(60L)
                                } catch (_: InterruptedException) {
                                    break
                                }
                            }
                        }
                    }
                    if (coreBuilt != null) {
                        if (gen == surfaceGen) {
                            pendingCoreWorld = coreBuilt
                        } else {
                            if (!coreBuilt.bathyBitmap.isRecycled) coreBuilt.bathyBitmap.recycle()
                        }
                    } else if (lastErr != null && gen == surfaceGen) {
                        worldStageFailMask = worldStageFailMask or 1
                    }
                }
                if (gen != surfaceGen) return@Thread

                // Run Stage 1 (borderland woods/24 towns) AND Stage 2 (Aurelia zones/rivers/lakes) in parallel on >=384MB heaps,
                // or sequentially on tighter heaps so peak RAM never triggers OOM!
                val needStage1 = worldStageUploaded <= 1 && pendingStage1Batch == null &&
                    (worldStageFailMask and (1 shl 1)) == 0
                val needStage2 = worldStageUploaded <= 2 && pendingStage2Batch == null &&
                    (worldStageFailMask and (1 shl 2)) == 0
                val allowParallelStages = Runtime.getRuntime().maxMemory() >= 384L * 1024L * 1024L

                var stage2Thread: Thread? = null
                if (needStage2 && allowParallelStages) {
                    stage2RequestedGen = gen
                    stage2Thread = Thread({
                        Process.setThreadPriority(Process.THREAD_PRIORITY_DEFAULT)
                        try {
                            val stage2 = WorldGeography.runInMapMode(buildMode) {
                                WorldExpansionRenderer.buildAureliaZonesBatch()
                            }
                            if (gen == surfaceGen) {
                                pendingStage2Batch = stage2
                            }
                        } catch (t: Throwable) {
                            android.util.Log.e("AnnoGlRenderer", "Concurrent world Stage 2 Aurelia zones build failed", t)
                            if (gen == surfaceGen) {
                                worldStageFailMask = worldStageFailMask or (1 shl 2)
                            }
                        }
                    }, "WorldStage2Parallel").apply {
                        isDaemon = true
                        start()
                    }
                }
                if (needStage1) {
                    try {
                        val stage1 = WorldGeography.runInMapMode(buildMode) {
                            WorldExpansionRenderer.buildPropsAndSettlementsBatch()
                        }
                        if (gen == surfaceGen) {
                            pendingStage1Batch = stage1
                        }
                    } catch (t: Throwable) {
                        android.util.Log.e("AnnoGlRenderer", "Concurrent world Stage 1 borderlands build failed", t)
                        if (gen == surfaceGen) {
                            worldStageFailMask = worldStageFailMask or (1 shl 1)
                        }
                    }
                }
                if (stage2Thread != null) {
                    stage2Thread.join()
                } else if (needStage2 && gen == surfaceGen) {
                    stage2RequestedGen = gen
                    try {
                        val stage2 = WorldGeography.runInMapMode(buildMode) {
                            WorldExpansionRenderer.buildAureliaZonesBatch()
                        }
                        if (gen == surfaceGen) {
                            pendingStage2Batch = stage2
                        }
                    } catch (t: Throwable) {
                        android.util.Log.e("AnnoGlRenderer", "Sequential world Stage 2 Aurelia zones build failed", t)
                        if (gen == surfaceGen) {
                            worldStageFailMask = worldStageFailMask or (1 shl 2)
                        }
                    }
                }
            } finally {
                if (prebuildingGen == gen) {
                    prebuildingGen = -1
                }
            }
        }, "WorldConcurrentPrebuild").apply {
            isDaemon = true
            start()
        }
    }

    /**
     * Generates the 24 World PBR bitmaps immediately after the village's 64 bitmaps are uploaded & recycled.
     * Reuses the cached meadow PBR pair from AnnoVillageTextures so generation takes only ~0.35s.
     */
    private fun startWorldPbrBuild() {
        val gen = surfaceGen
        if (pbrBuildingGen == gen || worldExpansion.hasPbrTextures || pendingWorldPbr != null || worldPbrFailed) return
        claimPrewarmedWorldPbr()?.let {
            pendingWorldPbr = it
            return
        }
        if (prewarmWorldPbrBuilding) return
        pbrBuildingGen = gen
        val res = appContext.resources
        Thread({
            Process.setThreadPriority(Process.THREAD_PRIORITY_DEFAULT)
            try {
                var bmps: WorldPbrBitmaps? = null
                var lastErr: Throwable? = null
                for (attempt in 0 until 2) {
                    if (gen != surfaceGen) break
                    try {
                        bmps = WorldPbrTextures.generateBitmaps(res, lowMemoryMode = attempt > 0)
                        lastErr = null
                        break
                    } catch (t: Throwable) {
                        lastErr = t
                        android.util.Log.e("AnnoGlRenderer", "World PBR bitmap build failed (attempt ${attempt + 1})", t)
                        if (attempt == 0) {
                            System.gc()
                            try {
                                Thread.sleep(60L)
                            } catch (_: InterruptedException) {
                                break
                            }
                        }
                    }
                }
                if (bmps != null) {
                    if (gen == surfaceGen) {
                        pendingWorldPbr = bmps
                    } else {
                        WorldPbrTextures.recycleBitmaps(bmps)
                    }
                } else if (lastErr != null && gen == surfaceGen) {
                    worldPbrFailed = true
                }
            } finally {
                if (pbrBuildingGen == gen) {
                    pbrBuildingGen = -1
                }
            }
        }, "WorldPbrBuilder").apply {
            isDaemon = true
            start()
        }
    }

    private fun startNextWorldStage(stage: Int) {
        val gen = surfaceGen
        if (stage !in 1..3) return
        if ((worldStageFailMask and (1 shl stage)) != 0) {
            worldStageUploaded = max(worldStageUploaded, stage + 1)
            return
        }
        if (worldStageBuildingGen == gen) return
        if (stage == 1 && pendingStage1Batch != null) return
        if (stage >= 2 && pendingDetailBatch != null) return
        worldStageBuildingGen = gen
        val buildMode = targetMapMode
        Thread({
            // Keep at full foreground priority so Android never throttles map loading
            Process.setThreadPriority(Process.THREAD_PRIORITY_DEFAULT)
            try {
                val batch = WorldGeography.runInMapMode(buildMode) {
                    when (stage) {
                        1 -> WorldExpansionRenderer.buildPropsAndSettlementsBatch()
                        2 -> WorldExpansionRenderer.buildAureliaZonesBatch()
                        else -> WorldExpansionRenderer.buildOuterZonesBatch()
                    }
                }
                if (gen == surfaceGen) {
                    if (stage == 1) {
                        pendingStage1Batch = batch
                    } else {
                        pendingDetailBatch = batch
                    }
                }
            } catch (t: Throwable) {
                android.util.Log.e("AnnoGlRenderer", "World stage $stage build failed", t)
                if (gen == surfaceGen) {
                    worldStageFailMask = worldStageFailMask or (1 shl stage)
                }
            } finally {
                if (worldStageBuildingGen == gen) {
                    worldStageBuildingGen = -1
                }
            }
        }, "WorldStage${stage}Builder").apply {
            isDaemon = true
            start()
        }
    }

    fun panBy(dxPx: Float, dyPx: Float) {
        if (!dxPx.isFinite() || !dyPx.isFinite()) return
        synchronized(cameraLock) {
            val defaultDist = defaultSpawnDistance(92f).toDouble()
            val defaultX = defaultSpawnX().toDouble()
            val defaultZ = defaultSpawnZ().toDouble()
            val baseDist = if (desiredDistanceVal.isFinite()) desiredDistanceVal.toDouble() else defaultDist
            val baseYaw = if (desiredYawVal.isFinite()) desiredYawVal.toDouble() else 0.0
            val baseX = if (desiredTargetXVal.isFinite()) desiredTargetXVal else defaultX
            val baseZ = if (desiredTargetZVal.isFinite()) desiredTargetZVal else defaultZ
            val speed = baseDist * 0.00155
            val c = cos(baseYaw)
            val s = sin(baseYaw)
            val boundZ = (WorldGeography.activeHalfD - 1200f).toDouble()
            // Seamless cylindrical East-West wrap: panning past the right edge reveals the left side of the map and vice versa
            desiredTargetXVal = WorldGeography.wrapWorldX(baseX - (dxPx.toDouble() * c + dyPx.toDouble() * s) * speed)
            desiredTargetZVal = (baseZ - (-dxPx.toDouble() * s + dyPx.toDouble() * c) * speed).coerceIn(-boundZ, boundZ)
        }
    }

    private fun currentMaxDistance(): Float = when (targetMapMode) {
        WorldMapMode.REAL_EARTH -> EARTH_MAX_DISTANCE
        WorldMapMode.SUPERCONTINENT -> SUPER_MAX_DISTANCE
        WorldMapMode.CENTRAL_SEA -> CENTRAL_SEA_MAX_DISTANCE
        WorldMapMode.FOUR_CONTINENTS -> FOUR_CONTINENTS_MAX_DISTANCE
        WorldMapMode.DONUT_CONTINENT -> DONUT_CONTINENT_MAX_DISTANCE
        WorldMapMode.NINE_CONTINENTS -> MAX_DISTANCE
    }

    private fun terrainSurfaceY(x: Float, z: Float): Float {
        if (!x.isFinite() || !z.isFinite()) return 0f
        val wx = WorldGeography.wrapWorldX(x)
        // Preserve the locked flat central village plateau at y = 0 (not present in Central Sea / Four Continents where (0,0) is open sea)
        if (WorldGeography.hasLockedCentralVillage && abs(wx) <= 72f && abs(z) <= 62f) return 0f
        val rawMeshY = WorldGeography.renderedTerrainY(wx, z)
        val meshY = if (rawMeshY.isFinite()) rawMeshY else 0f
        if (expansionUploaded) {
            return max(0f, meshY)
        }
        val rawExactY = WorldGeography.sampleTerrain(wx, z).height
        val exactY = if (rawExactY.isFinite()) rawExactY else 0f
        return max(0f, max(meshY, exactY))
    }

    private fun nearClipForDistance(d: Float): Float = computeNearClip(d)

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

        val inFlatVillage = WorldGeography.hasLockedCentralVillage &&
            abs(tx) <= 72f && abs(tz) <= 62f && abs(camX) <= 72f && abs(camZ) <= 62f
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
        val maxDist = currentMaxDistance()
        val baseDist = minCandidate.coerceIn(MIN_DISTANCE, maxDist)
        val initialDeficit = cameraTerrainDeficit(tx, ty, tz, yawRad, baseDist)
        if (initialDeficit <= 0f) return baseDist

        var lo = baseDist
        var hi = (baseDist + initialDeficit / sinPitch * 1.15f + 6.0f).coerceIn(baseDist + 4.0f, maxDist)
        var guard = 0
        while (hi < maxDist && guard < 14) {
            val def = cameraTerrainDeficit(tx, ty, tz, yawRad, hi)
            if (def <= 0f) break
            lo = hi
            hi = min(maxDist, hi + max(18.0f, def / sinPitch * 1.25f) + hi * 0.22f)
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
        if (!factor.isFinite() || factor <= 0f) return
        val maxDist = currentMaxDistance()
        val candidate: Float
        val tx: Float
        val tz: Float
        val yawSafe: Float
        synchronized(cameraLock) {
            val defaultDist = defaultSpawnDistance(92f)
            val baseDist = if (desiredDistanceVal.isFinite()) desiredDistanceVal else defaultDist
            candidate = (baseDist * factor).coerceIn(MIN_DISTANCE, maxDist)
            val defaultX = defaultSpawnX()
            val defaultZ = defaultSpawnZ()
            tx = if (desiredTargetXVal.isFinite()) desiredTargetXVal.toFloat() else defaultX
            tz = if (desiredTargetZVal.isFinite()) desiredTargetZVal.toFloat() else defaultZ
            yawSafe = if (desiredYawVal.isFinite()) desiredYawVal else 0f
        }
        val ty = terrainSurfaceY(tx, tz)
        val minSafe = computeMinSafeDistance(tx, ty, tz, yawSafe, candidate)
        synchronized(cameraLock) {
            desiredDistanceVal = max(candidate, minSafe).coerceIn(MIN_DISTANCE, maxDist)
        }
    }

    fun rotateBy(deltaRad: Float) {
        if (!deltaRad.isFinite()) return
        synchronized(cameraLock) {
            desiredYawVal = (if (desiredYawVal.isFinite()) desiredYawVal else 0f) + deltaRad
        }
    }

    fun flyTo(x: Float, z: Float, dist: Float) {
        if (!x.isFinite() || !z.isFinite() || !dist.isFinite()) return
        val maxDist = currentMaxDistance()
        val boundZ = WorldGeography.activeHalfD - 1200f
        val nx = WorldGeography.wrapWorldX(x)
        val nz = z.coerceIn(-boundZ, boundZ)
        val candidate = dist.coerceIn(MIN_DISTANCE, maxDist)
        val yawSafe: Float
        synchronized(cameraLock) {
            desiredTargetXVal = nx.toDouble()
            desiredTargetZVal = nz.toDouble()
            yawSafe = if (desiredYawVal.isFinite()) desiredYawVal else 0f
        }
        val minSafe = computeMinSafeDistance(nx, terrainSurfaceY(nx, nz), nz, yawSafe, candidate)
        synchronized(cameraLock) {
            desiredDistanceVal = max(candidate, minSafe).coerceIn(MIN_DISTANCE, maxDist)
        }
    }

    fun resetView() {
        synchronized(cameraLock) {
            desiredTargetXVal = defaultSpawnX().toDouble()
            desiredTargetZVal = defaultSpawnZ().toDouble()
            desiredDistanceVal = defaultSpawnDistance(102f)
            desiredYawVal = 0f
        }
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

    fun setSeason(type: SeasonType) {
        seasonSim.setSeason(type, disableAuto = true)
    }

    fun setAutoSeason(enabled: Boolean) {
        seasonSim.setAutoSeason(enabled)
    }

    val currentSeasonType: SeasonType
        get() = seasonSim.targetSeason

    val isAutoSeasonEnabled: Boolean
        get() = seasonSim.autoCycle

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.58f, 0.74f, 0.87f, 1f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glCullFace(GLES20.GL_BACK)
        GLES20.glFrontFace(GLES20.GL_CCW)

        // Defer ALL shader compilation (even sky) until after Frame #1 swaps so SurfaceSyncGroup
        // receives a valid rendered buffer in <10ms on both hardware GPUs and software emulators.
        skyProgram = 0
        skyQuadVbo = 0
        weatherRenderer.onSurfaceCreated()
        seasonParticles.onSurfaceCreated()
        smelterFireRenderer.onSurfaceCreated()
        volcanoEffectRenderer.onSurfaceCreated()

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
        cargoWoodVbo = 0; cargoWoodVertCount = 0
        cargoLoadVbo = 0; cargoLoadVertCount = 0
        cargoTrimVbo = 0; cargoTrimVertCount = 0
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
        infantryBodyVbo = 0
        infantryBodyVertCount = 0
        infantryCoatVbo = 0
        infantryCoatVertCount = 0
        infantryMetalVbo = 0
        infantryMetalVertCount = 0
        infantryUploaded = false
        archerBodyVbo = 0; archerBodyCount = 0
        archerCoatVbo = 0; archerCoatCount = 0
        archerMetalVbo = 0; archerMetalCount = 0
        archerArrowVbo = 0; archerArrowCount = 0
        spearBodyVbo = 0; spearBodyCount = 0
        spearCoatVbo = 0; spearCoatCount = 0
        spearMetalVbo = 0; spearMetalCount = 0
        gateDoorWoodVbo = 0; gateDoorWoodCount = 0
        gateDoorMetalVbo = 0; gateDoorMetalCount = 0
        citadelGateMapMode = null
        citadelGateHeightsSynced = false
        cavHorseVbo = 0; cavHorseCount = 0
        cavDetailVbo = 0; cavDetailCount = 0
        cavCoatVbo = 0; cavCoatCount = 0
        cavMetalVbo = 0; cavMetalCount = 0
        stableHorseCoatVbo = 0; stableHorseCoatCount = 0
        stableHorseDetailVbo = 0; stableHorseDetailCount = 0
        stableHorseGlintVbo = 0; stableHorseGlintCount = 0
        trebuchetWoodVbo = 0; trebuchetWoodCount = 0
        trebuchetMetalVbo = 0; trebuchetMetalCount = 0
        trebuchetBoulderVbo = 0; trebuchetBoulderCount = 0
        siegeEngBodyVbo = 0; siegeEngBodyCount = 0
        siegeEngCoatVbo = 0; siegeEngCoatCount = 0
        siegeEngMetalVbo = 0; siegeEngMetalCount = 0
        marketCitBodyVbo = 0; marketCitBodyCount = 0
        marketCitCoatVbo = 0; marketCitCoatCount = 0
        marketCitMetalVbo = 0; marketCitMetalCount = 0
        smelterWorkBodyVbo = 0; smelterWorkBodyCount = 0
        smelterWorkCoatVbo = 0; smelterWorkCoatCount = 0
        smelterWorkMetalVbo = 0; smelterWorkMetalCount = 0
        orchardPickBodyVbo = 0; orchardPickBodyCount = 0
        orchardPickCoatVbo = 0; orchardPickCoatCount = 0
        orchardPickMetalVbo = 0; orchardPickMetalCount = 0
        sawmillWheelWoodVbo = 0; sawmillWheelWoodCount = 0
        sawmillWheelMetalVbo = 0; sawmillWheelMetalCount = 0
        sawmillWorkBodyVbo = 0; sawmillWorkBodyCount = 0
        sawmillWorkCoatVbo = 0; sawmillWorkCoatCount = 0
        sawmillWorkMetalVbo = 0; sawmillWorkMetalCount = 0
        clinicStaffBodyVbo = 0; clinicStaffBodyCount = 0
        clinicStaffCoatVbo = 0; clinicStaffCoatCount = 0
        clinicStaffMetalVbo = 0; clinicStaffMetalCount = 0
        warehouseWorkBodyVbo = 0; warehouseWorkBodyCount = 0
        warehouseWorkCoatVbo = 0; warehouseWorkCoatCount = 0
        warehouseWorkMetalVbo = 0; warehouseWorkMetalCount = 0
        harborWorkBodyVbo = 0; harborWorkBodyCount = 0
        harborWorkCoatVbo = 0; harborWorkCoatCount = 0
        harborWorkMetalVbo = 0; harborWorkMetalCount = 0
        shipyardWorkBodyVbo = 0; shipyardWorkBodyCount = 0
        shipyardWorkCoatVbo = 0; shipyardWorkCoatCount = 0
        shipyardWorkMetalVbo = 0; shipyardWorkMetalCount = 0
        potteryWorkBodyVbo = 0; potteryWorkBodyCount = 0
        potteryWorkCoatVbo = 0; potteryWorkCoatCount = 0
        potteryWorkMetalVbo = 0; potteryWorkMetalCount = 0
        mushroomWorkBodyVbo = 0; mushroomWorkBodyCount = 0
        mushroomWorkCoatVbo = 0; mushroomWorkCoatCount = 0
        mushroomWorkMetalVbo = 0; mushroomWorkMetalCount = 0
        silkwormWorkBodyVbo = 0; silkwormWorkBodyCount = 0
        silkwormWorkCoatVbo = 0; silkwormWorkCoatCount = 0
        silkwormWorkPropVbo = 0; silkwormWorkPropCount = 0
        weavingWorkBodyVbo = 0; weavingWorkBodyCount = 0
        weavingWorkCoatVbo = 0; weavingWorkCoatCount = 0
        weavingWorkPropVbo = 0; weavingWorkPropCount = 0
        garmentWorkBodyVbo = 0; garmentWorkBodyCount = 0
        garmentWorkCoatVbo = 0; garmentWorkCoatCount = 0
        garmentWorkPropVbo = 0; garmentWorkPropCount = 0
        saltWorkBodyVbo = 0; saltWorkBodyCount = 0
        saltWorkCoatVbo = 0; saltWorkCoatCount = 0
        saltWorkPropVbo = 0; saltWorkPropCount = 0
        caneWorkBodyVbo = 0; caneWorkBodyCount = 0
        caneWorkCoatVbo = 0; caneWorkCoatCount = 0
        caneWorkPropVbo = 0; caneWorkPropCount = 0
        vineyardWorkBodyVbo = 0; vineyardWorkBodyCount = 0
        vineyardWorkCoatVbo = 0; vineyardWorkCoatCount = 0
        vineyardWorkPropVbo = 0; vineyardWorkPropCount = 0
        wineryWorkBodyVbo = 0; wineryWorkBodyCount = 0
        wineryWorkCoatVbo = 0; wineryWorkCoatCount = 0
        wineryWorkPropVbo = 0; wineryWorkPropCount = 0
        armorWorkBodyVbo = 0; armorWorkBodyCount = 0
        armorWorkCoatVbo = 0; armorWorkCoatCount = 0
        armorWorkPropVbo = 0; armorWorkPropCount = 0
        arrowWorkBodyVbo = 0; arrowWorkBodyCount = 0
        arrowWorkCoatVbo = 0; arrowWorkCoatCount = 0
        arrowWorkPropVbo = 0; arrowWorkPropCount = 0
        pikeWorkBodyVbo = 0; pikeWorkBodyCount = 0
        pikeWorkCoatVbo = 0; pikeWorkCoatCount = 0
        pikeWorkPropVbo = 0; pikeWorkPropCount = 0
        cannonWorkBodyVbo = 0; cannonWorkBodyCount = 0
        cannonWorkCoatVbo = 0; cannonWorkCoatCount = 0
        cannonWorkPropVbo = 0; cannonWorkPropCount = 0
        universityWorkBodyVbo = 0; universityWorkBodyCount = 0
        universityWorkCoatVbo = 0; universityWorkCoatCount = 0
        universityWorkPropVbo = 0; universityWorkPropCount = 0
        researchWorkBodyVbo = 0; researchWorkBodyCount = 0
        researchWorkCoatVbo = 0; researchWorkCoatCount = 0
        researchWorkPropVbo = 0; researchWorkPropCount = 0
        sanctuaryWorkBodyVbo = 0; sanctuaryWorkBodyCount = 0
        sanctuaryWorkCoatVbo = 0; sanctuaryWorkCoatCount = 0
        sanctuaryWorkPropVbo = 0; sanctuaryWorkPropCount = 0
        brickFactoryWorkBodyVbo = 0; brickFactoryWorkBodyCount = 0
        brickFactoryWorkCoatVbo = 0; brickFactoryWorkCoatCount = 0
        brickFactoryWorkPropVbo = 0; brickFactoryWorkPropCount = 0
        engineerCampWorkBodyVbo = 0; engineerCampWorkBodyCount = 0
        engineerCampWorkCoatVbo = 0; engineerCampWorkCoatCount = 0
        engineerCampWorkPropVbo = 0; engineerCampWorkPropCount = 0
        scoutCampWorkBodyVbo = 0; scoutCampWorkBodyCount = 0
        scoutCampWorkCoatVbo = 0; scoutCampWorkCoatCount = 0
        scoutCampWorkPropVbo = 0; scoutCampWorkPropCount = 0
        tavernWorkBodyVbo = 0; tavernWorkBodyCount = 0
        tavernWorkCoatVbo = 0; tavernWorkCoatCount = 0
        tavernWorkPropVbo = 0; tavernWorkPropCount = 0
        archaeologyWorkBodyVbo = 0; archaeologyWorkBodyCount = 0
        archaeologyWorkCoatVbo = 0; archaeologyWorkCoatCount = 0
        archaeologyWorkPropVbo = 0; archaeologyWorkPropCount = 0
        tradingPostWorkBodyVbo = 0; tradingPostWorkBodyCount = 0
        tradingPostWorkCoatVbo = 0; tradingPostWorkCoatCount = 0
        tradingPostWorkMetalVbo = 0; tradingPostWorkMetalCount = 0
        butterflyVbo = 0; butterflyCount = 0
        beeVbo = 0; beeCount = 0
        fishSleekVbo = 0; fishSleekCount = 0
        fishDeepVbo = 0; fishDeepCount = 0
        fishKoiVbo = 0; fishKoiCount = 0
        fishSturgeonVbo = 0; fishSturgeonCount = 0
        fishRayVbo = 0; fishRayCount = 0
        fishWhaleVbo = 0; fishWhaleCount = 0
        fishSharkVbo = 0; fishSharkCount = 0
        wildlifeBearVbo = 0; wildlifeBearCount = 0
        wildlifeRabbitVbo = 0; wildlifeRabbitCount = 0
        militaryUnitsUploaded = false
        materialByOrdinal.fill(null)
        lastSurfX = Double.NaN
        lastSafeTx = Double.NaN
        surfaceGen++
        firstFramePresented = false
        skyShadersReady = false
        villageShadersReady = false
        expansionTerrainShadersReady = false
        expansionShadersReady = false
        villageUploaded = false
        expansionUploaded = false
        shadowRendered = false
        isSceneReady = false
        loadingProgress = 0.02f
        loadingStageIndex = 0
        worldStageUploaded = 0
        worldStageUploadingIndex = -1
        stage2RequestedGen = -1
        worldPbrUploading = false
        worldPbrFailed = false
        worldStageFailMask = 0
        pendingCoreWorld?.let { core ->
            if (!core.bathyBitmap.isRecycled) core.bathyBitmap.recycle()
            core.pbrBitmaps?.let { WorldPbrTextures.recycleBitmaps(it) }
        }
        pendingWorldPbr?.let { pbr ->
            WorldPbrTextures.recycleBitmaps(pbr)
        }
        pendingCoreWorld = null
        pendingStage1Batch = null
        pendingStage2Batch = null
        pendingDetailBatch = null
        pendingWorldPbr = null
        worldExpansion.cancelUpload()

        startTimeNs = System.nanoTime()
        lastFrameNs = startTimeNs
        smoothedDt = 1f / 60f
        simTime = 0f
    }

    private fun initSkyShader() {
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
        uSkySeason = GLES20.glGetUniformLocation(skyProgram, "uSeason")
        skyQuadVbo = uploadFloatBuffer(floatArrayOf(-1f, -1f, 1f, -1f, 1f, 1f, -1f, -1f, 1f, 1f, -1f, 1f))
        skyShadersReady = true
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
        uSeason = GLES20.glGetUniformLocation(mainProgram, "uSeason")
        uMainWrapClipX = GLES20.glGetUniformLocation(mainProgram, "uWrapClipX")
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
        seasonParticles.ensureInitialized()
        villageShadersReady = true
    }

    // Fast loading-screen GPU upload (~110ms per frame while loading) uploads all village materials in 1-2 frames!
    private fun stepUploadPreparedVillage(budgetNs: Long = 110_000_000L) {
        val assets = stagingVillage ?: return
        val bmps = assets.bitmaps
        if (stagingMatIdx == 0) {
            stagingMaxAniso = AnnoVillageTextures.queryMaxAnisotropy()
            stagedMaterials.clear()
        }
        val uploadStartNs = System.nanoTime()
        var uploadedInFrame = 0
        while (stagingMatIdx < bmps.size) {
            val item = bmps[stagingMatIdx]
            stagedMaterials[item.mat] = AnnoVillageTextures.uploadSingleMaterial(item, stagingMaxAniso)
            item.diffuseBmp.recycle()
            item.bumpRoughBmp.recycle()
            stagingMatIdx++
            uploadedInFrame++
            if (uploadedInFrame >= 16 && (System.nanoTime() - uploadStartNs) >= budgetNs) {
                break
            }
        }
        if (stagingMatIdx < bmps.size) return

        materials = HashMap(stagedMaterials)
        materialByOrdinal.fill(null)
        for ((k, vMat) in stagedMaterials) {
            materialByOrdinal[k.ordinal] = vMat
        }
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
        cargoWoodVbo = uploadFloatBuffer(cm.cargoWoodMesh); cargoWoodVertCount = cm.cargoWoodMesh.size / 11
        cargoLoadVbo = uploadFloatBuffer(cm.cargoLoadMesh); cargoLoadVertCount = cm.cargoLoadMesh.size / 11
        cargoTrimVbo = uploadFloatBuffer(cm.cargoTrimMesh); cargoTrimVertCount = cm.cargoTrimMesh.size / 11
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
        // Billowing volumetric foundry smoke plumes rising from the Smelter's twin towering smokestacks & blast furnace!
        WorldSmelterBuilder.buildSmelterSmokeOrigins().forEachIndexed { idx, origin ->
            for (k in 0 until 4) {
                smokePuffs.add(SmokePuff(origin, (k / 4f + idx * 0.21f) % 1f, 0.14f + idx * 0.015f))
            }
        }
        // Billowing kiln smoke plumes rising from the Victorian Brick Factory's tapered brick smokestack & Hoffmann kiln ridge!
        WorldBrickFactoryBuilder.buildBrickFactorySmokeOrigins().forEachIndexed { idx, origin ->
            for (k in 0 until 4) {
                smokePuffs.add(SmokePuff(origin, (k / 4f + idx * 0.23f) % 1f, 0.13f + idx * 0.018f))
            }
        }
        // Woodland signal-beacon, hearth chimney & bivouac campfire smoke plumes for the Scout Training Camp!
        WorldScoutCampBuilder.buildScoutCampSmokeOrigins().forEachIndexed { idx, origin ->
            for (k in 0 until 3) {
                smokePuffs.add(SmokePuff(origin, (k / 3f + idx * 0.27f) % 1f, 0.12f + idx * 0.015f))
            }
        }
        // Cozy hearth chimney & outdoor roasting-spit smoke plumes for the Anno Tavern & Beer Garden!
        WorldTavernBuilder.buildTavernSmokeOrigins().forEachIndexed { idx, origin ->
            for (k in 0 until 3) {
                smokePuffs.add(SmokePuff(origin, (k / 3f + idx * 0.29f) % 1f, 0.11f + idx * 0.014f))
            }
        }
        // Billowing bronze-foundry smokestack, reverberatory furnace & rotunda steam cupola smoke plumes!
        WorldCannonWorkshopBuilder.buildCannonWorkshopSmokeOrigins().forEachIndexed { idx, origin ->
            for (k in 0 until 4) {
                smokePuffs.add(SmokePuff(origin, (k / 4f + idx * 0.25f) % 1f, 0.13f + idx * 0.016f))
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
        GLES20.glGenBuffers(1, glIdScratch, 0)
        val id = glIdScratch[0]
        val byteLen = data.size * 4
        val fb = acquireUploadScratch(byteLen).asFloatBuffer()
        fb.put(data).position(0)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, id)
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, byteLen, fb, GLES20.GL_STATIC_DRAW)
        return id
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        viewWidth = max(1, width)
        viewHeight = max(1, height)
        GLES20.glViewport(0, 0, viewWidth, viewHeight)
        Matrix.perspectiveM(projMat, 0, FOV_DEG, viewWidth.toFloat() / viewHeight.toFloat(), 1.0f, 440f)
    }

    /**
     * Advances the smoothed 3D camera state in 64-bit Double precision and builds Double-precision
     * projection/view/VP matrices so close-zoom panning at large world coordinates (Central Sea
     * +/-25,000..63,000 or Real Earth +/-504,000) never stalls on Float32 ULP quantization.
     */
    internal fun stepCameraForFrame(dt: Float) {
        val maxDist = currentMaxDistance()
        val wantTx: Double
        val wantTz: Double
        val wantDist: Float
        val wantYaw: Float
        synchronized(cameraLock) {
            val defaultX = defaultSpawnX().toDouble()
            val defaultZ = defaultSpawnZ().toDouble()
            val defaultDist = defaultSpawnDistance(92f)
            if (!desiredTargetXVal.isFinite()) desiredTargetXVal = defaultX
            if (!desiredTargetZVal.isFinite()) desiredTargetZVal = defaultZ
            if (!desiredDistanceVal.isFinite()) desiredDistanceVal = defaultDist
            if (!desiredYawVal.isFinite()) desiredYawVal = 0f
            wantTx = desiredTargetXVal
            wantTz = desiredTargetZVal
            wantDist = desiredDistanceVal
            wantYaw = desiredYawVal
        }
        if (!targetXDouble.isFinite()) targetXDouble = wantTx
        if (!targetZDouble.isFinite()) targetZDouble = wantTz
        if (!distance.isFinite()) distance = wantDist.coerceIn(MIN_DISTANCE, maxDist)
        if (!yaw.isFinite()) yaw = wantYaw

        val camLerpD = 1.0 - exp(-11.5 * dt.toDouble())
        val camLerp = camLerpD.toFloat()
        val yawLerp = 1f - exp(-12.5f * dt)
        val wrappedWantTx = WorldGeography.wrapWorldX(wantTx)
        val errX = WorldGeography.shortestWrappedDeltaX(targetXDouble, wrappedWantTx)
        val errZ = wantTz - targetZDouble
        targetXDouble = WorldGeography.wrapWorldX(
            if (abs(errX) < 1e-5) wrappedWantTx else targetXDouble + errX * camLerpD
        )
        targetZDouble = if (abs(errZ) < 1e-5) wantTz else targetZDouble + errZ * camLerpD
        targetX = targetXDouble.toFloat()
        targetZ = targetZDouble.toFloat()

        val curMapMode = WorldGeography.currentMapMode
        val desiredTargetY = if (
            lastSurfMode == curMapMode &&
            lastSurfExpanded == expansionUploaded &&
            abs(targetXDouble - lastSurfX) < 1e-3 &&
            abs(targetZDouble - lastSurfZ) < 1e-3
        ) {
            cachedSurfY
        } else {
            terrainSurfaceY(targetX, targetZ).also {
                lastSurfX = targetXDouble
                lastSurfZ = targetZDouble
                lastSurfExpanded = expansionUploaded
                lastSurfMode = curMapMode
                cachedSurfY = it
            }
        }
        if (!targetY.isFinite()) targetY = desiredTargetY
        val targetYLerp = if (desiredTargetY > targetY) min(1f, camLerp * 1.5f) else camLerp
        targetY += (desiredTargetY - targetY) * targetYLerp
        if (!targetY.isFinite()) targetY = 0f
        distance += (wantDist - distance) * camLerp
        yaw += (wantYaw - yaw) * yawLerp

        // Stop zoom cleanly before the camera or its near-clip plane can pass through terrain.
        // Skip querying WorldGeography on early sky-only loading frames while centered over the flat village
        // and reuse cached clearance on stationary frames so 60 FPS idle camera costs 0 terrain queries.
        if (expansionUploaded || abs(targetXDouble) > 72.0 || abs(targetZDouble) > 62.0) {
            val minSafeDist = if (
                lastSafeMode == curMapMode &&
                lastSafeExpanded == expansionUploaded &&
                abs(targetXDouble - lastSafeTx) < 1e-3 &&
                abs(targetY - lastSafeTy) < 1e-3f &&
                abs(targetZDouble - lastSafeTz) < 1e-3 &&
                abs(yaw - lastSafeYaw) < 1e-4f &&
                abs(distance - lastSafeDist) < 1e-3f
            ) {
                cachedSafeDist
            } else {
                computeMinSafeDistance(targetX, targetY, targetZ, yaw, distance).also {
                    lastSafeTx = targetXDouble
                    lastSafeTy = targetY
                    lastSafeTz = targetZDouble
                    lastSafeYaw = yaw
                    lastSafeDist = distance
                    lastSafeExpanded = expansionUploaded
                    lastSafeMode = curMapMode
                    cachedSafeDist = it
                }
            }
            if (minSafeDist.isFinite() && distance < minSafeDist) {
                distance = minSafeDist
                synchronized(cameraLock) {
                    if (desiredDistanceVal < minSafeDist) {
                        desiredDistanceVal = minSafeDist
                    }
                }
            }
        }
        distance = distance.coerceIn(MIN_DISTANCE, maxDist)

        currentTargetXDouble = targetXDouble
        currentTargetZDouble = targetZDouble
        currentTargetX = targetX
        currentTargetZ = targetZ
        currentDistance = distance

        // Altitude-adaptive perspective clip planes ensure razor-sharp depth from village street level to planetary orbit
        val nearClip = computeNearClip(distance).toDouble()
        val farClip = computeFarClip(distance).toDouble()
        val aspect = viewWidth.toDouble() / max(1, viewHeight).toDouble()
        val yawD = yaw.toDouble()
        val distD = distance.toDouble()
        val cosPitchD = cos(pitch.toDouble())
        val sinPitchD = sin(pitch.toDouble())
        val horizD = cosPitchD * distD
        val targetYD = targetY.toDouble()
        val camXD = targetXDouble + sin(yawD) * horizD
        val camYD = targetYD + sinPitchD * distD
        val camZD = targetZDouble + cos(yawD) * horizD
        frameCamXD = camXD
        frameCamYD = camYD
        frameCamZD = camZD
        frameFarClipD = farClip
        frameCamX = camXD.toFloat()
        frameCamY = camYD.toFloat()
        frameCamZ = camZD.toFloat()

        buildCameraMatricesDouble(
            fovyDeg = FOV_DEG.toDouble(),
            aspect = aspect,
            zNear = nearClip,
            zFar = farClip,
            eyeX = camXD,
            eyeY = camYD,
            eyeZ = camZD,
            centerX = targetXDouble,
            centerY = targetYD,
            centerZ = targetZDouble
        )
    }

    /**
     * Builds a double-precision View-Projection matrix for the cylindrical wrapped pass where canonical
     * world vertices at x are displayed seamlessly at (x + shiftXD) across the East-West seam.
     * Uses exact linear algebra: (VP * T_x(shiftXD)) only shifts column 3 by column 0 * shiftXD!
     */
    private fun buildWrappedVpMatrixDouble(shiftXD: Double, outVp: FloatArray) {
        for (i in 0 until 12) {
            outVp[i] = vpMatD[i].toFloat()
        }
        for (r in 0..3) {
            outVp[12 + r] = (vpMatD[12 + r] + vpMatD[r] * shiftXD).toFloat()
        }
    }

    private fun buildCameraMatricesDouble(
        fovyDeg: Double,
        aspect: Double,
        zNear: Double,
        zFar: Double,
        eyeX: Double,
        eyeY: Double,
        eyeZ: Double,
        centerX: Double,
        centerY: Double,
        centerZ: Double
    ) {
        val f = 1.0 / tan(fovyDeg * (PI / 360.0))
        val rangeRecip = 1.0 / (zNear - zFar)
        projMatD.fill(0.0)
        projMatD[0] = f / aspect
        projMatD[5] = f
        projMatD[10] = (zFar + zNear) * rangeRecip
        projMatD[11] = -1.0
        projMatD[14] = 2.0 * zFar * zNear * rangeRecip

        var fx = centerX - eyeX
        var fy = centerY - eyeY
        var fz = centerZ - eyeZ
        val rlf = 1.0 / max(1e-12, sqrt(fx * fx + fy * fy + fz * fz))
        fx *= rlf
        fy *= rlf
        fz *= rlf

        // s = f x up (up = (0, 1, 0)) => (-fz, 0, fx)
        var sx = -fz
        var sy = 0.0
        var sz = fx
        val rls = 1.0 / max(1e-12, sqrt(sx * sx + sy * sy + sz * sz))
        sx *= rls
        sy *= rls
        sz *= rls

        // u = s x f
        val ux = sy * fz - sz * fy
        val uy = sz * fx - sx * fz
        val uz = sx * fy - sy * fx

        viewMatD[0] = sx;  viewMatD[4] = sy;  viewMatD[8] = sz;   viewMatD[12] = -(sx * eyeX + sy * eyeY + sz * eyeZ)
        viewMatD[1] = ux;  viewMatD[5] = uy;  viewMatD[9] = uz;   viewMatD[13] = -(ux * eyeX + uy * eyeY + uz * eyeZ)
        viewMatD[2] = -fx; viewMatD[6] = -fy; viewMatD[10] = -fz; viewMatD[14] = (fx * eyeX + fy * eyeY + fz * eyeZ)
        viewMatD[3] = 0.0; viewMatD[7] = 0.0; viewMatD[11] = 0.0; viewMatD[15] = 1.0

        for (c in 0..3) {
            val cOff = c * 4
            val r0 = viewMatD[cOff]
            val r1 = viewMatD[cOff + 1]
            val r2 = viewMatD[cOff + 2]
            val r3 = viewMatD[cOff + 3]
            for (r in 0..3) {
                vpMatD[cOff + r] =
                    projMatD[r] * r0 +
                    projMatD[4 + r] * r1 +
                    projMatD[8 + r] * r2 +
                    projMatD[12 + r] * r3
            }
        }

        for (i in 0 until 16) {
            projMat[i] = projMatD[i].toFloat()
            viewMat[i] = viewMatD[i].toFloat()
            vpMat[i] = vpMatD[i].toFloat()
        }
    }

    override fun onDrawFrame(gl: GL10?) {
        // Present Frame #1 immediately with a fast sky-blue clear (<1ms) BEFORE touching WorldGeography,
        // shader compilation, or background worker threads so Android's 1000ms SurfaceSyncGroup resolves instantly.
        if (!firstFramePresented) {
            firstFramePresented = true
            lastFrameNs = System.nanoTime()
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
            GLES20.glViewport(0, 0, viewWidth, viewHeight)
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
            return
        }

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
        seasonSim.step(dt)
        val season = seasonSim.state

        stepCameraForFrame(dt)
        val camX = frameCamX
        val camY = frameCamY
        val camZ = frameCamZ

        // Claim any prewarmed village, World PBR & world geometry builds that finished on background threads
        if (!villageUploaded && stagingVillage == null && pendingVillage == null) {
            claimPrewarmedVillage()?.let { pendingVillage = it }
        }
        if (!worldExpansion.hasPbrTextures && pendingWorldPbr == null && !worldPbrUploading) {
            claimPrewarmedWorldPbr()?.let { pendingWorldPbr = it }
        }
        if (worldStageUploaded == 0 && pendingCoreWorld == null) {
            claimPrewarmedCoreWorld(targetMapMode)?.let { pendingCoreWorld = it }
        }
        if (worldStageUploaded <= 1 && pendingStage1Batch == null) {
            claimPrewarmedStage1(targetMapMode)?.let { pendingStage1Batch = it }
        }
        if (worldStageUploaded <= 2 && pendingStage2Batch == null) {
            claimPrewarmedStage2(targetMapMode)?.let { pendingStage2Batch = it }
        }

        // Start World PBR texture generation immediately on >=384MB heaps (or as soon as village uploads) so CPU never idles!
        val allowEarlyPbr = Runtime.getRuntime().maxMemory() >= 384L * 1024L * 1024L
        if ((allowEarlyPbr || villageUploaded || stagingVillage != null) && !worldExpansion.hasPbrTextures && pendingWorldPbr == null && !worldPbrUploading && !worldPbrFailed) {
            startWorldPbrBuild()
        }

        // Advance past any permanently failed detail stages (1..3) so synchronized reveal can never deadlock.
        if (worldStageUploaded == 1 && (worldStageFailMask and (1 shl 1)) != 0) {
            worldStageUploaded = 2
        }
        if (worldStageUploaded == 2 && (worldStageFailMask and (1 shl 2)) != 0) {
            worldStageUploaded = 3
        }
        if (worldStageUploaded == 3 && (worldStageFailMask and (1 shl 3)) != 0) {
            worldStageUploaded = 4
        }

        // Fast shader init right after Frame #1 has already cleared SurfaceSyncGroup:
        // Frame #2 compiles sky + village + expansion shaders & launches ALL builders concurrently!
        if (!skyShadersReady) {
            initSkyShader()
            startAsyncBuild()
            startConcurrentWorldPrebuild()
            if (allowEarlyPbr) {
                startWorldPbrBuild()
            }
            if (!villageShadersReady) {
                initVillageShaders()
            }
            if (!expansionTerrainShadersReady) {
                worldExpansion.initTerrainShaders()
                expansionTerrainShadersReady = true
            }
            if (!expansionShadersReady) {
                worldExpansion.initOceanAndShadowShaders()
                expansionShadersReady = true
            }
        } else {
            if (!villageShadersReady) {
                initVillageShaders()
            }
            if (!expansionTerrainShadersReady) {
                worldExpansion.initTerrainShaders()
                expansionTerrainShadersReady = true
            }
            if (!expansionShadersReady) {
                worldExpansion.initOceanAndShadowShaders()
                expansionShadersReady = true
            }
            // Ensure village build retries cleanly if an earlier prewarm exited without producing data
            if (!villageUploaded && stagingVillage == null && pendingVillage == null && !prewarmVillageBuilding && !prewarmVillageFailed) {
                startAsyncBuild()
            }

            // Chained time-budgeted GPU upload loop:
            // During initial load (!revealReadyNow), upload ALL ready village & world stages
            // back-to-back with a generous 240ms budget so ready CPU assets finish uploading in 1-2 frames!
            // Once live, drop Stage 3 background upload budget to 12ms for silky 60 FPS gameplay.
            val frameUploadStartNs = System.nanoTime()
            val worldFatalFailNow = (worldStageFailMask and 1) != 0 || worldPbrFailed
            var stepCount = 0
            while (stepCount < 24) {
                stepCount++
                val vReadyNow = (villageUploaded && (shadowFbo == 0 || shadowRendered)) || prewarmVillageFailed
                val s1DoneNow = worldStageUploaded >= 2 || (worldStageFailMask and (1 shl 1)) != 0
                val s2DoneNow = worldStageUploaded >= 3 || (worldStageFailMask and (1 shl 2)) != 0
                val revealReadyNow = vReadyNow && ((expansionUploaded && s1DoneNow && s2DoneNow) || worldFatalFailNow)
                val totalBudgetNs = if (revealReadyNow) 12_000_000L else 240_000_000L
                val remainingNs = totalBudgetNs - (System.nanoTime() - frameUploadStartNs)
                if (stepCount > 1 && remainingNs <= 4_000_000L) break
                val stepBudgetMs = max(6L, remainingNs / 1_000_000L)

                // Re-check newly completed prewarmed assets between chained steps
                if (!villageUploaded && stagingVillage == null && pendingVillage == null) {
                    claimPrewarmedVillage()?.let { pendingVillage = it }
                }
                if (!worldExpansion.hasPbrTextures && pendingWorldPbr == null && !worldPbrUploading) {
                    claimPrewarmedWorldPbr()?.let { pendingWorldPbr = it }
                }
                if (worldStageUploaded == 0 && pendingCoreWorld == null) {
                    claimPrewarmedCoreWorld(targetMapMode)?.let { pendingCoreWorld = it }
                }
                if (worldStageUploaded <= 1 && pendingStage1Batch == null) {
                    claimPrewarmedStage1(targetMapMode)?.let { pendingStage1Batch = it }
                }
                if (worldStageUploaded <= 2 && pendingStage2Batch == null) {
                    claimPrewarmedStage2(targetMapMode)?.let { pendingStage2Batch = it }
                }

                if (!villageUploaded && (stagingVillage != null || pendingVillage != null)) {
                    if (stagingVillage == null) {
                        stagingVillage = pendingVillage
                        pendingVillage = null
                        stagingMatIdx = 0
                    }
                    startWorldPbrBuild()
                    stepUploadPreparedVillage(budgetNs = max(12_000_000L, remainingNs))
                    if (villageUploaded) {
                        startWorldPbrBuild()
                        if (!shadowRendered && shadowFbo != 0) {
                            renderShadowPass()
                            shadowRendered = true
                        }
                    } else {
                        break
                    }
                } else if (villageUploaded && !shadowRendered && shadowFbo != 0) {
                    renderShadowPass()
                    shadowRendered = true
                } else if (expansionShadersReady && worldExpansion.isUploading) {
                    if (worldExpansion.stepUpload(budgetMs = stepBudgetMs)) {
                        if (worldPbrUploading) {
                            worldPbrUploading = false
                        } else {
                            val finishedStage = worldStageUploadingIndex
                            worldStageUploadingIndex = -1
                            if (finishedStage >= 0) {
                                worldStageUploaded = max(worldStageUploaded, finishedStage + 1)
                            }
                        }
                        if (worldStageUploaded >= 1 && worldExpansion.hasPbrTextures) {
                            expansionUploaded = true
                        }
                    } else {
                        break
                    }
                } else if (expansionShadersReady && pendingWorldPbr != null) {
                    val pbr = pendingWorldPbr
                    if (pbr != null) {
                        pendingWorldPbr = null
                        worldExpansion.beginPbrUpload(pbr)
                        worldPbrUploading = true
                        if (worldExpansion.stepUpload(budgetMs = stepBudgetMs)) {
                            worldPbrUploading = false
                            if (worldStageUploaded >= 1 && worldExpansion.hasPbrTextures) {
                                expansionUploaded = true
                            }
                        } else {
                            break
                        }
                    }
                } else if (expansionShadersReady && worldStageUploaded == 0 && pendingCoreWorld != null) {
                    val core = pendingCoreWorld
                    if (core != null) {
                        pendingCoreWorld = null
                        uploadLivingPigMeshes(core.pigUnitMeshes)
                        uploadLivingCowMeshes(core.cowUnitMeshes)
                        uploadWindpumpMesh(core.windpumpUnitMesh)
                        uploadLivingChickenMeshes(core.chickenUnitMeshes)
                        uploadInfantryMesh(core.infantryUnitMesh)
                        uploadMilitaryUnitMeshes(core.militaryUnitMeshes)
                        worldExpansion.beginCoreUpload(core)
                        worldStageUploadingIndex = 0
                        if (worldExpansion.stepUpload(budgetMs = stepBudgetMs)) {
                            worldStageUploadingIndex = -1
                            worldStageUploaded = 1
                            if (worldExpansion.hasPbrTextures) {
                                expansionUploaded = true
                            }
                        } else {
                            break
                        }
                    }
                } else if (expansionShadersReady && worldStageUploaded == 1 && pendingStage1Batch != null) {
                    val batch = pendingStage1Batch
                    if (batch != null) {
                        pendingStage1Batch = null
                        worldExpansion.beginDetailUpload(batch)
                        worldStageUploadingIndex = 1
                        if (worldExpansion.stepUpload(budgetMs = stepBudgetMs)) {
                            worldStageUploadingIndex = -1
                            worldStageUploaded = 2
                        } else {
                            break
                        }
                    }
                } else if (expansionShadersReady && worldStageUploaded == 2 && pendingStage2Batch != null) {
                    val batch = pendingStage2Batch
                    if (batch != null) {
                        pendingStage2Batch = null
                        worldExpansion.beginDetailUpload(batch)
                        worldStageUploadingIndex = 2
                        if (worldExpansion.stepUpload(budgetMs = stepBudgetMs)) {
                            worldStageUploadingIndex = -1
                            worldStageUploaded = 3
                        } else {
                            break
                        }
                    }
                } else if (expansionShadersReady && worldStageUploaded in 2..3 && pendingDetailBatch != null) {
                    val batch = pendingDetailBatch
                    if (batch != null) {
                        pendingDetailBatch = null
                        worldExpansion.beginDetailUpload(batch)
                        worldStageUploadingIndex = worldStageUploaded
                        if (worldExpansion.stepUpload(budgetMs = stepBudgetMs)) {
                            worldStageUploadingIndex = -1
                            worldStageUploaded++
                        } else {
                            break
                        }
                    }
                } else {
                    // Kick off any needed background stage builds & break out of GL upload loop
                    if ((allowEarlyPbr || vReadyNow) && !worldExpansion.hasPbrTextures && pendingWorldPbr == null &&
                        !worldPbrUploading && !worldPbrFailed && !prewarmWorldPbrBuilding && pbrBuildingGen != surfaceGen
                    ) {
                        startWorldPbrBuild()
                    }
                    if (worldStageUploaded >= 1 && (pendingStage1Batch == null || pendingStage2Batch == null) &&
                        worldStageUploaded < 3 && prebuildingGen != surfaceGen && worldStageBuildingGen != surfaceGen
                    ) {
                        startConcurrentWorldPrebuild()
                    } else if (worldStageUploaded == 0 && !(prewarmCoreBuilding && prewarmMapMode == targetMapMode && prewarmCoreThread != null) &&
                        prebuildingGen != surfaceGen && (worldStageFailMask and 1) == 0
                    ) {
                        startConcurrentWorldPrebuild()
                    } else if (worldStageUploaded == 1 && !(prewarmCoreBuilding && prewarmMapMode == targetMapMode && prewarmCoreThread != null) &&
                        prebuildingGen != surfaceGen && worldStageBuildingGen != surfaceGen
                    ) {
                        startNextWorldStage(1)
                    } else if (worldStageUploaded == 2 && !(prewarmCoreBuilding && prewarmMapMode == targetMapMode && prewarmCoreThread != null) &&
                        prebuildingGen != surfaceGen && worldStageBuildingGen != surfaceGen
                    ) {
                        startNextWorldStage(2)
                    } else if (vReadyNow && worldStageUploaded == 3 && worldStageBuildingGen != surfaceGen) {
                        startNextWorldStage(3)
                    }
                    break
                }
                // Stop looping immediately once the world becomes ready to present its first live frame!
                if (!revealReadyNow && ((villageUploaded && (shadowFbo == 0 || shadowRendered)) || prewarmVillageFailed) &&
                    expansionUploaded && worldStageUploaded >= 3
                ) {
                    break
                }
            }
        }
        val worldFatalFail = (worldStageFailMask and 1) != 0 || worldPbrFailed

        // Synchronized reveal gate: reveal the locked central village AND the surrounding map
        // together on the exact same frame, with automatic fallback if a non-fatal asset fails so it never deadlocks!
        val villageReady = (villageUploaded && (shadowFbo == 0 || shadowRendered)) || prewarmVillageFailed
        val stage1Ready = worldStageUploaded >= 2 || (worldStageFailMask and (1 shl 1)) != 0
        val stage2Ready = worldStageUploaded >= 3 || (worldStageFailMask and (1 shl 2)) != 0
        val worldInitialReady = expansionUploaded && stage1Ready && stage2Ready
        val syncSceneReady = villageReady && (worldInitialReady || worldFatalFail)

        if (!isSceneReady) {
            if (syncSceneReady) {
                loadingProgress = 1f
                loadingStageIndex = 4
                isSceneReady = true
            } else {
                var p = 0.04f
                if (skyShadersReady) p += 0.04f
                if (villageShadersReady) p += 0.04f
                if (expansionTerrainShadersReady) p += 0.04f
                if (expansionShadersReady) p += 0.04f
                if (villageReady) {
                    p += 0.24f
                } else if (stagingVillage != null || pendingVillage != null) {
                    val matFrac = if (stagingVillage != null && stagingVillage!!.bitmaps.isNotEmpty()) {
                        (stagingMatIdx.toFloat() / stagingVillage!!.bitmaps.size.toFloat()).coerceIn(0f, 1f)
                    } else 0.35f
                    p += 0.08f + 0.14f * matFrac
                } else if (prewarmVillageBuilding) {
                    p += 0.04f
                }
                if (worldStageUploaded >= 1) {
                    p += 0.22f
                } else if (pendingCoreWorld != null) {
                    p += 0.14f
                }
                if (worldExpansion.hasPbrTextures || worldPbrFailed) {
                    p += 0.18f
                } else if (worldPbrUploading || pendingWorldPbr != null) {
                    p += 0.09f
                }
                if (stage1Ready) p += 0.10f else if (pendingStage1Batch != null) p += 0.05f
                if (stage2Ready) p += 0.06f else if (pendingStage2Batch != null) p += 0.03f
                loadingProgress = max(loadingProgress, p.coerceIn(0.04f, 0.96f))
                loadingStageIndex = when {
                    !expansionShadersReady -> 0
                    !villageReady && worldStageUploaded < 1 -> 1
                    !worldExpansion.hasPbrTextures && !worldPbrFailed -> 2
                    !stage1Ready || !stage2Ready -> 3
                    else -> 4
                }
            }
        }

        val hasLockedCentralVillage = targetMapMode != WorldMapMode.CENTRAL_SEA &&
            targetMapMode != WorldMapMode.FOUR_CONTINENTS &&
            targetMapMode != WorldMapMode.DONUT_CONTINENT
        val nearVillage = hasLockedCentralVillage && syncSceneReady && villageUploaded && distance < 460f && abs(targetX) < 520f && abs(targetZ) < 520f
        val nearAurelia = hasLockedCentralVillage && syncSceneReady && abs(targetX) < 1050f && abs(targetZ) < 1050f

        // Release startup direct ByteBuffer once initial village + unit VBO uploads complete
        if (uploadScratch != null && villageUploaded && worldStageUploaded >= 1 && !worldExpansion.isUploading) {
            uploadScratch = null
        }

        // Exact single-world cylindrical East-West wrap partition around targetX:
        // Total rendered horizontal span is ALWAYS strictly 1.0x activeWorldWidth (zero tiling/duplication).
        // When panning near the right edge (+halfW), Pass 1 seamlessly reveals the left side of the map (+W shift);
        // when panning near the left edge (-halfW), Pass 1 seamlessly reveals the right side of the map (-W shift).
        val wrapPlan = WorldGeography.computeWrapPassPlan(targetXDouble, WorldGeography.activeWorldWidth.toDouble())
        val distToSeam = WorldGeography.activeHalfW.toDouble() - abs(targetXDouble)
        val maxVisHalfX = frameFarClipD * 1.15 + distance.toDouble() * 1.65 + 2400.0
        val doWrapPass = syncSceneReady && expansionUploaded && wrapPlan.hasWrapPass && distToSeam <= maxVisHalfX
        val p0MinX = if (doWrapPass) wrapPlan.pass0MinX else -1e9f
        val p0MaxX = if (doWrapPass) wrapPlan.pass0MaxX else 1e9f
        val camXWrap = if (doWrapPass) (frameCamXD - wrapPlan.wrapShiftX).toFloat() else camX
        val targetXWrap = if (doWrapPass) (targetXDouble - wrapPlan.wrapShiftX).toFloat() else targetX
        if (doWrapPass) {
            buildWrappedVpMatrixDouble(wrapPlan.wrapShiftX, vpMatWrap)
        }

        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        GLES20.glViewport(0, 0, viewWidth, viewHeight)
        GLES20.glClear(GLES20.GL_DEPTH_BUFFER_BIT)

        // Pass 0 (Canonical world half covering [p0MinX, p0MaxX])
        worldExpansion.updateFrustum(vpMat)
        drawOpaqueWorldPass(
            passVp = vpMat,
            passCamX = camX,
            passCamY = camY,
            passCamZ = camZ,
            passTargetX = targetX,
            clipMinX = p0MinX,
            clipMaxX = p0MaxX,
            dt = dt,
            elapsed = elapsed,
            weather = weather,
            season = season,
            syncSceneReady = syncSceneReady,
            hasLockedCentralVillage = hasLockedCentralVillage,
            nearVillage = nearVillage,
            nearAurelia = nearAurelia,
            isPrimaryPass = true
        )

        // Pass 1 (Opposite side of the map seamlessly emerging across the East-West seam, strictly non-overlapping!)
        if (doWrapPass) {
            worldExpansion.updateFrustum(vpMatWrap)
            drawOpaqueWorldPass(
                passVp = vpMatWrap,
                passCamX = camXWrap,
                passCamY = camY,
                passCamZ = camZ,
                passTargetX = targetXWrap,
                clipMinX = wrapPlan.pass1MinX,
                clipMaxX = wrapPlan.pass1MaxX,
                dt = 0f,
                elapsed = elapsed,
                weather = weather,
                season = season,
                syncSceneReady = true,
                hasLockedCentralVillage = hasLockedCentralVillage,
                nearVillage = false,
                nearAurelia = false,
                isPrimaryPass = false
            )
            worldExpansion.updateFrustum(vpMat)
        }

        // 3. Deferred Early-Z European afternoon Rayleigh/Mie sky dome + procedural volumetric weather clouds
        renderSkyDome(camX, camY, camZ, depthTest = syncSceneReady, elapsed = elapsed, weather = weather, season = season)

        // 4. Sunlit animated ocean & turquoise lagoons blended cleanly over seafloor and sky horizon
        if (syncSceneReady && expansionUploaded) {
            worldExpansion.drawOcean(vpMat, camX, camY, camZ, elapsed, weather, season, p0MinX, p0MaxX)
            if (doWrapPass) {
                worldExpansion.updateFrustum(vpMatWrap)
                worldExpansion.drawOcean(vpMatWrap, camXWrap, camY, camZ, elapsed, weather, season, wrapPlan.pass1MinX, wrapPlan.pass1MaxX)
                worldExpansion.updateFrustum(vpMat)
            }
        }

        // 5. Rising soft chimney smoke puffs (frustum-culled, visible at village & valley altitudes)
        if (nearVillage) {
            renderChimneySmoke(dt, weather)
        }

        // 5b. Real-time 3D volumetric flickering blast-furnace fire, hearth glow & rising embers at the Smelter
        if (nearAurelia && syncSceneReady && expansionUploaded) {
            smelterFireRenderer.draw(
                vpMat = vpMat,
                camX = camX, camY = camY, camZ = camZ,
                targetX = targetX, targetY = targetY, targetZ = targetZ,
                distance = distance,
                elapsed = elapsed,
                weather = weather,
                worldExpansion = worldExpansion
            )
        }

        // 5c. Real-time 3D volcanic eruption plumes (partitioned cleanly across seam)
        if (syncSceneReady && expansionUploaded) {
            val hasVolcanoFx = !WorldGeography.isTemperateUnifiedStyle
            if (hasVolcanoFx) {
                volcanoEffectRenderer.draw(
                    vpMat = vpMat,
                    camX = camX, camY = camY, camZ = camZ,
                    targetX = targetX, targetY = targetY, targetZ = targetZ,
                    elapsed = elapsed,
                    weather = weather,
                    worldExpansion = worldExpansion,
                    clipMinX = p0MinX,
                    clipMaxX = p0MaxX
                )
                if (doWrapPass) {
                    worldExpansion.updateFrustum(vpMatWrap)
                    volcanoEffectRenderer.draw(
                        vpMat = vpMatWrap,
                        camX = camXWrap, camY = camY, camZ = camZ,
                        targetX = targetXWrap, targetY = targetY, targetZ = targetZ,
                        elapsed = elapsed,
                        weather = weather,
                        worldExpansion = worldExpansion,
                        clipMinX = wrapPlan.pass1MinX,
                        clipMaxX = wrapPlan.pass1MaxX
                    )
                    worldExpansion.updateFrustum(vpMat)
                }
            }
        }

        // 6. 3D GPU-accelerated rain streaks, ground splash ripples, falling snowflakes & storm lightning bolts
        val winterAmbientSnow = if (weather.rainIntensity < 0.05f) season.winter * 0.56f else 0f
        weatherRenderer.draw(vpMat, camX, camY, camZ, targetX, targetZ, distance, elapsed, weather, extraSnowIntensity = winterAmbientSnow, targetY = targetY)

        // 6b. 3D GPU-accelerated seasonal foliage particles (Spring cherry blossom petals & Autumn falling leaves)
        seasonParticles.draw(vpMat, camX, camY, camZ, targetX, targetZ, distance, elapsed, weather, season, targetY = targetY)

        GLES20.glDisable(GLES20.GL_BLEND)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
    }

    private fun drawOpaqueWorldPass(
        passVp: FloatArray,
        passCamX: Float,
        passCamY: Float,
        passCamZ: Float,
        passTargetX: Float,
        clipMinX: Float,
        clipMaxX: Float,
        dt: Float,
        elapsed: Float,
        weather: WeatherState,
        season: SeasonState,
        syncSceneReady: Boolean,
        hasLockedCentralVillage: Boolean,
        nearVillage: Boolean,
        nearAurelia: Boolean,
        isPrimaryPass: Boolean
    ) {
        // 0. 10,000x Expanded Multi-Continent Opaque PBR Terrain, Landforms & Tree Shadows
        if (syncSceneReady && expansionUploaded) {
            worldExpansion.drawOpaqueAndShadows(passVp, passCamX, passCamY, passCamZ, elapsed, weather, season, clipMinX, clipMaxX)
        }

        if (!syncSceneReady) return
        // In high planetary orbit (camY > 36000) without a central village, settlements, actors, and wildlife
        // all cull out completely — skip binding mainProgram, 12 uniforms, and 3 textures entirely!
        if (passCamY > 36000f && !hasLockedCentralVillage) return

        // 1. Opaque Anno 1800 village & settlement static batches (frustum-culled + clipped to wrap partition)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_BLEND)
        GLES20.glDisable(GLES20.GL_CULL_FACE)

        GLES20.glUseProgram(mainProgram)
        resetMainGlStateCache()
        GLES20.glUniformMatrix4fv(uVp, 1, false, passVp, 0)
        GLES20.glUniformMatrix4fv(uLightVp, 1, false, lightVpMat, 0)
        GLES20.glUniform3f(uCamPos, passCamX, passCamY, passCamZ)
        GLES20.glUniform1f(uWindTime, elapsed)
        GLES20.glUniform1f(uWeatherTime, elapsed)
        GLES20.glUniform4f(uWeatherA, weather.overcast, weather.wetness, weather.snowAccum, weather.fogBoost)
        GLES20.glUniform4f(uWeatherB, weather.lightningFlash, weather.windMult, weather.rainIntensity, weather.snowIntensity)
        GLES20.glUniform4f(uSeason, season.spring, season.summer, season.autumn, season.winter)
        if (uMainWrapClipX >= 0) GLES20.glUniform2f(uMainWrapClipX, clipMinX, clipMaxX)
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

        // Skip all 25 central village batches instantly when exploring other continents or outside [clipMinX, clipMaxX]
        if (hasLockedCentralVillage && 98f >= clipMinX && -98f <= clipMaxX && worldExpansion.isSphereVisible(0f, 4f, 4f, 98f)) {
            var stateMode = 0 // 0=opaque, 1=road/junction blend, 2=feathered ground blend
            for (i in staticBatches.indices) {
                val batch = staticBatches[i]
                if (batch.cx + batch.radius < clipMinX || batch.cx - batch.radius > clipMaxX) continue
                if (!worldExpansion.isSphereVisible(batch.cx, batch.cy, batch.cz, batch.radius)) continue
                val mat = materialByOrdinal[batch.mat.ordinal] ?: continue
                setWindStrength(batch.windAmt)
                val groundMode = when {
                    batch.isGround && expansionUploaded -> 2f
                    batch.isGround -> 1f
                    batch.isRoad -> -1f
                    batch.isJunction -> -2f
                    batch.isCutout -> -3f
                    batch.isTreeLeaves -> -7f
                    else -> 0f
                }
                setIsGround(groundMode)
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
            setIsGround(0f)
            worldExpansion.drawSettlements(
                materials = materials,
                bindMaterialAndWind = settlementMaterialBinder,
                aPos = aPos,
                aNorm = aNorm,
                aUv = aUv,
                aCol = aCol,
                camX = passCamX,
                camY = passCamY,
                camZ = passCamZ,
                clipMinX = clipMinX,
                clipMaxX = clipMaxX
            )
            cachedMainVbo = -1
            setIsGround(0f)
        }

        // 2. Sculpted living village actors & world wildlife
        if (isPrimaryPass) {
            if (nearVillage) {
                setWindStrength(0f)
                setIsGround(0f)
                renderSculptedActors(dt, elapsed)
            }
            if (nearAurelia && expansionUploaded && windpumpUploaded) {
                setWindStrength(0f)
                renderCattleRanchWindpump(dt, elapsed, weather)
            }
            if (nearAurelia && expansionUploaded && infantryUploaded) {
                setWindStrength(0f)
                renderBarracksInfantry(elapsed)
            }
            if (expansionUploaded && militaryUnitsUploaded) {
                setWindStrength(0f)
                renderSpecializedMilitaryUnits(dt, elapsed, nearAurelia)
                if (nearAurelia) {
                    renderCitadelGatesAndGuards(dt, elapsed)
                }
                renderOceanWhalesAndSharks(elapsed, camXOverride = passCamX)
                renderTerrestrialWildlife(elapsed, focusXOverride = passTargetX)
            }
        } else if (expansionUploaded && militaryUnitsUploaded) {
            setWindStrength(0f)
            renderOceanWhalesAndSharks(elapsed, camXOverride = passCamX)
            renderTerrestrialWildlife(elapsed, focusXOverride = passTargetX)
        }
        disableMainAttribs()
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
                setIsGround(-6f)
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
            setIsGround(-8f)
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
            setIsGround(0f)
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
                setIsGround(-6f)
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
            setIsGround(-4f)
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
            setIsGround(-5f)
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

        setIsGround(0f)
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
            setIsGround(-6f)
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
        setIsGround(0f)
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
        GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
        var lastDetBreed = -1
        for (k in 0 until count) {
            val bIdx = breeds[k]
            val vCount = pigDetailVertCounts[bIdx]
            if (vCount <= 0) continue
            if (bIdx != lastDetBreed) {
                bindMainVboPointers(pigDetailVbos[bIdx])
                lastDetBreed = bIdx
            }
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

        val ls = WorldGeography.OUTER_LANDMARK_SCALE
        GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
        GLES20.glUniform3f(uActorPos, px, py, pz)
        GLES20.glUniform2f(uActorRot, wCos * ls, wSin * ls)
        GLES20.glUniform4f(uActorAnim, windpumpRotorAngle, pumpStroke, vaneFlutter, 14.0f)
        GLES20.glUniform4f(uActorLook, 0f, 0f, 0f, 0f)

        // Pass 1: Cast-iron swivel head, bevel gearbox, 18-blade galvanized rotor wheel, brass spinner & pump rod
        if (windpumpMetalVbo != 0 && windpumpMetalVertCount > 0) {
            setIsGround(-9f)
            bindMaterial(canvasMat)
            bindMainVboPointers(windpumpMetalVbo)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, windpumpMetalVertCount)
        }
        // Pass 2: Painted weathered barn-red timber tail rudder vane pointing downwind
        if (windpumpVaneVbo != 0 && windpumpVaneVertCount > 0) {
            setIsGround(0f)
            bindMaterial(vaneMat)
            bindMainVboPointers(windpumpVaneVbo)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, windpumpVaneVertCount)
        }

        // Restore neutral actor uniforms for subsequent passes
        setIsGround(0f)
        GLES20.glUniform3f(uActorPos, 0f, 0f, 0f)
        GLES20.glUniform2f(uActorRot, 1f, 0f)
        GLES20.glUniform4f(uActorAnim, 0f, 0f, 0f, 0f)
    }

    private fun uploadInfantryMesh(mesh: InfantryUnitMesh) {
        if (mesh.bodyVerts.isNotEmpty()) {
            infantryBodyVbo = uploadFloatBuffer(mesh.bodyVerts)
            infantryBodyVertCount = mesh.bodyVerts.size / 11
        }
        if (mesh.coatVerts.isNotEmpty()) {
            infantryCoatVbo = uploadFloatBuffer(mesh.coatVerts)
            infantryCoatVertCount = mesh.coatVerts.size / 11
        }
        if (mesh.metalVerts.isNotEmpty()) {
            infantryMetalVbo = uploadFloatBuffer(mesh.metalVerts)
            infantryMetalVertCount = mesh.metalVerts.size / 11
        }
        barracksInfantry = WorldBarracksBuilder.buildBarracksInfantryActors()
        infantryUploaded = true
    }

    /**
     * Renders all 23 Sword-Only Royal Infantrymen inside the Anno Infantry Barracks with smooth,
     * martial 60fps GPU sword-swinging training combos (overhead cleave, diagonal forehand cut &
     * reverse slash), torso twist, forward strike lunge, empty left balance-arm counter-swing,
     * metallic gleaming broadsword blades & soft grounded contact shadows!
     */
    private fun renderBarracksInfantry(elapsed: Float) {
        val actors = barracksInfantry
        if (actors.isEmpty() || distance > 540f) return
        if (!isSiteWithinRange(WorldGeography.BARRACKS_X, WorldGeography.BARRACKS_Z, 520f)) return
        if (!worldExpansion.isSphereVisible(WorldGeography.BARRACKS_X, 2.5f, WorldGeography.BARRACKS_Z, 28f)) return

        val canvasMat = materials[MatId.CANVAS_COLOR] ?: return
        val n = actors.size
        // Precompute per-soldier swordsmanship kinematic pose once for all 3 material passes (zero heap alloc!)
        ensureActorScratch(n)
        val swPitch = actF0
        val swCross = actF1
        val swTwist = actF2
        val swLunge = actF3
        val swBreath = actF4
        val swHeadYaw = actF5
        val swRoll = actF6
        val aCos = actF7
        val aSin = actF8

        fun smooth01(x: Float): Float {
            val t = x.coerceIn(0f, 1f)
            return t * t * (3f - 2f * t)
        }
        fun lerpF(a: Float, b: Float, t: Float): Float = a + (b - a) * t

        for (i in 0 until n) {
            val ls = WorldGeography.OUTER_LANDMARK_SCALE
            val a = actors[i]
            aCos[i] = cos(a.yaw) * ls
            aSin[i] = sin(a.yaw) * ls
            val breath = sin(elapsed * 2.3f + a.phase * 1.7f)
            swBreath[i] = breath

            if (!a.isTraining) {
                // Gatehouse Sentries: alert guard stance holding drawn steel broadsword + gentle head scan & occasional salute
                val scan = sin(elapsed * 0.65f + a.phase) * 0.24f
                val saluteCycle = ((elapsed * 0.14f + a.phase * 0.2f) % 1f + 1f) % 1f
                val salute = if (saluteCycle < 0.22f) {
                    sin((saluteCycle / 0.22f) * PI.toFloat())
                } else 0f
                swPitch[i] = -0.14f - salute * 0.58f + breath * 0.025f
                swCross[i] = 0.10f * salute
                swTwist[i] = 0.04f * salute
                swLunge[i] = 0f
                swHeadYaw[i] = scan
                swRoll[i] = -0.06f * salute
            } else {
                // Active Sword-Swinging Training Combos (3-beat martial rhythm: Wind-up -> Fast Slash -> Follow-through -> Guard!)
                val speed = if (a.isOfficer) 0.78f else 0.94f
                val beatLen = 1.62f / speed
                val rawT = elapsed + a.phase * 1.35f
                val beatIdx = (((rawT / beatLen).toInt() + a.comboStyle) % 3 + 3) % 3
                val u = ((rawT % beatLen) + beatLen) % beatLen / beatLen // 0..1 within single sword cut

                // Asymmetric martial timing curve:
                // 0.00..0.34: deliberate wind-up coil
                // 0.34..0.54: explosive high-speed sword slash strike!
                // 0.54..0.72: crisp impact hold & follow-through
                // 0.72..1.00: controlled return to ready swordsman guard
                val pitch: Float
                val cross: Float
                val twist: Float
                val lunge: Float
                val roll: Float

                when (beatIdx) {
                    0 -> {
                        // Cut 1: Powerful Overhead Cleave (high overhead wind-up -> crisp downward strike!)
                        if (u < 0.34f) {
                            val k = smooth01(u / 0.34f)
                            pitch = lerpF(-0.08f, -1.32f, k)
                            cross = lerpF(0.0f, -0.14f, k)
                            twist = lerpF(0.0f, -0.26f, k)
                            lunge = 0f
                            roll = lerpF(0.0f, -0.16f, k)
                        } else if (u < 0.54f) {
                            val k = smooth01((u - 0.34f) / 0.20f)
                            pitch = lerpF(-1.32f, 0.92f, k)
                            cross = lerpF(-0.14f, 0.28f, k)
                            twist = lerpF(-0.26f, 0.34f, k)
                            lunge = k
                            roll = lerpF(-0.16f, 0.14f, k)
                        } else if (u < 0.70f) {
                            val k = smooth01((u - 0.54f) / 0.16f)
                            pitch = lerpF(0.92f, 0.84f, k)
                            cross = lerpF(0.28f, 0.24f, k)
                            twist = lerpF(0.34f, 0.28f, k)
                            lunge = lerpF(1.0f, 0.75f, k)
                            roll = lerpF(0.14f, 0.10f, k)
                        } else {
                            val k = smooth01((u - 0.70f) / 0.30f)
                            pitch = lerpF(0.84f, -0.08f, k)
                            cross = lerpF(0.24f, 0.0f, k)
                            twist = lerpF(0.28f, 0.0f, k)
                            lunge = lerpF(0.75f, 0.0f, k)
                            roll = lerpF(0.10f, 0.0f, k)
                        }
                    }
                    1 -> {
                        // Cut 2: Sweeping Diagonal Forehand Slash (high-right shoulder -> low-left hip!)
                        if (u < 0.34f) {
                            val k = smooth01(u / 0.34f)
                            pitch = lerpF(-0.08f, -0.92f, k)
                            cross = lerpF(0.0f, -0.72f, k)
                            twist = lerpF(0.0f, -0.42f, k)
                            lunge = 0f
                            roll = lerpF(0.0f, -0.52f, k)
                        } else if (u < 0.54f) {
                            val k = smooth01((u - 0.34f) / 0.20f)
                            pitch = lerpF(-0.92f, 0.68f, k)
                            cross = lerpF(-0.72f, 0.82f, k)
                            twist = lerpF(-0.42f, 0.46f, k)
                            lunge = k * 0.92f
                            roll = lerpF(-0.52f, 0.36f, k)
                        } else if (u < 0.70f) {
                            val k = smooth01((u - 0.54f) / 0.16f)
                            pitch = lerpF(0.68f, 0.60f, k)
                            cross = lerpF(0.82f, 0.74f, k)
                            twist = lerpF(0.46f, 0.38f, k)
                            lunge = lerpF(0.92f, 0.68f, k)
                            roll = lerpF(0.36f, 0.28f, k)
                        } else {
                            val k = smooth01((u - 0.70f) / 0.30f)
                            pitch = lerpF(0.60f, -0.08f, k)
                            cross = lerpF(0.74f, 0.0f, k)
                            twist = lerpF(0.38f, 0.0f, k)
                            lunge = lerpF(0.68f, 0.0f, k)
                            roll = lerpF(0.28f, 0.0f, k)
                        }
                    }
                    else -> {
                        // Cut 3: Reverse Horizontal/Rising Backhand Slash (left-hip coil -> wide right sweep!)
                        if (u < 0.34f) {
                            val k = smooth01(u / 0.34f)
                            pitch = lerpF(-0.08f, 0.42f, k)
                            cross = lerpF(0.0f, 0.78f, k)
                            twist = lerpF(0.0f, 0.40f, k)
                            lunge = 0f
                            roll = lerpF(0.0f, 0.48f, k)
                        } else if (u < 0.54f) {
                            val k = smooth01((u - 0.34f) / 0.20f)
                            pitch = lerpF(0.42f, -0.52f, k)
                            cross = lerpF(0.78f, -0.74f, k)
                            twist = lerpF(0.40f, -0.38f, k)
                            lunge = k * 0.85f
                            roll = lerpF(0.48f, -0.44f, k)
                        } else if (u < 0.70f) {
                            val k = smooth01((u - 0.54f) / 0.16f)
                            pitch = lerpF(-0.52f, -0.44f, k)
                            cross = lerpF(-0.74f, -0.64f, k)
                            twist = lerpF(-0.38f, -0.30f, k)
                            lunge = lerpF(0.85f, 0.60f, k)
                            roll = lerpF(-0.44f, -0.34f, k)
                        } else {
                            val k = smooth01((u - 0.70f) / 0.30f)
                            pitch = lerpF(-0.44f, -0.08f, k)
                            cross = lerpF(-0.64f, 0.0f, k)
                            twist = lerpF(-0.30f, 0.0f, k)
                            lunge = lerpF(0.60f, 0.0f, k)
                            roll = lerpF(-0.34f, 0.0f, k)
                        }
                    }
                }
                swPitch[i] = pitch
                swCross[i] = cross
                swTwist[i] = twist
                swLunge[i] = lunge
                swHeadYaw[i] = -twist * 0.45f // Eyes stay locked onto target/dummy during torso twist!
                swRoll[i] = roll
            }
        }

        // Pass 0: Soft afternoon contact shadows beneath every infantryman (reuses villagerShadowVbo)
        if (villagerShadowVbo != 0 && distance < 260f) {
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            GLES20.glDepthMask(false)
            setIsGround(-6f)
            GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
            GLES20.glUniform4f(uActorAnim, 0f, 0f, 0f, 0f)
            GLES20.glUniform4f(uActorLook, 0f, 0f, 0f, 0f)
            bindMainVboPointers(villagerShadowVbo)
            for (i in 0 until n) {
                val a = actors[i]
                GLES20.glUniform3f(uActorPos, a.x + 0.08f, a.y + 0.015f, a.z + 0.06f)
                GLES20.glUniform2f(uActorRot, 1.35f * WorldGeography.OUTER_LANDMARK_SCALE, 0f)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)
            }
            GLES20.glDepthMask(true)
            GLES20.glDisable(GLES20.GL_BLEND)
        }

        // Pass 1: Boots, breeches, leather belt, head & gauntlets (matte canvas PBR)
        bindMaterial(canvasMat)
        setIsGround(0f)
        if (infantryBodyVbo != 0 && infantryBodyVertCount > 0) {
            GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
            bindMainVboPointers(infantryBodyVbo)
            for (i in 0 until n) {
                val a = actors[i]
                GLES20.glUniform3f(uActorPos, a.x, a.y, a.z)
                GLES20.glUniform2f(uActorRot, aCos[i], aSin[i])
                GLES20.glUniform4f(uActorAnim, swPitch[i], swCross[i], swTwist[i], 19.0f)
                GLES20.glUniform4f(uActorLook, swLunge[i], swBreath[i], swHeadYaw[i], swRoll[i])
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, infantryBodyVertCount)
            }
        }

        // Pass 2: Regimental Surcoat & Sleeves (Royal Crimson for Infantrymen, Royal Navy for Drill Commander!)
        if (infantryCoatVbo != 0 && infantryCoatVertCount > 0) {
            bindMainVboPointers(infantryCoatVbo)
            for (i in 0 until n) {
                val a = actors[i]
                if (a.isOfficer) {
                    GLES20.glUniform3f(uActorTint, 0.14f, 0.24f, 0.50f)
                } else {
                    GLES20.glUniform3f(uActorTint, 0.80f, 0.16f, 0.16f)
                }
                GLES20.glUniform3f(uActorPos, a.x, a.y, a.z)
                GLES20.glUniform2f(uActorRot, aCos[i], aSin[i])
                GLES20.glUniform4f(uActorAnim, swPitch[i], swCross[i], swTwist[i], 19.0f)
                GLES20.glUniform4f(uActorLook, swLunge[i], swBreath[i], swHeadYaw[i], swRoll[i])
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, infantryCoatVertCount)
            }
        }

        // Pass 3: Brushed Steel Helmet, Cuirass, Pauldrons, Gilded Hilt & Gleaming Steel Broadsword (uIsGround = -9f metallic!)
        if (infantryMetalVbo != 0 && infantryMetalVertCount > 0) {
            setIsGround(-9f)
            GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
            bindMainVboPointers(infantryMetalVbo)
            for (i in 0 until n) {
                val a = actors[i]
                GLES20.glUniform3f(uActorPos, a.x, a.y, a.z)
                GLES20.glUniform2f(uActorRot, aCos[i], aSin[i])
                GLES20.glUniform4f(uActorAnim, swPitch[i], swCross[i], swTwist[i], 19.0f)
                GLES20.glUniform4f(uActorLook, swLunge[i], swBreath[i], swHeadYaw[i], swRoll[i])
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, infantryMetalVertCount)
            }
        }

        // Restore neutral actor uniforms for subsequent passes
        setIsGround(0f)
        GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
        GLES20.glUniform3f(uActorPos, 0f, 0f, 0f)
        GLES20.glUniform2f(uActorRot, 1f, 0f)
        GLES20.glUniform4f(uActorAnim, 0f, 0f, 0f, 0f)
        GLES20.glUniform4f(uActorLook, 0f, 0f, 0f, 0f)
    }

    private fun uploadMilitaryUnitMeshes(meshes: MilitaryUnitMeshes) {
        if (meshes.archer.bodyVerts.isNotEmpty()) { archerBodyVbo = uploadFloatBuffer(meshes.archer.bodyVerts); archerBodyCount = meshes.archer.bodyVerts.size / 11 }
        if (meshes.archer.coatVerts.isNotEmpty()) { archerCoatVbo = uploadFloatBuffer(meshes.archer.coatVerts); archerCoatCount = meshes.archer.coatVerts.size / 11 }
        if (meshes.archer.metalVerts.isNotEmpty()) { archerMetalVbo = uploadFloatBuffer(meshes.archer.metalVerts); archerMetalCount = meshes.archer.metalVerts.size / 11 }
        if (meshes.archer.arrowVerts.isNotEmpty()) { archerArrowVbo = uploadFloatBuffer(meshes.archer.arrowVerts); archerArrowCount = meshes.archer.arrowVerts.size / 11 }

        if (meshes.spearman.bodyVerts.isNotEmpty()) { spearBodyVbo = uploadFloatBuffer(meshes.spearman.bodyVerts); spearBodyCount = meshes.spearman.bodyVerts.size / 11 }
        if (meshes.spearman.coatVerts.isNotEmpty()) { spearCoatVbo = uploadFloatBuffer(meshes.spearman.coatVerts); spearCoatCount = meshes.spearman.coatVerts.size / 11 }
        if (meshes.spearman.metalVerts.isNotEmpty()) { spearMetalVbo = uploadFloatBuffer(meshes.spearman.metalVerts); spearMetalCount = meshes.spearman.metalVerts.size / 11 }

        if (meshes.cavalry.horseVerts.isNotEmpty()) { cavHorseVbo = uploadFloatBuffer(meshes.cavalry.horseVerts); cavHorseCount = meshes.cavalry.horseVerts.size / 11 }
        if (meshes.cavalry.detailVerts.isNotEmpty()) { cavDetailVbo = uploadFloatBuffer(meshes.cavalry.detailVerts); cavDetailCount = meshes.cavalry.detailVerts.size / 11 }
        if (meshes.cavalry.coatVerts.isNotEmpty()) { cavCoatVbo = uploadFloatBuffer(meshes.cavalry.coatVerts); cavCoatCount = meshes.cavalry.coatVerts.size / 11 }
        if (meshes.cavalry.metalVerts.isNotEmpty()) { cavMetalVbo = uploadFloatBuffer(meshes.cavalry.metalVerts); cavMetalCount = meshes.cavalry.metalVerts.size / 11 }

        if (meshes.stableHorse.coatVerts.isNotEmpty()) { stableHorseCoatVbo = uploadFloatBuffer(meshes.stableHorse.coatVerts); stableHorseCoatCount = meshes.stableHorse.coatVerts.size / 11 }
        if (meshes.stableHorse.detailVerts.isNotEmpty()) { stableHorseDetailVbo = uploadFloatBuffer(meshes.stableHorse.detailVerts); stableHorseDetailCount = meshes.stableHorse.detailVerts.size / 11 }
        if (meshes.stableHorse.glintVerts.isNotEmpty()) { stableHorseGlintVbo = uploadFloatBuffer(meshes.stableHorse.glintVerts); stableHorseGlintCount = meshes.stableHorse.glintVerts.size / 11 }

        if (meshes.trebuchet.woodVerts.isNotEmpty()) { trebuchetWoodVbo = uploadFloatBuffer(meshes.trebuchet.woodVerts); trebuchetWoodCount = meshes.trebuchet.woodVerts.size / 11 }
        if (meshes.trebuchet.metalVerts.isNotEmpty()) { trebuchetMetalVbo = uploadFloatBuffer(meshes.trebuchet.metalVerts); trebuchetMetalCount = meshes.trebuchet.metalVerts.size / 11 }
        if (meshes.trebuchet.boulderVerts.isNotEmpty()) { trebuchetBoulderVbo = uploadFloatBuffer(meshes.trebuchet.boulderVerts); trebuchetBoulderCount = meshes.trebuchet.boulderVerts.size / 11 }

        if (meshes.siegeEngineer.bodyVerts.isNotEmpty()) { siegeEngBodyVbo = uploadFloatBuffer(meshes.siegeEngineer.bodyVerts); siegeEngBodyCount = meshes.siegeEngineer.bodyVerts.size / 11 }
        if (meshes.siegeEngineer.coatVerts.isNotEmpty()) { siegeEngCoatVbo = uploadFloatBuffer(meshes.siegeEngineer.coatVerts); siegeEngCoatCount = meshes.siegeEngineer.coatVerts.size / 11 }
        if (meshes.siegeEngineer.metalVerts.isNotEmpty()) { siegeEngMetalVbo = uploadFloatBuffer(meshes.siegeEngineer.metalVerts); siegeEngMetalCount = meshes.siegeEngineer.metalVerts.size / 11 }

        val marketMesh = WorldMarketplaceBuilder.buildMarketCitizenUnitMesh()
        if (marketMesh.bodyVerts.isNotEmpty()) { marketCitBodyVbo = uploadFloatBuffer(marketMesh.bodyVerts); marketCitBodyCount = marketMesh.bodyVerts.size / 11 }
        if (marketMesh.coatVerts.isNotEmpty()) { marketCitCoatVbo = uploadFloatBuffer(marketMesh.coatVerts); marketCitCoatCount = marketMesh.coatVerts.size / 11 }
        if (marketMesh.metalVerts.isNotEmpty()) { marketCitMetalVbo = uploadFloatBuffer(marketMesh.metalVerts); marketCitMetalCount = marketMesh.metalVerts.size / 11 }

        val smelterMesh = WorldSmelterBuilder.buildSmelterWorkerUnitMesh()
        if (smelterMesh.bodyVerts.isNotEmpty()) { smelterWorkBodyVbo = uploadFloatBuffer(smelterMesh.bodyVerts); smelterWorkBodyCount = smelterMesh.bodyVerts.size / 11 }
        if (smelterMesh.coatVerts.isNotEmpty()) { smelterWorkCoatVbo = uploadFloatBuffer(smelterMesh.coatVerts); smelterWorkCoatCount = smelterMesh.coatVerts.size / 11 }
        if (smelterMesh.metalVerts.isNotEmpty()) { smelterWorkMetalVbo = uploadFloatBuffer(smelterMesh.metalVerts); smelterWorkMetalCount = smelterMesh.metalVerts.size / 11 }

        val orchardMesh = WorldOrchardBuilder.buildOrchardPickerUnitMesh()
        if (orchardMesh.bodyVerts.isNotEmpty()) { orchardPickBodyVbo = uploadFloatBuffer(orchardMesh.bodyVerts); orchardPickBodyCount = orchardMesh.bodyVerts.size / 11 }
        if (orchardMesh.coatVerts.isNotEmpty()) { orchardPickCoatVbo = uploadFloatBuffer(orchardMesh.coatVerts); orchardPickCoatCount = orchardMesh.coatVerts.size / 11 }
        if (orchardMesh.metalVerts.isNotEmpty()) { orchardPickMetalVbo = uploadFloatBuffer(orchardMesh.metalVerts); orchardPickMetalCount = orchardMesh.metalVerts.size / 11 }

        val wheelMesh = WorldSawmillBuilder.buildSawmillWheelMesh()
        if (wheelMesh.woodVerts.isNotEmpty()) { sawmillWheelWoodVbo = uploadFloatBuffer(wheelMesh.woodVerts); sawmillWheelWoodCount = wheelMesh.woodVerts.size / 11 }
        if (wheelMesh.metalVerts.isNotEmpty()) { sawmillWheelMetalVbo = uploadFloatBuffer(wheelMesh.metalVerts); sawmillWheelMetalCount = wheelMesh.metalVerts.size / 11 }

        val sawmillMesh = WorldSawmillBuilder.buildSawmillWorkerUnitMesh()
        if (sawmillMesh.bodyVerts.isNotEmpty()) { sawmillWorkBodyVbo = uploadFloatBuffer(sawmillMesh.bodyVerts); sawmillWorkBodyCount = sawmillMesh.bodyVerts.size / 11 }
        if (sawmillMesh.coatVerts.isNotEmpty()) { sawmillWorkCoatVbo = uploadFloatBuffer(sawmillMesh.coatVerts); sawmillWorkCoatCount = sawmillMesh.coatVerts.size / 11 }
        if (sawmillMesh.metalVerts.isNotEmpty()) { sawmillWorkMetalVbo = uploadFloatBuffer(sawmillMesh.metalVerts); sawmillWorkMetalCount = sawmillMesh.metalVerts.size / 11 }

        val clinicMesh = WorldClinicBuilder.buildClinicStaffUnitMesh()
        if (clinicMesh.bodyVerts.isNotEmpty()) { clinicStaffBodyVbo = uploadFloatBuffer(clinicMesh.bodyVerts); clinicStaffBodyCount = clinicMesh.bodyVerts.size / 11 }
        if (clinicMesh.coatVerts.isNotEmpty()) { clinicStaffCoatVbo = uploadFloatBuffer(clinicMesh.coatVerts); clinicStaffCoatCount = clinicMesh.coatVerts.size / 11 }
        if (clinicMesh.metalVerts.isNotEmpty()) { clinicStaffMetalVbo = uploadFloatBuffer(clinicMesh.metalVerts); clinicStaffMetalCount = clinicMesh.metalVerts.size / 11 }

        val warehouseMesh = WorldWarehouseBuilder.buildWarehouseWorkerUnitMesh()
        if (warehouseMesh.bodyVerts.isNotEmpty()) { warehouseWorkBodyVbo = uploadFloatBuffer(warehouseMesh.bodyVerts); warehouseWorkBodyCount = warehouseMesh.bodyVerts.size / 11 }
        if (warehouseMesh.coatVerts.isNotEmpty()) { warehouseWorkCoatVbo = uploadFloatBuffer(warehouseMesh.coatVerts); warehouseWorkCoatCount = warehouseMesh.coatVerts.size / 11 }
        if (warehouseMesh.metalVerts.isNotEmpty()) { warehouseWorkMetalVbo = uploadFloatBuffer(warehouseMesh.metalVerts); warehouseWorkMetalCount = warehouseMesh.metalVerts.size / 11 }

        val harborMesh = WorldHarborBuilder.buildHarborWorkerUnitMesh()
        if (harborMesh.bodyVerts.isNotEmpty()) { harborWorkBodyVbo = uploadFloatBuffer(harborMesh.bodyVerts); harborWorkBodyCount = harborMesh.bodyVerts.size / 11 }
        if (harborMesh.coatVerts.isNotEmpty()) { harborWorkCoatVbo = uploadFloatBuffer(harborMesh.coatVerts); harborWorkCoatCount = harborMesh.coatVerts.size / 11 }
        if (harborMesh.metalVerts.isNotEmpty()) { harborWorkMetalVbo = uploadFloatBuffer(harborMesh.metalVerts); harborWorkMetalCount = harborMesh.metalVerts.size / 11 }

        val shipyardMesh = WorldShipyardBuilder.buildShipyardWorkerUnitMesh()
        if (shipyardMesh.bodyVerts.isNotEmpty()) { shipyardWorkBodyVbo = uploadFloatBuffer(shipyardMesh.bodyVerts); shipyardWorkBodyCount = shipyardMesh.bodyVerts.size / 11 }
        if (shipyardMesh.coatVerts.isNotEmpty()) { shipyardWorkCoatVbo = uploadFloatBuffer(shipyardMesh.coatVerts); shipyardWorkCoatCount = shipyardMesh.coatVerts.size / 11 }
        if (shipyardMesh.metalVerts.isNotEmpty()) { shipyardWorkMetalVbo = uploadFloatBuffer(shipyardMesh.metalVerts); shipyardWorkMetalCount = shipyardMesh.metalVerts.size / 11 }

        val potteryMesh = WorldPotteryWorkshopBuilder.buildPotteryWorkerUnitMesh()
        if (potteryMesh.bodyVerts.isNotEmpty()) { potteryWorkBodyVbo = uploadFloatBuffer(potteryMesh.bodyVerts); potteryWorkBodyCount = potteryMesh.bodyVerts.size / 11 }
        if (potteryMesh.coatVerts.isNotEmpty()) { potteryWorkCoatVbo = uploadFloatBuffer(potteryMesh.coatVerts); potteryWorkCoatCount = potteryMesh.coatVerts.size / 11 }
        if (potteryMesh.metalVerts.isNotEmpty()) { potteryWorkMetalVbo = uploadFloatBuffer(potteryMesh.metalVerts); potteryWorkMetalCount = potteryMesh.metalVerts.size / 11 }

        val mushroomMesh = WorldMushroomFarmBuilder.buildMushroomWorkerUnitMesh()
        if (mushroomMesh.bodyVerts.isNotEmpty()) { mushroomWorkBodyVbo = uploadFloatBuffer(mushroomMesh.bodyVerts); mushroomWorkBodyCount = mushroomMesh.bodyVerts.size / 11 }
        if (mushroomMesh.coatVerts.isNotEmpty()) { mushroomWorkCoatVbo = uploadFloatBuffer(mushroomMesh.coatVerts); mushroomWorkCoatCount = mushroomMesh.coatVerts.size / 11 }
        if (mushroomMesh.metalVerts.isNotEmpty()) { mushroomWorkMetalVbo = uploadFloatBuffer(mushroomMesh.metalVerts); mushroomWorkMetalCount = mushroomMesh.metalVerts.size / 11 }

        val silkwormMesh = WorldSilkwormFarmBuilder.buildSilkwormWorkerUnitMesh()
        if (silkwormMesh.bodyVerts.isNotEmpty()) { silkwormWorkBodyVbo = uploadFloatBuffer(silkwormMesh.bodyVerts); silkwormWorkBodyCount = silkwormMesh.bodyVerts.size / 11 }
        if (silkwormMesh.coatVerts.isNotEmpty()) { silkwormWorkCoatVbo = uploadFloatBuffer(silkwormMesh.coatVerts); silkwormWorkCoatCount = silkwormMesh.coatVerts.size / 11 }
        if (silkwormMesh.propVerts.isNotEmpty()) { silkwormWorkPropVbo = uploadFloatBuffer(silkwormMesh.propVerts); silkwormWorkPropCount = silkwormMesh.propVerts.size / 11 }

        val weavingMesh = WorldWeavingMillBuilder.buildWeavingWorkerUnitMesh()
        if (weavingMesh.bodyVerts.isNotEmpty()) { weavingWorkBodyVbo = uploadFloatBuffer(weavingMesh.bodyVerts); weavingWorkBodyCount = weavingMesh.bodyVerts.size / 11 }
        if (weavingMesh.coatVerts.isNotEmpty()) { weavingWorkCoatVbo = uploadFloatBuffer(weavingMesh.coatVerts); weavingWorkCoatCount = weavingMesh.coatVerts.size / 11 }
        if (weavingMesh.propVerts.isNotEmpty()) { weavingWorkPropVbo = uploadFloatBuffer(weavingMesh.propVerts); weavingWorkPropCount = weavingMesh.propVerts.size / 11 }

        val garmentMesh = WorldGarmentWorkshopBuilder.buildGarmentWorkerUnitMesh()
        if (garmentMesh.bodyVerts.isNotEmpty()) { garmentWorkBodyVbo = uploadFloatBuffer(garmentMesh.bodyVerts); garmentWorkBodyCount = garmentMesh.bodyVerts.size / 11 }
        if (garmentMesh.coatVerts.isNotEmpty()) { garmentWorkCoatVbo = uploadFloatBuffer(garmentMesh.coatVerts); garmentWorkCoatCount = garmentMesh.coatVerts.size / 11 }
        if (garmentMesh.propVerts.isNotEmpty()) { garmentWorkPropVbo = uploadFloatBuffer(garmentMesh.propVerts); garmentWorkPropCount = garmentMesh.propVerts.size / 11 }

        val saltMesh = WorldCoastalEstatesBuilder.buildSaltWorkerUnitMesh()
        if (saltMesh.bodyVerts.isNotEmpty()) { saltWorkBodyVbo = uploadFloatBuffer(saltMesh.bodyVerts); saltWorkBodyCount = saltMesh.bodyVerts.size / 11 }
        if (saltMesh.coatVerts.isNotEmpty()) { saltWorkCoatVbo = uploadFloatBuffer(saltMesh.coatVerts); saltWorkCoatCount = saltMesh.coatVerts.size / 11 }
        if (saltMesh.propVerts.isNotEmpty()) { saltWorkPropVbo = uploadFloatBuffer(saltMesh.propVerts); saltWorkPropCount = saltMesh.propVerts.size / 11 }

        val caneMesh = WorldCoastalEstatesBuilder.buildSugarcaneWorkerUnitMesh()
        if (caneMesh.bodyVerts.isNotEmpty()) { caneWorkBodyVbo = uploadFloatBuffer(caneMesh.bodyVerts); caneWorkBodyCount = caneMesh.bodyVerts.size / 11 }
        if (caneMesh.coatVerts.isNotEmpty()) { caneWorkCoatVbo = uploadFloatBuffer(caneMesh.coatVerts); caneWorkCoatCount = caneMesh.coatVerts.size / 11 }
        if (caneMesh.propVerts.isNotEmpty()) { caneWorkPropVbo = uploadFloatBuffer(caneMesh.propVerts); caneWorkPropCount = caneMesh.propVerts.size / 11 }

        val vineyardMesh = WorldVineyardBuilder.buildVineyardWorkerUnitMesh()
        if (vineyardMesh.bodyVerts.isNotEmpty()) { vineyardWorkBodyVbo = uploadFloatBuffer(vineyardMesh.bodyVerts); vineyardWorkBodyCount = vineyardMesh.bodyVerts.size / 11 }
        if (vineyardMesh.coatVerts.isNotEmpty()) { vineyardWorkCoatVbo = uploadFloatBuffer(vineyardMesh.coatVerts); vineyardWorkCoatCount = vineyardMesh.coatVerts.size / 11 }
        if (vineyardMesh.propVerts.isNotEmpty()) { vineyardWorkPropVbo = uploadFloatBuffer(vineyardMesh.propVerts); vineyardWorkPropCount = vineyardMesh.propVerts.size / 11 }

        val wineryMesh = WorldWineryBuilder.buildWineryWorkerUnitMesh()
        if (wineryMesh.bodyVerts.isNotEmpty()) { wineryWorkBodyVbo = uploadFloatBuffer(wineryMesh.bodyVerts); wineryWorkBodyCount = wineryMesh.bodyVerts.size / 11 }
        if (wineryMesh.coatVerts.isNotEmpty()) { wineryWorkCoatVbo = uploadFloatBuffer(wineryMesh.coatVerts); wineryWorkCoatCount = wineryMesh.coatVerts.size / 11 }
        if (wineryMesh.propVerts.isNotEmpty()) { wineryWorkPropVbo = uploadFloatBuffer(wineryMesh.propVerts); wineryWorkPropCount = wineryMesh.propVerts.size / 11 }

        val armorMesh = WorldArmorWorkshopBuilder.buildArmorWorkerUnitMesh()
        if (armorMesh.bodyVerts.isNotEmpty()) { armorWorkBodyVbo = uploadFloatBuffer(armorMesh.bodyVerts); armorWorkBodyCount = armorMesh.bodyVerts.size / 11 }
        if (armorMesh.coatVerts.isNotEmpty()) { armorWorkCoatVbo = uploadFloatBuffer(armorMesh.coatVerts); armorWorkCoatCount = armorMesh.coatVerts.size / 11 }
        if (armorMesh.propVerts.isNotEmpty()) { armorWorkPropVbo = uploadFloatBuffer(armorMesh.propVerts); armorWorkPropCount = armorMesh.propVerts.size / 11 }

        val arrowMesh = WorldArrowWorkshopBuilder.buildArrowWorkerUnitMesh()
        if (arrowMesh.bodyVerts.isNotEmpty()) { arrowWorkBodyVbo = uploadFloatBuffer(arrowMesh.bodyVerts); arrowWorkBodyCount = arrowMesh.bodyVerts.size / 11 }
        if (arrowMesh.coatVerts.isNotEmpty()) { arrowWorkCoatVbo = uploadFloatBuffer(arrowMesh.coatVerts); arrowWorkCoatCount = arrowMesh.coatVerts.size / 11 }
        if (arrowMesh.propVerts.isNotEmpty()) { arrowWorkPropVbo = uploadFloatBuffer(arrowMesh.propVerts); arrowWorkPropCount = arrowMesh.propVerts.size / 11 }

        val pikeMesh = WorldPikeWorkshopBuilder.buildPikeWorkerUnitMesh()
        if (pikeMesh.bodyVerts.isNotEmpty()) { pikeWorkBodyVbo = uploadFloatBuffer(pikeMesh.bodyVerts); pikeWorkBodyCount = pikeMesh.bodyVerts.size / 11 }
        if (pikeMesh.coatVerts.isNotEmpty()) { pikeWorkCoatVbo = uploadFloatBuffer(pikeMesh.coatVerts); pikeWorkCoatCount = pikeMesh.coatVerts.size / 11 }
        if (pikeMesh.propVerts.isNotEmpty()) { pikeWorkPropVbo = uploadFloatBuffer(pikeMesh.propVerts); pikeWorkPropCount = pikeMesh.propVerts.size / 11 }

        val cannonMesh = WorldCannonWorkshopBuilder.buildCannonWorkerUnitMesh()
        if (cannonMesh.bodyVerts.isNotEmpty()) { cannonWorkBodyVbo = uploadFloatBuffer(cannonMesh.bodyVerts); cannonWorkBodyCount = cannonMesh.bodyVerts.size / 11 }
        if (cannonMesh.coatVerts.isNotEmpty()) { cannonWorkCoatVbo = uploadFloatBuffer(cannonMesh.coatVerts); cannonWorkCoatCount = cannonMesh.coatVerts.size / 11 }
        if (cannonMesh.propVerts.isNotEmpty()) { cannonWorkPropVbo = uploadFloatBuffer(cannonMesh.propVerts); cannonWorkPropCount = cannonMesh.propVerts.size / 11 }

        val universityMesh = WorldUniversityBuilder.buildUniversityScholarUnitMesh()
        if (universityMesh.bodyVerts.isNotEmpty()) { universityWorkBodyVbo = uploadFloatBuffer(universityMesh.bodyVerts); universityWorkBodyCount = universityMesh.bodyVerts.size / 11 }
        if (universityMesh.coatVerts.isNotEmpty()) { universityWorkCoatVbo = uploadFloatBuffer(universityMesh.coatVerts); universityWorkCoatCount = universityMesh.coatVerts.size / 11 }
        if (universityMesh.propVerts.isNotEmpty()) { universityWorkPropVbo = uploadFloatBuffer(universityMesh.propVerts); universityWorkPropCount = universityMesh.propVerts.size / 11 }

        val researchMesh = WorldResearchInstituteBuilder.buildResearchScientistUnitMesh()
        if (researchMesh.bodyVerts.isNotEmpty()) { researchWorkBodyVbo = uploadFloatBuffer(researchMesh.bodyVerts); researchWorkBodyCount = researchMesh.bodyVerts.size / 11 }
        if (researchMesh.coatVerts.isNotEmpty()) { researchWorkCoatVbo = uploadFloatBuffer(researchMesh.coatVerts); researchWorkCoatCount = researchMesh.coatVerts.size / 11 }
        if (researchMesh.propVerts.isNotEmpty()) { researchWorkPropVbo = uploadFloatBuffer(researchMesh.propVerts); researchWorkPropCount = researchMesh.propVerts.size / 11 }

        val sanctuaryMesh = WorldSanctuaryBuilder.buildSanctuaryClergyUnitMesh()
        if (sanctuaryMesh.bodyVerts.isNotEmpty()) { sanctuaryWorkBodyVbo = uploadFloatBuffer(sanctuaryMesh.bodyVerts); sanctuaryWorkBodyCount = sanctuaryMesh.bodyVerts.size / 11 }
        if (sanctuaryMesh.coatVerts.isNotEmpty()) { sanctuaryWorkCoatVbo = uploadFloatBuffer(sanctuaryMesh.coatVerts); sanctuaryWorkCoatCount = sanctuaryMesh.coatVerts.size / 11 }
        if (sanctuaryMesh.propVerts.isNotEmpty()) { sanctuaryWorkPropVbo = uploadFloatBuffer(sanctuaryMesh.propVerts); sanctuaryWorkPropCount = sanctuaryMesh.propVerts.size / 11 }

        val brickFactoryMesh = WorldBrickFactoryBuilder.buildBrickFactoryWorkerUnitMesh()
        if (brickFactoryMesh.bodyVerts.isNotEmpty()) { brickFactoryWorkBodyVbo = uploadFloatBuffer(brickFactoryMesh.bodyVerts); brickFactoryWorkBodyCount = brickFactoryMesh.bodyVerts.size / 11 }
        if (brickFactoryMesh.coatVerts.isNotEmpty()) { brickFactoryWorkCoatVbo = uploadFloatBuffer(brickFactoryMesh.coatVerts); brickFactoryWorkCoatCount = brickFactoryMesh.coatVerts.size / 11 }
        if (brickFactoryMesh.propVerts.isNotEmpty()) { brickFactoryWorkPropVbo = uploadFloatBuffer(brickFactoryMesh.propVerts); brickFactoryWorkPropCount = brickFactoryMesh.propVerts.size / 11 }

        val engineerCampMesh = WorldEngineerCampBuilder.buildEngineerWorkerUnitMesh()
        if (engineerCampMesh.bodyVerts.isNotEmpty()) { engineerCampWorkBodyVbo = uploadFloatBuffer(engineerCampMesh.bodyVerts); engineerCampWorkBodyCount = engineerCampMesh.bodyVerts.size / 11 }
        if (engineerCampMesh.coatVerts.isNotEmpty()) { engineerCampWorkCoatVbo = uploadFloatBuffer(engineerCampMesh.coatVerts); engineerCampWorkCoatCount = engineerCampMesh.coatVerts.size / 11 }
        if (engineerCampMesh.propVerts.isNotEmpty()) { engineerCampWorkPropVbo = uploadFloatBuffer(engineerCampMesh.propVerts); engineerCampWorkPropCount = engineerCampMesh.propVerts.size / 11 }

        val scoutCampMesh = WorldScoutCampBuilder.buildScoutWorkerUnitMesh()
        if (scoutCampMesh.bodyVerts.isNotEmpty()) { scoutCampWorkBodyVbo = uploadFloatBuffer(scoutCampMesh.bodyVerts); scoutCampWorkBodyCount = scoutCampMesh.bodyVerts.size / 11 }
        if (scoutCampMesh.coatVerts.isNotEmpty()) { scoutCampWorkCoatVbo = uploadFloatBuffer(scoutCampMesh.coatVerts); scoutCampWorkCoatCount = scoutCampMesh.coatVerts.size / 11 }
        if (scoutCampMesh.propVerts.isNotEmpty()) { scoutCampWorkPropVbo = uploadFloatBuffer(scoutCampMesh.propVerts); scoutCampWorkPropCount = scoutCampMesh.propVerts.size / 11 }

        val tavernMesh = WorldTavernBuilder.buildTavernUnitMesh()
        if (tavernMesh.bodyVerts.isNotEmpty()) { tavernWorkBodyVbo = uploadFloatBuffer(tavernMesh.bodyVerts); tavernWorkBodyCount = tavernMesh.bodyVerts.size / 11 }
        if (tavernMesh.coatVerts.isNotEmpty()) { tavernWorkCoatVbo = uploadFloatBuffer(tavernMesh.coatVerts); tavernWorkCoatCount = tavernMesh.coatVerts.size / 11 }
        if (tavernMesh.propVerts.isNotEmpty()) { tavernWorkPropVbo = uploadFloatBuffer(tavernMesh.propVerts); tavernWorkPropCount = tavernMesh.propVerts.size / 11 }

        val archaeologyMesh = WorldArchaeologyAcademyBuilder.buildArchaeologistUnitMesh()
        if (archaeologyMesh.bodyVerts.isNotEmpty()) { archaeologyWorkBodyVbo = uploadFloatBuffer(archaeologyMesh.bodyVerts); archaeologyWorkBodyCount = archaeologyMesh.bodyVerts.size / 11 }
        if (archaeologyMesh.coatVerts.isNotEmpty()) { archaeologyWorkCoatVbo = uploadFloatBuffer(archaeologyMesh.coatVerts); archaeologyWorkCoatCount = archaeologyMesh.coatVerts.size / 11 }
        if (archaeologyMesh.propVerts.isNotEmpty()) { archaeologyWorkPropVbo = uploadFloatBuffer(archaeologyMesh.propVerts); archaeologyWorkPropCount = archaeologyMesh.propVerts.size / 11 }

        val tradingPostMesh = WorldTradingPostBuilder.buildTradingPostWorkerUnitMesh()
        if (tradingPostMesh.bodyVerts.isNotEmpty()) { tradingPostWorkBodyVbo = uploadFloatBuffer(tradingPostMesh.bodyVerts); tradingPostWorkBodyCount = tradingPostMesh.bodyVerts.size / 11 }
        if (tradingPostMesh.coatVerts.isNotEmpty()) { tradingPostWorkCoatVbo = uploadFloatBuffer(tradingPostMesh.coatVerts); tradingPostWorkCoatCount = tradingPostMesh.coatVerts.size / 11 }
        if (tradingPostMesh.metalVerts.isNotEmpty()) { tradingPostWorkMetalVbo = uploadFloatBuffer(tradingPostMesh.metalVerts); tradingPostWorkMetalCount = tradingPostMesh.metalVerts.size / 11 }

        val bfVerts = WorldFlowerMeadowsBuilder.buildButterflyUnitMesh()
        if (bfVerts.isNotEmpty()) { butterflyVbo = uploadFloatBuffer(bfVerts); butterflyCount = bfVerts.size / 11 }
        val beeVerts = WorldFlowerMeadowsBuilder.buildBeeUnitMesh()
        if (beeVerts.isNotEmpty()) { beeVbo = uploadFloatBuffer(beeVerts); beeCount = beeVerts.size / 11 }

        val fishMeshes = WorldAquaticLifeBuilder.buildAquaticUnitMeshes()
        if (fishMeshes.sleekVerts.isNotEmpty()) { fishSleekVbo = uploadFloatBuffer(fishMeshes.sleekVerts); fishSleekCount = fishMeshes.sleekVerts.size / 11 }
        if (fishMeshes.deepVerts.isNotEmpty()) { fishDeepVbo = uploadFloatBuffer(fishMeshes.deepVerts); fishDeepCount = fishMeshes.deepVerts.size / 11 }
        if (fishMeshes.koiVerts.isNotEmpty()) { fishKoiVbo = uploadFloatBuffer(fishMeshes.koiVerts); fishKoiCount = fishMeshes.koiVerts.size / 11 }
        if (fishMeshes.sturgeonVerts.isNotEmpty()) { fishSturgeonVbo = uploadFloatBuffer(fishMeshes.sturgeonVerts); fishSturgeonCount = fishMeshes.sturgeonVerts.size / 11 }
        if (fishMeshes.rayVerts.isNotEmpty()) { fishRayVbo = uploadFloatBuffer(fishMeshes.rayVerts); fishRayCount = fishMeshes.rayVerts.size / 11 }
        if (fishMeshes.whaleVerts.isNotEmpty()) { fishWhaleVbo = uploadFloatBuffer(fishMeshes.whaleVerts); fishWhaleCount = fishMeshes.whaleVerts.size / 11 }
        if (fishMeshes.sharkVerts.isNotEmpty()) { fishSharkVbo = uploadFloatBuffer(fishMeshes.sharkVerts); fishSharkCount = fishMeshes.sharkVerts.size / 11 }

        val wildlifeMeshes = WorldWildlifeBuilder.buildWildlifeUnitMeshes()
        if (wildlifeMeshes.bearVerts.isNotEmpty()) { wildlifeBearVbo = uploadFloatBuffer(wildlifeMeshes.bearVerts); wildlifeBearCount = wildlifeMeshes.bearVerts.size / 11 }
        if (wildlifeMeshes.rabbitVerts.isNotEmpty()) { wildlifeRabbitVbo = uploadFloatBuffer(wildlifeMeshes.rabbitVerts); wildlifeRabbitCount = wildlifeMeshes.rabbitVerts.size / 11 }

        archeryActors = WorldMilitaryUnitsBuilder.buildArcheryActors()
        spearmanActors = WorldMilitaryUnitsBuilder.buildSpearmanActors()
        cavalryActors = WorldMilitaryUnitsBuilder.buildCavalryActors()
        stableHorseActors = WorldMilitaryUnitsBuilder.buildStableHorseActors()
        trebuchetActors = WorldMilitaryUnitsBuilder.buildTrebuchetActors()
        siegeEngineerActors = WorldMilitaryUnitsBuilder.buildSiegeEngineerActors()
        marketCitizenActors = WorldMarketplaceBuilder.buildMarketCitizenActors()
        marketCitizenSim.init(marketCitizenActors)
        smelterWorkerActors = WorldSmelterBuilder.buildSmelterWorkerActors()
        orchardPickerActors = WorldOrchardBuilder.buildOrchardPickerActors()
        sawmillWorkerActors = WorldSawmillBuilder.buildSawmillWorkerActors()
        clinicStaffActors = WorldClinicBuilder.buildClinicStaffActors()
        warehouseWorkerActors = WorldWarehouseBuilder.buildWarehouseWorkerActors()
        harborWorkerActors = WorldHarborBuilder.buildHarborWorkerActors()
        shipyardWorkerActors = WorldShipyardBuilder.buildShipyardWorkerActors()
        potteryWorkerActors = WorldPotteryWorkshopBuilder.buildPotteryWorkerActors()
        mushroomWorkerActors = WorldMushroomFarmBuilder.buildMushroomWorkerActors()
        silkwormWorkerActors = WorldSilkwormFarmBuilder.buildSilkwormWorkerActors()
        weavingWorkerActors = WorldWeavingMillBuilder.buildWeavingWorkerActors()
        garmentWorkerActors = WorldGarmentWorkshopBuilder.buildGarmentWorkerActors()
        saltWorkerActors = WorldCoastalEstatesBuilder.buildSaltWorkerActors()
        caneWorkerActors = WorldCoastalEstatesBuilder.buildSugarcaneWorkerActors()
        vineyardWorkerActors = WorldVineyardBuilder.buildVineyardWorkerActors()
        wineryWorkerActors = WorldWineryBuilder.buildWineryWorkerActors()
        armorWorkerActors = WorldArmorWorkshopBuilder.buildArmorWorkerActors()
        arrowWorkerActors = WorldArrowWorkshopBuilder.buildArrowWorkerActors()
        pikeWorkerActors = WorldPikeWorkshopBuilder.buildPikeWorkerActors()
        cannonWorkerActors = WorldCannonWorkshopBuilder.buildCannonWorkerActors()
        universityScholarActors = WorldUniversityBuilder.buildUniversityScholarActors()
        researchScientistActors = WorldResearchInstituteBuilder.buildResearchScientistActors()
        sanctuaryClergyActors = WorldSanctuaryBuilder.buildSanctuaryClergyActors()
        brickFactoryWorkerActors = WorldBrickFactoryBuilder.buildBrickFactoryWorkerActors()
        engineerCampWorkerActors = WorldEngineerCampBuilder.buildEngineerWorkerActors()
        scoutCampWorkerActors = WorldScoutCampBuilder.buildScoutWorkerActors()
        tavernActors = WorldTavernBuilder.buildTavernActors()
        archaeologyActors = WorldArchaeologyAcademyBuilder.buildArchaeologyActors()
        tradingPostWorkerActors = WorldTradingPostBuilder.buildTradingPostWorkerActors()
        pollinatorSwarms = WorldFlowerMeadowsBuilder.buildPollinatorSwarms()
        pollinatorSwarmBaseY = FloatArray(pollinatorSwarms.size) { i ->
            val sw = pollinatorSwarms[i]
            WorldGeography.renderedTerrainY(sw.cx, sw.cz)
        }
        fishSchools = WorldAquaticLifeBuilder.buildFishSchools().map { sc ->
            if (sc.fish.size > 1) sc.copy(fish = sc.fish.sortedBy { it.species.shape.ordinal }) else sc
        }
        oceanMegafaunaSchools = WorldAquaticLifeBuilder.buildOceanMegafaunaSchools().map { sc ->
            if (sc.fish.size > 1) sc.copy(fish = sc.fish.sortedBy { it.species.shape.ordinal }) else sc
        }
        oceanPodDeepEnough = BooleanArray(oceanMegafaunaSchools.size) { i ->
            val pod = oceanMegafaunaSchools[i]
            val safeDepth = pod.waterY - 14f
            val r = pod.radius
            WorldGeography.renderedTerrainY(pod.cx, pod.cz) < safeDepth &&
                WorldGeography.renderedTerrainY(pod.cx + r, pod.cz) < safeDepth &&
                WorldGeography.renderedTerrainY(pod.cx - r, pod.cz) < safeDepth &&
                WorldGeography.renderedTerrainY(pod.cx, pod.cz + r) < safeDepth &&
                WorldGeography.renderedTerrainY(pod.cx, pod.cz - r) < safeDepth
        }
        wildlifeGroups = WorldWildlifeBuilder.buildWildlifeGroups()
        wildlifeGroupBaseY = FloatArray(wildlifeGroups.size) { i ->
            val g = wildlifeGroups[i]
            WorldGeography.renderedTerrainY(g.cx, g.cz)
        }
        if (wildlifeVisGroupIdx.size < wildlifeGroups.size) {
            wildlifeVisGroupIdx = IntArray(wildlifeGroups.size)
        }
        val gateDoorMeshes = cachedGateDoorMeshes ?: CitadelGateSystem.buildGateDoorMeshes().also {
            cachedGateDoorMeshes = it
        }
        if (gateDoorMeshes.woodVerts.isNotEmpty()) {
            gateDoorWoodVbo = uploadFloatBuffer(gateDoorMeshes.woodVerts)
            gateDoorWoodCount = gateDoorMeshes.woodVerts.size / 11
        }
        if (gateDoorMeshes.metalVerts.isNotEmpty()) {
            gateDoorMetalVbo = uploadFloatBuffer(gateDoorMeshes.metalVerts)
            gateDoorMetalCount = gateDoorMeshes.metalVerts.size / 11
        }
        citadelGateSystem.init()
        citadelGateMapMode = WorldGeography.currentMapMode
        militaryUnitsUploaded = true
    }

    private fun renderSpecializedMilitaryUnits(dt: Float, elapsed: Float, nearAurelia: Boolean) {
        if (distance > 740f) return
        val canvasMat = materials[MatId.CANVAS_COLOR] ?: return
        var dirtyUniforms = false
        if (distance <= 580f) {
            if (nearAurelia) {
                renderArcheryBarracksUnits(elapsed, canvasMat)
                renderSpearmanBarracksUnits(elapsed, canvasMat)
                renderCavalryBarracksUnits(elapsed, canvasMat)
                renderHorseStableHorses(elapsed, canvasMat)
                renderSiegeWorkshopUnits(elapsed, canvasMat)
                renderMarketplaceCrowd(dt, canvasMat)
                renderSmelterFoundryCrew(elapsed, canvasMat)
                renderOrchardPickers(elapsed, canvasMat)
                renderSawmillCrewAndWheel(elapsed, canvasMat)
                renderClinicStaff(elapsed, canvasMat)
                renderWarehouseCrew(elapsed, canvasMat)
                renderTradingPostCrew(elapsed, canvasMat)
                renderHarborCrew(elapsed, canvasMat)
                renderShipyardCrew(elapsed, canvasMat)
                renderPotteryCrew(elapsed, canvasMat)
                renderMushroomFarmCrew(elapsed, canvasMat)
                renderTextileChainCrews(elapsed, canvasMat)
                dirtyUniforms = true
            }
            if (renderBeesAndButterflies(elapsed, canvasMat)) {
                dirtyUniforms = true
            }
        }
        if (renderUnderwaterFish(elapsed, canvasMat)) {
            dirtyUniforms = true
        }

        if (dirtyUniforms) {
            setIsGround(0f)
            GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
            GLES20.glUniform3f(uActorPos, 0f, 0f, 0f)
            GLES20.glUniform2f(uActorRot, 1f, 0f)
            GLES20.glUniform4f(uActorAnim, 0f, 0f, 0f, 0f)
            GLES20.glUniform4f(uActorLook, 0f, 0f, 0f, 0f)
        }
    }

    /**
     * Renders all 5 Royal Citadel Fortress Gatehouses' dynamic elements at 60 FPS:
     *  - Pass A: Swinging dark-brown ("흑갈색") arched oak double doors + wrought-iron strap hinges & ring handles
     *  - Pass B: 2 Royal Spear-Wielding Gate Guards standing outside BOTH left & right sides of every gate
     *  - Pass C: Live horse-drawn stagecoaches & covered merchant wagons crossing dead-center through the gates
     *  - Pass D: Walking travelers passing through the gates on foot, triggering smooth door open/close motion
     */
    private fun renderCitadelGatesAndGuards(dt: Float, elapsed: Float) {
        if (citadelGateMapMode != WorldGeography.currentMapMode || !citadelGateHeightsSynced || citadelGateSystem.gates.isEmpty()) {
            citadelGateSystem.init()
            citadelGateMapMode = WorldGeography.currentMapMode
            citadelGateHeightsSynced = true
        }
        citadelGateSystem.step(dt, carriageSim, creatureSim)
        val gates = citadelGateSystem.gates
        val wallArchers = citadelGateSystem.wallArchers
        if (gates.isEmpty() && wallArchers.isEmpty()) return

        val canvasMat = materials[MatId.CANVAS_COLOR] ?: return
        val timberDark = materials[MatId.TIMBER_DARK] ?: canvasMat
        val timberBarn = materials[MatId.TIMBER_BARN] ?: timberDark

        // Precompute gate frustum visibility bitmask once instead of 20+ redundant frustum tests
        var gateVisMask = 0
        for (gi in gates.indices) {
            val gate = gates[gi]
            if (worldExpansion.isSphereVisible(gate.cx, gate.cy + 4.5f, gate.cz, 26f)) {
                gateVisMask = gateVisMask or (1 shl gi)
            }
        }

        // Pass A: Swinging Dark-Brown Double Gate Doors (visible out to 1600u so citadel walls never show empty gaps)
        if (gateVisMask != 0 && distance <= 1600f && gateDoorWoodVbo != 0 && gateDoorWoodCount > 0) {
            bindMaterial(timberDark)
            setIsGround(0f)
            GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
            GLES20.glUniform4f(uActorAnim, 0f, 0f, 0f, 0f)
            GLES20.glUniform4f(uActorLook, 0f, 0f, 0f, 0f)
            bindMainVboPointers(gateDoorWoodVbo)
            for (gi in gates.indices) {
                if ((gateVisMask and (1 shl gi)) == 0) continue
                val gate = gates[gi]
                gate.leftLeafRot(gateRotScratch)
                GLES20.glUniform3f(uActorPos, gate.leftHingeX, gate.leftHingeY, gate.leftHingeZ)
                GLES20.glUniform2f(uActorRot, gateRotScratch[0], gateRotScratch[1])
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, gateDoorWoodCount)

                gate.rightLeafRot(gateRotScratch)
                GLES20.glUniform3f(uActorPos, gate.rightHingeX, gate.rightHingeY, gate.rightHingeZ)
                GLES20.glUniform2f(uActorRot, gateRotScratch[0], gateRotScratch[1])
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, gateDoorWoodCount)
            }

            if (gateDoorMetalVbo != 0 && gateDoorMetalCount > 0) {
                bindMaterial(canvasMat)
                setIsGround(-9f)
                GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
                bindMainVboPointers(gateDoorMetalVbo)
                for (gi in gates.indices) {
                    if ((gateVisMask and (1 shl gi)) == 0) continue
                    val gate = gates[gi]
                    gate.leftLeafRot(gateRotScratch)
                    GLES20.glUniform3f(uActorPos, gate.leftHingeX, gate.leftHingeY, gate.leftHingeZ)
                    GLES20.glUniform2f(uActorRot, gateRotScratch[0], gateRotScratch[1])
                    GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, gateDoorMetalCount)

                    gate.rightLeafRot(gateRotScratch)
                    GLES20.glUniform3f(uActorPos, gate.rightHingeX, gate.rightHingeY, gate.rightHingeZ)
                    GLES20.glUniform2f(uActorRot, gateRotScratch[0], gateRotScratch[1])
                    GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, gateDoorMetalCount)
                }
                setIsGround(0f)
            }
        }

        if (distance <= 580f) {
            val guardScale = 1.18f
            val travScale = 1.12f

            // Pass B: 2 Royal Spear-Wielding Gate Guards standing outside BOTH left & right sides of every gate
            if (gateVisMask != 0 && spearBodyVbo != 0 && spearBodyCount > 0) {
                // Precompute per-guard kinematics & trig once for all 3 material passes (3x less trig!)
                var totalGuards = 0
                for (gi in gates.indices) {
                    if ((gateVisMask and (1 shl gi)) != 0) totalGuards += gates[gi].guards.size
                }
                if (totalGuards > 0) {
                    ensureActorScratch(totalGuards)
                    val gBreath = actF0; val gPitch = actF1; val gLookYaw = actF2
                    val gCos = actF3; val gSin = actF4; val gSalute = actF5
                    val gX = actF6; val gY = actF7; val gZ = actF8; val gStyle = actF9
                    var k = 0
                    for (gi in gates.indices) {
                        if ((gateVisMask and (1 shl gi)) == 0) continue
                        val gate = gates[gi]
                        for (g in gate.guards) {
                            val breath = sin(elapsed * 2.15f + g.phase * 1.4f)
                            gBreath[k] = breath
                            gPitch[k] = -0.68f + g.saluteBlend * 0.28f + breath * 0.02f
                            gLookYaw[k] = sin(elapsed * 0.65f + g.phase * 2.0f) * (0.22f * (1f - g.saluteBlend * 0.7f))
                            gCos[k] = cos(g.yaw) * guardScale
                            gSin[k] = sin(g.yaw) * guardScale
                            gSalute[k] = g.saluteBlend * 0.08f
                            gX[k] = g.x; gY[k] = g.y; gZ[k] = g.z
                            gStyle[k] = (g.style % 3).toFloat()
                            k++
                        }
                    }

                    if (villagerShadowVbo != 0 && distance < 320f) {
                        GLES20.glEnable(GLES20.GL_BLEND)
                        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
                        GLES20.glDepthMask(false)
                        setIsGround(-6f)
                        GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
                        GLES20.glUniform4f(uActorAnim, 0f, 0f, 0f, 0f)
                        GLES20.glUniform4f(uActorLook, 0f, 0f, 0f, 0f)
                        bindMainVboPointers(villagerShadowVbo)
                        for (i in 0 until totalGuards) {
                            GLES20.glUniform3f(uActorPos, gX[i] + 0.08f, gY[i] + 0.02f, gZ[i] + 0.06f)
                            GLES20.glUniform2f(uActorRot, 1.38f * guardScale, 0f)
                            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)
                        }
                        GLES20.glDepthMask(true)
                        GLES20.glDisable(GLES20.GL_BLEND)
                    }

                    bindMaterial(canvasMat)
                    setIsGround(0f)
                    GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
                    bindMainVboPointers(spearBodyVbo)
                    for (i in 0 until totalGuards) {
                        GLES20.glUniform3f(uActorPos, gX[i], gY[i], gZ[i])
                        GLES20.glUniform2f(uActorRot, gCos[i], gSin[i])
                        GLES20.glUniform4f(uActorAnim, gSalute[i], gPitch[i], 0f, 20.0f)
                        GLES20.glUniform4f(uActorLook, gBreath[i], gLookYaw[i], 0f, 0f)
                        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, spearBodyCount)
                    }

                    if (spearCoatVbo != 0 && spearCoatCount > 0) {
                        bindMainVboPointers(spearCoatVbo)
                        for (i in 0 until totalGuards) {
                            when (gStyle[i].toInt()) {
                                0 -> GLES20.glUniform3f(uActorTint, 0.14f, 0.34f, 0.76f) // Royal Cobalt Gate Guard
                                1 -> GLES20.glUniform3f(uActorTint, 0.74f, 0.16f, 0.20f) // Royal Crimson Citadel Guard
                                else -> GLES20.glUniform3f(uActorTint, 0.16f, 0.38f, 0.72f) // Imperial Sapphire Guard
                            }
                            GLES20.glUniform3f(uActorPos, gX[i], gY[i], gZ[i])
                            GLES20.glUniform2f(uActorRot, gCos[i], gSin[i])
                            GLES20.glUniform4f(uActorAnim, gSalute[i], gPitch[i], 0f, 20.0f)
                            GLES20.glUniform4f(uActorLook, gBreath[i], gLookYaw[i], 0f, 0f)
                            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, spearCoatCount)
                        }
                    }

                    if (spearMetalVbo != 0 && spearMetalCount > 0) {
                        setIsGround(-9f)
                        GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
                        bindMainVboPointers(spearMetalVbo)
                        for (i in 0 until totalGuards) {
                            GLES20.glUniform3f(uActorPos, gX[i], gY[i], gZ[i])
                            GLES20.glUniform2f(uActorRot, gCos[i], gSin[i])
                            GLES20.glUniform4f(uActorAnim, gSalute[i], gPitch[i], 0f, 20.0f)
                            GLES20.glUniform4f(uActorLook, gBreath[i], gLookYaw[i], 0f, 0f)
                            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, spearMetalCount)
                        }
                        setIsGround(0f)
                    }
                }
            }

            // Pass C: Live horse-drawn stagecoaches, covered merchant wagons & cargo freight wagons driving right through the citadel gates!
            if (carriageWheelsVbo != 0 && coachWoodVbo != 0 && wagonWoodVbo != 0 && cargoWoodVbo != 0 && horseCoatVbo != 0) {
                var carriageVisMask = 0
                var horseVisMask = 0
                var hasVisCoach = false
                var hasVisWagon = false
                var hasVisCargo = false
                for (gi in gates.indices) {
                    val c = gates[gi].carriage
                    val bit = 1 shl gi
                    if (worldExpansion.isSphereVisible(c.carriageX, c.carriageY + 2f, c.carriageZ, 12f)) {
                        carriageVisMask = carriageVisMask or bit
                        when (c.type) {
                            CarriageType.STAGECOACH -> hasVisCoach = true
                            CarriageType.COVERED_WAGON -> hasVisWagon = true
                            CarriageType.CARGO_WAGON -> hasVisCargo = true
                        }
                    }
                    if (worldExpansion.isSphereVisible(c.horseX, c.horseY + 1.5f, c.horseZ, 10f)) {
                        horseVisMask = horseVisMask or bit
                    }
                }

                if ((carriageVisMask or horseVisMask) != 0) {
                    if (carriageShadowVbo != 0 && horseShadowVbo != 0 && distance < 340f) {
                        GLES20.glEnable(GLES20.GL_BLEND)
                        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
                        GLES20.glDepthMask(false)
                        setIsGround(-6f)
                        GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
                        GLES20.glUniform4f(uActorAnim, 0f, 0f, 0f, 0f)
                        GLES20.glUniform4f(uActorLook, 0f, 0f, 0f, 0f)
                        if (carriageVisMask != 0) {
                            bindMainVboPointers(carriageShadowVbo)
                            for (gi in gates.indices) {
                                if ((carriageVisMask and (1 shl gi)) == 0) continue
                                val c = gates[gi].carriage
                                GLES20.glUniform3f(uActorPos, c.carriageX + 0.14f, c.carriageY + 0.02f, c.carriageZ + 0.11f)
                                GLES20.glUniform2f(uActorRot, c.cosYaw, c.sinYaw)
                                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)
                            }
                        }
                        if (horseVisMask != 0) {
                            bindMainVboPointers(horseShadowVbo)
                            for (gi in gates.indices) {
                                if ((horseVisMask and (1 shl gi)) == 0) continue
                                val c = gates[gi].carriage
                                GLES20.glUniform3f(uActorPos, c.horseX + 0.10f, c.horseY + 0.02f, c.horseZ + 0.08f)
                                GLES20.glUniform2f(uActorRot, c.cosYaw, c.sinYaw)
                                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)
                            }
                        }
                        GLES20.glDepthMask(true)
                        GLES20.glDisable(GLES20.GL_BLEND)
                    }

                    if (carriageVisMask != 0) {
                        setIsGround(0f)
                        bindMaterial(timberDark)
                        GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
                        GLES20.glUniform4f(uActorLook, 0f, 0f, 0f, 0f)
                        bindMainVboPointers(carriageWheelsVbo)
                        for (gi in gates.indices) {
                            if ((carriageVisMask and (1 shl gi)) == 0) continue
                            val c = gates[gi].carriage
                            GLES20.glUniform3f(uActorPos, c.carriageX, c.carriageY, c.carriageZ)
                            GLES20.glUniform2f(uActorRot, c.cosYaw, c.sinYaw)
                            GLES20.glUniform4f(uActorAnim, c.wheelAngle, c.wheelAngle, 0f, 4.0f)
                            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, carriageWheelsVertCount)
                        }

                        if (hasVisCoach) {
                            bindMainVboPointers(coachWoodVbo)
                            for (gi in gates.indices) {
                                if ((carriageVisMask and (1 shl gi)) == 0) continue
                                val c = gates[gi].carriage
                                if (c.type != CarriageType.STAGECOACH) continue
                                val moving = if (c.pauseTimer > 0f) 0f else 1f
                                val heave = sin(c.gaitPhase * 2f) * 0.024f * moving
                                val roll = sin(c.gaitPhase) * 0.018f * moving
                                GLES20.glUniform3f(uActorPos, c.carriageX, c.carriageY, c.carriageZ)
                                GLES20.glUniform2f(uActorRot, c.cosYaw, c.sinYaw)
                                GLES20.glUniform4f(uActorAnim, heave, 0f, roll, 5.0f)
                                GLES20.glUniform4f(uActorLook, sin(c.breathPhase) * 0.08f, 0f, 0f, 0f)
                                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, coachWoodVertCount)
                            }
                        }

                        if (hasVisWagon || hasVisCargo) {
                            bindMaterial(timberBarn)
                            if (hasVisWagon) {
                                bindMainVboPointers(wagonWoodVbo)
                                for (gi in gates.indices) {
                                    if ((carriageVisMask and (1 shl gi)) == 0) continue
                                    val c = gates[gi].carriage
                                    if (c.type != CarriageType.COVERED_WAGON) continue
                                    val moving = if (c.pauseTimer > 0f) 0f else 1f
                                    val heave = sin(c.gaitPhase * 2f) * 0.020f * moving
                                    val roll = sin(c.gaitPhase) * 0.015f * moving
                                    GLES20.glUniform3f(uActorPos, c.carriageX, c.carriageY, c.carriageZ)
                                    GLES20.glUniform2f(uActorRot, c.cosYaw, c.sinYaw)
                                    GLES20.glUniform4f(uActorAnim, heave, 0f, roll, 5.0f)
                                    GLES20.glUniform4f(uActorLook, sin(c.breathPhase) * 0.08f, 0f, 0f, 0f)
                                    GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, wagonWoodVertCount)
                                }
                            }
                            if (hasVisCargo) {
                                bindMainVboPointers(cargoWoodVbo)
                                for (gi in gates.indices) {
                                    if ((carriageVisMask and (1 shl gi)) == 0) continue
                                    val c = gates[gi].carriage
                                    if (c.type != CarriageType.CARGO_WAGON) continue
                                    val moving = if (c.pauseTimer > 0f) 0f else 1f
                                    val heave = sin(c.gaitPhase * 2f) * 0.018f * moving
                                    val roll = sin(c.gaitPhase) * 0.014f * moving
                                    GLES20.glUniform3f(uActorPos, c.carriageX, c.carriageY, c.carriageZ)
                                    GLES20.glUniform2f(uActorRot, c.cosYaw, c.sinYaw)
                                    GLES20.glUniform4f(uActorAnim, heave, 0f, roll, 5.0f)
                                    GLES20.glUniform4f(uActorLook, sin(c.breathPhase) * 0.08f, 0f, 0f, 0f)
                                    GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, cargoWoodVertCount)
                                }
                            }
                        }

                        bindMaterial(canvasMat)
                        GLES20.glUniform4f(uActorLook, 0f, 0f, 0f, 0f)
                        if (hasVisCoach) {
                            bindMainVboPointers(coachLiveryVbo)
                            for (gi in gates.indices) {
                                if ((carriageVisMask and (1 shl gi)) == 0) continue
                                val c = gates[gi].carriage
                                if (c.type != CarriageType.STAGECOACH) continue
                                val moving = if (c.pauseTimer > 0f) 0f else 1f
                                GLES20.glUniform3f(uActorTint, c.livR, c.livG, c.livB)
                                GLES20.glUniform3f(uActorPos, c.carriageX, c.carriageY, c.carriageZ)
                                GLES20.glUniform2f(uActorRot, c.cosYaw, c.sinYaw)
                                GLES20.glUniform4f(uActorAnim, sin(c.gaitPhase * 2f) * 0.024f * moving, 0f, sin(c.gaitPhase) * 0.018f * moving, 5.0f)
                                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, coachLiveryVertCount)
                            }
                        }
                        if (hasVisWagon) {
                            bindMainVboPointers(wagonCanvasVbo)
                            for (gi in gates.indices) {
                                if ((carriageVisMask and (1 shl gi)) == 0) continue
                                val c = gates[gi].carriage
                                if (c.type != CarriageType.COVERED_WAGON) continue
                                val moving = if (c.pauseTimer > 0f) 0f else 1f
                                GLES20.glUniform3f(uActorTint, c.livR, c.livG, c.livB)
                                GLES20.glUniform3f(uActorPos, c.carriageX, c.carriageY, c.carriageZ)
                                GLES20.glUniform2f(uActorRot, c.cosYaw, c.sinYaw)
                                GLES20.glUniform4f(uActorAnim, sin(c.gaitPhase * 2f) * 0.020f * moving, 0f, sin(c.gaitPhase) * 0.015f * moving, 5.0f)
                                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, wagonCanvasVertCount)
                            }
                        }
                        if (hasVisCargo) {
                            bindMainVboPointers(cargoLoadVbo)
                            for (gi in gates.indices) {
                                if ((carriageVisMask and (1 shl gi)) == 0) continue
                                val c = gates[gi].carriage
                                if (c.type != CarriageType.CARGO_WAGON) continue
                                val moving = if (c.pauseTimer > 0f) 0f else 1f
                                GLES20.glUniform3f(uActorTint, c.livR, c.livG, c.livB)
                                GLES20.glUniform3f(uActorPos, c.carriageX, c.carriageY, c.carriageZ)
                                GLES20.glUniform2f(uActorRot, c.cosYaw, c.sinYaw)
                                GLES20.glUniform4f(uActorAnim, sin(c.gaitPhase * 2f) * 0.018f * moving, 0f, sin(c.gaitPhase) * 0.014f * moving, 5.0f)
                                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, cargoLoadVertCount)
                            }
                        }

                        GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
                        if (hasVisCoach) {
                            bindMainVboPointers(coachTrimVbo)
                            for (gi in gates.indices) {
                                if ((carriageVisMask and (1 shl gi)) == 0) continue
                                val c = gates[gi].carriage
                                if (c.type != CarriageType.STAGECOACH) continue
                                val moving = if (c.pauseTimer > 0f) 0f else 1f
                                GLES20.glUniform3f(uActorPos, c.carriageX, c.carriageY, c.carriageZ)
                                GLES20.glUniform2f(uActorRot, c.cosYaw, c.sinYaw)
                                GLES20.glUniform4f(uActorAnim, sin(c.gaitPhase * 2f) * 0.024f * moving, 0f, sin(c.gaitPhase) * 0.018f * moving, 5.0f)
                                GLES20.glUniform4f(uActorLook, sin(c.breathPhase) * 0.08f, 0f, 0f, 0f)
                                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, coachTrimVertCount)
                            }
                        }
                        if (hasVisWagon) {
                            bindMainVboPointers(wagonTrimVbo)
                            for (gi in gates.indices) {
                                if ((carriageVisMask and (1 shl gi)) == 0) continue
                                val c = gates[gi].carriage
                                if (c.type != CarriageType.COVERED_WAGON) continue
                                val moving = if (c.pauseTimer > 0f) 0f else 1f
                                GLES20.glUniform3f(uActorPos, c.carriageX, c.carriageY, c.carriageZ)
                                GLES20.glUniform2f(uActorRot, c.cosYaw, c.sinYaw)
                                GLES20.glUniform4f(uActorAnim, sin(c.gaitPhase * 2f) * 0.020f * moving, 0f, sin(c.gaitPhase) * 0.015f * moving, 5.0f)
                                GLES20.glUniform4f(uActorLook, sin(c.breathPhase) * 0.08f, 0f, 0f, 0f)
                                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, wagonTrimVertCount)
                            }
                        }
                        if (hasVisCargo) {
                            bindMainVboPointers(cargoTrimVbo)
                            for (gi in gates.indices) {
                                if ((carriageVisMask and (1 shl gi)) == 0) continue
                                val c = gates[gi].carriage
                                if (c.type != CarriageType.CARGO_WAGON) continue
                                val moving = if (c.pauseTimer > 0f) 0f else 1f
                                GLES20.glUniform3f(uActorPos, c.carriageX, c.carriageY, c.carriageZ)
                                GLES20.glUniform2f(uActorRot, c.cosYaw, c.sinYaw)
                                GLES20.glUniform4f(uActorAnim, sin(c.gaitPhase * 2f) * 0.018f * moving, 0f, sin(c.gaitPhase) * 0.014f * moving, 5.0f)
                                GLES20.glUniform4f(uActorLook, sin(c.breathPhase) * 0.08f, 0f, 0f, 0f)
                                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, cargoTrimVertCount)
                            }
                        }
                    }

                    // Articulated glossy draft horses pulling each gate carriage (mode 6.0)
                    if (horseVisMask != 0) {
                        bindMaterial(canvasMat)
                        setIsGround(-9f)
                        bindMainVboPointers(horseCoatVbo)
                        for (gi in gates.indices) {
                            if ((horseVisMask and (1 shl gi)) == 0) continue
                            val c = gates[gi].carriage
                            val trot = if (c.pauseTimer > 0f) 0f else 0.92f
                            val wait = if (c.pauseTimer > 0f) 1f else 0f
                            GLES20.glUniform3f(uActorTint, c.horR, c.horG, c.horB)
                            GLES20.glUniform3f(uActorPos, c.horseX, c.horseY, c.horseZ)
                            GLES20.glUniform2f(uActorRot, c.cosYaw, c.sinYaw)
                            GLES20.glUniform4f(uActorAnim, c.gaitPhase, trot, c.breathPhase, 6.0f)
                            GLES20.glUniform4f(uActorLook, sin(c.breathPhase * 0.6f) * 0.08f, c.tailPhase, sin(c.gaitPhase) * 0.14f * trot, wait)
                            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, horseCoatVertCount)
                        }
                        setIsGround(0f)

                        bindMaterial(timberDark)
                        GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
                        bindMainVboPointers(horseTackVbo)
                        for (gi in gates.indices) {
                            if ((horseVisMask and (1 shl gi)) == 0) continue
                            val c = gates[gi].carriage
                            val trot = if (c.pauseTimer > 0f) 0f else 0.92f
                            val wait = if (c.pauseTimer > 0f) 1f else 0f
                            GLES20.glUniform3f(uActorPos, c.horseX, c.horseY, c.horseZ)
                            GLES20.glUniform2f(uActorRot, c.cosYaw, c.sinYaw)
                            GLES20.glUniform4f(uActorAnim, c.gaitPhase, trot, c.breathPhase, 6.0f)
                            GLES20.glUniform4f(uActorLook, sin(c.breathPhase * 0.6f) * 0.08f, c.tailPhase, sin(c.gaitPhase) * 0.14f * trot, wait)
                            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, horseTackVertCount)
                        }
                    }
                }
            }

            // Pass D: Walking travelers crossing the citadel gates on foot (mode 26.0)
            if (marketCitBodyVbo != 0 && marketCitBodyCount > 0) {
                var totalTrav = 0
                for (gate in gates) totalTrav += gate.travelers.size
                if (totalTrav > 0) {
                    ensureActorScratch(totalTrav)
                    val tX = actF0; val tY = actF1; val tZ = actF2
                    val tCos = actF3; val tSin = actF4
                    val tGait = actF5; val tWalk = actF6
                    val tBreath = actF7; val tLook = actF8
                    val tR = actF9; val tG = actF10; val tB = actF11
                    val maxTravDistSq = 520f * 520f
                    var visTrav = 0
                    for (gate in gates) {
                        for (tr in gate.travelers) {
                            val tdx = tr.x - frameCamX
                            val tdz = tr.z - frameCamZ
                            if (tdx * tdx + tdz * tdz > maxTravDistSq) continue
                            if (!worldExpansion.isSphereVisible(tr.x, tr.y + 1.2f, tr.z, 6f)) continue
                            tX[visTrav] = tr.x; tY[visTrav] = tr.y; tZ[visTrav] = tr.z
                            tCos[visTrav] = tr.cosYaw * travScale; tSin[visTrav] = tr.sinYaw * travScale
                            tGait[visTrav] = tr.gaitPhase
                            tWalk[visTrav] = if (tr.pauseTimer > 0f) 0f else 1f
                            tBreath[visTrav] = sin(tr.breathPhase)
                            tLook[visTrav] = sin(tr.breathPhase * 0.5f) * 0.14f
                            tR[visTrav] = tr.coatR; tG[visTrav] = tr.coatG; tB[visTrav] = tr.coatB
                            visTrav++
                        }
                    }

                    if (visTrav > 0) {
                        if (villagerShadowVbo != 0 && distance < 320f) {
                            GLES20.glEnable(GLES20.GL_BLEND)
                            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
                            GLES20.glDepthMask(false)
                            setIsGround(-6f)
                            GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
                            GLES20.glUniform4f(uActorAnim, 0f, 0f, 0f, 0f)
                            GLES20.glUniform4f(uActorLook, 0f, 0f, 0f, 0f)
                            bindMainVboPointers(villagerShadowVbo)
                            for (i in 0 until visTrav) {
                                GLES20.glUniform3f(uActorPos, tX[i] + 0.07f, tY[i] + 0.02f, tZ[i] + 0.05f)
                                GLES20.glUniform2f(uActorRot, 1.24f * travScale, 0f)
                                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)
                            }
                            GLES20.glDepthMask(true)
                            GLES20.glDisable(GLES20.GL_BLEND)
                        }

                        bindMaterial(canvasMat)
                        setIsGround(0f)
                        GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
                        bindMainVboPointers(marketCitBodyVbo)
                        for (i in 0 until visTrav) {
                            GLES20.glUniform3f(uActorPos, tX[i], tY[i], tZ[i])
                            GLES20.glUniform2f(uActorRot, tCos[i], tSin[i])
                            GLES20.glUniform4f(uActorAnim, tGait[i], tWalk[i], 0f, 26.0f)
                            GLES20.glUniform4f(uActorLook, tBreath[i], tLook[i], 0f, 0f)
                            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, marketCitBodyCount)
                        }

                        if (marketCitCoatVbo != 0 && marketCitCoatCount > 0) {
                            bindMainVboPointers(marketCitCoatVbo)
                            for (i in 0 until visTrav) {
                                GLES20.glUniform3f(uActorTint, tR[i], tG[i], tB[i])
                                GLES20.glUniform3f(uActorPos, tX[i], tY[i], tZ[i])
                                GLES20.glUniform2f(uActorRot, tCos[i], tSin[i])
                                GLES20.glUniform4f(uActorAnim, tGait[i], tWalk[i], 0f, 26.0f)
                                GLES20.glUniform4f(uActorLook, tBreath[i], tLook[i], 0f, 0f)
                                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, marketCitCoatCount)
                            }
                        }

                        if (marketCitMetalVbo != 0 && marketCitMetalCount > 0) {
                            setIsGround(-9f)
                            GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
                            bindMainVboPointers(marketCitMetalVbo)
                            for (i in 0 until visTrav) {
                                GLES20.glUniform3f(uActorPos, tX[i], tY[i], tZ[i])
                                GLES20.glUniform2f(uActorRot, tCos[i], tSin[i])
                                GLES20.glUniform4f(uActorAnim, tGait[i], tWalk[i], 0f, 26.0f)
                                GLES20.glUniform4f(uActorLook, tBreath[i], tLook[i], 0f, 0f)
                                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, marketCitMetalCount)
                            }
                        }
                    }
                }
            }

            // Pass E: Royal Citadel Wall Rampart Archers stationed at uniform intervals atop the battlements
            if (wallArchers.isNotEmpty() && archerBodyVbo != 0 && archerBodyCount > 0) {
                val nArch = wallArchers.size
                ensureActorScratch(nArch)
                val visArr = actB0
                val drawArr = actF0
                val pitchArr = actF1
                val breathArr = actF2
                val lookYawArr = actF3
                val cosArr = actF4
                val sinArr = actF5

                val wallArcherScale = 1.18f
                val cycleLen = 11.5f
                val maxArchDistSq = 520f * 520f
                var visCount = 0
                for (i in 0 until nArch) {
                    val a = wallArchers[i]
                    val adx = a.x - frameCamX
                    val adz = a.z - frameCamZ
                    val vis = (adx * adx + adz * adz <= maxArchDistSq) &&
                        worldExpansion.isSphereVisible(a.x, a.y + 1.15f, a.z, 2.8f)
                    visArr[i] = vis
                    if (!vis) continue
                    visCount++

                    cosArr[i] = cos(a.yaw) * wallArcherScale
                    sinArr[i] = sin(a.yaw) * wallArcherScale
                    val breath = sin(elapsed * 2.0f + a.phase * 1.45f)
                    breathArr[i] = breath
                    val baseScan = sin(elapsed * 0.52f + a.phase * 1.65f) * 0.38f

                    // Alert sentry watch with staggered, unhurried horizon bow-sighting checks
                    val u = (((elapsed + a.phase * 2.1f) % cycleLen) + cycleLen) % cycleLen / cycleLen
                    when {
                        u < 0.72f -> {
                            drawArr[i] = 0.05f
                            pitchArr[i] = 0.22f + breath * 0.024f
                            lookYawArr[i] = baseScan
                        }
                        u < 0.81f -> {
                            val t = ((u - 0.72f) / 0.09f).coerceIn(0f, 1f)
                            val k = t * t * (3f - 2f * t)
                            drawArr[i] = 0.05f + 0.50f * k
                            pitchArr[i] = 0.22f * (1f - k) - 0.04f * k
                            lookYawArr[i] = baseScan * (1f - k)
                        }
                        u < 0.92f -> {
                            drawArr[i] = 0.55f
                            pitchArr[i] = -0.04f + breath * 0.012f
                            lookYawArr[i] = 0f
                        }
                        else -> {
                            val t = ((u - 0.92f) / 0.08f).coerceIn(0f, 1f)
                            val k = t * t * (3f - 2f * t)
                            drawArr[i] = 0.55f * (1f - k) + 0.05f * k
                            pitchArr[i] = -0.04f * (1f - k) + 0.22f * k
                            lookYawArr[i] = baseScan * k
                        }
                    }
                }

                if (visCount > 0) {
                    if (villagerShadowVbo != 0 && distance < 340f) {
                        GLES20.glEnable(GLES20.GL_BLEND)
                        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
                        GLES20.glDepthMask(false)
                        setIsGround(-6f)
                        GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
                        GLES20.glUniform4f(uActorAnim, 0f, 0f, 0f, 0f)
                        GLES20.glUniform4f(uActorLook, 0f, 0f, 0f, 0f)
                        bindMainVboPointers(villagerShadowVbo)
                        for (i in 0 until nArch) {
                            if (!visArr[i]) continue
                            val a = wallArchers[i]
                            GLES20.glUniform3f(uActorPos, a.x + 0.06f, a.y + 0.02f, a.z + 0.05f)
                            GLES20.glUniform2f(uActorRot, 1.28f * wallArcherScale, 0f)
                            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)
                        }
                        GLES20.glDepthMask(true)
                        GLES20.glDisable(GLES20.GL_BLEND)
                    }

                    bindMaterial(canvasMat)
                    setIsGround(0f)
                    GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
                    bindMainVboPointers(archerBodyVbo)
                    for (i in 0 until nArch) {
                        if (!visArr[i]) continue
                        val a = wallArchers[i]
                        GLES20.glUniform3f(uActorPos, a.x, a.y, a.z)
                        GLES20.glUniform2f(uActorRot, cosArr[i], sinArr[i])
                        GLES20.glUniform4f(uActorAnim, drawArr[i], pitchArr[i], 0f, 21.0f)
                        GLES20.glUniform4f(uActorLook, breathArr[i], lookYawArr[i], 1.0f, 0f)
                        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, archerBodyCount)
                    }

                    if (archerCoatVbo != 0 && archerCoatCount > 0) {
                        bindMainVboPointers(archerCoatVbo)
                        for (i in 0 until nArch) {
                            if (!visArr[i]) continue
                            val a = wallArchers[i]
                            when (a.style) {
                                0 -> GLES20.glUniform3f(uActorTint, 0.14f, 0.42f, 0.25f) // Royal Garrison Emerald Sergeant
                                1 -> GLES20.glUniform3f(uActorTint, 0.20f, 0.50f, 0.26f) // Sherwood Forest Green
                                2 -> GLES20.glUniform3f(uActorTint, 0.24f, 0.46f, 0.22f) // Ranger Moss Olive
                                else -> GLES20.glUniform3f(uActorTint, 0.17f, 0.44f, 0.27f) // Deep Pine Green
                            }
                            GLES20.glUniform3f(uActorPos, a.x, a.y, a.z)
                            GLES20.glUniform2f(uActorRot, cosArr[i], sinArr[i])
                            GLES20.glUniform4f(uActorAnim, drawArr[i], pitchArr[i], 0f, 21.0f)
                            GLES20.glUniform4f(uActorLook, breathArr[i], lookYawArr[i], 1.0f, 0f)
                            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, archerCoatCount)
                        }
                    }

                    if (archerMetalVbo != 0 && archerMetalCount > 0) {
                        setIsGround(-9f)
                        GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
                        bindMainVboPointers(archerMetalVbo)
                        for (i in 0 until nArch) {
                            if (!visArr[i]) continue
                            val a = wallArchers[i]
                            GLES20.glUniform3f(uActorPos, a.x, a.y, a.z)
                            GLES20.glUniform2f(uActorRot, cosArr[i], sinArr[i])
                            GLES20.glUniform4f(uActorAnim, drawArr[i], pitchArr[i], 0f, 21.0f)
                            GLES20.glUniform4f(uActorLook, breathArr[i], lookYawArr[i], 1.0f, 0f)
                            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, archerMetalCount)
                        }
                        setIsGround(0f)
                    }
                }
            }
        }

        setIsGround(0f)
        GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
        GLES20.glUniform3f(uActorPos, 0f, 0f, 0f)
        GLES20.glUniform2f(uActorRot, 1f, 0f)
        GLES20.glUniform4f(uActorAnim, 0f, 0f, 0f, 0f)
        GLES20.glUniform4f(uActorLook, 0f, 0f, 0f, 0f)
    }

    /** Renders 11 ultra-detailed realistic human Archers drawing bending longbows + live parabolic 3D flying arrows! */
    private fun renderArcheryBarracksUnits(elapsed: Float, canvasMat: MaterialGl) {
        val actors = archeryActors
        if (actors.isEmpty()) return
        if (!isSiteWithinRange(WorldGeography.ARCHERY_BARRACKS_X, WorldGeography.ARCHERY_BARRACKS_Z, 520f)) return
        if (!worldExpansion.isSphereVisible(WorldGeography.ARCHERY_BARRACKS_X, 2.5f, WorldGeography.ARCHERY_BARRACKS_Z, 28f)) return

        val n = actors.size
        ensureActorScratch(n)
        val drawArr = actF0
        val pitchArr = actF1
        val recoilArr = actF2
        val breathArr = actF3
        val lookYawArr = actF4
        val nockVisArr = actF5
        val aCos = actF6
        val aSin = actF7
        val arrowActive = actB0
        val arrowX = actF8; val arrowY = actF9; val arrowZ = actF10; val arrowPitch = actF11

        fun smooth01(x: Float): Float { val t = x.coerceIn(0f, 1f); return t * t * (3f - 2f * t) }

        val ls = WorldGeography.OUTER_LANDMARK_SCALE
        val cycleLen = 2.65f
        for (i in 0 until n) {
            val a = actors[i]
            aCos[i] = cos(a.yaw) * ls; aSin[i] = sin(a.yaw) * ls
            breathArr[i] = sin(elapsed * 2.0f + a.phase * 1.5f)
            if (!a.isShooting) {
                drawArr[i] = 0.04f
                pitchArr[i] = 0.24f + breathArr[i] * 0.025f
                recoilArr[i] = 0f
                lookYawArr[i] = sin(elapsed * 0.58f + a.phase * 1.6f) * 0.34f
                nockVisArr[i] = 1.0f
            } else {
                lookYawArr[i] = 0f
                val u = (((elapsed + a.phase * 1.15f) % cycleLen) + cycleLen) % cycleLen / cycleLen
                // 0.00..0.38: raise bow & draw string back to jawline anchor
                // 0.38..0.54: steady sighted aim hold
                // 0.54..0.74: crisp release follow-through + live arrow streaking to bullseye (nocked arrow hidden!)
                // 0.74..0.92: arrow embedded in straw bullseye while archer lowers bow to nock next arrow
                // 0.92..1.00: ready stance with fresh arrow nocked
                when {
                    u < 0.38f -> {
                        val k = smooth01(u / 0.38f)
                        drawArr[i] = k
                        pitchArr[i] = 0.24f * (1f - k) - 0.12f * k
                        recoilArr[i] = 0f
                        nockVisArr[i] = 1.0f
                    }
                    u < 0.54f -> {
                        drawArr[i] = 1.0f
                        pitchArr[i] = -0.12f
                        recoilArr[i] = 0f
                        nockVisArr[i] = 1.0f
                    }
                    u < 0.74f -> {
                        val f = (u - 0.54f) / 0.20f
                        drawArr[i] = 0f
                        pitchArr[i] = -0.12f - sin(f * PI.toFloat()) * 0.11f
                        recoilArr[i] = (1f - f) * 0.90f
                        nockVisArr[i] = 0.0f
                        // Live parabolic arrow streaking from archer's bow hand straight into bullseye!
                        val sx = a.x + 0.072f * ls; val sy = a.y + 1.385f * ls; val sz = a.z + 0.74f * ls
                        val arcH = 0.58f * ls
                        arrowActive[i] = true
                        arrowX[i] = sx + (a.targetX - sx) * f
                        arrowZ[i] = sz + (a.targetZ - sz) * f
                        arrowY[i] = sy + (a.targetY - sy) * f + 4f * arcH * f * (1f - f)
                        val dyDf = (a.targetY - sy) + 4f * arcH * (1f - 2f * f)
                        val dzDf = (a.targetZ - sz).coerceAtLeast(0.1f)
                        arrowPitch[i] = -kotlin.math.atan2(dyDf, dzDf)
                    }
                    u < 0.92f -> {
                        val k = smooth01((u - 0.74f) / 0.18f)
                        drawArr[i] = 0f
                        pitchArr[i] = -0.12f + 0.36f * k
                        recoilArr[i] = 0f
                        nockVisArr[i] = if (k > 0.65f) 1.0f else 0.0f
                        // Arrow stuck visibly in the straw bullseye target before disappearing!
                        arrowActive[i] = true
                        arrowX[i] = a.targetX
                        arrowY[i] = a.targetY
                        arrowZ[i] = a.targetZ - 0.12f * ls
                        arrowPitch[i] = 0.14f
                    }
                    else -> {
                        drawArr[i] = 0f
                        pitchArr[i] = 0.24f
                        recoilArr[i] = 0f
                        nockVisArr[i] = 1.0f
                    }
                }
            }
        }

        // Soft contact shadows
        if (villagerShadowVbo != 0 && distance < 260f) {
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            GLES20.glDepthMask(false)
            setIsGround(-6f)
            GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
            GLES20.glUniform4f(uActorAnim, 0f, 0f, 0f, 0f)
            GLES20.glUniform4f(uActorLook, 0f, 0f, 0f, 0f)
            bindMainVboPointers(villagerShadowVbo)
            for (i in 0 until n) {
                val a = actors[i]
                GLES20.glUniform3f(uActorPos, a.x + 0.08f, a.y + 0.015f, a.z + 0.06f)
                GLES20.glUniform2f(uActorRot, 1.34f * ls, 0f)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)
            }
            GLES20.glDepthMask(true)
            GLES20.glDisable(GLES20.GL_BLEND)
        }

        bindMaterial(canvasMat)
        setIsGround(0f)
        if (archerBodyVbo != 0 && archerBodyCount > 0) {
            GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
            bindMainVboPointers(archerBodyVbo)
            for (i in 0 until n) {
                val a = actors[i]
                GLES20.glUniform3f(uActorPos, a.x, a.y, a.z)
                GLES20.glUniform2f(uActorRot, aCos[i], aSin[i])
                GLES20.glUniform4f(uActorAnim, drawArr[i], pitchArr[i], recoilArr[i], 21.0f)
                GLES20.glUniform4f(uActorLook, breathArr[i], lookYawArr[i], nockVisArr[i], 0f)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, archerBodyCount)
            }
        }
        if (archerCoatVbo != 0 && archerCoatCount > 0) {
            bindMainVboPointers(archerCoatVbo)
            for (i in 0 until n) {
                val a = actors[i]
                if (a.isOfficer) {
                    GLES20.glUniform3f(uActorTint, 0.13f, 0.42f, 0.24f) // Deep emerald Master Bowyer
                } else {
                    when (i % 3) {
                        0 -> GLES20.glUniform3f(uActorTint, 0.20f, 0.50f, 0.26f) // Sherwood forest green
                        1 -> GLES20.glUniform3f(uActorTint, 0.24f, 0.46f, 0.22f) // Moss ranger olive
                        else -> GLES20.glUniform3f(uActorTint, 0.17f, 0.44f, 0.27f) // Deep pine green
                    }
                }
                GLES20.glUniform3f(uActorPos, a.x, a.y, a.z)
                GLES20.glUniform2f(uActorRot, aCos[i], aSin[i])
                GLES20.glUniform4f(uActorAnim, drawArr[i], pitchArr[i], recoilArr[i], 21.0f)
                GLES20.glUniform4f(uActorLook, breathArr[i], lookYawArr[i], nockVisArr[i], 0f)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, archerCoatCount)
            }
        }
        if (archerMetalVbo != 0 && archerMetalCount > 0) {
            setIsGround(-9f)
            GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
            bindMainVboPointers(archerMetalVbo)
            for (i in 0 until n) {
                val a = actors[i]
                GLES20.glUniform3f(uActorPos, a.x, a.y, a.z)
                GLES20.glUniform2f(uActorRot, aCos[i], aSin[i])
                GLES20.glUniform4f(uActorAnim, drawArr[i], pitchArr[i], recoilArr[i], 21.0f)
                GLES20.glUniform4f(uActorLook, breathArr[i], lookYawArr[i], nockVisArr[i], 0f)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, archerMetalCount)
            }
        }
        // Pass 4: Live 3D Parabolic Flying Arrows streaking into the straw bullseye targets!
        if (archerArrowVbo != 0 && archerArrowCount > 0) {
            setIsGround(0f)
            GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
            bindMainVboPointers(archerArrowVbo)
            for (i in 0 until n) {
                if (!arrowActive[i]) continue
                GLES20.glUniform3f(uActorPos, arrowX[i], arrowY[i], arrowZ[i])
                GLES20.glUniform2f(uActorRot, ls, 0f)
                GLES20.glUniform4f(uActorAnim, arrowPitch[i], 0f, 0f, 21.0f)
                GLES20.glUniform4f(uActorLook, 0f, 0f, 1f, 0f)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, archerArrowCount)
            }
        }
    }

    /** Renders 21 animated Royal Blue Spearmen executing explosive forward spear thrusts & braced pike drills! */
    private fun renderSpearmanBarracksUnits(elapsed: Float, canvasMat: MaterialGl) {
        val actors = spearmanActors
        if (actors.isEmpty()) return
        if (!isSiteWithinRange(WorldGeography.SPEAR_BARRACKS_X, WorldGeography.SPEAR_BARRACKS_Z, 520f)) return
        if (!worldExpansion.isSphereVisible(WorldGeography.SPEAR_BARRACKS_X, 2.5f, WorldGeography.SPEAR_BARRACKS_Z, 28f)) return

        val n = actors.size
        ensureActorScratch(n)
        val thrustArr = actF0
        val pitchArr = actF1
        val lungeArr = actF2
        val breathArr = actF3
        val lookYawArr = actF4
        val aCos = actF5
        val aSin = actF6

        fun smooth01(x: Float): Float { val t = x.coerceIn(0f, 1f); return t * t * (3f - 2f * t) }
        fun lerpF(a: Float, b: Float, t: Float): Float = a + (b - a) * t

        val ls = WorldGeography.OUTER_LANDMARK_SCALE
        val beatLen = 1.75f
        for (i in 0 until n) {
            val a = actors[i]
            aCos[i] = cos(a.yaw) * ls; aSin[i] = sin(a.yaw) * ls
            breathArr[i] = sin(elapsed * 2.2f + a.phase * 1.4f)
            if (!a.isTraining) {
                thrustArr[i] = 0f
                pitchArr[i] = -0.68f + breathArr[i] * 0.022f // Upright braced sentinel spear
                lungeArr[i] = 0f
                lookYawArr[i] = sin(elapsed * 0.68f + a.phase * 2.1f) * 0.24f // Calm alert sentry scan
            } else {
                lookYawArr[i] = sin(elapsed * 1.3f + a.phase) * 0.03f // Eyes locked on target during drills
                val rawT = elapsed + a.phase * 1.25f
                val beat = (((rawT / beatLen).toInt() + a.style) % 2 + 2) % 2
                val u = ((rawT % beatLen) + beatLen) % beatLen / beatLen
                if (beat == 0) {
                    // Rapid Forward Two-Handed Spear Thrust: coil back -> explosive drive forward -> retract!
                    when {
                        u < 0.30f -> {
                            val k = smooth01(u / 0.30f)
                            thrustArr[i] = lerpF(0f, -0.34f, k)
                            pitchArr[i] = lerpF(0.02f, 0.06f, k)
                            lungeArr[i] = 0f
                        }
                        u < 0.48f -> {
                            val k = smooth01((u - 0.30f) / 0.18f)
                            thrustArr[i] = lerpF(-0.34f, 0.62f, k)
                            pitchArr[i] = lerpF(0.06f, -0.04f, k)
                            lungeArr[i] = k
                        }
                        u < 0.66f -> {
                            val k = smooth01((u - 0.48f) / 0.18f)
                            thrustArr[i] = lerpF(0.62f, 0.54f, k)
                            pitchArr[i] = -0.04f
                            lungeArr[i] = lerpF(1.0f, 0.72f, k)
                        }
                        else -> {
                            val k = smooth01((u - 0.66f) / 0.34f)
                            thrustArr[i] = lerpF(0.54f, 0f, k)
                            pitchArr[i] = lerpF(-0.04f, 0.02f, k)
                            lungeArr[i] = lerpF(0.72f, 0f, k)
                        }
                    }
                } else {
                    // High Anti-Cavalry Thrust / Braced Pike Raise & Forward Jab!
                    when {
                        u < 0.34f -> {
                            val k = smooth01(u / 0.34f)
                            thrustArr[i] = lerpF(0f, -0.26f, k)
                            pitchArr[i] = lerpF(0.02f, -0.44f, k)
                            lungeArr[i] = 0f
                        }
                        u < 0.54f -> {
                            val k = smooth01((u - 0.34f) / 0.20f)
                            thrustArr[i] = lerpF(-0.26f, 0.54f, k)
                            pitchArr[i] = lerpF(-0.44f, -0.22f, k)
                            lungeArr[i] = k * 0.90f
                        }
                        else -> {
                            val k = smooth01((u - 0.54f) / 0.46f)
                            thrustArr[i] = lerpF(0.54f, 0f, k)
                            pitchArr[i] = lerpF(-0.22f, 0.02f, k)
                            lungeArr[i] = lerpF(0.90f, 0f, k)
                        }
                    }
                }
            }
        }

        if (villagerShadowVbo != 0 && distance < 260f) {
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            GLES20.glDepthMask(false)
            setIsGround(-6f)
            GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
            GLES20.glUniform4f(uActorAnim, 0f, 0f, 0f, 0f)
            GLES20.glUniform4f(uActorLook, 0f, 0f, 0f, 0f)
            bindMainVboPointers(villagerShadowVbo)
            for (i in 0 until n) {
                val a = actors[i]
                GLES20.glUniform3f(uActorPos, a.x + 0.08f, a.y + 0.015f, a.z + 0.06f)
                GLES20.glUniform2f(uActorRot, 1.38f * ls, 0f)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)
            }
            GLES20.glDepthMask(true)
            GLES20.glDisable(GLES20.GL_BLEND)
        }

        bindMaterial(canvasMat)
        setIsGround(0f)
        if (spearBodyVbo != 0 && spearBodyCount > 0) {
            GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
            bindMainVboPointers(spearBodyVbo)
            for (i in 0 until n) {
                val a = actors[i]
                GLES20.glUniform3f(uActorPos, a.x, a.y, a.z)
                GLES20.glUniform2f(uActorRot, aCos[i], aSin[i])
                GLES20.glUniform4f(uActorAnim, thrustArr[i], pitchArr[i], lungeArr[i], 20.0f)
                GLES20.glUniform4f(uActorLook, breathArr[i], lookYawArr[i], 0f, 0f)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, spearBodyCount)
            }
        }
        if (spearCoatVbo != 0 && spearCoatCount > 0) {
            bindMainVboPointers(spearCoatVbo)
            for (i in 0 until n) {
                val a = actors[i]
                if (a.isOfficer) {
                    GLES20.glUniform3f(uActorTint, 0.88f, 0.68f, 0.18f) // Burnished Royal Commander Gold
                } else {
                    when (a.style % 3) {
                        0 -> GLES20.glUniform3f(uActorTint, 0.15f, 0.35f, 0.76f) // Royal Cobalt
                        1 -> GLES20.glUniform3f(uActorTint, 0.12f, 0.28f, 0.64f) // Imperial Sapphire
                        else -> GLES20.glUniform3f(uActorTint, 0.19f, 0.40f, 0.80f) // Cerulean Guard
                    }
                }
                GLES20.glUniform3f(uActorPos, a.x, a.y, a.z)
                GLES20.glUniform2f(uActorRot, aCos[i], aSin[i])
                GLES20.glUniform4f(uActorAnim, thrustArr[i], pitchArr[i], lungeArr[i], 20.0f)
                GLES20.glUniform4f(uActorLook, breathArr[i], lookYawArr[i], 0f, 0f)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, spearCoatCount)
            }
        }
        if (spearMetalVbo != 0 && spearMetalCount > 0) {
            setIsGround(-9f)
            GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
            bindMainVboPointers(spearMetalVbo)
            for (i in 0 until n) {
                val a = actors[i]
                GLES20.glUniform3f(uActorPos, a.x, a.y, a.z)
                GLES20.glUniform2f(uActorRot, aCos[i], aSin[i])
                GLES20.glUniform4f(uActorAnim, thrustArr[i], pitchArr[i], lungeArr[i], 20.0f)
                GLES20.glUniform4f(uActorLook, breathArr[i], lookYawArr[i], 0f, 0f)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, spearMetalCount)
            }
        }
    }

    /** Renders 8 Mounted Cavalry Knights: 6 galloping & hurdle-jumping with realistic equine biomechanics + 2 living Mounted Sentries! */
    private fun renderCavalryBarracksUnits(elapsed: Float, canvasMat: MaterialGl) {
        val actors = cavalryActors
        if (actors.isEmpty()) return
        if (!isSiteWithinRange(WorldGeography.CAVALRY_BARRACKS_X, WorldGeography.CAVALRY_BARRACKS_Z, 540f)) return
        if (!worldExpansion.isSphereVisible(WorldGeography.CAVALRY_BARRACKS_X, 3.0f, WorldGeography.CAVALRY_BARRACKS_Z, 30f)) return

        val n = actors.size
        ensureActorScratch(n)
        val cx = actF0; val cy = actF1; val cz = actF2
        val aCos = actF3; val aSin = actF4
        val gallopPhi = actF5; val gallopAmp = actF6
        val bankArr = actF7; val lanceArr = actF8
        val jumpPitch = actF9; val jumpArcArr = actF10; val auxWArr = actF11

        val ls = WorldGeography.OUTER_LANDMARK_SCALE
        val ox = WorldGeography.CAVALRY_BARRACKS_X
        val oz = WorldGeography.CAVALRY_BARRACKS_Z + 2.2f * ls

        for (i in 0 until n) {
            val a = actors[i]
            if (!a.isRiderOnTrack) {
                cx[i] = a.staticX; cy[i] = a.staticY; cz[i] = a.staticZ
                aCos[i] = cos(a.staticYaw) * ls; aSin[i] = sin(a.staticYaw) * ls
                gallopPhi[i] = elapsed * 2.1f + a.trackPhase
                gallopAmp[i] = 0f
                bankArr[i] = 0f
                lanceArr[i] = -0.78f + sin(elapsed * 1.35f + a.trackPhase) * 0.035f // Upright parade lance
                jumpPitch[i] = 0f
                // Occasional attentive front-right hoof pawing (every ~6.5s) + natural head scanning!
                val pawCycle = ((elapsed * 0.16f + a.trackPhase * 0.31f) % 1.0f + 1.0f) % 1.0f
                val pawGate = smoothstepF(0.76f, 0.82f, pawCycle) * (1f - smoothstepF(0.93f, 0.99f, pawCycle))
                jumpArcArr[i] = pawGate * (0.5f + 0.5f * sin(elapsed * 6.5f + a.trackPhase))
                auxWArr[i] = sin(elapsed * 0.52f + a.trackPhase * 1.7f) * 0.28f
            } else {
                // Smooth oval track galloping with natural straightaway surge & gathered curve cadence!
                val rx = 9.0f * ls * a.trackRadiusScale
                val rz = 5.4f * ls * a.trackRadiusScale
                val baseTh = a.trackPhase + elapsed * a.trackSpeed
                val th = baseTh + sin(baseTh * 2.0f) * 0.042f
                val lx = cos(th) * rx
                val lz = sin(th) * rz
                // Tangent velocity vector along ellipse: dx/dt = -rx*sin(th), dz/dt = rz*cos(th)
                val vx = -rx * sin(th)
                val vz = rz * cos(th)
                val yaw = kotlin.math.atan2(vx, vz)
                // Authentic show-jumping bascule over the North & South striped hurdles at lx = 0!
                val dirSign = if (vx >= 0f) 1f else -1f
                val uJump = (lx * dirSign) / (2.38f * ls) // -1 takeoff -> 0 apex over rail -> +1 landing
                val inJump = abs(uJump) < 1.0f
                val jArc = if (inJump) cos(uJump * PI.toFloat() * 0.5f).let { it * it } else 0f
                val jumpH = jArc * 0.96f * ls
                // Exact rotX pitch sign: negative = nose UP (takeoff uJump < 0), 0 = level apex, positive = nose DOWN (landing uJump > 0)!
                jumpPitch[i] = if (inJump) sin(uJump * PI.toFloat()) * 0.34f else 0f
                jumpArcArr[i] = jArc
                auxWArr[i] = uJump.coerceIn(-1f, 1f)

                val wx = ox + lx; val wz = oz + lz
                cx[i] = wx
                cy[i] = WorldMilitaryBarracksBuilder.renderedTerrainY(wx, wz) + 0.085f * ls + jumpH
                cz[i] = wz
                aCos[i] = cos(yaw) * ls; aSin[i] = sin(yaw) * ls
                // True 4-beat thoroughbred gallop cadence (~1.85 strides/sec = 11.6 rad/s)
                gallopPhi[i] = elapsed * (11.2f + (i % 2) * 0.7f) + a.trackPhase * 2.3f
                gallopAmp[i] = 1.0f
                // Lean smoothly inward on tighter East/West oval turns, upright over straightaway hurdles
                bankArr[i] = abs(cos(th)) * 0.22f * (1f - jArc * 0.85f)
                // Couch the jousting lance forward on straightaways, elevate slightly on curves & jumps!
                lanceArr[i] = -0.06f - abs(cos(th)) * 0.34f - jArc * 0.18f
            }
        }

        // Elongated equine ground shadows (shrink & soften naturally during hurdle leaps!)
        if (cowShadowVbo != 0 && distance < 290f) {
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            GLES20.glDepthMask(false)
            setIsGround(-6f)
            GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
            GLES20.glUniform4f(uActorAnim, 0f, 0f, 0f, 0f)
            GLES20.glUniform4f(uActorLook, 0f, 0f, 0f, 0f)
            bindMainVboPointers(cowShadowVbo)
            for (i in 0 until n) {
                val gy = WorldMilitaryBarracksBuilder.renderedTerrainY(cx[i], cz[i]) + 0.10f * ls
                val jumpS = if (gallopAmp[i] > 0.5f) 1.08f - jumpArcArr[i] * 0.22f else 1.06f
                GLES20.glUniform3f(uActorPos, cx[i] + 0.14f * ls, gy, cz[i] + 0.12f * ls)
                GLES20.glUniform2f(uActorRot, aCos[i] * jumpS, aSin[i] * jumpS)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)
            }
            GLES20.glDepthMask(true)
            GLES20.glDisable(GLES20.GL_BLEND)
        }

        // Pass 1 & 2: 512x512 silky directional animal-coat PBR diffuse + Sobel hair sheen on warhorse coat, flowing mane, tail & stitched tack!
        val horseHideMat = worldExpansion.getCowHideMat() ?: canvasMat
        bindMaterial(horseHideMat)
        setIsGround(0f)
        if (cavHorseVbo != 0 && cavHorseCount > 0) {
            bindMainVboPointers(cavHorseVbo)
            for (i in 0 until n) {
                val a = actors[i]
                GLES20.glUniform3f(uActorTint, a.horseTintR, a.horseTintG, a.horseTintB)
                GLES20.glUniform3f(uActorPos, cx[i], cy[i], cz[i])
                GLES20.glUniform2f(uActorRot, aCos[i], aSin[i])
                GLES20.glUniform4f(uActorAnim, gallopPhi[i], gallopAmp[i], bankArr[i], 22.0f)
                GLES20.glUniform4f(uActorLook, lanceArr[i], jumpPitch[i], jumpArcArr[i], auxWArr[i])
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, cavHorseCount)
            }
        }
        if (cavDetailVbo != 0 && cavDetailCount > 0) {
            GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
            bindMainVboPointers(cavDetailVbo)
            for (i in 0 until n) {
                GLES20.glUniform3f(uActorPos, cx[i], cy[i], cz[i])
                GLES20.glUniform2f(uActorRot, aCos[i], aSin[i])
                GLES20.glUniform4f(uActorAnim, gallopPhi[i], gallopAmp[i], bankArr[i], 22.0f)
                GLES20.glUniform4f(uActorLook, lanceArr[i], jumpPitch[i], jumpArcArr[i], auxWArr[i])
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, cavDetailCount)
            }
        }
        // Pass 3: Heraldic fabric caparison, knight surcoat, flowing cape & lance pennant!
        bindMaterial(canvasMat)
        if (cavCoatVbo != 0 && cavCoatCount > 0) {
            GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
            bindMainVboPointers(cavCoatVbo)
            for (i in 0 until n) {
                GLES20.glUniform3f(uActorPos, cx[i], cy[i], cz[i])
                GLES20.glUniform2f(uActorRot, aCos[i], aSin[i])
                GLES20.glUniform4f(uActorAnim, gallopPhi[i], gallopAmp[i], bankArr[i], 22.0f)
                GLES20.glUniform4f(uActorLook, lanceArr[i], jumpPitch[i], jumpArcArr[i], auxWArr[i])
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, cavCoatCount)
            }
        }
        // Pass 4: High-specular glossy pass for expressive dark horse eyes, polished keratin hooves, steel chanfron, brass rings & plate armor!
        if (cavMetalVbo != 0 && cavMetalCount > 0) {
            setIsGround(-9f)
            GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
            bindMainVboPointers(cavMetalVbo)
            for (i in 0 until n) {
                GLES20.glUniform3f(uActorPos, cx[i], cy[i], cz[i])
                GLES20.glUniform2f(uActorRot, aCos[i], aSin[i])
                GLES20.glUniform4f(uActorAnim, gallopPhi[i], gallopAmp[i], bankArr[i], 22.0f)
                GLES20.glUniform4f(uActorLook, lanceArr[i], jumpPitch[i], jumpArcArr[i], auxWArr[i])
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, cavMetalCount)
            }
        }
    }

    /** Renders 14 Living Unarmored Horses & Foals inside the Anno Horse Stables ("아노 마구간"). */
    private fun renderHorseStableHorses(elapsed: Float, canvasMat: MaterialGl) {
        val actors = stableHorseActors
        if (actors.isEmpty()) return
        if (!isSiteWithinRange(WorldGeography.HORSE_STABLE_X, WorldGeography.HORSE_STABLE_Z, 520f)) return
        if (!worldExpansion.isSphereVisible(WorldGeography.HORSE_STABLE_X, 2.5f, WorldGeography.HORSE_STABLE_Z, 28f)) return

        val n = actors.size
        ensureActorScratch(n)
        val cx = actF0; val cy = actF1; val cz = actF2
        val aCos = actF3; val aSin = actF4
        val phiArr = actF5; val moveArr = actF6; val dipArr = actF7
        val yawArr = actF8; val tailArr = actF9; val bankArr = actF10

        for (i in 0 until n) {
            val a = actors[i]
            when (a.mode) {
                StableHorseMode.STALL_PEEK -> {
                    cx[i] = a.x; cy[i] = a.y; cz[i] = a.z
                    aCos[i] = cos(a.yaw); aSin[i] = sin(a.yaw)
                    phiArr[i] = elapsed * 2.1f + a.phase
                    moveArr[i] = 0f
                    dipArr[i] = 0.06f + sin(elapsed * 1.15f + a.phase) * 0.08f
                    yawArr[i] = sin(elapsed * 0.65f + a.phase * 1.7f) * 0.34f
                    tailArr[i] = sin(elapsed * 2.4f + a.phase) * 0.24f
                    bankArr[i] = 0f
                }
                StableHorseMode.HITCHED_REST -> {
                    cx[i] = a.x; cy[i] = a.y; cz[i] = a.z
                    aCos[i] = cos(a.yaw); aSin[i] = sin(a.yaw)
                    phiArr[i] = elapsed * 1.9f + a.phase
                    moveArr[i] = 0f
                    dipArr[i] = 0.14f + sin(elapsed * 0.9f + a.phase) * 0.08f
                    yawArr[i] = sin(elapsed * 0.55f + a.phase) * 0.22f
                    tailArr[i] = sin(elapsed * 2.6f + a.phase) * 0.28f
                    bankArr[i] = 0f
                }
                StableHorseMode.DRINKING -> {
                    cx[i] = a.x; cy[i] = a.y; cz[i] = a.z
                    aCos[i] = cos(a.yaw); aSin[i] = sin(a.yaw)
                    val drinkCycle = (sin(elapsed * 0.68f + a.phase) * 0.5f + 0.5f).coerceIn(0f, 1f)
                    val sip = smoothstepF(0.25f, 0.78f, drinkCycle)
                    phiArr[i] = elapsed * 2.4f + a.phase
                    moveArr[i] = 0f
                    dipArr[i] = sip * 0.62f + sin(elapsed * 4.5f + a.phase) * 0.04f * sip
                    yawArr[i] = sin(elapsed * 0.45f + a.phase) * 0.14f * (1f - sip)
                    tailArr[i] = sin(elapsed * 2.5f + a.phase) * 0.26f
                    bankArr[i] = 0f
                }
                StableHorseMode.GRAZING -> {
                    cx[i] = a.x; cy[i] = a.y; cz[i] = a.z
                    aCos[i] = cos(a.yaw); aSin[i] = sin(a.yaw)
                    val grazeCycle = (sin(elapsed * 0.52f + a.phase) * 0.5f + 0.5f).coerceIn(0f, 1f)
                    val nibble = smoothstepF(0.20f, 0.72f, grazeCycle)
                    phiArr[i] = elapsed * 2.2f + a.phase
                    moveArr[i] = 0f
                    dipArr[i] = nibble * 0.76f + sin(elapsed * 5.2f + a.phase) * 0.05f * nibble
                    yawArr[i] = sin(elapsed * 0.6f + a.phase * 1.4f) * (0.28f - 0.16f * nibble)
                    tailArr[i] = sin(elapsed * 2.8f + a.phase) * 0.30f
                    bankArr[i] = 0f
                }
                StableHorseMode.RING_TROT, StableHorseMode.FOAL_PLAY -> {
                    val th = a.phase + elapsed * a.speed
                    val wx = a.x + cos(th) * a.orbitRx
                    val wz = a.z + sin(th) * a.orbitRz
                    val vx = -a.orbitRx * sin(th)
                    val vz = a.orbitRz * cos(th)
                    val yaw = kotlin.math.atan2(vx, vz)
                    cx[i] = wx
                    cy[i] = WorldHorseStableBuilder.renderedTerrainY(wx, wz) + 0.085f
                    cz[i] = wz
                    aCos[i] = cos(yaw); aSin[i] = sin(yaw)
                    val isFoal = (a.mode == StableHorseMode.FOAL_PLAY)
                    phiArr[i] = elapsed * (if (isFoal) 11.2f else 8.8f) + a.phase * 2.0f
                    moveArr[i] = if (isFoal) 0.92f else 0.82f
                    dipArr[i] = 0.04f
                    yawArr[i] = 0.08f
                    tailArr[i] = sin(elapsed * 4.2f + a.phase) * 0.18f
                    bankArr[i] = abs(cos(th)) * 0.13f
                }
            }
        }

        // Grounded oval equine contact shadows (reuses cowShadowVbo!)
        if (cowShadowVbo != 0 && distance < 290f) {
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            GLES20.glDepthMask(false)
            setIsGround(-6f)
            GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
            GLES20.glUniform4f(uActorAnim, 0f, 0f, 0f, 0f)
            GLES20.glUniform4f(uActorLook, 0f, 0f, 0f, 0f)
            bindMainVboPointers(cowShadowVbo)
            for (i in 0 until n) {
                val a = actors[i]
                val gy = WorldHorseStableBuilder.renderedTerrainY(cx[i], cz[i]) + 0.10f
                val s = a.scale * 0.98f
                GLES20.glUniform3f(uActorPos, cx[i] + 0.12f, gy, cz[i] + 0.10f)
                GLES20.glUniform2f(uActorRot, aCos[i] * s, aSin[i] * s)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)
            }
            GLES20.glDepthMask(true)
            GLES20.glDisable(GLES20.GL_BLEND)
        }

        // Bind 512x512 silky directional animal-coat PBR diffuse + Sobel hair bump/sheen!
        val horseHideMat = worldExpansion.getCowHideMat() ?: canvasMat
        bindMaterial(horseHideMat)
        setIsGround(0f)
        if (stableHorseCoatVbo != 0 && stableHorseCoatCount > 0) {
            bindMainVboPointers(stableHorseCoatVbo)
            for (i in 0 until n) {
                val a = actors[i]
                GLES20.glUniform3f(uActorTint, a.coatR, a.coatG, a.coatB)
                GLES20.glUniform3f(uActorPos, cx[i], cy[i], cz[i])
                GLES20.glUniform2f(uActorRot, aCos[i], aSin[i])
                GLES20.glUniform4f(uActorAnim, phiArr[i], moveArr[i], dipArr[i], 23.0f)
                GLES20.glUniform4f(uActorLook, yawArr[i], tailArr[i], a.scale, bankArr[i])
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, stableHorseCoatCount)
            }
        }
        if (stableHorseDetailVbo != 0 && stableHorseDetailCount > 0) {
            GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
            bindMainVboPointers(stableHorseDetailVbo)
            for (i in 0 until n) {
                val a = actors[i]
                GLES20.glUniform3f(uActorPos, cx[i], cy[i], cz[i])
                GLES20.glUniform2f(uActorRot, aCos[i], aSin[i])
                GLES20.glUniform4f(uActorAnim, phiArr[i], moveArr[i], dipArr[i], 23.0f)
                GLES20.glUniform4f(uActorLook, yawArr[i], tailArr[i], a.scale, bankArr[i])
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, stableHorseDetailCount)
            }
        }
        // High-specular glossy pass for expressive dark horse eyes, polished keratin hooves & brass halter O-rings!
        if (stableHorseGlintVbo != 0 && stableHorseGlintCount > 0) {
            bindMaterial(canvasMat)
            setIsGround(-9f)
            GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
            bindMainVboPointers(stableHorseGlintVbo)
            for (i in 0 until n) {
                val a = actors[i]
                GLES20.glUniform3f(uActorPos, cx[i], cy[i], cz[i])
                GLES20.glUniform2f(uActorRot, aCos[i], aSin[i])
                GLES20.glUniform4f(uActorAnim, phiArr[i], moveArr[i], dipArr[i], 23.0f)
                GLES20.glUniform4f(uActorLook, yawArr[i], tailArr[i], a.scale, bankArr[i])
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, stableHorseGlintCount)
            }
        }
    }

    /** Renders 2 live-firing Counterweight Trebuchets with soaring 3D stone boulders + 10 ultra-detailed realistic Siege Engineers! */
    private fun renderSiegeWorkshopUnits(elapsed: Float, canvasMat: MaterialGl) {
        if (!isSiteWithinRange(WorldGeography.SIEGE_WORKSHOP_X, WorldGeography.SIEGE_WORKSHOP_Z, 640f)) return
        if (!worldExpansion.isSphereVisible(WorldGeography.SIEGE_WORKSHOP_X, 3.5f, WorldGeography.SIEGE_WORKSHOP_Z, 30f)) return

        fun smooth01(x: Float): Float { val t = x.coerceIn(0f, 1f); return t * t * (3f - 2f * t) }
        fun lerpF(a: Float, b: Float, t: Float): Float = a + (b - a) * t

        // --- A. TWO LIVE COUNTERWEIGHT TREBUCHETS LAUNCHING 3D LIMESTONE BOULDERS INTO THE STONE TEST WALL ---
        val trebs = trebuchetActors
        if (trebs.isNotEmpty() && trebuchetWoodVbo != 0) {
            val tn = trebs.size
            ensureActorScratch(tn)
            val armAngArr = actF0
            val cwSwingArr = actF1
            val recoilArr = actF2
            val tCos = actF3; val tSin = actF4
            val bVis = actB0
            val bX = actF5; val bY = actF6; val bZ = actF7; val bSpin = actF8

            val cycle = 5.3f
            for (i in 0 until tn) {
                val a = trebs[i]
                tCos[i] = cos(a.yaw); tSin[i] = sin(a.yaw)
                val raw = elapsed + a.phase
                val u = ((raw % cycle) + cycle) % cycle / cycle
                var armAng: Float
                var cwSwing: Float
                var recoil = 0f
                when {
                    u < 0.36f -> {
                        // Winch slowly cranks long throwing arm down & hoists heavy counterweight high!
                        val k = smooth01(u / 0.36f)
                        armAng = lerpF(0.18f, -0.82f, k)
                        cwSwing = sin(k * PI.toFloat()) * 0.08f
                    }
                    u < 0.46f -> {
                        // Tense aim-and-hold at full tension!
                        val k = (u - 0.36f) / 0.10f
                        armAng = -0.82f + sin(k * PI.toFloat() * 4f) * 0.006f
                        cwSwing = sin(k * PI.toFloat() * 2f) * 0.03f
                    }
                    u < 0.58f -> {
                        // EXPLOSIVE RELEASE: Counterweight plunges, throwing arm whips violently overhead!
                        val k = smooth01((u - 0.46f) / 0.12f)
                        armAng = lerpF(-0.82f, 1.18f, k)
                        cwSwing = -sin(k * PI.toFloat()) * 0.22f
                        recoil = sin(k * PI.toFloat()) * 0.045f
                    }
                    u < 0.84f -> {
                        // Damped pendulum recovery oscillation of throwing beam & hanging ballast hopper!
                        val k = (u - 0.58f) / 0.26f
                        val damp = (1f - k) * (1f - k)
                        armAng = lerpF(1.18f, 0.18f, smooth01(k)) + sin(k * PI.toFloat() * 3.0f) * 0.26f * damp
                        cwSwing = cos(k * PI.toFloat() * 3.5f) * 0.24f * damp
                    }
                    else -> {
                        // Brief reload pause
                        armAng = 0.18f
                        cwSwing = sin((u - 0.84f) * 18f) * 0.015f
                    }
                }
                armAngArr[i] = armAng
                cwSwingArr[i] = cwSwing
                recoilArr[i] = recoil

                // Boulder position: rides in leather sling cradle during cock/whip (u < 0.56), then soars in parabolic arc!
                val ls = WorldGeography.OUTER_LANDMARK_SCALE
                if (u < 0.56f) {
                    val ca = cos(armAng); val sa = sin(armAng)
                    val relY = -0.73f; val relZ = -3.66f
                    val ly = 3.25f + (relY * ca - relZ * sa)
                    val lz = (relY * sa + relZ * ca) * ls
                    bX[i] = a.x + lz * tSin[i]
                    bY[i] = a.y + max(0.76f, ly) * ls
                    bZ[i] = a.z + lz * tCos[i]
                    bSpin[i] = armAng * 1.5f
                    bVis[i] = true
                } else if (u < 0.84f) {
                    // Parabolic soaring boulder trajectory from overhead sling release straight into Stone Test Wall bullseye!
                    val ft = ((u - 0.56f) / 0.28f).coerceIn(0f, 1f)
                    val sx = a.x - 0.55f * ls * tSin[i]
                    val sy = a.y + 6.35f * ls
                    val sz = a.z - 0.55f * ls * tCos[i]
                    bX[i] = sx + (a.targetX - sx) * ft
                    bZ[i] = sz + (a.targetZ - sz) * ft
                    bY[i] = sy + (a.targetY - sy) * ft + 4.0f * ft * (1f - ft) * (4.5f * ls)
                    bSpin[i] = ft * 16.5f
                    bVis[i] = true
                } else {
                    bVis[i] = false
                }
            }

            val ls = WorldGeography.OUTER_LANDMARK_SCALE
            if (villagerShadowVbo != 0 && distance < 300f) {
                GLES20.glEnable(GLES20.GL_BLEND)
                GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
                GLES20.glDepthMask(false)
                setIsGround(-6f)
                GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
                GLES20.glUniform4f(uActorAnim, 0f, 0f, 0f, 0f)
                GLES20.glUniform4f(uActorLook, 0f, 0f, 0f, 0f)
                bindMainVboPointers(villagerShadowVbo)
                for (i in 0 until tn) {
                    val a = trebs[i]
                    GLES20.glUniform3f(uActorPos, a.x + 0.3f * ls, a.y + 0.02f, a.z + 0.2f * ls)
                    GLES20.glUniform2f(uActorRot, 4.4f * ls, 0f)
                    GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)
                }
                GLES20.glDepthMask(true)
                GLES20.glDisable(GLES20.GL_BLEND)
            }

            bindMaterial(canvasMat)
            setIsGround(0f)
            GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
            bindMainVboPointers(trebuchetWoodVbo)
            for (i in 0 until tn) {
                val a = trebs[i]
                GLES20.glUniform3f(uActorPos, a.x, a.y, a.z)
                GLES20.glUniform2f(uActorRot, tCos[i] * ls, tSin[i] * ls)
                GLES20.glUniform4f(uActorAnim, armAngArr[i], cwSwingArr[i], recoilArr[i], 24.0f)
                GLES20.glUniform4f(uActorLook, 0f, 0f, 0f, 0f)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, trebuchetWoodCount)
            }
            if (trebuchetMetalVbo != 0 && trebuchetMetalCount > 0) {
                setIsGround(-9f)
                bindMainVboPointers(trebuchetMetalVbo)
                for (i in 0 until tn) {
                    val a = trebs[i]
                    GLES20.glUniform3f(uActorPos, a.x, a.y, a.z)
                    GLES20.glUniform2f(uActorRot, tCos[i] * ls, tSin[i] * ls)
                    GLES20.glUniform4f(uActorAnim, armAngArr[i], cwSwingArr[i], recoilArr[i], 24.0f)
                    GLES20.glUniform4f(uActorLook, 0f, 0f, 0f, 0f)
                    GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, trebuchetMetalCount)
                }
            }
            if (trebuchetBoulderVbo != 0 && trebuchetBoulderCount > 0) {
                setIsGround(0f)
                bindMainVboPointers(trebuchetBoulderVbo)
                for (i in 0 until tn) {
                    if (!bVis[i]) continue
                    GLES20.glUniform3f(uActorPos, bX[i], bY[i], bZ[i])
                    GLES20.glUniform2f(uActorRot, ls, 0f)
                    GLES20.glUniform4f(uActorAnim, bSpin[i], 0f, 0f, 24.0f)
                    GLES20.glUniform4f(uActorLook, 0f, 0f, 0f, 0f)
                    GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, trebuchetBoulderCount)
                }
            }
        }

        // --- B. TEN ULTRA-DETAILED PHOTOREALISTIC HUMAN SIEGE CRAFTSMEN & BLACKSMITHS ---
        val engs = siegeEngineerActors
        if (engs.isEmpty() || siegeEngBodyVbo == 0) return
        val en = engs.size
        ensureActorScratch(en)
        val rightActArr = actF0
        val leftActArr = actF1
        val leanArr = actF2
        val modeArr = actF3
        val breathArr = actF4
        val headYawArr = actF5
        val headPitchArr = actF6
        val kneeDipArr = actF7
        val eCos = actF8; val eSin = actF9

        val lsEng = WorldGeography.OUTER_LANDMARK_SCALE
        for (i in 0 until en) {
            val a = engs[i]
            eCos[i] = cos(a.yaw) * lsEng; eSin[i] = sin(a.yaw) * lsEng
            breathArr[i] = sin(elapsed * 2.15f + a.phase * 1.4f)
            modeArr[i] = 25.0f
            when (a.role) {
                SiegeEngineerRole.HAMMERING -> {
                    // 4-phase realistic forge/carpentry strike: wind-up -> accelerating downstroke -> steel impact bounce -> reset!
                    val cyc = ((elapsed * 0.86f + a.phase) % 1f + 1f) % 1f
                    if (cyc < 0.42f) {
                        val k = smooth01(cyc / 0.42f)
                        rightActArr[i] = lerpF(0.16f, -1.24f, k) // Coiled overhead raise with wrist cock
                        leftActArr[i] = lerpF(0.08f, -0.06f, k)  // Tongs steady workpiece
                        leanArr[i] = lerpF(0.13f, -0.07f, k)     // Open chest on wind-up
                        kneeDipArr[i] = lerpF(0.024f, 0.004f, k)
                        headPitchArr[i] = 0.25f + 0.04f * k
                        headYawArr[i] = sin(elapsed * 0.9f + a.phase) * 0.05f
                    } else if (cyc < 0.56f) {
                        val u = (cyc - 0.42f) / 0.14f
                        val k = u * u // Gravity-assisted accelerating hammer downstroke!
                        rightActArr[i] = lerpF(-1.24f, 0.62f, k)
                        leftActArr[i] = lerpF(-0.06f, 0.12f, k)
                        leanArr[i] = lerpF(-0.07f, 0.27f, k)     // Hip-driven forward power lean
                        kneeDipArr[i] = lerpF(0.004f, 0.072f, k) // Knees drop into the strike!
                        headPitchArr[i] = 0.31f
                        headYawArr[i] = -0.03f
                    } else if (cyc < 0.72f) {
                        val u = (cyc - 0.56f) / 0.16f
                        // Authentic metallic double-tap recoil bounce off anvil/iron bracket!
                        val bounce = sin(u * PI.toFloat() * 2.0f) * (1f - u) * 0.18f
                        rightActArr[i] = lerpF(0.58f, 0.24f, smooth01(u)) - bounce
                        leftActArr[i] = 0.12f - 0.08f * smooth01(u) // Slight billet turn with tongs
                        leanArr[i] = lerpF(0.27f, 0.19f, smooth01(u))
                        kneeDipArr[i] = lerpF(0.072f, 0.044f, smooth01(u))
                        headPitchArr[i] = 0.30f - 0.03f * u
                        headYawArr[i] = -0.03f + 0.05f * u
                    } else {
                        val k = smooth01((cyc - 0.72f) / 0.28f)
                        rightActArr[i] = lerpF(0.24f, 0.16f, k)
                        leftActArr[i] = lerpF(0.04f, 0.08f, k)
                        leanArr[i] = lerpF(0.19f, 0.13f, k)
                        kneeDipArr[i] = lerpF(0.044f, 0.024f, k)
                        headPitchArr[i] = lerpF(0.27f, 0.25f, k)
                        headYawArr[i] = sin(elapsed * 0.9f + a.phase) * 0.07f
                    }
                }
                SiegeEngineerRole.SAWING -> {
                    // Rhythmic linear push-pull timber sawing stroke at the sawhorse bench & battering ram!
                    modeArr[i] = 25.6f
                    val ph = elapsed * 4.85f + a.phase * 2.1f
                    // Asymmetric saw stroke: firm cutting forward push + crisp draw-back
                    val stroke = sin(ph) + 0.18f * sin(ph * 2f)
                    rightActArr[i] = stroke // [-1.15..+1.15] linear push-pull amplitude in shader 25.6!
                    leftActArr[i] = 0.24f + stroke * 0.04f // Left hand bracing heavy oak timber firmly
                    leanArr[i] = 0.22f + stroke * 0.085f   // Torso rocks forward into every cutting stroke
                    kneeDipArr[i] = 0.042f + stroke * 0.022f
                    headPitchArr[i] = 0.34f + stroke * 0.045f // Eyes locked on saw cut line, nodding rhythmically!
                    headYawArr[i] = 0.08f + sin(elapsed * 0.7f + a.phase) * 0.05f
                }
                SiegeEngineerRole.TREBUCHET_CREW -> {
                    // Synced 1:1 with the 5.3s Counterweight Trebuchet firing cycle!
                    val u = (((elapsed + a.phase) % 5.3f) + 5.3f) % 5.3f / 5.3f
                    if (u < 0.36f) {
                        // Phase 1: Heavy two-handed treadwheel winch cranking!
                        val crank = elapsed * 5.6f + a.phase
                        rightActArr[i] = sin(crank) * 0.56f - 0.12f
                        leftActArr[i] = -sin(crank) * 0.48f - 0.06f
                        leanArr[i] = 0.20f + cos(crank) * 0.09f
                        kneeDipArr[i] = 0.045f + abs(sin(crank)) * 0.032f
                        headPitchArr[i] = 0.16f
                        headYawArr[i] = -0.22f
                    } else if (u < 0.46f) {
                        // Phase 2: Step back & raise right arm high in a crisp "FIRE!" release signal!
                        val k = smooth01((u - 0.36f) / 0.10f)
                        rightActArr[i] = lerpF(-0.12f, -1.32f, k)
                        leftActArr[i] = lerpF(-0.06f, 0.28f, k)
                        leanArr[i] = lerpF(0.18f, -0.05f, k)
                        kneeDipArr[i] = lerpF(0.045f, 0.008f, k)
                        headPitchArr[i] = lerpF(0.16f, -0.18f, k)
                        headYawArr[i] = lerpF(-0.22f, -0.06f, k)
                    } else if (u < 0.84f) {
                        // Phase 3: Pitch head UP & pan East tracking the real 3D soaring limestone boulder across the sky!
                        val fl = smooth01((u - 0.46f) / 0.38f)
                        val skyApex = sin(fl * PI.toFloat())
                        rightActArr[i] = lerpF(-1.32f, -0.28f, smooth01((u - 0.46f) / 0.14f))
                        leftActArr[i] = 0.26f
                        leanArr[i] = -0.05f - skyApex * 0.04f
                        kneeDipArr[i] = 0.010f
                        headPitchArr[i] = -0.14f - skyApex * 0.36f // Looks high up into the sky at apex!
                        headYawArr[i] = lerpF(-0.18f, 0.38f, fl)   // Pans smoothly toward Target Impact Wall!
                    } else {
                        // Phase 4: Satisfied impact nod & lean back toward winch for next reload!
                        val k = smooth01((u - 0.84f) / 0.16f)
                        val nod = sin(k * PI.toFloat()) * 0.14f
                        rightActArr[i] = lerpF(-0.28f, -0.10f, k)
                        leftActArr[i] = lerpF(0.26f, -0.04f, k)
                        leanArr[i] = lerpF(-0.05f, 0.16f, k)
                        kneeDipArr[i] = lerpF(0.010f, 0.040f, k)
                        headPitchArr[i] = lerpF(-0.10f, 0.16f, k) + nod
                        headYawArr[i] = lerpF(0.38f, -0.22f, k)
                    }
                }
                SiegeEngineerRole.ARCHITECT_INSPECT -> {
                    // Master Siege Architect: traces parchment blueprints, then lifts chin to inspect the Siege Tower & nods!
                    val cyc = ((elapsed * 0.15f + a.phase) % 1f + 1f) % 1f
                    if (cyc < 0.54f) {
                        val scan = sin(elapsed * 1.55f + a.phase)
                        rightActArr[i] = 0.18f + scan * 0.16f // Hand tracing drafting lines
                        leftActArr[i] = 0.16f
                        leanArr[i] = 0.23f + breathArr[i] * 0.015f
                        kneeDipArr[i] = 0.025f
                        headPitchArr[i] = 0.34f + sin(elapsed * 0.9f) * 0.03f
                        headYawArr[i] = scan * 0.22f
                    } else if (cyc < 0.84f) {
                        val u = (cyc - 0.54f) / 0.30f
                        val lift = sin(u * PI.toFloat()).coerceAtLeast(0f)
                        val nod = sin(u * PI.toFloat() * 4f) * 0.06f * lift
                        rightActArr[i] = lerpF(0.18f, -0.34f, lift) // Thoughtful appraisal gesture
                        leftActArr[i] = lerpF(0.16f, 0.24f, lift)
                        leanArr[i] = lerpF(0.23f, 0.01f, lift)
                        kneeDipArr[i] = lerpF(0.025f, 0.005f, lift)
                        headPitchArr[i] = lerpF(0.34f, -0.15f, lift) + nod // Glances up at Siege Tower & nods!
                        headYawArr[i] = lerpF(0.0f, -0.42f, lift)
                    } else {
                        val k = smooth01((cyc - 0.84f) / 0.16f)
                        rightActArr[i] = lerpF(0.18f, 0.18f, k)
                        leftActArr[i] = 0.16f
                        leanArr[i] = 0.23f
                        kneeDipArr[i] = 0.025f
                        headPitchArr[i] = 0.34f
                        headYawArr[i] = sin(elapsed * 1.2f) * 0.14f
                    }
                }
                SiegeEngineerRole.GATE_WARDEN -> {
                    // Senior Artificer at South Gate: natural relaxed breathing stance, weight-shift & alert scanning!
                    val wave = sin(elapsed * 0.42f + a.phase)
                    rightActArr[i] = 0.34f + breathArr[i] * 0.04f // Hammer resting relaxed at side
                    leftActArr[i] = 0.18f - maxOf(0f, wave - 0.65f) * 1.25f // Occasional calm welcoming hand gesture
                    leanArr[i] = 0.02f + breathArr[i] * 0.015f
                    kneeDipArr[i] = 0.012f + (sin(elapsed * 0.55f + a.phase) * 0.5f + 0.5f) * 0.014f
                    headPitchArr[i] = 0.02f + sin(elapsed * 0.48f + a.phase) * 0.05f
                    headYawArr[i] = sin(elapsed * 0.58f + a.phase) * 0.42f
                }
            }
        }

        if (villagerShadowVbo != 0 && distance < 260f) {
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            GLES20.glDepthMask(false)
            setIsGround(-6f)
            GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
            GLES20.glUniform4f(uActorAnim, 0f, 0f, 0f, 0f)
            GLES20.glUniform4f(uActorLook, 0f, 0f, 0f, 0f)
            bindMainVboPointers(villagerShadowVbo)
            for (i in 0 until en) {
                val a = engs[i]
                GLES20.glUniform3f(uActorPos, a.x + 0.08f, a.y + 0.015f, a.z + 0.06f)
                GLES20.glUniform2f(uActorRot, 1.32f * lsEng, 0f)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)
            }
            GLES20.glDepthMask(true)
            GLES20.glDisable(GLES20.GL_BLEND)
        }

        bindMaterial(canvasMat)
        setIsGround(0f)
        GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
        bindMainVboPointers(siegeEngBodyVbo)
        for (i in 0 until en) {
            val a = engs[i]
            GLES20.glUniform3f(uActorPos, a.x, a.y, a.z)
            GLES20.glUniform2f(uActorRot, eCos[i], eSin[i])
            GLES20.glUniform4f(uActorAnim, rightActArr[i], leftActArr[i], leanArr[i], modeArr[i])
            GLES20.glUniform4f(uActorLook, breathArr[i], headYawArr[i], headPitchArr[i], kneeDipArr[i])
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, siegeEngBodyCount)
        }
        if (siegeEngCoatVbo != 0 && siegeEngCoatCount > 0) {
            bindMainVboPointers(siegeEngCoatVbo)
            for (i in 0 until en) {
                val a = engs[i]
                GLES20.glUniform3f(uActorTint, a.coatR, a.coatG, a.coatB)
                GLES20.glUniform3f(uActorPos, a.x, a.y, a.z)
                GLES20.glUniform2f(uActorRot, eCos[i], eSin[i])
                GLES20.glUniform4f(uActorAnim, rightActArr[i], leftActArr[i], leanArr[i], modeArr[i])
                GLES20.glUniform4f(uActorLook, breathArr[i], headYawArr[i], headPitchArr[i], kneeDipArr[i])
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, siegeEngCoatCount)
            }
        }
        if (siegeEngMetalVbo != 0 && siegeEngMetalCount > 0) {
            setIsGround(-9f)
            GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
            bindMainVboPointers(siegeEngMetalVbo)
            for (i in 0 until en) {
                val a = engs[i]
                GLES20.glUniform3f(uActorPos, a.x, a.y, a.z)
                GLES20.glUniform2f(uActorRot, eCos[i], eSin[i])
                GLES20.glUniform4f(uActorAnim, rightActArr[i], leftActArr[i], leanArr[i], modeArr[i])
                GLES20.glUniform4f(uActorLook, breathArr[i], headYawArr[i], headPitchArr[i], kneeDipArr[i])
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, siegeEngMetalCount)
            }
        }
    }

    private fun renderMarketplaceCrowd(dt: Float, canvasMat: MaterialGl) {
        if (marketCitizenSim.count == 0 || marketCitBodyVbo == 0) return
        val mx = WorldGeography.MARKETPLACE_X
        val mz = WorldGeography.MARKETPLACE_Z
        if (!isSiteWithinRange(mx, mz, 560f)) return
        val my = WorldMarketplaceBuilder.renderedTerrainY(mx, mz)
        if (!worldExpansion.isSphereVisible(mx, my + 2.5f, mz, 34f)) return

        // Step exact locked-village-style stateful human AI & distance-integrated bipedal locomotion!
        marketCitizenSim.step(dt)
        val n = marketCitizenSim.count
        val pxArr = marketCitizenSim.visX
        val pyArr = marketCitizenSim.visY
        val pzArr = marketCitizenSim.visZ
        val cArr = marketCitizenSim.visCosY
        val sArr = marketCitizenSim.visSinY
        val phiArr = marketCitizenSim.visGait
        val walkArr = marketCitizenSim.visWalk
        val gestArr = marketCitizenSim.visGest
        val breathArr = marketCitizenSim.visBreath
        val yawArr = marketCitizenSim.visHeadYaw
        val pitchArr = marketCitizenSim.visHeadPitch
        val bankArr = marketCitizenSim.visBank
        val coatR = marketCitizenSim.visCoatR
        val coatG = marketCitizenSim.visCoatG
        val coatB = marketCitizenSim.visCoatB
        val ls = WorldGeography.OUTER_LANDMARK_SCALE

        // Crisp ground contact shadows beneath every merchant & shopper
        if (villagerShadowVbo != 0 && distance < 260f) {
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            GLES20.glDepthMask(false)
            setIsGround(-6f)
            GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
            GLES20.glUniform4f(uActorAnim, 0f, 0f, 0f, 0f)
            GLES20.glUniform4f(uActorLook, 0f, 0f, 0f, 0f)
            bindMainVboPointers(villagerShadowVbo)
            for (i in 0 until n) {
                GLES20.glUniform3f(uActorPos, pxArr[i] + 0.07f * ls, pyArr[i] + 0.015f * ls, pzArr[i] + 0.05f * ls)
                GLES20.glUniform2f(uActorRot, 1.24f * ls, 0f)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)
            }
            GLES20.glDepthMask(true)
            GLES20.glDisable(GLES20.GL_BLEND)
        }

        // 1. Body pass (skin, face, articulated legs/boots, linen apron & collar)
        bindMaterial(canvasMat)
        setIsGround(0f)
        GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
        bindMainVboPointers(marketCitBodyVbo)
        for (i in 0 until n) {
            GLES20.glUniform3f(uActorPos, pxArr[i], pyArr[i], pzArr[i])
            GLES20.glUniform2f(uActorRot, cArr[i], sArr[i])
            GLES20.glUniform4f(uActorAnim, phiArr[i], walkArr[i], gestArr[i], 26.0f)
            GLES20.glUniform4f(uActorLook, sin(breathArr[i]), yawArr[i], pitchArr[i], bankArr[i])
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, marketCitBodyCount)
        }

        // 2. Colorful tailored Old World coat & beret pass (distinct color per merchant & shopper!)
        if (marketCitCoatVbo != 0 && marketCitCoatCount > 0) {
            bindMainVboPointers(marketCitCoatVbo)
            for (i in 0 until n) {
                GLES20.glUniform3f(uActorTint, coatR[i], coatG[i], coatB[i])
                GLES20.glUniform3f(uActorPos, pxArr[i], pyArr[i], pzArr[i])
                GLES20.glUniform2f(uActorRot, cArr[i], sArr[i])
                GLES20.glUniform4f(uActorAnim, phiArr[i], walkArr[i], gestArr[i], 26.0f)
                GLES20.glUniform4f(uActorLook, sin(breathArr[i]), yawArr[i], pitchArr[i], bankArr[i])
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, marketCitCoatCount)
            }
        }

        // 3. Glossy eyes & gilded brass belt buckle/buttons pass
        if (marketCitMetalVbo != 0 && marketCitMetalCount > 0) {
            setIsGround(-9f)
            GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
            bindMainVboPointers(marketCitMetalVbo)
            for (i in 0 until n) {
                GLES20.glUniform3f(uActorPos, pxArr[i], pyArr[i], pzArr[i])
                GLES20.glUniform2f(uActorRot, cArr[i], sArr[i])
                GLES20.glUniform4f(uActorAnim, phiArr[i], walkArr[i], gestArr[i], 26.0f)
                GLES20.glUniform4f(uActorLook, sin(breathArr[i]), yawArr[i], pitchArr[i], bankArr[i])
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, marketCitMetalCount)
            }
        }
    }

    private fun renderSmelterFoundryCrew(elapsed: Float, canvasMat: MaterialGl) {
        val workers = smelterWorkerActors
        if (workers.isEmpty() || smelterWorkBodyVbo == 0) return
        val sx = WorldGeography.SMELTER_X
        val sz = WorldGeography.SMELTER_Z
        if (!isSiteWithinRange(sx, sz, 520f)) return
        val sy = WorldSmelterBuilder.renderedTerrainY(sx, sz)
        if (!worldExpansion.isSphereVisible(sx, sy + 4.5f, sz, 34f)) return

        val haulerLoopA = smelterHaulerLoopA
        val haulerLoopB = smelterHaulerLoopB

        val n = workers.size
        ensureActorScratch(n)
        val pxArr = actF0; val pyArr = actF1; val pzArr = actF2
        val cArr = actF3; val sArr = actF4
        val aX = actF5; val aY = actF6; val aZ = actF7; val aW = actF8
        val lX = actF9; val lY = actF10; val lZ = actF11; val lW = actF12

        val ls = WorldGeography.OUTER_LANDMARK_SCALE
        for (i in 0 until n) {
            val w = workers[i]
            val breath = sin(elapsed * 2.2f + w.phaseOffset * 1.8f)
            lX[i] = breath
            when (w.role) {
                SmelterWorkerRole.FURNACE_STOKER -> {
                    val wx = sx + w.homeLx * ls
                    val wz = sz + w.homeLz * ls
                    pxArr[i] = wx
                    pyArr[i] = WorldSmelterBuilder.renderedTerrainY(wx, wz) + 0.062f * ls
                    pzArr[i] = wz
                    cArr[i] = cos(w.faceYaw) * ls; sArr[i] = sin(w.faceYaw) * ls
                    // Rhythmic linear push-pull stoking & raking of the molten furnace tap arch!
                    val stoke = sin(elapsed * 3.1f + w.phaseOffset)
                    aX[i] = stoke
                    aY[i] = 0.42f + stoke * 0.16f
                    aZ[i] = 0.08f + stoke * 0.10f
                    aW[i] = 25.6f
                    lY[i] = sin(elapsed * 0.9f + w.phaseOffset) * 0.18f
                    lZ[i] = 0.12f - stoke * 0.06f
                    lW[i] = 0.025f + (stoke * 0.5f + 0.5f) * 0.035f
                }
                SmelterWorkerRole.INGOT_FORGER -> {
                    val wx = sx + w.homeLx * ls
                    val wz = sz + w.homeLz * ls
                    pxArr[i] = wx
                    pyArr[i] = WorldSmelterBuilder.renderedTerrainY(wx, wz) + 0.062f * ls
                    pzArr[i] = wz
                    cArr[i] = cos(w.faceYaw) * ls; sArr[i] = sin(w.faceYaw) * ls
                    // Crisp overhead blacksmith hammer blow onto glowing red-hot ingot on anvil!
                    val cyc = ((elapsed * 1.45f + w.phaseOffset) % 1.0f)
                    val strike = if (cyc < 0.42f) {
                        -1.22f * smoothstepF(0.0f, 0.42f, cyc) // wind-up overhead
                    } else if (cyc < 0.58f) {
                        val t = (cyc - 0.42f) / 0.16f
                        -1.22f + 1.98f * (t * t) // sharp power strike!
                    } else {
                        0.76f * (1f - smoothstepF(0.58f, 1.0f, cyc)) // follow-through rebound
                    }
                    aX[i] = strike
                    aY[i] = 0.56f + sin(elapsed * 1.45f + w.phaseOffset) * 0.08f
                    aZ[i] = 0.14f + maxOf(0f, strike) * 0.18f
                    aW[i] = 25.0f
                    lY[i] = sin(elapsed * 1.2f + w.phaseOffset) * 0.10f
                    lZ[i] = 0.28f + maxOf(0f, strike) * 0.08f
                    lW[i] = 0.02f + maxOf(0f, strike) * 0.055f
                }
                SmelterWorkerRole.YARD_HAULER -> {
                    val loop = if (w.loopIndex == 0) haulerLoopA else haulerLoopB
                    val segCount = loop.size
                    val segDur = 6.4f
                    val totalT = ((elapsed + w.phaseOffset * segDur * 1.2f) % (segCount * segDur))
                    val segIdx = (totalT / segDur).toInt().coerceIn(0, segCount - 1)
                    val segU = (totalT - segIdx * segDur) / segDur
                    val moveU = (segU / 0.80f).coerceIn(0f, 1f)
                    val easedU = moveU * moveU * (3f - 2f * moveU)
                    val p0 = loop[segIdx]
                    val p1 = loop[(segIdx + 1) % segCount]
                    val lx = p0[0] + (p1[0] - p0[0]) * easedU
                    val lz = p0[1] + (p1[1] - p0[1]) * easedU
                    val wx = sx + lx * ls
                    val wz = sz + lz * ls
                    pxArr[i] = wx
                    pyArr[i] = WorldSmelterBuilder.renderedTerrainY(wx, wz) + 0.062f * ls
                    pzArr[i] = wz
                    val moveYaw = kotlin.math.atan2((p1[0] - p0[0]).toDouble(), (p1[1] - p0[1]).toDouble()).toFloat()
                    cArr[i] = cos(moveYaw) * ls; sArr[i] = sin(moveYaw) * ls
                    val walking = if (segU < 0.78f) {
                        smoothstepF(0.0f, 0.08f, segU) * (1f - smoothstepF(0.70f, 0.78f, segU))
                    } else 0f
                    aX[i] = elapsed * 5.4f + w.phaseOffset * 2.5f
                    aY[i] = walking
                    aZ[i] = (1f - walking) * 0.24f * (0.5f + 0.5f * sin(elapsed * 2.4f + w.phaseOffset))
                    aW[i] = 26.0f
                    lY[i] = sin(elapsed * 1.1f + w.phaseOffset) * 0.22f
                    lZ[i] = 0.06f
                    lW[i] = 0f
                }
            }
        }

        // Ground contact shadow blobs
        if (villagerShadowVbo != 0 && distance < 260f) {
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            GLES20.glDepthMask(false)
            setIsGround(-6f)
            GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
            GLES20.glUniform4f(uActorAnim, 0f, 0f, 0f, 0f)
            GLES20.glUniform4f(uActorLook, 0f, 0f, 0f, 0f)
            bindMainVboPointers(villagerShadowVbo)
            for (i in 0 until n) {
                GLES20.glUniform3f(uActorPos, pxArr[i] + 0.07f, pyArr[i] + 0.015f, pzArr[i] + 0.05f)
                GLES20.glUniform2f(uActorRot, 1.30f * ls, 0f)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)
            }
            GLES20.glDepthMask(true)
            GLES20.glDisable(GLES20.GL_BLEND)
        }

        bindMaterial(canvasMat)
        setIsGround(0f)
        GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
        bindMainVboPointers(smelterWorkBodyVbo)
        for (i in 0 until n) {
            GLES20.glUniform3f(uActorPos, pxArr[i], pyArr[i], pzArr[i])
            GLES20.glUniform2f(uActorRot, cArr[i], sArr[i])
            GLES20.glUniform4f(uActorAnim, aX[i], aY[i], aZ[i], aW[i])
            GLES20.glUniform4f(uActorLook, lX[i], lY[i], lZ[i], lW[i])
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, smelterWorkBodyCount)
        }

        if (smelterWorkCoatVbo != 0 && smelterWorkCoatCount > 0) {
            bindMainVboPointers(smelterWorkCoatVbo)
            for (i in 0 until n) {
                val w = workers[i]
                GLES20.glUniform3f(uActorTint, w.shirtR, w.shirtG, w.shirtB)
                GLES20.glUniform3f(uActorPos, pxArr[i], pyArr[i], pzArr[i])
                GLES20.glUniform2f(uActorRot, cArr[i], sArr[i])
                GLES20.glUniform4f(uActorAnim, aX[i], aY[i], aZ[i], aW[i])
                GLES20.glUniform4f(uActorLook, lX[i], lY[i], lZ[i], lW[i])
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, smelterWorkCoatCount)
            }
        }

        if (smelterWorkMetalVbo != 0 && smelterWorkMetalCount > 0) {
            setIsGround(-9f)
            GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
            bindMainVboPointers(smelterWorkMetalVbo)
            for (i in 0 until n) {
                GLES20.glUniform3f(uActorPos, pxArr[i], pyArr[i], pzArr[i])
                GLES20.glUniform2f(uActorRot, cArr[i], sArr[i])
                GLES20.glUniform4f(uActorAnim, aX[i], aY[i], aZ[i], aW[i])
                GLES20.glUniform4f(uActorLook, lX[i], lY[i], lZ[i], lW[i])
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, smelterWorkMetalCount)
            }
        }
    }

    /** Renders 6 straw-hatted 1.72m Orchard Pickers sorting fruit & strolling sunlit orchard aisles! */
    private fun renderOrchardPickers(elapsed: Float, canvasMat: MaterialGl) {
        val pickers = orchardPickerActors
        if (pickers.isEmpty() || orchardPickBodyVbo == 0) return
        val ox = WorldGeography.ORCHARD_X
        val oz = WorldGeography.ORCHARD_Z
        if (!isSiteWithinRange(ox, oz, 520f)) return
        val oy = WorldOrchardBuilder.renderedTerrainY(ox, oz)
        if (!worldExpansion.isSphereVisible(ox, oy + 2.5f, oz, 34f)) return

        val groveLoopA = orchardGroveLoopA
        val groveLoopB = orchardGroveLoopB

        val n = pickers.size
        ensureActorScratch(n)
        val pxArr = actF0; val pyArr = actF1; val pzArr = actF2
        val cArr = actF3; val sArr = actF4
        val phiArr = actF5; val walkArr = actF6; val gestArr = actF7
        val breathArr = actF8; val yawArr = actF9; val pitchArr = actF10

        val ls = WorldGeography.OUTER_LANDMARK_SCALE
        for (i in 0 until n) {
            val p = pickers[i]
            breathArr[i] = sin(elapsed * 2.0f + p.phaseOffset * 1.9f)
            if (p.role == OrchardPickerRole.HARVEST_PICKER) {
                val wx = ox + p.homeLx * ls
                val wz = oz + p.homeLz * ls
                pxArr[i] = wx
                pyArr[i] = WorldOrchardBuilder.renderedTerrainY(wx, wz) + 0.056f * ls
                pzArr[i] = wz
                val lookSweep = sin(elapsed * 0.78f + p.phaseOffset * 1.7f)
                val yaw = p.faceYaw + lookSweep * 0.14f
                cArr[i] = cos(yaw) * ls; sArr[i] = sin(yaw) * ls
                phiArr[i] = 0f
                walkArr[i] = 0f
                val pickGate = smoothstepF(0.10f, 0.80f, sin(elapsed * 0.65f + p.phaseOffset * 1.6f) * 0.5f + 0.5f)
                gestArr[i] = 0.25f + pickGate * (0.55f + 0.22f * sin(elapsed * 3.1f + p.phaseOffset))
                yawArr[i] = lookSweep * 0.30f
                pitchArr[i] = -0.10f + 0.12f * sin(elapsed * 1.3f + p.phaseOffset)
            } else {
                val loop = if (p.loopIndex == 0) groveLoopA else groveLoopB
                val segCount = loop.size
                val segDur = 6.6f
                val totalT = ((elapsed + p.phaseOffset * segDur * 1.25f) % (segCount * segDur))
                val segIdx = (totalT / segDur).toInt().coerceIn(0, segCount - 1)
                val segU = (totalT - segIdx * segDur) / segDur
                val moveU = (segU / 0.78f).coerceIn(0f, 1f)
                val easedU = moveU * moveU * (3f - 2f * moveU)
                val p0 = loop[segIdx]
                val p1 = loop[(segIdx + 1) % segCount]
                val lx = p0[0] + (p1[0] - p0[0]) * easedU
                val lz = p0[1] + (p1[1] - p0[1]) * easedU
                val wx = ox + lx * ls
                val wz = oz + lz * ls
                pxArr[i] = wx
                pyArr[i] = WorldOrchardBuilder.renderedTerrainY(wx, wz) + 0.056f * ls
                pzArr[i] = wz
                val moveYaw = kotlin.math.atan2((p1[0] - p0[0]).toDouble(), (p1[1] - p0[1]).toDouble()).toFloat()
                cArr[i] = cos(moveYaw) * ls; sArr[i] = sin(moveYaw) * ls
                val walking = if (segU < 0.76f) {
                    smoothstepF(0.0f, 0.08f, segU) * (1f - smoothstepF(0.68f, 0.76f, segU))
                } else 0f
                phiArr[i] = elapsed * 5.2f + p.phaseOffset * 2.8f
                walkArr[i] = walking
                gestArr[i] = (1f - walking) * (0.35f + 0.25f * sin(elapsed * 2.4f + p.phaseOffset))
                yawArr[i] = sin(elapsed * 1.05f + p.phaseOffset * 2.1f) * (0.18f + 0.22f * (1f - walking))
                pitchArr[i] = -0.04f * (1f - walking)
            }
        }

        // Ground contact shadows beneath every orchard picker
        if (villagerShadowVbo != 0 && distance < 260f) {
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            GLES20.glDepthMask(false)
            setIsGround(-6f)
            GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
            GLES20.glUniform4f(uActorAnim, 0f, 0f, 0f, 0f)
            GLES20.glUniform4f(uActorLook, 0f, 0f, 0f, 0f)
            bindMainVboPointers(villagerShadowVbo)
            for (i in 0 until n) {
                GLES20.glUniform3f(uActorPos, pxArr[i] + 0.07f, pyArr[i] + 0.015f, pzArr[i] + 0.05f)
                GLES20.glUniform2f(uActorRot, 1.24f * ls, 0f)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)
            }
            GLES20.glDepthMask(true)
            GLES20.glDisable(GLES20.GL_BLEND)
        }

        bindMaterial(canvasMat)
        setIsGround(0f)
        GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
        bindMainVboPointers(orchardPickBodyVbo)
        for (i in 0 until n) {
            GLES20.glUniform3f(uActorPos, pxArr[i], pyArr[i], pzArr[i])
            GLES20.glUniform2f(uActorRot, cArr[i], sArr[i])
            GLES20.glUniform4f(uActorAnim, phiArr[i], walkArr[i], gestArr[i], 26.0f)
            GLES20.glUniform4f(uActorLook, breathArr[i], yawArr[i], pitchArr[i], 0f)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, orchardPickBodyCount)
        }

        if (orchardPickCoatVbo != 0 && orchardPickCoatCount > 0) {
            bindMainVboPointers(orchardPickCoatVbo)
            for (i in 0 until n) {
                val p = pickers[i]
                GLES20.glUniform3f(uActorTint, p.shirtR, p.shirtG, p.shirtB)
                GLES20.glUniform3f(uActorPos, pxArr[i], pyArr[i], pzArr[i])
                GLES20.glUniform2f(uActorRot, cArr[i], sArr[i])
                GLES20.glUniform4f(uActorAnim, phiArr[i], walkArr[i], gestArr[i], 26.0f)
                GLES20.glUniform4f(uActorLook, breathArr[i], yawArr[i], pitchArr[i], 0f)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, orchardPickCoatCount)
            }
        }

        if (orchardPickMetalVbo != 0 && orchardPickMetalCount > 0) {
            setIsGround(-9f)
            GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
            bindMainVboPointers(orchardPickMetalVbo)
            for (i in 0 until n) {
                GLES20.glUniform3f(uActorPos, pxArr[i], pyArr[i], pzArr[i])
                GLES20.glUniform2f(uActorRot, cArr[i], sArr[i])
                GLES20.glUniform4f(uActorAnim, phiArr[i], walkArr[i], gestArr[i], 26.0f)
                GLES20.glUniform4f(uActorLook, breathArr[i], yawArr[i], pitchArr[i], 0f)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, orchardPickMetalCount)
            }
        }
    }

    /** Renders the real-time spinning Giant 16-Paddle Oak Waterwheel & 6 animated Sawmill Sawyers/Lumberjacks! */
    private fun renderSawmillCrewAndWheel(elapsed: Float, canvasMat: MaterialGl) {
        val sx = WorldGeography.SAWMILL_X
        val sz = WorldGeography.SAWMILL_Z
        if (!isSiteWithinRange(sx, sz, 620f)) return
        val sy = WorldSawmillBuilder.renderedTerrainY(sx, sz)
        if (!worldExpansion.isSphereVisible(sx, sy + 3.5f, sz, 34f)) return

        val ls = WorldGeography.OUTER_LANDMARK_SCALE
        // --- A. REAL-TIME SPINNING GIANT 16-PADDLE OAK WATERWHEEL (MAIN_VS mode 24.0, bone 1 pivot @ y=3.25) ---
        if (sawmillWheelWoodVbo != 0 && sawmillWheelWoodCount > 0) {
            val wx = sx + WorldSawmillBuilder.WHEEL_LOCAL_X * ls
            val wz = sz + WorldSawmillBuilder.WHEEL_LOCAL_Z * ls
            val wy = WorldSawmillBuilder.renderedTerrainY(wx, wz) + WorldSawmillBuilder.WHEEL_HUB_Y_OFFSET * ls
            val wheelAngle = -elapsed * 1.15f

            bindMaterial(canvasMat)
            setIsGround(0f)
            GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
            GLES20.glUniform3f(uActorPos, wx, wy - 3.25f * ls, wz)
            GLES20.glUniform2f(uActorRot, ls, 0f)
            GLES20.glUniform4f(uActorAnim, wheelAngle, 0f, 0f, 24.0f)
            GLES20.glUniform4f(uActorLook, 0f, 0f, 0f, 0f)
            bindMainVboPointers(sawmillWheelWoodVbo)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, sawmillWheelWoodCount)

            if (sawmillWheelMetalVbo != 0 && sawmillWheelMetalCount > 0) {
                setIsGround(-9f)
                bindMainVboPointers(sawmillWheelMetalVbo)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, sawmillWheelMetalCount)
            }
        }

        // --- B. 6 ANIMATED SAWYERS, LOG CHOPPERS & LUMBERYARD HAULERS ---
        val workers = sawmillWorkerActors
        if (workers.isEmpty() || sawmillWorkBodyVbo == 0) return

        val haulerLoopA = sawmillHaulerLoopA
        val haulerLoopB = sawmillHaulerLoopB

        val n = workers.size
        ensureActorScratch(n)
        val pxArr = actF0; val pyArr = actF1; val pzArr = actF2
        val cArr = actF3; val sArr = actF4
        val aX = actF5; val aY = actF6; val aZ = actF7; val aW = actF8
        val lX = actF9; val lY = actF10; val lZ = actF11; val lW = actF12

        for (i in 0 until n) {
            val w = workers[i]
            lX[i] = sin(elapsed * 2.1f + w.phaseOffset * 1.7f)
            when (w.role) {
                SawmillWorkerRole.CROSSCUT_SAWYER -> {
                    val wx = sx + w.homeLx * ls
                    val wz = sz + w.homeLz * ls
                    pxArr[i] = wx
                    pyArr[i] = WorldSawmillBuilder.renderedTerrainY(wx, wz) + 0.062f * ls
                    pzArr[i] = wz
                    cArr[i] = cos(w.faceYaw) * ls; sArr[i] = sin(w.faceYaw) * ls
                    // Rhythmic linear back-and-forth crosscut sawing over the pine log on the sawhorse!
                    val saw = sin(elapsed * 4.2f + w.phaseOffset)
                    aX[i] = saw
                    aY[i] = 0.45f + saw * 0.14f
                    aZ[i] = 0.10f + saw * 0.12f
                    aW[i] = 25.6f
                    lY[i] = sin(elapsed * 1.0f + w.phaseOffset) * 0.14f
                    lZ[i] = 0.18f - saw * 0.05f
                    lW[i] = 0.025f + (saw * 0.5f + 0.5f) * 0.032f
                }
                SawmillWorkerRole.LOG_CHOPPER -> {
                    val wx = sx + w.homeLx * ls
                    val wz = sz + w.homeLz * ls
                    pxArr[i] = wx
                    pyArr[i] = WorldSawmillBuilder.renderedTerrainY(wx, wz) + 0.062f * ls
                    pzArr[i] = wz
                    cArr[i] = cos(w.faceYaw) * ls; sArr[i] = sin(w.faceYaw) * ls
                    // Crisp overhead woodsman hatchet swing trimming bark & splitting timber!
                    val cyc = ((elapsed * 1.38f + w.phaseOffset) % 1.0f)
                    val chop = if (cyc < 0.44f) {
                        -1.18f * smoothstepF(0.0f, 0.44f, cyc)
                    } else if (cyc < 0.60f) {
                        val t = (cyc - 0.44f) / 0.16f
                        -1.18f + 1.94f * (t * t)
                    } else {
                        0.76f * (1f - smoothstepF(0.60f, 1.0f, cyc))
                    }
                    aX[i] = chop
                    aY[i] = 0.52f + sin(elapsed * 1.38f + w.phaseOffset) * 0.08f
                    aZ[i] = 0.14f + maxOf(0f, chop) * 0.18f
                    aW[i] = 25.0f
                    lY[i] = sin(elapsed * 1.15f + w.phaseOffset) * 0.12f
                    lZ[i] = 0.24f + maxOf(0f, chop) * 0.08f
                    lW[i] = 0.02f + maxOf(0f, chop) * 0.050f
                }
                SawmillWorkerRole.LUMBER_HAULER -> {
                    val loop = if (w.loopIndex == 0) haulerLoopA else haulerLoopB
                    val segCount = loop.size
                    val segDur = 6.5f
                    val totalT = ((elapsed + w.phaseOffset * segDur * 1.2f) % (segCount * segDur))
                    val segIdx = (totalT / segDur).toInt().coerceIn(0, segCount - 1)
                    val segU = (totalT - segIdx * segDur) / segDur
                    val moveU = (segU / 0.80f).coerceIn(0f, 1f)
                    val easedU = moveU * moveU * (3f - 2f * moveU)
                    val p0 = loop[segIdx]
                    val p1 = loop[(segIdx + 1) % segCount]
                    val lx = p0[0] + (p1[0] - p0[0]) * easedU
                    val lz = p0[1] + (p1[1] - p0[1]) * easedU
                    val wx = sx + lx * ls
                    val wz = sz + lz * ls
                    pxArr[i] = wx
                    pyArr[i] = WorldSawmillBuilder.renderedTerrainY(wx, wz) + 0.062f * ls
                    pzArr[i] = wz
                    val moveYaw = kotlin.math.atan2((p1[0] - p0[0]).toDouble(), (p1[1] - p0[1]).toDouble()).toFloat()
                    cArr[i] = cos(moveYaw) * ls; sArr[i] = sin(moveYaw) * ls
                    val walking = if (segU < 0.78f) {
                        smoothstepF(0.0f, 0.08f, segU) * (1f - smoothstepF(0.70f, 0.78f, segU))
                    } else 0f
                    aX[i] = elapsed * 5.4f + w.phaseOffset * 2.5f
                    aY[i] = walking
                    aZ[i] = (1f - walking) * 0.22f * (0.5f + 0.5f * sin(elapsed * 2.2f + w.phaseOffset))
                    aW[i] = 26.0f
                    lY[i] = sin(elapsed * 1.05f + w.phaseOffset) * 0.20f
                    lZ[i] = 0.05f
                    lW[i] = 0f
                }
            }
        }

        // Ground contact shadows beneath every sawmill worker
        if (villagerShadowVbo != 0 && distance < 260f) {
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            GLES20.glDepthMask(false)
            setIsGround(-6f)
            GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
            GLES20.glUniform4f(uActorAnim, 0f, 0f, 0f, 0f)
            GLES20.glUniform4f(uActorLook, 0f, 0f, 0f, 0f)
            bindMainVboPointers(villagerShadowVbo)
            for (i in 0 until n) {
                GLES20.glUniform3f(uActorPos, pxArr[i] + 0.07f, pyArr[i] + 0.015f, pzArr[i] + 0.05f)
                GLES20.glUniform2f(uActorRot, 1.30f * ls, 0f)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)
            }
            GLES20.glDepthMask(true)
            GLES20.glDisable(GLES20.GL_BLEND)
        }

        bindMaterial(canvasMat)
        setIsGround(0f)
        GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
        bindMainVboPointers(sawmillWorkBodyVbo)
        for (i in 0 until n) {
            GLES20.glUniform3f(uActorPos, pxArr[i], pyArr[i], pzArr[i])
            GLES20.glUniform2f(uActorRot, cArr[i], sArr[i])
            GLES20.glUniform4f(uActorAnim, aX[i], aY[i], aZ[i], aW[i])
            GLES20.glUniform4f(uActorLook, lX[i], lY[i], lZ[i], lW[i])
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, sawmillWorkBodyCount)
        }

        if (sawmillWorkCoatVbo != 0 && sawmillWorkCoatCount > 0) {
            bindMainVboPointers(sawmillWorkCoatVbo)
            for (i in 0 until n) {
                val w = workers[i]
                GLES20.glUniform3f(uActorTint, w.shirtR, w.shirtG, w.shirtB)
                GLES20.glUniform3f(uActorPos, pxArr[i], pyArr[i], pzArr[i])
                GLES20.glUniform2f(uActorRot, cArr[i], sArr[i])
                GLES20.glUniform4f(uActorAnim, aX[i], aY[i], aZ[i], aW[i])
                GLES20.glUniform4f(uActorLook, lX[i], lY[i], lZ[i], lW[i])
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, sawmillWorkCoatCount)
            }
        }

        if (sawmillWorkMetalVbo != 0 && sawmillWorkMetalCount > 0) {
            setIsGround(-9f)
            GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
            bindMainVboPointers(sawmillWorkMetalVbo)
            for (i in 0 until n) {
                GLES20.glUniform3f(uActorPos, pxArr[i], pyArr[i], pzArr[i])
                GLES20.glUniform2f(uActorRot, cArr[i], sArr[i])
                GLES20.glUniform4f(uActorAnim, aX[i], aY[i], aZ[i], aW[i])
                GLES20.glUniform4f(uActorLook, lX[i], lY[i], lZ[i], lW[i])
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, sawmillWorkMetalCount)
            }
        }
    }

    /** Renders 6 animated physicians & herbalist nurses across the Anno Medical Clinic courtyard. */
    private fun renderClinicStaff(elapsed: Float, canvasMat: MaterialGl) {
        val staff = clinicStaffActors
        if (staff.isEmpty() || clinicStaffBodyVbo == 0 || clinicStaffBodyCount == 0) return
        val cx = WorldGeography.CLINIC_X
        val cz = WorldGeography.CLINIC_Z
        if (!isSiteWithinRange(cx, cz, 520f)) return
        val cy = WorldClinicBuilder.renderedTerrainY(cx, cz)
        if (!worldExpansion.isSphereVisible(cx, cy + 4f, cz, 36f)) return

        val ls = WorldGeography.OUTER_LANDMARK_SCALE
        val patrolLoopA = clinicPatrolLoopA
        val patrolLoopB = clinicPatrolLoopB

        val n = staff.size
        ensureActorScratch(n)
        val pxArr = actF0; val pyArr = actF1; val pzArr = actF2
        val cArr = actF3; val sArr = actF4
        val aX = actF5; val aY = actF6; val aZ = actF7; val aW = actF8
        val lX = actF9; val lY = actF10; val lZ = actF11; val lW = actF12

        for (i in 0 until n) {
            val s = staff[i]
            lX[i] = sin(elapsed * 1.9f + s.phaseOffset * 1.6f)
            when (s.role) {
                ClinicStaffRole.TRIAGE_DOCTOR, ClinicStaffRole.HERBALIST_NURSE -> {
                    val wx = cx + s.homeLx * ls
                    val wz = cz + s.homeLz * ls
                    pxArr[i] = wx
                    pyArr[i] = WorldClinicBuilder.renderedTerrainY(wx, wz) + 0.062f * ls
                    pzArr[i] = wz
                    cArr[i] = cos(s.faceYaw) * ls; sArr[i] = sin(s.faceYaw) * ls
                    val tend = sin(elapsed * 2.4f + s.phaseOffset)
                    aX[i] = tend * 0.55f
                    aY[i] = 0.36f + tend * 0.12f
                    aZ[i] = 0.08f + tend * 0.08f
                    aW[i] = 25.6f
                    lY[i] = sin(elapsed * 0.9f + s.phaseOffset) * 0.22f
                    lZ[i] = 0.22f - tend * 0.05f
                    lW[i] = 0.015f + (tend * 0.5f + 0.5f) * 0.020f
                }
                ClinicStaffRole.PATROL_PHYSICIAN -> {
                    val loop = if (s.loopIndex == 0) patrolLoopA else patrolLoopB
                    val segCount = loop.size
                    val segDur = 7.2f
                    val totalT = ((elapsed + s.phaseOffset * segDur * 1.15f) % (segCount * segDur))
                    val segIdx = (totalT / segDur).toInt().coerceIn(0, segCount - 1)
                    val segU = (totalT - segIdx * segDur) / segDur
                    val moveU = (segU / 0.78f).coerceIn(0f, 1f)
                    val easedU = moveU * moveU * (3f - 2f * moveU)
                    val p0 = loop[segIdx]
                    val p1 = loop[(segIdx + 1) % segCount]
                    val lx = p0[0] + (p1[0] - p0[0]) * easedU
                    val lz = p0[1] + (p1[1] - p0[1]) * easedU
                    val wx = cx + lx * ls
                    val wz = cz + lz * ls
                    pxArr[i] = wx
                    pyArr[i] = WorldClinicBuilder.renderedTerrainY(wx, wz) + 0.062f * ls
                    pzArr[i] = wz
                    val moveYaw = kotlin.math.atan2((p1[0] - p0[0]).toDouble(), (p1[1] - p0[1]).toDouble()).toFloat()
                    cArr[i] = cos(moveYaw) * ls; sArr[i] = sin(moveYaw) * ls
                    val walking = if (segU < 0.76f) {
                        smoothstepF(0.0f, 0.08f, segU) * (1f - smoothstepF(0.68f, 0.76f, segU))
                    } else 0f
                    aX[i] = elapsed * 4.9f + s.phaseOffset * 2.1f
                    aY[i] = walking
                    aZ[i] = (1f - walking) * 0.18f * (0.5f + 0.5f * sin(elapsed * 2.0f + s.phaseOffset))
                    aW[i] = 26.0f
                    lY[i] = sin(elapsed * 0.95f + s.phaseOffset) * 0.24f
                    lZ[i] = 0.04f
                    lW[i] = 0f
                }
            }
        }

        if (villagerShadowVbo != 0 && distance < 260f) {
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            GLES20.glDepthMask(false)
            setIsGround(-6f)
            GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
            GLES20.glUniform4f(uActorAnim, 0f, 0f, 0f, 0f)
            GLES20.glUniform4f(uActorLook, 0f, 0f, 0f, 0f)
            bindMainVboPointers(villagerShadowVbo)
            for (i in 0 until n) {
                GLES20.glUniform3f(uActorPos, pxArr[i] + 0.07f, pyArr[i] + 0.015f, pzArr[i] + 0.05f)
                GLES20.glUniform2f(uActorRot, 1.30f * ls, 0f)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)
            }
            GLES20.glDepthMask(true)
            GLES20.glDisable(GLES20.GL_BLEND)
        }

        bindMaterial(canvasMat)
        setIsGround(0f)
        GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
        bindMainVboPointers(clinicStaffBodyVbo)
        for (i in 0 until n) {
            GLES20.glUniform3f(uActorPos, pxArr[i], pyArr[i], pzArr[i])
            GLES20.glUniform2f(uActorRot, cArr[i], sArr[i])
            GLES20.glUniform4f(uActorAnim, aX[i], aY[i], aZ[i], aW[i])
            GLES20.glUniform4f(uActorLook, lX[i], lY[i], lZ[i], lW[i])
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, clinicStaffBodyCount)
        }

        if (clinicStaffCoatVbo != 0 && clinicStaffCoatCount > 0) {
            bindMainVboPointers(clinicStaffCoatVbo)
            for (i in 0 until n) {
                val s = staff[i]
                GLES20.glUniform3f(uActorTint, s.coatR, s.coatG, s.coatB)
                GLES20.glUniform3f(uActorPos, pxArr[i], pyArr[i], pzArr[i])
                GLES20.glUniform2f(uActorRot, cArr[i], sArr[i])
                GLES20.glUniform4f(uActorAnim, aX[i], aY[i], aZ[i], aW[i])
                GLES20.glUniform4f(uActorLook, lX[i], lY[i], lZ[i], lW[i])
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, clinicStaffCoatCount)
            }
        }

        if (clinicStaffMetalVbo != 0 && clinicStaffMetalCount > 0) {
            setIsGround(-9f)
            GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
            bindMainVboPointers(clinicStaffMetalVbo)
            for (i in 0 until n) {
                GLES20.glUniform3f(uActorPos, pxArr[i], pyArr[i], pzArr[i])
                GLES20.glUniform2f(uActorRot, cArr[i], sArr[i])
                GLES20.glUniform4f(uActorAnim, aX[i], aY[i], aZ[i], aW[i])
                GLES20.glUniform4f(uActorLook, lX[i], lY[i], lZ[i], lW[i])
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, clinicStaffMetalCount)
            }
        }
    }

    /** Renders 10 animated porters, crate loaders & tally clerks across the Small, Medium & Large Warehouses. */
    private fun renderWarehouseCrew(elapsed: Float, canvasMat: MaterialGl) {
        val workers = warehouseWorkerActors
        if (workers.isEmpty() || warehouseWorkBodyVbo == 0 || warehouseWorkBodyCount == 0) return
        if (!isSiteWithinRange(194f, 80f, 560f)) return
        val hubY = WorldWarehouseBuilder.renderedTerrainY(194f, 80f)
        if (!worldExpansion.isSphereVisible(194f, hubY + 6f, 80f, 72f)) return

        val ls = WorldGeography.OUTER_LANDMARK_SCALE
        val loopSmall = whLoopSmall
        val loopMedium = whLoopMedium
        val loopLargeW = whLoopLargeW
        val loopLargeE = whLoopLargeE

        val n = workers.size
        ensureActorScratch(n)
        val pxArr = actF0; val pyArr = actF1; val pzArr = actF2
        val cArr = actF3; val sArr = actF4
        val aX = actF5; val aY = actF6; val aZ = actF7; val aW = actF8
        val lX = actF9; val lY = actF10; val lZ = actF11; val lW = actF12

        for (i in 0 until n) {
            val w = workers[i]
            val ox = when (w.tier) {
                WarehouseTier.SMALL -> WorldGeography.SMALL_WAREHOUSE_X
                WarehouseTier.MEDIUM -> WorldGeography.MEDIUM_WAREHOUSE_X
                WarehouseTier.LARGE -> WorldGeography.LARGE_WAREHOUSE_X
            }
            val oz = when (w.tier) {
                WarehouseTier.SMALL -> WorldGeography.SMALL_WAREHOUSE_Z
                WarehouseTier.MEDIUM -> WorldGeography.MEDIUM_WAREHOUSE_Z
                WarehouseTier.LARGE -> WorldGeography.LARGE_WAREHOUSE_Z
            }
            lX[i] = sin(elapsed * 2.0f + w.phaseOffset * 1.5f)
            when (w.role) {
                WarehouseWorkerRole.TALLY_CLERK -> {
                    val wx = ox + w.homeLx * ls
                    val wz = oz + w.homeLz * ls
                    pxArr[i] = wx
                    pyArr[i] = WorldWarehouseBuilder.renderedTerrainY(wx, wz) + 0.062f * ls
                    pzArr[i] = wz
                    cArr[i] = cos(w.faceYaw) * ls; sArr[i] = sin(w.faceYaw) * ls
                    val check = sin(elapsed * 2.2f + w.phaseOffset)
                    aX[i] = check * 0.45f
                    aY[i] = 0.34f + check * 0.10f
                    aZ[i] = 0.06f + check * 0.06f
                    aW[i] = 25.6f
                    lY[i] = sin(elapsed * 0.85f + w.phaseOffset) * 0.28f
                    lZ[i] = 0.18f - check * 0.06f
                    lW[i] = 0.015f
                }
                WarehouseWorkerRole.CRATE_LOADER -> {
                    val wx = ox + w.homeLx * ls
                    val wz = oz + w.homeLz * ls
                    pxArr[i] = wx
                    pyArr[i] = WorldWarehouseBuilder.renderedTerrainY(wx, wz) + 0.062f * ls
                    pzArr[i] = wz
                    cArr[i] = cos(w.faceYaw) * ls; sArr[i] = sin(w.faceYaw) * ls
                    val heave = sin(elapsed * 3.1f + w.phaseOffset)
                    aX[i] = heave * 0.88f
                    aY[i] = 0.48f + heave * 0.16f
                    aZ[i] = 0.12f + heave * 0.12f
                    aW[i] = 25.6f
                    lY[i] = sin(elapsed * 1.05f + w.phaseOffset) * 0.16f
                    lZ[i] = 0.20f - heave * 0.06f
                    lW[i] = 0.025f + (heave * 0.5f + 0.5f) * 0.030f
                }
                WarehouseWorkerRole.CARGO_HAULER -> {
                    val loop = when (w.loopIndex) {
                        0 -> loopSmall
                        1 -> loopMedium
                        2 -> loopLargeW
                        else -> loopLargeE
                    }
                    val segCount = loop.size
                    val segDur = 6.2f
                    val totalT = ((elapsed + w.phaseOffset * segDur * 1.25f) % (segCount * segDur))
                    val segIdx = (totalT / segDur).toInt().coerceIn(0, segCount - 1)
                    val segU = (totalT - segIdx * segDur) / segDur
                    val moveU = (segU / 0.80f).coerceIn(0f, 1f)
                    val easedU = moveU * moveU * (3f - 2f * moveU)
                    val p0 = loop[segIdx]
                    val p1 = loop[(segIdx + 1) % segCount]
                    val lx = p0[0] + (p1[0] - p0[0]) * easedU
                    val lz = p0[1] + (p1[1] - p0[1]) * easedU
                    val wx = ox + lx * ls
                    val wz = oz + lz * ls
                    pxArr[i] = wx
                    pyArr[i] = WorldWarehouseBuilder.renderedTerrainY(wx, wz) + 0.062f * ls
                    pzArr[i] = wz
                    val moveYaw = kotlin.math.atan2((p1[0] - p0[0]).toDouble(), (p1[1] - p0[1]).toDouble()).toFloat()
                    cArr[i] = cos(moveYaw) * ls; sArr[i] = sin(moveYaw) * ls
                    val walking = if (segU < 0.78f) {
                        smoothstepF(0.0f, 0.08f, segU) * (1f - smoothstepF(0.70f, 0.78f, segU))
                    } else 0f
                    aX[i] = elapsed * 5.3f + w.phaseOffset * 2.4f
                    aY[i] = walking
                    aZ[i] = (1f - walking) * 0.22f * (0.5f + 0.5f * sin(elapsed * 2.1f + w.phaseOffset))
                    aW[i] = 26.0f
                    lY[i] = sin(elapsed * 1.0f + w.phaseOffset) * 0.20f
                    lZ[i] = 0.05f
                    lW[i] = 0f
                }
            }
        }

        if (villagerShadowVbo != 0 && distance < 260f) {
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            GLES20.glDepthMask(false)
            setIsGround(-6f)
            GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
            GLES20.glUniform4f(uActorAnim, 0f, 0f, 0f, 0f)
            GLES20.glUniform4f(uActorLook, 0f, 0f, 0f, 0f)
            bindMainVboPointers(villagerShadowVbo)
            for (i in 0 until n) {
                GLES20.glUniform3f(uActorPos, pxArr[i] + 0.07f, pyArr[i] + 0.015f, pzArr[i] + 0.05f)
                GLES20.glUniform2f(uActorRot, 1.30f * ls, 0f)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)
            }
            GLES20.glDepthMask(true)
            GLES20.glDisable(GLES20.GL_BLEND)
        }

        bindMaterial(canvasMat)
        setIsGround(0f)
        GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
        bindMainVboPointers(warehouseWorkBodyVbo)
        for (i in 0 until n) {
            GLES20.glUniform3f(uActorPos, pxArr[i], pyArr[i], pzArr[i])
            GLES20.glUniform2f(uActorRot, cArr[i], sArr[i])
            GLES20.glUniform4f(uActorAnim, aX[i], aY[i], aZ[i], aW[i])
            GLES20.glUniform4f(uActorLook, lX[i], lY[i], lZ[i], lW[i])
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, warehouseWorkBodyCount)
        }

        if (warehouseWorkCoatVbo != 0 && warehouseWorkCoatCount > 0) {
            bindMainVboPointers(warehouseWorkCoatVbo)
            for (i in 0 until n) {
                val w = workers[i]
                GLES20.glUniform3f(uActorTint, w.shirtR, w.shirtG, w.shirtB)
                GLES20.glUniform3f(uActorPos, pxArr[i], pyArr[i], pzArr[i])
                GLES20.glUniform2f(uActorRot, cArr[i], sArr[i])
                GLES20.glUniform4f(uActorAnim, aX[i], aY[i], aZ[i], aW[i])
                GLES20.glUniform4f(uActorLook, lX[i], lY[i], lZ[i], lW[i])
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, warehouseWorkCoatCount)
            }
        }

        if (warehouseWorkMetalVbo != 0 && warehouseWorkMetalCount > 0) {
            setIsGround(-9f)
            GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
            bindMainVboPointers(warehouseWorkMetalVbo)
            for (i in 0 until n) {
                GLES20.glUniform3f(uActorPos, pxArr[i], pyArr[i], pzArr[i])
                GLES20.glUniform2f(uActorRot, cArr[i], sArr[i])
                GLES20.glUniform4f(uActorAnim, aX[i], aY[i], aZ[i], aW[i])
                GLES20.glUniform4f(uActorLook, lX[i], lY[i], lZ[i], lW[i])
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, warehouseWorkMetalCount)
            }
        }
    }

    /** Renders 8 animated chief factor, customs clerks & trade porters along the Trading Post Kontor quay & piers. */
    private fun renderTradingPostCrew(elapsed: Float, canvasMat: MaterialGl) {
        val workers = tradingPostWorkerActors
        if (workers.isEmpty() || tradingPostWorkBodyVbo == 0 || tradingPostWorkBodyCount == 0) return
        val pose = WorldGeography.tradingPostSite
        if (!isSiteWithinRange(pose.centerX, pose.centerZ, 560f)) return
        if (!worldExpansion.isSphereVisible(pose.centerX, pose.quayY + 6f, pose.centerZ, 54f)) return

        val ls = WorldGeography.OUTER_LANDMARK_SCALE
        val quayY = pose.quayY + 0.06f * ls
        val pierY = pose.waterY + 1.38f + 0.04f * ls

        val loopQuayNorth = tpLoopQuayNorth
        val loopQuaySouth = tpLoopQuaySouth
        val loopPierNorth = tpLoopPierNorth
        val loopPierSouth = tpLoopPierSouth

        val n = workers.size
        ensureActorScratch(n)
        val pxArr = actF0; val pyArr = actF1; val pzArr = actF2
        val cArr = actF3; val sArr = actF4
        val aX = actF5; val aY = actF6; val aZ = actF7; val aW = actF8
        val lX = actF9; val lY = actF10; val lZ = actF11; val lW = actF12

        for (i in 0 until n) {
            val w = workers[i]
            lX[i] = sin(elapsed * 1.85f + w.phaseOffset * 1.45f)
            when (w.role) {
                TradingPostWorkerRole.CHIEF_FACTOR -> {
                    pxArr[i] = WorldTradingPostBuilder.localToWorldX(pose, w.localX, w.localZ)
                    pyArr[i] = if (w.onPier) pierY else quayY
                    pzArr[i] = WorldTradingPostBuilder.localToWorldZ(pose, w.localX, w.localZ)
                    val wyaw = WorldTradingPostBuilder.localYawToWorldYaw(pose, w.faceLocalYaw)
                    cArr[i] = cos(wyaw) * ls; sArr[i] = sin(wyaw) * ls
                    val inspect = sin(elapsed * 1.7f + w.phaseOffset)
                    aX[i] = inspect * 0.36f
                    aY[i] = 0.28f + inspect * 0.08f
                    aZ[i] = 0.06f + inspect * 0.05f
                    aW[i] = 25.6f
                    lY[i] = sin(elapsed * 0.72f + w.phaseOffset) * 0.34f
                    lZ[i] = 0.14f - inspect * 0.05f
                    lW[i] = 0.014f
                }
                TradingPostWorkerRole.CUSTOMS_CLERK -> {
                    pxArr[i] = WorldTradingPostBuilder.localToWorldX(pose, w.localX, w.localZ)
                    pyArr[i] = if (w.onPier) pierY else quayY
                    pzArr[i] = WorldTradingPostBuilder.localToWorldZ(pose, w.localX, w.localZ)
                    val wyaw = WorldTradingPostBuilder.localYawToWorldYaw(pose, w.faceLocalYaw)
                    cArr[i] = cos(wyaw) * ls; sArr[i] = sin(wyaw) * ls
                    val tally = sin(elapsed * 2.5f + w.phaseOffset)
                    aX[i] = tally * 0.62f
                    aY[i] = 0.38f + tally * 0.12f
                    aZ[i] = 0.10f + tally * 0.08f
                    aW[i] = 25.6f
                    lY[i] = sin(elapsed * 0.92f + w.phaseOffset) * 0.22f
                    lZ[i] = 0.18f - tally * 0.05f
                    lW[i] = 0.020f + (tally * 0.5f + 0.5f) * 0.022f
                }
                TradingPostWorkerRole.TRADE_PORTER -> {
                    val loop = when (w.loopIndex) {
                        0 -> loopQuayNorth
                        1 -> loopQuaySouth
                        2 -> loopPierNorth
                        else -> loopPierSouth
                    }
                    val segCount = loop.size
                    val segDur = 6.6f
                    val totalT = ((elapsed + w.phaseOffset * segDur * 1.2f) % (segCount * segDur))
                    val segIdx = (totalT / segDur).toInt().coerceIn(0, segCount - 1)
                    val segU = (totalT - segIdx * segDur) / segDur
                    val moveU = (segU / 0.82f).coerceIn(0f, 1f)
                    val easedU = moveU * moveU * (3f - 2f * moveU)
                    val p0 = loop[segIdx]
                    val p1 = loop[(segIdx + 1) % segCount]
                    val lx = p0[0] + (p1[0] - p0[0]) * easedU
                    val lz = p0[1] + (p1[1] - p0[1]) * easedU
                    pxArr[i] = WorldTradingPostBuilder.localToWorldX(pose, lx, lz)
                    pyArr[i] = if (w.loopIndex >= 2 || w.onPier) pierY else quayY
                    pzArr[i] = WorldTradingPostBuilder.localToWorldZ(pose, lx, lz)
                    val localYaw = kotlin.math.atan2((p1[0] - p0[0]).toDouble(), (p1[1] - p0[1]).toDouble()).toFloat()
                    val wyaw = WorldTradingPostBuilder.localYawToWorldYaw(pose, localYaw)
                    cArr[i] = cos(wyaw) * ls; sArr[i] = sin(wyaw) * ls
                    val walking = if (segU < 0.80f) {
                        smoothstepF(0.0f, 0.08f, segU) * (1f - smoothstepF(0.72f, 0.80f, segU))
                    } else 0f
                    aX[i] = elapsed * 5.1f + w.phaseOffset * 2.1f
                    aY[i] = walking
                    aZ[i] = (1f - walking) * 0.22f * (0.5f + 0.5f * sin(elapsed * 2.0f + w.phaseOffset))
                    aW[i] = 26.0f
                    lY[i] = sin(elapsed * 0.95f + w.phaseOffset) * 0.20f
                    lZ[i] = 0.05f
                    lW[i] = 0f
                }
            }
        }

        if (villagerShadowVbo != 0 && distance < 260f) {
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            GLES20.glDepthMask(false)
            setIsGround(-6f)
            GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
            GLES20.glUniform4f(uActorAnim, 0f, 0f, 0f, 0f)
            GLES20.glUniform4f(uActorLook, 0f, 0f, 0f, 0f)
            bindMainVboPointers(villagerShadowVbo)
            for (i in 0 until n) {
                GLES20.glUniform3f(uActorPos, pxArr[i] + 0.07f, pyArr[i] + 0.015f, pzArr[i] + 0.05f)
                GLES20.glUniform2f(uActorRot, 1.30f * ls, 0f)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)
            }
            GLES20.glDepthMask(true)
            GLES20.glDisable(GLES20.GL_BLEND)
        }

        bindMaterial(canvasMat)
        setIsGround(0f)
        GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
        bindMainVboPointers(tradingPostWorkBodyVbo)
        for (i in 0 until n) {
            GLES20.glUniform3f(uActorPos, pxArr[i], pyArr[i], pzArr[i])
            GLES20.glUniform2f(uActorRot, cArr[i], sArr[i])
            GLES20.glUniform4f(uActorAnim, aX[i], aY[i], aZ[i], aW[i])
            GLES20.glUniform4f(uActorLook, lX[i], lY[i], lZ[i], lW[i])
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, tradingPostWorkBodyCount)
        }

        if (tradingPostWorkCoatVbo != 0 && tradingPostWorkCoatCount > 0) {
            bindMainVboPointers(tradingPostWorkCoatVbo)
            for (i in 0 until n) {
                val w = workers[i]
                GLES20.glUniform3f(uActorTint, w.shirtR, w.shirtG, w.shirtB)
                GLES20.glUniform3f(uActorPos, pxArr[i], pyArr[i], pzArr[i])
                GLES20.glUniform2f(uActorRot, cArr[i], sArr[i])
                GLES20.glUniform4f(uActorAnim, aX[i], aY[i], aZ[i], aW[i])
                GLES20.glUniform4f(uActorLook, lX[i], lY[i], lZ[i], lW[i])
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, tradingPostWorkCoatCount)
            }
        }

        if (tradingPostWorkMetalVbo != 0 && tradingPostWorkMetalCount > 0) {
            setIsGround(-9f)
            GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
            bindMainVboPointers(tradingPostWorkMetalVbo)
            for (i in 0 until n) {
                GLES20.glUniform3f(uActorPos, pxArr[i], pyArr[i], pzArr[i])
                GLES20.glUniform2f(uActorRot, cArr[i], sArr[i])
                GLES20.glUniform4f(uActorAnim, aX[i], aY[i], aZ[i], aW[i])
                GLES20.glUniform4f(uActorLook, lX[i], lY[i], lZ[i], lW[i])
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, tradingPostWorkMetalCount)
            }
        }
    }

    /** Renders 8 animated harbor master, dock loaders & cargo porters along the stone quay & timber piers. */
    private fun renderHarborCrew(elapsed: Float, canvasMat: MaterialGl) {
        val workers = harborWorkerActors
        if (workers.isEmpty() || harborWorkBodyVbo == 0 || harborWorkBodyCount == 0) return
        val pose = WorldGeography.harborSite
        if (!isSiteWithinRange(pose.centerX, pose.centerZ, 560f)) return
        if (!worldExpansion.isSphereVisible(pose.centerX, pose.quayY + 6f, pose.centerZ, 52f)) return

        val ls = WorldGeography.OUTER_LANDMARK_SCALE
        val quayY = pose.quayY + 0.04f * ls
        val pierY = pose.waterY + 1.38f + 0.04f * ls

        val loopQuayNorth = harborLoopQuayNorth
        val loopQuaySouth = harborLoopQuaySouth
        val loopCenterPier = harborLoopCenterPier

        val n = workers.size
        ensureActorScratch(n)
        val pxArr = actF0; val pyArr = actF1; val pzArr = actF2
        val cArr = actF3; val sArr = actF4
        val aX = actF5; val aY = actF6; val aZ = actF7; val aW = actF8
        val lX = actF9; val lY = actF10; val lZ = actF11; val lW = actF12

        for (i in 0 until n) {
            val w = workers[i]
            lX[i] = sin(elapsed * 1.9f + w.phaseOffset * 1.5f)
            when (w.role) {
                HarborWorkerRole.HARBOR_MASTER -> {
                    pxArr[i] = WorldHarborBuilder.localToWorldX(pose, w.localX, w.localZ)
                    pyArr[i] = if (w.onPier) pierY else quayY
                    pzArr[i] = WorldHarborBuilder.localToWorldZ(pose, w.localX, w.localZ)
                    val wyaw = WorldHarborBuilder.localYawToWorldYaw(pose, w.faceLocalYaw)
                    cArr[i] = cos(wyaw) * ls; sArr[i] = sin(wyaw) * ls
                    val inspect = sin(elapsed * 1.8f + w.phaseOffset)
                    aX[i] = inspect * 0.38f
                    aY[i] = 0.30f + inspect * 0.08f
                    aZ[i] = 0.06f + inspect * 0.05f
                    aW[i] = 25.6f
                    lY[i] = sin(elapsed * 0.75f + w.phaseOffset) * 0.32f
                    lZ[i] = 0.14f - inspect * 0.05f
                    lW[i] = 0.015f
                }
                HarborWorkerRole.DOCK_LOADER -> {
                    pxArr[i] = WorldHarborBuilder.localToWorldX(pose, w.localX, w.localZ)
                    pyArr[i] = if (w.onPier) pierY else quayY
                    pzArr[i] = WorldHarborBuilder.localToWorldZ(pose, w.localX, w.localZ)
                    val wyaw = WorldHarborBuilder.localYawToWorldYaw(pose, w.faceLocalYaw)
                    cArr[i] = cos(wyaw) * ls; sArr[i] = sin(wyaw) * ls
                    val heave = sin(elapsed * 3.0f + w.phaseOffset)
                    aX[i] = heave * 0.85f
                    aY[i] = 0.46f + heave * 0.16f
                    aZ[i] = 0.12f + heave * 0.10f
                    aW[i] = 25.6f
                    lY[i] = sin(elapsed * 1.0f + w.phaseOffset) * 0.18f
                    lZ[i] = 0.20f - heave * 0.06f
                    lW[i] = 0.024f + (heave * 0.5f + 0.5f) * 0.028f
                }
                HarborWorkerRole.CARGO_PORTER -> {
                    val loop = when (w.loopIndex) {
                        0 -> loopQuayNorth
                        1 -> loopQuaySouth
                        else -> loopCenterPier
                    }
                    val segCount = loop.size
                    val segDur = 6.8f
                    val totalT = ((elapsed + w.phaseOffset * segDur * 1.2f) % (segCount * segDur))
                    val segIdx = (totalT / segDur).toInt().coerceIn(0, segCount - 1)
                    val segU = (totalT - segIdx * segDur) / segDur
                    val moveU = (segU / 0.82f).coerceIn(0f, 1f)
                    val easedU = moveU * moveU * (3f - 2f * moveU)
                    val p0 = loop[segIdx]
                    val p1 = loop[(segIdx + 1) % segCount]
                    val lx = p0[0] + (p1[0] - p0[0]) * easedU
                    val lz = p0[1] + (p1[1] - p0[1]) * easedU
                    pxArr[i] = WorldHarborBuilder.localToWorldX(pose, lx, lz)
                    pyArr[i] = if (w.loopIndex == 2 || w.onPier) pierY else quayY
                    pzArr[i] = WorldHarborBuilder.localToWorldZ(pose, lx, lz)
                    val localYaw = kotlin.math.atan2((p1[0] - p0[0]).toDouble(), (p1[1] - p0[1]).toDouble()).toFloat()
                    val wyaw = WorldHarborBuilder.localYawToWorldYaw(pose, localYaw)
                    cArr[i] = cos(wyaw) * ls; sArr[i] = sin(wyaw) * ls
                    val walking = if (segU < 0.80f) {
                        smoothstepF(0.0f, 0.08f, segU) * (1f - smoothstepF(0.72f, 0.80f, segU))
                    } else 0f
                    aX[i] = elapsed * 5.2f + w.phaseOffset * 2.2f
                    aY[i] = walking
                    aZ[i] = (1f - walking) * 0.22f * (0.5f + 0.5f * sin(elapsed * 2.0f + w.phaseOffset))
                    aW[i] = 26.0f
                    lY[i] = sin(elapsed * 0.95f + w.phaseOffset) * 0.20f
                    lZ[i] = 0.05f
                    lW[i] = 0f
                }
            }
        }

        if (villagerShadowVbo != 0 && distance < 260f) {
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            GLES20.glDepthMask(false)
            setIsGround(-6f)
            GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
            GLES20.glUniform4f(uActorAnim, 0f, 0f, 0f, 0f)
            GLES20.glUniform4f(uActorLook, 0f, 0f, 0f, 0f)
            bindMainVboPointers(villagerShadowVbo)
            for (i in 0 until n) {
                GLES20.glUniform3f(uActorPos, pxArr[i] + 0.07f, pyArr[i] + 0.015f, pzArr[i] + 0.05f)
                GLES20.glUniform2f(uActorRot, 1.30f * ls, 0f)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)
            }
            GLES20.glDepthMask(true)
            GLES20.glDisable(GLES20.GL_BLEND)
        }

        bindMaterial(canvasMat)
        setIsGround(0f)
        GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
        bindMainVboPointers(harborWorkBodyVbo)
        for (i in 0 until n) {
            GLES20.glUniform3f(uActorPos, pxArr[i], pyArr[i], pzArr[i])
            GLES20.glUniform2f(uActorRot, cArr[i], sArr[i])
            GLES20.glUniform4f(uActorAnim, aX[i], aY[i], aZ[i], aW[i])
            GLES20.glUniform4f(uActorLook, lX[i], lY[i], lZ[i], lW[i])
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, harborWorkBodyCount)
        }

        if (harborWorkCoatVbo != 0 && harborWorkCoatCount > 0) {
            bindMainVboPointers(harborWorkCoatVbo)
            for (i in 0 until n) {
                val w = workers[i]
                GLES20.glUniform3f(uActorTint, w.shirtR, w.shirtG, w.shirtB)
                GLES20.glUniform3f(uActorPos, pxArr[i], pyArr[i], pzArr[i])
                GLES20.glUniform2f(uActorRot, cArr[i], sArr[i])
                GLES20.glUniform4f(uActorAnim, aX[i], aY[i], aZ[i], aW[i])
                GLES20.glUniform4f(uActorLook, lX[i], lY[i], lZ[i], lW[i])
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, harborWorkCoatCount)
            }
        }

        if (harborWorkMetalVbo != 0 && harborWorkMetalCount > 0) {
            setIsGround(-9f)
            GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
            bindMainVboPointers(harborWorkMetalVbo)
            for (i in 0 until n) {
                GLES20.glUniform3f(uActorPos, pxArr[i], pyArr[i], pzArr[i])
                GLES20.glUniform2f(uActorRot, cArr[i], sArr[i])
                GLES20.glUniform4f(uActorAnim, aX[i], aY[i], aZ[i], aW[i])
                GLES20.glUniform4f(uActorLook, lX[i], lY[i], lZ[i], lW[i])
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, harborWorkMetalCount)
            }
        }
    }

    /** Renders 9 animated master shipwrights hammering hull ribs, plank sawyers & timber carriers at the Shipyard. */
    private fun renderShipyardCrew(elapsed: Float, canvasMat: MaterialGl) {
        val workers = shipyardWorkerActors
        if (workers.isEmpty() || shipyardWorkBodyVbo == 0 || shipyardWorkBodyCount == 0) return
        val pose = WorldGeography.shipyardSite
        if (!isSiteWithinRange(pose.centerX, pose.centerZ, 560f)) return
        if (!worldExpansion.isSphereVisible(pose.centerX, pose.quayY + 6f, pose.centerZ, 54f)) return

        val ls = WorldGeography.OUTER_LANDMARK_SCALE
        val quayY = pose.quayY + 0.04f * ls
        val pierY = pose.waterY + 1.38f + 0.04f * ls
        val catwalkY = max(pose.quayY - 0.25f, pose.waterY + 1.45f) + 0.04f * ls

        val loopYardNorth = shipLoopYardNorth
        val loopYardSouth = shipLoopYardSouth
        val loopFitPier = shipLoopFitPier

        val n = workers.size
        ensureActorScratch(n)
        val pxArr = actF0; val pyArr = actF1; val pzArr = actF2
        val cArr = actF3; val sArr = actF4
        val aX = actF5; val aY = actF6; val aZ = actF7; val aW = actF8
        val lX = actF9; val lY = actF10; val lZ = actF11; val lW = actF12

        for (i in 0 until n) {
            val w = workers[i]
            lX[i] = sin(elapsed * 2.1f + w.phaseOffset * 1.4f)
            when (w.role) {
                ShipyardWorkerRole.SHIPWRIGHT_HAMMER -> {
                    pxArr[i] = WorldShipyardBuilder.localToWorldX(pose, w.localX, w.localZ)
                    pyArr[i] = catwalkY
                    pzArr[i] = WorldShipyardBuilder.localToWorldZ(pose, w.localX, w.localZ)
                    val wyaw = WorldShipyardBuilder.localYawToWorldYaw(pose, w.faceLocalYaw)
                    cArr[i] = cos(wyaw) * ls; sArr[i] = sin(wyaw) * ls
                    val cycle = ((elapsed * 1.15f + w.phaseOffset) % 1.0f)
                    val strike = when {
                        cycle < 0.42f -> -0.35f + (cycle / 0.42f) * 1.45f
                        cycle < 0.62f -> 1.10f - ((cycle - 0.42f) / 0.20f) * 2.05f
                        else -> -0.95f + ((cycle - 0.62f) / 0.38f) * 0.60f
                    }
                    aX[i] = strike
                    aY[i] = 0.72f
                    aZ[i] = (strike * 0.16f).coerceIn(-0.14f, 0.22f)
                    aW[i] = 25.0f
                    lY[i] = sin(elapsed * 0.9f + w.phaseOffset) * 0.14f
                    lZ[i] = 0.22f - strike * 0.08f
                    lW[i] = if (cycle in 0.56f..0.68f) 0.045f else 0.015f
                }
                ShipyardWorkerRole.PLANK_SAWYER -> {
                    pxArr[i] = WorldShipyardBuilder.localToWorldX(pose, w.localX, w.localZ)
                    pyArr[i] = quayY
                    pzArr[i] = WorldShipyardBuilder.localToWorldZ(pose, w.localX, w.localZ)
                    val wyaw = WorldShipyardBuilder.localYawToWorldYaw(pose, w.faceLocalYaw)
                    cArr[i] = cos(wyaw) * ls; sArr[i] = sin(wyaw) * ls
                    val saw = sin(elapsed * 4.4f + w.phaseOffset)
                    aX[i] = saw * 0.92f
                    aY[i] = 0.52f + saw * 0.18f
                    aZ[i] = 0.14f + saw * 0.12f
                    aW[i] = 25.6f
                    lY[i] = sin(elapsed * 1.1f + w.phaseOffset) * 0.16f
                    lZ[i] = 0.26f - saw * 0.06f
                    lW[i] = 0.025f + (saw * 0.5f + 0.5f) * 0.025f
                }
                ShipyardWorkerRole.TIMBER_CARRIER -> {
                    val loop = when (w.loopIndex) {
                        0 -> loopYardNorth
                        1 -> loopYardSouth
                        else -> loopFitPier
                    }
                    val segCount = loop.size
                    val segDur = 6.6f
                    val totalT = ((elapsed + w.phaseOffset * segDur * 1.2f) % (segCount * segDur))
                    val segIdx = (totalT / segDur).toInt().coerceIn(0, segCount - 1)
                    val segU = (totalT - segIdx * segDur) / segDur
                    val moveU = (segU / 0.82f).coerceIn(0f, 1f)
                    val easedU = moveU * moveU * (3f - 2f * moveU)
                    val p0 = loop[segIdx]
                    val p1 = loop[(segIdx + 1) % segCount]
                    val lx = p0[0] + (p1[0] - p0[0]) * easedU
                    val lz = p0[1] + (p1[1] - p0[1]) * easedU
                    pxArr[i] = WorldShipyardBuilder.localToWorldX(pose, lx, lz)
                    pyArr[i] = if (w.loopIndex == 2 || w.onPier) pierY else quayY
                    pzArr[i] = WorldShipyardBuilder.localToWorldZ(pose, lx, lz)
                    val localYaw = kotlin.math.atan2((p1[0] - p0[0]).toDouble(), (p1[1] - p0[1]).toDouble()).toFloat()
                    val wyaw = WorldShipyardBuilder.localYawToWorldYaw(pose, localYaw)
                    cArr[i] = cos(wyaw) * ls; sArr[i] = sin(wyaw) * ls
                    val walking = if (segU < 0.80f) {
                        smoothstepF(0.0f, 0.08f, segU) * (1f - smoothstepF(0.72f, 0.80f, segU))
                    } else 0f
                    aX[i] = elapsed * 5.2f + w.phaseOffset * 2.1f
                    aY[i] = walking
                    aZ[i] = (1f - walking) * 0.22f * (0.5f + 0.5f * sin(elapsed * 2.0f + w.phaseOffset))
                    aW[i] = 26.0f
                    lY[i] = sin(elapsed * 1.0f + w.phaseOffset) * 0.20f
                    lZ[i] = 0.06f
                    lW[i] = 0f
                }
            }
        }

        if (villagerShadowVbo != 0 && distance < 260f) {
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            GLES20.glDepthMask(false)
            setIsGround(-6f)
            GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
            GLES20.glUniform4f(uActorAnim, 0f, 0f, 0f, 0f)
            GLES20.glUniform4f(uActorLook, 0f, 0f, 0f, 0f)
            bindMainVboPointers(villagerShadowVbo)
            for (i in 0 until n) {
                GLES20.glUniform3f(uActorPos, pxArr[i] + 0.07f, pyArr[i] + 0.015f, pzArr[i] + 0.05f)
                GLES20.glUniform2f(uActorRot, 1.30f * ls, 0f)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)
            }
            GLES20.glDepthMask(true)
            GLES20.glDisable(GLES20.GL_BLEND)
        }

        bindMaterial(canvasMat)
        setIsGround(0f)
        GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
        bindMainVboPointers(shipyardWorkBodyVbo)
        for (i in 0 until n) {
            GLES20.glUniform3f(uActorPos, pxArr[i], pyArr[i], pzArr[i])
            GLES20.glUniform2f(uActorRot, cArr[i], sArr[i])
            GLES20.glUniform4f(uActorAnim, aX[i], aY[i], aZ[i], aW[i])
            GLES20.glUniform4f(uActorLook, lX[i], lY[i], lZ[i], lW[i])
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, shipyardWorkBodyCount)
        }

        if (shipyardWorkCoatVbo != 0 && shipyardWorkCoatCount > 0) {
            bindMainVboPointers(shipyardWorkCoatVbo)
            for (i in 0 until n) {
                val w = workers[i]
                GLES20.glUniform3f(uActorTint, w.shirtR, w.shirtG, w.shirtB)
                GLES20.glUniform3f(uActorPos, pxArr[i], pyArr[i], pzArr[i])
                GLES20.glUniform2f(uActorRot, cArr[i], sArr[i])
                GLES20.glUniform4f(uActorAnim, aX[i], aY[i], aZ[i], aW[i])
                GLES20.glUniform4f(uActorLook, lX[i], lY[i], lZ[i], lW[i])
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, shipyardWorkCoatCount)
            }
        }

        if (shipyardWorkMetalVbo != 0 && shipyardWorkMetalCount > 0) {
            setIsGround(-9f)
            GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
            bindMainVboPointers(shipyardWorkMetalVbo)
            for (i in 0 until n) {
                GLES20.glUniform3f(uActorPos, pxArr[i], pyArr[i], pzArr[i])
                GLES20.glUniform2f(uActorRot, cArr[i], sArr[i])
                GLES20.glUniform4f(uActorAnim, aX[i], aY[i], aZ[i], aW[i])
                GLES20.glUniform4f(uActorLook, lX[i], lY[i], lZ[i], lW[i])
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, shipyardWorkMetalCount)
            }
        }
    }

    /** Renders 8 animated potters shaping vessels, kiln stokers & ceramic porters at the Pottery Workshop. */
    private fun renderPotteryCrew(elapsed: Float, canvasMat: MaterialGl) {
        val workers = potteryWorkerActors
        if (workers.isEmpty() || potteryWorkBodyVbo == 0 || potteryWorkBodyCount == 0) return
        val ox = WorldGeography.POTTERY_X
        val oz = WorldGeography.POTTERY_Z
        if (!isSiteWithinRange(ox, oz, 520f)) return
        val hubY = WorldPotteryWorkshopBuilder.renderedTerrainY(ox, oz)
        if (!worldExpansion.isSphereVisible(ox, hubY + 5f, oz, 32f)) return

        val ls = WorldGeography.OUTER_LANDMARK_SCALE
        val loopKilnCart = potteryLoopKilnCart
        val loopDryingYard = potteryLoopDryingYard

        val n = workers.size
        ensureActorScratch(n)
        val pxArr = actF0; val pyArr = actF1; val pzArr = actF2
        val cArr = actF3; val sArr = actF4
        val aX = actF5; val aY = actF6; val aZ = actF7; val aW = actF8
        val lX = actF9; val lY = actF10; val lZ = actF11; val lW = actF12

        for (i in 0 until n) {
            val w = workers[i]
            lX[i] = sin(elapsed * 2.1f + w.phaseOffset * 1.4f)
            when (w.role) {
                PotteryWorkerRole.WHEEL_POTTER -> {
                    val wx = ox + w.homeLx * ls
                    val wz = oz + w.homeLz * ls
                    val yLift = if (w.homeLz < 0f) 0.34f * ls else 0.062f * ls
                    pxArr[i] = wx
                    pyArr[i] = WorldPotteryWorkshopBuilder.renderedTerrainY(wx, wz) + yLift
                    pzArr[i] = wz
                    cArr[i] = cos(w.faceYaw) * ls; sArr[i] = sin(w.faceYaw) * ls
                    val shape = sin(elapsed * 2.8f + w.phaseOffset)
                    aX[i] = shape * 0.55f
                    aY[i] = 0.42f + shape * 0.14f
                    aZ[i] = 0.10f + shape * 0.06f
                    aW[i] = 25.6f
                    lY[i] = sin(elapsed * 0.9f + w.phaseOffset) * 0.14f
                    lZ[i] = 0.24f - shape * 0.05f
                    lW[i] = 0.018f
                }
                PotteryWorkerRole.KILN_STOKER -> {
                    val wx = ox + w.homeLx * ls
                    val wz = oz + w.homeLz * ls
                    pxArr[i] = wx
                    pyArr[i] = WorldPotteryWorkshopBuilder.renderedTerrainY(wx, wz) + 0.062f * ls
                    pzArr[i] = wz
                    cArr[i] = cos(w.faceYaw) * ls; sArr[i] = sin(w.faceYaw) * ls
                    val stoke = sin(elapsed * 3.4f + w.phaseOffset)
                    aX[i] = stoke * 0.88f
                    aY[i] = 0.50f + stoke * 0.18f
                    aZ[i] = 0.14f + stoke * 0.10f
                    aW[i] = 25.6f
                    lY[i] = sin(elapsed * 1.1f + w.phaseOffset) * 0.16f
                    lZ[i] = 0.22f - stoke * 0.06f
                    lW[i] = 0.026f + (stoke * 0.5f + 0.5f) * 0.028f
                }
                PotteryWorkerRole.POTTERY_PORTER -> {
                    val loop = if (w.loopIndex == 0) loopKilnCart else loopDryingYard
                    val segCount = loop.size
                    val segDur = 6.4f
                    val totalT = ((elapsed + w.phaseOffset * segDur * 1.2f) % (segCount * segDur))
                    val segIdx = (totalT / segDur).toInt().coerceIn(0, segCount - 1)
                    val segU = (totalT - segIdx * segDur) / segDur
                    val moveU = (segU / 0.80f).coerceIn(0f, 1f)
                    val easedU = moveU * moveU * (3f - 2f * moveU)
                    val p0 = loop[segIdx]
                    val p1 = loop[(segIdx + 1) % segCount]
                    val lx = p0[0] + (p1[0] - p0[0]) * easedU
                    val lz = p0[1] + (p1[1] - p0[1]) * easedU
                    val wx = ox + lx * ls
                    val wz = oz + lz * ls
                    pxArr[i] = wx
                    pyArr[i] = WorldPotteryWorkshopBuilder.renderedTerrainY(wx, wz) + 0.062f * ls
                    pzArr[i] = wz
                    val moveYaw = kotlin.math.atan2((p1[0] - p0[0]).toDouble(), (p1[1] - p0[1]).toDouble()).toFloat()
                    cArr[i] = cos(moveYaw) * ls; sArr[i] = sin(moveYaw) * ls
                    val walking = if (segU < 0.78f) {
                        smoothstepF(0.0f, 0.08f, segU) * (1f - smoothstepF(0.70f, 0.78f, segU))
                    } else 0f
                    aX[i] = elapsed * 5.2f + w.phaseOffset * 2.2f
                    aY[i] = walking
                    aZ[i] = (1f - walking) * 0.22f * (0.5f + 0.5f * sin(elapsed * 2.0f + w.phaseOffset))
                    aW[i] = 26.0f
                    lY[i] = sin(elapsed * 1.0f + w.phaseOffset) * 0.20f
                    lZ[i] = 0.05f
                    lW[i] = 0f
                }
            }
        }

        if (villagerShadowVbo != 0 && distance < 260f) {
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            GLES20.glDepthMask(false)
            setIsGround(-6f)
            GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
            GLES20.glUniform4f(uActorAnim, 0f, 0f, 0f, 0f)
            GLES20.glUniform4f(uActorLook, 0f, 0f, 0f, 0f)
            bindMainVboPointers(villagerShadowVbo)
            for (i in 0 until n) {
                GLES20.glUniform3f(uActorPos, pxArr[i] + 0.07f, pyArr[i] + 0.015f, pzArr[i] + 0.05f)
                GLES20.glUniform2f(uActorRot, 1.30f * ls, 0f)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)
            }
            GLES20.glDepthMask(true)
            GLES20.glDisable(GLES20.GL_BLEND)
        }

        bindMaterial(canvasMat)
        setIsGround(0f)
        GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
        bindMainVboPointers(potteryWorkBodyVbo)
        for (i in 0 until n) {
            GLES20.glUniform3f(uActorPos, pxArr[i], pyArr[i], pzArr[i])
            GLES20.glUniform2f(uActorRot, cArr[i], sArr[i])
            GLES20.glUniform4f(uActorAnim, aX[i], aY[i], aZ[i], aW[i])
            GLES20.glUniform4f(uActorLook, lX[i], lY[i], lZ[i], lW[i])
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, potteryWorkBodyCount)
        }

        if (potteryWorkCoatVbo != 0 && potteryWorkCoatCount > 0) {
            bindMainVboPointers(potteryWorkCoatVbo)
            for (i in 0 until n) {
                val w = workers[i]
                GLES20.glUniform3f(uActorTint, w.shirtR, w.shirtG, w.shirtB)
                GLES20.glUniform3f(uActorPos, pxArr[i], pyArr[i], pzArr[i])
                GLES20.glUniform2f(uActorRot, cArr[i], sArr[i])
                GLES20.glUniform4f(uActorAnim, aX[i], aY[i], aZ[i], aW[i])
                GLES20.glUniform4f(uActorLook, lX[i], lY[i], lZ[i], lW[i])
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, potteryWorkCoatCount)
            }
        }

        if (potteryWorkMetalVbo != 0 && potteryWorkMetalCount > 0) {
            setIsGround(-9f)
            GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
            bindMainVboPointers(potteryWorkMetalVbo)
            for (i in 0 until n) {
                GLES20.glUniform3f(uActorPos, pxArr[i], pyArr[i], pzArr[i])
                GLES20.glUniform2f(uActorRot, cArr[i], sArr[i])
                GLES20.glUniform4f(uActorAnim, aX[i], aY[i], aZ[i], aW[i])
                GLES20.glUniform4f(uActorLook, lX[i], lY[i], lZ[i], lW[i])
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, potteryWorkMetalCount)
            }
        }
    }

    /** Renders 8 animated mushroom farmers (Log Tenders, Shed Harvesters & Basket Porters) at the Mushroom Farm. */
    private fun renderMushroomFarmCrew(elapsed: Float, canvasMat: MaterialGl) {
        val workers = mushroomWorkerActors
        if (workers.isEmpty() || mushroomWorkBodyVbo == 0 || mushroomWorkBodyCount == 0) return
        val ox = WorldGeography.MUSHROOM_FARM_X
        val oz = WorldGeography.MUSHROOM_FARM_Z
        if (!isSiteWithinRange(ox, oz, 520f)) return
        val hubY = WorldMushroomFarmBuilder.renderedTerrainY(ox, oz)
        if (!worldExpansion.isSphereVisible(ox, hubY + 5f, oz, 32f)) return

        val ls = WorldGeography.OUTER_LANDMARK_SCALE
        val loopShedCart = mushroomLoopShedCart
        val loopLogYard = mushroomLoopLogYard

        val n = workers.size
        ensureActorScratch(n)
        val pxArr = actF0; val pyArr = actF1; val pzArr = actF2
        val cArr = actF3; val sArr = actF4
        val aX = actF5; val aY = actF6; val aZ = actF7; val aW = actF8
        val lX = actF9; val lY = actF10; val lZ = actF11; val lW = actF12

        for (i in 0 until n) {
            val w = workers[i]
            lX[i] = sin(elapsed * 2.0f + w.phaseOffset * 1.3f)
            when (w.role) {
                MushroomWorkerRole.LOG_TENDER -> {
                    val wx = ox + w.homeLx * ls
                    val wz = oz + w.homeLz * ls
                    pxArr[i] = wx
                    pyArr[i] = WorldMushroomFarmBuilder.renderedTerrainY(wx, wz) + 0.062f * ls
                    pzArr[i] = wz
                    cArr[i] = cos(w.faceYaw) * ls; sArr[i] = sin(w.faceYaw) * ls
                    val tend = sin(elapsed * 2.4f + w.phaseOffset)
                    aX[i] = tend * 0.58f
                    aY[i] = 0.38f + tend * 0.14f
                    aZ[i] = 0.12f + tend * 0.08f
                    aW[i] = 25.6f
                    lY[i] = sin(elapsed * 0.9f + w.phaseOffset) * 0.18f
                    lZ[i] = 0.28f - tend * 0.06f
                    lW[i] = 0.020f
                }
                MushroomWorkerRole.SHED_HARVESTER -> {
                    val wx = ox + w.homeLx * ls
                    val wz = oz + w.homeLz * ls
                    pxArr[i] = wx
                    pyArr[i] = WorldMushroomFarmBuilder.renderedTerrainY(wx, wz) + 0.062f * ls
                    pzArr[i] = wz
                    cArr[i] = cos(w.faceYaw) * ls; sArr[i] = sin(w.faceYaw) * ls
                    val pick = sin(elapsed * 3.0f + w.phaseOffset)
                    aX[i] = pick * 0.72f
                    aY[i] = 0.44f + pick * 0.16f
                    aZ[i] = 0.10f + pick * 0.06f
                    aW[i] = 25.6f
                    lY[i] = sin(elapsed * 1.1f + w.phaseOffset) * 0.16f
                    lZ[i] = 0.22f - pick * 0.05f
                    lW[i] = 0.022f
                }
                MushroomWorkerRole.BASKET_PORTER -> {
                    val loop = if (w.loopIndex == 0) loopShedCart else loopLogYard
                    val segCount = loop.size
                    val segDur = 6.6f
                    val totalT = ((elapsed + w.phaseOffset * segDur * 1.2f) % (segCount * segDur))
                    val segIdx = (totalT / segDur).toInt().coerceIn(0, segCount - 1)
                    val segU = (totalT - segIdx * segDur) / segDur
                    val moveU = (segU / 0.80f).coerceIn(0f, 1f)
                    val easedU = moveU * moveU * (3f - 2f * moveU)
                    val p0 = loop[segIdx]
                    val p1 = loop[(segIdx + 1) % segCount]
                    val lx = p0[0] + (p1[0] - p0[0]) * easedU
                    val lz = p0[1] + (p1[1] - p0[1]) * easedU
                    val wx = ox + lx * ls
                    val wz = oz + lz * ls
                    pxArr[i] = wx
                    pyArr[i] = WorldMushroomFarmBuilder.renderedTerrainY(wx, wz) + 0.062f * ls
                    pzArr[i] = wz
                    val moveYaw = kotlin.math.atan2((p1[0] - p0[0]).toDouble(), (p1[1] - p0[1]).toDouble()).toFloat()
                    cArr[i] = cos(moveYaw) * ls; sArr[i] = sin(moveYaw) * ls
                    val walking = if (segU < 0.78f) {
                        smoothstepF(0.0f, 0.08f, segU) * (1f - smoothstepF(0.70f, 0.78f, segU))
                    } else 0f
                    aX[i] = elapsed * 5.0f + w.phaseOffset * 2.1f
                    aY[i] = walking
                    aZ[i] = (1f - walking) * 0.20f * (0.5f + 0.5f * sin(elapsed * 2.0f + w.phaseOffset))
                    aW[i] = 26.0f
                    lY[i] = sin(elapsed * 1.0f + w.phaseOffset) * 0.20f
                    lZ[i] = 0.05f
                    lW[i] = 0f
                }
            }
        }

        if (villagerShadowVbo != 0 && distance < 260f) {
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            GLES20.glDepthMask(false)
            setIsGround(-6f)
            GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
            GLES20.glUniform4f(uActorAnim, 0f, 0f, 0f, 0f)
            GLES20.glUniform4f(uActorLook, 0f, 0f, 0f, 0f)
            bindMainVboPointers(villagerShadowVbo)
            for (i in 0 until n) {
                GLES20.glUniform3f(uActorPos, pxArr[i] + 0.07f, pyArr[i] + 0.015f, pzArr[i] + 0.05f)
                GLES20.glUniform2f(uActorRot, 1.30f * ls, 0f)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)
            }
            GLES20.glDepthMask(true)
            GLES20.glDisable(GLES20.GL_BLEND)
        }

        bindMaterial(canvasMat)
        setIsGround(0f)
        GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
        bindMainVboPointers(mushroomWorkBodyVbo)
        for (i in 0 until n) {
            GLES20.glUniform3f(uActorPos, pxArr[i], pyArr[i], pzArr[i])
            GLES20.glUniform2f(uActorRot, cArr[i], sArr[i])
            GLES20.glUniform4f(uActorAnim, aX[i], aY[i], aZ[i], aW[i])
            GLES20.glUniform4f(uActorLook, lX[i], lY[i], lZ[i], lW[i])
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mushroomWorkBodyCount)
        }

        if (mushroomWorkCoatVbo != 0 && mushroomWorkCoatCount > 0) {
            bindMainVboPointers(mushroomWorkCoatVbo)
            for (i in 0 until n) {
                val w = workers[i]
                GLES20.glUniform3f(uActorTint, w.shirtR, w.shirtG, w.shirtB)
                GLES20.glUniform3f(uActorPos, pxArr[i], pyArr[i], pzArr[i])
                GLES20.glUniform2f(uActorRot, cArr[i], sArr[i])
                GLES20.glUniform4f(uActorAnim, aX[i], aY[i], aZ[i], aW[i])
                GLES20.glUniform4f(uActorLook, lX[i], lY[i], lZ[i], lW[i])
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mushroomWorkCoatCount)
            }
        }

        if (mushroomWorkMetalVbo != 0 && mushroomWorkMetalCount > 0) {
            setIsGround(0f)
            GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
            bindMainVboPointers(mushroomWorkMetalVbo)
            for (i in 0 until n) {
                GLES20.glUniform3f(uActorPos, pxArr[i], pyArr[i], pzArr[i])
                GLES20.glUniform2f(uActorRot, cArr[i], sArr[i])
                GLES20.glUniform4f(uActorAnim, aX[i], aY[i], aZ[i], aW[i])
                GLES20.glUniform4f(uActorLook, lX[i], lY[i], lZ[i], lW[i])
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mushroomWorkMetalCount)
            }
        }
    }

    private inline fun <T> drawEstateCrewList(
        elapsed: Float,
        canvasMat: MaterialGl,
        ls: Float,
        ox: Float,
        oz: Float,
        bodyVbo: Int,
        bodyCount: Int,
        coatVbo: Int,
        coatCount: Int,
        propVbo: Int,
        propCount: Int,
        list: List<T>,
        loop0: Array<FloatArray>,
        loop1: Array<FloatArray>,
        isPorter: (T) -> Boolean,
        homeX: (T) -> Float,
        homeZ: (T) -> Float,
        yaw: (T) -> Float,
        shirtR: (T) -> Float,
        shirtG: (T) -> Float,
        shirtB: (T) -> Float,
        phase: (T) -> Float,
        loopIdx: (T) -> Int
    ) {
        val count = list.size
        if (count <= 0 || bodyVbo == 0 || bodyCount == 0) return
        if (!isSiteWithinRange(ox, oz, 540f)) return
        val hubY = WorldTextileCommon.terrainY(ox, oz)
        if (!worldExpansion.isSphereVisible(ox, hubY + 5f, oz, 34f)) return

        ensureActorScratch(count)
        val pxArr = actF0; val pyArr = actF1; val pzArr = actF2
        val cArr = actF3; val sArr = actF4
        val aX = actF5; val aY = actF6; val aZ = actF7; val aW = actF8
        val lX = actF9; val lY = actF10; val lZ = actF11; val lW = actF12

        for (i in 0 until count) {
            val w = list[i]
            val ph = phase(w)
            lX[i] = sin(elapsed * 2.0f + ph * 1.3f)
            if (!isPorter(w)) {
                val wx = ox + homeX(w) * ls
                val wz = oz + homeZ(w) * ls
                pxArr[i] = wx
                pyArr[i] = WorldTextileCommon.terrainY(wx, wz) + 0.062f * ls
                pzArr[i] = wz
                val fy = yaw(w)
                cArr[i] = cos(fy) * ls; sArr[i] = sin(fy) * ls
                val act = sin(elapsed * 2.8f + ph)
                aX[i] = act * 0.65f
                aY[i] = 0.42f + act * 0.14f
                aZ[i] = 0.11f + act * 0.06f
                aW[i] = 25.6f
                lY[i] = sin(elapsed * 1.0f + ph) * 0.17f
                lZ[i] = 0.24f - act * 0.05f
                lW[i] = 0.020f
            } else {
                val loop = if (loopIdx(w) == 0) loop0 else loop1
                val segCount = loop.size
                val segDur = 6.4f
                val totalT = ((elapsed + ph * segDur * 1.2f) % (segCount * segDur))
                val segIdx = (totalT / segDur).toInt().coerceIn(0, segCount - 1)
                val segU = (totalT - segIdx * segDur) / segDur
                val moveU = (segU / 0.80f).coerceIn(0f, 1f)
                val easedU = moveU * moveU * (3f - 2f * moveU)
                val p0 = loop[segIdx]
                val p1 = loop[(segIdx + 1) % segCount]
                val wx = ox + (p0[0] + (p1[0] - p0[0]) * easedU) * ls
                val wz = oz + (p0[1] + (p1[1] - p0[1]) * easedU) * ls
                pxArr[i] = wx
                pyArr[i] = WorldTextileCommon.terrainY(wx, wz) + 0.062f * ls
                pzArr[i] = wz
                val moveYaw = kotlin.math.atan2((p1[0] - p0[0]).toDouble(), (p1[1] - p0[1]).toDouble()).toFloat()
                cArr[i] = cos(moveYaw) * ls; sArr[i] = sin(moveYaw) * ls
                val walking = if (segU < 0.78f) smoothstepF(0.0f, 0.08f, segU) * (1f - smoothstepF(0.70f, 0.78f, segU)) else 0f
                aX[i] = elapsed * 5.0f + ph * 2.1f
                aY[i] = walking
                aZ[i] = (1f - walking) * 0.20f * (0.5f + 0.5f * sin(elapsed * 2.0f + ph))
                aW[i] = 26.0f
                lY[i] = sin(elapsed * 1.0f + ph) * 0.20f
                lZ[i] = 0.05f
                lW[i] = 0f
            }
        }

        if (villagerShadowVbo != 0 && distance < 260f) {
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            GLES20.glDepthMask(false)
            setIsGround(-6f)
            GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
            GLES20.glUniform4f(uActorAnim, 0f, 0f, 0f, 0f)
            GLES20.glUniform4f(uActorLook, 0f, 0f, 0f, 0f)
            GLES20.glUniform2f(uActorRot, 1.30f * ls, 0f)
            bindMainVboPointers(villagerShadowVbo)
            for (i in 0 until count) {
                GLES20.glUniform3f(uActorPos, pxArr[i] + 0.07f, pyArr[i] + 0.015f, pzArr[i] + 0.05f)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)
            }
            GLES20.glDepthMask(true)
            GLES20.glDisable(GLES20.GL_BLEND)
        }

        bindMaterial(canvasMat)
        setIsGround(0f)
        GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
        bindMainVboPointers(bodyVbo)
        for (i in 0 until count) {
            GLES20.glUniform3f(uActorPos, pxArr[i], pyArr[i], pzArr[i])
            GLES20.glUniform2f(uActorRot, cArr[i], sArr[i])
            GLES20.glUniform4f(uActorAnim, aX[i], aY[i], aZ[i], aW[i])
            GLES20.glUniform4f(uActorLook, lX[i], lY[i], lZ[i], lW[i])
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, bodyCount)
        }
        if (coatVbo != 0 && coatCount > 0) {
            bindMainVboPointers(coatVbo)
            for (i in 0 until count) {
                val w = list[i]
                GLES20.glUniform3f(uActorTint, shirtR(w), shirtG(w), shirtB(w))
                GLES20.glUniform3f(uActorPos, pxArr[i], pyArr[i], pzArr[i])
                GLES20.glUniform2f(uActorRot, cArr[i], sArr[i])
                GLES20.glUniform4f(uActorAnim, aX[i], aY[i], aZ[i], aW[i])
                GLES20.glUniform4f(uActorLook, lX[i], lY[i], lZ[i], lW[i])
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, coatCount)
            }
        }
        if (propVbo != 0 && propCount > 0) {
            GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
            bindMainVboPointers(propVbo)
            for (i in 0 until count) {
                GLES20.glUniform3f(uActorPos, pxArr[i], pyArr[i], pzArr[i])
                GLES20.glUniform2f(uActorRot, cArr[i], sArr[i])
                GLES20.glUniform4f(uActorAnim, aX[i], aY[i], aZ[i], aW[i])
                GLES20.glUniform4f(uActorLook, lX[i], lY[i], lZ[i], lW[i])
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, propCount)
            }
        }
    }

    /** Renders all animated 60fps workers across Textile, Salt Pan, Sugarcane, Vineyard, Winery & Arsenal estates (zero alloc). */
    private fun renderTextileChainCrews(elapsed: Float, canvasMat: MaterialGl) {
        val ls = WorldGeography.OUTER_LANDMARK_SCALE

        // 1. Silkworm Farm Crew (8 workers)
        drawEstateCrewList(
            elapsed, canvasMat, ls,
            WorldGeography.SILKWORM_FARM_X, WorldGeography.SILKWORM_FARM_Z,
            silkwormWorkBodyVbo, silkwormWorkBodyCount, silkwormWorkCoatVbo, silkwormWorkCoatCount, silkwormWorkPropVbo, silkwormWorkPropCount,
            silkwormWorkerActors, silkwormLoop0, silkwormLoop1,
            { it.role == SilkwormWorkerRole.SILK_PORTER },
            { it.homeLx }, { it.homeLz }, { it.faceYaw },
            { it.shirtR }, { it.shirtG }, { it.shirtB }, { it.phaseOffset }, { it.loopIndex }
        )

        // 2. Weaving Mill Crew (8 workers)
        drawEstateCrewList(
            elapsed, canvasMat, ls,
            WorldGeography.WEAVING_MILL_X, WorldGeography.WEAVING_MILL_Z,
            weavingWorkBodyVbo, weavingWorkBodyCount, weavingWorkCoatVbo, weavingWorkCoatCount, weavingWorkPropVbo, weavingWorkPropCount,
            weavingWorkerActors, weavingLoop0, weavingLoop1,
            { it.role == WeavingWorkerRole.CLOTH_PORTER },
            { it.homeLx }, { it.homeLz }, { it.faceYaw },
            { it.shirtR }, { it.shirtG }, { it.shirtB }, { it.phaseOffset }, { it.loopIndex }
        )

        // 3. Garment Workshop Crew (8 workers)
        drawEstateCrewList(
            elapsed, canvasMat, ls,
            WorldGeography.GARMENT_WORKSHOP_X, WorldGeography.GARMENT_WORKSHOP_Z,
            garmentWorkBodyVbo, garmentWorkBodyCount, garmentWorkCoatVbo, garmentWorkCoatCount, garmentWorkPropVbo, garmentWorkPropCount,
            garmentWorkerActors, garmentLoop0, garmentLoop1,
            { it.role == GarmentWorkerRole.BOUTIQUE_COURIER },
            { it.homeLx }, { it.homeLz }, { it.faceYaw },
            { it.shirtR }, { it.shirtG }, { it.shirtB }, { it.phaseOffset }, { it.loopIndex }
        )

        // 4. Coastal Salt Pan Crew ("아노 염전" — 8 Salt Rakers, Brine Tenders & Salt Porters)
        val spSite = WorldGeography.saltPanSite
        drawEstateCrewList(
            elapsed, canvasMat, ls,
            spSite.centerX, spSite.centerZ,
            saltWorkBodyVbo, saltWorkBodyCount, saltWorkCoatVbo, saltWorkCoatCount, saltWorkPropVbo, saltWorkPropCount,
            saltWorkerActors, saltLoop0, saltLoop1,
            { it.role == SaltWorkerRole.SALT_PORTER },
            { it.homeLx }, { it.homeLz }, { it.faceYaw },
            { it.shirtR }, { it.shirtG }, { it.shirtB }, { it.phaseOffset }, { it.loopIndex }
        )

        // 5. Coastal Sugarcane Plantation Crew ("아노 사탕수수 재배지" — 8 Cutters, Mill Operators & Cane Porters)
        val scSite = WorldGeography.sugarcaneSite
        drawEstateCrewList(
            elapsed, canvasMat, ls,
            scSite.centerX, scSite.centerZ,
            caneWorkBodyVbo, caneWorkBodyCount, caneWorkCoatVbo, caneWorkCoatCount, caneWorkPropVbo, caneWorkPropCount,
            caneWorkerActors, caneLoop0, caneLoop1,
            { it.role == CaneWorkerRole.CANE_PORTER },
            { it.homeLx }, { it.homeLz }, { it.faceYaw },
            { it.shirtR }, { it.shirtG }, { it.shirtB }, { it.phaseOffset }, { it.loopIndex }
        )

        // 6. Sunlit Vineyard Estate Crew ("아노 포도 재배지" — 8 Vine Tenders, Grape Harvesters & Porters)
        drawEstateCrewList(
            elapsed, canvasMat, ls,
            WorldGeography.VINEYARD_X, WorldGeography.VINEYARD_Z,
            vineyardWorkBodyVbo, vineyardWorkBodyCount, vineyardWorkCoatVbo, vineyardWorkCoatCount, vineyardWorkPropVbo, vineyardWorkPropCount,
            vineyardWorkerActors, vineyardLoop0, vineyardLoop1,
            { it.role == VineyardWorkerRole.GRAPE_PORTER },
            { it.homeLx }, { it.homeLz }, { it.faceYaw },
            { it.shirtR }, { it.shirtG }, { it.shirtB }, { it.phaseOffset }, { it.loopIndex }
        )

        // 7. Grand Estate Winery Crew ("아노 양조장" — 8 Press Operators, Master Vintners & Barrel Porters)
        drawEstateCrewList(
            elapsed, canvasMat, ls,
            WorldGeography.WINERY_X, WorldGeography.WINERY_Z,
            wineryWorkBodyVbo, wineryWorkBodyCount, wineryWorkCoatVbo, wineryWorkCoatCount, wineryWorkPropVbo, wineryWorkPropCount,
            wineryWorkerActors, wineryLoop0, wineryLoop1,
            { it.role == WineryWorkerRole.BARREL_PORTER },
            { it.homeLx }, { it.homeLz }, { it.faceYaw },
            { it.shirtR }, { it.shirtG }, { it.shirtB }, { it.phaseOffset }, { it.loopIndex }
        )

        // 8. Royal Armor Workshop Crew ("아노 갑옷 제작소" — 8 Plate Smiths, Polishers & Armor Porters)
        drawEstateCrewList(
            elapsed, canvasMat, ls,
            WorldGeography.ARMOR_WORKSHOP_X, WorldGeography.ARMOR_WORKSHOP_Z,
            armorWorkBodyVbo, armorWorkBodyCount, armorWorkCoatVbo, armorWorkCoatCount, armorWorkPropVbo, armorWorkPropCount,
            armorWorkerActors, armorLoop0, armorLoop1,
            { it.role == ArmorWorkerRole.ARMOR_PORTER },
            { it.homeLx }, { it.homeLz }, { it.faceYaw },
            { it.shirtR }, { it.shirtG }, { it.shirtB }, { it.phaseOffset }, { it.loopIndex }
        )

        // 9. Royal Arrow Workshop Crew ("아노 화살 제작소" — 8 Fletchers, Bowyers & Arrow Porters)
        drawEstateCrewList(
            elapsed, canvasMat, ls,
            WorldGeography.ARROW_WORKSHOP_X, WorldGeography.ARROW_WORKSHOP_Z,
            arrowWorkBodyVbo, arrowWorkBodyCount, arrowWorkCoatVbo, arrowWorkCoatCount, arrowWorkPropVbo, arrowWorkPropCount,
            arrowWorkerActors, arrowLoop0, arrowLoop1,
            { it.role == ArrowWorkerRole.ARROW_PORTER },
            { it.homeLx }, { it.homeLz }, { it.faceYaw },
            { it.shirtR }, { it.shirtG }, { it.shirtB }, { it.phaseOffset }, { it.loopIndex }
        )

        // 10. Royal Pike & Halberd Workshop Crew ("아노 장창 제작소" — 8 Polearm Smiths, Shaft Turners & Pike Porters)
        drawEstateCrewList(
            elapsed, canvasMat, ls,
            WorldGeography.PIKE_WORKSHOP_X, WorldGeography.PIKE_WORKSHOP_Z,
            pikeWorkBodyVbo, pikeWorkBodyCount, pikeWorkCoatVbo, pikeWorkCoatCount, pikeWorkPropVbo, pikeWorkPropCount,
            pikeWorkerActors, pikeLoop0, pikeLoop1,
            { it.role == PikeWorkerRole.PIKE_PORTER },
            { it.homeLx }, { it.homeLz }, { it.faceYaw },
            { it.shirtR }, { it.shirtG }, { it.shirtB }, { it.phaseOffset }, { it.loopIndex }
        )

        // 11. Royal Bronze Cannon Foundry Crew ("아노 대포 제작소" — 8 Bronze Founders, Barrel Borers & Ordnance Porters)
        drawEstateCrewList(
            elapsed, canvasMat, ls,
            WorldGeography.CANNON_WORKSHOP_X, WorldGeography.CANNON_WORKSHOP_Z,
            cannonWorkBodyVbo, cannonWorkBodyCount, cannonWorkCoatVbo, cannonWorkCoatCount, cannonWorkPropVbo, cannonWorkPropCount,
            cannonWorkerActors, cannonLoop0, cannonLoop1,
            { it.role == CannonWorkerRole.ORDNANCE_PORTER },
            { it.homeLx }, { it.homeLz }, { it.faceYaw },
            { it.shirtR }, { it.shirtG }, { it.shirtB }, { it.phaseOffset }, { it.loopIndex }
        )

        // 12. Royal Grand University Crew ("아노 대학교" — 8 Professors, Librarians & Strolling Scholars)
        drawEstateCrewList(
            elapsed, canvasMat, ls,
            WorldGeography.UNIVERSITY_X, WorldGeography.UNIVERSITY_Z,
            universityWorkBodyVbo, universityWorkBodyCount, universityWorkCoatVbo, universityWorkCoatCount, universityWorkPropVbo, universityWorkPropCount,
            universityScholarActors, universityLoop0, universityLoop1,
            { it.role == UniversityScholarRole.STUDENT_STROLLER },
            { it.homeLx }, { it.homeLz }, { it.faceYaw },
            { it.robeR }, { it.robeG }, { it.robeB }, { it.phaseOffset }, { it.loopIndex }
        )

        // 13. Imperial Research Institute Crew ("아노 연구소" — 8 Astronomers, Alchemists & Research Scientists)
        drawEstateCrewList(
            elapsed, canvasMat, ls,
            WorldGeography.RESEARCH_INSTITUTE_X, WorldGeography.RESEARCH_INSTITUTE_Z,
            researchWorkBodyVbo, researchWorkBodyCount, researchWorkCoatVbo, researchWorkCoatCount, researchWorkPropVbo, researchWorkPropCount,
            researchScientistActors, researchLoop0, researchLoop1,
            { it.role == ResearchScientistRole.RESEARCH_STROLLER },
            { it.homeLx }, { it.homeLz }, { it.faceYaw },
            { it.coatR }, { it.coatG }, { it.coatB }, { it.phaseOffset }, { it.loopIndex }
        )

        // 14. Grand Imperial Sanctuary Crew ("아노 성소" — 8 High Priests, Acolytes & Strolling Pilgrims)
        drawEstateCrewList(
            elapsed, canvasMat, ls,
            WorldGeography.SANCTUARY_X, WorldGeography.SANCTUARY_Z,
            sanctuaryWorkBodyVbo, sanctuaryWorkBodyCount, sanctuaryWorkCoatVbo, sanctuaryWorkCoatCount, sanctuaryWorkPropVbo, sanctuaryWorkPropCount,
            sanctuaryClergyActors, sanctuaryLoop0, sanctuaryLoop1,
            { it.role == SanctuaryClergyRole.PILGRIM_STROLLER },
            { it.homeLx }, { it.homeLz }, { it.faceYaw },
            { it.vestmentR }, { it.vestmentG }, { it.vestmentB }, { it.phaseOffset }, { it.loopIndex }
        )

        // 15. Victorian Brick Factory Crew ("아노 벽돌 공장" — 8 Kiln Stokers, Brick Molders & Haulers)
        drawEstateCrewList(
            elapsed, canvasMat, ls,
            WorldGeography.BRICK_FACTORY_X, WorldGeography.BRICK_FACTORY_Z,
            brickFactoryWorkBodyVbo, brickFactoryWorkBodyCount, brickFactoryWorkCoatVbo, brickFactoryWorkCoatCount, brickFactoryWorkPropVbo, brickFactoryWorkPropCount,
            brickFactoryWorkerActors, brickFactoryLoop0, brickFactoryLoop1,
            { it.role == BrickFactoryWorkerRole.BRICK_HAULER },
            { it.homeLx }, { it.homeLz }, { it.faceYaw },
            { it.shirtR }, { it.shirtG }, { it.shirtB }, { it.phaseOffset }, { it.loopIndex }
        )

        // 16. Royal Combat Engineer Training Camp Crew ("아노 공병 훈련소" — 8 Bridge Builders, Surveyors & Sappers)
        drawEstateCrewList(
            elapsed, canvasMat, ls,
            WorldGeography.ENGINEER_CAMP_X, WorldGeography.ENGINEER_CAMP_Z,
            engineerCampWorkBodyVbo, engineerCampWorkBodyCount, engineerCampWorkCoatVbo, engineerCampWorkCoatCount, engineerCampWorkPropVbo, engineerCampWorkPropCount,
            engineerCampWorkerActors, engineerCampLoop0, engineerCampLoop1,
            { it.role == EngineerCampWorkerRole.SAPPER_HAULER },
            { it.homeLx }, { it.homeLz }, { it.faceYaw },
            { it.coatR }, { it.coatG }, { it.coatB }, { it.phaseOffset }, { it.loopIndex }
        )

        // 17. Woodland Scout Training Camp Crew ("아노 척후병 훈련소" — 8 Lookouts, Agility Trainees & Recon Scouts)
        drawEstateCrewList(
            elapsed, canvasMat, ls,
            WorldGeography.SCOUT_CAMP_X, WorldGeography.SCOUT_CAMP_Z,
            scoutCampWorkBodyVbo, scoutCampWorkBodyCount, scoutCampWorkCoatVbo, scoutCampWorkCoatCount, scoutCampWorkPropVbo, scoutCampWorkPropCount,
            scoutCampWorkerActors, scoutCampLoop0, scoutCampLoop1,
            { it.role == ScoutCampWorkerRole.FRONTIER_SCOUT },
            { it.homeLx }, { it.homeLz }, { it.faceYaw },
            { it.coatR }, { it.coatG }, { it.coatB }, { it.phaseOffset }, { it.loopIndex }
        )

        // 18. Grand Tavern & Beer Garden Crew ("아노 주점" — 10 Innkeepers, Serving Maids & Merry Patrons)
        drawEstateCrewList(
            elapsed, canvasMat, ls,
            WorldGeography.TAVERN_X, WorldGeography.TAVERN_Z,
            tavernWorkBodyVbo, tavernWorkBodyCount, tavernWorkCoatVbo, tavernWorkCoatCount, tavernWorkPropVbo, tavernWorkPropCount,
            tavernActors, tavernLoop0, tavernLoop1,
            { it.role == TavernActorRole.COURTYARD_STROLLER },
            { it.homeLx }, { it.homeLz }, { it.faceYaw },
            { it.coatR }, { it.coatG }, { it.coatB }, { it.phaseOffset }, { it.loopIndex }
        )

        // 19. Royal Archaeologist Academy Crew ("아노 고고학자 양성소" — 10 Archaeologists, Trainees & Field Surveyors)
        drawEstateCrewList(
            elapsed, canvasMat, ls,
            WorldGeography.ARCHAEOLOGY_ACADEMY_X, WorldGeography.ARCHAEOLOGY_ACADEMY_Z,
            archaeologyWorkBodyVbo, archaeologyWorkBodyCount, archaeologyWorkCoatVbo, archaeologyWorkCoatCount, archaeologyWorkPropVbo, archaeologyWorkPropCount,
            archaeologyActors, archaeologyLoop0, archaeologyLoop1,
            { it.role == ArchaeologyActorRole.EXPEDITION_SCHOLAR },
            { it.homeLx }, { it.homeLz }, { it.faceYaw },
            { it.coatR }, { it.coatG }, { it.coatB }, { it.phaseOffset }, { it.loopIndex }
        )
    }

    /**
     * Renders real-time 60fps animated 3D Butterflies (mode 27.0) and ultra-detailed Honeybees (mode 28.0)
     * foraging flower-to-flower across ALL 74 multi-continent Flower Meadows + Wildflower Meadow & Orchard!
     * Uses fast O(1) per-swarm distance + sphere frustum culling for locked 60fps everywhere.
     */
    private fun renderBeesAndButterflies(elapsed: Float, canvasMat: MaterialGl): Boolean {
        if (distance > 320f) return false
        val swarms = pollinatorSwarms
        if (swarms.isEmpty()) return false
        if (butterflyVbo == 0 && beeVbo == 0) return false

        val focusX = targetX
        val focusZ = targetZ
        val exactGround = distance < 175f
        val baseYArr = pollinatorSwarmBaseY
        var matBound = false

        for (si in swarms.indices) {
            val sw = swarms[si]
            val maxDist = 230f + sw.radius
            val sdx = sw.cx - focusX
            val sdz = sw.cz - focusZ
            if (sdx * sdx + sdz * sdz > maxDist * maxDist) continue

            val baseY = if (si < baseYArr.size) baseYArr[si] else WorldGeography.renderedTerrainY(sw.cx, sw.cz)
            if (!worldExpansion.isSphereVisible(sw.cx, baseY + 2.5f, sw.cz, sw.radius + 12f)) continue

            // Pass 1: Fluttering Multi-Color 3D Butterflies (GPU Wing Flap mode 27.0)
            if (butterflyVbo != 0 && butterflyCount > 0 && sw.butterflies.isNotEmpty()) {
                if (!matBound) {
                    bindMaterial(canvasMat)
                    setIsGround(0f)
                    matBound = true
                }
                bindMainVboPointers(butterflyVbo)
                for (b in sw.butterflies) {
                    val t = elapsed * b.orbitFreq + b.phase
                    val px = sw.cx + b.localCx + sin(t) * b.orbitRx + cos(t * 2.1f) * (b.orbitRx * 0.24f)
                    val pz = sw.cz + b.localCz + sin(t * 1.5f + 0.8f) * b.orbitRz
                    val vx = cos(t) * b.orbitRx * b.orbitFreq - sin(t * 2.1f) * (b.orbitRx * 0.24f) * (b.orbitFreq * 2.1f)
                    val vz = cos(t * 1.5f + 0.8f) * b.orbitRz * (b.orbitFreq * 1.5f)
                    val invSpeed = 1f / max(1e-5f, sqrt(vx * vx + vz * vz))

                    // Graceful bobbing flight + periodic dip down to sip flower nectar!
                    val sipCycle = 0.5f + 0.5f * sin(elapsed * 0.72f + b.phase * 1.7f)
                    val alt = b.baseAlt * (0.45f + 0.55f * sipCycle) + sin(elapsed * 3.8f + b.phase) * 0.22f
                    val groundY = if (exactGround) WorldGeography.renderedTerrainY(px, pz) else baseY
                    val py = groundY + alt

                    val flapHz = 6.2f + (b.phase % 2.4f)
                    val flapAmp = 0.72f + 0.28f * sipCycle
                    val flapAng = sin(elapsed * flapHz * 6.283185f + b.phase * 3.0f) * flapAmp + 0.14f
                    val pitchAng = -0.18f + 0.24f * cos(elapsed * 0.72f + b.phase * 1.7f)
                    val bankAng = sin(t * 1.5f) * 0.28f

                    GLES20.glUniform3f(uActorTint, b.tintR, b.tintG, b.tintB)
                    GLES20.glUniform3f(uActorPos, px, py, pz)
                    GLES20.glUniform2f(uActorRot, vz * invSpeed, vx * invSpeed)
                    GLES20.glUniform4f(uActorAnim, flapAng, pitchAng, b.scale, 27.0f)
                    GLES20.glUniform4f(uActorLook, bankAng, 0f, 0f, 0f)
                    GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, butterflyCount)
                }
            }

            // Pass 2: Foraging Golden-and-Black Striped 3D Honeybees (GPU Rapid Wing Buzz mode 28.0)
            if (distance <= 240f && beeVbo != 0 && beeCount > 0 && sw.bees.isNotEmpty()) {
                if (!matBound) {
                    bindMaterial(canvasMat)
                    setIsGround(0f)
                    matBound = true
                }
                bindMainVboPointers(beeVbo)
                GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
                GLES20.glUniform4f(uActorLook, 0f, 0f, 0f, 0f)
                for (bee in sw.bees) {
                    // Flower-to-flower foraging cycle: dwell & buzz tightly around flower A -> zip swiftly -> dwell over flower B!
                    val hopPhase = elapsed * bee.hoverFreq + bee.phase
                    val sinH = sin(hopPhase)
                    // Flat-topped dwell wave (lingers near 0 and 1 at flowers, zips briskly between them!)
                    val hopFrac = 0.5f + 0.5f * ((sinH * 1.38f).coerceIn(-1f, 1f))
                    val dHopDt = if (kotlin.math.abs(sinH * 1.38f) < 1f) 0.5f * 1.38f * cos(hopPhase) * bee.hoverFreq else 0f
                    val transitFactor = (kotlin.math.abs(dHopDt) * 1.6f).coerceIn(0f, 1f)

                    // Tight lively figure-8 buzzing orbit around whichever blossom the bee is currently visiting!
                    val orbT = elapsed * bee.orbitFreq + bee.phase * 1.7f
                    val orbScale = 0.42f + 0.58f * (1f - transitFactor * 0.55f)
                    val orbX = cos(orbT) * bee.orbitRx * orbScale
                    val orbZ = sin(orbT * 2.0f + 0.4f) * bee.orbitRz * 0.65f * orbScale
                    val dOrbX = -sin(orbT) * bee.orbitRx * orbScale * bee.orbitFreq
                    val dOrbZ = cos(orbT * 2.0f + 0.4f) * bee.orbitRz * 0.65f * orbScale * (bee.orbitFreq * 2.0f)

                    val px = sw.cx + bee.localCx + bee.forageTargetDx * hopFrac + orbX
                    val pz = sw.cz + bee.localCz + bee.forageTargetDz * hopFrac + orbZ
                    val vx = bee.forageTargetDx * dHopDt + dOrbX
                    val vz = bee.forageTargetDz * dHopDt + dOrbZ
                    val invSpeed = 1f / max(1e-5f, sqrt(vx * vx + vz * vz))

                    // Dip down right above the flower petals when hovering, lift slightly while darting to the next bloom!
                    val hoverDip = (1f - transitFactor) * (-0.32f) + transitFactor * 0.46f
                    val hoverBob = sin(elapsed * 11.5f + bee.phase * 4.0f) * 0.06f + sin(orbT * 1.4f) * 0.14f
                    val groundY = if (exactGround) WorldGeography.renderedTerrainY(px, pz) else baseY
                    val py = groundY + kotlin.math.max(0.45f, bee.baseAlt + hoverDip + hoverBob)

                    // Ultra-fast high-frequency honeybee wing buzz!
                    val buzzAng = sin(elapsed * 215f + bee.phase * 13f) * 0.64f + 0.22f
                    val pitchAng = 0.08f + transitFactor * 0.26f + sin(orbT * 2.0f) * 0.06f

                    GLES20.glUniform3f(uActorPos, px, py, pz)
                    GLES20.glUniform2f(uActorRot, vz * invSpeed, vx * invSpeed)
                    GLES20.glUniform4f(uActorAnim, buzzAng, pitchAng, bee.scale, 28.0f)
                    GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, beeCount)
                }
            }
        }
        return matBound
    }

    /**
     * Renders real-time 60fps swimming Freshwater (민물고기) and Saltwater (바닷물고기) fish schools
     * beneath the animated translucent water surface (with true Z-buffered breaches/leaps above water!).
     * Uses per-school sphere frustum culling + 3 distinct 3D fish meshes & GPU swimming kinematics (modes 29 & 30).
     */
    private fun renderUnderwaterFish(elapsed: Float, canvasMat: MaterialGl, focusXOverride: Float = targetX): Boolean {
        if (distance > 1050f) return false
        val hotspotOnly = distance > 740f
        val schools = fishSchools
        if (schools.isEmpty()) return false
        if (fishSleekVbo == 0 && fishDeepVbo == 0 && fishKoiVbo == 0 && fishSturgeonVbo == 0 && fishRayVbo == 0) return false

        val fishScalesMat = worldExpansion.getFishScalesMat() ?: canvasMat
        var boundMat: MaterialGl? = null
        var groundCleared = false
        var boundShape: FishBodyShape? = null
        val focusX = focusXOverride
        val focusZ = targetZ
        val checkFreshwaterBed = distance <= 420f

        for (sc in schools) {
            val isHotspot = sc.hotspotType != null || sc.freshwaterHotspotType != null
            if (hotspotOnly && !isHotspot) continue
            val maxDist = when {
                sc.hotspotType != null -> 1120f + sc.radius
                sc.freshwaterHotspotType != null -> 880f + sc.radius
                sc.isOcean -> 720f + sc.radius
                else -> 560f + sc.radius
            }
            val dx = sc.cx - focusX
            val dz = sc.cz - focusZ
            if (dx * dx + dz * dz > maxDist * maxDist) continue
            if (!worldExpansion.isSphereVisible(sc.cx, sc.waterY, sc.cz, sc.radius + 28f)) continue

            for (f in sc.fish) {
                val shape = f.species.shape
                val vbo: Int
                val count: Int
                when (shape) {
                    FishBodyShape.SLEEK_SWIMMER -> { vbo = fishSleekVbo; count = fishSleekCount }
                    FishBodyShape.DEEP_BODIED -> { vbo = fishDeepVbo; count = fishDeepCount }
                    FishBodyShape.KOI -> { vbo = fishKoiVbo; count = fishKoiCount }
                    FishBodyShape.STURGEON -> { vbo = fishSturgeonVbo; count = fishSturgeonCount }
                    FishBodyShape.MANTA_RAY -> { vbo = fishRayVbo; count = fishRayCount }
                    FishBodyShape.WHALE -> { vbo = fishWhaleVbo; count = fishWhaleCount }
                    FishBodyShape.SHARK -> { vbo = fishSharkVbo; count = fishSharkCount }
                }
                if (vbo == 0 || count <= 0) continue
                val desiredMat = if (shape == FishBodyShape.MANTA_RAY) canvasMat else fishScalesMat
                if (boundMat !== desiredMat) {
                    bindMaterial(desiredMat)
                    boundMat = desiredMat
                    if (!groundCleared) {
                        setIsGround(0f)
                        groundCleared = true
                    }
                }
                if (boundShape != shape) {
                    bindMainVboPointers(vbo)
                    boundShape = shape
                }

                // Organic figure-8 / elliptical schooling swim trajectory with instantaneous heading
                val dir = f.clockwise
                val t = elapsed * f.orbitFreq * dir + f.phase
                val cosT = cos(t)
                val sinT = sin(t)
                val meander = sin(t * 2.0f + f.phase) * 0.22f
                val dMeander = cos(t * 2.0f + f.phase) * 0.44f
                val px = sc.cx + f.localCx + cosT * f.orbitRx + meander * f.orbitRx * 0.35f
                val pz = sc.cz + f.localCz + sinT * f.orbitRz
                val vx = (-sinT + dMeander * 0.35f) * f.orbitRx * f.orbitFreq * dir
                val vz = (cosT) * f.orbitRz * f.orbitFreq * dir
                val invFishSpeed = 1f / max(1e-5f, sqrt(vx * vx + vz * vz))

                // Natural submerged depth with riverbed/seabed clearance + graceful periodic breaching leaps!
                val bobPhase = elapsed * 1.45f + f.phase * 2.1f
                val bobSin = sin(bobPhase)
                var swimY = sc.waterY - f.depthBelowWater + bobSin * 0.14f
                var pitchAng = bobSin * 0.08f
                var speedBoost = 1.0f

                if (f.leapPeriod > 0.1f) {
                    val cyclePos = ((elapsed + f.phase * 3.1f) % f.leapPeriod)
                    val leapDur = 1.15f
                    if (cyclePos < leapDur) {
                        val u = cyclePos / leapDur // 0..1 parabolic breach arc
                        val arc = 4f * u * (1f - u) // 0 -> 1 -> 0
                        val peakH = when {
                            sc.hotspotType == OceanHotspotType.BLUEFIN_TUNA_ZONE -> 2.40f
                            sc.hotspotType == OceanHotspotType.GOLDEN_TUNA_FISHING_GROUND -> 2.15f
                            sc.freshwaterHotspotType == FreshwaterHotspotType.SALMON_RUN -> 1.72f
                            sc.freshwaterHotspotType == FreshwaterHotspotType.TROUT_RAPIDS -> 1.42f
                            sc.isOcean -> 1.55f
                            else -> 1.05f
                        }
                        swimY = sc.waterY - 0.35f + arc * peakH
                        pitchAng = -(1f - 2f * u) * 0.68f // nose pitches UP exiting water, DOWN diving back in
                        speedBoost = 1.75f
                    }
                }

                // Keep freshwater fish above riverbed at close/medium range without wasting per-frame terrain queries far away or in deep ocean
                if (checkFreshwaterBed && !sc.isOcean && swimY < sc.waterY - 0.45f) {
                    val bedY = WorldGeography.renderedTerrainY(px, pz)
                    val minFloorY = bedY + 0.28f * f.scale
                    if (swimY < minFloorY) {
                        swimY = minOf(minFloorY, sc.waterY - 0.12f)
                    }
                }

                val bankAng = -dir * 0.16f * (0.65f + 0.35f * sin(t * 2.0f))
                val animMode: Float
                val animPhase: Float
                val animAmp: Float
                val finFlutterPhase: Float
                val silkFactor: Float
                if (shape == FishBodyShape.MANTA_RAY) {
                    animMode = 30.0f
                    animPhase = elapsed * 2.85f + f.phase * 3.0f
                    animAmp = 0.22f
                    finFlutterPhase = 0f
                    silkFactor = 1.0f
                } else {
                    animMode = 29.0f
                    val tailHz = (5.2f + f.species.swimSpeed * 4.5f) * speedBoost
                    animPhase = elapsed * tailHz + f.phase * 5.0f
                    animAmp = (0.17f + 0.05f * speedBoost)
                    finFlutterPhase = elapsed * (4.4f + f.species.swimSpeed * 3.2f) + f.phase * 6.0f
                    silkFactor = when (shape) {
                        FishBodyShape.KOI -> 1.38f
                        FishBodyShape.DEEP_BODIED -> 1.18f
                        FishBodyShape.STURGEON -> 0.88f
                        else -> 1.0f
                    }
                }

                GLES20.glUniform3f(uActorTint, f.tintR, f.tintG, f.tintB)
                GLES20.glUniform3f(uActorPos, px, swimY, pz)
                GLES20.glUniform2f(uActorRot, vz * invFishSpeed, vx * invFishSpeed)
                GLES20.glUniform4f(uActorAnim, animPhase, animAmp, f.scale, animMode)
                GLES20.glUniform4f(uActorLook, pitchAng, bankAng, finFlutterPhase, silkFactor)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, count)
            }
        }
        return boundMat != null
    }

    /**
     * Renders real-time 60fps Ocean Whales (혹등고래·대왕고래·범고래) with authentic vertical horizontal-fluke
     * swimming (GPU mode 31.0) & dramatic surface breaching arcs, plus patrolling Ocean Sharks
     * (백상아리·산호 상어) whose tall triangular dorsal fins slice cleanly above the waves!
     * Rendered BEFORE worldExpansion.drawOcean(...) up to ocean-cruise altitude (distance <= 1550f).
     */
    private fun renderOceanWhalesAndSharks(elapsed: Float, camXOverride: Float = frameCamX) {
        if (distance > 1950f) return
        val hotspotOnly = distance > 1550f
        val pods = oceanMegafaunaSchools
        if (pods.isEmpty()) return
        if (fishWhaleVbo == 0 && fishSharkVbo == 0) return
        val canvasMat = materials[MatId.CANVAS_COLOR] ?: return

        val deepFlags = oceanPodDeepEnough
        var matBound = false
        var boundShape: FishBodyShape? = null

        for (pi in pods.indices) {
            val sc = pods[pi]
            if (hotspotOnly && sc.hotspotType == null) continue
            val maxPodDist = (if (sc.hotspotType != null) 2850f else 2200f) + sc.radius
            val pdx = sc.cx - camXOverride
            val pdz = sc.cz - frameCamZ
            if (pdx * pdx + pdz * pdz > maxPodDist * maxPodDist) continue
            if (!worldExpansion.isSphereVisible(sc.cx, sc.waterY, sc.cz, sc.radius + 75f)) continue
            if (!matBound) {
                bindMaterial(canvasMat)
                setIsGround(0f)
                matBound = true
            }
            val skipBedQuery = pi < deepFlags.size && deepFlags[pi]

            for (f in sc.fish) {
                val shape = f.species.shape
                val vbo: Int
                val count: Int
                when (shape) {
                    FishBodyShape.WHALE -> { vbo = fishWhaleVbo; count = fishWhaleCount }
                    FishBodyShape.SHARK -> { vbo = fishSharkVbo; count = fishSharkCount }
                    else -> continue
                }
                if (vbo == 0 || count <= 0) continue
                if (boundShape != shape) {
                    bindMainVboPointers(vbo)
                    boundShape = shape
                }

                // Sweeping elliptical open-ocean migration & patrol track with smooth heading tangent
                val dir = f.clockwise
                val t = elapsed * f.orbitFreq * dir + f.phase
                val cosT = cos(t)
                val sinT = sin(t)
                val meander = sin(t * 2.0f + f.phase * 0.7f) * 0.16f
                val dMeander = cos(t * 2.0f + f.phase * 0.7f) * 0.32f
                val px = sc.cx + f.localCx + cosT * f.orbitRx + meander * f.orbitRx * 0.28f
                val pz = sc.cz + f.localCz + sinT * f.orbitRz
                val vx = (-sinT + dMeander * 0.28f) * f.orbitRx * f.orbitFreq * dir
                val vz = cosT * f.orbitRz * f.orbitFreq * dir
                val invPodSpeed = 1f / max(1e-5f, sqrt(vx * vx + vz * vz))

                var swimY: Float
                var pitchAng: Float
                var bankAng = -dir * 0.14f * (0.65f + 0.35f * sin(t * 2.0f))
                var speedBoost = 1.0f

                if (shape == FishBodyShape.WHALE) {
                    // Majestic slow vertical surfacing rhythm so whales periodically break the sunlit waves
                    val surfArg = elapsed * 0.42f + f.phase * 2.3f
                    val surfWave = sin(surfArg)
                    val surfDeriv = cos(surfArg)
                    swimY = sc.waterY - f.depthBelowWater + surfWave * 0.92f
                    pitchAng = -surfDeriv * 0.09f

                    // Dramatic full-body breaching arcs for Humpback & Orca whales!
                    if (f.leapPeriod > 0.1f) {
                        val cyclePos = (elapsed + f.phase * 7.3f) % f.leapPeriod
                        val leapDur = if (f.species == FishSpecies.HUMPBACK_WHALE) 2.85f else 2.25f
                        if (cyclePos < leapDur) {
                            val u = cyclePos / leapDur // 0..1 parabolic breach arc
                            val arc = 4f * u * (1f - u)
                            val peakH = when {
                                f.species == FishSpecies.HUMPBACK_WHALE && sc.hotspotType == OceanHotspotType.WHALE_SANCTUARY -> 10.6f
                                f.species == FishSpecies.HUMPBACK_WHALE -> 9.4f
                                sc.hotspotType == OceanHotspotType.ORCA_HUNTING_GROUNDS -> 7.8f
                                else -> 6.8f
                            }
                            swimY = sc.waterY - 2.3f + arc * (peakH + 2.3f)
                            pitchAng = -(1f - 2f * u) * 0.72f
                            bankAng += sin(u * PI.toFloat()) * 0.58f * dir
                            speedBoost = 1.65f
                        }
                    }
                } else {
                    // Predatory sharks cruise right beneath the ocean surface so their tall dorsal fin slices above waves!
                    val patrolArg = elapsed * 0.82f + f.phase * 2.1f
                    swimY = sc.waterY - f.depthBelowWater + sin(patrolArg) * 0.22f
                    pitchAng = -cos(patrolArg) * 0.05f
                }

                // Keep submerged megafauna comfortably clear of shallow coastal seabeds (skip in verified deep open ocean)
                if (!skipBedQuery && swimY < sc.waterY) {
                    val bedY = WorldGeography.renderedTerrainY(px, pz)
                    val minFloorY = bedY + (if (shape == FishBodyShape.WHALE) 0.44f else 0.48f) * f.scale
                    if (swimY < minFloorY) {
                        swimY = minOf(minFloorY, sc.waterY - 0.18f)
                    }
                }

                val animMode: Float
                val animPhase: Float
                val animAmp: Float
                if (shape == FishBodyShape.WHALE) {
                    animMode = 31.0f
                    animPhase = elapsed * (2.2f + f.species.swimSpeed * 5.0f) * speedBoost + f.phase * 4.0f
                    animAmp = 0.24f + 0.08f * speedBoost
                } else {
                    animMode = 29.0f
                    val tailHz = 3.4f + f.species.swimSpeed * 3.8f
                    animPhase = elapsed * tailHz + f.phase * 4.8f
                    animAmp = 0.17f
                }

                GLES20.glUniform3f(uActorTint, f.tintR, f.tintG, f.tintB)
                GLES20.glUniform3f(uActorPos, px, swimY, pz)
                GLES20.glUniform2f(uActorRot, vz * invPodSpeed, vx * invPodSpeed)
                GLES20.glUniform4f(uActorAnim, animPhase, animAmp, f.scale, animMode)
                GLES20.glUniform4f(uActorLook, pitchAng, bankAng, 0f, 0f)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, count)
            }
        }

        // Reset actor shader uniforms cleanly only if any megafauna pod was actually drawn
        if (matBound) {
            GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
            GLES20.glUniform3f(uActorPos, 0f, 0f, 0f)
            GLES20.glUniform2f(uActorRot, 1f, 0f)
            GLES20.glUniform4f(uActorAnim, 0f, 0f, 0f, 0f)
            GLES20.glUniform4f(uActorLook, 0f, 0f, 0f, 0f)
        }
    }

    /**
     * Renders sculpted 3D Bear Territories (GPU mode 32.0 quadruped lumbering walk) and
     * Rabbit Warrens (GPU mode 33.0 energetic hopping & ear wiggle) across all 4 map modes.
     * Uses a single unified culling + kinematics pass with batched Bear & Rabbit draws.
     */
    private fun renderTerrestrialWildlife(elapsed: Float, focusXOverride: Float = targetX) {
        if (distance > 920f) return
        val groups = wildlifeGroups
        if (groups.isEmpty()) return
        if (wildlifeBearVbo == 0 && wildlifeRabbitVbo == 0) return
        val canvasMat = materials[MatId.CANVAS_COLOR] ?: return

        val focusX = focusXOverride
        val focusZ = targetZ
        val baseYArr = wildlifeGroupBaseY
        if (wildlifeVisGroupIdx.size < groups.size) {
            wildlifeVisGroupIdx = IntArray(groups.size)
        }
        val visGroups = wildlifeVisGroupIdx
        var visGroupCount = 0
        var maxAnimals = 0

        for (gi in groups.indices) {
            val g = groups[gi]
            val maxDist = 860f + g.radius
            val dx = g.cx - focusX
            val dz = g.cz - focusZ
            if (dx * dx + dz * dz > maxDist * maxDist) continue
            val centerGroundY = if (gi < baseYArr.size) baseYArr[gi] else WorldGeography.renderedTerrainY(g.cx, g.cz)
            if (!worldExpansion.isSphereVisible(g.cx, centerGroundY + 2f, g.cz, g.radius + 30f)) continue
            visGroups[visGroupCount++] = gi
            maxAnimals += g.animals.size
        }
        if (maxAnimals == 0) return

        ensureActorScratch(maxAnimals)
        val pxArr = actF0; val groundYArr = actF1; val pyArr = actF2; val pzArr = actF3
        val cosArr = actF4; val sinArr = actF5; val shScArr = actF6
        val animPhaseArr = actF7; val animAmpArr = actF8; val scaleArr = actF9
        val pitchArr = actF10; val twitchArr = actF11; val restArr = actF12
        val tintRArr = actF13; val tintGArr = actF14; val tintBArr = actF15
        val isRabbitArr = actB0

        val drawShadows = cowShadowVbo != 0 && distance < 380f
        val allowRabbits = distance <= 760f && wildlifeRabbitVbo != 0 && wildlifeRabbitCount > 0
        val allowBears = wildlifeBearVbo != 0 && wildlifeBearCount > 0
        var visCount = 0
        var shadowCount = 0
        var bearCount = 0
        var rabbitCount = 0

        for (vi in 0 until visGroupCount) {
            val g = groups[visGroups[vi]]
            val gShadowEligible = if (drawShadows) {
                val maxShDist = 420f + g.radius
                val dx = g.cx - focusX
                val dz = g.cz - focusZ
                dx * dx + dz * dz <= maxShDist * maxShDist
            } else false

            for (a in g.animals) {
                val isRabbit = a.species.shape == WildlifeBodyShape.RABBIT
                if (isRabbit) {
                    if (!allowRabbits) continue
                } else {
                    if (!allowBears) continue
                }

                val dir = a.clockwise
                val t = elapsed * a.orbitFreq * dir + a.phase
                val cosT = cos(t)
                val sinT = sin(t)
                val twoT = t * 2.0f + a.phase
                val meander = sin(twoT) * 0.24f
                val dMeander = cos(twoT) * 0.48f
                val px = g.cx + a.localCx + cosT * a.orbitRx + meander * a.orbitRx * 0.30f
                val pz = g.cz + a.localCz + sinT * a.orbitRz
                val vx = (-sinT + dMeander * 0.30f) * a.orbitRx * a.orbitFreq * dir
                val vz = cosT * a.orbitRz * a.orbitFreq * dir
                val invSpeed = 1f / max(1e-5f, sqrt(vx * vx + vz * vz))
                val groundY = WorldGeography.renderedTerrainY(px, pz)

                val idx = visCount++
                pxArr[idx] = px
                groundYArr[idx] = groundY
                pzArr[idx] = pz
                cosArr[idx] = vz * invSpeed
                sinArr[idx] = vx * invSpeed
                scaleArr[idx] = a.scale
                tintRArr[idx] = a.tintR
                tintGArr[idx] = a.tintG
                tintBArr[idx] = a.tintB
                isRabbitArr[idx] = isRabbit

                if (isRabbit) {
                    rabbitCount++
                    val hopCycle = ((elapsed + a.phase * 1.9f) % a.hopPeriod) / a.hopPeriod
                    val hopU = (hopCycle / 0.62f).coerceIn(0f, 1f)
                    val hopArc = if (hopCycle < 0.62f) 4f * hopU * (1f - hopU) else 0f
                    pyArr[idx] = groundY + hopArc * (0.52f * a.scale)
                    pitchArr[idx] = if (hopCycle < 0.62f) -(1f - 2f * hopU) * 0.28f else 0f
                    animPhaseArr[idx] = hopU * 3.1415927f
                    animAmpArr[idx] = hopArc
                    restArr[idx] = if (hopCycle >= 0.62f) 1f else 0f
                    twitchArr[idx] = elapsed * 5.4f + a.phase * 7.3f
                    if (gShadowEligible) {
                        shScArr[idx] = a.scale * (0.34f - hopArc * 0.08f)
                        shadowCount++
                    } else {
                        shScArr[idx] = 0f
                    }
                } else {
                    bearCount++
                    pyArr[idx] = groundY
                    animPhaseArr[idx] = elapsed * (2.35f + a.species.moveSpeed * 3.8f) + a.phase * 4.0f
                    animAmpArr[idx] = 0.23f
                    val sniffWave = sin(elapsed * 0.52f + a.phase * 5.7f)
                    val sniffNorm = ((sniffWave - 0.25f) / 0.75f).coerceIn(0f, 1f)
                    pitchArr[idx] = sniffNorm * sniffNorm * 0.24f
                    twitchArr[idx] = sin(elapsed * 0.85f + a.phase * 3.1f) * 0.11f
                    restArr[idx] = elapsed * 2.1f + a.phase * 2.7f
                    if (gShadowEligible) {
                        shScArr[idx] = a.scale * 0.86f
                        shadowCount++
                    } else {
                        shScArr[idx] = 0f
                    }
                }
            }
        }
        if (visCount == 0) return

        // Pass 0: Soft gliding ground contact shadows beneath visible bears & hopping rabbits
        if (shadowCount > 0) {
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
            GLES20.glDepthMask(false)
            setIsGround(-6f)
            GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
            GLES20.glUniform4f(uActorAnim, 0f, 0f, 0f, 0f)
            GLES20.glUniform4f(uActorLook, 0f, 0f, 0f, 0f)
            bindMainVboPointers(cowShadowVbo)
            for (i in 0 until visCount) {
                val shSc = shScArr[i]
                if (shSc <= 0f) continue
                GLES20.glUniform3f(uActorPos, pxArr[i] + 0.08f * shSc, groundYArr[i] + 0.02f, pzArr[i] + 0.06f * shSc)
                GLES20.glUniform2f(uActorRot, cosArr[i] * shSc, sinArr[i] * shSc)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)
            }
            GLES20.glDepthMask(true)
            GLES20.glDisable(GLES20.GL_BLEND)
        }

        // Pass 1a: Batched Bears (single bearFurMat + VBO bind!)
        setIsGround(0f)
        if (bearCount > 0) {
            val bearFurMat = worldExpansion.getBearFurMat() ?: canvasMat
            bindMaterial(bearFurMat)
            bindMainVboPointers(wildlifeBearVbo)
            for (i in 0 until visCount) {
                if (isRabbitArr[i]) continue
                GLES20.glUniform3f(uActorTint, tintRArr[i], tintGArr[i], tintBArr[i])
                GLES20.glUniform3f(uActorPos, pxArr[i], pyArr[i], pzArr[i])
                GLES20.glUniform2f(uActorRot, cosArr[i], sinArr[i])
                GLES20.glUniform4f(uActorAnim, animPhaseArr[i], animAmpArr[i], scaleArr[i], 32.0f)
                GLES20.glUniform4f(uActorLook, pitchArr[i], twitchArr[i], restArr[i], 0f)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, wildlifeBearCount)
            }
        }

        // Pass 1b: Batched Rabbits (single rabbitFurMat + VBO bind!)
        if (rabbitCount > 0) {
            val rabbitFurMat = worldExpansion.getRabbitFurMat() ?: canvasMat
            bindMaterial(rabbitFurMat)
            bindMainVboPointers(wildlifeRabbitVbo)
            for (i in 0 until visCount) {
                if (!isRabbitArr[i]) continue
                GLES20.glUniform3f(uActorTint, tintRArr[i], tintGArr[i], tintBArr[i])
                GLES20.glUniform3f(uActorPos, pxArr[i], pyArr[i], pzArr[i])
                GLES20.glUniform2f(uActorRot, cosArr[i], sinArr[i])
                GLES20.glUniform4f(uActorAnim, animPhaseArr[i], animAmpArr[i], scaleArr[i], 33.0f)
                GLES20.glUniform4f(uActorLook, pitchArr[i], twitchArr[i], restArr[i], 0f)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, wildlifeRabbitCount)
            }
        }

        // Reset actor shader uniforms cleanly after wildlife pass
        GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
        GLES20.glUniform3f(uActorPos, 0f, 0f, 0f)
        GLES20.glUniform2f(uActorRot, 1f, 0f)
        GLES20.glUniform4f(uActorAnim, 0f, 0f, 0f, 0f)
        GLES20.glUniform4f(uActorLook, 0f, 0f, 0f, 0f)
    }

    private fun smoothstepF(edge0: Float, edge1: Float, x: Float): Float {
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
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
            setIsGround(-6f)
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
        setIsGround(-10f)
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
        setIsGround(-9f)
        bindMaterial(canvasMat)
        GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
        var lastDetBreed = -1
        for (k in 0 until count) {
            val bIdx = breeds[k]
            val vCount = cowDetailVertCounts[bIdx]
            if (vCount <= 0) continue
            if (bIdx != lastDetBreed) {
                bindMainVboPointers(cowDetailVbos[bIdx])
                lastDetBreed = bIdx
            }
            GLES20.glUniform3f(uActorPos, cX[k], cY[k], cZ[k])
            GLES20.glUniform2f(uActorRot, cCos[k], cSin[k])
            GLES20.glUniform4f(uActorAnim, cGait[k], cWalk[k], cDip[k], 10.0f + cSc[k])
            GLES20.glUniform4f(uActorLook, cYaw[k], cLie[k], cBreath[k], cTail[k])
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vCount)
        }
        setIsGround(0f)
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
            setIsGround(-6f)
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
        setIsGround(-9f)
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
        GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
        var lastDetBreed = -1
        for (k in 0 until count) {
            val bIdx = breeds[k]
            val vCount = chickenDetailVertCounts[bIdx]
            if (vCount <= 0) continue
            if (bIdx != lastDetBreed) {
                bindMainVboPointers(chickenDetailVbos[bIdx])
                lastDetBreed = bIdx
            }
            GLES20.glUniform3f(uActorPos, cX[k], cY[k], cZ[k])
            GLES20.glUniform2f(uActorRot, cCos[k], cSin[k])
            GLES20.glUniform4f(uActorAnim, cGait[k], cWalk[k], cPeck[k], 16.0f + cSc[k])
            GLES20.glUniform4f(uActorLook, cYaw[k], cFlap[k], cSit[k], cTail[k])
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vCount)
        }
        setIsGround(0f)
    }

    private fun renderMovingCarriages(dt: Float, canvasMat: MaterialGl) {
        if (carriageWheelsVertCount <= 0 || horseCoatVertCount <= 0) return
        carriageSim.stepAndCull(dt, worldExpansion)
        val count = carriageSim.visCount
        if (count <= 0) return

        val timberDark = materials[MatId.TIMBER_DARK] ?: canvasMat
        val timberBarn = materials[MatId.TIMBER_BARN] ?: canvasMat

        val cType = carriageSim.visType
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
            setIsGround(-6f)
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

        setIsGround(0f)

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
            if (cType[k] != CarriageType.STAGECOACH) continue
            GLES20.glUniform3f(uActorPos, cX[k], 0f, cZ[k])
            GLES20.glUniform2f(uActorRot, cCos[k], cSin[k])
            GLES20.glUniform4f(uActorAnim, sHeave[k], sPitch[k], sRoll[k], 5.0f)
            GLES20.glUniform4f(uActorLook, cHead[k], 0f, 0f, 0f)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, coachWoodVertCount)
        }

        // Pass 3: Covered merchant wagon & open-bed cargo freight wagon oak beds, casks, crates & wagoner coats (mode 5.0)
        bindMaterial(timberBarn)
        bindMainVboPointers(wagonWoodVbo)
        for (k in 0 until count) {
            if (cType[k] != CarriageType.COVERED_WAGON) continue
            GLES20.glUniform3f(uActorPos, cX[k], 0f, cZ[k])
            GLES20.glUniform2f(uActorRot, cCos[k], cSin[k])
            GLES20.glUniform4f(uActorAnim, sHeave[k], sPitch[k], sRoll[k], 5.0f)
            GLES20.glUniform4f(uActorLook, cHead[k], 0f, 0f, 0f)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, wagonWoodVertCount)
        }
        if (cargoWoodVbo != 0 && cargoWoodVertCount > 0) {
            bindMainVboPointers(cargoWoodVbo)
            for (k in 0 until count) {
                if (cType[k] != CarriageType.CARGO_WAGON) continue
                GLES20.glUniform3f(uActorPos, cX[k], 0f, cZ[k])
                GLES20.glUniform2f(uActorRot, cCos[k], cSin[k])
                GLES20.glUniform4f(uActorAnim, sHeave[k], sPitch[k], sRoll[k], 5.0f)
                GLES20.glUniform4f(uActorLook, cHead[k], 0f, 0f, 0f)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, cargoWoodVertCount)
            }
        }

        // Pass 4: Tinted stagecoach painted liveries, covered wagon hoods & cargo wagon burlap grain sacks / cloth bales (mode 5.0)
        bindMaterial(canvasMat)
        GLES20.glUniform4f(uActorLook, 0f, 0f, 0f, 0f)
        bindMainVboPointers(coachLiveryVbo)
        for (k in 0 until count) {
            if (cType[k] != CarriageType.STAGECOACH) continue
            GLES20.glUniform3f(uActorTint, livR[k], livG[k], livB[k])
            GLES20.glUniform3f(uActorPos, cX[k], 0f, cZ[k])
            GLES20.glUniform2f(uActorRot, cCos[k], cSin[k])
            GLES20.glUniform4f(uActorAnim, sHeave[k], sPitch[k], sRoll[k], 5.0f)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, coachLiveryVertCount)
        }
        bindMainVboPointers(wagonCanvasVbo)
        for (k in 0 until count) {
            if (cType[k] != CarriageType.COVERED_WAGON) continue
            GLES20.glUniform3f(uActorTint, livR[k], livG[k], livB[k])
            GLES20.glUniform3f(uActorPos, cX[k], 0f, cZ[k])
            GLES20.glUniform2f(uActorRot, cCos[k], cSin[k])
            GLES20.glUniform4f(uActorAnim, sHeave[k], sPitch[k], sRoll[k], 5.0f)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, wagonCanvasVertCount)
        }
        if (cargoLoadVbo != 0 && cargoLoadVertCount > 0) {
            bindMainVboPointers(cargoLoadVbo)
            for (k in 0 until count) {
                if (cType[k] != CarriageType.CARGO_WAGON) continue
                GLES20.glUniform3f(uActorTint, livR[k], livG[k], livB[k])
                GLES20.glUniform3f(uActorPos, cX[k], 0f, cZ[k])
                GLES20.glUniform2f(uActorRot, cCos[k], cSin[k])
                GLES20.glUniform4f(uActorAnim, sHeave[k], sPitch[k], sRoll[k], 5.0f)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, cargoLoadVertCount)
            }
        }

        // Pass 5: Untinted brass trim, glowing amber lanterns, glass windows, lash ropes & coachman faces/reins (mode 5.0)
        GLES20.glUniform3f(uActorTint, 1f, 1f, 1f)
        bindMainVboPointers(coachTrimVbo)
        for (k in 0 until count) {
            if (cType[k] != CarriageType.STAGECOACH) continue
            GLES20.glUniform3f(uActorPos, cX[k], 0f, cZ[k])
            GLES20.glUniform2f(uActorRot, cCos[k], cSin[k])
            GLES20.glUniform4f(uActorAnim, sHeave[k], sPitch[k], sRoll[k], 5.0f)
            GLES20.glUniform4f(uActorLook, cHead[k], 0f, 0f, 0f)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, coachTrimVertCount)
        }
        bindMainVboPointers(wagonTrimVbo)
        for (k in 0 until count) {
            if (cType[k] != CarriageType.COVERED_WAGON) continue
            GLES20.glUniform3f(uActorPos, cX[k], 0f, cZ[k])
            GLES20.glUniform2f(uActorRot, cCos[k], cSin[k])
            GLES20.glUniform4f(uActorAnim, sHeave[k], sPitch[k], sRoll[k], 5.0f)
            GLES20.glUniform4f(uActorLook, cHead[k], 0f, 0f, 0f)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, wagonTrimVertCount)
        }
        if (cargoTrimVbo != 0 && cargoTrimVertCount > 0) {
            bindMainVboPointers(cargoTrimVbo)
            for (k in 0 until count) {
                if (cType[k] != CarriageType.CARGO_WAGON) continue
                GLES20.glUniform3f(uActorPos, cX[k], 0f, cZ[k])
                GLES20.glUniform2f(uActorRot, cCos[k], cSin[k])
                GLES20.glUniform4f(uActorAnim, sHeave[k], sPitch[k], sRoll[k], 5.0f)
                GLES20.glUniform4f(uActorLook, cHead[k], 0f, 0f, 0f)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, cargoTrimVertCount)
            }
        }

        // Pass 6: Articulated anatomical carriage horses with glossy satin coat shading (uIsGround = -9.0, mode 6.0)
        setIsGround(-9f)
        bindMainVboPointers(horseCoatVbo)
        for (k in 0 until count) {
            GLES20.glUniform3f(uActorTint, horR[k], horG[k], horB[k])
            GLES20.glUniform3f(uActorPos, hX[k], 0f, hZ[k])
            GLES20.glUniform2f(uActorRot, hCos[k], hSin[k])
            GLES20.glUniform4f(uActorAnim, hGait[k], hTrot[k], hBreath[k], 6.0f)
            GLES20.glUniform4f(uActorLook, hYaw[k], hTail[k], hNod[k], hWait[k])
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, horseCoatVertCount)
        }
        setIsGround(0f)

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

        val driftMult = weather.windMult.coerceIn(0.7f, 2.6f)
        val windDrift = 2.60f * driftMult
        val ageStep = dt * (1f + (driftMult - 1f) * 0.35f)
        val riseScale = 4.5f / (1f + (driftMult - 1f) * 0.25f)
        val rainAtten = 0.30f * (1f - weather.rainIntensity * 0.35f)
        var glBound = false

        for (i in smokePuffs.indices) {
            val p = smokePuffs[i]
            p.age = (p.age + ageStep * p.speed) % 1.0f
            val sx = p.origin.x + p.age * weather.windDirX * windDrift
            val sy = p.origin.y + p.age * riseScale
            val sz = p.origin.z + p.age * weather.windDirZ * windDrift
            val sc = 0.55f + p.age * 2.15f
            if (!worldExpansion.isSphereVisible(sx, sy, sz, sc * 1.35f)) continue
            if (!glBound) {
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
                glBound = true
            }
            val fade = sin(p.age * PI.toFloat()).coerceIn(0f, 1f) * rainAtten
            GLES20.glUniform3f(uSmokePos, sx, sy, sz)
            GLES20.glUniform3f(uSmokeScale, sc, sc * 0.82f, sc)
            GLES20.glUniform1f(uSmokeAlpha, fade)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, smokeUnitVertCount)
        }

        if (glBound) {
            GLES20.glDisableVertexAttribArray(aSmokePos)
            GLES20.glDisableVertexAttribArray(aSmokeNorm)
            GLES20.glDepthMask(true)
        }
    }

    private fun renderSkyDome(
        camX: Float, camY: Float, camZ: Float,
        depthTest: Boolean,
        elapsed: Float,
        weather: WeatherState,
        season: SeasonState = SeasonState.DEFAULT_SUMMER
    ) {
        if (skyProgram == 0 || skyQuadVbo == 0) return
        var fx = targetX - camX; var fy = targetY - camY; var fz = targetZ - camZ
        val fl = max(1e-5f, sqrt(fx * fx + fy * fy + fz * fz))
        fx /= fl; fy /= fl; fz /= fl

        var rx = -fz; var rz = fx
        val rl = max(1e-5f, sqrt(rx * rx + rz * rz))
        rx /= rl; rz /= rl

        var ux = -rz * fy
        var uy = rz * fx - rx * fz
        var uz = rx * fy
        if (!fx.isFinite() || !fy.isFinite() || !fz.isFinite() || !rx.isFinite() || !rz.isFinite() ||
            !ux.isFinite() || !uy.isFinite() || !uz.isFinite()
        ) {
            fx = 0f; fy = -0.6f; fz = -0.8f
            rx = 1f; rz = 0f
            ux = 0f; uy = 0.8f; uz = -0.6f
        }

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
        GLES20.glUniform1f(uSkyAspect, viewWidth.toFloat() / max(1, viewHeight).toFloat())
        GLES20.glUniform1f(uSkyTanHalfFov, TAN_HALF_FOV)
        GLES20.glUniform1f(uSkyTime, elapsed)
        GLES20.glUniform4f(uSkyWeatherA, weather.overcast, weather.wetness, weather.snowAccum, weather.fogBoost)
        GLES20.glUniform4f(uSkyWeatherB, weather.lightningFlash, weather.windMult, weather.rainIntensity, weather.snowIntensity)
        GLES20.glUniform4f(uSkySeason, season.spring, season.summer, season.autumn, season.winter)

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
        if (mat.bumpStrength != cachedBumpVal) {
            cachedBumpVal = mat.bumpStrength
            GLES20.glUniform1f(uBump, mat.bumpStrength)
        }
        if (mat.metalness != cachedMetalVal) {
            cachedMetalVal = mat.metalness
            GLES20.glUniform1f(uMetal, mat.metalness)
        }
        if (mat.translucency != cachedTransVal) {
            cachedTransVal = mat.translucency
            GLES20.glUniform1f(uTranslucency, mat.translucency)
        }
        if (mat.diffuseTex != cachedDiffTex) {
            cachedDiffTex = mat.diffuseTex
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, mat.diffuseTex)
        }
        if (mat.bumpRoughTex != cachedBumpTex) {
            cachedBumpTex = mat.bumpRoughTex
            GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, mat.bumpRoughTex)
        }
    }

    private fun enableMainAttribs() {
        GLES20.glEnableVertexAttribArray(aPos)
        GLES20.glEnableVertexAttribArray(aNorm)
        GLES20.glEnableVertexAttribArray(aUv)
        GLES20.glEnableVertexAttribArray(aCol)
    }

    private fun bindMainVboPointers(vboId: Int) {
        if (vboId == cachedMainVbo) return
        cachedMainVbo = vboId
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
        val status = GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER)
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        if (status != GLES20.GL_FRAMEBUFFER_COMPLETE) {
            android.util.Log.w("AnnoGlRenderer", "Shadow FBO incomplete (status=$status), disabling shadow pass")
            if (shadowDepthRb != 0) {
                GLES20.glDeleteRenderbuffers(1, intArrayOf(shadowDepthRb), 0)
                shadowDepthRb = 0
            }
            if (shadowFbo != 0) {
                GLES20.glDeleteFramebuffers(1, intArrayOf(shadowFbo), 0)
                shadowFbo = 0
            }
        }
    }

    private fun compileShader(type: Int, src: String): Int {
        val id = GLES20.glCreateShader(type)
        GLES20.glShaderSource(id, src)
        GLES20.glCompileShader(id)
        val status = IntArray(1)
        GLES20.glGetShaderiv(id, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            android.util.Log.e("AnnoGlRenderer", "Shader compile failed (type=$type): ${GLES20.glGetShaderInfoLog(id)}")
        }
        return id
    }

    private fun linkProgram(vs: String, fs: String): Int {
        val vsId = compileShader(GLES20.GL_VERTEX_SHADER, vs)
        val fsId = compileShader(GLES20.GL_FRAGMENT_SHADER, fs)
        val p = GLES20.glCreateProgram()
        GLES20.glAttachShader(p, vsId)
        GLES20.glAttachShader(p, fsId)
        GLES20.glLinkProgram(p)
        val status = IntArray(1)
        GLES20.glGetProgramiv(p, GLES20.GL_LINK_STATUS, status, 0)
        if (status[0] == 0) {
            android.util.Log.e("AnnoGlRenderer", "Program link failed: ${GLES20.glGetProgramInfoLog(p)}")
        }
        GLES20.glDeleteShader(vsId)
        GLES20.glDeleteShader(fsId)
        return p
    }

    companion object {
        private const val MIN_DISTANCE = 20f
        private const val MAX_DISTANCE = 66000f
        private const val CENTRAL_SEA_MAX_DISTANCE = 215000f
        private const val FOUR_CONTINENTS_MAX_DISTANCE = 275000f
        private const val DONUT_CONTINENT_MAX_DISTANCE = 340000f
        private const val SUPER_MAX_DISTANCE = 195000f
        internal const val EARTH_MAX_DISTANCE = 860000f
        private const val FOV_DEG = 36f
        private val TAN_HALF_FOV = tan((FOV_DEG * 0.5 * PI / 180.0)).toFloat()

        /**
         * Altitude-adaptive perspective clip planes:
         * - Keeps identical ground/village/regional behavior for d <= 25,000
         * - Smoothly tightens far/near ratio from ~160 down to ~10.3 at planetary orbit (d = 860,000),
         *   delivering ~15.5x sharper depth precision and eliminating coastal Z-fighting noise.
         */
        internal fun computeNearClip(d: Float): Float {
            if (d <= 25000f) return max(1.0f, d * 0.025f)
            val t = ((d - 25000f) / 140000f).coerceIn(0f, 1f)
            val s = t * t * (3f - 2f * t)
            val coeff = 0.025f + (0.22f - 0.025f) * s
            return max(1.0f, d * coeff)
        }

        internal fun computeFarClip(d: Float): Float {
            if (d <= 25000f) return max(7200f, d * 4.0f + 14000f)
            val t = ((d - 25000f) / 140000f).coerceIn(0f, 1f)
            val s = t * t * (3f - 2f * t)
            val mult = 4.0f + (2.25f - 4.0f) * s
            return max(7200f, d * mult + 14000f + 6000f * s)
        }

        // Early app-launch background prewarmer: runs strictly at THREAD_PRIORITY_BACKGROUND on a
        // single-flight cancellable executor so Cover & MapSelectionScreen stay locked at 60fps.
        private val prewarmLock = Any()
        private val prewarmCoreExecutor: java.util.concurrent.ExecutorService by lazy {
            java.util.concurrent.Executors.newSingleThreadExecutor { r ->
                Thread({
                    try {
                        Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
                    } catch (_: Throwable) {
                    }
                    r.run()
                }, "PrewarmWorldCore").apply {
                    isDaemon = true
                    priority = Thread.MIN_PRIORITY
                }
            }
        }
        @Volatile private var foregroundLoadingActive = false
        @Volatile private var prewarmCoreThread: Thread? = null
        @Volatile private var prewarmVillageThread: Thread? = null
        @Volatile private var prewarmVillageMeshThread: Thread? = null
        @Volatile private var prewarmWorldPbrThread: Thread? = null
        @Volatile private var prewarmMapMode: WorldMapMode = WorldMapMode.NINE_CONTINENTS
        @Volatile private var prewarmGen: Int = 0
        @Volatile private var cachedVillageMesh: VillageMeshData? = null
        @Volatile private var cachedGateDoorMeshes: CitadelGateDoorMeshes? = null
        @Volatile private var prewarmVillageData: PreparedVillage? = null
        @Volatile private var prewarmWorldPbrData: WorldPbrBitmaps? = null
        @Volatile private var prewarmWorldData: WorldExpansionData? = null
        @Volatile private var prewarmCoreWorldData: WorldCoreData? = null
        @Volatile private var prewarmStage1Data: WorldDetailBatch? = null
        @Volatile private var prewarmStage2Data: WorldDetailBatch? = null
        @Volatile private var prewarmVillageBuilding = false
        @Volatile private var prewarmVillageFailCount = 0
        @Volatile private var prewarmVillageFailed = false
        @Volatile private var prewarmWorldPbrBuilding = false
        @Volatile private var prewarmWorldBuilding = false
        @Volatile private var prewarmCoreBuilding = false
        @Volatile private var prewarmWorldFailed = false

        private fun detectEmulator(): Boolean {
            val fp = android.os.Build.FINGERPRINT.lowercase()
            val hw = android.os.Build.HARDWARE.lowercase()
            val prod = android.os.Build.PRODUCT.lowercase()
            val model = android.os.Build.MODEL.lowercase()
            return fp.contains("generic") || fp.contains("emulator") ||
                hw.contains("ranchu") || hw.contains("goldfish") || hw.contains("cutf") ||
                prod.contains("sdk") || prod.contains("emulator") || prod.contains("cutf") ||
                model.contains("emulator") || model.contains("android sdk built for")
        }

        fun syncPrewarmForMapMode(mode: WorldMapMode, clearForeground: Boolean = true) {
            if (clearForeground) {
                foregroundLoadingActive = false
            }
            synchronized(prewarmLock) {
                if (prewarmMapMode != mode) {
                    prewarmMapMode = mode
                    prewarmGen++
                    prewarmCoreWorldData?.let { core ->
                        if (!core.bathyBitmap.isRecycled) core.bathyBitmap.recycle()
                        core.pbrBitmaps?.let { WorldPbrTextures.recycleBitmaps(it) }
                    }
                    prewarmWorldData?.let { data ->
                        if (!data.bathyBitmap.isRecycled) data.bathyBitmap.recycle()
                    }
                    prewarmCoreWorldData = null
                    prewarmStage1Data = null
                    prewarmStage2Data = null
                    prewarmWorldData = null
                    prewarmWorldFailed = false
                    prewarmCoreBuilding = false
                    prewarmWorldBuilding = false
                }
            }
        }

        /**
         * Immediately promotes any in-flight background prewarm threads to foreground priority
         * and starts map-independent Village + World PBR builds at full speed the instant the user
         * taps "Enter Map", eliminating priority inversion and EGL-init idle time!
         */
        fun isForegroundWorldActive(): Boolean = foregroundLoadingActive

        fun requestMapModeNonBlocking(mode: WorldMapMode) {
            if (WorldGeography.trySetMapModeNonBlocking(mode)) return
            Thread({
                try {
                    WorldGeography.setMapMode(mode)
                } catch (_: Throwable) {
                }
            }, "MapModeSwitchWorker").apply {
                isDaemon = true
                start()
            }
        }

        fun promotePrewarmToForeground(context: Context, mode: WorldMapMode) {
            val appCtx = context.applicationContext
            foregroundLoadingActive = true
            prewarmVillageFailed = false
            prewarmVillageFailCount = 0
            syncPrewarmForMapMode(mode, clearForeground = false)
            requestMapModeNonBlocking(mode)
            try {
                prewarmCoreThread?.priority = Thread.NORM_PRIORITY
                prewarmVillageThread?.priority = Thread.NORM_PRIORITY
                prewarmVillageMeshThread?.priority = Thread.NORM_PRIORITY
                prewarmWorldPbrThread?.priority = Thread.NORM_PRIORITY
            } catch (_: Throwable) {
            }
            WorldExpansionRenderer.promoteActivePrewarmWorkers()
            prewarmVillage(appCtx, foreground = true)
            prewarmWorldPbr(appCtx, foreground = true)
        }

        /**
         * Prewarms village textures/mesh, World PBR textures & the chosen map mode's Core + Stage 1 + Stage 2
         * gently in the background while the user rests on a map in MapSelectionScreen.
         */
        fun prewarmForMapMode(context: Context, mode: WorldMapMode) {
            val appCtx = context.applicationContext
            syncPrewarmForMapMode(mode, clearForeground = true)
            prewarmVillage(appCtx, foreground = false)
            prewarmCoreAndInitialStages(mode)
        }

        /**
         * Lightweight launch-time prewarm called from MainActivity.onCreate():
         * only prewarms map-independent village assets & PBR at background priority so the Cover
         * and MapSelection screens never stutter or waste CPU building an unselected map.
         */
        fun prewarm(context: Context) {
            val appCtx = context.applicationContext
            prewarmVillage(appCtx, foreground = false)
        }

        private fun prewarmWorldPbr(appCtx: Context, foreground: Boolean = false) {
            // Only pre-build World PBR bitmaps alongside un-uploaded village bitmaps on devices with >= 384MB heap
            if (Runtime.getRuntime().maxMemory() < 384L * 1024L * 1024L) return
            synchronized(prewarmLock) {
                if (prewarmWorldPbrData != null || prewarmWorldPbrBuilding) {
                    if (foreground) {
                        try {
                            prewarmWorldPbrThread?.priority = Thread.NORM_PRIORITY
                        } catch (_: Throwable) {
                        }
                    }
                    return
                }
                prewarmWorldPbrBuilding = true
            }
            val res = appCtx.resources
            val isFg = foreground || foregroundLoadingActive
            Thread({
                prewarmWorldPbrThread = Thread.currentThread()
                try {
                    Process.setThreadPriority(
                        if (isFg || foregroundLoadingActive) Process.THREAD_PRIORITY_DEFAULT
                        else Process.THREAD_PRIORITY_BACKGROUND
                    )
                } catch (_: Throwable) {
                }
                try {
                    val bmps = WorldPbrTextures.generateBitmaps(res)
                    synchronized(prewarmLock) {
                        if (prewarmWorldPbrData == null) {
                            prewarmWorldPbrData = bmps
                        } else {
                            WorldPbrTextures.recycleBitmaps(bmps)
                        }
                    }
                } catch (t: Throwable) {
                    android.util.Log.e("AnnoGlRenderer", "Prewarm World PBR failed", t)
                } finally {
                    prewarmWorldPbrThread = null
                    synchronized(prewarmLock) {
                        prewarmWorldPbrBuilding = false
                    }
                }
            }, "PrewarmWorldPbr").apply {
                isDaemon = true
                priority = if (isFg) Thread.NORM_PRIORITY else Thread.MIN_PRIORITY
                start()
            }
        }

        private fun prewarmCoreAndInitialStages(targetMode: WorldMapMode = WorldGeography.currentMapMode) {
            val startedMode: WorldMapMode
            val startedGen: Int
            synchronized(prewarmLock) {
                if (prewarmMapMode == targetMode && (prewarmCoreWorldData != null || prewarmCoreBuilding)) return
                prewarmCoreBuilding = true
                startedMode = targetMode
                prewarmMapMode = startedMode
                startedGen = prewarmGen
            }
            prewarmCoreExecutor.execute {
                prewarmCoreThread = Thread.currentThread()
                try {
                    Process.setThreadPriority(
                        if (foregroundLoadingActive) Process.THREAD_PRIORITY_DEFAULT
                        else Process.THREAD_PRIORITY_BACKGROUND
                    )
                } catch (_: Throwable) {
                }
                fun isStale(): Boolean = prewarmGen != startedGen || prewarmMapMode != startedMode
                try {
                    if (isStale() || foregroundLoadingActive) return@execute
                    val core = WorldGeography.runInMapMode(startedMode) {
                        if (isStale()) null else WorldExpansionRenderer.buildCoreGeometryForPrewarm { isStale() }
                    }
                    if (core == null || isStale()) {
                        if (core != null && !core.bathyBitmap.isRecycled) core.bathyBitmap.recycle()
                        return@execute
                    }
                    var accepted = false
                    synchronized(prewarmLock) {
                        if (!isStale()) {
                            prewarmCoreWorldData = core
                            accepted = true
                        }
                    }
                    if (!accepted) {
                        if (!core.bathyBitmap.isRecycled) core.bathyBitmap.recycle()
                        return@execute
                    }
                    // If foreground loading is active, hand off immediately so foreground runs parallel Stage 1 + Stage 2!
                    if (isStale() || foregroundLoadingActive) return@execute
                    // Otherwise run Stage 1 and Stage 2 gently in background while user stays on MapSelectionScreen
                    try {
                        val s1 = WorldGeography.runInMapMode(startedMode) {
                            if (isStale() || foregroundLoadingActive) null
                            else WorldExpansionRenderer.buildPropsAndSettlementsBatch(isBackgroundPrewarm = true)
                        }
                        if (s1 != null) {
                            synchronized(prewarmLock) {
                                if (!isStale()) {
                                    prewarmStage1Data = s1
                                }
                            }
                        }
                    } catch (t: Throwable) {
                        android.util.Log.e("AnnoGlRenderer", "Prewarm Stage 1 failed", t)
                    }
                    if (isStale() || foregroundLoadingActive) return@execute
                    try {
                        val s2 = WorldGeography.runInMapMode(startedMode) {
                            if (isStale() || foregroundLoadingActive) null
                            else WorldExpansionRenderer.buildAureliaZonesBatch()
                        }
                        if (s2 != null) {
                            synchronized(prewarmLock) {
                                if (!isStale()) {
                                    prewarmStage2Data = s2
                                }
                            }
                        }
                    } catch (t: Throwable) {
                        android.util.Log.e("AnnoGlRenderer", "Prewarm Stage 2 failed", t)
                    }
                } catch (t: Throwable) {
                    android.util.Log.e("AnnoGlRenderer", "Prewarm core geometry failed", t)
                } finally {
                    prewarmCoreThread = null
                    synchronized(prewarmLock) {
                        if (prewarmGen == startedGen && prewarmMapMode == startedMode) {
                            prewarmCoreBuilding = false
                        }
                    }
                }
            }
        }

        private fun prewarmVillage(appCtx: Context, foreground: Boolean = false) {
            synchronized(prewarmLock) {
                if (prewarmVillageData != null) {
                    // Village already ready; ensure World PBR textures are prewarmed too!
                    prewarmWorldPbr(appCtx, foreground = foreground)
                    return
                }
                if (prewarmVillageBuilding) {
                    if (foreground) {
                        try {
                            prewarmVillageThread?.priority = Thread.NORM_PRIORITY
                            prewarmVillageMeshThread?.priority = Thread.NORM_PRIORITY
                        } catch (_: Throwable) {
                        }
                    }
                    return
                }
                prewarmVillageBuilding = true
            }
            val isFg = foreground || foregroundLoadingActive
            Thread({
                prewarmVillageThread = Thread.currentThread()
                try {
                    Process.setThreadPriority(
                        if (isFg || foregroundLoadingActive) Process.THREAD_PRIORITY_DEFAULT
                        else Process.THREAD_PRIORITY_BACKGROUND
                    )
                } catch (_: Throwable) {
                }
                try {
                    var builtVillage: VillageMeshData? = cachedVillageMesh
                    var meshErr: Throwable? = null
                    val meshThread = if (builtVillage == null) {
                        Thread({
                            prewarmVillageMeshThread = Thread.currentThread()
                            try {
                                Process.setThreadPriority(
                                    if (isFg || foregroundLoadingActive) Process.THREAD_PRIORITY_DEFAULT
                                    else Process.THREAD_PRIORITY_BACKGROUND
                                )
                            } catch (_: Throwable) {
                            }
                            try {
                                builtVillage = AnnoVillageBuilder().buildVillage().also { cachedVillageMesh = it }
                            } catch (t: Throwable) {
                                meshErr = t
                            } finally {
                                prewarmVillageMeshThread = null
                            }
                        }, "AnnoVillageMeshWorker").apply {
                            isDaemon = true
                            priority = if (isFg) Thread.NORM_PRIORITY else Thread.MIN_PRIORITY
                            start()
                        }
                    } else null
                    val bitmaps = AnnoVillageTextures.generateAllBitmaps(appCtx.resources)
                    meshThread?.join()
                    val err = meshErr
                    if (err != null) throw err
                    val village = builtVillage ?: cachedVillageMesh ?: AnnoVillageBuilder().buildVillage().also { cachedVillageMesh = it }
                    synchronized(prewarmLock) {
                        prewarmVillageData = PreparedVillage(village, bitmaps)
                        prewarmVillageFailCount = 0
                        prewarmVillageFailed = false
                    }
                    // Immediately start prewarming World PBR textures (reusing the cached meadow PBR!)
                    prewarmWorldPbr(appCtx, foreground = isFg || foregroundLoadingActive)
                } catch (t: Throwable) {
                    android.util.Log.e("AnnoGlRenderer", "Village build failed", t)
                    synchronized(prewarmLock) {
                        prewarmVillageFailCount++
                        if (prewarmVillageFailCount >= 2) {
                            prewarmVillageFailed = true
                        }
                    }
                    System.gc()
                } finally {
                    prewarmVillageThread = null
                    synchronized(prewarmLock) {
                        prewarmVillageBuilding = false
                    }
                }
            }, "AnnoVillageBuilder").apply {
                isDaemon = true
                priority = if (isFg) Thread.NORM_PRIORITY else Thread.MIN_PRIORITY
                start()
            }
        }

        private fun prewarmWorld(appCtx: Context) {
            val startedMode: WorldMapMode
            val startedGen: Int
            synchronized(prewarmLock) {
                if (prewarmWorldData != null || prewarmWorldBuilding || prewarmWorldFailed) return
                prewarmWorldBuilding = true
                startedMode = WorldGeography.currentMapMode
                prewarmMapMode = startedMode
                startedGen = prewarmGen
            }
            Thread({
                Process.setThreadPriority(Process.THREAD_PRIORITY_DEFAULT)
                try {
                    val data = WorldExpansionRenderer.buildWorldData(appCtx.resources)
                    synchronized(prewarmLock) {
                        if (prewarmGen == startedGen && prewarmMapMode == startedMode && WorldGeography.currentMapMode == startedMode) {
                            prewarmWorldData = data
                        }
                    }
                } catch (t: Throwable) {
                    android.util.Log.e("AnnoGlRenderer", "World expansion build failed", t)
                    synchronized(prewarmLock) {
                        if (prewarmGen == startedGen && prewarmMapMode == startedMode) {
                            prewarmWorldFailed = true
                        }
                    }
                } finally {
                    synchronized(prewarmLock) {
                        if (prewarmGen == startedGen && prewarmMapMode == startedMode) {
                            prewarmWorldBuilding = false
                        }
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

        private fun claimPrewarmedWorldPbr(): WorldPbrBitmaps? = synchronized(prewarmLock) {
            val p = prewarmWorldPbrData
            prewarmWorldPbrData = null
            p
        }

        private fun claimPrewarmedWorld(): WorldExpansionData? = synchronized(prewarmLock) {
            if (prewarmMapMode != WorldGeography.currentMapMode) return@synchronized null
            val w = prewarmWorldData
            prewarmWorldData = null
            w
        }

        private fun claimPrewarmedCoreWorld(expectedMode: WorldMapMode = WorldGeography.currentMapMode): WorldCoreData? = synchronized(prewarmLock) {
            if (prewarmMapMode != expectedMode) return@synchronized null
            val c = prewarmCoreWorldData
            prewarmCoreWorldData = null
            c
        }

        private fun claimPrewarmedStage1(expectedMode: WorldMapMode = WorldGeography.currentMapMode): WorldDetailBatch? = synchronized(prewarmLock) {
            if (prewarmMapMode != expectedMode) return@synchronized null
            val b = prewarmStage1Data
            prewarmStage1Data = null
            b
        }

        private fun claimPrewarmedStage2(expectedMode: WorldMapMode = WorldGeography.currentMapMode): WorldDetailBatch? = synchronized(prewarmLock) {
            if (prewarmMapMode != expectedMode) return@synchronized null
            val b = prewarmStage2Data
            prewarmStage2Data = null
            b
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
            uniform vec4 uSeason;
            varying vec2 vNdc;

            vec3 acesFilm(vec3 x) {
                return clamp((x * (2.51 * x + 0.03)) / (x * (2.43 * x + 0.59) + 0.14), 0.0, 1.0);
            }

            vec3 fastGamma(vec3 c) {
                vec3 s1 = sqrt(max(c, vec3(0.0)));
                return s1 * 0.855 + sqrt(s1) * 0.145;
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

            float cloudFbm2(vec2 p) {
                mat2 m = mat2(0.80, -0.60, 0.60, 0.80);
                return 0.66 * cloudNoise(p) + 0.34 * cloudNoise(m * p * 2.05);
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
                vec3 mieHaloCol = vec3(0.42, 0.34, 0.20);
                vec3 sunDiscCol = vec3(0.95, 0.85, 0.62);

                if (uSeason.y < 0.999) {
                    float sSp = uSeason.x;
                    float sSu = uSeason.y;
                    float sAu = uSeason.z;
                    float sWi = uSeason.w;
                    zenith = vec3(0.19, 0.36, 0.61) * sSp + zenith * sSu + vec3(0.17, 0.24, 0.42) * sAu + vec3(0.22, 0.33, 0.49) * sWi;
                    midSky = vec3(0.45, 0.58, 0.72) * sSp + midSky * sSu + vec3(0.48, 0.44, 0.47) * sAu + vec3(0.46, 0.55, 0.66) * sWi;
                    horizon = vec3(0.68, 0.71, 0.75) * sSp + horizon * sSu + vec3(0.76, 0.55, 0.38) * sAu + vec3(0.68, 0.75, 0.84) * sWi;
                    mieHaloCol = vec3(0.45, 0.38, 0.28) * sSp + mieHaloCol * sSu + vec3(0.60, 0.33, 0.14) * sAu + vec3(0.32, 0.38, 0.48) * sWi;
                    sunDiscCol = vec3(0.98, 0.90, 0.72) * sSp + sunDiscCol * sSu + vec3(1.10, 0.72, 0.38) * sAu + vec3(0.84, 0.90, 1.00) * sWi;
                }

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
                sky += mieHaloCol * s6 * sunVis;
                sky += sunDiscCol * s96 * (sunVis * sunVis);

                // Volumetric scrolling cloud canopy & storm lightning underbelly glow
                if (wOvercast > 0.01 && dir.y > 0.01) {
                    vec2 domeUv = dir.xz / (dir.y + 0.26);
                    vec2 drift = vec2(uSkyTime * 0.022 * wWind, uSkyTime * 0.011 * wWind);
                    float c1 = cloudFbm(domeUv * 1.35 + drift);
                    float c2 = cloudFbm2(domeUv * 2.85 - drift * 1.35 + vec2(4.2, 1.7));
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
                gl_FragColor = vec4(fastGamma(clamp(mapped, 0.0, 1.0)), 1.0);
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

        private val MAIN_VS: String = buildString {
            append("""
            precision highp float;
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
                    } else if (uActorAnim.w < 18.5) {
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
""")
            append("""
                    } else if (uActorAnim.w < 19.5) {
                        // Sword-Only Royal Infantrymen (19.0): martial sword-swinging training slashes,
                        // torso twist, forward lunge & empty left balance-arm counter-swing!
                        float bone = floor(aUv.y * 0.1 + 0.05);
                        float swingPitch = uActorAnim.x;
                        float swingCross = uActorAnim.y;
                        float torsoTwist = uActorAnim.z;
                        float lunge = uActorLook.x;
                        float breath = uActorLook.y;
                        float headYaw = uActorLook.z;
                        float slashRoll = uActorLook.w;

                        vec3 hipPiv = vec3(0.0, 0.72, 0.0);
                        float torsoLean = lunge * 0.16 + breath * 0.014;
                        float dipY = -lunge * 0.052 + breath * 0.006;
                        float shiftZ = lunge * 0.072;

                        if (bone < 0.5) {
                            float tHip = clamp(lp.y / 0.72, 0.0, 1.0);
                            lp.y += dipY * tHip;
                            lp.z += shiftZ * tHip;
                        } else if (bone < 1.5) {
                            float headW = smoothstep(1.22, 1.32, lp.y);
                            if (headW > 0.001) {
                                vec3 neckPiv = vec3(0.0, 1.24, 0.0);
                                vec3 hRel = rotY(lp - neckPiv, headYaw * headW);
                                ln = rotY(ln, headYaw * headW);
                                lp = neckPiv + hRel;
                            }
                            vec3 tRel = lp - hipPiv;
                            tRel = rotX(tRel, torsoLean); ln = rotX(ln, torsoLean);
                            tRel = rotY(tRel, torsoTwist); ln = rotY(ln, torsoTwist);
                            lp = hipPiv + tRel + vec3(0.0, dipY, shiftZ);
                        } else if (bone < 2.5) {
                            vec3 lShPiv = vec3(0.21, 1.18, 0.0);
                            vec3 aRel = lp - lShPiv;
                            float counterPitch = -swingPitch * 0.28 + lunge * 0.26;
                            float counterOut = 0.14 + abs(swingCross) * 0.26 + lunge * 0.18;
                            aRel = rotZ(aRel, counterOut); ln = rotZ(ln, counterOut);
                            aRel = rotX(aRel, counterPitch); ln = rotX(ln, counterPitch);
                            lp = lShPiv + aRel;

                            vec3 tRel = lp - hipPiv;
                            tRel = rotX(tRel, torsoLean); ln = rotX(ln, torsoLean);
                            tRel = rotY(tRel, torsoTwist); ln = rotY(ln, torsoTwist);
                            lp = hipPiv + tRel + vec3(0.0, dipY, shiftZ);
                        } else {
                            vec3 rShPiv = vec3(-0.21, 1.18, 0.0);
                            vec3 sRel = lp - rShPiv;
                            sRel = rotX(sRel, swingPitch); ln = rotX(ln, swingPitch);
                            sRel = rotZ(sRel, slashRoll); ln = rotZ(ln, slashRoll);
                            sRel = rotY(sRel, swingCross); ln = rotY(ln, swingCross);
                            lp = rShPiv + sRel;

                            vec3 tRel = lp - hipPiv;
                            tRel = rotX(tRel, torsoLean); ln = rotX(ln, torsoLean);
                            tRel = rotY(tRel, torsoTwist); ln = rotY(ln, torsoTwist);
                            lp = hipPiv + tRel + vec3(0.0, dipY, shiftZ);
                        }
                    } else if (uActorAnim.w < 20.5) {
                        // Ultra-Detailed Human Royal Spearmen / Pikemen (20.0):
                        // Braced knee-flex lunge, head counter-stabilization & sentry look, shoulder-anchored pauldrons/arms,
                        // two-handed sliding ash-spear thrust drive & fluttering spear pennant tassel!
                        float bone = floor(aUv.y * 0.1 + 0.05);
                        float thrust = uActorAnim.x;
                        float spearPitch = uActorAnim.y;
                        float lunge = uActorAnim.z;
                        float breath = uActorLook.x;
                        float idleLook = uActorLook.y;

                        vec3 hipPiv = vec3(0.0, 0.86, 0.0);
                        vec3 neckPiv = vec3(0.0, 1.49, 0.005);
                        vec3 gripPiv = vec3(-0.145, 1.112, 0.150);
                        float torsoLean = lunge * 0.16 + breath * 0.012;
                        float torsoTwist = -0.20 + lunge * 0.32;
                        float dipY = -lunge * 0.065 + breath * 0.005;
                        float shiftZ = lunge * 0.105;

                        if (bone < 0.5) {
                            // Bone 0: Ground-planted armored boots & greaves with athletic knee-flex lunge
                            float tHip = smoothstep(0.07, 0.86, lp.y);
                            float kneeFlex = sin(tHip * 3.14159) * lunge * 0.045;
                            lp.y += dipY * tHip;
                            lp.z += shiftZ * tHip + kneeFlex;
                        } else if (bone < 1.5) {
                            // Bone 1: Sculpted cuirass, face, glossy eyes & crested Morion helm + counter-stabilized head!
                            float wHead = smoothstep(1.44, 1.54, lp.y);
                            if (wHead > 0.001) {
                                // Subtle plume breeze flutter on trailing Morion feather plume
                                if (lp.y > 1.80 && lp.z < -0.14) {
                                    float pW = smoothstep(-0.14, -0.34, lp.z);
                                    lp.x += sin(uWindTime * 5.2 + lp.z * 8.0) * 0.016 * pW;
                                    lp.z -= max(lunge, 0.0) * 0.03 * pW;
                                }
                                float headYaw = (-torsoTwist * 0.82 + idleLook) * wHead;
                                float headPitch = (-torsoLean * 0.55 + spearPitch * 0.12) * wHead;
                                vec3 hRel = lp - neckPiv;
                                hRel = rotX(hRel, headPitch); ln = rotX(ln, headPitch);
                                hRel = rotY(hRel, headYaw); ln = rotY(ln, headYaw);
                                lp = neckPiv + hRel;
                            }
                            vec3 tRel = lp - hipPiv;
                            tRel = rotX(tRel, torsoLean); ln = rotX(ln, torsoLean);
                            tRel = rotY(tRel, torsoTwist); ln = rotY(ln, torsoTwist);
                            lp = hipPiv + tRel + vec3(0.0, dipY, shiftZ);
                        } else if (bone < 2.5) {
                            // Bone 2: Shoulder-anchored left pauldron & forward guiding arm sliding along the spear shaft!
                            float wLeft = smoothstep(0.10, 0.42, lp.z) * smoothstep(1.34, 1.16, lp.y);
                            vec3 aRel = rotX(lp - gripPiv, spearPitch);
                            vec3 slidePos = gripPiv + aRel + vec3(0.0, -sin(spearPitch) * thrust * 0.26, cos(spearPitch) * thrust * 0.32);
                            lp = mix(lp, slidePos, wLeft);
                            ln = rotX(ln, spearPitch * wLeft);
                            vec3 tRel = lp - hipPiv;
                            tRel = rotX(tRel, torsoLean); ln = rotX(ln, torsoLean);
                            tRel = rotY(tRel, torsoTwist); ln = rotY(ln, torsoTwist);
                            lp = hipPiv + tRel + vec3(0.0, dipY, shiftZ);
                        } else {
                            // Bone 3: Shoulder-anchored right pauldron/arm + rigid 2.45m Ash Spear & fluttering Pennant Tassel!
                            vec3 rShPiv = vec3(-0.21, 1.38, 0.00);
                            float inArmBox = step(-0.15, lp.z) * step(lp.z, 0.13) * max(step(1.16, lp.y), step(lp.x, -0.185));
                            float armBlend = smoothstep(0.08, 0.34, length(lp - rShPiv)) * smoothstep(1.32, 1.12, lp.y);
                            float wDrive = mix(1.0, armBlend, inArmBox);

                            // Organic pennant tassel wind wave + thrust drag trail!
                            float isPennant = step(1.18, lp.z) * step(lp.z, 1.49) * step(lp.y, 1.28) * step(0.98, lp.y);
                            if (isPennant > 0.5) {
                                float tipW = smoothstep(1.28, 1.04, lp.y);
                                float wave = sin(uWindTime * 7.5 + lp.z * 9.0 + lp.y * 6.0) * (0.018 + abs(thrust) * 0.025);
                                lp.x += wave * tipW;
                                lp.z -= (0.04 + max(thrust, 0.0) * 0.10) * tipW;
                            }

                            vec3 sRel = rotX(lp - gripPiv, spearPitch);
                            vec3 drivenPos = gripPiv + sRel + vec3(0.0, -sin(spearPitch) * thrust * 0.52, cos(spearPitch) * thrust * 0.62);
                            lp = mix(lp, drivenPos, wDrive);
                            ln = rotX(ln, spearPitch * wDrive);
                            vec3 tRel = lp - hipPiv;
                            tRel = rotX(tRel, torsoLean); ln = rotX(ln, torsoLean);
                            tRel = rotY(tRel, torsoTwist); ln = rotY(ln, torsoTwist);
                            lp = hipPiv + tRel + vec3(0.0, dipY, shiftZ);
                        }
                    } else if (uActorAnim.w < 21.5) {
                        // Ultra-Detailed Human Archers (21.0): Sideways stance twist + head counter-rotation sighting,
                        // bending yew bow limbs, taut V-bowstring pull, shoulder-anchored right draw arm & flying 3D arrow!
                        float bone = floor(aUv.y * 0.1 + 0.05);
                        if (bone > 3.5) {
                            // Bone 4: Standalone 3D flying arrow pitched smoothly along its parabolic velocity vector!
                            float aPitch = uActorAnim.x;
                            lp = rotX(lp, aPitch);
                            ln = rotX(ln, aPitch);
                        } else {
                            float draw = uActorAnim.x;
                            float bowPitch = uActorAnim.y;
                            float recoil = uActorAnim.z;
                            float breath = uActorLook.x;
                            float idleLook = uActorLook.y;
                            float nockVis = uActorLook.z;
                            vec3 hipPiv = vec3(0.0, 0.86, 0.0);
                            float stanceTwist = -0.42 * draw; // Authentic open sideways archery draw stance!
                            float braceDip = -0.014 * draw + breath * 0.005;

                            if (bone < 0.5) {
                                // Bone 0: Grounded athletic legs & folded-cuff boots bracing subtly into the draw
                                float tHip = smoothstep(0.10, 0.86, aPos.y);
                                lp.y += braceDip * tHip;
                                lp.z -= 0.018 * draw * tHip;
                            } else if (bone < 1.5) {
                                // Bone 1: Torso twists sideways while Head counter-rotates cleanly to sight down the arrow!
                                float wHead = smoothstep(1.43, 1.53, aPos.y);
                                vec3 neckPiv = vec3(0.0, 1.48, 0.005);
                                float headYaw = -stanceTwist + idleLook;
                                float headTilt = -0.055 * draw;
                                vec3 hRel = rotZ(lp - neckPiv, headTilt);
                                hRel = rotY(hRel, headYaw);
                                vec3 hNrm = rotY(rotZ(ln, headTilt), headYaw);
                                lp = mix(lp, neckPiv + hRel, wHead);
                                ln = normalize(mix(ln, hNrm, wHead));

                                // Subtle chest breathing expansion
                                float wChest = smoothstep(0.95, 1.24, aPos.y) * (1.0 - wHead);
                                lp.z += breath * 0.0045 * wChest * sign(aPos.z + 0.001);

                                vec3 tRel = rotY(lp - hipPiv, stanceTwist);
                                ln = rotY(ln, stanceTwist);
                                lp = hipPiv + tRel + vec3(0.0, braceDip, -0.018 * draw);
                            } else if (bone < 2.5) {
                                // Bone 2: Left extended bow arm + bending 11-ring yew longbow + dynamic V-shaped bowstring!
                                float dyBow = abs(aPos.y - 1.38);
                                float isString = step(abs(aPos.z - 0.365), 0.015) * step(abs(aPos.x - 0.08), 0.018);
                                float isLimb = step(0.378, aPos.z) * step(0.14, dyBow) * (1.0 - isString);
                                float limbU = clamp((dyBow - 0.14) / 0.62, 0.0, 1.0);
                                float limbFlex = (0.145 * draw - 0.022 * sin(recoil * 18.0) * recoil) * (limbU * limbU);
                                float strCenter = max(0.0, 1.0 - dyBow / 0.76);
                                float strPull = strCenter * (0.31 * draw - 0.024 * sin(recoil * 24.0) * recoil)
                                    + (1.0 - strCenter) * (0.145 * draw);
                                lp.z -= isLimb * limbFlex + isString * strPull;

                                vec3 bPiv = vec3(0.20, 1.38, 0.01);
                                float effPitch = bowPitch - recoil * 0.09;
                                vec3 bRel = rotX(lp - bPiv, effPitch);
                                ln = rotX(ln, effPitch);
                                lp = bPiv + bRel + vec3(0.0, braceDip, -0.018 * draw);
                            } else {
                                // Bone 3: Shoulder-anchored right drawing arm + nocked bodkin arrow pulling back to jawline!
                                // Hide nocked arrow cleanly while live arrow is flying through the air!
                                float isNockArrow = step(0.352, aPos.z) * step(abs(aPos.x - 0.072), 0.038);
                                if (isNockArrow > 0.5 && nockVis < 0.5) {
                                    lp = vec3(0.052, 1.385, 0.35);
                                }
                                float wPull = smoothstep(0.02, 0.28, aPos.z);
                                float wElbow = smoothstep(0.02, 0.18, aPos.z) * (1.0 - smoothstep(0.22, 0.35, aPos.z));
                                vec3 dPiv = vec3(-0.20, 1.38, 0.0);
                                vec3 dRel = rotX(lp - dPiv, bowPitch);
                                ln = rotX(ln, bowPitch);
                                float pullZ = (-0.31 * draw - 0.11 * recoil) * wPull;
                                float pullX = (-0.065 * recoil * wPull) - 0.045 * draw * wElbow;
                                float pullY = 0.025 * draw * wElbow;
                                // Keep right shoulder root rotating cleanly with torso stanceTwist!
                                vec3 shOff = rotY(dPiv - hipPiv, stanceTwist) - (dPiv - hipPiv);
                                lp = dPiv + dRel + shOff * (1.0 - wPull * 0.75) + vec3(pullX, braceDip + pullY, pullZ - 0.018 * draw);
                            }
                        }
                    } else if (uActorAnim.w < 22.5) {
                        // Imperial Mounted Cavalry (22.0): Realistic Multi-Joint Equine Biomechanics (4-beat gallop, knee/hock/fetlock flexion,
                        // hurdle bascule, spine gather, independent poll flexion, wind-rippled mane/tail/cape & two-point rider jumping seat!)
                        float bone = floor(aUv.y * 0.1 + 0.05);
                        float phi = uActorAnim.x;
                        float gallop = uActorAnim.y;
                        float bank = uActorAnim.z;
                        float lancePitch = uActorLook.x;
                        float jumpPitch = uActorLook.y;
                        float jumpArc = uActorLook.z * gallop;
                        float idlePaw = uActorLook.z * (1.0 - gallop);
                        float jumpPhase = uActorLook.w;

                        float runMix = gallop * (1.0 - jumpArc * 0.72);
                        float idleBreath = sin(phi) * 0.012 * (1.0 - gallop);
                        float bounce = (sin(phi) * 0.092 + sin(phi * 2.0 - 0.6) * 0.022) * runMix + idleBreath;
                        float bodyPitch = (cos(phi - 0.25) * 0.092 + cos(phi * 2.0) * 0.018) * runMix + jumpPitch;
                        vec3 bodyPiv = vec3(0.0, 1.08, 0.0);

                        if (bone > 0.5 && bone < 4.5) {
                            // Bones 1..4: True Asymmetric 4-Beat Transverse Gallop with Hierarchical Fetlock -> Knee/Hock -> Shoulder/Hip FK!
                            float isFront = (bone < 2.5) ? 1.0 : -1.0;
                            float isLeft = (bone < 1.5 || (bone > 2.5 && bone < 3.5)) ? 1.0 : -1.0;
                            float phaseOff = (isFront > 0.0)
                                ? ((isLeft > 0.0) ? -2.42 : -3.38)
                                : ((isLeft > 0.0) ? -0.92 :  0.00);
                            float lpRad = phi + phaseOff;
                            float rawSwing = sin(lpRad) + 0.22 * sin(lpRad * 2.0 - 0.50);

                            // Takeoff/Apex vs Apex/Landing hurdle leg phases
                            float takeoffW = clamp(1.0 - jumpPhase * 1.15, 0.0, 1.0) * jumpArc;
                            float landW = clamp(jumpPhase * 1.35 + 0.15, 0.0, 1.0) * jumpArc;
                            float pawLift = (bone > 1.5 && bone < 2.5) ? idlePaw : 0.0;

                            // Upper shoulder/hip angle (negative = forward +Z, positive = backward -Z)
                            float upperAng = (isFront > 0.0)
                                ? (-rawSwing * 0.56 - 0.05) * runMix - pawLift * 0.48 - takeoffW * 0.88 - landW * 0.42
                                : (-rawSwing * 0.52 + 0.06) * runMix + takeoffW * 0.62 - landW * 0.68;

                            // Distal Stage 1: Fetlock/Hoof spring flexion & airborne tuck (below y = 0.24)
                            float wFet = smoothstep(0.24, 0.13, aPos.y);
                            float fetAng = (max(0.0, cos(lpRad - 0.15)) * 0.44 - max(0.0, -cos(lpRad)) * 0.16) * runMix
                                + pawLift * 0.45
                                + ((isFront > 0.0) ? (takeoffW * 0.75 - landW * 0.22) : (landW * 0.55));
                            vec3 fetPiv = vec3(isLeft * 0.185, 0.21, (isFront > 0.0) ? 0.462 : -0.592);
                            lp = mix(lp, fetPiv + rotX(lp - fetPiv, fetAng), wFet);
                            ln = normalize(mix(ln, rotX(ln, fetAng), wFet));

                            // Distal Stage 2: Carpal Knee (front bends BACK +) & Hind Hock (bends FORWARD -) below y = 0.64!
                            float wJoint = smoothstep(0.64, 0.48, aPos.y);
                            float jointAng = (isFront > 0.0)
                                ? (max(0.0, cos(lpRad - 0.22)) * 1.12 * runMix + pawLift * 0.88 + takeoffW * 1.62 + landW * 0.08)
                                : (-max(0.0, sin(lpRad + 0.35)) * 0.82 * runMix + max(0.0, -sin(lpRad)) * 0.18 * runMix - landW * 0.92 + takeoffW * 0.22);
                            vec3 jPiv = vec3(isLeft * 0.185, 0.565, (isFront > 0.0) ? 0.482 : -0.645);
                            lp = mix(lp, jPiv + rotX(lp - jPiv, jointAng), wJoint);
                            ln = normalize(mix(ln, rotX(ln, jointAng), wJoint));

                            // Proximal Stage 3: Shoulder / Hip rotation
                            vec3 legPiv = vec3(isLeft * 0.185, 0.98, (isFront > 0.0) ? 0.44 : -0.46);
                            lp = legPiv + rotX(lp - legPiv, upperAng);
                            ln = rotX(ln, upperAng);

                            // Blend smoothly into pitching/bouncing torso at the shoulder/hip socket (full pitch while airborne!)
                            float tTop = smoothstep(0.08, 0.98, aPos.y);
                            float pitchMix = max(tTop * 0.85, jumpArc);
                            vec3 bRel = rotX(lp - bodyPiv, bodyPitch * pitchMix); ln = rotX(ln, bodyPitch * pitchMix);
                            bRel = rotZ(bRel, bank); ln = rotZ(ln, bank);
                            lp = bodyPiv + bRel + vec3(0.0, bounce * tTop, 0.0);
                            if (jumpArc < 0.04) { lp.y = max(lp.y, 0.0); }
                        } else if (bone > 4.5 && bone < 5.5) {
                            // Bone 5: Two-Stage Neck + Independent Poll/Head Flexion + Wind-Rippled 14-Lock Mane!
                            float wHead = smoothstep(0.84, 0.98, aPos.z);
                            vec3 pollPiv = vec3(0.0, 1.76, 0.88);
                            float pollFlex = 0.13 * gallop + sin(phi + 0.95) * 0.09 * runMix - jumpArc * 0.24 - idlePaw * 0.10;
                            lp = mix(lp, pollPiv + rotX(lp - pollPiv, pollFlex), wHead);
                            ln = normalize(mix(ln, rotX(ln, pollFlex), wHead));

                            // Subtle breeze & gallop wind flutter on trailing right-side mane locks
                            float wMane = smoothstep(-0.04, -0.14, aPos.x) * smoothstep(0.92, 0.68, aPos.z) * gallop;
                            lp.x += sin(phi * 2.2 - aPos.z * 9.0) * 0.022 * wMane;
                            lp.y += cos(phi * 2.2 - aPos.z * 9.0) * 0.014 * wMane;

                            // Lower neck counter-nod at withers + natural look into oval curves / idle sentry scan!
                            vec3 nPiv = vec3(0.0, 1.24, 0.44);
                            float nod = sin(phi + 0.45) * 0.14 * runMix + 0.10 * gallop + jumpArc * 0.22 + sin(phi * 0.42) * 0.045 * (1.0 - gallop);
                            float headYaw = (1.0 - gallop) * jumpPhase - bank * 0.55 * gallop;
                            vec3 nRel = rotX(lp - nPiv, nod); ln = rotX(ln, nod);
                            nRel = rotY(nRel, headYaw); ln = rotY(ln, headYaw);
                            lp = nPiv + nRel;
                            vec3 bRel = rotX(lp - bodyPiv, bodyPitch); ln = rotX(ln, bodyPitch);
                            bRel = rotZ(bRel, bank); ln = rotZ(ln, bank);
                            lp = bodyPiv + bRel + vec3(0.0, bounce, 0.0);
                        } else if (bone > 5.5 && bone < 6.5) {
                            // Bone 6: 5-Strand Warhorse Tail streaming UP & BACKWARD with traveling wind-whip wave!
                            vec3 tPiv = vec3(0.0, 1.22, -0.76);
                            float tailDist = clamp((1.24 - aPos.y) * 1.15, 0.0, 1.0);
                            float tailLift = 0.54 * gallop + 0.18 * jumpArc + sin(phi * 1.2) * 0.08 * gallop + 0.06 * (1.0 - gallop);
                            vec3 tRel = rotX(lp - tPiv, tailLift); ln = rotX(ln, tailLift);
                            tRel.y += sin(phi * 1.9 - tailDist * 4.2) * 0.070 * tailDist * gallop;
                            tRel.x += sin(phi * 1.15 - tailDist * 3.6) * (0.045 * gallop + 0.13 * (1.0 - gallop)) * tailDist;
                            lp = tPiv + tRel;
                            vec3 bRel = rotX(lp - bodyPiv, bodyPitch); ln = rotX(ln, bodyPitch);
                            bRel = rotZ(bRel, bank); ln = rotZ(ln, bank);
                            lp = bodyPiv + bRel + vec3(0.0, bounce, 0.0);
                        } else if (bone > 7.5) {
                            // Bone 8: Rider Right Arm + Couched Jousting Lance & Fluttering Forked Pennant!
                            float wPen = smoothstep(2.02, 1.72, aPos.y) * smoothstep(1.42, 1.65, aPos.z);
                            lp.x += sin(phi * 3.1 + aPos.z * 8.0) * (0.045 * gallop + 0.015) * wPen;
                            vec3 shPiv = vec3(-0.21, 1.94, 0.0);
                            float lAng = lancePitch + sin(phi) * 0.035 * runMix;
                            vec3 rRel = rotX(lp - shPiv, lAng); ln = rotX(ln, lAng);
                            lp = shPiv + rRel;
                            float riderPitch = bodyPitch * 0.55 + 0.13 * gallop + 0.24 * jumpArc;
                            vec3 bRel = rotX(lp - bodyPiv, riderPitch); ln = rotX(ln, riderPitch);
                            bRel = rotZ(bRel, bank); ln = rotZ(ln, bank);
                            lp = bodyPiv + bRel + vec3(0.0, bounce * 0.62 + 0.07 * jumpArc, 0.0);
                        } else if (bone > 6.5) {
                            // Bone 7: Armored Knight in supple two-point jumping seat + wind-rippling cape!
                            float wCape = smoothstep(-0.20, -0.56, aPos.z) * gallop;
                            lp.y += (0.14 + sin(phi * 2.4 - aPos.z * 7.5) * 0.055) * wCape;
                            lp.x += cos(phi * 1.8 - aPos.z * 6.0) * 0.035 * wCape;
                            float riderPitch = bodyPitch * 0.55 + 0.13 * gallop + 0.24 * jumpArc;
                            vec3 bRel = rotX(lp - bodyPiv, riderPitch); ln = rotX(ln, riderPitch);
                            bRel = rotZ(bRel, bank); ln = rotZ(ln, bank);
                            lp = bodyPiv + bRel + vec3(0.0, bounce * 0.62 + 0.07 * jumpArc, 0.0);
                        } else {
                            // Bone 0: Sculpted Warhorse Torso with subtle lumbar spine flexion & breathing ribcage!
                            float spineFlex = sin(phi + 0.35) * 0.026 * runMix;
                            lp.y += spineFlex * (1.0 - clamp(abs(aPos.z) / 0.65, 0.0, 1.0));
                            lp.x *= (1.0 + idleBreath * 0.9 * (1.0 - clamp(abs(aPos.z - 0.10) / 0.45, 0.0, 1.0)));
                            vec3 bRel = rotX(lp - bodyPiv, bodyPitch); ln = rotX(ln, bodyPitch);
                            bRel = rotZ(bRel, bank); ln = rotZ(ln, bank);
                            lp = bodyPiv + bRel + vec3(0.0, bounce, 0.0);
                        }
                    } else if (uActorAnim.w < 23.5) {
                        // Living Stable Horses & Foals (23.0): Multi-joint articulated trotting, grazing, drinking & streaming tail!
                        float bone = floor(aUv.y * 0.1 + 0.05);
                        float phi = uActorAnim.x;
                        float moveAmp = uActorAnim.y;
                        float neckDip = uActorAnim.z;
                        float headYaw = uActorLook.x;
                        float tailSwish = uActorLook.y;
                        float horseScale = max(0.35, uActorLook.z);
                        float bank = uActorLook.w;

                        float breath = sin(phi) * 0.014 * (1.0 - moveAmp);
                        float bounce = sin(phi * 2.0) * 0.048 * moveAmp + breath;
                        float bodyPitch = cos(phi) * 0.045 * moveAmp;
                        vec3 bodyPiv = vec3(0.0, 1.08, 0.0);

                        if (bone > 0.5 && bone < 4.5) {
                            // Bones 1..4: Smooth Articulated Diagonal Trot (Fetlock -> Knee/Hock -> Shoulder/Hip FK!)
                            float isFront = (bone < 2.5) ? 1.0 : -1.0;
                            float isLeft = (bone < 1.5 || (bone > 2.5 && bone < 3.5)) ? 1.0 : -1.0;
                            float diagPhase = ((isFront * isLeft) > 0.0) ? 0.0 : 3.14159;
                            float lpRad = phi + diagPhase;

                            float wFet = smoothstep(0.24, 0.13, aPos.y);
                            float fetAng = max(0.0, cos(lpRad)) * 0.34 * moveAmp;
                            vec3 fetPiv = vec3(isLeft * 0.18, 0.21, (isFront > 0.0) ? 0.462 : -0.592);
                            lp = mix(lp, fetPiv + rotX(lp - fetPiv, fetAng), wFet);
                            ln = normalize(mix(ln, rotX(ln, fetAng), wFet));

                            float wJoint = smoothstep(0.64, 0.48, aPos.y);
                            float jointAng = (isFront > 0.0)
                                ? (max(0.0, cos(lpRad - 0.15)) * 0.88 * moveAmp)
                                : (-max(0.0, sin(lpRad + 0.25)) * 0.68 * moveAmp);
                            vec3 jPiv = vec3(isLeft * 0.18, 0.565, (isFront > 0.0) ? 0.482 : -0.645);
                            lp = mix(lp, jPiv + rotX(lp - jPiv, jointAng), wJoint);
                            ln = normalize(mix(ln, rotX(ln, jointAng), wJoint));

                            float upperAng = -sin(lpRad) * 0.46 * moveAmp;
                            vec3 legPiv = vec3(isLeft * 0.18, 0.98, (isFront > 0.0) ? 0.44 : -0.46);
                            lp = legPiv + rotX(lp - legPiv, upperAng);
                            ln = rotX(ln, upperAng);
                            float tTop = smoothstep(0.08, 0.98, aPos.y);
                            lp.y += bounce * tTop;
                            vec3 bRel = rotZ(lp - bodyPiv, bank); ln = rotZ(ln, bank);
                            lp = bodyPiv + bRel;
                            lp.y = max(lp.y, 0.0);
                        } else if (bone > 4.5 && bone < 5.5) {
                            // Bone 5: Graceful horse neck + independent poll flexion when grazing/drinking/trotting!
                            float wHead = smoothstep(0.84, 0.98, aPos.z);
                            vec3 pollPiv = vec3(0.0, 1.76, 0.88);
                            float pollFlex = 0.08 * moveAmp - neckDip * 0.18;
                            lp = mix(lp, pollPiv + rotX(lp - pollPiv, pollFlex), wHead);
                            ln = normalize(mix(ln, rotX(ln, pollFlex), wHead));

                            vec3 nPiv = vec3(0.0, 1.24, 0.44);
                            float pitch = neckDip + sin(phi * 2.0 + 0.4) * 0.06 * moveAmp;
                            vec3 nRel = rotX(lp - nPiv, pitch); ln = rotX(ln, pitch);
                            nRel = rotY(nRel, headYaw - bank * 0.45 * moveAmp); ln = rotY(ln, headYaw - bank * 0.45 * moveAmp);
                            lp = nPiv + nRel;
                            vec3 bRel = rotX(lp - bodyPiv, bodyPitch); ln = rotX(ln, bodyPitch);
                            bRel = rotZ(bRel, bank); ln = rotZ(ln, bank);
                            lp = bodyPiv + bRel + vec3(0.0, bounce, 0.0);
                        } else if (bone > 5.5) {
                            // Bone 6: Long 5-strand flowing tail swishing naturally & streaming backward during trots!
                            vec3 tPiv = vec3(0.0, 1.22, -0.76);
                            float tailDist = clamp((1.24 - aPos.y) * 1.15, 0.0, 1.0);
                            float lift = 0.36 * moveAmp + sin(phi * 2.0) * 0.06 * moveAmp + 0.05;
                            vec3 tRel = rotX(lp - tPiv, lift); ln = rotX(ln, lift);
                            tRel = rotZ(tRel, tailSwish * (0.4 + 0.6 * tailDist)); ln = rotZ(ln, tailSwish * (0.4 + 0.6 * tailDist));
                            tRel.x += sin(phi * 1.5 - tailDist * 3.5) * 0.05 * tailDist;
                            lp = tPiv + tRel;
                            vec3 bRel = rotX(lp - bodyPiv, bodyPitch); ln = rotX(ln, bodyPitch);
                            bRel = rotZ(bRel, bank); ln = rotZ(ln, bank);
                            lp = bodyPiv + bRel + vec3(0.0, bounce, 0.0);
                        } else {
                            // Bone 0: Sculpted horse barrel & chest breathing softly
                            lp.x *= (1.0 + breath * 0.9 * (1.0 - clamp(abs(aPos.z - 0.10) / 0.45, 0.0, 1.0)));
                            vec3 bRel = rotX(lp - bodyPiv, bodyPitch); ln = rotX(ln, bodyPitch);
                            bRel = rotZ(bRel, bank); ln = rotZ(ln, bank);
                            lp = bodyPiv + bRel + vec3(0.0, bounce, 0.0);
                        }
                        lp *= horseScale;
                    } else if (uActorAnim.w < 24.5) {
                        // Master Counterweight Trebuchet (24.0): Pivoting 4.7m throwing arm, gravity-vertical swinging ballast hopper & 3D spinning boulder!
                        float bone = floor(aUv.y * 0.1 + 0.05);
                        if (bone > 2.5) {
                            // Bone 3: Standalone 3D Carved Limestone Boulder tumbling in mid-air parabolic flight!
                            float spin = uActorAnim.x;
                            lp = rotX(lp, spin); ln = rotX(ln, spin);
                            lp = rotY(lp, spin * 0.72); ln = rotY(ln, spin * 0.72);
                        } else {
                            float armAng = uActorAnim.x;
                            float cwSwing = uActorAnim.y;
                            float recoil = uActorAnim.z;
                            vec3 armPiv = vec3(0.0, 3.25, 0.0);
                            if (bone < 0.5) {
                                // Bone 0: Heavy oak A-frame trestle with crisp subtle launch recoil shudder
                                lp.z -= recoil * smoothstep(0.35, 3.25, aPos.y);
                            } else if (bone < 1.5) {
                                // Bone 1: Massive tapered oak throwing beam + rope sling whipping around main axle!
                                vec3 aRel = rotX(lp - armPiv, armAng);
                                ln = rotX(ln, armAng);
                                lp = armPiv + aRel;
                                lp.z -= recoil;
                            } else {
                                // Bone 2: Gravity-vertical iron-bound counterweight hopper swinging cleanly from front hanger!
                                vec3 hangerRest = vec3(0.0, 3.25, 1.25);
                                vec3 hangerNow = armPiv + rotX(vec3(0.0, 0.0, 1.25), armAng);
                                vec3 cwRel = rotX(lp - hangerRest, cwSwing);
                                ln = rotX(ln, cwSwing);
                                lp = hangerNow + cwRel;
                                lp.z -= recoil;
                            }
                        }
                    } else if (uActorAnim.w < 25.8) {
                        // Ultra-Detailed Photorealistic Human Siege Craftsmen & Blacksmiths (25.0 General/Hammer/Crew, 25.6 Sawing):
                        // Full-body biomechanics: knee-flex weight shift, hip-driven torso twist/lean, chest breathing expansion,
                        // explicit sky-tracking / anvil-locked head pitch & yaw, shoulder-anchored left tongs/bracing arm,
                        // and right arm with wrist-snap + outward elbow flare (hammering) OR linear push-pull stroke (sawing)!
                        float bone = floor(aUv.y * 0.1 + 0.05);
                        float rightAct = uActorAnim.x;
                        float leftAct = uActorAnim.y;
                        float lean = uActorAnim.z;
                        float isSawing = step(25.3, uActorAnim.w);
                        float breath = uActorLook.x;
                        float headYawIn = uActorLook.y;
                        float headPitchIn = uActorLook.z;
                        float kneeDip = uActorLook.w;

                        vec3 hipPiv = vec3(0.0, 0.86, 0.0);
                        vec3 neckPiv = vec3(0.0, 1.49, 0.005);
                        float torsoLean = lean + breath * 0.012;
                        float torsoTwist = (isSawing > 0.5)
                            ? (rightAct * 0.14)
                            : (-rightAct * 0.15 + leftAct * 0.08);
                        float dipY = -kneeDip + breath * 0.004;
                        float shiftZ = max(lean, 0.0) * 0.07 + kneeDip * 0.35;

                        if (bone < 0.5) {
                            // Bone 0: Grounded athletic legs with realistic knee flexion & forward shin drive!
                            float tHip = smoothstep(0.06, 0.86, lp.y);
                            float kneeArc = sin(tHip * 3.14159);
                            lp.y += dipY * tHip;
                            lp.z += shiftZ * tHip + kneeArc * (kneeDip * 1.15 + max(lean, 0.0) * 0.045);
                        } else if (bone < 1.5) {
                            // Bone 1: Torso breathing expansion + counter-stabilized head tracking boulder/anvil/blueprints!
                            float wHead = smoothstep(1.44, 1.54, lp.y);
                            float wChest = smoothstep(0.96, 1.28, lp.y) * (1.0 - wHead);
                            lp.z += breath * 0.0048 * wChest * sign(lp.z + 0.001);
                            if (wHead > 0.001) {
                                float effHeadYaw = (-torsoTwist * 0.68 + headYawIn) * wHead;
                                float effHeadPitch = (-torsoLean * 0.42 + headPitchIn) * wHead;
                                vec3 hRel = lp - neckPiv;
                                hRel = rotX(hRel, effHeadPitch); ln = rotX(ln, effHeadPitch);
                                hRel = rotY(hRel, effHeadYaw); ln = rotY(ln, effHeadYaw);
                                lp = neckPiv + hRel;
                            }
                            vec3 tRel = lp - hipPiv;
                            tRel = rotX(tRel, torsoLean); ln = rotX(ln, torsoLean);
                            tRel = rotY(tRel, torsoTwist); ln = rotY(ln, torsoTwist);
                            lp = hipPiv + tRel + vec3(0.0, dipY, shiftZ);
                        } else if (bone < 2.5) {
                            // Bone 2: Shoulder-anchored left arm (holding tongs, bracing timber, cranking winch, gesturing!)
                            vec3 lShPiv = vec3(0.215, 1.375, 0.005);
                            float armDist = length(lp - lShPiv);
                            float wArm = smoothstep(0.05, 0.20, armDist);
                            float lAng = leftAct * wArm;
                            lp = lShPiv + rotX(lp - lShPiv, lAng);
                            ln = rotX(ln, lAng);
                            vec3 tRel = lp - hipPiv;
                            tRel = rotX(tRel, torsoLean); ln = rotX(ln, torsoLean);
                            tRel = rotY(tRel, torsoTwist); ln = rotY(ln, torsoTwist);
                            lp = hipPiv + tRel + vec3(0.0, dipY, shiftZ);
                        } else if (bone < 3.5) {
                            // Bone 3: Shoulder-anchored right arm — realistic Hammering wrist-snap/elbow flare OR Linear Sawing!
                            vec3 rShPiv = vec3(-0.215, 1.375, 0.005);
                            float armDist = length(lp - rShPiv);
                            float wArm = smoothstep(0.05, 0.20, armDist);
                            float wWrist = smoothstep(0.30, 0.48, armDist);
                            if (isSawing > 0.5) {
                                // Linear push-pull sawing stroke: forward cutting pitch + planar Z thrust + elbow reach!
                                float sawPitch = (0.36 + rightAct * 0.14) * wArm;
                                lp = rShPiv + rotX(lp - rShPiv, sawPitch);
                                ln = rotX(ln, sawPitch);
                                lp.z += rightAct * 0.175 * wArm;
                                lp.y -= rightAct * 0.042 * wArm;
                                lp.x += (0.04 + rightAct * 0.02) * wWrist;
                            } else {
                                // Realistic hammering / cranking / signaling: shoulder swing + outward elbow flare + wrist snap!
                                float rAng = rightAct * wArm;
                                float elbowFlare = min(rightAct, 0.0) * 0.14 * wArm; // Natural outward elbow flare on overhead wind-up!
                                vec3 aRel = lp - rShPiv;
                                aRel = rotX(aRel, rAng); ln = rotX(ln, rAng);
                                aRel = rotZ(aRel, elbowFlare); ln = rotZ(ln, elbowFlare);
                                lp = rShPiv + aRel;
                                // Crisp wrist-flick accelerating the cross-peen hammer head cleanly through the strike!
                                vec3 wPiv = rShPiv + rotZ(rotX(vec3(0.050, -0.218, 0.355), rightAct), min(rightAct, 0.0) * 0.14);
                                float wristFlick = rightAct * 0.28 * wWrist;
                                lp = wPiv + rotX(lp - wPiv, wristFlick);
                                ln = rotX(ln, wristFlick);
                            }
                            vec3 tRel = lp - hipPiv;
                            tRel = rotX(tRel, torsoLean); ln = rotX(ln, torsoLean);
                            tRel = rotY(tRel, torsoTwist); ln = rotY(ln, torsoTwist);
                            lp = hipPiv + tRel + vec3(0.0, dipY, shiftZ);
                        } else {
                            // Bone 4: Rigid carried prop (pikes, ladles, baskets, trays, kegs) moving cleanly with torso!
                            vec3 tRel = lp - hipPiv;
                            tRel = rotX(tRel, torsoLean); ln = rotX(ln, torsoLean);
                            tRel = rotY(tRel, torsoTwist); ln = rotY(ln, torsoTwist);
                            lp = hipPiv + tRel + vec3(0.0, dipY, shiftZ);
                        }
                    } else if (uActorAnim.w < 26.5) {
                        // Photorealistic 1.72m Grand Marketplace Citizens & Welcoming Merchants (26.0):
                        // Authentic locked-village biomechanical human gait:
                        //  - True 3-joint hip + swing-through knee flexion + heel-strike/toe-off ankle pitch (zero skating!)
                        //  - Inverted-pendulum double-frequency pelvis bob + lateral stance-foot weight transfer
                        //  - Counter-rotating shoulders vs. pelvis + speed-proportional forward lean + turn banking
                        //  - Natural elbow-flexed counter-phase arm swing smoothly blending into merchant greeting gestures
                        //  - Subtle chest breathing, coat-hem stride billowing & independent damped head glances!
                        float bone = floor(aUv.y * 0.1 + 0.05);
                        float phi = uActorAnim.x;
                        float walk = uActorAnim.y;
                        float gest = uActorAnim.z;
                        float breathW = uActorLook.x;
                        float headYawIn = uActorLook.y;
                        float headPitchIn = uActorLook.z;
                        float bank = uActorLook.w;

                        float sway = sin(phi);
                        float strideC = cos(phi);
                        // Authentic inverted-pendulum human gait: highest at mid-stance, gentle dip at double-support
                        float gaitBounce = (0.5 + 0.5 * cos(phi * 2.0)) * 0.036 * walk;
                        // Natural lateral center-of-mass transfer onto the planted stance foot
                        float hipShiftX = -strideC * 0.022 * walk;
                        vec3 hipPiv = vec3(0.0, 0.86, 0.0);
                        vec3 neckPiv = vec3(0.0, 1.46, 0.008);

                        if (bone < 0.5) {
                            // Bone 0: True 3-joint anatomical human legs (hip + swing-through knee bend + heel-strike/toe-off ankle!)
                            float legSide = (aPos.x >= 0.0) ? 1.0 : -1.0;
                            float legPhi = phi + ((legSide > 0.0) ? 0.0 : 3.14159265);
                            vec3 lHip = vec3(legSide * 0.102, 0.88, 0.0);
                            vec3 lKnee = vec3(legSide * 0.102, 0.48, 0.006);
                            vec3 lAnkle = vec3(legSide * 0.102, 0.12, 0.002);

                            float swingPhase = max(0.0, cos(legPhi));
                            float trailPhase = max(0.0, -sin(legPhi));
                            // Forward hip swing & smooth backward knee flexion during swing-through + push-off flex
                            float hipPitch = -sin(legPhi) * 0.48 * walk;
                            float kneeBend = (swingPhase * swingPhase * 0.72 + trailPhase * 0.24) * walk;
                            // Realistic heel-strike toe-up (negative rotX) and toe-off plantarflexion (positive rotX)
                            float anklePitch = -sin(legPhi) * 0.24 * walk;

                            float ankleW = smoothstep(0.155, 0.095, aPos.y);
                            if (ankleW > 0.001) {
                                lp = lAnkle + rotX(lp - lAnkle, anklePitch * ankleW);
                                ln = rotX(ln, anklePitch * ankleW);
                            }
                            float kneeW = smoothstep(0.54, 0.43, aPos.y);
                            if (kneeW > 0.001) {
                                lp = lKnee + rotX(lp - lKnee, kneeBend * kneeW);
                                ln = rotX(ln, kneeBend * kneeW);
                            }

                            float tTop = clamp(aPos.y / 0.88, 0.0, 1.0);
                            float footClear = swingPhase * swingPhase * 0.056 * walk * (1.0 - tTop);
                            vec3 rel = rotX(lp - lHip, hipPitch);
                            ln = rotX(ln, hipPitch);
                            lp = lHip + rel + vec3(hipShiftX * (0.30 + 0.70 * tTop), gaitBounce * tTop + footClear, 0.0);
                            lp.y = max(lp.y, 0.0);
                        } else if (bone < 1.5) {
                            // Bone 1: Coat-hem stride billowing, chest breathing, counter-rotating torso & living head/hat gaze
                            float wHead = smoothstep(1.42, 1.52, aPos.y);
                            if (wHead > 0.001) {
                                float hYawEff = (headYawIn - sway * 0.065 * walk) * wHead;
                                float hPitchEff = (headPitchIn - 0.030 * walk + cos(phi * 2.0) * 0.014 * walk) * wHead;
                                float hRollEff = (-headYawIn * 0.10) * wHead;
                                vec3 hRel = lp - neckPiv;
                                hRel = rotZ(hRel, hRollEff);  ln = rotZ(ln, hRollEff);
                                hRel = rotX(hRel, hPitchEff); ln = rotX(ln, hPitchEff);
                                hRel = rotY(hRel, hYawEff);   ln = rotY(ln, hYawEff);
                                lp = neckPiv + hRel;
                            } else {
                                // Coat skirt / apron stride billowing around legs + subtle chest breathing expansion
                                float hemMask = clamp((0.88 - aPos.y) / 0.24, 0.0, 1.0);
                                float sideBias = clamp(aPos.x / 0.22, -1.0, 1.0);
                                lp.z += sideBias * sway * 0.055 * walk * hemMask;
                                lp.x += sideBias * abs(sway) * 0.012 * walk * hemMask;

                                float chDy = (aPos.y - 1.20) / 0.18;
                                float chestMask = exp(-chDy * chDy);
                                lp.xz *= (1.0 + breathW * 0.017 * chestMask);
                            }

                            float hT = clamp((aPos.y - 0.74) / 0.68, 0.0, 1.0);
                            float torsoYaw = sway * 0.14 * walk * smoothstep(0.10, 0.88, hT) + gest * 0.09 * hT;
                            float torsoPitch = (0.056 * walk + breathW * 0.010 + gest * 0.04) * hT;
                            float torsoRoll = (strideC * 0.034 * walk + bank * 0.16) * hT;

                            vec3 tRel = lp - hipPiv;
                            tRel = rotZ(tRel, torsoRoll);  ln = rotZ(ln, torsoRoll);
                            tRel = rotX(tRel, torsoPitch); ln = rotX(ln, torsoPitch);
                            tRel = rotY(tRel, torsoYaw);   ln = rotY(ln, torsoYaw);
                            lp = hipPiv + tRel + vec3(hipShiftX, gaitBounce + breathW * 0.007 * hT, 0.0);
                        } else if (bone < 3.5) {
                            // Bones 2 (Left Arm) & 3 (Right Arm): Counter-phase shoulder swing + natural elbow flexion!
                            float armSide = (bone < 2.5) ? 1.0 : -1.0;
                            float armPhi = phi + ((armSide > 0.0) ? 3.14159265 : 0.0);
                            vec3 shPiv = vec3(armSide * 0.220, 1.355, 0.004);
                            vec3 elbowPiv = vec3(armSide * 0.233, 1.11, 0.014);
                            float wArm = smoothstep(0.04, 0.16, length(aPos - shPiv));
                            float ebW = smoothstep(1.14, 1.06, aPos.y) * wArm;

                            // Natural forward elbow bend: subtle relaxed curve when standing, deeper flex on forward swing
                            float walkElbow = -(0.07 + (0.14 + max(0.0, sin(armPhi)) * 0.44 + max(0.0, cos(armPhi)) * 0.08) * walk);
                            float gestElbow = (armSide < 0.0) ? (-gest * 0.55) : (-gest * 0.12);
                            float elbowFlex = (walkElbow + gestElbow) * ebW;
                            if (ebW > 0.001) {
                                lp = elbowPiv + rotX(lp - elbowPiv, elbowFlex);
                                ln = rotX(ln, elbowFlex);
                            }

                            float shSwing = (-sin(armPhi) * 0.44 * walk + ((armSide < 0.0) ? (-gest * 0.82) : (-gest * 0.14))) * wArm;
                            float shOut = armSide * (0.036 * walk + 0.016 + ((armSide < 0.0) ? (gest * 0.20) : 0.0)) * wArm;
                            vec3 aRel = lp - shPiv;
                            aRel = rotZ(aRel, shOut);   ln = rotZ(ln, shOut);
                            aRel = rotX(aRel, shSwing); ln = rotX(ln, shSwing);
                            lp = shPiv + aRel;

                            float hT = 0.92;
                            float torsoYaw = sway * 0.14 * walk + gest * 0.09;
                            float torsoPitch = (0.056 * walk + breathW * 0.010 + gest * 0.04) * hT;
                            float torsoRoll = (strideC * 0.034 * walk + bank * 0.16) * hT;

                            vec3 tRel = lp - hipPiv;
                            tRel = rotZ(tRel, torsoRoll);  ln = rotZ(ln, torsoRoll);
                            tRel = rotX(tRel, torsoPitch); ln = rotX(ln, torsoPitch);
                            tRel = rotY(tRel, torsoYaw);   ln = rotY(ln, torsoYaw);
                            lp = hipPiv + tRel + vec3(hipShiftX, gaitBounce + breathW * 0.007 * hT, 0.0);
                        } else {
                            // Bone 4: Rigid carried prop (pikes, ladles, bows, shields, grape baskets, crates) — zero bend/warp!
                            float hT = 0.72;
                            float torsoYaw = sway * 0.10 * walk + gest * 0.06;
                            float torsoPitch = (0.048 * walk + breathW * 0.008 + gest * 0.03) * hT;
                            float torsoRoll = (strideC * 0.028 * walk + bank * 0.14) * hT;

                            vec3 tRel = lp - hipPiv;
                            tRel = rotZ(tRel, torsoRoll);  ln = rotZ(ln, torsoRoll);
                            tRel = rotX(tRel, torsoPitch); ln = rotX(ln, torsoPitch);
                            tRel = rotY(tRel, torsoYaw);   ln = rotY(ln, torsoYaw);
                            lp = hipPiv + tRel + vec3(hipShiftX, gaitBounce + breathW * 0.006 * hT, 0.0);
                        }
                    } else if (uActorAnim.w < 27.5) {
                        // Sculpted 3D Flying Butterflies (27.0): smooth expressive wing flaps + banking turns!
                        float flapAng = uActorAnim.x;
                        float pitchAng = uActorAnim.y;
                        float sc = uActorAnim.z;
                        float bankAng = uActorLook.x;
                        if (abs(aPos.x) > 0.025) {
                            float side = (aPos.x > 0.0) ? 1.0 : -1.0;
                            vec3 wPiv = vec3(side * 0.024, 0.01, 0.0);
                            float wAng = side * flapAng;
                            lp = wPiv + rotZ(lp - wPiv, wAng);
                            ln = rotZ(ln, wAng);
                        }
                        lp = rotX(lp, pitchAng); ln = rotX(ln, pitchAng);
                        lp = rotZ(lp, bankAng);  ln = rotZ(ln, bankAng);
                        lp *= sc;
                    } else if (uActorAnim.w < 28.5) {
                        // Sculpted 3D Flying Honeybees (28.0): rapid high-frequency wing buzz on aUv.y > 0.5!
                        float buzzAng = uActorAnim.x;
                        float pitchAng = uActorAnim.y;
                        float sc = uActorAnim.z;
                        if (aUv.y > 0.5) {
                            float side = (aPos.x >= 0.0) ? 1.0 : -1.0;
                            vec3 wPiv = vec3(side * 0.036, 0.075, 0.02);
                            float wAng = side * buzzAng;
                            lp = wPiv + rotZ(lp - wPiv, wAng);
                            ln = rotZ(ln, wAng);
                        }
                        lp = rotX(lp, pitchAng); ln = rotX(ln, pitchAng);
                        lp *= sc;
                    } else if (uActorAnim.w < 29.5) {
                        // Ultra-Precision 3D Swimming Lake & Ocean Fish (29.0): carangiform S-wave, head counter-yaw, silk caudal lag & pectoral sculling!
                        float swimPhase = uActorAnim.x;
                        float tailAmp = uActorAnim.y;
                        float sc = uActorAnim.z;
                        float pitchAng = uActorLook.x;
                        float bankAng = uActorLook.y;
                        float finPhase = uActorLook.z;
                        float silkFlex = (uActorLook.w > 0.05) ? uActorLook.w : 1.0;

                        float tailT = clamp((0.46 - aPos.z) / 1.28, 0.0, 1.0);
                        float tailCurve = tailT * tailT * (0.86 + 0.14 * silkFlex);
                        float caudalLag = smoothstep(-0.28, -0.82, aPos.z) * 0.65 * silkFlex;
                        float waveArg = swimPhase - aPos.z * 5.2 - caudalLag;
                        float wave = sin(waveArg) * tailAmp * tailCurve;
                        float headW = smoothstep(0.22, 0.56, aPos.z);
                        float headCounter = -sin(swimPhase) * tailAmp * 0.11 * headW;
                        lp.x += wave + headCounter;

                        float finTipY = smoothstep(0.14, 0.34, abs(aPos.y)) * tailT;
                        lp.x += cos(waveArg - 0.55) * tailAmp * 0.22 * finTipY * silkFlex;

                        if (finPhase > 0.001) {
                            float pecZoneZ = smoothstep(-0.26, -0.02, aPos.z) * (1.0 - smoothstep(0.20, 0.36, aPos.z));
                            float pecOut = smoothstep(0.135, 0.34, abs(aPos.x)) * pecZoneZ;
                            if (pecOut > 0.001) {
                                float sideSign = (aPos.x >= 0.0) ? 1.0 : -1.0;
                                float rowWave = sin(finPhase - abs(aPos.x) * 4.2 + sideSign * 0.35);
                                lp.y += rowWave * 0.042 * pecOut * silkFlex;
                                lp.z += cos(finPhase - abs(aPos.x) * 4.2 + sideSign * 0.35) * 0.030 * pecOut * silkFlex;
                                ln = normalize(ln + vec3(0.0, rowWave * 0.22 * pecOut, 0.0));
                            }
                        }

                        float dWaveDz = -cos(waveArg) * 5.2 * tailAmp * tailCurve;
                        ln = normalize(vec3(ln.x - ln.z * dWaveDz * 0.36, ln.y, ln.z + ln.x * dWaveDz * 0.36));
                        lp = rotX(lp, pitchAng); ln = rotX(ln, pitchAng);
                        lp = rotZ(lp, bankAng);  ln = rotZ(ln, bankAng);
                        lp *= sc;
                    } else if (uActorAnim.w < 30.5) {
                        // Sculpted 3D Saltwater Ocean Manta Ray (30.0): graceful sweeping pectoral wing-glide!
                        float wingPhase = uActorAnim.x;
                        float wingAmp = uActorAnim.y;
                        float sc = uActorAnim.z;
                        float pitchAng = uActorLook.x;
                        float bankAng = uActorLook.y;
                        float wingT = smoothstep(0.10, 1.02, abs(aPos.x));
                        lp.y += sin(wingPhase - abs(aPos.x) * 2.4 + aPos.z * 1.4) * wingAmp * wingT;
                        if (aPos.z < -0.40) {
                            float tt = clamp((-0.40 - aPos.z) / 0.85, 0.0, 1.0);
                            lp.x += sin(wingPhase * 0.9 - tt * 3.0) * 0.11 * tt;
                        }
                        lp = rotX(lp, pitchAng); ln = rotX(ln, pitchAng);
                        lp = rotZ(lp, bankAng);  ln = rotZ(ln, bankAng);
                        lp *= sc;
                    } else if (uActorAnim.w < 31.5) {
                        // Sculpted 3D Ocean Whales (31.0): authentic vertical up-and-down horizontal fluke propulsion!
                        float flukePhase = uActorAnim.x;
                        float flukeAmp = uActorAnim.y;
                        float sc = uActorAnim.z;
                        float pitchAng = uActorLook.x;
                        float bankAng = uActorLook.y;
                        float tailT = clamp((0.20 - aPos.z) / 1.52, 0.0, 1.0);
                        float tailCurve = tailT * tailT;
                        lp.y += sin(flukePhase - aPos.z * 2.5) * flukeAmp * tailCurve;
                        float dFlukeDz = -cos(flukePhase - aPos.z * 2.5) * 2.5 * flukeAmp * tailCurve;
                        ln = normalize(vec3(ln.x, ln.y - ln.z * dFlukeDz * 0.28, ln.z + ln.y * dFlukeDz * 0.28));
                        if (abs(aPos.x) > 0.24 && aPos.z > -0.35) {
                            lp.y += sin(flukePhase - 0.8) * 0.065 * smoothstep(0.24, 0.72, abs(aPos.x));
                        }
                        lp = rotX(lp, pitchAng); ln = rotX(ln, pitchAng);
                        lp = rotZ(lp, bankAng);  ln = rotZ(ln, bankAng);
                        lp *= sc;
                    } else if (uActorAnim.w < 32.5) {
                        // Ultra-Precision 3D Terrestrial Bears (32.0): lifelike heavy ursine lumbering walk,
                        // articulated plantigrade paw lift, shoulder-hump roll, breathing chest & foraging sniff!
                        float walkPhase = uActorAnim.x;
                        float walkAmp = uActorAnim.y;
                        float sc = uActorAnim.z;
                        float sniffDip = uActorLook.x;
                        float headYaw = uActorLook.y;
                        float breathPhase = uActorLook.z;
                        // Heavy plantigrade diagonal stride + articulated paw lift
                        float legWeight = smoothstep(0.74, 0.06, aPos.y);
                        float diagSign = ((aPos.x * aPos.z) >= 0.0) ? 1.0 : -1.0;
                        float stride = sin(walkPhase) * diagSign;
                        float pawLift = max(0.0, cos(walkPhase) * diagSign);
                        lp.z += stride * walkAmp * legWeight;
                        lp.y += pawLift * 0.095 * legWeight;
                        lp.x += sign(aPos.x) * pawLift * 0.024 * legWeight;
                        // Heavy shoulder-hump & lumbar roll
                        float roll = sin(walkPhase) * 0.058 * smoothstep(0.42, 1.45, aPos.y);
                        lp = rotZ(lp, roll); ln = rotZ(ln, roll);
                        // Subtle deep chest breathing
                        float chestW = smoothstep(0.48, 1.24, aPos.y) * smoothstep(-0.78, 0.30, aPos.z) * smoothstep(0.86, 0.34, aPos.z);
                        float breath = sin(breathPhase);
                        lp.x *= (1.0 + breath * 0.018 * chestW);
                        lp.y += breath * 0.014 * chestW;
                        // Head bob, curious left-right head scan & ground-foraging sniff dip around neck pivot
                        float headW = smoothstep(0.66, 0.96, aPos.z);
                        if (headW > 0.001) {
                            vec3 neckPivot = vec3(0.0, 1.10, 0.78);
                            float hPitch = (sniffDip + sin(walkPhase * 2.0) * 0.032) * headW;
                            float hYaw = headYaw * headW;
                            vec3 hp = lp - neckPivot;
                            hp = rotX(hp, hPitch);
                            hp = rotY(hp, hYaw);
                            lp = hp + neckPivot;
                            ln = normalize(rotY(rotX(ln, hPitch), hYaw));
                            if (aPos.y > 1.36 && abs(aPos.x) > 0.14) {
                                float earW = smoothstep(1.36, 1.56, aPos.y);
                                float earFlick = sin(breathPhase * 2.4 + sign(aPos.x) * 1.3) * 0.018 * earW;
                                lp.y += earFlick;
                            }
                        }
                        lp *= sc;
                    } else {
                        // Ultra-Precision 3D Terrestrial Rabbits (33.0): lifelike bounding hop,
                        // hind-leg kick & forepaw tuck, aerodynamic ear sweep, alert ear twitch & clover nibble!
                        float hopPhase = uActorAnim.x;
                        float hopArc = uActorAnim.y;
                        float sc = uActorAnim.z;
                        float pitchAng = uActorLook.x;
                        float twitchPhase = uActorLook.y;
                        float restWeight = uActorLook.z;
                        // Natural lagomorph mid-air spine stretch & gentle crouch compression
                        lp.z *= (1.0 + hopArc * 0.16);
                        lp.y *= (1.0 - hopArc * 0.055);
                        // Articulated hind-leg launch kick (cos(hopPhase) > 0 at launch -> kick back, < 0 at landing -> tuck forward)
                        float hindMask = smoothstep(-0.02, -0.14, aPos.z) * smoothstep(0.38, 0.04, aPos.y);
                        if (hindMask > 0.001 && hopArc > 0.001) {
                            float kick = cos(hopPhase) * hopArc;
                            lp.z -= kick * 0.24 * hindMask;
                            lp.y += max(0.0, -kick) * 0.10 * hindMask;
                        }
                        // Forelegs reach forward during leap and tuck gently at apex
                        float foreMask = smoothstep(0.14, 0.28, aPos.z) * smoothstep(0.38, 0.04, aPos.y);
                        if (foreMask > 0.001 && hopArc > 0.001) {
                            lp.z += (0.14 * hopArc - cos(hopPhase) * 0.08 * hopArc) * foreMask;
                            lp.y += hopArc * 0.08 * foreMask;
                        }
                        // Curved spoon ears sweep smoothly back on leap & perform alert independent twitch while resting
                        if (aPos.y > 0.78) {
                            float earT = clamp((aPos.y - 0.78) / 0.65, 0.0, 1.0);
                            float earSign = (aPos.x >= 0.0) ? 1.0 : -0.75;
                            float restTwitch = sin(twitchPhase * 1.15) * sin(twitchPhase * 0.37) * restWeight;
                            lp.z -= (hopArc * 0.22 + sin(hopPhase * 2.0) * 0.04) * earT;
                            lp.x += restTwitch * 0.052 * earSign * earT;
                            lp.z += restTwitch * 0.032 * earT;
                        }
                        // Gentle clover-nibbling head bob & nose wiggle during calm rest pauses
                        float headMask = smoothstep(0.32, 0.56, aPos.z) * smoothstep(0.42, 0.66, aPos.y);
                        if (headMask > 0.001 && restWeight > 0.01) {
                            lp.y -= (0.025 + 0.022 * sin(twitchPhase * 1.6)) * restWeight * headMask;
                        }
                        lp = rotX(lp, pitchAng); ln = rotX(ln, pitchAng);
                        lp *= sc;
                    }
                }

                // Rotate, uniformly scale (for outer-landmark actors/machines), & translate sculpted actors
                float c = uActorRot.x;
                float s = uActorRot.y;
                float rotScale = length(uActorRot);
                float useRotYScale = (uActorAnim.w > 18.5 || (uActorAnim.w > 13.5 && uActorAnim.w < 15.5)) ? rotScale : 1.0;
                vec3 wp = vec3(
                    uActorPos.x + lp.x * c + lp.z * s,
                    uActorPos.y + lp.y * useRotYScale,
                    uActorPos.z - lp.x * s + lp.z * c
                );
                vec3 wn = normalize(vec3(
                    ln.x * c + ln.z * s,
                    ln.y * useRotYScale,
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
        """)
        }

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
            uniform vec4 uSeason;
            uniform vec2 uWrapClipX;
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

            vec3 fastGamma(vec3 c) {
                vec3 s1 = sqrt(max(c, vec3(0.0)));
                return s1 * 0.855 + sqrt(s1) * 0.145;
            }

            void main() {
                if (vWorldPos.x < uWrapClipX.x || vWorldPos.x > uWrapClipX.y) discard;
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
                vec3 moltenEmit = vec3(0.0);

                // Flowing incandescent molten metal (-11.0), short-haired bovine hide (-10.0), satin equine coat (-9.0), curly-fleece sheep (-8.0),
                // 3D alpha-cutout tree leaf boughs (-7.0), human head (-5.0), human garment (-4.0), alpha-cutout crop/wheat/pasture grass curtains (-3.0),
                // dirt road aprons (-2.0), dirt roads (-1.0), opaque standard materials (0.0), and village ground (> 0.5).
                if (uIsGround < -10.5) {
                    // Live flowing incandescent molten magma / iron with shearing dark pahoehoe basalt crust plates & white-hot rifts!
                    float mt = uWeatherTime;
                    vec2 flowA = vUv + vec2(sin(vUv.y * 4.2 + mt * 1.15) * 0.055, -mt * 0.20);
                    vec2 flowB = vUv * 1.75 + vec2(cos(vUv.x * 5.5 - mt * 1.45) * 0.060, -mt * 0.34);
                    vec3 texA = texture2D(uDiffuseTex, flowA).rgb;
                    vec3 texB = texture2D(uDiffuseTex, flowB).rgb;
                    vec3 br = texture2D(uBumpRoughTex, flowA).rgb;
                    // UV-space convective crust shear (razor-sharp at both 2m smelter scale and 200m volcano scale!)
                    float shear = sin(vUv.x * 6.8 + texA.r * 4.4 + sin(vUv.y * 4.6 - mt * 1.2) * 1.4);
                    float rift = 1.0 - smoothstep(0.06, 0.42, abs(shear));
                    float conv = sin(vUv.x * 4.2 - vUv.y * 5.5 - mt * 2.4 + texB.g * 3.1) * 0.5 + 0.5;
                    float flick = 0.88 + 0.12 * sin(mt * 5.2 + vUv.x * 3.7 - vUv.y * 2.9) + 0.06 * cos(mt * 9.8 + texA.g * 6.2);
                    vec3 mTex = mix(texA, texB, 0.44 + 0.22 * conv);
                    vec3 mLin = (mTex * mTex) * vColor;
                    float rawHeat = dot(mTex, vec3(0.55, 0.35, 0.10)) * 1.15 + rift * 0.52 + conv * 0.24;
                    float hot = clamp(rawHeat, 0.0, 1.45);
                    // Cooling obsidian-basalt skin plates float along slower streaks while glowing orange-white magma tears through rifts!
                    float crust = (1.0 - smoothstep(0.42, 0.88, hot)) * 0.72;
                    albedo = mix(mLin * 0.35, vec3(0.025, 0.022, 0.026), crust);
                    vec3 bbCol = mix(vec3(1.15, 0.10, 0.01), vec3(2.85, 0.68, 0.05), smoothstep(0.28, 0.76, hot));
                    bbCol = mix(bbCol, vec3(4.60, 2.85, 0.92), smoothstep(0.84, 1.28, hot));
                    moltenEmit = (mLin * vec3(1.45, 1.08, 0.72) * (1.0 - crust * 0.75) + bbCol * (0.38 + 0.75 * smoothstep(0.32, 1.15, hot))) * flick;
                    bumpXY = (br.rg * 2.0 - 1.0) * uBumpStrength * (0.52 + crust * 0.48);
                    roughness = clamp(mix(0.62, 0.20, max(hot * 0.7, crust)), 0.18, 0.85);
                    fogScale = 0.0021 / (1.0 + max(uCamPos.y - 90.0, 0.0) * 0.0045);
                } else if (uIsGround < -9.5) {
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

                float sSpring = uSeason.x;
                float sAutumn = uSeason.z;
                float sWinter = uSeason.w;
                float effSnow = max(wSnow, sWinter * 0.88);

                // Four-season village foliage, meadow, orchard & atmospheric transformation (fast-skipped in Summer!)
                if (uSeason.y < 0.999 && uIsGround > -10.5 && isLivingActor < 0.5) {
                    float greenExcess = clamp((albedo.g - max(albedo.r, albedo.b) * 0.86) * 5.2, 0.0, 1.0);
                    bool isTreeCanopy = (uIsGround < -6.5 && uIsGround > -7.5)
                        || (uTranslucency > 0.12 && uIsGround > -0.5 && uIsGround < 0.5 && greenExcess > 0.05);
                    if (greenExcess > 0.01 || isTreeCanopy) {
                        vec2 treeCell = floor(vWorldPos.xz * 0.12);
                        float treeHash = fract(sin(dot(treeCell, vec2(127.1, 311.7))) * 43758.5453);
                        float subHash = fract(sin(dot(floor(vWorldPos.xz * 0.42), vec2(269.5, 183.3))) * 43758.5453);
                        float warmGreen = smoothstep(0.95, 1.24, albedo.r / max(albedo.b, 0.012));
                        float broadleaf = isTreeCanopy ? clamp(0.35 + 0.65 * warmGreen, 0.0, 1.0) : 0.0;

                        if (sSpring > 0.001) {
                            vec3 springGrass = albedo * vec3(1.04, 1.15, 0.84) + vec3(0.010, 0.022, 0.003) * greenExcess;
                            vec3 springCol = mix(albedo, springGrass, greenExcess * 0.72);
                            if (isTreeCanopy) {
                                float blossomTree = smoothstep(0.42, 0.60, treeHash) * broadleaf;
                                vec3 sakuraCol = mix(vec3(0.74, 0.30, 0.44), vec3(0.96, 0.76, 0.85), clamp(subHash * 0.56 + geomN.y * 0.44, 0.0, 1.0));
                                springCol = mix(springCol, sakuraCol, blossomTree * 0.90);
                            }
                            albedo = mix(albedo, springCol, sSpring);
                        }

                        if (sAutumn > 0.001) {
                            vec3 autumnGrass = vec3(albedo.g * 1.15 + albedo.r * 0.16, albedo.g * 0.76, albedo.b * 0.42);
                            vec3 autumnCol = mix(albedo, autumnGrass, greenExcess * 0.78);
                            if (isTreeCanopy) {
                                vec3 cCrimson = vec3(0.50, 0.048, 0.014);
                                vec3 cOrange  = vec3(0.66, 0.185, 0.022);
                                vec3 cGold    = vec3(0.74, 0.44, 0.048);
                                vec3 leafMix = mix(cCrimson, cOrange, smoothstep(0.15, 0.55, treeHash));
                                leafMix = mix(leafMix, cGold, smoothstep(0.55, 0.90, treeHash));
                                leafMix *= (0.78 + 0.42 * subHash);
                                autumnCol = mix(autumnCol, leafMix, broadleaf * 0.92);
                            }
                            albedo = mix(albedo, autumnCol, sAutumn);
                        }

                        if (sWinter > 0.001) {
                            vec3 dormantCol = vec3(albedo.g * 0.52 + 0.028, albedo.g * 0.55 + 0.032, albedo.g * 0.50 + 0.042);
                            albedo = mix(albedo, dormantCol, greenExcess * sWinter * 0.74);
                        }
                    }
                }

                // Dynamic rain surface wetting (soaked darkened timber/stone/roads + glossy puddle sheen & ripples)
                if (wWet > 0.001 && uIsGround > -10.5) {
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
                if (effSnow > 0.001 && uIsGround > -10.5) {
                    float snowDrift = 0.5 + 0.5 * (
                        sin(vWorldPos.x * 0.16 + cos(vWorldPos.z * 0.13) * 1.4) * 0.55 +
                        cos(vWorldPos.x * 0.42 - vWorldPos.z * 0.37) * 0.45
                    );
                    float upSnow = smoothstep(0.38, 0.82, geomN.y + (snowDrift - 0.5) * 0.22);
                    float maxCov = (isLivingActor > 0.5) ? 0.16 : 0.90;
                    float snowCov = clamp(upSnow * effSnow * maxCov, 0.0, maxCov);
                    albedo = mix(albedo, vec3(0.76, 0.81, 0.88), snowCov);
                    roughness = mix(roughness, 0.42, snowCov);
                    grassSheenMask *= (1.0 - snowCov);
                }

                vec3 N = geomN;
                if (dot(bumpXY, bumpXY) > 0.000001) {
                    vec3 upRef = abs(geomN.y) < 0.92 ? vec3(0.0, 1.0, 0.0) : vec3(1.0, 0.0, 0.0);
                    vec3 T = normalize(cross(upRef, geomN));
                    vec3 B = cross(geomN, T);
                    N = normalize(geomN + T * bumpXY.x + B * bumpXY.y);
                }

                // Warm golden afternoon sunlight from upper-left (-78, 86, -66), dimmed smoothly under clouds
                vec3 L = vec3(-0.5831, 0.6429, -0.4934);
                vec3 H = normalize(L + V);

                float rawNdotl = dot(N, L);
                float ndotl = max(rawNdotl, 0.0);
                float ndotv = max(dot(N, V), 0.001);
                float ndoth = max(dot(N, H), 0.0);
                float vdoth = clamp(dot(V, H), 0.0, 1.0);
                // Shadow map ortho frustum covers central village (±78u); skip projection & PCF completely outside ±110u!
                float shadow = 1.0;
                if (abs(vWorldPos.x) < 110.0 && abs(vWorldPos.z) < 110.0) {
                    shadow = (ndotl > 0.002 || skinWrapMask > 0.5) ? sampleShadowPCF(vLightPos, max(ndotl, 0.02), dist) : 0.0;
                }
                shadow = mix(shadow, 1.0, wOvercast * 0.78);

                vec3 baseSunCol = vec3(1.88, 1.68, 1.36);
                if (uSeason.y < 0.999) {
                    baseSunCol = vec3(1.94, 1.76, 1.50) * sSpring
                        + baseSunCol * uSeason.y
                        + vec3(2.04, 1.48, 0.96) * sAutumn
                        + vec3(1.56, 1.66, 1.88) * sWinter;
                }
                vec3 sunCol = (wOvercast > 0.001)
                    ? mix(baseSunCol, vec3(0.38, 0.43, 0.52), wOvercast * 0.82)
                    : baseSunCol;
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
                    float bg = clamp(dot(V, backDir), 0.0, 1.0);
                    float backGlow = (bg * bg) * sqrt(bg * sqrt(bg));
                    float sunSide = 0.35 + 0.65 * shadow;
                    sss = albedo * sssTint * (backGlow * uTranslucency * sunSide * 0.72 * (1.0 - wOvercast * 0.72));
                }

                // Cool skylight fill + warm olive ground bounce + Fresnel sky glaze + subtle horizon rim
                float hemiT = N.y * 0.5 + 0.5;
                vec3 baseSkyFill = vec3(0.25, 0.33, 0.45);
                vec3 baseGroundB = vec3(0.11, 0.12, 0.06);
                if (uSeason.y < 0.999) {
                    baseSkyFill = vec3(0.28, 0.37, 0.50) * sSpring
                        + baseSkyFill * uSeason.y
                        + vec3(0.29, 0.31, 0.40) * sAutumn
                        + vec3(0.32, 0.40, 0.54) * sWinter;
                    baseGroundB = vec3(0.13, 0.15, 0.08) * sSpring
                        + baseGroundB * uSeason.y
                        + vec3(0.15, 0.10, 0.05) * sAutumn
                        + vec3(0.22, 0.26, 0.33) * sWinter;
                }
                vec3 skyFill = baseSkyFill;
                vec3 envCol = vec3(0.32, 0.40, 0.52);
                if (wOvercast > 0.001) {
                    vec3 overcastSkyFill = mix(vec3(0.30, 0.35, 0.42), vec3(0.46, 0.52, 0.60), wSnowFall * 0.75 + wFogBoost * 0.35);
                    skyFill = mix(baseSkyFill, overcastSkyFill, wOvercast);
                    envCol = mix(envCol, vec3(0.42, 0.48, 0.56), wOvercast);
                }
                vec3 groundBounce = baseGroundB;
                float gbMix = max(wOvercast, effSnow);
                if (gbMix > 0.001) {
                    vec3 overcastGroundB = mix(vec3(0.11, 0.12, 0.14), vec3(0.26, 0.30, 0.36), effSnow * 0.85);
                    groundBounce = mix(baseGroundB, overcastGroundB, gbMix);
                }
                vec3 hemiAmbient = mix(groundBounce, skyFill, hemiT) * albedo;
                float nv1 = clamp(1.0 - ndotv, 0.0, 1.0);
                float nv2 = nv1 * nv1;
                float skyFresnel = (nv2 * nv2) * (1.0 - roughness) * 0.28 * (1.0 + wWet * 1.15);
                vec3 envGlaze = mix(envCol, albedo, metalness) * skyFresnel * (0.45 + 0.55 * hemiT);
                vec3 rim = albedo * vec3(0.11, 0.13, 0.17) * max(dot(N, vec3(0.648, 0.432, 0.627)), 0.0);
                vec3 hdr = hemiAmbient + envGlaze + diffuse + specular + sss + rim + moltenEmit;
                if (woolSheenMask > 0.001) {
                    hdr += albedo * vec3(0.42, 0.39, 0.35) * (nv2 * nv1) * woolSheenMask * (0.35 + 0.65 * hemiT);
                }
                if (grassSheenMask > 0.001) {
                    vec3 grassSheenTint = (uSeason.y < 0.999)
                        ? (vec3(0.28, 0.36, 0.14) * sSpring + vec3(0.26, 0.32, 0.14) * uSeason.y + vec3(0.36, 0.24, 0.08) * sAutumn + vec3(0.18, 0.22, 0.26) * sWinter)
                        : vec3(0.26, 0.32, 0.14);
                    hdr += albedo * grassSheenTint * (nv2 * nv1) * grassSheenMask * (0.30 + 0.70 * ndotl * shadow);
                }
                if (wFlash > 0.001) {
                    hdr += vec3(0.85, 0.94, 1.25) * wFlash * (0.42 + 0.58 * hemiT) * albedo;
                }

                // Warm sunlit European aerial perspective haze matching sky horizon (+ unified dynamic weather fog, cleared cleanly from planetary orbit)
                float orbitalClear = smoothstep(8500.0, 68000.0, uCamPos.y);
                float fogDist = dist * fogScale * (1.0 + wFogBoost * 2.55);
                float maxFog = mix(0.36, 0.86, wFogBoost) * (1.0 - orbitalClear * 0.94);
                if (maxFog > 0.001 && fogDist > 0.01) {
                    float fogAmt = clamp(1.0 - exp(-(fogDist * fogDist)), 0.0, maxFog);
                    vec3 fogCol = vec3(0.60, 0.58, 0.50);
                    if (uSeason.y < 0.999) {
                        fogCol = vec3(0.62, 0.65, 0.70) * sSpring
                            + fogCol * uSeason.y
                            + vec3(0.68, 0.54, 0.40) * sAutumn
                            + vec3(0.66, 0.73, 0.82) * sWinter;
                    }
                    float wfBlend = clamp(max(wOvercast, wFogBoost), 0.0, 1.0);
                    if (wfBlend > 0.001) {
                        vec3 weatherFog = mix(vec3(0.64, 0.68, 0.72), vec3(0.34, 0.39, 0.46), clamp(wRain * 1.15, 0.0, 1.0));
                        weatherFog = mix(weatherFog, vec3(0.70, 0.75, 0.82), clamp(wSnowFall * 1.15, 0.0, 1.0));
                        weatherFog += vec3(0.34, 0.40, 0.54) * wFlash;
                        fogCol = mix(fogCol, weatherFog, wfBlend);
                    }
                    if (orbitalClear > 0.001) {
                        fogCol = mix(fogCol, vec3(0.36, 0.52, 0.76), orbitalClear * 0.65);
                    }
                    hdr = mix(hdr, fogCol, fogAmt);
                }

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
                gl_FragColor = vec4(fastGamma(mapped), outAlpha);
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
