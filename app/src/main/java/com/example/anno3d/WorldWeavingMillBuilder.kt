package com.example.anno3d

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class WorldWeavingMillData(
    val matChunks: List<WorldMatChunk>,
    val shadowVerts: FloatArray,
    val waterVerts: FloatArray
)

data class WeavingWorkerUnitMesh(
    val bodyVerts: FloatArray,
    val coatVerts: FloatArray,
    val propVerts: FloatArray
)

enum class WeavingWorkerRole {
    LOOM_WEAVER,
    DYE_MASTER,
    CLOTH_PORTER
}

data class WeavingWorkerActor(
    val role: WeavingWorkerRole,
    val homeLx: Float,
    val homeLz: Float,
    val faceYaw: Float,
    val shirtR: Float,
    val shirtG: Float,
    val shirtB: Float,
    val phaseOffset: Float,
    val loopIndex: Int
)

/**
 * Ultra-Detailed Anno 1800 Industrial Weaving Mill & Silk Dye Yard ("아노 직조 공장")
 * Sited on the NE Artisan Boulevard at (WEAVING_MILL_X = 152, WEAVING_MILL_Z = -152),
 * directly between the Silkworm Farm (East) and Garment Workshop (West).
 *
 * Features:
 * - 41m x 33m cobblestone industrial compound with red-brick perimeter walls & East, West & South
 *   trade gates crowned with woven-cloth banners & copper corner lanterns
 * - North-Center: Grand 2-Story Red-Brick Anno Textile Mill with rhythmic brick pilasters, 10 tall
 *   glowing arched factory windows, iconic 3-bay Sawtooth Skylight Slate Roof, 14m tall tapered
 *   red-brick smokestack with iron tension rings, brick boiler annex & spoked brass/iron flywheel
 * - South-East Open Loom & Spool Shed: Timber & slate pavilion housing 3 detailed 3D Jacquard Power
 *   Looms weaving scarlet, indigo & gold silk + towering stacks of raw ivory silk yarn spools
 * - West Wing Dye House & Drying Yard: 4 circular stone-rimmed open dye vats (live animated water +
 *   crimson, indigo, saffron & emerald dye surfaces + stirring poles) & 6 tall timber cloth-drying
 *   frames draped with long colorful silk curtains
 * - South Courtyard: Rolled dyed-fabric pallets & 4-wheeled Cloth Freight Wagon heading West
 * - 8 Articulated 60fps Mill Workers (Loom Weavers, Dye Masters & Cloth Porters)
 */
object WorldWeavingMillBuilder {

    internal fun renderedTerrainY(px: Float, pz: Float): Float = WorldTextileCommon.terrainY(px, pz)

    /** Detailed 3D Wooden Jacquard Power Loom with warp beam, taut woven cloth band & overhead harness. */
    private fun WorldTextileCommon.TextileMeshBuilder.addPowerLoomW(
        wx: Float, wy: Float, wz: Float,
        clothR: Float, clothG: Float, clothB: Float
    ) {
        // Heavy dark-oak loom corner uprights & top cross-frame
        for (sx in floatArrayOf(-1.15f, 1.15f)) {
            for (sz in floatArrayOf(-0.78f, 0.78f)) {
                addBoxW(MatId.TIMBER_DARK, wx + sx, wy, wz + sz, 0.16f, 2.25f, 0.16f, 0.44f, 0.30f, 0.18f)
            }
            addBoxW(MatId.TIMBER_DARK, wx + sx, wy + 2.12f, wz, 0.16f, 0.16f, 1.72f, 0.44f, 0.30f, 0.18f)
            addBoxW(MatId.TIMBER_DARK, wx + sx, wy + 0.85f, wz, 0.14f, 0.14f, 1.68f, 0.48f, 0.34f, 0.21f)
        }
        // Overhead Jacquard harness beam & crossbars
        addBoxW(MatId.TIMBER_BARN, wx, wy + 2.22f, wz, 2.48f, 0.22f, 0.42f, 0.56f, 0.40f, 0.24f)
        addBoxW(MatId.ROOF_SLATE, wx, wy + 1.55f, wz, 2.25f, 0.10f, 0.12f, 0.36f, 0.38f, 0.42f)
        // Rear ivory warp roller & front woven colored silk cloth roller
        addHorizontalCylinderW(MatId.CANVAS_COLOR, wx, wy + 0.92f, wz - 0.65f, 0.22f, 2.10f, alongX = true, segs = 8, sr = 0.97f, sg = 0.95f, sb = 0.88f)
        addHorizontalCylinderW(MatId.CANVAS_COLOR, wx, wy + 0.92f, wz + 0.65f, 0.24f, 2.10f, alongX = true, segs = 8, sr = clothR, sg = clothG, sb = clothB)
        // Horizontal taut cloth sheet being woven across the loom bed
        addBoxW(MatId.CANVAS_COLOR, wx, wy + 0.96f, wz + 0.15f, 2.02f, 0.06f, 0.95f, clothR, clothG, clothB)
        addBoxW(MatId.CANVAS_COLOR, wx, wy + 0.98f, wz - 0.35f, 2.02f, 0.04f, 0.55f, 0.96f, 0.94f, 0.86f)
        // Overhead heddle threads connecting harness to cloth bed
        for (t in -3..3) {
            addBoxW(MatId.CANVAS_COLOR, wx + t * 0.28f, wy + 1.02f, wz, 0.03f, 1.18f, 0.03f, 0.94f, 0.90f, 0.80f)
        }
    }

    /** Tall timber cloth-drying frame draped with a long vivid hanging dyed silk curtain! */
    private fun WorldTextileCommon.TextileMeshBuilder.addHangingSilkRack(
        lcx: Float, lcz: Float, lenZ: Float,
        cr: Float, cg: Float, cb: Float
    ) {
        val y = groundY(lcx, lcz)
        val wx = ox + lcx; val wz = oz + lcz
        addShadowQuad(lcx, lcz, 1.05f, lenZ * 0.55f)
        val hz = lenZ * 0.48f
        addBoxW(MatId.TIMBER_DARK, wx, y - 0.08f, wz - hz, 0.18f, 3.15f, 0.18f, 0.46f, 0.32f, 0.20f)
        addBoxW(MatId.TIMBER_DARK, wx, y - 0.08f, wz + hz, 0.18f, 3.15f, 0.18f, 0.46f, 0.32f, 0.20f)
        // Foot braces
        addBoxW(MatId.TIMBER_DARK, wx, y - 0.04f, wz - hz, 1.05f, 0.14f, 0.18f, 0.44f, 0.30f, 0.19f)
        addBoxW(MatId.TIMBER_DARK, wx, y - 0.04f, wz + hz, 1.05f, 0.14f, 0.18f, 0.44f, 0.30f, 0.19f)
        // Top hanging pole
        addHorizontalCylinderW(MatId.TIMBER_BARN, wx, y + 3.04f, wz, 0.09f, lenZ + 0.35f, alongX = false, segs = 6, sr = 0.60f, sg = 0.44f, sb = 0.26f)
        // Draped silk cloth curtain folded over the top pole (2 slightly angled billowing halves!)
        val cLen = lenZ * 0.84f
        addBoxW(MatId.CANVAS_COLOR, wx - 0.11f, y + 0.72f, wz, 0.07f, 2.34f, cLen, cr, cg, cb)
        addBoxW(MatId.CANVAS_COLOR, wx + 0.11f, y + 0.82f, wz, 0.07f, 2.24f, cLen, cr * 0.92f, cg * 0.92f, cb * 0.92f)
        addHorizontalCylinderW(MatId.CANVAS_COLOR, wx, y + 3.05f, wz, 0.13f, cLen, alongX = false, segs = 6, sr = cr, sg = cg, sb = cb)
    }

    /** Stacked pyramid of colorful woven cloth bolts on a wooden pallet. */
    private fun WorldTextileCommon.TextileMeshBuilder.addClothBoltPallet(
        lcx: Float, lcz: Float, alongX: Boolean
    ) {
        val y = groundY(lcx, lcz)
        val wx = ox + lcx; val wz = oz + lcz
        addShadowQuad(lcx, lcz, 1.45f, 1.25f)
        addBoxW(MatId.TIMBER_BARN, wx, y, wz, 2.2f, 0.18f, 1.45f, 0.62f, 0.46f, 0.28f)
        val colors = arrayOf(
            floatArrayOf(0.84f, 0.20f, 0.24f),
            floatArrayOf(0.20f, 0.40f, 0.78f),
            floatArrayOf(0.92f, 0.72f, 0.20f),
            floatArrayOf(0.18f, 0.62f, 0.42f),
            floatArrayOf(0.56f, 0.26f, 0.62f)
        )
        // Bottom row of 3 rolls + top row of 2 rolls
        for (i in 0 until 3) {
            val c = colors[i]
            val off = (i - 1) * 0.44f
            if (alongX) addHorizontalCylinderW(MatId.CANVAS_COLOR, wx, y + 0.36f, wz + off, 0.19f, 1.85f, alongX = true, segs = 8, sr = c[0], sg = c[1], sb = c[2])
            else addHorizontalCylinderW(MatId.CANVAS_COLOR, wx + off, y + 0.36f, wz, 0.19f, 1.85f, alongX = false, segs = 8, sr = c[0], sg = c[1], sb = c[2])
        }
        for (i in 0 until 2) {
            val c = colors[3 + i]
            val off = (i - 0.5f) * 0.44f
            if (alongX) addHorizontalCylinderW(MatId.CANVAS_COLOR, wx, y + 0.68f, wz + off, 0.19f, 1.80f, alongX = true, segs = 8, sr = c[0], sg = c[1], sb = c[2])
            else addHorizontalCylinderW(MatId.CANVAS_COLOR, wx + off, y + 0.68f, wz, 0.19f, 1.80f, alongX = false, segs = 8, sr = c[0], sg = c[1], sb = c[2])
        }
    }

    fun buildWeavingMill(): WorldWeavingMillData {
        val ox = WorldGeography.WEAVING_MILL_X
        val oz = WorldGeography.WEAVING_MILL_Z
        val mb = WorldTextileCommon.TextileMeshBuilder(ox, oz)

        // 1. INDUSTRIAL COBBLESTONE FACTORY YARD & RED-BRICK PERIMETER WITH EAST, WEST & SOUTH GATES
        mb.addTerrainCourtyard(MatId.STONE_LIGHT, 20.5f, 16.5f, cols = 8, rows = 6, sr = 0.78f, sg = 0.77f, sb = 0.74f)
        mb.addCompoundPerimeter(
            wallMat = MatId.WALL_BRICK, postMat = MatId.STONE_LIGHT,
            halfW = 20.5f, halfD = 16.5f, wallH = 1.25f,
            gateNorth = false, gateSouth = true, gateEast = true, gateWest = true,
            wr = 0.78f, wg = 0.44f, wb = 0.34f, pr = 0.68f, pg = 0.66f, pb = 0.64f
        )
        mb.addGateArch(0f, 16.5f, alongX = true, MatId.WALL_BRICK, MatId.TIMBER_DARK, 0.24f, 0.46f, 0.80f)
        mb.addGateArch(20.5f, 0f, alongX = false, MatId.WALL_BRICK, MatId.TIMBER_DARK, 0.88f, 0.72f, 0.24f)
        mb.addGateArch(-20.5f, 0f, alongX = false, MatId.WALL_BRICK, MatId.TIMBER_DARK, 0.84f, 0.24f, 0.28f)

        // 2. NORTH-CENTER: GRAND 2-STORY RED-BRICK ANNO TEXTILE WEAVING MILL WITH 3-BAY SAWTOOTH ROOF
        val millCx = 1.4f; val millCz = -9.6f
        val millW = 18.4f; val millD = 8.6f
        val mWx = ox + millCx; val mWz = oz + millCz
        val millY = renderedTerrainY(mWx, mWz)
        mb.addShadowQuad(millCx, millCz, millW * 0.58f, millD * 0.66f)
        // Heavy ashlar granite factory plinth + 2-story warm red-brick mill hall
        mb.addBoxW(MatId.STONE_LIGHT, mWx, millY - 0.18f, mWz, millW + 0.55f, 0.88f, millD + 0.55f, 0.68f, 0.67f, 0.64f)
        mb.addBoxW(MatId.WALL_BRICK, mWx, millY + 0.68f, mWz, millW, 6.45f, millD, 0.82f, 0.44f, 0.34f)
        // Stone belt course & cornice trim
        mb.addBoxW(MatId.STONE_LIGHT, mWx, millY + 3.88f, mWz, millW + 0.36f, 0.26f, millD + 0.36f, 0.78f, 0.76f, 0.70f)
        mb.addBoxW(MatId.STONE_LIGHT, mWx, millY + 7.05f, mWz, millW + 0.50f, 0.32f, millD + 0.50f, 0.76f, 0.74f, 0.68f)
        // Rhythmic Brick Pilasters & 10 Tall Glowing Industrial Factory Windows (5 lower + 5 upper)
        for (i in 0..5) {
            val px = -millW * 0.48f + (i.toFloat() / 5f) * (millW * 0.96f)
            mb.addBoxW(MatId.CHIMNEY_BRICK, mWx + px, millY + 0.68f, mWz + millD * 0.5f + 0.10f, 0.46f, 6.42f, 0.22f, 0.72f, 0.38f, 0.29f)
            mb.addBoxW(MatId.CHIMNEY_BRICK, mWx + px, millY + 0.68f, mWz - millD * 0.5f - 0.10f, 0.46f, 6.42f, 0.22f, 0.72f, 0.38f, 0.29f)
        }
        for (i in 0 until 5) {
            val wxOff = -millW * 0.384f + (i.toFloat() / 4f) * (millW * 0.768f)
            // Upper sunlit factory skylight-style arched windows
            mb.addBoxW(MatId.CANVAS_COLOR, mWx + wxOff, millY + 4.45f, mWz + millD * 0.5f + 0.08f, 1.95f, 1.95f, 0.14f, 0.98f, 0.88f, 0.60f)
            mb.addBoxW(MatId.STONE_LIGHT, mWx + wxOff, millY + 4.35f, mWz + millD * 0.5f + 0.12f, 2.15f, 0.16f, 0.20f, 0.82f, 0.80f, 0.74f)
            if (i != 2) {
                mb.addBoxW(MatId.CANVAS_COLOR, mWx + wxOff, millY + 1.45f, mWz + millD * 0.5f + 0.08f, 1.95f, 1.85f, 0.14f, 0.96f, 0.84f, 0.54f)
            } else {
                // Center grand arched factory loading door with gilded silk-shuttle banner above!
                mb.addBoxW(MatId.TIMBER_DARK, mWx + wxOff, millY + 0.72f, mWz + millD * 0.5f + 0.09f, 2.55f, 2.85f, 0.18f, 0.40f, 0.28f, 0.18f)
                mb.addBoxW(MatId.CANVAS_COLOR, mWx + wxOff, millY + 3.55f, mWz + millD * 0.5f + 0.18f, 2.85f, 0.72f, 0.16f, 0.22f, 0.44f, 0.78f)
            }
        }

        // ICONIC 3-BAY INDUSTRIAL SAWTOOTH SKYLIGHT SLATE ROOF (Signature Textile Mill Silhouette!)
        val bayW = (millW + 0.6f) / 3f
        val roofY = millY + 7.34f
        val sawH = 2.65f
        for (b in 0 until 3) {
            val bx0 = mWx - (millW + 0.6f) * 0.5f + b * bayW
            val bx1 = bx0 + bayW
            val bxPeak = bx0 + bayW * 0.24f
            val z0 = mWz - millD * 0.52f
            val z1 = mWz + millD * 0.52f
            // Steep bright glass clerestory skylight face (facing West/Morning light)
            mb.addQuadW(
                MatId.CANVAS_COLOR,
                bx0, roofY, z1, bx0, roofY, z0, bxPeak, roofY + sawH, z0, bxPeak, roofY + sawH, z1,
                0f, 0f, 1f, 3f, 0.84f, 0.92f, 0.98f
            )
            // Long sloped dark-slate industrial roof back-slope
            mb.addQuadW(
                MatId.ROOF_SLATE,
                bxPeak, roofY + sawH, z1, bxPeak, roofY + sawH, z0, bx1, roofY, z0, bx1, roofY, z1,
                0f, 0f, 2.2f, 3.2f, 0.34f, 0.38f, 0.44f
            )
            // Brick sawtooth gable end triangles (+Z and -Z)
            mb.addTriW(MatId.WALL_BRICK, bx0, roofY, z1 - 0.12f, bx1, roofY, z1 - 0.12f, bxPeak, roofY + sawH, z1 - 0.12f, 0.80f, 0.42f, 0.32f)
            mb.addTriW(MatId.WALL_BRICK, bx1, roofY, z0 + 0.12f, bx0, roofY, z0 + 0.12f, bxPeak, roofY + sawH, z0 + 0.12f, 0.74f, 0.38f, 0.29f)
        }

        // Tall 14.5m Tapered Red-Brick Industrial Steam Smokestack & External Brass/Iron Steam Flywheel!
        val stackX = mWx + millW * 0.5f + 1.85f
        val stackZ = mWz - 1.6f
        mb.addShadowQuad(millCx + millW * 0.5f + 1.85f, millCz - 1.6f, 2.2f, 2.2f)
        mb.addBoxW(MatId.STONE_LIGHT, stackX, millY - 0.14f, stackZ, 2.65f, 2.85f, 2.65f, 0.68f, 0.66f, 0.62f)
        mb.addCylinderW(MatId.CHIMNEY_BRICK, stackX, millY + 2.68f, stackZ, 1.12f, 0.68f, 11.4f, 12, 0.78f, 0.40f, 0.30f)
        // Decorative stone crown ring & dark iron structural bands along the chimney
        for (hRing in floatArrayOf(5.8f, 9.2f, 12.2f)) {
            val rBand = 1.12f - (hRing - 2.68f) / 11.4f * 0.44f + 0.06f
            mb.addCylinderW(MatId.ROOF_SLATE, stackX, millY + hRing, stackZ, rBand, rBand, 0.22f, 12, 0.28f, 0.30f, 0.32f)
        }
        mb.addCylinderW(MatId.STONE_LIGHT, stackX, millY + 13.85f, stackZ, 0.86f, 0.88f, 0.42f, 12, 0.78f, 0.76f, 0.70f)
        // Boiler House Annex + Spoked Brass/Iron Steam Flywheel driving the power looms!
        mb.addBoxW(MatId.WALL_BRICK, mWx + millW * 0.5f + 1.85f, millY, mWz + 1.85f, 3.6f, 3.85f, 4.2f, 0.76f, 0.42f, 0.32f)
        mb.addGableRoofW(MatId.ROOF_SLATE, MatId.WALL_BRICK, mWx + millW * 0.5f + 1.85f, millY + 3.85f, mWz + 1.85f, 4.1f, 4.7f, 1.25f, ridgeAlongX = false, sr = 0.34f, sg = 0.38f, sb = 0.42f)
        val fwX = mWx + millW * 0.5f + 3.82f
        val fwY = millY + 2.15f
        val fwZ = mWz + 1.85f
        mb.addHorizontalCylinderW(MatId.ROOF_COPPER, fwX, fwY, fwZ, 1.42f, 0.24f, alongX = true, segs = 12, sr = 0.68f, sg = 0.52f, sb = 0.24f)
        mb.addHorizontalCylinderW(MatId.ROOF_SLATE, fwX + 0.04f, fwY, fwZ, 0.42f, 0.34f, alongX = true, segs = 8, sr = 0.28f, sg = 0.30f, sb = 0.34f)

        // 3. SOUTH-EAST WING: OPEN TIMBER & SLATE POWER-LOOM PAVILION (3 Detailed Jacquard Power Looms!)
        val loomCx = 10.6f; val loomCz = 4.6f
        val loomW = 13.4f; val loomD = 7.4f
        val lWx = ox + loomCx; val lWz = oz + loomCz
        val loomY = renderedTerrainY(lWx, lWz)
        mb.addShadowQuad(loomCx, loomCz, loomW * 0.56f, loomD * 0.58f)
        mb.addBoxW(MatId.STONE_LIGHT, lWx, loomY - 0.12f, lWz, loomW + 0.3f, 0.26f, loomD + 0.3f, 0.74f, 0.72f, 0.68f)
        for (px in floatArrayOf(-6.2f, -2.0f, 2.0f, 6.2f)) {
            for (pz in floatArrayOf(-3.3f, 3.3f)) {
                mb.addBoxW(MatId.TIMBER_DARK, lWx + px, loomY + 0.12f, lWz + pz, 0.26f, 3.45f, 0.26f, 0.44f, 0.30f, 0.18f)
            }
        }
        mb.addGableRoofW(
            MatId.ROOF_SLATE, MatId.TIMBER_BARN,
            lWx, loomY + 3.55f, lWz,
            loomW + 1.25f, loomD + 1.25f, 2.05f, ridgeAlongX = true,
            sr = 0.36f, sg = 0.40f, sb = 0.46f
        )
        // 3 Working Jacquard Power Looms weaving Royal Crimson, Deep Indigo & Imperial Gold silk!
        mb.addPowerLoomW(lWx - 4.0f, loomY + 0.14f, lWz, 0.84f, 0.20f, 0.24f)
        mb.addPowerLoomW(lWx + 0.0f, loomY + 0.14f, lWz, 0.20f, 0.40f, 0.78f)
        mb.addPowerLoomW(lWx + 4.0f, loomY + 0.14f, lWz, 0.92f, 0.72f, 0.20f)

        // Towering Raw-Silk Yarn Spool Stacks right beside the East Receiving Gate!
        for (si in 0 until 4) {
            val sx = ox + 15.2f + (si % 2) * 1.15f
            val sz = oz - 2.4f + (si / 2) * 1.15f
            val sy = renderedTerrainY(sx, sz)
            mb.addCylinderW(MatId.TIMBER_BARN, sx, sy, sz, 0.44f, 0.44f, 0.10f, 8, 0.56f, 0.40f, 0.24f)
            mb.addCylinderW(MatId.CANVAS_COLOR, sx, sy + 0.10f, sz, 0.34f, 0.34f, 0.92f, 8, 0.98f, 0.96f, 0.88f)
            mb.addCylinderW(MatId.TIMBER_BARN, sx, sy + 1.02f, sz, 0.44f, 0.44f, 0.10f, 8, 0.56f, 0.40f, 0.24f)
        }

        // 4. WEST WING: 4-COLOR ROYAL SILK DYE VATS (Live Water!) + 6 BILLOWING DYED-SILK DRYING FRAMES
        val dyeSpecs = arrayOf(
            floatArrayOf(-15.6f, -11.2f, 0.82f, 0.18f, 0.22f), // Royal Crimson
            floatArrayOf(-11.4f, -11.2f, 0.18f, 0.34f, 0.76f), // Deep Indigo
            floatArrayOf(-15.6f, -6.6f,  0.92f, 0.70f, 0.18f), // Imperial Saffron Gold
            floatArrayOf(-11.4f, -6.6f,  0.16f, 0.62f, 0.42f)  // Viridian Emerald
        )
        for (d in dyeSpecs) {
            val vx = ox + d[0]; val vz = oz + d[1]
            val vy = renderedTerrainY(vx, vz)
            mb.addShadowQuad(d[0], d[1], 1.75f, 1.75f)
            // Thick circular stone-and-timber dye vat rim
            mb.addCylinderW(MatId.STONE_LIGHT, vx, vy - 0.08f, vz, 1.48f, 1.54f, 0.96f, 12, 0.64f, 0.63f, 0.60f, capTop = false)
            // Colored dye bath base + shimmering live animated water disk right on top!
            mb.addCylinderW(MatId.CANVAS_COLOR, vx, vy + 0.08f, vz, 1.24f, 1.24f, 0.66f, 12, d[2], d[3], d[4], capTop = true)
            mb.addWaterDisk(d[0], d[1], 1.20f, yOff = 0.78f, depth = 0.38f, segs = 12)
            // Leaning wooden dye stirring paddle resting across the vat rim
            mb.addRotBoxW(MatId.TIMBER_BARN, vx + 0.55f, vy + 0.65f, vz, 0.12f, 1.65f, 0.12f, 0.45f, 0.58f, 0.42f, 0.26f)
        }

        // 6 Vibrant Tall Timber Cloth-Drying Frames hanging long dyed silk curtains in the SW Yard!
        val silkColors = arrayOf(
            floatArrayOf(0.86f, 0.20f, 0.24f), // Royal Crimson
            floatArrayOf(0.20f, 0.42f, 0.82f), // Sapphire Indigo
            floatArrayOf(0.94f, 0.74f, 0.20f), // Imperial Saffron Gold
            floatArrayOf(0.18f, 0.66f, 0.44f), // Emerald Green
            floatArrayOf(0.58f, 0.26f, 0.66f), // Tyrian Plum Violet
            floatArrayOf(0.98f, 0.95f, 0.86f)  // Pearl Ivory Silk
        )
        for (i in 0 until 6) {
            val rx = -17.2f + i * 2.15f
            val c = silkColors[i]
            mb.addHangingSilkRack(rx, lcz = 7.4f, lenZ = 5.4f, cr = c[0], cg = c[1], cb = c[2])
        }

        // 5. SOUTH-CENTER DISPATCH YARD: STACKED FABRIC-BOLT PALLETS & 4-WHEELED CLOTH FREIGHT WAGON
        mb.addClothBoltPallet(lcx = 6.2f, lcz = 12.2f, alongX = true)
        mb.addClothBoltPallet(lcx = 11.4f, lcz = 12.2f, alongX = true)
        // Heavy 4-Wheeled Cloth Freight Wagon loaded with vibrant dyed fabric rolls heading West!
        val wCx = -2.2f; val wCz = 12.4f
        val wWx = ox + wCx; val wWz = oz + wCz
        val wY = renderedTerrainY(wWx, wWz)
        mb.addShadowQuad(wCx, wCz, 2.35f, 1.55f)
        mb.addBoxW(MatId.TIMBER_DARK, wWx, wY + 0.70f, wWz, 3.65f, 0.72f, 1.68f, 0.52f, 0.36f, 0.22f)
        for (wxOff in floatArrayOf(-1.15f, 1.15f)) {
            for (wzOff in floatArrayOf(-0.92f, 0.92f)) {
                mb.addCylinderW(MatId.TIMBER_DARK, wWx + wxOff, wY + 0.56f, wWz + wzOff, 0.56f, 0.56f, 0.14f, 10, 0.36f, 0.26f, 0.17f)
            }
        }
        // 4 Rolled Dyed Silk Bolts piled inside the freight wagon
        for (bi in 0 until 4) {
            val c = silkColors[bi]
            mb.addHorizontalCylinderW(MatId.CANVAS_COLOR, wWx - 1.05f + bi * 0.70f, wY + 1.54f, wWz, 0.28f, 1.48f, alongX = false, segs = 8, sr = c[0], sg = c[1], sb = c[2])
        }

        val (chunks, shadows, water) = mb.build()
        return WorldWeavingMillData(chunks, shadows, water)
    }

    fun buildWeavingWorkerUnitMesh(): WeavingWorkerUnitMesh {
        val body = WorldTextileCommon.WorkerVertBuf()
        val coat = WorldTextileCommon.WorkerVertBuf()
        val prop = WorldTextileCommon.WorkerVertBuf(defaultBone = 4)

        // Industrial work boots, dark trousers & rolled-sleeve forearms
        body.addBox(-0.11f, 0.00f, 0.0f, 0.13f, 0.22f, 0.21f, 0.26f, 0.20f, 0.15f)
        body.addBox(0.11f, 0.00f, 0.0f, 0.13f, 0.22f, 0.21f, 0.26f, 0.20f, 0.15f)
        body.addBox(-0.11f, 0.22f, 0.0f, 0.14f, 0.56f, 0.16f, 0.30f, 0.32f, 0.38f)
        body.addBox(0.11f, 0.22f, 0.0f, 0.14f, 0.56f, 0.16f, 0.30f, 0.32f, 0.38f)
        body.addBox(0.0f, 1.36f, 0.0f, 0.11f, 0.09f, 0.11f, 0.92f, 0.74f, 0.60f)
        body.addBox(0.0f, 1.44f, 0.0f, 0.23f, 0.25f, 0.23f, 0.94f, 0.76f, 0.62f)
        // Flat Victorian textile-worker cloth cap
        body.addBox(0.0f, 1.66f, 0.03f, 0.27f, 0.09f, 0.32f, 0.28f, 0.32f, 0.42f)
        body.addBox(-0.22f, 0.88f, 0.14f, 0.10f, 0.10f, 0.26f, 0.92f, 0.74f, 0.60f)
        body.addBox(0.22f, 0.88f, 0.14f, 0.10f, 0.10f, 0.26f, 0.92f, 0.74f, 0.60f)

        // Work smock & protective canvas apron
        coat.addBox(0.0f, 0.76f, 0.0f, 0.40f, 0.60f, 0.26f, 1.0f, 1.0f, 1.0f)
        coat.addBox(-0.25f, 0.94f, 0.02f, 0.12f, 0.38f, 0.14f, 0.94f, 0.94f, 0.94f)
        coat.addBox(0.25f, 0.94f, 0.02f, 0.12f, 0.38f, 0.14f, 0.94f, 0.94f, 0.94f)

        // Rolled bolt of brightly dyed silk fabric carried horizontally in front!
        prop.addBox(0.0f, 0.88f, 0.34f, 0.56f, 0.20f, 0.20f, 0.86f, 0.24f, 0.28f)
        prop.addBox(-0.28f, 0.91f, 0.34f, 0.04f, 0.14f, 0.14f, 0.96f, 0.84f, 0.42f)
        prop.addBox(0.28f, 0.91f, 0.34f, 0.04f, 0.14f, 0.14f, 0.96f, 0.84f, 0.42f)

        return WeavingWorkerUnitMesh(body.toArray(), coat.toArray(), prop.toArray())
    }

    fun buildWeavingWorkerActors(): List<WeavingWorkerActor> = listOf(
        // 3 Power-Loom Weavers operating the 3 Jacquard Looms in the SE Shed
        WeavingWorkerActor(WeavingWorkerRole.LOOM_WEAVER, 6.6f, 6.4f, PI.toFloat(), 0.28f, 0.46f, 0.72f, 0.3f, 0),
        WeavingWorkerActor(WeavingWorkerRole.LOOM_WEAVER, 10.6f, 6.4f, PI.toFloat(), 0.76f, 0.68f, 0.56f, 1.7f, 0),
        WeavingWorkerActor(WeavingWorkerRole.LOOM_WEAVER, 14.6f, 6.4f, PI.toFloat(), 0.38f, 0.54f, 0.44f, 3.0f, 0),
        // 3 Royal Silk Dye Masters stirring the colorful dye vats & inspecting hanging silk curtains
        WeavingWorkerActor(WeavingWorkerRole.DYE_MASTER, -13.5f, -9.0f, 0.0f, 0.78f, 0.28f, 0.30f, 0.8f, 0),
        WeavingWorkerActor(WeavingWorkerRole.DYE_MASTER, -13.5f, -4.6f, PI.toFloat(), 0.22f, 0.38f, 0.72f, 2.2f, 0),
        WeavingWorkerActor(WeavingWorkerRole.DYE_MASTER, -10.8f, 11.4f, PI.toFloat(), 0.84f, 0.64f, 0.24f, 3.6f, 0),
        // 2 Cloth Bolt Porters carrying silk bolts between Mill, Loom Shed, Dye Yard & Freight Wagon
        WeavingWorkerActor(WeavingWorkerRole.CLOTH_PORTER, 0f, 0f, 0f, 0.52f, 0.44f, 0.38f, 0.0f, 0),
        WeavingWorkerActor(WeavingWorkerRole.CLOTH_PORTER, 0f, 0f, 0f, 0.32f, 0.52f, 0.62f, 2.5f, 1)
    )
}
