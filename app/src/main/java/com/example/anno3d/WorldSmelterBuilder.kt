package com.example.anno3d

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Photorealistic, Ultra-Detailed 19th-Century Victorian Industrial Smelter & Iron Foundry
 * ("아노 제련소") placed on the western iron-rich foothill shelf of Aurelia
 * (SMELTER_X = -152, SMELTER_Z = -48).
 *
 * Uses dedicated seamless PBR foundry textures (`SMELTER_BRICK`, `SMELTER_IRON`, `SMELTER_MOLTEN`)
 * alongside `MARKET_COBBLESTONE`, `PALACE_LIMESTONE`, `PALACE_MANSARD`, `PALACE_GOLD`, and
 * `STABLE_SAND` for lifelike industrial realism while keeping total height strictly below Town Hall:
 *  - Soot-weathered cobblestone courtyard (`MARKET_COBBLESTONE`) & dressed limestone casting aprons
 *  - Brick & limestone perimeter compound wall with wrought-iron spear-picket fencing & grand
 *    Victorian riveted steel-truss South Gatehouse Arch with glowing foundry lanterns
 *  - Main Smelter Foundry Hall in aged `SMELTER_BRICK` with `PALACE_LIMESTONE` plinth/quoins,
 *    voussoir arched multi-pane iron foundry windows, heavy sliding riveted steel blast doors,
 *    iron tie-rod stars, slate roof (`PALACE_MANSARD`), and glowing clerestory louver monitor
 *  - Monumental Twin Tapered Brick Smokestacks (East 17.5m, West 15.4m unscaled; scaled by 0.65 ->
 *    11.4m & 10.0m, strictly below Town Hall!) with octagonal limestone pedestals, riveted iron
 *    tension hoops, bolted steeplejack iron ladders, corbeled crowns, and riveted flue ductwork
 *  - Central Victorian Blast Furnace with octagonal limestone hearth, riveted cast-iron stack,
 *    circular hot-blast bustle pipe with 6 radial tuyere nozzles, adjacent Cowper Hot-Blast
 *    Regenerative Stove & downcomer gas pipe, pleated leather-and-oak blast bellows with rocking
 *    beam, blazing molten tapping arch, refractory runner channel, and 14 glowing pig-iron molds
 *  - West Timber-Cribbed Raw Ore Bunkers (hematite iron ore, anthracite coal, limestone flux),
 *    narrow-gauge steel railway, inclined skip-hoist charging trestle with headframe sheave pulley,
 *    and 2 riveted V-body tipping steel minecarts
 *  - East Open-Sided Casting & Forging Pavilion with geared swivel crucible jib crane pouring a
 *    live molten steel stream into a bolted casting flask, stone quenching trough with water &
 *    tongs, 2 forged London-pattern anvils with red-hot iron billets & tool racks, chamfered
 *    steel/pig-iron/bronze ingot pyramids, and a heavy 4-wheeled ingot dray wagon
 *  - 8 animated Smelter Workers (Stokers, Forgers, Haulers) with leather aprons & foundry tools.
 */
data class WorldSmelterData(
    val matChunks: List<WorldMatChunk>,
    val shadowVerts: FloatArray,
    val waterVerts: FloatArray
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
    val phaseOffset: Float,
    val loopIndex: Int,
    val shirtR: Float,
    val shirtG: Float,
    val shirtB: Float
)

data class SmelterWorkerUnitMesh(
    val bodyVerts: FloatArray,
    val coatVerts: FloatArray,
    val metalVerts: FloatArray
)

object WorldSmelterBuilder {

    private const val TWO_PI = (PI * 2.0).toFloat()
    private const val MAX_VERTS_PER_CHUNK = 60000

    fun renderedTerrainY(wx: Float, wz: Float): Float =
        WorldMilitaryBarracksBuilder.renderedTerrainY(wx, wz)

    private class SmelterMeshBuilder(
        val ox: Float,
        val oz: Float
    ) {
        private val s = WorldGeography.OUTER_LANDMARK_SCALE
        val baseY = renderedTerrainY(ox, oz)

        fun gy(lx: Float, lz: Float): Float = (renderedTerrainY(ox + lx * s, oz + lz * s) - baseY) / s

        private class Bucket(val mat: MatId, val customMat: CustomWorldMat) {
            var verts = FloatArray(16384 * 11)
            var vertCount = 0
            var indices = ShortArray(32768)
            var idxCount = 0
            var minX = Float.POSITIVE_INFINITY; var minY = Float.POSITIVE_INFINITY; var minZ = Float.POSITIVE_INFINITY
            var maxX = Float.NEGATIVE_INFINITY; var maxY = Float.NEGATIVE_INFINITY; var maxZ = Float.NEGATIVE_INFINITY

            fun reset() {
                vertCount = 0; idxCount = 0
                minX = Float.POSITIVE_INFINITY; minY = Float.POSITIVE_INFINITY; minZ = Float.POSITIVE_INFINITY
                maxX = Float.NEGATIVE_INFINITY; maxY = Float.NEGATIVE_INFINITY; maxZ = Float.NEGATIVE_INFINITY
            }

            fun ensureVerts(extra: Int) {
                val need = (vertCount + extra) * 11
                if (need > verts.size) verts = verts.copyOf(max(verts.size * 2, need))
            }

            fun ensureIdx(extra: Int) {
                val need = idxCount + extra
                if (need > indices.size) indices = indices.copyOf(max(indices.size * 2, need))
            }

            fun pushVert(
                px: Float, py: Float, pz: Float,
                nx: Float, ny: Float, nz: Float,
                u: Float, v: Float,
                r: Float, g: Float, b: Float
            ): Int {
                ensureVerts(1)
                val o = vertCount * 11
                verts[o] = px; verts[o + 1] = py; verts[o + 2] = pz
                verts[o + 3] = nx; verts[o + 4] = ny; verts[o + 5] = nz
                verts[o + 6] = u; verts[o + 7] = v
                verts[o + 8] = r; verts[o + 9] = g; verts[o + 10] = b
                if (px < minX) minX = px; if (px > maxX) maxX = px
                if (py < minY) minY = py; if (py > maxY) maxY = py
                if (pz < minZ) minZ = pz; if (pz > maxZ) maxZ = pz
                return vertCount++
            }

            fun pushTriIdx(i0: Int, i1: Int, i2: Int) {
                ensureIdx(3)
                indices[idxCount++] = i0.toShort()
                indices[idxCount++] = i1.toShort()
                indices[idxCount++] = i2.toShort()
            }
        }

        private val buckets = ArrayList<Bucket>()
        private val bucketMap = HashMap<Long, Bucket>()
        private val finishedChunks = ArrayList<WorldMatChunk>()

        private var shadowArr = FloatArray(16384)
        private var shadowSize = 0
        private var waterArr = FloatArray(2048)
        private var waterSize = 0

        private fun getBucket(mat: MatId, customMat: CustomWorldMat = CustomWorldMat.NONE, extraVerts: Int = 4): Bucket {
            val key = (mat.ordinal.toLong() shl 16) or customMat.ordinal.toLong()
            val b = bucketMap.getOrPut(key) {
                Bucket(mat, customMat).also { buckets.add(it) }
            }
            if (b.vertCount + extraVerts > MAX_VERTS_PER_CHUNK && b.idxCount > 0) {
                finishedChunks.add(toChunk(b))
                b.reset()
            }
            return b
        }

        private fun toChunk(b: Bucket): WorldMatChunk {
            val cx = (b.minX + b.maxX) * 0.5f
            val cy = (b.minY + b.maxY) * 0.5f
            val cz = (b.minZ + b.maxZ) * 0.5f
            val dx = b.maxX - cx; val dy = b.maxY - cy; val dz = b.maxZ - cz
            val radius = sqrt(dx * dx + dy * dy + dz * dz) + 1.5f
            return WorldMatChunk(
                mat = b.mat,
                verts = b.verts.copyOf(b.vertCount * 11),
                indices = b.indices.copyOf(b.idxCount),
                cx = cx, cy = cy, cz = cz, radius = radius,
                customMat = b.customMat
            )
        }

        fun addQuad(
            mat: MatId,
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            x2: Float, y2: Float, z2: Float,
            x3: Float, y3: Float, z3: Float,
            u0: Float, v0: Float, u1: Float, v1: Float,
            r: Float = 1f, g: Float = 1f, b: Float = 1f,
            custom: CustomWorldMat = CustomWorldMat.NONE,
            doubleSided: Boolean = false
        ) {
            val ux = x1 - x0; val uy = y1 - y0; val uz = z1 - z0
            val vx = x3 - x0; val vy = y3 - y0; val vz = z3 - z0
            var nx = uy * vz - uz * vy
            var ny = uz * vx - ux * vz
            var nz = ux * vy - uy * vx
            val len = sqrt(nx * nx + ny * ny + nz * nz)
            if (len < 1e-6f) return
            nx /= len; ny /= len; nz /= len
            val bk = getBucket(mat, custom, if (doubleSided) 8 else 4)
            val i0 = bk.pushVert(ox + x0 * s, baseY + y0 * s, oz + z0 * s, nx, ny, nz, u0, v0, r, g, b)
            val i1 = bk.pushVert(ox + x1 * s, baseY + y1 * s, oz + z1 * s, nx, ny, nz, u1, v0, r, g, b)
            val i2 = bk.pushVert(ox + x2 * s, baseY + y2 * s, oz + z2 * s, nx, ny, nz, u1, v1, r, g, b)
            val i3 = bk.pushVert(ox + x3 * s, baseY + y3 * s, oz + z3 * s, nx, ny, nz, u0, v1, r, g, b)
            bk.pushTriIdx(i0, i1, i2)
            bk.pushTriIdx(i0, i2, i3)
            if (doubleSided) {
                val j0 = bk.pushVert(ox + x0 * s, baseY + y0 * s, oz + z0 * s, -nx, -ny, -nz, u0, v0, r, g, b)
                val j1 = bk.pushVert(ox + x1 * s, baseY + y1 * s, oz + z1 * s, -nx, -ny, -nz, u1, v0, r, g, b)
                val j2 = bk.pushVert(ox + x2 * s, baseY + y2 * s, oz + z2 * s, -nx, -ny, -nz, u1, v1, r, g, b)
                val j3 = bk.pushVert(ox + x3 * s, baseY + y3 * s, oz + z3 * s, -nx, -ny, -nz, u0, v1, r, g, b)
                bk.pushTriIdx(j0, j2, j1)
                bk.pushTriIdx(j0, j3, j2)
            }
        }

        fun addTri(
            mat: MatId,
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            x2: Float, y2: Float, z2: Float,
            u0: Float, v0: Float, u1: Float, v1: Float, u2: Float, v2: Float,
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
            val bk = getBucket(mat, custom, if (doubleSided) 6 else 3)
            val i0 = bk.pushVert(ox + x0 * s, baseY + y0 * s, oz + z0 * s, nx, ny, nz, u0, v0, r, g, b)
            val i1 = bk.pushVert(ox + x1 * s, baseY + y1 * s, oz + z1 * s, nx, ny, nz, u1, v1, r, g, b)
            val i2 = bk.pushVert(ox + x2 * s, baseY + y2 * s, oz + z2 * s, nx, ny, nz, u2, v2, r, g, b)
            bk.pushTriIdx(i0, i1, i2)
            if (doubleSided) {
                val j0 = bk.pushVert(ox + x0 * s, baseY + y0 * s, oz + z0 * s, -nx, -ny, -nz, u0, v0, r, g, b)
                val j1 = bk.pushVert(ox + x1 * s, baseY + y1 * s, oz + z1 * s, -nx, -ny, -nz, u1, v1, r, g, b)
                val j2 = bk.pushVert(ox + x2 * s, baseY + y2 * s, oz + z2 * s, -nx, -ny, -nz, u2, v2, r, g, b)
                bk.pushTriIdx(j0, j2, j1)
            }
        }

        fun addBox(
            mat: MatId,
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            r: Float = 1f, g: Float = 1f, b: Float = 1f,
            custom: CustomWorldMat = CustomWorldMat.NONE,
            uvScale: Float = 0.36f
        ) {
            val dx = (x1 - x0) * uvScale
            val dy = (y1 - y0) * uvScale
            val dz = (z1 - z0) * uvScale
            addQuad(mat, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 0f, 0f, dx, dy, r, g, b, custom)
            addQuad(mat, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 0f, 0f, dx, dy, r * 0.90f, g * 0.90f, b * 0.90f, custom)
            addQuad(mat, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, 0f, 0f, dz, dy, r * 0.95f, g * 0.95f, b * 0.95f, custom)
            addQuad(mat, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, 0f, 0f, dz, dy, r * 0.88f, g * 0.88f, b * 0.88f, custom)
            addQuad(mat, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, 0f, 0f, dx, dz, r * 1.04f, g * 1.04f, b * 1.04f, custom)
            addQuad(mat, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, 0f, 0f, dx, dz, r * 0.72f, g * 0.72f, b * 0.72f, custom)
        }

        fun addCylinder(
            mat: MatId,
            cx: Float, y0: Float, cz: Float,
            rBot: Float, rTop: Float, h: Float,
            segs: Int = 12,
            r: Float = 1f, g: Float = 1f, b: Float = 1f,
            custom: CustomWorldMat = CustomWorldMat.NONE,
            capTop: Boolean = true,
            uvRepeatU: Float = 2.5f,
            uvScaleV: Float = 0.42f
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
                    i.toFloat() / segs * uvRepeatU, 0f, (i + 1).toFloat() / segs * uvRepeatU, h * uvScaleV,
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
            fun push(px: Float, pz: Float) {
                waterArr[waterSize++] = ox + px * s
                waterArr[waterSize++] = baseY + wy * s
                waterArr[waterSize++] = oz + pz * s
                waterArr[waterSize++] = -0.38f
                waterArr[waterSize++] = 0.0f
            }
            push(x0, z1); push(x1, z1); push(x1, z0)
            push(x0, z1); push(x1, z0); push(x0, z0)
        }

        fun addShadowBlob(lx: Float, lz: Float, rx: Float, rz: Float) {
            val need = shadowSize + 30
            if (need > shadowArr.size) shadowArr = shadowArr.copyOf(max(shadowArr.size * 2, need))
            val lx0 = lx - rx; val lx1 = lx + rx
            val lz0 = lz - rz; val lz1 = lz + rz
            val y00 = baseY + (gy(lx0, lz0) + 0.065f) * s
            val y10 = baseY + (gy(lx1, lz0) + 0.065f) * s
            val y11 = baseY + (gy(lx1, lz1) + 0.065f) * s
            val y01 = baseY + (gy(lx0, lz1) + 0.065f) * s
            val wx0 = ox + lx0 * s; val wx1 = ox + lx1 * s
            val wz0 = oz + lz0 * s; val wz1 = oz + lz1 * s
            fun emit(px: Float, py: Float, pz: Float, u: Float, v: Float) {
                shadowArr[shadowSize++] = px; shadowArr[shadowSize++] = py; shadowArr[shadowSize++] = pz
                shadowArr[shadowSize++] = u; shadowArr[shadowSize++] = v
            }
            emit(wx0, y00, wz0, -1f, -1f); emit(wx1, y10, wz0, 1f, -1f); emit(wx1, y11, wz1, 1f, 1f)
            emit(wx0, y00, wz0, -1f, -1f); emit(wx1, y11, wz1, 1f, 1f); emit(wx0, y01, wz1, -1f, 1f)
        }

        /**
         * Arched Victorian factory window on a Z-facing wall (`facingZ = +1` South or `-1` North)
         * or X-facing wall (`axisZ = false`, `facingSign = +1` East or `-1` West).
         * Features limestone sill, 6-segment brick & limestone voussoir arch with keystone,
         * glowing inner furnace hearth (`SMELTER_MOLTEN`), and a 3×3 wrought-iron lattice sash (`SMELTER_IRON`).
         */
        fun addArchedFoundryWindowZ(
            cx: Float, yBot: Float, zWall: Float,
            halfW: Float, rectH: Float,
            facingSign: Float,
            glowR: Float = 1.00f, glowG: Float = 0.72f, glowB: Float = 0.36f
        ) {
            val zOut = zWall + facingSign * 0.12f
            val zGlass = zWall + facingSign * 0.05f
            val zSash = zWall + facingSign * 0.09f
            val ySpring = yBot + rectH
            val archR = halfW
            val zA = min(zWall, zOut); val zB = max(zWall, zOut)

            // Beveled dressed limestone windowsill
            addBox(
                MatId.STONE_LIGHT,
                cx - halfW - 0.22f, yBot - 0.16f, zA - 0.06f,
                cx + halfW + 0.22f, yBot + 0.02f, zB + 0.08f,
                0.86f, 0.83f, 0.78f, CustomWorldMat.PALACE_LIMESTONE
            )
            // Side limestone jambs
            addBox(MatId.STONE_LIGHT, cx - halfW - 0.15f, yBot, zA, cx - halfW + 0.02f, ySpring, zB, 0.84f, 0.80f, 0.75f, CustomWorldMat.PALACE_LIMESTONE)
            addBox(MatId.STONE_LIGHT, cx + halfW - 0.02f, yBot, zA, cx + halfW + 0.15f, ySpring, zB, 0.84f, 0.80f, 0.75f, CustomWorldMat.PALACE_LIMESTONE)

            // Glowing rectangular hearth glass pane (SMELTER_MOLTEN)
            if (facingSign > 0f) {
                addQuad(
                    MatId.CANVAS_COLOR,
                    cx - halfW, yBot, zGlass,
                    cx + halfW, yBot, zGlass,
                    cx + halfW, ySpring, zGlass,
                    cx - halfW, ySpring, zGlass,
                    0f, 0f, 1f, 1.2f, glowR, glowG, glowB, CustomWorldMat.SMELTER_MOLTEN
                )
            } else {
                addQuad(
                    MatId.CANVAS_COLOR,
                    cx + halfW, yBot, zGlass,
                    cx - halfW, yBot, zGlass,
                    cx - halfW, ySpring, zGlass,
                    cx + halfW, ySpring, zGlass,
                    0f, 0f, 1f, 1.2f, glowR, glowG, glowB, CustomWorldMat.SMELTER_MOLTEN
                )
            }

            // Semicircular glowing arch glass fan + alternating brick/limestone voussoirs!
            val segs = 6
            for (i in 0 until segs) {
                val a0 = PI.toFloat() * i / segs
                val a1 = PI.toFloat() * (i + 1) / segs
                val x0 = cx + cos(a0) * archR; val y0 = ySpring + sin(a0) * archR
                val x1 = cx + cos(a1) * archR; val y1 = ySpring + sin(a1) * archR
                if (facingSign > 0f) {
                    addTri(MatId.CANVAS_COLOR, cx, ySpring, zGlass, x0, y0, zGlass, x1, y1, zGlass, 0.5f, 0.5f, 0.5f + cos(a0) * 0.4f, 0.5f + sin(a0) * 0.4f, 0.5f + cos(a1) * 0.4f, 0.5f + sin(a1) * 0.4f, glowR * 0.96f, glowG * 0.90f, glowB * 0.84f, CustomWorldMat.SMELTER_MOLTEN)
                } else {
                    addTri(MatId.CANVAS_COLOR, cx, ySpring, zGlass, x1, y1, zGlass, x0, y0, zGlass, 0.5f, 0.5f, 0.5f + cos(a1) * 0.4f, 0.5f + sin(a1) * 0.4f, 0.5f + cos(a0) * 0.4f, 0.5f + sin(a0) * 0.4f, glowR * 0.96f, glowG * 0.90f, glowB * 0.84f, CustomWorldMat.SMELTER_MOLTEN)
                }
                val am = (a0 + a1) * 0.5f
                val isStone = (i % 2 == 0)
                val vRad = archR + 0.13f
                addBeam(
                    if (isStone) MatId.STONE_LIGHT else MatId.WALL_BRICK,
                    cx + cos(a0) * vRad, ySpring + sin(a0) * vRad, zOut,
                    cx + cos(a1) * vRad, ySpring + sin(a1) * vRad, zOut,
                    0.12f, 0.12f, 6,
                    if (isStone) 0.86f else 0.92f, if (isStone) 0.82f else 0.84f, if (isStone) 0.76f else 0.80f,
                    if (isStone) CustomWorldMat.PALACE_LIMESTONE else CustomWorldMat.SMELTER_BRICK,
                    capEnds = true
                )
                // Iron radial fanlight spoke
                if (i in 1 until segs) {
                    addBeam(MatId.CANVAS_COLOR, cx, ySpring, zSash, x0, y0, zSash, 0.028f, 0.028f, 5, 0.78f, 0.80f, 0.84f, CustomWorldMat.SMELTER_IRON)
                }
                if (i == 2) {
                    // Dressed limestone keystone at arch apex
                    addBox(
                        MatId.STONE_LIGHT,
                        cx - 0.14f, ySpring + archR - 0.02f, zA - 0.03f,
                        cx + 0.14f, ySpring + archR + 0.30f, zB + 0.06f,
                        0.90f, 0.87f, 0.81f, CustomWorldMat.PALACE_LIMESTONE
                    )
                }
                val _unused = am
            }

            // 3×3 wrought-iron industrial sash mullions & transoms
            for (c in listOf(-0.34f, 0.34f)) {
                addBeam(MatId.CANVAS_COLOR, cx + halfW * c, yBot, zSash, cx + halfW * c, ySpring + archR * 0.92f, zSash, 0.032f, 0.032f, 5, 0.76f, 0.78f, 0.82f, CustomWorldMat.SMELTER_IRON)
            }
            for (row in listOf(0.34f, 0.68f, 1.0f)) {
                addBeam(MatId.CANVAS_COLOR, cx - halfW, yBot + rectH * row, zSash, cx + halfW, yBot + rectH * row, zSash, 0.034f, 0.034f, 5, 0.76f, 0.78f, 0.82f, CustomWorldMat.SMELTER_IRON)
            }
        }

        fun addArchedFoundryWindowX(
            xWall: Float, yBot: Float, cz: Float,
            halfW: Float, rectH: Float,
            facingSign: Float,
            glowR: Float = 1.00f, glowG: Float = 0.70f, glowB: Float = 0.34f
        ) {
            val xOut = xWall + facingSign * 0.12f
            val xGlass = xWall + facingSign * 0.05f
            val xSash = xWall + facingSign * 0.09f
            val ySpring = yBot + rectH
            val archR = halfW
            val xA = min(xWall, xOut); val xB = max(xWall, xOut)

            addBox(MatId.STONE_LIGHT, xA - 0.06f, yBot - 0.16f, cz - halfW - 0.22f, xB + 0.08f, yBot + 0.02f, cz + halfW + 0.22f, 0.86f, 0.83f, 0.78f, CustomWorldMat.PALACE_LIMESTONE)
            addBox(MatId.STONE_LIGHT, xA, yBot, cz - halfW - 0.15f, xB, ySpring, cz - halfW + 0.02f, 0.84f, 0.80f, 0.75f, CustomWorldMat.PALACE_LIMESTONE)
            addBox(MatId.STONE_LIGHT, xA, yBot, cz + halfW - 0.02f, xB, ySpring, cz + halfW + 0.15f, 0.84f, 0.80f, 0.75f, CustomWorldMat.PALACE_LIMESTONE)

            if (facingSign > 0f) {
                addQuad(MatId.CANVAS_COLOR, xGlass, yBot, cz + halfW, xGlass, yBot, cz - halfW, xGlass, ySpring, cz - halfW, xGlass, ySpring, cz + halfW, 0f, 0f, 1f, 1.2f, glowR, glowG, glowB, CustomWorldMat.SMELTER_MOLTEN)
            } else {
                addQuad(MatId.CANVAS_COLOR, xGlass, yBot, cz - halfW, xGlass, yBot, cz + halfW, xGlass, ySpring, cz + halfW, xGlass, ySpring, cz - halfW, 0f, 0f, 1f, 1.2f, glowR, glowG, glowB, CustomWorldMat.SMELTER_MOLTEN)
            }
            val segs = 6
            for (i in 0 until segs) {
                val a0 = PI.toFloat() * i / segs
                val a1 = PI.toFloat() * (i + 1) / segs
                val z0 = cz + cos(a0) * archR; val y0 = ySpring + sin(a0) * archR
                val z1 = cz + cos(a1) * archR; val y1 = ySpring + sin(a1) * archR
                if (facingSign > 0f) {
                    addTri(MatId.CANVAS_COLOR, xGlass, ySpring, cz, xGlass, y1, z1, xGlass, y0, z0, 0.5f, 0.5f, 0.8f, 0.8f, 0.2f, 0.8f, glowR * 0.95f, glowG * 0.90f, glowB * 0.84f, CustomWorldMat.SMELTER_MOLTEN)
                } else {
                    addTri(MatId.CANVAS_COLOR, xGlass, ySpring, cz, xGlass, y0, z0, xGlass, y1, z1, 0.5f, 0.5f, 0.2f, 0.8f, 0.8f, 0.8f, glowR * 0.95f, glowG * 0.90f, glowB * 0.84f, CustomWorldMat.SMELTER_MOLTEN)
                }
                val vRad = archR + 0.13f
                val isStone = (i % 2 == 0)
                addBeam(
                    if (isStone) MatId.STONE_LIGHT else MatId.WALL_BRICK,
                    xOut, ySpring + sin(a0) * vRad, cz + cos(a0) * vRad,
                    xOut, ySpring + sin(a1) * vRad, cz + cos(a1) * vRad,
                    0.12f, 0.12f, 6,
                    if (isStone) 0.86f else 0.92f, if (isStone) 0.82f else 0.84f, if (isStone) 0.76f else 0.80f,
                    if (isStone) CustomWorldMat.PALACE_LIMESTONE else CustomWorldMat.SMELTER_BRICK,
                    capEnds = true
                )
            }
            addBox(MatId.STONE_LIGHT, xA - 0.03f, ySpring + archR - 0.02f, cz - 0.14f, xB + 0.06f, ySpring + archR + 0.30f, cz + 0.14f, 0.90f, 0.87f, 0.81f, CustomWorldMat.PALACE_LIMESTONE)
            for (c in listOf(-0.34f, 0.34f)) {
                addBeam(MatId.CANVAS_COLOR, xSash, yBot, cz + halfW * c, xSash, ySpring + archR * 0.92f, cz + halfW * c, 0.032f, 0.032f, 5, 0.76f, 0.78f, 0.82f, CustomWorldMat.SMELTER_IRON)
            }
            for (row in listOf(0.34f, 0.68f, 1.0f)) {
                addBeam(MatId.CANVAS_COLOR, xSash, yBot + rectH * row, cz - halfW, xSash, yBot + rectH * row, cz + halfW, 0.034f, 0.034f, 5, 0.76f, 0.78f, 0.82f, CustomWorldMat.SMELTER_IRON)
            }
        }

        /** Heavy spoked wagon wheel with forged `SMELTER_IRON` tire rim and iron hub band. */
        fun addSpokedWheel(cx: Float, cy: Float, cz: Float, radius: Float, thickness: Float, spokes: Int = 10) {
            val innerR = radius * 0.84f
            val halfT = thickness * 0.5f
            addBeam(MatId.TIMBER_DARK, cx - halfT * 1.48f, cy, cz, cx + halfT * 1.48f, cy, cz, radius * 0.23f, radius * 0.23f, 8, 0.80f, 0.70f, 0.60f, capEnds = true)
            addBeam(MatId.CANVAS_COLOR, cx - halfT * 1.72f, cy, cz, cx + halfT * 1.72f, cy, cz, radius * 0.14f, radius * 0.14f, 8, 0.86f, 0.88f, 0.92f, CustomWorldMat.SMELTER_IRON, capEnds = true)
            val rimSegs = 14
            for (i in 0 until rimSegs) {
                val a0 = i.toFloat() / rimSegs * TWO_PI
                val a1 = (i + 1).toFloat() / rimSegs * TWO_PI
                val y0 = cy + sin(a0) * radius; val z0 = cz + cos(a0) * radius
                val y1 = cy + sin(a1) * radius; val z1 = cz + cos(a1) * radius
                val iy0 = cy + sin(a0) * innerR; val iz0 = cz + cos(a0) * innerR
                val iy1 = cy + sin(a1) * innerR; val iz1 = cz + cos(a1) * innerR
                // Riveted iron outer tire
                addQuad(MatId.CANVAS_COLOR, cx - halfT, y0, z0, cx + halfT, y0, z0, cx + halfT, y1, z1, cx - halfT, y1, z1, 0f, 0f, 1f, 1f, 0.82f, 0.84f, 0.88f, CustomWorldMat.SMELTER_IRON)
                addQuad(MatId.TIMBER_BARN, cx + halfT, iy0, iz0, cx + halfT, y0, z0, cx + halfT, y1, z1, cx + halfT, iy1, iz1, 0f, 0f, 1f, 1f, 0.86f, 0.78f, 0.68f)
                addQuad(MatId.TIMBER_BARN, cx - halfT, y0, z0, cx - halfT, iy0, iz0, cx - halfT, iy1, iz1, cx - halfT, y1, z1, 0f, 0f, 1f, 1f, 0.78f, 0.70f, 0.62f)
            }
            for (sp in 0 until spokes) {
                val ang = sp.toFloat() / spokes * TWO_PI
                addBeam(MatId.TIMBER_BARN, cx, cy, cz, cx, cy + sin(ang) * innerR, cz + cos(ang) * innerR, radius * 0.062f, radius * 0.048f, 5, 0.86f, 0.78f, 0.68f)
            }
        }

        /** True chamfered trapezoidal foundry ingot (wider base, narrower bevelled top). */
        fun addTrapezoidalIngot(
            cx: Float, y0: Float, cz: Float,
            botHalfX: Float, topHalfX: Float, h: Float, botHalfZ: Float, topHalfZ: Float,
            r: Float, g: Float, b: Float,
            custom: CustomWorldMat
        ) {
            val y1 = y0 + h
            val bx0 = cx - botHalfX; val bx1 = cx + botHalfX
            val tx0 = cx - topHalfX; val tx1 = cx + topHalfX
            val bz0 = cz - botHalfZ; val bz1 = cz + botHalfZ
            val tz0 = cz - topHalfZ; val tz1 = cz + topHalfZ
            // Top face
            addQuad(MatId.CANVAS_COLOR, tx0, y1, tz1, tx1, y1, tz1, tx1, y1, tz0, tx0, y1, tz0, 0f, 0f, 0.6f, 1.0f, r * 1.12f, g * 1.12f, b * 1.12f, custom)
            // 4 sloped side faces
            addQuad(MatId.CANVAS_COLOR, bx0, y0, bz1, bx1, y0, bz1, tx1, y1, tz1, tx0, y1, tz1, 0f, 0f, 0.6f, 0.3f, r, g, b, custom)
            addQuad(MatId.CANVAS_COLOR, bx1, y0, bz0, bx0, y0, bz0, tx0, y1, tz0, tx1, y1, tz0, 0f, 0f, 0.6f, 0.3f, r * 0.88f, g * 0.88f, b * 0.88f, custom)
            addQuad(MatId.CANVAS_COLOR, bx1, y0, bz1, bx1, y0, bz0, tx1, y1, tz0, tx1, y1, tz1, 0f, 0f, 1.0f, 0.3f, r * 0.96f, g * 0.96f, b * 0.96f, custom)
            addQuad(MatId.CANVAS_COLOR, bx0, y0, bz0, bx0, y0, bz1, tx0, y1, tz1, tx0, y1, tz0, 0f, 0f, 1.0f, 0.3f, r * 0.84f, g * 0.84f, b * 0.84f, custom)
        }

        fun addIngotStack(
            cx: Float, cz: Float,
            rows: Int = 3, cols: Int = 4,
            r: Float = 0.95f, g: Float = 0.98f, b: Float = 1.02f,
            custom: CustomWorldMat = CustomWorldMat.SMELTER_IRON
        ) {
            val y0 = gy(cx, cz) + 0.06f
            // Slatted oak dispatch pallet with twin skids
            addBox(MatId.TIMBER_DARK, cx - 1.02f, y0, cz - 0.68f, cx - 0.78f, y0 + 0.10f, cz + 0.68f, 0.78f, 0.68f, 0.56f)
            addBox(MatId.TIMBER_DARK, cx + 0.78f, y0, cz - 0.68f, cx + 1.02f, y0 + 0.10f, cz + 0.68f, 0.78f, 0.68f, 0.56f)
            for (pz in listOf(-0.52f, -0.18f, 0.18f, 0.52f)) {
                addBox(MatId.TIMBER_BARN, cx - 1.12f, y0 + 0.10f, cz + pz - 0.12f, cx + 1.12f, y0 + 0.17f, cz + pz + 0.12f, 0.84f, 0.74f, 0.62f)
            }
            // Stacked pyramid of chamfered trapezoidal cast ingots
            for (layer in 0 until rows) {
                val count = max(1, cols - layer)
                val ly = y0 + 0.17f + layer * 0.21f
                val startX = cx - (count - 1) * 0.245f
                for (c in 0 until count) {
                    val ix = startX + c * 0.49f
                    addTrapezoidalIngot(ix, ly, cz, 0.20f, 0.145f, 0.195f, 0.56f, 0.48f, r, g, b, custom)
                }
            }
            // Forged iron strapping bands binding the ingot stack to the pallet
            for (bz in listOf(-0.32f, 0.32f)) {
                val topY = y0 + 0.17f + rows * 0.21f + 0.02f
                addBeam(MatId.CANVAS_COLOR, cx - 0.88f, y0 + 0.16f, cz + bz, cx - 0.28f, topY, cz + bz, 0.022f, 0.022f, 5, 0.74f, 0.76f, 0.80f, CustomWorldMat.SMELTER_IRON)
                addBeam(MatId.CANVAS_COLOR, cx + 0.88f, y0 + 0.16f, cz + bz, cx + 0.28f, topY, cz + bz, 0.022f, 0.022f, 5, 0.74f, 0.76f, 0.80f, CustomWorldMat.SMELTER_IRON)
                addBeam(MatId.CANVAS_COLOR, cx - 0.28f, topY, cz + bz, cx + 0.28f, topY, cz + bz, 0.022f, 0.022f, 5, 0.74f, 0.76f, 0.80f, CustomWorldMat.SMELTER_IRON)
            }
        }

        fun addAnvilStation(cx: Float, cz: Float) {
            val y0 = gy(cx, cz) + 0.06f
            // Heavy oak anvil stump bound with twin riveted iron hoops
            addCylinder(MatId.TIMBER_DARK, cx, y0, cz, 0.40f, 0.36f, 0.68f, 12, 0.80f, 0.70f, 0.58f)
            addCylinder(MatId.CANVAS_COLOR, cx, y0 + 0.16f, cz, 0.40f, 0.39f, 0.065f, 12, 0.82f, 0.84f, 0.88f, CustomWorldMat.SMELTER_IRON, capTop = false)
            addCylinder(MatId.CANVAS_COLOR, cx, y0 + 0.54f, cz, 0.38f, 0.38f, 0.065f, 12, 0.82f, 0.84f, 0.88f, CustomWorldMat.SMELTER_IRON, capTop = false)
            // Forged steel London-pattern anvil (base feet, sculpted waist, working face, hardy heel & tapered bick horn!)
            addBox(MatId.CANVAS_COLOR, cx - 0.30f, y0 + 0.68f, cz - 0.18f, cx + 0.30f, y0 + 0.79f, cz + 0.18f, 0.84f, 0.86f, 0.92f, CustomWorldMat.SMELTER_IRON)
            addBox(MatId.CANVAS_COLOR, cx - 0.18f, y0 + 0.79f, cz - 0.12f, cx + 0.18f, y0 + 0.96f, cz + 0.12f, 0.78f, 0.80f, 0.86f, CustomWorldMat.SMELTER_IRON)
            // Polished steel working face + heel
            addBox(MatId.CANVAS_COLOR, cx - 0.38f, y0 + 0.96f, cz - 0.15f, cx + 0.28f, y0 + 1.11f, cz + 0.15f, 0.98f, 1.00f, 1.04f, CustomWorldMat.SMELTER_IRON)
            // Hardy hole recess accent on heel
            addBox(MatId.CANVAS_COLOR, cx - 0.32f, y0 + 1.10f, cz - 0.04f, cx - 0.24f, y0 + 1.125f, cz + 0.04f, 0.16f, 0.17f, 0.20f)
            // Tapered bick horn
            addBeam(MatId.CANVAS_COLOR, cx + 0.26f, y0 + 1.03f, cz, cx + 0.64f, y0 + 1.05f, cz, 0.11f, 0.022f, 8, 0.96f, 0.98f, 1.02f, CustomWorldMat.SMELTER_IRON, capEnds = true)
            // Glowing white-orange hot iron billet on the anvil face (`SMELTER_MOLTEN`)!
            addBox(MatId.CANVAS_COLOR, cx - 0.18f, y0 + 1.11f, cz - 0.06f, cx + 0.18f, y0 + 1.185f, cz + 0.06f, 1.04f, 0.86f, 0.56f, CustomWorldMat.SMELTER_MOLTEN)
            // Forging hammer resting angled beside the stump
            addBeam(MatId.TIMBER_BARN, cx - 0.52f, y0 + 0.06f, cz + 0.24f, cx - 0.30f, y0 + 0.66f, cz + 0.18f, 0.028f, 0.025f, 6, 0.86f, 0.74f, 0.56f, capEnds = true)
            addBox(MatId.CANVAS_COLOR, cx - 0.38f, y0 + 0.58f, cz + 0.10f, cx - 0.22f, y0 + 0.72f, cz + 0.26f, 0.86f, 0.88f, 0.92f, CustomWorldMat.SMELTER_IRON)
            addShadowBlob(cx, cz, 0.78f, 0.70f)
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

    fun buildSmelter(): WorldSmelterData {
        val m = SmelterMeshBuilder(WorldGeography.SMELTER_X, WorldGeography.SMELTER_Z)
        buildFoundryYardAndPerimeter(m)
        buildFoundryHallAndSmokestacks(m)
        buildBlastFurnaceAndCowperStove(m)
        buildOreBunkersAndMinecartTrestle(m)
        buildCastingBayAndDispatchYard(m)
        return m.build()
    }

    // =========================================================================
    // 1. PHOTOREALISTIC FOUNDRY COURTYARD, COMPOUND WALL & VICTORIAN GATEHOUSE
    // =========================================================================
    private fun buildFoundryYardAndPerimeter(m: SmelterMeshBuilder) {
        // Soot-weathered cobblestone foundry courtyard (`MARKET_COBBLESTONE`) instead of flat dirt!
        m.addTerrainPatch(
            MatId.STONE_LIGHT, CustomWorldMat.MARKET_COBBLESTONE,
            -20.8f, -16.6f, 20.8f, 16.6f, 14, 12, 0.055f, uvScale = 0.28f,
            r = 0.64f, g = 0.61f, b = 0.59f
        )
        // Dressed ashlar limestone casting terrace under Foundry Hall, Blast Furnace & Casting Bay
        m.addTerrainPatch(
            MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE,
            -14.2f, -15.6f, 15.6f, 7.6f, 10, 8, 0.088f, uvScale = 0.30f,
            r = 0.72f, g = 0.70f, b = 0.67f
        )
        // Heavy stone haulage drives leading out the South Gatehouse & East Dispatch Gate
        m.addTerrainPatch(
            MatId.STONE_LIGHT, CustomWorldMat.MARKET_COBBLESTONE,
            -3.8f, 7.4f, 3.8f, 17.6f, 4, 4, 0.090f, uvScale = 0.32f,
            r = 0.76f, g = 0.73f, b = 0.70f
        )
        m.addTerrainPatch(
            MatId.STONE_LIGHT, CustomWorldMat.MARKET_COBBLESTONE,
            13.6f, -3.2f, 21.8f, 5.4f, 4, 4, 0.090f, uvScale = 0.32f,
            r = 0.76f, g = 0.73f, b = 0.70f
        )

        // Brick & Limestone Perimeter Compound Wall (`SMELTER_BRICK` + `PALACE_LIMESTONE` copings)
        fun wallSeg(x0: Float, z0: Float, x1: Float, z1: Float, height: Float = 1.95f) {
            val y0 = min(m.gy(x0, z0), m.gy(x1, z1)) - 0.14f
            val xa = min(x0, x1); val xb = max(x0, x1)
            val za = min(z0, z1); val zb = max(z0, z1)
            val isHoriz = (xb - xa) >= (zb - za)
            val padX = if (isHoriz) 0f else 0.30f
            val padZ = if (isHoriz) 0.30f else 0f
            // Dressed limestone plinth
            m.addBox(MatId.STONE_LIGHT, xa - padX - 0.04f, y0, za - padZ - 0.04f, xb + padX + 0.04f, y0 + 0.56f, zb + padZ + 0.04f, 0.80f, 0.77f, 0.73f, CustomWorldMat.PALACE_LIMESTONE)
            // Aged soot-stained foundry brickwork
            m.addBox(MatId.WALL_BRICK, xa - padX, y0 + 0.56f, za - padZ, xb + padX, y0 + height, zb + padZ, 0.94f, 0.90f, 0.86f, CustomWorldMat.SMELTER_BRICK)
            // Beveled limestone capstone coping
            m.addBox(MatId.STONE_LIGHT, xa - padX - 0.08f, y0 + height, za - padZ - 0.08f, xb + padX + 0.08f, y0 + height + 0.18f, zb + padZ + 0.08f, 0.84f, 0.81f, 0.76f, CustomWorldMat.PALACE_LIMESTONE)
        }

        // Low brick dwarf-wall topped with wrought-iron spear-picket fence along South Front!
        fun wroughtIronFenceSeg(x0: Float, z0: Float, x1: Float, z1: Float) {
            val y0 = min(m.gy(x0, z0), m.gy(x1, z1)) - 0.10f
            val xa = min(x0, x1); val xb = max(x0, x1)
            val za = min(z0, z1); val zb = max(z0, z1)
            val isHoriz = (xb - xa) >= (zb - za)
            val padX = if (isHoriz) 0f else 0.26f
            val padZ = if (isHoriz) 0.26f else 0f
            m.addBox(MatId.STONE_LIGHT, xa - padX - 0.04f, y0, za - padZ - 0.04f, xb + padX + 0.04f, y0 + 0.36f, zb + padZ + 0.04f, 0.82f, 0.79f, 0.74f, CustomWorldMat.PALACE_LIMESTONE)
            m.addBox(MatId.WALL_BRICK, xa - padX, y0 + 0.36f, za - padZ, xb + padX, y0 + 1.05f, zb + padZ, 0.94f, 0.90f, 0.86f, CustomWorldMat.SMELTER_BRICK)
            m.addBox(MatId.STONE_LIGHT, xa - padX - 0.06f, y0 + 1.05f, za - padZ - 0.06f, xb + padX + 0.06f, y0 + 1.20f, zb + padZ + 0.06f, 0.86f, 0.83f, 0.78f, CustomWorldMat.PALACE_LIMESTONE)
            // Twin horizontal iron rails + spear-tipped vertical pickets
            val yRailLo = y0 + 1.48f
            val yRailHi = y0 + 2.28f
            m.addBeam(MatId.CANVAS_COLOR, x0, yRailLo, z0, x1, yRailLo, z1, 0.045f, 0.045f, 6, 0.82f, 0.84f, 0.88f, CustomWorldMat.SMELTER_IRON)
            m.addBeam(MatId.CANVAS_COLOR, x0, yRailHi, z0, x1, yRailHi, z1, 0.045f, 0.045f, 6, 0.82f, 0.84f, 0.88f, CustomWorldMat.SMELTER_IRON)
            val span = if (isHoriz) (xb - xa) else (zb - za)
            val count = max(3, (span / 0.62f).toInt())
            for (i in 1 until count) {
                val t = i.toFloat() / count
                val px = x0 + (x1 - x0) * t
                val pz = z0 + (z1 - z0) * t
                m.addBeam(MatId.CANVAS_COLOR, px, y0 + 1.20f, pz, px, y0 + 2.46f, pz, 0.032f, 0.032f, 5, 0.80f, 0.82f, 0.86f, CustomWorldMat.SMELTER_IRON)
                // Gilded bronze spear finial tip
                m.addCylinder(MatId.CANVAS_COLOR, px, y0 + 2.44f, pz, 0.055f, 0.008f, 0.22f, 6, 0.94f, 0.86f, 0.66f, CustomWorldMat.PALACE_GOLD)
            }
        }

        // North & West solid industrial walls
        wallSeg(-20.4f, -16.0f, 20.4f, -16.0f, 2.20f)
        wallSeg(-20.4f, -16.0f, -20.4f, 16.0f, 2.15f)
        // East wall split for East Dispatch Gate (-3.4..5.4)
        wallSeg(20.4f, -16.0f, 20.4f, -3.4f, 2.10f)
        wallSeg(20.4f, 5.4f, 20.4f, 16.0f, 2.10f)
        // South front wrought-iron & brick compound fence split for Grand Gatehouse (-3.8..3.8)
        wroughtIronFenceSeg(-20.4f, 16.0f, -3.8f, 16.0f)
        wroughtIronFenceSeg(3.8f, 16.0f, 20.4f, 16.0f)

        // Heavy Brick & Limestone Buttress Piers around the compound
        val piers = listOf(
            -20.4f to -16.0f, -10.2f to -16.0f, 0f to -16.0f, 10.2f to -16.0f, 20.4f to -16.0f,
            -20.4f to -5.5f, -20.4f to 5.5f, -20.4f to 16.0f,
            -12.2f to 16.0f, 12.2f to 16.0f, 20.4f to 16.0f,
            20.4f to -3.4f, 20.4f to 5.4f
        )
        for ((px, pz) in piers) {
            val py0 = m.gy(px, pz) - 0.14f
            m.addBox(MatId.STONE_LIGHT, px - 0.56f, py0, pz - 0.56f, px + 0.56f, py0 + 0.62f, pz + 0.56f, 0.84f, 0.81f, 0.76f, CustomWorldMat.PALACE_LIMESTONE)
            m.addBox(MatId.WALL_BRICK, px - 0.48f, py0 + 0.62f, pz - 0.48f, px + 0.48f, py0 + 2.48f, pz + 0.48f, 0.94f, 0.90f, 0.86f, CustomWorldMat.SMELTER_BRICK)
            m.addBox(MatId.STONE_LIGHT, px - 0.58f, py0 + 2.48f, pz - 0.58f, px + 0.58f, py0 + 2.74f, pz + 0.58f, 0.88f, 0.85f, 0.80f, CustomWorldMat.PALACE_LIMESTONE)
            m.addSphere(MatId.CANVAS_COLOR, px, py0 + 2.94f, pz, 0.20f, 0.22f, 0.20f, 5, 8, 0.86f, 0.88f, 0.92f, CustomWorldMat.SMELTER_IRON)
        }

        // Grand Victorian Ironworks South Gatehouse Arch (x = -3.8..3.8, z = 16.0)
        val gyGate = m.gy(0f, 16.0f) - 0.10f
        for (gx in listOf(-3.9f, 3.9f)) {
            m.addBox(MatId.STONE_LIGHT, gx - 0.86f, gyGate, 15.15f, gx + 0.86f, gyGate + 1.05f, 16.85f, 0.86f, 0.83f, 0.78f, CustomWorldMat.PALACE_LIMESTONE)
            m.addBox(MatId.WALL_BRICK, gx - 0.72f, gyGate + 1.05f, 15.28f, gx + 0.72f, gyGate + 4.35f, 16.72f, 0.96f, 0.92f, 0.88f, CustomWorldMat.SMELTER_BRICK)
            // Alternating dressed limestone corner quoins up each gate pier
            for (q in 0 until 5) {
                val qy = gyGate + 1.25f + q * 0.62f
                m.addBox(MatId.STONE_LIGHT, gx - 0.77f, qy, 15.23f, gx + 0.77f, qy + 0.26f, 16.77f, 0.88f, 0.85f, 0.80f, CustomWorldMat.PALACE_LIMESTONE)
            }
            // Stepped limestone cornice cap + cast-iron acorn finial
            m.addBox(MatId.STONE_LIGHT, gx - 0.90f, gyGate + 4.35f, 15.12f, gx + 0.90f, gyGate + 4.72f, 16.88f, 0.90f, 0.87f, 0.82f, CustomWorldMat.PALACE_LIMESTONE)
            m.addCylinder(MatId.CANVAS_COLOR, gx, gyGate + 4.72f, 16.0f, 0.34f, 0.24f, 0.34f, 10, 0.84f, 0.86f, 0.90f, CustomWorldMat.SMELTER_IRON)
            m.addSphere(MatId.CANVAS_COLOR, gx, gyGate + 5.26f, 16.0f, 0.28f, 0.34f, 0.28f, 5, 8, 0.94f, 0.86f, 0.64f, CustomWorldMat.PALACE_GOLD)
            // Glowing wrought-iron Foundry Bracket Lantern hanging on the front face!
            val lz = 17.08f
            val ly = gyGate + 3.45f
            m.addBeam(MatId.CANVAS_COLOR, gx, ly + 0.35f, 16.65f, gx, ly + 0.35f, lz + 0.08f, 0.048f, 0.045f, 6, 0.80f, 0.82f, 0.86f, CustomWorldMat.SMELTER_IRON)
            m.addBeam(MatId.CANVAS_COLOR, gx, ly - 0.10f, 16.65f, gx, ly + 0.34f, lz, 0.036f, 0.036f, 5, 0.80f, 0.82f, 0.86f, CustomWorldMat.SMELTER_IRON)
            m.addBox(MatId.CANVAS_COLOR, gx - 0.20f, ly - 0.24f, lz - 0.20f, gx + 0.20f, ly + 0.22f, lz + 0.20f, 1.04f, 0.84f, 0.48f, CustomWorldMat.SMELTER_MOLTEN)
            m.addCylinder(MatId.CANVAS_COLOR, gx, ly + 0.22f, lz, 0.28f, 0.06f, 0.22f, 6, 0.80f, 0.82f, 0.86f, CustomWorldMat.SMELTER_IRON)
            // Cast-iron wheel-guard bollard protecting the inner gate corner
            val bx = gx + (if (gx < 0f) 0.96f else -0.96f)
            m.addCylinder(MatId.CANVAS_COLOR, bx, gyGate + 0.08f, 16.15f, 0.22f, 0.14f, 0.85f, 8, 0.82f, 0.84f, 0.88f, CustomWorldMat.SMELTER_IRON)
            m.addShadowBlob(gx, 16.0f, 1.45f, 1.45f)
        }

        // Curved 8-segment Riveted Wrought-Iron Lattice Arch Truss spanning the Gatehouse!
        val archSegs = 8
        for (i in 0 until archSegs) {
            val t0 = i.toFloat() / archSegs
            val t1 = (i + 1).toFloat() / archSegs
            val x0 = -3.45f + 6.90f * t0
            val x1 = -3.45f + 6.90f * t1
            val a0 = sin(t0 * PI.toFloat())
            val a1 = sin(t1 * PI.toFloat())
            val yLo0 = gyGate + 4.05f + a0 * 1.15f
            val yLo1 = gyGate + 4.05f + a1 * 1.15f
            val yHi0 = yLo0 + 0.68f
            val yHi1 = yLo1 + 0.68f
            // Lower & upper iron arch chords
            m.addBeam(MatId.CANVAS_COLOR, x0, yLo0, 16.0f, x1, yLo1, 16.0f, 0.11f, 0.11f, 6, 0.86f, 0.88f, 0.92f, CustomWorldMat.SMELTER_IRON, capEnds = true)
            m.addBeam(MatId.CANVAS_COLOR, x0, yHi0, 16.0f, x1, yHi1, 16.0f, 0.11f, 0.11f, 6, 0.86f, 0.88f, 0.92f, CustomWorldMat.SMELTER_IRON, capEnds = true)
            // Vertical & X-diagonal lattice truss bracing
            m.addBeam(MatId.CANVAS_COLOR, x0, yLo0, 16.0f, x0, yHi0, 16.0f, 0.055f, 0.055f, 5, 0.80f, 0.82f, 0.86f, CustomWorldMat.SMELTER_IRON)
            m.addBeam(MatId.CANVAS_COLOR, x0, yLo0, 16.0f, x1, yHi1, 16.0f, 0.044f, 0.044f, 5, 0.78f, 0.80f, 0.84f, CustomWorldMat.SMELTER_IRON)
            m.addBeam(MatId.CANVAS_COLOR, x0, yHi0, 16.0f, x1, yLo1, 16.0f, 0.044f, 0.044f, 5, 0.78f, 0.80f, 0.84f, CustomWorldMat.SMELTER_IRON)
        }
        // Central Victorian Ironworks Crest Medallion & Gilded Plaque (`PALACE_GOLD` + `SMELTER_IRON`)
        m.addBox(MatId.CANVAS_COLOR, -1.65f, gyGate + 5.15f, 15.86f, 1.65f, gyGate + 5.95f, 16.14f, 0.84f, 0.86f, 0.90f, CustomWorldMat.SMELTER_IRON)
        m.addBox(MatId.CANVAS_COLOR, -1.48f, gyGate + 5.26f, 15.82f, 1.48f, gyGate + 5.84f, 16.18f, 0.98f, 0.90f, 0.64f, CustomWorldMat.PALACE_GOLD)
        // Crossed Forged Hammer & Anvil Emblem above the Crest!
        m.addBeam(MatId.CANVAS_COLOR, -0.56f, gyGate + 5.95f, 16.0f, 0.56f, gyGate + 6.65f, 16.0f, 0.065f, 0.065f, 6, 0.96f, 0.88f, 0.62f, CustomWorldMat.PALACE_GOLD, capEnds = true)
        m.addBeam(MatId.CANVAS_COLOR, 0.56f, gyGate + 5.95f, 16.0f, -0.56f, gyGate + 6.65f, 16.0f, 0.065f, 0.065f, 6, 0.96f, 0.88f, 0.62f, CustomWorldMat.PALACE_GOLD, capEnds = true)
        m.addSphere(MatId.CANVAS_COLOR, 0f, gyGate + 6.32f, 16.0f, 0.24f, 0.24f, 0.16f, 5, 8, 1.00f, 0.84f, 0.44f, CustomWorldMat.PALACE_GOLD)
    }

    // =========================================================================
    // 2. MAIN VICTORIAN FOUNDRY HALL & MONUMENTAL TWIN BRICK SMOKESTACKS
    // =========================================================================
    private fun buildFoundryHallAndSmokestacks(m: SmelterMeshBuilder) {
        val hx0 = -12.6f; val hx1 = 12.6f
        val hz0 = -14.8f; val hz1 = -7.0f
        val hy0 = m.gy(0f, -10.9f) - 0.10f
        val wallH = 6.25f
        val yEave = hy0 + wallH
        val yRidge = yEave + 2.95f
        val zMid = (hz0 + hz1) * 0.5f

        m.addShadowBlob(0f, zMid, 15.2f, 6.2f)

        // Dressed limestone ashlar foundation plinth + beveled water-table ledge
        m.addBox(MatId.STONE_LIGHT, hx0 - 0.24f, hy0, hz0 - 0.24f, hx1 + 0.24f, hy0 + 0.92f, hz1 + 0.24f, 0.82f, 0.79f, 0.75f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.STONE_LIGHT, hx0 - 0.30f, hy0 + 0.92f, hz0 - 0.30f, hx1 + 0.30f, hy0 + 1.08f, hz1 + 0.30f, 0.88f, 0.85f, 0.80f, CustomWorldMat.PALACE_LIMESTONE)

        // Main Soot-Weathered Victorian Brick Foundry Hall Walls (`SMELTER_BRICK`)
        m.addBox(MatId.WALL_BRICK, hx0, hy0 + 1.08f, hz0, hx1, yEave, hz1, 0.96f, 0.92f, 0.88f, CustomWorldMat.SMELTER_BRICK)

        // Double-tier corbeled brick & limestone dentil cornice along eaves
        m.addBox(MatId.WALL_BRICK, hx0 - 0.18f, yEave - 0.36f, hz0 - 0.18f, hx1 + 0.18f, yEave - 0.14f, hz1 + 0.18f, 0.86f, 0.82f, 0.78f, CustomWorldMat.SMELTER_BRICK)
        m.addBox(MatId.STONE_LIGHT, hx0 - 0.28f, yEave - 0.14f, hz0 - 0.28f, hx1 + 0.28f, yEave + 0.10f, hz1 + 0.28f, 0.86f, 0.83f, 0.78f, CustomWorldMat.PALACE_LIMESTONE)

        // Alternating dressed limestone corner quoins on all 4 corners of the hall
        for (qx in listOf(hx0, hx1)) {
            for (qz in listOf(hz0, hz1)) {
                for (q in 0 until 7) {
                    val qy = hy0 + 1.25f + q * 0.68f
                    val dx = if (q % 2 == 0) 0.42f else 0.28f
                    val dz = if (q % 2 == 0) 0.28f else 0.42f
                    m.addBox(MatId.STONE_LIGHT, qx - dx, qy, qz - dz, qx + dx, qy + 0.30f, qz + dz, 0.86f, 0.83f, 0.78f, CustomWorldMat.PALACE_LIMESTONE)
                }
            }
        }

        // Projecting brick structural pilasters + forged wrought-iron X-star tie-rod anchor plates!
        for (px in listOf(-8.4f, -4.2f, 0f, 4.2f, 8.4f)) {
            // South & North pilasters
            m.addBox(MatId.WALL_BRICK, px - 0.34f, hy0 + 1.08f, hz1 - 0.04f, px + 0.34f, yEave - 0.14f, hz1 + 0.24f, 0.90f, 0.86f, 0.82f, CustomWorldMat.SMELTER_BRICK)
            m.addBox(MatId.WALL_BRICK, px - 0.34f, hy0 + 1.08f, hz0 - 0.24f, px + 0.34f, yEave - 0.14f, hz0 + 0.04f, 0.86f, 0.82f, 0.78f, CustomWorldMat.SMELTER_BRICK)
            // Limestone pilaster capitals
            m.addBox(MatId.STONE_LIGHT, px - 0.40f, yEave - 0.56f, hz1 - 0.04f, px + 0.40f, yEave - 0.36f, hz1 + 0.30f, 0.88f, 0.85f, 0.80f, CustomWorldMat.PALACE_LIMESTONE)
            // Forged wrought-iron X-anchor tie-rod star bolted on upper pilaster face
            val sy = yEave - 1.15f
            m.addBeam(MatId.CANVAS_COLOR, px - 0.24f, sy - 0.24f, hz1 + 0.27f, px + 0.24f, sy + 0.24f, hz1 + 0.27f, 0.042f, 0.042f, 5, 0.82f, 0.84f, 0.88f, CustomWorldMat.SMELTER_IRON)
            m.addBeam(MatId.CANVAS_COLOR, px - 0.24f, sy + 0.24f, hz1 + 0.27f, px + 0.24f, sy - 0.24f, hz1 + 0.27f, 0.042f, 0.042f, 5, 0.82f, 0.84f, 0.88f, CustomWorldMat.SMELTER_IRON)
        }

        // Front (South) Facade: 4 True Voussoir-Arched Multi-Pane Glowing Foundry Windows!
        for (wx in listOf(-10.5f, -6.3f, 6.3f, 10.5f)) {
            m.addArchedFoundryWindowZ(wx, hy0 + 2.05f, hz1, halfW = 1.05f, rectH = 1.95f, facingSign = 1f)
        }
        // North Rear Facade: 4 Arched Foundry Windows (warm glowing back hearths)
        for (wx in listOf(-10.5f, -6.3f, 6.3f, 10.5f)) {
            m.addArchedFoundryWindowZ(wx, hy0 + 2.15f, hz0, halfW = 1.00f, rectH = 1.85f, facingSign = -1f, glowR = 0.96f, glowG = 0.60f, glowB = 0.28f)
        }
        // Side (West & East) Facades: Twin Arched Windows each
        for (wz in listOf(-12.6f, -9.2f)) {
            m.addArchedFoundryWindowX(hx0, hy0 + 2.15f, wz, halfW = 0.95f, rectH = 1.80f, facingSign = -1f)
            m.addArchedFoundryWindowX(hx1, hy0 + 2.15f, wz, halfW = 0.95f, rectH = 1.80f, facingSign = 1f)
        }

        // Monumental Heavy Riveted Sliding Steel Blast Doors (Center South Facade, x = -3.2..3.2)!
        // Overhead rolled-iron door track rail & mounting brackets
        m.addBox(MatId.CANVAS_COLOR, -5.2f, hy0 + 4.32f, hz1 + 0.06f, 5.2f, hy0 + 4.54f, hz1 + 0.34f, 0.84f, 0.86f, 0.90f, CustomWorldMat.SMELTER_IRON)
        // Dressed limestone portal surround
        m.addBox(MatId.STONE_LIGHT, -3.45f, hy0 + 0.08f, hz1 - 0.04f, -3.05f, hy0 + 4.30f, hz1 + 0.24f, 0.86f, 0.83f, 0.78f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.STONE_LIGHT, 3.05f, hy0 + 0.08f, hz1 - 0.04f, 3.45f, hy0 + 4.30f, hz1 + 0.24f, 0.86f, 0.83f, 0.78f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.STONE_LIGHT, -3.55f, hy0 + 4.00f, hz1 - 0.04f, 3.55f, hy0 + 4.34f, hz1 + 0.28f, 0.88f, 0.85f, 0.80f, CustomWorldMat.PALACE_LIMESTONE)
        // Deep recessed dark foundry interior behind the parted blast doors + glowing lower coal hearth
        // (paired with live 3D flickering flames & rising sparks from SmelterFireRenderer!)
        m.addQuad(
            MatId.CANVAS_COLOR,
            -3.05f, hy0 + 0.14f, hz1 + 0.02f,
            3.05f, hy0 + 0.14f, hz1 + 0.02f,
            3.05f, hy0 + 4.00f, hz1 + 0.02f,
            -3.05f, hy0 + 4.00f, hz1 + 0.02f,
            0f, 0f, 1.4f, 1.4f, 0.16f, 0.07f, 0.04f, CustomWorldMat.SMELTER_BRICK
        )
        // Incandescent lower ember hearth bed glowing at the threshold of the parted blast doors
        m.addBox(
            MatId.CANVAS_COLOR,
            -1.02f, hy0 + 0.12f, hz1 + 0.03f,
            1.02f, hy0 + 0.56f, hz1 + 0.22f,
            1.14f, 0.88f, 0.48f, CustomWorldMat.SMELTER_MOLTEN
        )
        // Left & Right Heavy Riveted Steel Sliding Door Leaves (parted open ~1.7m in center!)
        for ((xL, xR) in listOf(-3.45f to -0.88f, 0.88f to 3.45f)) {
            m.addBox(MatId.CANVAS_COLOR, xL, hy0 + 0.14f, hz1 + 0.12f, xR, hy0 + 4.04f, hz1 + 0.28f, 0.86f, 0.88f, 0.92f, CustomWorldMat.SMELTER_IRON)
            // Forged iron diagonal X-bracing & middle locking bar
            m.addBeam(MatId.CANVAS_COLOR, xL + 0.12f, hy0 + 0.28f, hz1 + 0.30f, xR - 0.12f, hy0 + 3.90f, hz1 + 0.30f, 0.055f, 0.055f, 6, 0.74f, 0.76f, 0.80f, CustomWorldMat.SMELTER_IRON)
            m.addBeam(MatId.CANVAS_COLOR, xL + 0.12f, hy0 + 3.90f, hz1 + 0.30f, xR - 0.12f, hy0 + 0.28f, hz1 + 0.30f, 0.055f, 0.055f, 6, 0.74f, 0.76f, 0.80f, CustomWorldMat.SMELTER_IRON)
            m.addBox(MatId.CANVAS_COLOR, xL, hy0 + 1.98f, hz1 + 0.26f, xR, hy0 + 2.22f, hz1 + 0.35f, 0.76f, 0.78f, 0.82f, CustomWorldMat.SMELTER_IRON)
            // Overhead trolley roller wheels hanging on the track rail
            for (rx in listOf(xL + 0.45f, xR - 0.45f)) {
                m.addBox(MatId.CANVAS_COLOR, rx - 0.10f, hy0 + 4.02f, hz1 + 0.16f, rx + 0.10f, hy0 + 4.46f, hz1 + 0.32f, 0.78f, 0.80f, 0.84f, CustomWorldMat.SMELTER_IRON)
                m.addBeam(MatId.CANVAS_COLOR, rx, hy0 + 4.44f, hz1 + 0.14f, rx, hy0 + 4.44f, hz1 + 0.38f, 0.13f, 0.13f, 8, 0.90f, 0.86f, 0.72f, CustomWorldMat.PALACE_GOLD, capEnds = true)
            }
        }

        // West & East Brick Gable Triangles + Circular Wrought-Iron Oculus Rose-Vents!
        m.addTri(MatId.WALL_BRICK, hx0, yEave, hz0, hx0, yEave, hz1, hx0, yRidge, zMid, 0f, 0f, 3.0f, 0f, 1.5f, 1.4f, 0.92f, 0.88f, 0.84f, CustomWorldMat.SMELTER_BRICK)
        m.addTri(MatId.WALL_BRICK, hx1, yEave, hz1, hx1, yEave, hz0, hx1, yRidge, zMid, 0f, 0f, 3.0f, 0f, 1.5f, 1.4f, 0.96f, 0.92f, 0.88f, CustomWorldMat.SMELTER_BRICK)
        // Limestone gable rake copings
        for (gx in listOf(hx0, hx1)) {
            val sgn = if (gx < 0f) -1f else 1f
            m.addBeam(MatId.STONE_LIGHT, gx + sgn * 0.08f, yEave - 0.06f, hz0 - 0.38f, gx + sgn * 0.08f, yRidge + 0.10f, zMid, 0.18f, 0.18f, 6, 0.86f, 0.83f, 0.78f, CustomWorldMat.PALACE_LIMESTONE, capEnds = true)
            m.addBeam(MatId.STONE_LIGHT, gx + sgn * 0.08f, yEave - 0.06f, hz1 + 0.38f, gx + sgn * 0.08f, yRidge + 0.10f, zMid, 0.18f, 0.18f, 6, 0.86f, 0.83f, 0.78f, CustomWorldMat.PALACE_LIMESTONE, capEnds = true)
            // Circular oculus furnace vent in gable peak
            val oy = yEave + 1.25f
            val oxV = gx + sgn * 0.06f
            val oSegs = 12
            val oR = 0.78f
            for (i in 0 until oSegs) {
                val a0 = i.toFloat() / oSegs * TWO_PI
                val a1 = (i + 1).toFloat() / oSegs * TWO_PI
                val z0 = zMid + cos(a0) * oR; val y0 = oy + sin(a0) * oR
                val z1 = zMid + cos(a1) * oR; val y1 = oy + sin(a1) * oR
                if (sgn > 0f) {
                    m.addTri(MatId.CANVAS_COLOR, oxV, oy, zMid, oxV, y1, z1, oxV, y0, z0, 0.5f, 0.5f, 0.8f, 0.8f, 0.2f, 0.8f, 1.00f, 0.72f, 0.34f, CustomWorldMat.SMELTER_MOLTEN)
                } else {
                    m.addTri(MatId.CANVAS_COLOR, oxV, oy, zMid, oxV, y0, z0, oxV, y1, z1, 0.5f, 0.5f, 0.2f, 0.8f, 0.8f, 0.8f, 1.00f, 0.72f, 0.34f, CustomWorldMat.SMELTER_MOLTEN)
                }
                m.addBeam(MatId.STONE_LIGHT, oxV + sgn * 0.05f, oy + sin(a0) * (oR + 0.10f), zMid + cos(a0) * (oR + 0.10f), oxV + sgn * 0.05f, oy + sin(a1) * (oR + 0.10f), zMid + cos(a1) * (oR + 0.10f), 0.10f, 0.10f, 6, 0.86f, 0.83f, 0.78f, CustomWorldMat.PALACE_LIMESTONE)
                if (i % 2 == 0) {
                    m.addBeam(MatId.CANVAS_COLOR, oxV + sgn * 0.04f, oy, zMid, oxV + sgn * 0.04f, y0, z0, 0.032f, 0.032f, 5, 0.80f, 0.82f, 0.86f, CustomWorldMat.SMELTER_IRON)
                }
            }
        }

        // Pitched Slate-Tile Industrial Roof (`PALACE_MANSARD`) with exposed timber eaves rafters!
        val ov = 0.52f
        m.addQuad(
            MatId.ROOF_SLATE,
            hx0 - ov, yEave - 0.18f, hz1 + ov,
            hx1 + ov, yEave - 0.18f, hz1 + ov,
            hx1 + ov, yRidge, zMid,
            hx0 - ov, yRidge, zMid,
            0f, 0f, 7.5f, 2.8f, 0.76f, 0.78f, 0.82f, CustomWorldMat.PALACE_MANSARD, doubleSided = true
        )
        m.addQuad(
            MatId.ROOF_SLATE,
            hx1 + ov, yEave - 0.18f, hz0 - ov,
            hx0 - ov, yEave - 0.18f, hz0 - ov,
            hx0 - ov, yRidge, zMid,
            hx1 + ov, yRidge, zMid,
            0f, 0f, 7.5f, 2.8f, 0.70f, 0.72f, 0.76f, CustomWorldMat.PALACE_MANSARD, doubleSided = true
        )
        // Exposed wrought-iron roof truss ribs along the slate slope
        for (rx in listOf(-8.4f, -4.2f, 0f, 4.2f, 8.4f)) {
            m.addBeam(MatId.CANVAS_COLOR, rx, yEave - 0.14f, hz1 + ov, rx, yRidge + 0.06f, zMid, 0.075f, 0.075f, 6, 0.82f, 0.84f, 0.88f, CustomWorldMat.SMELTER_IRON)
            m.addBeam(MatId.CANVAS_COLOR, rx, yEave - 0.14f, hz0 - ov, rx, yRidge + 0.06f, zMid, 0.075f, 0.075f, 6, 0.80f, 0.82f, 0.86f, CustomWorldMat.SMELTER_IRON)
        }

        // Elevated Clerestory Heat-Exhaust Monitor with Glowing Louver Slats (`SMELTER_MOLTEN` + `SMELTER_IRON`)
        val mx0 = -9.6f; val mx1 = 9.6f
        val mz0 = zMid - 1.38f; val mz1 = zMid + 1.38f
        val my0 = yRidge - 0.32f; val my1 = yRidge + 1.28f; val myTop = my1 + 0.82f
        // Glowing interior hearth light radiating through the clerestory monitor
        m.addBox(MatId.CANVAS_COLOR, mx0 + 0.18f, my0 + 0.16f, mz0 + 0.18f, mx1 - 0.18f, my1 - 0.08f, mz1 - 0.18f, 1.02f, 0.76f, 0.42f, CustomWorldMat.SMELTER_MOLTEN)
        // Riveted iron structural columns & horizontal angled louver slats
        for (i in 0..12) {
            val px = mx0 + (mx1 - mx0) * (i / 12f)
            m.addBox(MatId.CANVAS_COLOR, px - 0.08f, my0, mz1 - 0.08f, px + 0.08f, my1, mz1 + 0.08f, 0.80f, 0.82f, 0.86f, CustomWorldMat.SMELTER_IRON)
            m.addBox(MatId.CANVAS_COLOR, px - 0.08f, my0, mz0 - 0.08f, px + 0.08f, my1, mz0 + 0.08f, 0.80f, 0.82f, 0.86f, CustomWorldMat.SMELTER_IRON)
        }
        for (lv in 0 until 4) {
            val ly = my0 + 0.34f + lv * 0.28f
            m.addBox(MatId.CANVAS_COLOR, mx0, ly, mz1 - 0.02f, mx1, ly + 0.10f, mz1 + 0.16f, 0.78f, 0.80f, 0.84f, CustomWorldMat.SMELTER_IRON)
            m.addBox(MatId.CANVAS_COLOR, mx0, ly, mz0 - 0.16f, mx1, ly + 0.10f, mz0 + 0.02f, 0.78f, 0.80f, 0.84f, CustomWorldMat.SMELTER_IRON)
        }
        // End brick/iron gables of monitor + slate monitor roof + ridge cresting
        m.addBox(MatId.CANVAS_COLOR, mx0 - 0.06f, my0, mz0, mx0 + 0.12f, my1, mz1, 0.82f, 0.84f, 0.88f, CustomWorldMat.SMELTER_IRON)
        m.addBox(MatId.CANVAS_COLOR, mx1 - 0.12f, my0, mz0, mx1 + 0.06f, my1, mz1, 0.82f, 0.84f, 0.88f, CustomWorldMat.SMELTER_IRON)
        m.addQuad(MatId.ROOF_SLATE, mx0 - 0.32f, my1 - 0.06f, mz1 + 0.32f, mx1 + 0.32f, my1 - 0.06f, mz1 + 0.32f, mx1 + 0.32f, myTop, zMid, mx0 - 0.32f, myTop, zMid, 0f, 0f, 5.5f, 1.4f, 0.76f, 0.78f, 0.82f, CustomWorldMat.PALACE_MANSARD, doubleSided = true)
        m.addQuad(MatId.ROOF_SLATE, mx1 + 0.32f, my1 - 0.06f, mz0 - 0.32f, mx0 - 0.32f, my1 - 0.06f, mz0 - 0.32f, mx0 - 0.32f, myTop, zMid, mx1 + 0.32f, myTop, zMid, 0f, 0f, 5.5f, 1.4f, 0.70f, 0.72f, 0.76f, CustomWorldMat.PALACE_MANSARD, doubleSided = true)
        m.addBox(MatId.CANVAS_COLOR, mx0 - 0.34f, myTop - 0.04f, zMid - 0.14f, mx1 + 0.34f, myTop + 0.16f, zMid + 0.14f, 0.84f, 0.86f, 0.90f, CustomWorldMat.SMELTER_IRON)

        // 3 Riveted Sheet-Iron Roof Exhaust Ventilator Cowls along the Monitor Ridge
        for (vx in listOf(-5.6f, 0f, 5.6f)) {
            m.addCylinder(MatId.CANVAS_COLOR, vx, myTop + 0.06f, zMid, 0.42f, 0.36f, 0.92f, 10, 0.82f, 0.84f, 0.88f, CustomWorldMat.SMELTER_IRON)
            m.addCylinder(MatId.CANVAS_COLOR, vx, myTop + 1.06f, zMid, 0.62f, 0.08f, 0.42f, 10, 0.86f, 0.88f, 0.92f, CustomWorldMat.SMELTER_IRON)
            for (st in 0 until 4) {
                val a = st * PI.toFloat() * 0.5f
                m.addBeam(MatId.CANVAS_COLOR, vx + cos(a) * 0.34f, myTop + 0.86f, zMid + sin(a) * 0.34f, vx + cos(a) * 0.42f, myTop + 1.12f, zMid + sin(a) * 0.42f, 0.032f, 0.032f, 5, 0.78f, 0.80f, 0.84f, CustomWorldMat.SMELTER_IRON)
            }
        }

        // MONUMENTAL TWIN TAPERED VICTORIAN INDUSTRIAL SMOKESTACKS!
        // Preserves exact coordinates & heights aligned with buildSmelterSmokeOrigins():
        // East Stack (12.6, -11.4, 17.5m) & West Stack (-11.2, -11.6, 15.4m) — strictly below Town Hall!
        fun buildSmokestack(sx: Float, sz: Float, totalH: Float, baseR: Float, topR: Float) {
            val sy0 = m.gy(sx, sz) - 0.12f
            val pedH = 3.25f
            m.addShadowBlob(sx, sz, baseR * 2.4f, baseR * 2.4f)

            // Stepped Square-to-Octagonal Dressed Limestone & Brick Pedestal Base
            val pw = baseR * 1.18f
            m.addBox(MatId.STONE_LIGHT, sx - pw - 0.24f, sy0, sz - pw - 0.24f, sx + pw + 0.24f, sy0 + 0.85f, sz + pw + 0.24f, 0.82f, 0.79f, 0.75f, CustomWorldMat.PALACE_LIMESTONE)
            m.addBox(MatId.WALL_BRICK, sx - pw, sy0 + 0.85f, sz - pw, sx + pw, sy0 + pedH - 0.38f, sz + pw, 0.94f, 0.90f, 0.86f, CustomWorldMat.SMELTER_BRICK)
            // Dressed limestone pedestal corner quoins & stepped cornice cap
            m.addBox(MatId.STONE_LIGHT, sx - pw - 0.20f, sy0 + pedH - 0.38f, sz - pw - 0.20f, sx + pw + 0.20f, sy0 + pedH, sz + pw + 0.20f, 0.86f, 0.83f, 0.78f, CustomWorldMat.PALACE_LIMESTONE)
            // Octagonal stone transition collar
            m.addCylinder(MatId.STONE_LIGHT, sx, sy0 + pedH, sz, baseR * 1.12f, baseR * 1.01f, 0.75f, 8, 0.84f, 0.81f, 0.76f, CustomWorldMat.PALACE_LIMESTONE)

            // 14-Segment Tapered Brick Shaft in 3 Gradated Soot-Weathering Tiers (`SMELTER_BRICK`)!
            val shaftStart = sy0 + pedH + 0.75f
            val shaftH = totalH - (pedH + 0.75f) - 1.15f
            val tiers = 3
            for (t in 0 until tiers) {
                val f0 = t.toFloat() / tiers
                val f1 = (t + 1).toFloat() / tiers
                val r0 = baseR + (topR - baseR) * f0
                val r1 = baseR + (topR - baseR) * f1
                val ty0 = shaftStart + shaftH * f0
                val th = shaftH / tiers
                // Subtle realistic coal-soot darkening toward the chimney top
                val soot = 0.98f - t * 0.11f
                m.addCylinder(
                    MatId.WALL_BRICK, sx, ty0, sz, r0, r1, th, 14,
                    soot, soot * 0.95f, soot * 0.92f, CustomWorldMat.SMELTER_BRICK, capTop = false,
                    uvRepeatU = 3.2f, uvScaleV = 0.45f
                )
            }

            // 6 Riveted Cast-Iron Compression Tension Bands (`SMELTER_IRON`) around the chimney shaft
            for (b in 0 until 6) {
                val frac = 0.12f + b * 0.16f
                val by = shaftStart + shaftH * frac
                val br = baseR + (topR - baseR) * frac + 0.085f
                m.addCylinder(MatId.CANVAS_COLOR, sx, by, sz, br, br, 0.18f, 14, 0.80f, 0.82f, 0.86f, CustomWorldMat.SMELTER_IRON, capTop = false)
            }

            // Bolted External Wrought-Iron Steeplejack Maintenance Ladder up the South-Front side!
            val ladR0 = baseR + 0.16f
            val ladR1 = topR + 0.16f
            val ladY0 = shaftStart - 0.4f
            val ladY1 = shaftStart + shaftH + 0.15f
            m.addBeam(MatId.CANVAS_COLOR, sx - 0.19f, ladY0, sz + ladR0, sx - 0.19f, ladY1, sz + ladR1, 0.032f, 0.032f, 5, 0.78f, 0.80f, 0.84f, CustomWorldMat.SMELTER_IRON)
            m.addBeam(MatId.CANVAS_COLOR, sx + 0.19f, ladY0, sz + ladR0, sx + 0.19f, ladY1, sz + ladR1, 0.032f, 0.032f, 5, 0.78f, 0.80f, 0.84f, CustomWorldMat.SMELTER_IRON)
            val rungs = ((ladY1 - ladY0) / 0.56f).toInt()
            for (rg in 0..rungs) {
                val ft = rg.toFloat() / max(1, rungs)
                val ry = ladY0 + (ladY1 - ladY0) * ft
                val rz = sz + ladR0 + (ladR1 - ladR0) * ft
                m.addBeam(MatId.CANVAS_COLOR, sx - 0.19f, ry, rz, sx + 0.19f, ry, rz, 0.024f, 0.024f, 5, 0.76f, 0.78f, 0.82f, CustomWorldMat.SMELTER_IRON)
            }

            // Multi-Tier Corbeled Brick & Limestone Flared Crown + Iron Arrestor Ring + Glowing Inner Flue!
            val cyCrown = shaftStart + shaftH
            m.addCylinder(MatId.WALL_BRICK, sx, cyCrown, sz, topR, topR * 1.24f, 0.52f, 14, 0.72f, 0.68f, 0.65f, CustomWorldMat.SMELTER_BRICK, capTop = false)
            m.addCylinder(MatId.STONE_LIGHT, sx, cyCrown + 0.52f, sz, topR * 1.26f, topR * 1.28f, 0.28f, 14, 0.78f, 0.75f, 0.71f, CustomWorldMat.PALACE_LIMESTONE, capTop = false)
            m.addCylinder(MatId.CANVAS_COLOR, sx, cyCrown + 0.80f, sz, topR * 1.18f, topR * 1.06f, 0.35f, 14, 0.72f, 0.74f, 0.78f, CustomWorldMat.SMELTER_IRON, capTop = true)
            // Faint incandescent flue glow deep inside the chimney lip (`SMELTER_MOLTEN`)
            m.addCylinder(MatId.CANVAS_COLOR, sx, cyCrown + 1.14f, sz, topR * 0.74f, topR * 0.74f, 0.04f, 12, 0.94f, 0.42f, 0.14f, CustomWorldMat.SMELTER_MOLTEN, capTop = true)
        }

        buildSmokestack(12.6f, -11.4f, totalH = 17.5f, baseR = 1.62f, topR = 0.84f)
        buildSmokestack(-11.2f, -11.6f, totalH = 15.4f, baseR = 1.46f, topR = 0.76f)

        // Heavy Riveted Sheet-Iron Flue Ducts with Bolted Flange Collars connecting Hall -> Smokestacks
        fun addFlueDuct(x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float, rad: Float) {
            m.addBeam(MatId.CANVAS_COLOR, x0, y0, z0, x1, y1, z1, rad, rad, 10, 0.82f, 0.84f, 0.88f, CustomWorldMat.SMELTER_IRON, capEnds = true)
            for (ft in listOf(0.25f, 0.55f, 0.82f)) {
                val fx = x0 + (x1 - x0) * ft; val fy = y0 + (y1 - y0) * ft; val fz = z0 + (z1 - z0) * ft
                m.addBeam(MatId.CANVAS_COLOR, fx - 0.06f, fy, fz, fx + 0.06f, fy, fz, rad * 1.16f, rad * 1.16f, 10, 0.76f, 0.78f, 0.82f, CustomWorldMat.SMELTER_IRON, capEnds = true)
            }
        }
        addFlueDuct(9.2f, yEave - 0.6f, -11.2f, 12.2f, hy0 + 4.4f, -11.4f, 0.64f)
        addFlueDuct(-8.6f, yEave - 0.6f, -11.4f, -11.0f, hy0 + 4.2f, -11.6f, 0.58f)
    }

    // =========================================================================
    // 3. VICTORIAN BLAST FURNACE, COWPER HOT-BLAST STOVE, BELLOWS & CASTING BED
    // =========================================================================
    private fun buildBlastFurnaceAndCowperStove(m: SmelterMeshBuilder) {
        val fx = -4.2f; val fz = -2.8f
        val fy0 = m.gy(fx, fz) - 0.08f
        m.addShadowBlob(fx, fz, 5.2f, 5.0f)

        // 1. Heavy Octagonal Dressed Limestone Hearth Base (`PALACE_LIMESTONE`) + Iron Buckstays
        m.addCylinder(MatId.STONE_LIGHT, fx, fy0, fz, 3.22f, 2.98f, 0.95f, 8, 0.82f, 0.79f, 0.75f, CustomWorldMat.PALACE_LIMESTONE)
        m.addCylinder(MatId.WALL_BRICK, fx, fy0 + 0.95f, fz, 2.94f, 2.66f, 1.85f, 8, 0.94f, 0.88f, 0.84f, CustomWorldMat.SMELTER_BRICK)
        m.addCylinder(MatId.STONE_LIGHT, fx, fy0 + 2.80f, fz, 2.78f, 2.74f, 0.28f, 8, 0.86f, 0.83f, 0.78f, CustomWorldMat.PALACE_LIMESTONE)
        // 8 heavy forged iron vertical buckstay clamp columns around the stone hearth
        for (i in 0 until 8) {
            val ang = i.toFloat() / 8f * TWO_PI + PI.toFloat() / 8f
            val bx = fx + cos(ang) * 2.92f
            val bz = fz + sin(ang) * 2.92f
            m.addBeam(MatId.CANVAS_COLOR, bx, fy0 + 0.10f, bz, fx + cos(ang) * 2.70f, fy0 + 3.05f, fz + sin(ang) * 2.70f, 0.11f, 0.10f, 6, 0.80f, 0.82f, 0.86f, CustomWorldMat.SMELTER_IRON)
        }

        // 2. Riveted Cast-Iron Boiler-Plate Bosch & Tapered Stack (`SMELTER_IRON`, 14 segs!)
        m.addCylinder(MatId.CANVAS_COLOR, fx, fy0 + 3.08f, fz, 2.52f, 2.26f, 2.40f, 14, 0.88f, 0.90f, 0.94f, CustomWorldMat.SMELTER_IRON, capTop = false)
        m.addCylinder(MatId.CANVAS_COLOR, fx, fy0 + 5.48f, fz, 2.26f, 1.66f, 3.35f, 14, 0.84f, 0.86f, 0.90f, CustomWorldMat.SMELTER_IRON, capTop = false)
        // 5 projecting riveted iron flange hoop collars up the blast furnace body
        for ((hy, hr) in listOf(
            3.12f to 2.62f, 4.45f to 2.46f, 5.52f to 2.34f, 6.85f to 2.08f, 8.65f to 1.76f
        )) {
            m.addCylinder(MatId.CANVAS_COLOR, fx, fy0 + hy, fz, hr, hr, 0.18f, 14, 0.76f, 0.78f, 0.82f, CustomWorldMat.SMELTER_IRON, capTop = false)
        }

        // 3. Circular Hot-Blast Bustle Pipe Encircling the Belly + 6 Radial Tuyere Injection Nozzles!
        val bustleY = fy0 + 3.35f
        val bustleR = 3.08f
        val bSegs = 14
        for (i in 0 until bSegs) {
            val a0 = i.toFloat() / bSegs * TWO_PI
            val a1 = (i + 1).toFloat() / bSegs * TWO_PI
            m.addBeam(
                MatId.CANVAS_COLOR,
                fx + cos(a0) * bustleR, bustleY, fz + sin(a0) * bustleR,
                fx + cos(a1) * bustleR, bustleY, fz + sin(a1) * bustleR,
                0.30f, 0.30f, 8, 0.86f, 0.88f, 0.92f, CustomWorldMat.SMELTER_IRON, capEnds = true
            )
            // 6 goose-neck tuyere blowpipes curving down into the furnace hearth (avoiding South tapping arch)
            if (i % 2 == 0 && i != 4) {
                val c = cos(a0); val sn = sin(a0)
                val elbowX = fx + c * (bustleR + 0.14f)
                val elbowZ = fz + sn * (bustleR + 0.14f)
                m.addBeam(MatId.CANVAS_COLOR, fx + c * bustleR, bustleY, fz + sn * bustleR, elbowX, fy0 + 2.30f, elbowZ, 0.14f, 0.13f, 6, 0.80f, 0.82f, 0.86f, CustomWorldMat.SMELTER_IRON, capEnds = true)
                m.addBeam(MatId.CANVAS_COLOR, elbowX, fy0 + 2.30f, elbowZ, fx + c * 2.52f, fy0 + 1.95f, fz + sn * 2.52f, 0.13f, 0.11f, 6, 0.88f, 0.84f, 0.76f, CustomWorldMat.SMELTER_IRON, capEnds = true)
                // Glowing red-hot sight peephole on each tuyere elbow!
                m.addSphere(MatId.CANVAS_COLOR, elbowX + c * 0.08f, fy0 + 2.30f, elbowZ + sn * 0.08f, 0.075f, 0.075f, 0.075f, 4, 6, 1.04f, 0.72f, 0.34f, CustomWorldMat.SMELTER_MOLTEN)
            }
        }

        // 4. Elevated Charging Catwalk Gallery (y + 7.45m) + Iron Handrail + Furnace Throat Flame Crown!
        val catY = fy0 + 7.45f
        m.addCylinder(MatId.CANVAS_COLOR, fx, catY - 0.14f, fz, 2.74f, 2.86f, 0.18f, 14, 0.78f, 0.80f, 0.84f, CustomWorldMat.SMELTER_IRON)
        for (i in 0 until 14) {
            val a0 = i.toFloat() / 14f * TWO_PI
            val a1 = (i + 1).toFloat() / 14f * TWO_PI
            val rx0 = fx + cos(a0) * 2.82f; val rz0 = fz + sin(a0) * 2.82f
            val rx1 = fx + cos(a1) * 2.82f; val rz1 = fz + sin(a1) * 2.82f
            // Knee-brace brackets under gallery floor
            if (i % 2 == 0) {
                m.addBeam(MatId.CANVAS_COLOR, fx + cos(a0) * 1.98f, catY - 0.92f, fz + sin(a0) * 1.98f, rx0, catY - 0.12f, rz0, 0.062f, 0.062f, 5, 0.76f, 0.78f, 0.82f, CustomWorldMat.SMELTER_IRON)
            }
            // Leave narrow gap on the West-Southwest side where the inclined charging trestle joins
            if (cos(a0) < -0.68f && sin(a0) > -0.25f && sin(a0) < 0.55f) continue
            m.addBeam(MatId.CANVAS_COLOR, rx0, catY, rz0, rx0, catY + 0.96f, rz0, 0.040f, 0.040f, 5, 0.78f, 0.80f, 0.84f, CustomWorldMat.SMELTER_IRON)
            m.addBeam(MatId.CANVAS_COLOR, rx0, catY + 0.94f, rz0, rx1, catY + 0.94f, rz1, 0.036f, 0.036f, 5, 0.78f, 0.80f, 0.84f, CustomWorldMat.SMELTER_IRON)
            m.addBeam(MatId.CANVAS_COLOR, rx0, catY + 0.48f, rz0, rx1, catY + 0.48f, rz1, 0.028f, 0.028f, 5, 0.76f, 0.78f, 0.82f, CustomWorldMat.SMELTER_IRON)
        }
        // Top Charging Bell-Hopper Cone & Glowing Furnace Throat Ember Bed (live 3D flare flames rise above!)
        m.addCylinder(MatId.CANVAS_COLOR, fx, fy0 + 8.83f, fz, 1.72f, 1.56f, 0.82f, 14, 0.76f, 0.78f, 0.82f, CustomWorldMat.SMELTER_IRON, capTop = false)
        m.addCylinder(MatId.CANVAS_COLOR, fx, fy0 + 9.50f, fz, 1.42f, 1.42f, 0.14f, 14, 1.12f, 0.84f, 0.42f, CustomWorldMat.SMELTER_MOLTEN, capTop = true)
        m.addCylinder(MatId.CANVAS_COLOR, fx, fy0 + 9.60f, fz, 0.62f, 0.24f, 0.26f, 10, 0.42f, 0.34f, 0.30f, CustomWorldMat.SMELTER_IRON, capTop = true)
        // 4 Iron Spark-Arrestor Hood Columns + Overhead Conical Spark Deflector Canopy
        for (k in 0 until 4) {
            val a = k * PI.toFloat() * 0.5f + PI.toFloat() * 0.25f
            m.addBeam(MatId.CANVAS_COLOR, fx + cos(a) * 1.48f, fy0 + 9.55f, fz + sin(a) * 1.48f, fx + cos(a) * 1.32f, fy0 + 10.75f, fz + sin(a) * 1.32f, 0.07f, 0.06f, 6, 0.80f, 0.82f, 0.86f, CustomWorldMat.SMELTER_IRON)
        }
        m.addCylinder(MatId.CANVAS_COLOR, fx, fy0 + 10.70f, fz, 1.62f, 0.36f, 0.52f, 12, 0.78f, 0.80f, 0.84f, CustomWorldMat.SMELTER_IRON, capTop = true)

        // 5. COWPER HOT-BLAST REGENERATIVE STOVE TOWER at (-8.3, -5.0) (clear of workers & trestle!)
        val cx = -8.3f; val cz = -5.0f
        val cy0 = m.gy(cx, cz) - 0.08f
        m.addShadowBlob(cx, cz, 2.2f, 2.2f)
        m.addCylinder(MatId.STONE_LIGHT, cx, cy0, cz, 1.46f, 1.40f, 0.88f, 8, 0.82f, 0.79f, 0.75f, CustomWorldMat.PALACE_LIMESTONE)
        m.addCylinder(MatId.CANVAS_COLOR, cx, cy0 + 0.88f, cz, 1.30f, 1.28f, 6.45f, 14, 0.86f, 0.88f, 0.92f, CustomWorldMat.SMELTER_IRON, capTop = false)
        // Riveted hemispherical Cowper stove dome cap + iron top pressure relief valve
        m.addSphere(MatId.CANVAS_COLOR, cx, cy0 + 7.33f, cz, 1.28f, 1.18f, 1.28f, 5, 12, 0.84f, 0.86f, 0.90f, CustomWorldMat.SMELTER_IRON)
        m.addCylinder(MatId.CANVAS_COLOR, cx, cy0 + 8.45f, cz, 0.24f, 0.24f, 0.65f, 8, 0.88f, 0.82f, 0.66f, CustomWorldMat.PALACE_GOLD)
        // Riveted horizontal flange rings around the Cowper stove
        for (ry in listOf(1.9f, 3.6f, 5.3f, 7.1f)) {
            m.addCylinder(MatId.CANVAS_COLOR, cx, cy0 + ry, cz, 1.36f, 1.36f, 0.14f, 14, 0.76f, 0.78f, 0.82f, CustomWorldMat.SMELTER_IRON, capTop = false)
        }
        // Overhead Downcomer Top-Gas Pipe arching from Blast Furnace Throat -> Cowper Stove!
        m.addBeam(MatId.CANVAS_COLOR, fx - 1.35f, fy0 + 8.75f, fz - 0.95f, (fx + cx) * 0.5f, fy0 + 9.45f, (fz + cz) * 0.5f, 0.34f, 0.34f, 8, 0.82f, 0.84f, 0.88f, CustomWorldMat.SMELTER_IRON, capEnds = true)
        m.addBeam(MatId.CANVAS_COLOR, (fx + cx) * 0.5f, fy0 + 9.45f, (fz + cz) * 0.5f, cx + 0.72f, cy0 + 7.65f, cz + 0.52f, 0.34f, 0.34f, 8, 0.82f, 0.84f, 0.88f, CustomWorldMat.SMELTER_IRON, capEnds = true)
        // Lower Pre-Heated Hot-Blast Air Main connecting Cowper Stove -> Blast Furnace Bustle Pipe!
        m.addBeam(MatId.CANVAS_COLOR, cx + 1.10f, cy0 + 3.35f, cz + 0.65f, fx - 2.65f, bustleY, fz - 1.48f, 0.30f, 0.30f, 8, 0.88f, 0.86f, 0.84f, CustomWorldMat.SMELTER_IRON, capEnds = true)

        // 6. PLEATED LEATHER & OAK MECHANICAL BLAST BELLOWS + OVERHEAD WALKING BEAM at (0.55, -3.1)
        val bx = 0.55f; val bz = -3.1f
        val by0 = m.gy(bx, bz) + 0.04f
        // Heavy stone & oak bellows trestle
        m.addBox(MatId.STONE_LIGHT, bx - 1.45f, by0, bz - 1.15f, bx + 1.45f, by0 + 0.65f, bz + 1.15f, 0.82f, 0.79f, 0.75f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.TIMBER_DARK, bx - 1.55f, by0 + 0.65f, bz - 1.25f, bx + 1.55f, by0 + 0.90f, bz + 1.25f, 0.80f, 0.70f, 0.58f)
        // 5-tier pleated dark leather accordion folds
        for (pl in 0 until 5) {
            val py = by0 + 0.90f + pl * 0.28f
            val inset = if (pl % 2 == 0) 0.14f else 0.30f
            m.addBox(MatId.CANVAS_COLOR, bx - 1.40f + inset, py, bz - 1.12f + inset, bx + 1.40f - inset, py + 0.27f, bz + 1.12f - inset, 0.34f, 0.22f, 0.15f)
        }
        // Heavy oak upper bellows paddle bound with brass/iron corner straps
        m.addBox(MatId.TIMBER_DARK, bx - 1.58f, by0 + 2.28f, bz - 1.28f, bx + 1.58f, by0 + 2.58f, bz + 1.28f, 0.84f, 0.74f, 0.62f)
        m.addBox(MatId.CANVAS_COLOR, bx - 1.62f, by0 + 2.34f, bz - 1.32f, bx - 1.22f, by0 + 2.52f, bz + 1.32f, 0.92f, 0.84f, 0.60f, CustomWorldMat.PALACE_GOLD)
        // Forged iron blast tuyere nozzle feeding straight into the Blast Furnace hearth
        m.addBeam(MatId.CANVAS_COLOR, bx - 1.55f, by0 + 1.55f, bz, fx + 2.38f, fy0 + 1.75f, fz, 0.32f, 0.18f, 10, 0.84f, 0.86f, 0.90f, CustomWorldMat.SMELTER_IRON, capEnds = true)
        // Overhead Oak Rocking Walking-Beam Lever & Counterweight Iron Disks!
        m.addBox(MatId.TIMBER_DARK, bx + 1.20f, by0, bz - 0.85f, bx + 1.56f, by0 + 3.95f, bz - 0.55f, 0.76f, 0.66f, 0.54f)
        m.addBox(MatId.TIMBER_DARK, bx + 1.20f, by0, bz + 0.55f, bx + 1.56f, by0 + 3.95f, bz + 0.85f, 0.76f, 0.66f, 0.54f)
        m.addBeam(MatId.TIMBER_BARN, bx - 0.65f, by0 + 3.65f, bz, bx + 2.85f, by0 + 4.25f, bz, 0.18f, 0.15f, 6, 0.86f, 0.76f, 0.64f, capEnds = true)
        m.addBeam(MatId.CANVAS_COLOR, bx - 0.45f, by0 + 2.55f, bz, bx - 0.45f, by0 + 3.68f, bz, 0.055f, 0.055f, 6, 0.82f, 0.84f, 0.88f, CustomWorldMat.SMELTER_IRON)
        m.addCylinder(MatId.CANVAS_COLOR, bx + 2.65f, by0 + 3.55f, bz, 0.44f, 0.44f, 0.42f, 10, 0.80f, 0.82f, 0.86f, CustomWorldMat.SMELTER_IRON)

        // 7. TRUE 3D RECESSED ARCHED FIREBOX HEARTH & REFRACTORY PIG-IRON CASTING SAND BED!
        // Real open arched masonry firebox at (-4.2, -0.35) facing Stokers at (-5.8, 1.0) & (-2.5, 1.2)
        // Filled with a sculpted incandescent coal/molten bed + LIVE 3D flickering volumetric fire & sparks!
        val archZBack = fz + 2.02f
        val archZFront = fz + 2.90f
        val archOpenHalfW = 0.86f
        val archSpringY = fy0 + 1.16f
        // Left & Right heavy refractory brick jamb piers framing the deep open firebox
        m.addBox(MatId.WALL_BRICK, fx - 1.44f, fy0 + 0.04f, archZBack, fx - archOpenHalfW, fy0 + 2.48f, archZFront, 0.90f, 0.82f, 0.78f, CustomWorldMat.SMELTER_BRICK)
        m.addBox(MatId.WALL_BRICK, fx + archOpenHalfW, fy0 + 0.04f, archZBack, fx + 1.44f, fy0 + 2.48f, archZFront, 0.90f, 0.82f, 0.78f, CustomWorldMat.SMELTER_BRICK)
        // Upper masonry spandrel above the arch crown + stepped dressed limestone mantle cornice
        m.addBox(MatId.WALL_BRICK, fx - 1.44f, fy0 + 2.00f, archZBack, fx + 1.44f, fy0 + 2.48f, archZFront, 0.86f, 0.78f, 0.74f, CustomWorldMat.SMELTER_BRICK)
        m.addBox(MatId.STONE_LIGHT, fx - 1.54f, fy0 + 2.44f, archZBack - 0.04f, fx + 1.54f, fy0 + 2.76f, archZFront + 0.08f, 0.86f, 0.83f, 0.78f, CustomWorldMat.PALACE_LIMESTONE)
        // Deep soot-darkened curved refractory back wall & arched ceiling inside the firebox cavity
        m.addBox(MatId.WALL_BRICK, fx - archOpenHalfW - 0.04f, fy0 + 0.08f, archZBack - 0.06f, fx + archOpenHalfW + 0.04f, fy0 + 2.06f, archZBack + 0.16f, 0.22f, 0.09f, 0.05f, CustomWorldMat.SMELTER_BRICK)
        // True 8-segment semicircular forged-iron & firebrick voussoir arch rim + overhanging smoke-deflector hood
        val archSegs = 8
        for (ai in 0 until archSegs) {
            val a0 = PI.toFloat() * ai / archSegs
            val a1 = PI.toFloat() * (ai + 1) / archSegs
            val vr = archOpenHalfW + 0.08f
            val ax0 = fx + cos(a0) * vr; val ay0 = archSpringY + sin(a0) * (vr * 0.92f)
            val ax1 = fx + cos(a1) * vr; val ay1 = archSpringY + sin(a1) * (vr * 0.92f)
            m.addBeam(
                MatId.CANVAS_COLOR,
                ax0, ay0, archZFront + 0.03f,
                ax1, ay1, archZFront + 0.03f,
                0.11f, 0.11f, 6, 0.74f, 0.76f, 0.80f, CustomWorldMat.SMELTER_IRON, capEnds = true
            )
        }
        // Forged iron vertical buckstay frame straps & iron hearth threshold side-dogs
        m.addBox(MatId.CANVAS_COLOR, fx - 1.48f, fy0 + 0.06f, archZFront - 0.06f, fx - 1.32f, fy0 + 2.48f, archZFront + 0.06f, 0.78f, 0.80f, 0.84f, CustomWorldMat.SMELTER_IRON)
        m.addBox(MatId.CANVAS_COLOR, fx + 1.32f, fy0 + 0.06f, archZFront - 0.06f, fx + 1.48f, fy0 + 2.48f, archZFront + 0.06f, 0.78f, 0.80f, 0.84f, CustomWorldMat.SMELTER_IRON)
        // Sculpted 3D mounded bed of white-hot live coals & bubbling molten iron in the firebox base
        m.addBox(MatId.CANVAS_COLOR, fx - 0.82f, fy0 + 0.08f, archZBack + 0.14f, fx + 0.82f, fy0 + 0.34f, archZFront + 0.12f, 1.18f, 0.96f, 0.62f, CustomWorldMat.SMELTER_MOLTEN)
        m.addSphere(MatId.CANVAS_COLOR, fx, fy0 + 0.34f, archZBack + 0.44f, 0.72f, 0.24f, 0.42f, 4, 8, 1.24f, 1.04f, 0.72f, CustomWorldMat.SMELTER_MOLTEN)
        m.addSphere(MatId.CANVAS_COLOR, fx - 0.42f, fy0 + 0.28f, archZBack + 0.56f, 0.36f, 0.18f, 0.28f, 4, 6, 1.16f, 0.84f, 0.42f, CustomWorldMat.SMELTER_MOLTEN)
        m.addSphere(MatId.CANVAS_COLOR, fx + 0.42f, fy0 + 0.28f, archZBack + 0.56f, 0.36f, 0.18f, 0.28f, 4, 6, 1.16f, 0.84f, 0.42f, CustomWorldMat.SMELTER_MOLTEN)
        // Charred dark iron-grate firebox retainer bars flanking the tapping spout
        for (gx in listOf(-0.68f, -0.46f, 0.46f, 0.68f)) {
            m.addBeam(MatId.CANVAS_COLOR, fx + gx, fy0 + 0.14f, archZFront + 0.02f, fx + gx, fy0 + 0.62f, archZFront - 0.06f, 0.036f, 0.032f, 5, 0.34f, 0.30f, 0.28f, CustomWorldMat.SMELTER_IRON)
        }

        // Framed Refractory Casting Sand Bed (`STABLE_SAND`, x = -6.7..-1.7, z = 0.0..6.9)
        val bedY = m.gy(fx, 3.5f) + 0.08f
        m.addTerrainPatch(
            MatId.STONE_LIGHT, CustomWorldMat.STABLE_SAND,
            fx - 2.45f, 0.05f, fx + 2.45f, 6.85f, 6, 8, 0.115f, uvScale = 0.45f,
            r = 0.62f, g = 0.56f, b = 0.50f
        )
        // Heavy oak timber sand-bed retaining crib with iron corner plates
        m.addBox(MatId.TIMBER_DARK, fx - 2.62f, bedY, -0.06f, fx - 2.42f, bedY + 0.28f, 6.96f, 0.78f, 0.68f, 0.56f)
        m.addBox(MatId.TIMBER_DARK, fx + 2.42f, bedY, -0.06f, fx + 2.62f, bedY + 0.28f, 6.96f, 0.78f, 0.68f, 0.56f)
        m.addBox(MatId.TIMBER_DARK, fx - 2.62f, bedY, 6.78f, fx + 2.62f, bedY + 0.28f, 7.00f, 0.78f, 0.68f, 0.56f)

        // Main Refractory Runner Channel filled with Incandescent Liquid Iron (`SMELTER_MOLTEN`)!
        // Heat-gradient segments: blinding white-yellow at tapping spout -> fiery orange -> cherry slag
        val segsRun = 6
        for (sIdx in 0 until segsRun) {
            val z0 = 0.02f + sIdx * 1.08f
            val z1 = z0 + 1.09f
            val heat = 1f - sIdx / (segsRun - 1f)
            val mr = 0.92f + heat * 0.20f
            val mg = 0.42f + heat * 0.58f
            val mb = 0.18f + heat * 0.64f
            // Refractory brick side curbs
            m.addBox(MatId.WALL_BRICK, fx - 0.56f, bedY + 0.04f, z0, fx - 0.34f, bedY + 0.26f, z1, 0.84f, 0.78f, 0.74f, CustomWorldMat.SMELTER_BRICK)
            m.addBox(MatId.WALL_BRICK, fx + 0.34f, bedY + 0.04f, z0, fx + 0.56f, bedY + 0.26f, z1, 0.84f, 0.78f, 0.74f, CustomWorldMat.SMELTER_BRICK)
            // Molten liquid steel river
            m.addBox(MatId.CANVAS_COLOR, fx - 0.34f, bedY + 0.06f, z0, fx + 0.34f, bedY + 0.22f, z1, mr, mg, mb, CustomWorldMat.SMELTER_MOLTEN)
        }
        // 14 Side Branch Pig-Iron Casting Molds (7 Left + 7 Right) fed by molten side runners!
        for (row in 0 until 7) {
            val mz = 0.65f + row * 0.86f
            val heat = 1f - row / 7.5f
            val mr = 0.90f + heat * 0.18f
            val mg = 0.38f + heat * 0.52f
            val mb = 0.16f + heat * 0.48f
            for (side in listOf(-1f, 1f)) {
                val xNear = fx + side * 0.42f
                val xFar = fx + side * 2.16f
                val xa = min(xNear, xFar); val xb = max(xNear, xFar)
                // Refractory sand mold ridge frame
                m.addBox(MatId.WALL_BRICK, xa - 0.06f, bedY + 0.04f, mz - 0.24f, xb + 0.06f, bedY + 0.20f, mz + 0.24f, 0.74f, 0.68f, 0.64f, CustomWorldMat.SMELTER_BRICK)
                // Glowing molten pig-iron bar filling the mold cavity
                m.addBox(MatId.CANVAS_COLOR, xa, bedY + 0.08f, mz - 0.14f, xb, bedY + 0.23f, mz + 0.14f, mr, mg, mb, CustomWorldMat.SMELTER_MOLTEN)
            }
        }
    }

    // =========================================================================
    // 4. RAW ORE BUNKERS, NARROW-GAUGE RAILWAY & INCLINED SKIP-HOIST TRESTLE
    // =========================================================================
    private fun buildOreBunkersAndMinecartTrestle(m: SmelterMeshBuilder) {
        // 3 Heavy Timber-Cribbed Raw Material Bunkers (West Yard: x = -19.2..-13.4)
        fun addOreBunker(
            cx: Float, cz: Float,
            halfX: Float, halfZ: Float,
            mat: MatId, custom: CustomWorldMat,
            r: Float, g: Float, b: Float,
            heapH: Float
        ) {
            val y0 = m.gy(cx, cz) + 0.04f
            val x0 = cx - halfX; val x1 = cx + halfX
            val z0 = cz - halfZ; val z1 = cz + halfZ
            // Timber cribbed back, North & South walls + iron corner straps (East side open for shoveling!)
            m.addBox(MatId.TIMBER_DARK, x0 - 0.20f, y0, z0 - 0.20f, x0 + 0.08f, y0 + 1.55f, z1 + 0.20f, 0.78f, 0.68f, 0.56f)
            m.addBox(MatId.TIMBER_DARK, x0, y0, z0 - 0.20f, x1, y0 + 1.32f, z0 + 0.06f, 0.80f, 0.70f, 0.58f)
            m.addBox(MatId.TIMBER_DARK, x0, y0, z1 - 0.06f, x1, y0 + 1.32f, z1 + 0.20f, 0.80f, 0.70f, 0.58f)
            // Vertical timber buttress posts & riveted iron corner angle brackets
            for ((px, pz) in listOf(x0 to z0, x0 to z1, x1 to z0, x1 to z1)) {
                m.addBox(MatId.TIMBER_BARN, px - 0.16f, y0, pz - 0.16f, px + 0.16f, y0 + 1.68f, pz + 0.16f, 0.74f, 0.64f, 0.52f)
                m.addBox(MatId.CANVAS_COLOR, px - 0.19f, y0 + 1.10f, pz - 0.19f, px + 0.19f, y0 + 1.32f, pz + 0.19f, 0.82f, 0.84f, 0.88f, CustomWorldMat.SMELTER_IRON)
            }
            // Faceted multi-lobe mineral ore mound + angular scattered ore chunks!
            m.addSphere(mat, cx - 0.25f, y0 + 0.24f, cz, halfX * 0.92f, heapH, halfZ * 0.88f, 5, 10, r, g, b, custom)
            m.addSphere(mat, cx + 0.55f, y0 + 0.14f, cz - 0.45f, halfX * 0.54f, heapH * 0.68f, halfZ * 0.54f, 4, 8, r * 0.92f, g * 0.92f, b * 0.92f, custom)
            m.addSphere(mat, cx + 0.42f, y0 + 0.14f, cz + 0.52f, halfX * 0.58f, heapH * 0.62f, halfZ * 0.50f, 4, 8, r * 1.06f, g * 1.06f, b * 1.06f, custom)
            for (k in 0 until 6) {
                val a = k * 1.05f
                val ox = cx + 0.72f + cos(a) * 0.72f
                val oz = cz + sin(a) * (halfZ * 0.68f)
                m.addSphere(mat, ox, y0 + 0.16f, oz, 0.28f, 0.22f, 0.25f, 3, 6, r * (0.86f + (k % 3) * 0.10f), g * (0.86f + (k % 3) * 0.10f), b * (0.86f + (k % 3) * 0.10f), custom)
            }
            m.addShadowBlob(cx, cz, halfX * 1.25f, halfZ * 1.25f)
        }

        // Bunker 1 (North): Rust-Red Hematite Iron Ore
        addOreBunker(-16.4f, -2.4f, 2.5f, 1.85f, MatId.WALL_BRICK, CustomWorldMat.SMELTER_BRICK, 0.74f, 0.42f, 0.34f, 1.55f)
        // Bunker 2 (Center): Glossy Black Anthracite Coking Coal
        addOreBunker(-16.4f, 1.8f, 2.5f, 1.85f, MatId.CANVAS_COLOR, CustomWorldMat.SMELTER_IRON, 0.26f, 0.28f, 0.32f, 1.62f)
        // Bunker 3 (South): Crushed Pale Limestone Flux
        addOreBunker(-16.4f, 6.0f, 2.5f, 1.85f, MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, 0.90f, 0.87f, 0.81f, 1.38f)

        // Ground Narrow-Gauge Steel Railway running from Ore Bunkers (-13.2, 6.2) -> Hoist Foot (-12.0, 1.5)
        val railGauge = 0.56f
        val gRailSteps = 10
        for (i in 0 until gRailSteps) {
            val t0 = i.toFloat() / gRailSteps; val t1 = (i + 1).toFloat() / gRailSteps
            val x0 = -13.2f + 1.2f * t0; val z0 = 6.2f - 4.7f * t0
            val x1 = -13.2f + 1.2f * t1; val z1 = 6.2f - 4.7f * t1
            val y0 = m.gy(x0, z0) + 0.11f; val y1 = m.gy(x1, z1) + 0.11f
            // Creosote oak sleeper ties
            m.addBox(MatId.TIMBER_DARK, x0 - 0.86f, y0 - 0.04f, z0 - 0.11f, x0 + 0.86f, y0 + 0.04f, z0 + 0.11f, 0.66f, 0.56f, 0.46f)
            // Twin gleaming steel rails (`SMELTER_IRON`)
            m.addBeam(MatId.CANVAS_COLOR, x0 - railGauge, y0 + 0.06f, z0, x1 - railGauge, y1 + 0.06f, z1, 0.048f, 0.048f, 5, 0.94f, 0.96f, 1.00f, CustomWorldMat.SMELTER_IRON)
            m.addBeam(MatId.CANVAS_COLOR, x0 + railGauge, y0 + 0.06f, z0, x1 + railGauge, y1 + 0.06f, z1, 0.048f, 0.048f, 5, 0.94f, 0.96f, 1.00f, CustomWorldMat.SMELTER_IRON)
        }

        // ELEVATED INCLINED SKIP-HOIST CHARGING TRESTLE: (-12.0, 1.5) -> Blast Furnace Gallery (-6.4, -2.8, y + 7.52m)
        val rx0 = -12.0f; val rz0 = 1.5f; val ry0 = m.gy(rx0, rz0) + 0.22f
        val rx1 = -6.4f; val rz1 = -2.8f; val ry1 = m.gy(-4.2f, -2.8f) + 7.52f
        val rdx = rx1 - rx0; val rdz = rz1 - rz0
        val rHoriz = sqrt(rdx * rdx + rdz * rdz)
        // Perpendicular horizontal vector for trestle width
        val px = -rdz / rHoriz; val pz = rdx / rHoriz

        // Heavy Twin Timber Bridge Stringers + Twin Steel Incline Rails + Wooden Catwalk Railings
        for (side in listOf(-1f, 1f)) {
            val oxS = px * side * 0.78f; val ozS = pz * side * 0.78f
            m.addBeam(MatId.TIMBER_DARK, rx0 + oxS, ry0, rz0 + ozS, rx1 + oxS, ry1, rz1 + ozS, 0.14f, 0.14f, 6, 0.80f, 0.70f, 0.58f, capEnds = true)
            val oxR = px * side * 0.52f; val ozR = pz * side * 0.52f
            m.addBeam(MatId.CANVAS_COLOR, rx0 + oxR, ry0 + 0.17f, rz0 + ozR, rx1 + oxR, ry1 + 0.17f, rz1 + ozR, 0.052f, 0.052f, 6, 0.94f, 0.96f, 1.00f, CustomWorldMat.SMELTER_IRON, capEnds = true)
        }
        // Timber deck cross-sleepers along the inclined ramp
        for (st in 0..16) {
            val f = st / 16f
            val sx = rx0 + rdx * f; val sy = ry0 + (ry1 - ry0) * f; val sz = rz0 + rdz * f
            m.addBeam(MatId.TIMBER_BARN, sx - px * 0.94f, sy + 0.08f, sz - pz * 0.94f, sx + px * 0.94f, sy + 0.08f, sz + pz * 0.94f, 0.07f, 0.07f, 5, 0.82f, 0.72f, 0.60f)
        }
        // Side safety handrail along South-East edge of charging trestle
        val hs = 1.02f
        m.addBeam(MatId.CANVAS_COLOR, rx0 + px * hs, ry0 + 0.98f, rz0 + pz * hs, rx1 + px * hs, ry1 + 0.98f, rz1 + pz * hs, 0.036f, 0.036f, 5, 0.80f, 0.82f, 0.86f, CustomWorldMat.SMELTER_IRON)
        m.addBeam(MatId.CANVAS_COLOR, rx0 + px * hs, ry0 + 0.52f, rz0 + pz * hs, rx1 + px * hs, ry1 + 0.52f, rz1 + pz * hs, 0.028f, 0.028f, 5, 0.78f, 0.80f, 0.84f, CustomWorldMat.SMELTER_IRON)
        for (p in 0..5) {
            val f = p / 5f
            val sx = rx0 + rdx * f + px * hs; val sy = ry0 + (ry1 - ry0) * f; val sz = rz0 + rdz * f + pz * hs
            m.addBeam(MatId.CANVAS_COLOR, sx, sy, sz, sx, sy + 1.00f, sz, 0.038f, 0.038f, 5, 0.80f, 0.82f, 0.86f, CustomWorldMat.SMELTER_IRON)
        }
        // 4 Cross-Braced Timber Trestle Support Bents under the inclined ramp
        for (f in listOf(0.22f, 0.46f, 0.70f, 0.92f)) {
            val bx = rx0 + rdx * f; val byTop = ry0 + (ry1 - ry0) * f; val bz = rz0 + rdz * f
            val byBot = m.gy(bx, bz) + 0.02f
            val xL = bx - px * 0.82f; val zL = bz - pz * 0.82f
            val xR = bx + px * 0.82f; val zR = bz + pz * 0.82f
            m.addBeam(MatId.TIMBER_DARK, xL, byBot, zL, xL, byTop, zL, 0.13f, 0.12f, 6, 0.76f, 0.66f, 0.54f)
            m.addBeam(MatId.TIMBER_DARK, xR, byBot, zR, xR, byTop, zR, 0.13f, 0.12f, 6, 0.76f, 0.66f, 0.54f)
            // X-diagonal cross-bracing
            m.addBeam(MatId.TIMBER_BARN, xL, byBot + 0.35f, zL, xR, byTop - 0.35f, zR, 0.075f, 0.075f, 5, 0.80f, 0.70f, 0.58f)
            m.addBeam(MatId.TIMBER_BARN, xR, byBot + 0.35f, zR, xL, byTop - 0.35f, zL, 0.075f, 0.075f, 5, 0.80f, 0.70f, 0.58f)
        }
        // Overhead Iron Skip-Hoist Headframe Pulley Wheel & Taut Steel Haulage Cable!
        m.addBeam(MatId.CANVAS_COLOR, rx1 - px * 0.85f, ry1, rz1 - pz * 0.85f, rx1 - px * 0.85f, ry1 + 2.35f, rz1 - pz * 0.85f, 0.09f, 0.08f, 6, 0.82f, 0.84f, 0.88f, CustomWorldMat.SMELTER_IRON)
        m.addBeam(MatId.CANVAS_COLOR, rx1 + px * 0.85f, ry1, rz1 + pz * 0.85f, rx1 + px * 0.85f, ry1 + 2.35f, rz1 + pz * 0.85f, 0.09f, 0.08f, 6, 0.82f, 0.84f, 0.88f, CustomWorldMat.SMELTER_IRON)
        m.addBeam(MatId.CANVAS_COLOR, rx1 - px * 0.92f, ry1 + 2.25f, rz1 - pz * 0.92f, rx1 + px * 0.92f, ry1 + 2.25f, rz1 + pz * 0.92f, 0.095f, 0.095f, 6, 0.84f, 0.86f, 0.90f, CustomWorldMat.SMELTER_IRON)
        // Spoked iron sheave pulley wheel at top of hoist
        m.addCylinder(MatId.CANVAS_COLOR, rx1, ry1 + 2.15f, rz1, 0.44f, 0.44f, 0.14f, 12, 0.92f, 0.86f, 0.66f, CustomWorldMat.PALACE_GOLD)
        // Taut steel cable running down to the climbing minecart
        m.addBeam(MatId.CANVAS_COLOR, rx1, ry1 + 2.15f, rz1, rx0 + rdx * 0.54f, ry0 + (ry1 - ry0) * 0.54f + 0.65f, rz0 + rdz * 0.54f, 0.028f, 0.028f, 5, 0.90f, 0.92f, 0.96f, CustomWorldMat.SMELTER_IRON)

        // 2 HYPER-DETAILED RIVETED V-BODY TIPPING STEEL MINECARTS (`SMELTER_IRON`)!
        fun addSteelMinecart(mx: Float, my: Float, mz: Float, loadR: Float, loadG: Float, loadB: Float, loadCustom: CustomWorldMat) {
            // Heavy riveted steel undercarriage frame & wooden buffer blocks
            m.addBox(MatId.CANVAS_COLOR, mx - 0.66f, my + 0.24f, mz - 0.86f, mx + 0.66f, my + 0.36f, mz + 0.86f, 0.80f, 0.82f, 0.86f, CustomWorldMat.SMELTER_IRON)
            // 4 flanged cast-iron railway wheels
            for (wx in listOf(-0.56f, 0.56f)) {
                for (wz in listOf(-0.54f, 0.54f)) {
                    m.addBeam(MatId.CANVAS_COLOR, mx + wx - 0.06f, my + 0.20f, mz + wz, mx + wx + 0.06f, my + 0.20f, mz + wz, 0.22f, 0.22f, 10, 0.86f, 0.88f, 0.92f, CustomWorldMat.SMELTER_IRON, capEnds = true)
                }
            }
            // Flared riveted steel V-hopper body
            m.addBox(MatId.CANVAS_COLOR, mx - 0.64f, my + 0.36f, mz - 0.82f, mx + 0.64f, my + 0.72f, mz + 0.82f, 0.84f, 0.86f, 0.90f, CustomWorldMat.SMELTER_IRON)
            m.addBox(MatId.CANVAS_COLOR, mx - 0.74f, my + 0.72f, mz - 0.90f, mx + 0.74f, my + 1.16f, mz + 0.90f, 0.88f, 0.90f, 0.94f, CustomWorldMat.SMELTER_IRON)
            // Rolled upper steel lip rim
            m.addBox(MatId.CANVAS_COLOR, mx - 0.78f, my + 1.14f, mz - 0.94f, mx + 0.78f, my + 1.22f, mz + 0.94f, 0.94f, 0.96f, 1.00f, CustomWorldMat.SMELTER_IRON)
            // Heaped ore / coal load inside minecart
            m.addSphere(MatId.WALL_BRICK, mx, my + 1.18f, mz, 0.62f, 0.42f, 0.76f, 4, 8, loadR, loadG, loadB, loadCustom)
        }
        // Cart 1 at ground ore loading siding (-13.0, 5.2) loaded with rust-red hematite iron ore
        addSteelMinecart(-13.0f, m.gy(-13.0f, 5.2f) + 0.14f, 5.2f, 0.78f, 0.44f, 0.34f, CustomWorldMat.SMELTER_BRICK)
        m.addShadowBlob(-13.0f, 5.2f, 1.15f, 1.35f)
        // Cart 2 climbing midway up the inclined skip-hoist trestle loaded with anthracite coal!
        val c2f = 0.48f
        addSteelMinecart(
            rx0 + rdx * c2f, ry0 + (ry1 - ry0) * c2f + 0.14f, rz0 + rdz * c2f,
            0.28f, 0.30f, 0.34f, CustomWorldMat.SMELTER_IRON
        )
    }

    // =========================================================================
    // 5. EAST CASTING BAY, CRUCIBLE JIB CRANE, QUENCHING TROUGH, ANVILS & DRAY
    // =========================================================================
    private fun buildCastingBayAndDispatchYard(m: SmelterMeshBuilder) {
        // Open-Sided Forging & Casting Pavilion Roof Shelter (North-East Bay, x = 5.4..14.6, z = -3.8..3.4)
        // Keeps South anvil apron (z = 5..7) & crane clearly visible from every camera angle!
        val px0 = 5.4f; val px1 = 14.6f
        val pz0 = -3.8f; val pz1 = 3.4f
        val py0 = m.gy(10.0f, 0f) + 0.04f
        val postH = 4.65f
        for (px in listOf(px0, 10.0f, px1)) {
            for (pz in listOf(pz0, pz1)) {
                // Skip front-center post so Forger 3 at (8.2, 2.8) & crane swing have wide open clearance
                if (px == 10.0f && pz == pz1) continue
                val gyP = m.gy(px, pz)
                m.addBox(MatId.STONE_LIGHT, px - 0.32f, gyP, pz - 0.32f, px + 0.32f, gyP + 0.65f, pz + 0.32f, 0.84f, 0.81f, 0.76f, CustomWorldMat.PALACE_LIMESTONE)
                m.addBox(MatId.CANVAS_COLOR, px - 0.16f, gyP + 0.65f, pz - 0.16f, px + 0.16f, py0 + postH, pz + 0.16f, 0.82f, 0.84f, 0.88f, CustomWorldMat.SMELTER_IRON)
                // Diagonal wrought-iron knee brackets at column top
                val dx = if (px == px0) 0.75f else -0.75f
                m.addBeam(MatId.CANVAS_COLOR, px, py0 + postH - 0.85f, pz, px + dx, py0 + postH - 0.10f, pz, 0.055f, 0.055f, 5, 0.78f, 0.80f, 0.84f, CustomWorldMat.SMELTER_IRON)
            }
        }
        // Horizontal iron eaves beams + pitched `PALACE_MANSARD` slate canopy roof
        m.addBox(MatId.CANVAS_COLOR, px0 - 0.18f, py0 + postH - 0.18f, pz0 - 0.16f, px1 + 0.18f, py0 + postH + 0.06f, pz0 + 0.16f, 0.80f, 0.82f, 0.86f, CustomWorldMat.SMELTER_IRON)
        m.addBox(MatId.CANVAS_COLOR, px0 - 0.18f, py0 + postH - 0.18f, pz1 - 0.16f, px1 + 0.18f, py0 + postH + 0.06f, pz1 + 0.16f, 0.80f, 0.82f, 0.86f, CustomWorldMat.SMELTER_IRON)
        val pRidgeY = py0 + postH + 1.68f
        val pMidZ = (pz0 + pz1) * 0.5f
        m.addQuad(MatId.ROOF_SLATE, px0 - 0.42f, py0 + postH - 0.10f, pz1 + 0.45f, px1 + 0.42f, py0 + postH - 0.10f, pz1 + 0.45f, px1 + 0.42f, pRidgeY, pMidZ, px0 - 0.42f, pRidgeY, pMidZ, 0f, 0f, 4.0f, 1.8f, 0.78f, 0.80f, 0.84f, CustomWorldMat.PALACE_MANSARD, doubleSided = true)
        m.addQuad(MatId.ROOF_SLATE, px1 + 0.42f, py0 + postH - 0.10f, pz0 - 0.45f, px0 - 0.42f, py0 + postH - 0.10f, pz0 - 0.45f, px0 - 0.42f, pRidgeY, pMidZ, px1 + 0.42f, pRidgeY, pMidZ, 0f, 0f, 4.0f, 1.8f, 0.72f, 0.74f, 0.78f, CustomWorldMat.PALACE_MANSARD, doubleSided = true)
        m.addBox(MatId.CANVAS_COLOR, px0 - 0.44f, pRidgeY - 0.04f, pMidZ - 0.12f, px1 + 0.44f, pRidgeY + 0.14f, pMidZ + 0.12f, 0.84f, 0.86f, 0.90f, CustomWorldMat.SMELTER_IRON)

        // HEAVY SWIVEL CRUCIBLE JIB CRANE & POURING MOLTEN STEEL LADLE (`pivot (6.0, 1.4)` -> casting pit `(8.6, 1.8)`)
        val crX = 6.0f; val crZ = 1.4f
        val crY0 = m.gy(crX, crZ) + 0.06f
        // Bolted octagonal stone + iron crane turntable pedestal
        m.addCylinder(MatId.STONE_LIGHT, crX, crY0, crZ, 0.74f, 0.66f, 0.48f, 8, 0.82f, 0.79f, 0.75f, CustomWorldMat.PALACE_LIMESTONE)
        m.addCylinder(MatId.CANVAS_COLOR, crX, crY0 + 0.48f, crZ, 0.56f, 0.44f, 0.32f, 10, 0.82f, 0.84f, 0.88f, CustomWorldMat.SMELTER_IRON)
        // Vertical riveted iron H-mast + geared hand-winch drum & spoked crank wheel
        m.addBeam(MatId.CANVAS_COLOR, crX, crY0 + 0.68f, crZ, crX, crY0 + 4.25f, crZ, 0.17f, 0.15f, 8, 0.84f, 0.86f, 0.90f, CustomWorldMat.SMELTER_IRON, capEnds = true)
        m.addBeam(MatId.CANVAS_COLOR, crX - 0.34f, crY0 + 1.38f, crZ + 0.24f, crX + 0.34f, crY0 + 1.38f, crZ + 0.24f, 0.18f, 0.18f, 10, 0.90f, 0.84f, 0.64f, CustomWorldMat.PALACE_GOLD, capEnds = true)
        // Horizontal iron jib boom & diagonal compression truss strut reaching to (8.6, 1.8)
        val ldX = 8.6f; val ldZ = 1.8f
        m.addBeam(MatId.CANVAS_COLOR, crX, crY0 + 3.92f, crZ, ldX + 0.45f, crY0 + 3.92f, ldZ + 0.08f, 0.12f, 0.10f, 6, 0.86f, 0.88f, 0.92f, CustomWorldMat.SMELTER_IRON, capEnds = true)
        m.addBeam(MatId.CANVAS_COLOR, crX, crY0 + 2.05f, crZ, ldX - 0.20f, crY0 + 3.88f, ldZ - 0.04f, 0.10f, 0.09f, 6, 0.82f, 0.84f, 0.88f, CustomWorldMat.SMELTER_IRON, capEnds = true)
        // Overhead pulley sheave + twin iron hoist chains suspending the crucible bail yoke
        m.addCylinder(MatId.CANVAS_COLOR, ldX, crY0 + 3.68f, ldZ, 0.22f, 0.22f, 0.10f, 10, 0.94f, 0.86f, 0.62f, CustomWorldMat.PALACE_GOLD)
        m.addBeam(MatId.CANVAS_COLOR, ldX, crY0 + 3.74f, ldZ, ldX, crY0 + 2.68f, ldZ, 0.042f, 0.042f, 6, 0.88f, 0.90f, 0.94f, CustomWorldMat.SMELTER_IRON)
        m.addBeam(MatId.CANVAS_COLOR, ldX - 0.66f, crY0 + 2.68f, ldZ, ldX + 0.66f, crY0 + 2.68f, ldZ, 0.048f, 0.048f, 6, 0.86f, 0.88f, 0.92f, CustomWorldMat.SMELTER_IRON)
        m.addBeam(MatId.CANVAS_COLOR, ldX - 0.64f, crY0 + 2.68f, ldZ, ldX - 0.64f, crY0 + 1.88f, ldZ, 0.044f, 0.044f, 6, 0.84f, 0.86f, 0.90f, CustomWorldMat.SMELTER_IRON)
        m.addBeam(MatId.CANVAS_COLOR, ldX + 0.64f, crY0 + 2.68f, ldZ, ldX + 0.64f, crY0 + 1.88f, ldZ, 0.044f, 0.044f, 6, 0.84f, 0.86f, 0.90f, CustomWorldMat.SMELTER_IRON)

        // Riveted Cast-Iron Crucible Ladle brimming with Blazing Molten Steel (`SMELTER_MOLTEN`)!
        m.addCylinder(MatId.CANVAS_COLOR, ldX, crY0 + 1.48f, ldZ, 0.54f, 0.64f, 0.84f, 14, 0.82f, 0.84f, 0.88f, CustomWorldMat.SMELTER_IRON, capTop = false)
        m.addCylinder(MatId.CANVAS_COLOR, ldX, crY0 + 1.82f, ldZ, 0.62f, 0.62f, 0.14f, 14, 0.74f, 0.76f, 0.80f, CustomWorldMat.SMELTER_IRON, capTop = false)
        m.addCylinder(MatId.CANVAS_COLOR, ldX, crY0 + 2.26f, ldZ, 0.57f, 0.57f, 0.08f, 14, 1.12f, 0.96f, 0.68f, CustomWorldMat.SMELTER_MOLTEN, capTop = true)
        // Pouring lip spout + incandescent live molten stream pouring into the casting flask below!
        m.addBox(MatId.CANVAS_COLOR, ldX + 0.44f, crY0 + 2.08f, ldZ - 0.12f, ldX + 0.84f, crY0 + 2.28f, ldZ + 0.12f, 0.84f, 0.86f, 0.90f, CustomWorldMat.SMELTER_IRON)
        m.addBeam(MatId.CANVAS_COLOR, ldX + 0.76f, crY0 + 2.18f, ldZ, ldX + 0.86f, crY0 + 0.68f, ldZ, 0.095f, 0.13f, 8, 1.14f, 0.98f, 0.72f, CustomWorldMat.SMELTER_MOLTEN, capEnds = true)

        // Framed Sand Casting Pit & Multi-Part Bolted Cast-Iron Casting Flask receiving the pour!
        val pitY = m.gy(ldX + 0.82f, ldZ) + 0.08f
        m.addTerrainPatch(MatId.STONE_LIGHT, CustomWorldMat.STABLE_SAND, ldX - 0.55f, ldZ - 1.15f, ldX + 2.05f, ldZ + 1.15f, 3, 3, 0.11f, uvScale = 0.50f, r = 0.64f, g = 0.58f, b = 0.50f)
        // Heavy bolted iron cope-and-drag casting flask
        m.addBox(MatId.CANVAS_COLOR, ldX + 0.24f, pitY, ldZ - 0.62f, ldX + 1.48f, pitY + 0.62f, ldZ + 0.62f, 0.82f, 0.84f, 0.88f, CustomWorldMat.SMELTER_IRON)
        m.addBox(MatId.CANVAS_COLOR, ldX + 0.18f, pitY + 0.26f, ldZ - 0.68f, ldX + 1.54f, pitY + 0.36f, ldZ + 0.68f, 0.74f, 0.76f, 0.80f, CustomWorldMat.SMELTER_IRON)
        // Blazing molten pour basin & glowing riser vents on top of the casting flask!
        m.addCylinder(MatId.CANVAS_COLOR, ldX + 0.86f, pitY + 0.58f, ldZ, 0.34f, 0.38f, 0.14f, 10, 1.12f, 0.94f, 0.62f, CustomWorldMat.SMELTER_MOLTEN)
        m.addCylinder(MatId.CANVAS_COLOR, ldX + 0.46f, pitY + 0.60f, ldZ - 0.32f, 0.11f, 0.11f, 0.08f, 8, 1.06f, 0.78f, 0.38f, CustomWorldMat.SMELTER_MOLTEN)
        m.addCylinder(MatId.CANVAS_COLOR, ldX + 1.24f, pitY + 0.60f, ldZ + 0.30f, 0.11f, 0.11f, 0.08f, 8, 1.06f, 0.78f, 0.38f, CustomWorldMat.SMELTER_MOLTEN)
        m.addShadowBlob(ldX + 0.45f, ldZ, 2.2f, 1.8f)

        // STONE-MASONRY QUENCHING TROUGH with Live Water, Iron Corner Straps & Smith's Tongs (`x = 11.4..14.0, z = -1.3..2.1`)
        val qx0 = 11.4f; val qx1 = 14.0f
        val qz0 = -1.3f; val qz1 = 2.1f
        val qy0 = m.gy(12.7f, 0.4f) + 0.04f
        val qt = 0.28f; val qh = 0.96f
        m.addBox(MatId.STONE_LIGHT, qx0, qy0, qz0, qx1, qy0 + qh, qz0 + qt, 0.84f, 0.81f, 0.76f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.STONE_LIGHT, qx0, qy0, qz1 - qt, qx1, qy0 + qh, qz1, 0.84f, 0.81f, 0.76f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.STONE_LIGHT, qx0, qy0, qz0 + qt, qx0 + qt, qy0 + qh, qz1 - qt, 0.82f, 0.79f, 0.74f, CustomWorldMat.PALACE_LIMESTONE)
        m.addBox(MatId.STONE_LIGHT, qx1 - qt, qy0, qz0 + qt, qx1, qy0 + qh, qz1 - qt, 0.82f, 0.79f, 0.74f, CustomWorldMat.PALACE_LIMESTONE)
        // Dark iron trough liner floor + forged iron corner straps
        m.addBox(MatId.CANVAS_COLOR, qx0 + qt, qy0, qz0 + qt, qx1 - qt, qy0 + 0.22f, qz1 - qt, 0.24f, 0.28f, 0.32f, CustomWorldMat.SMELTER_IRON)
        for ((ix, iz) in listOf(qx0 to qz0, qx1 to qz0, qx0 to qz1, qx1 to qz1)) {
            m.addBox(MatId.CANVAS_COLOR, ix - 0.06f, qy0 + 0.16f, iz - 0.06f, ix + 0.06f, qy0 + qh + 0.04f, iz + 0.06f, 0.80f, 0.82f, 0.86f, CustomWorldMat.SMELTER_IRON)
        }
        // Shimmering live quenching water surface
        m.addWaterRect(qx0 + qt - 0.02f, qz0 + qt - 0.02f, qx1 - qt + 0.02f, qz1 - qt + 0.02f, qy0 + qh - 0.16f)
        // Forged iron quenching tongs resting diagonally across the water trough rim!
        m.addBeam(MatId.CANVAS_COLOR, qx0 - 0.18f, qy0 + qh + 0.04f, qz1 - 0.55f, qx0 + 1.15f, qy0 + qh + 0.06f, qz1 - 0.35f, 0.032f, 0.024f, 6, 0.86f, 0.88f, 0.92f, CustomWorldMat.SMELTER_IRON)
        m.addBeam(MatId.CANVAS_COLOR, qx0 - 0.18f, qy0 + qh + 0.04f, qz1 - 0.42f, qx0 + 1.15f, qy0 + qh + 0.06f, qz1 - 0.52f, 0.032f, 0.024f, 6, 0.86f, 0.88f, 0.92f, CustomWorldMat.SMELTER_IRON)
        // Oak slack-water barrel next to the quenching trough
        m.addCylinder(MatId.TIMBER_BARN, 13.6f, m.gy(13.6f, 2.85f) + 0.04f, 2.85f, 0.38f, 0.36f, 0.86f, 10, 0.84f, 0.74f, 0.62f)
        m.addCylinder(MatId.CANVAS_COLOR, 13.6f, m.gy(13.6f, 2.85f) + 0.24f, 2.85f, 0.39f, 0.39f, 0.06f, 10, 0.82f, 0.84f, 0.88f, CustomWorldMat.SMELTER_IRON, capTop = false)
        m.addCylinder(MatId.CANVAS_COLOR, 13.6f, m.gy(13.6f, 2.85f) + 0.68f, 2.85f, 0.38f, 0.38f, 0.06f, 10, 0.82f, 0.84f, 0.88f, CustomWorldMat.SMELTER_IRON, capTop = false)

        // 2 MASTER BLACKSMITH ANVIL STATIONS at (6.8, 6.2) & (11.6, 6.0) (aligned with Forgers 1 & 2!)
        m.addAnvilStation(6.8f, 6.2f)
        m.addAnvilStation(11.6f, 6.0f)

        // Forged Blacksmith Tool Rack between the two anvils at (9.2, 6.6)
        val trY = m.gy(9.2f, 6.6f) + 0.06f
        m.addBeam(MatId.TIMBER_DARK, 8.45f, trY, 6.6f, 8.45f, trY + 1.38f, 6.6f, 0.07f, 0.065f, 6, 0.78f, 0.68f, 0.56f)
        m.addBeam(MatId.TIMBER_DARK, 9.95f, trY, 6.6f, 9.95f, trY + 1.38f, 6.6f, 0.07f, 0.065f, 6, 0.78f, 0.68f, 0.56f)
        m.addBeam(MatId.CANVAS_COLOR, 8.38f, trY + 1.24f, 6.6f, 10.02f, trY + 1.24f, 6.6f, 0.045f, 0.045f, 6, 0.82f, 0.84f, 0.88f, CustomWorldMat.SMELTER_IRON)
        for (tx in listOf(8.72f, 9.05f, 9.38f, 9.70f)) {
            m.addBeam(MatId.CANVAS_COLOR, tx, trY + 0.35f, 6.66f, tx, trY + 1.26f, 6.66f, 0.028f, 0.024f, 5, 0.86f, 0.88f, 0.92f, CustomWorldMat.SMELTER_IRON)
            m.addBox(MatId.CANVAS_COLOR, tx - 0.09f, trY + 0.28f, 6.60f, tx + 0.09f, trY + 0.42f, 6.72f, 0.84f, 0.86f, 0.90f, CustomWorldMat.SMELTER_IRON)
        }

        // 4 CHAMFERED TRAPEZOIDAL INGOT STACK PYRAMIDS (Steel, Pig-Iron & Cast Bronze!)
        // South-East Dispatch Apron (kept clear of Hauler Loop B walkway along z = 12.8!)
        m.addIngotStack(6.2f, 14.35f, rows = 3, cols = 4, r = 1.02f, g = 1.04f, b = 1.08f, custom = CustomWorldMat.SMELTER_IRON)
        m.addIngotStack(9.8f, 14.35f, rows = 3, cols = 4, r = 0.84f, g = 0.86f, b = 0.90f, custom = CustomWorldMat.SMELTER_IRON)
        m.addIngotStack(16.8f, 6.8f, rows = 3, cols = 3, r = 0.98f, g = 0.86f, b = 0.58f, custom = CustomWorldMat.PALACE_GOLD)
        // South-West Dispatch Apron (kept clear of Hauler Loop A walkway along z = 11.4!)
        m.addIngotStack(-14.2f, 13.8f, rows = 3, cols = 4, r = 0.94f, g = 0.96f, b = 1.00f, custom = CustomWorldMat.SMELTER_IRON)
        m.addIngotStack(-9.6f, 13.8f, rows = 2, cols = 4, r = 0.98f, g = 0.84f, b = 0.56f, custom = CustomWorldMat.PALACE_GOLD)

        // HEAVY 4-WHEELED FOUNDRY INGOT DRAY WAGON at (15.6, 11.4) loaded with chained steel & bronze ingots!
        val wx = 15.6f; val wz = 11.4f
        val wy0 = m.gy(wx, wz) + 0.06f
        val bedH = wy0 + 0.98f
        m.addShadowBlob(wx, wz, 2.3f, 3.0f)
        // 4 heavy spoked iron-rimmed wagon wheels + iron axles
        for (axZ in listOf(wz - 1.38f, wz + 1.38f)) {
            m.addBeam(MatId.CANVAS_COLOR, wx - 1.32f, wy0 + 0.68f, axZ, wx + 1.32f, wy0 + 0.68f, axZ, 0.085f, 0.085f, 8, 0.82f, 0.84f, 0.88f, CustomWorldMat.SMELTER_IRON, capEnds = true)
            m.addSpokedWheel(wx - 1.24f, wy0 + 0.68f, axZ, 0.68f, 0.16f, spokes = 10)
            m.addSpokedWheel(wx + 1.24f, wy0 + 0.68f, axZ, 0.68f, 0.16f, spokes = 10)
        }
        // Heavy oak flatbed deck with iron side angle-plates & low slatted side rails
        m.addBox(MatId.TIMBER_DARK, wx - 1.12f, bedH - 0.16f, wz - 2.25f, wx + 1.12f, bedH, wz + 2.25f, 0.82f, 0.72f, 0.60f)
        m.addBox(MatId.CANVAS_COLOR, wx - 1.15f, bedH - 0.18f, wz - 2.28f, wx - 1.08f, bedH + 0.03f, wz + 2.28f, 0.82f, 0.84f, 0.88f, CustomWorldMat.SMELTER_IRON)
        m.addBox(MatId.CANVAS_COLOR, wx + 1.08f, bedH - 0.18f, wz - 2.28f, wx + 1.15f, bedH + 0.03f, wz + 2.28f, 0.82f, 0.84f, 0.88f, CustomWorldMat.SMELTER_IRON)
        // Front driver's bench, iron brake lever & twin draught shafts pointing South
        m.addBox(MatId.TIMBER_BARN, wx - 1.04f, bedH, wz + 1.62f, wx + 1.04f, bedH + 0.48f, wz + 2.12f, 0.84f, 0.74f, 0.62f)
        m.addBeam(MatId.CANVAS_COLOR, wx + 1.12f, bedH + 0.10f, wz + 1.72f, wx + 1.22f, bedH + 0.88f, wz + 1.98f, 0.036f, 0.032f, 5, 0.84f, 0.86f, 0.90f, CustomWorldMat.SMELTER_IRON)
        m.addBeam(MatId.TIMBER_BARN, wx - 0.68f, bedH - 0.12f, wz + 2.25f, wx - 0.56f, wy0 + 0.64f, wz + 3.95f, 0.068f, 0.056f, 6, 0.84f, 0.74f, 0.62f, capEnds = true)
        m.addBeam(MatId.TIMBER_BARN, wx + 0.68f, bedH - 0.12f, wz + 2.25f, wx + 0.56f, wy0 + 0.64f, wz + 3.95f, 0.068f, 0.056f, 6, 0.84f, 0.74f, 0.62f, capEnds = true)
        // Cargo on wagon bed: 2 tiers of chamfered steel & bronze ingots bound with iron chains!
        for (row in 0 until 2) {
            val ly = bedH + row * 0.21f
            for (c in -1..1) {
                val ix = wx + c * 0.54f
                val isBronze = (row == 1 && c == 0)
                m.addTrapezoidalIngot(
                    ix, ly, wz - 0.65f, 0.21f, 0.15f, 0.195f, 1.15f, 1.05f,
                    if (isBronze) 0.98f else 0.96f,
                    if (isBronze) 0.86f else 0.98f,
                    if (isBronze) 0.58f else 1.02f,
                    if (isBronze) CustomWorldMat.PALACE_GOLD else CustomWorldMat.SMELTER_IRON
                )
            }
        }
        // Iron keg of rivets beside the ingots on the rear deck
        m.addCylinder(MatId.CANVAS_COLOR, wx - 0.54f, bedH, wz + 0.98f, 0.26f, 0.26f, 0.58f, 10, 0.80f, 0.82f, 0.86f, CustomWorldMat.SMELTER_IRON)
        m.addCylinder(MatId.TIMBER_BARN, wx + 0.42f, bedH, wz + 0.98f, 0.28f, 0.26f, 0.62f, 10, 0.84f, 0.74f, 0.60f)
    }

    // =========================================================================
    // 6. REAL-TIME SMELTER SMOKE ORIGINS (2 SMOKESTACKS + BLAST FURNACE)
    // =========================================================================
    fun buildSmelterSmokeOrigins(): List<SmokeOrigin> {
        val ox = WorldGeography.SMELTER_X
        val oz = WorldGeography.SMELTER_Z
        val s = WorldGeography.OUTER_LANDMARK_SCALE
        fun p(lx: Float, lz: Float, h: Float): SmokeOrigin {
            val wx = ox + lx * s
            val wz = oz + lz * s
            val y = renderedTerrainY(wx, wz)
            return SmokeOrigin(wx, y + h * s, wz)
        }
        return listOf(
            p(12.6f, -11.4f, 17.85f),  // Tall East Brick Smokestack
            p(-11.2f, -11.6f, 15.75f), // Tall West Brick Smokestack
            p(-4.2f, -2.8f, 10.10f)    // Central Blast Furnace Throat
        )
    }

    // =========================================================================
    // 7. ANIMATED SMELTER WORKER UNIT MESH & ACTORS (8 SCULPTED FOUNDRY WORKERS)
    // =========================================================================
    private class WorkerPartBuf {
        var verts = FloatArray(8192)
        var size = 0

        private fun lin(c: Float): Float = (c.coerceIn(0f, 1f)).let { it * it }

        private fun ensure(addFloats: Int) {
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

        fun box(
            x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float,
            bone: Int, r: Float, g: Float, b: Float
        ) {
            quad(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, bone, r, g, b)
            quad(x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, bone, r * 0.90f, g * 0.90f, b * 0.90f)
            quad(x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, bone, r * 0.95f, g * 0.95f, b * 0.95f)
            quad(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, bone, r * 0.88f, g * 0.88f, b * 0.88f)
            quad(x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, bone, r * 1.04f, g * 1.04f, b * 1.04f)
            quad(x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, bone, r * 0.72f, g * 0.72f, b * 0.72f)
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

        val skinR = 0.88f; val skinG = 0.70f; val skinB = 0.56f
        val bootR = 0.22f; val bootG = 0.16f; val bootB = 0.13f
        val trouserR = 0.28f; val trouserG = 0.28f; val trouserB = 0.32f
        val apronR = 0.42f; val apronG = 0.24f; val apronB = 0.15f
        val capR = 0.26f; val capG = 0.22f; val capB = 0.20f

        // Bone 0: Heavy Iron-Toed Foundry Boots & Charcoal Trousers
        for (side in floatArrayOf(1f, -1f)) {
            val lx = side * 0.108f
            body.sphere(lx, 0.048f, 0.046f, 0.062f, 0.048f, 0.118f, 4, 7, 0, bootR, bootG, bootB)
            body.loft(
                arrayOf(
                    floatArrayOf(lx, 0.05f, 0f, 0.058f, 0.064f),
                    floatArrayOf(lx, 0.35f, -0.005f, 0.070f, 0.074f)
                ),
                8, 0, bootR * 1.08f, bootG * 1.08f, bootB * 1.08f
            )
            body.loft(
                arrayOf(
                    floatArrayOf(lx, 0.34f, -0.004f, 0.076f, 0.080f),
                    floatArrayOf(lx, 0.56f, 0.006f, 0.082f, 0.086f),
                    floatArrayOf(lx * 0.85f, 0.90f, 0f, 0.098f, 0.100f)
                ),
                9, 0, trouserR, trouserG, trouserB
            )
        }

        // Bone 1: Tinted Foundry Work Shirt (coatVerts), Heavy Blacksmith Leather Apron, Belt, Sculpted Head & Brass Goggles!
        coat.loft(
            arrayOf(
                floatArrayOf(0f, 0.78f, 0f, 0.195f, 0.140f),
                floatArrayOf(0f, 1.02f, 0.005f, 0.188f, 0.136f),
                floatArrayOf(0f, 1.24f, 0.012f, 0.224f, 0.152f),
                floatArrayOf(0f, 1.40f, 0.008f, 0.236f, 0.142f),
                floatArrayOf(0f, 1.46f, 0.002f, 0.148f, 0.112f)
            ),
            12, 1, 0.94f, 0.94f, 0.94f
        )
        // Thick fireproof leather blacksmith apron + waist belt + brass buckle
        body.loft(
            arrayOf(
                floatArrayOf(0f, 0.56f, 0.110f, 0.165f, 0.048f),
                floatArrayOf(0f, 0.90f, 0.120f, 0.152f, 0.044f),
                floatArrayOf(0f, 1.26f, 0.126f, 0.128f, 0.036f)
            ),
            8, 1, apronR, apronG, apronB
        )
        body.loft(
            arrayOf(
                floatArrayOf(0f, 0.84f, 0f, 0.206f, 0.156f),
                floatArrayOf(0f, 0.92f, 0f, 0.206f, 0.156f)
            ),
            10, 1, 0.20f, 0.14f, 0.10f
        )
        metal.box(-0.048f, 0.84f, 0.145f, 0.048f, 0.92f, 0.178f, 1, 0.88f, 0.74f, 0.32f)
        // Neck & Sculpted Face
        body.loft(
            arrayOf(
                floatArrayOf(0f, 1.45f, 0.006f, 0.060f, 0.062f),
                floatArrayOf(0f, 1.53f, 0.008f, 0.056f, 0.058f)
            ),
            8, 1, skinR * 0.95f, skinG * 0.94f, skinB * 0.93f
        )
        body.sphere(0f, 1.62f, 0.010f, 0.098f, 0.114f, 0.106f, 6, 10, 1, skinR, skinG, skinB)
        // Foundry leather worker's cap + brass protective goggles resting on brow!
        body.loft(
            arrayOf(
                floatArrayOf(0f, 1.68f, 0.006f, 0.118f, 0.124f),
                floatArrayOf(0f, 1.76f, 0.002f, 0.106f, 0.112f),
                floatArrayOf(0f, 1.80f, 0.000f, 0.012f, 0.012f)
            ),
            10, 1, capR, capG, capB
        )
        for (gs in floatArrayOf(-0.040f, 0.040f)) {
            metal.sphere(gs, 1.685f, 0.108f, 0.032f, 0.026f, 0.022f, 4, 7, 1, 0.86f, 0.70f, 0.34f)
        }

        // Bone 2 (Left Arm) & Bone 3 (Right Arm + Forged Blacksmith Hammer!)
        for (idx in 0 until 2) {
            val isLeft = (idx == 0)
            val bone = if (isLeft) 2 else 3
            val ax = if (isLeft) 0.232f else -0.232f
            coat.sphere(ax, 1.37f, 0.004f, 0.072f, 0.072f, 0.072f, 4, 7, bone, 0.94f, 0.94f, 0.94f)
            coat.loft(
                arrayOf(
                    floatArrayOf(ax, 1.36f, 0.004f, 0.064f, 0.066f),
                    floatArrayOf(ax * 1.05f, 1.18f, 0.016f, 0.058f, 0.060f)
                ),
                8, bone, 0.92f, 0.92f, 0.92f
            )
            // Muscular forearm + heavy leather foundry gauntlet
            body.loft(
                arrayOf(
                    floatArrayOf(ax * 1.05f, 1.18f, 0.016f, 0.052f, 0.054f),
                    floatArrayOf(ax * 1.09f, 0.96f, 0.042f, 0.048f, 0.050f)
                ),
                7, bone, skinR, skinG, skinB
            )
            body.sphere(ax * 1.10f, 0.90f, 0.054f, 0.044f, 0.062f, 0.050f, 4, 6, bone, apronR * 0.85f, apronG * 0.85f, apronB * 0.85f)
        }
        // Forged Blacksmith Cross-Peen Hammer held in Right Hand (Bone 3, ax = -0.255)
        body.box(-0.278f, 0.88f, 0.02f, -0.232f, 0.93f, 0.64f, 3, 0.56f, 0.38f, 0.22f)
        metal.box(-0.345f, 0.82f, 0.54f, -0.165f, 0.99f, 0.72f, 3, 0.42f, 0.46f, 0.52f)

        return SmelterWorkerUnitMesh(body.toArray(), coat.toArray(), metal.toArray())
    }

    fun buildSmelterWorkerActors(): List<SmelterWorkerActor> {
        fun yawTo(x0: Float, z0: Float, x1: Float, z1: Float) = atan2(x1 - x0, z1 - z0)
        return listOf(
            // 2 Furnace Stokers tending the blazing blast furnace tapping arch & molten channels
            SmelterWorkerActor(SmelterWorkerRole.FURNACE_STOKER, -5.8f, 1.0f, yawTo(-5.8f, 1.0f, -4.2f, -0.35f), 0.3f, 0, 0.78f, 0.34f, 0.22f),
            SmelterWorkerActor(SmelterWorkerRole.FURNACE_STOKER, -2.5f, 1.2f, yawTo(-2.5f, 1.2f, -4.2f, -0.35f), 2.1f, 0, 0.86f, 0.64f, 0.32f),
            // 3 Master Forgers hammering red-hot steel at the 2 anvils & tending the crucible casting pit
            SmelterWorkerActor(SmelterWorkerRole.INGOT_FORGER, 6.8f, 5.4f, yawTo(6.8f, 5.4f, 6.8f, 6.2f), 0.8f, 0, 0.84f, 0.78f, 0.68f),
            SmelterWorkerActor(SmelterWorkerRole.INGOT_FORGER, 11.6f, 5.2f, yawTo(11.6f, 5.2f, 11.6f, 6.0f), 2.6f, 0, 0.42f, 0.50f, 0.62f),
            SmelterWorkerActor(SmelterWorkerRole.INGOT_FORGER, 8.2f, 2.8f, yawTo(8.2f, 2.8f, 8.6f, 1.8f), 4.1f, 0, 0.72f, 0.30f, 0.24f),
            // 3 Ore & Ingot Haulers patrolling Loop A (West/South yard) & Loop B (East/Dispatch yard)
            SmelterWorkerActor(SmelterWorkerRole.YARD_HAULER, -11.2f, 8.0f, 0.4f, 0.0f, 0, 0.62f, 0.52f, 0.42f),
            SmelterWorkerActor(SmelterWorkerRole.YARD_HAULER, 2.4f, 11.4f, 1.5f, 1.9f, 0, 0.36f, 0.46f, 0.54f),
            SmelterWorkerActor(SmelterWorkerRole.YARD_HAULER, 11.4f, 8.0f, 0.9f, 0.8f, 1, 0.78f, 0.54f, 0.30f)
        )
    }
}
