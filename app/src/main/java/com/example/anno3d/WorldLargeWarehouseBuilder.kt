package com.example.anno3d

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Ultra-Precision 19th-Century Imperial Grand Logistics Warehouse ("황실 대형 창고")
 * sited at (`LARGE_WAREHOUSE_X = 224, LARGE_WAREHOUSE_Z = 82`).
 *
 * Architectural & Mechanical Showcase:
 *  - Photorealistic fan-laid cobblestone freight plaza (`MARKET_COBBLESTONE`), dressed limestone
 *    promenades (`PALACE_LIMESTONE`), dark basalt border inlays, and central spoked cast-iron
 *    railway turntable (`SMELTER_IRON` + `RALLY_PARADE_MOSAIC`).
 *  - Monumental 3-Story Flemish-Bond Red Brick & Rusticated Limestone Main Depot Hall (`MARKET_BRICK`
 *    + `PALACE_LIMESTONE`) with alternating corner quoins, rhythmic brick pilasters, wrought-iron
 *    wall tie-rod S-plates, dentil cornice corbels, triple 12-voussoir semicircular arched freight
 *    portals with iron-studded open double doors & cantilevered glazed steel rain canopies, recessed
 *    multi-pane arched Victorian sash windows, projecting iron cat-head hoist beams with pulleys &
 *    suspended cargo slings, 2-tier Imperial Slate Mansard roof (`PALACE_MANSARD`), and a glazed
 *    iron-mullioned ridge clerestory skylight atrium with copper ventilator cowls.
 *  - Iconic Towering 4-Face Victorian Dispatch Clock Tower crowned with 4 circular 16-segment
 *    gold-bezel illuminated clock dials (12 Roman hour ticks + tapered hands), bracketed belfry
 *    gallery with wrought-iron railings, 8-ribbed verdigris-copper spire with 4 miniature dormers,
 *    open 8-column golden lantern cupola with hanging bronze shift bell, and gilded weathervane.
 *  - Narrow-gauge ballasted steel rail spur running cleanly between arched side-wing rail portals
 *    through the central cast-iron turntable, complete with semaphore signal, spring buffer stops,
 *    and 2 museum-grade 4-wheeled flanged-wheel steel-chassis rail freight flatcars.
 *  - Twin 2-story projecting Side Wing Halls, Twin Riveted Lattice Steam-Winch Jib Cranes,
 *    2 10-Spoke Freight Drays, Platform Weighbridge, Cargo Pyramids, Courtyard Gas Lamps,
 *    4 Limestone-Welled Oaks, and Monumental Brick-and-Iron Perimeter Walls + Arched Gatehouses
 *    (built in `WorldLargeWarehouseDetails`).
 */
internal object WorldLargeWarehouseBuilder {

    const val VERTEX_FLOATS = 11
    const val TWO_PI = (PI * 2.0).toFloat()
    private const val MAX_VERTS_PER_CHUNK = 24000

    private fun lin(c: Float): Float = c.coerceIn(0f, 1f).pow(2.2f)

    internal class LargeWarehouseMeshBuilder(
        private val ox: Float,
        private val oz: Float
    ) {
        private class Bucket(val mat: MatId, val custom: CustomWorldMat) {
            var verts = FloatArray(256 * VERTEX_FLOATS)
            var vertCount = 0
            var indices = ShortArray(512)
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
        private var shadowArr = FloatArray(256 * 3)
        private var shadowSize = 0

        fun gy(lx: Float, lz: Float): Float = WorldWarehouseBuilder.renderedTerrainY(ox + lx, oz + lz)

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
            uvScale: Float = 0.45f,
            custom: CustomWorldMat = CustomWorldMat.NONE,
            includeBottom: Boolean = false
        ) {
            val w = abs(x1 - x0); val h = abs(y1 - y0); val d = abs(z1 - z0)
            addQuad(mat, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 0f, 0f, w * uvScale, h * uvScale, r, g, b, custom)
            addQuad(mat, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 0f, 0f, w * uvScale, h * uvScale, r * 0.91f, g * 0.91f, b * 0.91f, custom)
            addQuad(mat, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, 0f, 0f, d * uvScale, h * uvScale, r * 0.95f, g * 0.95f, b * 0.95f, custom)
            addQuad(mat, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, 0f, 0f, d * uvScale, h * uvScale, r * 0.89f, g * 0.89f, b * 0.89f, custom)
            addQuad(mat, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, 0f, 0f, w * uvScale, d * uvScale, r * 1.04f, g * 1.04f, b * 1.04f, custom)
            if (includeBottom) {
                addQuad(mat, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, 0f, 0f, w * uvScale, d * uvScale, r * 0.76f, g * 0.76f, b * 0.76f, custom)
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
                    0f, 0f, 1f, len * 0.5f, r, g, b, custom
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
            stacks: Int = 5, slices: Int = 10,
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
                        (sl + 1f) / slices, (st + 1f) / stacks,
                        r * sh, g * sh, b * sh, custom
                    )
                }
            }
        }

        fun addTerrainPatch(
            mat: MatId, custom: CustomWorldMat,
            x0: Float, z0: Float, x1: Float, z1: Float,
            nx: Int, nz: Int, yLift: Float,
            uvScale: Float = 0.24f,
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

        /** Two-slope French/Imperial Mansard Roof with steep lower curb + gentler upper deck. */
        fun addMansardRoof(
            mat: MatId,
            x0: Float, x1: Float, z0: Float, z1: Float,
            yEave: Float, yCurb: Float, yPeak: Float,
            curbInsetX: Float, curbInsetZ: Float,
            topInsetX: Float, topInsetZ: Float,
            r: Float = 1f, g: Float = 1f, b: Float = 1f,
            custom: CustomWorldMat = CustomWorldMat.PALACE_MANSARD
        ) {
            val mx0 = x0 + curbInsetX; val mx1 = x1 - curbInsetX
            val mz0 = z0 + curbInsetZ; val mz1 = z1 - curbInsetZ
            val tx0 = mx0 + topInsetX; val tx1 = mx1 - topInsetX
            val tz0 = mz0 + topInsetZ; val tz1 = mz1 - topInsetZ
            val uW = (x1 - x0) * 0.24f
            val uD = (z1 - z0) * 0.24f
            // Lower steep mansard curb
            addQuad(mat, x0, yEave, z1, x1, yEave, z1, mx1, yCurb, mz1, mx0, yCurb, mz1, 0f, 0f, uW, 1.8f, r, g, b, custom)
            addQuad(mat, x1, yEave, z0, x0, yEave, z0, mx0, yCurb, mz0, mx1, yCurb, mz0, 0f, 0f, uW, 1.8f, r * 0.90f, g * 0.90f, b * 0.90f, custom)
            addQuad(mat, x1, yEave, z1, x1, yEave, z0, mx1, yCurb, mz0, mx1, yCurb, mz1, 0f, 0f, uD, 1.8f, r * 0.95f, g * 0.95f, b * 0.95f, custom)
            addQuad(mat, x0, yEave, z0, x0, yEave, z1, mx0, yCurb, mz1, mx0, yCurb, mz0, 0f, 0f, uD, 1.8f, r * 0.88f, g * 0.88f, b * 0.88f, custom)
            // Molded copper curb belt lip
            addBox(MatId.ROOF_COPPER, mx0 - 0.08f, yCurb - 0.08f, mz0 - 0.08f, mx1 + 0.08f, yCurb + 0.10f, mz1 + 0.08f, 0.34f, 0.62f, 0.54f, 0.5f)
            // Upper gentler hipped cap
            addQuad(mat, mx0, yCurb + 0.08f, mz1, mx1, yCurb + 0.08f, mz1, tx1, yPeak, tz1, tx0, yPeak, tz1, 0f, 0f, uW * 0.85f, 1.2f, r * 1.03f, g * 1.03f, b * 1.03f, custom)
            addQuad(mat, mx1, yCurb + 0.08f, mz0, mx0, yCurb + 0.08f, mz0, tx0, yPeak, tz0, tx1, yPeak, tz0, 0f, 0f, uW * 0.85f, 1.2f, r * 0.93f, g * 0.93f, b * 0.93f, custom)
            addQuad(mat, mx1, yCurb + 0.08f, mz1, mx1, yCurb + 0.08f, mz0, tx1, yPeak, tz0, tx1, yPeak, tz1, 0f, 0f, uD * 0.85f, 1.2f, r * 0.97f, g * 0.97f, b * 0.97f, custom)
            addQuad(mat, mx0, yCurb + 0.08f, mz0, mx0, yCurb + 0.08f, mz1, tx0, yPeak, tz1, tx0, yPeak, tz0, 0f, 0f, uD * 0.85f, 1.2f, r * 0.91f, g * 0.91f, b * 0.91f, custom)
            addQuad(mat, tx0, yPeak, tz1, tx1, yPeak, tz1, tx1, yPeak, tz0, tx0, yPeak, tz0, 0f, 0f, 3f, 2f, r * 0.96f, g * 0.96f, b * 0.96f, custom)
        }

        /** Single-slope hipped roof with optional custom PBR. */
        fun addHippedRoof(
            mat: MatId,
            x0: Float, x1: Float, z0: Float, z1: Float,
            yEave: Float, yPeak: Float, insetX: Float, insetZ: Float,
            r: Float = 1f, g: Float = 1f, b: Float = 1f,
            custom: CustomWorldMat = CustomWorldMat.NONE
        ) {
            val rx0 = x0 + insetX; val rx1 = x1 - insetX
            val rz0 = z0 + insetZ; val rz1 = z1 - insetZ
            addQuad(mat, x0, yEave, z1, x1, yEave, z1, rx1, yPeak, rz1, rx0, yPeak, rz1, 0f, 0f, 3f, 2f, r, g, b, custom)
            addQuad(mat, x1, yEave, z0, x0, yEave, z0, rx0, yPeak, rz0, rx1, yPeak, rz0, 0f, 0f, 3f, 2f, r * 0.90f, g * 0.90f, b * 0.90f, custom)
            addQuad(mat, x1, yEave, z1, x1, yEave, z0, rx1, yPeak, rz0, rx1, yPeak, rz1, 0f, 0f, 3f, 2f, r * 0.95f, g * 0.95f, b * 0.95f, custom)
            addQuad(mat, x0, yEave, z0, x0, yEave, z1, rx0, yPeak, rz1, rx0, yPeak, rz0, 0f, 0f, 3f, 2f, r * 0.88f, g * 0.88f, b * 0.88f, custom)
            if (rx1 > rx0 + 0.02f && rz1 > rz0 + 0.02f) {
                addQuad(mat, rx0, yPeak, rz1, rx1, yPeak, rz1, rx1, yPeak, rz0, rx0, yPeak, rz0, 0f, 0f, 2f, 2f, r * 0.96f, g * 0.96f, b * 0.96f, custom)
            }
        }

        /**
         * True Radial Semicircular Voussoir Arch facing +Z or -Z (in XY plane at cz)
         * with alternating limestone/brick voussoirs and a projecting central keystone!
         */
        fun addRadialArchZ(
            cx: Float, ySpring: Float, cz: Float,
            innerR: Float, outerR: Float, depth: Float,
            segs: Int = 10,
            mat: MatId = MatId.STONE_LIGHT,
            custom: CustomWorldMat = CustomWorldMat.PALACE_LIMESTONE,
            r: Float = 0.94f, g: Float = 0.92f, b: Float = 0.86f,
            frontOnlySign: Float = 0f
        ) {
            val hd = depth * 0.5f
            for (i in 0 until segs) {
                val a0 = PI.toFloat() * i / segs
                val a1 = PI.toFloat() * (i + 1) / segs
                val isKey = (i == segs / 2 || i == segs / 2 - 1) && (segs % 2 == 0) || (i == segs / 2)
                val rOut = if (isKey) outerR + 0.14f else outerR
                val hdUse = if (isKey) hd + 0.07f else hd
                val shade = if (isKey) 1.04f else if (i % 2 == 0) 0.98f else 0.91f
                val cr = (r * shade).coerceAtMost(1f); val cg = (g * shade).coerceAtMost(1f); val cb = (b * shade).coerceAtMost(1f)
                val x0i = cx + cos(a0) * innerR; val y0i = ySpring + sin(a0) * innerR
                val x1i = cx + cos(a1) * innerR; val y1i = ySpring + sin(a1) * innerR
                val x0o = cx + cos(a0) * rOut; val y0o = ySpring + sin(a0) * rOut
                val x1o = cx + cos(a1) * rOut; val y1o = ySpring + sin(a1) * rOut
                if (frontOnlySign >= 0f) {
                    addQuad(mat, x0i, y0i, cz + hdUse, x0o, y0o, cz + hdUse, x1o, y1o, cz + hdUse, x1i, y1i, cz + hdUse, 0f, 0f, 0.5f, 0.5f, cr, cg, cb, custom)
                }
                if (frontOnlySign <= 0f) {
                    addQuad(mat, x1i, y1i, cz - hdUse, x1o, y1o, cz - hdUse, x0o, y0o, cz - hdUse, x0i, y0i, cz - hdUse, 0f, 0f, 0.5f, 0.5f, cr * 0.90f, cg * 0.90f, cb * 0.90f, custom)
                }
                addQuad(mat, x0i, y0i, cz - hdUse, x0i, y0i, cz + hdUse, x1i, y1i, cz + hdUse, x1i, y1i, cz - hdUse, 0f, 0f, 0.5f, 0.4f, cr * 0.78f, cg * 0.78f, cb * 0.78f, custom)
                addQuad(mat, x1o, y1o, cz - hdUse, x1o, y1o, cz + hdUse, x0o, y0o, cz + hdUse, x0o, y0o, cz - hdUse, 0f, 0f, 0.5f, 0.4f, cr * 1.02f, cg * 1.02f, cb * 1.02f, custom)
                if (isKey && frontOnlySign == 0f) {
                    addQuad(mat, x0i, y0i, cz - hdUse, x0o, y0o, cz - hdUse, x0o, y0o, cz + hdUse, x0i, y0i, cz + hdUse, 0f, 0f, 0.4f, 0.4f, cr * 0.92f, cg * 0.92f, cb * 0.92f, custom)
                    addQuad(mat, x1i, y1i, cz + hdUse, x1o, y1o, cz + hdUse, x1o, y1o, cz - hdUse, x1i, y1i, cz - hdUse, 0f, 0f, 0.4f, 0.4f, cr * 0.92f, cg * 0.92f, cb * 0.92f, custom)
                }
            }
        }

        /** True Radial Semicircular Voussoir Arch facing +X or -X (in ZY plane at cx). */
        fun addRadialArchX(
            cx: Float, ySpring: Float, cz: Float,
            innerR: Float, outerR: Float, depth: Float,
            segs: Int = 10,
            mat: MatId = MatId.STONE_LIGHT,
            custom: CustomWorldMat = CustomWorldMat.PALACE_LIMESTONE,
            r: Float = 0.94f, g: Float = 0.92f, b: Float = 0.86f,
            frontOnlySign: Float = 0f
        ) {
            val hd = depth * 0.5f
            for (i in 0 until segs) {
                val a0 = PI.toFloat() * i / segs
                val a1 = PI.toFloat() * (i + 1) / segs
                val isKey = (i == segs / 2 || i == segs / 2 - 1) && (segs % 2 == 0) || (i == segs / 2)
                val rOut = if (isKey) outerR + 0.14f else outerR
                val hdUse = if (isKey) hd + 0.07f else hd
                val shade = if (isKey) 1.04f else if (i % 2 == 0) 0.98f else 0.91f
                val cr = (r * shade).coerceAtMost(1f); val cg = (g * shade).coerceAtMost(1f); val cb = (b * shade).coerceAtMost(1f)
                val z0i = cz + cos(a0) * innerR; val y0i = ySpring + sin(a0) * innerR
                val z1i = cz + cos(a1) * innerR; val y1i = ySpring + sin(a1) * innerR
                val z0o = cz + cos(a0) * rOut; val y0o = ySpring + sin(a0) * rOut
                val z1o = cz + cos(a1) * rOut; val y1o = ySpring + sin(a1) * rOut
                if (frontOnlySign >= 0f) {
                    addQuad(mat, cx + hdUse, y0i, z0i, cx + hdUse, y1i, z1i, cx + hdUse, y1o, z1o, cx + hdUse, y0o, z0o, 0f, 0f, 0.5f, 0.5f, cr, cg, cb, custom)
                }
                if (frontOnlySign <= 0f) {
                    addQuad(mat, cx - hdUse, y1i, z1i, cx - hdUse, y0i, z0i, cx - hdUse, y0o, z0o, cx - hdUse, y1o, z1o, 0f, 0f, 0.5f, 0.5f, cr * 0.90f, cg * 0.90f, cb * 0.90f, custom)
                }
                addQuad(mat, cx - hdUse, y0i, z0i, cx - hdUse, y1i, z1i, cx + hdUse, y1i, z1i, cx + hdUse, y0i, z0i, 0f, 0f, 0.5f, 0.4f, cr * 0.78f, cg * 0.78f, cb * 0.78f, custom)
                addQuad(mat, cx - hdUse, y1o, z1o, cx - hdUse, y0o, z0o, cx + hdUse, y0o, z0o, cx + hdUse, y1o, z1o, 0f, 0f, 0.5f, 0.4f, cr * 1.02f, cg * 1.02f, cb * 1.02f, custom)
                if (isKey && frontOnlySign == 0f) {
                    addQuad(mat, cx - hdUse, y0i, z0i, cx + hdUse, y0i, z0i, cx + hdUse, y0o, z0o, cx - hdUse, y0o, z0o, 0f, 0f, 0.4f, 0.4f, cr * 0.92f, cg * 0.92f, cb * 0.92f, custom)
                    addQuad(mat, cx + hdUse, y1i, z1i, cx - hdUse, y1i, z1i, cx - hdUse, y1o, z1o, cx + hdUse, y1o, z1o, 0f, 0f, 0.4f, 0.4f, cr * 0.92f, cg * 0.92f, cb * 0.92f, custom)
                }
            }
        }

        /** Alternating long-and-short rusticated limestone corner quoins rising vertically at a wall corner. */
        fun addCornerQuoins(cx: Float, cz: Float, y0: Float, y1: Float, dirX: Float, dirZ: Float, courseH: Float = 0.84f) {
            var y = y0
            var idx = 0
            while (y < y1 - 0.15f) {
                val h = minOf(courseH - 0.07f, y1 - y)
                val longX = if (idx % 2 == 0) 0.82f else 0.46f
                val longZ = if (idx % 2 == 0) 0.46f else 0.82f
                val xMin = minOf(cx, cx + dirX * longX) - 0.07f
                val xMax = maxOf(cx, cx + dirX * longX) + 0.07f
                val zMin = minOf(cz, cz + dirZ * longZ) - 0.07f
                val zMax = maxOf(cz, cz + dirZ * longZ) + 0.07f
                val shade = if (idx % 2 == 0) 0.96f else 0.91f
                addBox(MatId.STONE_LIGHT, xMin, y, zMin, xMax, y + h, zMax, shade, shade * 0.98f, shade * 0.92f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
                y += courseH
                idx++
            }
        }

        /** Recessed Victorian Multi-Pane Arched Industrial Sash Window facing +Z or -Z. */
        fun addArchedWindowZ(cx: Float, yBot: Float, zFace: Float, faceSign: Float, width: Float = 1.92f, height: Float = 2.45f) {
            val hw = width * 0.5f
            val archR = hw
            val ySpring = yBot + height - archR
            val zOut = zFace + faceSign * 0.16f
            val zMin = minOf(zFace, zOut); val zMax = maxOf(zFace, zOut)
            // Projecting dressed limestone sill, jamb piers & 6-voussoir semicircular arch crown
            addBox(MatId.STONE_LIGHT, cx - hw - 0.22f, yBot - 0.16f, zMin - 0.04f, cx + hw + 0.22f, yBot + 0.04f, zMax + 0.04f, 0.95f, 0.93f, 0.87f, 0.6f, CustomWorldMat.PALACE_LIMESTONE)
            addBox(MatId.STONE_LIGHT, cx - hw - 0.18f, yBot, zMin, cx - hw + 0.04f, ySpring, zMax, 0.92f, 0.90f, 0.84f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            addBox(MatId.STONE_LIGHT, cx + hw - 0.04f, yBot, zMin, cx + hw + 0.18f, ySpring, zMax, 0.92f, 0.90f, 0.84f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            addRadialArchZ(cx, ySpring, zFace + faceSign * 0.08f, archR - 0.02f, archR + 0.24f, 0.20f, segs = 6, frontOnlySign = faceSign)
            // Warm glowing amber window pane (single outward quad + 6-tri arched fanlight)
            val zFan = zFace + faceSign * 0.07f
            if (faceSign > 0f) {
                addQuad(MatId.CANVAS_COLOR, cx - hw + 0.04f, yBot + 0.04f, zFan, cx + hw - 0.04f, yBot + 0.04f, zFan, cx + hw - 0.04f, ySpring + 0.02f, zFan, cx - hw + 0.04f, ySpring + 0.02f, zFan, 0f, 0f, 1f, 1f, 0.96f, 0.86f, 0.58f)
            } else {
                addQuad(MatId.CANVAS_COLOR, cx + hw - 0.04f, yBot + 0.04f, zFan, cx - hw + 0.04f, yBot + 0.04f, zFan, cx - hw + 0.04f, ySpring + 0.02f, zFan, cx + hw - 0.04f, ySpring + 0.02f, zFan, 0f, 0f, 1f, 1f, 0.92f, 0.83f, 0.56f)
            }
            val fanSegs = 6
            for (i in 0 until fanSegs) {
                val a0 = PI.toFloat() * i / fanSegs
                val a1 = PI.toFloat() * (i + 1) / fanSegs
                val x0 = cx + cos(a0) * (archR - 0.04f); val y0 = ySpring + sin(a0) * (archR - 0.04f)
                val x1 = cx + cos(a1) * (archR - 0.04f); val y1 = ySpring + sin(a1) * (archR - 0.04f)
                if (faceSign > 0f) {
                    addTri(MatId.CANVAS_COLOR, cx, ySpring, zFan, x0, y0, zFan, x1, y1, zFan, 0.5f, 0.5f, 1f, 0.5f, 0.5f, 1f, 0.98f, 0.89f, 0.62f)
                } else {
                    addTri(MatId.CANVAS_COLOR, cx, ySpring, zFan, x1, y1, zFan, x0, y0, zFan, 0.5f, 0.5f, 1f, 0.5f, 0.5f, 1f, 0.94f, 0.85f, 0.58f)
                }
            }
            // Crisp dark cast-iron Victorian industrial mullions & transoms (outward relief quads)
            val zM = zFace + faceSign * 0.11f
            fun addBarZ(x0: Float, y0: Float, x1: Float, y1: Float) {
                if (faceSign > 0f) {
                    addQuad(MatId.CANVAS_COLOR, x0, y0, zM, x1, y0, zM, x1, y1, zM, x0, y1, zM, 0f, 0f, 0.5f, 0.5f, 0.18f, 0.20f, 0.24f, CustomWorldMat.SMELTER_IRON)
                } else {
                    addQuad(MatId.CANVAS_COLOR, x1, y0, zM, x0, y0, zM, x0, y1, zM, x1, y1, zM, 0f, 0f, 0.5f, 0.5f, 0.18f, 0.20f, 0.24f, CustomWorldMat.SMELTER_IRON)
                }
            }
            addBarZ(cx - hw * 0.34f - 0.04f, yBot + 0.04f, cx - hw * 0.34f + 0.04f, ySpring + archR * 0.86f)
            addBarZ(cx + hw * 0.34f - 0.04f, yBot + 0.04f, cx + hw * 0.34f + 0.04f, ySpring + archR * 0.86f)
            val transY1 = yBot + (ySpring - yBot) * 0.50f
            addBarZ(cx - hw + 0.02f, transY1 - 0.04f, cx + hw - 0.02f, transY1 + 0.04f)
            addBarZ(cx - hw + 0.02f, ySpring - 0.045f, cx + hw - 0.02f, ySpring + 0.045f)
        }

        /** Recessed Victorian Multi-Pane Arched Industrial Sash Window facing +X or -X. */
        fun addArchedWindowX(xFace: Float, yBot: Float, cz: Float, faceSign: Float, width: Float = 1.85f, height: Float = 2.30f) {
            val hw = width * 0.5f
            val archR = hw
            val ySpring = yBot + height - archR
            val xOut = xFace + faceSign * 0.16f
            val xMin = minOf(xFace, xOut); val xMax = maxOf(xFace, xOut)
            addBox(MatId.STONE_LIGHT, xMin - 0.04f, yBot - 0.16f, cz - hw - 0.22f, xMax + 0.04f, yBot + 0.04f, cz + hw + 0.22f, 0.95f, 0.93f, 0.87f, 0.6f, CustomWorldMat.PALACE_LIMESTONE)
            addBox(MatId.STONE_LIGHT, xMin, yBot, cz - hw - 0.18f, xMax, ySpring, cz - hw + 0.04f, 0.92f, 0.90f, 0.84f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            addBox(MatId.STONE_LIGHT, xMin, yBot, cz + hw - 0.04f, xMax, ySpring, cz + hw + 0.18f, 0.92f, 0.90f, 0.84f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            addRadialArchX(xFace + faceSign * 0.08f, ySpring, cz, archR - 0.02f, archR + 0.24f, 0.20f, segs = 6, frontOnlySign = faceSign)
            val xFan = xFace + faceSign * 0.07f
            if (faceSign > 0f) {
                addQuad(MatId.CANVAS_COLOR, xFan, yBot + 0.04f, cz + hw - 0.04f, xFan, yBot + 0.04f, cz - hw + 0.04f, xFan, ySpring + 0.02f, cz - hw + 0.04f, xFan, ySpring + 0.02f, cz + hw - 0.04f, 0f, 0f, 1f, 1f, 0.96f, 0.86f, 0.58f)
            } else {
                addQuad(MatId.CANVAS_COLOR, xFan, yBot + 0.04f, cz - hw + 0.04f, xFan, yBot + 0.04f, cz + hw - 0.04f, xFan, ySpring + 0.02f, cz + hw - 0.04f, xFan, ySpring + 0.02f, cz - hw + 0.04f, 0f, 0f, 1f, 1f, 0.92f, 0.83f, 0.56f)
            }
            val fanSegs = 6
            for (i in 0 until fanSegs) {
                val a0 = PI.toFloat() * i / fanSegs
                val a1 = PI.toFloat() * (i + 1) / fanSegs
                val z0 = cz + cos(a0) * (archR - 0.04f); val y0 = ySpring + sin(a0) * (archR - 0.04f)
                val z1 = cz + cos(a1) * (archR - 0.04f); val y1 = ySpring + sin(a1) * (archR - 0.04f)
                if (faceSign > 0f) {
                    addTri(MatId.CANVAS_COLOR, xFan, ySpring, cz, xFan, y1, z1, xFan, y0, z0, 0.5f, 0.5f, 1f, 0.5f, 0.5f, 1f, 0.98f, 0.89f, 0.62f)
                } else {
                    addTri(MatId.CANVAS_COLOR, xFan, ySpring, cz, xFan, y0, z0, xFan, y1, z1, 0.5f, 0.5f, 1f, 0.5f, 0.5f, 1f, 0.94f, 0.85f, 0.58f)
                }
            }
            val xM = xFace + faceSign * 0.11f
            fun addBarX(z0: Float, y0: Float, z1: Float, y1: Float) {
                if (faceSign > 0f) {
                    addQuad(MatId.CANVAS_COLOR, xM, y0, z1, xM, y0, z0, xM, y1, z0, xM, y1, z1, 0f, 0f, 0.5f, 0.5f, 0.18f, 0.20f, 0.24f, CustomWorldMat.SMELTER_IRON)
                } else {
                    addQuad(MatId.CANVAS_COLOR, xM, y0, z0, xM, y0, z1, xM, y1, z1, xM, y1, z0, 0f, 0f, 0.5f, 0.5f, 0.18f, 0.20f, 0.24f, CustomWorldMat.SMELTER_IRON)
                }
            }
            addBarX(cz - hw * 0.34f - 0.04f, yBot + 0.04f, cz - hw * 0.34f + 0.04f, ySpring + archR * 0.86f)
            addBarX(cz + hw * 0.34f - 0.04f, yBot + 0.04f, cz + hw * 0.34f + 0.04f, ySpring + archR * 0.86f)
            val transY1 = yBot + (ySpring - yBot) * 0.50f
            addBarX(cz - hw + 0.02f, transY1 - 0.04f, cz + hw - 0.02f, transY1 + 0.04f)
            addBarX(cz - hw + 0.02f, ySpring - 0.045f, cz + hw - 0.02f, ySpring + 0.045f)
        }

        /** Circular 16-segment Gold-Bezel Illuminated Dispatch Clock Dial with 12 Roman ticks & tapered hands. */
        fun addCircularClockFace(cx: Float, cy: Float, cz: Float, radius: Float, axis: Int, faceSign: Float) {
            // axis: 0 = facing Z (+Z or -Z), 1 = facing X (+X or -X)
            val segs = 16
            val outerR = radius * 1.16f
            val bezelThick = 0.18f
            fun pt(r: Float, a: Float, off: Float): FloatArray = if (axis == 0) {
                floatArrayOf(cx + cos(a) * r, cy + sin(a) * r, cz + faceSign * off)
            } else {
                floatArrayOf(cx + faceSign * off, cy + sin(a) * r, cz + cos(a) * r)
            }
            // Illuminated ivory circular dial
            for (i in 0 until segs) {
                val a0 = i.toFloat() / segs * TWO_PI
                val a1 = (i + 1).toFloat() / segs * TWO_PI
                val c = pt(0f, 0f, 0.08f)
                val p0 = pt(radius, a0, 0.08f)
                val p1 = pt(radius, a1, 0.08f)
                if ((axis == 0 && faceSign > 0f) || (axis == 1 && faceSign < 0f)) {
                    addTri(MatId.CANVAS_COLOR, c[0], c[1], c[2], p0[0], p0[1], p0[2], p1[0], p1[1], p1[2], 0.5f, 0.5f, 1f, 0.5f, 0.5f, 1f, 0.99f, 0.96f, 0.86f)
                } else {
                    addTri(MatId.CANVAS_COLOR, c[0], c[1], c[2], p1[0], p1[1], p1[2], p0[0], p0[1], p0[2], 0.5f, 0.5f, 1f, 0.5f, 0.5f, 1f, 0.99f, 0.96f, 0.86f)
                }
                // Molded gilded brass outer bezel ring
                val bi0 = pt(radius * 0.96f, a0, bezelThick)
                val bi1 = pt(radius * 0.96f, a1, bezelThick)
                val bo0 = pt(outerR, a0, bezelThick)
                val bo1 = pt(outerR, a1, bezelThick)
                val bo0b = pt(outerR, a0, 0f)
                val bo1b = pt(outerR, a1, 0f)
                if ((axis == 0 && faceSign > 0f) || (axis == 1 && faceSign < 0f)) {
                    addQuad(MatId.CANVAS_COLOR, bi0[0], bi0[1], bi0[2], bo0[0], bo0[1], bo0[2], bo1[0], bo1[1], bo1[2], bi1[0], bi1[1], bi1[2], 0f, 0f, 0.5f, 0.5f, 0.96f, 0.80f, 0.30f, CustomWorldMat.PALACE_GOLD)
                    addQuad(MatId.CANVAS_COLOR, bo0b[0], bo0b[1], bo0b[2], bo1b[0], bo1b[1], bo1b[2], bo1[0], bo1[1], bo1[2], bo0[0], bo0[1], bo0[2], 0f, 0f, 0.5f, 0.5f, 0.84f, 0.68f, 0.24f, CustomWorldMat.PALACE_GOLD)
                } else {
                    addQuad(MatId.CANVAS_COLOR, bi1[0], bi1[1], bi1[2], bo1[0], bo1[1], bo1[2], bo0[0], bo0[1], bo0[2], bi0[0], bi0[1], bi0[2], 0f, 0f, 0.5f, 0.5f, 0.96f, 0.80f, 0.30f, CustomWorldMat.PALACE_GOLD)
                    addQuad(MatId.CANVAS_COLOR, bo1b[0], bo1b[1], bo1b[2], bo0b[0], bo0b[1], bo0b[2], bo0[0], bo0[1], bo0[2], bo1[0], bo1[1], bo1[2], 0f, 0f, 0.5f, 0.5f, 0.84f, 0.68f, 0.24f, CustomWorldMat.PALACE_GOLD)
                }
            }
            // 12 radial gilded Roman-hour ticks around dial
            for (h in 0 until 12) {
                val a = h * (TWO_PI / 12f)
                val rIn = if (h % 3 == 0) radius * 0.68f else radius * 0.78f
                val p0 = pt(rIn, a, 0.13f)
                val p1 = pt(radius * 0.92f, a, 0.13f)
                val rad = if (h % 3 == 0) 0.048f else 0.030f
                addBeam(MatId.CANVAS_COLOR, p0[0], p0[1], p0[2], p1[0], p1[1], p1[2], rad, rad, 4, 0.22f, 0.20f, 0.18f, CustomWorldMat.SMELTER_IRON)
            }
            // Tapered hour hand (10 o'clock) & minute hand (2 o'clock) + central brass boss
            val ctr = pt(0f, 0f, 0.17f)
            val hrTip = pt(radius * 0.56f, (PI * 0.82).toFloat(), 0.17f)
            val minTip = pt(radius * 0.80f, (PI * 0.20).toFloat(), 0.19f)
            addBeam(MatId.CANVAS_COLOR, ctr[0], ctr[1], ctr[2], hrTip[0], hrTip[1], hrTip[2], 0.062f, 0.022f, 4, 0.14f, 0.14f, 0.18f, CustomWorldMat.SMELTER_IRON)
            addBeam(MatId.CANVAS_COLOR, ctr[0], ctr[1], ctr[2], minTip[0], minTip[1], minTip[2], 0.048f, 0.018f, 4, 0.14f, 0.14f, 0.18f, CustomWorldMat.SMELTER_IRON)
            addSphere(MatId.CANVAS_COLOR, ctr[0], ctr[1], ctr[2], 0.12f, 0.12f, 0.12f, 4, 6, 0.96f, 0.80f, 0.30f, CustomWorldMat.PALACE_GOLD)
        }

        /** Precision wood-framed banded crate with perimeter timber battens & iron strapping band. */
        fun addCrate(cx: Float, y0: Float, cz: Float, w: Float, h: Float, d: Float, r: Float = 0.86f, g: Float = 0.72f, b: Float = 0.50f) {
            val hw = w * 0.5f; val hd = d * 0.5f
            addBox(MatId.TIMBER_BARN, cx - hw, y0, cz - hd, cx + hw, y0 + h, cz + hd, r, g, b, 0.9f)
            addBox(MatId.TIMBER_DARK, cx - hw - 0.03f, y0 + h * 0.16f, cz - hd - 0.03f, cx + hw + 0.03f, y0 + h * 0.26f, cz + hd + 0.03f, 0.48f, 0.35f, 0.22f)
            addBox(MatId.TIMBER_DARK, cx - hw - 0.03f, y0 + h * 0.74f, cz - hd - 0.03f, cx + hw + 0.03f, y0 + h * 0.84f, cz + hd + 0.03f, 0.48f, 0.35f, 0.22f)
            addBox(MatId.CANVAS_COLOR, cx - hw - 0.035f, y0 + h * 0.47f, cz - hd - 0.035f, cx + hw + 0.035f, y0 + h * 0.53f, cz + hd + 0.035f, 0.22f, 0.24f, 0.28f, 0.5f, CustomWorldMat.SMELTER_IRON)
        }

        /** Sculpted coopered oak hogshead barrel with 3 riveted iron hoops & recessed chime rim. */
        fun addBarrel(cx: Float, y0: Float, cz: Float, rad: Float = 0.42f, h: Float = 1.05f) {
            addCylinder(MatId.TIMBER_BARN, cx, y0, cz, rad * 0.84f, rad, h * 0.5f, 8, 0.78f, 0.58f, 0.38f, capTop = false)
            addCylinder(MatId.TIMBER_BARN, cx, y0 + h * 0.5f, cz, rad, rad * 0.84f, h * 0.5f, 8, 0.76f, 0.56f, 0.36f, capTop = true)
            for (hf in floatArrayOf(0.14f, 0.46f, 0.80f)) {
                val rH = if (hf == 0.46f) rad * 1.01f else rad * 0.94f
                addCylinder(MatId.CANVAS_COLOR, cx, y0 + h * hf, cz, rH, rH, 0.065f, 8, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON, capTop = false)
            }
        }

        /** Plump tied burlap coffee/grain sack. */
        fun addGrainSack(cx: Float, y0: Float, cz: Float, rad: Float = 0.40f, h: Float = 0.76f) {
            addCylinder(MatId.CANVAS_COLOR, cx, y0, cz, rad, rad * 0.76f, h * 0.80f, 6, 0.84f, 0.76f, 0.60f, capTop = true)
            addCylinder(MatId.CANVAS_COLOR, cx, y0 + h * 0.76f, cz, rad * 0.26f, rad * 0.46f, h * 0.24f, 6, 0.80f, 0.72f, 0.56f, capTop = true)
            addCylinder(MatId.TIMBER_DARK, cx, y0 + h * 0.74f, cz, rad * 0.30f, rad * 0.30f, 0.05f, 6, 0.54f, 0.38f, 0.22f, capTop = false)
        }

        /** Horizontal-axis iron-rimmed spoked wheel (axis along X if axisAlongX=true, else along Z). */
        fun addSpokedWheel(cx: Float, cy: Float, cz: Float, radius: Float, thickness: Float, spokes: Int = 8, axisAlongX: Boolean = true, isRailWheel: Boolean = false) {
            val innerR = radius * (if (isRailWheel) 0.76f else 0.84f)
            val halfT = thickness * 0.5f
            val tireMat = CustomWorldMat.SMELTER_IRON
            val spokeMat = if (isRailWheel) MatId.CANVAS_COLOR else MatId.TIMBER_BARN
            val spokeCustom = if (isRailWheel) CustomWorldMat.SMELTER_IRON else CustomWorldMat.NONE
            val sr = if (isRailWheel) 0.26f else 0.86f
            val sg = if (isRailWheel) 0.28f else 0.72f
            val sb = if (isRailWheel) 0.32f else 0.54f
            // Hub
            if (axisAlongX) {
                addBeam(spokeMat, cx - halfT * 1.45f, cy, cz, cx + halfT * 1.45f, cy, cz, radius * 0.22f, radius * 0.22f, 6, sr, sg, sb, spokeCustom, capEnds = true)
            } else {
                addBeam(spokeMat, cx, cy, cz - halfT * 1.45f, cx, cy, cz + halfT * 1.45f, radius * 0.22f, radius * 0.22f, 6, sr, sg, sb, spokeCustom, capEnds = true)
            }
            val rimSegs = 10
            for (i in 0 until rimSegs) {
                val a0 = i.toFloat() / rimSegs * TWO_PI
                val a1 = (i + 1).toFloat() / rimSegs * TWO_PI
                val c0 = cos(a0); val s0 = sin(a0)
                val c1 = cos(a1); val s1 = sin(a1)
                if (axisAlongX) {
                    val y0 = cy + s0 * radius; val z0 = cz + c0 * radius
                    val y1 = cy + s1 * radius; val z1 = cz + c1 * radius
                    val iy0 = cy + s0 * innerR; val iz0 = cz + c0 * innerR
                    val iy1 = cy + s1 * innerR; val iz1 = cz + c1 * innerR
                    addQuad(MatId.CANVAS_COLOR, cx - halfT, y0, z0, cx + halfT, y0, z0, cx + halfT, y1, z1, cx - halfT, y1, z1, 0f, 0f, 1f, 1f, 0.22f, 0.24f, 0.28f, tireMat)
                    addQuad(spokeMat, cx + halfT, iy0, iz0, cx + halfT, y0, z0, cx + halfT, y1, z1, cx + halfT, iy1, iz1, 0f, 0f, 1f, 1f, sr, sg, sb, spokeCustom)
                    addQuad(spokeMat, cx - halfT, y0, z0, cx - halfT, iy0, iz0, cx - halfT, iy1, iz1, cx - halfT, y1, z1, 0f, 0f, 1f, 1f, sr * 0.90f, sg * 0.90f, sb * 0.90f, spokeCustom)
                } else {
                    val x0 = cx + c0 * radius; val y0 = cy + s0 * radius
                    val x1 = cx + c1 * radius; val y1 = cy + s1 * radius
                    val ix0 = cx + c0 * innerR; val iy0 = cy + s0 * innerR
                    val ix1 = cx + c1 * innerR; val iy1 = cy + s1 * innerR
                    addQuad(MatId.CANVAS_COLOR, x0, y0, cz - halfT, x1, y1, cz - halfT, x1, y1, cz + halfT, x0, y0, cz + halfT, 0f, 0f, 1f, 1f, 0.22f, 0.24f, 0.28f, tireMat)
                    addQuad(spokeMat, ix0, iy0, cz + halfT, x0, y0, cz + halfT, x1, y1, cz + halfT, ix1, iy1, cz + halfT, 0f, 0f, 1f, 1f, sr, sg, sb, spokeCustom)
                    addQuad(spokeMat, x0, y0, cz - halfT, ix0, iy0, cz - halfT, ix1, iy1, cz - halfT, x1, y1, cz - halfT, 0f, 0f, 1f, 1f, sr * 0.90f, sg * 0.90f, sb * 0.90f, spokeCustom)
                }
            }
            for (s in 0 until spokes) {
                val ang = s.toFloat() / spokes * TWO_PI
                if (axisAlongX) {
                    addBeam(spokeMat, cx, cy, cz, cx, cy + sin(ang) * innerR, cz + cos(ang) * innerR, radius * 0.055f, radius * 0.045f, 4, sr, sg, sb, spokeCustom)
                } else {
                    addBeam(spokeMat, cx, cy, cz, cx + cos(ang) * innerR, cy + sin(ang) * innerR, cz, radius * 0.055f, radius * 0.045f, 4, sr, sg, sb, spokeCustom)
                }
            }
        }

        /** Victorian wrought-iron courtyard gas-lamp standard with hexagonal glowing lantern head. */
        fun addGasLamp(lx: Float, lz: Float, height: Float = 3.85f) {
            val y0 = gy(lx, lz)
            addCylinder(MatId.STONE_LIGHT, lx, y0 - 0.05f, lz, 0.36f, 0.28f, 0.42f, 8, 0.88f, 0.86f, 0.80f, CustomWorldMat.PALACE_LIMESTONE)
            addCylinder(MatId.CANVAS_COLOR, lx, y0 + 0.36f, lz, 0.14f, 0.075f, height - 0.72f, 8, 0.20f, 0.22f, 0.26f, CustomWorldMat.SMELTER_IRON)
            // Crossbar ladder rest
            addBeam(MatId.CANVAS_COLOR, lx - 0.36f, y0 + height - 0.65f, lz, lx + 0.36f, y0 + height - 0.65f, lz, 0.03f, 0.03f, 4, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON)
            // Glowing lantern glass cage & copper cap
            addCylinder(MatId.CANVAS_COLOR, lx, y0 + height - 0.38f, lz, 0.18f, 0.26f, 0.52f, 6, 1.00f, 0.90f, 0.54f)
            addCylinder(MatId.ROOF_COPPER, lx, y0 + height + 0.14f, lz, 0.32f, 0.04f, 0.26f, 6, 0.34f, 0.64f, 0.54f)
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

        fun build(): WorldWarehouseData {
            for (b in buckets) {
                if (b.idxCount > 0) finishedChunks.add(toChunk(b))
            }
            buckets.clear()
            return WorldWarehouseData(
                matChunks = finishedChunks,
                shadowVerts = shadowArr.copyOf(shadowSize),
                waterVerts = FloatArray(0)
            )
        }
    }

    fun buildLargeWarehouse(): WorldWarehouseData {
        val mb = LargeWarehouseMeshBuilder(WorldGeography.LARGE_WAREHOUSE_X, WorldGeography.LARGE_WAREHOUSE_Z)

        // 1. Photorealistic Cobblestone Plaza, Dressed Limestone Haulage Lanes & Cast-Iron Rail Yard
        buildCobblestonePlazaAndRailYard(mb)

        // 2. Monumental 3-Story Imperial Brick & Limestone Main Depot Hall, Glazed Skylight Atrium & Clock Tower
        buildImperialMainHallAndClockTower(mb)

        // 3. Twin Projecting 2-Story Side Wing Halls (West Rail Cargo Wing & East Customs Tally Wing)
        WorldLargeWarehouseDetails.buildTwinSideWingHalls(mb)

        // 4. Twin Riveted Lattice Steam-Winch Jib Cranes, 10-Spoke Freight Drays, Weighbridge & Cargo Pyramids
        WorldLargeWarehouseDetails.buildSteamCranesDraysAndCargoYard(mb)

        // 5. Monumental Imperial Brick & Wrought-Iron Perimeter Walls, Arched Gatehouses, Gas Lamps & Corner Oaks
        WorldLargeWarehouseDetails.buildImperialWallsGatehousesAndTrees(mb)

        return mb.build()
    }

    // =========================================================================
    // 1. COBBLESTONE LOGISTICS PLAZA, CAST-IRON TURNTABLE & RAIL FREIGHT YARD
    // =========================================================================
    private fun buildCobblestonePlazaAndRailYard(mb: LargeWarehouseMeshBuilder) {
        // Fan-laid European cobblestone logistics square (45m x 37m) — zero green-border DIRT_ROAD!
        mb.addTerrainPatch(
            MatId.STONE_LIGHT, CustomWorldMat.MARKET_COBBLESTONE,
            -22.4f, -18.4f, 22.4f, 18.4f, 14, 12, 0.044f, 0.24f,
            0.91f, 0.89f, 0.85f
        )
        // Dressed limestone grand central logistics promenade & loading apron
        mb.addTerrainPatch(
            MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE,
            -11.2f, -1.2f, 11.2f, 12.2f, 8, 6, 0.062f, 0.28f,
            0.94f, 0.92f, 0.88f
        )
        // Ashlar wagon haulage avenues leading cleanly to West Triumphal Gate & North Highway Gate
        mb.addTerrainPatch(
            MatId.STONE_LIGHT, CustomWorldMat.FORTRESS_ASHLAR,
            -22.2f, -2.6f, -11.0f, 2.8f, 5, 3, 0.060f, 0.28f,
            0.88f, 0.86f, 0.82f
        )
        mb.addTerrainPatch(
            MatId.STONE_LIGHT, CustomWorldMat.FORTRESS_ASHLAR,
            -3.2f, -18.2f, 3.2f, -13.4f, 3, 3, 0.060f, 0.28f,
            0.88f, 0.86f, 0.82f
        )
        // Contrasting dark basalt avenue border runner strips framing the central plaza!
        for (s in floatArrayOf(-1f, 1f)) {
            mb.addTerrainPatch(MatId.STONE_LIGHT, CustomWorldMat.MARKET_COBBLESTONE, s * 11.1f - 0.22f, -1.2f, s * 11.1f + 0.22f, 12.2f, 1, 6, 0.068f, 0.35f, 0.56f, 0.58f, 0.62f)
        }
        mb.addTerrainPatch(MatId.STONE_LIGHT, CustomWorldMat.MARKET_COBBLESTONE, -11.2f, 12.0f, 11.2f, 12.45f, 6, 1, 0.068f, 0.35f, 0.56f, 0.58f, 0.62f)

        // Ballasted crushed-stone railbed strip across the courtyard between the Twin Side Wings (z = 4.8)
        val railZ = 4.8f
        mb.addTerrainPatch(
            MatId.STONE_LIGHT, CustomWorldMat.FORTRESS_ASHLAR,
            -11.6f, railZ - 1.25f, 11.6f, railZ + 1.25f, 8, 2, 0.070f, 0.38f,
            0.66f, 0.64f, 0.62f
        )
        // Central Radial-Spoked Cast-Iron Railway Turntable at (0, 4.8)!
        val ttY = mb.gy(0f, railZ)
        mb.addCylinder(MatId.STONE_LIGHT, 0f, ttY + 0.04f, railZ, 2.38f, 2.32f, 0.09f, 20, 0.82f, 0.80f, 0.76f, CustomWorldMat.FORTRESS_ASHLAR)
        mb.addCylinder(MatId.CANVAS_COLOR, 0f, ttY + 0.11f, railZ, 2.02f, 2.02f, 0.055f, 20, 0.24f, 0.26f, 0.30f, CustomWorldMat.SMELTER_IRON)
        mb.addCylinder(MatId.STONE_LIGHT, 0f, ttY + 0.13f, railZ, 1.82f, 1.82f, 0.045f, 20, 0.88f, 0.86f, 0.82f, CustomWorldMat.RALLY_PARADE_MOSAIC)
        for (k in 0 until 4) {
            val a = k * (PI.toFloat() * 0.25f)
            val cs = cos(a); val sn = sin(a)
            mb.addBeam(MatId.CANVAS_COLOR, -cs * 1.92f, ttY + 0.18f, railZ - sn * 1.92f, cs * 1.92f, ttY + 0.18f, railZ + sn * 1.92f, 0.048f, 0.048f, 4, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON)
        }
        mb.addCylinder(MatId.CANVAS_COLOR, 0f, ttY + 0.16f, railZ, 0.44f, 0.38f, 0.06f, 12, 0.94f, 0.76f, 0.28f, CustomWorldMat.PALACE_GOLD)

        // Oak crosstie sleepers & twin forged-iron rails running cleanly into West & East Side Wing rail arches!
        fun buildRailSpanX(xStart: Float, xEnd: Float) {
            var tx = xStart
            while (tx <= xEnd) {
                val ty = mb.gy(tx, railZ)
                mb.addBox(MatId.TIMBER_DARK, tx - 0.12f, ty + 0.06f, railZ - 1.04f, tx + 0.12f, ty + 0.14f, railZ + 1.04f, 0.42f, 0.30f, 0.20f)
                // Forged iron rail tie-plates
                for (rzOff in floatArrayOf(-0.66f, 0.66f)) {
                    mb.addBox(MatId.CANVAS_COLOR, tx - 0.10f, ty + 0.14f, railZ + rzOff - 0.09f, tx + 0.10f, ty + 0.165f, railZ + rzOff + 0.09f, 0.24f, 0.26f, 0.30f, 0.5f, CustomWorldMat.SMELTER_IRON)
                }
                tx += 0.88f
            }
            for (rzOff in floatArrayOf(-0.66f, 0.66f)) {
                val yL = mb.gy(xStart, railZ + rzOff) + 0.19f
                val yR = mb.gy(xEnd, railZ + rzOff) + 0.19f
                mb.addBeam(MatId.CANVAS_COLOR, xStart, yL, railZ + rzOff, xEnd, yR, railZ + rzOff, 0.048f, 0.048f, 6, 0.34f, 0.38f, 0.44f, CustomWorldMat.SMELTER_IRON)
            }
        }
        buildRailSpanX(-11.6f, -2.25f)
        buildRailSpanX(2.25f, 11.6f)
        // Turntable bridge rails across the center deck
        for (rzOff in floatArrayOf(-0.66f, 0.66f)) {
            mb.addBeam(MatId.CANVAS_COLOR, -2.18f, ttY + 0.21f, railZ + rzOff, 2.18f, ttY + 0.21f, railZ + rzOff, 0.048f, 0.048f, 6, 0.36f, 0.40f, 0.46f, CustomWorldMat.SMELTER_IRON)
        }
        // Short North spur stub leading from Turntable toward Main Hall Center Portal + Heavy Timber/Iron Buffer Stop!
        var nz = 2.45f
        while (nz >= 1.15f) {
            val ty = mb.gy(0f, nz)
            mb.addBox(MatId.TIMBER_DARK, -1.02f, ty + 0.06f, nz - 0.11f, 1.02f, ty + 0.14f, nz + 0.11f, 0.42f, 0.30f, 0.20f)
            nz -= 0.62f
        }
        for (rxOff in floatArrayOf(-0.66f, 0.66f)) {
            mb.addBeam(MatId.CANVAS_COLOR, rxOff, mb.gy(rxOff, 2.55f) + 0.19f, 2.55f, rxOff, mb.gy(rxOff, 1.05f) + 0.19f, 1.05f, 0.048f, 0.048f, 6, 0.34f, 0.38f, 0.44f, CustomWorldMat.SMELTER_IRON)
        }
        // Victorian Semaphore Railway Signal Post right beside the turntable (-2.55, 2.95)
        val sigX = -2.55f; val sigZ = 2.95f; val sigY = mb.gy(sigX, sigZ)
        mb.addBox(MatId.STONE_LIGHT, sigX - 0.28f, sigY - 0.05f, sigZ - 0.28f, sigX + 0.28f, sigY + 0.34f, sigZ + 0.28f, 0.88f, 0.86f, 0.80f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        mb.addCylinder(MatId.CANVAS_COLOR, sigX, sigY + 0.34f, sigZ, 0.10f, 0.065f, 4.35f, 8, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON)
        // Red & white striped semaphore arm angled up ("line clear!") + glowing emerald signal lamp
        mb.addBeam(MatId.CANVAS_COLOR, sigX, sigY + 4.15f, sigZ, sigX + 1.15f, sigY + 4.55f, sigZ, 0.08f, 0.06f, 4, 0.84f, 0.20f, 0.18f)
        mb.addSphere(MatId.CANVAS_COLOR, sigX + 0.04f, sigY + 4.22f, sigZ + 0.16f, 0.12f, 0.12f, 0.12f, 4, 6, 0.30f, 0.94f, 0.44f)
        mb.addCylinder(MatId.CANVAS_COLOR, sigX, sigY + 4.68f, sigZ, 0.07f, 0.015f, 0.36f, 6, 0.94f, 0.78f, 0.28f, CustomWorldMat.PALACE_GOLD)

        // 2 MUSEUM-GRADE 4-WHEELED STEEL-CHASSIS FREIGHT FLATCARS (strictly inside worker loops: -4.2 and +4.8!)
        for (carIdx in 0..1) {
            val fcx = if (carIdx == 0) -4.2f else 4.8f
            val fcy = mb.gy(fcx, railZ) + 0.18f
            mb.addShadowBlob(fcx, railZ, 2.35f, 1.35f)
            // 4 Properly oriented horizontal-axle flanged spoked cast-iron rail wheels!
            for (wx in floatArrayOf(fcx - 1.38f, fcx + 1.38f)) {
                for (wz in floatArrayOf(railZ - 0.66f, railZ + 0.66f)) {
                    mb.addSpokedWheel(wx, fcy + 0.34f, wz, 0.34f, 0.12f, spokes = 6, axisAlongX = false, isRailWheel = true)
                }
                // Steel axle shaft + leaf-spring bogie journal boxes
                mb.addBeam(MatId.CANVAS_COLOR, wx, fcy + 0.34f, railZ - 0.80f, wx, fcy + 0.34f, railZ + 0.80f, 0.055f, 0.055f, 6, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON)
                for (wz in floatArrayOf(railZ - 0.82f, railZ + 0.82f)) {
                    mb.addBox(MatId.CANVAS_COLOR, wx - 0.18f, fcy + 0.22f, wz - 0.08f, wx + 0.18f, fcy + 0.50f, wz + 0.08f, 0.24f, 0.26f, 0.30f, 0.5f, CustomWorldMat.SMELTER_IRON)
                }
            }
            // Riveted steel chassis underframe + heavy plank oak flatbed + side stakes
            mb.addBox(MatId.CANVAS_COLOR, fcx - 2.15f, fcy + 0.52f, railZ - 1.02f, fcx + 2.15f, fcy + 0.74f, railZ + 1.02f, 0.24f, 0.26f, 0.30f, 0.5f, CustomWorldMat.SMELTER_IRON)
            mb.addBox(MatId.TIMBER_BARN, fcx - 2.10f, fcy + 0.74f, railZ - 0.96f, fcx + 2.10f, fcy + 0.90f, railZ + 0.96f, 0.76f, 0.60f, 0.42f)
            // Twin cast-iron end spring buffers & coupler chains at both ends
            for (endSign in floatArrayOf(-1f, 1f)) {
                val bx = fcx + endSign * 2.15f
                for (bzOff in floatArrayOf(-0.48f, 0.48f)) {
                    mb.addBeam(MatId.CANVAS_COLOR, bx, fcy + 0.64f, railZ + bzOff, bx + endSign * 0.26f, fcy + 0.64f, railZ + bzOff, 0.055f, 0.055f, 6, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON)
                    mb.addBeam(MatId.CANVAS_COLOR, bx + endSign * 0.25f, fcy + 0.64f, railZ + bzOff, bx + endSign * 0.31f, fcy + 0.64f, railZ + bzOff, 0.13f, 0.13f, 8, 0.30f, 0.32f, 0.36f, CustomWorldMat.SMELTER_IRON, capEnds = true)
                }
            }
            // Oak stake pockets along both sides
            for (sx in floatArrayOf(fcx - 1.75f, fcx - 0.58f, fcx + 0.58f, fcx + 1.75f)) {
                for (sz in floatArrayOf(railZ - 0.95f, railZ + 0.95f)) {
                    mb.addBox(MatId.TIMBER_DARK, sx - 0.06f, fcy + 0.74f, sz - 0.06f, sx + 0.06f, fcy + 1.62f, sz + 0.06f, 0.44f, 0.30f, 0.18f)
                }
            }
            if (carIdx == 0) {
                // Car 1 (West): Bound Imperial Trade Chests, Crimson/Gold Silk Bales & Gleaming Copper Ingots!
                mb.addCrate(fcx - 1.05f, fcy + 0.90f, railZ, 1.38f, 1.18f, 1.48f, 0.88f, 0.70f, 0.44f)
                mb.addCrate(fcx + 0.85f, fcy + 0.90f, railZ, 1.45f, 1.05f, 1.42f, 0.82f, 0.66f, 0.42f)
                mb.addCrate(fcx - 0.12f, fcy + 2.08f, railZ, 1.24f, 0.94f, 1.18f, 0.92f, 0.76f, 0.48f)
                // Royal crimson cloth bolt resting beside the top chest
                mb.addBeam(MatId.CANVAS_COLOR, fcx + 0.72f, fcy + 2.15f, railZ - 0.52f, fcx + 0.72f, fcy + 2.15f, railZ + 0.52f, 0.22f, 0.22f, 8, 0.76f, 0.16f, 0.18f, CustomWorldMat.RALLY_VELVET_DAMASK, capEnds = true)
            } else {
                // Car 2 (East): Banded Oak Hogshead Barrels in cradles + Royal-Blue Tarped Imperial Freight!
                for (bi in 0..2) {
                    mb.addBarrel(fcx - 1.35f + bi * 0.88f, fcy + 0.90f, railZ - 0.36f, 0.38f, 0.98f)
                }
                mb.addBarrel(fcx - 0.90f, fcy + 0.90f, railZ + 0.42f, 0.38f, 0.98f)
                // Tarped cargo crate lashed with diagonal rope straps
                mb.addBox(MatId.CANVAS_COLOR, fcx + 0.28f, fcy + 0.90f, railZ - 0.82f, fcx + 1.92f, fcy + 2.16f, railZ + 0.82f, 0.18f, 0.34f, 0.64f)
                mb.addHippedRoof(MatId.CANVAS_COLOR, fcx + 0.24f, fcx + 1.96f, railZ - 0.86f, railZ + 0.86f, fcy + 2.14f, fcy + 2.46f, 0.32f, 0.28f, 0.20f, 0.38f, 0.68f)
                mb.addBeam(MatId.TIMBER_DARK, fcx + 0.26f, fcy + 1.02f, railZ - 0.84f, fcx + 1.94f, fcy + 2.14f, railZ - 0.84f, 0.03f, 0.03f, 4, 0.76f, 0.66f, 0.46f)
                mb.addBeam(MatId.TIMBER_DARK, fcx + 0.26f, fcy + 1.02f, railZ + 0.84f, fcx + 1.94f, fcy + 2.14f, railZ + 0.84f, 0.03f, 0.03f, 4, 0.76f, 0.66f, 0.46f)
            }
        }
    }

    // =========================================================================
    // 2. MONUMENTAL 3-STORY IMPERIAL MAIN DEPOT HALL, GLAZED SKYLIGHT & CLOCK TOWER
    // =========================================================================
    private fun buildImperialMainHallAndClockTower(mb: LargeWarehouseMeshBuilder) {
        val hCz = -7.6f
        val hy = mb.gy(0f, hCz)
        val mainHalfW = 13.4f
        val mainHalfD = 6.2f
        val frontZ = hCz + mainHalfD   // -1.4f
        val backZ = hCz - mainHalfD    // -13.8f
        mb.addShadowBlob(0f, hCz, mainHalfW + 3.4f, mainHalfD + 3.2f)

        // Heavy rusticated limestone plinth + elevated freight loading dock (-1.4 .. +0.55) leaving z=1.2 clear for clerks!
        val plinthTop = hy + 1.28f
        mb.addBox(MatId.STONE_LIGHT, -mainHalfW - 0.48f, hy - 0.72f, backZ - 0.48f, mainHalfW + 0.48f, plinthTop, frontZ + 0.48f, 0.90f, 0.88f, 0.83f, 0.45f, CustomWorldMat.FORTRESS_ASHLAR)
        mb.addBox(MatId.STONE_LIGHT, -mainHalfW - 0.54f, plinthTop - 0.16f, backZ - 0.54f, mainHalfW + 0.54f, plinthTop + 0.08f, frontZ + 0.54f, 0.95f, 0.93f, 0.88f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        // Raised dressed-stone & oak-bumpered front freight loading dock (z = -1.4 .. +0.55)
        mb.addBox(MatId.STONE_LIGHT, -mainHalfW - 0.35f, hy - 0.35f, frontZ + 0.40f, mainHalfW + 0.35f, plinthTop + 0.04f, frontZ + 1.95f, 0.92f, 0.90f, 0.85f, 0.45f, CustomWorldMat.PALACE_LIMESTONE)
        // Heavy oak dock-bumper rail & wrought-iron bollards along the dock lip
        mb.addBox(MatId.TIMBER_DARK, -mainHalfW - 0.38f, plinthTop - 0.24f, frontZ + 1.92f, mainHalfW + 0.38f, plinthTop + 0.02f, frontZ + 2.08f, 0.44f, 0.30f, 0.18f)
        for (bx in floatArrayOf(-11.2f, -4.4f, 4.4f, 11.2f)) {
            mb.addCylinder(MatId.CANVAS_COLOR, bx, plinthTop + 0.04f, frontZ + 1.72f, 0.13f, 0.11f, 0.52f, 8, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON)
        }
        // Twin symmetrical dressed-stone dock stairways at x = ±10.6
        for (side in floatArrayOf(-1f, 1f)) {
            val sx = side * 10.6f
            for (step in 0 until 4) {
                val stepY = hy + (step + 1) * 0.30f
                val stepZ = frontZ + 1.95f + (3 - step) * 0.30f
                mb.addBox(MatId.STONE_LIGHT, sx - 1.15f, hy - 0.08f, stepZ, sx + 1.15f, stepY, stepZ + 0.34f, 0.92f, 0.90f, 0.84f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            }
        }

        // 3-Story Flemish-Bond Red Brick Main Hall (`MARKET_BRICK`) + Limestone Stringcourses & Dentil Cornice!
        val floor2Y = hy + 5.15f
        val floor3Y = hy + 8.65f
        val wallTop = hy + 12.15f
        mb.addBox(MatId.WALL_BRICK, -mainHalfW, plinthTop, backZ, mainHalfW, wallTop, frontZ, 0.96f, 0.86f, 0.80f, 0.38f, CustomWorldMat.MARKET_BRICK)

        // Alternating rusticated limestone corner quoins on all 4 corners!
        mb.addCornerQuoins(-mainHalfW, frontZ, plinthTop, wallTop, 1f, -1f)
        mb.addCornerQuoins(mainHalfW, frontZ, plinthTop, wallTop, -1f, -1f)
        mb.addCornerQuoins(-mainHalfW, backZ, plinthTop, wallTop, 1f, 1f)
        mb.addCornerQuoins(mainHalfW, backZ, plinthTop, wallTop, -1f, 1f)

        // Molded dressed limestone horizontal belt courses + grand projecting dentil entablature
        mb.addBox(MatId.STONE_LIGHT, -mainHalfW - 0.24f, floor2Y - 0.16f, backZ - 0.24f, mainHalfW + 0.24f, floor2Y + 0.22f, frontZ + 0.24f, 0.95f, 0.93f, 0.87f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        mb.addBox(MatId.STONE_LIGHT, -mainHalfW - 0.22f, floor3Y - 0.14f, backZ - 0.22f, mainHalfW + 0.22f, floor3Y + 0.18f, frontZ + 0.22f, 0.95f, 0.93f, 0.87f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        mb.addBox(MatId.STONE_LIGHT, -mainHalfW - 0.44f, wallTop - 0.26f, backZ - 0.44f, mainHalfW + 0.44f, wallTop + 0.36f, frontZ + 0.44f, 0.97f, 0.95f, 0.90f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        // Sculpted stone dentil corbel brackets under the front & rear grand cornice!
        var dx = -mainHalfW + 0.6f
        while (dx <= mainHalfW - 0.5f) {
            mb.addBox(MatId.STONE_LIGHT, dx - 0.14f, wallTop - 0.54f, frontZ, dx + 0.14f, wallTop - 0.24f, frontZ + 0.34f, 0.92f, 0.90f, 0.84f, 0.6f, CustomWorldMat.PALACE_LIMESTONE)
            mb.addBox(MatId.STONE_LIGHT, dx - 0.14f, wallTop - 0.54f, backZ - 0.34f, dx + 0.14f, wallTop - 0.24f, backZ, 0.88f, 0.86f, 0.80f, 0.6f, CustomWorldMat.PALACE_LIMESTONE)
            dx += 1.10f
        }

        // Rhythmic Engaged Brick-and-Limestone Structural Pilasters dividing the 6-bay facade + Iron Wall Tie-Plates!
        for (px in floatArrayOf(-8.8f, -4.4f, 4.4f, 8.8f)) {
            mb.addBox(MatId.WALL_BRICK, px - 0.46f, plinthTop, frontZ - 0.04f, px + 0.46f, wallTop - 0.25f, frontZ + 0.32f, 0.94f, 0.84f, 0.78f, 0.45f, CustomWorldMat.MARKET_BRICK)
            mb.addBox(MatId.WALL_BRICK, px - 0.46f, plinthTop, backZ - 0.32f, px + 0.46f, wallTop - 0.25f, backZ + 0.04f, 0.90f, 0.80f, 0.74f, 0.45f, CustomWorldMat.MARKET_BRICK)
            // Molded pilaster capitals & plinth bases
            mb.addBox(MatId.STONE_LIGHT, px - 0.54f, wallTop - 0.62f, frontZ - 0.04f, px + 0.54f, wallTop - 0.24f, frontZ + 0.42f, 0.96f, 0.94f, 0.88f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            mb.addBox(MatId.STONE_LIGHT, px - 0.54f, wallTop - 0.62f, backZ - 0.42f, px + 0.54f, wallTop - 0.24f, backZ + 0.04f, 0.92f, 0.90f, 0.84f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            // Cast-iron structural tie-rod anchor plates on 2nd & 3rd floors
            for (ty in floatArrayOf(floor2Y + 0.04f, floor3Y + 0.02f)) {
                mb.addBox(MatId.CANVAS_COLOR, px - 0.14f, ty - 0.28f, frontZ + 0.31f, px + 0.14f, ty + 0.28f, frontZ + 0.38f, 0.20f, 0.22f, 0.26f, 0.5f, CustomWorldMat.SMELTER_IRON)
            }
        }
        // Central Grand Frontispiece Pediment Framing the Dispatch Bay (x = -4.4..+4.4)!
        mb.addBox(MatId.STONE_LIGHT, -4.65f, wallTop + 0.34f, frontZ - 0.12f, 4.65f, wallTop + 1.38f, frontZ + 0.42f, 0.96f, 0.94f, 0.88f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        mb.addBox(MatId.CANVAS_COLOR, -3.15f, wallTop + 0.54f, frontZ + 0.38f, 3.15f, wallTop + 1.14f, frontZ + 0.50f, 0.92f, 0.76f, 0.28f, 0.5f, CustomWorldMat.PALACE_GOLD)
        // Sculpted gilded imperial warehouse crest medallion above the center pediment
        mb.addCylinder(MatId.STONE_LIGHT, 0f, wallTop + 1.36f, frontZ + 0.18f, 1.45f, 1.25f, 0.52f, 12, 0.96f, 0.94f, 0.88f, CustomWorldMat.PALACE_LIMESTONE)

        // TRIPLE GRAND 12-VOUSSOIR ARCHED FREIGHT PORTALS (x = -6.6, 0, +6.6)
        // with Iron-Studded Swung-Open Double Doors, Cantilevered Glazed Rain Canopies & Cargo!
        for (bx in floatArrayOf(-6.6f, 0f, 6.6f)) {
            val portalHalfW = 1.98f
            val ySpring = plinthTop + 1.88f
            // Dressed limestone portal jambs & impost caps
            mb.addBox(MatId.STONE_LIGHT, bx - portalHalfW - 0.42f, plinthTop, frontZ - 0.04f, bx - portalHalfW, ySpring, frontZ + 0.34f, 0.94f, 0.92f, 0.86f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            mb.addBox(MatId.STONE_LIGHT, bx + portalHalfW, plinthTop, frontZ - 0.04f, bx + portalHalfW + 0.42f, ySpring, frontZ + 0.34f, 0.94f, 0.92f, 0.86f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            mb.addBox(MatId.STONE_LIGHT, bx - portalHalfW - 0.52f, ySpring - 0.14f, frontZ - 0.06f, bx - portalHalfW + 0.06f, ySpring + 0.08f, frontZ + 0.42f, 0.97f, 0.95f, 0.89f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            mb.addBox(MatId.STONE_LIGHT, bx + portalHalfW - 0.06f, ySpring - 0.14f, frontZ - 0.06f, bx + portalHalfW + 0.52f, ySpring + 0.08f, frontZ + 0.42f, 0.97f, 0.95f, 0.89f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            // True 12-segment radial semicircular voussoir arch with keystone!
            mb.addRadialArchZ(bx, ySpring, frontZ + 0.14f, portalHalfW, portalHalfW + 0.48f, 0.38f, segs = 12)
            // Deep shadowy warehouse interior recess + arched fanlight dark backing
            mb.addBox(MatId.CANVAS_COLOR, bx - portalHalfW + 0.02f, plinthTop, frontZ - 0.04f, bx + portalHalfW - 0.02f, ySpring + 0.02f, frontZ + 0.08f, 0.12f, 0.10f, 0.09f)
            for (i in 0 until 10) {
                val a0 = PI.toFloat() * i / 10f
                val a1 = PI.toFloat() * (i + 1) / 10f
                mb.addTri(
                    MatId.CANVAS_COLOR,
                    bx, ySpring, frontZ + 0.08f,
                    bx + cos(a0) * (portalHalfW - 0.02f), ySpring + sin(a0) * (portalHalfW - 0.02f), frontZ + 0.08f,
                    bx + cos(a1) * (portalHalfW - 0.02f), ySpring + sin(a1) * (portalHalfW - 0.02f), frontZ + 0.08f,
                    0.5f, 0.5f, 1f, 0.5f, 0.5f, 1f, 0.12f, 0.10f, 0.09f
                )
            }
            // Twin iron-strapped dark-oak sliding cargo doors parted open at each portal jamb!
            for (ds in floatArrayOf(-1f, 1f)) {
                val dx0 = if (ds < 0f) bx - portalHalfW - 1.15f else bx + portalHalfW + 0.06f
                val dx1 = if (ds < 0f) bx - portalHalfW - 0.06f else bx + portalHalfW + 1.15f
                mb.addBox(MatId.TIMBER_BARN, dx0, plinthTop + 0.04f, frontZ + 0.28f, dx1, ySpring + 0.22f, frontZ + 0.42f, 0.54f, 0.36f, 0.22f)
                // Horizontal forged-iron strap hinges
                mb.addBox(MatId.CANVAS_COLOR, dx0 - 0.02f, plinthTop + 0.48f, frontZ + 0.41f, dx1 + 0.02f, plinthTop + 0.60f, frontZ + 0.46f, 0.20f, 0.22f, 0.26f, 0.5f, CustomWorldMat.SMELTER_IRON)
                mb.addBox(MatId.CANVAS_COLOR, dx0 - 0.02f, ySpring - 0.36f, frontZ + 0.41f, dx1 + 0.02f, ySpring - 0.24f, frontZ + 0.46f, 0.20f, 0.22f, 0.26f, 0.5f, CustomWorldMat.SMELTER_IRON)
            }
            // Cantilevered Victorian Cast-Iron & Glazed Rain Canopy projecting cleanly over the loading dock!
            val canY0 = floor2Y - 0.26f
            val canY1 = floor2Y - 0.72f
            mb.addQuad(MatId.CANVAS_COLOR, bx - 2.35f, canY1, frontZ + 2.02f, bx + 2.35f, canY1, frontZ + 2.02f, bx + 2.35f, canY0, frontZ + 0.16f, bx - 2.35f, canY0, frontZ + 0.16f, 0f, 0f, 2f, 1f, 0.76f, 0.86f, 0.90f)
            // Cast-iron canopy side brackets & tension tie rods
            for (cs in floatArrayOf(-2.22f, 0f, 2.22f)) {
                mb.addBeam(MatId.CANVAS_COLOR, bx + cs, canY0 + 0.02f, frontZ + 0.18f, bx + cs, canY1 + 0.02f, frontZ + 2.04f, 0.05f, 0.05f, 4, 0.20f, 0.22f, 0.26f, CustomWorldMat.SMELTER_IRON)
                mb.addBeam(MatId.CANVAS_COLOR, bx + cs, canY0 + 0.95f, frontZ + 0.18f, bx + cs, canY1 + 0.05f, frontZ + 1.94f, 0.03f, 0.03f, 4, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON)
            }
            // Stacked cargo crates, barrels & burlap sacks ready on the loading platform!
            mb.addCrate(bx - 0.92f, plinthTop + 0.04f, frontZ + 1.02f, 1.02f, 0.92f, 0.94f)
            mb.addBarrel(bx + 0.88f, plinthTop + 0.04f, frontZ + 1.08f, 0.40f, 0.98f)
        }

        // Ground-floor arched windows in the outer bays (-11.0, +11.0) & 2nd/3rd floor Victorian arched sash windows across ALL 6 bays!
        for (wx in floatArrayOf(-11.0f, 11.0f)) {
            mb.addArchedWindowZ(wx, plinthTop + 0.85f, frontZ, +1f, width = 1.90f, height = 2.55f)
            mb.addArchedWindowZ(wx, plinthTop + 0.85f, backZ, -1f, width = 1.90f, height = 2.55f)
        }
        for (wx in floatArrayOf(-6.6f, -2.2f, 2.2f, 6.6f)) {
            mb.addArchedWindowZ(wx, plinthTop + 0.85f, backZ, -1f, width = 1.90f, height = 2.55f)
        }
        for (wx in floatArrayOf(-11.0f, -6.6f, -2.2f, 2.2f, 6.6f, 11.0f)) {
            for (fy in floatArrayOf(floor2Y + 0.58f, floor3Y + 0.56f)) {
                mb.addArchedWindowZ(wx, fy, frontZ, +1f, width = 1.88f, height = 2.38f)
                mb.addArchedWindowZ(wx, fy, backZ, -1f, width = 1.88f, height = 2.38f)
            }
        }
        // End-wall (East & West) multi-pane arched windows on 2nd & 3rd floors
        for (side in floatArrayOf(-1f, 1f)) {
            val xf = side * mainHalfW
            for (wz in floatArrayOf(hCz - 2.6f, hCz + 2.6f)) {
                for (fy in floatArrayOf(floor2Y + 0.58f, floor3Y + 0.56f)) {
                    mb.addArchedWindowX(xf, fy, wz, side, width = 1.80f, height = 2.25f)
                }
            }
        }

        // Twin Projecting Roofline Iron Cat-Head Hoist Beams with Pulley Sheaves & Suspended Cargo Slings (x = ±6.6)!
        for (hx in floatArrayOf(-6.6f, 6.6f)) {
            val hyBeam = wallTop + 0.06f
            mb.addBeam(MatId.CANVAS_COLOR, hx, hyBeam, frontZ - 0.5f, hx, hyBeam, frontZ + 2.55f, 0.12f, 0.10f, 6, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON)
            mb.addBeam(MatId.CANVAS_COLOR, hx, hyBeam - 1.35f, frontZ + 0.10f, hx, hyBeam - 0.05f, frontZ + 2.25f, 0.075f, 0.075f, 5, 0.22f, 0.24f, 0.28f, CustomWorldMat.SMELTER_IRON)
            // Grooved iron pulley wheel & hoist rope suspending a mid-air strapped shipping crate!
            mb.addSpokedWheel(hx, hyBeam - 0.24f, frontZ + 2.32f, 0.26f, 0.10f, spokes = 6, axisAlongX = true, isRailWheel = true)
            val crateY = floor2Y + 1.15f
            mb.addBeam(MatId.CANVAS_COLOR, hx, hyBeam - 0.35f, frontZ + 2.32f, hx, crateY + 1.05f, frontZ + 2.32f, 0.032f, 0.032f, 5, 0.72f, 0.62f, 0.44f)
            mb.addCrate(hx, crateY, frontZ + 2.32f, 1.08f, 0.96f, 1.02f, 0.92f, 0.76f, 0.48f)
        }

        // TWO-TIER IMPERIAL SLATE MANSARD ROOF (`PALACE_MANSARD`) + DORMERS + GLAZED SKYLIGHT ATRIUM!
        val curbY = wallTop + 2.65f
        val roofPeak = wallTop + 4.35f
        mb.addMansardRoof(
            MatId.ROOF_SLATE,
            -mainHalfW - 0.65f, mainHalfW + 0.65f,
            backZ - 0.65f, frontZ + 0.65f,
            wallTop + 0.26f, curbY, roofPeak,
            curbInsetX = 1.45f, curbInsetZ = 1.25f,
            topInsetX = 2.15f, topInsetZ = 1.85f,
            r = 0.78f, g = 0.82f, b = 0.90f,
            custom = CustomWorldMat.PALACE_MANSARD
        )
        // 4 Copper-Capped Mansard Dormer Windows on the front roof slope!
        for (dxPos in floatArrayOf(-10.2f, -5.8f, 5.8f, 10.2f)) {
            val dzPos = frontZ - 0.55f
            mb.addBox(MatId.STONE_LIGHT, dxPos - 0.95f, wallTop + 0.35f, dzPos - 1.05f, dxPos + 0.95f, wallTop + 2.15f, dzPos + 0.58f, 0.94f, 0.92f, 0.86f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            mb.addBox(MatId.CANVAS_COLOR, dxPos - 0.62f, wallTop + 0.62f, dzPos + 0.55f, dxPos + 0.62f, wallTop + 1.88f, dzPos + 0.64f, 0.96f, 0.88f, 0.62f)
            mb.addBox(MatId.CANVAS_COLOR, dxPos - 0.03f, wallTop + 0.62f, dzPos + 0.62f, dxPos + 0.03f, wallTop + 1.88f, dzPos + 0.68f, 0.18f, 0.20f, 0.24f, 0.5f, CustomWorldMat.SMELTER_IRON)
            mb.addHippedRoof(MatId.ROOF_COPPER, dxPos - 1.12f, dxPos + 1.12f, dzPos - 1.18f, dzPos + 0.82f, wallTop + 2.12f, wallTop + 2.92f, 0.55f, 0.45f, 0.34f, 0.64f, 0.54f)
        }

        // Glazed Victorian Iron-Mullioned Ridge Clerestory Skylight Atrium flanking the Clock Tower!
        for (side in floatArrayOf(-1f, 1f)) {
            val sx0 = if (side < 0f) -10.4f else 3.45f
            val sx1 = if (side < 0f) -3.45f else 10.4f
            // Base iron curb
            mb.addBox(MatId.CANVAS_COLOR, sx0, roofPeak - 0.06f, hCz - 1.62f, sx1, roofPeak + 0.24f, hCz + 1.62f, 0.22f, 0.24f, 0.28f, 0.5f, CustomWorldMat.SMELTER_IRON)
            // Glazed clerestory glass walls
            mb.addBox(MatId.CANVAS_COLOR, sx0 + 0.08f, roofPeak + 0.24f, hCz - 1.50f, sx1 - 0.08f, roofPeak + 1.48f, hCz + 1.50f, 0.82f, 0.91f, 0.96f)
            // Rhythmic dark cast-iron vertical mullions along the skylight atrium
            var mx = sx0 + 0.20f
            while (mx <= sx1 - 0.15f) {
                mb.addBox(MatId.CANVAS_COLOR, mx - 0.06f, roofPeak + 0.20f, hCz - 1.58f, mx + 0.06f, roofPeak + 1.54f, hCz + 1.58f, 0.20f, 0.22f, 0.26f, 0.5f, CustomWorldMat.SMELTER_IRON)
                mx += 1.15f
            }
            // Sloped verdigris-copper hipped atrium cap + twin circular copper ventilator cowls!
            mb.addHippedRoof(MatId.ROOF_COPPER, sx0 - 0.22f, sx1 + 0.22f, hCz - 1.82f, hCz + 1.82f, roofPeak + 1.48f, roofPeak + 2.48f, 0.95f, 0.95f, 0.34f, 0.64f, 0.56f)
            for (vx in floatArrayOf(sx0 + (sx1 - sx0) * 0.32f, sx0 + (sx1 - sx0) * 0.68f)) {
                mb.addCylinder(MatId.ROOF_COPPER, vx, roofPeak + 2.42f, hCz, 0.32f, 0.28f, 0.65f, 8, 0.34f, 0.64f, 0.56f)
                mb.addCylinder(MatId.ROOF_COPPER, vx, roofPeak + 3.05f, hCz, 0.44f, 0.05f, 0.34f, 8, 0.38f, 0.68f, 0.58f)
            }
        }

        // =====================================================================
        // ICONIC VICTORIAN 4-FACE DISPATCH CLOCK TOWER & COPPER BELL SPIRE!
        // =====================================================================
        val twHalf = 3.25f
        val twMid = roofPeak + 2.45f
        val twTop = roofPeak + 6.15f
        // Lower brick-and-quoin clock tower shaft emerging cleanly from the mansard roof
        mb.addBox(MatId.WALL_BRICK, -twHalf, wallTop - 0.4f, hCz - twHalf, twHalf, twTop, hCz + twHalf, 0.96f, 0.86f, 0.80f, 0.40f, CustomWorldMat.MARKET_BRICK)
        // Alternating rusticated limestone quoins on all 4 clock-tower corners!
        mb.addCornerQuoins(-twHalf, hCz + twHalf, roofPeak - 0.2f, twTop, 1f, -1f, 0.58f)
        mb.addCornerQuoins(twHalf, hCz + twHalf, roofPeak - 0.2f, twTop, -1f, -1f, 0.58f)
        mb.addCornerQuoins(-twHalf, hCz - twHalf, roofPeak - 0.2f, twTop, 1f, 1f, 0.58f)
        mb.addCornerQuoins(twHalf, hCz - twHalf, roofPeak - 0.2f, twTop, -1f, 1f, 0.58f)
        // Mid-tower dressed limestone stringcourse + heavy bracketed upper observation gallery cornice!
        mb.addBox(MatId.STONE_LIGHT, -twHalf - 0.22f, twMid - 0.14f, hCz - twHalf - 0.22f, twHalf + 0.22f, twMid + 0.18f, hCz + twHalf + 0.22f, 0.95f, 0.93f, 0.87f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        mb.addBox(MatId.STONE_LIGHT, -twHalf - 0.52f, twTop - 0.34f, hCz - twHalf - 0.52f, twHalf + 0.52f, twTop + 0.34f, hCz + twHalf + 0.52f, 0.97f, 0.95f, 0.90f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        // Stone gallery corbels + wrought-iron balcony balustrade crowning the clock tower!
        for (i in -2..2) {
            val off = i * 1.25f
            mb.addBox(MatId.STONE_LIGHT, off - 0.14f, twTop - 0.78f, hCz + twHalf, off + 0.14f, twTop - 0.32f, hCz + twHalf + 0.44f, 0.92f, 0.90f, 0.84f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            mb.addBox(MatId.STONE_LIGHT, off - 0.14f, twTop - 0.78f, hCz - twHalf - 0.44f, off + 0.14f, twTop - 0.32f, hCz - twHalf, 0.88f, 0.86f, 0.80f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            mb.addBox(MatId.STONE_LIGHT, twHalf, twTop - 0.78f, hCz + off - 0.14f, twHalf + 0.44f, twTop - 0.32f, hCz + off + 0.14f, 0.90f, 0.88f, 0.82f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
            mb.addBox(MatId.STONE_LIGHT, -twHalf - 0.44f, twTop - 0.78f, hCz + off - 0.14f, -twHalf, twTop - 0.32f, hCz + off + 0.14f, 0.88f, 0.86f, 0.80f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
        }
        // Wrought-iron observation parapet railing around the top of the clock tower
        val railH = twTop + 0.92f
        mb.addBox(MatId.CANVAS_COLOR, -twHalf - 0.44f, railH - 0.08f, hCz + twHalf + 0.38f, twHalf + 0.44f, railH, hCz + twHalf + 0.46f, 0.20f, 0.22f, 0.26f, 0.5f, CustomWorldMat.SMELTER_IRON)
        mb.addBox(MatId.CANVAS_COLOR, -twHalf - 0.44f, railH - 0.08f, hCz - twHalf - 0.46f, twHalf + 0.44f, railH, hCz - twHalf - 0.38f, 0.20f, 0.22f, 0.26f, 0.5f, CustomWorldMat.SMELTER_IRON)
        mb.addBox(MatId.CANVAS_COLOR, twHalf + 0.38f, railH - 0.08f, hCz - twHalf - 0.44f, twHalf + 0.46f, railH, hCz + twHalf + 0.44f, 0.20f, 0.22f, 0.26f, 0.5f, CustomWorldMat.SMELTER_IRON)
        mb.addBox(MatId.CANVAS_COLOR, -twHalf - 0.46f, railH - 0.08f, hCz - twHalf - 0.44f, -twHalf - 0.38f, railH, hCz + twHalf + 0.44f, 0.20f, 0.22f, 0.26f, 0.5f, CustomWorldMat.SMELTER_IRON)
        // Corner stone obelisk finials on the 4 corners of the tower gallery
        for (sx in floatArrayOf(-1f, 1f)) {
            for (sz in floatArrayOf(-1f, 1f)) {
                val fx = sx * (twHalf + 0.36f); val fz = hCz + sz * (twHalf + 0.36f)
                mb.addBox(MatId.STONE_LIGHT, fx - 0.24f, twTop + 0.32f, fz - 0.24f, fx + 0.24f, twTop + 1.05f, fz + 0.24f, 0.96f, 0.94f, 0.88f, 0.5f, CustomWorldMat.PALACE_LIMESTONE)
                mb.addSphere(MatId.CANVAS_COLOR, fx, twTop + 1.24f, fz, 0.18f, 0.20f, 0.18f, 4, 7, 0.95f, 0.78f, 0.28f, CustomWorldMat.PALACE_GOLD)
            }
        }

        // 4 TRUE 16-SEGMENT CIRCULAR GOLD-BEZEL ILLUMINATED DISPATCH CLOCK DIALS (N, S, E, W)!
        val clockY = twMid + 1.80f
        val clockR = 1.38f
        mb.addCircularClockFace(0f, clockY, hCz + twHalf, clockR, axis = 0, faceSign = +1f)
        mb.addCircularClockFace(0f, clockY, hCz - twHalf, clockR, axis = 0, faceSign = -1f)
        mb.addCircularClockFace(twHalf, clockY, hCz, clockR, axis = 1, faceSign = +1f)
        mb.addCircularClockFace(-twHalf, clockY, hCz, clockR, axis = 1, faceSign = -1f)

        // Steep 2-Tier Verdigris-Copper Concave Spire + 8-Column Open Lantern Cupola + Hanging Bronze Shift Bell!
        val spireMidY = twTop + 2.65f
        val lanternBaseY = twTop + 4.05f
        mb.addHippedRoof(MatId.ROOF_COPPER, -twHalf - 0.15f, twHalf + 0.15f, hCz - twHalf - 0.15f, hCz + twHalf + 0.15f, twTop + 0.32f, spireMidY, 1.35f, 1.35f, 0.34f, 0.64f, 0.56f)
        mb.addHippedRoof(MatId.ROOF_COPPER, -2.05f, 2.05f, hCz - 2.05f, hCz + 2.05f, spireMidY, lanternBaseY, 0.72f, 0.72f, 0.38f, 0.68f, 0.60f)
        // 4 Gilded standing corner hip ribs on the lower copper spire
        for (sx in floatArrayOf(-1f, 1f)) {
            for (sz in floatArrayOf(-1f, 1f)) {
                mb.addBeam(MatId.CANVAS_COLOR, sx * (twHalf + 0.12f), twTop + 0.34f, hCz + sz * (twHalf + 0.12f), sx * 1.98f, spireMidY, hCz + sz * 1.98f, 0.06f, 0.05f, 4, 0.92f, 0.76f, 0.28f, CustomWorldMat.PALACE_GOLD)
            }
        }
        // Open 8-Column Golden-Trimmed Belfry Lantern Cupola with Hanging Cast-Bronze Shift Bell!
        mb.addCylinder(MatId.STONE_LIGHT, 0f, lanternBaseY - 0.05f, hCz, 1.48f, 1.42f, 0.26f, 8, 0.95f, 0.93f, 0.88f, CustomWorldMat.PALACE_LIMESTONE)
        val lanternTopY = lanternBaseY + 1.95f
        for (k in 0 until 8) {
            val a = k * (TWO_PI / 8f)
            val lx = cos(a) * 1.18f; val lz = hCz + sin(a) * 1.18f
            mb.addCylinder(MatId.STONE_LIGHT, lx, lanternBaseY + 0.20f, lz, 0.11f, 0.10f, 1.75f, 6, 0.96f, 0.94f, 0.88f, CustomWorldMat.PALACE_LIMESTONE)
        }
        // Sculpted hanging bronze dispatch bell inside the open lantern
        mb.addCylinder(MatId.CANVAS_COLOR, 0f, lanternBaseY + 0.65f, hCz, 0.56f, 0.24f, 0.72f, 10, 0.84f, 0.64f, 0.24f, CustomWorldMat.PALACE_GOLD)
        mb.addSphere(MatId.CANVAS_COLOR, 0f, lanternBaseY + 0.58f, hCz, 0.14f, 0.14f, 0.14f, 4, 6, 0.24f, 0.24f, 0.26f, CustomWorldMat.SMELTER_IRON)
        // Copper onion-dome cupola cap & gilded compass weathervane finial!
        mb.addCylinder(MatId.ROOF_COPPER, 0f, lanternTopY, hCz, 1.48f, 0.75f, 0.82f, 8, 0.34f, 0.64f, 0.56f)
        mb.addCylinder(MatId.ROOF_COPPER, 0f, lanternTopY + 0.80f, hCz, 0.76f, 0.08f, 1.18f, 8, 0.38f, 0.68f, 0.58f)
        mb.addCylinder(MatId.CANVAS_COLOR, 0f, lanternTopY + 1.92f, hCz, 0.10f, 0.03f, 2.15f, 6, 0.96f, 0.80f, 0.30f, CustomWorldMat.PALACE_GOLD)
        mb.addSphere(MatId.CANVAS_COLOR, 0f, lanternTopY + 2.55f, hCz, 0.26f, 0.26f, 0.26f, 5, 8, 0.98f, 0.82f, 0.32f, CustomWorldMat.PALACE_GOLD)
        // Gilded weathervane arrow crossbar
        mb.addBeam(MatId.CANVAS_COLOR, -0.95f, lanternTopY + 3.45f, hCz, 0.95f, lanternTopY + 3.45f, hCz, 0.04f, 0.04f, 4, 0.96f, 0.80f, 0.30f, CustomWorldMat.PALACE_GOLD)
    }
}
