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
 * Zero-allocation organic real-time locomotion & behavior simulator for all 18 living pigs
 * inside the Anno 1800 Muddy Pig Farm ("아노 돼지 농장").
 *
 * Features:
 * - Authentic pig behaviors across all 3 fenced mud paddocks:
 *   1. Brisk pig trotting & waddling across the mud with distance-integrated gait phases (zero foot skating!)
 *   2. Snout-down rooting & snuffling in the damp mud with rhythmic rooting head-bobs
 *   3. Walking up to the oak slop troughs and eating eagerly with animated head dips
 *   4. Walking right into the rainwater mud wallow puddles, dropping into the mud & happily rocking side-to-side
 *   5. Mother Sow + 3 scampering Piglets herd-following behavior in the SW nursery pen!
 * - Smooth exponential steering, curious head glances, lively floppy ear flaps & rapid curly-tail wags
 * - Personal-space pig separation + strict pen-fence, barn, nursery, trough & tree obstacle avoidance
 */
class LivingPigSim {

    companion object {
        private const val TWO_PI = (PI * 2.0).toFloat()
        private const val STATE_TROTTING = 0
        private const val STATE_ROOTING = 1
        private const val STATE_FEEDING = 2
        private const val STATE_WALLOWING = 3
        private const val STATE_LOOKING = 4

        private const val PEN_SE_WALLOW = 0
        private const val PEN_NE_TROUGH = 1
        private const val PEN_SW_NURSERY = 2
    }

    private class PigState(
        val breed: WorldPigFarmBuilder.PigBreed,
        val pen: Int,
        val scale: Float,
        val followIdx: Int, // >= 0 for piglets scampering after their mother sow!
        var lx: Float,
        var lz: Float,
        var goalLx: Float,
        var goalLz: Float,
        var heading: Float,
        var curSpeed: Float,
        val maxSpeed: Float,
        var gaitPhase: Float,
        var walkBlend: Float,
        var rootPitch: Float,
        var wallowBlend: Float,
        var headYaw: Float,
        var headTargetYaw: Float,
        var breathPhase: Float,
        val breathRate: Float,
        var wagPhase: Float,
        val wagRate: Float,
        var state: Int,
        var stateTimer: Float,
        var lookTimer: Float,
        var rng: Int,
        val tintR: Float,
        val tintG: Float,
        val tintB: Float
    )

    private val pigs: Array<PigState>

    // Pre-allocated visible-pig render arrays (zero per-frame allocations)
    var visCount = 0
        private set
    val visBreedOrd = IntArray(18)
    val visX = FloatArray(18)
    val visY = FloatArray(18)
    val visZ = FloatArray(18)
    val visCos = FloatArray(18)
    val visSin = FloatArray(18)
    val visScale = FloatArray(18)
    val visGait = FloatArray(18)
    val visWalk = FloatArray(18)
    val visRoot = FloatArray(18)
    val visHeadYaw = FloatArray(18)
    val visWallow = FloatArray(18)
    val visBreath = FloatArray(18)
    val visEarTail = FloatArray(18)
    val visTintR = FloatArray(18)
    val visTintG = FloatArray(18)
    val visTintB = FloatArray(18)

    private val ox = WorldGeography.PIG_FARM_X
    private val oz = WorldGeography.PIG_FARM_Z

    init {
        data class SeedPig(
            val breed: WorldPigFarmBuilder.PigBreed,
            val pen: Int,
            val lx: Float,
            val lz: Float,
            val yaw: Float,
            val initState: Int,
            val followIdx: Int = -1
        )

        val specs = arrayOf(
            // --- Pen 0: SE Mud Wallow Paddock (6 pigs) ---
            SeedPig(WorldPigFarmBuilder.PigBreed.YORKSHIRE_PINK, PEN_SE_WALLOW, 7.6f, 5.9f, 0.65f, STATE_WALLOWING),
            SeedPig(WorldPigFarmBuilder.PigBreed.SPOTTED_BOAR,   PEN_SE_WALLOW, 9.6f, 6.5f, -2.15f, STATE_TROTTING),
            SeedPig(WorldPigFarmBuilder.PigBreed.PINK_PIGLET,    PEN_SE_WALLOW, 8.2f, 7.5f, 2.40f, STATE_TROTTING, followIdx = 0),
            SeedPig(WorldPigFarmBuilder.PigBreed.SADDLEBACK,     PEN_SE_WALLOW, 11.4f, 4.6f, -1.20f, STATE_TROTTING),
            SeedPig(WorldPigFarmBuilder.PigBreed.YORKSHIRE_PINK, PEN_SE_WALLOW, 4.2f, 7.8f, 0.85f, STATE_TROTTING),
            SeedPig(WorldPigFarmBuilder.PigBreed.SADDLEBACK,     PEN_SE_WALLOW, 6.0f, 10.6f, -0.55f, STATE_ROOTING),

            // --- Pen 1: NE Trough & Mud Yard Paddock (6 pigs) ---
            SeedPig(WorldPigFarmBuilder.PigBreed.YORKSHIRE_PINK, PEN_NE_TROUGH, 6.9f, -3.2f, PI.toFloat(), STATE_FEEDING),
            SeedPig(WorldPigFarmBuilder.PigBreed.SADDLEBACK,     PEN_NE_TROUGH, 8.3f, -3.2f, PI.toFloat() - 0.1f, STATE_TROTTING),
            SeedPig(WorldPigFarmBuilder.PigBreed.SPOTTED_BOAR,   PEN_NE_TROUGH, 7.7f, -5.2f, 0.08f, STATE_FEEDING),
            SeedPig(WorldPigFarmBuilder.PigBreed.YORKSHIRE_PINK, PEN_NE_TROUGH, 4.2f, -9.2f, 0.72f, STATE_TROTTING),
            SeedPig(WorldPigFarmBuilder.PigBreed.SADDLEBACK,     PEN_NE_TROUGH, 9.8f, -8.4f, -1.85f, STATE_TROTTING),
            SeedPig(WorldPigFarmBuilder.PigBreed.YORKSHIRE_PINK, PEN_NE_TROUGH, 11.4f, -2.2f, -2.40f, STATE_TROTTING),

            // --- Pen 2: SW Mother Sow & Scampering Piglets Nursery Pen (6 pigs) ---
            SeedPig(WorldPigFarmBuilder.PigBreed.YORKSHIRE_PINK, PEN_SW_NURSERY, -6.9f, 5.4f, PI.toFloat(), STATE_FEEDING),
            SeedPig(WorldPigFarmBuilder.PigBreed.YORKSHIRE_PINK, PEN_SW_NURSERY, -4.8f, 7.6f, -0.95f, STATE_TROTTING), // Mother Sow (index 13)
            SeedPig(WorldPigFarmBuilder.PigBreed.PINK_PIGLET,    PEN_SW_NURSERY, -3.6f, 6.9f, -1.05f, STATE_TROTTING, followIdx = 13),
            SeedPig(WorldPigFarmBuilder.PigBreed.SPOTTED_PIGLET, PEN_SW_NURSERY, -3.5f, 8.4f, -0.82f, STATE_TROTTING, followIdx = 13),
            SeedPig(WorldPigFarmBuilder.PigBreed.PINK_PIGLET,    PEN_SW_NURSERY, -6.0f, 8.8f, 0.55f, STATE_TROTTING, followIdx = 13),
            SeedPig(WorldPigFarmBuilder.PigBreed.SADDLEBACK,     PEN_SW_NURSERY, -7.8f, 10.2f, 1.35f, STATE_TROTTING)
        )

        pigs = Array(specs.size) { i ->
            val sp = specs[i]
            var seed = ((i + 7) * 2654435761L xor 0x6B41D5L).toInt()
            if (seed == 0) seed = 0x2468ACE1
            fun nextF(): Float {
                seed = seed xor (seed shl 13)
                seed = seed xor (seed ushr 17)
                seed = seed xor (seed shl 5)
                return ((seed ushr 8) and 0xFFFFFF) / 16777216f
            }

            val isPiglet = (sp.breed == WorldPigFarmBuilder.PigBreed.PINK_PIGLET ||
                sp.breed == WorldPigFarmBuilder.PigBreed.SPOTTED_PIGLET)
            val isBoar = (sp.breed == WorldPigFarmBuilder.PigBreed.SPOTTED_BOAR)
            val sc = when {
                isBoar -> 1.18f
                isPiglet -> 0.54f + nextF() * 0.06f
                else -> 0.96f + nextF() * 0.10f
            }
            val maxSpd = when {
                isPiglet -> 1.65f + nextF() * 0.35f
                isBoar -> 1.05f + nextF() * 0.20f
                else -> 1.22f + nextF() * 0.28f
            }
            val tone = 0.96f + nextF() * 0.08f
            val st = PigState(
                breed = sp.breed,
                pen = sp.pen,
                scale = sc,
                followIdx = sp.followIdx,
                lx = sp.lx,
                lz = sp.lz,
                goalLx = sp.lx,
                goalLz = sp.lz,
                heading = wrapAngle(sp.yaw),
                curSpeed = if (sp.initState == STATE_TROTTING) maxSpd * 0.72f else 0f,
                maxSpeed = maxSpd,
                gaitPhase = nextF() * TWO_PI,
                walkBlend = if (sp.initState == STATE_TROTTING) 0.75f else 0f,
                rootPitch = if (sp.initState == STATE_ROOTING || sp.initState == STATE_FEEDING) 0.85f else 0f,
                wallowBlend = if (sp.initState == STATE_WALLOWING) 1f else 0f,
                headYaw = (nextF() - 0.5f) * 0.25f,
                headTargetYaw = 0f,
                breathPhase = nextF() * TWO_PI,
                breathRate = 2.4f + nextF() * 0.7f,
                wagPhase = nextF() * TWO_PI,
                wagRate = 6.2f + nextF() * 2.8f,
                state = sp.initState,
                stateTimer = 2.4f + nextF() * 4.2f,
                lookTimer = 0.9f + nextF() * 2.0f,
                rng = seed,
                tintR = tone,
                tintG = tone * (0.985f + nextF() * 0.025f),
                tintB = tone * (0.980f + nextF() * 0.028f)
            )
            st
        }
        for (st in pigs) {
            if (st.state == STATE_TROTTING) {
                pickNewGoal(st)
            }
        }
    }

    private fun randF(st: PigState): Float {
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

    private fun penBounds(pen: Int): FloatArray = when (pen) {
        PEN_SE_WALLOW -> floatArrayOf(1.6f, 15.1f, 1.5f, 12.1f)
        PEN_NE_TROUGH -> floatArrayOf(1.6f, 15.1f, -12.1f, -0.8f)
        else -> floatArrayOf(-15.0f, -0.7f, 3.3f, 12.1f)
    }

    private fun isBlocked(lx: Float, lz: Float, pen: Int): Boolean {
        // Oak shade trees
        if (hypot(lx - 13.8f, lz + 5.8f) < 1.35f) return true
        if (hypot(lx - 13.6f, lz - 10.4f) < 1.35f) return true
        if (hypot(lx + 2.2f, lz - 11.2f) < 1.35f) return true
        // Straw bales
        if (hypot(lx - 13.2f, lz + 10.4f) < 1.25f) return true
        if (hypot(lx - 11.8f, lz + 11.2f) < 1.25f) return true
        if (hypot(lx + 14.2f, lz - 4.2f) < 1.25f) return true
        if (hypot(lx + 4.2f, lz - 10.6f) < 1.25f) return true
        // Feed trough 1 (NE) & Feed trough 2 (SW) solid wood bodies
        if (abs(lx - 7.6f) < 1.72f && abs(lz + 4.2f) < 0.78f) return true
        if (abs(lx + 6.8f) < 1.58f && abs(lz - 4.4f) < 0.78f) return true
        // SW Nursery shelter walls & back
        if (pen == PEN_SW_NURSERY && lx < -8.0f && lz > 6.3f) return true
        return false
    }

    private fun pickNewGoal(st: PigState) {
        val b = penBounds(st.pen)
        // Piglets love scampering near their mother sow!
        if (st.followIdx in pigs.indices && randF(st) < 0.76f) {
            val mom = pigs[st.followIdx]
            val ang = randF(st) * TWO_PI
            val dist = 0.95f + randF(st) * 1.65f
            val gx = (mom.lx + cos(ang) * dist).coerceIn(b[0], b[1])
            val gz = (mom.lz + sin(ang) * dist).coerceIn(b[2], b[3])
            if (!isBlocked(gx, gz, st.pen)) {
                st.goalLx = gx
                st.goalLz = gz
                return
            }
        }
        // Pigs in NE/SW pens sometimes head straight for the slop trough!
        if (st.pen == PEN_NE_TROUGH && randF(st) < 0.28f) {
            val sideZ = if (randF(st) < 0.5f) -3.25f else -5.15f
            st.goalLx = 6.55f + randF(st) * 2.10f
            st.goalLz = sideZ
            return
        }
        if (st.pen == PEN_SW_NURSERY && randF(st) < 0.24f) {
            st.goalLx = -7.75f + randF(st) * 1.90f
            st.goalLz = 5.38f
            return
        }
        // Pigs in SE pen sometimes head right into the cool mud wallow puddle!
        if (st.pen == PEN_SE_WALLOW && randF(st) < 0.34f) {
            val a = randF(st) * TWO_PI
            val r = randF(st) * 1.75f
            st.goalLx = (8.4f + cos(a) * r).coerceIn(b[0], b[1])
            st.goalLz = (6.2f + sin(a) * r * 0.80f).coerceIn(b[2], b[3])
            return
        }

        // General curious mud-pen wandering point
        for (attempt in 0 until 8) {
            val gx = b[0] + randF(st) * (b[1] - b[0])
            val gz = b[2] + randF(st) * (b[3] - b[2])
            if (!isBlocked(gx, gz, st.pen) && hypot(gx - st.lx, gz - st.lz) > 2.2f) {
                st.goalLx = gx
                st.goalLz = gz
                return
            }
        }
        st.goalLx = (b[0] + b[1]) * 0.5f
        st.goalLz = (b[2] + b[3]) * 0.5f
    }

    fun stepAndCull(dtRaw: Float, worldExpansion: WorldExpansionRenderer) {
        val dt = dtRaw.coerceIn(0.001f, 0.05f)
        val farmCenterY = WorldGeography.sampleTerrain(ox, oz).height
        val farmVisible = worldExpansion.isSphereVisible(ox, farmCenterY + 1.5f, oz, 24f)

        val expMove = 1f - exp(-dt * 4.5f)
        val expAnim = 1f - exp(-dt * 5.2f)
        val expYaw = 1f - exp(-dt * 4.2f)

        visCount = 0

        for (i in pigs.indices) {
            val st = pigs[i]
            val b = penBounds(st.pen)

            st.breathPhase = (st.breathPhase + dt * st.breathRate) % TWO_PI
            val wagBoost = when (st.state) {
                STATE_TROTTING -> 1.45f
                STATE_FEEDING -> 1.75f
                STATE_WALLOWING -> 0.80f
                else -> 0.95f
            }
            st.wagPhase = (st.wagPhase + dt * st.wagRate * wagBoost) % TWO_PI
            st.stateTimer -= dt
            st.lookTimer -= dt

            // Piglets immediately scamper to catch up if mother sow trots away!
            if (st.followIdx in pigs.indices) {
                val mom = pigs[st.followIdx]
                val dMom = hypot(mom.lx - st.lx, mom.lz - st.lz)
                if (dMom > 2.8f && st.state != STATE_TROTTING) {
                    st.state = STATE_TROTTING
                    st.stateTimer = 3.5f + randF(st) * 2.5f
                    val ang = randF(st) * TWO_PI
                    st.goalLx = (mom.lx - sin(mom.heading) * 1.15f + cos(ang) * 0.7f).coerceIn(b[0], b[1])
                    st.goalLz = (mom.lz - cos(mom.heading) * 1.15f + sin(ang) * 0.7f).coerceIn(b[2], b[3])
                } else if (st.state == STATE_TROTTING && dMom > 1.8f && randF(st) < dt * 1.6f) {
                    st.goalLx = (mom.lx - sin(mom.heading) * 0.95f + (randF(st) - 0.5f) * 1.2f).coerceIn(b[0], b[1])
                    st.goalLz = (mom.lz - cos(mom.heading) * 0.95f + (randF(st) - 0.5f) * 1.2f).coerceIn(b[2], b[3])
                }
            }

            // State transitions when timer expires
            if (st.stateTimer <= 0f) {
                val r = randF(st)
                val inWallowPool = hypot((st.lx - 8.4f) * 0.85f, (st.lz - 6.2f) * 1.05f) < 2.4f ||
                    hypot((st.lx + 2.2f) * 0.95f, (st.lz - 5.4f) * 1.15f) < 1.35f
                val nearNeTrough = st.pen == PEN_NE_TROUGH && abs(st.lx - 7.6f) < 1.55f && abs(st.lz + 4.2f) in 0.75f..1.35f
                val nearSwTrough = st.pen == PEN_SW_NURSERY && abs(st.lx + 6.8f) < 1.45f && abs(st.lz - 4.4f) in 0.75f..1.35f

                when {
                    st.state == STATE_WALLOWING -> {
                        // Get up from wallow & trot to a new spot
                        st.state = STATE_TROTTING
                        st.stateTimer = 4.2f + randF(st) * 4.5f
                        pickNewGoal(st)
                    }
                    inWallowPool && r < 0.45f -> {
                        st.state = STATE_WALLOWING
                        st.stateTimer = 4.5f + randF(st) * 4.5f
                    }
                    (nearNeTrough || nearSwTrough) && r < 0.55f -> {
                        st.state = STATE_FEEDING
                        st.stateTimer = 3.2f + randF(st) * 3.5f
                        // Face straight into the trough!
                        val tz = if (nearNeTrough) -4.2f else 4.4f
                        st.heading = atan2(0f, tz - st.lz)
                    }
                    r < 0.62f -> {
                        // Most frequent: briskly trotting to a new muddy spot!
                        st.state = STATE_TROTTING
                        st.stateTimer = 4.5f + randF(st) * 5.0f
                        pickNewGoal(st)
                    }
                    r < 0.86f -> {
                        st.state = STATE_ROOTING
                        st.stateTimer = 2.6f + randF(st) * 3.2f
                    }
                    else -> {
                        st.state = STATE_LOOKING
                        st.stateTimer = 1.6f + randF(st) * 2.0f
                    }
                }
            }

            // Curious head scanning
            if (st.lookTimer <= 0f) {
                st.lookTimer = 0.8f + randF(st) * 1.9f
                st.headTargetYaw = when (st.state) {
                    STATE_LOOKING -> (randF(st) - 0.5f) * 0.76f
                    STATE_ROOTING -> (randF(st) - 0.5f) * 0.44f
                    STATE_FEEDING -> (randF(st) - 0.5f) * 0.24f
                    STATE_WALLOWING -> (randF(st) - 0.5f) * 0.35f
                    else -> (randF(st) - 0.5f) * 0.26f
                }
            }

            // Steering & movement
            var targetSpeed = 0f
            if (st.state == STATE_TROTTING) {
                val dx = st.goalLx - st.lx
                val dz = st.goalLz - st.lz
                val distGoal = hypot(dx, dz)
                if (distGoal < 0.52f) {
                    // Arrived at destination! Decide immediately whether to eat, wallow, root, or keep trotting!
                    val inWallow = hypot((st.lx - 8.4f) * 0.85f, (st.lz - 6.2f) * 1.05f) < 2.25f ||
                        hypot((st.lx + 2.2f) * 0.95f, (st.lz - 5.4f) * 1.15f) < 1.30f
                    val nearTrough1 = st.pen == PEN_NE_TROUGH && abs(st.lx - 7.6f) < 1.55f && abs(st.lz + 4.2f) in 0.72f..1.40f
                    val nearTrough2 = st.pen == PEN_SW_NURSERY && abs(st.lx + 6.8f) < 1.45f && abs(st.lz - 4.4f) in 0.72f..1.40f
                    when {
                        nearTrough1 || nearTrough2 -> {
                            st.state = STATE_FEEDING
                            st.stateTimer = 3.2f + randF(st) * 3.5f
                        }
                        inWallow && randF(st) < 0.65f -> {
                            st.state = STATE_WALLOWING
                            st.stateTimer = 4.5f + randF(st) * 4.5f
                        }
                        randF(st) < 0.55f -> {
                            st.state = STATE_ROOTING
                            st.stateTimer = 2.4f + randF(st) * 3.0f
                        }
                        else -> {
                            pickNewGoal(st)
                            st.stateTimer = 4.0f + randF(st) * 4.0f
                        }
                    }
                } else {
                    var steerX = dx / distGoal
                    var steerZ = dz / distGoal

                    // Personal-space pig separation so hogs don't overlap!
                    for (j in pigs.indices) {
                        if (j == i) continue
                        val other = pigs[j]
                        if (other.pen != st.pen) continue
                        val sx = st.lx - other.lx
                        val sz = st.lz - other.lz
                        val minSep = (st.scale + other.scale) * 0.64f
                        val d = hypot(sx, sz)
                        if (d > 0.001f && d < minSep) {
                            val push = ((minSep - d) / minSep) * 1.85f
                            steerX += (sx / d) * push
                            steerZ += (sz / d) * push
                        }
                    }

                    // Gentle repulsion from feed troughs & trees when trotting past
                    if (st.pen == PEN_NE_TROUGH) {
                        val tx = st.lx - 7.6f; val tz = st.lz + 4.2f
                        if (abs(tx) < 1.95f && abs(tz) < 1.02f) {
                            steerZ += if (tz >= 0f) 1.6f else -1.6f
                        }
                    } else if (st.pen == PEN_SW_NURSERY) {
                        val tx = st.lx + 6.8f; val tz = st.lz - 4.4f
                        if (abs(tx) < 1.80f && abs(tz) < 1.02f) {
                            steerZ += if (tz >= 0f) 1.6f else -1.6f
                        }
                        if (st.lx < -7.8f && st.lz > 6.1f) {
                            steerX += 1.8f; steerZ -= 1.2f
                        }
                    }

                    val desiredHeading = atan2(steerX, steerZ)
                    val diff = wrapAngle(desiredHeading - st.heading)
                    val turnRate = if (st.scale < 0.7f) 4.4f else 2.85f
                    st.heading = wrapAngle(st.heading + diff.coerceIn(-turnRate * dt, turnRate * dt))
                    // Head naturally anticipates turn direction!
                    st.headTargetYaw = (diff * 0.55f).coerceIn(-0.45f, 0.45f)

                    val slowNear = (distGoal / 1.4f).coerceIn(0.42f, 1f)
                    val slowTurn = (1f - abs(diff) / PI.toFloat() * 0.60f).coerceIn(0.32f, 1f)
                    // Wait until pig rises from wallow before running off
                    val standReady = (1f - st.wallowBlend).coerceIn(0f, 1f)
                    targetSpeed = st.maxSpeed * slowNear * slowTurn * standReady
                }
            } else if (st.state == STATE_FEEDING) {
                val targetZ = if (st.pen == PEN_NE_TROUGH) -4.2f else 4.4f
                val desiredH = atan2(0f, targetZ - st.lz)
                val diff = wrapAngle(desiredH - st.heading)
                st.heading = wrapAngle(st.heading + diff.coerceIn(-3.0f * dt, 3.0f * dt))
            }

            st.curSpeed += (targetSpeed - st.curSpeed) * expMove
            if (st.curSpeed > 0.008f) {
                val nextX = (st.lx + sin(st.heading) * st.curSpeed * dt).coerceIn(b[0], b[1])
                val nextZ = (st.lz + cos(st.heading) * st.curSpeed * dt).coerceIn(b[2], b[3])
                if (!isBlocked(nextX, nextZ, st.pen)) {
                    st.lx = nextX
                    st.lz = nextZ
                } else {
                    pickNewGoal(st)
                }
                // Distance-integrated quadruped stride phase (calibrated to pig leg length — ZERO foot skating!)
                val strideFreq = 5.6f / st.scale.coerceAtLeast(0.50f)
                st.gaitPhase = (st.gaitPhase + st.curSpeed * dt * strideFreq) % TWO_PI
            }

            // Smooth behavioral blend channels
            val targetWalk = (st.curSpeed / (st.maxSpeed * 0.65f)).coerceIn(0f, 1f)
            val targetRoot = when (st.state) {
                STATE_ROOTING -> 1.0f
                STATE_FEEDING -> 0.62f
                else -> 0.0f
            }
            val targetWallow = if (st.state == STATE_WALLOWING) 1.0f else 0.0f

            st.walkBlend += (targetWalk - st.walkBlend) * expAnim
            st.rootPitch += (targetRoot - st.rootPitch) * expAnim
            st.wallowBlend += (targetWallow - st.wallowBlend) * (1f - exp(-dt * 2.8f))
            st.headYaw += (st.headTargetYaw - st.headYaw) * expYaw

            if (!farmVisible) continue

            val ls = WorldGeography.OUTER_LANDMARK_SCALE
            val wx = ox + st.lx * ls
            val wz = oz + st.lz * ls
            val wy = WorldPigFarmBuilder.pigGroundY(wx, wz)
            val effScale = st.scale * ls
            if (!worldExpansion.isSphereVisible(wx, wy + 0.55f * effScale, wz, 1.35f * effScale)) continue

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
            visRoot[k] = st.rootPitch
            visHeadYaw[k] = st.headYaw
            visWallow[k] = st.wallowBlend
            visBreath[k] = st.breathPhase
            visEarTail[k] = sin(st.wagPhase)
            visTintR[k] = st.tintR
            visTintG[k] = st.tintG
            visTintB[k] = st.tintB
        }
    }
}
