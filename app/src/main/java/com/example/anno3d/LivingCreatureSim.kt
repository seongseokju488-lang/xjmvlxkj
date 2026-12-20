package com.example.anno3d

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Zero-allocation organic creature locomotion & behavior simulator for village AI actors
 * (60 strolling European villagers & 84 grazing Suffolk sheep).
 *
 * Replaces mechanical linear ping-pong / Lissajous motion and sharp abs(sin) hopping with:
 * - Smooth exponential acceleration, deceleration, curved steering & turn banking
 * - Distance-integrated stride phases (zero foot skating, natural stance settling when stopping)
 * - Natural villager pauses, curious head glances, head-led U-turns & gentle lane weaving
 * - Natural sheep grazing/chewing/alert-looking/wandering cycles, ear flicks, flank breathing,
 *   flock personal-space separation & barn/fence avoidance
 */
class LivingCreatureSim {

    private class SheepState(
        var x: Float,
        var z: Float,
        var goalX: Float,
        var goalZ: Float,
        var heading: Float,
        var curSpeed: Float,
        val maxSpeed: Float,
        var gaitPhase: Float,
        var walkBlend: Float,
        var grazeBlend: Float,
        var headYaw: Float,
        var headTargetYaw: Float,
        var chewPhase: Float,
        var breathPhase: Float,
        val breathRate: Float,
        var earTimer: Float,
        var earImpulseAge: Float,
        var earDir: Float,
        var state: Int, // 0 = GRAZING, 1 = ALERT_LOOK, 2 = WANDERING
        var stateTimer: Float,
        var lookTimer: Float,
        var rng: Int
    )

    private class VillagerState(
        var x: Float,
        var z: Float,
        var heading: Float,
        var angularVel: Float,
        var curSpeed: Float,
        val baseSpeed: Float,
        var gaitPhase: Float,
        var walkBlend: Float,
        var breathPhase: Float,
        val breathRate: Float,
        var state: Int, // 0 = WALKING, 1 = PAUSED_LOOKING, 2 = TURNING
        var stateTimer: Float,
        var dir: Float,
        var progress: Float,
        var laneOff: Float,
        var laneTarget: Float,
        var headYaw: Float,
        var headTargetYaw: Float,
        var headPitch: Float,
        var headTargetPitch: Float,
        var lookTimer: Float,
        var rng: Int,
        val segDx: Float,
        val segDz: Float,
        val segLen: Float,
        val roadNx: Float,
        val roadNz: Float,
        val maxLaneDrift: Float
    )

    private var sheepStates: Array<SheepState> = emptyArray()
    private var villagerStates: Array<VillagerState> = emptyArray()

    // Pre-allocated visible-actor render arrays (zero per-frame allocations)
    var visSheepCount = 0
        private set
    var visSheepIdx = IntArray(0)
        private set
    var visSheepX = FloatArray(0)
        private set
    var visSheepZ = FloatArray(0)
        private set
    var visSheepCos = FloatArray(0)
        private set
    var visSheepSin = FloatArray(0)
        private set
    var visSheepGait = FloatArray(0)
        private set
    var visSheepWalk = FloatArray(0)
        private set
    var visSheepGraze = FloatArray(0)
        private set
    var visSheepHeadYaw = FloatArray(0)
        private set
    var visSheepChew = FloatArray(0)
        private set
    var visSheepBreath = FloatArray(0)
        private set
    var visSheepEar = FloatArray(0)
        private set

    var visVillagerCount = 0
        private set
    var visVillagerIdx = IntArray(0)
        private set
    var visVillagerX = FloatArray(0)
        private set
    var visVillagerZ = FloatArray(0)
        private set
    var visVillagerCos = FloatArray(0)
        private set
    var visVillagerSin = FloatArray(0)
        private set
    var visVillagerGait = FloatArray(0)
        private set
    var visVillagerWalk = FloatArray(0)
        private set
    var visVillagerBreath = FloatArray(0)
        private set
    var visVillagerHeadYaw = FloatArray(0)
        private set
    var visVillagerHeadPitch = FloatArray(0)
        private set
    var visVillagerBank = FloatArray(0)
        private set

    fun init(sheepActors: List<SheepActor>, villagerActors: List<VillagerActor>) {
        val sn = sheepActors.size
        visSheepIdx = IntArray(sn)
        visSheepX = FloatArray(sn)
        visSheepZ = FloatArray(sn)
        visSheepCos = FloatArray(sn)
        visSheepSin = FloatArray(sn)
        visSheepGait = FloatArray(sn)
        visSheepWalk = FloatArray(sn)
        visSheepGraze = FloatArray(sn)
        visSheepHeadYaw = FloatArray(sn)
        visSheepChew = FloatArray(sn)
        visSheepBreath = FloatArray(sn)
        visSheepEar = FloatArray(sn)

        sheepStates = Array(sn) { i ->
            val a = sheepActors[i]
            var seed = (i * 2654435761L xor 0x51A7F3L).toInt()
            if (seed == 0) seed = 0x13579BDF
            fun nextF(): Float {
                seed = seed xor (seed shl 13)
                seed = seed xor (seed ushr 17)
                seed = seed xor (seed shl 5)
                return ((seed ushr 8) and 0xFFFFFF) / 16777216f
            }

            // Stagger initial sheep states so the flock immediately looks vividly alive
            val roll = nextF()
            val initState = when {
                roll < 0.50f -> STATE_SHEEP_GRAZING
                roll < 0.72f -> STATE_SHEEP_ALERT
                else -> STATE_SHEEP_WANDERING
            }
            val initHeading = wrapAngle(a.phase)
            val initGraze = if (initState == STATE_SHEEP_GRAZING) 0.7f + nextF() * 0.3f else 0f
            val st = SheepState(
                x = a.homeX,
                z = a.homeZ,
                goalX = a.homeX,
                goalZ = a.homeZ,
                heading = initHeading,
                curSpeed = if (initState == STATE_SHEEP_WANDERING) 0.38f else 0f,
                maxSpeed = 0.44f + nextF() * 0.30f,
                gaitPhase = nextF() * TWO_PI,
                walkBlend = if (initState == STATE_SHEEP_WANDERING) 0.75f else 0f,
                grazeBlend = initGraze,
                headYaw = (nextF() - 0.5f) * 0.5f,
                headTargetYaw = (nextF() - 0.5f) * 0.5f,
                chewPhase = nextF() * TWO_PI,
                breathPhase = nextF() * TWO_PI,
                breathRate = 1.65f + nextF() * 0.55f,
                earTimer = 1.2f + nextF() * 4.5f,
                earImpulseAge = 10f,
                earDir = if (nextF() > 0.5f) 1f else -1f,
                state = initState,
                stateTimer = 1.2f + nextF() * 5.2f,
                lookTimer = 0.8f + nextF() * 2.2f,
                rng = seed
            )
            if (initState == STATE_SHEEP_WANDERING) {
                pickSheepGoal(st, a)
                st.heading = atan2(st.goalX - st.x, st.goalZ - st.z)
            }
            st
        }

        val vn = villagerActors.size
        visVillagerIdx = IntArray(vn)
        visVillagerX = FloatArray(vn)
        visVillagerZ = FloatArray(vn)
        visVillagerCos = FloatArray(vn)
        visVillagerSin = FloatArray(vn)
        visVillagerGait = FloatArray(vn)
        visVillagerWalk = FloatArray(vn)
        visVillagerBreath = FloatArray(vn)
        visVillagerHeadYaw = FloatArray(vn)
        visVillagerHeadPitch = FloatArray(vn)
        visVillagerBank = FloatArray(vn)

        villagerStates = Array(vn) { i ->
            val v = villagerActors[i]
            var seed = (i * 1597334677L xor 0x3C6EF372L).toInt()
            if (seed == 0) seed = 0x2468ACE1
            fun nextF(): Float {
                seed = seed xor (seed shl 13)
                seed = seed xor (seed ushr 17)
                seed = seed xor (seed shl 5)
                return ((seed ushr 8) and 0xFFFFFF) / 16777216f
            }

            val rawDx = v.x2 - v.x1
            val rawDz = v.z2 - v.z1
            val len = max(1f, hypot(rawDx, rawDz))
            val segDx = rawDx / len
            val segDz = rawDz / len
            val roadNx = -segDz
            val roadNz = segDx
            val maxDrift = (v.roadWidth * 0.16f).coerceIn(0.22f, 0.44f)

            val initT = v.t.coerceIn(0.04f, 0.96f)
            val initDir = if (v.dir >= 0f) 1f else -1f
            val baseSpeed = (v.speed * len).coerceIn(0.86f, 1.48f)
            val initPaused = nextF() < 0.14f
            val initHeading = atan2(segDx * initDir, segDz * initDir)

            VillagerState(
                x = v.x1 + rawDx * initT,
                z = v.z1 + rawDz * initT,
                heading = initHeading,
                angularVel = 0f,
                curSpeed = if (initPaused) 0f else baseSpeed * (0.85f + nextF() * 0.2f),
                baseSpeed = baseSpeed,
                gaitPhase = v.bobPhase,
                walkBlend = if (initPaused) 0f else 1f,
                breathPhase = nextF() * TWO_PI,
                breathRate = 1.55f + nextF() * 0.48f,
                state = if (initPaused) STATE_VILLAGER_PAUSED else STATE_VILLAGER_WALKING,
                stateTimer = if (initPaused) 1.0f + nextF() * 2.2f else 5.5f + nextF() * 11.5f,
                dir = initDir,
                progress = initT,
                laneOff = 0f,
                laneTarget = (nextF() - 0.5f) * 2f * maxDrift,
                headYaw = (nextF() - 0.5f) * 0.35f,
                headTargetYaw = (nextF() - 0.5f) * 0.40f,
                headPitch = 0f,
                headTargetPitch = 0f,
                lookTimer = 0.8f + nextF() * 2.4f,
                rng = seed,
                segDx = segDx,
                segDz = segDz,
                segLen = len,
                roadNx = roadNx,
                roadNz = roadNz,
                maxLaneDrift = maxDrift
            )
        }
    }

    fun stepAndCull(
        dt: Float,
        simTime: Float,
        worldExpansion: WorldExpansionRenderer,
        sheepActors: List<SheepActor>,
        villagerActors: List<VillagerActor>,
        checkSheepVisibility: Boolean
    ) {
        stepSheep(dt, worldExpansion, sheepActors, checkSheepVisibility)
        stepVillagers(dt, simTime, worldExpansion, villagerActors)
    }

    private fun stepSheep(
        dt: Float,
        worldExpansion: WorldExpansionRenderer,
        sheepActors: List<SheepActor>,
        checkVisibility: Boolean
    ) {
        var visCount = 0
        val count = min(sheepStates.size, sheepActors.size)
        for (i in 0 until count) {
            val st = sheepStates[i]
            val a = sheepActors[i]

            st.breathPhase += st.breathRate * dt
            if (st.breathPhase > TWO_PI) st.breathPhase -= TWO_PI

            // Natural occasional ear flick impulse
            st.earTimer -= dt
            st.earImpulseAge += dt
            if (st.earTimer <= 0f) {
                st.earImpulseAge = 0f
                st.earDir = if (nextFloat(st) > 0.5f) 1f else -1f
                st.earTimer = 2.4f + nextFloat(st) * 5.2f
            }
            val earVal = if (st.earImpulseAge < 0.65f) {
                sin(st.earImpulseAge * 21f) * exp(-st.earImpulseAge * 6.2f) * st.earDir
            } else {
                sin(st.breathPhase * 0.5f) * 0.08f
            }

            st.stateTimer -= dt
            st.lookTimer -= dt

            var desiredSpeed = 0f
            var desiredGraze = 0f

            when (st.state) {
                STATE_SHEEP_GRAZING -> {
                    desiredSpeed = 0f
                    desiredGraze = 1f
                    if (st.grazeBlend > 0.55f) {
                        st.chewPhase += 5.4f * dt
                        if (st.chewPhase > TWO_PI) st.chewPhase -= TWO_PI
                    }
                    if (st.lookTimer <= 0f) {
                        // Gentle side-to-side foraging sweep while nibbling grass
                        st.headTargetYaw = (nextFloat(st) - 0.5f) * 0.52f
                        st.lookTimer = 1.1f + nextFloat(st) * 2.1f
                    }
                    if (st.stateTimer <= 0f) {
                        if (nextFloat(st) < 0.45f) {
                            st.state = STATE_SHEEP_ALERT
                            st.stateTimer = 1.4f + nextFloat(st) * 2.4f
                            st.headTargetYaw = (nextFloat(st) - 0.5f) * 0.92f
                            st.lookTimer = 0.9f + nextFloat(st) * 1.4f
                        } else {
                            st.state = STATE_SHEEP_WANDERING
                            pickSheepGoal(st, a)
                            st.stateTimer = 4.2f + nextFloat(st) * 4.5f
                        }
                    }
                }
                STATE_SHEEP_ALERT -> {
                    desiredSpeed = 0f
                    desiredGraze = 0f
                    // Gentle cud chewing occasionally even while looking around
                    st.chewPhase += 2.6f * dt
                    if (st.chewPhase > TWO_PI) st.chewPhase -= TWO_PI
                    if (st.lookTimer <= 0f) {
                        st.headTargetYaw = (nextFloat(st) - 0.5f) * 0.92f
                        st.lookTimer = 0.9f + nextFloat(st) * 1.6f
                    }
                    if (st.stateTimer <= 0f) {
                        if (nextFloat(st) < 0.64f) {
                            st.state = STATE_SHEEP_WANDERING
                            pickSheepGoal(st, a)
                            st.stateTimer = 4.2f + nextFloat(st) * 4.5f
                        } else {
                            st.state = STATE_SHEEP_GRAZING
                            st.stateTimer = 3.2f + nextFloat(st) * 5.2f
                        }
                    }
                }
                else -> { // STATE_SHEEP_WANDERING
                    var dx = st.goalX - st.x
                    var dz = st.goalZ - st.z
                    val distToGoal = hypot(dx, dz)

                    if (distToGoal < 0.28f || st.stateTimer <= 0f) {
                        st.state = if (nextFloat(st) < 0.78f) STATE_SHEEP_GRAZING else STATE_SHEEP_ALERT
                        st.stateTimer = if (st.state == STATE_SHEEP_GRAZING) {
                            3.6f + nextFloat(st) * 5.4f
                        } else {
                            1.4f + nextFloat(st) * 2.2f
                        }
                        desiredSpeed = 0f
                    } else {
                        // Gentle flock personal-space repulsion against pasture-mates (14 sheep per pasture)
                        val groupStart = (i / 14) * 14
                        val groupEnd = min(count, groupStart + 14)
                        var repX = 0f
                        var repZ = 0f
                        for (j in groupStart until groupEnd) {
                            if (j == i) continue
                            val o = sheepStates[j]
                            val sx = st.x - o.x
                            val sz = st.z - o.z
                            val d2 = sx * sx + sz * sz
                            if (d2 < 0.92f && d2 > 0.0001f) {
                                val d = sqrt(d2)
                                val push = (0.96f - d) * 1.35f
                                repX += (sx / d) * push
                                repZ += (sz / d) * push
                            }
                        }

                        // Soft avoidance around center sheep barn & stone well (radius ~3.05m)
                        val bx = st.x - a.pastureX
                        val bz = st.z - a.pastureZ
                        val bDist = hypot(bx, bz)
                        if (bDist < 3.20f && bDist > 0.001f) {
                            val bPush = (3.20f - bDist) * 2.6f
                            repX += (bx / bDist) * bPush
                            repZ += (bz / bDist) * bPush
                        }

                        val invG = 1f / max(0.001f, distToGoal)
                        val steerX = dx * invG + repX
                        val steerZ = dz * invG + repZ
                        val targetHeading = atan2(steerX, steerZ)
                        val angErr = wrapAngle(targetHeading - st.heading)
                        val turnRate = 1f - exp(-2.85f * dt)
                        st.heading = wrapAngle(st.heading + angErr * turnRate)

                        // Look subtly into the turn while ambling
                        st.headTargetYaw = (angErr * 0.42f).coerceIn(-0.42f, 0.42f)

                        // Slow down gracefully on sharper turns and when approaching the grass patch
                        val turnSlow = (1f - abs(angErr) * 0.42f).coerceIn(0.28f, 1f)
                        val arriveSlow = (distToGoal / 0.85f).coerceIn(0.26f, 1f)
                        desiredSpeed = st.maxSpeed * turnSlow * arriveSlow
                        desiredGraze = 0.08f
                    }
                }
            }

            // Smooth velocity, grazing dip & head yaw damping
            val speedLerp = 1f - exp(-(if (desiredSpeed > st.curSpeed) 2.6f else 4.2f) * dt)
            st.curSpeed += (desiredSpeed - st.curSpeed) * speedLerp

            if (st.curSpeed > 0.004f) {
                st.x += sin(st.heading) * st.curSpeed * dt
                st.z += cos(st.heading) * st.curSpeed * dt

                // Keep sheep safely inside pasture fence rails and outside center barn/well
                val minX = a.pastureX - (a.pastureHalfW - 0.88f)
                val maxX = a.pastureX + (a.pastureHalfW - 0.88f)
                val minZ = a.pastureZ - (a.pastureHalfD - 0.88f)
                val maxZ = a.pastureZ + (a.pastureHalfD - 0.88f)
                st.x = st.x.coerceIn(minX, maxX)
                st.z = st.z.coerceIn(minZ, maxZ)

                val bx = st.x - a.pastureX
                val bz = st.z - a.pastureZ
                val bd = hypot(bx, bz)
                if (bd < 2.95f && bd > 0.001f) {
                    val push = 2.95f / bd
                    st.x = a.pastureX + bx * push
                    st.z = a.pastureZ + bz * push
                }
            }

            // Distance-integrated 4-leg gait phase (zero hoof skating!)
            st.gaitPhase += st.curSpeed * 6.85f * dt
            if (st.gaitPhase > TWO_PI) st.gaitPhase -= TWO_PI

            val targetWalkBlend = (st.curSpeed / 0.34f).coerceIn(0f, 1f)
            st.walkBlend += (targetWalkBlend - st.walkBlend) * (1f - exp(-6.8f * dt))
            st.grazeBlend += (desiredGraze - st.grazeBlend) * (1f - exp(-2.35f * dt))
            st.headYaw += (st.headTargetYaw - st.headYaw) * (1f - exp(-3.4f * dt))

            if (checkVisibility && worldExpansion.isSphereVisible(st.x, 0.35f, st.z, 0.72f)) {
                val chewMask = smoothstep(0.50f, 0.92f, st.grazeBlend)
                val chewVal = (sin(st.chewPhase) * 0.62f + sin(st.chewPhase * 2.13f + 0.6f) * 0.28f) *
                    (0.18f + 0.82f * chewMask)
                visSheepIdx[visCount] = i
                visSheepX[visCount] = st.x
                visSheepZ[visCount] = st.z
                visSheepCos[visCount] = cos(st.heading)
                visSheepSin[visCount] = sin(st.heading)
                visSheepGait[visCount] = st.gaitPhase
                visSheepWalk[visCount] = st.walkBlend
                visSheepGraze[visCount] = st.grazeBlend
                visSheepHeadYaw[visCount] = st.headYaw
                visSheepChew[visCount] = chewVal
                visSheepBreath[visCount] = st.breathPhase
                visSheepEar[visCount] = earVal
                visCount++
            }
        }
        visSheepCount = visCount
    }

    private fun pickSheepGoal(st: SheepState, a: SheepActor) {
        val marginX = a.pastureHalfW - 1.00f
        val marginZ = a.pastureHalfD - 1.00f
        for (tries in 0 until 10) {
            val ang = nextFloat(st) * TWO_PI
            val dist = 1.25f + nextFloat(st) * 2.55f
            val candX = (st.x + cos(ang) * dist).coerceIn(a.pastureX - marginX, a.pastureX + marginX)
            val candZ = (st.z + sin(ang) * dist).coerceIn(a.pastureZ - marginZ, a.pastureZ + marginZ)
            if (hypot(candX - a.pastureX, candZ - a.pastureZ) > 3.15f) {
                st.goalX = candX
                st.goalZ = candZ
                return
            }
        }
        st.goalX = a.homeX
        st.goalZ = a.homeZ
    }

    private fun stepVillagers(
        dt: Float,
        simTime: Float,
        worldExpansion: WorldExpansionRenderer,
        villagerActors: List<VillagerActor>
    ) {
        var visCount = 0
        val count = min(villagerStates.size, villagerActors.size)
        for (i in 0 until count) {
            val st = villagerStates[i]
            val v = villagerActors[i]

            st.breathPhase += st.breathRate * dt
            if (st.breathPhase > TWO_PI) st.breathPhase -= TWO_PI
            st.stateTimer -= dt
            st.lookTimer -= dt

            var desiredSpeed = 0f
            var turnStep = 0f

            when (st.state) {
                STATE_VILLAGER_WALKING -> {
                    // Gently weave lane target every few seconds for organic strolling feel
                    st.laneOff += (st.laneTarget - st.laneOff) * (1f - exp(-0.75f * dt))

                    // Look-ahead point smoothly along the unpaved village lane
                    val lookAheadT = (st.progress + st.dir * (1.85f / st.segLen)).coerceIn(0f, 1f)
                    val targetX = v.x1 + st.segDx * st.segLen * lookAheadT + st.roadNx * st.laneOff
                    val targetZ = v.z1 + st.segDz * st.segLen * lookAheadT + st.roadNz * st.laneOff
                    val targetHeading = atan2(targetX - st.x, targetZ - st.z)
                    val angErr = wrapAngle(targetHeading - st.heading)
                    turnStep = angErr * (1f - exp(-5.0f * dt))
                    st.heading = wrapAngle(st.heading + turnStep)

                    // Natural human pace modulation + gentle deceleration nearing lane endpoints
                    val distToEnd = if (st.dir > 0f) (1f - st.progress) * st.segLen else st.progress * st.segLen
                    val endSlow = (distToEnd / 2.2f).coerceIn(0.24f, 1f)
                    val paceRhythm = 0.93f + 0.11f * sin(simTime * 0.52f + st.breathPhase)
                    desiredSpeed = st.baseSpeed * paceRhythm * endSlow

                    // Periodic natural glances at cottages, market stalls & passersby while strolling
                    if (st.lookTimer <= 0f) {
                        val r = nextFloat(st)
                        st.headTargetYaw = when {
                            r < 0.45f -> 0f // look straight ahead naturally
                            else -> (nextFloat(st) - 0.5f) * 0.72f
                        }
                        st.headTargetPitch = (nextFloat(st) - 0.5f) * 0.12f
                        st.lookTimer = 1.6f + nextFloat(st) * 3.0f
                    }

                    // Smooth arrival at road endpoint -> optional pause or curved strolling U-turn
                    if ((st.dir > 0f && st.progress >= 0.965f) || (st.dir < 0f && st.progress <= 0.035f)) {
                        st.dir = -st.dir
                        st.laneTarget = (nextFloat(st) - 0.5f) * 2f * st.maxLaneDrift
                        if (nextFloat(st) < 0.48f) {
                            st.state = STATE_VILLAGER_PAUSED
                            st.stateTimer = 1.2f + nextFloat(st) * 2.4f
                            st.headTargetYaw = (nextFloat(st) - 0.5f) * 0.88f
                            st.headTargetPitch = (nextFloat(st) - 0.4f) * 0.14f
                            st.lookTimer = 0.9f + nextFloat(st) * 1.4f
                        } else {
                            st.state = STATE_VILLAGER_TURNING
                            st.stateTimer = 2.4f
                        }
                    } else if (st.stateTimer <= 0f && distToEnd > 3.5f) {
                        // Occasional brief mid-lane pause to look around / admire village life
                        if (nextFloat(st) < 0.58f) {
                            st.state = STATE_VILLAGER_PAUSED
                            st.stateTimer = 1.3f + nextFloat(st) * 2.5f
                            st.headTargetYaw = (if (nextFloat(st) > 0.5f) 1f else -1f) * (0.28f + nextFloat(st) * 0.30f)
                            st.headTargetPitch = -0.04f + nextFloat(st) * 0.12f
                            st.lookTimer = 0.9f + nextFloat(st) * 1.4f
                        } else {
                            st.laneTarget = (nextFloat(st) - 0.5f) * 2f * st.maxLaneDrift
                            st.stateTimer = 7.5f + nextFloat(st) * 11.0f
                        }
                    }
                }
                STATE_VILLAGER_PAUSED -> {
                    desiredSpeed = 0f
                    if (st.lookTimer <= 0f) {
                        st.headTargetYaw = (nextFloat(st) - 0.5f) * 0.92f
                        st.headTargetPitch = (nextFloat(st) - 0.45f) * 0.16f
                        st.lookTimer = 1.0f + nextFloat(st) * 1.6f
                    }
                    if (st.stateTimer <= 0f) {
                        val travelHeading = atan2(st.segDx * st.dir, st.segDz * st.dir)
                        val needTurn = abs(wrapAngle(travelHeading - st.heading)) > 0.55f
                        st.state = if (needTurn) STATE_VILLAGER_TURNING else STATE_VILLAGER_WALKING
                        st.stateTimer = if (needTurn) 2.5f else 8.0f + nextFloat(st) * 12.5f
                        st.headTargetPitch = 0f
                    }
                }
                else -> { // STATE_VILLAGER_TURNING (head-led graceful U-turn arc, zero 180-deg snap!)
                    val travelHeading = atan2(st.segDx * st.dir, st.segDz * st.dir)
                    val angErr = wrapAngle(travelHeading - st.heading)
                    // Lead the turn with head & gaze first — key biological realism cue
                    st.headTargetYaw = (angErr * 0.52f).coerceIn(-0.56f, 0.56f)
                    st.headTargetPitch = 0f

                    // Smooth rate-limited turning (~3.1 rad/s max -> ~0.9s graceful turnaround)
                    val maxStep = 3.15f * dt
                    val rawStep = angErr * (1f - exp(-4.0f * dt))
                    turnStep = rawStep.coerceIn(-maxStep, maxStep)
                    st.heading = wrapAngle(st.heading + turnStep)

                    // Slow stepping pivot while turning so feet step around naturally rather than sliding
                    desiredSpeed = st.baseSpeed * 0.28f
                    if (abs(angErr) < 0.26f || st.stateTimer <= 0f) {
                        st.state = STATE_VILLAGER_WALKING
                        st.stateTimer = 8.5f + nextFloat(st) * 13.0f
                        st.headTargetYaw = 0f
                    }
                }
            }

            // Smooth acceleration/deceleration & angular bank rate
            val accelRate = if (desiredSpeed > st.curSpeed) 3.2f else 4.8f
            st.curSpeed += (desiredSpeed - st.curSpeed) * (1f - exp(-accelRate * dt))
            val instAngVel = (turnStep / max(0.004f, dt)).coerceIn(-3.5f, 3.5f)
            st.angularVel += (instAngVel - st.angularVel) * (1f - exp(-6.5f * dt))

            // Advance world position smoothly
            if (st.curSpeed > 0.004f) {
                st.x += sin(st.heading) * st.curSpeed * dt
                st.z += cos(st.heading) * st.curSpeed * dt

                // Keep projection & lateral offset gracefully inside the unpaved village lane
                val relX = st.x - v.x1
                val relZ = st.z - v.z1
                val along = (relX * st.segDx + relZ * st.segDz).coerceIn(0f, st.segLen)
                val across = (relX * st.roadNx + relZ * st.roadNz).coerceIn(-st.maxLaneDrift * 1.15f, st.maxLaneDrift * 1.15f)
                st.progress = along / st.segLen
                val clampedX = v.x1 + st.segDx * along + st.roadNx * across
                val clampedZ = v.z1 + st.segDz * along + st.roadNz * across
                // Soft pull prevents any sudden positional pop
                val pull = 1f - exp(-9.0f * dt)
                st.x += (clampedX - st.x) * pull
                st.z += (clampedZ - st.z) * pull
            }

            // Distance-integrated human stride phase (exact match to 0.34m anatomical legs -> zero foot skating!)
            st.gaitPhase += st.curSpeed * 5.35f * dt
            if (st.gaitPhase > TWO_PI) st.gaitPhase -= TWO_PI

            val targetWalkBlend = (st.curSpeed / 0.72f).coerceIn(0f, 1f)
            st.walkBlend += (targetWalkBlend - st.walkBlend) * (1f - exp(-7.2f * dt))

            // Smooth damped neck yaw & pitch
            val headLerp = 1f - exp(-4.2f * dt)
            st.headYaw += (st.headTargetYaw - st.headYaw) * headLerp
            st.headPitch += (st.headTargetPitch - st.headPitch) * headLerp

            if (worldExpansion.isSphereVisible(st.x, 0.45f, st.z, 0.72f)) {
                visVillagerIdx[visCount] = i
                visVillagerX[visCount] = st.x
                visVillagerZ[visCount] = st.z
                visVillagerCos[visCount] = cos(st.heading)
                visVillagerSin[visCount] = sin(st.heading)
                visVillagerGait[visCount] = st.gaitPhase
                visVillagerWalk[visCount] = st.walkBlend
                visVillagerBreath[visCount] = st.breathPhase
                visVillagerHeadYaw[visCount] = st.headYaw
                visVillagerHeadPitch[visCount] = st.headPitch
                visVillagerBank[visCount] = (st.angularVel * 0.22f).coerceIn(-0.45f, 0.45f)
                visCount++
            }
        }
        visVillagerCount = visCount
    }

    private fun nextFloat(st: SheepState): Float {
        var s = st.rng
        s = s xor (s shl 13)
        s = s xor (s ushr 17)
        s = s xor (s shl 5)
        st.rng = s
        return ((s ushr 8) and 0xFFFFFF) / 16777216f
    }

    private fun nextFloat(st: VillagerState): Float {
        var s = st.rng
        s = s xor (s shl 13)
        s = s xor (s ushr 17)
        s = s xor (s shl 5)
        st.rng = s
        return ((s ushr 8) and 0xFFFFFF) / 16777216f
    }

    private fun wrapAngle(a: Float): Float {
        var r = a
        while (r > PI_F) r -= TWO_PI
        while (r < -PI_F) r += TWO_PI
        return r
    }

    private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    companion object {
        private const val PI_F = PI.toFloat()
        private const val TWO_PI = (PI * 2.0).toFloat()

        private const val STATE_SHEEP_GRAZING = 0
        private const val STATE_SHEEP_ALERT = 1
        private const val STATE_SHEEP_WANDERING = 2

        private const val STATE_VILLAGER_WALKING = 0
        private const val STATE_VILLAGER_PAUSED = 1
        private const val STATE_VILLAGER_TURNING = 2
    }
}
