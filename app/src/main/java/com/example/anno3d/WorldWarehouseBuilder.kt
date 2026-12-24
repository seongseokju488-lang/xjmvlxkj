package com.example.anno3d

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class WorldWarehouseData(
    val matChunks: List<WorldMatChunk>,
    val shadowVerts: FloatArray,
    val waterVerts: FloatArray
)

data class WarehouseWorkerUnitMesh(
    val bodyVerts: FloatArray,
    val coatVerts: FloatArray,
    val metalVerts: FloatArray
)

enum class WarehouseTier {
    SMALL,
    MEDIUM,
    LARGE
}

enum class WarehouseWorkerRole {
    TALLY_CLERK,
    CRATE_LOADER,
    CARGO_HAULER
}

data class WarehouseWorkerActor(
    val tier: WarehouseTier,
    val role: WarehouseWorkerRole,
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
 * Ultra-Detailed 3-Tier Anno 1800 Logistics Warehouses ("소형 · 중형 · 대형 창고")
 * Clustered along the sunlit SE Trade & Logistics Corridor directly east of the Grand Marketplace,
 * strictly outside the locked ±72 x ±62 village:
 *
 * 1. Small Timber Warehouse ("소형 창고") at (168, 58):
 *    Compact 1-story + attic loft half-timbered depot with terracotta gable roof, wooden hoist pulley
 *    & suspended burlap grain sack, timber loading deck, 2-wheeled hand-barrow, barrels & crates.
 * 2. Medium Brick Trading Warehouse ("중형 창고") at (174, 96):
 *    2-story red-brick & half-timber storehouse with twin arched loading bays, dark slate roof with
 *    twin hoist dormers, clerk's tally annex, swiveling wooden jib crane, covered merchant freight wagon,
 *    and shaded cloth/spice veranda.
 * 3. Large Imperial Grand Warehouse ("대형 창고") at (224, 82):
 *    Monumental 3-story U-shaped brick-and-iron logistics depot with central Brick & Copper Dispatch
 *    Clock Tower, continuous ridge skylight monitor, triple arched loading portals, twin steel gantry
 *    cranes, narrow-gauge iron freight rail spur with 2 loaded flatcars, 2 freight drays & arched gatehouses.
 */
object WorldWarehouseBuilder {

    private const val VERTEX_FLOATS = 11
    private const val TWO_PI = (PI * 2.0).toFloat()
    private const val MAX_VERTS_PER_CHUNK = 24000

    private fun lin(c: Float): Float = c.coerceIn(0f, 1f).pow(2.2f)

    internal fun renderedTerrainY(px: Float, pz: Float): Float =
        WorldMilitaryBarracksBuilder.renderedTerrainY(px, pz)

    private class WarehouseMeshBuilder(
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
            segs: Int = 8,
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

        fun addGableRoof(
            mat: MatId, gableWallMat: MatId,
            x0: Float, x1: Float, z0: Float, z1: Float,
            yEave: Float, yPeak: Float, overhang: Float = 0.55f,
            r: Float = 1f, g: Float = 1f, b: Float = 1f,
            wallR: Float = 0.96f, wallG: Float = 0.92f, wallB: Float = 0.85f
        ) {
            val cz = (z0 + z1) * 0.5f
            val rx0 = x0 - overhang; val rx1 = x1 + overhang
            val rz0 = z0 - overhang; val rz1 = z1 + overhang
            // Front (South) & Rear (North) roof slopes
            addQuad(mat, rx0, yEave, rz1, rx1, yEave, rz1, rx1, yPeak, cz, rx0, yPeak, cz, 0f, 0f, 4f, 2f, r, g, b)
            addQuad(mat, rx1, yEave, rz0, rx0, yEave, rz0, rx0, yPeak, cz, rx1, yPeak, cz, 0f, 0f, 4f, 2f, r * 0.90f, g * 0.90f, b * 0.90f)
            // East & West gable triangles
            addTri(gableWallMat, x1, yEave, z1, x1, yEave, z0, x1, yPeak, cz, 0f, 0f, 2f, 0f, 1f, 1f, wallR, wallG, wallB)
            addTri(gableWallMat, x0, yEave, z0, x0, yEave, z1, x0, yPeak, cz, 0f, 0f, 2f, 0f, 1f, 1f, wallR * 0.92f, wallG * 0.92f, wallB * 0.92f)
            // Ridge beam cap
            addBox(MatId.TIMBER_DARK, rx0, yPeak - 0.10f, cz - 0.14f, rx1, yPeak + 0.16f, cz + 0.14f, 0.56f, 0.42f, 0.30f)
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
            addQuad(mat, x0, yEave, z1, x1, yEave, z1, rx1, yPeak, rz1, rx0, yPeak, rz1, 0f, 0f, 4f, 2f, r, g, b, custom)
            addQuad(mat, x1, yEave, z0, x0, yEave, z0, rx0, yPeak, rz0, rx1, yPeak, rz0, 0f, 0f, 4f, 2f, r * 0.90f, g * 0.90f, b * 0.90f, custom)
            addQuad(mat, x1, yEave, z1, x1, yEave, z0, rx1, yPeak, rz0, rx1, yPeak, rz1, 0f, 0f, 3f, 2f, r * 0.95f, g * 0.95f, b * 0.95f, custom)
            addQuad(mat, x0, yEave, z0, x0, yEave, z1, rx0, yPeak, rz1, rx0, yPeak, rz0, 0f, 0f, 3f, 2f, r * 0.88f, g * 0.88f, b * 0.88f, custom)
            addQuad(mat, rx0, yPeak, rz1, rx1, yPeak, rz1, rx1, yPeak, rz0, rx0, yPeak, rz0, 0f, 0f, 3f, 2f, r * 0.96f, g * 0.96f, b * 0.96f, custom)
        }

        fun addCrate(cx: Float, y0: Float, cz: Float, w: Float, h: Float, d: Float, r: Float = 0.86f, g: Float = 0.72f, b: Float = 0.50f) {
            val hw = w * 0.5f; val hd = d * 0.5f
            addBox(MatId.TIMBER_BARN, cx - hw, y0, cz - hd, cx + hw, y0 + h, cz + hd, r, g, b, 0.9f)
            // Dark iron/timber corner straps
            addBox(MatId.TIMBER_DARK, cx - hw - 0.03f, y0 + h * 0.18f, cz - hd - 0.03f, cx + hw + 0.03f, y0 + h * 0.28f, cz + hd + 0.03f, 0.52f, 0.38f, 0.26f)
            addBox(MatId.TIMBER_DARK, cx - hw - 0.03f, y0 + h * 0.74f, cz - hd - 0.03f, cx + hw + 0.03f, y0 + h * 0.84f, cz + hd + 0.03f, 0.52f, 0.38f, 0.26f)
        }

        fun addBarrel(cx: Float, y0: Float, cz: Float, rad: Float = 0.42f, h: Float = 1.05f) {
            addCylinder(MatId.TIMBER_BARN, cx, y0, cz, rad * 0.88f, rad, h * 0.5f, 8, 0.78f, 0.58f, 0.38f, capTop = false)
            addCylinder(MatId.TIMBER_BARN, cx, y0 + h * 0.5f, cz, rad, rad * 0.88f, h * 0.5f, 8, 0.76f, 0.56f, 0.36f, capTop = true)
            // Twin iron hoops
            addCylinder(MatId.CANVAS_COLOR, cx, y0 + h * 0.22f, cz, rad * 0.98f, rad * 0.98f, 0.08f, 8, 0.22f, 0.24f, 0.28f, capTop = false)
            addCylinder(MatId.CANVAS_COLOR, cx, y0 + h * 0.72f, cz, rad * 0.98f, rad * 0.98f, 0.08f, 8, 0.22f, 0.24f, 0.28f, capTop = false)
        }

        fun addGrainSack(cx: Float, y0: Float, cz: Float, rad: Float = 0.42f, h: Float = 0.78f) {
            addCylinder(MatId.CANVAS_COLOR, cx, y0, cz, rad, rad * 0.78f, h * 0.82f, 7, 0.84f, 0.76f, 0.60f, capTop = true)
            addCylinder(MatId.CANVAS_COLOR, cx, y0 + h * 0.80f, cz, rad * 0.32f, rad * 0.48f, h * 0.22f, 6, 0.80f, 0.72f, 0.56f, capTop = true)
        }

        fun addSpokedWheel(cx: Float, cy: Float, cz: Float, radius: Float, thickness: Float, spokes: Int = 8) {
            val innerR = radius * 0.84f
            val halfT = thickness * 0.5f
            addBeam(MatId.TIMBER_DARK, cx - halfT * 1.4f, cy, cz, cx + halfT * 1.4f, cy, cz, radius * 0.20f, radius * 0.20f, 8, 0.80f, 0.70f, 0.56f)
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

        fun addFreightWagon(wx: Float, wz: Float, canvasR: Float, canvasG: Float, canvasB: Float, hasCanvasTop: Boolean) {
            val wy = gy(wx, wz)
            addShadowBlob(wx, wz, 2.5f, 2.1f)
            for (sx in floatArrayOf(wx - 1.12f, wx + 1.12f)) {
                addSpokedWheel(sx, wy + 0.60f, wz - 1.25f, 0.60f, 0.14f, 8)
                addSpokedWheel(sx, wy + 0.50f, wz + 1.25f, 0.50f, 0.14f, 8)
            }
            addBox(MatId.TIMBER_DARK, wx - 1.05f, wy + 0.76f, wz - 2.15f, wx + 1.05f, wy + 1.06f, wz + 2.05f, 0.66f, 0.50f, 0.34f)
            addBox(MatId.TIMBER_BARN, wx - 1.02f, wy + 1.06f, wz - 2.10f, wx + 1.02f, wy + 1.65f, wz + 1.35f, 0.84f, 0.68f, 0.48f)
            if (hasCanvasTop) {
                addHippedMansardRoof(MatId.CANVAS_COLOR, wx - 1.06f, wx + 1.06f, wz - 2.14f, wz + 1.42f, wy + 1.65f, wy + 2.72f, 0.42f, 0.25f, canvasR, canvasG, canvasB)
            } else {
                addBarrel(wx - 0.45f, wy + 1.06f, wz - 1.2f, 0.40f, 0.96f)
                addBarrel(wx + 0.45f, wy + 1.06f, wz - 1.2f, 0.40f, 0.96f)
                addCrate(wx, wy + 1.06f, wz + 0.15f, 1.35f, 1.05f, 1.15f)
            }
            addBeam(MatId.TIMBER_DARK, wx - 0.58f, wy + 0.92f, wz + 2.02f, wx - 0.55f, wy + 0.88f, wz + 3.45f, 0.055f, 0.045f, 5, 0.62f, 0.46f, 0.32f)
            addBeam(MatId.TIMBER_DARK, wx + 0.58f, wy + 0.92f, wz + 2.02f, wx + 0.55f, wy + 0.88f, wz + 3.45f, 0.055f, 0.045f, 5, 0.62f, 0.46f, 0.32f)
        }

        fun addJibCrane(cx: Float, cz: Float, height: Float, reach: Float, yawRad: Float, isSteel: Boolean) {
            val cy = gy(cx, cz)
            addShadowBlob(cx, cz, 2.2f, 2.2f)
            val mat = if (isSteel) MatId.CANVAS_COLOR else MatId.TIMBER_DARK
            val cr = if (isSteel) 0.24f else 0.64f
            val cg = if (isSteel) 0.28f else 0.48f
            val cb = if (isSteel) 0.34f else 0.32f
            // Heavy stone crane pedestal
            addBox(MatId.STONE_LIGHT, cx - 1.05f, cy - 0.25f, cz - 1.05f, cx + 1.05f, cy + 1.05f, cz + 1.05f, 0.86f, 0.84f, 0.80f)
            // Vertical mast
            addCylinder(mat, cx, cy + 1.00f, cz, 0.24f, 0.18f, height, 8, cr, cg, cb)
            // Angled jib boom & diagonal support strut
            val tipX = cx + cos(yawRad) * reach
            val tipZ = cz + sin(yawRad) * reach
            val tipY = cy + height + 1.65f
            addBeam(mat, cx, cy + height * 0.42f, cz, tipX, tipY, tipZ, 0.15f, 0.11f, 6, cr, cg, cb)
            addBeam(MatId.CANVAS_COLOR, cx, cy + height + 0.90f, cz, tipX, tipY, tipZ, 0.05f, 0.05f, 5, 0.20f, 0.22f, 0.26f)
            // Hanging hoist cable + suspended strapped wooden cargo crate!
            val crateY = cy + height * 0.40f
            addBeam(MatId.CANVAS_COLOR, tipX, tipY, tipZ, tipX, crateY + 1.15f, tipZ, 0.035f, 0.035f, 5, 0.26f, 0.24f, 0.22f)
            addCrate(tipX, crateY, tipZ, 1.30f, 1.10f, 1.20f, 0.90f, 0.74f, 0.48f)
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

        fun build(): WorldWarehouseData {
            for (b in buckets) {
                if (b.idxCount > 0) finishedChunks.add(toChunk(b))
            }
            return WorldWarehouseData(
                matChunks = finishedChunks,
                shadowVerts = shadowArr.copyOf(shadowSize),
                waterVerts = FloatArray(0)
            )
        }
    }

    // =========================================================================
    // 1. SMALL TIMBER WAREHOUSE ("소형 창고") — Compact 24m x 20m Cozy Timber Depot
    // =========================================================================
    fun buildSmallWarehouse(): WorldWarehouseData {
        val ox = WorldGeography.SMALL_WAREHOUSE_X
        val oz = WorldGeography.SMALL_WAREHOUSE_Z
        val mb = WarehouseMeshBuilder(ox, oz)

        // Compact packed-dirt & cobblestone freight yard
        mb.addTerrainPatch(MatId.DIRT_ROAD, CustomWorldMat.DIRT_ROAD, -12.4f, -10.4f, 12.4f, 10.4f, 6, 5, 0.040f, 0.25f, 0.94f, 0.88f, 0.78f)
        mb.addTerrainPatch(MatId.STONE_LIGHT, CustomWorldMat.NONE, -7.8f, -1.0f, 7.8f, 7.2f, 4, 3, 0.062f, 0.30f, 0.92f, 0.90f, 0.84f)

        // Main 1-story + attic loft half-timbered wooden depot (11.2m x 7.4m)
        val bz = -3.8f
        val by = mb.gy(0f, bz)
        mb.addShadowBlob(0f, bz, 7.2f, 5.2f)
        // Cobblestone foundation & raised wooden loading deck in front
        mb.addBox(MatId.STONE_LIGHT, -5.85f, by - 0.5f, bz - 3.9f, 5.85f, by + 0.72f, bz + 3.9f, 0.86f, 0.84f, 0.78f)
        mb.addBox(MatId.TIMBER_BARN, -5.8f, by - 0.1f, bz + 3.85f, 5.8f, by + 0.76f, bz + 5.75f, 0.84f, 0.68f, 0.48f)
        // Wooden loading steps
        mb.addBox(MatId.TIMBER_DARK, -1.6f, by + 0.02f, bz + 5.75f, 1.6f, by + 0.42f, bz + 6.45f, 0.72f, 0.56f, 0.38f)

        // Warm cream plaster walls + dark oak half-timber framing beams
        val wallTop = by + 4.35f
        mb.addBox(MatId.WALL_WARM, -5.6f, by + 0.72f, bz - 3.7f, 5.6f, wallTop, bz + 3.7f, 0.96f, 0.90f, 0.80f)
        for (px in floatArrayOf(-5.6f, -2.8f, 0f, 2.8f, 5.6f)) {
            mb.addBox(MatId.TIMBER_DARK, px - 0.16f, by + 0.72f, bz + 3.64f, px + 0.16f, wallTop + 0.06f, bz + 3.82f, 0.52f, 0.38f, 0.26f)
            mb.addBox(MatId.TIMBER_DARK, px - 0.16f, by + 0.72f, bz - 3.82f, px + 0.16f, wallTop + 0.06f, bz - 3.64f, 0.52f, 0.38f, 0.26f)
        }
        mb.addBox(MatId.TIMBER_DARK, -5.72f, by + 2.65f, bz - 3.80f, 5.72f, by + 2.90f, bz + 3.80f, 0.54f, 0.40f, 0.28f)
        // Wide open timber barn doors (recessed dark interior + twin swung-open oak doors)
        mb.addBox(MatId.CANVAS_COLOR, -1.85f, by + 0.74f, bz + 3.62f, 1.85f, by + 3.45f, bz + 3.76f, 0.18f, 0.14f, 0.12f)
        mb.addBox(MatId.TIMBER_BARN, -2.95f, by + 0.76f, bz + 3.74f, -1.88f, by + 3.42f, bz + 3.92f, 0.72f, 0.52f, 0.34f)
        mb.addBox(MatId.TIMBER_BARN, 1.88f, by + 0.76f, bz + 3.74f, 2.95f, by + 3.42f, bz + 3.92f, 0.72f, 0.52f, 0.34f)
        // Visible crates stacked right inside the open barn doors
        mb.addCrate(-0.75f, by + 0.76f, bz + 3.35f, 1.05f, 0.95f, 0.95f)
        mb.addCrate(0.65f, by + 0.76f, bz + 3.35f, 0.95f, 0.90f, 0.90f)

        // Steep Rustic Terracotta Clay-Tile Gable Roof + Attic Hoist Dormer & Suspended Grain Sack!
        val peakY = wallTop + 3.10f
        mb.addGableRoof(MatId.ROOF_TERRACOTTA, MatId.WALL_WARM, -5.6f, 5.6f, bz - 3.7f, bz + 3.7f, wallTop - 0.10f, peakY, 0.65f, 0.96f, 0.68f, 0.52f)
        // Projecting front attic hoist dormer with protruding oak pulley beam & suspended burlap sack!
        mb.addBox(MatId.WALL_WARM, -1.45f, wallTop + 0.1f, bz + 1.5f, 1.45f, wallTop + 2.35f, bz + 3.85f, 0.96f, 0.90f, 0.80f)
        mb.addBox(MatId.TIMBER_DARK, -0.82f, wallTop + 0.35f, bz + 3.80f, 0.82f, wallTop + 1.95f, bz + 3.96f, 0.44f, 0.30f, 0.20f)
        mb.addHippedMansardRoof(MatId.ROOF_TERRACOTTA, -1.70f, 1.70f, bz + 1.2f, bz + 4.35f, wallTop + 2.30f, wallTop + 3.15f, 0.75f, 0.45f, 0.96f, 0.66f, 0.50f)
        // Hoist beam + hanging rope + burlap grain sack
        mb.addBeam(MatId.TIMBER_DARK, 0f, wallTop + 2.25f, bz + 3.4f, 0f, wallTop + 2.25f, bz + 5.35f, 0.11f, 0.09f, 6, 0.56f, 0.40f, 0.26f)
        mb.addBeam(MatId.CANVAS_COLOR, 0f, wallTop + 2.20f, bz + 5.15f, 0f, by + 2.95f, bz + 5.15f, 0.03f, 0.03f, 5, 0.76f, 0.66f, 0.48f)
        mb.addGrainSack(0f, by + 2.15f, bz + 5.15f, 0.46f, 0.85f)

        // Side timber lean-to storage shed (East side) sheltering oak barrels & timber planks
        val sy = mb.gy(7.6f, bz)
        for (sz in floatArrayOf(bz - 2.6f, bz, bz + 2.6f)) {
            mb.addCylinder(MatId.TIMBER_DARK, 9.2f, sy - 0.1f, sz, 0.12f, 0.11f, 2.55f, 6, 0.62f, 0.46f, 0.30f)
        }
        mb.addQuad(MatId.ROOF_TERRACOTTA, 5.6f, by + 3.35f, bz + 2.95f, 9.55f, sy + 2.45f, bz + 2.95f, 9.55f, sy + 2.45f, bz - 2.95f, 5.6f, by + 3.35f, bz - 2.95f, 0f, 0f, 2f, 2f, 0.92f, 0.64f, 0.48f)
        for (bi in 0..3) {
            mb.addBarrel(7.2f + (bi % 2) * 1.05f, sy + 0.04f, bz - 1.5f + (bi / 2) * 1.25f, 0.42f, 1.02f)
        }

        // Yard Props: Neat Crate Stack, Grain Sacks & 2-Wheeled Hand-Barrow Cart
        val cy1 = mb.gy(-7.5f, 3.8f)
        mb.addCrate(-7.8f, cy1 + 0.04f, 3.6f, 1.25f, 1.05f, 1.20f)
        mb.addCrate(-6.3f, cy1 + 0.04f, 3.6f, 1.15f, 0.95f, 1.15f)
        mb.addCrate(-7.1f, cy1 + 1.06f, 3.6f, 1.10f, 0.90f, 1.05f)
        mb.addGrainSack(-8.2f, cy1 + 0.04f, 5.2f)
        mb.addGrainSack(-7.2f, cy1 + 0.04f, 5.4f)
        // 2-Wheeled Wooden Hand-Barrow Cart
        val hx = 5.4f; val hz = 5.0f; val hy2 = mb.gy(hx, hz)
        mb.addSpokedWheel(hx - 0.85f, hy2 + 0.48f, hz, 0.48f, 0.11f, 8)
        mb.addSpokedWheel(hx + 0.85f, hy2 + 0.48f, hz, 0.48f, 0.11f, 8)
        mb.addBox(MatId.TIMBER_BARN, hx - 0.78f, hy2 + 0.52f, hz - 1.15f, hx + 0.78f, hy2 + 1.05f, hz + 1.05f, 0.84f, 0.68f, 0.48f)
        mb.addGrainSack(hx - 0.25f, hy2 + 1.02f, hz - 0.35f, 0.38f, 0.72f)
        mb.addGrainSack(hx + 0.30f, hy2 + 1.02f, hz + 0.20f, 0.36f, 0.68f)

        // Rustic Wooden Post-and-Rail Yard Fence + South Gate Arch
        val fx = 12.0f; val fz = 10.0f
        fun postRail(x0: Float, z0: Float, x1: Float, z1: Float, segs: Int) {
            for (i in 0..segs) {
                val t = i.toFloat() / segs
                val px = x0 + (x1 - x0) * t; val pz = z0 + (z1 - z0) * t
                val py = mb.gy(px, pz)
                mb.addCylinder(MatId.PASTURE_TIMBER, px, py - 0.12f, pz, 0.11f, 0.10f, 1.32f, 6, 0.74f, 0.58f, 0.40f)
                if (i < segs) {
                    val nx = x0 + (x1 - x0) * ((i + 1f) / segs); val nz = z0 + (z1 - z0) * ((i + 1f) / segs)
                    val ny = mb.gy(nx, nz)
                    mb.addBeam(MatId.PASTURE_TIMBER, px, py + 0.96f, pz, nx, ny + 0.96f, nz, 0.06f, 0.06f, 5, 0.78f, 0.62f, 0.42f)
                    mb.addBeam(MatId.PASTURE_TIMBER, px, py + 0.50f, pz, nx, ny + 0.50f, nz, 0.055f, 0.055f, 5, 0.74f, 0.58f, 0.40f)
                }
            }
        }
        postRail(-fx, -fz, fx, -fz, 5)
        postRail(fx, -fz, fx, fz, 4)
        postRail(-fx, fz, -2.8f, fz, 2)
        postRail(2.8f, fz, fx, fz, 2)
        postRail(-fx, -fz, -fx, -2.2f, 2)
        postRail(-fx, 2.4f, -fx, fz, 2)

        return mb.build()
    }

    // =========================================================================
    // 2. MEDIUM BRICK TRADING WAREHOUSE ("중형 창고") — 33m x 27m 2-Story Store
    // =========================================================================
    fun buildMediumWarehouse(): WorldWarehouseData {
        val ox = WorldGeography.MEDIUM_WAREHOUSE_X
        val oz = WorldGeography.MEDIUM_WAREHOUSE_Z
        val mb = WarehouseMeshBuilder(ox, oz)

        // Cobblestone & timber-bordered trade courtyard
        mb.addTerrainPatch(MatId.STONE_LIGHT, CustomWorldMat.NONE, -16.8f, -13.8f, 16.8f, 13.8f, 7, 6, 0.044f, 0.24f, 0.88f, 0.85f, 0.80f)
        mb.addTerrainPatch(MatId.DIRT_ROAD, CustomWorldMat.DIRT_ROAD, -16.2f, 2.2f, 16.2f, 8.6f, 6, 2, 0.062f, 0.26f, 0.90f, 0.84f, 0.74f)

        // Main 2-Story Red-Brick & Half-Timber Merchant Storehouse (17.2m x 10.2m)
        val bz = -4.6f
        val by = mb.gy(0f, bz)
        mb.addShadowBlob(0f, bz, 10.6f, 6.8f)

        // Heavy sandstone plinth + elevated stone loading ramp across the front!
        mb.addBox(MatId.STONE_LIGHT, -8.8f, by - 0.6f, bz - 5.2f, 8.8f, by + 1.05f, bz + 5.2f, 0.88f, 0.86f, 0.82f)
        mb.addBox(MatId.STONE_LIGHT, -8.8f, by - 0.2f, bz + 5.15f, 8.8f, by + 1.08f, bz + 7.45f, 0.90f, 0.88f, 0.84f)
        // Twin timber-decked loading ramps leading onto the stone platform
        mb.addBox(MatId.TIMBER_BARN, -8.6f, by + 0.05f, bz + 7.45f, -5.8f, by + 0.56f, bz + 8.65f, 0.78f, 0.62f, 0.44f)
        mb.addBox(MatId.TIMBER_BARN, 5.8f, by + 0.05f, bz + 7.45f, 8.6f, by + 0.56f, bz + 8.65f, 0.78f, 0.62f, 0.44f)

        // Ground floor: rich Red Brick with sandstone corner quoins
        val midY = by + 4.45f
        val wallTop = by + 7.85f
        mb.addBox(MatId.WALL_BRICK, -8.6f, by + 1.05f, bz - 5.0f, 8.6f, midY, bz + 5.0f, 0.96f, 0.84f, 0.78f)
        // Upper floor: warm Anno 1800 half-timbered plaster story
        mb.addBox(MatId.WALL_CREAM, -8.6f, midY, bz - 5.0f, 8.6f, wallTop, bz + 5.0f, 0.98f, 0.94f, 0.88f)
        mb.addBox(MatId.STONE_LIGHT, -8.8f, midY - 0.16f, bz - 5.18f, 8.8f, midY + 0.18f, bz + 5.18f, 0.92f, 0.90f, 0.85f)
        // Vertical dark-oak timber framing beams across upper story
        for (tx in floatArrayOf(-8.55f, -5.7f, -2.85f, 0f, 2.85f, 5.7f, 8.55f)) {
            mb.addBox(MatId.TIMBER_DARK, tx - 0.16f, midY, bz + 4.92f, tx + 0.16f, wallTop + 0.08f, bz + 5.12f, 0.48f, 0.34f, 0.24f)
            mb.addBox(MatId.TIMBER_DARK, tx - 0.16f, midY, bz - 5.12f, tx + 0.16f, wallTop + 0.08f, bz - 4.92f, 0.48f, 0.34f, 0.24f)
        }
        // Twin Arched Ground-Floor Freight Portals + Upper Clerestory Windows
        for (px in floatArrayOf(-4.2f, 4.2f)) {
            mb.addBox(MatId.STONE_LIGHT, px - 2.05f, by + 1.05f, bz + 4.95f, px + 2.05f, by + 4.05f, bz + 5.22f, 0.92f, 0.90f, 0.86f)
            mb.addBox(MatId.CANVAS_COLOR, px - 1.72f, by + 1.05f, bz + 4.92f, px + 1.72f, by + 3.72f, bz + 5.26f, 0.16f, 0.13f, 0.12f)
            // Visible barrels & crates stacked right in the loading portals
            mb.addCrate(px - 0.85f, by + 1.08f, bz + 5.45f, 1.05f, 0.95f, 0.95f)
            mb.addBarrel(px + 0.75f, by + 1.08f, bz + 5.55f, 0.42f, 1.02f)
            // Upper loft shuttered hoist doors
            mb.addBox(MatId.TIMBER_DARK, px - 1.05f, midY + 0.55f, bz + 4.95f, px + 1.05f, wallTop - 0.55f, bz + 5.15f, 0.54f, 0.38f, 0.26f)
        }
        // Warm illuminated windows between portals
        for (wx in floatArrayOf(-7.1f, 0f, 7.1f)) {
            mb.addBox(MatId.CANVAS_COLOR, wx - 0.65f, midY + 0.85f, bz + 4.96f, wx + 0.65f, midY + 2.55f, bz + 5.14f, 0.96f, 0.88f, 0.62f)
        }

        // Steep Charcoal-Slate Pitched Roof + Twin Gable Hoist Dormers with Hanging Crates!
        val peakY = wallTop + 3.95f
        mb.addGableRoof(MatId.ROOF_SLATE, MatId.WALL_BRICK, -8.6f, 8.6f, bz - 5.0f, bz + 5.0f, wallTop - 0.12f, peakY, 0.72f, 0.86f, 0.88f, 0.94f, 0.90f, 0.78f, 0.72f)
        for (hx in floatArrayOf(-4.2f, 4.2f)) {
            mb.addBox(MatId.WALL_CREAM, hx - 1.65f, wallTop + 0.15f, bz + 2.2f, hx + 1.65f, wallTop + 2.85f, bz + 5.15f, 0.96f, 0.92f, 0.86f)
            mb.addBox(MatId.TIMBER_DARK, hx - 0.95f, wallTop + 0.45f, bz + 5.10f, hx + 0.95f, wallTop + 2.35f, bz + 5.26f, 0.42f, 0.30f, 0.20f)
            mb.addHippedMansardRoof(MatId.ROOF_SLATE, hx - 1.95f, hx + 1.95f, bz + 1.9f, bz + 5.65f, wallTop + 2.80f, wallTop + 3.85f, 0.85f, 0.55f, 0.84f, 0.86f, 0.92f)
            // Protruding iron-braced hoist jib & hanging wooden crate
            mb.addBeam(MatId.TIMBER_DARK, hx, wallTop + 2.65f, bz + 4.6f, hx, wallTop + 2.65f, bz + 6.75f, 0.12f, 0.10f, 6, 0.50f, 0.36f, 0.24f)
            mb.addBeam(MatId.CANVAS_COLOR, hx, wallTop + 2.60f, bz + 6.50f, hx, by + 4.35f, bz + 6.50f, 0.035f, 0.035f, 5, 0.24f, 0.24f, 0.26f)
            mb.addCrate(hx, by + 3.25f, bz + 6.50f, 1.15f, 1.05f, 1.05f, 0.92f, 0.76f, 0.48f)
        }

        // East Clerk's Tally Office Annex + Brick Chimney
        val ax = 11.2f; val ay = mb.gy(ax, bz - 0.5f)
        mb.addBox(MatId.WALL_BRICK, 8.6f, ay - 0.3f, bz - 3.6f, 13.8f, ay + 4.15f, bz + 2.6f, 0.94f, 0.82f, 0.76f)
        mb.addHippedMansardRoof(MatId.ROOF_SLATE, 8.5f, 14.2f, bz - 4.0f, bz + 3.0f, ay + 4.10f, ay + 5.75f, 1.1f, 1.1f, 0.84f, 0.86f, 0.92f)
        mb.addBox(MatId.CHIMNEY_BRICK, 12.2f, ay + 4.0f, bz - 2.8f, 13.3f, ay + 7.2f, bz - 1.7f, 0.88f, 0.74f, 0.68f)

        // West Covered Cargo Veranda with Dyed Cloth Bolts (Crimson, Cobalt, Saffron) & Spice Chests!
        val vx = -11.6f; val vy = mb.gy(vx, bz)
        for (vz in floatArrayOf(bz - 3.8f, bz, bz + 3.8f)) {
            mb.addCylinder(MatId.TIMBER_DARK, -14.2f, vy - 0.1f, vz, 0.15f, 0.13f, 3.15f, 6, 0.58f, 0.42f, 0.28f)
        }
        mb.addQuad(MatId.ROOF_BROWN, -14.6f, vy + 3.10f, bz + 4.2f, -8.6f, by + 4.25f, bz + 4.2f, -8.6f, by + 4.25f, bz - 4.2f, -14.6f, vy + 3.10f, bz - 4.2f, 0f, 0f, 2f, 3f, 0.84f, 0.66f, 0.52f)
        // Colorful bolts of trade fabric & spice crates under the veranda
        val clothCols = arrayOf(floatArrayOf(0.84f, 0.22f, 0.22f), floatArrayOf(0.22f, 0.44f, 0.82f), floatArrayOf(0.92f, 0.72f, 0.22f))
        for (ci in clothCols.indices) {
            mb.addBox(MatId.CANVAS_COLOR, -13.2f, vy + 0.06f + ci * 0.46f, bz - 2.6f, -10.4f, vy + 0.46f + ci * 0.46f, bz - 0.6f, clothCols[ci][0], clothCols[ci][1], clothCols[ci][2])
        }
        for (bi in 0..3) {
            mb.addBarrel(-12.8f + (bi % 2) * 1.2f, vy + 0.06f, bz + 1.0f + (bi / 2) * 1.25f, 0.45f, 1.08f)
        }

        // Swiveling Wooden Jib Cargo Crane (East Courtyard) + Covered Merchant Freight Wagon (South-West)
        mb.addJibCrane(10.6f, 6.4f, 5.2f, 3.8f, 2.65f, isSteel = false)
        mb.addFreightWagon(-9.2f, 7.6f, 0.90f, 0.84f, 0.72f, hasCanvasTop = true)

        // Organized Cargo Yard Pyramids (South-East)
        val cy2 = mb.gy(4.2f, 9.8f)
        mb.addCrate(3.4f, cy2 + 0.04f, 9.6f, 1.45f, 1.20f, 1.35f)
        mb.addCrate(5.1f, cy2 + 0.04f, 9.6f, 1.40f, 1.15f, 1.35f)
        mb.addCrate(4.25f, cy2 + 1.22f, 9.6f, 1.30f, 1.05f, 1.25f)
        mb.addBarrel(7.2f, cy2 + 0.04f, 9.4f, 0.45f, 1.08f)
        mb.addBarrel(8.3f, cy2 + 0.04f, 9.6f, 0.45f, 1.08f)
        mb.addBarrel(7.7f, cy2 + 0.04f, 10.5f, 0.45f, 1.08f)

        // Brick-Pillared Warehouse Perimeter Wall with West & North Trade Gateways
        val wx = 16.4f; val wz = 13.4f
        fun brickWall(x0: Float, z0: Float, x1: Float, z1: Float, bays: Int) {
            for (i in 0..bays) {
                val t = i.toFloat() / bays
                val px = x0 + (x1 - x0) * t; val pz = z0 + (z1 - z0) * t
                val py = mb.gy(px, pz)
                mb.addBox(MatId.WALL_BRICK, px - 0.42f, py - 0.18f, pz - 0.42f, px + 0.42f, py + 2.05f, pz + 0.42f, 0.92f, 0.80f, 0.74f)
                mb.addBox(MatId.STONE_LIGHT, px - 0.50f, py + 2.05f, pz - 0.50f, px + 0.50f, py + 2.26f, pz + 0.50f, 0.94f, 0.92f, 0.88f)
                if (i < bays) {
                    val nx = x0 + (x1 - x0) * ((i + 1f) / bays); val nz = z0 + (z1 - z0) * ((i + 1f) / bays)
                    val my = mb.gy((px + nx) * 0.5f, (pz + nz) * 0.5f)
                    mb.addBox(MatId.WALL_BRICK, minOf(px, nx) - 0.18f, my - 0.15f, minOf(pz, nz) - 0.18f, maxOf(px, nx) + 0.18f, my + 1.38f, maxOf(pz, nz) + 0.18f, 0.90f, 0.78f, 0.72f)
                }
            }
        }
        brickWall(-wx, -wz, -3.4f, -wz, 2)
        brickWall(3.4f, -wz, wx, -wz, 2)
        brickWall(wx, -wz, wx, wz, 4)
        brickWall(-wx, wz, wx, wz, 5)
        brickWall(-wx, -wz, -wx, 1.4f, 2)
        brickWall(-wx, 7.6f, -wx, wz, 1)

        return mb.build()
    }

    // =========================================================================
    // 3. LARGE IMPERIAL GRAND WAREHOUSE ("대형 창고") — 45m x 37m 3-Story Rail Depot
    // =========================================================================
    fun buildLargeWarehouse(): WorldWarehouseData {
        val ox = WorldGeography.LARGE_WAREHOUSE_X
        val oz = WorldGeography.LARGE_WAREHOUSE_Z
        val mb = WarehouseMeshBuilder(ox, oz)

        // Expansive Dressed-Cobblestone Imperial Logistics Plaza
        mb.addTerrainPatch(MatId.STONE_LIGHT, CustomWorldMat.NONE, -22.6f, -18.6f, 22.6f, 18.6f, 9, 8, 0.045f, 0.22f, 0.86f, 0.84f, 0.80f)
        mb.addTerrainPatch(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, -18.0f, -1.5f, 18.0f, 12.5f, 7, 4, 0.068f, 0.26f, 0.92f, 0.90f, 0.86f)

        // =====================================================================
        // A. MONUMENTAL 3-STORY IMPERIAL BRICK & IRON MAIN HALL + TWIN WINGS
        // =====================================================================
        val hCz = -7.6f
        val hy = mb.gy(0f, hCz)
        val mainHalfW = 13.4f; val mainHalfD = 6.2f
        mb.addShadowBlob(0f, hCz, mainHalfW + 3.4f, mainHalfD + 3.2f)

        // Heavy dressed limestone plinth + wide elevated freight platform across entire frontage
        mb.addBox(MatId.STONE_LIGHT, -mainHalfW - 0.5f, hy - 0.7f, hCz - mainHalfD - 0.5f, mainHalfW + 0.5f, hy + 1.35f, hCz + mainHalfD + 0.5f, 0.90f, 0.88f, 0.84f)
        mb.addBox(MatId.STONE_LIGHT, -mainHalfW - 0.5f, hy - 0.3f, hCz + mainHalfD + 0.45f, mainHalfW + 0.5f, hy + 1.38f, hCz + mainHalfD + 3.25f, 0.92f, 0.90f, 0.86f)

        // 3-Story Deep Red-Brick Industrial Main Depot Hall (height = 11.4m above plinth!)
        val floor2Y = hy + 5.15f
        val floor3Y = hy + 8.65f
        val wallTop = hy + 12.15f
        mb.addBox(MatId.WALL_BRICK, -mainHalfW, hy + 1.35f, hCz - mainHalfD, mainHalfW, wallTop, hCz + mainHalfD, 0.95f, 0.80f, 0.74f)
        // Dressed limestone horizontal stringcourses & grand upper entablature
        mb.addBox(MatId.STONE_LIGHT, -mainHalfW - 0.24f, floor2Y - 0.16f, hCz - mainHalfD - 0.24f, mainHalfW + 0.24f, floor2Y + 0.22f, hCz + mainHalfD + 0.24f, 0.94f, 0.92f, 0.88f)
        mb.addBox(MatId.STONE_LIGHT, -mainHalfW - 0.24f, floor3Y - 0.14f, hCz - mainHalfD - 0.24f, mainHalfW + 0.24f, floor3Y + 0.18f, hCz + mainHalfD + 0.24f, 0.94f, 0.92f, 0.88f)
        mb.addBox(MatId.STONE_LIGHT, -mainHalfW - 0.38f, wallTop - 0.28f, hCz - mainHalfD - 0.38f, mainHalfW + 0.38f, wallTop + 0.34f, hCz + mainHalfD + 0.38f, 0.96f, 0.94f, 0.90f)
        // Rhythmic heavy brick pilasters dividing the facade into 6 structural bays
        for (px in floatArrayOf(-13.3f, -8.8f, -4.4f, 4.4f, 8.8f, 13.3f)) {
            mb.addBox(MatId.STONE_LIGHT, px - 0.42f, hy + 1.35f, hCz + mainHalfD - 0.1f, px + 0.42f, wallTop, hCz + mainHalfD + 0.32f, 0.92f, 0.90f, 0.86f)
            mb.addBox(MatId.STONE_LIGHT, px - 0.42f, hy + 1.35f, hCz - mainHalfD - 0.32f, px + 0.42f, wallTop, hCz - mainHalfD + 0.1f, 0.88f, 0.86f, 0.82f)
        }

        // Triple Grand Arched Ground-Floor Freight Portals + 2nd & 3rd Floor Industrial Windows
        for (bx in floatArrayOf(-6.6f, 0f, 6.6f)) {
            mb.addBox(MatId.STONE_LIGHT, bx - 2.35f, hy + 1.35f, hCz + mainHalfD - 0.04f, bx + 2.35f, hy + 4.78f, hCz + mainHalfD + 0.28f, 0.94f, 0.92f, 0.88f)
            mb.addBox(MatId.CANVAS_COLOR, bx - 1.92f, hy + 1.35f, hCz + mainHalfD - 0.04f, bx + 1.92f, hy + 4.38f, hCz + mainHalfD + 0.32f, 0.14f, 0.12f, 0.12f)
            // Stacked cargo right at the portal mouths
            mb.addCrate(bx - 0.95f, hy + 1.38f, hCz + mainHalfD + 0.95f, 1.15f, 1.05f, 1.05f)
            mb.addBarrel(bx + 0.88f, hy + 1.38f, hCz + mainHalfD + 1.05f, 0.44f, 1.08f)
        }
        for (wx in floatArrayOf(-11.0f, -6.6f, -2.2f, 2.2f, 6.6f, 11.0f)) {
            for (fy in floatArrayOf(floor2Y + 0.55f, floor3Y + 0.52f)) {
                mb.addBox(MatId.CANVAS_COLOR, wx - 0.95f, fy, hCz + mainHalfD + 0.02f, wx + 0.95f, fy + 2.25f, hCz + mainHalfD + 0.18f, 0.95f, 0.88f, 0.64f)
                mb.addBox(MatId.CANVAS_COLOR, wx - 0.95f, fy, hCz - mainHalfD - 0.18f, wx + 0.95f, fy + 2.25f, hCz - mainHalfD - 0.02f, 0.92f, 0.85f, 0.62f)
            }
        }

        // Grand Imperial Slate Mansard Roof + Continuous Raised Ridge Skylight Monitor
        val roofPeak = wallTop + 4.25f
        mb.addHippedMansardRoof(MatId.ROOF_SLATE, -mainHalfW - 0.65f, mainHalfW + 0.65f, hCz - mainHalfD - 0.65f, hCz + mainHalfD + 0.65f, wallTop + 0.25f, roofPeak, 2.8f, 2.4f, 0.78f, 0.82f, 0.90f, custom = CustomWorldMat.PALACE_MANSARD)
        // Continuous Industrial Clerestory Skylight Monitor running along roof ridge
        mb.addBox(MatId.CANVAS_COLOR, -9.8f, roofPeak - 0.05f, hCz - 1.55f, 9.8f, roofPeak + 1.55f, hCz + 1.55f, 0.84f, 0.92f, 0.96f)
        mb.addHippedMansardRoof(MatId.ROOF_COPPER, -10.2f, 10.2f, hCz - 1.85f, hCz + 1.85f, roofPeak + 1.52f, roofPeak + 2.45f, 1.2f, 0.95f, 0.36f, 0.62f, 0.58f)

        // Towering Central Brick & Copper Dispatch Clock Tower (Unmistakable Grand Depot Landmark!)
        val twHalf = 3.15f
        val twTop = roofPeak + 5.85f
        mb.addBox(MatId.WALL_BRICK, -twHalf, wallTop - 0.4f, hCz - twHalf, twHalf, twTop, hCz + twHalf, 0.96f, 0.82f, 0.76f)
        mb.addBox(MatId.STONE_LIGHT, -twHalf - 0.24f, twTop - 0.35f, hCz - twHalf - 0.24f, twHalf + 0.24f, twTop + 0.32f, hCz + twHalf + 0.24f, 0.96f, 0.94f, 0.90f)
        // 4 Illuminated Gold-Rimmed Dispatch Clock Faces
        val clockY = twTop - 1.65f
        mb.addBox(MatId.CANVAS_COLOR, -1.25f, clockY - 1.25f, hCz + twHalf, 1.25f, clockY + 1.25f, hCz + twHalf + 0.18f, 0.98f, 0.96f, 0.88f)
        mb.addBox(MatId.CANVAS_COLOR, -1.25f, clockY - 1.25f, hCz - twHalf - 0.18f, 1.25f, clockY + 1.25f, hCz - twHalf, 0.98f, 0.96f, 0.88f)
        mb.addBox(MatId.CANVAS_COLOR, twHalf, clockY - 1.25f, hCz - 1.25f, twHalf + 0.18f, clockY + 1.25f, hCz + 1.25f, 0.98f, 0.96f, 0.88f)
        mb.addBox(MatId.CANVAS_COLOR, -twHalf - 0.18f, clockY - 1.25f, hCz - 1.25f, -twHalf, clockY + 1.25f, hCz + 1.25f, 0.98f, 0.96f, 0.88f)
        // Clock hands on front face
        mb.addBox(MatId.CANVAS_COLOR, -0.08f, clockY - 0.08f, hCz + twHalf + 0.18f, 0.08f, clockY + 0.92f, hCz + twHalf + 0.24f, 0.14f, 0.14f, 0.18f)
        mb.addBox(MatId.CANVAS_COLOR, -0.08f, clockY - 0.08f, hCz + twHalf + 0.18f, 0.74f, clockY + 0.08f, hCz + twHalf + 0.24f, 0.14f, 0.14f, 0.18f)
        // Verdigris Copper Pyramidal Tower Roof & Golden Finial Spire
        mb.addHippedMansardRoof(MatId.ROOF_COPPER, -twHalf - 0.45f, twHalf + 0.45f, hCz - twHalf - 0.45f, hCz + twHalf + 0.45f, twTop + 0.28f, twTop + 3.85f, 2.85f, 2.85f, 0.38f, 0.68f, 0.60f)
        mb.addCylinder(MatId.CANVAS_COLOR, 0f, twTop + 3.75f, hCz, 0.22f, 0.05f, 2.25f, 6, 0.95f, 0.78f, 0.30f, custom = CustomWorldMat.PALACE_GOLD)

        // Twin Projecting 2-Story Side Wing Halls (Forming Stately U-Shaped Freight Courtyard!)
        for (side in floatArrayOf(-1f, 1f)) {
            val wCx = side * 14.8f; val wCz = 1.6f
            val wy = mb.gy(wCx, wCz)
            mb.addShadowBlob(wCx, wCz, 4.6f, 5.8f)
            mb.addBox(MatId.STONE_LIGHT, wCx - 3.6f, wy - 0.5f, wCz - 4.8f, wCx + 3.6f, wy + 1.05f, wCz + 4.8f, 0.90f, 0.88f, 0.84f)
            mb.addBox(MatId.WALL_BRICK, wCx - 3.4f, wy + 1.05f, wCz - 4.6f, wCx + 3.4f, wy + 7.25f, wCz + 4.6f, 0.94f, 0.80f, 0.74f)
            mb.addBox(MatId.STONE_LIGHT, wCx - 3.55f, wy + 4.15f, wCz - 4.75f, wCx + 3.55f, wy + 4.42f, wCz + 4.75f, 0.94f, 0.92f, 0.88f)
            mb.addHippedMansardRoof(MatId.ROOF_SLATE, wCx - 3.85f, wCx + 3.85f, wCz - 5.05f, wCz + 5.05f, wy + 7.20f, wy + 9.95f, 1.55f, 1.75f, 0.80f, 0.84f, 0.92f)
            // Inward-facing arched loading bays
            val innerX = wCx - side * 3.42f
            mb.addBox(MatId.CANVAS_COLOR, innerX - 0.14f, wy + 1.05f, wCz - 1.65f, innerX + 0.14f, wy + 3.85f, wCz + 1.65f, 0.14f, 0.12f, 0.12f)
            mb.addBox(MatId.CANVAS_COLOR, innerX - 0.12f, wy + 4.85f, wCz - 1.15f, innerX + 0.12f, wy + 6.55f, wCz + 1.15f, 0.94f, 0.86f, 0.62f)
        }

        // =====================================================================
        // B. NARROW-GAUGE IRON FREIGHT RAIL SPUR & 2 LOADED FLATCAR WAGONS!
        // =====================================================================
        val railZ = 4.6f
        for (rz in floatArrayOf(railZ - 0.68f, railZ + 0.68f)) {
            val ryL = mb.gy(-16.5f, rz) + 0.16f
            val ryR = mb.gy(16.5f, rz) + 0.16f
            mb.addBeam(MatId.CANVAS_COLOR, -16.5f, ryL, rz, 16.5f, ryR, rz, 0.065f, 0.065f, 6, 0.34f, 0.38f, 0.44f)
        }
        // Timber railway crossties
        var tieX = -16.0f
        while (tieX <= 16.0f) {
            val ty = mb.gy(tieX, railZ)
            mb.addBox(MatId.TIMBER_DARK, tieX - 0.14f, ty + 0.04f, railZ - 1.02f, tieX + 0.14f, ty + 0.14f, railZ + 1.02f, 0.46f, 0.34f, 0.24f)
            tieX += 1.05f
        }
        // 2 Heavy Iron-Wheeled Freight Flatcars on the Spur!
        for (carIdx in 0..1) {
            val fcx = if (carIdx == 0) -5.4f else 4.8f
            val fcy = mb.gy(fcx, railZ) + 0.16f
            // 4 Cast-iron rail wheels
            for (wx in floatArrayOf(fcx - 1.55f, fcx + 1.55f)) {
                for (wz in floatArrayOf(railZ - 0.68f, railZ + 0.68f)) {
                    mb.addCylinder(MatId.CANVAS_COLOR, wx, fcy, wz, 0.34f, 0.34f, 0.14f, 8, 0.22f, 0.24f, 0.28f)
                }
            }
            // Steel-bound oak flatcar bed
            mb.addBox(MatId.CANVAS_COLOR, fcx - 2.45f, fcy + 0.36f, railZ - 1.12f, fcx + 2.45f, fcy + 0.62f, railZ + 1.12f, 0.26f, 0.28f, 0.32f)
            mb.addBox(MatId.TIMBER_BARN, fcx - 2.38f, fcy + 0.62f, railZ - 1.05f, fcx + 2.38f, fcy + 0.80f, railZ + 1.05f, 0.78f, 0.62f, 0.44f)
            if (carIdx == 0) {
                // Car 1: Bound imperial trade chests & strapped crates
                mb.addCrate(fcx - 1.15f, fcy + 0.80f, railZ, 1.55f, 1.25f, 1.55f, 0.88f, 0.70f, 0.44f)
                mb.addCrate(fcx + 0.95f, fcy + 0.80f, railZ, 1.65f, 1.15f, 1.50f, 0.82f, 0.66f, 0.42f)
                mb.addCrate(fcx - 0.10f, fcy + 2.02f, railZ, 1.35f, 1.00f, 1.25f, 0.92f, 0.76f, 0.48f)
            } else {
                // Car 2: Stacked steel ingots, oak hogshead barrels & royal-blue tarped cargo
                for (bi in -1..1) {
                    mb.addBarrel(fcx - 1.1f + bi * 0.92f, fcy + 0.80f, railZ - 0.35f, 0.40f, 1.05f)
                }
                mb.addBox(MatId.CANVAS_COLOR, fcx + 0.25f, fcy + 0.80f, railZ - 0.88f, fcx + 2.15f, fcy + 2.15f, railZ + 0.88f, 0.20f, 0.36f, 0.68f)
            }
        }

        // =====================================================================
        // C. TWIN HEAVY STEEL GANTRY/JIB CRANES, FREIGHT DRAYS & CARGO PYRAMIDS
        // =====================================================================
        mb.addJibCrane(-8.4f, 10.6f, 6.8f, 4.6f, -0.75f, isSteel = true)
        mb.addJibCrane(8.4f, 10.6f, 6.8f, 4.6f, -2.35f, isSteel = true)

        // 2 Large 4-Wheeled Freight Drays in the South Courtyard
        mb.addFreightWagon(-14.6f, 12.6f, 0.22f, 0.38f, 0.68f, hasCanvasTop = true)
        mb.addFreightWagon(14.8f, 12.6f, 0.88f, 0.82f, 0.70f, hasCanvasTop = false)

        // Towering Central-South Strapped Crate & Barrel Cargo Pyramids
        val pyY = mb.gy(0f, 13.8f)
        for (xi in -2..2) {
            mb.addCrate(xi * 1.55f, pyY + 0.04f, 13.8f, 1.42f, 1.22f, 1.38f)
        }
        for (xi in -1..1) {
            mb.addCrate(xi * 1.52f, pyY + 1.28f, 13.8f, 1.38f, 1.15f, 1.30f, 0.90f, 0.74f, 0.48f)
        }
        mb.addCrate(0f, pyY + 2.45f, 13.8f, 1.28f, 1.05f, 1.20f, 0.94f, 0.78f, 0.50f)

        // =====================================================================
        // D. MONUMENTAL IMPERIAL BRICK PERIMETER WALLS & ARCHED GATEHOUSES
        // =====================================================================
        val px = 22.0f; val pz = 18.0f
        fun imperialWall(x0: Float, z0: Float, x1: Float, z1: Float, bays: Int) {
            for (i in 0..bays) {
                val t = i.toFloat() / bays
                val cx = x0 + (x1 - x0) * t; val cz = z0 + (z1 - z0) * t
                val cy = mb.gy(cx, cz)
                mb.addBox(MatId.WALL_BRICK, cx - 0.50f, cy - 0.20f, cz - 0.50f, cx + 0.50f, cy + 2.65f, cz + 0.50f, 0.92f, 0.78f, 0.72f)
                mb.addBox(MatId.STONE_LIGHT, cx - 0.60f, cy + 2.65f, cz - 0.60f, cx + 0.60f, cy + 2.92f, cz + 0.60f, 0.94f, 0.92f, 0.88f)
                if (i < bays) {
                    val nx = x0 + (x1 - x0) * ((i + 1f) / bays); val nz = z0 + (z1 - z0) * ((i + 1f) / bays)
                    val my = mb.gy((cx + nx) * 0.5f, (cz + nz) * 0.5f)
                    mb.addBox(MatId.WALL_BRICK, minOf(cx, nx) - 0.22f, my - 0.18f, minOf(cz, nz) - 0.22f, maxOf(cx, nx) + 0.22f, my + 1.85f, maxOf(cz, nz) + 0.22f, 0.90f, 0.76f, 0.70f)
                }
            }
        }
        imperialWall(-px, -pz, -4.2f, -pz, 3)   // North-West
        imperialWall(4.2f, -pz, px, -pz, 3)     // North-East
        imperialWall(px, -pz, px, pz, 5)        // East
        imperialWall(-px, pz, px, pz, 6)        // South
        imperialWall(-px, -pz, -px, -4.0f, 2)   // West-North
        imperialWall(-px, 4.2f, -px, pz, 2)     // West-South

        // Grand West Logistics Archway Gatehouse (connecting directly to Medium/Small Warehouses!)
        val wgy = mb.gy(-px, 0.1f)
        for (gz in floatArrayOf(-4.0f, 4.2f)) {
            mb.addBox(MatId.WALL_BRICK, -px - 0.95f, wgy - 0.25f, gz - 0.95f, -px + 0.95f, wgy + 5.15f, gz + 0.95f, 0.94f, 0.80f, 0.74f)
            mb.addBox(MatId.STONE_LIGHT, -px - 1.08f, wgy + 5.15f, gz - 1.08f, -px + 1.08f, wgy + 5.50f, gz + 1.08f, 0.96f, 0.94f, 0.90f)
            mb.addCylinder(MatId.CANVAS_COLOR, -px, wgy + 5.50f, gz, 0.18f, 0.28f, 0.65f, 6, 1.0f, 0.90f, 0.54f)
        }
        mb.addBox(MatId.STONE_LIGHT, -px - 0.75f, wgy + 4.35f, -4.0f, -px + 0.75f, wgy + 5.25f, 4.2f, 0.94f, 0.92f, 0.88f)
        mb.addBox(MatId.CANVAS_COLOR, -px - 0.84f, wgy + 4.55f, -1.9f, -px + 0.84f, wgy + 5.05f, 2.1f, 0.88f, 0.72f, 0.28f, custom = CustomWorldMat.PALACE_GOLD)

        // North Highway Logistics Gate Pillars
        val ngy = mb.gy(0f, -pz)
        for (gx in floatArrayOf(-4.2f, 4.2f)) {
            mb.addBox(MatId.WALL_BRICK, gx - 0.85f, ngy - 0.25f, -pz - 0.85f, gx + 0.85f, ngy + 4.55f, -pz + 0.85f, 0.94f, 0.80f, 0.74f)
            mb.addCylinder(MatId.CANVAS_COLOR, gx, ngy + 4.55f, -pz, 0.16f, 0.24f, 0.56f, 6, 1.0f, 0.90f, 0.54f)
        }

        return mb.build()
    }

    // =========================================================================
    // LIVING ANIMATED WAREHOUSE PORTERS & TALLY CLERKS (1.76m Photorealistic)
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

    fun buildWarehouseWorkerUnitMesh(): WarehouseWorkerUnitMesh {
        val body = DynPartBuf()
        val coat = DynPartBuf()
        val metal = DynPartBuf()

        val skinR = 0.88f; val skinG = 0.70f; val skinB = 0.56f
        val bootR = 0.24f; val bootG = 0.17f; val bootB = 0.12f
        val trouserR = 0.30f; val trouserG = 0.28f; val trouserB = 0.25f

        // Bone 0: Heavy Work Boots & Trousers
        for (side in floatArrayOf(1f, -1f)) {
            val lx = side * 0.106f
            body.sphere(lx, 0.045f, 0.045f, 0.058f, 0.045f, 0.114f, 4, 7, 0, bootR, bootG, bootB)
            body.loft(
                arrayOf(
                    floatArrayOf(lx, 0.05f, 0f, 0.056f, 0.062f),
                    floatArrayOf(lx, 0.45f, 0f, 0.072f, 0.076f),
                    floatArrayOf(lx * 0.85f, 0.89f, 0f, 0.094f, 0.096f)
                ),
                8, 0, trouserR, trouserG, trouserB
            )
        }

        // Bone 1: Warehouse Worker Shirt (coatVerts), Canvas Apron, Head & Flat Cap
        coat.loft(
            arrayOf(
                floatArrayOf(0f, 0.82f, 0f, 0.184f, 0.134f),
                floatArrayOf(0f, 1.06f, 0.006f, 0.194f, 0.142f),
                floatArrayOf(0f, 1.26f, 0.014f, 0.222f, 0.150f),
                floatArrayOf(0f, 1.40f, 0.008f, 0.234f, 0.140f),
                floatArrayOf(0f, 1.45f, 0.002f, 0.142f, 0.108f)
            ),
            12, 1, 0.94f, 0.94f, 0.94f
        )
        // Heavy khaki canvas apron front
        body.box(-0.15f, 0.56f, 0.125f, 0.15f, 1.24f, 0.165f, 1, 0.72f, 0.62f, 0.46f)
        body.loft(
            arrayOf(
                floatArrayOf(0f, 1.43f, 0.006f, 0.058f, 0.060f),
                floatArrayOf(0f, 1.52f, 0.008f, 0.054f, 0.056f)
            ),
            8, 1, skinR * 0.95f, skinG * 0.94f, skinB * 0.92f
        )
        body.sphere(0f, 1.615f, 0.010f, 0.095f, 0.112f, 0.105f, 6, 10, 1, skinR, skinG, skinB)
        body.sphere(0f, 1.602f, 0.114f, 0.017f, 0.025f, 0.021f, 3, 5, 1, skinR, skinG * 0.96f, skinB * 0.94f)
        for (es in floatArrayOf(1f, -1f)) {
            body.sphere(es * 0.035f, 1.625f, 0.095f, 0.015f, 0.011f, 0.009f, 3, 5, 1, 0.96f, 0.96f, 0.95f)
            metal.sphere(es * 0.035f, 1.625f, 0.102f, 0.008f, 0.008f, 0.006f, 3, 5, 1, 0.12f, 0.10f, 0.10f)
        }
        // Classic 19th-century Porter's Flat Newsboy Cap
        body.sphere(0f, 1.705f, -0.005f, 0.108f, 0.052f, 0.118f, 4, 8, 1, 0.28f, 0.26f, 0.24f)
        body.box(-0.088f, 1.672f, 0.065f, 0.088f, 1.696f, 0.155f, 1, 0.24f, 0.22f, 0.20f)

        // Bone 2 (Left Arm) & Bone 3 (Right Arm holding Wooden Tally Clipboard / Crate Handle)
        for (idx in 0 until 2) {
            val isLeft = (idx == 0)
            val bone = if (isLeft) 2 else 3
            val ax = if (isLeft) 0.224f else -0.224f
            coat.sphere(ax, 1.368f, 0.005f, 0.068f, 0.068f, 0.068f, 4, 7, bone, 0.94f, 0.94f, 0.94f)
            coat.loft(
                arrayOf(
                    floatArrayOf(ax, 1.35f, 0.005f, 0.064f, 0.066f),
                    floatArrayOf(ax * 1.05f, 1.18f, 0.014f, 0.056f, 0.058f)
                ),
                8, bone, 0.92f, 0.92f, 0.92f
            )
            body.loft(
                arrayOf(
                    floatArrayOf(ax * 1.05f, 1.18f, 0.014f, 0.050f, 0.052f),
                    floatArrayOf(ax * 1.08f, 0.92f, 0.042f, 0.044f, 0.046f)
                ),
                7, bone, skinR, skinG, skinB
            )
            body.sphere(ax * 1.10f, 0.865f, 0.052f, 0.036f, 0.054f, 0.042f, 4, 6, bone, skinR, skinG, skinB)
        }
        // Small wooden shipping parcel / ledger clipboard in right hand
        val px = -0.245f; val py = 0.86f; val pz = 0.08f
        body.box(px - 0.03f, py - 0.08f, pz - 0.04f, px + 0.03f, py + 0.14f, pz + 0.24f, 3, 0.72f, 0.56f, 0.36f)
        metal.box(px - 0.02f, py + 0.10f, pz + 0.05f, px + 0.02f, py + 0.16f, pz + 0.15f, 3, 0.86f, 0.76f, 0.34f)

        return WarehouseWorkerUnitMesh(body.toArray(), coat.toArray(), metal.toArray())
    }

    fun buildWarehouseWorkerActors(): List<WarehouseWorkerActor> = listOf(
        // 2 Workers at Small Warehouse ("소형 창고")
        WarehouseWorkerActor(WarehouseTier.SMALL, WarehouseWorkerRole.CRATE_LOADER, -4.4f, 3.8f, 0.2f, 0.76f, 0.44f, 0.24f, 0.4f, 0),
        WarehouseWorkerActor(WarehouseTier.SMALL, WarehouseWorkerRole.CARGO_HAULER, 2.5f, 4.2f, 0f, 0.32f, 0.52f, 0.38f, 1.6f, 0),

        // 3 Workers at Medium Warehouse ("중형 창고")
        WarehouseWorkerActor(WarehouseTier.MEDIUM, WarehouseWorkerRole.TALLY_CLERK, 3.8f, 4.2f, PI.toFloat(), 0.24f, 0.38f, 0.64f, 0.2f, 0),
        WarehouseWorkerActor(WarehouseTier.MEDIUM, WarehouseWorkerRole.CRATE_LOADER, -4.6f, 4.6f, -0.25f, 0.74f, 0.30f, 0.24f, 1.8f, 0),
        WarehouseWorkerActor(WarehouseTier.MEDIUM, WarehouseWorkerRole.CARGO_HAULER, 0.0f, 5.4f, 0f, 0.46f, 0.54f, 0.34f, 0.9f, 1),

        // 5 Workers at Large Imperial Warehouse ("대형 창고")
        WarehouseWorkerActor(WarehouseTier.LARGE, WarehouseWorkerRole.TALLY_CLERK, -2.5f, 1.2f, PI.toFloat(), 0.22f, 0.34f, 0.58f, 0.5f, 0),
        WarehouseWorkerActor(WarehouseTier.LARGE, WarehouseWorkerRole.CRATE_LOADER, 6.4f, 1.2f, 0.15f, 0.78f, 0.52f, 0.22f, 2.0f, 0),
        WarehouseWorkerActor(WarehouseTier.LARGE, WarehouseWorkerRole.CRATE_LOADER, -8.8f, 7.6f, 0.30f, 0.68f, 0.28f, 0.24f, 1.1f, 0),
        WarehouseWorkerActor(WarehouseTier.LARGE, WarehouseWorkerRole.CARGO_HAULER, -4.0f, 8.2f, 0f, 0.34f, 0.50f, 0.42f, 0.0f, 2),
        WarehouseWorkerActor(WarehouseTier.LARGE, WarehouseWorkerRole.CARGO_HAULER, 4.0f, 8.2f, 0f, 0.58f, 0.42f, 0.30f, 2.7f, 3)
    )
}
