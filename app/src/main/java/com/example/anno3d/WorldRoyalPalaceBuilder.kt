package com.example.anno3d

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class WorldRoyalPalaceData(
    val matChunks: List<WorldMatChunk>,
    val shadowVerts: FloatArray,
    val waterVerts: FloatArray
)

/**
 * Ultra-Precision Anno 1800 Baroque / Neoclassical Grand Imperial Royal Palace
 * ("아우렐리아 황실 왕궁"), placed strictly outside the locked ±72x±62 central village
 * on an open scenic terrace at (WorldGeography.PALACE_X, WorldGeography.PALACE_Z).
 *
 * Architectural ensemble:
 * - Rusticated limestone podium terrace rooted deep into the natural terrain (zero gaps/pits)
 * - Grand ceremonial double staircase with crimson royal carpet & gilded newel finials
 * - 3-story Corps de Logis with 8-column Corinthian front portico, rear garden loggia,
 *   sculpted classical pediment with 24k gilded imperial sunburst medallion
 * - 12-columned clerestory drum, ribbed verdigris-copper Baroque dome with 12 gilded ribs,
 *   and crowning gilded cupola lantern
 * - Symmetrical colonnaded wing galleries & 4 corner mansard pavilions enclosing the Cour d'Honneur
 * - Geometric marble courtyard, 3-tier octagonal animated water fountain, twin reflecting pools,
 *   Versailles broderie boxwood hedges, formal flowerbeds & sculpted cypress/laurel topiaries
 * - Limestone & gilded wrought-iron perimeter fence, monumental triple-arch royal gate,
 *   crimson & gold royal banners, guard pavilions, and lantern-lined ceremonial entry steps
 */
object WorldRoyalPalaceBuilder {

    private const val VERTEX_FLOATS = 11
    private const val TWO_PI = (PI * 2.0).toFloat()
    private const val MAX_VERTS_PER_CHUNK = 24000

    private fun lin(c: Float): Float = c.coerceIn(0f, 1f).pow(2.2f)
    private fun terrainY(x: Float, z: Float): Float = WorldGeography.sampleTerrain(x, z).height

    // =========================================================================
    // COMPACT 16-BIT INDEXED MESH, SHADOW & ANIMATED WATER BUILDERS
    // =========================================================================
    private class PalaceMeshBuilder(private val ox: Float, private val oz: Float) {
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
                lr: Float, lg: Float, lb: Float
            ): Int {
                val id = vertCount++
                val o = id * VERTEX_FLOATS
                verts[o] = px; verts[o + 1] = py; verts[o + 2] = pz
                verts[o + 3] = nx; verts[o + 4] = ny; verts[o + 5] = nz
                verts[o + 6] = u; verts[o + 7] = v
                verts[o + 8] = lr; verts[o + 9] = lg; verts[o + 10] = lb
                if (px < minX) minX = px; if (px > maxX) maxX = px
                if (py < minY) minY = py; if (py > maxY) maxY = py
                if (pz < minZ) minZ = pz; if (pz > maxZ) maxZ = pz
                return id
            }

            fun pushTri(a: Int, b: Int, c: Int) {
                indices[idxCount++] = a.toShort()
                indices[idxCount++] = b.toShort()
                indices[idxCount++] = c.toShort()
            }

            fun flushTo(out: MutableList<WorldMatChunk>) {
                if (idxCount <= 0) return
                val cx = (minX + maxX) * 0.5f
                val cy = (minY + maxY) * 0.5f
                val cz = (minZ + maxZ) * 0.5f
                val dx = (maxX - minX) * 0.5f
                val dy = (maxY - minY) * 0.5f
                val dz = (maxZ - minZ) * 0.5f
                val rad = sqrt(dx * dx + dy * dy + dz * dz) + 2f
                out.add(
                    WorldMatChunk(
                        mat = mat,
                        verts = verts.copyOf(vertCount * VERTEX_FLOATS),
                        indices = indices.copyOf(idxCount),
                        cx = cx, cy = cy, cz = cz, radius = rad,
                        customMat = custom
                    )
                )
                vertCount = 0; idxCount = 0
                minX = Float.POSITIVE_INFINITY; maxX = Float.NEGATIVE_INFINITY
                minY = Float.POSITIVE_INFINITY; maxY = Float.NEGATIVE_INFINITY
                minZ = Float.POSITIVE_INFINITY; maxZ = Float.NEGATIVE_INFINITY
            }
        }

        private val buckets = HashMap<Long, Bucket>(16)
        private val finished = ArrayList<WorldMatChunk>(24)

        private fun bucket(mat: MatId, custom: CustomWorldMat, addV: Int = 32): Bucket {
            val key = (mat.ordinal.toLong() shl 4) or custom.ordinal.toLong()
            val b = buckets.getOrPut(key) { Bucket(mat, custom) }
            if (b.vertCount + addV > MAX_VERTS_PER_CHUNK) {
                b.flushTo(finished)
            }
            return b
        }

        fun build(): List<WorldMatChunk> {
            for (b in buckets.values) b.flushTo(finished)
            return finished
        }

        /** Emits an oriented CCW quad in palace-local coordinates (lx, y, lz) -> world (ox+lx, y, oz+lz). */
        fun addQuad(
            mat: MatId, custom: CustomWorldMat,
            x0: Float, y0: Float, z0: Float, u0: Float, v0: Float,
            x1: Float, y1: Float, z1: Float, u1: Float, v1: Float,
            x2: Float, y2: Float, z2: Float, u2: Float, v2: Float,
            x3: Float, y3: Float, z3: Float, u3: Float, v3: Float,
            r: Float = 1f, g: Float = 1f, b: Float = 1f,
            shade0: Float = 1f, shade1: Float = 1f, shade2: Float = 1f, shade3: Float = 1f
        ) {
            val ux = x1 - x0; val uy = y1 - y0; val uz = z1 - z0
            val vx = x2 - x0; val vy = y2 - y0; val vz = z2 - z0
            var nx = uy * vz - uz * vy
            var ny = uz * vx - ux * vz
            var nz = ux * vy - uy * vx
            val len = max(1e-5f, sqrt(nx * nx + ny * ny + nz * nz))
            nx /= len; ny /= len; nz /= len
            val lr = lin(r); val lg = lin(g); val lb = lin(b)
            val bk = bucket(mat, custom, 4)
            bk.ensure(4, 6)
            val i0 = bk.pushVert(ox + x0, y0, oz + z0, nx, ny, nz, u0, v0, lr * shade0, lg * shade0, lb * shade0)
            val i1 = bk.pushVert(ox + x1, y1, oz + z1, nx, ny, nz, u1, v1, lr * shade1, lg * shade1, lb * shade1)
            val i2 = bk.pushVert(ox + x2, y2, oz + z2, nx, ny, nz, u2, v2, lr * shade2, lg * shade2, lb * shade2)
            val i3 = bk.pushVert(ox + x3, y3, oz + z3, nx, ny, nz, u3, v3, lr * shade3, lg * shade3, lb * shade3)
            bk.pushTri(i0, i1, i2)
            bk.pushTri(i0, i2, i3)
        }

        fun addTri(
            mat: MatId, custom: CustomWorldMat,
            x0: Float, y0: Float, z0: Float, u0: Float, v0: Float,
            x1: Float, y1: Float, z1: Float, u1: Float, v1: Float,
            x2: Float, y2: Float, z2: Float, u2: Float, v2: Float,
            r: Float = 1f, g: Float = 1f, b: Float = 1f,
            shade: Float = 1f
        ) {
            val ux = x1 - x0; val uy = y1 - y0; val uz = z1 - z0
            val vx = x2 - x0; val vy = y2 - y0; val vz = z2 - z0
            var nx = uy * vz - uz * vy
            var ny = uz * vx - ux * vz
            var nz = ux * vy - uy * vx
            val len = max(1e-5f, sqrt(nx * nx + ny * ny + nz * nz))
            nx /= len; ny /= len; nz /= len
            val lr = lin(r) * shade; val lg = lin(g) * shade; val lb = lin(b) * shade
            val bk = bucket(mat, custom, 3)
            bk.ensure(3, 3)
            val i0 = bk.pushVert(ox + x0, y0, oz + z0, nx, ny, nz, u0, v0, lr, lg, lb)
            val i1 = bk.pushVert(ox + x1, y1, oz + z1, nx, ny, nz, u1, v1, lr, lg, lb)
            val i2 = bk.pushVert(ox + x2, y2, oz + z2, nx, ny, nz, u2, v2, lr, lg, lb)
            bk.pushTri(i0, i1, i2)
        }

        /**
         * Axis-aligned architectural box with outward CCW faces and clean architectural UVs
         * (v=0 at top edge, v=vScale at bottom edge so arched windows stand right-side up!).
         */
        fun addBox(
            mat: MatId, custom: CustomWorldMat,
            cx: Float, yBot: Float, cz: Float,
            w: Float, h: Float, d: Float,
            r: Float = 1f, g: Float = 1f, b: Float = 1f,
            uPerUnit: Float = 0.25f, vPerUnit: Float = 0.25f,
            uForceX: Float = -1f, uForceZ: Float = -1f, vForce: Float = -1f,
            includeTop: Boolean = true, includeBot: Boolean = false
        ) {
            val x0 = cx - w * 0.5f; val x1 = cx + w * 0.5f
            val y0 = yBot; val y1 = yBot + h
            val z0 = cz - d * 0.5f; val z1 = cz + d * 0.5f
            val uX = if (uForceX > 0f) uForceX else max(0.25f, w * uPerUnit)
            val uZ = if (uForceZ > 0f) uForceZ else max(0.25f, d * uPerUnit)
            val vH = if (vForce > 0f) vForce else max(0.25f, h * vPerUnit)

            // Front (+Z) — outward CCW: (x0,y0,z1) -> (x1,y0,z1) -> (x1,y1,z1) -> (x0,y1,z1)
            addQuad(
                mat, custom,
                x0, y0, z1, 0f, vH,
                x1, y0, z1, uX, vH,
                x1, y1, z1, uX, 0f,
                x0, y1, z1, 0f, 0f,
                r, g, b, 0.86f, 0.86f, 1.02f, 1.02f
            )
            // Back (-Z) — outward CCW: (x1,y0,z0) -> (x0,y0,z0) -> (x0,y1,z0) -> (x1,y1,z0)
            addQuad(
                mat, custom,
                x1, y0, z0, 0f, vH,
                x0, y0, z0, uX, vH,
                x0, y1, z0, uX, 0f,
                x1, y1, z0, 0f, 0f,
                r, g, b, 0.84f, 0.84f, 1.00f, 1.00f
            )
            // Right (+X) — outward CCW: (x1,y0,z1) -> (x1,y0,z0) -> (x1,y1,z0) -> (x1,y1,z1)
            addQuad(
                mat, custom,
                x1, y0, z1, 0f, vH,
                x1, y0, z0, uZ, vH,
                x1, y1, z0, uZ, 0f,
                x1, y1, z1, 0f, 0f,
                r, g, b, 0.85f, 0.85f, 1.01f, 1.01f
            )
            // Left (-X) — outward CCW: (x0,y0,z0) -> (x0,y0,z1) -> (x0,y1,z1) -> (x0,y1,z0)
            addQuad(
                mat, custom,
                x0, y0, z0, 0f, vH,
                x0, y0, z1, uZ, vH,
                x0, y1, z1, uZ, 0f,
                x0, y1, z0, 0f, 0f,
                r, g, b, 0.88f, 0.88f, 1.03f, 1.03f
            )
            if (includeTop) {
                // Top (+Y) — outward CCW: (x0,y1,z1) -> (x1,y1,z1) -> (x1,y1,z0) -> (x0,y1,z0)
                addQuad(
                    mat, custom,
                    x0, y1, z1, 0f, 0f,
                    x1, y1, z1, uX, 0f,
                    x1, y1, z0, uX, uZ,
                    x0, y1, z0, 0f, uZ,
                    r, g, b, 1.03f, 1.03f, 1.03f, 1.03f
                )
            }
            if (includeBot) {
                addQuad(
                    mat, custom,
                    x0, y0, z0, 0f, 0f,
                    x1, y0, z0, uX, 0f,
                    x1, y0, z1, uX, uZ,
                    x0, y0, z1, 0f, uZ,
                    r, g, b, 0.72f, 0.72f, 0.72f, 0.72f
                )
            }
        }

        /** Smooth vertical tapered cylinder / frustum (columns, drums, fountain pedestals, spires). */
        fun addCylinder(
            mat: MatId, custom: CustomWorldMat,
            cx: Float, yBot: Float, cz: Float,
            rBot: Float, rTop: Float, h: Float,
            segs: Int = 12,
            r: Float = 1f, g: Float = 1f, b: Float = 1f,
            uRepeats: Float = 1f, vRepeats: Float = 1f,
            capTop: Boolean = true
        ) {
            val bk = bucket(mat, custom, (segs + 1) * 2 + segs + 2)
            bk.ensure((segs + 1) * 2 + segs + 2, segs * 9)
            val lr = lin(r); val lg = lin(g); val lb = lin(b)
            val dr = rBot - rTop
            val slopeLen = max(1e-5f, sqrt(h * h + dr * dr))
            val nyS = dr / slopeLen
            val nrS = h / slopeLen
            val base = bk.vertCount
            for (i in 0..segs) {
                val t = i.toFloat() / segs
                val a = t * TWO_PI
                val ca = cos(a); val sa = sin(a)
                val nx = ca * nrS; val nz = sa * nrS
                val u = t * uRepeats
                // Bottom vertex (v = vRepeats), Top vertex (v = 0)
                bk.pushVert(ox + cx + ca * rBot, yBot, oz + cz + sa * rBot, nx, nyS, nz, u, vRepeats, lr * 0.88f, lg * 0.88f, lb * 0.88f)
                bk.pushVert(ox + cx + ca * rTop, yBot + h, oz + cz + sa * rTop, nx, nyS, nz, u, 0f, lr * 1.03f, lg * 1.03f, lb * 1.03f)
            }
            for (i in 0 until segs) {
                val b0 = base + i * 2
                val t0 = b0 + 1
                val b1 = b0 + 2
                val t1 = b0 + 3
                // Outward CCW around +Y: as angle increases from +X toward +Z, outward normal is (cos, 0, sin),
                // so (b0 -> t0 -> t1) is outward CCW! Wait: verify cross product!
                // At a=0: b0=(R,0,0), t0=(R,H,0), b1=(R*c,0,R*s) with s>0.
                // (t0 - b0) = (0, H, 0); (b1 - b0) = (-, 0, +).
                // (t0 - b0) x (b1 - b0) = (H*s, 0, +) -> +X! YES! (b0, t0, t1) & (b0, t1, b1) face OUTWARD!
                bk.pushTri(b0, t0, t1)
                bk.pushTri(b0, t1, b1)
            }
            if (capTop && rTop > 0.01f) {
                val cId = bk.pushVert(ox + cx, yBot + h, oz + cz, 0f, 1f, 0f, 0.5f, 0.5f, lr * 1.04f, lg * 1.04f, lb * 1.04f)
                val ringBase = bk.vertCount
                for (i in 0 until segs) {
                    val a = (i.toFloat() / segs) * TWO_PI
                    val ca = cos(a); val sa = sin(a)
                    bk.pushVert(ox + cx + ca * rTop, yBot + h, oz + cz + sa * rTop, 0f, 1f, 0f, 0.5f + ca * 0.5f, 0.5f + sa * 0.5f, lr * 1.02f, lg * 1.02f, lb * 1.02f)
                }
                for (i in 0 until segs) {
                    val n = (i + 1) % segs
                    // Top (+Y) CCW: center -> ring[n] -> ring[i] (since a increases clockwise looking from +Y down)
                    bk.pushTri(cId, ringBase + n, ringBase + i)
                }
            }
        }

        /** Smooth Phong ellipsoid / sphere (golden orb finials, laurel topiary crowns, sculptural accents). */
        fun addSphere(
            mat: MatId, custom: CustomWorldMat,
            cx: Float, cy: Float, cz: Float,
            rx: Float, ry: Float, rz: Float,
            rings: Int = 6, segs: Int = 10,
            r: Float = 1f, g: Float = 1f, b: Float = 1f
        ) {
            val count = (rings + 1) * (segs + 1)
            val bk = bucket(mat, custom, count)
            bk.ensure(count, rings * segs * 6)
            val lr = lin(r); val lg = lin(g); val lb = lin(b)
            val base = bk.vertCount
            for (ri in 0..rings) {
                val v = ri.toFloat() / rings
                val phi = v * PI.toFloat()
                val sinP = sin(phi); val cosP = cos(phi)
                val shade = 0.78f + 0.26f * (cosP * 0.5f + 0.5f)
                for (si in 0..segs) {
                    val u = si.toFloat() / segs
                    val th = u * TWO_PI
                    val ux = sinP * cos(th)
                    val uy = cosP
                    val uz = sinP * sin(th)
                    var nx = ux / max(0.05f, rx)
                    var ny = uy / max(0.05f, ry)
                    var nz = uz / max(0.05f, rz)
                    val inv = 1f / max(1e-5f, sqrt(nx * nx + ny * ny + nz * nz))
                    nx *= inv; ny *= inv; nz *= inv
                    bk.pushVert(
                        ox + cx + ux * rx, cy + uy * ry, oz + cz + uz * rz,
                        nx, ny, nz, u * 2f, v,
                        lr * shade, lg * shade, lb * shade
                    )
                }
            }
            val stride = segs + 1
            for (ri in 0 until rings) {
                for (si in 0 until segs) {
                    val i0 = base + ri * stride + si
                    val i1 = i0 + 1
                    val i2 = i0 + stride
                    val i3 = i2 + 1
                    // Verify outward CCW: at phi=pi/2, th=0 -> i0=(R,0,0), i1=(R*c,0,R*s), i2=(R,-dy,0)
                    // (i1 - i0) x (i2 - i0) = (0,0,+s) x (0,-dy,0) = (+s*dy, 0, 0) = +X outward!
                    if (ri > 0) bk.pushTri(i0, i1, i2)
                    if (ri < rings - 1) bk.pushTri(i1, i3, i2)
                }
            }
        }

        /**
         * Curved 4-sided French Baroque Mansard Roof (trapezoidal sloped lower skirt + crowned upper deck
         * + optional 4 gilded hip ribs & rooftop golden cresting balustrade).
         */
        fun addMansardRoof(
            cx: Float, yBot: Float, cz: Float,
            wBot: Float, dBot: Float,
            wTop: Float, dTop: Float,
            h: Float,
            withGoldRibs: Boolean = true,
            withCresting: Boolean = true
        ) {
            val x0b = cx - wBot * 0.5f; val x1b = cx + wBot * 0.5f
            val z0b = cz - dBot * 0.5f; val z1b = cz + dBot * 0.5f
            val x0t = cx - wTop * 0.5f; val x1t = cx + wTop * 0.5f
            val z0t = cz - dTop * 0.5f; val z1t = cz + dTop * 0.5f
            val y1 = yBot + h
            val uX = max(1f, wBot * 0.24f)
            val uZ = max(1f, dBot * 0.24f)
            val vH = max(0.8f, h * 0.30f)

            // Front (+Z) slope
            addQuad(
                MatId.ROOF_SLATE, CustomWorldMat.PALACE_MANSARD,
                x0b, yBot, z1b, 0f, vH,
                x1b, yBot, z1b, uX, vH,
                x1t, y1, z1t, uX, 0f,
                x0t, y1, z1t, 0f, 0f,
                1f, 1f, 1f, 0.90f, 0.90f, 1.04f, 1.04f
            )
            // Back (-Z) slope
            addQuad(
                MatId.ROOF_SLATE, CustomWorldMat.PALACE_MANSARD,
                x1b, yBot, z0b, 0f, vH,
                x0b, yBot, z0b, uX, vH,
                x0t, y1, z0t, uX, 0f,
                x1t, y1, z0t, 0f, 0f,
                1f, 1f, 1f, 0.88f, 0.88f, 1.02f, 1.02f
            )
            // Right (+X) slope
            addQuad(
                MatId.ROOF_SLATE, CustomWorldMat.PALACE_MANSARD,
                x1b, yBot, z1b, 0f, vH,
                x1b, yBot, z0b, uZ, vH,
                x1t, y1, z0t, uZ, 0f,
                x1t, y1, z1t, 0f, 0f,
                1f, 1f, 1f, 0.88f, 0.88f, 1.03f, 1.03f
            )
            // Left (-X) slope
            addQuad(
                MatId.ROOF_SLATE, CustomWorldMat.PALACE_MANSARD,
                x0b, yBot, z0b, 0f, vH,
                x0b, yBot, z1b, uZ, vH,
                x0t, y1, z1t, uZ, 0f,
                x0t, y1, z0t, 0f, 0f,
                1f, 1f, 1f, 0.92f, 0.92f, 1.05f, 1.05f
            )
            // Slightly pitched upper leaded copper-slate crown cap
            addQuad(
                MatId.ROOF_SLATE, CustomWorldMat.PALACE_MANSARD,
                x0t, y1, z1t, 0f, 0f,
                x1t, y1, z1t, uX * 0.7f, 0f,
                x1t, y1, z0t, uX * 0.7f, uZ * 0.7f,
                x0t, y1, z0t, 0f, uZ * 0.7f,
                0.86f, 0.92f, 0.96f, 1.0f, 1.0f, 1.0f, 1.0f
            )

            // 4 Raised 24k Gold Leaf Hip Ribs climbing the corners of the mansard
            if (withGoldRibs) {
                val corners = arrayOf(
                    floatArrayOf(x0b, z1b, x0t, z1t),
                    floatArrayOf(x1b, z1b, x1t, z1t),
                    floatArrayOf(x1b, z0b, x1t, z0t),
                    floatArrayOf(x0b, z0b, x0t, z0t)
                )
                for (c in corners) {
                    addSlopedBeam(
                        MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD,
                        c[0], yBot + 0.05f, c[1],
                        c[2], y1 + 0.08f, c[3],
                        0.22f
                    )
                }
            }

            // Delicate gilded ironwork roof-deck cresting rail around the upper mansard rim
            if (withCresting) {
                val railY = y1 + 0.02f
                val railH = 0.56f
                addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, cx, railY + railH - 0.12f, z1t, wTop + 0.16f, 0.12f, 0.14f)
                addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, cx, railY + railH - 0.12f, z0t, wTop + 0.16f, 0.12f, 0.14f)
                addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, x0t, railY + railH - 0.12f, cz, 0.14f, 0.12f, dTop + 0.16f)
                addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, x1t, railY + railH - 0.12f, cz, 0.14f, 0.12f, dTop + 0.16f)
                // Corner golden acorn finials on top of mansard deck
                for (fx in floatArrayOf(x0t, x1t)) {
                    for (fz in floatArrayOf(z0t, z1t)) {
                        addCylinder(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, fx, railY, fz, 0.14f, 0.10f, 0.72f, 6)
                        addSphere(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, fx, railY + 0.84f, fz, 0.18f, 0.22f, 0.18f, 4, 6)
                    }
                }
            }
        }

        /** Sloped 3D golden rib / ornamental beam between two 3D points. */
        fun addSlopedBeam(
            mat: MatId, custom: CustomWorldMat,
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            thick: Float
        ) {
            val dx = x1 - x0; val dy = y1 - y0; val dz = z1 - z0
            val len = max(1e-4f, sqrt(dx * dx + dy * dy + dz * dz))
            val fx = dx / len; val fy = dy / len; val fz = dz / len
            // Side vector perpendicular to forward & up
            var sx = -fz; var sz = fx
            val sl = max(1e-4f, sqrt(sx * sx + sz * sz))
            sx = (sx / sl) * (thick * 0.5f)
            sz = (sz / sl) * (thick * 0.5f)
            // Up-perpendicular vector
            var ux = -fy * fx; var uy = fx * fx + fz * fz; var uz = -fy * fz
            val ul = max(1e-4f, sqrt(ux * ux + uy * uy + uz * uz))
            ux = (ux / ul) * (thick * 0.5f); uy = (uy / ul) * (thick * 0.5f); uz = (uz / ul) * (thick * 0.5f)

            // 4 faces around the beam
            val p00x = x0 - sx - ux; val p00y = y0 - uy; val p00z = z0 - sz - uz
            val p01x = x0 + sx - ux; val p01y = y0 - uy; val p01z = z0 + sz - uz
            val p02x = x0 + sx + ux; val p02y = y0 + uy; val p02z = z0 + sz + uz
            val p03x = x0 - sx + ux; val p03y = y0 + uy; val p03z = z0 - sz + uz

            val p10x = x1 - sx - ux; val p10y = y1 - uy; val p10z = z1 - sz - uz
            val p11x = x1 + sx - ux; val p11y = y1 - uy; val p11z = z1 + sz - uz
            val p12x = x1 + sx + ux; val p12y = y1 + uy; val p12z = z1 + sz + uz
            val p13x = x1 - sx + ux; val p13y = y1 + uy; val p13z = z1 - sz + uz

            addQuad(mat, custom, p03x, p03y, p03z, 0f, 0f, p02x, p02y, p02z, 1f, 0f, p12x, p12y, p12z, 1f, len, p13x, p13y, p13z, 0f, len)
            addQuad(mat, custom, p02x, p02y, p02z, 0f, 0f, p01x, p01y, p01z, 1f, 0f, p11x, p11y, p11z, 1f, len, p12x, p12y, p12z, 0f, len)
            addQuad(mat, custom, p00x, p00y, p00z, 0f, 0f, p03x, p03y, p03z, 1f, 0f, p13x, p13y, p13z, 1f, len, p10x, p10y, p10z, 0f, len)
            addQuad(mat, custom, p01x, p01y, p01z, 0f, 0f, p00x, p00y, p00z, 1f, 0f, p10x, p10y, p10z, 1f, len, p11x, p11y, p11z, 0f, len)
        }

        /** Classical Corinthian/Ionic fluted limestone column with plinth base & gilded capital. */
        fun addClassicalColumn(cx: Float, yBot: Float, cz: Float, shaftH: Float, radius: Float = 0.42f) {
            val plinthH = 0.48f
            val capH = 0.56f
            // Square base plinth + torus collar
            addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, cx, yBot, cz, radius * 2.75f, plinthH, radius * 2.75f, 0.96f, 0.95f, 0.92f)
            addCylinder(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, cx, yBot + plinthH, cz, radius * 1.24f, radius * 1.04f, 0.24f, 10)
            // Tapered column shaft
            addCylinder(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, cx, yBot + plinthH + 0.24f, cz, radius * 1.02f, radius * 0.88f, shaftH - plinthH - capH - 0.24f, 10, 1.00f, 0.99f, 0.96f)
            // Gilded Corinthian acanthus bell capital + stone abacus slab
            val capY = yBot + shaftH - capH
            addCylinder(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, cx, capY, cz, radius * 0.92f, radius * 1.32f, capH * 0.68f, 10)
            addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, cx, capY + capH * 0.68f, cz, radius * 2.85f, capH * 0.32f, radius * 2.85f, 1.02f, 1.01f, 0.98f)
        }

        /** Sculpted 3D Classical Triangular Pediment facing +Z (front) or -Z (rear), with golden crest medallion! */
        fun addPediment(
            cx: Float, yBase: Float, zFace: Float,
            w: Float, h: Float, depth: Float,
            facingSouth: Boolean = true,
            withGoldenCrest: Boolean = true
        ) {
            val hw = w * 0.5f
            val zFront = if (facingSouth) zFace + depth * 0.5f else zFace - depth * 0.5f
            val zBack = if (facingSouth) zFace - depth * 0.5f else zFace + depth * 0.5f

            // Horizontal cornice base shelf
            addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, cx, yBase - 0.22f, zFace, w + 0.7f, 0.36f, depth + 0.55f, 1.02f, 1.00f, 0.96f)

            // Recessed triangular tympanum face
            if (facingSouth) {
                addTri(
                    MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE,
                    cx - hw, yBase + 0.12f, zFront, 0f, 1f,
                    cx + hw, yBase + 0.12f, zFront, w * 0.25f, 1f,
                    cx, yBase + h, zFront, w * 0.125f, 0f,
                    0.96f, 0.94f, 0.89f
                )
                addTri(
                    MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE,
                    cx + hw, yBase + 0.12f, zBack, 0f, 1f,
                    cx - hw, yBase + 0.12f, zBack, w * 0.25f, 1f,
                    cx, yBase + h, zBack, w * 0.125f, 0f,
                    0.90f, 0.88f, 0.84f
                )
            } else {
                addTri(
                    MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE,
                    cx + hw, yBase + 0.12f, zFront, 0f, 1f,
                    cx - hw, yBase + 0.12f, zFront, w * 0.25f, 1f,
                    cx, yBase + h, zFront, w * 0.125f, 0f,
                    0.96f, 0.94f, 0.89f
                )
                addTri(
                    MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE,
                    cx - hw, yBase + 0.12f, zBack, 0f, 1f,
                    cx + hw, yBase + 0.12f, zBack, w * 0.25f, 1f,
                    cx, yBase + h, zBack, w * 0.125f, 0f,
                    0.90f, 0.88f, 0.84f
                )
            }

            // Sloped roof / raking cornice slabs capping the pediment
            val zMin = min(zFront, zBack) - 0.28f
            val zMax = max(zFront, zBack) + 0.28f
            // Left raking slope
            addQuad(
                MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE,
                cx - hw - 0.45f, yBase + 0.02f, zMax, 0f, 1f,
                cx, yBase + h + 0.34f, zMax, 1.5f, 0f,
                cx, yBase + h + 0.34f, zMin, 1.5f, 1f,
                cx - hw - 0.45f, yBase + 0.02f, zMin, 0f, 1f,
                1.03f, 1.01f, 0.97f
            )
            // Right raking slope
            addQuad(
                MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE,
                cx, yBase + h + 0.34f, zMax, 0f, 0f,
                cx + hw + 0.45f, yBase + 0.02f, zMax, 1.5f, 1f,
                cx + hw + 0.45f, yBase + 0.02f, zMin, 1.5f, 1f,
                cx, yBase + h + 0.34f, zMin, 0f, 0f,
                1.03f, 1.01f, 0.97f
            )

            // Crisp gilded raking trim along front gable edges + Golden Sunburst Royal Medallion in tympanum
            val zTrim = if (facingSouth) zFront + 0.18f else zFront - 0.18f
            addSlopedBeam(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, cx - hw - 0.30f, yBase + 0.16f, zTrim, cx, yBase + h + 0.26f, zTrim, 0.20f)
            addSlopedBeam(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, cx + hw + 0.30f, yBase + 0.16f, zTrim, cx, yBase + h + 0.26f, zTrim, 0.20f)

            if (withGoldenCrest) {
                val medY = yBase + h * 0.44f
                val medZ = if (facingSouth) zFront + 0.16f else zFront - 0.16f
                addSphere(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, cx, medY, medZ, h * 0.36f, h * 0.26f, 0.26f, 5, 8)
                // Apex acroterion gilded crown ornament
                addCylinder(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, cx, yBase + h + 0.26f, zFace, 0.26f, 0.18f, 0.65f, 8)
                addSphere(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, cx, yBase + h + 1.05f, zFace, 0.30f, 0.34f, 0.30f, 5, 8)
            }
        }

        /** Classical Baroque rooftop/terrace stone balustrade segment along X or Z axis. */
        fun addBalustradeRun(
            x0: Float, z0: Float, x1: Float, z1: Float,
            yBot: Float, h: Float = 1.05f,
            withPierFinials: Boolean = true
        ) {
            val dx = x1 - x0; val dz = z1 - z0
            val len = hypotLen(dx, dz)
            if (len < 0.4f) return
            val isX = abs(dx) >= abs(dz)
            val cx = (x0 + x1) * 0.5f; val cz = (z0 + z1) * 0.5f

            // Bottom plinth rail & top molded coping rail
            if (isX) {
                addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, cx, yBot, cz, len, 0.22f, 0.42f)
                addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, cx, yBot + h - 0.18f, cz, len + 0.12f, 0.18f, 0.48f, 1.02f, 1.01f, 0.98f)
            } else {
                addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, cx, yBot, cz, 0.42f, 0.22f, len)
                addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, cx, yBot + h - 0.18f, cz, 0.48f, 0.18f, len + 0.12f, 1.02f, 1.01f, 0.98f)
            }

            // Repeating carved balusters
            val steps = max(2, (len / 1.15f).toInt())
            for (i in 1 until steps) {
                val t = i.toFloat() / steps
                val bx = x0 + dx * t
                val bz = z0 + dz * t
                addCylinder(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, bx, yBot + 0.20f, bz, 0.12f, 0.09f, h - 0.36f, 6)
            }

            // End square stone piers with optional golden urn finials
            for (end in 0..1) {
                val px = if (end == 0) x0 else x1
                val pz = if (end == 0) z0 else z1
                addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, px, yBot, pz, 0.62f, h + 0.12f, 0.62f, 1.01f, 1.00f, 0.97f)
                if (withPierFinials) {
                    addSphere(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, px, yBot + h + 0.32f, pz, 0.20f, 0.24f, 0.20f, 4, 6)
                }
            }
        }

        /** Projecting 3D Baroque Dormer Window set into a mansard roof slope. */
        fun addMansardDormer(cx: Float, yBot: Float, cz: Float, facingSouth: Boolean = true) {
            val zDir = if (facingSouth) 1f else -1f
            addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, cx, yBot, cz, 1.85f, 2.05f, 1.65f, 0.99f, 0.98f, 0.94f)
            // Dark reflective recessed dormer pane
            addBox(MatId.ROOF_SLATE, CustomWorldMat.PALACE_MANSARD, cx, yBot + 0.25f, cz + zDir * 0.80f, 1.15f, 1.45f, 0.12f, 1.35f, 1.25f, 1.08f)
            // Mini triangular limestone pediment & golden finial
            addPediment(cx, yBot + 2.02f, cz + zDir * 0.22f, 2.05f, 0.78f, 1.40f, facingSouth, withGoldenCrest = false)
            addSphere(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, cx, yBot + 2.95f, cz + zDir * 0.22f, 0.16f, 0.20f, 0.16f, 4, 6)
        }

        /** Formal Versailles manicured Cypress / Tiered Laurel Topiary in a classical limestone planter urn. */
        fun addTopiaryInUrn(cx: Float, yBot: Float, cz: Float, tallCypress: Boolean = true, scale: Float = 1f) {
            // Classical limestone planter pedestal & urn
            addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, cx, yBot, cz, 1.15f * scale, 0.55f * scale, 1.15f * scale, 0.96f, 0.94f, 0.90f)
            addCylinder(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, cx, yBot + 0.55f * scale, cz, 0.36f * scale, 0.58f * scale, 0.62f * scale, 8)
            val folY = yBot + 1.12f * scale
            if (tallCypress) {
                // Sculpted tapering royal Italian cypress (3 overlapping lush emerald conifer lobes)
                addCylinder(MatId.TREE_BARK, CustomWorldMat.NONE, cx, folY, cz, 0.14f * scale, 0.08f * scale, 1.4f * scale, 6)
                addSphere(MatId.FOLIAGE, CustomWorldMat.NONE, cx, folY + 1.15f * scale, cz, 0.82f * scale, 1.35f * scale, 0.82f * scale, 5, 8, 0.28f, 0.56f, 0.24f)
                addSphere(MatId.FOLIAGE, CustomWorldMat.NONE, cx, folY + 2.55f * scale, cz, 0.64f * scale, 1.30f * scale, 0.64f * scale, 5, 8, 0.32f, 0.62f, 0.26f)
                addSphere(MatId.FOLIAGE, CustomWorldMat.NONE, cx, folY + 3.85f * scale, cz, 0.40f * scale, 1.05f * scale, 0.40f * scale, 5, 8, 0.36f, 0.68f, 0.28f)
            } else {
                // Tiered double-sphere Versailles boxwood topiary
                addCylinder(MatId.TREE_BARK, CustomWorldMat.NONE, cx, folY, cz, 0.13f * scale, 0.11f * scale, 1.65f * scale, 6)
                addSphere(MatId.FOLIAGE, CustomWorldMat.NONE, cx, folY + 1.05f * scale, cz, 0.92f * scale, 0.84f * scale, 0.92f * scale, 5, 8, 0.30f, 0.60f, 0.24f)
                addSphere(MatId.FOLIAGE, CustomWorldMat.NONE, cx, folY + 2.20f * scale, cz, 0.60f * scale, 0.58f * scale, 0.60f * scale, 5, 8, 0.36f, 0.68f, 0.27f)
            }
        }

        /** Ornate Baroque wrought-iron & 24k gilded royal garden lamp post. */
        fun addRoyalLampPost(cx: Float, yBot: Float, cz: Float) {
            addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, cx, yBot, cz, 0.66f, 0.72f, 0.66f, 0.96f, 0.95f, 0.91f)
            addCylinder(MatId.TIMBER_DARK, CustomWorldMat.NONE, cx, yBot + 0.72f, cz, 0.14f, 0.08f, 2.75f, 6, 0.24f, 0.26f, 0.30f)
            addCylinder(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, cx, yBot + 3.45f, cz, 0.28f, 0.16f, 0.20f, 6)
            // Warm glowing amber lantern globe + gilded cap
            addSphere(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, cx, yBot + 3.88f, cz, 0.26f, 0.32f, 0.26f, 4, 6, 1.0f, 0.96f, 0.74f)
            addCylinder(MatId.TIMBER_DARK, CustomWorldMat.NONE, cx, yBot + 4.18f, cz, 0.30f, 0.04f, 0.36f, 6, 0.22f, 0.24f, 0.28f)
        }

        private fun hypotLen(a: Float, b: Float): Float = sqrt(a * a + b * b)
    }

    private class PalaceShadowBuilder {
        private var data = FloatArray(4096)
        private var size = 0

        private fun ensure(add: Int) {
            if (size + add > data.size) {
                var next = data.size * 2
                while (next < size + add) next *= 2
                data = data.copyOf(next)
            }
        }

        fun addShadow(wx: Float, wz: Float, rad: Float, stretch: Float = 1.38f, yOverride: Float? = null) {
            if (abs(wx) < 73f && abs(wz) < 63f) return
            val sx = 0.763f; val sz = 0.646f
            val px = -sz; val pz = sx
            val cx = wx + sx * rad * 0.50f
            val cz = wz + sz * rad * 0.50f
            val halfL = rad * stretch
            val halfW = rad * 1.04f
            val x0 = cx - sx * halfL - px * halfW; val z0 = cz - sz * halfL - pz * halfW
            val x1 = cx + sx * halfL - px * halfW; val z1 = cz + sz * halfL - pz * halfW
            val x2 = cx + sx * halfL + px * halfW; val z2 = cz + sz * halfL + pz * halfW
            val x3 = cx - sx * halfL + px * halfW; val z3 = cz - sz * halfL + pz * halfW
            val y0 = yOverride ?: (terrainY(x0, z0) + 0.14f)
            val y1 = yOverride ?: (terrainY(x1, z1) + 0.14f)
            val y2 = yOverride ?: (terrainY(x2, z2) + 0.14f)
            val y3 = yOverride ?: (terrainY(x3, z3) + 0.14f)
            ensure(30)
            fun emit(vx: Float, vy: Float, vz: Float, u: Float, v: Float) {
                data[size++] = vx; data[size++] = vy; data[size++] = vz
                data[size++] = u; data[size++] = v
            }
            emit(x0, y0, z0, -1f, -1f); emit(x1, y1, z1, 1f, -1f); emit(x2, y2, z2, 1f, 1f)
            emit(x0, y0, z0, -1f, -1f); emit(x2, y2, z2, 1f, 1f); emit(x3, y3, z3, -1f, 1f)
        }

        fun toArray(): FloatArray = data.copyOf(size)
    }

    private class PalaceWaterBuilder(private val ox: Float, private val oz: Float) {
        private var data = FloatArray(2048)
        private var size = 0

        private fun ensure(add: Int) {
            if (size + add > data.size) {
                var next = data.size * 2
                while (next < size + add) next *= 2
                data = data.copyOf(next)
            }
        }

        private fun emit(wx: Float, wy: Float, wz: Float, depthNeg: Float, flow: Float) {
            data[size++] = wx; data[size++] = wy; data[size++] = wz
            data[size++] = depthNeg; data[size++] = flow
        }

        /** Emits an animated turquoise water rectangle (for reflecting pools). */
        fun addWaterRect(cx: Float, cz: Float, w: Float, d: Float, y: Float, depthNeg: Float = -0.36f, flow: Float = 0.05f) {
            val x0 = ox + cx - w * 0.5f; val x1 = ox + cx + w * 0.5f
            val z0 = oz + cz - d * 0.5f; val z1 = oz + cz + d * 0.5f
            ensure(30)
            emit(x0, y, z0, depthNeg, flow)
            emit(x0, y, z1, depthNeg, flow)
            emit(x1, y, z1, depthNeg, flow)
            emit(x0, y, z0, depthNeg, flow)
            emit(x1, y, z1, depthNeg, flow)
            emit(x1, y, z0, depthNeg, flow)
        }

        /** Emits an animated turquoise octagonal/circular water disc (for the grand Baroque fountain). */
        fun addWaterDisc(cx: Float, cz: Float, rad: Float, y: Float, segs: Int = 12, depthNeg: Float = -0.44f, flow: Float = 0.14f) {
            ensure(segs * 15)
            val wcx = ox + cx; val wcz = oz + cz
            for (i in 0 until segs) {
                val a0 = (i.toFloat() / segs) * TWO_PI
                val a1 = ((i + 1).toFloat() / segs) * TWO_PI
                // CCW looking from +Y down: center -> a1 -> a0
                emit(wcx, y, wcz, depthNeg, flow)
                emit(wcx + cos(a1) * rad, y, wcz + sin(a1) * rad, depthNeg * 0.65f, flow)
                emit(wcx + cos(a0) * rad, y, wcz + sin(a0) * rad, depthNeg * 0.65f, flow)
            }
        }

        fun toArray(): FloatArray = data.copyOf(size)
    }

    // =========================================================================
    // MAIN PALACE BUILDER
    // =========================================================================
    fun buildRoyalPalace(): WorldRoyalPalaceData {
        val cx = WorldGeography.PALACE_X
        val cz = WorldGeography.PALACE_Z

        // Sample natural meadow across the entire palace terrace so the plinth sits flush with ZERO clipping or gaps
        var maxGround = Float.NEGATIVE_INFINITY
        for (gx in -36..36 step 9) {
            for (gz in -32..32 step 8) {
                val h = terrainY(cx + gx, cz + gz)
                if (h > maxGround) maxGround = h
            }
        }
        val terraceY = maxGround + 0.55f
        val palaceY = terraceY + 2.25f

        val m = PalaceMeshBuilder(cx, cz)
        val shadows = PalaceShadowBuilder()
        val water = PalaceWaterBuilder(cx, cz)

        // =====================================================================
        // 1. GRAND ROYAL TERRACE BASE & COUR D'HONNEUR MARBLE PAVING
        // =====================================================================
        // Deep ashlar limestone foundation retaining wall supporting the entire royal grounds
        m.addBox(
            MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE,
            0f, terraceY - 4.6f, 2f,
            72.0f, 4.6f, 62.0f,
            0.96f, 0.94f, 0.88f,
            uPerUnit = 0.18f, vPerUnit = 0.22f
        )
        // Outer decorative travertine coping rim along the entire royal terrace perimeter
        m.addBox(
            MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE,
            0f, terraceY - 0.15f, 2f,
            72.8f, 0.30f, 62.8f,
            1.02f, 1.00f, 0.95f,
            uPerUnit = 0.16f, vPerUnit = 0.25f
        )

        // Geometric alternating marble & honey-limestone tiles across the grand Cour d'Honneur
        val tileSize = 4.0f
        for (ix in -6..5) {
            for (iz in -1..6) {
                val tx = (ix + 0.5f) * tileSize
                val tz = (iz + 0.5f) * tileSize
                val lightTile = ((ix + iz) and 1) == 0
                val tint = if (lightTile) 1.03f else 0.89f
                m.addQuad(
                    MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE,
                    tx - tileSize * 0.49f, terraceY + 0.18f, tz + tileSize * 0.49f, 0f, 0f,
                    tx + tileSize * 0.49f, terraceY + 0.18f, tz + tileSize * 0.49f, 0.5f, 0f,
                    tx + tileSize * 0.49f, terraceY + 0.18f, tz - tileSize * 0.49f, 0.5f, 0.5f,
                    tx - tileSize * 0.49f, terraceY + 0.18f, tz - tileSize * 0.49f, 0f, 0.5f,
                    tint, tint * 0.99f, tint * 0.95f
                )
            }
        }
        // Central ceremonial golden-bordered avenue strip from Triumphal Gate -> Fountain -> Grand Staircase
        m.addQuad(
            MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE,
            -4.2f, terraceY + 0.21f, 32.5f, 0f, 0f,
            4.2f, terraceY + 0.21f, 32.5f, 1.5f, 0f,
            4.2f, terraceY + 0.21f, 3.8f, 1.5f, 5.5f,
            -4.2f, terraceY + 0.21f, 3.8f, 0f, 5.5f,
            1.05f, 1.03f, 0.97f
        )

        // =====================================================================
        // 2. ELEVATED PALACE PODIUM & GRAND CEREMONIAL IMPERIAL STAIRCASE
        // =====================================================================
        // Main U-shaped elevated stone podium carrying the Corps de Logis & both embracing wings
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, 0f, terraceY, -14.5f, 68.4f, 2.25f, 22.8f, 0.95f, 0.93f, 0.88f, uPerUnit = 0.20f)
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, -28.8f, terraceY, 1.0f, 10.8f, 2.25f, 16.5f, 0.95f, 0.93f, 0.88f, uPerUnit = 0.20f)
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, 28.8f, terraceY, 1.0f, 10.8f, 2.25f, 16.5f, 0.95f, 0.93f, 0.88f, uPerUnit = 0.20f)
        // Podium cornice lip
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, 0f, palaceY - 0.24f, -14.5f, 69.0f, 0.28f, 23.4f, 1.03f, 1.01f, 0.97f)

        // Podium front stone balustrades flanking the Grand Staircase
        m.addBalustradeRun(-23.2f, -3.1f, -7.8f, -3.1f, palaceY, 1.02f)
        m.addBalustradeRun(7.8f, -3.1f, 23.2f, -3.1f, palaceY, 1.02f)

        // Sweeping 10-step Grand Ceremonial Staircase with plush Royal Crimson Carpet
        val stairSteps = 10
        val stairW = 13.8f
        val stairStartZ = -3.1f
        val stairRunZ = 6.8f
        for (s in 0 until stairSteps) {
            val frac = (s + 1).toFloat() / stairSteps
            val stepY = terraceY + (1f - frac) * 2.25f
            val stepH = 2.25f / stairSteps + 0.04f
            val stepZ = stairStartZ + frac * stairRunZ
            val stepD = (stairRunZ / stairSteps) + 0.14f
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, 0f, stepY, stepZ, stairW, stepH, stepD, 1.02f, 1.00f, 0.96f)
            // Crimson velvet royal carpet tread + golden edge piping
            m.addBox(MatId.CANVAS_COLOR, CustomWorldMat.NONE, 0f, stepY + stepH - 0.02f, stepZ + 0.03f, 4.6f, 0.07f, stepD + 0.04f, 0.78f, 0.13f, 0.15f)
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, -2.38f, stepY + stepH - 0.01f, stepZ + 0.03f, 0.16f, 0.07f, stepD + 0.04f)
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, 2.38f, stepY + stepH - 0.01f, stepZ + 0.03f, 0.16f, 0.07f, stepD + 0.04f)
        }
        // Grand Staircase flanking limestone cheek walls & 4 golden-orb pedestal newels
        for (sx in floatArrayOf(-7.35f, 7.35f)) {
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, sx, terraceY, -0.2f, 1.15f, 2.95f, 6.2f, 0.99f, 0.97f, 0.93f)
            // Bottom pedestal newel + golden imperial orb
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, sx, terraceY, 3.65f, 1.55f, 1.85f, 1.55f, 1.02f, 1.00f, 0.96f)
            m.addCylinder(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, sx, terraceY + 1.85f, 3.65f, 0.36f, 0.24f, 0.32f, 8)
            m.addSphere(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, sx, terraceY + 2.45f, 3.65f, 0.42f, 0.42f, 0.42f, 5, 8)
            // Top pedestal newel + golden orb
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, sx, palaceY, -3.1f, 1.40f, 1.35f, 1.40f, 1.02f, 1.00f, 0.96f)
            m.addSphere(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, sx, palaceY + 1.62f, -3.1f, 0.34f, 0.38f, 0.34f, 5, 8)
        }

        // =====================================================================
        // 3. CENTRAL CORPS DE LOGIS (GRAND SOVEREIGN HALL + PORTICO + IMPERIAL DOME)
        // =====================================================================
        val corpsW = 25.6f
        val corpsD = 15.6f
        val corpsZ = -15.2f
        val corpsH = 10.6f // 2 stately Baroque palace stories (ground arcade + grand Piano Nobile)

        // Main Corps de Logis wall volume clad in custom 2-bay Baroque arched-window facade
        m.addBox(
            MatId.WALL_CREAM, CustomWorldMat.PALACE_FACADE,
            0f, palaceY, corpsZ,
            corpsW, corpsH, corpsD,
            1.00f, 0.99f, 0.96f,
            uForceX = 4.5f, uForceZ = 2.5f, vForce = 2.0f
        )
        // Mid-floor classical limestone string-course & rusticated corner quoins
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, 0f, palaceY + 5.15f, corpsZ, corpsW + 0.55f, 0.42f, corpsD + 0.55f, 1.02f, 1.00f, 0.96f)
        // Grand upper entablature cornice + 24k gilded frieze band
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, 0f, palaceY + corpsH - 0.15f, corpsZ, corpsW + 1.15f, 0.72f, corpsD + 1.15f, 1.03f, 1.01f, 0.97f)
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, 0f, palaceY + corpsH - 0.36f, corpsZ, corpsW + 0.72f, 0.22f, corpsD + 0.72f)
        // 4 monumental corner stone pilasters
        for (px in floatArrayOf(-corpsW * 0.5f, corpsW * 0.5f)) {
            for (pz in floatArrayOf(corpsZ - corpsD * 0.5f, corpsZ + corpsD * 0.5f)) {
                m.addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, px, palaceY, pz, 1.25f, corpsH, 1.25f, 1.01f, 0.99f, 0.95f)
            }
        }
        // Grand Arched Royal Bronze-and-Gold Entrance Doors centered behind the front portico
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, 0f, palaceY, corpsZ + corpsD * 0.5f + 0.14f, 4.4f, 4.7f, 0.42f, 1.03f, 1.01f, 0.97f)
        m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, 0f, palaceY, corpsZ + corpsD * 0.5f + 0.28f, 3.2f, 4.1f, 0.24f, 0.44f, 0.30f, 0.20f)
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, 0f, palaceY + 4.15f, corpsZ + corpsD * 0.5f + 0.34f, 3.6f, 0.32f, 0.26f)

        // Grand Front Corinthian Colonnade Portico (8 freestanding columns + sculpted pediment!)
        val porticoZ = corpsZ + corpsD * 0.5f + 2.8f // -4.6f
        val porticoW = 16.4f
        // Portico projecting terrace deck & roof entablature
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, 0f, palaceY - 0.10f, porticoZ - 1.1f, porticoW + 1.4f, 0.35f, 3.8f, 1.02f, 1.00f, 0.96f)
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, 0f, palaceY + corpsH - 0.45f, porticoZ - 1.2f, porticoW + 1.0f, 0.95f, 3.6f, 1.02f, 1.00f, 0.96f)
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, 0f, palaceY + corpsH - 0.62f, porticoZ + 0.62f, porticoW + 0.6f, 0.24f, 0.18f)
        val frontColXs = floatArrayOf(-7.6f, -6.1f, -3.9f, -1.95f, 1.95f, 3.9f, 6.1f, 7.6f)
        for (colX in frontColXs) {
            m.addClassicalColumn(colX, palaceY + 0.20f, porticoZ, corpsH - 0.65f, radius = 0.44f)
        }
        // Sculpted Triangular Front Pediment with 24k Gold Sunburst Crest
        m.addPediment(0f, palaceY + corpsH + 0.50f, porticoZ - 0.6f, porticoW + 0.8f, 3.25f, 2.8f, facingSouth = true, withGoldenCrest = true)

        // Symmetrical Rear Garden Loggia Portico (6 columns + rear pediment for 360-degree beauty!)
        val rearPorticoZ = corpsZ - corpsD * 0.5f - 2.3f
        val rearPorticoW = 13.6f
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, 0f, palaceY + corpsH - 0.45f, rearPorticoZ + 1.0f, rearPorticoW + 0.8f, 0.92f, 3.2f, 1.00f, 0.98f, 0.94f)
        for (colX in floatArrayOf(-6.2f, -3.8f, -1.5f, 1.5f, 3.8f, 6.2f)) {
            m.addClassicalColumn(colX, palaceY, rearPorticoZ, corpsH - 0.45f, radius = 0.40f)
        }
        m.addPediment(0f, palaceY + corpsH + 0.46f, rearPorticoZ + 0.5f, rearPorticoW + 0.6f, 2.75f, 2.4f, facingSouth = false, withGoldenCrest = true)

        // Main Corps de Logis Imperial Blue-Slate Mansard Roof + Dormer Windows
        val corpsRoofY = palaceY + corpsH + 0.55f
        m.addMansardRoof(0f, corpsRoofY, corpsZ, corpsW + 0.8f, corpsD + 0.8f, corpsW - 4.2f, corpsD - 3.6f, 3.15f, withGoldRibs = true, withCresting = true)
        for (dx in floatArrayOf(-9.6f, 9.6f)) {
            m.addMansardDormer(dx, corpsRoofY + 0.15f, corpsZ + corpsD * 0.5f - 0.55f, facingSouth = true)
            m.addMansardDormer(dx, corpsRoofY + 0.15f, corpsZ - corpsD * 0.5f + 0.55f, facingSouth = false)
        }

        // --- GRAND CENTRAL BAROQUE IMPERIAL DOME (DRUM + VERDIGRIS COPPER DOME + 12 GOLD RIBS + LANTERN) ---
        val domeBaseY = corpsRoofY + 2.95f
        // Square architectural drum plinth with 4 corner gilded urn finials
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, 0f, domeBaseY, corpsZ, 12.8f, 1.35f, 12.8f, 1.01f, 0.99f, 0.95f)
        for (ux in floatArrayOf(-5.9f, 5.9f)) {
            for (uz in floatArrayOf(corpsZ - 5.9f, corpsZ + 5.9f)) {
                m.addCylinder(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, ux, domeBaseY + 1.35f, uz, 0.36f, 0.22f, 0.72f, 8)
                addFinialCrown(m, ux, domeBaseY + 2.07f, uz, 0.34f)
            }
        }
        // 12-sided Classical Tambour Drum with arched clerestory windows & encircling colonnade!
        val drumY = domeBaseY + 1.30f
        val drumH = 3.15f
        val drumR = 5.85f
        m.addCylinder(MatId.WALL_CREAM, CustomWorldMat.PALACE_FACADE, 0f, drumY, corpsZ, drumR, drumR, drumH, 12, 1.00f, 0.99f, 0.96f, uRepeats = 6f, vRepeats = 1f, capTop = false)
        // Encircling ring of 12 classical drum columns + upper stone & gold cornice ring
        for (i in 0 until 12) {
            val a = (i.toFloat() / 12f) * TWO_PI + (PI.toFloat() / 12f)
            val colX = cos(a) * (drumR + 0.36f)
            val colZ = corpsZ + sin(a) * (drumR + 0.36f)
            m.addCylinder(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, colX, drumY, colZ, 0.24f, 0.20f, drumH - 0.15f, 6)
            m.addCylinder(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, colX, drumY + drumH - 0.35f, colZ, 0.22f, 0.32f, 0.32f, 6)
        }
        m.addCylinder(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, 0f, drumY + drumH - 0.08f, corpsZ, drumR + 0.78f, drumR + 0.85f, 0.52f, 16, 1.03f, 1.01f, 0.97f)
        m.addCylinder(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, 0f, drumY + drumH + 0.42f, corpsZ, drumR + 0.42f, drumR + 0.30f, 0.24f, 16)

        // Graceful Ribbed Verdigris-Copper Baroque Ogee Dome (multi-ring sculpted dome profile!)
        val cupBaseY = drumY + drumH + 0.52f
        val domeH = 5.45f
        val domeR = 5.80f
        val domeRings = 7
        val domeSegs = 16
        val ringRadii = FloatArray(domeRings + 1)
        val ringYs = FloatArray(domeRings + 1)
        for (ri in 0..domeRings) {
            val t = ri.toFloat() / domeRings
            // Classic Versailles / St. Paul's Baroque dome profile: full rounded shoulder, gentle ogee crown
            val radFrac = cos(t * PI.toFloat() * 0.47f).pow(0.84f) * (1f - 0.06f * sin(t * PI.toFloat()))
            val yFrac = sin(t * PI.toFloat() * 0.5f).pow(0.92f)
            ringRadii[ri] = max(1.35f, domeR * radFrac)
            ringYs[ri] = cupBaseY + domeH * yFrac
        }
        for (ri in 0 until domeRings) {
            val r0 = ringRadii[ri]; val r1 = ringRadii[ri + 1]
            val y0 = ringYs[ri]; val y1 = ringYs[ri + 1]
            for (si in 0 until domeSegs) {
                val a0 = (si.toFloat() / domeSegs) * TWO_PI
                val a1 = ((si + 1).toFloat() / domeSegs) * TWO_PI
                val ca0 = cos(a0); val sa0 = sin(a0)
                val ca1 = cos(a1); val sa1 = sin(a1)
                // Outward CCW: (a0,y0) -> (a0,y1) -> (a1,y1) -> (a1,y0)
                m.addQuad(
                    MatId.ROOF_COPPER, CustomWorldMat.NONE,
                    ca0 * r0, y0, corpsZ + sa0 * r0, si * 0.4f, 1f - ri * 0.14f,
                    ca0 * r1, y1, corpsZ + sa0 * r1, si * 0.4f, 1f - (ri + 1) * 0.14f,
                    ca1 * r1, y1, corpsZ + sa1 * r1, (si + 1) * 0.4f, 1f - (ri + 1) * 0.14f,
                    ca1 * r0, y0, corpsZ + sa1 * r0, (si + 1) * 0.4f, 1f - ri * 0.14f,
                    0.96f, 1.02f, 0.98f, 0.92f, 1.02f, 1.02f, 0.92f
                )
            }
        }
        // 12 Raised 24k Gilded Gold Leaf Meridional Ribs sweeping up the Verdigris Copper Dome!
        for (rib in 0 until 12) {
            val a = (rib.toFloat() / 12f) * TWO_PI
            val ca = cos(a); val sa = sin(a)
            for (ri in 0 until domeRings) {
                val r0 = ringRadii[ri] + 0.12f
                val r1 = ringRadii[ri + 1] + 0.12f
                m.addSlopedBeam(
                    MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD,
                    ca * r0, ringYs[ri], corpsZ + sa * r0,
                    ca * r1, ringYs[ri + 1], corpsZ + sa * r1,
                    0.22f
                )
            }
        }

        // Crowning Gilded Baroque Cupola Lantern + Royal Imperial Crown Orb & Spire
        val lanternY = ringYs[domeRings] - 0.15f
        m.addCylinder(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, 0f, lanternY, corpsZ, 1.85f, 1.75f, 0.50f, 12)
        m.addCylinder(MatId.ROOF_SLATE, CustomWorldMat.PALACE_MANSARD, 0f, lanternY + 0.45f, corpsZ, 1.15f, 1.15f, 1.95f, 8, 1.25f, 1.18f, 0.96f)
        for (i in 0 until 8) {
            val a = (i.toFloat() / 8f) * TWO_PI
            m.addCylinder(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, cos(a) * 1.48f, lanternY + 0.45f, corpsZ + sin(a) * 1.48f, 0.14f, 0.12f, 1.95f, 6)
        }
        m.addCylinder(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, 0f, lanternY + 2.38f, corpsZ, 1.72f, 1.55f, 0.30f, 12)
        m.addSphere(MatId.ROOF_COPPER, CustomWorldMat.NONE, 0f, lanternY + 2.68f, corpsZ, 1.48f, 1.18f, 1.48f, 5, 10, 0.96f, 1.04f, 0.98f)
        // Golden imperial orb & royal spire finial
        m.addCylinder(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, 0f, lanternY + 3.72f, corpsZ, 0.24f, 0.14f, 0.65f, 8)
        m.addSphere(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, 0f, lanternY + 4.62f, corpsZ, 0.48f, 0.48f, 0.48f, 6, 10)
        m.addCylinder(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, 0f, lanternY + 5.05f, corpsZ, 0.14f, 0.03f, 1.65f, 6)

        // =====================================================================
        // 4. SYMMETRICAL COLONNADED GALLERY WINGS & 4 GRAND CORNER PAVILIONS
        // =====================================================================
        val wingH = 8.6f
        val pavH = 9.5f
        for (side in intArrayOf(-1, 1)) {
            val s = side.toFloat()

            // A. Connecting Gallery Wing linking Corps de Logis to Rear Corner Pavilion
            val wingCx = s * 19.2f
            val wingCz = -15.4f
            val wingW = 13.0f
            val wingD = 11.4f
            m.addBox(
                MatId.WALL_CREAM, CustomWorldMat.PALACE_FACADE,
                wingCx, palaceY, wingCz,
                wingW, wingH, wingD,
                1.00f, 0.99f, 0.96f,
                uForceX = 2.5f, uForceZ = 2.0f, vForce = 2.0f
            )
            // Mid-story band + upper cornice + gilded trim
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, wingCx, palaceY + 4.2f, wingCz, wingW + 0.4f, 0.34f, wingD + 0.4f)
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, wingCx, palaceY + wingH - 0.12f, wingCz, wingW + 0.85f, 0.58f, wingD + 0.85f, 1.03f, 1.01f, 0.97f)
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, wingCx, palaceY + wingH - 0.32f, wingCz, wingW + 0.55f, 0.18f, wingD + 0.55f)
            // Mansard roof + 2 dormer windows front & back + sculpted stone chimney
            m.addMansardRoof(wingCx, palaceY + wingH + 0.42f, wingCz, wingW + 0.4f, wingD + 0.5f, wingW - 2.4f, wingD - 3.2f, 2.75f, withGoldRibs = false, withCresting = true)
            for (dw in floatArrayOf(-3.1f, 3.1f)) {
                m.addMansardDormer(wingCx + dw, palaceY + wingH + 0.55f, wingCz + wingD * 0.5f - 0.45f, facingSouth = true)
                m.addMansardDormer(wingCx + dw, palaceY + wingH + 0.55f, wingCz - wingD * 0.5f + 0.45f, facingSouth = false)
            }
            // Ornate palace limestone chimney stack
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, wingCx, palaceY + wingH + 2.4f, wingCz - 1.2f, 1.65f, 2.5f, 1.35f, 0.96f, 0.94f, 0.90f)
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, wingCx, palaceY + wingH + 4.8f, wingCz - 1.2f, 1.95f, 0.32f, 1.65f, 1.02f, 1.00f, 0.96f)

            // B. Rear Corner Pavilion (at lx = ±28.8, lz = -16.8)
            val rearPavX = s * 28.8f
            val rearPavZ = -16.8f
            buildCornerPavilion(m, rearPavX, palaceY, rearPavZ, 9.6f, 10.6f, pavH, facingFront = false, outerSign = s)

            // C. Forward Embracing Cloister Gallery connecting Rear Pavilion -> Front Pavilion
            val clCx = s * 28.8f
            val clCz = -6.0f
            val clW = 8.4f
            val clD = 11.4f
            m.addBox(
                MatId.WALL_CREAM, CustomWorldMat.PALACE_FACADE,
                clCx, palaceY, clCz,
                clW, wingH - 0.4f, clD,
                0.99f, 0.98f, 0.95f,
                uForceX = 1.5f, uForceZ = 2.0f, vForce = 2.0f
            )
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, clCx, palaceY + wingH - 0.52f, clCz, clW + 0.75f, 0.54f, clD + 0.65f, 1.02f, 1.00f, 0.96f)
            m.addMansardRoof(clCx, palaceY + wingH, clCz, clW + 0.4f, clD + 0.3f, clW - 2.6f, clD - 2.2f, 2.55f, withGoldRibs = false, withCresting = true)
            // Inner courtyard colonnade arcade pillars lining the Cour d'Honneur!
            val innerColX = s * (28.8f - clW * 0.5f - 0.45f)
            for (czOff in floatArrayOf(-9.6f, -6.0f, -2.4f)) {
                m.addClassicalColumn(innerColX, palaceY, czOff, wingH - 0.55f, radius = 0.34f)
            }

            // D. Proud Front Cour d'Honneur Pavilion (at lx = ±28.8, lz = +3.8)
            val frontPavX = s * 28.8f
            val frontPavZ = 3.8f
            buildCornerPavilion(m, frontPavX, palaceY, frontPavZ, 9.8f, 9.8f, pavH, facingFront = true, outerSign = s)
        }

        // =====================================================================
        // 5. CENTERPIECE 3-TIER BAROQUE MARBLE FOUNTAIN & TWIN REFLECTING POOLS
        // =====================================================================
        val fountZ = 14.0f
        // Octagonal stepped limestone fountain basin rim
        m.addCylinder(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, 0f, terraceY + 0.16f, fountZ, 6.2f, 6.0f, 0.36f, 12, 1.02f, 1.00f, 0.96f)
        // Outer sculpted rim wall (12 segments forming hollow octagonal basin so animated water shines inside!)
        val fSegs = 12
        val fOuterR = 5.45f
        val fInnerR = 4.65f
        for (i in 0 until fSegs) {
            val a0 = (i.toFloat() / fSegs) * TWO_PI
            val a1 = ((i + 1).toFloat() / fSegs) * TWO_PI
            val mx = cos((a0 + a1) * 0.5f) * ((fOuterR + fInnerR) * 0.5f)
            val mz = fountZ + sin((a0 + a1) * 0.5f) * ((fOuterR + fInnerR) * 0.5f)
            val segW = 2f * fOuterR * sin(PI.toFloat() / fSegs) + 0.18f
            // Emit angled rim coping block using rotated quad corners
            val ca0 = cos(a0); val sa0 = sin(a0)
            val ca1 = cos(a1); val sa1 = sin(a1)
            val yB = terraceY + 0.45f; val yT = terraceY + 1.28f
            // Outer rim face
            m.addQuad(
                MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE,
                ca0 * fOuterR, yB, fountZ + sa0 * fOuterR, 0f, 0.5f,
                ca0 * fOuterR, yT, fountZ + sa0 * fOuterR, 0f, 0f,
                ca1 * fOuterR, yT, fountZ + sa1 * fOuterR, segW * 0.3f, 0f,
                ca1 * fOuterR, yB, fountZ + sa1 * fOuterR, segW * 0.3f, 0.5f,
                1.00f, 0.98f, 0.94f
            )
            // Top rim coping shelf
            m.addQuad(
                MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE,
                ca0 * fOuterR, yT, fountZ + sa0 * fOuterR, 0f, 0f,
                ca0 * fInnerR, yT, fountZ + sa0 * fInnerR, 0f, 0.3f,
                ca1 * fInnerR, yT, fountZ + sa1 * fInnerR, segW * 0.3f, 0.3f,
                ca1 * fOuterR, yT, fountZ + sa1 * fOuterR, segW * 0.3f, 0f,
                1.04f, 1.02f, 0.98f
            )
            // Inner basin wall
            m.addQuad(
                MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE,
                ca1 * fInnerR, yB, fountZ + sa1 * fInnerR, 0f, 0.5f,
                ca1 * fInnerR, yT, fountZ + sa1 * fInnerR, 0f, 0f,
                ca0 * fInnerR, yT, fountZ + sa0 * fInnerR, segW * 0.3f, 0f,
                ca0 * fInnerR, yB, fountZ + sa0 * fInnerR, segW * 0.3f, 0.5f,
                0.86f, 0.90f, 0.92f
            )
            // Decorative golden bronze medallion on every second outer face
            if (i % 2 == 0) {
                m.addSphere(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, mx * 1.08f, terraceY + 0.88f, fountZ + (mz - fountZ) * 1.08f, 0.22f, 0.22f, 0.22f, 4, 6)
            }
        }
        // Live sparkling animated turquoise water filling the grand octagonal fountain basin!
        water.addWaterDisc(0f, fountZ, fInnerR + 0.08f, terraceY + 1.04f, segs = 12, depthNeg = -0.42f, flow = 0.16f)

        // Sculpted 3-Tier Marble & 24k Gold Central Fountain Spire
        m.addCylinder(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, 0f, terraceY + 0.50f, fountZ, 1.65f, 1.10f, 1.75f, 10)
        // Lower scalloped marble catch-basin
        m.addCylinder(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, 0f, terraceY + 2.15f, fountZ, 1.15f, 2.55f, 0.68f, 12, 1.03f, 1.01f, 0.97f)
        water.addWaterDisc(0f, fountZ, 2.32f, terraceY + 2.86f, segs = 10, depthNeg = -0.25f, flow = 0.22f)
        // Mid gilded pedestal + upper basin
        m.addCylinder(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, 0f, terraceY + 2.75f, fountZ, 0.62f, 0.45f, 1.35f, 10)
        m.addCylinder(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, 0f, terraceY + 4.02f, fountZ, 0.55f, 1.45f, 0.48f, 10, 1.04f, 1.02f, 0.98f)
        // Crowning golden royal fountain statue orb & water jet spire
        m.addCylinder(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, 0f, terraceY + 4.48f, fountZ, 0.34f, 0.18f, 1.05f, 8)
        m.addSphere(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, 0f, terraceY + 5.75f, fountZ, 0.42f, 0.52f, 0.42f, 5, 8)
        m.addCylinder(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, 0f, terraceY + 6.22f, fountZ, 0.12f, 0.03f, 0.85f, 6)

        // Twin Symmetrical Reflecting Pools & Formal Versailles Parterre Gardens flanking Cour d'Honneur
        for (side in intArrayOf(-1, 1)) {
            val s = side.toFloat()
            val poolX = s * 15.8f
            val poolZ = 16.2f
            val poolW = 7.6f
            val poolD = 11.2f
            // Beveled limestone pool coping surround (4 border walls)
            val rimH = 0.68f
            val rimT = 0.62f
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, poolX, terraceY + 0.16f, poolZ + poolD * 0.5f, poolW + rimT, rimH, rimT, 1.02f, 1.00f, 0.96f)
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, poolX, terraceY + 0.16f, poolZ - poolD * 0.5f, poolW + rimT, rimH, rimT, 1.02f, 1.00f, 0.96f)
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, poolX - poolW * 0.5f, terraceY + 0.16f, poolZ, rimT, rimH, poolD + rimT, 1.02f, 1.00f, 0.96f)
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, poolX + poolW * 0.5f, terraceY + 0.16f, poolZ, rimT, rimH, poolD + rimT, 1.02f, 1.00f, 0.96f)
            // Live shimmering turquoise reflecting pool water!
            water.addWaterRect(poolX, poolZ, poolW - 0.55f, poolD - 0.55f, terraceY + 0.68f, depthNeg = -0.34f, flow = 0.06f)

            // Formal Versailles emerald boxwood broderie hedge border + vibrant flowerbeds outside each pool
            val hedgeX = s * 25.4f
            m.addBox(MatId.FOLIAGE, CustomWorldMat.NONE, hedgeX, terraceY + 0.16f, 17.8f, 6.8f, 0.68f, 14.5f, 0.26f, 0.54f, 0.22f)
            // Inner recessed vibrant rose & marigold flowerbed parterre
            m.addBox(MatId.FOLIAGE, CustomWorldMat.NONE, hedgeX, terraceY + 0.80f, 17.8f, 5.2f, 0.24f, 12.6f, 0.34f, 0.64f, 0.26f)
            // Geometric crimson rose & royal gold flower clusters arranged symmetrically inside the broderie
            for (fz in floatArrayOf(13.2f, 15.5f, 17.8f, 20.1f, 22.4f)) {
                m.addSphere(MatId.CANVAS_COLOR, CustomWorldMat.NONE, hedgeX - 1.2f, terraceY + 1.14f, fz, 0.72f, 0.38f, 0.72f, 4, 6, 0.86f, 0.20f, 0.26f)
                m.addSphere(MatId.CANVAS_COLOR, CustomWorldMat.NONE, hedgeX + 1.2f, terraceY + 1.14f, fz, 0.72f, 0.38f, 0.72f, 4, 6, 0.94f, 0.76f, 0.22f)
                m.addSphere(MatId.CANVAS_COLOR, CustomWorldMat.NONE, hedgeX, terraceY + 1.16f, fz, 0.58f, 0.36f, 0.58f, 4, 6, 0.62f, 0.38f, 0.82f)
            }
            // Sculpted Cypress & Tiered Laurel Topiary Urns framing the courtyard & pools
            m.addTopiaryInUrn(poolX - 4.4f, terraceY + 0.18f, poolZ - 6.2f, tallCypress = true, scale = 1.05f)
            m.addTopiaryInUrn(poolX + 4.4f, terraceY + 0.18f, poolZ - 6.2f, tallCypress = false, scale = 1.00f)
            m.addTopiaryInUrn(poolX - 4.4f, terraceY + 0.18f, poolZ + 6.2f, tallCypress = false, scale = 1.00f)
            m.addTopiaryInUrn(poolX + 4.4f, terraceY + 0.18f, poolZ + 6.2f, tallCypress = true, scale = 1.05f)
            m.addTopiaryInUrn(s * 11.2f, terraceY + 0.18f, 5.2f, tallCypress = true, scale = 1.12f)
            m.addTopiaryInUrn(s * 20.2f, terraceY + 0.18f, 5.2f, tallCypress = false, scale = 1.02f)

            // Royal garden lamp posts along the ceremonial fountain avenue
            m.addRoyalLampPost(s * 5.2f, terraceY + 0.18f, 6.2f)
            m.addRoyalLampPost(s * 6.8f, terraceY + 0.18f, 14.0f)
            m.addRoyalLampPost(s * 5.2f, terraceY + 0.18f, 22.8f)

            // Rear Royal Formal Boxwood Hedge & Topiaries behind the palace wings
            m.addBox(MatId.FOLIAGE, CustomWorldMat.NONE, s * 17.5f, terraceY + 0.16f, -26.8f, 18.0f, 0.85f, 3.6f, 0.26f, 0.54f, 0.22f)
            m.addTopiaryInUrn(s * 10.5f, terraceY + 0.18f, -26.8f, tallCypress = true, scale = 1.15f)
            m.addTopiaryInUrn(s * 24.5f, terraceY + 0.18f, -26.8f, tallCypress = true, scale = 1.15f)
        }

        // =====================================================================
        // 6. PERIMETER GILDED WROUGHT-IRON FENCE, TRIUMPHAL GATE & GUARD PAVILIONS
        // =====================================================================
        val gateZ = 30.8f
        // Front perimeter fence left & right of Triumphal Gate
        buildGildedFenceRun(m, -34.2f, gateZ, -18.2f, gateZ, terraceY + 0.16f)
        buildGildedFenceRun(m, -12.6f, gateZ, -7.2f, gateZ, terraceY + 0.16f)
        buildGildedFenceRun(m, 7.2f, gateZ, 12.6f, gateZ, terraceY + 0.16f)
        buildGildedFenceRun(m, 18.2f, gateZ, 34.2f, gateZ, terraceY + 0.16f)
        // Side perimeter fences enclosing the forward courtyard
        buildGildedFenceRun(m, -34.2f, 9.2f, -34.2f, gateZ, terraceY + 0.16f)
        buildGildedFenceRun(m, 34.2f, 9.2f, 34.2f, gateZ, terraceY + 0.16f)

        // Monumental Triple-Arch Triumphal Royal Entry Gate at (0, terraceY, gateZ)
        for (gx in floatArrayOf(-7.0f, -3.5f, 3.5f, 7.0f)) {
            val isMain = abs(gx) < 5.0f
            val pH = if (isMain) 5.8f else 4.6f
            val pW = if (isMain) 1.65f else 1.35f
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, gx, terraceY + 0.16f, gateZ, pW, pH, pW, 1.02f, 1.00f, 0.96f)
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, gx, terraceY + 0.16f + pH, gateZ, pW + 0.36f, 0.34f, pW + 0.36f, 1.04f, 1.02f, 0.98f)
            // Gilded royal crown orb finial atop each gate pier
            addFinialCrown(m, gx, terraceY + 0.50f + pH, gateZ, if (isMain) 0.44f else 0.32f)
        }
        // Ornate 24k Gold Ironwork Arch spanning the grand central carriage gateway!
        val archSegs = 10
        val archSpan = 3.5f
        for (i in 0 until archSegs) {
            val a0 = PI.toFloat() * (i.toFloat() / archSegs)
            val a1 = PI.toFloat() * ((i + 1).toFloat() / archSegs)
            val x0 = -cos(a0) * archSpan; val y0 = terraceY + 5.75f + sin(a0) * 2.25f
            val x1 = -cos(a1) * archSpan; val y1 = terraceY + 5.75f + sin(a1) * 2.25f
            m.addSlopedBeam(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, x0, y0, gateZ, x1, y1, gateZ, 0.24f)
            m.addSlopedBeam(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, x0 * 0.92f, y0 - 0.38f, gateZ, x1 * 0.92f, y1 - 0.38f, gateZ, 0.16f)
        }
        // Central gilded imperial crown & sunburst crest at apex of Triumphal Gate Arch
        m.addSphere(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, 0f, terraceY + 8.35f, gateZ, 0.62f, 0.52f, 0.36f, 5, 8)
        m.addCylinder(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, 0f, terraceY + 8.82f, gateZ, 0.14f, 0.03f, 0.95f, 6)

        // Two Proud Crimson & Gold Royal Banner Flagpoles flanking the Grand Gate!
        for (side in intArrayOf(-1, 1)) {
            val fx = side * 9.8f
            val fz = gateZ + 1.2f
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, fx, terraceY + 0.16f, fz, 1.15f, 0.95f, 1.15f)
            m.addCylinder(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, fx, terraceY + 1.10f, fz, 0.11f, 0.07f, 7.6f, 6)
            m.addSphere(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, fx, terraceY + 8.85f, fz, 0.22f, 0.22f, 0.22f, 4, 6)
            // Crimson velvet royal pennant with gilded trim hanging gracefully
            m.addBox(MatId.CANVAS_COLOR, CustomWorldMat.NONE, fx + side * 0.85f, terraceY + 5.85f, fz, 1.55f, 2.55f, 0.08f, 0.82f, 0.14f, 0.16f)
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, fx + side * 0.85f, terraceY + 8.38f, fz, 1.62f, 0.14f, 0.14f)
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, fx + side * 0.85f, terraceY + 5.80f, fz, 1.55f, 0.14f, 0.12f)
        }

        // Symmetrical Royal Guard Pavilions at lx = ±15.4, lz = gateZ
        for (side in intArrayOf(-1, 1)) {
            val gx = side * 15.4f
            m.addBox(MatId.WALL_CREAM, CustomWorldMat.PALACE_FACADE, gx, terraceY + 0.16f, gateZ, 5.2f, 4.4f, 4.8f, 1.00f, 0.99f, 0.96f, uForceX = 1.0f, uForceZ = 1.0f, vForce = 1.0f)
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, gx, terraceY + 4.48f, gateZ, 5.65f, 0.36f, 5.25f, 1.03f, 1.01f, 0.97f)
            m.addMansardRoof(gx, terraceY + 4.82f, gateZ, 5.5f, 5.1f, 2.2f, 2.0f, 2.15f, withGoldRibs = true, withCresting = false)
            addFinialCrown(m, gx, terraceY + 6.95f, gateZ, 0.28f)
        }

        // Broad Ceremonial Outer Approach Steps descending gracefully from Triumphal Gate onto the natural meadow
        val outerSteps = 6
        val outerStartZ = 33.4f
        val groundOutsideY = terrainY(cx, cz + 40.5f)
        val dropH = max(0.6f, terraceY - groundOutsideY)
        for (s in 0 until outerSteps) {
            val t = (s + 1).toFloat() / outerSteps
            val sy = terraceY - dropH * t
            val sh = (dropH / outerSteps) + 0.18f
            val sz = outerStartZ + s * 0.88f
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, 0f, sy - 0.6f, sz, 11.4f + s * 0.45f, sh + 0.6f, 0.96f, 1.00f, 0.98f, 0.94f)
        }
        // Ceremonial approach avenue lamp posts & royal cypresses welcoming visitors from the valley
        for (az in floatArrayOf(38.5f, 44.5f)) {
            for (side in intArrayOf(-1, 1)) {
                val ax = side * 7.8f
                val ay = terrainY(cx + ax, cz + az) - 0.15f
                m.addTopiaryInUrn(ax, ay, az, tallCypress = true, scale = 1.15f)
                m.addRoyalLampPost(side * 5.6f, terrainY(cx + side * 5.6f, cz + az) - 0.10f, az)
                shadows.addShadow(cx + ax, cz + az, 2.4f, 1.38f)
            }
        }

        // =====================================================================
        // 7. SOFT DIRECTIONAL AFTERNOON CAST SHADOWS
        // =====================================================================
        shadows.addShadow(cx, cz - 15.2f, 19.5f, 1.34f, terraceY + 0.19f)
        shadows.addShadow(cx - 28.8f, cz - 16.8f, 9.8f, 1.35f)
        shadows.addShadow(cx + 28.8f, cz - 16.8f, 9.8f, 1.35f)
        shadows.addShadow(cx - 28.8f, cz + 3.8f, 9.5f, 1.34f, terraceY + 0.19f)
        shadows.addShadow(cx + 28.8f, cz + 3.8f, 9.5f, 1.34f, terraceY + 0.19f)
        shadows.addShadow(cx, cz + fountZ, 6.2f, 1.25f, terraceY + 0.19f)
        shadows.addShadow(cx - 15.4f, cz + gateZ, 5.2f, 1.30f)
        shadows.addShadow(cx + 15.4f, cz + gateZ, 5.2f, 1.30f)
        shadows.addShadow(cx, cz + gateZ, 6.4f, 1.26f)

        return WorldRoyalPalaceData(
            matChunks = m.build(),
            shadowVerts = shadows.toArray(),
            waterVerts = water.toArray()
        )
    }

    /** Grand square Baroque Corner Pavilion with quoins, pediment, mansard dome, golden hip ribs & spire. */
    private fun buildCornerPavilion(
        m: PalaceMeshBuilder,
        cx: Float, yBot: Float, cz: Float,
        w: Float, d: Float, h: Float,
        facingFront: Boolean,
        outerSign: Float
    ) {
        m.addBox(
            MatId.WALL_CREAM, CustomWorldMat.PALACE_FACADE,
            cx, yBot, cz,
            w, h, d,
            1.01f, 0.99f, 0.96f,
            uForceX = 1.5f, uForceZ = 1.5f, vForce = 2.0f
        )
        // Mid-story stone stringcourse + projecting upper cornice + golden frieze
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, cx, yBot + h * 0.48f, cz, w + 0.45f, 0.36f, d + 0.45f)
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, cx, yBot + h - 0.10f, cz, w + 0.95f, 0.62f, d + 0.95f, 1.03f, 1.01f, 0.97f)
        m.addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, cx, yBot + h - 0.30f, cz, w + 0.60f, 0.20f, d + 0.60f)

        // 4 rusticated corner stone pilasters
        for (px in floatArrayOf(cx - w * 0.5f, cx + w * 0.5f)) {
            for (pz in floatArrayOf(cz - d * 0.5f, cz + d * 0.5f)) {
                m.addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, px, yBot, pz, 0.95f, h, 0.95f, 1.01f, 0.99f, 0.95f)
            }
        }

        // Front portico paired columns & triangular pediment on the two forward Cour d'Honneur pavilions
        if (facingFront) {
            val pZ = cz + d * 0.5f + 0.85f
            for (colOff in floatArrayOf(-2.8f, -1.5f, 1.5f, 2.8f)) {
                m.addClassicalColumn(cx + colOff, yBot, pZ, h - 0.25f, radius = 0.30f)
            }
            m.addPediment(cx, yBot + h + 0.46f, cz + d * 0.5f + 0.2f, w * 0.82f, 2.15f, 1.75f, facingSouth = true, withGoldenCrest = true)
        } else {
            // Side accent pediment on rear pavilions
            m.addPediment(cx, yBot + h + 0.46f, cz - d * 0.5f - 0.1f, w * 0.72f, 1.85f, 1.45f, facingSouth = false, withGoldenCrest = false)
        }

        // Curved 4-sided Imperial Blue-Slate Pavilion Mansard Dome + 4 Golden Hip Ribs + Spire Finial
        val roofY = yBot + h + 0.48f
        m.addMansardRoof(cx, roofY, cz, w + 0.6f, d + 0.6f, w * 0.48f, d * 0.48f, 3.85f, withGoldRibs = true, withCresting = true)
        m.addMansardDormer(cx, roofY + 0.22f, cz + (if (facingFront) d * 0.5f - 0.55f else -d * 0.5f + 0.55f), facingSouth = facingFront)
        // Pavilion crowning mini cupola orb & golden royal spire
        val tipY = roofY + 3.85f
        m.addCylinder(MatId.ROOF_COPPER, CustomWorldMat.NONE, cx, tipY, cz, 1.15f, 0.38f, 1.25f, 8, 0.96f, 1.03f, 0.98f)
        addFinialCrown(m, cx, tipY + 1.25f, cz, 0.34f)
        // Outer facade decorative stone pier urn
        m.addSphere(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, cx + outerSign * (w * 0.5f + 0.2f), yBot + h + 0.72f, cz, 0.24f, 0.28f, 0.24f, 4, 6)
    }

    /** Classical gilded crown pedestal + 24k orb + slender spire finial. */
    private fun addFinialCrown(m: PalaceMeshBuilder, cx: Float, yBot: Float, cz: Float, rad: Float) {
        m.addCylinder(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, cx, yBot, cz, rad * 0.72f, rad * 0.45f, rad * 0.9f, 8)
        m.addSphere(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, cx, yBot + rad * 1.55f, cz, rad, rad, rad, 5, 8)
        m.addCylinder(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, cx, yBot + rad * 2.45f, cz, rad * 0.28f, 0.03f, rad * 2.4f, 6)
    }

    /** Limestone low-wall + dark wrought-iron palings + gilded spear tips + classical stone piers. */
    private fun buildGildedFenceRun(
        m: PalaceMeshBuilder,
        x0: Float, z0: Float, x1: Float, z1: Float,
        yBot: Float
    ) {
        val dx = x1 - x0; val dz = z1 - z0
        val len = sqrt(dx * dx + dz * dz)
        if (len < 0.8f) return
        val isX = abs(dx) >= abs(dz)
        val cx = (x0 + x1) * 0.5f; val cz = (z0 + z1) * 0.5f

        // Rusticated stone base wall & coping
        if (isX) {
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, cx, yBot, cz, len, 0.92f, 0.58f, 0.97f, 0.95f, 0.91f)
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, cx, yBot + 0.92f, cz, len + 0.12f, 0.18f, 0.72f, 1.02f, 1.00f, 0.96f)
            // Upper & lower dark wrought-iron horizontal rails + gilded top spear bar
            m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, cx, yBot + 1.40f, cz, len, 0.12f, 0.12f, 0.22f, 0.24f, 0.28f)
            m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, cx, yBot + 2.75f, cz, len, 0.12f, 0.12f, 0.22f, 0.24f, 0.28f)
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, cx, yBot + 2.98f, cz, len, 0.12f, 0.10f)
        } else {
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, cx, yBot, cz, 0.58f, 0.92f, len, 0.97f, 0.95f, 0.91f)
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, cx, yBot + 0.92f, cz, 0.72f, 0.18f, len + 0.12f, 1.02f, 1.00f, 0.96f)
            m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, cx, yBot + 1.40f, cz, 0.12f, 0.12f, len, 0.22f, 0.24f, 0.28f)
            m.addBox(MatId.TIMBER_DARK, CustomWorldMat.NONE, cx, yBot + 2.75f, cz, 0.12f, 0.12f, len, 0.22f, 0.24f, 0.28f)
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, cx, yBot + 2.98f, cz, 0.10f, 0.12f, len)
        }

        // Repeating wrought-iron vertical pickets with gilded spear tips
        val picketCount = max(2, (len / 0.85f).toInt())
        for (i in 1 until picketCount) {
            val t = i.toFloat() / picketCount
            val px = x0 + dx * t; val pz = z0 + dz * t
            m.addCylinder(MatId.TIMBER_DARK, CustomWorldMat.NONE, px, yBot + 1.08f, pz, 0.05f, 0.05f, 1.92f, 4, 0.22f, 0.24f, 0.28f)
            m.addCylinder(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, px, yBot + 2.98f, pz, 0.08f, 0.02f, 0.34f, 4)
        }

        // Classical stone fence piers every ~6.5 units with gilded golden orbs
        val pierSpans = max(1, (len / 6.5f).toInt())
        for (i in 0..pierSpans) {
            val t = i.toFloat() / pierSpans
            val px = x0 + dx * t; val pz = z0 + dz * t
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, px, yBot, pz, 0.96f, 3.25f, 0.96f, 1.01f, 0.99f, 0.95f)
            m.addBox(MatId.STONE_LIGHT, CustomWorldMat.PALACE_LIMESTONE, px, yBot + 3.25f, pz, 1.16f, 0.24f, 1.16f, 1.04f, 1.02f, 0.98f)
            m.addSphere(MatId.STONE_LIGHT, CustomWorldMat.PALACE_GOLD, px, yBot + 3.74f, pz, 0.26f, 0.28f, 0.26f, 4, 6)
        }
    }
}
