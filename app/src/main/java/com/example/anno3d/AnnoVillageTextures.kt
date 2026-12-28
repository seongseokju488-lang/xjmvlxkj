package com.example.anno3d

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.opengl.GLES20
import android.opengl.GLUtils
import com.example.R
import java.nio.ByteBuffer
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

enum class MatId {
    GROUND,
    GROUND_DETAIL,
    DIRT_JUNCTION,
    DIRT_ROAD,
    WALL_CREAM,
    WALL_WARM,
    WALL_BRICK,
    ROOF_SLATE,
    ROOF_BROWN,
    ROOF_TERRACOTTA,
    ROOF_COPPER,
    ROOF_THATCH,
    TIMBER_DARK,
    TIMBER_BARN,
    CHIMNEY_BRICK,
    STONE_LIGHT,
    WHEAT_GOLD,
    WHEAT_BED,
    WHEAT_BLADES,
    CROP_SOIL,
    CROP_PLANTS,
    PASTURE_GROUND,
    PASTURE_GRASS,
    PASTURE_TIMBER,
    SHEEP_WOOL,
    VILLAGER_GARMENT,
    VILLAGER_HEAD,
    FOLIAGE,
    TREE_BARK,
    TREE_LEAVES,
    CANVAS_COLOR,
    SMOKE
}

data class MaterialGl(
    val diffuseTex: Int,
    val bumpRoughTex: Int,
    val roughnessBase: Float,
    val bumpStrength: Float,
    val metalness: Float,
    val translucency: Float = 0f,
    val clampEdge: Boolean = false
)

data class MaterialBitmapData(
    val mat: MatId,
    val diffuseBmp: Bitmap,
    val bumpRoughBmp: Bitmap,
    val roughnessBase: Float,
    val bumpStrength: Float,
    val metalness: Float,
    val translucency: Float = 0f,
    val clampEdge: Boolean = false,
    val straightRgbaBuf: ByteBuffer? = null
)

internal class FastRng(seed: Int) {
    private var s: Long = seed.toLong() and 0xFFFFFFFFL
    fun nextFloat(): Float {
        s = (s * 1664525L + 1013904223L) and 0xFFFFFFFFL
        return s.toFloat() / 4294967296f
    }
    fun nextInt(bound: Int): Int = (nextFloat() * bound).toInt().coerceIn(0, bound - 1)
}

data class RectZone(val x: Float, val z: Float, val w: Float, val d: Float, val style: String = "")
data class RoadSeg(val x1: Float, val z1: Float, val x2: Float, val z2: Float, val w: Float)

object AnnoLayout {
    const val WORLD_W = 144f
    const val WORLD_D = 124f

    val wheatField = RectZone(-42.0f, 27.5f, 30.0f, 29.0f)
    val potatoField = RectZone(2.0f, 27.5f, 32.0f, 29.0f)
    val marketPlaza = RectZone(-1.5f, 4.5f, 12.2f, 10.4f)
    val festivalPark = RectZone(13.5f, -21.5f, 12.2f, 10.4f)
    val grainFarmX = -20.5f; val grainFarmZ = 22.0f
    val warehouseX = -22.5f; val warehouseZ = 41.5f
    val distilleryX = 7.0f; val distilleryZ = 47.0f

    val cityBlocks = listOf(
        // Column 1 (West urban European townhouses)
        RectZone(-16.5f, -34.5f, 12.2f, 10.4f, "urban"),
        RectZone(-16.5f, -21.5f, 12.2f, 10.4f, "urban"),
        RectZone(-16.5f, -8.5f, 12.2f, 10.4f, "urban"),
        RectZone(-16.5f, 4.5f, 12.2f, 10.4f, "urban"),
        // Column 2 (Central urban townhouses north of Marketplace Square)
        RectZone(-1.5f, -34.5f, 12.2f, 10.4f, "urban"),
        RectZone(-1.5f, -21.5f, 12.2f, 10.4f, "urban"),
        RectZone(-1.5f, -8.5f, 12.2f, 10.4f, "urban"),
        // Column 3 (Center-East townhouses surrounding Festival Park)
        RectZone(13.5f, -34.5f, 12.2f, 10.4f, "urban"),
        RectZone(13.5f, -8.5f, 12.2f, 10.4f, "urban"),
        RectZone(13.5f, 4.5f, 12.2f, 10.4f, "urban"),
        // Column 4 (Eastern warm-roofed farmer cottages)
        RectZone(29.0f, -34.5f, 13.2f, 10.4f, "farmer"),
        RectZone(29.0f, -21.5f, 13.2f, 10.4f, "farmer"),
        RectZone(29.0f, -8.5f, 13.2f, 10.4f, "farmer"),
        RectZone(29.0f, 4.5f, 13.2f, 10.4f, "farmer"),
        // Column 5 (Far-East farmer cottages)
        RectZone(45.0f, -34.5f, 13.2f, 10.4f, "farmer"),
        RectZone(45.0f, -21.5f, 13.2f, 10.4f, "farmer"),
        RectZone(45.0f, -8.5f, 13.2f, 10.4f, "farmer"),
        RectZone(45.0f, 4.5f, 13.2f, 10.4f, "farmer")
    )

    // 2x3 = 6 Enclosed Sheep Pastures at Bottom-Right
    val pastures = listOf(
        RectZone(29.0f, 18.5f, 13.0f, 11.6f),
        RectZone(45.0f, 18.5f, 13.0f, 11.6f),
        RectZone(29.0f, 33.5f, 13.0f, 11.6f),
        RectZone(45.0f, 33.5f, 13.0f, 11.6f),
        RectZone(29.0f, 48.0f, 13.0f, 11.4f),
        RectZone(45.0f, 48.0f, 13.0f, 11.4f)
    )

    // Orthogonal unpaved dirt roads (#a69574 / #8a795b) with wheel ruts & feathered grass shoulders
    val roads = listOf(
        RoadSeg(-24.0f, -44.0f, -24.0f, 49.0f, 2.5f),
        RoadSeg(-9.0f, -41.0f, -9.0f, 11.0f, 2.5f),
        RoadSeg(6.0f, -44.0f, 6.0f, 11.0f, 2.5f),
        RoadSeg(21.0f, -41.0f, 21.0f, 55.0f, 2.6f),
        RoadSeg(37.0f, -44.0f, 37.0f, 55.0f, 2.5f),
        RoadSeg(53.0f, -41.0f, 53.0f, 55.0f, 2.4f),
        RoadSeg(-24.0f, -41.0f, 53.0f, -41.0f, 2.5f),
        RoadSeg(-24.0f, -28.0f, 53.0f, -28.0f, 2.5f),
        RoadSeg(-24.0f, -15.0f, 53.0f, -15.0f, 2.5f),
        RoadSeg(-24.0f, -2.0f, 53.0f, -2.0f, 2.5f),
        RoadSeg(-58.0f, 11.0f, 53.0f, 11.0f, 2.7f),
        RoadSeg(21.0f, 26.0f, 53.0f, 26.0f, 2.4f),
        RoadSeg(21.0f, 41.0f, 53.0f, 41.0f, 2.4f),
        RoadSeg(-24.0f, 44.0f, 21.0f, 44.0f, 2.4f),
        RoadSeg(21.0f, 55.0f, 53.0f, 55.0f, 2.4f)
    )
}

object AnnoVillageTextures {

    fun generateAllBitmaps(resources: Resources? = null): List<MaterialBitmapData> {
        fun make(
            id: MatId,
            bmp: Bitmap,
            rough: Float,
            bump: Float,
            metal: Float = 0.03f,
            bumpScale: Float = 3.0f,
            translucency: Float = 0f,
            clampEdge: Boolean = false
        ): MaterialBitmapData {
            val br = deriveBumpRoughBitmap(bmp, rough, bumpScale)
            return MaterialBitmapData(id, bmp, br, rough, bump, metal, translucency, clampEdge)
        }

        val tasks = listOf<Callable<MaterialBitmapData>>(
            Callable {
                val groundOverlayBmp = drawMasterGroundBitmap2048()
                val groundSobelSrc = Bitmap.createBitmap(1024, 1024, Bitmap.Config.ARGB_8888)
                Canvas(groundSobelSrc).apply {
                    drawColor(Color.rgb(84, 101, 50))
                    drawBitmap(groundOverlayBmp, null, RectF(0f, 0f, 1024f, 1024f), Paint(Paint.FILTER_BITMAP_FLAG))
                }
                val groundBr = deriveBumpRoughBitmap(groundSobelSrc, roughBase = 0.88f, bumpScale = 2.8f)
                groundSobelSrc.recycle()
                MaterialBitmapData(MatId.GROUND, groundOverlayBmp, groundBr, roughnessBase = 0.88f, bumpStrength = 0.42f, metalness = 0.0f, translucency = 0f, clampEdge = true)
            },
            Callable {
                val (worldMeadowDiff, worldMeadowBr) = WorldPbrTextures.createAnnoMeadowBitmaps()
                MaterialBitmapData(MatId.GROUND_DETAIL, worldMeadowDiff, worldMeadowBr, roughnessBase = 0.86f, bumpStrength = 0.48f, metalness = 0.0f, translucency = 0f, clampEdge = false)
            },
            Callable {
                val (dirtRoadDiff, dirtRoadBr) = WorldPbrTextures.createPhotoDirtRoadBitmaps()
                MaterialBitmapData(MatId.DIRT_ROAD, dirtRoadDiff, dirtRoadBr, roughnessBase = 0.88f, bumpStrength = 0.44f, metalness = 0.0f, translucency = 0f, clampEdge = false)
            },
            Callable {
                val (dirtJuncDiff, dirtJuncBr) = WorldPbrTextures.createPhotoDirtJunctionBitmaps()
                MaterialBitmapData(MatId.DIRT_JUNCTION, dirtJuncDiff, dirtJuncBr, roughnessBase = 0.89f, bumpStrength = 0.40f, metalness = 0.0f, translucency = 0f, clampEdge = false)
            },
            Callable { make(MatId.WALL_CREAM, drawPlasterWallBitmap512(101, Color.rgb(186, 176, 158), false), rough = 0.80f, bump = 0.44f, metal = 0.02f, bumpScale = 3.3f) },
            Callable { make(MatId.WALL_WARM, drawPlasterWallBitmap512(202, Color.rgb(196, 176, 146), true), rough = 0.82f, bump = 0.46f, metal = 0.02f, bumpScale = 3.4f) },
            Callable { make(MatId.WALL_BRICK, drawBrickWallBitmap512(303), rough = 0.84f, bump = 0.50f, metal = 0.02f, bumpScale = 3.6f) },
            Callable { make(MatId.ROOF_SLATE, drawRoofTileBitmap512(404, 68, 72, 78, 34, 37, 42, ribbed = false, patina = false), rough = 0.68f, bump = 0.54f, metal = 0.05f, bumpScale = 3.6f) },
            Callable { make(MatId.ROOF_BROWN, drawRoofTileBitmap512(505, 124, 94, 68, 66, 48, 34, ribbed = true, patina = false), rough = 0.80f, bump = 0.54f, metal = 0.02f, bumpScale = 3.5f) },
            Callable { make(MatId.ROOF_TERRACOTTA, drawRoofTileBitmap512(606, 164, 126, 84, 96, 68, 42, ribbed = true, patina = false), rough = 0.78f, bump = 0.52f, metal = 0.02f, bumpScale = 3.5f) },
            Callable { make(MatId.ROOF_COPPER, drawRoofTileBitmap512(707, 86, 136, 122, 44, 78, 68, ribbed = true, patina = true), rough = 0.54f, bump = 0.40f, metal = 0.34f, bumpScale = 3.0f) },
            Callable { make(MatId.ROOF_THATCH, drawWheatBitmap(808, 384), rough = 0.86f, bump = 0.54f, metal = 0.02f, bumpScale = 3.4f) },
            Callable { make(MatId.TIMBER_DARK, drawTimberBitmap(909, 72, 53, 38), rough = 0.80f, bump = 0.44f, metal = 0.02f, bumpScale = 3.2f) },
            Callable { make(MatId.TIMBER_BARN, drawTimberBitmap(950, 104, 79, 55), rough = 0.82f, bump = 0.46f, metal = 0.02f, bumpScale = 3.2f) },
            Callable { make(MatId.CHIMNEY_BRICK, drawChimneyBitmap(990), rough = 0.84f, bump = 0.48f, metal = 0.02f, bumpScale = 3.4f) },
            Callable { make(MatId.STONE_LIGHT, drawAshlarStoneBitmap(1313), rough = 0.82f, bump = 0.50f, metal = 0.02f, bumpScale = 3.5f) },
            Callable { make(MatId.WHEAT_GOLD, drawWheatBitmap(1111, 512), rough = 0.78f, bump = 0.58f, metal = 0.02f, bumpScale = 4.0f, translucency = 0.46f) },
            Callable { make(MatId.WHEAT_BED, drawWheatBed1024(1144), rough = 0.86f, bump = 0.56f, metal = 0.0f, bumpScale = 4.2f, translucency = 0.14f) },
            Callable {
                val (bladesRgbBmp, bladesRgbaBuf) = createWheatBladesAlpha1024(1177)
                val bladesBr = deriveBumpRoughBitmap(bladesRgbBmp, roughBase = 0.68f, bumpScale = 4.4f)
                MaterialBitmapData(
                    mat = MatId.WHEAT_BLADES,
                    diffuseBmp = bladesRgbBmp,
                    bumpRoughBmp = bladesBr,
                    roughnessBase = 0.68f,
                    bumpStrength = 0.62f,
                    metalness = 0.02f,
                    translucency = 0.64f,
                    clampEdge = false,
                    straightRgbaBuf = bladesRgbaBuf
                )
            },
            Callable { make(MatId.CROP_SOIL, drawCropSoil1024(1244), rough = 0.88f, bump = 0.60f, metal = 0.0f, bumpScale = 4.6f, translucency = 0.0f) },
            Callable {
                val (cropRgbBmp, cropRgbaBuf) = createCropPlantsAlpha1024(1277)
                val cropBr = deriveBumpRoughBitmap(cropRgbBmp, roughBase = 0.72f, bumpScale = 4.2f)
                MaterialBitmapData(
                    mat = MatId.CROP_PLANTS,
                    diffuseBmp = cropRgbBmp,
                    bumpRoughBmp = cropBr,
                    roughnessBase = 0.72f,
                    bumpStrength = 0.56f,
                    metalness = 0.01f,
                    translucency = 0.52f,
                    clampEdge = false,
                    straightRgbaBuf = cropRgbaBuf
                )
            },
            Callable {
                make(
                    MatId.PASTURE_GROUND,
                    PasturePbrTextures.createPastureGround1024(1344),
                    rough = 0.84f,
                    bump = 0.56f,
                    metal = 0.0f,
                    bumpScale = 4.2f,
                    translucency = 0.16f
                )
            },
            Callable {
                val (grassRgbBmp, grassRgbaBuf) = PasturePbrTextures.createPastureGrassAlpha1024(1377)
                val grassBr = deriveBumpRoughBitmap(grassRgbBmp, roughBase = 0.68f, bumpScale = 4.0f)
                MaterialBitmapData(
                    mat = MatId.PASTURE_GRASS,
                    diffuseBmp = grassRgbBmp,
                    bumpRoughBmp = grassBr,
                    roughnessBase = 0.68f,
                    bumpStrength = 0.56f,
                    metalness = 0.01f,
                    translucency = 0.56f,
                    clampEdge = false,
                    straightRgbaBuf = grassRgbaBuf
                )
            },
            Callable {
                make(
                    MatId.PASTURE_TIMBER,
                    PasturePbrTextures.createPastureTimber512(1388),
                    rough = 0.80f,
                    bump = 0.56f,
                    metal = 0.02f,
                    bumpScale = 4.4f,
                    translucency = 0.0f
                )
            },
            Callable {
                val (woolDiff, woolBr) = PasturePbrTextures.createSheepWoolPbr1024(1399)
                MaterialBitmapData(
                    mat = MatId.SHEEP_WOOL,
                    diffuseBmp = woolDiff,
                    bumpRoughBmp = woolBr,
                    roughnessBase = 0.84f,
                    bumpStrength = 0.58f,
                    metalness = 0.01f,
                    translucency = 0.22f,
                    clampEdge = false
                )
            },
            Callable {
                val (garmentDiff, garmentRgbaBuf, garmentBr) = createVillagerGarmentPbr1024(1616, resources)
                MaterialBitmapData(
                    mat = MatId.VILLAGER_GARMENT,
                    diffuseBmp = garmentDiff,
                    bumpRoughBmp = garmentBr,
                    roughnessBase = 0.84f,
                    bumpStrength = 0.42f,
                    metalness = 0.03f,
                    translucency = 0.14f,
                    clampEdge = false,
                    straightRgbaBuf = garmentRgbaBuf
                )
            },
            Callable {
                val (headDiff, headBr) = createVillagerHeadPbr1024(1717, resources)
                MaterialBitmapData(
                    mat = MatId.VILLAGER_HEAD,
                    diffuseBmp = headDiff,
                    bumpRoughBmp = headBr,
                    roughnessBase = 0.54f,
                    bumpStrength = 0.36f,
                    metalness = 0.02f,
                    translucency = 0.42f,
                    clampEdge = false
                )
            },
            Callable {
                val (folDiff, folBr) = createTreeFoliageCorePbr512(1212, resources)
                MaterialBitmapData(
                    mat = MatId.FOLIAGE,
                    diffuseBmp = folDiff,
                    bumpRoughBmp = folBr,
                    roughnessBase = 0.64f,
                    bumpStrength = 0.56f,
                    metalness = 0.01f,
                    translucency = 0.52f,
                    clampEdge = false
                )
            },
            Callable {
                val (barkDiff, barkBr) = createTreeBarkPbr512(1218, resources)
                MaterialBitmapData(
                    mat = MatId.TREE_BARK,
                    diffuseBmp = barkDiff,
                    bumpRoughBmp = barkBr,
                    roughnessBase = 0.88f,
                    bumpStrength = 0.62f,
                    metalness = 0.01f,
                    translucency = 0f,
                    clampEdge = false
                )
            },
            Callable {
                val (leafDiff, leafRgbaBuf, leafBr) = createTreeLeavesAlphaPbr1024(1224, resources)
                MaterialBitmapData(
                    mat = MatId.TREE_LEAVES,
                    diffuseBmp = leafDiff,
                    bumpRoughBmp = leafBr,
                    roughnessBase = 0.56f,
                    bumpStrength = 0.56f,
                    metalness = 0.01f,
                    translucency = 0.64f,
                    clampEdge = true,
                    straightRgbaBuf = leafRgbaBuf
                )
            },
            Callable { make(MatId.CANVAS_COLOR, drawCanvasFabricBitmap(1414), rough = 0.84f, bump = 0.28f, metal = 0.01f, bumpScale = 2.4f, translucency = 0.16f) },
            Callable { make(MatId.SMOKE, drawSmokeBitmap(1515), rough = 0.96f, bump = 0.08f, metal = 0.0f, bumpScale = 1.2f) }
        )

        val workers = (Runtime.getRuntime().availableProcessors() - 1).coerceIn(2, 8)
        val pool = Executors.newFixedThreadPool(workers) { r ->
            Thread(r, "AnnoTexWorker").apply {
                isDaemon = true
                priority = Thread.NORM_PRIORITY
            }
        }
        return try {
            val futures = tasks.map { pool.submit(it) }
            val list = ArrayList<MaterialBitmapData>(tasks.size)
            for (f in futures) {
                list.add(f.get())
            }
            list
        } finally {
            pool.shutdownNow()
        }
    }

    private const val GL_TEXTURE_MAX_ANISOTROPY_EXT = 0x84FE
    private const val GL_MAX_TEXTURE_MAX_ANISOTROPY_EXT = 0x84FF

    fun queryMaxAnisotropy(): Float {
        val exts = GLES20.glGetString(GLES20.GL_EXTENSIONS) ?: return 1f
        if (!exts.contains("GL_EXT_texture_filter_anisotropic")) return 1f
        val buf = FloatArray(1)
        GLES20.glGetFloatv(GL_MAX_TEXTURE_MAX_ANISOTROPY_EXT, buf, 0)
        return kotlin.math.min(8f, buf[0].coerceAtLeast(1f))
    }

    fun uploadSingleMaterial(item: MaterialBitmapData, maxAniso: Float): MaterialGl {
        val useAniso = if (
            item.mat == MatId.GROUND ||
            item.mat == MatId.GROUND_DETAIL ||
            item.mat == MatId.DIRT_ROAD ||
            item.mat == MatId.DIRT_JUNCTION ||
            item.mat == MatId.WHEAT_GOLD ||
            item.mat == MatId.WHEAT_BED ||
            item.mat == MatId.WHEAT_BLADES ||
            item.mat == MatId.CROP_SOIL ||
            item.mat == MatId.CROP_PLANTS ||
            item.mat == MatId.PASTURE_GROUND ||
            item.mat == MatId.PASTURE_GRASS ||
            item.mat == MatId.PASTURE_TIMBER ||
            item.mat == MatId.SHEEP_WOOL ||
            item.mat == MatId.VILLAGER_GARMENT ||
            item.mat == MatId.VILLAGER_HEAD ||
            item.mat == MatId.FOLIAGE ||
            item.mat == MatId.TREE_BARK ||
            item.mat == MatId.TREE_LEAVES
        ) maxAniso else 1f
        val clampVOnly = item.mat == MatId.DIRT_ROAD ||
            item.mat == MatId.WHEAT_BLADES ||
            item.mat == MatId.CROP_PLANTS ||
            item.mat == MatId.PASTURE_GRASS ||
            item.mat == MatId.SHEEP_WOOL ||
            item.mat == MatId.VILLAGER_GARMENT ||
            item.mat == MatId.VILLAGER_HEAD
        val diffTex = if (item.straightRgbaBuf != null) {
            uploadStraightRgba(item.straightRgbaBuf, item.diffuseBmp.width, item.diffuseBmp.height, item.clampEdge, useAniso, clampVOnly)
        } else {
            uploadBitmap(item.diffuseBmp, item.clampEdge, useAniso, clampVOnly)
        }
        val brTex = uploadBitmap(item.bumpRoughBmp, item.clampEdge, useAniso, clampVOnly)
        return MaterialGl(
            diffuseTex = diffTex,
            bumpRoughTex = brTex,
            roughnessBase = item.roughnessBase,
            bumpStrength = item.bumpStrength,
            metalness = item.metalness,
            translucency = item.translucency,
            clampEdge = item.clampEdge
        )
    }

    fun uploadMaterials(bitmaps: List<MaterialBitmapData>): Map<MatId, MaterialGl> {
        val maxAniso = queryMaxAnisotropy()
        val map = LinkedHashMap<MatId, MaterialGl>(bitmaps.size)
        for (item in bitmaps) {
            map[item.mat] = uploadSingleMaterial(item, maxAniso)
        }
        return map
    }

    private fun uploadStraightRgba(buf: ByteBuffer, w: Int, h: Int, clampEdge: Boolean, maxAniso: Float, clampVOnly: Boolean): Int {
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        val id = ids[0]
        val wrapS = if (clampEdge) GLES20.GL_CLAMP_TO_EDGE else GLES20.GL_REPEAT
        val wrapT = if (clampEdge || clampVOnly) GLES20.GL_CLAMP_TO_EDGE else GLES20.GL_REPEAT
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, id)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, wrapS)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, wrapT)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        if (maxAniso > 1.0f) {
            GLES20.glTexParameterf(GLES20.GL_TEXTURE_2D, GL_TEXTURE_MAX_ANISOTROPY_EXT, maxAniso)
        }
        buf.position(0)
        GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, w, h, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, buf)
        GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
        return id
    }

    private fun uploadBitmap(bmp: Bitmap, clampEdge: Boolean, maxAniso: Float = 1f, clampVOnly: Boolean = false): Int {
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        val id = ids[0]
        val wrapS = if (clampEdge) GLES20.GL_CLAMP_TO_EDGE else GLES20.GL_REPEAT
        val wrapT = if (clampEdge || clampVOnly) GLES20.GL_CLAMP_TO_EDGE else GLES20.GL_REPEAT
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, id)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, wrapS)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, wrapT)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        if (maxAniso > 1.0f) {
            GLES20.glTexParameterf(GLES20.GL_TEXTURE_2D, GL_TEXTURE_MAX_ANISOTROPY_EXT, maxAniso)
        }
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
        GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
        return id
    }

    // 3x3 Sobel normal derivation (R=dX, G=dY) + roughness (B), capped at 1024px for ground map speed
    private fun deriveBumpRoughBitmap(src: Bitmap, roughBase: Float, bumpScale: Float): Bitmap {
        val needsDownsample = src.width > 1024
        val workBmp = if (needsDownsample) Bitmap.createScaledBitmap(src, 1024, 1024, true) else src
        val w = workBmp.width
        val h = workBmp.height
        val px = IntArray(w * h)
        workBmp.getPixels(px, 0, w, 0, 0, w, h)
        if (needsDownsample) workBmp.recycle()

        val lum = FloatArray(w * h)
        val inv255 = 1f / 255f
        for (i in px.indices) {
            val c = px[i]
            lum[i] = (((c shr 16) and 0xFF) * 0.299f + ((c shr 8) and 0xFF) * 0.587f + (c and 0xFF) * 0.114f) * inv255
        }
        val out = IntArray(w * h)
        val scale = bumpScale * 0.30f
        for (y in 0 until h) {
            val ym = if (y > 0) y - 1 else h - 1
            val yp = if (y + 1 < h) y + 1 else 0
            val row = y * w; val rowM = ym * w; val rowP = yp * w
            for (x in 0 until w) {
                val xm = if (x > 0) x - 1 else w - 1
                val xp = if (x + 1 < w) x + 1 else 0
                val dx = (
                    (lum[rowM + xp] + 2f * lum[row + xp] + lum[rowP + xp]) -
                    (lum[rowM + xm] + 2f * lum[row + xm] + lum[rowP + xm])
                ) * scale
                val dy = (
                    (lum[rowP + xm] + 2f * lum[rowP + x] + lum[rowP + xp]) -
                    (lum[rowM + xm] + 2f * lum[rowM + x] + lum[rowM + xp])
                ) * scale
                val nx = ((dx * 0.5f + 0.5f).coerceIn(0f, 1f) * 255f).toInt()
                val ny = ((dy * 0.5f + 0.5f).coerceIn(0f, 1f) * 255f).toInt()
                val rgh = ((roughBase + (1f - lum[row + x]) * 0.22f).coerceIn(0.14f, 0.98f) * 255f).toInt()
                out[row + x] = (0xFF shl 24) or (nx shl 16) or (ny shl 8) or rgh
            }
        }
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        bmp.setPixels(out, 0, w, 0, 0, w, h)
        return bmp
    }

    // Seamless 256x256 micro-detail overlay for close-up grass blades, gravel, and soil texture on ground
    private fun drawGroundMicroDetailBitmap(seed: Int): Bitmap {
        val s = 256
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = FastRng(seed)
        c.drawColor(Color.rgb(218, 218, 216))

        for (i in 0 until 260) {
            val v = 192 + rng.nextInt(54)
            p.color = Color.argb(62, v, v, v)
            val cx = rng.nextFloat() * s; val cy = rng.nextFloat() * s
            val rx = 6f + rng.nextFloat() * 14f; val ry = 5f + rng.nextFloat() * 12f
            for (ox in -1..1) for (oy in -1..1) {
                val px = cx + ox * s; val py = cy + oy * s
                if (px + rx >= 0 && px - rx <= s && py + ry >= 0 && py - ry <= s) {
                    c.drawOval(RectF(px - rx, py - ry, px + rx, py + ry), p)
                }
            }
        }
        for (i in 0 until 1800) {
            val v = 160 + rng.nextInt(92)
            p.color = Color.argb(95, v, v, v)
            val x = rng.nextFloat() * s; val y = rng.nextFloat() * s
            c.drawRect(x, y, x + 1.5f + rng.nextFloat() * 2.5f, y + 1.5f + rng.nextFloat() * 2.5f, p)
        }
        return bmp
    }

    // 1. High-Precision 512x512 Photorealistic Anno 1800 Weathered Stone-Plaster / Half-Timbered Wall + Multi-Pane Sash Windows
    private fun drawPlasterWallBitmap512(seed: Int, plasterColor: Int, halfTimber: Boolean): Bitmap {
        val s = 512
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = FastRng(seed)

        c.drawColor(plasterColor)

        val br = if (halfTimber) 196 else 186
        val bg = if (halfTimber) 176 else 176
        val bb = if (halfTimber) 146 else 158

        // Realistic aged lime-stucco mottling, subtle masonry ghosts & rain-drip patina
        for (i in 0 until 620) {
            val d = ((rng.nextFloat() - 0.5f) * 30f).toInt()
            p.color = Color.argb(46, (br + d).coerceIn(0, 255), (bg + d).coerceIn(0, 255), (bb + d).coerceIn(0, 255))
            c.drawCircle(rng.nextFloat() * s, rng.nextFloat() * s, 5f + rng.nextFloat() * 24f, p)
        }
        // Subtle weathered plaster grain & vertical damp weathering
        for (i in 0 until 1400) {
            val v = 135 + rng.nextInt(70)
            p.color = Color.argb(30, v, (v * 0.95f).toInt(), (v * 0.86f).toInt())
            val x = rng.nextFloat() * s; val y = rng.nextFloat() * 420f
            c.drawRect(x, y, x + 2.0f + rng.nextFloat() * 3.5f, y + 1.5f + rng.nextFloat() * 5.0f, p)
        }

        // Weathered Cut-Stone Ashlar Foundation Plinth (bottom 18%)
        p.color = Color.rgb(94, 88, 78)
        c.drawRect(0f, 418f, s.toFloat(), s.toFloat(), p)
        for (row in 0 until 4) {
            val y = 420f + row * 23f
            val off = (row % 2) * 34f
            for (col in -1 until 9) {
                val x = col * 68f + off
                val v = 114 + rng.nextInt(32)
                p.color = Color.rgb(v, (v * 0.95f).toInt(), (v * 0.87f).toInt())
                c.drawRect(x + 1.8f, y + 1.8f, x + 66.2f, y + 21.2f, p)
                p.color = Color.argb(40, 240, 234, 220)
                c.drawRect(x + 2f, y + 2f, x + 66f, y + 4.5f, p)
            }
        }
        // Stone plinth cap ledge + under-ledge shadow
        p.color = Color.rgb(154, 146, 132)
        c.drawRect(0f, 412f, s.toFloat(), 420f, p)
        p.color = Color.argb(85, 22, 18, 14)
        c.drawRect(0f, 420f, s.toFloat(), 426f, p)

        // Subtle mid-story stone string-course or dark weathered oak half-timber beams
        if (halfTimber) {
            val timber = Color.rgb(74, 55, 39)
            val timberHi = Color.rgb(98, 74, 52)
            p.color = timber
            // Horizontal story beams
            c.drawRect(0f, 0f, s.toFloat(), 20f, p)
            c.drawRect(0f, 212f, s.toFloat(), 230f, p)
            c.drawRect(0f, 398f, s.toFloat(), 414f, p)
            // Vertical structural timber posts
            for (vx in floatArrayOf(0f, 164f, 336f, 496f)) {
                c.drawRect(vx, 0f, vx + 16f, 414f, p)
            }
            // Diagonal corner braces (authentic Anno 1800 farmer cottage framing)
            p.style = Paint.Style.STROKE
            p.strokeWidth = 11f
            c.drawLine(14f, 214f, 66f, 148f, p)
            c.drawLine(498f, 214f, 446f, 148f, p)
            c.drawLine(14f, 400f, 62f, 334f, p)
            c.drawLine(498f, 400f, 450f, 334f, p)
            p.style = Paint.Style.FILL
            p.color = timberHi
            c.drawRect(0f, 213f, s.toFloat(), 216f, p)
        } else {
            // Urban stone-plaster house: dressed stone cornice, mid-story string-course & corner quoins
            p.color = Color.rgb(148, 140, 126)
            c.drawRect(0f, 0f, s.toFloat(), 16f, p)
            c.drawRect(0f, 214f, s.toFloat(), 226f, p)
            p.color = Color.argb(72, 24, 20, 16)
            c.drawRect(0f, 16f, s.toFloat(), 24f, p)
            c.drawRect(0f, 226f, s.toFloat(), 232f, p)
            // Alternating dressed ashlar corner quoins on left/right edges
            for (q in 0 until 12) {
                val qy = 24f + q * 32f
                val qw = if (q % 2 == 0) 24f else 15f
                p.color = Color.rgb(162, 154, 138)
                c.drawRect(0f, qy + 1.5f, qw, qy + 30.5f, p)
                c.drawRect(s - qw, qy + 1.5f, s.toFloat(), qy + 30.5f, p)
            }
        }

        // Crisp 19th-Century Multi-Pane Sash Windows (3 columns x 2 stories) with cream frames, dark glass & stone sills
        val winCols = floatArrayOf(58f, 224f, 390f)
        val winRows = floatArrayOf(64f, 268f)
        val winW = 64f
        val winH = 98f
        for (wy in winRows) {
            for (wx in winCols) {
                // Dressed stone lintel & projecting sill
                p.color = Color.rgb(168, 160, 146)
                c.drawRect(wx - 10f, wy - 14f, wx + winW + 10f, wy - 3f, p)
                c.drawRect(wx - 10f, wy + winH + 2f, wx + winW + 10f, wy + winH + 12f, p)
                p.color = Color.argb(90, 22, 18, 14)
                c.drawRect(wx - 8f, wy + winH + 12f, wx + winW + 8f, wy + winH + 19f, p)

                // Dark recessed timber casing + pale cream sash outer frame
                p.color = Color.rgb(52, 42, 34)
                c.drawRect(wx - 3f, wy - 3f, wx + winW + 3f, wy + winH + 3f, p)
                p.color = Color.rgb(218, 212, 198)
                c.drawRect(wx, wy, wx + winW, wy + winH, p)

                // Deep reflective Victorian glass panes (subtle cool-slate sky sheen at top, dark interior below)
                p.shader = LinearGradient(
                    wx, wy + 5f, wx, wy + winH - 5f,
                    Color.rgb(46, 56, 66), Color.rgb(22, 26, 30), Shader.TileMode.CLAMP
                )
                c.drawRect(wx + 5f, wy + 5f, wx + winW - 5f, wy + winH - 5f, p)
                p.shader = null

                // Subtle diagonal window glass specular gleam
                p.color = Color.argb(38, 196, 212, 224)
                c.drawRect(wx + 7f, wy + 7f, wx + 24f, wy + 34f, p)

                // Crisp 6-pane cream sash muntin bars
                p.color = Color.rgb(214, 208, 194)
                c.drawRect(wx + winW * 0.5f - 2.2f, wy + 3f, wx + winW * 0.5f + 2.2f, wy + winH - 3f, p)
                c.drawRect(wx + 3f, wy + winH * 0.35f - 2f, wx + winW - 3f, wy + winH * 0.35f + 2f, p)
                c.drawRect(wx + 3f, wy + winH * 0.68f - 2f, wx + winW - 3f, wy + winH * 0.68f + 2f, p)

                // Optional subtle weathered dark-timber side shutters on farmer cottages
                if (halfTimber) {
                    p.color = Color.rgb(68, 54, 42)
                    c.drawRect(wx - 15f, wy, wx - 4f, wy + winH, p)
                    c.drawRect(wx + winW + 4f, wy, wx + winW + 15f, wy + winH, p)
                }
            }
        }

        // Subtle dark under-eave occlusion & lower ground splash weathering
        p.shader = LinearGradient(0f, 0f, 0f, 44f, Color.argb(72, 20, 16, 12), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, s.toFloat(), 44f, p)
        p.shader = LinearGradient(0f, 360f, 0f, 418f, Color.TRANSPARENT, Color.argb(60, 48, 40, 30), Shader.TileMode.CLAMP)
        c.drawRect(0f, 360f, s.toFloat(), 418f, p)
        p.shader = null
        return bmp
    }

    // 2. High-Precision 512x512 Photorealistic Anno 1800 Weathered Red-Brown Worker Brick Wall + Cream Sash Windows
    private fun drawBrickWallBitmap512(seed: Int): Bitmap {
        val s = 512
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = FastRng(seed)

        // Aged pale-grey lime mortar bed
        c.drawColor(Color.rgb(122, 114, 102))
        val bh = 14f; val bw = 34f
        for (row in 0 until (s / bh).toInt()) {
            val y = row * bh
            val off = (row % 2) * (bw * 0.5f)
            for (col in -1 until (s / bw).toInt() + 1) {
                val x = col * bw + off
                val d = ((rng.nextFloat() - 0.5f) * 34f).toInt()
                val darkBrick = rng.nextFloat() < 0.16f
                val rBase = if (darkBrick) 98 else 128
                val gBase = if (darkBrick) 62 else 78
                val bBase = if (darkBrick) 50 else 60
                p.color = Color.rgb(
                    (rBase + d).coerceIn(56, 174),
                    (gBase + (d * 0.72f).toInt()).coerceIn(38, 126),
                    (bBase + (d * 0.58f).toInt()).coerceIn(32, 102)
                )
                c.drawRect(x + 1.4f, y + 1.4f, x + bw - 1.4f, y + bh - 1.4f, p)
                p.color = Color.argb(30, 232, 200, 176)
                c.drawRect(x + 1.6f, y + 1.5f, x + bw - 1.6f, y + 3.4f, p)
            }
        }

        // Weathered ashlar stone foundation plinth at base
        p.color = Color.rgb(92, 86, 78)
        c.drawRect(0f, 422f, s.toFloat(), s.toFloat(), p)
        for (row in 0 until 4) {
            val y = 424f + row * 22f
            val off = (row % 2) * 36f
            for (col in -1 until 8) {
                val x = col * 72f + off
                val v = 116 + rng.nextInt(28)
                p.color = Color.rgb(v, (v * 0.95f).toInt(), (v * 0.88f).toInt())
                c.drawRect(x + 1.8f, y + 1.8f, x + 70.2f, y + 20.2f, p)
            }
        }

        // Dressed pale-stone cornice, mid-story belt course & alternating stone corner quoins
        p.color = Color.rgb(168, 160, 146)
        c.drawRect(0f, 0f, s.toFloat(), 16f, p)
        c.drawRect(0f, 214f, s.toFloat(), 228f, p)
        c.drawRect(0f, 414f, s.toFloat(), 424f, p)
        p.color = Color.argb(85, 22, 18, 14)
        c.drawRect(0f, 16f, s.toFloat(), 23f, p)
        c.drawRect(0f, 228f, s.toFloat(), 235f, p)
        for (q in 0 until 12) {
            val qy = 22f + q * 32f
            val qw = if (q % 2 == 0) 24f else 14f
            p.color = Color.rgb(164, 156, 142)
            c.drawRect(0f, qy + 1.5f, qw, qy + 30.5f, p)
            c.drawRect(s - qw, qy + 1.5f, s.toFloat(), qy + 30.5f, p)
        }

        // Iconic high-contrast cream-framed 6-pane Victorian sash windows with pale stone lintels & sills
        for (wx in floatArrayOf(58f, 224f, 390f)) {
            for (wy in floatArrayOf(64f, 268f)) {
                val winW = 64f; val winH = 98f
                // Dressed pale-stone lintel + keystone + projecting sill
                p.color = Color.rgb(176, 168, 152)
                c.drawRect(wx - 10f, wy - 15f, wx + winW + 10f, wy - 2f, p)
                c.drawRect(wx + winW * 0.5f - 8f, wy - 18f, wx + winW * 0.5f + 8f, wy - 1f, p)
                c.drawRect(wx - 10f, wy + winH + 2f, wx + winW + 10f, wy + winH + 12f, p)
                p.color = Color.argb(95, 20, 16, 12)
                c.drawRect(wx - 8f, wy + winH + 12f, wx + winW + 8f, wy + winH + 19f, p)

                // Crisp cream sash frame + dark reflective 6-pane glass
                p.color = Color.rgb(220, 214, 200)
                c.drawRect(wx, wy, wx + winW, wy + winH, p)
                p.shader = LinearGradient(
                    wx, wy + 5f, wx, wy + winH - 5f,
                    Color.rgb(44, 54, 64), Color.rgb(20, 24, 28), Shader.TileMode.CLAMP
                )
                c.drawRect(wx + 5f, wy + 5f, wx + winW - 5f, wy + winH - 5f, p)
                p.shader = null
                p.color = Color.argb(36, 196, 212, 224)
                c.drawRect(wx + 7f, wy + 7f, wx + 24f, wy + 34f, p)
                p.color = Color.rgb(218, 212, 198)
                c.drawRect(wx + winW * 0.5f - 2.2f, wy + 3f, wx + winW * 0.5f + 2.2f, wy + winH - 3f, p)
                c.drawRect(wx + 3f, wy + winH * 0.35f - 2f, wx + winW - 3f, wy + winH * 0.35f + 2f, p)
                c.drawRect(wx + 3f, wy + winH * 0.68f - 2f, wx + winW - 3f, wy + winH * 0.68f + 2f, p)
            }
        }

        // Subtle soot/rain patina along eaves & corners
        p.shader = LinearGradient(0f, 0f, 0f, 48f, Color.argb(72, 18, 14, 12), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, s.toFloat(), 48f, p)
        p.shader = null
        return bmp
    }

    // 3. High-Precision 512x512 Photorealistic Anno 1800 Slate Shingles, Weathered Clay Roof Tiles & Patinated Copper
    private fun drawRoofTileBitmap512(
        seed: Int,
        br: Int, bg: Int, bb: Int,
        dr: Int, dg: Int, db: Int,
        ribbed: Boolean,
        patina: Boolean
    ): Bitmap {
        val s = 512
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = FastRng(seed)

        c.drawColor(Color.rgb(dr, dg, db))
        val rows = if (patina) 10 else 24
        val cols = if (patina) 14 else 18
        val rh = s.toFloat() / rows; val cw = s.toFloat() / cols

        for (r in 0 until rows) {
            val y = r * rh
            val off = if (patina) 0f else (r % 2) * (cw * 0.5f)
            for (col in -1..cols) {
                val x = col * cw + off
                val d = ((rng.nextFloat() - 0.5f) * 24f).toInt()
                p.color = Color.rgb(
                    (br + d).coerceIn(18, 232),
                    (bg + (d * 0.92f).toInt()).coerceIn(18, 224),
                    (bb + (d * 0.88f).toInt()).coerceIn(16, 218)
                )
                c.drawRect(x + 1.2f, y + 1.6f, x + cw - 1.2f, y + rh - 1.2f, p)
                if (patina) {
                    // Raised standing-seam oxidized copper batten ribs
                    p.color = Color.argb(66, 152, 204, 188)
                    c.drawRect(x + 1.5f, y, x + 5.5f, y + rh, p)
                    p.color = Color.argb(80, 28, 52, 46)
                    c.drawRect(x + cw - 3.5f, y, x + cw - 0.8f, y + rh, p)
                } else if (ribbed) {
                    // Overlapping rounded European clay/wood roof tiles
                    p.color = Color.argb(44, 245, 228, 198)
                    c.drawRect(x + 2.5f, y + 2.2f, x + 2.5f + cw * 0.34f, y + rh - 2.2f, p)
                    p.color = Color.argb(72, 28, 18, 12)
                    c.drawRect(x + cw - 3.6f, y + 1.6f, x + cw - 1.2f, y + rh - 1.2f, p)
                } else {
                    // Crisp beveled dark charcoal-slate shingles with pale mineral edge catchlight
                    p.color = Color.argb(38, 178, 186, 196)
                    c.drawRect(x + 2.0f, y + rh - 4.0f, x + cw - 2.0f, y + rh - 1.6f, p)
                    p.color = Color.argb(66, 16, 18, 22)
                    c.drawRect(x + cw - 2.6f, y + 1.6f, x + cw - 0.8f, y + rh - 1.2f, p)
                }
            }
            // Crisp overlapping shingle course shadow line
            p.color = Color.argb(122, 16, 14, 14)
            c.drawRect(0f, y, s.toFloat(), y + 2.4f, p)
        }

        if (patina) {
            // Natural verdigris patina streaks along oxidized copper panels
            for (i in 0 until 75) {
                p.color = Color.argb(46, 128, 188, 170)
                val sx = rng.nextFloat() * s
                val sy = rng.nextFloat() * s
                c.drawRect(sx, sy, sx + 6f + rng.nextFloat() * 12f, sy + 18f + rng.nextFloat() * 44f, p)
            }
        } else {
            // Subtle aged lichen, dust & soot weathering across roof slopes
            for (i in 0 until 95) {
                p.color = if (rng.nextFloat() < 0.55f) Color.argb(26, 138, 144, 118) else Color.argb(30, 32, 28, 24)
                c.drawCircle(rng.nextFloat() * s, rng.nextFloat() * s, 5f + rng.nextFloat() * 18f, p)
            }
        }
        return bmp
    }

    // 4. Weathered Dressed Ashlar Limestone / Gable Coping & Plinth Blocks (256x256)
    private fun drawAshlarStoneBitmap(seed: Int): Bitmap {
        val s = 256
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = FastRng(seed)

        c.drawColor(Color.rgb(112, 106, 96))
        val rows = 9; val cols = 5
        val rh = s.toFloat() / rows; val cw = s.toFloat() / cols
        for (r in 0 until rows) {
            val y = r * rh
            val off = (r % 2) * (cw * 0.5f)
            for (col in -1..cols) {
                val x = col * cw + off
                val v = 148 + rng.nextInt(38)
                p.color = Color.rgb(v.coerceAtMost(212), (v * 0.96f).toInt().coerceAtMost(204), (v * 0.88f).toInt().coerceAtMost(188))
                c.drawRect(x + 1.5f, y + 1.5f, x + cw - 1.5f, y + rh - 1.5f, p)
                p.color = Color.argb(42, 244, 240, 228)
                c.drawRect(x + 2.0f, y + 1.8f, x + cw - 2.0f, y + 4.2f, p)
            }
        }
        for (i in 0 until 420) {
            val v = 112 + rng.nextInt(72)
            p.color = Color.argb(46, v, (v * 0.95f).toInt(), (v * 0.86f).toInt())
            val x = rng.nextFloat() * s; val y = rng.nextFloat() * s
            c.drawRect(x, y, x + 2.2f, y + 2.2f, p)
        }
        return bmp
    }

    // 5. Timber Planks (256x256)
    private fun drawTimberBitmap(seed: Int, br: Int, bg: Int, bb: Int): Bitmap {
        val s = 256
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = FastRng(seed)

        c.drawColor(Color.rgb(br, bg, bb))
        val planks = 14
        val ph = s.toFloat() / planks
        for (i in 0 until planks) {
            val y = i * ph
            val d = ((rng.nextFloat() - 0.5f) * 24f).toInt()
            p.color = Color.rgb((br + d).coerceIn(20, 200), (bg + (d * 0.8f).toInt()).coerceIn(16, 175), (bb + (d * 0.6f).toInt()).coerceIn(12, 150))
            c.drawRect(0f, y + 1.2f, s.toFloat(), y + ph - 0.8f, p)
            p.style = Paint.Style.STROKE
            p.strokeWidth = 1f
            p.color = Color.argb(72, 34, 22, 12)
            for (g in 0 until 5) {
                val gy = y + 2f + rng.nextFloat() * (ph - 4f)
                c.drawLine(0f, gy, s.toFloat(), gy + (rng.nextFloat() - 0.5f) * 2.5f, p)
            }
            p.style = Paint.Style.FILL
            p.color = Color.argb(150, 20, 12, 8)
            c.drawRect(0f, y, s.toFloat(), y + 1.4f, p)
        }
        return bmp
    }

    // 6. Photorealistic Seamless Golden Rice/Wheat Stalk & Drooping Grain-Ear Texture (512x512)
    private fun drawWheatBitmap(seed: Int, s: Int): Bitmap {
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = FastRng(seed)
        val sf = s.toFloat()

        // Deep warm soil-stubble shadow base for authentic stalk depth
        c.drawColor(Color.rgb(122, 94, 38))
        p.style = Paint.Style.FILL
        // Organic wind-dappled warm gold & shadow-amber underlayer (wrapped seamlessly)
        for (i in 0 until 220) {
            val cx = rng.nextFloat() * sf
            val cy = rng.nextFloat() * sf
            val rx = (18f + rng.nextFloat() * 38f) * (sf / 512f)
            val ry = (10f + rng.nextFloat() * 22f) * (sf / 512f)
            p.color = if (rng.nextFloat() > 0.45f) Color.argb(46, 208, 168, 66) else Color.argb(48, 86, 64, 24)
            for (ox in floatArrayOf(-sf, 0f, sf)) {
                for (oy in floatArrayOf(-sf, 0f, sf)) {
                    if (cx + ox + rx >= 0f && cx + ox - rx <= sf && cy + oy + ry >= 0f && cy + oy - ry <= sf) {
                        c.drawOval(RectF(cx + ox - rx, cy + oy - ry, cx + ox + rx, cy + oy + ry), p)
                    }
                }
            }
        }

        val scale = sf / 512f
        fun drawWrappedLine(x0: Float, y0: Float, x1: Float, y1: Float) {
            for (ox in floatArrayOf(-sf, 0f, sf)) {
                for (oy in floatArrayOf(-sf, 0f, sf)) {
                    val ax = x0 + ox; val ay = y0 + oy; val bx = x1 + ox; val by = y1 + oy
                    if ((ax >= -24f && ax <= sf + 24f && ay >= -24f && ay <= sf + 24f) ||
                        (bx >= -24f && bx <= sf + 24f && by >= -24f && by <= sf + 24f)
                    ) {
                        c.drawLine(ax, ay, bx, by, p)
                    }
                }
            }
        }

        // Layer 1: Deep lower shadow stems & dry golden straw depth
        val darkTones = intArrayOf(
            Color.rgb(118, 90, 32), Color.rgb(138, 106, 40), Color.rgb(154, 120, 46), Color.rgb(104, 78, 28)
        )
        p.style = Paint.Style.STROKE
        p.strokeCap = Paint.Cap.ROUND
        val n1 = (2400 * scale * scale).toInt().coerceAtLeast(1400)
        for (i in 0 until n1) {
            val x = rng.nextFloat() * sf
            val y = rng.nextFloat() * sf
            val len = (14f + rng.nextFloat() * 24f) * scale
            val lean = (3.5f + sin((y / sf) * 12.566f + (x / sf) * 6.283f) * 4.5f) * scale
            p.color = darkTones[rng.nextInt(darkTones.size)]
            p.strokeWidth = (1.1f + rng.nextFloat() * 1.1f) * scale
            drawWrappedLine(x, y, x + lean, y - len)
        }

        // Layer 2: Dense mid-height arching honey-gold rice/wheat stalks
        val midTones = intArrayOf(
            Color.rgb(192, 154, 58), Color.rgb(210, 174, 72), Color.rgb(176, 138, 48),
            Color.rgb(222, 188, 86), Color.rgb(164, 130, 44)
        )
        val n2 = (3400 * scale * scale).toInt().coerceAtLeast(2000)
        for (i in 0 until n2) {
            val x = rng.nextFloat() * sf
            val y = rng.nextFloat() * sf
            val len = (12f + rng.nextFloat() * 22f) * scale
            val wave = sin((y / sf) * 12.566f + (x / sf) * 6.283f)
            val leanMid = (2.6f + wave * 3.0f) * scale
            val leanTop = (5.8f + wave * 5.2f) * scale
            p.color = midTones[rng.nextInt(midTones.size)]
            p.strokeWidth = (0.85f + rng.nextFloat() * 0.95f) * scale
            drawWrappedLine(x, y, x + leanMid, y - len * 0.58f)
            drawWrappedLine(x + leanMid, y - len * 0.58f, x + leanTop, y - len)
        }

        // Layer 3: Sunlit heavy drooping grain ears (벼 이삭) & crisp golden-cream highlights
        val earTones = intArrayOf(
            Color.rgb(236, 206, 108), Color.rgb(246, 224, 134), Color.rgb(224, 190, 88), Color.rgb(242, 214, 118)
        )
        val n3 = (2100 * scale * scale).toInt().coerceAtLeast(1200)
        for (i in 0 until n3) {
            val x = rng.nextFloat() * sf
            val y = rng.nextFloat() * sf
            val wave = sin((y / sf) * 12.566f + (x / sf) * 6.283f)
            val earLen = (6.5f + rng.nextFloat() * 7.5f) * scale
            val dx = (4.2f + wave * 2.8f + (rng.nextFloat() - 0.5f) * 2.2f) * scale
            val dy = (-3.2f + rng.nextFloat() * 2.4f) * scale
            // Plump grain ear body
            p.color = earTones[rng.nextInt(earTones.size)]
            p.strokeWidth = (1.65f + rng.nextFloat() * 1.05f) * scale
            drawWrappedLine(x, y, x + dx * 0.65f, y + dy * 0.55f)
            // Fine golden awn whisker tip
            p.color = Color.rgb(250, 232, 152)
            p.strokeWidth = 0.72f * scale
            drawWrappedLine(x + dx * 0.65f, y + dy * 0.55f, x + dx + earLen * 0.35f, y + dy + 1.4f * scale)
        }
        p.style = Paint.Style.FILL
        return bmp
    }

    // 6b. Ultra-High-Resolution 1024x1024 Seamless Paddy Furrow Soil, Stubble Roots & Fallen Golden Straw Bed
    private fun drawWheatBed1024(seed: Int): Bitmap {
        val s = 1024
        val sf = s.toFloat()
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = FastRng(seed)

        // Rich warm harvest-season paddy earth & golden stubble base (zero harsh horizontal stripe lines!)
        c.drawColor(Color.rgb(124, 98, 42))
        for (i in 0 until 260) {
            val ox = rng.nextFloat() * sf
            val oy = rng.nextFloat() * sf
            val rx = 28f + rng.nextFloat() * 74f
            val ry = 22f + rng.nextFloat() * 62f
            p.color = when (rng.nextInt(4)) {
                0 -> Color.argb(46, 158, 126, 52)
                1 -> Color.argb(42, 102, 80, 34)
                2 -> Color.argb(40, 174, 140, 58)
                else -> Color.argb(38, 114, 90, 38)
            }
            for (wx in floatArrayOf(-sf, 0f, sf)) {
                for (wy in floatArrayOf(-sf, 0f, sf)) {
                    if (ox + wx + rx >= 0f && ox + wx - rx <= sf && oy + wy + ry >= 0f && oy + wy - ry <= sf) {
                        c.drawOval(RectF(ox + wx - rx, oy + wy - ry, ox + wx + rx, oy + wy + ry), p)
                    }
                }
            }
        }
        val numRows = 8
        val rowH = sf / numRows

        // Subtle organic soil clods, moist earth patches & golden stubble shadows (wrapped seamlessly)
        for (i in 0 until 2600) {
            val x = rng.nextFloat() * sf
            val y = rng.nextFloat() * sf
            val rx = 2.5f + rng.nextFloat() * 7.5f
            val ry = 1.8f + rng.nextFloat() * 4.5f
            p.color = when (rng.nextInt(4)) {
                0 -> Color.argb(72, 58, 44, 20)
                1 -> Color.argb(66, 132, 104, 42)
                2 -> Color.argb(58, 178, 144, 56)
                else -> Color.argb(62, 82, 66, 30)
            }
            c.drawOval(RectF(x - rx, y - ry, x + rx, y + ry), p)
        }

        // Dense crossed fallen golden straw & rooted stubble stems along the furrow ridges
        val strawTones = intArrayOf(
            Color.rgb(186, 148, 56), Color.rgb(214, 178, 74), Color.rgb(152, 120, 44),
            Color.rgb(232, 198, 92), Color.rgb(122, 94, 34), Color.rgb(198, 162, 62)
        )
        p.style = Paint.Style.STROKE
        p.strokeCap = Paint.Cap.ROUND
        for (i in 0 until 12500) {
            val rowIdx = rng.nextInt(numRows)
            val y = (rowIdx + 0.14f + rng.nextFloat() * 0.78f) * rowH
            val x = rng.nextFloat() * sf
            val ang = (rng.nextFloat() - 0.5f) * 2.2f
            val len = 10f + rng.nextFloat() * 26f
            val dx = cos(ang) * len
            val dy = sin(ang) * len * 0.65f
            p.color = strawTones[rng.nextInt(strawTones.size)]
            p.strokeWidth = 1.1f + rng.nextFloat() * 1.6f
            for (ox in floatArrayOf(-sf, 0f, sf)) {
                if ((x + ox >= -32f && x + ox <= sf + 32f) || (x + dx + ox >= -32f && x + dx + ox <= sf + 32f)) {
                    c.drawLine(x + ox, y, x + dx + ox, y + dy, p)
                }
            }
        }
        p.style = Paint.Style.FILL
        return bmp
    }

    // 6c. Ultra-High-Precision 1024x1024 Alpha-Cutout Botanical Golden Rice/Wheat Stalks & Heavy Drooping Grain Ears (벼 이삭)
    //     Uses golden-straw RGB pre-bleed + straight RGBA ByteBuffer so mipmaps NEVER produce dark halos!
    private fun createWheatBladesAlpha1024(seed: Int): Pair<Bitmap, ByteBuffer> {
        val s = 1024
        val sf = s.toFloat()
        val rgbBmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val maskBmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val rc = Canvas(rgbBmp)
        val mc = Canvas(maskBmp)
        val rp = Paint(Paint.ANTI_ALIAS_FLAG)
        val mp = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = FastRng(seed)

        // Pre-bleed transparent background with warm sunlit golden-straw RGB so mipmap edges stay glowing gold!
        rc.drawColor(Color.rgb(208, 172, 68))
        mc.drawColor(Color.BLACK)

        rp.strokeCap = Paint.Cap.ROUND
        mp.strokeCap = Paint.Cap.ROUND
        mp.color = Color.WHITE

        fun strokeWrappedPath(pathBuilder: (Float) -> Path, color: Int, width: Float) {
            rp.style = Paint.Style.STROKE
            mp.style = Paint.Style.STROKE
            rp.color = color
            rp.strokeWidth = width
            mp.strokeWidth = width
            for (ox in floatArrayOf(-sf, 0f, sf)) {
                val p = pathBuilder(ox)
                rc.drawPath(p, rp)
                mc.drawPath(p, mp)
            }
        }

        fun drawWrappedKernel(cx: Float, cy: Float, rx: Float, ry: Float, deg: Float, color: Int) {
            rp.style = Paint.Style.FILL
            mp.style = Paint.Style.FILL
            rp.color = color
            for (ox in floatArrayOf(-sf, 0f, sf)) {
                val x = cx + ox
                if (x < -40f || x > sf + 40f) continue
                rc.save(); rc.translate(x, cy); rc.rotate(deg)
                rc.drawOval(RectF(-rx, -ry, rx, ry), rp)
                rc.restore()
                mc.save(); mc.translate(x, cy); mc.rotate(deg)
                mc.drawOval(RectF(-rx, -ry, rx, ry), mp)
                mc.restore()
            }
        }

        // 1. Natural clustered lower stubble & base stems with breathing gaps (prevents solid horizontal base bar!)
        val rootTones = intArrayOf(
            Color.rgb(148, 118, 44), Color.rgb(166, 134, 50), Color.rgb(182, 148, 56), Color.rgb(138, 110, 42)
        )
        for (i in 0 until 72) {
            val clusterIdx = i % 12
            val bx = ((clusterIdx + 0.16f + rng.nextFloat() * 0.68f) / 12f) * sf
            val h = 150f + rng.nextFloat() * 210f
            val lean = (rng.nextFloat() - 0.35f) * 95f
            val col = rootTones[rng.nextInt(rootTones.size)]
            val w = 2.6f + rng.nextFloat() * 2.6f
            strokeWrappedPath({ ox ->
                Path().apply {
                    moveTo(bx + ox, sf + 2f)
                    quadTo(bx + ox + lean * 0.38f, sf - h * 0.52f, bx + ox + lean, sf - h)
                }
            }, col, w)
        }

        // 2. 72 Hero Individual Arching Golden Rice/Wheat Stalks with slender leaves, plump segmented drooping ears & fine sunlit awns!
        val stemColors = intArrayOf(
            Color.rgb(176, 142, 48), Color.rgb(194, 158, 56), Color.rgb(208, 172, 66), Color.rgb(162, 130, 44)
        )
        val leafColors = intArrayOf(
            Color.rgb(164, 136, 46), Color.rgb(186, 156, 56), Color.rgb(144, 124, 44), Color.rgb(202, 170, 66)
        )
        val kernelDark = intArrayOf(Color.rgb(196, 156, 52), Color.rgb(212, 174, 64), Color.rgb(184, 144, 46))
        val kernelBright = intArrayOf(Color.rgb(238, 208, 106), Color.rgb(248, 224, 130), Color.rgb(228, 194, 88))

        val stalkCount = 72
        for (i in 0 until stalkCount) {
            val bx = ((i + 0.15f + rng.nextFloat() * 0.70f) / stalkCount) * sf
            val stemH = 560f + rng.nextFloat() * 320f // Peaks between y = 144 and y = 464
            val windLean = 52f + rng.nextFloat() * 96f + (if (rng.nextFloat() < 0.22f) -90f else 0f)
            val topY = sf - stemH
            val ctrlX = bx + windLean * 0.26f
            val ctrlY = sf - stemH * 0.56f
            val neckX = bx + windLean
            val neckY = topY
            val stemW = 4.0f + rng.nextFloat() * 2.6f

            // Main curving golden stem
            strokeWrappedPath({ ox ->
                Path().apply {
                    moveTo(bx + ox, sf + 6f)
                    quadTo(ctrlX + ox, ctrlY, neckX + ox, neckY)
                }
            }, stemColors[rng.nextInt(stemColors.size)], stemW)

            // 2 graceful narrow arching leaf blades sprouting off mid-stalk
            for (lf in 0 until 2) {
                val t = 0.28f + lf * 0.24f + rng.nextFloat() * 0.10f
                val omt = 1f - t
                val lx = omt * omt * bx + 2f * omt * t * ctrlX + t * t * neckX
                val ly = omt * omt * sf + 2f * omt * t * ctrlY + t * t * neckY
                val side = if ((i + lf) % 2 == 0) 1f else -1f
                val leafDx = side * (62f + rng.nextFloat() * 78f)
                val leafDy = -48f + rng.nextFloat() * 68f
                val lCol = leafColors[rng.nextInt(leafColors.size)]
                strokeWrappedPath({ ox ->
                    Path().apply {
                        moveTo(lx + ox, ly)
                        quadTo(lx + ox + leafDx * 0.55f, ly - 54f, lx + ox + leafDx, ly + leafDy)
                    }
                }, lCol, 4.4f + rng.nextFloat() * 2.2f)
            }

            // Heavy drooping segmented grain ear (벼 이삭 / 밀 이삭) curving gracefully under kernel weight!
            val earDir = if (windLean >= 0f) 1f else -1f
            val earLen = 110f + rng.nextFloat() * 72f
            val earEndX = neckX + earDir * earLen
            val earEndY = neckY + 42f + rng.nextFloat() * 58f
            val earCtrlX = neckX + earDir * earLen * 0.52f
            val earCtrlY = neckY - 22f - rng.nextFloat() * 20f

            // Inner ear rachis spine
            strokeWrappedPath({ ox ->
                Path().apply {
                    moveTo(neckX + ox, neckY)
                    quadTo(earCtrlX + ox, earCtrlY, earEndX + ox, earEndY)
                }
            }, Color.rgb(198, 160, 56), 3.6f)

            // 9 to 12 alternating plump oval grain kernels + fine sunlit golden awns (까락) along the drooping ear!
            val kernels = 9 + rng.nextInt(4)
            for (k in 0 until kernels) {
                val kt = (k + 0.45f) / kernels
                val om = 1f - kt
                val kx = om * om * neckX + 2f * om * kt * earCtrlX + kt * kt * earEndX
                val ky = om * om * neckY + 2f * om * kt * earCtrlY + kt * kt * earEndY
                val tx = 2f * om * (earCtrlX - neckX) + 2f * kt * (earEndX - earCtrlX)
                val ty = 2f * om * (earCtrlY - neckY) + 2f * kt * (earEndY - earCtrlY)
                val tLen = max(1f, hypot(tx, ty))
                val nx = -ty / tLen; val ny = tx / tLen
                val deg = (atan2(ty.toDouble(), tx.toDouble()) * 180.0 / Math.PI).toFloat()
                val taper = 1f - (kt - 0.35f) * (kt - 0.35f) * 0.72f
                val krx = (9.5f + rng.nextFloat() * 3.0f) * taper
                val kry = (4.8f + rng.nextFloat() * 1.8f) * taper

                // Paired left/right plump seed kernels (upper kernel brighter in afternoon sunlight!)
                drawWrappedKernel(kx + nx * 4.5f, ky + ny * 4.5f, krx, kry, deg + 18f, kernelBright[rng.nextInt(kernelBright.size)])
                drawWrappedKernel(kx - nx * 4.5f, ky - ny * 4.5f, krx, kry, deg - 18f, kernelDark[rng.nextInt(kernelDark.size)])

                // Crisp hair-fine golden awn whisker catching rim light
                if (k % 2 == 0) {
                    val awnLen = 20f + rng.nextFloat() * 20f
                    val ax = kx + (tx / tLen) * awnLen + nx * (if (k % 4 == 0) 8f else -8f)
                    val ay = ky + (ty / tLen) * awnLen + ny * (if (k % 4 == 0) 8f else -8f)
                    strokeWrappedPath({ ox ->
                        Path().apply {
                            moveTo(kx + ox, ky)
                            lineTo(ax + ox, ay)
                        }
                    }, Color.rgb(250, 232, 148), 1.65f)
                }
            }
        }

        // Pack pure un-premultiplied straight RGBA ByteBuffer (RGB from rgbBmp, Alpha from maskBmp)
        val rgbPx = IntArray(s * s)
        val maskPx = IntArray(s * s)
        rgbBmp.getPixels(rgbPx, 0, s, 0, 0, s, s)
        maskBmp.getPixels(maskPx, 0, s, 0, 0, s, s)
        maskBmp.recycle()

        val buf = ByteBuffer.allocateDirect(s * s * 4)
        for (i in rgbPx.indices) {
            val c = rgbPx[i]
            val a = (maskPx[i] shr 16) and 0xFF
            buf.put(((c shr 16) and 0xFF).toByte())
            buf.put(((c shr 8) and 0xFF).toByte())
            buf.put((c and 0xFF).toByte())
            buf.put(a.toByte())
        }
        buf.position(0)
        return Pair(rgbBmp, buf)
    }

    // 6d. Ultra-Crisp 1024x1024 Seamless Plowed Crop Field Furrow & Moist Loam Soil (밭 두둑/고랑)
    //     8 parallel vertical raised ridges along U -> exact 1:1 registration with 3D corrugated field ridges!
    private fun drawCropSoil1024(seed: Int): Bitmap {
        val s = 1024
        val sf = s.toFloat()
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = FastRng(seed)

        // Rich dark humus loam base
        c.drawColor(Color.rgb(58, 42, 26))

        // 8 crisp parallel raised ridges (두둑) & dark moist drainage troughs (고랑) across X (U-axis)
        val numRidges = 8
        val ridgeW = sf / numRidges
        for (r in 0 until numRidges) {
            val rx = r * ridgeW
            p.shader = LinearGradient(
                rx, 0f, rx + ridgeW, 0f,
                intArrayOf(
                    Color.rgb(34, 24, 15),   // deep wet furrow trough (x = 0.00)
                    Color.rgb(66, 48, 30),   // shaded west slope
                    Color.rgb(102, 77, 49),  // sunlit warm tilled loam crown (x = 0.50)
                    Color.rgb(74, 54, 34),   // east slope
                    Color.rgb(34, 24, 15)    // next deep wet furrow trough (x = 1.00)
                ),
                floatArrayOf(0f, 0.24f, 0.50f, 0.78f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawRect(rx, 0f, rx + ridgeW, sf, p)
        }
        p.shader = null

        // Subtle longitudinal plow & hoe-drag striations along the raised mounds
        p.style = Paint.Style.STROKE
        p.strokeCap = Paint.Cap.ROUND
        for (i in 0 until 1800) {
            val x = rng.nextFloat() * sf
            val y = rng.nextFloat() * sf
            val len = 18f + rng.nextFloat() * 56f
            val drift = (rng.nextFloat() - 0.5f) * 5.5f
            val uInRidge = (x % ridgeW) / ridgeW
            val onCrest = 1f - kotlin.math.abs(uInRidge - 0.5f) * 2f
            p.color = if (rng.nextFloat() < 0.52f) {
                Color.argb((46 + onCrest * 42).toInt(), 118, 90, 58)
            } else {
                Color.argb((54 + (1f - onCrest) * 44).toInt(), 32, 22, 13)
            }
            p.strokeWidth = 1.3f + rng.nextFloat() * 2.2f
            for (oy in floatArrayOf(-sf, 0f, sf)) {
                if ((y + oy >= -64f && y + oy <= sf + 64f) || (y + len + oy >= -64f && y + len + oy <= sf + 64f)) {
                    c.drawLine(x, y + oy, x + drift, y + len + oy, p)
                }
            }
        }
        p.style = Paint.Style.FILL

        // Thousands of crumbly organic tilled soil clods (wrapped seamlessly in X & Y!)
        for (i in 0 until 7800) {
            val x = rng.nextFloat() * sf
            val y = rng.nextFloat() * sf
            val uInRidge = (x % ridgeW) / ridgeW
            val crest = (1f - kotlin.math.abs(uInRidge - 0.5f) * 2f).coerceIn(0f, 1f)
            val rx = 1.8f + rng.nextFloat() * 5.4f
            val ry = 1.5f + rng.nextFloat() * 4.4f
            val tone = rng.nextInt(5)
            val baseR = when (tone) {
                0 -> (40 + crest * 34).toInt()
                1 -> (78 + crest * 40).toInt()
                2 -> (96 + crest * 36).toInt()
                3 -> (56 + crest * 28).toInt()
                else -> (112 + crest * 28).toInt()
            }
            val baseG = (baseR * 0.74f).toInt().coerceIn(18, 128)
            val baseB = (baseR * 0.48f).toInt().coerceIn(12, 92)
            p.color = Color.argb(115 + rng.nextInt(95), baseR.coerceIn(24, 152), baseG, baseB)
            c.drawOval(RectF(x - rx, y - ry, x + rx, y + ry), p)
        }

        // Tiny pale limestone grit pebbles, bits of dried organic mulch & sparse furrow moss specks
        for (i in 0 until 1400) {
            val x = rng.nextFloat() * sf
            val y = rng.nextFloat() * sf
            val r = 1.1f + rng.nextFloat() * 2.2f
            val kind = rng.nextInt(10)
            p.color = when {
                kind < 5 -> Color.argb(135, 146, 128, 98)  // warm limestone pebble
                kind < 8 -> Color.argb(118, 134, 108, 66)  // dried root/straw mulch bit
                else -> Color.argb(92, 64, 82, 34)         // subtle damp trough weed speck
            }
            c.drawCircle(x, y, r, p)
        }
        return bmp
    }

    // 6e. Ultra-High-Precision 1024x1024 Alpha-Cutout Botanical Potato/Vegetable Foliage Curtain (감자·작물 잎줄기)
    //     Uses leafy-green RGB pre-bleed + straight RGBA ByteBuffer so mipmaps NEVER get black halos!
    private fun createCropPlantsAlpha1024(seed: Int): Pair<Bitmap, ByteBuffer> {
        val s = 1024
        val sf = s.toFloat()
        val rgbBmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val maskBmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val rc = Canvas(rgbBmp)
        val mc = Canvas(maskBmp)
        val rp = Paint(Paint.ANTI_ALIAS_FLAG)
        val mp = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = FastRng(seed)

        // Pre-bleed transparent background with natural botanical leaf green so mipmap boundaries stay lush!
        rc.drawColor(Color.rgb(66, 94, 38))
        mc.drawColor(Color.BLACK)

        rp.strokeCap = Paint.Cap.ROUND
        mp.strokeCap = Paint.Cap.ROUND
        mp.color = Color.WHITE

        fun strokeWrappedPath(pathBuilder: (Float) -> Path, color: Int, width: Float) {
            rp.style = Paint.Style.STROKE
            mp.style = Paint.Style.STROKE
            rp.color = color
            rp.strokeWidth = width
            mp.strokeWidth = width
            for (ox in floatArrayOf(-sf, 0f, sf)) {
                val path = pathBuilder(ox)
                rc.drawPath(path, rp)
                mc.drawPath(path, mp)
            }
        }

        // Draw pointed botanical ovate potato leaflet with bright central midrib vein!
        fun drawWrappedLeaflet(cx: Float, cy: Float, len: Float, wid: Float, deg: Float, fillCol: Int, veinCol: Int) {
            val leafPath = Path().apply {
                moveTo(-len * 0.12f, 0f)
                cubicTo(len * 0.22f, -wid, len * 0.72f, -wid * 0.85f, len, 0f)
                cubicTo(len * 0.72f, wid * 0.85f, len * 0.22f, wid, -len * 0.12f, 0f)
                close()
            }
            for (ox in floatArrayOf(-sf, 0f, sf)) {
                val x = cx + ox
                if (x < -90f || x > sf + 90f) continue
                rc.save(); rc.translate(x, cy); rc.rotate(deg)
                rp.style = Paint.Style.FILL
                rp.color = fillCol
                rc.drawPath(leafPath, rp)
                rp.style = Paint.Style.STROKE
                rp.color = veinCol
                rp.strokeWidth = 1.6f
                rc.drawLine(0f, 0f, len * 0.82f, 0f, rp)
                rc.restore()

                mc.save(); mc.translate(x, cy); mc.rotate(deg)
                mp.style = Paint.Style.FILL
                mc.drawPath(leafPath, mp)
                mc.restore()
            }
        }

        // Delicate 5-petal white/pale-lavender potato blossom (감자꽃) with sunny yellow stamen
        fun drawWrappedBlossom(cx: Float, cy: Float, radius: Float, rotDeg: Float, petalCol: Int) {
            for (ox in floatArrayOf(-sf, 0f, sf)) {
                val x = cx + ox
                if (x < -30f || x > sf + 30f) continue
                rp.style = Paint.Style.FILL
                mp.style = Paint.Style.FILL
                rp.color = petalCol
                for (k in 0 until 5) {
                    val a = Math.toRadians((rotDeg + k * 72f).toDouble())
                    val px = x + (cos(a) * radius * 0.58).toFloat()
                    val py = cy + (sin(a) * radius * 0.58).toFloat()
                    rc.drawCircle(px, py, radius * 0.44f, rp)
                    mc.drawCircle(px, py, radius * 0.44f, mp)
                }
                rp.color = Color.rgb(242, 212, 76)
                rc.drawCircle(x, cy, radius * 0.30f, rp)
                mc.drawCircle(x, cy, radius * 0.30f, mp)
            }
        }

        val stemTones = intArrayOf(
            Color.rgb(54, 78, 30), Color.rgb(68, 94, 36), Color.rgb(46, 68, 26), Color.rgb(78, 102, 42)
        )
        val leafDark = intArrayOf(
            Color.rgb(42, 66, 24), Color.rgb(50, 76, 28), Color.rgb(58, 84, 32), Color.rgb(38, 58, 22)
        )
        val leafMid = intArrayOf(
            Color.rgb(68, 98, 38), Color.rgb(78, 110, 44), Color.rgb(60, 88, 34), Color.rgb(86, 116, 48)
        )
        val leafSunlit = intArrayOf(
            Color.rgb(104, 134, 54), Color.rgb(118, 146, 62), Color.rgb(94, 124, 48), Color.rgb(128, 152, 68)
        )
        val veinColor = Color.rgb(138, 162, 82)
        val blossomTones = intArrayOf(
            Color.rgb(246, 244, 236), Color.rgb(238, 234, 246), Color.rgb(250, 248, 228)
        )

        // 1. Dense lower shaded stems & grounded basal leaves anchoring each potato mound to the plowed soil
        for (i in 0 until 88) {
            val bx = rng.nextFloat() * sf
            val h = 150f + rng.nextFloat() * 210f
            val lean = (rng.nextFloat() - 0.5f) * 140f
            strokeWrappedPath({ ox ->
                Path().apply {
                    moveTo(bx + ox, sf + 6f)
                    quadTo(bx + ox + lean * 0.45f, sf - h * 0.55f, bx + ox + lean, sf - h)
                }
            }, stemTones[rng.nextInt(stemTones.size)], 5.0f + rng.nextFloat() * 3.5f)
            val lx = bx + lean * 0.72f
            val ly = sf - h * 0.72f
            val deg = if (lean >= 0f) -25f + rng.nextFloat() * 55f else 150f + rng.nextFloat() * 55f
            drawWrappedLeaflet(lx, ly, 36f + rng.nextFloat() * 24f, 14f + rng.nextFloat() * 8f, deg, leafDark[rng.nextInt(leafDark.size)], Color.rgb(82, 108, 48))
        }

        // 2. 32 Hero Multi-Stemmed Bushy Potato / Vegetable Plants with compound pinnate leaflets & blossoms!
        val plantCount = 32
        for (pIdx in 0 until plantCount) {
            val rootX = ((pIdx + 0.16f + rng.nextFloat() * 0.68f) / plantCount) * sf
            val branches = 3 + rng.nextInt(3) // 3..5 lush spreading stems per bush

            for (b in 0 until branches) {
                val spreadNorm = if (branches == 1) 0f else (b.toFloat() / (branches - 1)) * 2f - 1f
                val stemH = 420f + rng.nextFloat() * 380f // Crown reaches y = 224..604 (lush bushy dome!)
                val spreadX = spreadNorm * (75f + rng.nextFloat() * 85f) + (rng.nextFloat() - 0.5f) * 36f
                val ctrlX = rootX + spreadX * 0.36f
                val ctrlY = sf - stemH * 0.62f
                val tipX = rootX + spreadX
                val tipY = sf - stemH

                // Arching herbaceous stem
                strokeWrappedPath({ ox ->
                    Path().apply {
                        moveTo(rootX + ox, sf + 8f)
                        quadTo(ctrlX + ox, ctrlY, tipX + ox, tipY)
                    }
                }, stemTones[rng.nextInt(stemTones.size)], 5.5f + rng.nextFloat() * 2.8f)

                // 3 to 4 compound pinnate leaf pairs sprouting up each arching stem
                val pairs = 3 + rng.nextInt(2)
                for (k in 0 until pairs) {
                    val t = 0.28f + (k.toFloat() / pairs) * 0.68f
                    val omt = 1f - t
                    val px = omt * omt * rootX + 2f * omt * t * ctrlX + t * t * tipX
                    val py = omt * omt * sf + 2f * omt * t * ctrlY + t * t * tipY
                    val tx = 2f * omt * (ctrlX - rootX) + 2f * t * (tipX - ctrlX)
                    val ty = 2f * omt * (ctrlY - sf) + 2f * t * (tipY - ctrlY)
                    val baseDeg = (atan2(ty.toDouble(), tx.toDouble()) * 180.0 / Math.PI).toFloat()

                    val sizeScale = 1.08f - t * 0.22f
                    val lLen = (38f + rng.nextFloat() * 26f) * sizeScale
                    val lWid = (15f + rng.nextFloat() * 9f) * sizeScale
                    val palette = when {
                        t > 0.72f -> leafSunlit
                        t > 0.44f -> leafMid
                        else -> leafDark
                    }
                    // Left & right paired leaflets fanning naturally off the stem
                    drawWrappedLeaflet(px, py, lLen, lWid, baseDeg - (42f + rng.nextFloat() * 24f), palette[rng.nextInt(palette.size)], veinColor)
                    drawWrappedLeaflet(px, py, lLen, lWid, baseDeg + (42f + rng.nextFloat() * 24f), palette[rng.nextInt(palette.size)], veinColor)
                }

                // Terminal sunlit crown leaflet at stem apex
                val apexDeg = (atan2((tipY - ctrlY).toDouble(), (tipX - ctrlX).toDouble()) * 180.0 / Math.PI).toFloat()
                drawWrappedLeaflet(
                    tipX, tipY,
                    36f + rng.nextFloat() * 22f,
                    15f + rng.nextFloat() * 8f,
                    apexDeg + (rng.nextFloat() - 0.5f) * 24f,
                    leafSunlit[rng.nextInt(leafSunlit.size)],
                    veinColor
                )

                // Tiny crisp potato blossom on ~32% of tall upper crowns
                if (stemH > 580f && rng.nextFloat() < 0.34f) {
                    val flX = tipX + (rng.nextFloat() - 0.5f) * 26f
                    val flY = tipY - 8f + (rng.nextFloat() - 0.5f) * 18f
                    drawWrappedBlossom(flX, flY, 7.5f + rng.nextFloat() * 3.8f, rng.nextFloat() * 72f, blossomTones[rng.nextInt(blossomTones.size)])
                }
            }
        }

        // Pack pure un-premultiplied straight RGBA ByteBuffer (RGB from rgbBmp, Alpha from maskBmp)
        val rgbPx = IntArray(s * s)
        val maskPx = IntArray(s * s)
        rgbBmp.getPixels(rgbPx, 0, s, 0, 0, s, s)
        maskBmp.getPixels(maskPx, 0, s, 0, 0, s, s)
        maskBmp.recycle()

        val buf = ByteBuffer.allocateDirect(s * s * 4)
        for (i in rgbPx.indices) {
            val c = rgbPx[i]
            val a = (maskPx[i] shr 16) and 0xFF
            buf.put(((c shr 16) and 0xFF).toByte())
            buf.put(((c shr 8) and 0xFF).toByte())
            buf.put((c and 0xFF).toByte())
            buf.put(a.toByte())
        }
        buf.position(0)
        return Pair(rgbBmp, buf)
    }

    private fun decodePhotoDrawable(resources: Resources?, resId: Int): Bitmap? {
        if (resources == null) return null
        return try {
            val opts = BitmapFactory.Options().apply {
                inScaled = false
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeResource(resources, resId, opts)
        } catch (_: Throwable) {
            null
        }
    }

    // Fast separable 5-tap Gaussian blur (wraps horizontally for 360-degree seamless cylinders/spheres, clamps vertically)
    private fun gaussianSmoothField(src: FloatArray, w: Int, h: Int, passes: Int): FloatArray {
        var cur = src
        var tmp = FloatArray(w * h)
        for (pass in 0 until passes) {
            // Horizontal pass (periodic wrap)
            for (y in 0 until h) {
                val row = y * w
                for (x in 0 until w) {
                    val xm2 = (x - 2 + w) % w
                    val xm1 = (x - 1 + w) % w
                    val xp1 = (x + 1) % w
                    val xp2 = (x + 2) % w
                    tmp[row + x] = (
                        cur[row + xm2] + 4f * cur[row + xm1] + 6f * cur[row + x] +
                        4f * cur[row + xp1] + cur[row + xp2]
                    ) * 0.0625f
                }
            }
            // Vertical pass (clamped to avoid atlas band bleed)
            val next = FloatArray(w * h)
            for (y in 0 until h) {
                val ym2 = (y - 2).coerceAtLeast(0) * w
                val ym1 = (y - 1).coerceAtLeast(0) * w
                val y0 = y * w
                val yp1 = (y + 1).coerceAtMost(h - 1) * w
                val yp2 = (y + 2).coerceAtMost(h - 1) * w
                for (x in 0 until w) {
                    next[y0 + x] = (
                        tmp[ym2 + x] + 4f * tmp[ym1 + x] + 6f * tmp[y0 + x] +
                        4f * tmp[yp1 + x] + tmp[yp2 + x]
                    ) * 0.0625f
                }
            }
            cur = next
        }
        return cur
    }

    // Cinema-Smooth Heightmap + Subtle Photographic Micro-Relief -> Anti-Aliased Sobel Normal + Roughness PBR Packer!
    // Eliminates ALL 1-pixel normal spikes and sparkling aliasing while preserving organic film-grade 3D tactile relief!
    private fun deriveSmoothPbrNormals(
        heightBmp: Bitmap,
        roughBmp: Bitmap,
        photoDiffuseBmp: Bitmap?,
        bumpScale: Float,
        photoMicroWeight: Float,
        smoothPasses: Int = 2
    ): Bitmap {
        val w = heightBmp.width
        val h = heightBmp.height
        val hPx = IntArray(w * h)
        val rPx = IntArray(w * h)
        heightBmp.getPixels(hPx, 0, w, 0, 0, w, h)
        roughBmp.getPixels(rPx, 0, w, 0, 0, w, h)

        val macroH = FloatArray(w * h)
        for (i in hPx.indices) {
            macroH[i] = ((hPx[i] shr 16) and 0xFF) / 255f
        }
        val smoothMacro = gaussianSmoothField(macroH, w, h, smoothPasses)

        val finalH = if (photoDiffuseBmp != null && photoMicroWeight > 0.001f) {
            val dPx = IntArray(w * h)
            photoDiffuseBmp.getPixels(dPx, 0, w, 0, 0, w, h)
            val lum = FloatArray(w * h)
            for (i in dPx.indices) {
                val c = dPx[i]
                lum[i] = (((c shr 16) and 0xFF) * 0.299f + ((c shr 8) and 0xFF) * 0.587f + (c and 0xFF) * 0.114f) / 255f
            }
            val smoothMicro = gaussianSmoothField(lum, w, h, 1)
            FloatArray(w * h) { i ->
                (smoothMacro[i] + (smoothMicro[i] - 0.5f) * photoMicroWeight).coerceIn(0f, 1f)
            }
        } else {
            smoothMacro
        }

        // Smooth roughness slightly too so specular highlights never show hard pixelated steps
        val rField = FloatArray(w * h) { i -> ((rPx[i] shr 16) and 0xFF) / 255f }
        val smoothR = gaussianSmoothField(rField, w, h, 1)

        val out = IntArray(w * h)
        val scale = bumpScale * 0.28f
        for (y in 0 until h) {
            val ym = if (y > 0) y - 1 else 0
            val yp = if (y + 1 < h) y + 1 else h - 1
            val row = y * w; val rowM = ym * w; val rowP = yp * w
            for (x in 0 until w) {
                val xm = if (x > 0) x - 1 else w - 1
                val xp = if (x + 1 < w) x + 1 else 0
                val dx = (
                    (finalH[rowM + xp] + 2f * finalH[row + xp] + finalH[rowP + xp]) -
                    (finalH[rowM + xm] + 2f * finalH[row + xm] + finalH[rowP + xm])
                ) * scale
                val dy = (
                    (finalH[rowP + xm] + 2f * finalH[rowP + x] + finalH[rowP + xp]) -
                    (finalH[rowM + xm] + 2f * finalH[rowM + x] + finalH[rowM + xp])
                ) * scale
                val nx = ((dx * 0.5f + 0.5f).coerceIn(0f, 1f) * 255f).toInt()
                val ny = ((dy * 0.5f + 0.5f).coerceIn(0f, 1f) * 255f).toInt()
                val rgh = (smoothR[row + x] * 255f).toInt().coerceIn(42, 246)
                out[row + x] = (0xFF shl 24) or (nx shl 16) or (ny shl 8) or rgh
            }
        }
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        bmp.setPixels(out, 0, w, 0, 0, w, h)
        return bmp
    }

    // 6f. Cinema-Grade 1024x1024 Real Photographic Tailored 19th-Century European Wool Coat PBR Atlas!
    //     Composites real studio-photographed herringbone wool cloth, lapels, white pleated linen shirt, burgundy silk cravat,
    //     double-breasted antique brass buttons, saddle-stitched cognac leather belt, brushed brass buckle & natural photographic hands.
    //     - Straight RGBA Alpha = silky-feathered per-pixel dye mask extracted directly from the photograph!
    //     - Gaussian-smoothed heightmap + subtle photographic fiber normal map -> ZERO pixelation, 100% real woven fabric!
    private fun createVillagerGarmentPbr1024(seed: Int, resources: Resources?): Triple<Bitmap, ByteBuffer, Bitmap> {
        val s = 1024
        val sf = s.toFloat()
        val rgbBmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val dyeMaskBmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val heightBmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val roughBmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)

        val c = Canvas(rgbBmp)
        val cm = Canvas(dyeMaskBmp)
        val ch = Canvas(heightBmp)
        val cr = Canvas(roughBmp)

        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val pm = Paint(Paint.ANTI_ALIAS_FLAG)
        val ph = Paint(Paint.ANTI_ALIAS_FLAG)
        val pr = Paint(Paint.ANTI_ALIAS_FLAG)

        c.drawColor(Color.rgb(228, 226, 220))
        cm.drawColor(Color.WHITE)
        ch.drawColor(Color.rgb(126, 126, 126))
        cr.drawColor(Color.rgb(218, 218, 218))

        val frontX = 256f // u = 0.25 = exact forward +Z!
        val backX = 768f  // u = 0.75 = exact back -Z!
        val bodyTop = 368f

        val coatPhoto = decodePhotoDrawable(resources, R.drawable.img_villager_coat_albedo_1797691864619)
        val facePhoto = decodePhotoDrawable(resources, R.drawable.img_villager_face_albedo_1797691862999)

        if (coatPhoto != null) {
            val cw = coatPhoto.width
            val chPhoto = coatPhoto.height
            // Mild brightness lift on neutral grey herringbone wool so dyed coat colors stay vibrant & true
            val woolBrightPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                colorFilter = ColorMatrixColorFilter(
                    ColorMatrix(
                        floatArrayOf(
                            1.22f, 0f, 0f, 0f, 6f,
                            0f, 1.22f, 0f, 0f, 6f,
                            0f, 0f, 1.22f, 0f, 6f,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                )
            }

            // 1. Tile pure seamless real photographic herringbone wool around full 360° coat body & shoulder yoke!
            //    Extract clean herringbone wool swatch from left wool panel of photograph (x = 8%..34%, y = 42%..68%)
            val woolSrc = Rect((cw * 0.09f).toInt(), (chPhoto * 0.44f).toInt(), (cw * 0.34f).toInt(), (chPhoto * 0.68f).toInt())
            val tileW = 256f
            val tileH = 256f
            for (ty in 0 until 4) {
                for (tx in 0 until 4) {
                    c.save()
                    val x0 = tx * tileW
                    val y0 = ty * tileH
                    // Alternate horizontal mirror on odd columns for 100% invisible seamless wrap!
                    if ((tx and 1) == 1) {
                        c.scale(-1f, 1f, x0 + tileW * 0.5f, y0)
                    }
                    c.drawBitmap(coatPhoto, woolSrc, RectF(x0, y0, x0 + tileW, y0 + tileH), woolBrightPaint)
                    c.restore()
                }
            }

            // 2. Continuous 360° Real Photographic Saddle-Stitched Cognac Leather Waist Belt (y = 618..662)!
            //    Sample pure belt strip from right section of coatPhoto (x = 74%..98%, y = 71%..81%)
            val beltSrc = Rect((cw * 0.74f).toInt(), (chPhoto * 0.71f).toInt(), (cw * 0.98f).toInt(), (chPhoto * 0.81f).toInt())
            val beltTileW = 128f
            for (bx in 0 until 8) {
                val x0 = bx * beltTileW
                c.save()
                if ((bx and 1) == 1) c.scale(-1f, 1f, x0 + beltTileW * 0.5f, 640f)
                c.drawBitmap(coatPhoto, beltSrc, RectF(x0, 618f, x0 + beltTileW, 662f), p)
                c.restore()
            }
            // Mark continuous belt band as untinted leather + raised height + satin roughness
            pm.color = Color.BLACK
            cm.drawRect(0f, 620f, sf, 660f, pm)
            ph.color = Color.rgb(184, 184, 184)
            ch.drawRect(0f, 618f, sf, 662f, ph)
            pr.color = Color.rgb(104, 104, 104)
            cr.drawRect(0f, 620f, sf, 660f, pr)

            // 3. Composite FULL Real Photographic Front Coat (x = 46..466, y = 368..738 -> aligns belt 1:1 with y = 618..662!)
            //    Feathered smoothly on left, right, and bottom edges into the matching photographic wool & belt!
            val heroW = 420
            val heroH = 370
            val heroLayer = Bitmap.createBitmap(heroW, heroH, Bitmap.Config.ARGB_8888)
            val hc = Canvas(heroLayer)
            hc.drawBitmap(coatPhoto, Rect(0, 0, cw, (chPhoto * 0.96f).toInt()), RectF(0f, 0f, heroW.toFloat(), heroH.toFloat()), p)
            // Soft horizontal + bottom edge feather via DST_IN
            val featherP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
                shader = LinearGradient(
                    0f, 0f, heroW.toFloat(), 0f,
                    intArrayOf(Color.TRANSPARENT, Color.WHITE, Color.WHITE, Color.TRANSPARENT),
                    floatArrayOf(0f, 0.11f, 0.89f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            hc.drawRect(0f, 0f, heroW.toFloat(), heroH.toFloat(), featherP)
            featherP.shader = LinearGradient(
                0f, heroH * 0.84f, 0f, heroH.toFloat(),
                intArrayOf(Color.WHITE, Color.TRANSPARENT),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
            hc.drawRect(0f, heroH * 0.84f, heroW.toFloat(), heroH.toFloat(), featherP)
            c.drawBitmap(heroLayer, frontX - heroW * 0.5f, bodyTop, p)
            heroLayer.recycle()

            // Lower front coat placket continuation below belt (y = 700..1010) from bottom center of coatPhoto
            val skirtSrc = Rect((cw * 0.20f).toInt(), (chPhoto * 0.83f).toInt(), (cw * 0.80f).toInt(), chPhoto)
            val skirtLayer = Bitmap.createBitmap(260, 290, Bitmap.Config.ARGB_8888)
            val sc = Canvas(skirtLayer)
            sc.drawBitmap(coatPhoto, skirtSrc, RectF(0f, 0f, 260f, 290f), woolBrightPaint)
            val skirtFeather = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
                shader = LinearGradient(
                    0f, 0f, 260f, 0f,
                    intArrayOf(Color.TRANSPARENT, Color.WHITE, Color.WHITE, Color.TRANSPARENT),
                    floatArrayOf(0f, 0.16f, 0.84f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            sc.drawRect(0f, 0f, 260f, 290f, skirtFeather)
            skirtFeather.shader = LinearGradient(
                0f, 0f, 0f, 290f,
                intArrayOf(Color.TRANSPARENT, Color.WHITE, Color.WHITE),
                floatArrayOf(0f, 0.14f, 1f),
                Shader.TileMode.CLAMP
            )
            sc.drawRect(0f, 0f, 260f, 290f, skirtFeather)
            c.drawBitmap(skirtLayer, frontX - 130f, 706f, p)
            skirtLayer.recycle()

            // 4. Photographic Standing White Linen Shirt Collar & Silk Neckband on Shoulder Yoke (y = 0..108)!
            val collarSrc = Rect((cw * 0.36f).toInt(), 0, (cw * 0.64f).toInt(), (chPhoto * 0.16f).toInt())
            c.drawBitmap(coatPhoto, collarSrc, RectF(0f, 0f, sf, 96f), p)
            pm.color = Color.BLACK // Untinted pure white linen collar!
            cm.drawRect(0f, 0f, sf, 92f, pm)
            ph.color = Color.rgb(172, 172, 172)
            ch.drawRect(0f, 0f, sf, 92f, ph)
            pr.color = Color.rgb(196, 196, 196)
            cr.drawRect(0f, 0f, sf, 92f, pr)

            // Front yoke V-opening seamlessly connecting white collar & crimson cravat to coat chest
            val yokeSrc = Rect((cw * 0.34f).toInt(), 0, (cw * 0.66f).toInt(), (chPhoto * 0.33f).toInt())
            val yokeLayer = Bitmap.createBitmap(156, 152, Bitmap.Config.ARGB_8888)
            val yc = Canvas(yokeLayer)
            yc.drawBitmap(coatPhoto, yokeSrc, RectF(0f, 0f, 156f, 152f), p)
            val yokeFeather = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
                shader = LinearGradient(
                    0f, 0f, 156f, 0f,
                    intArrayOf(Color.TRANSPARENT, Color.WHITE, Color.WHITE, Color.TRANSPARENT),
                    floatArrayOf(0f, 0.18f, 0.82f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            yc.drawRect(0f, 0f, 156f, 152f, yokeFeather)
            c.drawBitmap(yokeLayer, frontX - 78f, 88f, p)
            yokeLayer.recycle()
        }

        // 5. Gentle Sculpted 3D Vertical Coat Drape Folds & Sleeve Depth (smooth broad gradients — ZERO sharp edges!)
        val foldCount = 12
        for (f in 0 until foldCount) {
            val fx = (f.toFloat() / foldCount) * sf
            val fw = sf / foldCount
            p.shader = LinearGradient(
                fx, bodyTop, fx + fw, bodyTop,
                intArrayOf(Color.argb(38, 38, 36, 34), Color.TRANSPARENT, Color.argb(20, 255, 254, 250), Color.argb(38, 38, 36, 34)),
                floatArrayOf(0f, 0.32f, 0.64f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawRect(fx, 666f, fx + fw, sf, p)
            ph.shader = LinearGradient(
                fx, bodyTop, fx + fw, bodyTop,
                intArrayOf(Color.rgb(104, 104, 104), Color.rgb(154, 154, 154), Color.rgb(104, 104, 104)),
                floatArrayOf(0f, 0.50f, 1f),
                Shader.TileMode.CLAMP
            )
            ch.drawRect(fx, 666f, fx + fw, sf, ph)
        }
        p.shader = null
        ph.shader = null

        // Subtle back center seam (x = 768) & soft lower-hem grounding fade
        p.shader = LinearGradient(backX - 18f, bodyTop, backX + 18f, bodyTop, intArrayOf(Color.TRANSPARENT, Color.argb(82, 42, 40, 38), Color.TRANSPARENT), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
        c.drawRect(backX - 18f, bodyTop, backX + 18f, sf, p)
        p.shader = LinearGradient(0f, 946f, 0f, sf, Color.TRANSPARENT, Color.argb(96, 62, 54, 44), Shader.TileMode.CLAMP)
        c.drawRect(0f, 946f, sf, sf, p)
        p.shader = null

        // 6. Tailored Side Sleeves, Crisp White Linen Shirt Cuffs & Real Photographic Skin Hands at Sides (x = 0, 512, 1024)!
        val skinSampleSrc = if (facePhoto != null) {
            Rect((facePhoto.width * 0.26f).toInt(), (facePhoto.height * 0.52f).toInt(), (facePhoto.width * 0.42f).toInt(), (facePhoto.height * 0.68f).toInt())
        } else null
        for (armX in floatArrayOf(0f, 512f, 1024f)) {
            p.shader = LinearGradient(
                armX - 58f, bodyTop, armX + 58f, bodyTop,
                intArrayOf(Color.TRANSPARENT, Color.argb(92, 34, 32, 30), Color.TRANSPARENT, Color.argb(92, 34, 32, 30), Color.TRANSPARENT),
                floatArrayOf(0f, 0.22f, 0.50f, 0.78f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawRect(armX - 58f, bodyTop + 12f, armX + 58f, 676f, p)
            p.shader = null

            // Crisp untinted white linen cuff
            p.color = Color.rgb(242, 238, 230)
            c.drawRoundRect(RectF(armX - 34f, 662f, armX + 34f, 686f), 6f, 6f, p)
            pm.color = Color.BLACK
            cm.drawRoundRect(RectF(armX - 34f, 662f, armX + 34f, 686f), 6f, 6f, pm)

            // Real photographic human skin resting hand below cuff (y = 684..744)
            val handRect = RectF(armX - 26f, 684f, armX + 26f, 744f)
            c.save()
            val handClip = Path().apply { addRoundRect(handRect, 20f, 22f, Path.Direction.CW) }
            c.clipPath(handClip)
            if (facePhoto != null && skinSampleSrc != null) {
                c.drawBitmap(facePhoto, skinSampleSrc, handRect, p)
            } else {
                p.color = Color.rgb(214, 166, 134)
                c.drawRect(handRect, p)
            }
            // Soft anatomical hand shading
            p.shader = LinearGradient(armX - 26f, 684f, armX + 26f, 744f, Color.TRANSPARENT, Color.argb(82, 112, 72, 48), Shader.TileMode.CLAMP)
            c.drawRect(handRect, p)
            p.shader = null
            c.restore()
            pm.color = Color.BLACK
            cm.drawPath(handClip, pm)
            ph.color = Color.rgb(156, 156, 156)
            ch.drawPath(handClip, ph)
            pr.color = Color.rgb(138, 138, 138)
            cr.drawPath(handClip, pr)
        }

        // 7. AUTOMATIC PHOTO-ACCURATE PER-PIXEL DYE MASK & METALLIC ROUGHNESS EXTRACTION!
        //    Analyzes every pixel of the real coat photograph so:
        //    - Neutral grey herringbone wool -> alpha = 255 (dyed richly by uActorTint!)
        //    - Crisp white linen shirt & burgundy silk cravat -> alpha = 0 (pure photographic untinted color!)
        //    - Cognac leather belt -> alpha = 0, satin leather roughness!
        //    - Antique brass buckle & buttons -> alpha = 0, low roughness -> true metallic GGX reflections!
        val rgbPx = IntArray(s * s)
        val maskPx = IntArray(s * s)
        val rghPx = IntArray(s * s)
        val hPx = IntArray(s * s)
        rgbBmp.getPixels(rgbPx, 0, s, 0, 0, s, s)
        dyeMaskBmp.getPixels(maskPx, 0, s, 0, 0, s, s)
        roughBmp.getPixels(rghPx, 0, s, 0, 0, s, s)
        heightBmp.getPixels(hPx, 0, s, 0, 0, s, s)

        val maskF = FloatArray(s * s) { i -> ((maskPx[i] shr 16) and 0xFF) / 255f }
        for (y in 0 until s) {
            val row = y * s
            for (x in 0 until s) {
                val idx = row + x
                val col = rgbPx[idx]
                val r = (col shr 16) and 0xFF
                val g = (col shr 8) and 0xFF
                val b = col and 0xFF
                val maxC = max(r, max(g, b))
                val minC = min(r, min(g, b))
                val sat = maxC - minC
                val lum = (r * 299 + g * 587 + b * 114) / 1000

                // A. Front chest V-neck (white pleated linen shirt + burgundy silk cravat) & upper yoke front
                val inChestV = (x in 170..342 && y in 368..505) || (x in 182..330 && y in 88..240)
                if (inChestV) {
                    // Burgundy silk cravat (red-dominant saturation)
                    if (r - g > 20 && r - b > 18) {
                        maskF[idx] = 0f
                        rghPx[idx] = Color.rgb(96, 96, 96)
                        hPx[idx] = Color.rgb(168, 168, 168)
                    } else if (lum > 206 && sat < 24) {
                        // Crisp white pleated linen shirt
                        maskF[idx] = 0f
                        rghPx[idx] = Color.rgb(196, 196, 196)
                    }
                }

                // B. Cognac leather waist belt & brushed brass buckle across front & full 360° waist (y = 612..668)
                if (y in 612..668 && (r - b > 18 || sat > 22)) {
                    maskF[idx] = 0f
                    // Brushed gold-brass buckle at front center (x in 204..304): warm golden hue (higher G & lum)
                    if (x in 204..304 && g > 84 && r > 106 && (r - g < 46)) {
                        rghPx[idx] = Color.rgb(48, 48, 48) // true metallic brass!
                        hPx[idx] = Color.rgb(214, 214, 214)
                    } else {
                        rghPx[idx] = Color.rgb(104, 104, 104) // satin cognac leather!
                        hPx[idx] = Color.rgb(184, 184, 184)
                    }
                }

                // C. Double-breasted antique brass coat buttons on front panel (x in 176..340, y in 495..715)
                if (x in 176..340 && y in 495..715 && (r - b > 20) && (g - b > 12) && (r - g < 44)) {
                    maskF[idx] = 0f
                    rghPx[idx] = Color.rgb(48, 48, 48) // true metallic brass!
                    hPx[idx] = Color.rgb(208, 208, 208)
                }
            }
        }
        // Smooth alpha dye mask with 1-pass Gaussian feather -> ZERO jagged dye-boundary pixels!
        val smoothMask = gaussianSmoothField(maskF, s, s, 1)
        roughBmp.setPixels(rghPx, 0, s, 0, 0, s, s)
        heightBmp.setPixels(hPx, 0, s, 0, 0, s, s)
        dyeMaskBmp.recycle()

        val rgbaBuf = ByteBuffer.allocateDirect(s * s * 4)
        for (i in rgbPx.indices) {
            val col = rgbPx[i]
            val a = (smoothMask[i] * 255f).toInt().coerceIn(0, 255)
            rgbaBuf.put(((col shr 16) and 0xFF).toByte())
            rgbaBuf.put(((col shr 8) and 0xFF).toByte())
            rgbaBuf.put((col and 0xFF).toByte())
            rgbaBuf.put(a.toByte())
        }
        rgbaBuf.position(0)

        val brBmp = deriveSmoothPbrNormals(
            heightBmp = heightBmp,
            roughBmp = roughBmp,
            photoDiffuseBmp = rgbBmp,
            bumpScale = 2.6f,
            photoMicroWeight = 0.24f,
            smoothPasses = 2
        )
        heightBmp.recycle()
        roughBmp.recycle()
        coatPhoto?.recycle()
        facePhoto?.recycle()
        return Triple(rgbBmp, rgbaBuf, brBmp)
    }

    // 6g. Cinema-Grade 1024x1024 Real Photographic Human Face & Flowing Hair + Wool-Felt Hat + Leather Boots PBR Atlas!
    //     - Region 1 (y = 0..562): Real studio-scanned photographic human face seamlessly feathered into 360° real photographic hair!
    //     - Region 2 (y = 568..804): Ultra-smooth brushed dark wool-felt hat & ribbed crimson satin grosgrain ribbon!
    //     - Region 3 (y = 814..1024): Photographic dark wool trouser cuffs + real photographic leather-grained calfskin boots!
    private fun createVillagerHeadPbr1024(seed: Int, resources: Resources?): Pair<Bitmap, Bitmap> {
        val s = 1024
        val sf = s.toFloat()
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val heightBmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val roughBmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)

        val c = Canvas(bmp)
        val ch = Canvas(heightBmp)
        val cr = Canvas(roughBmp)

        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val ph = Paint(Paint.ANTI_ALIAS_FLAG)
        val pr = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = FastRng(seed)

        ch.drawColor(Color.rgb(126, 126, 126))
        cr.drawColor(Color.rgb(142, 142, 142))

        val headH = 553f
        val frontX = 256f // u = 0.25 = exact forward +Z!

        val facePhoto = decodePhotoDrawable(resources, R.drawable.img_villager_face_albedo_1797691862999)
        val hairPhoto = decodePhotoDrawable(resources, R.drawable.img_villager_hair_albedo_1797691903455)
        val coatPhoto = decodePhotoDrawable(resources, R.drawable.img_villager_coat_albedo_1797691864619)

        // ==================== REGION 1: REAL PHOTOGRAPHIC HUMAN FACE & 360° SILKY HAIR (y = 0..565) ====================
        // Warm natural neck & skin base matched cleanly to the studio face scan
        p.shader = LinearGradient(
            0f, 0f, 0f, headH,
            intArrayOf(
                Color.rgb(206, 158, 126),
                Color.rgb(212, 162, 130),
                Color.rgb(194, 146, 114),
                Color.rgb(148, 104, 78)
            ),
            floatArrayOf(0f, 0.56f, 0.78f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, sf, 565f, p)
        p.shader = null
        pr.color = Color.rgb(138, 138, 138)
        cr.drawRect(0f, 0f, sf, 565f, pr)

        // Full-head real photographic chestnut hair covering crown, temples & entire back of head (x = 408..1024 & 0..104)
        val hairSilhouette = Path().apply {
            moveTo(0f, 0f)
            lineTo(sf, 0f)
            lineTo(sf, 446f)
            quadTo(768f, 472f, 488f, 434f)
            quadTo(446f, 326f, 424f, 212f)
            quadTo(384f, 146f, 256f, 144f)
            quadTo(128f, 146f, 88f, 212f)
            quadTo(66f, 326f, 24f, 434f)
            lineTo(0f, 446f)
            close()
        }
        c.save()
        c.clipPath(hairSilhouette)
        if (hairPhoto != null) {
            val tileW = 256f
            for (tx in 0 until 4) {
                val x0 = tx * tileW
                c.save()
                if ((tx and 1) == 1) c.scale(-1f, 1f, x0 + tileW * 0.5f, 0f)
                c.drawBitmap(hairPhoto, null, RectF(x0, 0f, x0 + tileW, 476f), p)
                c.restore()
            }
        } else {
            p.color = Color.rgb(66, 40, 24)
            c.drawRect(0f, 0f, sf, 476f, p)
        }
        c.restore()
        ph.color = Color.rgb(144, 144, 144)
        ch.drawPath(hairSilhouette, ph)
        pr.color = Color.rgb(122, 122, 122) // silky natural hair luster
        cr.drawPath(hairSilhouette, pr)

        // Seamlessly feather the REAL PHOTOGRAPHIC STUDIO HUMAN FACE into the front hemisphere (RectF(92, 116, 420, 444))!
        // Alignment: Hairline=142 (under hat brim 148), Brows=221, Eyes=247, Nose=306, Lips=362, Chin=418!
        if (facePhoto != null) {
            val fw = 328
            val fh = 328
            val faceLayer = Bitmap.createBitmap(fw, fh, Bitmap.Config.ARGB_8888)
            val fc = Canvas(faceLayer)
            fc.drawBitmap(facePhoto, null, RectF(0f, 0f, fw.toFloat(), fh.toFloat()), p)
            // Silky elliptical radial feather mask so skin/temples/ears/jawline blend 100% invisibly into the head!
            val maskP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
                shader = RadialGradient(
                    fw * 0.5f, fh * 0.5f, fw * 0.50f,
                    intArrayOf(Color.WHITE, Color.WHITE, Color.argb(190, 255, 255, 255), Color.TRANSPARENT),
                    floatArrayOf(0f, 0.72f, 0.88f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            fc.drawRect(0f, 0f, fw.toFloat(), fh.toFloat(), maskP)
            c.drawBitmap(faceLayer, frontX - fw * 0.5f, 116f, p)
            faceLayer.recycle()
        }

        // Subtle soft shadow cast by hat brim right across upper hairline (y = 144..186)
        p.shader = LinearGradient(0f, 142f, 0f, 186f, Color.argb(92, 72, 46, 34), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        c.drawRect(0f, 142f, sf, 186f, p)
        p.shader = null

        // Silky-Smooth Anatomical Face Heightmap & Roughness aligned 1:1 to the real photographic face!
        // Raised brow ridge (y = 216), recessed eye sockets (y = 247), sculpted nose (y = 244..310),
        // raised cheekbones (y = 286), plump lips (y = 362), sculpted chin (y = 414)!
        ph.shader = RadialGradient(frontX, 214f, 78f, Color.rgb(156, 156, 156), Color.argb(0, 126, 126, 126), Shader.TileMode.CLAMP)
        ch.drawOval(RectF(frontX - 78f, 194f, frontX + 78f, 234f), ph)
        for (side in floatArrayOf(-1f, 1f)) {
            val ex = frontX + side * 54f
            // Soft orbital socket recession
            ph.shader = RadialGradient(ex, 247f, 32f, Color.rgb(98, 98, 98), Color.argb(0, 126, 126, 126), Shader.TileMode.CLAMP)
            ch.drawOval(RectF(ex - 32f, 228f, ex + 32f, 266f), ph)
            // Wet glossy cornea roughness on real photographic eyes
            pr.color = Color.rgb(54, 54, 54)
            cr.drawOval(RectF(ex - 16f, 238f, ex + 16f, 256f), pr)
            // Raised sculpted cheekbones
            val cx = frontX + side * 66f
            ph.shader = RadialGradient(cx, 286f, 44f, Color.rgb(158, 158, 158), Color.argb(0, 126, 126, 126), Shader.TileMode.CLAMP)
            ch.drawCircle(cx, 286f, 44f, ph)
            pr.color = Color.argb(120, 114, 114, 114)
            cr.drawCircle(cx, 280f, 28f, pr)
        }
        // Protruding sculpted nose bridge & tip
        ph.shader = RadialGradient(frontX, 294f, 28f, Color.rgb(198, 198, 198), Color.argb(0, 126, 126, 126), Shader.TileMode.CLAMP)
        ch.drawOval(RectF(frontX - 24f, 236f, frontX + 24f, 314f), ph)
        pr.color = Color.rgb(108, 108, 108)
        cr.drawCircle(frontX, 296f, 16f, pr)
        // Plump sculpted lips & chin
        ph.shader = RadialGradient(frontX, 362f, 34f, Color.rgb(166, 166, 166), Color.argb(0, 126, 126, 126), Shader.TileMode.CLAMP)
        ch.drawOval(RectF(frontX - 34f, 346f, frontX + 34f, 378f), ph)
        pr.color = Color.rgb(98, 98, 98)
        cr.drawOval(RectF(frontX - 30f, 350f, frontX + 30f, 374f), pr)
        ph.shader = RadialGradient(frontX, 412f, 32f, Color.rgb(164, 164, 164), Color.argb(0, 126, 126, 126), Shader.TileMode.CLAMP)
        ch.drawCircle(frontX, 412f, 32f, ph)
        ph.shader = null

        // ==================== REGION 2: BRUSHED DARK WOOL-FELT HAT & CRIMSON SATIN RIBBON (y = 568..804) ====================
        val hatTop = 568f
        val hatBot = 804f
        p.shader = LinearGradient(
            0f, hatTop, 0f, hatBot,
            intArrayOf(Color.rgb(62, 54, 48), Color.rgb(46, 40, 36), Color.rgb(34, 29, 26)),
            floatArrayOf(0f, 0.52f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawRect(0f, hatTop, sf, hatBot, p)
        p.shader = null
        // Subtle real woven felt micro-texture tinted dark charcoal-brown
        if (coatPhoto != null) {
            val feltSrc = Rect((coatPhoto.width * 0.10f).toInt(), (coatPhoto.height * 0.46f).toInt(), (coatPhoto.width * 0.34f).toInt(), (coatPhoto.height * 0.68f).toInt())
            val darkFeltPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                alpha = 96
                colorFilter = ColorMatrixColorFilter(
                    ColorMatrix(
                        floatArrayOf(
                            0.28f, 0f, 0f, 0f, 6f,
                            0f, 0.25f, 0f, 0f, 4f,
                            0f, 0f, 0.22f, 0f, 2f,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                )
            }
            for (tx in 0 until 4) {
                c.drawBitmap(coatPhoto, feltSrc, RectF(tx * 256f, hatTop, (tx + 1) * 256f, hatBot), darkFeltPaint)
            }
        }
        ph.color = Color.rgb(126, 126, 126)
        ch.drawRect(0f, hatTop, sf, hatBot, ph)
        pr.color = Color.rgb(220, 220, 220)
        cr.drawRect(0f, hatTop, sf, hatBot, pr)

        // Smooth raised burgundy satin grosgrain hatband ribbon (y = 736..784) & side bow
        p.shader = LinearGradient(
            0f, 736f, 0f, 784f,
            intArrayOf(Color.rgb(74, 22, 20), Color.rgb(138, 42, 34), Color.rgb(102, 30, 24), Color.rgb(46, 16, 15)),
            floatArrayOf(0f, 0.36f, 0.72f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 736f, sf, 784f, p)
        p.shader = null
        p.color = Color.rgb(154, 48, 38)
        c.drawRoundRect(RectF(480f, 736f, 544f, 782f), 8f, 8f, p)
        p.color = Color.rgb(82, 24, 20)
        c.drawRect(504f, 736f, 520f, 782f, p)
        ph.color = Color.rgb(168, 168, 168)
        ch.drawRect(0f, 736f, sf, 784f, ph)
        ph.color = Color.rgb(198, 198, 198)
        ch.drawRoundRect(RectF(480f, 736f, 544f, 782f), 8f, 8f, ph)
        pr.color = Color.rgb(86, 86, 86)
        cr.drawRect(0f, 736f, sf, 784f, pr)

        // ==================== REGION 3: PHOTOGRAPHIC WOOL TROUSERS & OILED CALFSKIN LEATHER BOOTS (y = 814..1024) ====================
        // Dark wool trouser cuffs (y = 814..868)
        p.color = Color.rgb(52, 46, 42)
        c.drawRect(0f, 814f, sf, 868f, p)
        if (coatPhoto != null) {
            val trSrc = Rect((coatPhoto.width * 0.10f).toInt(), (coatPhoto.height * 0.46f).toInt(), (coatPhoto.width * 0.34f).toInt(), (coatPhoto.height * 0.68f).toInt())
            val darkWoolPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                colorFilter = ColorMatrixColorFilter(
                    ColorMatrix(
                        floatArrayOf(
                            0.32f, 0f, 0f, 0f, 4f,
                            0f, 0.29f, 0f, 0f, 3f,
                            0f, 0f, 0.27f, 0f, 2f,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                )
            }
            for (tx in 0 until 4) {
                c.drawBitmap(coatPhoto, trSrc, RectF(tx * 256f, 814f, (tx + 1) * 256f, 868f), darkWoolPaint)
            }
        }
        ph.color = Color.rgb(154, 154, 154)
        ch.drawRect(0f, 814f, sf, 868f, ph)
        pr.color = Color.rgb(214, 214, 214)
        cr.drawRect(0f, 814f, sf, 868f, pr)

        // Real photographic oiled dark-brown calfskin leather boots (sampled from coatPhoto leather belt!)
        if (coatPhoto != null) {
            val leatherSrc = Rect((coatPhoto.width * 0.74f).toInt(), (coatPhoto.height * 0.72f).toInt(), (coatPhoto.width * 0.96f).toInt(), (coatPhoto.height * 0.80f).toInt())
            val darkLeatherPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                colorFilter = ColorMatrixColorFilter(
                    ColorMatrix(
                        floatArrayOf(
                            0.62f, 0f, 0f, 0f, 0f,
                            0f, 0.56f, 0f, 0f, 0f,
                            0f, 0f, 0.52f, 0f, 0f,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                )
            }
            for (tx in 0 until 4) {
                c.drawBitmap(coatPhoto, leatherSrc, RectF(tx * 256f, 868f, (tx + 1) * 256f, 988f), darkLeatherPaint)
            }
        } else {
            p.color = Color.rgb(66, 44, 30)
            c.drawRect(0f, 868f, sf, 988f, p)
        }
        // Subtle vertical boot lighting & horizontal leather crease shading
        p.shader = LinearGradient(0f, 868f, 0f, 990f, Color.argb(42, 255, 224, 192), Color.argb(95, 22, 14, 10), Shader.TileMode.CLAMP)
        c.drawRect(0f, 868f, sf, 990f, p)
        p.shader = null
        ph.color = Color.rgb(134, 134, 134)
        ch.drawRect(0f, 868f, sf, 988f, ph)
        pr.color = Color.rgb(94, 94, 94) // supple oiled leather sheen
        cr.drawRect(0f, 868f, sf, 988f, pr)

        // Smooth crisscross boot laces & brass eyelets at front (x = 256)
        p.style = Paint.Style.STROKE
        p.color = Color.rgb(152, 114, 78)
        p.strokeWidth = 3.2f
        val laceYs = floatArrayOf(884f, 904f, 924f, 944f, 964f)
        for (idx in 0 until laceYs.size - 1) {
            c.drawLine(frontX - 18f, laceYs[idx], frontX + 18f, laceYs[idx + 1], p)
            c.drawLine(frontX + 18f, laceYs[idx], frontX - 18f, laceYs[idx + 1], p)
        }
        p.style = Paint.Style.FILL
        for (ly in laceYs) {
            for (ex in floatArrayOf(frontX - 20f, frontX + 20f)) {
                p.color = Color.rgb(228, 188, 100)
                c.drawCircle(ex, ly, 4.2f, p)
                ph.color = Color.rgb(198, 198, 198)
                ch.drawCircle(ex, ly, 4.4f, ph)
                pr.color = Color.rgb(48, 48, 48)
                cr.drawCircle(ex, ly, 4.4f, pr)
            }
        }
        // Thick stitched Goodyear welt & dark leather sole (y = 984..1024)
        p.color = Color.rgb(26, 20, 16)
        c.drawRect(0f, 988f, sf, sf, p)
        p.color = Color.rgb(112, 82, 52)
        c.drawRect(0f, 984f, sf, 992f, p)
        ph.color = Color.rgb(176, 176, 176)
        ch.drawRect(0f, 984f, sf, sf, ph)
        pr.color = Color.rgb(228, 228, 228)
        cr.drawRect(0f, 988f, sf, sf, pr)

        val brBmp = deriveSmoothPbrNormals(
            heightBmp = heightBmp,
            roughBmp = roughBmp,
            photoDiffuseBmp = bmp,
            bumpScale = 2.4f,
            photoMicroWeight = 0.22f,
            smoothPasses = 2
        )
        heightBmp.recycle()
        roughBmp.recycle()
        facePhoto?.recycle()
        hairPhoto?.recycle()
        coatPhoto?.recycle()
        return Pair(bmp, brBmp)
    }

    // 7A. Photorealistic 512x512 Dense European Oak Canopy Foliage Core (MatId.FOLIAGE)
    private fun createTreeFoliageCorePbr512(seed: Int, resources: Resources?): Pair<Bitmap, Bitmap> {
        val s = 512
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val photo = decodePhotoDrawable(resources, R.drawable.img_tree_canopy_albedo_1797693490939)
        if (photo != null) {
            val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            // Keep rich real photographic oak foliage with slight lift so inner crown never crushes black
            val cm = ColorMatrix(
                floatArrayOf(
                    1.08f, 0.03f, 0.00f, 0f, 10f,
                    0.01f, 1.06f, 0.00f, 0f, 12f,
                    0.00f, 0.01f, 1.02f, 0f, 6f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            p.colorFilter = ColorMatrixColorFilter(cm)
            c.drawBitmap(photo, null, Rect(0, 0, s, s), p)
            photo.recycle()
        } else {
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            val rng = FastRng(seed)
            c.drawColor(Color.rgb(66, 98, 42))
            for (i in 0 until 2400) {
                val v = 64 + rng.nextInt(108)
                p.color = Color.argb(195, (v * 0.72f).toInt(), v, (v * 0.44f).toInt())
                val cx = rng.nextFloat() * s; val cy = rng.nextFloat() * s
                val rx = 4f + rng.nextFloat() * 8f; val ry = 3f + rng.nextFloat() * 6f
                c.drawOval(RectF(cx - rx, cy - ry, cx + rx, cy + ry), p)
            }
        }
        val brBmp = deriveBumpRoughBitmap(bmp, roughBase = 0.64f, bumpScale = 3.8f)
        return Pair(bmp, brBmp)
    }

    // 7B. Photorealistic 512x512 Deeply Fissured Mature European Oak Bark (MatId.TREE_BARK)
    private fun createTreeBarkPbr512(seed: Int, resources: Resources?): Pair<Bitmap, Bitmap> {
        val s = 512
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val photo = decodePhotoDrawable(resources, R.drawable.img_tree_bark_albedo_1797693492173)
        if (photo != null) {
            val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            val cm = ColorMatrix(
                floatArrayOf(
                    1.08f, 0.02f, 0.00f, 0f, 6f,
                    0.01f, 1.05f, 0.00f, 0f, 5f,
                    0.00f, 0.01f, 1.00f, 0f, 3f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            p.colorFilter = ColorMatrixColorFilter(cm)
            c.drawBitmap(photo, null, Rect(0, 0, s, s), p)
            photo.recycle()
        } else {
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            val rng = FastRng(seed)
            c.drawColor(Color.rgb(66, 54, 44))
            for (i in 0 until 900) {
                val x = rng.nextFloat() * s
                val y = rng.nextFloat() * s
                val w = 3f + rng.nextFloat() * 10f
                val h = 24f + rng.nextFloat() * 90f
                val v = 36 + rng.nextInt(68)
                p.color = Color.argb(170, v + 14, v + 4, (v - 6).coerceAtLeast(14))
                c.drawRect(x, y, x + w, y + h, p)
            }
        }
        val brBmp = deriveBumpRoughBitmap(bmp, roughBase = 0.88f, bumpScale = 4.6f)
        return Pair(bmp, brBmp)
    }

    // Helper: Botanically accurate 7-lobed European Oak leaf (Quercus robur) silhouette path centered at origin, pointing -Y (up)
    private fun buildOakLeafPath(len: Float, wid: Float): Path {
        val path = Path()
        // Stem base at (0, 0) -> tip at (0, -len)
        path.moveTo(0f, 0f)
        // Left scalloped lobes ascending from petiole to apex
        path.cubicTo(-wid * 0.24f, -len * 0.08f, -wid * 0.44f, -len * 0.14f, -wid * 0.42f, -len * 0.24f)
        path.cubicTo(-wid * 0.40f, -len * 0.30f, -wid * 0.22f, -len * 0.32f, -wid * 0.26f, -len * 0.38f)
        path.cubicTo(-wid * 0.44f, -len * 0.42f, -wid * 0.56f, -len * 0.50f, -wid * 0.50f, -len * 0.60f)
        path.cubicTo(-wid * 0.46f, -len * 0.66f, -wid * 0.26f, -len * 0.66f, -wid * 0.28f, -len * 0.72f)
        path.cubicTo(-wid * 0.42f, -len * 0.78f, -wid * 0.40f, -len * 0.88f, -wid * 0.24f, -len * 0.92f)
        path.cubicTo(-wid * 0.14f, -len * 0.96f, -wid * 0.08f, -len * 1.02f, 0f, -len)
        // Right scalloped lobes descending symmetrically from apex back to petiole
        path.cubicTo(wid * 0.08f, -len * 1.02f, wid * 0.14f, -len * 0.96f, wid * 0.24f, -len * 0.92f)
        path.cubicTo(wid * 0.40f, -len * 0.88f, wid * 0.42f, -len * 0.78f, wid * 0.28f, -len * 0.72f)
        path.cubicTo(wid * 0.26f, -len * 0.66f, wid * 0.46f, -len * 0.66f, wid * 0.50f, -len * 0.60f)
        path.cubicTo(wid * 0.56f, -len * 0.50f, wid * 0.44f, -len * 0.42f, wid * 0.26f, -len * 0.38f)
        path.cubicTo(wid * 0.22f, -len * 0.32f, wid * 0.40f, -len * 0.30f, wid * 0.42f, -len * 0.24f)
        path.cubicTo(wid * 0.44f, -len * 0.14f, wid * 0.24f, -len * 0.08f, 0f, 0f)
        path.close()
        return path
    }

    // 7C. Photorealistic 1024x1024 Straight-RGBA 3D Tree Leaf Bough Spray Atlas (MatId.TREE_LEAVES)
    //     Top row (v = 0.00..0.50): 3 European Oak broadleaf bough sprays textured directly from studio oak photograph
    //     Bottom row (v = 0.50..1.00): 3 Norway Spruce / Pine evergreen needle bough sprays
    private fun createTreeLeavesAlphaPbr1024(seed: Int, resources: Resources?): Triple<Bitmap, ByteBuffer, Bitmap> {
        val s = 1024
        val rgbBmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val maskBmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val heightBmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val roughBmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)

        val rc = Canvas(rgbBmp)
        val mc = Canvas(maskBmp)
        val hc = Canvas(heightBmp)
        val rfc = Canvas(roughBmp)

        // Neutral lush mid-leaf base (will be overwritten by 6-pass edge RGB dilation so mipmaps NEVER bleed black!)
        rc.drawColor(Color.rgb(86, 122, 48))
        mc.drawColor(Color.BLACK)
        hc.drawColor(Color.rgb(96, 96, 96))
        rfc.drawColor(Color.rgb(156, 156, 156))

        val leafPhotoRaw = decodePhotoDrawable(resources, R.drawable.img_tree_canopy_albedo_1797693490939)
        val leafPhoto = if (leafPhotoRaw != null) {
            val scaled = Bitmap.createScaledBitmap(leafPhotoRaw, 512, 512, true)
            leafPhotoRaw.recycle()
            scaled
        } else {
            null
        }
        val photoShader = leafPhoto?.let { BitmapShader(it, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT) }
        val shaderMat = Matrix()

        val rng = FastRng(seed)
        val pRgb = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val pMask = Paint(Paint.ANTI_ALIAS_FLAG)
        val pH = Paint(Paint.ANTI_ALIAS_FLAG)
        val pR = Paint(Paint.ANTI_ALIAS_FLAG)
        val pVein = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }

        fun drawTwig(
            x0: Float, y0: Float, x1: Float, y1: Float, w0: Float, w1: Float,
            rCol: Int, gCol: Int, bCol: Int
        ) {
            val dx = x1 - x0; val dy = y1 - y0
            val len = hypot(dx, dy).coerceAtLeast(1f)
            val nx = -dy / len; val ny = dx / len
            val mx = (x0 + x1) * 0.5f + nx * (rng.nextFloat() - 0.5f) * len * 0.14f
            val my = (y0 + y1) * 0.5f + ny * (rng.nextFloat() - 0.5f) * len * 0.14f
            val path = Path().apply {
                moveTo(x0 - nx * w0, y0 - ny * w0)
                quadTo(mx - nx * (w0 + w1) * 0.5f, my - ny * (w0 + w1) * 0.5f, x1 - nx * w1, y1 - ny * w1)
                lineTo(x1 + nx * w1, y1 + ny * w1)
                quadTo(mx + nx * (w0 + w1) * 0.5f, my + ny * (w0 + w1) * 0.5f, x0 + nx * w0, y0 + ny * w0)
                close()
            }
            pRgb.shader = null
            pRgb.colorFilter = null
            pRgb.style = Paint.Style.FILL
            pRgb.color = Color.rgb(rCol, gCol, bCol)
            rc.drawPath(path, pRgb)
            pMask.style = Paint.Style.FILL
            pMask.color = Color.WHITE
            mc.drawPath(path, pMask)
            pH.style = Paint.Style.FILL
            pH.color = Color.rgb(122, 122, 122)
            hc.drawPath(path, pH)
            pR.style = Paint.Style.FILL
            pR.color = Color.rgb(228, 228, 228)
            rfc.drawPath(path, pR)
        }

        // =========================================================================
        // ROW 0 (y = 0..512): 3 Lush Photorealistic European Oak Bough Sprays
        // =========================================================================
        val tileW = s / 3f
        val oakRowH = 512f
        for (col in 0 until 3) {
            val xLeft = col * tileW
            val cx = xLeft + tileW * 0.5f
            val baseY = oakRowH - 18f

            // Main woody forked oak branch & 6 lateral shoots
            val shootTips = ArrayList<FloatArray>()
            val trunkTopX = cx + (rng.nextFloat() - 0.5f) * 28f
            val trunkTopY = 128f + rng.nextFloat() * 34f
            drawTwig(cx, baseY, trunkTopX, trunkTopY, 6.5f, 2.2f, 68, 52, 36)
            shootTips.add(floatArrayOf(trunkTopX, trunkTopY, -90f))

            val sideAngles = floatArrayOf(-142f, -124f, -108f, -72f, -56f, -38f)
            for (si in sideAngles.indices) {
                val frac = 0.24f + (si % 3) * 0.22f + rng.nextFloat() * 0.08f
                val sx = cx + (trunkTopX - cx) * frac
                val sy = baseY + (trunkTopY - baseY) * frac
                val angDeg = sideAngles[si] + (rng.nextFloat() - 0.5f) * 14f
                val angRad = Math.toRadians(angDeg.toDouble()).toFloat()
                val slen = (105f + rng.nextFloat() * 58f) * (1.05f - frac * 0.25f)
                val ex = (sx + cos(angRad) * slen).coerceIn(xLeft + 46f, xLeft + tileW - 46f)
                val ey = (sy + sin(angRad) * slen).coerceIn(66f, oakRowH - 76f)
                drawTwig(sx, sy, ex, ey, 3.6f, 1.5f, 74, 58, 40)
                shootTips.add(floatArrayOf(ex, ey, angDeg))
                shootTips.add(floatArrayOf((sx + ex) * 0.52f, (sy + ey) * 0.52f, angDeg + (if (si < 3) -16f else 16f)))
            }

            // Paint 3 depth tiers of crisp lobed oak leaves textured with the real oak leaf photograph!
            // Tier 0: Shaded deep inner leaves; Tier 1: Rich mid leaves; Tier 2: Sunlit foreground leaves
            val tierCounts = intArrayOf(15, 16, 13)
            for (tier in 0 until 3) {
                val count = tierCounts[tier]
                val tierLift = when (tier) { 0 -> 0.80f; 1 -> 1.06f; else -> 1.24f }
                val tierH = when (tier) { 0 -> 132; 1 -> 178; else -> 224 }
                val tierRough = when (tier) { 0 -> 182; 1 -> 146; else -> 118 }
                for (li in 0 until count) {
                    val anchor = shootTips[(li + tier * 5 + col * 3) % shootTips.size]
                    val jitterR = 14f + rng.nextFloat() * (if (tier == 0) 44f else 34f)
                    val jAng = rng.nextFloat() * 6.2831853f
                    var lx = anchor[0] + cos(jAng) * jitterR
                    var ly = anchor[1] + sin(jAng) * jitterR
                    val leafLen = (72f + rng.nextFloat() * 48f) * (if (tier == 2) 0.88f else 1.04f)
                    val leafWid = leafLen * (0.64f + rng.nextFloat() * 0.16f)

                    // Keep full leaf strictly inside its column tile with safe 14px margin so UV clamping never clips!
                    val padX = leafWid * 0.56f + 12f
                    lx = lx.coerceIn(xLeft + padX, xLeft + tileW - padX)
                    ly = ly.coerceIn(leafLen * 0.82f + 16f, oakRowH - 22f)

                    // Radiate leaves outward from the bough center naturally
                    val radialDeg = Math.toDegrees(atan2((ly - (baseY - 120f)).toDouble(), (lx - cx).toDouble())).toFloat() + 90f
                    val rotDeg = radialDeg + (rng.nextFloat() - 0.5f) * 62f

                    val leafPath = buildOakLeafPath(leafLen, leafWid)

                    // Subtle soft leaf-on-leaf AO shadow on tiers 1..2 for crisp 3D depth separation
                    if (tier > 0) {
                        rc.save()
                        rc.translate(lx + 4f, ly + 6f)
                        rc.rotate(rotDeg)
                        pRgb.shader = null
                        pRgb.colorFilter = null
                        pRgb.style = Paint.Style.FILL
                        pRgb.color = Color.argb(66, 16, 26, 10)
                        rc.drawPath(leafPath, pRgb)
                        rc.restore()
                    }

                    // Fill leaf RGB directly from the studio oak photograph with per-leaf rotation & natural sunlit warmth!
                    rc.save()
                    rc.translate(lx, ly)
                    rc.rotate(rotDeg)
                    if (photoShader != null) {
                        shaderMat.reset()
                        shaderMat.postScale(0.75f + rng.nextFloat() * 0.55f, 0.75f + rng.nextFloat() * 0.55f)
                        shaderMat.postRotate(rng.nextFloat() * 360f)
                        shaderMat.postTranslate(rng.nextFloat() * 512f, rng.nextFloat() * 512f)
                        photoShader.setLocalMatrix(shaderMat)
                        pRgb.shader = photoShader
                        val warmth = (rng.nextFloat() - 0.5f) * 0.14f
                        val rScale = (tierLift + warmth).coerceIn(0.66f, 1.42f)
                        val gScale = (tierLift + 0.04f + warmth * 0.4f).coerceIn(0.72f, 1.44f)
                        val bScale = (tierLift - 0.04f - warmth * 0.3f).coerceIn(0.60f, 1.32f)
                        val addG = if (tier == 2) 14f else if (tier == 1) 8f else 0f
                        pRgb.colorFilter = ColorMatrixColorFilter(
                            ColorMatrix(
                                floatArrayOf(
                                    rScale, 0f, 0f, 0f, addG * 0.7f,
                                    0f, gScale, 0f, 0f, addG,
                                    0f, 0f, bScale, 0f, addG * 0.25f,
                                    0f, 0f, 0f, 1f, 0f
                                )
                            )
                        )
                    } else {
                        pRgb.shader = null
                        pRgb.colorFilter = null
                        pRgb.color = Color.rgb(
                            (84 * tierLift).toInt().coerceIn(32, 168),
                            (124 * tierLift).toInt().coerceIn(48, 206),
                            (44 * tierLift).toInt().coerceIn(20, 102)
                        )
                    }
                    pRgb.style = Paint.Style.FILL
                    rc.drawPath(leafPath, pRgb)

                    // Soft sunlit apex highlight gradient + delicate botanical midrib & lateral leaf veins!
                    pRgb.colorFilter = null
                    pRgb.shader = LinearGradient(
                        0f, 0f, 0f, -leafLen,
                        Color.argb(68, 22, 36, 12),
                        Color.argb(46, 178, 208, 86),
                        Shader.TileMode.CLAMP
                    )
                    rc.drawPath(leafPath, pRgb)
                    pRgb.shader = null

                    // Crisp organic midrib + 4 pairs of lateral oak veins
                    pVein.strokeWidth = (leafLen * 0.022f).coerceIn(1.1f, 2.4f)
                    pVein.color = Color.argb(145, (148 * tierLift).toInt().coerceIn(80, 212), (178 * tierLift).toInt().coerceIn(104, 232), (82 * tierLift).toInt().coerceIn(48, 134))
                    rc.drawLine(0f, -2f, 0f, -leafLen * 0.90f, pVein)
                    pVein.strokeWidth = (leafLen * 0.013f).coerceIn(0.8f, 1.5f)
                    for (vIdx in 1..4) {
                        val vy = -leafLen * (0.16f + vIdx * 0.17f)
                        val vx = leafWid * (0.34f - abs(vIdx - 2.3f) * 0.055f)
                        rc.drawLine(0f, vy, -vx, vy - leafLen * 0.10f, pVein)
                        rc.drawLine(0f, vy, vx, vy - leafLen * 0.10f, pVein)
                    }
                    rc.restore()

                    // Crisp anti-aliased alpha silhouette + cupped leaf heightmap + cuticle roughness
                    mc.save(); mc.translate(lx, ly); mc.rotate(rotDeg)
                    pMask.color = Color.WHITE
                    mc.drawPath(leafPath, pMask)
                    mc.restore()

                    hc.save(); hc.translate(lx, ly); hc.rotate(rotDeg)
                    pH.color = Color.rgb(tierH, tierH, tierH)
                    hc.drawPath(leafPath, pH)
                    pVein.strokeWidth = 2.0f
                    pVein.color = Color.rgb((tierH + 22).coerceAtMost(255), (tierH + 22).coerceAtMost(255), (tierH + 22).coerceAtMost(255))
                    hc.drawLine(0f, -2f, 0f, -leafLen * 0.88f, pVein)
                    hc.restore()

                    rfc.save(); rfc.translate(lx, ly); rfc.rotate(rotDeg)
                    pR.color = Color.rgb(tierRough, tierRough, tierRough)
                    rfc.drawPath(leafPath, pR)
                    rfc.restore()
                }
            }
        }

        // =========================================================================
        // ROW 1 (y = 512..1024): 3 Feathery Norway Spruce / Pine Conifer Needle Boughs
        // =========================================================================
        val conTop = 512f
        val conBot = 1024f
        val pNeedle = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
        val pNeedleMask = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; color = Color.WHITE }
        val pNeedleH = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
        val pNeedleR = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }

        fun drawNeedleFrondBranch(
            sx: Float, sy: Float, ex: Float, ey: Float,
            needleLenBase: Float, denseSteps: Int, brightLift: Float, hVal: Int, rVal: Int
        ) {
            drawTwig(sx, sy, ex, ey, 2.6f, 1.0f, 78, 52, 34)
            val dx = ex - sx; val dy = ey - sy
            val baseAng = atan2(dy, dx)
            for (st in 0..denseSteps) {
                val t = st.toFloat() / denseSteps
                val bx = sx + dx * t
                val by = sy + dy * t
                val taper = (1.0f - t * 0.56f).coerceAtLeast(0.32f)
                val nLen = needleLenBase * taper * (0.82f + rng.nextFloat() * 0.36f)
                for (side in intArrayOf(-1, 1)) {
                    val spread = side * (0.52f + rng.nextFloat() * 0.42f)
                    val ang = baseAng + spread
                    val nx = bx + cos(ang) * nLen
                    val ny = by + sin(ang) * nLen
                    val tipBright = (0.84f + t * 0.34f) * brightLift
                    val gVal = (108f * tipBright + rng.nextFloat() * 24f).toInt().coerceIn(34, 178)
                    val rCol = (52f * tipBright + rng.nextFloat() * 14f).toInt().coerceIn(18, 114)
                    val bCol = (46f * tipBright + rng.nextFloat() * 12f).toInt().coerceIn(16, 98)
                    val sw = (3.4f * taper + 1.2f).coerceIn(1.6f, 4.4f)
                    pNeedle.strokeWidth = sw
                    pNeedle.color = Color.rgb(rCol, gVal, bCol)
                    rc.drawLine(bx, by, nx, ny, pNeedle)
                    pNeedleMask.strokeWidth = sw + 0.6f
                    mc.drawLine(bx, by, nx, ny, pNeedleMask)
                    pNeedleH.strokeWidth = sw
                    pNeedleH.color = Color.rgb(hVal, hVal, hVal)
                    hc.drawLine(bx, by, nx, ny, pNeedleH)
                    pNeedleR.strokeWidth = sw
                    pNeedleR.color = Color.rgb(rVal, rVal, rVal)
                    rfc.drawLine(bx, by, nx, ny, pNeedleR)
                }
            }
        }

        for (col in 0 until 3) {
            val xLeft = col * tileW
            val cx = xLeft + tileW * 0.5f
            val baseY = conBot - 18f
            val apexX = cx + (rng.nextFloat() - 0.5f) * 18f
            val apexY = conTop + 34f + rng.nextFloat() * 18f

            // Central conifer spine + 10 pairs of feathery lateral needle shoots
            drawNeedleFrondBranch(cx, baseY, apexX, apexY, 34f, 42, 0.92f, 152, 166)
            for (tier in 0 until 9) {
                val frac = 0.14f + tier * 0.092f
                val bx = cx + (apexX - cx) * frac
                val by = baseY + (apexY - baseY) * frac
                val bLen = (132f * (1.0f - frac * 0.58f) + rng.nextFloat() * 22f)
                val lift = 0.84f + frac * 0.34f
                val hv = (146 + (frac * 78f).toInt()).coerceIn(140, 232)
                val rv = (172 - (frac * 40f).toInt()).coerceIn(124, 180)
                for (side in intArrayOf(-1, 1)) {
                    val angDeg = -90f + side * (56f - frac * 22f) + (rng.nextFloat() - 0.5f) * 10f
                    val ang = Math.toRadians(angDeg.toDouble()).toFloat()
                    val ex = (bx + cos(ang) * bLen).coerceIn(xLeft + 26f, xLeft + tileW - 26f)
                    val ey = (by + sin(ang) * bLen).coerceIn(conTop + 26f, conBot - 24f)
                    drawNeedleFrondBranch(bx, by, ex, ey, 28f * (1.0f - frac * 0.3f), 26, lift, hv, rv)
                    // Secondary sub-branchlet for lush feathery evergreen volume
                    if (tier < 6) {
                        val mx = (bx + ex) * 0.52f
                        val my = (by + ey) * 0.52f
                        val subAng = ang + side * 0.42f
                        val subLen = bLen * 0.48f
                        val sx2 = (mx + cos(subAng) * subLen).coerceIn(xLeft + 22f, xLeft + tileW - 22f)
                        val sy2 = (my + sin(subAng) * subLen).coerceIn(conTop + 22f, conBot - 22f)
                        drawNeedleFrondBranch(mx, my, sx2, sy2, 22f, 16, lift * 1.06f, (hv + 14).coerceAtMost(246), (rv - 10).coerceAtLeast(116))
                    }
                }
            }
        }

        // 6-pass RGB edge dilation into transparent pixels -> ZERO dark/black halo fringes across all mipmap levels!
        val rgbPx = IntArray(s * s)
        val maskPx = IntArray(s * s)
        rgbBmp.getPixels(rgbPx, 0, s, 0, 0, s, s)
        maskBmp.getPixels(maskPx, 0, s, 0, 0, s, s)
        maskBmp.recycle()

        val alphaArr = IntArray(s * s) { (maskPx[it] shr 16) and 0xFF }
        var filled = BooleanArray(s * s) { alphaArr[it] >= 96 }
        var curRgb = rgbPx.copyOf()
        val nextRgb = IntArray(s * s)
        val nextFilled = BooleanArray(s * s)
        for (pass in 0 until 6) {
            System.arraycopy(curRgb, 0, nextRgb, 0, curRgb.size)
            System.arraycopy(filled, 0, nextFilled, 0, filled.size)
            for (y in 0 until s) {
                val row = y * s
                val yUp = if (y > 0) (y - 1) * s else row
                val yDn = if (y < s - 1) (y + 1) * s else row
                for (x in 0 until s) {
                    val idx = row + x
                    if (filled[idx]) continue
                    var rSum = 0; var gSum = 0; var bSum = 0; var cnt = 0
                    val xL = if (x > 0) x - 1 else x
                    val xR = if (x < s - 1) x + 1 else x
                    val n0 = row + xL; if (filled[n0]) { val c0 = curRgb[n0]; rSum += (c0 shr 16) and 0xFF; gSum += (c0 shr 8) and 0xFF; bSum += c0 and 0xFF; cnt++ }
                    val n1 = row + xR; if (filled[n1]) { val c1 = curRgb[n1]; rSum += (c1 shr 16) and 0xFF; gSum += (c1 shr 8) and 0xFF; bSum += c1 and 0xFF; cnt++ }
                    val n2 = yUp + x;  if (filled[n2]) { val c2 = curRgb[n2]; rSum += (c2 shr 16) and 0xFF; gSum += (c2 shr 8) and 0xFF; bSum += c2 and 0xFF; cnt++ }
                    val n3 = yDn + x;  if (filled[n3]) { val c3 = curRgb[n3]; rSum += (c3 shr 16) and 0xFF; gSum += (c3 shr 8) and 0xFF; bSum += c3 and 0xFF; cnt++ }
                    if (cnt > 0) {
                        nextRgb[idx] = Color.argb(255, rSum / cnt, gSum / cnt, bSum / cnt)
                        nextFilled[idx] = true
                    }
                }
            }
            val tmpR = curRgb; curRgb = nextRgb.copyOf()
            System.arraycopy(nextFilled, 0, filled, 0, filled.size)
            @Suppress("UNUSED_VARIABLE") val unused = tmpR
        }
        rgbBmp.setPixels(curRgb, 0, s, 0, 0, s, s)

        val buf = ByteBuffer.allocateDirect(s * s * 4)
        for (i in curRgb.indices) {
            val c = curRgb[i]
            buf.put(((c shr 16) and 0xFF).toByte())
            buf.put(((c shr 8) and 0xFF).toByte())
            buf.put((c and 0xFF).toByte())
            buf.put(alphaArr[i].toByte())
        }
        buf.position(0)

        val brBmp = deriveSmoothPbrNormals(
            heightBmp = heightBmp,
            roughBmp = roughBmp,
            photoDiffuseBmp = rgbBmp,
            bumpScale = 3.8f,
            photoMicroWeight = 0.24f,
            smoothPasses = 1
        )
        heightBmp.recycle()
        roughBmp.recycle()
        leafPhoto?.recycle()
        return Triple(rgbBmp, buf, brBmp)
    }

    // 8. Soot-Stained European Red-Brown Chimney Brick (192x192)
    private fun drawChimneyBitmap(seed: Int): Bitmap {
        val s = 192
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = FastRng(seed)

        c.drawColor(Color.rgb(108, 102, 92))
        val rh = s / 14f
        for (r in 0 until 14) {
            val y = r * rh
            val off = (r % 2) * 14f
            for (col in -1 until 9) {
                val x = col * 28f + off
                val d = ((rng.nextFloat() - 0.5f) * 28f).toInt()
                p.color = Color.rgb((132 + d).coerceIn(62, 178), (74 + (d * 0.7f).toInt()).coerceIn(38, 122), (56 + (d * 0.55f).toInt()).coerceIn(32, 96))
                c.drawRect(x + 1.2f, y + 1.2f, x + 26.8f, y + rh - 1.2f, p)
            }
        }
        // Realistic chimney-top coal soot darkening
        p.shader = LinearGradient(0f, 0f, 0f, 52f, Color.argb(130, 26, 22, 20), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, s.toFloat(), 52f, p)
        p.shader = null
        return bmp
    }

    // 9. Woven Canvas Fabric (128x128)
    private fun drawCanvasFabricBitmap(seed: Int): Bitmap {
        val s = 128
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = FastRng(seed)
        c.drawColor(Color.rgb(234, 232, 226))
        for (i in 0 until 420) {
            val v = 200 + rng.nextInt(48)
            p.color = Color.argb(78, v, v, v)
            val x = rng.nextFloat() * s; val y = rng.nextFloat() * s
            c.drawRect(x, y, x + 3f + rng.nextFloat() * 10f, y + 1.5f, p)
        }
        return bmp
    }

    private fun drawSmokeBitmap(seed: Int): Bitmap {
        val s = 64
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = FastRng(seed)
        c.drawColor(Color.rgb(232, 230, 224))
        for (i in 0 until 60) {
            val v = 212 + rng.nextInt(38)
            p.color = Color.argb(80, v, v, v)
            c.drawCircle(rng.nextFloat() * s, rng.nextFloat() * s, 4f + rng.nextFloat() * 8f, p)
        }
        return bmp
    }

    /**
     * Ultra-Crisp 2048x2048 Seamless Village Ground Map with Baked Foundation Contact AO:
     * Mottled European meadow, wind-swept golden wheat field, 38 dark plowed potato furrows,
     * 6 fenced sheep pasture paddocks with worn barn yards, city block stone/dirt courtyards,
     * central marketplace cobblestones, 14 unpaved ochre-beige dirt roads with wheel ruts,
     * and soft baked contact ambient occlusion beneath all buildings and fences!
     */
    private fun drawMasterGroundBitmap2048(): Bitmap {
        val w = 2048
        val h = 2048
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = FastRng(1800)

        fun toU(x: Float) = ((x + AnnoLayout.WORLD_W * 0.5f) / AnnoLayout.WORLD_W) * w
        fun toV(z: Float) = ((z + AnnoLayout.WORLD_D * 0.5f) / AnnoLayout.WORLD_D) * h
        fun toSW(dx: Float) = (dx / AnnoLayout.WORLD_W) * w
        fun toSH(dz: Float) = (dz / AnnoLayout.WORLD_D) * h

        // A. Transparent bare-meadow base so MAIN_FS composites the exact outside-world meadow PBR tile
        //    underneath all locked village roads, fields, cobbles, pastures, courtyards & baked contact AO!
        p.alpha = 255

        // B. Ultra-Detailed Harvest-Season Golden Paddy Ground (organic earthen headland, subtle planted rows, wind waves & baked stack AO)
        run {
            val wf = AnnoLayout.wheatField
            val x0 = toU(wf.x - wf.w * 0.5f); val y0 = toV(wf.z - wf.d * 0.5f)
            val pw = toSW(wf.w); val ph = toSH(wf.d)

            // Soft organic grassy-earth headland border (논두렁) blending naturally into the locked meadow
            p.style = Paint.Style.FILL
            p.color = Color.argb(128, 118, 102, 58)
            c.drawRoundRect(RectF(x0 - 7f, y0 - 7f, x0 + pw + 7f, y0 + ph + 7f), 12f, 12f, p)
            p.color = Color.argb(196, 134, 112, 62)
            c.drawRoundRect(RectF(x0 - 3f, y0 - 3f, x0 + pw + 3f, y0 + ph + 3f), 7f, 7f, p)

            c.save()
            c.clipRect(x0, y0, x0 + pw, y0 + ph)

            // Rich warm stubble-earth base
            p.color = Color.rgb(144, 114, 46)
            c.drawRect(x0, y0, x0 + pw, y0 + ph, p)

            // 40 subtle parallel planted grain rows (shadowed soil-stubble troughs + sunlit golden ridges)
            val numRows = 40
            val rowStep = ph / numRows
            for (r in 0 until numRows) {
                val ry = y0 + r * rowStep
                p.color = Color.argb(150, 116, 88, 34)
                c.drawRect(x0, ry, x0 + pw, ry + rowStep * 0.36f, p)
                p.color = Color.argb(215, 198, 162, 60)
                c.drawRect(x0, ry + rowStep * 0.34f, x0 + pw, ry + rowStep * 0.92f, p)
            }

            // Natural diagonal afternoon wind-wave luminance sweeps across the golden field
            for (i in 0 until 42) {
                val wx = x0 + rng.nextFloat() * pw
                val wy = y0 + rng.nextFloat() * ph
                val rad = 24f + rng.nextFloat() * 48f
                val bright = (sin(wx * 0.018f + wy * 0.012f) > -0.05f)
                val col = if (bright) Color.argb(72, 238, 208, 106) else Color.argb(64, 128, 96, 34)
                p.shader = RadialGradient(wx, wy, rad, col, Color.TRANSPARENT, Shader.TileMode.CLAMP)
                c.drawCircle(wx, wy, rad, p)
            }
            p.shader = null

            // 11,000 fine botanical golden stalks & sunlit grain ear specks flowing in the breeze
            val wTones = intArrayOf(
                Color.rgb(220, 186, 84), Color.rgb(176, 140, 48), Color.rgb(240, 214, 118),
                Color.rgb(198, 162, 60), Color.rgb(144, 112, 36), Color.rgb(232, 198, 96)
            )
            p.style = Paint.Style.STROKE
            p.strokeCap = Paint.Cap.ROUND
            for (i in 0 until 11000) {
                val gx = x0 + rng.nextFloat() * pw
                val gy = y0 + rng.nextFloat() * ph
                val wave = sin(gy * 0.032f + gx * 0.022f)
                p.color = wTones[rng.nextInt(wTones.size)]
                p.strokeWidth = 0.85f + rng.nextFloat() * 1.15f
                c.drawLine(gx, gy, gx + 3.4f + wave * 3.8f, gy - 4.8f - rng.nextFloat() * 7.2f, p)
            }
            p.style = Paint.Style.FILL

            // Subtle dark earthen perimeter levee rim inside clip + baked contact shadows under the 18 grain stacks
            val hsGround = arrayOf(
                floatArrayOf(-0.36f, -0.34f), floatArrayOf(-0.14f, -0.32f), floatArrayOf(0.16f, -0.36f), floatArrayOf(0.34f, -0.26f),
                floatArrayOf(-0.38f, -0.10f), floatArrayOf(-0.18f, -0.06f), floatArrayOf(0.06f, -0.12f), floatArrayOf(0.28f, -0.04f),
                floatArrayOf(-0.32f, 0.14f), floatArrayOf(-0.08f, 0.16f), floatArrayOf(0.18f, 0.12f), floatArrayOf(0.36f, 0.20f),
                floatArrayOf(-0.28f, 0.34f), floatArrayOf(-0.02f, 0.36f), floatArrayOf(0.24f, 0.34f), floatArrayOf(-0.16f, -0.19f),
                floatArrayOf(0.04f, 0.02f), floatArrayOf(0.32f, -0.16f)
            )
            for (hp in hsGround) {
                val hx = toU(wf.x + hp[0] * wf.w) + 5f
                val hy = toV(wf.z + hp[1] * wf.d) + 4f
                p.shader = RadialGradient(hx, hy, 18f, Color.argb(122, 62, 46, 18), Color.TRANSPARENT, Shader.TileMode.CLAMP)
                c.drawCircle(hx, hy, 18f, p)
            }
            p.shader = null
            c.restore()
        }

        // C. Plowed Potato / Crop Field (38 crisp dark soil furrows + lush green leafy ridges)
        run {
            val pf = AnnoLayout.potatoField
            val x0 = toU(pf.x - pf.w * 0.5f); val y0 = toV(pf.z - pf.d * 0.5f)
            val pw = toSW(pf.w); val ph = toSH(pf.d)
            c.save()
            c.clipRect(x0, y0, x0 + pw, y0 + ph)
            p.color = Color.rgb(64, 51, 38)
            c.drawRect(x0, y0, x0 + pw, y0 + ph, p)
            val numRows = 38
            val step = pw / numRows
            for (r in 0 until numRows) {
                val rx = x0 + r * step
                p.color = Color.rgb(44, 34, 24)
                c.drawRect(rx, y0, rx + step * 0.34f, y0 + ph, p)
                p.color = Color.rgb(86, 68, 52)
                c.drawRect(rx + step * 0.34f, y0, rx + step * 0.78f, y0 + ph, p)
                var py = y0 + 4f
                while (py < y0 + ph) {
                    p.color = if (rng.nextFloat() > 0.35f) Color.rgb(75, 95, 44) else Color.rgb(92, 114, 54)
                    c.drawCircle(rx + step * 0.56f + (rng.nextFloat() - 0.5f) * 2f, py + (rng.nextFloat() - 0.5f) * 2f, 2.5f + rng.nextFloat() * 1.6f, p)
                    py += 7.5f
                }
            }
            c.restore()
        }

        // D. Six Enclosed Sheep Pastures (harmonized lush grass backup under high-res PASTURE_GROUND — zero dark edge stroke!)
        for (pasture in AnnoLayout.pastures) {
            val x0 = toU(pasture.x - pasture.w * 0.5f); val y0 = toV(pasture.z - pasture.d * 0.5f)
            val pw = toSW(pasture.w); val ph = toSH(pasture.d)
            p.color = Color.argb(145, 86, 108, 48)
            c.drawRect(x0, y0, x0 + pw, y0 + ph, p)
            val cx = toU(pasture.x); val cy = toV(pasture.z)
            p.shader = RadialGradient(cx, cy, max(8f, pw * 0.38f), Color.argb(188, 134, 116, 84), Color.argb(0, 134, 116, 84), Shader.TileMode.CLAMP)
            c.drawRect(x0, y0, x0 + pw, y0 + ph, p)
            p.shader = null
        }

        // E. Subtle dirt & flagstone courtyard backing + soft foundation AO under city blocks
        for (blk in AnnoLayout.cityBlocks) {
            val x0 = toU(blk.x - blk.w * 0.5f); val y0 = toV(blk.z - blk.d * 0.5f)
            val pw = toSW(blk.w); val ph = toSH(blk.d)
            p.color = Color.argb(142, 114, 104, 78)
            c.drawRect(x0, y0, x0 + pw, y0 + ph, p)
            for (i in 0 until 75) {
                p.color = if (rng.nextFloat() > 0.5f) Color.argb(90, 80, 96, 46) else Color.argb(90, 146, 132, 102)
                val rx = x0 + rng.nextFloat() * pw; val ry = y0 + rng.nextFloat() * ph
                c.drawRect(rx, ry, rx + 6f + rng.nextFloat() * 14f, ry + 6f + rng.nextFloat() * 14f, p)
            }
            // Baked soft contact-AO beneath each of the 8 house footprints in the block!
            val cellW = pw / 4f; val cellH = ph / 2f
            for (r in 0 until 2) for (col in 0 until 4) {
                val hcx = x0 + (col + 0.5f) * cellW
                val hcy = y0 + (r + 0.5f) * cellH
                p.shader = RadialGradient(hcx, hcy, cellW * 0.62f, Color.argb(110, 22, 18, 12), Color.TRANSPARENT, Shader.TileMode.CLAMP)
                c.drawCircle(hcx, hcy, cellW * 0.62f, p)
            }
            p.shader = null
        }

        // F. Central Marketplace Cobblestone Square (crisp stone pavers!)
        run {
            val m = AnnoLayout.marketPlaza
            val x0 = toU(m.x - m.w * 0.5f); val y0 = toV(m.z - m.d * 0.5f)
            val pw = toSW(m.w); val ph = toSH(m.d)
            p.color = Color.rgb(120, 108, 88)
            c.drawRect(x0, y0, x0 + pw, y0 + ph, p)
            var y = y0
            while (y < y0 + ph) {
                var x = x0
                while (x < x0 + pw) {
                    val v = 136 + rng.nextInt(36)
                    p.color = Color.rgb(v, (v * 0.94f).toInt(), (v * 0.82f).toInt())
                    c.drawRect(x + 0.8f, y + 0.8f, x + 5.0f, y + 5.0f, p)
                    x += 5.8f
                }
                y += 5.8f
            }
        }

        // G. All 14 Realistic Country Dirt Roads (exact filleted SDF, organic loam, wheel ruts, clean plaza rim)
        WorldPbrTextures.paintVillageDirtRoads2048(c, w, h, AnnoLayout.roads, AnnoLayout.marketPlaza)
        p.style = Paint.Style.FILL

        // H. Baked soft foundation contact AO beneath major landmarks & sheep barns
        fun drawGroundAO(wx: Float, wz: Float, rxWorld: Float) {
            val u = toU(wx); val v = toV(wz); val r = toSW(rxWorld)
            p.shader = RadialGradient(u, v, r, Color.argb(115, 20, 16, 10), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            c.drawCircle(u, v, r, p)
            p.shader = null
        }
        drawGroundAO(AnnoLayout.marketPlaza.x, AnnoLayout.marketPlaza.z - 2.1f, 5.2f)
        drawGroundAO(AnnoLayout.festivalPark.x, AnnoLayout.festivalPark.z - 0.8f, 3.8f)
        drawGroundAO(AnnoLayout.grainFarmX, AnnoLayout.grainFarmZ, 5.2f)
        drawGroundAO(AnnoLayout.warehouseX, AnnoLayout.warehouseZ, 6.8f)
        drawGroundAO(AnnoLayout.distilleryX, AnnoLayout.distilleryZ, 4.4f)
        for (pasture in AnnoLayout.pastures) drawGroundAO(pasture.x, pasture.z, 3.6f)

        return bmp
    }
}
