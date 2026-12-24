package com.example.anno3d

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Zero-allocation organic real-time locomotion & behavior simulator for all 16 living cattle
 * inside the Anno 1800 Cattle Ranch ("아노 소 목장").
 *
 * Authentic bovine behaviors:
 *  1. Unhurried, weighty 4-beat lateral-sequence walking with distance-integrated stride phase (zero hoof skating!)
 *  2. Head-down clover grazing with side-to-side muzzle mowing sweeps & occasional slow grazing steps
 *  3. Walking over to the long wooden drinking trough, turning cleanly toward the water & sipping
 *  4. Settling down smoothly in European oak shade (folded knees & hocks) to rest & serenely chew cud
 *  5. Calm standing rumination with curious gaze turns, slow ribcage breathing, crisp ear flicks & burst fly-swat tail arcs
 *  6. Mother-cow & calf bonding (calves cheerfully follow & catch up to their mothers!)
 *  7. Free passage between North-East and South-East pastures through the open east cattle gate,
 *     with personal-space separation & strict fence, barn, trough, hay-shed, bale & oak obstacle avoidance.
 */
class LivingCowSim {

    companion object {
        private const val TWO_PI = (PI * 2.0).toFloat()
        private const val STATE_WALKING = 0
        private const val STATE_GRAZING = 1
        private const val STATE_DRINKING = 2
        private const val STATE_RESTING = 3
        private const val STATE_STANDING = 4

        private const val PADDOCK_EAST_MAIN = 0 // Connected NE + SE pastures (open east passage at x > 12.6)
        private const val PADDOCK_SW_CORRAL = 1 // SW holding corral near milking veranda
    }

    private class CowState(
        val breed: WorldCattleRanchBuilder.CowBreed,
        val paddock: Int,
        val preferSouth: Boolean,
        val scale: Float,
        val followIdx: Int, // >= 0 for calves staying close to their mother cow!
        var lx: Float,
        var lz: Float,
        var goalLx: Float,
        var goalLz: Float,
        var heading: Float,
        var curSpeed: Float,
        val maxSpeed: Float,
        var gaitPhase: Float,
        var walkBlend: Float,
        var neckDip: Float,
        var lieBlend: Float,
        var headYaw: Float,
        var headTargetYaw: Float,
        var breathPhase: Float,
        val breathRate: Float,
        var tailPhase: Float,
        var tailBurstTimer: Float,
        var tailBurstActive: Float,
        var tailSwishOut: Float,
        var grazeStepTimer: Float,
        var state: Int,
        var stateTimer: Float,
        var lookTimer: Float,
        var rng: Int,
        val tintR: Float,
        val tintG: Float,
        val tintB: Float
    )

    private val cows: Array<CowState>

    // Pre-allocated visible-cow render arrays (zero per-frame heap allocations)
    var visCount = 0
        private set
    val visBreedOrd = IntArray(16)
    val visX = FloatArray(16)
    val visY = FloatArray(16)
    val visZ = FloatArray(16)
    val visCos = FloatArray(16)
    val visSin = FloatArray(16)
    val visScale = FloatArray(16)
    val visGait = FloatArray(16)
    val visWalk = FloatArray(16)
    val visNeckDip = FloatArray(16)
    val visHeadYaw = FloatArray(16)
    val visLie = FloatArray(16)
    val visBreath = FloatArray(16)
    val visTailEar = FloatArray(16)
    val visTintR = FloatArray(16)
    val visTintG = FloatArray(16)
    val visTintB = FloatArray(16)

    private val ox = WorldGeography.CATTLE_RANCH_X
    private val oz = WorldGeography.CATTLE_RANCH_Z

    init {
        data class SeedCow(
            val breed: WorldCattleRanchBuilder.CowBreed,
            val paddock: Int,
            val preferSouth: Boolean,
            val lx: Float,
            val lz: Float,
            val yaw: Float,
            val initState: Int,
            val followIdx: Int = -1
        )

        val specs = arrayOf(
            // --- Drinking right at the wooden watering trough ---
            SeedCow(WorldCattleRanchBuilder.CowBreed.HOLSTEIN,      PADDOCK_EAST_MAIN, false, 2.55f, -2.85f, -1.56f, STATE_DRINKING),
            SeedCow(WorldCattleRanchBuilder.CowBreed.BROWN_SWISS,   PADDOCK_EAST_MAIN, false, 2.60f, -1.15f, -1.58f, STATE_DRINKING),

            // --- North-East Main Dairy Pasture (Holstein & Brown Swiss herd + Holstein Calf) ---
            SeedCow(WorldCattleRanchBuilder.CowBreed.HOLSTEIN,      PADDOCK_EAST_MAIN, false, 6.4f,  -9.8f,  0.65f, STATE_GRAZING),
            SeedCow(WorldCattleRanchBuilder.CowBreed.HOLSTEIN,      PADDOCK_EAST_MAIN, false, 8.6f,  -6.4f, -2.20f, STATE_WALKING), // Mom Cow (idx 3)
            SeedCow(WorldCattleRanchBuilder.CowBreed.HOLSTEIN_CALF, PADDOCK_EAST_MAIN, false, 9.6f,  -7.8f, -1.85f, STATE_WALKING, followIdx = 3),
            SeedCow(WorldCattleRanchBuilder.CowBreed.BROWN_SWISS,   PADDOCK_EAST_MAIN, false, 4.2f, -11.4f,  1.40f, STATE_GRAZING),
            SeedCow(WorldCattleRanchBuilder.CowBreed.HOLSTEIN,      PADDOCK_EAST_MAIN, false, 13.0f, -4.4f, -2.65f, STATE_RESTING), // Resting in oak shade!
            SeedCow(WorldCattleRanchBuilder.CowBreed.HOLSTEIN,      PADDOCK_EAST_MAIN, false, 2.2f,  -7.8f,  0.35f, STATE_WALKING),

            // --- South-East Bull & Grazing Pasture (Hereford Bull + Brown Swiss Mom & Calf) ---
            SeedCow(WorldCattleRanchBuilder.CowBreed.HEREFORD_BULL, PADDOCK_EAST_MAIN, true,  7.4f,   6.2f, -0.75f, STATE_WALKING), // Majestic horned bull!
            SeedCow(WorldCattleRanchBuilder.CowBreed.BROWN_SWISS,   PADDOCK_EAST_MAIN, true, 11.4f,   4.4f,  2.35f, STATE_GRAZING), // Mom Cow (idx 9)
            SeedCow(WorldCattleRanchBuilder.CowBreed.BROWN_CALF,    PADDOCK_EAST_MAIN, true, 12.2f,   6.0f,  1.90f, STATE_GRAZING, followIdx = 9),
            SeedCow(WorldCattleRanchBuilder.CowBreed.HOLSTEIN,      PADDOCK_EAST_MAIN, true,  4.6f,   9.6f,  0.95f, STATE_RESTING), // Resting under southern oak!
            SeedCow(WorldCattleRanchBuilder.CowBreed.HOLSTEIN,      PADDOCK_EAST_MAIN, true,  9.6f,  10.4f, -1.25f, STATE_WALKING),

            // --- South-West Holding Corral (Next to Milking Veranda) ---
            SeedCow(WorldCattleRanchBuilder.CowBreed.HOLSTEIN,      PADDOCK_SW_CORRAL, true, -9.8f,   7.6f, -0.45f, STATE_WALKING),
            SeedCow(WorldCattleRanchBuilder.CowBreed.BROWN_SWISS,   PADDOCK_SW_CORRAL, true, -13.0f,  9.2f,  1.15f, STATE_GRAZING),
            SeedCow(WorldCattleRanchBuilder.CowBreed.HEREFORD_BULL, PADDOCK_SW_CORRAL, true, -6.4f,  10.6f, -2.10f, STATE_STANDING)
        )

        cows = Array(specs.size) { i ->
            val sp = specs[i]
            var seed = ((i + 13) * 2654435761L xor 0x3D91A7L).toInt()
            if (seed == 0) seed = 0x13579BDF
            fun nextF(): Float {
                seed = seed xor (seed shl 13)
                seed = seed xor (seed ushr 17)
                seed = seed xor (seed shl 5)
                return ((seed ushr 8) and 0xFFFFFF) / 16777216f
            }

            val isCalf = (sp.breed == WorldCattleRanchBuilder.CowBreed.HOLSTEIN_CALF ||
                sp.breed == WorldCattleRanchBuilder.CowBreed.BROWN_CALF)
            val isBull = (sp.breed == WorldCattleRanchBuilder.CowBreed.HEREFORD_BULL)
            val sc = when {
                isBull -> 1.14f + nextF() * 0.05f
                isCalf -> 0.62f + nextF() * 0.05f
                else -> 0.96f + nextF() * 0.08f
            }
            val maxSpd = when {
                isCalf -> 1.28f + nextF() * 0.24f
                isBull -> 0.68f + nextF() * 0.14f
                else -> 0.78f + nextF() * 0.18f
            }
            val tone = 0.965f + nextF() * 0.07f
            CowState(
                breed = sp.breed,
                paddock = sp.paddock,
                preferSouth = sp.preferSouth,
                scale = sc,
                followIdx = sp.followIdx,
                lx = sp.lx,
                lz = sp.lz,
                goalLx = sp.lx,
                goalLz = sp.lz,
                heading = wrapAngle(sp.yaw),
                curSpeed = if (sp.initState == STATE_WALKING) maxSpd * 0.65f else 0f,
                maxSpeed = maxSpd,
                gaitPhase = nextF() * TWO_PI,
                walkBlend = if (sp.initState == STATE_WALKING) 0.70f else 0f,
                neckDip = when (sp.initState) {
                    STATE_GRAZING -> 0.95f
                    STATE_DRINKING -> 0.56f
                    STATE_RESTING -> 0.08f
                    else -> 0.0f
                },
                lieBlend = if (sp.initState == STATE_RESTING) 1.0f else 0.0f,
                headYaw = (nextF() - 0.5f) * 0.22f,
                headTargetYaw = 0f,
                breathPhase = nextF() * TWO_PI,
                breathRate = 1.65f + nextF() * 0.42f, // Slow deep bovine breathing & calm cud-chewing cadence!
                tailPhase = nextF() * TWO_PI,
                tailBurstTimer = 1.5f + nextF() * 4.5f,
                tailBurstActive = 0f,
                tailSwishOut = 0f,
                grazeStepTimer = 2.0f + nextF() * 3.5f,
                state = sp.initState,
                stateTimer = 4.5f + nextF() * 6.5f,
                lookTimer = 1.4f + nextF() * 2.8f,
                rng = seed,
                tintR = tone,
                tintG = tone * (0.985f + nextF() * 0.025f),
                tintB = tone * (0.980f + nextF() * 0.025f)
            )
        }
        for (st in cows) {
            if (st.state == STATE_WALKING) {
                pickNewGoal(st)
            }
        }
    }

    private fun randF(st: CowState): Float {
        var s = st.rng
        s = s xor (s shl 13)
        s = s xor (s ushr 17)
        s = s xor (s shl 5)
        st.rng = s
        return ((s ushr 8) and 0xFFFFFF) / 16777216f
    }

    private fun wrapAngle(a: Float): Float {
        var r = a
        while (r > PI.toFloat()) r -= TWO_PI
        while (r < -PI.toFloat()) r += TWO_PI
        return r
    }

    private fun isBlocked(lx: Float, lz: Float, paddock: Int): Boolean {
        if (paddock == PADDOCK_EAST_MAIN) {
            if (lx < -1.1f || lx > 16.5f || lz < -13.6f || lz > 13.6f) return true
            // Internal NE/SE fence divider along z = 0.8 from x = -2.5 to x = 12.2 (open gate x > 12.8!)
            if (lx < 12.85f && abs(lz - 0.8f) < 1.15f) return true
            // Long wooden watering trough solid walls (x = 0.8, z = -2.2, w = 1.35, d = 4.2)
            if (lx < 2.22f && lz in -4.95f..0.55f) return true
            // Open hay shed & hay stack platform (x = 12.6, z = -11.6, w = 5.4, d = 3.6)
            if (lx > 8.8f && lz < -8.8f) return true
            // Loose pasture hay rolls in SE corner
            if (hypot(lx - 14.5f, lz - 11.2f) < 1.55f) return true
            if (hypot(lx - 13.0f, lz - 12.1f) < 1.55f) return true
            if (hypot(lx - 15.2f, lz - 9.6f) < 1.55f) return true
            // Shade oak tree trunks
            if (hypot(lx - 15.6f, lz + 3.4f) < 1.65f) return true
            if (hypot(lx - 14.8f, lz - 5.2f) < 1.65f) return true
            if (hypot(lx - 3.2f, lz - 12.6f) < 1.65f) return true
        } else {
            // SW Holding Corral (bounded strictly inside x = -18..-2.5, z = 2.5..15)
            if (lx < -16.5f || lx > -3.8f || lz < 3.9f || lz > 13.6f) return true
            // Oak shade tree & hay roll in SW corral
            if (hypot(lx + 15.5f, lz - 4.8f) < 1.65f) return true
            if (hypot(lx + 14.6f, lz - 11.5f) < 1.55f) return true
        }
        return false
    }

    private fun pickNewGoal(st: CowState) {
        // Calves stay warmly close to their mother cow!
        if (st.followIdx in cows.indices && randF(st) < 0.80f) {
            val mom = cows[st.followIdx]
            val ang = randF(st) * TWO_PI
            val dist = 1.35f + randF(st) * 2.10f
            val gx = mom.lx + cos(ang) * dist
            val gz = mom.lz + sin(ang) * dist
            if (!isBlocked(gx, gz, st.paddock)) {
                st.goalLx = gx
                st.goalLz = gz
                return
            }
        }

        if (st.paddock == PADDOCK_EAST_MAIN) {
            // Cows in the North-East pasture periodically walk over to drink at the wooden water trough!
            val inNorth = st.lz < 0.8f
            if (inNorth && randF(st) < 0.24f) {
                st.goalLx = 2.48f + randF(st) * 0.28f
                st.goalLz = -3.45f + randF(st) * 2.55f
                return
            }
            // Cows sometimes stroll over to the cool shade beneath the pasture oaks!
            if (randF(st) < 0.20f) {
                val shadeX = if (inNorth) 12.8f + (randF(st) - 0.5f) * 2.4f else 5.2f + (randF(st) - 0.5f) * 2.6f
                val shadeZ = if (inNorth) -4.2f + (randF(st) - 0.5f) * 2.4f else 9.8f + (randF(st) - 0.5f) * 2.2f
                if (!isBlocked(shadeX, shadeZ, st.paddock)) {
                    st.goalLx = shadeX
                    st.goalLz = shadeZ
                    return
                }
            }
            // Occasionally cross through the open east pasture gate (x in 13.4..15.8, z in -2..+3)
            if (st.lx > 10.5f && randF(st) < 0.22f) {
                val targetNorth = !inNorth
                val gx = 13.4f + randF(st) * 2.2f
                val gz = if (targetNorth) -2.2f - randF(st) * 3.0f else 3.2f + randF(st) * 3.0f
                if (!isBlocked(gx, gz, st.paddock)) {
                    st.goalLx = gx
                    st.goalLz = gz
                    return
                }
            }
            // General lush clover pasture wandering on the cow's current side (avoiding direct paths across divider fence)
            val zMin = if (inNorth) -13.2f else 2.2f
            val zMax = if (inNorth) -0.6f else 13.2f
            for (attempt in 0 until 10) {
                val gx = -0.6f + randF(st) * 16.6f
                val gz = zMin + randF(st) * (zMax - zMin)
                if (!isBlocked(gx, gz, st.paddock) && hypot(gx - st.lx, gz - st.lz) > 2.6f) {
                    st.goalLx = gx
                    st.goalLz = gz
                    return
                }
            }
            st.goalLx = 7.5f
            st.goalLz = if (inNorth) -6.5f else 7.2f
        } else {
            // SW Holding Corral wandering
            for (attempt in 0 until 10) {
                val gx = -16.0f + randF(st) * 11.8f
                val gz = 4.4f + randF(st) * 8.8f
                if (!isBlocked(gx, gz, st.paddock) && hypot(gx - st.lx, gz - st.lz) > 2.2f) {
                    st.goalLx = gx
                    st.goalLz = gz
                    return
                }
            }
            st.goalLx = -10.2f
            st.goalLz = 8.4f
        }
    }

    fun stepAndCull(dtRaw: Float, worldExpansion: WorldExpansionRenderer) {
        val dt = dtRaw.coerceIn(0.001f, 0.05f)
        val ranchCenterY = WorldGeography.renderedTerrainY(ox, oz)
        val ranchVisible = worldExpansion.isSphereVisible(ox, ranchCenterY + 2.0f, oz, 27f)

        val expMove = 1f - exp(-dt * 2.6f)     // Heavy, unhurried bovine momentum
        val expAnim = 1f - exp(-dt * 3.4f)     // Smooth organic neck & gait transitions
        val expLie = 1f - exp(-dt * 1.9f)      // Deliberate realistic settling down & rising up!
        val expYaw = 1f - exp(-dt * 2.8f)

        visCount = 0

        for (i in cows.indices) {
            val st = cows[i]

            st.breathPhase = (st.breathPhase + dt * st.breathRate) % TWO_PI
            st.stateTimer -= dt
            st.lookTimer -= dt

            // Realistic bovine burst fly-swat tail swish (calm pendulum sway + periodic crisp fly-whisk arcs!)
            st.tailBurstTimer -= dt
            if (st.tailBurstTimer <= 0f) {
                st.tailBurstTimer = 2.4f + randF(st) * 5.2f
                st.tailBurstActive = 1.0f
            }
            st.tailBurstActive = (st.tailBurstActive - dt * 0.72f).coerceAtLeast(0f)
            val tailFreq = 2.1f + st.tailBurstActive * 4.4f + st.walkBlend * 1.4f
            st.tailPhase = (st.tailPhase + dt * tailFreq) % TWO_PI
            val targetTail = sin(st.tailPhase) * (0.28f + st.tailBurstActive * 0.72f + st.walkBlend * 0.22f)
            st.tailSwishOut += (targetTail - st.tailSwishOut) * (1f - exp(-dt * 7.5f))

            // Calves cheerfully hurry to catch up whenever their mother cow strolls away!
            if (st.followIdx in cows.indices) {
                val mom = cows[st.followIdx]
                val dMom = hypot(mom.lx - st.lx, mom.lz - st.lz)
                if (dMom > 3.6f && st.state != STATE_WALKING) {
                    st.state = STATE_WALKING
                    st.stateTimer = 5.0f + randF(st) * 3.5f
                    val ang = randF(st) * TWO_PI
                    val gx = mom.lx - sin(mom.heading) * 1.45f + cos(ang) * 0.9f
                    val gz = mom.lz - cos(mom.heading) * 1.45f + sin(ang) * 0.9f
                    if (!isBlocked(gx, gz, st.paddock)) {
                        st.goalLx = gx
                        st.goalLz = gz
                    }
                } else if (st.state == STATE_WALKING && dMom > 2.4f && randF(st) < dt * 1.1f) {
                    val gx = mom.lx - sin(mom.heading) * 1.25f + (randF(st) - 0.5f) * 1.6f
                    val gz = mom.lz - cos(mom.heading) * 1.25f + (randF(st) - 0.5f) * 1.6f
                    if (!isBlocked(gx, gz, st.paddock)) {
                        st.goalLx = gx
                        st.goalLz = gz
                    }
                }
            }

            // State transitions when timer expires
            if (st.stateTimer <= 0f) {
                val r = randF(st)
                val nearShadeOak = hypot(st.lx - 13.0f, st.lz + 4.0f) < 3.4f ||
                    hypot(st.lx - 4.6f, st.lz - 9.8f) < 3.4f ||
                    hypot(st.lx - 12.6f, st.lz - 5.2f) < 3.2f ||
                    hypot(st.lx + 13.4f, st.lz - 6.2f) < 3.2f
                val nearTrough = st.paddock == PADDOCK_EAST_MAIN &&
                    st.lx in 2.15f..3.15f && st.lz in -4.05f..-0.35f

                when {
                    st.state == STATE_RESTING -> {
                        // Rise peacefully from oak shade & stroll out to graze
                        st.state = STATE_WALKING
                        st.stateTimer = 6.5f + randF(st) * 6.5f
                        pickNewGoal(st)
                    }
                    nearTrough && st.state != STATE_DRINKING && r < 0.55f -> {
                        st.state = STATE_DRINKING
                        st.stateTimer = 5.0f + randF(st) * 4.5f
                    }
                    nearShadeOak && st.breed != WorldCattleRanchBuilder.CowBreed.HEREFORD_BULL && r < 0.36f -> {
                        st.state = STATE_RESTING
                        st.stateTimer = 9.0f + randF(st) * 9.0f
                    }
                    r < 0.48f -> {
                        // Most common: unhurried grazing across lush clover turf
                        st.state = STATE_GRAZING
                        st.stateTimer = 6.0f + randF(st) * 7.5f
                        st.grazeStepTimer = 2.2f + randF(st) * 3.0f
                    }
                    r < 0.82f -> {
                        // Calm stroll to a fresh meadow patch or water trough
                        st.state = STATE_WALKING
                        st.stateTimer = 6.5f + randF(st) * 7.0f
                        pickNewGoal(st)
                    }
                    else -> {
                        // Standing serene cud-chewing & surveying the ranch
                        st.state = STATE_STANDING
                        st.stateTimer = 3.8f + randF(st) * 4.5f
                    }
                }
            }

            // Curious slow head scanning & grazing mowing sweeps
            if (st.lookTimer <= 0f) {
                st.lookTimer = when (st.state) {
                    STATE_GRAZING -> 1.1f + randF(st) * 1.4f
                    else -> 1.6f + randF(st) * 3.0f
                }
                st.headTargetYaw = when (st.state) {
                    STATE_STANDING -> (randF(st) - 0.5f) * 0.72f
                    STATE_RESTING -> (randF(st) - 0.5f) * 0.58f
                    STATE_GRAZING -> (randF(st) - 0.5f) * 0.56f
                    STATE_DRINKING -> (randF(st) - 0.5f) * 0.16f
                    else -> (randF(st) - 0.5f) * 0.24f
                }
            }

            // Steering & realistic bovine movement
            var targetSpeed = 0f
            if (st.state == STATE_WALKING) {
                val dx = st.goalLx - st.lx
                val dz = st.goalLz - st.lz
                val distGoal = hypot(dx, dz)
                if (distGoal < 0.68f) {
                    val nearTrough = st.paddock == PADDOCK_EAST_MAIN &&
                        st.lx in 2.10f..3.15f && st.lz in -4.05f..-0.35f
                    val nearShade = hypot(st.lx - 13.0f, st.lz + 4.0f) < 3.4f ||
                        hypot(st.lx - 4.6f, st.lz - 9.8f) < 3.4f
                    when {
                        nearTrough -> {
                            st.state = STATE_DRINKING
                            st.stateTimer = 5.5f + randF(st) * 4.5f
                        }
                        nearShade && randF(st) < 0.45f -> {
                            st.state = STATE_RESTING
                            st.stateTimer = 9.0f + randF(st) * 9.0f
                        }
                        randF(st) < 0.70f -> {
                            st.state = STATE_GRAZING
                            st.stateTimer = 6.0f + randF(st) * 7.0f
                        }
                        else -> {
                            st.state = STATE_STANDING
                            st.stateTimer = 3.5f + randF(st) * 4.0f
                        }
                    }
                } else {
                    var steerX = dx / distGoal
                    var steerZ = dz / distGoal

                    // Personal-space bovine separation (cows gracefully yield & never clip through each other!)
                    for (j in cows.indices) {
                        if (j == i) continue
                        val other = cows[j]
                        if (other.paddock != st.paddock) continue
                        val sx = st.lx - other.lx
                        val sz = st.lz - other.lz
                        val minSep = (st.scale + other.scale) * 1.08f
                        val d = hypot(sx, sz)
                        if (d > 0.001f && d < minSep) {
                            val push = ((minSep - d) / minSep) * 2.15f
                            steerX += (sx / d) * push
                            steerZ += (sz / d) * push
                        }
                    }

                    // Gentle repulsion from internal NE/SE fence divider & watering trough
                    if (st.paddock == PADDOCK_EAST_MAIN) {
                        if (st.lx < 12.6f && abs(st.lz - 0.8f) < 1.65f) {
                            steerZ += if (st.lz >= 0.8f) 1.8f else -1.8f
                        }
                        if (st.lx < 2.65f && st.lz in -4.8f..0.4f) {
                            steerX += 1.6f
                        }
                    }

                    val desiredHeading = atan2(steerX, steerZ)
                    val diff = wrapAngle(desiredHeading - st.heading)
                    val turnRate = if (st.scale < 0.75f) 2.6f else 1.45f // Cows turn smoothly with wide radius!
                    st.heading = wrapAngle(st.heading + diff.coerceIn(-turnRate * dt, turnRate * dt))
                    // Natural bovine head lead into the turn!
                    st.headTargetYaw = (diff * 0.45f).coerceIn(-0.42f, 0.42f)

                    val slowNear = (distGoal / 1.8f).coerceIn(0.38f, 1.0f)
                    val slowTurn = (1f - abs(diff) / PI.toFloat() * 0.65f).coerceIn(0.26f, 1.0f)
                    // Wait until cow has fully risen from resting before walking off!
                    val standReady = (1f - st.lieBlend * 1.4f).coerceIn(0f, 1f)
                    targetSpeed = st.maxSpeed * slowNear * slowTurn * standReady
                }
            } else if (st.state == STATE_DRINKING) {
                // Smoothly face straight west (-X) into the wooden watering trough!
                val desiredH = (-PI * 0.5).toFloat()
                val diff = wrapAngle(desiredH - st.heading)
                st.heading = wrapAngle(st.heading + diff.coerceIn(-1.6f * dt, 1.6f * dt))
            } else if (st.state == STATE_GRAZING) {
                // Authentic grazing crawl: take 1-2 unhurried steps forward every few seconds while grazing!
                st.grazeStepTimer -= dt
                if (st.grazeStepTimer < 0f && st.grazeStepTimer > -1.35f) {
                    val aheadX = st.lx + sin(st.heading) * 0.95f
                    val aheadZ = st.lz + cos(st.heading) * 0.95f
                    if (!isBlocked(aheadX, aheadZ, st.paddock)) {
                        targetSpeed = st.maxSpeed * 0.34f
                    }
                } else if (st.grazeStepTimer <= -1.35f) {
                    st.grazeStepTimer = 2.6f + randF(st) * 3.8f
                }
            }

            st.curSpeed += (targetSpeed - st.curSpeed) * expMove
            if (st.curSpeed > 0.008f) {
                val nextX = st.lx + sin(st.heading) * st.curSpeed * dt
                val nextZ = st.lz + cos(st.heading) * st.curSpeed * dt
                if (!isBlocked(nextX, nextZ, st.paddock)) {
                    st.lx = nextX
                    st.lz = nextZ
                } else if (st.state == STATE_WALKING) {
                    pickNewGoal(st)
                }
                // Distance-integrated 4-beat bovine stride phase (calibrated to 1.34m leg geometry — ZERO hoof skating!)
                val strideFreq = 3.55f / st.scale.coerceAtLeast(0.55f)
                st.gaitPhase = (st.gaitPhase + st.curSpeed * dt * strideFreq) % TWO_PI
            }

            // Smooth behavioral blend channels
            val targetWalk = (st.curSpeed / (st.maxSpeed * 0.62f)).coerceIn(0f, 1f)
            val targetNeckDip = when (st.state) {
                STATE_GRAZING -> 1.00f
                STATE_DRINKING -> 0.56f
                STATE_RESTING -> 0.08f
                else -> 0.0f
            }
            val targetLie = if (st.state == STATE_RESTING) 1.0f else 0.0f

            st.walkBlend += (targetWalk - st.walkBlend) * expAnim
            st.neckDip += (targetNeckDip - st.neckDip) * expAnim
            st.lieBlend += (targetLie - st.lieBlend) * expLie
            st.headYaw += (st.headTargetYaw - st.headYaw) * expYaw

            if (!ranchVisible) continue

            val ls = WorldGeography.OUTER_LANDMARK_SCALE
            val wx = ox + st.lx * ls
            val wz = oz + st.lz * ls
            val wy = WorldCattleRanchBuilder.cowGroundY(wx, wz)
            val effScale = st.scale * ls
            if (!worldExpansion.isSphereVisible(wx, wy + 0.90f * effScale, wz, 2.15f * effScale)) continue

            val k = visCount++
            visBreedOrd[k] = st.breed.ordinal
            visX[k] = wx
            visY[k] = wy
            visZ[k] = wz
            visCos[k] = cos(st.heading)
            visSin[k] = sin(st.heading)
            visScale[k] = effScale
            visGait[k] = st.gaitPhase
            visWalk[k] = st.walkBlend
            visNeckDip[k] = st.neckDip
            visHeadYaw[k] = st.headYaw
            visLie[k] = st.lieBlend
            visBreath[k] = st.breathPhase
            visTailEar[k] = st.tailSwishOut
            visTintR[k] = st.tintR
            visTintG[k] = st.tintG
            visTintB[k] = st.tintB
        }
    }
}
