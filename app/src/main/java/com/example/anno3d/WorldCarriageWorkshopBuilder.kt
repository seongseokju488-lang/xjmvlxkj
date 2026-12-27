package com.example.anno3d

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

data class WorldCarriageWorkshopData(
    val matChunks: List<WorldMatChunk>,
    val shadowVerts: FloatArray,
    val waterVerts: FloatArray
)

/**
 * Ultra-Detailed Anno 1800 Royal Coachworks & Wheelwright Manufactory ("아노 마차 제작소")
 *
 * Sited on the sunlit East Logistics & Craft Boulevard at (CARRIAGE_WORKSHOP_X = 262, CARRIAGE_WORKSHOP_Z = 26),
 * directly northeast of the Large Imperial Warehouse and strictly inside the Aurelia Royal Fortress Wall
 * (strictly outside the locked ±72 x ±62 village). Scaled by OUTER_LANDMARK_SCALE so 아노 시청 (Town Hall)
 * remains the largest and tallest landmark in the entire world.
 *
 * Features:
 * 1. Fan-laid cobblestone coachyard (`MARKET_COBBLESTONE`) & Flemish-brick low perimeter wall with
 *    grand arched West Coachworks Guild Gate crowned with a gilded spoked-wheel crest + South Logistics Gate
 * 2. Two-story Half-Timbered & Red-Brick Coach Assembly Hall (`마차 조립 본관`) with 3 wide arched coach bays,
 *    raised clerestory timber lantern, gable block-and-tackle wheel hoist crane, and hanging gilded wheel emblem
 * 3. Wheelwright & Iron-Tire Smithy Wing (`수레바퀴·철테 대장간`) with glowing brick tire-heating furnace,
 *    anvil, live-water circular iron-tire quenching pit (`철테 냉각 수조`), and 6-wheel spoked drying rack
 * 4. Seasoned Oak & Ash Lumber Shed (`마차용 목재 건조고`) stacked with cured oak planks, hubs & bent wheel rims
 * 5. Striped-Awning Upholstery & Lacquer Finishing Veranda (`도장·가죽 작업장`) with joinery benches & paint casks
 * 6. 4 Hand-Crafted 3D Carriages at every production stage:
 *    - Finished Royal Gilded State Coach (`완성 왕실 금장 마차`)
 *    - In-Progress Oak Chassis & Ribbed Frame on Sawhorse Trestles (`조립 중인 마차 차대`)
 *    - Finished Arched-Canvas Merchant Covered Wagon (`완성 포장 상단 마차`)
 *    - 2-Wheeled Royal Courier Gig (`2륜 경량 전령 마차`)
 * 7. 8 sculpted Anno-scale master coachbuilders, wheelwrights, blacksmiths & lacquer painters
 */
object WorldCarriageWorkshopBuilder {

    private const val TWO_PI = (PI * 2.0).toFloat()

    private fun groundY(px: Float, pz: Float): Float = WorldGeography.renderedTerrainY(px, pz)

    fun buildCarriageWorkshop(): WorldCarriageWorkshopData {
        val ox = WorldGeography.CARRIAGE_WORKSHOP_X
        val oz = WorldGeography.CARRIAGE_WORKSHOP_Z
        val mb = WorldTextileCommon.TextileMeshBuilder(ox, oz)

        fun wy(lx: Float, lz: Float): Float = groundY(ox + lx, oz + lz)

        /** Arbitrary 3D strut/spoke/rail rod between two world points. */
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

        /**
         * Sculpted 3D multi-spoked wooden carriage wheel with iron tire rim & central hub.
         * @param yawY orientation of the wheel plane normal around Y (0 = axle along X, wheel rolling along Z).
         */
        fun addSpokedWheelW(
            cx: Float, cy: Float, cz: Float,
            radius: Float,
            yawY: Float = 0f,
            spokes: Int = 8,
            rimR: Float = 0.62f, rimG: Float = 0.44f, rimB: Float = 0.26f,
            ironRim: Boolean = true,
            gilded: Boolean = false
        ) {
            val cY = cos(yawY); val sY = sin(yawY)
            // Wheel plane basis: u lies in wheel plane (horizontal), v is vertical +Y, n is axle direction
            val ux = -sY; val uz = cY
            val nx = cY; val nz = sY
            val rimSegs = 12
            val rimTube = max(0.055f, radius * 0.085f)
            val woodMat = if (gilded) MatId.CANVAS_COLOR else MatId.TIMBER_BARN
            val tireMat = if (gilded) MatId.CANVAS_COLOR else MatId.ROOF_SLATE
            val tr = if (gilded) 0.96f else 0.24f
            val tg = if (gilded) 0.80f else 0.26f
            val tb = if (gilded) 0.30f else 0.30f

            // Wooden felloe ring + outer iron tire hoop
            for (s in 0 until rimSegs) {
                val a0 = (s.toFloat() / rimSegs) * TWO_PI
                val a1 = ((s + 1).toFloat() / rimSegs) * TWO_PI
                val p0x = cx + ux * (cos(a0) * radius)
                val p0y = cy + sin(a0) * radius
                val p0z = cz + uz * (cos(a0) * radius)
                val p1x = cx + ux * (cos(a1) * radius)
                val p1y = cy + sin(a1) * radius
                val p1z = cz + uz * (cos(a1) * radius)
                addRodW(woodMat, p0x, p0y, p0z, p1x, p1y, p1z, rimTube, rimR, rimG, rimB)
                if (ironRim) {
                    val oR = radius + rimTube * 0.55f
                    addRodW(
                        tireMat,
                        cx + ux * (cos(a0) * oR), cy + sin(a0) * oR, cz + uz * (cos(a0) * oR),
                        cx + ux * (cos(a1) * oR), cy + sin(a1) * oR, cz + uz * (cos(a1) * oR),
                        rimTube * 0.45f, tr, tg, tb
                    )
                }
            }
            // Radial wooden spokes
            val spokeRad = max(0.032f, radius * 0.045f)
            for (k in 0 until spokes) {
                val ang = (k.toFloat() / spokes) * TWO_PI
                addRodW(
                    woodMat,
                    cx, cy, cz,
                    cx + ux * (cos(ang) * radius * 0.94f),
                    cy + sin(ang) * radius * 0.94f,
                    cz + uz * (cos(ang) * radius * 0.94f),
                    spokeRad,
                    rimR * 1.06f, rimG * 1.04f, rimB * 1.02f
                )
            }
            // Turned oak & brass wheel hub protruding along axle
            val hubHalf = max(0.14f, radius * 0.24f)
            addRodW(
                if (gilded) MatId.CANVAS_COLOR else MatId.TIMBER_DARK,
                cx - nx * hubHalf, cy, cz - nz * hubHalf,
                cx + nx * hubHalf, cy, cz + nz * hubHalf,
                max(0.10f, radius * 0.16f),
                if (gilded) 0.96f else 0.44f,
                if (gilded) 0.78f else 0.30f,
                if (gilded) 0.28f else 0.18f
            )
        }

        // =====================================================================
        // 1. FAN-LAID COBBLESTONE COACHYARD & FLEMISH-BRICK PERIMETER WALL
        // =====================================================================
        run {
            val halfW = 21.2f; val halfD = 16.8f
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
                        0.92f, 0.89f, 0.84f,
                        custom = CustomWorldMat.MARKET_COBBLESTONE
                    )
                }
            }

            fun brickWallX(xA: Float, xB: Float, lz: Float) {
                val segs = max(1, ((xB - xA) / 5.2f).toInt())
                val step = (xB - xA) / segs
                for (i in 0 until segs) {
                    val cx = xA + (i + 0.5f) * step
                    val y = wy(cx, lz)
                    mb.addBoxW(MatId.WALL_BRICK, ox + cx, y - 0.14f, oz + lz, step + 0.08f, 1.08f, 0.44f, 0.92f, 0.86f, 0.80f, custom = CustomWorldMat.MARKET_BRICK)
                    mb.addBoxW(MatId.STONE_LIGHT, ox + cx, y + 0.92f, oz + lz, step + 0.16f, 0.16f, 0.56f, 0.92f, 0.90f, 0.84f, custom = CustomWorldMat.PALACE_LIMESTONE)
                }
            }
            fun brickWallZ(zA: Float, zB: Float, lx: Float) {
                val segs = max(1, ((zB - zA) / 5.2f).toInt())
                val step = (zB - zA) / segs
                for (i in 0 until segs) {
                    val cz = zA + (i + 0.5f) * step
                    val y = wy(lx, cz)
                    mb.addBoxW(MatId.WALL_BRICK, ox + lx, y - 0.14f, oz + cz, 0.44f, 1.08f, step + 0.08f, 0.92f, 0.86f, 0.80f, custom = CustomWorldMat.MARKET_BRICK)
                    mb.addBoxW(MatId.STONE_LIGHT, ox + lx, y + 0.92f, oz + cz, 0.56f, 0.16f, step + 0.16f, 0.92f, 0.90f, 0.84f, custom = CustomWorldMat.PALACE_LIMESTONE)
                }
            }

            val westGateH = 3.6f
            val southGateH = 3.2f
            brickWallX(-halfW, halfW, -halfD)                                          // Solid North wall
            brickWallX(-halfW, -southGateH, halfD); brickWallX(southGateH, halfW, halfD) // South Logistics Gate
            brickWallZ(-halfD, -westGateH, -halfW); brickWallZ(westGateH, halfD, -halfW) // Wide West Coach Exit Gate
            brickWallZ(-halfD, halfD, halfW)                                            // Solid East wall

            // Grand Timber & Limestone West Guild Gatehouse Arch crowned with a Gilded Spoked Wheel Sign!
            val wgY = wy(-halfW, 0f)
            for (gz in floatArrayOf(-westGateH, westGateH)) {
                val py = wy(-halfW, gz)
                mb.addBoxW(MatId.STONE_LIGHT, ox - halfW, py - 0.15f, oz + gz, 1.05f, 3.65f, 1.05f, 0.92f, 0.90f, 0.84f, custom = CustomWorldMat.PALACE_LIMESTONE)
                mb.addBoxW(MatId.ROOF_SLATE, ox - halfW, py + 3.48f, oz + gz, 1.24f, 0.22f, 1.24f, 0.28f, 0.30f, 0.34f)
                // Warm brass carriage lamp atop each West gate pier
                mb.addBoxW(MatId.ROOF_SLATE, ox - halfW, py + 3.70f, oz + gz, 0.28f, 0.18f, 0.28f, 0.22f, 0.24f, 0.28f)
                mb.addBoxW(MatId.CANVAS_COLOR, ox - halfW, py + 3.88f, oz + gz, 0.36f, 0.44f, 0.36f, 1.00f, 0.86f, 0.44f)
                mb.addCylinderW(MatId.ROOF_SLATE, ox - halfW, py + 4.30f, oz + gz, 0.32f, 0.04f, 0.28f, 6, 0.22f, 0.24f, 0.28f, capTop = false)
            }
            // Overhead oak guild lintel beam spanning the West coach entrance
            mb.addBoxW(MatId.TIMBER_DARK, ox - halfW, wgY + 3.55f, oz, 0.62f, 0.46f, westGateH * 2f + 0.8f, 0.42f, 0.28f, 0.16f)
            mb.addBoxW(MatId.ROOF_SLATE, ox - halfW, wgY + 4.02f, oz, 1.08f, 0.20f, westGateH * 2f + 1.1f, 0.26f, 0.28f, 0.32f)
            // Signature Gilded Coachmaker's Spoked Wheel Guild Sign mounted right atop the West Gate arch!
            addSpokedWheelW(ox - halfW - 0.05f, wgY + 5.15f, oz, radius = 0.98f, yawY = 0f, spokes = 8, rimR = 0.96f, rimG = 0.78f, rimB = 0.28f, gilded = true)

            // South Gate Limestone Piers with Brass Lamps
            for (gx in floatArrayOf(-southGateH, southGateH)) {
                val py = wy(gx, halfD)
                mb.addBoxW(MatId.STONE_LIGHT, ox + gx, py - 0.14f, oz + halfD, 0.92f, 2.35f, 0.92f, 0.92f, 0.90f, 0.84f, custom = CustomWorldMat.PALACE_LIMESTONE)
                mb.addBoxW(MatId.CANVAS_COLOR, ox + gx, py + 2.26f, oz + halfD, 0.34f, 0.38f, 0.34f, 1.00f, 0.86f, 0.44f)
                mb.addCylinderW(MatId.ROOF_SLATE, ox + gx, py + 2.64f, oz + halfD, 0.30f, 0.04f, 0.24f, 6, 0.24f, 0.26f, 0.30f, capTop = false)
            }
        }

        // =====================================================================
        // 2. GRAND TWO-STORY COACH ASSEMBLY HALL ("마차 조립 본관")
        // Center (-2.6, -5.8), footprint 15.2 x 9.6, peak height ~9.4m
        // =====================================================================
        run {
            val hx = -2.6f; val hz = -5.8f
            val hy = wy(hx, hz)
            val hw = 15.2f; val hd = 9.6f
            mb.addShadowQuad(hx, hz, 9.2f, 6.6f)

            // Limestone ashlar foundation plinth
            mb.addBoxW(MatId.STONE_LIGHT, ox + hx, hy - 0.35f, oz + hz, hw + 0.70f, 0.95f, hd + 0.70f, 0.92f, 0.90f, 0.84f, custom = CustomWorldMat.PALACE_LIMESTONE)

            // Ground floor (3.6m tall): Flemish red brick masonry for heavy coach assembly
            mb.addBoxW(MatId.WALL_BRICK, ox + hx, hy + 0.58f, oz + hz, hw, 3.60f, hd, 0.92f, 0.84f, 0.76f, custom = CustomWorldMat.MARKET_BRICK)
            // Limestone stringcourse belt separating brick ground floor from half-timbered upper loft
            mb.addBoxW(MatId.STONE_LIGHT, ox + hx, hy + 4.08f, oz + hz, hw + 0.34f, 0.28f, hd + 0.34f, 0.94f, 0.92f, 0.86f, custom = CustomWorldMat.PALACE_LIMESTONE)

            // Upper floor (2.45m tall): Anno 1800 cream plaster + dark oak half-timber framing!
            mb.addBoxW(MatId.WALL_CREAM, ox + hx, hy + 4.32f, oz + hz, hw + 0.16f, 2.45f, hd + 0.16f, 0.96f, 0.92f, 0.83f)
            // Horizontal dark timber wall-plates & eave beams
            mb.addBoxW(MatId.TIMBER_DARK, ox + hx, hy + 4.30f, oz + hz, hw + 0.32f, 0.20f, hd + 0.32f, 0.38f, 0.26f, 0.16f)
            mb.addBoxW(MatId.TIMBER_DARK, ox + hx, hy + 6.64f, oz + hz, hw + 0.36f, 0.24f, hd + 0.36f, 0.38f, 0.26f, 0.16f)

            // Vertical dark oak half-timber studs along Front (+Z) & Rear (-Z) upper floor
            for (bi in 0..5) {
                val px = hx - hw * 0.5f + (bi.toFloat() / 5f) * hw
                for (sz in floatArrayOf(hd * 0.5f + 0.12f, -hd * 0.5f - 0.12f)) {
                    mb.addBoxW(MatId.TIMBER_DARK, ox + px, hy + 4.36f, oz + hz + sz, 0.24f, 2.38f, 0.18f, 0.38f, 0.26f, 0.16f)
                }
            }
            // Diagonal half-timber braces on the two outer front bays + warm multi-pane workshop windows on center 3 bays
            for (bi in 0 until 5) {
                val xA = hx - hw * 0.5f + (bi.toFloat() / 5f) * hw
                val xB = hx - hw * 0.5f + ((bi + 1).toFloat() / 5f) * hw
                val midX = (xA + xB) * 0.5f
                val frontZ = oz + hz + hd * 0.5f + 0.14f
                if (bi == 0 || bi == 4) {
                    addRodW(MatId.TIMBER_DARK, ox + xA + 0.15f, hy + 4.46f, frontZ, ox + xB - 0.15f, hy + 6.56f, frontZ, 0.085f, 0.38f, 0.26f, 0.16f)
                    addRodW(MatId.TIMBER_DARK, ox + xB - 0.15f, hy + 4.46f, frontZ, ox + xA + 0.15f, hy + 6.56f, frontZ, 0.085f, 0.38f, 0.26f, 0.16f)
                } else {
                    // Sunlit craft-loft workshop window with wooden frame & mullions
                    mb.addBoxW(MatId.TIMBER_DARK, ox + midX, hy + 4.86f, frontZ, 1.85f, 1.38f, 0.18f, 0.38f, 0.26f, 0.16f)
                    mb.addBoxW(MatId.CANVAS_COLOR, ox + midX, hy + 4.98f, frontZ + 0.03f, 1.56f, 1.12f, 0.14f, 0.98f, 0.88f, 0.62f)
                    mb.addBoxW(MatId.TIMBER_DARK, ox + midX, hy + 4.98f, frontZ + 0.06f, 0.08f, 1.12f, 0.12f, 0.36f, 0.24f, 0.14f)
                    mb.addBoxW(MatId.TIMBER_DARK, ox + midX, hy + 5.50f, frontZ + 0.06f, 1.56f, 0.08f, 0.12f, 0.36f, 0.24f, 0.14f)
                }
            }

            // 3 WIDE DOUBLE-ARCHED COACH ASSEMBLY BAY DOORS along South Courtyard Facade (+Z)
            for (bay in -1..1) {
                val bx = hx + bay * 4.75f
                val bz = hz + hd * 0.5f + 0.08f
                // Limestone arch portal surround
                mb.addBoxW(MatId.STONE_LIGHT, ox + bx - 1.85f, hy + 0.58f, oz + bz, 0.44f, 3.30f, 0.32f, 0.94f, 0.92f, 0.86f, custom = CustomWorldMat.PALACE_LIMESTONE)
                mb.addBoxW(MatId.STONE_LIGHT, ox + bx + 1.85f, hy + 0.58f, oz + bz, 0.44f, 3.30f, 0.32f, 0.94f, 0.92f, 0.86f, custom = CustomWorldMat.PALACE_LIMESTONE)
                mb.addBoxW(MatId.STONE_LIGHT, ox + bx, hy + 3.68f, oz + bz, 4.18f, 0.36f, 0.36f, 0.94f, 0.92f, 0.86f, custom = CustomWorldMat.PALACE_LIMESTONE)

                if (bay == 0) {
                    // Center Bay stands WIDE OPEN with swinging wooden barn doors folded outward & warm interior glow!
                    mb.addBoxW(MatId.TIMBER_DARK, ox + bx, hy + 0.60f, oz + bz - 0.06f, 3.25f, 3.08f, 0.16f, 0.24f, 0.17f, 0.11f)
                    // Warm lantern-lit coachbay interior depth
                    mb.addBoxW(MatId.CANVAS_COLOR, ox + bx, hy + 1.35f, oz + bz - 0.02f, 2.75f, 1.95f, 0.12f, 0.98f, 0.78f, 0.42f)
                    // Swung-open oak carriage doors with diagonal iron strap hinges
                    for (side in floatArrayOf(-1f, 1f)) {
                        mb.addBoxW(MatId.TIMBER_BARN, ox + bx + side * 2.08f, hy + 0.62f, oz + bz + 0.72f, 0.18f, 2.95f, 1.35f, 0.60f, 0.42f, 0.24f)
                        mb.addBoxW(MatId.ROOF_SLATE, ox + bx + side * 2.12f, hy + 1.25f, oz + bz + 0.72f, 0.22f, 0.12f, 1.18f, 0.24f, 0.26f, 0.30f)
                        mb.addBoxW(MatId.ROOF_SLATE, ox + bx + side * 2.12f, hy + 2.75f, oz + bz + 0.72f, 0.22f, 0.12f, 1.18f, 0.24f, 0.26f, 0.30f)
                    }
                } else {
                    // Flanking closed heavy double-leaf oak coach doors with wrought-iron cross straps & transom window
                    mb.addBoxW(MatId.TIMBER_BARN, ox + bx, hy + 0.60f, oz + bz + 0.02f, 3.26f, 2.98f, 0.20f, 0.56f, 0.38f, 0.22f)
                    mb.addBoxW(MatId.TIMBER_DARK, ox + bx, hy + 0.60f, oz + bz + 0.08f, 0.14f, 2.98f, 0.16f, 0.36f, 0.24f, 0.14f)
                    mb.addBoxW(MatId.ROOF_SLATE, ox + bx, hy + 1.35f, oz + bz + 0.10f, 3.12f, 0.12f, 0.12f, 0.24f, 0.26f, 0.30f)
                    mb.addBoxW(MatId.ROOF_SLATE, ox + bx, hy + 2.75f, oz + bz + 0.10f, 3.12f, 0.12f, 0.12f, 0.24f, 0.26f, 0.30f)
                }
            }

            // Steep Anno 1800 Red-Tile Pitched Roof + Raised Timber Clerestory Monitor + Hoist Dormer!
            val roofY = hy + 6.76f
            mb.addGableRoofW(
                roofMat = MatId.ROOF_TERRACOTTA,
                gableMat = MatId.WALL_CREAM,
                cx = ox + hx, y0 = roofY, cz = oz + hz,
                w = hw + 1.15f, d = hd + 1.15f, ridgeH = 3.15f,
                ridgeAlongX = true,
                sr = 0.84f, sg = 0.38f, sb = 0.24f
            )
            // Raised ridge timber ventilation skylight cupola along center ridge
            mb.addBoxW(MatId.TIMBER_DARK, ox + hx, roofY + 2.55f, oz + hz, 7.6f, 1.05f, 2.15f, 0.42f, 0.28f, 0.16f)
            mb.addBoxW(MatId.CANVAS_COLOR, ox + hx, roofY + 2.72f, oz + hz, 7.1f, 0.58f, 2.24f, 0.96f, 0.90f, 0.72f)
            mb.addGableRoofW(
                roofMat = MatId.ROOF_SLATE,
                gableMat = MatId.TIMBER_DARK,
                cx = ox + hx, y0 = roofY + 3.55f, cz = oz + hz,
                w = 8.2f, d = 2.65f, ridgeH = 0.92f,
                ridgeAlongX = true,
                sr = 0.30f, sg = 0.34f, sb = 0.40f
            )

            // Protruding Front Hoist Dormer & Block-and-Tackle Timber Crane hoisting a fresh spoked wheel!
            val dormZ = hz + hd * 0.5f - 0.15f
            mb.addBoxW(MatId.WALL_CREAM, ox + hx, roofY - 0.10f, oz + dormZ, 3.15f, 2.35f, 2.35f, 0.96f, 0.92f, 0.83f)
            mb.addBoxW(MatId.TIMBER_DARK, ox + hx, roofY + 0.15f, oz + dormZ + 1.18f, 1.65f, 1.75f, 0.18f, 0.38f, 0.26f, 0.16f)
            mb.addGableRoofW(
                roofMat = MatId.ROOF_SLATE,
                gableMat = MatId.TIMBER_BARN,
                cx = ox + hx, y0 = roofY + 2.22f, cz = oz + dormZ + 0.22f,
                w = 3.75f, d = 3.15f, ridgeH = 1.18f,
                ridgeAlongX = false,
                sr = 0.30f, sg = 0.34f, sb = 0.40f
            )
            // Projecting oak hoist beam + pulley block + rope + hanging wooden spoked wheel!
            val beamY = roofY + 2.55f
            val beamTipZ = oz + dormZ + 2.75f
            mb.addBoxW(MatId.TIMBER_DARK, ox + hx, beamY, oz + dormZ + 1.75f, 0.26f, 0.26f, 2.55f, 0.40f, 0.26f, 0.15f)
            addRodW(MatId.TIMBER_BARN, ox + hx, beamY, beamTipZ, ox + hx, hy + 4.95f, beamTipZ, 0.045f, 0.82f, 0.72f, 0.50f)
            addSpokedWheelW(ox + hx, hy + 4.18f, beamTipZ, radius = 0.78f, yawY = 0.42f, spokes = 8, rimR = 0.72f, rimG = 0.52f, rimB = 0.30f)

            // Prominent Golden Spoked-Wheel Master Emblem flanking the front facade!
            addSpokedWheelW(ox + hx - 4.75f, hy + 5.58f, oz + hz + hd * 0.5f + 0.28f, radius = 0.62f, yawY = (PI * 0.5).toFloat(), spokes = 8, rimR = 0.96f, rimG = 0.78f, rimB = 0.28f, gilded = true)
            addSpokedWheelW(ox + hx + 4.75f, hy + 5.58f, oz + hz + hd * 0.5f + 0.28f, radius = 0.62f, yawY = (PI * 0.5).toFloat(), spokes = 8, rimR = 0.96f, rimG = 0.78f, rimB = 0.28f, gilded = true)
        }

        // =====================================================================
        // 3. WHEELWRIGHT & IRON-TIRE SMITHY WING ("수레바퀴·철테 대장간")
        // East Wing at (11.2, -5.8): Tire Forge + Chimney + Quenching Water Pit + 6-Wheel Rack
        // =====================================================================
        run {
            val sx = 11.2f; val sz = -5.8f
            val sy = wy(sx, sz)
            mb.addShadowQuad(sx, sz, 6.4f, 5.2f)

            // Open-sided heavy oak lean-to pavilion roof over the wheelwright smithy
            val sw = 8.4f; val sd = 7.4f
            for (px in floatArrayOf(sx - sw * 0.45f, sx + sw * 0.45f)) {
                for (pz in floatArrayOf(sz - sd * 0.44f, sz + sd * 0.44f)) {
                    val py = wy(px, pz)
                    mb.addBoxW(MatId.STONE_LIGHT, ox + px, py - 0.12f, oz + pz, 0.55f, 0.52f, 0.55f, 0.88f, 0.86f, 0.80f)
                    mb.addBoxW(MatId.TIMBER_DARK, ox + px, py + 0.36f, oz + pz, 0.32f, 3.65f, 0.32f, 0.40f, 0.28f, 0.16f)
                }
            }
            mb.addGableRoofW(
                roofMat = MatId.ROOF_SLATE,
                gableMat = MatId.TIMBER_BARN,
                cx = ox + sx, y0 = sy + 3.92f, cz = oz + sz,
                w = sw + 0.95f, d = sd + 0.95f, ridgeH = 2.05f,
                ridgeAlongX = false,
                sr = 0.32f, sg = 0.36f, sb = 0.42f
            )

            // Glowing Brick Iron-Tire Heating Hearth & Tall Industrial Brick Chimney (`바퀴 철테 화덕`)
            val fx = sx + 1.85f; val fz = sz - 1.45f
            val fy = wy(fx, fz)
            mb.addBoxW(MatId.WALL_BRICK, ox + fx, fy - 0.15f, oz + fz, 2.85f, 2.35f, 2.35f, 0.86f, 0.72f, 0.64f, custom = CustomWorldMat.MARKET_BRICK)
            mb.addBoxW(MatId.STONE_LIGHT, ox + fx, fy + 2.18f, oz + fz, 3.05f, 0.22f, 2.55f, 0.88f, 0.86f, 0.80f)
            // Incandescent orange-gold glowing forge mouth heating an iron wheel tire!
            mb.addBoxW(MatId.CANVAS_COLOR, ox + fx - 1.38f, fy + 0.86f, oz + fz, 0.22f, 1.05f, 1.28f, 1.00f, 0.46f, 0.08f)
            mb.addBoxW(MatId.CANVAS_COLOR, ox + fx - 1.44f, fy + 1.02f, oz + fz, 0.14f, 0.65f, 0.84f, 1.00f, 0.86f, 0.28f)
            // Tall tapering brick furnace chimney rising well above the smithy roof
            mb.addCylinderW(MatId.WALL_BRICK, ox + fx + 0.35f, fy + 2.32f, oz + fz - 0.15f, 0.88f, 0.56f, 6.25f, 8, 0.86f, 0.70f, 0.62f, custom = CustomWorldMat.MARKET_BRICK)
            mb.addCylinderW(MatId.ROOF_SLATE, ox + fx + 0.35f, fy + 8.45f, oz + fz - 0.15f, 0.66f, 0.64f, 0.28f, 8, 0.26f, 0.28f, 0.32f)

            // Heavy Blacksmith Tire-Bending Anvil on Oak Stump
            val ax = sx - 1.15f; val az = sz - 0.55f
            val ay = wy(ax, az)
            mb.addCylinderW(MatId.TIMBER_BARN, ox + ax, ay, oz + az, 0.44f, 0.40f, 0.78f, 8, 0.58f, 0.40f, 0.24f)
            mb.addBoxW(MatId.ROOF_SLATE, ox + ax, ay + 0.78f, oz + az, 0.86f, 0.44f, 0.42f, 0.22f, 0.24f, 0.28f)

            // Circular Stone Wheel-Tire Cooling Water Pit (`철테 냉각 수조`) with REAL shimmering water!
            val qx = sx - 1.0f; val qz = sz + 2.05f
            val qy = wy(qx, qz)
            val pitR = 1.48f
            // Octagonal stone curb wall around the quenching basin
            for (k in 0 until 8) {
                val a0 = (k.toFloat() / 8f) * TWO_PI
                val a1 = ((k + 1).toFloat() / 8f) * TWO_PI
                val mx = ox + qx + cos((a0 + a1) * 0.5f) * pitR
                val mz = oz + qz + sin((a0 + a1) * 0.5f) * pitR
                mb.addBoxW(MatId.STONE_LIGHT, mx, qy - 0.08f, mz, 1.24f, 0.74f, 0.36f, 0.86f, 0.84f, 0.78f, custom = CustomWorldMat.PALACE_LIMESTONE)
            }
            mb.addWaterDisk(qx, qz, radius = pitR * 0.88f, yOff = 0.46f, depth = 0.52f, segs = 12)

            // Prominent Outdoor 6-Wheel Spoked Drying Rack (`완성 바퀴 거치대`) right beside the smithy!
            val rx = 16.4f; val rz = -5.6f
            val ry = wy(rx, rz)
            mb.addShadowQuad(rx, rz, 2.2f, 4.4f)
            mb.addBoxW(MatId.TIMBER_DARK, ox + rx, ry, oz + rz - 3.2f, 0.24f, 1.85f, 0.24f, 0.42f, 0.28f, 0.16f)
            mb.addBoxW(MatId.TIMBER_DARK, ox + rx, ry, oz + rz + 3.2f, 0.24f, 1.85f, 0.24f, 0.42f, 0.28f, 0.16f)
            mb.addBoxW(MatId.TIMBER_BARN, ox + rx, ry + 0.92f, oz + rz, 0.22f, 0.20f, 6.6f, 0.62f, 0.44f, 0.26f)
            mb.addBoxW(MatId.TIMBER_BARN, ox + rx, ry + 0.22f, oz + rz, 1.35f, 0.14f, 6.6f, 0.56f, 0.38f, 0.22f)
            for (wi in 0 until 6) {
                val wz = rz - 2.45f + wi * 0.98f
                val wRad = if (wi % 2 == 0) 0.88f else 0.72f
                val wyWheel = wy(rx, wz) + wRad + 0.12f
                addSpokedWheelW(ox + rx + (if (wi % 2 == 0) 0.12f else -0.12f), wyWheel, oz + wz, radius = wRad, yawY = (PI * 0.5).toFloat(), spokes = 8)
            }
        }

        // =====================================================================
        // 4. SEASONED OAK & ASH LUMBER DRYING SHED ("마차용 목재 건조고")
        // NW corner at (-14.8, -10.4)
        // =====================================================================
        run {
            val lx = -14.8f; val lz = -10.4f
            val ly = wy(lx, lz)
            val lw = 7.4f; val ld = 5.4f
            mb.addShadowQuad(lx, lz, 4.4f, 3.4f)
            for (px in floatArrayOf(lx - lw * 0.45f, lx + lw * 0.45f)) {
                for (pz in floatArrayOf(lz - ld * 0.44f, lz + ld * 0.44f)) {
                    val py = wy(px, pz)
                    mb.addBoxW(MatId.TIMBER_DARK, ox + px, py - 0.10f, oz + pz, 0.28f, 3.15f, 0.28f, 0.42f, 0.28f, 0.16f)
                }
            }
            mb.addGableRoofW(
                roofMat = MatId.ROOF_TERRACOTTA,
                gableMat = MatId.TIMBER_BARN,
                cx = ox + lx, y0 = ly + 3.00f, cz = oz + lz,
                w = lw + 0.85f, d = ld + 0.85f, ridgeH = 1.45f,
                ridgeAlongX = true,
                sr = 0.82f, sg = 0.40f, sb = 0.26f
            )
            // Tiered stacks of golden seasoned oak boards & wheel-spoke billets
            for (tier in 0 until 4) {
                val ty = ly + 0.18f + tier * 0.38f
                for (row in -1..1) {
                    mb.addBoxW(
                        MatId.TIMBER_BARN,
                        ox + lx, ty, oz + lz + row * 1.15f,
                        5.4f - tier * 0.15f, 0.26f, 0.86f,
                        0.76f + (tier % 2) * 0.06f, 0.56f + (tier % 2) * 0.04f, 0.34f
                    )
                }
            }
            // Spare turned axles & bent wheel-rim stack outside shed
            for (k in 0 until 4) {
                addRodW(MatId.TIMBER_BARN, ox + lx - 2.4f, ly + 0.22f + k * 0.18f, oz + lz + 3.35f, ox + lx + 1.8f, ly + 0.22f + k * 0.18f, oz + lz + 3.35f, 0.10f, 0.68f, 0.48f, 0.28f)
            }
        }

        // =====================================================================
        // 5. STRIPED-AWNING LACQUER PAINTING & UPHOLSTERY VERANDA ("도장·마구 작업대")
        // SW corner at (-13.6, 10.6)
        // =====================================================================
        run {
            val vx = -13.6f; val vz = 10.6f
            val vy = wy(vx, vz)
            val vw = 8.4f; val vd = 5.4f
            mb.addShadowQuad(vx, vz, 5.0f, 3.6f)
            for (px in floatArrayOf(vx - vw * 0.45f, vx, vx + vw * 0.45f)) {
                for (pz in floatArrayOf(vz - vd * 0.42f, vz + vd * 0.42f)) {
                    val py = wy(px, pz)
                    mb.addBoxW(MatId.TIMBER_DARK, ox + px, py - 0.10f, oz + pz, 0.22f, 2.85f, 0.22f, 0.42f, 0.28f, 0.16f)
                }
            }
            // Festive Anno crimson-and-cream striped market canvas awning
            mb.addQuadW(
                MatId.CANVAS_COLOR,
                ox + vx - vw * 0.52f, vy + 2.88f, oz + vz + vd * 0.50f,
                ox + vx + vw * 0.52f, vy + 2.88f, oz + vz + vd * 0.50f,
                ox + vx + vw * 0.52f, vy + 3.38f, oz + vz - vd * 0.50f,
                ox + vx - vw * 0.52f, vy + 3.38f, oz + vz - vd * 0.50f,
                0f, 0f, 2.2f, 1.2f,
                0.98f, 0.94f, 0.88f,
                custom = CustomWorldMat.MARKET_AWNING
            )
            // Joinery workbenches laden with crimson lacquer pots, gold leaf casks, velvet upholstery bolts & wood planes
            for (bxOff in floatArrayOf(-2.2f, 1.8f)) {
                val bx = vx + bxOff; val by = wy(bx, vz)
                mb.addBoxW(MatId.TIMBER_BARN, ox + bx, by + 0.78f, oz + vz, 2.9f, 0.18f, 1.35f, 0.66f, 0.48f, 0.30f)
                for (lxOff in floatArrayOf(-1.25f, 1.25f)) {
                    for (lzOff in floatArrayOf(-0.52f, 0.52f)) {
                        mb.addBoxW(MatId.TIMBER_DARK, ox + bx + lxOff, by, oz + vz + lzOff, 0.14f, 0.78f, 0.14f, 0.42f, 0.28f, 0.16f)
                    }
                }
            }
            // Lacquer paint buckets (imperial crimson, royal navy, gilded gold) & velvet upholstery rolls
            val pY = wy(vx - 2.2f, vz) + 0.96f
            mb.addCylinderW(MatId.CANVAS_COLOR, ox + vx - 2.9f, pY, oz + vz - 0.15f, 0.24f, 0.26f, 0.42f, 8, 0.78f, 0.16f, 0.18f)
            mb.addCylinderW(MatId.CANVAS_COLOR, ox + vx - 2.2f, pY, oz + vz + 0.18f, 0.24f, 0.26f, 0.42f, 8, 0.18f, 0.30f, 0.56f)
            mb.addCylinderW(MatId.CANVAS_COLOR, ox + vx - 1.5f, pY, oz + vz - 0.10f, 0.22f, 0.24f, 0.38f, 8, 0.96f, 0.78f, 0.28f)
            // Rolled leather & crimson velvet coach seat upholstery bolts on east bench
            val uY = wy(vx + 1.8f, vz) + 1.06f
            addRodW(MatId.CANVAS_COLOR, ox + vx + 0.75f, uY, oz + vz - 0.25f, ox + vx + 2.65f, uY, oz + vz - 0.25f, 0.22f, 0.74f, 0.18f, 0.22f)
            addRodW(MatId.TIMBER_BARN, ox + vx + 0.85f, uY, oz + vz + 0.28f, ox + vx + 2.55f, uY, oz + vz + 0.28f, 0.20f, 0.54f, 0.34f, 0.20f)
        }

        // =====================================================================
        // 6. FOUR HERO 3D CARRIAGES AT EVERY STAGE OF CONSTRUCTION IN THE YARD!
        // =====================================================================

        // 6A. HERO SHOWCASE #1: FINISHED ROYAL GILDED STATE COACH ("완성 왕실 금장 마차")
        // Parked proudly at (-2.4, 6.2), facing West toward the Guild Exit Gate!
        run {
            val cx = -2.4f; val cz = 6.2f
            val cy = wy(cx, cz)
            mb.addShadowQuad(cx, cz, 3.8f, 2.2f)
            val wx = ox + cx; val wz = oz + cz
            val fWheelR = 0.74f; val rWheelR = 0.98f
            val trackZ = 1.28f; val frontX = -1.75f; val rearX = 1.65f

            // 4 spoked gilded royal wheels (rolling along X, so yawY = PI/2!)
            val yawX = (PI * 0.5).toFloat()
            addSpokedWheelW(wx + frontX, cy + fWheelR, wz - trackZ, fWheelR, yawY = yawX, spokes = 8, rimR = 0.86f, rimG = 0.64f, rimB = 0.26f)
            addSpokedWheelW(wx + frontX, cy + fWheelR, wz + trackZ, fWheelR, yawY = yawX, spokes = 8, rimR = 0.86f, rimG = 0.64f, rimB = 0.26f)
            addSpokedWheelW(wx + rearX, cy + rWheelR, wz - trackZ, rWheelR, yawY = yawX, spokes = 10, rimR = 0.86f, rimG = 0.64f, rimB = 0.26f)
            addSpokedWheelW(wx + rearX, cy + rWheelR, wz + trackZ, rWheelR, yawY = yawX, spokes = 10, rimR = 0.86f, rimG = 0.64f, rimB = 0.26f)

            // Axles, undercarriage longitudinal perch beam & curved C-springs
            addRodW(MatId.ROOF_SLATE, wx + frontX, cy + fWheelR, wz - trackZ, wx + frontX, cy + fWheelR, wz + trackZ, 0.09f, 0.24f, 0.26f, 0.30f)
            addRodW(MatId.ROOF_SLATE, wx + rearX, cy + rWheelR, wz - trackZ, wx + rearX, cy + rWheelR, wz + trackZ, 0.10f, 0.24f, 0.26f, 0.30f)
            addRodW(MatId.TIMBER_DARK, wx + frontX, cy + fWheelR + 0.12f, wz, wx + rearX, cy + rWheelR + 0.05f, wz, 0.12f, 0.36f, 0.24f, 0.14f)
            // Twin hitch shafts projecting West (-X) ready for royal carriage horses
            addRodW(MatId.TIMBER_DARK, wx + frontX - 0.1f, cy + fWheelR + 0.14f, wz - 0.56f, wx + frontX - 2.35f, cy + fWheelR + 0.24f, wz - 0.44f, 0.065f, 0.42f, 0.28f, 0.16f)
            addRodW(MatId.TIMBER_DARK, wx + frontX - 0.1f, cy + fWheelR + 0.14f, wz + 0.56f, wx + frontX - 2.35f, cy + fWheelR + 0.24f, wz + 0.44f, 0.065f, 0.42f, 0.28f, 0.16f)

            // Luxurious Royal Crimson & Gold Coach Cabin suspended on C-springs!
            val cabY = cy + 1.18f
            // Lower crimson body + upper window compartment + gilded gold moldings
            mb.addBoxW(MatId.CANVAS_COLOR, wx + 0.15f, cabY, wz, 2.75f, 1.05f, 2.02f, 0.68f, 0.14f, 0.18f)
            mb.addBoxW(MatId.CANVAS_COLOR, wx + 0.15f, cabY + 1.05f, wz, 2.86f, 0.14f, 2.12f, 0.96f, 0.78f, 0.28f)
            mb.addBoxW(MatId.TIMBER_DARK, wx + 0.15f, cabY + 1.19f, wz, 2.78f, 0.98f, 2.04f, 0.22f, 0.18f, 0.16f)
            // Sparkling crystal coach windows on both sides
            mb.addBoxW(MatId.CANVAS_COLOR, wx + 0.15f, cabY + 1.32f, wz, 1.55f, 0.74f, 2.10f, 0.72f, 0.90f, 0.98f)
            // Curved arched roof crowned with a miniature gilded royal crown finial!
            mb.addBoxW(MatId.CANVAS_COLOR, wx + 0.15f, cabY + 2.15f, wz, 2.98f, 0.24f, 2.22f, 0.96f, 0.78f, 0.28f)
            mb.addEllipsoidW(MatId.TIMBER_DARK, wx + 0.15f, cabY + 2.40f, wz, 1.46f, 0.32f, 1.06f, 3, 8, 0.26f, 0.22f, 0.20f)
            mb.addEllipsoidW(MatId.CANVAS_COLOR, wx + 0.15f, cabY + 2.78f, wz, 0.24f, 0.20f, 0.24f, 3, 6, 0.98f, 0.82f, 0.28f)

            // Elevated Front Coachman's Box Seat + Brass Carriage Lanterns
            mb.addBoxW(MatId.TIMBER_DARK, wx - 1.58f, cabY + 0.35f, wz, 0.92f, 0.86f, 1.65f, 0.34f, 0.22f, 0.14f)
            mb.addBoxW(MatId.CANVAS_COLOR, wx - 1.52f, cabY + 1.20f, wz, 0.68f, 0.26f, 1.54f, 0.68f, 0.16f, 0.18f)
            for (lzSide in floatArrayOf(-0.96f, 0.96f)) {
                mb.addBoxW(MatId.CANVAS_COLOR, wx - 1.15f, cabY + 1.62f, wz + lzSide, 0.22f, 0.30f, 0.22f, 1.00f, 0.88f, 0.42f)
            }
            // Rear leather luggage trunk strapped behind cabin
            mb.addBoxW(MatId.TIMBER_BARN, wx + 1.88f, cabY + 0.25f, wz, 0.66f, 0.76f, 1.54f, 0.52f, 0.34f, 0.20f)
        }

        // 6B. SHOWCASE #2: IN-PROGRESS OAK CARRIAGE CHASSIS ON TIMBER SAWHORSES ("조립 중인 마차 뼈대")
        // Parked at (6.6, 5.8) right between the Assembly Hall & Wheelwright Smithy!
        run {
            val cx = 6.6f; val cz = 5.8f
            val cy = wy(cx, cz)
            mb.addShadowQuad(cx, cz, 3.6f, 2.2f)
            val wx = ox + cx; val wz = oz + cz

            // Two sturdy wooden assembly sawhorses supporting the unfinished coach frame
            for (txOff in floatArrayOf(-1.25f, 1.25f)) {
                mb.addBoxW(MatId.TIMBER_DARK, wx + txOff, cy + 0.88f, wz, 0.24f, 0.18f, 2.35f, 0.46f, 0.32f, 0.18f)
                for (lzSide in floatArrayOf(-0.92f, 0.92f)) {
                    addRodW(MatId.TIMBER_DARK, wx + txOff, cy + 0.90f, wz + lzSide, wx + txOff - 0.26f, cy, wz + lzSide * 1.12f, 0.065f, 0.46f, 0.32f, 0.18f)
                    addRodW(MatId.TIMBER_DARK, wx + txOff, cy + 0.90f, wz + lzSide, wx + txOff + 0.26f, cy, wz + lzSide * 1.12f, 0.065f, 0.46f, 0.32f, 0.18f)
                }
            }
            // Fresh golden-oak chassis ladder beams & exposed timber cabin ribs (clearly mid-construction!)
            mb.addBoxW(MatId.TIMBER_BARN, wx, cy + 1.06f, wz - 0.78f, 3.65f, 0.18f, 0.18f, 0.78f, 0.58f, 0.34f)
            mb.addBoxW(MatId.TIMBER_BARN, wx, cy + 1.06f, wz + 0.78f, 3.65f, 0.18f, 0.18f, 0.78f, 0.58f, 0.34f)
            for (ribX in floatArrayOf(-1.25f, -0.42f, 0.42f, 1.25f)) {
                mb.addBoxW(MatId.TIMBER_BARN, wx + ribX, cy + 1.08f, wz, 0.14f, 0.14f, 1.72f, 0.76f, 0.56f, 0.32f)
                // Exposed vertical & curved oak cabin frame ribs waiting for paneling
                mb.addBoxW(MatId.TIMBER_BARN, wx + ribX, cy + 1.22f, wz - 0.78f, 0.12f, 1.48f, 0.12f, 0.80f, 0.60f, 0.36f)
                mb.addBoxW(MatId.TIMBER_BARN, wx + ribX, cy + 1.22f, wz + 0.78f, 0.12f, 1.48f, 0.12f, 0.80f, 0.60f, 0.36f)
                addRodW(MatId.TIMBER_BARN, wx + ribX, cy + 2.68f, wz - 0.78f, wx + ribX, cy + 2.94f, wz, 0.055f, 0.80f, 0.60f, 0.36f)
                addRodW(MatId.TIMBER_BARN, wx + ribX, cy + 2.68f, wz + 0.78f, wx + ribX, cy + 2.94f, wz, 0.055f, 0.80f, 0.60f, 0.36f)
            }
            // Longitudinal roof ridge spar
            mb.addBoxW(MatId.TIMBER_BARN, wx, cy + 2.90f, wz, 2.75f, 0.12f, 0.14f, 0.80f, 0.60f, 0.36f)
            // Rear wheels mounted, front right wheel leaning casually against the trestle awaiting fitting!
            val yawX = (PI * 0.5).toFloat()
            addSpokedWheelW(wx + 1.55f, cy + 0.92f, wz - 1.18f, 0.90f, yawY = yawX, spokes = 8, rimR = 0.76f, rimG = 0.56f, rimB = 0.32f)
            addSpokedWheelW(wx + 1.55f, cy + 0.92f, wz + 1.18f, 0.90f, yawY = yawX, spokes = 8, rimR = 0.76f, rimG = 0.56f, rimB = 0.32f)
            addSpokedWheelW(wx - 1.65f, cy + 0.74f, wz + 1.48f, 0.74f, yawY = yawX - 0.38f, spokes = 8, rimR = 0.76f, rimG = 0.56f, rimB = 0.32f)
        }

        // 6C. SHOWCASE #3: FINISHED ARCHED-CANVAS MERCHANT COVERED WAGON ("완성 포장 상단 마차")
        // Parked at (14.4, 7.6), facing South toward the Logistics Gate to the Large Warehouse!
        run {
            val cx = 14.4f; val cz = 7.6f
            val cy = wy(cx, cz)
            mb.addShadowQuad(cx, cz, 2.4f, 3.8f)
            val wx = ox + cx; val wz = oz + cz
            val fWheelR = 0.72f; val rWheelR = 0.92f
            val trackX = 1.24f; val frontZ = 1.65f; val rearZ = -1.65f

            // 4 heavy spoked freight wheels (rolling along Z, yawY = 0f)
            addSpokedWheelW(wx - trackX, cy + fWheelR, wz + frontZ, fWheelR, yawY = 0f, spokes = 8)
            addSpokedWheelW(wx + trackX, cy + fWheelR, wz + frontZ, fWheelR, yawY = 0f, spokes = 8)
            addSpokedWheelW(wx - trackX, cy + rWheelR, wz + rearZ, rWheelR, yawY = 0f, spokes = 10)
            addSpokedWheelW(wx + trackX, cy + rWheelR, wz + rearZ, rWheelR, yawY = 0f, spokes = 10)

            // Axles & forward hitch shafts pointing South (+Z)
            addRodW(MatId.ROOF_SLATE, wx - trackX, cy + fWheelR, wz + frontZ, wx + trackX, cy + fWheelR, wz + frontZ, 0.09f, 0.24f, 0.26f, 0.30f)
            addRodW(MatId.ROOF_SLATE, wx - trackX, cy + rWheelR, wz + rearZ, wx + trackX, cy + rWheelR, wz + rearZ, 0.10f, 0.24f, 0.26f, 0.30f)
            addRodW(MatId.TIMBER_DARK, wx - 0.54f, cy + fWheelR + 0.12f, wz + frontZ, wx - 0.44f, cy + fWheelR + 0.22f, wz + frontZ + 2.15f, 0.065f, 0.44f, 0.30f, 0.18f)
            addRodW(MatId.TIMBER_DARK, wx + 0.54f, cy + fWheelR + 0.12f, wz + frontZ, wx + 0.44f, cy + fWheelR + 0.22f, wz + frontZ + 2.15f, 0.065f, 0.44f, 0.30f, 0.18f)

            // Heavy slatted oak cargo wagon bed + arched cream Conestoga canvas canopy!
            val bedY = cy + 0.96f
            mb.addBoxW(MatId.TIMBER_BARN, wx, bedY, wz, 2.12f, 0.96f, 4.10f, 0.62f, 0.44f, 0.26f)
            // Side vertical timber cargo ribs
            for (rzOff in floatArrayOf(-1.65f, -0.55f, 0.55f, 1.65f)) {
                mb.addBoxW(MatId.TIMBER_DARK, wx - 1.08f, bedY, wz + rzOff, 0.10f, 1.02f, 0.12f, 0.40f, 0.26f, 0.16f)
                mb.addBoxW(MatId.TIMBER_DARK, wx + 1.08f, bedY, wz + rzOff, 0.10f, 1.02f, 0.12f, 0.40f, 0.26f, 0.16f)
            }
            // Arched cream-linen wagon cover built from multi-facet curved ribs
            val archSegs = 8
            val archR = 1.08f
            val archBaseY = bedY + 0.94f
            for (s in 0 until archSegs) {
                val a0 = (s.toFloat() / archSegs) * PI.toFloat()
                val a1 = ((s + 1).toFloat() / archSegs) * PI.toFloat()
                val x0 = wx + cos(a0) * archR; val y0 = archBaseY + sin(a0) * (archR * 1.08f)
                val x1 = wx + cos(a1) * archR; val y1 = archBaseY + sin(a1) * (archR * 1.08f)
                mb.addQuadW(
                    MatId.CANVAS_COLOR,
                    x0, y0, wz - 2.02f,
                    x0, y0, wz + 2.02f,
                    x1, y1, wz + 2.02f,
                    x1, y1, wz - 2.02f,
                    0f, 0f, 1f, 2f,
                    0.96f, 0.93f, 0.84f
                )
            }
            // Front driver plank seat + wooden trade barrels visible inside rear opening
            mb.addBoxW(MatId.TIMBER_DARK, wx, bedY + 0.82f, wz + 1.88f, 1.92f, 0.16f, 0.56f, 0.42f, 0.28f, 0.16f)
            mb.addCylinderW(MatId.TIMBER_BARN, wx - 0.42f, bedY + 0.18f, wz - 1.55f, 0.34f, 0.36f, 0.78f, 8, 0.56f, 0.38f, 0.22f)
            mb.addCylinderW(MatId.TIMBER_BARN, wx + 0.42f, bedY + 0.18f, wz - 1.55f, 0.34f, 0.36f, 0.78f, 8, 0.56f, 0.38f, 0.22f)
        }

        // 6D. SHOWCASE #4: SLEEK 2-WHEELED ROYAL COURIER GIG ("2륜 경량 전령 마차")
        // Parked at (-14.2, -0.6), angled stylishly near the West Gate!
        run {
            val cx = -14.2f; val cz = -0.6f
            val cy = wy(cx, cz)
            mb.addShadowQuad(cx, cz, 2.2f, 1.8f)
            val wx = ox + cx; val wz = oz + cz
            val wR = 0.88f
            val yawX = (PI * 0.5).toFloat()
            addSpokedWheelW(wx, cy + wR, wz - 0.98f, wR, yawY = yawX, spokes = 8, rimR = 0.86f, rimG = 0.66f, rimB = 0.28f)
            addSpokedWheelW(wx, cy + wR, wz + 0.98f, wR, yawY = yawX, spokes = 8, rimR = 0.86f, rimG = 0.66f, rimB = 0.28f)
            addRodW(MatId.ROOF_SLATE, wx, cy + wR, wz - 0.98f, wx, cy + wR, wz + 0.98f, 0.08f, 0.24f, 0.26f, 0.30f)
            // Royal navy-blue open gig tub with gilded trim & cushioned bench
            mb.addBoxW(MatId.CANVAS_COLOR, wx + 0.12f, cy + 0.92f, wz, 1.58f, 0.72f, 1.52f, 0.18f, 0.30f, 0.54f)
            mb.addBoxW(MatId.CANVAS_COLOR, wx + 0.12f, cy + 1.62f, wz, 1.66f, 0.12f, 1.58f, 0.96f, 0.78f, 0.28f)
            mb.addBoxW(MatId.CANVAS_COLOR, wx + 0.65f, cy + 1.38f, wz, 0.42f, 0.62f, 1.38f, 0.74f, 0.18f, 0.20f)
            // Folding dark leather sun-hood folded at rear + slender West-pointing shafts
            mb.addBoxW(MatId.TIMBER_DARK, wx + 0.88f, cy + 1.78f, wz, 0.45f, 0.58f, 1.44f, 0.24f, 0.20f, 0.18f)
            addRodW(MatId.TIMBER_DARK, wx - 0.62f, cy + 1.02f, wz - 0.52f, wx - 2.65f, cy + 0.92f, wz - 0.42f, 0.055f, 0.40f, 0.26f, 0.15f)
            addRodW(MatId.TIMBER_DARK, wx - 0.62f, cy + 1.02f, wz + 0.52f, wx - 2.65f, cy + 0.92f, wz + 0.42f, 0.055f, 0.40f, 0.26f, 0.15f)
        }

        // =====================================================================
        // 7. 8 SCULPTED ANNO-SCALE MASTER COACHBUILDERS, WHEELWRIGHTS & SMITHS
        // =====================================================================
        val artisans = arrayOf(
            // x, z, coatR, coatG, coatB, apronR, apronG, apronB
            floatArrayOf(-5.6f, 6.8f, 0.22f, 0.34f, 0.52f, 0.92f, 0.86f, 0.74f), // Lacquer painter inspecting royal coach
            floatArrayOf(-2.0f, 9.2f, 0.62f, 0.22f, 0.22f, 0.88f, 0.82f, 0.70f), // Master coachbuilder checking coach door
            floatArrayOf(4.2f, 5.2f, 0.42f, 0.34f, 0.24f, 0.72f, 0.54f, 0.34f),  // Joiner assembling oak chassis on trestle
            floatArrayOf(8.8f, 6.4f, 0.28f, 0.42f, 0.32f, 0.76f, 0.58f, 0.36f),  // Wheelwright fitting spokes to chassis wheel
            floatArrayOf(10.6f, -5.0f, 0.26f, 0.24f, 0.24f, 0.48f, 0.32f, 0.20f),// Iron-tire blacksmith by anvil & forge
            floatArrayOf(14.8f, -4.4f, 0.52f, 0.36f, 0.22f, 0.84f, 0.76f, 0.62f),// Wheelwright inspecting 6-wheel drying rack
            floatArrayOf(-11.4f, 9.8f, 0.34f, 0.26f, 0.48f, 0.90f, 0.84f, 0.72f),// Upholsterer at striped awning bench
            floatArrayOf(-12.2f, -6.2f, 0.46f, 0.36f, 0.24f, 0.70f, 0.56f, 0.38f)// Lumber carpenter selecting oak boards
        )
        for (a in artisans) {
            val px = a[0]; val pz = a[1]
            val py = wy(px, pz)
            mb.addShadowQuad(px, pz, 0.62f, 0.62f)
            // Boots & legs
            mb.addBoxW(MatId.TIMBER_DARK, ox + px - 0.13f, py, oz + pz, 0.16f, 0.68f, 0.18f, 0.28f, 0.22f, 0.18f)
            mb.addBoxW(MatId.TIMBER_DARK, ox + px + 0.13f, py, oz + pz, 0.16f, 0.68f, 0.18f, 0.28f, 0.22f, 0.18f)
            // Workshop tunic & leather craftsman apron
            mb.addBoxW(MatId.CANVAS_COLOR, ox + px, py + 0.66f, oz + pz, 0.52f, 0.72f, 0.34f, a[2], a[3], a[4])
            mb.addBoxW(MatId.CANVAS_COLOR, ox + px, py + 0.54f, oz + pz + 0.14f, 0.42f, 0.64f, 0.12f, a[5], a[6], a[7])
            // Arms
            mb.addBoxW(MatId.CANVAS_COLOR, ox + px - 0.34f, py + 0.72f, oz + pz, 0.14f, 0.56f, 0.16f, a[2], a[3], a[4])
            mb.addBoxW(MatId.CANVAS_COLOR, ox + px + 0.34f, py + 0.72f, oz + pz, 0.14f, 0.56f, 0.16f, a[2], a[3], a[4])
            // Head & craftsman cap
            mb.addEllipsoidW(MatId.WALL_WARM, ox + px, py + 1.58f, oz + pz, 0.20f, 0.22f, 0.20f, 3, 6, 0.95f, 0.78f, 0.64f)
            mb.addCylinderW(MatId.TIMBER_DARK, ox + px, py + 1.72f, oz + pz, 0.24f, 0.18f, 0.14f, 6, 0.30f, 0.24f, 0.20f)
        }

        val (chunks, shadows, water) = mb.build()
        return WorldCarriageWorkshopData(chunks, shadows, water)
    }
}
