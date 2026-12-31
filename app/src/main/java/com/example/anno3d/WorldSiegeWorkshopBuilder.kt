package com.example.anno3d

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class WorldSiegeWorkshopData(
    val matChunks: List<WorldMatChunk>,
    val shadowVerts: FloatArray,
    val waterVerts: FloatArray
)

/**
 * Ultra-Precision Anno 1800 / Renaissance Master Siege Workshop ("아노 공성제작소")
 * Sited in the NW Military Industrial Quarter at (SIEGE_WORKSHOP_X = -98, SIEGE_WORKSHOP_Z = -82),
 * strictly outside the locked ±72 x ±62 village, connected to the West Highway via the West Military Boulevard.
 *
 * Architectural & Siege Engineering Features:
 * - Grand 2-Story Timber & Brick Siege Assembly Hall with wide open heavy-wagon double bay doors,
 *   steep slate gable roof, copper foundry ventilator cupola, twin furnace chimneys & projecting overhead
 *   A-frame timber crane hoisting a spoked iron-rimmed siege wheel
 * - East Iron Foundry & Cannon-Casting Forge with glowing molten brick furnace, towering brick chimney,
 *   leather bellows, steel anvil on banded oak block, live animated water quenching stone trough (waterVerts),
 *   cannonball pyramids & 2 gleaming Cast-Bronze Siege Cannons on wheeled oak gun-carriages
 * - West Heavy Battering Ram ("공성추") with pitched shingled protective penthouse roof, 4 spoked iron-rimmed
 *   wheels & massive iron-capped oak ram log suspended on 4 diagonal forged chains, plus Carpenter Timber Yard
 * - South-West Towering 3-Tier Mobile Siege Tower / Belfry ("공성탑") with heavy X-bracing, ladders,
 *   raised front assault drawbridge on pulley chains & builder scaffolding
 * - Central Wheeled Torsion Ballista / Scorpion ("발리스타") armed with a giant iron bolt, Master Architect's
 *   drafting blueprint workbench & carved limestone boulder ammo pyramids
 * - East Firing Test Range with a crenelated Fortified Stone Target Wall (dual impact bullseyes) bombarded
 *   live in real time by 2 animated 60fps Counterweight Trebuchets ("투석기") & 10 realistic Siege Engineers!
 */
object WorldSiegeWorkshopBuilder {

    private const val VERTEX_FLOATS = 11
    private const val TWO_PI = (PI * 2.0).toFloat()
    private const val MAX_VERTS_PER_CHUNK = 24000

    private fun lin(c: Float): Float = c.coerceIn(0f, 1f).pow(2.2f)

    internal fun renderedTerrainY(px: Float, pz: Float): Float =
        WorldMilitaryBarracksBuilder.renderedTerrainY(px, pz)

    private class SiegeMeshBuilder(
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
                buckets.remove(b)
                b = Bucket(mat, custom)
                buckets.add(b)
            }
            return b
        }

        private fun toChunk(b: Bucket): WorldMatChunk {
            val cx = (b.minX + b.maxX) * 0.5f
            val cy = (b.minY + b.maxY) * 0.5f
            val cz = (b.minZ + b.maxZ) * 0.5f
            val dx = b.maxX - cx; val dy = b.maxY - cy; val dz = b.maxZ - cz
            val r = max(4f, sqrt(dx * dx + dy * dy + dz * dz))
            return WorldMatChunk(
                mat = b.mat,
                verts = b.verts.copyOf(b.vertCount * VERTEX_FLOATS),
                indices = b.indices.copyOf(b.idxCount),
                cx = cx, cy = cy, cz = cz, radius = r,
                customMat = b.custom
            )
        }

        fun build(): WorldSiegeWorkshopData {
            for (b in buckets) {
                if (b.idxCount > 0) finishedChunks.add(toChunk(b))
            }
            return WorldSiegeWorkshopData(
                matChunks = finishedChunks,
                shadowVerts = shadowArr.copyOf(shadowSize),
                waterVerts = waterArr.copyOf(waterSize)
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
            custom: CustomWorldMat = CustomWorldMat.NONE
        ) {
            val ex1 = x1 - x0; val ey1 = y1 - y0; val ez1 = z1 - z0
            val ex2 = x2 - x0; val ey2 = y2 - y0; val ez2 = z2 - z0
            var nx = ey1 * ez2 - ez1 * ey2
            var ny = ez1 * ex2 - ex1 * ez2
            var nz = ex1 * ey2 - ey1 * ex2
            val nl = sqrt(nx * nx + ny * ny + nz * nz)
            if (nl < 1e-6f) return
            nx /= nl; ny /= nl; nz /= nl
            val cr = lin(r); val cg = lin(g); val cb = lin(b)
            val bk = bucket(mat, custom, 4)
            val i0 = bk.pushVert(ox + x0, y0, oz + z0, nx, ny, nz, u0, v0, cr, cg, cb)
            val i1 = bk.pushVert(ox + x1, y1, oz + z1, nx, ny, nz, u1, v0, cr, cg, cb)
            val i2 = bk.pushVert(ox + x2, y2, oz + z2, nx, ny, nz, u1, v1, cr, cg, cb)
            val i3 = bk.pushVert(ox + x3, y3, oz + z3, nx, ny, nz, u0, v1, cr, cg, cb)
            bk.pushTri(i0, i1, i2)
            bk.pushTri(i0, i2, i3)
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
            val ex1 = x1 - x0; val ey1 = y1 - y0; val ez1 = z1 - z0
            val ex2 = x2 - x0; val ey2 = y2 - y0; val ez2 = z2 - z0
            var nx = ey1 * ez2 - ez1 * ey2
            var ny = ez1 * ex2 - ex1 * ez2
            var nz = ex1 * ey2 - ey1 * ex2
            val nl = sqrt(nx * nx + ny * ny + nz * nz)
            if (nl < 1e-6f) return
            nx /= nl; ny /= nl; nz /= nl
            val cr = lin(r); val cg = lin(g); val cb = lin(b)
            val bk = bucket(mat, custom, 3)
            val i0 = bk.pushVert(ox + x0, y0, oz + z0, nx, ny, nz, u0, v0, cr, cg, cb)
            val i1 = bk.pushVert(ox + x1, y1, oz + z1, nx, ny, nz, u1, v1, cr, cg, cb)
            val i2 = bk.pushVert(ox + x2, y2, oz + z2, nx, ny, nz, u2, v2, cr, cg, cb)
            bk.pushTri(i0, i1, i2)
        }

        fun addBox(
            mat: MatId,
            cx: Float, y0: Float, cz: Float,
            w: Float, h: Float, d: Float,
            r: Float = 1f, g: Float = 1f, b: Float = 1f,
            uvScale: Float = 0.45f,
            custom: CustomWorldMat = CustomWorldMat.NONE,
            yaw: Float = 0f,
            pitch: Float = 0f
        ) {
            val hw = w * 0.5f; val hd = d * 0.5f
            val y1 = y0 + h
            val cy = y0 + h * 0.5f
            val cY = cos(yaw); val sY = sin(yaw)
            val cP = cos(pitch); val sP = sin(pitch)

            fun tx(lx: Float, ly: Float, lz: Float): FloatArray {
                var ry = ly - cy; var rz = lz
                if (pitch != 0f) {
                    val ny = ry * cP - rz * sP
                    val nz = ry * sP + rz * cP
                    ry = ny; rz = nz
                }
                val fx = lx * cY + rz * sY
                val fz = -lx * sY + rz * cY
                return floatArrayOf(cx + fx, cy + ry, cz + fz)
            }

            fun face(
                p0: FloatArray, p1: FloatArray, p2: FloatArray, p3: FloatArray,
                uMax: Float, vMax: Float, shade: Float
            ) {
                addQuad(
                    mat,
                    p0[0], p0[1], p0[2],
                    p1[0], p1[1], p1[2],
                    p2[0], p2[1], p2[2],
                    p3[0], p3[1], p3[2],
                    0f, 0f, uMax, vMax,
                    r * shade, g * shade, b * shade, custom
                )
            }

            val a = tx(-hw, y0, hd); val bP = tx(hw, y0, hd); val c = tx(hw, y1, hd); val dP = tx(-hw, y1, hd)
            val e = tx(hw, y0, -hd); val f = tx(-hw, y0, -hd); val gP = tx(-hw, y1, -hd); val hP = tx(hw, y1, -hd)

            face(a, bP, c, dP, w * uvScale, h * uvScale, 1.00f)      // +Z
            face(e, f, gP, hP, w * uvScale, h * uvScale, 0.90f)      // -Z
            face(bP, e, hP, c, d * uvScale, h * uvScale, 0.96f)      // +X
            face(f, a, dP, gP, d * uvScale, h * uvScale, 0.92f)      // -X
            face(dP, c, hP, gP, w * uvScale, d * uvScale, 1.03f)     // +Y
            face(f, e, bP, a, w * uvScale, d * uvScale, 0.72f)       // -Y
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
            if (kotlin.math.abs(fy) > 0.92f) { ux = 1f; uy = 0f; uz = 0f }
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
                    addTri(
                        mat, x1, y1, z1,
                        x1 + nx0 * rad1, y1 + ny0 * rad1, z1 + nz0 * rad1,
                        x1 + nx1 * rad1, y1 + ny1 * rad1, z1 + nz1 * rad1,
                        0.5f, 0.5f, 1f, 0.5f, 0.5f, 1f,
                        r * 1.04f, g * 1.04f, b * 1.04f, custom
                    )
                    addTri(
                        mat, x0, y0, z0,
                        x0 + nx1 * rad0, y0 + ny1 * rad0, z0 + nz1 * rad0,
                        x0 + nx0 * rad0, y0 + ny0 * rad0, z0 + nz0 * rad0,
                        0.5f, 0.5f, 1f, 0.5f, 0.5f, 1f,
                        r * 0.85f, g * 0.85f, b * 0.85f, custom
                    )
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

        /** Heavy spoked iron-rimmed medieval siege wheel lying in the plane perpendicular to axis (axisX=true -> wheel axle along Z, face in XY). */
        fun addSiegeWheel(
            cx: Float, cy: Float, cz: Float,
            radius: Float, thickness: Float,
            axleAlongZ: Boolean = true,
            spokes: Int = 8
        ) {
            val rimSegs = 12
            val rimThick = radius * 0.17f
            val innerR = radius - rimThick
            val ht = thickness * 0.5f
            for (i in 0 until rimSegs) {
                val a0 = i.toFloat() / rimSegs * TWO_PI
                val a1 = (i + 1).toFloat() / rimSegs * TWO_PI
                val c0 = cos(a0); val s0 = sin(a0)
                val c1 = cos(a1); val s1 = sin(a1)
                if (axleAlongZ) {
                    // Outer dark iron tire band
                    addQuad(
                        MatId.CANVAS_COLOR,
                        cx + c0 * radius, cy + s0 * radius, cz - ht,
                        cx + c1 * radius, cy + s1 * radius, cz - ht,
                        cx + c1 * radius, cy + s1 * radius, cz + ht,
                        cx + c0 * radius, cy + s0 * radius, cz + ht,
                        0f, 0f, 1f, 1f, 0.24f, 0.25f, 0.27f
                    )
                    // Wooden felloe sides (+Z and -Z)
                    addQuad(
                        MatId.TIMBER_DARK,
                        cx + c0 * innerR, cy + s0 * innerR, cz + ht,
                        cx + c1 * innerR, cy + s1 * innerR, cz + ht,
                        cx + c1 * radius, cy + s1 * radius, cz + ht,
                        cx + c0 * radius, cy + s0 * radius, cz + ht,
                        0f, 0f, 1f, 1f, 0.92f, 0.88f, 0.84f
                    )
                    addQuad(
                        MatId.TIMBER_DARK,
                        cx + c1 * innerR, cy + s1 * innerR, cz - ht,
                        cx + c0 * innerR, cy + s0 * innerR, cz - ht,
                        cx + c0 * radius, cy + s0 * radius, cz - ht,
                        cx + c1 * radius, cy + s1 * radius, cz - ht,
                        0f, 0f, 1f, 1f, 0.84f, 0.80f, 0.76f
                    )
                } else {
                    // Axle along X (wheel faces YZ plane)
                    addQuad(
                        MatId.CANVAS_COLOR,
                        cx - ht, cy + s0 * radius, cz + c0 * radius,
                        cx - ht, cy + s1 * radius, cz + c1 * radius,
                        cx + ht, cy + s1 * radius, cz + c1 * radius,
                        cx + ht, cy + s0 * radius, cz + c0 * radius,
                        0f, 0f, 1f, 1f, 0.24f, 0.25f, 0.27f
                    )
                    addQuad(
                        MatId.TIMBER_DARK,
                        cx + ht, cy + s0 * innerR, cz + c0 * innerR,
                        cx + ht, cy + s1 * innerR, cz + c1 * innerR,
                        cx + ht, cy + s1 * radius, cz + c1 * radius,
                        cx + ht, cy + s0 * radius, cz + c0 * radius,
                        0f, 0f, 1f, 1f, 0.92f, 0.88f, 0.84f
                    )
                    addQuad(
                        MatId.TIMBER_DARK,
                        cx - ht, cy + s1 * innerR, cz + c1 * innerR,
                        cx - ht, cy + s0 * innerR, cz + c0 * innerR,
                        cx - ht, cy + s0 * radius, cz + c0 * radius,
                        cx - ht, cy + s1 * radius, cz + c1 * radius,
                        0f, 0f, 1f, 1f, 0.84f, 0.80f, 0.76f
                    )
                }
            }
            // Hub & heavy wooden spokes
            if (axleAlongZ) {
                addBeam(MatId.CANVAS_COLOR, cx, cy, cz - ht * 1.45f, cx, cy, cz + ht * 1.45f, radius * 0.21f, radius * 0.21f, 8, 0.30f, 0.30f, 0.33f, capEnds = true)
                for (s in 0 until spokes) {
                    val ang = s.toFloat() / spokes * TWO_PI
                    addBeam(MatId.TIMBER_BARN, cx, cy, cz, cx + cos(ang) * innerR, cy + sin(ang) * innerR, cz, radius * 0.065f, radius * 0.055f, 5, 0.96f, 0.90f, 0.82f)
                }
            } else {
                addBeam(MatId.CANVAS_COLOR, cx - ht * 1.45f, cy, cz, cx + ht * 1.45f, cy, cz, radius * 0.21f, radius * 0.21f, 8, 0.30f, 0.30f, 0.33f, capEnds = true)
                for (s in 0 until spokes) {
                    val ang = s.toFloat() / spokes * TWO_PI
                    addBeam(MatId.TIMBER_BARN, cx, cy, cz, cx, cy + sin(ang) * innerR, cz + cos(ang) * innerR, radius * 0.065f, radius * 0.055f, 5, 0.96f, 0.90f, 0.82f)
                }
            }
        }

        fun addGableRoof(
            mat: MatId,
            cx: Float, yEave: Float, cz: Float,
            w: Float, d: Float, ridgeH: Float,
            overhang: Float = 0.55f,
            ridgeAlongX: Boolean = true,
            r: Float = 1f, g: Float = 1f, b: Float = 1f,
            gableWallMat: MatId = MatId.WALL_CREAM
        ) {
            val hw = w * 0.5f + overhang
            val hd = d * 0.5f + overhang
            val yTop = yEave + ridgeH
            if (ridgeAlongX) {
                // South slope (+Z)
                addQuad(mat, cx - hw, yEave, cz + hd, cx + hw, yEave, cz + hd, cx + hw, yTop, cz, cx - hw, yTop, cz, 0f, 0f, w * 0.42f, ridgeH * 0.65f, r, g, b)
                // North slope (-Z)
                addQuad(mat, cx + hw, yEave, cz - hd, cx - hw, yEave, cz - hd, cx - hw, yTop, cz, cx + hw, yTop, cz, 0f, 0f, w * 0.42f, ridgeH * 0.65f, r * 0.90f, g * 0.90f, b * 0.92f)
                // Gable end triangles (flush with walls)
                val gw = w * 0.5f; val gd = d * 0.5f
                addTri(gableWallMat, cx + gw, yEave, cz + gd, cx + gw, yEave, cz - gd, cx + gw, yTop, cz, 0f, 0f, 2f, 0f, 1f, 1.4f, 0.96f, 0.94f, 0.90f)
                addTri(gableWallMat, cx - gw, yEave, cz - gd, cx - gw, yEave, cz + gd, cx - gw, yTop, cz, 0f, 0f, 2f, 0f, 1f, 1.4f, 0.92f, 0.90f, 0.86f)
                // Ridge cap beam
                addBox(MatId.TIMBER_DARK, cx, yTop - 0.08f, cz, hw * 2.02f, 0.24f, 0.24f, 0.85f, 0.82f, 0.78f)
            } else {
                addQuad(mat, cx + hw, yEave, cz + hd, cx + hw, yEave, cz - hd, cx, yTop, cz - hd, cx, yTop, cz + hd, 0f, 0f, d * 0.42f, ridgeH * 0.65f, r, g, b)
                addQuad(mat, cx - hw, yEave, cz - hd, cx - hw, yEave, cz + hd, cx, yTop, cz + hd, cx, yTop, cz - hd, 0f, 0f, d * 0.42f, ridgeH * 0.65f, r * 0.90f, g * 0.90f, b * 0.92f)
                val gw = w * 0.5f; val gd = d * 0.5f
                addTri(gableWallMat, cx - gw, yEave, cz + gd, cx + gw, yEave, cz + gd, cx, yTop, cz + gd, 0f, 0f, 2f, 0f, 1f, 1.4f, 0.96f, 0.94f, 0.90f)
                addTri(gableWallMat, cx + gw, yEave, cz - gd, cx - gw, yEave, cz - gd, cx, yTop, cz - gd, 0f, 0f, 2f, 0f, 1f, 1.4f, 0.92f, 0.90f, 0.86f)
                addBox(MatId.TIMBER_DARK, cx, yTop - 0.08f, cz, 0.24f, 0.24f, hd * 2.02f, 0.85f, 0.82f, 0.78f)
            }
        }

        fun addTerrainPatch(
            mat: MatId, custom: CustomWorldMat,
            x0: Float, z0: Float, x1: Float, z1: Float,
            nx: Int, nz: Int, yLift: Float,
            uvScale: Float = 0.22f,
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
                waterArr[waterSize++] = ox + px
                waterArr[waterSize++] = wy
                waterArr[waterSize++] = oz + pz
                waterArr[waterSize++] = -0.36f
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

        fun addPerimeterOak(lx: Float, lz: Float, scale: Float) {
            val baseY = gy(lx, lz) - 0.08f
            addCylinder(MatId.TREE_BARK, lx, baseY, lz, 0.34f * scale, 0.20f * scale, 3.4f * scale, 7, 0.92f, 0.88f, 0.84f)
            val lobes = arrayOf(
                floatArrayOf(0f, 4.3f, 0f, 1.95f, 1.55f, 1.90f),
                floatArrayOf(1.1f, 3.8f, 0.6f, 1.45f, 1.25f, 1.40f),
                floatArrayOf(-1.1f, 3.9f, -0.5f, 1.50f, 1.25f, 1.45f),
                floatArrayOf(0.2f, 3.7f, -1.1f, 1.40f, 1.15f, 1.35f),
                floatArrayOf(-0.4f, 5.1f, 0.2f, 1.35f, 1.10f, 1.30f)
            )
            for (l in lobes) {
                addSphere(MatId.TREE_LEAVES, lx + l[0] * scale, baseY + l[1] * scale, lz + l[2] * scale, l[3] * scale, l[4] * scale, l[5] * scale, 4, 7, 0.42f, 0.62f, 0.26f)
            }
            addShadowBlob(lx + 0.6f, lz + 0.5f, 2.5f * scale, 2.3f * scale)
        }
    }

    fun buildSiegeWorkshop(): WorldSiegeWorkshopData {
        val m = SiegeMeshBuilder(WorldGeography.SIEGE_WORKSHOP_X, WorldGeography.SIEGE_WORKSHOP_Z)

        // =========================================================================
        // 1. HEAVY-DUTY GRAVEL ASSEMBLY YARD & STONE WAGON TRACKS
        // =========================================================================
        m.addTerrainPatch(MatId.DIRT_ROAD, CustomWorldMat.STABLE_SAND, -20.5f, -16.5f, 20.5f, 16.5f, 12, 10, 0.045f, 0.16f, 0.90f, 0.84f, 0.75f)
        // Dressed cobblestone heavy-wagon approach lane from South Gate -> Assembly Hall & Foundry
        m.addTerrainPatch(MatId.STONE_LIGHT, CustomWorldMat.NONE, -4.0f, 3.0f, 4.0f, 16.6f, 3, 5, 0.068f, 0.34f, 0.88f, 0.86f, 0.82f)
        m.addTerrainPatch(MatId.STONE_LIGHT, CustomWorldMat.NONE, -13.5f, -6.2f, 12.5f, 3.4f, 8, 3, 0.066f, 0.34f, 0.86f, 0.84f, 0.80f)
        // Compacted stone firing apron beneath the two live Counterweight Trebuchets
        m.addTerrainPatch(MatId.STONE_LIGHT, CustomWorldMat.NONE, 2.2f, -1.0f, 7.6f, 11.4f, 3, 5, 0.072f, 0.38f, 0.82f, 0.80f, 0.77f)

        // =========================================================================
        // 2. FORTIFIED COURTYARD PERIMETER WALL & GRAND SOUTH HEAVY-WAGON GATE
        // =========================================================================
        fun addStoneWallRun(x0: Float, z0: Float, x1: Float, z1: Float, segs: Int) {
            val dx = (x1 - x0) / segs; val dz = (z1 - z0) / segs
            val alongX = kotlin.math.abs(x1 - x0) >= kotlin.math.abs(z1 - z0)
            for (i in 0 until segs) {
                val mx = x0 + (i + 0.5f) * dx
                val mz = z0 + (i + 0.5f) * dz
                val by = m.gy(mx, mz) - 0.10f
                val w = if (alongX) kotlin.math.abs(dx) + 0.06f else 0.72f
                val d = if (alongX) 0.72f else kotlin.math.abs(dz) + 0.06f
                m.addBox(MatId.STONE_LIGHT, mx, by, mz, w, 1.35f, d, 0.88f, 0.85f, 0.80f, 0.52f)
                m.addBox(MatId.TIMBER_DARK, mx, by + 1.35f, mz, w + 0.08f, 0.22f, d + 0.08f, 0.82f, 0.76f, 0.68f)
            }
        }
        // North, West, East, and split South walls (leaving 8.8m wide heavy-wagon South Gate)
        addStoneWallRun(-20.4f, -16.4f, 20.4f, -16.4f, 10)
        addStoneWallRun(-20.4f, -16.4f, -20.4f, 16.4f, 8)
        addStoneWallRun(20.4f, -16.4f, 20.4f, 16.4f, 8)
        addStoneWallRun(-20.4f, 16.4f, -4.6f, 16.4f, 4)
        addStoneWallRun(4.6f, 16.4f, 20.4f, 16.4f, 4)
        // Corner stone bastion piers with iron braziers
        for (cx in floatArrayOf(-20.4f, 20.4f)) {
            for (cz in floatArrayOf(-16.4f, 16.4f)) {
                val by = m.gy(cx, cz) - 0.10f
                m.addBox(MatId.STONE_LIGHT, cx, by, cz, 1.35f, 2.25f, 1.35f, 0.90f, 0.88f, 0.84f, 0.50f, CustomWorldMat.PALACE_LIMESTONE)
                m.addBox(MatId.CANVAS_COLOR, cx, by + 2.25f, cz, 0.62f, 0.34f, 0.62f, 0.24f, 0.24f, 0.27f)
                m.addSphere(MatId.CANVAS_COLOR, cx, by + 2.66f, cz, 0.28f, 0.24f, 0.28f, 3, 6, 1.0f, 0.54f, 0.14f)
            }
        }
        // Grand Heavy-Wagon South Gate Gantry Arch + Gilded Cogwheel Guild Emblem + Heraldic Banners!
        val gateY = max(m.gy(-4.6f, 16.4f), m.gy(4.6f, 16.4f)) - 0.10f
        for (sx in floatArrayOf(-4.6f, 4.6f)) {
            m.addBox(MatId.STONE_LIGHT, sx, gateY, 16.4f, 1.55f, 4.10f, 1.55f, 0.92f, 0.90f, 0.86f, 0.50f, CustomWorldMat.PALACE_LIMESTONE)
            m.addBox(MatId.ROOF_SLATE, sx, gateY + 4.10f, 16.4f, 1.80f, 0.42f, 1.80f, 0.86f, 0.88f, 0.92f)
            // Tall flagpoles with Amber-Gold & Charcoal Siege Guild Banners
            m.addCylinder(MatId.TIMBER_DARK, sx, gateY + 4.4f, 16.4f, 0.08f, 0.06f, 2.8f, 6)
            m.addQuad(MatId.CANVAS_COLOR, sx, gateY + 6.9f, 16.4f, sx + 1.35f * (if (sx < 0) -1f else 1f), gateY + 6.6f, 16.4f, sx + 1.35f * (if (sx < 0) -1f else 1f), gateY + 5.7f, 16.4f, sx, gateY + 5.9f, 16.4f, 0f, 0f, 1f, 1f, 0.86f, 0.48f, 0.12f)
            m.addQuad(MatId.CANVAS_COLOR, sx + 1.35f * (if (sx < 0) -1f else 1f), gateY + 6.6f, 16.4f, sx, gateY + 6.9f, 16.4f, sx, gateY + 5.9f, 16.4f, sx + 1.35f * (if (sx < 0) -1f else 1f), gateY + 5.7f, 16.4f, 0f, 0f, 1f, 1f, 0.78f, 0.42f, 0.10f)
        }
        // Heavy oak double lintel beam spanning the gate + gilded gear crest
        m.addBox(MatId.TIMBER_DARK, 0f, gateY + 3.85f, 16.4f, 10.6f, 0.65f, 0.90f, 0.86f, 0.78f, 0.70f)
        m.addBox(MatId.ROOF_TERRACOTTA, 0f, gateY + 4.50f, 16.4f, 11.2f, 0.48f, 1.45f, 0.92f, 0.82f, 0.76f)
        m.addCylinder(MatId.CANVAS_COLOR, 0f, gateY + 4.05f, 16.95f, 0.68f, 0.68f, 0.14f, 10, 0.96f, 0.78f, 0.24f, CustomWorldMat.PALACE_GOLD)
        m.addShadowBlob(0f, 16.8f, 6.2f, 2.2f)

        // =========================================================================
        // 3. NORTH-WEST HERO BUILDING: GRAND 2-STORY SIEGE ASSEMBLY & DRAFTING HALL
        // =========================================================================
        val hallX = -10.0f; val hallZ = -10.5f; val hallW = 15.6f; val hallD = 8.4f
        val hallY = m.gy(hallX, hallZ) - 0.14f
        // Dressed stone plinth & heavy masonry foundation
        m.addBox(MatId.STONE_LIGHT, hallX, hallY, hallZ, hallW + 0.5f, 0.95f, hallD + 0.5f, 0.86f, 0.84f, 0.80f, 0.48f, CustomWorldMat.PALACE_LIMESTONE)
        // Ground-floor red-brick walls (split in front for the wide open 4.8m heavy-wagon bay!)
        val gfY = hallY + 0.95f; val gfH = 3.85f
        m.addBox(MatId.WALL_BRICK, hallX, gfY, hallZ - hallD * 0.5f + 0.35f, hallW, gfH, 0.70f, 0.92f, 0.86f, 0.82f) // Back north wall
        m.addBox(MatId.WALL_BRICK, hallX - hallW * 0.5f + 0.35f, gfY, hallZ, 0.70f, gfH, hallD, 0.90f, 0.84f, 0.80f) // West wall
        m.addBox(MatId.WALL_BRICK, hallX + hallW * 0.5f - 0.35f, gfY, hallZ, 0.70f, gfH, hallD, 0.94f, 0.88f, 0.84f) // East wall
        // Front south flanking walls around wide assembly bay (bay open from lx = -12.6 to -7.4)
        m.addBox(MatId.WALL_BRICK, hallX - 5.2f, gfY, hallZ + hallD * 0.5f - 0.35f, 5.2f, gfH, 0.70f, 0.94f, 0.88f, 0.84f)
        m.addBox(MatId.WALL_BRICK, hallX + 5.2f, gfY, hallZ + hallD * 0.5f - 0.35f, 5.2f, gfH, 0.70f, 0.94f, 0.88f, 0.84f)
        // Dark interior workshop floor & glowing warm interior drafting bay depth
        m.addBox(MatId.TIMBER_DARK, hallX, gfY, hallZ + 0.2f, 5.4f, 0.14f, hallD - 1.2f, 0.62f, 0.56f, 0.48f)
        m.addBox(MatId.WALL_WARM, hallX, gfY + 0.15f, hallZ - 2.6f, 5.2f, 3.55f, 0.40f, 0.54f, 0.42f, 0.28f)
        // Hanging warm forge lantern inside the wide workshop bay
        m.addBeam(MatId.CANVAS_COLOR, hallX, gfY + 3.7f, hallZ + 1.8f, hallX, gfY + 2.85f, hallZ + 1.8f, 0.04f, 0.04f, 5, 0.24f, 0.24f, 0.26f)
        m.addSphere(MatId.CANVAS_COLOR, hallX, gfY + 2.70f, hallZ + 1.8f, 0.24f, 0.28f, 0.24f, 4, 6, 1.0f, 0.74f, 0.28f)
        // Heavy oak lintel beam & swung-open iron-strapped double workshop bay doors!
        m.addBox(MatId.TIMBER_DARK, hallX, gfY + gfH - 0.45f, hallZ + hallD * 0.5f - 0.1f, 6.2f, 0.55f, 0.85f, 0.82f, 0.74f, 0.64f)
        for (sd in floatArrayOf(-1f, 1f)) {
            val dx = hallX + sd * 3.55f; val dz = hallZ + hallD * 0.5f + 0.95f
            m.addBox(MatId.TIMBER_BARN, dx, gfY, dz, 0.22f, 3.45f, 2.25f, 0.86f, 0.76f, 0.64f, yaw = sd * 0.34f)
            // Forged iron strap hinges on open doors
            for (hy in floatArrayOf(0.8f, 2.6f)) {
                m.addBox(MatId.CANVAS_COLOR, dx, gfY + hy, dz, 0.28f, 0.18f, 2.0f, 0.25f, 0.26f, 0.28f, yaw = sd * 0.34f)
            }
        }
        // Arched industrial iron-mullioned ground windows on flanking brick facade
        for (wx in floatArrayOf(hallX - 5.4f, hallX + 5.4f)) {
            m.addBox(MatId.STONE_LIGHT, wx, gfY + 1.15f, hallZ + hallD * 0.5f + 0.04f, 2.0f, 0.22f, 0.26f, 0.92f, 0.90f, 0.86f)
            m.addBox(MatId.CANVAS_COLOR, wx, gfY + 1.35f, hallZ + hallD * 0.5f + 0.02f, 1.65f, 1.85f, 0.14f, 0.92f, 0.64f, 0.26f) // Warm lit workshop glass
            m.addBox(MatId.TIMBER_DARK, wx, gfY + 2.22f, hallZ + hallD * 0.5f + 0.08f, 1.72f, 0.12f, 0.12f)
            m.addBox(MatId.TIMBER_DARK, wx, gfY + 1.35f, hallZ + hallD * 0.5f + 0.08f, 0.12f, 1.88f, 0.12f)
        }

        // Upper 2nd-Story Half-Timbered Drafting Loft (slightly cantilevered Anno-style!)
        val sfY = gfY + gfH; val sfH = 2.65f
        m.addBox(MatId.TIMBER_DARK, hallX, sfY - 0.12f, hallZ, hallW + 0.85f, 0.32f, hallD + 0.85f, 0.80f, 0.72f, 0.62f)
        m.addBox(MatId.WALL_CREAM, hallX, sfY + 0.18f, hallZ, hallW + 0.50f, sfH, hallD + 0.50f, 0.96f, 0.93f, 0.86f)
        // Exposed dark-oak timber framing posts & diagonal braces across the upper story
        val fzFront = hallZ + hallD * 0.5f + 0.27f
        for (i in 0..6) {
            val px = hallX - hallW * 0.5f - 0.20f + (hallW + 0.40f) * (i / 6f)
            m.addBox(MatId.TIMBER_DARK, px, sfY + 0.18f, fzFront, 0.24f, sfH, 0.16f)
            m.addBox(MatId.TIMBER_DARK, px, sfY + 0.18f, hallZ - hallD * 0.5f - 0.27f, 0.24f, sfH, 0.16f)
        }
        m.addBox(MatId.TIMBER_DARK, hallX, sfY + 1.42f, fzFront, hallW + 0.56f, 0.20f, 0.16f)
        m.addBox(MatId.TIMBER_DARK, hallX, sfY + sfH, fzFront, hallW + 0.60f, 0.22f, 0.18f)
        // Upper drafting loft glowing windows
        for (wx in floatArrayOf(hallX - 5.2f, hallX - 2.6f, hallX + 2.6f, hallX + 5.2f)) {
            m.addBox(MatId.CANVAS_COLOR, wx, sfY + 0.82f, fzFront + 0.04f, 1.35f, 1.30f, 0.12f, 0.96f, 0.78f, 0.42f)
            m.addBox(MatId.TIMBER_DARK, wx, sfY + 1.44f, fzFront + 0.08f, 1.42f, 0.10f, 0.10f)
            m.addBox(MatId.TIMBER_DARK, wx, sfY + 0.82f, fzFront + 0.08f, 0.10f, 1.35f, 0.10f)
        }

        // Steep Industrial Slate Roof + Copper Forge Ventilator Cupola + Twin Brick Chimneys
        val roofY = sfY + sfH + 0.15f
        m.addGableRoof(MatId.ROOF_SLATE, hallX, roofY, hallZ, hallW + 0.55f, hallD + 0.55f, 3.65f, 0.70f, ridgeAlongX = true, 0.88f, 0.90f, 0.95f)
        // Central Louvered Copper Ventilator Cupola on the ridge
        val cupY = roofY + 3.35f
        m.addBox(MatId.TIMBER_DARK, hallX, cupY, hallZ, 2.35f, 1.45f, 2.35f, 0.84f, 0.78f, 0.72f)
        m.addBox(MatId.CANVAS_COLOR, hallX, cupY + 0.28f, hallZ, 2.42f, 0.85f, 2.42f, 0.24f, 0.24f, 0.26f) // Dark louver slats
        m.addCylinder(MatId.ROOF_COPPER, hallX, cupY + 1.45f, hallZ, 1.55f, 0.22f, 1.55f, 8, 0.82f, 0.96f, 0.88f)
        m.addCylinder(MatId.CANVAS_COLOR, hallX, cupY + 2.95f, hallZ, 0.08f, 0.04f, 1.15f, 6, 0.96f, 0.80f, 0.28f, CustomWorldMat.PALACE_GOLD)
        // Tall Brick Furnace Chimney on NW gable corner
        m.addBox(MatId.CHIMNEY_BRICK, hallX - 6.6f, hallY, hallZ - 3.6f, 1.45f, 11.4f, 1.45f, 0.94f, 0.84f, 0.78f)
        m.addBox(MatId.STONE_LIGHT, hallX - 6.6f, hallY + 11.35f, hallZ - 3.6f, 1.70f, 0.36f, 1.70f, 0.84f, 0.82f, 0.78f)

        // Iconic Projecting Overhead A-Frame Timber Hoist Crane jutting out over the Assembly Bay Doors!
        val craneY = sfY + sfH - 0.15f
        val craneZ0 = hallZ + hallD * 0.5f + 0.2f
        val craneZ1 = craneZ0 + 3.45f
        m.addBeam(MatId.TIMBER_DARK, hallX, craneY, craneZ0 - 0.4f, hallX, craneY + 0.22f, craneZ1, 0.22f, 0.18f, 6, 0.88f, 0.78f, 0.66f, capEnds = true)
        m.addBeam(MatId.TIMBER_DARK, hallX - 1.35f, sfY + 0.35f, craneZ0, hallX, craneY + 0.12f, craneZ1 - 0.45f, 0.16f, 0.14f, 6, 0.84f, 0.74f, 0.62f)
        m.addBeam(MatId.TIMBER_DARK, hallX + 1.35f, sfY + 0.35f, craneZ0, hallX, craneY + 0.12f, craneZ1 - 0.45f, 0.16f, 0.14f, 6, 0.84f, 0.74f, 0.62f)
        // Iron pulley block + taut hoist rope + suspended spoked iron-rimmed siege wheel hanging mid-air!
        m.addBox(MatId.CANVAS_COLOR, hallX, craneY - 0.45f, craneZ1 - 0.22f, 0.36f, 0.48f, 0.32f, 0.26f, 0.27f, 0.30f)
        m.addBeam(MatId.CANVAS_COLOR, hallX, craneY - 0.42f, craneZ1 - 0.22f, hallX, gfY + 2.35f, craneZ1 - 0.22f, 0.045f, 0.045f, 5, 0.74f, 0.64f, 0.48f)
        m.addSiegeWheel(hallX, gfY + 1.65f, craneZ1 - 0.22f, radius = 0.72f, thickness = 0.24f, axleAlongZ = true, spokes = 8)
        m.addShadowBlob(hallX + 0.8f, hallZ + 0.8f, 9.6f, 6.0f)

        // =========================================================================
        // 4. NORTH-EAST WING: IRON FOUNDRY, CANNON-CASTING FORGE & QUENCHING TROUGH
        // =========================================================================
        val fX = 10.4f; val fZ = -10.8f; val fW = 13.6f; val fD = 7.4f
        val fY = m.gy(fX, fZ) - 0.12f
        // Stone foundry floor slab
        m.addBox(MatId.STONE_LIGHT, fX, fY, fZ, fW + 0.6f, 0.32f, fD + 0.6f, 0.82f, 0.80f, 0.77f, 0.45f)
        // Back north & east brick foundry walls (open south & west for air circulation & clear viewing!)
        m.addBox(MatId.WALL_BRICK, fX, fY + 0.32f, fZ - fD * 0.5f + 0.30f, fW, 3.65f, 0.60f, 0.88f, 0.80f, 0.76f)
        m.addBox(MatId.WALL_BRICK, fX + fW * 0.5f - 0.30f, fY + 0.32f, fZ, 0.60f, 3.65f, fD, 0.86f, 0.78f, 0.74f)
        // Heavy timber front colonnade posts supporting terracotta foundry roof
        for (px in floatArrayOf(fX - 6.4f, fX - 2.2f, fX + 2.2f, fX + 6.4f)) {
            m.addBox(MatId.TIMBER_DARK, px, fY + 0.32f, fZ + fD * 0.5f - 0.25f, 0.34f, 3.65f, 0.34f)
        }
        m.addBox(MatId.TIMBER_DARK, fX, fY + 3.72f, fZ + fD * 0.5f - 0.25f, fW + 0.3f, 0.34f, 0.38f)
        m.addGableRoof(MatId.ROOF_TERRACOTTA, fX, fY + 3.98f, fZ, fW + 0.4f, fD + 0.4f, 2.55f, 0.65f, ridgeAlongX = true, 0.94f, 0.86f, 0.82f)
        m.addShadowBlob(fX + 0.6f, fZ + 0.6f, 8.2f, 5.0f)

        // Roaring Glowing Brick Forge Furnace & Tall Tapered Foundry Chimney!
        val hrtX = fX + 4.0f; val hrtZ = fZ - 1.2f; val hrtY = fY + 0.32f
        m.addBox(MatId.CHIMNEY_BRICK, hrtX, hrtY, hrtZ, 2.95f, 1.35f, 2.55f, 0.90f, 0.78f, 0.72f)
        // Molten glowing coal bed inside arched brick hearth!
        m.addBox(MatId.CANVAS_COLOR, hrtX - 0.25f, hrtY + 1.35f, hrtZ + 0.15f, 1.75f, 0.68f, 1.45f, 1.00f, 0.46f, 0.08f)
        m.addSphere(MatId.CANVAS_COLOR, hrtX - 0.25f, hrtY + 1.98f, hrtZ + 0.15f, 0.72f, 0.48f, 0.62f, 4, 6, 1.00f, 0.72f, 0.18f)
        // Brick chimney hood & tall smoke stack piercing roof
        m.addBox(MatId.CHIMNEY_BRICK, hrtX + 0.25f, hrtY + 2.25f, hrtZ - 0.20f, 2.15f, 2.25f, 1.95f, 0.86f, 0.76f, 0.70f)
        m.addBox(MatId.CHIMNEY_BRICK, hrtX + 0.35f, hrtY + 4.45f, hrtZ - 0.25f, 1.45f, 5.45f, 1.45f, 0.84f, 0.74f, 0.68f)
        m.addBox(MatId.STONE_LIGHT, hrtX + 0.35f, hrtY + 9.88f, hrtZ - 0.25f, 1.72f, 0.32f, 1.72f, 0.80f, 0.78f, 0.74f)
        // Heavy Steel Anvil on Banded Oak Stump (where Smiths hammer!)
        val anvX = fX + 0.4f; val anvZ = fZ + 0.8f
        m.addCylinder(MatId.TREE_BARK, anvX, hrtY, anvZ, 0.44f, 0.40f, 0.74f, 9, 0.82f, 0.76f, 0.70f)
        m.addBox(MatId.CANVAS_COLOR, anvX, hrtY + 0.74f, anvZ, 0.76f, 0.36f, 0.34f, 0.28f, 0.30f, 0.34f)
        m.addBeam(MatId.CANVAS_COLOR, anvX + 0.36f, hrtY + 0.96f, anvZ, anvX + 0.82f, hrtY + 0.98f, anvZ, 0.15f, 0.04f, 6, 0.34f, 0.36f, 0.40f, capEnds = true)
        // Dressed-Stone Water Quenching Trough with LIVE Animated Water!
        val trX = fX - 3.0f; val trZ = fZ + 1.0f
        m.addBox(MatId.STONE_LIGHT, trX, hrtY, trZ - 0.62f, 2.65f, 0.86f, 0.24f, 0.86f, 0.84f, 0.80f)
        m.addBox(MatId.STONE_LIGHT, trX, hrtY, trZ + 0.62f, 2.65f, 0.86f, 0.24f, 0.86f, 0.84f, 0.80f)
        m.addBox(MatId.STONE_LIGHT, trX - 1.22f, hrtY, trZ, 0.24f, 0.86f, 1.48f, 0.86f, 0.84f, 0.80f)
        m.addBox(MatId.STONE_LIGHT, trX + 1.22f, hrtY, trZ, 0.24f, 0.86f, 1.48f, 0.86f, 0.84f, 0.80f)
        m.addWaterRect(trX - 1.12f, trZ - 0.52f, trX + 1.12f, trZ + 0.52f, hrtY + 0.74f)

        // Two Museum-Grade Cast-Bronze Renaissance Demi-Culverin Siege Cannons on Stepped Oak Gun-Carriages!
        fun addBronzeCannon(cx: Float, cz: Float, yaw: Float) {
            val cy = m.gy(cx, cz)
            val cY = cos(yaw); val sY = sin(yaw)
            fun p(lx: Float, ly: Float, lz: Float): FloatArray =
                floatArrayOf(cx + lx * cY + lz * sY, cy + ly, cz - lx * sY + lz * cY)
            // Twin heavy 10-spoke iron-rimmed artillery wheels + forged axle & linchpins
            val lw = p(0.10f, 0.56f, -0.84f); val rw = p(0.10f, 0.56f, 0.84f)
            m.addBeam(MatId.TIMBER_DARK, lw[0], lw[1], lw[2], rw[0], rw[1], rw[2], 0.12f, 0.12f, 6)
            m.addBeam(MatId.CANVAS_COLOR, p(0.10f, 0.56f, -0.98f)[0], lw[1], p(0.10f, 0.56f, -0.98f)[2], p(0.10f, 0.56f, 0.98f)[0], rw[1], p(0.10f, 0.56f, 0.98f)[2], 0.055f, 0.055f, 6, 0.26f, 0.28f, 0.32f)
            m.addSiegeWheel(lw[0], lw[1], lw[2], 0.56f, 0.18f, axleAlongZ = (kotlin.math.abs(sY) < 0.5f), spokes = 10)
            m.addSiegeWheel(rw[0], rw[1], rw[2], 0.56f, 0.18f, axleAlongZ = (kotlin.math.abs(sY) < 0.5f), spokes = 10)
            // Twin heavy stepped oak gun-carriage cheeks + iron reinforcement bolts + cross transoms!
            for (sz in floatArrayOf(-0.40f, 0.40f)) {
                val f0 = p(0.62f, 0.72f, sz); val r0 = p(-1.72f, 0.20f, sz * 0.68f)
                m.addBeam(MatId.TIMBER_BARN, f0[0], f0[1], f0[2], r0[0], r0[1], r0[2], 0.18f, 0.13f, 6, 0.82f, 0.72f, 0.60f, capEnds = true)
                val stepA = p(0.45f, 0.86f, sz); val stepB = p(-0.55f, 0.76f, sz)
                m.addBeam(MatId.TIMBER_DARK, stepA[0], stepA[1], stepA[2], stepB[0], stepB[1], stepB[2], 0.12f, 0.11f, 6, 0.76f, 0.66f, 0.54f, capEnds = true)
                // Forged iron trunnion cap-squares & recoil ring-eyes
                val capA = p(0.12f, 0.98f, sz); val capB = p(0.12f, 0.82f, sz)
                m.addBeam(MatId.CANVAS_COLOR, capA[0], capA[1], capA[2], capB[0], capB[1], capB[2], 0.12f, 0.12f, 6, 0.24f, 0.25f, 0.28f)
            }
            // Oak cross-transoms + wooden elevation quoin wedge supporting the cannon breech!
            val trF0 = p(0.35f, 0.62f, -0.44f); val trF1 = p(0.35f, 0.62f, 0.44f)
            val trR0 = p(-0.85f, 0.56f, -0.36f); val trR1 = p(-0.85f, 0.56f, 0.36f)
            m.addBeam(MatId.TIMBER_DARK, trF0[0], trF0[1], trF0[2], trF1[0], trF1[1], trF1[2], 0.12f, 0.12f, 6)
            m.addBeam(MatId.TIMBER_DARK, trR0[0], trR0[1], trR0[2], trR1[0], trR1[1], trR1[2], 0.12f, 0.12f, 6)
            val q0 = p(-0.78f, 0.68f, 0f); val q1 = p(-0.46f, 0.73f, 0f)
            m.addBeam(MatId.TIMBER_BARN, q0[0], q0[1], q0[2], q1[0], q1[1], q1[2], 0.16f, 0.08f, 4, 0.90f, 0.78f, 0.62f, capEnds = true)
            // Multi-Section Cast-Bronze Renaissance Demi-Culverin Barrel (Breech -> 1st/2nd Reinforce -> Chase -> Flared Tulip Muzzle!)
            val b0 = p(-0.92f, 0.88f, 0f); val b1 = p(-0.22f, 0.96f, 0f)
            val b2 = p(0.45f, 1.04f, 0f); val b3 = p(1.48f, 1.15f, 0f)
            val b4 = p(1.76f, 1.18f, 0f); val b5 = p(1.94f, 1.20f, 0f)
            m.addBeam(MatId.CANVAS_COLOR, b0[0], b0[1], b0[2], b1[0], b1[1], b1[2], 0.285f, 0.265f, 12, 0.84f, 0.64f, 0.25f, CustomWorldMat.PALACE_GOLD, capEnds = true) // 1st Reinforce
            m.addBeam(MatId.CANVAS_COLOR, b1[0], b1[1], b1[2], b2[0], b2[1], b2[2], 0.252f, 0.225f, 12, 0.88f, 0.68f, 0.27f, CustomWorldMat.PALACE_GOLD) // 2nd Reinforce
            m.addBeam(MatId.CANVAS_COLOR, b2[0], b2[1], b2[2], b3[0], b3[1], b3[2], 0.212f, 0.172f, 12, 0.90f, 0.70f, 0.28f, CustomWorldMat.PALACE_GOLD) // Tapered Chase
            m.addBeam(MatId.CANVAS_COLOR, b3[0], b3[1], b3[2], b4[0], b4[1], b4[2], 0.174f, 0.242f, 12, 0.94f, 0.74f, 0.30f, CustomWorldMat.PALACE_GOLD) // Flared Tulip Muzzle Swell
            m.addBeam(MatId.CANVAS_COLOR, b4[0], b4[1], b4[2], b5[0], b5[1], b5[2], 0.238f, 0.205f, 12, 0.88f, 0.68f, 0.26f, CustomWorldMat.PALACE_GOLD, capEnds = true) // Muzzle Lip
            // Dark hollow cannon muzzle bore cavity
            val boreA = p(1.91f, 1.198f, 0f); val boreB = p(1.955f, 1.203f, 0f)
            m.addBeam(MatId.CANVAS_COLOR, boreA[0], boreA[1], boreA[2], boreB[0], boreB[1], boreB[2], 0.135f, 0.135f, 10, 0.08f, 0.08f, 0.10f, capEnds = true)
            // Cast-bronze astragal reinforcement rings along the barrel
            for (rf in floatArrayOf(-0.88f, -0.22f, 0.45f, 1.46f)) {
                val fy = 0.88f + ((rf + 0.92f) / 2.86f) * 0.32f
                val rr = 0.298f - ((rf + 0.92f) / 2.86f) * 0.095f
                val rA = p(rf - 0.045f, fy - 0.005f, 0f); val rB = p(rf + 0.045f, fy + 0.005f, 0f)
                m.addBeam(MatId.CANVAS_COLOR, rA[0], rA[1], rA[2], rB[0], rB[1], rB[2], rr, rr, 12, 0.96f, 0.78f, 0.32f, CustomWorldMat.PALACE_GOLD)
            }
            // Twin Cast-Bronze Trunnions & Arched Dolphin Lifting Handles crowning the barrel!
            val trL = p(0.12f, 0.97f, -0.46f); val trR = p(0.12f, 0.97f, 0.46f)
            m.addBeam(MatId.CANVAS_COLOR, trL[0], trL[1], trL[2], trR[0], trR[1], trR[2], 0.095f, 0.095f, 8, 0.88f, 0.68f, 0.26f, CustomWorldMat.PALACE_GOLD, capEnds = true)
            for (dz in floatArrayOf(-0.12f, 0.12f)) {
                val d0 = p(-0.06f, 1.18f, dz); val dMid = p(0.12f, 1.32f, dz); val d1 = p(0.30f, 1.22f, dz)
                m.addBeam(MatId.CANVAS_COLOR, d0[0], d0[1], d0[2], dMid[0], dMid[1], dMid[2], 0.036f, 0.042f, 6, 0.95f, 0.77f, 0.30f, CustomWorldMat.PALACE_GOLD)
                m.addBeam(MatId.CANVAS_COLOR, dMid[0], dMid[1], dMid[2], d1[0], d1[1], d1[2], 0.042f, 0.036f, 6, 0.95f, 0.77f, 0.30f, CustomWorldMat.PALACE_GOLD)
            }
            // Turned Breech Neck & Spherical Cascabel Button + Rammer/Sponge Staff mounted on carriage side
            val bNeck = p(-1.06f, 0.865f, 0f); val bKnob = p(-1.18f, 0.852f, 0f)
            m.addBeam(MatId.CANVAS_COLOR, b0[0], b0[1], b0[2], bNeck[0], bNeck[1], bNeck[2], 0.16f, 0.09f, 8, 0.86f, 0.66f, 0.25f, CustomWorldMat.PALACE_GOLD)
            m.addSphere(MatId.CANVAS_COLOR, bKnob[0], bKnob[1], bKnob[2], 0.135f, 0.135f, 0.135f, 4, 8, 0.94f, 0.75f, 0.28f, CustomWorldMat.PALACE_GOLD)
            val sw0 = p(-1.45f, 0.42f, 0.56f); val sw1 = p(1.35f, 0.92f, 0.56f)
            m.addBeam(MatId.PASTURE_TIMBER, sw0[0], sw0[1], sw0[2], sw1[0], sw1[1], sw1[2], 0.032f, 0.032f, 5, 0.84f, 0.72f, 0.54f)
            m.addSphere(MatId.CANVAS_COLOR, sw1[0], sw1[1], sw1[2], 0.11f, 0.11f, 0.11f, 3, 6, 0.88f, 0.82f, 0.70f) // Wool sponge head
            m.addShadowBlob(cx, cz, 2.05f, 1.35f)
        }
        addBronzeCannon(4.2f, -5.0f, 0.15f)
        addBronzeCannon(9.2f, -4.6f, -0.10f)
        // Pyramid of cast-iron cannonballs beside the cannons
        val cbY = m.gy(6.7f, -5.2f)
        for (ix in -1..1) for (iz in -1..1) {
            m.addSphere(MatId.CANVAS_COLOR, 6.7f + ix * 0.34f, cbY + 0.17f, -5.2f + iz * 0.34f, 0.17f, 0.17f, 0.17f, 3, 6, 0.22f, 0.23f, 0.26f)
        }
        for (ix in 0..1) for (iz in 0..1) {
            m.addSphere(MatId.CANVAS_COLOR, 6.53f + ix * 0.34f, cbY + 0.44f, -5.37f + iz * 0.34f, 0.17f, 0.17f, 0.17f, 3, 6, 0.24f, 0.25f, 0.28f)
        }
        m.addSphere(MatId.CANVAS_COLOR, 6.70f, cbY + 0.70f, -5.20f, 0.17f, 0.17f, 0.17f, 3, 6, 0.26f, 0.27f, 0.30f)

        // =========================================================================
        // 5. WEST WING: ARMORED TESTUDO BATTERING RAM ("공성추" — Coiled-Horn Bronze Ram's Head!) & CARPENTRY YARD
        // =========================================================================
        val ramX = -13.8f; val ramZ = 1.6f; val ramY = m.gy(ramX, ramZ)
        // 4 Massive 10-Spoke Iron-Rimmed Siege Wheels + Heavy Oak Axles + Iron Linchpins
        for (wx in floatArrayOf(ramX - 1.82f, ramX + 1.82f)) {
            m.addBeam(MatId.TIMBER_DARK, wx, ramY + 0.60f, ramZ - 1.62f, wx, ramY + 0.60f, ramZ + 1.62f, 0.14f, 0.14f, 6)
            m.addSiegeWheel(wx, ramY + 0.60f, ramZ - 1.48f, 0.60f, 0.24f, axleAlongZ = true, spokes = 10)
            m.addSiegeWheel(wx, ramY + 0.60f, ramZ + 1.48f, 0.60f, 0.24f, axleAlongZ = true, spokes = 10)
        }
        // Heavy Bolted Oak Chassis, Diagonal Leg-Shield Skirts, Forged Push-Bars & Corner Iron Brackets
        for (sz in floatArrayOf(-1.20f, 1.20f)) {
            m.addBox(MatId.TIMBER_DARK, ramX, ramY + 0.56f, ramZ + sz, 5.45f, 0.36f, 0.32f, 0.86f, 0.78f, 0.68f)
            // Lower protective oak plank side-skirts shielding ram crew legs + forged iron push handles!
            m.addBox(MatId.TIMBER_BARN, ramX, ramY + 0.90f, ramZ + sz * 1.06f, 5.20f, 0.58f, 0.14f, 0.74f, 0.64f, 0.54f)
            m.addBox(MatId.CANVAS_COLOR, ramX, ramY + 1.15f, ramZ + sz * 1.13f, 5.25f, 0.12f, 0.06f, 0.26f, 0.27f, 0.30f) // Iron strap
            for (hx in floatArrayOf(ramX - 1.8f, ramX, ramX + 1.8f)) {
                m.addBeam(MatId.CANVAS_COLOR, hx, ramY + 1.15f, ramZ + sz * 1.12f, hx, ramY + 1.15f, ramZ + sz * 1.38f, 0.04f, 0.04f, 5, 0.26f, 0.28f, 0.32f)
            }
            m.addBeam(MatId.TIMBER_BARN, ramX - 2.15f, ramY + 1.15f, ramZ + sz * 1.38f, ramX + 2.15f, ramY + 1.15f, ramZ + sz * 1.38f, 0.055f, 0.055f, 6, 0.88f, 0.78f, 0.64f, capEnds = true)
        }
        // Heavy Internal A-Frame Truss Ribs & Corner Gussets supporting the Armored Penthouse
        for (px in floatArrayOf(ramX - 2.30f, ramX - 0.78f, ramX + 0.78f, ramX + 2.30f)) {
            m.addBeam(MatId.TIMBER_DARK, px, ramY + 0.88f, ramZ - 1.20f, px, ramY + 3.55f, ramZ, 0.16f, 0.14f, 6)
            m.addBeam(MatId.TIMBER_DARK, px, ramY + 0.88f, ramZ + 1.20f, px, ramY + 3.55f, ramZ, 0.16f, 0.14f, 6)
            m.addBeam(MatId.TIMBER_DARK, px, ramY + 2.48f, ramZ - 0.62f, px, ramY + 2.48f, ramZ + 0.62f, 0.12f, 0.12f, 5) // Collar tie
        }
        m.addBeam(MatId.TIMBER_DARK, ramX - 2.85f, ramY + 3.52f, ramZ, ramX + 2.85f, ramY + 3.52f, ramZ, 0.19f, 0.19f, 6, capEnds = true)
        // Overlapping Steep Fireproof Shingled Penthouse Roof + Forged Iron Armor Battens & Ridge Cap!
        m.addQuad(MatId.ROOF_BROWN, ramX - 2.88f, ramY + 1.42f, ramZ + 1.62f, ramX + 2.88f, ramY + 1.42f, ramZ + 1.62f, ramX + 2.88f, ramY + 3.68f, ramZ, ramX - 2.88f, ramY + 3.68f, ramZ, 0f, 0f, 3.6f, 2.0f, 0.82f, 0.74f, 0.66f)
        m.addQuad(MatId.ROOF_BROWN, ramX + 2.88f, ramY + 1.42f, ramZ - 1.62f, ramX - 2.88f, ramY + 1.42f, ramZ - 1.62f, ramX - 2.88f, ramY + 3.68f, ramZ, ramX + 2.88f, ramY + 3.68f, ramZ, 0f, 0f, 3.6f, 2.0f, 0.74f, 0.66f, 0.60f)
        // Fireproof Forged Iron Roof Armor Strips & Riveted Ridge Crest
        for (rx in floatArrayOf(ramX - 2.4f, ramX - 0.8f, ramX + 0.8f, ramX + 2.4f)) {
            m.addBeam(MatId.CANVAS_COLOR, rx, ramY + 1.44f, ramZ + 1.62f, rx, ramY + 3.68f, ramZ + 0.04f, 0.065f, 0.065f, 5, 0.25f, 0.26f, 0.30f)
            m.addBeam(MatId.CANVAS_COLOR, rx, ramY + 1.44f, ramZ - 1.62f, rx, ramY + 3.68f, ramZ - 0.04f, 0.065f, 0.065f, 5, 0.25f, 0.26f, 0.30f)
        }
        m.addBox(MatId.CANVAS_COLOR, ramX, ramY + 3.58f, ramZ, 5.88f, 0.26f, 0.36f, 0.26f, 0.27f, 0.31f)
        // Massive Suspended Iron-Banded Oak Ram Log + SCULPTED COILED-HORN CAST-BRONZE RAM'S HEAD ("황동 숫양 머리")!
        val logY = ramY + 1.54f
        m.addBeam(MatId.TIMBER_BARN, ramX - 2.75f, logY, ramZ, ramX + 3.15f, logY, ramZ, 0.36f, 0.33f, 12, 0.84f, 0.72f, 0.56f, capEnds = true)
        for (bx in floatArrayOf(ramX - 2.1f, ramX - 1.0f, ramX + 0.1f, ramX + 1.2f, ramX + 2.25f, ramX + 2.80f)) {
            m.addBeam(MatId.CANVAS_COLOR, bx - 0.10f, logY, ramZ, bx + 0.10f, logY, ramZ, 0.382f, 0.382f, 12, 0.24f, 0.26f, 0.30f)
        }
        // Sculpted Bronze Ram's Head Cap: Armored Collar -> Broad Brow -> Tapered Snout -> Sweeping Coiled Spiral Ram Horns!
        m.addBeam(MatId.CANVAS_COLOR, ramX + 2.82f, logY, ramZ, ramX + 3.58f, logY + 0.04f, ramZ, 0.40f, 0.34f, 10, 0.86f, 0.66f, 0.25f, CustomWorldMat.PALACE_GOLD) // Bronze head collar
        m.addBeam(MatId.CANVAS_COLOR, ramX + 3.45f, logY + 0.04f, ramZ, ramX + 4.18f, logY - 0.08f, ramZ, 0.33f, 0.20f, 10, 0.92f, 0.73f, 0.28f, CustomWorldMat.PALACE_GOLD, capEnds = true) // Sculpted snout
        m.addSphere(MatId.CANVAS_COLOR, ramX + 4.14f, logY - 0.08f, ramZ, 0.21f, 0.22f, 0.21f, 4, 8, 0.94f, 0.76f, 0.30f, CustomWorldMat.PALACE_GOLD) // Blunt impact muzzle
        m.addSphere(MatId.CANVAS_COLOR, ramX + 3.55f, logY + 0.26f, ramZ, 0.26f, 0.18f, 0.28f, 4, 8, 0.90f, 0.70f, 0.26f, CustomWorldMat.PALACE_GOLD) // Armored brow boss
        // Twin Dramatic Coiled Spiral Bronze Ram Horns curling back along both cheeks!
        for (hz in floatArrayOf(-1f, 1f)) {
            val h0 = floatArrayOf(ramX + 3.58f, logY + 0.30f, ramZ + hz * 0.16f)
            val h1 = floatArrayOf(ramX + 3.30f, logY + 0.46f, ramZ + hz * 0.44f)
            val h2 = floatArrayOf(ramX + 2.94f, logY + 0.28f, ramZ + hz * 0.56f)
            val h3 = floatArrayOf(ramX + 2.88f, logY - 0.08f, ramZ + hz * 0.52f)
            val h4 = floatArrayOf(ramX + 3.24f, logY - 0.18f, ramZ + hz * 0.44f)
            m.addBeam(MatId.CANVAS_COLOR, h0[0], h0[1], h0[2], h1[0], h1[1], h1[2], 0.115f, 0.100f, 7, 0.92f, 0.74f, 0.28f, CustomWorldMat.PALACE_GOLD)
            m.addBeam(MatId.CANVAS_COLOR, h1[0], h1[1], h1[2], h2[0], h2[1], h2[2], 0.100f, 0.084f, 7, 0.88f, 0.69f, 0.26f, CustomWorldMat.PALACE_GOLD)
            m.addBeam(MatId.CANVAS_COLOR, h2[0], h2[1], h2[2], h3[0], h3[1], h3[2], 0.084f, 0.064f, 7, 0.84f, 0.65f, 0.24f, CustomWorldMat.PALACE_GOLD)
            m.addBeam(MatId.CANVAS_COLOR, h3[0], h3[1], h3[2], h4[0], h4[1], h4[2], 0.064f, 0.025f, 6, 0.90f, 0.72f, 0.27f, CustomWorldMat.PALACE_GOLD, capEnds = true)
            // Gleaming dark-obsidian & gold eyes under the brow ridge
            m.addSphere(MatId.CANVAS_COLOR, ramX + 3.74f, logY + 0.10f, ramZ + hz * 0.24f, 0.055f, 0.055f, 0.055f, 3, 6, 0.16f, 0.14f, 0.12f)
        }
        // 4 Heavy Forged Iron Suspension Chains + Hanging Iron Beam Collars!
        for (cx in floatArrayOf(ramX - 1.55f, ramX + 1.55f)) {
            for (sz in floatArrayOf(-0.24f, 0.24f)) {
                m.addBeam(MatId.CANVAS_COLOR, cx, ramY + 3.42f, ramZ, cx, logY + 0.28f, ramZ + sz, 0.058f, 0.058f, 5, 0.22f, 0.24f, 0.28f)
            }
        }
        m.addShadowBlob(ramX + 0.4f, ramZ + 0.3f, 4.1f, 2.4f)

        // Carpenter Timber Stack, Sawhorse Beam-Shaping Bench & Leaning Spare Wheels north of the Battering Ram!
        val lumY = m.gy(-15.5f, -3.4f)
        for (row in 0..2) {
            for (col in 0..3) {
                m.addBeam(MatId.TIMBER_BARN, -18.2f, lumY + 0.18f + row * 0.30f, -4.2f + col * 0.36f, -13.0f, lumY + 0.18f + row * 0.30f, -4.2f + col * 0.36f, 0.15f, 0.15f, 6, 0.92f - row * 0.05f, 0.82f - row * 0.05f, 0.68f - row * 0.04f, capEnds = true)
            }
        }
        // Wooden Carpenter Sawhorses holding a freshly-hewn Oak Siege Beam (where the Sawing Carpenter works!)
        val shY = m.gy(-15.8f, -1.8f)
        for (sx in floatArrayOf(-17.0f, -14.6f)) {
            m.addBox(MatId.TIMBER_DARK, sx, shY + 0.72f, -1.8f, 0.16f, 0.14f, 1.05f)
            m.addBeam(MatId.TIMBER_DARK, sx, shY + 0.76f, -2.18f, sx - 0.16f, shY, -2.32f, 0.06f, 0.06f, 4)
            m.addBeam(MatId.TIMBER_DARK, sx, shY + 0.76f, -2.18f, sx + 0.16f, shY, -2.32f, 0.06f, 0.06f, 4)
            m.addBeam(MatId.TIMBER_DARK, sx, shY + 0.76f, -1.42f, sx - 0.16f, shY, -1.28f, 0.06f, 0.06f, 4)
            m.addBeam(MatId.TIMBER_DARK, sx, shY + 0.76f, -1.42f, sx + 0.16f, shY, -1.28f, 0.06f, 0.06f, 4)
        }
        m.addBox(MatId.TIMBER_BARN, -15.8f, shY + 0.86f, -1.8f, 3.45f, 0.26f, 0.28f, 0.94f, 0.84f, 0.68f) // Freshly-planed oak timber
        // Leaning spare 10-spoke siege wheels & iron-hooped oak pitch barrels
        m.addSiegeWheel(-11.2f, m.gy(-11.2f, -4.2f) + 0.64f, -4.2f, 0.64f, 0.20f, axleAlongZ = true, spokes = 10)
        m.addSiegeWheel(-10.1f, m.gy(-10.1f, -4.2f) + 0.64f, -4.2f, 0.64f, 0.20f, axleAlongZ = true, spokes = 10)
        for (bp in arrayOf(floatArrayOf(-8.5f, -3.8f), floatArrayOf(-7.7f, -3.5f), floatArrayOf(-8.2f, -2.9f))) {
            val by = m.gy(bp[0], bp[1])
            m.addCylinder(MatId.TIMBER_BARN, bp[0], by, bp[1], 0.34f, 0.32f, 0.92f, 8, 0.86f, 0.76f, 0.64f)
            m.addCylinder(MatId.CANVAS_COLOR, bp[0], by + 0.22f, bp[1], 0.355f, 0.355f, 0.07f, 8, 0.24f, 0.25f, 0.28f, capTop = false)
            m.addCylinder(MatId.CANVAS_COLOR, bp[0], by + 0.68f, bp[1], 0.345f, 0.345f, 0.07f, 8, 0.24f, 0.25f, 0.28f, capTop = false)
        }

        // =========================================================================
        // 6. SOUTH-WEST LANDMARK: HISTORICAL 3-TIER MOBILE SIEGE TOWER / BELFRY ("공성탑")
        // =========================================================================
        val twX = -13.6f; val twZ = 10.6f; val twY = m.gy(twX, twZ)
        // 4 Colossal Heavy 10-Spoke Iron-Banded Timber Bogie Wheels + Axles + Rear Push-Bars
        for (wx in floatArrayOf(twX - 1.58f, twX + 1.58f)) {
            m.addBeam(MatId.TIMBER_DARK, wx, twY + 0.66f, twZ - 2.15f, wx, twY + 0.66f, twZ + 2.15f, 0.17f, 0.17f, 6)
            m.addSiegeWheel(wx, twY + 0.66f, twZ - 2.02f, 0.66f, 0.30f, axleAlongZ = true, spokes = 10)
            m.addSiegeWheel(wx, twY + 0.66f, twZ + 2.02f, 0.66f, 0.30f, axleAlongZ = true, spokes = 10)
        }
        // Heavy Base Chassis Deck & 4 Tall Tapered Corner Oak Posts rising 7.8m skyward!
        val deck0Y = twY + 0.98f; val deck1Y = twY + 3.25f; val deck2Y = twY + 5.50f; val deckTopY = twY + 7.65f
        val hw0 = 1.88f; val hwTop = 1.56f
        for (sx in floatArrayOf(-1f, 1f)) for (sz in floatArrayOf(-1f, 1f)) {
            m.addBeam(MatId.TIMBER_DARK, twX + sx * hw0, deck0Y - 0.15f, twZ + sz * hw0, twX + sx * hwTop, deckTopY + 1.25f, twZ + sz * hwTop, 0.19f, 0.15f, 6, 0.84f, 0.76f, 0.66f, capEnds = true)
        }
        // 4 Planked Floor Decks + Heavy Timber Sill Beams
        m.addBox(MatId.TIMBER_BARN, twX, deck0Y, twZ, 3.96f, 0.28f, 3.96f, 0.86f, 0.78f, 0.68f)
        m.addBox(MatId.TIMBER_BARN, twX, deck1Y, twZ, 3.72f, 0.24f, 3.72f, 0.88f, 0.80f, 0.70f)
        m.addBox(MatId.TIMBER_BARN, twX, deck2Y, twZ, 3.50f, 0.24f, 3.50f, 0.90f, 0.82f, 0.72f)
        m.addBox(MatId.TIMBER_BARN, twX, deckTopY, twZ, 3.38f, 0.28f, 3.38f, 0.92f, 0.84f, 0.74f)
        // Heavy Structural Diagonal X-Bracing + Multi-Layer Fireproof Rawhide/Iron Front Armor Wall + Arrow-Slit Embrasures!
        val tierYs = floatArrayOf(deck0Y + 0.22f, deck1Y, deck2Y, deckTopY)
        val tierHw = floatArrayOf(1.85f, 1.74f, 1.64f, 1.56f)
        for (t in 0 until 3) {
            val yA = tierYs[t]; val yB = tierYs[t + 1]; val hA = tierHw[t]; val hB = tierHw[t + 1]
            for (sz in floatArrayOf(-1f, 1f)) {
                m.addBeam(MatId.TIMBER_DARK, twX - hA, yA, twZ + sz * hA, twX + hB, yB, twZ + sz * hB, 0.105f, 0.105f, 5)
                m.addBeam(MatId.TIMBER_DARK, twX + hA, yA, twZ + sz * hA, twX - hB, yB, twZ + sz * hB, 0.105f, 0.105f, 5)
                // Partial side waist armor boarding protecting troops ascending inside
                m.addBox(MatId.TIMBER_BARN, twX, yA, twZ + sz * (hA + 0.04f), hA * 1.92f, 0.78f, 0.14f, 0.80f, 0.70f, 0.58f)
            }
            // Front (+X) Armored Wet-Rawhide & Planked Shield Facade + Riveted Iron Straps + Twin Recessed Arrow Slits!
            val midH = (hA + hB) * 0.5f
            m.addBox(MatId.TIMBER_BARN, twX + midH + 0.06f, yA, twZ, 0.24f, yB - yA, midH * 2.04f, 0.76f, 0.65f, 0.54f)
            // Fireproof dark rawhide panels riveted to front armor
            m.addBox(MatId.CANVAS_COLOR, twX + midH + 0.19f, yA + 0.16f, twZ, 0.06f, (yB - yA) - 0.32f, midH * 1.84f, 0.42f, 0.31f, 0.22f)
            // Horizontal forged-iron armor straps
            m.addBox(MatId.CANVAS_COLOR, twX + midH + 0.22f, yA + 0.22f, twZ, 0.07f, 0.14f, midH * 2.02f, 0.24f, 0.25f, 0.29f)
            m.addBox(MatId.CANVAS_COLOR, twX + midH + 0.22f, yB - 0.34f, twZ, 0.07f, 0.14f, midH * 2.02f, 0.24f, 0.25f, 0.29f)
            // Twin dark recessed archer arrow-slit loopholes on decks 1 & 2!
            if (t >= 1) {
                for (az in floatArrayOf(-0.62f, 0.62f)) {
                    m.addBox(MatId.CANVAS_COLOR, twX + midH + 0.24f, yA + 0.78f, twZ + az, 0.06f, 0.88f, 0.16f, 0.09f, 0.09f, 0.11f)
                    m.addBox(MatId.CANVAS_COLOR, twX + midH + 0.24f, yA + 1.15f, twZ + az, 0.06f, 0.16f, 0.38f, 0.09f, 0.09f, 0.11f)
                }
            }
        }
        // Top Deck Crenelated Protective Mantlet Parapets + Pivoting Spiked Assault Drawbridge + Overhead Cathead Pulley Cranes!
        for (sz in floatArrayOf(-1.60f, 1.60f)) {
            m.addBox(MatId.TIMBER_DARK, twX, deckTopY + 0.26f, twZ + sz, 3.30f, 1.12f, 0.22f, 0.82f, 0.74f, 0.64f)
            m.addBox(MatId.CANVAS_COLOR, twX, deckTopY + 0.82f, twZ + sz * 1.05f, 3.25f, 0.12f, 0.08f, 0.26f, 0.27f, 0.30f)
        }
        m.addBox(MatId.TIMBER_DARK, twX - 1.60f, deckTopY + 0.26f, twZ, 0.22f, 1.12f, 3.30f, 0.80f, 0.72f, 0.62f)
        // Top deck wooden drawbridge lowering winch drum
        m.addBeam(MatId.TIMBER_BARN, twX - 0.65f, deckTopY + 0.92f, twZ - 1.25f, twX - 0.65f, deckTopY + 0.92f, twZ + 1.25f, 0.16f, 0.16f, 8, 0.74f, 0.60f, 0.42f)
        // Raised Front Assault Drawbridge Ramp with Horizontal Foot-Cleats, Iron Straps & 5 Wall-Grapple Iron Spikes!
        m.addBox(MatId.TIMBER_BARN, twX + 2.02f, deckTopY + 0.16f, twZ, 0.26f, 2.85f, 2.52f, 0.90f, 0.78f, 0.64f)
        for (cl in 0..5) {
            m.addBox(MatId.TIMBER_DARK, twX + 1.86f, deckTopY + 0.45f + cl * 0.44f, twZ, 0.10f, 0.10f, 2.40f) // Assault boot cleats
        }
        for (sp in -2..2) {
            // Sharp forged-iron grapple spikes crowning the drawbridge top rim!
            m.addBeam(MatId.CANVAS_COLOR, twX + 2.02f, deckTopY + 2.98f, twZ + sp * 0.52f, twX + 2.18f, deckTopY + 3.45f, twZ + sp * 0.52f, 0.065f, 0.012f, 4, 0.36f, 0.38f, 0.42f, capEnds = true)
        }
        // Overhead Cathead Crane Arms, Iron Sheave Pulleys & Taut Iron Chains connecting drawbridge to deck winch!
        for (sz in floatArrayOf(-1.22f, 1.22f)) {
            m.addBeam(MatId.TIMBER_DARK, twX + 1.25f, deckTopY + 1.28f, twZ + sz, twX + 2.45f, deckTopY + 3.05f, twZ + sz, 0.12f, 0.09f, 5)
            m.addSphere(MatId.CANVAS_COLOR, twX + 2.42f, deckTopY + 2.98f, twZ + sz, 0.14f, 0.14f, 0.08f, 3, 6, 0.28f, 0.30f, 0.34f) // Sheave pulley
            m.addBeam(MatId.CANVAS_COLOR, twX + 2.42f, deckTopY + 2.95f, twZ + sz, twX + 2.12f, deckTopY + 2.55f, twZ + sz, 0.045f, 0.045f, 5, 0.24f, 0.25f, 0.29f)
            m.addBeam(MatId.CANVAS_COLOR, twX + 2.42f, deckTopY + 2.95f, twZ + sz, twX - 0.65f, deckTopY + 0.98f, twZ + sz * 0.92f, 0.040f, 0.040f, 5, 0.24f, 0.25f, 0.29f)
        }
        // Fluttering Amber-Gold Siege Guild Pennant atop the Belfry!
        m.addCylinder(MatId.TIMBER_DARK, twX - 1.55f, deckTopY + 1.15f, twZ + 1.55f, 0.06f, 0.045f, 2.25f, 6)
        m.addQuad(MatId.CANVAS_COLOR, twX - 1.55f, deckTopY + 3.30f, twZ + 1.55f, twX - 0.35f, deckTopY + 3.05f, twZ + 1.55f, twX - 0.35f, deckTopY + 2.55f, twZ + 1.55f, twX - 1.55f, deckTopY + 2.65f, twZ + 1.55f, 0f, 0f, 1f, 1f, 0.88f, 0.50f, 0.14f)
        m.addQuad(MatId.CANVAS_COLOR, twX - 0.35f, deckTopY + 3.05f, twZ + 1.55f, twX - 1.55f, deckTopY + 3.30f, twZ + 1.55f, twX - 1.55f, deckTopY + 2.65f, twZ + 1.55f, twX - 0.35f, deckTopY + 2.55f, twZ + 1.55f, 0f, 0f, 1f, 1f, 0.78f, 0.42f, 0.10f)
        // Interior & Builder Climbing Ladder on West (-X) face
        val ladX = twX - 2.15f
        m.addBeam(MatId.PASTURE_TIMBER, ladX - 0.55f, twY, twZ - 0.42f, twX - 1.55f, deckTopY + 0.4f, twZ - 0.42f, 0.07f, 0.07f, 5)
        m.addBeam(MatId.PASTURE_TIMBER, ladX - 0.55f, twY, twZ + 0.42f, twX - 1.55f, deckTopY + 0.4f, twZ + 0.42f, 0.07f, 0.07f, 5)
        for (step in 1..14) {
            val f = step / 15f
            val rx = ladX - 0.55f + (twX - 1.55f - (ladX - 0.55f)) * f
            val ry = twY + (deckTopY + 0.4f - twY) * f
            m.addBeam(MatId.PASTURE_TIMBER, rx, ry, twZ - 0.42f, rx, ry, twZ + 0.42f, 0.045f, 0.045f, 4)
        }
        m.addShadowBlob(twX + 0.9f, twZ + 0.8f, 3.9f, 3.7f)

        // =========================================================================
        // 7. CENTRAL YARD: MUSEUM-GRADE HEAVY TORSION BALLISTA / SCORPION ("발리스타")
        // =========================================================================
        val balX = -3.4f; val balZ = 6.8f; val balY = m.gy(balX, balZ)
        // Heavy 10-Spoke Wheeled Artillery Carriage + Iron-Shod Trail + Brass Elevation Quadrant Arc!
        m.addBeam(MatId.TIMBER_DARK, balX, balY + 0.54f, balZ - 1.08f, balX, balY + 0.54f, balZ + 1.08f, 0.11f, 0.11f, 6)
        m.addSiegeWheel(balX, balY + 0.54f, balZ - 0.98f, 0.54f, 0.17f, axleAlongZ = true, spokes = 10)
        m.addSiegeWheel(balX, balY + 0.54f, balZ + 0.98f, 0.54f, 0.17f, axleAlongZ = true, spokes = 10)
        // Twin converging oak trail beams + iron ground spade + heavy pivot stanchion
        for (tz in floatArrayOf(-0.34f, 0.34f)) {
            m.addBeam(MatId.TIMBER_DARK, balX + 0.42f, balY + 0.64f, balZ + tz, balX - 1.85f, balY + 0.14f, balZ + tz * 0.45f, 0.11f, 0.09f, 6, capEnds = true)
        }
        m.addBox(MatId.CANVAS_COLOR, balX - 1.88f, balY + 0.04f, balZ, 0.30f, 0.22f, 0.56f, 0.26f, 0.28f, 0.32f) // Iron ground recoil spade
        m.addBox(MatId.TIMBER_DARK, balX + 0.08f, balY + 0.52f, balZ, 0.48f, 0.72f, 0.48f)
        // Brass Elevation Quadrant Arc & Pin supporting the main ballista stock!
        m.addBeam(MatId.CANVAS_COLOR, balX - 0.45f, balY + 0.72f, balZ, balX - 0.62f, balY + 1.24f, balZ, 0.055f, 0.055f, 6, 0.94f, 0.76f, 0.26f, CustomWorldMat.PALACE_GOLD)
        // Slotted Twin-Rail Oak Stock (Syrinx) + Sliding Bolt Carriage (Slider) + Iron Trigger Claw!
        for (sz in floatArrayOf(-0.14f, 0.14f)) {
            m.addBeam(MatId.TIMBER_BARN, balX - 1.52f, balY + 1.14f, balZ + sz, balX + 1.52f, balY + 1.48f, balZ + sz, 0.085f, 0.085f, 6, 0.92f, 0.82f, 0.68f, capEnds = true)
        }
        m.addBox(MatId.TIMBER_DARK, balX - 0.68f, balY + 1.22f, balZ, 0.48f, 0.18f, 0.34f) // Sliding lock carriage
        m.addBox(MatId.CANVAS_COLOR, balX - 0.72f, balY + 1.38f, balZ, 0.18f, 0.14f, 0.18f, 0.44f, 0.46f, 0.52f) // Forged iron trigger nut
        // Heavy Iron-Clamped Twin Torsion Frame (Modioli) with Brass Tensioning Ratchet Washers & Multi-Strand Sinew Rope Skeins!
        m.addBox(MatId.TIMBER_DARK, balX + 1.28f, balY + 1.00f, balZ, 0.46f, 0.16f, 2.15f) // Bottom torsion beam
        m.addBox(MatId.TIMBER_DARK, balX + 1.28f, balY + 1.88f, balZ, 0.46f, 0.16f, 2.15f) // Top torsion beam
        for (pz in floatArrayOf(-1.02f, -0.34f, 0.34f, 1.02f)) {
            m.addBox(MatId.TIMBER_DARK, balX + 1.28f, balY + 1.08f, balZ + pz, 0.36f, 0.86f, 0.14f)
            m.addBox(MatId.CANVAS_COLOR, balX + 1.28f, balY + 1.02f, balZ + pz, 0.48f, 0.10f, 0.18f, 0.26f, 0.28f, 0.32f) // Iron clamp
        }
        for (sz in floatArrayOf(-0.68f, 0.68f)) {
            // Brass top & bottom tensioning ratchet rings (modioli)
            m.addCylinder(MatId.CANVAS_COLOR, balX + 1.28f, balY + 1.98f, balZ + sz, 0.24f, 0.22f, 0.12f, 10, 0.94f, 0.76f, 0.26f, CustomWorldMat.PALACE_GOLD)
            m.addCylinder(MatId.CANVAS_COLOR, balX + 1.28f, balY + 0.92f, balZ + sz, 0.24f, 0.24f, 0.12f, 10, 0.92f, 0.74f, 0.24f, CustomWorldMat.PALACE_GOLD)
            // Vertical tightly-wound twisted sinew/hemp torsion rope bundle
            m.addCylinder(MatId.CANVAS_COLOR, balX + 1.28f, balY + 1.06f, balZ + sz, 0.19f, 0.19f, 0.88f, 10, 0.74f, 0.62f, 0.44f)
            // Curved two-segment laminated bow arm + forged steel tip cap!
            val armMidX = balX + 0.92f; val armMidZ = balZ + sz * 1.92f
            val armTipX = balX + 0.38f; val armTipZ = balZ + sz * 2.75f
            m.addBeam(MatId.TIMBER_BARN, balX + 1.28f, balY + 1.48f, balZ + sz, armMidX, balY + 1.46f, armMidZ, 0.115f, 0.088f, 6, 0.84f, 0.68f, 0.46f)
            m.addBeam(MatId.TIMBER_BARN, armMidX, balY + 1.46f, armMidZ, armTipX, balY + 1.42f, armTipZ, 0.088f, 0.055f, 6, 0.80f, 0.64f, 0.44f, capEnds = true)
            m.addSphere(MatId.CANVAS_COLOR, armTipX, balY + 1.42f, armTipZ, 0.075f, 0.075f, 0.075f, 3, 6, 0.42f, 0.45f, 0.50f) // Iron string nock
            // Taut braided multi-strand bowstring drawn back to the trigger claw!
            m.addBeam(MatId.CANVAS_COLOR, armTipX, balY + 1.42f, armTipZ, balX - 0.72f, balY + 1.38f, balZ, 0.034f, 0.034f, 5, 0.86f, 0.78f, 0.64f)
        }
        // Gleaming 2.6m Giant Iron-Finned & 4-Faceted Steel-Bodkin Ballista Siege Bolt loaded in the trough!
        m.addBeam(MatId.PASTURE_TIMBER, balX - 0.68f, balY + 1.36f, balZ, balX + 1.92f, balY + 1.65f, balZ, 0.058f, 0.052f, 7, 0.88f, 0.76f, 0.54f)
        // 3 Stabilizing Iron/Leather Flight Fins at bolt tail
        m.addBox(MatId.CANVAS_COLOR, balX - 0.42f, balY + 1.37f, balZ, 0.44f, 0.22f, 0.03f, 0.68f, 0.24f, 0.18f)
        m.addBox(MatId.CANVAS_COLOR, balX - 0.42f, balY + 1.39f, balZ, 0.44f, 0.03f, 0.24f, 0.68f, 0.24f, 0.18f)
        // 4-Faceted Piercing Steel Bodkin Spearhead Tip!
        m.addBeam(MatId.CANVAS_COLOR, balX + 1.88f, balY + 1.64f, balZ, balX + 2.52f, balY + 1.72f, balZ, 0.115f, 0.012f, 4, 0.86f, 0.90f, 0.96f, capEnds = true)
        // Rear Geared Iron Windlass Drum + Twin Hand-Crank Levers!
        m.addBeam(MatId.CANVAS_COLOR, balX - 1.45f, balY + 1.15f, balZ - 0.56f, balX - 1.45f, balY + 1.15f, balZ + 0.56f, 0.075f, 0.075f, 8, 0.30f, 0.32f, 0.36f)
        for (cz in floatArrayOf(-0.56f, 0.56f)) {
            m.addBeam(MatId.CANVAS_COLOR, balX - 1.45f, balY + 1.15f, balZ + cz, balX - 1.45f, balY + 1.48f, balZ + cz, 0.038f, 0.038f, 5, 0.34f, 0.36f, 0.40f)
            m.addBeam(MatId.TIMBER_BARN, balX - 1.45f, balY + 1.48f, balZ + cz, balX - 1.45f, balY + 1.48f, balZ + cz * 1.42f, 0.042f, 0.042f, 5, 0.84f, 0.70f, 0.52f, capEnds = true)
        }
        m.addShadowBlob(balX + 0.2f, balZ + 0.2f, 2.35f, 2.0f)

        // Master Architect's Outdoor Drafting Workbench with Parchment Siege Blueprints!
        val tblX = -5.6f; val tblZ = -2.2f; val tblY = m.gy(tblX, tblZ)
        m.addBox(MatId.TIMBER_BARN, tblX, tblY + 0.84f, tblZ, 2.25f, 0.14f, 1.25f, 0.88f, 0.78f, 0.66f)
        for (lx in floatArrayOf(-0.92f, 0.92f)) for (lz in floatArrayOf(-0.46f, 0.46f)) {
            m.addBox(MatId.TIMBER_DARK, tblX + lx, tblY, tblZ + lz, 0.14f, 0.84f, 0.14f)
        }
        // Unrolled cream parchment blueprint + brass weights on the table
        m.addBox(MatId.CANVAS_COLOR, tblX - 0.12f, tblY + 0.98f, tblZ, 1.45f, 0.03f, 0.88f, 0.96f, 0.91f, 0.78f)
        m.addCylinder(MatId.CANVAS_COLOR, tblX + 0.72f, tblY + 0.98f, tblZ + 0.10f, 0.09f, 0.09f, 0.16f, 6, 0.94f, 0.76f, 0.24f, CustomWorldMat.PALACE_GOLD)

        // Carved Limestone Trebuchet Boulder Ammo Pyramids & Pitch Kegs!
        fun addBoulderPyramid(px: Float, pz: Float) {
            val by = m.gy(px, pz)
            val rad = 0.34f
            for (ix in -1..1) for (iz in -1..1) {
                m.addSphere(MatId.STONE_LIGHT, px + ix * 0.64f, by + rad, pz + iz * 0.64f, rad, rad * 0.94f, rad, 4, 7, 0.86f, 0.84f, 0.80f)
            }
            for (ix in 0..1) for (iz in 0..1) {
                m.addSphere(MatId.STONE_LIGHT, px - 0.32f + ix * 0.64f, by + rad * 2.55f, pz - 0.32f + iz * 0.64f, rad, rad * 0.94f, rad, 4, 7, 0.90f, 0.88f, 0.84f)
            }
            m.addSphere(MatId.STONE_LIGHT, px, by + rad * 4.05f, pz, rad, rad * 0.94f, rad, 4, 7, 0.94f, 0.92f, 0.88f)
            m.addShadowBlob(px + 0.2f, pz + 0.2f, 1.35f, 1.35f)
        }
        addBoulderPyramid(-1.2f, 11.6f)
        addBoulderPyramid(2.4f, 12.2f)

        // =========================================================================
        // 8. EAST FIRING TEST RANGE: FORTIFIED CRENELATED STONE TARGET WALL
        // (Receives live parabolic stone boulders hurled by the 2 animated Trebuchets!)
        // =========================================================================
        val wX = 17.5f; val wZ = 5.2f; val wY = m.gy(wX, wZ) - 0.15f
        // Heavy Dressed Limestone Curtain Wall (11.6m long x 4.0m tall x 1.35m thick)
        m.addBox(MatId.STONE_LIGHT, wX, wY, wZ, 1.45f, 3.85f, 11.8f, 0.88f, 0.86f, 0.82f, 0.45f, CustomWorldMat.PALACE_LIMESTONE)
        // Crenelated Merlons along the parapet top
        for (i in 0..6) {
            val mz = wZ - 5.1f + i * 1.70f
            m.addBox(MatId.STONE_LIGHT, wX, wY + 3.85f, mz, 1.52f, 0.92f, 1.02f, 0.92f, 0.90f, 0.86f, 0.45f, CustomWorldMat.PALACE_LIMESTONE)
        }
        // Heavy Angled Timber Rear Buttresses bracing the target wall against impacts
        for (bz in floatArrayOf(wZ - 4.4f, wZ - 1.5f, wZ + 1.5f, wZ + 4.4f)) {
            m.addBeam(MatId.TIMBER_DARK, wX + 0.65f, wY + 3.45f, bz, wX + 2.35f, wY + 0.10f, bz, 0.16f, 0.18f, 6)
        }
        // Two Painted Siege Calibration Bullseye Targets facing West (-X) directly toward the 2 live Trebuchets!
        for (tz in floatArrayOf(2.2f, 8.2f)) {
            val tx = wX - 0.76f; val ty = wY + 2.25f
            m.addBox(MatId.CANVAS_COLOR, tx, ty - 1.05f, tz, 0.08f, 2.10f, 2.10f, 0.94f, 0.90f, 0.82f)
            m.addBox(MatId.CANVAS_COLOR, tx - 0.03f, ty - 0.72f, tz, 0.06f, 1.44f, 1.44f, 0.82f, 0.20f, 0.16f)
            m.addBox(MatId.CANVAS_COLOR, tx - 0.05f, ty - 0.36f, tz, 0.06f, 0.72f, 0.72f, 0.96f, 0.78f, 0.22f)
            // Scattered stone impact rubble boulders at the foot of the target wall
            for (rIdx in 0..4) {
                val rx = wX - 1.35f - (rIdx % 3) * 0.45f
                val rz = tz - 1.0f + rIdx * 0.52f
                val rr = 0.22f + (rIdx % 2) * 0.11f
                m.addSphere(MatId.STONE_LIGHT, rx, m.gy(rx, rz) + rr * 0.6f, rz, rr * 1.15f, rr * 0.78f, rr, 3, 6, 0.82f, 0.80f, 0.76f)
            }
        }
        m.addShadowBlob(wX + 0.6f, wZ + 0.4f, 2.6f, 6.4f)

        // =========================================================================
        // 9. FRAMING PERIMETER OAK TREES (Strictly outside compound walls)
        // =========================================================================
        m.addPerimeterOak(-22.2f, -15.5f, 1.05f)
        m.addPerimeterOak(-22.4f, 6.5f, 0.96f)
        m.addPerimeterOak(22.2f, -14.8f, 1.02f)
        m.addPerimeterOak(22.5f, 12.8f, 0.92f)
        m.addPerimeterOak(-14.5f, -18.4f, 1.08f)
        m.addPerimeterOak(12.5f, -18.2f, 0.98f)

        return m.build()
    }
}
