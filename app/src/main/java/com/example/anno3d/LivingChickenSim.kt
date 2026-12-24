package com.example.anno3d

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Zero-allocation organic real-time flock simulator for 28 living chickens inside the
 * Anno 1800 Poultry Farm ("아노 양계장").
 *
 * Authentic avian behaviors:
 *  1. Brisk two-legged strutting & scratching locomotion with distance-integrated stride phase
 *     and signature rhythmic chicken head-bobbing
 *  2. Energetic ground pecking & grain foraging near both wooden V-trough feeders and coops
 *  3. Visiting both round stone-and-copper water founts to dip beaks & sip water
 *  4. Brief joyous wing-flapping / feather-ruffling & proud Rooster crowing stretches
 *  5. Cozy dust-bathing / sitting nests in oak shade and beside the straw bales
 *  6. 3 adorable broods of fluffy golden chicks tightly following their mother hens across the yard!
 *  7. Free movement between West Courtyard & East Free-Range Run through the open central run gate
 *     (x = -1.4, z in +1.8..+5.8), with strict avoidance around cottage, 3 coops, feeders, water founts & oaks.
 */
class LivingChickenSim {

    companion object {
        private const val TWO_PI = (PI * 2.0).toFloat()
        private const val STATE_WALKING = 0
        private const val STATE_PECKING = 1
        private const val STATE_DRINKING = 2
        private const val STATE_SITTING = 3
        private const val STATE_FLAP_CROW = 4
        private const val STATE_IDLE = 5

        private const val MAX_BIRDS = 32
    }

    private class BirdState(
        val breed: WorldPoultryFarmBuilder.ChickenBreed,
        val preferWest: Boolean,
        val scale: Float,
        val followIdx: Int, // >= 0 for golden chicks trailing their mother hen!
        var lx: Float,
        var lz: Float,
        var goalLx: Float,
        var goalLz: Float,
        var heading: Float,
        var curSpeed: Float,
        val maxSpeed: Float,
        var gaitPhase: Float,
        var walkBlend: Float,
        var peckDip: Float,
        var wingFlap: Float,
        var sitBlend: Float,
        var headYaw: Float,
        var headTargetYaw: Float,
        var tailPhase: Float,
        var peckBurstPhase: Float,
        var state: Int,
        var stateTimer: Float,
        var lookTimer: Float,
        var rng: Int,
        val tintR: Float,
        val tintG: Float,
        val tintB: Float
    )

    private val birds: Array<BirdState>

    // Pre-allocated visible-chicken render arrays (zero per-frame heap allocations)
    var visCount = 0
        private set
    val visBreedOrd = IntArray(MAX_BIRDS)
    val visX = FloatArray(MAX_BIRDS)
    val visY = FloatArray(MAX_BIRDS)
    val visZ = FloatArray(MAX_BIRDS)
    val visCos = FloatArray(MAX_BIRDS)
    val visSin = FloatArray(MAX_BIRDS)
    val visScale = FloatArray(MAX_BIRDS)
    val visGait = FloatArray(MAX_BIRDS)
    val visWalk = FloatArray(MAX_BIRDS)
    val visPeck = FloatArray(MAX_BIRDS)
    val visHeadYaw = FloatArray(MAX_BIRDS)
    val visWingFlap = FloatArray(MAX_BIRDS)
    val visSit = FloatArray(MAX_BIRDS)
    val visTailPhase = FloatArray(MAX_BIRDS)
    val visTintR = FloatArray(MAX_BIRDS)
    val visTintG = FloatArray(MAX_BIRDS)
    val visTintB = FloatArray(MAX_BIRDS)

    private val ox = WorldGeography.POULTRY_FARM_X
    private val oz = WorldGeography.POULTRY_FARM_Z

    init {
        data class SeedBird(
            val breed: WorldPoultryFarmBuilder.ChickenBreed,
            val preferWest: Boolean,
            val lx: Float,
            val lz: Float,
            val yaw: Float,
            val initState: Int,
            val followIdx: Int = -1
        )

        val specs = arrayOf(
            // --- 3 Proud Farmyard Roosters watching over the East Run & West Courtyard ---
            SeedBird(WorldPoultryFarmBuilder.ChickenBreed.ROOSTER,      false,  6.2f, -3.6f,  0.40f, STATE_FLAP_CROW),
            SeedBird(WorldPoultryFarmBuilder.ChickenBreed.ROOSTER,      false,  8.6f,  3.6f, -1.85f, STATE_WALKING),
            SeedBird(WorldPoultryFarmBuilder.ChickenBreed.ROOSTER,      true,  -4.6f,  5.4f,  0.85f, STATE_WALKING),

            // --- Brood 1: White Mother Hen (idx 3) + 3 Fluffy Golden Chicks in East Meadow Run ---
            SeedBird(WorldPoultryFarmBuilder.ChickenBreed.WHITE_HEN,    false,  2.8f, -3.4f,  0.75f, STATE_WALKING),
            SeedBird(WorldPoultryFarmBuilder.ChickenBreed.CHICK,        false,  2.2f, -3.9f,  0.65f, STATE_WALKING, followIdx = 3),
            SeedBird(WorldPoultryFarmBuilder.ChickenBreed.CHICK,        false,  3.3f, -4.1f,  0.85f, STATE_WALKING, followIdx = 3),
            SeedBird(WorldPoultryFarmBuilder.ChickenBreed.CHICK,        false,  2.6f, -4.5f,  0.70f, STATE_PECKING, followIdx = 3),

            // --- Brood 2: Red Mother Hen (idx 7) + 3 Fluffy Golden Chicks near Brooder Coop C ---
            SeedBird(WorldPoultryFarmBuilder.ChickenBreed.RED_HEN,      true,  -7.8f,  5.2f,  1.25f, STATE_WALKING),
            SeedBird(WorldPoultryFarmBuilder.ChickenBreed.CHICK,        true,  -8.4f,  4.8f,  1.15f, STATE_WALKING, followIdx = 7),
            SeedBird(WorldPoultryFarmBuilder.ChickenBreed.CHICK,        true,  -8.2f,  5.8f,  1.35f, STATE_WALKING, followIdx = 7),
            SeedBird(WorldPoultryFarmBuilder.ChickenBreed.CHICK,        true,  -7.3f,  5.9f,  1.05f, STATE_PECKING, followIdx = 7),

            // --- Brood 3: Speckled Mother Hen (idx 11) + 2 Fluffy Golden Chicks near South Feeder ---
            SeedBird(WorldPoultryFarmBuilder.ChickenBreed.SPECKLED_HEN, false,  5.2f,  8.2f, -0.55f, STATE_PECKING),
            SeedBird(WorldPoultryFarmBuilder.ChickenBreed.CHICK,        false,  4.6f,  8.6f, -0.45f, STATE_PECKING, followIdx = 11),
            SeedBird(WorldPoultryFarmBuilder.ChickenBreed.CHICK,        false,  5.7f,  8.8f, -0.75f, STATE_WALKING, followIdx = 11),

            // --- Foraging around Grain Feeder 1 (4.6, -1.4) & Grain Feeder 2 (7.4, 6.4) ---
            SeedBird(WorldPoultryFarmBuilder.ChickenBreed.WHITE_HEN,    false,  3.6f, -1.5f,  1.52f, STATE_PECKING),
            SeedBird(WorldPoultryFarmBuilder.ChickenBreed.RED_HEN,      false,  5.7f, -1.2f, -1.48f, STATE_PECKING),
            SeedBird(WorldPoultryFarmBuilder.ChickenBreed.SPECKLED_HEN, false,  4.8f, -0.1f,  3.05f, STATE_PECKING),
            SeedBird(WorldPoultryFarmBuilder.ChickenBreed.WHITE_HEN,    false,  7.2f,  5.3f,  0.10f, STATE_PECKING),
            SeedBird(WorldPoultryFarmBuilder.ChickenBreed.RED_HEN,      false,  8.4f,  7.3f, -2.55f, STATE_PECKING),

            // --- Sipping at Water Fount 1 (2.0, 3.2) & Water Fount 2 (-5.4, 2.4) ---
            SeedBird(WorldPoultryFarmBuilder.ChickenBreed.WHITE_HEN,    false,  2.0f,  1.95f,  0.02f, STATE_DRINKING),
            SeedBird(WorldPoultryFarmBuilder.ChickenBreed.SPECKLED_HEN, true,  -4.2f,  2.45f, -1.56f, STATE_DRINKING),

            // --- Free-Range Hens Strutting, Scratching & Sitting in Oak Shade ---
            SeedBird(WorldPoultryFarmBuilder.ChickenBreed.RED_HEN,      false, 10.6f, -4.4f, -2.10f, STATE_SITTING),
            SeedBird(WorldPoultryFarmBuilder.ChickenBreed.WHITE_HEN,    false, 11.0f,  7.4f, -0.90f, STATE_SITTING),
            SeedBird(WorldPoultryFarmBuilder.ChickenBreed.SPECKLED_HEN, false,  7.4f,  1.2f,  1.90f, STATE_WALKING),
            SeedBird(WorldPoultryFarmBuilder.ChickenBreed.RED_HEN,      false,  0.8f,  6.8f,  0.55f, STATE_WALKING),
            SeedBird(WorldPoultryFarmBuilder.ChickenBreed.WHITE_HEN,    true,  -4.8f, -1.6f,  2.25f, STATE_PECKING),
            SeedBird(WorldPoultryFarmBuilder.ChickenBreed.SPECKLED_HEN, true,  -8.6f,  8.8f,  0.42f, STATE_SITTING),
            SeedBird(WorldPoultryFarmBuilder.ChickenBreed.RED_HEN,      true,  -3.6f,  8.4f, -1.20f, STATE_WALKING)
        )

        birds = Array(specs.size) { i ->
            val sp = specs[i]
            var seed = ((i + 29) * 2654435761L xor 0x6B41E5L).toInt()
            if (seed == 0) seed = 0x2468ACE1
            fun nextF(): Float {
                seed = seed xor (seed shl 13)
                seed = seed xor (seed ushr 17)
                seed = seed xor (seed shl 5)
                return ((seed ushr 8) and 0xFFFFFF) / 16777216f
            }

            val isRooster = sp.breed == WorldPoultryFarmBuilder.ChickenBreed.ROOSTER
            val isChick = sp.breed == WorldPoultryFarmBuilder.ChickenBreed.CHICK
            val sc = when {
                isRooster -> 1.32f + nextF() * 0.08f
                isChick -> 0.56f + nextF() * 0.06f
                else -> 1.04f + nextF() * 0.10f
            }
            val maxSpd = when {
                isChick -> 1.25f + nextF() * 0.25f
                isRooster -> 1.08f + nextF() * 0.18f
                else -> 0.98f + nextF() * 0.22f
            }
            val tone = 0.96f + nextF() * 0.08f
            BirdState(
                breed = sp.breed,
                preferWest = sp.preferWest,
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
                walkBlend = if (sp.initState == STATE_WALKING) 0.75f else 0f,
                peckDip = when (sp.initState) {
                    STATE_PECKING -> 0.90f
                    STATE_DRINKING -> 0.72f
                    else -> 0f
                },
                wingFlap = if (sp.initState == STATE_FLAP_CROW) 0.85f else 0f,
                sitBlend = if (sp.initState == STATE_SITTING) 1.0f else 0f,
                headYaw = (nextF() - 0.5f) * 0.35f,
                headTargetYaw = 0f,
                tailPhase = nextF() * TWO_PI,
                peckBurstPhase = nextF() * TWO_PI,
                state = sp.initState,
                stateTimer = 2.4f + nextF() * 4.8f,
                lookTimer = 0.6f + nextF() * 1.4f,
                rng = seed,
                tintR = tone,
                tintG = tone * (0.985f + nextF() * 0.025f),
                tintB = tone * (0.980f + nextF() * 0.025f)
            )
        }
        for (st in birds) {
            if (st.state == STATE_WALKING) pickNewGoal(st)
        }
    }

    private fun randF(st: BirdState): Float {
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

    /** Returns true if (lx, lz) is inside the poultry yard and clear of cottage, 3 coops, shed, feeders, waterers & oaks. */
    private fun isPointClear(lx: Float, lz: Float, margin: Float): Boolean {
        if (lx < -14.6f + margin || lx > 14.6f - margin || lz < -11.6f + margin || lz > 11.6f - margin) return false

        // Interior divider fence along x = -1.4 (open chicken gate between z = +2.1 and z = +5.5!)
        if (abs(lx - (-1.4f)) < 0.45f + margin && (lz < 2.15f || lz > 5.45f)) return false

        // Poultry Keeper's Cottage + front egg-sorting veranda (-9.4, -6.8)
        if (lx in (-13.2f - margin)..(-5.6f + margin) && lz in (-9.6f - margin)..(-2.0f + margin)) return false
        // Covered Feed Shed (-1.2, -9.6)
        if (lx in (-3.2f - margin)..(0.8f + margin) && lz in (-11.2f - margin)..(-7.8f + margin)) return false
        // Grand Coop A (6.2, -7.6) + ramp
        if (lx in (3.4f - margin)..(9.5f + margin) && lz in (-9.6f - margin)..(-4.5f + margin)) return false
        // East Run Coop B (11.2, 1.2) + west-facing ramp
        if (lx in (8.2f - margin)..(13.2f + margin) && lz in (-1.2f - margin)..(3.6f + margin)) return false
        // Brooder Coop C (-11.4, 4.6) + east-facing ramp
        if (lx in (-13.2f - margin)..(-8.6f + margin) && lz in (2.5f - margin)..(6.8f + margin)) return false

        // Grain Feeder 1 (4.6, -1.4) & Grain Feeder 2 (7.4, 6.4)
        if (hypot(lx - 4.6f, lz - (-1.4f)) < 1.05f + margin) return false
        if (hypot(lx - 7.4f, lz - 6.4f) < 1.05f + margin) return false
        // Stone Water Fount 1 (2.0, 3.2) & Water Fount 2 (-5.4, 2.4)
        if (hypot(lx - 2.0f, lz - 3.2f) < 1.02f + margin) return false
        if (hypot(lx - (-5.4f), lz - 2.4f) < 1.02f + margin) return false
        // Wheelbarrow (-6.6, -0.6)
        if (hypot(lx - (-6.6f), lz - (-0.6f)) < 0.95f + margin) return false
        // Straw bales
        if (hypot(lx - 13.0f, lz - (-8.2f)) < 1.35f + margin) return false
        if (hypot(lx - 13.4f, lz - 9.8f) < 0.95f + margin) return false
        // 4 Botanical Shade Oak Trunks
        if (hypot(lx - 12.6f, lz - (-4.8f)) < 0.85f + margin) return false
        if (hypot(lx - 12.8f, lz - 8.6f) < 0.85f + margin) return false
        if (hypot(lx - 2.6f, lz - 9.8f) < 0.85f + margin) return false
        if (hypot(lx - (-13.4f), lz - (-1.4f)) < 0.85f + margin) return false

        return true
    }

    private fun pickNewGoal(st: BirdState) {
        val margin = 0.42f * st.scale
        // Chicks stay closely clustered around their mother hen!
        if (st.followIdx >= 0) {
            val mom = birds[st.followIdx]
            for (attempt in 0 until 12) {
                val ang = randF(st) * TWO_PI
                val rad = 0.65f + randF(st) * 1.15f
                val gx = mom.lx + cos(ang) * rad
                val gz = mom.lz + sin(ang) * rad
                if (isPointClear(gx, gz, margin)) {
                    st.goalLx = gx
                    st.goalLz = gz
                    return
                }
            }
            st.goalLx = mom.lx
            st.goalLz = mom.lz
            return
        }

        // Occasionally walk over to peck beside one of the golden grain feeders!
        if (randF(st) < 0.28f && !st.preferWest) {
            val useF1 = randF(st) < 0.55f
            val fx = if (useF1) 4.6f else 7.4f
            val fz = if (useF1) -1.4f else 6.4f
            val ang = randF(st) * TWO_PI
            val gx = fx + cos(ang) * 1.65f
            val gz = fz + sin(ang) * 1.65f
            if (isPointClear(gx, gz, margin)) {
                st.goalLx = gx
                st.goalLz = gz
                return
            }
        }

        // Occasionally visit one of the two stone water founts to drink!
        if (randF(st) < 0.16f) {
            val wx = if (st.preferWest) -5.4f else 2.0f
            val wz = if (st.preferWest) 2.4f else 3.2f
            val ang = randF(st) * TWO_PI
            val gx = wx + cos(ang) * 1.38f
            val gz = wz + sin(ang) * 1.38f
            if (isPointClear(gx, gz, margin)) {
                st.goalLx = gx
                st.goalLz = gz
                return
            }
        }

        // General sunlit meadow run / courtyard foraging wander
        val goWest = if (randF(st) < 0.78f) st.preferWest else !st.preferWest
        for (attempt in 0 until 20) {
            val gx = if (goWest) -13.6f + randF(st) * 11.4f else -0.4f + randF(st) * 14.2f
            val gz = -10.8f + randF(st) * 21.6f
            if (hypot(gx - st.lx, gz - st.lz) > 2.2f && isPointClear(gx, gz, margin)) {
                st.goalLx = gx
                st.goalLz = gz
                return
            }
        }
        st.goalLx = st.lx
        st.goalLz = st.lz
    }

    private fun chooseNextState(st: BirdState) {
        val r = randF(st)
        // Check if standing right beside either water fount -> sip water!
        val dW1 = hypot(st.lx - 2.0f, st.lz - 3.2f)
        val dW2 = hypot(st.lx - (-5.4f), st.lz - 2.4f)
        if ((dW1 < 1.85f || dW2 < 1.85f) && r < 0.58f) {
            st.state = STATE_DRINKING
            st.stateTimer = 2.6f + randF(st) * 3.0f
            return
        }

        val isRooster = st.breed == WorldPoultryFarmBuilder.ChickenBreed.ROOSTER
        val isChick = st.breed == WorldPoultryFarmBuilder.ChickenBreed.CHICK

        when {
            isRooster && r < 0.24f -> {
                st.state = STATE_FLAP_CROW
                st.stateTimer = 1.6f + randF(st) * 1.1f
            }
            !isChick && r < 0.14f -> {
                st.state = STATE_FLAP_CROW
                st.stateTimer = 1.0f + randF(st) * 0.7f
            }
            r < 0.54f -> {
                st.state = STATE_PECKING
                st.stateTimer = 2.5f + randF(st) * 3.8f
            }
            r < 0.84f -> {
                st.state = STATE_WALKING
                st.stateTimer = 3.2f + randF(st) * 5.0f
                pickNewGoal(st)
            }
            r < 0.94f && !isRooster -> {
                st.state = STATE_SITTING
                st.stateTimer = 4.5f + randF(st) * 6.5f
            }
            else -> {
                st.state = STATE_IDLE
                st.stateTimer = 1.4f + randF(st) * 2.2f
            }
        }
    }

    fun stepAndCull(rawDt: Float, frustum: WorldExpansionRenderer) {
        val dt = rawDt.coerceIn(0.001f, 0.05f)
        visCount = 0

        // Quick compound-level sphere cull so zero work happens when camera is far away!
        val centerY = WorldGeography.renderedTerrainY(ox, oz)
        if (!frustum.isSphereVisible(ox, centerY + 1.5f, oz, 28f)) return

        val smoothFast = 1f - exp(-9.0f * dt)
        val smoothMed = 1f - exp(-5.2f * dt)
        val smoothSlow = 1f - exp(-2.8f * dt)

        for (i in birds.indices) {
            val st = birds[i]
            val margin = 0.38f * st.scale
            st.stateTimer -= dt
            st.tailPhase = (st.tailPhase + dt * (2.6f + st.walkBlend * 3.8f)) % (TWO_PI * 16f)
            st.peckBurstPhase = (st.peckBurstPhase + dt * 9.5f) % (TWO_PI * 16f)

            // Crisp inquisitive avian head glances!
            st.lookTimer -= dt
            if (st.lookTimer <= 0f) {
                st.lookTimer = 0.55f + randF(st) * 1.45f
                st.headTargetYaw = when (st.state) {
                    STATE_WALKING -> (randF(st) - 0.5f) * 0.36f
                    STATE_PECKING -> (randF(st) - 0.5f) * 0.48f
                    STATE_DRINKING -> 0f
                    else -> (randF(st) - 0.5f) * 0.95f
                }
            }
            st.headYaw += (st.headTargetYaw - st.headYaw) * smoothFast

            // Mother-hen following override for baby golden chicks!
            if (st.followIdx >= 0) {
                val mom = birds[st.followIdx]
                val distMom = hypot(mom.lx - st.lx, mom.lz - st.lz)
                if (distMom > 2.35f) {
                    st.state = STATE_WALKING
                    st.stateTimer = 2.4f
                    val ang = atan2(st.lz - mom.lz, st.lx - mom.lx)
                    val tx = mom.lx + cos(ang) * 0.85f
                    val tz = mom.lz + sin(ang) * 0.85f
                    if (isPointClear(tx, tz, margin)) {
                        st.goalLx = tx; st.goalLz = tz
                    } else {
                        st.goalLx = mom.lx; st.goalLz = mom.lz
                    }
                } else if (mom.state == STATE_SITTING && distMom < 1.6f && st.stateTimer < 0.5f) {
                    st.state = STATE_SITTING
                    st.stateTimer = 3.5f
                }
            }

            if (st.stateTimer <= 0f) {
                chooseNextState(st)
            }

            var targetSpeed = 0f
            var targetPeck = 0f
            var targetFlap = 0f
            var targetSit = 0f

            when (st.state) {
                STATE_WALKING -> {
                    // Navigate smoothly through the central run archway (x = -1.4, z = 3.8) if crossing halves!
                    var steerX = st.goalLx
                    var steerZ = st.goalLz
                    if ((st.lx < -1.8f && st.goalLx > -1.0f) || (st.lx > -1.0f && st.goalLx < -1.8f)) {
                        if (st.lz < 2.3f || st.lz > 5.3f) {
                            steerX = -1.4f
                            steerZ = 3.8f
                        }
                    }

                    val dx = steerX - st.lx
                    val dz = steerZ - st.lz
                    val dist = hypot(dx, dz)
                    if (dist < 0.42f && steerX == st.goalLx && steerZ == st.goalLz) {
                        chooseNextState(st)
                    } else {
                        var desiredYaw = atan2(dx, dz)
                        // Gentle personal-space separation between birds
                        var repX = 0f; var repZ = 0f
                        for (j in birds.indices) {
                            if (i == j) continue
                            val o = birds[j]
                            val sx = st.lx - o.lx; val sz = st.lz - o.lz
                            val d = hypot(sx, sz)
                            val minSep = (st.scale + o.scale) * 0.48f
                            if (d > 0.001f && d < minSep) {
                                val push = (minSep - d) / minSep
                                repX += (sx / d) * push
                                repZ += (sz / d) * push
                            }
                        }
                        if (abs(repX) > 0.01f || abs(repZ) > 0.01f) {
                            desiredYaw = atan2(dx / dist.coerceAtLeast(0.1f) + repX * 1.4f, dz / dist.coerceAtLeast(0.1f) + repZ * 1.4f)
                        }

                        val err = wrapAngle(desiredYaw - st.heading)
                        val maxTurn = 4.6f * dt
                        st.heading = wrapAngle(st.heading + err.coerceIn(-maxTurn, maxTurn))
                        val align = cos(err).coerceIn(0.25f, 1.0f)
                        targetSpeed = st.maxSpeed * align * (dist / 1.0f).coerceIn(0.45f, 1.0f)
                    }
                }
                STATE_PECKING -> {
                    // Energetic rapid triple-peck & micro-pause rhythm!
                    val burst = sin(st.peckBurstPhase * 0.42f)
                    val tap = (0.5f + 0.5f * sin(st.peckBurstPhase * 2.1f))
                    targetPeck = if (burst > -0.15f) 0.58f + tap * 0.42f else 0.14f
                }
                STATE_DRINKING -> {
                    val dW1 = hypot(st.lx - 2.0f, st.lz - 3.2f)
                    val dW2 = hypot(st.lx - (-5.4f), st.lz - 2.4f)
                    val wx = if (dW1 < dW2) 2.0f else -5.4f
                    val wz = if (dW1 < dW2) 3.2f else 2.4f
                    val desiredYaw = atan2(wx - st.lx, wz - st.lz)
                    val err = wrapAngle(desiredYaw - st.heading)
                    st.heading = wrapAngle(st.heading + err.coerceIn(-3.5f * dt, 3.5f * dt))
                    // Dip beak into stone water basin, then tip head up to swallow!
                    val sipCycle = sin(st.peckBurstPhase * 0.35f)
                    targetPeck = if (sipCycle > -0.1f) 0.72f else -0.18f
                }
                STATE_FLAP_CROW -> {
                    targetFlap = 1.0f
                    // Rooster lifts chest & head proudly skyward while flapping & crowing!
                    targetPeck = if (st.breed == WorldPoultryFarmBuilder.ChickenBreed.ROOSTER) -0.32f else -0.08f
                }
                STATE_SITTING -> {
                    targetSit = 1.0f
                }
                STATE_IDLE -> {
                    targetPeck = 0f
                }
            }

            st.curSpeed += (targetSpeed - st.curSpeed) * smoothFast
            if (st.curSpeed > 0.02f) {
                val nx = st.lx + sin(st.heading) * st.curSpeed * dt
                val nz = st.lz + cos(st.heading) * st.curSpeed * dt
                if (isPointClear(nx, nz, margin)) {
                    st.lx = nx
                    st.lz = nz
                } else {
                    st.curSpeed = 0f
                    pickNewGoal(st)
                }
                // Distance-integrated brisk 2-legged stride cycle (zero foot sliding!)
                val strideFreq = (11.5f / st.scale.coerceAtLeast(0.55f))
                st.gaitPhase = (st.gaitPhase + st.curSpeed * strideFreq * dt) % (TWO_PI * 16f)
            }

            val targetWalk = (st.curSpeed / st.maxSpeed.coerceAtLeast(0.2f)).coerceIn(0f, 1f)
            st.walkBlend += (targetWalk - st.walkBlend) * smoothFast
            st.peckDip += (targetPeck - st.peckDip) * smoothFast
            st.wingFlap += (targetFlap - st.wingFlap) * smoothMed
            st.sitBlend += (targetSit - st.sitBlend) * smoothSlow

            val ls = WorldGeography.OUTER_LANDMARK_SCALE
            val wx = ox + st.lx * ls
            val wz = oz + st.lz * ls
            val wy = WorldPoultryFarmBuilder.chickenGroundY(wx, wz)
            val effScale = st.scale * ls

            if (visCount < MAX_BIRDS && frustum.isSphereVisible(wx, wy + 0.45f * effScale, wz, 1.2f * effScale)) {
                val k = visCount++
                visBreedOrd[k] = st.breed.ordinal
                visX[k] = wx
                visY[k] = wy
                visZ[k] = wz
                // Note: MAIN_VS transforms local +Z via (lp.x * c + lp.z * s, -lp.x * s + lp.z * c)
                // so heading = atan2(dx, dz) maps cleanly to (cos(heading), sin(heading))!
                visCos[k] = cos(st.heading)
                visSin[k] = sin(st.heading)
                visScale[k] = effScale
                visGait[k] = st.gaitPhase
                visWalk[k] = st.walkBlend
                visPeck[k] = st.peckDip
                visHeadYaw[k] = st.headYaw
                visWingFlap[k] = st.wingFlap
                visSit[k] = st.sitBlend
                visTailPhase[k] = st.tailPhase
                visTintR[k] = st.tintR
                visTintG[k] = st.tintG
                visTintB[k] = st.tintB
            }
        }
    }
}
