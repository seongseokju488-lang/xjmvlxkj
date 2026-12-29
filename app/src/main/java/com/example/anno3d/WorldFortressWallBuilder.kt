package com.example.anno3d

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

data class WorldFortressWallData(
    val matChunks: List<WorldMatChunk>,
    val shadowVerts: FloatArray
)

/**
 * Stationed Royal Citadel Rampart Archer post standing atop the cobblestone wall-walk
 * (`chemin de ronde`), facing outward over the battlements at uniform intervals.
 */
data class WallArcherPost(
    val x: Float,
    val y: Float,
    val z: Float,
    val yaw: Float,
    val outX: Float,
    val outZ: Float,
    val phase: Float,
    val style: Int,
    val stretchId: Int
)

/**
 * Photorealistic, ultra-detailed 3D builder for the Aurelia Royal Citadel Perimeter Fortress Wall
 * ("아우렐리아 왕립 외성벽") enclosing the locked central village (±72 x ±62), its 4 immediate
 * suburbs, and all 25 surrounding Anno 1800 buildings & estates.
 *
 * Uses dedicated seamless PBR stone masonry materials ([CustomWorldMat.FORTRESS_ASHLAR],
 * [CustomWorldMat.FORTRESS_PLINTH]) paired with [CustomWorldMat.MARKET_COBBLESTONE],
 * [CustomWorldMat.SMELTER_IRON], [CustomWorldMat.SMELTER_MOLTEN], [CustomWorldMat.PALACE_GOLD],
 * [CustomWorldMat.PALACE_MANSARD], [MatId.ROOF_COPPER], [MatId.TIMBER_DARK], and
 * [MatId.CANVAS_COLOR] via [WallMeshBuilder].
 *
 * Strictly obeys all 4 construction rules via [WorldGeography.citadelWallPlan]:
 *  1. Mudflat crossings: builds directly ON TOP of mudflats with extra-deep battered granite
 *     footings and dark-oak timber piling cribbing bound with iron bands.
 *  2. Forest crossings: cuts straight through the woodland (trees cleared via isNearCitadelWall).
 *  3. Water crossings: ZERO masonry over water — terminates cleanly at each dry shoreline with a
 *     monumental Water-Abutment Bastion Tower featuring a stone cutwater beak & granite riprap
 *     boulders, then resumes across the water on the far bank.
 *  4. Iron Mines & Stone Quarries: cleanly routed around them by the detour solver.
 */
object WorldFortressWallBuilder {

    private const val TWO_PI = (PI * 2.0).toFloat()
    private const val OCT_OFFSET = (PI / 8.0).toFloat()

    internal const val CURTAIN_WALL_H = 8.1f
    internal const val WALKWAY_DECK_Y_OFFSET = CURTAIN_WALL_H + 0.24f // 8.34f exact cobblestone rampart top
    internal const val WALL_ARCHER_SPACING = 15.0f                    // Balanced ~4-5 archers per watchtower bay
    internal const val WALL_ARCHER_OUTWARD_OFFSET = 0.62f             // Inside ±1.62u walkway, clear of outer parapet
    internal const val WATCHTOWER_CLEARANCE = 6.0f
    internal const val WATER_BASTION_CLEARANCE = 6.8f
    internal const val GATEHOUSE_CLEARANCE = 13.6f

    private fun terrainY(x: Float, z: Float): Float = WallMeshBuilder.terrainY(x, z)

    /**
     * Monumental chamfered octagonal watchtower / corner bastion / water-abutment bastion tower.
     *
     * @param waterDirAngle Optional world angle pointing toward the adjacent water channel so
     * water-abutment towers project a defensive stone cutwater prow & granite riprap toward the water.
     */
    private fun addBastionTower(
        m: WallMeshBuilder,
        cx: Float, cz: Float,
        rotY: Float,
        isWaterBastion: Boolean,
        isMudflat: Boolean,
        useCopperRoof: Boolean,
        waterDirAngle: Float = rotY
    ) {
        val gy = terrainY(cx, cz)
        val baseR = if (isWaterBastion) 5.15f else 4.35f
        val bodyH = if (isWaterBastion) 14.2f else 12.6f
        val footDepth = if (isMudflat || isWaterBastion) 7.8f else 5.8f
        val plinthTopY = gy + 2.85f
        val octRot = rotY + OCT_OFFSET

        // 1. Heavy battered 8-sided cyclopean granite talus foundation plinth (zero floating!)
        m.addPolygonalFrustum(
            MatId.STONE_LIGHT, cx, gy - footDepth, cz,
            rBot = baseR + 1.48f, rTop = baseR + 0.54f, h = footDepth + 2.85f,
            sides = 8, rotY = octRot,
            r = 0.94f, g = 0.93f, b = 0.90f,
            uvScale = 0.24f, customMat = CustomWorldMat.FORTRESS_PLINTH,
            flatFaceted = true, capTop = true, botAo = 0.72f, topAo = 0.98f
        )

        // 1b. Water-abutment pointed stone cutwater prow & natural granite riprap armor boulders!
        if (isWaterBastion) {
            val wc = cos(waterDirAngle); val ws = sin(waterDirAngle)
            val prowDist = baseR + 1.15f
            val px = cx + wc * prowDist
            val pz = cz + ws * prowDist
            // Pointed triangular cutwater beak facing the water
            m.addPolygonalFrustum(
                MatId.STONE_LIGHT, px, gy - footDepth, pz,
                rBot = 2.55f, rTop = 1.95f, h = footDepth + 2.65f,
                sides = 3, rotY = waterDirAngle,
                r = 0.90f, g = 0.89f, b = 0.86f,
                uvScale = 0.25f, customMat = CustomWorldMat.FORTRESS_PLINTH,
                flatFaceted = true, capTop = true, botAo = 0.70f, topAo = 0.96f
            )
            // Sloped limestone drip-cap crowning the cutwater prow
            m.addPolygonalSpireRoof(
                MatId.STONE_LIGHT, px, gy + 2.62f, pz,
                radius = 2.02f, h = 1.05f, sides = 3, rotY = waterDirAngle,
                r = 0.98f, g = 0.96f, b = 0.92f, customMat = CustomWorldMat.FORTRESS_ASHLAR
            )
            // Natural arc of faceted dark granite riprap boulders armoring the waterline
            for (bi in -3..3) {
                val bAng = waterDirAngle + bi * 0.42f
                val bDist = baseR + 1.55f + (abs(bi) % 2) * 0.55f
                val bx = cx + cos(bAng) * bDist
                val bz = cz + sin(bAng) * bDist
                val by = terrainY(bx, bz)
                val bRad = 1.05f + ((bi + 4) % 3) * 0.28f
                val bH = 0.85f + ((bi + 3) % 2) * 0.35f
                m.addPolygonalFrustum(
                    MatId.STONE_LIGHT, bx, by - 0.65f, bz,
                    rBot = bRad * 1.18f, rTop = bRad * 0.68f, h = bH + 0.65f,
                    sides = 6, rotY = bAng * 1.7f,
                    r = 0.84f, g = 0.84f, b = 0.82f,
                    uvScale = 0.32f, customMat = CustomWorldMat.FORTRESS_PLINTH,
                    flatFaceted = true, capTop = true, botAo = 0.74f, topAo = 0.96f
                )
            }
        }

        // 1c. Mudflat timber piling ring with horizontal oak collar beams & forged iron hoops
        if (isMudflat) {
            val pileR = baseR + 1.52f
            for (pi in 0 until 8) {
                val pa = octRot + (pi.toFloat() / 8f) * TWO_PI
                val px = cx + cos(pa) * pileR
                val pz = cz + sin(pa) * pileR
                m.addPolygonalFrustum(
                    MatId.TIMBER_DARK, px, gy - 4.8f, pz,
                    rBot = 0.44f, rTop = 0.36f, h = 6.8f,
                    sides = 6, rotY = pa,
                    r = 0.72f, g = 0.63f, b = 0.52f,
                    flatFaceted = false, capTop = true
                )
                // Forged iron pile head ring
                m.addPolygonalFrustum(
                    MatId.TIMBER_DARK, px, gy + 1.55f, pz,
                    rBot = 0.41f, rTop = 0.41f, h = 0.24f,
                    sides = 6, rotY = pa,
                    r = 0.48f, g = 0.49f, b = 0.52f,
                    customMat = CustomWorldMat.SMELTER_IRON, flatFaceted = false, capTop = true
                )
            }
            // Horizontal oak crib collar beam wrapping the pilings
            m.addPolygonalFrustum(
                MatId.TIMBER_DARK, cx, gy + 0.85f, cz,
                rBot = pileR + 0.14f, rTop = pileR + 0.14f, h = 0.42f,
                sides = 8, rotY = octRot,
                r = 0.68f, g = 0.58f, b = 0.48f,
                flatFaceted = true, capTop = true, capBottom = true
            )
        }

        // 2. Molded stone water-table cordon ring separating granite plinth & ashlar shaft
        m.addPolygonalFrustum(
            MatId.STONE_LIGHT, cx, plinthTopY - 0.10f, cz,
            rBot = baseR + 0.62f, rTop = baseR + 0.32f, h = 0.54f,
            sides = 8, rotY = octRot,
            r = 1.00f, g = 0.98f, b = 0.94f,
            uvScale = 0.34f, customMat = CustomWorldMat.FORTRESS_ASHLAR,
            flatFaceted = true, capTop = true, capBottom = true, botAo = 0.80f, topAo = 1.05f
        )

        // 3. Main octagonal dressed ashlar limestone shaft (gently tapered with vertical AO)
        val shaftBotY = plinthTopY + 0.38f
        val shaftTopY = gy + bodyH - 0.72f
        m.addPolygonalFrustum(
            MatId.STONE_LIGHT, cx, shaftBotY, cz,
            rBot = baseR + 0.20f, rTop = baseR - 0.14f, h = shaftTopY - shaftBotY,
            sides = 8, rotY = octRot,
            r = 0.96f, g = 0.95f, b = 0.91f,
            uvScale = 0.26f, customMat = CustomWorldMat.FORTRESS_ASHLAR,
            flatFaceted = true, capTop = false, botAo = 0.86f, topAo = 1.02f
        )

        // 3b. Projecting alternating carved limestone corner quoins wrapping the 4 diagonal vertices
        val quoinTiers = 5
        val quoinStepY = (shaftTopY - shaftBotY - 1.1f) / quoinTiers
        for (tier in 0 until quoinTiers) {
            val qy = shaftBotY + 0.55f + tier * quoinStepY
            val tFrac = tier.toFloat() / quoinTiers
            val rAtY = (baseR + 0.16f) * (1f - tFrac) + (baseR - 0.12f) * tFrac
            val wideQ = (tier % 2 == 0)
            for (qi in 0 until 4) {
                val qa = octRot + (qi * 2 + 1) * (PI.toFloat() / 4f)
                val qx = cx + cos(qa) * (rAtY - 0.12f)
                val qz = cz + sin(qa) * (rAtY - 0.12f)
                m.addRotBox(
                    MatId.STONE_LIGHT, qx, qy, qz,
                    w = if (wideQ) 0.92f else 0.68f,
                    h = quoinStepY * 0.54f,
                    d = if (wideQ) 0.62f else 0.82f,
                    rotY = qa,
                    r = 1.03f, g = 1.01f, b = 0.96f,
                    uvScale = 0.38f, customMat = CustomWorldMat.FORTRESS_ASHLAR,
                    includeBottom = true, botAo = 0.90f, topAo = 1.05f
                )
            }
        }

        // 4. Two molded stone stringcourse belt rings (mid-shaft & upper necking)
        val midBeltY = gy + bodyH * 0.52f
        m.addPolygonalFrustum(
            MatId.STONE_LIGHT, cx, midBeltY, cz,
            rBot = baseR + 0.24f, rTop = baseR + 0.34f, h = 0.44f,
            sides = 8, rotY = octRot,
            r = 1.02f, g = 1.00f, b = 0.96f,
            uvScale = 0.34f, customMat = CustomWorldMat.FORTRESS_ASHLAR,
            flatFaceted = true, capTop = true, capBottom = true, botAo = 0.78f, topAo = 1.05f
        )
        m.addPolygonalFrustum(
            MatId.STONE_LIGHT, cx, shaftTopY - 1.05f, cz,
            rBot = baseR + 0.04f, rTop = baseR + 0.16f, h = 0.34f,
            sides = 8, rotY = octRot,
            r = 0.98f, g = 0.96f, b = 0.92f,
            uvScale = 0.36f, customMat = CustomWorldMat.FORTRESS_ASHLAR,
            flatFaceted = true, capTop = true, capBottom = true, botAo = 0.78f, topAo = 1.02f
        )

        // 5. Recessed splayed arrow-slit embrasures (lower tier) & mullioned watch windows (upper tier)
        val faceDistLower = (baseR + 0.08f) * cos(OCT_OFFSET)
        val faceDistUpper = (baseR - 0.04f) * cos(OCT_OFFSET)
        val lowerSlitY = gy + bodyH * 0.31f
        val upperWinY = gy + bodyH * 0.64f
        for (fi in 0 until 4) {
            val fa = rotY + fi * (PI.toFloat() * 0.5f)
            val fc = cos(fa); val fs = sin(fa)

            // Lower splayed arrow-slit loophole + stone lintel & sill
            val lx = cx + fc * (faceDistLower + 0.04f)
            val lz = cz + fs * (faceDistLower + 0.04f)
            m.addRotBox(
                MatId.TIMBER_DARK, lx, lowerSlitY, lz,
                w = 0.22f, h = 1.95f, d = 0.28f, rotY = fa + PI.toFloat() * 0.5f,
                r = 0.16f, g = 0.15f, b = 0.15f, customMat = CustomWorldMat.SMELTER_IRON
            )
            m.addRotBox(
                MatId.STONE_LIGHT, cx + fc * (faceDistLower + 0.12f), lowerSlitY - 0.20f, cz + fs * (faceDistLower + 0.12f),
                w = 0.82f, h = 0.22f, d = 0.32f, rotY = fa + PI.toFloat() * 0.5f,
                r = 1.02f, g = 1.00f, b = 0.95f, customMat = CustomWorldMat.FORTRESS_ASHLAR, includeBottom = true
            )
            m.addRotBox(
                MatId.STONE_LIGHT, cx + fc * (faceDistLower + 0.12f), lowerSlitY + 1.94f, cz + fs * (faceDistLower + 0.12f),
                w = 0.88f, h = 0.26f, d = 0.34f, rotY = fa + PI.toFloat() * 0.5f,
                r = 1.02f, g = 1.00f, b = 0.95f, customMat = CustomWorldMat.FORTRESS_ASHLAR, includeBottom = true
            )

            // Upper mullioned watch window with carved sill, peaked stone hood & forged iron grille
            val ux = cx + fc * (faceDistUpper + 0.04f)
            val uz = cz + fs * (faceDistUpper + 0.04f)
            val wRot = fa + PI.toFloat() * 0.5f
            m.addRotBox(
                MatId.TIMBER_DARK, ux, upperWinY, uz,
                w = 0.82f, h = 2.05f, d = 0.24f, rotY = wRot,
                r = 0.15f, g = 0.14f, b = 0.14f, customMat = CustomWorldMat.SMELTER_IRON
            )
            // Forged iron vertical mullion + crossbar inside window
            m.addRotBox(
                MatId.TIMBER_DARK, cx + fc * (faceDistUpper + 0.14f), upperWinY + 0.06f, cz + fs * (faceDistUpper + 0.14f),
                w = 0.12f, h = 1.94f, d = 0.14f, rotY = wRot,
                r = 0.48f, g = 0.50f, b = 0.53f, customMat = CustomWorldMat.SMELTER_IRON
            )
            m.addRotBox(
                MatId.TIMBER_DARK, cx + fc * (faceDistUpper + 0.14f), upperWinY + 1.02f, cz + fs * (faceDistUpper + 0.14f),
                w = 0.80f, h = 0.12f, d = 0.14f, rotY = wRot,
                r = 0.48f, g = 0.50f, b = 0.53f, customMat = CustomWorldMat.SMELTER_IRON
            )
            // Carved stone sill & projecting hooded cornice lintel
            m.addRotBox(
                MatId.STONE_LIGHT, cx + fc * (faceDistUpper + 0.18f), upperWinY - 0.24f, cz + fs * (faceDistUpper + 0.18f),
                w = 1.24f, h = 0.26f, d = 0.44f, rotY = wRot,
                r = 1.03f, g = 1.01f, b = 0.96f, customMat = CustomWorldMat.FORTRESS_ASHLAR, includeBottom = true
            )
            m.addTaperedRotBox(
                MatId.STONE_LIGHT, cx + fc * (faceDistUpper + 0.18f), upperWinY + 2.04f, cz + fs * (faceDistUpper + 0.18f),
                wBot = 1.32f, dBot = 0.48f, wTop = 1.04f, dTop = 0.28f, h = 0.34f, rotY = wRot,
                r = 1.04f, g = 1.02f, b = 0.97f, customMat = CustomWorldMat.FORTRESS_ASHLAR, includeBottom = true
            )
        }

        // 6. Full ring of 16 carved machicolation corbel brackets supporting the overhanging crown!
        val crownY = gy + bodyH
        val corbelRingR = baseR + 0.08f
        for (ci in 0 until 16) {
            val ca = octRot + ((ci + 0.5f) / 16f) * TWO_PI
            val bx = cx + cos(ca) * corbelRingR
            val bz = cz + sin(ca) * corbelRingR
            m.addTaperedRotBox(
                MatId.STONE_LIGHT, bx, shaftTopY - 0.92f, bz,
                wBot = 0.44f, dBot = 0.42f, wTop = 0.56f, dTop = 0.98f, h = 0.98f,
                rotY = ca - PI.toFloat() * 0.5f,
                r = 0.96f, g = 0.94f, b = 0.90f,
                uvScale = 0.40f, customMat = CustomWorldMat.FORTRESS_ASHLAR,
                includeBottom = true, botAo = 0.72f, topAo = 0.98f
            )
        }

        // 6b. Cantilevered octagonal battlement crown + cobblestone rampart deck + 8 coping merlons
        val crownR = baseR + 0.72f
        m.addPolygonalFrustum(
            MatId.STONE_LIGHT, cx, shaftTopY, cz,
            rBot = baseR + 0.26f, rTop = crownR, h = 1.38f,
            sides = 8, rotY = octRot,
            r = 0.97f, g = 0.95f, b = 0.91f,
            uvScale = 0.30f, customMat = CustomWorldMat.FORTRESS_ASHLAR,
            flatFaceted = true, capTop = true, capBottom = true, botAo = 0.74f, topAo = 1.04f
        )
        // Cobblestone guard deck atop the tower crown
        m.addPolygonalFrustum(
            MatId.STONE_LIGHT, cx, shaftTopY + 1.34f, cz,
            rBot = crownR - 0.52f, rTop = crownR - 0.52f, h = 0.14f,
            sides = 8, rotY = octRot,
            r = 0.96f, g = 0.95f, b = 0.92f,
            uvScale = 0.42f, customMat = CustomWorldMat.MARKET_COBBLESTONE,
            flatFaceted = true, capTop = true
        )
        // 8 beveled coping-capped merlons centered along the 8 octagonal parapet edges
        val merlonRingR = (crownR - 0.42f) * cos(OCT_OFFSET)
        val merlonW = max(1.45f, crownR * 0.46f)
        for (mi in 0 until 8) {
            val ma = rotY + mi * (PI.toFloat() / 4f)
            val mx = cx + cos(ma) * merlonRingR
            val mz = cz + sin(ma) * merlonRingR
            m.addCopingMerlon(
                mx, shaftTopY + 1.36f, mz,
                w = merlonW, h = 1.48f, d = 0.74f,
                rotY = ma + PI.toFloat() * 0.5f,
                withLoophole = true
            )
        }

        // 7. Steep octagonal European citadel spire roof with flared eaves & 4 gabled dormer lucarnes!
        val roofBaseY = shaftTopY + 1.62f
        val roofH = if (isWaterBastion) 7.4f else 6.2f
        val roofMat = if (useCopperRoof) MatId.ROOF_COPPER else MatId.ROOF_SLATE
        val roofCustom = if (useCopperRoof) CustomWorldMat.NONE else CustomWorldMat.PALACE_MANSARD
        val rr = if (useCopperRoof) 0.78f else 0.92f
        val rg = if (useCopperRoof) 0.98f else 0.94f
        val rb = if (useCopperRoof) 0.90f else 0.98f

        // Flared bellcast eaves skirt
        m.addPolygonalFrustum(
            roofMat, cx, roofBaseY - 0.25f, cz,
            rBot = crownR + 0.12f, rTop = crownR - 0.62f, h = 1.28f,
            sides = 8, rotY = octRot,
            r = rr * 0.94f, g = rg * 0.94f, b = rb * 0.94f,
            uvScale = 0.36f, customMat = roofCustom,
            flatFaceted = true, capTop = false, capBottom = true, botAo = 0.80f, topAo = 1.00f
        )
        // Tall faceted octagonal spire
        m.addPolygonalSpireRoof(
            roofMat, cx, roofBaseY + 0.98f, cz,
            radius = crownR - 0.58f, h = roofH,
            sides = 8, rotY = octRot,
            r = rr, g = rg, b = rb, customMat = roofCustom
        )

        // 4 projecting gabled dormer lucarne windows jutting from the cardinal spire faces
        val dormerY = roofBaseY + 1.55f
        val dormerDist = (crownR - 1.18f) * cos(OCT_OFFSET)
        for (di in 0 until 4) {
            val da = rotY + di * (PI.toFloat() * 0.5f)
            val dRot = da + PI.toFloat() * 0.5f
            val dx = cx + cos(da) * dormerDist
            val dz = cz + sin(da) * dormerDist
            // Dormer stone-and-timber housing
            m.addRotBox(
                MatId.STONE_LIGHT, dx, dormerY, dz,
                w = 1.15f, h = 1.42f, d = 1.35f, rotY = dRot,
                r = 0.98f, g = 0.96f, b = 0.92f,
                customMat = CustomWorldMat.FORTRESS_ASHLAR, includeBottom = true
            )
            // Recessed dark dormer window pane
            m.addRotBox(
                MatId.TIMBER_DARK, cx + cos(da) * (dormerDist + 0.68f), dormerY + 0.24f, cz + sin(da) * (dormerDist + 0.68f),
                w = 0.66f, h = 0.98f, d = 0.12f, rotY = dRot,
                r = 0.16f, g = 0.17f, b = 0.20f, customMat = CustomWorldMat.SMELTER_IRON
            )
            // Miniature pointed dormer rooflet
            m.addPolygonalSpireRoof(
                roofMat, dx, dormerY + 1.40f, dz,
                radius = 0.96f, h = 1.25f, sides = 4, rotY = da + PI.toFloat() * 0.25f,
                r = rr * 1.04f, g = rg * 1.04f, b = rb * 1.04f, customMat = roofCustom
            )
            // Gilded mini-finial atop dormer gable
            m.addPolygonalFrustum(
                MatId.TIMBER_BARN, dx, dormerY + 2.58f, dz,
                rBot = 0.08f, rTop = 0.02f, h = 0.55f, sides = 5, rotY = da,
                r = 1.02f, g = 0.94f, b = 0.74f, customMat = CustomWorldMat.PALACE_GOLD
            )
        }

        // 8. Gilded royal spire finial orb, needle flagpole & billowing crimson-and-gold pennant!
        val tipY = roofBaseY + 0.98f + roofH
        // Gilded crown collar + decorative finial orb
        m.addPolygonalFrustum(
            MatId.TIMBER_BARN, cx, tipY - 0.55f, cz,
            rBot = 0.52f, rTop = 0.22f, h = 0.65f, sides = 8, rotY = octRot,
            r = 1.02f, g = 0.94f, b = 0.72f, customMat = CustomWorldMat.PALACE_GOLD
        )
        m.addPolygonalFrustum(
            MatId.TIMBER_BARN, cx, tipY + 0.08f, cz,
            rBot = 0.34f, rTop = 0.34f, h = 0.42f, sides = 8, rotY = octRot,
            r = 1.06f, g = 0.97f, b = 0.74f, customMat = CustomWorldMat.PALACE_GOLD, capTop = true, capBottom = true
        )
        // Tall gilded/iron mast
        m.addPolygonalFrustum(
            MatId.TIMBER_BARN, cx, tipY + 0.45f, cz,
            rBot = 0.13f, rTop = 0.06f, h = 3.65f, sides = 6, rotY = rotY,
            r = 1.00f, g = 0.92f, b = 0.70f, customMat = CustomWorldMat.PALACE_GOLD, flatFaceted = false
        )
        // Billowing 3-segment crimson & gold royal pennant banner
        m.addBillowingBanner(cx, tipY + 2.25f, cz, rotY, length = if (isWaterBastion) 3.65f else 3.10f, height = 1.42f)

        m.addGroundShadow(cx, cz, baseR * 1.45f, baseR * 1.45f, rotY)
    }

    /**
     * Grand Anno 1800 Twin-Tower Vaulted Stone Gatehouse spanning cleanly OVER a road with:
     *  - True 10-segment curved semicircular stone voussoir archway & barrel-vaulted ceiling
     *  - Raised forged riveted iron portcullis with sharpened conical bottom spikes & hoist chains
     *  - Massive open iron-bound oak double gates folded back into the archway jambs
     *  - Overhead corbeled watch gallery with Gothic lancet windows & carved stone pediment
     *  - Royal crimson & gold heraldic coat-of-arms relief & flanking flaming wrought-iron braziers
     */
    private fun addGrandGatehouse(
        m: WallMeshBuilder,
        cx: Float, cz: Float,
        rotY: Float,
        isMudflat: Boolean
    ) {
        val gy = terrainY(cx, cz)
        val c = cos(rotY); val s = sin(rotY)
        fun gx(lx: Float, lz: Float) = cx + lx * c - lz * s
        fun gz(lx: Float, lz: Float) = cz + lx * s + lz * c

        // 1. Twin flanking monumental octagonal stone gate towers cleanly outside the 8.8u road opening!
        val towerHalfSpan = 7.85f
        for (side in floatArrayOf(-1f, 1f)) {
            addBastionTower(
                m, gx(side * towerHalfSpan, 0f), gz(side * towerHalfSpan, 0f),
                rotY, isWaterBastion = false, isMudflat = isMudflat, useCopperRoof = true
            )
        }

        // 2. Cobblestone vaulted gate threshold roadway flush with terrain
        m.addRotBox(
            MatId.STONE_LIGHT, cx, gy - 0.16f, cz,
            w = 9.4f, h = 0.24f, d = 7.6f, rotY = rotY,
            r = 0.96f, g = 0.94f, b = 0.90f,
            uvScale = 0.36f, customMat = CustomWorldMat.MARKET_COBBLESTONE
        )

        // 3. Inner stone jamb piers & molded impost capitals supporting the semicircular arch spring
        val archRadius = 4.35f
        val springY = gy + 4.35f
        val archDepth = 6.40f
        for (side in floatArrayOf(-1f, 1f)) {
            val jx = gx(side * (archRadius + 0.52f), 0f)
            val jz = gz(side * (archRadius + 0.52f), 0f)
            // Granite jamb plinth
            m.addRotBox(
                MatId.STONE_LIGHT, jx, gy - 3.5f, jz,
                w = 1.28f, h = 5.6f, d = archDepth + 0.36f, rotY = rotY,
                r = 0.92f, g = 0.91f, b = 0.88f,
                uvScale = 0.26f, customMat = CustomWorldMat.FORTRESS_PLINTH
            )
            // Ashlar upper jamb pier
            m.addRotBox(
                MatId.STONE_LIGHT, jx, gy + 2.05f, jz,
                w = 1.12f, h = springY - (gy + 2.05f), d = archDepth + 0.12f, rotY = rotY,
                r = 0.96f, g = 0.94f, b = 0.90f,
                uvScale = 0.30f, customMat = CustomWorldMat.FORTRESS_ASHLAR
            )
            // Projecting carved stone impost capital at arch springing line
            m.addTaperedRotBox(
                MatId.STONE_LIGHT, jx, springY - 0.42f, jz,
                wBot = 1.18f, dBot = archDepth + 0.18f,
                wTop = 1.48f, dTop = archDepth + 0.56f, h = 0.46f, rotY = rotY,
                r = 1.03f, g = 1.01f, b = 0.96f,
                uvScale = 0.36f, customMat = CustomWorldMat.FORTRESS_ASHLAR, includeBottom = true
            )
        }

        // 4. True curved 10-segment semicircular stone voussoir archway & barrel vault!
        val spandrelTopY = gy + 10.75f
        m.addStoneVoussoirArchway(
            cx = cx, springY = springY, cz = cz,
            archRadius = archRadius,
            depth = archDepth,
            spandrelTopY = spandrelTopY,
            rotY = rotY,
            segments = 10
        )

        // 5. Raised forged riveted iron portcullis with sharpened conical bottom spikes & hoist chains!
        val portBottomY = gy + 6.45f
        val portTopY = gy + 8.70f
        val portH = portTopY - portBottomY
        val barPositions = floatArrayOf(-3.2f, -2.4f, -1.6f, -0.8f, 0f, 0.8f, 1.6f, 2.4f, 3.2f)
        for (px in barPositions) {
            val maxBarTop = min(portTopY, springY + kotlin.math.sqrt(max(0.05f, archRadius * archRadius - px * px)))
            val barH = max(0.55f, maxBarTop - portBottomY)
            // Vertical forged iron grille bar
            m.addRotBox(
                MatId.TIMBER_DARK, gx(px, 0f), portBottomY, gz(px, 0f),
                w = 0.16f, h = barH, d = 0.18f, rotY = rotY,
                r = 0.46f, g = 0.48f, b = 0.52f, customMat = CustomWorldMat.SMELTER_IRON
            )
            // Sharpened downward iron portcullis spike tip
            m.addPolygonalFrustum(
                MatId.TIMBER_DARK, gx(px, 0f), portBottomY - 0.52f, gz(px, 0f),
                rBot = 0.01f, rTop = 0.13f, h = 0.54f, sides = 4, rotY = rotY + PI.toFloat() * 0.25f,
                r = 0.56f, g = 0.58f, b = 0.62f, customMat = CustomWorldMat.SMELTER_IRON, capTop = true
            )
        }
        // Heavy riveted horizontal crossbars tying the portcullis grid together
        for (hy in floatArrayOf(portBottomY + 0.18f, portBottomY + portH * 0.52f)) {
            m.addRotBox(
                MatId.TIMBER_DARK, cx, hy, cz,
                w = 7.45f, h = 0.20f, d = 0.24f, rotY = rotY,
                r = 0.50f, g = 0.52f, b = 0.56f, customMat = CustomWorldMat.SMELTER_IRON, includeBottom = true
            )
        }
        // Twin forged iron hoist chains rising cleanly into the overhead gatehouse vault
        for (side in floatArrayOf(-1f, 1f)) {
            for (link in 0 until 4) {
                val ly = portBottomY + 0.42f + link * 0.52f
                m.addRotBox(
                    MatId.TIMBER_DARK, gx(side * 2.4f, 0.34f), ly, gz(side * 2.4f, 0.34f),
                    w = 0.14f, h = 0.36f, d = 0.14f, rotY = rotY + (link % 2) * 0.78f,
                    r = 0.54f, g = 0.56f, b = 0.60f, customMat = CustomWorldMat.SMELTER_IRON
                )
            }
        }

        // 6. Heavy forged-iron hinge pintle anchors embedded into the exterior stone jambs
        //    (The animated dark-brown arched double gate doors pivot smoothly on these pintles in CitadelGateSystem!)
        val doorHingeZ = -(archDepth * 0.5f - 0.52f)
        for (side in floatArrayOf(-1f, 1f)) {
            val hingeWorldX = gx(side * (archRadius - 0.14f), doorHingeZ)
            val hingeWorldZ = gz(side * (archRadius - 0.14f), doorHingeZ)
            for (hingeY in floatArrayOf(gy + 0.90f, gy + 2.45f, gy + 3.95f)) {
                m.addPolygonalFrustum(
                    MatId.TIMBER_DARK, hingeWorldX, hingeY - 0.24f, hingeWorldZ,
                    rBot = 0.24f, rTop = 0.24f, h = 0.56f, sides = 8, rotY = rotY,
                    r = 0.42f, g = 0.44f, b = 0.48f,
                    customMat = CustomWorldMat.SMELTER_IRON, capTop = true, capBottom = true
                )
            }
        }

        // 7. Overhead corbeled watch gallery, Gothic lancet windows, coping merlons & carved pediment!
        val galleryTopY = spandrelTopY + 1.65f
        // Main bridgehouse gallery ashlar upper story
        m.addRotBox(
            MatId.STONE_LIGHT, cx, spandrelTopY - 0.05f, cz,
            w = towerHalfSpan * 2f - 5.0f, h = 1.72f, d = archDepth + 0.10f, rotY = rotY,
            r = 0.97f, g = 0.96f, b = 0.92f,
            uvScale = 0.28f, customMat = CustomWorldMat.FORTRESS_ASHLAR
        )
        // Row of carved stone machicolation corbels + cantilevered cornice ledge on front & rear faces
        val bridgeHalfW = (towerHalfSpan * 2f - 5.0f) * 0.5f
        for (faceSign in floatArrayOf(-1f, 1f)) {
            val zFace = faceSign * (archDepth * 0.5f + 0.12f)
            // Cantilevered stone cornice band
            m.addTaperedRotBox(
                MatId.STONE_LIGHT, gx(0f, faceSign * (archDepth * 0.5f + 0.28f)), galleryTopY - 0.48f, gz(0f, faceSign * (archDepth * 0.5f + 0.28f)),
                wBot = bridgeHalfW * 2f + 0.2f, dBot = 0.45f,
                wTop = bridgeHalfW * 2f + 0.4f, dTop = 0.92f, h = 0.58f, rotY = rotY,
                r = 1.01f, g = 0.99f, b = 0.95f,
                uvScale = 0.34f, customMat = CustomWorldMat.FORTRESS_ASHLAR, includeBottom = true
            )
            // 7 rhythmic corbel brackets beneath the cornice
            for (ci in -3..3) {
                val bx = ci * 1.48f
                m.addTaperedRotBox(
                    MatId.STONE_LIGHT, gx(bx, zFace), galleryTopY - 1.25f, gz(bx, zFace),
                    wBot = 0.42f, dBot = 0.34f, wTop = 0.52f, dTop = 0.78f, h = 0.80f, rotY = rotY,
                    r = 0.94f, g = 0.92f, b = 0.88f,
                    customMat = CustomWorldMat.FORTRESS_ASHLAR, includeBottom = true
                )
            }
            // Flanking Gothic lancet watch windows on left & right of the royal crest
            for (wxOff in floatArrayOf(-2.85f, 2.85f)) {
                val winZ = faceSign * (archDepth * 0.5f + 0.08f)
                m.addRotBox(
                    MatId.TIMBER_DARK, gx(wxOff, winZ), spandrelTopY - 0.65f, gz(wxOff, winZ),
                    w = 0.66f, h = 1.62f, d = 0.20f, rotY = rotY,
                    r = 0.15f, g = 0.15f, b = 0.16f, customMat = CustomWorldMat.SMELTER_IRON
                )
                m.addRotBox(
                    MatId.STONE_LIGHT, gx(wxOff, winZ + faceSign * 0.08f), spandrelTopY - 0.85f, gz(wxOff, winZ + faceSign * 0.08f),
                    w = 1.02f, h = 0.22f, d = 0.34f, rotY = rotY,
                    r = 1.02f, g = 1.00f, b = 0.95f, customMat = CustomWorldMat.FORTRESS_ASHLAR, includeBottom = true
                )
            }
            // Carved stone triangular gable pediment centered over the archway + gilded orb finial
            m.addTaperedRotBox(
                MatId.STONE_LIGHT, gx(0f, faceSign * (archDepth * 0.5f + 0.22f)), galleryTopY + 0.08f, gz(0f, faceSign * (archDepth * 0.5f + 0.22f)),
                wBot = 3.85f, dBot = 0.82f, wTop = 0.48f, dTop = 0.66f, h = 1.88f, rotY = rotY,
                r = 1.02f, g = 1.00f, b = 0.95f,
                uvScale = 0.34f, customMat = CustomWorldMat.FORTRESS_ASHLAR, includeBottom = true
            )
            m.addPolygonalFrustum(
                MatId.TIMBER_BARN, gx(0f, faceSign * (archDepth * 0.5f + 0.22f)), galleryTopY + 1.94f, gz(0f, faceSign * (archDepth * 0.5f + 0.22f)),
                rBot = 0.26f, rTop = 0.08f, h = 0.72f, sides = 6, rotY = rotY,
                r = 1.04f, g = 0.96f, b = 0.72f, customMat = CustomWorldMat.PALACE_GOLD
            )
            // Royal crimson & gilded heraldic coat-of-arms crest plaque above the keystone
            val crestZ = faceSign * (archDepth * 0.5f + 0.24f)
            // Gilded shield outer frame
            m.addTaperedRotBox(
                MatId.TIMBER_BARN, gx(0f, crestZ), spandrelTopY - 0.55f, gz(0f, crestZ),
                wBot = 1.58f, dBot = 0.28f, wTop = 2.24f, dTop = 0.30f, h = 2.08f, rotY = rotY,
                r = 1.02f, g = 0.93f, b = 0.68f, customMat = CustomWorldMat.PALACE_GOLD, includeBottom = true
            )
            // Royal crimson heraldic escutcheon shield
            m.addTaperedRotBox(
                MatId.CANVAS_COLOR, gx(0f, crestZ + faceSign * 0.08f), spandrelTopY - 0.40f, gz(0f, crestZ + faceSign * 0.08f),
                wBot = 1.24f, dBot = 0.24f, wTop = 1.84f, dTop = 0.24f, h = 1.76f, rotY = rotY,
                r = 0.86f, g = 0.14f, b = 0.16f, includeBottom = true
            )
            // Raised gilded royal crown emblem centered on the crimson shield
            m.addRotBox(
                MatId.TIMBER_BARN, gx(0f, crestZ + faceSign * 0.18f), spandrelTopY + 0.24f, gz(0f, crestZ + faceSign * 0.18f),
                w = 1.02f, h = 0.52f, d = 0.18f, rotY = rotY,
                r = 1.06f, g = 0.96f, b = 0.72f, customMat = CustomWorldMat.PALACE_GOLD
            )
        }

        // Cobblestone roof deck atop the gatehouse bridge + coping-capped parapet merlons
        m.addRotBox(
            MatId.STONE_LIGHT, cx, galleryTopY - 0.02f, cz,
            w = bridgeHalfW * 2f - 0.6f, h = 0.16f, d = archDepth - 0.4f, rotY = rotY,
            r = 0.96f, g = 0.95f, b = 0.92f,
            uvScale = 0.42f, customMat = CustomWorldMat.MARKET_COBBLESTONE
        )
        for (mx in floatArrayOf(-3.45f, 3.45f)) {
            for (mz in floatArrayOf(-(archDepth * 0.5f + 0.14f), archDepth * 0.5f + 0.14f)) {
                m.addCopingMerlon(
                    gx(mx, mz), galleryTopY + 0.08f, gz(mx, mz),
                    w = 1.65f, h = 1.48f, d = 0.78f, rotY = rotY, withLoophole = true
                )
            }
        }

        // 8. Four flanking flaming wrought-iron standing gate braziers positioned cleanly clear of the open double doors!
        for (sideX in floatArrayOf(-5.15f, 5.15f)) {
            val bxOut = gx(sideX, -(archDepth * 0.5f + 2.45f))
            val bzOut = gz(sideX, -(archDepth * 0.5f + 2.45f))
            m.addWroughtIronBrazier(bxOut, terrainY(bxOut, bzOut) + 1.45f, bzOut, rotY, wallMounted = false, scale = 1.12f)

            val bxIn = gx(sideX * 0.92f, archDepth * 0.5f + 1.15f)
            val bzIn = gz(sideX * 0.92f, archDepth * 0.5f + 1.15f)
            m.addWroughtIronBrazier(bxIn, terrainY(bxIn, bzIn) + 1.45f, bzIn, rotY, wallMounted = false, scale = 1.12f)
        }
    }

    /**
     * Terrain-hugging ultra-detailed stone curtain wall segment featuring:
     *  - True sloped battered cyclopean granite plinth (`FORTRESS_PLINTH`)
     *  - Projecting limestone water-table cordon molding (`FORTRESS_ASHLAR`)
     *  - Gently battered dressed ashlar curtain wall with continuous world-space UV tiling
     *  - Cantilevered stone parapet cornice + rhythmic paired carved corbel brackets
     *  - Recessed cobblestone rampart walkway (`MARKET_COBBLESTONE`) + continuous parapet curbs
     *  - Beveled coping-capped merlons with forged-iron arrow-slit loopholes (`SMELTER_IRON`)
     *  - Stepped tapered exterior stone buttresses with sloped drip caps & iron tie-anchor plates
     *  - Periodic flaming wrought-iron wall sconce braziers (`SMELTER_MOLTEN`)
     *  - Mudflat driven dark-oak timber piling cribbing with iron straps
     */
    private fun addCurtainWallSegment(
        m: WallMeshBuilder,
        a: WorldGeography.CitadelWallNode,
        b: WorldGeography.CitadelWallNode,
        segIndex: Int,
        uOffset: Float
    ) {
        val dx = b.x - a.x; val dz = b.z - a.z
        val segLen = hypot(dx, dz)
        if (segLen < 0.25f) return
        val rotY = atan2(dz, dx)
        val ay = terrainY(a.x, a.z)
        val by = terrainY(b.x, b.z)

        val wallH = CURTAIN_WALL_H
        val onMud = a.isMudflat || b.isMudflat
        val footDepth = if (onMud) 7.8f else 5.8f
        val tx = dx / segLen; val tz = dz / segLen
        val nx = -tz; val nz = tx

        // 1. Sloped battered cyclopean dark-granite talus foundation plinth (zero floating on slopes/mud!)
        m.addBatteredWallPrism(
            MatId.STONE_LIGHT,
            a.x, a.z, ay - footDepth, ay + 2.38f,
            b.x, b.z, by - footDepth, by + 2.38f,
            botHalfWidth = 3.16f, topHalfWidth = 2.32f,
            r = 0.94f, g = 0.93f, b = 0.90f,
            uvScale = 0.24f, uStart = uOffset,
            customMat = CustomWorldMat.FORTRESS_PLINTH,
            botAo = 0.72f, topAo = 0.97f
        )

        // 2. Projecting dressed limestone water-table cordon molding
        m.addBatteredWallPrism(
            MatId.STONE_LIGHT,
            a.x, a.z, ay + 2.30f, ay + 2.72f,
            b.x, b.z, by + 2.30f, by + 2.72f,
            botHalfWidth = 2.48f, topHalfWidth = 2.24f,
            r = 1.01f, g = 0.99f, b = 0.95f,
            uvScale = 0.34f, uStart = uOffset,
            customMat = CustomWorldMat.FORTRESS_ASHLAR,
            botAo = 0.80f, topAo = 1.05f, includeBottom = true
        )

        // 3. Main dressed ashlar limestone curtain wall (gently battered, continuous stone courses!)
        m.addBatteredWallPrism(
            MatId.STONE_LIGHT,
            a.x, a.z, ay + 2.66f, ay + wallH - 0.68f,
            b.x, b.z, by + 2.66f, by + wallH - 0.68f,
            botHalfWidth = 2.22f, topHalfWidth = 2.02f,
            r = 0.96f, g = 0.95f, b = 0.91f,
            uvScale = 0.26f, uStart = uOffset,
            customMat = CustomWorldMat.FORTRESS_ASHLAR,
            botAo = 0.85f, topAo = 1.02f
        )

        // 4. Cantilevered molded parapet cornice gallery overhang
        m.addBatteredWallPrism(
            MatId.STONE_LIGHT,
            a.x, a.z, ay + wallH - 0.72f, ay + wallH + 0.14f,
            b.x, b.z, by + wallH - 0.72f, by + wallH + 0.14f,
            botHalfWidth = 2.08f, topHalfWidth = 2.54f,
            r = 0.98f, g = 0.96f, b = 0.92f,
            uvScale = 0.32f, uStart = uOffset,
            customMat = CustomWorldMat.FORTRESS_ASHLAR,
            botAo = 0.72f, topAo = 1.04f, includeBottom = true
        )

        // 5. Recessed cobblestone rampart walkway (chemin de ronde) + continuous parapet curbs
        m.addBatteredWallPrism(
            MatId.STONE_LIGHT,
            a.x, a.z, ay + wallH + 0.10f, ay + wallH + 0.24f,
            b.x, b.z, by + wallH + 0.10f, by + wallH + 0.24f,
            botHalfWidth = 1.62f, topHalfWidth = 1.62f,
            r = 0.96f, g = 0.95f, b = 0.92f,
            uvScale = 0.42f, uStart = uOffset,
            customMat = CustomWorldMat.MARKET_COBBLESTONE,
            botAo = 0.94f, topAo = 1.00f
        )
        for (side in floatArrayOf(-1f, 1f)) {
            m.addBatteredWallPrism(
                MatId.STONE_LIGHT,
                a.x, a.z, ay + wallH + 0.12f, ay + wallH + 0.62f,
                b.x, b.z, by + wallH + 0.12f, by + wallH + 0.62f,
                botHalfWidth = 0.42f, topHalfWidth = 0.39f,
                r = 0.97f, g = 0.95f, b = 0.91f,
                uvScale = 0.34f, uStart = uOffset,
                latOffset = side * 2.08f,
                customMat = CustomWorldMat.FORTRESS_ASHLAR,
                botAo = 0.90f, topAo = 1.03f
            )
        }

        // 6. Rhythmic carved stone corbel brackets under the overhanging parapet (both faces)
        val corbelCount = max(1, (segLen / 2.65f).toInt())
        for (ci in 0 until corbelCount) {
            val t = (ci + 0.5f) / corbelCount
            val cx = a.x + dx * t
            val cz = a.z + dz * t
            val cy = ay + (by - ay) * t + wallH - 1.54f
            for (side in floatArrayOf(-1f, 1f)) {
                val px = cx + nx * side * 2.18f
                val pz = cz + nz * side * 2.18f
                m.addTaperedRotBox(
                    MatId.STONE_LIGHT, px, cy, pz,
                    wBot = 0.42f, dBot = 0.38f, wTop = 0.52f, dTop = 0.86f, h = 0.88f, rotY = rotY,
                    r = 0.95f, g = 0.93f, b = 0.89f,
                    uvScale = 0.40f, customMat = CustomWorldMat.FORTRESS_ASHLAR,
                    includeBottom = true, botAo = 0.72f, topAo = 0.98f
                )
            }
        }

        // 7. Beveled coping-capped merlons with forged-iron arrow-slit loopholes on both parapet edges
        val merlonCount = max(1, (segLen / 3.25f).toInt())
        for (k in 0 until merlonCount) {
            val t = (k + 0.5f) / merlonCount
            val mx = a.x + dx * t
            val mz = a.z + dz * t
            val my = ay + (by - ay) * t + wallH + 0.58f
            for (side in floatArrayOf(-1f, 1f)) {
                val px = mx + nx * side * 2.08f
                val pz = mz + nz * side * 2.08f
                m.addCopingMerlon(
                    px, my, pz,
                    w = 1.62f, h = 1.46f, d = 0.76f, rotY = rotY,
                    withLoophole = true
                )
            }
        }

        // 8. Stepped tapered exterior & interior stone buttresses every 2nd segment (plus mudflat pilings!)
        if (segIndex % 2 == 0) {
            val mx = (a.x + b.x) * 0.5f
            val mz = (a.z + b.z) * 0.5f
            val my = (ay + by) * 0.5f
            for (side in floatArrayOf(-1f, 1f)) {
                val bBaseX = mx + nx * side * 2.86f
                val bBaseZ = mz + nz * side * 2.86f
                // Heavy battered granite lower buttress pier
                m.addTaperedRotBox(
                    MatId.STONE_LIGHT, bBaseX, my - footDepth * 0.82f, bBaseZ,
                    wBot = 1.88f, dBot = 1.82f, wTop = 1.62f, dTop = 1.28f,
                    h = footDepth * 0.82f + 3.25f, rotY = rotY,
                    r = 0.92f, g = 0.91f, b = 0.88f,
                    uvScale = 0.25f, customMat = CustomWorldMat.FORTRESS_PLINTH,
                    botAo = 0.72f, topAo = 0.98f
                )
                // Sloped limestone set-off drip cap on lower buttress
                m.addTaperedRotBox(
                    MatId.STONE_LIGHT, mx + nx * side * 2.66f, my + 3.22f, mz + nz * side * 2.66f,
                    wBot = 1.72f, dBot = 1.42f, wTop = 1.46f, dTop = 0.88f,
                    h = 0.52f, rotY = rotY,
                    r = 1.02f, g = 1.00f, b = 0.95f,
                    uvScale = 0.34f, customMat = CustomWorldMat.FORTRESS_ASHLAR, includeBottom = true
                )
                // Dressed ashlar upper buttress pier
                val upH = wallH - 4.78f
                m.addTaperedRotBox(
                    MatId.STONE_LIGHT, mx + nx * side * 2.48f, my + 3.70f, mz + nz * side * 2.48f,
                    wBot = 1.44f, dBot = 1.04f, wTop = 1.28f, dTop = 0.72f,
                    h = upH, rotY = rotY,
                    r = 0.97f, g = 0.95f, b = 0.91f,
                    uvScale = 0.28f, customMat = CustomWorldMat.FORTRESS_ASHLAR,
                    botAo = 0.86f, topAo = 1.02f
                )
                // Upper sloped set-off weather cap
                m.addTaperedRotBox(
                    MatId.STONE_LIGHT, mx + nx * side * 2.40f, my + 3.70f + upH, mz + nz * side * 2.40f,
                    wBot = 1.38f, dBot = 0.82f, wTop = 1.18f, dTop = 0.36f,
                    h = 0.44f, rotY = rotY,
                    r = 1.03f, g = 1.01f, b = 0.96f,
                    uvScale = 0.36f, customMat = CustomWorldMat.FORTRESS_ASHLAR, includeBottom = true
                )
                // Forged wrought-iron masonry tie-anchor cross-plate bolted to the buttress face
                val tieX = mx + nx * side * 2.94f
                val tieZ = mz + nz * side * 2.94f
                val tieY = my + 5.15f
                m.addRotBox(
                    MatId.TIMBER_DARK, tieX, tieY, tieZ,
                    w = 0.16f, h = 1.02f, d = 0.14f, rotY = rotY,
                    r = 0.46f, g = 0.48f, b = 0.52f, customMat = CustomWorldMat.SMELTER_IRON
                )
                m.addRotBox(
                    MatId.TIMBER_DARK, tieX, tieY + 0.42f, tieZ,
                    w = 0.72f, h = 0.16f, d = 0.14f, rotY = rotY,
                    r = 0.46f, g = 0.48f, b = 0.52f, customMat = CustomWorldMat.SMELTER_IRON
                )
            }

            // Mudflat timber piling cribbing with horizontal oak brace & iron straps
            if (onMud) {
                for (side in floatArrayOf(-1f, 1f)) {
                    for (pOff in floatArrayOf(-1.15f, 1.15f)) {
                        val px = mx + tx * pOff + nx * side * 3.55f
                        val pz = mz + tz * pOff + nz * side * 3.55f
                        m.addPolygonalFrustum(
                            MatId.TIMBER_DARK, px, my - 4.5f, pz,
                            rBot = 0.38f, rTop = 0.32f, h = 6.2f,
                            sides = 6, rotY = rotY,
                            r = 0.72f, g = 0.63f, b = 0.52f, flatFaceted = false, capTop = true
                        )
                        m.addPolygonalFrustum(
                            MatId.TIMBER_DARK, px, my + 1.32f, pz,
                            rBot = 0.36f, rTop = 0.36f, h = 0.22f,
                            sides = 6, rotY = rotY,
                            r = 0.48f, g = 0.50f, b = 0.54f,
                            customMat = CustomWorldMat.SMELTER_IRON, flatFaceted = false
                        )
                    }
                    // Horizontal oak crib beam linking the pair of driven mudflat pilings
                    m.addRotBox(
                        MatId.TIMBER_DARK, mx + nx * side * 3.55f, my + 0.65f, mz + nz * side * 3.55f,
                        w = 2.85f, h = 0.36f, d = 0.38f, rotY = rotY,
                        r = 0.66f, g = 0.57f, b = 0.47f, includeBottom = true
                    )
                }
            }
        }

        // 9. Flaming wrought-iron wall sconce braziers every 4th segment (alternating faces)
        if (segIndex % 4 == 1) {
            val side = if ((segIndex / 4) % 2 == 0) 1f else -1f
            val mx = (a.x + b.x) * 0.5f + nx * side * 2.42f
            val mz = (a.z + b.z) * 0.5f + nz * side * 2.42f
            val my = (ay + by) * 0.5f + wallH - 1.75f
            m.addWroughtIronBrazier(mx, my, mz, rotY, wallMounted = true, scale = 0.92f)
        }

        // 10. Soft ground contact shadow strip
        m.addGroundShadow((a.x + b.x) * 0.5f, (a.z + b.z) * 0.5f, segLen * 0.56f, 3.95f, rotY)
    }

    private data class TowerPlacement(
        val x: Float,
        val z: Float,
        val rotY: Float,
        val isWaterBastion: Boolean,
        val isMudflat: Boolean,
        val useCopperRoof: Boolean,
        val waterDirAngle: Float
    )

    private data class GatePlacement(
        val x: Float,
        val z: Float,
        val rotY: Float,
        val isMudflat: Boolean
    )

    private data class WallObstacle(
        val x: Float,
        val z: Float,
        val clearRadius: Float
    )

    private data class SpanLayout(
        val span: WorldGeography.CitadelWallSpan,
        val gateSkipSegs: Set<Int>,
        val gates: List<GatePlacement>,
        val towers: List<TowerPlacement>
    )

    private data class WallLayout(
        val spans: List<SpanLayout>,
        val obstacles: List<WallObstacle>
    )

    /**
     * Single-source-of-truth layout solver for all bastion towers, water-abutment towers,
     * gatehouses, and active curtain wall segments so masonry geometry and stationed rampart
     * archers agree with 100% geometric exactness.
     */
    private fun computeWallLayout(plan: WorldGeography.CitadelWallPlan): WallLayout {
        val spanLayouts = ArrayList<SpanLayout>(plan.drySpans.size)
        val obstacles = ArrayList<WallObstacle>(48)
        var towerCounter = 0

        for (span in plan.drySpans) {
            val nodes = span.nodes
            if (nodes.size < 2) continue

            val gateIndices = HashSet<Int>()
            val gateSkipSegs = HashSet<Int>()
            for (i in nodes.indices) {
                if (nodes[i].isGate) {
                    gateIndices.add(i)
                    if (i - 1 >= 0) gateSkipSegs.add(i - 1)
                    if (i < nodes.size - 1) gateSkipSegs.add(i)
                }
            }

            val towers = ArrayList<TowerPlacement>(16)
            val gates = ArrayList<GatePlacement>(6)

            if (span.startsAtWater) {
                val n0 = nodes[0]; val n1 = nodes[1]
                val rot = atan2(n1.z - n0.z, n1.x - n0.x)
                val towardWater = rot + PI.toFloat()
                towers.add(TowerPlacement(n0.x, n0.z, rot, isWaterBastion = true, isMudflat = n0.isMudflat, useCopperRoof = true, waterDirAngle = towardWater))
                obstacles.add(WallObstacle(n0.x, n0.z, WATER_BASTION_CLEARANCE))
            }
            if (span.endsAtWater) {
                val nl = nodes[nodes.size - 1]; val np = nodes[nodes.size - 2]
                val rot = atan2(nl.z - np.z, nl.x - np.x)
                towers.add(TowerPlacement(nl.x, nl.z, rot, isWaterBastion = true, isMudflat = nl.isMudflat, useCopperRoof = true, waterDirAngle = rot))
                obstacles.add(WallObstacle(nl.x, nl.z, WATER_BASTION_CLEARANCE))
            }

            var distSinceTower = 0f
            for (i in 0 until nodes.size - 1) {
                val a = nodes[i]
                val b = nodes[i + 1]
                val segLen = hypot(b.x - a.x, b.z - a.z)

                if (i in gateIndices) {
                    val gateRot = if (a.outX * a.outX + a.outZ * a.outZ > 0.25f) {
                        atan2(a.outX, -a.outZ)
                    } else {
                        val prev = nodes[max(0, i - 1)]
                        val next = nodes[min(nodes.size - 1, i + 1)]
                        atan2(next.z - prev.z, next.x - prev.x)
                    }
                    gates.add(GatePlacement(a.x, a.z, gateRot, isMudflat = a.isMudflat))
                    obstacles.add(WallObstacle(a.x, a.z, GATEHOUSE_CLEARANCE))
                    distSinceTower = 0f
                }

                distSinceTower += segLen

                val nearEndpoint = (i < 3) || (i > nodes.size - 5)
                val nearGate = gateIndices.any { abs(it - (i + 1)) <= 3 }
                if (!nearEndpoint && !nearGate && i + 2 < nodes.size) {
                    val cNode = nodes[i + 2]
                    val ang1 = atan2(b.z - a.z, b.x - a.x)
                    val ang2 = atan2(cNode.z - b.z, cNode.x - b.x)
                    var dAng = abs(ang2 - ang1)
                    if (dAng > PI.toFloat()) dAng = TWO_PI - dAng
                    val sharpCorner = dAng > 0.36f && distSinceTower > 36f
                    if (distSinceTower >= 82f || sharpCorner) {
                        val avgRot = atan2(cNode.z - a.z, cNode.x - a.x)
                        towers.add(
                            TowerPlacement(
                                b.x, b.z, avgRot,
                                isWaterBastion = false,
                                isMudflat = b.isMudflat,
                                useCopperRoof = (towerCounter % 3 == 0),
                                waterDirAngle = avgRot
                            )
                        )
                        obstacles.add(WallObstacle(b.x, b.z, WATCHTOWER_CLEARANCE))
                        towerCounter++
                        distSinceTower = 0f
                    }
                }
            }

            spanLayouts.add(SpanLayout(span, gateSkipSegs, gates, towers))
        }

        return WallLayout(spanLayouts, obstacles)
    }

    /**
     * Computes evenly spaced, outward-facing Royal Archers stationed along the cobblestone
     * rampart walkway (`chemin de ronde`) of every unobstructed curtain wall stretch.
     *
     * Every archer is symmetrically centered within each curtain stretch between bastion towers
     * and gatehouses at ~[WALL_ARCHER_SPACING] intervals (approx. 4–5 archers per watchtower bay),
     * planted flush on the cobblestone deck (`gy + 8.34u`), and strictly clear of all towers/gates/water.
     */
    fun buildWallArcherPosts(plan: WorldGeography.CitadelWallPlan = WorldGeography.citadelWallPlan): List<WallArcherPost> {
        val layout = computeWallLayout(plan)
        val obstacles = layout.obstacles
        val posts = ArrayList<WallArcherPost>(144)

        data class SamplePt(
            val x: Float,
            val z: Float,
            val gy: Float,
            val outX: Float,
            val outZ: Float,
            val arcS: Float
        )

        fun isClearOfObstacles(px: Float, pz: Float): Boolean {
            for (obs in obstacles) {
                val dx = px - obs.x
                val dz = pz - obs.z
                if (dx * dx + dz * dz < obs.clearRadius * obs.clearRadius) return false
            }
            return true
        }

        var stretchId = 0
        fun emitStretch(pts: List<SamplePt>) {
            if (pts.size < 2) return
            val totalLen = pts.last().arcS
            if (totalLen < 8.0f) return
            val count = max(1, (totalLen / WALL_ARCHER_SPACING).roundToInt())
            val step = totalLen / count.toFloat()
            val curStretchId = stretchId++

            var cursor = 0
            for (k in 0 until count) {
                val targetS = (k + 0.5f) * step
                while (cursor + 1 < pts.size - 1 && pts[cursor + 1].arcS < targetS) {
                    cursor++
                }
                val p0 = pts[cursor]
                val p1 = pts[min(cursor + 1, pts.size - 1)]
                val segS = max(1e-4f, p1.arcS - p0.arcS)
                val f = ((targetS - p0.arcS) / segS).coerceIn(0f, 1f)

                val cx = p0.x + (p1.x - p0.x) * f
                val cz = p0.z + (p1.z - p0.z) * f
                val gy = p0.gy + (p1.gy - p0.gy) * f
                val rawOx = p0.outX + (p1.outX - p0.outX) * f
                val rawOz = p0.outZ + (p1.outZ - p0.outZ) * f
                val oLen = max(1e-4f, hypot(rawOx, rawOz))
                val outX = rawOx / oLen
                val outZ = rawOz / oLen

                val idx = posts.size
                posts.add(
                    WallArcherPost(
                        x = cx + outX * WALL_ARCHER_OUTWARD_OFFSET,
                        y = gy + WALKWAY_DECK_Y_OFFSET,
                        z = cz + outZ * WALL_ARCHER_OUTWARD_OFFSET,
                        yaw = atan2(outX, outZ),
                        outX = outX,
                        outZ = outZ,
                        phase = idx * 1.37f + 0.35f,
                        style = idx % 4,
                        stretchId = curStretchId
                    )
                )
            }
        }

        val currentStretch = ArrayList<SamplePt>(180)
        for (sl in layout.spans) {
            val nodes = sl.span.nodes
            val gateSkipSegs = sl.gateSkipSegs
            currentStretch.clear()

            for (i in 0 until nodes.size - 1) {
                if (i in gateSkipSegs) {
                    if (currentStretch.isNotEmpty()) {
                        emitStretch(currentStretch)
                        currentStretch.clear()
                    }
                    continue
                }
                val a = nodes[i]
                val b = nodes[i + 1]
                val dx = b.x - a.x
                val dz = b.z - a.z
                val segLen = hypot(dx, dz)
                if (segLen < 0.25f) continue

                val ay = terrainY(a.x, a.z)
                val by = terrainY(b.x, b.z)

                // Exact outward normal perpendicular to this curtain wall segment
                var segOutX = -dz / segLen
                var segOutZ = dx / segLen
                val avgNodeOutX = a.outX + b.outX
                val avgNodeOutZ = a.outZ + b.outZ
                if (segOutX * avgNodeOutX + segOutZ * avgNodeOutZ < 0f) {
                    segOutX = -segOutX
                    segOutZ = -segOutZ
                }

                val subSteps = max(2, (segLen / 0.5f).roundToInt())
                for (si in 0..subSteps) {
                    if (si == 0 && currentStretch.isNotEmpty()) continue
                    val t = si.toFloat() / subSteps
                    val px = a.x + dx * t
                    val pz = a.z + dz * t
                    val pgy = ay + (by - ay) * t
                    if (isClearOfObstacles(px, pz)) {
                        val arcS = if (currentStretch.isEmpty()) {
                            0f
                        } else {
                            val prev = currentStretch.last()
                            prev.arcS + hypot(px - prev.x, pz - prev.z)
                        }
                        currentStretch.add(SamplePt(px, pz, pgy, segOutX, segOutZ, arcS))
                    } else if (currentStretch.isNotEmpty()) {
                        emitStretch(currentStretch)
                        currentStretch.clear()
                    }
                }
            }
            if (currentStretch.isNotEmpty()) {
                emitStretch(currentStretch)
                currentStretch.clear()
            }
        }

        return posts
    }

    fun buildCitadelWall(): WorldFortressWallData {
        val plan = WorldGeography.citadelWallPlan
        val layout = computeWallLayout(plan)
        val m = WallMeshBuilder()

        for (sl in layout.spans) {
            val nodes = sl.span.nodes
            val gateSkipSegs = sl.gateSkipSegs

            // 1. Build all monumental Water-Abutment & Periodic Octagonal Bastion Towers
            for (tw in sl.towers) {
                addBastionTower(
                    m, tw.x, tw.z, tw.rotY,
                    isWaterBastion = tw.isWaterBastion,
                    isMudflat = tw.isMudflat,
                    useCopperRoof = tw.useCopperRoof,
                    waterDirAngle = tw.waterDirAngle
                )
            }

            // 2. Build all Grand Twin-Tower Vaulted Gatehouses
            for (gt in sl.gates) {
                addGrandGatehouse(m, gt.x, gt.z, gt.rotY, isMudflat = gt.isMudflat)
            }

            // 3. Build continuous curtain wall segments with tight per-section chunk flushing
            var uOffset = 0f
            for (i in 0 until nodes.size - 1) {
                val a = nodes[i]
                val b = nodes[i + 1]
                val segLen = hypot(b.x - a.x, b.z - a.z)
                if (i !in gateSkipSegs) {
                    addCurtainWallSegment(m, a, b, i, uOffset)
                }
                uOffset += segLen
                if (i > 0 && i % 12 == 0) {
                    m.flushChunk()
                }
            }
            m.flushChunk()
        }

        return m.build()
    }
}
