package com.example.anno3d

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** Bone-tagged unit mesh for 60fps animated Archers (bows, quivers, drawing/loosing) + 3D flying arrow. */
class ArcherUnitMesh(
    val bodyVerts: FloatArray,
    val coatVerts: FloatArray,
    val metalVerts: FloatArray,
    val arrowVerts: FloatArray
)

/** Bone-tagged unit mesh for 60fps animated Spearmen / Pikemen (long steel-tipped spears, thrusting motion). */
class SpearmanUnitMesh(
    val bodyVerts: FloatArray,
    val coatVerts: FloatArray,
    val metalVerts: FloatArray
)

/** Bone-tagged ultra-precision Mounted Cavalry (realistic destrier warhorse + tack + armored knight with lance). */
class CavalryUnitMesh(
    val horseVerts: FloatArray,
    val detailVerts: FloatArray,
    val coatVerts: FloatArray,
    val metalVerts: FloatArray
)

/** Bone-tagged ultra-precision unarmored horse mesh for 60fps living Stable Horses & Foals. */
class StableHorseMesh(
    val coatVerts: FloatArray,
    val detailVerts: FloatArray,
    val glintVerts: FloatArray
)

/** Bone-tagged 60fps animated Counterweight Trebuchet ("투석기") + standalone 3D flying carved limestone boulder! */
class TrebuchetUnitMesh(
    val woodVerts: FloatArray,
    val metalVerts: FloatArray,
    val boulderVerts: FloatArray
)

/** Bone-tagged ultra-detailed realistic human Siege Engineer / Blacksmith / Master Architect (1.78m). */
class SiegeEngineerUnitMesh(
    val bodyVerts: FloatArray,
    val coatVerts: FloatArray,
    val metalVerts: FloatArray
)

/** Bundle of all specialized military, stable & siege workshop animated unit meshes uploaded in Stage 0 Core. */
class MilitaryUnitMeshes(
    val archer: ArcherUnitMesh,
    val spearman: SpearmanUnitMesh,
    val cavalry: CavalryUnitMesh,
    val stableHorse: StableHorseMesh,
    val trebuchet: TrebuchetUnitMesh,
    val siegeEngineer: SiegeEngineerUnitMesh
)

data class ArcheryActor(
    val x: Float,
    val y: Float,
    val z: Float,
    val yaw: Float,
    val isOfficer: Boolean,
    val isShooting: Boolean,
    val phase: Float,
    val targetX: Float,
    val targetY: Float,
    val targetZ: Float
)

data class SpearmanActor(
    val x: Float,
    val y: Float,
    val z: Float,
    val yaw: Float,
    val isOfficer: Boolean,
    val isTraining: Boolean,
    val phase: Float,
    val style: Int
)

data class CavalryActor(
    val isRiderOnTrack: Boolean,
    val trackPhase: Float,
    val trackSpeed: Float,
    val trackRadiusScale: Float,
    val staticX: Float,
    val staticY: Float,
    val staticZ: Float,
    val staticYaw: Float,
    val isOfficer: Boolean,
    val horseTintR: Float,
    val horseTintG: Float,
    val horseTintB: Float
)

enum class StableHorseMode {
    STALL_PEEK,
    DRINKING,
    GRAZING,
    RING_TROT,
    FOAL_PLAY,
    HITCHED_REST
}

data class StableHorseActor(
    val mode: StableHorseMode,
    val x: Float,
    val y: Float,
    val z: Float,
    val yaw: Float,
    val phase: Float,
    val speed: Float,
    val orbitRx: Float,
    val orbitRz: Float,
    val scale: Float,
    val coatR: Float,
    val coatG: Float,
    val coatB: Float,
    val maneR: Float,
    val maneG: Float,
    val maneB: Float
)

data class TrebuchetActor(
    val x: Float,
    val y: Float,
    val z: Float,
    val yaw: Float,
    val phase: Float,
    val targetX: Float,
    val targetY: Float,
    val targetZ: Float
)

enum class SiegeEngineerRole {
    HAMMERING,
    SAWING,
    TREBUCHET_CREW,
    ARCHITECT_INSPECT,
    GATE_WARDEN
}

data class SiegeEngineerActor(
    val x: Float,
    val y: Float,
    val z: Float,
    val yaw: Float,
    val role: SiegeEngineerRole,
    val phase: Float,
    val coatR: Float,
    val coatG: Float,
    val coatB: Float
)

/**
 * Builds ultra-compact, GPU-skinned unit meshes & world rosters for:
 * 1. Royal Archers (Forest-Green tunics, quivers, yew longbows, drawing & shooting live flying arrows!)
 * 2. Royal Spearmen / Pikemen (Royal Blue tunics, steel morion helms, 2.3m spears executing forward thrusts!)
 * 3. Imperial Mounted Cavalry (Galloping warhorses + armored riders charging around the oval arena with lances!)
 */
object WorldMilitaryUnitsBuilder {

    private const val VERTEX_FLOATS = 11
    private const val TWO_PI = (PI * 2.0).toFloat()

    private fun lin(c: Float): Float = c.coerceIn(0f, 1f).pow(2.2f)

    private class SkinnedAcc {
        var data = FloatArray(1024 * VERTEX_FLOATS)
        var size = 0

        private fun ensure(floats: Int) {
            if (size + floats > data.size) {
                var next = data.size * 2
                while (next < size + floats) next *= 2
                data = data.copyOf(next)
            }
        }

        private fun pushV(
            px: Float, py: Float, pz: Float,
            nx: Float, ny: Float, nz: Float,
            u: Float, v: Float, bone: Int,
            r: Float, g: Float, b: Float
        ) {
            ensure(VERTEX_FLOATS)
            data[size++] = px; data[size++] = py; data[size++] = pz
            data[size++] = nx; data[size++] = ny; data[size++] = nz
            data[size++] = u; data[size++] = v + bone * 10f
            data[size++] = r; data[size++] = g; data[size++] = b
        }

        fun addTri(bone: Int, ax: Float, ay: Float, az: Float, bx: Float, by: Float, bz: Float, cx: Float, cy: Float, cz: Float, r: Float, g: Float, b: Float) {
            val ux = bx - ax; val uy = by - ay; val uz = bz - az
            val vx = cx - ax; val vy = cy - ay; val vz = cz - az
            var nx = uy * vz - uz * vy; var ny = uz * vx - ux * vz; var nz = ux * vy - uy * vx
            val len = sqrt(nx * nx + ny * ny + nz * nz)
            if (len > 1e-6f) { nx /= len; ny /= len; nz /= len } else { ny = 1f }
            val lr = lin(r); val lg = lin(g); val lb = lin(b)
            pushV(ax, ay, az, nx, ny, nz, 0.25f, 0.25f, bone, lr, lg, lb)
            pushV(bx, by, bz, nx, ny, nz, 0.75f, 0.25f, bone, lr, lg, lb)
            pushV(cx, cy, cz, nx, ny, nz, 0.50f, 0.75f, bone, lr, lg, lb)
        }

        fun addQuad(bone: Int, ax: Float, ay: Float, az: Float, bx: Float, by: Float, bz: Float, cx: Float, cy: Float, cz: Float, dx: Float, dy: Float, dz: Float, r: Float, g: Float, b: Float) {
            addTri(bone, ax, ay, az, bx, by, bz, cx, cy, cz, r, g, b)
            addTri(bone, ax, ay, az, cx, cy, cz, dx, dy, dz, r, g, b)
        }

        fun addBox(bone: Int, cx: Float, yBot: Float, cz: Float, w: Float, h: Float, d: Float, r: Float, g: Float, b: Float) {
            val x0 = cx - w * 0.5f; val x1 = cx + w * 0.5f
            val y0 = yBot; val y1 = yBot + h
            val z0 = cz - d * 0.5f; val z1 = cz + d * 0.5f
            addQuad(bone, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, r, g, b)
            addQuad(bone, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, r, g, b)
            addQuad(bone, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, r, g, b)
            addQuad(bone, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, r, g, b)
            addQuad(bone, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, r, g, b)
            addQuad(bone, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, r * 0.82f, g * 0.82f, b * 0.82f)
        }

        fun addCylinder(bone: Int, cx: Float, yBot: Float, cz: Float, rBot: Float, rTop: Float, h: Float, segs: Int, r: Float, g: Float, b: Float) {
            val lr = lin(r); val lg = lin(g); val lb = lin(b)
            val y0 = yBot; val y1 = yBot + h
            val dr = rBot - rTop
            val slant = sqrt(h * h + dr * dr).coerceAtLeast(1e-5f)
            val nyS = dr / slant; val nrS = h / slant
            for (i in 0 until segs) {
                val a0 = (i.toFloat() / segs) * TWO_PI; val a1 = ((i + 1).toFloat() / segs) * TWO_PI
                val c0 = cos(a0); val s0 = sin(a0); val c1 = cos(a1); val s1 = sin(a1)
                pushV(cx + c0 * rBot, y0, cz + s0 * rBot, c0 * nrS, nyS, s0 * nrS, 0.2f, 0.8f, bone, lr * 0.85f, lg * 0.85f, lb * 0.85f)
                pushV(cx + c1 * rBot, y0, cz + s1 * rBot, c1 * nrS, nyS, s1 * nrS, 0.8f, 0.8f, bone, lr * 0.85f, lg * 0.85f, lb * 0.85f)
                pushV(cx + c1 * rTop, y1, cz + s1 * rTop, c1 * nrS, nyS, s1 * nrS, 0.8f, 0.2f, bone, lr, lg, lb)
                pushV(cx + c0 * rBot, y0, cz + s0 * rBot, c0 * nrS, nyS, s0 * nrS, 0.2f, 0.8f, bone, lr * 0.85f, lg * 0.85f, lb * 0.85f)
                pushV(cx + c1 * rTop, y1, cz + s1 * rTop, c1 * nrS, nyS, s1 * nrS, 0.8f, 0.2f, bone, lr, lg, lb)
                pushV(cx + c0 * rTop, y1, cz + s0 * rTop, c0 * nrS, nyS, s0 * nrS, 0.2f, 0.2f, bone, lr, lg, lb)
            }
        }

        fun addSegment(bone: Int, ax: Float, ay: Float, az: Float, bx: Float, by: Float, bz: Float, rA: Float, rB: Float, segs: Int, r: Float, g: Float, b: Float) {
            val dx = bx - ax; val dy = by - ay; val dz = bz - az
            val len = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(1e-5f)
            val fx = dx / len; val fy = dy / len; val fz = dz / len
            val upX = if (abs(fy) < 0.92f) 0f else 1f; val upY = if (abs(fy) < 0.92f) 1f else 0f
            var rx = upY * fz; var ry = -upX * fz; var rz = upX * fy - upY * fx
            val rLen = sqrt(rx * rx + ry * ry + rz * rz).coerceAtLeast(1e-5f)
            rx /= rLen; ry /= rLen; rz /= rLen
            val ux = fy * rz - fz * ry; val uy = fz * rx - fx * rz; val uz = fx * ry - fy * rx
            val lr = lin(r); val lg = lin(g); val lb = lin(b)
            for (i in 0 until segs) {
                val a0 = (i.toFloat() / segs) * TWO_PI; val a1 = ((i + 1).toFloat() / segs) * TWO_PI
                val c0 = cos(a0); val s0 = sin(a0); val c1 = cos(a1); val s1 = sin(a1)
                val n0x = rx * c0 + ux * s0; val n0y = ry * c0 + uy * s0; val n0z = rz * c0 + uz * s0
                val n1x = rx * c1 + ux * s1; val n1y = ry * c1 + uy * s1; val n1z = rz * c1 + uz * s1
                pushV(ax + n0x * rA, ay + n0y * rA, az + n0z * rA, n0x, n0y, n0z, 0.2f, 0.8f, bone, lr * 0.90f, lg * 0.90f, lb * 0.90f)
                pushV(ax + n1x * rA, ay + n1y * rA, az + n1z * rA, n1x, n1y, n1z, 0.8f, 0.8f, bone, lr * 0.90f, lg * 0.90f, lb * 0.90f)
                pushV(bx + n1x * rB, by + n1y * rB, bz + n1z * rB, n1x, n1y, n1z, 0.8f, 0.2f, bone, lr, lg, lb)
                pushV(ax + n0x * rA, ay + n0y * rA, az + n0z * rA, n0x, n0y, n0z, 0.2f, 0.8f, bone, lr * 0.90f, lg * 0.90f, lb * 0.90f)
                pushV(bx + n1x * rB, by + n1y * rB, bz + n1z * rB, n1x, n1y, n1z, 0.8f, 0.2f, bone, lr, lg, lb)
                pushV(bx + n0x * rB, by + n0y * rB, bz + n0z * rB, n0x, n0y, n0z, 0.2f, 0.2f, bone, lr, lg, lb)
            }
        }

        fun addEllipsoid(bone: Int, cx: Float, cy: Float, cz: Float, rx: Float, ry: Float, rz: Float, latSegs: Int, lonSegs: Int, r: Float, g: Float, b: Float) {
            val lr = lin(r); val lg = lin(g); val lb = lin(b)
            for (la in 0 until latSegs) {
                val p0 = (la.toFloat() / latSegs - 0.5f) * PI.toFloat()
                val p1 = ((la + 1).toFloat() / latSegs - 0.5f) * PI.toFloat()
                val cp0 = cos(p0); val sp0 = sin(p0); val cp1 = cos(p1); val sp1 = sin(p1)
                val ao0 = 0.78f + 0.24f * ((sp0 + 1f) * 0.5f); val ao1 = 0.78f + 0.24f * ((sp1 + 1f) * 0.5f)
                for (lo in 0 until lonSegs) {
                    val t0 = (lo.toFloat() / lonSegs) * TWO_PI; val t1 = ((lo + 1).toFloat() / lonSegs) * TWO_PI
                    val ct0 = cos(t0); val st0 = sin(t0); val ct1 = cos(t1); val st1 = sin(t1)
                    val n00x = cp0 * ct0; val n00y = sp0; val n00z = cp0 * st0
                    val n01x = cp0 * ct1; val n01y = sp0; val n01z = cp0 * st1
                    val n11x = cp1 * ct1; val n11y = sp1; val n11z = cp1 * st1
                    val n10x = cp1 * ct0; val n10y = sp1; val n10z = cp1 * st0
                    pushV(cx + n00x * rx, cy + n00y * ry, cz + n00z * rz, n00x, n00y, n00z, 0.5f, 0.5f, bone, lr * ao0, lg * ao0, lb * ao0)
                    pushV(cx + n01x * rx, cy + n01y * ry, cz + n01z * rz, n01x, n01y, n01z, 0.5f, 0.5f, bone, lr * ao0, lg * ao0, lb * ao0)
                    pushV(cx + n11x * rx, cy + n11y * ry, cz + n11z * rz, n11x, n11y, n11z, 0.5f, 0.5f, bone, lr * ao1, lg * ao1, lb * ao1)
                    pushV(cx + n00x * rx, cy + n00y * ry, cz + n00z * rz, n00x, n00y, n00z, 0.5f, 0.5f, bone, lr * ao0, lg * ao0, lb * ao0)
                    pushV(cx + n11x * rx, cy + n11y * ry, cz + n11z * rz, n11x, n11y, n11z, 0.5f, 0.5f, bone, lr * ao1, lg * ao1, lb * ao1)
                    pushV(cx + n10x * rx, cy + n10y * ry, cz + n10z * rz, n10x, n10y, n10z, 0.5f, 0.5f, bone, lr * ao1, lg * ao1, lb * ao1)
                }
            }
        }

        /**
         * Smooth multi-ring lofted organic anatomical tube with continuous head-to-tail silky-fur UVs,
         * true averaged smooth vertex normals, dorsal-to-ventral coat AO, and equine ridge shaping!
         * Each ring is FloatArray(11): [cx, cy, cz, rx, ry, topPinch, botFlat, vCoord, r, g, b].
         * `axisMode`: 0 = rings lie in XY plane (lofted along Z: torso, head), 1 = rings lie in XZ plane (lofted along Y: legs, vertical neck).
         */
        fun addLoftedRings(
            bone: Int,
            rings: Array<FloatArray>,
            segs: Int,
            axisMode: Int = 0,
            capStart: Boolean = true,
            capEnd: Boolean = true,
            uScale: Float = 1.6f
        ) {
            val rn = rings.size
            if (rn < 2) return
            val px = Array(rn) { FloatArray(segs) }
            val py = Array(rn) { FloatArray(segs) }
            val pz = Array(rn) { FloatArray(segs) }
            val nx = Array(rn) { FloatArray(segs) }
            val ny = Array(rn) { FloatArray(segs) }
            val nz = Array(rn) { FloatArray(segs) }
            val lrA = Array(rn) { FloatArray(segs) }
            val lgA = Array(rn) { FloatArray(segs) }
            val lbA = Array(rn) { FloatArray(segs) }

            for (ri in 0 until rn) {
                val rg = rings[ri]
                val cx = rg[0]; val cy = rg[1]; val cz = rg[2]
                val rx = rg[3]; val ry = rg[4]
                val topPinch = rg[5]; val botFlat = rg[6]
                val cr = rg[8]; val cg = rg[9]; val cb = rg[10]
                for (si in 0 until segs) {
                    val a = (si.toFloat() / segs) * TWO_PI
                    val ca = cos(a); val sa = sin(a)
                    if (axisMode == 0) {
                        // Cross-section in XY plane (ca = X, sa = Y), lofted along Z
                        var xOff = ca * rx
                        var yOff = sa * ry
                        if (sa > 0f) xOff *= (1f - topPinch * sa * sa)
                        if (sa < 0f) yOff *= (1f - botFlat * sa * sa)
                        px[ri][si] = cx + xOff
                        py[ri][si] = cy + yOff
                        pz[ri][si] = cz
                        // Natural sunlit topline -> subtle warm underbelly counter-shading
                        val shade = 0.82f + 0.22f * ((sa + 1f) * 0.5f)
                        lrA[ri][si] = lin(cr * shade)
                        lgA[ri][si] = lin(cg * shade)
                        lbA[ri][si] = lin(cb * shade)
                    } else {
                        // Cross-section in XZ plane (ca = X, sa = Z), lofted along Y
                        var xOff = ca * rx
                        var zOff = sa * ry
                        if (sa > 0f) xOff *= (1f - topPinch * sa * sa)
                        if (sa < 0f) zOff *= (1f - botFlat * sa * sa)
                        px[ri][si] = cx + xOff
                        py[ri][si] = cy
                        pz[ri][si] = cz + zOff
                        val shade = 0.88f + 0.14f * ((sa + 1f) * 0.5f)
                        lrA[ri][si] = lin(cr * shade)
                        lgA[ri][si] = lin(cg * shade)
                        lbA[ri][si] = lin(cb * shade)
                    }
                }
            }
            // Compute true smooth surface normals from finite differences along circumference & spine!
            for (ri in 0 until rn) {
                val rPrev = (ri - 1).coerceAtLeast(0)
                val rNext = (ri + 1).coerceAtMost(rn - 1)
                for (si in 0 until segs) {
                    val sPrev = (si - 1 + segs) % segs
                    val sNext = (si + 1) % segs
                    val tux = px[ri][sNext] - px[ri][sPrev]
                    val tuy = py[ri][sNext] - py[ri][sPrev]
                    val tuz = pz[ri][sNext] - pz[ri][sPrev]
                    val tvx = px[rNext][si] - px[rPrev][si]
                    val tvy = py[rNext][si] - py[rPrev][si]
                    val tvz = pz[rNext][si] - pz[rPrev][si]
                    var nnx = tuy * tvz - tuz * tvy
                    var nny = tuz * tvx - tux * tvz
                    var nnz = tux * tvy - tuy * tvx
                    // Guarantee outward-pointing orientation relative to ring center
                    val rg = rings[ri]
                    val ox = px[ri][si] - rg[0]; val oy = py[ri][si] - rg[1]; val oz = pz[ri][si] - rg[2]
                    if (nnx * ox + nny * oy + nnz * oz < 0f) {
                        nnx = -nnx; nny = -nny; nnz = -nnz
                    }
                    val len = sqrt(nnx * nnx + nny * nny + nnz * nnz).coerceAtLeast(1e-5f)
                    nx[ri][si] = nnx / len; ny[ri][si] = nny / len; nz[ri][si] = nnz / len
                }
            }
            // Emit smoothly shaded quad strips with continuous UVs strictly inside v ∈ [0.05, 3.8]
            for (ri in 0 until rn - 1) {
                val v0 = rings[ri][7].coerceIn(0.05f, 3.8f)
                val v1 = rings[ri + 1][7].coerceIn(0.05f, 3.8f)
                for (si in 0 until segs) {
                    val s1 = (si + 1) % segs
                    val u0 = (si.toFloat() / segs) * uScale
                    val u1 = ((si + 1).toFloat() / segs) * uScale
                    // Check winding against average normal
                    val ax = px[ri][si]; val ay = py[ri][si]; val az = pz[ri][si]
                    val bx = px[ri][s1]; val by = py[ri][s1]; val bz = pz[ri][s1]
                    val cx = px[ri + 1][s1]; val cy = py[ri + 1][s1]; val cz = pz[ri + 1][s1]
                    val dx = px[ri + 1][si]; val dy = py[ri + 1][si]; val dz = pz[ri + 1][si]
                    val e1x = bx - ax; val e1y = by - ay; val e1z = bz - az
                    val e2x = cx - ax; val e2y = cy - ay; val e2z = cz - az
                    val fnx = e1y * e2z - e1z * e2y
                    val fny = e1z * e2x - e1x * e2z
                    val fnz = e1x * e2y - e1y * e2x
                    val flip = (fnx * nx[ri][si] + fny * ny[ri][si] + fnz * nz[ri][si]) < 0f
                    if (!flip) {
                        pushV(ax, ay, az, nx[ri][si], ny[ri][si], nz[ri][si], u0, v0, bone, lrA[ri][si], lgA[ri][si], lbA[ri][si])
                        pushV(bx, by, bz, nx[ri][s1], ny[ri][s1], nz[ri][s1], u1, v0, bone, lrA[ri][s1], lgA[ri][s1], lbA[ri][s1])
                        pushV(cx, cy, cz, nx[ri + 1][s1], ny[ri + 1][s1], nz[ri + 1][s1], u1, v1, bone, lrA[ri + 1][s1], lgA[ri + 1][s1], lbA[ri + 1][s1])
                        pushV(ax, ay, az, nx[ri][si], ny[ri][si], nz[ri][si], u0, v0, bone, lrA[ri][si], lgA[ri][si], lbA[ri][si])
                        pushV(cx, cy, cz, nx[ri + 1][s1], ny[ri + 1][s1], nz[ri + 1][s1], u1, v1, bone, lrA[ri + 1][s1], lgA[ri + 1][s1], lbA[ri + 1][s1])
                        pushV(dx, dy, dz, nx[ri + 1][si], ny[ri + 1][si], nz[ri + 1][si], u0, v1, bone, lrA[ri + 1][si], lgA[ri + 1][si], lbA[ri + 1][si])
                    } else {
                        pushV(ax, ay, az, nx[ri][si], ny[ri][si], nz[ri][si], u0, v0, bone, lrA[ri][si], lgA[ri][si], lbA[ri][si])
                        pushV(cx, cy, cz, nx[ri + 1][s1], ny[ri + 1][s1], nz[ri + 1][s1], u1, v1, bone, lrA[ri + 1][s1], lgA[ri + 1][s1], lbA[ri + 1][s1])
                        pushV(bx, by, bz, nx[ri][s1], ny[ri][s1], nz[ri][s1], u1, v0, bone, lrA[ri][s1], lgA[ri][s1], lbA[ri][s1])
                        pushV(ax, ay, az, nx[ri][si], ny[ri][si], nz[ri][si], u0, v0, bone, lrA[ri][si], lgA[ri][si], lbA[ri][si])
                        pushV(dx, dy, dz, nx[ri + 1][si], ny[ri + 1][si], nz[ri + 1][si], u0, v1, bone, lrA[ri + 1][si], lgA[ri + 1][si], lbA[ri + 1][si])
                        pushV(cx, cy, cz, nx[ri + 1][s1], ny[ri + 1][s1], nz[ri + 1][s1], u1, v1, bone, lrA[ri + 1][s1], lgA[ri + 1][s1], lbA[ri + 1][s1])
                    }
                }
            }
            // Smooth end-cap domes
            if (capStart) {
                val r0 = rings[0]; val r1 = rings[1]
                var ddx = r0[0] - r1[0]; var ddy = r0[1] - r1[1]; var ddz = r0[2] - r1[2]
                val dl = sqrt(ddx * ddx + ddy * ddy + ddz * ddz).coerceAtLeast(1e-5f)
                ddx /= dl; ddy /= dl; ddz /= dl
                val vC = r0[7].coerceIn(0.05f, 3.8f)
                val tipDist = min(r0[3], r0[4]) * 0.45f
                val tx = r0[0] + ddx * tipDist; val ty = r0[1] + ddy * tipDist; val tz = r0[2] + ddz * tipDist
                val lrC = lin(r0[8] * 0.94f); val lgC = lin(r0[9] * 0.94f); val lbC = lin(r0[10] * 0.94f)
                for (si in 0 until segs) {
                    val s1 = (si + 1) % segs
                    val e1x = px[0][s1] - tx; val e1y = py[0][s1] - ty; val e1z = pz[0][s1] - tz
                    val e2x = px[0][si] - tx; val e2y = py[0][si] - ty; val e2z = pz[0][si] - tz
                    val fnx = e1y * e2z - e1z * e2y; val fny = e1z * e2x - e1x * e2z; val fnz = e1x * e2y - e1y * e2x
                    if (fnx * ddx + fny * ddy + fnz * ddz >= 0f) {
                        pushV(tx, ty, tz, ddx, ddy, ddz, 0.5f, vC, bone, lrC, lgC, lbC)
                        pushV(px[0][s1], py[0][s1], pz[0][s1], nx[0][s1], ny[0][s1], nz[0][s1], (s1.toFloat() / segs) * uScale, vC, bone, lrA[0][s1], lgA[0][s1], lbA[0][s1])
                        pushV(px[0][si], py[0][si], pz[0][si], nx[0][si], ny[0][si], nz[0][si], (si.toFloat() / segs) * uScale, vC, bone, lrA[0][si], lgA[0][si], lbA[0][si])
                    } else {
                        pushV(tx, ty, tz, ddx, ddy, ddz, 0.5f, vC, bone, lrC, lgC, lbC)
                        pushV(px[0][si], py[0][si], pz[0][si], nx[0][si], ny[0][si], nz[0][si], (si.toFloat() / segs) * uScale, vC, bone, lrA[0][si], lgA[0][si], lbA[0][si])
                        pushV(px[0][s1], py[0][s1], pz[0][s1], nx[0][s1], ny[0][s1], nz[0][s1], (s1.toFloat() / segs) * uScale, vC, bone, lrA[0][s1], lgA[0][s1], lbA[0][s1])
                    }
                }
            }
            if (capEnd) {
                val r0 = rings[rn - 1]; val r1 = rings[rn - 2]
                var ddx = r0[0] - r1[0]; var ddy = r0[1] - r1[1]; var ddz = r0[2] - r1[2]
                val dl = sqrt(ddx * ddx + ddy * ddy + ddz * ddz).coerceAtLeast(1e-5f)
                ddx /= dl; ddy /= dl; ddz /= dl
                val vC = r0[7].coerceIn(0.05f, 3.8f)
                val tipDist = min(r0[3], r0[4]) * 0.45f
                val tx = r0[0] + ddx * tipDist; val ty = r0[1] + ddy * tipDist; val tz = r0[2] + ddz * tipDist
                val lrC = lin(r0[8] * 0.94f); val lgC = lin(r0[9] * 0.94f); val lbC = lin(r0[10] * 0.94f)
                val li = rn - 1
                for (si in 0 until segs) {
                    val s1 = (si + 1) % segs
                    val e1x = px[li][si] - tx; val e1y = py[li][si] - ty; val e1z = pz[li][si] - tz
                    val e2x = px[li][s1] - tx; val e2y = py[li][s1] - ty; val e2z = pz[li][s1] - tz
                    val fnx = e1y * e2z - e1z * e2y; val fny = e1z * e2x - e1x * e2z; val fnz = e1x * e2y - e1y * e2x
                    if (fnx * ddx + fny * ddy + fnz * ddz >= 0f) {
                        pushV(tx, ty, tz, ddx, ddy, ddz, 0.5f, vC, bone, lrC, lgC, lbC)
                        pushV(px[li][si], py[li][si], pz[li][si], nx[li][si], ny[li][si], nz[li][si], (si.toFloat() / segs) * uScale, vC, bone, lrA[li][si], lgA[li][si], lbA[li][si])
                        pushV(px[li][s1], py[li][s1], pz[li][s1], nx[li][s1], ny[li][s1], nz[li][s1], (s1.toFloat() / segs) * uScale, vC, bone, lrA[li][s1], lgA[li][s1], lbA[li][s1])
                    } else {
                        pushV(tx, ty, tz, ddx, ddy, ddz, 0.5f, vC, bone, lrC, lgC, lbC)
                        pushV(px[li][s1], py[li][s1], pz[li][s1], nx[li][s1], ny[li][s1], nz[li][s1], (s1.toFloat() / segs) * uScale, vC, bone, lrA[li][s1], lgA[li][s1], lbA[li][s1])
                        pushV(px[li][si], py[li][si], pz[li][si], nx[li][si], ny[li][si], nz[li][si], (si.toFloat() / segs) * uScale, vC, bone, lrA[li][si], lgA[li][si], lbA[li][si])
                    }
                }
            }
        }

        fun toArray(): FloatArray = data.copyOf(size)
    }

    fun buildAllUnitMeshes(): MilitaryUnitMeshes = MilitaryUnitMeshes(
        archer = buildArcherUnitMesh(),
        spearman = buildSpearmanUnitMesh(),
        cavalry = buildCavalryUnitMesh(),
        stableHorse = buildStableHorseMesh(),
        trebuchet = buildTrebuchetUnitMesh(),
        siegeEngineer = buildSiegeEngineerUnitMesh()
    )

    // =========================================================================
    // 1. ULTRA-PRECISION REALISTIC HUMAN ARCHER MESH (1.76m Athletic Medieval Longbowman!)
    //    Built with smooth multi-ring lofted human anatomy, realistic 7.5-head proportions,
    //    sculpted jawline/cheeks/nose/eyelids/glossy eyes/lips/ears/hair, layered forest tunic,
    //    laced leather jerkin, shoulder mantle & hood, back quiver packed with feathered arrows,
    //    folded-cuff leather boots, stitched arm bracer, gloved gripping hands, 11-ring recurved
    //    yew longbow with dynamic V-bowstring, and 3-vane steel-tipped bodkin arrows!
    //    Bone 0: Athletic Staggered Legs, Breeches & Sculpted Leather Boots (y = 0.00..0.88)
    //    Bone 1: Sculpted Torso, Jerkin, Mantle, Quiver, Neck, Realistic Face/Head & Feathered Cap (y = 0.72..1.78)
    //    Bone 2: Left Extended Bow Arm, Leather Bracer, Gloved Hand & Bending Yew Longbow + V-String
    //    Bone 3: Right Drawing Arm (Shoulder-Anchored), Shooting Tab & Nocked Bodkin Arrow
    //    Bone 4: Standalone 3D Flying Parabolic Bodkin Arrow
    // =========================================================================
    fun buildArcherUnitMesh(): ArcherUnitMesh {
        val body = SkinnedAcc()  // Warm realistic skin, dark hair, leather jerkin/boots/bracer/quiver, yew longbow & bowstring
        val coat = SkinnedAcc()  // Forest-green medieval tunic, draped shoulder mantle/hood, sleeves & feathered cap (tinted via uActorTint)
        val metal = SkinnedAcc() // Brass belt/boot/quiver buckles, glossy dark eyes + specular catchlights, hatpin & steel bodkin tip!
        val arrow = SkinnedAcc() // Standalone 3D flying arrow

        // --- BONE 0: ATHLETIC HUMAN LEGS, WOOL BREECHES & SCULPTED FOLDED-CUFF LEATHER BOOTS (y = 0.00..0.88) ---
        for (side in 0..1) {
            val sx = if (side == 0) 0.125f else -0.125f // Left foot forward (+Z), Right foot braced back (-Z)
            val fz = if (side == 0) 0.09f else -0.10f
            val hz = fz * 0.25f

            // Sculpted Contoured Leather Boot (ankle -> athletic calf -> soft turned-over cuff!)
            val bootRings = arrayOf(
                floatArrayOf(sx, 0.04f, fz,                0.052f, 0.062f, 0.04f, 0.04f, 0.20f, 0.30f, 0.21f, 0.15f), // Heel/ankle base
                floatArrayOf(sx, 0.13f, fz - 0.008f,       0.046f, 0.052f, 0.04f, 0.04f, 0.55f, 0.33f, 0.23f, 0.16f), // Slender ankle
                floatArrayOf(sx, 0.28f, fz - 0.014f,       0.060f, 0.066f, 0.04f, 0.04f, 1.05f, 0.36f, 0.26f, 0.18f), // Muscular calf swell
                floatArrayOf(sx, 0.40f, fz * 0.85f,        0.056f, 0.060f, 0.04f, 0.04f, 1.48f, 0.35f, 0.25f, 0.17f), // Below knee
                floatArrayOf(sx, 0.43f, fz * 0.82f,        0.068f, 0.072f, 0.04f, 0.04f, 1.65f, 0.40f, 0.29f, 0.20f), // Turned-over leather boot cuff!
                floatArrayOf(sx, 0.47f, fz * 0.78f,        0.064f, 0.068f, 0.04f, 0.04f, 1.80f, 0.37f, 0.27f, 0.19f)  // Cuff lip
            )
            body.addLoftedRings(0, bootRings, segs = 10, axisMode = 1, capStart = true, capEnd = true, uScale = 1.0f)
            // Contoured leather foot instep, toe box & stitched boot sole + brass ankle buckle!
            body.addEllipsoid(0, sx, 0.042f, fz + 0.068f, 0.054f, 0.042f, 0.105f, 4, 8, 0.29f, 0.20f, 0.14f)
            body.addBox(0, sx, 0.00f, fz + 0.048f, 0.102f, 0.024f, 0.235f, 0.19f, 0.14f, 0.11f)
            metal.addBox(0, sx * 1.46f, 0.38f, fz * 0.85f, 0.018f, 0.026f, 0.028f, 0.92f, 0.76f, 0.28f)

            // Tailored Wool Breeches (knee -> athletic thigh -> hip blend!)
            val thighRings = arrayOf(
                floatArrayOf(sx,         0.45f, fz * 0.78f, 0.058f, 0.064f, 0.04f, 0.04f, 0.20f, 0.56f, 0.50f, 0.40f), // Knee cap
                floatArrayOf(sx * 0.96f, 0.62f, (fz + hz) * 0.5f, 0.078f, 0.088f, 0.04f, 0.04f, 0.75f, 0.62f, 0.56f, 0.45f), // Mid thigh
                floatArrayOf(sx * 0.88f, 0.80f, hz,         0.088f, 0.096f, 0.04f, 0.04f, 1.35f, 0.60f, 0.54f, 0.43f), // Upper thigh
                floatArrayOf(sx * 0.66f, 0.88f, 0f,         0.084f, 0.090f, 0.04f, 0.04f, 1.65f, 0.55f, 0.49f, 0.39f)  // Hip socket
            )
            body.addLoftedRings(0, thighRings, segs = 10, axisMode = 1, capStart = false, capEnd = true, uScale = 1.0f)
        }
        // Pelvis bridge smoothly joining both thighs
        body.addEllipsoid(0, 0f, 0.86f, 0f, 0.165f, 0.095f, 0.118f, 4, 10, 0.54f, 0.48f, 0.38f)

        // --- BONE 1: SCULPTED HUMAN TORSO, LAYERED TUNIC/JERKIN/MANTLE, BACK QUIVER & ULTRA-DETAILED HUMAN HEAD (y = 0.72..1.78) ---
        // 1A. Fluted Medieval Forest-Green Tunic Skirt + Athletic Tapered Torso + Broad Sculpted Shoulders (10 rings x 14 segs!)
        val torsoRings = arrayOf(
            floatArrayOf(0f, 0.70f,  0.00f, 0.215f, 0.155f, 0.06f, 0.06f, 0.20f, 0.86f, 0.86f, 0.86f), // Flared tunic hem over thighs
            floatArrayOf(0f, 0.82f,  0.00f, 0.185f, 0.135f, 0.05f, 0.05f, 0.55f, 0.92f, 0.92f, 0.92f), // Lower hips
            floatArrayOf(0f, 0.93f,  0.00f, 0.158f, 0.118f, 0.04f, 0.04f, 0.90f, 0.95f, 0.95f, 0.95f), // Tapered athletic waist (cinched by belt)
            floatArrayOf(0f, 1.05f,  0.005f, 0.172f, 0.128f, 0.05f, 0.05f, 1.28f, 0.97f, 0.97f, 0.97f), // Lower ribcage
            floatArrayOf(0f, 1.20f,  0.012f, 0.195f, 0.138f, 0.05f, 0.05f, 1.72f, 1.00f, 1.00f, 1.00f), // Broad muscular pectoral chest
            floatArrayOf(0f, 1.33f,  0.008f, 0.212f, 0.132f, 0.06f, 0.06f, 2.10f, 1.00f, 1.00f, 1.00f), // Upper chest & clavicle breadth
            floatArrayOf(0f, 1.40f,  0.00f,  0.192f, 0.112f, 0.08f, 0.06f, 2.34f, 0.97f, 0.97f, 0.97f), // Sloping trapezius shoulders
            floatArrayOf(0f, 1.44f,  0.00f,  0.088f, 0.080f, 0.04f, 0.04f, 2.52f, 0.92f, 0.92f, 0.92f)  // Tunic neckline collar
        )
        coat.addLoftedRings(1, torsoRings, segs = 14, axisMode = 1, capStart = true, capEnd = true, uScale = 1.6f)

        // 1B. Fitted Stitched Leather Archer's Jerkin / Vest + Cinched Leather Belt, Brass Buckle & Hip Pouch!
        val jerkinRings = arrayOf(
            floatArrayOf(0f, 0.93f, 0.002f, 0.164f, 0.123f, 0.04f, 0.04f, 0.20f, 0.44f, 0.30f, 0.19f),
            floatArrayOf(0f, 1.08f, 0.008f, 0.180f, 0.134f, 0.04f, 0.04f, 0.72f, 0.48f, 0.33f, 0.21f),
            floatArrayOf(0f, 1.24f, 0.015f, 0.202f, 0.144f, 0.04f, 0.04f, 1.26f, 0.50f, 0.35f, 0.22f),
            floatArrayOf(0f, 1.35f, 0.010f, 0.188f, 0.128f, 0.05f, 0.05f, 1.64f, 0.46f, 0.31f, 0.20f)
        )
        body.addLoftedRings(1, jerkinRings, segs = 12, axisMode = 1, capStart = true, capEnd = true, uScale = 1.4f)
        // Laced front chest eyelets + brass belt buckle + leather waist belt + hip arrow-wax pouch
        body.addCylinder(1, 0f, 0.91f, 0f, 0.174f, 0.170f, 0.068f, 12, 0.30f, 0.20f, 0.13f)
        metal.addBox(1, 0f, 0.915f, 0.145f, 0.072f, 0.062f, 0.028f, 0.96f, 0.80f, 0.28f) // Brass belt buckle
        for (li in 0 until 4) {
            body.addSegment(1, -0.028f, 1.06f + li * 0.068f, 0.146f, 0.028f, 1.06f + li * 0.068f, 0.146f, 0.007f, 0.007f, 4, 0.76f, 0.64f, 0.46f)
        }
        body.addBox(1, -0.172f, 0.83f, 0.03f, 0.062f, 0.105f, 0.095f, 0.36f, 0.24f, 0.15f) // Hip leather pouch
        metal.addEllipsoid(1, -0.202f, 0.89f, 0.03f, 0.012f, 0.014f, 0.014f, 3, 5, 0.94f, 0.78f, 0.28f)

        // 1C. Draped Ranger Shoulder Mantle & Folded Hood resting naturally around shoulders & nape!
        val mantleRings = arrayOf(
            floatArrayOf(0f, 1.29f, -0.01f, 0.228f, 0.156f, 0.05f, 0.05f, 0.20f, 0.84f, 0.84f, 0.84f),
            floatArrayOf(0f, 1.38f, -0.01f, 0.214f, 0.140f, 0.05f, 0.05f, 0.65f, 0.92f, 0.92f, 0.92f),
            floatArrayOf(0f, 1.44f, -0.01f, 0.118f, 0.112f, 0.04f, 0.04f, 1.05f, 0.88f, 0.88f, 0.88f)
        )
        coat.addLoftedRings(1, mantleRings, segs = 14, axisMode = 1, capStart = false, capEnd = true, uScale = 1.4f)
        coat.addEllipsoid(1, 0f, 1.41f, -0.105f, 0.125f, 0.068f, 0.088f, 4, 8, 0.82f, 0.82f, 0.82f) // Folded hood behind neck
        // Diagonal stitched leather quiver baldric strap across chest + brass clasp
        body.addSegment(1, -0.14f, 1.39f, 0.11f, 0.16f, 0.95f, 0.12f, 0.022f, 0.022f, 5, 0.30f, 0.20f, 0.13f)
        body.addSegment(1, -0.14f, 1.39f, -0.12f, 0.16f, 0.95f, -0.13f, 0.022f, 0.022f, 5, 0.30f, 0.20f, 0.13f)
        metal.addEllipsoid(1, -0.06f, 1.27f, 0.135f, 0.024f, 0.026f, 0.014f, 3, 5, 0.95f, 0.79f, 0.28f)

        // 1D. Stitched Leather Back Quiver with Brass Rim Bands + 6 Individual Feathered Arrows!
        body.addSegment(1, 0.11f, 0.92f, -0.19f, -0.13f, 1.42f, -0.18f, 0.048f, 0.066f, 8, 0.42f, 0.28f, 0.17f)
        metal.addSegment(1, -0.115f, 1.38f, -0.18f, -0.132f, 1.425f, -0.18f, 0.070f, 0.070f, 8, 0.92f, 0.76f, 0.28f) // Brass quiver rim
        metal.addSegment(1,  0.075f, 0.98f, -0.19f,  0.058f, 1.02f, -0.19f, 0.054f, 0.054f, 8, 0.92f, 0.76f, 0.28f) // Lower brass band
        val qOffs = arrayOf(
            floatArrayOf(-0.028f,  0.018f), floatArrayOf(0.005f,  0.025f), floatArrayOf(0.030f,  0.010f),
            floatArrayOf(-0.020f, -0.020f), floatArrayOf(0.012f, -0.022f), floatArrayOf(0.000f,  0.000f)
        )
        for ((qi, qo) in qOffs.withIndex()) {
            val ax0 = -0.13f + qo[0]; val az0 = -0.18f + qo[1]
            val ax1 = ax0 - 0.075f; val ay1 = 1.58f + (qi % 3) * 0.018f; val az1 = az0 - 0.01f
            body.addSegment(1, ax0, 1.40f, az0, ax1, ay1, az1, 0.008f, 0.008f, 4, 0.78f, 0.64f, 0.42f) // Ash arrow shaft
            // Crisp white & crimson goose-feather fletchings
            val isRed = (qi % 2 == 0)
            val fr = if (isRed) 0.86f else 0.96f; val fg = if (isRed) 0.22f else 0.94f; val fb = if (isRed) 0.18f else 0.88f
            body.addSegment(1, ax0 - 0.042f, 1.50f, az0, ax1, ay1 + 0.01f, az1, 0.020f, 0.014f, 4, fr, fg, fb)
        }

        // 1E. Sculpted Anatomical Human Neck & Throat (y = 1.41..1.55)
        val neckRings = arrayOf(
            floatArrayOf(0f, 1.41f, 0.00f, 0.068f, 0.066f, 0.04f, 0.04f, 0.20f, 0.86f, 0.70f, 0.58f), // Base of neck / collarbones
            floatArrayOf(0f, 1.48f, 0.005f, 0.056f, 0.058f, 0.04f, 0.04f, 0.65f, 0.92f, 0.76f, 0.64f), // Mid neck
            floatArrayOf(0f, 1.55f, 0.005f, 0.058f, 0.060f, 0.04f, 0.04f, 1.05f, 0.90f, 0.74f, 0.62f)  // Under jaw / throat
        )
        body.addLoftedRings(1, neckRings, segs = 10, axisMode = 1, capStart = true, capEnd = true, uScale = 1.0f)

        // 1F. ULTRA-DETAILED SCULPTED REALISTIC HUMAN HEAD & FACE (y = 1.52..1.75, 9 rings x 14 segs!)
        val headRings = arrayOf(
            floatArrayOf(0f, 1.528f, 0.040f, 0.044f, 0.056f, 0.12f, 0.04f, 0.20f, 0.92f, 0.76f, 0.64f), // Sculpted pointed chin
            floatArrayOf(0f, 1.558f, 0.022f, 0.068f, 0.082f, 0.08f, 0.04f, 0.48f, 0.94f, 0.78f, 0.66f), // Jawline & lower mouth
            floatArrayOf(0f, 1.596f, 0.014f, 0.082f, 0.098f, 0.06f, 0.04f, 0.80f, 0.96f, 0.81f, 0.69f), // Cheeks & upper lip
            floatArrayOf(0f, 1.635f, 0.010f, 0.088f, 0.104f, 0.04f, 0.04f, 1.12f, 0.97f, 0.82f, 0.70f), // High cheekbones & mid-nose
            floatArrayOf(0f, 1.668f, 0.006f, 0.087f, 0.103f, 0.04f, 0.04f, 1.40f, 0.95f, 0.80f, 0.68f), // Eye orbits & temples
            floatArrayOf(0f, 1.696f, 0.002f, 0.090f, 0.107f, 0.04f, 0.04f, 1.68f, 0.96f, 0.81f, 0.69f), // Prominent brow ridge & forehead
            floatArrayOf(0f, 1.728f, -0.005f, 0.084f, 0.100f, 0.04f, 0.04f, 1.98f, 0.94f, 0.79f, 0.67f), // Upper forehead & parietal
            floatArrayOf(0f, 1.750f, -0.010f, 0.062f, 0.074f, 0.04f, 0.04f, 2.22f, 0.90f, 0.75f, 0.64f)  // Crown of cranium
        )
        body.addLoftedRings(1, headRings, segs = 14, axisMode = 1, capStart = true, capEnd = true, uScale = 1.2f)

        // Sculpted Human Facial Features: Nasal Bridge & Tip, Lips, Chin, Ears, Eyebrows & Expressive Glossy Eyes!
        body.addSegment(1, 0f, 1.664f, 0.102f, 0f, 1.616f, 0.124f, 0.013f, 0.016f, 6, 0.96f, 0.80f, 0.68f) // Straight nasal bridge & tip
        body.addEllipsoid(1, 0f, 1.614f, 0.114f, 0.020f, 0.011f, 0.014f, 3, 5, 0.92f, 0.75f, 0.63f) // Nostril wings
        body.addEllipsoid(1, 0f, 1.578f, 0.104f, 0.028f, 0.009f, 0.011f, 3, 6, 0.80f, 0.56f, 0.49f) // Upper lip
        body.addEllipsoid(1, 0f, 1.568f, 0.102f, 0.025f, 0.009f, 0.011f, 3, 6, 0.82f, 0.58f, 0.51f) // Lower lip
        // Subtle neatly trimmed medieval archer's jawline shadow / goatee accent
        body.addEllipsoid(1, 0f, 1.536f, 0.072f, 0.042f, 0.024f, 0.036f, 3, 6, 0.44f, 0.34f, 0.27f)
        for (sx in floatArrayOf(-1f, 1f)) {
            // Sculpted outer human ear
            body.addEllipsoid(1, sx * 0.090f, 1.640f, -0.004f, 0.016f, 0.030f, 0.020f, 3, 6, 0.92f, 0.76f, 0.64f)
            // Sclera eye base + glossy dark iris + crisp white specular catchlight + sculpted brow ridge & dark eyebrow!
            body.addEllipsoid(1, sx * 0.033f, 1.656f, 0.096f, 0.017f, 0.010f, 0.010f, 3, 6, 0.95f, 0.93f, 0.90f)
            metal.addEllipsoid(1, sx * 0.033f, 1.656f, 0.103f, 0.009f, 0.009f, 0.007f, 3, 6, 0.14f, 0.10f, 0.08f) // Glossy iris/pupil
            metal.addEllipsoid(1, sx * 0.037f, 1.659f, 0.108f, 0.003f, 0.003f, 0.003f, 3, 4, 0.98f, 0.98f, 1.00f) // Catchlight dot
            body.addSegment(1, sx * 0.014f, 1.676f, 0.102f, sx * 0.054f, 1.674f, 0.092f, 0.007f, 0.005f, 4, 0.26f, 0.19f, 0.14f) // Expressive eyebrow
        }
        // Layered Textured Dark-Brown Hair framing temples, forehead fringe & back nape!
        body.addEllipsoid(1, 0f, 1.685f, -0.022f, 0.094f, 0.096f, 0.104f, 5, 10, 0.28f, 0.20f, 0.14f)
        for (hi in -3..3) {
            val ang = hi * 0.34f
            val hx = sin(ang) * 0.092f; val hz = -cos(ang) * 0.096f - 0.010f
            body.addSegment(1, hx, 1.65f, hz, hx * 1.06f, 1.545f, hz * 1.05f, 0.024f, 0.012f, 5, 0.25f, 0.18f, 0.13f)
        }
        for (sx in floatArrayOf(-1f, 1f)) {
            body.addSegment(1, sx * 0.082f, 1.69f, 0.032f, sx * 0.086f, 1.62f, 0.026f, 0.018f, 0.010f, 4, 0.26f, 0.19f, 0.13f) // Sideburns
        }

        // 1G. Classic Medieval Sculpted Bycocket Ranger's Cap + Brass Hatpin & Sweeping Pheasant Feather Plume!
        val capRings = arrayOf(
            floatArrayOf(0f, 1.695f, -0.005f, 0.118f, 0.148f, 0.14f, 0.05f, 0.20f, 0.88f, 0.88f, 0.88f), // Sculpted turned-up brim
            floatArrayOf(0f, 1.725f, -0.008f, 0.104f, 0.132f, 0.12f, 0.05f, 0.55f, 0.96f, 0.96f, 0.96f), // Cap band
            floatArrayOf(0f, 1.768f, -0.025f, 0.092f, 0.112f, 0.10f, 0.05f, 1.00f, 0.98f, 0.98f, 0.98f), // Tapered crown
            floatArrayOf(0f, 1.805f, -0.068f, 0.048f, 0.056f, 0.10f, 0.05f, 1.45f, 0.92f, 0.92f, 0.92f)  // Swept peaked point!
        )
        coat.addLoftedRings(1, capRings, segs = 12, axisMode = 1, capStart = true, capEnd = true, uScale = 1.2f)
        metal.addEllipsoid(1, 0.096f, 1.725f, 0.020f, 0.016f, 0.020f, 0.022f, 3, 5, 0.96f, 0.80f, 0.28f) // Brass cap brooch
        body.addSegment(1, 0.096f, 1.73f, 0.01f, 0.145f, 1.88f, -0.09f, 0.022f, 0.016f, 5, 0.92f, 0.22f, 0.18f) // Crimson feather plume base
        body.addSegment(1, 0.145f, 1.88f, -0.09f, 0.168f, 1.98f, -0.20f, 0.016f, 0.005f, 4, 0.98f, 0.94f, 0.86f) // Ivory-tipped pheasant tip!

        // --- BONE 2: EXTENDED LEFT BOW ARM, LEATHER BRACER, GLOVED HAND & 11-RING RECURVED YEW LONGBOW + V-BOWSTRING! ---
        // Sculpted Left Arm extending smoothly from shoulder (+0.20, 1.38, 0.01) to bow riser hand (+0.08, 1.38, 0.58)
        coat.addEllipsoid(2, 0.20f, 1.38f, 0.01f, 0.072f, 0.072f, 0.072f, 4, 8, 0.96f, 0.96f, 0.96f) // Rounded deltoid cap
        val leftArmRings = arrayOf(
            floatArrayOf(0.200f, 1.380f, 0.02f, 0.060f, 0.062f, 0.04f, 0.04f, 0.20f, 0.96f, 0.96f, 0.96f), // Upper sleeve / bicep
            floatArrayOf(0.165f, 1.372f, 0.18f, 0.052f, 0.054f, 0.04f, 0.04f, 0.72f, 0.94f, 0.94f, 0.94f), // Mid bicep
            floatArrayOf(0.140f, 1.368f, 0.30f, 0.046f, 0.048f, 0.04f, 0.04f, 1.15f, 0.92f, 0.92f, 0.92f), // Slightly braced elbow
            floatArrayOf(0.112f, 1.374f, 0.44f, 0.043f, 0.045f, 0.04f, 0.04f, 1.60f, 0.90f, 0.90f, 0.90f), // Forearm under bracer
            floatArrayOf(0.088f, 1.378f, 0.54f, 0.036f, 0.036f, 0.04f, 0.04f, 1.95f, 0.88f, 0.88f, 0.88f)  // Tapered wrist
        )
        coat.addLoftedRings(2, leftArmRings, segs = 10, axisMode = 0, capStart = true, capEnd = true, uScale = 1.0f)
        // Stitched Leather Archer's Armguard Bracer strapped to left forearm + brass buckles!
        body.addSegment(2, 0.132f, 1.370f, 0.34f, 0.094f, 1.378f, 0.53f, 0.050f, 0.042f, 8, 0.38f, 0.25f, 0.15f)
        metal.addEllipsoid(2, 0.155f, 1.374f, 0.40f, 0.010f, 0.014f, 0.014f, 3, 4, 0.94f, 0.78f, 0.28f)
        metal.addEllipsoid(2, 0.135f, 1.376f, 0.48f, 0.010f, 0.014f, 0.014f, 3, 4, 0.94f, 0.78f, 0.28f)
        // Detailed Gloved Left Hand + Curled Fingers & Thumb gripping the bow handle!
        body.addEllipsoid(2, 0.082f, 1.380f, 0.585f, 0.038f, 0.042f, 0.048f, 4, 8, 0.34f, 0.23f, 0.15f) // Palm & knuckles
        body.addSegment(2, 0.056f, 1.402f, 0.565f, 0.068f, 1.406f, 0.618f, 0.013f, 0.010f, 4, 0.36f, 0.24f, 0.16f) // Gripping thumb
        body.addSegment(2, 0.104f, 1.390f, 0.605f, 0.064f, 1.386f, 0.620f, 0.016f, 0.014f, 4, 0.32f, 0.21f, 0.14f) // Curled fingers

        // Mastercrafted 1.70m English Yew Longbow (11-ring smooth lofted stave + leather grip + carved horn nocks!)
        val bowRings = arrayOf(
            floatArrayOf(0.08f, 0.62f, 0.365f, 0.011f, 0.013f, 0.04f, 0.04f, 0.10f, 0.22f, 0.19f, 0.17f), // Lower carved horn nock
            floatArrayOf(0.08f, 0.74f, 0.445f, 0.014f, 0.017f, 0.04f, 0.04f, 0.40f, 0.76f, 0.54f, 0.28f), // Lower recurve tip
            floatArrayOf(0.08f, 0.94f, 0.535f, 0.018f, 0.022f, 0.04f, 0.04f, 0.85f, 0.72f, 0.49f, 0.25f), // Lower working limb
            floatArrayOf(0.08f, 1.16f, 0.585f, 0.021f, 0.026f, 0.04f, 0.04f, 1.35f, 0.68f, 0.45f, 0.22f), // Lower fadeout
            floatArrayOf(0.08f, 1.31f, 0.602f, 0.025f, 0.028f, 0.04f, 0.04f, 1.70f, 0.28f, 0.19f, 0.12f), // Leather riser grip bottom
            floatArrayOf(0.08f, 1.38f, 0.606f, 0.026f, 0.029f, 0.04f, 0.04f, 1.86f, 0.30f, 0.20f, 0.13f), // Leather riser grip center
            floatArrayOf(0.08f, 1.45f, 0.602f, 0.025f, 0.028f, 0.04f, 0.04f, 2.02f, 0.28f, 0.19f, 0.12f), // Leather riser grip top
            floatArrayOf(0.08f, 1.60f, 0.585f, 0.021f, 0.026f, 0.04f, 0.04f, 2.38f, 0.68f, 0.45f, 0.22f), // Upper fadeout
            floatArrayOf(0.08f, 1.82f, 0.535f, 0.018f, 0.022f, 0.04f, 0.04f, 2.88f, 0.72f, 0.49f, 0.25f), // Upper working limb
            floatArrayOf(0.08f, 2.02f, 0.445f, 0.014f, 0.017f, 0.04f, 0.04f, 3.32f, 0.76f, 0.54f, 0.28f), // Upper recurve tip
            floatArrayOf(0.08f, 2.14f, 0.365f, 0.011f, 0.013f, 0.04f, 0.04f, 3.60f, 0.22f, 0.19f, 0.17f)  // Upper carved horn nock
        )
        body.addLoftedRings(2, bowRings, segs = 8, axisMode = 1, capStart = true, capEnd = true, uScale = 0.8f)
        // Multi-segment Taut Linen Bowstring (8 vertical segments so the shader bends it into a razor-crisp V-triangle on draw!)
        val strSteps = 8
        for (si in 0 until strSteps) {
            val y0 = 0.62f + (si.toFloat() / strSteps) * (2.14f - 0.62f)
            val y1 = 0.62f + ((si + 1).toFloat() / strSteps) * (2.14f - 0.62f)
            body.addSegment(2, 0.08f, y0, 0.365f, 0.08f, y1, 0.365f, 0.006f, 0.006f, 4, 0.93f, 0.90f, 0.82f)
        }

        // --- BONE 3: SHOULDER-ANCHORED RIGHT DRAWING ARM, 3-FINGER SHOOTING TAB & NOCKED BODKIN ARROW! ---
        coat.addEllipsoid(3, -0.20f, 1.38f, 0.00f, 0.072f, 0.072f, 0.072f, 4, 8, 0.96f, 0.96f, 0.96f) // Right deltoid cap
        val rightArmRings = arrayOf(
            floatArrayOf(-0.200f, 1.380f, 0.00f, 0.060f, 0.062f, 0.04f, 0.04f, 0.20f, 0.96f, 0.96f, 0.96f), // Shoulder root (stays anchored!)
            floatArrayOf(-0.255f, 1.378f, 0.09f, 0.052f, 0.054f, 0.04f, 0.04f, 0.68f, 0.94f, 0.94f, 0.94f), // Upper arm / tricep
            floatArrayOf(-0.285f, 1.376f, 0.18f, 0.048f, 0.050f, 0.04f, 0.04f, 1.12f, 0.92f, 0.92f, 0.92f), // Bent drawing elbow
            floatArrayOf(-0.120f, 1.382f, 0.28f, 0.044f, 0.046f, 0.04f, 0.04f, 1.62f, 0.90f, 0.90f, 0.90f), // Forearm sweeping to string
            floatArrayOf( 0.025f, 1.385f, 0.34f, 0.036f, 0.038f, 0.04f, 0.04f, 2.02f, 0.88f, 0.88f, 0.88f)  // Drawing wrist
        )
        coat.addLoftedRings(3, rightArmRings, segs = 10, axisMode = 0, capStart = true, capEnd = true, uScale = 1.0f)
        // Detailed Gloved Right Drawing Hand + 3-Finger Shooting Tab hooking the bowstring!
        body.addEllipsoid(3, 0.052f, 1.385f, 0.360f, 0.036f, 0.040f, 0.045f, 4, 7, 0.36f, 0.25f, 0.16f)
        body.addSegment(3, 0.068f, 1.385f, 0.362f, 0.084f, 1.385f, 0.372f, 0.015f, 0.012f, 4, 0.44f, 0.30f, 0.19f) // Shooting tab fingers
        // Nocked Ash Arrow resting across bow hand (pulled smoothly back with string on draw!)
        body.addSegment(3, 0.072f, 1.388f, 0.355f, 0.072f, 1.388f, 1.02f, 0.009f, 0.009f, 5, 0.80f, 0.66f, 0.43f) // Ash shaft
        body.addBox(3, 0.072f, 1.388f, 0.43f, 0.056f, 0.008f, 0.12f, 0.96f, 0.94f, 0.88f) // Horizontal white vanes
        body.addBox(3, 0.072f, 1.388f, 0.43f, 0.008f, 0.056f, 0.12f, 0.88f, 0.22f, 0.18f) // Vertical crimson cock-feather!
        metal.addSegment(3, 0.072f, 1.388f, 1.02f, 0.072f, 1.388f, 1.12f, 0.020f, 0.004f, 4, 0.94f, 0.96f, 1.00f) // Steel bodkin tip

        // --- BONE 4: STANDALONE 3D FLYING PARABOLIC BODKIN ARROW ---
        arrow.addSegment(4, 0f, 0f, -0.44f, 0f, 0f, 0.34f, 0.012f, 0.011f, 5, 0.82f, 0.68f, 0.42f) // Wooden shaft
        arrow.addSegment(4, 0f, 0f, 0.34f, 0f, 0f, 0.46f, 0.024f, 0.004f, 4, 0.95f, 0.97f, 1.00f) // Gleaming steel bodkin tip
        arrow.addBox(4, 0f, 0f, -0.35f, 0.082f, 0.010f, 0.14f, 0.98f, 0.96f, 0.90f) // Horizontal goose-feather vanes
        arrow.addBox(4, 0f, 0f, -0.35f, 0.010f, 0.082f, 0.14f, 0.90f, 0.24f, 0.18f) // Vertical crimson cock-feather!

        return ArcherUnitMesh(body.toArray(), coat.toArray(), metal.toArray(), arrow.toArray())
    }

    // =========================================================================
    // 2. ULTRA-PRECISION REALISTIC HUMAN SPEARMAN / PIKEMAN MESH (1.78m Royal Pikeman — ZERO Shield!)
    //    Built with smooth multi-ring lofted 7.5-head human anatomy, sculpted jawline/cheeks/
    //    nose/lips/ears/eyebrows/glossy eyes + catchlights/hair, Renaissance peascod steel cuirass,
    //    articulated hip tassets, steel gorget, swept-brim crested Morion helmet with royal plume,
    //    laminated steel pauldrons & vambraces, folded armored boots with steel knee-cops,
    //    gloved hands gripping a 2.45m ash pike with winged diamond-beveled steel leaf spearhead!
    //    Bone 0: Athletic Braced Legs, Cream Hose, Steel Knee-Cops & Armored Boots (y = 0.00..0.88)
    //    Bone 1: Sculpted Torso, Royal Blue Tabard, Steel Cuirass, Tassets, Gorget, Realistic Face & Morion Helm
    //    Bone 2: Left Forward Guiding Arm (Shoulder-Anchored), Pauldron, Vambrace & Gloved Hand
    //    Bone 3: Right Rear Thrust Arm (Shoulder-Anchored) + 2.45m Winged Steel Leaf Spear & Pennant Tassel!
    // =========================================================================
    fun buildSpearmanUnitMesh(): SpearmanUnitMesh {
        val body = SkinnedAcc()  // Warm realistic skin, dark hair, leather boots/belt/gloves, cream wool hose & ash spear shaft
        val coat = SkinnedAcc()  // Royal blue tabard/surcoat, tunic sleeves, helmet plume & spear pennant tassel (tinted via uActorTint)
        val metal = SkinnedAcc() // Polished steel cuirass, tassets, gorget, morion helm, pauldrons, vambraces, knee-cops, glossy eyes & winged spearhead!

        // --- BONE 0: ATHLETIC BRACED LEGS, CREAM RENAISSANCE HOSE, STEEL KNEE-COPS & ARMORED BOOTS (y = 0.00..0.88) ---
        for (side in 0..1) {
            val sx = if (side == 0) 0.135f else -0.135f // Left foot braced forward (+Z), Right foot braced back (-Z)
            val fz = if (side == 0) 0.12f else -0.11f
            val hz = fz * 0.25f

            // Sculpted Contoured Leather-and-Steel Soldier Boot (ankle -> athletic calf -> leather cuff!)
            val bootRings = arrayOf(
                floatArrayOf(sx, 0.04f, fz,                0.054f, 0.064f, 0.04f, 0.04f, 0.20f, 0.26f, 0.20f, 0.16f),
                floatArrayOf(sx, 0.14f, fz - 0.008f,       0.048f, 0.054f, 0.04f, 0.04f, 0.55f, 0.29f, 0.22f, 0.18f),
                floatArrayOf(sx, 0.29f, fz - 0.014f,       0.062f, 0.068f, 0.04f, 0.04f, 1.05f, 0.32f, 0.24f, 0.19f),
                floatArrayOf(sx, 0.41f, fz * 0.85f,        0.058f, 0.062f, 0.04f, 0.04f, 1.48f, 0.30f, 0.23f, 0.18f),
                floatArrayOf(sx, 0.45f, fz * 0.80f,        0.068f, 0.072f, 0.04f, 0.04f, 1.68f, 0.35f, 0.26f, 0.20f)
            )
            body.addLoftedRings(0, bootRings, segs = 10, axisMode = 1, capStart = true, capEnd = true, uScale = 1.0f)
            body.addEllipsoid(0, sx, 0.042f, fz + 0.070f, 0.056f, 0.044f, 0.108f, 4, 8, 0.25f, 0.19f, 0.15f) // Contoured toe box
            body.addBox(0, sx, 0.00f, fz + 0.050f, 0.106f, 0.025f, 0.240f, 0.17f, 0.13f, 0.11f) // Heavy boot sole
            // Polished steel shin-greave plate & sculpted knee-cop (poleyn)
            metal.addSegment(0, sx, 0.15f, fz + 0.028f, sx, 0.42f, fz * 0.85f + 0.032f, 0.042f, 0.050f, 6, 0.82f, 0.86f, 0.92f)
            metal.addEllipsoid(0, sx, 0.47f, fz * 0.78f + 0.042f, 0.058f, 0.052f, 0.044f, 4, 7, 0.86f, 0.90f, 0.96f)

            // Tailored Cream-Wool Renaissance Breeches (knee -> athletic thigh -> hip socket!)
            val thighRings = arrayOf(
                floatArrayOf(sx,         0.46f, fz * 0.78f, 0.062f, 0.068f, 0.04f, 0.04f, 0.20f, 0.78f, 0.75f, 0.68f),
                floatArrayOf(sx * 0.96f, 0.63f, (fz + hz) * 0.5f, 0.084f, 0.092f, 0.04f, 0.04f, 0.75f, 0.86f, 0.83f, 0.76f),
                floatArrayOf(sx * 0.88f, 0.80f, hz,         0.092f, 0.098f, 0.04f, 0.04f, 1.35f, 0.82f, 0.79f, 0.72f),
                floatArrayOf(sx * 0.66f, 0.88f, 0f,         0.086f, 0.092f, 0.04f, 0.04f, 1.65f, 0.76f, 0.73f, 0.66f)
            )
            body.addLoftedRings(0, thighRings, segs = 10, axisMode = 1, capStart = false, capEnd = true, uScale = 1.0f)
        }
        body.addEllipsoid(0, 0f, 0.86f, 0f, 0.172f, 0.096f, 0.122f, 4, 10, 0.78f, 0.75f, 0.68f)

        // --- BONE 1: SCULPTED HUMAN TORSO, ROYAL BLUE TABARD, STEEL CUIRASS, TASSETS, GORGET, REALISTIC FACE & MORION HELM ---
        // 1A. Fluted Royal-Blue Surcoat Skirt + Broad Athletic Torso (8 rings x 14 segs!)
        val torsoRings = arrayOf(
            floatArrayOf(0f, 0.69f,  0.00f,  0.222f, 0.162f, 0.06f, 0.06f, 0.20f, 0.86f, 0.86f, 0.86f), // Flared royal surcoat hem
            floatArrayOf(0f, 0.82f,  0.00f,  0.192f, 0.140f, 0.05f, 0.05f, 0.55f, 0.92f, 0.92f, 0.92f),
            floatArrayOf(0f, 0.93f,  0.00f,  0.162f, 0.122f, 0.04f, 0.04f, 0.90f, 0.96f, 0.96f, 0.96f), // Cinched waist
            floatArrayOf(0f, 1.07f,  0.005f, 0.178f, 0.132f, 0.05f, 0.05f, 1.32f, 0.98f, 0.98f, 0.98f),
            floatArrayOf(0f, 1.22f,  0.012f, 0.200f, 0.142f, 0.05f, 0.05f, 1.78f, 1.00f, 1.00f, 1.00f), // Muscular chest
            floatArrayOf(0f, 1.34f,  0.008f, 0.216f, 0.136f, 0.06f, 0.06f, 2.14f, 1.00f, 1.00f, 1.00f), // Broad shoulders
            floatArrayOf(0f, 1.41f,  0.00f,  0.196f, 0.116f, 0.08f, 0.06f, 2.38f, 0.96f, 0.96f, 0.96f),
            floatArrayOf(0f, 1.45f,  0.00f,  0.092f, 0.084f, 0.04f, 0.04f, 2.55f, 0.92f, 0.92f, 0.92f)
        )
        coat.addLoftedRings(1, torsoRings, segs = 14, axisMode = 1, capStart = true, capEnd = true, uScale = 1.6f)

        // 1B. Sculpted Renaissance Peascod Steel Cuirass (Breastplate & Backplate) + Articulated Tassets + Steel Gorget!
        val cuirassRings = arrayOf(
            floatArrayOf(0f, 0.94f, 0.005f, 0.176f, 0.136f, 0.06f, 0.04f, 0.20f, 0.80f, 0.84f, 0.90f), // Waist fauld flare
            floatArrayOf(0f, 1.04f, 0.014f, 0.184f, 0.148f, 0.10f, 0.04f, 0.58f, 0.86f, 0.90f, 0.96f), // Peascod central ridge belly
            floatArrayOf(0f, 1.19f, 0.018f, 0.206f, 0.156f, 0.10f, 0.04f, 1.12f, 0.90f, 0.93f, 0.98f), // Broad domed steel chest
            floatArrayOf(0f, 1.33f, 0.012f, 0.212f, 0.146f, 0.08f, 0.04f, 1.62f, 0.88f, 0.91f, 0.97f), // Upper breastplate rim
            floatArrayOf(0f, 1.39f, 0.004f, 0.168f, 0.122f, 0.06f, 0.04f, 1.88f, 0.84f, 0.88f, 0.94f)  // Shoulder clasp edge
        )
        metal.addLoftedRings(1, cuirassRings, segs = 14, axisMode = 1, capStart = true, capEnd = true, uScale = 1.5f)
        // Gilded brass breastplate center V-trim & neck gorget collar!
        metal.addSegment(1, 0f, 1.36f, 0.148f, 0f, 1.02f, 0.162f, 0.012f, 0.010f, 4, 0.96f, 0.80f, 0.28f)
        val gorgetRings = arrayOf(
            floatArrayOf(0f, 1.37f, 0.004f, 0.158f, 0.126f, 0.04f, 0.04f, 0.20f, 0.84f, 0.88f, 0.94f),
            floatArrayOf(0f, 1.43f, 0.004f, 0.096f, 0.094f, 0.04f, 0.04f, 0.65f, 0.88f, 0.91f, 0.97f),
            floatArrayOf(0f, 1.47f, 0.004f, 0.082f, 0.080f, 0.04f, 0.04f, 0.95f, 0.96f, 0.80f, 0.28f) // Gilded gorget lip
        )
        metal.addLoftedRings(1, gorgetRings, segs = 12, axisMode = 1, capStart = false, capEnd = true, uScale = 1.2f)
        // Articulated Steel Hip Tassets protecting upper thighs + leather waist belt & gilded buckle + side dagger!
        for (sx in floatArrayOf(-1f, 1f)) {
            metal.addBox(1, sx * 0.125f, 0.72f, 0.118f, 0.135f, 0.21f, 0.042f, 0.84f, 0.88f, 0.94f)
            metal.addBox(1, sx * 0.125f, 0.715f, 0.122f, 0.138f, 0.024f, 0.046f, 0.96f, 0.80f, 0.28f) // Gilded tasset trim
            metal.addBox(1, sx * 0.175f, 0.74f, 0.01f, 0.042f, 0.19f, 0.145f, 0.80f, 0.84f, 0.90f) // Side hip guard
        }
        body.addCylinder(1, 0f, 0.91f, 0f, 0.184f, 0.180f, 0.068f, 12, 0.30f, 0.21f, 0.14f)
        metal.addBox(1, 0f, 0.915f, 0.156f, 0.078f, 0.064f, 0.030f, 0.96f, 0.80f, 0.28f) // Gilded belt buckle
        // Sheathed side rondel dagger at left hip
        body.addSegment(1, 0.195f, 0.92f, 0.04f, 0.225f, 0.68f, -0.06f, 0.020f, 0.012f, 5, 0.28f, 0.19f, 0.13f)
        metal.addEllipsoid(1, 0.190f, 0.95f, 0.055f, 0.022f, 0.022f, 0.022f, 3, 5, 0.96f, 0.80f, 0.28f)

        // 1C. Sculpted Anatomical Human Neck & Ultra-Detailed Face (y = 1.44..1.75, matching 7.5-head realism!)
        val neckRings = arrayOf(
            floatArrayOf(0f, 1.44f, 0.004f, 0.064f, 0.062f, 0.04f, 0.04f, 0.20f, 0.86f, 0.70f, 0.58f),
            floatArrayOf(0f, 1.50f, 0.005f, 0.056f, 0.058f, 0.04f, 0.04f, 0.65f, 0.92f, 0.76f, 0.64f),
            floatArrayOf(0f, 1.55f, 0.005f, 0.058f, 0.060f, 0.04f, 0.04f, 1.00f, 0.90f, 0.74f, 0.62f)
        )
        body.addLoftedRings(1, neckRings, segs = 10, axisMode = 1, capStart = true, capEnd = true, uScale = 1.0f)

        val headRings = arrayOf(
            floatArrayOf(0f, 1.530f, 0.040f, 0.045f, 0.056f, 0.12f, 0.04f, 0.20f, 0.92f, 0.76f, 0.64f), // Firm sculpted chin
            floatArrayOf(0f, 1.560f, 0.022f, 0.070f, 0.084f, 0.08f, 0.04f, 0.48f, 0.94f, 0.78f, 0.66f), // Strong jawline
            floatArrayOf(0f, 1.598f, 0.014f, 0.084f, 0.099f, 0.06f, 0.04f, 0.80f, 0.96f, 0.81f, 0.69f), // Cheeks & mouth
            floatArrayOf(0f, 1.637f, 0.010f, 0.089f, 0.105f, 0.04f, 0.04f, 1.12f, 0.97f, 0.82f, 0.70f), // Cheekbones & mid-nose
            floatArrayOf(0f, 1.670f, 0.006f, 0.088f, 0.104f, 0.04f, 0.04f, 1.40f, 0.95f, 0.80f, 0.68f), // Eye orbits & temples
            floatArrayOf(0f, 1.698f, 0.002f, 0.091f, 0.108f, 0.04f, 0.04f, 1.68f, 0.96f, 0.81f, 0.69f), // Brow ridge & forehead
            floatArrayOf(0f, 1.730f, -0.005f, 0.084f, 0.100f, 0.04f, 0.04f, 1.98f, 0.94f, 0.79f, 0.67f)
        )
        body.addLoftedRings(1, headRings, segs = 14, axisMode = 1, capStart = true, capEnd = true, uScale = 1.2f)
        // Realistic Facial Features: Straight Nose, Lips, Trimmed Pikeman Mustache/Beard, Ears, Eyebrows & Glossy Eyes!
        body.addSegment(1, 0f, 1.666f, 0.103f, 0f, 1.618f, 0.125f, 0.013f, 0.016f, 6, 0.96f, 0.80f, 0.68f) // Nose bridge
        body.addEllipsoid(1, 0f, 1.616f, 0.115f, 0.020f, 0.011f, 0.014f, 3, 5, 0.92f, 0.75f, 0.63f) // Nostril wings
        body.addEllipsoid(1, 0f, 1.579f, 0.105f, 0.028f, 0.009f, 0.011f, 3, 6, 0.79f, 0.55f, 0.48f) // Upper lip
        body.addEllipsoid(1, 0f, 1.569f, 0.103f, 0.025f, 0.009f, 0.011f, 3, 6, 0.81f, 0.57f, 0.50f) // Lower lip
        // Trimmed Renaissance Pikeman Mustache & Short Chin Beard
        body.addSegment(1, -0.036f, 1.586f, 0.100f, 0.036f, 1.586f, 0.100f, 0.010f, 0.010f, 5, 0.28f, 0.21f, 0.15f)
        body.addEllipsoid(1, 0f, 1.538f, 0.074f, 0.046f, 0.026f, 0.040f, 3, 6, 0.30f, 0.22f, 0.16f)
        for (sx in floatArrayOf(-1f, 1f)) {
            body.addEllipsoid(1, sx * 0.091f, 1.642f, -0.004f, 0.016f, 0.030f, 0.020f, 3, 6, 0.92f, 0.76f, 0.64f) // Ear
            body.addEllipsoid(1, sx * 0.033f, 1.658f, 0.097f, 0.017f, 0.010f, 0.010f, 3, 6, 0.95f, 0.93f, 0.90f) // Sclera
            metal.addEllipsoid(1, sx * 0.033f, 1.658f, 0.104f, 0.009f, 0.009f, 0.007f, 3, 6, 0.14f, 0.10f, 0.08f) // Glossy iris
            metal.addEllipsoid(1, sx * 0.037f, 1.661f, 0.109f, 0.003f, 0.003f, 0.003f, 3, 4, 0.98f, 0.98f, 1.00f) // Catchlight
            body.addSegment(1, sx * 0.014f, 1.678f, 0.103f, sx * 0.054f, 1.676f, 0.093f, 0.007f, 0.005f, 4, 0.25f, 0.18f, 0.13f) // Brow
            // Dark-brown hair sideburns & leather helmet chinstrap framing the cheek!
            body.addSegment(1, sx * 0.084f, 1.68f, 0.025f, sx * 0.084f, 1.61f, 0.020f, 0.016f, 0.010f, 4, 0.25f, 0.18f, 0.13f)
            body.addSegment(1, sx * 0.094f, 1.67f, 0.005f, sx * 0.052f, 1.545f, 0.045f, 0.010f, 0.010f, 4, 0.30f, 0.20f, 0.13f)
        }
        // Hair nape beneath back of morion helmet
        body.addEllipsoid(1, 0f, 1.64f, -0.052f, 0.088f, 0.072f, 0.074f, 4, 8, 0.26f, 0.19f, 0.14f)

        // 1D. Sculpted Iconic Renaissance Steel Morion Helmet (Boat-Shaped Swept Brim + Tall Gilded Comb Crest + Flowing Plume!)
        val morionBrimRings = arrayOf(
            floatArrayOf(0f, 1.685f,  0.00f, 0.134f, 0.185f, 0.16f, 0.06f, 0.20f, 0.80f, 0.84f, 0.90f), // Swept upturned boat brim
            floatArrayOf(0f, 1.712f,  0.00f, 0.112f, 0.138f, 0.10f, 0.05f, 0.55f, 0.86f, 0.90f, 0.96f), // Helmet brow band
            floatArrayOf(0f, 1.758f, -0.004f, 0.104f, 0.124f, 0.08f, 0.05f, 1.00f, 0.90f, 0.93f, 0.98f), // Domed steel bowl
            floatArrayOf(0f, 1.800f, -0.006f, 0.068f, 0.086f, 0.14f, 0.05f, 1.45f, 0.88f, 0.91f, 0.97f), // Upper skull
            floatArrayOf(0f, 1.818f, -0.006f, 0.028f, 0.042f, 0.18f, 0.04f, 1.70f, 0.84f, 0.88f, 0.94f)
        )
        metal.addLoftedRings(1, morionBrimRings, segs = 14, axisMode = 1, capStart = true, capEnd = true, uScale = 1.4f)
        // Tall sculpted arched Morion Comb Crest with gilded brass trim & brass brim rosettes!
        val combRings = arrayOf(
            floatArrayOf(0f, 1.78f,  0.125f, 0.014f, 0.022f, 0.25f, 0.05f, 0.20f, 0.96f, 0.80f, 0.28f),
            floatArrayOf(0f, 1.84f,  0.065f, 0.018f, 0.058f, 0.30f, 0.05f, 0.65f, 0.88f, 0.91f, 0.96f),
            floatArrayOf(0f, 1.86f,  0.000f, 0.020f, 0.068f, 0.32f, 0.05f, 1.10f, 0.96f, 0.80f, 0.28f),
            floatArrayOf(0f, 1.84f, -0.065f, 0.018f, 0.058f, 0.30f, 0.05f, 1.55f, 0.88f, 0.91f, 0.96f),
            floatArrayOf(0f, 1.78f, -0.125f, 0.014f, 0.022f, 0.25f, 0.05f, 2.00f, 0.96f, 0.80f, 0.28f)
        )
        metal.addLoftedRings(1, combRings, segs = 8, axisMode = 0, capStart = true, capEnd = true, uScale = 1.0f)
        // Sweeping Royal Horsehair/Feather Plume trailing behind the helmet comb!
        coat.addSegment(1, 0f, 1.82f, -0.11f, 0f, 1.94f, -0.22f, 0.036f, 0.026f, 6, 0.98f, 0.96f, 0.94f)
        coat.addSegment(1, 0f, 1.94f, -0.22f, 0f, 1.83f, -0.35f, 0.026f, 0.008f, 5, 0.92f, 0.90f, 0.88f)

        // --- BONE 2: SHOULDER-ANCHORED LEFT FORWARD GUIDING ARM + STEEL PAULDRON, VAMBRACE & GLOVED HAND ---
        // Laminated Steel Shoulder Pauldron (stays anchored cleanly on left shoulder (+0.21, 1.38, 0.01)!)
        metal.addEllipsoid(2, 0.215f, 1.385f, 0.01f, 0.090f, 0.068f, 0.098f, 4, 8, 0.86f, 0.90f, 0.96f)
        metal.addEllipsoid(2, 0.222f, 1.335f, 0.02f, 0.080f, 0.050f, 0.086f, 3, 7, 0.82f, 0.86f, 0.92f)
        val leftArmRings = arrayOf(
            floatArrayOf(0.210f, 1.375f, 0.01f, 0.060f, 0.062f, 0.04f, 0.04f, 0.20f, 0.96f, 0.96f, 0.96f), // Shoulder root
            floatArrayOf(0.185f, 1.245f, 0.14f, 0.052f, 0.054f, 0.04f, 0.04f, 0.72f, 0.94f, 0.94f, 0.94f), // Bicep
            floatArrayOf(0.145f, 1.150f, 0.25f, 0.048f, 0.050f, 0.04f, 0.04f, 1.18f, 0.92f, 0.92f, 0.92f), // Elbow
            floatArrayOf(0.030f, 1.148f, 0.36f, 0.044f, 0.046f, 0.04f, 0.04f, 1.65f, 0.90f, 0.90f, 0.90f), // Forearm
            floatArrayOf(-0.075f, 1.150f, 0.44f, 0.038f, 0.038f, 0.04f, 0.04f, 2.02f, 0.88f, 0.88f, 0.88f) // Wrist at spear
        )
        coat.addLoftedRings(2, leftArmRings, segs = 10, axisMode = 0, capStart = true, capEnd = true, uScale = 1.0f)
        // Polished steel elbow couter + vambrace forearm plate + detailed gloved guiding hand gripping the ash shaft!
        metal.addEllipsoid(2, 0.152f, 1.145f, 0.255f, 0.054f, 0.052f, 0.058f, 3, 6, 0.86f, 0.90f, 0.96f)
        metal.addSegment(2, 0.115f, 1.148f, 0.285f, -0.055f, 1.150f, 0.425f, 0.049f, 0.042f, 7, 0.84f, 0.88f, 0.94f)
        body.addEllipsoid(2, -0.105f, 1.150f, 0.455f, 0.042f, 0.044f, 0.050f, 4, 8, 0.32f, 0.22f, 0.15f) // Gloved hand
        body.addSegment(2, -0.135f, 1.168f, 0.455f, -0.090f, 1.172f, 0.485f, 0.015f, 0.012f, 4, 0.34f, 0.23f, 0.16f) // Curled fingers

        // --- BONE 3: SHOULDER-ANCHORED RIGHT REAR THRUSTING ARM + 2.45m MASTER-FORGED ASH SPEAR & WINGED STEEL LEAF BLADE! ---
        metal.addEllipsoid(3, -0.215f, 1.385f, 0.00f, 0.090f, 0.068f, 0.098f, 4, 8, 0.86f, 0.90f, 0.96f)
        metal.addEllipsoid(3, -0.222f, 1.335f, -0.01f, 0.080f, 0.050f, 0.086f, 3, 7, 0.82f, 0.86f, 0.92f)
        val rightArmRings = arrayOf(
            floatArrayOf(-0.210f, 1.375f,  0.00f, 0.060f, 0.062f, 0.04f, 0.04f, 0.20f, 0.96f, 0.96f, 0.96f), // Shoulder root (anchored!)
            floatArrayOf(-0.245f, 1.240f, -0.04f, 0.052f, 0.054f, 0.04f, 0.04f, 0.72f, 0.94f, 0.94f, 0.94f), // Bicep
            floatArrayOf(-0.255f, 1.115f, -0.09f, 0.048f, 0.050f, 0.04f, 0.04f, 1.18f, 0.92f, 0.92f, 0.92f), // Rear braced elbow
            floatArrayOf(-0.200f, 1.112f,  0.03f, 0.044f, 0.046f, 0.04f, 0.04f, 1.65f, 0.90f, 0.90f, 0.90f), // Forearm
            floatArrayOf(-0.155f, 1.112f,  0.13f, 0.038f, 0.038f, 0.04f, 0.04f, 2.02f, 0.88f, 0.88f, 0.88f)  // Thrusting wrist
        )
        coat.addLoftedRings(3, rightArmRings, segs = 10, axisMode = 0, capStart = true, capEnd = true, uScale = 1.0f)
        metal.addEllipsoid(3, -0.262f, 1.112f, -0.095f, 0.054f, 0.052f, 0.058f, 3, 6, 0.86f, 0.90f, 0.96f)
        metal.addSegment(3, -0.240f, 1.112f, -0.065f, -0.165f, 1.112f, 0.115f, 0.049f, 0.042f, 7, 0.84f, 0.88f, 0.94f)
        body.addEllipsoid(3, -0.145f, 1.112f, 0.150f, 0.044f, 0.044f, 0.052f, 4, 8, 0.32f, 0.22f, 0.15f) // Rear gloved thrust hand
        body.addSegment(3, -0.118f, 1.132f, 0.150f, -0.165f, 1.134f, 0.175f, 0.015f, 0.012f, 4, 0.34f, 0.23f, 0.16f)

        // 2.45m Mastercrafted Ash Pike/Spear running cleanly through BOTH gloved hands (-0.145, 1.11, 0.15 -> -0.11, 1.15, 0.45)!
        // Iron butt-spike (saucer shoe) + tapered hardwood shaft + stitched leather handgrips!
        metal.addSegment(3, -0.158f, 1.035f, -0.68f, -0.154f, 1.048f, -0.58f, 0.008f, 0.025f, 6, 0.78f, 0.82f, 0.88f) // Iron butt-spike
        body.addSegment(3, -0.154f, 1.048f, -0.58f, -0.132f, 1.290f, 1.48f, 0.023f, 0.021f, 8, 0.64f, 0.48f, 0.30f) // Ash wood pole
        body.addSegment(3, -0.148f, 1.102f,  0.04f, -0.139f, 1.164f, 0.56f, 0.026f, 0.026f, 8, 0.30f, 0.20f, 0.13f) // Leather grip wrap
        // Gilded reinforcement socket collar + steel langet straps + double-sided flowing Royal Pennant Tassel!
        metal.addSegment(3, -0.132f, 1.290f, 1.48f, -0.130f, 1.300f, 1.56f, 0.031f, 0.029f, 8, 0.96f, 0.80f, 0.28f) // Gilded collar
        metal.addSegment(3, -0.133f, 1.270f, 1.28f, -0.131f, 1.292f, 1.50f, 0.026f, 0.026f, 4, 0.84f, 0.88f, 0.94f) // Steel langets
        coat.addTri(3, -0.132f, 1.285f, 1.47f, -0.132f, 1.270f, 1.32f, -0.132f, 1.04f, 1.22f, 0.98f, 0.98f, 0.98f) // Pennant L
        coat.addTri(3, -0.132f, 1.270f, 1.32f, -0.132f, 1.285f, 1.47f, -0.132f, 1.04f, 1.22f, 0.86f, 0.86f, 0.86f) // Pennant R
        // Winged Partisan Cross-Lugs + Gleaming 4-Faceted Diamond-Beveled Steel Leaf Spearhead!
        metal.addSegment(3, -0.130f, 1.300f, 1.56f, -0.210f, 1.312f, 1.63f, 0.014f, 0.005f, 4, 0.90f, 0.93f, 0.98f) // Right wing lug
        metal.addSegment(3, -0.130f, 1.300f, 1.56f, -0.050f, 1.312f, 1.63f, 0.014f, 0.005f, 4, 0.90f, 0.93f, 0.98f) // Left wing lug
        val bladeRings = arrayOf(
            floatArrayOf(-0.130f, 1.300f, 1.56f, 0.018f, 0.016f, 0.05f, 0.05f, 0.15f, 0.90f, 0.93f, 0.98f), // Socket neck
            floatArrayOf(-0.128f, 1.318f, 1.70f, 0.052f, 0.014f, 0.15f, 0.05f, 0.65f, 0.96f, 0.98f, 1.00f), // Broad leaf blade flare
            floatArrayOf(-0.126f, 1.335f, 1.85f, 0.036f, 0.011f, 0.15f, 0.05f, 1.20f, 0.95f, 0.97f, 1.00f), // Tapered diamond edge
            floatArrayOf(-0.124f, 1.356f, 2.04f, 0.004f, 0.004f, 0.05f, 0.05f, 1.85f, 0.98f, 0.99f, 1.00f)  // Razor-sharp spear tip!
        )
        metal.addLoftedRings(3, bladeRings, segs = 4, axisMode = 0, capStart = false, capEnd = true, uScale = 1.0f)

        return SpearmanUnitMesh(body.toArray(), coat.toArray(), metal.toArray())
    }

    // =========================================================================
    // SHARED ULTRA-PRECISION PHOTOREALISTIC EQUINE ANATOMY BUILDER
    // Smooth multi-ring lofted cross-sections, true averaged smooth normals,
    // continuous head-to-tail silky fur UVs (512px PBR hide), articulated knees,
    // authentic bent hind hocks & sloping pasterns, sculpted cheeks/muzzle/nostrils/
    // eyelids, glossy eyes + catchlights & flared hooves, 14-lock cascading mane
    // & parted forelock, and 5-strand lofted flowing tail!
    // =========================================================================
    private fun appendUltraDetailedHorseAnatomy(
        coat: SkinnedAcc,
        detail: SkinnedAcc,
        glint: SkinnedAcc,
        includeStableHalter: Boolean,
        muscularBoost: Float = 1.0f
    ) {
        // --- BONE 0: 11-RING x 14-SEGMENT SCULPTED THOROUGHBRED / DESTRIER TORSO ---
        // [cx, cy, cz, rx, ry, topPinch, botFlat, vCoord, r, g, b]
        val mb = muscularBoost
        val torsoRings = arrayOf(
            floatArrayOf(0f, 1.07f,  0.66f, 0.14f * mb, 0.17f * mb, 0.10f, 0.08f, 0.20f, 0.99f, 0.99f, 0.99f), // Sternum / pectoral breast
            floatArrayOf(0f, 1.11f,  0.54f, 0.24f * mb, 0.28f * mb, 0.14f, 0.06f, 0.45f, 1.00f, 1.00f, 1.00f), // Broad muscular chest
            floatArrayOf(0f, 1.18f,  0.38f, 0.27f * mb, 0.34f * mb, 0.22f, 0.05f, 0.78f, 1.00f, 1.00f, 1.00f), // Prominent high withers & deep heart girth
            floatArrayOf(0f, 1.16f,  0.22f, 0.29f * mb, 0.33f * mb, 0.16f, 0.06f, 1.08f, 0.99f, 0.99f, 0.99f), // Shoulder-to-barrel blend
            floatArrayOf(0f, 1.13f,  0.04f, 0.30f * mb, 0.31f,      0.10f, 0.08f, 1.42f, 0.98f, 0.98f, 0.98f), // Concave saddle back & full ribcage
            floatArrayOf(0f, 1.14f, -0.14f, 0.29f * mb, 0.30f,      0.10f, 0.12f, 1.76f, 0.98f, 0.98f, 0.98f), // Posterior ribcage
            floatArrayOf(0f, 1.17f, -0.30f, 0.26f * mb, 0.27f,      0.12f, 0.18f, 2.08f, 0.97f, 0.97f, 0.97f), // Athletic tucked flank & loin
            floatArrayOf(0f, 1.21f, -0.46f, 0.29f * mb, 0.30f * mb, 0.12f, 0.12f, 2.40f, 0.99f, 0.99f, 0.99f), // High powerful rounded croup!
            floatArrayOf(0f, 1.18f, -0.62f, 0.26f * mb, 0.28f * mb, 0.14f, 0.10f, 2.72f, 0.96f, 0.96f, 0.96f), // Muscular hip & sloping rump
            floatArrayOf(0f, 1.13f, -0.74f, 0.18f * mb, 0.22f * mb, 0.14f, 0.08f, 2.98f, 0.92f, 0.92f, 0.92f), // Buttocks taper
            floatArrayOf(0f, 1.12f, -0.80f, 0.10f,      0.13f,      0.10f, 0.06f, 3.15f, 0.88f, 0.88f, 0.88f)  // Tail-dock base
        )
        coat.addLoftedRings(0, torsoRings, segs = 14, axisMode = 0, capStart = true, capEnd = true, uScale = 2.0f)
        // Sculpted muscular shoulder-blade deltoids & hindquarter stifle/thigh contours blending legs to torso!
        for (sx in floatArrayOf(-1f, 1f)) {
            coat.addEllipsoid(0, sx * 0.19f * mb, 1.07f,  0.42f, 0.135f * mb, 0.20f, 0.17f, 5, 8, 0.98f, 0.98f, 0.98f)
            coat.addEllipsoid(0, sx * 0.20f * mb, 1.07f, -0.49f, 0.145f * mb, 0.22f, 0.21f, 5, 8, 0.96f, 0.96f, 0.96f)
        }

        // --- BONES 1 & 2: ARTICULATED FRONT LEGS (Forearm -> Knee -> Cannon -> Fetlock -> Sloping Pastern -> Glossy Hoof!) ---
        for (side in 0..1) {
            val bone = 1 + side
            val sx = if (side == 0) 0.175f * mb else -0.175f * mb
            val frontLegRings = arrayOf(
                floatArrayOf(sx * 1.04f, 1.00f, 0.44f,  0.105f * mb, 0.125f * mb, 0.05f, 0.05f, 0.20f, 0.96f, 0.96f, 0.96f), // Upper muscular forearm
                floatArrayOf(sx * 1.02f, 0.82f, 0.455f, 0.084f * mb, 0.095f * mb, 0.04f, 0.04f, 0.55f, 0.94f, 0.94f, 0.94f), // Tapered forearm
                floatArrayOf(sx,         0.66f, 0.470f, 0.062f,      0.070f,      0.04f, 0.04f, 0.88f, 0.90f, 0.90f, 0.90f), // Above knee
                floatArrayOf(sx,         0.56f, 0.482f, 0.066f,      0.074f,      0.02f, 0.02f, 1.10f, 0.84f, 0.84f, 0.84f), // Sculpted carpal knee joint
                floatArrayOf(sx,         0.45f, 0.470f, 0.047f,      0.056f,      0.06f, 0.04f, 1.35f, 0.78f, 0.78f, 0.78f), // Slender tendon-defined cannon bone
                floatArrayOf(sx,         0.29f, 0.464f, 0.045f,      0.053f,      0.06f, 0.04f, 1.68f, 0.74f, 0.74f, 0.74f), // Lower cannon
                floatArrayOf(sx,         0.21f, 0.462f, 0.056f,      0.064f,      0.02f, 0.04f, 1.88f, 0.72f, 0.72f, 0.72f), // Fetlock joint
                floatArrayOf(sx,         0.12f, 0.515f, 0.046f,      0.050f,      0.02f, 0.02f, 2.12f, 0.74f, 0.74f, 0.74f), // Forward-sloping equine pastern!
                floatArrayOf(sx,         0.08f, 0.542f, 0.052f,      0.058f,      0.02f, 0.02f, 2.26f, 0.76f, 0.76f, 0.76f)  // Coronet band
            )
            coat.addLoftedRings(bone, frontLegRings, segs = 10, axisMode = 1, capStart = true, capEnd = false, uScale = 1.0f)
            // Subtle fetlock hair tuft behind ankle
            detail.addSegment(bone, sx, 0.21f, 0.42f, sx, 0.13f, 0.39f, 0.032f, 0.014f, 5, 0.24f, 0.19f, 0.16f)
            // Flared glossy keratin hoof (polished dark horn in glint pass!)
            val hoofRings = arrayOf(
                floatArrayOf(sx, 0.090f, 0.538f, 0.054f, 0.060f, 0.04f, 0.06f, 0.20f, 0.26f, 0.24f, 0.22f),
                floatArrayOf(sx, 0.045f, 0.556f, 0.064f, 0.072f, 0.04f, 0.08f, 0.55f, 0.22f, 0.20f, 0.18f),
                floatArrayOf(sx, 0.000f, 0.572f, 0.070f, 0.080f, 0.04f, 0.10f, 0.90f, 0.18f, 0.16f, 0.15f)
            )
            glint.addLoftedRings(bone, hoofRings, segs = 10, axisMode = 1, capStart = false, capEnd = true, uScale = 1.0f)
        }

        // --- BONES 3 & 4: AUTHENTIC ANGLED HIND LEGS (Thigh -> Gaskin -> Bent Hock -> Cannon -> Sloping Pastern -> Hoof!) ---
        for (side in 0..1) {
            val bone = 3 + side
            val sx = if (side == 0) 0.185f * mb else -0.185f * mb
            val hindLegRings = arrayOf(
                floatArrayOf(sx * 1.05f, 1.02f, -0.46f,  0.118f * mb, 0.155f * mb, 0.06f, 0.06f, 0.20f, 0.96f, 0.96f, 0.96f), // Broad muscular thigh/stifle
                floatArrayOf(sx * 1.02f, 0.83f, -0.52f,  0.092f * mb, 0.118f * mb, 0.06f, 0.05f, 0.55f, 0.93f, 0.93f, 0.93f), // Muscular gaskin sweeping back
                floatArrayOf(sx,         0.68f, -0.59f,  0.068f,      0.088f,      0.06f, 0.05f, 0.88f, 0.88f, 0.88f, 0.88f), // Taper above hock
                floatArrayOf(sx,         0.57f, -0.645f, 0.062f,      0.084f,      0.04f, 0.04f, 1.12f, 0.82f, 0.82f, 0.82f), // Signature angled horse hock joint!
                floatArrayOf(sx,         0.44f, -0.612f, 0.049f,      0.060f,      0.06f, 0.04f, 1.38f, 0.76f, 0.76f, 0.76f), // Slender hind cannon bone
                floatArrayOf(sx,         0.29f, -0.598f, 0.046f,      0.055f,      0.06f, 0.04f, 1.68f, 0.73f, 0.73f, 0.73f), // Lower hind cannon
                floatArrayOf(sx,         0.21f, -0.592f, 0.056f,      0.064f,      0.02f, 0.04f, 1.88f, 0.72f, 0.72f, 0.72f), // Hind fetlock
                floatArrayOf(sx,         0.12f, -0.535f, 0.046f,      0.050f,      0.02f, 0.02f, 2.12f, 0.74f, 0.74f, 0.74f), // Forward-sloping hind pastern!
                floatArrayOf(sx,         0.08f, -0.506f, 0.052f,      0.058f,      0.02f, 0.02f, 2.26f, 0.76f, 0.76f, 0.76f)  // Coronet band
            )
            coat.addLoftedRings(bone, hindLegRings, segs = 10, axisMode = 1, capStart = true, capEnd = false, uScale = 1.0f)
            detail.addSegment(bone, sx, 0.21f, -0.635f, sx, 0.13f, -0.665f, 0.032f, 0.014f, 5, 0.24f, 0.19f, 0.16f)
            val hoofRings = arrayOf(
                floatArrayOf(sx, 0.090f, -0.510f, 0.054f, 0.060f, 0.04f, 0.06f, 0.20f, 0.26f, 0.24f, 0.22f),
                floatArrayOf(sx, 0.045f, -0.492f, 0.064f, 0.072f, 0.04f, 0.08f, 0.55f, 0.22f, 0.20f, 0.18f),
                floatArrayOf(sx, 0.000f, -0.476f, 0.070f, 0.080f, 0.04f, 0.10f, 0.90f, 0.18f, 0.16f, 0.15f)
            )
            glint.addLoftedRings(bone, hoofRings, segs = 10, axisMode = 1, capStart = false, capEnd = true, uScale = 1.0f)
        }

        // --- BONE 5: GRACEFUL ARCHED NECK, SCULPTED THOROUGHBRED HEAD, CHEEKBONES, NOSTRILS, EYES, EARS & 14-LOCK MANE! ---
        val neckRings = arrayOf(
            floatArrayOf(0f, 1.24f, 0.44f, 0.23f * mb, 0.29f * mb, 0.24f, 0.06f, 0.20f, 0.99f, 0.99f, 0.99f), // Deep muscular neck base at withers/chest
            floatArrayOf(0f, 1.35f, 0.55f, 0.20f * mb, 0.26f * mb, 0.26f, 0.06f, 0.52f, 1.00f, 1.00f, 1.00f), // Lower arched neck
            floatArrayOf(0f, 1.48f, 0.66f, 0.168f * mb, 0.225f * mb, 0.28f, 0.06f, 0.86f, 1.00f, 1.00f, 1.00f), // Mid arched crest
            floatArrayOf(0f, 1.61f, 0.76f, 0.138f, 0.185f, 0.28f, 0.06f, 1.20f, 0.99f, 0.99f, 0.99f), // Upper crest
            floatArrayOf(0f, 1.72f, 0.84f, 0.118f, 0.150f, 0.22f, 0.05f, 1.52f, 0.98f, 0.98f, 0.98f), // Slender throatlatch
            floatArrayOf(0f, 1.78f, 0.89f, 0.112f, 0.128f, 0.16f, 0.04f, 1.78f, 0.97f, 0.97f, 0.97f)  // Poll behind ears
        )
        coat.addLoftedRings(5, neckRings, segs = 12, axisMode = 1, capStart = true, capEnd = true, uScale = 1.4f)

        // Sculpted Thoroughbred Head (8 anatomical rings along snout from poll to velvety muzzle!)
        val headRings = arrayOf(
            floatArrayOf(0f, 1.77f, 0.86f, 0.112f, 0.118f, 0.16f, 0.05f, 0.20f, 0.97f, 0.97f, 0.97f), // Occipital poll
            floatArrayOf(0f, 1.71f, 0.94f, 0.130f, 0.146f, 0.10f, 0.04f, 0.46f, 0.99f, 0.99f, 0.99f), // Broad brow & rounded jowl/cheekbone!
            floatArrayOf(0f, 1.66f, 1.02f, 0.122f, 0.138f, 0.12f, 0.06f, 0.74f, 0.99f, 0.99f, 0.99f), // Eye orbits & cheek masseter
            floatArrayOf(0f, 1.59f, 1.12f, 0.092f, 0.106f, 0.16f, 0.08f, 1.04f, 0.98f, 0.98f, 0.98f), // Tapered straight nasal bridge
            floatArrayOf(0f, 1.52f, 1.22f, 0.078f, 0.088f, 0.16f, 0.08f, 1.32f, 0.95f, 0.95f, 0.95f), // Slender lower nose
            floatArrayOf(0f, 1.46f, 1.31f, 0.082f, 0.084f, 0.08f, 0.08f, 1.58f, 0.78f, 0.75f, 0.73f), // Flared nostril muzzle swell!
            floatArrayOf(0f, 1.42f, 1.37f, 0.068f, 0.068f, 0.06f, 0.10f, 1.80f, 0.56f, 0.52f, 0.50f), // Velvety soft upper & lower lips
            floatArrayOf(0f, 1.40f, 1.40f, 0.042f, 0.044f, 0.06f, 0.10f, 1.96f, 0.44f, 0.40f, 0.39f)  // Muzzle tip & chin
        )
        coat.addLoftedRings(5, headRings, segs = 12, axisMode = 0, capStart = true, capEnd = true, uScale = 1.2f)
        // Prominent sculpted jowl cheeks, supraorbital brow arches, expressive glossy eyes, flared nostrils & cupped ears!
        for (sx in floatArrayOf(-1f, 1f)) {
            coat.addEllipsoid(5, sx * 0.072f, 1.62f, 0.95f, 0.068f, 0.082f, 0.085f, 4, 7, 0.96f, 0.96f, 0.96f)
            coat.addEllipsoid(5, sx * 0.105f, 1.715f, 1.02f, 0.024f, 0.018f, 0.036f, 3, 5, 0.95f, 0.95f, 0.95f)
            glint.addEllipsoid(5, sx * 0.112f, 1.688f, 1.025f, 0.024f, 0.026f, 0.028f, 4, 7, 0.10f, 0.08f, 0.07f)
            glint.addEllipsoid(5, sx * 0.128f, 1.698f, 1.038f, 0.008f, 0.009f, 0.009f, 3, 4, 0.96f, 0.97f, 1.00f)
            detail.addEllipsoid(5, sx * 0.062f, 1.468f, 1.325f, 0.020f, 0.026f, 0.024f, 3, 5, 0.16f, 0.13f, 0.12f)
            coat.addSegment(5, sx * 0.068f, 1.79f, 0.87f, sx * 0.095f, 1.94f, 0.90f, 0.036f, 0.016f, 6, 0.94f, 0.94f, 0.94f)
            coat.addSegment(5, sx * 0.095f, 1.94f, 0.90f, sx * 0.082f, 2.00f, 0.92f, 0.016f, 0.005f, 5, 0.86f, 0.86f, 0.86f)
            detail.addSegment(5, sx * 0.068f, 1.81f, 0.892f, sx * 0.090f, 1.94f, 0.916f, 0.020f, 0.008f, 4, 0.56f, 0.45f, 0.42f)
        }
        // Soft velvety muzzle nose tip + subtle mouth cleft
        detail.addEllipsoid(5, 0f, 1.43f, 1.375f, 0.062f, 0.056f, 0.048f, 4, 7, 0.30f, 0.26f, 0.25f)
        detail.addBox(5, 0f, 1.392f, 1.34f, 0.095f, 0.012f, 0.085f, 0.18f, 0.14f, 0.13f)

        // 14-LOCK LAYERED CASCADING FLOWING MANE along arched crest + parted forelock!
        val maneCount = 14
        for (mi in 0 until maneCount) {
            val t = mi.toFloat() / (maneCount - 1)
            val crestY = 1.82f - t * 0.44f + sin(t * PI.toFloat()) * 0.06f
            val crestZ = 0.84f - t * 0.46f
            val lockLen = 0.24f + sin(t * PI.toFloat()) * 0.13f
            val sideDrop = -0.10f - sin(t * PI.toFloat()) * 0.07f
            val shade = 0.85f + (mi % 3) * 0.08f
            detail.addSegment(
                5,
                0.01f, crestY, crestZ,
                sideDrop * 0.65f, crestY - lockLen * 0.52f, crestZ - 0.04f,
                0.044f, 0.034f, 5,
                0.24f * shade, 0.17f * shade, 0.13f * shade
            )
            detail.addSegment(
                5,
                sideDrop * 0.65f, crestY - lockLen * 0.52f, crestZ - 0.04f,
                sideDrop, crestY - lockLen, crestZ - 0.09f,
                0.034f, 0.010f, 5,
                0.20f * shade, 0.14f * shade, 0.11f * shade
            )
        }
        detail.addSegment(5,  0.00f, 1.82f, 0.88f, -0.02f, 1.73f, 1.03f, 0.042f, 0.026f, 5, 0.22f, 0.16f, 0.12f)
        detail.addSegment(5, -0.02f, 1.73f, 1.03f, -0.03f, 1.65f, 1.11f, 0.026f, 0.008f, 4, 0.20f, 0.14f, 0.11f)

        if (includeStableHalter) {
            // Fine Stitched Leather Stable Halter + Gleaming Brass O-Ring Buckles!
            detail.addSegment(5, -0.086f, 1.50f, 1.24f,  0.086f, 1.50f, 1.24f, 0.016f, 0.016f, 5, 0.42f, 0.26f, 0.15f)
            detail.addSegment(5, -0.086f, 1.45f, 1.21f,  0.086f, 1.45f, 1.21f, 0.014f, 0.014f, 4, 0.38f, 0.23f, 0.13f)
            for (sx in floatArrayOf(-1f, 1f)) {
                detail.addSegment(5, sx * 0.086f, 1.50f, 1.24f, sx * 0.122f, 1.74f, 0.90f, 0.015f, 0.015f, 5, 0.42f, 0.26f, 0.15f)
                detail.addSegment(5, sx * 0.086f, 1.48f, 1.23f, sx * 0.115f, 1.58f, 0.96f, 0.013f, 0.013f, 4, 0.38f, 0.23f, 0.13f)
                glint.addEllipsoid(5, sx * 0.092f, 1.49f, 1.23f, 0.020f, 0.024f, 0.024f, 3, 6, 0.94f, 0.78f, 0.28f)
                glint.addEllipsoid(5, sx * 0.122f, 1.72f, 0.92f, 0.018f, 0.022f, 0.022f, 3, 6, 0.94f, 0.78f, 0.28f)
            }
            detail.addSegment(5, -0.116f, 1.76f, 0.87f, 0.116f, 1.76f, 0.87f, 0.015f, 0.015f, 5, 0.42f, 0.26f, 0.15f)
        }

        // --- BONE 6: SCULPTED TAIL DOCK + 5-STRAND CASCADING FLOWING HORSE TAIL! ---
        val tailStrands = arrayOf(
            floatArrayOf( 0.00f,  0.00f, 1.00f, 0.34f), // Center full plume
            floatArrayOf(-0.048f, -0.02f, 0.86f, 0.42f), // Left outer lock
            floatArrayOf( 0.048f, -0.02f, 0.86f, 0.42f), // Right outer lock
            floatArrayOf(-0.024f,  0.03f, 0.78f, 0.48f), // Inner left strand
            floatArrayOf( 0.024f,  0.03f, 0.78f, 0.48f)  // Inner right strand
        )
        for ((ti, ts) in tailStrands.withIndex()) {
            val oxT = ts[0]; val ozT = ts[1]; val wSc = ts[2]; val endY = ts[3]
            val sh = 0.84f + (ti % 3) * 0.08f
            val tr = 0.23f * sh; val tg = 0.17f * sh; val tb = 0.13f * sh
            val tRings = arrayOf(
                floatArrayOf(oxT * 0.3f, 1.24f, -0.74f, 0.060f * wSc, 0.060f * wSc, 0.05f, 0.05f, 0.20f, tr, tg, tb),
                floatArrayOf(oxT * 0.7f, 1.15f, -0.86f + ozT, 0.072f * wSc, 0.076f * wSc, 0.06f, 0.06f, 0.65f, tr * 1.06f, tg * 1.06f, tb * 1.06f),
                floatArrayOf(oxT * 1.0f, 0.92f, -0.94f + ozT, 0.078f * wSc, 0.082f * wSc, 0.06f, 0.06f, 1.25f, tr * 1.04f, tg * 1.04f, tb * 1.04f),
                floatArrayOf(oxT * 1.1f, 0.64f, -1.00f + ozT, 0.060f * wSc, 0.064f * wSc, 0.06f, 0.06f, 1.85f, tr * 0.96f, tg * 0.96f, tb * 0.96f),
                floatArrayOf(oxT * 0.9f, endY,  -1.05f + ozT, 0.022f * wSc, 0.024f * wSc, 0.04f, 0.04f, 2.40f, tr * 0.88f, tg * 0.88f, tb * 0.88f)
            )
            detail.addLoftedRings(6, tRings, segs = 7, axisMode = 1, capStart = true, capEnd = true, uScale = 0.9f)
        }
    }

    // =========================================================================
    // 3. ULTRA-PRECISION MOUNTED CAVALRY UNIT MESH (Realistic Destrier Warhorse
    //    + Contoured Caparison, Leather War-Saddle, Bridle & Steel Chanfron
    //    + Armored Imperial Knight Rider & Couched Jousting Lance!)
    //    Bone 0: Sculpted Warhorse Torso, Contoured Caparison, War-Saddle & Stirrups
    //    Bone 1..2: Articulated Front Legs (Forearm -> Knee -> Cannon -> Pastern -> Hoof)
    //    Bone 3..4: Articulated Angled Hind Legs (Thigh -> Gaskin -> Bent Hock -> Pastern -> Hoof)
    //    Bone 5: Arched Neck, Sculpted Head, 14-Lock Mane, Bridle & Contoured Steel Chanfron
    //    Bone 6: 5-Strand Cascading Flowing Warhorse Tail
    //    Bone 7: Mounted Cavalry Knight Torso, Helm, Cape & Rein Arm
    //    Bone 8: Rider Right Arm + Long Gilded Jousting Lance & Fluttering Pennant!
    // =========================================================================
    fun buildCavalryUnitMesh(): CavalryUnitMesh {
        val horse = SkinnedAcc()  // White silky coat base -> tinted per horse with 512px cowHideMat PBR!
        val detail = SkinnedAcc() // 14-lock mane, 5-strand tail, velvety muzzle, nostrils, leather war-saddle, bridle & reins!
        val coat = SkinnedAcc()   // Royal burgundy-gold contoured caparison, knight surcoat, flowing cape & lance pennant
        val metal = SkinnedAcc()  // Glossy dark eyes, polished dark hooves, brass bit/tack rings, chanfron, stirrups & knight plate armor!

        // 1. Ultra-detailed Destrier Warhorse anatomy (slightly muscular 1.04x chest & croup build!)
        appendUltraDetailedHorseAnatomy(horse, detail, metal, includeStableHalter = false, muscularBoost = 1.04f)

        // 2. Contoured Draped Burgundy-Gold Caparison Saddlecloth hugging the horse's barrel & flanks (Bone 0)
        //    Built as smooth arched flank drapes leaving the powerful chest, shoulders & croup muscles visible!
        coat.addQuad(0, -0.24f, 1.445f, 0.26f, 0.24f, 1.445f, 0.26f, 0.24f, 1.445f, -0.34f, -0.24f, 1.445f, -0.34f, 0.62f, 0.13f, 0.22f)
        for (sx in floatArrayOf(-1f, 1f)) {
            // Sloped side saddlecloth panel wrapping naturally over the ribcage (outward-facing winding on both sides!)
            val zF = if (sx > 0f) 0.26f else -0.34f
            val zB = if (sx > 0f) -0.34f else 0.26f
            val zLF = if (sx > 0f) 0.28f else -0.38f
            val zLB = if (sx > 0f) -0.38f else 0.28f
            coat.addQuad(
                0,
                sx * 0.23f, 1.44f, zF,
                sx * 0.34f, 0.90f, zLF,
                sx * 0.34f, 0.90f, zLB,
                sx * 0.23f, 1.44f, zB,
                0.62f, 0.13f, 0.22f
            )
            // Golden embroidered caparison hem border along the lower edge
            metal.addQuad(
                0,
                sx * 0.342f, 0.94f, zLF,
                sx * 0.348f, 0.87f, zLF,
                sx * 0.348f, 0.87f, zLB,
                sx * 0.342f, 0.94f, zLB,
                0.96f, 0.80f, 0.28f
            )
            // Leather stirrup leather strap & polished steel stirrup iron hanging down to rider's boot!
            detail.addSegment(0, sx * 0.27f, 1.38f, 0.04f, sx * 0.35f, 0.93f, 0.08f, 0.018f, 0.015f, 4, 0.34f, 0.21f, 0.13f)
            metal.addBox(0, sx * 0.35f, 0.88f, 0.08f, 0.065f, 0.022f, 0.095f, 0.86f, 0.89f, 0.94f)
            metal.addSegment(0, sx * 0.35f, 0.95f, 0.08f, sx * 0.35f, 0.88f, 0.04f, 0.010f, 0.010f, 4, 0.84f, 0.88f, 0.93f)
            metal.addSegment(0, sx * 0.35f, 0.95f, 0.08f, sx * 0.35f, 0.88f, 0.12f, 0.010f, 0.010f, 4, 0.84f, 0.88f, 0.93f)
            // Stitched leather breastplate (peytrel) & crupper harness straps with gilded boss medallions!
            detail.addSegment(0, sx * 0.22f, 1.36f, 0.26f, sx * 0.18f, 1.16f, 0.62f, 0.022f, 0.022f, 5, 0.36f, 0.22f, 0.13f)
            detail.addSegment(0, sx * 0.20f, 1.38f, -0.30f, sx * 0.14f, 1.24f, -0.72f, 0.018f, 0.016f, 4, 0.36f, 0.22f, 0.13f)
            metal.addEllipsoid(0, sx * 0.20f, 1.23f, 0.54f, 0.028f, 0.032f, 0.032f, 3, 5, 0.95f, 0.78f, 0.28f)
        }
        // Center breastplate chest shield medallion & leather belly girth cinch
        detail.addSegment(0, -0.18f, 1.16f, 0.63f, 0.18f, 1.16f, 0.63f, 0.024f, 0.024f, 5, 0.36f, 0.22f, 0.13f)
        metal.addEllipsoid(0, 0f, 1.16f, 0.655f, 0.055f, 0.062f, 0.026f, 4, 6, 0.96f, 0.80f, 0.28f)
        detail.addCylinder(0, 0f, 0.82f, 0.14f, 0.315f, 0.315f, 0.075f, 10, 0.32f, 0.20f, 0.12f) // Saddle girth cinch

        // Sculpted Medieval Knight War-Saddle (deep leather seat + tall armored front pommel & rear cantle!)
        detail.addEllipsoid(0, 0f, 1.44f, -0.02f, 0.24f, 0.085f, 0.28f, 4, 8, 0.34f, 0.21f, 0.13f)
        detail.addBox(0, 0f, 1.46f,  0.22f, 0.36f, 0.19f, 0.075f, 0.36f, 0.22f, 0.13f) // High front pommel
        detail.addBox(0, 0f, 1.47f, -0.25f, 0.38f, 0.22f, 0.085f, 0.36f, 0.22f, 0.13f) // High enveloping rear cantle
        metal.addBox(0, 0f, 1.62f,  0.22f, 0.37f, 0.032f, 0.082f, 0.95f, 0.79f, 0.28f) // Gilded pommel trim
        metal.addBox(0, 0f, 1.65f, -0.25f, 0.39f, 0.032f, 0.092f, 0.95f, 0.79f, 0.28f) // Gilded cantle trim

        // 3. Fine Stitched War-Bridle, Brass Snaffle Bit Rings & Contoured Steel Chanfron (Bone 5 — keeps eyes & nostrils visible!)
        detail.addSegment(5, -0.088f, 1.50f, 1.24f,  0.088f, 1.50f, 1.24f, 0.015f, 0.015f, 5, 0.34f, 0.21f, 0.13f) // Cavesson noseband
        detail.addSegment(5, -0.118f, 1.77f, 0.89f,  0.118f, 1.77f, 0.89f, 0.015f, 0.015f, 5, 0.34f, 0.21f, 0.13f) // Crownpiece
        detail.addSegment(5, -0.125f, 1.75f, 0.97f,  0.125f, 1.75f, 0.97f, 0.014f, 0.014f, 5, 0.34f, 0.21f, 0.13f) // Browband
        for (sx in floatArrayOf(-1f, 1f)) {
            detail.addSegment(5, sx * 0.086f, 1.44f, 1.30f, sx * 0.124f, 1.75f, 0.91f, 0.014f, 0.014f, 5, 0.34f, 0.21f, 0.13f) // Cheekpiece
            detail.addSegment(5, sx * 0.086f, 1.44f, 1.30f, sx * 0.118f, 1.56f, 0.96f, 0.012f, 0.012f, 4, 0.30f, 0.19f, 0.12f) // Curb strap
            // Polished brass snaffle bit rings + leather reins sweeping back cleanly along the neck!
            metal.addEllipsoid(5, sx * 0.092f, 1.43f, 1.30f, 0.022f, 0.028f, 0.028f, 3, 6, 0.96f, 0.80f, 0.28f)
            detail.addSegment(5, sx * 0.092f, 1.43f, 1.29f, sx * 0.155f, 1.52f, 0.62f, 0.011f, 0.011f, 4, 0.30f, 0.18f, 0.11f)
        }
        // Contoured Gleaming Steel Chanfron along center forehead & nasal bridge (leaves glossy eyes & nostrils crisp & open!)
        val chanfronRings = arrayOf(
            floatArrayOf(0f, 1.76f, 0.97f, 0.082f, 0.032f, 0.22f, 0.05f, 0.20f, 0.88f, 0.91f, 0.96f),
            floatArrayOf(0f, 1.69f, 1.07f, 0.078f, 0.030f, 0.25f, 0.05f, 0.60f, 0.90f, 0.93f, 0.98f),
            floatArrayOf(0f, 1.60f, 1.19f, 0.058f, 0.026f, 0.28f, 0.05f, 1.05f, 0.88f, 0.91f, 0.96f),
            floatArrayOf(0f, 1.53f, 1.28f, 0.042f, 0.020f, 0.20f, 0.05f, 1.45f, 0.85f, 0.88f, 0.94f)
        )
        metal.addLoftedRings(5, chanfronRings, segs = 8, axisMode = 0, capStart = true, capEnd = true, uScale = 1.0f)
        // Gilded central crest ridge & forehead rondel boss on chanfron
        metal.addSegment(5, 0f, 1.79f, 0.99f, 0f, 1.56f, 1.28f, 0.014f, 0.010f, 4, 0.96f, 0.80f, 0.28f)
        metal.addEllipsoid(5, 0f, 1.75f, 1.02f, 0.032f, 0.026f, 0.022f, 3, 5, 0.96f, 0.80f, 0.28f)

        // 4. Bone 7: Armored Mounted Cavalry Knight seated cleanly in the sculpted War-Saddle (y = 1.46..2.48)
        for (sx in floatArrayOf(-1f, 1f)) {
            // Armored cuisses (thighs) & steel greaves gripping saddle down into stirrups!
            metal.addSegment(7, sx * 0.22f, 1.48f, 0.00f, sx * 0.30f, 1.24f, 0.16f, 0.072f, 0.060f, 6, 0.84f, 0.87f, 0.93f)
            metal.addSegment(7, sx * 0.30f, 1.24f, 0.16f, sx * 0.34f, 0.94f, 0.08f, 0.058f, 0.048f, 6, 0.82f, 0.85f, 0.91f)
            metal.addBox(7, sx * 0.34f, 0.90f, 0.11f, 0.078f, 0.062f, 0.16f, 0.78f, 0.81f, 0.88f) // Sabaton armored boot
        }
        // Knight royal burgundy surcoat, sculpted steel breastplate, articulated tassets & belt
        coat.addCylinder(7, 0f, 1.46f, -0.02f, 0.195f, 0.165f, 0.56f, 8, 0.62f, 0.13f, 0.22f)
        metal.addCylinder(7, 0f, 1.60f, 0.00f, 0.188f, 0.178f, 0.39f, 8, 0.88f, 0.91f, 0.96f)
        detail.addBox(7, 0f, 1.56f, 0.00f, 0.38f, 0.055f, 0.36f, 0.32f, 0.20f, 0.12f) // Sword/lance waist belt
        metal.addBox(7, 0f, 1.56f, 0.185f, 0.085f, 0.068f, 0.032f, 0.96f, 0.80f, 0.28f) // Gilded belt buckle
        // Multi-segment Double-Sided Flowing Knight Cape (trails behind back -> ripples smoothly in gallop wind!)
        coat.addQuad(7, -0.18f, 1.98f, -0.16f, 0.18f, 1.98f, -0.16f, 0.22f, 1.64f, -0.34f, -0.22f, 1.64f, -0.34f, 0.64f, 0.14f, 0.23f)
        coat.addQuad(7,  0.18f, 1.98f, -0.16f, -0.18f, 1.98f, -0.16f, -0.22f, 1.64f, -0.34f, 0.22f, 1.64f, -0.34f, 0.52f, 0.10f, 0.18f)
        coat.addQuad(7, -0.22f, 1.64f, -0.34f, 0.22f, 1.64f, -0.34f, 0.27f, 1.32f, -0.58f, -0.27f, 1.32f, -0.58f, 0.58f, 0.12f, 0.21f)
        coat.addQuad(7,  0.22f, 1.64f, -0.34f, -0.22f, 1.64f, -0.34f, -0.27f, 1.32f, -0.58f, 0.27f, 1.32f, -0.58f, 0.48f, 0.09f, 0.16f)
        // Close-Helm Knight Head with Visor Ridge & Sweeping Golden Plume
        metal.addEllipsoid(7, 0f, 2.16f, 0.01f, 0.132f, 0.146f, 0.148f, 5, 8, 0.88f, 0.91f, 0.96f)
        metal.addBox(7, 0f, 2.15f, 0.142f, 0.145f, 0.022f, 0.030f, 0.16f, 0.16f, 0.18f) // Visor eye-slit
        metal.addBox(7, 0f, 2.26f, 0.00f, 0.040f, 0.10f, 0.22f, 0.96f, 0.80f, 0.28f) // Gilded helm crest
        coat.addSegment(7, 0f, 2.34f, -0.04f, 0f, 2.52f, -0.24f, 0.046f, 0.022f, 5, 0.94f, 0.78f, 0.24f)
        coat.addSegment(7, 0f, 2.52f, -0.24f, 0f, 2.40f, -0.44f, 0.022f, 0.008f, 4, 0.90f, 0.72f, 0.20f)
        // Left Rein Arm + Steel Pauldron + Gauntlet gripping the horse's reins!
        metal.addEllipsoid(7, 0.21f, 1.94f, 0.00f, 0.092f, 0.070f, 0.096f, 4, 6, 0.88f, 0.91f, 0.96f)
        coat.addSegment(7, 0.21f, 1.92f, 0.00f, 0.18f, 1.72f, 0.18f, 0.056f, 0.046f, 6, 0.62f, 0.13f, 0.22f)
        metal.addSegment(7, 0.18f, 1.72f, 0.18f, 0.10f, 1.62f, 0.42f, 0.046f, 0.038f, 6, 0.84f, 0.87f, 0.93f)
        detail.addSegment(7, 0.10f, 1.62f, 0.42f,  0.155f, 1.52f, 0.62f, 0.011f, 0.011f, 4, 0.30f, 0.18f, 0.11f) // Rein bridge L
        detail.addSegment(7, 0.09f, 1.62f, 0.42f, -0.155f, 1.52f, 0.62f, 0.011f, 0.011f, 4, 0.30f, 0.18f, 0.11f) // Rein bridge R

        // 5. Bone 8: Rider Right Arm + Long Imperial Jousting Lance & Double-Sided Fluttering Forked Pennant! (pivot (-0.21, 1.94, 0.0))
        metal.addEllipsoid(8, -0.21f, 1.94f, 0.00f, 0.094f, 0.070f, 0.098f, 4, 6, 0.88f, 0.91f, 0.96f)
        coat.addSegment(8, -0.21f, 1.92f, 0.00f, -0.24f, 1.70f, 0.18f, 0.056f, 0.046f, 6, 0.62f, 0.13f, 0.22f)
        metal.addSegment(8, -0.24f, 1.70f, 0.18f, -0.24f, 1.66f, 0.34f, 0.046f, 0.040f, 6, 0.84f, 0.87f, 0.93f)
        // Couched Tapered Jousting Lance + Gilded Vamplate + Steel Point + Double-Sided Forked Pennant
        coat.addSegment(8, -0.24f, 1.60f, -0.46f, -0.24f, 2.06f, 2.06f, 0.044f, 0.022f, 6, 0.82f, 0.68f, 0.42f)
        metal.addCylinder(8, -0.24f, 1.64f, 0.28f, 0.084f, 0.038f, 0.12f, 7, 0.96f, 0.80f, 0.28f)
        metal.addSegment(8, -0.24f, 2.06f, 2.06f, -0.24f, 2.14f, 2.50f, 0.026f, 0.005f, 4, 0.95f, 0.97f, 1.00f)
        coat.addTri(8, -0.24f, 2.02f, 1.82f, -0.24f, 2.06f, 2.04f, -0.24f, 1.76f, 1.56f, 0.94f, 0.76f, 0.22f)
        coat.addTri(8, -0.24f, 2.06f, 2.04f, -0.24f, 2.02f, 1.82f, -0.24f, 1.76f, 1.56f, 0.94f, 0.76f, 0.22f)
        coat.addTri(8, -0.24f, 1.96f, 1.78f, -0.24f, 2.02f, 1.96f, -0.24f, 1.72f, 1.48f, 0.64f, 0.14f, 0.24f)
        coat.addTri(8, -0.24f, 2.02f, 1.96f, -0.24f, 1.96f, 1.78f, -0.24f, 1.72f, 1.48f, 0.64f, 0.14f, 0.24f)

        return CavalryUnitMesh(horse.toArray(), detail.toArray(), coat.toArray(), metal.toArray())
    }

    // =========================================================================
    // 4. ULTRA-PRECISION PHOTOREALISTIC EQUINE ANATOMY MESH (Thoroughbred Horses & Foals!)
    // =========================================================================
    fun buildStableHorseMesh(): StableHorseMesh {
        val coat = SkinnedAcc()   // White base -> tinted per horse with 512px silky directional horsehair PBR!
        val detail = SkinnedAcc() // Multi-strand flowing mane & tail, velvety muzzle, inner ears, leather halter
        val glint = SkinnedAcc()  // High-specular glossy dark eyes, polished keratin hooves & brass halter O-rings!

        appendUltraDetailedHorseAnatomy(coat, detail, glint, includeStableHalter = true, muscularBoost = 1.0f)

        return StableHorseMesh(coat.toArray(), detail.toArray(), glint.toArray())
    }

    // =========================================================================
    // WORLD ROSTERS FOR ALL THREE NEW MILITARY TRAINING BARRACKS
    // =========================================================================

    /** 11 animated Archers inside the Archery Training Barracks: 8 shooters on the firing line + 1 Officer + 2 Gate Sentries. */
    fun buildArcheryActors(): List<ArcheryActor> {
        val ox = WorldGeography.ARCHERY_BARRACKS_X
        val oz = WorldGeography.ARCHERY_BARRACKS_Z
        val ls = WorldGeography.OUTER_LANDMARK_SCALE
        val list = ArrayList<ArcheryActor>(12)
        val targetXs = floatArrayOf(-9.6f, -6.9f, -4.2f, -1.5f, 1.5f, 4.2f, 6.9f, 9.6f)
        for ((i, lx) in targetXs.withIndex()) {
            val wx = ox + lx * ls; val wz = oz + 1.35f * ls
            val wy = WorldMilitaryBarracksBuilder.renderedTerrainY(wx, wz) + 0.085f * ls
            val tx = ox + lx * ls; val tz = oz + 10.05f * ls
            val ty = WorldMilitaryBarracksBuilder.renderedTerrainY(tx, tz) + 1.30f * ls
            list.add(ArcheryActor(wx, wy, wz, yaw = 0f, isOfficer = false, isShooting = true, phase = i * 0.62f, targetX = tx, targetY = ty, targetZ = tz))
        }
        // Master Bowyer Officer supervising behind the firing line (z = -2.2, facing South 0f)
        run {
            val wx = ox; val wz = oz - 2.2f * ls
            val wy = WorldMilitaryBarracksBuilder.renderedTerrainY(wx, wz) + 0.085f * ls
            list.add(ArcheryActor(wx, wy, wz, yaw = 0f, isOfficer = true, isShooting = false, phase = 0.4f, targetX = wx, targetY = wy + 1.2f * ls, targetZ = wz + 6f * ls))
        }
        // 2 North Gatehouse Sentries flanking the entrance facing North (PI)
        for ((idx, gx) in floatArrayOf(-2.55f, 2.55f).withIndex()) {
            val wx = ox + gx * ls; val wz = oz - 13.8f * ls
            val wy = WorldMilitaryBarracksBuilder.renderedTerrainY(wx, wz) + 0.085f * ls
            list.add(ArcheryActor(wx, wy, wz, yaw = PI.toFloat(), isOfficer = false, isShooting = false, phase = 1.2f + idx * 1.9f, targetX = wx, targetY = wy + 1.2f * ls, targetZ = wz - 6f * ls))
        }
        return list
    }

    /** 21 animated Spearmen inside the Spearman Barracks: 6 thrusting at pells + 12 parade pike-drill platoon + 1 Officer + 2 Sentries. */
    fun buildSpearmanActors(): List<SpearmanActor> {
        val ox = WorldGeography.SPEAR_BARRACKS_X
        val oz = WorldGeography.SPEAR_BARRACKS_Z
        val ls = WorldGeography.OUTER_LANDMARK_SCALE
        val list = ArrayList<SpearmanActor>(22)
        fun add(lx: Float, lz: Float, yaw: Float, officer: Boolean, training: Boolean, phase: Float, style: Int) {
            val wx = ox + lx * ls; val wz = oz + lz * ls
            val wy = WorldMilitaryBarracksBuilder.renderedTerrainY(wx, wz) + 0.085f * ls
            list.add(SpearmanActor(wx, wy, wz, yaw, officer, training, phase, style))
        }
        // 6 Spearmen actively thrusting their 2.3m spears into the 6 padded pell posts!
        for ((i, dx) in floatArrayOf(8.0f, 10.6f, 13.2f).withIndex()) {
            add(dx, 6.75f, PI.toFloat(), officer = false, training = true, phase = i * 0.95f, style = 0)
            add(dx, 9.95f, PI.toFloat(), officer = false, training = true, phase = i * 0.95f + 0.55f, style = 1)
        }
        // 8 Center Pike-Wall Drill Platoon performing synchronized spear thrusts & braced pike raises
        for ((ri, rz) in floatArrayOf(4.8f, 6.6f).withIndex()) {
            for ((ci, cx) in floatArrayOf(-2.4f, -0.8f, 0.8f, 2.4f).withIndex()) {
                add(cx, rz, PI.toFloat(), officer = false, training = true, phase = ri * 0.25f + ci * 0.12f, style = (ri + ci) % 2)
            }
        }
        // 4 Flanking Spearmen beside the flagstaff
        for ((ri, rz) in floatArrayOf(1.2f, 3.2f).withIndex()) {
            add(-4.7f, rz, PI.toFloat() * 0.5f, officer = false, training = true, phase = 0.35f + ri * 0.3f, style = 0)
            add(4.7f, rz, -PI.toFloat() * 0.5f, officer = false, training = true, phase = 0.65f + ri * 0.3f, style = 1)
        }
        // 1 Royal Blue Spearman Commander + 2 Gate Sentries
        add(0f, -1.65f, 0f, officer = true, training = true, phase = 0.1f, style = 0)
        add(-2.55f, 13.8f, 0f, officer = false, training = false, phase = 0.2f, style = 0)
        add(2.55f, 13.8f, 0f, officer = false, training = false, phase = 2.1f, style = 1)
        return list
    }

    /** 8 animated Mounted Cavalry Knights inside the Cavalry Training Grounds: 6 galloping & jumping in the oval arena + 2 Mounted Gate Sentries! */
    fun buildCavalryActors(): List<CavalryActor> {
        val ox = WorldGeography.CAVALRY_BARRACKS_X
        val oz = WorldGeography.CAVALRY_BARRACKS_Z
        val ls = WorldGeography.OUTER_LANDMARK_SCALE
        val list = ArrayList<CavalryActor>(8)
        // 6 Galloping Cavalry Knights circling the white-railed oval sand arena (distinct warhorse coat colors!)
        val coats = arrayOf(
            floatArrayOf(0.58f, 0.34f, 0.20f), // Rich Chestnut Bay
            floatArrayOf(0.86f, 0.85f, 0.82f), // Dapple Royal White-Grey (Commander!)
            floatArrayOf(0.24f, 0.20f, 0.18f), // Glossy Sable Black
            floatArrayOf(0.76f, 0.56f, 0.34f), // Golden Palomino
            floatArrayOf(0.46f, 0.28f, 0.18f), // Dark Mahogany Bay
            floatArrayOf(0.68f, 0.52f, 0.38f)  // Warm Buckskin
        )
        for (i in 0 until 6) {
            val c = coats[i]
            val lane = if (i % 2 == 0) 0.94f else 0.72f // Outer & inner galloping lanes so knights ride smoothly side-by-side!
            list.add(
                CavalryActor(
                    isRiderOnTrack = true,
                    trackPhase = (i.toFloat() / 6f) * TWO_PI,
                    trackSpeed = if (i % 2 == 0) 0.56f else 0.64f,
                    trackRadiusScale = lane,
                    staticX = 0f, staticY = 0f, staticZ = 0f, staticYaw = 0f,
                    isOfficer = (i == 1),
                    horseTintR = c[0], horseTintG = c[1], horseTintB = c[2]
                )
            )
        }
        // 2 Mounted Royal Cavalry Gatehouse Sentries flanking the South Gate!
        for ((idx, gx) in floatArrayOf(-3.2f, 3.2f).withIndex()) {
            val wx = ox + gx * ls; val wz = oz + 15.6f * ls
            val wy = WorldMilitaryBarracksBuilder.renderedTerrainY(wx, wz) + 0.085f * ls
            list.add(
                CavalryActor(
                    isRiderOnTrack = false,
                    trackPhase = idx * 1.9f, trackSpeed = 0f, trackRadiusScale = 1f,
                    staticX = wx, staticY = wy, staticZ = wz, staticYaw = 0f,
                    isOfficer = false,
                    horseTintR = if (idx == 0) 0.54f else 0.26f,
                    horseTintG = if (idx == 0) 0.32f else 0.22f,
                    horseTintB = if (idx == 0) 0.20f else 0.20f
                )
            )
        }
        return list
    }

    /**
     * 14 Living Unarmored Horses & Foals inside the Anno Horse Stables ("아노 마구간"):
     * - 4 Stall Horses peeking over the open Dutch half-doors of Stalls #1, #2, #4, #6
     * - 1 Farrier's Horse resting peacefully at the East Smithy hitching rail
     * - 2 Drinking Horses sipping at the Stone Watering Trough
     * - 3 Trotting Horses circling the white-railed oval sand exercising ring
     * - 2 Grazing Mares + 2 Playful Foals (0.68x scale) roaming the sunny south pasture!
     */
    fun buildStableHorseActors(): List<StableHorseActor> {
        val ox = WorldGeography.HORSE_STABLE_X
        val oz = WorldGeography.HORSE_STABLE_Z
        val ls = WorldGeography.OUTER_LANDMARK_SCALE
        val list = ArrayList<StableHorseActor>(14)
        fun wy(lx: Float, lz: Float): Float = WorldHorseStableBuilder.renderedTerrainY(ox + lx * ls, oz + lz * ls) + 0.085f * ls

        // 1. Four Stall Horses standing inside Stalls #1 (-8.25), #2 (-4.95), #4 (+1.65), #6 (+8.25),
        //    extending their graceful necks & heads right out over the Dutch half-doors (lz = -7.60)!
        val stallSpecs = arrayOf(
            floatArrayOf(-8.25f, 0.62f, 0.36f, 0.20f, 0.2f), // Rich Chestnut
            floatArrayOf(-4.95f, 0.88f, 0.87f, 0.84f, 1.5f), // Dapple White-Grey
            floatArrayOf( 1.65f, 0.24f, 0.20f, 0.19f, 2.9f), // Glossy Black Stallion
            floatArrayOf( 8.25f, 0.80f, 0.60f, 0.36f, 4.1f)  // Golden Palomino
        )
        for (sp in stallSpecs) {
            val lx = sp[0]; val lz = -8.30f
            list.add(
                StableHorseActor(
                    mode = StableHorseMode.STALL_PEEK,
                    x = ox + lx * ls, y = wy(lx, lz) + 0.14f * ls, z = oz + lz * ls,
                    yaw = 0f, phase = sp[4], speed = 0f, orbitRx = 0f, orbitRz = 0f, scale = 1.0f * ls,
                    coatR = sp[1], coatG = sp[2], coatB = sp[3], maneR = 1f, maneG = 1f, maneB = 1f
                )
            )
        }

        // 2. One Horse hitched outside the East Farrier's Forge waiting for fresh horseshoes
        list.add(
            StableHorseActor(
                mode = StableHorseMode.HITCHED_REST,
                x = ox + 10.6f * ls, y = wy(10.6f, -5.4f), z = oz - 5.4f * ls,
                yaw = PI.toFloat() * 0.5f, phase = 0.8f, speed = 0f, orbitRx = 0f, orbitRz = 0f, scale = 1.0f * ls,
                coatR = 0.48f, coatG = 0.30f, coatB = 0.19f, maneR = 1f, maneG = 1f, maneB = 1f
            )
        )

        // 3. Two Horses drinking at the Stone Watering Trough (lx = -10.5, lz = +4.8, facing North toward water!)
        list.add(
            StableHorseActor(
                mode = StableHorseMode.DRINKING,
                x = ox - 11.4f * ls, y = wy(-11.4f, 6.25f), z = oz + 6.25f * ls,
                yaw = PI.toFloat() - 0.12f, phase = 0.4f, speed = 0f, orbitRx = 0f, orbitRz = 0f, scale = 1.0f * ls,
                coatR = 0.72f, coatG = 0.50f, coatB = 0.30f, maneR = 1f, maneG = 1f, maneB = 1f
            )
        )
        list.add(
            StableHorseActor(
                mode = StableHorseMode.DRINKING,
                x = ox - 9.3f * ls, y = wy(-9.3f, 6.25f), z = oz + 6.25f * ls,
                yaw = PI.toFloat() + 0.15f, phase = 2.6f, speed = 0f, orbitRx = 0f, orbitRz = 0f, scale = 1.0f * ls,
                coatR = 0.84f, coatG = 0.80f, coatB = 0.74f, maneR = 1f, maneG = 1f, maneB = 1f
            )
        )

        // 4. Three Athletic Riding Horses trotting smoothly inside the white-railed Oval Exercising Ring (center +3.5, +9.2)!
        val ringCoats = arrayOf(
            floatArrayOf(0.60f, 0.34f, 0.19f, 0.46f, 5.2f, 2.9f), // Chestnut Bay
            floatArrayOf(0.82f, 0.64f, 0.38f, 0.52f, 3.8f, 2.1f), // Palomino Gold
            floatArrayOf(0.90f, 0.88f, 0.85f, 0.46f, 5.2f, 2.9f)  // Royal White-Grey
        )
        for ((idx, rc) in ringCoats.withIndex()) {
            list.add(
                StableHorseActor(
                    mode = StableHorseMode.RING_TROT,
                    x = ox + 3.5f * ls, y = wy(3.5f, 9.2f), z = oz + 9.2f * ls,
                    yaw = 0f, phase = idx * (TWO_PI / 3f), speed = rc[3], orbitRx = rc[4] * ls, orbitRz = rc[5] * ls, scale = 1.0f * ls,
                    coatR = rc[0], coatG = rc[1], coatB = rc[2], maneR = 1f, maneG = 1f, maneB = 1f
                )
            )
        }

        // 5. Two Grazing Mares + Two Playful Foals (scale = 0.68f) in the lush south pasture!
        list.add(
            StableHorseActor(
                mode = StableHorseMode.GRAZING,
                x = ox - 14.0f * ls, y = wy(-14.0f, 9.4f), z = oz + 9.4f * ls,
                yaw = 0.65f, phase = 0.9f, speed = 0f, orbitRx = 0f, orbitRz = 0f, scale = 1.0f * ls,
                coatR = 0.54f, coatG = 0.32f, coatB = 0.20f, maneR = 1f, maneG = 1f, maneB = 1f
            )
        )
        list.add(
            StableHorseActor(
                mode = StableHorseMode.GRAZING,
                x = ox - 7.4f * ls, y = wy(-7.4f, 11.4f), z = oz + 11.4f * ls,
                yaw = -0.85f, phase = 3.1f, speed = 0f, orbitRx = 0f, orbitRz = 0f, scale = 1.0f * ls,
                coatR = 0.30f, coatG = 0.24f, coatB = 0.21f, maneR = 1f, maneG = 1f, maneB = 1f
            )
        )
        // Playful Foal #1 trotting in a cheerful small pasture loop near Mare #1
        list.add(
            StableHorseActor(
                mode = StableHorseMode.FOAL_PLAY,
                x = ox - 11.2f * ls, y = wy(-11.2f, 12.2f), z = oz + 12.2f * ls,
                yaw = 0f, phase = 0.5f, speed = 0.78f, orbitRx = 2.0f * ls, orbitRz = 1.35f * ls, scale = 0.68f * ls,
                coatR = 0.74f, coatG = 0.50f, coatB = 0.30f, maneR = 1f, maneG = 1f, maneB = 1f
            )
        )
        // Playful Foal #2 trotting happily near the East pasture hay feeder
        list.add(
            StableHorseActor(
                mode = StableHorseMode.FOAL_PLAY,
                x = ox + 14.0f * ls, y = wy(14.0f, 9.8f), z = oz + 9.8f * ls,
                yaw = 0f, phase = 2.4f, speed = 0.72f, orbitRx = 1.85f * ls, orbitRz = 1.65f * ls, scale = 0.68f * ls,
                coatR = 0.86f, coatG = 0.78f, coatB = 0.66f, maneR = 1f, maneG = 1f, maneB = 1f
            )
        )
        return list
    }

    // =========================================================================
    // 5. MUSEUM-GRADE COUNTERWEIGHT TREBUCHET ("투석기") MESH (Shader Mode 24.0)
    //    Firing direction = local +Z (rotated by yaw = +PI/2 -> East +X toward Target Wall!)
    //    Bone 0: Bolted Oak A-Frame Trestle, Corner Gussets, Bronze Pillow Bearings, 8-Spoke Treadwheel Winches & Wheels
    //    Bone 1: Spliced Laminated 4.75m Oak Throwing Arm, 7 Iron Straps, Bronze Axle Collar & Braided Hemp Sling
    //    Bone 2: Authentic Tapered Trapezoidal Iron-Bound Counterweight Hopper on Triangular Hanger Struts + Granite Ballast
    //    Bone 3: Multi-Faceted Hand-Carved Limestone Siege Boulder for real parabolic flight & mid-air spin!
    // =========================================================================
    fun buildTrebuchetUnitMesh(): TrebuchetUnitMesh {
        val wood = SkinnedAcc()
        val metal = SkinnedAcc()
        val boulder = SkinnedAcc()

        // --- BONE 0: HEAVY BOLTED OAK A-FRAME TRESTLE, TROUGH, TREADWHEEL WINCHES & 8-SPOKE WHEELS ---
        for (sx in floatArrayOf(-1.08f, 1.08f)) {
            // Heavy chamfered oak base runner beam along Z (z = -2.42..+2.42)
            wood.addBox(0, sx, 0.32f, 0.0f, 0.30f, 0.32f, 4.86f, 0.54f, 0.36f, 0.21f)
            // Forged iron corner L-brackets & end bumper plates
            for (ez in floatArrayOf(-2.40f, 2.40f)) {
                metal.addBox(0, sx, 0.31f, ez, 0.34f, 0.34f, 0.10f, 0.26f, 0.28f, 0.32f)
            }
            // Twin massive A-frame inclined legs rising cleanly to pivot apex (sx*0.76, 3.25, 0)
            wood.addSegment(0, sx, 0.56f, -1.62f, sx * 0.76f, 3.28f, -0.04f, 0.15f, 0.125f, 6, 0.50f, 0.33f, 0.19f)
            wood.addSegment(0, sx, 0.56f,  1.62f, sx * 0.76f, 3.28f,  0.04f, 0.15f, 0.125f, 6, 0.50f, 0.33f, 0.19f)
            // Mid-height horizontal oak collar beam & forged iron tie-straps joining the A-frame legs
            wood.addSegment(0, sx * 0.89f, 1.92f, -0.92f, sx * 0.89f, 1.92f, 0.92f, 0.10f, 0.10f, 6, 0.48f, 0.32f, 0.18f)
            metal.addBox(0, sx * 0.99f, 0.56f, -1.58f, 0.26f, 0.24f, 0.24f, 0.28f, 0.30f, 0.34f)
            metal.addBox(0, sx * 0.99f, 0.56f,  1.58f, 0.26f, 0.24f, 0.24f, 0.28f, 0.30f, 0.34f)
            // Outer diagonal side buttresses stabilizing lateral firing torque + heavy mudsill foot pad
            wood.addSegment(0, sx * 1.48f, 0.18f, 0.0f, sx * 0.79f, 3.10f, 0.0f, 0.125f, 0.10f, 6, 0.46f, 0.30f, 0.17f)
            wood.addSegment(0, sx * 1.42f, 0.24f, 0.0f, sx * 0.92f, 1.92f, 0.0f, 0.085f, 0.085f, 6, 0.48f, 0.32f, 0.18f)
            wood.addBox(0, sx * 1.44f, 0.04f, 0.0f, 0.36f, 0.18f, 1.32f, 0.44f, 0.29f, 0.16f)
            metal.addBox(0, sx * 1.44f, 0.18f, -0.52f, 0.26f, 0.08f, 0.14f, 0.28f, 0.30f, 0.34f)
            metal.addBox(0, sx * 1.44f, 0.18f,  0.52f, 0.26f, 0.08f, 0.14f, 0.28f, 0.30f, 0.34f)
            // Heavy A-frame apex saddle block + Cast-Bronze Pillow-Block Axle Bearing Cap at (sx*0.76, 3.25, 0)
            wood.addBox(0, sx * 0.76f, 2.94f, 0.0f, 0.30f, 0.30f, 0.52f, 0.46f, 0.30f, 0.17f)
            metal.addBox(0, sx * 0.76f, 3.12f, 0.0f, 0.26f, 0.34f, 0.38f, 0.72f, 0.54f, 0.24f) // Cast bronze pillow block
            metal.addBox(0, sx * 0.76f, 2.98f, 0.0f, 0.34f, 0.14f, 0.56f, 0.28f, 0.30f, 0.34f) // Iron apex gusset plate
        }

        // Transverse oak tie-beams, central sling launch trough & waxed oak runway planks
        for (cz in floatArrayOf(-2.12f, -0.92f, 0.92f, 2.12f)) {
            wood.addBox(0, 0f, 0.34f, cz, 2.46f, 0.24f, 0.26f, 0.48f, 0.32f, 0.18f)
            metal.addBox(0, -1.08f, 0.42f, cz, 0.34f, 0.12f, 0.30f, 0.28f, 0.30f, 0.34f)
            metal.addBox(0,  1.08f, 0.42f, cz, 0.34f, 0.12f, 0.30f, 0.28f, 0.30f, 0.34f)
        }
        wood.addBox(0, 0f, 0.56f, -0.42f, 0.76f, 0.12f, 4.10f, 0.64f, 0.47f, 0.28f) // Polished sling runway floor
        for (sx in floatArrayOf(-0.40f, 0.40f)) {
            wood.addBox(0, sx, 0.66f, -0.42f, 0.11f, 0.22f, 4.10f, 0.50f, 0.34f, 0.20f) // Oak trough guide rails
            metal.addBox(0, sx, 0.86f, -0.42f, 0.08f, 0.035f, 4.08f, 0.36f, 0.38f, 0.42f) // Iron slide cap strips
        }

        // Authentic Medieval Rear Treadwheel / 8-Spoke Geared Winch Assembly (z = -2.08) + Coiled Hemp Rope!
        for (sx in floatArrayOf(-1.08f, 1.08f)) {
            wood.addBox(0, sx, 0.60f, -2.08f, 0.20f, 0.66f, 0.22f, 0.48f, 0.32f, 0.18f) // Winch stanchion posts
            metal.addBox(0, sx, 1.06f, -2.08f, 0.24f, 0.18f, 0.26f, 0.30f, 0.32f, 0.36f) // Winch iron journal cap
        }
        // Central winch windlass drum wrapped with coiled golden hemp haul-rope
        wood.addSegment(0, -1.04f, 1.12f, -2.08f, 1.04f, 1.12f, -2.08f, 0.17f, 0.17f, 10, 0.54f, 0.38f, 0.22f)
        for (rz in -4..4) {
            val rx = rz * 0.11f
            wood.addSegment(0, rx - 0.04f, 1.12f, -2.08f, rx + 0.04f, 1.12f, -2.08f, 0.215f, 0.215f, 10, 0.78f, 0.66f, 0.46f)
        }
        // Iron ratchet gear wheel & locking pawl on left winch side
        metal.addSegment(0, -0.98f, 1.12f, -2.08f, -0.88f, 1.12f, -2.08f, 0.30f, 0.30f, 12, 0.30f, 0.32f, 0.36f)
        metal.addSegment(0, -0.93f, 0.68f, -1.78f, -0.93f, 1.38f, -1.96f, 0.032f, 0.025f, 5, 0.40f, 0.42f, 0.46f)
        // Twin large 8-spoke medieval treadwheel/winch hand-wheels flanking the rear axle!
        for (sx in floatArrayOf(-1.32f, 1.32f)) {
            metal.addSegment(0, sx - 0.16f, 1.12f, -2.08f, sx + 0.16f, 1.12f, -2.08f, 0.11f, 0.11f, 8, 0.36f, 0.38f, 0.42f)
            val wRad = 0.66f
            for (sp in 0 until 8) {
                val a0 = (sp.toFloat() / 8f) * TWO_PI
                val a1 = ((sp + 1).toFloat() / 8f) * TWO_PI
                val c0 = cos(a0); val s0 = sin(a0); val c1 = cos(a1); val s1 = sin(a1)
                // Turned oak spoke + protruding crank peg
                wood.addSegment(0, sx, 1.12f, -2.08f, sx, 1.12f + s0 * (wRad + 0.10f), -2.08f + c0 * (wRad + 0.10f), 0.042f, 0.034f, 5, 0.56f, 0.39f, 0.22f)
                // Curved timber felloe rim segment + outer iron tire band
                wood.addSegment(0, sx, 1.12f + s0 * wRad, -2.08f + c0 * wRad, sx, 1.12f + s1 * wRad, -2.08f + c1 * wRad, 0.055f, 0.055f, 5, 0.48f, 0.32f, 0.18f)
                metal.addSegment(0, sx, 1.12f + s0 * (wRad + 0.045f), -2.08f + c0 * (wRad + 0.045f), sx, 1.12f + s1 * (wRad + 0.045f), -2.08f + c1 * (wRad + 0.045f), 0.024f, 0.024f, 4, 0.26f, 0.28f, 0.32f)
            }
        }

        // 4 Detailed 8-Spoke Iron-Tired Transport Wheels on Forged Steel Axles!
        for (wz in floatArrayOf(-1.68f, 1.68f)) {
            metal.addSegment(0, -1.42f, 0.44f, wz, 1.42f, 0.44f, wz, 0.08f, 0.08f, 7, 0.30f, 0.32f, 0.36f)
            for (sx in floatArrayOf(-1.32f, 1.32f)) {
                wood.addSegment(0, sx - 0.12f, 0.44f, wz, sx + 0.12f, 0.44f, wz, 0.14f, 0.14f, 8, 0.46f, 0.30f, 0.17f) // Hub
                metal.addSegment(0, sx - 0.15f, 0.44f, wz, sx + 0.15f, 0.44f, wz, 0.08f, 0.08f, 7, 0.40f, 0.42f, 0.46f) // Axle cap
                val tr = 0.42f
                for (sp in 0 until 8) {
                    val a0 = (sp.toFloat() / 8f) * TWO_PI
                    val a1 = ((sp + 1).toFloat() / 8f) * TWO_PI
                    val c0 = cos(a0); val s0 = sin(a0); val c1 = cos(a1); val s1 = sin(a1)
                    wood.addSegment(0, sx, 0.44f, wz, sx, 0.44f + s0 * tr, wz + c0 * tr, 0.036f, 0.032f, 5, 0.52f, 0.36f, 0.20f)
                    wood.addSegment(0, sx, 0.44f + s0 * tr, wz + c0 * tr, sx, 0.44f + s1 * tr, wz + c1 * tr, 0.056f, 0.056f, 5, 0.44f, 0.29f, 0.16f)
                    metal.addSegment(0, sx, 0.44f + s0 * (tr + 0.042f), wz + c0 * (tr + 0.042f), sx, 0.44f + s1 * (tr + 0.042f), wz + c1 * (tr + 0.042f), 0.028f, 0.028f, 4, 0.24f, 0.26f, 0.30f)
                }
            }
        }
        // Main forged steel pivot axle spanning cleanly between the bronze pillow-block bearings
        metal.addSegment(0, -0.96f, 3.25f, 0.0f, 0.96f, 3.25f, 0.0f, 0.11f, 0.11f, 10, 0.44f, 0.47f, 0.52f)

        // --- BONE 1: SPLICED LAMINATED 4.75m OAK THROWING BEAM + 7 IRON HOOPS + ROPE SLING ---
        // Pivots at (0, 3.25, 0): long sling tail extends to z = -3.48, heavy counterweight nose to z = +1.30
        wood.addSegment(1, 0f, 3.25f, 1.32f, 0f, 3.25f, -3.48f, 0.23f, 0.095f, 8, 0.60f, 0.42f, 0.24f)
        // Laminated oak splice cheek timbers reinforcing the high-stress main axle zone (z = +1.15..-1.45)
        for (sx in floatArrayOf(-0.18f, 0.18f)) {
            wood.addSegment(1, sx, 3.25f, 1.15f, sx * 0.72f, 3.25f, -1.45f, 0.095f, 0.065f, 6, 0.52f, 0.35f, 0.20f)
        }
        // Central cast-bronze axle collar + 6 forged iron binding hoops with rivet bosses along the throwing arm
        metal.addSegment(1, 0f, 3.25f, 0.22f, 0f, 3.25f, -0.22f, 0.265f, 0.265f, 10, 0.74f, 0.56f, 0.25f)
        for (sz in floatArrayOf(1.18f, 0.62f, -0.68f, -1.42f, -2.28f, -3.34f)) {
            val rad = 0.245f - ((1.32f - sz) / 4.80f) * 0.135f
            metal.addSegment(1, 0f, 3.25f, sz + 0.075f, 0f, 3.25f, sz - 0.075f, rad, rad, 8, 0.28f, 0.30f, 0.34f)
        }
        // Forged steel curved release prong, twin braided hemp sling cords & stitched dark-leather stone cradle!
        metal.addSegment(1, 0f, 3.25f, -3.45f, 0f, 3.31f, -3.76f, 0.036f, 0.015f, 6, 0.78f, 0.82f, 0.88f)
        metal.addEllipsoid(1, 0f, 3.26f, -3.56f, 0.055f, 0.055f, 0.035f, 3, 6, 0.44f, 0.46f, 0.50f) // Release ring
        wood.addSegment(1, 0f, 3.24f, -3.46f, -0.16f, 2.52f, -3.66f, 0.032f, 0.026f, 6, 0.78f, 0.66f, 0.48f)
        wood.addSegment(1, 0f, 3.24f, -3.46f,  0.16f, 2.52f, -3.66f, 0.032f, 0.026f, 6, 0.78f, 0.66f, 0.48f)
        wood.addEllipsoid(1, 0f, 2.48f, -3.67f, 0.26f, 0.13f, 0.26f, 4, 8, 0.40f, 0.26f, 0.16f) // Leather sling cradle

        // --- BONE 2: AUTHENTIC TAPERED TRAPEZOIDAL IRON-BOUND COUNTERWEIGHT HOPPER + GRANITE BALLAST ---
        // Suspended cleanly from front hanger trunnion (0, 3.25, +1.25); counter-rotates in shader to hang vertically!
        metal.addSegment(2, -0.66f, 3.25f, 1.25f, 0.66f, 3.25f, 1.25f, 0.095f, 0.095f, 8, 0.46f, 0.49f, 0.54f)
        // Twin triangular timber & forged-iron hanger struts fanning down from pivot to hopper shoulders
        for (sx in floatArrayOf(-0.54f, 0.54f)) {
            metal.addBox(2, sx, 3.12f, 1.25f, 0.14f, 0.26f, 0.24f, 0.72f, 0.54f, 0.24f) // Bronze suspension yoke
            wood.addSegment(2, sx, 3.22f, 1.25f, sx * 1.04f, 2.46f, 0.90f, 0.085f, 0.095f, 6, 0.48f, 0.32f, 0.18f)
            wood.addSegment(2, sx, 3.22f, 1.25f, sx * 1.04f, 2.46f, 1.60f, 0.085f, 0.095f, 6, 0.48f, 0.32f, 0.18f)
            metal.addSegment(2, sx, 3.22f, 1.25f, sx * 1.02f, 2.44f, 1.25f, 0.042f, 0.042f, 6, 0.28f, 0.30f, 0.34f)
        }
        // True Tapered Trapezoidal Timber Hopper (y = 1.48..2.54; wider at bottom for low center of mass!)
        val yB = 1.48f; val yT = 2.54f
        val bx0 = -0.68f; val bx1 = 0.68f; val bz0 = 1.25f - 0.62f; val bz1 = 1.25f + 0.62f
        val tx0 = -0.52f; val tx1 = 0.52f; val tz0 = 1.25f - 0.48f; val tz1 = 1.25f + 0.48f
        wood.addQuad(2, bx0, yB, bz1, bx1, yB, bz1, tx1, yT, tz1, tx0, yT, tz1, 0.50f, 0.34f, 0.20f) // Front sloped wall
        wood.addQuad(2, bx1, yB, bz0, bx0, yB, bz0, tx0, yT, tz0, tx1, yT, tz0, 0.46f, 0.31f, 0.18f) // Back sloped wall
        wood.addQuad(2, bx1, yB, bz1, bx1, yB, bz0, tx1, yT, tz0, tx1, yT, tz1, 0.48f, 0.33f, 0.19f) // Right sloped wall
        wood.addQuad(2, bx0, yB, bz0, bx0, yB, bz1, tx0, yT, tz1, tx0, yT, tz0, 0.48f, 0.33f, 0.19f) // Left sloped wall
        wood.addQuad(2, bx0, yB, bz0, bx1, yB, bz0, bx1, yB, bz1, bx0, yB, bz1, 0.36f, 0.24f, 0.14f) // Heavy bottom floor
        wood.addQuad(2, tx0, yT - 0.04f, tz1, tx1, yT - 0.04f, tz1, tx1, yT - 0.04f, tz0, tx0, yT - 0.04f, tz0, 0.40f, 0.28f, 0.16f)
        // Corner iron angle-brackets + 3 sloped riveted iron hoop straps encircling the trapezoidal hopper!
        for (cxi in 0..1) for (czi in 0..1) {
            val bxp = if (cxi == 0) bx0 else bx1; val txp = if (cxi == 0) tx0 else tx1
            val bzp = if (czi == 0) bz0 else bz1; val tzp = if (czi == 0) tz0 else tz1
            metal.addSegment(2, bxp, yB, bzp, txp, yT, tzp, 0.052f, 0.046f, 6, 0.26f, 0.28f, 0.32f)
        }
        for (k in floatArrayOf(0.14f, 0.50f, 0.86f)) {
            val ry = yB + (yT - yB) * k
            val hw = (0.68f + (0.52f - 0.68f) * k) * 2.04f
            val hd = (0.62f + (0.48f - 0.62f) * k) * 2.04f
            metal.addBox(2, 0f, ry - 0.045f, 1.25f, hw, 0.09f, hd, 0.27f, 0.29f, 0.33f)
        }
        // Brimming mound of 7 multi-tone dressed granite, limestone & dark-lead ballast stones crowning the hopper!
        wood.addEllipsoid(2, -0.28f, 2.60f, 1.12f, 0.26f, 0.19f, 0.24f, 4, 7, 0.76f, 0.74f, 0.70f)
        wood.addEllipsoid(2,  0.26f, 2.61f, 1.16f, 0.26f, 0.20f, 0.24f, 4, 7, 0.62f, 0.62f, 0.64f) // Granite
        wood.addEllipsoid(2, -0.24f, 2.59f, 1.40f, 0.24f, 0.18f, 0.22f, 4, 7, 0.84f, 0.81f, 0.76f) // Limestone
        wood.addEllipsoid(2,  0.24f, 2.62f, 1.42f, 0.25f, 0.19f, 0.23f, 4, 7, 0.70f, 0.68f, 0.65f)
        wood.addEllipsoid(2,  0.00f, 2.71f, 1.24f, 0.27f, 0.21f, 0.26f, 4, 8, 0.80f, 0.78f, 0.73f)
        metal.addBox(2, -0.02f, 2.58f, 1.02f, 0.30f, 0.14f, 0.16f, 0.34f, 0.36f, 0.40f) // Cast lead ingot ballast
        metal.addBox(2,  0.06f, 2.58f, 1.44f, 0.28f, 0.13f, 0.16f, 0.32f, 0.34f, 0.38f)

        // --- BONE 3: MULTI-FACETED HAND-CARVED LIMESTONE BOULDER (Centered at 0,0,0 for parabolic flight & spin!) ---
        boulder.addEllipsoid(3, 0f, 0f, 0f, 0.39f, 0.36f, 0.38f, 6, 10, 0.86f, 0.84f, 0.78f)
        boulder.addEllipsoid(3,  0.11f,  0.08f, -0.06f, 0.28f, 0.26f, 0.28f, 4, 7, 0.76f, 0.74f, 0.69f)
        boulder.addEllipsoid(3, -0.10f, -0.07f,  0.08f, 0.27f, 0.24f, 0.26f, 4, 7, 0.90f, 0.87f, 0.81f)

        return TrebuchetUnitMesh(wood.toArray(), metal.toArray(), boulder.toArray())
    }

    // =========================================================================
    // 6. ULTRA-DETAILED PHOTOREALISTIC HUMAN SIEGE CRAFTSMAN / BLACKSMITH (1.78m, Shader Mode 25.0)
    //    Portrait-grade 7.5-head athletic human anatomy matching our Royal Archers & Spearmen:
    //    multi-ring lofted muscular forearms, wrists, palms/thumbs/curled fingers (zero stick cylinders!),
    //    contoured multi-ring stitched leather apron with brass rivets & tool pouch, rolled-sleeve linen tunic,
    //    belt iron calipers, sculpted realistic face/lips/nose/beard/ears/glossy eyes, brass-rimmed goggles,
    //    left forged holding-tongs/chisel (Bone 2), and right Cross-Peen Blacksmith Hammer (Bone 3)!
    // =========================================================================
    fun buildSiegeEngineerUnitMesh(): SiegeEngineerUnitMesh {
        val body = SkinnedAcc()  // Realistic skin, hair, beard, contoured leather apron, boots, turned hammer handle
        val coat = SkinnedAcc()  // Tinted rolled-sleeve guild linen tunic & Renaissance craftsman cap
        val metal = SkinnedAcc() // Glossy eyes + catchlights, brass goggles/rivets/buckle, calipers, tongs & cross-peen hammer!

        // --- BONE 0: ATHLETIC STAGGERED WORKER LEGS, WOOL WORK TROUSERS & LACE-UP WORK BOOTS (y = 0.00..0.88) ---
        for (si in 0..1) {
            val sx = if (si == 0) 0.130f else -0.134f
            val sz = if (si == 0) 0.080f else -0.078f
            val legRings = arrayOf(
                floatArrayOf(sx,         0.016f, sz + 0.018f, 0.056f, 0.098f, 0.05f, 0.12f, 0.00f, 0.22f, 0.15f, 0.10f), // Thick cobbler sole
                floatArrayOf(sx,         0.068f, sz + 0.022f, 0.053f, 0.086f, 0.05f, 0.08f, 0.20f, 0.28f, 0.19f, 0.12f), // Boot vamp
                floatArrayOf(sx,         0.155f, sz + 0.004f, 0.047f, 0.055f, 0.04f, 0.04f, 0.46f, 0.31f, 0.21f, 0.13f), // Ankle crease
                floatArrayOf(sx,         0.275f, sz - 0.010f, 0.062f, 0.067f, 0.04f, 0.04f, 0.78f, 0.30f, 0.20f, 0.13f), // Lower calf
                floatArrayOf(sx,         0.375f, sz - 0.006f, 0.067f, 0.071f, 0.04f, 0.04f, 1.04f, 0.32f, 0.22f, 0.14f), // Upper boot calf
                floatArrayOf(sx,         0.445f, sz + 0.004f, 0.071f, 0.073f, 0.04f, 0.04f, 1.22f, 0.38f, 0.26f, 0.17f), // Folded leather cuff
                floatArrayOf(sx,         0.535f, sz + 0.014f, 0.067f, 0.071f, 0.04f, 0.04f, 1.46f, 0.40f, 0.36f, 0.32f), // Trouser knee
                floatArrayOf(sx * 0.94f, 0.715f, sz * 0.62f,  0.088f, 0.092f, 0.04f, 0.04f, 1.88f, 0.43f, 0.39f, 0.35f), // Muscular thigh
                floatArrayOf(sx * 0.76f, 0.878f, sz * 0.24f,  0.095f, 0.098f, 0.04f, 0.04f, 2.24f, 0.38f, 0.34f, 0.30f)  // Hip socket
            )
            body.addLoftedRings(0, legRings, segs = 12, axisMode = 1, capStart = true, capEnd = true, uScale = 1.2f)
            body.addEllipsoid(0, sx, 0.040f, sz + 0.082f, 0.052f, 0.035f, 0.056f, 4, 8, 0.27f, 0.18f, 0.11f) // Rounded leather toe cap
            // Brass boot lace eyelets
            for (ey in floatArrayOf(0.14f, 0.22f, 0.30f)) {
                metal.addEllipsoid(0, sx, ey, sz + 0.062f, 0.014f, 0.007f, 0.007f, 3, 5, 0.86f, 0.70f, 0.26f)
            }
        }

        // --- BONE 1: SCULPTED CRAFTSMAN TORSO, CONTOURED MULTI-RING LEATHER APRON, REALISTIC FACE & BRASS GOGGLES ---
        val torsoRings = arrayOf(
            floatArrayOf(0f, 0.855f, 0.000f, 0.174f, 0.122f, 0.05f, 0.04f, 0.00f, 0.88f, 0.88f, 0.88f), // Pelvis/waist
            floatArrayOf(0f, 0.985f, 0.004f, 0.168f, 0.118f, 0.05f, 0.04f, 0.38f, 0.93f, 0.93f, 0.93f), // Narrowed waist
            floatArrayOf(0f, 1.135f, 0.010f, 0.194f, 0.135f, 0.05f, 0.04f, 0.82f, 0.96f, 0.96f, 0.96f), // Ribcage
            floatArrayOf(0f, 1.255f, 0.012f, 0.212f, 0.144f, 0.06f, 0.04f, 1.18f, 0.99f, 0.99f, 0.99f), // Broad craftsman chest
            floatArrayOf(0f, 1.380f, 0.004f, 0.224f, 0.126f, 0.07f, 0.04f, 1.56f, 0.96f, 0.96f, 0.96f), // Broad shoulders
            floatArrayOf(0f, 1.445f, 0.002f, 0.122f, 0.095f, 0.06f, 0.04f, 1.78f, 0.92f, 0.92f, 0.92f), // Trapezius/collar
            floatArrayOf(0f, 1.468f, 0.002f, 0.088f, 0.080f, 0.04f, 0.04f, 1.90f, 0.88f, 0.88f, 0.88f)  // Linen neckband
        )
        coat.addLoftedRings(1, torsoRings, segs = 14, axisMode = 1, capStart = true, capEnd = true, uScale = 1.4f)
        // Exposed tanned chest V-neck at open shirt collar
        body.addEllipsoid(1, 0f, 1.425f, 0.082f, 0.046f, 0.046f, 0.025f, 3, 6, 0.92f, 0.76f, 0.64f)

        // Contoured Multi-Ring Heavy Stitched Leather Blacksmith/Carpenter Apron draping organically over chest & thighs!
        val apronRings = arrayOf(
            floatArrayOf(0f, 0.565f, 0.058f, 0.184f, 0.118f, 0.04f, 0.08f, 0.00f, 0.34f, 0.22f, 0.14f), // Lower hem flare
            floatArrayOf(0f, 0.735f, 0.045f, 0.180f, 0.118f, 0.04f, 0.06f, 0.52f, 0.37f, 0.24f, 0.15f), // Thigh drape
            floatArrayOf(0f, 0.895f, 0.032f, 0.178f, 0.120f, 0.04f, 0.05f, 1.00f, 0.35f, 0.23f, 0.14f), // Belted waist pinch
            floatArrayOf(0f, 1.075f, 0.042f, 0.172f, 0.118f, 0.04f, 0.04f, 1.54f, 0.39f, 0.26f, 0.16f), // Mid stomach
            floatArrayOf(0f, 1.245f, 0.056f, 0.148f, 0.106f, 0.04f, 0.04f, 2.02f, 0.40f, 0.27f, 0.17f), // Chest bib
            floatArrayOf(0f, 1.355f, 0.060f, 0.116f, 0.082f, 0.04f, 0.04f, 2.34f, 0.38f, 0.25f, 0.16f)  // Upper bib top
        )
        body.addLoftedRings(1, apronRings, segs = 12, axisMode = 1, capStart = true, capEnd = true, uScale = 1.1f)
        // Front stitched leather apron chest pocket + brass corner rivets + leather neck/shoulder straps!
        body.addBox(1, 0f, 1.06f, 0.155f, 0.17f, 0.13f, 0.032f, 0.31f, 0.20f, 0.12f)
        for (rx in floatArrayOf(-0.095f, 0.095f)) {
            metal.addEllipsoid(1, rx, 1.335f, 0.138f, 0.011f, 0.011f, 0.008f, 3, 5, 0.94f, 0.78f, 0.28f) // Brass bib rivets
            body.addSegment(1, rx, 1.345f, 0.132f, rx * 0.82f, 1.455f, 0.012f, 0.019f, 0.017f, 5, 0.27f, 0.18f, 0.11f)
            body.addSegment(1, rx * 0.82f, 1.455f, 0.012f, rx * 1.15f, 1.18f, -0.122f, 0.017f, 0.017f, 5, 0.27f, 0.18f, 0.11f)
        }
        // Heavy Leather Tool Belt, Cast-Brass Buckle, Left Nail Pouch & Right Forged Iron Calipers!
        body.addCylinder(1, 0f, 0.885f, 0.008f, 0.188f, 0.188f, 0.088f, 14, 0.24f, 0.16f, 0.10f)
        metal.addBox(1, 0f, 0.892f, 0.168f, 0.084f, 0.076f, 0.034f, 0.94f, 0.78f, 0.26f) // Cast-brass buckle
        body.addEllipsoid(1, 0.195f, 0.835f, 0.035f, 0.056f, 0.076f, 0.068f, 4, 8, 0.30f, 0.20f, 0.12f) // Nail/rivet pouch
        metal.addSegment(1, -0.198f, 0.92f, 0.02f, -0.215f, 0.65f, 0.065f, 0.016f, 0.012f, 5, 0.36f, 0.38f, 0.42f) // Iron dividers leg 1
        metal.addSegment(1, -0.198f, 0.92f, 0.02f, -0.175f, 0.66f, 0.095f, 0.016f, 0.012f, 5, 0.36f, 0.38f, 0.42f) // Iron dividers leg 2

        // Sculpted Realistic Human Neck & Portrait-Grade 7-Ring Head + Lips + Nose + Trimmed Beard + Glossy Eyes!
        body.addCylinder(1, 0f, 1.445f, 0.004f, 0.065f, 0.057f, 0.132f, 12, 0.92f, 0.76f, 0.64f)
        val headRings = arrayOf(
            floatArrayOf(0f, 1.536f, 0.018f, 0.050f, 0.070f, 0.06f, 0.10f, 0.10f, 0.90f, 0.74f, 0.62f), // Pointed chin
            floatArrayOf(0f, 1.564f, 0.017f, 0.072f, 0.092f, 0.05f, 0.07f, 0.38f, 0.94f, 0.78f, 0.66f), // Jawline & mouth
            floatArrayOf(0f, 1.602f, 0.015f, 0.084f, 0.100f, 0.04f, 0.05f, 0.74f, 0.96f, 0.80f, 0.68f), // Lower cheeks
            floatArrayOf(0f, 1.638f, 0.011f, 0.090f, 0.106f, 0.04f, 0.04f, 1.10f, 0.98f, 0.83f, 0.71f), // Cheekbones
            floatArrayOf(0f, 1.670f, 0.006f, 0.088f, 0.104f, 0.04f, 0.04f, 1.40f, 0.95f, 0.80f, 0.68f), // Eye orbits
            floatArrayOf(0f, 1.702f, 0.002f, 0.091f, 0.109f, 0.04f, 0.04f, 1.70f, 0.96f, 0.81f, 0.69f), // Brow ridge
            floatArrayOf(0f, 1.744f, -0.006f, 0.078f, 0.094f, 0.04f, 0.04f, 2.04f, 0.93f, 0.78f, 0.66f) // Crown
        )
        body.addLoftedRings(1, headRings, segs = 14, axisMode = 1, capStart = true, capEnd = true, uScale = 1.2f)
        // Sculpted nose bridge, tip, nostril wings & defined upper/lower lips
        body.addSegment(1, 0f, 1.668f, 0.103f, 0f, 1.618f, 0.127f, 0.012f, 0.015f, 6, 0.96f, 0.81f, 0.69f)
        body.addEllipsoid(1, 0f, 1.616f, 0.117f, 0.020f, 0.011f, 0.015f, 3, 6, 0.91f, 0.75f, 0.63f)
        body.addEllipsoid(1, 0f, 1.584f, 0.106f, 0.027f, 0.007f, 0.010f, 3, 6, 0.77f, 0.53f, 0.46f) // Upper lip
        body.addEllipsoid(1, 0f, 1.574f, 0.105f, 0.025f, 0.008f, 0.010f, 3, 6, 0.82f, 0.58f, 0.50f) // Lower lip
        // Trimmed Renaissance Craftsman Mustache, Chin Beard & Jaw Sideburns
        body.addSegment(1, -0.042f, 1.591f, 0.101f, 0.042f, 1.591f, 0.101f, 0.011f, 0.011f, 6, 0.28f, 0.20f, 0.14f)
        body.addEllipsoid(1, 0f, 1.542f, 0.068f, 0.064f, 0.038f, 0.052f, 4, 8, 0.28f, 0.20f, 0.14f)
        for (sx in floatArrayOf(-1f, 1f)) {
            body.addSegment(1, sx * 0.080f, 1.655f, 0.025f, sx * 0.062f, 1.555f, 0.062f, 0.018f, 0.016f, 5, 0.28f, 0.20f, 0.14f) // Sideburn
            body.addEllipsoid(1, sx * 0.092f, 1.642f, -0.004f, 0.016f, 0.031f, 0.021f, 4, 7, 0.92f, 0.76f, 0.64f) // Sculpted ear
            body.addEllipsoid(1, sx * 0.033f, 1.658f, 0.098f, 0.017f, 0.010f, 0.010f, 3, 6, 0.95f, 0.93f, 0.90f) // Sclera
            metal.addEllipsoid(1, sx * 0.033f, 1.658f, 0.105f, 0.009f, 0.009f, 0.007f, 3, 6, 0.14f, 0.10f, 0.08f) // Glossy iris
            metal.addEllipsoid(1, sx * 0.037f, 1.661f, 0.110f, 0.003f, 0.003f, 0.003f, 3, 5, 0.99f, 0.99f, 1.00f) // Catchlight
            body.addSegment(1, sx * 0.013f, 1.678f, 0.104f, sx * 0.055f, 1.675f, 0.094f, 0.0075f, 0.005f, 5, 0.24f, 0.17f, 0.12f) // Brow
        }
        // Sculpted Hair Nape + Renaissance Cloth Craftsman Cap + Detailed Brass-Rimmed Engineer Goggles on Forehead!
        body.addEllipsoid(1, 0f, 1.646f, -0.054f, 0.090f, 0.074f, 0.078f, 4, 10, 0.25f, 0.18f, 0.13f)
        coat.addEllipsoid(1, 0f, 1.748f, -0.014f, 0.120f, 0.068f, 0.130f, 5, 12, 0.86f, 0.86f, 0.86f)
        body.addCylinder(1, 0f, 1.696f, 0.00f, 0.099f, 0.101f, 0.032f, 12, 0.26f, 0.17f, 0.11f) // Leather goggle band
        metal.addBox(1, 0f, 1.706f, 0.106f, 0.038f, 0.014f, 0.014f, 0.92f, 0.74f, 0.24f) // Brass nose bridge
        for (sx in floatArrayOf(-0.044f, 0.044f)) {
            metal.addEllipsoid(1, sx, 1.712f, 0.103f, 0.031f, 0.029f, 0.024f, 4, 8, 0.94f, 0.76f, 0.26f) // Brass lens rim
            metal.addEllipsoid(1, sx, 1.712f, 0.116f, 0.021f, 0.020f, 0.012f, 3, 7, 0.42f, 0.64f, 0.78f) // Tinted blue lens
        }

        // --- BONE 2: LEFT MUSCULAR LOFTED BRACING ARM + PALM/FINGERS + FORGED IRON HOLDING-TONGS! ---
        val lSleeveRings = arrayOf(
            floatArrayOf(0.205f, 1.375f, 0.004f, 0.066f, 0.068f, 0.04f, 0.04f, 0.00f, 0.96f, 0.96f, 0.96f), // Deltoid shoulder
            floatArrayOf(0.228f, 1.295f, 0.035f, 0.060f, 0.062f, 0.04f, 0.04f, 0.45f, 0.95f, 0.95f, 0.95f), // Upper arm sleeve
            floatArrayOf(0.236f, 1.228f, 0.070f, 0.064f, 0.066f, 0.04f, 0.04f, 0.85f, 0.92f, 0.92f, 0.92f)  // Rolled sleeve cuff
        )
        coat.addLoftedRings(2, lSleeveRings, segs = 10, axisMode = 0, capStart = true, capEnd = true, uScale = 1.0f)
        val lArmRings = arrayOf(
            floatArrayOf(0.234f, 1.230f, 0.068f, 0.050f, 0.050f, 0.04f, 0.04f, 0.00f, 0.92f, 0.76f, 0.64f), // Lower bicep
            floatArrayOf(0.205f, 1.148f, 0.145f, 0.048f, 0.046f, 0.04f, 0.04f, 0.42f, 0.93f, 0.77f, 0.65f), // Elbow
            floatArrayOf(0.168f, 1.115f, 0.212f, 0.050f, 0.048f, 0.04f, 0.04f, 0.78f, 0.94f, 0.78f, 0.66f), // Muscular forearm swell
            floatArrayOf(0.118f, 1.088f, 0.285f, 0.038f, 0.036f, 0.04f, 0.04f, 1.15f, 0.90f, 0.74f, 0.62f), // Tapered wrist
            floatArrayOf(0.095f, 1.082f, 0.312f, 0.042f, 0.036f, 0.04f, 0.04f, 1.32f, 0.30f, 0.20f, 0.13f), // Leather work glove cuff
            floatArrayOf(0.074f, 1.076f, 0.345f, 0.042f, 0.034f, 0.04f, 0.04f, 1.52f, 0.28f, 0.19f, 0.12f)  // Gloved palm
        )
        body.addLoftedRings(2, lArmRings, segs = 10, axisMode = 0, capStart = true, capEnd = true, uScale = 1.0f)
        // Sculpted thumb & curled fingers gripping forged iron holding-tongs / carpenter chisel!
        body.addSegment(2, 0.088f, 1.094f, 0.335f, 0.052f, 1.106f, 0.372f, 0.016f, 0.013f, 5, 0.32f, 0.22f, 0.14f) // Thumb
        body.addEllipsoid(2, 0.058f, 1.066f, 0.368f, 0.028f, 0.032f, 0.026f, 3, 6, 0.26f, 0.17f, 0.11f) // Curled fingers
        metal.addSegment(2, 0.098f, 1.078f, 0.255f, 0.032f, 1.072f, 0.525f, 0.015f, 0.013f, 5, 0.34f, 0.36f, 0.40f) // Tongs rein 1
        metal.addSegment(2, 0.056f, 1.064f, 0.262f, 0.024f, 1.074f, 0.528f, 0.014f, 0.013f, 5, 0.30f, 0.32f, 0.36f) // Tongs rein 2
        metal.addBox(2, 0.028f, 1.055f, 0.542f, 0.042f, 0.036f, 0.072f, 0.42f, 0.44f, 0.48f) // Forged tongs jaws

        // --- BONE 3: RIGHT MUSCULAR LOFTED HAMMERING/SAWING ARM + PALM/FINGERS + CROSS-PEEN BLACKSMITH HAMMER! ---
        val rSleeveRings = arrayOf(
            floatArrayOf(-0.205f, 1.375f, 0.004f, 0.066f, 0.068f, 0.04f, 0.04f, 0.00f, 0.96f, 0.96f, 0.96f), // Deltoid shoulder
            floatArrayOf(-0.232f, 1.298f, 0.032f, 0.060f, 0.062f, 0.04f, 0.04f, 0.45f, 0.95f, 0.95f, 0.95f), // Upper arm sleeve
            floatArrayOf(-0.242f, 1.232f, 0.065f, 0.064f, 0.066f, 0.04f, 0.04f, 0.85f, 0.92f, 0.92f, 0.92f)  // Rolled sleeve cuff
        )
        coat.addLoftedRings(3, rSleeveRings, segs = 10, axisMode = 0, capStart = true, capEnd = true, uScale = 1.0f)
        val rArmRings = arrayOf(
            floatArrayOf(-0.240f, 1.234f, 0.064f, 0.052f, 0.052f, 0.04f, 0.04f, 0.00f, 0.92f, 0.76f, 0.64f), // Lower bicep
            floatArrayOf(-0.232f, 1.148f, 0.158f, 0.049f, 0.048f, 0.04f, 0.04f, 0.42f, 0.93f, 0.77f, 0.65f), // Elbow joint
            floatArrayOf(-0.212f, 1.145f, 0.235f, 0.052f, 0.050f, 0.04f, 0.04f, 0.78f, 0.94f, 0.78f, 0.66f), // Muscular forearm
            floatArrayOf(-0.184f, 1.154f, 0.312f, 0.039f, 0.038f, 0.04f, 0.04f, 1.15f, 0.90f, 0.74f, 0.62f), // Tapered wrist
            floatArrayOf(-0.172f, 1.156f, 0.340f, 0.044f, 0.040f, 0.04f, 0.04f, 1.34f, 0.30f, 0.20f, 0.13f), // Leather glove cuff
            floatArrayOf(-0.162f, 1.158f, 0.374f, 0.045f, 0.042f, 0.04f, 0.04f, 1.54f, 0.28f, 0.19f, 0.12f)  // Gloved grip hand
        )
        body.addLoftedRings(3, rArmRings, segs = 10, axisMode = 0, capStart = true, capEnd = true, uScale = 1.0f)
        body.addSegment(3, -0.148f, 1.178f, 0.362f, -0.132f, 1.190f, 0.395f, 0.016f, 0.013f, 5, 0.32f, 0.22f, 0.14f) // Thumb over grip
        body.addEllipsoid(3, -0.146f, 1.146f, 0.388f, 0.026f, 0.034f, 0.028f, 3, 6, 0.26f, 0.17f, 0.11f) // Curled knuckles
        // Turned Hickory Handle with Ergonomic Pommel + Forged-Steel Cross-Peen Blacksmith Hammer!
        body.addSegment(3, -0.160f, 1.055f, 0.348f, -0.160f, 1.580f, 0.458f, 0.024f, 0.022f, 8, 0.64f, 0.47f, 0.28f) // Hickory haft
        body.addEllipsoid(3, -0.160f, 1.048f, 0.346f, 0.029f, 0.024f, 0.029f, 3, 6, 0.56f, 0.40f, 0.23f) // Grip pommel
        metal.addSegment(3, -0.160f, 1.445f, 0.430f, -0.160f, 1.515f, 0.444f, 0.028f, 0.030f, 8, 0.34f, 0.36f, 0.40f) // Iron neck collar
        // Heavy Chamfered Steel Striking Poll (front) + Central Eye Cheek + Tapered Wedge Cross-Peen (back)!
        metal.addBox(3, -0.160f, 1.500f, 0.460f, 0.096f, 0.104f, 0.165f, 0.34f, 0.36f, 0.42f) // Central hammer eye body
        metal.addSegment(3, -0.160f, 1.552f, 0.535f, -0.160f, 1.552f, 0.625f, 0.056f, 0.050f, 8, 0.56f, 0.59f, 0.64f) // Polished steel poll face
        metal.addSegment(3, -0.160f, 1.552f, 0.382f, -0.160f, 1.552f, 0.295f, 0.048f, 0.018f, 6, 0.44f, 0.46f, 0.52f) // Tapered cross-peen wedge

        return SiegeEngineerUnitMesh(body.toArray(), coat.toArray(), metal.toArray())
    }

    // =========================================================================
    // 7. SIEGE WORKSHOP ACTORS (2 Live Firing Counterweight Trebuchets + 10 Realistic Craftsmen!)
    // =========================================================================
    fun buildTrebuchetActors(): List<TrebuchetActor> {
        val ox = WorldGeography.SIEGE_WORKSHOP_X
        val oz = WorldGeography.SIEGE_WORKSHOP_Z
        val ls = WorldGeography.OUTER_LANDMARK_SCALE
        val list = ArrayList<TrebuchetActor>(2)
        val lzArr = floatArrayOf(2.2f, 8.2f)
        val phases = floatArrayOf(0.0f, 2.65f)
        for (i in 0 until 2) {
            val wx = ox + 4.8f * ls; val wz = oz + lzArr[i] * ls
            val wy = WorldSiegeWorkshopBuilder.renderedTerrainY(wx, wz) + 0.075f * ls
            val tx = ox + 16.7f * ls; val tz = wz
            val ty = WorldSiegeWorkshopBuilder.renderedTerrainY(tx, tz) + 2.25f * ls
            list.add(TrebuchetActor(wx, wy, wz, (PI * 0.5).toFloat(), phases[i], tx, ty, tz))
        }
        return list
    }

    fun buildSiegeEngineerActors(): List<SiegeEngineerActor> {
        val ox = WorldGeography.SIEGE_WORKSHOP_X
        val oz = WorldGeography.SIEGE_WORKSHOP_Z
        val ls = WorldGeography.OUTER_LANDMARK_SCALE
        fun sx(lx: Float): Float = ox + lx * ls
        fun sz(lz: Float): Float = oz + lz * ls
        fun wy(lx: Float, lz: Float): Float = WorldSiegeWorkshopBuilder.renderedTerrainY(sx(lx), sz(lz)) + 0.08f * ls
        val list = ArrayList<SiegeEngineerActor>(10)

        // 1-2. Foundry Master Blacksmiths hammering rhythmically at the steel anvil & cast-bronze Demi-Culverin!
        list.add(SiegeEngineerActor(sx(10.6f), wy(10.6f, -8.8f), sz(-8.8f), PI.toFloat(), SiegeEngineerRole.HAMMERING, 0.2f, 0.78f, 0.34f, 0.18f))
        list.add(SiegeEngineerActor(sx(8.8f),  wy(8.8f,  -5.8f), sz(-5.8f), 0.45f,        SiegeEngineerRole.HAMMERING, 1.4f, 0.74f, 0.46f, 0.20f))

        // 3-4. Timber Carpenters SAWING fresh oak siege beams at the Sawhorse Bench (-15.8, -1.8) & Armored Battering Ram!
        list.add(SiegeEngineerActor(sx(-15.8f), wy(-15.8f, -1.02f), sz(-1.02f), PI.toFloat(), SiegeEngineerRole.SAWING, 0.4f, 0.34f, 0.46f, 0.62f))
        list.add(SiegeEngineerActor(sx(-11.4f), wy(-11.4f,  3.60f), sz(3.60f), -2.55f,       SiegeEngineerRole.SAWING, 1.9f, 0.80f, 0.62f, 0.28f))

        // 5-6. Siege Tower Builder & Torsion Ballista Artificer hammering iron armor plates & tuning ratchet gears!
        list.add(SiegeEngineerActor(sx(-10.4f), wy(-10.4f, 11.2f), sz(11.2f), -1.65f,     SiegeEngineerRole.HAMMERING, 1.1f, 0.76f, 0.48f, 0.22f))
        list.add(SiegeEngineerActor(sx(-4.4f),  wy(-4.4f,  8.4f),  sz(8.4f),  2.55f,      SiegeEngineerRole.HAMMERING, 2.7f, 0.38f, 0.52f, 0.44f))

        // 7-8. Trebuchet Crewmen cranking the treadwheel winches, signaling "FIRE!", & tracking the soaring boulders!
        list.add(SiegeEngineerActor(sx(3.4f),  wy(3.4f,  4.5f),   sz(4.5f),  1.42f,      SiegeEngineerRole.TREBUCHET_CREW, 0.0f, 0.82f, 0.50f, 0.16f))
        list.add(SiegeEngineerActor(sx(3.4f),  wy(3.4f, 10.6f),   sz(10.6f), 1.65f,      SiegeEngineerRole.TREBUCHET_CREW, 2.65f, 0.32f, 0.44f, 0.60f))

        // 9. Master Siege Architect in burgundy velvet tunic measuring blueprints & glancing up at the Siege Tower!
        list.add(SiegeEngineerActor(sx(-5.6f),  wy(-5.6f, -0.9f),  sz(-0.9f),  PI.toFloat(), SiegeEngineerRole.ARCHITECT_INSPECT, 0.6f, 0.62f, 0.16f, 0.22f))

        // 10. Senior Gate Artificer standing guard with natural weight-shifts & scanning at the South Wagon Arch!
        list.add(SiegeEngineerActor(sx(-3.2f),  wy(-3.2f, 14.8f),  sz(14.8f), 0.25f,      SiegeEngineerRole.GATE_WARDEN, 1.9f, 0.76f, 0.56f, 0.22f))

        return list
    }
}

