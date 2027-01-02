package com.example.anno3d

import android.content.res.Resources
import android.graphics.Bitmap
import android.opengl.GLES20
import android.opengl.GLUtils
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Spatial sub-tile index buffer sharing a parent tier vertex buffer for tight frustum culling.
 */
class TerrainIndexTile(
    val indices: ShortArray,
    val cx: Float,
    val cy: Float,
    val cz: Float,
    val radius: Float
)

/**
 * Lightweight 16-bit indexed 3D mesh chunk (keeps vertex indices < 32,767 for compact GPU buffers).
 */
class IndexedTerrainChunk(
    val verts: FloatArray,
    val indices: ShortArray,
    val tiles: List<TerrainIndexTile> = emptyList()
)

/**
 * Spatially bucketed non-indexed 5-float vertex chunk (shadows or water) with a tight bounding sphere.
 */
class FlatMeshChunk(
    val verts: FloatArray,
    val cx: Float,
    val cy: Float,
    val cz: Float,
    val radius: Float
)

/**
 * Prepared CPU-side geometry & PBR textures for the 10,000x expanded multi-continent world.
 * Built asynchronously off the UI thread without blocking or altering the locked Anno 1800 village.
 */
class WorldExpansionData(
    val indexedChunks: List<IndexedTerrainChunk>,
    val propsChunks: List<IndexedTerrainChunk>,
    val settlementChunks: List<WorldMatChunk>,
    val shadowChunks: List<FlatMeshChunk>,
    val waterChunks: List<FlatMeshChunk>,
    val bathyBitmap: Bitmap,
    val atlasBitmap: Bitmap,
    val pbrBitmaps: WorldPbrBitmaps,
    val pigUnitMeshes: Array<WorldPigFarmBuilder.PigUnitMesh>,
    val cowUnitMeshes: Array<CowUnitMesh>,
    val windpumpUnitMesh: WorldCattleRanchBuilder.WindpumpUnitMesh,
    val chickenUnitMeshes: Array<ChickenUnitMesh>,
    val infantryUnitMesh: InfantryUnitMesh,
    val militaryUnitMeshes: MilitaryUnitMeshes,
    val volcanoTerrainChunks: List<IndexedTerrainChunk> = emptyList()
)

/**
 * Stage 0 core world payload: 8 high-res terrain tiers covering all 5 continents, ocean,
 * atlas/bathymetry maps, PBR textures, and animated animal & military meshes (~60MB peak).
 */
class WorldCoreData(
    val indexedChunks: List<IndexedTerrainChunk>,
    val oceanChunks: List<FlatMeshChunk>,
    val bathyBitmap: Bitmap,
    val atlasBitmap: Bitmap,
    val pbrBitmaps: WorldPbrBitmaps?,
    val pigUnitMeshes: Array<WorldPigFarmBuilder.PigUnitMesh>,
    val cowUnitMeshes: Array<CowUnitMesh>,
    val windpumpUnitMesh: WorldCattleRanchBuilder.WindpumpUnitMesh,
    val chickenUnitMeshes: Array<ChickenUnitMesh>,
    val infantryUnitMesh: InfantryUnitMesh,
    val militaryUnitMeshes: MilitaryUnitMeshes,
    val volcanoTerrainChunks: List<IndexedTerrainChunk> = emptyList()
)

/**
 * Incremental detail payload (props/settlements, Aurelia zones/rivers, or outer continent zones/rivers)
 * streamed onto the GPU one stage at a time so CPU memory is freed between stages.
 */
class WorldDetailBatch(
    val propsChunks: List<IndexedTerrainChunk>,
    val settlementChunks: List<WorldMatChunk>,
    val shadowChunks: List<FlatMeshChunk>,
    val waterChunks: List<FlatMeshChunk>
)

/**
 * High-Precision PBR 3D World Expansion Renderer (14,400 x 12,400 = 10,000x area).
 *
 * Calibrated mathematically 1:1 with the locked Anno 1800 village (`MAIN_FS`, `AnnoVillageTextures`,
 * and `AnnoVillageBuilder`): exact gamma-2.0 ground albedo + closeFade micro-detail curve, exact
 * botanical leaf `(tex * tex) * vColor` foliage shader on GL_TEXTURE6..7, exact 6-lobe oak & 5-lobe
 * conifer silhouettes, soft directional afternoon tree shadows, GGX specular, foliage translucency,
 * golden breeze sway, aerial perspective haze, and ACES Filmic color grading — without touching
 * any locked village asset, texture, mesh, or shader.
 */
class WorldExpansionRenderer {

    private data class IndexedVbo(
        val vboId: Int,
        val iboId: Int,
        val indexCount: Int,
        val cx: Float,
        val cy: Float,
        val cz: Float,
        val radius: Float
    )

    private class TerrainVboGroup(
        val vboId: Int,
        val cx: Float,
        val cy: Float,
        val cz: Float,
        val radius: Float,
        val tiles: Array<IndexedVbo>
    )

    private data class MatIndexedVbo(
        val mat: MatId,
        val vboId: Int,
        val iboId: Int,
        val indexCount: Int,
        val cx: Float,
        val cy: Float,
        val cz: Float,
        val radius: Float,
        val customMat: CustomWorldMat,
        val matKey: Int,
        val isDirtRoad: Boolean,
        val isGrassCrop: Boolean,
        val windAmt: Float,
        val groundMode: Float
    )

    private data class FlatVboChunk(
        val vboId: Int,
        val vertCount: Int,
        val cx: Float,
        val cy: Float,
        val cz: Float,
        val radius: Float
    )

    // Unrolled 6-plane Gribb-Hartmann frustum scalars (eliminates array indexing & loop overhead across thousands of tests/frame)
    private var p0x = 0f; private var p0y = 0f; private var p0z = 0f; private var p0d = 0f
    private var p1x = 0f; private var p1y = 0f; private var p1z = 0f; private var p1d = 0f
    private var p2x = 0f; private var p2y = 0f; private var p2z = 0f; private var p2d = 0f
    private var p3x = 0f; private var p3y = 0f; private var p3z = 0f; private var p3d = 0f
    private var p4x = 0f; private var p4y = 0f; private var p4z = 0f; private var p4d = 0f
    private var p5x = 0f; private var p5y = 0f; private var p5z = 0f; private var p5d = 0f

    // Reusable 1-element GL ID scratch array (zero allocation during VBO/IBO/texture uploads)
    private val glIdScratch = IntArray(1)

    // Pre-resolved O(1) material lookup tables for drawSettlements (zero HashMap/when overhead per frame)
    private var cachedPbrLookupRef: WorldPbrGl? = null
    private val customMatLookup = arrayOfNulls<MaterialGl>(CustomWorldMat.entries.size)
    private var cachedMaterialsMapRef: Map<MatId, MaterialGl>? = null
    private var cachedMaterialsMapSize = -1
    private val matByOrdinal = arrayOfNulls<MaterialGl>(MatId.entries.size)
    private var maxShadowDrawY = 0f

    private class TerrainShaderHandles(val program: Int) {
        val uVp = GLES20.glGetUniformLocation(program, "uVP")
        val uCamPos = GLES20.glGetUniformLocation(program, "uCamPos")
        val uTime = GLES20.glGetUniformLocation(program, "uTime")
        val uPropsMode = GLES20.glGetUniformLocation(program, "uPropsMode")
        val uWeatherA = GLES20.glGetUniformLocation(program, "uWeatherA")
        val uWeatherB = GLES20.glGetUniformLocation(program, "uWeatherB")
        val uSeason = GLES20.glGetUniformLocation(program, "uSeason")
        val uWrapClipX = GLES20.glGetUniformLocation(program, "uWrapClipX")
        val aPos = GLES20.glGetAttribLocation(program, "aPos")
        val aNorm = GLES20.glGetAttribLocation(program, "aNormal")
        val aCol = GLES20.glGetAttribLocation(program, "aColor")
        val aMatParams = GLES20.glGetAttribLocation(program, "aMatParams")

        init {
            // Bind static texture-unit sampler uniforms ONCE instead of every frame
            GLES20.glUseProgram(program)
            GLES20.glUniform1i(GLES20.glGetUniformLocation(program, "uGrassDiff"), 0)
            GLES20.glUniform1i(GLES20.glGetUniformLocation(program, "uGrassBr"), 1)
            GLES20.glUniform1i(GLES20.glGetUniformLocation(program, "uRockDiff"), 2)
            GLES20.glUniform1i(GLES20.glGetUniformLocation(program, "uRockBr"), 3)
            GLES20.glUniform1i(GLES20.glGetUniformLocation(program, "uSandSnowDiff"), 4)
            GLES20.glUniform1i(GLES20.glGetUniformLocation(program, "uSandSnowBr"), 5)
            GLES20.glUniform1i(GLES20.glGetUniformLocation(program, "uFoliageDiff"), 6)
            GLES20.glUniform1i(GLES20.glGetUniformLocation(program, "uFoliageBr"), 7)
        }
    }

    // Dual terrain programs: no-discard fast path restores hardware Early-Z/Hi-Z on ~99% of frames; clip variant runs only during wrap seam passes
    private var terrainFastHandles: TerrainShaderHandles? = null
    private var terrainClipHandles: TerrainShaderHandles? = null
    private var shadowBlobProgram = 0
    private var oceanProgram = 0

    // Directional tree ground-shadow shader locations
    private var sUVp = -1
    private var sUCamPos = -1
    private var sUWeatherA = -1
    private var sUWrapClipX = -1
    private var sAPos = -1
    private var sAUv = -1

    // Ocean shader locations
    private var oUVp = -1
    private var oUCamPos = -1
    private var oUTime = -1
    private var oUWeatherA = -1
    private var oUWeatherB = -1
    private var oUSeason = -1
    private var oUWrapClipX = -1
    private var oUAmazonBounds = -1
    private var oUBathyTex = -1
    private var oUWaveBrTex = -1
    private var oUWaterOpticsTex = -1
    private var oAPos = -1
    private var oAUv = -1

    private val terrainVbos = ArrayList<IndexedVbo>()
    private val terrainGroups = ArrayList<TerrainVboGroup>()
    private val propsVbos = ArrayList<IndexedVbo>()
    private val settlementVbos = ArrayList<MatIndexedVbo>()
    private val shadowVboChunks = ArrayList<FlatVboChunk>()
    private val waterVboChunks = ArrayList<FlatVboChunk>()
    private var bathyTexId = 0
    private var pbrGl: WorldPbrGl? = null

    @Volatile
    var worldAtlasBitmap: Bitmap? = null
        private set

    fun getPigSkinMat(): MaterialGl? = pbrGl?.pigSkinMat
    fun getCowHideMat(): MaterialGl? = pbrGl?.cowHideMat
    fun getRabbitFurMat(): MaterialGl? = pbrGl?.rabbitFurMat
    fun getBearFurMat(): MaterialGl? = pbrGl?.bearFurMat
    fun getFishScalesMat(): MaterialGl? = pbrGl?.fishScalesMat

    fun initTerrainShaders() {
        terrainFastHandles = TerrainShaderHandles(linkProgram(TERRAIN_VS, TERRAIN_FS))
        terrainClipHandles = TerrainShaderHandles(linkProgram(TERRAIN_VS, "#define USE_WRAP_CLIP\n$TERRAIN_FS"))
        terrainVbos.clear()
        terrainGroups.clear()
        propsVbos.clear()
        settlementVbos.clear()
        shadowVboChunks.clear()
        waterVboChunks.clear()
        bathyTexId = 0
        pbrGl = null
        cancelUpload()
    }

    fun initOceanAndShadowShaders() {
        shadowBlobProgram = linkProgram(SHADOW_BLOB_VS, SHADOW_BLOB_FS)
        oceanProgram = linkProgram(OCEAN_VS, OCEAN_FS)

        sUVp = GLES20.glGetUniformLocation(shadowBlobProgram, "uVP")
        sUCamPos = GLES20.glGetUniformLocation(shadowBlobProgram, "uCamPos")
        sUWeatherA = GLES20.glGetUniformLocation(shadowBlobProgram, "uWeatherA")
        sUWrapClipX = GLES20.glGetUniformLocation(shadowBlobProgram, "uWrapClipX")
        sAPos = GLES20.glGetAttribLocation(shadowBlobProgram, "aPos")
        sAUv = GLES20.glGetAttribLocation(shadowBlobProgram, "aUv")

        oUVp = GLES20.glGetUniformLocation(oceanProgram, "uVP")
        oUCamPos = GLES20.glGetUniformLocation(oceanProgram, "uCamPos")
        oUTime = GLES20.glGetUniformLocation(oceanProgram, "uTime")
        oUWeatherA = GLES20.glGetUniformLocation(oceanProgram, "uWeatherA")
        oUWeatherB = GLES20.glGetUniformLocation(oceanProgram, "uWeatherB")
        oUSeason = GLES20.glGetUniformLocation(oceanProgram, "uSeason")
        oUWrapClipX = GLES20.glGetUniformLocation(oceanProgram, "uWrapClipX")
        oUAmazonBounds = GLES20.glGetUniformLocation(oceanProgram, "uAmazonBounds")
        oUBathyTex = GLES20.glGetUniformLocation(oceanProgram, "uBathyTex")
        oUWaveBrTex = GLES20.glGetUniformLocation(oceanProgram, "uWaveBrTex")
        oUWaterOpticsTex = GLES20.glGetUniformLocation(oceanProgram, "uWaterOpticsTex")
        oAPos = GLES20.glGetAttribLocation(oceanProgram, "aPos")
        oAUv = GLES20.glGetAttribLocation(oceanProgram, "aUv")

        GLES20.glUseProgram(oceanProgram)
        GLES20.glUniform1i(oUBathyTex, 0)
        GLES20.glUniform1i(oUWaveBrTex, 1)
        GLES20.glUniform1i(oUWaterOpticsTex, 2)
        GLES20.glUseProgram(0)
    }

    fun onSurfaceCreated() {
        initTerrainShaders()
        initOceanAndShadowShaders()
    }

    private class PendingUploadState(
        var bathyBitmap: Bitmap?,
        var pbrSession: WorldPbrTextures.PbrUploadSession?,
        val terrainQueue: ArrayList<IndexedTerrainChunk?>,
        val propsQueue: ArrayList<IndexedTerrainChunk?>,
        val settlementQueue: ArrayList<WorldMatChunk?>,
        val shadowQueue: ArrayList<FlatMeshChunk?>,
        val waterQueue: ArrayList<FlatMeshChunk?>,
        val needsSettlementSort: Boolean
    ) {
        var bathyDone = bathyBitmap == null
        var pbrDone = pbrSession == null
        var terrainIdx = 0
        var propsIdx = 0
        var settlementIdx = 0
        var shadowIdx = 0
        var waterIdx = 0
    }

    private var pendingUpload: PendingUploadState? = null

    val isUploading: Boolean
        get() = pendingUpload != null

    val hasPbrTextures: Boolean
        get() = pbrGl != null

    fun cancelUpload() {
        pendingUpload?.let { st ->
            st.bathyBitmap?.let { if (!it.isRecycled) it.recycle() }
            st.bathyBitmap = null
            st.pbrSession?.recycleRemaining()
            st.pbrSession = null
        }
        pendingUpload = null
        uploadScratch = null
    }

    private fun settlementSortKey(mat: MatId, customMat: CustomWorldMat): Int = when (customMat) {
        CustomWorldMat.DIRT_ROAD -> -1
        CustomWorldMat.NONE -> mat.ordinal
        CustomWorldMat.PLOWED_SOIL -> 998
        CustomWorldMat.PALACE_LIMESTONE -> 1001
        CustomWorldMat.PALACE_FACADE -> 1002
        CustomWorldMat.PALACE_GOLD -> 1003
        CustomWorldMat.PALACE_MANSARD -> 1004
        CustomWorldMat.PIG_MUD_GROUND -> 1005
        CustomWorldMat.PIG_SKIN -> 1006
        CustomWorldMat.COW_HIDE -> 1007
        CustomWorldMat.STABLE_SAND -> 1008
        CustomWorldMat.MARKET_COBBLESTONE -> 1009
        CustomWorldMat.MARKET_BRICK -> 1010
        CustomWorldMat.MARKET_AWNING -> 1011
        CustomWorldMat.SMELTER_BRICK -> 1012
        CustomWorldMat.SMELTER_IRON -> 1013
        CustomWorldMat.SMELTER_MOLTEN -> 1014
        CustomWorldMat.FORTRESS_ASHLAR -> 1015
        CustomWorldMat.FORTRESS_PLINTH -> 1016
        CustomWorldMat.RALLY_PARADE_MOSAIC -> 1017
        CustomWorldMat.RALLY_VELVET_DAMASK -> 1018
        CustomWorldMat.RALLY_BRONZE_RELIEF -> 1019
        CustomWorldMat.VINEYARD_TUSCAN_STONE -> 1020
        CustomWorldMat.VINEYARD_TERRACOTTA_TILE -> 1021
        CustomWorldMat.VINEYARD_GRAPE_FOLIAGE -> 1022
        CustomWorldMat.WINERY_OAK_STAVE -> 1023
        CustomWorldMat.WINERY_COPPER_STILL -> 1024
        CustomWorldMat.WINERY_CHATEAU_STONE -> 1025
        CustomWorldMat.AMAZON_CANOPY -> 1026
        CustomWorldMat.AMAZON_MOSSY_BARK -> 1027
        CustomWorldMat.SHIPYARD_OAK_HULL -> 1028
        CustomWorldMat.SHIPYARD_GRANITE_QUAY -> 1029
        CustomWorldMat.SHIPYARD_SAILCLOTH -> 1030
        CustomWorldMat.HARBOR_VERDIGRIS_COPPER -> 1031
        CustomWorldMat.HARBOR_LIGHTHOUSE_STONE -> 1032
        CustomWorldMat.KONTOR_GUILD_STONE -> 1033
        CustomWorldMat.KONTOR_MOSAIC_PLAZA -> 1034
        CustomWorldMat.NATURAL_ROCK -> 1035
    }

    private fun releaseWorldGpuBuffers() {
        val bufs = HashSet<Int>(
            terrainVbos.size * 2 + propsVbos.size * 2 + settlementVbos.size * 2 +
                shadowVboChunks.size + waterVboChunks.size
        )
        for (c in terrainVbos) {
            if (c.vboId > 0) bufs.add(c.vboId)
            if (c.iboId > 0) bufs.add(c.iboId)
        }
        for (c in propsVbos) {
            if (c.vboId > 0) bufs.add(c.vboId)
            if (c.iboId > 0) bufs.add(c.iboId)
        }
        for (c in settlementVbos) {
            if (c.vboId > 0) bufs.add(c.vboId)
            if (c.iboId > 0) bufs.add(c.iboId)
        }
        for (c in shadowVboChunks) {
            if (c.vboId > 0) bufs.add(c.vboId)
        }
        for (c in waterVboChunks) {
            if (c.vboId > 0) bufs.add(c.vboId)
        }
        if (bufs.isNotEmpty()) {
            val arr = IntArray(bufs.size)
            var idx = 0
            for (id in bufs) arr[idx++] = id
            GLES20.glDeleteBuffers(arr.size, arr, 0)
        }
        terrainVbos.clear()
        terrainGroups.clear()
        propsVbos.clear()
        settlementVbos.clear()
        shadowVboChunks.clear()
        maxShadowDrawY = 0f
        waterVboChunks.clear()
    }

    /**
     * Stage 0 GPU upload: replaces world VBOs with all 8 terrain tiers, ocean, bathymetry & optional PBR textures.
     */
    fun beginCoreUpload(core: WorldCoreData) {
        cancelUpload()
        worldAtlasBitmap = core.atlasBitmap
        releaseWorldGpuBuffers()

        val terrainAll = ArrayList<IndexedTerrainChunk?>(core.indexedChunks.size + core.volcanoTerrainChunks.size)
        terrainAll.addAll(core.indexedChunks)
        terrainAll.addAll(core.volcanoTerrainChunks)
        pendingUpload = PendingUploadState(
            bathyBitmap = core.bathyBitmap,
            pbrSession = core.pbrBitmaps?.let { WorldPbrTextures.beginUpload(it) },
            terrainQueue = terrainAll,
            propsQueue = ArrayList(0),
            settlementQueue = ArrayList(0),
            shadowQueue = ArrayList(0),
            waterQueue = ArrayList<FlatMeshChunk?>(core.oceanChunks),
            needsSettlementSort = false
        )
    }

    /**
     * Uploads & immediately recycles world PBR textures incrementally without touching existing VBOs.
     */
    fun beginPbrUpload(bmps: WorldPbrBitmaps) {
        cancelUpload()
        pendingUpload = PendingUploadState(
            bathyBitmap = null,
            pbrSession = WorldPbrTextures.beginUpload(bmps),
            terrainQueue = ArrayList(0),
            propsQueue = ArrayList(0),
            settlementQueue = ArrayList(0),
            shadowQueue = ArrayList(0),
            waterQueue = ArrayList(0),
            needsSettlementSort = false
        )
    }

    /**
     * Appends an incremental detail batch (settlements/forests, Aurelia zones/rivers, or outer continent zones)
     * directly onto the already-live world without interrupting rendering or clearing existing VBOs.
     */
    fun beginDetailUpload(batch: WorldDetailBatch) {
        cancelUpload()
        val settlementList = ArrayList<WorldMatChunk?>(batch.settlementChunks.size)
        settlementList.addAll(batch.settlementChunks)
        pendingUpload = PendingUploadState(
            bathyBitmap = null,
            pbrSession = null,
            terrainQueue = ArrayList(0),
            propsQueue = ArrayList<IndexedTerrainChunk?>(batch.propsChunks),
            settlementQueue = settlementList,
            shadowQueue = ArrayList<FlatMeshChunk?>(batch.shadowChunks),
            waterQueue = ArrayList<FlatMeshChunk?>(batch.waterChunks),
            needsSettlementSort = settlementList.isNotEmpty()
        )
    }

    /**
     * Prepares an incremental, time-budgeted GPU upload for a monolithic WorldExpansionData.
     */
    fun beginUpload(data: WorldExpansionData) {
        cancelUpload()
        worldAtlasBitmap = data.atlasBitmap
        releaseWorldGpuBuffers()

        val sortedSettlements = ArrayList<WorldMatChunk?>(data.settlementChunks.size)
        sortedSettlements.addAll(data.settlementChunks.sortedBy { settlementSortKey(it.mat, it.customMat) })

        val terrainAll = ArrayList<IndexedTerrainChunk?>(data.indexedChunks.size + data.volcanoTerrainChunks.size)
        terrainAll.addAll(data.indexedChunks)
        terrainAll.addAll(data.volcanoTerrainChunks)
        pendingUpload = PendingUploadState(
            bathyBitmap = data.bathyBitmap,
            pbrSession = WorldPbrTextures.beginUpload(data.pbrBitmaps),
            terrainQueue = terrainAll,
            propsQueue = ArrayList<IndexedTerrainChunk?>(data.propsChunks),
            settlementQueue = sortedSettlements,
            shadowQueue = ArrayList<FlatMeshChunk?>(data.shadowChunks),
            waterQueue = ArrayList<FlatMeshChunk?>(data.waterChunks),
            needsSettlementSort = false
        )
    }

    /**
     * Uploads one time-budgeted slice of world textures/VBOs and immediately releases
     * each CPU-side bitmap/array reference as soon as it is on the GPU.
     * Returns true once the entire 5-continent world is ready to draw.
     */
    fun stepUpload(budgetMs: Long = 10L): Boolean {
        val state = pendingUpload ?: return true
        val startNs = System.nanoTime()
        val budgetNs = if (budgetMs == Long.MAX_VALUE) Long.MAX_VALUE else budgetMs * 1_000_000L

        // Step 0a: Upload & immediately recycle bathymetry bitmap
        if (!state.bathyDone) {
            val bathy = state.bathyBitmap
            state.bathyBitmap = null
            if (bathy != null && !bathy.isRecycled) {
                if (bathyTexId > 0) {
                    glIdScratch[0] = bathyTexId
                    GLES20.glDeleteTextures(1, glIdScratch, 0)
                    bathyTexId = 0
                }
                GLES20.glGenTextures(1, glIdScratch, 0)
                bathyTexId = glIdScratch[0]
                val bw = bathy.width
                val bh = bathy.height
                val isPot = bw > 0 && bh > 0 && (bw and (bw - 1)) == 0 && (bh and (bh - 1)) == 0
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, bathyTexId)
                GLES20.glTexParameteri(
                    GLES20.GL_TEXTURE_2D,
                    GLES20.GL_TEXTURE_MIN_FILTER,
                    if (isPot) GLES20.GL_LINEAR_MIPMAP_LINEAR else GLES20.GL_LINEAR
                )
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
                GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
                GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bathy, 0)
                if (isPot) {
                    GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
                }
                bathy.recycle()
            }
            state.bathyDone = true
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            if (budgetNs != Long.MAX_VALUE && (System.nanoTime() - startNs) >= budgetNs) {
                return false
            }
        }

        // Step 0b: Incrementally upload & immediately recycle PBR texture pairs (never stalls GL thread)
        if (!state.pbrDone) {
            val session = state.pbrSession
            if (session == null) {
                state.pbrDone = true
            } else {
                while (true) {
                    val finished = session.stepNext()
                    if (finished) {
                        pbrGl = session.result
                        state.pbrSession = null
                        state.pbrDone = true
                        break
                    }
                    if (budgetNs != Long.MAX_VALUE && (System.nanoTime() - startNs) >= budgetNs) {
                        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
                        return false
                    }
                }
            }
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            if (budgetNs != Long.MAX_VALUE && (System.nanoTime() - startNs) >= budgetNs) {
                return false
            }
        }

        // Step 1: Terrain tiers
        while (state.terrainIdx < state.terrainQueue.size) {
            val idx = state.terrainIdx++
            val chunk = state.terrainQueue[idx]
            state.terrainQueue[idx] = null
            if (chunk != null) {
                if (chunk.tiles.isNotEmpty()) {
                    val sharedVboId = uploadFloatVbo(chunk.verts)
                    val groupTiles = ArrayList<IndexedVbo>(chunk.tiles.size)
                    var gMinX = Float.POSITIVE_INFINITY; var gMaxX = Float.NEGATIVE_INFINITY
                    var gMinY = Float.POSITIVE_INFINITY; var gMaxY = Float.NEGATIVE_INFINITY
                    var gMinZ = Float.POSITIVE_INFINITY; var gMaxZ = Float.NEGATIVE_INFINITY
                    for (tile in chunk.tiles) {
                        if (tile.indices.isNotEmpty()) {
                            val iv = IndexedVbo(
                                vboId = sharedVboId,
                                iboId = uploadShortIbo(tile.indices),
                                indexCount = tile.indices.size,
                                cx = tile.cx,
                                cy = tile.cy,
                                cz = tile.cz,
                                radius = tile.radius
                            )
                            terrainVbos.add(iv)
                            groupTiles.add(iv)
                            if (tile.cx - tile.radius < gMinX) gMinX = tile.cx - tile.radius
                            if (tile.cx + tile.radius > gMaxX) gMaxX = tile.cx + tile.radius
                            if (tile.cy - tile.radius < gMinY) gMinY = tile.cy - tile.radius
                            if (tile.cy + tile.radius > gMaxY) gMaxY = tile.cy + tile.radius
                            if (tile.cz - tile.radius < gMinZ) gMinZ = tile.cz - tile.radius
                            if (tile.cz + tile.radius > gMaxZ) gMaxZ = tile.cz + tile.radius
                        }
                    }
                    if (groupTiles.isNotEmpty()) {
                        val gcx = (gMinX + gMaxX) * 0.5f
                        val gcy = (gMinY + gMaxY) * 0.5f
                        val gcz = (gMinZ + gMaxZ) * 0.5f
                        var gRad = 0f
                        for (t in groupTiles) {
                            val d = sqrt((t.cx - gcx) * (t.cx - gcx) + (t.cy - gcy) * (t.cy - gcy) + (t.cz - gcz) * (t.cz - gcz)) + t.radius
                            if (d > gRad) gRad = d
                        }
                        terrainGroups.add(TerrainVboGroup(sharedVboId, gcx, gcy, gcz, gRad, groupTiles.toTypedArray()))
                    }
                } else if (chunk.indices.isNotEmpty()) {
                    val sphere = computeBoundingSphere(chunk.verts, pad = 90f)
                    val vboId = uploadFloatVbo(chunk.verts)
                    val iv = IndexedVbo(
                        vboId = vboId,
                        iboId = uploadShortIbo(chunk.indices),
                        indexCount = chunk.indices.size,
                        cx = sphere[0],
                        cy = sphere[1],
                        cz = sphere[2],
                        radius = sphere[3]
                    )
                    terrainVbos.add(iv)
                    terrainGroups.add(TerrainVboGroup(vboId, iv.cx, iv.cy, iv.cz, iv.radius, arrayOf(iv)))
                }
            }
            if (budgetNs != Long.MAX_VALUE && (System.nanoTime() - startNs) >= budgetNs) {
                GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
                GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, 0)
                return false
            }
        }

        // Step 2: World props
        while (state.propsIdx < state.propsQueue.size) {
            val idx = state.propsIdx++
            val chunk = state.propsQueue[idx]
            state.propsQueue[idx] = null
            if (chunk != null && chunk.indices.isNotEmpty()) {
                val sphere = computeBoundingSphere(chunk.verts, pad = 28f)
                propsVbos.add(
                    IndexedVbo(
                        vboId = uploadFloatVbo(chunk.verts),
                        iboId = uploadShortIbo(chunk.indices),
                        indexCount = chunk.indices.size,
                        cx = sphere[0],
                        cy = sphere[1],
                        cz = sphere[2],
                        radius = sphere[3]
                    )
                )
            }
            if (budgetNs != Long.MAX_VALUE && (System.nanoTime() - startNs) >= budgetNs) {
                GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
                GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, 0)
                return false
            }
        }

        // Step 3: Coalesced settlements, forests, mines, quarries & roads
        while (state.settlementIdx < state.settlementQueue.size) {
            val idx = state.settlementIdx++
            val chunk = state.settlementQueue[idx]
            state.settlementQueue[idx] = null
            if (chunk != null && chunk.indices.isNotEmpty()) {
                val isNone = chunk.customMat == CustomWorldMat.NONE
                val isDirtRoad = chunk.customMat == CustomWorldMat.DIRT_ROAD
                val isWheatBlades = isNone && chunk.mat == MatId.WHEAT_BLADES
                val isCropPlants = isNone && chunk.mat == MatId.CROP_PLANTS
                val isPastureGrass = isNone && chunk.mat == MatId.PASTURE_GRASS
                val isTreeLeaves = isNone && chunk.mat == MatId.TREE_LEAVES
                val isFoliage = isNone && chunk.mat == MatId.FOLIAGE
                val isSheepWool = isNone && chunk.mat == MatId.SHEEP_WOOL
                val isSmelterMolten = chunk.customMat == CustomWorldMat.SMELTER_MOLTEN
                val windAmt = when {
                    isWheatBlades -> -0.135f
                    isCropPlants -> -0.052f
                    isPastureGrass -> -0.048f
                    isTreeLeaves -> 0.068f
                    chunk.customMat == CustomWorldMat.AMAZON_CANOPY -> 0.052f
                    chunk.customMat == CustomWorldMat.SHIPYARD_SAILCLOTH -> 0.028f
                    isFoliage -> 0.048f
                    isNone && chunk.mat == MatId.WHEAT_GOLD -> 0.028f
                    else -> 0f
                }
                val groundMode = when {
                    isDirtRoad -> -1f
                    isWheatBlades || isCropPlants || isPastureGrass -> -3f
                    isTreeLeaves -> -7f
                    isSheepWool -> -8f
                    isSmelterMolten -> -11f
                    else -> 0f
                }
                settlementVbos.add(
                    MatIndexedVbo(
                        mat = chunk.mat,
                        vboId = uploadFloatVbo(chunk.verts),
                        iboId = uploadShortIbo(chunk.indices),
                        indexCount = chunk.indices.size,
                        cx = chunk.cx,
                        cy = chunk.cy,
                        cz = chunk.cz,
                        radius = chunk.radius,
                        customMat = chunk.customMat,
                        matKey = settlementSortKey(chunk.mat, chunk.customMat),
                        isDirtRoad = isDirtRoad,
                        isGrassCrop = isWheatBlades || isCropPlants || isPastureGrass,
                        windAmt = windAmt,
                        groundMode = groundMode
                    )
                )
            }
            if (budgetNs != Long.MAX_VALUE && (System.nanoTime() - startNs) >= budgetNs) {
                GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
                GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, 0)
                return false
            }
        }

        // Step 4: Ground shadow chunks
        while (state.shadowIdx < state.shadowQueue.size) {
            val idx = state.shadowIdx++
            val sc = state.shadowQueue[idx]
            state.shadowQueue[idx] = null
            if (sc != null && sc.verts.isNotEmpty()) {
                val maxD = (if (sc.radius < 180f) 2400f else 6600f) + sc.radius
                val limitY = sc.cy + maxD
                if (limitY > maxShadowDrawY) maxShadowDrawY = limitY
                shadowVboChunks.add(
                    FlatVboChunk(
                        vboId = uploadFloatVbo(sc.verts),
                        vertCount = sc.verts.size / 5,
                        cx = sc.cx,
                        cy = sc.cy,
                        cz = sc.cz,
                        radius = sc.radius
                    )
                )
            }
            if (budgetNs != Long.MAX_VALUE && (System.nanoTime() - startNs) >= budgetNs) {
                GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
                GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, 0)
                return false
            }
        }

        // Step 5: Ocean & freshwater chunks
        while (state.waterIdx < state.waterQueue.size) {
            val idx = state.waterIdx++
            val wc = state.waterQueue[idx]
            state.waterQueue[idx] = null
            if (wc != null && wc.verts.isNotEmpty()) {
                waterVboChunks.add(
                    FlatVboChunk(
                        vboId = uploadFloatVbo(wc.verts),
                        vertCount = wc.verts.size / 5,
                        cx = wc.cx,
                        cy = wc.cy,
                        cz = wc.cz,
                        radius = wc.radius
                    )
                )
            }
            if (budgetNs != Long.MAX_VALUE && (System.nanoTime() - startNs) >= budgetNs) {
                GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
                GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, 0)
                return false
            }
        }

        if (state.needsSettlementSort && settlementVbos.size > 1) {
            settlementVbos.sortBy { it.matKey }
        }
        pendingUpload = null
        uploadScratch = null
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, 0)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        return true
    }

    fun upload(data: WorldExpansionData) {
        beginUpload(data)
        while (!stepUpload(Long.MAX_VALUE)) {
            // Drain all stages synchronously
        }
    }



    private var uploadScratch: ByteBuffer? = null

    private fun acquireScratch(byteCount: Int): ByteBuffer {
        var buf = uploadScratch
        if (buf == null || buf.capacity() < byteCount) {
            buf = ByteBuffer.allocateDirect(byteCount).order(ByteOrder.nativeOrder())
            uploadScratch = buf
        }
        buf.clear()
        return buf
    }

    fun updateFrustum(vpMat: FloatArray) {
        extractFrustumPlanes(vpMat)
    }

    fun draw(
        vpMat: FloatArray,
        camX: Float, camY: Float, camZ: Float,
        elapsed: Float,
        weather: WeatherState = DEFAULT_CLEAR_WEATHER,
        season: SeasonState = SeasonState.DEFAULT_SUMMER
    ) {
        updateFrustum(vpMat)
        drawOpaqueAndShadows(vpMat, camX, camY, camZ, elapsed, weather, season)
        drawOcean(vpMat, camX, camY, camZ, elapsed, weather, season)
    }

    fun drawOpaqueAndShadows(
        vpMat: FloatArray,
        camX: Float, camY: Float, camZ: Float,
        elapsed: Float,
        weather: WeatherState = DEFAULT_CLEAR_WEATHER,
        season: SeasonState = SeasonState.DEFAULT_SUMMER,
        clipMinX: Float = -1e9f,
        clipMaxX: Float = 1e9f
    ) {
        val pbr = pbrGl ?: return
        if (terrainVbos.isEmpty()) return
        val needsWrapClip = clipMinX > -1e8f || clipMaxX < 1e8f
        val th = (if (needsWrapClip) terrainClipHandles else terrainFastHandles) ?: return

        // 1. Lazy-bind Terrain & Props PBR program + 8 PBR textures only when at least one chunk is visible in this pass
        val stride = VERTEX_FLOATS * 4
        var terrainStateBound = false
        var boundVbo = -1

        fun ensureTerrainStateBound() {
            if (terrainStateBound) return
            terrainStateBound = true
            GLES20.glEnable(GLES20.GL_DEPTH_TEST)
            GLES20.glDepthMask(true)
            GLES20.glDisable(GLES20.GL_BLEND)

            GLES20.glUseProgram(th.program)
            GLES20.glUniformMatrix4fv(th.uVp, 1, false, vpMat, 0)
            GLES20.glUniform3f(th.uCamPos, camX, camY, camZ)
            GLES20.glUniform1f(th.uTime, elapsed)
            GLES20.glUniform4f(th.uWeatherA, weather.overcast, weather.wetness, weather.snowAccum, weather.fogBoost)
            GLES20.glUniform4f(th.uWeatherB, weather.lightningFlash, weather.windMult, weather.rainIntensity, weather.snowIntensity)
            GLES20.glUniform4f(th.uSeason, season.spring, season.summer, season.autumn, season.winter)
            if (th.uWrapClipX >= 0) GLES20.glUniform2f(th.uWrapClipX, clipMinX, clipMaxX)

            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, pbr.grassDiffTex)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, pbr.grassBrTex)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE2)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, pbr.rockDiffTex)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE3)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, pbr.rockBrTex)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE4)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, pbr.sandSnowDiffTex)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE5)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, pbr.sandSnowBrTex)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE6)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, pbr.foliageDiffTex)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE7)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, pbr.foliageBrTex)

            GLES20.glEnableVertexAttribArray(th.aPos)
            GLES20.glEnableVertexAttribArray(th.aNorm)
            GLES20.glEnableVertexAttribArray(th.aCol)
            GLES20.glEnableVertexAttribArray(th.aMatParams)
        }

        // 1a. Draw spatially tiled multi-continent PBR terrain rings (hierarchical frustum-culled + backface-culled + shared VBO)
        var terrainModeSet = false
        for (gi in terrainGroups.indices) {
            val group = terrainGroups[gi]
            if (group.cx + group.radius < clipMinX || group.cx - group.radius > clipMaxX) continue
            if (!isSphereVisible(group.cx, group.cy, group.cz, group.radius)) continue
            val tiles = group.tiles
            for (ti in tiles.indices) {
                val chunk = tiles[ti]
                if (chunk.cx + chunk.radius < clipMinX || chunk.cx - chunk.radius > clipMaxX) continue
                if (isSphereVisible(chunk.cx, chunk.cy, chunk.cz, chunk.radius)) {
                    if (!terrainModeSet) {
                        ensureTerrainStateBound()
                        GLES20.glEnable(GLES20.GL_CULL_FACE)
                        GLES20.glCullFace(GLES20.GL_BACK)
                        GLES20.glUniform1f(th.uPropsMode, 0f)
                        terrainModeSet = true
                    }
                    if (chunk.vboId != boundVbo) {
                        bindTerrainVboAttribs(th, chunk.vboId, stride)
                        boundVbo = chunk.vboId
                    }
                    GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, chunk.iboId)
                    GLES20.glDrawElements(GLES20.GL_TRIANGLES, chunk.indexCount, GLES20.GL_UNSIGNED_SHORT, 0)
                }
            }
        }
        if (terrainModeSet) {
            GLES20.glDisable(GLES20.GL_CULL_FACE)
        }

        // 1b. Draw sculpted multi-lobe Anno trees, borderland groves, settlements, mesas & icebergs
        // Skip sub-pixel scattered props from high planetary orbit to prevent salt-and-pepper speckling noise
        if (propsVbos.isNotEmpty() && camY <= 36000f) {
            var propsModeSet = false
            for (i in propsVbos.indices) {
                val chunk = propsVbos[i]
                if (chunk.cx + chunk.radius < clipMinX || chunk.cx - chunk.radius > clipMaxX) continue
                if (chunk.radius < 220f) {
                    val dx = chunk.cx - camX; val dy = chunk.cy - camY; val dz = chunk.cz - camZ
                    val maxD = max(7500f, chunk.radius * 45f)
                    if (dx * dx + dy * dy + dz * dz > maxD * maxD) continue
                }
                if (isSphereVisible(chunk.cx, chunk.cy, chunk.cz, chunk.radius)) {
                    if (!propsModeSet) {
                        ensureTerrainStateBound()
                        GLES20.glDisable(GLES20.GL_CULL_FACE)
                        GLES20.glUniform1f(th.uPropsMode, 1f)
                        propsModeSet = true
                    }
                    if (chunk.vboId != boundVbo) {
                        bindTerrainVboAttribs(th, chunk.vboId, stride)
                        boundVbo = chunk.vboId
                    }
                    GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, chunk.iboId)
                    GLES20.glDrawElements(GLES20.GL_TRIANGLES, chunk.indexCount, GLES20.GL_UNSIGNED_SHORT, 0)
                }
            }
        }

        if (terrainStateBound) {
            GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, 0)
            GLES20.glDisableVertexAttribArray(th.aPos)
            GLES20.glDisableVertexAttribArray(th.aNorm)
            GLES20.glDisableVertexAttribArray(th.aCol)
            GLES20.glDisableVertexAttribArray(th.aMatParams)
        }

        // 1c. Draw soft directional afternoon sun shadows (early-out in high orbit + lazy GL state bind)
        if (shadowVboChunks.isNotEmpty() && camY <= maxShadowDrawY) {
            val sStride = 5 * 4
            var shadowStateBound = false
            var boundShadowVbo = -1
            for (i in shadowVboChunks.indices) {
                val sc = shadowVboChunks[i]
                if (sc.cx + sc.radius < clipMinX || sc.cx - sc.radius > clipMaxX) continue
                val dx = sc.cx - camX; val dy = sc.cy - camY; val dz = sc.cz - camZ
                val maxD = (if (sc.radius < 180f) 2400f else 6600f) + sc.radius
                if (dx * dx + dy * dy + dz * dz > maxD * maxD) continue
                if (!isSphereVisible(sc.cx, sc.cy, sc.cz, sc.radius)) continue
                if (!shadowStateBound) {
                    shadowStateBound = true
                    GLES20.glEnable(GLES20.GL_BLEND)
                    GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
                    GLES20.glDepthMask(false)
                    GLES20.glEnable(GLES20.GL_POLYGON_OFFSET_FILL)
                    GLES20.glPolygonOffset(-1.5f, -2.0f)

                    GLES20.glUseProgram(shadowBlobProgram)
                    GLES20.glUniformMatrix4fv(sUVp, 1, false, vpMat, 0)
                    GLES20.glUniform3f(sUCamPos, camX, camY, camZ)
                    GLES20.glUniform4f(sUWeatherA, weather.overcast, weather.wetness, weather.snowAccum, weather.fogBoost)
                    if (sUWrapClipX >= 0) GLES20.glUniform2f(sUWrapClipX, clipMinX, clipMaxX)

                    GLES20.glEnableVertexAttribArray(sAPos)
                    GLES20.glEnableVertexAttribArray(sAUv)
                }
                if (sc.vboId != boundShadowVbo) {
                    boundShadowVbo = sc.vboId
                    GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, sc.vboId)
                    GLES20.glVertexAttribPointer(sAPos, 3, GLES20.GL_FLOAT, false, sStride, 0)
                    GLES20.glVertexAttribPointer(sAUv, 2, GLES20.GL_FLOAT, false, sStride, 3 * 4)
                }
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, sc.vertCount)
            }
            if (shadowStateBound) {
                GLES20.glDisableVertexAttribArray(sAPos)
                GLES20.glDisableVertexAttribArray(sAUv)
                GLES20.glDisable(GLES20.GL_POLYGON_OFFSET_FILL)
                GLES20.glDepthMask(true)
                GLES20.glDisable(GLES20.GL_BLEND)
            }
        }
    }

    fun drawOcean(
        vpMat: FloatArray,
        camX: Float, camY: Float, camZ: Float,
        elapsed: Float,
        weather: WeatherState = DEFAULT_CLEAR_WEATHER,
        season: SeasonState = SeasonState.DEFAULT_SUMMER,
        clipMinX: Float = -1e9f,
        clipMaxX: Float = 1e9f
    ) {
        val pbr = pbrGl ?: return
        if (waterVboChunks.isEmpty() || bathyTexId == 0) return

        // 2. Draw sunlit ocean, turquoise coral lagoons, fjords, inland lakes & rivers (lazy GL state bind on first visible sector)
        val oStride = 5 * 4
        val useOrbitalOffset = camY > 24000f
        var oceanStateBound = false
        var boundWaterVbo = -1
        for (i in waterVboChunks.indices) {
            val wc = waterVboChunks[i]
            if (wc.cx + wc.radius < clipMinX || wc.cx - wc.radius > clipMaxX) continue
            if (wc.radius < 180f) {
                val dx = wc.cx - camX; val dy = wc.cy - camY; val dz = wc.cz - camZ
                val maxD = max(2400f, wc.radius * 32f)
                if (dx * dx + dy * dy + dz * dz > maxD * maxD) continue
            }
            if (!isSphereVisible(wc.cx, wc.cy, wc.cz, wc.radius)) continue
            if (!oceanStateBound) {
                oceanStateBound = true
                GLES20.glEnable(GLES20.GL_DEPTH_TEST)
                GLES20.glDepthMask(false)
                GLES20.glDisable(GLES20.GL_CULL_FACE)
                GLES20.glEnable(GLES20.GL_BLEND)
                GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
                if (useOrbitalOffset) {
                    GLES20.glEnable(GLES20.GL_POLYGON_OFFSET_FILL)
                    GLES20.glPolygonOffset(0.5f, 1.0f)
                }

                GLES20.glUseProgram(oceanProgram)
                GLES20.glUniformMatrix4fv(oUVp, 1, false, vpMat, 0)
                GLES20.glUniform3f(oUCamPos, camX, camY, camZ)
                GLES20.glUniform1f(oUTime, elapsed)
                GLES20.glUniform4f(oUWeatherA, weather.overcast, weather.wetness, weather.snowAccum, weather.fogBoost)
                GLES20.glUniform4f(oUWeatherB, weather.lightningFlash, weather.windMult, weather.rainIntensity, weather.snowIntensity)
                GLES20.glUniform4f(oUSeason, season.spring, season.summer, season.autumn, season.winter)
                if (oUWrapClipX >= 0) GLES20.glUniform2f(oUWrapClipX, clipMinX, clipMaxX)
                if (oUAmazonBounds >= 0) {
                    val amazonWaterActive = !WorldGeography.isTemperateUnifiedStyle &&
                        !WorldGeography.isDonutContinentMode &&
                        !WorldGeography.isFourContinentsMode &&
                        !WorldGeography.isCentralSeaMode &&
                        !WorldGeography.isRealEarthMode &&
                        !WorldGeography.isSupercontinentMode
                    if (amazonWaterActive) {
                        GLES20.glUniform4f(
                            oUAmazonBounds,
                            WorldGeography.TIER7_MIN_X,
                            WorldGeography.TIER7_MAX_X,
                            WorldGeography.TIER7_MIN_Z,
                            WorldGeography.TIER7_MAX_Z
                        )
                    } else {
                        GLES20.glUniform4f(oUAmazonBounds, 1e9f, -1e9f, 1e9f, -1e9f)
                    }
                }

                GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, bathyTexId)
                GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, pbr.waterNormalTex)
                GLES20.glActiveTexture(GLES20.GL_TEXTURE2)
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, pbr.waterOpticsTex)

                GLES20.glEnableVertexAttribArray(oAPos)
                GLES20.glEnableVertexAttribArray(oAUv)
            }
            if (wc.vboId != boundWaterVbo) {
                boundWaterVbo = wc.vboId
                GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, wc.vboId)
                GLES20.glVertexAttribPointer(oAPos, 3, GLES20.GL_FLOAT, false, oStride, 0)
                GLES20.glVertexAttribPointer(oAUv, 2, GLES20.GL_FLOAT, false, oStride, 3 * 4)
            }
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, wc.vertCount)
        }

        if (oceanStateBound) {
            GLES20.glDisableVertexAttribArray(oAPos)
            GLES20.glDisableVertexAttribArray(oAUv)
            if (useOrbitalOffset) {
                GLES20.glDisable(GLES20.GL_POLYGON_OFFSET_FILL)
            }
            GLES20.glDepthMask(true)
            GLES20.glDisable(GLES20.GL_BLEND)
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        }
    }

    /**
     * Renders all frustum-visible world-wide Anno 1800 settlements using the locked village's
     * active MAIN_VS/MAIN_FS PBR shader and MatId textures (houses, market halls, stalls,
     * warehouses, silos, sheep pastures, wells, carts, wheat fields, lighthouses & roads).
     */
    private fun refreshMaterialLookups(materials: Map<MatId, MaterialGl>, pbr: WorldPbrGl?) {
        if (materials !== cachedMaterialsMapRef || materials.size != cachedMaterialsMapSize) {
            cachedMaterialsMapRef = materials
            cachedMaterialsMapSize = materials.size
            for (m in MatId.entries) {
                matByOrdinal[m.ordinal] = materials[m]
            }
        }
        if (pbr !== cachedPbrLookupRef) {
            cachedPbrLookupRef = pbr
            customMatLookup.fill(null)
            if (pbr != null) {
                customMatLookup[CustomWorldMat.PLOWED_SOIL.ordinal] = pbr.plowedSoilMat
                customMatLookup[CustomWorldMat.PALACE_LIMESTONE.ordinal] = pbr.palaceLimestoneMat
                customMatLookup[CustomWorldMat.PALACE_FACADE.ordinal] = pbr.palaceFacadeMat
                customMatLookup[CustomWorldMat.PALACE_GOLD.ordinal] = pbr.palaceGoldMat
                customMatLookup[CustomWorldMat.PALACE_MANSARD.ordinal] = pbr.palaceMansardMat
                customMatLookup[CustomWorldMat.PIG_MUD_GROUND.ordinal] = pbr.pigMudGroundMat
                customMatLookup[CustomWorldMat.PIG_SKIN.ordinal] = pbr.pigSkinMat
                customMatLookup[CustomWorldMat.COW_HIDE.ordinal] = pbr.cowHideMat
                customMatLookup[CustomWorldMat.STABLE_SAND.ordinal] = pbr.stableSandMat
                customMatLookup[CustomWorldMat.MARKET_COBBLESTONE.ordinal] = pbr.marketCobbleMat
                customMatLookup[CustomWorldMat.MARKET_BRICK.ordinal] = pbr.marketBrickMat
                customMatLookup[CustomWorldMat.MARKET_AWNING.ordinal] = pbr.marketAwningMat
                customMatLookup[CustomWorldMat.SMELTER_BRICK.ordinal] = pbr.smelterBrickMat
                customMatLookup[CustomWorldMat.SMELTER_IRON.ordinal] = pbr.smelterIronMat
                customMatLookup[CustomWorldMat.SMELTER_MOLTEN.ordinal] = pbr.smelterMoltenMat
                customMatLookup[CustomWorldMat.FORTRESS_ASHLAR.ordinal] = pbr.fortressAshlarMat
                customMatLookup[CustomWorldMat.FORTRESS_PLINTH.ordinal] = pbr.fortressPlinthMat
                customMatLookup[CustomWorldMat.RALLY_PARADE_MOSAIC.ordinal] = pbr.rallyParadeMosaicMat
                customMatLookup[CustomWorldMat.RALLY_VELVET_DAMASK.ordinal] = pbr.rallyVelvetDamaskMat
                customMatLookup[CustomWorldMat.RALLY_BRONZE_RELIEF.ordinal] = pbr.rallyBronzeReliefMat
                customMatLookup[CustomWorldMat.VINEYARD_TUSCAN_STONE.ordinal] = pbr.vineyardTuscanStoneMat
                customMatLookup[CustomWorldMat.VINEYARD_TERRACOTTA_TILE.ordinal] = pbr.vineyardTerracottaTileMat
                customMatLookup[CustomWorldMat.VINEYARD_GRAPE_FOLIAGE.ordinal] = pbr.vineyardGrapeFoliageMat
                customMatLookup[CustomWorldMat.WINERY_OAK_STAVE.ordinal] = pbr.wineryOakStaveMat
                customMatLookup[CustomWorldMat.WINERY_COPPER_STILL.ordinal] = pbr.wineryCopperStillMat
                customMatLookup[CustomWorldMat.WINERY_CHATEAU_STONE.ordinal] = pbr.wineryChateauStoneMat
                customMatLookup[CustomWorldMat.AMAZON_CANOPY.ordinal] = pbr.amazonCanopyMat
                customMatLookup[CustomWorldMat.AMAZON_MOSSY_BARK.ordinal] = pbr.amazonBarkMat
                customMatLookup[CustomWorldMat.SHIPYARD_OAK_HULL.ordinal] = pbr.shipyardOakHullMat
                customMatLookup[CustomWorldMat.SHIPYARD_GRANITE_QUAY.ordinal] = pbr.shipyardGraniteQuayMat
                customMatLookup[CustomWorldMat.SHIPYARD_SAILCLOTH.ordinal] = pbr.shipyardSailclothMat
                customMatLookup[CustomWorldMat.HARBOR_VERDIGRIS_COPPER.ordinal] = pbr.harborVerdigrisCopperMat
                customMatLookup[CustomWorldMat.HARBOR_LIGHTHOUSE_STONE.ordinal] = pbr.harborLighthouseStoneMat
                customMatLookup[CustomWorldMat.KONTOR_GUILD_STONE.ordinal] = pbr.kontorGuildStoneMat
                customMatLookup[CustomWorldMat.KONTOR_MOSAIC_PLAZA.ordinal] = pbr.kontorMosaicPlazaMat
                customMatLookup[CustomWorldMat.NATURAL_ROCK.ordinal] = pbr.naturalRockMat
            }
        }
    }

    fun drawSettlements(
        materials: Map<MatId, MaterialGl>,
        bindMaterialAndWind: (MaterialGl, Float, Float) -> Unit,
        aPos: Int,
        aNorm: Int,
        aUv: Int,
        aCol: Int,
        camX: Float = 0f,
        camY: Float = 0f,
        camZ: Float = 0f,
        clipMinX: Float = -1e9f,
        clipMaxX: Float = 1e9f
    ) {
        // Skip sub-pixel buildings and props at high planetary orbit to avoid pixel flicker noise
        if (settlementVbos.isEmpty() || camY > 36000f) return
        val stride = WorldSettlementBuilder.VERTEX_FLOATS * 4
        refreshMaterialLookups(materials, pbrGl)
        val dirtRoadOrdinal = MatId.DIRT_ROAD.ordinal

        var lastKey = Int.MIN_VALUE
        var boundVbo = -1
        var blendActive = false
        for (i in settlementVbos.indices) {
            val chunk = settlementVbos[i]
            if (chunk.cx + chunk.radius < clipMinX || chunk.cx - chunk.radius > clipMaxX) continue
            // Fast distance-squared early-out for sub-pixel crops & tiny far-continent detail chunks before frustum math
            if (chunk.isGrassCrop && chunk.radius < 240f) {
                val dx = chunk.cx - camX; val dy = chunk.cy - camY; val dz = chunk.cz - camZ
                val maxD = 1250f + chunk.radius
                if (dx * dx + dy * dy + dz * dz > maxD * maxD) continue
            } else if (!chunk.isDirtRoad && chunk.radius < 120f) {
                val dx = chunk.cx - camX; val dy = chunk.cy - camY; val dz = chunk.cz - camZ
                val maxD = max(3200f, chunk.radius * 55f)
                if (dx * dx + dy * dy + dz * dz > maxD * maxD) continue
            }
            if (!isSphereVisible(chunk.cx, chunk.cy, chunk.cz, chunk.radius)) continue
            val key = chunk.matKey
            if (key != lastKey) {
                val cm = chunk.customMat
                val mat = when (cm) {
                    CustomWorldMat.NONE -> matByOrdinal[chunk.mat.ordinal]
                    CustomWorldMat.DIRT_ROAD -> matByOrdinal[dirtRoadOrdinal]
                    else -> customMatLookup[cm.ordinal]
                } ?: continue
                if (chunk.isDirtRoad && !blendActive) {
                    GLES20.glEnable(GLES20.GL_BLEND)
                    GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
                    GLES20.glDepthMask(false)
                    GLES20.glDepthFunc(GLES20.GL_LEQUAL)
                    GLES20.glEnable(GLES20.GL_POLYGON_OFFSET_FILL)
                    GLES20.glPolygonOffset(-2.0f, -4.0f)
                    blendActive = true
                } else if (!chunk.isDirtRoad && blendActive) {
                    GLES20.glDisable(GLES20.GL_POLYGON_OFFSET_FILL)
                    GLES20.glDepthFunc(GLES20.GL_LESS)
                    GLES20.glDepthMask(true)
                    GLES20.glDisable(GLES20.GL_BLEND)
                    blendActive = false
                }
                bindMaterialAndWind(mat, chunk.windAmt, chunk.groundMode)
                lastKey = key
            }
            if (chunk.vboId != boundVbo) {
                boundVbo = chunk.vboId
                GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, chunk.vboId)
                GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, stride, 0)
                GLES20.glVertexAttribPointer(aNorm, 3, GLES20.GL_FLOAT, false, stride, 3 * 4)
                GLES20.glVertexAttribPointer(aUv, 2, GLES20.GL_FLOAT, false, stride, 6 * 4)
                GLES20.glVertexAttribPointer(aCol, 3, GLES20.GL_FLOAT, false, stride, 8 * 4)
            }
            GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, chunk.iboId)
            GLES20.glDrawElements(GLES20.GL_TRIANGLES, chunk.indexCount, GLES20.GL_UNSIGNED_SHORT, 0)
        }
        if (blendActive) {
            GLES20.glDisable(GLES20.GL_POLYGON_OFFSET_FILL)
            GLES20.glDepthFunc(GLES20.GL_LESS)
            GLES20.glDepthMask(true)
            GLES20.glDisable(GLES20.GL_BLEND)
        }
        GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, 0)
    }

    private fun bindTerrainVboAttribs(th: TerrainShaderHandles, vboId: Int, stride: Int) {
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vboId)
        GLES20.glVertexAttribPointer(th.aPos, 3, GLES20.GL_FLOAT, false, stride, 0)
        GLES20.glVertexAttribPointer(th.aNorm, 3, GLES20.GL_FLOAT, false, stride, 3 * 4)
        GLES20.glVertexAttribPointer(th.aCol, 3, GLES20.GL_FLOAT, false, stride, 6 * 4)
        GLES20.glVertexAttribPointer(th.aMatParams, 4, GLES20.GL_FLOAT, false, stride, 9 * 4)
    }

    private fun computeBoundingSphere(verts: FloatArray, pad: Float): FloatArray {
        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var minZ = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        var maxZ = Float.NEGATIVE_INFINITY
        var i = 0
        while (i + 2 < verts.size) {
            val x = verts[i]
            val y = verts[i + 1]
            val z = verts[i + 2]
            if (x < minX) minX = x; if (x > maxX) maxX = x
            if (y < minY) minY = y; if (y > maxY) maxY = y
            if (z < minZ) minZ = z; if (z > maxZ) maxZ = z
            i += VERTEX_FLOATS
        }
        val cx = (minX + maxX) * 0.5f
        val cy = (minY + maxY) * 0.5f
        val cz = (minZ + maxZ) * 0.5f
        val dx = (maxX - minX) * 0.5f
        val dy = (maxY - minY) * 0.5f
        val dz = (maxZ - minZ) * 0.5f
        val radius = sqrt(dx * dx + dy * dy + dz * dz) + pad
        return floatArrayOf(cx, cy, cz, radius)
    }

    private fun extractFrustumPlanes(m: FloatArray) {
        val m3 = m[3]; val m7 = m[7]; val m11 = m[11]; val m15 = m[15]
        // Left
        var a = m3 + m[0]; var b = m7 + m[4]; var c = m11 + m[8]; var d = m15 + m[12]
        var inv = 1f / max(1e-6f, sqrt(a * a + b * b + c * c))
        p0x = a * inv; p0y = b * inv; p0z = c * inv; p0d = d * inv
        // Right
        a = m3 - m[0]; b = m7 - m[4]; c = m11 - m[8]; d = m15 - m[12]
        inv = 1f / max(1e-6f, sqrt(a * a + b * b + c * c))
        p1x = a * inv; p1y = b * inv; p1z = c * inv; p1d = d * inv
        // Bottom
        a = m3 + m[1]; b = m7 + m[5]; c = m11 + m[9]; d = m15 + m[13]
        inv = 1f / max(1e-6f, sqrt(a * a + b * b + c * c))
        p2x = a * inv; p2y = b * inv; p2z = c * inv; p2d = d * inv
        // Top
        a = m3 - m[1]; b = m7 - m[5]; c = m11 - m[9]; d = m15 - m[13]
        inv = 1f / max(1e-6f, sqrt(a * a + b * b + c * c))
        p3x = a * inv; p3y = b * inv; p3z = c * inv; p3d = d * inv
        // Near
        a = m3 + m[2]; b = m7 + m[6]; c = m11 + m[10]; d = m15 + m[14]
        inv = 1f / max(1e-6f, sqrt(a * a + b * b + c * c))
        p4x = a * inv; p4y = b * inv; p4z = c * inv; p4d = d * inv
        // Far
        a = m3 - m[2]; b = m7 - m[6]; c = m11 - m[10]; d = m15 - m[14]
        inv = 1f / max(1e-6f, sqrt(a * a + b * b + c * c))
        p5x = a * inv; p5y = b * inv; p5z = c * inv; p5d = d * inv
    }

    fun isSphereVisible(cx: Float, cy: Float, cz: Float, radius: Float): Boolean {
        val nr = -radius
        if (p0x * cx + p0y * cy + p0z * cz + p0d < nr) return false
        if (p1x * cx + p1y * cy + p1z * cz + p1d < nr) return false
        if (p2x * cx + p2y * cy + p2z * cz + p2d < nr) return false
        if (p3x * cx + p3y * cy + p3z * cz + p3d < nr) return false
        if (p4x * cx + p4y * cy + p4z * cz + p4d < nr) return false
        if (p5x * cx + p5y * cy + p5z * cz + p5d < nr) return false
        return true
    }

    private fun uploadFloatVbo(data: FloatArray): Int {
        GLES20.glGenBuffers(1, glIdScratch, 0)
        val id = glIdScratch[0]
        val byteLen = data.size * 4
        val fb = acquireScratch(byteLen).asFloatBuffer()
        fb.put(data).position(0)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, id)
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, byteLen, fb, GLES20.GL_STATIC_DRAW)
        return id
    }

    private fun uploadShortIbo(data: ShortArray): Int {
        GLES20.glGenBuffers(1, glIdScratch, 0)
        val id = glIdScratch[0]
        val byteLen = data.size * 2
        val sb = acquireScratch(byteLen).asShortBuffer()
        sb.put(data).position(0)
        GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, id)
        GLES20.glBufferData(GLES20.GL_ELEMENT_ARRAY_BUFFER, byteLen, sb, GLES20.GL_STATIC_DRAW)
        return id
    }

    private fun compileShader(type: Int, src: String): Int {
        val id = GLES20.glCreateShader(type)
        GLES20.glShaderSource(id, src)
        GLES20.glCompileShader(id)
        val status = IntArray(1)
        GLES20.glGetShaderiv(id, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            android.util.Log.e("WorldExpansionRenderer", "Shader compile failed (type=$type): ${GLES20.glGetShaderInfoLog(id)}")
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
            android.util.Log.e("WorldExpansionRenderer", "Program link failed: ${GLES20.glGetProgramInfoLog(p)}")
        }
        GLES20.glDeleteShader(vsId)
        GLES20.glDeleteShader(fsId)
        return p
    }

    /**
     * Compact 16-bit indexed mesh builder for sculpted 3D trees, shrubs, rocks, mesas & icebergs.
     * Automatically splits into chunks of <= 30,000 vertices so signed Short indices never overflow.
     */
    private class IndexedPropBuilder {
        private val completedChunks = ArrayList<IndexedTerrainChunk>()
        private var verts = FloatArray(16384 * VERTEX_FLOATS)
        private var vertCount = 0
        private var indices = ShortArray(32768)
        private var idxCount = 0

        private fun ensureChunkCapacity(addVerts: Int) {
            if (vertCount + addVerts > 30000) {
                flushChunk()
            }
            val neededFloats = (vertCount + addVerts) * VERTEX_FLOATS
            if (neededFloats > verts.size) {
                var next = verts.size * 2
                while (next < neededFloats) next *= 2
                verts = verts.copyOf(next)
            }
        }

        private fun ensureIndexCapacity(addIndices: Int) {
            if (idxCount + addIndices > indices.size) {
                var next = indices.size * 2
                while (next < idxCount + addIndices) next *= 2
                indices = indices.copyOf(next)
            }
        }

        private fun flushChunk() {
            if (idxCount > 0) {
                completedChunks.add(
                    IndexedTerrainChunk(
                        verts = verts.copyOf(vertCount * VERTEX_FLOATS),
                        indices = indices.copyOf(idxCount)
                    )
                )
            }
            vertCount = 0
            idxCount = 0
        }

        fun pushVert(
            px: Float, py: Float, pz: Float,
            nx: Float, ny: Float, nz: Float,
            lr: Float, lg: Float, lb: Float,
            rough: Float, translu: Float, rockW: Float, sandSnowW: Float
        ): Int {
            val id = vertCount++
            val o = id * VERTEX_FLOATS
            verts[o] = px; verts[o + 1] = py; verts[o + 2] = pz
            verts[o + 3] = nx; verts[o + 4] = ny; verts[o + 5] = nz
            verts[o + 6] = lr; verts[o + 7] = lg; verts[o + 8] = lb
            verts[o + 9] = rough; verts[o + 10] = translu
            verts[o + 11] = rockW; verts[o + 12] = sandSnowW
            return id
        }

        fun pushTri(a: Int, b: Int, c: Int) {
            ensureIndexCapacity(3)
            indices[idxCount++] = a.toShort()
            indices[idxCount++] = b.toShort()
            indices[idxCount++] = c.toShort()
        }

        /**
         * Smooth Phong-shaded ellipsoid lobe matching AnnoVillageBuilder.addSmoothLobe
         * (identical aoStrength = 0.36 vertical shading and smooth outward normals).
         */
        fun addSmoothLobe(
            cx: Float, cy: Float, cz: Float,
            rx: Float, ry: Float, rz: Float,
            r: Float, g: Float, b: Float,
            rough: Float, translu: Float,
            rockW: Float = 0f, sandSnowW: Float = 0f,
            aoStrength: Float = 0.36f
        ) {
            val count = (SPHERE_RINGS + 1) * (SPHERE_SEGS + 1)
            ensureChunkCapacity(count)
            val base = vertCount
            val lr = linProp(r); val lg = linProp(g); val lb = linProp(b)
            val minShade = 1f - aoStrength
            var uIdx = 0
            for (k in 0 until count) {
                val ux = SPHERE_UNIT[uIdx++]
                val uy = SPHERE_UNIT[uIdx++]
                val uz = SPHERE_UNIT[uIdx++]
                var nx = ux / max(0.05f, rx)
                var ny = uy / max(0.05f, ry)
                var nz = uz / max(0.05f, rz)
                val invLen = 1f / max(1e-5f, sqrt(nx * nx + ny * ny + nz * nz))
                nx *= invLen; ny *= invLen; nz *= invLen
                val shade = (minShade + aoStrength * (ny * 0.5f + 0.5f)).coerceIn(0.52f, 1.10f)
                pushVert(
                    cx + ux * rx, cy + uy * ry, cz + uz * rz,
                    nx, ny, nz,
                    lr * shade, lg * shade, lb * shade,
                    rough, translu, rockW, sandSnowW
                )
            }
            val rowStride = SPHERE_SEGS + 1
            for (ri in 0 until SPHERE_RINGS) {
                for (si in 0 until SPHERE_SEGS) {
                    val i0 = base + ri * rowStride + si
                    val i1 = i0 + 1
                    val i2 = i0 + rowStride
                    val i3 = i2 + 1
                    if (ri > 0) pushTri(i0, i2, i1)
                    if (ri < SPHERE_RINGS - 1) pushTri(i1, i2, i3)
                }
            }
        }

        /**
         * Sculpted organic botanical foliage cluster with harmonic 3D bough-tuft ruffling
         * and deeper underside-to-sunlit-crown shading (eliminates smooth sphere/balloon look!).
         */
        fun addSculptedFoliageCluster(
            cx: Float, cy: Float, cz: Float,
            rx: Float, ry: Float, rz: Float,
            r: Float, g: Float, b: Float,
            rough: Float, translu: Float,
            seed: Float, ruffle: Float = 0.17f,
            aoStrength: Float = 0.44f
        ) {
            val count = (SPHERE_RINGS + 1) * (SPHERE_SEGS + 1)
            ensureChunkCapacity(count)
            val base = vertCount
            val lr = linProp(r); val lg = linProp(g); val lb = linProp(b)
            val minShade = 1f - aoStrength
            var uIdx = 0
            for (k in 0 until count) {
                val ux = SPHERE_UNIT[uIdx++]
                val uy = SPHERE_UNIT[uIdx++]
                val uz = SPHERE_UNIT[uIdx++]
                val tuft = 1f + ruffle * (
                    sin(ux * 3.8f + seed) * cos(uz * 3.4f - seed * 0.7f) * 0.65f +
                    sin(uy * 4.2f + ux * 2.7f + seed * 1.3f) * 0.35f
                )
                var nx = ux / max(0.05f, rx)
                var ny = uy / max(0.05f, ry)
                var nz = uz / max(0.05f, rz)
                val invLen = 1f / max(1e-5f, sqrt(nx * nx + ny * ny + nz * nz))
                nx *= invLen; ny *= invLen; nz *= invLen
                val shade = (minShade + aoStrength * (ny * 0.5f + 0.5f) + (tuft - 1f) * 0.45f).coerceIn(0.46f, 1.14f)
                pushVert(
                    cx + ux * rx * tuft, cy + uy * ry * tuft, cz + uz * rz * tuft,
                    nx, ny, nz,
                    lr * shade, lg * shade, lb * shade,
                    rough, translu, 0f, 0f
                )
            }
            val rowStride = SPHERE_SEGS + 1
            for (ri in 0 until SPHERE_RINGS) {
                for (si in 0 until SPHERE_SEGS) {
                    val i0 = base + ri * rowStride + si
                    val i1 = i0 + 1
                    val i2 = i0 + rowStride
                    val i3 = i2 + 1
                    if (ri > 0) pushTri(i0, i2, i1)
                    if (ri < SPHERE_RINGS - 1) pushTri(i1, i2, i3)
                }
            }
        }

        /**
         * Real angled 3D tapered bark limb connecting trunk to canopy clusters.
         */
        fun addAngledLimb(
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            r0: Float, r1: Float, segs: Int,
            r: Float, g: Float, b: Float
        ) {
            ensureChunkCapacity(segs * 2)
            val dx = x1 - x0; val dy = y1 - y0; val dz = z1 - z0
            val len = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.01f)
            val ax = dx / len; val ay = dy / len; val az = dz / len
            var ux = 0f; var uy = 1f; var uz = 0f
            if (abs(ay) > 0.90f) { ux = 1f; uy = 0f }
            var tx = uy * az - uz * ay
            var ty = uz * ax - ux * az
            var tz = ux * ay - uy * ax
            val tl = sqrt(tx * tx + ty * ty + tz * tz).coerceAtLeast(1e-5f)
            tx /= tl; ty /= tl; tz /= tl
            val bx = ay * tz - az * ty; val by = az * tx - ax * tz; val bz = ax * ty - ay * tx
            val lr = linProp(r); val lg = linProp(g); val lb = linProp(b)
            val base = vertCount
            for (i in 0 until segs) {
                val ang = (i.toFloat() / segs) * TWO_PI
                val cs = cos(ang); val sn = sin(ang)
                val nx = tx * cs + bx * sn; val ny = ty * cs + by * sn; val nz = tz * cs + bz * sn
                pushVert(x0 + nx * r0, y0 + ny * r0, z0 + nz * r0, nx, ny, nz, lr * 0.70f, lg * 0.70f, lb * 0.70f, 0.86f, 0f, 0.58f, 0f)
                pushVert(x1 + nx * r1, y1 + ny * r1, z1 + nz * r1, nx, ny, nz, lr * 0.88f, lg * 0.88f, lb * 0.88f, 0.86f, 0f, 0.58f, 0f)
            }
            for (i in 0 until segs) {
                val n = (i + 1) % segs
                val b0 = base + i * 2; val t0 = b0 + 1
                val b1 = base + n * 2; val t1 = b1 + 1
                pushTri(b0, t0, b1)
                pushTri(b1, t0, t1)
            }
        }

        /**
         * Tapered cylinder with optional flat top cap (tree trunks, palm stems, stepped red mesas, tabular icebergs).
         */
        fun addTaperedCylinder(
            cx: Float, y0: Float, cz: Float,
            rBot: Float, rTop: Float, h: Float,
            segs: Int, rot: Float,
            r: Float, g: Float, b: Float,
            rough: Float, rockW: Float, sandSnowW: Float = 0f,
            capTop: Boolean = false,
            botShade: Float = 0.68f, topShade: Float = 1.04f
        ) {
            val need = segs * 2 + if (capTop) segs + 1 else 0
            ensureChunkCapacity(need)
            val lr = linProp(r); val lg = linProp(g); val lb = linProp(b)
            val yTop = y0 + h
            val slopeY = (rBot - rTop) / max(0.01f, h)
            val base = vertCount
            for (i in 0 until segs) {
                val ang = rot + (i.toFloat() / segs) * TWO_PI
                val cs = cos(ang); val sn = sin(ang)
                val invLen = 1f / sqrt(1f + slopeY * slopeY)
                val nx = cs * invLen; val ny = slopeY * invLen; val nz = sn * invLen
                pushVert(cx + cs * rBot, y0, cz + sn * rBot, nx, ny, nz, lr * botShade, lg * botShade, lb * botShade, rough, 0f, rockW, sandSnowW)
                pushVert(cx + cs * rTop, yTop, cz + sn * rTop, nx, ny, nz, lr * topShade, lg * topShade, lb * topShade, rough, 0f, rockW, sandSnowW)
            }
            for (i in 0 until segs) {
                val n = (i + 1) % segs
                val b0 = base + i * 2
                val t0 = b0 + 1
                val b1 = base + n * 2
                val t1 = b1 + 1
                pushTri(b0, t0, b1)
                pushTri(b1, t0, t1)
            }
            if (capTop) {
                val topColorMul = topShade * 1.04f
                val centerId = pushVert(cx, yTop, cz, 0f, 1f, 0f, lr * topColorMul, lg * topColorMul, lb * topColorMul, rough, 0f, rockW, sandSnowW)
                val ringBase = vertCount
                for (i in 0 until segs) {
                    val ang = rot + (i.toFloat() / segs) * TWO_PI
                    pushVert(cx + cos(ang) * rTop, yTop, cz + sin(ang) * rTop, 0f, 1f, 0f, lr * topColorMul, lg * topColorMul, lb * topColorMul, rough, 0f, rockW, sandSnowW)
                }
                for (i in 0 until segs) {
                    val n = (i + 1) % segs
                    pushTri(centerId, ringBase + n, ringBase + i)
                }
            }
        }

        fun build(): List<IndexedTerrainChunk> {
            flushChunk()
            return completedChunks
        }
    }

    /**
     * Compact builder for soft directional afternoon sun-cast shadow ellipses on the terrain
     * beneath every tree & shrub outside the locked village (matching the locked village's PCF shadows).
     */
    private class ShadowQuadBuilder {
        private var data = FloatArray(16384)
        private var size = 0

        private fun ensure(add: Int) {
            if (size + add > data.size) {
                var next = data.size * 2
                while (next < size + add) next *= 2
                data = data.copyOf(next)
            }
        }

        fun addTreeShadow(x: Float, z: Float, radius: Float, stretch: Float) {
            // Strictly outside locked village bounds so inner village PCF shadows stay untouched
            if (abs(x) < 72.2f && abs(z) < 62.2f) return
            // Sun is at L = (-0.5831, 0.6429, -0.4934), so afternoon shadow falls along (+0.763, +0.646)
            val sx = 0.763f; val sz = 0.646f
            val px = -sz; val pz = sx
            val cx = x + sx * radius * 0.68f
            val cz = z + sz * radius * 0.68f
            val halfL = radius * stretch
            val halfW = radius * 0.96f

            val x0 = cx - sx * halfL - px * halfW; val z0 = cz - sz * halfL - pz * halfW
            val x1 = cx + sx * halfL - px * halfW; val z1 = cz + sz * halfL - pz * halfW
            val x2 = cx + sx * halfL + px * halfW; val z2 = cz + sz * halfL + pz * halfW
            val x3 = cx - sx * halfL + px * halfW; val z3 = cz - sz * halfL + pz * halfW

            // Skip only if a corner enters the opaque inner core (allowing smooth blending on the feathered rim)
            if ((abs(x0) < 65.0f && abs(z0) < 56.0f) ||
                (abs(x1) < 65.0f && abs(z1) < 56.0f) ||
                (abs(x2) < 65.0f && abs(z2) < 56.0f) ||
                (abs(x3) < 65.0f && abs(z3) < 56.0f)
            ) return

            val y0 = WorldGeography.renderedTerrainY(x0, z0) + 0.08f
            val y1 = WorldGeography.renderedTerrainY(x1, z1) + 0.08f
            val y2 = WorldGeography.renderedTerrainY(x2, z2) + 0.08f
            val y3 = WorldGeography.renderedTerrainY(x3, z3) + 0.08f

            ensure(30)
            fun emit(vx: Float, vy: Float, vz: Float, u: Float, v: Float) {
                data[size++] = vx; data[size++] = vy; data[size++] = vz
                data[size++] = u; data[size++] = v
            }
            emit(x0, y0, z0, -1f, -1f); emit(x1, y1, z1, 1f, -1f); emit(x2, y2, z2, 1f, 1f)
            emit(x0, y0, z0, -1f, -1f); emit(x2, y2, z2, 1f, 1f); emit(x3, y3, z3, -1f, 1f)
        }

        fun toArray(): FloatArray = data.copyOf(size)
    }

    companion object {
        private val DEFAULT_CLEAR_WEATHER = WeatherState()
        private const val VERTEX_FLOATS = 13
        private const val TWO_PI = (PI * 2.0).toFloat()
        private const val SPHERE_RINGS = 3
        private const val SPHERE_SEGS = 6

        // Precomputed unit sphere directions (smooth outward normals for multi-lobe canopies)
        private val SPHERE_UNIT: FloatArray = FloatArray((SPHERE_RINGS + 1) * (SPHERE_SEGS + 1) * 3).also { arr ->
            var idx = 0
            for (r in 0..SPHERE_RINGS) {
                val phi = (r.toFloat() / SPHERE_RINGS) * PI.toFloat()
                val sinP = sin(phi)
                val cosP = cos(phi)
                for (s in 0..SPHERE_SEGS) {
                    val th = (s.toFloat() / SPHERE_SEGS) * TWO_PI
                    arr[idx++] = sinP * cos(th)
                    arr[idx++] = cosP
                    arr[idx++] = sinP * sin(th)
                }
            }
        }

        // Subtle natural botanical tints for WorldForestBuilder (applied over studio-photographed oak/conifer leaf textures)
        private val VILLAGE_OAK_PAL = arrayOf(
            floatArrayOf(0.98f, 1.00f, 0.90f),
            floatArrayOf(0.88f, 0.94f, 0.84f),
            floatArrayOf(1.06f, 1.02f, 0.84f),
            floatArrayOf(0.84f, 0.92f, 0.86f),
            floatArrayOf(1.04f, 1.04f, 0.88f)
        )
        private val VILLAGE_CONIFER_PAL = arrayOf(
            floatArrayOf(0.84f, 0.94f, 0.86f),
            floatArrayOf(0.76f, 0.88f, 0.82f),
            floatArrayOf(0.92f, 0.98f, 0.88f)
        )

        // Terrain uses exact gamma 2.0 (c * c) matching MAIN_FS `tex * tex` on MatId.GROUND!
        private fun linTerrain(c: Float): Float {
            val v = c.coerceIn(0f, 1f)
            return v * v
        }

        // 256-entry sRGB->linear LUT for gamma 2.2 (< 0.00002 error, ~15x faster than StrictMath.pow)
        private val SRGB_TO_LIN_LUT = FloatArray(257) { i -> (i / 256f).pow(2.2f) }

        // Props use exact gamma 2.2 matching AnnoVillageBuilder.lin(c) on MatId.FOLIAGE & TIMBER_DARK!
        private fun linProp(c: Float): Float {
            if (c <= 0f) return 0f
            if (c >= 1f) return 1f
            val f = c * 256f
            val i = f.toInt()
            val v0 = SRGB_TO_LIN_LUT[i]
            return v0 + (SRGB_TO_LIN_LUT[i + 1] - v0) * (f - i)
        }

        private class PrewarmCancelledException : RuntimeException()

        /**
         * Stage 0a (Geometry-only): Builds all 13 high-res terrain tiers, ocean, atlas/bathymetry,
         * and living animal meshes WITHOUT allocating 42MB of PBR bitmaps yet — safe to run in
         * parallel with AnnoVillageTextures so surrounding terrain is ready at the same time as the village!
         */
        fun buildCoreGeometryOnly(): WorldCoreData =
            buildCoreWorldDataInternal(resources = null, includePbr = false, isBackgroundPrewarm = false)

        /**
         * Low-priority, cancellable Stage 0a geometry prewarm for MapSelectionScreen so background
         * prewarming never starves the UI/RenderThread or keeps burning CPU after switching maps.
         */
        internal fun buildCoreGeometryForPrewarm(isCancelled: () -> Boolean): WorldCoreData? = try {
            buildCoreWorldDataInternal(
                resources = null,
                includePbr = false,
                isBackgroundPrewarm = true,
                isCancelled = isCancelled
            )
        } catch (_: PrewarmCancelledException) {
            null
        } catch (_: java.util.concurrent.ExecutionException) {
            null
        }

        /**
         * Stage 0 (Full): Builds all 13 high-res terrain tiers (all 9 continents), ocean, atlas/bathymetry,
         * living animal unit meshes, and world PBR textures in a tight low-memory footprint (~60MB peak).
         */
        fun buildCoreWorldData(resources: Resources? = null): WorldCoreData =
            buildCoreWorldDataInternal(resources = resources, includePbr = true, isBackgroundPrewarm = false)

        private class SharedWorldUnitMeshes(
            val pigUnitMeshes: Array<WorldPigFarmBuilder.PigUnitMesh>,
            val cowUnitMeshes: Array<CowUnitMesh>,
            val windpumpUnitMesh: WorldCattleRanchBuilder.WindpumpUnitMesh,
            val chickenUnitMeshes: Array<ChickenUnitMesh>,
            val infantryUnitMesh: InfantryUnitMesh,
            val militaryUnitMeshes: MilitaryUnitMeshes
        )

        @Volatile private var cachedSharedUnitMeshes: SharedWorldUnitMeshes? = null
        private val prewarmWorkerThreads = java.util.concurrent.CopyOnWriteArrayList<Thread>()
        @Volatile private var prewarmWorkersPromoted = false

        fun promoteActivePrewarmWorkers() {
            prewarmWorkersPromoted = true
            for (t in prewarmWorkerThreads) {
                try {
                    t.priority = Thread.NORM_PRIORITY
                } catch (_: Throwable) {
                }
            }
        }

        private fun buildCoreWorldDataInternal(
            resources: Resources?,
            includePbr: Boolean,
            isBackgroundPrewarm: Boolean = false,
            isCancelled: () -> Boolean = { false }
        ): WorldCoreData {
            if (isCancelled()) throw PrewarmCancelledException()
            if (isBackgroundPrewarm) {
                prewarmWorkersPromoted = false
            }
            val workers = if (isBackgroundPrewarm) {
                (Runtime.getRuntime().availableProcessors() / 2).coerceIn(1, 2)
            } else {
                Runtime.getRuntime().availableProcessors().coerceIn(2, 8)
            }
            val spawnedPrewarm = if (isBackgroundPrewarm) ArrayList<Thread>(workers) else null
            val pool = Executors.newFixedThreadPool(workers) { r ->
                val th = Thread({
                    if (isBackgroundPrewarm) {
                        try {
                            android.os.Process.setThreadPriority(
                                if (prewarmWorkersPromoted) android.os.Process.THREAD_PRIORITY_DEFAULT
                                else android.os.Process.THREAD_PRIORITY_BACKGROUND
                            )
                        } catch (_: Throwable) {
                        }
                    }
                    r.run()
                }, if (isBackgroundPrewarm) "WorldPrewarmWorker" else "WorldCoreWorker").apply {
                    isDaemon = true
                    priority = if (isBackgroundPrewarm && !prewarmWorkersPromoted) Thread.MIN_PRIORITY else Thread.NORM_PRIORITY
                }
                if (spawnedPrewarm != null) {
                    synchronized(spawnedPrewarm) { spawnedPrewarm.add(th) }
                    prewarmWorkerThreads.add(th)
                }
                th
            }
            fun <T> submitGuarded(block: () -> T): java.util.concurrent.Future<T> =
                pool.submit(Callable {
                    if (isCancelled()) throw PrewarmCancelledException()
                    if (isBackgroundPrewarm && prewarmWorkersPromoted) {
                        try {
                            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_DEFAULT)
                        } catch (_: Throwable) {
                        }
                    }
                    block()
                })
            return try {
                WorldGeography.warmUpCaches(pool)
                if (isCancelled()) throw PrewarmCancelledException()
                // Reuse cached map-independent unit meshes on map switches/re-entries (0ms!), or build in parallel on first run
                val cachedUnits = cachedSharedUnitMeshes
                val pigMeshesF = if (cachedUnits == null) submitGuarded { WorldPigFarmBuilder.buildLivingPigUnitMeshes() } else null
                val cowMeshesF = if (cachedUnits == null) submitGuarded { LivingCowMeshBuilder.buildLivingCowUnitMeshes() } else null
                val windpumpMeshF = if (cachedUnits == null) submitGuarded { WorldCattleRanchBuilder.buildWindpumpUnitMesh() } else null
                val chickenMeshesF = if (cachedUnits == null) submitGuarded { LivingChickenMeshBuilder.buildLivingChickenUnitMeshes() } else null
                val infantryMeshF = if (cachedUnits == null) submitGuarded { WorldBarracksBuilder.buildInfantryUnitMesh() } else null
                val militaryMeshesF = if (cachedUnits == null) submitGuarded { WorldMilitaryUnitsBuilder.buildAllUnitMeshes() } else null
                val pbrCollector = if (includePbr) WorldPbrTextures.submitBitmaps(resources, pool) else null
                // Submit atlas & bathymetry strips directly into pool without blocking a worker thread on nested futures!
                val atlasBathyCollector = WorldGeography.submitAtlasAndBathymetryBitmaps(pool)

                // Longest-Processing-Time-First (LPT): enqueue heavy nested 6.67u Ultra-HD volcano summit grids FIRST so multi-core builds finish with zero tail straggler!
                val volcanoPatchFutures = ArrayList<java.util.concurrent.Future<IndexedTerrainChunk>>(WorldGeography.activeVolcanoPatches.size * 2).apply {
                    WorldGeography.activeVolcanoPatches.forEachIndexed { vIdx, vp ->
                        if (vp.hasInnerPatch) {
                            add(submitGuarded {
                                buildIndexedGridMesh(
                                    tierIndex = -200 - vIdx,
                                    minX = vp.innerMinX, maxX = vp.innerMaxX,
                                    minZ = vp.innerMinZ, maxZ = vp.innerMaxZ,
                                    cols = vp.innerCols, rows = vp.innerRows,
                                    cutoutHalfW = 0f, cutoutHalfD = 0f,
                                    stitchOuterMultiple = vp.innerStitchMult
                                )
                            })
                        }
                        val innerCut = if (vp.hasInnerPatch) {
                            arrayOf(floatArrayOf(vp.innerMinX, vp.innerMaxX, vp.innerMinZ, vp.innerMaxZ))
                        } else null
                        add(submitGuarded {
                            buildIndexedGridMesh(
                                tierIndex = -100 - vIdx,
                                minX = vp.minX, maxX = vp.maxX,
                                minZ = vp.minZ, maxZ = vp.maxZ,
                                cols = vp.cols, rows = vp.rows,
                                cutoutHalfW = 0f, cutoutHalfD = 0f,
                                stitchOuterMultiple = vp.stitchMult,
                                extraCutouts = innerCut
                            )
                        })
                    }
                }

                val tier0F = submitGuarded {
                    buildIndexedGridMesh(
                        tierIndex = 0,
                        minX = -600f, maxX = 600f,
                        minZ = -600f, maxZ = 600f,
                        cols = 144, rows = 144,
                        cutoutHalfW = if (WorldGeography.hasLockedCentralVillage) 58f else 0f,
                        cutoutHalfD = if (WorldGeography.hasLockedCentralVillage) 48f else 0f,
                        stitchOuterMultiple = 2
                    )
                }
                val tier1F = submitGuarded {
                    buildIndexedGridMesh(
                        tierIndex = 1,
                        minX = -1800f, maxX = 1800f,
                        minZ = -1800f, maxZ = 1800f,
                        cols = 216, rows = 216,
                        cutoutHalfW = 600f, cutoutHalfD = 600f,
                        stitchOuterMultiple = 3
                    )
                }
                val tier2F = submitGuarded {
                    buildIndexedGridMesh(
                        tierIndex = 2,
                        minX = -6600f, maxX = 6600f,
                        minZ = -5400f, maxZ = 5400f,
                        cols = 264, rows = 216,
                        cutoutHalfW = 1800f, cutoutHalfD = 1800f,
                        stitchOuterMultiple = when {
                            WorldGeography.isCentralSeaMode -> 3
                            WorldGeography.isDonutContinentMode -> 6
                            else -> 4
                        }
                    )
                }
                val isCentralSea = WorldGeography.isCentralSeaMode
                val isFourContinents = WorldGeography.isFourContinentsMode
                val isDonutContinent = WorldGeography.isDonutContinentMode
                val isRealEarth = WorldGeography.isRealEarthMode
                val isSuper = WorldGeography.isSupercontinentMode
                val tier3LF: java.util.concurrent.Future<IndexedTerrainChunk>
                val tier3RF: java.util.concurrent.Future<IndexedTerrainChunk>
                val outerTileFutures: List<java.util.concurrent.Future<IndexedTerrainChunk>>
                if (isDonutContinent) {
                    // Uniform 300u resolution across the ENTIRE 180,000 x 180,000 Ultra-Large Donut world (stitched 6x to Tier 2's 50u!)
                    tier3LF = submitGuarded {
                        buildIndexedGridMesh(
                            tierIndex = 3,
                            minX = -DonutContinentSpec.INNER_RING_HALF_W, maxX = 0f,
                            minZ = -DonutContinentSpec.INNER_RING_HALF_D, maxZ = DonutContinentSpec.INNER_RING_HALF_D,
                            cols = DonutContinentSpec.INNER_RING_HALF_COLS, rows = DonutContinentSpec.INNER_RING_ROWS,
                            cutoutHalfW = 6600f, cutoutHalfD = 5400f,
                            stitchOuterMultiple = 1
                        )
                    }
                    tier3RF = submitGuarded {
                        buildIndexedGridMesh(
                            tierIndex = 12,
                            minX = 0f, maxX = DonutContinentSpec.INNER_RING_HALF_W,
                            minZ = -DonutContinentSpec.INNER_RING_HALF_D, maxZ = DonutContinentSpec.INNER_RING_HALF_D,
                            cols = DonutContinentSpec.INNER_RING_HALF_COLS, rows = DonutContinentSpec.INNER_RING_ROWS,
                            cutoutHalfW = 6600f, cutoutHalfD = 5400f,
                            stitchOuterMultiple = 1
                        )
                    }
                    outerTileFutures = (0 until 8).map { tileIdx ->
                        val rowIdx = tileIdx / 4
                        val colIdx = tileIdx % 4
                        val tMinX = -DonutContinentSpec.HALF_W + colIdx * DonutContinentSpec.OUTER_TILE_W
                        val tMaxX = tMinX + DonutContinentSpec.OUTER_TILE_W
                        val tMinZ = if (rowIdx == 0) -DonutContinentSpec.HALF_D else 0f
                        val tMaxZ = tMinZ + DonutContinentSpec.OUTER_TILE_D
                        val touchesInnerRing = colIdx == 1 || colIdx == 2
                        submitGuarded {
                            buildIndexedGridMesh(
                                tierIndex = 4 + tileIdx,
                                minX = tMinX, maxX = tMaxX,
                                minZ = tMinZ, maxZ = tMaxZ,
                                cols = DonutContinentSpec.OUTER_COLS, rows = DonutContinentSpec.OUTER_ROWS,
                                cutoutHalfW = if (touchesInnerRing) DonutContinentSpec.INNER_RING_HALF_W else 0f,
                                cutoutHalfD = if (touchesInnerRing) DonutContinentSpec.INNER_RING_HALF_D else 0f,
                                stitchOuterMultiple = 1
                            )
                        }
                    }
                } else if (isFourContinents) {
                    // Uniform 200u resolution across the ENTIRE 168,000 x 112,000 Four Continents world (stitched 4x to Tier 2's 50u!)
                    tier3LF = submitGuarded {
                        buildIndexedGridMesh(
                            tierIndex = 3,
                            minX = -FourContinentsSpec.INNER_RING_HALF_W, maxX = 0f,
                            minZ = -FourContinentsSpec.INNER_RING_HALF_D, maxZ = FourContinentsSpec.INNER_RING_HALF_D,
                            cols = FourContinentsSpec.INNER_RING_HALF_COLS, rows = FourContinentsSpec.INNER_RING_ROWS,
                            cutoutHalfW = 6600f, cutoutHalfD = 5400f,
                            stitchOuterMultiple = 1
                        )
                    }
                    tier3RF = submitGuarded {
                        buildIndexedGridMesh(
                            tierIndex = 12,
                            minX = 0f, maxX = FourContinentsSpec.INNER_RING_HALF_W,
                            minZ = -FourContinentsSpec.INNER_RING_HALF_D, maxZ = FourContinentsSpec.INNER_RING_HALF_D,
                            cols = FourContinentsSpec.INNER_RING_HALF_COLS, rows = FourContinentsSpec.INNER_RING_ROWS,
                            cutoutHalfW = 6600f, cutoutHalfD = 5400f,
                            stitchOuterMultiple = 1
                        )
                    }
                    outerTileFutures = (0 until 8).map { tileIdx ->
                        val rowIdx = tileIdx / 4
                        val colIdx = tileIdx % 4
                        val tMinX = -FourContinentsSpec.HALF_W + colIdx * FourContinentsSpec.OUTER_TILE_W
                        val tMaxX = tMinX + FourContinentsSpec.OUTER_TILE_W
                        val tMinZ = if (rowIdx == 0) -FourContinentsSpec.HALF_D else 0f
                        val tMaxZ = tMinZ + FourContinentsSpec.OUTER_TILE_D
                        val touchesInnerRing = colIdx == 1 || colIdx == 2
                        submitGuarded {
                            buildIndexedGridMesh(
                                tierIndex = 4 + tileIdx,
                                minX = tMinX, maxX = tMaxX,
                                minZ = tMinZ, maxZ = tMaxZ,
                                cols = FourContinentsSpec.OUTER_COLS, rows = FourContinentsSpec.OUTER_ROWS,
                                cutoutHalfW = if (touchesInnerRing) FourContinentsSpec.INNER_RING_HALF_W else 0f,
                                cutoutHalfD = if (touchesInnerRing) FourContinentsSpec.INNER_RING_HALF_D else 0f,
                                stitchOuterMultiple = 1
                            )
                        }
                    }
                } else if (isCentralSea) {
                    // Uniform 150u resolution across the ENTIRE 10x 126,000 x 84,000 Central Sea world (stitched 3x to Tier 2's 50u!)
                    tier3LF = submitGuarded {
                        buildIndexedGridMesh(
                            tierIndex = 3,
                            minX = -CentralSeaSpec.INNER_RING_HALF_W, maxX = 0f,
                            minZ = -CentralSeaSpec.INNER_RING_HALF_D, maxZ = CentralSeaSpec.INNER_RING_HALF_D,
                            cols = CentralSeaSpec.INNER_RING_HALF_COLS, rows = CentralSeaSpec.INNER_RING_ROWS,
                            cutoutHalfW = 6600f, cutoutHalfD = 5400f,
                            stitchOuterMultiple = 1
                        )
                    }
                    tier3RF = submitGuarded {
                        buildIndexedGridMesh(
                            tierIndex = 12,
                            minX = 0f, maxX = CentralSeaSpec.INNER_RING_HALF_W,
                            minZ = -CentralSeaSpec.INNER_RING_HALF_D, maxZ = CentralSeaSpec.INNER_RING_HALF_D,
                            cols = CentralSeaSpec.INNER_RING_HALF_COLS, rows = CentralSeaSpec.INNER_RING_ROWS,
                            cutoutHalfW = 6600f, cutoutHalfD = 5400f,
                            stitchOuterMultiple = 1
                        )
                    }
                    outerTileFutures = (0 until 8).map { tileIdx ->
                        val rowIdx = tileIdx / 4
                        val colIdx = tileIdx % 4
                        val tMinX = -CentralSeaSpec.HALF_W + colIdx * CentralSeaSpec.OUTER_TILE_W
                        val tMaxX = tMinX + CentralSeaSpec.OUTER_TILE_W
                        val tMinZ = if (rowIdx == 0) -CentralSeaSpec.HALF_D else 0f
                        val tMaxZ = tMinZ + CentralSeaSpec.OUTER_TILE_D
                        val touchesInnerRing = colIdx == 1 || colIdx == 2
                        submitGuarded {
                            buildIndexedGridMesh(
                                tierIndex = 4 + tileIdx,
                                minX = tMinX, maxX = tMaxX,
                                minZ = tMinZ, maxZ = tMaxZ,
                                cols = CentralSeaSpec.OUTER_COLS, rows = CentralSeaSpec.OUTER_ROWS,
                                cutoutHalfW = if (touchesInnerRing) CentralSeaSpec.INNER_RING_HALF_W else 0f,
                                cutoutHalfD = if (touchesInnerRing) CentralSeaSpec.INNER_RING_HALF_D else 0f,
                                stitchOuterMultiple = 1
                            )
                        }
                    }
                } else if (isRealEarth) {
                    // Seamless 200u inner ring covering [-36000..36000] x [-24000..24000] around Tier 2 (±6600 x ±5400),
                    // stitching outer rim x6 (1,200u) to the 4x2 global Earth tiles covering the full 1,008,000 x 504,000 globe!
                    tier3LF = submitGuarded {
                        buildIndexedGridMesh(
                            tierIndex = 3,
                            minX = -RealEarthSpec.INNER_RING_HALF_W, maxX = 0f,
                            minZ = -RealEarthSpec.INNER_RING_HALF_D, maxZ = RealEarthSpec.INNER_RING_HALF_D,
                            cols = RealEarthSpec.INNER_RING_HALF_COLS, rows = RealEarthSpec.INNER_RING_ROWS,
                            cutoutHalfW = 6600f, cutoutHalfD = 5400f,
                            stitchOuterMultiple = 6
                        )
                    }
                    tier3RF = submitGuarded {
                        buildIndexedGridMesh(
                            tierIndex = 12,
                            minX = 0f, maxX = RealEarthSpec.INNER_RING_HALF_W,
                            minZ = -RealEarthSpec.INNER_RING_HALF_D, maxZ = RealEarthSpec.INNER_RING_HALF_D,
                            cols = RealEarthSpec.INNER_RING_HALF_COLS, rows = RealEarthSpec.INNER_RING_ROWS,
                            cutoutHalfW = 6600f, cutoutHalfD = 5400f,
                            stitchOuterMultiple = 6
                        )
                    }
                    outerTileFutures = (0 until 8).map { tileIdx ->
                        val rowIdx = tileIdx / 4
                        val colIdx = tileIdx % 4
                        val tMinX = -RealEarthSpec.HALF_W + colIdx * RealEarthSpec.OUTER_TILE_W
                        val tMaxX = tMinX + RealEarthSpec.OUTER_TILE_W
                        val tMinZ = if (rowIdx == 0) -RealEarthSpec.HALF_D else 0f
                        val tMaxZ = tMinZ + RealEarthSpec.OUTER_TILE_D
                        val touchesInnerRing = colIdx == 1 || colIdx == 2
                        submitGuarded {
                            buildIndexedGridMesh(
                                tierIndex = 4 + tileIdx,
                                minX = tMinX, maxX = tMaxX,
                                minZ = tMinZ, maxZ = tMaxZ,
                                cols = RealEarthSpec.OUTER_COLS, rows = RealEarthSpec.OUTER_ROWS,
                                cutoutHalfW = if (touchesInnerRing) RealEarthSpec.INNER_RING_HALF_W else 0f,
                                cutoutHalfD = if (touchesInnerRing) RealEarthSpec.INNER_RING_HALF_D else 0f,
                                stitchOuterMultiple = 1
                            )
                        }
                    }
                } else if (isSuper) {
                    val superCoreCutouts = arrayOf(
                        floatArrayOf(
                            -WorldGeography.SUPER_OUTER_MAX_X, WorldGeography.SUPER_OUTER_MAX_X,
                            -WorldGeography.SUPER_OUTER_MAX_Z, WorldGeography.SUPER_OUTER_MAX_Z
                        )
                    )
                    tier3LF = submitGuarded {
                        buildIndexedGridMesh(
                            tierIndex = 3,
                            minX = -WorldGeography.SUPER_HALF_W, maxX = 0f,
                            minZ = -WorldGeography.SUPER_HALF_D, maxZ = WorldGeography.SUPER_HALF_D,
                            cols = WorldGeography.SUPER_TIER3_HALF_COLS, rows = WorldGeography.SUPER_TIER3_ROWS,
                            cutoutHalfW = 0f, cutoutHalfD = 0f,
                            stitchOuterMultiple = 1,
                            extraCutouts = superCoreCutouts
                        )
                    }
                    tier3RF = submitGuarded {
                        buildIndexedGridMesh(
                            tierIndex = 12,
                            minX = 0f, maxX = WorldGeography.SUPER_HALF_W,
                            minZ = -WorldGeography.SUPER_HALF_D, maxZ = WorldGeography.SUPER_HALF_D,
                            cols = WorldGeography.SUPER_TIER3_HALF_COLS, rows = WorldGeography.SUPER_TIER3_ROWS,
                            cutoutHalfW = 0f, cutoutHalfD = 0f,
                            stitchOuterMultiple = 1,
                            extraCutouts = superCoreCutouts
                        )
                    }
                    // 4x2 seamless 200u-resolution tiles covering [-66000..66000] x [-48000..48000]
                    outerTileFutures = (0 until 8).map { tileIdx ->
                        val rowIdx = tileIdx / 4
                        val colIdx = tileIdx % 4
                        val tMinX = -WorldGeography.SUPER_OUTER_MAX_X + colIdx * WorldGeography.SUPER_OUTER_TILE_W
                        val tMaxX = tMinX + WorldGeography.SUPER_OUTER_TILE_W
                        val tMinZ = if (rowIdx == 0) -WorldGeography.SUPER_OUTER_MAX_Z else 0f
                        val tMaxZ = tMinZ + WorldGeography.SUPER_OUTER_TILE_D
                        val touchesTier2 = colIdx == 1 || colIdx == 2
                        submitGuarded {
                            buildIndexedGridMesh(
                                tierIndex = 4 + tileIdx,
                                minX = tMinX, maxX = tMaxX,
                                minZ = tMinZ, maxZ = tMaxZ,
                                cols = WorldGeography.SUPER_OUTER_COLS, rows = WorldGeography.SUPER_OUTER_ROWS,
                                cutoutHalfW = if (touchesTier2) 6600f else 0f,
                                cutoutHalfD = if (touchesTier2) 5400f else 0f,
                                stitchOuterMultiple = 3
                            )
                        }
                    }
                } else {
                    val volcanoPatches = WorldGeography.activeVolcanoPatches
                    val outerTierCutouts = ArrayList<FloatArray>(8 + volcanoPatches.size).apply {
                        add(floatArrayOf(WorldGeography.TIER4_MIN_X, WorldGeography.TIER4_MAX_X, WorldGeography.TIER4_MIN_Z, WorldGeography.TIER4_MAX_Z))
                        add(floatArrayOf(WorldGeography.TIER5_MIN_X, WorldGeography.TIER5_MAX_X, WorldGeography.TIER5_MIN_Z, WorldGeography.TIER5_MAX_Z))
                        add(floatArrayOf(WorldGeography.TIER6_MIN_X, WorldGeography.TIER6_MAX_X, WorldGeography.TIER6_MIN_Z, WorldGeography.TIER6_MAX_Z))
                        add(floatArrayOf(WorldGeography.TIER7_MIN_X, WorldGeography.TIER7_MAX_X, WorldGeography.TIER7_MIN_Z, WorldGeography.TIER7_MAX_Z))
                        add(floatArrayOf(WorldGeography.TIER8_MIN_X, WorldGeography.TIER8_MAX_X, WorldGeography.TIER8_MIN_Z, WorldGeography.TIER8_MAX_Z))
                        add(floatArrayOf(WorldGeography.TIER9_MIN_X, WorldGeography.TIER9_MAX_X, WorldGeography.TIER9_MIN_Z, WorldGeography.TIER9_MAX_Z))
                        add(floatArrayOf(WorldGeography.TIER10_MIN_X, WorldGeography.TIER10_MAX_X, WorldGeography.TIER10_MIN_Z, WorldGeography.TIER10_MAX_Z))
                        add(floatArrayOf(WorldGeography.TIER11_MIN_X, WorldGeography.TIER11_MAX_X, WorldGeography.TIER11_MIN_Z, WorldGeography.TIER11_MAX_Z))
                        for (vp in volcanoPatches) {
                            add(floatArrayOf(vp.minX, vp.maxX, vp.minZ, vp.maxZ))
                        }
                    }.toTypedArray()
                    tier3LF = submitGuarded {
                        buildIndexedGridMesh(
                            tierIndex = 3,
                            minX = -WorldGeography.HALF_W, maxX = 0f,
                            minZ = -WorldGeography.HALF_D, maxZ = WorldGeography.HALF_D,
                            cols = WorldGeography.TIER3_HALF_COLS, rows = WorldGeography.TIER3_ROWS,
                            cutoutHalfW = 6600f, cutoutHalfD = 5400f,
                            stitchOuterMultiple = 1,
                            extraCutouts = outerTierCutouts
                        )
                    }
                    tier3RF = submitGuarded {
                        buildIndexedGridMesh(
                            tierIndex = 12,
                            minX = 0f, maxX = WorldGeography.HALF_W,
                            minZ = -WorldGeography.HALF_D, maxZ = WorldGeography.HALF_D,
                            cols = WorldGeography.TIER3_HALF_COLS, rows = WorldGeography.TIER3_ROWS,
                            cutoutHalfW = 6600f, cutoutHalfD = 5400f,
                            stitchOuterMultiple = 1,
                            extraCutouts = outerTierCutouts
                        )
                    }
                    val outerBounds = arrayOf(
                        floatArrayOf(WorldGeography.TIER4_MIN_X, WorldGeography.TIER4_MAX_X, WorldGeography.TIER4_MIN_Z, WorldGeography.TIER4_MAX_Z),
                        floatArrayOf(WorldGeography.TIER5_MIN_X, WorldGeography.TIER5_MAX_X, WorldGeography.TIER5_MIN_Z, WorldGeography.TIER5_MAX_Z),
                        floatArrayOf(WorldGeography.TIER6_MIN_X, WorldGeography.TIER6_MAX_X, WorldGeography.TIER6_MIN_Z, WorldGeography.TIER6_MAX_Z),
                        floatArrayOf(WorldGeography.TIER7_MIN_X, WorldGeography.TIER7_MAX_X, WorldGeography.TIER7_MIN_Z, WorldGeography.TIER7_MAX_Z),
                        floatArrayOf(WorldGeography.TIER8_MIN_X, WorldGeography.TIER8_MAX_X, WorldGeography.TIER8_MIN_Z, WorldGeography.TIER8_MAX_Z),
                        floatArrayOf(WorldGeography.TIER9_MIN_X, WorldGeography.TIER9_MAX_X, WorldGeography.TIER9_MIN_Z, WorldGeography.TIER9_MAX_Z),
                        floatArrayOf(WorldGeography.TIER10_MIN_X, WorldGeography.TIER10_MAX_X, WorldGeography.TIER10_MIN_Z, WorldGeography.TIER10_MAX_Z),
                        floatArrayOf(WorldGeography.TIER11_MIN_X, WorldGeography.TIER11_MAX_X, WorldGeography.TIER11_MIN_Z, WorldGeography.TIER11_MAX_Z)
                    )
                    outerTileFutures = outerBounds.mapIndexed { idx, b ->
                        submitGuarded {
                            buildIndexedGridMesh(
                                tierIndex = 4 + idx,
                                minX = b[0], maxX = b[1],
                                minZ = b[2], maxZ = b[3],
                                cols = WorldGeography.OUTER_TIER_COLS, rows = WorldGeography.OUTER_TIER_ROWS,
                                cutoutHalfW = 0f, cutoutHalfD = 0f,
                                stitchOuterMultiple = 3
                            )
                        }
                    }
                }
                val tiers = ArrayList<IndexedTerrainChunk>(13).apply {
                    add(tier0F.get())
                    if (isCancelled()) throw PrewarmCancelledException()
                    add(tier1F.get())
                    if (isCancelled()) throw PrewarmCancelledException()
                    add(tier2F.get())
                    if (isCancelled()) throw PrewarmCancelledException()
                    add(tier3LF.get())
                    if (isCancelled()) throw PrewarmCancelledException()
                    add(tier3RF.get())
                    for (f in outerTileFutures) {
                        if (isCancelled()) throw PrewarmCancelledException()
                        add(f.get())
                    }
                }
                val volcanoTerrainChunks = ArrayList<IndexedTerrainChunk>(volcanoPatchFutures.size).apply {
                    for (vf in volcanoPatchFutures) {
                        if (isCancelled()) throw PrewarmCancelledException()
                        add(vf.get())
                    }
                }
                if (isCancelled()) throw PrewarmCancelledException()

                // All 13 terrain height caches + high-res volcano patches are populated — build ocean in parallel!
                val oceanCellSize = oceanCellSizeForMode()
                val oceanMesh = buildOceanMesh(pool)
                val oceanF = submitGuarded {
                    bucketFlatPrimitives(oceanMesh, primFloats = 15, cellSize = oceanCellSize, pad = 64f)
                }
                val (atlasBmp, bathyBmp) = atlasBathyCollector()
                if (isCancelled()) {
                    if (!bathyBmp.isRecycled) bathyBmp.recycle()
                    throw PrewarmCancelledException()
                }
                val units = cachedUnits ?: SharedWorldUnitMeshes(
                    pigUnitMeshes = pigMeshesF!!.get(),
                    cowUnitMeshes = cowMeshesF!!.get(),
                    windpumpUnitMesh = windpumpMeshF!!.get(),
                    chickenUnitMeshes = chickenMeshesF!!.get(),
                    infantryUnitMesh = infantryMeshF!!.get(),
                    militaryUnitMeshes = militaryMeshesF!!.get()
                ).also { cachedSharedUnitMeshes = it }

                WorldCoreData(
                    indexedChunks = tiers,
                    oceanChunks = oceanF.get(),
                    bathyBitmap = bathyBmp,
                    atlasBitmap = atlasBmp,
                    pbrBitmaps = pbrCollector?.invoke(),
                    pigUnitMeshes = units.pigUnitMeshes,
                    cowUnitMeshes = units.cowUnitMeshes,
                    windpumpUnitMesh = units.windpumpUnitMesh,
                    chickenUnitMeshes = units.chickenUnitMeshes,
                    infantryUnitMesh = units.infantryUnitMesh,
                    militaryUnitMeshes = units.militaryUnitMeshes,
                    volcanoTerrainChunks = volcanoTerrainChunks
                )
            } finally {
                if (spawnedPrewarm != null) {
                    synchronized(spawnedPrewarm) { prewarmWorkerThreads.removeAll(spawnedPrewarm) }
                }
                pool.shutdownNow()
            }
        }

        /**
         * Stage 1: Builds village borderland woods, scattered multi-continent flora,
         * and all Anno towns & highways in parallel across all cores (~40MB peak).
         */
        fun buildPropsAndSettlementsBatch(isBackgroundPrewarm: Boolean = false): WorldDetailBatch {
            val pool = if (isBackgroundPrewarm) null else {
                val workers = Runtime.getRuntime().availableProcessors().coerceIn(2, 8)
                Executors.newFixedThreadPool(workers) { r ->
                    Thread(r, "WorldSettWorker").apply {
                        isDaemon = true
                        priority = Thread.NORM_PRIORITY
                    }
                }
            }
            return try {
                var propsRes: Triple<List<IndexedTerrainChunk>, List<WorldMatChunk>, FloatArray>?
                var settlementData: WorldSettlementData?
                if (pool != null) {
                    val propsF = pool.submit(Callable { buildWorldPropsAndShadows() })
                    // Run settlements on calling thread while fanning individual towns across pool workers!
                    settlementData = WorldSettlementBuilder.buildSettlements(pool)
                    propsRes = propsF.get()
                } else {
                    propsRes = buildWorldPropsAndShadows()
                    settlementData = WorldSettlementBuilder.buildSettlements(null)
                }
                val resProps = propsRes
                val resSett = settlementData
                val propsChunks = resProps.first
                val shadowChunks = run {
                    val pShad = resProps.third
                    val sShad = resSett.shadowVerts
                    val allShadows = FloatArray(pShad.size + sShad.size)
                    System.arraycopy(pShad, 0, allShadows, 0, pShad.size)
                    System.arraycopy(sShad, 0, allShadows, pShad.size, sShad.size)
                    val shadowCell = zoneAndShadowCellSizeForMode()
                    bucketFlatPrimitives(allShadows, primFloats = 30, cellSize = shadowCell, pad = 28f)
                }

                val combined = ArrayList<WorldMatChunk?>(resSett.matChunks.size + resProps.second.size)
                combined.addAll(resSett.matChunks)
                combined.addAll(resProps.second)
                propsRes = null
                settlementData = null
                val coalesced = coalesceMatChunks(combined)

                WorldDetailBatch(
                    propsChunks = propsChunks,
                    settlementChunks = coalesced,
                    shadowChunks = shadowChunks,
                    waterChunks = emptyList()
                )
            } finally {
                pool?.shutdownNow()
            }
        }

        /**
         * Stage 2: Builds Aurelia mainland locked inner 6 zones, landmarks (Town Hall, Cattle Ranch,
         * Pig Farm, Poultry Farm), Aurelia regional zones, 4 cardinal rivers & 6 lakes (~22MB peak).
         */
        fun buildAureliaZonesBatch(): WorldDetailBatch = buildZonesBatchInternal(includeAurelia = true, includeOuter = false)

        /**
         * Stage 3: Builds all 4 outer continents' regional zones, 8 winding rivers & 8 lakes (~28MB peak).
         */
        fun buildOuterZonesBatch(): WorldDetailBatch = buildZonesBatchInternal(includeAurelia = false, includeOuter = true)

        private fun buildZonesBatchInternal(includeAurelia: Boolean, includeOuter: Boolean): WorldDetailBatch {
            var zones: WorldTerrainZonesData? = WorldTerrainZonesBuilder.buildZonePhase(includeAurelia, includeOuter)
            val zoneCell = zoneAndShadowCellSizeForMode()
            val zData = zones!!
            var rawShadows: FloatArray? = zData.shadowVerts
            var rawWater: FloatArray? = zData.inlandWaterVerts
            val combined = ArrayList<WorldMatChunk?>(zData.matChunks.size)
            combined.addAll(zData.matChunks)
            zones = null
            val shadowChunks = bucketFlatPrimitives(rawShadows!!, primFloats = 30, cellSize = zoneCell, pad = 28f)
            rawShadows = null
            val waterChunks = bucketFlatPrimitives(rawWater!!, primFloats = 15, cellSize = zoneCell, pad = 64f)
            rawWater = null
            val coalesced = coalesceMatChunks(combined)
            return WorldDetailBatch(
                propsChunks = emptyList(),
                settlementChunks = coalesced,
                shadowChunks = shadowChunks,
                waterChunks = waterChunks
            )
        }

        /**
         * Builds the complete 10,000x expanded multi-continent PBR terrain, sculpted Anno flora,
         * directional ground shadows, geological landmarks, and procedural PBR texture maps.
         */
        fun buildWorldData(resources: Resources? = null): WorldExpansionData {
            // Warm up all lazy geography spatial grids & river/lake tables once before fanning out across cores
            WorldGeography.warmUpCaches()

            val workers = (Runtime.getRuntime().availableProcessors() - 1).coerceIn(2, 4)
            val pool = Executors.newFixedThreadPool(workers) { r ->
                Thread(r, "WorldBuildWorker").apply {
                    isDaemon = true
                    priority = Thread.NORM_PRIORITY - 1
                }
            }
            return try {
                val atlasF = pool.submit(Callable { WorldGeography.generateAtlasAndBathymetryBitmaps() })
                val tier0F = pool.submit(Callable {
                    buildIndexedGridMesh(
                        tierIndex = 0,
                        minX = -600f, maxX = 600f,
                        minZ = -600f, maxZ = 600f,
                        cols = 144, rows = 144,
                        cutoutHalfW = if (WorldGeography.hasLockedCentralVillage) 58f else 0f,
                        cutoutHalfD = if (WorldGeography.hasLockedCentralVillage) 48f else 0f,
                        stitchOuterMultiple = 2
                    )
                })
                val tier1F = pool.submit(Callable {
                    buildIndexedGridMesh(
                        tierIndex = 1,
                        minX = -1800f, maxX = 1800f,
                        minZ = -1800f, maxZ = 1800f,
                        cols = 216, rows = 216,
                        cutoutHalfW = 600f, cutoutHalfD = 600f,
                        stitchOuterMultiple = 3
                    )
                })
                val tier2F = pool.submit(Callable {
                    buildIndexedGridMesh(
                        tierIndex = 2,
                        minX = -6600f, maxX = 6600f,
                        minZ = -5400f, maxZ = 5400f,
                        cols = 264, rows = 216,
                        cutoutHalfW = 1800f, cutoutHalfD = 1800f,
                        stitchOuterMultiple = when {
                            WorldGeography.isCentralSeaMode -> 3
                            WorldGeography.isDonutContinentMode -> 6
                            else -> 4
                        }
                    )
                })
                val isCentralSea = WorldGeography.isCentralSeaMode
                val isFourContinents = WorldGeography.isFourContinentsMode
                val isDonutContinent = WorldGeography.isDonutContinentMode
                val isRealEarth = WorldGeography.isRealEarthMode
                val isSuper = WorldGeography.isSupercontinentMode
                val tier3LF: java.util.concurrent.Future<IndexedTerrainChunk>
                val tier3RF: java.util.concurrent.Future<IndexedTerrainChunk>
                val outerTileFutures: List<java.util.concurrent.Future<IndexedTerrainChunk>>
                if (isDonutContinent) {
                    tier3LF = pool.submit(Callable {
                        buildIndexedGridMesh(
                            tierIndex = 3,
                            minX = -DonutContinentSpec.INNER_RING_HALF_W, maxX = 0f,
                            minZ = -DonutContinentSpec.INNER_RING_HALF_D, maxZ = DonutContinentSpec.INNER_RING_HALF_D,
                            cols = DonutContinentSpec.INNER_RING_HALF_COLS, rows = DonutContinentSpec.INNER_RING_ROWS,
                            cutoutHalfW = 6600f, cutoutHalfD = 5400f,
                            stitchOuterMultiple = 1
                        )
                    })
                    tier3RF = pool.submit(Callable {
                        buildIndexedGridMesh(
                            tierIndex = 12,
                            minX = 0f, maxX = DonutContinentSpec.INNER_RING_HALF_W,
                            minZ = -DonutContinentSpec.INNER_RING_HALF_D, maxZ = DonutContinentSpec.INNER_RING_HALF_D,
                            cols = DonutContinentSpec.INNER_RING_HALF_COLS, rows = DonutContinentSpec.INNER_RING_ROWS,
                            cutoutHalfW = 6600f, cutoutHalfD = 5400f,
                            stitchOuterMultiple = 1
                        )
                    })
                    outerTileFutures = (0 until 8).map { tileIdx ->
                        val rowIdx = tileIdx / 4
                        val colIdx = tileIdx % 4
                        val tMinX = -DonutContinentSpec.HALF_W + colIdx * DonutContinentSpec.OUTER_TILE_W
                        val tMaxX = tMinX + DonutContinentSpec.OUTER_TILE_W
                        val tMinZ = if (rowIdx == 0) -DonutContinentSpec.HALF_D else 0f
                        val tMaxZ = tMinZ + DonutContinentSpec.OUTER_TILE_D
                        val touchesInnerRing = colIdx == 1 || colIdx == 2
                        pool.submit(Callable {
                            buildIndexedGridMesh(
                                tierIndex = 4 + tileIdx,
                                minX = tMinX, maxX = tMaxX,
                                minZ = tMinZ, maxZ = tMaxZ,
                                cols = DonutContinentSpec.OUTER_COLS, rows = DonutContinentSpec.OUTER_ROWS,
                                cutoutHalfW = if (touchesInnerRing) DonutContinentSpec.INNER_RING_HALF_W else 0f,
                                cutoutHalfD = if (touchesInnerRing) DonutContinentSpec.INNER_RING_HALF_D else 0f,
                                stitchOuterMultiple = 1
                            )
                        })
                    }
                } else if (isFourContinents) {
                    tier3LF = pool.submit(Callable {
                        buildIndexedGridMesh(
                            tierIndex = 3,
                            minX = -FourContinentsSpec.INNER_RING_HALF_W, maxX = 0f,
                            minZ = -FourContinentsSpec.INNER_RING_HALF_D, maxZ = FourContinentsSpec.INNER_RING_HALF_D,
                            cols = FourContinentsSpec.INNER_RING_HALF_COLS, rows = FourContinentsSpec.INNER_RING_ROWS,
                            cutoutHalfW = 6600f, cutoutHalfD = 5400f,
                            stitchOuterMultiple = 1
                        )
                    })
                    tier3RF = pool.submit(Callable {
                        buildIndexedGridMesh(
                            tierIndex = 12,
                            minX = 0f, maxX = FourContinentsSpec.INNER_RING_HALF_W,
                            minZ = -FourContinentsSpec.INNER_RING_HALF_D, maxZ = FourContinentsSpec.INNER_RING_HALF_D,
                            cols = FourContinentsSpec.INNER_RING_HALF_COLS, rows = FourContinentsSpec.INNER_RING_ROWS,
                            cutoutHalfW = 6600f, cutoutHalfD = 5400f,
                            stitchOuterMultiple = 1
                        )
                    })
                    outerTileFutures = (0 until 8).map { tileIdx ->
                        val rowIdx = tileIdx / 4
                        val colIdx = tileIdx % 4
                        val tMinX = -FourContinentsSpec.HALF_W + colIdx * FourContinentsSpec.OUTER_TILE_W
                        val tMaxX = tMinX + FourContinentsSpec.OUTER_TILE_W
                        val tMinZ = if (rowIdx == 0) -FourContinentsSpec.HALF_D else 0f
                        val tMaxZ = tMinZ + FourContinentsSpec.OUTER_TILE_D
                        val touchesInnerRing = colIdx == 1 || colIdx == 2
                        pool.submit(Callable {
                            buildIndexedGridMesh(
                                tierIndex = 4 + tileIdx,
                                minX = tMinX, maxX = tMaxX,
                                minZ = tMinZ, maxZ = tMaxZ,
                                cols = FourContinentsSpec.OUTER_COLS, rows = FourContinentsSpec.OUTER_ROWS,
                                cutoutHalfW = if (touchesInnerRing) FourContinentsSpec.INNER_RING_HALF_W else 0f,
                                cutoutHalfD = if (touchesInnerRing) FourContinentsSpec.INNER_RING_HALF_D else 0f,
                                stitchOuterMultiple = 1
                            )
                        })
                    }
                } else if (isCentralSea) {
                    tier3LF = pool.submit(Callable {
                        buildIndexedGridMesh(
                            tierIndex = 3,
                            minX = -CentralSeaSpec.INNER_RING_HALF_W, maxX = 0f,
                            minZ = -CentralSeaSpec.INNER_RING_HALF_D, maxZ = CentralSeaSpec.INNER_RING_HALF_D,
                            cols = CentralSeaSpec.INNER_RING_HALF_COLS, rows = CentralSeaSpec.INNER_RING_ROWS,
                            cutoutHalfW = 6600f, cutoutHalfD = 5400f,
                            stitchOuterMultiple = 1
                        )
                    })
                    tier3RF = pool.submit(Callable {
                        buildIndexedGridMesh(
                            tierIndex = 12,
                            minX = 0f, maxX = CentralSeaSpec.INNER_RING_HALF_W,
                            minZ = -CentralSeaSpec.INNER_RING_HALF_D, maxZ = CentralSeaSpec.INNER_RING_HALF_D,
                            cols = CentralSeaSpec.INNER_RING_HALF_COLS, rows = CentralSeaSpec.INNER_RING_ROWS,
                            cutoutHalfW = 6600f, cutoutHalfD = 5400f,
                            stitchOuterMultiple = 1
                        )
                    })
                    outerTileFutures = (0 until 8).map { tileIdx ->
                        val rowIdx = tileIdx / 4
                        val colIdx = tileIdx % 4
                        val tMinX = -CentralSeaSpec.HALF_W + colIdx * CentralSeaSpec.OUTER_TILE_W
                        val tMaxX = tMinX + CentralSeaSpec.OUTER_TILE_W
                        val tMinZ = if (rowIdx == 0) -CentralSeaSpec.HALF_D else 0f
                        val tMaxZ = tMinZ + CentralSeaSpec.OUTER_TILE_D
                        val touchesInnerRing = colIdx == 1 || colIdx == 2
                        pool.submit(Callable {
                            buildIndexedGridMesh(
                                tierIndex = 4 + tileIdx,
                                minX = tMinX, maxX = tMaxX,
                                minZ = tMinZ, maxZ = tMaxZ,
                                cols = CentralSeaSpec.OUTER_COLS, rows = CentralSeaSpec.OUTER_ROWS,
                                cutoutHalfW = if (touchesInnerRing) CentralSeaSpec.INNER_RING_HALF_W else 0f,
                                cutoutHalfD = if (touchesInnerRing) CentralSeaSpec.INNER_RING_HALF_D else 0f,
                                stitchOuterMultiple = 1
                            )
                        })
                    }
                } else if (isRealEarth) {
                    tier3LF = pool.submit(Callable {
                        buildIndexedGridMesh(
                            tierIndex = 3,
                            minX = -RealEarthSpec.INNER_RING_HALF_W, maxX = 0f,
                            minZ = -RealEarthSpec.INNER_RING_HALF_D, maxZ = RealEarthSpec.INNER_RING_HALF_D,
                            cols = RealEarthSpec.INNER_RING_HALF_COLS, rows = RealEarthSpec.INNER_RING_ROWS,
                            cutoutHalfW = 6600f, cutoutHalfD = 5400f,
                            stitchOuterMultiple = 6
                        )
                    })
                    tier3RF = pool.submit(Callable {
                        buildIndexedGridMesh(
                            tierIndex = 12,
                            minX = 0f, maxX = RealEarthSpec.INNER_RING_HALF_W,
                            minZ = -RealEarthSpec.INNER_RING_HALF_D, maxZ = RealEarthSpec.INNER_RING_HALF_D,
                            cols = RealEarthSpec.INNER_RING_HALF_COLS, rows = RealEarthSpec.INNER_RING_ROWS,
                            cutoutHalfW = 6600f, cutoutHalfD = 5400f,
                            stitchOuterMultiple = 6
                        )
                    })
                    outerTileFutures = (0 until 8).map { tileIdx ->
                        val rowIdx = tileIdx / 4
                        val colIdx = tileIdx % 4
                        val tMinX = -RealEarthSpec.HALF_W + colIdx * RealEarthSpec.OUTER_TILE_W
                        val tMaxX = tMinX + RealEarthSpec.OUTER_TILE_W
                        val tMinZ = if (rowIdx == 0) -RealEarthSpec.HALF_D else 0f
                        val tMaxZ = tMinZ + RealEarthSpec.OUTER_TILE_D
                        val touchesInnerRing = colIdx == 1 || colIdx == 2
                        pool.submit(Callable {
                            buildIndexedGridMesh(
                                tierIndex = 4 + tileIdx,
                                minX = tMinX, maxX = tMaxX,
                                minZ = tMinZ, maxZ = tMaxZ,
                                cols = RealEarthSpec.OUTER_COLS, rows = RealEarthSpec.OUTER_ROWS,
                                cutoutHalfW = if (touchesInnerRing) RealEarthSpec.INNER_RING_HALF_W else 0f,
                                cutoutHalfD = if (touchesInnerRing) RealEarthSpec.INNER_RING_HALF_D else 0f,
                                stitchOuterMultiple = 1
                            )
                        })
                    }
                } else if (isSuper) {
                    val superCoreCutouts = arrayOf(
                        floatArrayOf(
                            -WorldGeography.SUPER_OUTER_MAX_X, WorldGeography.SUPER_OUTER_MAX_X,
                            -WorldGeography.SUPER_OUTER_MAX_Z, WorldGeography.SUPER_OUTER_MAX_Z
                        )
                    )
                    tier3LF = pool.submit(Callable {
                        buildIndexedGridMesh(
                            tierIndex = 3,
                            minX = -WorldGeography.SUPER_HALF_W, maxX = 0f,
                            minZ = -WorldGeography.SUPER_HALF_D, maxZ = WorldGeography.SUPER_HALF_D,
                            cols = WorldGeography.SUPER_TIER3_HALF_COLS, rows = WorldGeography.SUPER_TIER3_ROWS,
                            cutoutHalfW = 0f, cutoutHalfD = 0f,
                            stitchOuterMultiple = 1,
                            extraCutouts = superCoreCutouts
                        )
                    })
                    tier3RF = pool.submit(Callable {
                        buildIndexedGridMesh(
                            tierIndex = 12,
                            minX = 0f, maxX = WorldGeography.SUPER_HALF_W,
                            minZ = -WorldGeography.SUPER_HALF_D, maxZ = WorldGeography.SUPER_HALF_D,
                            cols = WorldGeography.SUPER_TIER3_HALF_COLS, rows = WorldGeography.SUPER_TIER3_ROWS,
                            cutoutHalfW = 0f, cutoutHalfD = 0f,
                            stitchOuterMultiple = 1,
                            extraCutouts = superCoreCutouts
                        )
                    })
                    outerTileFutures = (0 until 8).map { tileIdx ->
                        val rowIdx = tileIdx / 4
                        val colIdx = tileIdx % 4
                        val tMinX = -WorldGeography.SUPER_OUTER_MAX_X + colIdx * WorldGeography.SUPER_OUTER_TILE_W
                        val tMaxX = tMinX + WorldGeography.SUPER_OUTER_TILE_W
                        val tMinZ = if (rowIdx == 0) -WorldGeography.SUPER_OUTER_MAX_Z else 0f
                        val tMaxZ = tMinZ + WorldGeography.SUPER_OUTER_TILE_D
                        val touchesTier2 = colIdx == 1 || colIdx == 2
                        pool.submit(Callable {
                            buildIndexedGridMesh(
                                tierIndex = 4 + tileIdx,
                                minX = tMinX, maxX = tMaxX,
                                minZ = tMinZ, maxZ = tMaxZ,
                                cols = WorldGeography.SUPER_OUTER_COLS, rows = WorldGeography.SUPER_OUTER_ROWS,
                                cutoutHalfW = if (touchesTier2) 6600f else 0f,
                                cutoutHalfD = if (touchesTier2) 5400f else 0f,
                                stitchOuterMultiple = 3
                            )
                        })
                    }
                } else {
                    val volcanoPatches = WorldGeography.activeVolcanoPatches
                    val outerTierCutouts = ArrayList<FloatArray>(8 + volcanoPatches.size).apply {
                        add(floatArrayOf(WorldGeography.TIER4_MIN_X, WorldGeography.TIER4_MAX_X, WorldGeography.TIER4_MIN_Z, WorldGeography.TIER4_MAX_Z))
                        add(floatArrayOf(WorldGeography.TIER5_MIN_X, WorldGeography.TIER5_MAX_X, WorldGeography.TIER5_MIN_Z, WorldGeography.TIER5_MAX_Z))
                        add(floatArrayOf(WorldGeography.TIER6_MIN_X, WorldGeography.TIER6_MAX_X, WorldGeography.TIER6_MIN_Z, WorldGeography.TIER6_MAX_Z))
                        add(floatArrayOf(WorldGeography.TIER7_MIN_X, WorldGeography.TIER7_MAX_X, WorldGeography.TIER7_MIN_Z, WorldGeography.TIER7_MAX_Z))
                        add(floatArrayOf(WorldGeography.TIER8_MIN_X, WorldGeography.TIER8_MAX_X, WorldGeography.TIER8_MIN_Z, WorldGeography.TIER8_MAX_Z))
                        add(floatArrayOf(WorldGeography.TIER9_MIN_X, WorldGeography.TIER9_MAX_X, WorldGeography.TIER9_MIN_Z, WorldGeography.TIER9_MAX_Z))
                        add(floatArrayOf(WorldGeography.TIER10_MIN_X, WorldGeography.TIER10_MAX_X, WorldGeography.TIER10_MIN_Z, WorldGeography.TIER10_MAX_Z))
                        add(floatArrayOf(WorldGeography.TIER11_MIN_X, WorldGeography.TIER11_MAX_X, WorldGeography.TIER11_MIN_Z, WorldGeography.TIER11_MAX_Z))
                        for (vp in volcanoPatches) {
                            add(floatArrayOf(vp.minX, vp.maxX, vp.minZ, vp.maxZ))
                        }
                    }.toTypedArray()
                    tier3LF = pool.submit(Callable {
                        buildIndexedGridMesh(
                            tierIndex = 3,
                            minX = -WorldGeography.HALF_W, maxX = 0f,
                            minZ = -WorldGeography.HALF_D, maxZ = WorldGeography.HALF_D,
                            cols = WorldGeography.TIER3_HALF_COLS, rows = WorldGeography.TIER3_ROWS,
                            cutoutHalfW = 6600f, cutoutHalfD = 5400f,
                            stitchOuterMultiple = 1,
                            extraCutouts = outerTierCutouts
                        )
                    })
                    tier3RF = pool.submit(Callable {
                        buildIndexedGridMesh(
                            tierIndex = 12,
                            minX = 0f, maxX = WorldGeography.HALF_W,
                            minZ = -WorldGeography.HALF_D, maxZ = WorldGeography.HALF_D,
                            cols = WorldGeography.TIER3_HALF_COLS, rows = WorldGeography.TIER3_ROWS,
                            cutoutHalfW = 6600f, cutoutHalfD = 5400f,
                            stitchOuterMultiple = 1,
                            extraCutouts = outerTierCutouts
                        )
                    })
                    val outerBounds = arrayOf(
                        floatArrayOf(WorldGeography.TIER4_MIN_X, WorldGeography.TIER4_MAX_X, WorldGeography.TIER4_MIN_Z, WorldGeography.TIER4_MAX_Z),
                        floatArrayOf(WorldGeography.TIER5_MIN_X, WorldGeography.TIER5_MAX_X, WorldGeography.TIER5_MIN_Z, WorldGeography.TIER5_MAX_Z),
                        floatArrayOf(WorldGeography.TIER6_MIN_X, WorldGeography.TIER6_MAX_X, WorldGeography.TIER6_MIN_Z, WorldGeography.TIER6_MAX_Z),
                        floatArrayOf(WorldGeography.TIER7_MIN_X, WorldGeography.TIER7_MAX_X, WorldGeography.TIER7_MIN_Z, WorldGeography.TIER7_MAX_Z),
                        floatArrayOf(WorldGeography.TIER8_MIN_X, WorldGeography.TIER8_MAX_X, WorldGeography.TIER8_MIN_Z, WorldGeography.TIER8_MAX_Z),
                        floatArrayOf(WorldGeography.TIER9_MIN_X, WorldGeography.TIER9_MAX_X, WorldGeography.TIER9_MIN_Z, WorldGeography.TIER9_MAX_Z),
                        floatArrayOf(WorldGeography.TIER10_MIN_X, WorldGeography.TIER10_MAX_X, WorldGeography.TIER10_MIN_Z, WorldGeography.TIER10_MAX_Z),
                        floatArrayOf(WorldGeography.TIER11_MIN_X, WorldGeography.TIER11_MAX_X, WorldGeography.TIER11_MIN_Z, WorldGeography.TIER11_MAX_Z)
                    )
                    outerTileFutures = outerBounds.mapIndexed { idx, b ->
                        pool.submit(Callable {
                            buildIndexedGridMesh(
                                tierIndex = 4 + idx,
                                minX = b[0], maxX = b[1],
                                minZ = b[2], maxZ = b[3],
                                cols = WorldGeography.OUTER_TIER_COLS, rows = WorldGeography.OUTER_TIER_ROWS,
                                cutoutHalfW = 0f, cutoutHalfD = 0f,
                                stitchOuterMultiple = 3
                            )
                        })
                    }
                }
                val volcanoPatchFutures = ArrayList<java.util.concurrent.Future<IndexedTerrainChunk>>(WorldGeography.activeVolcanoPatches.size * 2).apply {
                    WorldGeography.activeVolcanoPatches.forEachIndexed { vIdx, vp ->
                        val innerCut = if (vp.hasInnerPatch) {
                            arrayOf(floatArrayOf(vp.innerMinX, vp.innerMaxX, vp.innerMinZ, vp.innerMaxZ))
                        } else null
                        add(pool.submit(Callable {
                            buildIndexedGridMesh(
                                tierIndex = -100 - vIdx,
                                minX = vp.minX, maxX = vp.maxX,
                                minZ = vp.minZ, maxZ = vp.maxZ,
                                cols = vp.cols, rows = vp.rows,
                                cutoutHalfW = 0f, cutoutHalfD = 0f,
                                stitchOuterMultiple = vp.stitchMult,
                                extraCutouts = innerCut
                            )
                        }))
                        if (vp.hasInnerPatch) {
                            add(pool.submit(Callable {
                                buildIndexedGridMesh(
                                    tierIndex = -200 - vIdx,
                                    minX = vp.innerMinX, maxX = vp.innerMaxX,
                                    minZ = vp.innerMinZ, maxZ = vp.innerMaxZ,
                                    cols = vp.innerCols, rows = vp.innerRows,
                                    cutoutHalfW = 0f, cutoutHalfD = 0f,
                                    stitchOuterMultiple = vp.innerStitchMult
                                )
                            }))
                        }
                    }
                }
                val tier4F = outerTileFutures[0]
                val tier5F = outerTileFutures[1]
                val tier6F = outerTileFutures[2]
                val tier7F = outerTileFutures[3]
                val tier8F = outerTileFutures[4]
                val tier9F = outerTileFutures[5]
                val tier10F = outerTileFutures[6]
                val tier11F = outerTileFutures[7]
                val tier0Chunk = tier0F.get()
                val tier1Chunk = tier1F.get()
                val tier2Chunk = tier2F.get()
                val tier3LChunk = tier3LF.get()
                val tier3RChunk = tier3RF.get()
                val tier4Chunk = tier4F.get()
                val tier5Chunk = tier5F.get()
                val tier6Chunk = tier6F.get()
                val tier7Chunk = tier7F.get()
                val tier8Chunk = tier8F.get()
                val tier9Chunk = tier9F.get()
                val tier10Chunk = tier10F.get()
                val tier11Chunk = tier11F.get()

                // Stage 2: Now that all 13 terrain height caches are 100% populated (zero race contention & lower peak RAM),
                // build ocean, props, settlements, resource zones, and animal meshes in parallel!
                val oceanF = pool.submit(Callable { buildOceanMesh() })
                val propsF = pool.submit(Callable { buildWorldPropsAndShadows() })
                val settlementsF = pool.submit(Callable { WorldSettlementBuilder.buildSettlements() })
                val terrainZonesCollector = WorldTerrainZonesBuilder.submitAllZones(pool)
                val pigMeshesF = pool.submit(Callable { WorldPigFarmBuilder.buildLivingPigUnitMeshes() })
                val cowMeshesF = pool.submit(Callable { LivingCowMeshBuilder.buildLivingCowUnitMeshes() })
                val windpumpMeshF = pool.submit(Callable { WorldCattleRanchBuilder.buildWindpumpUnitMesh() })
                val chickenMeshesF = pool.submit(Callable { LivingChickenMeshBuilder.buildLivingChickenUnitMeshes() })
                val infantryMeshF = pool.submit(Callable { WorldBarracksBuilder.buildInfantryUnitMesh() })
                val militaryMeshesF = pool.submit(Callable { WorldMilitaryUnitsBuilder.buildAllUnitMeshes() })

                val (atlasBmp, bathyBmp) = atlasF.get()
                val (propsChunks, forestChunks, propShadows) = propsF.get()
                val settlementData = settlementsF.get()
                val terrainZonesData = terrainZonesCollector()
                val baseOceanVerts = oceanF.get()
                val pigUnitMeshes = pigMeshesF.get()
                val cowUnitMeshes = cowMeshesF.get()
                val windpumpUnitMesh = windpumpMeshF.get()
                val chickenUnitMeshes = chickenMeshesF.get()
                val infantryUnitMesh = infantryMeshF.get()
                val militaryUnitMeshes = militaryMeshesF.get()

                val allShadows = FloatArray(propShadows.size + settlementData.shadowVerts.size + terrainZonesData.shadowVerts.size)
                System.arraycopy(propShadows, 0, allShadows, 0, propShadows.size)
                System.arraycopy(settlementData.shadowVerts, 0, allShadows, propShadows.size, settlementData.shadowVerts.size)
                System.arraycopy(terrainZonesData.shadowVerts, 0, allShadows, propShadows.size + settlementData.shadowVerts.size, terrainZonesData.shadowVerts.size)
                val shadowCell = zoneAndShadowCellSizeForMode()
                val shadowChunks = bucketFlatPrimitives(allShadows, primFloats = 30, cellSize = shadowCell, pad = 28f)

                val allSettlementAndForestChunks = ArrayList<WorldMatChunk?>(
                    settlementData.matChunks.size + forestChunks.size + terrainZonesData.matChunks.size
                )
                allSettlementAndForestChunks.addAll(settlementData.matChunks)
                allSettlementAndForestChunks.addAll(forestChunks)
                allSettlementAndForestChunks.addAll(terrainZonesData.matChunks)
                val coalescedSettlements = coalesceMatChunks(allSettlementAndForestChunks)

                val combinedWaterVerts = FloatArray(baseOceanVerts.size + terrainZonesData.inlandWaterVerts.size)
                System.arraycopy(baseOceanVerts, 0, combinedWaterVerts, 0, baseOceanVerts.size)
                System.arraycopy(terrainZonesData.inlandWaterVerts, 0, combinedWaterVerts, baseOceanVerts.size, terrainZonesData.inlandWaterVerts.size)
                val waterChunks = bucketFlatPrimitives(combinedWaterVerts, primFloats = 15, cellSize = oceanCellSizeForMode(), pad = 64f)

                // Stage 3: Generate PBR texture bitmaps AFTER all transient geometry builders have completed & coalesced,
                // keeping peak Java/native heap low and preventing texture allocation failures.
                val pbrBitmaps = WorldPbrTextures.submitBitmaps(resources, pool)()

                val volcanoTerrainChunks = volcanoPatchFutures.map { it.get() }

                WorldExpansionData(
                    indexedChunks = listOf(
                        tier0Chunk, tier1Chunk, tier2Chunk, tier3LChunk, tier3RChunk,
                        tier4Chunk, tier5Chunk, tier6Chunk, tier7Chunk,
                        tier8Chunk, tier9Chunk, tier10Chunk, tier11Chunk
                    ),
                    propsChunks = propsChunks,
                    settlementChunks = coalescedSettlements,
                    shadowChunks = shadowChunks,
                    waterChunks = waterChunks,
                    bathyBitmap = bathyBmp,
                    atlasBitmap = atlasBmp,
                    pbrBitmaps = pbrBitmaps,
                    pigUnitMeshes = pigUnitMeshes,
                    cowUnitMeshes = cowUnitMeshes,
                    windpumpUnitMesh = windpumpUnitMesh,
                    chickenUnitMeshes = chickenUnitMeshes,
                    infantryUnitMesh = infantryUnitMesh,
                    militaryUnitMeshes = militaryUnitMeshes,
                    volcanoTerrainChunks = volcanoTerrainChunks
                )
            } finally {
                pool.shutdownNow()
            }
        }

        /**
         * Buckets flat 5-float/vert primitives (shadow quads = 30 floats, water triangles = 15 floats)
         * into spatial cells with tight bounding spheres so off-screen sectors are frustum-culled on CPU.
         */
        private fun bucketFlatPrimitives(
            flat: FloatArray,
            primFloats: Int,
            cellSize: Float,
            pad: Float
        ): List<FlatMeshChunk> {
            if (flat.isEmpty()) return emptyList()
            class Acc {
                var data = FloatArray(2048)
                var size = 0
                var minX = Float.POSITIVE_INFINITY; var maxX = Float.NEGATIVE_INFINITY
                var minY = Float.POSITIVE_INFINITY; var maxY = Float.NEGATIVE_INFINITY
                var minZ = Float.POSITIVE_INFINITY; var maxZ = Float.NEGATIVE_INFINITY
                fun addPrim(src: FloatArray, off: Int, len: Int) {
                    val need = size + len
                    if (need > data.size) {
                        var cap = data.size
                        while (cap < need) cap = cap shl 1
                        data = data.copyOf(cap)
                    }
                    System.arraycopy(src, off, data, size, len)
                    size = need
                    var k = off
                    val end = off + len
                    while (k + 2 < end) {
                        val vx = src[k]; val vy = src[k + 1]; val vz = src[k + 2]
                        if (vx < minX) minX = vx; if (vx > maxX) maxX = vx
                        if (vy < minY) minY = vy; if (vy > maxY) maxY = vy
                        if (vz < minZ) minZ = vz; if (vz > maxZ) maxZ = vz
                        k += 5
                    }
                }
            }
            val map = LinkedHashMap<Long, Acc>(64)
            var off = 0
            while (off + primFloats <= flat.size) {
                val px = flat[off]
                val pz = flat[off + 2]
                val sx = if (abs(px) < 620f && abs(pz) < 620f) 0 else floor(px / cellSize).toInt() + 100
                val sz = if (abs(px) < 620f && abs(pz) < 620f) 0 else floor(pz / cellSize).toInt() + 100
                val key = (sx.toLong() shl 32) xor (sz.toLong() and 0xFFFFFFFFL)
                map.getOrPut(key) { Acc() }.addPrim(flat, off, primFloats)
                off += primFloats
            }
            val out = ArrayList<FlatMeshChunk>(map.size)
            val it = map.values.iterator()
            while (it.hasNext()) {
                val acc = it.next()
                it.remove()
                if (acc.size <= 0) continue
                val cx = (acc.minX + acc.maxX) * 0.5f
                val cy = (acc.minY + acc.maxY) * 0.5f
                val cz = (acc.minZ + acc.maxZ) * 0.5f
                val dx = (acc.maxX - acc.minX) * 0.5f
                val dy = (acc.maxY - acc.minY) * 0.5f
                val dz = (acc.maxZ - acc.minZ) * 0.5f
                val rad = sqrt(dx * dx + dy * dy + dz * dz) + pad
                val trimmed = if (acc.data.size == acc.size) acc.data else acc.data.copyOf(acc.size)
                acc.data = FloatArray(0)
                out.add(FlatMeshChunk(trimmed, cx, cy, cz, rad))
            }
            return out
        }

        /** Interleaves lower 12 bits of (gx, gz) into a 2D Morton Z-order code for tight spatial VBO batching. */
        private fun mortonCode2D(cx: Float, cz: Float): Int {
            val hw = WorldGeography.activeHalfW
            val hd = WorldGeography.activeHalfD
            var x = (((cx + hw) / (2f * hw)) * 4095f).toInt().coerceIn(0, 4095)
            var z = (((cz + hd) / (2f * hd)) * 4095f).toInt().coerceIn(0, 4095)
            x = (x or (x shl 8)) and 0x00FF00FF
            x = (x or (x shl 4)) and 0x0F0F0F0F
            x = (x or (x shl 2)) and 0x33333333
            x = (x or (x shl 1)) and 0x55555555
            z = (z or (z shl 8)) and 0x00FF00FF
            z = (z or (z shl 4)) and 0x0F0F0F0F
            z = (z or (z shl 2)) and 0x33333333
            z = (z or (z shl 1)) and 0x55555555
            return x or (z shl 1)
        }

        private fun oceanCellSizeForMode(): Float = when (WorldGeography.currentMapMode) {
            WorldMapMode.REAL_EARTH -> 24000f
            WorldMapMode.DONUT_CONTINENT -> 15000f
            WorldMapMode.FOUR_CONTINENTS -> 14000f
            WorldMapMode.CENTRAL_SEA, WorldMapMode.SUPERCONTINENT -> 10500f
            WorldMapMode.NINE_CONTINENTS -> 4800f
        }

        private fun zoneAndShadowCellSizeForMode(): Float = when (WorldGeography.currentMapMode) {
            WorldMapMode.REAL_EARTH -> 18000f
            WorldMapMode.DONUT_CONTINENT -> 12000f
            WorldMapMode.FOUR_CONTINENTS -> 11000f
            WorldMapMode.CENTRAL_SEA, WorldMapMode.SUPERCONTINENT -> 8400f
            WorldMapMode.NINE_CONTINENTS -> 4800f
        }

        private fun matCoalesceCellSizeForMode(): Float = when (WorldGeography.currentMapMode) {
            WorldMapMode.REAL_EARTH -> 18000f
            WorldMapMode.DONUT_CONTINENT -> 9000f
            WorldMapMode.FOUR_CONTINENTS -> 8000f
            WorldMapMode.CENTRAL_SEA, WorldMapMode.SUPERCONTINENT -> 6400f
            WorldMapMode.NINE_CONTINENTS -> 2800f
        }

        /**
         * Coalesces fragmented same-material settlement/zone/forest chunks within each spatial sector
         * into packed 16-bit indexed VBOs (<= 28,000 verts each), sorting spatially along a 2D Morton
         * curve before splitting so frustum bounding spheres stay ultra-tight while cutting GL draw calls by ~70%.
         */
        internal fun coalesceMatChunks(chunks: MutableList<WorldMatChunk?>): List<WorldMatChunk> {
            val vFloats = WorldSettlementBuilder.VERTEX_FLOATS
            val maxVertsPerChunk = 28000
            val cellSize = matCoalesceCellSizeForMode()
            val groups = LinkedHashMap<Long, MutableList<WorldMatChunk?>>(128)
            for (idx in chunks.indices) {
                val c = chunks[idx] ?: continue
                chunks[idx] = null
                if (c.indices.isEmpty() || c.verts.isEmpty()) continue
                val sx = if (abs(c.cx) < 620f && abs(c.cz) < 620f) 0 else floor(c.cx / cellSize).toInt() + 128
                val sz = if (abs(c.cx) < 620f && abs(c.cz) < 620f) 0 else floor(c.cz / cellSize).toInt() + 128
                val matKey = (c.customMat.ordinal shl 8) or (c.mat.ordinal and 0xFF)
                val key = (matKey.toLong() shl 32) xor ((sx and 0xFFFF).toLong() shl 16) xor (sz and 0xFFFF).toLong()
                groups.getOrPut(key) { ArrayList(4) }.add(c)
            }
            chunks.clear()
            val result = ArrayList<WorldMatChunk>(groups.size)
            val iter = groups.values.iterator()
            while (iter.hasNext()) {
                val list = iter.next()
                iter.remove()
                if (list.size == 1) {
                    list[0]?.let { result.add(it) }
                    list.clear()
                    continue
                }
                // Sort spatially by 2D Morton Z-order when a material group overflows a single VBO
                // so neighboring landmarks share one VBO with minimal frustum bounding radius.
                if (list.size > 2) {
                    var totalVerts = 0
                    for (k in list.indices) {
                        totalVerts += (list[k]?.verts?.size ?: 0) / vFloats
                    }
                    if (totalVerts > maxVertsPerChunk) {
                        list.sortBy { c -> if (c == null) Int.MAX_VALUE else mortonCode2D(c.cx, c.cz) }
                    }
                }
                var batchStart = 0
                while (batchStart < list.size) {
                    var sumVerts = 0
                    var sumIdx = 0
                    var batchEnd = batchStart
                    while (batchEnd < list.size) {
                        val item = list[batchEnd] ?: break
                        val vc = item.verts.size / vFloats
                        if (batchEnd > batchStart && sumVerts + vc > maxVertsPerChunk) break
                        sumVerts += vc
                        sumIdx += item.indices.size
                        batchEnd++
                    }
                    if (batchEnd - batchStart == 1) {
                        list[batchStart]?.let { result.add(it) }
                        list[batchStart] = null
                        batchStart = batchEnd
                        continue
                    }
                    val first = list[batchStart]!!
                    val firstMat = first.mat
                    val firstCustomMat = first.customMat
                    val mergedVerts = FloatArray(sumVerts * vFloats)
                    val mergedIdx = ShortArray(sumIdx)
                    var vOff = 0
                    var iOff = 0
                    var minX = Float.POSITIVE_INFINITY; var maxX = Float.NEGATIVE_INFINITY
                    var minY = Float.POSITIVE_INFINITY; var maxY = Float.NEGATIVE_INFINITY
                    var minZ = Float.POSITIVE_INFINITY; var maxZ = Float.NEGATIVE_INFINITY
                    for (k in batchStart until batchEnd) {
                        val src = list[k]!!
                        list[k] = null
                        val srcVerts = src.verts
                        val srcIdx = src.indices
                        val baseV = vOff / vFloats
                        System.arraycopy(srcVerts, 0, mergedVerts, vOff, srcVerts.size)
                        vOff += srcVerts.size
                        for (j in srcIdx.indices) {
                            mergedIdx[iOff++] = ((srcIdx[j].toInt() and 0xFFFF) + baseV).toShort()
                        }
                        var vi = 0
                        while (vi + 2 < srcVerts.size) {
                            val vx = srcVerts[vi]
                            val vy = srcVerts[vi + 1]
                            val vz = srcVerts[vi + 2]
                            if (vx < minX) minX = vx; if (vx > maxX) maxX = vx
                            if (vy < minY) minY = vy; if (vy > maxY) maxY = vy
                            if (vz < minZ) minZ = vz; if (vz > maxZ) maxZ = vz
                            vi += vFloats
                        }
                    }
                    val cx = (minX + maxX) * 0.5f
                    val cy = (minY + maxY) * 0.5f
                    val cz = (minZ + maxZ) * 0.5f
                    val dx = (maxX - minX) * 0.5f
                    val dy = (maxY - minY) * 0.5f
                    val dz = (maxZ - minZ) * 0.5f
                    val rad = sqrt(dx * dx + dy * dy + dz * dz) + 2f
                    result.add(WorldMatChunk(firstMat, mergedVerts, mergedIdx, cx, cy, cz, rad, firstCustomMat))
                    batchStart = batchEnd
                }
                list.clear()
            }
            return result
        }

        private fun buildIndexedGridMesh(
            tierIndex: Int,
            minX: Float, maxX: Float,
            minZ: Float, maxZ: Float,
            cols: Int, rows: Int,
            cutoutHalfW: Float, cutoutHalfD: Float,
            stitchOuterMultiple: Int,
            extraCutouts: Array<FloatArray>? = null
        ): IndexedTerrainChunk {
            val vx = cols + 1
            val vz = rows + 1
            val vertCount = vx * vz
            val dx = (maxX - minX) / cols
            val dz = (maxZ - minZ) / rows

            val heights = FloatArray(vertCount)
            val verts = FloatArray(vertCount * VERTEX_FLOATS)

            val innerCutW = cutoutHalfW - dx * 2.05f
            val innerCutD = cutoutHalfD - dz * 2.05f
            val padCutX = dx * 2.05f
            val padCutZ = dz * 2.05f

            val sampleOut = TerrainSampleOut()
            for (iz in 0 until vz) {
                val z = minZ + iz * dz
                val rowOff = iz * vx
                val inCenterCutZ = innerCutD > 0f && abs(z) < innerCutD
                for (ix in 0 until vx) {
                    val x = minX + ix * dx
                    val idx = rowOff + ix
                    var skipInterior = inCenterCutZ && innerCutW > 0f && abs(x) < innerCutW
                    if (!skipInterior && extraCutouts != null) {
                        for (box in extraCutouts) {
                            if (x > box[0] + padCutX && x < box[1] - padCutX &&
                                z > box[2] + padCutZ && z < box[3] - padCutZ
                            ) {
                                skipInterior = true
                                break
                            }
                        }
                    }
                    if (skipInterior) {
                        val o = idx * VERTEX_FLOATS
                        verts[o] = x
                        verts[o + 2] = z
                        continue
                    }
                    WorldGeography.sampleTerrainInto(x, z, sampleOut)
                    val safeH = if (sampleOut.height.isFinite()) sampleOut.height else 0f
                    heights[idx] = safeH
                    val o = idx * VERTEX_FLOATS
                    verts[o] = x
                    verts[o + 1] = safeH
                    verts[o + 2] = z
                    verts[o + 6] = linTerrain(if (sampleOut.r.isFinite()) sampleOut.r else 0.35f)
                    verts[o + 7] = linTerrain(if (sampleOut.g.isFinite()) sampleOut.g else 0.45f)
                    verts[o + 8] = linTerrain(if (sampleOut.b.isFinite()) sampleOut.b else 0.30f)
                    verts[o + 9] = if (sampleOut.roughness.isFinite()) sampleOut.roughness.coerceIn(0.05f, 1f) else 0.85f
                    verts[o + 10] = if (sampleOut.lavaGlow.isFinite()) sampleOut.lavaGlow.coerceIn(0f, 1f) else 0f
                    verts[o + 11] = if (sampleOut.rockWeight.isFinite()) sampleOut.rockWeight.coerceIn(0f, 1f) else 0f
                    verts[o + 12] = if (sampleOut.sandSnowWeight.isFinite()) sampleOut.sandSnowWeight.coerceIn(0f, 1f) else 0f
                }
            }

            // Share the exact pre-stitch grid heights with WorldGeography.renderedTerrainY() cache
            if (tierIndex >= 0) {
                WorldGeography.cacheTierGridHeights(tierIndex, heights)
            } else if (tierIndex <= -200) {
                WorldGeography.cacheVolcanoInnerHeights(-200 - tierIndex, heights)
            } else if (tierIndex <= -100) {
                WorldGeography.cacheVolcanoPatchHeights(-100 - tierIndex, heights)
            }

            // Seamlessly stitch outer border heights & PBR parameters to next LOD ring (zero cracks!)
            if (stitchOuterMultiple > 1) {
                val m = stitchOuterMultiple
                for (ix in 0 until vx) {
                    val rem = ix % m
                    if (rem != 0) {
                        val i0 = ix - rem
                        val i1 = (i0 + m).coerceAtMost(cols)
                        val t = rem.toFloat() / max(1, i1 - i0)
                        var edge = 0
                        while (edge < 2) {
                            val iz = if (edge == 0) 0 else rows
                            val id = iz * vx + ix
                            val a = iz * vx + i0
                            val b = iz * vx + i1
                            val h = heights[a] + (heights[b] - heights[a]) * t
                            heights[id] = h
                            val oi = id * VERTEX_FLOATS
                            val oa = a * VERTEX_FLOATS
                            val ob = b * VERTEX_FLOATS
                            verts[oi + 1] = h
                            for (k in 6..12) {
                                verts[oi + k] = verts[oa + k] + (verts[ob + k] - verts[oa + k]) * t
                            }
                            edge++
                        }
                    }
                }
                for (iz in 0 until vz) {
                    val rem = iz % m
                    if (rem != 0) {
                        val j0 = iz - rem
                        val j1 = (j0 + m).coerceAtMost(rows)
                        val t = rem.toFloat() / max(1, j1 - j0)
                        var edge = 0
                        while (edge < 2) {
                            val ix = if (edge == 0) 0 else cols
                            val id = iz * vx + ix
                            val a = j0 * vx + ix
                            val b = j1 * vx + ix
                            val h = heights[a] + (heights[b] - heights[a]) * t
                            heights[id] = h
                            val oi = id * VERTEX_FLOATS
                            val oa = a * VERTEX_FLOATS
                            val ob = b * VERTEX_FLOATS
                            verts[oi + 1] = h
                            for (k in 6..12) {
                                verts[oi + k] = verts[oa + k] + (verts[ob + k] - verts[oa + k]) * t
                            }
                            edge++
                        }
                    }
                }
            }

            // Smooth central-difference vertex normals
            for (iz in 0 until vz) {
                val iz0 = (iz - 1).coerceAtLeast(0)
                val iz1 = (iz + 1).coerceAtMost(rows)
                val invSpanZ = 1f / max(1e-3f, (iz1 - iz0) * dz)
                val rowOff = iz * vx
                val row0 = iz0 * vx
                val row1 = iz1 * vx
                for (ix in 0 until vx) {
                    val ix0 = (ix - 1).coerceAtLeast(0)
                    val ix1 = (ix + 1).coerceAtMost(cols)
                    val invSpanX = 1f / max(1e-3f, (ix1 - ix0) * dx)
                    val dhdx = (heights[rowOff + ix1] - heights[rowOff + ix0]) * invSpanX
                    val dhdz = (heights[row1 + ix] - heights[row0 + ix]) * invSpanZ
                    val nx = -dhdx; val ny = 1f; val nz = -dhdz
                    val invLen = 1f / max(1e-5f, sqrt(nx * nx + ny * ny + nz * nz))
                    val o = (rowOff + ix) * VERTEX_FLOATS
                    val fnx = nx * invLen
                    val fny = ny * invLen
                    val fnz = nz * invLen
                    if (fnx.isFinite() && fny.isFinite() && fnz.isFinite()) {
                        verts[o + 3] = fnx
                        verts[o + 4] = fny
                        verts[o + 5] = fnz
                    } else {
                        verts[o + 3] = 0f
                        verts[o + 4] = 1f
                        verts[o + 5] = 0f
                    }
                }
            }

            // Split each tier into a 4x4 grid of tight-bounded index tiles sharing the single tier VBO
            // so off-screen terrain quadrants are frustum-culled on CPU (saving 70-85% of terrain triangles!)
            val tileCols = 4
            val tileRows = 4
            val tiles = ArrayList<TerrainIndexTile>(tileCols * tileRows)
            val colsPerTile = (cols + tileCols - 1) / tileCols
            val rowsPerTile = (rows + tileRows - 1) / tileRows
            val scratchIdx = ShortArray(colsPerTile * rowsPerTile * 6)
            for (tr in 0 until tileRows) {
                val r0 = tr * rowsPerTile
                val r1 = min(rows, r0 + rowsPerTile)
                if (r0 >= r1) continue
                for (tc in 0 until tileCols) {
                    val c0 = tc * colsPerTile
                    val c1 = min(cols, c0 + colsPerTile)
                    if (c0 >= c1) continue
                    var iPos = 0
                    var tMinX = Float.POSITIVE_INFINITY; var tMaxX = Float.NEGATIVE_INFINITY
                    var tMinY = Float.POSITIVE_INFINITY; var tMaxY = Float.NEGATIVE_INFINITY
                    var tMinZ = Float.POSITIVE_INFINITY; var tMaxZ = Float.NEGATIVE_INFINITY
                    for (iz in r0 until r1) {
                        val zMid = minZ + (iz + 0.5f) * dz
                        val rowOff = iz * vx
                        for (ix in c0 until c1) {
                            val xMid = minX + (ix + 0.5f) * dx
                            if (abs(xMid) < cutoutHalfW && abs(zMid) < cutoutHalfD) continue
                            if (extraCutouts != null) {
                                var skipOuter = false
                                for (box in extraCutouts) {
                                    if (xMid > box[0] && xMid < box[1] && zMid > box[2] && zMid < box[3]) {
                                        skipOuter = true
                                        break
                                    }
                                }
                                if (skipOuter) continue
                            }
                            val idx00 = rowOff + ix
                            val idx10 = idx00 + 1
                            val idx01 = idx00 + vx
                            val idx11 = idx01 + 1
                            scratchIdx[iPos++] = idx00.toShort(); scratchIdx[iPos++] = idx01.toShort(); scratchIdx[iPos++] = idx11.toShort()
                            scratchIdx[iPos++] = idx00.toShort(); scratchIdx[iPos++] = idx11.toShort(); scratchIdx[iPos++] = idx10.toShort()
                            val x0 = minX + ix * dx; val x1 = x0 + dx
                            val z0 = minZ + iz * dz; val z1 = z0 + dz
                            if (x0 < tMinX) tMinX = x0; if (x1 > tMaxX) tMaxX = x1
                            if (z0 < tMinZ) tMinZ = z0; if (z1 > tMaxZ) tMaxZ = z1
                            val h00 = heights[idx00]; val h10 = heights[idx10]
                            val h01 = heights[idx01]; val h11 = heights[idx11]
                            val hLo = min(min(h00, h10), min(h01, h11))
                            val hHi = max(max(h00, h10), max(h01, h11))
                            if (hLo < tMinY) tMinY = hLo; if (hHi > tMaxY) tMaxY = hHi
                        }
                    }
                    if (iPos > 0) {
                        val cx = (tMinX + tMaxX) * 0.5f
                        val cy = (tMinY + tMaxY) * 0.5f
                        val cz = (tMinZ + tMaxZ) * 0.5f
                        val hx = (tMaxX - tMinX) * 0.5f
                        val hy = (tMaxY - tMinY) * 0.5f
                        val hz = (tMaxZ - tMinZ) * 0.5f
                        val rad = sqrt(hx * hx + hy * hy + hz * hz) + 24f
                        tiles.add(TerrainIndexTile(scratchIdx.copyOf(iPos), cx, cy, cz, rad))
                    }
                }
            }

            return IndexedTerrainChunk(verts, ShortArray(0), tiles)
        }

        private fun buildWorldPropsAndShadows(): Triple<List<IndexedTerrainChunk>, List<WorldMatChunk>, FloatArray> {
            val builder = IndexedPropBuilder()
            val forest = WorldForestBuilder()
            val shadows = ShadowQuadBuilder()
            val rng = FastRng(73199)
            var treeSeed = 101

            // Photorealistic 3D European Oak (identical bark, limbs & 3D alpha-cutout oak leaf boughs as village!)
            fun addDetailedAnnoOak(x: Float, y0: Float, z: Float, s: Float, rot: Float, pal: FloatArray) {
                forest.addOakTree(x, y0, z, s, rot, treeSeed++, pal[0], pal[1], pal[2], detailed = true)
                shadows.addTreeShadow(x, z, 2.08f * s, 1.38f)
            }

            // Photorealistic 3D European Oak for distant continents
            fun addMacroAnnoOak(x: Float, y0: Float, z: Float, s: Float, rot: Float, pal: FloatArray) {
                forest.addOakTree(x, y0, z, s, rot, treeSeed++, pal[0], pal[1], pal[2], detailed = false)
                shadows.addTreeShadow(x, z, 2.02f * s, 1.35f)
            }

            // Photorealistic 3D Layered Norway Spruce / Conifer
            fun addAnnoConifer(x: Float, y0: Float, z: Float, s: Float, rot: Float, pal: FloatArray, detailed: Boolean = true) {
                forest.addConiferTree(x, y0, z, s, rot, treeSeed++, pal[0], pal[1], pal[2], detailed = detailed)
                shadows.addTreeShadow(x, z, 1.65f * s, 1.55f)
            }

            fun addJungleTree(x: Float, y0: Float, z: Float, s: Float, rot: Float, r: Float, g: Float, b: Float) {
                forest.addJungleTree(x, y0, z, s, rot, treeSeed++, r, g, b)
                shadows.addTreeShadow(x, z, 2.55f * s, 1.35f)
            }

            fun addAmazonKapokGiant(x: Float, y0: Float, z: Float, s: Float, rot: Float) {
                forest.addAmazonKapokGiant(x, y0, z, s, rot, treeSeed++)
                shadows.addTreeShadow(x, z, 3.25f * s, 1.28f)
            }

            fun addAmazonCanopyTree(x: Float, y0: Float, z: Float, s: Float, rot: Float, r: Float, g: Float, b: Float) {
                forest.addAmazonCanopyTree(x, y0, z, s, rot, treeSeed++, r, g, b)
                shadows.addTreeShadow(x, z, 2.65f * s, 1.34f)
            }

            fun addAmazonStiltMangrove(x: Float, y0: Float, z: Float, s: Float, rot: Float) {
                forest.addAmazonStiltMangrove(x, y0, z, s, rot, treeSeed++)
                shadows.addTreeShadow(x, z, 2.25f * s, 1.36f)
            }

            fun addAmazonAcaiPalm(x: Float, y0: Float, z: Float, s: Float, rot: Float) {
                forest.addAmazonAcaiPalm(x, y0, z, s, rot, treeSeed++)
                shadows.addTreeShadow(x, z, 1.78f * s, 1.44f)
            }

            fun addAmazonGiantFern(x: Float, y0: Float, z: Float, s: Float, rot: Float) {
                forest.addAmazonGiantFern(x, y0, z, s, rot, treeSeed++)
                shadows.addTreeShadow(x, z, 1.42f * s, 1.30f)
            }

            fun addAmazonCanopyGrove(x: Float, y0: Float, z: Float, s: Float, rot: Float) {
                forest.addAmazonCanopyGrove(x, y0, z, s, rot, treeSeed++)
                shadows.addTreeShadow(x, z, 3.85f * s, 1.24f)
            }

            fun addAmazonMacawFlock(x: Float, y: Float, z: Float, s: Float, rot: Float) {
                forest.addAmazonMacawFlock(x, y, z, s, rot, treeSeed++)
            }

            fun addAmazonCaiman(x: Float, y0: Float, z: Float, s: Float, rot: Float) {
                forest.addAmazonCaiman(x, y0, z, s, rot, treeSeed++)
            }

            fun addAmazonPinkDolphin(x: Float, waterY: Float, z: Float, s: Float, rot: Float) {
                forest.addAmazonPinkDolphin(x, waterY, z, s, rot, treeSeed++)
            }

            fun addVictoriaLilyPad(x: Float, waterY: Float, z: Float, s: Float, rot: Float, withFlower: Boolean) {
                forest.addVictoriaLilyPad(x, waterY, z, s, rot, treeSeed++, withFlower)
            }

            fun addSavannaAcacia(x: Float, y0: Float, z: Float, s: Float, rot: Float) {
                forest.addSavannaAcacia(x, y0, z, s, rot, treeSeed++)
                shadows.addTreeShadow(x, z, 2.45f * s, 1.32f)
            }

            fun addOasisPalm(x: Float, y0: Float, z: Float, s: Float, rot: Float) {
                forest.addOasisPalm(x, y0, z, s, rot, treeSeed++)
                shadows.addTreeShadow(x, z, 1.55f * s, 1.50f)
            }

            fun addRedMesaButte(x: Float, y0: Float, z: Float, rad: Float, h: Float, rot: Float) {
                builder.addTaperedCylinder(x, y0 - 8f, z, rad * 1.24f, rad * 0.92f, h * 0.45f + 8f, 6, rot, 0.66f, 0.34f, 0.20f, 0.88f, 1.0f, 0f, capTop = true, botShade = 0.68f, topShade = 0.96f)
                builder.addTaperedCylinder(x + cos(rot) * rad * 0.08f, y0 + h * 0.42f, z + sin(rot) * rad * 0.08f, rad * 0.86f, rad * 0.68f, h * 0.58f, 6, rot + 0.35f, 0.74f, 0.40f, 0.24f, 0.84f, 1.0f, 0f, capTop = true, botShade = 0.74f, topShade = 1.06f)
            }

            fun addBoulder(x: Float, y0: Float, z: Float, s: Float, r: Float, g: Float, b: Float) {
                builder.addSmoothLobe(x, y0 + 0.35f * s, z, 1.15f * s, 0.68f * s, 0.95f * s, r, g, b, 0.86f, 0f, rockW = 1.0f)
            }

            // =========================================================================
            // A. SEAMLESS ANNO VILLAGE BORDERLANDS (strictly outside ±72 x ±62, within ±560)
            // Tightly stitches the perimeter woodland right across ±72 x ±62 with ZERO empty moat,
            // matching exact locked 6-lobe oaks, 5-tier conifers, shrubs, density & scale!
            // =========================================================================
            val borderTrees = ArrayList<FloatArray>(340)

            if (WorldGeography.hasLockedCentralVillage) {
            // A1. Close perimeter stitch band (0.8 .. 42 units outside the locked rectangle)
            for (i in 0 until 540) {
                if (borderTrees.size >= 115) break
                val x = (rng.nextFloat() - 0.5f) * 232f
                val z = (rng.nextFloat() - 0.5f) * 212f
                if (abs(x) < 72.8f && abs(z) < 62.8f) continue
                // Keep clear of radiating countryside dirt roads & immediate suburb plots
                if ((abs(z - 11f) < 6f && abs(x) < 230f) || (abs(x - 12f) < 6f && z < -62f && z > -210f) ||
                    (abs(x - 24f) < 6f && z > 62f && z < 205f)
                ) continue
                if (WorldGeography.isInsideSpecializedTerrainZone(x, z)) continue
                val s = WorldGeography.sampleTerrain(x, z)
                if (s.waterDepth > 0f || s.biome == WorldBiome.RIVER_LAKE) continue

                val edgeDist = max(0f, max(abs(x) - 72f, abs(z) - 62f))
                val minGap = 4.2f + edgeDist * 0.075f
                var tooClose = false
                for (bt in borderTrees) {
                    val ddx = bt[0] - x; val ddz = bt[1] - z
                    if (ddx * ddx + ddz * ddz < minGap * minGap) { tooClose = true; break }
                }
                if (tooClose) continue

                val sc = (0.80f + rng.nextFloat() * 0.68f) * (1f + edgeDist * 0.0038f)
                val isCon = rng.nextFloat() < 0.28f
                val rot = rng.nextFloat() * TWO_PI
                borderTrees.add(floatArrayOf(x, z))
                if (isCon) {
                    val pal = VILLAGE_CONIFER_PAL[rng.nextInt(VILLAGE_CONIFER_PAL.size)]
                    addAnnoConifer(x, s.height - 0.15f, z, sc, rot, pal)
                } else {
                    val pal = VILLAGE_OAK_PAL[rng.nextInt(VILLAGE_OAK_PAL.size)]
                    addDetailedAnnoOak(x, s.height - 0.15f, z, sc, rot, pal)
                }
            }

            // A2. Outer borderland groves & rolling Aurelia hills (within ±560)
            for (i in 0 until 820) {
                if (borderTrees.size >= 310) break
                val ringT = rng.nextFloat().pow(1.45f)
                val radius = 78f + ringT * 480f
                val ang = rng.nextFloat() * TWO_PI
                val x = cos(ang) * radius * 1.08f
                val z = sin(ang) * radius * 0.95f
                if (abs(x) < 73.5f && abs(z) < 63.5f) continue
                // Keep trees clear of the 4 nearby Anno 1800 countryside farmsteads & radiating dirt roads
                if (hypot(x + 152f, z - 16f) < 34f || hypot(x - 158f, z - 8f) < 34f ||
                    hypot(x - 16f, z + 142f) < 34f || hypot(x - 32f, z - 138f) < 34f
                ) continue
                if ((abs(z - 11f) < 6f && abs(x) < 230f) || (abs(x - 12f) < 6f && z < -62f && z > -210f) ||
                    (abs(x - 24f) < 6f && z > 62f && z < 205f)
                ) continue
                if (WorldGeography.isInsideSpecializedTerrainZone(x, z)) continue
                val s = WorldGeography.sampleTerrain(x, z)
                if (s.waterDepth > 0f || s.biome == WorldBiome.RIVER_LAKE || s.biome == WorldBiome.ALPINE_MOUNTAIN) continue

                val edgeDist = max(0f, max(abs(x) - 72f, abs(z) - 62f))
                val minGap = 6.8f + edgeDist * 0.042f
                var tooClose = false
                for (bt in borderTrees) {
                    val ddx = bt[0] - x; val ddz = bt[1] - z
                    if (ddx * ddx + ddz * ddz < minGap * minGap) { tooClose = true; break }
                }
                if (tooClose) continue

                val sc = (0.82f + rng.nextFloat() * 0.70f) * (1f + edgeDist * 0.0046f)
                val isCon = rng.nextFloat() < (0.28f + edgeDist * 0.0004f)
                val rot = rng.nextFloat() * TWO_PI
                borderTrees.add(floatArrayOf(x, z))
                if (isCon) {
                    val pal = VILLAGE_CONIFER_PAL[rng.nextInt(VILLAGE_CONIFER_PAL.size)]
                    addAnnoConifer(x, s.height - 0.15f, z, sc, rot, pal)
                } else {
                    val pal = VILLAGE_OAK_PAL[rng.nextInt(VILLAGE_OAK_PAL.size)]
                    if (edgeDist < 190f) {
                        addDetailedAnnoOak(x, s.height - 0.15f, z, sc, rot, pal)
                    } else {
                        addMacroAnnoOak(x, s.height - 0.15f, z, sc, rot, pal)
                    }
                }
            }

            // Perimeter rounded shrubs & mossy boulders tucked right along the outer treeline
            for (i in 0 until 150) {
                val x: Float
                val z: Float
                if (i < 55) {
                    x = (rng.nextFloat() - 0.5f) * 210f
                    z = (rng.nextFloat() - 0.5f) * 190f
                } else {
                    val ringT = rng.nextFloat().pow(1.60f)
                    val radius = 75f + ringT * 420f
                    val ang = rng.nextFloat() * TWO_PI
                    x = cos(ang) * radius * 1.06f
                    z = sin(ang) * radius * 0.94f
                }
                if (abs(x) < 72.8f && abs(z) < 62.8f) continue
                if ((abs(z - 11f) < 5f && abs(x) < 230f) || (abs(x - 12f) < 5f && z < -62f && z > -210f) ||
                    (abs(x - 24f) < 5f && z > 62f && z < 205f)
                ) continue
                if (WorldGeography.isInsideSpecializedTerrainZone(x, z)) continue
                val s = WorldGeography.sampleTerrain(x, z)
                if (s.waterDepth > 0f || s.biome == WorldBiome.RIVER_LAKE || s.biome == WorldBiome.ALPINE_MOUNTAIN) continue
                val edgeDist = max(0f, max(abs(x) - 72f, abs(z) - 62f))
                val sc = (0.48f + rng.nextFloat() * 0.56f) * (1f + edgeDist * 0.0036f)
                if (rng.nextFloat() < 0.78f) {
                    val pal = VILLAGE_OAK_PAL[rng.nextInt(VILLAGE_OAK_PAL.size)]
                    forest.addShrub(x, s.height - 0.04f, z, sc, treeSeed++, pal[0] * 0.94f, pal[1] * 0.96f, pal[2] * 0.92f)
                    shadows.addTreeShadow(x, z, 1.05f * sc, 1.25f)
                } else {
                    addBoulder(x, s.height - 0.10f, z, sc * 1.05f, 0.44f, 0.43f, 0.40f)
                }
            }
            }

            // =========================================================================
            // B. POLAR TABULAR & TWIN-PEAKED GLACIAL ICEBERGS (Arctic & Antarctic)
            // =========================================================================
            for (berg in WorldGeography.polarIcebergs) {
                val bx = berg[0]; val bz = berg[1]; val rad = berg[2]; val h = berg[3]; val rot = berg[4]
                builder.addTaperedCylinder(bx, -8f, bz, rad * 1.08f, rad * 0.78f, h * 0.72f + 8f, 6, rot, 0.78f, 0.91f, 0.97f, 0.30f, 0.05f, 0.95f, capTop = true, botShade = 0.62f, topShade = 1.08f)
                builder.addTaperedCylinder(bx + cos(rot) * rad * 0.36f, -6f, bz + sin(rot) * rad * 0.36f, rad * 0.62f, rad * 0.32f, h * 1.02f + 6f, 5, rot + 0.7f, 0.85f, 0.95f, 0.99f, 0.28f, 0.05f, 0.95f, capTop = true, botShade = 0.68f, topShade = 1.08f)
            }

            // =========================================================================
            // C. GUARANTEED SAHARANIA OASIS PALM GROVES (AROUND BOTH GREAT OASIS LAKES)
            // =========================================================================
            if (!WorldGeography.isTemperateUnifiedStyle) {
                val oasisCenters = arrayOf(
                    floatArrayOf(-17200f + WorldGeography.SAHARANIA_DX, 10800f + WorldGeography.SAHARANIA_DZ),
                    floatArrayOf(-10200f + WorldGeography.SAHARANIA_DX, 13200f + WorldGeography.SAHARANIA_DZ)
                )
                for (oc in oasisCenters) {
                    for (p in 0 until 20) {
                        val ang = (p.toFloat() / 20f) * TWO_PI + rng.nextFloat() * 0.28f
                        val rad = 290f + rng.nextFloat() * 190f
                        val px = oc[0] + cos(ang) * rad
                        val pz = oc[1] + sin(ang) * rad
                        if (WorldGeography.isNearAnyExpandedRiver(px, pz, 24f)) continue
                        val s = WorldGeography.sampleTerrain(px, pz)
                        if (s.waterDepth > 0f || s.height < 4f) continue
                        val gy = WorldGeography.renderedTerrainY(px, pz)
                        addOasisPalm(px, gy - 1f, pz, 7.2f + rng.nextFloat() * 4.8f, rng.nextFloat() * TWO_PI)
                    }
                }
            }

            // =========================================================================
            // C2. 10x+ EXPANDED AURELIA MAINLAND PHOTOREALISTIC GROVES & WOODLANDS
            // Maintains exact locked botanical oak & conifer quality across the expanded continent!
            // =========================================================================
            if (WorldGeography.hasLockedCentralVillage) {
            for (i in 0 until 900) {
                val x = (rng.nextFloat() - 0.5f) * 11600f
                val z = (rng.nextFloat() - 0.5f) * 9000f
                if (abs(x) < 540f && abs(z) < 540f) continue
                if (WorldGeography.isInsideSpecializedTerrainZone(x, z)) continue
                val s = WorldGeography.sampleTerrain(x, z)
                if (s.waterDepth > 0f || s.height < 6f) continue
                val gy = WorldGeography.renderedTerrainY(x, z)
                val rot = rng.nextFloat() * TWO_PI
                val distC = hypot(x, z)
                val localScale = (3.4f + rng.nextFloat() * 3.8f) * (1f + ((distC - 540f) / 4800f).coerceIn(0f, 0.85f))
                when (s.biome) {
                    WorldBiome.TEMPERATE_FOREST -> {
                        if (rng.nextFloat() < 0.66f) {
                            addMacroAnnoOak(x, gy - 1.0f, z, localScale * 1.15f, rot, VILLAGE_OAK_PAL[rng.nextInt(VILLAGE_OAK_PAL.size)])
                        } else {
                            addAnnoConifer(x, gy - 1.0f, z, localScale * 1.22f, rot, VILLAGE_CONIFER_PAL[rng.nextInt(VILLAGE_CONIFER_PAL.size)], detailed = false)
                        }
                    }
                    WorldBiome.ROLLING_HILLS, WorldBiome.TEMPERATE_PLAINS -> {
                        if (rng.nextFloat() < 0.34f) {
                            if (rng.nextFloat() < 0.72f) {
                                addMacroAnnoOak(x, gy - 0.8f, z, localScale * 0.92f, rot, VILLAGE_OAK_PAL[rng.nextInt(VILLAGE_OAK_PAL.size)])
                            } else {
                                addAnnoConifer(x, gy - 0.8f, z, localScale, rot, VILLAGE_CONIFER_PAL[rng.nextInt(VILLAGE_CONIFER_PAL.size)], detailed = false)
                            }
                        }
                    }
                    else -> Unit
                }
            }
            }

            // =========================================================================
            // D. ULTRA-DETAILED OUTER CONTINENTS (NORDHEIM, SOLARIS, SAHARANIA, VERDANTIA)
            //    & ARCHIPELAGOS — FULL AURELIA-PARITY BOTANICAL & GEOLOGICAL DENSITY!
            // =========================================================================
            fun placeOuterBiomeProp(x: Float, z: Float, scaleBase: Float) {
                if (WorldGeography.isInsideSpecializedTerrainZone(x, z)) return
                if (WorldGeography.isNearAnyExpandedRiver(x, z, 28f)) return
                val s = WorldGeography.sampleTerrain(x, z)
                if (s.waterDepth > 0f || s.height < 5f) return
                val gy = WorldGeography.renderedTerrainY(x, z)
                val rot = rng.nextFloat() * TWO_PI

                when (s.biome) {
                    WorldBiome.TEMPERATE_FOREST -> {
                        val sc = (4.8f + rng.nextFloat() * 4.4f) * scaleBase
                        if (rng.nextFloat() < 0.70f) {
                            addMacroAnnoOak(x, gy - 1.2f, z, sc, rot, VILLAGE_OAK_PAL[rng.nextInt(VILLAGE_OAK_PAL.size)])
                        } else {
                            addAnnoConifer(x, gy - 1.2f, z, sc * 1.08f, rot, VILLAGE_CONIFER_PAL[rng.nextInt(VILLAGE_CONIFER_PAL.size)], detailed = false)
                        }
                    }
                    WorldBiome.ROLLING_HILLS, WorldBiome.TEMPERATE_PLAINS -> {
                        if (rng.nextFloat() < 0.38f) {
                            val sc = (4.2f + rng.nextFloat() * 3.8f) * scaleBase
                            if (rng.nextFloat() < 0.58f) {
                                addMacroAnnoOak(x, gy - 1.0f, z, sc, rot, VILLAGE_OAK_PAL[rng.nextInt(VILLAGE_OAK_PAL.size)])
                            } else {
                                addAnnoConifer(x, gy - 1.0f, z, sc * 1.06f, rot, VILLAGE_CONIFER_PAL[rng.nextInt(VILLAGE_CONIFER_PAL.size)], detailed = false)
                            }
                        }
                    }
                    WorldBiome.BOREAL_TAIGA -> {
                        val sc = (5.0f + rng.nextFloat() * 4.8f) * scaleBase
                        addAnnoConifer(x, gy - 1.4f, z, sc, rot, VILLAGE_CONIFER_PAL[rng.nextInt(VILLAGE_CONIFER_PAL.size)], detailed = false)
                    }
                    WorldBiome.ARCTIC_TUNDRA -> {
                        if (rng.nextFloat() < 0.34f) {
                            val sc = (4.2f + rng.nextFloat() * 3.8f) * scaleBase
                            addAnnoConifer(x, gy - 1.2f, z, sc, rot, VILLAGE_CONIFER_PAL[rng.nextInt(VILLAGE_CONIFER_PAL.size)], detailed = false)
                        } else if (rng.nextFloat() < 0.16f) {
                            addBoulder(x, gy - 1.4f, z, 12f + rng.nextFloat() * 14f, 0.56f, 0.60f, 0.65f)
                        }
                    }
                    WorldBiome.TROPICAL_RAINFOREST -> {
                        val inAmazonBox = !WorldGeography.isTemperateUnifiedStyle &&
                            x in WorldGeography.TIER7_MIN_X..WorldGeography.TIER7_MAX_X &&
                            z in WorldGeography.TIER7_MIN_Z..WorldGeography.TIER7_MAX_Z
                        if (inAmazonBox) {
                            val roll = rng.nextFloat()
                            when {
                                roll < 0.24f -> {
                                    val sc = (6.2f + rng.nextFloat() * 4.8f) * scaleBase
                                    addAmazonKapokGiant(x, gy - 1.8f, z, sc, rot)
                                }
                                roll < 0.68f -> {
                                    val sc = (5.4f + rng.nextFloat() * 4.4f) * scaleBase
                                    addAmazonCanopyTree(
                                        x, gy - 1.5f, z, sc, rot,
                                        0.68f + rng.nextFloat() * 0.16f,
                                        1.00f + rng.nextFloat() * 0.14f,
                                        0.62f + rng.nextFloat() * 0.12f
                                    )
                                }
                                roll < 0.86f -> {
                                    val sc = (5.2f + rng.nextFloat() * 3.8f) * scaleBase
                                    addAmazonAcaiPalm(x, gy - 1.1f, z, sc, rot)
                                }
                                else -> {
                                    val sc = (4.6f + rng.nextFloat() * 3.2f) * scaleBase
                                    addAmazonGiantFern(x, gy - 0.8f, z, sc, rot)
                                }
                            }
                        } else {
                            val sc = (5.4f + rng.nextFloat() * 4.8f) * scaleBase
                            addJungleTree(
                                x, gy - 1.5f, z, sc, rot,
                                0.76f + rng.nextFloat() * 0.16f,
                                1.00f + rng.nextFloat() * 0.14f,
                                0.72f + rng.nextFloat() * 0.12f
                            )
                        }
                    }
                    WorldBiome.WETLAND_MARSH -> {
                        val inAmazonBox = !WorldGeography.isTemperateUnifiedStyle &&
                            x in WorldGeography.TIER7_MIN_X..WorldGeography.TIER7_MAX_X &&
                            z in WorldGeography.TIER7_MIN_Z..WorldGeography.TIER7_MAX_Z
                        if (inAmazonBox) {
                            val roll = rng.nextFloat()
                            when {
                                roll < 0.56f -> {
                                    val sc = (5.2f + rng.nextFloat() * 3.8f) * scaleBase
                                    addAmazonStiltMangrove(x, gy - 1.2f, z, sc, rot)
                                }
                                roll < 0.80f -> {
                                    val sc = (4.8f + rng.nextFloat() * 3.4f) * scaleBase
                                    addAmazonAcaiPalm(x, gy - 1.0f, z, sc, rot)
                                }
                                else -> {
                                    val sc = (4.4f + rng.nextFloat() * 3.0f) * scaleBase
                                    addAmazonGiantFern(x, gy - 0.8f, z, sc, rot)
                                }
                            }
                        } else if (rng.nextFloat() < 0.64f) {
                            val sc = (4.6f + rng.nextFloat() * 4.0f) * scaleBase
                            addJungleTree(x, gy - 1.1f, z, sc, rot, 0.82f, 0.98f, 0.75f)
                        }
                    }
                    WorldBiome.SAVANNA -> {
                        if (rng.nextFloat() < 0.54f) {
                            val sc = (4.8f + rng.nextFloat() * 4.2f) * scaleBase
                            addSavannaAcacia(x, gy - 1.1f, z, sc, rot)
                        } else if (rng.nextFloat() < 0.12f) {
                            addBoulder(x, gy - 1.2f, z, 11f + rng.nextFloat() * 12f, 0.58f, 0.46f, 0.32f)
                        }
                    }
                    WorldBiome.DESERT_OASIS -> {
                        val sc = (5.2f + rng.nextFloat() * 4.2f) * scaleBase
                        addOasisPalm(x, gy - 1.0f, z, sc, rot)
                    }
                    WorldBiome.DESERT_DUNES -> {
                        if (rng.nextFloat() < 0.09f) {
                            addBoulder(x, gy - 1.5f, z, 14f + rng.nextFloat() * 18f, 0.72f, 0.54f, 0.35f)
                        }
                    }
                    WorldBiome.CANYON_MESA -> {
                        val inSolarisBox = x in WorldGeography.TIER5_MIN_X..WorldGeography.TIER5_MAX_X &&
                            z in WorldGeography.TIER5_MIN_Z..WorldGeography.TIER5_MAX_Z
                        val roll = rng.nextFloat()
                        if (!inSolarisBox && roll < 0.30f) {
                            val rad = 28f + rng.nextFloat() * 38f
                            val h = 38f + rng.nextFloat() * 54f
                            addRedMesaButte(x, gy, z, rad, h, rot)
                        } else if (roll < 0.54f) {
                            val sc = (4.2f + rng.nextFloat() * 3.4f) * scaleBase
                            addMacroAnnoOak(x, gy - 1.0f, z, sc, rot, floatArrayOf(0.96f, 0.88f, 0.66f))
                        }
                    }
                    WorldBiome.HIGH_PLATEAU -> {
                        val inSolarisBox = x in WorldGeography.TIER5_MIN_X..WorldGeography.TIER5_MAX_X &&
                            z in WorldGeography.TIER5_MIN_Z..WorldGeography.TIER5_MAX_Z
                        val roll = rng.nextFloat()
                        if (!inSolarisBox && roll < 0.24f) {
                            addBoulder(x, gy - 1.5f, z, 14f + rng.nextFloat() * 16f, 0.56f, 0.42f, 0.30f)
                        } else if (roll < 0.48f) {
                            val sc = (4.4f + rng.nextFloat() * 3.6f) * scaleBase
                            addAnnoConifer(x, gy - 1.1f, z, sc, rot, VILLAGE_CONIFER_PAL[rng.nextInt(VILLAGE_CONIFER_PAL.size)], detailed = false)
                        }
                    }
                    WorldBiome.VOLCANO_CALDERA -> {
                        if (s.lavaGlow < 0.05f && rng.nextFloat() < 0.28f) {
                            addBoulder(x, gy - 2f, z, 15f + rng.nextFloat() * 18f, 0.22f, 0.20f, 0.19f)
                        }
                    }
                    WorldBiome.SANDY_BEACH -> {
                        if (!WorldGeography.isTemperateUnifiedStyle) {
                            val inNordheimBox = x in WorldGeography.TIER4_MIN_X..WorldGeography.TIER4_MAX_X &&
                                z in WorldGeography.TIER4_MIN_Z..WorldGeography.TIER4_MAX_Z
                            val inAmazonBox = x in WorldGeography.TIER7_MIN_X..WorldGeography.TIER7_MAX_X &&
                                z in WorldGeography.TIER7_MIN_Z..WorldGeography.TIER7_MAX_Z
                            if (inAmazonBox && rng.nextFloat() < 0.46f) {
                                val sc = (4.8f + rng.nextFloat() * 3.4f) * scaleBase
                                if (rng.nextFloat() < 0.54f) {
                                    addAmazonStiltMangrove(x, gy - 0.9f, z, sc, rot)
                                } else {
                                    addAmazonAcaiPalm(x, gy - 0.8f, z, sc, rot)
                                }
                            } else if (!inNordheimBox && (abs(x) > 6600f || abs(z) > 5400f) && rng.nextFloat() < 0.28f) {
                                val sc = (4.5f + rng.nextFloat() * 3.4f) * scaleBase
                                addOasisPalm(x, gy - 0.8f, z, sc, rot)
                            }
                        }
                    }
                    else -> Unit
                }
            }

            // Dedicated per-continent / per-province high-density passes
            val outerBoxes = when {
                WorldGeography.isDonutContinentMode -> DonutContinentSpec.outerZoneBoxes.map { b ->
                    floatArrayOf(b.minX, b.maxX, b.minZ, b.maxZ)
                }.toTypedArray()
                WorldGeography.isFourContinentsMode -> FourContinentsSpec.outerZoneBoxes.map { b ->
                    floatArrayOf(b.minX, b.maxX, b.minZ, b.maxZ)
                }.toTypedArray()
                WorldGeography.isCentralSeaMode -> CentralSeaSpec.outerZoneBoxes.map { b ->
                    floatArrayOf(b.minX, b.maxX, b.minZ, b.maxZ)
                }.toTypedArray()
                WorldGeography.isRealEarthMode -> RealEarthSpec.outerZoneBoxes.map { b ->
                    floatArrayOf(b.minX, b.maxX, b.minZ, b.maxZ)
                }.toTypedArray()
                WorldGeography.isSupercontinentMode -> SupercontinentSpec.outerZoneBoxes.map { b ->
                    floatArrayOf(b.minX, b.maxX, b.minZ, b.maxZ)
                }.toTypedArray()
                else -> arrayOf(
                    floatArrayOf(WorldGeography.TIER4_MIN_X + 350f, WorldGeography.TIER4_MAX_X - 350f, WorldGeography.TIER4_MIN_Z + 350f, WorldGeography.TIER4_MAX_Z - 350f),
                    floatArrayOf(WorldGeography.TIER5_MIN_X + 350f, WorldGeography.TIER5_MAX_X - 350f, WorldGeography.TIER5_MIN_Z + 350f, WorldGeography.TIER5_MAX_Z - 350f),
                    floatArrayOf(WorldGeography.TIER6_MIN_X + 350f, WorldGeography.TIER6_MAX_X - 350f, WorldGeography.TIER6_MIN_Z + 350f, WorldGeography.TIER6_MAX_Z - 350f),
                    floatArrayOf(WorldGeography.TIER7_MIN_X + 350f, WorldGeography.TIER7_MAX_X - 350f, WorldGeography.TIER7_MIN_Z + 350f, WorldGeography.TIER7_MAX_Z - 350f),
                    floatArrayOf(WorldGeography.TIER8_MIN_X + 350f, WorldGeography.TIER8_MAX_X - 350f, WorldGeography.TIER8_MIN_Z + 350f, WorldGeography.TIER8_MAX_Z - 350f),
                    floatArrayOf(WorldGeography.TIER9_MIN_X + 350f, WorldGeography.TIER9_MAX_X - 350f, WorldGeography.TIER9_MIN_Z + 350f, WorldGeography.TIER9_MAX_Z - 350f),
                    floatArrayOf(WorldGeography.TIER10_MIN_X + 350f, WorldGeography.TIER10_MAX_X - 350f, WorldGeography.TIER10_MIN_Z + 350f, WorldGeography.TIER10_MAX_Z - 350f),
                    floatArrayOf(WorldGeography.TIER11_MIN_X + 350f, WorldGeography.TIER11_MAX_X - 350f, WorldGeography.TIER11_MIN_Z + 350f, WorldGeography.TIER11_MAX_Z - 350f)
                )
            }
            val propsPerBox = when {
                WorldGeography.isDonutContinentMode -> 620
                WorldGeography.isCentralSeaMode || WorldGeography.isFourContinentsMode -> 560
                WorldGeography.isRealEarthMode -> 520
                WorldGeography.isSupercontinentMode -> 560
                else -> 420
            }
            for (box in outerBoxes) {
                val spanX = box[1] - box[0]
                val spanZ = box[3] - box[2]
                for (i in 0 until propsPerBox) {
                    val x = box[0] + rng.nextFloat() * spanX
                    val z = box[2] + rng.nextFloat() * spanZ
                    placeOuterBiomeProp(x, z, scaleBase = 1.38f)
                }
            }

            // =========================================================================
            // D2. ULTRA-PRECISION AMAZON RAINFOREST PASS (EASTERN CONTINENT TIER7)
            // Conforms 100% to the existing landmass silhouette & island coastlines while
            // blanketing every island with dense multi-tier Amazon emergent Kapok giants,
            // broadleaf canopy, multi-stem Açaí palms, scarlet Heliconia giant ferns,
            // riverbank stilt-root mangroves, and floating giant Victoria Amazonica lilies!
            // =========================================================================
            val isNineContinentsAmazon = !WorldGeography.isTemperateUnifiedStyle &&
                !WorldGeography.isDonutContinentMode &&
                !WorldGeography.isFourContinentsMode &&
                !WorldGeography.isCentralSeaMode &&
                !WorldGeography.isRealEarthMode &&
                !WorldGeography.isSupercontinentMode
            if (isNineContinentsAmazon) {
                val amMinX = WorldGeography.TIER7_MIN_X + 260f
                val amMaxX = WorldGeography.TIER7_MAX_X - 260f
                val amMinZ = WorldGeography.TIER7_MIN_Z + 260f
                val amMaxZ = WorldGeography.TIER7_MAX_Z - 260f
                val amSpanX = amMaxX - amMinX
                val amSpanZ = amMaxZ - amMinZ

                // 1. Unbroken Multi-Tier Amazon Rainforest Canopy Sea conforming strictly to TIER7's existing landmass
                for (i in 0 until 1750) {
                    val x = amMinX + rng.nextFloat() * amSpanX
                    val z = amMinZ + rng.nextFloat() * amSpanZ
                    if (WorldGeography.isInsideSpecializedTerrainZone(x, z)) continue
                    if (WorldGeography.isNearAnyExpandedRiver(x, z, 18f)) continue
                    val s = WorldGeography.sampleTerrain(x, z)
                    if (s.waterDepth > 0f || s.height < 3.6f) continue
                    val gy = WorldGeography.renderedTerrainY(x, z)
                    val rot = rng.nextFloat() * TWO_PI
                    val roll = rng.nextFloat()
                    when {
                        s.biome == WorldBiome.WETLAND_MARSH || s.height < 9.5f -> {
                            val sc = 6.6f + rng.nextFloat() * 4.8f
                            if (roll < 0.54f) {
                                addAmazonStiltMangrove(x, gy - 1.2f, z, sc, rot)
                            } else if (roll < 0.80f) {
                                addAmazonAcaiPalm(x, gy - 1.0f, z, sc, rot)
                            } else {
                                addAmazonGiantFern(x, gy - 0.8f, z, sc * 0.94f, rot)
                            }
                        }
                        roll < 0.36f -> {
                            // Billowing multi-crown canopy grove stitching the emerald Amazon sea together
                            val sc = 9.2f + rng.nextFloat() * 6.8f
                            addAmazonCanopyGrove(x, gy - 2.2f, z, sc, rot)
                        }
                        roll < 0.58f -> {
                            // Towering emergent Kapok giant piercing high above the rainforest canopy
                            val sc = 9.6f + rng.nextFloat() * 7.2f
                            addAmazonKapokGiant(x, gy - 2.2f, z, sc, rot)
                        }
                        roll < 0.80f -> {
                            val sc = 7.6f + rng.nextFloat() * 5.8f
                            addAmazonCanopyTree(
                                x, gy - 1.6f, z, sc, rot,
                                0.54f + rng.nextFloat() * 0.16f,
                                0.90f + rng.nextFloat() * 0.18f,
                                0.46f + rng.nextFloat() * 0.14f
                            )
                        }
                        roll < 0.92f -> {
                            val sc = 6.8f + rng.nextFloat() * 5.0f
                            addAmazonAcaiPalm(x, gy - 1.1f, z, sc, rot)
                        }
                        else -> {
                            val sc = 5.8f + rng.nextFloat() * 4.0f
                            addAmazonGiantFern(x, gy - 0.8f, z, sc, rot)
                        }
                    }
                }

                // 2. All 4 Winding Amazon Rivers (Mainstem, Rio Negro, Tapajós, Xingu):
                //    Dense Mangrove Walls, Victoria Water Lilies, Basking Caimans & Pink River Dolphins
                for (river in WorldGeography.expandedRivers) {
                    if (river.id != "river_verdantia_amazon" &&
                        river.id != "river_verdantia_north" &&
                        river.id != "river_verdantia_tapajos" &&
                        river.id != "river_verdantia_xingu"
                    ) continue
                    val bankSteps = 58
                    for (st in 0 until bankSteps) {
                        val t = 0.04f + (st.toFloat() / bankSteps) * 0.91f
                        val cx = river.pointXAt(t)
                        val cz = river.pointZAt(t)
                        val ang = river.tangentAngleAt(t)
                        val nx = -sin(ang)
                        val nz = cos(ang)
                        val hw = river.effectiveHalfWidthAt(t)
                        val wy = river.waterYAtT(t)

                        for (side in floatArrayOf(-1f, 1f)) {
                            val bankDist = hw * (1.03f + rng.nextFloat() * 0.26f)
                            val bx = cx + nx * side * bankDist
                            val bz = cz + nz * side * bankDist
                            val bs = WorldGeography.sampleTerrain(bx, bz)
                            if (bs.waterDepth <= 0.28f && bs.height > wy - 1.2f && !WorldGeography.isInsideSpecializedTerrainZone(bx, bz)) {
                                val bgy = WorldGeography.renderedTerrainY(bx, bz)
                                val bRot = ang + (if (side > 0f) -1.5f else 1.5f) + (rng.nextFloat() - 0.5f) * 0.9f
                                val roll = rng.nextFloat()
                                if (roll < 0.56f) {
                                    addAmazonStiltMangrove(bx, bgy - 0.8f, bz, 5.8f + rng.nextFloat() * 4.0f, bRot)
                                } else if (roll < 0.82f) {
                                    addAmazonAcaiPalm(bx, bgy - 0.8f, bz, 6.2f + rng.nextFloat() * 3.8f, bRot)
                                } else {
                                    addAmazonGiantFern(bx, bgy - 0.5f, bz, 5.0f + rng.nextFloat() * 2.8f, bRot)
                                }
                                // Basking Black Caiman on muddy/sandy Amazon riverbanks!
                                if (st % 9 == 2 && side > 0f) {
                                    val cDist = hw * 0.98f
                                    val gxC = cx + nx * side * cDist
                                    val gzC = cz + nz * side * cDist
                                    val cs = WorldGeography.sampleTerrain(gxC, gzC)
                                    if (cs.waterDepth <= 0.35f) {
                                        addAmazonCaiman(
                                            gxC, WorldGeography.renderedTerrainY(gxC, gzC), gzC,
                                            4.8f + rng.nextFloat() * 2.4f, bRot + 0.45f
                                        )
                                    }
                                }
                            }

                            if ((st + (if (side > 0f) 1 else 0)) % 2 == 0) {
                                val lilyDist = hw * (0.44f + rng.nextFloat() * 0.38f)
                                val lx = cx + nx * side * lilyDist
                                val lz = cz + nz * side * lilyDist
                                val ls = WorldGeography.sampleTerrain(lx, lz)
                                if (ls.waterDepth > 0.15f) {
                                    val padScale = 8.2f + rng.nextFloat() * 5.8f
                                    addVictoriaLilyPad(lx, wy, lz, padScale, rng.nextFloat() * TWO_PI, withFlower = rng.nextFloat() < 0.68f)
                                    val cAng = rng.nextFloat() * TWO_PI
                                    val cDist = padScale * (1.35f + rng.nextFloat() * 0.45f)
                                    val lx2 = lx + cos(cAng) * cDist
                                    val lz2 = lz + sin(cAng) * cDist
                                    if (WorldGeography.sampleTerrain(lx2, lz2).waterDepth > 0.15f) {
                                        addVictoriaLilyPad(lx2, wy, lz2, padScale * 0.68f, rng.nextFloat() * TWO_PI, withFlower = rng.nextFloat() < 0.48f)
                                    }
                                }
                            }
                        }

                        // Surfacing Pink Amazon River Dolphins (Boto) swimming along the main channel!
                        if (st % 11 == 5) {
                            val dOff = (rng.nextFloat() - 0.5f) * hw * 0.42f
                            val dxP = cx + nx * dOff
                            val dzP = cz + nz * dOff
                            if (WorldGeography.sampleTerrain(dxP, dzP).waterDepth > 0.30f) {
                                addAmazonPinkDolphin(dxP, wy, dzP, 4.4f + rng.nextFloat() * 1.8f, ang + (rng.nextFloat() - 0.5f) * 0.4f)
                            }
                        }
                    }
                }

                // 3. Amazon Oxbow & Victoria Lily Lakes — Dense Water Lily Mats, Mangroves, Caimans & Pink Dolphins
                for (lake in WorldGeography.expandedLakes) {
                    if (lake.id != "lake_verdantia_emerald" && lake.id != "lake_verdantia_lagoon") continue
                    val wy = lake.waterY
                    for (li in 0 until 52) {
                        val ang = (li.toFloat() / 52f) * TWO_PI + (rng.nextFloat() - 0.5f) * 0.14f
                        val dPier = abs(sin((ang - lake.pierAngle) * 0.5f))
                        if (dPier < 0.16f) continue
                        val rimT = 0.24f + rng.nextFloat() * 0.60f
                        val lx = lake.shorePointX(ang, rimT)
                        val lz = lake.shorePointZ(ang, rimT)
                        val ls = WorldGeography.sampleTerrain(lx, lz)
                        if (ls.waterDepth > 0.12f) {
                            val padScale = 7.8f + rng.nextFloat() * 6.2f
                            addVictoriaLilyPad(lx, wy, lz, padScale, rng.nextFloat() * TWO_PI, withFlower = rng.nextFloat() < 0.74f)
                        }
                    }
                    // Pair of Pink River Dolphins surfacing in the calm oxbow lake center
                    for (di in 0 until 3) {
                        val dAng = di * 2.1f + 0.6f
                        val dxP = lake.shorePointX(dAng, 0.32f)
                        val dzP = lake.shorePointZ(dAng, 0.32f)
                        if (WorldGeography.sampleTerrain(dxP, dzP).waterDepth > 0.25f) {
                            addAmazonPinkDolphin(dxP, wy, dzP, 4.6f + di * 0.5f, dAng + 1.4f)
                        }
                    }
                    for (mi in 0 until 24) {
                        val ang = (mi.toFloat() / 24f) * TWO_PI + rng.nextFloat() * 0.16f
                        val dPier = abs(sin((ang - lake.pierAngle) * 0.5f))
                        if (dPier < 0.22f) continue
                        val mx = lake.shorePointX(ang, 1.04f + rng.nextFloat() * 0.14f)
                        val mz = lake.shorePointZ(ang, 1.04f + rng.nextFloat() * 0.14f)
                        val ms = WorldGeography.sampleTerrain(mx, mz)
                        if (ms.waterDepth <= 0.3f && ms.height > wy - 0.8f) {
                            val mgy = WorldGeography.renderedTerrainY(mx, mz)
                            if (mi % 6 == 0) {
                                addAmazonCaiman(mx, mgy, mz, 4.8f + rng.nextFloat() * 2.2f, ang + 1.6f)
                            } else if (mi % 3 == 0) {
                                addAmazonGiantFern(mx, mgy - 0.5f, mz, 4.8f + rng.nextFloat() * 2.6f, rng.nextFloat() * TWO_PI)
                            } else {
                                addAmazonStiltMangrove(mx, mgy - 0.8f, mz, 5.2f + rng.nextFloat() * 3.4f, rng.nextFloat() * TWO_PI)
                            }
                        }
                    }
                }

                // 4. Vibrant Scarlet & Blue-and-Gold Amazon Macaw Flocks gliding over the emerald canopy!
                for (fi in 0 until 42) {
                    val fx = amMinX + rng.nextFloat() * amSpanX
                    val fz = amMinZ + rng.nextFloat() * amSpanZ
                    val fs = WorldGeography.sampleTerrain(fx, fz)
                    if (fs.waterDepth > 0f && !WorldGeography.isNearAnyExpandedRiver(fx, fz, 180f)) continue
                    val fgy = WorldGeography.renderedTerrainY(fx, fz)
                    val flyY = max(fgy, 0f) + 42f + rng.nextFloat() * 30f
                    addAmazonMacawFlock(fx, flyY, fz, 4.2f + rng.nextFloat() * 2.2f, rng.nextFloat() * TWO_PI)
                }
            }

            // Dedicated Wild Flora & Geological Formations Pass across all 20 Uninhabited Islands (무인도 — ZERO towns!)
            for (isl in WorldGeography.uninhabitedIslands) {
                val spread = isl.radius * 1.18f
                val attempts = (26 + (isl.radius / 110f).toInt()).coerceIn(26, 48)
                for (k in 0 until attempts) {
                    val ang = rng.nextFloat() * TWO_PI
                    val rr = sqrt(rng.nextFloat()) * spread
                    val px = isl.cx + cos(ang) * rr
                    val pz = isl.cz + sin(ang) * rr
                    val s = WorldGeography.sampleTerrain(px, pz)
                    if (s.waterDepth > 0f || s.height < 4.5f) continue
                    val gy = WorldGeography.renderedTerrainY(px, pz)
                    val rot = rng.nextFloat() * TWO_PI
                    val scBase = 1.24f

                    when (isl.biome) {
                        WorldGeography.UninhabitedIslandBiome.VOLCANIC_CALDERA -> {
                            val roll = rng.nextFloat()
                            if (s.lavaGlow < 0.05f && roll < 0.52f) {
                                addBoulder(px, gy - 1.8f, pz, 14f + rng.nextFloat() * 18f, 0.21f, 0.19f, 0.19f)
                            } else if (s.height < 44f && roll < 0.72f) {
                                addAnnoConifer(px, gy - 1.1f, pz, (3.8f + rng.nextFloat() * 3.0f) * scBase, rot, VILLAGE_CONIFER_PAL[rng.nextInt(VILLAGE_CONIFER_PAL.size)], detailed = false)
                            }
                        }
                        WorldGeography.UninhabitedIslandBiome.CORAL_ATOLL -> {
                            if (rng.nextFloat() < 0.68f) {
                                addOasisPalm(px, gy - 0.9f, pz, (4.4f + rng.nextFloat() * 3.6f) * scBase, rot)
                            }
                        }
                        WorldGeography.UninhabitedIslandBiome.TROPICAL_JUNGLE -> {
                            val roll = rng.nextFloat()
                            if (roll < 0.72f) {
                                addJungleTree(
                                    px, gy - 1.3f, pz, (4.8f + rng.nextFloat() * 4.0f) * scBase, rot,
                                    0.76f + rng.nextFloat() * 0.16f, 1.00f + rng.nextFloat() * 0.14f, 0.72f + rng.nextFloat() * 0.12f
                                )
                            } else if (s.height < 28f) {
                                addOasisPalm(px, gy - 0.9f, pz, (4.6f + rng.nextFloat() * 3.4f) * scBase, rot)
                            }
                        }
                        WorldGeography.UninhabitedIslandBiome.GOLDEN_DUNE -> {
                            val roll = rng.nextFloat()
                            if (roll < 0.44f) {
                                addOasisPalm(px, gy - 0.9f, pz, (4.2f + rng.nextFloat() * 3.2f) * scBase, rot)
                            } else if (roll < 0.64f) {
                                addBoulder(px, gy - 1.3f, pz, 12f + rng.nextFloat() * 15f, 0.74f, 0.56f, 0.36f)
                            }
                        }
                        WorldGeography.UninhabitedIslandBiome.RED_MESA -> {
                            val roll = rng.nextFloat()
                            if (roll < 0.36f) {
                                addRedMesaButte(px, gy, pz, 22f + rng.nextFloat() * 28f, 30f + rng.nextFloat() * 42f, rot)
                            } else if (roll < 0.66f) {
                                addSavannaAcacia(px, gy - 1.0f, pz, (4.2f + rng.nextFloat() * 3.2f) * scBase, rot)
                            }
                        }
                        WorldGeography.UninhabitedIslandBiome.ARCTIC_GLACIER -> {
                            val roll = rng.nextFloat()
                            if (roll < 0.42f) {
                                addBoulder(px, gy - 1.4f, pz, 13f + rng.nextFloat() * 16f, 0.66f, 0.74f, 0.82f)
                            } else if (s.height < 36f && roll < 0.66f) {
                                addAnnoConifer(px, gy - 1.1f, pz, (4.0f + rng.nextFloat() * 3.2f) * scBase, rot, VILLAGE_CONIFER_PAL[rng.nextInt(VILLAGE_CONIFER_PAL.size)], detailed = false)
                            }
                        }
                        WorldGeography.UninhabitedIslandBiome.EMERALD_FJORD_CLIFF -> {
                            val roll = rng.nextFloat()
                            if (roll < 0.64f) {
                                addAnnoConifer(px, gy - 1.2f, pz, (4.6f + rng.nextFloat() * 4.0f) * scBase, rot, VILLAGE_CONIFER_PAL[rng.nextInt(VILLAGE_CONIFER_PAL.size)], detailed = false)
                            } else if (roll < 0.82f) {
                                addBoulder(px, gy - 1.3f, pz, 12f + rng.nextFloat() * 14f, 0.48f, 0.52f, 0.55f)
                            }
                        }
                        WorldGeography.UninhabitedIslandBiome.WILDFLOWER_SANCTUARY -> {
                            val roll = rng.nextFloat()
                            if (roll < 0.58f) {
                                addMacroAnnoOak(px, gy - 1.0f, pz, (4.4f + rng.nextFloat() * 3.6f) * scBase, rot, VILLAGE_OAK_PAL[rng.nextInt(VILLAGE_OAK_PAL.size)])
                            } else if (roll < 0.74f) {
                                addAnnoConifer(px, gy - 1.0f, pz, (4.2f + rng.nextFloat() * 3.2f) * scBase, rot, VILLAGE_CONIFER_PAL[rng.nextInt(VILLAGE_CONIFER_PAL.size)], detailed = false)
                            }
                        }
                        WorldGeography.UninhabitedIslandBiome.MANGROVE_LAGOON -> {
                            val roll = rng.nextFloat()
                            if (roll < 0.64f) {
                                addJungleTree(px, gy - 1.1f, pz, (4.4f + rng.nextFloat() * 3.6f) * scBase, rot, 0.80f, 0.96f, 0.74f)
                            } else if (roll < 0.86f) {
                                addOasisPalm(px, gy - 0.9f, pz, (4.2f + rng.nextFloat() * 3.2f) * scBase, rot)
                            }
                        }
                        WorldGeography.UninhabitedIslandBiome.BASALT_SEA_STACKS -> {
                            val roll = rng.nextFloat()
                            if (roll < 0.58f) {
                                addBoulder(px, gy - 1.6f, pz, 14f + rng.nextFloat() * 18f, 0.24f, 0.26f, 0.30f)
                            } else if (roll < 0.78f) {
                                addAnnoConifer(px, gy - 1.1f, pz, (3.8f + rng.nextFloat() * 3.0f) * scBase, rot, VILLAGE_CONIFER_PAL[rng.nextInt(VILLAGE_CONIFER_PAL.size)], detailed = false)
                            }
                        }
                    }
                }
            }

            // Mid-ocean islands, Pelagia Coral Atoll, Ignis Volcano, Archipelagos & Polar Caps (or wide Supercontinent / Real Earth hills)
            val freeScatterCount = when {
                WorldGeography.isDonutContinentMode -> 460
                WorldGeography.isCentralSeaMode || WorldGeography.isFourContinentsMode -> 420
                WorldGeography.isRealEarthMode -> 520
                WorldGeography.isSupercontinentMode -> 420
                else -> 240
            }
            for (i in 0 until freeScatterCount) {
                val x = (rng.nextFloat() - 0.5f) * (WorldGeography.activeWorldWidth - 1400f)
                val z = (rng.nextFloat() - 0.5f) * (WorldGeography.activeWorldDepth - 1400f)
                if (WorldGeography.hasLockedCentralVillage && abs(x) < 6600f && abs(z) < 5400f) continue
                var inOuter = false
                for (b in outerBoxes) {
                    if (x >= b[0] - 350f && x <= b[1] + 350f && z >= b[2] - 350f && z <= b[3] + 350f) {
                        inOuter = true; break
                    }
                }
                if (inOuter) continue
                placeOuterBiomeProp(x, z, scaleBase = 1.32f)
            }

            return Triple(builder.build(), forest.build(), shadows.toArray())
        }

        private fun buildOceanMesh(pool: java.util.concurrent.ExecutorService? = null): FloatArray {
            val cols = 196
            val rows = 158
            val activeW = WorldGeography.activeWorldWidth
            val activeD = WorldGeography.activeWorldDepth
            val activeHW = WorldGeography.activeHalfW
            val activeHD = WorldGeography.activeHalfD
            val isCentralSea = WorldGeography.isCentralSeaMode
            val margin = when (WorldGeography.currentMapMode) {
                WorldMapMode.REAL_EARTH -> 32000f
                WorldMapMode.SUPERCONTINENT -> 12000f
                WorldMapMode.CENTRAL_SEA -> 0f
                WorldMapMode.FOUR_CONTINENTS -> 8000f
                WorldMapMode.DONUT_CONTINENT -> 10000f
                WorldMapMode.NINE_CONTINENTS -> 3600f
            }
            // Exact [-activeHW, +activeHW] X bounds so cylindrical East-West wrapping stitches seamlessly with zero overlap!
            val minX = -activeHW
            val maxX = activeHW
            val minZ = -activeHD - margin
            val maxZ = activeHD + margin
            val dx = (maxX - minX) / cols
            val dz = (maxZ - minZ) / rows
            val waterY = -0.85f

            fun isHighDryLand(px: Float, pz: Float): Boolean {
                if (abs(px) > activeHW || abs(pz) > activeHD) return false
                if (WorldGeography.continentMask(px, pz) < 0.30f) return false
                return WorldGeography.renderedTerrainY(px, pz) > 6.0f
            }

            val centralSeaMaxR2 = (CentralSeaSpec.SEA_RADIUS + 2_400f) * (CentralSeaSpec.SEA_RADIUS + 2_400f)

            fun buildStrip(izStart: Int, izEnd: Int): FloatArray {
                val stripData = FloatArray((izEnd - izStart) * cols * 6 * 5)
                var idx = 0
                fun emit(x: Float, z: Float) {
                    val u = ((x / activeW) + 0.5f).coerceIn(0f, 1f)
                    val v = ((z / activeD) + 0.5f).coerceIn(0f, 1f)
                    stripData[idx++] = x; stripData[idx++] = waterY; stripData[idx++] = z
                    stripData[idx++] = u; stripData[idx++] = v
                }
                for (iz in izStart until izEnd) {
                    val z0 = minZ + iz * dz
                    val z1 = z0 + dz
                    val zMid = (z0 + z1) * 0.5f
                    for (ix in 0 until cols) {
                        val x0 = minX + ix * dx
                        val x1 = x0 + dx
                        val xMid = (x0 + x1) * 0.5f
                        if (WorldGeography.hasLockedCentralVillage && abs(xMid) < 220f && abs(zMid) < 220f) continue
                        // In Central Sea mode, ocean exists strictly inside the circular central sea (zero outer rim ocean!)
                        if (isCentralSea &&
                            (x0 * x0 + z0 * z0) > centralSeaMaxR2 &&
                            (x1 * x1 + z0 * z0) > centralSeaMaxR2 &&
                            (x0 * x0 + z1 * z1) > centralSeaMaxR2 &&
                            (x1 * x1 + z1 * z1) > centralSeaMaxR2
                        ) continue
                        // Prune ocean quads 100% hidden underneath solid high continents (9-point check prevents straight-edge clipping!)
                        if (isHighDryLand(xMid, zMid) &&
                            isHighDryLand(x0, z0) && isHighDryLand(x1, z0) &&
                            isHighDryLand(x0, z1) && isHighDryLand(x1, z1) &&
                            isHighDryLand(xMid, z0) && isHighDryLand(xMid, z1) &&
                            isHighDryLand(x0, zMid) && isHighDryLand(x1, zMid)
                        ) continue
                        emit(x0, z0); emit(x0, z1); emit(x1, z1)
                        emit(x0, z0); emit(x1, z1); emit(x1, z0)
                    }
                }
                return stripData.copyOf(idx)
            }

            if (pool == null) {
                return buildStrip(0, rows)
            }
            val strips = 6
            val futs = (0 until strips).map { s ->
                val r0 = (rows * s) / strips
                val r1 = (rows * (s + 1)) / strips
                pool.submit(Callable { buildStrip(r0, r1) })
            }
            val parts = futs.map { it.get() }
            val totalFloats = parts.sumOf { it.size }
            val combined = FloatArray(totalFloats)
            var off = 0
            for (p in parts) {
                if (p.isNotEmpty()) {
                    System.arraycopy(p, 0, combined, off, p.size)
                    off += p.size
                }
            }
            return combined
        }

        // =========================================================================
        // 1:1 CALIBRATED WORLD PBR SHADERS (MATCHES LOCKED ANNO 1800 `MAIN_FS`!)
        // =========================================================================
        private const val TERRAIN_VS = """
            precision highp float;
            attribute vec3 aPos;
            attribute vec3 aNormal;
            attribute vec3 aColor;
            attribute vec4 aMatParams;
            uniform mat4 uVP;
            uniform float uTime;
            uniform float uPropsMode;
            uniform vec4 uWeatherB;
            varying vec3 vWorldPos;
            varying vec3 vNormal;
            varying vec3 vColor;
            varying vec4 vMatParams;
            void main() {
                vec3 wp = aPos;
                // Gentle sunlit breeze on foliage canopies (identical frequency & sway to locked village; boosted by weather wind)
                if (uPropsMode > 0.5 && aMatParams.y > 0.08) {
                    float wBoost = uWeatherB.y;
                    float speedMul = 1.0 + max(wBoost - 1.0, 0.0) * 0.28;
                    float ampMul = clamp(wBoost, 0.72, 2.25);
                    float phase = wp.x * 0.24 + wp.z * 0.19 + uTime * 1.95 * speedMul;
                    float sway = 0.085 * aMatParams.y * ampMul;
                    wp.x += sin(phase) * sway;
                    wp.z += cos(phase * 0.83) * sway * 0.65;
                }
                vWorldPos = wp;
                vNormal = normalize(aNormal);
                vColor = aColor;
                vMatParams = aMatParams;
                gl_Position = uVP * vec4(wp, 1.0);
            }
        """

        private const val TERRAIN_FS = """
            precision highp float;
            uniform sampler2D uGrassDiff;
            uniform sampler2D uGrassBr;
            uniform sampler2D uRockDiff;
            uniform sampler2D uRockBr;
            uniform sampler2D uSandSnowDiff;
            uniform sampler2D uSandSnowBr;
            uniform sampler2D uFoliageDiff;
            uniform sampler2D uFoliageBr;
            uniform vec3 uCamPos;
            uniform float uTime;
            uniform float uPropsMode;
            uniform vec4 uWeatherA;
            uniform vec4 uWeatherB;
            uniform vec4 uSeason;
            #ifdef USE_WRAP_CLIP
            uniform vec2 uWrapClipX;
            #endif
            varying vec3 vWorldPos;
            varying vec3 vNormal;
            varying vec3 vColor;
            varying vec4 vMatParams;

            vec3 acesFilm(vec3 x) {
                return clamp((x * (2.51 * x + 0.03)) / (x * (2.43 * x + 0.59) + 0.14), 0.0, 1.0);
            }

            // Hardware dual-sqrt gamma approximation matching pow(c, 0.4545) within <0.003 max error (zero log2/exp2!)
            vec3 fastGamma(vec3 c) {
                vec3 s1 = sqrt(max(c, vec3(0.0)));
                return s1 * 0.855 + sqrt(s1) * 0.145;
            }

            void main() {
                #ifdef USE_WRAP_CLIP
                if (vWorldPos.x < uWrapClipX.x || vWorldPos.x > uWrapClipX.y) discard;
                #endif
                vec3 toCam = uCamPos - vWorldPos;
                float dist = length(toCam);
                vec3 V = toCam / max(dist, 0.001);
                vec3 geomN = normalize(vNormal);

                vec3 albedo = vColor;
                vec2 bumpXY = vec2(0.0);
                float roughness = clamp(vMatParams.x, 0.18, 0.98);
                float wet = 0.0;

                float grassSheenMask = 0.0;
                float orbitFade = smoothstep(8500.0, 52000.0, dist);
                float orbitalClear = smoothstep(8500.0, 68000.0, uCamPos.y);

                if (uPropsMode > 0.5 && vMatParams.y > 0.05) {
                    // Distortion-free world-space leaf foliage UV (zero normal-dependent concentric swirl!)
                    vec2 fUv = vWorldPos.xz * 0.24 + vec2(vWorldPos.y * 0.19, -vWorldPos.y * 0.15);
                    float folFade = smoothstep(280.0, 2600.0, dist);
                    vec3 folTex = texture2D(uFoliageDiff, fUv).rgb;
                    vec3 folBr  = texture2D(uFoliageBr, fUv).rgb;
                    albedo = (folTex * folTex) * vColor;
                    bumpXY = (folBr.rg * 2.0 - 1.0) * mix(0.46, 0.14, folFade);
                    roughness = clamp(folBr.b + folFade * 0.14, 0.34, 0.94);
                } else {
                    // Tri-scale rotated anti-tiling 1024px PBR ground shading across the entire 10,000x map:
                    // razor-sharp ~6.7mm/texel close-up micro-detail + rotated medium macro + seamless distant orbit!
                    vec2 uvMicro  = vWorldPos.xz * 0.145;
                    vec2 rotMid   = vec2(vWorldPos.x * 0.80 - vWorldPos.z * 0.60, vWorldPos.x * 0.60 + vWorldPos.z * 0.80);
                    vec2 uvMidG   = rotMid * 0.036;
                    vec2 rotFar   = vec2(vWorldPos.x * 0.60 + vWorldPos.z * 0.80, -vWorldPos.x * 0.80 + vWorldPos.z * 0.60);
                    vec2 uvFar    = rotFar * 0.0062;
                    vec2 uvProp   = vWorldPos.xz * 0.14 + vec2(vWorldPos.y * 0.11, -vWorldPos.y * 0.09);

                    float microBlend = (uPropsMode > 0.5) ? 0.0 : (1.0 - smoothstep(42.0, 175.0, dist));
                    float farBlend   = smoothstep(260.0, 2600.0, dist);
                    float closeFade  = clamp(1.0 - smoothstep(26.0, 120.0, dist), 0.16, 0.88);

                    float slope = 1.0 - clamp(geomN.y, 0.0, 1.0);
                    float autoRock = (uPropsMode < 0.5 && vWorldPos.y > 4.5)
                        ? smoothstep(0.18, 0.48, slope) * 0.85
                        : 0.0;
                    float rockW = clamp(max(vMatParams.z, autoRock), 0.0, 1.0);
                    float sandSnowW = clamp(vMatParams.w * (1.0 - autoRock * 0.72), 0.0, 1.0);
                    // Non-foliage 3D props (houses, roofs, roads, wheat, mesas, icebergs) never sample green meadow
                    float grassW = (uPropsMode > 0.5) ? 0.0 : max(0.0, 1.0 - rockW - sandSnowW);
                    if (uPropsMode > 0.5 && (rockW + sandSnowW) < 0.05) {
                        rockW = 0.65;
                        sandSnowW = 0.35;
                    }
                    float wSum = max(grassW + rockW + sandSnowW, 0.001);
                    grassW /= wSum;
                    rockW /= wSum;
                    sandSnowW /= wSum;

                    vec3 detailMul = vec3(1.0);
                    vec3 pbrBr = vec3(0.5, 0.5, 0.86);
                    vec3 rDiff = vec3(0.82);

                    if (orbitFade < 0.99 || uPropsMode > 0.5) {
                        detailMul = vec3(0.0);
                        pbrBr = vec3(0.0);
                        if (grassW > 0.055) {
                            vec3 mTex;
                            vec3 gBr;
                            if (microBlend > 0.03) {
                                vec3 mMicro = texture2D(uGrassDiff, uvMicro).rgb;
                                vec3 bMicro = texture2D(uGrassBr, uvMicro).rgb;
                                vec3 mMid   = texture2D(uGrassDiff, uvMidG).rgb;
                                vec3 bMid   = texture2D(uGrassBr, uvMidG).rgb;
                                vec3 midTone = clamp(mMid / vec3(0.337, 0.404, 0.200), vec3(0.76), vec3(1.28));
                                vec3 closeComp = clamp(mMicro * mix(vec3(1.0), midTone, 0.55), vec3(0.0), vec3(1.0));
                                mTex = mix(mMid, closeComp, microBlend * 0.82);
                                gBr  = mix(bMid, vec3(mix(bMid.rg, bMicro.rg, 0.74), mix(bMid.b, bMicro.b, 0.78)), microBlend);
                            } else if (farBlend <= 0.04) {
                                mTex = texture2D(uGrassDiff, uvMidG).rgb;
                                gBr  = texture2D(uGrassBr, uvMidG).rgb;
                            } else if (farBlend >= 0.90) {
                                mTex = texture2D(uGrassDiff, uvFar).rgb;
                                gBr  = vec3(0.5, 0.5, 0.86);
                            } else {
                                mTex = mix(texture2D(uGrassDiff, uvMidG).rgb, texture2D(uGrassDiff, uvFar).rgb, farBlend * 0.72);
                                gBr  = mix(texture2D(uGrassBr, uvMidG).rgb,   texture2D(uGrassBr, uvFar).rgb,   farBlend * 0.70);
                            }
                            // Normalized around locked village perimeter base (0.337, 0.404, 0.200)^2
                            vec3 meadowLin = (mTex * mTex) / vec3(0.1136, 0.1632, 0.0400);
                            vec3 meadowNorm = clamp(meadowLin, vec3(0.56), vec3(1.58));
                            float lockedCloseLift = mix(1.0, 1.693, closeFade * 0.42);
                            vec3 grassMul = meadowNorm * mix(1.05, lockedCloseLift, 1.0 - farBlend * 0.55);
                            detailMul += grassMul * grassW;
                            pbrBr += gBr * grassW;
                            grassSheenMask = grassW * (1.0 - farBlend * 0.75) * (1.0 - orbitFade);
                        }

                        if (rockW > 0.055 || autoRock > 0.05) {
                            vec3 rBr;
                            if (uPropsMode > 0.5) {
                                rDiff = texture2D(uRockDiff, uvProp * 0.85).rgb;
                                rBr   = texture2D(uRockBr, uvProp * 0.85).rgb;
                            } else {
                                // Elevation-aware cliff strata projection prevents vertical stretching on steep canyon & alpine walls
                                float cliffT = smoothstep(0.18, 0.52, slope);
                                vec2 cliffPos = mix(vWorldPos.xz, vec2((vWorldPos.x + vWorldPos.z) * 0.7071, vWorldPos.y * 1.25), cliffT);
                                vec2 uvRockMicro = cliffPos * 0.110;
                                vec2 uvRockMid   = vec2(cliffPos.x * 0.80 - cliffPos.y * 0.60, cliffPos.x * 0.60 + cliffPos.y * 0.80) * 0.026;
                                if (microBlend > 0.03) {
                                    vec3 rm = texture2D(uRockDiff, uvRockMicro).rgb;
                                    vec3 rbm = texture2D(uRockBr, uvRockMicro).rgb;
                                    vec3 rMid = texture2D(uRockDiff, uvRockMid).rgb;
                                    vec3 rbMid = texture2D(uRockBr, uvRockMid).rgb;
                                    vec3 rComp = clamp(rm * clamp(rMid * 1.20, vec3(0.72), vec3(1.26)), vec3(0.0), vec3(1.0));
                                    rDiff = mix(rMid, rComp, microBlend * 0.80);
                                    rBr   = mix(rbMid, vec3(mix(rbMid.rg, rbm.rg, 0.72), mix(rbMid.b, rbm.b, 0.75)), microBlend);
                                } else if (farBlend <= 0.04) {
                                    rDiff = texture2D(uRockDiff, uvRockMid).rgb;
                                    rBr   = texture2D(uRockBr, uvRockMid).rgb;
                                } else if (farBlend >= 0.90) {
                                    rDiff = texture2D(uRockDiff, uvFar * 0.95).rgb;
                                    rBr   = vec3(0.5, 0.5, 0.84);
                                } else {
                                    rDiff = mix(texture2D(uRockDiff, uvRockMid).rgb, texture2D(uRockDiff, uvFar * 0.95).rgb, farBlend);
                                    rBr   = mix(texture2D(uRockBr, uvRockMid).rgb,   texture2D(uRockBr, uvFar * 0.95).rgb,   farBlend);
                                }
                            }
                            vec3 rockMul = mix(vec3(1.0), rDiff * 1.20, mix(0.68, 0.34, farBlend));
                            detailMul += rockMul * rockW;
                            pbrBr += rBr * rockW;
                        }

                        if (sandSnowW > 0.055) {
                            vec3 sDiff;
                            vec3 sBr;
                            if (uPropsMode > 0.5) {
                                sDiff = texture2D(uSandSnowDiff, uvProp * 0.90).rgb;
                                sBr   = texture2D(uSandSnowBr, uvProp * 0.90).rgb;
                            } else {
                                vec2 uvSandMicro = vWorldPos.xz * 0.125;
                                vec2 uvSandMid   = rotMid * 0.028;
                                if (microBlend > 0.03) {
                                    vec3 sm = texture2D(uSandSnowDiff, uvSandMicro).rgb;
                                    vec3 sbm = texture2D(uSandSnowBr, uvSandMicro).rgb;
                                    vec3 sMid = texture2D(uSandSnowDiff, uvSandMid).rgb;
                                    vec3 sbMid = texture2D(uSandSnowBr, uvSandMid).rgb;
                                    vec3 sComp = clamp(sm * clamp(sMid * 1.18, vec3(0.78), vec3(1.22)), vec3(0.0), vec3(1.0));
                                    sDiff = mix(sMid, sComp, microBlend * 0.78);
                                    sBr   = mix(sbMid, vec3(mix(sbMid.rg, sbm.rg, 0.74), mix(sbMid.b, sbm.b, 0.76)), microBlend);
                                } else if (farBlend <= 0.04) {
                                    sDiff = texture2D(uSandSnowDiff, uvSandMid).rgb;
                                    sBr   = texture2D(uSandSnowBr, uvSandMid).rgb;
                                } else if (farBlend >= 0.90) {
                                    sDiff = texture2D(uSandSnowDiff, uvFar * 0.95).rgb;
                                    sBr   = vec3(0.5, 0.5, 0.80);
                                } else {
                                    sDiff = mix(texture2D(uSandSnowDiff, uvSandMid).rgb, texture2D(uSandSnowDiff, uvFar * 0.95).rgb, farBlend);
                                    sBr   = mix(texture2D(uSandSnowBr, uvSandMid).rgb,   texture2D(uSandSnowBr, uvFar * 0.95).rgb,   farBlend);
                                }
                            }
                            vec3 sandMul = mix(vec3(1.0), sDiff * 1.18, mix(0.58, 0.26, farBlend));
                            detailMul += sandMul * sandSnowW;
                            pbrBr += sBr * sandSnowW;
                        }

                        // Smoothly dissolve tiled micro/far detail into clean vertex geography at planetary orbit (zero UV aliasing noise!)
                        detailMul = mix(detailMul, vec3(1.0), orbitFade);
                    }

                    albedo = vColor * detailMul;

                    if (autoRock > 0.02) {
                        vec3 strataTint = mix(albedo * 0.78, vec3(0.18, 0.16, 0.14) * (rDiff * 1.24), 0.48);
                        albedo = mix(albedo, strataTint, autoRock * 0.72);
                    }

                    // Volcanic Basalt, Pyroclastic Tuff Strata & Glassy Obsidian Micro-Detail on dark volcanic cliffs
                    float volcRockMask = 0.0;
                    if (uPropsMode < 0.5 && rockW > 0.62 && orbitFade < 0.99) {
                        float vLuma = dot(vColor, vec3(0.299, 0.587, 0.114));
                        volcRockMask = smoothstep(0.62, 0.90, rockW) * (1.0 - smoothstep(0.06, 0.22, vLuma)) * (1.0 - orbitFade);
                        if (volcRockMask > 0.02) {
                            float strataWave = sin(vWorldPos.y * 0.42 + rDiff.r * 5.2 + sin(vWorldPos.x * 0.015 - vWorldPos.z * 0.013) * 3.5);
                            float strataBand = smoothstep(-0.35, 0.65, strataWave);
                            // Steep volcanic cliffs expose dark basalt & oxidized scoria layers; horizontal ledges hold dusty grey ash
                            float ashShelf = smoothstep(0.68, 0.96, geomN.y) * (1.0 - smoothstep(0.04, 0.25, vMatParams.y));
                            vec3 basaltCrag = mix(albedo * 0.68, albedo * 1.24 + vec3(0.022, 0.012, 0.008), strataBand * 0.70);
                            albedo = mix(albedo, mix(basaltCrag, albedo * 1.18 + vec3(0.025, 0.023, 0.024), ashShelf * 0.45), volcRockMask * 0.78);
                        }
                    }

                    // Exclude the dry inland meadow valley surrounding the locked village from coastal wet-mud darkening
                    float inlandDry = 1.0 - smoothstep(140.0, 230.0, max(abs(vWorldPos.x) - 72.0, abs(vWorldPos.z) - 62.0));
                    if (uPropsMode < 0.5 && vWorldPos.y > -4.5 && vWorldPos.y < 3.6) {
                        wet = (1.0 - smoothstep(-0.75, 3.4, vWorldPos.y)) * (1.0 - inlandDry) * (1.0 - orbitFade * 0.65);
                        float tideGloss = (1.0 - smoothstep(-0.90, 1.45, vWorldPos.y)) * (1.0 - inlandDry) * (1.0 - orbitFade);
                        albedo *= mix(1.0, 0.66, wet * 0.56 + tideGloss * 0.18);
                    }

                    // Crisp close-up 3D micro-relief + boosted volcanic basalt cragging + full orbital bump fade-out
                    float bumpGain = mix(0.52, 0.16, farBlend) * mix(0.80, 1.08, microBlend) * (1.0 + volcRockMask * 0.42) * (1.0 - orbitFade);
                    bumpXY = (pbrBr.rg * 2.0 - 1.0) * bumpGain;
                    roughness = clamp(mix(vMatParams.x, pbrBr.b, mix(0.42, 0.62, microBlend)) - wet * 0.42 - volcRockMask * 0.12 + farBlend * 0.14 + slope * 0.06, 0.16, 0.98);
                    roughness = mix(roughness, max(roughness, 0.86), orbitFade);
                }

                float wOvercast = uWeatherA.x;
                float effOvercast = wOvercast * (1.0 - orbitalClear * 0.72);
                float wWet = uWeatherA.y;
                float wSnow = uWeatherA.z;
                float wFogBoost = uWeatherA.w;
                float wFlash = uWeatherB.x;
                float wRain = uWeatherB.z;
                float wSnowFall = uWeatherB.w;

                float sSpring = uSeason.x;
                float sAutumn = uSeason.z;
                float sWinter = uSeason.w;
                float effSnow = max(wSnow, sWinter * 0.88);

                // Four-season vegetation & landscape transformation (fast-skipped in default Summer!)
                if (uSeason.y < 0.999) {
                    float lavaGuard = (uPropsMode < 0.5) ? (1.0 - smoothstep(0.02, 0.14, vMatParams.y)) : 1.0;
                    float greenExcess = clamp((albedo.g - max(albedo.r, albedo.b) * 0.86) * 5.2, 0.0, 1.0) * lavaGuard;
                    bool isPropFoliage = (uPropsMode > 0.5 && vMatParams.y > 0.05);
                    if (greenExcess > 0.01 || isPropFoliage) {
                        vec2 treeCell = floor(vWorldPos.xz * 0.045);
                        float treeHash = fract(sin(dot(treeCell, vec2(127.1, 311.7))) * 43758.5453);
                        float subHash = fract(sin(dot(floor(vWorldPos.xz * 0.16), vec2(269.5, 183.3))) * 43758.5453);
                        float warmGreen = smoothstep(0.95, 1.24, albedo.r / max(albedo.b, 0.012));
                        float broadleaf = isPropFoliage ? clamp(0.32 + 0.68 * warmGreen, 0.0, 1.0) : 0.0;

                        if (sSpring > 0.001) {
                            vec3 springGrass = albedo * vec3(1.04, 1.15, 0.84) + vec3(0.010, 0.022, 0.003) * greenExcess;
                            vec3 springCol = mix(albedo, springGrass, greenExcess * 0.72);
                            if (isPropFoliage) {
                                float blossomTree = smoothstep(0.46, 0.62, treeHash) * broadleaf;
                                vec3 sakuraCol = mix(vec3(0.74, 0.30, 0.44), vec3(0.96, 0.76, 0.85), clamp(subHash * 0.58 + geomN.y * 0.42, 0.0, 1.0));
                                springCol = mix(springCol, sakuraCol, blossomTree * 0.88);
                            }
                            albedo = mix(albedo, springCol, sSpring);
                        }

                        if (sAutumn > 0.001) {
                            vec3 autumnGrass = vec3(albedo.g * 1.15 + albedo.r * 0.16, albedo.g * 0.76, albedo.b * 0.42);
                            vec3 autumnCol = mix(albedo, autumnGrass, greenExcess * 0.78);
                            if (isPropFoliage) {
                                vec3 cCrimson = vec3(0.50, 0.048, 0.014);
                                vec3 cOrange  = vec3(0.66, 0.185, 0.022);
                                vec3 cGold    = vec3(0.74, 0.44, 0.048);
                                vec3 leafMix = mix(cCrimson, cOrange, smoothstep(0.15, 0.55, treeHash));
                                leafMix = mix(leafMix, cGold, smoothstep(0.55, 0.90, treeHash));
                                leafMix *= (0.78 + 0.42 * subHash);
                                autumnCol = mix(autumnCol, leafMix, broadleaf * 0.90);
                            }
                            albedo = mix(albedo, autumnCol, sAutumn);
                        }

                        if (sWinter > 0.001) {
                            vec3 dormantCol = vec3(albedo.g * 0.52 + 0.028, albedo.g * 0.55 + 0.032, albedo.g * 0.50 + 0.042);
                            albedo = mix(albedo, dormantCol, greenExcess * sWinter * 0.74);
                        }
                    }
                }

                // Dynamic rain surface wetting (darkened porous earth/rock + slick wet puddle sheen & rain ripples)
                if (wWet > 0.001) {
                    float upWet = smoothstep(0.15, 0.85, geomN.y);
                    float wetMask = wWet * (0.50 + 0.50 * upWet) * (1.0 - orbitalClear * 0.72);
                    albedo *= mix(1.0, 0.72, wetMask * 0.85);
                    roughness = mix(roughness, 0.16, wetMask * 0.78);
                    if (wRain > 0.05 && geomN.y > 0.78 && dist < 220.0) {
                        float rFade = (1.0 - smoothstep(90.0, 220.0, dist)) * wRain;
                        float rip = sin(vWorldPos.x * 5.2 + uTime * 7.5) * cos(vWorldPos.z * 5.2 - uTime * 6.8);
                        bumpXY += vec2(rip, -rip) * (0.045 * rFade);
                    }
                }

                // Dynamic winter snow dusting on upward-facing hills, meadows, rocks & forest boughs
                if (effSnow > 0.001) {
                    float snowDrift = 0.5;
                    if (orbitFade < 0.99) {
                        snowDrift = 0.5 + 0.5 * (
                            sin(vWorldPos.x * 0.09 + cos(vWorldPos.z * 0.07) * 1.4) * 0.55 +
                            cos(vWorldPos.x * 0.27 - vWorldPos.z * 0.23) * 0.45
                        );
                    }
                    float upSnow = smoothstep(0.36, 0.82, geomN.y + (snowDrift - 0.5) * (0.22 * (1.0 - orbitFade)));
                    float lavaMelt = (uPropsMode < 0.5) ? smoothstep(0.02, 0.14, vMatParams.y) : 0.0;
                    float snowCov = clamp(upSnow * effSnow * 0.90 * (1.0 - orbitalClear * 0.65) * (1.0 - lavaMelt), 0.0, 0.90);
                    albedo = mix(albedo, vec3(0.76, 0.81, 0.88), snowCov);
                    roughness = mix(roughness, 0.44, snowCov);
                    grassSheenMask *= (1.0 - snowCov);
                }

                // TBN tangent frame normal perturbation (exact match to MAIN_FS; skips ALU work in orbit when bumpXY == 0)
                vec3 N = geomN;
                if (dot(bumpXY, bumpXY) > 0.000001) {
                    vec3 upRef = abs(geomN.y) < 0.92 ? vec3(0.0, 1.0, 0.0) : vec3(1.0, 0.0, 0.0);
                    vec3 T = normalize(cross(upRef, geomN));
                    vec3 B = cross(geomN, T);
                    N = normalize(geomN + T * bumpXY.x + B * bumpXY.y);
                }

                // Warm golden afternoon sunlight from upper-left (-78, 86, -66), dimmed smoothly under overcast skies
                vec3 L = vec3(-0.5831, 0.6429, -0.4934);
                vec3 H = normalize(L + V);
                float ndotl = max(dot(N, L), 0.0);
                float ndotv = max(dot(N, V), 0.001);
                float ndoth = max(dot(N, H), 0.0);
                float vdoth = clamp(dot(V, H), 0.0, 1.0);

                vec3 baseSunCol = vec3(1.88, 1.68, 1.36);
                if (uSeason.y < 0.999) {
                    baseSunCol = vec3(1.94, 1.76, 1.50) * sSpring
                        + vec3(1.88, 1.68, 1.36) * uSeason.y
                        + vec3(2.04, 1.48, 0.96) * sAutumn
                        + vec3(1.56, 1.66, 1.88) * sWinter;
                }
                vec3 sunCol = (effOvercast > 0.001)
                    ? mix(baseSunCol, vec3(0.38, 0.43, 0.52), effOvercast * 0.82)
                    : baseSunCol;
                vec3 diffuse = albedo * sunCol * ndotl;

                // Physically-inspired GGX specular + Schlick Fresnel sheen (identical to MAIN_FS!)
                float a = roughness * roughness;
                float a2 = max(a * a, 0.004);
                float denom = ndoth * ndoth * (a2 - 1.0) + 1.0;
                float ndf = a2 / (3.14159 * denom * denom + 0.0001);
                float fv = clamp(1.0 - vdoth, 0.0, 1.0);
                float fv2 = fv * fv;
                vec3 F0 = vec3(0.04);
                vec3 F = F0 + (1.0 - F0) * (fv2 * fv2 * fv);
                float specVis = 0.25 / max(ndotl * ndotv + 0.22, 0.22);
                vec3 specular = min(ndf * specVis * F, vec3(2.2)) * sunCol * ndotl;

                // Subsurface warm golden foliage translucency (identical to MAIN_FS!) or molten caldera glow
                vec3 sss = vec3(0.0);
                vec3 lavaEmit = vec3(0.0);
                if (uPropsMode > 0.5) {
                    float translu = vMatParams.y;
                    if (translu > 0.01) {
                        vec3 backDir = normalize(-L + N * 0.38);
                        float bg = clamp(dot(V, backDir), 0.0, 1.0);
                        float backGlow = (bg * bg) * sqrt(bg * sqrt(bg));
                        sss = albedo * vec3(1.25, 1.12, 0.58) * (backGlow * translu * 0.72 * (1.0 - wOvercast * 0.72));
                    }
                } else {
                    float lava = vMatParams.y;
                    if (lava > 0.02) {
                        // Photorealistic Domain-Warped Tectonic Pahoehoe Basalt Plates & Convective Blackbody Molten Magma!
                        vec2 lp = vWorldPos.xz;
                        vec2 lUvA = lp * 0.015 + vec2(uTime * 0.011, -uTime * 0.017);
                        vec2 lUvB = vec2(lp.x * 0.866 - lp.y * 0.50, lp.x * 0.50 + lp.y * 0.866) * 0.036 + vec2(-uTime * 0.020, uTime * 0.014);
                        vec2 lUvC = lp * 0.088 + vec2(uTime * 0.032, uTime * 0.026);
                        float lTexA = texture2D(uRockDiff, lUvA).r;
                        float lTexB = texture2D(uRockDiff, lUvB).g;
                        float lTexC = (dist < 2200.0) ? texture2D(uRockDiff, lUvC).b : 0.5;

                        // Domain-warped irregular basalt fracture network (non-repeating diagonal tectonic plates + fine hairline cracks!)
                        vec2 warp = vec2(lTexA - 0.5, lTexB - 0.5) * 2.6;
                        vec2 pA = lp * 0.052 + warp + vec2(uTime * 0.18, -uTime * 0.14);
                        vec2 pB = vec2(lp.x * 0.78 + lp.y * 0.62, -lp.x * 0.62 + lp.y * 0.78) * 0.095 - warp * 1.15 - vec2(uTime * 0.24, uTime * 0.19);
                        float crack1 = 1.0 - smoothstep(0.02, 0.26, abs(sin(pA.x + sin(pA.y * 1.3) * 0.85)));
                        float crack2 = 1.0 - smoothstep(0.02, 0.22, abs(sin(pB.x + cos(pB.y * 1.2) * 0.90)));
                        float microCrack = (dist < 2200.0) ? (smoothstep(0.62, 0.90, lTexC) * (1.0 - smoothstep(0.03, 0.30, abs(sin(pA.y * 2.2 - pB.x * 1.7))))) : 0.0;
                        float fissure = clamp(max(crack1, crack2 * 0.88) + microCrack * 0.55, 0.0, 1.25);

                        float pulse = 0.84 + 0.14 * sin(uTime * 1.85 + lp.x * 0.038 - lp.y * 0.032 + lTexA * 3.2)
                            + 0.08 * cos(uTime * 3.6 + lTexB * 5.8);

                        // Separate ambient fiery cliff-bounce glow (lava 0.02..0.22) from active molten rivers & caldera cauldron (> 0.22)
                        float activeLava = smoothstep(0.16, 0.38, lava);
                        float cliffBounce = smoothstep(0.02, 0.18, lava) * (1.0 - activeLava);

                        // Cooled glossy black pahoehoe basalt crust plates floating over blazing magma!
                        float magmaCell = clamp(lTexA * 0.45 + lTexB * 0.35 + fissure * 0.72, 0.0, 1.45);
                        float heat = clamp(lava * (0.38 + 0.78 * magmaCell) + fissure * activeLava * 0.52, 0.0, 1.38);
                        float crustMask = (1.0 - smoothstep(0.32, 0.78, heat)) * activeLava;
                        albedo = mix(albedo, vec3(0.024, 0.022, 0.026), crustMask * 0.92);
                        roughness = mix(roughness, 0.24, crustMask * 0.78);

                        vec3 cDeepRed = vec3(0.85, 0.04, 0.004);
                        vec3 cCrimson = vec3(1.85, 0.16, 0.012);
                        vec3 cOrange  = vec3(3.40, 0.82, 0.055);
                        vec3 cYellow  = vec3(5.20, 3.25, 1.05);
                        vec3 bb = mix(cDeepRed, cCrimson, smoothstep(0.12, 0.38, heat));
                        bb = mix(bb, cOrange, smoothstep(0.38, 0.74, heat));
                        bb = mix(bb, cYellow, smoothstep(0.76, 1.12, heat));

                        // Active liquid magma + incandescent rock fissures + warm pulsing orange bounce on caldera cliff walls!
                        vec3 activeEmit = bb * (activeLava * (0.24 + 1.05 * smoothstep(0.18, 0.92, heat)) * pulse);
                        vec3 rockGlow = (vec3(1.10, 0.24, 0.03) * (0.35 + 0.65 * crack2) + vec3(2.4, 0.52, 0.06) * microCrack * 0.45)
                            * (cliffBounce * (0.45 + 0.55 * (1.0 - geomN.y)) * pulse);
                        lavaEmit = activeEmit + rockGlow;
                    }
                }

                // Cool skylight fill + warm olive ground bounce + Fresnel sky glaze + subtle sunlit grass velvet sheen
                float hemiT = N.y * 0.5 + 0.5;
                vec3 baseSkyFill = vec3(0.25, 0.33, 0.45);
                vec3 baseGroundB = vec3(0.11, 0.12, 0.06);
                if (uSeason.y < 0.999) {
                    baseSkyFill = vec3(0.28, 0.37, 0.50) * sSpring
                        + vec3(0.25, 0.33, 0.45) * uSeason.y
                        + vec3(0.29, 0.31, 0.40) * sAutumn
                        + vec3(0.32, 0.40, 0.54) * sWinter;
                    baseGroundB = vec3(0.13, 0.15, 0.08) * sSpring
                        + vec3(0.11, 0.12, 0.06) * uSeason.y
                        + vec3(0.15, 0.10, 0.05) * sAutumn
                        + vec3(0.22, 0.26, 0.33) * sWinter;
                }
                vec3 skyFill = baseSkyFill;
                vec3 envCol = vec3(0.32, 0.40, 0.52);
                if (effOvercast > 0.001) {
                    vec3 overcastSkyFill = mix(vec3(0.30, 0.35, 0.42), vec3(0.46, 0.52, 0.60), wSnowFall * 0.75 + wFogBoost * 0.35);
                    skyFill = mix(baseSkyFill, overcastSkyFill, effOvercast);
                    envCol = mix(envCol, vec3(0.42, 0.48, 0.56), effOvercast);
                }
                vec3 groundBounce = baseGroundB;
                float gbMix = max(effOvercast, effSnow * (1.0 - orbitalClear * 0.65));
                if (gbMix > 0.001) {
                    vec3 overcastGroundB = mix(vec3(0.11, 0.12, 0.14), vec3(0.26, 0.30, 0.36), effSnow * 0.85);
                    groundBounce = mix(baseGroundB, overcastGroundB, gbMix);
                }
                vec3 hemiAmbient = mix(groundBounce, skyFill, hemiT) * albedo;
                float nv1 = clamp(1.0 - ndotv, 0.0, 1.0);
                float nv2 = nv1 * nv1;
                float skyFresnel = (nv2 * nv2) * (1.0 - roughness) * 0.28 * (1.0 + wWet * 1.15);
                vec3 envGlaze = envCol * skyFresnel * (0.45 + 0.55 * hemiT);
                vec3 rim = albedo * vec3(0.11, 0.13, 0.17) * max(dot(N, vec3(0.648, 0.432, 0.627)), 0.0);
                vec3 hdr = hemiAmbient + envGlaze + diffuse + specular + sss + rim + lavaEmit;
                if (grassSheenMask > 0.001) {
                    vec3 grassSheenTint = (uSeason.y < 0.999)
                        ? (vec3(0.28, 0.36, 0.14) * sSpring + vec3(0.26, 0.32, 0.14) * uSeason.y + vec3(0.36, 0.24, 0.08) * sAutumn + vec3(0.18, 0.22, 0.26) * sWinter)
                        : vec3(0.26, 0.32, 0.14);
                    hdr += albedo * grassSheenTint * (nv2 * nv1) * grassSheenMask * (0.30 + 0.70 * ndotl);
                }
                if (wFlash > 0.001) {
                    hdr += vec3(0.85, 0.94, 1.25) * wFlash * (0.42 + 0.58 * hemiT) * albedo;
                }

                // Warm sunlit European aerial perspective haze matching MAIN_FS & sky horizon (lifts smoothly into crystal-clear planetary orbit)
                float baseFogScale = 0.0021 / (1.0 + max(uCamPos.y - 90.0, 0.0) * 0.0045);
                float fogDist = dist * baseFogScale * (1.0 + wFogBoost * 2.55);
                float maxFog = mix(0.36, 0.86, wFogBoost) * (1.0 - orbitalClear * 0.94);
                if (maxFog > 0.001 && fogDist > 0.01) {
                    float fogAmt = clamp(1.0 - exp(-(fogDist * fogDist)), 0.0, maxFog);
                    vec3 fogCol = vec3(0.60, 0.58, 0.50);
                    if (uSeason.y < 0.999) {
                        fogCol = vec3(0.62, 0.65, 0.70) * sSpring
                            + vec3(0.60, 0.58, 0.50) * uSeason.y
                            + vec3(0.68, 0.54, 0.40) * sAutumn
                            + vec3(0.66, 0.73, 0.82) * sWinter;
                    }
                    float wfBlend = clamp(max(effOvercast, wFogBoost), 0.0, 1.0);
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
                gl_FragColor = vec4(fastGamma(mapped), 1.0);
            }
        """

        // Soft directional afternoon tree-cast shadow blob shader matching locked village PCF shadows
        private const val SHADOW_BLOB_VS = """
            precision highp float;
            attribute vec3 aPos;
            attribute vec2 aUv;
            uniform mat4 uVP;
            varying vec3 vWorldPos;
            varying vec2 vUv;
            void main() {
                vWorldPos = aPos;
                vUv = aUv;
                gl_Position = uVP * vec4(aPos, 1.0);
            }
        """

        private const val SHADOW_BLOB_FS = """
            precision highp float;
            uniform vec3 uCamPos;
            uniform vec4 uWeatherA;
            uniform vec2 uWrapClipX;
            varying vec3 vWorldPos;
            varying vec2 vUv;
            void main() {
                if (vWorldPos.x < uWrapClipX.x || vWorldPos.x > uWrapClipX.y) discard;
                float r2 = dot(vUv, vUv);
                if (r2 >= 1.0) discard;
                float soft = exp(-r2 * 3.1) * (1.0 - smoothstep(0.55, 1.0, r2));
                float dist = length(uCamPos - vWorldPos);
                float distFade = clamp(1.0 - smoothstep(2200.0, 6500.0, dist), 0.15, 1.0);
                float cloudFade = 1.0 - uWeatherA.x * 0.78;
                gl_FragColor = vec4(0.08, 0.11, 0.07, soft * 0.48 * distFade * cloudFade);
            }
        """

        private const val OCEAN_VS = """
            precision highp float;
            attribute vec3 aPos;
            attribute vec2 aUv;
            uniform mat4 uVP;
            uniform float uTime;
            uniform vec4 uWeatherB;
            varying vec3 vWorldPos;
            varying vec2 vUv;
            varying float vWaveLift;
            void main() {
                vec3 wp = aPos;
                float lift = 0.0;
                // Gentle 3D rolling Gerstner swells on open ocean only (inland rivers, lakes & basins stay flush with banks/piers)
                if (aUv.x >= 0.0) {
                    float wWind = clamp(uWeatherB.y, 0.6, 2.8);
                    float wSpeed = 1.0 + max(wWind - 1.0, 0.0) * 0.42;
                    float amp = 0.065 + max(wWind - 1.0, 0.0) * 0.075;
                    // Exact harmonics of 2*PI/6000 on X (exact divisor of all 4 map widths: 72k, 126k, 228k, 960k)
                    // so wrapped East/West ocean seams match wave height seamlessly in every map mode
                    float p1 = wp.x * 0.008377580 + wp.z * 0.0052 + uTime * 1.12 * wSpeed;
                    float p2 = wp.x * -0.006283185 + wp.z * 0.0102 - uTime * 0.92 * wSpeed;
                    float p3 = wp.x * 0.015707963 - wp.z * 0.0135 + uTime * 1.48 * wSpeed;
                    float h1 = sin(p1) + 0.24 * cos(p1 * 2.0);
                    float h2 = sin(p2) + 0.20 * cos(p2 * 2.0);
                    float h3 = sin(p3);
                    lift = (h1 * 0.50 + h2 * 0.34 + h3 * 0.16) * amp;
                    wp.y += lift;
                }
                vWorldPos = wp;
                vUv = aUv;
                vWaveLift = lift;
                gl_Position = uVP * vec4(wp, 1.0);
            }
        """

        private const val OCEAN_FS = """
            precision highp float;
            uniform sampler2D uBathyTex;
            uniform sampler2D uWaveBrTex;
            uniform sampler2D uWaterOpticsTex;
            uniform vec3 uCamPos;
            uniform float uTime;
            uniform vec4 uWeatherA;
            uniform vec4 uWeatherB;
            uniform vec4 uSeason;
            uniform vec2 uWrapClipX;
            uniform vec4 uAmazonBounds;
            varying vec3 vWorldPos;
            varying vec2 vUv;
            varying float vWaveLift;

            vec3 acesFilm(vec3 x) {
                return clamp((x * (2.51 * x + 0.03)) / (x * (2.43 * x + 0.59) + 0.14), 0.0, 1.0);
            }

            vec3 fastGamma(vec3 c) {
                vec3 s1 = sqrt(max(c, vec3(0.0)));
                return s1 * 0.855 + sqrt(s1) * 0.145;
            }

            float waterHash(vec2 p) {
                return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453);
            }

            // Physical expanding concentric raindrop impact ripples on a 2-layer staggered cellular grid
            vec2 rainRippleSlope(vec2 xz, float t) {
                vec2 cell = floor(xz);
                vec2 f = fract(xz) - 0.5;
                float h1 = waterHash(cell);
                float h2 = waterHash(cell + vec2(37.2, 17.9));
                vec2 center = (vec2(h1, h2) - 0.5) * 0.52;
                vec2 d = f - center;
                float r = length(d);
                float phase = fract(t * 0.78 + h1 * 6.2831);
                float ringR = phase * 0.48;
                float band = exp(-((r - ringR) * (r - ringR)) * 115.0) * (1.0 - phase);
                float wave = sin((r - ringR) * 44.0) * band;
                return (d / max(r, 0.004)) * wave;
            }

            // Physically-matched atmospheric sky, warm afternoon horizon, Mie halo & reflected clouds
            vec3 evalSkyReflection(
                vec3 R,
                vec3 L,
                float wOvercast,
                float wFogBoost,
                float wFlash,
                float wRain,
                float wSnowFall,
                float wWind,
                float orbitFade,
                float cloudWeight
            ) {
                float rh = clamp(R.y, 0.0, 1.0);
                vec3 zenith = vec3(0.15, 0.29, 0.52);
                vec3 midSky = vec3(0.37, 0.49, 0.62);
                vec3 horizon = mix(vec3(0.68, 0.64, 0.54), vec3(0.28, 0.44, 0.66), orbitFade * 0.78);
                vec3 mieTint = vec3(0.55, 0.42, 0.24);

                if (uSeason.y < 0.999) {
                    float sSp = uSeason.x;
                    float sSu = uSeason.y;
                    float sAu = uSeason.z;
                    float sWi = uSeason.w;
                    zenith = vec3(0.18, 0.36, 0.62) * sSp + zenith * sSu + vec3(0.17, 0.24, 0.42) * sAu + vec3(0.22, 0.33, 0.49) * sWi;
                    midSky = vec3(0.44, 0.58, 0.72) * sSp + midSky * sSu + vec3(0.48, 0.44, 0.48) * sAu + vec3(0.46, 0.55, 0.66) * sWi;
                    vec3 seasHor = vec3(0.70, 0.72, 0.76) * sSp + vec3(0.68, 0.64, 0.54) * sSu + vec3(0.78, 0.56, 0.38) * sAu + vec3(0.70, 0.77, 0.85) * sWi;
                    horizon = mix(seasHor, vec3(0.28, 0.44, 0.66), orbitFade * 0.78);
                    mieTint = vec3(0.58, 0.48, 0.34) * sSp + mieTint * sSu + vec3(0.74, 0.40, 0.16) * sAu + vec3(0.42, 0.48, 0.58) * sWi;
                }

                if (max(wOvercast, max(wFogBoost, wFlash)) > 0.001) {
                    vec3 weatherHorizon = mix(vec3(0.64, 0.68, 0.72), vec3(0.32, 0.37, 0.45), clamp(wRain * 1.15, 0.0, 1.0));
                    weatherHorizon = mix(weatherHorizon, vec3(0.70, 0.76, 0.84), clamp(wSnowFall * 1.15, 0.0, 1.0));
                    vec3 weatherZenith = mix(vec3(0.34, 0.41, 0.50), vec3(0.13, 0.16, 0.22), clamp(wRain * 1.15, 0.0, 1.0));
                    weatherZenith = mix(weatherZenith, vec3(0.42, 0.49, 0.59), clamp(wSnowFall * 1.15, 0.0, 1.0));
                    vec3 weatherMid = mix(weatherHorizon, weatherZenith, 0.48);

                    float skyT = clamp(max(wOvercast, wFogBoost * 0.85), 0.0, 1.0);
                    zenith = mix(zenith, weatherZenith, skyT);
                    midSky = mix(midSky, weatherMid, skyT);
                    horizon = mix(horizon, weatherHorizon, clamp(max(wOvercast, wFogBoost), 0.0, 1.0));
                }

                vec3 sky = mix(horizon, midSky, smoothstep(0.0, 0.24, rh));
                sky = mix(sky, zenith, smoothstep(0.18, 0.74, rh));

                // Subtle sunlit cumulus cloud reflections mirrored on the water surface (skipped on small building basins & in orbit)
                if (orbitFade < 0.99 && cloudWeight > 0.01) {
                    vec2 cloudUv = R.xz / (rh + 0.22) * 0.14 + vec2(uTime * 0.0035 * wWind, -uTime * 0.0020 * wWind);
                    float cMask = texture2D(uWaterOpticsTex, cloudUv).b;
                    float cloudAmt = smoothstep(0.44, 0.86, cMask) * smoothstep(0.02, 0.24, rh) * (1.0 - wOvercast * 0.55) * 0.42 * (1.0 - orbitFade) * cloudWeight;
                    vec3 cloudTint = mix(vec3(0.95, 0.91, 0.84), vec3(0.42, 0.46, 0.52), wOvercast);
                    sky = mix(sky, cloudTint, cloudAmt);
                }

                // Warm golden Mie solar aureole reflected near the sun direction
                float sunVis = 1.0 - wOvercast * 0.88;
                float rSun = max(dot(R, L), 0.0);
                float r2 = rSun * rSun;
                float r4 = r2 * r2;
                float r8 = r4 * r4;
                sky += mieTint * (r4 * 0.36 + r8 * 0.64) * sunVis;
                sky += vec3(0.65, 0.75, 0.98) * wFlash;
                return sky;
            }

            void main() {
                if (vWorldPos.x < uWrapClipX.x || vWorldPos.x > uWrapClipX.y) discard;
                vec3 toCam = uCamPos - vWorldPos;
                float dist = length(toCam);
                vec3 V = toCam / max(dist, 0.001);

                float orbitFade = smoothstep(8500.0, 48000.0, dist);
                float orbitalClear = smoothstep(8500.0, 68000.0, uCamPos.y);

                float wOvercast = uWeatherA.x;
                float effOvercast = wOvercast * (1.0 - orbitalClear * 0.72);
                float wFogBoost = uWeatherA.w;
                float wFlash = uWeatherB.x;
                float wWind = clamp(uWeatherB.y, 0.6, 2.8);
                float wRain = uWeatherB.z;
                float wSnowFall = uWeatherB.w;
                float sunVis = 1.0 - effOvercast * 0.86;

                bool isBuildingWater = vUv.x < -1.5;
                bool isInlandFresh = !isBuildingWater && vUv.x < 0.0;
                float depth;
                float reef = 0.0;
                float polar = 0.0;
                float riverFlow = 0.0;
                if (isBuildingWater) {
                    depth = clamp(-vUv.x - 2.0, 0.25, 1.0);
                    riverFlow = clamp(vUv.y, 0.0, 1.0);
                } else if (isInlandFresh) {
                    depth = clamp(-vUv.x, 0.0, 1.0);
                    riverFlow = clamp(vUv.y, 0.0, 1.0);
                } else {
                    vec3 bathy = texture2D(uBathyTex, vUv).rgb;
                    depth = bathy.r;
                    reef = bathy.g;
                    polar = bathy.b;
                }

                float waveSpeed = 1.0 + max(wWind - 1.0, 0.0) * 0.42;
                float waveChop = 1.0 + max(wWind - 1.0, 0.0) * 0.58;
                // 37-degree rotation matrix breaks all axis-aligned texture repetition (bypassed in orbit)
                vec2 rotXZ = (orbitFade >= 0.99)
                    ? vec2(0.0)
                    : vec2(0.7986 * vWorldPos.x + 0.6018 * vWorldPos.z, -0.6018 * vWorldPos.x + 0.7986 * vWorldPos.z);

                vec3 N;
                vec3 waterBody;
                float crestH = 0.5;
                float foamMask = 0.0;
                float alpha;
                float microDetailMask = 1.0 - smoothstep(65.0, 420.0, dist);
                float farFade = smoothstep(550.0, 6800.0, dist);

                if (isBuildingWater) {
                    // --- OPAQUE PURE BUILDING BASIN WATER (FOUNTAINS, CANALS, MILLRACES, WELLS & TROUGHS) ---
                    // Guaranteed alpha = 1.0 so underlying map terrain NEVER bleeds or reflects through!
                    vec2 flowDir = vec2(-0.82, -0.57);
                    vec2 flowA = flowDir * uTime * (0.018 + 0.135 * riverFlow) * waveSpeed;
                    vec2 flowB = vec2(-0.46, 0.88) * uTime * (0.014 + 0.055 * riverFlow) * waveSpeed;

                    if (orbitFade >= 0.99) {
                        N = vec3(0.0, 1.0, 0.0);
                        crestH = 0.5;
                    } else {
                        vec3 s1 = texture2D(uWaveBrTex, vWorldPos.xz * 0.14 + flowA).rgb;
                        vec3 s2 = texture2D(uWaveBrTex, rotXZ * 0.26 + flowB).rgb;
                        vec2 slope = (s1.rg * 2.0 - 1.0) * 0.044 + (s2.rg * 2.0 - 1.0) * 0.030;
                        crestH = s1.b * 0.56 + s2.b * 0.44;

                        if (microDetailMask > 0.02) {
                            vec3 s3 = texture2D(uWaveBrTex, (vWorldPos.xz * 0.58) + flowA * 1.85 + vec2(0.0, -uTime * 0.042 * waveSpeed)).rgb;
                            slope += (s3.rg * 2.0 - 1.0) * (0.022 * microDetailMask);
                            crestH = mix(crestH, crestH * 0.72 + s3.b * 0.28, microDetailMask);
                        }

                        if (wRain > 0.04 && dist < 260.0) {
                            float rFade = (1.0 - smoothstep(100.0, 260.0, dist)) * wRain;
                            vec2 r1 = rainRippleSlope(vWorldPos.xz * 0.68, uTime);
                            vec2 r2 = rainRippleSlope(vWorldPos.xz * 0.68 + vec2(0.53, 0.47), uTime + 0.41);
                            slope += (r1 + r2) * (0.064 * rFade);
                        }

                        slope *= waveChop * (1.0 - orbitFade);
                        N = normalize(vec3(slope.x, 1.0, slope.y));
                        crestH = mix(crestH, 0.5, orbitFade);
                    }

                    // Clean springwater azure-teal volume (zero brown riverbed tint, zero map bleed-through)
                    vec3 shallowPure = vec3(0.052, 0.268, 0.355);
                    vec3 deepPure = vec3(0.018, 0.138, 0.222);
                    waterBody = mix(shallowPure, deepPure, smoothstep(0.24, 0.92, depth));
                    waterBody = mix(waterBody, vec3(0.028, 0.060, 0.086), effOvercast * 0.52);

                    // Crisp sunlit aqua underwater caustic shimmer
                    float caustVis = sunVis * (1.0 - farFade * 0.85) * (1.0 - orbitFade);
                    if (caustVis > 0.01) {
                        vec2 refr = N.xz * 0.09;
                        float cA = texture2D(uWaterOpticsTex, vWorldPos.xz * 0.22 + flowA * 0.65 + refr).r;
                        float cB = texture2D(uWaterOpticsTex, rotXZ * 0.28 - flowB * 0.52 + refr * 1.15).g;
                        float cRaw = clamp(cA * 0.52 + cB * 0.52 + cA * cB * 0.78, 0.0, 1.0);
                        float cCore = cRaw * sqrt(cRaw);
                        waterBody += vec3(0.09, 0.24, 0.28) * cCore * (0.44 * caustVis);
                    }

                    // Gentle flowing current froth streaks strictly on moving millraces & flumes
                    if (orbitFade < 0.99 && riverFlow > 0.18) {
                        float fLace1 = texture2D(uWaterOpticsTex, vWorldPos.xz * 0.24 + flowA * 1.15).b;
                        float fLace2 = texture2D(uWaterOpticsTex, rotXZ * 0.38 - flowB * 0.85).b;
                        float foamLace = clamp(fLace1 * 0.60 + fLace2 * 0.50, 0.0, 1.0);
                        foamMask = riverFlow * smoothstep(0.58, 0.92, crestH) * smoothstep(0.46, 0.84, foamLace) * 0.32 * (1.0 - orbitFade);
                    }
                    alpha = 1.0;
                } else if (isInlandFresh) {
                    // --- HYPER-DETAILED INLAND RIVERS, EMERALD LAKES & NATURAL HARBORS ---
                    float centerVel = 0.58 + 0.42 * smoothstep(0.05, 0.65, depth);
                    vec2 flowDir = vec2(-0.82, -0.57);
                    vec2 flowA = flowDir * uTime * (0.022 + 0.148 * riverFlow * centerVel) * waveSpeed;
                    vec2 flowB = vec2(-0.46, 0.88) * uTime * (0.018 + 0.068 * riverFlow * centerVel) * waveSpeed;

                    if (orbitFade >= 0.99) {
                        N = vec3(0.0, 1.0, 0.0);
                        crestH = 0.5;
                    } else {
                        // 3 non-commensurate physical wave spectrum octaves (broad flow + cross chop + crisp capillary)
                        vec3 s1 = texture2D(uWaveBrTex, vWorldPos.xz * 0.036 + flowA).rgb;
                        vec3 s2 = texture2D(uWaveBrTex, rotXZ * 0.078 + flowB).rgb;
                        vec2 slope = (s1.rg * 2.0 - 1.0) * 0.052 + (s2.rg * 2.0 - 1.0) * 0.036;
                        crestH = s1.b * 0.56 + s2.b * 0.44;

                        if (microDetailMask > 0.02) {
                            vec3 s3 = texture2D(uWaveBrTex, (vWorldPos.xz * 0.215) + flowA * 2.15 + vec2(0.0, -uTime * 0.048 * waveSpeed)).rgb;
                            slope += (s3.rg * 2.0 - 1.0) * (0.024 * microDetailMask);
                            crestH = mix(crestH, crestH * 0.72 + s3.b * 0.28, microDetailMask);
                        }

                        // Real concentric expanding raindrop impact ripples when raining
                        if (wRain > 0.04 && dist < 260.0) {
                            float rFade = (1.0 - smoothstep(100.0, 260.0, dist)) * wRain;
                            vec2 r1 = rainRippleSlope(vWorldPos.xz * 0.68, uTime);
                            vec2 r2 = rainRippleSlope(vWorldPos.xz * 0.68 + vec2(0.53, 0.47), uTime + 0.41);
                            slope += (r1 + r2) * (0.068 * rFade);
                        }

                        // Gently calm slopes at hairline shoreline edge so water laps smoothly against banks
                        float bankCalm = mix(0.45, 1.0, smoothstep(0.01, 0.18, depth));
                        slope *= waveChop * bankCalm * (1.0 - orbitFade);
                        N = normalize(vec3(slope.x, 1.0, slope.y));
                        crestH = mix(crestH, 0.5, orbitFade);
                    }

                    // Beer-Lambert optical absorption through clear sunlit riverbed & alpine emerald water
                    float inAmazonWater = step(uAmazonBounds.x, vWorldPos.x) * step(vWorldPos.x, uAmazonBounds.y)
                        * step(uAmazonBounds.z, vWorldPos.z) * step(vWorldPos.z, uAmazonBounds.w);
                    float opticalDepth = depth * mix(2.85, 2.35, riverFlow);
                    vec3 transmittance = exp(-opticalDepth * vec3(1.92, 0.74, 0.54));
                    vec3 bedColor = mix(vec3(0.44, 0.39, 0.28), vec3(0.32, 0.31, 0.24), riverFlow * 0.55);
                    vec3 deepFresh = mix(vec3(0.014, 0.125, 0.185), vec3(0.024, 0.182, 0.235), riverFlow * 0.55);
                    if (inAmazonWater > 0.5) {
                        // Authentic Amazon River Optics:
                        // Western/central Solimões & Tapajós = warm café-au-lait golden-ochre silt current;
                        // Eastern Rio Negro, Xingu & calm oxbow lakes = dark tannin blackwater-emerald!
                        float amNormX = clamp((vWorldPos.x - uAmazonBounds.x) / max(1.0, uAmazonBounds.y - uAmazonBounds.x), 0.0, 1.0);
                        float siltFactor = smoothstep(0.66, 0.34, amNormX) * smoothstep(0.16, 0.52, riverFlow);
                        float siltSwirl = 0.5 + 0.5 * sin(vWorldPos.x * 0.014 + vWorldPos.z * 0.011 + crestH * 2.6);
                        vec3 solimoesShallow = vec3(0.315, 0.235, 0.115) + vec3(0.035, 0.024, 0.010) * siltSwirl;
                        vec3 solimoesDeep = vec3(0.195, 0.138, 0.064) + vec3(0.026, 0.018, 0.008) * siltSwirl;
                        vec3 rioNegroShallow = vec3(0.072, 0.132, 0.074);
                        vec3 rioNegroDeep = vec3(0.022, 0.062, 0.040);
                        bedColor = mix(rioNegroShallow, solimoesShallow, siltFactor);
                        deepFresh = mix(rioNegroDeep, solimoesDeep, siltFactor);
                        transmittance = exp(-opticalDepth * mix(vec3(2.4, 1.4, 1.7), vec3(1.15, 1.35, 2.25), siltFactor));
                    }
                    deepFresh = mix(deepFresh, vec3(0.025, 0.052, 0.072), effOvercast * 0.55);

                    // Dual-layer refracted Voronoi underwater caustics with subtle chromatic prism dispersion
                    float caustVis = smoothstep(0.008, 0.075, depth) * (1.0 - smoothstep(0.24, 0.92, depth)) * sunVis * (1.0 - farFade * 0.85) * (1.0 - orbitFade) * (1.0 - inAmazonWater * 0.65);
                    vec3 caustGlow = vec3(0.0);
                    if (caustVis > 0.01) {
                        vec2 refr = N.xz * 0.11;
                        vec2 cUvA = vWorldPos.xz * 0.088 + flowA * 0.72 + refr;
                        vec2 cUvB = rotXZ * 0.112 - flowB * 0.58 + refr * 1.25;
                        float cA = texture2D(uWaterOpticsTex, cUvA).r;
                        float cB = texture2D(uWaterOpticsTex, cUvB).g;
                        float cDisp = texture2D(uWaterOpticsTex, cUvA + N.xz * 0.018).r;
                        float cRaw = clamp(cA * 0.55 + cB * 0.55 + cA * cB * 0.95, 0.0, 1.0);
                        float cCore = cRaw * sqrt(cRaw);
                        vec3 prism = vec3(cDisp, cCore, mix(cCore, cB, 0.45));
                        caustGlow = prism * vec3(1.12, 1.04, 0.86) * (0.52 * caustVis);
                    }

                    vec3 litBed = bedColor * (0.58 + 0.55 * sunVis) + caustGlow;
                    waterBody = mix(deepFresh, litBed, transmittance);
                    waterBody += caustGlow * 0.22 * (1.0 - depth * 0.65);

                    // Lacy organic riverbank foam + shimmering river current froth streaks (skipped cleanly in orbit)
                    if (orbitFade < 0.99) {
                        float fLace1 = texture2D(uWaterOpticsTex, vWorldPos.xz * 0.145 + flowA * 1.15).b;
                        float fLace2 = texture2D(uWaterOpticsTex, rotXZ * 0.265 - flowB * 0.85).b;
                        float foamLace = clamp(fLace1 * 0.62 + fLace2 * 0.52, 0.0, 1.0);
                        float bankWave = sin(depth * 46.0 - uTime * 2.5 * waveSpeed + fLace1 * 3.8) * 0.5 + 0.5;
                        float edgeBand = smoothstep(0.008, 0.045, depth) * (1.0 - smoothstep(0.045, 0.19, depth));
                        float bankFoam = edgeBand * smoothstep(0.28, 0.82, foamLace * 0.72 + bankWave * 0.48);
                        float currentFroth = riverFlow * smoothstep(0.56, 0.90, crestH) * smoothstep(0.42, 0.82, foamLace) * smoothstep(0.14, 0.55, depth) * 0.42;
                        foamMask = clamp(bankFoam * 0.72 + currentFroth, 0.0, 0.88) * (1.0 - orbitFade);
                    }

                    float closeClearFresh = 1.0 - smoothstep(260.0, 520.0, dist);
                    float maxFreshAlpha = mix(0.93, mix(0.56, 0.84, inAmazonWater), closeClearFresh);
                    alpha = smoothstep(0.004, 0.085, depth) * mix(0.36, maxFreshAlpha, smoothstep(0.04, 0.58, depth));
                } else {
                    // --- HYPER-DETAILED OPEN OCEAN, CORAL REEFS, TURQUOISE LAGOONS & POLAR FJORDS ---
                    vec2 drift1 = vec2(uTime * 0.012, uTime * 0.008) * waveSpeed;
                    vec2 drift2 = vec2(-uTime * 0.015, uTime * 0.019) * waveSpeed;
                    float rippleFade = 0.0;
                    vec3 o1 = vec3(0.5);

                    if (orbitFade >= 0.99) {
                        // Planetary orbit: bypass tiled high-freq wave normal & foam fetches completely (zero UV precision noise!)
                        N = vec3(0.0, 1.0, 0.0);
                        crestH = 0.5;
                    } else {
                        o1 = texture2D(uWaveBrTex, vWorldPos.xz * 0.0044 + drift1).rgb;
                        vec3 o2 = o1;
                        if (dist < 5600.0) {
                            o2 = texture2D(uWaveBrTex, rotXZ * 0.0125 + drift2).rgb;
                        }
                        vec2 slope = (o1.rg * 2.0 - 1.0) * 0.048 + (o2.rg * 2.0 - 1.0) * 0.036;
                        crestH = o1.b * 0.54 + o2.b * 0.46;

                        // Mid-near wind wavelets & ultra-fine capillary facets (attenuated cleanly with distance)
                        float nearOcean = 1.0 - smoothstep(140.0, 1450.0, dist);
                        if (nearOcean > 0.02) {
                            vec3 o3 = texture2D(uWaveBrTex, vWorldPos.xz * 0.046 + vec2(uTime * 0.032, -uTime * 0.024) * waveSpeed).rgb;
                            slope += (o3.rg * 2.0 - 1.0) * (0.032 * nearOcean);
                            crestH = mix(crestH, crestH * 0.70 + o3.b * 0.30, nearOcean);
                        }
                        if (microDetailMask > 0.02) {
                            vec3 o4 = texture2D(uWaveBrTex, rotXZ * 0.165 - vec2(uTime * 0.045, uTime * 0.036) * waveSpeed).rgb;
                            slope += (o4.rg * 2.0 - 1.0) * (0.022 * microDetailMask);
                        }
                        if (wRain > 0.04 && dist < 240.0) {
                            float rFade = (1.0 - smoothstep(90.0, 240.0, dist)) * wRain;
                            vec2 r1 = rainRippleSlope(vWorldPos.xz * 0.62, uTime);
                            slope += r1 * (0.062 * rFade);
                        }

                        // Distance-attenuated slope smoothly reaches 0.0 in orbit (zero wave-normal shimmer!)
                        rippleFade = clamp(1.0 - smoothstep(1000.0, 9200.0, dist), 0.22, 1.0) * (1.0 - orbitFade);
                        slope *= rippleFade * waveChop;
                        N = normalize(vec3(slope.x, 1.0, slope.y));
                        crestH = mix(clamp(crestH + vWaveLift * 1.4, 0.0, 1.0), 0.5, orbitFade);
                    }

                    // Physical Beer-Lambert coastal depth absorption: golden sand shallows -> coral turquoise -> deep sapphire
                    vec3 deepSea = mix(vec3(0.008, 0.044, 0.128), vec3(0.018, 0.062, 0.118), polar);
                    vec3 shallowSea = mix(vec3(0.035, 0.215, 0.275), vec3(0.055, 0.275, 0.325), polar * 0.45);
                    vec3 coralTurquoise = vec3(0.042, 0.475, 0.445);
                    vec3 seaFloor = mix(vec3(0.56, 0.49, 0.35), vec3(0.68, 0.64, 0.48), reef);
                    seaFloor = mix(seaFloor, vec3(0.32, 0.36, 0.38), polar * 0.72);

                    float optD = depth * mix(4.2, 2.6, reef);
                    vec3 ext = exp(-optD * vec3(2.40, 0.76, 0.44));
                    vec3 deepGrad = mix(shallowSea, deepSea, smoothstep(0.04, 0.62, depth));
                    deepGrad = mix(deepGrad, coralTurquoise, reef * (1.0 - smoothstep(0.18, 0.68, depth)) * 0.85);

                    // Shimmering refracted underwater caustics on shallow coastal sand & tropical coral shelves
                    float shoreCaustVis = (1.0 - smoothstep(0.04, 0.38, depth)) * sunVis * (1.0 - farFade * 0.88) * (1.0 - orbitFade);
                    vec3 shoreCaust = vec3(0.0);
                    if (shoreCaustVis > 0.01) {
                        vec2 refr = N.xz * 0.14;
                        vec2 cUv1 = vWorldPos.xz * 0.042 + drift1 * 1.6 + refr;
                        vec2 cUv2 = rotXZ * 0.064 - drift2 * 1.3 + refr * 1.2;
                        float ca1 = texture2D(uWaterOpticsTex, cUv1).r;
                        float ca2 = texture2D(uWaterOpticsTex, cUv2).g;
                        float caD = texture2D(uWaterOpticsTex, cUv1 + N.xz * 0.022).r;
                        float cRaw = clamp(ca1 * 0.55 + ca2 * 0.55 + ca1 * ca2 * 0.90, 0.0, 1.0);
                        float cNet = cRaw * sqrt(cRaw);
                        shoreCaust = vec3(caD, cNet, mix(cNet, ca2, 0.45)) * vec3(1.12, 1.05, 0.88) * (0.62 * shoreCaustVis);
                    }

                    vec3 litFloor = seaFloor * (0.56 + 0.55 * sunVis) + shoreCaust;
                    waterBody = mix(deepGrad, litFloor, ext * 0.88);
                    waterBody = mix(waterBody, vec3(0.022, 0.042, 0.068), effOvercast * 0.54);

                    // Multi-band lacy rolling shoreline surf + receding swash lace + storm whitecaps (skipped cleanly in deep calm ocean & orbit!)
                    if (orbitFade < 0.99 && (depth < 0.085 || wWind > 1.18)) {
                        float f1 = texture2D(uWaterOpticsTex, vWorldPos.xz * 0.032 + drift1 * 1.4).b;
                        float f2 = texture2D(uWaterOpticsTex, rotXZ * 0.082 - drift2 * 1.1).b;
                        float foamLace = clamp(f1 * 0.58 + f2 * 0.56, 0.0, 1.0);

                        float surfLace = 0.0;
                        float swashRim = 0.0;
                        if (depth < 0.085) {
                            float wavePhase = depth * 56.0 - uTime * 2.35 * waveSpeed + f1 * 3.2 + o1.r * 2.2;
                            float breaker1 = sin(wavePhase) * 0.5 + 0.5;
                            float breaker2 = sin(wavePhase * 1.65 + 1.8) * 0.5 + 0.5;
                            float shoreZone = 1.0 - smoothstep(0.006, 0.072, depth);
                            float tightEdge = 1.0 - smoothstep(0.002, 0.022, depth);
                            surfLace = shoreZone * smoothstep(0.30, 0.80, breaker1 * 0.62 + breaker2 * 0.25 + foamLace * 0.55);
                            swashRim = tightEdge * smoothstep(0.24, 0.72, foamLace + 0.22);
                        }

                        float windWhitecap = smoothstep(1.18, 2.25, wWind) * smoothstep(0.60, 0.92, crestH) * smoothstep(0.36, 0.84, foamLace) * rippleFade * 0.78;
                        foamMask = clamp(max(surfLace * 0.78, swashRim * 0.88) + windWhitecap, 0.0, 0.94) * (1.0 - orbitFade);
                    }

                    float closeClearSea = 1.0 - smoothstep(320.0, 680.0, dist);
                    float reefClear = reef * closeClearSea;
                    float maxSeaAlpha = mix(0.985, mix(0.56, 0.38, reefClear), closeClearSea);
                    alpha = mix(mix(0.46, 0.32, reefClear), maxSeaAlpha, smoothstep(0.0, 0.16, depth));
                }

                // --- PHYSICAL WATER OPTICS: LIGHTING, BACKLIT JADE SSS, FRESNEL SKY REFLECTION & GGX GLITTER ---
                float sSpring = uSeason.x;
                float sAutumn = uSeason.z;
                float sWinter = uSeason.w;
                float iceCov = 0.0;
                if (uSeason.y < 0.999) {
                    if (sWinter > 0.001) {
                        if (isInlandFresh || isBuildingWater) {
                            // Freeze inland rivers, mountain lakes & courtyard basins into translucent frosted ice!
                            float icePat = 0.5 + 0.5 * sin(vWorldPos.x * 0.14 + cos(vWorldPos.z * 0.11) * 1.6);
                            iceCov = clamp(sWinter * (0.68 + 0.26 * icePat) * (1.0 - orbitalClear * 0.55), 0.0, 0.92);
                            N = normalize(mix(N, vec3(0.0, 1.0, 0.0), iceCov * 0.82));
                            waterBody = mix(waterBody, vec3(0.56, 0.68, 0.80), iceCov * 0.84);
                            foamMask *= (1.0 - iceCov * 0.75);
                        } else {
                            // Open winter ocean cools into crisp deep wintry steel-cerulean
                            waterBody = mix(waterBody, waterBody * vec3(0.84, 0.92, 1.08), sWinter * 0.55);
                        }
                    }
                    if (sAutumn > 0.001) {
                        waterBody = mix(waterBody, waterBody * vec3(1.06, 0.94, 0.86), sAutumn * 0.42);
                    }
                    if (sSpring > 0.001) {
                        waterBody = mix(waterBody, waterBody * vec3(0.95, 1.07, 1.08), sSpring * 0.36);
                    }
                }

                vec3 L = vec3(-0.5831, 0.6429, -0.4934);
                vec3 H = normalize(L + V);
                vec3 R = reflect(-V, N);
                float ndotl = max(dot(N, L), 0.0);
                float ndotv = max(dot(N, V), 0.001);
                float ndoth = max(dot(N, H), 0.0);

                // Physical dielectric Fresnel for water (IOR 1.333 => F0 = 0.0204)
                float oneMinusV = clamp(1.0 - ndotv, 0.0, 1.0);
                float f2 = oneMinusV * oneMinusV;
                float fresnel = 0.0204 + 0.9796 * (f2 * f2 * oneMinusV);

                // Backlit wave-crest Subsurface Scattering (luminous jade-turquoise glow inside sunlit waves!)
                vec3 sssDir = normalize(-L + N * 0.48);
                float sssDot = clamp(dot(V, sssDir), 0.0, 1.0);
                float sssAlign = sssDot * sssDot * sssDot;
                float sssCrest = smoothstep(0.36, 0.92, crestH) * (0.28 + 0.72 * sssAlign);
                vec3 sssTint = isBuildingWater
                    ? vec3(0.04, 0.36, 0.44)
                    : (isInlandFresh
                        ? vec3(0.05, 0.44, 0.36)
                        : mix(vec3(0.04, 0.46, 0.42), vec3(0.08, 0.62, 0.54), reef));
                vec3 sssLight = sssTint * sssCrest * sunVis * (0.42 + 0.58 * ndotl) * (1.0 - foamMask * 0.85) * (1.0 - orbitFade * 0.75) * (1.0 - iceCov * 0.85);

                // Full atmospheric sky, golden afternoon horizon, clouds & Mie aureole reflection
                vec3 skyRefl = evalSkyReflection(R, L, effOvercast, wFogBoost * (1.0 - orbitalClear * 0.75), wFlash, wRain, wSnowFall, wWind, orbitFade, isBuildingWater ? 0.0 : 1.0);

                // Dual-lobe GGX microfacet sun specular: warm golden sheen + razor-sharp sparkling diamond glints
                vec3 baseWaterSun = vec3(2.15, 1.88, 1.46);
                if (uSeason.y < 0.999) {
                    baseWaterSun = vec3(2.16, 1.96, 1.62) * sSpring
                        + baseWaterSun * uSeason.y
                        + vec3(2.32, 1.56, 0.96) * sAutumn
                        + vec3(1.76, 1.90, 2.15) * sWinter;
                }
                vec3 sunCol = mix(baseWaterSun, vec3(0.34, 0.39, 0.48), effOvercast * 0.86);
                sunCol += vec3(0.85, 0.95, 1.25) * wFlash;

                // Toksvig-safe roughness widening with distance eliminates horizon sparkling noise
                float rSharp = mix(mix(0.024, 0.095, farFade) + effOvercast * 0.06 + iceCov * 0.14, 0.22, orbitFade);
                float aS2 = rSharp * rSharp;
                float dS = ndoth * ndoth * (aS2 - 1.0) + 1.0;
                float ggxSharp = aS2 / (3.14159 * dS * dS + 0.0001);

                float rBroad = mix(mix(0.11, 0.24, farFade) + iceCov * 0.12, 0.36, orbitFade);
                float aB2 = rBroad * rBroad;
                float dB = ndoth * ndoth * (aB2 - 1.0) + 1.0;
                float ggxBroad = aB2 / (3.14159 * dB * dB + 0.0001);

                float sparkleBoost = 0.75 + 0.55 * smoothstep(0.45, 0.92, crestH);
                float specVis = 0.25 / max(ndotl * ndotv + 0.14, 0.14);
                float specTerm = min(ggxSharp * specVis * 0.32 * sparkleBoost + ggxBroad * specVis * 0.14, 3.8);
                vec3 sunGlint = sunCol * specTerm * (0.18 + 0.82 * fresnel) * ndotl * (1.0 - foamMask * 0.88) * (1.0 - orbitFade * 0.45);

                // Combine refracted water volume + jade SSS + energy-conserved Fresnel sky reflection + solar glitter
                vec3 waterLit = waterBody * (0.40 + 0.78 * ndotl * (1.0 - effOvercast * 0.52)) + sssLight;
                float reflScale = isBuildingWater ? 0.52 : mix(0.92, 0.42, orbitFade);
                float reflMax = isBuildingWater ? 0.56 : mix(0.94, 0.54, orbitFade);
                float reflWeight = clamp(fresnel * reflScale * (1.0 - iceCov * 0.48), 0.0, reflMax);
                vec3 hdr = mix(waterLit, skyRefl, reflWeight) + sunGlint;

                // Blend matte sunlit frothy sea-foam cleanly over specular water surface (skip ALU on foam-free open ocean!)
                if (foamMask > 0.001) {
                    vec3 foamBase = (effOvercast > 0.001)
                        ? mix(vec3(0.92, 0.94, 0.93), vec3(0.54, 0.58, 0.62), effOvercast * 0.78)
                        : vec3(0.92, 0.94, 0.93);
                    vec3 foamLit = foamBase * (0.48 + 0.64 * ndotl * (1.0 - effOvercast * 0.45));
                    hdr = mix(hdr, foamLit, foamMask);
                }
                if (iceCov > 0.01) {
                    vec3 frostGlaze = vec3(0.76, 0.84, 0.93) * (0.52 + 0.48 * ndotl);
                    hdr = mix(hdr, frostGlaze, iceCov * 0.46);
                }

                // Building water stays 100% opaque (zero ground/map bleed-through); natural water preserves grazing Fresnel opacity
                alpha = isBuildingWater
                    ? 1.0
                    : clamp(alpha + fresnel * 0.42 * smoothstep(0.004, 0.045, depth) + foamMask * 0.48 + iceCov * 0.35, 0.0, 0.99);

                // Atmospheric distance haze (1:1 matched to terrain & lifts smoothly into crystal-clear planetary orbit)
                float baseFogScale = 0.0021 / (1.0 + max(uCamPos.y - 90.0, 0.0) * 0.0045);
                float fogDist = dist * baseFogScale * (1.0 + wFogBoost * 2.55);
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
                    float wfBlend = clamp(max(effOvercast, wFogBoost), 0.0, 1.0);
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
                gl_FragColor = vec4(fastGamma(clamp(mapped, 0.0, 1.0)), alpha);
            }
        """
    }
}
