package com.example.anno3d

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Reusable local-space (hinge at `(0, 0, 0)`, door extending along `+X`) 3D meshes for the
 * dark-brown ("흑갈색") arched oak double fortress gate doors + forged iron hardware.
 * Rendered at 60 FPS with pure `uActorPos`/`uActorRot` rotation around each stone jamb pintle!
 */
class CitadelGateDoorMeshes(
    val woodVerts: FloatArray,
    val metalVerts: FloatArray
)

/**
 * Real-time simulation & state controller for ALL 5 Royal Citadel Fortress Gatehouses:
 *  1. Animated dark-brown ("흑갈색") arched double gate doors that smoothly swing open to BOTH sides
 *     whenever a horse-drawn carriage or walking traveler approaches, then smoothly swing shut!
 *  2. 2 Royal Spear-Wielding Gate Guards standing on BOTH left & right sides outside every gatehouse,
 *     with calm sentry scanning that snaps into a crisp braced-spear salute when traffic passes.
 *  3. Live gate-crossing horse-drawn carriages (stagecoaches, covered merchant wagons, and heavy
 *     open-bed cargo wagons) and walking travelers steadily traveling right through each gatehouse archway.
 */
class CitadelGateSystem {

    companion object {
        private const val VERTEX_FLOATS = 11
        private const val TWO_PI = (PI * 2.0).toFloat()
        private const val ARCH_RADIUS = 4.35f
        private const val ARCH_DEPTH = 6.40f
        private const val SPRING_HEIGHT = 4.35f
        private const val LEAF_WIDTH = 4.18f
        private const val MAX_OPEN_RAD = 1.24f // ~71° swung smoothly open outward to both sides
        private const val OPEN_TRIGGER_DIST = 19.5f
        private const val HOLD_OPEN_SEC = 1.05f

        private fun lin(c: Float): Float = c.coerceIn(0f, 1f).pow(2.2f)

        /**
         * Builds the high-precision dark-brown ("흑갈색") arched oak door leaf mesh & forged iron
         * strap-hinge/rivet/ring-handle hardware mesh in local hinge coordinates `(0, 0, 0)`.
         */
        fun buildGateDoorMeshes(): CitadelGateDoorMeshes {
            class Acc {
                var data = FloatArray(1024 * VERTEX_FLOATS)
                var size = 0

                private fun ensure(add: Int) {
                    if (size + add > data.size) {
                        var next = data.size * 2
                        while (next < size + add) next *= 2
                        data = data.copyOf(next)
                    }
                }

                private fun push(
                    px: Float, py: Float, pz: Float,
                    nx: Float, ny: Float, nz: Float,
                    u: Float, v: Float,
                    lr: Float, lg: Float, lb: Float
                ) {
                    ensure(VERTEX_FLOATS)
                    data[size++] = px; data[size++] = py; data[size++] = pz
                    data[size++] = nx; data[size++] = ny; data[size++] = nz
                    data[size++] = u; data[size++] = v
                    data[size++] = lr; data[size++] = lg; data[size++] = lb
                }

                fun addBox(
                    cx: Float, y0: Float, cz: Float,
                    w: Float, h: Float, d: Float,
                    r: Float, g: Float, b: Float,
                    uvScale: Float = 0.42f,
                    botAo: Float = 0.82f,
                    topAo: Float = 1.02f
                ) {
                    val x0 = cx - w * 0.5f; val x1 = cx + w * 0.5f
                    val y1 = y0 + h
                    val z0 = cz - d * 0.5f; val z1 = cz + d * 0.5f
                    val lr = lin(r); val lg = lin(g); val lb = lin(b)

                    fun quad(
                        ax: Float, ay: Float, az: Float,
                        bx: Float, by: Float, bz: Float,
                        cxp: Float, cyp: Float, czp: Float,
                        dx: Float, dy: Float, dz: Float,
                        nx: Float, ny: Float, nz: Float,
                        uw: Float, vh: Float,
                        sh: Float, sb: Float, st: Float
                    ) {
                        val br = lr * sh * sb; val bg = lg * sh * sb; val bb = lb * sh * sb
                        val tr = lr * sh * st; val tg = lg * sh * st; val tb = lb * sh * st
                        push(ax, ay, az, nx, ny, nz, 0f, 0f, br, bg, bb)
                        push(bx, by, bz, nx, ny, nz, uw, 0f, br, bg, bb)
                        push(cxp, cyp, czp, nx, ny, nz, uw, vh, tr, tg, tb)
                        push(ax, ay, az, nx, ny, nz, 0f, 0f, br, bg, bb)
                        push(cxp, cyp, czp, nx, ny, nz, uw, vh, tr, tg, tb)
                        push(dx, dy, dz, nx, ny, nz, 0f, vh, tr, tg, tb)
                    }

                    // +Z face
                    quad(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 0f, 0f, 1f, w * uvScale, h * uvScale, 0.98f, botAo, topAo)
                    // -Z face
                    quad(x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 0f, 0f, -1f, w * uvScale, h * uvScale, 0.94f, botAo, topAo)
                    // +X face
                    quad(x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, 1f, 0f, 0f, d * uvScale, h * uvScale, 0.90f, botAo, topAo)
                    // -X face
                    quad(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, -1f, 0f, 0f, d * uvScale, h * uvScale, 0.88f, botAo, topAo)
                    // +Y top face
                    quad(x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, 0f, 1f, 0f, w * uvScale, d * uvScale, 1.04f, topAo, topAo)
                    // -Y bottom face
                    quad(x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, 0f, -1f, 0f, w * uvScale, d * uvScale, 0.65f, botAo, botAo)
                }

                fun toArray(): FloatArray = data.copyOf(size)
            }

            val wood = Acc()
            val metal = Acc()

            // 1. 6 raised dark-brown ("흑갈색") vertical oak planks sweeping up along the semicircular arch curve!
            val plankCount = 6
            val plankW = LEAF_WIDTH / plankCount
            var maxLeafH = SPRING_HEIGHT + 0.4f
            for (pi in 0 until plankCount) {
                val uMid = (pi + 0.5f) * plankW
                val distFromArchCenter = max(0f, ARCH_RADIUS - (uMid + 0.14f))
                val archRise = sqrt(max(0f, ARCH_RADIUS * ARCH_RADIUS - distFromArchCenter * distFromArchCenter))
                val plankH = SPRING_HEIGHT + archRise * 0.72f
                if (plankH > maxLeafH) maxLeafH = plankH
                val even = (pi % 2 == 0)
                wood.addBox(
                    cx = uMid, y0 = 0.08f, cz = 0f,
                    w = plankW - 0.045f, h = plankH, d = 0.36f,
                    r = if (even) 0.36f else 0.29f,
                    g = if (even) 0.22f else 0.17f,
                    b = if (even) 0.13f else 0.10f,
                    uvScale = 0.42f, botAo = 0.78f, topAo = 1.03f
                )
            }

            // 2. Heavy deep-espresso dark-brown vertical stiles & horizontal cross-rails on both faces
            wood.addBox(0.18f, 0.06f, 0f, 0.36f, SPRING_HEIGHT + 0.45f, 0.44f, 0.24f, 0.14f, 0.085f)
            wood.addBox(LEAF_WIDTH - 0.18f, 0.06f, 0f, 0.36f, maxLeafH, 0.44f, 0.24f, 0.14f, 0.085f)
            for (railY in floatArrayOf(0.18f, 2.38f, 4.18f)) {
                wood.addBox(LEAF_WIDTH * 0.5f, railY, 0f, LEAF_WIDTH + 0.02f, 0.34f, 0.45f, 0.26f, 0.15f, 0.095f)
            }
            // Stepped dark-brown arched top cap border trim following the upper plank curve
            for (pi in 0 until plankCount) {
                val uMid = (pi + 0.5f) * plankW
                val distFromArchCenter = max(0f, ARCH_RADIUS - (uMid + 0.14f))
                val archRise = sqrt(max(0f, ARCH_RADIUS * ARCH_RADIUS - distFromArchCenter * distFromArchCenter))
                val topY = 0.08f + SPRING_HEIGHT + archRise * 0.72f
                wood.addBox(uMid, topY - 0.14f, 0f, plankW + 0.02f, 0.22f, 0.45f, 0.23f, 0.135f, 0.08f)
            }

            // 3. Three massive forged wrought-iron strap hinges wrapping across BOTH faces + raised iron rivets!
            for (strapY in floatArrayOf(0.90f, 2.45f, 3.95f)) {
                val strapLen = LEAF_WIDTH * 0.88f
                metal.addBox(strapLen * 0.5f, strapY, 0f, strapLen, 0.24f, 0.49f, 0.34f, 0.36f, 0.40f)
                // Flared forged fleur-de-lis spearhead tip at the end of each iron strap hinge
                metal.addBox(strapLen + 0.10f, strapY - 0.05f, 0f, 0.28f, 0.34f, 0.50f, 0.38f, 0.40f, 0.44f)
                for (riv in 1..4) {
                    val uRiv = riv * (strapLen * 0.22f)
                    metal.addBox(uRiv, strapY + 0.05f, 0f, 0.14f, 0.14f, 0.55f, 0.52f, 0.54f, 0.58f)
                }
            }

            // 4. Heavy forged-iron & gilded brass pull ring handles on BOTH front and back faces!
            val handleU = LEAF_WIDTH - 0.70f
            val handleY = 1.92f
            for (faceSign in floatArrayOf(-1f, 1f)) {
                // Burnished brass rosette mounting boss
                metal.addBox(handleU, handleY + 0.14f, faceSign * 0.24f, 0.36f, 0.36f, 0.12f, 0.88f, 0.72f, 0.32f)
                // Heavy iron pull ring frame (top, bottom, left, right bars forming a true hollow ring!)
                val rz = faceSign * 0.32f
                metal.addBox(handleU, handleY + 0.04f, rz, 0.40f, 0.09f, 0.09f, 0.44f, 0.46f, 0.50f)
                metal.addBox(handleU, handleY - 0.34f, rz, 0.40f, 0.09f, 0.09f, 0.44f, 0.46f, 0.50f)
                metal.addBox(handleU - 0.16f, handleY - 0.26f, rz, 0.09f, 0.34f, 0.09f, 0.44f, 0.46f, 0.50f)
                metal.addBox(handleU + 0.16f, handleY - 0.26f, rz, 0.09f, 0.34f, 0.09f, 0.44f, 0.46f, 0.50f)
            }

            return CitadelGateDoorMeshes(wood.toArray(), metal.toArray())
        }
    }

    data class GateGuardState(
        val x: Float,
        val y: Float,
        val z: Float,
        val yaw: Float,
        val phase: Float,
        val style: Int,
        var saluteBlend: Float = 0f
    )

    data class GateCarriageState(
        val type: CarriageType,
        val livR: Float, val livG: Float, val livB: Float,
        val horR: Float, val horG: Float, val horB: Float,
        val speed: Float,
        val halfSpan: Float,
        var s: Float,         // signed position along gate outward normal (-halfSpan .. +halfSpan)
        var dir: Float,       // +1f (exiting fortress) or -1f (entering fortress)
        var pauseTimer: Float,
        var wheelAngle: Float = 0f,
        var gaitPhase: Float = 0f,
        var breathPhase: Float = 0f,
        var tailPhase: Float = 0f,
        var carriageX: Float = 0f,
        var carriageY: Float = 0f,
        var carriageZ: Float = 0f,
        var horseX: Float = 0f,
        var horseY: Float = 0f,
        var horseZ: Float = 0f,
        var cosYaw: Float = 1f,
        var sinYaw: Float = 0f
    )

    data class GateTravelerState(
        val coatR: Float, val coatG: Float, val coatB: Float,
        val speed: Float,
        val halfSpan: Float,
        val laneOffset: Float,
        var s: Float,
        var dir: Float,
        var pauseTimer: Float,
        var gaitPhase: Float = 0f,
        var breathPhase: Float = 0f,
        var x: Float = 0f,
        var y: Float = 0f,
        var z: Float = 0f,
        var cosYaw: Float = 1f,
        var sinYaw: Float = 0f
    )

    data class GateInstance(
        val nameKo: String,
        val cx: Float,
        val cy: Float,
        val cz: Float,
        val outX: Float,
        val outZ: Float,
        val tanX: Float,
        val tanZ: Float,
        val leftHingeX: Float,
        val leftHingeY: Float,
        val leftHingeZ: Float,
        val rightHingeX: Float,
        val rightHingeY: Float,
        val rightHingeZ: Float,
        var openFrac: Float,
        var holdTimer: Float,
        val guards: List<GateGuardState>,
        val carriage: GateCarriageState,
        val travelers: List<GateTravelerState>
    ) {
        /** World direction (wDirX, wDirZ) of the LEFT door leaf from hinge -> meeting edge. */
        fun leftLeafRot(outPair: FloatArray) {
            val ang = easedOpenAngle()
            val ca = cos(ang); val sa = sin(ang)
            val dx = tanX * ca + outX * sa
            val dz = tanZ * ca + outZ * sa
            outPair[0] = dx
            outPair[1] = -dz
        }

        /** World direction (wDirX, wDirZ) of the RIGHT door leaf from hinge -> meeting edge. */
        fun rightLeafRot(outPair: FloatArray) {
            val ang = easedOpenAngle()
            val ca = cos(ang); val sa = sin(ang)
            val dx = -tanX * ca + outX * sa
            val dz = -tanZ * ca + outZ * sa
            outPair[0] = dx
            outPair[1] = -dz
        }

        fun easedOpenAngle(): Float {
            val t = openFrac.coerceIn(0f, 1f)
            val smooth = t * t * (3f - 2f * t)
            return smooth * MAX_OPEN_RAD
        }
    }

    var gates: List<GateInstance> = emptyList()
        private set

    var wallArchers: List<WallArcherPost> = emptyList()
        private set

    fun init() {
        val plan = WorldGeography.citadelWallPlan
        val gateNodes = plan.drySpans.flatMap { it.nodes }.filter { it.isGate }
        val list = ArrayList<GateInstance>(gateNodes.size)

        val liveryPalette = arrayOf(
            floatArrayOf(0.76f, 0.16f, 0.18f), // 0: Royal Crimson Stagecoach
            floatArrayOf(0.90f, 0.78f, 0.52f), // 1: Golden Burlap & Crate Freight Cargo Wagon
            floatArrayOf(0.88f, 0.84f, 0.74f), // 2: Cream Canvas Covered Merchant Wagon
            floatArrayOf(0.78f, 0.36f, 0.24f), // 3: Terracotta Spice-Sack & Wine-Cask Cargo Wagon
            floatArrayOf(0.18f, 0.34f, 0.66f)  // 4: Imperial Blue Mail Stagecoach
        )
        val horsePalette = arrayOf(
            floatArrayOf(0.46f, 0.28f, 0.16f), // Chestnut Bay
            floatArrayOf(0.72f, 0.68f, 0.62f), // Dapple Grey
            floatArrayOf(0.28f, 0.18f, 0.12f), // Dark Mahogany
            floatArrayOf(0.56f, 0.36f, 0.20f), // Warm Sorrel
            floatArrayOf(0.20f, 0.17f, 0.15f)  // Raven Black
        )
        val coatPalette = arrayOf(
            floatArrayOf(0.74f, 0.24f, 0.22f),
            floatArrayOf(0.22f, 0.42f, 0.72f),
            floatArrayOf(0.26f, 0.56f, 0.34f),
            floatArrayOf(0.78f, 0.58f, 0.22f),
            floatArrayOf(0.54f, 0.30f, 0.58f),
            floatArrayOf(0.32f, 0.54f, 0.56f)
        )

        for ((idx, g) in gateNodes.withIndex()) {
            val ox = g.outX
            val oz = g.outZ
            // Clockwise wall tangent perpendicular to outward normal (ox, oz)
            val tx = -oz
            val tz = ox
            val gy = WorldGeography.renderedTerrainY(g.x, g.z)

            // Exact hinge pin world coordinates matching WorldFortressWallBuilder iron pintles!
            val hingeOut = ARCH_DEPTH * 0.5f - 0.52f
            val hingeSide = ARCH_RADIUS - 0.14f
            val leftHX = g.x - tx * hingeSide + ox * hingeOut
            val leftHZ = g.z - tz * hingeSide + oz * hingeOut
            val rightHX = g.x + tx * hingeSide + ox * hingeOut
            val rightHZ = g.z + tz * hingeSide + oz * hingeOut

            // 2 Royal Spear-Wielding Gate Guards standing outside BOTH left & right sides of the gate!
            // Positioned cleanly in front of the outer twin gate towers (out = 8.4u, side = ±4.65u):
            // 1.75u clear in front of the open door sweep & 2.5u clear beside the passing road!
            val guardOut = 8.40f
            val guardSide = 4.65f
            val baseYaw = atan2(ox, oz)
            val lx = g.x + ox * guardOut - tx * guardSide
            val lz = g.z + oz * guardOut - tz * guardSide
            val rx = g.x + ox * guardOut + tx * guardSide
            val rz = g.z + oz * guardOut + tz * guardSide
            val guards = listOf(
                GateGuardState(
                    x = lx, y = WorldGeography.renderedTerrainY(lx, lz) + 0.08f, z = lz,
                    yaw = baseYaw + 0.14f, phase = idx * 1.15f + 0.2f, style = idx % 3
                ),
                GateGuardState(
                    x = rx, y = WorldGeography.renderedTerrainY(rx, rz) + 0.08f, z = rz,
                    yaw = baseYaw - 0.14f, phase = idx * 1.15f + 2.4f, style = (idx + 1) % 3
                )
            )

            // 1 Horse-Drawn Stagecoach or Covered Merchant Wagon passing right through this gate!
            val liv = liveryPalette[idx % liveryPalette.size]
            val hor = horsePalette[idx % horsePalette.size]
            // Start Gate #0 carriage approaching cleanly so users see closed -> open -> pass -> close right away!
            val startS = when (idx % 5) {
                0 -> -25f
                1 -> 28f
                2 -> -34f
                3 -> 36f
                else -> -29f
            }
            val startDir = if (startS < 0f) 1f else -1f
            val carriageType = when (idx % 5) {
                0, 4 -> CarriageType.STAGECOACH
                1, 3 -> CarriageType.CARGO_WAGON
                else -> CarriageType.COVERED_WAGON
            }
            val carriage = GateCarriageState(
                type = carriageType,
                livR = liv[0], livG = liv[1], livB = liv[2],
                horR = hor[0], horG = hor[1], horB = hor[2],
                speed = if (carriageType == CarriageType.CARGO_WAGON) 4.95f else 5.4f + (idx % 3) * 0.45f,
                halfSpan = 54f,
                s = startS,
                dir = startDir,
                pauseTimer = 0f,
                gaitPhase = idx * 1.3f,
                breathPhase = idx * 0.9f,
                tailPhase = idx * 1.7f
            )

            // 2 Walking Travelers staggered in opposite half-cycles so gates clearly close between passages
            val c1 = coatPalette[(idx * 2) % coatPalette.size]
            val c2 = coatPalette[(idx * 2 + 1) % coatPalette.size]
            val travelers = listOf(
                GateTravelerState(
                    coatR = c1[0], coatG = c1[1], coatB = c1[2],
                    speed = 2.55f + (idx % 2) * 0.25f,
                    halfSpan = 42f,
                    laneOffset = 1.42f,
                    s = 34f,
                    dir = -1f,
                    pauseTimer = 1.5f + idx * 0.6f,
                    gaitPhase = idx * 0.8f,
                    breathPhase = idx * 1.1f
                ),
                GateTravelerState(
                    coatR = c2[0], coatG = c2[1], coatB = c2[2],
                    speed = 2.35f + ((idx + 1) % 2) * 0.25f,
                    halfSpan = 44f,
                    laneOffset = -1.42f,
                    s = -38f,
                    dir = 1f,
                    pauseTimer = 3.2f + idx * 0.5f,
                    gaitPhase = idx * 1.6f + 2.1f,
                    breathPhase = idx * 0.7f + 1.4f
                )
            )

            list.add(
                GateInstance(
                    nameKo = g.gateNameKo ?: "왕관 성문",
                    cx = g.x, cy = gy, cz = g.z,
                    outX = ox, outZ = oz,
                    tanX = tx, tanZ = tz,
                    leftHingeX = leftHX, leftHingeY = gy, leftHingeZ = leftHZ,
                    rightHingeX = rightHX, rightHingeY = gy, rightHingeZ = rightHZ,
                    openFrac = 0f,
                    holdTimer = 0f,
                    guards = guards,
                    carriage = carriage,
                    travelers = travelers
                )
            )
        }
        gates = list
        wallArchers = WorldFortressWallBuilder.buildWallArcherPosts(plan)
        step(0.016f, null, null)
    }

    /**
     * Steps all passing gate carriages, walking travelers, spear-guard salutes, and smooth
     * opening/closing double door swing motion at 60 FPS!
     */
    fun step(dt: Float, villageCarriages: CarriageSim?, villageCreatures: LivingCreatureSim?) {
        val safeDt = dt.coerceIn(0.001f, 0.08f)
        val hitchTotal = abs(CarriageMeshBuilder.HORSE_HITCH_Z) + CarriageMeshBuilder.CARRIAGE_HITCH_Z

        for (gate in gates) {
            var trafficNear = false

            // 1. Step gate-passing horse-drawn carriage
            val c = gate.carriage
            c.breathPhase = (c.breathPhase + 1.95f * safeDt) % TWO_PI
            c.tailPhase = (c.tailPhase + 2.6f * safeDt) % TWO_PI
            if (c.pauseTimer > 0f) {
                c.pauseTimer -= safeDt
            } else {
                val ds = c.speed * safeDt
                c.s += c.dir * ds
                c.wheelAngle = (c.wheelAngle + ds * 1.95f) % TWO_PI
                c.gaitPhase = (c.gaitPhase + ds * 2.45f) % TWO_PI
                if (c.s >= c.halfSpan) {
                    c.s = c.halfSpan
                    c.dir = -1f
                    c.pauseTimer = 3.6f
                } else if (c.s <= -c.halfSpan) {
                    c.s = -c.halfSpan
                    c.dir = 1f
                    c.pauseTimer = 3.6f
                }
            }
            val fwdX = gate.outX * c.dir
            val fwdZ = gate.outZ * c.dir
            val laneSide = 0.42f * c.dir
            c.carriageX = gate.cx + gate.outX * c.s + gate.tanX * laneSide
            c.carriageZ = gate.cz + gate.outZ * c.s + gate.tanZ * laneSide
            c.carriageY = WorldGeography.renderedTerrainY(c.carriageX, c.carriageZ) + 0.20f
            c.horseX = c.carriageX + fwdX * hitchTotal
            c.horseZ = c.carriageZ + fwdZ * hitchTotal
            c.horseY = WorldGeography.renderedTerrainY(c.horseX, c.horseZ) + 0.20f
            // Local +Z forward -> uActorRot = (cosYaw, sinYaw) = (fwdZ, fwdX)
            c.cosYaw = fwdZ
            c.sinYaw = fwdX

            if (abs(c.s) < OPEN_TRIGGER_DIST || abs(c.s + c.dir * hitchTotal) < OPEN_TRIGGER_DIST) {
                trafficNear = true
            }

            // 2. Step walking travelers crossing the gatehouse
            for (tr in gate.travelers) {
                tr.breathPhase = (tr.breathPhase + 2.1f * safeDt) % TWO_PI
                if (tr.pauseTimer > 0f) {
                    tr.pauseTimer -= safeDt
                } else {
                    val ds = tr.speed * safeDt
                    tr.s += tr.dir * ds
                    tr.gaitPhase = (tr.gaitPhase + ds * 3.15f) % TWO_PI
                    if (tr.s >= tr.halfSpan) {
                        tr.s = tr.halfSpan
                        tr.dir = -1f
                        tr.pauseTimer = 4.8f
                    } else if (tr.s <= -tr.halfSpan) {
                        tr.s = -tr.halfSpan
                        tr.dir = 1f
                        tr.pauseTimer = 4.8f
                    }
                }
                val tFwdX = gate.outX * tr.dir
                val tFwdZ = gate.outZ * tr.dir
                tr.x = gate.cx + gate.outX * tr.s + gate.tanX * tr.laneOffset
                tr.z = gate.cz + gate.outZ * tr.s + gate.tanZ * tr.laneOffset
                tr.y = WorldGeography.renderedTerrainY(tr.x, tr.z) + 0.20f
                tr.cosYaw = tFwdZ
                tr.sinYaw = tFwdX

                if (abs(tr.s) < OPEN_TRIGGER_DIST - 2.5f) {
                    trafficNear = true
                }
            }

            // 3. Also react if any other village carriage or villager approaches the gate!
            if (!trafficNear && villageCarriages != null) {
                val r2 = OPEN_TRIGGER_DIST * OPEN_TRIGGER_DIST
                for (k in 0 until villageCarriages.visCount) {
                    val dx = villageCarriages.visCarriageX[k] - gate.cx
                    val dz = villageCarriages.visCarriageZ[k] - gate.cz
                    if (dx * dx + dz * dz < r2) {
                        trafficNear = true
                        break
                    }
                }
            }
            if (!trafficNear && villageCreatures != null) {
                val r2 = (OPEN_TRIGGER_DIST - 2f) * (OPEN_TRIGGER_DIST - 2f)
                for (k in 0 until villageCreatures.visVillagerCount) {
                    val dx = villageCreatures.visVillagerX[k] - gate.cx
                    val dz = villageCreatures.visVillagerZ[k] - gate.cz
                    if (dx * dx + dz * dz < r2) {
                        trafficNear = true
                        break
                    }
                }
            }

            // 4. Smooth heavy oak door opening/closing kinematics!
            if (trafficNear) {
                gate.holdTimer = HOLD_OPEN_SEC
                gate.openFrac = (gate.openFrac + safeDt * 1.55f).coerceAtMost(1f)
            } else if (gate.holdTimer > 0f) {
                gate.holdTimer -= safeDt
                gate.openFrac = (gate.openFrac + safeDt * 1.55f).coerceAtMost(1f)
            } else {
                gate.openFrac = (gate.openFrac - safeDt * 1.10f).coerceAtLeast(0f)
            }

            // 5. Smoothly animate both spear guards into alert salute when gate opens!
            val targetSalute = if (gate.openFrac > 0.15f) 1f else 0f
            for (guard in gate.guards) {
                guard.saluteBlend += (targetSalute - guard.saluteBlend) * (safeDt * 4.5f).coerceIn(0f, 1f)
            }
        }
    }
}
