package com.example.anno3d

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class WorldRabbitRegionsData(
    val matChunks: List<WorldMatChunk>,
    val shadowVerts: FloatArray,
    val waterVerts: FloatArray
)

/**
 * Ultra-Detailed Multi-Continent Rabbit Region & Warren Sanctuary Builder ("토끼 지역").
 *
 * Transforms every [WildlifeHotspotType.RABBIT_WARREN] across all 6 map modes into a storybook
 * Anno 1800 rabbit habitat featuring:
 * - Sculpted grass-capped hobbit-style rabbit burrow mounds with arched timber lintels,
 *   dark-earth tunnel mouths, cobblestone entrance aprons, and dug-earth mounds
 * - Raised split-oak carrot & cabbage garden beds brimming with 3D orange carrots, feathery
 *   leafy tops, plump cabbages, and overflowing woven harvest baskets
 * - Charming timber Rabbit Keeper's pavilion shelter + elevated wooden rabbit hutches,
 *   golden hay bales, carrot crates, and wooden feeding troughs
 * - Storybook arched wooden entrance gate crowned with a sculpted 3D bunny-ears crest & lantern
 * - Mossy river-stone woodland drinking spring with live animated translucent freshwater
 * - Rustic split-rail paddock fence arcs (with open bunny passages), mossy hollow logs,
 *   wild clover/daisy/dandelion blossoms, and sheltering birch/apple (or snowy spruce) trees
 */
object WorldRabbitRegionBuilder {

    private const val VERTEX_FLOATS = 11
    private const val TWO_PI = (PI * 2.0).toFloat()
    private const val MAX_VERTS_PER_CHUNK = 24000

    private fun lin(c: Float): Float = c.coerceIn(0f, 1f).pow(2.2f)

    private fun hash01(seed: Int, salt: Int): Float {
        var x = seed * 374761393 + salt * 668265263
        x = (x xor (x ushr 13)) * 1274126177
        x = x xor (x ushr 16)
        return (x and 0x7FFFFFFF).toFloat() / 0x7FFFFFFF.toFloat()
    }

    private fun terrainY(x: Float, z: Float): Float = WorldGeography.renderedTerrainY(x, z)

    private class RabbitMeshBuilder {
        class Bucket(val mat: MatId, val custom: CustomWorldMat) {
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

            fun addVertex(
                x: Float, y: Float, z: Float,
                nx: Float, ny: Float, nz: Float,
                u: Float, v: Float,
                r: Float, g: Float, b: Float
            ): Short {
                ensure(1, 0)
                val base = vertCount * VERTEX_FLOATS
                verts[base] = x; verts[base + 1] = y; verts[base + 2] = z
                verts[base + 3] = nx; verts[base + 4] = ny; verts[base + 5] = nz
                verts[base + 6] = u; verts[base + 7] = v
                verts[base + 8] = r; verts[base + 9] = g; verts[base + 10] = b
                if (x < minX) minX = x; if (x > maxX) maxX = x
                if (y < minY) minY = y; if (y > maxY) maxY = y
                if (z < minZ) minZ = z; if (z > maxZ) maxZ = z
                val idx = vertCount.toShort()
                vertCount++
                return idx
            }

            fun addTri(a: Short, b: Short, c: Short) {
                ensure(0, 3)
                indices[idxCount++] = a
                indices[idxCount++] = b
                indices[idxCount++] = c
            }
        }

        private val completed = ArrayList<WorldMatChunk>()
        private val active = LinkedHashMap<Long, Bucket>()

        private fun key(mat: MatId, custom: CustomWorldMat): Long =
            (mat.ordinal.toLong() shl 16) or custom.ordinal.toLong()

        private fun bucket(mat: MatId, custom: CustomWorldMat = CustomWorldMat.NONE, needVerts: Int = 64): Bucket {
            val k = key(mat, custom)
            val existing = active[k]
            if (existing != null && existing.vertCount + needVerts <= MAX_VERTS_PER_CHUNK) {
                return existing
            }
            if (existing != null && existing.idxCount > 0) {
                flushBucket(existing)
            }
            val fresh = Bucket(mat, custom)
            active[k] = fresh
            return fresh
        }

        private fun flushBucket(b: Bucket) {
            if (b.idxCount == 0) return
            val cx = (b.minX + b.maxX) * 0.5f
            val cy = (b.minY + b.maxY) * 0.5f
            val cz = (b.minZ + b.maxZ) * 0.5f
            val dx = (b.maxX - b.minX) * 0.5f
            val dy = (b.maxY - b.minY) * 0.5f
            val dz = (b.maxZ - b.minZ) * 0.5f
            val rad = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(1f)
            completed.add(
                WorldMatChunk(
                    mat = b.mat,
                    verts = b.verts.copyOf(b.vertCount * VERTEX_FLOATS),
                    indices = b.indices.copyOf(b.idxCount),
                    cx = cx, cy = cy, cz = cz,
                    radius = rad,
                    customMat = b.custom
                )
            )
        }

        fun finish(): List<WorldMatChunk> {
            for (b in active.values) flushBucket(b)
            active.clear()
            return completed
        }

        fun addTriRaw(
            mat: MatId,
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            x2: Float, y2: Float, z2: Float,
            sr: Float, sg: Float, sb: Float,
            doubleSided: Boolean = false,
            custom: CustomWorldMat = CustomWorldMat.NONE
        ) {
            val ux = x1 - x0; val uy = y1 - y0; val uz = z1 - z0
            val vx = x2 - x0; val vy = y2 - y0; val vz = z2 - z0
            var nx = uy * vz - uz * vy
            var ny = uz * vx - ux * vz
            var nz = ux * vy - uy * vx
            val len = sqrt(nx * nx + ny * ny + nz * nz)
            if (len > 1e-6f) { nx /= len; ny /= len; nz /= len } else { nx = 0f; ny = 1f; nz = 0f }
            val lr = lin(sr); val lg = lin(sg); val lb = lin(sb)
            val b = bucket(mat, custom, if (doubleSided) 6 else 3)
            val v0 = b.addVertex(x0, y0, z0, nx, ny, nz, 0.25f, 0.25f, lr, lg, lb)
            val v1 = b.addVertex(x1, y1, z1, nx, ny, nz, 0.75f, 0.25f, lr, lg, lb)
            val v2 = b.addVertex(x2, y2, z2, nx, ny, nz, 0.50f, 0.75f, lr, lg, lb)
            b.addTri(v0, v1, v2)
            if (doubleSided) {
                val b0 = b.addVertex(x0, y0, z0, -nx, -ny, -nz, 0.25f, 0.25f, lr * 0.90f, lg * 0.90f, lb * 0.90f)
                val b1 = b.addVertex(x2, y2, z2, -nx, -ny, -nz, 0.50f, 0.75f, lr * 0.90f, lg * 0.90f, lb * 0.90f)
                val b2 = b.addVertex(x1, y1, z1, -nx, -ny, -nz, 0.75f, 0.25f, lr * 0.90f, lg * 0.90f, lb * 0.90f)
                b.addTri(b0, b1, b2)
            }
        }

        fun addQuadRaw(
            mat: MatId,
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            x2: Float, y2: Float, z2: Float,
            x3: Float, y3: Float, z3: Float,
            sr: Float, sg: Float, sb: Float,
            doubleSided: Boolean = false,
            custom: CustomWorldMat = CustomWorldMat.NONE
        ) {
            val ux = x1 - x0; val uy = y1 - y0; val uz = z1 - z0
            val vx = x3 - x0; val vy = y3 - y0; val vz = z3 - z0
            var nx = uy * vz - uz * vy
            var ny = uz * vx - ux * vz
            var nz = ux * vy - uy * vx
            val len = sqrt(nx * nx + ny * ny + nz * nz)
            if (len > 1e-6f) { nx /= len; ny /= len; nz /= len } else { nx = 0f; ny = 1f; nz = 0f }
            val lr = lin(sr); val lg = lin(sg); val lb = lin(sb)
            val b = bucket(mat, custom, if (doubleSided) 8 else 4)
            val v0 = b.addVertex(x0, y0, z0, nx, ny, nz, 0f, 0f, lr, lg, lb)
            val v1 = b.addVertex(x1, y1, z1, nx, ny, nz, 1f, 0f, lr, lg, lb)
            val v2 = b.addVertex(x2, y2, z2, nx, ny, nz, 1f, 1f, lr, lg, lb)
            val v3 = b.addVertex(x3, y3, z3, nx, ny, nz, 0f, 1f, lr, lg, lb)
            b.addTri(v0, v1, v2)
            b.addTri(v0, v2, v3)
            if (doubleSided) {
                val b0 = b.addVertex(x0, y0, z0, -nx, -ny, -nz, 0f, 0f, lr * 0.90f, lg * 0.90f, lb * 0.90f)
                val b1 = b.addVertex(x3, y3, z3, -nx, -ny, -nz, 0f, 1f, lr * 0.90f, lg * 0.90f, lb * 0.90f)
                val b2 = b.addVertex(x2, y2, z2, -nx, -ny, -nz, 1f, 1f, lr * 0.90f, lg * 0.90f, lb * 0.90f)
                val b3 = b.addVertex(x1, y1, z1, -nx, -ny, -nz, 1f, 0f, lr * 0.90f, lg * 0.90f, lb * 0.90f)
                b.addTri(b0, b1, b2)
                b.addTri(b0, b2, b3)
            }
        }

        fun addRotBox(
            mat: MatId,
            cx: Float, y0: Float, cz: Float,
            w: Float, h: Float, d: Float,
            rotY: Float,
            sr: Float, sg: Float, sb: Float,
            custom: CustomWorldMat = CustomWorldMat.NONE
        ) {
            val c = cos(rotY); val s = sin(rotY)
            val hw = w * 0.5f; val hd = d * 0.5f; val y1 = y0 + h
            fun wx(lx: Float, lz: Float) = cx + lx * c - lz * s
            fun wz(lx: Float, lz: Float) = cz + lx * s + lz * c
            val x00 = wx(-hw, -hd); val z00 = wz(-hw, -hd)
            val x10 = wx(hw, -hd);  val z10 = wz(hw, -hd)
            val x11 = wx(hw, hd);   val z11 = wz(hw, hd)
            val x01 = wx(-hw, hd);  val z01 = wz(-hw, hd)
            // Top
            addQuadRaw(mat, x00, y1, z00, x01, y1, z01, x11, y1, z11, x10, y1, z10, sr * 1.05f, sg * 1.05f, sb * 1.05f, custom = custom)
            // Front (+Z)
            addQuadRaw(mat, x01, y0, z01, x11, y0, z11, x11, y1, z11, x01, y1, z01, sr * 0.96f, sg * 0.96f, sb * 0.96f, custom = custom)
            // Back (-Z)
            addQuadRaw(mat, x10, y0, z10, x00, y0, z00, x00, y1, z00, x10, y1, z10, sr * 0.88f, sg * 0.88f, sb * 0.88f, custom = custom)
            // Right (+X)
            addQuadRaw(mat, x11, y0, z11, x10, y0, z10, x10, y1, z10, x11, y1, z11, sr * 0.92f, sg * 0.92f, sb * 0.92f, custom = custom)
            // Left (-X)
            addQuadRaw(mat, x00, y0, z00, x01, y0, z01, x01, y1, z01, x00, y1, z00, sr * 0.90f, sg * 0.90f, sb * 0.90f, custom = custom)
        }

        fun addCylinder(
            mat: MatId,
            cx: Float, y0: Float, cz: Float,
            rBot: Float, rTop: Float, h: Float,
            sides: Int,
            sr: Float, sg: Float, sb: Float,
            capTop: Boolean = true,
            custom: CustomWorldMat = CustomWorldMat.NONE
        ) {
            val y1 = y0 + h
            for (i in 0 until sides) {
                val a0 = TWO_PI * i / sides
                val a1 = TWO_PI * (i + 1) / sides
                val c0 = cos(a0); val s0 = sin(a0)
                val c1 = cos(a1); val s1 = sin(a1)
                val shade = 0.88f + 0.14f * (0.5f + 0.5f * c0)
                addQuadRaw(
                    mat,
                    cx + c0 * rBot, y0, cz + s0 * rBot,
                    cx + c1 * rBot, y0, cz + s1 * rBot,
                    cx + c1 * rTop, y1, cz + s1 * rTop,
                    cx + c0 * rTop, y1, cz + s0 * rTop,
                    (sr * shade).coerceAtMost(1f), (sg * shade).coerceAtMost(1f), (sb * shade).coerceAtMost(1f),
                    custom = custom
                )
                if (capTop && rTop > 0.01f) {
                    addTriRaw(
                        mat,
                        cx, y1, cz,
                        cx + c1 * rTop, y1, cz + s1 * rTop,
                        cx + c0 * rTop, y1, cz + s0 * rTop,
                        (sr * 1.06f).coerceAtMost(1f), (sg * 1.06f).coerceAtMost(1f), (sb * 1.06f).coerceAtMost(1f),
                        custom = custom
                    )
                }
            }
        }

        fun addBeam(
            mat: MatId,
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            thick: Float,
            sr: Float, sg: Float, sb: Float,
            custom: CustomWorldMat = CustomWorldMat.NONE
        ) {
            val dx = x1 - x0; val dz = z1 - z0
            val len = hypot(dx, dz).coerceAtLeast(1e-4f)
            val px = (-dz / len) * (thick * 0.5f)
            val pz = (dx / len) * (thick * 0.5f)
            val hh = thick * 0.5f
            addQuadRaw(mat, x0 - px, y0 + hh, z0 - pz, x1 - px, y1 + hh, z1 - pz, x1 + px, y1 + hh, z1 + pz, x0 + px, y0 + hh, z0 + pz, sr * 1.04f, sg * 1.04f, sb * 1.04f, custom = custom)
            addQuadRaw(mat, x0 + px, y0 - hh, z0 + pz, x1 + px, y1 - hh, z1 + pz, x1 + px, y1 + hh, z1 + pz, x0 + px, y0 + hh, z0 + pz, sr * 0.92f, sg * 0.92f, sb * 0.92f, custom = custom)
            addQuadRaw(mat, x1 - px, y1 - hh, z1 - pz, x0 - px, y0 - hh, z0 - pz, x0 - px, y0 + hh, z0 - pz, x1 - px, y1 + hh, z1 - pz, sr * 0.88f, sg * 0.88f, sb * 0.88f, custom = custom)
        }

        fun addHorizontalCylinder(
            mat: MatId,
            cx: Float, cy: Float, cz: Float,
            radius: Float, length: Float,
            rotY: Float, sides: Int,
            sr: Float, sg: Float, sb: Float,
            custom: CustomWorldMat = CustomWorldMat.NONE
        ) {
            val c = cos(rotY); val s = sin(rotY)
            val hl = length * 0.5f
            fun wx(lx: Float, lz: Float) = cx + lx * c - lz * s
            fun wz(lx: Float, lz: Float) = cz + lx * s + lz * c
            for (i in 0 until sides) {
                val a0 = TWO_PI * i / sides
                val a1 = TWO_PI * (i + 1) / sides
                val y0 = cy + sin(a0) * radius; val r0 = cos(a0) * radius
                val y1 = cy + sin(a1) * radius; val r1 = cos(a1) * radius
                val shade = 0.84f + 0.18f * (0.5f + 0.5f * sin((a0 + a1) * 0.5f))
                val cr = (sr * shade).coerceAtMost(1f)
                val cg = (sg * shade).coerceAtMost(1f)
                val cb = (sb * shade).coerceAtMost(1f)
                addQuadRaw(
                    mat,
                    wx(-hl, r0), y0, wz(-hl, r0),
                    wx(hl, r0), y0, wz(hl, r0),
                    wx(hl, r1), y1, wz(hl, r1),
                    wx(-hl, r1), y1, wz(-hl, r1),
                    cr, cg, cb,
                    custom = custom
                )
                // End caps
                addTriRaw(mat, wx(-hl, 0f), cy, wz(-hl, 0f), wx(-hl, r1), y1, wz(-hl, r1), wx(-hl, r0), y0, wz(-hl, r0), sr * 0.86f, sg * 0.86f, sb * 0.86f, custom = custom)
                addTriRaw(mat, wx(hl, 0f), cy, wz(hl, 0f), wx(hl, r0), y0, wz(hl, r0), wx(hl, r1), y1, wz(hl, r1), sr * 0.90f, sg * 0.90f, sb * 0.90f, custom = custom)
            }
        }

        fun addEllipsoid(
            mat: MatId,
            cx: Float, cy: Float, cz: Float,
            rx: Float, ry: Float, rz: Float,
            sr: Float, sg: Float, sb: Float,
            stacks: Int = 4, slices: Int = 8,
            hemiOnly: Boolean = false,
            custom: CustomWorldMat = CustomWorldMat.NONE
        ) {
            val startP = if (hemiOnly) 0f else -PI.toFloat() * 0.5f
            val spanP = if (hemiOnly) PI.toFloat() * 0.5f else PI.toFloat()
            for (i in 0 until stacks) {
                val p0 = startP + spanP * i / stacks
                val p1 = startP + spanP * (i + 1) / stacks
                val cp0 = cos(p0); val sp0 = sin(p0)
                val cp1 = cos(p1); val sp1 = sin(p1)
                val shade = 0.85f + 0.17f * ((sp0 + sp1) * 0.5f + 0.5f).coerceIn(0f, 1f)
                val cr = (sr * shade).coerceAtMost(1f)
                val cg = (sg * shade).coerceAtMost(1f)
                val cb = (sb * shade).coerceAtMost(1f)
                for (j in 0 until slices) {
                    val t0 = TWO_PI * j / slices
                    val t1 = TWO_PI * (j + 1) / slices
                    val ct0 = cos(t0); val st0 = sin(t0)
                    val ct1 = cos(t1); val st1 = sin(t1)
                    val x00 = cx + rx * cp0 * ct0; val y00 = cy + ry * sp0; val z00 = cz + rz * cp0 * st0
                    val x01 = cx + rx * cp0 * ct1; val y01 = cy + ry * sp0; val z01 = cz + rz * cp0 * st1
                    val x11 = cx + rx * cp1 * ct1; val y11 = cy + ry * sp1; val z11 = cz + rz * cp1 * st1
                    val x10 = cx + rx * cp1 * ct0; val y10 = cy + ry * sp1; val z10 = cz + rz * cp1 * st0
                    if (i > 0 || hemiOnly) addTriRaw(mat, x00, y00, z00, x01, y01, z01, x11, y11, z11, cr, cg, cb, custom = custom)
                    if (i < stacks - 1) addTriRaw(mat, x00, y00, z00, x11, y11, z11, x10, y10, z10, cr, cg, cb, custom = custom)
                }
            }
        }
    }

    private class ShadowBuf {
        var data = FloatArray(1024 * 5)
        var size = 0

        fun addQuad(cx: Float, cz: Float, rx: Float, rz: Float) {
            val need = size + 30
            if (need > data.size) data = data.copyOf(max(data.size * 2, need))
            val y00 = terrainY(cx - rx, cz - rz) + 0.06f
            val y10 = terrainY(cx + rx, cz - rz) + 0.06f
            val y11 = terrainY(cx + rx, cz + rz) + 0.06f
            val y01 = terrainY(cx - rx, cz + rz) + 0.06f
            fun push(x: Float, y: Float, z: Float, u: Float, v: Float) {
                data[size++] = x; data[size++] = y; data[size++] = z; data[size++] = u; data[size++] = v
            }
            push(cx - rx, y00, cz - rz, -1f, -1f)
            push(cx + rx, y10, cz - rz, 1f, -1f)
            push(cx + rx, y11, cz + rz, 1f, 1f)
            push(cx - rx, y00, cz - rz, -1f, -1f)
            push(cx + rx, y11, cz + rz, 1f, 1f)
            push(cx - rx, y01, cz + rz, -1f, 1f)
        }

        fun toArray(): FloatArray = data.copyOf(size)
    }

    private class WaterBuf {
        var data = FloatArray(512 * 5)
        var size = 0

        fun addTri(
            x0: Float, y0: Float, z0: Float, u0: Float, v0: Float,
            x1: Float, y1: Float, z1: Float, u1: Float, v1: Float,
            x2: Float, y2: Float, z2: Float, u2: Float, v2: Float
        ) {
            val need = size + 15
            if (need > data.size) data = data.copyOf(max(data.size * 2, need))
            data[size++] = x0; data[size++] = y0; data[size++] = z0; data[size++] = u0; data[size++] = v0
            data[size++] = x1; data[size++] = y1; data[size++] = z1; data[size++] = u1; data[size++] = v1
            data[size++] = x2; data[size++] = y2; data[size++] = z2; data[size++] = u2; data[size++] = v2
        }

        fun toArray(): FloatArray = data.copyOf(size)
    }

    /**
     * Builds all 3D Rabbit Region sanctuaries ([WildlifeHotspotType.RABBIT_WARREN]) for the active map mode.
     * Splits cleanly across Phase 1 (`includeAurelia`) and Phase 2 (`includeOuter`) for fast loading.
     */
    fun buildRabbitRegions(includeAurelia: Boolean, includeOuter: Boolean): WorldRabbitRegionsData {
        val rabbitZones = WorldGeography.wildlifeHotspotZones.filter {
            it.type == WildlifeHotspotType.RABBIT_WARREN
        }
        if (rabbitZones.isEmpty()) {
            return WorldRabbitRegionsData(emptyList(), FloatArray(0), FloatArray(0))
        }

        val mesh = RabbitMeshBuilder()
        val shadows = ShadowBuf()
        val water = WaterBuf()

        for (wz in rabbitZones) {
            val isHeroAurelia = WorldGeography.hasLockedCentralVillage && wz.id == "wildlife_rabbit_hero"
            if (isHeroAurelia && !includeAurelia) continue
            if (!isHeroAurelia && !includeOuter) continue
            buildSingleRabbitRegion(wz, isHero = (wz.id == "wildlife_rabbit_hero"), mesh, shadows, water)
        }

        return WorldRabbitRegionsData(mesh.finish(), shadows.toArray(), water.toArray())
    }

    private fun buildSingleRabbitRegion(
        wz: WildlifeHotspotZone,
        isHero: Boolean,
        mesh: RabbitMeshBuilder,
        shadows: ShadowBuf,
        water: WaterBuf
    ) {
        val cx = wz.x
        val cz = wz.z
        val r = wz.radius
        val cold = wz.isColdBiome
        val seed = wz.seed * 41 + 19

        // 1. Storybook Arched Wooden Entrance Gate with Sculpted 3D Bunny-Ears Crest (facing South / approach)
        val gateDist = r * 0.78f
        val gateAng = PI.toFloat() * 0.50f + (hash01(seed, 1) - 0.5f) * 0.25f
        val gateX = cx + cos(gateAng) * gateDist
        val gateZ = cz + sin(gateAng) * gateDist
        buildBunnyEntranceGate(gateX, gateZ, gateAng - PI.toFloat() * 0.5f, cold, mesh, shadows)

        // 2. Charming Timber Rabbit Keeper's Gazebo Shelter & Hay Loft on the North-West rim
        val shelterAng = -PI.toFloat() * 0.72f + (hash01(seed, 2) - 0.5f) * 0.22f
        val shelterDist = r * 0.64f
        val shelterX = cx + cos(shelterAng) * shelterDist
        val shelterZ = cz + sin(shelterAng) * shelterDist
        buildRabbitKeeperPavilion(shelterX, shelterZ, shelterAng + PI.toFloat() * 0.5f, cold, mesh, shadows)

        // 3. Crystal Woodland Drinking Spring / Bunny Pond on the East rim (with live freshwater!)
        val pondAng = -0.18f + (hash01(seed, 3) - 0.5f) * 0.25f
        val pondDist = r * 0.58f
        val pondX = cx + cos(pondAng) * pondDist
        val pondZ = cz + sin(pondAng) * pondDist
        buildBunnySpringPond(pondX, pondZ, if (isHero) 5.8f else 5.2f, cold, seed + 300, mesh, water)

        // 4. Elevated Rustic Wooden Rabbit Hutches (3 for hero, 2 for outer regions)
        val hutchCount = if (isHero) 3 else 2
        for (h in 0 until hutchCount) {
            val hAng = shelterAng + 0.34f + h * 0.24f
            val hDist = r * (0.58f + (h % 2) * 0.08f)
            val hx = cx + cos(hAng) * hDist
            val hz = cz + sin(hAng) * hDist
            buildWoodenRabbitHutch(hx, hz, hAng + PI.toFloat() * 0.5f, cold, mesh, shadows)
        }

        // 5. Sculpted Hobbit-Style Grass-Capped Rabbit Burrow Mounds (8 for hero, 6 for outer)
        val burrowCount = if (isHero) 8 else 6
        for (i in 0 until burrowCount) {
            val baseAng = (i.toFloat() / burrowCount) * TWO_PI + 0.35f + (hash01(seed, 20 + i) - 0.5f) * 0.22f
            val bDist = r * (0.28f + 0.38f * hash01(seed, 40 + i))
            val bx = cx + cos(baseAng) * bDist
            val bz = cz + sin(baseAng) * bDist
            // Keep clear of pond & keeper's shelter
            if (hypot(bx - pondX, bz - pondZ) < 10.5f) continue
            if (hypot(bx - shelterX, bz - shelterZ) < 11.0f) continue
            val moundScale = if (isHero) (0.95f + hash01(seed, 60 + i) * 0.42f) else (0.88f + hash01(seed, 60 + i) * 0.36f)
            // Face burrow entrance roughly toward the open sunlit meadow center
            val faceAng = kotlin.math.atan2(cz - bz, cx - bx) + (hash01(seed, 80 + i) - 0.5f) * 0.55f
            buildRabbitBurrowMound(bx, bz, moundScale, faceAng, cold, seed + 100 + i * 17, mesh, shadows)
        }

        // 6. Lush Raised Carrot & Cabbage Garden Plots (5 for hero, 3 for outer)
        val plotCount = if (isHero) 5 else 3
        for (p in 0 until plotCount) {
            val pAng = 1.02f + p * (TWO_PI / (plotCount + 1)) * 0.82f + (hash01(seed, 120 + p) - 0.5f) * 0.16f
            val pDist = r * (0.40f + (p % 2) * 0.16f)
            val px = cx + cos(pAng) * pDist
            val pz = cz + sin(pAng) * pDist
            if (hypot(px - pondX, pz - pondZ) < 10.5f) continue
            if (hypot(px - shelterX, pz - shelterZ) < 10.5f) continue
            if (hypot(px - gateX, pz - gateZ) < 9.0f) continue
            buildCarrotAndCabbagePlot(px, pz, pAng + PI.toFloat() * 0.5f, isHero, cold, seed + 400 + p * 29, mesh, shadows)
        }

        // 7. Wooden Feeding Troughs & Overflowing Carrot Baskets + Golden Haystacks
        val troughCount = if (isHero) 4 else 2
        for (t in 0 until troughCount) {
            val tAng = (t.toFloat() / troughCount) * TWO_PI + 0.72f
            val tDist = r * (0.24f + 0.18f * hash01(seed, 210 + t))
            val tx = cx + cos(tAng) * tDist
            val tz = cz + sin(tAng) * tDist
            if (hypot(tx - pondX, tz - pondZ) < 8.5f) continue
            buildCarrotFeedingTrough(tx, tz, tAng + 0.6f, mesh, shadows)
        }

        val hayCount = if (isHero) 5 else 3
        for (hb in 0 until hayCount) {
            val a = shelterAng - 0.25f + hb * 0.18f
            val d = r * (0.52f + 0.16f * hash01(seed, 250 + hb))
            val hx = cx + cos(a) * d
            val hz = cz + sin(a) * d
            val hy = terrainY(hx, hz)
            val hRot = hash01(seed, 270 + hb) * PI.toFloat()
            mesh.addHorizontalCylinder(MatId.WHEAT_GOLD, hx, hy + 0.62f, hz, 0.68f, 1.55f, hRot, 8, 0.98f, 0.89f, 0.56f)
            shadows.addQuad(hx, hz, 1.25f, 0.95f)
        }

        // 8. Mossy Hollow Logs (classic rabbit hideouts)
        val logCount = if (isHero) 4 else 3
        for (lg in 0 until logCount) {
            val lAng = 0.25f + lg * (TWO_PI / logCount) + hash01(seed, 310 + lg) * 0.35f
            val lDist = r * (0.48f + 0.20f * hash01(seed, 330 + lg))
            val lx = cx + cos(lAng) * lDist
            val lz = cz + sin(lAng) * lDist
            if (hypot(lx - pondX, lz - pondZ) < 9.0f) continue
            val ly = terrainY(lx, lz)
            val lRot = lAng + 0.8f
            mesh.addHorizontalCylinder(MatId.TREE_BARK, lx, ly + 0.42f, lz, 0.46f, 3.4f, lRot, 7, 0.56f, 0.45f, 0.33f)
            // Soft emerald moss cushion along top of hollow log
            val mc = cos(lRot); val ms = sin(lRot)
            mesh.addEllipsoid(
                MatId.PASTURE_GRASS,
                lx + mc * 0.35f, ly + 0.78f, lz + ms * 0.35f,
                1.05f, 0.24f, 0.38f,
                if (cold) 0.62f else 0.40f, if (cold) 0.74f else 0.68f, if (cold) 0.64f else 0.30f,
                stacks = 3, slices = 6, hemiOnly = true
            )
            shadows.addQuad(lx, lz, 1.85f, 0.85f)
        }

        // 9. Low Charming Split-Rail Wooden Paddock Fence Arcs (with wide open bunny-pass gaps!)
        buildPerimeterPaddockFences(cx, cz, r * 0.82f, gateAng, mesh)

        // 10. Dense Wild Clover, Daisy, Buttercup & Dandelion Meadow Blooms
        val bloomCount = if (isHero) 92 else 54
        for (fl in 0 until bloomCount) {
            val fAng = hash01(seed, 500 + fl) * TWO_PI
            val fDist = r * (0.08f + sqrt(hash01(seed, 700 + fl)) * 0.84f)
            val fx = cx + cos(fAng) * fDist
            val fz = cz + sin(fAng) * fDist
            if (hypot(fx - pondX, fz - pondZ) < 6.2f) continue
            val fy = terrainY(fx, fz)
            addCloverAndWildflowerTuft(fx, fy, fz, fl, cold, seed + fl * 13, mesh)
        }

        // 11. Sheltering Sunlit Birch / Apple (or Snow-Dusted Spruce) Perimeter Shade Trees
        val treeCount = if (isHero) 7 else 5
        for (tr in 0 until treeCount) {
            val tAng = gateAng + 0.48f + (tr.toFloat() / treeCount) * (TWO_PI - 0.96f)
            val tDist = r * (0.86f + hash01(seed, 900 + tr) * 0.14f)
            val tx = cx + cos(tAng) * tDist
            val tz = cz + sin(tAng) * tDist
            if (hypot(tx - shelterX, tz - shelterZ) < 9.5f) continue
            if (hypot(tx - pondX, tz - pondZ) < 9.5f) continue
            buildPerimeterShadeTree(tx, tz, 0.88f + hash01(seed, 940 + tr) * 0.34f, cold, seed + 980 + tr * 23, mesh, shadows)
        }
    }

    /**
     * Sculpted Hobbit-Style Grass-Capped Rabbit Burrow Mound:
     * Lush dome hillock, dark recessed tunnel arch, curved timber lintel, cobblestones & dug earth apron.
     */
    private fun buildRabbitBurrowMound(
        x: Float, z: Float, scale: Float, faceAng: Float, cold: Boolean, seed: Int,
        mesh: RabbitMeshBuilder, shadows: ShadowBuf
    ) {
        val y0 = terrainY(x, z)
        val rx = 3.25f * scale
        val ry = 2.05f * scale
        val rz = 2.85f * scale
        val c = cos(faceAng); val s = sin(faceAng)

        // Lush clover-grass dome hillock anchored into ground (-0.45f skirt so hillside burrows never float)
        mesh.addEllipsoid(
            MatId.PASTURE_GRASS,
            x, y0 - 0.40f, z,
            rx, ry + 0.40f, rz,
            if (cold) 0.72f else 0.48f,
            if (cold) 0.80f else 0.72f,
            if (cold) 0.76f else 0.34f,
            stacks = 4, slices = 10, hemiOnly = true
        )
        // Secondary side hump for organic warren silhouette
        val sx = x - s * (rx * 0.48f) - c * (rx * 0.25f)
        val sz = z + c * (rx * 0.48f) - s * (rx * 0.25f)
        mesh.addEllipsoid(
            MatId.PASTURE_GRASS,
            sx, terrainY(sx, sz) - 0.35f, sz,
            rx * 0.62f, ry * 0.68f + 0.35f, rz * 0.60f,
            if (cold) 0.76f else 0.44f,
            if (cold) 0.83f else 0.68f,
            if (cold) 0.78f else 0.32f,
            stacks = 3, slices = 8, hemiOnly = true
        )

        // Burrow entrance position on front face (+faceAng)
        val mouthDist = rx * 0.76f
        val mx = x + c * mouthDist
        val mz = z + s * mouthDist
        val my = terrainY(mx, mz)

        // Dark recessed burrow mouth opening
        mesh.addEllipsoid(
            MatId.TIMBER_DARK,
            mx, my + 0.58f * scale, mz,
            0.78f * scale, 0.74f * scale, 0.78f * scale,
            0.14f, 0.11f, 0.09f,
            stacks = 3, slices = 7
        )

        // Curved weathered-oak timber lintel posts & top arch framing the burrow tunnel
        val perpX = -s; val perpZ = c
        val frameSpread = 0.82f * scale
        val frameH = 1.18f * scale
        val lx0 = mx - perpX * frameSpread + c * 0.22f * scale
        val lz0 = mz - perpZ * frameSpread + s * 0.22f * scale
        val rx0 = mx + perpX * frameSpread + c * 0.22f * scale
        val rz0 = mz + perpZ * frameSpread + s * 0.22f * scale
        mesh.addCylinder(MatId.PASTURE_TIMBER, lx0, my - 0.25f, lz0, 0.16f * scale, 0.14f * scale, frameH + 0.25f, 6, 0.76f, 0.58f, 0.38f)
        mesh.addCylinder(MatId.PASTURE_TIMBER, rx0, my - 0.25f, rz0, 0.16f * scale, 0.14f * scale, frameH + 0.25f, 6, 0.76f, 0.58f, 0.38f)
        // Arched wooden lintel beam across top
        val midArchX = (lx0 + rx0) * 0.5f
        val midArchZ = (lz0 + rz0) * 0.5f
        mesh.addBeam(MatId.PASTURE_TIMBER, lx0, my + frameH * 0.92f, lz0, midArchX, my + frameH * 1.16f, midArchZ, 0.24f * scale, 0.80f, 0.62f, 0.42f)
        mesh.addBeam(MatId.PASTURE_TIMBER, midArchX, my + frameH * 1.16f, midArchZ, rx0, my + frameH * 0.92f, rz0, 0.24f * scale, 0.80f, 0.62f, 0.42f)

        // Warm spilled earth / freshly dug soil fan right outside burrow doorway
        val apronX = mx + c * (1.22f * scale)
        val apronZ = mz + s * (1.22f * scale)
        mesh.addEllipsoid(
            MatId.DIRT_ROAD,
            apronX, terrainY(apronX, apronZ) - 0.08f, apronZ,
            1.45f * scale, 0.32f * scale, 1.25f * scale,
            0.72f, 0.56f, 0.38f,
            stacks = 3, slices = 7, hemiOnly = true
        )

        // Ring of decorative smooth cobblestones edging the burrow apron
        for (st in 0 until 5) {
            val stOff = (st - 2) * 0.46f * scale
            val stX = mx + c * (0.68f * scale + hash01(seed, st) * 0.35f) + perpX * stOff
            val stZ = mz + s * (0.68f * scale + hash01(seed, st) * 0.35f) + perpZ * stOff
            mesh.addEllipsoid(
                MatId.STONE_LIGHT,
                stX, terrainY(stX, stZ) + 0.08f, stZ,
                0.28f * scale, 0.16f * scale, 0.24f * scale,
                0.76f, 0.74f, 0.70f,
                stacks = 2, slices = 5
            )
        }

        shadows.addQuad(x, z, rx * 1.12f, rz * 1.12f)
    }

    /**
     * Raised Split-Oak Carrot & Cabbage Garden Plot ("당근밭 & 양배추 밭"):
     * Rich dark soil bed, vibrant 3D orange carrots peeking out with feathery emerald tops,
     * plump cabbages, and a woven harvest basket overflowing with pulled carrots.
     */
    private fun buildCarrotAndCabbagePlot(
        cx: Float, cz: Float, rotY: Float, isHero: Boolean, cold: Boolean, seed: Int,
        mesh: RabbitMeshBuilder, shadows: ShadowBuf
    ) {
        val c = cos(rotY); val s = sin(rotY)
        val bedW = if (isHero) 7.4f else 6.2f
        val bedD = if (isHero) 4.4f else 3.8f
        val hw = bedW * 0.5f; val hd = bedD * 0.5f
        val yBase = terrainY(cx, cz)

        fun wx(lx: Float, lz: Float) = cx + lx * c - lz * s
        fun wz(lx: Float, lz: Float) = cz + lx * s + lz * c

        // Raised tilled rich-loam soil bed
        mesh.addRotBox(MatId.CROP_SOIL, cx, yBase - 0.35f, cz, bedW, 0.78f, bedD, rotY, 0.68f, 0.54f, 0.40f)
        // Weathered split-oak edging logs around all 4 sides
        val edgeY = yBase + 0.44f
        mesh.addBeam(MatId.PASTURE_TIMBER, wx(-hw, -hd), edgeY, wz(-hw, -hd), wx(hw, -hd), edgeY, wz(hw, -hd), 0.28f, 0.78f, 0.60f, 0.40f)
        mesh.addBeam(MatId.PASTURE_TIMBER, wx(-hw, hd), edgeY, wz(-hw, hd), wx(hw, hd), edgeY, wz(hw, hd), 0.28f, 0.78f, 0.60f, 0.40f)
        mesh.addBeam(MatId.PASTURE_TIMBER, wx(-hw, -hd), edgeY, wz(-hw, -hd), wx(-hw, hd), edgeY, wz(-hw, hd), 0.28f, 0.74f, 0.56f, 0.38f)
        mesh.addBeam(MatId.PASTURE_TIMBER, wx(hw, -hd), edgeY, wz(hw, -hd), wx(hw, hd), edgeY, wz(hw, hd), 0.28f, 0.74f, 0.56f, 0.38f)

        // 3 Furrowed Rows of 3D Orange Carrots + Plump Jade Cabbages
        val rows = 3
        val cols = if (isHero) 7 else 5
        for (ri in 0 until rows) {
            val lz = -hd + 0.85f + ri * ((bedD - 1.7f) / max(1, rows - 1))
            // Raised soil furrow ridge along each row
            mesh.addHorizontalCylinder(
                MatId.CROP_SOIL,
                wx(0f, lz), yBase + 0.42f, wz(0f, lz),
                0.24f, bedW - 0.6f, rotY, 6,
                0.62f, 0.48f, 0.36f
            )
            for (ci in 0 until cols) {
                val lx = -hw + 0.75f + ci * ((bedW - 1.5f) / max(1, cols - 1)) + (hash01(seed, ri * 17 + ci) - 0.5f) * 0.18f
                val px = wx(lx, lz)
                val pz = wz(lx, lz)
                val py = max(yBase + 0.48f, terrainY(px, pz) + 0.42f)

                if (ri == 2 && (ci % 2 == 0)) {
                    // Plump layered green cabbage head
                    mesh.addEllipsoid(
                        MatId.CROP_PLANTS,
                        px, py + 0.24f, pz,
                        0.36f, 0.28f, 0.36f,
                        if (cold) 0.48f else 0.36f, if (cold) 0.78f else 0.74f, if (cold) 0.54f else 0.34f,
                        stacks = 3, slices = 6
                    )
                    // Bright inner cabbage heart
                    mesh.addEllipsoid(
                        MatId.PASTURE_GRASS,
                        px, py + 0.36f, pz,
                        0.20f, 0.18f, 0.20f,
                        0.68f, 0.88f, 0.54f,
                        stacks = 2, slices = 5
                    )
                } else {
                    // Bright vibrant 3D orange carrot crown peeking out of soil!
                    mesh.addCylinder(
                        MatId.CANVAS_COLOR,
                        px, py - 0.04f, pz,
                        0.15f, 0.20f, 0.24f,
                        6,
                        0.98f, 0.46f, 0.10f
                    )
                    // Feathery 3-blade emerald carrot-top leaf tuft
                    for (bIdx in 0 until 3) {
                        val ba = rotY + bIdx * (TWO_PI / 3f) + hash01(seed, ci * 31 + bIdx) * 0.4f
                        val bc = cos(ba); val bs = sin(ba)
                        mesh.addTriRaw(
                            MatId.CROP_PLANTS,
                            px - bs * 0.07f, py + 0.18f, pz + bc * 0.07f,
                            px + bs * 0.07f, py + 0.18f, pz - bc * 0.07f,
                            px + bc * 0.34f, py + 0.68f, pz + bs * 0.34f,
                            0.28f, 0.74f, 0.24f,
                            doubleSided = true
                        )
                    }
                }
            }
        }

        // Woven Willow Harvest Basket overflowing with freshly pulled orange carrots beside the bed!
        val bskX = wx(hw + 0.95f, hd - 0.45f)
        val bskZ = wz(hw + 0.95f, hd - 0.45f)
        val bskY = terrainY(bskX, bskZ)
        mesh.addCylinder(MatId.WHEAT_GOLD, bskX, bskY, bskZ, 0.54f, 0.68f, 0.62f, 8, 0.84f, 0.64f, 0.34f, capTop = false)
        // Mound of 5 pulled bright orange carrots sticking out of the basket
        for (k in 0 until 5) {
            val ka = rotY + k * (TWO_PI / 5f)
            val kx = bskX + cos(ka) * 0.26f
            val kz = bskZ + sin(ka) * 0.26f
            mesh.addHorizontalCylinder(MatId.CANVAS_COLOR, kx, bskY + 0.64f, kz, 0.11f, 0.62f, ka + 0.4f, 5, 0.99f, 0.47f, 0.09f)
            mesh.addEllipsoid(MatId.CROP_PLANTS, kx + cos(ka) * 0.30f, bskY + 0.72f, kz + sin(ka) * 0.30f, 0.18f, 0.15f, 0.18f, 0.26f, 0.74f, 0.22f, stacks = 2, slices = 5)
        }

        shadows.addQuad(cx, cz, bedW * 0.56f, bedD * 0.56f)
    }

    /**
     * Storybook Arched Wooden Entrance Gate crowned with a Sculpted 3D Bunny-Ears Crest & Hanging Lantern!
     */
    private fun buildBunnyEntranceGate(
        cx: Float, cz: Float, rotY: Float, cold: Boolean,
        mesh: RabbitMeshBuilder, shadows: ShadowBuf
    ) {
        val c = cos(rotY); val s = sin(rotY)
        fun wx(lx: Float, lz: Float) = cx + lx * c - lz * s
        fun wz(lx: Float, lz: Float) = cz + lx * s + lz * c

        val postSpan = 3.25f
        val lx = wx(-postSpan, 0f); val lz = wz(-postSpan, 0f); val ly = terrainY(lx, lz)
        val rx = wx(postSpan, 0f);  val rz = wz(postSpan, 0f);  val ry = terrainY(rx, rz)
        val baseY = min(ly, ry)
        val topY = max(ly, ry) + 4.35f

        // Twin stone plinths + heavy carved oak gateposts
        mesh.addRotBox(MatId.STONE_LIGHT, lx, ly - 0.4f, lz, 0.88f, 1.05f, 0.88f, rotY, 0.78f, 0.75f, 0.70f)
        mesh.addRotBox(MatId.STONE_LIGHT, rx, ry - 0.4f, rz, 0.88f, 1.05f, 0.88f, rotY, 0.78f, 0.75f, 0.70f)
        mesh.addCylinder(MatId.TIMBER_BARN, lx, ly + 0.55f, lz, 0.28f, 0.24f, topY - ly - 0.35f, 7, 0.72f, 0.54f, 0.35f)
        mesh.addCylinder(MatId.TIMBER_BARN, rx, ry + 0.55f, rz, 0.28f, 0.24f, topY - ry - 0.35f, 7, 0.72f, 0.54f, 0.35f)

        // Arched wooden lintel beam + decorative gable roof eaves
        val midX = wx(0f, 0f); val midZ = wz(0f, 0f)
        mesh.addBeam(MatId.TIMBER_BARN, lx, topY - 0.20f, lz, midX, topY + 0.55f, midZ, 0.36f, 0.76f, 0.58f, 0.38f)
        mesh.addBeam(MatId.TIMBER_BARN, midX, topY + 0.55f, midZ, rx, topY - 0.20f, rz, 0.36f, 0.76f, 0.58f, 0.38f)
        // Diagonal timber knee braces
        mesh.addBeam(MatId.TIMBER_BARN, lx, topY - 1.35f, lz, wx(-postSpan + 1.15f, 0f), topY + 0.05f, wz(-postSpan + 1.15f, 0f), 0.22f, 0.70f, 0.52f, 0.34f)
        mesh.addBeam(MatId.TIMBER_BARN, rx, topY - 1.35f, rz, wx(postSpan - 1.15f, 0f), topY + 0.05f, wz(postSpan - 1.15f, 0f), 0.22f, 0.70f, 0.52f, 0.34f)

        // Decorative shingled miniature gable canopy over the archway crest
        val roofColorR = if (cold) 0.56f else 0.76f
        val roofColorG = if (cold) 0.62f else 0.40f
        val roofColorB = if (cold) 0.68f else 0.28f
        val eaveY = topY + 0.25f
        val ridgeY = topY + 1.15f
        mesh.addQuadRaw(
            MatId.ROOF_TERRACOTTA,
            wx(-postSpan - 0.5f, -0.78f), eaveY, wz(-postSpan - 0.5f, -0.78f),
            wx(postSpan + 0.5f, -0.78f), eaveY, wz(postSpan + 0.5f, -0.78f),
            wx(postSpan + 0.3f, 0f), ridgeY, wz(postSpan + 0.3f, 0f),
            wx(-postSpan - 0.3f, 0f), ridgeY, wz(-postSpan - 0.3f, 0f),
            roofColorR, roofColorG, roofColorB, doubleSided = true
        )
        mesh.addQuadRaw(
            MatId.ROOF_TERRACOTTA,
            wx(-postSpan - 0.3f, 0f), ridgeY, wz(-postSpan - 0.3f, 0f),
            wx(postSpan + 0.3f, 0f), ridgeY, wz(postSpan + 0.3f, 0f),
            wx(postSpan + 0.5f, 0.78f), eaveY, wz(postSpan + 0.5f, 0.78f),
            wx(-postSpan - 0.5f, 0.78f), eaveY, wz(-postSpan - 0.5f, 0.78f),
            roofColorR * 0.94f, roofColorG * 0.94f, roofColorB * 0.94f, doubleSided = true
        )

        // Sculpted 3D White-and-Pink BUNNY CREST & TWIN UPRIGHT BUNNY EARS crowning the archway!
        val crestY = ridgeY + 0.42f
        mesh.addEllipsoid(MatId.CANVAS_COLOR, midX, crestY, midZ, 0.62f, 0.54f, 0.42f, 0.99f, 0.98f, 0.96f, stacks = 4, slices = 8)
        // Cute pink nose on both front & back of crest so readable from either side
        mesh.addEllipsoid(MatId.CANVAS_COLOR, wx(0f, 0.42f), crestY - 0.04f, wz(0f, 0.42f), 0.14f, 0.10f, 0.08f, 0.98f, 0.60f, 0.68f, stacks = 2, slices = 5)
        mesh.addEllipsoid(MatId.CANVAS_COLOR, wx(0f, -0.42f), crestY - 0.04f, wz(0f, -0.42f), 0.14f, 0.10f, 0.08f, 0.98f, 0.60f, 0.68f, stacks = 2, slices = 5)
        // Iconic tall sculpted twin bunny ears!
        for (side in floatArrayOf(-1f, 1f)) {
            val earX = wx(side * 0.30f, 0f)
            val earZ = wz(side * 0.30f, 0f)
            mesh.addEllipsoid(MatId.CANVAS_COLOR, earX, crestY + 0.96f, earZ, 0.19f, 0.72f, 0.14f, 0.99f, 0.98f, 0.96f, stacks = 3, slices = 6)
            // Soft rosy pink inner ear accent
            mesh.addEllipsoid(MatId.CANVAS_COLOR, wx(side * 0.30f, 0.11f), crestY + 0.92f, wz(side * 0.30f, 0.11f), 0.10f, 0.52f, 0.06f, 0.99f, 0.70f, 0.76f, stacks = 2, slices = 5)
        }

        // Warm glowing amber lantern hanging beneath the center arch
        mesh.addCylinder(MatId.TIMBER_DARK, midX, topY - 0.25f, midZ, 0.04f, 0.04f, 0.65f, 5, 0.22f, 0.22f, 0.24f)
        mesh.addEllipsoid(MatId.CANVAS_COLOR, midX, topY - 0.45f, midZ, 0.24f, 0.30f, 0.24f, 1.00f, 0.84f, 0.42f, stacks = 3, slices = 6)

        shadows.addQuad(cx, cz, postSpan + 0.6f, 1.6f)
        if (baseY > -999f) Unit
    }

    /**
     * Charming Anno 1800 Timber Rabbit Keeper's Gazebo Shelter ("토끼 보호 오두막"):
     * Stone plinth, cream half-timbered walls on the back half, open sunny hay-storage veranda,
     * warm pitched roof, carrot crate stack, and wooden signpost.
     */
    private fun buildRabbitKeeperPavilion(
        cx: Float, cz: Float, rotY: Float, cold: Boolean,
        mesh: RabbitMeshBuilder, shadows: ShadowBuf
    ) {
        val c = cos(rotY); val s = sin(rotY)
        val w = 6.2f; val d = 4.6f
        val hw = w * 0.5f; val hd = d * 0.5f
        val y0 = terrainY(cx, cz)
        fun wx(lx: Float, lz: Float) = cx + lx * c - lz * s
        fun wz(lx: Float, lz: Float) = cz + lx * s + lz * c

        // Deep stone foundation plinth conforming to hillside
        mesh.addRotBox(MatId.STONE_LIGHT, cx, y0 - 1.25f, cz, w + 0.55f, 1.75f, d + 0.55f, rotY, 0.76f, 0.73f, 0.68f)
        val deckY = y0 + 0.50f

        // Cozy half-timbered back cabin (warm cream plaster + timber frame)
        mesh.addRotBox(MatId.WALL_CREAM, wx(0f, -hd * 0.38f), deckY, wz(0f, -hd * 0.38f), w - 0.35f, 2.85f, d * 0.52f, rotY, 0.96f, 0.92f, 0.84f)
        // Front veranda oak corner posts
        val postY = deckY
        for (px in floatArrayOf(-hw + 0.30f, 0f, hw - 0.30f)) {
            mesh.addCylinder(MatId.TIMBER_BARN, wx(px, hd - 0.30f), postY, wz(px, hd - 0.30f), 0.16f, 0.14f, 2.85f, 6, 0.66f, 0.48f, 0.30f)
        }
        // Timber doorway & warm window accent on front wall
        mesh.addRotBox(MatId.TIMBER_DARK, wx(-0.85f, -hd * 0.11f), deckY, wz(-0.85f, -hd * 0.11f), 1.15f, 2.05f, 0.22f, rotY, 0.58f, 0.40f, 0.24f)
        mesh.addRotBox(MatId.CANVAS_COLOR, wx(1.25f, -hd * 0.11f), deckY + 1.05f, wz(1.25f, -hd * 0.11f), 1.10f, 0.95f, 0.20f, rotY, 0.96f, 0.84f, 0.56f)

        // Steep Anno pitched terracotta/cedar shingle roof with generous overhanging eaves
        val eaveY = deckY + 2.80f
        val ridgeY = eaveY + 2.15f
        val rR = if (cold) 0.56f else 0.78f
        val rG = if (cold) 0.62f else 0.38f
        val rB = if (cold) 0.68f else 0.25f
        val ow = hw + 0.65f; val od = hd + 0.65f
        mesh.addQuadRaw(
            MatId.ROOF_TERRACOTTA,
            wx(-ow, -od), eaveY, wz(-ow, -od),
            wx(ow, -od), eaveY, wz(ow, -od),
            wx(ow, 0f), ridgeY, wz(ow, 0f),
            wx(-ow, 0f), ridgeY, wz(-ow, 0f),
            rR, rG, rB, doubleSided = true
        )
        mesh.addQuadRaw(
            MatId.ROOF_TERRACOTTA,
            wx(-ow, 0f), ridgeY, wz(-ow, 0f),
            wx(ow, 0f), ridgeY, wz(ow, 0f),
            wx(ow, od), eaveY, wz(ow, od),
            wx(-ow, od), eaveY, wz(-ow, od),
            rR * 0.93f, rG * 0.93f, rB * 0.93f, doubleSided = true
        )
        // Gable end triangles
        mesh.addTriRaw(MatId.WALL_CREAM, wx(-hw + 0.15f, -hd), eaveY, wz(-hw + 0.15f, -hd), wx(-hw + 0.15f, hd), eaveY, wz(-hw + 0.15f, hd), wx(-hw + 0.15f, 0f), ridgeY, wz(-hw + 0.15f, 0f), 0.92f, 0.88f, 0.78f, doubleSided = true)
        mesh.addTriRaw(MatId.WALL_CREAM, wx(hw - 0.15f, hd), eaveY, wz(hw - 0.15f, hd), wx(hw - 0.15f, -hd), eaveY, wz(hw - 0.15f, -hd), wx(hw - 0.15f, 0f), ridgeY, wz(hw - 0.15f, 0f), 0.92f, 0.88f, 0.78f, doubleSided = true)

        // Stacked wooden crates overflowing with bright orange carrots on the front veranda
        val crateX = wx(1.65f, hd * 0.45f)
        val crateZ = wz(1.65f, hd * 0.45f)
        mesh.addRotBox(MatId.PASTURE_TIMBER, crateX, deckY, crateZ, 1.15f, 0.78f, 0.92f, rotY + 0.15f, 0.82f, 0.64f, 0.40f)
        mesh.addEllipsoid(MatId.CANVAS_COLOR, crateX, deckY + 0.82f, crateZ, 0.46f, 0.24f, 0.36f, 0.98f, 0.48f, 0.10f, stacks = 2, slices = 6, hemiOnly = true)

        shadows.addQuad(cx, cz, hw + 1.1f, hd + 1.1f)
    }

    /** Elevated rustic wooden rabbit hutch with pitched shingled roof & cozy straw interior. */
    private fun buildWoodenRabbitHutch(
        cx: Float, cz: Float, rotY: Float, cold: Boolean,
        mesh: RabbitMeshBuilder, shadows: ShadowBuf
    ) {
        val c = cos(rotY); val s = sin(rotY)
        val y0 = terrainY(cx, cz)
        val w = 2.55f; val d = 1.45f
        val hw = w * 0.5f; val hd = d * 0.5f
        fun wx(lx: Float, lz: Float) = cx + lx * c - lz * s
        fun wz(lx: Float, lz: Float) = cz + lx * s + lz * c

        // 4 sturdy cedar legs
        for (lx in floatArrayOf(-hw + 0.18f, hw - 0.18f)) {
            for (lz in floatArrayOf(-hd + 0.18f, hd - 0.18f)) {
                val px = wx(lx, lz); val pz = wz(lx, lz)
                mesh.addCylinder(MatId.TIMBER_BARN, px, terrainY(px, pz) - 0.20f, pz, 0.09f, 0.09f, 1.10f, 5, 0.68f, 0.50f, 0.32f)
            }
        }
        val boxY = y0 + 0.82f
        // Main hutch box + warm golden straw bedding peek
        mesh.addRotBox(MatId.PASTURE_TIMBER, cx, boxY, cz, w, 1.15f, d, rotY, 0.84f, 0.66f, 0.44f)
        mesh.addRotBox(MatId.WHEAT_GOLD, wx(0f, hd * 0.36f), boxY + 0.12f, wz(0f, hd * 0.36f), w * 0.72f, 0.52f, 0.42f, rotY, 0.98f, 0.88f, 0.54f)
        // Little wooden bunny ramp leading gently down from the hutch to the grass!
        mesh.addBeam(MatId.PASTURE_TIMBER, wx(0f, hd * 0.45f), boxY + 0.08f, wz(0f, hd * 0.45f), wx(0f, hd + 1.15f), terrainY(wx(0f, hd + 1.15f), wz(0f, hd + 1.15f)) + 0.06f, wz(0f, hd + 1.15f), 0.52f, 0.80f, 0.62f, 0.40f)
        // Sloped rustic roof
        val rY0 = boxY + 1.12f; val rY1 = boxY + 1.62f
        mesh.addQuadRaw(
            MatId.ROOF_TERRACOTTA,
            wx(-hw - 0.28f, -hd - 0.25f), rY0, wz(-hw - 0.28f, -hd - 0.25f),
            wx(hw + 0.28f, -hd - 0.25f), rY0, wz(hw + 0.28f, -hd - 0.25f),
            wx(hw + 0.28f, hd + 0.25f), rY1, wz(hw + 0.28f, hd + 0.25f),
            wx(-hw - 0.28f, hd + 0.25f), rY1, wz(-hw - 0.28f, hd + 0.25f),
            if (cold) 0.58f else 0.74f, if (cold) 0.64f else 0.42f, if (cold) 0.70f else 0.28f,
            doubleSided = true
        )
        shadows.addQuad(cx, cz, hw + 0.45f, hd + 0.55f)
    }

    /** Wooden bunny feeding trough heaped with golden clover hay & bright orange carrot chunks. */
    private fun buildCarrotFeedingTrough(
        cx: Float, cz: Float, rotY: Float,
        mesh: RabbitMeshBuilder, shadows: ShadowBuf
    ) {
        val y0 = terrainY(cx, cz)
        mesh.addRotBox(MatId.PASTURE_TIMBER, cx, y0 - 0.08f, cz, 2.15f, 0.46f, 0.86f, rotY, 0.74f, 0.56f, 0.36f)
        mesh.addEllipsoid(MatId.WHEAT_GOLD, cx, y0 + 0.40f, cz, 0.92f, 0.22f, 0.32f, 0.96f, 0.86f, 0.52f, stacks = 2, slices = 6, hemiOnly = true)
        val c = cos(rotY); val s = sin(rotY)
        for (k in -1..1) {
            val ox = cx + c * (k * 0.46f)
            val oz = cz + s * (k * 0.46f)
            mesh.addEllipsoid(MatId.CANVAS_COLOR, ox, y0 + 0.52f, oz, 0.16f, 0.11f, 0.14f, 0.99f, 0.47f, 0.09f, stacks = 2, slices = 5)
        }
        shadows.addQuad(cx, cz, 1.30f, 0.68f)
    }

    /**
     * Crystal Woodland Bunny Drinking Spring ("토끼 샘물 웅덩이"):
     * Mossy river stones, soft sandy rim, reed tufts, and live animated freshwater triangles!
     */
    private fun buildBunnySpringPond(
        cx: Float, cz: Float, rad: Float, cold: Boolean, seed: Int,
        mesh: RabbitMeshBuilder, water: WaterBuf
    ) {
        val segs = 14
        // Calibrate water plane to lowest natural rim so water never floats on a slope
        var minRimY = Float.POSITIVE_INFINITY
        for (i in 0 until segs) {
            val a = TWO_PI * i / segs
            val rimY = terrainY(cx + cos(a) * rad, cz + sin(a) * rad)
            if (rimY < minRimY) minRimY = rimY
        }
        val waterY = max(terrainY(cx, cz), minRimY) + 0.26f

        // Shallow pebble basin bed skirt beneath water
        for (i in 0 until segs) {
            val a0 = TWO_PI * i / segs
            val a1 = TWO_PI * (i + 1) / segs
            val wobble0 = 1f + 0.11f * sin(a0 * 3f + seed * 0.1f)
            val wobble1 = 1f + 0.11f * sin(a1 * 3f + seed * 0.1f)
            val r0 = rad * wobble0; val r1 = rad * wobble1
            val x0 = cx + cos(a0) * r0; val z0 = cz + sin(a0) * r0
            val x1 = cx + cos(a1) * r1; val z1 = cz + sin(a1) * r1

            // Basin bed triangle (cool turquoise pebble floor)
            mesh.addTriRaw(
                MatId.DIRT_ROAD,
                cx, waterY - 0.30f, cz,
                x1, waterY - 0.16f, z1,
                x0, waterY - 0.16f, z0,
                0.56f, 0.66f, 0.64f
            )
            // Live animated freshwater triangle (negative U => OCEAN_FS inland water mode!)
            water.addTri(
                cx, waterY, cz, -0.50f, 0.50f,
                x0, waterY, z0, -(0.50f + cos(a0) * 0.45f), 0.50f + sin(a0) * 0.45f,
                x1, waterY, z1, -(0.50f + cos(a1) * 0.45f), 0.50f + sin(a1) * 0.45f
            )

            // Smooth river stones ringing the spring bank
            val stX = cx + cos(a0) * (r0 + 0.28f)
            val stZ = cz + sin(a0) * (r0 + 0.28f)
            val stY = max(waterY - 0.12f, terrainY(stX, stZ))
            val stScale = 0.55f + hash01(seed, i) * 0.55f
            mesh.addEllipsoid(
                MatId.STONE_LIGHT,
                stX, stY + 0.16f * stScale, stZ,
                0.78f * stScale, 0.42f * stScale, 0.64f * stScale,
                if (i % 3 == 0 && !cold) 0.52f else 0.72f,
                if (i % 3 == 0 && !cold) 0.64f else 0.71f,
                if (i % 3 == 0 && !cold) 0.46f else 0.68f,
                stacks = 3, slices = 6
            )

            // Lush waterside reed/clover tufts every 2nd stone
            if (i % 2 == 0) {
                val rdX = cx + cos(a0 + 0.18f) * (r0 + 0.75f)
                val rdZ = cz + sin(a0 + 0.18f) * (r0 + 0.75f)
                val rdY = terrainY(rdX, rdZ)
                for (b in 0 until 3) {
                    val ba = a0 + b * 2.1f
                    mesh.addTriRaw(
                        MatId.FOLIAGE,
                        rdX - sin(ba) * 0.10f, rdY, rdZ + cos(ba) * 0.10f,
                        rdX + sin(ba) * 0.10f, rdY, rdZ - cos(ba) * 0.10f,
                        rdX + cos(ba) * 0.28f, rdY + 1.15f + (b * 0.18f), rdZ + sin(ba) * 0.28f,
                        if (cold) 0.48f else 0.32f, if (cold) 0.64f else 0.64f, if (cold) 0.52f else 0.28f,
                        doubleSided = true
                    )
                }
            }
        }
    }

    /** Low split-rail wooden paddock fence arcs framing the Rabbit Region with wide open bunny passages. */
    private fun buildPerimeterPaddockFences(
        cx: Float, cz: Float, rad: Float, gateAng: Float,
        mesh: RabbitMeshBuilder
    ) {
        val postCount = 36
        for (i in 0 until postCount) {
            val a0 = gateAng + 0.20f + (i.toFloat() / postCount) * (TWO_PI - 0.40f)
            val a1 = gateAng + 0.20f + ((i + 1).toFloat() / postCount) * (TWO_PI - 0.40f)
            // Leave charming natural open bunny-hop passages around the perimeter!
            if (i % 9 == 4 || i % 9 == 5) continue
            val w0 = 1f + 0.06f * sin(a0 * 3f)
            val w1 = 1f + 0.06f * sin(a1 * 3f)
            val x0 = cx + cos(a0) * rad * w0; val z0 = cz + sin(a0) * rad * w0; val y0 = terrainY(x0, z0)
            val x1 = cx + cos(a1) * rad * w1; val z1 = cz + sin(a1) * rad * w1; val y1 = terrainY(x1, z1)

            mesh.addCylinder(MatId.PASTURE_TIMBER, x0, y0 - 0.25f, z0, 0.14f, 0.12f, 1.42f, 5, 0.80f, 0.64f, 0.44f)
            if (i < postCount - 1 && (i + 1) % 9 != 4) {
                mesh.addBeam(MatId.PASTURE_TIMBER, x0, y0 + 0.48f, z0, x1, y1 + 0.48f, z1, 0.13f, 0.82f, 0.66f, 0.46f)
                mesh.addBeam(MatId.PASTURE_TIMBER, x0, y0 + 0.96f, z0, x1, y1 + 0.96f, z1, 0.13f, 0.82f, 0.66f, 0.46f)
            }
        }
    }

    /** Pure lush 3-leaf emerald clover & soft meadow grass tufts (distinct from Flower Regions). */
    private fun addCloverAndWildflowerTuft(
        x: Float, y: Float, z: Float, idx: Int, cold: Boolean, seed: Int,
        mesh: RabbitMeshBuilder
    ) {
        val sc = 0.68f + hash01(seed, 1) * 0.56f
        val rot = hash01(seed, 2) * TWO_PI
        // 4 arching lush meadow grass blades
        for (b in 0 until 4) {
            val a = rot + b * (TWO_PI / 4f)
            val ca = cos(a); val sa = sin(a)
            val bladeH = (0.38f + (b % 2) * 0.14f) * sc
            mesh.addTriRaw(
                MatId.PASTURE_GRASS,
                x - sa * 0.16f * sc, y, z + ca * 0.16f * sc,
                x + sa * 0.16f * sc, y, z - ca * 0.16f * sc,
                x + ca * 0.34f * sc, y + bladeH, z + sa * 0.34f * sc,
                if (cold) 0.52f else 0.32f, if (cold) 0.68f else 0.72f, if (cold) 0.54f else 0.24f,
                doubleSided = true
            )
        }
        // 3-leaf emerald clover crown (distinct green rabbit forage, no colorful flower-bed blossoms)
        val gr = if (cold) 0.50f else (0.28f + (idx % 3) * 0.05f)
        val gg = if (cold) 0.70f else (0.68f + (idx % 2) * 0.08f)
        val gb = if (cold) 0.52f else 0.22f
        for (leaf in 0 until 3) {
            val la = rot + 0.4f + leaf * (TWO_PI / 3f)
            val lx = x + cos(la) * 0.18f * sc
            val lz = z + sin(la) * 0.18f * sc
            mesh.addEllipsoid(MatId.PASTURE_GRASS, lx, y + 0.24f * sc, lz, 0.16f * sc, 0.07f * sc, 0.16f * sc, gr, gg, gb, stacks = 2, slices = 5)
        }
    }

    /** Sunlit white-barked Birch / Apple tree (or snow-dusted Alpine Spruce on cold rabbit zones). */
    private fun buildPerimeterShadeTree(
        x: Float, z: Float, scale: Float, cold: Boolean, seed: Int,
        mesh: RabbitMeshBuilder, shadows: ShadowBuf
    ) {
        val y0 = terrainY(x, z)
        if (cold) {
            val h = 7.4f * scale
            mesh.addCylinder(MatId.TREE_BARK, x, y0 - 0.35f, z, 0.36f * scale, 0.16f * scale, h * 0.45f, 6, 0.44f, 0.34f, 0.24f)
            // Tiered snow-dusted spruce canopy
            for (tier in 0 until 3) {
                val ty = y0 + (2.1f + tier * 1.65f) * scale
                val tr = (2.65f - tier * 0.58f) * scale
                mesh.addCylinder(MatId.FOLIAGE, x, ty, z, tr, 0.18f * scale, 2.35f * scale, 7, 0.52f + tier * 0.12f, 0.68f + tier * 0.08f, 0.66f + tier * 0.10f)
            }
            shadows.addQuad(x, z, 2.8f * scale, 2.8f * scale)
        } else {
            val trunkH = 3.6f * scale
            // Pale silvery-white birch / orchard trunk
            mesh.addCylinder(MatId.STONE_LIGHT, x, y0 - 0.35f, z, 0.34f * scale, 0.22f * scale, trunkH + 0.35f, 6, 0.88f, 0.85f, 0.80f)
            // Multi-lobe sunlit emerald & blossom-flecked crown
            val crownY = y0 + trunkH + 1.45f * scale
            mesh.addEllipsoid(MatId.TREE_LEAVES, x, crownY, z, 2.65f * scale, 2.15f * scale, 2.65f * scale, 0.34f, 0.72f, 0.28f, stacks = 4, slices = 8)
            for (lobe in 0 until 3) {
                val la = lobe * (TWO_PI / 3f) + hash01(seed, lobe) * 0.6f
                val lx = x + cos(la) * 1.45f * scale
                val lz = z + sin(la) * 1.45f * scale
                mesh.addEllipsoid(
                    MatId.TREE_LEAVES,
                    lx, crownY - 0.35f * scale + (lobe % 2) * 0.55f * scale, lz,
                    1.85f * scale, 1.55f * scale, 1.85f * scale,
                    0.38f + lobe * 0.03f, 0.76f, 0.30f,
                    stacks = 3, slices = 7
                )
            }
            shadows.addQuad(x, z, 3.1f * scale, 3.1f * scale)
        }
    }
}
