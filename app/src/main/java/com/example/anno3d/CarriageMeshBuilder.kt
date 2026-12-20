package com.example.anno3d

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Reusable unit VBO meshes for moving Anno 1800 horse-drawn carriages.
 * Reuses existing locked village PBR materials (TIMBER_DARK, TIMBER_BARN, CANVAS_COLOR)
 * for zero extra texture RAM overhead and seamless visual harmony with the village.
 */
data class CarriageUnitMeshes(
    val wheelsMesh: FloatArray,
    val coachWoodMesh: FloatArray,
    val coachLiveryMesh: FloatArray,
    val coachTrimMesh: FloatArray,
    val wagonWoodMesh: FloatArray,
    val wagonCanvasMesh: FloatArray,
    val wagonTrimMesh: FloatArray,
    val horseCoatMesh: FloatArray,
    val horseTackMesh: FloatArray
)

/**
 * Ultra-detailed 19th-century European stagecoach, covered merchant wagon, spoked wheels,
 * seated coachman, and anatomical draft horse unit mesh builder.
 *
 * Coordinate convention:
 * - Local +Z = forward travel direction, +Y = up, ground contact at y = 0.0
 * - Scaled 1:1 with the existing village villagers (~0.86 tall), carts (~1.15x1.98), and roads (2.4-2.7 wide).
 */
object CarriageMeshBuilder {
    private const val TWO_PI = (PI * 2.0).toFloat()

    // Wheel & hitch geometry constants shared with CarriageSim and GPU vertex shader
    const val FRONT_WHEEL_R = 0.26f
    const val REAR_WHEEL_R = 0.35f
    const val FRONT_WHEEL_Z = 0.58f
    const val REAR_WHEEL_Z = -0.58f
    const val WHEEL_TRACK_X = 0.54f
    const val CARRIAGE_HITCH_Z = 0.78f
    const val HORSE_HITCH_Z = -0.88f

    fun buildAll(): CarriageUnitMeshes = CarriageUnitMeshes(
        wheelsMesh = buildSpokedWheelsMesh(),
        coachWoodMesh = buildStagecoachWoodMesh(),
        coachLiveryMesh = buildStagecoachLiveryMesh(),
        coachTrimMesh = buildStagecoachTrimMesh(),
        wagonWoodMesh = buildCoveredWagonWoodMesh(),
        wagonCanvasMesh = buildCoveredWagonCanvasMesh(),
        wagonTrimMesh = buildCoveredWagonTrimMesh(),
        horseCoatMesh = buildDraftHorseCoatMesh(),
        horseTackMesh = buildDraftHorseTackMesh()
    )

    private fun lin(c: Float): Float = c.coerceIn(0f, 1.8f).pow(2.2f)

    private fun pushTri(
        list: FloatList,
        ax: Float, ay: Float, az: Float, au: Float, av: Float,
        bx: Float, by: Float, bz: Float, bu: Float, bv: Float,
        cx: Float, cy: Float, cz: Float, cu: Float, cv: Float,
        lr: Float, lg: Float, lb: Float,
        sa: Float = 1f, sb: Float = 1f, sc: Float = 1f
    ) {
        val ux = bx - ax; val uy = by - ay; val uz = bz - az
        val vx = cx - ax; val vy = cy - ay; val vz = cz - az
        var nx = uy * vz - uz * vy
        var ny = uz * vx - ux * vz
        var nz = ux * vy - uy * vx
        val len = sqrt(nx * nx + ny * ny + nz * nz)
        if (len > 1e-6f) {
            nx /= len; ny /= len; nz /= len
        } else {
            ny = 1f
        }
        list.pushVertex(ax, ay, az, nx, ny, nz, au, av, lr * sa, lg * sa, lb * sa)
        list.pushVertex(bx, by, bz, nx, ny, nz, bu, bv, lr * sb, lg * sb, lb * sb)
        list.pushVertex(cx, cy, cz, nx, ny, nz, cu, cv, lr * sc, lg * sc, lb * sc)
    }

    private fun addBox(
        list: FloatList,
        cx: Float, cy: Float, cz: Float,
        w: Float, h: Float, d: Float,
        r: Float = 1f, g: Float = 1f, b: Float = 1f,
        uScale: Float = 1f, vScale: Float = 1f,
        botAO: Float = 0.78f, topAO: Float = 1.02f,
        includeBottom: Boolean = true
    ) {
        val lr = lin(r); val lg = lin(g); val lb = lin(b)
        val x0 = cx - w * 0.5f; val x1 = cx + w * 0.5f
        val y0 = cy - h * 0.5f; val y1 = cy + h * 0.5f
        val z0 = cz - d * 0.5f; val z1 = cz + d * 0.5f

        // +Z front
        pushTri(list, x0, y0, z1, 0f, vScale, x1, y0, z1, uScale, vScale, x1, y1, z1, uScale, 0f, lr, lg, lb, botAO, botAO, topAO)
        pushTri(list, x0, y0, z1, 0f, vScale, x1, y1, z1, uScale, 0f, x0, y1, z1, 0f, 0f, lr, lg, lb, botAO, topAO, topAO)
        // -Z back
        pushTri(list, x1, y0, z0, 0f, vScale, x0, y0, z0, uScale, vScale, x0, y1, z0, uScale, 0f, lr, lg, lb, botAO, botAO, topAO)
        pushTri(list, x1, y0, z0, 0f, vScale, x0, y1, z0, uScale, 0f, x1, y1, z0, 0f, 0f, lr, lg, lb, botAO, topAO, topAO)
        // +X right
        pushTri(list, x1, y0, z1, 0f, vScale, x1, y0, z0, uScale, vScale, x1, y1, z0, uScale, 0f, lr, lg, lb, botAO, botAO, topAO)
        pushTri(list, x1, y0, z1, 0f, vScale, x1, y1, z0, uScale, 0f, x1, y1, z1, 0f, 0f, lr, lg, lb, botAO, topAO, topAO)
        // -X left
        pushTri(list, x0, y0, z0, 0f, vScale, x0, y0, z1, uScale, vScale, x0, y1, z1, uScale, 0f, lr, lg, lb, botAO, botAO, topAO)
        pushTri(list, x0, y0, z0, 0f, vScale, x0, y1, z1, uScale, 0f, x0, y1, z0, 0f, 0f, lr, lg, lb, botAO, topAO, topAO)
        // +Y top
        pushTri(list, x0, y1, z1, 0f, vScale, x1, y1, z1, uScale, vScale, x1, y1, z0, uScale, 0f, lr, lg, lb, topAO, topAO, topAO)
        pushTri(list, x0, y1, z1, 0f, vScale, x1, y1, z0, uScale, 0f, x0, y1, z0, 0f, 0f, lr, lg, lb, topAO, topAO, topAO)
        // -Y bottom
        if (includeBottom) {
            val bAo = botAO * 0.80f
            pushTri(list, x0, y0, z0, 0f, vScale, x1, y0, z0, uScale, vScale, x1, y0, z1, uScale, 0f, lr, lg, lb, bAo, bAo, bAo)
            pushTri(list, x0, y0, z0, 0f, vScale, x1, y0, z1, uScale, 0f, x0, y0, z1, 0f, 0f, lr, lg, lb, bAo, bAo, bAo)
        }
    }

    /** Arbitrary oriented beam between 3D points (x0,y0,z0) and (x1,y1,z1) with rectangular cross-section. */
    private fun addStrut(
        list: FloatList,
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        halfW: Float, halfH: Float,
        r: Float, g: Float, b: Float,
        botAO: Float = 0.80f, topAO: Float = 1.00f
    ) {
        val dx = x1 - x0; val dy = y1 - y0; val dz = z1 - z0
        val len = max(1e-4f, sqrt(dx * dx + dy * dy + dz * dz))
        val fx = dx / len; val fy = dy / len; val fz = dz / len
        // Side vector perpendicular to segment and world up
        var rx = -fz; var ry = 0f; var rz = fx
        var rLen = hypot(rx, rz)
        if (rLen < 1e-4f) {
            rx = 1f; ry = 0f; rz = 0f; rLen = 1f
        }
        rx /= rLen; rz /= rLen
        // True up vector = f x r
        val ux = fy * rz - fz * ry
        val uy = fz * rx - fx * rz
        val uz = fx * ry - fy * rx

        val lr = lin(r); val lg = lin(g); val lb = lin(b)
        fun p(bx: Float, by: Float, bz: Float, sx: Float, sy: Float): FloatArray = floatArrayOf(
            bx + rx * sx + ux * sy,
            by + ry * sx + uy * sy,
            bz + rz * sx + uz * sy
        )
        val a00 = p(x0, y0, z0, -halfW, -halfH)
        val a10 = p(x0, y0, z0, halfW, -halfH)
        val a11 = p(x0, y0, z0, halfW, halfH)
        val a01 = p(x0, y0, z0, -halfW, halfH)
        val b00 = p(x1, y1, z1, -halfW, -halfH)
        val b10 = p(x1, y1, z1, halfW, -halfH)
        val b11 = p(x1, y1, z1, halfW, halfH)
        val b01 = p(x1, y1, z1, -halfW, halfH)

        fun quad(q0: FloatArray, q1: FloatArray, q2: FloatArray, q3: FloatArray, s0: Float, s1: Float, s2: Float, s3: Float) {
            pushTri(list, q0[0], q0[1], q0[2], 0f, 1f, q1[0], q1[1], q1[2], 1f, 1f, q2[0], q2[1], q2[2], 1f, 0f, lr, lg, lb, s0, s1, s2)
            pushTri(list, q0[0], q0[1], q0[2], 0f, 1f, q2[0], q2[1], q2[2], 1f, 0f, q3[0], q3[1], q3[2], 0f, 0f, lr, lg, lb, s0, s2, s3)
        }
        // Top, bottom, right, left
        quad(a01, b01, b11, a11, topAO, topAO, topAO, topAO)
        quad(a10, b10, b00, a00, botAO, botAO, botAO, botAO)
        quad(a10, a11, b11, b10, botAO, topAO, topAO, botAO)
        quad(b00, b01, a01, a00, botAO, topAO, topAO, botAO)
        // End caps
        quad(a00, a01, a11, a10, botAO, topAO, topAO, botAO)
        quad(b10, b11, b01, b00, botAO, topAO, topAO, botAO)
    }

    /** Smooth ellipsoid for sculpted organic horse anatomy, coachman head, curved hubs & cargo sacks. */
    private fun addEllipsoid(
        list: FloatList,
        cx: Float, cy: Float, cz: Float,
        rx: Float, ry: Float, rz: Float,
        r: Float, g: Float, b: Float,
        segs: Int = 12,
        rings: Int = 8,
        aoStrength: Float = 0.26f,
        pitchRad: Float = 0f,
        rollRad: Float = 0f
    ) {
        val lr = lin(r); val lg = lin(g); val lb = lin(b)
        val cp = cos(pitchRad); val sp = sin(pitchRad)
        val cr = cos(rollRad); val sr = sin(rollRad)

        fun emit(phi: Float, theta: Float) {
            val sinT = sin(theta); val cosT = cos(theta)
            val ux = sinT * sin(phi)
            val uy = cosT
            val uz = sinT * cos(phi)
            var lx = rx * ux; var ly = ry * uy; var lz = rz * uz
            var nx = ux / max(1e-4f, rx)
            var ny = uy / max(1e-4f, ry)
            var nz = uz / max(1e-4f, rz)
            if (rollRad != 0f) {
                val tx = lx * cr - ly * sr; val ty = lx * sr + ly * cr
                lx = tx; ly = ty
                val tnx = nx * cr - ny * sr; val tny = nx * sr + ny * cr
                nx = tnx; ny = tny
            }
            if (pitchRad != 0f) {
                val ty = ly * cp - lz * sp; val tz = ly * sp + lz * cp
                ly = ty; lz = tz
                val tny = ny * cp - nz * sp; val tnz = ny * sp + nz * cp
                ny = tny; nz = tnz
            }
            val nLen = max(1e-5f, sqrt(nx * nx + ny * ny + nz * nz))
            nx /= nLen; ny /= nLen; nz /= nLen
            val shade = (1f - aoStrength) + aoStrength * (0.5f + 0.5f * ny)
            val u = (phi / TWO_PI) * 1.4f + 0.5f
            val v = theta / PI.toFloat()
            list.pushVertex(cx + lx, cy + ly, cz + lz, nx, ny, nz, u, v, lr * shade, lg * shade, lb * shade)
        }

        for (ri in 0 until rings) {
            val t0 = (ri.toFloat() / rings) * PI.toFloat()
            val t1 = ((ri + 1).toFloat() / rings) * PI.toFloat()
            for (si in 0 until segs) {
                val p0 = (si.toFloat() / segs) * TWO_PI
                val p1 = ((si + 1).toFloat() / segs) * TWO_PI
                if (ri > 0) {
                    emit(p0, t0); emit(p1, t1); emit(p1, t0)
                }
                if (ri < rings - 1) {
                    emit(p0, t0); emit(p0, t1); emit(p1, t1)
                }
            }
        }
    }

    /** Smooth vertical cylinder (for coachman torso, hats, barrels, wheel hubs, lanterns). */
    private fun addCylinderY(
        list: FloatList,
        cx: Float, y0: Float, cz: Float,
        rBot: Float, rTop: Float, h: Float,
        r: Float, g: Float, b: Float,
        segs: Int = 10,
        capTop: Boolean = true,
        capBot: Boolean = false,
        botAO: Float = 0.78f, topAO: Float = 1.02f
    ) {
        val lr = lin(r); val lg = lin(g); val lb = lin(b)
        val y1 = y0 + h
        for (i in 0 until segs) {
            val a0 = (i.toFloat() / segs) * TWO_PI
            val a1 = ((i + 1).toFloat() / segs) * TWO_PI
            val c0 = cos(a0); val s0 = sin(a0); val c1 = cos(a1); val s1 = sin(a1)
            val u0 = i.toFloat() / segs; val u1 = (i + 1).toFloat() / segs

            list.pushVertex(cx + c0 * rBot, y0, cz + s0 * rBot, c0, 0.04f, s0, u0, 1f, lr * botAO, lg * botAO, lb * botAO)
            list.pushVertex(cx + c1 * rTop, y1, cz + s1 * rTop, c1, 0.04f, s1, u1, 0f, lr * topAO, lg * topAO, lb * topAO)
            list.pushVertex(cx + c1 * rBot, y0, cz + s1 * rBot, c1, 0.04f, s1, u1, 1f, lr * botAO, lg * botAO, lb * botAO)

            list.pushVertex(cx + c0 * rBot, y0, cz + s0 * rBot, c0, 0.04f, s0, u0, 1f, lr * botAO, lg * botAO, lb * botAO)
            list.pushVertex(cx + c0 * rTop, y1, cz + s0 * rTop, c0, 0.04f, s0, u0, 0f, lr * topAO, lg * topAO, lb * topAO)
            list.pushVertex(cx + c1 * rTop, y1, cz + s1 * rTop, c1, 0.04f, s1, u1, 0f, lr * topAO, lg * topAO, lb * topAO)

            if (capTop) {
                list.pushVertex(cx, y1, cz, 0f, 1f, 0f, 0.5f, 0.5f, lr * topAO, lg * topAO, lb * topAO)
                list.pushVertex(cx + c1 * rTop, y1, cz + s1 * rTop, 0f, 1f, 0f, 0.5f + c1 * 0.5f, 0.5f + s1 * 0.5f, lr * topAO, lg * topAO, lb * topAO)
                list.pushVertex(cx + c0 * rTop, y1, cz + s0 * rTop, 0f, 1f, 0f, 0.5f + c0 * 0.5f, 0.5f + s0 * 0.5f, lr * topAO, lg * topAO, lb * topAO)
            }
            if (capBot) {
                val bAo = botAO * 0.82f
                list.pushVertex(cx, y0, cz, 0f, -1f, 0f, 0.5f, 0.5f, lr * bAo, lg * bAo, lb * bAo)
                list.pushVertex(cx + c0 * rBot, y0, cz + s0 * rBot, 0f, -1f, 0f, 0.5f + c0 * 0.5f, 0.5f + s0 * 0.5f, lr * bAo, lg * bAo, lb * bAo)
                list.pushVertex(cx + c1 * rBot, y0, cz + s1 * rBot, 0f, -1f, 0f, 0.5f + c1 * 0.5f, 0.5f + s1 * 0.5f, lr * bAo, lg * bAo, lb * bAo)
            }
        }
    }

    /** Horizontal X-axis cylinder (for wheel hubs & axles). */
    private fun addCylinderX(
        list: FloatList,
        cx: Float, cy: Float, cz: Float,
        radius: Float, width: Float,
        r: Float, g: Float, b: Float,
        segs: Int = 10
    ) {
        val lr = lin(r); val lg = lin(g); val lb = lin(b)
        val x0 = cx - width * 0.5f; val x1 = cx + width * 0.5f
        for (i in 0 until segs) {
            val a0 = (i.toFloat() / segs) * TWO_PI
            val a1 = ((i + 1).toFloat() / segs) * TWO_PI
            val c0 = cos(a0); val s0 = sin(a0); val c1 = cos(a1); val s1 = sin(a1)
            val y0 = cy + c0 * radius; val z0 = cz + s0 * radius
            val y1 = cy + c1 * radius; val z1 = cz + s1 * radius
            val ao0 = 0.80f + 0.22f * (0.5f + 0.5f * c0)
            val ao1 = 0.80f + 0.22f * (0.5f + 0.5f * c1)

            list.pushVertex(x0, y0, z0, 0f, c0, s0, 0f, i.toFloat() / segs, lr * ao0, lg * ao0, lb * ao0)
            list.pushVertex(x1, y0, z0, 0f, c0, s0, 1f, i.toFloat() / segs, lr * ao0, lg * ao0, lb * ao0)
            list.pushVertex(x1, y1, z1, 0f, c1, s1, 1f, (i + 1).toFloat() / segs, lr * ao1, lg * ao1, lb * ao1)

            list.pushVertex(x0, y0, z0, 0f, c0, s0, 0f, i.toFloat() / segs, lr * ao0, lg * ao0, lb * ao0)
            list.pushVertex(x1, y1, z1, 0f, c1, s1, 1f, (i + 1).toFloat() / segs, lr * ao1, lg * ao1, lb * ao1)
            list.pushVertex(x0, y1, z1, 0f, c1, s1, 0f, (i + 1).toFloat() / segs, lr * ao1, lg * ao1, lb * ao1)

            // End caps
            list.pushVertex(x1, cy, cz, 1f, 0f, 0f, 0.5f, 0.5f, lr * 0.96f, lg * 0.96f, lb * 0.96f)
            list.pushVertex(x1, y1, z1, 1f, 0f, 0f, 0.5f + c1 * 0.5f, 0.5f + s1 * 0.5f, lr * ao1, lg * ao1, lb * ao1)
            list.pushVertex(x1, y0, z0, 1f, 0f, 0f, 0.5f + c0 * 0.5f, 0.5f + s0 * 0.5f, lr * ao0, lg * ao0, lb * ao0)

            list.pushVertex(x0, cy, cz, -1f, 0f, 0f, 0.5f, 0.5f, lr * 0.96f, lg * 0.96f, lb * 0.96f)
            list.pushVertex(x0, y0, z0, -1f, 0f, 0f, 0.5f + c0 * 0.5f, 0.5f + s0 * 0.5f, lr * ao0, lg * ao0, lb * ao0)
            list.pushVertex(x0, y1, z1, -1f, 0f, 0f, 0.5f + c1 * 0.5f, 0.5f + s1 * 0.5f, lr * ao1, lg * ao1, lb * ao1)
        }
    }

    /** True hollow spoked carriage wheel: forged iron tire + oak wooden felloe rim + 10 radial spokes + brass-capped hub! */
    private fun addSpokedWheel(
        list: FloatList,
        cx: Float, cy: Float, cz: Float,
        outerR: Float,
        rimWidth: Float,
        spokeCount: Int = 10,
        rimSegs: Int = 16
    ) {
        val innerWoodR = outerR * 0.84f
        val ironInnerR = outerR * 0.955f
        val x0 = cx - rimWidth * 0.5f
        val x1 = cx + rimWidth * 0.5f

        val ironLr = lin(0.30f); val ironLg = lin(0.30f); val ironLb = lin(0.32f)
        val woodLr = lin(0.95f); val woodLg = lin(0.84f); val woodLb = lin(0.70f)

        for (i in 0 until rimSegs) {
            val a0 = (i.toFloat() / rimSegs) * TWO_PI
            val a1 = ((i + 1).toFloat() / rimSegs) * TWO_PI
            val c0 = cos(a0); val s0 = sin(a0); val c1 = cos(a1); val s1 = sin(a1)
            val ao0 = 0.78f + 0.24f * (0.5f + 0.5f * c0)
            val ao1 = 0.78f + 0.24f * (0.5f + 0.5f * c1)

            // Outer forged iron tire tread
            val oy0 = cy + c0 * outerR; val oz0 = cz + s0 * outerR
            val oy1 = cy + c1 * outerR; val oz1 = cz + s1 * outerR
            list.pushVertex(x0, oy0, oz0, 0f, c0, s0, 0f, 0f, ironLr * ao0, ironLg * ao0, ironLb * ao0)
            list.pushVertex(x1, oy0, oz0, 0f, c0, s0, 1f, 0f, ironLr * ao0, ironLg * ao0, ironLb * ao0)
            list.pushVertex(x1, oy1, oz1, 0f, c1, s1, 1f, 1f, ironLr * ao1, ironLg * ao1, ironLb * ao1)
            list.pushVertex(x0, oy0, oz0, 0f, c0, s0, 0f, 0f, ironLr * ao0, ironLg * ao0, ironLb * ao0)
            list.pushVertex(x1, oy1, oz1, 0f, c1, s1, 1f, 1f, ironLr * ao1, ironLg * ao1, ironLb * ao1)
            list.pushVertex(x0, oy1, oz1, 0f, c1, s1, 0f, 1f, ironLr * ao1, ironLg * ao1, ironLb * ao1)

            // Inner wooden felloe wall
            val iy0 = cy + c0 * innerWoodR; val iz0 = cz + s0 * innerWoodR
            val iy1 = cy + c1 * innerWoodR; val iz1 = cz + s1 * innerWoodR
            val inAo = 0.72f
            list.pushVertex(x0, iy0, iz0, 0f, -c0, -s0, 0f, 0f, woodLr * inAo, woodLg * inAo, woodLb * inAo)
            list.pushVertex(x1, iy1, iz1, 0f, -c1, -s1, 1f, 1f, woodLr * inAo, woodLg * inAo, woodLb * inAo)
            list.pushVertex(x1, iy0, iz0, 0f, -c0, -s0, 1f, 0f, woodLr * inAo, woodLg * inAo, woodLb * inAo)
            list.pushVertex(x0, iy0, iz0, 0f, -c0, -s0, 0f, 0f, woodLr * inAo, woodLg * inAo, woodLb * inAo)
            list.pushVertex(x0, iy1, iz1, 0f, -c1, -s1, 0f, 1f, woodLr * inAo, woodLg * inAo, woodLb * inAo)
            list.pushVertex(x1, iy1, iz1, 0f, -c1, -s1, 1f, 1f, woodLr * inAo, woodLg * inAo, woodLb * inAo)

            // Side rings (wooden felloe + thin dark iron outer band on both +X and -X faces)
            val my0 = cy + c0 * ironInnerR; val mz0 = cz + s0 * ironInnerR
            val my1 = cy + c1 * ironInnerR; val mz1 = cz + s1 * ironInnerR
            for (side in 0..1) {
                val fx = if (side == 0) x1 else x0
                val nx = if (side == 0) 1f else -1f
                // Wooden felloe ring
                list.pushVertex(fx, iy0, iz0, nx, 0f, 0f, 0.2f, 0.2f, woodLr * ao0, woodLg * ao0, woodLb * ao0)
                list.pushVertex(fx, my0, mz0, nx, 0f, 0f, 0.8f, 0.2f, woodLr * ao0, woodLg * ao0, woodLb * ao0)
                list.pushVertex(fx, my1, mz1, nx, 0f, 0f, 0.8f, 0.8f, woodLr * ao1, woodLg * ao1, woodLb * ao1)
                list.pushVertex(fx, iy0, iz0, nx, 0f, 0f, 0.2f, 0.2f, woodLr * ao0, woodLg * ao0, woodLb * ao0)
                list.pushVertex(fx, my1, mz1, nx, 0f, 0f, 0.8f, 0.8f, woodLr * ao1, woodLg * ao1, woodLb * ao1)
                list.pushVertex(fx, iy1, iz1, nx, 0f, 0f, 0.2f, 0.8f, woodLr * ao1, woodLg * ao1, woodLb * ao1)
                // Iron tire flange ring
                list.pushVertex(fx, my0, mz0, nx, 0f, 0f, 0.2f, 0.2f, ironLr * ao0, ironLg * ao0, ironLb * ao0)
                list.pushVertex(fx, oy0, oz0, nx, 0f, 0f, 0.8f, 0.2f, ironLr * ao0, ironLg * ao0, ironLb * ao0)
                list.pushVertex(fx, oy1, oz1, nx, 0f, 0f, 0.8f, 0.8f, ironLr * ao1, ironLg * ao1, ironLb * ao1)
                list.pushVertex(fx, my0, mz0, nx, 0f, 0f, 0.2f, 0.2f, ironLr * ao0, ironLg * ao0, ironLb * ao0)
                list.pushVertex(fx, oy1, oz1, nx, 0f, 0f, 0.8f, 0.8f, ironLr * ao1, ironLg * ao1, ironLb * ao1)
                list.pushVertex(fx, my1, mz1, nx, 0f, 0f, 0.2f, 0.8f, ironLr * ao1, ironLg * ao1, ironLb * ao1)
            }
        }

        // 10 crisp radial oak spokes connecting hub to wooden felloe
        val spokeHalfT = outerR * 0.044f
        val spokeHalfW = rimWidth * 0.28f
        val hubR = outerR * 0.22f
        for (k in 0 until spokeCount) {
            val a = (k.toFloat() / spokeCount) * TWO_PI
            val ca = cos(a); val sa = sin(a)
            addStrut(
                list,
                cx, cy + ca * hubR * 0.65f, cz + sa * hubR * 0.65f,
                cx, cy + ca * (innerWoodR + 0.01f), cz + sa * (innerWoodR + 0.01f),
                spokeHalfW, spokeHalfT,
                r = 0.96f, g = 0.84f, b = 0.68f,
                botAO = 0.82f, topAO = 1.00f
            )
        }

        // Turned wooden nave hub + gleaming brass hubcap on outward face
        addCylinderX(list, cx, cy, cz, hubR, rimWidth * 1.48f, r = 0.88f, g = 0.74f, b = 0.56f, segs = 10)
        val capX = cx + (if (cx >= 0f) 1f else -1f) * (rimWidth * 0.86f)
        addCylinderX(list, capX, cy, cz, hubR * 0.56f, rimWidth * 0.36f, r = 1.28f, g = 1.06f, b = 0.52f, segs = 8)
    }

    // 1. All 4 Spoked Wheels (front r=0.26 at z=+0.58, rear r=0.35 at z=-0.58)
    private fun buildSpokedWheelsMesh(): FloatArray {
        val list = FloatList(16384)
        for (sx in floatArrayOf(-WHEEL_TRACK_X, WHEEL_TRACK_X)) {
            addSpokedWheel(list, sx, FRONT_WHEEL_R, FRONT_WHEEL_Z, FRONT_WHEEL_R, rimWidth = 0.068f, spokeCount = 10, rimSegs = 16)
            addSpokedWheel(list, sx, REAR_WHEEL_R, REAR_WHEEL_Z, REAR_WHEEL_R, rimWidth = 0.078f, spokeCount = 12, rimSegs = 18)
        }
        return list.toTrimmedArray()
    }

    // 2. Stagecoach Dark Timber Undercarriage, Axles, Elliptic C-Springs, Roof Rails & Coachman Coat/Hat
    private fun buildStagecoachWoodMesh(): FloatArray {
        val list = FloatList(8192)
        // Heavy axles & undercarriage reach beams
        addBox(list, 0f, FRONT_WHEEL_R, FRONT_WHEEL_Z, WHEEL_TRACK_X * 2f + 0.04f, 0.065f, 0.075f, 0.84f, 0.78f, 0.72f)
        addBox(list, 0f, REAR_WHEEL_R, REAR_WHEEL_Z, WHEEL_TRACK_X * 2f + 0.04f, 0.075f, 0.085f, 0.84f, 0.78f, 0.72f)
        // Turntable bolster & reach perch beam connecting front & rear axles
        addBox(list, 0f, 0.36f, FRONT_WHEEL_Z, 0.78f, 0.075f, 0.14f, 0.88f, 0.82f, 0.76f)
        addBox(list, 0f, 0.39f, 0.0f, 0.12f, 0.075f, 1.24f, 0.82f, 0.76f, 0.70f)
        // Front hitch crossbeam (pivot anchor at z = +0.78 meeting horse shafts)
        addBox(list, 0f, 0.42f, CARRIAGE_HITCH_Z, 0.56f, 0.065f, 0.075f, 0.72f, 0.66f, 0.60f)
        addStrut(list, -0.24f, 0.42f, CARRIAGE_HITCH_Z, -0.34f, 0.36f, FRONT_WHEEL_Z, 0.025f, 0.025f, 0.74f, 0.68f, 0.62f)
        addStrut(list, 0.24f, 0.42f, CARRIAGE_HITCH_Z, 0.34f, 0.36f, FRONT_WHEEL_Z, 0.025f, 0.025f, 0.74f, 0.68f, 0.62f)

        // Sculpted elliptic leaf-spring brackets (4 corners)
        for (sx in floatArrayOf(-0.36f, 0.36f)) {
            addStrut(list, sx, 0.36f, FRONT_WHEEL_Z, sx, 0.49f, FRONT_WHEEL_Z + 0.14f, 0.024f, 0.024f, 0.45f, 0.45f, 0.48f)
            addStrut(list, sx, 0.36f, FRONT_WHEEL_Z, sx, 0.49f, FRONT_WHEEL_Z - 0.16f, 0.024f, 0.024f, 0.45f, 0.45f, 0.48f)
            addStrut(list, sx, 0.41f, REAR_WHEEL_Z, sx, 0.56f, REAR_WHEEL_Z + 0.18f, 0.026f, 0.026f, 0.45f, 0.45f, 0.48f)
            addStrut(list, sx, 0.41f, REAR_WHEEL_Z, sx, 0.56f, REAR_WHEEL_Z - 0.22f, 0.026f, 0.026f, 0.45f, 0.45f, 0.48f)
        }

        // Coachman's front elevated wooden box, dashboard & curved footboard
        addBox(list, 0f, 0.78f, 0.80f, 0.72f, 0.22f, 0.36f, 0.86f, 0.76f, 0.66f)
        addBox(list, 0f, 0.62f, 0.98f, 0.70f, 0.055f, 0.22f, 0.82f, 0.72f, 0.62f)
        addStrut(list, -0.34f, 0.62f, 1.07f, -0.34f, 0.90f, 1.04f, 0.022f, 0.022f, 0.46f, 0.46f, 0.50f)
        addStrut(list, 0.34f, 0.62f, 1.07f, 0.34f, 0.90f, 1.04f, 0.022f, 0.022f, 0.46f, 0.46f, 0.50f)
        addBox(list, 0f, 0.78f, 1.06f, 0.70f, 0.26f, 0.045f, 0.74f, 0.64f, 0.54f)

        // Rear wooden boot trunk & iron boarding steps
        addBox(list, 0f, 0.76f, -0.82f, 0.76f, 0.34f, 0.28f, 0.82f, 0.70f, 0.58f)
        for (sx in floatArrayOf(-0.48f, 0.48f)) {
            addBox(list, sx, 0.38f, 0.0f, 0.14f, 0.035f, 0.22f, 0.44f, 0.44f, 0.48f)
            addStrut(list, sx * 0.88f, 0.54f, 0.0f, sx, 0.38f, 0.0f, 0.016f, 0.016f, 0.42f, 0.42f, 0.46f)
        }

        // Roof iron luggage gallery rails
        for (sx in floatArrayOf(-0.36f, 0.36f)) {
            addBox(list, sx, 1.56f, -0.08f, 0.028f, 0.028f, 1.06f, 0.42f, 0.42f, 0.46f)
            for (pz in floatArrayOf(-0.56f, -0.08f, 0.40f)) {
                addBox(list, sx, 1.50f, pz, 0.026f, 0.11f, 0.026f, 0.42f, 0.42f, 0.46f)
            }
        }
        addBox(list, 0f, 1.56f, -0.60f, 0.74f, 0.028f, 0.028f, 0.42f, 0.42f, 0.46f)

        // Seated European coachman (tailored dark-charcoal greatcoat, shoulders, arms & iconic 19th-century top hat!)
        addCoachmanDarkGarment(list, seatY = 0.89f, seatZ = 0.80f, topHat = true)
        return list.toTrimmedArray()
    }

    // 3. Stagecoach Painted Livery Body (curved lower tub, door panels, arched coach roof -> tinted by uActorTint!)
    private fun buildStagecoachLiveryMesh(): FloatArray {
        val list = FloatList(8192)
        // Curved lower coach tub (slightly narrower at bottom, flared at beltline — classic 19th-century silhouette!)
        addBox(list, 0f, 0.62f, -0.04f, 0.82f, 0.22f, 1.24f, 0.92f, 0.92f, 0.92f, botAO = 0.74f, topAO = 0.94f)
        addBox(list, 0f, 0.84f, -0.04f, 0.92f, 0.26f, 1.34f, 1.00f, 1.00f, 1.00f, botAO = 0.86f, topAO = 1.02f)

        // Upper cabin corner pillars & center door mullions (leaving recessed window openings!)
        val postY = 1.18f; val postH = 0.44f
        for (sx in floatArrayOf(-0.43f, 0.43f)) {
            addBox(list, sx, postY, 0.58f, 0.085f, postH, 0.11f, 0.98f, 0.98f, 0.98f)
            addBox(list, sx, postY, 0.22f, 0.075f, postH, 0.09f, 0.98f, 0.98f, 0.98f)
            addBox(list, sx, postY, -0.26f, 0.075f, postH, 0.09f, 0.98f, 0.98f, 0.98f)
            addBox(list, sx, postY, -0.64f, 0.085f, postH, 0.11f, 0.98f, 0.98f, 0.98f)
        }
        // Solid front & back upper cabin bulkheads
        addBox(list, 0f, postY, 0.59f, 0.82f, postH, 0.07f, 0.96f, 0.96f, 0.96f)
        addBox(list, 0f, postY, -0.66f, 0.82f, postH, 0.07f, 0.96f, 0.96f, 0.96f)
        // Upper window header valance
        addBox(list, 0f, 1.38f, -0.04f, 0.93f, 0.07f, 1.38f, 0.94f, 0.94f, 0.94f)

        // Gracefully crowned arched coach roof (6 longitudinal curved strips)
        val archSegs = 6
        val roofZ0 = -0.76f; val roofZ1 = 0.68f
        val roofHalfW = 0.485f
        val baseY = 1.40f; val crownH = 0.115f
        val lr = lin(0.76f); val lg = lin(0.76f); val lb = lin(0.76f) // Slightly deeper roof tone
        for (i in 0 until archSegs) {
            val t0 = -1f + (2f * i) / archSegs
            val t1 = -1f + (2f * (i + 1)) / archSegs
            val x0 = t0 * roofHalfW; val x1 = t1 * roofHalfW
            val y0 = baseY + crownH * (1f - t0 * t0)
            val y1 = baseY + crownH * (1f - t1 * t1)
            val ao0 = 0.86f + 0.18f * (1f - t0 * t0)
            val ao1 = 0.86f + 0.18f * (1f - t1 * t1)
            pushTri(list, x0, y0, roofZ1, 0f, 1f, x1, y1, roofZ1, 1f, 1f, x1, y1, roofZ0, 1f, 0f, lr, lg, lb, ao0, ao1, ao1)
            pushTri(list, x0, y0, roofZ1, 0f, 1f, x1, y1, roofZ0, 1f, 0f, x0, y0, roofZ0, 0f, 0f, lr, lg, lb, ao0, ao1, ao0)
            // Front & back arched roof gable caps
            pushTri(list, 0f, baseY, roofZ1, 0.5f, 1f, x1, y1, roofZ1, 1f, 0f, x0, y0, roofZ1, 0f, 0f, lr, lg, lb, 0.88f, ao1, ao0)
            pushTri(list, 0f, baseY, roofZ0, 0.5f, 1f, x0, y0, roofZ0, 0f, 0f, x1, y1, roofZ0, 1f, 0f, lr, lg, lb, 0.88f, ao0, ao1)
        }
        return list.toTrimmedArray()
    }

    // 4. Stagecoach Untinted Trim: Glass Windows, Brass Molding, Glowing Amber Lanterns, Leather Trunks & Coachman Head/Reins
    private fun buildStagecoachTrimMesh(): FloatArray {
        val list = FloatList(6144)
        // Recessed sky-reflecting coach glass panes (left, right, and rear window)
        addBox(list, 0f, 1.18f, -0.04f, 0.84f, 0.36f, 1.20f, r = 0.42f, g = 0.56f, b = 0.68f, botAO = 0.72f, topAO = 1.12f)

        // Gleaming brass beltline molding strips & door handles
        addBox(list, 0f, 0.96f, -0.04f, 0.955f, 0.042f, 1.37f, r = 1.06f, g = 0.88f, b = 0.46f)
        for (sx in floatArrayOf(-0.485f, 0.485f)) {
            addBox(list, sx, 0.90f, 0.14f, 0.032f, 0.026f, 0.085f, r = 1.16f, g = 0.96f, b = 0.48f)
        }

        // Twin gleaming brass & warm-amber glowing coach lanterns flanking the front box!
        for (sx in floatArrayOf(-0.44f, 0.44f)) {
            // Brass lamp housing & finial cap
            addBox(list, sx, 1.24f, 0.68f, 0.105f, 0.035f, 0.105f, r = 0.98f, g = 0.80f, b = 0.38f)
            addBox(list, sx, 1.05f, 0.68f, 0.085f, 0.035f, 0.085f, r = 0.92f, g = 0.74f, b = 0.36f)
            addBox(list, sx, 1.28f, 0.68f, 0.045f, 0.055f, 0.045f, r = 1.06f, g = 0.88f, b = 0.42f)
            // Warm glowing amber lantern glass pane
            addBox(list, sx, 1.145f, 0.68f, 0.082f, 0.145f, 0.082f, r = 1.48f, g = 1.16f, b = 0.52f, botAO = 0.98f, topAO = 1.08f)
        }

        // Strapped tan leather luggage trunks on the roof gallery
        addBox(list, -0.04f, 1.61f, -0.24f, 0.52f, 0.22f, 0.38f, r = 0.62f, g = 0.40f, b = 0.24f)
        addBox(list, 0.10f, 1.59f, 0.16f, 0.38f, 0.18f, 0.28f, r = 0.48f, g = 0.34f, b = 0.22f)
        // Brass trunk clasps
        addBox(list, -0.04f, 1.62f, -0.04f, 0.06f, 0.08f, 0.02f, r = 1.10f, g = 0.92f, b = 0.46f)

        // Cream quilted coachman bench cushion + coachman face/hands/shirt collar + taut leather reins!
        addBox(list, 0f, 0.91f, 0.80f, 0.64f, 0.065f, 0.28f, r = 0.82f, g = 0.74f, b = 0.60f)
        addCoachmanFaceAndReins(list, seatY = 0.89f, seatZ = 0.80f)
        return list.toTrimmedArray()
    }

    // 5. Covered Merchant / Supply Wagon Oak Bed, Side Rails, Cargo Barrels/Crates & Wagoner Coat/Hat
    private fun buildCoveredWagonWoodMesh(): FloatArray {
        val list = FloatList(8192)
        // Heavy axles & undercarriage
        addBox(list, 0f, FRONT_WHEEL_R, FRONT_WHEEL_Z, WHEEL_TRACK_X * 2f + 0.04f, 0.070f, 0.080f, 0.72f, 0.64f, 0.54f)
        addBox(list, 0f, REAR_WHEEL_R, REAR_WHEEL_Z, WHEEL_TRACK_X * 2f + 0.04f, 0.080f, 0.090f, 0.72f, 0.64f, 0.54f)
        addBox(list, 0f, 0.37f, FRONT_WHEEL_Z, 0.82f, 0.080f, 0.14f, 0.76f, 0.68f, 0.58f)
        addBox(list, 0f, 0.40f, 0.0f, 0.14f, 0.080f, 1.24f, 0.74f, 0.66f, 0.56f)
        addBox(list, 0f, 0.42f, CARRIAGE_HITCH_Z, 0.56f, 0.065f, 0.075f, 0.68f, 0.60f, 0.52f)
        addStrut(list, -0.24f, 0.42f, CARRIAGE_HITCH_Z, -0.34f, 0.37f, FRONT_WHEEL_Z, 0.025f, 0.025f, 0.68f, 0.60f, 0.52f)
        addStrut(list, 0.24f, 0.42f, CARRIAGE_HITCH_Z, 0.34f, 0.37f, FRONT_WHEEL_Z, 0.025f, 0.025f, 0.68f, 0.60f, 0.52f)

        // Sturdy oak plank wagon bed + slatted side walls + vertical oak stakes + tailgate
        addBox(list, 0f, 0.52f, -0.02f, 0.94f, 0.14f, 1.76f, 0.94f, 0.86f, 0.76f)
        for (sx in floatArrayOf(-0.45f, 0.45f)) {
            addBox(list, sx, 0.76f, -0.06f, 0.06f, 0.36f, 1.66f, 0.92f, 0.84f, 0.74f)
            // Vertical oak side stakes
            for (pz in floatArrayOf(-0.78f, -0.38f, 0.02f, 0.42f, 0.72f)) {
                addBox(list, sx * 1.04f, 0.78f, pz, 0.045f, 0.42f, 0.055f, 0.74f, 0.64f, 0.54f)
            }
        }
        // Tailgate & front wagon bench seat
        addBox(list, 0f, 0.74f, -0.88f, 0.92f, 0.30f, 0.06f, 0.88f, 0.78f, 0.68f)
        addBox(list, 0f, 0.84f, 0.76f, 0.88f, 0.08f, 0.30f, 0.90f, 0.82f, 0.72f)
        addBox(list, 0f, 0.66f, 0.94f, 0.82f, 0.06f, 0.18f, 0.82f, 0.74f, 0.64f)

        // Visible wooden cargo crates & oak wine/ale barrels packed inside the rear of the wagon!
        addCylinderY(list, -0.20f, 0.59f, -0.56f, 0.17f, 0.16f, 0.38f, r = 0.76f, g = 0.62f, b = 0.48f, segs = 10)
        addCylinderY(list, 0.18f, 0.59f, -0.58f, 0.16f, 0.15f, 0.36f, r = 0.70f, g = 0.56f, b = 0.42f, segs = 10)
        addBox(list, -0.14f, 0.76f, -0.12f, 0.38f, 0.34f, 0.36f, 0.96f, 0.84f, 0.68f)
        addBox(list, 0.20f, 0.74f, -0.06f, 0.30f, 0.30f, 0.34f, 0.88f, 0.76f, 0.62f)

        // Seated European wagoner (dark wool vest & brimmed slouch hat)
        addCoachmanDarkGarment(list, seatY = 0.88f, seatZ = 0.76f, topHat = false)
        return list.toTrimmedArray()
    }

    // 6. Covered Wagon Sculpted Hooped Canvas Canopy (ribbed arched canvas hood with realistic drape -> tinted by uActorTint!)
    private fun buildCoveredWagonCanvasMesh(): FloatArray {
        val list = FloatList(8192)
        val archSegs = 10
        val zSteps = 8
        val z0 = -0.88f; val z1 = 0.56f
        val halfW = 0.485f
        val baseY = 0.92f
        val archH = 0.56f

        fun canopyPoint(uFrac: Float, zFrac: Float): FloatArray {
            val ang = uFrac * PI.toFloat() // 0 (+X) -> PI (-X)
            val z = z0 + (z1 - z0) * zFrac
            // 4 wooden hoop ribs along Z create subtle realistic taut ridge/sag scallops!
            val ribWave = abs(sin(zFrac * 3.0f * PI.toFloat()))
            val sag = 1f - 0.036f * ribWave
            // Slight Conestoga flare outward at front & back arches
            val endFlare = 1f + 0.045f * (2f * zFrac - 1f) * (2f * zFrac - 1f)
            val x = cos(ang) * halfW * sag * endFlare
            val y = baseY + sin(ang) * archH * sag * endFlare
            return floatArrayOf(x, y, z)
        }

        val lr = lin(0.96f); val lg = lin(0.94f); val lb = lin(0.89f)
        for (iz in 0 until zSteps) {
            val zf0 = iz.toFloat() / zSteps
            val zf1 = (iz + 1).toFloat() / zSteps
            for (ia in 0 until archSegs) {
                val uf0 = ia.toFloat() / archSegs
                val uf1 = (ia + 1).toFloat() / archSegs
                val p00 = canopyPoint(uf0, zf0)
                val p10 = canopyPoint(uf1, zf0)
                val p11 = canopyPoint(uf1, zf1)
                val p01 = canopyPoint(uf0, zf1)
                val ao0 = 0.80f + 0.24f * sin(uf0 * PI.toFloat())
                val ao1 = 0.80f + 0.24f * sin(uf1 * PI.toFloat())
                // Outer arched surface
                pushTri(list, p00[0], p00[1], p00[2], zf0 * 2f, uf0, p01[0], p01[1], p01[2], zf1 * 2f, uf0, p11[0], p11[1], p11[2], zf1 * 2f, uf1, lr, lg, lb, ao0, ao0, ao1)
                pushTri(list, p00[0], p00[1], p00[2], zf0 * 2f, uf0, p11[0], p11[1], p11[2], zf1 * 2f, uf1, p10[0], p10[1], p10[2], zf0 * 2f, uf1, lr, lg, lb, ao0, ao1, ao1)
            }
        }

        // Front closed canvas curtain behind driver's back (with small center peep slit) & partial rear valence flap
        for (ia in 0 until archSegs) {
            val uf0 = ia.toFloat() / archSegs
            val uf1 = (ia + 1).toFloat() / archSegs
            val f0 = canopyPoint(uf0, 1.0f)
            val f1 = canopyPoint(uf1, 1.0f)
            pushTri(list, 0f, baseY + 0.04f, z1, 0.5f, 1f, f0[0], f0[1], f0[2], uf0, 0f, f1[0], f1[1], f1[2], uf1, 0f, lr * 0.88f, lg * 0.88f, lb * 0.88f, 0.78f, 0.94f, 0.94f)
            // Rear top rolled valance flap (leaving cargo visible underneath!)
            val b0 = canopyPoint(uf0, 0.0f)
            val b1 = canopyPoint(uf1, 0.0f)
            val in0x = b0[0] * 0.76f; val in0y = baseY + (b0[1] - baseY) * 0.76f
            val in1x = b1[0] * 0.76f; val in1y = baseY + (b1[1] - baseY) * 0.76f
            pushTri(list, b0[0], b0[1], z0, uf0, 0f, b1[0], b1[1], z0, uf1, 0f, in1x, in1y, z0, uf1, 0.3f, lr * 0.85f, lg * 0.85f, lb * 0.85f, 0.92f, 0.92f, 0.74f)
            pushTri(list, b0[0], b0[1], z0, uf0, 0f, in1x, in1y, z0, uf1, 0.3f, in0x, in0y, z0, uf0, 0.3f, lr * 0.85f, lg * 0.85f, lb * 0.85f, 0.92f, 0.74f, 0.74f)
        }

        // Plump burlap grain/wool sacks visible at rear & inside wagon
        addEllipsoid(list, 0.0f, 0.88f, -0.40f, 0.22f, 0.16f, 0.20f, 0.84f, 0.76f, 0.62f, segs = 10, rings = 6)
        return list.toTrimmedArray()
    }

    // 7. Covered Wagon Trim: Warm Brass Front Lantern, Burlap Tie-Downs & Wagoner Face/Reins
    private fun buildCoveredWagonTrimMesh(): FloatArray {
        val list = FloatList(4096)
        // Single warm glowing brass lantern hanging from front right wagon post
        addBox(list, 0.45f, 1.18f, 0.62f, 0.095f, 0.032f, 0.095f, r = 0.96f, g = 0.78f, b = 0.38f)
        addBox(list, 0.45f, 1.02f, 0.62f, 0.080f, 0.032f, 0.080f, r = 0.90f, g = 0.72f, b = 0.34f)
        addBox(list, 0.45f, 1.10f, 0.62f, 0.076f, 0.135f, 0.076f, r = 1.48f, g = 1.16f, b = 0.52f, botAO = 0.98f, topAO = 1.08f)

        // Wagoner's wool seat blanket + face/hands/reins
        addBox(list, 0f, 0.89f, 0.76f, 0.62f, 0.045f, 0.26f, r = 0.66f, g = 0.36f, b = 0.28f)
        addCoachmanFaceAndReins(list, seatY = 0.88f, seatZ = 0.76f)
        return list.toTrimmedArray()
    }

    /** Shared European Coachman / Wagoner seated dark coat, sleeves, legs & hat (in wood/dark mesh). */
    private fun addCoachmanDarkGarment(list: FloatList, seatY: Float, seatZ: Float, topHat: Boolean) {
        // Seated torso & tailored coachman cape-coat
        addCylinderY(list, 0f, seatY + 0.01f, seatZ, rBot = 0.135f, rTop = 0.112f, h = 0.28f, r = 0.58f, g = 0.52f, b = 0.46f, segs = 10, capTop = true)
        addEllipsoid(list, 0f, seatY + 0.26f, seatZ, 0.145f, 0.075f, 0.115f, r = 0.54f, g = 0.48f, b = 0.42f, segs = 10, rings = 6)
        // Seated thighs & boots reaching footboard
        for (sx in floatArrayOf(-0.075f, 0.075f)) {
            addStrut(list, sx, seatY + 0.03f, seatZ + 0.04f, sx, seatY - 0.16f, seatZ + 0.20f, 0.038f, 0.038f, 0.46f, 0.42f, 0.38f)
            // Arms extending forward holding the leather reins
            addStrut(list, sx * 1.6f, seatY + 0.24f, seatZ + 0.02f, sx * 1.15f, seatY + 0.16f, seatZ + 0.22f, 0.032f, 0.032f, 0.52f, 0.46f, 0.40f)
        }
        // Coachman's iconic 19th-century wool top hat or brimmed wagoner hat
        val headY = seatY + 0.36f
        if (topHat) {
            addCylinderY(list, 0f, headY + 0.045f, seatZ + 0.01f, 0.115f, 0.115f, 0.018f, r = 0.34f, g = 0.32f, b = 0.34f, segs = 12, capTop = true, capBot = true)
            addCylinderY(list, 0f, headY + 0.060f, seatZ + 0.01f, 0.074f, 0.082f, 0.115f, r = 0.36f, g = 0.34f, b = 0.36f, segs = 12, capTop = true)
        } else {
            addCylinderY(list, 0f, headY + 0.042f, seatZ + 0.01f, 0.125f, 0.125f, 0.016f, r = 0.58f, g = 0.46f, b = 0.34f, segs = 12, capTop = true, capBot = true)
            addEllipsoid(list, 0f, headY + 0.065f, seatZ + 0.01f, 0.076f, 0.055f, 0.080f, r = 0.54f, g = 0.42f, b = 0.30f, segs = 10, rings = 6)
        }
    }

    /** Shared Coachman face, cravat, gloved hands & taut leather reins extending forward toward the horse. */
    private fun addCoachmanFaceAndReins(list: FloatList, seatY: Float, seatZ: Float) {
        val headY = seatY + 0.36f
        // Warm skin face & linen collar cravat
        addEllipsoid(list, 0f, headY, seatZ + 0.01f, 0.068f, 0.076f, 0.072f, r = 0.90f, g = 0.72f, b = 0.58f, segs = 10, rings = 7)
        addBox(list, 0f, seatY + 0.28f, seatZ + 0.085f, 0.075f, 0.065f, 0.045f, r = 0.94f, g = 0.92f, b = 0.86f)
        // Hands gripping reins + twin taut leather reins forward to hitch line
        for (sx in floatArrayOf(-0.085f, 0.085f)) {
            addEllipsoid(list, sx, seatY + 0.16f, seatZ + 0.23f, 0.028f, 0.026f, 0.032f, r = 0.52f, g = 0.36f, b = 0.24f, segs = 6, rings = 4)
            addStrut(list, sx, seatY + 0.16f, seatZ + 0.23f, sx * 1.4f, 0.90f, 1.38f, 0.010f, 0.010f, 0.38f, 0.26f, 0.18f)
        }
    }

    // 8. Sculpted Anatomical European Draft Horse Coat (tinted per-carriage via uActorTint!)
    // Standing on y=0, facing +Z, barrel y=0.52..0.90, withers y=0.88, head crown y=1.14
    private fun buildDraftHorseCoatMesh(): FloatArray {
        val list = FloatList(12288)

        // Muscular barrel torso, broad draft chest & rounded hindquarters/croup
        addEllipsoid(list, 0f, 0.70f, -0.02f, 0.168f, 0.175f, 0.38f, r = 0.98f, g = 0.96f, b = 0.94f, segs = 14, rings = 9, aoStrength = 0.28f)
        addEllipsoid(list, 0f, 0.73f, 0.26f, 0.165f, 0.168f, 0.22f, r = 1.00f, g = 0.98f, b = 0.96f, segs = 12, rings = 8, aoStrength = 0.24f)
        addEllipsoid(list, 0f, 0.72f, -0.30f, 0.168f, 0.172f, 0.23f, r = 0.95f, g = 0.93f, b = 0.90f, segs = 12, rings = 8, aoStrength = 0.30f)

        // Cresty arched equine neck (angled upward from chest z=0.35 to poll z=0.60, y=1.06)
        addEllipsoid(list, 0f, 0.89f, 0.45f, 0.105f, 0.225f, 0.118f, r = 0.99f, g = 0.97f, b = 0.95f, segs = 12, rings = 8, aoStrength = 0.24f, pitchRad = 0.48f)

        // Sculpted equine head: upper cranium + tapered muzzle + jaw cheek
        addEllipsoid(list, 0f, 1.05f, 0.59f, 0.078f, 0.088f, 0.118f, r = 1.00f, g = 0.98f, b = 0.96f, segs = 12, rings = 8, aoStrength = 0.22f, pitchRad = 0.42f)
        addEllipsoid(list, 0f, 0.97f, 0.71f, 0.052f, 0.056f, 0.125f, r = 0.92f, g = 0.88f, b = 0.85f, segs = 10, rings = 7, aoStrength = 0.24f, pitchRad = 0.56f)

        // Alert pointed equine ears
        for (sx in floatArrayOf(-0.052f, 0.052f)) {
            addEllipsoid(list, sx, 1.155f, 0.565f, 0.022f, 0.062f, 0.028f, r = 0.92f, g = 0.88f, b = 0.84f, segs = 8, rings = 5, aoStrength = 0.22f, pitchRad = -0.18f, rollRad = -sx * 2.5f)
        }

        // 4 anatomical equine legs (muscular upper shoulder/thigh + knee/hock + slender cannon bone, y = 0.07..0.55)
        for (lx in floatArrayOf(-0.105f, 0.105f)) {
            // Front leg (z = +0.30)
            addCylinderY(list, lx, 0.29f, 0.30f, rBot = 0.036f, rTop = 0.056f, h = 0.26f, r = 0.96f, g = 0.94f, b = 0.92f, segs = 10, capTop = true)
            addEllipsoid(list, lx, 0.29f, 0.30f, 0.038f, 0.036f, 0.038f, r = 0.92f, g = 0.90f, b = 0.88f, segs = 8, rings = 5)
            addCylinderY(list, lx, 0.075f, 0.30f, rBot = 0.031f, rTop = 0.035f, h = 0.22f, r = 0.86f, g = 0.84f, b = 0.82f, segs = 10, capTop = false)
            // Rear leg (z = -0.32, muscular gaskin & hock)
            addCylinderY(list, lx, 0.30f, -0.32f, rBot = 0.038f, rTop = 0.066f, h = 0.26f, r = 0.94f, g = 0.92f, b = 0.90f, segs = 10, capTop = true)
            addEllipsoid(list, lx, 0.30f, -0.335f, 0.040f, 0.042f, 0.044f, r = 0.90f, g = 0.88f, b = 0.86f, segs = 8, rings = 5)
            addCylinderY(list, lx, 0.075f, -0.32f, rBot = 0.032f, rTop = 0.037f, h = 0.23f, r = 0.84f, g = 0.82f, b = 0.80f, segs = 10, capTop = false)
        }
        return list.toTrimmedArray()
    }

    // 9. Draft Horse Dark Tack, Flowing Mane & Tail, 4 Keratin Hooves, Leather Draft Collar & Hinged Carriage Shafts!
    // Uses MatId.TIMBER_DARK untinted (1,1,1) so harness, hooves, mane, tail & wooden shafts look crisp on every horse coat!
    private fun buildDraftHorseTackMesh(): FloatArray {
        val list = FloatList(8192)

        // 4 dark glossy keratin hooves (y = 0.0 .. 0.082)
        for (lx in floatArrayOf(-0.105f, 0.105f)) {
            addCylinderY(list, lx, 0f, 0.305f, rBot = 0.039f, rTop = 0.033f, h = 0.082f, r = 0.42f, g = 0.38f, b = 0.36f, segs = 10, capTop = true, capBot = true)
            addCylinderY(list, lx, 0f, -0.315f, rBot = 0.040f, rTop = 0.034f, h = 0.082f, r = 0.42f, g = 0.38f, b = 0.36f, segs = 10, capTop = true, capBot = true)
        }

        // Flowing dark mane cascading along the neck crest
        for (i in 0 until 6) {
            val t = i / 5f
            val mz = 0.56f - t * 0.24f
            val my = 1.09f - t * 0.23f
            addEllipsoid(list, 0.025f, my, mz, 0.032f, 0.056f, 0.048f, r = 0.46f, g = 0.38f, b = 0.30f, segs = 8, rings = 5)
        }
        // Forelock tuft between ears
        addEllipsoid(list, 0f, 1.11f, 0.64f, 0.028f, 0.040f, 0.038f, r = 0.46f, g = 0.38f, b = 0.30f, segs = 6, rings = 4)

        // Sweeping multi-segment horsetail (z < -0.45 -> animated organically in MAIN_VS!)
        addEllipsoid(list, 0f, 0.77f, -0.50f, 0.044f, 0.068f, 0.064f, r = 0.44f, g = 0.36f, b = 0.28f, segs = 8, rings = 5, pitchRad = -0.38f)
        addEllipsoid(list, 0f, 0.64f, -0.55f, 0.048f, 0.135f, 0.052f, r = 0.42f, g = 0.34f, b = 0.26f, segs = 8, rings = 6, pitchRad = -0.14f)
        addEllipsoid(list, 0f, 0.46f, -0.57f, 0.040f, 0.155f, 0.044f, r = 0.40f, g = 0.32f, b = 0.24f, segs = 8, rings = 6, pitchRad = -0.05f)

        // Leather draft horse collar (hames), harness saddle girth, breeching strap & bridle with brass blinkers
        // Collar around neck base
        val collarSegs = 12
        for (i in 0 until collarSegs) {
            val a0 = (i.toFloat() / collarSegs) * TWO_PI
            val a1 = ((i + 1).toFloat() / collarSegs) * TWO_PI
            val x0 = sin(a0) * 0.155f; val y0 = 0.76f + cos(a0) * 0.165f; val z0 = 0.34f - cos(a0) * 0.055f
            val x1 = sin(a1) * 0.155f; val y1 = 0.76f + cos(a1) * 0.165f; val z1 = 0.34f - cos(a1) * 0.055f
            addStrut(list, x0, y0, z0, x1, y1, z1, 0.024f, 0.024f, r = 0.56f, g = 0.42f, b = 0.30f)
        }
        // Harness saddle pad & belly girth band
        addBox(list, 0f, 0.87f, 0.08f, 0.24f, 0.038f, 0.14f, r = 0.48f, g = 0.36f, b = 0.26f)
        addBox(list, 0f, 0.70f, 0.08f, 0.348f, 0.28f, 0.045f, r = 0.44f, g = 0.34f, b = 0.24f)
        // Bridle noseband, cheek straps & dark blinkers
        addBox(list, 0f, 0.96f, 0.72f, 0.115f, 0.032f, 0.045f, r = 0.44f, g = 0.32f, b = 0.24f)
        for (sx in floatArrayOf(-0.078f, 0.078f)) {
            addBox(list, sx, 1.055f, 0.625f, 0.018f, 0.058f, 0.068f, r = 0.36f, g = 0.28f, b = 0.22f)
            // Brass bridle rosette
            addBox(list, sx * 1.08f, 1.055f, 0.625f, 0.014f, 0.024f, 0.024f, r = 1.28f, g = 1.04f, b = 0.48f)
        }

        // Twin curved wooden draft shafts hugging the horse's flanks (abs(x) > 0.205) and meeting the
        // carriage front bolster hitch pin EXACTLY at z = HORSE_HITCH_Z (-0.88) so corners never detach!
        for (side in floatArrayOf(-1f, 1f)) {
            val sx = side * 0.235f
            // Front tug along horse flank from collar to behind hindquarters
            addStrut(list, sx, 0.66f, 0.30f, sx, 0.56f, -0.52f, 0.022f, 0.022f, r = 0.86f, g = 0.74f, b = 0.58f)
            // Curved inward sweep from behind horse to carriage front bolster pin (z = -0.88, y = 0.42)
            addStrut(list, sx, 0.56f, -0.52f, side * 0.21f, 0.42f, HORSE_HITCH_Z, 0.022f, 0.022f, r = 0.84f, g = 0.72f, b = 0.56f)
            // Leather trace strap from collar hames back to shaft
            addStrut(list, side * 0.16f, 0.72f, 0.32f, sx, 0.64f, 0.14f, 0.014f, 0.016f, r = 0.46f, g = 0.34f, b = 0.24f)
        }
        // Wooden singletree bar right at the rear hitch joint
        addBox(list, 0f, 0.43f, HORSE_HITCH_Z + 0.06f, 0.48f, 0.042f, 0.048f, r = 0.82f, g = 0.70f, b = 0.54f)

        return list.toTrimmedArray()
    }
}
