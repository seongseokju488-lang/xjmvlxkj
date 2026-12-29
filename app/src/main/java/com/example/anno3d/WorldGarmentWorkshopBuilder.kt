package com.example.anno3d

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class WorldGarmentWorkshopData(
    val matChunks: List<WorldMatChunk>,
    val shadowVerts: FloatArray,
    val waterVerts: FloatArray
)

data class GarmentWorkerUnitMesh(
    val bodyVerts: FloatArray,
    val coatVerts: FloatArray,
    val propVerts: FloatArray
)

enum class GarmentWorkerRole {
    PATTERN_CUTTER,
    DRESSMAKER,
    BOUTIQUE_COURIER
}

data class GarmentWorkerActor(
    val role: GarmentWorkerRole,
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
 * Ultra-Detailed Anno 1800 Grand Fashion Atelier & Royal Tailoring House ("아노 의류 제작소")
 * Sited on the NE Artisan Boulevard at (GARMENT_WORKSHOP_X = 98, GARMENT_WORKSHOP_Z = -148),
 * receiving dyed silk bolts from the Weaving Mill (East) and sending finished garments West to the
 * North Suburb & Central Village.
 *
 * Features:
 * - 40m x 32m warm limestone & cobblestone fashion courtyard with cream-stone balustrade walls,
 *   manicured boxwood hedges, brass lanterns & East, West & South ornamental boutique gates
 * - North-Center: 2.5-Story Parisian/Anno Royal Tailoring Atelier with warm cream stucco, stone
 *   quoins, curved showroom bay windows displaying gowns, burgundy-and-cream striped canvas awnings,
 *   gilded golden-scissors crest, French Mansard Slate Roof with 3 copper dormers & central cupola
 * - East Wing: Sunlit Pattern-Cutting & Tailoring Veranda with master cutting tables spread with
 *   unrolled crimson & sapphire silk, fabric bolt shelves & sewing benches
 * - West Wing: Striped-Awning Boutique Showcase Pavilion featuring 6 sculpted dressed Tailor
 *   Mannequins (ballgowns, royal coats, velvet doublets) + 2 wooden hanging garment racks
 * - South Courtyard: Central Carved Stone Fountain (live animated 5-float water!) ringed with
 *   flowerbeds, ribbon & hatbox display stand, wardrobe trunks & Navy-and-Gold Boutique Delivery Cart
 * - 8 Articulated 60fps Master Tailors, Dressmakers & Boutique Couriers
 */
object WorldGarmentWorkshopBuilder {

    internal fun renderedTerrainY(px: Float, pz: Float): Float = WorldTextileCommon.terrainY(px, pz)

    /** Sculpted dressed tailor mannequin on a turned oak pedestal wearing a colorful tailored gown/coat! */
    private fun WorldTextileCommon.TextileMeshBuilder.addDressedMannequinW(
        wx: Float, wy: Float, wz: Float,
        garmentR: Float, garmentG: Float, garmentB: Float,
        isBallgown: Boolean
    ) {
        // Turned oak base & vertical stand post
        addCylinderW(MatId.TIMBER_DARK, wx, wy, wz, 0.28f, 0.14f, 0.10f, 8, 0.44f, 0.30f, 0.18f)
        addCylinderW(MatId.TIMBER_DARK, wx, wy + 0.08f, wz, 0.045f, 0.045f, 0.92f, 6, 0.44f, 0.30f, 0.18f)
        // Lower skirt or tailored coat tails
        if (isBallgown) {
            addCylinderW(MatId.CANVAS_COLOR, wx, wy + 0.24f, wz, 0.46f, 0.16f, 0.88f, 10, garmentR, garmentG, garmentB)
            // Golden sash waist ribbon
            addCylinderW(MatId.CANVAS_COLOR, wx, wy + 1.08f, wz, 0.18f, 0.18f, 0.09f, 10, 0.96f, 0.80f, 0.32f)
        } else {
            addCylinderW(MatId.CANVAS_COLOR, wx, wy + 0.46f, wz, 0.28f, 0.19f, 0.64f, 10, garmentR, garmentG, garmentB)
            // Gold-buttoned waistcoat front lapel
            addBoxW(MatId.CANVAS_COLOR, wx, wy + 0.96f, wz + 0.16f, 0.14f, 0.46f, 0.06f, 0.96f, 0.84f, 0.42f)
        }
        // Sculpted tailored bodice/jacket shoulders + cream linen mannequin neck finial
        addCylinderW(MatId.CANVAS_COLOR, wx, wy + 1.12f, wz, 0.17f, 0.25f, 0.42f, 10, garmentR * 0.96f, garmentG * 0.96f, garmentB * 0.96f)
        addCylinderW(MatId.WALL_CREAM, wx, wy + 1.54f, wz, 0.08f, 0.07f, 0.16f, 8, 0.94f, 0.88f, 0.78f)
        addEllipsoidW(MatId.TIMBER_BARN, wx, wy + 1.72f, wz, 0.09f, 0.09f, 0.09f, 3, 6, 0.66f, 0.48f, 0.26f)
    }

    /** Wooden boutique garment hanger rack displaying 4 colorful tailored cloaks & jackets side-by-side. */
    private fun WorldTextileCommon.TextileMeshBuilder.addGarmentCoatRack(
        lcx: Float, lcz: Float, lenX: Float
    ) {
        val y = groundY(lcx, lcz)
        val wx = ox + lcx; val wz = oz + lcz
        addShadowQuad(lcx, lcz, lenX * 0.56f, 0.85f)
        val hx = lenX * 0.48f
        addBoxW(MatId.TIMBER_DARK, wx - hx, y, wz, 0.14f, 2.05f, 0.14f, 0.46f, 0.32f, 0.20f)
        addBoxW(MatId.TIMBER_DARK, wx + hx, y, wz, 0.14f, 2.05f, 0.14f, 0.46f, 0.32f, 0.20f)
        addBoxW(MatId.TIMBER_DARK, wx - hx, y, wz, 0.16f, 0.12f, 0.88f, 0.44f, 0.30f, 0.18f)
        addBoxW(MatId.TIMBER_DARK, wx + hx, y, wz, 0.16f, 0.12f, 0.88f, 0.44f, 0.30f, 0.18f)
        addHorizontalCylinderW(MatId.ROOF_COPPER, wx, y + 1.96f, wz, 0.05f, lenX, alongX = true, segs = 6, sr = 0.82f, sg = 0.66f, sb = 0.28f)
        val coatColors = arrayOf(
            floatArrayOf(0.80f, 0.18f, 0.28f), // Burgundy velvet
            floatArrayOf(0.18f, 0.36f, 0.72f), // Royal Navy
            floatArrayOf(0.18f, 0.58f, 0.42f), // Emerald silk
            floatArrayOf(0.88f, 0.68f, 0.24f), // Brocade gold
            floatArrayOf(0.54f, 0.24f, 0.60f)  // Imperial violet
        )
        val count = 5
        for (i in 0 until count) {
            val gx = wx - lenX * 0.38f + (i.toFloat() / (count - 1)) * (lenX * 0.76f)
            val c = coatColors[i]
            addBoxW(MatId.CANVAS_COLOR, gx, y + 0.68f, wz, 0.52f, 1.18f, 0.26f, c[0], c[1], c[2])
            addBoxW(MatId.CANVAS_COLOR, gx, y + 1.80f, wz, 0.24f, 0.12f, 0.22f, 0.98f, 0.94f, 0.84f)
        }
    }

    /** Striped burgundy-and-cream boutique canopy awning along X. */
    private fun WorldTextileCommon.TextileMeshBuilder.addStripedAwningW(
        cx: Float, yBack: Float, yFront: Float, zBack: Float, zFront: Float,
        totalW: Float, stripes: Int = 8,
        c1r: Float = 0.76f, c1g: Float = 0.18f, c1b: Float = 0.26f,
        c2r: Float = 0.98f, c2g: Float = 0.94f, c2b: Float = 0.84f
    ) {
        val sw = totalW / stripes
        val xStart = cx - totalW * 0.5f
        for (i in 0 until stripes) {
            val x0 = xStart + i * sw
            val x1 = x0 + sw
            val r = if (i % 2 == 0) c1r else c2r
            val g = if (i % 2 == 0) c1g else c2g
            val b = if (i % 2 == 0) c1b else c2b
            addQuadW(
                MatId.CANVAS_COLOR,
                x0, yBack, zBack, x0, yFront, zFront, x1, yFront, zFront, x1, yBack, zBack,
                0f, 0f, 1f, 1f, r, g, b, doubleSided = true
            )
            // Scalloped front valance drop
            addQuadW(
                MatId.CANVAS_COLOR,
                x0, yFront, zFront, x0, yFront - 0.34f, zFront, x1, yFront - 0.34f, zFront, x1, yFront, zFront,
                0f, 0f, 1f, 0.4f, r * 0.94f, g * 0.94f, b * 0.94f, doubleSided = true
            )
        }
    }

    fun buildGarmentWorkshop(): WorldGarmentWorkshopData {
        val ox = WorldGeography.GARMENT_WORKSHOP_X
        val oz = WorldGeography.GARMENT_WORKSHOP_Z
        val mb = WorldTextileCommon.TextileMeshBuilder(ox, oz)

        // 1. REFINED LIMESTONE COUTURE COURTYARD & BALUSTRADE PERIMETER WITH EAST, WEST & SOUTH GATES
        mb.addTerrainCourtyard(MatId.STONE_LIGHT, 20.0f, 16.0f, cols = 8, rows = 6, sr = 0.90f, sg = 0.87f, sb = 0.80f)
        mb.addCompoundPerimeter(
            wallMat = MatId.WALL_CREAM, postMat = MatId.STONE_LIGHT,
            halfW = 20.0f, halfD = 16.0f, wallH = 1.08f,
            gateNorth = false, gateSouth = true, gateEast = true, gateWest = true,
            wr = 0.94f, wg = 0.91f, wb = 0.84f, pr = 0.82f, pg = 0.80f, pb = 0.74f
        )
        mb.addGateArch(0f, 16.0f, alongX = true, MatId.STONE_LIGHT, MatId.TIMBER_DARK, 0.78f, 0.22f, 0.34f)
        mb.addGateArch(20.0f, 0f, alongX = false, MatId.STONE_LIGHT, MatId.TIMBER_DARK, 0.24f, 0.46f, 0.78f)
        mb.addGateArch(-20.0f, 0f, alongX = false, MatId.STONE_LIGHT, MatId.TIMBER_DARK, 0.92f, 0.74f, 0.26f)

        // Manicured ornamental boxwood hedges & slender cypress trees framing the 4 courtyard corners
        for (hx in floatArrayOf(-18.2f, 18.2f)) {
            for (hz in floatArrayOf(-14.2f, 14.2f)) {
                val hy = renderedTerrainY(ox + hx, oz + hz)
                mb.addShadowQuad(hx, hz, 1.35f, 1.35f)
                mb.addCylinderW(MatId.TREE_BARK, ox + hx, hy - 0.1f, oz + hz, 0.18f, 0.12f, 1.2f, 6, 0.48f, 0.34f, 0.22f)
                mb.addCylinderW(MatId.TREE_LEAVES, ox + hx, hy + 0.85f, oz + hz, 0.95f, 0.18f, 4.45f, 8, 0.24f, 0.56f, 0.30f)
            }
        }

        // 2. NORTH-CENTER: 2.5-STORY PARISIAN / ANNO ROYAL TAILORING HOUSE WITH FRENCH MANSARD ROOF
        val hallCx = 0.0f; val hallCz = -9.6f
        val hallW = 16.8f; val hallD = 8.0f
        val hWx = ox + hallCx; val hWz = oz + hallCz
        val hallY = renderedTerrainY(hWx, hWz)
        mb.addShadowQuad(hallCx, hallCz, hallW * 0.58f, hallD * 0.66f)
        // Carved limestone terrace plinth + 2-story warm cream stucco facade + corner stone quoins
        mb.addBoxW(MatId.STONE_LIGHT, hWx, hallY - 0.18f, hWz, hallW + 0.55f, 0.82f, hallD + 0.55f, 0.84f, 0.82f, 0.76f)
        mb.addBoxW(MatId.WALL_CREAM, hWx, hallY + 0.62f, hWz, hallW, 6.25f, hallD, 0.97f, 0.94f, 0.86f)
        for (qx in floatArrayOf(-hallW * 0.5f, hallW * 0.5f)) {
            for (qz in floatArrayOf(-hallD * 0.5f, hallD * 0.5f)) {
                mb.addBoxW(MatId.STONE_LIGHT, hWx + qx, hallY + 0.62f, hWz + qz, 0.65f, 6.25f, 0.65f, 0.86f, 0.84f, 0.78f)
            }
        }
        mb.addBoxW(MatId.STONE_LIGHT, hWx, hallY + 3.72f, hWz, hallW + 0.38f, 0.26f, hallD + 0.38f, 0.86f, 0.84f, 0.76f)
        mb.addBoxW(MatId.STONE_LIGHT, hWx, hallY + 6.78f, hWz, hallW + 0.62f, 0.34f, hallD + 0.62f, 0.86f, 0.84f, 0.76f)

        // Grand Boutique Storefront Display Bay Windows (showing glowing gold-lit couture showroom!) + Striped Awnings!
        for (side in floatArrayOf(-4.8f, 4.8f)) {
            val bx = hWx + side
            val bz = hWz + hallD * 0.5f + 0.14f
            mb.addBoxW(MatId.TIMBER_DARK, bx, hallY + 0.64f, bz, 4.4f, 2.85f, 0.32f, 0.32f, 0.24f, 0.20f)
            mb.addBoxW(MatId.CANVAS_COLOR, bx, hallY + 1.10f, bz + 0.10f, 3.85f, 2.10f, 0.18f, 0.98f, 0.90f, 0.66f)
            // Colorful mini silk gowns showcased inside the bright display window!
            mb.addCylinderW(MatId.CANVAS_COLOR, bx - 0.95f, hallY + 1.15f, bz + 0.22f, 0.32f, 0.14f, 1.35f, 8, 0.82f, 0.18f, 0.30f)
            mb.addCylinderW(MatId.CANVAS_COLOR, bx + 0.95f, hallY + 1.15f, bz + 0.22f, 0.32f, 0.14f, 1.35f, 8, 0.18f, 0.42f, 0.78f)
            // Burgundy-and-cream striped boutique awning overhanging each showroom window!
            mb.addStripedAwningW(bx, hallY + 3.65f, hallY + 2.95f, hWz + hallD * 0.5f + 0.15f, hWz + hallD * 0.5f + 1.85f, 4.65f, stripes = 7)
        }
        // Central Royal Boutique Double Doors + Gilded Tailor Emblem Signboard
        mb.addBoxW(MatId.TIMBER_DARK, hWx, hallY + 0.62f, hWz + hallD * 0.5f + 0.10f, 2.65f, 2.95f, 0.24f, 0.42f, 0.28f, 0.18f)
        mb.addBoxW(MatId.CANVAS_COLOR, hWx, hallY + 3.92f, hWz + hallD * 0.5f + 0.24f, 3.45f, 0.88f, 0.18f, 0.72f, 0.16f, 0.26f)
        // Golden crossed tailor scissors emblem on the signboard
        mb.addRotBoxW(MatId.CANVAS_COLOR, hWx, hallY + 4.18f, hWz + hallD * 0.5f + 0.36f, 0.85f, 0.12f, 0.08f, 0.48f, 0.98f, 0.82f, 0.30f)
        mb.addRotBoxW(MatId.CANVAS_COLOR, hWx, hallY + 4.18f, hWz + hallD * 0.5f + 0.36f, 0.85f, 0.12f, 0.08f, -0.48f, 0.98f, 0.82f, 0.30f)

        // 2nd-Story Tall French Windows with Floral Window Boxes
        for (wxOff in floatArrayOf(-5.6f, -2.8f, 0f, 2.8f, 5.6f)) {
            mb.addBoxW(MatId.CANVAS_COLOR, hWx + wxOff, hallY + 4.42f, hWz + hallD * 0.5f + 0.08f, 1.55f, 1.85f, 0.14f, 0.96f, 0.88f, 0.64f)
            mb.addBoxW(MatId.TIMBER_DARK, hWx + wxOff, hallY + 4.24f, hWz + hallD * 0.5f + 0.24f, 1.75f, 0.26f, 0.32f, 0.44f, 0.30f, 0.18f)
            mb.addBoxW(MatId.TREE_LEAVES, hWx + wxOff, hallY + 4.48f, hWz + hallD * 0.5f + 0.24f, 1.62f, 0.18f, 0.24f, 0.32f, 0.66f, 0.28f)
            mb.addEllipsoidW(MatId.CANVAS_COLOR, hWx + wxOff - 0.35f, hallY + 4.66f, hWz + hallD * 0.5f + 0.24f, 0.16f, 0.12f, 0.14f, 3, 5, 0.92f, 0.28f, 0.42f)
            mb.addEllipsoidW(MatId.CANVAS_COLOR, hWx + wxOff + 0.35f, hallY + 4.66f, hWz + hallD * 0.5f + 0.24f, 0.16f, 0.12f, 0.14f, 3, 5, 0.96f, 0.80f, 0.28f)
        }

        // ICONIC FRENCH MANSARD SLATE ROOF + 3 COPPER DORMERS + VERDIGRIS-COPPER CENTRAL BELVEDERE
        val mBaseY = hallY + 7.10f
        val mTopY = mBaseY + 2.85f
        val bw = hallW * 0.52f; val bd = hallD * 0.52f
        val tw = hallW * 0.38f; val td = hallD * 0.34f
        // 4 Steep Mansard Slate Slopes
        mb.addQuadW(MatId.ROOF_SLATE, hWx - tw, mTopY, hWz + td, hWx - bw, mBaseY, hWz + bd, hWx + bw, mBaseY, hWz + bd, hWx + tw, mTopY, hWz + td, 0f, 0f, 4.5f, 1.8f, 0.26f, 0.32f, 0.42f)
        mb.addQuadW(MatId.ROOF_SLATE, hWx + tw, mTopY, hWz - td, hWx + bw, mBaseY, hWz - bd, hWx - bw, mBaseY, hWz - bd, hWx - tw, mTopY, hWz - td, 0f, 0f, 4.5f, 1.8f, 0.22f, 0.28f, 0.38f)
        mb.addQuadW(MatId.ROOF_SLATE, hWx + tw, mTopY, hWz + td, hWx + bw, mBaseY, hWz + bd, hWx + bw, mBaseY, hWz - bd, hWx + tw, mTopY, hWz - td, 0f, 0f, 2.4f, 1.8f, 0.24f, 0.30f, 0.40f)
        mb.addQuadW(MatId.ROOF_SLATE, hWx - tw, mTopY, hWz - td, hWx - bw, mBaseY, hWz - bd, hWx - bw, mBaseY, hWz + bd, hWx - tw, mTopY, hWz + td, 0f, 0f, 2.4f, 1.8f, 0.24f, 0.30f, 0.40f)
        // Upper Mansard Flat Crown Deck + Ornate Verdigris Copper Crest & Central Cupola
        mb.addBoxW(MatId.ROOF_COPPER, hWx, mTopY - 0.06f, hWz, tw * 2f + 0.35f, 0.26f, td * 2f + 0.35f, 0.28f, 0.58f, 0.50f)
        mb.addBoxW(MatId.WALL_CREAM, hWx, mTopY + 0.16f, hWz, 2.65f, 1.45f, 2.45f, 0.96f, 0.92f, 0.84f)
        mb.addCylinderW(MatId.ROOF_COPPER, hWx, mTopY + 1.58f, hWz, 1.75f, 0.10f, 1.85f, 8, 0.26f, 0.60f, 0.52f, capTop = false)
        mb.addEllipsoidW(MatId.CANVAS_COLOR, hWx, mTopY + 3.52f, hWz, 0.24f, 0.32f, 0.24f, 4, 7, 0.98f, 0.84f, 0.34f)
        // 3 Dormer Windows along the Front Mansard Slope
        for (dx in floatArrayOf(-4.4f, 0f, 4.4f)) {
            mb.addBoxW(MatId.WALL_CREAM, hWx + dx, mBaseY + 0.45f, hWz + td + 0.95f, 1.55f, 1.55f, 1.25f, 0.96f, 0.92f, 0.84f)
            mb.addBoxW(MatId.CANVAS_COLOR, hWx + dx, mBaseY + 0.65f, hWz + td + 1.58f, 1.05f, 1.12f, 0.10f, 0.98f, 0.90f, 0.66f)
            mb.addGableRoofW(MatId.ROOF_COPPER, MatId.WALL_CREAM, hWx + dx, mBaseY + 1.98f, hWz + td + 0.95f, 1.85f, 1.55f, 0.65f, ridgeAlongX = false, sr = 0.28f, sg = 0.60f, sb = 0.52f)
        }

        // 3. WEST WING: BOUTIQUE GARMENT SHOWCASE & MANNEQUIN PAVILION (6 Sculpted Dressed Mannequins + 2 Coat Racks!)
        val showCx = -11.6f; val showCz = 4.2f
        val showW = 11.4f; val showD = 8.4f
        val sWx = ox + showCx; val sWz = oz + showCz
        val showY = renderedTerrainY(sWx, sWz)
        mb.addShadowQuad(showCx, showCz, showW * 0.56f, showD * 0.58f)
        // Raised cream marble boutique runway platform
        mb.addBoxW(MatId.STONE_LIGHT, sWx, showY - 0.10f, sWz, showW, 0.34f, showD, 0.92f, 0.89f, 0.82f)
        // Graceful white-painted timber pavilion pillars
        for (px in floatArrayOf(-5.2f, 0f, 5.2f)) {
            for (pz in floatArrayOf(-3.7f, 3.7f)) {
                mb.addBoxW(MatId.WALL_CREAM, sWx + px, showY + 0.22f, sWz + pz, 0.26f, 3.25f, 0.26f, 0.96f, 0.94f, 0.88f)
            }
        }
        // Royal Navy & Cream Striped Boutique Pavilion Awning Roof
        mb.addStripedAwningW(sWx, showY + 4.35f, showY + 3.45f, sWz, sWz + 4.2f, showW + 0.8f, stripes = 10, c1r = 0.20f, c1g = 0.38f, c1b = 0.72f)
        mb.addStripedAwningW(sWx, showY + 4.35f, showY + 3.45f, sWz, sWz - 4.2f, showW + 0.8f, stripes = 10, c1r = 0.20f, c1g = 0.38f, c1b = 0.72f)
        // 6 Sculpted Dressed Tailor Mannequins wearing vibrant royal gowns & coats!
        val manSpecs = arrayOf(
            floatArrayOf(-3.8f, -1.6f, 0.84f, 0.18f, 0.28f, 1f), // Crimson velvet ballgown
            floatArrayOf(0.0f,  -1.6f, 0.18f, 0.42f, 0.80f, 0f), // Royal sapphire coat
            floatArrayOf(3.8f,  -1.6f, 0.18f, 0.62f, 0.42f, 1f), // Emerald silk evening gown
            floatArrayOf(-3.8f,  1.8f, 0.92f, 0.72f, 0.22f, 0f), // Gold-brocade waistcoat & coat
            floatArrayOf(0.0f,   1.8f, 0.58f, 0.24f, 0.64f, 1f), // Imperial plum satin ballgown
            floatArrayOf(3.8f,   1.8f, 0.96f, 0.92f, 0.82f, 1f)  // Ivory bridal silk gown
        )
        for (m in manSpecs) {
            mb.addDressedMannequinW(sWx + m[0], showY + 0.24f, sWz + m[1], m[2], m[3], m[4], isBallgown = m[5] > 0.5f)
        }
        // 2 Outdoor Boutique Hanging Coat Racks south of the Mannequin Pavilion
        mb.addGarmentCoatRack(lcx = -13.6f, lcz = 11.4f, lenX = 4.4f)
        mb.addGarmentCoatRack(lcx = -8.2f, lcz = 11.4f, lenX = 4.4f)

        // 4. EAST WING: SUNLIT PATTERN-CUTTING & TAILORING VERANDA (Receiving Cloth from Weaving Mill!)
        val cutCx = 11.8f; val cutCz = 3.8f
        val cutW = 10.6f; val cutD = 8.4f
        val cWx = ox + cutCx; val cWz = oz + cutCz
        val cutY = renderedTerrainY(cWx, cWz)
        mb.addShadowQuad(cutCx, cutCz, cutW * 0.56f, cutD * 0.58f)
        mb.addBoxW(MatId.STONE_LIGHT, cWx, cutY - 0.10f, cWz, cutW, 0.26f, cutD, 0.88f, 0.86f, 0.80f)
        for (px in floatArrayOf(-4.8f, 0f, 4.8f)) {
            for (pz in floatArrayOf(-3.8f, 3.8f)) {
                mb.addBoxW(MatId.TIMBER_DARK, cWx + px, cutY + 0.14f, cWz + pz, 0.24f, 3.25f, 0.24f, 0.46f, 0.32f, 0.20f)
            }
        }
        mb.addGableRoofW(MatId.ROOF_SLATE, MatId.WALL_CREAM, cWx, cutY + 3.38f, cWz, cutW + 1.1f, cutD + 1.1f, 1.95f, ridgeAlongX = true, sr = 0.30f, sg = 0.36f, sb = 0.44f)
        // 2 Long Master Tailor Cutting Tables spread with unrolled Scarlet & Royal-Blue Silk Cloth + Bolts!
        val tableSpecs = arrayOf(
            floatArrayOf(-2.2f, 0.84f, 0.20f, 0.28f),
            floatArrayOf(2.2f,  0.20f, 0.42f, 0.80f)
        )
        for (t in tableSpecs) {
            val tz = cWz + t[0]
            mb.addBoxW(MatId.TIMBER_BARN, cWx, cutY + 0.92f, tz, 7.2f, 0.14f, 1.55f, 0.66f, 0.48f, 0.28f)
            for (lx in floatArrayOf(-3.2f, 0f, 3.2f)) {
                mb.addBoxW(MatId.TIMBER_DARK, cWx + lx, cutY + 0.14f, tz - 0.60f, 0.14f, 0.78f, 0.14f, 0.44f, 0.30f, 0.18f)
                mb.addBoxW(MatId.TIMBER_DARK, cWx + lx, cutY + 0.14f, tz + 0.60f, 0.14f, 0.78f, 0.14f, 0.44f, 0.30f, 0.18f)
            }
            // Unrolled glossy silk fabric spread flat across the tailor table + bolt roll at the end
            mb.addBoxW(MatId.CANVAS_COLOR, cWx - 0.6f, cutY + 1.06f, tz, 4.8f, 0.05f, 1.22f, t[1], t[2], t[3])
            mb.addHorizontalCylinderW(MatId.CANVAS_COLOR, cWx + 2.4f, cutY + 1.24f, tz, 0.18f, 1.26f, alongX = false, segs = 8, sr = t[1], sg = t[2], sb = t[3])
            // Ivory paper dress pattern pinned on top of the cloth
            mb.addBoxW(MatId.WALL_CREAM, cWx - 1.2f, cutY + 1.11f, tz, 1.35f, 0.03f, 0.72f, 0.98f, 0.96f, 0.90f)
        }

        // 5. CENTRAL COURTYARD FOUNTAIN (Live Animated Water!) + HATBOX STAND + BOUTIQUE DELIVERY HANDCART
        val fCx = 0.0f; val fCz = 4.6f
        val fWx = ox + fCx; val fWz = oz + fCz
        val fY = renderedTerrainY(fWx, fWz)
        mb.addShadowQuad(fCx, fCz, 2.85f, 2.85f)
        // Flowerbed ring + sculpted 2-tier limestone fountain with live shimmering water!
        mb.addCylinderW(MatId.TREE_LEAVES, fWx, fY, fWz, 2.65f, 2.55f, 0.24f, 12, 0.30f, 0.64f, 0.28f)
        mb.addCylinderW(MatId.STONE_LIGHT, fWx, fY + 0.08f, fWz, 2.05f, 2.12f, 0.68f, 12, 0.86f, 0.84f, 0.78f, capTop = false)
        mb.addWaterDisk(fCx, fCz, 1.88f, yOff = 0.68f, depth = 0.42f, segs = 12)
        mb.addCylinderW(MatId.STONE_LIGHT, fWx, fY + 0.15f, fWz, 0.38f, 0.26f, 1.55f, 10, 0.88f, 0.86f, 0.80f)
        mb.addCylinderW(MatId.STONE_LIGHT, fWx, fY + 1.48f, fWz, 0.45f, 0.96f, 0.24f, 10, 0.90f, 0.88f, 0.82f)
        mb.addWaterDisk(fCx, fCz, 0.82f, yOff = 1.70f, depth = 0.30f, segs = 10)
        // Colorful flowers dotting the fountain bed
        for (fl in 0 until 8) {
            val a = fl * (WorldTextileCommon.TWO_PI / 8f)
            val fx = fWx + cos(a) * 2.34f; val fz = fWz + sin(a) * 2.34f
            val r = if (fl % 2 == 0) 0.94f else 0.96f
            val g = if (fl % 2 == 0) 0.30f else 0.80f
            val b = if (fl % 2 == 0) 0.44f else 0.28f
            mb.addEllipsoidW(MatId.CANVAS_COLOR, fx, fY + 0.28f, fz, 0.18f, 0.14f, 0.18f, 3, 5, r, g, b)
        }

        // Stacked Boutique Wardrobe Trunks, Round Hatboxes & Navy-Gold Covered Delivery Cart near SE Courtyard!
        val boxX = ox + 11.4f; val boxZ = oz + 11.4f
        val boxY = renderedTerrainY(boxX, boxZ)
        mb.addBoxW(MatId.TIMBER_DARK, boxX - 1.2f, boxY, boxZ, 1.55f, 0.85f, 0.95f, 0.46f, 0.28f, 0.18f)
        mb.addCylinderW(MatId.CANVAS_COLOR, boxX + 0.55f, boxY, boxZ, 0.42f, 0.42f, 0.52f, 10, 0.86f, 0.26f, 0.38f)
        mb.addCylinderW(MatId.CANVAS_COLOR, boxX + 0.55f, boxY + 0.52f, boxZ, 0.34f, 0.34f, 0.42f, 10, 0.96f, 0.86f, 0.62f)
        mb.addCylinderW(MatId.CANVAS_COLOR, boxX + 1.55f, boxY, boxZ + 0.2f, 0.38f, 0.38f, 0.46f, 10, 0.24f, 0.48f, 0.78f)

        // Navy-and-Gold Boutique Garment Delivery Handcart near South Gate
        val cX = 4.6f; val cZ = 11.4f
        val dWx = ox + cX; val dWz = oz + cZ
        val dY = renderedTerrainY(dWx, dWz)
        mb.addShadowQuad(cX, cZ, 1.85f, 1.35f)
        mb.addBoxW(MatId.CANVAS_COLOR, dWx, dY + 0.62f, dWz, 2.35f, 1.25f, 1.32f, 0.18f, 0.30f, 0.58f)
        mb.addBoxW(MatId.CANVAS_COLOR, dWx, dY + 1.24f, dWz, 2.40f, 0.14f, 1.36f, 0.94f, 0.78f, 0.28f)
        mb.addGableRoofW(MatId.CANVAS_COLOR, MatId.CANVAS_COLOR, dWx, dY + 1.86f, dWz, 2.55f, 1.52f, 0.48f, ridgeAlongX = true, sr = 0.96f, sg = 0.92f, sb = 0.82f)
        for (sz in floatArrayOf(-0.76f, 0.76f)) {
            mb.addCylinderW(MatId.TIMBER_DARK, dWx, dY + 0.56f, dWz + sz, 0.56f, 0.56f, 0.14f, 10, 0.40f, 0.28f, 0.18f)
        }

        val (chunks, shadows, water) = mb.build()
        return WorldGarmentWorkshopData(chunks, shadows, water)
    }

    fun buildGarmentWorkerUnitMesh(): GarmentWorkerUnitMesh {
        val body = WorldTextileCommon.WorkerVertBuf()
        val coat = WorldTextileCommon.WorkerVertBuf()
        val prop = WorldTextileCommon.WorkerVertBuf(defaultBone = 4)

        // Polished leather shoes & tailored dark trousers
        body.addBox(-0.11f, 0.00f, 0.0f, 0.13f, 0.22f, 0.21f, 0.22f, 0.17f, 0.14f)
        body.addBox(0.11f, 0.00f, 0.0f, 0.13f, 0.22f, 0.21f, 0.22f, 0.17f, 0.14f)
        body.addBox(-0.11f, 0.22f, 0.0f, 0.14f, 0.56f, 0.16f, 0.24f, 0.24f, 0.30f)
        body.addBox(0.11f, 0.22f, 0.0f, 0.14f, 0.56f, 0.16f, 0.24f, 0.24f, 0.30f)
        body.addBox(0.0f, 1.36f, 0.0f, 0.11f, 0.09f, 0.11f, 0.94f, 0.76f, 0.62f)
        body.addBox(0.0f, 1.44f, 0.0f, 0.23f, 0.25f, 0.23f, 0.95f, 0.78f, 0.64f)
        // Refined Parisian tailor's beret / velvet bonnet
        body.addBox(0.0f, 1.66f, 0.0f, 0.30f, 0.09f, 0.30f, 0.66f, 0.18f, 0.28f)
        body.addBox(-0.22f, 0.88f, 0.14f, 0.10f, 0.10f, 0.26f, 0.94f, 0.76f, 0.62f)
        body.addBox(0.22f, 0.88f, 0.14f, 0.10f, 0.10f, 0.26f, 0.94f, 0.76f, 0.62f)

        // Tailored boutique waistcoat/atelier coat tinted per artisan
        coat.addBox(0.0f, 0.76f, 0.0f, 0.40f, 0.60f, 0.26f, 1.0f, 1.0f, 1.0f)
        coat.addBox(-0.25f, 0.94f, 0.02f, 0.12f, 0.38f, 0.14f, 0.94f, 0.94f, 0.94f)
        coat.addBox(0.25f, 0.94f, 0.02f, 0.12f, 0.38f, 0.14f, 0.94f, 0.94f, 0.94f)

        // Folded luxury garment box tied with a golden silk ribbon!
        prop.addBox(0.0f, 0.85f, 0.34f, 0.42f, 0.22f, 0.30f, 0.96f, 0.92f, 0.82f)
        prop.addBox(0.0f, 0.96f, 0.34f, 0.44f, 0.05f, 0.06f, 0.92f, 0.72f, 0.22f)
        prop.addBox(0.0f, 0.96f, 0.34f, 0.06f, 0.05f, 0.32f, 0.92f, 0.72f, 0.22f)

        return GarmentWorkerUnitMesh(body.toArray(), coat.toArray(), prop.toArray())
    }

    fun buildGarmentWorkerActors(): List<GarmentWorkerActor> = listOf(
        // 3 Master Pattern Cutters working at the East Tailoring Veranda
        GarmentWorkerActor(GarmentWorkerRole.PATTERN_CUTTER, 10.2f, 0.5f, 0.0f, 0.76f, 0.22f, 0.32f, 0.2f, 0),
        GarmentWorkerActor(GarmentWorkerRole.PATTERN_CUTTER, 13.4f, 7.2f, PI.toFloat(), 0.20f, 0.38f, 0.70f, 1.5f, 0),
        GarmentWorkerActor(GarmentWorkerRole.PATTERN_CUTTER, 9.6f, 7.2f, PI.toFloat(), 0.22f, 0.58f, 0.44f, 2.9f, 0),
        // 3 Haute Couture Dressmakers fitting the 6 Mannequins in the West Showcase Pavilion
        GarmentWorkerActor(GarmentWorkerRole.DRESSMAKER, -13.6f, 4.2f, 0.0f, 0.60f, 0.26f, 0.62f, 0.7f, 0),
        GarmentWorkerActor(GarmentWorkerRole.DRESSMAKER, -9.8f, 4.2f, PI.toFloat(), 0.90f, 0.72f, 0.26f, 2.0f, 0),
        GarmentWorkerActor(GarmentWorkerRole.DRESSMAKER, -3.6f, -3.4f, PI.toFloat(), 0.84f, 0.36f, 0.44f, 3.3f, 0),
        // 2 Boutique Couriers carrying finished garment boxes across the fountain courtyard
        GarmentWorkerActor(GarmentWorkerRole.BOUTIQUE_COURIER, 0f, 0f, 0f, 0.26f, 0.42f, 0.66f, 0.0f, 0),
        GarmentWorkerActor(GarmentWorkerRole.BOUTIQUE_COURIER, 0f, 0f, 0f, 0.78f, 0.28f, 0.36f, 2.4f, 1)
    )
}
