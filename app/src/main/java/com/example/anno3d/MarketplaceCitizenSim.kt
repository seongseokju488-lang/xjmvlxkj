package com.example.anno3d

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Real-time, zero-allocation stateful human AI & biomechanical gait simulator for **아노 대시장**
 * (Grand Marketplace), implementing the exact same organic villager AI architecture as the locked
 * central village's `LivingCreatureSim`:
 *
 *  - Stateful `WALKING / PAUSED / TURNING` state machine with smooth exponential acceleration & deceleration
 *  - Organic curated marketplace corridors (Outer Stall Avenue, Inner Fountain Promenade, Grand Hall
 *    Arcade Forecourt & South Entry Promenade) with smooth curved cornering & gentle lateral lane weaving
 *  - Distance-integrated anatomical stride phase (`gaitPhase += curSpeed * STRIDE_RAD_PER_M * dt`) so
 *    feet plant firmly on the cobblestones with **zero foot skating** at every speed and pause
 *  - Head-led rate-limited turns with natural body turn-banking (`angularVel`)
 *  - Spontaneous browsing pauses in front of the 10 guild stalls, Lion Fountain & Weighing Pavilion with
 *    damped head yaw/pitch glances toward nearby wares, fountain, or passing citizens
 *  - Soft personal-space separation & obstacle avoidance (Lion Fountain, Merchant Wagon, Weighing Pavilion)
 *    so citizens organically step around each other and never clip through structures
 *  - Alive Merchants staffing all 10 stalls who step along their counters with real walking gait,
 *    turn their gaze toward passing shoppers, and offer warm welcoming hand gestures
 */
class MarketplaceCitizenSim {

    companion object {
        private const val TWO_PI = (PI * 2.0).toFloat()
        private const val HALF_PI = (PI * 0.5).toFloat()

        // Exact locked-village villager AI states
        const val STATE_WALKING = 0
        const val STATE_PAUSED = 1
        const val STATE_TURNING = 2

        /**
         * Anatomical stride calibration for our 1.72m marketplace citizen mesh:
         * Hip height = 0.86m, peak hip swing = 0.48 rad -> 1 full 2-step gait cycle (2*PI rad)
         * covers ~1.58m on the ground -> 2*PI / 1.58 = 3.98 rad per meter traveled.
         * Guarantees planted stance feet match ground velocity 1:1 (zero foot skating!).
         */
        const val STRIDE_RAD_PER_M = 3.98f

        // Curated marketplace promenade waypoint loops (local coordinates around MARKETPLACE_X/Z):
        // Loop 0: Grand Outer Stall Promenade (visits West Row -> South Promenade -> East Row -> Grand Hall Forecourt)
        private val OUTER_LOOP_X = floatArrayOf(
            -10.6f, -10.6f, -10.2f, -6.2f, -1.8f, 1.8f, 6.2f, 10.2f, 10.6f, 10.6f, 9.6f, 4.4f, 0.0f, -4.4f, -9.6f
        )
        private val OUTER_LOOP_Z = floatArrayOf(
            -5.6f, 1.4f, 9.8f, 11.1f, 11.4f, 11.4f, 11.1f, 9.8f, 1.4f, -5.6f, -6.5f, -6.5f, -6.2f, -6.5f, -6.5f
        )

        // Loop 1: Inner Fountain Promenade (scenic sunlit octagon circling the 16-facet Lion Fountain)
        private val FOUNTAIN_LOOP_X = floatArrayOf(
            -5.6f, -4.2f, 0.0f, 4.2f, 5.6f, 4.2f, 0.0f, -4.2f
        )
        private val FOUNTAIN_LOOP_Z = floatArrayOf(
            1.2f, 5.6f, 6.9f, 5.6f, 1.2f, -3.2f, -4.4f, -3.2f
        )

        // Loop 2: East-West Cross Promenade & Grand Hall Arcade Loop (brings foot traffic through main avenues)
        private val ARCADE_LOOP_X = floatArrayOf(
            -11.2f, -5.2f, 0.0f, 5.2f, 11.0f, 10.8f, 4.8f, 0.0f, -4.8f, -10.8f
        )
        private val ARCADE_LOOP_Z = floatArrayOf(
            -6.4f, -6.4f, -5.8f, -6.4f, -6.4f, 1.6f, 6.8f, 7.6f, 6.8f, 1.6f
        )

        // Points of interest citizens naturally glance toward when pausing (stalls, fountain, grand hall)
        private val POI_X = floatArrayOf(
            -14.0f, -14.0f, -14.0f, -14.0f, // West 4 stalls
            14.0f, 14.0f, 14.0f, 14.0f,     // East 4 stalls
            -5.8f, 5.8f,                    // South 2 stalls
            0.0f,                           // Central Lion Fountain
            0.0f,                           // Grand Market Hall Arcade
            -8.2f                           // Weighing Pavilion & Notice Board
        )
        private val POI_Z = floatArrayOf(
            -6.8f, -2.0f, 5.2f, 10.0f,
            -6.8f, -2.0f, 5.2f, 10.0f,
            13.7f, 13.7f,
            1.2f,
            -8.4f,
            1.7f
        )
    }

    class CitizenState(
        val index: Int,
        val role: MarketCitizenRole,
        val coatR: Float,
        val coatG: Float,
        val coatB: Float,
        val homeX: Float,
        val homeZ: Float,
        val homeYaw: Float,
        val routeId: Int,
        var routeDir: Int,
        var wpIdx: Int,
        val baseSpeed: Float,
        val phase: Float
    ) {
        var lx: Float = homeX
        var lz: Float = homeZ
        var yaw: Float = homeYaw
        var angularVel: Float = 0f
        var curSpeed: Float = if (role == MarketCitizenRole.SHOPPER) baseSpeed * 0.72f else 0f

        var state: Int = if (role == MarketCitizenRole.SHOPPER) STATE_WALKING else STATE_PAUSED
        var stateTimer: Float = if (role == MarketCitizenRole.SHOPPER) 4.0f else 2.0f
        var pauseCooldown: Float = 2.5f

        var laneOff: Float = 0f
        var laneTarget: Float = 0f
        var laneTimer: Float = 2.0f

        // Merchant stall counter pacing offset along stall axis
        var merchantSlide: Float = 0f
        var merchantSlideTarget: Float = 0f

        // Biomechanical gait & expression channels (exact LivingCreatureSim convention)
        var gaitPhase: Float = phase * 3.7f
        var walkBlend: Float = if (role == MarketCitizenRole.SHOPPER) 0.75f else 0f
        var breathPhase: Float = phase * 2.1f
        var gestureBlend: Float = 0f
        var gestureTarget: Float = 0f

        var headYaw: Float = 0f
        var headYawTarget: Float = 0f
        var headPitch: Float = 0f
        var headPitchTarget: Float = 0f
        var headTimer: Float = 1.4f
        var turnTargetYaw: Float = homeYaw
    }

    var citizens: Array<CitizenState> = emptyArray()
        private set
    var count: Int = 0
        private set

    // Pre-allocated flat render arrays (zero GC pressure per frame)
    var visX = FloatArray(0); private set
    var visY = FloatArray(0); private set
    var visZ = FloatArray(0); private set
    var visCosY = FloatArray(0); private set
    var visSinY = FloatArray(0); private set
    var visGait = FloatArray(0); private set
    var visWalk = FloatArray(0); private set
    var visBreath = FloatArray(0); private set
    var visGest = FloatArray(0); private set
    var visHeadYaw = FloatArray(0); private set
    var visHeadPitch = FloatArray(0); private set
    var visBank = FloatArray(0); private set
    var visCoatR = FloatArray(0); private set
    var visCoatG = FloatArray(0); private set
    var visCoatB = FloatArray(0); private set

    private var simTime = 0f
    private var rng = 0x5EED9123.toInt()
    private var originX = WorldGeography.MARKETPLACE_X
    private var originZ = WorldGeography.MARKETPLACE_Z

    private fun nextRand(): Float {
        var x = rng
        x = x xor (x shl 13)
        x = x xor (x ushr 17)
        x = x xor (x shl 5)
        rng = x
        return (x and 0x7FFFFFFF) / 2147483647f
    }

    private fun randRange(lo: Float, hi: Float): Float = lo + (hi - lo) * nextRand()

    private fun wrapAngle(a: Float): Float {
        var r = a
        while (r > PI) r -= TWO_PI
        while (r < -PI) r += TWO_PI
        return r
    }

    private fun loopX(routeId: Int): FloatArray = when (routeId) {
        1 -> FOUNTAIN_LOOP_X
        2 -> ARCADE_LOOP_X
        else -> OUTER_LOOP_X
    }

    private fun loopZ(routeId: Int): FloatArray = when (routeId) {
        1 -> FOUNTAIN_LOOP_Z
        2 -> ARCADE_LOOP_Z
        else -> OUTER_LOOP_Z
    }

    fun init(actors: List<MarketCitizenActor>) {
        originX = WorldGeography.MARKETPLACE_X
        originZ = WorldGeography.MARKETPLACE_Z
        simTime = 0f
        rng = 0x5EED9123.toInt()

        count = actors.size
        citizens = Array(count) { i ->
            val a = actors[i]
            val routeId = a.loopIndex.coerceIn(0, 2)
            val routeDir = if (i % 2 == 0) 1 else -1
            val lxArr = loopX(routeId)
            val lzArr = loopZ(routeId)
            // Find closest waypoint on the citizen's promenade loop
            var bestWp = 0
            var bestD2 = Float.MAX_VALUE
            if (a.role == MarketCitizenRole.SHOPPER) {
                for (w in lxArr.indices) {
                    val dx = lxArr[w] - a.homeLx
                    val dz = lzArr[w] - a.homeLz
                    val d2 = dx * dx + dz * dz
                    if (d2 < bestD2) {
                        bestD2 = d2
                        bestWp = w
                    }
                }
            }
            val nextWp = (bestWp + routeDir + lxArr.size) % lxArr.size
            val initYaw = if (a.role == MarketCitizenRole.SHOPPER) {
                atan2(lxArr[nextWp] - a.homeLx, lzArr[nextWp] - a.homeLz)
            } else {
                a.faceYaw
            }

            CitizenState(
                index = i,
                role = a.role,
                coatR = a.coatR,
                coatG = a.coatG,
                coatB = a.coatB,
                homeX = a.homeLx,
                homeZ = a.homeLz,
                homeYaw = a.faceYaw,
                routeId = routeId,
                routeDir = routeDir,
                wpIdx = nextWp,
                baseSpeed = if (a.role == MarketCitizenRole.SHOPPER) a.walkSpeed.coerceIn(0.95f, 1.50f) else 0.72f,
                phase = a.phaseOffset
            ).apply {
                lx = a.homeLx
                lz = a.homeLz
                yaw = initYaw
                laneOff = randRange(-0.55f, 0.55f)
                laneTarget = laneOff
                laneTimer = randRange(1.8f, 4.5f)
                pauseCooldown = randRange(1.5f, 5.5f)
                headTimer = randRange(0.8f, 2.6f)
                // Stagger some shoppers in PAUSED state initially so the square looks immediately natural
                if (role == MarketCitizenRole.SHOPPER && i % 4 == 3) {
                    state = STATE_PAUSED
                    stateTimer = randRange(1.4f, 3.4f)
                    curSpeed = 0f
                    walkBlend = 0f
                } else if (role == MarketCitizenRole.MERCHANT) {
                    state = STATE_PAUSED
                    stateTimer = randRange(1.8f, 4.8f)
                    curSpeed = 0f
                    walkBlend = 0f
                }
            }
        }

        visX = FloatArray(count)
        visY = FloatArray(count)
        visZ = FloatArray(count)
        visCosY = FloatArray(count)
        visSinY = FloatArray(count)
        visGait = FloatArray(count)
        visWalk = FloatArray(count)
        visBreath = FloatArray(count)
        visGest = FloatArray(count)
        visHeadYaw = FloatArray(count)
        visHeadPitch = FloatArray(count)
        visBank = FloatArray(count)
        visCoatR = FloatArray(count) { citizens[it].coatR }
        visCoatG = FloatArray(count) { citizens[it].coatG }
        visCoatB = FloatArray(count) { citizens[it].coatB }

        syncVisuals()
    }

    fun step(rawDt: Float) {
        if (count == 0) return
        val dt = rawDt.coerceIn(0.001f, 0.05f)
        simTime += dt

        // Keep origin synced if map mode switched
        originX = WorldGeography.MARKETPLACE_X
        originZ = WorldGeography.MARKETPLACE_Z

        for (i in 0 until count) {
            val c = citizens[i]
            if (c.role == MarketCitizenRole.SHOPPER) {
                stepShopper(c, dt)
            } else {
                stepMerchant(c, dt)
            }
        }
        syncVisuals()
    }

    private fun stepShopper(v: CitizenState, dt: Float) {
        val lxArr = loopX(v.routeId)
        val lzArr = loopZ(v.routeId)
        val wpCount = lxArr.size

        // Subtle lateral lane drift (identical to LivingCreatureSim villager weaving)
        v.laneTimer -= dt
        if (v.laneTimer <= 0f) {
            v.laneTarget = randRange(-0.75f, 0.75f)
            v.laneTimer = randRange(2.4f, 5.4f)
        }
        v.laneOff += (v.laneTarget - v.laneOff) * min(1f, dt * 1.15f)

        when (v.state) {
            STATE_WALKING -> {
                v.pauseCooldown -= dt

                // Current & next waypoint for smooth tangent & lateral lane offset
                val txBase = lxArr[v.wpIdx]
                val tzBase = lzArr[v.wpIdx]
                val prevIdx = (v.wpIdx - v.routeDir + wpCount) % wpCount
                var segDx = txBase - lxArr[prevIdx]
                var segDz = tzBase - lzArr[prevIdx]
                val segLen = max(0.1f, sqrt(segDx * segDx + segDz * segDz))
                segDx /= segLen; segDz /= segLen
                // Perpendicular lateral lane vector
                val perpX = -segDz
                val perpZ = segDx

                val goalX = txBase + perpX * v.laneOff
                val goalZ = tzBase + perpZ * v.laneOff

                val toX = goalX - v.lx
                val toZ = goalZ - v.lz
                val distToGoal = sqrt(toX * toX + toZ * toZ)

                // Advance waypoint smoothly before reaching exact corner (curved cornering, zero sharp snaps!)
                if (distToGoal < 1.15f) {
                    // Occasional spontaneous U-turn at major plaza junctions (12% chance, just like locked village!)
                    if (nextRand() < 0.10f && v.pauseCooldown <= 0f) {
                        v.routeDir = -v.routeDir
                        v.wpIdx = (v.wpIdx + v.routeDir + wpCount) % wpCount
                        v.turnTargetYaw = atan2(lxArr[v.wpIdx] - v.lx, lzArr[v.wpIdx] - v.lz)
                        v.state = STATE_TURNING
                        v.stateTimer = randRange(0.75f, 1.35f)
                        v.pauseCooldown = randRange(4.5f, 9.0f)
                        return
                    } else {
                        v.wpIdx = (v.wpIdx + v.routeDir + wpCount) % wpCount
                    }
                }

                // Desired steering direction + soft personal-space repulsion + obstacle avoidance
                var steerX = toX / max(0.05f, distToGoal)
                var steerZ = toZ / max(0.05f, distToGoal)

                // Soft personal-space repulsion from other shoppers (never walk through another person!)
                for (j in 0 until count) {
                    if (j == v.index) continue
                    val o = citizens[j]
                    val dx = v.lx - o.lx
                    val dz = v.lz - o.lz
                    val d2 = dx * dx + dz * dz
                    if (d2 in 0.0004f..2.25f) {
                        val d = sqrt(d2)
                        val push = ((1.50f - d) / 1.50f) * 1.15f
                        steerX += (dx / d) * push
                        steerZ += (dz / d) * push
                    }
                }

                // Obstacle keep-outs: Central Lion Fountain (0, 1.2, r=4.15m), Weighing Pavilion (-8.2, 1.7, r=1.55m), Merchant Wagon (8.8, 1.5, r=2.35m)
                steerX += obstaclePushX(v.lx, v.lz, 0f, 1.2f, 4.15f)
                steerZ += obstaclePushZ(v.lx, v.lz, 0f, 1.2f, 4.15f)
                steerX += obstaclePushX(v.lx, v.lz, -8.2f, 1.7f, 1.55f)
                steerZ += obstaclePushZ(v.lx, v.lz, -8.2f, 1.7f, 1.55f)
                steerX += obstaclePushX(v.lx, v.lz, 8.8f, 1.5f, 2.35f)
                steerZ += obstaclePushZ(v.lx, v.lz, 8.8f, 1.5f, 2.35f)

                val steerLen = sqrt(steerX * steerX + steerZ * steerZ)
                val targetYaw = if (steerLen > 1e-4f) atan2(steerX, steerZ) else v.yaw

                val yawErr = wrapAngle(targetYaw - v.yaw)
                val maxTurn = 3.15f * dt
                val yawStep = yawErr.coerceIn(-maxTurn, maxTurn)
                v.yaw = wrapAngle(v.yaw + yawStep)
                v.angularVel += ((yawStep / dt) - v.angularVel) * min(1f, dt * 6.5f)

                // Natural strolling pace modulation + smooth slowdown on sharp corners
                val cornerSlow = (1f - min(1f, abs(yawErr) / 1.25f) * 0.42f)
                val paceMod = 0.93f + 0.11f * sin(simTime * 0.44f + v.phase)
                val desiredSpeed = v.baseSpeed * paceMod * cornerSlow
                v.curSpeed += (desiredSpeed - v.curSpeed) * min(1f, dt * 3.2f)

                v.lx += sin(v.yaw) * v.curSpeed * dt
                v.lz += cos(v.yaw) * v.curSpeed * dt

                // Soft plaza boundary clamp so shoppers stay cleanly on cobblestones
                v.lx = v.lx.coerceIn(-12.2f, 12.2f)
                v.lz = v.lz.coerceIn(-7.2f, 12.2f)

                // Spontaneous natural browsing / sightseeing pause near stalls or fountain!
                if (v.pauseCooldown <= 0f) {
                    if (nextRand() < 0.34f * dt) {
                        v.state = STATE_PAUSED
                        v.stateTimer = randRange(1.8f, 4.6f)
                        v.pauseCooldown = randRange(4.8f, 10.5f)
                        // Aim head glance toward the nearest market stall or fountain!
                        aimHeadAtNearestPoi(v)
                    }
                }
            }

            STATE_PAUSED -> {
                v.stateTimer -= dt
                v.curSpeed += (0f - v.curSpeed) * min(1f, dt * 4.8f)
                v.angularVel += (0f - v.angularVel) * min(1f, dt * 6.0f)

                // Slowly turn body slightly toward point of interest when browsing a stall
                if (abs(v.headYawTarget) > 0.65f) {
                    val gentleTurn = (v.headYawTarget * 0.55f).coerceIn(-1.4f, 1.4f) * dt
                    v.yaw = wrapAngle(v.yaw + gentleTurn)
                    v.headYawTarget = wrapAngle(v.headYawTarget - gentleTurn)
                }

                // Occasional gentle pointing/browsing gesture while paused at a stall
                v.gestureTarget = if (v.stateTimer > 0.9f && sin(simTime * 1.4f + v.phase) > 0.55f) 0.28f else 0f

                if (v.curSpeed > 0.02f) {
                    v.lx += sin(v.yaw) * v.curSpeed * dt
                    v.lz += cos(v.yaw) * v.curSpeed * dt
                }
                if (v.stateTimer <= 0f) {
                    v.gestureTarget = 0f
                    v.state = STATE_WALKING
                }
            }

            STATE_TURNING -> {
                v.stateTimer -= dt
                val yawErr = wrapAngle(v.turnTargetYaw - v.yaw)
                val maxTurn = 2.65f * dt
                val yawStep = yawErr.coerceIn(-maxTurn, maxTurn)
                v.yaw = wrapAngle(v.yaw + yawStep)
                v.angularVel += ((yawStep / dt) - v.angularVel) * min(1f, dt * 7.0f)

                // Graceful curved turn arc (matching LivingCreatureSim locked village!)
                val turnSpeed = v.baseSpeed * 0.30f
                v.curSpeed += (turnSpeed - v.curSpeed) * min(1f, dt * 3.8f)
                v.lx += sin(v.yaw) * v.curSpeed * dt
                v.lz += cos(v.yaw) * v.curSpeed * dt
                v.gestureTarget = 0f

                if (abs(yawErr) < 0.09f || v.stateTimer <= 0f) {
                    v.state = STATE_WALKING
                }
            }
        }

        // Exact distance-integrated stride phase -> ZERO foot skating!
        v.gaitPhase = (v.gaitPhase + v.curSpeed * STRIDE_RAD_PER_M * dt) % TWO_PI
        val targetWalk = (v.curSpeed / max(0.35f, v.baseSpeed)).coerceIn(0f, 1f)
        v.walkBlend += (targetWalk - v.walkBlend) * min(1f, dt * (if (targetWalk > v.walkBlend) 4.4f else 5.4f))
        v.breathPhase = (v.breathPhase + dt * (1.85f + v.walkBlend * 0.65f)) % TWO_PI
        v.gestureBlend += (v.gestureTarget - v.gestureBlend) * min(1f, dt * 3.6f)

        // Independent organic head glances (exact LivingCreatureSim damping)
        v.headTimer -= dt
        if (v.headTimer <= 0f) {
            when (v.state) {
                STATE_TURNING -> {
                    val dirSign = if (wrapAngle(v.turnTargetYaw - v.yaw) >= 0f) 1f else -1f
                    v.headYawTarget = dirSign * 0.46f
                    v.headPitchTarget = -0.02f
                    v.headTimer = 0.55f
                }
                STATE_PAUSED -> {
                    aimHeadAtNearestPoi(v)
                    v.headTimer = randRange(1.2f, 2.4f)
                }
                else -> {
                    // Gently look toward nearby stalls or strolling neighbors
                    v.headYawTarget = randRange(-0.42f, 0.42f)
                    v.headPitchTarget = randRange(-0.08f, 0.06f)
                    v.headTimer = randRange(1.4f, 3.6f)
                }
            }
        }
        v.headYaw += (v.headYawTarget - v.headYaw) * min(1f, dt * 4.2f)
        v.headPitch += (v.headPitchTarget - v.headPitch) * min(1f, dt * 3.6f)
    }

    private fun stepMerchant(m: CitizenState, dt: Float) {
        // Determine counter tangent axis (perpendicular to merchant's home facing direction)
        val tanX = cos(m.homeYaw)
        val tanZ = -sin(m.homeYaw)

        // Check if any shopper is passing close in front of this stall -> greet them!
        var nearestShopperDist = 99f
        var nearestShopperDx = 0f
        var nearestShopperDz = 0f
        for (j in 0 until count) {
            val o = citizens[j]
            if (o.role != MarketCitizenRole.SHOPPER) continue
            val dx = o.lx - m.lx
            val dz = o.lz - m.lz
            val d = sqrt(dx * dx + dz * dz)
            if (d < nearestShopperDist) {
                nearestShopperDist = d
                nearestShopperDx = dx
                nearestShopperDz = dz
            }
        }
        val shopperNear = nearestShopperDist < 6.4f

        when (m.state) {
            STATE_WALKING -> {
                // Step naturally along the stall counter to tend wares!
                val err = m.merchantSlideTarget - m.merchantSlide
                if (abs(err) < 0.06f) {
                    m.state = STATE_PAUSED
                    m.stateTimer = randRange(2.4f, 5.8f)
                    m.curSpeed = 0f
                } else {
                    val dir = if (err > 0f) 1f else -1f
                    val stepYaw = atan2(tanX * dir, tanZ * dir)
                    val yawErr = wrapAngle(stepYaw - m.yaw)
                    val yawStep = yawErr.coerceIn(-3.0f * dt, 3.0f * dt)
                    m.yaw = wrapAngle(m.yaw + yawStep)
                    m.angularVel += ((yawStep / dt) - m.angularVel) * min(1f, dt * 6.5f)

                    val targetSpd = m.baseSpeed * (1f - min(1f, abs(yawErr) / 1.4f) * 0.5f)
                    m.curSpeed += (targetSpd - m.curSpeed) * min(1f, dt * 3.6f)
                    m.merchantSlide += dir * m.curSpeed * dt
                    m.lx = m.homeX + tanX * m.merchantSlide
                    m.lz = m.homeZ + tanZ * m.merchantSlide
                    m.gestureTarget = 0f
                }
            }
            else -> {
                // Standing behind counter: face plaza, track passing shoppers & offer warm wave!
                m.stateTimer -= dt
                m.curSpeed += (0f - m.curSpeed) * min(1f, dt * 5.2f)
                val targetFaceYaw = if (shopperNear) {
                    // Gently angle shoulders toward passing customer without turning back on counter
                    val toShopperYaw = atan2(nearestShopperDx, nearestShopperDz)
                    val delta = wrapAngle(toShopperYaw - m.homeYaw).coerceIn(-0.52f, 0.52f)
                    wrapAngle(m.homeYaw + delta)
                } else {
                    m.homeYaw
                }
                val yawErr = wrapAngle(targetFaceYaw - m.yaw)
                val yawStep = yawErr.coerceIn(-2.2f * dt, 2.2f * dt)
                m.yaw = wrapAngle(m.yaw + yawStep)
                m.angularVel += ((yawStep / dt) - m.angularVel) * min(1f, dt * 6.0f)

                // Warm welcoming merchant gesture when a shopper strolls past or periodically beckoning!
                val wavePulse = 0.5f + 0.5f * sin(simTime * 1.9f + m.phase * 1.7f)
                m.gestureTarget = if (shopperNear) {
                    0.45f + 0.45f * wavePulse
                } else if (sin(simTime * 0.42f + m.phase) > 0.65f) {
                    0.32f * wavePulse
                } else {
                    0f
                }

                if (m.stateTimer <= 0f && !shopperNear) {
                    m.merchantSlideTarget = randRange(-0.68f, 0.68f)
                    if (abs(m.merchantSlideTarget - m.merchantSlide) > 0.22f) {
                        m.state = STATE_WALKING
                    } else {
                        m.stateTimer = randRange(2.0f, 4.5f)
                    }
                }
            }
        }

        // Distance-integrated gait phase & smooth blend
        m.gaitPhase = (m.gaitPhase + m.curSpeed * STRIDE_RAD_PER_M * dt) % TWO_PI
        val targetWalk = (m.curSpeed / 0.85f).coerceIn(0f, 1f)
        m.walkBlend += (targetWalk - m.walkBlend) * min(1f, dt * 5.0f)
        m.breathPhase = (m.breathPhase + dt * 1.75f) % TWO_PI
        m.gestureBlend += (m.gestureTarget - m.gestureBlend) * min(1f, dt * 3.4f)

        // Head gaze: follow nearby shopper smoothly or inspect counter wares
        m.headTimer -= dt
        if (shopperNear) {
            val toShopperYaw = atan2(nearestShopperDx, nearestShopperDz)
            m.headYawTarget = wrapAngle(toShopperYaw - m.yaw).coerceIn(-0.68f, 0.68f)
            m.headPitchTarget = -0.02f
        } else if (m.headTimer <= 0f) {
            m.headYawTarget = randRange(-0.46f, 0.46f)
            m.headPitchTarget = randRange(-0.18f, 0.04f)
            m.headTimer = randRange(1.4f, 3.4f)
        }
        m.headYaw += (m.headYawTarget - m.headYaw) * min(1f, dt * 4.5f)
        m.headPitch += (m.headPitchTarget - m.headPitch) * min(1f, dt * 3.8f)
    }

    private fun aimHeadAtNearestPoi(v: CitizenState) {
        var bestDist = 99f
        var bestDx = 0f
        var bestDz = 0f
        for (k in POI_X.indices) {
            val dx = POI_X[k] - v.lx
            val dz = POI_Z[k] - v.lz
            val d = sqrt(dx * dx + dz * dz)
            if (d < bestDist) {
                bestDist = d
                bestDx = dx
                bestDz = dz
            }
        }
        val poiYaw = atan2(bestDx, bestDz)
        val rel = wrapAngle(poiYaw - v.yaw)
        v.headYawTarget = rel.coerceIn(-0.82f, 0.82f)
        v.headPitchTarget = randRange(-0.16f, 0.06f)
    }

    private fun obstaclePushX(x: Float, z: Float, ox: Float, oz: Float, radius: Float): Float {
        val dx = x - ox; val dz = z - oz
        val d2 = dx * dx + dz * dz
        if (d2 >= radius * radius || d2 < 1e-4f) return 0f
        val d = sqrt(d2)
        return (dx / d) * ((radius - d) / radius) * 2.4f
    }

    private fun obstaclePushZ(x: Float, z: Float, ox: Float, oz: Float, radius: Float): Float {
        val dx = x - ox; val dz = z - oz
        val d2 = dx * dx + dz * dz
        if (d2 >= radius * radius || d2 < 1e-4f) return 0f
        val d = sqrt(d2)
        return (dz / d) * ((radius - d) / radius) * 2.4f
    }

    private fun syncVisuals() {
        val ls = WorldGeography.OUTER_LANDMARK_SCALE
        for (i in 0 until count) {
            val c = citizens[i]
            val wx = originX + c.lx * ls
            val wz = originZ + c.lz * ls
            visX[i] = wx
            visY[i] = WorldMarketplaceBuilder.renderedTerrainY(wx, wz) + 0.068f * ls
            visZ[i] = wz
            visCosY[i] = cos(c.yaw) * ls
            visSinY[i] = sin(c.yaw) * ls
            visGait[i] = c.gaitPhase
            visWalk[i] = c.walkBlend
            visBreath[i] = c.breathPhase
            visGest[i] = c.gestureBlend
            visHeadYaw[i] = c.headYaw
            visHeadPitch[i] = c.headPitch
            visBank[i] = (c.angularVel * 0.20f).coerceIn(-0.42f, 0.42f)
        }
    }
}
