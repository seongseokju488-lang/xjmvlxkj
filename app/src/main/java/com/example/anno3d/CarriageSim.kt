package com.example.anno3d

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/**
 * Zero-allocation articulated horse-drawn carriage traffic & biomechanics simulator.
 *
 * Simulates 9 European Anno 1800 stagecoaches, covered merchant wagons, and heavy open-bed
 * cargo freight wagons patrolling unobstructed village road loops with:
 * - Smoothly filleted circular-Bezier intersection curves (zero 90-degree snaps)
 * - True articulated tractor-trailer hitch kinematics (horse leads into turns, carriage tracks behind)
 * - Exact no-slip front/rear spoked wheel rotation & front Ackerman wheel steering
 * - Leaf-spring suspension bounce, braking pitch, corner roll, and carriage-to-carriage yielding
 * - Distance-integrated equine diagonal trot gait, stride-synced head nod, tail swish & market stops
 */
class CarriageSim {

    private class RoadLoop(
        val xs: FloatArray,
        val zs: FloatArray,
        val cumDist: FloatArray,
        val totalLen: Float
    ) {
        /** Evaluates smooth position and heading along the closed loop at distance s, writing into out[0..2] = (x, z, heading). */
        fun sample(rawS: Float, out: FloatArray) {
            var s = rawS % totalLen
            if (s < 0f) s += totalLen
            // Binary search for segment containing s
            var lo = 0
            var hi = cumDist.size - 2
            while (lo < hi) {
                val mid = (lo + hi) ushr 1
                if (cumDist[mid + 1] < s) lo = mid + 1 else hi = mid
            }
            val segStart = cumDist[lo]
            val segEnd = cumDist[lo + 1]
            val segLen = max(1e-4f, segEnd - segStart)
            val t = ((s - segStart) / segLen).coerceIn(0f, 1f)
            val x0 = xs[lo]; val z0 = zs[lo]
            val x1 = xs[lo + 1]; val z1 = zs[lo + 1]
            out[0] = x0 + (x1 - x0) * t
            out[1] = z0 + (z1 - z0) * t
            out[2] = atan2(x1 - x0, z1 - z0)
        }
    }

    private class CarriageState(
        val type: CarriageType,
        val loop: RoadLoop,
        val liveryR: Float, val liveryG: Float, val liveryB: Float,
        val horseR: Float, val horseG: Float, val horseB: Float,
        val cruiseSpeed: Float,
        var s: Float,
        var curSpeed: Float,
        var horseX: Float,
        var horseZ: Float,
        var horseYaw: Float,
        var carriageX: Float,
        var carriageZ: Float,
        var carriageYaw: Float,
        var carriageAngVel: Float,
        var frontWheelAngle: Float,
        var rearWheelAngle: Float,
        var frontSteerYaw: Float,
        var horseGaitPhase: Float,
        var horseTrotBlend: Float,
        var breathPhase: Float,
        var tailPhase: Float,
        var headYaw: Float,
        var suspPhase: Float,
        var suspPitch: Float,
        var suspRoll: Float,
        var stopTimer: Float,
        var stopCooldown: Float,
        var waitBlend: Float,
        var rng: Int
    )

    private var states: Array<CarriageState> = emptyArray()
    private val sampleBufA = FloatArray(3)
    private val sampleBufB = FloatArray(3)

    // Pre-allocated visible render arrays (zero per-frame allocations)
    var visCount = 0
        private set
    val visType = Array(MAX_CARRIAGES) { CarriageType.STAGECOACH }
    val visLiveryR = FloatArray(MAX_CARRIAGES)
    val visLiveryG = FloatArray(MAX_CARRIAGES)
    val visLiveryB = FloatArray(MAX_CARRIAGES)
    val visHorseR = FloatArray(MAX_CARRIAGES)
    val visHorseG = FloatArray(MAX_CARRIAGES)
    val visHorseB = FloatArray(MAX_CARRIAGES)

    val visCarriageX = FloatArray(MAX_CARRIAGES)
    val visCarriageZ = FloatArray(MAX_CARRIAGES)
    val visCarriageCos = FloatArray(MAX_CARRIAGES)
    val visCarriageSin = FloatArray(MAX_CARRIAGES)
    val visFrontWheelAng = FloatArray(MAX_CARRIAGES)
    val visRearWheelAng = FloatArray(MAX_CARRIAGES)
    val visFrontSteer = FloatArray(MAX_CARRIAGES)
    val visSuspHeave = FloatArray(MAX_CARRIAGES)
    val visSuspPitch = FloatArray(MAX_CARRIAGES)
    val visSuspRoll = FloatArray(MAX_CARRIAGES)
    val visCoachHeadYaw = FloatArray(MAX_CARRIAGES)

    val visHorseX = FloatArray(MAX_CARRIAGES)
    val visHorseZ = FloatArray(MAX_CARRIAGES)
    val visHorseCos = FloatArray(MAX_CARRIAGES)
    val visHorseSin = FloatArray(MAX_CARRIAGES)
    val visHorseGait = FloatArray(MAX_CARRIAGES)
    val visHorseTrot = FloatArray(MAX_CARRIAGES)
    val visHorseBreath = FloatArray(MAX_CARRIAGES)
    val visHorseHeadYaw = FloatArray(MAX_CARRIAGES)
    val visHorseTail = FloatArray(MAX_CARRIAGES)
    val visHorseNod = FloatArray(MAX_CARRIAGES)
    val visHorseWait = FloatArray(MAX_CARRIAGES)

    fun init() {
        // 6 verified unobstructed village road loops (clearing all buildings, plazas, pastures & parked carts)
        val loop1 = buildFilletedLoop(
            floatArrayOf(-9.0f, 37.0f, 37.0f, -9.0f),
            floatArrayOf(11.55f, 11.55f, -15.0f, -15.0f),
            cornerR = 1.55f
        )
        val loop2 = buildFilletedLoop(
            floatArrayOf(37.0f, -24.0f, -24.0f, 37.0f),
            floatArrayOf(-2.0f, -2.0f, -28.0f, -28.0f),
            cornerR = 1.55f
        )
        val loop3 = buildFilletedLoop(
            floatArrayOf(-24.0f, 53.0f, 53.0f, -24.0f),
            floatArrayOf(11.55f, 11.55f, -41.0f, -41.0f),
            cornerR = 1.60f
        )
        val loop4 = buildFilletedLoop(
            floatArrayOf(21.0f, 21.0f, 53.0f, 53.0f),
            floatArrayOf(11.55f, 41.0f, 41.0f, 11.55f),
            cornerR = 1.55f
        )
        val loop5 = buildFilletedLoop(
            floatArrayOf(-9.0f, -9.0f, 21.0f, 21.0f, 6.0f, 6.0f),
            floatArrayOf(-2.0f, -28.0f, -28.0f, -15.0f, -15.0f, -2.0f),
            cornerR = 1.50f
        )
        val loop6 = buildFilletedLoop(
            floatArrayOf(37.0f, 53.0f, 53.0f, 21.0f, 21.0f, 37.0f),
            floatArrayOf(-2.0f, -2.0f, 26.0f, 26.0f, 11.55f, 11.55f),
            cornerR = 1.55f
        )

        fun lin(c: Float) = c.pow(2.2f)

        fun makeCarriage(
            idx: Int,
            type: CarriageType,
            loop: RoadLoop,
            startFrac: Float,
            cruiseSpeed: Float,
            lr: Float, lg: Float, lb: Float,
            hr: Float, hg: Float, hb: Float
        ): CarriageState {
            val s0 = loop.totalLen * startFrac
            val buf = FloatArray(3)
            loop.sample(s0, buf)
            val hx = buf[0]; val hz = buf[1]; val hyaw = buf[2]
            val hitchTotal = abs(CarriageMeshBuilder.HORSE_HITCH_Z) + CarriageMeshBuilder.CARRIAGE_HITCH_Z
            val cx = hx - sin(hyaw) * hitchTotal
            val cz = hz - cos(hyaw) * hitchTotal
            return CarriageState(
                type = type,
                loop = loop,
                liveryR = lin(lr), liveryG = lin(lg), liveryB = lin(lb),
                horseR = lin(hr), horseG = lin(hg), horseB = lin(hb),
                cruiseSpeed = cruiseSpeed,
                s = s0,
                curSpeed = cruiseSpeed * 0.85f,
                horseX = hx,
                horseZ = hz,
                horseYaw = hyaw,
                carriageX = cx,
                carriageZ = cz,
                carriageYaw = hyaw,
                carriageAngVel = 0f,
                frontWheelAngle = idx * 1.1f,
                rearWheelAngle = idx * 0.8f,
                frontSteerYaw = 0f,
                horseGaitPhase = idx * 1.37f,
                horseTrotBlend = 0.85f,
                breathPhase = idx * 1.05f,
                tailPhase = idx * 1.9f,
                headYaw = 0f,
                suspPhase = idx * 0.7f,
                suspPitch = 0f,
                suspRoll = 0f,
                stopTimer = 0f,
                stopCooldown = 14f + idx * 9f,
                waitBlend = 0f,
                rng = (0x61C88647 xor (idx * 7919 + 1337))
            )
        }

        states = arrayOf(
            // 0: Royal Navy Stagecoach cruising right past Market Plaza along Central Boulevard
            makeCarriage(0, CarriageType.STAGECOACH, loop1, startFrac = 0.06f, cruiseSpeed = 2.55f, lr = 0.24f, lg = 0.36f, lb = 0.56f, hr = 0.52f, hg = 0.28f, hb = 0.16f),
            // 1: Deep Burgundy Noble Coach on Town Center Avenue
            makeCarriage(1, CarriageType.STAGECOACH, loop2, startFrac = 0.18f, cruiseSpeed = 2.45f, lr = 0.58f, lg = 0.20f, lb = 0.22f, hr = 0.80f, hg = 0.78f, hb = 0.74f),
            // 2: Unbleached Linen Covered Merchant Wagon on Grand Village Ring
            makeCarriage(2, CarriageType.COVERED_WAGON, loop3, startFrac = 0.08f, cruiseSpeed = 2.15f, lr = 0.94f, lg = 0.89f, lb = 0.79f, hr = 0.38f, hg = 0.22f, hb = 0.14f),
            // 3: Olive-Sage Covered Shepherd Supply Wagon patrolling the 6 Sheep Pastures
            makeCarriage(3, CarriageType.COVERED_WAGON, loop4, startFrac = 0.12f, cruiseSpeed = 2.08f, lr = 0.74f, lg = 0.80f, lb = 0.64f, hr = 0.68f, hg = 0.46f, hb = 0.26f),
            // 4: Royal Mail Ochre Stagecoach weaving through Urban Quarter & Festival Park
            makeCarriage(4, CarriageType.STAGECOACH, loop5, startFrac = 0.52f, cruiseSpeed = 2.68f, lr = 0.78f, lg = 0.56f, lb = 0.25f, hr = 0.26f, hg = 0.24f, hb = 0.24f),
            // 5: Warm Terracotta-Canvas Farm Supply Wagon linking Eastern Cottages & Pastures
            makeCarriage(5, CarriageType.COVERED_WAGON, loop6, startFrac = 0.46f, cruiseSpeed = 2.22f, lr = 0.88f, lg = 0.72f, lb = 0.58f, hr = 0.56f, hg = 0.31f, hb = 0.17f),
            // 6: Golden Burlap Grain-Sack & Wine-Cask Freight Cargo Wagon on Central Boulevard
            makeCarriage(6, CarriageType.CARGO_WAGON, loop1, startFrac = 0.54f, cruiseSpeed = 2.02f, lr = 0.90f, lg = 0.80f, lb = 0.56f, hr = 0.48f, hg = 0.27f, hb = 0.15f),
            // 7: Royal Indigo Cloth-Bale & Timber Freight Cargo Wagon on Grand Village Ring
            makeCarriage(7, CarriageType.CARGO_WAGON, loop3, startFrac = 0.56f, cruiseSpeed = 1.98f, lr = 0.30f, lg = 0.44f, lb = 0.68f, hr = 0.74f, hg = 0.72f, hb = 0.68f),
            // 8: Warm Terracotta Spice-Sack & Crate Freight Cargo Wagon on Town Center Avenue
            makeCarriage(8, CarriageType.CARGO_WAGON, loop2, startFrac = 0.68f, cruiseSpeed = 2.06f, lr = 0.80f, lg = 0.42f, lb = 0.26f, hr = 0.30f, hg = 0.20f, hb = 0.14f)
        )
    }

    fun stepAndCull(dt: Float, worldExpansion: WorldExpansionRenderer) {
        var vc = 0
        val n = states.size
        val horseHitchLen = abs(CarriageMeshBuilder.HORSE_HITCH_Z)
        val carriageHitchLen = CarriageMeshBuilder.CARRIAGE_HITCH_Z

        for (i in 0 until n) {
            val st = states[i]
            st.breathPhase += 1.95f * dt
            if (st.breathPhase > TWO_PI) st.breathPhase -= TWO_PI
            st.tailPhase += (2.4f + st.horseTrotBlend * 2.2f) * dt
            if (st.tailPhase > TWO_PI) st.tailPhase -= TWO_PI

            // Sample look-ahead curve to modulate speed cleanly before corners
            st.loop.sample(st.s, sampleBufA)
            st.loop.sample(st.s + 2.3f, sampleBufB)
            val cornerTurn = abs(wrapAngle(sampleBufB[2] - sampleBufA[2]))
            val cornerFactor = (1f - cornerTurn * 0.42f).coerceIn(0.52f, 1f)

            // Occasional organic brief stop near Market Plaza / Town Center crossroads
            if (st.stopTimer > 0f) {
                st.stopTimer -= dt
            } else {
                st.stopCooldown -= dt
                val nearMarketStop = (st.horseX > -10f && st.horseX < 8f && st.horseZ > -4f && st.horseZ < 13f && cornerTurn < 0.12f)
                if (st.stopCooldown <= 0f && nearMarketStop) {
                    st.stopTimer = 3.2f + nextFloat(st) * 2.4f
                    st.stopCooldown = 48f + nextFloat(st) * 32f
                }
            }

            // Carriage-to-carriage forward traffic yielding (prevents collisions at shared intersections)
            var yieldFactor = 1f
            val fwdX = sin(st.horseYaw)
            val fwdZ = cos(st.horseYaw)
            for (j in 0 until n) {
                if (j == i) continue
                val o = states[j]
                // Check distance to both the other horse and the other carriage body
                val dxH = o.horseX - st.horseX; val dzH = o.horseZ - st.horseZ
                val dxC = o.carriageX - st.horseX; val dzC = o.carriageZ - st.horseZ
                val dH = hypot(dxH, dzH)
                val dC = hypot(dxC, dzC)
                val useH = dH < dC
                val dx = if (useH) dxH else dxC
                val dz = if (useH) dzH else dzC
                val dist = if (useH) dH else dC
                if (dist < 4.6f && dist > 0.05f) {
                    val along = dx * fwdX + dz * fwdZ
                    val across = abs(-dx * fwdZ + dz * fwdX)
                    if (along > 0.25f && across < 1.55f) {
                        // Prioritize lower-index carriage slightly if deadlocked at exact crossroad
                        val allowYield = (i > j) || (along > 0.7f)
                        if (allowYield) {
                            val yf = ((dist - 1.95f) / 2.65f).coerceIn(0f, 1f)
                            if (yf < yieldFactor) yieldFactor = yf
                        }
                    }
                }
            }

            val desiredSpeed = if (st.stopTimer > 0f) 0f else st.cruiseSpeed * cornerFactor * yieldFactor
            val prevSpeed = st.curSpeed
            val accelRate = if (desiredSpeed > st.curSpeed) 1.65f else 2.85f
            st.curSpeed += (desiredSpeed - st.curSpeed) * (1f - exp(-accelRate * dt))
            val accel = ((st.curSpeed - prevSpeed) / max(0.004f, dt)).coerceIn(-3.0f, 3.0f)

            val ds = st.curSpeed * dt
            if (ds > 0.0001f) {
                st.s = (st.s + ds) % st.loop.totalLen
                st.loop.sample(st.s, sampleBufA)
                st.horseX = sampleBufA[0]
                st.horseZ = sampleBufA[1]
                val yawErr = wrapAngle(sampleBufA[2] - st.horseYaw)
                st.horseYaw = wrapAngle(st.horseYaw + yawErr * (1f - exp(-6.8f * dt)))

                // Exact articulated hitch-pin kinematics:
                // Horse shafts meet the carriage bolster at pivot = horsePos - horseFwd * 0.88
                val pivX = st.horseX - sin(st.horseYaw) * horseHitchLen
                val pivZ = st.horseZ - cos(st.horseYaw) * horseHitchLen

                val prevCx = st.carriageX
                val prevCz = st.carriageZ
                val prevCyaw = st.carriageYaw
                val newCyaw = atan2(pivX - prevCx, pivZ - prevCz)
                val dCyaw = wrapAngle(newCyaw - prevCyaw)
                st.carriageYaw = newCyaw
                st.carriageX = pivX - sin(newCyaw) * carriageHitchLen
                st.carriageZ = pivZ - cos(newCyaw) * carriageHitchLen

                val instAngVel = (dCyaw / max(0.004f, dt)).coerceIn(-2.5f, 2.5f)
                st.carriageAngVel += (instAngVel - st.carriageAngVel) * (1f - exp(-6.0f * dt))

                val cDisp = hypot(st.carriageX - prevCx, st.carriageZ - prevCz)
                // Exact no-slip front & rear spoked wheel rotation
                st.frontWheelAngle = (st.frontWheelAngle + cDisp / CarriageMeshBuilder.FRONT_WHEEL_R) % TWO_PI
                st.rearWheelAngle = (st.rearWheelAngle + cDisp / CarriageMeshBuilder.REAR_WHEEL_R) % TWO_PI
                st.suspPhase = (st.suspPhase + cDisp * 5.2f) % TWO_PI
            } else {
                st.carriageAngVel *= exp(-5.5f * dt)
            }

            // Smooth front-wheel Ackerman steering angle from hitch articulation
            val targetSteer = wrapAngle(st.horseYaw - st.carriageYaw).coerceIn(-0.56f, 0.56f)
            st.frontSteerYaw += (targetSteer - st.frontSteerYaw) * (1f - exp(-9.5f * dt))

            // Distance-integrated equine diagonal trot phase (zero hoof skating!)
            st.horseGaitPhase = (st.horseGaitPhase + st.curSpeed * 5.65f * dt) % TWO_PI
            val targetTrot = (st.curSpeed / 1.15f).coerceIn(0f, 1f)
            st.horseTrotBlend += (targetTrot - st.horseTrotBlend) * (1f - exp(-5.5f * dt))

            val targetWait = if (st.curSpeed < 0.15f) 1f else 0f
            st.waitBlend += (targetWait - st.waitBlend) * (1f - exp(-2.2f * dt))

            // Natural horse gaze leading into turns + gentle idle glances while waiting
            val targetHeadYaw = if (st.curSpeed > 0.25f) {
                (wrapAngle(sampleBufB[2] - st.horseYaw) * 0.52f).coerceIn(-0.42f, 0.42f)
            } else {
                sin(st.breathPhase * 0.45f) * 0.20f
            }
            st.headYaw += (targetHeadYaw - st.headYaw) * (1f - exp(-4.2f * dt))

            // Leaf-spring suspension pitch (braking/acceleration + cobble ripple) & corner roll
            val targetPitch = (-accel * 0.016f + sin(st.suspPhase * 1.5f) * 0.012f * st.horseTrotBlend).coerceIn(-0.06f, 0.06f)
            val targetRoll = (-st.carriageAngVel * 0.055f + cos(st.suspPhase) * 0.014f * st.horseTrotBlend).coerceIn(-0.08f, 0.08f)
            st.suspPitch += (targetPitch - st.suspPitch) * (1f - exp(-7.5f * dt))
            st.suspRoll += (targetRoll - st.suspRoll) * (1f - exp(-7.5f * dt))

            // Frustum cull the combined horse + carriage bounding sphere
            val midX = (st.horseX + st.carriageX) * 0.5f
            val midZ = (st.horseZ + st.carriageZ) * 0.5f
            if (worldExpansion.isSphereVisible(midX, 0.85f, midZ, 2.4f) && vc < MAX_CARRIAGES) {
                visType[vc] = st.type
                visLiveryR[vc] = st.liveryR; visLiveryG[vc] = st.liveryG; visLiveryB[vc] = st.liveryB
                visHorseR[vc] = st.horseR; visHorseG[vc] = st.horseG; visHorseB[vc] = st.horseB

                visCarriageX[vc] = st.carriageX
                visCarriageZ[vc] = st.carriageZ
                visCarriageCos[vc] = cos(st.carriageYaw)
                visCarriageSin[vc] = sin(st.carriageYaw)
                visFrontWheelAng[vc] = st.frontWheelAngle
                visRearWheelAng[vc] = st.rearWheelAngle
                visFrontSteer[vc] = st.frontSteerYaw
                visSuspHeave[vc] = (sin(st.suspPhase * 2f) * 0.013f + sin(st.suspPhase * 3.1f) * 0.005f) * st.horseTrotBlend
                visSuspPitch[vc] = st.suspPitch
                visSuspRoll[vc] = st.suspRoll
                visCoachHeadYaw[vc] = (targetSteer * 0.65f).coerceIn(-0.42f, 0.42f)

                visHorseX[vc] = st.horseX
                visHorseZ[vc] = st.horseZ
                visHorseCos[vc] = cos(st.horseYaw)
                visHorseSin[vc] = sin(st.horseYaw)
                visHorseGait[vc] = st.horseGaitPhase
                visHorseTrot[vc] = st.horseTrotBlend
                visHorseBreath[vc] = st.breathPhase
                visHorseHeadYaw[vc] = st.headYaw
                visHorseTail[vc] = st.tailPhase
                visHorseNod[vc] = sin(st.horseGaitPhase * 2f + 0.55f) * 0.095f * st.horseTrotBlend +
                    sin(st.breathPhase * 0.7f) * 0.035f * st.waitBlend + st.waitBlend * 0.08f
                visHorseWait[vc] = st.waitBlend
                vc++
            }
        }
        visCount = vc
    }

    /** Builds a smoothly filleted closed road polyline with quadratic Bezier arcs at every corner. */
    private fun buildFilletedLoop(wx: FloatArray, wz: FloatArray, cornerR: Float): RoadLoop {
        val n = wx.size
        val ptsX = ArrayList<Float>(n * 10)
        val ptsZ = ArrayList<Float>(n * 10)
        val arcSteps = 7

        for (i in 0 until n) {
            val prev = (i - 1 + n) % n
            val next = (i + 1) % n
            val ax = wx[prev]; val az = wz[prev]
            val bx = wx[i]; val bz = wz[i]
            val cx = wx[next]; val cz = wz[next]

            val inDx = bx - ax; val inDz = bz - az
            val outDx = cx - bx; val outDz = cz - bz
            val inLen = max(0.01f, hypot(inDx, inDz))
            val outLen = max(0.01f, hypot(outDx, outDz))
            val r = min(cornerR, min(inLen, outLen) * 0.34f)

            val pInX = bx - (inDx / inLen) * r
            val pInZ = bz - (inDz / inLen) * r
            val pOutX = bx + (outDx / outLen) * r
            val pOutZ = bz + (outDz / outLen) * r

            for (k in 0..arcSteps) {
                val t = k.toFloat() / arcSteps
                val omt = 1f - t
                val px = omt * omt * pInX + 2f * omt * t * bx + t * t * pOutX
                val pz = omt * omt * pInZ + 2f * omt * t * bz + t * t * pOutZ
                ptsX.add(px)
                ptsZ.add(pz)
            }
        }
        // Close the loop seamlessly back to point 0
        ptsX.add(ptsX[0])
        ptsZ.add(ptsZ[0])

        val m = ptsX.size
        val xs = FloatArray(m)
        val zs = FloatArray(m)
        val cum = FloatArray(m)
        var acc = 0f
        for (i in 0 until m) {
            xs[i] = ptsX[i]
            zs[i] = ptsZ[i]
            if (i > 0) {
                acc += hypot(xs[i] - xs[i - 1], zs[i] - zs[i - 1])
            }
            cum[i] = acc
        }
        return RoadLoop(xs, zs, cum, max(1f, acc))
    }

    private fun nextFloat(st: CarriageState): Float {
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

    companion object {
        private const val MAX_CARRIAGES = 12
        private const val PI_F = PI.toFloat()
        private const val TWO_PI = (PI * 2.0).toFloat()
    }
}
