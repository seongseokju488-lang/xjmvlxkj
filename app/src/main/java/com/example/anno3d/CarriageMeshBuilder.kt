package com.example.anno3d

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** Visual & functional carriage variants sharing the same spoked wheels, suspension & draft horse rig. */
enum class CarriageType {
    STAGECOACH,
    COVERED_WAGON,
    CARGO_WAGON
}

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
    val cargoWoodMesh: FloatArray,
    val cargoLoadMesh: FloatArray,
    val cargoTrimMesh: FloatArray,
    val horseCoatMesh: FloatArray,
    val horseTackMesh: FloatArray
)

/**
 * Ultra-detailed 19th-century European stagecoach, flared Conestoga covered merchant wagon,
 * spoked wheels, anatomically sculpted caped coachman/wagoner, and anatomical European carriage horse.
 *
 * Coordinate convention:
 * - Local +Z = forward travel direction, +Y = up, ground contact at y = 0.0
 * - Scaled 1:1 with the existing village villagers (~0.87 tall), carts (~1.15x1.98), and roads (2.4-2.7 wide).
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
        cargoWoodMesh = buildCargoWagonWoodMesh(),
        cargoLoadMesh = buildCargoWagonLoadMesh(),
        cargoTrimMesh = buildCargoWagonTrimMesh(),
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

        pushTri(list, x0, y0, z1, 0f, vScale, x1, y0, z1, uScale, vScale, x1, y1, z1, uScale, 0f, lr, lg, lb, botAO, botAO, topAO)
        pushTri(list, x0, y0, z1, 0f, vScale, x1, y1, z1, uScale, 0f, x0, y1, z1, 0f, 0f, lr, lg, lb, botAO, topAO, topAO)
        pushTri(list, x1, y0, z0, 0f, vScale, x0, y0, z0, uScale, vScale, x0, y1, z0, uScale, 0f, lr, lg, lb, botAO, botAO, topAO)
        pushTri(list, x1, y0, z0, 0f, vScale, x0, y1, z0, uScale, 0f, x1, y1, z0, 0f, 0f, lr, lg, lb, botAO, topAO, topAO)
        pushTri(list, x1, y0, z1, 0f, vScale, x1, y0, z0, uScale, vScale, x1, y1, z0, uScale, 0f, lr, lg, lb, botAO, botAO, topAO)
        pushTri(list, x1, y0, z1, 0f, vScale, x1, y1, z0, uScale, 0f, x1, y1, z1, 0f, 0f, lr, lg, lb, botAO, topAO, topAO)
        pushTri(list, x0, y0, z0, 0f, vScale, x0, y0, z1, uScale, vScale, x0, y1, z1, uScale, 0f, lr, lg, lb, botAO, botAO, topAO)
        pushTri(list, x0, y0, z0, 0f, vScale, x0, y1, z1, uScale, 0f, x0, y1, z0, 0f, 0f, lr, lg, lb, botAO, topAO, topAO)
        pushTri(list, x0, y1, z1, 0f, vScale, x1, y1, z1, uScale, vScale, x1, y1, z0, uScale, 0f, lr, lg, lb, topAO, topAO, topAO)
        pushTri(list, x0, y1, z1, 0f, vScale, x1, y1, z0, uScale, 0f, x0, y1, z0, 0f, 0f, lr, lg, lb, topAO, topAO, topAO)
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
        var rx = -fz; var ry = 0f; var rz = fx
        var rLen = hypot(rx, rz)
        if (rLen < 1e-4f) {
            rx = 1f; ry = 0f; rz = 0f; rLen = 1f
        }
        rx /= rLen; rz /= rLen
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
        quad(a01, b01, b11, a11, topAO, topAO, topAO, topAO)
        quad(a10, b10, b00, a00, botAO, botAO, botAO, botAO)
        quad(a10, a11, b11, b10, botAO, topAO, topAO, botAO)
        quad(b00, b01, a01, a00, botAO, topAO, topAO, botAO)
        quad(a00, a01, a11, a10, botAO, topAO, topAO, botAO)
        quad(b10, b11, b01, b00, botAO, topAO, topAO, botAO)
    }

    /**
     * Smooth organic lofted tube along an arbitrary 3D curved spine in the YZ plane (with X symmetry).
     * Each ring defines center (cx, cy, cz), lateral half-width rx, perpendicular half-height rPerp (in YZ),
     * optional top-vs-bottom asymmetry (rTopScale), and per-ring sRGB color tint.
     * Produces silky smooth finite-difference normals & subtle anatomical underside AO!
     */
    private fun addLoftedYZSpine(
        list: FloatList,
        cx: FloatArray,
        cy: FloatArray,
        cz: FloatArray,
        rx: FloatArray,
        rPerp: FloatArray,
        rCol: FloatArray,
        gCol: FloatArray,
        bCol: FloatArray,
        segs: Int = 14,
        capStart: Boolean = true,
        capEnd: Boolean = true,
        aoStrength: Float = 0.24f,
        rTopScale: FloatArray? = null,
        blazeStrength: FloatArray? = null
    ) {
        val n = cy.size
        val px = Array(n) { FloatArray(segs + 1) }
        val py = Array(n) { FloatArray(segs + 1) }
        val pz = Array(n) { FloatArray(segs + 1) }
        val nx = Array(n) { FloatArray(segs + 1) }
        val ny = Array(n) { FloatArray(segs + 1) }
        val nz = Array(n) { FloatArray(segs + 1) }

        // Tangent along spine -> perpendicular normal in YZ plane (pointing generally upward/dorsal)
        val upY = FloatArray(n)
        val upZ = FloatArray(n)
        for (i in 0 until n) {
            val i0 = max(0, i - 1)
            val i1 = min(n - 1, i + 1)
            val ty = cy[i1] - cy[i0]
            val tz = cz[i1] - cz[i0]
            val len = max(1e-5f, hypot(ty, tz))
            // Perpendicular to (0, ty, tz) rotated 90 deg in YZ: (0, tz, -ty)
            var uy = tz / len
            var uz = -ty / len
            // Ensure consistent dorsal-up orientation when spine goes forward (+Z) or down (-Y)
            if (uy < -0.65f && abs(tz) > abs(ty)) {
                uy = -uy; uz = -uz
            }
            upY[i] = uy; upZ[i] = uz
        }

        for (i in 0 until n) {
            val topSc = rTopScale?.get(i) ?: 1f
            for (s in 0..segs) {
                val a = (s.toFloat() / segs) * TWO_PI
                val ca = cos(a) // lateral X
                val sa = sin(a) // dorsal (+1) / ventral (-1)
                val perpR = rPerp[i] * if (sa > 0f) topSc else 1f
                px[i][s] = cx[i] + ca * rx[i]
                py[i][s] = cy[i] + sa * perpR * upY[i]
                pz[i][s] = cz[i] + sa * perpR * upZ[i]
            }
        }

        for (i in 0 until n) {
            val iPrev = max(0, i - 1)
            val iNext = min(n - 1, i + 1)
            for (s in 0..segs) {
                val sPrev = (s - 1 + segs) % segs
                val sNext = (s + 1) % segs
                val ux = px[i][sNext] - px[i][sPrev]
                val uy = py[i][sNext] - py[i][sPrev]
                val uz = pz[i][sNext] - pz[i][sPrev]
                val vx = px[iNext][s] - px[iPrev][s]
                val vy = py[iNext][s] - py[iPrev][s]
                val vz = pz[iNext][s] - pz[iPrev][s]
                // Outward normal: u x v
                var nnx = uy * vz - uz * vy
                var nny = uz * vx - ux * vz
                var nnz = ux * vy - uy * vx
                // Ensure normal points outward from ring center
                val dx = px[i][s] - cx[i]; val dy = py[i][s] - cy[i]; val dz = pz[i][s] - cz[i]
                if (nnx * dx + nny * dy + nnz * dz < 0f) {
                    nnx = -nnx; nny = -nny; nnz = -nnz
                }
                val l = max(1e-5f, sqrt(nnx * nnx + nny * nny + nnz * nnz))
                nx[i][s] = nnx / l; ny[i][s] = nny / l; nz[i][s] = nnz / l
            }
        }

        fun pushV(i: Int, s: Int) {
            val a = (s.toFloat() / segs) * TWO_PI
            val shade = (1f - aoStrength) + aoStrength * (0.5f + 0.5f * ny[i][s])
            var cr = rCol[i]; var cg = gCol[i]; var cb = bCol[i]
            val bz = blazeStrength?.get(i) ?: 0f
            if (bz > 0.01f) {
                // Crisp narrow white horse forehead star / bridge blaze along top dorsal ridge (sin(a) ~ +1)
                val ridge = max(0f, (sin(a) - 0.84f) / 0.16f) * bz
                if (ridge > 0f) {
                    val m = (ridge * ridge).coerceIn(0f, 1f)
                    cr = cr + (1.42f - cr) * m
                    cg = cg + (1.40f - cg) * m
                    cb = cb + (1.36f - cb) * m
                }
            }
            val u = (s.toFloat() / segs) * 1.4f
            val v = i.toFloat() / max(1, n - 1)
            list.pushVertex(
                px[i][s], py[i][s], pz[i][s],
                nx[i][s], ny[i][s], nz[i][s],
                u, v,
                lin(cr) * shade, lin(cg) * shade, lin(cb) * shade
            )
        }

        for (i in 0 until n - 1) {
            for (s in 0 until segs) {
                pushV(i, s); pushV(i + 1, s); pushV(i + 1, s + 1)
                pushV(i, s); pushV(i + 1, s + 1); pushV(i, s + 1)
            }
        }

        if (capStart) {
            val lr = lin(rCol[0]); val lg = lin(gCol[0]); val lb = lin(bCol[0])
            val ty = cy[1] - cy[0]; val tz = cz[1] - cz[0]
            val l = max(1e-5f, hypot(ty, tz))
            val cny = -ty / l; val cnz = -tz / l
            val sh = (1f - aoStrength) + aoStrength * (0.5f + 0.5f * cny)
            for (s in 0 until segs) {
                list.pushVertex(cx[0], cy[0], cz[0], 0f, cny, cnz, 0.5f, 0.5f, lr * sh, lg * sh, lb * sh)
                list.pushVertex(px[0][s + 1], py[0][s + 1], pz[0][s + 1], 0f, cny, cnz, 0.5f, 0.5f, lr * sh, lg * sh, lb * sh)
                list.pushVertex(px[0][s], py[0][s], pz[0][s], 0f, cny, cnz, 0.5f, 0.5f, lr * sh, lg * sh, lb * sh)
            }
        }
        if (capEnd) {
            val k = n - 1
            val lr = lin(rCol[k]); val lg = lin(gCol[k]); val lb = lin(bCol[k])
            val ty = cy[k] - cy[k - 1]; val tz = cz[k] - cz[k - 1]
            val l = max(1e-5f, hypot(ty, tz))
            val cny = ty / l; val cnz = tz / l
            val sh = (1f - aoStrength) + aoStrength * (0.5f + 0.5f * cny)
            for (s in 0 until segs) {
                list.pushVertex(cx[k], cy[k], cz[k], 0f, cny, cnz, 0.5f, 0.5f, lr * sh, lg * sh, lb * sh)
                list.pushVertex(px[k][s], py[k][s], pz[k][s], 0f, cny, cnz, 0.5f, 0.5f, lr * sh, lg * sh, lb * sh)
                list.pushVertex(px[k][s + 1], py[k][s + 1], pz[k][s + 1], 0f, cny, cnz, 0.5f, 0.5f, lr * sh, lg * sh, lb * sh)
            }
        }
    }

    /** Smooth vertical lofted profile (for anatomical horse legs, coachman cape-coat, bulging wine barrels & hats). */
    private fun addLoftedVertical(
        list: FloatList,
        yArr: FloatArray,
        cxArr: FloatArray,
        czArr: FloatArray,
        rxArr: FloatArray,
        rzArr: FloatArray,
        rArr: FloatArray,
        gArr: FloatArray,
        bArr: FloatArray,
        segs: Int = 12,
        capBot: Boolean = false,
        capTop: Boolean = true,
        aoStrength: Float = 0.22f
    ) {
        val n = yArr.size
        val px = Array(n) { FloatArray(segs + 1) }
        val py = Array(n) { FloatArray(segs + 1) }
        val pz = Array(n) { FloatArray(segs + 1) }
        val nx = Array(n) { FloatArray(segs + 1) }
        val ny = Array(n) { FloatArray(segs + 1) }
        val nz = Array(n) { FloatArray(segs + 1) }

        for (i in 0 until n) {
            for (s in 0..segs) {
                val a = (s.toFloat() / segs) * TWO_PI
                px[i][s] = cxArr[i] + cos(a) * rxArr[i]
                py[i][s] = yArr[i]
                pz[i][s] = czArr[i] + sin(a) * rzArr[i]
            }
        }
        for (i in 0 until n) {
            val iPrev = max(0, i - 1)
            val iNext = min(n - 1, i + 1)
            for (s in 0..segs) {
                val sPrev = (s - 1 + segs) % segs
                val sNext = (s + 1) % segs
                val ux = px[i][sNext] - px[i][sPrev]
                val uy = py[i][sNext] - py[i][sPrev]
                val uz = pz[i][sNext] - pz[i][sPrev]
                val vx = px[iNext][s] - px[iPrev][s]
                val vy = py[iNext][s] - py[iPrev][s]
                val vz = pz[iNext][s] - pz[iPrev][s]
                var nnx = vy * uz - vz * uy
                var nny = vz * ux - vx * uz
                var nnz = vx * uy - vy * ux
                val dx = px[i][s] - cxArr[i]; val dz = pz[i][s] - czArr[i]
                if (nnx * dx + nnz * dz < 0f) {
                    nnx = -nnx; nny = -nny; nnz = -nnz
                }
                val l = max(1e-5f, sqrt(nnx * nnx + nny * nny + nnz * nnz))
                nx[i][s] = nnx / l; ny[i][s] = nny / l; nz[i][s] = nnz / l
            }
        }
        fun pushV(i: Int, s: Int) {
            val shade = (1f - aoStrength) + aoStrength * (0.5f + 0.5f * ny[i][s])
            val u = s.toFloat() / segs
            val v = 1f - i.toFloat() / max(1, n - 1)
            list.pushVertex(
                px[i][s], py[i][s], pz[i][s],
                nx[i][s], ny[i][s], nz[i][s],
                u, v,
                lin(rArr[i]) * shade, lin(gArr[i]) * shade, lin(bArr[i]) * shade
            )
        }
        for (i in 0 until n - 1) {
            for (s in 0 until segs) {
                pushV(i, s); pushV(i + 1, s + 1); pushV(i, s + 1)
                pushV(i, s); pushV(i + 1, s); pushV(i + 1, s + 1)
            }
        }
        if (capTop) {
            val k = n - 1
            val lr = lin(rArr[k]); val lg = lin(gArr[k]); val lb = lin(bArr[k])
            for (s in 0 until segs) {
                list.pushVertex(cxArr[k], yArr[k], czArr[k], 0f, 1f, 0f, 0.5f, 0.5f, lr, lg, lb)
                list.pushVertex(px[k][s + 1], py[k][s + 1], pz[k][s + 1], 0f, 1f, 0f, 0.5f, 0.5f, lr, lg, lb)
                list.pushVertex(px[k][s], py[k][s], pz[k][s], 0f, 1f, 0f, 0.5f, 0.5f, lr, lg, lb)
            }
        }
        if (capBot) {
            val lr = lin(rArr[0]) * 0.80f; val lg = lin(gArr[0]) * 0.80f; val lb = lin(bArr[0]) * 0.80f
            for (s in 0 until segs) {
                list.pushVertex(cxArr[0], yArr[0], czArr[0], 0f, -1f, 0f, 0.5f, 0.5f, lr, lg, lb)
                list.pushVertex(px[0][s], py[0][s], pz[0][s], 0f, -1f, 0f, 0.5f, 0.5f, lr, lg, lb)
                list.pushVertex(px[0][s + 1], py[0][s + 1], pz[0][s + 1], 0f, -1f, 0f, 0.5f, 0.5f, lr, lg, lb)
            }
        }
    }

    /** Smooth ellipsoid for sculpted joints, coachman head, curved hubs, mane/tail locks & cargo sacks. */
    private fun addEllipsoid(
        list: FloatList,
        cx: Float, cy: Float, cz: Float,
        rx: Float, ry: Float, rz: Float,
        r: Float, g: Float, b: Float,
        segs: Int = 12,
        rings: Int = 8,
        aoStrength: Float = 0.24f,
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

    /** Smooth vertical cylinder (for lanterns, barrels, hats, collars & axles). */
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

    /** Horizontal X-axis cylinder (for wheel hubs & rolled roof tarpaulin). */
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

            list.pushVertex(x1, cy, cz, 1f, 0f, 0f, 0.5f, 0.5f, lr * 0.96f, lg * 0.96f, lb * 0.96f)
            list.pushVertex(x1, y1, z1, 1f, 0f, 0f, 0.5f + c1 * 0.5f, 0.5f + s1 * 0.5f, lr * ao1, lg * ao1, lb * ao1)
            list.pushVertex(x1, y0, z0, 1f, 0f, 0f, 0.5f + c0 * 0.5f, 0.5f + s0 * 0.5f, lr * ao0, lg * ao0, lb * ao0)

            list.pushVertex(x0, cy, cz, -1f, 0f, 0f, 0.5f, 0f, lr * 0.96f, lg * 0.96f, lb * 0.96f)
            list.pushVertex(x0, y0, z0, -1f, 0f, 0f, 0.5f + c0 * 0.5f, 0.5f + s0 * 0.5f, lr * ao0, lg * ao0, lb * ao0)
            list.pushVertex(x0, y1, z1, -1f, 0f, 0f, 0.5f + c1 * 0.5f, 0.5f + s1 * 0.5f, lr * ao1, lg * ao1, lb * ao1)
        }
    }

    /** Curved multi-segment iron C-scroll leaf spring (authentic 19th-century European coach suspension!). */
    private fun addCScrollSpring(
        list: FloatList,
        sx: Float,
        axleY: Float, axleZ: Float,
        dirZ: Float, // +1 curving forward, -1 curving backward
        height: Float, reach: Float
    ) {
        val pts = arrayOf(
            floatArrayOf(axleY, axleZ),
            floatArrayOf(axleY + height * 0.14f, axleZ + dirZ * reach * 0.62f),
            floatArrayOf(axleY + height * 0.52f, axleZ + dirZ * reach * 1.00f),
            floatArrayOf(axleY + height * 0.88f, axleZ + dirZ * reach * 0.78f),
            floatArrayOf(axleY + height * 1.00f, axleZ + dirZ * reach * 0.34f)
        )
        for (i in 0 until pts.size - 1) {
            val thick = 0.022f - i * 0.002f
            addStrut(list, sx, pts[i][0], pts[i][1], sx, pts[i + 1][0], pts[i + 1][1], thick, 0.014f, 0.36f, 0.36f, 0.40f)
        }
        // Leather thoroughbrace strap hanging down from scroll tip to coach body sill
        addStrut(
            list,
            sx, pts.last()[0], pts.last()[1],
            sx * 0.95f, axleY + height * 0.42f, axleZ + dirZ * reach * 0.12f,
            0.018f, 0.010f, 0.48f, 0.34f, 0.24f
        )
    }

    /** Ornate hexagonal brass carriage lantern with finial chimney, bevelled amber glass & warm candle glow! */
    private fun addOrnateBrassLantern(list: FloatList, x: Float, y: Float, z: Float, scale: Float = 1f) {
        // Lower brass base cup & finial pendant
        addCylinderY(list, x, y - 0.135f * scale, z, 0.012f * scale, 0.036f * scale, 0.048f * scale, 0.96f, 0.78f, 0.34f, segs = 6, capTop = true, capBot = true)
        addCylinderY(list, x, y - 0.088f * scale, z, 0.048f * scale, 0.052f * scale, 0.022f * scale, 1.04f, 0.86f, 0.40f, segs = 6, capTop = true, capBot = true)
        // Warm glowing amber hexagonal glass chamber
        addCylinderY(list, x, y - 0.066f * scale, z, 0.044f * scale, 0.048f * scale, 0.132f * scale, 1.54f, 1.22f, 0.56f, segs = 6, capTop = false, capBot = false, botAO = 0.98f, topAO = 1.08f)
        // 6 slender brass corner muntins framing the glowing glass
        for (i in 0 until 6) {
            val a = (i / 6f) * TWO_PI
            val mx = x + cos(a) * 0.049f * scale
            val mz = z + sin(a) * 0.049f * scale
            addStrut(list, mx, y - 0.068f * scale, mz, mx, y + 0.068f * scale, mz, 0.005f * scale, 0.005f * scale, 0.92f, 0.74f, 0.32f)
        }
        // Tiered brass pagoda roof cap + ventilator chimney + brass ball finial
        addCylinderY(list, x, y + 0.066f * scale, z, 0.058f * scale, 0.028f * scale, 0.040f * scale, 1.06f, 0.88f, 0.40f, segs = 6, capTop = true, capBot = true)
        addCylinderY(list, x, y + 0.106f * scale, z, 0.024f * scale, 0.032f * scale, 0.026f * scale, 0.94f, 0.76f, 0.34f, segs = 6, capTop = true)
        addEllipsoid(list, x, y + 0.142f * scale, z, 0.015f * scale, 0.015f * scale, 0.015f * scale, 1.18f, 0.98f, 0.46f, segs = 6, rings = 4)
    }

    /** True hollow spoked carriage wheel: forged iron tire + oak felloe rim + radial spokes + brass-capped hub! */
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

            val oy0 = cy + c0 * outerR; val oz0 = cz + s0 * outerR
            val oy1 = cy + c1 * outerR; val oz1 = cz + s1 * outerR
            list.pushVertex(x0, oy0, oz0, 0f, c0, s0, 0f, 0f, ironLr * ao0, ironLg * ao0, ironLb * ao0)
            list.pushVertex(x1, oy0, oz0, 0f, c0, s0, 1f, 0f, ironLr * ao0, ironLg * ao0, ironLb * ao0)
            list.pushVertex(x1, oy1, oz1, 0f, c1, s1, 1f, 1f, ironLr * ao1, ironLg * ao1, ironLb * ao1)
            list.pushVertex(x0, oy0, oz0, 0f, c0, s0, 0f, 0f, ironLr * ao0, ironLg * ao0, ironLb * ao0)
            list.pushVertex(x1, oy1, oz1, 0f, c1, s1, 1f, 1f, ironLr * ao1, ironLg * ao1, ironLb * ao1)
            list.pushVertex(x0, oy1, oz1, 0f, c1, s1, 0f, 1f, ironLr * ao1, ironLg * ao1, ironLb * ao1)

            val iy0 = cy + c0 * innerWoodR; val iz0 = cz + s0 * innerWoodR
            val iy1 = cy + c1 * innerWoodR; val iz1 = cz + s1 * innerWoodR
            val inAo = 0.72f
            list.pushVertex(x0, iy0, iz0, 0f, -c0, -s0, 0f, 0f, woodLr * inAo, woodLg * inAo, woodLb * inAo)
            list.pushVertex(x1, iy1, iz1, 0f, -c1, -s1, 1f, 1f, woodLr * inAo, woodLg * inAo, woodLb * inAo)
            list.pushVertex(x1, iy0, iz0, 0f, -c0, -s0, 1f, 0f, woodLr * inAo, woodLg * inAo, woodLb * inAo)
            list.pushVertex(x0, iy0, iz0, 0f, -c0, -s0, 0f, 0f, woodLr * inAo, woodLg * inAo, woodLb * inAo)
            list.pushVertex(x0, iy1, iz1, 0f, -c1, -s1, 0f, 1f, woodLr * inAo, woodLg * inAo, woodLb * inAo)
            list.pushVertex(x1, iy1, iz1, 0f, -c1, -s1, 1f, 1f, woodLr * inAo, woodLg * inAo, woodLb * inAo)

            val my0 = cy + c0 * ironInnerR; val mz0 = cz + s0 * ironInnerR
            val my1 = cy + c1 * ironInnerR; val mz1 = cz + s1 * ironInnerR
            for (side in 0..1) {
                val fx = if (side == 0) x1 else x0
                val nx = if (side == 0) 1f else -1f
                list.pushVertex(fx, iy0, iz0, nx, 0f, 0f, 0.2f, 0.2f, woodLr * ao0, woodLg * ao0, woodLb * ao0)
                list.pushVertex(fx, my0, mz0, nx, 0f, 0f, 0.8f, 0.2f, woodLr * ao0, woodLg * ao0, woodLb * ao0)
                list.pushVertex(fx, my1, mz1, nx, 0f, 0f, 0.8f, 0.8f, woodLr * ao1, woodLg * ao1, woodLb * ao1)
                list.pushVertex(fx, iy0, iz0, nx, 0f, 0f, 0.2f, 0.2f, woodLr * ao0, woodLg * ao0, woodLb * ao0)
                list.pushVertex(fx, my1, mz1, nx, 0f, 0f, 0.8f, 0.8f, woodLr * ao1, woodLg * ao1, woodLb * ao1)
                list.pushVertex(fx, iy1, iz1, nx, 0f, 0f, 0.2f, 0.8f, woodLr * ao1, woodLg * ao1, woodLb * ao1)

                list.pushVertex(fx, my0, mz0, nx, 0f, 0f, 0.2f, 0.2f, ironLr * ao0, ironLg * ao0, ironLb * ao0)
                list.pushVertex(fx, oy0, oz0, nx, 0f, 0f, 0.8f, 0.2f, ironLr * ao0, ironLg * ao0, ironLb * ao0)
                list.pushVertex(fx, oy1, oz1, nx, 0f, 0f, 0.8f, 0.8f, ironLr * ao1, ironLg * ao1, ironLb * ao1)
                list.pushVertex(fx, my0, mz0, nx, 0f, 0f, 0.2f, 0.2f, ironLr * ao0, ironLg * ao0, ironLb * ao0)
                list.pushVertex(fx, oy1, oz1, nx, 0f, 0f, 0.8f, 0.8f, ironLr * ao1, ironLg * ao1, ironLb * ao1)
                list.pushVertex(fx, my1, mz1, nx, 0f, 0f, 0.2f, 0.8f, ironLr * ao1, ironLg * ao1, ironLb * ao1)
            }
        }

        val spokeHalfT = outerR * 0.042f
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

    // 2. Stagecoach Dark Timber Undercarriage, C-Scroll Springs, Roof Gallery, Iron Steps & Caped Coachman
    private fun buildStagecoachWoodMesh(): FloatArray {
        val list = FloatList(16384)
        // Heavy axles, fifth-wheel turntable & curved swan-neck undercarriage reach beams
        addBox(list, 0f, FRONT_WHEEL_R, FRONT_WHEEL_Z, WHEEL_TRACK_X * 2f + 0.04f, 0.065f, 0.075f, 0.84f, 0.78f, 0.72f)
        addBox(list, 0f, REAR_WHEEL_R, REAR_WHEEL_Z, WHEEL_TRACK_X * 2f + 0.04f, 0.075f, 0.085f, 0.84f, 0.78f, 0.72f)
        addCylinderY(list, 0f, 0.31f, FRONT_WHEEL_Z, 0.22f, 0.22f, 0.042f, 0.44f, 0.44f, 0.48f, segs = 12, capTop = true)
        addBox(list, 0f, 0.37f, FRONT_WHEEL_Z, 0.78f, 0.068f, 0.13f, 0.88f, 0.82f, 0.76f)
        // Twin curved swan-neck reach perch rails
        for (sx in floatArrayOf(-0.14f, 0.14f)) {
            addStrut(list, sx, 0.37f, FRONT_WHEEL_Z, sx, 0.42f, 0.24f, 0.024f, 0.026f, 0.74f, 0.68f, 0.62f)
            addStrut(list, sx, 0.42f, 0.24f, sx, 0.42f, -0.32f, 0.024f, 0.026f, 0.74f, 0.68f, 0.62f)
            addStrut(list, sx, 0.42f, -0.32f, sx, 0.39f, REAR_WHEEL_Z, 0.024f, 0.026f, 0.74f, 0.68f, 0.62f)
        }
        // Front hitch bolster (exact pivot anchor at z = +0.78 meeting horse shafts)
        addBox(list, 0f, 0.42f, CARRIAGE_HITCH_Z, 0.56f, 0.065f, 0.075f, 0.72f, 0.66f, 0.60f)
        addStrut(list, -0.24f, 0.42f, CARRIAGE_HITCH_Z, -0.34f, 0.36f, FRONT_WHEEL_Z, 0.025f, 0.025f, 0.74f, 0.68f, 0.62f)
        addStrut(list, 0.24f, 0.42f, CARRIAGE_HITCH_Z, 0.34f, 0.36f, FRONT_WHEEL_Z, 0.025f, 0.025f, 0.74f, 0.68f, 0.62f)

        // Authentic curved multi-segment forged-iron C-scroll springs at all 4 corners!
        for (sx in floatArrayOf(-0.37f, 0.37f)) {
            addCScrollSpring(list, sx, axleY = 0.36f, axleZ = FRONT_WHEEL_Z, dirZ = 1f, height = 0.26f, reach = 0.22f)
            addCScrollSpring(list, sx, axleY = 0.41f, axleZ = REAR_WHEEL_Z, dirZ = -1f, height = 0.30f, reach = 0.26f)
        }

        // Coachman's sculpted front driving box, angled footboard, side iron armrests & curved leather splasher dashboard
        addBox(list, 0f, 0.80f, 0.80f, 0.74f, 0.22f, 0.36f, 0.84f, 0.74f, 0.64f)
        addStrut(list, -0.34f, 0.68f, 0.94f, -0.34f, 0.59f, 1.08f, 0.024f, 0.022f, 0.76f, 0.66f, 0.56f)
        addStrut(list, 0.34f, 0.68f, 0.94f, 0.34f, 0.59f, 1.08f, 0.024f, 0.022f, 0.76f, 0.66f, 0.56f)
        addBox(list, 0f, 0.62f, 1.00f, 0.70f, 0.048f, 0.22f, 0.80f, 0.70f, 0.60f)
        // Curved dashboard & iron side grip rails flanking the driver's seat
        for (sx in floatArrayOf(-0.35f, 0.35f)) {
            addStrut(list, sx, 0.62f, 1.09f, sx, 0.91f, 1.05f, 0.018f, 0.018f, 0.38f, 0.38f, 0.42f)
            addStrut(list, sx, 0.92f, 0.68f, sx, 1.04f, 0.74f, 0.014f, 0.014f, 0.38f, 0.38f, 0.42f)
            addStrut(list, sx, 1.04f, 0.74f, sx, 1.02f, 0.94f, 0.014f, 0.014f, 0.38f, 0.38f, 0.42f)
            addStrut(list, sx, 1.02f, 0.94f, sx, 0.90f, 0.96f, 0.014f, 0.014f, 0.38f, 0.38f, 0.42f)
            // Scrolled iron lantern mount brackets
            addStrut(list, sx * 1.15f, 1.00f, 0.64f, sx * 1.32f, 1.08f, 0.70f, 0.014f, 0.014f, 0.36f, 0.36f, 0.40f)
        }
        addBox(list, 0f, 0.79f, 1.07f, 0.70f, 0.26f, 0.042f, 0.64f, 0.54f, 0.46f)

        // Rear leather-covered coach luggage boot + ornate curved iron boarding steps
        addBox(list, 0f, 0.78f, -0.84f, 0.76f, 0.34f, 0.28f, 0.68f, 0.56f, 0.46f)
        for (sx in floatArrayOf(-1f, 1f)) {
            addBox(list, sx * 0.47f, 0.36f, 0.02f, 0.14f, 0.028f, 0.22f, 0.38f, 0.38f, 0.42f)
            addStrut(list, sx * 0.40f, 0.54f, 0.09f, sx * 0.47f, 0.36f, 0.09f, 0.013f, 0.013f, 0.38f, 0.38f, 0.42f)
            addStrut(list, sx * 0.40f, 0.54f, -0.05f, sx * 0.47f, 0.36f, -0.05f, 0.013f, 0.013f, 0.38f, 0.38f, 0.42f)
        }

        // Forged-iron roof luggage gallery with corner finials
        for (sx in floatArrayOf(-0.37f, 0.37f)) {
            addBox(list, sx, 1.59f, -0.08f, 0.024f, 0.024f, 1.10f, 0.38f, 0.38f, 0.42f)
            addBox(list, sx, 1.53f, -0.08f, 0.018f, 0.018f, 1.10f, 0.38f, 0.38f, 0.42f)
            for (pz in floatArrayOf(-0.62f, -0.32f, -0.02f, 0.28f, 0.46f)) {
                addBox(list, sx, 1.52f, pz, 0.022f, 0.14f, 0.022f, 0.38f, 0.38f, 0.42f)
            }
        }
        addBox(list, 0f, 1.59f, -0.62f, 0.76f, 0.024f, 0.024f, 0.38f, 0.38f, 0.42f)
        addBox(list, 0f, 1.53f, -0.62f, 0.76f, 0.018f, 0.018f, 0.38f, 0.38f, 0.42f)

        // Anatomically sculpted seated European coachman (tiered caped greatcoat, seated legs/boots, bent arms, silk top hat!)
        addCoachmanDarkGarment(list, seatY = 0.91f, seatZ = 0.80f, topHat = true)
        return list.toTrimmedArray()
    }

    // 3. Stagecoach Painted Livery Body (true curved tumblehome coach hull, window frames & crowned arched roof -> tinted!)
    private fun buildStagecoachLiveryMesh(): FloatArray {
        val list = FloatList(12288)
        // Curved tumblehome lower coach tub: 4 smoothly flaring tiers from narrow sculpted rocker sill up to beltline!
        val tubY = floatArrayOf(0.50f, 0.62f, 0.78f, 0.96f)
        val tubW = floatArrayOf(0.70f, 0.82f, 0.91f, 0.95f)
        val tubD = floatArrayOf(1.06f, 1.22f, 1.33f, 1.37f)
        val tubAO = floatArrayOf(0.70f, 0.82f, 0.94f, 1.02f)
        val lr = lin(1.0f); val lg = lin(1.0f); val lb = lin(1.0f)
        val cz = -0.04f

        for (i in 0 until tubY.size - 1) {
            val y0 = tubY[i]; val y1 = tubY[i + 1]
            val hw0 = tubW[i] * 0.5f; val hw1 = tubW[i + 1] * 0.5f
            val hd0 = tubD[i] * 0.5f; val hd1 = tubD[i + 1] * 0.5f
            val a0 = tubAO[i]; val a1 = tubAO[i + 1]
            // +X right tumblehome wall
            pushTri(list, hw0, y0, cz + hd0, 0f, 1f, hw0, y0, cz - hd0, 1f, 1f, hw1, y1, cz - hd1, 1f, 0f, lr, lg, lb, a0, a0, a1)
            pushTri(list, hw0, y0, cz + hd0, 0f, 1f, hw1, y1, cz - hd1, 1f, 0f, hw1, y1, cz + hd1, 0f, 0f, lr, lg, lb, a0, a1, a1)
            // -X left tumblehome wall
            pushTri(list, -hw0, y0, cz - hd0, 0f, 1f, -hw0, y0, cz + hd0, 1f, 1f, -hw1, y1, cz + hd1, 1f, 0f, lr, lg, lb, a0, a0, a1)
            pushTri(list, -hw0, y0, cz - hd0, 0f, 1f, -hw1, y1, cz + hd1, 1f, 0f, -hw1, y1, cz - hd1, 0f, 0f, lr, lg, lb, a0, a1, a1)
            // +Z front curved bulkhead
            pushTri(list, -hw0, y0, cz + hd0, 0f, 1f, hw0, y0, cz + hd0, 1f, 1f, hw1, y1, cz + hd1, 1f, 0f, lr, lg, lb, a0, a0, a1)
            pushTri(list, -hw0, y0, cz + hd0, 0f, 1f, hw1, y1, cz + hd1, 1f, 0f, -hw1, y1, cz + hd1, 0f, 0f, lr, lg, lb, a0, a1, a1)
            // -Z rear curved bulkhead
            pushTri(list, hw0, y0, cz - hd0, 0f, 1f, -hw0, y0, cz - hd0, 1f, 1f, -hw1, y1, cz - hd1, 1f, 0f, lr, lg, lb, a0, a0, a1)
            pushTri(list, hw0, y0, cz - hd0, 0f, 1f, -hw1, y1, cz - hd1, 1f, 0f, hw1, y1, cz - hd1, 0f, 0f, lr, lg, lb, a0, a1, a1)
        }
        // Bottom floor pan of lower coach tub
        addBox(list, 0f, 0.51f, cz, 0.70f, 0.03f, 1.06f, 0.76f, 0.76f, 0.76f)

        // Sculpted raised side door panels (subtle embossed coaching bevel)
        for (sx in floatArrayOf(-0.468f, 0.468f)) {
            addBox(list, sx, 0.76f, 0.0f, 0.025f, 0.30f, 0.50f, 0.94f, 0.94f, 0.94f, botAO = 0.84f, topAO = 1.02f)
        }

        // Upper cabin sculpted corner pillars, door jambs & window mullions (framing 3 recessed side windows!)
        val postY = 1.19f; val postH = 0.46f
        for (sx in floatArrayOf(-0.445f, 0.445f)) {
            addBox(list, sx, postY, 0.59f, 0.088f, postH, 0.11f, 0.98f, 0.98f, 0.98f)
            addBox(list, sx, postY, 0.24f, 0.072f, postH, 0.078f, 0.98f, 0.98f, 0.98f)
            addBox(list, sx, postY, -0.26f, 0.072f, postH, 0.078f, 0.98f, 0.98f, 0.98f)
            addBox(list, sx, postY, -0.66f, 0.088f, postH, 0.11f, 0.98f, 0.98f, 0.98f)
            // Slim vertical window muntins dividing center door window into dual Victorian panes
            addBox(list, sx * 0.96f, postY, -0.01f, 0.024f, postH * 0.88f, 0.024f, 0.90f, 0.90f, 0.90f)
        }
        // Solid front & rear upper bulkheads (leaving a framed rear oval/rectangular lookout window)
        addBox(list, 0f, postY, 0.60f, 0.84f, postH, 0.07f, 0.96f, 0.96f, 0.96f)
        addBox(list, -0.32f, postY, -0.67f, 0.24f, postH, 0.07f, 0.96f, 0.96f, 0.96f)
        addBox(list, 0.32f, postY, -0.67f, 0.24f, postH, 0.07f, 0.96f, 0.96f, 0.96f)
        addBox(list, 0f, 1.00f, -0.67f, 0.46f, 0.10f, 0.07f, 0.96f, 0.96f, 0.96f)
        // Upper window cornice valance molding
        addBox(list, 0f, 1.41f, -0.04f, 0.96f, 0.075f, 1.42f, 0.94f, 0.94f, 0.94f)

        // Gracefully crowned arched coach roof (8 longitudinal curved strips)
        val archSegs = 8
        val roofZ0 = -0.78f; val roofZ1 = 0.70f
        val roofHalfW = 0.50f
        val baseY = 1.43f; val crownH = 0.125f
        val rLr = lin(0.74f); val rLg = lin(0.74f); val rLb = lin(0.74f)
        for (i in 0 until archSegs) {
            val t0 = -1f + (2f * i) / archSegs
            val t1 = -1f + (2f * (i + 1)) / archSegs
            val x0 = t0 * roofHalfW; val x1 = t1 * roofHalfW
            val y0 = baseY + crownH * (1f - t0 * t0)
            val y1 = baseY + crownH * (1f - t1 * t1)
            val ao0 = 0.86f + 0.18f * (1f - t0 * t0)
            val ao1 = 0.86f + 0.18f * (1f - t1 * t1)
            pushTri(list, x0, y0, roofZ1, 0f, 1f, x1, y1, roofZ1, 1f, 1f, x1, y1, roofZ0, 1f, 0f, rLr, rLg, rLb, ao0, ao1, ao1)
            pushTri(list, x0, y0, roofZ1, 0f, 1f, x1, y1, roofZ0, 1f, 0f, x0, y0, roofZ0, 0f, 0f, rLr, rLg, rLb, ao0, ao1, ao0)
            pushTri(list, 0f, baseY, roofZ1, 0.5f, 1f, x1, y1, roofZ1, 1f, 0f, x0, y0, roofZ1, 0f, 0f, rLr, rLg, rLb, 0.88f, ao1, ao0)
            pushTri(list, 0f, baseY, roofZ0, 0.5f, 1f, x0, y0, roofZ0, 0f, 0f, x1, y1, roofZ0, 1f, 0f, rLr, rLg, rLb, 0.88f, ao0, ao1)
        }
        return list.toTrimmedArray()
    }

    // 4. Stagecoach Untinted Trim: Multi-Pane Windows, Burgundy Curtains, Brass Trim, Hexagonal Lanterns, Trunks & Coachman Details
    private fun buildStagecoachTrimMesh(): FloatArray {
        val list = FloatList(10240)
        // Recessed sky-reflecting coach glass panes (left, right, and rear window)
        addBox(list, 0f, 1.19f, -0.04f, 0.85f, 0.37f, 1.24f, r = 0.38f, g = 0.52f, b = 0.66f, botAO = 0.72f, topAO = 1.14f)
        // Subtle pleated burgundy velvet interior window curtains peeking inside side windows!
        for (sx in floatArrayOf(-0.432f, 0.432f)) {
            for (cz in floatArrayOf(0.50f, 0.16f, -0.18f, -0.56f)) {
                addBox(list, sx, 1.22f, cz, 0.016f, 0.30f, 0.068f, r = 0.62f, g = 0.18f, b = 0.22f, botAO = 0.78f, topAO = 1.00f)
            }
        }

        // Gleaming brass beltline molding, lower rocker trim, roof cornice pinstripe & curved door handles
        addBox(list, 0f, 0.96f, -0.04f, 0.985f, 0.042f, 1.40f, r = 1.14f, g = 0.94f, b = 0.46f)
        addBox(list, 0f, 1.415f, -0.04f, 0.985f, 0.026f, 1.44f, r = 1.10f, g = 0.90f, b = 0.44f)
        for (sx in floatArrayOf(-0.495f, 0.495f)) {
            addBox(list, sx, 0.90f, 0.16f, 0.030f, 0.024f, 0.090f, r = 1.24f, g = 1.04f, b = 0.50f)
            // Gold coaching crest medallion centered on each door
            addEllipsoid(list, sx * 0.968f, 0.76f, 0.0f, 0.012f, 0.056f, 0.048f, r = 1.18f, g = 0.96f, b = 0.44f, segs = 10, rings = 6)
        }

        // Twin ornate hexagonal brass & warm-amber glowing coach lanterns flanking the front box!
        for (sx in floatArrayOf(-0.46f, 0.46f)) {
            addOrnateBrassLantern(list, sx, 1.18f, 0.70f, scale = 1.05f)
        }

        // Strapped tan & chestnut leather travel trunks + brass corners/clasps + rolled canvas tarpaulin on roof gallery!
        addBox(list, -0.04f, 1.63f, -0.26f, 0.52f, 0.22f, 0.38f, r = 0.64f, g = 0.42f, b = 0.24f)
        addBox(list, -0.18f, 1.63f, -0.26f, 0.032f, 0.232f, 0.392f, r = 0.40f, g = 0.26f, b = 0.16f)
        addBox(list, 0.10f, 1.63f, -0.26f, 0.032f, 0.232f, 0.392f, r = 0.40f, g = 0.26f, b = 0.16f)
        addBox(list, -0.04f, 1.64f, -0.06f, 0.055f, 0.075f, 0.022f, r = 1.18f, g = 0.96f, b = 0.46f)

        addBox(list, 0.10f, 1.61f, 0.15f, 0.38f, 0.18f, 0.28f, r = 0.48f, g = 0.32f, b = 0.20f)
        addBox(list, 0.10f, 1.61f, 0.15f, 0.392f, 0.030f, 0.292f, r = 1.10f, g = 0.90f, b = 0.44f)
        // Rolled pale canvas weather tarpaulin strapped across rear roof rack
        addCylinderX(list, 0f, 1.62f, -0.54f, 0.072f, 0.64f, r = 0.88f, g = 0.83f, b = 0.72f, segs = 10)

        // Quilted burgundy-leather coachman bench cushion + coachman face/cravat/buttons/gloves/reins & coach whip!
        addBox(list, 0f, 0.93f, 0.80f, 0.66f, 0.068f, 0.30f, r = 0.68f, g = 0.26f, b = 0.24f)
        addCoachmanFaceAndReins(list, seatY = 0.91f, seatZ = 0.80f, isStagecoach = true)
        return list.toTrimmedArray()
    }

    // 5. Covered Merchant / Supply Wagon: Flared Slatted Oak Box, Exposed Ash Hoops, Tailgate Chains, Iron-Banded Barrels & Wagoner
    private fun buildCoveredWagonWoodMesh(): FloatArray {
        val list = FloatList(16384)
        // Heavy axles, bolster & reach undercarriage
        addBox(list, 0f, FRONT_WHEEL_R, FRONT_WHEEL_Z, WHEEL_TRACK_X * 2f + 0.04f, 0.070f, 0.080f, 0.72f, 0.64f, 0.54f)
        addBox(list, 0f, REAR_WHEEL_R, REAR_WHEEL_Z, WHEEL_TRACK_X * 2f + 0.04f, 0.080f, 0.090f, 0.72f, 0.64f, 0.54f)
        addBox(list, 0f, 0.37f, FRONT_WHEEL_Z, 0.82f, 0.080f, 0.14f, 0.76f, 0.68f, 0.58f)
        addBox(list, 0f, 0.40f, 0.0f, 0.14f, 0.080f, 1.24f, 0.74f, 0.66f, 0.56f)
        addBox(list, 0f, 0.42f, CARRIAGE_HITCH_Z, 0.56f, 0.065f, 0.075f, 0.68f, 0.60f, 0.52f)
        addStrut(list, -0.24f, 0.42f, CARRIAGE_HITCH_Z, -0.34f, 0.37f, FRONT_WHEEL_Z, 0.025f, 0.025f, 0.68f, 0.60f, 0.52f)
        addStrut(list, 0.24f, 0.42f, CARRIAGE_HITCH_Z, 0.34f, 0.37f, FRONT_WHEEL_Z, 0.025f, 0.025f, 0.68f, 0.60f, 0.52f)

        // Sturdy oak plank wagon floor bed + flared slatted Conestoga side walls (3 individual plank tiers flaring outward!)
        addBox(list, 0f, 0.52f, -0.02f, 0.90f, 0.14f, 1.78f, 0.92f, 0.84f, 0.74f)
        for (side in floatArrayOf(-1f, 1f)) {
            // 3 gently flared oak side boards
            addBox(list, side * 0.44f, 0.64f, -0.06f, 0.052f, 0.11f, 1.68f, 0.90f, 0.82f, 0.72f)
            addBox(list, side * 0.465f, 0.76f, -0.06f, 0.052f, 0.11f, 1.70f, 0.94f, 0.86f, 0.76f)
            addBox(list, side * 0.49f, 0.88f, -0.06f, 0.056f, 0.11f, 1.72f, 0.96f, 0.88f, 0.78f)
            // Vertical oak side ribs & forged-iron tie cleat brackets
            for (pz in floatArrayOf(-0.82f, -0.44f, -0.06f, 0.32f, 0.68f)) {
                addStrut(list, side * 0.45f, 0.54f, pz, side * 0.515f, 0.95f, pz, 0.024f, 0.024f, 0.72f, 0.62f, 0.52f)
                addBox(list, side * 0.51f, 0.60f, pz, 0.022f, 0.055f, 0.045f, 0.36f, 0.36f, 0.40f)
            }
        }
        // Slatted rear drop tailgate + twin forged-iron retaining chains + front wagoner bench & footboard
        addBox(list, 0f, 0.68f, -0.89f, 0.92f, 0.12f, 0.052f, 0.86f, 0.76f, 0.66f)
        addBox(list, 0f, 0.82f, -0.90f, 0.96f, 0.12f, 0.052f, 0.90f, 0.80f, 0.70f)
        for (side in floatArrayOf(-1f, 1f)) {
            addStrut(list, side * 0.48f, 0.90f, -0.78f, side * 0.46f, 0.84f, -0.91f, 0.012f, 0.012f, 0.36f, 0.36f, 0.40f)
        }
        addBox(list, 0f, 0.84f, 0.76f, 0.92f, 0.075f, 0.30f, 0.90f, 0.82f, 0.72f)
        addBox(list, 0f, 0.65f, 0.96f, 0.86f, 0.055f, 0.20f, 0.82f, 0.74f, 0.64f)

        // Exposed bent-ash wooden canopy hoops visible cleanly inside the front & rear canvas arches!
        for (hz in floatArrayOf(-0.87f, 0.55f)) {
            val hSegs = 10
            for (ia in 0 until hSegs) {
                val a0 = (ia.toFloat() / hSegs) * PI.toFloat()
                val a1 = ((ia + 1).toFloat() / hSegs) * PI.toFloat()
                val x0 = cos(a0) * 0.48f; val y0 = 0.92f + sin(a0) * 0.55f
                val x1 = cos(a1) * 0.48f; val y1 = 0.92f + sin(a1) * 0.55f
                addStrut(list, x0, y0, hz, x1, y1, hz, 0.017f, 0.017f, 0.78f, 0.66f, 0.52f)
            }
        }

        // Bulging stave-profiled oak wine barrels with dark forged-iron hoops + cross-braced cargo crates!
        fun addWineBarrel(bx: Float, by: Float, bz: Float, rad: Float, h: Float) {
            val yArr = floatArrayOf(by, by + h * 0.22f, by + h * 0.50f, by + h * 0.78f, by + h)
            val cxA = FloatArray(5) { bx }; val czA = FloatArray(5) { bz }
            val rArr = floatArrayOf(rad * 0.84f, rad * 0.96f, rad * 1.02f, rad * 0.96f, rad * 0.84f)
            val cR = floatArrayOf(0.70f, 0.78f, 0.82f, 0.78f, 0.72f)
            val cG = floatArrayOf(0.56f, 0.64f, 0.68f, 0.64f, 0.58f)
            val cB = floatArrayOf(0.42f, 0.48f, 0.52f, 0.48f, 0.44f)
            addLoftedVertical(list, yArr, cxA, czA, rArr, rArr, cR, cG, cB, segs = 12, capBot = false, capTop = true)
            // Twin iron barrel hoops
            addCylinderY(list, bx, by + h * 0.16f, bz, rad * 0.97f, rad * 0.99f, 0.028f, 0.34f, 0.34f, 0.38f, segs = 12, capTop = false)
            addCylinderY(list, bx, by + h * 0.76f, bz, rad * 0.99f, rad * 0.97f, 0.028f, 0.34f, 0.34f, 0.38f, segs = 12, capTop = false)
        }
        addWineBarrel(-0.21f, 0.59f, -0.58f, rad = 0.175f, h = 0.40f)
        addWineBarrel(0.19f, 0.59f, -0.60f, rad = 0.165f, h = 0.38f)
        // Cross-braced timber cargo crates
        addBox(list, -0.15f, 0.77f, -0.14f, 0.38f, 0.35f, 0.38f, 0.96f, 0.84f, 0.68f)
        addBox(list, 0.20f, 0.75f, -0.06f, 0.32f, 0.32f, 0.34f, 0.88f, 0.76f, 0.62f)
        // Forged iron lantern hook on front right stake
        addStrut(list, 0.49f, 0.92f, 0.64f, 0.53f, 1.24f, 0.66f, 0.013f, 0.013f, 0.36f, 0.36f, 0.40f)

        // Anatomically sculpted seated European wagoner (caped coat/vest, seated boots, curled-brim slouch hat!)
        addCoachmanDarkGarment(list, seatY = 0.88f, seatZ = 0.76f, topHat = false)
        return list.toTrimmedArray()
    }

    // 6. Covered Wagon Sculpted Hooped Canvas Canopy (ribbed Conestoga arched canvas hood + plump grain sacks -> tinted!)
    private fun buildCoveredWagonCanvasMesh(): FloatArray {
        val list = FloatList(10240)
        val archSegs = 12
        val zSteps = 10
        val z0 = -0.89f; val z1 = 0.57f
        val halfW = 0.505f
        val baseY = 0.92f
        val archH = 0.58f

        fun canopyPoint(uFrac: Float, zFrac: Float): FloatArray {
            val ang = uFrac * PI.toFloat()
            val z = z0 + (z1 - z0) * zFrac
            // 5 wooden hoop ribs along Z create realistic taut ridge & sag scallops!
            val ribWave = abs(sin(zFrac * 4.0f * PI.toFloat()))
            val sag = 1f - 0.038f * ribWave
            val endFlare = 1f + 0.052f * (2f * zFrac - 1f) * (2f * zFrac - 1f)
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
                pushTri(list, p00[0], p00[1], p00[2], zf0 * 2f, uf0, p01[0], p01[1], p01[2], zf1 * 2f, uf0, p11[0], p11[1], p11[2], zf1 * 2f, uf1, lr, lg, lb, ao0, ao0, ao1)
                pushTri(list, p00[0], p00[1], p00[2], zf0 * 2f, uf0, p11[0], p11[1], p11[2], zf1 * 2f, uf1, p10[0], p10[1], p10[2], zf0 * 2f, uf1, lr, lg, lb, ao0, ao1, ao1)
            }
        }

        for (ia in 0 until archSegs) {
            val uf0 = ia.toFloat() / archSegs
            val uf1 = (ia + 1).toFloat() / archSegs
            val f0 = canopyPoint(uf0, 1.0f)
            val f1 = canopyPoint(uf1, 1.0f)
            pushTri(list, 0f, baseY + 0.04f, z1, 0.5f, 1f, f0[0], f0[1], f0[2], uf0, 0f, f1[0], f1[1], f1[2], uf1, 0f, lr * 0.88f, lg * 0.88f, lb * 0.88f, 0.78f, 0.94f, 0.94f)
            val b0 = canopyPoint(uf0, 0.0f)
            val b1 = canopyPoint(uf1, 0.0f)
            val in0x = b0[0] * 0.76f; val in0y = baseY + (b0[1] - baseY) * 0.76f
            val in1x = b1[0] * 0.76f; val in1y = baseY + (b1[1] - baseY) * 0.76f
            pushTri(list, b0[0], b0[1], z0, uf0, 0f, b1[0], b1[1], z0, uf1, 0f, in1x, in1y, z0, uf1, 0.3f, lr * 0.85f, lg * 0.85f, lb * 0.85f, 0.92f, 0.92f, 0.74f)
            pushTri(list, b0[0], b0[1], z0, uf0, 0f, in1x, in1y, z0, uf1, 0.3f, in0x, in0y, z0, uf0, 0.3f, lr * 0.85f, lg * 0.85f, lb * 0.85f, 0.92f, 0.74f, 0.74f)
        }

        // Stacked plump burlap grain & wool sacks visible inside the open rear arch
        addEllipsoid(list, 0.02f, 0.88f, -0.40f, 0.22f, 0.15f, 0.20f, 0.86f, 0.78f, 0.64f, segs = 10, rings = 6, rollRad = 0.16f)
        addEllipsoid(list, -0.18f, 1.02f, -0.26f, 0.18f, 0.13f, 0.17f, 0.82f, 0.74f, 0.60f, segs = 10, rings = 6, rollRad = -0.22f)
        return list.toTrimmedArray()
    }

    // 7. Covered Wagon Trim: Hexagonal Hanging Brass Lantern, Hemp Lash Ropes, Seat Blanket & Wagoner Face/Reins/Whip
    private fun buildCoveredWagonTrimMesh(): FloatArray {
        val list = FloatList(8192)
        // Swinging ornate hexagonal brass lantern hanging from front right iron hook
        addOrnateBrassLantern(list, 0.53f, 1.13f, 0.66f, scale = 0.95f)

        // Taut hemp tie-down ropes lashing the scalloped canvas hood down to the wooden wagon cleats!
        for (side in floatArrayOf(-1f, 1f)) {
            val zPts = floatArrayOf(-0.82f, -0.44f, -0.06f, 0.32f, 0.56f)
            for (k in 0 until zPts.size - 1) {
                addStrut(list, side * 0.515f, 0.94f, zPts[k], side * 0.51f, 0.62f, (zPts[k] + zPts[k + 1]) * 0.5f, 0.008f, 0.008f, 0.84f, 0.74f, 0.56f)
                addStrut(list, side * 0.51f, 0.62f, (zPts[k] + zPts[k + 1]) * 0.5f, side * 0.515f, 0.94f, zPts[k + 1], 0.008f, 0.008f, 0.84f, 0.74f, 0.56f)
            }
        }

        // Woven terracotta wool seat blanket + sculpted wagoner face/neckerchief/gloves/reins & whip!
        addBox(list, 0f, 0.89f, 0.76f, 0.68f, 0.048f, 0.28f, r = 0.68f, g = 0.34f, b = 0.26f)
        addCoachmanFaceAndReins(list, seatY = 0.88f, seatZ = 0.76f, isStagecoach = false)
        return list.toTrimmedArray()
    }

    // 8. Heavy Open-Bed Freight Cargo Wagon ("화물 마차"): Staked Oak Flatbed, Iron-Hooped Wine Casks, Cross-Braced Crates, Bundled Timber & Wagoner
    private fun buildCargoWagonWoodMesh(): FloatArray {
        val list = FloatList(18432)
        // Heavy reinforced freight axles, bolster, reach beam & forged iron C-scroll rear helper springs
        addBox(list, 0f, FRONT_WHEEL_R, FRONT_WHEEL_Z, WHEEL_TRACK_X * 2f + 0.06f, 0.076f, 0.086f, 0.70f, 0.62f, 0.52f)
        addBox(list, 0f, REAR_WHEEL_R, REAR_WHEEL_Z, WHEEL_TRACK_X * 2f + 0.06f, 0.088f, 0.096f, 0.70f, 0.62f, 0.52f)
        addBox(list, 0f, 0.37f, FRONT_WHEEL_Z, 0.84f, 0.085f, 0.15f, 0.74f, 0.66f, 0.56f)
        addBox(list, 0f, 0.40f, -0.02f, 0.16f, 0.085f, 1.32f, 0.72f, 0.64f, 0.54f)
        addBox(list, 0f, 0.42f, CARRIAGE_HITCH_Z, 0.58f, 0.068f, 0.078f, 0.68f, 0.60f, 0.52f)
        addStrut(list, -0.25f, 0.42f, CARRIAGE_HITCH_Z, -0.35f, 0.37f, FRONT_WHEEL_Z, 0.026f, 0.026f, 0.68f, 0.60f, 0.52f)
        addStrut(list, 0.25f, 0.42f, CARRIAGE_HITCH_Z, 0.35f, 0.37f, FRONT_WHEEL_Z, 0.026f, 0.026f, 0.68f, 0.60f, 0.52f)
        for (side in floatArrayOf(-1f, 1f)) {
            addCScrollSpring(list, side * 0.42f, REAR_WHEEL_R + 0.03f, REAR_WHEEL_Z, dirZ = -1f, height = 0.24f, reach = 0.24f)
            // Heavy oak underside cross-bearers supporting the freight deck
            addBox(list, side * 0.36f, 0.46f, -0.04f, 0.075f, 0.075f, 1.78f, 0.76f, 0.66f, 0.54f)
        }

        // Broad heavy-plank oak freight flatbed + open-stake slatted cargo side-rails!
        addBox(list, 0f, 0.53f, -0.04f, 0.96f, 0.12f, 1.88f, 0.90f, 0.80f, 0.68f)
        for (side in floatArrayOf(-1f, 1f)) {
            // Lower solid oak kick-board + two open-spaced cargo containment side slats
            addBox(list, side * 0.465f, 0.64f, -0.10f, 0.052f, 0.12f, 1.66f, 0.88f, 0.78f, 0.66f)
            addBox(list, side * 0.480f, 0.79f, -0.10f, 0.046f, 0.085f, 1.66f, 0.93f, 0.84f, 0.72f)
            addBox(list, side * 0.495f, 0.93f, -0.10f, 0.046f, 0.085f, 1.66f, 0.95f, 0.86f, 0.74f)
            // 5 tall iron-strapped cargo stake posts rising above the side rails with rope tie-cleats!
            for (pz in floatArrayOf(-0.90f, -0.50f, -0.10f, 0.30f, 0.66f)) {
                addStrut(list, side * 0.46f, 0.53f, pz, side * 0.51f, 1.05f, pz, 0.028f, 0.028f, 0.70f, 0.58f, 0.46f)
                addBox(list, side * 0.51f, 0.61f, pz, 0.024f, 0.060f, 0.048f, 0.34f, 0.36f, 0.40f)
                addBox(list, side * 0.515f, 0.98f, pz, 0.030f, 0.045f, 0.048f, 0.34f, 0.36f, 0.40f)
            }
        }
        // Slatted rear freight tailgate + twin forged-iron drop chains + elevated front wagoner seat & headboard
        addBox(list, 0f, 0.66f, -0.94f, 0.94f, 0.12f, 0.052f, 0.84f, 0.74f, 0.62f)
        addBox(list, 0f, 0.82f, -0.95f, 0.96f, 0.11f, 0.052f, 0.88f, 0.78f, 0.66f)
        addBox(list, 0f, 0.78f, 0.56f, 0.94f, 0.42f, 0.058f, 0.82f, 0.72f, 0.60f) // Cargo bulkhead behind wagoner
        for (side in floatArrayOf(-1f, 1f)) {
            addStrut(list, side * 0.49f, 0.96f, -0.82f, side * 0.47f, 0.84f, -0.95f, 0.013f, 0.013f, 0.34f, 0.36f, 0.40f)
        }
        addBox(list, 0f, 0.84f, 0.76f, 0.94f, 0.075f, 0.30f, 0.90f, 0.80f, 0.68f)
        addBox(list, 0f, 0.65f, 0.96f, 0.86f, 0.055f, 0.20f, 0.82f, 0.72f, 0.62f)

        // Helper: Bulging stave-profiled oak cargo barrel with twin dark forged-iron hoops!
        fun addCargoBarrel(bx: Float, by: Float, bz: Float, rad: Float, h: Float) {
            val yArr = floatArrayOf(by, by + h * 0.22f, by + h * 0.50f, by + h * 0.78f, by + h)
            val cxA = FloatArray(5) { bx }; val czA = FloatArray(5) { bz }
            val rArr = floatArrayOf(rad * 0.84f, rad * 0.96f, rad * 1.03f, rad * 0.96f, rad * 0.84f)
            val cR = floatArrayOf(0.68f, 0.78f, 0.84f, 0.78f, 0.70f)
            val cG = floatArrayOf(0.54f, 0.62f, 0.68f, 0.62f, 0.56f)
            val cB = floatArrayOf(0.40f, 0.46f, 0.50f, 0.46f, 0.42f)
            addLoftedVertical(list, yArr, cxA, czA, rArr, rArr, cR, cG, cB, segs = 12, capBot = false, capTop = true)
            addCylinderY(list, bx, by + h * 0.16f, bz, rad * 0.97f, rad * 0.99f, 0.030f, 0.32f, 0.34f, 0.38f, segs = 12, capTop = false)
            addCylinderY(list, bx, by + h * 0.76f, bz, rad * 0.99f, rad * 0.97f, 0.030f, 0.32f, 0.34f, 0.38f, segs = 12, capTop = false)
        }

        // Helper: Cross-braced wooden shipping crate with corner framing battens & iron edge bands!
        fun addFramedCrate(cx: Float, cy: Float, cz: Float, w: Float, h: Float, d: Float, r: Float, g: Float, b: Float) {
            addBox(list, cx, cy, cz, w * 0.92f, h * 0.92f, d * 0.92f, r, g, b)
            // Outer top & bottom hardwood frame rails
            addBox(list, cx, cy - h * 0.44f, cz, w, h * 0.12f, d, r * 0.82f, g * 0.82f, b * 0.82f)
            addBox(list, cx, cy + h * 0.44f, cz, w, h * 0.12f, d, r * 0.86f, g * 0.86f, b * 0.86f)
            // Diagonal cross-brace slat on visible outer sides
            addStrut(list, cx - w * 0.46f, cy - h * 0.42f, cz - d * 0.46f, cx - w * 0.46f, cy + h * 0.42f, cz + d * 0.46f, 0.022f, 0.022f, r * 0.84f, g * 0.84f, b * 0.84f)
            addStrut(list, cx + w * 0.46f, cy - h * 0.42f, cz + d * 0.46f, cx + w * 0.46f, cy + h * 0.42f, cz - d * 0.46f, 0.022f, 0.022f, r * 0.84f, g * 0.84f, b * 0.84f)
        }

        // 1) Rear Heavy Freight Tier: Large upright oak wine cask + cradled horizontal ale barrel on timber chocks!
        addCargoBarrel(-0.22f, 0.59f, -0.66f, rad = 0.195f, h = 0.48f)
        // Cradled horizontal wine barrel at rear right
        addCylinderX(list, 0.21f, 0.78f, -0.66f, radius = 0.165f, width = 0.38f, r = 0.78f, g = 0.62f, b = 0.46f, segs = 12)
        addCylinderX(list, 0.09f, 0.78f, -0.66f, radius = 0.172f, width = 0.028f, r = 0.32f, g = 0.34f, b = 0.38f, segs = 12)
        addCylinderX(list, 0.33f, 0.78f, -0.66f, radius = 0.172f, width = 0.028f, r = 0.32f, g = 0.34f, b = 0.38f, segs = 12)

        // 2) Mid-Bed Stacked Cross-Braced Timber Shipping Crates (piled cleanly 2 tiers high!)
        addFramedCrate(-0.18f, 0.80f, -0.14f, 0.44f, 0.42f, 0.46f, 0.96f, 0.84f, 0.66f)
        addFramedCrate(0.22f, 0.78f, -0.08f, 0.38f, 0.38f, 0.42f, 0.88f, 0.74f, 0.58f)
        addFramedCrate(-0.08f, 1.18f, -0.16f, 0.38f, 0.34f, 0.38f, 0.94f, 0.82f, 0.64f)

        // 3) Forward Crate & Bundled Hewn Oak Timber Logs resting neatly behind the bulkhead!
        addFramedCrate(-0.19f, 0.78f, 0.32f, 0.40f, 0.38f, 0.36f, 0.90f, 0.78f, 0.62f)
        // 3 stacked round oak logs strapped along right forward side
        for (logOff in arrayOf(0.14f to 0.68f, 0.30f to 0.68f, 0.22f to 0.81f)) {
            addStrut(list, logOff.first, logOff.second, 0.12f, logOff.first, logOff.second, 0.52f, 0.068f, 0.068f, 0.74f, 0.58f, 0.42f)
        }

        // Forged iron lantern hook on front right stake
        addStrut(list, 0.50f, 0.95f, 0.66f, 0.55f, 1.26f, 0.68f, 0.014f, 0.014f, 0.34f, 0.36f, 0.40f)
        // Exact same anatomically sculpted seated European wagoner!
        addCoachmanDarkGarment(list, seatY = 0.88f, seatZ = 0.76f, topHat = false)
        return list.toTrimmedArray()
    }

    // 9. Cargo Wagon Tinted Freight Load: Plump Cinched Burlap Grain/Spice Sacks, Cloth Bales & Corner Tarp (tinted per wagon!)
    private fun buildCargoWagonLoadMesh(): FloatArray {
        val list = FloatList(6144)
        // Plump grain/flour/wool sacks nestled atop the crates and barrels (naturally slumped silhouettes!)
        addEllipsoid(list, 0.22f, 1.07f, -0.10f, 0.19f, 0.13f, 0.22f, 0.96f, 0.92f, 0.84f, segs = 12, rings = 7, rollRad = 0.18f)
        addEllipsoid(list, 0.18f, 1.21f, -0.22f, 0.16f, 0.11f, 0.18f, 0.92f, 0.88f, 0.80f, segs = 12, rings = 7, rollRad = -0.24f)
        addEllipsoid(list, -0.14f, 1.41f, -0.18f, 0.18f, 0.11f, 0.16f, 0.98f, 0.94f, 0.86f, segs = 12, rings = 7, rollRad = 0.10f)
        // Bound dyed trade cloth bale resting atop the forward crate
        addBox(list, -0.18f, 1.08f, 0.30f, 0.36f, 0.22f, 0.32f, 0.94f, 0.90f, 0.84f, botAO = 0.82f, topAO = 1.04f)
        // Rolled canvas weather tarpaulin strapped cleanly along the left cargo rail
        addStrut(list, -0.45f, 1.04f, -0.55f, -0.45f, 1.04f, 0.35f, 0.068f, 0.068f, 0.92f, 0.88f, 0.80f)
        // Tied burlap sack tucked behind the horizontal barrel
        addEllipsoid(list, 0.18f, 1.02f, -0.64f, 0.16f, 0.11f, 0.17f, 0.90f, 0.86f, 0.78f, segs = 10, rings = 6, rollRad = -0.15f)
        return list.toTrimmedArray()
    }

    // 10. Cargo Wagon Trim: Criss-Cross Hemp Cargo Lash Ropes, Hanging Brass Lantern, Brass Crate Plates & Wagoner Face/Reins
    private fun buildCargoWagonTrimMesh(): FloatArray {
        val list = FloatList(8192)
        // Swinging ornate hexagonal brass lantern hanging from front right iron hook
        addOrnateBrassLantern(list, 0.55f, 1.15f, 0.68f, scale = 0.96f)

        // Criss-crossing taut hemp cargo lash-ropes securing the stacked crates, barrels & sacks to the side cleats!
        val ropeR = 0.86f; val ropeG = 0.74f; val ropeB = 0.52f
        val zCl = floatArrayOf(-0.88f, -0.50f, -0.10f, 0.30f)
        for (i in 0 until zCl.size - 1) {
            val za = zCl[i]; val zb = zCl[i + 1]
            val zMid = (za + zb) * 0.5f
            val peakY = if (i == 1) 1.52f else 1.24f
            // Over-the-top diagonal lashings from left cleat -> cargo crest -> right cleat
            addStrut(list, -0.50f, 0.96f, za, 0.0f, peakY, zMid, 0.011f, 0.011f, ropeR, ropeG, ropeB)
            addStrut(list, 0.0f, peakY, zMid, 0.50f, 0.96f, zb, 0.011f, 0.011f, ropeR, ropeG, ropeB)
            addStrut(list, 0.50f, 0.96f, za, 0.0f, peakY, zMid, 0.011f, 0.011f, ropeR, ropeG, ropeB)
            addStrut(list, 0.0f, peakY, zMid, -0.50f, 0.96f, zb, 0.011f, 0.011f, ropeR, ropeG, ropeB)
        }
        // Brass bale straps & barrel tap spigot accents
        addBox(list, -0.18f, 1.08f, 0.30f, 0.37f, 0.23f, 0.032f, 1.12f, 0.92f, 0.44f)
        addBox(list, 0.21f, 0.78f, -0.84f, 0.042f, 0.042f, 0.065f, 1.18f, 0.96f, 0.46f)

        // Woven cargo-master seat blanket + exact same sculpted wagoner face/neckerchief/gloves/reins & whip!
        addBox(list, 0f, 0.89f, 0.76f, 0.70f, 0.048f, 0.28f, r = 0.58f, g = 0.38f, b = 0.22f)
        addCoachmanFaceAndReins(list, seatY = 0.88f, seatZ = 0.76f, isStagecoach = false)
        return list.toTrimmedArray()
    }

    /**
     * Ultra-detailed seated European Coachman / Wagoner:
     * Tailored lofted coat torso, double layered Victorian shoulder capes, seated anatomical thighs/knees/shins/boots,
     * articulated bent upper arms + elbows + forearms + cuffs, mustache/hair, and curved-brim silk top hat or slouch hat!
     */
    private fun addCoachmanDarkGarment(list: FloatList, seatY: Float, seatZ: Float, topHat: Boolean) {
        val coatR = if (topHat) 0.36f else 0.52f
        val coatG = if (topHat) 0.38f else 0.44f
        val coatB = if (topHat) 0.44f else 0.36f

        // 1. Anatomically lofted seated coachman torso (broad chest, slight seated waist cinch, flared lap coat tails)
        val tY = floatArrayOf(seatY + 0.01f, seatY + 0.09f, seatY + 0.17f, seatY + 0.24f, seatY + 0.29f, seatY + 0.315f)
        val tCx = FloatArray(6) { 0f }
        val tCz = floatArrayOf(seatZ + 0.01f, seatZ + 0.004f, seatZ, seatZ + 0.006f, seatZ + 0.004f, seatZ)
        val tRx = floatArrayOf(0.138f, 0.118f, 0.122f, 0.136f, 0.128f, 0.062f)
        val tRz = floatArrayOf(0.108f, 0.092f, 0.094f, 0.098f, 0.088f, 0.056f)
        val cR = FloatArray(6) { coatR * (0.86f + it * 0.03f) }
        val cG = FloatArray(6) { coatG * (0.86f + it * 0.03f) }
        val cB = FloatArray(6) { coatB * (0.86f + it * 0.03f) }
        addLoftedVertical(list, tY, tCx, tCz, tRx, tRz, cR, cG, cB, segs = 14, capBot = false, capTop = true)

        // 2. Signature tiered Victorian coachman shoulder cape (double draped wool mantle!)
        val capeY = floatArrayOf(seatY + 0.165f, seatY + 0.215f, seatY + 0.265f, seatY + 0.298f)
        val capeRx = floatArrayOf(0.168f, 0.160f, 0.146f, 0.092f)
        val capeRz = floatArrayOf(0.124f, 0.116f, 0.104f, 0.078f)
        val capeR = floatArrayOf(coatR * 0.92f, coatR * 0.98f, coatR * 1.04f, coatR * 1.00f)
        val capeG = floatArrayOf(coatG * 0.92f, coatG * 0.98f, coatG * 1.04f, coatG * 1.00f)
        val capeB = floatArrayOf(coatB * 0.92f, coatB * 0.98f, coatB * 1.04f, coatB * 1.00f)
        addLoftedVertical(list, capeY, FloatArray(4) { 0f }, FloatArray(4) { seatZ - 0.004f }, capeRx, capeRz, capeR, capeG, capeB, segs = 16, capBot = false, capTop = true)
        // Turned upright coat collar framing the neck
        addCylinderY(list, 0f, seatY + 0.285f, seatZ - 0.008f, 0.062f, 0.066f, 0.042f, coatR * 0.94f, coatG * 0.94f, coatB * 0.94f, segs = 12, capTop = false)

        // 3. Anatomically sculpted seated legs: thighs -> rounded knees -> calves/shins -> shaped forward-toed leather boots!
        for (side in floatArrayOf(-1f, 1f)) {
            val sx = side * 0.072f
            // Seated thigh sloping slightly forward across bench edge
            addStrut(list, sx, seatY + 0.04f, seatZ + 0.02f, sx * 1.06f, seatY + 0.00f, seatZ + 0.19f, 0.042f, 0.040f, 0.42f, 0.39f, 0.36f)
            // Rounded knee cap
            addEllipsoid(list, sx * 1.06f, seatY - 0.005f, seatZ + 0.195f, 0.040f, 0.040f, 0.042f, 0.42f, 0.39f, 0.36f, segs = 8, rings = 6)
            // Lower shin / tall leather riding boot shaft angling down to footboard
            addStrut(list, sx * 1.06f, seatY - 0.01f, seatZ + 0.195f, sx * 1.02f, seatY - 0.24f, seatZ + 0.205f, 0.032f, 0.034f, 0.28f, 0.24f, 0.22f)
            // Shaped forward-toed leather riding boot resting on footboard
            addEllipsoid(list, sx * 1.02f, seatY - 0.255f, seatZ + 0.240f, 0.032f, 0.026f, 0.056f, 0.26f, 0.22f, 0.20f, segs = 10, rings = 6)

            // 4. Articulated bent arms: deltoid cap -> upper arm -> bent elbow -> forearm -> turned coat cuff!
            val shX = side * 0.140f; val shY = seatY + 0.265f; val shZ = seatZ + 0.005f
            val elX = side * 0.155f; val elY = seatY + 0.155f; val elZ = seatZ + 0.075f
            val wrX = side * 0.092f; val wrY = seatY + 0.165f; val wrZ = seatZ + 0.225f
            addEllipsoid(list, shX, shY, shZ, 0.042f, 0.042f, 0.042f, coatR, coatG, coatB, segs = 8, rings = 6)
            addStrut(list, shX, shY, shZ, elX, elY, elZ, 0.032f, 0.032f, coatR * 0.96f, coatG * 0.96f, coatB * 0.96f)
            addEllipsoid(list, elX, elY, elZ, 0.033f, 0.033f, 0.033f, coatR * 0.94f, coatG * 0.94f, coatB * 0.94f, segs = 8, rings = 5)
            addStrut(list, elX, elY, elZ, wrX, wrY, wrZ, 0.027f, 0.027f, coatR * 0.94f, coatG * 0.94f, coatB * 0.94f)
            // Turned wool sleeve cuff
            addEllipsoid(list, wrX, wrY, wrZ, 0.031f, 0.031f, 0.022f, coatR * 0.84f, coatG * 0.84f, coatB * 0.84f, segs = 8, rings = 5)
        }

        // 5. Hair back-taper, sideburns & distinguished 19th-century mustache (moves with coachman head y > 1.20!)
        val headY = seatY + 0.375f
        val headZ = seatZ + 0.008f
        addEllipsoid(list, 0f, headY + 0.014f, headZ - 0.016f, 0.068f, 0.066f, 0.066f, 0.36f, 0.28f, 0.22f, segs = 10, rings = 7)
        // Mustache beneath nose
        addEllipsoid(list, 0f, headY - 0.026f, headZ + 0.066f, 0.032f, 0.011f, 0.014f, 0.34f, 0.26f, 0.20f, segs = 8, rings = 5)

        // 6. Curved-brim 19th-century Victorian silk top hat (stagecoach) or curled-brim wagoner slouch hat!
        if (topHat) {
            // Curved upturned-side silk top hat brim + tall slightly bell-crowned stove-pipe cylinder
            val brimY = headY + 0.052f
            val segs = 16
            for (i in 0 until segs) {
                val a0 = (i.toFloat() / segs) * TWO_PI
                val a1 = ((i + 1).toFloat() / segs) * TWO_PI
                val c0 = cos(a0); val s0 = sin(a0); val c1 = cos(a1); val s1 = sin(a1)
                val curl0 = (c0 * c0 - s0 * s0) * 0.014f
                val curl1 = (c1 * c1 - s1 * s1) * 0.014f
                val rIn = 0.068f; val rOut = 0.118f
                val lr = lin(0.26f); val lg = lin(0.25f); val lb = lin(0.28f)
                pushTri(list, c0 * rIn, brimY + 0.012f, headZ + s0 * rIn, 0f, 0f, c1 * rOut, brimY + 0.012f + curl1, headZ + s1 * rOut, 1f, 1f, c0 * rOut, brimY + 0.012f + curl0, headZ + s0 * rOut, 0f, 1f, lr, lg, lb)
                pushTri(list, c0 * rIn, brimY + 0.012f, headZ + s0 * rIn, 0f, 0f, c1 * rIn, brimY + 0.012f, headZ + s1 * rIn, 1f, 0f, c1 * rOut, brimY + 0.012f + curl1, headZ + s1 * rOut, 1f, 1f, lr, lg, lb)
                pushTri(list, c0 * rOut, brimY + curl0, headZ + s0 * rOut, 0f, 1f, c1 * rOut, brimY + 0.012f + curl1, headZ + s1 * rOut, 1f, 0f, c1 * rOut, brimY + curl1, headZ + s1 * rOut, 1f, 1f, lr, lg, lb, 0.85f, 0.96f, 0.85f)
                pushTri(list, c0 * rOut, brimY + curl0, headZ + s0 * rOut, 0f, 1f, c0 * rOut, brimY + 0.012f + curl0, headZ + s0 * rOut, 0f, 0f, c1 * rOut, brimY + 0.012f + curl1, headZ + s1 * rOut, 1f, 0f, lr, lg, lb, 0.85f, 0.96f, 0.96f)
            }
            // Gently flared bell-crown silk top hat
            val hY = floatArrayOf(brimY + 0.008f, brimY + 0.040f, brimY + 0.088f, brimY + 0.132f)
            val hR = floatArrayOf(0.072f, 0.068f, 0.073f, 0.080f)
            val hC = floatArrayOf(0.24f, 0.28f, 0.30f, 0.32f)
            addLoftedVertical(list, hY, FloatArray(4) { 0f }, FloatArray(4) { headZ }, hR, hR, hC, hC, floatArrayOf(0.28f, 0.31f, 0.33f, 0.36f), segs = 16, capTop = true)
        } else {
            // Curled-brim weathered brown wool wagoner slouch hat
            val brimY = headY + 0.048f
            val segs = 16
            for (i in 0 until segs) {
                val a0 = (i.toFloat() / segs) * TWO_PI
                val a1 = ((i + 1).toFloat() / segs) * TWO_PI
                val c0 = cos(a0); val s0 = sin(a0); val c1 = cos(a1); val s1 = sin(a1)
                val curl0 = (c0 * c0 - s0 * s0) * 0.012f - s0 * 0.006f
                val curl1 = (c1 * c1 - s1 * s1) * 0.012f - s1 * 0.006f
                val rIn = 0.068f; val rOut = 0.128f
                val lr = lin(0.56f); val lg = lin(0.44f); val lb = lin(0.32f)
                pushTri(list, c0 * rIn, brimY + 0.012f, headZ + s0 * rIn, 0f, 0f, c1 * rOut, brimY + 0.012f + curl1, headZ + s1 * rOut, 1f, 1f, c0 * rOut, brimY + 0.012f + curl0, headZ + s0 * rOut, 0f, 1f, lr, lg, lb)
                pushTri(list, c0 * rIn, brimY + 0.012f, headZ + s0 * rIn, 0f, 0f, c1 * rIn, brimY + 0.012f, headZ + s1 * rIn, 1f, 0f, c1 * rOut, brimY + 0.012f + curl1, headZ + s1 * rOut, 1f, 1f, lr, lg, lb)
            }
            addEllipsoid(list, 0f, brimY + 0.032f, headZ, 0.075f, 0.056f, 0.080f, 0.52f, 0.40f, 0.28f, segs = 12, rings = 7)
        }
    }

    /**
     * Ultra-detailed Coachman/Wagoner neck, sculpted human face (nose, chin, ears), cravat/neckerchief,
     * double-breasted brass coat buttons, leather driving gloves, taut leather reins & graceful wooden coach whip!
     */
    private fun addCoachmanFaceAndReins(list: FloatList, seatY: Float, seatZ: Float, isStagecoach: Boolean) {
        val headY = seatY + 0.375f
        val headZ = seatZ + 0.008f

        // 1. Cylindrical human neck & sculpted European face (tapered chin + nose bridge + ears)
        addCylinderY(list, 0f, seatY + 0.29f, headZ - 0.004f, 0.036f, 0.033f, 0.052f, 0.88f, 0.70f, 0.56f, segs = 10, capTop = false)
        addEllipsoid(list, 0f, headY, headZ, 0.064f, 0.074f, 0.068f, r = 0.92f, g = 0.74f, b = 0.60f, segs = 12, rings = 8, aoStrength = 0.18f)
        // Sculpted nose bridge & chin
        addEllipsoid(list, 0f, headY - 0.006f, headZ + 0.068f, 0.013f, 0.018f, 0.016f, r = 0.94f, g = 0.74f, b = 0.58f, segs = 6, rings = 4)
        addEllipsoid(list, 0f, headY - 0.048f, headZ + 0.048f, 0.024f, 0.020f, 0.022f, r = 0.88f, g = 0.70f, b = 0.56f, segs = 6, rings = 4)
        // Left & right human ears
        for (side in floatArrayOf(-1f, 1f)) {
            addEllipsoid(list, side * 0.062f, headY - 0.004f, headZ - 0.004f, 0.012f, 0.020f, 0.014f, r = 0.88f, g = 0.68f, b = 0.54f, segs = 6, rings = 4)
        }

        // 2. Crisp linen cravat (stagecoach) or red-ochre neckerchief (wagoner) + gleaming brass coat buttons
        if (isStagecoach) {
            addBox(list, 0f, seatY + 0.275f, seatZ + 0.088f, 0.066f, 0.072f, 0.036f, r = 0.96f, g = 0.94f, b = 0.88f)
            for (by in floatArrayOf(seatY + 0.11f, seatY + 0.16f, seatY + 0.21f)) {
                for (bx in floatArrayOf(-0.040f, 0.040f)) {
                    addEllipsoid(list, bx, by, seatZ + 0.098f, 0.011f, 0.011f, 0.009f, r = 1.24f, g = 1.02f, b = 0.44f, segs = 6, rings = 4)
                }
            }
            // Gold hatband ribbon around silk top hat
            addCylinderY(list, 0f, headY + 0.062f, headZ, 0.0735f, 0.0725f, 0.022f, r = 1.08f, g = 0.86f, b = 0.36f, segs = 14, capTop = false)
        } else {
            addEllipsoid(list, 0f, seatY + 0.285f, seatZ + 0.078f, 0.056f, 0.034f, 0.044f, r = 0.78f, g = 0.26f, b = 0.22f, segs = 8, rings = 5)
            // Leather hatband around wagoner slouch hat
            addCylinderY(list, 0f, headY + 0.058f, headZ, 0.075f, 0.074f, 0.018f, r = 0.38f, g = 0.26f, b = 0.18f, segs = 14, capTop = false)
        }

        // 3. White linen wrist cuffs + dark leather driving gloves + twin taut leather reins extending forward!
        for (side in floatArrayOf(-1f, 1f)) {
            val hx = side * 0.092f; val hy = seatY + 0.165f; val hz = seatZ + 0.242f
            addEllipsoid(list, hx, hy, hz - 0.012f, 0.024f, 0.024f, 0.016f, r = 0.92f, g = 0.90f, b = 0.84f, segs = 6, rings = 4)
            addEllipsoid(list, hx, hy, hz, 0.027f, 0.025f, 0.032f, r = 0.44f, g = 0.30f, b = 0.20f, segs = 8, rings = 5)
            // Gently draped 2-segment leather driving reins forward toward the horse terrets
            addStrut(list, hx, hy, hz, hx * 1.18f, seatY + 0.04f, seatZ + 0.44f, 0.008f, 0.008f, 0.34f, 0.22f, 0.16f)
            addStrut(list, hx * 1.18f, seatY + 0.04f, seatZ + 0.44f, side * 0.125f, 0.89f, 1.38f, 0.008f, 0.008f, 0.34f, 0.22f, 0.16f)
        }

        // 4. Graceful arched wooden European coach whip held in right hand (angled out past x > 0.20 so head-turn never bends it!)
        val wx0 = 0.112f; val wy0 = seatY + 0.165f; val wz0 = seatZ + 0.242f
        val wx1 = 0.255f; val wy1 = seatY + 0.34f;  val wz1 = seatZ + 0.40f
        val wx2 = 0.365f; val wy2 = seatY + 0.52f;  val wz2 = seatZ + 0.56f
        val wx3 = 0.415f; val wy3 = seatY + 0.61f;  val wz3 = seatZ + 0.72f
        addStrut(list, wx0, wy0, wz0, wx1, wy1, wz1, 0.010f, 0.010f, 0.62f, 0.44f, 0.28f)
        addStrut(list, wx1, wy1, wz1, wx2, wy2, wz2, 0.007f, 0.007f, 0.68f, 0.50f, 0.32f)
        // Whip lash drooping gracefully forward
        addStrut(list, wx2, wy2, wz2, wx3, wy3, wz3, 0.0045f, 0.0045f, 0.38f, 0.30f, 0.24f)
    }

    // 8. Ultra-Detailed Anatomically Sculpted European Carriage Horse Coat (tinted per-carriage via uActorTint!)
    // Standing on y=0, facing +Z: continuous lofted barrel/withers/croup, S-curved neck, sculpted horse head with blaze,
    // cupped ears, and 4 true multi-joint curved anatomical equine legs with hocks, knees, fetlocks & white socks!
    private fun buildDraftHorseCoatMesh(): FloatArray {
        val list = FloatList(24576)

        // 1. Continuous 11-ring sculpted equine body (rump/croup -> hollow lumbar back & tucked flank -> deep barrel -> high withers -> proud chest!)
        val bCx = FloatArray(11) { 0f }
        val bCz = floatArrayOf(-0.456f, -0.435f, -0.368f, -0.265f, -0.145f, -0.015f, 0.115f, 0.225f, 0.315f, 0.390f, 0.432f)
        val bCy = floatArrayOf(0.765f,  0.755f,  0.742f,  0.728f,  0.715f,  0.695f,  0.700f,  0.722f,  0.718f,  0.700f,  0.688f)
        val bRx = floatArrayOf(0.052f,  0.118f,  0.162f,  0.168f,  0.156f,  0.168f,  0.170f,  0.162f,  0.148f,  0.112f,  0.056f)
        val bRy = floatArrayOf(0.058f,  0.128f,  0.166f,  0.165f,  0.158f,  0.186f,  0.194f,  0.188f,  0.168f,  0.122f,  0.058f)
        // Top dorsal profile asymmetry: prominent high withers at index 7 (z=+0.225), sleek dip at lumbar (index 4-5), round croup at index 2!
        val bTop = floatArrayOf(0.95f,  1.05f,   1.08f,   1.02f,   0.92f,   0.88f,   0.96f,   1.12f,   1.05f,   0.92f,   0.88f)
        val bR = floatArrayOf(0.92f, 0.94f, 0.96f, 0.97f, 0.98f, 0.99f, 1.00f, 1.02f, 1.01f, 0.99f, 0.96f)
        val bG = floatArrayOf(0.90f, 0.92f, 0.94f, 0.95f, 0.96f, 0.97f, 0.98f, 1.00f, 0.99f, 0.97f, 0.94f)
        val bB = floatArrayOf(0.88f, 0.90f, 0.92f, 0.93f, 0.94f, 0.95f, 0.96f, 0.98f, 0.97f, 0.95f, 0.92f)
        addLoftedYZSpine(list, bCx, bCy, bCz, bRx, bRy, bR, bG, bB, segs = 16, capStart = true, capEnd = true, aoStrength = 0.28f, rTopScale = bTop)

        // Sculpted muscular shoulder blades & rounded hindquarters haunch cheeks blending legs cleanly into barrel!
        for (side in floatArrayOf(-1f, 1f)) {
            addEllipsoid(list, side * 0.118f, 0.665f, 0.265f, 0.068f, 0.118f, 0.098f, 0.98f, 0.96f, 0.94f, segs = 10, rings = 7, pitchRad = -0.34f)
            addEllipsoid(list, side * 0.122f, 0.675f, -0.305f, 0.072f, 0.132f, 0.122f, 0.95f, 0.93f, 0.90f, segs = 10, rings = 7, pitchRad = 0.22f)
        }

        // 2. Continuous 8-ring proud S-curved arched European carriage-horse neck (chest/withers -> arched crest -> refined throatlatch & poll!)
        val nCx = FloatArray(8) { 0f }
        val nCz = floatArrayOf(0.275f, 0.335f, 0.390f, 0.440f, 0.488f, 0.530f, 0.558f, 0.576f)
        val nCy = floatArrayOf(0.755f, 0.805f, 0.865f, 0.930f, 0.995f, 1.050f, 1.088f, 1.110f)
        val nRx = floatArrayOf(0.116f, 0.104f, 0.092f, 0.082f, 0.072f, 0.064f, 0.056f, 0.048f)
        val nRy = floatArrayOf(0.145f, 0.136f, 0.124f, 0.112f, 0.098f, 0.084f, 0.072f, 0.058f)
        val nTop = floatArrayOf(1.12f, 1.18f, 1.22f, 1.24f, 1.18f, 1.10f, 1.02f, 0.98f)
        val nR = floatArrayOf(0.99f, 1.00f, 1.01f, 1.01f, 1.00f, 0.99f, 0.98f, 0.97f)
        val nG = floatArrayOf(0.97f, 0.98f, 0.99f, 0.99f, 0.98f, 0.97f, 0.96f, 0.95f)
        val nB = floatArrayOf(0.95f, 0.96f, 0.97f, 0.97f, 0.96f, 0.95f, 0.94f, 0.93f)
        addLoftedYZSpine(list, nCx, nCy, nCz, nRx, nRy, nR, nG, nB, segs = 14, capStart = false, capEnd = true, aoStrength = 0.24f, rTopScale = nTop)

        // 3. Continuous 7-ring anatomically sculpted European horse head (poll -> forehead -> brows -> chiseled bridge -> flared nostrils -> soft muzzle!)
        val hCx = FloatArray(7) { 0f }
        val hCz = floatArrayOf(0.545f, 0.605f, 0.658f, 0.712f, 0.762f, 0.802f, 0.818f)
        val hCy = floatArrayOf(1.115f, 1.072f, 1.028f, 0.976f, 0.932f, 0.896f, 0.884f)
        val hRx = floatArrayOf(0.050f, 0.072f, 0.064f, 0.048f, 0.045f, 0.036f, 0.018f)
        val hRy = floatArrayOf(0.052f, 0.078f, 0.066f, 0.052f, 0.045f, 0.037f, 0.018f)
        val hTop = floatArrayOf(0.96f, 0.86f, 0.90f, 0.92f, 0.96f, 0.98f, 0.96f)
        // Subtle velvety darker equine muzzle shading + crisp white star/blaze down forehead & bridge of nose!
        val hR = floatArrayOf(0.98f, 1.00f, 0.99f, 0.96f, 0.88f, 0.78f, 0.72f)
        val hG = floatArrayOf(0.96f, 0.98f, 0.97f, 0.94f, 0.85f, 0.75f, 0.69f)
        val hB = floatArrayOf(0.94f, 0.96f, 0.95f, 0.92f, 0.83f, 0.73f, 0.68f)
        val hBlaze = floatArrayOf(0.0f, 0.85f, 0.95f, 0.85f, 0.45f, 0.0f, 0.0f)
        addLoftedYZSpine(list, hCx, hCy, hCz, hRx, hRy, hR, hG, hB, segs = 14, capStart = true, capEnd = true, aoStrength = 0.22f, rTopScale = hTop, blazeStrength = hBlaze)

        // Sculpted muscular jowl cheeks, orbital brow ridges, flared nostril rims & alert pointed equine ears!
        for (side in floatArrayOf(-1f, 1f)) {
            addEllipsoid(list, side * 0.054f, 1.012f, 0.605f, 0.034f, 0.048f, 0.048f, 0.96f, 0.94f, 0.92f, segs = 8, rings = 6)
            addEllipsoid(list, side * 0.055f, 1.052f, 0.648f, 0.018f, 0.016f, 0.024f, 0.98f, 0.96f, 0.94f, segs = 6, rings = 4)
            addEllipsoid(list, side * 0.036f, 0.930f, 0.772f, 0.016f, 0.015f, 0.020f, 0.78f, 0.75f, 0.72f, segs = 6, rings = 4)
            // Alert sculpted tapered equine ears angled cleanly upward & slightly forward
            addEllipsoid(list, side * 0.048f, 1.162f, 0.562f, 0.018f, 0.062f, 0.026f, 0.92f, 0.88f, 0.84f, segs = 8, rings = 6, pitchRad = -0.22f, rollRad = -side * 0.18f)
        }

        // 4. Four TRUE Multi-Joint Anatomical Curved Equine Legs (sloped forearm/knee/cannon/fetlock/pastern in front;
        //    muscular thigh/gaskin/iconic backward-angled hock/cannon/fetlock/pastern in rear — darker lower legs + crisp white fetlock socks!)
        val fY  = floatArrayOf(0.066f, 0.125f, 0.175f, 0.285f, 0.340f, 0.450f, 0.575f)
        val fCz = floatArrayOf(0.320f, 0.294f, 0.302f, 0.312f, 0.305f, 0.295f, 0.275f)
        val fRx = floatArrayOf(0.026f, 0.030f, 0.024f, 0.036f, 0.034f, 0.048f, 0.060f)
        val fRz = floatArrayOf(0.030f, 0.034f, 0.030f, 0.040f, 0.038f, 0.054f, 0.072f)
        // Subtle white pastern sock at bottom -> darker bay/chestnut points on cannon -> warm coat on upper forearm
        val fR  = floatArrayOf(1.26f, 0.84f, 0.74f, 0.82f, 0.88f, 0.95f, 0.98f)
        val fG  = floatArrayOf(1.24f, 0.82f, 0.72f, 0.80f, 0.86f, 0.93f, 0.96f)
        val fB  = floatArrayOf(1.20f, 0.80f, 0.70f, 0.78f, 0.84f, 0.91f, 0.94f)

        val rY  = floatArrayOf(0.066f, 0.125f, 0.175f, 0.275f, 0.322f, 0.455f, 0.590f)
        val rCz = floatArrayOf(-0.334f, -0.362f, -0.354f, -0.382f, -0.396f, -0.335f, -0.300f)
        val rRx = floatArrayOf(0.026f, 0.030f, 0.024f, 0.028f, 0.035f, 0.052f, 0.072f)
        val rRz = floatArrayOf(0.030f, 0.034f, 0.031f, 0.037f, 0.049f, 0.066f, 0.100f)
        val rR  = floatArrayOf(1.26f, 0.84f, 0.74f, 0.80f, 0.86f, 0.93f, 0.96f)
        val rG  = floatArrayOf(1.24f, 0.82f, 0.72f, 0.78f, 0.84f, 0.91f, 0.94f)
        val rB  = floatArrayOf(1.20f, 0.80f, 0.70f, 0.76f, 0.82f, 0.89f, 0.92f)

        for (lx in floatArrayOf(-0.105f, 0.105f)) {
            addLoftedVertical(list, fY, FloatArray(7) { lx }, fCz, fRx, fRz, fR, fG, fB, segs = 12, capBot = false, capTop = true)
            addLoftedVertical(list, rY, FloatArray(7) { lx }, rCz, rRx, rRz, rR, rG, rB, segs = 12, capBot = false, capTop = true)
        }
        return list.toTrimmedArray()
    }

    // 9. Ultra-Detailed Horse Tack, Expressive Eyes, Shod Hooves, Flowing Layered Mane & Cascading Tail,
    //    Brass-Fitted Leather Carriage Harness, Bridle & Blinkers, Reins & Curved Ash Draft Shafts!
    private fun buildDraftHorseTackMesh(): FloatArray {
        val list = FloatList(16384)

        // 1. 4 anatomically sloped flared keratin hooves + dark iron horseshoes (y = 0.0..0.074, synced to sloped pasterns!)
        for (lx in floatArrayOf(-0.105f, 0.105f)) {
            // Front shod hoof (sloping gently forward from pastern z=0.320 to toe z=0.336)
            val fhY  = floatArrayOf(0.000f, 0.014f, 0.072f)
            val fhCz = floatArrayOf(0.334f, 0.332f, 0.319f)
            val fhRx = floatArrayOf(0.036f, 0.035f, 0.028f)
            val fhRz = floatArrayOf(0.042f, 0.040f, 0.031f)
            addLoftedVertical(list, fhY, FloatArray(3) { lx }, fhCz, fhRx, fhRz, floatArrayOf(0.28f, 0.42f, 0.44f), floatArrayOf(0.28f, 0.38f, 0.40f), floatArrayOf(0.30f, 0.36f, 0.38f), segs = 12, capBot = true, capTop = true)

            // Rear shod hoof (sloping forward from hind pastern z=-0.334 to toe z=-0.318)
            val rhY  = floatArrayOf(0.000f, 0.014f, 0.072f)
            val rhCz = floatArrayOf(-0.320f, -0.322f, -0.335f)
            val rhRx = floatArrayOf(0.036f, 0.035f, 0.028f)
            val rhRz = floatArrayOf(0.042f, 0.040f, 0.031f)
            addLoftedVertical(list, rhY, FloatArray(3) { lx }, rhCz, rhRx, rhRz, floatArrayOf(0.28f, 0.42f, 0.44f), floatArrayOf(0.28f, 0.38f, 0.40f), floatArrayOf(0.30f, 0.36f, 0.38f), segs = 12, capBot = true, capTop = true)
        }

        // 2. Glossy dark expressive horse eyes, dark inner-ear hollows & dark nostril openings
        for (side in floatArrayOf(-1f, 1f)) {
            addEllipsoid(list, side * 0.062f, 1.036f, 0.646f, 0.014f, 0.015f, 0.016f, 0.14f, 0.12f, 0.12f, segs = 8, rings = 5, aoStrength = 0.08f)
            addEllipsoid(list, side * 0.046f, 1.158f, 0.576f, 0.010f, 0.036f, 0.010f, 0.32f, 0.26f, 0.22f, segs = 6, rings = 4, pitchRad = -0.22f, rollRad = -side * 0.18f)
            addEllipsoid(list, side * 0.036f, 0.928f, 0.782f, 0.009f, 0.009f, 0.010f, 0.20f, 0.18f, 0.18f, segs = 6, rings = 4)
        }

        // 3. Flowing 9-lock layered equine mane cascading gracefully down the S-curved neck crest + sweeping forelock!
        for (i in 0 until 9) {
            val t = i / 8f
            val mz = 0.562f - t * 0.305f
            val my = 1.125f - t * 0.245f + sin(t * PI.toFloat()) * 0.025f
            val mx = 0.022f + sin(t * 5.2f) * 0.008f
            val hLock = 0.056f + sin(t * PI.toFloat()) * 0.032f
            addEllipsoid(list, mx, my, mz, 0.024f, hLock, 0.044f, r = 0.36f, g = 0.28f, b = 0.22f, segs = 8, rings = 5, pitchRad = 0.28f, rollRad = -0.26f)
        }
        // Sweeping forelock tuft falling between the pointed ears over the forehead
        addEllipsoid(list, 0f, 1.128f, 0.605f, 0.026f, 0.042f, 0.038f, r = 0.36f, g = 0.28f, b = 0.22f, segs = 8, rings = 5, pitchRad = 0.45f)

        // 4. Full cascading multi-lock horsetail (z < -0.465, abs(x) < 0.08 -> swishes & lifts organically in MAIN_VS!)
        val tCx = floatArrayOf(0f, 0f, 0f, 0f, 0f, 0f)
        val tCy = floatArrayOf(0.795f, 0.740f, 0.640f, 0.520f, 0.395f, 0.285f)
        val tCz = floatArrayOf(-0.478f, -0.525f, -0.560f, -0.576f, -0.585f, -0.588f)
        val tRx = floatArrayOf(0.034f, 0.048f, 0.056f, 0.052f, 0.040f, 0.016f)
        val tRz = floatArrayOf(0.036f, 0.048f, 0.052f, 0.046f, 0.034f, 0.014f)
        val tR  = floatArrayOf(0.36f, 0.34f, 0.32f, 0.30f, 0.28f, 0.26f)
        val tG  = floatArrayOf(0.28f, 0.26f, 0.25f, 0.23f, 0.22f, 0.20f)
        val tB  = floatArrayOf(0.22f, 0.20f, 0.19f, 0.18f, 0.17f, 0.16f)
        addLoftedVertical(list, tCy, tCx, tCz, tRx, tRz, tR, tG, tB, segs = 10, capBot = true, capTop = true)
        // Secondary outer hair locks adding natural flowing tail fullness
        for (side in floatArrayOf(-1f, 1f)) {
            addEllipsoid(list, side * 0.030f, 0.56f, -0.565f, 0.024f, 0.145f, 0.028f, 0.32f, 0.25f, 0.19f, segs = 6, rings = 5)
        }

        // 5. Ornate Brass-Fitted European Leather Carriage Harness!
        // Contoured padded leather draft collar + gleaming brass hame rods hugging the neck base
        val collarSegs = 14
        for (i in 0 until collarSegs) {
            val a0 = (i.toFloat() / collarSegs) * TWO_PI
            val a1 = ((i + 1).toFloat() / collarSegs) * TWO_PI
            val x0 = sin(a0) * 0.148f; val y0 = 0.78f + cos(a0) * 0.162f; val z0 = 0.33f - cos(a0) * 0.068f
            val x1 = sin(a1) * 0.148f; val y1 = 0.78f + cos(a1) * 0.162f; val z1 = 0.33f - cos(a1) * 0.068f
            addStrut(list, x0, y0, z0, x1, y1, z1, 0.026f, 0.024f, r = 0.44f, g = 0.32f, b = 0.22f)
            // Gleaming curved brass hames flanking the outer rim of the collar
            if (i in 1..5 || i in 8..12) {
                addStrut(list, x0 * 1.09f, y0, z0 + 0.010f, x1 * 1.09f, y1, z1 + 0.010f, 0.010f, 0.010f, r = 1.24f, g = 1.02f, b = 0.46f)
            }
        }
        // Brass hame finials & rein terret rings atop the collar & harness saddle
        for (side in floatArrayOf(-1f, 1f)) {
            addEllipsoid(list, side * 0.055f, 0.965f, 0.275f, 0.015f, 0.024f, 0.015f, r = 1.28f, g = 1.06f, b = 0.48f, segs = 6, rings = 4)
            addEllipsoid(list, side * 0.072f, 0.915f, 0.08f, 0.014f, 0.022f, 0.014f, r = 1.28f, g = 1.06f, b = 0.48f, segs = 6, rings = 4)
        }

        // Harness saddle backpad, contoured belly girth, spine backstrap & hindquarters breeching straps!
        addBox(list, 0f, 0.875f, 0.08f, 0.24f, 0.036f, 0.14f, r = 0.42f, g = 0.30f, b = 0.22f)
        // Contoured belly girth ring hugging the barrel
        for (i in 0 until 12) {
            val a0 = (i.toFloat() / 12f) * TWO_PI
            val a1 = ((i + 1).toFloat() / 12f) * TWO_PI
            addStrut(
                list,
                sin(a0) * 0.174f, 0.698f + cos(a0) * 0.194f, 0.08f,
                sin(a1) * 0.174f, 0.698f + cos(a1) * 0.194f, 0.08f,
                0.018f, 0.012f, r = 0.40f, g = 0.28f, b = 0.20f
            )
        }
        // Spine backstrap running from collar to crupper dock + hip drop straps + curved breeching
        addStrut(list, 0f, 0.90f, 0.24f, 0f, 0.88f, -0.45f, 0.016f, 0.010f, r = 0.42f, g = 0.30f, b = 0.22f)
        for (side in floatArrayOf(-1f, 1f)) {
            addStrut(list, 0f, 0.89f, -0.28f, side * 0.172f, 0.66f, -0.32f, 0.013f, 0.009f, r = 0.42f, g = 0.30f, b = 0.22f)
            // Side breeching trace running forward to shaft
            addStrut(list, side * 0.172f, 0.66f, -0.38f, side * 0.178f, 0.65f, 0.08f, 0.013f, 0.011f, r = 0.42f, g = 0.30f, b = 0.22f)
        }
        // Rear breeching strap curving around hindquarters (stays in front of tail at z=-0.455!)
        addStrut(list, -0.155f, 0.66f, -0.42f, 0f, 0.66f, -0.455f, 0.014f, 0.014f, r = 0.42f, g = 0.30f, b = 0.22f)
        addStrut(list, 0f, 0.66f, -0.455f, 0.155f, 0.66f, -0.42f, 0.014f, 0.014f, r = 0.42f, g = 0.30f, b = 0.22f)

        // 6. Detailed European Leather Headstall Bridle, Cupped Blinkers, Steel Bit Rings & Leather Reins!
        // Noseband & forehead browband
        addStrut(list, -0.052f, 0.945f, 0.750f, 0.052f, 0.945f, 0.750f, 0.012f, 0.012f, r = 0.38f, g = 0.26f, b = 0.18f)
        addStrut(list, -0.068f, 1.090f, 0.602f, 0.068f, 1.090f, 0.602f, 0.011f, 0.011f, r = 0.38f, g = 0.26f, b = 0.18f)
        for (side in floatArrayOf(-1f, 1f)) {
            // Cheekpiece strap from poll/brow down to steel bit ring at mouth corner
            addStrut(list, side * 0.066f, 1.090f, 0.595f, side * 0.048f, 0.922f, 0.752f, 0.010f, 0.008f, r = 0.38f, g = 0.26f, b = 0.18f)
            // Throatlatch strap
            addStrut(list, side * 0.064f, 1.088f, 0.585f, side * 0.056f, 0.975f, 0.578f, 0.009f, 0.008f, r = 0.38f, g = 0.26f, b = 0.18f)
            // Cupped leather driving blinkers with gleaming brass boss medallion!
            addBox(list, side * 0.074f, 1.036f, 0.648f, 0.016f, 0.058f, 0.068f, r = 0.30f, g = 0.22f, b = 0.18f)
            addEllipsoid(list, side * 0.084f, 1.036f, 0.648f, 0.008f, 0.016f, 0.016f, r = 1.30f, g = 1.08f, b = 0.48f, segs = 8, rings = 4)
            // Steel curb bit ring at corner of muzzle + leather driving rein running smoothly back to collar terret!
            addEllipsoid(list, side * 0.048f, 0.916f, 0.756f, 0.010f, 0.018f, 0.018f, r = 0.88f, g = 0.90f, b = 0.94f, segs = 6, rings = 4)
            addStrut(list, side * 0.052f, 0.916f, 0.756f, side * 0.095f, 0.935f, 0.335f, 0.007f, 0.007f, r = 0.36f, g = 0.24f, b = 0.16f)
        }

        // 7. Twin sculpted curved ash wooden draft shafts hugging the horse's flanks (abs(x) > 0.20)
        //    and meeting the carriage front bolster hitch pin EXACTLY at z = HORSE_HITCH_Z (-0.88)!
        for (side in floatArrayOf(-1f, 1f)) {
            val sx = side * 0.235f
            addStrut(list, sx, 0.68f, 0.32f, sx, 0.58f, -0.50f, 0.022f, 0.022f, r = 0.86f, g = 0.74f, b = 0.58f)
            addStrut(list, sx, 0.58f, -0.50f, side * 0.21f, 0.42f, HORSE_HITCH_Z, 0.022f, 0.022f, r = 0.84f, g = 0.72f, b = 0.56f)
            // Forged iron shaft tip cap & harness tug loop ring
            addBox(list, sx, 0.68f, 0.32f, 0.048f, 0.048f, 0.055f, r = 0.38f, g = 0.38f, b = 0.42f)
            addBox(list, sx, 0.64f, 0.08f, 0.054f, 0.058f, 0.042f, r = 0.38f, g = 0.30f, b = 0.24f)
            // Leather trace straps pulling from collar hames straight back to the wooden singletree!
            addStrut(list, side * 0.165f, 0.70f, 0.31f, side * 0.22f, 0.48f, -0.68f, 0.012f, 0.010f, r = 0.42f, g = 0.30f, b = 0.20f)
        }
        // Wooden singletree crossbar behind horse & central iron hitch clevis pin at z = HORSE_HITCH_Z
        addBox(list, 0f, 0.46f, -0.68f, 0.48f, 0.042f, 0.048f, r = 0.78f, g = 0.66f, b = 0.50f)
        addBox(list, 0f, 0.42f, HORSE_HITCH_Z, 0.44f, 0.048f, 0.052f, r = 0.40f, g = 0.40f, b = 0.44f)
        return list.toTrimmedArray()
    }
}
