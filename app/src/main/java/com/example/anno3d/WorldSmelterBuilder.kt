package com.example.anno3d

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class WorldSmelterData(
    val matChunks: List<WorldMatChunk>,
    val shadowVerts: FloatArray,
    val waterVerts: FloatArray
)

data class SmelterWorkerUnitMesh(
    val bodyVerts: FloatArray,
    val coatVerts: FloatArray,
    val metalVerts: FloatArray
)

enum class SmelterWorkerRole {
    FURNACE_STOKER,
    INGOT_FORGER,
    YARD_HAULER
}

data class SmelterWorkerActor(
    val role: SmelterWorkerRole,
    val homeLx: Float,
    val homeLz: Float,
    val faceYaw: Float,
    val shirtR: Float,
    val shirtG: Float,
    val shirtB: Float,
    val phaseOffset: Float,
    val loopIndex: Int
)

/**
 * Ultra-Detailed Anno 1800 Industrial Blast-Furnace Smelter & Iron Foundry ("아노 제련소")
 * Located at (SMELTER_X = -152, SMELTER_Z = -48) in the NW Industrial Quarter,
 * strictly outside the locked ±72 x ±62 village, connected to the West Highway & Siege Workshop.
 *
 * Features:
 * - 41m x 33m dark basalt-slag industrial yard with stone retaining walls, wrought-iron fencing,
 *   South Ore Haulage Gate Arch & East Ingot Supply Gate
 * - Monumental 2-story Red-Brick Foundry Hall with molten-orange factory arched windows, steel tie-rods,
 *   raised glowing monitor clerestory roof vent, and Twin Towering Tapered Brick Smokestacks (17.5m & 15.4m)
 *   emitting live volumetric wind-drifting foundry smoke puffs
 * - Towering 9.6m Iron-Banded Blast Furnace Stack with roaring molten tapping arch, sloped glowing
 *   molten-iron runner channel pouring into a sand-bed grid of 12 glowing orange-hot pig-iron ingot molds,
 *   plus giant twin oak-and-leather blast bellows
 * - Elevated Timber-Trestle Narrow-Gauge Iron Ore Minecart Railway with 2 ore/coal minecarts climbing from
 *   the West Hematite Ore, Coal & Limestone Flux Bunkers right to the furnace charging gallery
 * - Open-Air Casting & Quenching Bay: Swivel Crucible Jib Crane holding a glowing molten ladle over a sand
 *   casting pit, animated shimmering Stone Quenching Trough (waterVerts), 2 steel-capped forging anvils,
 *   stacked gleaming finished steel ingot pyramids, and a 4-wheeled Heavy Ingot Transport Dray Wagon
 * - 8 Animated Photorealistic 1.76m Foundry Ironworkers (Furnace Stokers, Ingot Forgers, and Yard Haulers)
 */
object WorldSmelterBuilder {

    private const val VERTEX_FLOATS = 11
    private const val TWO_PI = (PI * 2.0).toFloat()
    private const val MAX_VERTS_PER_CHUNK = 24000

    private fun lin(c: Float): Float = c.coerceIn(0f, 1f).pow(2.2f)

    internal fun renderedTerrainY(px: Float, pz: Float): Float =
        WorldMilitaryBarracksBuilder.renderedTerrainY(px, pz)

    private class SmelterMeshBuilder(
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

        private val buckets = ArrayList<Bucket>(20)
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
            custom: CustomWorldMat = CustomWorldMat.NONE,
            doubleSided: Boolean = false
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
            val bk = bucket(mat, custom, if (doubleSided) 8 else 4)
            val i0 = bk.pushVert(ox + x0, y0, oz + z0, nx, ny, nz, u0, v0, lr, lg, lb)
            val i1 = bk.pushVert(ox + x1, y1, oz + z1, nx, ny, nz, u1, v0, lr, lg, lb)
            val i2 = bk.pushVert(ox + x2, y2, oz + z2, nx, ny, nz, u1, v1, lr, lg, lb)
            val i3 = bk.pushVert(ox + x3, y3, oz + z3, nx, ny, nz, u0, v1, lr, lg, lb)
            bk.pushTri(i0, i1, i2); bk.pushTri(i0, i2, i3)
            if (doubleSided) {
                val j0 = bk.pushVert(ox + x0, y0, oz + z0, -nx, -ny, -nz, u0, v0, lr * 0.88f, lg * 0.88f, lb * 0.88f)
                val j1 = bk.pushVert(ox + x1, y1, oz + z1, -nx, -ny, -nz, u1, v0, lr * 0.88f, lg * 0.88f, lb * 0.88f)
                val j2 = bk.pushVert(ox + x2, y2, oz + z2, -nx, -ny, -nz, u1, v1, lr * 0.88f, lg * 0.88f, lb * 0.88f)
                val j3 = bk.pushVert(ox + x3, y3, oz + z3, -nx, -ny, -nz, u0, v1, lr * 0.88f, lg * 0.88f, lb * 0.88f)
                bk.pushTri(j0, j2, j1); bk.pushTri(j0, j3, j2)
            }
        }

        fun addBox(
            mat: MatId,
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            r: Float = 1f, g: Float = 1f, b: Float = 1f,
            uvScale: Float = 0.5f,
            custom: CustomWorldMat = CustomWorldMat.NONE,
            skipBottom: Boolean = true
        ) {
            val w = abs(x1 - x0); val h = abs(y1 - y0); val d = abs(z1 - z0)
            addQuad(mat, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 0f, 0f, w * uvScale, h * uvScale, r, g, b, custom)
            addQuad(mat, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 0f, 0f, w * uvScale, h * uvScale, r * 0.92f, g * 0.92f, b * 0.92f, custom)
            addQuad(mat, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, 0f, 0f, d * uvScale, h * uvScale, r * 0.95f, g * 0.95f, b * 0.95f, custom)
            addQuad(mat, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, 0f, 0f, d * uvScale, h * uvScale, r * 0.90f, g * 0.90f, b * 0.90f, custom)
            addQuad(mat, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, 0f, 0f, w * uvScale, d * uvScale, r * 1.04f, g * 1.04f, b * 1.04f, custom)
            if (!skipBottom) {
                addQuad(mat, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, 0f, 0f, w * uvScale, d * uvScale, r * 0.72f, g * 0.72f, b * 0.72f, custom)
            }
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
            custom: CustomWorldMat = CustomWorldMat.NONE,
            capEnds: Boolean = false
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
                    0f, 0f, 1f, len * 0.5f,
                    r, g, b, custom
                )
                if (capEnds) {
                    addTri(mat, x1, y1, z1, x1 + nx0 * rad1, y1 + ny0 * rad1, z1 + nz0 * rad1, x1 + nx1 * rad1, y1 + ny1 * rad1, z1 + nz1 * rad1, 0.5f, 0.5f, 1f, 0.5f, 0.5f, 1f, r * 1.04f, g * 1.04f, b * 1.04f, custom)
                    addTri(mat, x0, y0, z0, x0 + nx1 * rad0, y0 + ny1 * rad0, z0 + nz1 * rad0, x0 + nx0 * rad0, y0 + ny0 * rad0, z0 + nz0 * rad0, 0.5f, 0.5f, 1f, 0.5f, 0.5f, 1f, r * 0.85f, g * 0.85f, b * 0.85f, custom)
                }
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
                for (sl in 0 until slices) {
                    val t0 = TWO_PI * sl / slices
                    val t1 = TWO_PI * (sl + 1) / slices
                    val ct0 = cos(t0); val st0 = sin(t0)
                    val ct1 = cos(t1); val st1 = sin(t1)
                    val sh = 0.84f + 0.16f * (sp0 * 0.5f + 0.5f)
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

        fun addWaterRect(x0: Float, z0: Float, x1: Float, z1: Float, wy: Float) {
            val need = waterSize + 30
            if (need > waterArr.size) waterArr = waterArr.copyOf(max(waterArr.size * 2, need))
            fun push(px: Float, pz: Float, u: Float, v: Float) {
                waterArr[waterSize++] = ox + px
                waterArr[waterSize++] = wy
                waterArr[waterSize++] = oz + pz
                waterArr[waterSize++] = u
                waterArr[waterSize++] = v
            }
            push(x0, z1, 0f, 1f); push(x1, z1, 1f, 1f); push(x1, z0, 1f, 0f)
            push(x0, z1, 0f, 1f); push(x1, z0, 1f, 0f); push(x0, z0, 0f, 0f)
        }

        fun addShadowBlob(lx: Float, lz: Float, rx: Float, rz: Float) {
            val segs = 10
            val need = shadowSize + segs * 9
            if (need > shadowArr.size) shadowArr = shadowArr.copyOf(max(shadowArr.size * 2, need))
            val cy = gy(lx, lz) + 0.048f
            for (i in 0 until segs) {
                val a0 = i.toFloat() / segs * TWO_PI
                val a1 = (i + 1).toFloat() / segs * TWO_PI
                val x0 = lx + cos(a0) * rx; val z0 = lz + sin(a0) * rz
                val x1 = lx + cos(a1) * rx; val z1 = lz + sin(a1) * rz
                shadowArr[shadowSize++] = ox + lx; shadowArr[shadowSize++] = cy; shadowArr[shadowSize++] = oz + lz
                shadowArr[shadowSize++] = ox + x1; shadowArr[shadowSize++] = gy(x1, z1) + 0.048f; shadowArr[shadowSize++] = oz + z1
                shadowArr[shadowSize++] = ox + x0; shadowArr[shadowSize++] = gy(x0, z0) + 0.048f; shadowArr[shadowSize++] = oz + z0
            }
        }

        fun addSpokedWheel(cx: Float, cy: Float, cz: Float, radius: Float, thickness: Float, spokes: Int = 8) {
            val innerR = radius * 0.84f
            val halfT = thickness * 0.5f
            addBeam(MatId.TIMBER_DARK, cx - halfT * 1.45f, cy, cz, cx + halfT * 1.45f, cy, cz, radius * 0.22f, radius * 0.22f, 8, 0.78f, 0.70f, 0.62f, capEnds = true)
            addBeam(MatId.CANVAS_COLOR, cx - halfT * 1.65f, cy, cz, cx + halfT * 1.65f, cy, cz, radius * 0.12f, radius * 0.12f, 6, 0.22f, 0.24f, 0.28f, capEnds = true)
            val rimSegs = 12
            for (i in 0 until rimSegs) {
                val a0 = i.toFloat() / rimSegs * TWO_PI
                val a1 = (i + 1).toFloat() / rimSegs * TWO_PI
                val y0 = cy + sin(a0) * radius; val z0 = cz + cos(a0) * radius
                val y1 = cy + sin(a1) * radius; val z1 = cz + cos(a1) * radius
                val iy0 = cy + sin(a0) * innerR; val iz0 = cz + cos(a0) * innerR
                val iy1 = cy + sin(a1) * innerR; val iz1 = cz + cos(a1) * innerR
                addQuad(MatId.CANVAS_COLOR, cx - halfT, y0, z0, cx + halfT, y0, z0, cx + halfT, y1, z1, cx - halfT, y1, z1, 0f, 0f, 1f, 1f, 0.20f, 0.22f, 0.26f)
                addQuad(MatId.TIMBER_BARN, cx + halfT, iy0, iz0, cx + halfT, y0, z0, cx + halfT, y1, z1, cx + halfT, iy1, iz1, 0f, 0f, 1f, 1f, 0.86f, 0.78f, 0.68f)
                addQuad(MatId.TIMBER_BARN, cx - halfT, y0, z0, cx - halfT, iy0, iz0, cx - halfT, iy1, iz1, cx - halfT, y1, z1, 0f, 0f, 1f, 1f, 0.78f, 0.70f, 0.62f)
            }
            for (s in 0 until spokes) {
                val ang = s.toFloat() / spokes * TWO_PI
                addBeam(MatId.TIMBER_BARN, cx, cy, cz, cx, cy + sin(ang) * innerR, cz + cos(ang) * innerR, radius * 0.065f, radius * 0.052f, 5, 0.86f, 0.78f, 0.68f)
            }
        }

        fun addIngotStack(cx: Float, cz: Float, rows: Int = 3, cols: Int = 4, r: Float = 0.56f, g: Float = 0.60f, b: Float = 0.66f) {
            val y0 = gy(cx, cz) + 0.06f
            // Heavy oak pallet base
            addBox(MatId.TIMBER_DARK, cx - 1.05f, y0, cz - 0.68f, cx + 1.05f, y0 + 0.14f, cz + 0.68f, 0.80f, 0.70f, 0.58f)
            // Pyramid of trapezoidal pig-iron / cast-steel ingots!
            for (layer in 0 until rows) {
                val count = max(1, cols - layer)
                val ly = y0 + 0.14f + layer * 0.20f
                val startX = cx - (count - 1) * 0.24f
                for (c in 0 until count) {
                    val ix = startX + c * 0.48f
                    addBox(MatId.CANVAS_COLOR, ix - 0.18f, ly, cz - 0.52f, ix + 0.18f, ly + 0.18f, cz + 0.52f, r, g, b)
                }
            }
        }

        fun addAnvilStation(cx: Float, cz: Float) {
            val y0 = gy(cx, cz) + 0.06f
            // Iron-banded oak anvil stump
            addCylinder(MatId.TIMBER_DARK, cx, y0, cz, 0.36f, 0.34f, 0.68f, 10, 0.78f, 0.68f, 0.56f)
            addCylinder(MatId.CANVAS_COLOR, cx, y0 + 0.54f, cz, 0.36f, 0.36f, 0.06f, 10, 0.22f, 0.24f, 0.28f, capTop = false)
            // Forged steel London-pattern anvil (base, waist, working face & tapered horn!)
            addBox(MatId.CANVAS_COLOR, cx - 0.26f, y0 + 0.68f, cz - 0.16f, cx + 0.26f, y0 + 0.78f, cz + 0.16f, 0.24f, 0.26f, 0.30f)
            addBox(MatId.CANVAS_COLOR, cx - 0.16f, y0 + 0.78f, cz - 0.11f, cx + 0.16f, y0 + 0.94f, cz + 0.11f, 0.22f, 0.24f, 0.28f)
            addBox(MatId.CANVAS_COLOR, cx - 0.32f, y0 + 0.94f, cz - 0.14f, cx + 0.28f, y0 + 1.08f, cz + 0.14f, 0.32f, 0.35f, 0.40f)
            addBeam(MatId.CANVAS_COLOR, cx + 0.26f, y0 + 1.01f, cz, cx + 0.58f, y0 + 1.02f, cz, 0.10f, 0.024f, 7, 0.34f, 0.37f, 0.42f, capEnds = true)
            // Glowing red-hot iron ingot resting on the anvil face!
            addBox(MatId.CANVAS_COLOR, cx - 0.18f, y0 + 1.08f, cz - 0.055f, cx + 0.18f, y0 + 1.15f, cz + 0.055f, 1.00f, 0.44f, 0.08f)
        }

        fun build(): WorldSmelterData {
            for (b in buckets) {
                if (b.idxCount > 0) finishedChunks.add(toChunk(b))
            }
            return WorldSmelterData(
                matChunks = finishedChunks,
                shadowVerts = shadowArr.copyOf(shadowSize),
                waterVerts = waterArr.copyOf(waterSize)
            )
        }
    }

    /** Exact world-space chimney & furnace crown coordinates for live volumetric rising foundry smoke! */
    fun buildSmelterSmokeOrigins(): List<SmokeOrigin> {
        val ox = WorldGeography.SMELTER_X
        val oz = WorldGeography.SMELTER_Z
        val ls = WorldGeography.OUTER_LANDMARK_SCALE
        val xEast = ox + 12.6f * ls; val zEast = oz - 11.4f * ls
        val xWest = ox - 11.2f * ls; val zWest = oz - 11.6f * ls
        val xBlast = ox - 4.2f * ls; val zBlast = oz - 2.8f * ls
        val yEast = renderedTerrainY(xEast, zEast) + 17.85f * ls
        val yWest = renderedTerrainY(xWest, zWest) + 15.75f * ls
        val yBlast = renderedTerrainY(xBlast, zBlast) + 10.10f * ls
        return listOf(
            SmokeOrigin(xEast, yEast, zEast),
            SmokeOrigin(xWest, yWest, zWest),
            SmokeOrigin(xBlast, yBlast, zBlast)
        )
    }

    fun buildSmelter(): WorldSmelterData {
        val m = SmelterMeshBuilder(WorldGeography.SMELTER_X, WorldGeography.SMELTER_Z)

        // 1. Dark Slag-Cobble Industrial Yard, Retaining Walls, Wrought-Iron Fencing & Gatehouse
        buildFoundryYardAndPerimeter(m)

        // 2. Monumental 2-Story Brick Foundry Hall + Twin Towering Tapered Smokestacks (17.5m & 15.4m)
        buildFoundryHallAndSmokestacks(m)

        // 3. Towering 9.6m Iron-Banded Blast Furnace, Molten Runner, Sand Pig-Iron Molds & Giant Bellows
        buildBlastFurnaceAndMoltenCastingBed(m)

        // 4. Elevated Timber-Trestle Ore Railway, Minecarts & West Hematite/Coal/Flux Bunkers
        buildOreBunkersAndMinecartTrestle(m)

        // 5. Open-Air Casting Bay: Swivel Crucible Crane, Quenching Trough (waterVerts), Anvils, Ingots & Dray Wagon
        buildCastingBayAndDispatchYard(m)

        return m.build()
    }

    private fun buildFoundryYardAndPerimeter(m: SmelterMeshBuilder) {
        // Compacted dark basalt-slag industrial floor across the 41m x 33m yard
        m.addTerrainPatch(MatId.DIRT_ROAD, CustomWorldMat.NONE, -21.2f, -17.2f, 21.2f, 17.2f, 12, 10, 0.036f, 0.28f, 0.56f, 0.52f, 0.48f)
        // Heavy dressed stone foundry floor slabs under the blast furnace & casting bay
        m.addTerrainPatch(MatId.STONE_LIGHT, CustomWorldMat.NONE, -11.2f, -15.5f, 15.5f, 7.6f, 12, 10, 0.056f, 0.34f, 0.68f, 0.66f, 0.64f)
        // Stone haulage drive from South Ore Gate (0, +16.4) & East Ingot Gate (+20.4, 0)
        m.addTerrainPatch(MatId.STONE_LIGHT, CustomWorldMat.NONE, -3.0f, 6.8f, 3.0f, 16.8f, 4, 6, 0.056f, 0.32f, 0.72f, 0.70f, 0.66f)
        m.addTerrainPatch(MatId.STONE_LIGHT, CustomWorldMat.NONE, 14.5f, -3.0f, 20.8f, 3.0f, 4, 4, 0.056f, 0.32f, 0.72f, 0.70f, 0.66f)

        // Brick-and-granite low perimeter foundry walls with iron fence rails
        fun yardWall(x0: Float, z0: Float, x1: Float, z1: Float) {
            val midY = m.gy((x0 + x1) * 0.5f, (z0 + z1) * 0.5f)
            m.addBox(MatId.STONE_LIGHT, x0, midY - 0.15f, z0, x1, midY + 0.48f, z1, 0.70f, 0.68f, 0.65f, 0.4f)
            m.addBox(MatId.WALL_BRICK, x0 + 0.04f, midY + 0.48f, z0 + 0.04f, x1 - 0.04f, midY + 1.12f, z1 - 0.04f, 0.74f, 0.62f, 0.54f, 0.4f)
            m.addBox(MatId.STONE_LIGHT, x0 - 0.04f, midY + 1.12f, z0 - 0.04f, x1 + 0.04f, midY + 1.24f, z1 + 0.04f, 0.78f, 0.76f, 0.72f, 0.4f)
            // Top wrought-iron security rail
            val isHoriz = abs(x1 - x0) > abs(z1 - z0)
            if (isHoriz) {
                val mz = (z0 + z1) * 0.5f
                m.addBeam(MatId.CANVAS_COLOR, x0, midY + 1.72f, mz, x1, midY + 1.72f, mz, 0.032f, 0.032f, 4, 0.18f, 0.20f, 0.23f)
            } else {
                val mx = (x0 + x1) * 0.5f
                m.addBeam(MatId.CANVAS_COLOR, mx, midY + 1.72f, z0, mx, midY + 1.72f, z1, 0.032f, 0.032f, 4, 0.18f, 0.20f, 0.23f)
            }
        }
        // North wall
        yardWall(-20.4f, -16.6f, 20.4f, -16.0f)
        // West wall
        yardWall(-20.6f, -16.2f, -20.0f, 16.2f)
        // South wall (broken cleanly for South Ore Haulage Gate at x: -3.2..+3.2)
        yardWall(-20.4f, 16.0f, -3.3f, 16.6f)
        yardWall(3.3f, 16.0f, 20.4f, 16.6f)
        // East wall (broken cleanly for East Ingot Delivery Gate at z: -3.0..+3.0)
        yardWall(20.0f, -16.2f, 20.6f, -3.1f)
        yardWall(20.0f, 3.1f, 20.6f, 16.2f)

        // Monumental South Foundry Iron-Girder Gatehouse Arch at (lx = 0, lz = +16.3)
        val gz = 16.3f
        val gy0 = m.gy(0f, gz)
        for (sign in floatArrayOf(-1f, 1f)) {
            val px = sign * 3.35f
            m.addBox(MatId.STONE_LIGHT, px - 0.62f, gy0 - 0.15f, gz - 0.62f, px + 0.62f, gy0 + 0.72f, gz + 0.62f, 0.72f, 0.70f, 0.66f)
            m.addBox(MatId.WALL_BRICK, px - 0.52f, gy0 + 0.72f, gz - 0.52f, px + 0.52f, gy0 + 4.05f, gz + 0.52f, 0.78f, 0.64f, 0.56f)
            m.addBox(MatId.STONE_LIGHT, px - 0.64f, gy0 + 4.05f, gz - 0.64f, px + 0.64f, gy0 + 4.35f, gz + 0.64f, 0.80f, 0.78f, 0.74f)
            // Warm glowing foundry gate lanterns
            m.addCylinder(MatId.CANVAS_COLOR, px, gy0 + 4.35f, gz, 0.18f, 0.22f, 0.42f, 6, 1.00f, 0.68f, 0.24f)
            m.addCylinder(MatId.CANVAS_COLOR, px, gy0 + 4.77f, gz, 0.26f, 0.04f, 0.24f, 6, 0.18f, 0.20f, 0.24f)
        }
        // Riveted steel truss gantry spanning the South Foundry Gate
        m.addBox(MatId.CANVAS_COLOR, -3.55f, gy0 + 4.10f, gz - 0.24f, 3.55f, gy0 + 4.46f, gz + 0.24f, 0.18f, 0.20f, 0.24f)
        m.addBox(MatId.CANVAS_COLOR, -3.20f, gy0 + 4.86f, gz - 0.18f, 3.20f, gy0 + 5.12f, gz + 0.18f, 0.18f, 0.20f, 0.24f)
        for (ti in -3..3) {
            val tx = ti * 0.96f
            m.addBeam(MatId.CANVAS_COLOR, tx, gy0 + 4.42f, gz, tx, gy0 + 4.92f, gz, 0.055f, 0.055f, 4, 0.22f, 0.24f, 0.28f)
        }
        // Gilded Anvil & Tongs Foundry Crest Signboard!
        m.addBox(MatId.CANVAS_COLOR, -1.65f, gy0 + 4.42f, gz - 0.26f, 1.65f, gy0 + 5.26f, gz + 0.26f, 0.20f, 0.22f, 0.26f)
        m.addBox(MatId.CANVAS_COLOR, -1.42f, gy0 + 4.58f, gz + 0.24f, 1.42f, gy0 + 5.10f, gz + 0.30f, 0.96f, 0.72f, 0.22f, 0.5f, CustomWorldMat.PALACE_GOLD)
        m.addBox(MatId.CANVAS_COLOR, -1.42f, gy0 + 4.58f, gz - 0.30f, 1.42f, gy0 + 5.10f, gz - 0.24f, 0.96f, 0.72f, 0.22f, 0.5f, CustomWorldMat.PALACE_GOLD)
    }

    private fun buildFoundryHallAndSmokestacks(m: SmelterMeshBuilder) {
        val x0 = -7.8f; val x1 = 10.6f
        val z0 = -14.8f; val z1 = -4.8f
        val zMid = (z0 + z1) * 0.5f
        val y0 = m.gy(1.4f, zMid)
        val yEave = y0 + 7.15f
        val yRidge = y0 + 10.25f

        m.addShadowBlob(1.4f, zMid + 0.8f, 10.8f, 6.2f)

        // Heavy granite foundation plinth + dark-soot Industrial Red-Brick Foundry Hall walls
        m.addBox(MatId.STONE_LIGHT, x0 - 0.22f, y0 - 0.25f, z0 - 0.22f, x1 + 0.22f, y0 + 1.05f, z1 + 0.22f, 0.68f, 0.66f, 0.62f, 0.4f)
        m.addBox(MatId.WALL_BRICK, x0, y0 + 1.05f, z0, x1, yEave, z1, 0.78f, 0.62f, 0.54f, 0.35f)

        // Vertical heavy brick pilasters + iron tie-rod anchor plates along front & back walls
        val pilasterXs = floatArrayOf(-7.6f, -3.2f, 1.2f, 5.6f, 10.4f)
        for (px in pilasterXs) {
            m.addBox(MatId.WALL_BRICK, px - 0.32f, y0 + 0.95f, z1 - 0.10f, px + 0.32f, yEave + 0.10f, z1 + 0.28f, 0.72f, 0.58f, 0.50f)
            m.addBox(MatId.WALL_BRICK, px - 0.32f, y0 + 0.95f, z0 - 0.28f, px + 0.32f, yEave + 0.10f, z0 + 0.10f, 0.70f, 0.56f, 0.48f)
            // Forged iron tie-rod star plate
            m.addBox(MatId.CANVAS_COLOR, px - 0.18f, y0 + 4.30f, z1 + 0.26f, px + 0.18f, y0 + 4.66f, z1 + 0.34f, 0.18f, 0.20f, 0.24f)
        }
        // Corbeled brick cornice along roofline
        m.addBox(MatId.STONE_LIGHT, x0 - 0.35f, yEave - 0.16f, z0 - 0.35f, x1 + 0.35f, yEave + 0.18f, z1 + 0.35f, 0.74f, 0.72f, 0.68f)

        // Tall Factory Multi-Pane Windows Glowing Molten Orange-Amber from the Hearths Inside!
        val winXs = floatArrayOf(-5.4f, -1.0f, 3.4f, 8.0f)
        for (wx in winXs) {
            for (tierY in floatArrayOf(y0 + 1.65f, y0 + 4.45f)) {
                val h = if (tierY < y0 + 3.0f) 2.25f else 2.05f
                // Skip lower front window directly behind blast furnace at wx = -5.4
                if (tierY < y0 + 3.0f && wx < -3.0f) continue
                // Front wall glowing factory window
                m.addBox(MatId.CANVAS_COLOR, wx - 1.15f, tierY, z1 - 0.05f, wx + 1.15f, tierY + h, z1 + 0.12f, 0.18f, 0.20f, 0.24f)
                m.addBox(MatId.CANVAS_COLOR, wx - 1.02f, tierY + 0.12f, z1 + 0.06f, wx + 1.02f, tierY + h - 0.12f, z1 + 0.16f, 1.00f, 0.58f, 0.16f)
                // Steel factory window mullions
                m.addBox(MatId.CANVAS_COLOR, wx - 0.04f, tierY + 0.10f, z1 + 0.14f, wx + 0.04f, tierY + h - 0.10f, z1 + 0.20f, 0.16f, 0.18f, 0.22f)
                m.addBox(MatId.CANVAS_COLOR, wx - 1.02f, tierY + h * 0.48f, z1 + 0.14f, wx + 1.02f, tierY + h * 0.54f, z1 + 0.20f, 0.16f, 0.18f, 0.22f)
            }
            // Rear wall factory window
            m.addBox(MatId.CANVAS_COLOR, wx - 0.95f, y0 + 3.85f, z0 - 0.14f, wx + 0.95f, y0 + 5.95f, z0 - 0.02f, 0.98f, 0.52f, 0.14f)
        }
        // Wide arched Foundry Carriage Bay Door on front-east (x: +2.0..+5.0) glowing fiercely inside!
        m.addBox(MatId.STONE_LIGHT, 1.85f, y0, z1 - 0.08f, 5.15f, y0 + 3.85f, z1 + 0.24f, 0.72f, 0.70f, 0.66f)
        m.addBox(MatId.CANVAS_COLOR, 2.25f, y0 + 0.04f, z1 + 0.02f, 4.75f, y0 + 3.45f, z1 + 0.22f, 0.96f, 0.44f, 0.10f)
        // Heavy sliding steel foundry door pushed half open
        m.addBox(MatId.CANVAS_COLOR, 4.35f, y0 + 0.06f, z1 + 0.24f, 6.25f, y0 + 3.55f, z1 + 0.38f, 0.22f, 0.24f, 0.28f)

        // Steep Charcoal-Slate Industrial Roof + Full-Length Raised Monitor Clerestory Vent glowing orange!
        val rx0 = x0 - 0.55f; val rx1 = x1 + 0.55f
        val rzF = z1 + 0.68f; val rzB = z0 - 0.68f
        m.addQuad(MatId.ROOF_SLATE, rx0, yEave + 0.10f, rzF, rx1, yEave + 0.10f, rzF, rx1, yRidge, zMid, rx0, yRidge, zMid, 0f, 0f, 8f, 3.2f, 0.62f, 0.66f, 0.72f)
        m.addQuad(MatId.ROOF_SLATE, rx1, yEave + 0.10f, rzB, rx0, yEave + 0.10f, rzB, rx0, yRidge, zMid, rx1, yRidge, zMid, 0f, 0f, 8f, 3.2f, 0.58f, 0.62f, 0.68f)
        // Brick gable triangles at east & west ends
        m.addTri(MatId.WALL_BRICK, x1, yEave, z1, x1, yEave, z0, x1, yRidge, zMid, 0f, 0f, 3f, 0f, 1.5f, 2f, 0.76f, 0.60f, 0.52f)
        m.addTri(MatId.WALL_BRICK, x0, yEave, z0, x0, yEave, z1, x0, yRidge, zMid, 0f, 0f, 3f, 0f, 1.5f, 2f, 0.72f, 0.58f, 0.50f)

        // Raised Clerestory Monitor Roof Vent straddling the main ridge (glowing warm furnace heat!)
        val mBase = yRidge - 0.35f
        val mTop = yRidge + 1.45f
        m.addBox(MatId.CANVAS_COLOR, x0 + 1.4f, mBase, zMid - 1.35f, x1 - 1.4f, mTop, zMid + 1.35f, 0.24f, 0.26f, 0.30f)
        // Glowing orange louvered heat vents along both monitor sides!
        m.addBox(MatId.CANVAS_COLOR, x0 + 1.8f, mBase + 0.35f, zMid + 1.32f, x1 - 1.8f, mTop - 0.22f, zMid + 1.42f, 1.00f, 0.52f, 0.12f)
        m.addBox(MatId.CANVAS_COLOR, x0 + 1.8f, mBase + 0.35f, zMid - 1.42f, x1 - 1.8f, mTop - 0.22f, zMid - 1.32f, 1.00f, 0.52f, 0.12f)
        m.addQuad(MatId.ROOF_SLATE, x0 + 1.1f, mTop, zMid + 1.65f, x1 - 1.1f, mTop, zMid + 1.65f, x1 - 1.1f, mTop + 0.92f, zMid, x0 + 1.1f, mTop + 0.92f, zMid, 0f, 0f, 6f, 1.2f, 0.58f, 0.62f, 0.68f)
        m.addQuad(MatId.ROOF_SLATE, x1 - 1.1f, mTop, zMid - 1.65f, x0 + 1.1f, mTop, zMid - 1.65f, x0 + 1.1f, mTop + 0.92f, zMid, x1 - 1.1f, mTop + 0.92f, zMid, 0f, 0f, 6f, 1.2f, 0.54f, 0.58f, 0.64f)

        // TWIN TOWERING TAPERED RED-BRICK INDUSTRIAL SMOKESTACKS (17.5m East & 15.4m West)!
        fun buildSmokestack(sx: Float, sz: Float, totalH: Float, baseR: Float, topR: Float) {
            val sy = m.gy(sx, sz)
            m.addShadowBlob(sx, sz, baseR + 1.2f, baseR + 1.2f)
            // Massive octagonal granite foundation pedestal
            m.addCylinder(MatId.STONE_LIGHT, sx, sy - 0.2f, sz, baseR * 1.18f, baseR * 1.08f, 2.75f, 8, 0.68f, 0.66f, 0.62f)
            m.addCylinder(MatId.STONE_LIGHT, sx, sy + 2.55f, sz, baseR * 1.14f, baseR * 1.00f, 0.35f, 8, 0.74f, 0.72f, 0.68f)
            // Tapered brick chimney shaft rising dramatically into the sky!
            val shaftH = totalH - 3.2f
            m.addCylinder(MatId.WALL_BRICK, sx, sy + 2.85f, sz, baseR * 0.96f, topR, shaftH, 10, 0.78f, 0.58f, 0.48f, capTop = false)
            // 5 riveted black wrought-iron reinforcement bands around the brick shaft
            for (bi in 1..5) {
                val frac = bi / 6.0f
                val by = sy + 2.85f + shaftH * frac
                val br = (baseR * 0.96f) * (1f - frac) + topR * frac + 0.055f
                m.addCylinder(MatId.CANVAS_COLOR, sx, by, sz, br, br, 0.18f, 10, 0.16f, 0.18f, 0.22f, capTop = false)
            }
            // Ornate corbeled soot-darkened brick crown + iron flue ring
            val crownY = sy + totalH - 0.35f
            m.addCylinder(MatId.WALL_BRICK, sx, crownY - 0.55f, sz, topR * 1.02f, topR * 1.32f, 0.55f, 10, 0.56f, 0.44f, 0.38f, capTop = true)
            m.addCylinder(MatId.CANVAS_COLOR, sx, crownY, sz, topR * 1.28f, topR * 1.12f, 0.38f, 10, 0.14f, 0.15f, 0.18f, capTop = true)
            // Subtle inner dark soot throat & glowing heat core
            m.addCylinder(MatId.CANVAS_COLOR, sx, crownY + 0.36f, sz, topR * 0.85f, topR * 0.85f, 0.05f, 8, 0.10f, 0.09f, 0.09f)
        }
        buildSmokestack(12.6f, -11.4f, 17.5f, 1.85f, 0.92f)
        buildSmokestack(-11.2f, -11.6f, 15.4f, 1.65f, 0.84f)

        // Heavy riveted overhead flue duct pipes connecting the Foundry Hall into both Smokestacks!
        m.addBeam(MatId.CANVAS_COLOR, 10.4f, y0 + 5.2f, -11.4f, 12.6f, y0 + 5.8f, -11.4f, 0.72f, 0.72f, 8, 0.20f, 0.22f, 0.26f)
        m.addBeam(MatId.CANVAS_COLOR, -7.6f, y0 + 5.0f, -11.6f, -11.2f, y0 + 5.6f, -11.6f, 0.66f, 0.66f, 8, 0.20f, 0.22f, 0.26f)
    }

    private fun buildBlastFurnaceAndMoltenCastingBed(m: SmelterMeshBuilder) {
        val bx = -4.2f; val bz = -2.8f
        val y0 = m.gy(bx, bz) + 0.05f

        m.addShadowBlob(bx, bz, 3.6f, 3.6f)

        // 1. Massive 9.6m Iron-Banded Circular Blast Furnace Stack!
        // Heavy square-chamfered stone hearth base
        m.addBox(MatId.STONE_LIGHT, bx - 2.75f, y0 - 0.15f, bz - 2.65f, bx + 2.75f, y0 + 2.85f, bz + 2.45f, 0.64f, 0.62f, 0.60f, 0.45f)
        // Tapered firebrick & riveted iron-plate furnace belly + stack shaft (y = 2.85..8.4m)
        m.addCylinder(MatId.WALL_BRICK, bx, y0 + 2.85f, bz, 2.38f, 2.02f, 3.25f, 12, 0.74f, 0.56f, 0.46f, capTop = false)
        m.addCylinder(MatId.CANVAS_COLOR, bx, y0 + 6.10f, bz, 2.04f, 1.48f, 2.55f, 12, 0.22f, 0.24f, 0.28f, capTop = true)
        // 6 heavy wrought-iron furnace compression girth bands!
        for (yOff in floatArrayOf(3.2f, 4.1f, 5.0f, 5.9f, 6.8f, 7.8f)) {
            val t = (yOff - 2.85f) / 5.8f
            val rBand = 2.42f * (1f - t) + 1.56f * t + 0.06f
            m.addCylinder(MatId.CANVAS_COLOR, bx, y0 + yOff, bz, rBand, rBand, 0.18f, 12, 0.16f, 0.18f, 0.22f, capTop = false)
        }
        // Top Steel Charging Platform Catwalk (y = 6.2m) & Furnace Throat Crown belching fierce orange flame!
        m.addCylinder(MatId.CANVAS_COLOR, bx, y0 + 6.08f, bz, 2.88f, 2.88f, 0.18f, 12, 0.20f, 0.22f, 0.26f)
        for (i in 0 until 12) {
            val a0 = i.toFloat() / 12f * TWO_PI
            val a1 = (i + 1).toFloat() / 12f * TWO_PI
            val rR = 2.80f
            m.addBeam(MatId.CANVAS_COLOR, bx + cos(a0) * rR, y0 + 6.24f, bz + sin(a0) * rR, bx + cos(a0) * rR, y0 + 7.22f, bz + sin(a0) * rR, 0.035f, 0.035f, 4, 0.20f, 0.22f, 0.26f)
            m.addBeam(MatId.CANVAS_COLOR, bx + cos(a0) * rR, y0 + 7.20f, bz + sin(a0) * rR, bx + cos(a1) * rR, y0 + 7.20f, bz + sin(a1) * rR, 0.035f, 0.035f, 4, 0.20f, 0.22f, 0.26f)
        }
        // Top blast throat bell & glowing orange-yellow furnace flame crown!
        m.addCylinder(MatId.CANVAS_COLOR, bx, y0 + 8.65f, bz, 1.48f, 1.16f, 0.95f, 10, 0.18f, 0.20f, 0.24f, capTop = false)
        m.addSphere(MatId.CANVAS_COLOR, bx, y0 + 9.62f, bz, 0.96f, 0.42f, 0.96f, 4, 8, 1.00f, 0.48f, 0.08f)
        m.addSphere(MatId.CANVAS_COLOR, bx, y0 + 9.95f, bz, 0.56f, 0.48f, 0.56f, 4, 7, 1.00f, 0.84f, 0.24f)

        // 2. Roaring Open Molten Tapping Arch at South Face of Blast Furnace (lz = -0.35)!
        val zArch = bz + 2.45f
        // Heavy arched stone & iron tapping frame
        m.addBox(MatId.CANVAS_COLOR, bx - 1.38f, y0, zArch - 0.15f, bx - 0.92f, y0 + 2.15f, zArch + 0.35f, 0.20f, 0.22f, 0.25f)
        m.addBox(MatId.CANVAS_COLOR, bx + 0.92f, y0, zArch - 0.15f, bx + 1.38f, y0 + 2.15f, zArch + 0.35f, 0.20f, 0.22f, 0.25f)
        m.addBox(MatId.CANVAS_COLOR, bx - 1.42f, y0 + 1.95f, zArch - 0.15f, bx + 1.42f, y0 + 2.38f, zArch + 0.38f, 0.22f, 0.24f, 0.28f)
        // Incandescent white-hot -> orange-molten furnace hearth mouth!
        m.addBox(MatId.CANVAS_COLOR, bx - 0.94f, y0 + 0.06f, zArch - 0.12f, bx + 0.94f, y0 + 1.95f, zArch + 0.14f, 1.00f, 0.44f, 0.06f)
        m.addSphere(MatId.CANVAS_COLOR, bx, y0 + 0.92f, zArch + 0.12f, 0.62f, 0.66f, 0.22f, 4, 8, 1.00f, 0.86f, 0.26f)

        // 3. Refractory Molten-Iron Runner Channel pouring straight into the Sand-Bed Pig-Iron Mold Grid!
        val sandY = m.gy(bx, 4.4f) + 0.06f
        // Sand casting bed framed by heavy charred oak timbers (x: -7.0..-1.4, z: +2.0..+6.8)
        m.addTerrainPatch(MatId.DIRT_ROAD, CustomWorldMat.STABLE_SAND, -6.9f, 2.1f, -1.5f, 6.7f, 4, 4, 0.085f, 0.38f, 0.82f, 0.72f, 0.56f)
        m.addBox(MatId.TIMBER_DARK, -7.15f, sandY, 1.95f, -6.88f, sandY + 0.26f, 6.85f, 0.56f, 0.48f, 0.42f)
        m.addBox(MatId.TIMBER_DARK, -1.52f, sandY, 1.95f, -1.25f, sandY + 0.26f, 6.85f, 0.56f, 0.48f, 0.42f)
        m.addBox(MatId.TIMBER_DARK, -7.15f, sandY, 6.65f, -1.25f, sandY + 0.26f, 6.92f, 0.56f, 0.48f, 0.42f)

        // Stone-curbed molten runner trough from tapping arch (z = -0.3) down to casting bed (z = +6.4)
        m.addBox(MatId.STONE_LIGHT, bx - 0.44f, sandY, zArch + 0.1f, bx - 0.26f, sandY + 0.34f, 6.45f, 0.54f, 0.52f, 0.50f)
        m.addBox(MatId.STONE_LIGHT, bx + 0.26f, sandY, zArch + 0.1f, bx + 0.44f, sandY + 0.34f, 6.45f, 0.54f, 0.52f, 0.50f)
        // Blazing stream of liquid molten iron!
        m.addBox(MatId.CANVAS_COLOR, bx - 0.26f, sandY + 0.12f, zArch + 0.05f, bx + 0.26f, sandY + 0.26f, 6.40f, 1.00f, 0.52f, 0.08f)
        m.addBox(MatId.CANVAS_COLOR, bx - 0.12f, sandY + 0.25f, zArch + 0.05f, bx + 0.12f, sandY + 0.29f, 4.40f, 1.00f, 0.86f, 0.28f)

        // 12 Glowing Pig-Iron Ingot Molds branching left & right off the molten runner (cooling from bright orange to deep cherry red!)
        for (row in 0 until 6) {
            val rz = 2.65f + row * 0.68f
            val heat = 1.0f - row * 0.13f
            val mr = 0.85f + 0.15f * heat
            val mg = (0.14f + 0.44f * heat).coerceIn(0.10f, 0.65f)
            val mb = 0.04f + 0.08f * heat
            // Left mold bar
            m.addBox(MatId.CANVAS_COLOR, bx - 2.35f, sandY + 0.09f, rz - 0.14f, bx - 0.42f, sandY + 0.22f, rz + 0.14f, mr, mg, mb)
            // Right mold bar
            m.addBox(MatId.CANVAS_COLOR, bx + 0.42f, sandY + 0.09f, rz - 0.14f, bx + 2.35f, sandY + 0.22f, rz + 0.14f, mr, mg, mb)
        }

        // 4. Giant Twin Oak & Leather Blast Bellows Assembly beside the Furnace West Wall (lx = -8.6, lz = -2.8)
        val belX = -8.8f; val belZ = -2.8f
        val by0 = m.gy(belX, belZ) + 0.05f
        // Heavy oak timber A-frame trestle supporting the giant bellows
        m.addBox(MatId.TIMBER_DARK, belX - 1.5f, by0, belZ - 1.15f, belX + 1.1f, by0 + 0.85f, belZ + 1.15f, 0.72f, 0.62f, 0.50f)
        // Giant tapered leather bellows chamber + top oak paddle board + iron counterweight lever
        m.addBox(MatId.CANVAS_COLOR, belX - 1.35f, by0 + 0.85f, belZ - 0.95f, belX + 0.85f, by0 + 2.05f, belZ + 0.95f, 0.46f, 0.30f, 0.20f)
        m.addBox(MatId.TIMBER_BARN, belX - 1.48f, by0 + 2.05f, belZ - 1.05f, belX + 0.95f, by0 + 2.25f, belZ + 1.05f, 0.82f, 0.70f, 0.56f)
        // Thick riveted cast-iron blast air tuyere pipe feeding directly into the blast furnace!
        m.addBeam(MatId.CANVAS_COLOR, belX + 0.80f, by0 + 1.38f, belZ, bx - 2.40f, by0 + 1.38f, bz, 0.32f, 0.26f, 8, 0.20f, 0.22f, 0.26f)
    }

    private fun buildOreBunkersAndMinecartTrestle(m: SmelterMeshBuilder) {
        // 1. 3 Timber-Walled Raw Material Stockpile Bunkers along West Wall (lx = -16.6)
        val bunkerSpecs = arrayOf(
            // [lz, r, g, b] — Hematite Iron Ore (rust red), Anthracite Coal (jet charcoal), Limestone Flux (pale cream)
            floatArrayOf(1.6f, 0.64f, 0.26f, 0.18f),
            floatArrayOf(6.8f, 0.16f, 0.17f, 0.20f),
            floatArrayOf(11.8f, 0.86f, 0.84f, 0.76f)
        )
        for (bs in bunkerSpecs) {
            val bz = bs[0]
            val y0 = m.gy(-16.8f, bz) + 0.05f
            // 3-sided heavy timber retaining bin (open on east side facing railway)
            m.addBox(MatId.TIMBER_DARK, -19.2f, y0, bz - 2.05f, -14.8f, y0 + 1.45f, bz - 1.85f, 0.76f, 0.66f, 0.54f)
            m.addBox(MatId.TIMBER_DARK, -19.2f, y0, bz + 1.85f, -14.8f, y0 + 1.45f, bz + 2.05f, 0.76f, 0.66f, 0.54f)
            m.addBox(MatId.TIMBER_DARK, -19.2f, y0, bz - 2.05f, -18.95f, y0 + 1.65f, bz + 2.05f, 0.72f, 0.62f, 0.50f)
            // Sculpted heaped craggy mineral mound overflowing the bin!
            m.addSphere(MatId.CANVAS_COLOR, -17.1f, y0 + 0.85f, bz, 1.85f, 1.25f, 1.65f, 4, 7, bs[1], bs[2], bs[3])
            m.addSphere(MatId.CANVAS_COLOR, -16.2f, y0 + 0.58f, bz + 0.55f, 1.15f, 0.78f, 1.05f, 3, 6, bs[1] * 1.10f, bs[2] * 1.10f, bs[3] * 1.10f)
            m.addSphere(MatId.CANVAS_COLOR, -17.6f, y0 + 1.28f, bz - 0.35f, 1.05f, 0.85f, 0.95f, 3, 6, bs[1] * 0.92f, bs[2] * 0.92f, bs[3] * 0.92f)
        }

        // 2. Narrow-Gauge Iron Ore Railway Track & Elevated Timber Charging Trestle Ramp up to Blast Furnace!
        val trackX = -13.1f
        // Ground-level track running north-south beside the 3 bunkers (z = +13.5..-3.0)
        for (i in 0 until 22) {
            val tz = 13.4f - i * 0.78f
            val ty = m.gy(trackX, tz) + 0.06f
            m.addBox(MatId.TIMBER_DARK, trackX - 0.68f, ty, tz - 0.09f, trackX + 0.68f, ty + 0.08f, tz + 0.09f, 0.68f, 0.58f, 0.48f)
        }
        val yTrackS = m.gy(trackX, 13.4f) + 0.16f
        val yTrackN = m.gy(trackX, -2.8f) + 0.16f
        m.addBeam(MatId.CANVAS_COLOR, trackX - 0.42f, yTrackS, 13.5f, trackX - 0.42f, yTrackN, -2.8f, 0.042f, 0.042f, 5, 0.46f, 0.50f, 0.56f)
        m.addBeam(MatId.CANVAS_COLOR, trackX + 0.42f, yTrackS, 13.5f, trackX + 0.42f, yTrackN, -2.8f, 0.042f, 0.042f, 5, 0.46f, 0.50f, 0.56f)

        // Elevated Timber-Trestle Charging Bridge climbing from (-13.1, -6.2, y=0.2) -> (-6.8, -2.8, y=6.2) to the Blast Furnace gallery!
        val rampX0 = -15.8f; val rampZ0 = -6.8f; val rampY0 = m.gy(rampX0, rampZ0) + 0.25f
        val rampX1 = -6.7f; val rampZ1 = -2.8f; val rampY1 = m.gy(-4.2f, -2.8f) + 6.18f
        // Supporting heavy timber bents along the inclined trestle
        val bents = 5
        for (bi in 1..bents) {
            val t = bi.toFloat() / bents
            val rx = rampX0 + (rampX1 - rampX0) * t
            val rz = rampZ0 + (rampZ1 - rampZ0) * t
            val ryTop = rampY0 + (rampY1 - rampY0) * t
            val ryBot = m.gy(rx, rz)
            m.addCylinder(MatId.TIMBER_DARK, rx, ryBot, rz - 0.65f, 0.14f, 0.12f, ryTop - ryBot, 6, 0.74f, 0.64f, 0.52f)
            m.addCylinder(MatId.TIMBER_DARK, rx, ryBot, rz + 0.65f, 0.14f, 0.12f, ryTop - ryBot, 6, 0.74f, 0.64f, 0.52f)
            m.addBeam(MatId.TIMBER_DARK, rx, ryTop - 0.15f, rz - 0.85f, rx, ryTop - 0.15f, rz + 0.85f, 0.10f, 0.10f, 5, 0.76f, 0.66f, 0.54f)
            // X-bracing
            if (ryTop - ryBot > 1.4f) {
                m.addBeam(MatId.TIMBER_DARK, rx, ryBot + 0.2f, rz - 0.65f, rx, ryTop - 0.3f, rz + 0.65f, 0.065f, 0.065f, 4, 0.72f, 0.62f, 0.50f)
                m.addBeam(MatId.TIMBER_DARK, rx, ryBot + 0.2f, rz + 0.65f, rx, ryTop - 0.3f, rz - 0.65f, 0.065f, 0.065f, 4, 0.72f, 0.62f, 0.50f)
            }
        }
        // Deck stringers & steel incline rails
        m.addBeam(MatId.TIMBER_BARN, rampX0, rampY0, rampZ0 - 0.55f, rampX1, rampY1, rampZ1 - 0.55f, 0.12f, 0.12f, 5, 0.80f, 0.70f, 0.56f)
        m.addBeam(MatId.TIMBER_BARN, rampX0, rampY0, rampZ0 + 0.55f, rampX1, rampY1, rampZ1 + 0.55f, 0.12f, 0.12f, 5, 0.80f, 0.70f, 0.56f)
        m.addBeam(MatId.CANVAS_COLOR, rampX0, rampY0 + 0.14f, rampZ0 - 0.38f, rampX1, rampY1 + 0.14f, rampZ1 - 0.38f, 0.04f, 0.04f, 4, 0.48f, 0.52f, 0.58f)
        m.addBeam(MatId.CANVAS_COLOR, rampX0, rampY0 + 0.14f, rampZ0 + 0.38f, rampX1, rampY1 + 0.14f, rampZ1 + 0.38f, 0.04f, 0.04f, 4, 0.48f, 0.52f, 0.58f)

        // 3. 2 Riveted Iron Ore Minecarts (one at ground yard heaped with iron ore, one climbing the trestle with coal!)
        fun addMinecart(cx: Float, cy: Float, cz: Float, oreR: Float, oreG: Float, oreB: Float) {
            // 4 steel flanged minecart wheels
            for (wx in floatArrayOf(-0.42f, 0.42f)) {
                for (wz in floatArrayOf(-0.52f, 0.52f)) {
                    m.addBeam(MatId.CANVAS_COLOR, cx + wx - 0.05f, cy + 0.22f, cz + wz, cx + wx + 0.05f, cy + 0.22f, cz + wz, 0.21f, 0.21f, 8, 0.34f, 0.38f, 0.44f, capEnds = true)
                }
            }
            // Riveted iron hopper tub
            m.addBox(MatId.CANVAS_COLOR, cx - 0.54f, cy + 0.36f, cz - 0.82f, cx + 0.54f, cy + 1.08f, cz + 0.82f, 0.24f, 0.26f, 0.30f)
            m.addBox(MatId.CANVAS_COLOR, cx - 0.60f, cy + 1.04f, cz - 0.88f, cx + 0.60f, cy + 1.14f, cz + 0.88f, 0.30f, 0.32f, 0.36f)
            // Heaped mineral load!
            m.addSphere(MatId.CANVAS_COLOR, cx, cy + 1.18f, cz, 0.48f, 0.34f, 0.72f, 4, 7, oreR, oreG, oreB)
        }
        addMinecart(trackX, m.gy(trackX, 4.4f) + 0.14f, 4.4f, 0.68f, 0.28f, 0.18f)
        val midT = 0.52f
        addMinecart(
            rampX0 + (rampX1 - rampX0) * midT,
            rampY0 + (rampY1 - rampY0) * midT + 0.12f,
            rampZ0 + (rampZ1 - rampZ0) * midT,
            0.16f, 0.18f, 0.22f
        )
    }

    private fun buildCastingBayAndDispatchYard(m: SmelterMeshBuilder) {
        // 1. Heavy Timber & Iron Swivel Crucible Jib Crane suspending a glowing molten iron ladle!
        val crX = 6.2f; val crZ = 0.2f
        val cy0 = m.gy(crX, crZ) + 0.06f
        m.addShadowBlob(crX, crZ, 2.4f, 2.4f)
        // Heavy stone & iron crane pivot pedestal
        m.addCylinder(MatId.STONE_LIGHT, crX, cy0 - 0.08f, crZ, 0.92f, 0.82f, 0.58f, 8, 0.70f, 0.68f, 0.64f)
        // Vertical timber & iron-strapped crane mast (6.4m)
        m.addCylinder(MatId.TIMBER_DARK, crX, cy0 + 0.50f, crZ, 0.26f, 0.22f, 5.95f, 8, 0.76f, 0.66f, 0.54f)
        // Projecting jib boom extending south-east over the circular sand casting pit
        val tipX = crX + 3.15f; val tipZ = crZ + 2.05f; val boomY = cy0 + 5.75f
        m.addBeam(MatId.TIMBER_DARK, crX, boomY, crZ, tipX, boomY, tipZ, 0.14f, 0.12f, 6, 0.78f, 0.68f, 0.56f)
        m.addBeam(MatId.TIMBER_DARK, crX, cy0 + 3.15f, crZ, crX + 2.15f, boomY - 0.08f, crZ + 1.40f, 0.12f, 0.11f, 6, 0.74f, 0.64f, 0.52f)
        m.addBeam(MatId.CANVAS_COLOR, crX, cy0 + 6.38f, crZ, tipX, boomY + 0.08f, tipZ, 0.04f, 0.04f, 5, 0.22f, 0.24f, 0.28f)
        // Iron hoist chain descending to the Tilting Molten Iron Crucible Ladle!
        val ladY = cy0 + 2.25f
        m.addBeam(MatId.CANVAS_COLOR, tipX, boomY, tipZ, tipX, ladY + 0.92f, tipZ, 0.035f, 0.035f, 5, 0.24f, 0.26f, 0.30f)
        // Crucible iron yoke bail + glowing bucket of liquid iron!
        m.addBeam(MatId.CANVAS_COLOR, tipX - 0.56f, ladY + 0.55f, tipZ, tipX, ladY + 0.95f, tipZ, 0.04f, 0.04f, 4, 0.20f, 0.22f, 0.26f)
        m.addBeam(MatId.CANVAS_COLOR, tipX + 0.56f, ladY + 0.55f, tipZ, tipX, ladY + 0.95f, tipZ, 0.04f, 0.04f, 4, 0.20f, 0.22f, 0.26f)
        m.addCylinder(MatId.CANVAS_COLOR, tipX, ladY, tipZ, 0.44f, 0.56f, 0.92f, 10, 0.20f, 0.22f, 0.25f, capTop = false)
        // Incandescent molten iron pool glowing at the brim of the ladle + thin pouring stream into the casting mold!
        m.addCylinder(MatId.CANVAS_COLOR, tipX, ladY + 0.86f, tipZ, 0.48f, 0.48f, 0.08f, 10, 1.00f, 0.62f, 0.12f)
        m.addBeam(MatId.CANVAS_COLOR, tipX + 0.46f, ladY + 0.85f, tipZ, tipX + 0.52f, cy0 + 0.22f, tipZ, 0.055f, 0.042f, 6, 1.00f, 0.72f, 0.16f)
        // Sand casting flask pit directly below the molten ladle!
        m.addTerrainPatch(MatId.DIRT_ROAD, CustomWorldMat.STABLE_SAND, tipX - 1.55f, tipZ - 1.35f, tipX + 1.55f, tipZ + 1.35f, 3, 3, 0.085f, 0.36f, 0.80f, 0.70f, 0.54f)
        m.addBox(MatId.CANVAS_COLOR, tipX - 0.22f, cy0 + 0.08f, tipZ - 0.68f, tipX + 0.88f, cy0 + 0.34f, tipZ + 0.68f, 0.24f, 0.26f, 0.30f)
        m.addBox(MatId.CANVAS_COLOR, tipX - 0.08f, cy0 + 0.32f, tipZ - 0.52f, tipX + 0.74f, cy0 + 0.38f, tipZ + 0.52f, 1.00f, 0.48f, 0.08f)

        // 2. Steaming Stone Quenching Trough with real animated shimmering water (waterVerts)!
        val qx = 13.8f; val qz = 1.6f
        val qy = m.gy(qx, qz) + 0.05f
        m.addBox(MatId.STONE_LIGHT, qx - 1.55f, qy, qz - 0.72f, qx + 1.55f, qy + 0.82f, qz - 0.52f, 0.72f, 0.70f, 0.66f)
        m.addBox(MatId.STONE_LIGHT, qx - 1.55f, qy, qz + 0.52f, qx + 1.55f, qy + 0.82f, qz + 0.72f, 0.72f, 0.70f, 0.66f)
        m.addBox(MatId.STONE_LIGHT, qx - 1.55f, qy, qz - 0.52f, qx - 1.35f, qy + 0.82f, qz + 0.52f, 0.70f, 0.68f, 0.64f)
        m.addBox(MatId.STONE_LIGHT, qx + 1.35f, qy, qz - 0.52f, qx + 1.55f, qy + 0.82f, qz + 0.52f, 0.70f, 0.68f, 0.64f)
        m.addBox(MatId.STONE_LIGHT, qx - 1.35f, qy, qz - 0.52f, qx + 1.35f, qy + 0.16f, qz + 0.52f, 0.44f, 0.52f, 0.56f)
        m.addWaterRect(qx - 1.36f, qz - 0.53f, qx + 1.36f, qz + 0.53f, qy + 0.72f)

        // 3. 2 Master Steel-Capped Forging Anvils right beside the casting pit & quenching trough!
        m.addAnvilStation(6.8f, 5.4f)
        m.addAnvilStation(11.6f, 5.2f)

        // 4. Stacked Gleaming Finished Pig-Iron, Cast-Steel & Copper Ingot Pyramids in the Dispatch Yard!
        m.addIngotStack(5.6f, 10.6f, rows = 3, cols = 4, r = 0.56f, g = 0.60f, b = 0.68f) // Refined Steel
        m.addIngotStack(8.8f, 10.6f, rows = 3, cols = 4, r = 0.46f, g = 0.50f, b = 0.56f) // Pig Iron
        m.addIngotStack(5.6f, 13.0f, rows = 2, cols = 3, r = 0.86f, g = 0.50f, b = 0.28f) // Cast Copper/Bronze Ingots
        m.addIngotStack(8.8f, 13.0f, rows = 3, cols = 4, r = 0.58f, g = 0.62f, b = 0.70f) // Refined Steel

        // 5. Heavy 4-Wheeled Iron-Transport Dray Wagon parked in SE Dispatch Bay (lx = +14.8, lz = +10.2)
        val wx = 14.8f; val wz = 10.2f
        val wy = m.gy(wx, wz) + 0.05f
        m.addShadowBlob(wx, wz, 2.3f, 1.5f)
        m.addSpokedWheel(wx - 1.02f, wy + 0.66f, wz - 1.25f, 0.66f, 0.12f, 8)
        m.addSpokedWheel(wx + 1.02f, wy + 0.66f, wz - 1.25f, 0.66f, 0.12f, 8)
        m.addSpokedWheel(wx - 1.02f, wy + 0.58f, wz + 1.25f, 0.58f, 0.11f, 8)
        m.addSpokedWheel(wx + 1.02f, wy + 0.58f, wz + 1.25f, 0.58f, 0.11f, 8)
        m.addBeam(MatId.TIMBER_DARK, wx - 1.10f, wy + 0.66f, wz - 1.25f, wx + 1.10f, wy + 0.66f, wz - 1.25f, 0.08f, 0.08f, 6, 0.76f, 0.66f, 0.54f)
        m.addBeam(MatId.TIMBER_DARK, wx - 1.10f, wy + 0.58f, wz + 1.25f, wx + 1.10f, wy + 0.58f, wz + 1.25f, 0.075f, 0.075f, 6, 0.76f, 0.66f, 0.54f)
        m.addBox(MatId.TIMBER_BARN, wx - 0.92f, wy + 0.76f, wz - 1.75f, wx + 0.92f, wy + 0.92f, wz + 1.75f, 0.80f, 0.70f, 0.56f)
        m.addBox(MatId.TIMBER_BARN, wx - 0.94f, wy + 0.92f, wz - 1.75f, wx - 0.84f, wy + 1.48f, wz + 1.75f, 0.76f, 0.66f, 0.52f)
        m.addBox(MatId.TIMBER_BARN, wx + 0.84f, wy + 0.92f, wz - 1.75f, wx + 0.94f, wy + 1.48f, wz + 1.75f, 0.76f, 0.66f, 0.52f)
        // Cargo of strapped finished steel ingots piled in the wagon bed!
        for (row in 0 until 2) {
            for (c in 0 until 3) {
                val ix = wx - 0.46f + c * 0.46f
                m.addBox(MatId.CANVAS_COLOR, ix - 0.18f, wy + 0.92f + row * 0.22f, wz - 1.35f, ix + 0.18f, wy + 1.12f + row * 0.22f, wz + 0.95f, 0.58f, 0.62f, 0.70f)
            }
        }
        // Resting shafts pointing north toward the East Gate
        m.addBeam(MatId.TIMBER_DARK, wx - 0.52f, wy + 0.82f, wz - 1.75f, wx - 0.46f, wy + 0.16f, wz - 3.15f, 0.055f, 0.045f, 5, 0.78f, 0.68f, 0.56f)
        m.addBeam(MatId.TIMBER_DARK, wx + 0.52f, wy + 0.82f, wz - 1.75f, wx + 0.46f, wy + 0.16f, wz - 3.15f, 0.055f, 0.045f, 5, 0.78f, 0.68f, 0.56f)
    }

    // =========================================================================
    // LIVING ANIMATED FOUNDRY SMELTERS & IRONWORKERS (1.76m Photorealistic Humans)
    // Bones encoded via UV.y = v + bone * 10f:
    //   Bone 0 = Articulated legs & heavy iron-toed work boots
    //   Bone 1 = Muscular soot-dusted torso, heavy leather blacksmith apron, neck, sculpted head & brass goggles
    //   Bone 2 = Left shoulder-anchored arm & gauntlet
    //   Bone 3 = Right shoulder-anchored arm, gauntlet & forged foundry hammer/poker
    // =========================================================================

    private class WorkerPartBuf {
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
            bone: Int,
            r: Float, g: Float, b: Float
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

    fun buildSmelterWorkerUnitMesh(): SmelterWorkerUnitMesh {
        val body = WorkerPartBuf()
        val coat = WorkerPartBuf()
        val metal = WorkerPartBuf()

        val skinR = 0.86f; val skinG = 0.67f; val skinB = 0.54f
        val bootR = 0.18f; val bootG = 0.14f; val bootB = 0.11f
        val trouserR = 0.28f; val trouserG = 0.25f; val trouserB = 0.23f
        val apronR = 0.38f; val apronG = 0.23f; val apronB = 0.14f
        val hairR = 0.20f; val hairG = 0.14f; val hairB = 0.10f

        // --- BONE 0: Heavy Foundry Boots & Sturdy Work Trousers ---
        for (side in floatArrayOf(1f, -1f)) {
            val lx = side * 0.110f
            body.sphere(lx, 0.048f, 0.046f, 0.062f, 0.048f, 0.120f, 4, 7, 0, bootR, bootG, bootB)
            body.loft(
                arrayOf(
                    floatArrayOf(lx, 0.05f, 0.00f, 0.060f, 0.065f),
                    floatArrayOf(lx, 0.34f, -0.006f, 0.072f, 0.076f)
                ),
                8, 0, bootR * 1.1f, bootG * 1.1f, bootB * 1.1f
            )
            body.loft(
                arrayOf(
                    floatArrayOf(lx, 0.33f, -0.005f, 0.076f, 0.080f),
                    floatArrayOf(lx, 0.54f, 0.006f, 0.082f, 0.086f),
                    floatArrayOf(lx * 0.86f, 0.89f, 0.00f, 0.098f, 0.098f)
                ),
                9, 0, trouserR, trouserG, trouserB
            )
        }

        // --- BONE 1: Broad Muscular Foundry Shirt (coatVerts tinted!), Heavy Leather Blacksmith Apron & Head with Brass Goggles ---
        coat.loft(
            arrayOf(
                floatArrayOf(0f, 0.84f, 0f, 0.185f, 0.135f),
                floatArrayOf(0f, 1.04f, 0.006f, 0.195f, 0.142f),
                floatArrayOf(0f, 1.24f, 0.014f, 0.228f, 0.155f),
                floatArrayOf(0f, 1.40f, 0.008f, 0.242f, 0.145f),
                floatArrayOf(0f, 1.46f, 0.002f, 0.145f, 0.112f)
            ),
            12, 1, 0.94f, 0.94f, 0.94f
        )
        // Thick heat-resistant leather blacksmith apron covering chest & upper thighs
        body.loft(
            arrayOf(
                floatArrayOf(0f, 0.58f, 0.105f, 0.165f, 0.048f),
                floatArrayOf(0f, 0.88f, 0.120f, 0.160f, 0.045f),
                floatArrayOf(0f, 1.14f, 0.132f, 0.142f, 0.038f),
                floatArrayOf(0f, 1.32f, 0.125f, 0.118f, 0.032f)
            ),
            8, 1, apronR, apronG, apronB
        )
        // Heavy studded leather belt + iron buckle
        body.loft(
            arrayOf(
                floatArrayOf(0f, 0.92f, 0f, 0.196f, 0.152f),
                floatArrayOf(0f, 0.99f, 0f, 0.196f, 0.152f)
            ),
            10, 1, 0.22f, 0.14f, 0.10f
        )
        metal.sphere(0f, 0.955f, 0.156f, 0.045f, 0.038f, 0.020f, 3, 6, 1, 0.88f, 0.72f, 0.28f)
        // Muscular neck & sculpted head
        body.loft(
            arrayOf(
                floatArrayOf(0f, 1.44f, 0.006f, 0.062f, 0.064f),
                floatArrayOf(0f, 1.52f, 0.008f, 0.056f, 0.058f)
            ),
            9, 1, skinR * 0.94f, skinG * 0.92f, skinB * 0.90f
        )
        body.sphere(0f, 1.620f, 0.010f, 0.098f, 0.116f, 0.108f, 7, 11, 1, skinR, skinG, skinB)
        body.sphere(0f, 1.535f, 0.074f, 0.040f, 0.032f, 0.036f, 3, 6, 1, skinR * 0.96f, skinG * 0.94f, skinB * 0.92f)
        body.sphere(0f, 1.608f, 0.118f, 0.019f, 0.028f, 0.022f, 3, 6, 1, skinR * 1.02f, skinG * 0.96f, skinB * 0.94f)
        // Glossy eyes & heavy brows
        for (es in floatArrayOf(1f, -1f)) {
            body.sphere(es * 0.038f, 1.630f, 0.098f, 0.016f, 0.012f, 0.010f, 3, 6, 1, 0.95f, 0.95f, 0.94f)
            metal.sphere(es * 0.038f, 1.630f, 0.105f, 0.009f, 0.009f, 0.007f, 3, 5, 1, 0.12f, 0.10f, 0.10f)
            body.sphere(es * 0.038f, 1.652f, 0.100f, 0.025f, 0.008f, 0.009f, 2, 5, 1, hairR, hairG, hairB)
            // Brass foundry goggles resting across forehead!
            metal.sphere(es * 0.044f, 1.692f, 0.098f, 0.028f, 0.024f, 0.016f, 3, 7, 1, 0.90f, 0.72f, 0.26f)
        }
        // Leather foundry cap & cropped hair
        body.sphere(0f, 1.655f, -0.012f, 0.106f, 0.098f, 0.112f, 5, 9, 1, hairR, hairG, hairB)
        body.loft(
            arrayOf(
                floatArrayOf(0f, 1.685f, 0.002f, 0.106f, 0.112f),
                floatArrayOf(0f, 1.745f, -0.004f, 0.096f, 0.102f)
            ),
            10, 1, 0.24f, 0.20f, 0.18f
        )

        // --- BONE 2 (Left Arm, x = +0.232) & BONE 3 (Right Arm, x = -0.232 + Forged Hammer!) ---
        for (idx in 0 until 2) {
            val isLeft = (idx == 0)
            val bone = if (isLeft) 2 else 3
            val ax = if (isLeft) 0.232f else -0.232f
            // Rolled shirt shoulder sleeve
            coat.sphere(ax, 1.375f, 0.005f, 0.072f, 0.072f, 0.072f, 4, 7, bone, 0.94f, 0.94f, 0.94f)
            coat.loft(
                arrayOf(
                    floatArrayOf(ax, 1.37f, 0.005f, 0.068f, 0.070f),
                    floatArrayOf(ax * 1.05f, 1.20f, 0.014f, 0.060f, 0.062f)
                ),
                8, bone, 0.92f, 0.92f, 0.92f
            )
            // Muscular bare forearm + thick leather heat-gauntlet glove!
            body.loft(
                arrayOf(
                    floatArrayOf(ax * 1.05f, 1.20f, 0.014f, 0.056f, 0.058f),
                    floatArrayOf(ax * 1.08f, 1.04f, 0.034f, 0.048f, 0.050f)
                ),
                8, bone, skinR, skinG, skinB
            )
            body.loft(
                arrayOf(
                    floatArrayOf(ax * 1.08f, 1.04f, 0.034f, 0.056f, 0.058f),
                    floatArrayOf(ax * 1.09f, 0.88f, 0.062f, 0.048f, 0.052f)
                ),
                7, bone, apronR * 0.85f, apronG * 0.85f, apronB * 0.85f
            )
        }
        // Forged Blacksmith Cross-Peen Hammer gripped firmly in Right Gauntlet (Bone 3)
        val hx = -0.252f; val hy = 0.89f; val hz = 0.08f
        body.loft(
            arrayOf(
                floatArrayOf(hx, hy, hz - 0.06f, 0.022f, 0.022f),
                floatArrayOf(hx, hy - 0.02f, hz + 0.36f, 0.020f, 0.020f)
            ),
            6, 3, 0.62f, 0.44f, 0.26f
        )
        metal.sphere(hx, hy - 0.02f, hz + 0.36f, 0.042f, 0.088f, 0.045f, 4, 7, 3, 0.34f, 0.37f, 0.42f)

        return SmelterWorkerUnitMesh(
            bodyVerts = body.toArray(),
            coatVerts = coat.toArray(),
            metalVerts = metal.toArray()
        )
    }

    /**
     * 8 Animated Foundry Ironworkers:
     * - 2 Furnace Stokers tending the roaring molten tapping arch & sand-bed runner
     * - 3 Ingot Forgers hammering red-hot bars at the casting pit & steel anvils
     * - 3 Yard Haulers patrolling between the ore bunkers, ingot pyramids & transport dray wagon
     */
    fun buildSmelterWorkerActors(): List<SmelterWorkerActor> = listOf(
        // 2 Furnace Stokers (facing the molten tapping arch & molten runner!)
        SmelterWorkerActor(SmelterWorkerRole.FURNACE_STOKER, -5.8f, 1.0f, 0.52f, 0.86f, 0.80f, 0.70f, 0.3f, 0),
        SmelterWorkerActor(SmelterWorkerRole.FURNACE_STOKER, -2.5f, 1.2f, -0.58f, 0.72f, 0.62f, 0.52f, 2.1f, 0),

        // 3 Ingot Forgers at the two steel anvils & crucible casting bay!
        SmelterWorkerActor(SmelterWorkerRole.INGOT_FORGER, 6.8f, 6.35f, PI.toFloat(), 0.84f, 0.78f, 0.68f, 0.8f, 0),
        SmelterWorkerActor(SmelterWorkerRole.INGOT_FORGER, 11.6f, 6.15f, PI.toFloat(), 0.48f, 0.54f, 0.64f, 2.5f, 0),
        SmelterWorkerActor(SmelterWorkerRole.INGOT_FORGER, 8.2f, 2.8f, 0.85f, 0.76f, 0.44f, 0.34f, 4.0f, 0),

        // 3 Yard Haulers walking continuous loops across the slag yard between ore bunkers, ingot stacks & dray wagon!
        SmelterWorkerActor(SmelterWorkerRole.YARD_HAULER, -10.0f, 8.0f, 0f, 0.52f, 0.56f, 0.62f, 0.0f, 0),
        SmelterWorkerActor(SmelterWorkerRole.YARD_HAULER, 2.0f, 10.5f, 0f, 0.72f, 0.54f, 0.38f, 2.2f, 0),
        SmelterWorkerActor(SmelterWorkerRole.YARD_HAULER, 12.0f, 8.0f, 0f, 0.44f, 0.52f, 0.46f, 4.4f, 1)
    )
}
