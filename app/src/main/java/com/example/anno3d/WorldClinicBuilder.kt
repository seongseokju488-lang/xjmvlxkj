package com.example.anno3d

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class WorldClinicData(
    val matChunks: List<WorldMatChunk>,
    val shadowVerts: FloatArray,
    val waterVerts: FloatArray
)

data class ClinicStaffUnitMesh(
    val bodyVerts: FloatArray,
    val coatVerts: FloatArray,
    val metalVerts: FloatArray
)

enum class ClinicStaffRole {
    TRIAGE_DOCTOR,
    HERBALIST_NURSE,
    PATROL_PHYSICIAN
}

data class ClinicStaffActor(
    val role: ClinicStaffRole,
    val homeLx: Float,
    val homeLz: Float,
    val faceYaw: Float,
    val coatR: Float,
    val coatG: Float,
    val coatB: Float,
    val phaseOffset: Float,
    val loopIndex: Int
)

/**
 * Ultra-Detailed Anno 1800 Old World Medical Clinic & Apothecary Infirmary ("아노 의료소")
 * Located at (CLINIC_X = 152, CLINIC_Z = -48) on the serene NE Health Terrace,
 * strictly outside the locked ±72 x ±62 village, connected to the East Highway & Military Quarter.
 *
 * Features:
 * - 38m x 32m bright limestone civic courtyard with wrought-iron fence, white stone piers,
 *   warm brass lanterns, and twin South & West red-cross arched entrance portals
 * - Grand 2-Story Neoclassical Hospital Hall with rusticated sandstone plinth, cream stucco facade,
 *   4-column classical portico, triangular pediment displaying a raised 3D crimson Red Cross emblem,
 *   verdigris copper hipped mansard roof, gilded dormers, and octagonal Copper Cupola Lantern Tower
 * - Flanking East & West sunlit recovery verandas with timber pergolas & convalescent benches
 * - West Medicinal Apothecary Herb Garden (4 raised herb beds in lavender, chamomile, rosemary & poppy)
 *   around an octagonal stone healing fountain (animated waterVerts) + Glass Apothecary Greenhouse
 * - East Triage Pavilion (linen recovery cots, apothecary bottle shelves) & Horse-Drawn White-Canvas
 *   Medical Ambulance Carriage emblazoned with Red Cross emblems on both sides
 * - 6 Animated Photorealistic 1.74m Physicians & Nurses (tending triage, herbs & patrolling courtyard)
 */
object WorldClinicBuilder {

    private const val VERTEX_FLOATS = 11
    private const val TWO_PI = (PI * 2.0).toFloat()
    private const val MAX_VERTS_PER_CHUNK = 24000

    private fun lin(c: Float): Float = c.coerceIn(0f, 1f).pow(2.2f)

    internal fun renderedTerrainY(px: Float, pz: Float): Float =
        WorldMilitaryBarracksBuilder.renderedTerrainY(px, pz)

    private class ClinicMeshBuilder(
        private val ox: Float,
        private val oz: Float
    ) {
        private class Bucket(val mat: MatId, val custom: CustomWorldMat) {
            var verts = FloatArray(1024 * VERTEX_FLOATS)
            var vertCount = 0
            var indices = ShortArray(2048)
            var idxCount = 0
            var minX = Float.POSITIVE_INFINITY; var maxX = Float.NEGATIVE_INFINITY
            var minY = Float.POSITIVE_INFINITY; var maxY = Float.NEGATIVE_INFINITY
            var minZ = Float.POSITIVE_INFINITY; var maxZ = Float.NEGATIVE_INFINITY

            fun ensure(addV: Int, addI: Int) {
                val needV = (vertCount + addV) * VERTEX_FLOATS
                if (needV > verts.size) {
                    var next = verts.size * 2
                    while (next < needV) next *= 2
                    verts = verts.copyOf(next)
                }
                val needI = idxCount + addI
                if (needI > indices.size) {
                    var next = indices.size * 2
                    while (next < needI) next *= 2
                    indices = indices.copyOf(next)
                }
            }

            fun pushVert(
                px: Float, py: Float, pz: Float,
                nx: Float, ny: Float, nz: Float,
                u: Float, v: Float,
                cr: Float, cg: Float, cb: Float
            ): Int {
                ensure(1, 0)
                val idx = vertCount++
                val o = idx * VERTEX_FLOATS
                verts[o] = px; verts[o + 1] = py; verts[o + 2] = pz
                verts[o + 3] = nx; verts[o + 4] = ny; verts[o + 5] = nz
                verts[o + 6] = u; verts[o + 7] = v
                verts[o + 8] = cr; verts[o + 9] = cg; verts[o + 10] = cb
                if (px < minX) minX = px; if (px > maxX) maxX = px
                if (py < minY) minY = py; if (py > maxY) maxY = py
                if (pz < minZ) minZ = pz; if (pz > maxZ) maxZ = pz
                return idx
            }

            fun pushTri(a: Int, b: Int, c: Int) {
                ensure(0, 3)
                indices[idxCount++] = a.toShort()
                indices[idxCount++] = b.toShort()
                indices[idxCount++] = c.toShort()
            }
        }

        private val buckets = ArrayList<Bucket>(18)
        private val finishedChunks = ArrayList<WorldMatChunk>(24)
        private var shadowArr = FloatArray(1024 * 3)
        private var shadowSize = 0
        private var waterArr = FloatArray(128 * 5)
        private var waterSize = 0

        fun gy(lx: Float, lz: Float): Float = renderedTerrainY(ox + lx, oz + lz)

        private fun bucket(mat: MatId, custom: CustomWorldMat = CustomWorldMat.NONE, addV: Int = 64): Bucket {
            var b = buckets.firstOrNull { it.mat == mat && it.custom == custom }
            if (b == null) {
                b = Bucket(mat, custom)
                buckets.add(b)
            }
            if (b.vertCount + addV >= MAX_VERTS_PER_CHUNK && b.idxCount > 0) {
                finishedChunks.add(toChunk(b))
                b.vertCount = 0; b.idxCount = 0
                b.minX = Float.POSITIVE_INFINITY; b.maxX = Float.NEGATIVE_INFINITY
                b.minY = Float.POSITIVE_INFINITY; b.maxY = Float.NEGATIVE_INFINITY
                b.minZ = Float.POSITIVE_INFINITY; b.maxZ = Float.NEGATIVE_INFINITY
            }
            return b
        }

        private fun toChunk(b: Bucket): WorldMatChunk {
            val cx = (b.minX + b.maxX) * 0.5f
            val cy = (b.minY + b.maxY) * 0.5f
            val cz = (b.minZ + b.maxZ) * 0.5f
            val dx = (b.maxX - b.minX) * 0.5f
            val dy = (b.maxY - b.minY) * 0.5f
            val dz = (b.maxZ - b.minZ) * 0.5f
            return WorldMatChunk(
                mat = b.mat,
                verts = b.verts.copyOf(b.vertCount * VERTEX_FLOATS),
                indices = b.indices.copyOf(b.idxCount),
                cx = cx, cy = cy, cz = cz,
                radius = sqrt(dx * dx + dy * dy + dz * dz) + 2f,
                customMat = b.custom
            )
        }

        fun addTri(
            mat: MatId,
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            x2: Float, y2: Float, z2: Float,
            u0: Float, v0: Float, u1: Float, v1: Float, u2: Float, v2: Float,
            r: Float = 1f, g: Float = 1f, b: Float = 1f,
            custom: CustomWorldMat = CustomWorldMat.NONE
        ) {
            val ux = x1 - x0; val uy = y1 - y0; val uz = z1 - z0
            val vx = x2 - x0; val vy = y2 - y0; val vz = z2 - z0
            var nx = uy * vz - uz * vy
            var ny = uz * vx - ux * vz
            var nz = ux * vy - uy * vx
            val len = sqrt(nx * nx + ny * ny + nz * nz)
            if (len < 1e-6f) return
            nx /= len; ny /= len; nz /= len
            val lr = lin(r); val lg = lin(g); val lb = lin(b)
            val bk = bucket(mat, custom, 3)
            val i0 = bk.pushVert(ox + x0, y0, oz + z0, nx, ny, nz, u0, v0, lr, lg, lb)
            val i1 = bk.pushVert(ox + x1, y1, oz + z1, nx, ny, nz, u1, v1, lr, lg, lb)
            val i2 = bk.pushVert(ox + x2, y2, oz + z2, nx, ny, nz, u2, v2, lr, lg, lb)
            bk.pushTri(i0, i1, i2)
        }

        fun addQuad(
            mat: MatId,
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            x2: Float, y2: Float, z2: Float,
            x3: Float, y3: Float, z3: Float,
            u0: Float = 0f, v0: Float = 0f, u1: Float = 1f, v1: Float = 1f,
            r: Float = 1f, g: Float = 1f, b: Float = 1f,
            custom: CustomWorldMat = CustomWorldMat.NONE
        ) {
            val ux = x1 - x0; val uy = y1 - y0; val uz = z1 - z0
            val vx = x2 - x0; val vy = y2 - y0; val vz = z2 - z0
            var nx = uy * vz - uz * vy
            var ny = uz * vx - ux * vz
            var nz = ux * vy - uy * vx
            val len = sqrt(nx * nx + ny * ny + nz * nz)
            if (len < 1e-6f) return
            nx /= len; ny /= len; nz /= len
            val lr = lin(r); val lg = lin(g); val lb = lin(b)
            val bk = bucket(mat, custom, 4)
            val i0 = bk.pushVert(ox + x0, y0, oz + z0, nx, ny, nz, u0, v0, lr, lg, lb)
            val i1 = bk.pushVert(ox + x1, y1, oz + z1, nx, ny, nz, u1, v0, lr, lg, lb)
            val i2 = bk.pushVert(ox + x2, y2, oz + z2, nx, ny, nz, u1, v1, lr, lg, lb)
            val i3 = bk.pushVert(ox + x3, y3, oz + z3, nx, ny, nz, u0, v1, lr, lg, lb)
            bk.pushTri(i0, i1, i2); bk.pushTri(i0, i2, i3)
        }

        fun addBox(
            mat: MatId,
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            r: Float = 1f, g: Float = 1f, b: Float = 1f,
            uvScale: Float = 0.5f,
            custom: CustomWorldMat = CustomWorldMat.NONE
        ) {
            val w = abs(x1 - x0); val h = abs(y1 - y0); val d = abs(z1 - z0)
            addQuad(mat, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 0f, 0f, w * uvScale, h * uvScale, r, g, b, custom)
            addQuad(mat, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 0f, 0f, w * uvScale, h * uvScale, r * 0.92f, g * 0.92f, b * 0.92f, custom)
            addQuad(mat, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, 0f, 0f, d * uvScale, h * uvScale, r * 0.95f, g * 0.95f, b * 0.95f, custom)
            addQuad(mat, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, 0f, 0f, d * uvScale, h * uvScale, r * 0.90f, g * 0.90f, b * 0.90f, custom)
            addQuad(mat, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, 0f, 0f, w * uvScale, d * uvScale, r * 1.04f, g * 1.04f, b * 1.04f, custom)
        }

        fun addCylinder(
            mat: MatId,
            cx: Float, y0: Float, cz: Float,
            rBot: Float, rTop: Float, h: Float,
            segs: Int = 10,
            r: Float = 1f, g: Float = 1f, b: Float = 1f,
            custom: CustomWorldMat = CustomWorldMat.NONE,
            capTop: Boolean = true
        ) {
            val y1 = y0 + h
            for (i in 0 until segs) {
                val a0 = i.toFloat() / segs * TWO_PI
                val a1 = (i + 1).toFloat() / segs * TWO_PI
                val c0 = cos(a0); val s0 = sin(a0)
                val c1 = cos(a1); val s1 = sin(a1)
                addQuad(
                    mat,
                    cx + c0 * rBot, y0, cz + s0 * rBot,
                    cx + c1 * rBot, y0, cz + s1 * rBot,
                    cx + c1 * rTop, y1, cz + s1 * rTop,
                    cx + c0 * rTop, y1, cz + s0 * rTop,
                    i.toFloat() / segs * 2f, 0f, (i + 1).toFloat() / segs * 2f, h * 0.5f,
                    r, g, b, custom
                )
                if (capTop && rTop > 0.005f) {
                    addTri(
                        mat,
                        cx, y1, cz,
                        cx + c1 * rTop, y1, cz + s1 * rTop,
                        cx + c0 * rTop, y1, cz + s0 * rTop,
                        0.5f, 0.5f, 0.5f + c1 * 0.5f, 0.5f + s1 * 0.5f, 0.5f + c0 * 0.5f, 0.5f + s0 * 0.5f,
                        r * 1.03f, g * 1.03f, b * 1.03f, custom
                    )
                }
            }
        }

        fun addBeam(
            mat: MatId,
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            rad0: Float, rad1: Float = rad0,
            segs: Int = 6,
            r: Float = 1f, g: Float = 1f, b: Float = 1f,
            custom: CustomWorldMat = CustomWorldMat.NONE
        ) {
            val dx = x1 - x0; val dy = y1 - y0; val dz = z1 - z0
            val len = sqrt(dx * dx + dy * dy + dz * dz)
            if (len < 1e-4f) return
            val fx = dx / len; val fy = dy / len; val fz = dz / len
            var ux = 0f; var uy = 1f; var uz = 0f
            if (abs(fy) > 0.92f) { ux = 1f; uy = 0f; uz = 0f }
            var rx = fy * uz - fz * uy; var ry = fz * ux - fx * uz; var rz = fx * uy - fy * ux
            val rl = sqrt(rx * rx + ry * ry + rz * rz)
            if (rl < 1e-5f) return
            rx /= rl; ry /= rl; rz /= rl
            val bx = ry * fz - rz * fy; val by = rz * fx - rx * fz; val bz = rx * fy - ry * fx
            for (i in 0 until segs) {
                val a0 = i.toFloat() / segs * TWO_PI
                val a1 = (i + 1).toFloat() / segs * TWO_PI
                val c0 = cos(a0); val s0 = sin(a0)
                val c1 = cos(a1); val s1 = sin(a1)
                val nx0 = rx * c0 + bx * s0; val ny0 = ry * c0 + by * s0; val nz0 = rz * c0 + bz * s0
                val nx1 = rx * c1 + bx * s1; val ny1 = ry * c1 + by * s1; val nz1 = rz * c1 + bz * s1
                addQuad(
                    mat,
                    x0 + nx0 * rad0, y0 + ny0 * rad0, z0 + nz0 * rad0,
                    x0 + nx1 * rad0, y0 + ny1 * rad0, z0 + nz1 * rad0,
                    x1 + nx1 * rad1, y1 + ny1 * rad1, z1 + nz1 * rad1,
                    x1 + nx0 * rad1, y1 + ny0 * rad1, z1 + nz0 * rad1,
                    0f, 0f, 1f, len * 0.5f, r, g, b, custom
                )
            }
        }

        fun addSphere(
            mat: MatId,
            cx: Float, cy: Float, cz: Float,
            rx: Float, ry: Float, rz: Float,
            stacks: Int = 5, slices: Int = 8,
            r: Float = 1f, g: Float = 1f, b: Float = 1f,
            custom: CustomWorldMat = CustomWorldMat.NONE
        ) {
            for (st in 0 until stacks) {
                val p0 = -PI.toFloat() * 0.5f + PI.toFloat() * st / stacks
                val p1 = -PI.toFloat() * 0.5f + PI.toFloat() * (st + 1) / stacks
                val cp0 = cos(p0); val sp0 = sin(p0)
                val cp1 = cos(p1); val sp1 = sin(p1)
                val sh = 0.84f + 0.16f * (sp0 * 0.5f + 0.5f)
                for (sl in 0 until slices) {
                    val t0 = TWO_PI * sl / slices
                    val t1 = TWO_PI * (sl + 1) / slices
                    val ct0 = cos(t0); val st0 = sin(t0)
                    val ct1 = cos(t1); val st1 = sin(t1)
                    addQuad(
                        mat,
                        cx + rx * cp0 * ct0, cy + ry * sp0, cz + rz * cp0 * st0,
                        cx + rx * cp0 * ct1, cy + ry * sp0, cz + rz * cp0 * st1,
                        cx + rx * cp1 * ct1, cy + ry * sp1, cz + rz * cp1 * st1,
                        cx + rx * cp1 * ct0, cy + ry * sp1, cz + rz * cp1 * st0,
                        sl.toFloat() / slices, st.toFloat() / stacks,
                        (sl + 1).toFloat() / slices, (st + 1).toFloat() / stacks,
                        r * sh, g * sh, b * sh, custom
                    )
                }
            }
        }

        fun addTerrainPatch(
            mat: MatId, custom: CustomWorldMat,
            x0: Float, z0: Float, x1: Float, z1: Float,
            nx: Int, nz: Int, yLift: Float,
            uvScale: Float = 0.25f,
            r: Float = 1f, g: Float = 1f, b: Float = 1f
        ) {
            val dx = (x1 - x0) / nx
            val dz = (z1 - z0) / nz
            for (iz in 0 until nz) {
                val za = z0 + iz * dz; val zb = za + dz
                for (ix in 0 until nx) {
                    val xa = x0 + ix * dx; val xb = xa + dx
                    val y00 = gy(xa, za) + yLift
                    val y10 = gy(xb, za) + yLift
                    val y11 = gy(xb, zb) + yLift
                    val y01 = gy(xa, zb) + yLift
                    addQuad(
                        mat,
                        xa, y01, zb,
                        xb, y11, zb,
                        xb, y10, za,
                        xa, y00, za,
                        xa * uvScale, zb * uvScale, xb * uvScale, za * uvScale,
                        r, g, b, custom
                    )
                }
            }
        }

        fun addWaterCircle(cx: Float, cz: Float, rad: Float, wy: Float, segs: Int = 10) {
            val need = waterSize + segs * 15
            if (need > waterArr.size) waterArr = waterArr.copyOf(max(waterArr.size * 2, need))
            fun push(px: Float, pz: Float, u: Float, v: Float) {
                waterArr[waterSize++] = ox + px
                waterArr[waterSize++] = wy
                waterArr[waterSize++] = oz + pz
                waterArr[waterSize++] = u
                waterArr[waterSize++] = v
            }
            for (i in 0 until segs) {
                val a0 = i.toFloat() / segs * TWO_PI
                val a1 = (i + 1).toFloat() / segs * TWO_PI
                push(cx, cz, -0.55f, 0.0f)
                push(cx + cos(a1) * rad, cz + sin(a1) * rad, -0.40f, 0.0f)
                push(cx + cos(a0) * rad, cz + sin(a0) * rad, -0.40f, 0.0f)
            }
        }

        fun addShadowBlob(lx: Float, lz: Float, rx: Float, rz: Float) {
            val need = shadowSize + 30
            if (need > shadowArr.size) shadowArr = shadowArr.copyOf(max(shadowArr.size * 2, need))
            val lx0 = lx - rx; val lx1 = lx + rx
            val lz0 = lz - rz; val lz1 = lz + rz
            val y00 = gy(lx0, lz0) + 0.065f
            val y10 = gy(lx1, lz0) + 0.065f
            val y11 = gy(lx1, lz1) + 0.065f
            val y01 = gy(lx0, lz1) + 0.065f
            val wx0 = ox + lx0; val wx1 = ox + lx1
            val wz0 = oz + lz0; val wz1 = oz + lz1
            fun emit(px: Float, py: Float, pz: Float, u: Float, v: Float) {
                shadowArr[shadowSize++] = px; shadowArr[shadowSize++] = py; shadowArr[shadowSize++] = pz
                shadowArr[shadowSize++] = u; shadowArr[shadowSize++] = v
            }
            emit(wx0, y00, wz0, -1f, -1f); emit(wx1, y10, wz0, 1f, -1f); emit(wx1, y11, wz1, 1f, 1f)
            emit(wx0, y00, wz0, -1f, -1f); emit(wx1, y11, wz1, 1f, 1f); emit(wx0, y01, wz1, -1f, 1f)
        }

        fun addHippedMansardRoof(
            mat: MatId,
            x0: Float, x1: Float, z0: Float, z1: Float,
            yEave: Float, yPeak: Float, insetX: Float, insetZ: Float,
            r: Float = 1f, g: Float = 1f, b: Float = 1f,
            custom: CustomWorldMat = CustomWorldMat.NONE
        ) {
            val rx0 = x0 + insetX; val rx1 = x1 - insetX
            val rz0 = z0 + insetZ; val rz1 = z1 - insetZ
            // South, North, East, West slopes + flat top deck
            addQuad(mat, x0, yEave, z1, x1, yEave, z1, rx1, yPeak, rz1, rx0, yPeak, rz1, 0f, 0f, 4f, 2f, r, g, b, custom)
            addQuad(mat, x1, yEave, z0, x0, yEave, z0, rx0, yPeak, rz0, rx1, yPeak, rz0, 0f, 0f, 4f, 2f, r * 0.90f, g * 0.90f, b * 0.90f, custom)
            addQuad(mat, x1, yEave, z1, x1, yEave, z0, rx1, yPeak, rz0, rx1, yPeak, rz1, 0f, 0f, 3f, 2f, r * 0.95f, g * 0.95f, b * 0.95f, custom)
            addQuad(mat, x0, yEave, z0, x0, yEave, z1, rx0, yPeak, rz1, rx0, yPeak, rz0, 0f, 0f, 3f, 2f, r * 0.88f, g * 0.88f, b * 0.88f, custom)
            addQuad(mat, rx0, yPeak, rz1, rx1, yPeak, rz1, rx1, yPeak, rz0, rx0, yPeak, rz0, 0f, 0f, 3f, 2f, r * 0.96f, g * 0.96f, b * 0.96f, custom)
        }

        fun addRedCrossEmblem(cx: Float, cy: Float, cz: Float, size: Float, thickness: Float, faceAxisZ: Boolean = true) {
            val arm = size * 0.50f
            val bar = size * 0.17f
            if (faceAxisZ) {
                // White marble backing plaque + raised crimson Red Cross (+)
                addBox(MatId.CANVAS_COLOR, cx - arm * 1.24f, cy - arm * 1.24f, cz - thickness * 0.4f, cx + arm * 1.24f, cy + arm * 1.24f, cz + thickness * 0.5f, 0.96f, 0.95f, 0.93f)
                addBox(MatId.CANVAS_COLOR, cx - bar, cy - arm, cz - thickness * 0.1f, cx + bar, cy + arm, cz + thickness, 0.86f, 0.13f, 0.14f)
                addBox(MatId.CANVAS_COLOR, cx - arm, cy - bar, cz - thickness * 0.1f, cx + arm, cy + bar, cz + thickness, 0.86f, 0.13f, 0.14f)
            } else {
                addBox(MatId.CANVAS_COLOR, cx - thickness * 0.4f, cy - arm * 1.24f, cz - arm * 1.24f, cx + thickness * 0.5f, cy + arm * 1.24f, cz + arm * 1.24f, 0.96f, 0.95f, 0.93f)
                addBox(MatId.CANVAS_COLOR, cx - thickness * 0.1f, cy - arm, cz - bar, cx + thickness, cy + arm, cz + bar, 0.86f, 0.13f, 0.14f)
                addBox(MatId.CANVAS_COLOR, cx - thickness * 0.1f, cy - bar, cz - arm, cx + thickness, cy + bar, cz + arm, 0.86f, 0.13f, 0.14f)
            }
        }

        fun addSpokedWheel(cx: Float, cy: Float, cz: Float, radius: Float, thickness: Float, spokes: Int = 8) {
            val innerR = radius * 0.84f
            val halfT = thickness * 0.5f
            addBeam(MatId.TIMBER_DARK, cx - halfT * 1.4f, cy, cz, cx + halfT * 1.4f, cy, cz, radius * 0.20f, radius * 0.20f, 8, 0.82f, 0.72f, 0.60f)
            val rimSegs = 10
            for (i in 0 until rimSegs) {
                val a0 = i.toFloat() / rimSegs * TWO_PI
                val a1 = (i + 1).toFloat() / rimSegs * TWO_PI
                val y0 = cy + sin(a0) * radius; val z0 = cz + cos(a0) * radius
                val y1 = cy + sin(a1) * radius; val z1 = cz + cos(a1) * radius
                val iy0 = cy + sin(a0) * innerR; val iz0 = cz + cos(a0) * innerR
                val iy1 = cy + sin(a1) * innerR; val iz1 = cz + cos(a1) * innerR
                addQuad(MatId.CANVAS_COLOR, cx - halfT, y0, z0, cx + halfT, y0, z0, cx + halfT, y1, z1, cx - halfT, y1, z1, 0f, 0f, 1f, 1f, 0.22f, 0.24f, 0.28f)
                addQuad(MatId.TIMBER_BARN, cx + halfT, iy0, iz0, cx + halfT, y0, z0, cx + halfT, y1, z1, cx + halfT, iy1, iz1, 0f, 0f, 1f, 1f, 0.90f, 0.80f, 0.66f)
                addQuad(MatId.TIMBER_BARN, cx - halfT, y0, z0, cx - halfT, iy0, iz0, cx - halfT, iy1, iz1, cx - halfT, y1, z1, 0f, 0f, 1f, 1f, 0.82f, 0.72f, 0.60f)
            }
            for (s in 0 until spokes) {
                val ang = s.toFloat() / spokes * TWO_PI
                addBeam(MatId.TIMBER_BARN, cx, cy, cz, cx, cy + sin(ang) * innerR, cz + cos(ang) * innerR, radius * 0.055f, radius * 0.045f, 5, 0.90f, 0.80f, 0.66f)
            }
        }

        fun build(): WorldClinicData {
            for (b in buckets) {
                if (b.idxCount > 0) finishedChunks.add(toChunk(b))
            }
            return WorldClinicData(
                matChunks = finishedChunks,
                shadowVerts = shadowArr.copyOf(shadowSize),
                waterVerts = waterArr.copyOf(waterSize)
            )
        }
    }

    fun buildClinic(): WorldClinicData {
        val ox = WorldGeography.CLINIC_X
        val oz = WorldGeography.CLINIC_Z
        val mb = ClinicMeshBuilder(ox, oz)

        // =====================================================================
        // 1. BRIGHT LIMESTONE COURTYARD, WALKWAYS & WROUGHT-IRON PERIMETER FENCE
        // =====================================================================
        mb.addTerrainPatch(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, -19.2f, -15.8f, 19.2f, 15.8f, 8, 7, 0.042f, 0.24f, 0.96f, 0.95f, 0.91f)
        // Central grand walkway from South Gate straight to Hospital Portico
        mb.addTerrainPatch(MatId.STONE_LIGHT, CustomWorldMat.NONE, -3.2f, -2.0f, 3.2f, 15.8f, 3, 5, 0.068f, 0.30f, 0.98f, 0.96f, 0.92f)
        // Cross promenade connecting West Herb Garden to East Ambulance & Triage Court
        mb.addTerrainPatch(MatId.STONE_LIGHT, CustomWorldMat.NONE, -19.0f, 2.0f, 19.0f, 6.2f, 7, 2, 0.064f, 0.30f, 0.97f, 0.95f, 0.90f)

        // Low limestone garden wall + dark wrought-iron railings around perimeter (with South & West Gate openings)
        val wallX = 18.8f; val wallZ = 15.4f
        fun addFenceSegment(x0: Float, z0: Float, x1: Float, z1: Float, piers: Int) {
            for (i in 0 until piers) {
                val t0 = i.toFloat() / piers
                val t1 = (i + 1).toFloat() / piers
                val xa = x0 + (x1 - x0) * t0; val za = z0 + (z1 - z0) * t0
                val xb = x0 + (x1 - x0) * t1; val zb = z0 + (z1 - z0) * t1
                val ym = mb.gy((xa + xb) * 0.5f, (za + zb) * 0.5f)
                val thick = 0.22f
                mb.addBox(MatId.STONE_LIGHT, minOf(xa, xb) - thick, ym - 0.18f, minOf(za, zb) - thick, maxOf(xa, xb) + thick, ym + 0.62f, maxOf(za, zb) + thick, 0.94f, 0.93f, 0.89f)
                // Iron top & mid rail
                mb.addBeam(MatId.CANVAS_COLOR, xa, ym + 1.48f, za, xb, ym + 1.48f, zb, 0.045f, 0.045f, 5, 0.16f, 0.18f, 0.21f)
                mb.addBeam(MatId.CANVAS_COLOR, xa, ym + 0.92f, za, xb, ym + 0.92f, zb, 0.032f, 0.032f, 5, 0.16f, 0.18f, 0.21f)
                // Vertical iron pickets
                for (p in 1..4) {
                    val u = p / 5f
                    val px = xa + (xb - xa) * u; val pz = za + (zb - za) * u
                    mb.addCylinder(MatId.CANVAS_COLOR, px, ym + 0.60f, pz, 0.025f, 0.025f, 0.92f, 5, 0.15f, 0.17f, 0.20f)
                }
            }
            // Corner & intermediate stone piers
            for (i in 0..piers) {
                val t = i.toFloat() / piers
                val px = x0 + (x1 - x0) * t; val pz = z0 + (z1 - z0) * t
                val py = mb.gy(px, pz)
                mb.addBox(MatId.STONE_LIGHT, px - 0.36f, py - 0.18f, pz - 0.36f, px + 0.36f, py + 1.72f, pz + 0.36f, 0.96f, 0.95f, 0.91f)
                mb.addBox(MatId.STONE_LIGHT, px - 0.44f, py + 1.72f, pz - 0.44f, px + 0.44f, py + 1.92f, pz + 0.44f, 0.98f, 0.97f, 0.93f)
            }
        }
        addFenceSegment(-wallX, -wallZ, wallX, -wallZ, 6)   // North
        addFenceSegment(wallX, -wallZ, wallX, wallZ, 5)     // East
        addFenceSegment(-wallX, wallZ, -3.4f, wallZ, 3)     // South-West
        addFenceSegment(3.4f, wallZ, wallX, wallZ, 3)       // South-East
        addFenceSegment(-wallX, -wallZ, -wallX, 1.4f, 3)    // West-North
        addFenceSegment(-wallX, 6.8f, -wallX, wallZ, 2)     // West-South

        // South Grand Entrance Gate Arch with Red Cross Sign & Brass Lanterns
        val sgY = mb.gy(0f, wallZ)
        for (side in floatArrayOf(-3.4f, 3.4f)) {
            mb.addBox(MatId.STONE_LIGHT, side - 0.62f, sgY - 0.2f, wallZ - 0.62f, side + 0.62f, sgY + 3.45f, wallZ + 0.62f, 0.97f, 0.96f, 0.92f)
            mb.addBox(MatId.STONE_LIGHT, side - 0.74f, sgY + 3.45f, wallZ - 0.74f, side + 0.74f, sgY + 3.74f, wallZ + 0.74f, 0.99f, 0.98f, 0.94f)
            // Warm brass gate lantern
            mb.addCylinder(MatId.CANVAS_COLOR, side, sgY + 3.74f, wallZ, 0.14f, 0.24f, 0.56f, 6, 1.0f, 0.90f, 0.54f)
            mb.addCylinder(MatId.ROOF_COPPER, side, sgY + 4.30f, wallZ, 0.28f, 0.04f, 0.30f, 6, 0.36f, 0.68f, 0.60f)
        }
        mb.addBeam(MatId.CANVAS_COLOR, -3.4f, sgY + 3.35f, wallZ, 0f, sgY + 4.35f, wallZ, 0.09f, 0.09f, 6, 0.16f, 0.18f, 0.22f)
        mb.addBeam(MatId.CANVAS_COLOR, 3.4f, sgY + 3.35f, wallZ, 0f, sgY + 4.35f, wallZ, 0.09f, 0.09f, 6, 0.16f, 0.18f, 0.22f)
        mb.addRedCrossEmblem(0f, sgY + 4.42f, wallZ, 1.15f, 0.18f, faceAxisZ = true)

        // West Emergency Gate Pillars (facing the Military Barracks)
        val wgY = mb.gy(-wallX, 4.1f)
        for (sz in floatArrayOf(1.4f, 6.8f)) {
            mb.addBox(MatId.STONE_LIGHT, -wallX - 0.52f, wgY - 0.2f, sz - 0.52f, -wallX + 0.52f, wgY + 2.90f, sz + 0.52f, 0.96f, 0.95f, 0.91f)
            mb.addCylinder(MatId.CANVAS_COLOR, -wallX, wgY + 2.90f, sz, 0.12f, 0.20f, 0.44f, 6, 1.0f, 0.90f, 0.54f)
        }
        mb.addRedCrossEmblem(-wallX, wgY + 3.55f, 4.1f, 0.88f, 0.16f, faceAxisZ = false)
        mb.addBeam(MatId.CANVAS_COLOR, -wallX, wgY + 2.82f, 1.4f, -wallX, wgY + 3.48f, 4.1f, 0.08f, 0.08f, 6, 0.16f, 0.18f, 0.22f)
        mb.addBeam(MatId.CANVAS_COLOR, -wallX, wgY + 2.82f, 6.8f, -wallX, wgY + 3.48f, 4.1f, 0.08f, 0.08f, 6, 0.16f, 0.18f, 0.22f)

        // =====================================================================
        // 2. GRAND 2-STORY NEOCLASSICAL ANNO 1800 HOSPITAL HALL (CENTER-NORTH)
        // =====================================================================
        val hCz = -6.8f
        val hy = mb.gy(0f, hCz)
        val halfW = 10.6f; val halfD = 5.0f
        mb.addShadowBlob(0f, hCz, halfW + 2.6f, halfD + 2.4f)

        // Rusticated sandstone plinth & grand entrance stone steps
        mb.addBox(MatId.STONE_LIGHT, -halfW - 0.45f, hy - 0.6f, hCz - halfD - 0.45f, halfW + 0.45f, hy + 0.95f, hCz + halfD + 0.45f, 0.90f, 0.88f, 0.83f)
        for (st in 0..2) {
            val sy = hy + st * 0.30f
            val szF = hCz + halfD + 2.55f - st * 0.42f
            mb.addBox(MatId.STONE_LIGHT, -3.6f, sy - 0.15f, hCz + halfD + 0.35f, 3.6f, sy + 0.32f, szF, 0.96f, 0.94f, 0.90f)
        }

        // Main 2-story clean cream-white stucco hospital body
        val wallTop = hy + 7.60f
        mb.addBox(MatId.WALL_CREAM, -halfW, hy + 0.95f, hCz - halfD, halfW, wallTop, hCz + halfD, 0.99f, 0.97f, 0.94f)
        // Mid-floor sandstone belt course & grand upper cornice
        mb.addBox(MatId.STONE_LIGHT, -halfW - 0.18f, hy + 4.15f, hCz - halfD - 0.18f, halfW + 0.18f, hy + 4.48f, hCz + halfD + 0.18f, 0.95f, 0.93f, 0.88f)
        mb.addBox(MatId.STONE_LIGHT, -halfW - 0.32f, wallTop - 0.25f, hCz - halfD - 0.32f, halfW + 0.32f, wallTop + 0.28f, hCz + halfD + 0.32f, 0.97f, 0.95f, 0.90f)

        // Projecting classical stone pilasters & tall sunlit hospital ward windows (2 floors, front & back)
        val winXs = floatArrayOf(-8.6f, -6.1f, -3.8f, 3.8f, 6.1f, 8.6f)
        for (wx in winXs) {
            for (floorIdx in 0..1) {
                val wy0 = if (floorIdx == 0) hy + 1.55f else hy + 4.92f
                val wy1 = wy0 + 2.05f
                for (zFace in floatArrayOf(hCz + halfD, hCz - halfD)) {
                    val dir = if (zFace > hCz) 1f else -1f
                    // Warm sunlit glass pane + stone sill & header
                    mb.addBox(MatId.CANVAS_COLOR, wx - 0.62f, wy0, zFace + dir * 0.02f, wx + 0.62f, wy1, zFace + dir * 0.14f, 0.86f, 0.94f, 0.96f)
                    mb.addBox(MatId.STONE_LIGHT, wx - 0.78f, wy0 - 0.16f, zFace, wx + 0.78f, wy0 + 0.02f, zFace + dir * 0.22f, 0.95f, 0.94f, 0.90f)
                    mb.addBox(MatId.STONE_LIGHT, wx - 0.76f, wy1, zFace, wx + 0.76f, wy1 + 0.18f, zFace + dir * 0.20f, 0.95f, 0.94f, 0.90f)
                    // Crisp teal-verdigris hospital shutters flanking each window
                    mb.addBox(MatId.ROOF_COPPER, wx - 0.98f, wy0, zFace + dir * 0.02f, wx - 0.64f, wy1, zFace + dir * 0.14f, 0.34f, 0.62f, 0.56f)
                    mb.addBox(MatId.ROOF_COPPER, wx + 0.64f, wy0, zFace + dir * 0.02f, wx + 0.98f, wy1, zFace + dir * 0.14f, 0.34f, 0.62f, 0.56f)
                }
            }
        }
        // Central grand oak double hospital entrance door with arched glass transom
        mb.addBox(MatId.TIMBER_DARK, -1.55f, hy + 0.95f, hCz + halfD, 1.55f, hy + 3.65f, hCz + halfD + 0.18f, 0.60f, 0.44f, 0.30f)
        mb.addBox(MatId.CANVAS_COLOR, -1.35f, hy + 3.68f, hCz + halfD, 1.35f, hy + 4.10f, hCz + halfD + 0.16f, 0.96f, 0.90f, 0.64f)

        // Projecting 4-Column Neoclassical Entrance Portico + Triangular Pediment with Bold Red Cross!
        val portZ = hCz + halfD + 1.85f
        for (px in floatArrayOf(-3.1f, -1.35f, 1.35f, 3.1f)) {
            mb.addBox(MatId.STONE_LIGHT, px - 0.36f, hy + 0.92f, portZ - 0.36f, px + 0.36f, hy + 1.32f, portZ + 0.36f, 0.96f, 0.95f, 0.91f)
            mb.addCylinder(MatId.STONE_LIGHT, px, hy + 1.30f, portZ, 0.27f, 0.23f, 6.05f, 10, 0.98f, 0.97f, 0.93f)
            mb.addBox(MatId.STONE_LIGHT, px - 0.36f, hy + 7.28f, portZ - 0.36f, px + 0.36f, hy + 7.62f, portZ + 0.36f, 0.96f, 0.95f, 0.91f)
        }
        // Portico entablature & triangular classical pediment
        mb.addBox(MatId.STONE_LIGHT, -3.75f, hy + 7.55f, hCz + halfD - 0.15f, 3.75f, hy + 8.15f, portZ + 0.55f, 0.96f, 0.95f, 0.91f)
        val pedPeakY = hy + 10.35f
        // Front & back triangles + sloping pediment copper roof
        mb.addTri(MatId.WALL_CREAM, -3.70f, hy + 8.15f, portZ + 0.48f, 3.70f, hy + 8.15f, portZ + 0.48f, 0f, pedPeakY, portZ + 0.48f, 0f, 0f, 2f, 0f, 1f, 1f, 0.99f, 0.98f, 0.95f)
        mb.addQuad(MatId.ROOF_COPPER, -3.95f, hy + 8.05f, portZ + 0.62f, 0f, pedPeakY + 0.16f, portZ + 0.62f, 0f, pedPeakY + 0.16f, hCz + halfD - 0.3f, -3.95f, hy + 8.05f, hCz + halfD - 0.3f, 0f, 0f, 2f, 2f, 0.40f, 0.72f, 0.64f)
        mb.addQuad(MatId.ROOF_COPPER, 0f, pedPeakY + 0.16f, portZ + 0.62f, 3.95f, hy + 8.05f, portZ + 0.62f, 3.95f, hy + 8.05f, hCz + halfD - 0.3f, 0f, pedPeakY + 0.16f, hCz + halfD - 0.3f, 0f, 0f, 2f, 2f, 0.36f, 0.68f, 0.60f)
        // Iconic bold raised crimson Red Cross emblem right in the center of the pediment!
        mb.addRedCrossEmblem(0f, hy + 9.05f, portZ + 0.52f, 1.48f, 0.22f, faceAxisZ = true)
        // Secondary Red Cross on the upper balcony/north wall too so visible from any angle
        mb.addRedCrossEmblem(0f, hy + 6.15f, hCz - halfD - 0.08f, 1.40f, 0.20f, faceAxisZ = true)

        // Steep Verdigris Copper Hipped Mansard Roof + Gilded Roof Dormers
        val roofPeak = wallTop + 3.65f
        mb.addHippedMansardRoof(MatId.ROOF_COPPER, -halfW - 0.55f, halfW + 0.55f, hCz - halfD - 0.55f, hCz + halfD + 0.55f, wallTop + 0.18f, roofPeak, 2.5f, 2.1f, 0.42f, 0.74f, 0.66f)
        // Ornate gold roof cresting trim
        mb.addBox(MatId.CANVAS_COLOR, -halfW + 1.95f, roofPeak - 0.04f, hCz - halfD + 1.55f, halfW - 1.95f, roofPeak + 0.24f, hCz + halfD - 1.55f, 0.88f, 0.74f, 0.36f, custom = CustomWorldMat.PALACE_GOLD)
        // 4 Charming Mansard Dormer Windows on the front roof slope
        for (dx in floatArrayOf(-7.2f, -4.4f, 4.4f, 7.2f)) {
            val dZ = hCz + halfD - 0.45f
            mb.addBox(MatId.WALL_CREAM, dx - 0.68f, wallTop + 0.35f, dZ - 1.15f, dx + 0.68f, wallTop + 2.05f, dZ + 0.28f, 0.98f, 0.96f, 0.92f)
            mb.addBox(MatId.CANVAS_COLOR, dx - 0.42f, wallTop + 0.65f, dZ + 0.24f, dx + 0.42f, wallTop + 1.75f, dZ + 0.36f, 0.92f, 0.96f, 0.98f)
            mb.addHippedMansardRoof(MatId.ROOF_COPPER, dx - 0.82f, dx + 0.82f, dZ - 1.25f, dZ + 0.45f, wallTop + 2.05f, wallTop + 2.75f, 0.55f, 0.55f, 0.38f, 0.70f, 0.62f)
        }

        // Central Octagonal Glass-and-Copper Cupola Lantern Bell-Tower (Landmark silhouette!)
        val cupBaseY = roofPeak + 0.15f
        mb.addCylinder(MatId.STONE_LIGHT, 0f, cupBaseY, hCz, 2.35f, 2.25f, 1.05f, 8, 0.97f, 0.95f, 0.90f)
        // Glowing glass lantern drum ringed by 8 white classical columns
        mb.addCylinder(MatId.CANVAS_COLOR, 0f, cupBaseY + 1.05f, hCz, 1.55f, 1.55f, 2.20f, 8, 0.98f, 0.94f, 0.78f)
        for (k in 0 until 8) {
            val a = k.toFloat() / 8f * TWO_PI
            mb.addCylinder(MatId.STONE_LIGHT, cos(a) * 1.92f, cupBaseY + 1.05f, hCz + sin(a) * 1.92f, 0.14f, 0.13f, 2.25f, 6, 0.98f, 0.96f, 0.92f)
        }
        // Verdigris Copper Onion Dome + Gilded Finial Cross at the very pinnacle!
        mb.addCylinder(MatId.STONE_LIGHT, 0f, cupBaseY + 3.25f, hCz, 2.15f, 2.05f, 0.34f, 8, 0.96f, 0.94f, 0.90f)
        mb.addSphere(MatId.ROOF_COPPER, 0f, cupBaseY + 3.65f, hCz, 1.95f, 1.85f, 1.95f, 5, 10, 0.36f, 0.72f, 0.64f)
        mb.addCylinder(MatId.CANVAS_COLOR, 0f, cupBaseY + 5.35f, hCz, 0.18f, 0.06f, 1.15f, 6, 0.94f, 0.78f, 0.32f, custom = CustomWorldMat.PALACE_GOLD)
        // Golden Hospital Cross atop the cupola spire!
        mb.addBox(MatId.CANVAS_COLOR, -0.09f, cupBaseY + 6.35f, hCz - 0.09f, 0.09f, cupBaseY + 7.65f, hCz + 0.09f, 0.96f, 0.80f, 0.30f, custom = CustomWorldMat.PALACE_GOLD)
        mb.addBox(MatId.CANVAS_COLOR, -0.52f, cupBaseY + 6.95f, hCz - 0.09f, 0.52f, cupBaseY + 7.15f, hCz + 0.09f, 0.96f, 0.80f, 0.30f, custom = CustomWorldMat.PALACE_GOLD)

        // Flanking East & West Sunlit Convalescent Verandas (attached to Hospital side walls)
        for (side in floatArrayOf(-1f, 1f)) {
            val vx0 = if (side < 0f) -halfW - 3.6f else halfW
            val vx1 = if (side < 0f) -halfW else halfW + 3.6f
            val vy = mb.gy((vx0 + vx1) * 0.5f, hCz)
            mb.addBox(MatId.STONE_LIGHT, vx0, vy - 0.3f, hCz - 3.4f, vx1, vy + 0.55f, hCz + 3.4f, 0.93f, 0.91f, 0.86f)
            val colX = if (side < 0f) vx0 + 0.32f else vx1 - 0.32f
            for (cz in floatArrayOf(hCz - 3.0f, hCz - 1.0f, hCz + 1.0f, hCz + 3.0f)) {
                mb.addCylinder(MatId.STONE_LIGHT, colX, vy + 0.55f, cz, 0.16f, 0.14f, 3.25f, 8, 0.97f, 0.96f, 0.92f)
            }
            // Sloped copper veranda awning
            mb.addQuad(
                MatId.ROOF_COPPER,
                vx0, vy + (if (side < 0f) 3.72f else 4.35f), hCz + 3.55f,
                vx1, vy + (if (side < 0f) 4.35f else 3.72f), hCz + 3.55f,
                vx1, vy + (if (side < 0f) 4.35f else 3.72f), hCz - 3.55f,
                vx0, vy + (if (side < 0f) 3.72f else 4.35f), hCz - 3.55f,
                0f, 0f, 2f, 2f, 0.40f, 0.72f, 0.64f
            )
            // Wooden recovery bench inside each veranda
            val bx = (vx0 + vx1) * 0.5f
            mb.addBox(MatId.TIMBER_BARN, bx - 0.42f, vy + 0.98f, hCz - 1.55f, bx + 0.42f, vy + 1.12f, hCz + 1.55f, 0.84f, 0.70f, 0.52f)
        }

        // =====================================================================
        // 3. WEST APOTHECARY HERB GARDEN, HEALING FOUNTAIN & GLASS GREENHOUSE
        // =====================================================================
        val fgX = -10.8f; val fgZ = 9.8f
        val fgY = mb.gy(fgX, fgZ)
        // Octagonal Stone Healing Fountain with Shimmering Animated Water!
        mb.addShadowBlob(fgX, fgZ, 2.8f, 2.8f)
        mb.addCylinder(MatId.STONE_LIGHT, fgX, fgY - 0.15f, fgZ, 2.25f, 2.20f, 0.72f, 8, 0.95f, 0.94f, 0.90f)
        mb.addWaterCircle(fgX, fgZ, 1.92f, fgY + 0.62f, 10)
        mb.addCylinder(MatId.STONE_LIGHT, fgX, fgY + 0.45f, fgZ, 0.42f, 0.28f, 1.65f, 8, 0.96f, 0.95f, 0.92f)
        mb.addCylinder(MatId.STONE_LIGHT, fgX, fgY + 1.95f, fgZ, 0.35f, 0.92f, 0.30f, 8, 0.98f, 0.97f, 0.94f)
        mb.addWaterCircle(fgX, fgZ, 0.76f, fgY + 2.22f, 8)
        mb.addSphere(MatId.CANVAS_COLOR, fgX, fgY + 2.55f, fgZ, 0.24f, 0.32f, 0.24f, 4, 6, 0.76f, 0.92f, 0.98f)

        // 4 Symmetrical Raised Medicinal Herb Planter Beds around the Fountain
        val herbBeds = arrayOf(
            floatArrayOf(-14.6f, 6.8f, 0.56f, 0.38f, 0.80f), // Lavender
            floatArrayOf(-7.0f, 6.8f, 0.94f, 0.82f, 0.30f),  // Chamomile gold
            floatArrayOf(-14.6f, 12.8f, 0.34f, 0.66f, 0.38f), // Rosemary & Sage
            floatArrayOf(-7.0f, 12.8f, 0.86f, 0.26f, 0.24f)  // Crimson Medicinal Poppies
        )
        for (hb in herbBeds) {
            val hx = hb[0]; val hz = hb[1]
            val by = mb.gy(hx, hz)
            mb.addBox(MatId.STONE_LIGHT, hx - 2.35f, by - 0.15f, hz - 1.35f, hx + 2.35f, by + 0.48f, hz + 1.35f, 0.92f, 0.90f, 0.85f)
            mb.addBox(MatId.CROP_SOIL, hx - 2.12f, by + 0.36f, hz - 1.12f, hx + 2.12f, by + 0.52f, hz + 1.12f, 0.70f, 0.56f, 0.44f)
            // Dense rows of lush leafy herbs & blossoms
            for (r in 0..2) {
                for (c in 0..4) {
                    val px = hx - 1.65f + c * 0.82f
                    val pz = hz - 0.72f + r * 0.72f
                    mb.addSphere(MatId.FOLIAGE, px, by + 0.68f, pz, 0.34f, 0.26f, 0.34f, 3, 6, 0.36f, 0.68f, 0.34f)
                    mb.addSphere(MatId.CANVAS_COLOR, px + 0.06f, by + 0.88f, pz - 0.04f, 0.22f, 0.15f, 0.22f, 3, 5, hb[2], hb[3], hb[4])
                }
            }
        }

        // Glass-Roofed Apothecary Botanical Greenhouse Conservatory (West-North corner)
        val ghX = -14.8f; val ghZ = -0.2f
        val ghY = mb.gy(ghX, ghZ)
        mb.addShadowBlob(ghX, ghZ, 3.6f, 2.5f)
        mb.addBox(MatId.STONE_LIGHT, ghX - 2.8f, ghY - 0.25f, ghZ - 1.9f, ghX + 2.8f, ghY + 0.95f, ghZ + 1.9f, 0.94f, 0.92f, 0.88f)
        // Translucent pale-aqua glass conservatory walls & arched roof with iron ribs
        mb.addBox(MatId.CANVAS_COLOR, ghX - 2.68f, ghY + 0.95f, ghZ - 1.78f, ghX + 2.68f, ghY + 2.75f, ghZ + 1.78f, 0.76f, 0.92f, 0.94f)
        mb.addHippedMansardRoof(MatId.CANVAS_COLOR, ghX - 2.78f, ghX + 2.78f, ghZ - 1.88f, ghZ + 1.88f, ghY + 2.75f, ghY + 3.85f, 0.95f, 0.85f, 0.80f, 0.95f, 0.96f)
        for (rx in floatArrayOf(-2.72f, -1.36f, 0f, 1.36f, 2.72f)) {
            mb.addBox(MatId.CANVAS_COLOR, ghX + rx - 0.06f, ghY + 0.92f, ghZ - 1.84f, ghX + rx + 0.06f, ghY + 2.80f, ghZ + 1.84f, 0.22f, 0.34f, 0.32f)
        }

        // =====================================================================
        // 4. EAST TRIAGE PAVILION & HORSE-DRAWN RED-CROSS AMBULANCE CARRIAGE
        // =====================================================================
        val tpX = 11.4f; val tpZ = 10.6f
        val tpY = mb.gy(tpX, tpZ)
        mb.addShadowBlob(tpX, tpZ, 5.2f, 3.2f)
        // Open-sided timber & crisp white canvas medical triage pavilion
        mb.addBox(MatId.STONE_LIGHT, tpX - 4.6f, tpY - 0.25f, tpZ - 2.5f, tpX + 4.6f, tpY + 0.26f, tpZ + 2.5f, 0.93f, 0.91f, 0.87f)
        for (px in floatArrayOf(tpX - 4.3f, tpX, tpX + 4.3f)) {
            for (pz in floatArrayOf(tpZ - 2.2f, tpZ + 2.2f)) {
                mb.addCylinder(MatId.TIMBER_BARN, px, tpY + 0.24f, pz, 0.13f, 0.12f, 2.85f, 6, 0.88f, 0.78f, 0.64f)
            }
        }
        // Crisp white medical canvas canopy roof with crimson stripe trim
        mb.addHippedMansardRoof(MatId.CANVAS_COLOR, tpX - 4.85f, tpX + 4.85f, tpZ - 2.75f, tpZ + 2.75f, tpY + 3.05f, tpY + 4.25f, 1.35f, 1.25f, 0.96f, 0.95f, 0.92f)
        mb.addBox(MatId.CANVAS_COLOR, tpX - 4.88f, tpY + 2.86f, tpZ - 2.78f, tpX + 4.88f, tpY + 3.08f, tpZ + 2.78f, 0.84f, 0.16f, 0.16f)

        // 3 Crisp White-Linen Recovery Cots with Crimson Blankets & Pillows
        for (c in 0..2) {
            val bx = tpX - 2.8f + c * 2.8f
            mb.addBox(MatId.TIMBER_DARK, bx - 0.62f, tpY + 0.26f, tpZ - 1.15f, bx + 0.62f, tpY + 0.72f, tpZ + 1.15f, 0.64f, 0.48f, 0.34f)
            mb.addBox(MatId.CANVAS_COLOR, bx - 0.56f, tpY + 0.72f, tpZ - 1.08f, bx + 0.56f, tpY + 0.92f, tpZ + 1.08f, 0.96f, 0.96f, 0.94f)
            mb.addBox(MatId.CANVAS_COLOR, bx - 0.58f, tpY + 0.86f, tpZ - 0.15f, bx + 0.58f, tpY + 0.98f, tpZ + 1.02f, 0.78f, 0.24f, 0.24f)
            mb.addBox(MatId.CANVAS_COLOR, bx - 0.38f, tpY + 0.92f, tpZ - 0.96f, bx + 0.38f, tpY + 1.08f, tpZ - 0.50f, 0.98f, 0.98f, 0.96f)
        }
        // Apothecary Medicine Supply Rack & Colored Elixir Bottles beside pavilion
        val rX = 16.4f; val rZ = 8.4f
        val rY = mb.gy(rX, rZ)
        mb.addBox(MatId.TIMBER_BARN, rX - 0.55f, rY + 0.04f, rZ - 1.25f, rX + 0.55f, rY + 1.05f, rZ + 1.25f, 0.82f, 0.68f, 0.50f)
        val bottleCols = arrayOf(
            floatArrayOf(0.18f, 0.72f, 0.46f),
            floatArrayOf(0.88f, 0.58f, 0.16f),
            floatArrayOf(0.24f, 0.48f, 0.86f),
            floatArrayOf(0.86f, 0.20f, 0.24f)
        )
        for (bi in bottleCols.indices) {
            val bz = rZ - 0.78f + bi * 0.52f
            mb.addCylinder(MatId.CANVAS_COLOR, rX, rY + 1.05f, bz, 0.12f, 0.07f, 0.36f, 6, bottleCols[bi][0], bottleCols[bi][1], bottleCols[bi][2])
        }

        // Iconic Horse-Drawn White-Canvas Medical Ambulance Carriage (East Promenade)
        val ambX = 11.4f; val ambZ = 1.6f
        val ambY = mb.gy(ambX, ambZ)
        mb.addShadowBlob(ambX, ambZ, 2.8f, 2.2f)
        // 4 Wooden Spoked Wheels
        for (wx in floatArrayOf(ambX - 1.15f, ambX + 1.15f)) {
            mb.addSpokedWheel(wx, ambY + 0.62f, ambZ - 1.15f, 0.62f, 0.14f, 8)
            mb.addSpokedWheel(wx, ambY + 0.52f, ambZ + 1.35f, 0.52f, 0.14f, 8)
        }
        // Timber Chassis & Driver Bench
        mb.addBox(MatId.TIMBER_DARK, ambX - 1.02f, ambY + 0.78f, ambZ - 2.05f, ambX + 1.02f, ambY + 1.12f, ambZ + 1.95f, 0.56f, 0.40f, 0.28f)
        mb.addBox(MatId.TIMBER_BARN, ambX - 0.92f, ambY + 1.12f, ambZ + 1.25f, ambX + 0.92f, ambY + 1.68f, ambZ + 1.85f, 0.78f, 0.62f, 0.44f)
        // White-Canvas Medical Ambulance Box Body + Rounded Hoop Roof
        mb.addBox(MatId.CANVAS_COLOR, ambX - 0.98f, ambY + 1.12f, ambZ - 1.98f, ambX + 0.98f, ambY + 2.45f, ambZ + 1.12f, 0.96f, 0.95f, 0.92f)
        mb.addHippedMansardRoof(MatId.CANVAS_COLOR, ambX - 1.04f, ambX + 1.04f, ambZ - 2.04f, ambZ + 1.22f, ambY + 2.45f, ambY + 2.95f, 0.42f, 0.22f, 0.98f, 0.97f, 0.94f)
        // Bold Red Cross painted on both sides of the Ambulance Carriage!
        mb.addRedCrossEmblem(ambX + 0.98f, ambY + 1.82f, ambZ - 0.45f, 0.88f, 0.08f, faceAxisZ = false)
        mb.addRedCrossEmblem(ambX - 1.04f, ambY + 1.82f, ambZ - 0.45f, 0.88f, 0.08f, faceAxisZ = false)
        // Two Wooden Shafts extending forward + Brass Headlamps
        mb.addBeam(MatId.TIMBER_DARK, ambX - 0.62f, ambY + 0.96f, ambZ + 1.92f, ambX - 0.58f, ambY + 0.92f, ambZ + 3.45f, 0.06f, 0.05f, 5, 0.64f, 0.48f, 0.34f)
        mb.addBeam(MatId.TIMBER_DARK, ambX + 0.62f, ambY + 0.96f, ambZ + 1.92f, ambX + 0.58f, ambY + 0.92f, ambZ + 3.45f, 0.06f, 0.05f, 5, 0.64f, 0.48f, 0.34f)

        // Decorative Courtyard Cypress / Shade Trees flanking the corners for serene hospital park atmosphere
        val treeSpots = arrayOf(
            floatArrayOf(-16.2f, -12.6f, 1.08f),
            floatArrayOf(16.2f, -12.6f, 1.05f),
            floatArrayOf(-16.4f, 13.6f, 0.96f),
            floatArrayOf(16.4f, 13.6f, 0.98f)
        )
        for (ts in treeSpots) {
            val tx = ts[0]; val tz = ts[1]; val sc = ts[2]
            val ty = mb.gy(tx, tz)
            mb.addShadowBlob(tx, tz, 2.2f * sc, 2.2f * sc)
            mb.addCylinder(MatId.TREE_BARK, tx, ty - 0.1f, tz, 0.26f * sc, 0.18f * sc, 2.3f * sc, 7, 0.68f, 0.54f, 0.40f)
            mb.addSphere(MatId.TREE_LEAVES, tx, ty + 3.1f * sc, tz, 1.65f * sc, 1.95f * sc, 1.65f * sc, 5, 8, 0.40f, 0.72f, 0.36f)
            mb.addSphere(MatId.TREE_LEAVES, tx + 0.6f * sc, ty + 2.6f * sc, tz + 0.4f * sc, 1.15f * sc, 1.25f * sc, 1.15f * sc, 4, 7, 0.44f, 0.76f, 0.38f)
        }

        return mb.build()
    }

    // =========================================================================
    // LIVING ANIMATED PHYSICIANS & NURSES (1.74m Photorealistic Medical Staff)
    // =========================================================================

    private class DynPartBuf {
        var verts = FloatArray(1024 * VERTEX_FLOATS)
        var size = 0

        fun ensure(addFloats: Int) {
            if (size + addFloats > verts.size) {
                var next = verts.size * 2
                while (next < size + addFloats) next *= 2
                verts = verts.copyOf(next)
            }
        }

        fun tri(
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            x2: Float, y2: Float, z2: Float,
            bone: Int, r: Float, g: Float, b: Float
        ) {
            val ux = x1 - x0; val uy = y1 - y0; val uz = z1 - z0
            val vx = x2 - x0; val vy = y2 - y0; val vz = z2 - z0
            var nx = uy * vz - uz * vy; var ny = uz * vx - ux * vz; var nz = ux * vy - uy * vx
            val len = sqrt(nx * nx + ny * ny + nz * nz)
            if (len < 1e-6f) return
            nx /= len; ny /= len; nz /= len
            val lr = lin(r); val lg = lin(g); val lb = lin(b)
            val bv = 0.5f + bone * 10f
            ensure(33)
            fun push(px: Float, py: Float, pz: Float) {
                verts[size++] = px; verts[size++] = py; verts[size++] = pz
                verts[size++] = nx; verts[size++] = ny; verts[size++] = nz
                verts[size++] = 0.5f; verts[size++] = bv
                verts[size++] = lr; verts[size++] = lg; verts[size++] = lb
            }
            push(x0, y0, z0); push(x1, y1, z1); push(x2, y2, z2)
        }

        fun quad(
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            x2: Float, y2: Float, z2: Float,
            x3: Float, y3: Float, z3: Float,
            bone: Int, r: Float, g: Float, b: Float
        ) {
            tri(x0, y0, z0, x1, y1, z1, x2, y2, z2, bone, r, g, b)
            tri(x0, y0, z0, x2, y2, z2, x3, y3, z3, bone, r, g, b)
        }

        fun box(x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float, bone: Int, r: Float, g: Float, b: Float) {
            quad(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, bone, r, g, b)
            quad(x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, bone, r * 0.90f, g * 0.90f, b * 0.90f)
            quad(x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, bone, r * 0.95f, g * 0.95f, b * 0.95f)
            quad(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, bone, r * 0.88f, g * 0.88f, b * 0.88f)
            quad(x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, bone, r * 1.04f, g * 1.04f, b * 1.04f)
            quad(x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, bone, r * 0.76f, g * 0.76f, b * 0.76f)
        }

        fun loft(rings: Array<FloatArray>, segs: Int, bone: Int, r: Float, g: Float, b: Float) {
            for (ri in 0 until rings.size - 1) {
                val a = rings[ri]; val c = rings[ri + 1]
                val sh = 0.90f + 0.10f * (ri.toFloat() / max(1, rings.size - 1))
                for (s in 0 until segs) {
                    val t0 = s.toFloat() / segs * TWO_PI
                    val t1 = (s + 1).toFloat() / segs * TWO_PI
                    val c0 = cos(t0); val s0 = sin(t0)
                    val c1 = cos(t1); val s1 = sin(t1)
                    quad(
                        a[0] + c0 * a[3], a[1], a[2] + s0 * a[4],
                        a[0] + c1 * a[3], a[1], a[2] + s1 * a[4],
                        c[0] + c1 * c[3], c[1], c[2] + s1 * c[4],
                        c[0] + c0 * c[3], c[1], c[2] + s0 * c[4],
                        bone, r * sh, g * sh, b * sh
                    )
                }
            }
        }

        fun sphere(cx: Float, cy: Float, cz: Float, rx: Float, ry: Float, rz: Float, stacks: Int, slices: Int, bone: Int, r: Float, g: Float, b: Float) {
            for (st in 0 until stacks) {
                val p0 = -PI.toFloat() * 0.5f + PI.toFloat() * st / stacks
                val p1 = -PI.toFloat() * 0.5f + PI.toFloat() * (st + 1) / stacks
                val cp0 = cos(p0); val sp0 = sin(p0)
                val cp1 = cos(p1); val sp1 = sin(p1)
                val sh = 0.86f + 0.14f * (sp0 * 0.5f + 0.5f)
                for (sl in 0 until slices) {
                    val t0 = TWO_PI * sl / slices
                    val t1 = TWO_PI * (sl + 1) / slices
                    val ct0 = cos(t0); val st0 = sin(t0)
                    val ct1 = cos(t1); val st1 = sin(t1)
                    quad(
                        cx + rx * cp0 * ct0, cy + ry * sp0, cz + rz * cp0 * st0,
                        cx + rx * cp0 * ct1, cy + ry * sp0, cz + rz * cp0 * st1,
                        cx + rx * cp1 * ct1, cy + ry * sp1, cz + rz * cp1 * st1,
                        cx + rx * cp1 * ct0, cy + ry * sp1, cz + rz * cp1 * st0,
                        bone, r * sh, g * sh, b * sh
                    )
                }
            }
        }

        fun toArray(): FloatArray = verts.copyOf(size)
    }

    fun buildClinicStaffUnitMesh(): ClinicStaffUnitMesh {
        val body = DynPartBuf()
        val coat = DynPartBuf()
        val metal = DynPartBuf()

        val skinR = 0.90f; val skinG = 0.74f; val skinB = 0.60f
        val shoeR = 0.18f; val shoeG = 0.15f; val shoeB = 0.14f
        val trouserR = 0.22f; val trouserG = 0.24f; val trouserB = 0.28f
        val hairR = 0.28f; val hairG = 0.20f; val hairB = 0.14f

        // Bone 0: Polished Dark Shoes & Trousers
        for (side in floatArrayOf(1f, -1f)) {
            val lx = side * 0.102f
            body.sphere(lx, 0.044f, 0.044f, 0.056f, 0.044f, 0.112f, 4, 7, 0, shoeR, shoeG, shoeB)
            body.loft(
                arrayOf(
                    floatArrayOf(lx, 0.05f, 0f, 0.054f, 0.060f),
                    floatArrayOf(lx, 0.45f, 0f, 0.068f, 0.072f),
                    floatArrayOf(lx * 0.85f, 0.88f, 0f, 0.088f, 0.090f)
                ),
                8, 0, trouserR, trouserG, trouserB
            )
        }

        // Bone 1: Crisp White Physician Coat / Nurse Apron (coatVerts), Crimson Cross Chest Badge, Sculpted Head & Cap
        coat.loft(
            arrayOf(
                floatArrayOf(0f, 0.46f, 0f, 0.215f, 0.160f),
                floatArrayOf(0f, 0.82f, 0f, 0.182f, 0.132f),
                floatArrayOf(0f, 1.06f, 0.005f, 0.188f, 0.138f),
                floatArrayOf(0f, 1.26f, 0.012f, 0.214f, 0.146f),
                floatArrayOf(0f, 1.40f, 0.008f, 0.224f, 0.138f),
                floatArrayOf(0f, 1.45f, 0.002f, 0.136f, 0.104f)
            ),
            12, 1, 0.96f, 0.96f, 0.96f
        )
        // Crimson Red Cross chest emblem on medical coat
        body.box(-0.022f, 1.18f, 0.140f, 0.022f, 1.32f, 0.162f, 1, 0.88f, 0.14f, 0.15f)
        body.box(-0.070f, 1.228f, 0.140f, 0.070f, 1.272f, 0.162f, 1, 0.88f, 0.14f, 0.15f)

        // Neck, Sculpted Head, Eyes & Crisp White Medical Cap
        body.loft(
            arrayOf(
                floatArrayOf(0f, 1.43f, 0.006f, 0.056f, 0.058f),
                floatArrayOf(0f, 1.52f, 0.008f, 0.052f, 0.054f)
            ),
            8, 1, skinR * 0.95f, skinG * 0.94f, skinB * 0.92f
        )
        body.sphere(0f, 1.615f, 0.010f, 0.092f, 0.110f, 0.102f, 6, 10, 1, skinR, skinG, skinB)
        body.sphere(0f, 1.602f, 0.110f, 0.016f, 0.024f, 0.020f, 3, 5, 1, skinR, skinG * 0.96f, skinB * 0.94f)
        body.sphere(0f, 1.645f, -0.025f, 0.095f, 0.088f, 0.092f, 4, 8, 1, hairR, hairG, hairB)
        for (es in floatArrayOf(1f, -1f)) {
            body.sphere(es * 0.034f, 1.625f, 0.092f, 0.015f, 0.011f, 0.009f, 3, 5, 1, 0.96f, 0.96f, 0.95f)
            metal.sphere(es * 0.034f, 1.625f, 0.098f, 0.008f, 0.008f, 0.006f, 3, 5, 1, 0.12f, 0.10f, 0.10f)
        }
        // White medical cap with tiny red cross front band
        body.box(-0.085f, 1.705f, -0.065f, 0.085f, 1.785f, 0.085f, 1, 0.97f, 0.97f, 0.96f)
        body.box(-0.026f, 1.725f, 0.082f, 0.026f, 1.768f, 0.094f, 1, 0.86f, 0.14f, 0.15f)

        // Bone 2 (Left Arm) & Bone 3 (Right Arm holding Leather Medical Satchel!)
        for (idx in 0 until 2) {
            val isLeft = (idx == 0)
            val bone = if (isLeft) 2 else 3
            val ax = if (isLeft) 0.218f else -0.218f
            coat.sphere(ax, 1.365f, 0.005f, 0.064f, 0.064f, 0.064f, 4, 7, bone, 0.96f, 0.96f, 0.96f)
            coat.loft(
                arrayOf(
                    floatArrayOf(ax, 1.35f, 0.005f, 0.060f, 0.062f),
                    floatArrayOf(ax * 1.05f, 1.00f, 0.030f, 0.048f, 0.050f)
                ),
                8, bone, 0.95f, 0.95f, 0.95f
            )
            body.sphere(ax * 1.07f, 0.90f, 0.046f, 0.036f, 0.052f, 0.042f, 4, 6, bone, skinR, skinG, skinB)
        }
        // Leather Doctor's Satchel with Brass Clasp in Right Hand (Bone 3)
        val bx = -0.238f; val by = 0.72f; val bz = 0.06f
        body.box(bx - 0.06f, by - 0.14f, bz - 0.14f, bx + 0.06f, by + 0.10f, bz + 0.16f, 3, 0.34f, 0.20f, 0.12f)
        metal.box(bx - 0.025f, by + 0.04f, bz + 0.14f, bx + 0.025f, by + 0.10f, bz + 0.18f, 3, 0.92f, 0.78f, 0.32f)

        return ClinicStaffUnitMesh(body.toArray(), coat.toArray(), metal.toArray())
    }

    fun buildClinicStaffActors(): List<ClinicStaffActor> = listOf(
        // 2 Triage Physicians tending the East Triage Pavilion & Ambulance
        ClinicStaffActor(ClinicStaffRole.TRIAGE_DOCTOR, 8.6f, 8.0f, 0.15f, 0.98f, 0.98f, 0.96f, 0.2f, 0),
        ClinicStaffActor(ClinicStaffRole.TRIAGE_DOCTOR, 14.2f, 8.0f, -0.20f, 0.92f, 0.96f, 0.98f, 2.1f, 0),
        // 2 Herbalist Nurses tending the West Medicinal Herb Garden & Fountain
        ClinicStaffActor(ClinicStaffRole.HERBALIST_NURSE, -11.0f, 6.2f, 0.0f, 0.94f, 0.98f, 0.96f, 0.9f, 0),
        ClinicStaffActor(ClinicStaffRole.HERBALIST_NURSE, -14.2f, 9.8f, (PI * 0.5).toFloat(), 0.86f, 0.94f, 0.96f, 2.8f, 0),
        // 2 Walking Clinic Physicians patrolling between Main Hospital Portico, Herb Garden & Ambulance
        ClinicStaffActor(ClinicStaffRole.PATROL_PHYSICIAN, 0f, 4.2f, 0f, 0.98f, 0.97f, 0.95f, 0.0f, 0),
        ClinicStaffActor(ClinicStaffRole.PATROL_PHYSICIAN, -4.5f, 4.2f, 0f, 0.88f, 0.94f, 0.97f, 3.1f, 1)
    )
}
