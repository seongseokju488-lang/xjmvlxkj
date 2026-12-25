package com.example.anno3d

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

data class WorldGlassworksData(
    val matChunks: List<WorldMatChunk>,
    val shadowVerts: FloatArray,
    val waterVerts: FloatArray
)

/**
 * Ultra-Detailed Anno 1800 Grand Glassworks & Crystal Foundry ("아노 유리 제작소")
 *
 * Sited on the sunlit NE Artisan Boulevard at (GLASSWORKS_X = 208, GLASSWORKS_Z = -96),
 * immediately east of the Pottery Workshop and south of the Silkworm Farm, strictly outside
 * the locked ±72 x ±62 village. Scaled by OUTER_LANDMARK_SCALE so 아노 시청 (Town Hall)
 * remains the largest and tallest landmark in the entire world.
 *
 * Features:
 * 1. Fan-laid cobblestone courtyard (`MARKET_COBBLESTONE`) & Flemish-brick low perimeter wall with iron lanterns
 * 2. Victorian red-brick Glassblowing Hall (`유리 용해·블로잉 본관`) with limestone quoins, mansard slate roof,
 *    full-length wrought-iron & aqua-glass clerestory skylight monitor, tall arched crystal windows, and glowing glory-hole furnace
 * 3. Signature European Conical Brick Glasshouse Furnace Cone (`원뿔형 대형 유리 용해 가마 굴뚝`) encircled by iron tension hoops
 *    + twin brick Annealing Lehr ovens (`서냉 가마`) behind the main hall
 * 4. Raw Silica Sand & Limestone Flux Storage Shed (`규사·석회석 원료고`) filled with refined golden-white silica sand
 * 5. Open-air Glassblowing & Marvering Veranda (`유리 블로잉 작업장`) with striped linen awning, stone marver benches,
 *    glowing molten-glass blowpipes, and live-water Stone Quenching Trough (`유리 냉각 수조`)
 * 6. Ornate Crystal & Stained-Glass Conservatory Gallery (`완성 유리·스테인드글라스 진열관`) showcasing stacked plate-glass
 *    A-frame racks, vivid ruby/sapphire/emerald/amber stained-glass rose panels, and blown-glass decanters & bottles
 * 7. 4-wheeled Glass-Pane Delivery Wagon fitted with vertical A-frame crystal sheet rack & packing crates
 * 8. 8 sculpted Anno-scale master glassmakers & apprentices working the furnace, marver benches, silica bay & glazing gallery
 */
object WorldGlassworksBuilder {

    private const val TWO_PI = (PI * 2.0).toFloat()

    private fun groundY(px: Float, pz: Float): Float = WorldGeography.renderedTerrainY(px, pz)

    fun buildGlassworks(): WorldGlassworksData {
        val ox = WorldGeography.GLASSWORKS_X
        val oz = WorldGeography.GLASSWORKS_Z
        val mb = WorldTextileCommon.TextileMeshBuilder(ox, oz)

        fun wy(lx: Float, lz: Float): Float = groundY(ox + lx, oz + lz)

        /** 3D structural rod/pipe/brace between two world points. */
        fun addRodW(
            mat: MatId,
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            rad: Float,
            sr: Float = 1f, sg: Float = 1f, sb: Float = 1f,
            custom: CustomWorldMat = CustomWorldMat.NONE
        ) {
            val dx = x1 - x0; val dy = y1 - y0; val dz = z1 - z0
            val len = sqrt(dx * dx + dy * dy + dz * dz)
            if (len < 1e-4f) return
            val dirX = dx / len; val dirY = dy / len; val dirZ = dz / len
            val upX = if (kotlin.math.abs(dirY) > 0.92f) 1f else 0f
            val upY = if (kotlin.math.abs(dirY) > 0.92f) 0f else 1f
            var px = -dirZ * upY
            var py = dirZ * upX
            var pz = dirX * upY - dirY * upX
            val pLen = max(1e-5f, sqrt(px * px + py * py + pz * pz))
            px = (px / pLen) * rad; py = (py / pLen) * rad; pz = (pz / pLen) * rad
            var qx = dirY * pz - dirZ * py
            var qy = dirZ * px - dirX * pz
            var qz = dirX * py - dirY * px
            val qLen = max(1e-5f, sqrt(qx * qx + qy * qy + qz * qz))
            qx = (qx / qLen) * rad; qy = (qy / qLen) * rad; qz = (qz / qLen) * rad

            val c0 = arrayOf(
                floatArrayOf(x0 - px - qx, y0 - py - qy, z0 - pz - qz),
                floatArrayOf(x0 + px - qx, y0 + py - qy, z0 + pz - qz),
                floatArrayOf(x0 + px + qx, y0 + py + qy, z0 + pz + qz),
                floatArrayOf(x0 - px + qx, y0 - py + qy, z0 - pz + qz)
            )
            val c1 = arrayOf(
                floatArrayOf(x1 - px - qx, y1 - py - qy, z1 - pz - qz),
                floatArrayOf(x1 + px - qx, y1 + py - qy, z1 + pz - qz),
                floatArrayOf(x1 + px + qx, y1 + py + qy, z1 + pz + qz),
                floatArrayOf(x1 - px + qx, y1 - py + qy, z1 - pz + qz)
            )
            val uvL = max(0.35f, len * 0.45f)
            for (i in 0 until 4) {
                val j = (i + 1) % 4
                val sh = if (i % 2 == 0) 1.0f else 0.90f
                mb.addQuadW(
                    mat,
                    c0[i][0], c0[i][1], c0[i][2],
                    c0[j][0], c0[j][1], c0[j][2],
                    c1[j][0], c1[j][1], c1[j][2],
                    c1[i][0], c1[i][1], c1[i][2],
                    0f, 0f, 1f, uvL,
                    sr * sh, sg * sh, sb * sh, custom = custom
                )
            }
        }

        // =====================================================================
        // 1. FAN-LAID COBBLESTONE COURTYARD & FLEMISH-BRICK PERIMETER WALL
        // =====================================================================
        run {
            val halfW = 20.8f; val halfD = 16.8f
            val cols = 10; val rows = 8
            val dx = (halfW * 2f) / cols; val dz = (halfD * 2f) / rows
            for (iz in 0 until rows) {
                val lz0 = -halfD + iz * dz; val lz1 = lz0 + dz
                for (ix in 0 until cols) {
                    val lx0 = -halfW + ix * dx; val lx1 = lx0 + dx
                    mb.addQuadW(
                        MatId.STONE_LIGHT,
                        ox + lx0, wy(lx0, lz0) + 0.06f, oz + lz0,
                        ox + lx0, wy(lx0, lz1) + 0.06f, oz + lz1,
                        ox + lx1, wy(lx1, lz1) + 0.06f, oz + lz1,
                        ox + lx1, wy(lx1, lz0) + 0.06f, oz + lz0,
                        0f, 0f, dx * 0.34f, dz * 0.34f,
                        0.92f, 0.90f, 0.86f,
                        custom = CustomWorldMat.MARKET_COBBLESTONE
                    )
                }
            }

            // Perimeter low Flemish-brick walls with limestone coping & open West, North, South artisan gates
            fun brickWallX(xA: Float, xB: Float, lz: Float) {
                val segs = max(1, ((xB - xA) / 5.2f).toInt())
                val step = (xB - xA) / segs
                for (i in 0 until segs) {
                    val cx = xA + (i + 0.5f) * step
                    val y = wy(cx, lz)
                    mb.addBoxW(MatId.WALL_BRICK, ox + cx, y - 0.14f, oz + lz, step + 0.08f, 1.05f, 0.44f, 0.94f, 0.88f, 0.82f, custom = CustomWorldMat.MARKET_BRICK)
                    mb.addBoxW(MatId.STONE_LIGHT, ox + cx, y + 0.89f, oz + lz, step + 0.16f, 0.16f, 0.56f, 0.92f, 0.90f, 0.84f, custom = CustomWorldMat.PALACE_LIMESTONE)
                }
            }
            fun brickWallZ(zA: Float, zB: Float, lx: Float) {
                val segs = max(1, ((zB - zA) / 5.2f).toInt())
                val step = (zB - zA) / segs
                for (i in 0 until segs) {
                    val cz = zA + (i + 0.5f) * step
                    val y = wy(lx, cz)
                    mb.addBoxW(MatId.WALL_BRICK, ox + lx, y - 0.14f, oz + cz, 0.44f, 1.05f, step + 0.08f, 0.94f, 0.88f, 0.82f, custom = CustomWorldMat.MARKET_BRICK)
                    mb.addBoxW(MatId.STONE_LIGHT, ox + lx, y + 0.89f, oz + cz, 0.56f, 0.16f, step + 0.16f, 0.92f, 0.90f, 0.84f, custom = CustomWorldMat.PALACE_LIMESTONE)
                }
            }
            val gateH = 2.8f
            brickWallX(-halfW, -gateH, -halfD); brickWallX(gateH, halfW, -halfD) // North gate -> Silkworm Farm
            brickWallX(-halfW, -gateH, halfD); brickWallX(gateH, halfW, halfD)   // South gate
            brickWallZ(-halfD, -gateH, -halfW); brickWallZ(gateH, halfD, -halfW) // West gate -> Pottery Workshop
            brickWallZ(-halfD, halfD, halfW)                                      // Solid East wall

            // Gate pillars crowned with luminous aqua-crystal glassmaker's globe lanterns!
            val gatePosts = arrayOf(
                floatArrayOf(-halfW, -gateH), floatArrayOf(-halfW, gateH),
                floatArrayOf(-gateH, -halfD), floatArrayOf(gateH, -halfD),
                floatArrayOf(-gateH, halfD), floatArrayOf(gateH, halfD)
            )
            for (gp in gatePosts) {
                val gy = wy(gp[0], gp[1])
                mb.addBoxW(MatId.STONE_LIGHT, ox + gp[0], gy - 0.14f, oz + gp[1], 0.84f, 2.05f, 0.84f, 0.92f, 0.90f, 0.84f, custom = CustomWorldMat.PALACE_LIMESTONE)
                mb.addBoxW(MatId.ROOF_SLATE, ox + gp[0], gy + 1.91f, oz + gp[1], 0.62f, 0.14f, 0.62f, 0.24f, 0.26f, 0.29f)
                // Sparkling faceted stained-glass lantern globe
                mb.addEllipsoidW(MatId.CANVAS_COLOR, ox + gp[0], gy + 2.34f, oz + gp[1], 0.30f, 0.34f, 0.30f, 4, 7, 0.72f, 0.95f, 1.00f)
                mb.addCylinderW(MatId.ROOF_COPPER, ox + gp[0], gy + 2.64f, oz + gp[1], 0.32f, 0.05f, 0.26f, 6, 0.28f, 0.64f, 0.56f, capTop = false)
            }
        }

        // =====================================================================
        // 2. VICTORIAN BRICK & CLERESTORY SKYLIGHT GLASSBLOWING HALL ("유리 제작 본관")
        // Center at (-2.4, -4.6), footprint 14.8 x 9.6, peak height ~9.2m
        // =====================================================================
        run {
            val hx = -2.4f; val hz = -4.6f
            val hy = wy(hx, hz)
            val hw = 14.8f; val hd = 9.6f
            mb.addShadowQuad(hx, hz, 8.8f, 6.4f)

            // Raised limestone ashlar foundation plinth
            mb.addBoxW(MatId.STONE_LIGHT, ox + hx, hy - 0.35f, oz + hz, hw + 0.65f, 1.02f, hd + 0.65f, 0.92f, 0.90f, 0.84f, custom = CustomWorldMat.PALACE_LIMESTONE)
            // Grand Flemish-bond red-ochre brick hall walls (height = 4.65m)
            mb.addBoxW(MatId.WALL_BRICK, ox + hx, hy + 0.65f, oz + hz, hw, 4.65f, hd, 0.94f, 0.87f, 0.80f, custom = CustomWorldMat.MARKET_BRICK)
            // Limestone mid-band stringcourse & cornice entablature
            mb.addBoxW(MatId.STONE_LIGHT, ox + hx, hy + 2.95f, oz + hz, hw + 0.22f, 0.22f, hd + 0.22f, 0.94f, 0.92f, 0.86f, custom = CustomWorldMat.PALACE_LIMESTONE)
            mb.addBoxW(MatId.STONE_LIGHT, ox + hx, hy + 5.18f, oz + hz, hw + 0.42f, 0.32f, hd + 0.42f, 0.94f, 0.92f, 0.86f, custom = CustomWorldMat.PALACE_LIMESTONE)

            // Crisp alternating limestone corner quoins + brick pilasters
            for (sx in floatArrayOf(-hw * 0.5f, hw * 0.5f)) {
                for (sz in floatArrayOf(-hd * 0.5f, hd * 0.5f)) {
                    mb.addBoxW(MatId.STONE_LIGHT, ox + hx + sx, hy + 0.65f, oz + hz + sz, 0.62f, 4.65f, 0.62f, 0.94f, 0.92f, 0.86f, custom = CustomWorldMat.PALACE_LIMESTONE)
                }
            }

            // TALL ARCHED CRYSTAL-GLASS FACTORY WINDOWS (4 bays along Front +Z & Rear -Z, 2 bays along East +X)
            for (bi in 0 until 4) {
                val wxL = hx - 4.8f + bi * 3.2f
                // Front (+Z) multi-pane shimmering sky-cyan glass windows
                for (sideZ in floatArrayOf(hd * 0.5f + 0.04f, -hd * 0.5f - 0.04f)) {
                    val isFront = sideZ > 0f
                    val winZ = oz + hz + sideZ
                    // Limestone window sill & top lintel arch
                    mb.addBoxW(MatId.STONE_LIGHT, ox + wxL, hy + 1.38f, winZ, 1.92f, 0.18f, 0.22f, 0.94f, 0.92f, 0.86f, custom = CustomWorldMat.PALACE_LIMESTONE)
                    mb.addBoxW(MatId.STONE_LIGHT, ox + wxL, hy + 4.46f, winZ, 1.98f, 0.24f, 0.24f, 0.94f, 0.92f, 0.86f, custom = CustomWorldMat.PALACE_LIMESTONE)
                    // Sparkling aqua-crystal window glass pane (warm amber glow on left furnace bay, sunlit sky-cyan on right bays!)
                    val gr = if (isFront && bi == 0) 1.00f else 0.66f
                    val gg = if (isFront && bi == 0) 0.66f else 0.90f
                    val gb = if (isFront && bi == 0) 0.24f else 0.98f
                    mb.addBoxW(MatId.CANVAS_COLOR, ox + wxL, hy + 1.56f, winZ, 1.66f, 2.90f, 0.12f, gr, gg, gb)
                    // Dark wrought-iron industrial window mullions (vertical + 2 horizontal bars)
                    mb.addBoxW(MatId.ROOF_SLATE, ox + wxL, hy + 1.56f, winZ, 0.09f, 2.90f, 0.17f, 0.22f, 0.24f, 0.28f)
                    mb.addBoxW(MatId.ROOF_SLATE, ox + wxL, hy + 2.52f, winZ, 1.68f, 0.09f, 0.17f, 0.22f, 0.24f, 0.28f)
                    mb.addBoxW(MatId.ROOF_SLATE, ox + wxL, hy + 3.48f, winZ, 1.68f, 0.09f, 0.17f, 0.22f, 0.24f, 0.28f)
                }
            }
            // East (+X) twin grand arched stained-glass showroom windows facing the Display Pavilion
            for (wzOff in floatArrayOf(-2.2f, 2.2f)) {
                val wxE = ox + hx + hw * 0.5f + 0.04f
                val wzE = oz + hz + wzOff
                mb.addBoxW(MatId.STONE_LIGHT, wxE, hy + 1.38f, wzE, 0.22f, 0.18f, 2.15f, 0.94f, 0.92f, 0.86f, custom = CustomWorldMat.PALACE_LIMESTONE)
                mb.addBoxW(MatId.CANVAS_COLOR, wxE, hy + 1.56f, wzE, 0.12f, 2.90f, 1.85f, 0.68f, 0.92f, 1.00f)
                // Stained-glass colored top transom strips (sapphire & ruby)
                mb.addBoxW(MatId.CANVAS_COLOR, wxE + 0.02f, hy + 3.85f, wzE, 0.13f, 0.58f, 1.78f, if (wzOff < 0f) 0.28f else 0.90f, if (wzOff < 0f) 0.56f else 0.28f, if (wzOff < 0f) 0.98f else 0.38f)
                mb.addBoxW(MatId.ROOF_SLATE, wxE, hy + 1.56f, wzE, 0.17f, 2.90f, 0.09f, 0.22f, 0.24f, 0.28f)
            }

            // Double arched wrought-iron & oak workshop doors on South facade (+Z)
            mb.addBoxW(MatId.STONE_LIGHT, ox + hx + 0.4f, hy + 0.65f, oz + hz + hd * 0.5f + 0.08f, 3.05f, 3.15f, 0.26f, 0.92f, 0.90f, 0.84f, custom = CustomWorldMat.PALACE_LIMESTONE)
            mb.addBoxW(MatId.TIMBER_DARK, ox + hx + 0.4f, hy + 0.68f, oz + hz + hd * 0.5f + 0.12f, 2.55f, 2.85f, 0.20f, 0.40f, 0.28f, 0.18f)
            // Glowing glass transom fanlight above the doors
            mb.addBoxW(MatId.CANVAS_COLOR, ox + hx + 0.4f, hy + 3.08f, oz + hz + hd * 0.5f + 0.14f, 2.45f, 0.55f, 0.16f, 1.00f, 0.84f, 0.46f)

            // GLOWING MOLTEN GLASS GLORY-HOLE FURNACE ALCOVE visible on the West-South side of the hall!
            val glX = ox + hx - 4.8f; val glZ = oz + hz + hd * 0.5f + 0.45f
            mb.addBoxW(MatId.WALL_BRICK, glX, hy + 0.65f, glZ, 2.75f, 2.55f, 1.15f, 0.86f, 0.72f, 0.64f, custom = CustomWorldMat.MARKET_BRICK)
            mb.addBoxW(MatId.STONE_LIGHT, glX, hy + 3.18f, glZ, 2.95f, 0.22f, 1.30f, 0.88f, 0.86f, 0.80f, custom = CustomWorldMat.PALACE_LIMESTONE)
            // Incandescent glowing molten glass hearth mouth (white-gold core + fiery orange halo)
            mb.addBoxW(MatId.CANVAS_COLOR, glX, hy + 1.18f, glZ + 0.56f, 1.48f, 1.28f, 0.14f, 1.00f, 0.46f, 0.08f)
            mb.addBoxW(MatId.CANVAS_COLOR, glX, hy + 1.38f, glZ + 0.62f, 0.92f, 0.82f, 0.10f, 1.00f, 0.86f, 0.34f)

            // MANSARD SLATE GABLE ROOF + SIGNATURE RAISED AQUA-GLASS CLERESTORY SKYLIGHT MONITOR!
            val roofY = hy + 5.42f
            val roofW = hw + 0.95f; val roofD = hd + 0.95f
            val monW = 11.4f; val monD = 3.6f; val monBotY = roofY + 2.05f; val monTopY = monBotY + 1.35f
            // Lower pitched mansard-slate roof slopes rising to the clerestory base
            mb.addQuadW(
                MatId.ROOF_SLATE,
                ox + hx - roofW * 0.5f, roofY, oz + hz + roofD * 0.5f,
                ox + hx + roofW * 0.5f, roofY, oz + hz + roofD * 0.5f,
                ox + hx + monW * 0.5f + 1.8f, monBotY, oz + hz + monD * 0.5f,
                ox + hx - monW * 0.5f - 1.8f, monBotY, oz + hz + monD * 0.5f,
                0f, 0f, 5.2f, 2.2f, 0.58f, 0.62f, 0.68f, custom = CustomWorldMat.PALACE_MANSARD, doubleSided = true
            )
            mb.addQuadW(
                MatId.ROOF_SLATE,
                ox + hx + roofW * 0.5f, roofY, oz + hz - roofD * 0.5f,
                ox + hx - roofW * 0.5f, roofY, oz + hz - roofD * 0.5f,
                ox + hx - monW * 0.5f - 1.8f, monBotY, oz + hz - monD * 0.5f,
                ox + hx + monW * 0.5f + 1.8f, monBotY, oz + hz - monD * 0.5f,
                0f, 0f, 5.2f, 2.2f, 0.52f, 0.56f, 0.62f, custom = CustomWorldMat.PALACE_MANSARD, doubleSided = true
            )
            // East & West hipped slate roof end slopes
            mb.addQuadW(
                MatId.ROOF_SLATE,
                ox + hx + roofW * 0.5f, roofY, oz + hz + roofD * 0.5f,
                ox + hx + roofW * 0.5f, roofY, oz + hz - roofD * 0.5f,
                ox + hx + monW * 0.5f + 1.8f, monBotY, oz + hz - monD * 0.5f,
                ox + hx + monW * 0.5f + 1.8f, monBotY, oz + hz + monD * 0.5f,
                0f, 0f, 3.4f, 2.2f, 0.55f, 0.59f, 0.65f, custom = CustomWorldMat.PALACE_MANSARD, doubleSided = true
            )
            mb.addQuadW(
                MatId.ROOF_SLATE,
                ox + hx - roofW * 0.5f, roofY, oz + hz - roofD * 0.5f,
                ox + hx - roofW * 0.5f, roofY, oz + hz + roofD * 0.5f,
                ox + hx - monW * 0.5f - 1.8f, monBotY, oz + hz + monD * 0.5f,
                ox + hx - monW * 0.5f - 1.8f, monBotY, oz + hz - monD * 0.5f,
                0f, 0f, 3.4f, 2.2f, 0.55f, 0.59f, 0.65f, custom = CustomWorldMat.PALACE_MANSARD, doubleSided = true
            )
            // Clerestory Glass Skylight Monitor Walls (sparkling aquamarine crystal panes + wrought-iron ribs!)
            mb.addBoxW(MatId.CANVAS_COLOR, ox + hx, monBotY - 0.04f, oz + hz, monW, 1.38f, monD, 0.72f, 0.94f, 1.00f)
            for (ri in 0..6) {
                val rx = ox + hx - monW * 0.5f + ri * (monW / 6f)
                mb.addBoxW(MatId.ROOF_SLATE, rx, monBotY - 0.04f, oz + hz + monD * 0.5f, 0.14f, 1.40f, 0.16f, 0.20f, 0.23f, 0.27f)
                mb.addBoxW(MatId.ROOF_SLATE, rx, monBotY - 0.04f, oz + hz - monD * 0.5f, 0.14f, 1.40f, 0.16f, 0.20f, 0.23f, 0.27f)
            }
            // Pitched crystal-glass & copper-ridge skylight roof crowning the clerestory monitor!
            mb.addGableRoofW(
                roofMat = MatId.CANVAS_COLOR,
                gableMat = MatId.CANVAS_COLOR,
                cx = ox + hx, y0 = monTopY, cz = oz + hz,
                w = monW + 0.55f, d = monD + 0.55f, ridgeH = 1.05f,
                ridgeAlongX = true,
                sr = 0.76f, sg = 0.96f, sb = 1.00f,
                gr = 0.72f, gg = 0.94f, gb = 1.00f
            )
            // Copper ridge cresting & gilded finials along the crystal skylight ridge
            mb.addBoxW(MatId.ROOF_COPPER, ox + hx, monTopY + 1.00f, oz + hz, monW + 0.65f, 0.22f, 0.24f, 0.28f, 0.64f, 0.56f)
            for (fx in floatArrayOf(-monW * 0.48f, 0f, monW * 0.48f)) {
                mb.addCylinderW(MatId.STONE_LIGHT, ox + hx + fx, monTopY + 1.20f, oz + hz, 0.08f, 0.02f, 0.62f, 6, 0.98f, 0.84f, 0.36f, custom = CustomWorldMat.PALACE_GOLD)
            }
        }

        // =====================================================================
        // 3. SIGNATURE CONICAL BRICK GLASSHOUSE FURNACE CONE ("원뿔형 유리 용해 가마 굴뚝")
        // Center at (-13.2, -4.6), total peak ~12.4m (iconic European glasshouse silhouette, well < Town Hall!)
        // =====================================================================
        run {
            val cx = -13.2f; val cz = -4.6f
            val cy = wy(cx, cz)
            mb.addShadowQuad(cx, cz, 4.6f, 4.6f)

            // Octagonal limestone furnace pedestal
            mb.addCylinderW(MatId.STONE_LIGHT, ox + cx, cy - 0.30f, oz + cz, 3.85f, 3.55f, 1.25f, 10, 0.90f, 0.88f, 0.82f, custom = CustomWorldMat.PALACE_LIMESTONE)
            // Lower flared brick glasshouse furnace dome base (y = 0.90..4.25m)
            mb.addCylinderW(MatId.WALL_BRICK, ox + cx, cy + 0.90f, oz + cz, 3.45f, 2.38f, 3.35f, 10, 0.94f, 0.84f, 0.76f, capTop = false, custom = CustomWorldMat.MARKET_BRICK)
            // Upper tapered conical brick glass-furnace chimney tower (y = 4.20..11.45m)
            mb.addCylinderW(MatId.WALL_BRICK, ox + cx, cy + 4.20f, oz + cz, 2.38f, 1.08f, 7.25f, 10, 0.92f, 0.82f, 0.74f, capTop = true, custom = CustomWorldMat.MARKET_BRICK)

            // 4 Forged-iron tension hoop bands reinforcing the brick glass cone
            val hoopHeights = floatArrayOf(2.4f, 4.3f, 6.8f, 9.2f)
            val hoopRads = floatArrayOf(3.04f, 2.42f, 1.96f, 1.52f)
            for (i in hoopHeights.indices) {
                mb.addCylinderW(MatId.ROOF_SLATE, ox + cx, cy + hoopHeights[i], oz + cz, hoopRads[i], hoopRads[i], 0.22f, 10, 0.22f, 0.24f, 0.27f, capTop = false)
            }
            // Limestone cornice collar & copper-iron spark arrestor crown at peak (~12.4m)
            mb.addCylinderW(MatId.STONE_LIGHT, ox + cx, cy + 11.35f, oz + cz, 1.26f, 1.32f, 0.38f, 10, 0.92f, 0.90f, 0.84f, custom = CustomWorldMat.PALACE_LIMESTONE)
            mb.addCylinderW(MatId.ROOF_SLATE, ox + cx, cy + 11.72f, oz + cz, 0.96f, 0.96f, 0.56f, 8, 0.20f, 0.22f, 0.24f)
            // Glowing furnace mouth arches on South (+Z) and East (+X, connecting to hall)
            mb.addBoxW(MatId.STONE_LIGHT, ox + cx, cy + 0.92f, oz + cz + 3.15f, 2.05f, 2.10f, 0.65f, 0.90f, 0.88f, 0.82f, custom = CustomWorldMat.PALACE_LIMESTONE)
            mb.addBoxW(MatId.CANVAS_COLOR, ox + cx, cy + 1.15f, oz + cz + 3.45f, 1.35f, 1.48f, 0.14f, 1.00f, 0.52f, 0.10f)
            mb.addBoxW(MatId.CANVAS_COLOR, ox + cx, cy + 1.35f, oz + cz + 3.50f, 0.82f, 0.92f, 0.10f, 1.00f, 0.88f, 0.38f)
            // Brick furnace flue bridge connecting the glass cone directly into the main Glassblowing Hall
            mb.addBoxW(MatId.WALL_BRICK, ox - 10.4f, cy + 0.85f, oz + cz, 2.85f, 3.25f, 2.65f, 0.92f, 0.84f, 0.76f, custom = CustomWorldMat.MARKET_BRICK)

            // Twin brick Annealing Lehr Ovens ("서냉 가마") tucked neatly along the north-rear of the hall
            for (ai in 0 until 2) {
                val ax = -6.8f + ai * 5.2f; val az = -11.4f
                val ay = wy(ax, az)
                mb.addShadowQuad(ax, az, 2.2f, 1.8f)
                mb.addBoxW(MatId.WALL_BRICK, ox + ax, ay - 0.14f, oz + az, 3.65f, 2.15f, 2.75f, 0.92f, 0.82f, 0.74f, custom = CustomWorldMat.MARKET_BRICK)
                mb.addHorizontalCylinderW(MatId.WALL_BRICK, ox + ax, ay + 2.02f, oz + az, 1.25f, 3.72f, alongX = true, segs = 8, sr = 0.86f, sg = 0.48f, sb = 0.32f)
                // Iron annealing oven door + glowing warm amber vent slit
                mb.addBoxW(MatId.ROOF_SLATE, ox + ax, ay + 0.52f, oz + az - 1.40f, 1.35f, 1.25f, 0.14f, 0.24f, 0.26f, 0.28f)
                mb.addBoxW(MatId.CANVAS_COLOR, ox + ax, ay + 1.02f, oz + az - 1.45f, 0.78f, 0.24f, 0.08f, 1.00f, 0.62f, 0.16f)
            }
        }

        // =====================================================================
        // 4. SILICA SAND & LIMESTONE FLUX STORAGE SHED ("규사·석회석 원료 저장소")
        // Center at (-13.0, +7.6) — direct production-chain link to 아노 모래 채굴장!
        // =====================================================================
        run {
            val sx = -13.0f; val sz = 7.6f
            val sy = wy(sx, sz)
            mb.addShadowQuad(sx, sz, 4.6f, 3.6f)

            // Timber raw-material bunker walls & shelter posts
            mb.addBoxW(MatId.TIMBER_BARN, ox + sx, sy - 0.12f, oz + sz + 2.4f, 8.2f, 1.48f, 0.34f, 0.62f, 0.46f, 0.28f)
            mb.addBoxW(MatId.TIMBER_BARN, ox + sx - 4.0f, sy - 0.12f, oz + sz, 0.34f, 1.48f, 4.8f, 0.62f, 0.46f, 0.28f)
            mb.addBoxW(MatId.TIMBER_BARN, ox + sx, sy - 0.12f, oz + sz, 0.28f, 1.38f, 4.6f, 0.58f, 0.42f, 0.26f) // divider between silica & lime
            mb.addBoxW(MatId.TIMBER_BARN, ox + sx + 4.0f, sy - 0.12f, oz + sz, 0.34f, 1.48f, 4.8f, 0.62f, 0.46f, 0.28f)
            for (px in floatArrayOf(-3.9f, 0f, 3.9f)) {
                mb.addBoxW(MatId.TIMBER_DARK, ox + sx + px, sy - 0.10f, oz + sz - 2.2f, 0.24f, 3.15f, 0.24f, 0.42f, 0.29f, 0.17f)
                mb.addBoxW(MatId.TIMBER_DARK, ox + sx + px, sy - 0.10f, oz + sz + 2.3f, 0.24f, 3.75f, 0.24f, 0.42f, 0.29f, 0.17f)
            }
            // Sloped timber-and-slate rain roof protecting the dry silica sand
            mb.addQuadW(
                MatId.ROOF_SLATE,
                ox + sx - 4.5f, sy + 3.05f, oz + sz - 2.6f,
                ox + sx + 4.5f, sy + 3.05f, oz + sz - 2.6f,
                ox + sx + 4.5f, sy + 3.72f, oz + sz + 2.7f,
                ox + sx - 4.5f, sy + 3.72f, oz + sz + 2.7f,
                0f, 0f, 3.6f, 2.2f, 0.56f, 0.60f, 0.66f, custom = CustomWorldMat.PALACE_MANSARD, doubleSided = true
            )
            // Left Bay: Gleaming white-gold Refined Glassmaking Silica Sand Heap (STABLE_SAND)
            mb.addCylinderW(MatId.DIRT_ROAD, ox + sx - 1.95f, sy + 0.02f, oz + sz + 0.25f, 1.78f, 0.22f, 1.72f, 9, 0.99f, 0.94f, 0.74f, capTop = true, custom = CustomWorldMat.STABLE_SAND)
            // Right Bay: Crushed Pale Limestone & Soda-Ash Potash Flux Heap
            mb.addCylinderW(MatId.STONE_LIGHT, ox + sx + 1.95f, sy + 0.02f, oz + sz + 0.25f, 1.65f, 0.24f, 1.48f, 8, 0.92f, 0.92f, 0.88f, capTop = true, custom = CustomWorldMat.PALACE_LIMESTONE)
            // Wooden wheelbarrow brimming with golden-white silica sand parked in front of the shed
            val wbx = ox + sx + 0.4f; val wbz = oz + sz - 3.6f; val wby = groundY(wbx, wbz)
            mb.addBoxW(MatId.TIMBER_BARN, wbx, wby + 0.34f, wbz, 1.05f, 0.44f, 0.68f, 0.60f, 0.44f, 0.26f)
            mb.addCylinderW(MatId.DIRT_ROAD, wbx, wby + 0.72f, wbz, 0.38f, 0.08f, 0.30f, 7, 0.99f, 0.94f, 0.74f, capTop = true, custom = CustomWorldMat.STABLE_SAND)
            mb.addCylinderW(MatId.TIMBER_DARK, wbx + 0.65f, wby + 0.04f, wbz, 0.25f, 0.25f, 0.10f, 8, 0.38f, 0.26f, 0.16f)
        }

        // =====================================================================
        // 5. GLASSBLOWING VERANDA, MARVER WORKBENCHES & LIVE-WATER QUENCHING TROUGH
        // Center at (-2.4, +4.4) right in front of the Glassblowing Hall!
        // =====================================================================
        run {
            val vx = -2.4f; val vz = 4.2f
            val vy = wy(vx, vz)
            mb.addShadowQuad(vx, vz, 5.2f, 2.8f)

            // Wrought-iron posts supporting a striped woven linen workshop awning (MARKET_AWNING)
            for (px in floatArrayOf(-4.4f, 0f, 4.4f)) {
                mb.addBoxW(MatId.ROOF_SLATE, ox + vx + px, vy, oz + vz + 1.85f, 0.18f, 2.75f, 0.18f, 0.24f, 0.26f, 0.30f)
            }
            mb.addQuadW(
                MatId.CANVAS_COLOR,
                ox + vx - 4.75f, vy + 3.45f, oz + vz - 2.65f,
                ox + vx + 4.75f, vy + 3.45f, oz + vz - 2.65f,
                ox + vx + 4.75f, vy + 2.72f, oz + vz + 2.15f,
                ox + vx - 4.75f, vy + 2.72f, oz + vz + 2.15f,
                0f, 0f, 3.6f, 1.6f, 0.98f, 0.94f, 0.86f, custom = CustomWorldMat.MARKET_AWNING, doubleSided = true
            )

            // 2 Stone-Topped Glassblowers' Marvering Workbenches with Blowpipes & Glowing Molten Glass Gathers!
            for (bi in 0 until 2) {
                val bx = ox + vx - 2.6f + bi * 3.2f
                val bz = oz + vz + 0.2f
                val by = groundY(bx, bz)
                mb.addBoxW(MatId.TIMBER_DARK, bx, by, bz, 2.15f, 0.88f, 1.05f, 0.44f, 0.30f, 0.18f)
                mb.addBoxW(MatId.STONE_LIGHT, bx, by + 0.88f, bz, 2.28f, 0.14f, 1.16f, 0.88f, 0.88f, 0.86f, custom = CustomWorldMat.PALACE_LIMESTONE)
                // Long iron glassblowing pipe resting across the marver table with a glowing molten orange glass bulb!
                addRodW(MatId.ROOF_SLATE, bx - 0.95f, by + 1.08f, bz + 0.15f, bx + 0.95f, by + 1.12f, bz - 0.15f, 0.045f, 0.32f, 0.34f, 0.38f)
                mb.addEllipsoidW(MatId.CANVAS_COLOR, bx + 1.05f, by + 1.14f, bz - 0.16f, 0.20f, 0.17f, 0.17f, 4, 7, 1.00f, 0.56f, 0.12f)
            }

            // Stone Quenching & Annealing Cooling Water Trough ("유리 냉각 수조") with LIVE WATER!
            val qx = vx + 3.4f; val qz = vz + 0.35f
            val qy = wy(qx, qz)
            mb.addBoxW(MatId.STONE_LIGHT, ox + qx, qy - 0.10f, oz + qz - 1.15f, 2.75f, 0.88f, 0.32f, 0.88f, 0.86f, 0.80f, custom = CustomWorldMat.PALACE_LIMESTONE)
            mb.addBoxW(MatId.STONE_LIGHT, ox + qx, qy - 0.10f, oz + qz + 1.15f, 2.75f, 0.88f, 0.32f, 0.88f, 0.86f, 0.80f, custom = CustomWorldMat.PALACE_LIMESTONE)
            mb.addBoxW(MatId.STONE_LIGHT, ox + qx - 1.25f, qy - 0.10f, oz + qz, 0.32f, 0.88f, 2.25f, 0.88f, 0.86f, 0.80f, custom = CustomWorldMat.PALACE_LIMESTONE)
            mb.addBoxW(MatId.STONE_LIGHT, ox + qx + 1.25f, qy - 0.10f, oz + qz, 0.32f, 0.88f, 2.25f, 0.88f, 0.86f, 0.80f, custom = CustomWorldMat.PALACE_LIMESTONE)
            mb.addBoxW(MatId.ROOF_SLATE, ox + qx, qy + 0.04f, oz + qz, 2.25f, 0.14f, 1.98f, 0.28f, 0.34f, 0.38f)
            mb.addWaterQuad(qx - 1.10f, qz - 0.98f, qx + 1.10f, qz + 0.98f, yOff = 0.58f, depth = 0.55f, flow = 0.04f)
        }

        // =====================================================================
        // 6. CRYSTAL & STAINED-GLASS CONSERVATORY GALLERY ("완성 유리·스테인드글라스 진열관")
        // Center at (+11.8, -4.4) — gleaming glass-roofed pavilion displaying finished sheets & vessels!
        // =====================================================================
        run {
            val gx = 11.8f; val gz = -4.4f
            val gy = wy(gx, gz)
            val gw = 8.4f; val gd = 9.2f
            mb.addShadowQuad(gx, gz, 5.2f, 5.4f)

            // Raised limestone gallery terrace
            mb.addBoxW(MatId.STONE_LIGHT, ox + gx, gy - 0.24f, oz + gz, gw + 0.45f, 0.56f, gd + 0.45f, 0.92f, 0.90f, 0.84f, custom = CustomWorldMat.PALACE_LIMESTONE)
            // Slender wrought-iron conservatory columns around the open-air crystal display pavilion
            for (sx in floatArrayOf(-gw * 0.46f, 0f, gw * 0.46f)) {
                for (sz in floatArrayOf(-gd * 0.46f, gd * 0.46f)) {
                    mb.addBoxW(MatId.ROOF_SLATE, ox + gx + sx, gy + 0.30f, oz + gz + sz, 0.22f, 3.65f, 0.22f, 0.20f, 0.24f, 0.28f)
                }
            }
            // Decorative wrought-iron frieze beam + sparkling aqua-crystal conservatory glass roof!
            mb.addBoxW(MatId.ROOF_SLATE, ox + gx, gy + 3.85f, oz + gz + gd * 0.46f, gw + 0.15f, 0.24f, 0.24f, 0.20f, 0.24f, 0.28f)
            mb.addBoxW(MatId.ROOF_SLATE, ox + gx, gy + 3.85f, oz + gz - gd * 0.46f, gw + 0.15f, 0.24f, 0.24f, 0.20f, 0.24f, 0.28f)
            mb.addGableRoofW(
                roofMat = MatId.CANVAS_COLOR,
                gableMat = MatId.CANVAS_COLOR,
                cx = ox + gx, y0 = gy + 4.02f, cz = oz + gz,
                w = gw + 0.55f, d = gd + 0.55f, ridgeH = 2.05f,
                ridgeAlongX = false,
                sr = 0.72f, sg = 0.94f, sb = 1.00f,
                gr = 0.66f, gg = 0.90f, gb = 0.98f
            )
            mb.addBoxW(MatId.ROOF_COPPER, ox + gx, gy + 6.02f, oz + gz, 0.22f, 0.22f, gd + 0.65f, 0.28f, 0.64f, 0.56f)

            // 2 UPRIGHT A-FRAME CRYSTAL PLATE-GLASS RACKS ("판유리 거치대") loaded with shimmering glass sheets!
            for (ri in 0 until 2) {
                val rx = ox + gx - 2.0f + ri * 4.0f
                val rz = oz + gz - 1.6f
                val ry = gy + 0.32f
                // Timber A-frame base
                mb.addBoxW(MatId.TIMBER_BARN, rx, ry, rz, 1.55f, 0.22f, 2.85f, 0.62f, 0.46f, 0.28f)
                // Central vertical timber spine
                mb.addBoxW(MatId.TIMBER_DARK, rx, ry + 0.22f, rz, 0.24f, 2.45f, 2.65f, 0.42f, 0.30f, 0.18f)
                // Stacked glistening aquamarine crystal plate-glass sheets leaning on both sides of the A-frame!
                for (side in floatArrayOf(-1f, 1f)) {
                    for (layer in 0 until 3) {
                        val offX = side * (0.20f + layer * 0.12f)
                        mb.addBoxW(MatId.CANVAS_COLOR, rx + offX, ry + 0.24f, rz, 0.06f, 2.25f, 2.45f, 0.68f + layer * 0.04f, 0.92f, 0.99f)
                    }
                }
            }

            // VIVID STAINED-GLASS ARTWORK DISPLAY EASELS (Ruby, Sapphire, Emerald & Amber Mosaic Panels!)
            val stainedPanels = arrayOf(
                floatArrayOf(-2.4f, 2.2f, 0.92f, 0.24f, 0.32f), // Ruby Rose panel
                floatArrayOf(0.0f, 2.2f, 0.22f, 0.56f, 0.96f),  // Sapphire Lancet panel
                floatArrayOf(2.4f, 2.2f, 0.24f, 0.80f, 0.46f)   // Emerald & Gold Cathedral panel
            )
            for (sp in stainedPanels) {
                val px = ox + gx + sp[0]; val pz = oz + gz + sp[1]; val py = gy + 0.32f
                // Dark oak display easel frame
                mb.addBoxW(MatId.TIMBER_DARK, px, py, pz, 1.85f, 0.24f, 0.65f, 0.40f, 0.28f, 0.18f)
                mb.addBoxW(MatId.TIMBER_DARK, px - 0.85f, py + 0.22f, pz, 0.14f, 2.25f, 0.18f, 0.40f, 0.28f, 0.18f)
                mb.addBoxW(MatId.TIMBER_DARK, px + 0.85f, py + 0.22f, pz, 0.14f, 2.25f, 0.18f, 0.40f, 0.28f, 0.18f)
                mb.addBoxW(MatId.TIMBER_DARK, px, py + 2.38f, pz, 1.86f, 0.14f, 0.18f, 0.40f, 0.28f, 0.18f)
                // Luminous stained-glass mosaic field + golden medallion center!
                mb.addBoxW(MatId.CANVAS_COLOR, px, py + 0.28f, pz, 1.56f, 2.08f, 0.08f, sp[2], sp[3], sp[4])
                mb.addEllipsoidW(MatId.CANVAS_COLOR, px, py + 1.32f, pz, 0.44f, 0.44f, 0.10f, 4, 8, 1.00f, 0.86f, 0.28f)
            }

            // Artisan Blown-Glass Vessel Display Counter right outside the South edge of the pavilion
            val tx = ox + gx; val tz = oz + gz + 5.6f; val ty = groundY(tx, tz)
            mb.addBoxW(MatId.TIMBER_BARN, tx, ty, tz, 5.4f, 0.92f, 1.25f, 0.62f, 0.46f, 0.28f)
            // Row of gleaming blown-glass bottles, cobalt decanters, emerald flasks & amber vases!
            val vesselColors = arrayOf(
                floatArrayOf(0.24f, 0.62f, 0.98f),
                floatArrayOf(0.26f, 0.82f, 0.48f),
                floatArrayOf(0.98f, 0.72f, 0.24f),
                floatArrayOf(0.76f, 0.96f, 1.00f),
                floatArrayOf(0.90f, 0.30f, 0.44f),
                floatArrayOf(0.32f, 0.78f, 0.94f)
            )
            for (vi in vesselColors.indices) {
                val vx = tx - 2.1f + vi * 0.84f
                val vc = vesselColors[vi]
                mb.addEllipsoidW(MatId.CANVAS_COLOR, vx, ty + 1.15f, tz, 0.18f, 0.24f, 0.18f, 4, 6, vc[0], vc[1], vc[2])
                mb.addCylinderW(MatId.CANVAS_COLOR, vx, ty + 1.34f, tz, 0.07f, 0.06f, 0.24f, 6, vc[0], vc[1], vc[2])
            }
        }

        // =====================================================================
        // 7. GLASS-PANE DELIVERY WAGON & PACKING CRATES ("판유리 배송 마차·포장 상자")
        // Center at (+10.5, +8.8)
        // =====================================================================
        run {
            val wx = 10.5f; val wz = 8.8f
            val wgy = wy(wx, wz)
            mb.addShadowQuad(wx, wz, 2.6f, 1.8f)

            // 4-wheeled timber delivery wagon flatbed
            mb.addBoxW(MatId.TIMBER_BARN, ox + wx, wgy + 0.58f, oz + wz, 3.65f, 0.36f, 1.85f, 0.58f, 0.42f, 0.24f)
            for (dxW in floatArrayOf(-1.25f, 1.25f)) {
                for (dzW in floatArrayOf(-1.02f, 1.02f)) {
                    mb.addCylinderW(MatId.TIMBER_DARK, ox + wx + dxW, wgy + 0.04f, oz + wz + dzW, 0.46f, 0.46f, 0.14f, 8, 0.38f, 0.26f, 0.16f)
                }
            }
            // Vertical A-frame glass-shipping rack mounted on the wagon with strapped crystal window panes!
            mb.addBoxW(MatId.TIMBER_DARK, ox + wx, wgy + 0.92f, oz + wz, 3.15f, 2.05f, 0.24f, 0.42f, 0.30f, 0.18f)
            mb.addBoxW(MatId.CANVAS_COLOR, ox + wx, wgy + 0.98f, oz + wz - 0.24f, 2.85f, 1.88f, 0.12f, 0.70f, 0.93f, 1.00f)
            mb.addBoxW(MatId.CANVAS_COLOR, ox + wx, wgy + 0.98f, oz + wz + 0.24f, 2.85f, 1.88f, 0.12f, 0.70f, 0.93f, 1.00f)
            // Wooden packing crates & oak barrels stacked neatly nearby
            val crates = arrayOf(
                floatArrayOf(15.2f, 7.2f, 1.25f, 1.15f),
                floatArrayOf(16.6f, 7.6f, 1.05f, 0.98f),
                floatArrayOf(15.6f, 9.2f, 1.18f, 1.08f)
            )
            for (cr in crates) {
                val cry = wy(cr[0], cr[1])
                mb.addBoxW(MatId.TIMBER_BARN, ox + cr[0], cry, oz + cr[1], cr[2], cr[3], cr[2], 0.68f, 0.52f, 0.32f)
                mb.addBoxW(MatId.TIMBER_DARK, ox + cr[0], cry + cr[3] * 0.45f, oz + cr[1], cr[2] + 0.06f, 0.12f, cr[2] + 0.06f, 0.44f, 0.30f, 0.18f)
            }
        }

        // =====================================================================
        // 8. EIGHT SCULPTED ANNO-SCALE MASTER GLASSMAKERS & APPRENTICES ("유리 장인")
        // =====================================================================
        fun addGlassmaker(
            lx: Float, lz: Float,
            shirtR: Float, shirtG: Float, shirtB: Float,
            hasBlowpipe: Boolean = false
        ) {
            val px = ox + lx; val pz = oz + lz; val py = groundY(px, pz)
            // Boots & dark work trousers
            mb.addCylinderW(MatId.TIMBER_DARK, px - 0.12f, py, pz, 0.11f, 0.10f, 0.74f, 6, 0.26f, 0.24f, 0.22f)
            mb.addCylinderW(MatId.TIMBER_DARK, px + 0.12f, py, pz, 0.11f, 0.10f, 0.74f, 6, 0.26f, 0.24f, 0.22f)
            // Artisan shirt + heat-resistant leather apron
            mb.addCylinderW(MatId.CANVAS_COLOR, px, py + 0.72f, pz, 0.24f, 0.22f, 0.62f, 7, shirtR, shirtG, shirtB)
            mb.addBoxW(MatId.TIMBER_BARN, px, py + 0.62f, pz + 0.21f, 0.34f, 0.58f, 0.08f, 0.52f, 0.34f, 0.20f)
            // Head + artisan flat cap
            mb.addEllipsoidW(MatId.WALL_CREAM, px, py + 1.50f, pz, 0.16f, 0.18f, 0.16f, 4, 6, 0.92f, 0.78f, 0.64f)
            mb.addCylinderW(MatId.TIMBER_DARK, px, py + 1.64f, pz, 0.20f, 0.18f, 0.10f, 7, 0.30f, 0.26f, 0.24f)
            if (hasBlowpipe) {
                // Holding a long iron blowpipe tipped with a glowing incandescent orange-gold molten glass orb!
                addRodW(MatId.ROOF_SLATE, px + 0.18f, py + 1.24f, pz + 0.15f, px + 1.15f, py + 1.06f, pz + 0.65f, 0.036f, 0.30f, 0.32f, 0.36f)
                mb.addEllipsoidW(MatId.CANVAS_COLOR, px + 1.22f, py + 1.04f, pz + 0.69f, 0.16f, 0.14f, 0.14f, 4, 6, 1.00f, 0.54f, 0.12f)
            }
        }

        // Glassmakers across the glory-hole furnace, marver veranda, quenching trough, silica bay, gallery & wagon
        addGlassmaker(-7.2f, 2.2f, 0.92f, 0.88f, 0.78f, hasBlowpipe = true)   // Glory-hole gatherer
        addGlassmaker(-5.0f, 5.2f, 0.34f, 0.54f, 0.78f, hasBlowpipe = true)   // Master glassblower 1
        addGlassmaker(-1.8f, 5.4f, 0.84f, 0.44f, 0.32f, hasBlowpipe = true)   // Master glassblower 2
        addGlassmaker(1.8f, 6.2f, 0.42f, 0.66f, 0.54f, hasBlowpipe = false)   // Quenching trough tender
        addGlassmaker(-10.4f, 5.0f, 0.86f, 0.76f, 0.54f, hasBlowpipe = false) // Silica sand shoveler
        addGlassmaker(7.8f, -1.8f, 0.28f, 0.42f, 0.62f, hasBlowpipe = false)  // Master glazier inspecting panes
        addGlassmaker(11.8f, 3.2f, 0.68f, 0.32f, 0.38f, hasBlowpipe = false)  // Stained-glass artist
        addGlassmaker(8.0f, 9.4f, 0.44f, 0.56f, 0.42f, hasBlowpipe = false)   // Glass-wagon packer

        val (chunks, shadows, water) = mb.build()
        return WorldGlassworksData(chunks, shadows, water)
    }
}
