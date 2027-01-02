package com.example.anno3d

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

enum class WildlifeSpecies(
    val shape: WildlifeBodyShape,
    val labelKo: String,
    val baseScale: Float,
    val moveSpeed: Float,
    val tintR: Float,
    val tintG: Float,
    val tintB: Float
) {
    GRIZZLY_BEAR(WildlifeBodyShape.BEAR, "갈색 불곰", 2.08f, 0.36f, 0.72f, 0.47f, 0.28f),
    CINNAMON_BEAR(WildlifeBodyShape.BEAR, "숲 불곰", 1.92f, 0.40f, 0.86f, 0.58f, 0.35f),
    ASIATIC_BLACK_BEAR(WildlifeBodyShape.BEAR, "반달가슴곰", 1.84f, 0.42f, 0.28f, 0.28f, 0.32f),
    POLAR_BEAR(WildlifeBodyShape.BEAR, "북극곰", 2.24f, 0.34f, 0.98f, 0.97f, 0.94f),
    WILD_COTTONTAIL(WildlifeBodyShape.RABBIT, "야생 산토끼", 1.30f, 0.84f, 0.84f, 0.67f, 0.49f),
    SNOW_RABBIT(WildlifeBodyShape.RABBIT, "하얀 눈토끼", 1.34f, 0.88f, 1.00f, 0.99f, 0.96f),
    CREAM_RABBIT(WildlifeBodyShape.RABBIT, "크림 토끼", 1.24f, 0.86f, 0.96f, 0.82f, 0.62f),
    SILVER_RABBIT(WildlifeBodyShape.RABBIT, "은빛 산토끼", 1.22f, 0.88f, 0.80f, 0.81f, 0.86f),
    CINNAMON_LOP(WildlifeBodyShape.RABBIT, "시나몬 토끼", 1.28f, 0.85f, 0.90f, 0.58f, 0.36f)
}

enum class WildlifeBodyShape {
    BEAR,
    RABBIT
}

data class WildlifeActor(
    val species: WildlifeSpecies,
    val localCx: Float,
    val localCz: Float,
    val orbitRx: Float,
    val orbitRz: Float,
    val orbitFreq: Float,
    val phase: Float,
    val scale: Float,
    val tintR: Float,
    val tintG: Float,
    val tintB: Float,
    val clockwise: Float,
    val hopPeriod: Float
)

data class WildlifeGroup(
    val id: String,
    val type: WildlifeHotspotType,
    val cx: Float,
    val cz: Float,
    val radius: Float,
    val animals: List<WildlifeActor>
)

data class WildlifeUnitMeshes(
    val bearVerts: FloatArray,
    val rabbitVerts: FloatArray
)

/**
 * Builds sculpted 3D Bear & Rabbit meshes (11-float PBR vertex layout for GPU quadruped & hop
 * shaders) and populates concentrated terrestrial wildlife herds across all Bear Territories
 * and Rabbit Warrens on every map mode.
 */
object WorldWildlifeBuilder {

    private const val VERTEX_FLOATS = 11
    private const val TWO_PI = (PI * 2.0).toFloat()

    private fun lin(c: Float): Float = c.coerceIn(0f, 1f).pow(2.2f)

    private fun hash01(seed: Int, salt: Int): Float {
        var x = seed * 374761393 + salt * 668265263
        x = (x xor (x ushr 13)) * 1274126177
        x = x xor (x ushr 16)
        return (x and 0x7FFFFFFF).toFloat() / 0x7FFFFFFF.toFloat()
    }

    private class MeshBuf {
        var data = FloatArray(2048 * VERTEX_FLOATS)
        var size = 0

        private fun ensure(addFloats: Int) {
            val need = size + addFloats
            if (need > data.size) data = data.copyOf(max(data.size * 2, need))
        }

        private fun emitVertex(
            px: Float, py: Float, pz: Float,
            nx: Float, ny: Float, nz: Float,
            u: Float, v: Float,
            sr: Float, sg: Float, sb: Float
        ) {
            var cnx = nx; var cny = ny; var cnz = nz
            val nLen = sqrt(cnx * cnx + cny * cny + cnz * cnz)
            if (nLen > 1e-6f) {
                cnx /= nLen; cny /= nLen; cnz /= nLen
            } else {
                cnx = 0f; cny = 1f; cnz = 0f
            }
            data[size++] = px; data[size++] = py; data[size++] = pz
            data[size++] = cnx; data[size++] = cny; data[size++] = cnz
            data[size++] = u; data[size++] = v
            data[size++] = lin(sr); data[size++] = lin(sg); data[size++] = lin(sb)
        }

        fun pushSmoothTri(
            x0: Float, y0: Float, z0: Float, nx0: Float, ny0: Float, nz0: Float, u0: Float, v0: Float, r0: Float, g0: Float, b0: Float,
            x1: Float, y1: Float, z1: Float, nx1: Float, ny1: Float, nz1: Float, u1: Float, v1: Float, r1: Float, g1: Float, b1: Float,
            x2: Float, y2: Float, z2: Float, nx2: Float, ny2: Float, nz2: Float, u2: Float, v2: Float, r2: Float, g2: Float, b2: Float,
            doubleSided: Boolean = false
        ) {
            ensure(if (doubleSided) 6 * VERTEX_FLOATS else 3 * VERTEX_FLOATS)
            emitVertex(x0, y0, z0, nx0, ny0, nz0, u0, v0, r0, g0, b0)
            emitVertex(x1, y1, z1, nx1, ny1, nz1, u1, v1, r1, g1, b1)
            emitVertex(x2, y2, z2, nx2, ny2, nz2, u2, v2, r2, g2, b2)
            if (doubleSided) {
                emitVertex(x0, y0, z0, -nx0, -ny0, -nz0, u0, v0, r0 * 0.94f, g0 * 0.94f, b0 * 0.94f)
                emitVertex(x2, y2, z2, -nx2, -ny2, -nz2, u2, v2, r2 * 0.94f, g2 * 0.94f, b2 * 0.94f)
                emitVertex(x1, y1, z1, -nx1, -ny1, -nz1, u1, v1, r1 * 0.94f, g1 * 0.94f, b1 * 0.94f)
            }
        }

        fun pushTri(
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            x2: Float, y2: Float, z2: Float,
            sr: Float, sg: Float, sb: Float,
            doubleSided: Boolean = false
        ) {
            val ux = x1 - x0; val uy = y1 - y0; val uz = z1 - z0
            val vx = x2 - x0; val vy = y2 - y0; val vz = z2 - z0
            var nx = uy * vz - uz * vy
            var ny = uz * vx - ux * vz
            var nz = ux * vy - uy * vx
            val len = sqrt(nx * nx + ny * ny + nz * nz)
            if (len > 1e-6f) { nx /= len; ny /= len; nz /= len } else { nx = 0f; ny = 1f; nz = 0f }
            val lr = lin(sr); val lg = lin(sg); val lb = lin(sb)
            ensure(if (doubleSided) 6 * VERTEX_FLOATS else 3 * VERTEX_FLOATS)
            fun emit(px: Float, py: Float, pz: Float, cnx: Float, cny: Float, cnz: Float, m: Float) {
                data[size++] = px; data[size++] = py; data[size++] = pz
                data[size++] = cnx; data[size++] = cny; data[size++] = cnz
                data[size++] = 0.5f; data[size++] = 0.5f
                data[size++] = lr * m; data[size++] = lg * m; data[size++] = lb * m
            }
            emit(x0, y0, z0, nx, ny, nz, 1.0f)
            emit(x1, y1, z1, nx, ny, nz, 1.0f)
            emit(x2, y2, z2, nx, ny, nz, 1.0f)
            if (doubleSided) {
                emit(x0, y0, z0, -nx, -ny, -nz, 0.92f)
                emit(x2, y2, z2, -nx, -ny, -nz, 0.92f)
                emit(x1, y1, z1, -nx, -ny, -nz, 0.92f)
            }
        }

        /** Adds a sculpted organic ellipsoid (flat-shaded helper preserved for Bear). */
        fun addEllipsoid(
            cx: Float, cy: Float, cz: Float,
            rx: Float, ry: Float, rz: Float,
            sr: Float, sg: Float, sb: Float,
            stacks: Int = 5,
            slices: Int = 8
        ) {
            for (i in 0 until stacks) {
                val p0 = -PI.toFloat() * 0.5f + PI.toFloat() * i / stacks
                val p1 = -PI.toFloat() * 0.5f + PI.toFloat() * (i + 1) / stacks
                val cp0 = cos(p0); val sp0 = sin(p0)
                val cp1 = cos(p1); val sp1 = sin(p1)
                val shade = 0.86f + 0.16f * ((sp0 + sp1) * 0.5f + 0.5f).coerceIn(0f, 1f)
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
                    if (i > 0) pushTri(x00, y00, z00, x01, y01, z01, x11, y11, z11, cr, cg, cb)
                    if (i < stacks - 1) pushTri(x00, y00, z00, x11, y11, z11, x10, y10, z10, cr, cg, cb)
                }
            }
        }

        /**
         * Adds a smooth-shaded, fur-UV-mapped organic ellipsoid with analytical normals, optional
         * Euler pitch/yaw/roll orientation, and top-to-bottom natural fur counter-shading.
         */
        fun addSmoothEllipsoid(
            cx: Float, cy: Float, cz: Float,
            rx: Float, ry: Float, rz: Float,
            topR: Float, topG: Float, topB: Float,
            botR: Float = topR, botG: Float = topG, botB: Float = topB,
            stacks: Int = 6,
            slices: Int = 10,
            pitch: Float = 0f,
            yaw: Float = 0f,
            roll: Float = 0f,
            uvScaleU: Float = 1.6f,
            uvScaleV: Float = 1.4f
        ) {
            val cp = cos(pitch); val sp = sin(pitch)
            val cyw = cos(yaw); val syw = sin(yaw)
            val crl = cos(roll); val srl = sin(roll)
            val invRx = 1f / max(1e-4f, rx)
            val invRy = 1f / max(1e-4f, ry)
            val invRz = 1f / max(1e-4f, rz)

            fun rot(lx: Float, ly: Float, lz: Float, out: FloatArray) {
                // Roll (Z) -> Pitch (X) -> Yaw (Y)
                val x1 = lx * crl - ly * srl
                val y1 = lx * srl + ly * crl
                val z1 = lz
                val x2 = x1
                val y2 = y1 * cp - z1 * sp
                val z2 = y1 * sp + z1 * cp
                out[0] = x2 * cyw + z2 * syw
                out[1] = y2
                out[2] = -x2 * syw + z2 * cyw
            }

            val pOut = FloatArray(3)
            val nOut = FloatArray(3)
            fun sample(pi: Int, tj: Int): FloatArray {
                val phi = -PI.toFloat() * 0.5f + PI.toFloat() * pi / stacks
                val theta = TWO_PI * tj / slices
                val cPhi = cos(phi); val sPhi = sin(phi)
                val cTh = cos(theta); val sTh = sin(theta)
                val lx = rx * cPhi * cTh
                val ly = ry * sPhi
                val lz = rz * cPhi * sTh
                rot(lx, ly, lz, pOut)
                rot(cPhi * cTh * invRx, sPhi * invRy, cPhi * sTh * invRz, nOut)
                val up = (sPhi * 0.5f + 0.5f).coerceIn(0f, 1f)
                val sr = botR + (topR - botR) * up
                val sg = botG + (topG - botG) * up
                val sb = botB + (topB - botB) * up
                val u = (tj.toFloat() / slices) * uvScaleU
                val v = (1f - pi.toFloat() / stacks) * uvScaleV
                return floatArrayOf(
                    cx + pOut[0], cy + pOut[1], cz + pOut[2],
                    nOut[0], nOut[1], nOut[2],
                    u, v, sr, sg, sb
                )
            }

            for (i in 0 until stacks) {
                for (j in 0 until slices) {
                    val v00 = sample(i, j)
                    val v01 = sample(i, j + 1)
                    val v11 = sample(i + 1, j + 1)
                    val v10 = sample(i + 1, j)
                    if (i > 0) {
                        pushSmoothTri(
                            v00[0], v00[1], v00[2], v00[3], v00[4], v00[5], v00[6], v00[7], v00[8], v00[9], v00[10],
                            v01[0], v01[1], v01[2], v01[3], v01[4], v01[5], v01[6], v01[7], v01[8], v01[9], v01[10],
                            v11[0], v11[1], v11[2], v11[3], v11[4], v11[5], v11[6], v11[7], v11[8], v11[9], v11[10]
                        )
                    }
                    if (i < stacks - 1) {
                        pushSmoothTri(
                            v00[0], v00[1], v00[2], v00[3], v00[4], v00[5], v00[6], v00[7], v00[8], v00[9], v00[10],
                            v11[0], v11[1], v11[2], v11[3], v11[4], v11[5], v11[6], v11[7], v11[8], v11[9], v11[10],
                            v10[0], v10[1], v10[2], v10[3], v10[4], v10[5], v10[6], v10[7], v10[8], v10[9], v10[10]
                        )
                    }
                }
            }
        }

        /** Adds a tapered 6-sided limb cylinder from (x0,y0,z0) to (x1,y1,z1) with bottom/top radii. */
        fun addLimb(
            x0: Float, y0: Float, z0: Float, r0: Float,
            x1: Float, y1: Float, z1: Float, r1: Float,
            sr: Float, sg: Float, sb: Float,
            sides: Int = 6
        ) {
            for (k in 0 until sides) {
                val a0 = TWO_PI * k / sides
                val a1 = TWO_PI * (k + 1) / sides
                val c0 = cos(a0); val s0 = sin(a0)
                val c1 = cos(a1); val s1 = sin(a1)
                val bx0 = x0 + c0 * r0; val bz0 = z0 + s0 * r0
                val bx1 = x0 + c1 * r0; val bz1 = z0 + s1 * r0
                val tx0 = x1 + c0 * r1; val tz0 = z1 + s0 * r1
                val tx1 = x1 + c1 * r1; val tz1 = z1 + s1 * r1
                pushTri(bx0, y0, bz0, bx1, y0, bz1, tx1, y1, tz1, sr, sg, sb)
                pushTri(bx0, y0, bz0, tx1, y1, tz1, tx0, y1, tz0, sr, sg, sb)
            }
        }

        /** Smooth-shaded fur-UV-mapped tapered limb cylinder oriented cleanly along an arbitrary 3D bone vector. */
        fun addSmoothLimb(
            x0: Float, y0: Float, z0: Float, r0: Float,
            x1: Float, y1: Float, z1: Float, r1: Float,
            sr0: Float, sg0: Float, sb0: Float,
            sr1: Float = sr0, sg1: Float = sg0, sb1: Float = sb0,
            sides: Int = 10,
            uvScaleV: Float = 1.2f
        ) {
            val dx = x1 - x0; val dy = y1 - y0; val dz = z1 - z0
            val len = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(1e-4f)
            val ax = dx / len; val ay = dy / len; val az = dz / len
            // Construct orthonormal basis (U, V) perpendicular to axis A
            val upX = if (kotlin.math.abs(ay) < 0.9f) 0f else 1f
            val upY = if (kotlin.math.abs(ay) < 0.9f) 1f else 0f
            val upZ = 0f
            var ux = ay * upZ - az * upY
            var uy = az * upX - ax * upZ
            var uz = ax * upY - ay * upX
            val uLen = sqrt(ux * ux + uy * uy + uz * uz).coerceAtLeast(1e-5f)
            ux /= uLen; uy /= uLen; uz /= uLen
            val vx = ay * uz - az * uy
            val vy = az * ux - ax * uz
            val vz = ax * uy - ay * ux
            val slope = (r0 - r1) / len

            for (k in 0 until sides) {
                val a0 = TWO_PI * k / sides
                val a1 = TWO_PI * (k + 1) / sides
                val c0 = cos(a0); val s0 = sin(a0)
                val c1 = cos(a1); val s1 = sin(a1)
                val rx0 = ux * c0 + vx * s0; val ry0 = uy * c0 + vy * s0; val rz0 = uz * c0 + vz * s0
                val rx1 = ux * c1 + vx * s1; val ry1 = uy * c1 + vy * s1; val rz1 = uz * c1 + vz * s1
                val nx0 = rx0 + ax * slope; val ny0 = ry0 + ay * slope; val nz0 = rz0 + az * slope
                val nx1 = rx1 + ax * slope; val ny1 = ry1 + ay * slope; val nz1 = rz1 + az * slope
                val u0 = k.toFloat() / sides
                val u1 = (k + 1).toFloat() / sides

                val bx0 = x0 + rx0 * r0; val by0 = y0 + ry0 * r0; val bz0 = z0 + rz0 * r0
                val bx1 = x0 + rx1 * r0; val by1 = y0 + ry1 * r0; val bz1 = z0 + rz1 * r0
                val tx0 = x1 + rx0 * r1; val ty0 = y1 + ry0 * r1; val tz0 = z1 + rz0 * r1
                val tx1 = x1 + rx1 * r1; val ty1 = y1 + ry1 * r1; val tz1 = z1 + rz1 * r1

                pushSmoothTri(
                    bx0, by0, bz0, nx0, ny0, nz0, u0, 0f, sr0, sg0, sb0,
                    bx1, by1, bz1, nx1, ny1, nz1, u1, 0f, sr0, sg0, sb0,
                    tx1, ty1, tz1, nx1, ny1, nz1, u1, uvScaleV, sr1, sg1, sb1
                )
                pushSmoothTri(
                    bx0, by0, bz0, nx0, ny0, nz0, u0, 0f, sr0, sg0, sb0,
                    tx1, ty1, tz1, nx1, ny1, nz1, u1, uvScaleV, sr1, sg1, sb1,
                    tx0, ty0, tz0, nx0, ny0, nz0, u0, uvScaleV, sr1, sg1, sb1
                )
            }
        }

        /** Lofts an organic 8-sided spine-aligned body along Z from snout/front to rump/back (preserved for Bear). */
        fun addLoftedTorso(
            zStations: FloatArray,
            halfW: FloatArray,
            topY: FloatArray,
            botY: FloatArray,
            backR: Float, backG: Float, backB: Float,
            bellyR: Float, bellyG: Float, bellyB: Float
        ) {
            val n = zStations.size
            val ringSides = 8
            fun pt(st: Int, idx: Int): FloatArray {
                val ang = TWO_PI * idx / ringSides
                val z = zStations[st]
                val hw = halfW[st]
                val midY = (topY[st] + botY[st]) * 0.5f
                val hy = (topY[st] - botY[st]) * 0.5f
                return floatArrayOf(sin(ang) * hw, midY + cos(ang) * hy, z)
            }
            for (s in 0 until n - 1) {
                for (k in 0 until ringSides) {
                    val kn = (k + 1) % ringSides
                    val a = pt(s, k)
                    val b = pt(s, kn)
                    val c = pt(s + 1, kn)
                    val d = pt(s + 1, k)
                    val upperBlend = (cos(TWO_PI * k / ringSides) * 0.5f + 0.5f).coerceIn(0f, 1f)
                    val cr = bellyR + (backR - bellyR) * upperBlend
                    val cg = bellyG + (backG - bellyG) * upperBlend
                    val cb = bellyB + (backB - bellyB) * upperBlend
                    pushTri(a[0], a[1], a[2], b[0], b[1], b[2], c[0], c[1], c[2], cr, cg, cb)
                    pushTri(a[0], a[1], a[2], c[0], c[1], c[2], d[0], d[1], d[2], cr, cg, cb)
                }
            }
            val fMidY = (topY[0] + botY[0]) * 0.5f
            val rMidY = (topY[n - 1] + botY[n - 1]) * 0.5f
            for (k in 0 until ringSides) {
                val kn = (k + 1) % ringSides
                val fa = pt(0, k); val fb = pt(0, kn)
                pushTri(0f, fMidY, zStations[0], fb[0], fb[1], fb[2], fa[0], fa[1], fa[2], backR, backG, backB)
                val ra = pt(n - 1, k); val rb = pt(n - 1, kn)
                pushTri(0f, rMidY, zStations[n - 1], ra[0], ra[1], ra[2], rb[0], rb[1], rb[2], backR * 0.92f, backG * 0.92f, backB * 0.92f)
            }
        }

        /**
         * High-precision smooth-shaded fur-UV-mapped organic rabbit torso with continuous vertex
         * normals computed from spine & circumference tangents, realistic agouti dorsal shading,
         * soft buff flanks, and bright creamy-white underside counter-shading.
         */
        fun addSmoothLoftedTorso(
            zStations: FloatArray,
            halfW: FloatArray,
            topY: FloatArray,
            botY: FloatArray,
            ringSides: Int = 16
        ) {
            val n = zStations.size
            val px = Array(n) { FloatArray(ringSides) }
            val py = Array(n) { FloatArray(ringSides) }
            val pz = Array(n) { FloatArray(ringSides) }
            val nx = Array(n) { FloatArray(ringSides) }
            val ny = Array(n) { FloatArray(ringSides) }
            val nz = Array(n) { FloatArray(ringSides) }
            val cr = Array(n) { FloatArray(ringSides) }
            val cg = Array(n) { FloatArray(ringSides) }
            val cb = Array(n) { FloatArray(ringSides) }

            for (s in 0 until n) {
                val z = zStations[s]
                val hw = halfW[s]
                val midY = (topY[s] + botY[s]) * 0.5f
                val hy = (topY[s] - botY[s]) * 0.5f
                val stFrac = s.toFloat() / (n - 1).coerceAtLeast(1)
                for (k in 0 until ringSides) {
                    val ang = TWO_PI * k / ringSides
                    val sa = sin(ang); val ca = cos(ang)
                    // Subtle pear-shaped organic rabbit cross-section (slightly broader lower flanks)
                    val flankFullness = 1.0f + 0.09f * (1f - ca * ca) * (if (ca < 0f) 1.0f else 0.35f)
                    px[s][k] = sa * hw * flankFullness
                    py[s][k] = midY + ca * hy
                    pz[s][k] = z

                    // Realistic natural rabbit counter-shading:
                    // Soft dorsal saddle on top, luminous mid-flank fur, bright creamy-white belly & chest
                    val topMask = ca.coerceIn(0f, 1f)
                    val bellyMask = (-ca).coerceIn(0f, 1f).pow(1.35f)
                    // Slight warm tawny nape behind head (front-top stations)
                    val napeWarm = ((1f - stFrac * 2.2f).coerceIn(0f, 1f) * topMask) * 0.06f
                    val dorsalDark = topMask * topMask * 0.09f
                    cr[s][k] = (0.95f - dorsalDark + napeWarm + bellyMask * 0.06f).coerceIn(0.75f, 1.0f)
                    cg[s][k] = (0.93f - dorsalDark * 1.15f + napeWarm * 0.35f + bellyMask * 0.07f).coerceIn(0.72f, 1.0f)
                    cb[s][k] = (0.90f - dorsalDark * 1.35f - napeWarm * 0.30f + bellyMask * 0.09f).coerceIn(0.68f, 1.0f)
                }
            }

            // Smooth tangent-cross vertex normals across the entire loft
            for (s in 0 until n) {
                val sPrev = (s - 1).coerceAtLeast(0)
                val sNext = (s + 1).coerceAtMost(n - 1)
                for (k in 0 until ringSides) {
                    val kPrev = (k - 1 + ringSides) % ringSides
                    val kNext = (k + 1) % ringSides
                    // Ring tangent (towards +k)
                    val tx = px[s][kNext] - px[s][kPrev]
                    val ty = py[s][kNext] - py[s][kPrev]
                    val tz = pz[s][kNext] - pz[s][kPrev]
                    // Spine tangent (front +Z -> back -Z)
                    val sx = px[sNext][k] - px[sPrev][k]
                    val sy = py[sNext][k] - py[sPrev][k]
                    val sz = pz[sNext][k] - pz[sPrev][k]
                    // Outward normal = ringTangent x spineTangent
                    var ox = ty * sz - tz * sy
                    var oy = tz * sx - tx * sz
                    var oz = tx * sy - ty * sx
                    val l = sqrt(ox * ox + oy * oy + oz * oz).coerceAtLeast(1e-5f)
                    ox /= l; oy /= l; oz /= l
                    nx[s][k] = ox; ny[s][k] = oy; nz[s][k] = oz
                }
            }

            for (s in 0 until n - 1) {
                val v0 = (s.toFloat() / (n - 1)) * 2.6f
                val v1 = ((s + 1).toFloat() / (n - 1)) * 2.6f
                for (k in 0 until ringSides) {
                    val kn = (k + 1) % ringSides
                    val u0 = (k.toFloat() / ringSides) * 2.2f
                    val u1 = ((k + 1).toFloat() / ringSides) * 2.2f
                    pushSmoothTri(
                        px[s][k], py[s][k], pz[s][k], nx[s][k], ny[s][k], nz[s][k], u0, v0, cr[s][k], cg[s][k], cb[s][k],
                        px[s][kn], py[s][kn], pz[s][kn], nx[s][kn], ny[s][kn], nz[s][kn], u1, v0, cr[s][kn], cg[s][kn], cb[s][kn],
                        px[s + 1][kn], py[s + 1][kn], pz[s + 1][kn], nx[s + 1][kn], ny[s + 1][kn], nz[s + 1][kn], u1, v1, cr[s + 1][kn], cg[s + 1][kn], cb[s + 1][kn]
                    )
                    pushSmoothTri(
                        px[s][k], py[s][k], pz[s][k], nx[s][k], ny[s][k], nz[s][k], u0, v0, cr[s][k], cg[s][k], cb[s][k],
                        px[s + 1][kn], py[s + 1][kn], pz[s + 1][kn], nx[s + 1][kn], ny[s + 1][kn], nz[s + 1][kn], u1, v1, cr[s + 1][kn], cg[s + 1][kn], cb[s + 1][kn],
                        px[s + 1][k], py[s + 1][k], pz[s + 1][k], nx[s + 1][k], ny[s + 1][k], nz[s + 1][k], u0, v1, cr[s + 1][k], cg[s + 1][k], cb[s + 1][k]
                    )
                }
            }
            // Smooth front & rear dome caps
            val fMidY = (topY[0] + botY[0]) * 0.5f
            val rMidY = (topY[n - 1] + botY[n - 1]) * 0.5f
            val fTipZ = zStations[0] + 0.035f
            val rTipZ = zStations[n - 1] - 0.035f
            for (k in 0 until ringSides) {
                val kn = (k + 1) % ringSides
                val u0 = (k.toFloat() / ringSides) * 2.2f
                val u1 = ((k + 1).toFloat() / ringSides) * 2.2f
                pushSmoothTri(
                    0f, fMidY, fTipZ, 0f, 0f, 1f, 0.5f, 0f, 0.96f, 0.95f, 0.93f,
                    px[0][kn], py[0][kn], pz[0][kn], nx[0][kn], ny[0][kn], nz[0][kn], u1, 0.1f, cr[0][kn], cg[0][kn], cb[0][kn],
                    px[0][k], py[0][k], pz[0][k], nx[0][k], ny[0][k], nz[0][k], u0, 0.1f, cr[0][k], cg[0][k], cb[0][k]
                )
                pushSmoothTri(
                    0f, rMidY, rTipZ, 0f, 0f, -1f, 0.5f, 2.6f, 0.94f, 0.92f, 0.90f,
                    px[n - 1][k], py[n - 1][k], pz[n - 1][k], nx[n - 1][k], ny[n - 1][k], nz[n - 1][k], u0, 2.5f, cr[n - 1][k], cg[n - 1][k], cb[n - 1][k],
                    px[n - 1][kn], py[n - 1][kn], pz[n - 1][kn], nx[n - 1][kn], ny[n - 1][kn], nz[n - 1][kn], u1, 2.5f, cr[n - 1][kn], cg[n - 1][kn], cb[n - 1][kn]
                )
            }
        }

        /**
         * High-precision smooth-shaded fur-UV-mapped ursine torso with prominent grizzly shoulder hump,
         * deep barrel chest, heavy flanks, natural dorsal "grizzled" sheen, and darker belly undercoat.
         */
        fun addSmoothLoftedBearTorso(
            zStations: FloatArray,
            halfW: FloatArray,
            topY: FloatArray,
            botY: FloatArray,
            ringSides: Int = 16
        ) {
            val n = zStations.size
            val px = Array(n) { FloatArray(ringSides) }
            val py = Array(n) { FloatArray(ringSides) }
            val pz = Array(n) { FloatArray(ringSides) }
            val nx = Array(n) { FloatArray(ringSides) }
            val ny = Array(n) { FloatArray(ringSides) }
            val nz = Array(n) { FloatArray(ringSides) }
            val cr = Array(n) { FloatArray(ringSides) }
            val cg = Array(n) { FloatArray(ringSides) }
            val cb = Array(n) { FloatArray(ringSides) }

            for (s in 0 until n) {
                val z = zStations[s]
                val hw = halfW[s]
                val midY = (topY[s] + botY[s]) * 0.5f
                val hy = (topY[s] - botY[s]) * 0.5f
                // Subtle golden-silver "grizzled" shoulder hump sheen around z = +0.10..+0.55
                val humpGlow = (1f - kotlin.math.abs(z - 0.36f) / 0.52f).coerceIn(0f, 1f)
                for (k in 0 until ringSides) {
                    val ang = TWO_PI * k / ringSides
                    val sa = sin(ang); val ca = cos(ang)
                    // Heavy broad-shouldered ursine barrel cross-section (slightly fuller upper ribs & lower flanks)
                    val barrel = 1.0f + 0.08f * (1f - ca * ca)
                    px[s][k] = sa * hw * barrel
                    py[s][k] = midY + ca * hy
                    pz[s][k] = z

                    val topMask = ca.coerceIn(0f, 1f)
                    val bellyMask = (-ca).coerceIn(0f, 1f).pow(1.2f)
                    // Subtle lighter silver-tipped guard hairs over shoulder hump & spine, deeper shadowed belly fur
                    val silverTip = topMask * humpGlow * 0.08f
                    val bellyDark = bellyMask * 0.22f
                    cr[s][k] = (0.93f + silverTip - bellyDark).coerceIn(0.60f, 1.0f)
                    cg[s][k] = (0.90f + silverTip * 0.92f - bellyDark).coerceIn(0.57f, 1.0f)
                    cb[s][k] = (0.86f + silverTip * 0.85f - bellyDark * 1.05f).coerceIn(0.52f, 1.0f)
                }
            }

            for (s in 0 until n) {
                val sPrev = (s - 1).coerceAtLeast(0)
                val sNext = (s + 1).coerceAtMost(n - 1)
                for (k in 0 until ringSides) {
                    val kPrev = (k - 1 + ringSides) % ringSides
                    val kNext = (k + 1) % ringSides
                    val tx = px[s][kNext] - px[s][kPrev]
                    val ty = py[s][kNext] - py[s][kPrev]
                    val tz = pz[s][kNext] - pz[s][kPrev]
                    val sx = px[sNext][k] - px[sPrev][k]
                    val sy = py[sNext][k] - py[sPrev][k]
                    val sz = pz[sNext][k] - pz[sPrev][k]
                    var ox = ty * sz - tz * sy
                    var oy = tz * sx - tx * sz
                    var oz = tx * sy - ty * sx
                    val l = sqrt(ox * ox + oy * oy + oz * oz).coerceAtLeast(1e-5f)
                    ox /= l; oy /= l; oz /= l
                    nx[s][k] = ox; ny[s][k] = oy; nz[s][k] = oz
                }
            }

            for (s in 0 until n - 1) {
                val v0 = (s.toFloat() / (n - 1)) * 3.4f
                val v1 = ((s + 1).toFloat() / (n - 1)) * 3.4f
                for (k in 0 until ringSides) {
                    val kn = (k + 1) % ringSides
                    val u0 = (k.toFloat() / ringSides) * 2.8f
                    val u1 = ((k + 1).toFloat() / ringSides) * 2.8f
                    pushSmoothTri(
                        px[s][k], py[s][k], pz[s][k], nx[s][k], ny[s][k], nz[s][k], u0, v0, cr[s][k], cg[s][k], cb[s][k],
                        px[s][kn], py[s][kn], pz[s][kn], nx[s][kn], ny[s][kn], nz[s][kn], u1, v0, cr[s][kn], cg[s][kn], cb[s][kn],
                        px[s + 1][kn], py[s + 1][kn], pz[s + 1][kn], nx[s + 1][kn], ny[s + 1][kn], nz[s + 1][kn], u1, v1, cr[s + 1][kn], cg[s + 1][kn], cb[s + 1][kn]
                    )
                    pushSmoothTri(
                        px[s][k], py[s][k], pz[s][k], nx[s][k], ny[s][k], nz[s][k], u0, v0, cr[s][k], cg[s][k], cb[s][k],
                        px[s + 1][kn], py[s + 1][kn], pz[s + 1][kn], nx[s + 1][kn], ny[s + 1][kn], nz[s + 1][kn], u1, v1, cr[s + 1][kn], cg[s + 1][kn], cb[s + 1][kn],
                        px[s + 1][k], py[s + 1][k], pz[s + 1][k], nx[s + 1][k], ny[s + 1][k], nz[s + 1][k], u0, v1, cr[s + 1][k], cg[s + 1][k], cb[s + 1][k]
                    )
                }
            }
            // Smooth front chest & rear rump caps
            val fMidY = (topY[0] + botY[0]) * 0.5f
            val rMidY = (topY[n - 1] + botY[n - 1]) * 0.5f
            val fTipZ = zStations[0] + 0.06f
            val rTipZ = zStations[n - 1] - 0.06f
            for (k in 0 until ringSides) {
                val kn = (k + 1) % ringSides
                val u0 = (k.toFloat() / ringSides) * 2.8f
                val u1 = ((k + 1).toFloat() / ringSides) * 2.8f
                pushSmoothTri(
                    0f, fMidY, fTipZ, 0f, 0f, 1f, 0.5f, 0f, 0.88f, 0.85f, 0.81f,
                    px[0][kn], py[0][kn], pz[0][kn], nx[0][kn], ny[0][kn], nz[0][kn], u1, 0.1f, cr[0][kn], cg[0][kn], cb[0][kn],
                    px[0][k], py[0][k], pz[0][k], nx[0][k], ny[0][k], nz[0][k], u0, 0.1f, cr[0][k], cg[0][k], cb[0][k]
                )
                pushSmoothTri(
                    0f, rMidY, rTipZ, 0f, 0f, -1f, 0.5f, 3.4f, 0.86f, 0.83f, 0.79f,
                    px[n - 1][k], py[n - 1][k], pz[n - 1][k], nx[n - 1][k], ny[n - 1][k], nz[n - 1][k], u0, 3.3f, cr[n - 1][k], cg[n - 1][k], cb[n - 1][k],
                    px[n - 1][kn], py[n - 1][kn], pz[n - 1][kn], nx[n - 1][kn], ny[n - 1][kn], nz[n - 1][kn], u1, 3.3f, cr[n - 1][kn], cg[n - 1][kn], cb[n - 1][kn]
                )
            }
        }

        /**
         * Sculpts an authentic spoon-shaped curved lagomorph ear (narrow base -> cupped mid-blade ->
         * tapered soft rounded tip) with concave rosy-pink inner concha, silky furry convex back shell,
         * and subtle realistic dark charcoal ear-tip rim shading.
         */
        fun addCurvedRabbitEar(side: Float) {
            val stations = 9
            val ringPts = 10
            // Profile around cross-section (normalized local X across blade, local Z thickness/cupping)
            // Indices 0..4 trace the concave front-facing inner concha; 5..9 trace the rounded convex furry back
            val profX = floatArrayOf(-0.98f, -0.58f, 0.00f, 0.58f, 0.98f, 0.90f, 0.48f, 0.00f, -0.48f, -0.90f)
            val profZ = floatArrayOf(0.18f, -0.22f, -0.34f, -0.22f, 0.18f, -0.36f, -0.78f, -0.92f, -0.78f, -0.36f)
            val isInnerConcha = booleanArrayOf(false, true, true, true, false, false, false, false, false, false)

            val px = Array(stations) { FloatArray(ringPts) }
            val py = Array(stations) { FloatArray(ringPts) }
            val pz = Array(stations) { FloatArray(ringPts) }
            val nx = Array(stations) { FloatArray(ringPts) }
            val ny = Array(stations) { FloatArray(ringPts) }
            val nz = Array(stations) { FloatArray(ringPts) }
            val cr = Array(stations) { FloatArray(ringPts) }
            val cg = Array(stations) { FloatArray(ringPts) }
            val cb = Array(stations) { FloatArray(ringPts) }

            // Ear faces gently forward-outward (yaw away from midline by ~26 deg)
            val yawAngle = side * 0.46f
            val cy = cos(yawAngle); val sy = sin(yawAngle)

            for (s in 0 until stations) {
                val t = s.toFloat() / (stations - 1)
                // Graceful upward & slightly swept-back parabolic spine
                val cx = side * (0.095f + t * 0.105f + t * t * 0.028f)
                val cyPos = 0.78f + t * 0.65f - t * t * 0.04f
                val cz = 0.365f - t * 0.175f - t * t * 0.055f

                // Authentic spoon silhouette: snug base -> broad listening cup -> softly tapered rounded tip
                val widthEnv = when {
                    t < 0.12f -> 0.56f + (t / 0.12f) * 0.30f
                    t < 0.58f -> 0.86f + sin(((t - 0.12f) / 0.46f) * PI.toFloat()) * 0.24f
                    else -> {
                        val u = ((t - 0.58f) / 0.42f).coerceIn(0f, 1f)
                        0.86f * sqrt((1f - u * u * 0.96f).coerceAtLeast(0.04f))
                    }
                }
                val halfW = 0.072f * widthEnv
                val thick = 0.036f * (1.0f - t * 0.46f) * widthEnv.coerceAtLeast(0.28f)

                for (k in 0 until ringPts) {
                    val lx = profX[k] * halfW
                    val lz = profZ[k] * thick
                    // Rotate cross-section around Y so inner cup faces forward & slightly outward
                    px[s][k] = cx + lx * cy + lz * sy
                    py[s][k] = cyPos
                    pz[s][k] = cz - lx * sy + lz * cy

                    val tipDark = ((t - 0.72f) / 0.28f).coerceIn(0f, 1f)
                    if (isInnerConcha[k] && t in 0.08f..0.90f) {
                        // Warm translucent rosy-peach inner ear skin deepening gently toward base
                        val pinkDepth = (1f - kotlin.math.abs(profX[k]) * 0.55f) * (1f - tipDark * 0.55f)
                        cr[s][k] = (0.98f - tipDark * 0.10f).coerceIn(0.6f, 1f)
                        cg[s][k] = (0.86f - pinkDepth * 0.20f - tipDark * 0.12f).coerceIn(0.55f, 1f)
                        cb[s][k] = (0.87f - pinkDepth * 0.16f - tipDark * 0.12f).coerceIn(0.55f, 1f)
                    } else if (k == 0 || k == 4) {
                        // Delicate creamy-white ear-rim fur edge transitioning to charcoal-rimmed wild ear tip
                        cr[s][k] = (0.98f - tipDark * 0.40f).coerceIn(0.45f, 1f)
                        cg[s][k] = (0.96f - tipDark * 0.42f).coerceIn(0.42f, 1f)
                        cb[s][k] = (0.94f - tipDark * 0.44f).coerceIn(0.38f, 1f)
                    } else {
                        // Outer silky furry ear back with authentic wild rabbit dark-shaded tip
                        cr[s][k] = (0.92f - tipDark * 0.42f).coerceIn(0.40f, 1f)
                        cg[s][k] = (0.89f - tipDark * 0.44f).coerceIn(0.37f, 1f)
                        cb[s][k] = (0.85f - tipDark * 0.46f).coerceIn(0.33f, 1f)
                    }
                }
            }

            // Compute smooth outward normals via cross product of spine tangent and ring tangent
            for (s in 0 until stations) {
                val s0 = (s - 1).coerceAtLeast(0)
                val s1 = (s + 1).coerceAtMost(stations - 1)
                for (k in 0 until ringPts) {
                    val kPrev = (k - 1 + ringPts) % ringPts
                    val kNext = (k + 1) % ringPts
                    val rx = px[s][kNext] - px[s][kPrev]
                    val ry = py[s][kNext] - py[s][kPrev]
                    val rz = pz[s][kNext] - pz[s][kPrev]
                    val sx = px[s1][k] - px[s0][k]
                    val sy = py[s1][k] - py[s0][k]
                    val sz = pz[s1][k] - pz[s0][k]
                    var ox = sy * rz - sz * ry
                    var oy = sz * rx - sx * rz
                    var oz = sx * ry - sy * rx
                    val l = sqrt(ox * ox + oy * oy + oz * oz).coerceAtLeast(1e-5f)
                    ox /= l; oy /= l; oz /= l
                    nx[s][k] = ox; ny[s][k] = oy; nz[s][k] = oz
                }
            }

            for (s in 0 until stations - 1) {
                val v0 = (s.toFloat() / (stations - 1)) * 1.6f
                val v1 = ((s + 1).toFloat() / (stations - 1)) * 1.6f
                for (k in 0 until ringPts) {
                    val kn = (k + 1) % ringPts
                    val u0 = (k.toFloat() / ringPts) * 1.2f
                    val u1 = ((k + 1).toFloat() / ringPts) * 1.2f
                    pushSmoothTri(
                        px[s][k], py[s][k], pz[s][k], nx[s][k], ny[s][k], nz[s][k], u0, v0, cr[s][k], cg[s][k], cb[s][k],
                        px[s + 1][kn], py[s + 1][kn], pz[s + 1][kn], nx[s + 1][kn], ny[s + 1][kn], nz[s + 1][kn], u1, v1, cr[s + 1][kn], cg[s + 1][kn], cb[s + 1][kn],
                        px[s][kn], py[s][kn], pz[s][kn], nx[s][kn], ny[s][kn], nz[s][kn], u1, v0, cr[s][kn], cg[s][kn], cb[s][kn]
                    )
                    pushSmoothTri(
                        px[s][k], py[s][k], pz[s][k], nx[s][k], ny[s][k], nz[s][k], u0, v0, cr[s][k], cg[s][k], cb[s][k],
                        px[s + 1][k], py[s + 1][k], pz[s + 1][k], nx[s + 1][k], ny[s + 1][k], nz[s + 1][k], u0, v1, cr[s + 1][k], cg[s + 1][k], cb[s + 1][k],
                        px[s + 1][kn], py[s + 1][kn], pz[s + 1][kn], nx[s + 1][kn], ny[s + 1][kn], nz[s + 1][kn], u1, v1, cr[s + 1][kn], cg[s + 1][kn], cb[s + 1][kn]
                    )
                }
            }
            // Soft rounded ear apex cap
            val last = stations - 1
            val tipX = side * (0.095f + 0.133f)
            val tipY = 0.78f + 0.625f
            val tipZ = 0.365f - 0.240f
            for (k in 0 until ringPts) {
                val kn = (k + 1) % ringPts
                pushSmoothTri(
                    tipX, tipY, tipZ, side * 0.2f, 0.92f, -0.34f, 0.5f, 1.65f, 0.48f, 0.44f, 0.40f,
                    px[last][kn], py[last][kn], pz[last][kn], nx[last][kn], ny[last][kn], nz[last][kn], 0.6f, 1.6f, cr[last][kn], cg[last][kn], cb[last][kn],
                    px[last][k], py[last][k], pz[last][k], nx[last][k], ny[last][k], nz[last][k], 0.4f, 1.6f, cr[last][k], cg[last][k], cb[last][k]
                )
            }
        }

        fun toArray(): FloatArray = data.copyOf(size)
    }

    /**
     * Builds both ultra-precision sculpted 3D wildlife unit meshes:
     * 1. Ultra-Precision Lifelike 3D Bear (smooth-shaded shaggy fur-UV anatomy, grizzly shoulder hump,
     *    broad browed skull, pale muzzle, glossy nose pad, cupped ears, catchlight eyes, articulated
     *    muscular legs & 5-claw plantigrade paws; paws at y=0, facing +Z, GPU mode 32.0 heavy amble)
     * 2. Ultra-Precision Lifelike 3D Rabbit (smooth-shaded fur-UV anatomy, curved spoon ears with
     *    concave pink inner concha, glossy catchlight eyes, split muzzle, whiskers, articulated limbs,
     *    and fluffy multi-tuft cottontail; paws at y=0, facing +Z, GPU mode 33.0 bounding hop)
     */
    fun buildWildlifeUnitMeshes(): WildlifeUnitMeshes {
        // --- 1. ULTRA-PRECISION LIFELIKE 3D BEAR (facing +Z, paws at y = 0.0) ---
        val bear = MeshBuf()

        // 1a. Smooth 12-station x 16-slice heavy muscular ursine torso with iconic grizzly shoulder hump
        bear.addSmoothLoftedBearTorso(
            zStations = floatArrayOf(0.86f, 0.72f, 0.56f, 0.38f, 0.18f, -0.04f, -0.26f, -0.46f, -0.64f, -0.78f, -0.88f, -0.96f),
            halfW     = floatArrayOf(0.30f, 0.40f, 0.50f, 0.55f, 0.54f, 0.53f, 0.53f, 0.51f, 0.45f, 0.36f, 0.26f, 0.15f),
            topY      = floatArrayOf(1.36f, 1.44f, 1.54f, 1.61f, 1.52f, 1.46f, 1.47f, 1.48f, 1.44f, 1.35f, 1.21f, 1.05f),
            botY      = floatArrayOf(0.82f, 0.68f, 0.58f, 0.54f, 0.54f, 0.56f, 0.57f, 0.59f, 0.64f, 0.72f, 0.82f, 0.92f),
            ringSides = 16
        )

        // 1b. Thick shaggy neck ruff & muscular shoulder/haunch masses blending seamlessly into limbs
        bear.addSmoothEllipsoid(
            cx = 0f, cy = 1.15f, cz = 0.80f,
            rx = 0.35f, ry = 0.31f, rz = 0.28f,
            topR = 0.94f, topG = 0.90f, topB = 0.85f,
            botR = 0.78f, botG = 0.74f, botB = 0.70f,
            stacks = 6, slices = 12, pitch = -0.18f, uvScaleU = 2.0f, uvScaleV = 1.6f
        )
        // Lower dewlap / shaggy chest fur collar
        bear.addSmoothEllipsoid(
            cx = 0f, cy = 0.82f, cz = 0.68f,
            rx = 0.34f, ry = 0.24f, rz = 0.26f,
            topR = 0.86f, topG = 0.83f, topB = 0.78f,
            botR = 0.72f, botG = 0.68f, botB = 0.64f,
            stacks = 5, slices = 10, pitch = 0.22f
        )

        // 1c. Broad sculpted ursine skull, shaggy cheeks, supraorbital brow ridges, strong tapering muzzle & wet black nose
        bear.addSmoothEllipsoid(
            cx = 0f, cy = 1.195f, cz = 0.995f,
            rx = 0.325f, ry = 0.285f, rz = 0.335f,
            topR = 0.94f, topG = 0.90f, topB = 0.85f,
            botR = 0.82f, botG = 0.78f, botB = 0.73f,
            stacks = 8, slices = 14, pitch = 0.14f, uvScaleU = 2.0f, uvScaleV = 1.8f
        )
        // Strong tapering bear muzzle (authentically paler warm buff-tan fur on snout bridge!)
        bear.addSmoothEllipsoid(
            cx = 0f, cy = 1.105f, cz = 1.325f,
            rx = 0.162f, ry = 0.132f, rz = 0.235f,
            topR = 0.98f, topG = 0.92f, topB = 0.82f,
            botR = 0.92f, botG = 0.86f, botB = 0.76f,
            stacks = 7, slices = 12, pitch = 0.16f, uvScaleU = 1.6f, uvScaleV = 1.4f
        )
        // Heavy lower jaw & chin with dark upper lip cleft
        bear.addSmoothEllipsoid(
            cx = 0f, cy = 0.998f, cz = 1.295f,
            rx = 0.125f, ry = 0.072f, rz = 0.185f,
            topR = 0.84f, topG = 0.78f, topB = 0.70f,
            botR = 0.76f, botG = 0.70f, botB = 0.64f,
            stacks = 5, slices = 10, pitch = 0.08f
        )
        // Dark gum/lip line shadow separating upper muzzle from lower jaw
        bear.addSmoothEllipsoid(
            cx = 0f, cy = 1.036f, cz = 1.345f,
            rx = 0.138f, ry = 0.024f, rz = 0.165f,
            topR = 0.14f, topG = 0.11f, topB = 0.10f,
            botR = 0.12f, botG = 0.10f, botB = 0.09f,
            stacks = 4, slices = 8
        )
        // Large wet charcoal-black bear rhinarium (nose leather pad) + twin nostril hollows
        bear.addSmoothEllipsoid(
            cx = 0f, cy = 1.138f, cz = 1.535f,
            rx = 0.084f, ry = 0.062f, rz = 0.056f,
            topR = 0.10f, topG = 0.09f, topB = 0.09f,
            botR = 0.06f, botG = 0.05f, botB = 0.05f,
            stacks = 6, slices = 10
        )

        // 1d. Twin Shaggy Cheeks, Supraorbital Brow Ridges, Cupped Furry Ears & Deep-Set Glossy Eyes with Catchlights
        for (side in floatArrayOf(-1f, 1f)) {
            // Nostril crease dimple
            bear.addSmoothEllipsoid(
                cx = side * 0.036f, cy = 1.132f, cz = 1.582f,
                rx = 0.018f, ry = 0.016f, rz = 0.014f,
                topR = 0.02f, topG = 0.02f, topB = 0.02f,
                stacks = 3, slices = 6
            )
            // Wide shaggy bear cheek ruff / jowl
            bear.addSmoothEllipsoid(
                cx = side * 0.255f, cy = 1.105f, cz = 0.985f,
                rx = 0.145f, ry = 0.155f, rz = 0.185f,
                topR = 0.92f, topG = 0.88f, topB = 0.83f,
                botR = 0.78f, botG = 0.74f, botB = 0.70f,
                stacks = 6, slices = 10, yaw = side * 0.24f
            )
            // Prominent brow ridge arching over each eye socket
            bear.addSmoothEllipsoid(
                cx = side * 0.142f, cy = 1.292f, cz = 1.175f,
                rx = 0.095f, ry = 0.058f, rz = 0.095f,
                topR = 0.90f, topG = 0.86f, topB = 0.81f,
                botR = 0.74f, botG = 0.70f, botB = 0.65f,
                stacks = 5, slices = 8, roll = -side * 0.18f
            )
            // Rounded cupped furry bear ear shell + recessed velvety dark inner ear + pale rim tuft
            bear.addSmoothEllipsoid(
                cx = side * 0.248f, cy = 1.448f, cz = 0.925f,
                rx = 0.108f, ry = 0.114f, rz = 0.072f,
                topR = 0.86f, topG = 0.82f, topB = 0.77f,
                botR = 0.74f, botG = 0.70f, botB = 0.66f,
                stacks = 6, slices = 10, yaw = side * 0.28f, roll = -side * 0.16f
            )
            bear.addSmoothEllipsoid(
                cx = side * 0.242f, cy = 1.442f, cz = 0.972f,
                rx = 0.062f, ry = 0.068f, rz = 0.032f,
                topR = 0.34f, topG = 0.27f, topB = 0.23f,
                botR = 0.24f, botG = 0.19f, botB = 0.16f,
                stacks = 5, slices = 8, yaw = side * 0.28f
            )
            // Dark eyelid rim around deep-set eye
            bear.addSmoothEllipsoid(
                cx = side * 0.156f, cy = 1.225f, cz = 1.210f,
                rx = 0.048f, ry = 0.046f, rz = 0.046f,
                topR = 0.14f, topG = 0.11f, topB = 0.09f,
                stacks = 5, slices = 8
            )
            // Glossy dark-amber / espresso bear eye orb
            bear.addSmoothEllipsoid(
                cx = side * 0.164f, cy = 1.224f, cz = 1.222f,
                rx = 0.040f, ry = 0.040f, rz = 0.040f,
                topR = 0.06f, topG = 0.04f, topB = 0.03f,
                botR = 0.15f, botG = 0.09f, botB = 0.05f,
                stacks = 6, slices = 10
            )
            // Crisp specular eye catchlight dot
            bear.addSmoothEllipsoid(
                cx = side * 0.180f, cy = 1.238f, cz = 1.252f,
                rx = 0.012f, ry = 0.012f, rz = 0.011f,
                topR = 1.00f, topG = 0.99f, topB = 0.98f,
                stacks = 4, slices = 6
            )

            // 1e. Massive Articulated Front Leg (muscular shoulder -> upper arm -> shaggy forearm -> 5-claw paw at y=0)
            bear.addSmoothEllipsoid(
                cx = side * 0.385f, cy = 1.02f, cz = 0.44f,
                rx = 0.225f, ry = 0.285f, rz = 0.265f,
                topR = 0.92f, topG = 0.88f, topB = 0.83f,
                botR = 0.78f, botG = 0.74f, botB = 0.70f,
                stacks = 6, slices = 10, pitch = -0.18f
            )
            bear.addSmoothLimb(
                side * 0.355f, 0.90f, 0.43f, 0.215f,
                side * 0.335f, 0.54f, 0.38f, 0.182f,
                0.86f, 0.82f, 0.78f,
                0.78f, 0.74f, 0.70f,
                sides = 12, uvScaleV = 1.4f
            )
            bear.addSmoothLimb(
                side * 0.335f, 0.54f, 0.38f, 0.178f,
                side * 0.325f, 0.12f, 0.46f, 0.152f,
                0.78f, 0.74f, 0.70f,
                0.70f, 0.66f, 0.62f,
                sides = 12, uvScaleV = 1.5f
            )
            // Broad front paw pad resting cleanly at y = 0.0
            bear.addSmoothEllipsoid(
                cx = side * 0.325f, cy = 0.080f, cz = 0.545f,
                rx = 0.174f, ry = 0.080f, rz = 0.215f,
                topR = 0.70f, topG = 0.66f, topB = 0.62f,
                botR = 0.42f, botG = 0.38f, botB = 0.35f,
                stacks = 5, slices = 10
            )
            // 5 sculpted furry front toes + 5 curved pale-ivory/charcoal grizzly claws
            for (toe in -2..2) {
                val tx = side * 0.325f + toe * 0.062f
                val tz = 0.715f - kotlin.math.abs(toe) * 0.020f
                bear.addSmoothEllipsoid(
                    cx = tx, cy = 0.056f, cz = tz,
                    rx = 0.036f, ry = 0.044f, rz = 0.052f,
                    topR = 0.66f, topG = 0.62f, topB = 0.58f,
                    botR = 0.44f, botG = 0.40f, botB = 0.36f,
                    stacks = 4, slices = 6
                )
                // Curved grizzly claw extending from toe tip to ground
                bear.addSmoothLimb(
                    tx, 0.052f, tz + 0.032f, 0.015f,
                    tx + toe * 0.006f, 0.012f, tz + 0.095f, 0.005f,
                    0.82f, 0.78f, 0.70f,
                    0.52f, 0.48f, 0.42f,
                    sides = 5, uvScaleV = 0.4f
                )
            }

            // 1f. Massive Articulated Hind Leg (heavy muscular haunch -> thigh -> hock -> plantigrade 5-claw foot at y=0)
            bear.addSmoothEllipsoid(
                cx = side * 0.390f, cy = 0.98f, cz = -0.54f,
                rx = 0.235f, ry = 0.295f, rz = 0.285f,
                topR = 0.90f, topG = 0.86f, topB = 0.81f,
                botR = 0.76f, botG = 0.72f, botB = 0.68f,
                stacks = 6, slices = 10, pitch = 0.16f
            )
            bear.addSmoothLimb(
                side * 0.365f, 0.88f, -0.52f, 0.220f,
                side * 0.345f, 0.50f, -0.46f, 0.180f,
                0.84f, 0.80f, 0.76f,
                0.76f, 0.72f, 0.68f,
                sides = 12, uvScaleV = 1.4f
            )
            bear.addSmoothLimb(
                side * 0.345f, 0.50f, -0.46f, 0.175f,
                side * 0.335f, 0.14f, -0.62f, 0.148f,
                0.76f, 0.72f, 0.68f,
                0.68f, 0.64f, 0.60f,
                sides = 12, uvScaleV = 1.4f
            )
            // Rounded hind hock / heel
            bear.addSmoothEllipsoid(
                cx = side * 0.335f, cy = 0.125f, cz = -0.635f,
                rx = 0.125f, ry = 0.115f, rz = 0.125f,
                topR = 0.72f, topG = 0.68f, topB = 0.64f,
                stacks = 4, slices = 8
            )
            // Long plantigrade hind foot resting solidly on y = 0.0
            bear.addSmoothEllipsoid(
                cx = side * 0.335f, cy = 0.076f, cz = -0.485f,
                rx = 0.165f, ry = 0.076f, rz = 0.240f,
                topR = 0.70f, topG = 0.66f, topB = 0.62f,
                botR = 0.42f, botG = 0.38f, botB = 0.35f,
                stacks = 5, slices = 10
            )
            // 5 sculpted furry hind toes + 5 curved claws
            for (toe in -2..2) {
                val tx = side * 0.335f + toe * 0.058f
                val tz = -0.285f - kotlin.math.abs(toe) * 0.018f
                bear.addSmoothEllipsoid(
                    cx = tx, cy = 0.052f, cz = tz,
                    rx = 0.034f, ry = 0.040f, rz = 0.048f,
                    topR = 0.66f, topG = 0.62f, topB = 0.58f,
                    botR = 0.44f, botG = 0.40f, botB = 0.36f,
                    stacks = 4, slices = 6
                )
                bear.addSmoothLimb(
                    tx, 0.048f, tz + 0.028f, 0.014f,
                    tx + toe * 0.005f, 0.012f, tz + 0.082f, 0.005f,
                    0.80f, 0.76f, 0.68f,
                    0.50f, 0.46f, 0.40f,
                    sides = 5, uvScaleV = 0.4f
                )
            }
        }

        // 1g. Plump shaggy stubby bear tail tucked at rump (-Z)
        bear.addSmoothEllipsoid(
            cx = 0f, cy = 1.045f, cz = -0.965f,
            rx = 0.125f, ry = 0.130f, rz = 0.135f,
            topR = 0.86f, topG = 0.82f, topB = 0.78f,
            botR = 0.74f, botG = 0.70f, botB = 0.66f,
            stacks = 5, slices = 10
        )
        bear.addSmoothEllipsoid(
            cx = 0f, cy = 0.995f, cz = -1.035f,
            rx = 0.085f, ry = 0.085f, rz = 0.085f,
            topR = 0.82f, topG = 0.78f, topB = 0.74f,
            stacks = 4, slices = 8
        )

        // --- 2. ULTRA-PRECISION LIFELIKE 3D RABBIT (facing +Z, paws at y = 0.0) ---
        val rabbit = MeshBuf()

        // 2a. Smooth 11-station arched lagomorph torso: slender alert shoulders, gently hunched
        //     muscular lumbar back, plump rounded hindquarters, and creamy-white belly & chest!
        rabbit.addSmoothLoftedTorso(
            zStations = floatArrayOf(0.42f, 0.32f, 0.21f, 0.10f, -0.02f, -0.14f, -0.25f, -0.35f, -0.43f, -0.49f),
            halfW     = floatArrayOf(0.145f, 0.195f, 0.232f, 0.258f, 0.285f, 0.308f, 0.312f, 0.284f, 0.222f, 0.132f),
            topY      = floatArrayOf(0.575f, 0.625f, 0.678f, 0.728f, 0.762f, 0.768f, 0.742f, 0.678f, 0.575f, 0.450f),
            botY      = floatArrayOf(0.305f, 0.225f, 0.175f, 0.148f, 0.135f, 0.132f, 0.138f, 0.158f, 0.205f, 0.285f),
            ringSides = 16
        )

        // 2b. Soft furry chest ruff / dewlap & short muscular neck blending seamlessly into cranium
        rabbit.addSmoothEllipsoid(
            cx = 0f, cy = 0.37f, cz = 0.36f,
            rx = 0.165f, ry = 0.145f, rz = 0.155f,
            topR = 0.98f, topG = 0.97f, topB = 0.95f,
            botR = 1.00f, botG = 0.99f, botB = 0.98f,
            stacks = 6, slices = 10, pitch = -0.24f
        )
        // Warm subtle nape cushion right behind the ears
        rabbit.addSmoothEllipsoid(
            cx = 0f, cy = 0.62f, cz = 0.31f,
            rx = 0.155f, ry = 0.125f, rz = 0.145f,
            topR = 0.94f, topG = 0.87f, topB = 0.78f,
            botR = 0.96f, botG = 0.94f, botB = 0.90f,
            stacks = 5, slices = 10, pitch = 0.22f
        )

        // 2c. Anatomically sculpted elongated rabbit cranium, forehead bridge, plump cheeks & split muzzle
        rabbit.addSmoothEllipsoid(
            cx = 0f, cy = 0.675f, cz = 0.445f,
            rx = 0.188f, ry = 0.182f, rz = 0.232f,
            topR = 0.93f, topG = 0.90f, topB = 0.87f,
            botR = 0.99f, botG = 0.98f, botB = 0.96f,
            stacks = 8, slices = 14, pitch = 0.16f
        )
        // Gently sloping furry nasal bridge
        rabbit.addSmoothEllipsoid(
            cx = 0f, cy = 0.648f, cz = 0.605f,
            rx = 0.102f, ry = 0.088f, rz = 0.125f,
            topR = 0.92f, topG = 0.89f, topB = 0.86f,
            botR = 0.99f, botG = 0.98f, botB = 0.97f,
            stacks = 6, slices = 10, pitch = 0.26f
        )
        // Twin soft upper-lip whisker cushions (authentic split rabbit philtrum!) + rounded white chin
        for (side in floatArrayOf(-1f, 1f)) {
            // Plump furry rabbit cheek
            rabbit.addSmoothEllipsoid(
                cx = side * 0.128f, cy = 0.605f, cz = 0.495f,
                rx = 0.095f, ry = 0.090f, rz = 0.115f,
                topR = 0.96f, topG = 0.94f, topB = 0.91f,
                botR = 1.00f, botG = 0.99f, botB = 0.98f,
                stacks = 5, slices = 10, yaw = side * 0.18f
            )
            // Soft upper lip whisker pad
            rabbit.addSmoothEllipsoid(
                cx = side * 0.045f, cy = 0.592f, cz = 0.678f,
                rx = 0.052f, ry = 0.045f, rz = 0.058f,
                topR = 1.00f, topG = 0.99f, topB = 0.98f,
                botR = 0.99f, botG = 0.98f, botB = 0.97f,
                stacks = 5, slices = 8
            )
            // 3 delicate silky-white whiskers per cheek fanning gracefully outward
            for (w in 0 until 3) {
                val wy0 = 0.608f - w * 0.015f
                val wz0 = 0.688f - w * 0.008f
                val wy1 = wy0 + (1 - w) * 0.032f
                val wz1 = wz0 - 0.055f - w * 0.012f
                val wx1 = side * (0.195f + (if (w == 1) 0.025f else 0f))
                rabbit.addSmoothLimb(
                    side * 0.068f, wy0, wz0, 0.0055f,
                    wx1, wy1, wz1, 0.0020f,
                    0.99f, 0.98f, 0.96f,
                    0.95f, 0.94f, 0.92f,
                    sides = 4, uvScaleV = 0.4f
                )
            }
        }
        // Soft creamy lower chin
        rabbit.addSmoothEllipsoid(
            cx = 0f, cy = 0.556f, cz = 0.625f,
            rx = 0.068f, ry = 0.044f, rz = 0.072f,
            topR = 1.00f, topG = 0.99f, topB = 0.98f,
            botR = 0.98f, botG = 0.97f, botB = 0.96f,
            stacks = 4, slices = 8
        )
        // Velvety rose-pink rabbit nose tip (subtle heart/Y shape)
        rabbit.addSmoothEllipsoid(
            cx = 0f, cy = 0.630f, cz = 0.722f,
            rx = 0.036f, ry = 0.026f, rz = 0.026f,
            topR = 0.98f, topG = 0.58f, topB = 0.65f,
            botR = 0.92f, botG = 0.46f, botB = 0.54f,
            stacks = 5, slices = 8
        )

        // 2d. Iconic Curved Spoon-Shaped Twin Ears, Soulful Glossy Eyes with Catchlights,
        //     Articulated Folded Hindquarters & Long Bounding Hind Feet, Delicate Forelegs & Paws!
        for (side in floatArrayOf(-1f, 1f)) {
            // Sculpted curved spoon-shaped ear with concave pink inner concha & dark wild tip
            rabbit.addCurvedRabbitEar(side)

            // Delicate pale cream eye-ring halo (signature real cottontail / European rabbit marking)
            rabbit.addSmoothEllipsoid(
                cx = side * 0.146f, cy = 0.706f, cz = 0.522f,
                rx = 0.046f, ry = 0.056f, rz = 0.062f,
                topR = 0.99f, topG = 0.98f, topB = 0.95f,
                botR = 1.00f, botG = 0.99f, botB = 0.97f,
                stacks = 5, slices = 8, yaw = side * 0.25f
            )
            // Soft dark eyelid lash rim
            rabbit.addSmoothEllipsoid(
                cx = side * 0.156f, cy = 0.708f, cz = 0.528f,
                rx = 0.038f, ry = 0.047f, rz = 0.050f,
                topR = 0.16f, topG = 0.12f, topB = 0.10f,
                botR = 0.20f, botG = 0.15f, botB = 0.12f,
                stacks = 5, slices = 8
            )
            // Glossy soulful dark-espresso lateral rabbit eye
            rabbit.addSmoothEllipsoid(
                cx = side * 0.165f, cy = 0.708f, cz = 0.532f,
                rx = 0.035f, ry = 0.043f, rz = 0.044f,
                topR = 0.05f, topG = 0.04f, topB = 0.04f,
                botR = 0.11f, botG = 0.07f, botB = 0.05f,
                stacks = 6, slices = 10
            )
            // Crisp sparkling white specular eye catchlight dot
            rabbit.addSmoothEllipsoid(
                cx = side * 0.190f, cy = 0.725f, cz = 0.550f,
                rx = 0.012f, ry = 0.013f, rz = 0.012f,
                topR = 1.00f, topG = 1.00f, topB = 1.00f,
                botR = 0.98f, botG = 0.99f, botB = 1.00f,
                stacks = 4, slices = 6
            )

            // Muscular folded hind thigh hugging the flank
            rabbit.addSmoothEllipsoid(
                cx = side * 0.228f, cy = 0.295f, cz = -0.235f,
                rx = 0.128f, ry = 0.188f, rz = 0.205f,
                topR = 0.91f, topG = 0.88f, topB = 0.85f,
                botR = 0.98f, botG = 0.97f, botB = 0.95f,
                stacks = 6, slices = 12, pitch = -0.34f, yaw = side * 0.12f
            )
            // Lower hind leg angling cleanly back to the hock / heel
            rabbit.addSmoothLimb(
                side * 0.215f, 0.235f, -0.175f, 0.088f,
                side * 0.210f, 0.085f, -0.335f, 0.064f,
                0.93f, 0.91f, 0.88f,
                0.97f, 0.96f, 0.94f,
                sides = 10, uvScaleV = 1.0f
            )
            // Rounded hock / ankle joint
            rabbit.addSmoothEllipsoid(
                cx = side * 0.210f, cy = 0.072f, cz = -0.325f,
                rx = 0.060f, ry = 0.062f, rz = 0.068f,
                topR = 0.95f, topG = 0.93f, topB = 0.90f,
                botR = 0.98f, botG = 0.97f, botB = 0.95f,
                stacks = 4, slices = 8
            )
            // Long bounding furred hind foot resting solidly at y = 0.0
            rabbit.addSmoothEllipsoid(
                cx = side * 0.205f, cy = 0.048f, cz = -0.135f,
                rx = 0.068f, ry = 0.048f, rz = 0.205f,
                topR = 0.98f, topG = 0.97f, topB = 0.95f,
                botR = 0.94f, botG = 0.92f, botB = 0.89f,
                stacks = 5, slices = 10, yaw = side * 0.08f
            )
            // 3 sculpted furry hind toe puffs
            for (tIdx in -1..1) {
                val toeX = side * 0.205f + tIdx * 0.032f
                val toeZ = 0.042f + (if (tIdx == 0) 0.018f else 0f)
                rabbit.addSmoothEllipsoid(
                    cx = toeX, cy = 0.032f, cz = toeZ,
                    rx = 0.022f, ry = 0.026f, rz = 0.036f,
                    topR = 0.99f, topG = 0.98f, topB = 0.97f,
                    botR = 0.95f, botG = 0.93f, botB = 0.90f,
                    stacks = 4, slices = 6
                )
            }

            // Articulated slender foreleg: upper arm -> elbow -> delicate forearm -> front paw at y = 0.0
            rabbit.addSmoothLimb(
                side * 0.145f, 0.385f, 0.255f, 0.072f,
                side * 0.130f, 0.235f, 0.215f, 0.058f,
                0.93f, 0.91f, 0.88f,
                0.96f, 0.94f, 0.92f,
                sides = 10, uvScaleV = 0.9f
            )
            rabbit.addSmoothLimb(
                side * 0.130f, 0.235f, 0.215f, 0.056f,
                side * 0.112f, 0.058f, 0.285f, 0.046f,
                0.96f, 0.95f, 0.93f,
                0.99f, 0.98f, 0.96f,
                sides = 10, uvScaleV = 1.0f
            )
            // Soft rounded front paw resting cleanly on y = 0.0
            rabbit.addSmoothEllipsoid(
                cx = side * 0.112f, cy = 0.042f, cz = 0.328f,
                rx = 0.054f, ry = 0.042f, rz = 0.076f,
                topR = 0.99f, topG = 0.98f, topB = 0.97f,
                botR = 0.95f, botG = 0.94f, botB = 0.91f,
                stacks = 5, slices = 8
            )
            for (tIdx in -1..1) {
                rabbit.addSmoothEllipsoid(
                    cx = side * 0.112f + tIdx * 0.022f, cy = 0.026f, cz = 0.392f + (if (tIdx == 0) 0.010f else 0f),
                    rx = 0.016f, ry = 0.020f, rz = 0.024f,
                    topR = 1.00f, topG = 0.99f, topB = 0.98f,
                    botR = 0.96f, botG = 0.95f, botB = 0.92f,
                    stacks = 4, slices = 6
                )
            }
        }

        // 2e. Ultra-Fluffy Multi-Tuft Snow-White Cottontail Pom-Pom at rump (-Z)!
        rabbit.addSmoothEllipsoid(
            cx = 0f, cy = 0.355f, cz = -0.535f,
            rx = 0.125f, ry = 0.132f, rz = 0.128f,
            topR = 1.00f, topG = 1.00f, topB = 0.99f,
            botR = 0.96f, botG = 0.95f, botB = 0.94f,
            stacks = 6, slices = 10
        )
        // 4 overlapping silky fur puffs around the cottontail for genuine fluffy silhouette
        val tailTufts = arrayOf(
            floatArrayOf(0.00f, 0.435f, -0.525f, 0.075f),
            floatArrayOf(-0.072f, 0.355f, -0.530f, 0.072f),
            floatArrayOf(0.072f, 0.355f, -0.530f, 0.072f),
            floatArrayOf(0.00f, 0.285f, -0.545f, 0.068f)
        )
        for (tf in tailTufts) {
            rabbit.addSmoothEllipsoid(
                cx = tf[0], cy = tf[1], cz = tf[2],
                rx = tf[3], ry = tf[3], rz = tf[3] * 1.05f,
                topR = 1.00f, topG = 1.00f, topB = 1.00f,
                botR = 0.97f, botG = 0.96f, botB = 0.95f,
                stacks = 5, slices = 8
            )
        }

        return WildlifeUnitMeshes(bear.toArray(), rabbit.toArray())
    }

    /**
     * Populates concentrated 3D Bear Territories (24 bears each) & Rabbit Warrens (58 rabbits each)
     * for all active [WorldGeography.wildlifeHotspotZones].
     */
    fun buildWildlifeGroups(): List<WildlifeGroup> {
        val groups = ArrayList<WildlifeGroup>(12)
        for (wz in WorldGeography.wildlifeHotspotZones) {
            val sBase = wz.seed * 73
            when (wz.type) {
                WildlifeHotspotType.BEAR_TERRITORY -> {
                    val total = 24
                    val bearPool = if (wz.isColdBiome) {
                        arrayOf(
                            WildlifeSpecies.POLAR_BEAR,
                            WildlifeSpecies.POLAR_BEAR,
                            WildlifeSpecies.GRIZZLY_BEAR,
                            WildlifeSpecies.POLAR_BEAR
                        )
                    } else {
                        arrayOf(
                            WildlifeSpecies.GRIZZLY_BEAR,
                            WildlifeSpecies.GRIZZLY_BEAR,
                            WildlifeSpecies.CINNAMON_BEAR,
                            WildlifeSpecies.ASIATIC_BLACK_BEAR
                        )
                    }
                    val actors = ArrayList<WildlifeActor>(total)
                    for (i in 0 until total) {
                        val sp = bearPool[(sBase + i) % bearPool.size]
                        val isCub = (i % 5 == 4)
                        val a = (i.toFloat() / total) * TWO_PI + hash01(sBase, 10 + i) * 0.48f
                        val r = (0.14f + sqrt(hash01(sBase, 30 + i)) * 0.68f) * wz.radius
                        val ox = cos(a) * r
                        val oz = sin(a) * r
                        val orbitRx = (wz.radius * 0.16f + hash01(sBase, 50 + i) * wz.radius * 0.24f).coerceIn(5.5f, 24f)
                        val orbitRz = (wz.radius * 0.15f + hash01(sBase, 70 + i) * wz.radius * 0.22f).coerceIn(5.0f, 22f)
                        val sc = sp.baseScale * (if (isCub) 0.56f + hash01(sBase, 90 + i) * 0.16f else 0.88f + hash01(sBase, 90 + i) * 0.28f)
                        val v = 0.90f + hash01(sBase, 110 + i) * 0.18f
                        actors.add(
                            WildlifeActor(
                                species = sp,
                                localCx = ox,
                                localCz = oz,
                                orbitRx = orbitRx,
                                orbitRz = orbitRz,
                                orbitFreq = sp.moveSpeed * (0.72f + hash01(sBase, 130 + i) * 0.52f) / max(1f, sqrt(orbitRx * 0.22f)),
                                phase = hash01(sBase, 150 + i) * TWO_PI,
                                scale = sc,
                                tintR = (sp.tintR * v).coerceAtMost(1f),
                                tintG = (sp.tintG * v).coerceAtMost(1f),
                                tintB = (sp.tintB * v).coerceAtMost(1f),
                                clockwise = if (hash01(sBase, 170 + i) > 0.5f) 1f else -1f,
                                hopPeriod = 0f
                            )
                        )
                    }
                    groups.add(WildlifeGroup("wildlife_group_${wz.id}", wz.type, wz.x, wz.z, wz.radius, actors))
                }
                WildlifeHotspotType.RABBIT_WARREN -> {
                    val isHero = wz.id == "wildlife_rabbit_hero"
                    val total = if (isHero) 88 else 64
                    val rabbitPool = if (wz.isColdBiome) {
                        arrayOf(
                            WildlifeSpecies.SNOW_RABBIT,
                            WildlifeSpecies.SNOW_RABBIT,
                            WildlifeSpecies.SILVER_RABBIT,
                            WildlifeSpecies.CREAM_RABBIT
                        )
                    } else {
                        arrayOf(
                            WildlifeSpecies.WILD_COTTONTAIL,
                            WildlifeSpecies.SNOW_RABBIT,
                            WildlifeSpecies.CREAM_RABBIT,
                            WildlifeSpecies.CINNAMON_LOP,
                            WildlifeSpecies.SILVER_RABBIT,
                            WildlifeSpecies.WILD_COTTONTAIL
                        )
                    }
                    val actors = ArrayList<WildlifeActor>(total)
                    for (i in 0 until total) {
                        val sp = rabbitPool[(sBase + i) % rabbitPool.size]
                        val isBaby = (i % 4 == 3)
                        val a = (i.toFloat() / total) * TWO_PI + hash01(sBase, 10 + i) * 0.65f
                        // Keep rabbits distributed happily across the sunlit meadow, burrow mounds & carrot beds
                        val r = (0.06f + sqrt(hash01(sBase, 30 + i)) * 0.72f) * wz.radius
                        val ox = cos(a) * r
                        val oz = sin(a) * r
                        val orbitRx = (wz.radius * 0.12f + hash01(sBase, 50 + i) * wz.radius * 0.22f).coerceIn(3.2f, 16f)
                        val orbitRz = (wz.radius * 0.11f + hash01(sBase, 70 + i) * wz.radius * 0.20f).coerceIn(3.0f, 15f)
                        val sc = sp.baseScale * (if (isBaby) 0.62f + hash01(sBase, 90 + i) * 0.18f else 0.90f + hash01(sBase, 90 + i) * 0.26f)
                        val v = 0.90f + hash01(sBase, 110 + i) * 0.18f
                        actors.add(
                            WildlifeActor(
                                species = sp,
                                localCx = ox,
                                localCz = oz,
                                orbitRx = orbitRx,
                                orbitRz = orbitRz,
                                orbitFreq = sp.moveSpeed * (0.76f + hash01(sBase, 130 + i) * 0.56f) / max(1f, sqrt(orbitRx * 0.18f)),
                                phase = hash01(sBase, 150 + i) * TWO_PI,
                                scale = sc,
                                tintR = (sp.tintR * v).coerceAtMost(1f),
                                tintG = (sp.tintG * v).coerceAtMost(1f),
                                tintB = (sp.tintB * v).coerceAtMost(1f),
                                clockwise = if (hash01(sBase, 170 + i) > 0.5f) 1f else -1f,
                                hopPeriod = 0.68f + hash01(sBase, 190 + i) * 0.44f
                            )
                        )
                    }
                    groups.add(WildlifeGroup("wildlife_group_${wz.id}", wz.type, wz.x, wz.z, wz.radius, actors))
                }
            }
        }
        return groups
    }
}
